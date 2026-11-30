package com.mayaai.assistant.utils

import org.junit.Assert.assertEquals
import org.junit.Test

class PhoneNumberNormalizerTest {
    @Test fun plusNumberKeepsDigits() = assertEquals("919876543210", PhoneNumberNormalizer.toInternational("+91 98765 43210", ""))
    @Test fun localNumberGetsCountryCode() = assertEquals("919876543210", PhoneNumberNormalizer.toInternational("09876543210", "91"))
    @Test fun doubleZeroPrefixRemoved() = assertEquals("919876543210", PhoneNumberNormalizer.toInternational("00919876543210", ""))
    @Test fun emptyStaysEmpty() = assertEquals("", PhoneNumberNormalizer.toInternational("abc", "91"))
}
