
package com.hridoyksa.halkaboroloxrpc

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import org.json.JSONArray
import org.json.JSONObject

data class GameItem(val name: String, val category: String)

class MainActivity : Activity() {

    private val bg = Color.rgb(12, 16, 29)
    private val cardBg = Color.rgb(23, 30, 48)
    private val inputBg = Color.rgb(31, 40, 60)
    private val white = Color.rgb(242, 246, 255)
    private val muted = Color.rgb(155, 169, 190)
    private val green = Color.rgb(55, 220, 155)
    private val blue = Color.rgb(75, 145, 255)

    private lateinit var root: LinearLayout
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
    private lateinit var searchBox: EditText
    private lateinit var categoryFilter: Spinner
    private lateinit var gameRows: LinearLayout

    private var largeImageUri: Uri? = null
    private var smallImageUri: Uri? = null
    private var selectingSmall = false
    private var selectedGame: String? = null

    private val builtInGames = listOf(
        GameItem("Grand Theft Auto V", "PC / Console"),
        GameItem("Red Dead Redemption 2", "PC / Console"),
        GameItem("GTA San Andreas", "PC / Console"),
        GameItem("Minecraft", "All Platforms"),
        GameItem("Forza Horizon 5", "PC / Console"),
        GameItem("God of War", "PC / Console"),
        GameItem("The Last of Us", "PC / Console"),
        GameItem("Elden Ring", "PC / Console"),
        GameItem("Cyberpunk 2077", "PC / Console"),
        GameItem("Call of Duty", "PC / Console"),
        GameItem("Valorant", "PC"),
        GameItem("Counter-Strike 2", "PC"),
        GameItem("PUBG Mobile", "Mobile"),
        GameItem("Free Fire", "Mobile"),
        GameItem("Call of Duty Mobile", "Mobile"),
        GameItem("Mobile Legends", "Mobile"),
        GameItem("Clash of Clans", "Mobile"),
        GameItem("Roblox", "All Platforms"),
        GameItem("Fortnite", "All Platforms"),
        GameItem("Among Us", "All Platforms")
    )

