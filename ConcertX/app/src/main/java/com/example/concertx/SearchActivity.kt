package com.example.concertx

import android.os.Bundle
import android.view.View
import android.widget.EditText
import android.widget.ImageView
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.concertx.model.Concert

class SearchActivity : BaseActivity() {
    private lateinit var concertAdapter: ConcertAdapter

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (database.getUser(session.getUserId()) == null) {
            openLogin()
            return
        }

        setContentView(R.layout.activity_search)
        applyScreenInsets()
        concertAdapter = ConcertAdapter(object : ConcertAdapter.OnItemClickListener {
            override fun onItemClick(concert: Concert) {
                hideKeyboard()
                startActivity(ConcertDetailActivity.intent(this@SearchActivity, concert.concertId))
            }
        })
        findViewById<RecyclerView>(R.id.search_results).apply {
            layoutManager = LinearLayoutManager(this@SearchActivity)
            adapter = concertAdapter
        }

        findViewById<ImageView>(R.id.back_button).setOnClickListener {
            hideKeyboard()
            finish()
        }
        findViewById<EditText>(R.id.search_keyword).doAfterTextChanged {
            showResults(it.toString().trim())
        }
        showResults("")
    }

    private fun showResults(keyword: String) {
        val results = database.getConcerts(keyword)
        concertAdapter.setConcerts(results)
        findViewById<View>(R.id.empty_search).visibility =
            if (results.isEmpty()) View.VISIBLE else View.GONE
    }
}
