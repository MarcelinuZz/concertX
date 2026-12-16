package com.example.concertx

import android.os.Bundle
import android.util.Patterns
import android.widget.Button
import android.widget.EditText
import android.widget.TextView

class RegisterActivity : BaseActivity() {
    private lateinit var usernameInput: EditText
    private lateinit var passwordInput: EditText
    private lateinit var emailInput: EditText
    private lateinit var phoneInput: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_register)
        applyScreenInsets()
        usernameInput = findViewById(R.id.register_username)
        passwordInput = findViewById(R.id.register_password)
        emailInput = findViewById(R.id.register_email)
        phoneInput = findViewById(R.id.register_phone)

        findViewById<Button>(R.id.register_button).setOnClickListener { register() }
        findViewById<TextView>(R.id.open_login).setOnClickListener { finish() }
    }

    private fun register() {
        val username = usernameInput.text.toString().trim()
        val password = passwordInput.text.toString()
        val email = emailInput.text.toString().trim()
        val phone = phoneInput.text.toString().trim()

        val error = when {
            username.isBlank() -> R.string.username_required
            password.isBlank() -> R.string.password_required
            email.isBlank() -> R.string.email_required
            phone.isBlank() -> R.string.phone_required
            database.usernameExists(username) -> R.string.username_taken
            password.length < 5 -> R.string.short_password
            !Patterns.EMAIL_ADDRESS.matcher(email).matches() -> R.string.invalid_email
            !phone.matches(Regex("[0-9]{10,13}")) -> R.string.invalid_phone
            else -> null
        }

        if (error != null) {
            showMessage(error)
        } else if (database.registerUser(username, password, email, phone)) {
            hideKeyboard()
            showMessage(R.string.register_success)
            finish()
        } else {
            showMessage(R.string.username_taken)
        }
    }
}
