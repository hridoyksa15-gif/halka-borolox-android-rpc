package com.hridoyksa.halkaboroloxrpc

import android.app.Activity
import android.app.AlertDialog
import android.app.Application
import android.content.ActivityNotFoundException
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.util.Log
import com.discord.socialsdk.DiscordSocialSdkInit
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException
import java.io.DataOutputStream
import java.util.UUID
import java.lang.ref.WeakReference
import java.net.HttpURLConnection
import java.net.URL

data class GameItem(
    val name: String,
    val category: String,
    val platform: String = "PC"
)

class MainActivity : Activity() {

    private val bg = Color.rgb(14, 18, 30)
    private val surface = Color.rgb(24, 31, 48)
    private val surfaceDark = Color.rgb(19, 25, 40)
    private val inputBg = Color.rgb(31, 40, 59)
    private val white = Color.rgb(242, 246, 255)
    private val muted = Color.rgb(151, 164, 187)
    private val accent = Color.rgb(65, 132, 255)
    private val green = Color.rgb(52, 211, 153)
    private val yellow = Color.rgb(250, 190, 75)
    private val red = Color.rgb(248, 95, 110)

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

    private lateinit var largePreview: ImageView
    private lateinit var smallPreview: ImageView

    private var largeImageUrl = ""
    private var smallImageUrl = ""
    private var selectingSmall = false

    private var selectedGame = ""
    private var currentPage = "Home"

    private val discordApplicationId = "1582520786910974155"
    private var discordReady = false
    private var discordSdkStarted = false
    private var discordLoginPending = false
    private var discordDisplayName: String? = null
    private var discordUsername: String? = null
    private var discordAvatarUrl: String? = null
    private var discordUserId: String? = null
    private var discordBannerUrl: String? = null
    private var discordAccentColor: Int? = null
    private var discordBio: String? = null
    private var discordPublicFlags: Long = 0L
    private var discordPrimaryGuildTag: String? = null
    private var discordPrimaryGuildBadgeUrl: String? = null
    private var discordAvatarDecorationUrl: String? = null
    private var firstCallbackPumpTick = true
    private var discordActivityLifecycleCallbacks: Application.ActivityLifecycleCallbacks? = null
    private val discordCallbackHandler = Handler(Looper.getMainLooper())
    private val discordCallbackPump = object : Runnable {
        override fun run() {
            if (!discordSdkStarted) return

            if (firstCallbackPumpTick) {
                diagnosticStep("step=callback_pump.tick phase=before")
            }
            val callbacksRan = try {
                nativeRunCallbacks()
            } catch (error: UnsatisfiedLinkError) {
                Log.e("HalkaBoroloxRPC", "Discord callback pump is unavailable.", error)
                false
            } catch (error: RuntimeException) {
                Log.e("HalkaBoroloxRPC", "Discord callback pump threw an exception.", error)
                false
            }

            if (firstCallbackPumpTick) {
                diagnosticStep(
                    "step=callback_pump.tick phase=after result=$callbacksRan"
                )
                firstCallbackPumpTick = false
            }

            if (callbacksRan) {
                discordCallbackHandler.postDelayed(this, 16L)
            } else {
                onDiscordAuthError("Discord SDK callback processing stopped.")
            }
        }
    }

    private val customGames = mutableListOf<GameItem>()
    private val presets = mutableListOf<JSONObject>()

    private val builtInGames = mutableListOf(
        GameItem("Grand Theft Auto VI", "Adventure", "PC / Console"),
        GameItem("Grand Theft Auto V", "Adventure", "PC / Console"),
        GameItem("Red Dead Redemption 2", "Adventure", "PC / Console"),
        GameItem("GTA San Andreas", "Adventure", "PC / Mobile"),
        GameItem("Minecraft", "Sandbox", "PC / Mobile"),
        GameItem("Forza Horizon 5", "Racing", "PC / Xbox"),
        GameItem("Forza Motorsport", "Racing", "PC / Xbox"),
        GameItem("God of War Ragnarök", "Adventure", "PlayStation / PC"),
        GameItem("The Last of Us Part II", "Adventure", "PlayStation / PC"),
        GameItem("Elden Ring", "RPG", "PC / Console"),
        GameItem("Cyberpunk 2077", "RPG", "PC / Console"),
        GameItem("Marvel's Spider-Man 2", "Adventure", "PlayStation / PC"),
        GameItem("Hogwarts Legacy", "Adventure", "PC / Console"),
        GameItem("Fortnite", "Action", "PC / Console / Mobile"),
        GameItem("Roblox", "Sandbox", "PC / Mobile"),
        GameItem("Valorant", "Shooter", "PC"),
        GameItem("Counter-Strike 2", "Shooter", "PC"),
        GameItem("PUBG Mobile", "Shooter", "Android / iOS"),
        GameItem("Free Fire", "Shooter", "Android / iOS"),
        GameItem("Call of Duty Mobile", "Shooter", "Android / iOS"),
        GameItem("Mobile Legends", "MOBA", "Android / iOS"),
        GameItem("Clash of Clans", "Strategy", "Android / iOS"),
        GameItem("Among Us", "Party", "PC / Mobile"),
        GameItem("EA Sports FC 26", "Sports", "PC / Console"),
        GameItem("eFootball", "Sports", "PC / Mobile"),
        GameItem("Red Dead Redemption", "Adventure", "Console"),
        GameItem("The Witcher 3", "RPG", "PC / Console"),
        GameItem("Resident Evil 4", "Horror", "PC / Console"),
        GameItem("Resident Evil Village", "Horror", "PC / Console"),
        GameItem("Need for Speed Unbound", "Racing", "PC / Console"),
        GameItem("Euro Truck Simulator 2", "Simulation", "PC"),
        GameItem("American Truck Simulator", "Simulation", "PC"),
        GameItem("The Sims 4", "Simulation", "PC / Console"),
        GameItem("Microsoft Flight Simulator", "Simulation", "PC / Xbox"),
        GameItem("Hollow Knight", "Adventure", "PC / Console"),
        GameItem("Terraria", "Sandbox", "PC / Mobile"),
        GameItem("Stardew Valley", "Simulation", "PC / Mobile"),
        GameItem("Apex Legends", "Shooter", "PC / Console"),
        GameItem("Overwatch 2", "Shooter", "PC / Console"),
        GameItem("Rainbow Six Siege", "Shooter", "PC / Console"),
        GameItem("Dota 2", "MOBA", "PC"),
        GameItem("League of Legends", "MOBA", "PC"),
        GameItem("Genshin Impact", "RPG", "PC / Mobile"),
        GameItem("Honkai: Star Rail", "RPG", "PC / Mobile"),
        GameItem("Asphalt 9", "Racing", "PC / Mobile"),
        GameItem("Brawl Stars", "Action", "Mobile"),
        GameItem("Subway Surfers", "Arcade", "Mobile"),
        GameItem("God of War", "Adventure", "PlayStation / PC"),
        GameItem("Uncharted 4", "Adventure", "PlayStation / PC"),
        GameItem("Ghost of Tsushima", "Adventure", "PlayStation / PC"),
        GameItem("The Legend of Zelda: Breath of the Wild", "Adventure", "Nintendo"),
        GameItem("Super Mario Odyssey", "Adventure", "Nintendo")
    )

