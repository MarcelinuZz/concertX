package com.example.concertx

import android.content.Context

class Session(context: Context) {
    private val preferences = context.getSharedPreferences("concertx_session", Context.MODE_PRIVATE)

    fun getUserId(): Long = preferences.getLong("user_id", -1L)

    fun login(userId: Long) {
        preferences.edit().putLong("user_id", userId).apply()
    }

    fun logout() {
        preferences.edit().remove("user_id").apply()
    }
}
