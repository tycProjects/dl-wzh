package com.example.menufreefire

import android.Manifest
import android.app.Activity
import android.app.WallpaperManager
import android.content.ContentUris
import android.content.pm.PackageManager
import android.database.Cursor
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import java.io.IOException
import kotlin.random.Random

class MainActivity : AppCompatActivity() {
    private lateinit var preview: ImageView
    private lateinit var status: TextView
    private var selectedUri: Uri? = null

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            if (hasImagePermission()) loadRandomImage()
            else status.text = "Chưa có quyền xem ảnh. Hãy cấp quyền để tiếp tục."
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildScreen()
        if (hasImagePermission()) loadRandomImage() else requestImagePermission()
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(28, 36, 28, 28)
            setBackgroundColor(0xFF101010.toInt())
        }

        val title = TextView(this).apply {
            text = "🔥 MENU FREE FIRE"
            textSize = 27f
            setTextColor(0xFFFF5A1F.toInt())
            gravity = Gravity.CENTER
        }
        root.addView(title, matchWrap())

        val subtitle = TextView(this).apply {
            text = "TỰ ĐỘNG CHỌN HÌNH NỀN"
            textSize = 14f
            setTextColor(0xFFFFB08A.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 10, 0, 22)
        }
        root.addView(subtitle, matchWrap())

        preview = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(0xFF292929.toInt())
            contentDescription = "Ảnh xem trước hình nền"
        }
        root.addView(preview, LinearLayout.LayoutParams(
            LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f
        ))

        status = TextView(this).apply {
            text = "Đang chuẩn bị..."
            textSize = 14f
            setTextColor(0xFFFFFFFF.toInt())
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 18)
        }
        root.addView(status, matchWrap())

        val applyButton = Button(this).apply {
            text = "ĐẶT LÀM HÌNH NỀN"
            setOnClickListener { applyWallpaper() }
        }
        root.addView(applyButton, matchWrap())

        val nextButton = Button(this).apply {
            text = "LẤY ẢNH KHÁC"
            setOnClickListener { loadRandomImage() }
        }
        root.addView(nextButton, matchWrap())

        val permissionButton = Button(this).apply {
            text = "CẤP / CẬP NHẬT QUYỀN ẢNH"
            setOnClickListener { requestImagePermission() }
        }
        root.addView(permissionButton, matchWrap())

        setContentView(root)
    }

    private fun matchWrap() = LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    )

    private fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= 34 -> arrayOf(
                Manifest.permission.READ_MEDIA_IMAGES,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED
            )
            Build.VERSION.SDK_INT >= 33 -> arrayOf(Manifest.permission.READ_MEDIA_IMAGES)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasImagePermission(): Boolean =
        requiredPermissions().any {
            ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
        }

    private fun requestImagePermission() {
        permissionLauncher.launch(requiredPermissions())
    }

    private fun loadRandomImage() {
        if (!hasImagePermission()) {
            requestImagePermission()
            return
        }

        val collection = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(MediaStore.Images.Media._ID)
        val ids = mutableListOf<Long>()

        try {
            contentResolver.query(
                collection, projection, null, null,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idColumn = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                while (cursor.moveToNext()) ids.add(cursor.getLong(idColumn))
            }
        } catch (e: SecurityException) {
            status.text = "Không thể đọc ảnh. Kiểm tra lại quyền truy cập."
            return
        }

        if (ids.isEmpty()) {
            selectedUri = null
            preview.setImageDrawable(null)
            status.text = "Không tìm thấy ảnh được cấp quyền."
            return
        }

        val id = ids[Random.nextInt(ids.size)]
        selectedUri = ContentUris.withAppendedId(collection, id)
        try {
            contentResolver.openInputStream(selectedUri!!)?.use {
                val bitmap = BitmapFactory.decodeStream(it)
                preview.setImageBitmap(bitmap)
                status.text = "Đã chọn ngẫu nhiên 1 ảnh. Xem trước rồi bấm đặt hình nền."
            } ?: run { status.text = "Không mở được ảnh này. Hãy thử ảnh khác." }
        } catch (e: Exception) {
            status.text = "Không tải được ảnh. Hãy thử lấy ảnh khác."
        }
    }

    private fun applyWallpaper() {
        val uri = selectedUri
        if (uri == null) {
            Toast.makeText(this, "Chưa có ảnh được chọn.", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val bitmap: Bitmap = contentResolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it)
            } ?: throw IOException("Không đọc được ảnh")

            WallpaperManager.getInstance(this).setBitmap(bitmap)
            status.text = "Đã đặt hình nền thành công!"
            Toast.makeText(this, "Đã đổi hình nền!", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            status.text = "Không thể đặt hình nền: ${e.localizedMessage ?: "loikhongxacdinh"}"
        }
    }
}