    private external fun nativeStart(applicationId: String): Boolean

    private external fun nativeAuthorize(): Boolean
    
        private external fun nativeRestoreSession(
        accessToken: String,
        refreshToken: String,
        expiresAtMillis: Long,
        tokenType: Int
    ): Boolean

    private external fun nativeUpdateActivityReference(): Boolean

    private external fun nativeRunCallbacks(): Boolean

    private external fun nativeUpdatePresence(
    game: String,
    details: String,
    state: String,
    largeImage: String,
    smallImage: String,
    activityType: String
): Boolean

    private external fun nativeClearPresence(): Boolean

    private external fun nativeStop(): Boolean

    companion object {
        init {
            System.loadLibrary("halka_rpc")
        }
    }

    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        CrashDiagnostics.install(this)
        CrashDiagnostics.capturePreviousExit(this)
        diagnosticStep("app.onCreate diagnostics initialized")

        diagnosticStep("step=sdk_context phase=before")
        DiscordSocialSdkInit.setEngineActivity(this)
        diagnosticStep("step=sdk_context phase=after")
        registerDiscordActivityDiagnostics()

        loadCustomGames()
        loadPresets()
        buildAppShell()
        showPage("Home")

        if (
            Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission("android.permission.POST_NOTIFICATIONS") !=
            android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf("android.permission.POST_NOTIFICATIONS"),
                1001
            )
        }
    }
    

    override fun onResume() {
        super.onResume()
        if (discordLoginPending) {
            firstCallbackPumpTick = true
            diagnosticStep("step=callback_pump.resumed_after_discord_authorization")
        }
        diagnosticStep("step=activity.onResume phase=before_native_activity_reference")
        val activityReferenceUpdated = try {
            nativeUpdateActivityReference()
        } catch (error: UnsatisfiedLinkError) {
            Log.e("HalkaBoroloxRPC", "Could not update the Discord SDK Activity reference.", error)
            false
        } catch (error: RuntimeException) {
            Log.e("HalkaBoroloxRPC", "Could not update the Discord SDK Activity reference.", error)
            false
        }
        if (activityReferenceUpdated) {
            discordSdkStarted = true
            startDiscordCallbackPump()
        }
        diagnosticStep("step=activity.onResume phase=after_native_activity_reference")
    }

    private fun registerDiscordActivityDiagnostics() {
        diagnosticStep("step=auth_activity_monitor phase=before_register")
        val callbacks = object : Application.ActivityLifecycleCallbacks {
            private fun logActivityStep(activity: Activity, event: String) {
                if (activity.javaClass.name == "com.discord.socialsdk.AuthenticationActivity") {
                    diagnosticStep(
                        "step=authentication_activity.$event activity=${activity.javaClass.name}"
                    )
                }
            }

            override fun onActivityCreated(activity: Activity, state: Bundle?) =
                logActivityStep(activity, "created")

            override fun onActivityStarted(activity: Activity) =
                logActivityStep(activity, "started")

            override fun onActivityResumed(activity: Activity) =
                logActivityStep(activity, "resumed")

            override fun onActivityPaused(activity: Activity) =
                logActivityStep(activity, "paused")

            override fun onActivityStopped(activity: Activity) =
                logActivityStep(activity, "stopped")

            override fun onActivitySaveInstanceState(activity: Activity, state: Bundle) =
                logActivityStep(activity, "save_instance_state")

            override fun onActivityDestroyed(activity: Activity) =
                logActivityStep(activity, "destroyed")

            override fun onActivityPreCreated(activity: Activity, state: Bundle?) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    logActivityStep(activity, "pre_created")
                }
            }
        }
        discordActivityLifecycleCallbacks = callbacks
        application.registerActivityLifecycleCallbacks(callbacks)
        diagnosticStep("step=auth_activity_monitor phase=after_register")
    }


private fun startDiscordCallbackPump() {
    diagnosticStep("step=callback_pump.start phase=before")

    discordCallbackHandler.removeCallbacks(discordCallbackPump)
    val posted = discordCallbackHandler.post(discordCallbackPump)

    diagnosticStep("step=callback_pump.start phase=after posted=$posted")
}

    private fun diagnosticStep(message: String) {
        Log.i("HalkaBoroloxRPC", message)
        CrashDiagnostics.record(this, message)
    }

    fun onNativeDiagnostic(message: String) {
        diagnosticStep(message)
    }
    
