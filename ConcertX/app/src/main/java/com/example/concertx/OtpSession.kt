package com.example.concertx

import android.app.Activity
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.telephony.SmsManager
import android.telephony.SubscriptionManager
import androidx.core.content.ContextCompat
import com.example.concertx.model.User
import java.security.SecureRandom
import java.util.Locale

object OtpSession {
    const val MAX_RESENDS = 3
    private const val EXPIRY = 180_000L
    private const val COOLDOWN = 30_000L
    private const val SEND_TIMEOUT = 45_000L
    private val random = SecureRandom()
    private val handler = Handler(Looper.getMainLooper())
    var current: Challenge? = null
        private set
    var isSending = false
        private set
    var lastError: String? = null
        private set

    data class Challenge(
        val userId: Long,
        val phoneNumber: String,
        val code: String,
        val expiresAt: Long,
        val sendConfirmed: Boolean = false,
        val resendAt: Long = 0,
        val resendCount: Int = 0
    )

    fun start(context: Context, user: User) {
        if (isSending) return
        current = null
        send(context, Challenge(user.userId, user.phoneNumber, nextCode(), 0)) {}
    }

    fun resend(context: Context, onCodeReady: (Boolean) -> Unit) {
        val challenge = current ?: return
        val now = SystemClock.elapsedRealtime()
        if (isSending || challenge.resendCount >= MAX_RESENDS || now < challenge.resendAt) return

        val attempt = challenge.copy(resendAt = now + COOLDOWN, resendCount = challenge.resendCount + 1)
        current = attempt
        var code = nextCode()
        while (code == challenge.code) code = nextCode()
        send(context, attempt.copy(code = code), onCodeReady)
    }

    fun clear() {
        current = null
        lastError = null
    }

    private fun nextCode(): String = String.format(Locale.US, "%06d", random.nextInt(1_000_000))

    private fun send(context: Context, challenge: Challenge, onCodeReady: (Boolean) -> Unit) {
        val app = context.applicationContext
        val attemptedAt = SystemClock.elapsedRealtime()
        val action = app.packageName + ".SMS_SENT"
        val resultIntent = PendingIntent.getBroadcast(app, 0, Intent(action).setPackage(app.packageName),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_ONE_SHOT or PendingIntent.FLAG_CANCEL_CURRENT)
        var finished = false
        var subscriptionId = SubscriptionManager.INVALID_SUBSCRIPTION_ID
        lateinit var receiver: BroadcastReceiver
        lateinit var timeout: Runnable

        fun complete(error: String? = null, sendConfirmed: Boolean = false) {
            if (finished) return
            finished = true
            handler.removeCallbacks(timeout)
            app.unregisterReceiver(receiver)
            resultIntent.cancel()
            lastError = error
            isSending = false
            if (error == null) {
                val sentAt = if (sendConfirmed) SystemClock.elapsedRealtime() else attemptedAt
                current = challenge.copy(expiresAt = sentAt + EXPIRY, sendConfirmed = sendConfirmed)
            }
            onCodeReady(error == null)
        }

        receiver = object : BroadcastReceiver() {
            override fun onReceive(context: Context, intent: Intent) {
                when (val status = resultCode) {
                    Activity.RESULT_OK -> complete(sendConfirmed = true)
                    SmsManager.RESULT_RIL_SMS_SEND_FAIL_RETRY,
                    SmsManager.RESULT_SMS_SEND_RETRY_FAILED,
                    SmsManager.RESULT_SMS_SEND_FAILED_AFTER_MAX_RETRY -> complete()
                    else -> complete(sendError(app, status, subscriptionId))
                }
            }
        }
        timeout = Runnable { complete() }
        ContextCompat.registerReceiver(app, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)
        lastError = null
        isSending = true
        handler.postDelayed(timeout, SEND_TIMEOUT)

        try {
            subscriptionId = SubscriptionManager.getDefaultSmsSubscriptionId()
            val manager = smsManager(app, subscriptionId)
            if (manager == null) {
                complete(app.getString(R.string.sms_device_unavailable))
                return
            }
            manager.sendTextMessage(challenge.phoneNumber, null,
                "Your ConcertX verification code is ${challenge.code}. It expires in 3 minutes.",
                resultIntent, null)
        } catch (_: SecurityException) {
            complete(app.getString(R.string.sms_permission))
        } catch (_: IllegalArgumentException) {
            complete(app.getString(R.string.sms_invalid_destination))
        } catch (_: UnsupportedOperationException) {
            complete(app.getString(R.string.sms_device_unavailable))
        } catch (_: RuntimeException) {
            complete(app.getString(R.string.sms_failed))
        }
    }

    @Suppress("DEPRECATION")
    private fun smsManager(context: Context, subscriptionId: Int): SmsManager? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(SmsManager::class.java) ?: return null
            return if (subscriptionId >= 0) manager.createForSubscriptionId(subscriptionId) else manager
        }

        return if (subscriptionId >= 0) {
            SmsManager.getSmsManagerForSubscriptionId(subscriptionId)
        } else {
            SmsManager.getDefault()
        }
    }

    private fun sendError(context: Context, code: Int, subscriptionId: Int): String {
        val message = when (code) {
            SmsManager.RESULT_ERROR_RADIO_OFF,
            SmsManager.RESULT_RADIO_NOT_AVAILABLE,
            SmsManager.RESULT_RIL_RADIO_NOT_AVAILABLE -> R.string.sms_radio_off
            SmsManager.RESULT_ERROR_NO_SERVICE,
            SmsManager.RESULT_RIL_NETWORK_NOT_READY -> R.string.sms_no_service
            SmsManager.RESULT_RIL_SIM_ABSENT -> R.string.sms_select_sim
            SmsManager.RESULT_ERROR_LIMIT_EXCEEDED,
            SmsManager.RESULT_RIL_REQUEST_RATE_LIMITED -> R.string.sms_rate_limited
            SmsManager.RESULT_ERROR_FDN_CHECK_FAILURE,
            SmsManager.RESULT_NETWORK_REJECT,
            SmsManager.RESULT_RIL_NETWORK_REJECT -> R.string.sms_rejected
            SmsManager.RESULT_ERROR_GENERIC_FAILURE ->
                if (subscriptionId < 0) R.string.sms_select_sim else null
            else -> null
        }

        return if (message == null) {
            context.getString(R.string.sms_failed_code, code)
        } else {
            context.getString(message)
        }
    }
}
