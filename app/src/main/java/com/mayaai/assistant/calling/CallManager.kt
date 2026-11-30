package com.mayaai.assistant.calling

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.mayaai.assistant.network.MayaError
import com.mayaai.assistant.network.MayaException
import com.mayaai.assistant.utils.PermissionChecker
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

enum class CallMode { DIRECT_CALL, DIALER_OPENED }

/**
 * Uses only official intents. If CALL_PHONE is granted the call starts directly (ACTION_CALL) – this is only ever
 * reached after the user confirmed. Otherwise the dialer is opened with the number filled in (ACTION_DIAL) and the
 * user presses the call button. Answering incoming calls is NOT possible for non-default-dialer apps.
 */
@Singleton
class CallManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val permissions: PermissionChecker
) {
    fun placeCall(number: String): Result<CallMode> {
        val uri = Uri.fromParts("tel", number, null)
        return try {
            if (permissions.hasCallPhone()) {
                context.startActivity(Intent(Intent.ACTION_CALL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Result.success(CallMode.DIRECT_CALL)
            } else {
                context.startActivity(Intent(Intent.ACTION_DIAL, uri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                Result.success(CallMode.DIALER_OPENED)
            }
        } catch (e: ActivityNotFoundException) {
            Result.failure(MayaException(MayaError.AppMissing("Phone"), e))
        } catch (e: SecurityException) {
            Result.failure(MayaException(MayaError.Unknown("calling not permitted"), e))
        }
    }
}
