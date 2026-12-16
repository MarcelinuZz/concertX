package com.example.concertx

import android.content.Context
import com.android.volley.DefaultRetryPolicy
import com.android.volley.Request
import com.android.volley.toolbox.JsonArrayRequest
import com.android.volley.toolbox.Volley
import com.example.concertx.model.Concert
import org.json.JSONException

class ConcertService(context: Context) {
    private val queue = Volley.newRequestQueue(context.applicationContext)

    fun getConcerts(onSuccess: (List<Concert>) -> Unit, onError: () -> Unit) {
        val request = JsonArrayRequest(Request.Method.GET, CONCERT_URL, null, { response ->
            try {
                val concerts = ArrayList<Concert>()
                for (index in 0 until response.length()) {
                    val item = response.getJSONObject(index)
                    concerts.add(Concert(item.getLong("concertId"), item.getString("title"),
                        item.getString("artist"), item.getString("venue"), item.getString("city"),
                        item.getDouble("latitude"), item.getDouble("longitude"),
                        item.getString("date"), item.getLong("price"), item.getString("image"),
                        item.getString("description"), item.getInt("stock")))
                }
                onSuccess(concerts)
            } catch (_: JSONException) {
                onError()
            }
        }, { onError() })
        request.setShouldCache(false)
        request.retryPolicy = DefaultRetryPolicy(10_000, 1, 1f)
        queue.add(request)
    }

    fun close() {
        queue.stop()
    }

    companion object {
        private const val CONCERT_URL =
            "https://gist.githubusercontent.com/axelkrnwn/31139c9cfee4aca4acee3a36907a8c7e/raw/f4be1d6783d4331363e92b1bc450bf77259ea07c/concertx.json"
    }
}
