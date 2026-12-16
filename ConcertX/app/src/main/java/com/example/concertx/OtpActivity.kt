package com.example.concertx

import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.OnBackPressedCallback

class OtpActivity : BaseActivity() {
    private lateinit var codeInput: EditText
    private lateinit var resendText: TextView
    private lateinit var submitButton: Button
    private val handler = Handler(Looper.getMainLooper())

    private val refresh = object : Runnable {
        override fun run() {
            updateResend()
            handler.postDelayed(this, 500)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val challenge = OtpSession.current
        if (challenge == null) {
            finish()
            return
        }

        setContentView(R.layout.activity_otp)
        applyScreenInsets()
        codeInput = findViewById(R.id.otp_code)
        resendText = findViewById(R.id.resend_code)
        submitButton = findViewById(R.id.submit_otp)
        findViewById<TextView>(R.id.otp_description).text =
            getString(R.string.otp_description, challenge.phoneNumber)
        submitButton.setOnClickListener { verify() }
        resendText.setOnClickListener { resend() }
        findViewById<TextView>(R.id.cancel_otp).setOnClickListener { cancelOtp() }

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = cancelOtp()
        })
    }

    override fun onStart() {
        super.onStart()
        if (::resendText.isInitialized) handler.post(refresh)
    }

    override fun onStop() {
        handler.removeCallbacks(refresh)
        super.onStop()
    }

    private fun verify() {
        val input = codeInput.text.toString().trim()
        val challenge = OtpSession.current ?: return
        when {
            input.isEmpty() -> showMessage(R.string.otp_required)
            SystemClock.elapsedRealtime() >= challenge.expiresAt -> showMessage(R.string.otp_expired)
            input != challenge.code -> showMessage(R.string.otp_invalid)
            else -> {
                hideKeyboard()
                session.login(challenge.userId)
                OtpSession.clear()
                openHome()
            }
        }
    }

    private fun resend() {
        OtpSession.resend(this) completion@{ codeReady ->
            if (isFinishing || isDestroyed) return@completion
            if (codeReady) {
                codeInput.text.clear()
                if (OtpSession.current?.sendConfirmed == true) {
                    showMessage(R.string.otp_resent)
                }
            } else {
                showSmsError(OtpSession.lastError)
            }
            updateResend()
        }
        updateResend()
    }

    private fun updateResend() {
        val challenge = OtpSession.current ?: return
        val remaining = (challenge.resendAt - SystemClock.elapsedRealtime()).coerceAtLeast(0)
        resendText.isEnabled = !OtpSession.isSending && remaining == 0L &&
            challenge.resendCount < OtpSession.MAX_RESENDS
        submitButton.isEnabled = !OtpSession.isSending
        resendText.text = when {
            OtpSession.isSending -> getString(R.string.sending_code)
            remaining > 0L -> getString(R.string.otp_cooldown, (remaining + 999) / 1000)
            challenge.resendCount >= OtpSession.MAX_RESENDS -> getString(R.string.otp_resend_limit)
            else -> getString(R.string.resend_code)
        }
    }

    private fun cancelOtp() {
        if (!OtpSession.isSending) {
            OtpSession.clear()
            finish()
        }
    }
}
