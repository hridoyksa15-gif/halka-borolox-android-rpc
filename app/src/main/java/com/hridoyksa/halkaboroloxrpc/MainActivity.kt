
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

data class GameItem(
    val name: String,
    val category: String,
    val platform: String = "PC"
)

class MainActivity : Activity() {

    private val bg = Color.rgb(31, 34, 40)
    private val surface = Color.rgb(43, 46, 54)
    private val surfaceDark = Color.rgb(28, 30, 36)
    private val inputBg = Color.rgb(35, 37, 44)
    private val white = Color.rgb(240, 242, 248)
    private val muted = Color.rgb(165, 169, 181)
    private val accent = Color.rgb(99, 102, 241)
    private val green = Color.rgb(65, 220, 145)
    private val yellow = Color.rgb(245, 190, 75)

    private lateinit var mainRoot: LinearLayout
    private lateinit var pageContainer: FrameLayout
    private lateinit var bottomBar: LinearLayout

    private lateinit var gameName: EditText
    private lateinit var details: EditText
    private lateinit var state: EditText
    private lateinit var platform: Spinner
    private lateinit var customPlatform: EditText
    private lateinit var activityType: Spinner
    private lateinit var searchBox: EditText
    private lateinit var categoryFilter: Spinner
    private lateinit var gameRows: LinearLayout
    private lateinit var statusText: TextView

    private lateinit var largePreview: ImageView
    private lateinit var smallPreview: ImageView
    private lateinit var largeImageUrl: EditText
    private lateinit var smallImageUrl: EditText

    private var largeImageUri: Uri? = null
    private var smallImageUri: Uri? = null
    private var selectingSmall = false
    private var selectedGame: String? = null
    private var currentPage = "Home"

    private val customGames = mutableListOf<GameItem>()
    private val presets = mutableListOf<String>()

    private val builtInGames = listOf(
        GameItem("Grand Theft Auto VI", "PC / Console", "PlayStation"),
        GameItem("Grand Theft Auto V", "PC / Console", "PC"),
        GameItem("Red Dead Redemption 2", "PC / Console", "PC"),
        GameItem("GTA San Andreas", "PC / Console", "PC"),
        GameItem("Minecraft", "All Platforms", "All"),
        GameItem("Forza Horizon 5", "PC / Console", "Xbox"),
        GameItem("God of War Ragnarök", "PC / Console", "PlayStation"),
        GameItem("The Last of Us Part II", "PC / Console", "PlayStation"),
        GameItem("Elden Ring", "PC / Console", "PC"),
        GameItem("Cyberpunk 2077", "PC / Console", "PC"),
        GameItem("Marvel's Spider-Man 2", "PC / Console", "PlayStation"),
        GameItem("Hogwarts Legacy", "PC / Console", "PC"),
        GameItem("Fortnite", "All Platforms", "All"),
        GameItem("Roblox", "All Platforms", "All"),
        GameItem("Valorant", "PC", "PC"),
        GameItem("Counter-Strike 2", "PC", "Steam"),
        GameItem("PUBG Mobile", "Mobile", "Android"),
        GameItem("Free Fire", "Mobile", "Android"),
        GameItem("Call of Duty Mobile", "Mobile", "Android"),
        GameItem("Mobile Legends", "Mobile", "Android"),
        GameItem("Clash of Clans", "Mobile", "Android"),
        GameItem("Among Us", "All Platforms", "All")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        loadCustomGames()
        loadPresets()
        buildAppShell()
        showPage("Home")
    }

    private fun dp(value: Int): Int {
        return (value * resources.displayMetrics.density).toInt()
    }

    private fun rounded(
        color: Int,
        radius: Int = 16,
        strokeColor: Int = Color.TRANSPARENT
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeColor != Color.TRANSPARENT) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun text(
        value: String,
        size: Float = 14f,
        color: Int = white,
        bold: Boolean = false
    ): TextView {
        return TextView(this).apply {
            text = value
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(null, Typeface.BOLD)
        }
    }