fun onNativePresenceResult(result: String) {
    runOnUiThread {
        if (result == "SUCCESS") {
            toast("Discord activity updated.")
        } else {
            toast("Discord could not update activity.")
        }
    }
}

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        radius: Int = 16,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidth: Int = 0
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()
            if (strokeWidth > 0) {
                setStroke(dp(strokeWidth), strokeColor)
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
            gravity = Gravity.CENTER_VERTICAL
        }
    }

    private fun vertical(
        parent: LinearLayout? = null,
        padding: Int = 0
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            if (padding > 0) {
                setPadding(
                    dp(padding), dp(padding),
                    dp(padding), dp(padding)
                )
            }
            parent?.addView(
                this,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun horizontal(
        parent: LinearLayout? = null
    ): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            parent?.addView(
                this,
                LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            )
        }
    }

    private fun pageScroll(): LinearLayout {
        val content = vertical()
        content.setPadding(dp(18), dp(18), dp(18), dp(28))

        val scroll = ScrollView(this)
        scroll.isFillViewport = true
        scroll.addView(content)

        pageContainer.addView(
            scroll,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        return content
    }

    private fun card(
        parent: LinearLayout,
        padding: Int = 16
    ): LinearLayout {
        return vertical(parent, padding).apply {
            background = rounded(surface, 18)
            val params = layoutParams as LinearLayout.LayoutParams
            params.bottomMargin = dp(13)
            layoutParams = params
        }
    }

    private fun sectionTitle(
        parent: LinearLayout,
        title: String,
        subtitle: String = ""
    ) {
        parent.addView(
            text(title, 18f, white, true),
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(34)
            )
        )

        if (subtitle.isNotEmpty()) {
            val sub = text(subtitle, 12f, muted)
            sub.setPadding(0, 0, 0, dp(12))
            parent.addView(sub)
        }
    }

    private fun label(parent: LinearLayout, value: String) {
        val view = text(value, 13f, muted, true)
        view.setPadding(0, dp(8), 0, dp(6))
        parent.addView(view)
    }

    private fun field(
        parent: LinearLayout,
        hint: String,
        value: String = ""
    ): EditText {
        val edit = EditText(this).apply {
            setSingleLine(true)
            textSize = 14f
            setTextColor(white)
            setHintTextColor(muted)
            setHint(hint)
            setText(value)
            background = rounded(inputBg, 12)
            setPadding(dp(13), dp(11), dp(13), dp(11))
        }

        parent.addView(
            edit,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(49)
            ).apply {
                bottomMargin = dp(9)
            }
        )
        return edit
    }

    private fun button(
        parent: LinearLayout,
        title: String,
        color: Int = accent,
        action: () -> Unit
    ): TextView {
        val view = text(title, 14f, Color.WHITE, true).apply {
            gravity = Gravity.CENTER
            background = rounded(color, 13)
            setPadding(dp(15), dp(13), dp(15), dp(13))
            setOnClickListener { action() }
        }

        parent.addView(
            view,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply {
                bottomMargin = dp(9)
            }
        )
        return view
    }

    private fun imageIcon(
        resource: Int,
        tint: Int = accent,
        size: Int = 25
    ): ImageView {
        return ImageView(this).apply {
            setImageResource(resource)
            imageTintList =
                android.content.res.ColorStateList.valueOf(tint)
            scaleType = ImageView.ScaleType.FIT_CENTER
            layoutParams = LinearLayout.LayoutParams(dp(size), dp(size))
        }
    }

    private fun discordButton(
        parent: LinearLayout,
        title: String,
        action: () -> Unit
    ) {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = rounded(accent, 13)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            setOnClickListener { action() }
        }

        row.addView(
            imageIcon(R.drawable.ic_discord, Color.WHITE, 23)
        )

        val label = text(title, 14f, Color.WHITE, true)
        label.setPadding(dp(10), 0, 0, 0)
        row.addView(label)

        parent.addView(
            row,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply {
                bottomMargin = dp(9)
            }
        )
    }

    private fun buildAppShell() {
        mainRoot = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(bg)
        }

        pageContainer = FrameLayout(this)

        bottomBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setBackgroundColor(surfaceDark)
            setPadding(dp(5), dp(8), dp(5), dp(8))
        }

        mainRoot.addView(
            pageContainer,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        mainRoot.addView(
            bottomBar,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(66)
            )
        )

        setContentView(mainRoot)
        buildBottomNavigation()
    }

    private fun buildBottomNavigation() {
        bottomBar.removeAllViews()

        val items = listOf(
            Triple("Home", R.drawable.ic_home, "Home"),
            Triple("Games", R.drawable.ic_gamepad, "Games"),
            Triple("Create", R.drawable.ic_add, "Create"),
            Triple("Presets", R.drawable.ic_bookmark, "Presets"),
            Triple("Settings", R.drawable.ic_settings, "Settings")
        )

        items.forEach { item ->
            val active = currentPage == item.first

            val tab = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(3), dp(3), dp(3), dp(3))
                setOnClickListener { showPage(item.first) }
            }

            tab.addView(
                imageIcon(
                    item.second,
                    if (active) accent else muted,
                    22
                )
            )

            val title = text(
                item.third,
                10f,
                if (active) white else muted,
                active
            )
            title.gravity = Gravity.CENTER
            tab.addView(title)

            bottomBar.addView(
                tab,
                LinearLayout.LayoutParams(0, dp(50), 1f)
            )
        }
    }

    private fun showPage(page: String) {
        currentPage = page
        pageContainer.removeAllViews()
        buildBottomNavigation()

        when (page) {
            "Home" -> buildHomePage()
            "Games" -> buildGamesPage()
            "Create" -> buildCreatePage()
            "Custom RPC" -> buildCustomRpcPage()
            "Presets" -> buildPresetsPage()
            "Settings" -> buildSettingsPage()
        }
    }

    private fun loadCustomGames() {
        try {
            val data = getSharedPreferences(
                "halka_rpc_data", MODE_PRIVATE
            ).getString("custom_games", "[]") ?: "[]"

            val array = JSONArray(data)
            for (i in 0 until array.length()) {
                val obj = array.getJSONObject(i)
                customGames.add(
                    GameItem(
                        obj.optString("name"),
                        obj.optString("category", "Custom"),
                        obj.optString("platform", "PC")
                    )
                )
            }
        } catch (_: Exception) {
            customGames.clear()
        }
    }

    private fun saveCustomGames() {
        val array = JSONArray()
        customGames.forEach {
            array.put(
                JSONObject().apply {
                    put("name", it.name)
                    put("category", it.category)
                    put("platform", it.platform)
                }
            )
        }

        getSharedPreferences(
            "halka_rpc_data", MODE_PRIVATE
        ).edit().putString("custom_games", array.toString()).apply()
    }

    private fun loadPresets() {
        try {
            val data = getSharedPreferences(
                "halka_rpc_data", MODE_PRIVATE
            ).getString("presets", "[]") ?: "[]"

            val array = JSONArray(data)
            for (i in 0 until array.length()) {
                presets.add(array.getJSONObject(i))
            }
        } catch (_: Exception) {
            presets.clear()
        }
    }

    private fun savePresets() {
        val array = JSONArray()
        presets.forEach { array.put(it) }

        getSharedPreferences(
            "halka_rpc_data", MODE_PRIVATE
        ).edit().putString("presets", array.toString()).apply()
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show()
    }
        private fun buildHomePage() {
        val content = pageScroll()

        val header = horizontal(content)
        header.addView(
            text("HALKA BOROLOX", 21f, white, true),
            LinearLayout.LayoutParams(0, dp(45), 1f)
        )
        header.addView(text("● ONLINE", 11f, green, true))

        val welcome = text(
            "Your Discord Presence", 25f, white, true
        )
        welcome.setPadding(0, dp(12), 0, dp(5))
        content.addView(welcome)

        content.addView(
            text(
                "Make your gaming status look different.",
                13f, muted
            )
        )

        val profileCard = vertical(content).apply {
            background = rounded(surface, 20)
            clipChildren = false
            clipToOutline = true
            setPadding(0, 0, 0, 0)
            (layoutParams as LinearLayout.LayoutParams).apply {
                bottomMargin = dp(15)
                height = ViewGroup.LayoutParams.WRAP_CONTENT
            }
        }

        val cover = FrameLayout(this).apply {
            clipChildren = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(184)
            )
        }
        val coverArt = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(
                    Color.rgb(45, 70, 130),
                    Color.rgb(40, 45, 92),
                    Color.rgb(105, 55, 119)
                )
            )
        }
        cover.addView(
            coverArt,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(148),
                Gravity.TOP
            )
        )
        listOf(
            Triple(dp(195), dp(-42), Color.argb(38, 156, 190, 255)),
            Triple(dp(135), dp(118), Color.argb(30, 238, 175, 255)),
            Triple(dp(80), dp(215), Color.argb(32, 255, 255, 255))
        ).forEach { (size, left, color) ->
            val orb = View(this).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(color)
                }
            }
            cover.addView(
                orb,
                FrameLayout.LayoutParams(size, size, Gravity.TOP or Gravity.START).apply {
                    leftMargin = left
                    topMargin = -size / 3
                }
            )
        }
        val coverShade = View(this).apply {
            background = GradientDrawable(
                GradientDrawable.Orientation.BOTTOM_TOP,
                intArrayOf(Color.argb(115, 10, 13, 27), Color.TRANSPARENT)
            )
        }
        cover.addView(
            coverShade,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(148),
                Gravity.TOP
            )
        )

        val avatarFrame = FrameLayout(this).apply {
            background = rounded(Color.rgb(13, 17, 29), 50)
            clipToOutline = true
        }
        val avatarInitial = text(
            discordDisplayName?.firstOrNull()?.uppercaseChar()?.toString() ?: "D",
            32f,
            white,
            true
        ).apply {
            gravity = Gravity.CENTER
        }
        avatarFrame.addView(
            avatarInitial,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        val avatar = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = rounded(Color.rgb(13, 17, 29), 50)
            clipToOutline = true
            visibility = View.GONE
        }
        avatarFrame.addView(
            avatar,
            FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        )
        if (discordReady) {
            discordAvatarUrl?.let {
                loadDiscordAvatar(avatar, it) {
                    avatar.visibility = View.VISIBLE
                    avatarInitial.visibility = View.GONE
                }
            }
        }
        cover.addView(
            avatarFrame,
            FrameLayout.LayoutParams(dp(96), dp(96), Gravity.BOTTOM or Gravity.START).apply {
                leftMargin = dp(18)
                bottomMargin = -dp(28)
            }
        )
        profileCard.addView(cover)

        val profileDetails = vertical().apply {
            setPadding(dp(18), dp(37), dp(18), dp(17))
        }
        profileCard.addView(
            profileDetails,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        )
        val identityRow = horizontal(profileDetails)
        identityRow.addView(
            text(
                if (discordReady) discordDisplayName ?: "Discord user"
                else "Your Discord profile",
                22f,
                white,
                true
            ).apply {
                maxLines = 1
                ellipsize = android.text.TextUtils.TruncateAt.END
            },
            LinearLayout.LayoutParams(0, dp(32), 1f)
        )
        val status = when {
            discordReady -> "READY"
            discordLoginPending -> "WAITING"
            else -> "OFFLINE"
        }
        val statusColor = when {
            discordReady -> green
            discordLoginPending -> accent
            else -> yellow
        }
        identityRow.addView(
            TextView(this).apply {
                text = "● $status"
                textSize = 10f
                setTextColor(statusColor)
                setTypeface(null, Typeface.BOLD)
                background = rounded(Color.argb(32, Color.red(statusColor), Color.green(statusColor), Color.blue(statusColor)), 24)
                setPadding(dp(10), dp(6), dp(10), dp(6))
            }
        )

        profileDetails.addView(
            text(
                if (discordReady) "@${discordUsername ?: "unknown"}"
                else if (discordLoginPending) "Waiting for Discord authorization"
                else "Connect Discord to show your profile",
                14f,
                muted
            ).apply {
                setPadding(0, dp(1), 0, dp(12))
            }
        )
        profileDetails.addView(
            text(
                if (discordReady) "Discord account connected"
                else "Your avatar and profile name appear here after connecting.",
                12f,
                if (discordReady) green else muted
            )
        )

        discordButton(
            profileDetails,
            when {
                discordReady -> "Discord Connected"
                discordLoginPending -> "Authorizing Discord..."
                else -> "Login with Discord"
            }
        ) {
            connectDiscord()
        }
        if (discordReady && !discordUserId.isNullOrBlank()) {
            button(profileDetails, "Open Discord", surfaceDark) {
                openDiscordProfile()
            }
        }

        val quickCard = card(content, 15)
        sectionTitle(
            quickCard,
            "Quick Access",
            "Jump into your favorite tools"
        )

        val quickRow = horizontal(quickCard)

        val quickItems = listOf(
            Triple("Browse Games", R.drawable.ic_gamepad, "Games"),
            Triple("Create", R.drawable.ic_add, "Create"),
            Triple("Saved Presets", R.drawable.ic_bookmark, "Presets")
        )

        quickItems.forEach { item ->
            val tile = vertical()
            tile.gravity = Gravity.CENTER
            tile.background = rounded(surfaceDark, 13)
            tile.setPadding(dp(4), dp(12), dp(4), dp(12))
            tile.setOnClickListener { showPage(item.third) }

            tile.addView(
                imageIcon(item.second, accent, 26)
            )

            val title = text(item.first, 10f, white, true)
            title.gravity = Gravity.CENTER
            tile.addView(title)

            quickRow.addView(
                tile,
                LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                    marginEnd = dp(5)
                    marginStart = dp(5)
                }
            )
        }

        val statusCard = card(content, 16)
        sectionTitle(statusCard, "Presence Status")

        statusCard.addView(
            text(
                "Ready to create your gaming identity?",
                14f, white
            )
        )

        statusCard.addView(
            text(
                "Choose a game, customize your activity and save your favorite presets.",
                12f, muted
            )
        )

        statusCard.addView(
            View(this),
            LinearLayout.LayoutParams(1, dp(24))
        )

        button(statusCard, "Create Custom RPC", green) {
            showPage("Create")
        }

        val libraryCard = card(content, 16)
        sectionTitle(libraryCard, "Game Library")

        libraryCard.addView(
            text(
                "${builtInGames.size + customGames.size} games available in your library",
                13f, muted
            )
        )

        button(libraryCard, "Explore Games", surfaceDark) {
            showPage("Games")
        }
    }

    private fun buildCreatePage() {
        val content = pageScroll()

        sectionTitle(
            content,
            "Create Presence",
            "Customize your gaming activity"
        )

        createOption(
            content,
            "Game Activity",
            "Choose a game and create its presence",
            R.drawable.ic_gamepad,
            accent
        ) {
            showPage("Games")
        }

        createOption(
            content,
            "Custom RPC",
            "Build your own custom activity",
            R.drawable.ic_add,
            green
        ) {
            showPage("Custom RPC")
        }

        createOption(
            content,
            "Saved Presets",
            "Use your saved activity templates",
            R.drawable.ic_bookmark,
            yellow
        ) {
            showPage("Presets")
        }
    }

    private fun createOption(
        parent: LinearLayout,
        title: String,
        description: String,
        iconResource: Int,
        iconColor: Int,
        action: () -> Unit
    ) {
        val item = card(parent, 15)
        item.orientation = LinearLayout.HORIZONTAL
        item.gravity = Gravity.CENTER_VERTICAL
        item.setOnClickListener { action() }

        val iconView = imageIcon(
            iconResource, iconColor, 27
        )
        iconView.background = rounded(surfaceDark, 13)

        item.addView(
            iconView,
            LinearLayout.LayoutParams(dp(49), dp(49))
        )

        val info = vertical()
        info.setPadding(dp(13), 0, 0, 0)
        info.addView(text(title, 15f, white, true))
        info.addView(text(description, 11f, muted))

        item.addView(
            info,
            LinearLayout.LayoutParams(0, dp(55), 1f)
        )

        item.addView(text("›", 25f, accent, true))
    }

    private fun buildGamesPage() {
        val content = pageScroll()

        sectionTitle(
            content,
            "Game Library",
            "Browse PC, console and mobile games"
        )

        searchBox = field(content, "Search games...")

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
                refreshGameList()
            }

            override fun afterTextChanged(s: Editable?) {}
        })

        categoryFilter = makeGameSpinner(
            content,
            listOf(
                "All Platforms",
                "PC",
                "Console",
                "PlayStation",
                "Xbox",
                "Mobile",
                "Android",
                "iOS",
                "Nintendo"
            )
        )

        categoryFilter.onItemSelectedListener =
            object : AdapterView.OnItemSelectedListener {

                override fun onNothingSelected(
                    parent: AdapterView<*>?
                ) {}

                override fun onItemSelected(
                    parent: AdapterView<*>?,
                    view: View?,
                    position: Int,
                    id: Long
                ) {
                    refreshGameList()
                }
            }

        button(content, "Add Custom Game", green) {
            showAddGameDialog()
        }

        gameRows = vertical(content)
        refreshGameList()
    }

    private fun makeGameSpinner(
        parent: LinearLayout,
        values: List<String>
    ): Spinner {
        val spinner = Spinner(this)

        val adapter = ArrayAdapter(
            this,
            android.R.layout.simple_spinner_item,
            values
        )

        adapter.setDropDownViewResource(
            android.R.layout.simple_spinner_dropdown_item
        )

        spinner.adapter = adapter
        spinner.background = rounded(inputBg, 12)

        parent.addView(
            spinner,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply {
                bottomMargin = dp(12)
            }
        )

        return spinner
    }

    private fun refreshGameList() {
        if (!::gameRows.isInitialized) return

        gameRows.removeAllViews()

        val query = if (::searchBox.isInitialized) {
            searchBox.text.toString().trim()
        } else ""

        val filter = if (::categoryFilter.isInitialized) {
            categoryFilter.selectedItem?.toString()
                ?: "All Platforms"
        } else "All Platforms"

        val filtered = (builtInGames + customGames).filter { game ->
            val matchesName =
                game.name.contains(query, ignoreCase = true)

            val matchesPlatform =
                filter == "All Platforms" ||
                game.platform.contains(filter, ignoreCase = true) ||
                (filter == "Console" &&
                    game.platform.contains("PlayStation", true)) ||
                (filter == "Console" &&
                    game.platform.contains("Xbox", true))

            matchesName && matchesPlatform
        }

        if (filtered.isEmpty()) {
            val empty = text(
                "No games found. Try another search.",
                13f, muted
            )
            empty.setPadding(0, dp(18), 0, dp(18))
            gameRows.addView(empty)
            return
        }

        filtered.forEach { game ->
            val item = card(gameRows, 13)
            item.orientation = LinearLayout.HORIZONTAL
            item.gravity = Gravity.CENTER_VERTICAL

            val gameInfo = vertical()
            gameInfo.addView(
                text(game.name, 14f, white, true)
            )
            gameInfo.addView(
                text(
                    "${game.category} • ${game.platform}",
                    11f, muted
                )
            )

            item.addView(
                gameInfo,
                LinearLayout.LayoutParams(0, dp(49), 1f)
            )

            val select = text(
                if (selectedGame == game.name) "Selected" else "Select",
                11f,
                if (selectedGame == game.name) green else accent,
                true
            )

            select.gravity = Gravity.CENTER
            select.setPadding(dp(10), dp(8), dp(10), dp(8))
            select.background = rounded(surfaceDark, 10)

            select.setOnClickListener {
                selectedGame = game.name
                showPage("Custom RPC")
            }

            item.addView(select)
        }
    }

    private fun showAddGameDialog() {
        val layout = vertical(null, 12)

        val nameInput = field(layout, "Game name")
        val categoryInput = field(layout, "Category")
        val platformInput = field(layout, "Platform")

        AlertDialog.Builder(this)
            .setTitle("Add Custom Game")
            .setView(layout)
            .setNegativeButton("Cancel", null)
            .setPositiveButton("Add") { _, _ ->

                val name = nameInput.text.toString().trim()
                val category = categoryInput.text.toString()
                    .trim().ifEmpty { "Custom" }
                val gamePlatform = platformInput.text.toString()
                    .trim().ifEmpty { "PC" }

                if (name.isEmpty()) {
                    toast("Enter a game name.")
                } else {
                    customGames.add(
                        GameItem(name, category, gamePlatform)
                    )
                    saveCustomGames()
                    if (::gameRows.isInitialized) {
                        refreshGameList()
                    }
                    toast("Game added successfully.")
                }
            }
            .show()
    }

    private fun buildCustomRpcPage() {
        val content = pageScroll()

        sectionTitle(
            content,
            "Custom RPC",
            "Create your own Discord activity details"
        )

        label(content, "Game / Application Name")
        gameName = field(
            content,
            "Enter activity name",
            selectedGame
        )

        label(content, "Details")
        details = field(content, "What are you doing?")

        label(content, "State")
        state = field(content, "Additional status")

        label(content, "Platform")
        platform = makeGameSpinner(
            content,
            listOf(
                "PC",
                "PlayStation",
                "Xbox",
                "Android",
                "iOS",
                "Nintendo",
                "Steam",
                "Custom"
            )
        )

        label(content, "Custom Platform")
        customPlatform = field(
            content,
            "Optional custom platform"
        )

        label(content, "Activity Type")
        activityType = makeGameSpinner(
            content,
            listOf(
                "Playing",
                "Streaming",
                "Listening",
                "Watching",
                "Competing"
            )
        )

        val imageCard = card(content, 14)
        sectionTitle(imageCard, "Activity Images")

        largePreview = ImageView(this).apply {
            background = rounded(inputBg, 12)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_menu_gallery)
        }

        imageCard.addView(
            largePreview,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(125)
            )
        )

        button(imageCard, "Choose Large Image", surfaceDark) {
            chooseImage(false)
        }

        smallPreview = ImageView(this).apply {
            background = rounded(inputBg, 12)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageResource(android.R.drawable.ic_menu_gallery)
        }

        imageCard.addView(
            smallPreview,
            LinearLayout.LayoutParams(dp(70), dp(70))
        )

        button(imageCard, "Choose Small Image", surfaceDark) {
            chooseImage(true)
        }

        button(content, "Save as Preset", green) {
            saveCurrentPreset()
        }

        button(content, "Preview Activity", accent) {
            showActivityPreview()
        }

        discordButton(content, "Connect Discord / Update Presence") {
            if (discordReady) {
                publishPresence()
            } else {
                connectDiscord()
            }
        }
    }
        private fun saveCurrentPreset() {
        if (!::gameName.isInitialized) return

        val name = gameName.text.toString().trim()

        if (name.isEmpty()) {
            toast("Enter an activity name first.")
            return
        }

        val preset = JSONObject().apply {
            put("name", name)
            put("details", details.text.toString())
            put("state", state.text.toString())
            put("platform", platform.selectedItem.toString())
            put("customPlatform", customPlatform.text.toString())
            put("activityType", activityType.selectedItem.toString())
            put("largeImage", largeImageUrl)
            put("smallImage", smallImageUrl)
        }

        presets.add(preset)
        savePresets()
        toast("Preset saved successfully.")
    }

    private fun showActivityPreview() {
        if (!::gameName.isInitialized) return

        val message = buildString {
            append(gameName.text.toString())

            if (details.text.isNotEmpty()) {
                append("\n")
                append(details.text.toString())
            }

            if (state.text.isNotEmpty()) {
                append("\n")
                append(state.text.toString())
            }

            append("\n\n")
            append(activityType.selectedItem.toString())
            append(" • ")
            append(platform.selectedItem.toString())
        }

        AlertDialog.Builder(this)
            .setTitle("Activity Preview")
            .setMessage(message)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun buildPresetsPage() {
        val content = pageScroll()

        sectionTitle(
            content,
            "Saved Presets",
            "Your saved custom activities"
        )

        if (presets.isEmpty()) {
            val emptyCard = card(content)
            emptyCard.addView(
                text("No saved presets yet.", 15f, white, true)
            )
            emptyCard.addView(
                text(
                    "Create a Custom RPC and save it as a preset.",
                    12f, muted
                )
            )
            return
        }

        presets.forEachIndexed { index, preset ->
            val item = card(content, 14)

            item.addView(
                text(
                    preset.optString("name", "Untitled"),
                    15f, white, true
                )
            )

            item.addView(
                text(
                    preset.optString("details"),
                    12f, muted
                )
            )

            item.addView(
                text(
                    "${preset.optString("activityType")} • ${preset.optString("platform")}",
                    11f, green
                )
            )

            button(item, "Load Preset", accent) {
                selectedGame = preset.optString("name")
                showPage("Custom RPC")

                gameName.setText(preset.optString("name"))
                details.setText(preset.optString("details"))
                state.setText(preset.optString("state"))
                customPlatform.setText(
                    preset.optString("customPlatform")
                )

                setSpinnerValue(
                    platform,
                    preset.optString("platform")
                )

                setSpinnerValue(
                    activityType,
                    preset.optString("activityType")
                )

                largeImageUrl = preset.optString("largeImage")
                smallImageUrl = preset.optString("smallImage")
            }

            button(item, "Delete Preset", red) {
                AlertDialog.Builder(this)
                    .setTitle("Delete Preset?")
                    .setMessage("This preset will be removed.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Delete") { _, _ ->
                        presets.removeAt(index)
                        savePresets()
                        showPage("Presets")
                    }
                    .show()
            }
        }
    }

    private fun setSpinnerValue(
        spinner: Spinner,
        value: String
    ) {
        val adapter = spinner.adapter

        for (i in 0 until adapter.count) {
            if (adapter.getItem(i).toString() == value) {
                spinner.setSelection(i)
                return
            }
        }
    }

    private fun buildSettingsPage() {
        val content = pageScroll()

        sectionTitle(
            content,
            "Settings",
            "Application preferences"
        )

        val discordCard = card(content, 15)
        sectionTitle(discordCard, "Discord Connection")

        discordCard.addView(
            text(
                when {
                    discordReady -> "Authenticated as ${discordUsername ?: "Discord user"}"
                    discordLoginPending -> "Waiting for Discord authorization"
                    else -> "Not connected"
                },
                13f,
                if (discordReady) green else muted
            )
        )

        discordCard.addView(
            text("Application ID: $discordApplicationId", 12f, muted)
        )

        button(
            discordCard,
            if (discordReady) "Connected as ${discordUsername ?: "Discord user"}"
            else if (discordLoginPending) "Authorizing Discord..."
            else "Login with Discord",
            surfaceDark
        ) {
            connectDiscord()
        }

        button(
            discordCard,
            "Clear Discord Presence",
            red
        ) {
            if (discordReady) {
                nativeClearPresence()
                toast("Presence clear request sent.")
            } else {
                toast("Discord RPC is not initialized.")
            }
        }

        val appCard = card(content, 15)
        sectionTitle(appCard, "Appearance")

        appCard.addView(
            text(
                "Halka Borolox uses a dark navy theme with blue accents.",
                13f, muted
            )
        )

        val dataCard = card(content, 15)
        sectionTitle(dataCard, "Local Data")

        dataCard.addView(
            text(
                "Your custom games and saved presets are stored locally on this device.",
                12f, muted
            )
        )

        button(dataCard, "Clear Saved Presets", red) {
            AlertDialog.Builder(this)
                .setTitle("Clear Presets?")
                .setMessage("All saved presets will be deleted.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    presets.clear()
                    savePresets()
                    showPage("Settings")
                    toast("Saved presets cleared.")
                }
                .show()
        }

        button(dataCard, "Clear Custom Games", red) {
            AlertDialog.Builder(this)
                .setTitle("Clear Custom Games?")
                .setMessage("All custom games will be deleted.")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Clear") { _, _ ->
                    customGames.clear()
                    saveCustomGames()
                    showPage("Settings")
                    toast("Custom games cleared.")
                }
                .show()
        }

        val diagnosticsCard = card(content, 15)
        sectionTitle(diagnosticsCard, "Crash Diagnostics")
        diagnosticsCard.addView(
            text(
                "Share the app logs and any crash details Android provides. The report can contain technical device data; it stays on this device until you choose where to share it. Share only with someone you trust.",
                12f,
                muted
            )
        )
        button(diagnosticsCard, "Share diagnostic report", accent) {
            shareDiagnosticReport()
        }

        val aboutCard = card(content, 15)
        sectionTitle(aboutCard, "About")

        aboutCard.addView(
            text("Halka Borolox RPC", 16f, white, true)
        )
        aboutCard.addView(
            text("Version 1.0", 12f, muted)
        )
        aboutCard.addView(
            text(
                "A custom gaming presence interface.",
                12f, muted
            )
        )
    }

    private fun shareDiagnosticReport() {
        val reportFile = try {
            CrashDiagnostics.createReport(this)
        } catch (error: IOException) {
            Log.e("HalkaBoroloxRPC", "Could not create the diagnostic report.", error)
            toast("Could not create the diagnostic report.")
            return
        } catch (error: SecurityException) {
            Log.e("HalkaBoroloxRPC", "Could not create the diagnostic report.", error)
            toast("Could not create the diagnostic report.")
            return
        }

        val report = try {
            reportFile.readText(Charsets.UTF_8)
        } catch (error: IOException) {
            Log.e("HalkaBoroloxRPC", "Could not read the diagnostic report.", error)
            toast("Could not read the diagnostic report.")
            return
        } catch (error: SecurityException) {
            Log.e("HalkaBoroloxRPC", "Could not read the diagnostic report.", error)
            toast("Could not read the diagnostic report.")
            return
        }

        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Halka Borolox RPC diagnostic report")
            putExtra(Intent.EXTRA_TEXT, report)
        }
        try {
            startActivity(
                Intent.createChooser(shareIntent, "Share diagnostic report")
            )
        } catch (error: ActivityNotFoundException) {
            Log.e("HalkaBoroloxRPC", "No app is available to share the diagnostic report.", error)
            toast("No app is available to share the report.")
        }
    }

    private fun connectDiscord() {
        if (discordReady) {
            toast("Discord is connected as ${discordUsername ?: "your account"}.")
            return
        }

        if (discordLoginPending) {
            toast("Discord authorization is already in progress.")
            return
        }

        diagnosticStep("step=nativeStart phase=before app_id=$discordApplicationId")
        val started = try {
            nativeStart(discordApplicationId)
        } catch (error: UnsatisfiedLinkError) {
            Log.e("HalkaBoroloxRPC", "Discord SDK could not be initialized.", error)
            toast("Discord SDK could not be initialized.")
            false
        } catch (error: RuntimeException) {
            Log.e("HalkaBoroloxRPC", "Discord SDK initialization failed.", error)
            toast("Discord SDK initialization failed.")
            false
        }
        diagnosticStep("step=nativeStart phase=after result=$started")

        if (!started) {
            toast("Discord SDK initialization failed.")
            return
        }

        
        discordSdkStarted = true
        firstCallbackPumpTick = true
        startDiscordCallbackPump()

        val savedTokens = DiscordTokenStore.load(applicationContext)

        if (savedTokens != null) {
            val restored = try {
                nativeRestoreSession(
                    savedTokens["access"] as String,
                    savedTokens["refresh"] as String,
                    savedTokens["expiry"] as Long,
                    savedTokens["token_type"] as Int
                )
            } catch (error: Exception) {
                Log.e(
                    "HalkaBoroloxRPC",
                    "Saved Discord session restore failed.",
                    error
                )
                false
            }

            if (restored) {
                discordLoginPending = true
                refreshConnectionPage()
                diagnosticStep("step=session_restore accepted=true")
                return
            }

            diagnosticStep("step=session_restore accepted=false")
        }

        discordLoginPending = true
        refreshConnectionPage()
        diagnosticStep("step=nativeAuthorize phase=before")
        val authorizationStarted = try {
            nativeAuthorize()
        } catch (error: UnsatisfiedLinkError) {
            Log.e("HalkaBoroloxRPC", "Discord authorization could not be started.", error)
            false
        } catch (error: RuntimeException) {
            Log.e("HalkaBoroloxRPC", "Discord authorization failed before launch.", error)
            false
        }
        diagnosticStep(
            "step=nativeAuthorize phase=after accepted=$authorizationStarted"
        )

        if (authorizationStarted) {
            Log.i(
                "HalkaBoroloxRPC",
                "Discord SDK accepted the authorization request; waiting for its callback."
            )
        } else {
            discordLoginPending = false
            refreshConnectionPage()
            toast("Discord authorization could not be started.")
        }
    }
    

         fun onDiscordTokensReceived(
        accessToken: String,
        refreshToken: String,
        expiresIn: String,
        tokenType: String
    ) {
        val saved = DiscordTokenStore.save(
            applicationContext,
            accessToken,
            refreshToken,
            expiresIn.toIntOrNull() ?: 0,
            tokenType.toIntOrNull() ?: 0
        )

        
        Log.i(
            "HalkaBoroloxRPC",
            "Discord token storage result: $saved"
        )
    }
    
    fun onDiscordAuthenticated(
        displayName: String,
        username: String,
        avatarUrl: String,
        userId: String
    ) {
        runOnUiThread {
            val wasAlreadyConnected = discordReady

            discordLoginPending = false
            discordReady = true
            discordDisplayName = displayName.ifBlank { username }
            discordUsername = username
            discordAvatarUrl = avatarUrl
            discordUserId = userId

            refreshConnectionPage()

            if (!wasAlreadyConnected) {
                toast("Connected to Discord as ${discordDisplayName}.")
            }

            fetchDiscordProfile(userId)
        }
    }

    private fun fetchDiscordProfile(userId: String) {
        val savedTokens = DiscordTokenStore.load(applicationContext)
        val accessToken = savedTokens?.get("access") as? String

        if (accessToken.isNullOrBlank()) {
            Log.w("HalkaBoroloxRPC", "Discord access token unavailable.")
            return
        }

        Thread({
            var connection: HttpURLConnection? = null

            try {
                connection = URL("https://discord.com/api/v10/users/@me")
                    .openConnection() as HttpURLConnection

                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.setRequestProperty(
                    "Authorization",
                    "Bearer $accessToken"
                )
                connection.setRequestProperty("Accept", "application/json")

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException(
                        "Discord API HTTP ${connection.responseCode}"
                    )
                }

                val profile = connection.inputStream
                    .bufferedReader()
                    .use { JSONObject(it.readText()) }

                val bannerHash = profile.optString("banner")
                    .takeIf { it.isNotBlank() && it != "null" }

                val bannerUrl = bannerHash?.let {
                    val extension = if (it.startsWith("a_")) "gif" else "png"
                    "https://cdn.discordapp.com/banners/$userId/$it.$extension?size=1024"
                }

                val accentColor = if (
                    profile.has("accent_color") &&
                    !profile.isNull("accent_color")
                ) {
                    profile.optInt("accent_color")
                } else {
                    null
                }

                val publicFlags = profile.optLong("public_flags", 0L)

                val guild = profile.optJSONObject("primary_guild")

                val guildTag = guild?.optString("tag")
                    ?.takeIf { !it.isNullOrBlank() && it != "null" }

                val guildId = guild?.optString("identity_guild_id")
                    ?.takeIf { !it.isNullOrBlank() && it != "null" }

                val guildBadge = guild?.optString("badge")
                    ?.takeIf { !it.isNullOrBlank() && it != "null" }

                val guildBadgeUrl =
                    if (guildId != null && guildBadge != null) {
                        "https://cdn.discordapp.com/clan-badges/$guildId/$guildBadge.png?size=64"
                    } else {
                        null
                    }

                val decoration = profile
                    .optJSONObject("avatar_decoration_data")
                    ?.optString("asset")
                    ?.takeIf { !it.isNullOrBlank() && it != "null" }
                    ?.let {
                        "https://cdn.discordapp.com/avatar-decoration-presets/$it.png"
                    }

                runOnUiThread {
                    if (isFinishing || isDestroyed) return@runOnUiThread

                    discordBannerUrl = bannerUrl
                    discordAccentColor = accentColor
                    discordPublicFlags = publicFlags
                    discordPrimaryGuildTag = guildTag
                    discordPrimaryGuildBadgeUrl = guildBadgeUrl
                    discordAvatarDecorationUrl = decoration

                    refreshConnectionPage()

                    Log.i(
                        "HalkaBoroloxRPC",
                        "Discord profile data loaded."
                    )
                }

            } catch (error: Exception) {
                Log.e(
                    "HalkaBoroloxRPC",
                    "Discord profile fetch failed.",
                    error
                )
            } finally {
                connection?.disconnect()
            }
        }, "discord-profile-loader").start()
    }

    fun onDiscordAuthError(message: String) {
        runOnUiThread {
            Log.e(
                "HalkaBoroloxRPC",
                "Discord authorization failed: $message"
            )

            discordLoginPending = false
            discordReady = false
            discordDisplayName = null
            discordUsername = null
            discordAvatarUrl = null
            discordUserId = null

            discordBannerUrl = null
            discordAccentColor = null
            discordBio = null
            discordPublicFlags = 0L
            discordPrimaryGuildTag = null
            discordPrimaryGuildBadgeUrl = null
            discordAvatarDecorationUrl = null

            refreshConnectionPage()
            toast(message)
        }
    }
    
    private fun refreshConnectionPage() {
        if (currentPage == "Home" || currentPage == "Settings") {
            showPage(currentPage)
        }
    }

    private fun openDiscordProfile() {
        val userId = discordUserId ?: return
        val appIntent = Intent(
            Intent.ACTION_VIEW,
            Uri.parse("discord://-/users/$userId")
        ).setPackage("com.discord")
        try {
            startActivity(appIntent)
        } catch (_: ActivityNotFoundException) {
            try {
                startActivity(
                    Intent(
                        Intent.ACTION_VIEW,
                        Uri.parse("https://discord.com/users/$userId")
                    )
                )
            } catch (error: ActivityNotFoundException) {
                Log.e("HalkaBoroloxRPC", "No app can open the Discord profile link.", error)
                toast("Unable to open the Discord profile.")
            }
        }
    }

    private fun loadDiscordAvatar(
        target: ImageView,
        avatarUrl: String,
        onLoaded: () -> Unit = {}
    ) {
        target.tag = avatarUrl
        val imageReference = WeakReference(target)
        Thread({
            var connection: HttpURLConnection? = null
            val bitmap = try {
                val uri = Uri.parse(avatarUrl)
                if (uri.scheme != "https" || uri.host != "cdn.discordapp.com") {
                    throw IOException("Unexpected Discord avatar URL.")
                }

                connection = URL(avatarUrl).openConnection() as HttpURLConnection
                connection.connectTimeout = 10_000
                connection.readTimeout = 10_000
                connection.instanceFollowRedirects = false
                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    throw IOException("Discord avatar request returned ${connection.responseCode}.")
                }
                connection.inputStream.use { stream ->
                    BitmapFactory.decodeStream(stream)
                }
            } catch (error: IOException) {
                Log.w("HalkaBoroloxRPC", "Unable to load Discord avatar.", error)
                null
            } finally {
                connection?.disconnect()
            }

            if (bitmap != null) {
                runOnUiThread {
                    val imageView = imageReference.get()
                    if (!isFinishing && !isDestroyed &&
                        imageView != null && imageView.tag == avatarUrl
                    ) {
                        imageView.setImageDrawable(BitmapDrawable(resources, bitmap))
                        imageView.scaleType = ImageView.ScaleType.CENTER_CROP
                        onLoaded()
                    }
                }
            }
        }, "discord-avatar-loader").start()
    }

    private fun publishPresence() {
        if (!discordReady) {
            connectDiscord()
            return
        }

        
        if (!::gameName.isInitialized) return

        val name = gameName.text.toString().trim()

        if (name.isBlank()) {
            toast("Enter a game name first.")
            return
        }
 

val platformName =
    if (platform.selectedItem.toString() == "Custom") {
        customPlatform.text.toString().trim()
    } else {
        platform.selectedItem.toString()
    }

val activityHeader = "on $platformName"

val platformLogoUrl = when (platformName.lowercase().trim()) {
    "playstation" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fplaystation%2FFFFFFF&output=png&w=128"
    "xbox" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fxbox%2F107C10&output=png&w=128"
    "android" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fandroid%2F3DDC84&output=png&w=128"
    "ios" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fapple%2FFFFFFF&output=png&w=128"
    "nintendo" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fnintendo%2FE60012&output=png&w=128"
    "steam" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fsteam%2FFFFFFF&output=png&w=128"
    "pc", "desktop" ->
        "https://images.weserv.nl/?url=cdn.simpleicons.org%2Fwindows%2FFFFFFF&output=png&w=128"
    else -> smallImageUrl
}

val sent = try {
    nativeUpdatePresence(
        name,
        details.text.toString(),
        state.text.toString(),
        largeImageUrl,
        platformLogoUrl,
        activityType.selectedItem.toString()
    )
} catch (_: Exception) {
    false
}
        
if (sent) {
    try {
        val serviceIntent = Intent(
            this,
            DiscordKeepAliveService::class.java
        ).apply {
            action = DiscordKeepAliveService.ACTION_START
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            startForegroundService(serviceIntent)
        } else {
            startService(serviceIntent)
        }

        toast("Sending activity...")
    } catch (error: Exception) {
        Log.e(
            "HalkaBoroloxRPC",
            "Could not start Discord activity service.",
            error
        )
        toast("Activity started, but notification service failed.")
    }
} else {
    toast("Presence update failed.")
     }
    }  

    private fun chooseImage(small: Boolean) {
        selectingSmall = small

        val intent = Intent(
            Intent.ACTION_OPEN_DOCUMENT
        ).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "image/*"
        }

        try {
            startActivityForResult(intent, 1001)
        } catch (_: Exception) {
            toast("Unable to open image picker.")
        }
    }

    
    @Deprecated("Deprecated in Android API")
    override fun onActivityResult(
        requestCode: Int,
        resultCode: Int,
        data: Intent?
    ) {
        super.onActivityResult(requestCode, resultCode, data)

        if (requestCode == 1001 &&
            resultCode == RESULT_OK &&
            data?.data != null
        ) {
            val uri = data.data!!

            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: Exception) {
            }

            if (selectingSmall) {
                if (::smallPreview.isInitialized) {
                    smallPreview.setImageURI(uri)
                }
            } else {
                if (::largePreview.isInitialized) {
                    largePreview.setImageURI(uri)
                }
            }

            toast("Uploading image to Cloudinary...")
            uploadImageToCloudinary(uri, selectingSmall)
        }
    }

    private fun uploadImageToCloudinary(uri: Uri, small: Boolean) {
        Thread {
            var connection: HttpURLConnection? = null

            try {
                val boundary = "Cloudinary-${UUID.randomUUID()}"
                val mimeType = contentResolver.getType(uri) ?: "image/jpeg"

                connection = URL(
                    "https://api.cloudinary.com/v1_1/x3mvwmnf/image/upload"
                ).openConnection() as HttpURLConnection

                connection.requestMethod = "POST"
                connection.doOutput = true
                connection.connectTimeout = 30000
                connection.readTimeout = 60000
                connection.setRequestProperty(
                    "Content-Type",
                    "multipart/form-data; boundary=$boundary"
                )

                DataOutputStream(connection.outputStream).use { output ->

                    fun writeField(name: String, value: String) {
                        output.writeBytes("--$boundary\r\n")
                        output.writeBytes(
                            "Content-Disposition: form-data; name=\"$name\"\r\n\r\n"
                        )
                        output.write(value.toByteArray(Charsets.UTF_8))
                        output.writeBytes("\r\n")
                    }

                    writeField("upload_preset", "uwpkzc3n")

                    output.writeBytes("--$boundary\r\n")
                    output.writeBytes(
                        "Content-Disposition: form-data; name=\"file\"; filename=\"image.jpg\"\r\n"
                    )
                    output.writeBytes("Content-Type: $mimeType\r\n\r\n")

                    contentResolver.openInputStream(uri)?.use { input ->
                        input.copyTo(output)
                    } ?: throw IOException("Unable to read selected image")

                    output.writeBytes("\r\n--$boundary--\r\n")
                    output.flush()
                }

                val responseCode = connection.responseCode
                val responseStream =
                    if (responseCode in 200..299) {
                        connection.inputStream
                    } else {
                        connection.errorStream
                    }

                val response = responseStream?.bufferedReader()?.use {
                    it.readText()
                } ?: ""

                if (responseCode !in 200..299) {
                    throw IOException("Cloudinary error: $response")
                }

                val secureUrl = JSONObject(response).optString("secure_url")

                if (secureUrl.isBlank()) {
                    throw IOException("Cloudinary did not return an image URL")
                }

                runOnUiThread {
                    if (small) {
                        smallImageUrl = secureUrl
                    } else {
                        largeImageUrl = secureUrl
                    }

                    toast("Image uploaded successfully!")
                }

            } catch (error: Exception) {
                Log.e(
                    "HalkaBoroloxRPC",
                    "Cloudinary image upload failed",
                    error
                )

                runOnUiThread {
                    toast("Image upload failed. Please try again.")
                }
            } finally {
                connection?.disconnect()
            }
        }.start()
    }
    

    
    override fun onDestroy() {
        discordCallbackHandler.removeCallbacks(discordCallbackPump)

        discordActivityLifecycleCallbacks?.let {
            application.unregisterActivityLifecycleCallbacks(it)
            discordActivityLifecycleCallbacks = null
        }

        if (discordSdkStarted) {
            Log.i(
                "HalkaBoroloxRPC",
                "Keeping Discord SDK alive after MainActivity destruction."
            )
        }

        super.onDestroy()
    }
}
