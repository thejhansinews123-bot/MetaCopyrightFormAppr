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
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Outline
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.webkit.WebChromeClient
import android.webkit.WebSettings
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

    private enum class ScreenMode {
        AUTH_LOGIN,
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
        EDIT_PROFILE
    }

    private data class ChatMessage(
        val id: String,
        val sender: String,
        val text: String,
        val isImageSs: Boolean = false,
        val isQr: Boolean = false
    )

    private data class ChatThread(
        val id: String,
        var title: String,
        var folder: String,
        val isDirectUser: Boolean = false,
        val peerUsername: String = "",
        val isMmDeal: Boolean = false,
        var dealStep: Int = 0, // 0=none, 1=awaiting_2_usernames, 2=awaiting_amount, 3=awaiting_ss, 4=active_deal
        var dealAmount: String = "",
        var dealLink: String = "",
        val messages: MutableList<ChatMessage> = mutableListOf()
    )

    private data class MonitorTask(
        val id: String,
        val targetUsername: String,
        val actionType: String, // "BAN" or "UNBAN"
        var status: String,     // "PENDING" or "COMPLETED"
        var timeTaken: String,
        val operatorUsername: String
    )

    private data class UserPerfStat(
        val username: String,
        val displayName: String,
        val dealsCount: Int,
        val bansCount: Int,
        val unbansCount: Int,
        val isVerified: Boolean = true
    ) {
        val totalScore: Int get() = (dealsCount * 100) + (bansCount * 150) + (unbansCount * 150)
    }

    private val prefs: SharedPreferences by lazy {
        getSharedPreferences("metacopyright_glass_prefs", Context.MODE_PRIVATE)
    }

    private lateinit var rootContainer: FrameLayout
    private lateinit var wallpaperLayer: ImageView
    private lateinit var contentLayer: FrameLayout
    private lateinit var dockLayer: FrameLayout

    private var currentMode: ScreenMode = ScreenMode.AUTH_LOGIN
    private var activeProfileKey: String = "self"
    private var activeFolder: String = "All"
    private var activeChatId: String = "dm_alex"
    private var searchQuery: String = ""
    private var leaderboardCategory: String = "ALL" // "ALL", "BANS", "UNBANS", "DEALS"
    private var hasLoggedIntoProton: Boolean = false
    private var pendingDealIdForSs: String? = null

    private var adminAlertCounter: Int = 0
    private val adminAlerts = mutableListOf<String>()
    private val userNotifications = mutableListOf<String>()

    private val publicUsers = listOf(
        Triple("meta_king", "Meta King", "Copyright & Account Ops"),
        Triple("shadowpro", "Shadow Pro", "Escrow & Middleman"),
        Triple("anime_soul", "Anime Soul", "Visual Asset Creator"),
        Triple("royal_creator", "Royal Creator", "Brand Protection"),
        Triple("alex_creator", "Alex Vance", "Media & Rights")
    )

    private val chatThreads = mutableListOf<ChatThread>()
    private val monitorTasks = mutableListOf<MonitorTask>()
    private val copyrightTexts: List<String> by lazy { buildCopyrightTexts(36) }

    private val REQ_PICK_PFP = 201
    private val REQ_PICK_STORY = 202
    private val REQ_PICK_SS = 203

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#0A0D14"))
        }

        wallpaperLayer = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        contentLayer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        dockLayer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        rootContainer.addView(wallpaperLayer)
        rootContainer.addView(contentLayer)
        rootContainer.addView(dockLayer)
        setContentView(rootContainer)

        hasLoggedIntoProton = prefs.getBoolean("proton_logged_in", false)
        seedData()

        val email = prefs.getString("login_email", "").orEmpty()
        val passOk = prefs.getBoolean("login_pass_valid", false)
        val uname = prefs.getString("username", "").orEmpty()
        val dname = prefs.getString("display_name", "").orEmpty()

        currentMode = when {
            !isValidRealEmail(email) || !passOk -> ScreenMode.AUTH_LOGIN
            uname.length !in 5..20 -> ScreenMode.SETUP_USERNAME
            dname.length !in 1..20 -> ScreenMode.SETUP_NAME
            else -> ScreenMode.HOME
        }

        renderCurrentMode()
    }

    private fun seedData() {
        if (monitorTasks.isEmpty()) {
            monitorTasks.addAll(
                listOf(
                    MonitorTask("mon_1", "ghost_clone_01", "BAN", "COMPLETED", "38m", "meta_king"),
                    MonitorTask("mon_2", "creator_acc_09", "UNBAN", "COMPLETED", "1h 12m", "shadowpro"),
                    MonitorTask("mon_3", "fake_brand_04", "BAN", "PENDING", "Pending", "anime_soul")
                )
            )
        }

        if (chatThreads.isEmpty()) {
            val raw = prefs.getString("chats_state_json", null)
            if (!raw.isNullOrBlank()) {
                try {
                    val arr = JSONArray(raw)
                    for (i in 0 until arr.length()) {
                        val obj = arr.getJSONObject(i)
                        val mList = mutableListOf<ChatMessage>()
                        val mArr = obj.optJSONArray("messages") ?: JSONArray()
                        for (j in 0 until mArr.length()) {
                            val mObj = mArr.getJSONObject(j)
                            mList.add(
                                ChatMessage(
                                    id = mObj.optString("id", "m_$j"),
                                    sender = mObj.optString("sender", "user"),
                                    text = mObj.optString("text", ""),
                                    isImageSs = mObj.optBoolean("isSs", false),
                                    isQr = mObj.optBoolean("isQr", false)
                                )
                            )
                        }
                        chatThreads.add(
                            ChatThread(
                                id = obj.optString("id", "t_$i"),
                                title = obj.optString("title", "Chat"),
                                folder = obj.optString("folder", "Personal"),
                                isDirectUser = obj.optBoolean("isDirect", false),
                                peerUsername = obj.optString("peer", ""),
                                isMmDeal = obj.optBoolean("isMm", false),
                                dealStep = obj.optInt("step", 0),
                                dealAmount = obj.optString("amt", ""),
                                dealLink = obj.optString("link", ""),
                                messages = mList
                            )
                        )
                    }
                } catch (_: Exception) {
                }
            }

            if (chatThreads.isEmpty()) {
                chatThreads.addAll(
                    listOf(
                        ChatThread(
                            id = "dm_shadowpro",
                            title = "Shadow Pro (@shadowpro)",
                            folder = "Personal",
                            isDirectUser = true,
                            peerUsername = "shadowpro",
                            messages = mutableListOf(
                                ChatMessage("1", "shadowpro", "Ready when you are. Type /group here to open a middleman deal room.")
                            )
                        ),
                        ChatThread(
                            id = "dm_alex",
                            title = "Alex Vance (@alex_creator)",
                            folder = "Personal",
                            isDirectUser = true,
                            peerUsername = "alex_creator",
                            messages = mutableListOf(
                                ChatMessage("2", "alex_creator", "Hey! Let's start with /group in this chat.")
                            )
                        )
                    )
                )
            }
        }
        activeChatId = chatThreads.first().id
    }
        private fun renderCurrentMode() {
        contentLayer.removeAllViews()
        dockLayer.removeAllViews()

        when (currentMode) {
            ScreenMode.AUTH_LOGIN -> renderLoginScreen()
            ScreenMode.SETUP_USERNAME -> renderUsernameSetupScreen()
            ScreenMode.SETUP_NAME -> renderNameSetupScreen()
            ScreenMode.HOME -> {
                renderHomeScreen()
                renderBottomDock()
            }
            ScreenMode.META_HUB -> {
                renderMetaHubScreen()
                renderBottomDock()
            }
            ScreenMode.META_STRIKE_FORM -> renderMetaStrikeFormScreen()
            ScreenMode.PROTON_MAIL -> renderProtonMailScreen()
            ScreenMode.TEXT_TEMPLATES -> renderTextTemplatesScreen()
            ScreenMode.MONITORING -> {
                renderMonitoringScreen()
                renderBottomDock()
            }
            ScreenMode.LEADERBOARD -> renderLeaderboardScreen()
            ScreenMode.CHAT_LIST -> {
                renderChatListScreen()
                renderBottomDock()
            }
            ScreenMode.CHAT_THREAD -> renderChatThreadScreen()
            ScreenMode.SEARCH -> {
                renderSearchScreen()
                renderBottomDock()
            }
            ScreenMode.REELS -> {
                renderReelsScreen()
                renderBottomDock()
            }
            ScreenMode.PROFILE -> {
                renderProfileScreen()
                renderBottomDock()
            }
            ScreenMode.EDIT_PROFILE -> renderEditProfileScreen()
        }
    }

    private fun renderLoginScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(20), dp(40), dp(20), dp(28))
            }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#CC111622", "#44FFFFFF", 28f)
            setPadding(dp(22), dp(26), dp(22), dp(26))
        }

        card.addView(TextView(this).apply {
            text = "Sign In"
            textSize = 26f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(TextView(this).apply {
            text = "Use a real email address and password to continue"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(6), 0, dp(18))
        })

        val emailInput = EditText(this).apply {
            hint = "Email address (e.g. name@domain.com)"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(prefs.getString("login_email", "").orEmpty())
            styleGlassInput(this)
        }
        val passInput = EditText(this).apply {
            hint = "Password (min 6 chars, letter + number)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val errorTv = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#FCA5A5"))
            visibility = View.GONE
            setPadding(dp(4), dp(10), dp(4), 0)
        }

        val loginBtn = Button(this).apply {
            text = "Continue"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#2563EB", 28f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { topMargin = dp(18) }
            setOnClickListener {
                val email = emailInput.text.toString().trim()
                val pass = passInput.text.toString()
                val validationMsg = validateCredentials(email, pass)
                if (validationMsg != null) {
                    errorTv.text = validationMsg
                    errorTv.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                errorTv.visibility = View.GONE
                prefs.edit()
                    .putString("login_email", email)
                    .putBoolean("login_pass_valid", true)
                    .apply()

                val existingUname = prefs.getString("username", "").orEmpty()
                val existingName = prefs.getString("display_name", "").orEmpty()
                currentMode = when {
                    existingUname.length !in 5..20 -> ScreenMode.SETUP_USERNAME
                    existingName.length !in 1..20 -> ScreenMode.SETUP_NAME
                    else -> ScreenMode.HOME
                }
                renderCurrentMode()
            }
        }

        card.addView(emailInput)
        card.addView(passInput)
        card.addView(errorTv)
        card.addView(loginBtn)
        scroll.addView(card)
        contentLayer.addView(scroll)
    }

    private fun renderUsernameSetupScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val wrap = FrameLayout(this).apply {
            layoutParams = matchParams().apply { setMargins(dp(20), dp(48), dp(20), dp(32)) }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPanel("#CC111622", "#44FFFFFF", 28f)
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }

        card.addView(TextView(this).apply {
            text = "Choose Username"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(TextView(this).apply {
            text = "Minimum 5 characters, maximum 20 characters (letters, numbers, underscore)"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(6), 0, dp(16))
        })

        val unameInput = EditText(this).apply {
            hint = "Enter username (5–20 chars)"
            inputType = InputType.TYPE_CLASS_TEXT
            setText(prefs.getString("username", "").orEmpty())
            styleGlassInput(this)
        }
        val errTv = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#FCA5A5"))
            visibility = View.GONE
            setPadding(dp(4), dp(8), dp(4), 0)
        }
        val equipBtn = Button(this).apply {
            text = "Equip Username"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#16A34A", 28f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { topMargin = dp(18) }
            setOnClickListener {
                val clean = unameInput.text.toString().trim().lowercase()
                if (clean.length !in 5..20 || !clean.matches(Regex("^[a-z0-9_]{5,20}$"))) {
                    errTv.text = "Username must be 5–20 characters (a-z, 0-9, _). Below 5 is not allowed."
                    errTv.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                errTv.visibility = View.GONE
                prefs.edit().putString("username", clean).apply()
                currentMode = if (prefs.getString("display_name", "").orEmpty().length !in 1..20) {
                    ScreenMode.SETUP_NAME
                } else {
                    ScreenMode.HOME
                }
                renderCurrentMode()
            }
        }

        card.addView(unameInput)
        card.addView(errTv)
        card.addView(equipBtn)
        wrap.addView(card)
        contentLayer.addView(wrap)
    }

    private fun renderNameSetupScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val wrap = FrameLayout(this).apply {
            layoutParams = matchParams().apply { setMargins(dp(20), dp(48), dp(20), dp(32)) }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPanel("#CC111622", "#44FFFFFF", 28f)
            setPadding(dp(22), dp(28), dp(22), dp(28))
        }

        card.addView(TextView(this).apply {
            text = "Set Display Name"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(TextView(this).apply {
            text = "Minimum 1 character, maximum 20 characters"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(6), 0, dp(16))
        })

        val nameInput = EditText(this).apply {
            hint = "Enter your name (1–20 chars)"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
            setText(prefs.getString("display_name", "").orEmpty())
            styleGlassInput(this)
        }
        val errTv = TextView(this).apply {
            textSize = 12f
            setTextColor(Color.parseColor("#FCA5A5"))
            visibility = View.GONE
            setPadding(dp(4), dp(8), dp(4), 0)
        }
        val saveBtn = Button(this).apply {
            text = "Save & Enter App"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#2563EB", 28f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(50)
            ).apply { topMargin = dp(18) }
            setOnClickListener {
                val nm = nameInput.text.toString().trim()
                if (nm.length !in 1..20) {
                    errTv.text = "Name must be between 1 and 20 characters."
                    errTv.visibility = View.VISIBLE
                    return@setOnClickListener
                }
                errTv.visibility = View.GONE
                prefs.edit().putString("display_name", nm).apply()
                currentMode = ScreenMode.HOME
                renderCurrentMode()
            }
        }

        card.addView(nameInput)
        card.addView(errTv)
        card.addView(saveBtn)
        wrap.addView(card)
        contentLayer.addView(wrap)
    }

    private fun renderHomeScreen() {
        applyWallpaper("bg_home_silk", "#F8FAFC", "#E2E8F0", showCross = true)

        val root = FrameLayout(this).apply { layoutParams = matchParams() }

        // Top Bar: + button (left), "Metacopyright" non-clickable label (center), Trophy leaderboard icon (right)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        topBar.addView(circleGlassBtn("+", "#D9FFFFFF", "#55FFFFFF", Color.parseColor("#0F172A"), dp(44)) {
            showPlusActionSheet()
        })

        topBar.addView(TextView(this).apply {
            text = "Metacopyright"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            // Intentionally non-clickable label as required
        })

        topBar.addView(circleGlassBtn("🏆", "#D9FFFFFF", "#55FFFFFF", Color.parseColor("#0F172A"), dp(44)) {
            currentMode = ScreenMode.LEADERBOARD
            renderCurrentMode()
        })

        root.addView(topBar)

        // Middle Apple + Metacopyright pill trigger -> opens Blue Sword MetaCopyright hub
        val centerTrigger = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(22), dp(12), dp(26), dp(12))
            background = glassPanel("#EBF1F5F9", "#88FFFFFF", 30f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            ).apply { bottomMargin = dp(112) }
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderCurrentMode()
            }
        }
        centerTrigger.addView(TextView(this).apply {
            text = ""
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = pillDrawable("#090C12", 14f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(12) }
        })
        centerTrigger.addView(TextView(this).apply {
            text = "Metacopyright"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        root.addView(centerTrigger)
        contentLayer.addView(root)
    }
        private fun renderMetaHubScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = true)

        val root = FrameLayout(this).apply { layoutParams = matchParams() }

        // Top badge: "Meta copyright form" (visual badge) + Back to Home option
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(28), dp(16), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        val badgeBox = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(8), dp(16), dp(8))
            background = glassPanel("#550B2545", "#4493C5FD", 22f)
        }
        badgeBox.addView(TextView(this).apply {
            text = "©"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = pillDrawable("#1D4ED8", 12f)
            layoutParams = LinearLayout.LayoutParams(dp(34), dp(34)).apply { rightMargin = dp(10) }
        })
        badgeBox.addView(TextView(this).apply {
            text = "Meta copyright form"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        topRow.addView(badgeBox)

        topRow.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })

        topRow.addView(TextView(this).apply {
            text = "Home"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = glassPanel("#550B2545", "#55BFDBFE", 20f)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderCurrentMode()
            }
        })
        root.addView(topRow)

        // Middle Apple + "Meta Copyright Strike >" button
        val strikeBtn = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(18), dp(14), dp(20), dp(14))
            background = glassPanel("#990F294A", "#887DD3FC", 28f)
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                leftMargin = dp(22)
                rightMargin = dp(22)
                bottomMargin = dp(215)
            }
            setOnClickListener {
                currentMode = ScreenMode.META_STRIKE_FORM
                renderCurrentMode()
            }
        }
        strikeBtn.addView(TextView(this).apply {
            text = ""
            textSize = 24f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = pillDrawable("#070B12", 12f)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(14) }
        })
        strikeBtn.addView(TextView(this).apply {
            text = "Meta Copyright Strike"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        strikeBtn.addView(TextView(this).apply {
            text = "›"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#BAE6FD"))
        })
        root.addView(strikeBtn)

        // 4 Bottom Glass Tiles: Monitoring, Email, Proxy, Text Generator
        val tilesRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                leftMargin = dp(14)
                rightMargin = dp(14)
                bottomMargin = dp(112)
            }
        }

        fun addHubTile(iconText: String, label: String, onTap: () -> Unit) {
            val tile = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = glassPanel("#770D2340", "#667DD3FC", 22f)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                    leftMargin = dp(4)
                    rightMargin = dp(4)
                }
                setOnClickListener { onTap() }
            }
            tile.addView(TextView(this).apply {
                text = iconText
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
            })
            tile.addView(TextView(this).apply {
                text = label
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                maxLines = 1
                setPadding(0, dp(4), 0, 0)
            })
            tilesRow.addView(tile)
        }

        addHubTile("📊", "Monitoring") {
            currentMode = ScreenMode.MONITORING
            renderCurrentMode()
        }
        addHubTile("✉", "Email") {
            currentMode = ScreenMode.PROTON_MAIL
            renderCurrentMode()
        }
        addHubTile("☰", "Proxy") {
            Toast.makeText(this, "Proxy routing active (Shield Mode)", Toast.LENGTH_SHORT).show()
        }
        addHubTile("📄", "Text Generator") {
            currentMode = ScreenMode.TEXT_TEMPLATES
            renderCurrentMode()
        }

        root.addView(tilesRow)
        contentLayer.addView(root)
    }

    private fun renderMetaStrikeFormScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(16), dp(28), dp(16), dp(24))
            }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#D90B192C", "#6693C5FD", 26f)
            setPadding(dp(18), dp(20), dp(18), dp(24))
        }

        val topNav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topNav.addView(TextView(this).apply {
            text = "‹ Back"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7DD3FC"))
            setPadding(0, dp(6), dp(14), dp(6))
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderCurrentMode()
            }
        })
        topNav.addView(TextView(this).apply {
            text = "Meta Copyright Strike Form"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(topNav)

        val complainantInput = EditText(this).apply {
            hint = "Rights holder / complainant name"
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val contactEmailInput = EditText(this).apply {
            hint = "Contact email (e.g. rights@domain.com)"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val targetUrlInput = EditText(this).apply {
            hint = "Infringing profile or content URL"
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val descInput = EditText(this).apply {
            hint = "Describe original work & infringement details"
            minLines = 4
            gravity = Gravity.TOP or Gravity.START
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val submitBtn = Button(this).apply {
            text = "Prepare Strike Submission"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#2563EB", 24f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(16) }
            setOnClickListener {
                val cName = complainantInput.text.toString().trim()
                val cEmail = contactEmailInput.text.toString().trim()
                val url = targetUrlInput.text.toString().trim()
                val desc = descInput.text.toString().trim()
                if (cName.isEmpty() || !isValidRealEmail(cEmail) || url.isEmpty() || desc.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Fill all fields with a valid email", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val summary = "Complainant: $cName\nEmail: $cEmail\nTarget: $url\nDetails:\n$desc"
                copyToClipboard("Copyright Strike Form", summary)
                Toast.makeText(this@MainActivity, "Form details copied. Opening Proton Mail...", Toast.LENGTH_SHORT).show()
                currentMode = ScreenMode.PROTON_MAIL
                renderCurrentMode()
            }
        }

        card.addView(complainantInput)
        card.addView(contactEmailInput)
        card.addView(targetUrlInput)
        card.addView(descInput)
        card.addView(submitBtn)

        // When inside MetaCopyright flow, show "Switch to Proton Mail" ONLY if user has logged into Proton Mail
        if (hasLoggedIntoProton) {
            card.addView(Button(this).apply {
                text = "Switch to Proton Mail"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable("#0284C7", 24f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(46)
                ).apply { topMargin = dp(10) }
                setOnClickListener {
                    currentMode = ScreenMode.PROTON_MAIL
                    renderCurrentMode()
                }
            })
        }

        scroll.addView(card)
        contentLayer.addView(scroll)
    }

    private fun renderProtonMailScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
        }

        // Inside Proton Mail: ONLY "Switch to Home Page" option (no "Switch to MetaCopyright" option here)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(14), dp(26), dp(14), dp(10))
            setBackgroundColor(Color.parseColor("#E6091526"))
        }

        topBar.addView(TextView(this).apply {
            text = "Switch to Home Page"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = pillDrawable("#2563EB", 20f)
            setOnClickListener {
                currentMode = ScreenMode.HOME
                renderCurrentMode()
            }
        })

        topBar.addView(View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, 1, 1f)
        })

        topBar.addView(TextView(this).apply {
            text = if (hasLoggedIntoProton) "Session Active" else "Mark Logged In"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#BAE6FD"))
            setPadding(dp(10), dp(6), dp(10), dp(6))
            setOnClickListener {
                hasLoggedIntoProton = true
                prefs.edit().putBoolean("proton_logged_in", true).apply()
                Toast.makeText(this@MainActivity, "Proton Mail session saved", Toast.LENGTH_SHORT).show()
                renderCurrentMode()
            }
        })

        root.addView(topBar)

        val webView = WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.cacheMode = WebSettings.LOAD_DEFAULT
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (url != null && url.contains("mail.proton.me", ignoreCase = true)) {
                        hasLoggedIntoProton = true
                        prefs.edit().putBoolean("proton_logged_in", true).apply()
                    }
                }
            }
            loadUrl("https://account.proton.me/login")
        }

        root.addView(webView)
        contentLayer.addView(root)
    }
        private fun renderTextTemplatesScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
            setPadding(dp(16), dp(28), dp(16), dp(24))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(TextView(this).apply {
            text = "‹ Back"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7DD3FC"))
            setPadding(0, dp(6), dp(14), dp(6))
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderCurrentMode()
            }
        })
        header.addView(TextView(this).apply {
            text = "Copyright Templates (${copyrightTexts.size})"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        root.addView(header)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(12) }
        }
        val listBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        copyrightTexts.forEachIndexed { idx, tpl ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel("#CC0B1A2E", "#5593C5FD", 22f)
                setPadding(dp(16), dp(16), dp(16), dp(16))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(14) }
            }

            val topRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            topRow.addView(TextView(this).apply {
                text = "Copyright Notice #${idx + 1} (${tpl.lines().size} lines)"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            topRow.addView(TextView(this).apply {
                text = "Copy"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(dp(16), dp(8), dp(16), dp(8))
                background = pillDrawable("#2563EB", 18f)
                setOnClickListener {
                    copyToClipboard("Copyright Template #${idx + 1}", tpl)
                    Toast.makeText(this@MainActivity, "Copied Template #${idx + 1}", Toast.LENGTH_SHORT).show()
                }
            })
            card.addView(topRow)

            card.addView(TextView(this).apply {
                text = tpl
                textSize = 11f
                setTextColor(Color.parseColor("#E2E8F0"))
                setPadding(0, dp(10), 0, 0)
            })

            listBox.addView(card)
        }

        scroll.addView(listBox)
        root.addView(scroll)
        contentLayer.addView(root)
    }

    private fun renderMonitoringScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
            setPadding(dp(16), dp(28), dp(16), dp(104))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "Monitoring"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "Leaderboard 🏆"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = pillDrawable("#2563EB", 20f)
            setOnClickListener {
                currentMode = ScreenMode.LEADERBOARD
                renderCurrentMode()
            }
        })
        root.addView(topBar)

        // Add new Ban / Unban monitoring task
        val addCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#CC0B1A2E", "#5593C5FD", 22f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val targetInput = EditText(this).apply {
            hint = "Target account username"
            styleGlassInput(this)
        }
        val timeInput = EditText(this).apply {
            hint = "Time taken on completion (e.g. 45m)"
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val actionBtns = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        actionBtns.addView(Button(this).apply {
            text = "Queue Ban"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#DC2626", 20f)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) }
            setOnClickListener {
                val u = targetInput.text.toString().trim().removePrefix("@")
                if (u.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Enter target username", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val t = timeInput.text.toString().trim().ifEmpty { "Pending" }
                monitorTasks.add(0, MonitorTask("mon_${System.currentTimeMillis()}", u, "BAN", "PENDING", t, activeUsername()))
                renderCurrentMode()
            }
        })
        actionBtns.addView(Button(this).apply {
            text = "Queue Unban"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#16A34A", 20f)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(6) }
            setOnClickListener {
                val u = targetInput.text.toString().trim().removePrefix("@")
                if (u.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Enter target username", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val t = timeInput.text.toString().trim().ifEmpty { "Pending" }
                monitorTasks.add(0, MonitorTask("mon_${System.currentTimeMillis()}", u, "UNBAN", "PENDING", t, activeUsername()))
                renderCurrentMode()
            }
        })
        addCard.addView(targetInput)
        addCard.addView(timeInput)
        addCard.addView(actionBtns)
        root.addView(addCard)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(12) }
        }
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Note: Pending items NEVER go to Leaderboard; only COMPLETED items push to Leaderboard
        monitorTasks.forEach { task ->
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel("#CC0B1A2E", "#5593C5FD", 20f)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            rowCard.addView(TextView(this).apply {
                text = "${task.actionType} • @${task.targetUsername} [${task.status}]"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            rowCard.addView(TextView(this).apply {
                text = "By @${task.operatorUsername} • Time taken: ${task.timeTaken}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, dp(4), 0, dp(8))
            })
            if (task.status != "COMPLETED") {
                rowCard.addView(Button(this).apply {
                    text = "Mark Completed & Push to Leaderboard"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    background = pillDrawable("#2563EB", 18f)
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(40))
                    setOnClickListener {
                        task.status = "COMPLETED"
                        if (task.timeTaken == "Pending" || task.timeTaken.isBlank()) {
                            task.timeTaken = "35m"
                        }
                        val statusLine = if (task.actionType.equals("UNBAN", true)) {
                            "account has been unbanned"
                        } else {
                            "account has been banned"
                        }
                        val alertText = "$statusLine\nUsername: @${task.targetUsername}\nTime taken: ${task.timeTaken}"
                        userNotifications.add(0, alertText)
                        pushAdminAlert("Monitoring Completed:\n$alertText")
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Completion Notification")
                            .setMessage(alertText)
                            .setPositiveButton("OK", null)
                            .show()
                        renderCurrentMode()
                    }
                })
            }
            listCol.addView(rowCard)
        }

        scroll.addView(listCol)
        root.addView(scroll)
        contentLayer.addView(root)
    }

    private fun renderLeaderboardScreen() {
        applyWallpaper("bg_leaderboard_sky", "#CBD5E1", "#64748B", showCross = false)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
            setPadding(dp(16), dp(28), dp(16), dp(24))
        }

        // Top bar: Back '<', 'Profiles', and 'Filter' pill
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(circleGlassBtn("‹", "#B8FFFFFF", "#66FFFFFF", Color.parseColor("#0F172A"), dp(42)) {
            currentMode = ScreenMode.HOME
            renderCurrentMode()
        })
        topBar.addView(TextView(this).apply {
            text = "Profiles"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "Filter ($leaderboardCategory)"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(9), dp(14), dp(9))
            background = glassPanel("#77FFFFFF", "#99FFFFFF", 22f)
            setOnClickListener {
                val options = arrayOf("ALL", "BANS", "UNBANS", "DEALS")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Filter Leaderboard Category")
                    .setItems(options) { _, which ->
                        leaderboardCategory = options[which]
                        renderCurrentMode()
                    }
                    .show()
            }
        })
        root.addView(topBar)

        val statsMap = linkedMapOf<String, UserPerfStat>()
        publicUsers.forEach { (u, d, _) ->
            statsMap[u] = UserPerfStat(u, d, dealsCount = 3, bansCount = 4, unbansCount = 2)
        }
        val selfU = activeUsername()
        val selfD = activeDisplayName()
        val completedDealsCount = chatThreads.count { it.isMmDeal && it.dealStep >= 4 }
        statsMap[selfU] = UserPerfStat(
            username = selfU,
            displayName = selfD,
            dealsCount = 2 + completedDealsCount,
            bansCount = 0,
            unbansCount = 0
        )

        // Feed ONLY COMPLETED bans and unbans from Monitoring
        monitorTasks.filter { it.status == "COMPLETED" }.forEach { doneTask ->
            val key = doneTask.operatorUsername
            val cur = statsMap[key] ?: UserPerfStat(key, key, dealsCount = 0, bansCount = 0, unbansCount = 0)
            val addBan = if (doneTask.actionType.equals("BAN", true)) 1 else 0
            val addUnban = if (doneTask.actionType.equals("UNBAN", true)) 1 else 0
            statsMap[key] = cur.copy(
                bansCount = cur.bansCount + addBan,
                unbansCount = cur.unbansCount + addUnban
            )
        }

        val ranked = when (leaderboardCategory) {
            "BANS" -> statsMap.values.sortedByDescending { it.bansCount }
            "UNBANS" -> statsMap.values.sortedByDescending { it.unbansCount }
            "DEALS" -> statsMap.values.sortedByDescending { it.dealsCount }
            else -> statsMap.values.sortedByDescending { it.totalScore }
        }

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(16) }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        ranked.forEachIndexed { index, st ->
            val rankNum = index + 1
            val isTop = rankNum == 1
            val metricVal = when (leaderboardCategory) {
                "BANS" -> "${st.bansCount} Bans"
                "UNBANS" -> "${st.unbansCount} Unbans"
                "DEALS" -> "${st.dealsCount} Deals"
                else -> "${(st.totalScore / 100.0)}K"
            }

            val rowWrap = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }

            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = if (isTop) {
                    glassPanel("#B8DCEBFA", "#EEFFFFFF", 26f)
                } else {
                    glassPanel("#88CBD5E1", "#99FFFFFF", 24f)
                }
                setPadding(dp(12), dp(12), dp(14), dp(12))
                setOnClickListener {
                    activeProfileKey = if (st.username == activeUsername()) "self" else st.username
                    currentMode = ScreenMode.PROFILE
                    renderCurrentMode()
                }
            }

            rowCard.addView(TextView(this).apply {
                text = "$rankNum"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = glassPanel("#55FFFFFF", "#88FFFFFF", 14f)
                layoutParams = LinearLayout.LayoutParams(dp(36), dp(36)).apply { rightMargin = dp(10) }
            })

            rowCard.addView(TextView(this).apply {
                text = st.displayName.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
                gravity = Gravity.CENTER
                background = pillDrawable("#0B1324", 22f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })

            val nameCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            nameCol.addView(TextView(this).apply {
                text = "${st.displayName} ✓"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            nameCol.addView(TextView(this).apply {
                text = "@${st.username} • Deals ${st.dealsCount} • Ban ${st.bansCount} • Unban ${st.unbansCount}"
                textSize = 11f
                setTextColor(Color.parseColor("#F1F5F9"))
                maxLines = 1
            })
            rowCard.addView(nameCol)

            rowCard.addView(TextView(this).apply {
                text = "★ $metricVal"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })

            rowWrap.addView(rowCard)

            if (isTop) {
                rowWrap.addView(TextView(this).apply {
                    text = "👑"
                    textSize = 18f
                    layoutParams = FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        Gravity.TOP or Gravity.START
                    ).apply {
                        leftMargin = dp(8)
                        topMargin = dp(-6)
                    }
                })
            }

            col.addView(rowWrap)
        }

        scroll.addView(col)
        root.addView(scroll)
        contentLayer.addView(root)
    }
        private fun renderTextTemplatesScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(14), dp(26), dp(14), dp(96))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }
        topBar.addView(TextView(this).apply {
            text = "‹ Back"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7DD3FC"))
            setPadding(0, dp(6), dp(14), dp(6))
            setOnClickListener {
                currentMode = ScreenMode.META_HUB
                renderCurrentMode()
            }
        })
        topBar.addView(TextView(this).apply {
            text = "Copyright Texts (${copyrightTexts.size})"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        col.addView(topBar)

        copyrightTexts.forEachIndexed { idx, tpl ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel("#C80B192C", "#5593C5FD", 22f)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }

            val hdr = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            hdr.addView(TextView(this).apply {
                text = "Template #${idx + 1} (55 lines)"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            hdr.addView(TextView(this).apply {
                text = "Copy"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(dp(14), dp(6), dp(14), dp(6))
                background = pillDrawable("#2563EB", 18f)
                setOnClickListener {
                    copyToClipboard("Copyright Template #${idx + 1}", tpl)
                    Toast.makeText(this@MainActivity, "Template #${idx + 1} copied", Toast.LENGTH_SHORT).show()
                }
            })
            card.addView(hdr)

            card.addView(TextView(this).apply {
                text = tpl
                textSize = 11f
                setTextColor(Color.parseColor("#E2E8F0"))
                maxLines = 8
                setPadding(0, dp(8), 0, 0)
            })

            col.addView(card)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun renderMonitoringScreen() {
        applyWallpaper("bg_metacopyright_blue", "#071324", "#0E4DA4", showCross = false)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(14), dp(26), dp(14), dp(102))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }
        hdr.addView(TextView(this).apply {
            text = "Monitoring"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        hdr.addView(TextView(this).apply {
            text = "Leaderboard"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            background = pillDrawable("#2563EB", 20f)
            setOnClickListener {
                currentMode = ScreenMode.LEADERBOARD
                renderCurrentMode()
            }
        })
        col.addView(hdr)

        // Add new Ban/Unban monitoring entry
        val addCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#C80B192C", "#5593C5FD", 22f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        val targetInput = EditText(this).apply {
            hint = "Target account username"
            styleGlassInput(this)
        }
        val durationInput = EditText(this).apply {
            hint = "Time taken (e.g. 25m or 1h 05m)"
            setText("30m")
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        fun addActionBtn(label: String, type: String, colorHex: String) {
            btnRow.addView(Button(this).apply {
                text = label
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable(colorHex, 20f)
                layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply {
                    rightMargin = if (type == "BAN") dp(6) else 0
                    leftMargin = if (type == "UNBAN") dp(6) else 0
                }
                setOnClickListener {
                    val acc = targetInput.text.toString().trim().ifEmpty { "target_user_${monitorTasks.size + 1}" }
                    val dur = durationInput.text.toString().trim().ifEmpty { "20m" }
                    val actor = prefs.getString("username", "operator").orEmpty().ifEmpty { "operator" }
                    monitorTasks.add(
                        0,
                        MonitorTask(
                            id = "mon_${System.currentTimeMillis()}",
                            targetUsername = acc,
                            actionType = type,
                            status = "PENDING",
                            timeTaken = dur,
                            operatorUsername = actor
                        )
                    )
                    renderCurrentMode()
                }
            })
        }
        addActionBtn("Queue Ban", "BAN", "#DC2626")
        addActionBtn("Queue Unban", "UNBAN", "#16A34A")

        addCard.addView(targetInput)
        addCard.addView(durationInput)
        addCard.addView(btnRow)
        col.addView(addCard)

        // List monitoring tasks — ONLY COMPLETED tasks feed into Leaderboard & trigger completion alerts
        monitorTasks.forEach { item ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel("#C80B192C", "#5593C5FD", 22f)
                setPadding(dp(16), dp(14), dp(16), dp(14))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }
            card.addView(TextView(this).apply {
                text = "${item.actionType} • @${item.targetUsername}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = "Status: ${item.status} • Time taken: ${item.timeTaken} • By @${item.operatorUsername}"
                textSize = 12f
                setTextColor(if (item.status == "COMPLETED") Color.parseColor("#86EFAC") else Color.parseColor("#FDE68A"))
                setPadding(0, dp(4), 0, dp(8))
            })

            if (item.status != "COMPLETED") {
                card.addView(Button(this).apply {
                    text = "Mark ${item.actionType} Completed (Push to Leaderboard)"
                    textSize = 12f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    background = pillDrawable("#2563EB", 20f)
                    setOnClickListener {
                        item.status = "COMPLETED"
                        val msg = if (item.actionType == "UNBAN") {
                            "Account @${item.targetUsername} has been unbanned\nUsername: @${item.targetUsername}\nTime taken: ${item.timeTaken}"
                        } else {
                            "Account @${item.targetUsername} has been banned\nUsername: @${item.targetUsername}\nTime taken: ${item.timeTaken}"
                        }
                        userNotifications.add(0, msg)
                        recordAdminAlert("Monitoring ${item.actionType} Completed", msg)
                        AlertDialog.Builder(this@MainActivity)
                            .setTitle("Action Completed")
                            .setMessage(msg)
                            .setPositiveButton("OK", null)
                            .show()
                        renderCurrentMode()
                    }
                })
            }

            col.addView(card)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun renderLeaderboardScreen() {
        applyWallpaper("bg_leaderboard_sky", "#CBD5E1", "#64748B", showCross = false)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(14), dp(26), dp(14), dp(24))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(12))
        }
        topBar.addView(circleGlassBtn("‹", "#D9FFFFFF", "#66FFFFFF", Color.parseColor("#0F172A"), dp(40)) {
            currentMode = ScreenMode.HOME
            renderCurrentMode()
        })
        topBar.addView(TextView(this).apply {
            text = "Profiles"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "Filter: $leaderboardCategory"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = glassPanel("#B3FFFFFF", "#88FFFFFF", 20f)
            (this as TextView).setTextColor(Color.parseColor("#0F172A"))
            setOnClickListener {
                val cats = arrayOf("ALL", "BANS", "UNBANS", "DEALS")
                AlertDialog.Builder(this@MainActivity)
                    .setTitle("Select Category Filter")
                    .setItems(cats) { _, which ->
                        leaderboardCategory = cats[which]
                        renderCurrentMode()
                    }
                    .show()
            }
        })
        col.addView(topBar)

        val statsMap = buildLeaderboardStats()
        val sorted = when (leaderboardCategory) {
            "BANS" -> statsMap.sortedByDescending { it.bansCount }
            "UNBANS" -> statsMap.sortedByDescending { it.unbansCount }
            "DEALS" -> statsMap.sortedByDescending { it.dealsCount }
            else -> statsMap.sortedByDescending { it.totalScore }
        }

        sorted.forEachIndexed { index, entry ->
            val isTop = index == 0
            val rowCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPanel(
                    if (isTop) "#CCDBEAFE" else "#99E2E8F0",
                    if (isTop) "#FF60A5FA" else "#88FFFFFF",
                    24f
                )
                setPadding(dp(12), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }

            rowCard.addView(TextView(this).apply {
                text = "${index + 1}"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = glassPanel("#66FFFFFF", "#88FFFFFF", 14f)
                layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(10) }
            })

            rowCard.addView(TextView(this).apply {
                text = entry.displayName.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
                gravity = Gravity.CENTER
                background = pillDrawable("#0F172A", 22f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            infoCol.addView(TextView(this).apply {
                text = "${entry.displayName}  ✓"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            infoCol.addView(TextView(this).apply {
                text = "@${entry.username} • Deals: ${entry.dealsCount} | Bans: ${entry.bansCount} | Unbans: ${entry.unbansCount}"
                textSize = 11f
                setTextColor(Color.parseColor("#F1F5F9"))
            })
            rowCard.addView(infoCol)

            rowCard.addView(TextView(this).apply {
                text = "★ ${entry.totalScore}"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })

            col.addView(rowCard)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }
        private fun renderSearchScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
            setPadding(dp(16), dp(28), dp(16), dp(104))
        }

        val searchBox = EditText(this).apply {
            hint = "Search username..."
            setText(searchQuery)
            styleGlassInput(this)
        }
        val searchBtn = Button(this).apply {
            text = "Search Users"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#2563EB", 22f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                searchQuery = searchBox.text.toString().trim().removePrefix("@")
                renderCurrentMode()
            }
        }
        root.addView(searchBox)
        root.addView(searchBtn)

        val matches = publicUsers.filter { (u, d, _) ->
            searchQuery.isBlank() ||
                u.contains(searchQuery, ignoreCase = true) ||
                d.contains(searchQuery, ignoreCase = true)
        }

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(14) }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        matches.forEach { (u, d, bio) ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPanel("#CC111726", "#44FFFFFF", 22f)
                setPadding(dp(14), dp(14), dp(14), dp(14))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setOnClickListener {
                    activeProfileKey = u
                    currentMode = ScreenMode.PROFILE
                    renderCurrentMode()
                }
            }
            card.addView(TextView(this).apply {
                text = d.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = pillDrawable("#1D4ED8", 22f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })
            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(TextView(this).apply {
                text = "@$u • $d"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            info.addView(TextView(this).apply {
                text = bio
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            card.addView(info)
            col.addView(card)
        }

        scroll.addView(col)
        root.addView(scroll)
        contentLayer.addView(root)
    }

    private fun renderReelsScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = false)

        val wrap = FrameLayout(this).apply {
            layoutParams = matchParams().apply { setMargins(dp(18), dp(36), dp(18), dp(108)) }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = glassPanel("#AA101624", "#55FFFFFF", 28f)
            setPadding(dp(24), dp(32), dp(24), dp(32))
        }
        card.addView(TextView(this).apply {
            text = "▶ Reels Feed"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(TextView(this).apply {
            text = "Swipe & explore creator highlights"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            setPadding(0, dp(8), 0, 0)
        })
        wrap.addView(card)
        contentLayer.addView(wrap)
    }

    private fun renderProfileScreen() {
        val isSelf = activeProfileKey == "self" || activeProfileKey == activeUsername()
        val peerInfo = publicUsers.find { it.first == activeProfileKey }

        val uname = if (isSelf) activeUsername() else (peerInfo?.first ?: activeProfileKey)
        val dname = if (isSelf) activeDisplayName() else (peerInfo?.second ?: activeProfileKey)
        val bio = if (isSelf) activeBio() else (peerInfo?.third ?: "Creator & Community Member")

        // Liquid pink-silver glass wallpaper as in profile screenshot
        applyWallpaper("bg_profile_liquid", "#F9E2EC", "#D8E2F3", showCross = false)

        val root = FrameLayout(this).apply { layoutParams = matchParams() }
        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply { setMargins(dp(16), dp(24), dp(16), dp(104)) }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Top row: '+' button (left), username (center), Trophy icon (right)
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(circleGlassBtn("+", "#99FFFFFF", "#CCFFFFFF", Color.parseColor("#0F172A"), dp(42)) {
            if (isSelf) {
                currentMode = ScreenMode.EDIT_PROFILE
                renderCurrentMode()
            } else {
                showPlusActionSheet()
            }
        })
        topRow.addView(TextView(this).apply {
            text = uname
            textSize = 19f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topRow.addView(circleGlassBtn("🏆", "#99FFFFFF", "#CCFFFFFF", Color.parseColor("#0F172A"), dp(42)) {
            currentMode = ScreenMode.LEADERBOARD
            renderCurrentMode()
        })
        col.addView(topRow)

        // Avatar + Display Name + 3 stats (Stories, Like, Deals)
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }

        val avatarView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(86), dp(86)).apply { rightMargin = dp(14) }
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = pillDrawable("#FFFFFF", 43f)
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            val customBmp = if (isSelf) loadSavedBitmap("pfp_self.png") else null
            if (customBmp != null) {
                setImageBitmap(customBmp)
            } else {
                setImageBitmap(createMonogramBitmap(dname, "#111827", "#F472B6"))
            }
            if (isSelf) {
                setOnClickListener { openImagePicker(REQ_PICK_PFP) }
            }
        }
        headerRow.addView(avatarView)

        val statsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        statsCol.addView(TextView(this).apply {
            text = dname
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        val likesCount = prefs.getInt("likes_$uname", 34)
        val dealsCount = prefs.getInt("deals_$uname", 3)
        val storiesCount = prefs.getInt("stories_$uname", 0)

        val numbersRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        fun addStatBlock(num: Int, label: String) {
            val sb = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            sb.addView(TextView(this).apply {
                text = "$num"
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
            sb.addView(TextView(this).apply {
                text = label
                textSize = 12f
                setTextColor(Color.parseColor("#1E293B"))
            })
            numbersRow.addView(sb)
        }
        addStatBlock(storiesCount, "Stories")
        addStatBlock(likesCount, "Like")
        addStatBlock(dealsCount, "Deals")
        statsCol.addView(numbersRow)
        headerRow.addView(statsCol)
        col.addView(headerRow)

        col.addView(TextView(this).apply {
            text = bio
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD_ITALIC
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(2), dp(12), dp(2), dp(12))
        })

        // SELF profile shows Edit Profile / Edit PFP / Username / Name / Bio controls;
        // OTHER user profile hides all edit controls and shows Like + Stories/Gifts/Deals/Likes viewer
        if (isSelf) {
            col.addView(Button(this).apply {
                text = "Edit Profile (Username, PFP, Name, Bio)"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable("#2563EB", 24f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(46))
                setOnClickListener {
                    currentMode = ScreenMode.EDIT_PROFILE
                    renderCurrentMode()
                }
            })
        } else {
            col.addView(Button(this).apply {
                text = "Like"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable("#3B66F5", 24f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
                setOnClickListener {
                    val cur = prefs.getInt("likes_$uname", 34)
                    prefs.edit().putInt("likes_$uname", cur + 1).apply()
                    Toast.makeText(this@MainActivity, "Liked @$uname", Toast.LENGTH_SHORT).show()
                    renderCurrentMode()
                }
            })
        }

        // Action pills row: Stories & Gifts
        val pillsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        pillsRow.addView(TextView(this).apply {
            text = "▦  Stories"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            background = glassPanel("#99FCE7F3", "#CCFFFFFF", 24f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(8) }
            setOnClickListener {
                Toast.makeText(this@MainActivity, "Viewing $uname Stories", Toast.LENGTH_SHORT).show()
            }
        })
        pillsRow.addView(TextView(this).apply {
            text = "🎁  Gifts"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            background = glassPanel("#99FCE7F3", "#CCFFFFFF", 24f)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(8) }
            setOnClickListener {
                Toast.makeText(this@MainActivity, "Viewing $uname Gifts & Deals", Toast.LENGTH_SHORT).show()
            }
        })
        col.addView(pillsRow)

        // Center story camera prompt box
        val storyPrompt = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(28), dp(16), dp(24))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }
        val camCircle = TextView(this).apply {
            text = "📷"
            textSize = 30f
            gravity = Gravity.CENTER
            background = glassPanel("#66FFFFFF", "#CC0F172A", 54f)
            layoutParams = LinearLayout.LayoutParams(dp(108), dp(108))
            setOnClickListener {
                if (isSelf) openImagePicker(REQ_PICK_STORY)
                else Toast.makeText(this@MainActivity, "No stories yet from @$uname", Toast.LENGTH_SHORT).show()
            }
        }
        storyPrompt.addView(camCircle)
        storyPrompt.addView(TextView(this).apply {
            text = "No stories yet"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(0, dp(12), 0, 0)
        })
        col.addView(storyPrompt)

        scroll.addView(col)
        root.addView(scroll)
        contentLayer.addView(root)
    }

    private fun renderEditProfileScreen() {
        applyWallpaper("bg_profile_liquid", "#F9E2EC", "#D8E2F3", showCross = false)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply { setMargins(dp(16), dp(28), dp(16), dp(28)) }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#E6FFFFFF", "#AAFFFFFF", 26f)
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }

        card.addView(TextView(this).apply {
            text = "Edit Your Profile"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        val unameBox = EditText(this).apply {
            hint = "Username (5–20 chars)"
            setText(activeUsername())
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(12) }
        }
        val nameBox = EditText(this).apply {
            hint = "Name (1–20 chars)"
            setText(activeDisplayName())
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }
        val bioBox = EditText(this).apply {
            hint = "Bio"
            setText(activeBio())
            styleGlassInput(this)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(10) }
        }

        card.addView(Button(this).apply {
            text = "Change Profile Photo (PFP)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#0284C7", 22f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(44)).apply { topMargin = dp(12) }
            setOnClickListener { openImagePicker(REQ_PICK_PFP) }
        })

        card.addView(unameBox)
        card.addView(nameBox)
        card.addView(bioBox)

        card.addView(Button(this).apply {
            text = "Save Profile"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#16A34A", 24f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48)).apply { topMargin = dp(16) }
            setOnClickListener {
                val u = unameBox.text.toString().trim().lowercase()
                val n = nameBox.text.toString().trim()
                val b = bioBox.text.toString().trim()
                if (u.length !in 5..20 || !u.matches(Regex("^[a-z0-9_]{5,20}$"))) {
                    Toast.makeText(this@MainActivity, "Username must be 5–20 chars", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (n.length !in 1..20) {
                    Toast.makeText(this@MainActivity, "Name must be 1–20 chars", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("username", u)
                    .putString("display_name", n)
                    .putString("bio", b)
                    .apply()
                activeProfileKey = "self"
                currentMode = ScreenMode.PROFILE
                renderCurrentMode()
            }
        })

        card.addView(Button(this).apply {
            text = "Cancel"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            background = pillDrawable("#E2E8F0", 22f)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(42)).apply { topMargin = dp(8) }
            setOnClickListener {
                currentMode = ScreenMode.PROFILE
                renderCurrentMode()
            }
        })

        scroll.addView(card)
        contentLayer.addView(scroll)
    }
        private fun renderSearchScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(14), dp(26), dp(14), dp(100))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        val searchBox = EditText(this).apply {
            hint = "Search by username..."
            setText(searchQuery)
            styleGlassInput(this)
            setOnEditorActionListener { _, _, _ ->
                searchQuery = text.toString().trim()
                renderCurrentMode()
                true
            }
        }
        val searchRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        searchBox.layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        searchRow.addView(searchBox)
        searchRow.addView(TextView(this).apply {
            text = "Search"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            background = pillDrawable("#2563EB", 22f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { leftMargin = dp(8) }
            setOnClickListener {
                searchQuery = searchBox.text.toString().trim()
                renderCurrentMode()
            }
        })
        col.addView(searchRow)

        val matches = publicUsers.filter {
            searchQuery.isBlank() ||
                it.first.contains(searchQuery, ignoreCase = true) ||
                it.second.contains(searchQuery, ignoreCase = true)
        }

        matches.forEach { user ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPanel("#C8111622", "#44FFFFFF", 22f)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
                setOnClickListener {
                    activeProfileKey = user.first
                    currentMode = ScreenMode.PROFILE
                    renderCurrentMode()
                }
            }

            card.addView(TextView(this).apply {
                text = user.second.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = pillDrawable("#2563EB", 22f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })

            val info = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            info.addView(TextView(this).apply {
                text = user.second
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            info.addView(TextView(this).apply {
                text = "@${user.first} • ${user.third}"
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            card.addView(info)

            card.addView(TextView(this).apply {
                text = "View"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#93C5FD"))
            })

            col.addView(card)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun renderReelsScreen() {
        applyWallpaper("bg_dark_obsidian", "#090C12", "#141B29", showCross = true)

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(16), dp(30), dp(16), dp(100))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        col.addView(TextView(this).apply {
            text = "Reels & Highlights"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })

        val sampleClips = listOf(
            "Copyright Protection Flow #01" to "Automated rights verification & strike prep",
            "Middleman Escrow Walkthrough #02" to "/group room setup, QR payment & /Realise release",
            "Monitoring & Leaderboard #03" to "Completed ban & unban tracking"
        )
        sampleClips.forEach { (title, sub) ->
            col.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPanel("#C8111622", "#44FFFFFF", 24f)
                setPadding(dp(18), dp(22), dp(18), dp(22))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                addView(TextView(this@MainActivity).apply {
                    text = "▶  $title"
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                })
                addView(TextView(this@MainActivity).apply {
                    text = sub
                    textSize = 13f
                    setTextColor(Color.parseColor("#CBD5E1"))
                    setPadding(0, dp(6), 0, 0)
                })
            })
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun renderProfileScreen() {
        applyWallpaper("bg_profile_liquid", "#F8C8DC", "#E2E8F0", showCross = false)

        val selfUsername = prefs.getString("username", "uyrerare").orEmpty().ifEmpty { "uyrerare" }
        val selfName = prefs.getString("display_name", "आयु !!").orEmpty().ifEmpty { "आयु !!" }
        val selfBio = prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty()

        val isSelfProfile = activeProfileKey == "self" || activeProfileKey.equals(selfUsername, ignoreCase = true)
        val otherUser = publicUsers.find { it.first.equals(activeProfileKey, ignoreCase = true) }

        val shownUsername = if (isSelfProfile) selfUsername else (otherUser?.first ?: activeProfileKey)
        val shownName = if (isSelfProfile) selfName else (otherUser?.second ?: shownUsername)
        val shownBio = if (isSelfProfile) selfBio else (otherUser?.third ?: "Verified community member")

        val likeKey = "likes_count_$shownUsername"
        var likeCount = prefs.getInt(likeKey, if (isSelfProfile) 34 else 18)
        val storiesCount = if (isSelfProfile) prefs.getInt("stories_count", 0) else 2
        val dealsCount = monitorTasks.count { it.operatorUsername.equals(shownUsername, true) && it.status == "COMPLETED" } + 3

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(14), dp(24), dp(14), dp(100))
            }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        // Top bar: + (left), username (center), Trophy (right)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(2), dp(4), dp(2), dp(14))
        }
        topBar.addView(circleGlassBtn("+", "#C8FFFFFF", "#99FFFFFF", Color.parseColor("#0F172A"), dp(42)) {
            if (isSelfProfile) showPlusActionSheet() else {
                activeProfileKey = "self"
                renderCurrentMode()
            }
        })
        topBar.addView(TextView(this).apply {
            text = shownUsername
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(circleGlassBtn("🏆", "#C8FFFFFF", "#99FFFFFF", Color.parseColor("#0F172A"), dp(42)) {
            currentMode = ScreenMode.LEADERBOARD
            renderCurrentMode()
        })
        col.addView(topBar)

        // Avatar + Name + Counters (Stories, Like, Deals)
        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(4), dp(4), dp(4), dp(8))
        }
        val avatarView = ImageView(this).apply {
            layoutParams = LinearLayout.LayoutParams(dp(86), dp(86))
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = glassPanel("#CCFFFFFF", "#FFFFFFFF", 43f)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            clipToOutline = true
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setOval(0, 0, view.width, view.height)
                }
            }
            val savedPfp = loadSavedBitmap("pfp_$shownUsername")
            if (savedPfp != null) setImageBitmap(savedPfp)
            else setImageDrawable(createAvatarBadgeDrawable(shownName))
            if (isSelfProfile) {
                setOnClickListener { pickImageForRequest(REQ_PICK_PFP) }
            }
        }
        headerRow.addView(avatarView)

        val rightStatsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(14)
            }
        }
        rightStatsCol.addView(TextView(this).apply {
            text = shownName
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        val countersRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        fun addStat(num: String, lbl: String) {
            countersRow.addView(LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                addView(TextView(this@MainActivity).apply {
                    text = num
                    textSize = 16f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#0F172A"))
                    gravity = Gravity.CENTER
                })
                addView(TextView(this@MainActivity).apply {
                    text = lbl
                    textSize = 12f
                    setTextColor(Color.parseColor("#1E293B"))
                    gravity = Gravity.CENTER
                })
            })
        }
        addStat(storiesCount.toString(), "Stories")
        addStat(likeCount.toString(), "Like")
        addStat(dealsCount.toString(), "Deals")
        rightStatsCol.addView(countersRow)
        headerRow.addView(rightStatsCol)
        col.addView(headerRow)

        col.addView(TextView(this).apply {
            text = shownBio
            textSize = 15f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(4), dp(6), dp(4), dp(12))
        })

        // Primary Blue Action Pill: "Edit Profile" ONLY when viewing own profile; "Like" / "Message" when viewing someone else
        val likeCounterTv = TextView(this)
        if (isSelfProfile) {
            col.addView(Button(this).apply {
                text = "Edit Profile"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable("#4361EE", 24f)
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(48))
                setOnClickListener {
                    currentMode = ScreenMode.EDIT_PROFILE
                    renderCurrentMode()
                }
            })
        } else {
            val actionPair = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
            }
            actionPair.addView(Button(this).apply {
                text = "Like"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = pillDrawable("#4361EE", 24f)
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { rightMargin = dp(6) }
                setOnClickListener {
                    likeCount += 1
                    prefs.edit().putInt(likeKey, likeCount).apply()
                    renderCurrentMode()
                }
            })
            actionPair.addView(Button(this).apply {
                text = "Message"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
                background = glassPanel("#D9FFFFFF", "#FFFFFFFF", 24f)
                layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f).apply { leftMargin = dp(6) }
                setOnClickListener {
                    val thread = openOrCreateDirectThread(shownUsername, shownName)
                    activeChatId = thread.id
                    currentMode = ScreenMode.CHAT_THREAD
                    renderCurrentMode()
                }
            })
            col.addView(actionPair)
        }

        // Two Glass Pill Tabs below: "Stories" and "Gifts" (plus quick access to Deals & Likes)
        val tabRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val sectionBody = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(36), dp(16), dp(24))
        }

        fun showStoriesSection() {
            sectionBody.removeAllViews()
            val ring = FrameLayout(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
                background = glassPanel("#55FFFFFF", "#CC0F172A", 48f)
                if (isSelfProfile) setOnClickListener { pickImageForRequest(REQ_PICK_STORY) }
            }
            ring.addView(TextView(this).apply {
                text = "📷"
                textSize = 30f
                gravity = Gravity.CENTER
                layoutParams = matchParams()
            })
            sectionBody.addView(ring)
            sectionBody.addView(TextView(this).apply {
                text = "No stories yet"
                textSize = 17f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
                setPadding(0, dp(14), 0, dp(8))
            })
            sectionBody.addView(TextView(this).apply {
                text = "Deals: $dealsCount  •  Likes: $likeCount"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#334155"))
            })
        }

        fun showGiftsSection() {
            sectionBody.removeAllViews()
            sectionBody.addView(TextView(this).apply {
                text = "🎁  Gifts & Deals Showcase"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
            sectionBody.addView(TextView(this).apply {
                text = "Completed Deals: $dealsCount • Received Likes: $likeCount"
                textSize = 13f
                setTextColor(Color.parseColor("#334155"))
                setPadding(0, dp(6), 0, 0)
            })
        }

        tabRow.addView(Button(this).apply {
            text = "▦  Stories"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            background = glassPanel("#C8FFFFFF", "#FFFFFFFF", 24f)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(6) }
            setOnClickListener { showStoriesSection() }
        })
        tabRow.addView(Button(this).apply {
            text = "🎁  Gifts"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            background = glassPanel("#C8FFFFFF", "#FFFFFFFF", 24f)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(6) }
            setOnClickListener { showGiftsSection() }
        })
        col.addView(tabRow)

        showStoriesSection()
        col.addView(sectionBody)

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun renderEditProfileScreen() {
        applyWallpaper("bg_profile_liquid", "#F8C8DC", "#E2E8F0", showCross = false)

        val selfUsername = prefs.getString("username", "uyrerare").orEmpty()
        val selfName = prefs.getString("display_name", "आयु !!").orEmpty()
        val selfBio = prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty()

        val scroll = ScrollView(this).apply {
            layoutParams = matchParams().apply {
                setMargins(dp(16), dp(30), dp(16), dp(24))
            }
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPanel("#E6FFFFFF", "#FFFFFFFF", 26f)
            setPadding(dp(20), dp(22), dp(20), dp(24))
        }

        card.addView(TextView(this).apply {
            text = "Edit Your Profile"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        val pfpBtn = Button(this).apply {
            text = "Change Profile Photo (PFP)"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#4361EE", 22f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(14) }
            setOnClickListener { pickImageForRequest(REQ_PICK_PFP) }
        }

        val unameEt = EditText(this).apply {
            hint = "Username (5–20 chars)"
            setText(selfUsername)
            styleLightInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val nameEt = EditText(this).apply {
            hint = "Name (1–20 chars)"
            setText(selfName)
            styleLightInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        val bioEt = EditText(this).apply {
            hint = "Bio"
            setText(selfBio)
            styleLightInput(this)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val saveBtn = Button(this).apply {
            text = "Save Changes"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#16A34A", 24f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(48)
            ).apply { topMargin = dp(16) }
            setOnClickListener {
                val u = unameEt.text.toString().trim().lowercase()
                val n = nameEt.text.toString().trim()
                val b = bioEt.text.toString().trim()
                if (u.length !in 5..20) {
                    Toast.makeText(this@MainActivity, "Username must be 5–20 chars", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                if (n.length !in 1..20) {
                    Toast.makeText(this@MainActivity, "Name must be 1–20 chars", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                prefs.edit()
                    .putString("username", u)
                    .putString("display_name", n)
                    .putString("user_bio", b)
                    .apply()
                activeProfileKey = "self"
                currentMode = ScreenMode.PROFILE
                renderCurrentMode()
            }
        }

        val cancelBtn = Button(this).apply {
            text = "Cancel"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            background = glassPanel("#80E2E8F0", "#FFFFFFFF", 22f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(44)
            ).apply { topMargin = dp(8) }
            setOnClickListener {
                currentMode = ScreenMode.PROFILE
                renderCurrentMode()
            }
        }

        card.addView(pfpBtn)
        card.addView(unameEt)
        card.addView(nameEt)
        card.addView(bioEt)
        card.addView(saveBtn)
        card.addView(cancelBtn)
        scroll.addView(card)
        contentLayer.addView(scroll)
    }

    private fun renderChatListScreen() {
        applyWallpaper("bg_home_silk", "#F8FAFC", "#E2E8F0", showCross = false)
val root = FrameLayout(this).apply { layoutParams = matchParams() } 
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(26), dp(14), dp(104))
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
            text = "Admin ($adminAlertCounter)"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            background = pillDrawable("#0F172A", 20f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) }
            setOnClickListener { showAdminAlertsDialog() }
        })
        topBar.addView(circleGlassBtn("+", "#2563EB", "#88FFFFFF", Color.WHITE, dp(42)) {
            showChatPlusMenu()
        })
        col.addView(topBar)

        val folderList = (listOf("All", "Personal", "Groups", "Broadcast") + getCustomFolders()).distinct()
        val fScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val fRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        folderList.forEach { folder ->
            val selected = activeFolder.equals(folder, ignoreCase = true)
            fRow.addView(TextView(this).apply {
                text = folder
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (selected) Color.WHITE else Color.parseColor("#1E293B"))
                setPadding(dp(16), dp(8), dp(16), dp(8))
                background = if (selected) pillDrawable("#2563EB", 20f) else glassPanel("#D9FFFFFF", "#88FFFFFF", 20f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(8) }
                setOnClickListener {
                    activeFolder = folder
                    renderCurrentMode()
                }
            })
        }
        
                fScroll.addView(fRow)
        col.addView(fScroll)

        val visibleThreads = chatThreads.filter {
            activeFolder == "All" || it.folder.equals(activeFolder, ignoreCase = true)
        }

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(10) }
        }
        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        visibleThreads.forEach { thread ->
            val preview = thread.messages.lastOrNull()?.text ?: "No messages yet"
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPanel("#E6FFFFFF", "#88FFFFFF", 22f)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
                setOnClickListener {
                    activeChatId = thread.id
                    currentMode = ScreenMode.CHAT_THREAD
                    renderCurrentMode()
                }
            }
            row.addView(TextView(this).apply {
                text = if (thread.isMmDeal) "🛡" else thread.title.take(1).uppercase()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = pillDrawable(if (thread.isMmDeal) "#0F172A" else "#2563EB", 22f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })
            val txtCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            txtCol.addView(TextView(this).apply {
                text = thread.title
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
            txtCol.addView(TextView(this).apply {
                text = preview
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
                maxLines = 1
            })
            row.addView(txtCol)
            listCol.addView(row)
        }

        listScroll.addView(listCol)
        col.addView(listScroll)
        root.addView(col)
        contentLayer.addView(root)
    }

    private fun renderChatThreadScreen() {
        applyWallpaper("bg_home_silk", "#F8FAFC", "#E2E8F0", showCross = false)

        val thread = chatThreads.find { it.id == activeChatId } ?: chatThreads.first()
        val selfUser = prefs.getString("username", "me").orEmpty().ifEmpty { "me" }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = matchParams()
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(26), dp(12), dp(12))
            setBackgroundColor(Color.parseColor("#F2FFFFFF"))
        }
        header.addView(TextView(this).apply {
            text = "‹ Back"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#2563EB"))
            setPadding(dp(4), dp(6), dp(12), dp(6))
            setOnClickListener {
                currentMode = ScreenMode.CHAT_LIST
                renderCurrentMode()
            }
        })
        header.addView(TextView(this).apply {
            text = thread.title
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            maxLines = 1
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (thread.isMmDeal) {
            header.addView(TextView(this).apply {
                text = "Approve SS"
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                setPadding(dp(10), dp(6), dp(10), dp(6))
                background = pillDrawable("#16A34A", 16f)
                setOnClickListener {
                    thread.dealStep = 4
                    thread.messages.add(ChatMessage("m_${System.currentTimeMillis()}", "Middleman", "you can continue your deal"))
                    persistChatThreads()
                    renderCurrentMode()
                }
            })
        }
        root.addView(header)

        // Quick command pills for 1-on-1 /group, /Realise, /Support, and SS upload
        val cmdBar = HorizontalScrollView(this).apply {
            setBackgroundColor(Color.parseColor("#E6F1F5F9"))
            setPadding(dp(10), dp(6), dp(10), dp(6))
        }
        val cmdRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun addCmdPill(cmdLabel: String, action: () -> Unit) {
            cmdRow.addView(TextView(this).apply {
                text = cmdLabel
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
                setPadding(dp(12), dp(6), dp(12), dp(6))
                background = glassPanel("#FFFFFF", "#99CBD5E1", 16f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(8) }
                setOnClickListener { action() }
            })
        }
        if (thread.isDirectUser && !thread.isMmDeal) {
            addCmdPill("/group") { handleChatInput(thread, "/group", selfUser) }
        }
        if (thread.isMmDeal) {
            addCmdPill("Send SS") {
                pendingDealIdForSs = thread.id
                pickImageForRequest(REQ_PICK_SS)
            }
            addCmdPill("/Realise") { handleChatInput(thread, "/Realise", selfUser) }
        }
        addCmdPill("/Support") { handleChatInput(thread, "/Support", selfUser) }
        cmdBar.addView(cmdRow)
        root.addView(cmdBar)

        val msgScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
            setPadding(dp(12), dp(8), dp(12), dp(8))
        }
        val msgCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        thread.messages.forEach { m ->
            val isMine = m.sender == selfUser
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = if (m.isQr) {
                    glassPanel("#E6EFF6FF", "#FF2563EB", 20f)
                } else if (isMine) {
                    pillDrawable("#2563EB", 20f)
                } else {
                    glassPanel("#E6FFFFFF", "#99CBD5E1", 20f)
                }
                setPadding(dp(14), dp(10), dp(14), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply {
                    topMargin = dp(6)
                    gravity = if (isMine) Gravity.END else Gravity.START
                }
            }

            if (m.isQr) {
                val qrBmp = generateSimpleQrBitmap("MM_DEAL_AMT_${thread.dealAmount.ifEmpty { "00" }}")
                bubble.addView(ImageView(this@MainActivity).apply {
                    setImageBitmap(qrBmp)
                    layoutParams = LinearLayout.LayoutParams(dp(130), dp(130)).apply {
                        gravity = Gravity.CENTER_HORIZONTAL
                        bottomMargin = dp(8)
                    }
                })
            }

            bubble.addView(TextView(this@MainActivity).apply {
                text = m.text
                textSize = 14f
                setTextColor(if (isMine && !m.isQr) Color.WHITE else Color.parseColor("#0F172A"))
            })
            msgCol.addView(bubble)
        }

        msgScroll.addView(msgCol)
        root.addView(msgScroll)

        val inputBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(10), dp(8), dp(10), dp(14))
            setBackgroundColor(Color.parseColor("#F5FFFFFF"))
        }
        val msgInput = EditText(this).apply {
            hint = "Message or /group, /Realise, /Support..."
            styleLightInput(this)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        inputBar.addView(msgInput)
        inputBar.addView(Button(this).apply {
            text = "Send"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable("#2563EB", 20f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(44)
            ).apply { leftMargin = dp(8) }
            setOnClickListener {
                val txt = msgInput.text.toString().trim()
                if (txt.isNotEmpty()) {
                    handleChatInput(thread, txt, selfUser)
                    msgInput.setText("")
                }
            }
        })
        root.addView(inputBar)

        contentLayer.addView(root)
    }
        private fun handleChatInput(thread: ChatThread, rawText: String, sender: String) {
        thread.messages.add(ChatMessage("m_${System.currentTimeMillis()}", sender, rawText))

        when {
            rawText.equals("/group", ignoreCase = true) && thread.isDirectUser -> {
                val code = "mm_${System.currentTimeMillis().toString().takeLast(6)}"
                val inviteLink = "https://metacopyright.app/mm/$code"
                thread.dealLink = inviteLink
                thread.messages.add(
                    ChatMessage(
                        "m_${System.currentTimeMillis() + 1}",
                        "System",
                        "Middleman group generated. Shared link (visible to both): $inviteLink"
                    )
                )
                val dealRoom = ChatThread(
                    id = code,
                    title = "Mm deal",
                    folder = "Groups",
                    isDirectUser = false,
                    peerUsername = thread.peerUsername,
                    isMmDeal = true,
                    dealStep = 1,
                    dealLink = inviteLink,
                    messages = mutableListOf(
                        ChatMessage(
                            "init_$code",
                            "Middleman",
                            "Send your deal details like\nWho's buyer\nWho's seller\nDeal about - "
                        )
                    )
                )
                chatThreads.add(0, dealRoom)
                activeChatId = dealRoom.id
                persistChatThreads()
                renderCurrentMode()
                return
            }

            rawText.equals("/Support", ignoreCase = true) -> {
                recordAdminAlert(
                    "Support Requested in ${thread.title}",
                    "User @$sender triggered /Support inside '${thread.title}'."
                )
                thread.messages.add(
                    ChatMessage(
                        "m_${System.currentTimeMillis() + 2}",
                        "Middleman",
                        "Support alert sent to admin. Please stay in this chat while we review."
                    )
                )
            }

            rawText.equals("/Realise", ignoreCase = true) && thread.isMmDeal -> {
                thread.messages.add(
                    ChatMessage(
                        "m_${System.currentTimeMillis() + 3}",
                        "Middleman",
                        "send qr"
                    )
                )
                recordAdminAlert(
                    "/Realise Triggered in ${thread.title}",
                    "Buyer @$sender requested payout release (/Realise). Verify seller QR and release funds."
                )
            }

            thread.isMmDeal && thread.dealStep == 1 -> {
                val tokens = rawText.replace("@", "")
                    .split(Regex("[\\s,;/\\n]+"))
                    .map { it.trim() }
                    .filter { it.length >= 2 }
                if (tokens.size >= 2) {
                    thread.dealStep = 2
                    thread.messages.add(
                        ChatMessage(
                            "m_${System.currentTimeMillis() + 4}",
                            "Middleman",
                            "Enter your deal ammount"
                        )
                    )
                } else {
                    thread.messages.add(
                        ChatMessage(
                            "m_${System.currentTimeMillis() + 5}",
                            "Middleman",
                            "Please send both usernames (buyer and seller) to continue."
                        )
                    )
                }
            }

            thread.isMmDeal && thread.dealStep == 2 -> {
                val amountClean = rawText.replace(Regex("[^0-9.]"), "").trim()
                if (amountClean.isNotEmpty()) {
                    thread.dealAmount = amountClean
                    thread.title = "Mm deal || $amountClean"
                    thread.dealStep = 3
                    thread.messages.add(
                        ChatMessage(
                            "qr_${System.currentTimeMillis() + 6}",
                            "Middleman",
                            "pay $amountClean and send ss",
                            isQr = true
                        )
                    )
                } else {
                    thread.messages.add(
                        ChatMessage(
                            "m_${System.currentTimeMillis() + 7}",
                            "Middleman",
                            "Please enter a valid deal amount (e.g. 10)."
                        )
                    )
                }
            }

            thread.isMmDeal && thread.dealStep == 3 -> {
                thread.dealStep = 4
                recordAdminAlert(
                    "Payment Proof in ${thread.title}",
                    "User @$sender sent payment details/SS for ${thread.title}. Tap 'Approve SS' in the deal room after analysis."
                )
                thread.messages.add(
                    ChatMessage(
                        "m_${System.currentTimeMillis() + 8}",
                        "Middleman",
                        "you can continue your deal"
                    )
                )
            }
        }

        persistChatThreads()
        renderCurrentMode()
    }

    private fun renderBottomDock() {
        val selfUsername = prefs.getString("username", "uyrerare").orEmpty().ifEmpty { "uyrerare" }
        val dockCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPanel("#EBF1F5F9", "#FFFFFFFF", 34f)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(64),
                Gravity.BOTTOM
            ).apply {
                leftMargin = dp(14)
                rightMargin = dp(14)
                bottomMargin = dp(18)
            }
        }

        val tabs = listOf(
            Triple("🏠", "Home", ScreenMode.HOME),
            Triple("🎬", "Reels", ScreenMode.REELS),
            Triple("💬", "Chat", ScreenMode.CHAT_LIST),
            Triple("🔍", "Search", ScreenMode.SEARCH)
        )

        tabs.forEach { (icon, _, mode) ->
            val active = currentMode == mode
            dockCard.addView(TextView(this).apply {
                text = icon
                textSize = if (active) 22f else 20f
                setTextColor(if (active) Color.parseColor("#0F172A") else Color.parseColor("#475569"))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    currentMode = mode
                    renderCurrentMode()
                }
            })
        }

        dockCard.addView(FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
            setOnClickListener {
                activeProfileKey = "self"
                currentMode = ScreenMode.PROFILE
                renderCurrentMode()
            }
            addView(ImageView(this@MainActivity).apply {
                val pfp = loadSavedBitmap("pfp_$selfUsername")
                if (pfp != null) setImageBitmap(pfp)
                else setImageDrawable(createAvatarBadgeDrawable(selfUsername))
                scaleType = ImageView.ScaleType.CENTER_CROP
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(view: View, outline: Outline) {
                        outline.setOval(0, 0, view.width, view.height)
                    }
                }
                layoutParams = FrameLayout.LayoutParams(dp(36), dp(36), Gravity.CENTER)
            })
            addView(View(this@MainActivity).apply {
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#EF4444"))
                }
                layoutParams = FrameLayout.LayoutParams(dp(9), dp(9), Gravity.TOP or Gravity.END).apply {
                    topMargin = dp(6)
                    rightMargin = dp(12)
                }
            })
        })

        dockLayer.addView(dockCard)
    }

    private fun applyWallpaper(resName: String, startHex: String, endHex: String, showCross: Boolean) {
        val resId = resources.getIdentifier(resName, "drawable", packageName)
        if (resId != 0) {
            wallpaperLayer.setImageResource(resId)
            return
        }
        val bmp = Bitmap.createBitmap(720, 1280, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val shader = LinearGradient(
            0f, 0f, 720f, 1280f,
            Color.parseColor(startHex),
            Color.parseColor(endHex),
            Shader.TileMode.CLAMP
        )
        canvas.drawPaint(Paint().apply { this.shader = shader })

        if (showCross) {
            val crossPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (resName.contains("blue")) Color.parseColor("#60A5FA")
                else if (resName.contains("silk")) Color.parseColor("#E2E8F0")
                else Color.parseColor("#475569")
                style = Paint.Style.FILL
            }
            val cx = 360f
            val cy = 620f
            canvas.drawRoundRect(RectF(cx - 22f, cy - 120f, cx + 22f, cy + 120f), 14f, 14f, crossPaint)
            canvas.drawRoundRect(RectF(cx - 95f, cy - 45f, cx + 95f, cy + 15f), 14f, 14f, crossPaint)
        }
        wallpaperLayer.setImageDrawable(BitmapDrawable(resources, bmp))
    }

    private fun glassPanel(fillHex: String, strokeHex: String, radiusDp: Float): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(fillHex))
            setStroke(dp(1.2f), Color.parseColor(strokeHex))
        }
    }

    private fun pillDrawable(fillHex: String, radiusDp: Float): Drawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(Color.parseColor(fillHex))
        }
    }

    private fun circleGlassBtn(
        symbol: String,
        fillHex: String,
        strokeHex: String,
        textColor: Int,
        sizePx: Int,
        onClick: () -> Unit
    ): TextView {
        return TextView(this).apply {
            text = symbol
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(textColor)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor(fillHex))
                setStroke(dp(1f), Color.parseColor(strokeHex))
            }
            layoutParams = LinearLayout.LayoutParams(sizePx, sizePx)
            setOnClickListener { onClick() }
        }
    }

    private fun styleGlassInput(et: EditText) {
        et.setTextColor(Color.WHITE)
        et.setHintTextColor(Color.parseColor("#94A3B8"))
        et.textSize = 14f
        et.background = glassPanel("#44FFFFFF", "#55FFFFFF", 18f)
        et.setPadding(dp(14), dp(12), dp(14), dp(12))
    }

    private fun styleLightInput(et: EditText) {
        et.setTextColor(Color.parseColor("#0F172A"))
        et.setHintTextColor(Color.parseColor("#64748B"))
        et.textSize = 14f
        et.background = glassPanel("#F1F5F9", "#CBD5E1", 18f)
        et.setPadding(dp(14), dp(12), dp(14), dp(12))
    }

    private fun validateCredentials(email: String, password: String): String? {
        if (!isValidRealEmail(email)) {
            return "Enter a valid email address (e.g. user@example.com)."
        }
        val hasLetter = password.any { it.isLetter() }
        val hasDigit = password.any { it.isDigit() }
        if (password.length < 6 || !hasLetter || !hasDigit) {
            return "Password must be at least 6 characters and contain letters and numbers."
        }
        return null
    }

    private fun isValidRealEmail(email: String): Boolean {
        val trimmed = email.trim()
        val pattern = Regex("^[A-Za-z0-9+_.-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}$")
        if (!pattern.matches(trimmed)) return false
        val domainPart = trimmed.substringAfter("@").lowercase()
        val blockedDomains = setOf("test.com", "example.com", "fake.com", "invalid.com", "abc.com")
        return domainPart !in blockedDomains
    }

    private fun buildLeaderboardStats(): List<UserPerfStat> {
        val selfUname = prefs.getString("username", "uyrerare").orEmpty().ifEmpty { "uyrerare" }
        val selfName = prefs.getString("display_name", "Meta King").orEmpty().ifEmpty { "Meta King" }

        val seedUsers = listOf(
            UserPerfStat("meta_king", "Meta King", 18, 24, 15),
            UserPerfStat("shadowpro", "Shadow Pro", 16, 19, 14),
            UserPerfStat("anime_soul", "Anime Soul", 12, 16, 11),
            UserPerfStat("royal_creator", "Royal Creator", 10, 13, 9),
            UserPerfStat(selfUname, selfName, 6, 4, 3)
        ).associateBy { it.username.lowercase() }.toMutableMap()

        monitorTasks.filter { it.status == "COMPLETED" }.forEach { task ->
            val key = task.operatorUsername.lowercase()
            val cur = seedUsers[key] ?: UserPerfStat(task.operatorUsername, task.operatorUsername, 1, 0, 0)
            seedUsers[key] = cur.copy(
                bansCount = cur.bansCount + if (task.actionType == "BAN") 1 else 0,
                unbansCount = cur.unbansCount + if (task.actionType == "UNBAN") 1 else 0
            )
        }

        val completedDeals = chatThreads.count { it.isMmDeal && it.dealStep >= 4 }
        if (completedDeals > 0) {
            val k = selfUname.lowercase()
            val cur = seedUsers[k] ?: UserPerfStat(selfUname, selfName, 0, 0, 0)
            seedUsers[k] = cur.copy(dealsCount = cur.dealsCount + completedDeals)
        }

        return seedUsers.values.toList()
    }

    private fun openOrCreateDirectThread(peerUsername: String, peerDisplayName: String): ChatThread {
        val id = "dm_${peerUsername.lowercase()}"
        val existing = chatThreads.find { it.id == id }
        if (existing != null) return existing
        val created = ChatThread(
            id = id,
            title = "$peerDisplayName (@$peerUsername)",
            folder = "Personal",
            isDirectUser = true,
            peerUsername = peerUsername,
            messages = mutableListOf(
                ChatMessage("init_$id", peerUsername, "Connected. Type /group to start a middleman deal.")
            )
        )
        chatThreads.add(0, created)
        persistChatThreads()
        return created
    }

    private fun showPlusActionSheet() {
        val options = arrayOf(
            "Create Group",
            "Create Broadcast",
            "Create Folder",
            "Open Monitoring"
        )
        AlertDialog.Builder(this)
            .setTitle("Quick Create")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> promptCreateThread("Groups", "New Group")
                    1 -> promptCreateThread("Broadcast", "New Broadcast")
                    2 -> promptCreateFolder()
                    3 -> {
                        currentMode = ScreenMode.MONITORING
                        renderCurrentMode()
                    }
                }
            }
            .show()
    }

    private fun showChatPlusMenu() {
        val options = arrayOf("Create Group", "Create Broadcast", "Create Folder")
        AlertDialog.Builder(this)
            .setTitle("Chat Actions")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> promptCreateThread("Groups", "New Group")
                    1 -> promptCreateThread("Broadcast", "New Broadcast")
                    2 -> promptCreateFolder()
                }
            }
            .show()
    }

    private fun promptCreateThread(folder: String, defaultTitle: String) {
        val input = EditText(this).apply {
            hint = "$defaultTitle name"
            styleLightInput(this)
        }
        AlertDialog.Builder(this)
            .setTitle("Create $folder")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim().ifEmpty { "$defaultTitle ${chatThreads.size + 1}" }
                val newThread = ChatThread(
                    id = "room_${System.currentTimeMillis()}",
                    title = name,
                    folder = folder,
                    isDirectUser = false,
                    messages = mutableListOf(
                        ChatMessage("m_${System.currentTimeMillis()}", "System", "$name created in $folder.")
                    )
                )
                chatThreads.add(0, newThread)
                activeChatId = newThread.id
                currentMode = ScreenMode.CHAT_THREAD
                persistChatThreads()
                renderCurrentMode()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun promptCreateFolder() {
        val input = EditText(this).apply {
            hint = "Folder name (e.g. VIP Deals)"
            styleLightInput(this)
        }
        AlertDialog.Builder(this)
            .setTitle("Create Folder")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val folderName = input.text.toString().trim()
                if (folderName.isNotEmpty()) {
                    val updated = (getCustomFolders() + folderName).distinct()
                    prefs.edit().putStringSet("custom_chat_folders", updated.toSet()).apply()
                    activeFolder = folderName
                    currentMode = ScreenMode.CHAT_LIST
                    renderCurrentMode()
                }
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun getCustomFolders(): List<String> {
        return prefs.getStringSet("custom_chat_folders", emptySet())?.toList().orEmpty()
    }

    private fun recordAdminAlert(title: String, detail: String) {
        adminAlertCounter += 1
        adminAlerts.add(0, "• $title\n$detail")
        Toast.makeText(this, "Admin Alert: $title", Toast.LENGTH_SHORT).show()
    }

    private fun showAdminAlertsDialog() {
        val text = if (adminAlerts.isEmpty()) "No admin alerts yet." else adminAlerts.joinToString("\n\n")
        AlertDialog.Builder(this)
            .setTitle("Admin & Middleman Alerts ($adminAlertCounter)")
            .setMessage(text)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun persistChatThreads() {
        val arr = JSONArray()
        chatThreads.forEach { t ->
            val obj = JSONObject().apply {
                put("id", t.id)
                put("title", t.title)
                put("folder", t.folder)
                put("isDirect", t.isDirectUser)
                put("peer", t.peerUsername)
                put("isMm", t.isMmDeal)
                put("step", t.dealStep)
                put("amt", t.dealAmount)
                put("link", t.dealLink)
                val mArr = JSONArray()
                t.messages.forEach { m ->
                    mArr.put(
                        JSONObject().apply {
                            put("id", m.id)
                               put("sender", m.sender)
                            put("text", m.text)
                            put("isSs", m.isImageSs)
                            put("isQr", m.isQr)
                        }
                    )
                }
                put("messages", mArr)
            }
            arr.put(obj)
        }
        prefs.edit().putString("chats_state_json", arr.toString()).apply()
    }

    private fun copyToClipboard(label: String, text: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, text))
    }

    private fun pickImageForRequest(reqCode: Int) {
        val intent = Intent(Intent.ACTION_PICK).apply { type = "image/*" }
        startActivityForResult(Intent.createChooser(intent, "Select Image"), reqCode)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != Activity.RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!
        val bmp = decodeBitmapFromUri(uri) ?: return

        when (requestCode) {
            REQ_PICK_PFP -> {
                val u = prefs.getString("username", "uyrerare").orEmpty().ifEmpty { "uyrerare" }
                saveBitmap("pfp_$u", bmp)
                renderCurrentMode()
            }
            REQ_PICK_STORY -> {
                saveBitmap("latest_story", bmp)
                val c = prefs.getInt("stories_count", 0) + 1
                prefs.edit().putInt("stories_count", c).apply()
                Toast.makeText(this, "Story added", Toast.LENGTH_SHORT).show()
                renderCurrentMode()
            }
            REQ_PICK_SS -> {
                val dealId = pendingDealIdForSs ?: activeChatId
                val thread = chatThreads.find { it.id == dealId }
                val sender = prefs.getString("username", "buyer").orEmpty().ifEmpty { "buyer" }
                if (thread != null) {
                    saveBitmap("ss_${thread.id}_${System.currentTimeMillis()}", bmp)
                    thread.dealStep = 4
                    thread.messages.add(
                        ChatMessage(
                            "ss_${System.currentTimeMillis()}",
                            sender,
                            "[Payment Screenshot Attached]",
                            isImageSs = true
                        )
                    )
                    recordAdminAlert(
                        "Payment Screenshot in ${thread.title}",
                        "User @$sender uploaded payment SS in '${thread.title}'. Deal analysis ready."
                    )
                    thread.messages.add(
                        ChatMessage(
                            "m_${System.currentTimeMillis() + 1}",
                            "Middleman",
                            "you can continue your deal"
                        )
                    )
                    persistChatThreads()
                    activeChatId = thread.id
                    currentMode = ScreenMode.CHAT_THREAD
                    renderCurrentMode()
                }
            }
        }
    }

    private fun decodeBitmapFromUri(uri: Uri): Bitmap? {
        return try {
            contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun saveBitmap(name: String, bitmap: Bitmap) {
        try {
            val file = File(filesDir, "$name.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        } catch (_: Exception) {
        }
    }

    private fun loadSavedBitmap(name: String): Bitmap? {
        return try {
            val file = File(filesDir, "$name.jpg")
            if (file.exists()) BitmapFactory.decodeFile(file.absolutePath) else null
        } catch (_: Exception) {
            null
        }
    }

    private fun createAvatarBadgeDrawable(seed: String): Drawable {
        val letter = seed.trim().firstOrNull()?.uppercaseChar()?.toString() ?: "M"
        val bmp = Bitmap.createBitmap(160, 160, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.parseColor("#1E293B"))
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 68f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText(letter, 80f, 104f, paint)
        return BitmapDrawable(resources, bmp)
    }

    private fun generateSimpleQrBitmap(payload: String): Bitmap {
        val size = 240
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        canvas.drawColor(Color.WHITE)
        val dark = Paint().apply { color = Color.BLACK }
        val cell = 12
        val hash = payload.hashCode()
        for (y in 0 until size step cell) {
            for (x in 0 until size step cell) {
                val mix = (x * 31 + y * 17 + hash) and 1
                if (mix == 0) {
                    canvas.drawRect(x.toFloat(), y.toFloat(), (x + cell).toFloat(), (y + cell).toFloat(), dark)
                }
            }
        }
        return bmp
    }

    private fun buildCopyrightTexts(count: Int): List<String> {
        val baseLines = listOf(
            "NOTICE OF COPYRIGHT INFRINGEMENT AND UNAUTHORIZED USE",
            "This notice is submitted to address unauthorized reproduction or distribution of original creative works.",
            "The reporting party holds exclusive rights or acts as an authorized representative for the rights holder.",
            "Original works protected under applicable copyright law were created independently prior to any alleged infringement.",
            "Unauthorized copying, reposting, mirroring, or distribution without permission violates exclusive rights.",
            "The material identified in the accompanying report reproduces protected expression without authorization.",
            "No license, assignment, or permission has been granted for the specific use complained of herein.",
            "The rights holder maintains a good-faith belief that the disputed use is not authorized by law or rightsholder.",
            "Fair use or fair dealing exceptions do not apply to wholesale or commercialized unauthorized replication.",
            "Prompt review and appropriate action are requested in accordance with platform copyright policies.",
            "Please preserve relevant records and identifiers associated with the reported material as needed.",
            "This communication is made in good faith to protect original authorship and creative property.",
            "All statements contained in the submission are accurate to the best of the reporting party's knowledge.",
            "If clarification or additional technical pointers are required, further details can be provided upon request.",
            "Thank you for your attention to intellectual property protection and platform integrity."
        )
        return (1..count).map { idx ->
            val lines = mutableListOf<String>()
            var i = 0
            while (lines.size < 55) {
                val templateLine = baseLines[(i + idx) % baseLines.size]
                lines.add("${lines.size + 1}. $templateLine")
                i++
            }
            lines.joinToString("\n")
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()
    private fun matchParams(): FrameLayout.LayoutParams = FrameLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT,
        ViewGroup.LayoutParams.MATCH_PARENT
    )
}

        
