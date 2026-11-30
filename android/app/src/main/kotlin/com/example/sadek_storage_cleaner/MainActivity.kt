package com.example.sadek_storage_cleaner

import android.content.Intent
import android.os.Bundle
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import io.flutter.embedding.android.FlutterActivity
import io.flutter.embedding.engine.FlutterEngine
import io.flutter.plugin.common.MethodChannel

class MainActivity : FlutterActivity() {
    private val channelName = "sadek.cleaner/storage"

    override fun configureFlutterEngine(flutterEngine: FlutterEngine) {
        super.configureFlutterEngine(flutterEngine)
        MethodChannel(flutterEngine.dartExecutor.binaryMessenger, channelName)
            .setMethodCallHandler { call, result ->
                when (call.method) {
                    "getStorageStats" -> {
                        try {
                            val stat = StatFs(Environment.getDataDirectory().absolutePath)
                            val blockSize = stat.blockSizeLong
                            result.success(
                                mapOf(
                                    "totalBytes" to stat.blockCountLong * blockSize,
                                    "freeBytes" to stat.availableBlocksLong * blockSize
                                )
                            )
                        } catch (e: Exception) {
                            result.error("STORAGE_STATS", "Could not read storage statistics", null)
                        }
                    }
                    "openStorageSettings" -> {
                        try {
                            val intent = Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                            startActivity(intent)
                            result.success(null)
                        } catch (e: Exception) {
                            try {
                                startActivity(Intent(Settings.ACTION_SETTINGS))
                                result.success(null)
                            } catch (ex: Exception) {
                                result.error("SETTINGS", "Could not open Android settings", null)
                            }
                        }
                    }
                    else -> result.notImplemented()
                }
            }
    }
}
