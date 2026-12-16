package com.example.concertx

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.model.Concert

class ConcertAdapter(private val listener: OnItemClickListener) :
    RecyclerView.Adapter<ConcertAdapter.ConcertViewHolder>() {

    interface OnItemClickListener {
        fun onItemClick(concert: Concert)
    }

    private var concerts: List<Concert> = emptyList()

    class ConcertViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val poster: ImageView = view.findViewById(R.id.concert_poster)
        val title: TextView = view.findViewById(R.id.concert_title)
        val venue: TextView = view.findViewById(R.id.concert_venue)
        val date: TextView = view.findViewById(R.id.concert_date)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ConcertViewHolder {
        val itemView = LayoutInflater.from(parent.context).inflate(R.layout.item_concert, parent, false)
        return ConcertViewHolder(itemView)
    }

    override fun onBindViewHolder(holder: ConcertViewHolder, position: Int) {
        val concert = concerts[position]
        val context = holder.itemView.context
        ConcertDisplay.poster(holder.poster, concert.image, concert.title)
        holder.title.text = concert.title
        holder.venue.text = context.getString(R.string.concert_place, concert.venue, concert.city)
        holder.date.text = ConcertDisplay.date(concert.date)
        holder.itemView.setOnClickListener { listener.onItemClick(concert) }
    }

    override fun getItemCount(): Int {
        return concerts.size
    }

    fun setConcerts(items: List<Concert>) {
        concerts = items
        notifyDataSetChanged()
    }
}
