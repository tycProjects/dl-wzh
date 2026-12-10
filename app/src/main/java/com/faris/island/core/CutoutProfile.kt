package com.faris.island.core

/**
 * Bentuk layar yang dipilih pengguna. Tiap profil menentukan ukuran capsule iPhone-style
 * (lebar x tinggi dalam dp) agar pas menutupi lubang kamera / notch.
 * AUTO mengikuti deteksi cutout perangkat.
 */
enum class CutoutProfile(val label: String, val width: Int, val height: Int) {
    AUTO("Otomatis", 170, 32),
    IPHONE("iPhone", 170, 32);

    companion object {
        fun fromName(name: String?): CutoutProfile =
            values().firstOrNull { it.name == name } ?: CutoutProfile.AUTO

        /** Ukuran (lebar, tinggi) dalam dp yang dipakai untuk profil ini. */
        /** Batas ukuran kapsul potret yang bisa diatur pengguna (dp). */
        const val PORTRAIT_WIDTH_MIN_DP = 88  // sama dengan lantai lebar kapsul di render
        const val PORTRAIT_WIDTH_MAX_DP = 260
        const val PORTRAIT_WIDTH_DEFAULT_DP = 170
        // Tinggi minimum 16 dp: sama dengan batas bawah tinggi kapsul di render (IslandRoot & drawWindowFixedHeightPx).
        const val PORTRAIT_HEIGHT_MIN_DP = 16
        const val PORTRAIT_HEIGHT_MAX_DP = 48
        const val PORTRAIT_HEIGHT_DEFAULT_DP = 32

        fun resolve(
            profile: CutoutProfile,
            detected: CutoutType,
            customWidth: Int,
            customHeight: Int
        ): Pair<Int, Int> {
            // AUTO dan IPHONE sama-sama memakai ukuran pengguna (dibatasi). Lubang kamera yang terdeteksi
            // tidak mengecilkan kapsul; resolve(profile, cutout, ...) tetap melebarkannya agar menutupi lubang.
            val w = customWidth.coerceIn(PORTRAIT_WIDTH_MIN_DP, PORTRAIT_WIDTH_MAX_DP)
            val h = customHeight.coerceIn(PORTRAIT_HEIGHT_MIN_DP, PORTRAIT_HEIGHT_MAX_DP)
            return w to h
        }

        /**
         * Size for the chosen profile, widened if needed so the capsule always covers the REAL
         * cutout reported by the panel (+8 dp margin each side). 
         */
        fun resolve(
            profile: CutoutProfile,
            cutout: CutoutInfo,
            density: Float,
            customWidth: Int,
            customHeight: Int
        ): Pair<Int, Int> {
            val base = resolve(profile, cutout.type, customWidth, customHeight)
            if (cutout.type == CutoutType.NONE || cutout.width <= 0 || density <= 0f) return base
            val needW = (cutout.width / density).toInt() + 16
            return maxOf(base.first, needW) to base.second
        }

        /**
         * Horizontal shift (dp) that moves the capsule onto an off-centre punch hole.
         * Zero for centred notches / iPhone-style islands, for no cutout.
         *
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
            if (profile != CutoutProfile.AUTO) return 0f
            if (cutout.type == CutoutType.NONE || cutout.width <= 0) return 0f
            val shift = (cutout.centerX - 0.5f) * screenWidthDp
            return if (kotlin.math.abs(shift) < 4f) 0f else shift
        }

        /**
         * Vertical shift (dp) so the capsule is vertically centred on a cutout that sits below
         * the very top edge (typical punch hole). Never negative: a notch touching the edge stays at 0.
         */
        fun autoShiftYDp(
            profile: CutoutProfile,
            cutout: CutoutInfo,
            density: Float,
            capsuleHeightDp: Int
        ): Float {
            if (profile != CutoutProfile.AUTO) return 0f
            if (cutout.type != CutoutType.PUNCH_HOLE || cutout.height <= 0 || density <= 0f) return 0f
            val centerDp = (cutout.top + cutout.bottom) / 2f / density
            return (centerDp - capsuleHeightDp / 2f).coerceAtLeast(0f)
        }
    }
}
