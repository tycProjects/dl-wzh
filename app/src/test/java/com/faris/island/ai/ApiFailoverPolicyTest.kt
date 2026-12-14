package com.faris.island.ai

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiFailoverPolicyTest {
    @Test fun quota429MovesToNextConfiguredRoute() {
        assertTrue(ApiFailoverPolicy.isQuotaExhausted(429, "Too Many Requests"))
    }

    @Test fun recognizesProviderSpecificQuotaMessages() {
        assertTrue(ApiFailoverPolicy.isQuotaExhausted(400, "insufficient_quota"))
        assertTrue(ApiFailoverPolicy.isQuotaExhausted(403, "RESOURCE_EXHAUSTED"))
        assertTrue(ApiFailoverPolicy.isQuotaExhausted(402, "Payment required"))
    }

    @Test fun ordinaryBadRequestDoesNotTriggerFailover() {
        assertFalse(ApiFailoverPolicy.isQuotaExhausted(400, "Invalid JSON payload"))
    }
}
