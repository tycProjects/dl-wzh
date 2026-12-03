package app.tonex.wallet.data

import app.tonex.wallet.AppConfig

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.appcompat.app.AppCompatDelegate
import androidx.core.os.LocaleListCompat
import androidx.datastore.preferences.core.*
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.tonex.wallet.R
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.*
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.UUID
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec
import android.util.Base64

// ───────────── Config ─────────────
object Config {
    /** Telegram Gifts are NFTs. Put official gift collection addresses here to fill the "Gifts" tab. */
    val GIFT_COLLECTIONS: Set<String> = emptySet()
    const val WALLET_BOT = "https://t.me/wallet"
    const val SWAP_URL = "https://app.ston.fi/swap"
    const val EXPLORER = "https://tonviewer.com"
    const val USDT_MASTER = "EQCxE6mUtQJKFnGfaROTKOt1lZbDiiX1kCixRv7Nw2Id_sDs"
}

// ───────────── Models ─────────────
@Serializable data class WalletRef(val name: String, val address: String)

data class AppSettings(
    val wallets: List<WalletRef> = emptyList(), val active: Int = 0,
    val theme: Int = 0, val lang: String = "",
    val cardDesign: Int = 0, val cardNotif: Boolean = true,
    val cardStatus: String = "NONE", val cardProvider: String = "", val cardNonce: String = "",
    val profileName: String = "", val appLock: Boolean = false,
    val dynamic: Boolean = false, val passHash: String = "", val passSalt: String = "",
    val failCount: Int = 0, val lockUntil: Long = 0L, val useBio: Boolean = true,
) {
    val activeWallet: WalletRef? get() = wallets.getOrNull(active)
    val hasPasscode: Boolean get() = passHash.isNotEmpty()
}

data class Price(val usd: Double, val change24h: Double?)
data class Token(val symbol: String, val name: String, val amount: Double, val priceUsd: Double?, val change24h: Double?) {
    val usd: Double? get() = priceUsd?.let { it * amount }
}
data class Portfolio(val tokens: List<Token>) {
    val totalUsd: Double get() = tokens.mapNotNull { it.usd }.sum()
    val ton: Double get() = tokens.firstOrNull { it.symbol == "TON" }?.amount ?: 0.0
}
data class Tx(val hash: String, val timeSec: Long, val incoming: Boolean, val amountTon: Double, val counterparty: String, val feeTon: Double)
data class Nft(val address: String, val name: String, val collection: String, val isGift: Boolean)

sealed interface Load<out T> {
    data object Idle : Load<Nothing>
    data object Loading : Load<Nothing>
    data class Ok<T>(val v: T) : Load<T>
    data class Err(val msg: String) : Load<Nothing>
}

// ───────────── Persistence (addresses & preferences only — NO keys, seeds, CVV or PIN) ─────────────
private val Context.ds by preferencesDataStore("tonex")

