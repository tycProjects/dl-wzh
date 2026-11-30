package com.mayaai.assistant.messaging

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Opens the default SMS app with the number and text filled in (ACTION_SENDTO, no SEND_SMS permission needed).
 * The user must press Send; MAYA AI never claims the SMS was sent.
 */
@Singleton
class SmsMessenger @Inject constructor(@ApplicationContext private val context: Context) {
    fun openComposer(number: String, message: String?): Result<Unit> {
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number)))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (!message.isNullOrBlank()) intent.putExtra("sms_body", message)
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(MayaException(MayaError.AppMissing("SMS"), e))
        }
    }
}
