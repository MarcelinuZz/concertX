package com.example.concertx

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.TextView
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import com.example.concertx.model.User

class LoginActivity : BaseActivity() {
    private lateinit var usernameInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var loginButton: Button
    private var pendingUserId = -1L
    private var waitingForSms = false
    private val handler = Handler(Looper.getMainLooper())

    private val checkSms = object : Runnable {
        override fun run() {
            if (!waitingForSms || isFinishing) return
            if (OtpSession.isSending) {
                handler.postDelayed(this, 250)
                return
            }

            waitingForSms = false
            loginButton.isEnabled = true
            loginButton.setText(R.string.log_in)
            if (OtpSession.current != null) {
                startActivity(Intent(this@LoginActivity, OtpActivity::class.java))
            } else {
                showSmsError(OtpSession.lastError)
            }
        }
    }

    private val requestSmsPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val user = database.getUser(pendingUserId)
        pendingUserId = -1L
        if (granted && user != null) {
            sendCode(user)
        } else {
            loginButton.isEnabled = true
            showSmsError(getString(R.string.sms_permission))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (database.getUser(session.getUserId()) != null) {
            openHome()
            return
        }

        setContentView(R.layout.activity_login)
        applyScreenInsets()
        usernameInput = findViewById(R.id.login_username)
        passwordInput = findViewById(R.id.login_password)
        loginButton = findViewById(R.id.login_button)
        pendingUserId = savedInstanceState?.getLong("pendingUserId", -1L) ?: -1L
        waitingForSms = savedInstanceState?.getBoolean("waitingForSms") ?: false
        loginButton.isEnabled = pendingUserId == -1L && !waitingForSms
        if (waitingForSms) loginButton.setText(R.string.sending_code)

        loginButton.setOnClickListener { login() }
        findViewById<TextView>(R.id.open_register).setOnClickListener {
            if (!waitingForSms) startActivity(Intent(this, RegisterActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()
        if (waitingForSms) handler.post(checkSms)
    }

    override fun onPause() {
        handler.removeCallbacks(checkSms)
        super.onPause()
    }

    private fun login() {
        val username = usernameInput.text.toString().trim()
        val password = passwordInput.text.toString()
        if (username.isBlank()) {
            showMessage(R.string.username_required)
            return
        }
        if (password.isBlank()) {
            showMessage(R.string.password_required)
            return
        }

        val user = database.authenticateUser(username, password)
        if (user == null) {
            showMessage(R.string.invalid_login)
            return
        }

        hideKeyboard()
        loginButton.isEnabled = false
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.SEND_SMS)
            == PackageManager.PERMISSION_GRANTED) {
            sendCode(user)
        } else {
            pendingUserId = user.userId
            requestSmsPermission.launch(Manifest.permission.SEND_SMS)
        }
    }

    private fun sendCode(user: User) {
        waitingForSms = true
        loginButton.setText(R.string.sending_code)
        OtpSession.start(this, user)
        handler.removeCallbacks(checkSms)
        handler.post(checkSms)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putLong("pendingUserId", pendingUserId)
        outState.putBoolean("waitingForSms", waitingForSms)
        super.onSaveInstanceState(outState)
    }
}