class Prefs(private val ctx: Context) {
    object K {
        val wallets = stringPreferencesKey("wallets"); val active = intPreferencesKey("active")
        val theme = intPreferencesKey("theme"); val lang = stringPreferencesKey("lang")
        val design = intPreferencesKey("card_design"); val notif = booleanPreferencesKey("card_notif")
        val cStatus = stringPreferencesKey("card_status"); val cProv = stringPreferencesKey("card_provider")
        val cNonce = stringPreferencesKey("card_nonce"); val profile = stringPreferencesKey("profile")
        val lock = booleanPreferencesKey("app_lock")
        val dynamic = booleanPreferencesKey("dynamic"); val pHash = stringPreferencesKey("p_hash"); val pSalt = stringPreferencesKey("p_salt")
        val fail = intPreferencesKey("p_fail"); val lockUntil = longPreferencesKey("p_lock_until"); val useBio = booleanPreferencesKey("use_bio")
    }
    private val json = Json { ignoreUnknownKeys = true }
    val flow: Flow<AppSettings> = ctx.ds.data.map { p ->
        AppSettings(
            wallets = p[K.wallets]?.let { runCatching { json.decodeFromString<List<WalletRef>>(it) }.getOrNull() } ?: emptyList(),
            active = p[K.active] ?: 0, theme = p[K.theme] ?: 0, lang = p[K.lang] ?: "",
            cardDesign = p[K.design] ?: 0, cardNotif = p[K.notif] ?: true,
            cardStatus = p[K.cStatus] ?: "NONE", cardProvider = p[K.cProv] ?: "", cardNonce = p[K.cNonce] ?: "",
            profileName = p[K.profile] ?: "", appLock = p[K.lock] ?: false,
            dynamic = p[K.dynamic] ?: false, passHash = p[K.pHash] ?: "", passSalt = p[K.pSalt] ?: "",
            failCount = p[K.fail] ?: 0, lockUntil = p[K.lockUntil] ?: 0L, useBio = p[K.useBio] ?: true,
        )
    }
    suspend fun <T> put(k: Preferences.Key<T>, v: T) { ctx.ds.edit { it[k] = v } }
    suspend fun saveWallets(list: List<WalletRef>, active: Int) {
        ctx.ds.edit { it[K.wallets] = json.encodeToString(list); it[K.active] = active }
    }
    suspend fun clear() { ctx.ds.edit { it.clear() } }
}

// ───────────── TON API (TON Center v2/v3 + CoinGecko for indicative prices) ─────────────
class TonApi {
    private val http = OkHttpClient()
    private val json = Json { ignoreUnknownKeys = true }
    private val gate = Mutex()
    private var last = 0L
    private val base = "https://toncenter.com/api"
    private val cg = mapOf("TON" to "the-open-network", "USDT" to "tether", "NOT" to "notcoin")

    private suspend fun fetch(url: String, tonCenter: Boolean): JsonObject = withContext(Dispatchers.IO) {
        if (tonCenter && AppConfig.TONCENTER_API_KEY.isBlank()) gate.withLock { // free tier ≈ 1 req/s
            val wait = 1100 - (System.currentTimeMillis() - last); if (wait > 0) delay(wait); last = System.currentTimeMillis()
        }
        val req = Request.Builder().url(url).apply {
            if (tonCenter && AppConfig.TONCENTER_API_KEY.isNotBlank()) header("X-API-Key", AppConfig.TONCENTER_API_KEY)
        }.build()
        http.newCall(req).execute().use { r ->
            if (!r.isSuccessful) throw IOException("HTTP ${r.code}")
            json.parseToJsonElement(r.body!!.string()).jsonObject
        }
    }
    private fun q(s: String) = URLEncoder.encode(s, "UTF-8")
    private fun JsonObject.s(k: String) = this[k]?.takeIf { it !is JsonNull }?.jsonPrimitive?.contentOrNull

    suspend fun prices(symbols: Collection<String>): Map<String, Price> {
        val ids = symbols.mapNotNull { cg[it] }.distinct(); if (ids.isEmpty()) return emptyMap()
        val o = fetch("https://api.coingecko.com/api/v3/simple/price?ids=${ids.joinToString(",")}&vs_currencies=usd&include_24hr_change=true", false)
        return cg.mapNotNull { (sym, id) ->
            val x = o[id]?.jsonObject ?: return@mapNotNull null
            val usd = x["usd"]?.jsonPrimitive?.doubleOrNull ?: return@mapNotNull null
            sym to Price(usd, x["usd_24h_change"]?.jsonPrimitive?.doubleOrNull)
        }.toMap().filterKeys { it in symbols }
    }

    suspend fun portfolio(addr: String): Portfolio {
        val ton = fetch("$base/v2/getAddressBalance?address=${q(addr)}", true)["result"]!!.jsonPrimitive.content.toLong() / 1e9
        val jets = runCatching { jettons(addr) }.getOrDefault(emptyList())
        val pr = runCatching { prices(listOf("TON") + jets.map { it.symbol }) }.getOrDefault(emptyMap())
        val all = listOf(Token("TON", "Toncoin", ton, null, null)) + jets
        return Portfolio(all.map { it.copy(priceUsd = pr[it.symbol]?.usd, change24h = pr[it.symbol]?.change24h) })
    }

