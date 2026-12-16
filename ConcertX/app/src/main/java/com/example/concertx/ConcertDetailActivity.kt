package com.example.concertx

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import androidx.core.widget.doAfterTextChanged
import com.example.concertx.model.Concert
import com.example.concertx.model.TicketResult
import com.google.android.gms.common.ConnectionResult
import com.google.android.gms.common.GoogleApiAvailability
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.OnMapReadyCallback
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions

class ConcertDetailActivity : BaseActivity(), OnMapReadyCallback {
    private lateinit var concert: Concert
    private lateinit var quantityInput: EditText
    private lateinit var buyButton: Button
    private var userId = -1L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userId = session.getUserId()
        if (database.getUser(userId) == null) {
            openLogin()
            return
        }

        val loadedConcert = database.getConcert(intent.getLongExtra(EXTRA_CONCERT_ID, -1L))
        if (loadedConcert == null) {
            showMessage(R.string.concert_missing)
            finish()
            return
        }
        concert = loadedConcert

        setContentView(R.layout.activity_concert_detail)
        applyScreenInsets()
        quantityInput = findViewById(R.id.buy_quantity)
        buyButton = findViewById(R.id.buy_button)
        findViewById<ImageView>(R.id.back_button).setOnClickListener {
            hideKeyboard()
            finish()
        }

        ConcertDisplay.poster(findViewById(R.id.detail_poster), concert.image, concert.title)
        findViewById<TextView>(R.id.detail_title).text = concert.title
        findViewById<TextView>(R.id.detail_place).text =
            getString(R.string.concert_place, concert.venue, concert.city)
        findViewById<TextView>(R.id.detail_date).text = ConcertDisplay.date(concert.date)
        findViewById<TextView>(R.id.detail_description).text = concert.description
        findViewById<TextView>(R.id.detail_price).text =
            getString(R.string.ticket_price, ConcertDisplay.price(concert.price))
        findViewById<TextView>(R.id.map_venue).text = concert.venue
        findViewById<TextView>(R.id.map_coordinates).text =
            getString(R.string.map_coordinates, concert.latitude, concert.longitude)
        findViewById<Button>(R.id.open_google_maps).setOnClickListener { openGoogleMaps() }

        quantityInput.doAfterTextChanged { showStock() }
        buyButton.setOnClickListener { buyTickets() }
        showStock()
        showVenueMap()
    }

    private fun showStock() {
        val stock = concert.stock
        findViewById<TextView>(R.id.detail_stock).text = if (stock == 0) {
            getString(R.string.sold_out)
        } else {
            resources.getQuantityString(R.plurals.stock, stock, stock)
        }

        val input = quantityInput.text.toString().trim()
        val quantity = input.toIntOrNull()
        buyButton.isEnabled = quantity != null && quantity in 1..concert.stock
        quantityInput.error = when {
            input.isEmpty() -> null
            quantity == null || quantity <= 0 -> getString(R.string.quantity_invalid)
            quantity > stock -> resources.getQuantityString(R.plurals.quantity_unavailable, stock, stock)
            else -> null
        }
    }

    private fun buyTickets() {
        val value = quantityInput.text.toString().trim()
        val quantity = value.toIntOrNull()
        when {
            value.isEmpty() -> showMessage(R.string.quantity_required)
            quantity == null || quantity <= 0 -> showMessage(R.string.quantity_invalid)
            quantity > concert.stock -> showMessage(R.string.quantity_stock_error)
            else -> {
                val result = database.buyTickets(userId, concert.concertId, quantity)
                database.getConcert(concert.concertId)?.let { concert = it }
                if (result == TicketResult.SUCCESS) {
                    quantityInput.text.clear()
                    quantityInput.clearFocus()
                    hideKeyboard()
                    showMessage(R.string.buy_success)
                } else {
                    showMessage(R.string.quantity_stock_error)
                }
                showStock()
            }
        }
    }

    private fun showVenueMap() {
        if (!BuildConfig.HAS_MAPS_KEY || GoogleApiAvailability.getInstance()
                .isGooglePlayServicesAvailable(this) != ConnectionResult.SUCCESS) return

        findViewById<View>(R.id.map_container).visibility = View.VISIBLE
        val mapFragment = supportFragmentManager.findFragmentById(R.id.map_container)
            as? SupportMapFragment ?: SupportMapFragment.newInstance().also {
                supportFragmentManager.beginTransaction().replace(R.id.map_container, it).commit()
            }
        mapFragment.getMapAsync(this)
    }

    override fun onMapReady(map: GoogleMap) {
        val position = LatLng(concert.latitude, concert.longitude)
        map.addMarker(MarkerOptions().position(position).title(concert.venue))?.showInfoWindow()
        map.moveCamera(CameraUpdateFactory.newLatLngZoom(position, 15f))
    }

    private fun openGoogleMaps() {
        val coordinates = "${concert.latitude},${concert.longitude}"
        val uri = Uri.parse("https://www.google.com/maps/search/")
            .buildUpon().appendQueryParameter("api", "1")
            .appendQueryParameter("query", coordinates).build()
        try {
            startActivity(Intent(Intent.ACTION_VIEW, uri))
        } catch (_: ActivityNotFoundException) {
            showMessage(R.string.no_maps_app)
        }
    }

    companion object {
        private const val EXTRA_CONCERT_ID = "concert_id"

        fun intent(context: Context, concertId: Long): Intent {
            return Intent(context, ConcertDetailActivity::class.java)
                .putExtra(EXTRA_CONCERT_ID, concertId)
        }
    }
}
