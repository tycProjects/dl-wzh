package com.example.model

enum class CrosshairStyle(
    val displayName: String,
    val subtitle: String
) {
    TACTICAL_CROSS("กากบาทโปร", "คมชัด แม่นยำทุกช็อต"),
    RED_DOT("จุดเรดดอท", "จุดเล็ก ลากหัวไม่บังเป้า"),
    CYBER_CIRCLE("วงกลมไซเบอร์", "วงแหวนพร้อมขีดบอกระยะ"),
    DELTA_CHEVRON("สามเหลี่ยม FF", "หัวลูกศรสไตล์ Free Fire"),
    SNIPER_MILDOT("สไนเปอร์", "เส้นเล็งสเกลระยะไกล"),
    NEON_DIAMOND("เพชรนีออน", "กรอบเพชรสะดุดตา"),
    TRI_BEAM("สามแฉก", "ศูนย์เล็งสามทิศล้ำสมัย"),
    HOLO_RING("โฮโลแกรม", "วงแหวนคู่พร้อมจุดกลาง"),
    CUSTOM_IMAGE("เป้าจากรูปภาพ", "ใช้รูปเป้าหมายที่นำเข้าเอง")
}

enum class SoundEffectPack(
    val displayName: String,
    val description: String
) {
    CYBER_DING("ติ๊งไซเบอร์", "เสียงติ๊งใสกังวาน (ค่าแนะนำ)"),
    TACTICAL_LOCK("ล็อกเป้าทหาร", "เสียงติ๊ดคู่สไตล์สโคปล็อกเป้า"),
    LASER_PULSE("เลเซอร์พลาสมา", "เสียงคลื่นพลังงานเปิด/ปิด"),
    MECH_CLICK("สวิตช์กลไก", "เสียงคลิกคมชัดหนักแน่น"),
    ARCADE_CHIME("อาร์เคด 8-Bit", "เสียงซินธ์เกมย้อนยุคสุดเท่"),
    SILENT("ปิดเสียง", "สลับเปิด/ปิดแบบเงียบ")
}

enum class BgRemovalMode(
    val displayName: String,
    val description: String
) {
    SMART_AUTO("ตัดพื้นหลังอัตโนมัติ", "ตรวจจับขอบและพื้นหลังให้อัตโนมัติ"),
    WHITE_BG("ตัดพื้นหลังสีขาว", "เหมาะกับรูปจาก Google พื้นหลังขาว"),
    BLACK_BG("ตัดพื้นหลังสีดำ", "เหมาะกับรูปเรืองแสงพื้นหลังดำ"),
    NONE("ไม่ตัดพื้นหลัง", "ใช้ภาพเดิม (เช่น PNG โปร่งใส)")
}

data class CustomCrosshairItem(
    val id: String,
    val name: String,
    val filePath: String,
    val bgRemovalMode: BgRemovalMode,
    val threshold: Int,
    val createdAt: Long
)

data class SequenceEntry(
    val id: String,
    val label: String,
    val style: CrosshairStyle,
    val customItemId: String? = null,
    val colorArgb: Long = 0xFF00F0FF
)

data class CrosshairConfig(
    val activeStyle: CrosshairStyle = CrosshairStyle.TACTICAL_CROSS,
    val activeCustomId: String? = null,
    val colorArgb: Long = 0xFF00F0FF,
    val sizeDp: Float = 38f,
    val thicknessDp: Float = 2.6f,
    val gapDp: Float = 6f,
    val opacity: Float = 0.95f,
    val showCenterDot: Boolean = true,
    val showGlow: Boolean = true,
    val showOutline: Boolean = true,
    val pulseAnimation: Boolean = false,
    val offsetX: Int = 0,
    val offsetY: Int = 0,
    val soundPack: SoundEffectPack = SoundEffectPack.CYBER_DING,
    val soundVolume: Float = 0.85f,
    val autoMinimizeOnLaunch: Boolean = true,
    val floatingButtonScale: Float = 1.0f,
    val isServiceRunning: Boolean = false,
    val isCrosshairVisible: Boolean = true,
    val customItems: List<CustomCrosshairItem> = emptyList(),
    val sequence: List<SequenceEntry> = defaultSequence(),
    val sequenceIndex: Int = 0
) {
    companion object {
        fun defaultSequence(): List<SequenceEntry> = listOf(
            SequenceEntry(
                id = "seq_default_1",
                label = "กากบาทโปร (ไซอัน)",
                style = CrosshairStyle.TACTICAL_CROSS,
                colorArgb = 0xFF00F0FF
            ),
            SequenceEntry(
                id = "seq_default_2",
                label = "จุดเรดดอท (แดง)",
                style = CrosshairStyle.RED_DOT,
                colorArgb = 0xFFFF3B5C
            ),
            SequenceEntry(
                id = "seq_default_3",
                label = "สามเหลี่ยม FF (ทอง)",
                style = CrosshairStyle.DELTA_CHEVRON,
                colorArgb = 0xFFFFB800
            )
        )
    }
}