    private suspend fun jettons(addr: String): List<Token> {
        val o = fetch("$base/v3/jetton/wallets?owner_address=${q(addr)}&limit=50&offset=0", true)
        val meta = o["metadata"]?.jsonObject
        return o["jetton_wallets"]?.jsonArray.orEmpty().mapNotNull { w ->
            val wo = w.jsonObject; val master = wo.s("jetton") ?: return@mapNotNull null
            val raw = wo.s("balance")?.toBigDecimalOrNull() ?: return@mapNotNull null
            val info = meta?.get(master)?.jsonObject?.get("token_info")?.jsonArray?.firstOrNull()?.jsonObject
            val dec = info?.get("extra")?.jsonObject?.s("decimals")?.toIntOrNull() ?: 9
            val amt = raw.movePointLeft(dec).toDouble()
            if (amt <= 0.0) null else Token(info?.s("symbol") ?: "JETTON", info?.s("name") ?: "Jetton", amt, null, null)
        }
    }

    suspend fun transactions(addr: String): List<Tx> {
        val o = fetch("$base/v3/transactions?account=${q(addr)}&limit=30&sort=desc", true)
        return o["transactions"]?.jsonArray.orEmpty().mapNotNull { t ->
            val to = t.jsonObject; val hash = to.s("hash") ?: return@mapNotNull null
            val inMsg = to["in_msg"]?.takeIf { it !is JsonNull }?.jsonObject
            val outs = to["out_msgs"]?.jsonArray.orEmpty().map { it.jsonObject }
            val incoming = inMsg?.s("source") != null
            val nano = if (incoming) inMsg?.s("value")?.toLongOrNull() ?: 0L else outs.sumOf { it.s("value")?.toLongOrNull() ?: 0L }
            val who = if (incoming) inMsg?.s("source") else outs.firstOrNull()?.s("destination")
            Tx(hash, to["now"]?.jsonPrimitive?.longOrNull ?: 0L, incoming, nano / 1e9, who ?: "", (to.s("total_fees")?.toLongOrNull() ?: 0L) / 1e9)
        }
    }

    suspend fun nfts(addr: String): List<Nft> {
        val o = fetch("$base/v3/nft/items?owner_address=${q(addr)}&limit=50&offset=0", true)
        val meta = o["metadata"]?.jsonObject
        fun name(a: String?) = meta?.get(a ?: "")?.jsonObject?.get("token_info")?.jsonArray?.firstOrNull()?.jsonObject?.s("name")
        return o["nft_items"]?.jsonArray.orEmpty().mapNotNull { i ->
            val io = i.jsonObject; val a = io.s("address") ?: return@mapNotNull null
            val col = io.s("collection_address")
            Nft(a, name(a) ?: "NFT #${io.s("index") ?: ""}", name(col) ?: (col ?: ""), col != null && col in Config.GIFT_COLLECTIONS)
        }
    }
}

// ───────────── TON Connect (abstraction — plug the official SDK here) ─────────────
sealed interface TcState {
    data object Unavailable : TcState
    data object Disconnected : TcState
    data class Connected(val address: String) : TcState
}
interface TonConnectClient {
    val state: StateFlow<TcState>
    suspend fun connect(): Result<WalletRef>
    fun disconnect()
    suspend fun requestTransfer(to: String, nano: Long, comment: String?): Result<Unit>
}
/** Default: TON Connect session/bridge is not bundled. Replace with an SDK-backed implementation. */
class NotConfiguredTonConnect : TonConnectClient {
    override val state = MutableStateFlow<TcState>(TcState.Unavailable)
    override suspend fun connect() = Result.failure<WalletRef>(IllegalStateException("tonconnect"))
    override fun disconnect() {}
    override suspend fun requestTransfer(to: String, nano: Long, comment: String?) = Result.failure<Unit>(IllegalStateException("tonconnect"))
}

