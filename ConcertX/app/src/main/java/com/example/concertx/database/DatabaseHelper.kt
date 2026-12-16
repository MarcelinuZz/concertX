package com.example.concertx.database

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import android.database.sqlite.SQLiteStatement
import android.util.Base64
import com.example.concertx.model.Concert
import com.example.concertx.model.TicketResult
import com.example.concertx.model.TicketTransaction
import com.example.concertx.model.User
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

class DatabaseHelper(context: Context) :
    SQLiteOpenHelper(context.applicationContext, "concertx.db", null, 1) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.setForeignKeyConstraintsEnabled(true)
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL("""
            CREATE TABLE Users (
                UserID INTEGER PRIMARY KEY AUTOINCREMENT,
                Email TEXT NOT NULL,
                Username TEXT NOT NULL COLLATE NOCASE UNIQUE,
                PhoneNumber TEXT NOT NULL,
                Password TEXT NOT NULL
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE Concerts (
                ConcertID INTEGER PRIMARY KEY,
                Title TEXT NOT NULL,
                Artist TEXT NOT NULL,
                Venue TEXT NOT NULL,
                City TEXT NOT NULL,
                Latitude REAL NOT NULL,
                Longitude REAL NOT NULL,
                Date TEXT NOT NULL,
                Price INTEGER NOT NULL CHECK (Price >= 0),
                Image TEXT NOT NULL,
                Description TEXT NOT NULL,
                Stock INTEGER NOT NULL CHECK (Stock >= 0)
            )
        """.trimIndent())

        db.execSQL("""
            CREATE TABLE "Transaction" (
                TransactionID INTEGER PRIMARY KEY AUTOINCREMENT,
                UserId INTEGER NOT NULL REFERENCES Users(UserID),
                ConcertId INTEGER NOT NULL REFERENCES Concerts(ConcertID),
                Quantity INTEGER NOT NULL CHECK (Quantity > 0)
            )
        """.trimIndent())
        db.execSQL("""CREATE INDEX transaction_user ON "Transaction" (UserId)""")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit

    fun usernameExists(username: String): Boolean {
        return readableDatabase.rawQuery(
            "SELECT UserID FROM Users WHERE Username = ?", arrayOf(username)
        ).use { it.moveToFirst() }
    }

    fun registerUser(username: String, password: String, email: String, phone: String): Boolean {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val hash = passwordHash(password, salt)
        val values = ContentValues().apply {
            put("Username", username)
            put("Password", Base64.encodeToString(salt, Base64.NO_WRAP) + "." +
                Base64.encodeToString(hash, Base64.NO_WRAP))
            put("Email", email)
            put("PhoneNumber", phone)
        }
        return writableDatabase.insertWithOnConflict(
            "Users", null, values, SQLiteDatabase.CONFLICT_IGNORE
        ) != -1L
    }

    fun authenticateUser(username: String, password: String): User? {
        return readableDatabase.rawQuery(
            "SELECT * FROM Users WHERE Username = ?", arrayOf(username)
        ).use { cursor ->
            if (!cursor.moveToFirst()) return@use null
            val stored = cursor.text("Password").split('.')
            val salt = Base64.decode(stored[0], Base64.NO_WRAP)
            val expected = Base64.decode(stored[1], Base64.NO_WRAP)
            if (MessageDigest.isEqual(expected, passwordHash(password, salt))) {
                readUser(cursor)
            } else {
                null
            }
        }
    }

    fun getUser(userId: Long): User? {
        return readableDatabase.rawQuery(
            "SELECT * FROM Users WHERE UserID = ?", arrayOf(userId.toString())
        ).use { if (it.moveToFirst()) readUser(it) else null }
    }

    private fun passwordHash(password: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        return try {
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
    }

    private fun readUser(cursor: Cursor): User {
        return User(cursor.long("UserID"), cursor.text("Username"),
            cursor.text("Email"), cursor.text("PhoneNumber"))
    }

    fun saveConcerts(concerts: List<Concert>) {
        val db = writableDatabase
        db.beginTransaction()
        try {
            for (concert in concerts) {
                val values = ContentValues().apply {
                    put("ConcertID", concert.concertId)
                    put("Title", concert.title)
                    put("Artist", concert.artist)
                    put("Venue", concert.venue)
                    put("City", concert.city)
                    put("Latitude", concert.latitude)
                    put("Longitude", concert.longitude)
                    put("Date", concert.date)
                    put("Price", concert.price)
                    put("Image", concert.image)
                    put("Description", concert.description)
                    put("Stock", concert.stock)
                }
                if (db.insertWithOnConflict("Concerts", null, values,
                        SQLiteDatabase.CONFLICT_IGNORE) == -1L) {
                    values.remove("Stock")
                    db.update("Concerts", values, "ConcertID = ?", arrayOf(concert.concertId.toString()))
                }
            }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun getConcerts(keyword: String = ""): List<Concert> {
        val match = "%" + keyword.replace("\\", "\\\\")
            .replace("%", "\\%").replace("_", "\\_") + "%"
        return readableDatabase.rawQuery(
            """
            SELECT * FROM Concerts
            WHERE Title LIKE ? ESCAPE '\' OR Artist LIKE ? ESCAPE '\' OR City LIKE ? ESCAPE '\'
            ORDER BY ConcertID
            """.trimIndent(),
            arrayOf(match, match, match)
        ).use { cursor ->
            val concerts = ArrayList<Concert>()
            while (cursor.moveToNext()) concerts.add(readConcert(cursor))
            concerts
        }
    }

    fun getConcert(concertId: Long): Concert? {
        return readableDatabase.rawQuery(
            "SELECT * FROM Concerts WHERE ConcertID = ?", arrayOf(concertId.toString())
        ).use { if (it.moveToFirst()) readConcert(it) else null }
    }

    private fun readConcert(cursor: Cursor): Concert {
        return Concert(cursor.long("ConcertID"), cursor.text("Title"), cursor.text("Artist"),
            cursor.text("Venue"), cursor.text("City"), cursor.double("Latitude"),
            cursor.double("Longitude"), cursor.text("Date"), cursor.long("Price"),
            cursor.text("Image"), cursor.text("Description"), cursor.int("Stock"))
    }

    fun getTransactions(userId: Long): List<TicketTransaction> {
        return readableDatabase.rawQuery(
            """
            SELECT T.TransactionID, C.Title, C.Venue, C.Date, C.Image, T.Quantity
            FROM "Transaction" T JOIN Concerts C ON T.ConcertId = C.ConcertID
            WHERE T.UserId = ? ORDER BY T.TransactionID DESC
            """.trimIndent(),
            arrayOf(userId.toString())
        ).use { cursor ->
            val transactions = ArrayList<TicketTransaction>()
            while (cursor.moveToNext()) {
                transactions.add(TicketTransaction(cursor.long("TransactionID"),
                    cursor.text("Title"), cursor.text("Venue"), cursor.text("Date"),
                    cursor.text("Image"), cursor.int("Quantity")))
            }
            transactions
        }
    }

    fun buyTickets(userId: Long, concertId: Long, quantity: Int): TicketResult {
        require(quantity > 0)
        val db = writableDatabase
        db.beginTransaction()
        try {
            if (!changeStock(db, concertId, -quantity)) return TicketResult.NOT_ENOUGH_STOCK
            val values = ContentValues().apply {
                put("UserId", userId)
                put("ConcertId", concertId)
                put("Quantity", quantity)
            }
            db.insertOrThrow("\"Transaction\"", null, values)
            db.setTransactionSuccessful()
            return TicketResult.SUCCESS
        } finally {
            db.endTransaction()
        }
    }

    fun updateTransaction(userId: Long, transactionId: Long, quantity: Int): TicketResult {
        require(quantity > 0)
        val db = writableDatabase
        db.beginTransaction()
        try {
            val row = findTransaction(db, userId, transactionId) ?: return TicketResult.NOT_FOUND
            if (!changeStock(db, row.first, row.second - quantity)) {
                return TicketResult.NOT_ENOUGH_STOCK
            }
            val values = ContentValues().apply { put("Quantity", quantity) }
            db.update("\"Transaction\"", values, "TransactionID = ? AND UserId = ?",
                arrayOf(transactionId.toString(), userId.toString()))
            db.setTransactionSuccessful()
            return TicketResult.SUCCESS
        } finally {
            db.endTransaction()
        }
    }

    fun deleteTransaction(userId: Long, transactionId: Long): Boolean {
        val db = writableDatabase
        db.beginTransaction()
        try {
            val row = findTransaction(db, userId, transactionId) ?: return false
            if (!changeStock(db, row.first, row.second)) return false
            db.delete("\"Transaction\"", "TransactionID = ? AND UserId = ?",
                arrayOf(transactionId.toString(), userId.toString()))
            db.setTransactionSuccessful()
            return true
        } finally {
            db.endTransaction()
        }
    }

    private fun findTransaction(db: SQLiteDatabase, userId: Long, transactionId: Long): Pair<Long, Int>? {
        return db.rawQuery(
            """SELECT ConcertId, Quantity FROM "Transaction" WHERE TransactionID = ? AND UserId = ?""",
            arrayOf(transactionId.toString(), userId.toString())
        ).use { if (it.moveToFirst()) it.getLong(0) to it.getInt(1) else null }
    }

    private fun changeStock(db: SQLiteDatabase, concertId: Long, difference: Int): Boolean {
        val statement: SQLiteStatement = db.compileStatement(
            "UPDATE Concerts SET Stock = Stock + ? WHERE ConcertID = ? AND Stock + ? >= 0"
        )
        return statement.use {
            it.bindLong(1, difference.toLong())
            it.bindLong(2, concertId)
            it.bindLong(3, difference.toLong())
            it.executeUpdateDelete() == 1
        }
    }

    private fun Cursor.text(column: String) = getString(getColumnIndexOrThrow(column))
    private fun Cursor.long(column: String) = getLong(getColumnIndexOrThrow(column))
    private fun Cursor.int(column: String) = getInt(getColumnIndexOrThrow(column))
    private fun Cursor.double(column: String) = getDouble(getColumnIndexOrThrow(column))
}
