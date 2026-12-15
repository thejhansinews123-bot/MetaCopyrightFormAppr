package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.HorizontalScrollView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    enum class ScreenMode {
        LOGIN,
        SETUP_USERNAME,
        SETUP_NAME,
        HOME,
        META_HUB,
        META_STRIKE_FORM,
        PROTON_MAIL,
        TEXT_TEMPLATES,
        MONITORING,
        LEADERBOARD,
        CHAT_LIST,
        CHAT_THREAD,
        SEARCH,
        REELS,
        PROFILE,
        EDIT_PROFILE,
        PAYMENT_KEY
    }

    private data class ChatMessage(
        val id: String,
        val sender: String,
        val text: String,
        val isImageSs: Boolean = false,
        val isQr: Boolean = false,
        val timestamp: Long = System.currentTimeMillis()
    )

    private data class ChatThread(
        val id: String,
        val title: String,
        val folder: String,
        val isMmDeal: Boolean = false,
        val dealStep: Int = 0, // 0=awaiting_2_users, 1=awaiting_amount, 2=awaiting_ss, 3=awaiting_admin_approve, 4=active_deal
        val dealAmount: String = "",
        val messages: MutableList<ChatMessage> = mutableListOf()
    )

    private data class MonitorRecord(
        val id: String,
        val username: String,
        val actionType: String, // "BAN" or "UNBAN"
        val status: String,     // "PENDING" or "COMPLETED"
        val timeTaken: String,
        val actorUsername: String
    )

    private companion object {
        const val PREFS_NAME = "metacopyright_prefs_v2"
        const val REQ_PICK_AVATAR = 1001
        const val REQ_PICK_STORY = 1002
        const val REQ_PICK_DEAL_SS = 1003
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var rootContainer: FrameLayout
    private lateinit var wallpaperView: ImageView
    private lateinit var bodyContainer: FrameLayout
    private lateinit var bottomBarHost: FrameLayout

    private var currentMode: ScreenMode = ScreenMode.HOME
    private var isLoggedIn: Boolean = false
    private var protonLoggedIn: Boolean = false
    private var viewedProfileUserKey: String = "self"
    private var activeChatId: String = "chat_uyrerare"
    private var activeChatFolder: String = "All"
    private var leaderboardFilter: String = "ALL" // "ALL", "BANS", "UNBANS", "DEALS"
    private var searchQuery: String = ""
    private var adminNotificationsCount: Int = 0
    private val adminAlerts = mutableListOf<String>()

    private val chatThreads = mutableListOf<ChatThread>()
    private val monitorRecords = mutableListOf<MonitorRecord>()
    private val sampleUsers = listOf(
        Triple("uyrerare", "आयु !!", "Just tryin to DISAPPEAR!!"),
        Triple("meta_king", "Meta King", "Copyright & Account Ops"),
        Triple("shadowpro", "Shadow Pro", "Escrow & Recovery Specialist"),
        Triple("anime_soul", "Anime Soul", "Creator & Strike Analyst"),
        Triple("royal_creator", "Royal Creator", "Verified Media Partner")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            isLoggedIn = prefs.getBoolean("is_logged_in", false)
            protonLoggedIn = prefs.getBoolean("proton_logged_in", false)
            seedDefaultDataIfNeeded()
            setupRootLayout()
            currentMode = if (!isLoggedIn) {
                ScreenMode.LOGIN
            } else if (prefs.getString("username", "").orEmpty().length < 5) {
                ScreenMode.SETUP_USERNAME
            } else if (prefs.getString("display_name", "").orEmpty().isEmpty()) {
                ScreenMode.SETUP_NAME
            } else {
                ScreenMode.HOME
            }
            renderScreen()
        } catch (e: Exception) {
            setContentView(TextView(this).apply {
                text = "Launch Error:\n${e::class.java.simpleName}: ${e.message}\n\n${e.stackTraceToString().take(900)}"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#7F1D1D"))
                textSize = 12f
                setPadding(32, 48, 32, 48)
            })
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        val uri = data.data ?: return

        when (requestCode) {
            REQ_PICK_AVATAR -> {
                val bmp = decodeSquareBitmap(uri, 512)
                if (bmp != null) {
                    val out = File(cacheDir, "pfp_cropped.png")
                    FileOutputStream(out).use { fos -> bmp.compress(Bitmap.CompressFormat.PNG, 95, fos) }
                    bmp.recycle()
                    prefs.edit().putString("pfp_path", out.absolutePath).apply()
                    Toast.makeText(this, "Profile photo updated", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }
            }
            REQ_PICK_STORY -> {
                val stories = JSONArray(prefs.getString("user_stories", "[]"))
                val mime = contentResolver.getType(uri).orEmpty()
                stories.put(
                    JSONObject()
                        .put("uri", uri.toString())
                        .put("type", if (mime.startsWith("video")) "video" else "image")
                        .put("ts", System.currentTimeMillis())
                )
                prefs.edit().putString("user_stories", stories.toString()).apply()
                Toast.makeText(this, "Story added", Toast.LENGTH_SHORT).show()
                renderScreen()
            }
            REQ_PICK_DEAL_SS -> {
                val thread = chatThreads.find { it.id == activeChatId } ?: return
                val me = currentUsername()
                thread.messages.add(
                    ChatMessage(
                        id = "msg_${System.currentTimeMillis()}",
                        sender = me,
                        text = "[Payment Screenshot Sent: ${uri.lastPathSegment ?: "screenshot.png"}]",
                        isImageSs = true
                    )
                )
                if (thread.isMmDeal && thread.dealStep == 2) {
                    thread.dealStep = 3
                    pushAdminNotification("MM Deal '${thread.title}' mein payment SS aaya hai. Analysis karke approve karein.")
                    thread.messages.add(
                        ChatMessage(
                            id = "sys_ss_${System.currentTimeMillis()}",
                            sender = "MM Bot",
                            text = "Screenshot received. Admin analysis in progress..."
                        )
                    )
                }
                saveChatThreads()
                renderScreen()
            }
        }
    }

    private fun seedDefaultDataIfNeeded() {
        val ed = prefs.edit()
        if (!prefs.contains("username")) ed.putString("username", "uyrerare")
        if (!prefs.contains("display_name")) ed.putString("display_name", "आयु !!")
        if (!prefs.contains("bio")) ed.putString("bio", "Just tryin to DISAPPEAR!!")
        if (!prefs.contains("user_likes")) ed.putInt("user_likes", 34)
        if (!prefs.contains("user_deals")) ed.putInt("user_deals", 3)
        if (!prefs.contains("user_gifts")) ed.putString("user_gifts", """["Crown","Rose","Shield"]""")
        if (!prefs.contains("user_stories")) ed.putString("user_stories", "[]")
        ed.apply()

        if (chatThreads.isEmpty()) {
            chatThreads.addAll(
                listOf(
                    ChatThread(
                        id = "chat_uyrerare",
                        title = "uyrerare",
                        folder = "Personal",
                        messages = mutableListOf(
                            ChatMessage("m1", "uyrerare", "Hey, ready for deal or strike check?"),
                            ChatMessage("m2", "You", "Type /group to start MM deal group.")
                        )
                    ),
                    ChatThread(
                        id = "chat_cipher",
                        title = "Cipher",
                        folder = "Personal",
                        messages = mutableListOf(
                            ChatMessage("m3", "Cipher", "Hloo")
                        )
                    ),
                    ChatThread(
                        id = "chat_taha",
                        title = "Taha Shakeel",
                        folder = "TEREX",
                        messages = mutableListOf(
                            ChatMessage("m4", "Taha Shakeel", "Jo khao")
                        )
                    )
                )
            )
        }

        if (monitorRecords.isEmpty()) {
            monitorRecords.addAll(
                listOf(
                    MonitorRecord("mon1", "target_acc_01", "UNBAN", "COMPLETED", "2h 14m", "uyrerare"),
                    MonitorRecord("mon2", "spam_page_09", "BAN", "COMPLETED", "45m", "meta_king"),
                    MonitorRecord("mon3", "clone_acc_22", "BAN", "PENDING", "In progress", "shadowpro"),
                    MonitorRecord("mon4", "main_id_88", "UNBAN", "COMPLETED", "1h 50m", "uyrerare")
                )
            )
        }
    }

    private fun setupRootLayout() {
        rootContainer = FrameLayout(this)
        wallpaperView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        bodyContainer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        bottomBarHost = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }
        rootContainer.addView(wallpaperView)
        rootContainer.addView(bodyContainer)
        rootContainer.addView(bottomBarHost)
        setContentView(rootContainer)
    }

    private fun applyWallpaper(drawableName: String, fallbackStart: String, fallbackEnd: String) {
        val resId = resources.getIdentifier(drawableName, "drawable", packageName)
        if (resId != 0) {
            wallpaperView.setImageResource(resId)
        } else {
            val gd = GradientDrawable(
                GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.parseColor(fallbackStart), Color.parseColor(fallbackEnd))
            )
            wallpaperView.setImageDrawable(gd)
        }
    }
       private fun renderScreen() {
        bodyContainer.removeAllViews()
        bottomBarHost.removeAllViews()

        val hideBottomNav = currentMode in setOf(
            ScreenMode.LOGIN,
            ScreenMode.SETUP_USERNAME,
            ScreenMode.SETUP_NAME,
            ScreenMode.META_HUB,
            ScreenMode.META_STRIKE_FORM,
            ScreenMode.PROTON_MAIL,
            ScreenMode.TEXT_TEMPLATES,
            ScreenMode.MONITORING,
            ScreenMode.LEADERBOARD,
            ScreenMode.CHAT_THREAD,
            ScreenMode.EDIT_PROFILE,
            ScreenMode.PAYMENT_KEY
        )
        if (!hideBottomNav) {
            buildFloatingBottomBar()
        }

        when (currentMode) {
            ScreenMode.LOGIN -> buildLoginScreen()
            ScreenMode.SETUP_USERNAME -> buildUsernameSetupScreen()
            ScreenMode.SETUP_NAME -> buildNameSetupScreen()
            ScreenMode.HOME -> buildHomeScreen()
            ScreenMode.META_HUB -> buildMetaHubScreen()
            ScreenMode.META_STRIKE_FORM -> buildMetaStrikeFormScreen()
            ScreenMode.PROTON_MAIL -> buildProtonMailScreen()
            ScreenMode.TEXT_TEMPLATES -> buildTextTemplatesScreen()
            ScreenMode.MONITORING -> buildMonitoringScreen()
            ScreenMode.LEADERBOARD -> buildLeaderboardScreen()
            ScreenMode.CHAT_LIST -> buildChatListScreen()
            ScreenMode.CHAT_THREAD -> buildChatThreadScreen()
            ScreenMode.SEARCH -> buildSearchScreen()
            ScreenMode.REELS -> buildReelsScreen()
            ScreenMode.PROFILE -> buildProfileScreen(viewedProfileUserKey)
            ScreenMode.EDIT_PROFILE -> buildEditProfileScreen()
            ScreenMode.PAYMENT_KEY -> buildPaymentKeyScreen()
        }
    }

    private fun buildFloatingBottomBar() {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillDrawable("#F2F4F7", "#FFFFFF", 999f)
            elevation = 16f
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(64)
            ).apply {
                setMargins(dp(16), dp(8), dp(16), dp(16))
            }
            layoutParams = lp
            setPadding(dp(14), dp(6), dp(14), dp(6))
        }

        fun addTab(iconText: String, label: String, target: ScreenMode, isAvatar: Boolean = false) {
            val slot = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    if (target == ScreenMode.PROFILE) {
                        viewedProfileUserKey = "self"
                    }
                    currentMode = target
                    renderScreen()
                }
            }
            if (isAvatar) {
                val pfp = ImageView(this).apply {
                    val sz = dp(36)
                    layoutParams = FrameLayout.LayoutParams(sz, sz, Gravity.CENTER)
                    scaleType = ImageView.ScaleType.CENTER_CROP
                    setImageDrawable(loadAvatarDrawable("self"))
                    clipToOutline = true
                    outlineProvider = circleOutline()
                }
                val dot = View(this).apply {
                    val d = dp(9)
                    layoutParams = FrameLayout.LayoutParams(d, d, Gravity.END or Gravity.BOTTOM).apply {
                        setMargins(0, 0, dp(10), dp(10))
                    }
                    background = circleDrawable("#EF4444", "#FFFFFF", 2)
                }
                slot.addView(pfp)
                slot.addView(dot)
            } else {
                val tv = TextView(this).apply {
                    text = iconText
                    textSize = 20f
                    gravity = Gravity.CENTER
                    setTextColor(
                        if (currentMode == target) Color.parseColor("#0F172A")
                        else Color.parseColor("#475569")
                    )
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
                slot.addView(tv)
            }
            bar.addView(slot)
        }

        addTab("⌂", "Home", ScreenMode.HOME)
        addTab("▶", "Reels", ScreenMode.REELS)
        addTab("💬", "Chat", ScreenMode.CHAT_LIST)
        addTab("🔍", "Search", ScreenMode.SEARCH)
        addTab("", "Profile", ScreenMode.PROFILE, isAvatar = true)

        bottomBarHost.addView(bar)
    }

    private fun buildLoginScreen() {
        applyWallpaper("bg_home_white_silk", "#ECEFF4", "#DCE2EA")
        val scroll = ScrollView(this).apply {
            layoutParams = fullMatchParams()
            setPadding(dp(24), dp(64), dp(24), dp(32))
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCard("#E6FFFFFF", "#CBD5E1", 28f)
            setPadding(dp(24), dp(28), dp(24), dp(28))
        }
        card.addView(TextView(this).apply {
            text = "Metacopyright"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = "Sign in with valid email & password"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            gravity = Gravity.CENTER
            setPadding(0, dp(6), 0, dp(22))
        })

        val emailInput = EditText(this).apply {
            hint = "Enter valid email (e.g. name@domain.com)"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(prefs.getString("user_email", ""))
            styleInputBox()
        }
        val passInput = EditText(this).apply {
            hint = "Password (min 6 characters)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            styleInputBox()
        }
        val btnLogin = Button(this).apply {
            text = "Continue"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#0F172A", "#0F172A", 24f)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(50)).apply {
                topMargin = dp(18)
            }
            layoutParams = lp
            setOnClickListener {
                val email = emailInput.text.toString().trim()
                val pass = passInput.text.toString()
                if (!isValidEmailStrict(email)) {
                    Toast.makeText(this@MainActivity, "Please enter a valid email address", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (pass.length < 6) {
                    Toast.makeText(this@MainActivity, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("user_email", email)
                    .putBoolean("is_logged_in", true)
                    .apply()
                isLoggedIn = true
                currentMode = ScreenMode.SETUP_USERNAME
                renderScreen()
            }
        }

        card.addView(emailInput)
        card.addView(spacer(dp(12)))
        card.addView(passInput)
        card.addView(btnLogin)
        scroll.addView(card)
        bodyContainer.addView(scroll)
    }

    private fun buildUsernameSetupScreen() {
        applyWallpaper("bg_home_white_silk", "#ECEFF4", "#DCE2EA")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCard("#E6FFFFFF", "#CBD5E1", 28f)
            setPadding(dp(24), dp(28), dp(24), dp(28))
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { setMargins(dp(24), 0, dp(24), 0) }
            layoutParams = lp
        }
        box.addView(TextView(this).apply {
            text = "Choose Username"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })
        box.addView(TextView(this).apply {
            text = "Minimum 5 letters, maximum 20 letters"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, dp(4), 0, dp(16))
        })

        val userInput = EditText(this).apply {
            hint = "e.g. shadow_ops"
            setText(prefs.getString("username", ""))
            styleInputBox()
        }
        val btnSaveUser = Button(this).apply {
            text = "Equip Username"
            setTextColor(Color.WHITE)
            background = pillDrawable("#0F172A", "#0F172A", 24f)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(18)
            }
            layoutParams = lp
            setOnClickListener {
                val u = userInput.text.toString().trim()
                if (u.length !in 5..20) {
                    Toast.makeText(this@MainActivity, "Username must be 5 to 20 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit().putString("username", u).apply()
                currentMode = ScreenMode.SETUP_NAME
                renderScreen()
            }
        }
        box.addView(userInput)
        box.addView(btnSaveUser)
        bodyContainer.addView(box)
    }

    private fun buildNameSetupScreen() {
        applyWallpaper("bg_home_white_silk", "#ECEFF4", "#DCE2EA")
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCard("#E6FFFFFF", "#CBD5E1", 28f)
            setPadding(dp(24), dp(28), dp(24), dp(28))
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { setMargins(dp(24), 0, dp(24), 0) }
            layoutParams = lp
        }
        box.addView(TextView(this).apply {
            text = "Set Your Name"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })
        box.addView(TextView(this).apply {
            text = "Minimum 1 letter, maximum 20 letters"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, dp(4), 0, dp(16))
        })

        val nameInput = EditText(this).apply {
            hint = "Enter display name (1-20 chars)"
            setText(prefs.getString("display_name", ""))
            styleInputBox()
        }
        val btnFinish = Button(this).apply {
            text = "Enter App"
            setTextColor(Color.WHITE)
            background = pillDrawable("#0F172A", "#0F172A", 24f)
            val lp = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply {
                topMargin = dp(18)
            }
            layoutParams = lp
            setOnClickListener {
                val n = nameInput.text.toString().trim()
                if (n.length !in 1..20) {
                    Toast.makeText(this@MainActivity, "Name must be 1 to 20 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit().putString("display_name", n).apply()
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        }
        box.addView(nameInput)
        box.addView(btnFinish)
        bodyContainer.addView(box)
    }
        private fun renderHomeScreen() {
        applyWallpaper("bg_home_white_silk", "#F5F5F7", "#E5E7EB")

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(28, 36, 28, 16)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        val btnPlus = TextView(this).apply {
            text = "+"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            gravity = Gravity.CENTER
            background = circleGlass("#CCFFFFFF", "#55FFFFFF")
            layoutParams = LinearLayout.LayoutParams(88, 88)
            setOnClickListener { pickMediaForStory() }
        }

        val tvTitle = TextView(this).apply {
            text = "Metacopyright"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val btnLeaderboard = TextView(this).apply {
            text = "🏆"
            textSize = 20f
            gravity = Gravity.CENTER
            background = circleGlass("#CCFFFFFF", "#55FFFFFF")
            layoutParams = LinearLayout.LayoutParams(88, 88)
            setOnClickListener {
                currentMode = ScreenMode.LEADERBOARD
                renderScreen()
            }
        }

        topBar.addView(btnPlus)
        topBar.addView(tvTitle)
        topBar.addView(btnLeaderboard)

        val centerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(22, 16, 32, 16)
            background = glassCard("#E6FFFFFF", "#66FFFFFF", 60f)
            elevation = 8f
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply { bottomMargin = 60 }
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderScreen()
            }
        }

        val appleBadge = TextView(this).apply {
            text = ""
            textSize = 22f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#090D16"))
            }
            layoutParams = LinearLayout.LayoutParams(68, 68)
        }

        val centerLabel = TextView(this).apply {
            text = "Metacopyright"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            setPadding(20, 0, 0, 0)
        }

        centerPill.addView(appleBadge)
        centerPill.addView(centerLabel)

        root.addView(topBar)
        root.addView(centerPill)
        bodyContainer.addView(root)
    }

    private fun renderMetaHubScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(28, 36, 28, 16)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        // Top-left label only (non-clickable as requested)
        val nonClickableHeader = TextView(this).apply {
            text = "©  Meta copyright form"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#E0F2FE"))
            setPadding(24, 14, 28, 14)
            background = glassCard("#441E3A5F", "#667DD3FC", 40f)
        }
        topRow.addView(nonClickableHeader)

        // Conditional Proton Mail switcher: only when user clicked & logged into Proton Mail
        if (protonLoggedIn) {
            val btnSwitchProton = TextView(this).apply {
                text = "Switch to Proton Mail"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(22, 14, 22, 14)
                background = glassCard("#660284C7", "#99BAE6FD", 40f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { leftMargin = 14 }
                setOnClickListener {
                    currentMode = ScreenMode.PROTON_MAIL
                    renderScreen()
                }
            }
            topRow.addView(btnSwitchProton)
        }

        // Only middle Apple + Metacopyright card is clickable to open strike form
        val middleStrikeBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(24, 20, 28, 20)
            background = glassCard("#661E3A5F", "#997DD3FC", 44f)
            elevation = 10f
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            ).apply {
                setMargins(36, 0, 36, 40)
            }
            setOnClickListener {
                currentMode = ScreenMode.META_STRIKE_FORM
                renderScreen()
            }
        }

        val appleBox = TextView(this).apply {
            text = ""
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                setColor(Color.parseColor("#050811"))
                cornerRadius = 22f
            }
            layoutParams = LinearLayout.LayoutParams(76, 76)
        }

        val strikeText = TextView(this).apply {
            text = "Meta Copyright Strike"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 22
            }
        }

        val chevron = TextView(this).apply {
            text = "›"
            textSize = 24f
            setTextColor(Color.parseColor("#BAE6FD"))
        }

        middleStrikeBtn.addView(appleBox)
        middleStrikeBtn.addView(strikeText)
        middleStrikeBtn.addView(chevron)

        // Bottom 4 glass tiles: Monitoring, Email, Proxy, Text Generator
        val bottomGrid = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(24, 0, 24, 150)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        val tiles = listOf(
            Triple("📈", "Monitoring") {
                currentMode = ScreenMode.MONITORING
                renderScreen()
            },
            Triple("✉️", "Email") {
                currentMode = ScreenMode.PROTON_MAIL
                renderScreen()
            },
            Triple("🗄️", "Proxy") {
                Toast.makeText(this, "Proxy routing active", Toast.LENGTH_SHORT).show()
            },
            Triple("📄", "Text Generator") {
                currentMode = ScreenMode.TEXT_TEMPLATES
                renderScreen()
            }
        )

        tiles.forEach { (ico, title, action) ->
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(10, 22, 10, 22)
                background = glassCard("#55172E4C", "#887DD3FC", 28f)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    setMargins(8, 0, 8, 0)
                }
                setOnClickListener { action() }
            }
            tile.addView(TextView(this).apply {
                text = ico
                textSize = 22f
                gravity = Gravity.CENTER
            })
            tile.addView(TextView(this).apply {
                text = title
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, 8, 0, 0)
            })
            bottomGrid.addView(tile)
        }

        root.addView(topRow)
        root.addView(middleStrikeBtn)
        root.addView(bottomGrid)
        bodyContainer.addView(root)
    }

    private fun renderMetaStrikeFormScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(28, 36, 28, 40)
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
            background = glassCard("#CC0F243C", "#667DD3FC", 28f)
        }

        val topNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topNav.addView(Button(this).apply {
            text = "← Back"
            setTextColor(Color.WHITE)
            background = pillButton("#1E3A5F", 24f)
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderScreen()
            }
        })
        if (protonLoggedIn) {
            topNav.addView(Button(this).apply {
                text = "Switch to Proton Mail"
                setTextColor(Color.WHITE)
                background = pillButton("#0284C7", 24f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    leftMargin = 12
                }
                setOnClickListener {
                    currentMode = ScreenMode.PROTON_MAIL
                    renderScreen()
                }
            })
        }
        box.addView(topNav)

        box.addView(TextView(this).apply {
            text = "MetaCopyright Strike Form"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 20, 0, 14)
        })

        val etClaimant = EditText(this).apply {
            hint = "Rightsholder / Claimant Name"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#661E293B", "#5564748B", 18f)
        }
        val etInfringingUrl = EditText(this).apply {
            hint = "Infringing Content URL / Profile Link"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#661E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = 14
            }
        }
        val etStatement = EditText(this).apply {
            hint = "Copyright Notice / Good Faith Statement"
            minLines = 5
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#661E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = 14
            }
        }

        val btnSubmit = Button(this).apply {
            text = "Prepare & Copy Strike Submission"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = pillButton("#0284C7", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 100).apply {
                topMargin = 20
            }
            setOnClickListener {
                val summary = "Claimant: ${etClaimant.text}\nURL: ${etInfringingUrl.text}\nStatement:\n${etStatement.text}"
                copyToClipboard("Copyright Strike", summary)
                Toast.makeText(this@MainActivity, "Strike submission prepared & copied", Toast.LENGTH_SHORT).show()
            }
        }

        box.addView(etClaimant)
        box.addView(etInfringingUrl)
        box.addView(etStatement)
        box.addView(btnSubmit)
        scroll.addView(box)
        bodyContainer.addView(scroll)
    }

    private fun renderProtonMailScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(20, 32, 20, 20)
        }

        // Inside Proton Mail: only Back to Home / Switch to Home Page (no Switch to MetaCopyright)
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(0, 0, 0, 14)
        }
        bar.addView(Button(this).apply {
            text = "Switch to Home Page"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = pillButton("#0284C7", 24f)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        })
        bar.addView(Button(this).apply {
            text = "Confirm Mail Login"
            setTextColor(Color.WHITE)
            background = pillButton("#15803D", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                leftMargin = 12
            }
            setOnClickListener {
                protonLoggedIn = true
                prefs.edit().putBoolean("proton_logged_in", true).apply()
                Toast.makeText(this@MainActivity, "Proton Mail session marked active", Toast.LENGTH_SHORT).show()
                renderScreen()
            }
        })

        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null && url.contains("mail.proton.me") && (url.contains("inbox") || url.contains("mail"))) {
                        protonLoggedIn = true
                        prefs.edit().putBoolean("proton_logged_in", true).apply()
                    }
                }
            }
            loadUrl("https://mail.proton.me")
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        col.addView(bar)
        col.addView(webView)
        bodyContainer.addView(col)
    }

    private fun renderTextTemplatesScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 36)
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        headerRow.addView(Button(this).apply {
            text = "← Back"
            setTextColor(Color.WHITE)
            background = pillButton("#1E3A5F", 24f)
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderScreen()
            }
        })
        headerRow.addView(TextView(this).apply {
            text = "35 Copyright Templates (55 Lines Each)"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(16, 0, 0, 0)
        })
        listCol.addView(headerRow)

        val templates = generateCopyrightTemplates(35)
        templates.forEachIndexed { idx, tpl ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(22, 20, 22, 20)
                background = glassCard("#CC0F243C", "#667DD3FC", 24f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 16 }
            }
            card.addView(TextView(this).apply {
                text = "Copyright Text #${idx + 1} (${tpl.lines().size} lines)"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#7DD3FC"))
            })
            card.addView(TextView(this).apply {
                text = tpl
                textSize = 11f
                setTextColor(Color.parseColor("#E2E8F0"))
                maxLines = 8
                setPadding(0, 10, 0, 14)
            })
            card.addView(Button(this).apply {
                text = "Copy Full Text (#${idx + 1})"
                setTextColor(Color.WHITE)
                background = pillButton("#0284C7", 20f)
                setOnClickListener {
                    copyToClipboard("Copyright Text #${idx + 1}", tpl)
                    Toast.makeText(this@MainActivity, "Copied Text #${idx + 1}", Toast.LENGTH_SHORT).show()
                }
            })
            listCol.addView(card)
        }

        scroll.addView(listCol)
        bodyContainer.addView(scroll)
    }
        private fun renderMonitoringScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 140)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(Button(this).apply {
            text = "← Back"
            setTextColor(Color.WHITE)
            background = pillButton("#1E3A5F", 24f)
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderScreen()
            }
        })
        topRow.addView(TextView(this).apply {
            text = "Account Monitoring"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(18, 0, 0, 0)
        })
        col.addView(topRow)

        val etTarget = EditText(this).apply {
            hint = "Target Account Username"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#661E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 18 }
        }
        val etDuration = EditText(this).apply {
            hint = "Time Taken (e.g. 1h 25m)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#661E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 12 }
        }
        col.addView(etTarget)
        col.addView(etDuration)

        val actionBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 14 }
        }

        val addCompletedAction = { type: String ->
            val target = etTarget.text.toString().trim().ifEmpty { "account_${monitorRecords.size + 10}" }
            val duration = etDuration.text.toString().trim().ifEmpty { "1h 10m" }
            val actor = currentUsername()
            val rec = MonitorRecord(
                id = "mon_${System.currentTimeMillis()}",
                username = target,
                actionType = type,
                status = "COMPLETED",
                timeTaken = duration,
                actorUsername = actor
            )
            monitorRecords.add(0, rec)

            val notifText = if (type == "UNBAN") {
                "account has been unbanned\nUsername: $target\nTime taken: $duration"
            } else {
                "account has been banned\nUsername: $target\nTime taken: $duration"
            }
            Toast.makeText(this, notifText, Toast.LENGTH_LONG).show()
            AlertDialog.Builder(this)
                .setTitle("Monitoring Completion Notice")
                .setMessage(notifText)
                .setPositiveButton("OK", null)
                .show()
            renderScreen()
        }

        actionBtns.addView(Button(this).apply {
            text = "Complete Unban"
            setTextColor(Color.WHITE)
            background = pillButton("#15803D", 22f)
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { rightMargin = 8 }
            setOnClickListener { addCompletedAction("UNBAN") }
        })
        actionBtns.addView(Button(this).apply {
            text = "Complete Ban"
            setTextColor(Color.WHITE)
            background = pillButton("#B91C1C", 22f)
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { leftMargin = 8 }
            setOnClickListener { addCompletedAction("BAN") }
        })
        col.addView(actionBtns)

        col.addView(TextView(this).apply {
            text = "Only COMPLETED bans/unbans push to Leaderboard (Pending excluded)"
            textSize = 12f
            setTextColor(Color.parseColor("#BAE6FD"))
            setPadding(0, 18, 0, 10)
        })

        monitorRecords.forEach { rec ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(22, 18, 22, 18)
                background = glassCard("#BB0F243C", "#667DD3FC", 22f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
            }
            card.addView(TextView(this).apply {
                text = "${rec.actionType} • @${rec.username} • [${rec.status}]"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = "By @${rec.actorUsername} • Time taken: ${rec.timeTaken}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            col.addView(card)
        }

        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun renderLeaderboardScreen() {
        applyWallpaper("bg_leaderboard_clouds", "#CBD5E1", "#94A3B8")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 140)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = circleGlass("#55FFFFFF", "#88FFFFFF")
            layoutParams = LinearLayout.LayoutParams(84, 84)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        })
        topBar.addView(TextView(this).apply {
            text = "Profiles ($leaderboardFilter)"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(20, 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "▼ Filter"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(24, 16, 24, 16)
            background = glassCard("#55FFFFFF", "#99FFFFFF", 36f)
            setOnClickListener {
                val options = arrayOf("ALL", "BANS", "UNBANS", "DEALS")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Select Leaderboard Category")
                    .setItems(options) { _, which ->
                        leaderboardFilter = options[which]
                        renderScreen()
                    }
                    .show()
            }
        })
        col.addView(topBar)

        val completedOnly = monitorRecords.filter { it.status == "COMPLETED" }
        val userPool = linkedSetOf(
            currentUsername(),
            "uyrerare",
            "meta_king",
            "shadowpro",
            "anime_soul",
            "royal_creator"
        )

        val rows = userPool.map { uname ->
            val bans = completedOnly.count { it.actorUsername == uname && it.actionType == "BAN" }
            val unbans = completedOnly.count { it.actorUsername == uname && it.actionType == "UNBAN" }
            val deals = if (uname == currentUsername()) prefs.getInt("user_deals", 3) else 3
            val metricScore = when (leaderboardFilter) {
                "BANS" -> bans
                "UNBANS" -> unbans
                "DEALS" -> deals
                else -> (bans * 100) + (unbans * 100) + (deals * 50)
            }
            QuadrupleUserStats(uname, bans, unbans, deals, metricScore)
        }.sortedByDescending { it.score }

        rows.forEachIndexed { index, item ->
            val rank = index + 1
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(20, 18, 24, 18)
                background = glassCard(
                    if (rank == 1) "#99DBEAFE" else "#66E2E8F0",
                    if (rank == 1) "#E6FFFFFF" else "#99FFFFFF",
                    32f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 14 }
                setOnClickListener {
                    viewedProfileUserKey = item.username
                    currentMode = ScreenMode.PROFILE
                    renderScreen()
                }
            }
            rowCard.addView(TextView(this).apply {
                text = if (rank == 1) "👑\n1" else "$rank"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(76, 76)
            })
            rowCard.addView(TextView(this).apply {
                text = "⚔️"
                textSize = 20f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#0F172A"))
                }
                layoutParams = LinearLayout.LayoutParams(82, 82).apply { leftMargin = 8 }
            })
            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = 16
                }
            }
            infoCol.addView(TextView(this).apply {
                text = "${item.username} ✓"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            infoCol.addView(TextView(this).apply {
                text = "Bans: ${item.bans}  •  Unbans: ${item.unbans}  •  Deals: ${item.deals}"
                textSize = 12f
                setTextColor(Color.parseColor("#F1F5F9"))
            })
            rowCard.addView(infoCol)
            rowCard.addView(TextView(this).apply {
                text = "★ ${item.score}"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            col.addView(rowCard)
        }

        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun renderChatListScreen() {
        applyWallpaper("bg_home_white_silk", "#F8FAFC", "#E2E8F0")
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 140)
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "Telegram Chats"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (adminNotificationsCount > 0) {
            header.addView(TextView(this).apply {
                text = "🔔 $adminNotificationsCount"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(18, 10, 18, 10)
                background = pillButton("#DC2626", 24f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = 10
                }
                setOnClickListener { openAdminNotificationsDialog() }
            })
        }
        header.addView(TextView(this).apply {
            text = "+"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = circleGlass("#2563EB", "#93C5FD")
            layoutParams = LinearLayout.LayoutParams(84, 84)
            setOnClickListener { openChatPlusMenu() }
        })
        col.addView(header)

        val folders = linkedSetOf("All", "Personal", "Groups", "Broadcast", "TEREX")
        chatThreads.forEach { folders.add(it.folder) }
        val folderScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 14 }
        }
        val folderRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        folders.forEach { fName ->
            val selected = activeChatFolder == fName
            folderRow.addView(TextView(this).apply {
                text = fName
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#1E293B"))
                setPadding(24, 12, 24, 12)
                background = pillButton(if (selected) "#2563EB" else "#E2E8F0", 28f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = 10
                }
                setOnClickListener {
                    activeChatFolder = fName
                    renderScreen()
                }
            })
        }
        folderScroll.addView(folderRow)
        col.addView(folderScroll)

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = 14 }
        }
        val threadList = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val filtered = chatThreads.filter {
            activeChatFolder == "All" || it.folder.equals(activeChatFolder, ignoreCase = true)
        }
        filtered.forEach { th ->
            val lastMsg = th.messages.lastOrNull()?.text ?: "No messages yet"
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(20, 18, 20, 18)
                background = glassCard("#D9FFFFFF", "#66CBD5E1", 24f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
                setOnClickListener {
                    activeChatId = th.id
                    currentMode = ScreenMode.CHAT_THREAD
                    renderScreen()
                }
            }
            row.addView(TextView(this).apply {
                text = if (th.isMmDeal) "🛡️" else th.title.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(if (th.isMmDeal) Color.parseColor("#0F766E") else Color.parseColor("#3B82F6"))
                }
                layoutParams = LinearLayout.LayoutParams(84, 84)
            })
            val txtCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = 16
                }
            }
            txtCol.addView(TextView(this).apply {
                text = th.title
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
            txtCol.addView(TextView(this).apply {
                text = lastMsg
                textSize = 12f
                maxLines = 1
                setTextColor(Color.parseColor("#475569"))
            })
            row.addView(txtCol)
            threadList.addView(row)
        }
        listScroll.addView(threadList)
        col.addView(listScroll)
        bodyContainer.addView(col)
    }
        private fun renderMonitoringScreen() {
        applyWallpaper("bg_metacopyright_blue", "#061A2E", "#0B3A63")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 150)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(Button(this).apply {
            text = "← Back"
            setTextColor(Color.WHITE)
            background = pillButton("#1E3A5F", 24f)
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderScreen()
            }
        })
        topRow.addView(TextView(this).apply {
            text = "Monitoring"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 16
            }
        })
        topRow.addView(Button(this).apply {
            text = "🏆 Board"
            setTextColor(Color.WHITE)
            background = pillButton("#0284C7", 24f)
            setOnClickListener {
                currentMode = ScreenMode.LEADERBOARD
                renderScreen()
            }
        })
        col.addView(topRow)

        val addBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 22, 24, 22)
            background = glassCard("#B30F243C", "#777DD3FC", 26f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 18 }
        }
        addBox.addView(TextView(this).apply {
            text = "Add Account Monitoring"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })

        val etTargetUser = EditText(this).apply {
            hint = "Target account username"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(20, 16, 20, 16)
            background = glassCard("#551E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 12 }
        }
        val etDuration = EditText(this).apply {
            hint = "Time taken (e.g. 1h 25m)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(20, 16, 20, 16)
            background = glassCard("#551E293B", "#5564748B", 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10 }
        }

        val actionBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 14 }
        }

        actionBtns.addView(Button(this).apply {
            text = "Complete Ban"
            setTextColor(Color.WHITE)
            background = pillButton("#B91C1C", 22f)
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { rightMargin = 8 }
            setOnClickListener {
                val target = etTargetUser.text.toString().trim().ifEmpty { "account_banned" }
                val dur = etDuration.text.toString().trim().ifEmpty { "38m" }
                completeMonitorAction(target, "BAN", dur)
                renderScreen()
            }
        })

        actionBtns.addView(Button(this).apply {
            text = "Complete Unban"
            setTextColor(Color.WHITE)
            background = pillButton("#15803D", 22f)
            layoutParams = LinearLayout.LayoutParams(0, 96, 1f).apply { leftMargin = 8 }
            setOnClickListener {
                val target = etTargetUser.text.toString().trim().ifEmpty { "account_unbanned" }
                val dur = etDuration.text.toString().trim().ifEmpty { "1h 12m" }
                completeMonitorAction(target, "UNBAN", dur)
                renderScreen()
            }
        })

        addBox.addView(etTargetUser)
        addBox.addView(etDuration)
        addBox.addView(actionBtns)
        col.addView(addBox)

        col.addView(TextView(this).apply {
            text = "Monitored Accounts (Only COMPLETED push to Leaderboard)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#BAE6FD"))
            setPadding(4, 20, 0, 10)
        })

        monitorRecords.forEach { rec ->
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(22, 18, 22, 18)
                background = glassCard("#B30F243C", "#667DD3FC", 22f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
            }
            rowCard.addView(TextView(this).apply {
                text = "@${rec.username}  •  ${rec.actionType}  •  ${rec.status}"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (rec.status == "COMPLETED") Color.parseColor("#86EFAC") else Color.parseColor("#FDE047"))
            })
            rowCard.addView(TextView(this).apply {
                text = "By @${rec.actorUsername}  |  Time taken: ${rec.timeTaken}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, 4, 0, 0)
            })
            if (rec.status == "PENDING") {
                rowCard.addView(Button(this).apply {
                    text = "Mark ${rec.actionType} Completed"
                    setTextColor(Color.WHITE)
                    background = pillButton("#0284C7", 20f)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 84).apply {
                        topMargin = 10
                    }
                    setOnClickListener {
                        rec.status = "COMPLETED"
                        notifyCompletion(rec.username, rec.actionType, rec.timeTaken)
                        renderScreen()
                    }
                })
            }
            col.addView(rowCard)
        }

        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun completeMonitorAction(targetUsername: String, actionType: String, timeTaken: String) {
        val actor = currentUsername()
        val idx = monitorRecords.indexOfFirst {
            it.username.equals(targetUsername, true) && it.actionType == actionType && it.status == "PENDING"
        }
        if (idx >= 0) {
            monitorRecords[idx] = monitorRecords[idx].copy(status = "COMPLETED", timeTaken = timeTaken, actorUsername = actor)
        } else {
            monitorRecords.add(0, MonitorRecord("mon_${System.currentTimeMillis()}", targetUsername, actionType, "COMPLETED", timeTaken, actor))
        }
        notifyCompletion(targetUsername, actionType, timeTaken)
    }

    private fun notifyCompletion(username: String, actionType: String, timeTaken: String) {
        val statusMsg = if (actionType == "UNBAN") {
            "account has been unbanned\nUsername: @$username\nTime taken: $timeTaken"
        } else {
            "account has been banned\nUsername: @$username\nTime taken: $timeTaken"
        }
        pushAdminNotification(statusMsg)
        AlertDialog.Builder(this)
            .setTitle("Monitoring Update")
            .setMessage(statusMsg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun renderLeaderboardScreen() {
        applyWallpaper("bg_leaderboard_clouds", "#94A3B8", "#E2E8F0")

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 150)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 28f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = circleGlass("#44FFFFFF", "#88FFFFFF")
            layoutParams = LinearLayout.LayoutParams(88, 88)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        })
        topBar.addView(TextView(this).apply {
            text = "Profiles"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 20
            }
        })
        topBar.addView(TextView(this).apply {
            text = "▼ Filter"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(24, 16, 24, 16)
            background = glassCard("#55FFFFFF", "#99FFFFFF", 40f)
            setOnClickListener {
                val options = arrayOf("All Completed", "Bans Only", "Unbans Only", "Deals Only")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Filter Leaderboard")
                    .setItems(options) { _, which ->
                        leaderboardFilter = when (which) {
                            1 -> "BANS"
                            2 -> "UNBANS"
                            3 -> "DEALS"
                            else -> "ALL"
                        }
                        renderScreen()
                    }
                    .show()
            }
        })
        col.addView(topBar)

        col.addView(TextView(this).apply {
            text = "Active Filter: $leaderboardFilter (Completed Bans/Unbans & Deals)"
            textSize = 12f
            setTextColor(Color.parseColor("#F8FAFC"))
            setPadding(6, 12, 0, 12)
        })

        val completedOnly = monitorRecords.filter { it.status == "COMPLETED" }
        val userKeys = (sampleUsers.map { it.first } + currentUsername() + completedOnly.map { it.actorUsername }).distinct()

        val ranked = userKeys.map { uKey ->
            val bans = completedOnly.count { it.actorUsername.equals(uKey, true) && it.actionType == "BAN" }
            val unbans = completedOnly.count { it.actorUsername.equals(uKey, true) && it.actionType == "UNBAN" }
            val deals = if (uKey == currentUsername()) prefs.getInt("user_deals", 3) else 2
            val displayTitle = sampleUsers.find { it.first == uKey }?.second
                ?: if (uKey == currentUsername()) currentDisplayName() else uKey
            val metricValue = when (leaderboardFilter) {
                "BANS" -> bans
                "UNBANS" -> unbans
                "DEALS" -> deals
                else -> (bans * 100) + (unbans * 120) + (deals * 50)
            }
            Quadruple(uKey, displayTitle, metricValue, "Bans: $bans • Unbans: $unbans • Deals: $deals")
        }.sortedByDescending { it.third }

        ranked.forEachIndexed { index, item ->
            val rankNum = index + 1
            val isTop1 = rankNum == 1
            val cardWrap = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 14 }
            }
            if (isTop1) {
                cardWrap.addView(TextView(this).apply {
                    text = "👑"
                    textSize = 20f
                    setPadding(16, 0, 0, 2)
                })
            }
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(20, 18, 24, 18)
                background = glassCard(
                    if (isTop1) "#8893C5FD" else "#66CBD5E1",
                    if (isTop1) "#EEFFFFFF" else "#99FFFFFF",
                    36f
                )
            }
            row.addView(TextView(this).apply {
                text = "$rankNum"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = glassCard("#44FFFFFF", "#77FFFFFF", 24f)
                layoutParams = LinearLayout.LayoutParams(72, 72)
            })
            row.addView(TextView(this).apply {
                text = "🛡️"
                textSize = 20f
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#0B1120"))
                }
                layoutParams = LinearLayout.LayoutParams(76, 76).apply { leftMargin = 14 }
            })
            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = 16
                }
            }
            infoCol.addView(TextView(this).apply {
                text = "${item.second}  ✓"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            infoCol.addView(TextView(this).apply {
                text = "@${item.first} • ${item.fourth}"
                textSize = 11f
                setTextColor(Color.parseColor("#F1F5F9"))
            })
            row.addView(infoCol)
            row.addView(TextView(this).apply {
                text = "⭐ ${item.third}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            cardWrap.addView(row)
            col.addView(cardWrap)
        }

        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun renderChatListScreen() {
        applyWallpaper("bg_home_white_silk", "#FFFFFF", "#F1F5F9")
        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(24, 34, 24, 150)
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "Chats"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "Alerts ($adminNotificationsCount)"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(18, 10, 18, 10)
            background = pillButton("#0284C7", 24f)
            setOnClickListener {
                val msg = if (adminAlerts.isEmpty()) "No admin notifications yet" else adminAlerts.joinToString("\n\n")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Admin & Deal Notifications")
                    .setMessage(msg)
                    .setPositiveButton("Close", null)
                    .show()
            }
        })
        topBar.addView(TextView(this).apply {
            text = "+"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#2563EB"))
            }
            layoutParams = LinearLayout.LayoutParams(84, 84).apply { leftMargin = 14 }
            setOnClickListener { showPlusCreateDialog() }
        })
        col.addView(topBar)

                val folders: List<String> = (listOf("All", "Personal", "TEREX", "Groups", "Broadcast") + customFolders()).distinct()
        val folderScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 16 }
        }
        val folderRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        folders.forEach { f ->
            val selected = activeChatFolder == f
            folderRow.addView(TextView(this).apply {
                text = f
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#334155"))
                setPadding(24, 12, 24, 12)
                background = pillButton(if (selected) "#2563EB" else "#E2E8F0", 28f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    rightMargin = 12
                }
                setOnClickListener {
                    activeChatFolder = f
                    renderScreen()
                }
            })
        }
        folderScroll.addView(folderRow)
        col.addView(folderScroll)

        val filtered = chatThreads.filter {
            activeChatFolder == "All" || it.folder.equals(activeChatFolder, true)
        }

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = 14
            }
        }
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        filtered.forEach { th ->
            val lastMsg = th.messages.lastOrNull()?.text ?: "No messages yet"
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(20, 18, 20, 18)
                background = glassCard("#E6FFFFFF", "#66CBD5E1", 24f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
                setOnClickListener {
                    activeChatId = th.id
                    currentMode = ScreenMode.CHAT_THREAD
                    renderScreen()
                }
            }
     private fun renderSearchScreen() {
        applyWallpaper("bg_search_dark_cross", "#050507", "#18181B")

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 38, 24, 150)
        }

        val etSearch = EditText(this).apply {
            hint = "Search username..."
            setText(searchQuery)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#CBD5E1"))
            setPadding(28, 22, 28, 22)
            background = glassCard("#663F3F46", "#88A1A1AA", 40f)
        }
        val btnGo = Button(this).apply {
            text = "Search User"
            setTextColor(Color.WHITE)
            background = pillButton("#27272A", 24f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                92
            ).apply { topMargin = 12 }
            setOnClickListener {
                searchQuery = etSearch.text.toString().trim()
                renderScreen()
            }
        }
        col.addView(etSearch)
        col.addView(btnGo)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f).apply {
                topMargin = 16
            }
        }
        val resultsBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val allProfiles = buildList {
            add(Triple(currentUsername(), currentDisplayName(), currentBio()))
            addAll(sampleUsers)
        }.filter {
            searchQuery.isEmpty() ||
                it.first.contains(searchQuery, true) ||
                it.second.contains(searchQuery, true)
        }

        allProfiles.forEach { (uName, dName, bioText) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                setPadding(22, 18, 22, 18)
                background = glassCard("#6618181B", "#6671717A", 24f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 10 }
                setOnClickListener {
                    viewedProfileUserKey = if (uName == currentUsername()) "self" else uName
                    currentMode = ScreenMode.PROFILE
                    renderScreen()
                }
            }
            card.addView(TextView(this).apply {
                text = "@${uName.take(1).uppercase()}"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#3F3F46"))
                }
                layoutParams = LinearLayout.LayoutParams(82, 82)
            })
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = 16
                }
            }
            info.addView(TextView(this).apply {
                text = "@$uName  •  $dName"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            info.addView(TextView(this).apply {
                text = bioText
                textSize = 12f
                setTextColor(Color.parseColor("#D4D4D8"))
                maxLines = 1
            })
            card.addView(info)
            resultsBox.addView(card)
        }

        scroll.addView(resultsBox)
        col.addView(scroll)
        bodyContainer.addView(col)
    }

    private fun renderReelsScreen() {
        applyWallpaper("bg_home_white_silk", "#F8FAFC", "#E2E8F0")
        val stories = JSONArray(prefs.getString("user_stories", "[]"))
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 38, 24, 150)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(TextView(this).apply {
            text = "Stories & Reels (${stories.length()})"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })
        col.addView(Button(this).apply {
            text = "+ Add Story"
            setTextColor(Color.WHITE)
            background = pillButton("#0F172A", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, 92).apply {
                topMargin = 14
            }
            setOnClickListener { pickMediaForStory() }
        })

        for (i in 0 until stories.length()) {
            val obj = stories.optJSONObject(i) ?: continue
            col.addView(TextView(this).apply {
                text = "Story #${i + 1} (${obj.optString("type", "image")})\n${obj.optString("uri")}"
                textSize = 13f
                setTextColor(Color.parseColor("#0F172A"))
                setPadding(20, 18, 20, 18)
                background = glassCard("#E6FFFFFF", "#66CBD5E1", 22f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = 12 }
            })
        }

        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun renderProfileScreen() {
        applyWallpaper("bg_profile_pink_liquid", "#F9A8D4", "#FBCFE8")
        val isSelf = viewedProfileUserKey == "self" || viewedProfileUserKey == currentUsername()
        val otherUser = sampleUsers.find { it.first == viewedProfileUserKey }

        val targetUsername = if (isSelf) currentUsername() else (otherUser?.first ?: viewedProfileUserKey)
        val targetName = if (isSelf) currentDisplayName() else (otherUser?.second ?: targetUsername)
        val targetBio = if (isSelf) currentBio() else (otherUser?.third ?: "Verified Creator")

        val storiesArr = JSONArray(prefs.getString("user_stories", "[]"))
        val likesCount = if (isSelf) prefs.getInt("user_likes", 34) else 34
        val dealsCount = if (isSelf) prefs.getInt("user_deals", 3) else 3
        val giftsArr = JSONArray(prefs.getString("user_gifts", """["Crown","Rose","Shield"]"""))

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 150)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = if (isSelf) "+" else "‹"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            gravity = Gravity.CENTER
            background = circleGlass("#99FFFFFF", "#CCFFFFFF")
            layoutParams = LinearLayout.LayoutParams(86, 86)
            setOnClickListener {
                if (isSelf) pickMediaForStory()
                else {
                    viewedProfileUserKey = "self"
                    renderScreen()
                }
            }
        })
        topBar.addView(TextView(this).apply {
            text = targetUsername
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "🏆"
            textSize = 20f
            gravity = Gravity.CENTER
            background = circleGlass("#99FFFFFF", "#CCFFFFFF")
            layoutParams = LinearLayout.LayoutParams(86, 86)
            setOnClickListener {
                currentMode = ScreenMode.LEADERBOARD
                renderScreen()
            }
        })
        col.addView(topBar)

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 22 }
        }

        val avatarView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#111827"))
            }
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            layoutParams = LinearLayout.LayoutParams(176, 176)
            val savedPath = prefs.getString("pfp_path", "")
            if (isSelf && !savedPath.isNullOrEmpty() && File(savedPath).exists()) {
                setImageBitmap(BitmapFactory.decodeFile(savedPath))
            }
        }
        headerRow.addView(avatarView)

        val rightStats = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = 20
            }
        }
        rightStats.addView(TextView(this).apply {
            text = targetName
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
        })

        val countersRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 10 }
        }
        listOf(
            storiesArr.length().toString() to "Stories",
            likesCount.toString() to "Like",
            dealsCount.toString() to "Deals"
        ).forEach { (num, lbl) ->
            val statBox = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            statBox.addView(TextView(this).apply {
                text = num
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#111827"))
                gravity = Gravity.CENTER
            })
            statBox.addView(TextView(this).apply {
                text = lbl
                textSize = 13f
                setTextColor(Color.parseColor("#1F2937"))
                gravity = Gravity.CENTER
            })
            countersRow.addView(statBox)
        }
        rightStats.addView(countersRow)
        headerRow.addView(rightStats)
        col.addView(headerRow)

        col.addView(TextView(this).apply {
            text = targetBio
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            setTextColor(Color.parseColor("#111827"))
            setPadding(4, 16, 4, 14)
        })

        if (isSelf) {
            // Own profile: edit username, pfp, name, bio
            col.addView(Button(this).apply {
                text = "Edit Profile (Username, PFP, Name, Bio)"
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                background = pillButton("#4F6DF5", 28f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 98)
                setOnClickListener {
                    currentMode = ScreenMode.EDIT_PROFILE
                    renderScreen()
                }
            })
        } else {
            // Other profile: no edit options; Like + Stories + Gifts + Deals/Likes info
            col.addView(Button(this).apply {
                text = "Like"
                setTextColor(Color.WHITE)
                typeface = Typeface.DEFAULT_BOLD
                background = pillButton("#4F6DF5", 28f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 98)
                setOnClickListener {
                    val updated = prefs.getInt("user_likes", 34) + 1
                    prefs.edit().putInt("user_likes", updated).apply()
                    Toast.makeText(this@MainActivity, "Liked @$targetUsername", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }
            })
        }

        val actionTabs = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 14 }
        }
        actionTabs.addView(Button(this).apply {
            text = "▦  Stories"
            setTextColor(Color.parseColor("#111827"))
            background = glassCard("#CCFFFFFF", "#AAFFFFFF", 40f)
            layoutParams = LinearLayout.LayoutParams(0, 92, 1f).apply { rightMargin = 8 }
            setOnClickListener {
                Toast.makeText(this@MainActivity, "Stories: ${storiesArr.length()}", Toast.LENGTH_SHORT).show()
            }
        })
        actionTabs.addView(Button(this).apply {
            text = "🎁  Gifts (${giftsArr.length()})"
            setTextColor(Color.parseColor("#111827"))
            background = glassCard("#CCFFFFFF", "#AAFFFFFF", 40f)
            layoutParams = LinearLayout.LayoutParams(0, 92, 1f).apply { leftMargin = 8 }
            setOnClickListener {
                val list = (0 until giftsArr.length()).mapNotNull { giftsArr.optString(it) }.joinToString(", ")
                Toast.makeText(this@MainActivity, "Gifts: $list", Toast.LENGTH_SHORT).show()
            }
        })
        col.addView(actionTabs)

        val emptyStoriesBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(24, 60, 24, 60)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = 20 }
        }
        emptyStoriesBox.addView(TextView(this).apply {
            text = "📷"
            textSize = 36f
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setStroke(4, Color.parseColor("#111827"))
            }
            layoutParams = LinearLayout.LayoutParams(128, 128)
            setOnClickListener { if (isSelf) pickMediaForStory() }
        })
        emptyStoriesBox.addView(TextView(this).apply {
            text = if (storiesArr.length() == 0) "No stories yet" else "${storiesArr.length()} active stories"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
            setPadding(0, 14, 0, 0)
        })
        col.addView(emptyStoriesBox)

        scroll.addView(col)
        root.addView(scroll)
        bodyContainer.addView(root)
    }

    private fun renderEditProfileScreen() {
        applyWallpaper("bg_profile_pink_liquid", "#F9A8D4", "#FBCFE8")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(26, 38, 26, 40)
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(28, 28, 28, 28)
            background = glassCard("#E6FFFFFF", "#AAFFFFFF", 30f)
        }

        card.addView(TextView(this).apply {
            text = "Edit Your Profile"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#111827"))
        })

        val etUsername = EditText(this).apply {
            hint = "Username (5-20 chars)"
            setText(currentUsername())
            setTextColor(Color.parseColor("#111827"))
            setPadding(20, 16, 20, 16)
            background = glassCard("#80FFFFFF", "#6694A3B8", 18f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 14 }
        }
        val etName = EditText(this).apply {
            hint = "Name (1-20 chars)"
            setText(currentDisplayName())
            setTextColor(Color.parseColor("#111827"))
            setPadding(20, 16, 20, 16)
            background = glassCard("#80FFFFFF", "#6694A3B8", 18f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
        }
        val etBio = EditText(this).apply {
            hint = "Bio"
            setText(currentBio())
            setTextColor(Color.parseColor("#111827"))
            setPadding(20, 16, 20, 16)
            background = glassCard("#80FFFFFF", "#6694A3B8", 18f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = 12 }
        }

        card.addView(Button(this).apply {
            text = "Change PFP (Crop Square)"
            setTextColor(Color.WHITE)
            background = pillButton("#0F172A", 22f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 92).apply { topMargin = 14 }
            setOnClickListener {
                val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
                startActivityForResult(intent, REQ_PICK_AVATAR)
            }
        })

        card.addView(etUsername)
        card.addView(etName)
        card.addView(etBio)

        card.addView(Button(this).apply {
            text = "Save Profile"
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD
            background = pillButton("#4F6DF5", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 98).apply { topMargin = 18 }
            setOnClickListener {
                val u = etUsername.text.toString().trim()
                val n = etName.text.toString().trim()
                val b = etBio.text.toString().trim()
                if (u.length !in 5..20) {
                                        Toast.makeText(this@MainActivity, "Username must be 5 to 20 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (n.length !in 1..20) {
                    Toast.makeText(this@MainActivity, "Name must be 1 to 20 characters", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("username", u)
                    .putString("display_name", n)
                    .putString("bio", b)
                    .apply()
                viewedProfileUserKey = "self"
                currentMode = ScreenMode.PROFILE
                renderScreen()
            }
        })

        card.addView(Button(this).apply {
            text = "Cancel"
            setTextColor(Color.parseColor("#111827"))
            background = pillButton("#E2E8F0", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 92).apply {
                topMargin = 10
            }
            setOnClickListener {
                currentMode = ScreenMode.PROFILE
                renderScreen()
            }
        })

        scroll.addView(card)
        bodyContainer.addView(scroll)
    }

    private fun renderPaymentKeyScreen() {
        applyWallpaper("bg_metacopyright_blue", "#090D16", "#111827")
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(24, 34, 24, 40)
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(Button(this).apply {
            text = "← Back"
            setTextColor(Color.WHITE)
            background = pillButton("#1E293B", 24f)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        })
        col.addView(TextView(this).apply {
            text = "₹359 / 1 Month — Access Key"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(0, 18, 0, 12)
        })
        val etKey = EditText(this).apply {
            hint = "Enter 5-char access key"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setPadding(22, 18, 22, 18)
            background = glassCard("#551E293B", "#66475569", 20f)
        }
        col.addView(etKey)
        col.addView(Button(this).apply {
            text = "Login with Key"
            setTextColor(Color.WHITE)
            background = pillButton("#15803D", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 98).apply {
                topMargin = 14
            }
            setOnClickListener {
                val k = etKey.text.toString().trim()
                if (k.length == 5) {
                    prefs.edit().putString("access_key", k).apply()
                    Toast.makeText(this@MainActivity, "Access key verified", Toast.LENGTH_SHORT).show()
                    currentMode = ScreenMode.HOME
                    renderScreen()
                } else {
                    Toast.makeText(this@MainActivity, "Enter a valid 5-character access key", Toast.LENGTH_SHORT).show()
                }
            }
        })
        scroll.addView(col)
        bodyContainer.addView(scroll)
    }

    private fun showPlusCreateDialog() {
        val options = arrayOf("New Group", "New Broadcast", "New Folder")
        AlertDialog.Builder(this)
            .setTitle("Create in Chats")
            .setItems(options) { _, which ->
                val input = EditText(this)
                input.hint = when (which) {
                    0 -> "Enter group name"
                    1 -> "Enter broadcast name"
                    else -> "Enter folder name"
                }
                AlertDialog.Builder(this)
                    .setTitle(options[which])
                    .setView(input)
                    .setPositiveButton("Create") { _, _ ->
                        val name = input.text.toString().trim().ifEmpty { "Untitled" }
                        when (which) {
                            0 -> {
                                chatThreads.add(0, ChatThread("grp_${System.currentTimeMillis()}", name, "Groups"))
                                activeChatFolder = "Groups"
                            }
                            1 -> {
                                chatThreads.add(0, ChatThread("bc_${System.currentTimeMillis()}", "Broadcast: $name", "Broadcast"))
                                activeChatFolder = "Broadcast"
                            }
                            2 -> {
                                val set = customFolders().toMutableSet().apply { add(name) }
                                prefs.edit().putStringSet("custom_folders", set).apply()
                                activeChatFolder = name
                            }
                        }
                        saveChatThreads()
                        renderScreen()
                    }
                    .setNegativeButton("Cancel", null)
                    .show()
            }
            .show()
    }

    private fun pickMediaForStory() {
        val intent = Intent(Intent.ACTION_PICK).apply {
            setDataAndType(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, "image/*")
        }
        startActivityForResult(intent, REQ_PICK_STORY)
    }

    private fun currentUsername(): String = prefs.getString("username", "uyrerare").orEmpty().ifEmpty { "uyrerare" }
    private fun currentDisplayName(): String = prefs.getString("display_name", "आयु !!").orEmpty().ifEmpty { "आयु !!" }
    private fun currentBio(): String = prefs.getString("bio", "Just tryin to DISAPPEAR!!").orEmpty()
    private fun customFolders(): Set<String> = prefs.getStringSet("custom_folders", emptySet()).orEmpty()

    private fun pushAdminNotification(msg: String) {
        adminNotificationsCount += 1
        adminAlerts.add(0, "#$adminNotificationsCount: $msg")
    }

    private fun saveChatThreads() {
        val arr = JSONArray()
        chatThreads.forEach { th ->
            val mArr = JSONArray()
            th.messages.forEach { m ->
                mArr.put(
                    JSONObject()
                        .put("id", m.id)
                        .put("sender", m.sender)
                        .put("text", m.text)
                        .put("isSs", m.isImageSs)
                        .put("isQr", m.isQr)
                )
            }
            arr.put(
                JSONObject()
                    .put("id", th.id)
                    .put("title", th.title)
                    .put("folder", th.folder)
                    .put("isMm", th.isMmDeal)
                    .put("step", th.dealStep)
                    .put("amt", th.dealAmount)
                    .put("msgs", mArr)
            )
        }
        prefs.edit().putString("saved_chats_json", arr.toString()).apply()
    }

    private fun isValidRealEmail(email: String): Boolean {
        val parts = email.split("@")
        if (parts.size != 2 || parts[0].isEmpty() || !parts[1].contains(".")) return false
        return android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun generateCopyrightTemplates(count: Int): List<String> {
        val baseLines = listOf(
            "This notice is submitted to report unauthorized use of original creative material.",
            "The referenced material reproduces original work without permission or license.",
            "All rights, title, and interest in the original work belong to the rightful owner.",
            "Unauthorized reproduction and distribution infringe applicable copyright protections.",
            "The reported content mirrors expressive elements from the protected original work.",
            "No authorization has been granted to copy, repost, adapt, or distribute this content.",
            "The duplication is not covered by any license, consent, or permitted exception.",
            "Side-by-side comparison shows substantial similarity across key creative elements.",
            "Direct copying of visual, textual, or media components is present at the reported URL.",
            "The original creation predates the unauthorized upload or publication shown here.",
            "Continued availability of the infringing material harms the exclusive rights holder.",
            "This submission is made in good faith to address unauthorized copyright usage.",
            "The information provided in this copyright notice is accurate to the best of knowledge.",
            "Please review the reported location and take appropriate action under policy.",
            "Original authorship and ownership of the underlying work remain intact.",
            "Unlicensed republication undermines authentic creator attribution and rights.",
            "The reported post uses protected material without prior written approval.",
            "Clear correspondence exists between the protected work and the reported item.",
            "Prompt review is requested to address the unauthorized reproduction of original work.",
            "Standard copyright protection applies automatically upon creation and fixation."
        )
        return (1..count).map { idx ->
            val sb = StringBuilder()
            for (lineNum in 1..55) {
                val base = baseLines[(idx + lineNum) % baseLines.size]
                sb.append("$lineNum. $base\n")
            }
            sb.toString().trimEnd()
        }
    }

    private fun decodeSquareBitmap(uri: Uri, size: Int): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { stream ->
                val raw = BitmapFactory.decodeStream(stream) ?: return null
                val dim = minOf(raw.width, raw.height)
                val x = (raw.width - dim) / 2
                val y = (raw.height - dim) / 2
                val square = Bitmap.createBitmap(raw, x, y, dim, dim)
                val scaled = Bitmap.createScaledBitmap(square, size, size, true)
                if (square != raw) square.recycle()
                raw.recycle()
                scaled
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun glassCard(fillHex: String, strokeHex: String, radius: Float): Drawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = radius
            setStroke(2, Color.parseColor(strokeHex))
        }
    }

    private fun pillButton(fillHex: String, radius: Float): Drawable {
        return GradientDrawable().apply {
            setColor(Color.parseColor(fillHex))
            cornerRadius = radius
        }
    }

    private fun circleGlass(fillHex: String, strokeHex: String): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(Color.parseColor(fillHex))
            setStroke(2, Color.parseColor(strokeHex))
        }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
        }
        