// ───────────── Card providers (official integrations only; no card numbers/CVV/PIN ever handled) ─────────────
sealed interface LinkResult {
    data class Redirect(val url: String, val state: String) : LinkResult
    data class Unsupported(val reason: Int) : LinkResult
}
interface CardProvider { val id: String; val titleRes: Int; val descRes: Int; fun begin(): LinkResult }
class OAuthCardProvider(override val id: String, override val titleRes: Int, override val descRes: Int) : CardProvider {
    override fun begin(): LinkResult {
        if (AppConfig.CARD_LINK_URL.isBlank()) return LinkResult.Unsupported(R.string.card_no_provider)
        val st = UUID.randomUUID().toString()
        val url = Uri.parse(AppConfig.CARD_LINK_URL).buildUpon().appendQueryParameter("state", st)
            .appendQueryParameter("provider", id).appendQueryParameter("redirect_uri", "tonex://card").build().toString()
        return LinkResult.Redirect(url, st)
    }
}
object CardProviders {
    val all: List<CardProvider> = listOf(
        OAuthCardProvider("telegram_wallet", R.string.prov_tg, R.string.prov_tg_d),
        OAuthCardProvider("existing_card", R.string.prov_existing, R.string.prov_existing_d),
        OAuthCardProvider("new_card", R.string.prov_new, R.string.prov_new_d),
    )
}

// ───────────── Passcode (PBKDF2 hash + salt only; the code itself is never stored) ─────────────
object Crypto {
    private const val ITER = 150_000
    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }
    fun hash(code: String, salt: ByteArray): ByteArray =
        SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(code.toCharArray(), salt, ITER, 256)).encoded
    fun enc(b: ByteArray): String = Base64.encodeToString(b, Base64.NO_WRAP)
    fun dec(s: String): ByteArray = Base64.decode(s, Base64.NO_WRAP)
    fun verify(code: String, saltB64: String, hashB64: String) = MessageDigest.isEqual(hash(code, dec(saltB64)), dec(hashB64))
}
sealed interface PassResult {
    data object Ok : PassResult
    data object Wrong : PassResult
    data class Locked(val sec: Int) : PassResult
}
class AuthRequest(val title: String, val onOk: () -> Unit)

