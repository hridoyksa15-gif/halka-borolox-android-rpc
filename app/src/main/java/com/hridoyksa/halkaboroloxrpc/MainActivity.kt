package com.hridoyksa.halkaboroloxrpc

import android.app.Activity
import android.os.Bundle
import android.graphics.Color
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private lateinit var gameName: EditText
    private lateinit var details: EditText
    private lateinit var state: EditText
    private lateinit var status: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 35, 28, 28)
            setBackgroundColor(Color.rgb(18, 20, 32))
        }

        fun heading(text: String) {
            layout.addView(TextView(this).apply {
                this.text = text
                textSize = 18f
                setTextColor(Color.WHITE)
                setPadding(0, 16, 0, 10)
            })
        }

        fun field(hint: String): EditText {
            return EditText(this).apply {
                this.hint = hint
                setHintTextColor(Color.LTGRAY)
                setTextColor(Color.WHITE)
                setSingleLine(true)
                setPadding(16, 12, 16, 12)
                layout.addView(this)
            }
        }

        heading("HALKA BOROLOX RPC")
        heading("Activity Controller")

        gameName = field("Game / Music / Video name")
        details = field("Details")
        state = field("State")

        heading("Platform")

        val platform = Spinner(this)
        val options = arrayOf(
            "PC", "PlayStation", "Xbox",
            "Android", "Nintendo Switch"
        )

        platform.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            options
        )

        layout.addView(platform)

        val start = Button(this).apply {
            text = "START PRESENCE"
        }

        val stop = Button(this).apply {
            text = "STOP PRESENCE"
        }

        status = TextView(this).apply {
            text = "Status: Not connected"
            textSize = 16f
            setTextColor(Color.WHITE)
            setPadding(0, 25, 0, 15)
        }

        layout.addView(start)
        layout.addView(stop)
        layout.addView(status)

        start.setOnClickListener {
            if (gameName.text.isBlank()) {
                gameName.error = "Enter a name"
            } else {
                status.text = "Preview ready: ${gameName.text}"
            }
        }

        stop.setOnClickListener {
            status.text = "Presence stopped"
        }

        setContentView(ScrollView(this).apply {
            addView(layout)
        })
    }
}
