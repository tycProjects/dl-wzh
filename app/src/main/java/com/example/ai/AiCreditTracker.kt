package com.example.ai

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max

enum class AiQuotaPlanMode(
    val title: String,
    val badge: String,
    val description: String
) {
    UNLIMITED(
        title = "Unlimited (Tanpa Batas)",
        badge = "∞ Unlimited",
        description = "Bebas pakai tanpa batasan aplikasi; hanya mengikuti limit API resmi Gemini."
    ),
    DAILY_CAP(
        title = "Batas Kredit Harian",
        badge = "Kuota Harian",
        description = "Pantau sisa kredit terhadap target harian yang Anda tentukan sendiri."
    )
}

data class AiUsageUpdate(
    val modelName: String,
    val promptTokens: Int = 0,
    val outputTokens: Int = 0,
    val thoughtsTokens: Int = 0,
    val deltaTotalTokens: Int = 0,
    val cumulativeCallTotalTokens: Int = 0,
    val isNewCallStart: Boolean = false,
    val isStreamDone: Boolean = false,
    val rateLimitedError: Boolean = false,
    val errorDetail: String? = null
)

data class AiCreditUiState(
    val planMode: AiQuotaPlanMode = AiQuotaPlanMode.UNLIMITED,
    val dailyCreditLimit: Double = 200.0,
    val todayDateKey: String = AiCreditMath.currentDateKey(),
    val todayTokens: Long = 0L,
    val todayRequests: Int = 0,
    val allTimeTokens: Long = 0L,
    val allTimeRequests: Int = 0,
    val sessionTokens: Long = 0L,
    val sessionRequests: Int = 0,
    val livePromptTokens: Int = 0,
    val liveOutputTokens: Int = 0,
    val liveThoughtsTokens: Int = 0,
    val liveTotalTokens: Int = 0,
    val liveModel: String = "",
    val isStreamingNow: Boolean = false,
    val isRateLimited: Boolean = false,
    val lastQuotaErrorNote: String? = null
) {
    val todayCreditsUsed: Double
        get() = AiCreditMath.tokensToCredits(todayTokens)

    val sessionCreditsUsed: Double
        get() = AiCreditMath.tokensToCredits(sessionTokens)

    val allTimeCreditsUsed: Double
        get() = AiCreditMath.tokensToCredits(allTimeTokens)

    val liveRequestCredits: Double
        get() = AiCreditMath.tokensToCredits(liveTotalTokens.toLong())

    val remainingTodayCredits: Double?
        get() = AiCreditMath.remainingCredits(planMode, dailyCreditLimit, todayTokens)

    val remainingFraction: Float?
        get() = AiCreditMath.remainingFraction(planMode, dailyCreditLimit, todayTokens)

    val isOverCustomLimit: Boolean
        get() = planMode == AiQuotaPlanMode.DAILY_CAP && todayCreditsUsed >= dailyCreditLimit

    val topPillLabel: String
        get() = when {
            isStreamingNow && liveTotalTokens > 0 ->
                "${if (planMode == AiQuotaPlanMode.UNLIMITED) "∞ " else ""}+${AiCreditMath.formatCredits(liveRequestCredits)} Cr"
            planMode == AiQuotaPlanMode.UNLIMITED ->
                "∞ ${AiCreditMath.formatCredits(todayCreditsUsed)} Cr"
            else ->
                "${AiCreditMath.formatCredits(remainingTodayCredits ?: 0.0)} Cr"
        }
}

object AiCreditMath {
    const val TOKENS_PER_CREDIT = 1000.0

    fun tokensToCredits(tokens: Long): Double {
        if (tokens <= 0L) return 0.0
        return tokens / TOKENS_PER_CREDIT
    }

    fun remainingCredits(
        planMode: AiQuotaPlanMode,
        dailyCreditLimit: Double,
        todayTokens: Long
    ): Double? {
        if (planMode == AiQuotaPlanMode.UNLIMITED) return null
        val used = tokensToCredits(todayTokens)
        return (dailyCreditLimit.coerceAtLeast(1.0) - used).coerceAtLeast(0.0)
    }

    fun remainingFraction(
        planMode: AiQuotaPlanMode,
        dailyCreditLimit: Double,
        todayTokens: Long
    ): Float? {
        if (planMode == AiQuotaPlanMode.UNLIMITED) return null
        val safeCap = dailyCreditLimit.coerceAtLeast(1.0)
        val remaining = remainingCredits(planMode, safeCap, todayTokens) ?: return null
        return (remaining / safeCap).toFloat().coerceIn(0f, 1f)
    }

    fun computeIncrementalTokenDelta(previousCommitted: Int, observedTotal: Int): Int {
        val safePrev = max(0, previousCommitted)
        val safeObserved = max(0, observedTotal)
        return if (safeObserved > safePrev) safeObserved - safePrev else 0
    }

    fun formatCredits(credits: Double): String {
        val clamped = credits.coerceAtLeast(0.0)
        return when {
            clamped >= 100.0 -> String.format(Locale.US, "%.0f", clamped)
            clamped >= 10.0 -> String.format(Locale.US, "%.1f", clamped)
            else -> String.format(Locale.US, "%.2f", clamped)
        }
    }

    fun formatTokens(tokens: Long): String {
        val clamped = tokens.coerceAtLeast(0L)
        return when {
            clamped >= 1_000_000L -> String.format(Locale.US, "%.2fM", clamped / 1_000_000.0)
            clamped >= 1_000L -> String.format(Locale.US, "%.1fK", clamped / 1_000.0)
            else -> clamped.toString()
        }
    }

    fun currentDateKey(millis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return formatter.format(Date(millis))
    }
}
