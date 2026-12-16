package com.example.concertx

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.EditText
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.concertx.databinding.ActivityHomeBinding
import com.example.concertx.model.Concert
import com.example.concertx.model.TicketResult
import com.example.concertx.model.TicketTransaction
import com.google.android.material.dialog.MaterialAlertDialogBuilder

class HomeActivity : BaseActivity() {
    private var userId = -1L
    private lateinit var binding: ActivityHomeBinding
    private lateinit var concertAdapter: ConcertAdapter
    private lateinit var transactionAdapter: TransactionAdapter
    private lateinit var concertService: ConcertService

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        userId = session.getUserId()
        val user = database.getUser(userId)
        if (user == null) {
            openLogin()
            return
        }

        binding = ActivityHomeBinding.inflate(layoutInflater)
        setContentView(binding.root)
        applyScreenInsets(binding.root)
        concertService = ConcertService(this)

        concertAdapter = ConcertAdapter(object : ConcertAdapter.OnItemClickListener {
            override fun onItemClick(concert: Concert) {
                startActivity(ConcertDetailActivity.intent(this@HomeActivity, concert.concertId))
            }
        })
        binding.homeSection.concertList.layoutManager = LinearLayoutManager(this)
        binding.homeSection.concertList.adapter = concertAdapter

        transactionAdapter = TransactionAdapter(object : TransactionAdapter.OnTransactionActionListener {
            override fun onUpdate(transaction: TicketTransaction, input: EditText) {
                updateTransaction(transaction, input)
            }

            override fun onDelete(transaction: TicketTransaction) {
                confirmDelete(transaction)
            }
        })
        binding.transactionSection.transactionList.layoutManager = LinearLayoutManager(this)
        binding.transactionSection.transactionList.adapter = transactionAdapter

        binding.homeSection.openSearch.setOnClickListener {
            startActivity(Intent(this, SearchActivity::class.java))
        }
        binding.homeSection.retryConcerts.setOnClickListener { fetchConcerts() }
        binding.profileSection.profileUsername.text = user.username
        binding.profileSection.profileEmail.text = user.email
        binding.profileSection.profilePhone.text = user.phoneNumber
        binding.profileSection.logoutButton.setOnClickListener { confirmLogout() }

        val navigation = binding.bottomNavigation
        navigation.setOnItemSelectedListener { item ->
            showSection(item.itemId)
            true
        }
        val selected = savedInstanceState?.getInt("section", R.id.nav_home) ?: R.id.nav_home
        navigation.selectedItemId = selected
        showSection(selected)
        fetchConcerts()
    }

    override fun onResume() {
        super.onResume()
        if (::binding.isInitialized && binding.bottomNavigation.selectedItemId == R.id.nav_transactions) {
            showTransactions()
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        if (::binding.isInitialized) {
            outState.putInt("section", binding.bottomNavigation.selectedItemId)
        }
        super.onSaveInstanceState(outState)
    }

    private fun showSection(section: Int) {
        hideKeyboard()
        binding.homeSection.root.visibility = if (section == R.id.nav_home) View.VISIBLE else View.GONE
        binding.transactionSection.root.visibility =
            if (section == R.id.nav_transactions) View.VISIBLE else View.GONE
        binding.profileSection.root.visibility = if (section == R.id.nav_profile) View.VISIBLE else View.GONE
        if (section == R.id.nav_transactions) showTransactions()
    }

    private fun fetchConcerts() {
        val cached = database.getConcerts()
        concertAdapter.setConcerts(cached)
        binding.homeSection.concertState.visibility = View.GONE
        binding.homeSection.concertLoading.visibility = if (cached.isEmpty()) View.VISIBLE else View.GONE
        concertService.getConcerts({ concerts ->
            if (!isFinishing && !isDestroyed) {
                database.saveConcerts(concerts)
                showConcertResult(false)
            }
        }, {
            if (!isFinishing && !isDestroyed) showConcertResult(true)
        })
    }

    private fun showConcertResult(failed: Boolean) {
        val home = binding.homeSection
        home.concertLoading.visibility = View.GONE
        val concerts = database.getConcerts()
        concertAdapter.setConcerts(concerts)
        home.concertState.visibility = if (concerts.isEmpty()) View.VISIBLE else View.GONE
        home.concertMessage.setText(if (failed) R.string.concert_fetch_failed else R.string.no_concerts)
        home.retryConcerts.visibility = if (failed) View.VISIBLE else View.GONE
    }

    private fun showTransactions() {
        val transactions = database.getTransactions(userId)
        transactionAdapter.setTransactions(transactions)
        binding.transactionSection.emptyTransactions.visibility =
            if (transactions.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun updateTransaction(transaction: TicketTransaction, input: EditText) {
        val value = input.text.toString().trim()
        val quantity = value.toIntOrNull()
        when {
            value.isEmpty() -> input.error = getString(R.string.quantity_required)
            quantity == null || quantity <= 0 -> input.error = getString(R.string.quantity_invalid)
            else -> when (database.updateTransaction(userId, transaction.transactionId, quantity)) {
                TicketResult.NOT_ENOUGH_STOCK -> input.error = getString(R.string.quantity_stock_error)
                TicketResult.NOT_FOUND -> {
                    showTransactions()
                    showMessage(R.string.transaction_missing)
                }
                TicketResult.SUCCESS -> {
                    hideKeyboard()
                    input.clearFocus()
                    showTransactions()
                    showMessage(R.string.transaction_saved)
                }
            }
        }
    }

    private fun confirmDelete(transaction: TicketTransaction) {
        hideKeyboard()
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.delete_title)
            .setMessage(R.string.delete_description)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.delete) { _, _ ->
                val deleted = database.deleteTransaction(userId, transaction.transactionId)
                showTransactions()
                showMessage(if (deleted) R.string.transaction_deleted else R.string.transaction_missing)
            }
            .show()
    }

    private fun confirmLogout() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.logout_title)
            .setMessage(R.string.logout_description)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.logout) { _, _ ->
                OtpSession.clear()
                openLogin()
            }
            .show()
    }

    override fun onDestroy() {
        if (::concertService.isInitialized) concertService.close()
        super.onDestroy()
    }
}
