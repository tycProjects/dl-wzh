package com.mayaai.assistant.messaging

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import com.mayaai.assistant.settings.AppSettings
import com.mayaai.assistant.utils.PhoneNumberNormalizer
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Prepares a message for the user to send. Neither WhatsApp nor Android offers a public API for silent sending,
 * so the user ALWAYS has to press Send - MAYA AI never says a message was sent.
 *  - WhatsApp: official https://wa.me/ link with pre-filled text.
 *  - SMS: ACTION_SENDTO smsto: intent that opens the default messaging app with the text filled in.
 */
@Singleton
class WhatsAppMessenger @Inject constructor(
    @ApplicationContext private val context: Context,
    private val settings: AppSettings,
) {
    fun openChat(number: String, message: String?): Result<Unit> {
        val digits = PhoneNumberNormalizer.toInternational(number, settings.value.defaultCountryCode)
        if (digits.isEmpty()) {
            return Result.failure(MayaException(MayaError.Unknown("contact has no usable phone number")))
        }
        val link = buildString {
            append("https://wa.me/").append(digits)
            if (!message.isNullOrBlank()) append("?text=").append(Uri.encode(message))
        }
        val packages = listOf("com.whatsapp", "com.whatsapp.w4b", null)
        for (pkg in packages) {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(link)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (pkg != null) intent.setPackage(pkg)
            try {
                context.startActivity(intent)
                return Result.success(Unit)
            } catch (e: ActivityNotFoundException) {
                // try the next target (WhatsApp Business, then any browser)
            }
        }
        return Result.failure(MayaException(MayaError.AppMissing("WhatsApp")))
    }

    fun openSms(number: String, message: String?): Result<Unit> {
        val digits = PhoneNumberNormalizer.digitsOnly(number)
        if (digits.isEmpty()) {
            return Result.failure(MayaException(MayaError.Unknown("contact has no usable phone number")))
        }
        val intent = Intent(Intent.ACTION_SENDTO, Uri.parse("smsto:" + Uri.encode(number.trim())))
            .putExtra("sms_body", message.orEmpty())
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return try {
            context.startActivity(intent)
            Result.success(Unit)
        } catch (e: ActivityNotFoundException) {
            Result.failure(MayaException(MayaError.AppMissing("SMS app"), e))
        }
    }
}