// ───────────── ViewModel ─────────────
class AppVm(app: Application) : AndroidViewModel(app) {
    private val prefs = Prefs(app)
    private val api = TonApi()
    val tonConnect: TonConnectClient = NotConfiguredTonConnect()
    val loaded = MutableStateFlow(false)
    val settings: StateFlow<AppSettings> = prefs.flow.onEach { loaded.value = true }
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppSettings())
    val portfolio = MutableStateFlow<Load<Portfolio>>(Load.Idle)
    val txs = MutableStateFlow<Load<List<Tx>>>(Load.Idle)
    val nfts = MutableStateFlow<Load<List<Nft>>>(Load.Idle)
    val prices = MutableStateFlow<Map<String, Price>>(emptyMap())
    private var job: Job? = null
    val authRequest = MutableStateFlow<AuthRequest?>(null)

    suspend fun verifyPasscode(code: String): PassResult {
        val s = prefs.flow.first(); val now = System.currentTimeMillis()
        if (s.lockUntil > now) return PassResult.Locked(((s.lockUntil - now) / 1000 + 1).toInt())
        val ok = withContext(Dispatchers.Default) { runCatching { Crypto.verify(code, s.passSalt, s.passHash) }.getOrDefault(false) }
        if (ok) { prefs.put(Prefs.K.fail, 0); return PassResult.Ok }
        val f = s.failCount + 1; prefs.put(Prefs.K.fail, f)
        if (f >= 5) prefs.put(Prefs.K.lockUntil, now + (30_000L shl (f - 5).coerceAtMost(6)))
        return PassResult.Wrong
    }
    fun setPasscode(code: String) = viewModelScope.launch {
        val salt = Crypto.newSalt(); val h = withContext(Dispatchers.Default) { Crypto.hash(code, salt) }
        prefs.put(Prefs.K.pSalt, Crypto.enc(salt)); prefs.put(Prefs.K.pHash, Crypto.enc(h)); prefs.put(Prefs.K.fail, 0); prefs.put(Prefs.K.lockUntil, 0L)
    }
    fun removePasscode() = viewModelScope.launch { prefs.put(Prefs.K.pHash, ""); prefs.put(Prefs.K.pSalt, ""); prefs.put(Prefs.K.fail, 0); prefs.put(Prefs.K.lockUntil, 0L) }
    fun setUseBio(b: Boolean) = viewModelScope.launch { prefs.put(Prefs.K.useBio, b) }
    fun setDynamic(b: Boolean) = viewModelScope.launch { prefs.put(Prefs.K.dynamic, b) }

    init { viewModelScope.launch { settings.map { it.activeWallet?.address }.distinctUntilChanged().collect { refresh() } } }

    fun refresh() {
        job?.cancel()
        val a = settings.value.activeWallet?.address
        if (a == null) { portfolio.value = Load.Idle; txs.value = Load.Idle; nfts.value = Load.Idle; return }
        job = viewModelScope.launch {
            portfolio.value = Load.Loading; txs.value = Load.Loading; nfts.value = Load.Loading
            portfolio.value = runCatching { api.portfolio(a) }.fold({ Load.Ok(it) }, { Load.Err(it.message ?: "error") })
            txs.value = runCatching { api.transactions(a) }.fold({ Load.Ok(it) }, { Load.Err(it.message ?: "error") })
            nfts.value = runCatching { api.nfts(a) }.fold({ Load.Ok(it) }, { Load.Err(it.message ?: "error") })
        }
    }
    fun loadPrices() = viewModelScope.launch { runCatching { api.prices(listOf("TON", "USDT", "NOT")) }.onSuccess { prices.value = it } }

    fun addWallet(name: String, addr: String) = viewModelScope.launch {
        val s = settings.value
        if (s.wallets.any { it.address == addr }) return@launch
        val list = s.wallets + WalletRef(name.ifBlank { "Wallet ${s.wallets.size + 1}" }, addr)
        prefs.saveWallets(list, list.lastIndex)
    }
    fun removeWallet(i: Int) = viewModelScope.launch {
        val s = settings.value; val list = s.wallets.filterIndexed { idx, _ -> idx != i }
        prefs.saveWallets(list, s.active.coerceAtMost((list.size - 1).coerceAtLeast(0)))
    }
    fun setActive(i: Int) = viewModelScope.launch { prefs.saveWallets(settings.value.wallets, i) }
    fun setTheme(i: Int) = viewModelScope.launch { prefs.put(Prefs.K.theme, i) }
    fun setLang(code: String) {
        viewModelScope.launch { prefs.put(Prefs.K.lang, code) }
        AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(code))
    }
    fun setCardDesign(i: Int) = viewModelScope.launch { prefs.put(Prefs.K.design, i) }
    fun setCardNotif(b: Boolean) = viewModelScope.launch { prefs.put(Prefs.K.notif, b) }
    fun setProfile(n: String) = viewModelScope.launch { prefs.put(Prefs.K.profile, n.trim()) }
    fun setAppLock(b: Boolean) = viewModelScope.launch { prefs.put(Prefs.K.lock, b) }
    fun setCardLink(status: String, provider: String, nonce: String) = viewModelScope.launch {
        prefs.put(Prefs.K.cStatus, status); prefs.put(Prefs.K.cProv, provider); prefs.put(Prefs.K.cNonce, nonce)
    }
    /** Callback from provider. Only marks PENDING; CONNECTED must come from server-side verification by the provider. */
    fun onCardCallback(uri: Uri) {
        val st = uri.getQueryParameter("state")
        val s = settings.value
        if (st != null && st == s.cardNonce && s.cardNonce.isNotEmpty()) setCardLink("PENDING", s.cardProvider, "")
    }
    fun clearAll() = viewModelScope.launch { prefs.clear(); AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList()) }
}
