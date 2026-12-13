package com.smartapk.editor.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import com.smartapk.editor.databinding.ActivityListGenericBinding

class StoragePermissionsActivity : AppCompatActivity() {

    private lateinit var binding: ActivityListGenericBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityListGenericBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.tvTitle.text = "أذونات الوصول لكافة الملفات"
        binding.btnAction.visibility = View.VISIBLE
        binding.btnAction.text = "منح صلاحية الوصول لكافة الملفات"
        binding.tvOutput.visibility = View.VISIBLE

        binding.btnAction.attachBounceClick {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                startActivity(Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION, Uri.parse("package:$packageName")))
            } else {
                ActivityCompat.requestPermissions(this, arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE), 101)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val granted = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Environment.isExternalStorageManager()
        else ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
        binding.tvOutput.text = if (granted) "حالة الصلاحية: مفعّلة بالكامل ✓ (وصول كامل لكافة الملفات)" else "حالة الصلاحية: غير مفعّلة — اضغط الزر أعلاه لتفعيلها."
    }
}
