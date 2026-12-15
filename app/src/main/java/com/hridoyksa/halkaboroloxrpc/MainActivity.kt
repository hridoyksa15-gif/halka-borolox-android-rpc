
package com.hridoyksa.halkaboroloxrpc

import android.app.Activity
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.view.Gravity
import android.widget.*

class MainActivity : Activity() {

    private lateinit var gameName: EditText
    private lateinit var details: EditText
    private lateinit var state: EditText
    private lateinit var platform: Spinner
    private lateinit var customPlatform: EditText
    private lateinit var activityType: Spinner
    private lateinit var largeImageUrl: EditText
    private lateinit var smallImageUrl: EditText
    private lateinit var status: TextView
    private lateinit var largePreview: ImageView
    private lateinit var smallPreview: ImageView

    private var largeImageUri: Uri? = null
    private var smallImageUri: Uri? = null
    private var selectingSmall = false

    private val white = Color.WHITE
    private val green = Color.rgb(65, 210, 135)
    private val background = Color.rgb(19, 21, 33)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 28)
            setBackgroundColor(background)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        fun label(value: String) {
            root.addView(TextView(this).apply {
                text = value
                textSize = 15f
                setTextColor(white)
                setPadding(0, 17, 0, 7)
            })
        }

        fun field(hint: String, uri: Boolean = false): EditText {
            return EditText(this).apply {
                this.hint = hint
                setTextColor(white)
                setHintTextColor(Color.LTGRAY)
                textSize = 15f
                setSingleLine(true)
                if (uri) {
                    inputType = 17
                }
                setPadding(14, 8, 14, 8)
                root.addView(this)
            }
        }

        fun button(value: String, action: () -> Unit) {
            root.addView(Button(this).apply {
                text = value
                setOnClickListener { action() }
            })
        }

        fun spinner(items: Array<String>): Spinner {
            return Spinner(this).apply {
                adapter = ArrayAdapter(
                    this@MainActivity,
                    android.R.layout.simple_spinner_dropdown_item,
                    items
                )
                root.addView(this)
            }
        }

        root.addView(TextView(this).apply {
            text = "HALKA BOROLOX RPC"
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(green)
            setPadding(0, 5, 0, 5)
        })

        root.addView(TextView(this).apply {
            text = "CUSTOM PRESENCE CONTROLLER"
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(Color.LTGRAY)
        })

        label("ACTIVITY TYPE")
        activityType = spinner(arrayOf(
            "Playing", "Listening", "Watching",
            "Streaming", "Competing", "Custom"
        ))

        label("PLATFORM")
        platform = spinner(arrayOf(
            "PlayStation", "Xbox", "Steam",
            "PC", "Android", "Nintendo", "Custom"
        ))

        customPlatform = field("Custom platform name (optional)")

        label("YOUR GAME / MUSIC / VIDEO NAME")
        gameName = field("Write any name you want")

        label("DETAILS")
        details = field("Example: Exploring the city")

        label("STATE")
        state = field("Example: Playing with friends")

        label("LARGE IMAGE")
        largePreview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(
                190, 150
            )
            setBackgroundColor(Color.DKGRAY)
        }
        root.addView(largePreview)

        button("CHOOSE LARGE IMAGE FROM GALLERY") {
            chooseImage(false)
        }

        largeImageUrl = field("Or paste large image URL", true)

        label("SMALL IMAGE / LOGO")
        smallPreview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(90, 90)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setBackgroundColor(Color.DKGRAY)
        }
        root.addView(smallPreview)

        button("CHOOSE SMALL IMAGE FROM GALLERY") {
            chooseImage(true)
        }

        smallImageUrl = field("Or paste small image URL", true)

        label("ACTIVITY CONTROL")

        button("START PRESENCE PREVIEW") {
            if (gameName.text.isBlank()) {
                gameName.error = "Enter your activity name"
                return@button
            }

            val selectedPlatform =
                if (platform.selectedItem.toString() == "Custom" &&
                    customPlatform.text.isNotBlank()
                ) customPlatform.text.toString()
                else platform.selectedItem.toString()

            status.text =
                "Preview: ${activityType.selectedItem} on $selectedPlatform\n" +
                "${gameName.text}\n${details.text}\n${state.text}"
        }

        button("STOP PREVIEW") {
            status.text = "Preview stopped"
        }

        status = TextView(this).apply {
            text = "Ready to customize your activity"
            textSize = 15f
            setTextColor(green)
            setPadding(0, 22, 0, 22)
        }
        root.addView(status)

        setContentView(scroll)
    }

    private fun chooseImage(small: Boolean) {
        selectingSmall = small

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        startActivityForResult(intent, 100)
    }

    @Deprecated("Legacy gallery result")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 100 && resultCode == RESULT_OK) {
            val uri = data?.data ?: return

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {}

            if (selectingSmall) {
                smallImageUri = uri
                smallPreview.setImageURI(uri)
            } else {
                largeImageUri = uri
                largePreview.setImageURI(uri)
            }
        }
    }
}
