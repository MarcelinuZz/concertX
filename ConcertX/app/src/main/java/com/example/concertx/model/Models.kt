package com.example.concertx.model

data class User(
    val userId: Long,
    val username: String,
    val email: String,
    val phoneNumber: String
)

data class Concert(
    val concertId: Long,
    val title: String,
    val artist: String,
    val venue: String,
    val city: String,
    val latitude: Double,
    val longitude: Double,
    val date: String,
    val price: Long,
    val image: String,
    val description: String,
    val stock: Int
)

data class TicketTransaction(
    val transactionId: Long,
    val title: String,
    val venue: String,
    val date: String,
    val image: String,
    val quantity: Int
)

enum class TicketResult {
    SUCCESS, NOT_ENOUGH_STOCK, NOT_FOUND
}
