package com.example.concertx

import android.widget.ImageView
import java.text.NumberFormat
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.util.Locale

object ConcertDisplay {
    private val dateFormat = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH)

    fun date(value: String): String {
        return try {
            LocalDate.parse(value).format(dateFormat)
        } catch (_: DateTimeParseException) {
            value
        }
    }

    fun price(value: Long): String {
        val number = NumberFormat.getIntegerInstance(Locale.forLanguageTag("id-ID"))
        return "Rp " + number.format(value)
    }

    fun poster(view: ImageView, image: String, title: String) {
        val drawable = when (image.lowercase(Locale.ROOT)) {
            "lany" -> R.drawable.lany
            "niki" -> R.drawable.niki
            "tulus" -> R.drawable.tulus
            else -> R.drawable.ic_concertx
        }
        view.setImageResource(drawable)
        view.contentDescription = view.context.getString(R.string.poster_description, title)
    }
}
