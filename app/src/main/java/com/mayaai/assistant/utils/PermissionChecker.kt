package com.mayaai.assistant.utils

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class PermissionChecker @Inject constructor(@ApplicationContext private val context: Context) {
    fun has(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    fun hasMic() = has(Manifest.permission.RECORD_AUDIO)
    fun hasContacts() = has(Manifest.permission.READ_CONTACTS)
    fun hasCamera() = has(Manifest.permission.CAMERA)
    fun hasCallPhone() = has(Manifest.permission.CALL_PHONE)
}
