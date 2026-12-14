# AI Screen Translator — Android

รุ่นพัฒนาต่อจาก Starter โดยเพิ่มหน้าชี้แจงการแชร์หน้าจอ, MediaProjection capture pipeline, OCR ภาษาจีน และหน้าต่างคำแปลลอยสำหรับดูอนิเมะจีน

## สิ่งที่เพิ่มในรุ่นนี้
- หน้าขออนุญาตแชร์หน้าจอพร้อมคำอธิบายก่อนเรียก Android system consent dialog
- โหมด Instant (อ่านภาพหน้าจอหนึ่งครั้ง) และ Live (ตรวจข้อความเป็นช่วง ๆ)
- MediaProjection + VirtualDisplay + ImageReader
- ML Kit Chinese OCR สำหรับข้อความจีน/ซับบนจอ
- Gemini API translation แบบส่งเฉพาะข้อความ OCR ไปแปลเป็นไทย
- หน้าต่างลอยด้านล่างสำหรับแสดงคำแปลขณะดูวิดีโอ
- ปุ่มหยุดการแชร์หน้าจอ
- ตั้งค่า Gemini API Key และชื่อโมเดลในแอป
- คำเตือนกรณีแอปวิดีโอป้องกันการจับภาพ (DRM / FLAG_SECURE)

## สร้าง APK ผ่าน GitHub Actions
โปรเจกต์มี workflow ที่ `.github/workflows/android-build.yml`
1. สร้าง repository ใหม่บน GitHub
2. อัปโหลดไฟล์ทั้งหมดใน ZIP นี้เข้า repository
3. เปิดแท็บ Actions และรอ workflow `Build Android APK` ทำงาน
4. เปิดผลการทำงานล่าสุด แล้วดาวน์โหลด artifact ชื่อ `AI-Screen-Translator-debug-apk`
5. แตก artifact แล้วติดตั้งไฟล์ APK บนอุปกรณ์ Android

หรือเปิดโฟลเดอร์โปรเจกต์ใน Android Studio ที่มี Android SDK และ JDK 17 แล้วสั่ง `gradle assembleDebug`

## การตั้งค่า AI
- เปิดแอป > ตั้งค่า Gemini API
- ใส่ Gemini API Key และชื่อโมเดลที่บัญชีของคุณใช้งานได้
- กดบันทึก แล้วเริ่มแชร์หน้าจอใหม่

API Key ในรุ่นต้นแบบเก็บใน SharedPreferences ของแอป ไม่ควรนำ APK ที่ตั้งค่า Key ส่วนตัวไว้แจกจ่ายสาธารณะ สำหรับผลิตภัณฑ์จริงควรใช้ backend proxy และระบบจัดการ secret ที่ปลอดภัยกว่า

## ข้อจำกัดที่ควรรู้
- ต้องกดอนุญาตแชร์หน้าจอผ่าน Android ทุกครั้งที่เริ่มเซสชัน
- ต้องอนุญาตแสดงทับแอปอื่น (Display over other apps) เพื่อให้ซับแปลลอยบนอนิเมะ
- บางแอปสตรีมมิง/เครื่องเล่นใช้ DRM หรือ FLAG_SECURE ทำให้ภาพที่จับได้เป็นสีดำหรือไม่สามารถอ่านซับได้ แอปนี้ไม่พยายามข้ามการป้องกันดังกล่าว
- OCR จะทำงานได้ดีเมื่อซับคมชัด มีขนาดเหมาะสม และไม่ถูกบัง
- Live mode ใช้การอ่านภาพเป็นช่วง ๆ ไม่ใช่การประมวลผลทุกเฟรม เพื่อประหยัดแบตเตอรี่และ API quota
- รุ่นนี้ยังต้องทดสอบบนอุปกรณ์จริงและตรวจสอบการ Build ก่อนเผยแพร่
