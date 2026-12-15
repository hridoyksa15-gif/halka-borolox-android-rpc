
package com.hridoyksa.halkaboroloxrpc

import android.app.Activity
import android.app.AlertDialog
import android.os.Bundle
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.text.Editable
import android.text.TextWatcher
import android.text.InputType
import android.view.Gravity
import android.widget.*

data class GameItem(val name: String, val category: String)

class MainActivity : Activity() {

    private val white = Color.WHITE
    private val green = Color.rgb(65, 210, 135)
    private val screenBackground = Color.rgb(19, 21, 33)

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
    private lateinit var gameList: ListView

    private var largeImageUri: Uri? = null
    private var smallImageUri: Uri? = null
    private var selectingSmall = false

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

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 25, 22, 25)
            setBackgroundColor(screenBackground)
        }

        val scroll = ScrollView(this)
        scroll.addView(root)

        fun label(value: String) {
            root.addView(TextView(this).apply {
                text = value
                textSize = 15f
                setTextColor(white)
                setPadding(0, 16, 0, 7)
            })
        }

        fun field(hintText: String, uri: Boolean = false): EditText {
            return EditText(this).apply {
                hint = hintText
                setTextColor(white)
                setHintTextColor(Color.LTGRAY)
                textSize = 15f
                setSingleLine(true)

                if (uri) {
                    inputType = InputType.TYPE_CLASS_TEXT or
                        InputType.TYPE_TEXT_VARIATION_URI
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

        // GAME LIBRARY

        label("🎮 GAME LIBRARY")

        searchBox = field("Search any game")

        categoryFilter = spinner(arrayOf(
            "All Games",
            "Mobile",
            "PC",
            "PC / Console",
            "All Platforms",
            "My Custom Games"
        ))

        gameList = ListView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                300
            )
            setBackgroundColor(Color.rgb(30, 33, 48))
            choiceMode = ListView.CHOICE_MODE_SINGLE
        }

        root.addView(gameList)

        button("ADD MY OWN GAME") {
            showAddGameDialog()
        }

        button("USE SELECTED GAME") {
            val position = gameList.checkedItemPosition

            if (position >= 0 && position < visibleGames.size) {
                gameName.setText(visibleGames[position].name)
                status.text = "Selected: ${visibleGames[position].name}"
            } else {
                Toast.makeText(
                    this,
                    "Select a game first",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        setupGameList()

        // ACTIVITY SETTINGS

        label("ACTIVITY TYPE")

        activityType = spinner(arrayOf(
            "Playing",
            "Listening",
            "Watching",
            "Streaming",
            "Competing",
            "Custom"
        ))

        label("PLATFORM")

        platform = spinner(arrayOf(
            "PlayStation",
            "Xbox",
            "Steam",
            "PC",
            "Android",
            "Nintendo",
            "Custom"
        ))

        customPlatform = field("Custom platform name")

        label("YOUR GAME / MUSIC / VIDEO NAME")
        gameName = field("Write any name you want")

        label("DETAILS")
        details = field("Example: Exploring the city")

        label("STATE")
        state = field("Example: Playing with friends")

        // LARGE IMAGE

        label("LARGE IMAGE")

        largePreview = ImageView(this).apply {
            adjustViewBounds = true
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(190, 150)
            setBackgroundColor(Color.DKGRAY)
        }

        root.addView(largePreview)

        button("CHOOSE LARGE IMAGE FROM GALLERY") {
            chooseImage(false)
        }

        largeImageUrl = field("Paste large image URL", true)

        // SMALL IMAGE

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

        smallImageUrl = field("Paste small image URL", true)

        // ACTIVITY CONTROL

        label("ACTIVITY CONTROL")

        status = TextView(this).apply {
            text = "Ready to customize your activity"
            textSize = 15f
            setTextColor(green)
            setPadding(0, 20, 0, 20)
        }

        button("START PRESENCE PREVIEW") {
            if (gameName.text.isBlank()) {
                gameName.error = "Enter your activity name"
                return@button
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
                "Preview: ${activityType.selectedItem} on $selectedPlatform\n" +
                "${gameName.text}\n" +
                "${details.text}\n" +
                "${state.text}"
        }

        button("STOP PREVIEW") {
            status.text = "Preview stopped"
        }

        root.addView(status)

        setContentView(scroll)
    }

    // GAME LIST

    private fun setupGameList() {

        fun refresh() {
            val query = searchBox.text.toString()
                .trim().lowercase()

            val category = categoryFilter.selectedItem?.toString()
                ?: "All Games"

            val allGames = builtInGames + customGames

            visibleGames = allGames.filter { game ->

                val matchesSearch =
                    game.name.lowercase().contains(query)

                val matchesCategory = when (category) {
                    "Mobile" -> game.category == "Mobile"
                    "PC" -> game.category == "PC"
                    "PC / Console" -> game.category == "PC / Console"
                    "All Platforms" -> game.category == "All Platforms"
                    "My Custom Games" -> customGames.contains(game)
                    else -> true
                }

                matchesSearch && matchesCategory
            }

            val adapter = ArrayAdapter(
                this,
                android.R.layout.simple_list_item_single_choice,
                visibleGames.map {
                    "${it.name}  •  ${it.category}"
                }
            )

            gameList.adapter = adapter
        }

        searchBox.addTextChangedListener(object : TextWatcher {

            override fun beforeTextChanged(
                s: CharSequence?,
                start: Int,
                count: Int,
                after: Int
            ) {}

            override fun onTextChanged(
                s: CharSequence?,
                start: Int,
                before: Int,
                count: Int
            ) {
                refresh()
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
                    view: android.view.View?,
                    position: Int,
                    id: Long
                ) {
                    refresh()
                }
            }

        refresh()
    }

    // ADD CUSTOM GAME

    private fun showAddGameDialog() {

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(25, 10, 25, 10)
        }

        val nameInput = EditText(this).apply {
            hint = "Your game name"
        }

        val categoryInput = Spinner(this).apply {
            adapter = ArrayAdapter(
                this@MainActivity,
                android.R.layout.simple_spinner_dropdown_item,
                arrayOf(
                    "Mobile",
                    "PC",
                    "PC / Console",
                    "All Platforms"
                )
            )
        }

        layout.addView(nameInput)
        layout.addView(categoryInput)

        AlertDialog.Builder(this)
            .setTitle("Add your own game")
            .setView(layout)
            .setPositiveButton("SAVE") { _, _ ->

                val name = nameInput.text.toString().trim()

                if (name.isNotEmpty()) {

                    val game = GameItem(
                        name,
                        categoryInput.selectedItem.toString()
                    )

                    val exists = (builtInGames + customGames).any {
                        it.name.equals(name, ignoreCase = true)
                    }

                    if (!exists) {

                        customGames.add(game)
                        saveCustomGames()

                        searchBox.setText("")
                        categoryFilter.setSelection(0)

                        refreshGameList()

                        Toast.makeText(
                            this,
                            "Game saved to your library",
                            Toast.LENGTH_SHORT
                        ).show()

                    } else {
                        Toast.makeText(
                            this,
                            "This game already exists",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .setNegativeButton("CANCEL", null)
            .show()
    }

    private fun refreshGameList() {

        val query = searchBox.text.toString()
            .trim().lowercase()

        val category = categoryFilter.selectedItem?.toString()
            ?: "All Games"

        visibleGames = (builtInGames + customGames).filter { game ->

            val matchesSearch =
                game.name.lowercase().contains(query)

            val matchesCategory = when (category) {
                "Mobile" -> game.category == "Mobile"
                "PC" -> game.category == "PC"
                "PC / Console" -> game.category == "PC / Console"
                "All Platforms" -> game.category == "All Platforms"
                "My Custom Games" -> customGames.contains(game)
                else -> true
            }

            matchesSearch && matchesCategory
        }

        gameList.adapter = ArrayAdapter(
            this,
            android.R.layout.simple_list_item_single_choice,
            visibleGames.map {
                "${it.name}  •  ${it.category}"
            }
        )
    }

    // SAVE CUSTOM GAMES

    private fun saveCustomGames() {

        val array = org.json.JSONArray()

        customGames.forEach { game ->

            array.put(org.json.JSONObject().apply {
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

    // LOAD CUSTOM GAMES

    private fun loadCustomGames() {

        val saved = getSharedPreferences(
            "rpc_library",
            MODE_PRIVATE
        ).getString("custom_games", "[]") ?: "[]"

        try {

            val array = org.json.JSONArray(saved)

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

    // IMAGE GALLERY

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
}
