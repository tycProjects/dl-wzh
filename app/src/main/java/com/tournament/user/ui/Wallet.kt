package com.tournament.user.ui

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.tournament.user.data.*
import kotlinx.coroutines.launch

@Composable
fun WalletScreen(nav: (String) -> Unit) {
    val l = rememberLoader("wallet", 15000) { Repo.call { wallet() } }
    Column(Modifier.fillMaxSize()) {
        TopBar("Wallet")
        l.Show { w ->
            LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item {
                    Card2 {
                        Bold("Available balance", 13, C.Muted); Bold(money(w.balance), 36, C.Gold)
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Box(Modifier.weight(1f)) { PrimaryButton("Deposit", color = C.Green.copy(alpha = .85f)) { nav("deposit") } }
                            Box(Modifier.weight(1f)) { PrimaryButton("Withdraw", color = C.Accent) { nav("withdraw") } }
                        }
                    }
                }
                item { Bold("Transaction history", 17) }
                if (w.transactions.isEmpty()) item { Bold("No transactions yet", 14, C.Muted) }
                items(w.transactions, key = { it.id }) { t ->
                    val credit = !t.amount.startsWith("-")
                    Card2 {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) { Bold(t.type.replace('_', ' ').replaceFirstChar { it.uppercase() }, 15); Bold(t.note ?: "", 12, C.Muted); Bold(t.created_at, 11, C.Muted) }
                            Column(horizontalAlignment = Alignment.End) { Bold((if (credit) "+" else "-") + money(t.amount.removePrefix("-")), 17, if (credit) C.Green else C.Red); Bold("Bal ${money(t.balance_after)}", 11, C.Muted) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MethodPicker(sel: String, on: (String) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
    listOf("bkash" to "bKash" to C.Bkash, "nagad" to "Nagad" to C.Nagad).forEach { (kn, col) ->
        val (k, n) = kn
        Box(Modifier.weight(1f).height(52.dp).clip(RoundedCornerShape(14.dp)).background(if (sel == k) col else Color(0x33FFFFFF)).clickable { on(k) }, Alignment.Center) { Bold(n, 16) }
    }
}

@Composable
fun DepositScreen(onBack: () -> Unit) {
    val contentL = rememberLoader("content") { Repo.call { content() } }
    val hist = rememberLoader("dh") { Repo.call { deposits() } }
    var method by remember { mutableStateOf("bkash") }; var amount by remember { mutableStateOf("") }; var trx by remember { mutableStateOf("") }; var from by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val set = (contentL.state.value as? UiState.Ok)?.data?.settings ?: emptyMap()
    GradientBg { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        TopBar("Deposit", onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MethodPicker(method) { method = it }
            Card2 {
                val num = set["${method}_number"].orEmpty()
                Bold("1. Send money (Send Money option) to:", 13, C.Muted); Bold(num.ifBlank { "Number not set by admin" }, 22, C.Gold)
                Spacer(Modifier.height(4.dp)); Bold("2. Enter the amount and the TrxID from your SMS below.", 13, C.Muted)
                Bold("Deposit is added automatically once payment is verified.", 12, C.Muted)
            }
            Field(amount, { amount = it }, "Amount (min ${set["min_deposit"] ?: "10"})", keyboard = KeyboardType.Decimal)
            Field(trx, { trx = it.uppercase() }, "TrxID"); Field(from, { from = it }, "Your sender number (optional)", keyboard = KeyboardType.Phone)
            msg?.let { Bold(it, 13, if (err) C.Red else C.Green) }
            PrimaryButton("Submit deposit", loading = busy, enabled = amount.isNotBlank() && trx.length >= 6) {
                busy = true; msg = null
                scope.launch {
                    Repo.call { deposit(DepositReq(method, amount.trim(), trx.trim(), from.trim().ifBlank { null })) }
                        .onSuccess { err = false; msg = if (it.status == "approved") "Deposit approved! Balance updated." else "Submitted. It will be approved after verification."; trx = ""; amount = ""; hist.reload() }
                        .onFailure { err = true; msg = it.message }
                    busy = false
                }
            }
            Bold("Recent deposits", 16)
            (hist.state.value as? UiState.Ok)?.data?.deposits?.forEach { d ->
                Card2 { Row { Column(Modifier.weight(1f)) { Bold("${d.method.uppercase()} · ${d.trx_id}", 14); Bold(d.created_at, 11, C.Muted) }
                    Column(horizontalAlignment = Alignment.End) { Bold(money(d.amount), 15, C.Gold); Bold(d.status.uppercase(), 11, when (d.status) { "approved" -> C.Green; "rejected" -> C.Red; else -> C.Bronze }) } } }
            }
        }
    } }
}

@Composable
fun WithdrawScreen(onBack: () -> Unit) {
    val contentL = rememberLoader("content") { Repo.call { content() } }
    val hist = rememberLoader("wh") { Repo.call { withdrawals() } }
    var method by remember { mutableStateOf("bkash") }; var amount by remember { mutableStateOf("") }; var number by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }; var msg by remember { mutableStateOf<String?>(null) }; var err by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val set = (contentL.state.value as? UiState.Ok)?.data?.settings ?: emptyMap()
    GradientBg { Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding()) {
        TopBar("Withdraw", onBack)
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            MethodPicker(method) { method = it }
            Field(amount, { amount = it }, "Amount (min ${set["min_withdraw"] ?: "50"})", keyboard = KeyboardType.Decimal)
            Field(number, { number = it }, "Your ${if (method == "bkash") "bKash" else "Nagad"} number", keyboard = KeyboardType.Phone)
            Bold("The amount is held immediately and returned if the request is rejected.", 12, C.Muted)
            msg?.let { Bold(it, 13, if (err) C.Red else C.Green) }
            PrimaryButton("Request withdrawal", loading = busy, enabled = amount.isNotBlank() && number.length >= 11) {
                busy = true; msg = null
                scope.launch {
                    Repo.call { withdraw(WithdrawReq(method, amount.trim(), number.trim())) }.onSuccess { err = false; msg = "Request sent."; amount = ""; hist.reload() }.onFailure { err = true; msg = it.message }
                    busy = false
                }
            }
            Bold("Recent requests", 16)
            (hist.state.value as? UiState.Ok)?.data?.withdrawals?.forEach { d ->
                Card2 { Row { Column(Modifier.weight(1f)) { Bold("${d.method.uppercase()} · ${d.number}", 14); Bold(d.created_at, 11, C.Muted) }
                    Column(horizontalAlignment = Alignment.End) { Bold(money(d.amount), 15, C.Gold); Bold(d.status.uppercase(), 11, when (d.status) { "paid" -> C.Green; "rejected" -> C.Red; else -> C.Bronze }) } } }
            }
        }
    } }
}
