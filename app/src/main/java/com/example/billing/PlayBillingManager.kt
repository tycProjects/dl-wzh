package com.example.billing

import android.app.Activity
import android.content.Context
import android.util.Log
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.ConsumeParams
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.acknowledgePurchase
import com.android.billingclient.api.consumePurchase
import com.android.billingclient.api.queryProductDetails
import com.google.firebase.auth.FirebaseAuth
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import kotlin.coroutines.resume

class PlayBillingManager(
  context: Context,
  private val serverBaseUrlProvider: () -> String,
  private val onPurchaseEvent: (JSONObject) -> Unit
) {
  private val appContext = context.applicationContext
  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val httpClient = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(25, TimeUnit.SECONDS)
    .build()

  private var cachedDetails: Map<String, ProductDetails> = emptyMap()

  private val purchasesUpdatedListener = PurchasesUpdatedListener { billingResult, purchases ->
    if (billingResult.responseCode == BillingClient.BillingResponseCode.OK && purchases != null) {
      purchases.forEach { purchase ->
        scope.launch { verifyAndSettlePurchase(purchase) }
      }
    } else if (billingResult.responseCode == BillingClient.BillingResponseCode.USER_CANCELED) {
      onPurchaseEvent(JSONObject().put("status", "cancelled").put("message", "Покупка отменена пользователем"))
    } else {
      onPurchaseEvent(
        JSONObject()
          .put("status", "error")
          .put("code", billingResult.responseCode)
          .put("message", billingResult.debugMessage.ifBlank { "Google Play Billing недоступен в этом окружении" })
      )
    }
  }

  private val billingClient: BillingClient = BillingClient.newBuilder(appContext)
    .setListener(purchasesUpdatedListener)
    .enablePendingPurchases(PendingPurchasesParams.newBuilder().enableOneTimeProducts().build())
    .build()

  private suspend fun ensureConnected(): BillingResult {
    if (billingClient.isReady) {
      return BillingResult.newBuilder().setResponseCode(BillingClient.BillingResponseCode.OK).build()
    }
    return suspendCancellableCoroutine { cont ->
      billingClient.startConnection(object : BillingClientStateListener {
        override fun onBillingSetupFinished(result: BillingResult) {
          if (cont.isActive) cont.resume(result)
        }

        override fun onBillingServiceDisconnected() {
          Log.w("PlayBilling", "Billing service disconnected")
        }
      })
    }
  }

  suspend fun queryProducts(skus: List<String>): JSONObject {
    val conn = ensureConnected()
    if (conn.responseCode != BillingClient.BillingResponseCode.OK) {
      return JSONObject()
        .put("available", false)
        .put("message", "Google Play Billing: ${conn.debugMessage.ifBlank { "сервиснедоступен (требуетсяпубликацияв Play Console / тестовыитрек)" }}")
        .put("products", JSONArray())
    }

    val productList = skus.distinct().filter { it.isNotBlank() }.map { sku ->
      QueryProductDetailsParams.Product.newBuilder()
        .setProductId(sku)
        .setProductType(BillingClient.ProductType.INAPP)
        .build()
    }
    if (productList.isEmpty()) {
      return JSONObject().put("available", true).put("products", JSONArray())
    }

    val params = QueryProductDetailsParams.newBuilder().setProductList(productList).build()
    val res = billingClient.queryProductDetails(params)
    val details = res.productDetailsList.orEmpty()
    cachedDetails = details.associateBy { it.productId }

    val arr = JSONArray()
    details.forEach { d ->
      val offer = d.oneTimePurchaseOfferDetails
      arr.put(
        JSONObject()
          .put("sku", d.productId)
          .put("title", d.title)
          .put("description", d.description)
          .put("price", offer?.formattedPrice ?: "")
          .put("currencyCode", offer?.priceCurrencyCode ?: "")
      )
    }

    return JSONObject()
      .put("available", true)
      .put("configuredOnPlayConsole", arr.length() > 0)
      .put(
        "message",
        if (arr.length() > 0) "Google Play Billing подключён" else "SKU не найдены в Play Console (настройте товары в Google Play Developer Console)"
      )
      .put("products", arr)
  }

  suspend fun launchPurchase(activity: Activity?, sku: String): JSONObject {
    if (activity == null) {
      return JSONObject().put("ok", false).put("error", "Activity недоступна для запуска оплаты")
    }
    var detail = cachedDetails[sku]
    if (detail == null) {
      queryProducts(listOf(sku))
      detail = cachedDetails[sku]
    }
    if (detail == null) {
      return JSONObject()
        .put("ok", false)
        .put("error", "SKU '$sku' не зарегистрирован в Google Play Console. Оплата через Play возможна после добавления товара в Play Console.")
    }

    val flowParams = BillingFlowParams.newBuilder()
      .setProductDetailsParamsList(
        listOf(BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(detail).build())
      )
      .build()

    val result = billingClient.launchBillingFlow(activity, flowParams)
    return JSONObject()
      .put("ok", result.responseCode == BillingClient.BillingResponseCode.OK)
      .put("code", result.responseCode)
      .put("message", result.debugMessage)
  }

  private suspend fun verifyAndSettlePurchase(purchase: Purchase) {
    if (purchase.purchaseState != Purchase.PurchaseState.PURCHASED) return
    val sku = purchase.products.firstOrNull() ?: return
    try {
      val token = FirebaseAuth.getInstance().currentUser?.getIdToken(false)?.await()?.token
      if (token.isNullOrBlank()) {
        onPurchaseEvent(JSONObject().put("status", "error").put("message", "Требуется Google Sign-In для верификации покупки"))
        return
      }

      val baseUrl = serverBaseUrlProvider().trimEnd('/')
      val bodyJson = JSONObject()
        .put("productId", sku)
        .put("purchaseToken", purchase.purchaseToken)
        .put("orderId", purchase.orderId ?: "")
        .toString()

      val req = Request.Builder()
        .url("$baseUrl/api/shop/verify-google-iap")
        .addHeader("Authorization", "Bearer $token")
        .post(bodyJson.toRequestBody("application/json".toMediaType()))
        .build()

      httpClient.newCall(req).execute().use { resp ->
        val raw = resp.body?.string() ?: "{}"
        val json = try { JSONObject(raw) } catch (_: Exception) { JSONObject() }
        if (!resp.isSuccessful) {
          onPurchaseEvent(
            JSONObject()
              .put("status", "error")
              .put("sku", sku)
              .put("message", json.optString("error", "Серверная верификация Google Play вернула HTTP ${resp.code}"))
          )
          return
        }

        // Consume consumables (tulpar packs) or acknowledge durable bundles
        if (sku.contains("tulpar")) {
          billingClient.consumePurchase(ConsumeParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
        } else if (!purchase.isAcknowledged) {
          billingClient.acknowledgePurchase(AcknowledgePurchaseParams.newBuilder().setPurchaseToken(purchase.purchaseToken).build())
        }
        onPurchaseEvent(
          JSONObject()
            .put("status", "completed")
            .put("sku", sku)
            .put("serverResponse", json)
        )
      }
    } catch (e: Exception) {
      Log.e("PlayBilling", "Failed to verify purchase", e)
      onPurchaseEvent(JSONObject().put("status", "error").put("sku", sku).put("message", e.message ?: "Ошибка верификации"))
    }
  }

  fun destroy() {
    if (billingClient.isReady) billingClient.endConnection()
  }
}