    private fun vertical(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }
    }

    private fun horizontal(): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun pageScroll(): ScrollView {
        return ScrollView(this).apply {
            isFillViewport = true
            clipToPadding = false
            setPadding(dp(16), dp(16), dp(16), dp(24))
        }
    }

    private fun card(parent: LinearLayout): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
            background = rounded(surface, 17, Color.rgb(57, 60, 69))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
            parent.addView(this)
        }
    }

    private fun sectionTitle(parent: LinearLayout, value: String) {
        parent.addView(text(value, 17f, white, true).apply {
            setPadding(0, dp(5), 0, dp(12))
        })
    }

    private fun label(parent: LinearLayout, value: String) {
        parent.addView(text(value, 12f, muted, true).apply {
            letterSpacing = 0.04f
            setPadding(0, dp(12), 0, dp(7))
        })
    }

    private fun field(
        parent: LinearLayout,
        hintValue: String,
        singleLine: Boolean = true
    ): EditText {
        return EditText(this).apply {
            hint = hintValue
            textSize = 14f
            setTextColor(white)
            setHintTextColor(muted)
            setSingleLine(singleLine)
            setPadding(dp(13), dp(12), dp(13), dp(12))
            background = rounded(inputBg, 10)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                if (singleLine) dp(49) else dp(90)
            ).apply {
                bottomMargin = dp(8)
            }
            parent.addView(this)
        }
    }

    private fun button(
        parent: LinearLayout,
        title: String,
        color: Int = inputBg,
        textColor: Int = white,
        action: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = title
            textSize = 14f
            gravity = Gravity.CENTER
            setTextColor(textColor)
            setTypeface(null, Typeface.BOLD)
            background = rounded(color, 11)
            setPadding(dp(13), dp(14), dp(13), dp(14))
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
            parent.addView(this, LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(9)
            })
        }
    }

    private fun buildAppShell() {
        mainRoot = vertical().apply {
            setBackgroundColor(bg)
        }

        pageContainer = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        bottomBar = horizontal().apply {
            setBackgroundColor(surfaceDark)
            setPadding(dp(5), dp(8), dp(5), dp(8))
            elevation = dp(12).toFloat()
        }

        mainRoot.addView(pageContainer)
        mainRoot.addView(bottomBar, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(68)
        ))

        setContentView(mainRoot)
        buildBottomNavigation()
    }

    private fun buildBottomNavigation() {
        bottomBar.removeAllViews()

        val items = listOf(
            "Home" to "⌂",
            "Games" to "🎮",
            "Create" to "+",
            "Presets" to "☆",
            "Settings" to "⚙"
        )

        items.forEach { item ->
            val selected = currentPage == item.first

            val navItem = vertical().apply {
                gravity = Gravity.CENTER
                setPadding(dp(2), dp(2), dp(2), dp(2))
                isClickable = true
                isFocusable = true
                setOnClickListener {
                    showPage(item.first)
                }
            }

            navItem.addView(text(
                item.second,
                21f,
                if (selected) accent else muted,
                true
            ).apply {
                gravity = Gravity.CENTER
            })

            navItem.addView(text(
                item.first,
                10f,
                if (selected) accent else muted,
                selected
            ).apply {
                gravity = Gravity.CENTER
                setPadding(0, dp(3), 0, 0)
            })

            bottomBar.addView(navItem, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.MATCH_PARENT,
                1f
            ))
        }
    }

    
    private fun showPage(page: String) {
        currentPage = page
        buildBottomNavigation()
        pageContainer.removeAllViews()

        val content = when (page) {
            "Home" -> buildHomePage()
            "Games" -> buildGamesPage()
            "Create" -> buildCreatePage()
            "Custom RPC" -> buildCustomRpcPage()
            "Presets" -> buildPresetsPage()
            "Settings" -> buildSettingsPage()
            else -> buildHomePage()
        }

        pageContainer.addView(content)
    }

    private fun createPage(title: String): LinearLayout {
        val wrapper = vertical()

        val toolbar = horizontal().apply {
            setPadding(dp(18), dp(13), dp(18), dp(13))
            setBackgroundColor(surfaceDark)
        }

        toolbar.addView(text(
            "HALKA BOROLOX",
            19f,
            accent,
            true
        ), LinearLayout.LayoutParams(0, dp(34), 1f))

        toolbar.addView(text(
            title,
            14f,
            white,
            true
        ).apply {
            gravity = Gravity.CENTER_VERTICAL
        })

        wrapper.addView(toolbar)

        val scroll = pageScroll()
        val content = vertical()
        scroll.addView(content)
        wrapper.addView(scroll)

        return wrapper
    }

    private fun buildHomePage(): View {
        val wrapper = createPage("RPC")

        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val intro = card(content)
        intro.addView(text("Welcome to", 14f, muted))
        intro.addView(text(
            "Halka Borolox RPC",
            25f,
            white,
            true
        ))
        intro.addView(text(
            "Your personal Rich Presence controller",
            13f,
            muted
        ).apply {
            setPadding(0, dp(5), 0, dp(10))
        })

        val profile = card(content)
        profile.addView(text(
            "DISCORD PROFILE",
            12f,
            muted,
            true
        ))

        val profileRow = horizontal()

        val avatar = TextView(this).apply {
            text = "D"
            textSize = 26f
            gravity = Gravity.CENTER
            setTextColor(white)
            setTypeface(null, Typeface.BOLD)
            background = rounded(accent, 50)
        }

        profileRow.addView(avatar, LinearLayout.LayoutParams(
            dp(58), dp(58)
        ))

        val profileInfo = vertical().apply {
            setPadding(dp(12), 0, 0, 0)
        }

        profileInfo.addView(text(
            "Discord account",
            16f,
            white,
            true
        ))
        profileInfo.addView(text(
            "Connect your account to get started",
            11f,
            muted
        ))

        profileRow.addView(profileInfo)
        profile.addView(profileRow)

        button(profile, "CONNECT DISCORD", accent) {
            toast("Discord OAuth connection will be added separately")
        }

        val presence = card(content)
        presence.addView(text(
            "CURRENT PRESENCE",
            13f,
            white,
            true
        ))
        presence.addView(text(
            "No active status",
            14f,
            muted
        ).apply {
            setPadding(0, dp(12), 0, dp(5))
        })

        val quick = card(content)
        sectionTitle(quick, "QUICK ACCESS")

        val quickItems = listOf(
            "Browse Games" to "Games",
            "Create Presence" to "Create",
            "Saved Presets" to "Presets"
        )

        quickItems.forEach { item ->
            button(quick, item.first, inputBg) {
                showPage(item.second)
            }
        }

        val note = card(content)
        note.addView(text(
            "MADE FOR YOUR CUSTOM RPC",
            12f,
            accent,
            true
        ))
        note.addView(text(
            "Choose games, customize your activity and prepare your own presence.",
            13f,
            muted
        ))

        return wrapper
    }

    private fun buildCreatePage(): View {
        val wrapper = createPage("Create")

        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val intro = card(content)
        intro.addView(text(
            "Create presence",
            23f,
            white,
            true
        ))
        intro.addView(text(
            "Choose what kind of activity you want to create.",
            13f,
            muted
        ).apply {
            setPadding(0, dp(7), 0, 0)
        })

        createOption(
            content,
            "Custom RPC",
            "Create an activity with your own details and artwork.",
            "◇",
            accent
        ) {
            showPage("Custom RPC")
        }

        createOption(
            content,
            "Games",
            "Choose a game and select its gaming platform.",
            "G",
            green
        ) {
            showPage("Games")
        }

        createOption(
            content,
            "Media RPC",
            "Prepare music and video activity details.",
            "♫",
            yellow
        ) {
            toast("Media RPC setup will be added")
        }

        createOption(
            content,
            "Apps RPC",
            "Create activity for software and applications.",
            "▣",
            Color.rgb(65, 180, 245)
        ) {
            toast("Apps RPC setup will be added")
        }

        createOption(
            content,
            "Presets",
            "Reuse your saved presence configurations.",
            "☆",
            yellow
        ) {
            showPage("Presets")
        }

        return wrapper
    }

    private fun createOption(
        parent: LinearLayout,
        title: String,
        description: String,
        symbol: String,
        iconColor: Int,
        action: () -> Unit
    ) {
        val item = card(parent)
        val row = horizontal()

        val iconBox = TextView(this).apply {
            text = symbol
            textSize = 25f
            gravity = Gravity.CENTER
            setTextColor(iconColor)
            background = rounded(surfaceDark, 12)
        }

        row.addView(iconBox, LinearLayout.LayoutParams(
            dp(54), dp(54)
        ))

        val info = vertical().apply {
            setPadding(dp(13), 0, 0, 0)
        }

        info.addView(text(title, 16f, white, true))
        info.addView(text(
            description,
            12f,
            muted
        ).apply {
            setPadding(0, dp(4), 0, 0)
        })

        row.addView(info, LinearLayout.LayoutParams(
            0,
            ViewGroup.LayoutParams.WRAP_CONTENT,
            1f
        ))

        item.addView(row)
        item.isClickable = true
        item.isFocusable = true
        item.setOnClickListener { action() }
    }

    private fun buildGamesPage(): View {
        val wrapper = createPage("Games")

        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val intro = card(content)
        intro.addView(text(
            "Game Library",
            22f,
            white,
            true
        ))
        intro.addView(text(
            "Find your favorite game and choose its platform.",
            13f,
            muted
        ))

        val library = card(content)

        label(library, "SEARCH YOUR GAME")
        searchBox = field(library, "Search games...")

        label(library, "GAME CATEGORY")
        categoryFilter = makeGameSpinner(
            library,
            arrayOf(
                "All Games",
                "Mobile",
                "PC",
                "PC / Console",
                "All Platforms",
                "My Custom Games"
            )
        )

        label(library, "GAMING PLATFORM")
        val platformFilter = makeGameSpinner(
            library,
            arrayOf(
                "All Platforms",
                "PlayStation",
                "Xbox",
                "Steam",
                "PC",
                "Android",
                "Nintendo",
                "Custom"
            )
        )

        gameRows = vertical()
        library.addView(gameRows)

        button(library, "+ ADD YOUR OWN GAME", accent) {
            showAddGameDialog()
        }

        button(library, "USE SELECTED GAME", green, Color.BLACK) {
            val selected = selectedGame

            if (selected == null) {
                toast("Please select a game first")
            } else {
                showPage("Custom RPC")
                gameName.setText(selected)
                toast("$selected selected")
            }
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
                refreshGameList(
                    platformFilter.selectedItem?.toString()
                        ?: "All Platforms"
                )
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        val filterListener =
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
                    refreshGameList(
                        platformFilter.selectedItem?.toString()
                            ?: "All Platforms"
                    )
                }
            }

        categoryFilter.onItemSelectedListener = filterListener
        platformFilter.onItemSelectedListener = filterListener

        refreshGameList()
        return wrapper
    }

    private fun makeGameSpinner(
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
                return TextView(this@MainActivity).apply {
                    text = values[position]
                    textSize = 14f
                    setTextColor(white)
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(13), 0, dp(13), 0)
                }
            }

            override fun getDropDownView(
                position: Int,
                convertView: View?,
                parent: ViewGroup
            ): View {
                return TextView(this@MainActivity).apply {
                    text = values[position]
                    textSize = 14f
                    setTextColor(white)
                    setPadding(dp(14), dp(13), dp(14), dp(13))
                    setBackgroundColor(surfaceDark)
                }
            }
        }

        spinner.adapter = adapter
        spinner.background = rounded(inputBg, 10)

        parent.addView(spinner, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT,
            dp(48)
        ).apply {
            bottomMargin = dp(8)
        })

        return spinner
    }

    private fun refreshGameList(
        platformFilter: String = "All Platforms"
    ) {
        if (!::gameRows.isInitialized ||
            !::searchBox.isInitialized ||
            !::categoryFilter.isInitialized
        ) return

        val query = searchBox.text.toString().trim().lowercase()
        val category = categoryFilter.selectedItem?.toString()
            ?: "All Games"

        val games = (builtInGames + customGames).filter { game ->

            val matchesSearch = game.name.lowercase()
                .contains(query)

            val matchesCategory = when (category) {
                "Mobile" -> game.category == "Mobile"
                "PC" -> game.category == "PC"
                "PC / Console" -> game.category == "PC / Console"
                "All Platforms" -> game.category == "All Platforms"
                "My Custom Games" -> customGames.contains(game)
                else -> true
            }

            val matchesPlatform =
                platformFilter == "All Platforms" ||
                game.platform.equals(platformFilter, true) ||
                game.platform == "All" ||
                (platformFilter == "PC" &&
                    game.category == "PC / Console")

            matchesSearch && matchesCategory && matchesPlatform
        }

        gameRows.removeAllViews()
        selectedGame = null

        if (games.isEmpty()) {
            gameRows.addView(text(
                "No games found. Try another search.",
                13f,
                muted
            ).apply {
                setPadding(0, dp(15), 0, dp(15))
            })
            return
        }

        games.forEach { game ->
            val row = horizontal().apply {
                setPadding(dp(12), dp(13), dp(12), dp(13))
                background = rounded(inputBg, 11)
                isClickable = true
                isFocusable = true
            }

            val gameIcon = TextView(this).apply {
                text = when (game.platform) {
                    "PlayStation" -> "P"
                    "Xbox" -> "X"
                    "Steam" -> "S"
                    "Android" -> "A"
                    "Nintendo" -> "N"
                    else -> "G"
                }
                textSize = 19f
                setTypeface(null, Typeface.BOLD)
                setTextColor(accent)
            }

            row.addView(gameIcon)

            val info = vertical().apply {
                setPadding(dp(12), 0, dp(5), 0)
            }

            info.addView(text(game.name, 14f, white, true))
            info.addView(text(
                "${game.category}  •  ${game.platform}",
                11f,
                muted
            ).apply {
                setPadding(0, dp(4), 0, 0)
            })

            row.addView(info, LinearLayout.LayoutParams(
                0,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                1f
            ))

            val check = text("○", 22f, muted)
            row.addView(check)

            row.setOnClickListener {
                selectedGame = game.name
                refreshGameSelection()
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

    private fun refreshGameSelection() {
        if (!::gameRows.isInitialized) return

        for (index in 0 until gameRows.childCount) {
            val row = gameRows.getChildAt(index) as? LinearLayout
                ?: continue

            val check = row.getChildAt(2) as? TextView
                ?: continue

            val selected = row.tag == selectedGame

            check.text = if (selected) "●" else "○"
            check.setTextColor(if (selected) green else muted)

            row.background = rounded(
                if (selected) Color.rgb(43, 65, 67) else inputBg,
                11
            )
        }
    }
    
    private fun buildCustomRpcPage(): View {
        val wrapper = createPage("Custom RPC")
        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val intro = card(content)
        intro.addView(text("Customize your presence", 22f, white, true))
        intro.addView(text(
            "Create your own activity details and artwork.",
            13f, muted
        ))

        val basic = card(content)
        sectionTitle(basic, "ACTIVITY DETAILS")

        label(basic, "ACTIVITY TYPE")
        activityType = makeGameSpinner(
            basic,
            arrayOf("Playing", "Listening", "Watching", "Competing")
        )

        label(basic, "GAME OR APP NAME")
        gameName = field(basic, "Enter game or app name")

        label(basic, "DESCRIPTION")
        details = field(basic, "What are you doing?", false)

        label(basic, "SECONDARY STATUS")
        state = field(basic, "Example: Exploring the city")

        label(basic, "GAMING PLATFORM")
        platform = makeGameSpinner(
            basic,
            arrayOf(
                "PC", "Steam", "PlayStation", "Xbox",
                "Android", "Nintendo", "Custom"
            )
        )

        label(basic, "CUSTOM PLATFORM NAME")
        customPlatform = field(basic, "Enter custom platform")

        val artwork = card(content)
        sectionTitle(artwork, "ACTIVITY ARTWORK")

        largePreview = ImageView(this).apply {
            background = rounded(surfaceDark, 12)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_menu_gallery)
        }

        artwork.addView(largePreview, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, dp(145)
        ))

        button(artwork, "CHOOSE LARGE IMAGE", inputBg) {
            chooseImage(false)
        }

        largeImageUrl = field(artwork, "Large image URL")

        smallPreview = ImageView(this).apply {
            background = rounded(surfaceDark, 50)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_menu_gallery)
        }

        artwork.addView(smallPreview, LinearLayout.LayoutParams(
            dp(65), dp(65)
        ))

        button(artwork, "CHOOSE SMALL IMAGE", inputBg) {
            chooseImage(true)
        }

        smallImageUrl = field(artwork, "Small image URL")

        val saveCard = card(content)
        sectionTitle(saveCard, "SAVE YOUR ACTIVITY")

        statusText = text(
            "Your activity is ready to customize.",
            12f, muted
        )
        saveCard.addView(statusText)

        button(saveCard, "SAVE AS PRESET", accent) {
            saveCurrentPreset()
        }

        button(saveCard, "PREVIEW ACTIVITY", green, Color.BLACK) {
            val name = gameName.text.toString().trim()
            if (name.isEmpty()) {
                toast("Please enter a game or app name")
            } else {
                statusText.text =
                    "Preview: ${activityType.selectedItem} $name"
                statusText.setTextColor(green)
                toast("Activity preview prepared")
            }
        }

        button(saveCard, "CONNECT / PUBLISH TO DISCORD", inputBg) {
            toast("Discord RPC publishing is not connected yet")
        }

        return wrapper
    }

    private fun buildPresetsPage(): View {
        val wrapper = createPage("Presets")
        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val intro = card(content)
        intro.addView(text("Saved Presets", 22f, white, true))
        intro.addView(text(
            "Your saved activity configurations.",
            13f, muted
        ))

        val listCard = card(content)
        sectionTitle(listCard, "MY PRESETS")

        if (presets.isEmpty()) {
            listCard.addView(text(
                "No saved presets yet.",
                13f, muted
            ))
            button(listCard, "CREATE A PRESET", accent) {
                showPage("Custom RPC")
            }
        } else {
            presets.toList().forEachIndexed { index, value ->
                val data = try {
                    JSONObject(value)
                } catch (_: Exception) {
                    JSONObject()
                }

                val name = data.optString("name", "My Activity")
                val description = data.optString("details", "")

                val item = card(listCard)
                item.addView(text(name, 16f, white, true))
                item.addView(text(
                    description.ifEmpty { "Custom activity" },
                    12f, muted
                ).apply {
                    setPadding(0, dp(5), 0, dp(10))
                })

                button(item, "USE THIS PRESET", accent) {
                    applyPreset(value)
                }

                button(item, "DELETE PRESET", inputBg) {
                    presets.removeAt(index)
                    savePresets()
                    showPage("Presets")
                    toast("Preset deleted")
                }
            }
        }

        return wrapper
    }

    private fun applyPreset(value: String) {
        try {
            val data = JSONObject(value)

            showPage("Custom RPC")

            gameName.setText(data.optString("name"))
            details.setText(data.optString("details"))
            state.setText(data.optString("state"))
            largeImageUrl.setText(data.optString("largeImage"))
            smallImageUrl.setText(data.optString("smallImage"))

            val activity = data.optString("activity", "Playing")
            val platformName = data.optString("platform", "PC")

            for (i in 0 until activityType.count) {
                if (activityType.getItemAtPosition(i).toString() == activity) {
                    activityType.setSelection(i)
                    break
                }
            }

            for (i in 0 until platform.count) {
                if (platform.getItemAtPosition(i).toString() == platformName) {
                    platform.setSelection(i)
                    break
                }
            }

            customPlatform.setText(data.optString("customPlatform"))

            toast("Preset loaded")
        } catch (_: Exception) {
            toast("Could not load this preset")
        }
    }

    private fun buildSettingsPage(): View {
        val wrapper = createPage("Settings")
        val content = (wrapper.getChildAt(1) as ScrollView)
            .getChildAt(0) as LinearLayout

        val appCard = card(content)
        sectionTitle(appCard, "APPLICATION")
        appCard.addView(text(
            "Halka Borolox RPC",
            20f, white, true
        ))
        appCard.addView(text(
            "Version 1.0",
            12f, muted
        ))

        val discordCard = card(content)
        sectionTitle(discordCard, "DISCORD CONNECTION")
        discordCard.addView(text(
            "Discord OAuth and Rich Presence publishing are not connected yet.",
            13f, muted
        ))

        val dataCard = card(content)
        sectionTitle(dataCard, "DATA MANAGEMENT")

        button(dataCard, "CLEAR CUSTOM GAMES", inputBg) {
            AlertDialog.Builder(this)
                .setTitle("Clear custom games?")
                .setMessage("All games added by you will be removed.")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("CLEAR") { _, _ ->
                    customGames.clear()
                    saveCustomGames()
                    toast("Custom games cleared")
                    showPage("Settings")
                }
                .show()
        }

        button(dataCard, "CLEAR ALL PRESETS", inputBg) {
            AlertDialog.Builder(this)
                .setTitle("Clear all presets?")
                .setMessage("This action cannot be undone.")
                .setNegativeButton("CANCEL", null)
                .setPositiveButton("CLEAR") { _, _ ->
                    presets.clear()
                    savePresets()
                    toast("All presets cleared")
                    showPage("Settings")
                }
                .show()
        }

        val about = card(content)
        sectionTitle(about, "ABOUT")
        about.addView(text(
            "Made for custom Rich Presence experiences.",
            13f, muted
        ))

        return wrapper
    }

    private fun saveCurrentPreset() {
        val name = gameName.text.toString().trim()

        if (name.isEmpty()) {
            toast("Please enter a game or app name")
            return
        }

        val data = JSONObject().apply {
            put("name", name)
            put("details", details.text.toString())
            put("state", state.text.toString())
            put("activity", activityType.selectedItem.toString())
            put("platform", platform.selectedItem.toString())
            put("customPlatform", customPlatform.text.toString())
            put("largeImage", largeImageUrl.text.toString())
            put("smallImage", smallImageUrl.text.toString())
        }

        presets.add(data.toString())
        savePresets()
        toast("Preset saved successfully")
    }

    private fun savePresets() {
        val array = JSONArray()
        presets.forEach { array.put(it) }

        getSharedPreferences("halka_rpc_data", MODE_PRIVATE)
            .edit()
            .putString("presets_json", array.toString())
            .apply()
    }

    private fun loadPresets() {
        presets.clear()

        val saved = getSharedPreferences(
            "halka_rpc_data", MODE_PRIVATE
        ).getString("presets_json", "[]") ?: "[]"

        try {
            val array = JSONArray(saved)
            for (i in 0 until array.length()) {
                presets.add(array.getString(i))
            }
        } catch (_: Exception) {
            presets.clear()
        }
    }

    private fun showAddGameDialog() {
        val layout = vertical().apply {
            setPadding(dp(20), dp(8), dp(20), 0)
        }

        val nameInput = field(layout, "Game name")

        label(layout, "GAME CATEGORY")
        val categorySpinner = makeGameSpinner(
            layout,
            arrayOf("Mobile", "PC", "PC / Console", "All Platforms")
        )

        label(layout, "GAMING PLATFORM")
        val platformSpinner = makeGameSpinner(
            layout,
            arrayOf(
                "PC", "Steam", "PlayStation", "Xbox",
                "Android", "Nintendo", "All", "Custom"
            )
        )

        AlertDialog.Builder(this)
            .setTitle("Add custom game")
            .setView(layout)
            .setNegativeButton("CANCEL", null)
            .setPositiveButton("ADD") { _, _ ->
                val name = nameInput.text.toString().trim()

                if (name.isEmpty()) {
                    toast("Please enter a game name")
                } else {
                    val game = GameItem(
                        name,
                        categorySpinner.selectedItem.toString(),
                        platformSpinner.selectedItem.toString()
                    )

                    if (customGames.any {
                            it.name.equals(name, true)
                        } || builtInGames.any {
                            it.name.equals(name, true)
                        }) {
                        toast("This game already exists")
                    } else {
                        customGames.add(game)
                        saveCustomGames()
                        toast("Game added successfully")
                        if (::gameRows.isInitialized) {
                            refreshGameList()
                        }
                    }
                }
            }
            .show()
    }

    private fun saveCustomGames() {
        val array = JSONArray()

        customGames.forEach { game ->
            array.put(JSONObject().apply {
                put("name", game.name)
                put("category", game.category)
                put("platform", game.platform)
            })
        }

        getSharedPreferences("halka_rpc_data", MODE_PRIVATE)
            .edit()
            .putString("custom_games_json", array.toString())
            .apply()
    }

    private fun loadCustomGames() {
        customGames.clear()

        val saved = getSharedPreferences(
            "halka_rpc_data", MODE_PRIVATE
        ).getString("custom_games_json", "[]") ?: "[]"

        try {
            val array = JSONArray(saved)

            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)

                customGames.add(
                    GameItem(
                        item.optString("name"),
                        item.optString("category"),
                        item.optString("platform", "PC")
                    )
                )
            }
        } catch (_: Exception) {
            customGames.clear()
        }
    }

    private fun chooseImage(small: Boolean) {
        selectingSmall = small

        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }

        try {
            startActivityForResult(intent, 2001)
        } catch (_: Exception) {
            toast("Image picker is not available")
        }
    }

    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 2001 && resultCode == Activity.RESULT_OK) {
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
                if (::smallPreview.isInitialized) {
                    smallPreview.setImageURI(uri)
                }
                if (::smallImageUrl.isInitialized) {
                    smallImageUrl.setText(uri.toString())
                }
            } else {
                largeImageUri = uri
                if (::largePreview.isInitialized) {
                    largePreview.setImageURI(uri)
                }
                if (::largeImageUrl.isInitialized) {
                    largeImageUrl.setText(uri.toString())
                }
            }

            toast("Image selected")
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

    
