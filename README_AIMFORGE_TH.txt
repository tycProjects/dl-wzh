AimForge Web2Apk - Android Studio Project

เวอร์ชันปรับปรุงจากโปรเจกต์เดิม
- คงระบบแต่ง/แสดง Crosshair และนำเข้ารูปเดิม
- ปุ่มลอยบนหน้าจอ ลากย้ายตำแหน่งได้
- แตะ FOV บนปุ่มลอยเพื่อเปิด/ปิดแผงควบคุม
- แผงควบคุมลอยลากย้ายได้จากแถบหัวข้อ
- ปรับขนาดวงกลม FOV ได้ทันทีด้วยแถบเลื่อน (80-500 dp)
- ซ่อน/แสดงวงกลม FOV ได้
- วงกลม FOV เป็นเพียงกราฟิกโปร่งใสบนหน้าจอ ไม่ตรวจจับเป้าหมาย ไม่ล็อกเป้า และไม่ส่งคำสั่งให้เกม

วิธีเปิดโปรเจกต์
1. แตกไฟล์ ZIP
2. เปิดโฟลเดอร์โปรเจกต์ด้วย Android Studio
3. รอ Gradle Sync
4. Build > Build APK(s)
5. ติดตั้ง APK ที่ได้บนอุปกรณ์ Android และอนุญาตแสดงทับแอปอื่น

หมายเหตุ: ไฟล์นี้เป็นซอร์สโปรเจกต์ Android Studio ไม่ใช่ APK ที่คอมไพล์แล้ว การสร้าง APK ต้องใช้ Android Studio/Android SDK

สร้าง APK ผ่าน GitHub Actions (ใช้มือถือได้)
1. สร้าง Repository ใหม่บน GitHub แล้วอัปโหลด/แตกไฟล์ทั้งหมดใน ZIP นี้เข้า Repository
2. เปิดแท็บ Actions และเลือก Build AimForge APK (หรือรอให้ workflow ทำงานหลัง push)
3. เมื่อเสร็จ เปิดรายการ workflow ล่าสุด แล้วดาวน์โหลด Artifact ชื่อ AimForge-debug-apk
4. แตก Artifact เพื่อรับไฟล์ APK

หมายเหตุ: ต้องให้ GitHub Actions ทำงานได้และอนุญาต Actions ใน Repository ก่อน