    private val customGames = mutableListOf<GameItem>()
    private var visibleGames = listOf<GameItem>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loadCustomGames()

        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(18), dp(18), dp(35))
            setBackgroundColor(bg)
        }

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.addView(root)

        buildHeader()
        buildLibrary()
        buildActivitySettings()
        buildImageSettings()
        buildControlSection()

        setContentView(scroll)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radius: Int = 16): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
        }
    }

    private fun addCard(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(15), dp(16), dp(16))
            background = rounded(cardBg, 19)
            elevation = dp(2).toFloat()
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(17)
            }
            root.addView(this)
        }
    }

    private fun addLabel(parent: LinearLayout, text: String) {
        parent.addView(TextView(this).apply {
            this.text = text
            textSize = 12f
            letterSpacing = 0.08f
            setTextColor(muted)
            setTypeface(null, Typeface.BOLD)
            setPadding(0, dp(13), 0, dp(7))
        })
    }

    private fun addText(
        parent: LinearLayout,
        text: String,
        size: Float,
        color: Int,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
            parent.addView(this)
        }
    }

    private fun makeField(
        parent: LinearLayout,
        hintText: String
    ): EditText {
        return EditText(this).apply {
            hint = hintText
            textSize = 14f
            setTextColor(white)
            setHintTextColor(muted)
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = rounded(inputBg, 12)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(49)
            ).apply {
                bottomMargin = dp(9)
            }
            parent.addView(this)
        }
    }

    private fun makeButton(
        parent: LinearLayout,
        text: String,
        color: Int = inputBg,
        textColor: Int = white,
        action: () -> Unit
    ) {
        val button = TextView(this).apply {
            this.text = text
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setTypeface(null, Typeface.BOLD)
            background = rounded(color, 13)
            setPadding(dp(12), dp(15), dp(12), dp(15))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }

        parent.addView(button, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            ViewGroup.LayoutParams.WRAP_CONTENT
        ).apply {
            bottomMargin = dp(9)
        })
    }

    private fun makeSpinner(
        parent: LinearLayout,
        values: Array<String>
    ): Spinner {
        val spinner = Spinner(this)

        val adapter = object : ArrayAdapter<String>(
            this,
            android.R.layout.simple_spinner_item,
            values
        ) {
            override fun getView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View {
                return spinnerText(values[position])
            }

            override fun getDropDownView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View {
                return spinnerText(values[position]).apply {
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    setBackgroundColor(cardBg)
                }
            }
        }

        spinner.adapter = adapter
        spinner.background = rounded(inputBg, 12)
        spinner.setPadding(dp(10), dp(3), dp(10), dp(3))

        parent.addView(spinner, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(49)
        ).apply {
            bottomMargin = dp(10)
        })

        return spinner
    }

    private fun spinnerText(value: String): TextView {
        return TextView(this).apply {
            text = value
            textSize = 14f
            setTextColor(white)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
    }

    private fun buildHeader() {
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(0, dp(15), 0, dp(24))
        }

        addText(header, "HALKA BOROLOX", 27f, green, true).gravity =
            Gravity.CENTER

        addText(header, "R P C", 23f, white, true).gravity =
            Gravity.CENTER

        addText(
            header,
            "CUSTOM PRESENCE CONTROLLER",
            11f,
            muted,
            true
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, 0)
        }

        root.addView(header)
    }

    private fun buildLibrary() {
        val card = addCard()

        addText(card, "🎮  Game Library", 19f, white, true)
        addText(
            card,
            "Choose a game or create your own collection",
            12f,
            muted
        )

        addLabel(card, "SEARCH YOUR GAME")
        searchBox = makeField(card, "Search games...")

        addLabel(card, "GAME CATEGORY")
        categoryFilter = makeSpinner(card, arrayOf(
            "All Games",
            "Mobile",
            "PC",
            "PC / Console",
            "All Platforms",
            "My Custom Games"
        ))

        gameRows = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
        card.addView(gameRows)

        makeButton(card, "+  ADD YOUR OWN GAME", blue) {
            showAddGameDialog()
        }

        makeButton(card, "USE SELECTED GAME", green, Color.BLACK) {
            val selected = selectedGame
            if (selected != null) {
                gameName.setText(selected)
            } else {
                toast("Please select a game first")
            }
        }

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(
                s: CharSequence?, start: Int, count: Int, after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?, start: Int, before: Int, count: Int
            ) {
                refreshGameList()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        categoryFilter.onItemSelectedListener =
            object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onNothingSelected(
                    parent: android.widget.AdapterView<*>?
                ) {}

                override fun onItemSelected(
                    parent: android.widget.AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    refreshGameList()
                }
            }

        refreshGameList()
    }

    private fun refreshGameList() {
        if (!::gameRows.isInitialized) return

        val query = searchBox.text.toString().trim().lowercase()
        val category = categoryFilter.selectedItem?.toString() ?: "All Games"

        visibleGames = (builtInGames + customGames).filter { game ->
            val searchMatch = game.name.lowercase().contains(query)

            val categoryMatch = when (category) {
                "Mobile" -> game.category == "Mobile"
                "PC" -> game.category == "PC"
                "PC / Console" -> game.category == "PC / Console"
                "All Platforms" -> game.category == "All Platforms"
                "My Custom Games" -> customGames.contains(game)
                else -> true
            }

            searchMatch && categoryMatch
        }

        gameRows.removeAllViews()
        selectedGame = null

        if (visibleGames.isEmpty()) {
            addText(
                gameRows,
                "No games found. Add your own game!",
                13f,
                muted
            ).setPadding(0, dp(15), 0, dp(15))
            return
        }

        visibleGames.forEach { game ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(dp(12), dp(13), dp(12), dp(13))
                background = rounded(inputBg, 12)
                isClickable = true
                isFocusable = true
            }

            val icon = TextView(this).apply {
                text = when (game.category) {
                    "Mobile" -> "📱"
                    "PC" -> "🖥️"
                    else -> "🎮"
                }
                textSize = 20f
            }
            row.addView(icon)

            val textColumn = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(11), 0, dp(5), 0)
            }

            textColumn.addView(TextView(this).apply {
                text = game.name
                textSize = 14f
                setTextColor(white)
                setTypeface(null, Typeface.BOLD)
            })

            textColumn.addView(TextView(this).apply {
                text = game.category
                textSize = 11f
                setTextColor(muted)
                setPadding(0, dp(3), 0, 0)
            })

            row.addView(textColumn, LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            ))

            val check = TextView(this).apply {
                text = "○"
                textSize = 23f
                setTextColor(muted)
            }
            row.addView(check)

            row.setOnClickListener {
                selectedGame = game.name
                gameName.setText(game.name)
                refreshSelectionDisplay()
            }

            row.tag = game.name
            gameRows.addView(row, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(7)
            })
        }
    }

    private fun refreshSelectionDisplay() {
        for (i in 0 until gameRows.childCount) {
            val row = gameRows.getChildAt(i) as? LinearLayout ?: continue
            val check = row.getChildAt(2) as? TextView ?: continue
            val isSelected = row.tag == selectedGame

            check.text = if (isSelected) "●" else "○"
            check.setTextColor(if (isSelected) green else muted)

            row.background = rounded(
                if (isSelected) Color.rgb(28, 67, 64) else inputBg,
                12
            )
        }
    }

    private fun buildActivitySettings() {
        val card = addCard()

        addText(card, "⚙  Activity Settings", 19f, white, true)

        addLabel(card, "ACTIVITY TYPE")
        activityType = makeSpinner(card, arrayOf(
            "Playing",
            "Listening",
            "Watching",
            "Streaming",
            "Competing",
            "Custom"
        ))

        addLabel(card, "PLATFORM")
        platform = makeSpinner(card, arrayOf(
            "PlayStation",
            "Xbox",
            "Steam",
            "PC",
            "Android",
            "Nintendo",
            "Custom"
        ))

        customPlatform = makeField(card, "Custom platform name")

        addLabel(card, "GAME / MUSIC / VIDEO NAME")
        gameName = makeField(card, "Enter activity name")

        addLabel(card, "DETAILS")
        details = makeField(card, "Example: Exploring the city")

        addLabel(card, "STATE")
        state = makeField(card, "Example: Playing with friends")
    }

    
    private fun buildImageSettings() {
        val card = addCard()

        addText(card, "🖼  Artwork & Images", 19f, white, true)
        addText(
            card,
            "Personalize your activity with custom artwork",
            12f,
            muted
        )

        addLabel(card, "LARGE IMAGE")

        largePreview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(155)
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(inputBg, 14)
        }
        card.addView(largePreview)

        makeButton(card, "CHOOSE LARGE IMAGE") {
            chooseImage(false)
        }

        largeImageUrl = makeField(card, "Or paste image URL")

        addLabel(card, "SMALL IMAGE / LOGO")

        smallPreview = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(85), dp(85))
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(inputBg, 14)
        }
        card.addView(smallPreview)

        makeButton(card, "CHOOSE SMALL IMAGE") {
            chooseImage(true)
        }

        smallImageUrl = makeField(card, "Or paste small image URL")
    }

    private fun buildControlSection() {
        val card = addCard()

        addText(card, "🚀  Presence Control", 19f, white, true)
        addText(
            card,
            "Preview your customized activity",
            12f,
            muted
        )

        status = TextView(this).apply {
            text = "●  Ready to customize"
            textSize = 13f
            setTextColor(green)
            setPadding(dp(13), dp(15), dp(13), dp(15))
            background = rounded(inputBg, 12)
        }

        card.addView(status)

        makeButton(card, "START PRESENCE PREVIEW", green, Color.BLACK) {
            if (gameName.text.isBlank()) {
                gameName.error = "Enter your activity name"
                return@makeButton
            }

            val selectedPlatform =
                if (
                    platform.selectedItem.toString() == "Custom" &&
                    customPlatform.text.isNotBlank()
                ) {
                    customPlatform.text.toString()
                } else {
                    platform.selectedItem.toString()
                }

            status.text =
                "●  Preview Active\n\n" +
                "${activityType.selectedItem} on $selectedPlatform\n" +
                "${gameName.text}\n" +
                "${details.text}\n" +
                "${state.text}"
        }

        makeButton(card, "STOP PREVIEW") {
            status.text = "●  Preview stopped"
        }

        addText(
            card,
            "HALKA BOROLOX RPC  •  VERSION 1.0",
            10f,
            muted
        ).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(12), 0, 0)
        }
    }

    private fun showAddGameDialog() {
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(10), dp(20), dp(5))
        }

        val nameInput = EditText(this).apply {
            hint = "Enter your game name"
            setTextColor(white)
            setHintTextColor(muted)
        }

        val categoryInput = Spinner(this)

        val categories = arrayOf(
            "Mobile",
            "PC",
            "PC / Console",
            "All Platforms"
        )

        categoryInput.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_dropdown_item,
            categories
        )

        layout.addView(nameInput)
        layout.addView(categoryInput)

        val dialog = AlertDialog.Builder(this)
            .setTitle("Add Custom Game")
            .setView(layout)
            .setPositiveButton("SAVE", null)
            .setNegativeButton("CANCEL", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setTextColor(green)

            dialog.getButton(AlertDialog.BUTTON_NEGATIVE)
                .setTextColor(blue)

            dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener {
                    val name = nameInput.text.toString().trim()

                    if (name.isBlank()) {
                        nameInput.error = "Enter a game name"
                        return@setOnClickListener
                    }

                    val exists = (builtInGames + customGames).any {
                        it.name.equals(name, ignoreCase = true)
                    }

                    if (exists) {
                        nameInput.error = "Game already exists"
                        return@setOnClickListener
                    }

                    customGames.add(
                        GameItem(
                            name,
                            categoryInput.selectedItem.toString()
                        )
                    )

                    saveCustomGames()
                    searchBox.setText("")
                    categoryFilter.setSelection(0)
                    refreshGameList()

                    toast("Game added to your library")
                    dialog.dismiss()
                }
        }

        dialog.show()
    }

    private fun saveCustomGames() {
        val array = JSONArray()

        customGames.forEach { game ->
            array.put(JSONObject().apply {
                put("name", game.name)
                put("category", game.category)
            })
        }

        getSharedPreferences(
            "rpc_library",
            MODE_PRIVATE
        ).edit()
            .putString("custom_games", array.toString())
            .apply()
    }

    private fun loadCustomGames() {
        val saved = getSharedPreferences(
            "rpc_library",
            MODE_PRIVATE
        ).getString("custom_games", "[]") ?: "[]"

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                customGames.add(
                    GameItem(
                        item.getString("name"),
                        item.getString("category")
                    )
                )
            }
        } catch (_: Exception) {
        }
    }

    private fun chooseImage(small: Boolean) {
        selectingSmall = small

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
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
            } catch (_: Exception) {
            }

            if (selectingSmall) {
                smallImageUri = uri
                smallPreview.setImageURI(uri)
            } else {
                largeImageUri = uri
                largePreview.setImageURI(uri)
            }
        }
    }

    private fun toast(message: String) {
        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }
}

    
