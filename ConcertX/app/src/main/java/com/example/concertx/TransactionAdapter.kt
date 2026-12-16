package com.example.concertx

import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.EditText
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.databinding.ItemTransactionBinding
import com.example.concertx.model.TicketTransaction

class TransactionAdapter(private val listener: OnTransactionActionListener) :
    RecyclerView.Adapter<TransactionAdapter.TransactionViewHolder>() {

    interface OnTransactionActionListener {
        fun onUpdate(transaction: TicketTransaction, input: EditText)
        fun onDelete(transaction: TicketTransaction)
    }

    private var transactions: List<TicketTransaction> = emptyList()

    class TransactionViewHolder(val binding: ItemTransactionBinding) :
        RecyclerView.ViewHolder(binding.root)

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TransactionViewHolder {
        val binding = ItemTransactionBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return TransactionViewHolder(binding)
    }

    override fun onBindViewHolder(holder: TransactionViewHolder, position: Int) {
        val transaction = transactions[position]
        val binding = holder.binding
        ConcertDisplay.poster(binding.transactionPoster, transaction.image, transaction.title)
        binding.transactionTitle.text = transaction.title
        binding.transactionVenue.text = transaction.venue
        binding.transactionDate.text = ConcertDisplay.date(transaction.date)
        binding.transactionQuantity.text = binding.root.context.getString(
            R.string.transaction_quantity, transaction.quantity
        )
        binding.editQuantity.error = null
        binding.editQuantity.setText(transaction.quantity.toString())
        binding.updateTransaction.setOnClickListener {
            listener.onUpdate(transaction, binding.editQuantity)
        }
        binding.deleteTransaction.setOnClickListener { listener.onDelete(transaction) }
    }

    override fun getItemCount(): Int {
        return transactions.size
    }

    fun setTransactions(items: List<TicketTransaction>) {
        transactions = items
        notifyDataSetChanged()
    }
}
