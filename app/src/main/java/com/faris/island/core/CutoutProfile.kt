package com.faris.island.core

/**
 * Bentuk layar yang dipilih pengguna. Tiap profil menentukan ukuran capsule iPhone-style
 * (lebar x tinggi dalam dp) agar pas menutupi lubang kamera / notch.
 * AUTO mengikuti deteksi cutout perangkat, CUSTOM memakai nilai slider.
 */
enum class CutoutProfile(val label: String, val width: Int, val height: Int) {
    AUTO("Otomatis", 170, 32),
    // STAGE 74: default iPhone-style island: 170 x 32 dp.
    IPHONE("iPhone", 170, 32),
    PUNCH_HOLE("Punch hole", 110, 34),
    WATERDROP("Waterdrop", 124, 36),
    WIDE_NOTCH("Notch lebar", 176, 34),
    CUSTOM("Kustom", 170, 32);

    companion object {
        fun fromName(name: String?): CutoutProfile =
            values().firstOrNull { it.name == name } ?: CutoutProfile.AUTO

        /** Ukuran (lebar, tinggi) dalam dp yang dipakai untuk profil ini. */
        fun resolve(
            profile: CutoutProfile,
            detected: CutoutType,
            customWidth: Int,
            customHeight: Int
        ): Pair<Int, Int> = when (profile) {
            CutoutProfile.CUSTOM -> customWidth to customHeight
            // AUTO selalu memakai pil gaya iPhone (170x32 dp). Ukuran lubang kamera yang terdeteksi tidak lagi
            // mengecilkan kapsul; resolve(profile, cutout, ...) tetap melebarkannya agar menutupi lubang.
            CutoutProfile.AUTO -> CutoutProfile.IPHONE.width to CutoutProfile.IPHONE.height
            else -> profile.width to profile.height
        }

        /**
         * Size for the chosen profile, widened if needed so the capsule always covers the REAL
         * cutout reported by the panel (+8 dp margin each side). CUSTOM stays fully manual.
         */
        fun resolve(
            profile: CutoutProfile,
            cutout: CutoutInfo,
            density: Float,
            customWidth: Int,
            customHeight: Int
        ): Pair<Int, Int> {
            val base = resolve(profile, cutout.type, customWidth, customHeight)
            if (profile == CUSTOM || cutout.type == CutoutType.NONE || cutout.width <= 0 || density <= 0f) return base
            val needW = (cutout.width / density).toInt() + 16
            return maxOf(base.first, needW) to base.second
        }

        /**
         * Horizontal shift (dp) that moves the capsule onto an off-centre punch hole.
         * Zero for centred notches / iPhone-style islands, for no cutout and for CUSTOM.
         *
         * STAGE173 (Samsung Exynos fix): the automatic shift only applies to profiles that
         * FOLLOW the device geometry — AUTO (and PUNCH_HOLE, which explicitly targets the
         * camera hole). Fixed-shape profiles (iPhone island, waterdrop, wide notch) are
         * user-chosen positions: the window used to be dragged onto the detected hole even
         * when the user picked one of them, which shifted the "normal capsule" away from the
         * screen top on devices whose punch hole is detected (One UI reports it reliably).
         */
        fun autoShiftDp(
            profile: CutoutProfile,
            cutout: CutoutInfo,
            screenWidthDp: Int
        ): Float {
            if (profile != CutoutProfile.AUTO && profile != CutoutProfile.PUNCH_HOLE) return 0f
            if (cutout.type == CutoutType.NONE || cutout.width <= 0) return 0f
            val shift = (cutout.centerX - 0.5f) * screenWidthDp
            return if (kotlin.math.abs(shift) < 4f) 0f else shift
        }

        /**
         * Vertical shift (dp) so the capsule is vertically centred on a cutout that sits below
         * the very top edge (typical punch hole). Never negative: a notch touching the edge stays at 0.
         * STAGE173: same profile gating as [autoShiftDp] — only AUTO / PUNCH_HOLE follow the hole.
         */
        fun autoShiftYDp(
            profile: CutoutProfile,
            cutout: CutoutInfo,
            density: Float,
            capsuleHeightDp: Int
        ): Float {
            if (profile != CutoutProfile.AUTO && profile != CutoutProfile.PUNCH_HOLE) return 0f
            if (cutout.type != CutoutType.PUNCH_HOLE || cutout.height <= 0 || density <= 0f) return 0f
            val centerDp = (cutout.top + cutout.bottom) / 2f / density
            return (centerDp - capsuleHeightDp / 2f).coerceAtLeast(0f)
        }
    }
}
