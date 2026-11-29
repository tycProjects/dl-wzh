package com.faris.island.security

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Vectors made by tools/admin_license.py with a THROWAWAY test key (not the real admin key). */
class LicenseCodecTest {
    private val pub = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEZdNEXn9RIzGjgp9SiG5Y5E6qjUaB5u1mC0ZdieDyCzf7w9Gqbm7MJozXC9lvHEdWFWQKPYT0nqgj8l4cylfZmA=="
    private val dev = byteArrayOf(0x1A, 0x2B, 0x3C, 0x4D, 0x5E, 0x6F, 0x7A, 0x8B.toByte())
    private val forever = "AENCW-PCNLZ-XXVCY-AAAYE-MARBA-DOE7F-ZEXT5-PFYAY-SFI2A-C2DSQ-EP6ST-4ADP5-WPCGW-4ETZN-6LA7P-IMARB-ADBIN-VMWL5-MHT6X-L5736-OCCG4-A4VNY-PWFGX-NE3V7-PHXWO-DUK5A-C2S"
    private val expired = "AENCW-PCNLZ-XXVC2-OEAYE-KARAE-KC2JR-QGAV7-VMN3X-GZRJH-2B2IU-X4TCH-LJNUO-NUJ4U-3CB6L-7LQ3T-QEIIA-VO3O2-RCYW7-LEIQA-MWDRX-JDZZA-6OEG7-7T2LP-QUD24-Q4GH4-FFWSF-WA"
    private val forged = "AENCW-PCNLZ-XXVCY-AAAYE-MARBA-DFW5R-MRNUQ-7ALOW-WS2VB-IPTLB-XQNI2-VIG6K-HNNKP-4DIKU-LZRQ7-TKARB-ADF7B-JUHH4-GZ2MS-3DGJC-4NDTS-MLWYW-CFG2M-OY3IH-6SPBH-DFRD2-42W"
    private val today = 20_400

    @Test fun validCodeForThisDevice() {
        assertEquals(LicenseCodec.Result.Valid(0), LicenseCodec.verify(forever, dev, today, pub))
    }

    @Test fun separatorsAndCaseAreIgnored() {
        assertTrue(LicenseCodec.verify(forever.lowercase().replace("-", " "), dev, today, pub) is LicenseCodec.Result.Valid)
    }

    @Test fun codeForAnotherDeviceIsRejected() {
        val other = dev.copyOf().also { it[0] = 0 }
        assertEquals(LicenseCodec.Result.WrongDevice, LicenseCodec.verify(forever, other, today, pub))
    }

    @Test fun expiredCodeIsRejected() {
        assertEquals(LicenseCodec.Result.Expired, LicenseCodec.verify(expired, dev, today, pub))
        assertTrue(LicenseCodec.verify(expired, dev, 19_999, pub) is LicenseCodec.Result.Valid)
    }

    @Test fun codeSignedByAnotherKeyIsRejected() {
        assertEquals(LicenseCodec.Result.BadSignature, LicenseCodec.verify(forged, dev, today, pub))
    }

    @Test fun tamperedCodeIsRejected() {
        val t = forever.replaceFirst("-", "-A").replace("-AA", "-B")
        assertTrue(LicenseCodec.verify(t, dev, today, pub) !is LicenseCodec.Result.Valid)
    }

    @Test fun garbageAndEmptyKeyFailClosed() {
        assertEquals(LicenseCodec.Result.Malformed, LicenseCodec.verify("hello!", dev, today, pub))
        assertEquals(LicenseCodec.Result.NotConfigured, LicenseCodec.verify(forever, dev, today, ""))
    }

    // ---- v2: kode tanpa ID perangkat (vektor dari tools/admin_license.py, kunci uji sekali pakai) ----
    private val pub2 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEnqVf0n95OvB3UXRgIoXZvMB3ty0f0/LyORLrUTr/UCLosskgakgL754Nk8mS5prLeoxbA7xjx6xaWw//d7l7Gw=="
    private val v2Forever = "AKQ3F-Q6UAA-ADARQ-CEEAN-XYAK5-O7U75-HRWFI-PYPXQ-M6E2R-BZEZW-TSE3V-GMN2U-OCW5A-JLUJV-ACEEA-PUART-ELI27-VJYDN-RHD45-2ST75-3BRKB-DZK44-TQFSK-GKAMI-LEE3G-SA"
    private val v2Expiring = "AKQ3F-Q6U5J-QDARA-CEBSW-QQBXR-EIFHH-FWHWY-MJHI7-JKY3I-CNEXA-IIUYA-LJMVP-JU56R-33LCA-RADP6-2FPRL-SCPKK-4L43I-Z5STQ-HTD6K-MICJI-QVH3Z-YDFEM-YAV6G-7S4A"
    private val v2Forged = "AKQ3F-Q6UAA-ADARI-CEEAL-J33RZ-PGXBE-A4E6X-PFTYJ-72LRK-633KZ-UZF5F-665L6-OORSO-RW5FC-ICEBP-7CMY7-2FXIZ-VIDEO-T6K3P-NVM7K-WW4VD-3MRJO-ULRAH-HM2TZ-DJZDW"

    @Test fun v2CodeWorksOnAnyDevice() {
        assertEquals(LicenseCodec.Result.Valid(0), LicenseCodec.verify(v2Forever, dev, today, pub2))
        val other = dev.copyOf().also { it[0] = 0 }
        assertEquals(LicenseCodec.Result.Valid(0), LicenseCodec.verify(v2Forever, other, today, pub2))
    }

    @Test fun v2ExpiryIsEnforced() {
        assertEquals(LicenseCodec.Result.Valid(60000), LicenseCodec.verify(v2Expiring, dev, today, pub2))
        assertEquals(LicenseCodec.Result.Expired, LicenseCodec.verify(v2Expiring, dev, 60001, pub2))
    }

    @Test fun v2SignedByAnotherKeyIsRejected() {
        assertEquals(LicenseCodec.Result.BadSignature, LicenseCodec.verify(v2Forged, dev, today, pub2))
    }
}
