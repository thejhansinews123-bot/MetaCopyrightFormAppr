package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.Patterns
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

class MainActivity : Activity() {

    companion object {
        private const val BRAND_NAME = "MetaCopyright"
        private const val META_COPYRIGHT_URL = "https://help.meta.com/requests/1523801815366035"
        private const val PROTON_MAIL_URL = "https://account.proton.me/mail/signup"
        private const val MAX_STORY_VIDEO_MS = 10L * 60L * 1000L
        private const val REQ_PICK_STORY_MEDIA = 1001
        private const val REQ_PICK_AVATAR_MEDIA = 1002

        private val DISPOSABLE_DOMAINS = setOf(
            "tempmail.com", "10minutemail.com", "guerrillamail.com", "mailinator.com",
            "throwaway.email", "yopmail.com", "fakeinbox.com", "trashmail.com"
        )
    }

    private enum class ScreenMode {
        LOGIN,
        ONBOARD_USERNAME,
        ONBOARD_NAME,
        HOME,
        BLUE_HUB,
        COPYRIGHT_FORM,
        PROTON_MAIL,
        EDIT_PROFILE,
        LEADERBOARD,
        MONITORING,
        CHAT,
        SEARCH,
        PROFILE,
        TEXT_GENERATOR
    }

    private var currentMode = ScreenMode.LOGIN
    private var isProtonLoggedIn = false
    private var viewedProfileUserKey: String? = null
    private var selectedLeaderboardFilter = "ALL"
    private var activeChatPeerKey = "shadow_pro"

    private val prefs by lazy {
        getSharedPreferences("metacopyright_app_state", Context.MODE_PRIVATE)
    }

    private lateinit var rootLayout: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgScrimView: View
    private lateinit var topBarHost: LinearLayout
    private lateinit var stageFrame: FrameLayout
    private lateinit var nativeScrollView: ScrollView
    private lateinit var contentContainer: LinearLayout

    private var metaFormWebView: WebView? = null
    private var protonMailWebView: WebView? = null
    private val uiHandler = Handler(Looper.getMainLooper())
        override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        isProtonLoggedIn = prefs.getBoolean("proton_logged_in", false)

        val savedEmail = prefs.getString("user_email", "").orEmpty()
        val savedUsername = prefs.getString("user_username", "").orEmpty()
        val savedName = prefs.getString("user_display_name", "").orEmpty()

        currentMode = when {
            !isStrictRealEmail(savedEmail) -> ScreenMode.LOGIN
            validateUsername(savedUsername).first.not() -> ScreenMode.ONBOARD_USERNAME
            validateDisplayName(savedName).first.not() -> ScreenMode.ONBOARD_NAME
            else -> ScreenMode.HOME
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#0B0F17")
            window.navigationBarColor = Color.parseColor("#0B0F17")
        }

        rootLayout = FrameLayout(this)
        bgImageView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        bgScrimView = View(this)

        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        topBarHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(6))
        }
        stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        nativeScrollView = ScrollView(this).apply {
            isFillViewport = true
            setPadding(dp(16), dp(6), dp(16), dp(16))
        }
        contentContainer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }

        nativeScrollView.addView(contentContainer)
        stageFrame.addView(nativeScrollView)
        shell.addView(topBarHost)
        shell.addView(stageFrame)

        rootLayout.addView(bgImageView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        rootLayout.addView(bgScrimView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        rootLayout.addView(shell, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        setContentView(rootLayout)
        renderScreen()
    }

    private fun isStrictRealEmail(rawEmail: String): Boolean {
        val email = rawEmail.trim().lowercase()
        if (email.isBlank() || email.contains(" ") || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            return false
        }
        val parts = email.split("@")
        if (parts.size != 2) return false
        val local = parts[0]
        val domain = parts[1]
        if (local.length < 3 || domain.length < 4 || !domain.contains(".")) return false
        if (domain in DISPOSABLE_DOMAINS) return false
        val tld = domain.substringAfterLast(".")
        return tld.length in 2..8 && tld.all { it.isLetter() }
    }

    private fun validateUsername(raw: String): Pair<Boolean, String> {
        val clean = raw.trim().lowercase()
        if (clean.length !in 5..20) {
            return false to "Username must be between 5 and 20 characters"
        }
        if (!clean.all { it.isLetterOrDigit() || it == '_' || it == '.' }) {
            return false to "Only letters, numbers, _ and . allowed in username"
        }
        return true to clean
    }

    private fun validateDisplayName(raw: String): Pair<Boolean, String> {
        val clean = raw.trim()
        if (clean.length !in 1..20) {
            return false to "Name must be between 1 and 20 characters"
        }
        return true to clean
    }

    private fun resolveDrawableId(vararg names: String): Int {
        for (name in names) {
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) return id
        }
        return 0
    }

    private fun applyScreenWallpaper() {
        val drawableId = when (currentMode) {
            ScreenMode.LOGIN,
            ScreenMode.ONBOARD_USERNAME,
            ScreenMode.ONBOARD_NAME,
            ScreenMode.HOME -> resolveDrawableId("bg_home_silk_cross", "bg_home_main")

            ScreenMode.BLUE_HUB,
            ScreenMode.COPYRIGHT_FORM,
            ScreenMode.PROTON_MAIL -> resolveDrawableId("bg_premium_cross")

            ScreenMode.LEADERBOARD -> resolveDrawableId("bg_leaderboard_clouds")

            ScreenMode.PROFILE,
            ScreenMode.EDIT_PROFILE -> resolveDrawableId("bg_profile_pink")

            ScreenMode.SEARCH,
            ScreenMode.CHAT,
            ScreenMode.MONITORING -> resolveDrawableId("bg_search_dark")

            ScreenMode.TEXT_GENERATOR -> resolveDrawableId("bg_text_generator", "bg_search_dark")
        }

        if (drawableId != 0) {
            bgImageView.setImageResource(drawableId)
            val scrimColor = when (currentMode) {
                ScreenMode.HOME,
                ScreenMode.LEADERBOARD,
                ScreenMode.PROFILE,
                ScreenMode.EDIT_PROFILE -> Color.parseColor("#12FFFFFF")
                else -> Color.parseColor("#38060A12")
            }
            bgScrimView.setBackgroundColor(scrimColor)
        } else {
            bgImageView.setImageDrawable(null)
            bgScrimView.setBackgroundColor(Color.parseColor("#0B0F17"))
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun glassPill(fillColor: Int, strokeColor: Int, radiusDp: Int = 24): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(fillColor)
            setStroke(dp(1), strokeColor)
        }
    }

    private fun circleButton(label: String, lightGlass: Boolean, onClick: () -> Unit): TextView {
        val fill = if (lightGlass) Color.parseColor("#D9F1F5F9") else Color.parseColor("#661E293B")
        val stroke = if (lightGlass) Color.parseColor("#FFFFFFFF") else Color.parseColor("#55FFFFFF")
        val textCol = if (lightGlass) Color.parseColor("#0F172A") else Color.WHITE
        return TextView(this).apply {
            text = label
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(textCol)
            background = glassPill(fill, stroke, 24)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { onClick() }
        }
    }

    private fun buildTopHeaderForMainTabs(titleText: String, lightGlass: Boolean, onLeftPlus: () -> Unit): LinearLayout {
        val textCol = if (lightGlass) Color.parseColor("#0F172A") else Color.WHITE
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(circleButton("+", lightGlass, onLeftPlus))
            addView(TextView(this@MainActivity).apply {
                text = titleText
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(textCol)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
            addView(circleButton("🏆", lightGlass) {
                currentMode = ScreenMode.LEADERBOARD
                renderScreen()
            })
        }
    }

    private fun buildFloatingBottomNav(): LinearLayout {
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPill(Color.parseColor("#E6F8FAFC"), Color.parseColor("#FFFFFFFF"), 30)
            setPadding(dp(12), dp(8), dp(12), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(58)
            ).apply { topMargin = dp(10) }
        }

                        val tabs = listOf(
            Triple("🏠", ScreenMode.HOME, "Home"),
            Triple("🎬", ScreenMode.MONITORING, "Reels"),
            Triple("💬", ScreenMode.CHAT, "Chat"),
            Triple("🔍", ScreenMode.SEARCH, "Search"),
            Triple("👤", ScreenMode.PROFILE, "Profile")
        )

        tabs.forEach { (icon, targetMode, _) ->
            val active = currentMode == targetMode
            val item = TextView(this).apply {
                text = icon
                textSize = if (active) 21f else 19f
                gravity = Gravity.CENTER
                alpha = if (active) 1.0f else 0.65f
                setTextColor(Color.parseColor("#0F172A"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
                setOnClickListener {
                    if (targetMode == ScreenMode.PROFILE) {
                        viewedProfileUserKey = null
                    }
                    currentMode = targetMode
                    renderScreen()
                }
            }
            bar.addView(item)
        }
        return bar
    }
        private fun renderScreen() {
        applyScreenWallpaper()
        topBarHost.removeAllViews()
        contentContainer.removeAllViews()
        metaFormWebView?.visibility = View.GONE
        protonMailWebView?.visibility = View.GONE
        nativeScrollView.visibility = View.VISIBLE

        when (currentMode) {
            ScreenMode.LOGIN -> renderLoginScreen()
            ScreenMode.ONBOARD_USERNAME -> renderUsernameOnboardingScreen()
            ScreenMode.ONBOARD_NAME -> renderNameOnboardingScreen()
            ScreenMode.HOME -> renderHomeScreen()
            ScreenMode.BLUE_HUB -> renderBlueHubScreen()
            ScreenMode.COPYRIGHT_FORM -> openMetaCopyrightWebView()
            ScreenMode.PROTON_MAIL -> openProtonMailWebView()
            ScreenMode.EDIT_PROFILE -> renderEditProfileScreen()
            ScreenMode.LEADERBOARD -> renderLeaderboardScreen()
            ScreenMode.MONITORING -> renderMonitoringScreen()
            ScreenMode.CHAT -> renderChatScreen()
            ScreenMode.SEARCH -> renderSearchScreen()
            ScreenMode.PROFILE -> renderProfileScreen()
            ScreenMode.TEXT_GENERATOR -> renderTextGeneratorScreen()
        }
    }

    private fun styledInput(hintText: String, isPassword: Boolean = false): EditText {
        return EditText(this).apply {
            hint = hintText
            setHintTextColor(Color.parseColor("#64748B"))
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 15f
            setSingleLine(true)
            if (isPassword) {
                inputType = android.text.InputType.TYPE_CLASS_TEXT or
                    android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            }
            background = glassPill(Color.parseColor("#EBF8FAFC"), Color.parseColor("#CBD5E1"), 16)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
    }

    private fun primaryActionButton(label: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            background = glassPill(Color.parseColor("#0F172A"), Color.parseColor("#334155"), 18)
            setPadding(dp(16), dp(13), dp(16), dp(13))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
            setOnClickListener { onClick() }
        }
    }

    private fun renderLoginScreen() {
        topBarHost.addView(TextView(this).apply {
            text = "Login"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#D9FFFFFF"), Color.parseColor("#FFFFFF"), 24)
            setPadding(dp(18), dp(20), dp(18), dp(20))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val emailInput = styledInput("Enter real email (e.g. name@gmail.com)")
        val passInput = styledInput("Enter password (min 6 chars)", isPassword = true)
        emailInput.setText(prefs.getString("user_email", "").orEmpty())

        card.addView(TextView(this).apply {
            text = "$BRAND_NAME Account"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        })
        card.addView(emailInput)
        card.addView(passInput)
        card.addView(primaryActionButton("Continue") {
            val email = emailInput.text?.toString()?.trim().orEmpty().lowercase()
            val password = passInput.text?.toString().orEmpty()
            if (!isStrictRealEmail(email)) {
                Toast.makeText(this, "Enter a valid real email address", Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            if (password.length < 6) {
                Toast.makeText(this, "Password must be at least 6 characters", Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            prefs.edit()
                .putString("user_email", email)
                .putString("user_password_hash", password.hashCode().toString())
                .apply()
            currentMode = ScreenMode.ONBOARD_USERNAME
            renderScreen()
        })

        contentContainer.gravity = Gravity.CENTER
        contentContainer.addView(card)
    }

    private fun renderUsernameOnboardingScreen() {
        topBarHost.addView(TextView(this).apply {
            text = "Choose Username"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#D9FFFFFF"), Color.parseColor("#FFFFFF"), 24)
            setPadding(dp(18), dp(20), dp(18), dp(20))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val usernameInput = styledInput("Username (5 to 20 letters/numbers)")
        usernameInput.setText(prefs.getString("user_username", "").orEmpty())

        card.addView(TextView(this).apply {
            text = "Set Username (Min 5, Max 20)"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        })
        card.addView(usernameInput)
        card.addView(primaryActionButton("Equip Username") {
            val (ok, msgOrClean) = validateUsername(usernameInput.text?.toString().orEmpty())
            if (!ok) {
                Toast.makeText(this, msgOrClean, Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            prefs.edit().putString("user_username", msgOrClean).apply()
            currentMode = ScreenMode.ONBOARD_NAME
            renderScreen()
        })

        contentContainer.gravity = Gravity.CENTER
        contentContainer.addView(card)
    }

    private fun renderNameOnboardingScreen() {
        topBarHost.addView(TextView(this).apply {
            text = "Your Name"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#D9FFFFFF"), Color.parseColor("#FFFFFF"), 24)
            setPadding(dp(18), dp(20), dp(18), dp(20))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER
            )
        }

        val nameInput = styledInput("Display Name (1 to 20 characters)")
        nameInput.setText(prefs.getString("user_display_name", "").orEmpty())

        card.addView(TextView(this).apply {
            text = "Enter Name (Min 1, Max 20)"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        })
        card.addView(nameInput)
        card.addView(primaryActionButton("Finish & Open Home") {
            val (ok, msgOrClean) = validateDisplayName(nameInput.text?.toString().orEmpty())
            if (!ok) {
                Toast.makeText(this, msgOrClean, Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            prefs.edit().putString("user_display_name", msgOrClean).apply()
            currentMode = ScreenMode.HOME
            renderScreen()
        })

        contentContainer.gravity = Gravity.CENTER
        contentContainer.addView(card)
    }

    private fun renderHomeScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Metacopyright", lightGlass = true) {
            showHomePlusMenu()
        })

        val spacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val centerPill = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            background = glassPill(Color.parseColor("#EBF4F6F9"), Color.parseColor("#FFFFFFFF"), 28)
            setPadding(dp(22), dp(12), dp(22), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.CENTER_HORIZONTAL
                bottomMargin = dp(14)
            }
            setOnClickListener {
                currentMode = ScreenMode.BLUE_HUB
                renderScreen()
            }
        }

        centerPill.addView(TextView(this).apply {
            text = "\uF8FF"
            textSize = 18f
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(10) }
        })
        centerPill.addView(TextView(this).apply {
            text = "Metacopyright"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })

        contentContainer.addView(spacer)
        contentContainer.addView(centerPill)
        contentContainer.addView(buildFloatingBottomNav())
    }
        private fun showHomePlusMenu() {
        val options = arrayOf(
            "Post Story from Gallery (Photo / Video up to 10 min)",
            "Create Group",
            "Create Broadcast",
            "Create Folder"
        )
        AlertDialog.Builder(this)
            .setTitle("Create")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> launchGalleryStoryPicker()
                    1 -> promptCreateItem("Group", "created_groups")
                    2 -> promptCreateItem("Broadcast", "created_broadcasts")
                    3 -> promptCreateItem("Folder", "created_folders")
                }
            }
            .show()
    }

    private fun launchGalleryStoryPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
        }
        @Suppress("DEPRECATION")
        startActivityForResult(intent, REQ_PICK_STORY_MEDIA)
    }

    private fun promptCreateItem(label: String, prefKey: String) {
        val input = styledInput("Enter $label name")
        AlertDialog.Builder(this)
            .setTitle("Create $label")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val title = input.text?.toString()?.trim().orEmpty()
                if (title.isEmpty()) {
                    Toast.makeText(this, "$label name cannot be empty", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                val arr = JSONArray(prefs.getString(prefKey, "[]"))
                arr.put(JSONObject().put("name", title).put("time", System.currentTimeMillis()))
                prefs.edit().putString(prefKey, arr.toString()).apply()
                Toast.makeText(this, "$label '$title' created", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun getVideoDurationMs(uri: Uri): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(this, uri)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun renderBlueHubScreen() {
        contentContainer.gravity = Gravity.TOP

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val staticBadge = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPill(Color.parseColor("#880F172A"), Color.parseColor("#4438BDF8"), 20)
            setPadding(dp(12), dp(8), dp(14), dp(8))
        }
        staticBadge.addView(TextView(this).apply {
            text = "©"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#38BDF8"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { rightMargin = dp(8) }
        })
        staticBadge.addView(TextView(this).apply {
            text = "Meta copyright form"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })

        val spacerTop = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.MATCH_PARENT, 1f)
        }
        topRow.addView(staticBadge)
        topRow.addView(spacerTop)
        topRow.addView(circleButton("←", lightGlass = false) {
            currentMode = ScreenMode.HOME
            renderScreen()
        })
        topBarHost.addView(topRow)

        val midSpacer = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }

        val strikeCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPill(Color.parseColor("#990F172A"), Color.parseColor("#8838BDF8"), 24)
            setPadding(dp(16), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(24) }
            setOnClickListener {
                currentMode = ScreenMode.COPYRIGHT_FORM
                renderScreen()
            }
        }

        strikeCard.addView(TextView(this).apply {
            text = "\uF8FF"
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#CC020617"), Color.parseColor("#55FFFFFF"), 14)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(14) }
        })
        strikeCard.addView(TextView(this).apply {
            text = "Meta Copyright Strike"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        strikeCard.addView(TextView(this).apply {
            text = "›"
            textSize = 24f
            setTextColor(Color.parseColor("#93C5FD"))
        })

        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        val quickItems = listOf(
            Triple("📈", "Monitoring", ScreenMode.MONITORING),
            Triple("✉", "Email", ScreenMode.PROTON_MAIL),
            Triple("🗄", "Proxy", null),
            Triple("📄", "Text Generator", ScreenMode.TEXT_GENERATOR)
        )

        quickItems.forEachIndexed { idx, (icon, label, target) ->
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                background = glassPill(Color.parseColor("#880F172A"), Color.parseColor("#6638BDF8"), 18)
                setPadding(dp(6), dp(12), dp(6), dp(12))
                layoutParams = LinearLayout.LayoutParams(0, dp(76), 1f).apply {
                    if (idx < quickItems.lastIndex) rightMargin = dp(8)
                }
                setOnClickListener {
                    if (target != null) {
                        currentMode = target
                        renderScreen()
                    } else {
                        showProxyStatusDialog()
                    }
                }
            }
            box.addView(TextView(this).apply {
                text = icon
                textSize = 18f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#38BDF8"))
            })
            box.addView(TextView(this).apply {
                text = label
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            })
            bottomRow.addView(box)
        }

        contentContainer.addView(midSpacer)
        contentContainer.addView(strikeCard)
        contentContainer.addView(bottomRow)
    }

    private fun buildWebViewTopBar(showSwitchToProton: Boolean, showSwitchToForm: Boolean): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }.apply {
            addView(Button(this@MainActivity).apply {
                text = "Back to Home"
                isAllCaps = false
                setTextColor(Color.WHITE)
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                background = glassPill(Color.parseColor("#CC0F172A"), Color.parseColor("#6638BDF8"), 16)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener {
                    currentMode = ScreenMode.HOME
                    renderScreen()
                }
            })

            if (showSwitchToProton) {
                addView(Button(this@MainActivity).apply {
                    text = "Switch to Proton Mail"
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    background = glassPill(Color.parseColor("#CC1D4ED8"), Color.parseColor("#8893C5FD"), 16)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(8) }
                    setOnClickListener {
                        currentMode = ScreenMode.PROTON_MAIL
                        renderScreen()
                    }
                })
            }

            if (showSwitchToForm) {
                addView(Button(this@MainActivity).apply {
                    text = "Switch to Meta Copyright"
                    isAllCaps = false
                    setTextColor(Color.WHITE)
                    textSize = 13f
                    typeface = Typeface.DEFAULT_BOLD
                    background = glassPill(Color.parseColor("#CC1E293B"), Color.parseColor("#6638BDF8"), 16)
                    setPadding(dp(12), dp(8), dp(12), dp(8))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { leftMargin = dp(8) }
                    setOnClickListener {
                        currentMode = ScreenMode.COPYRIGHT_FORM
                        renderScreen()
                    }
                })
            }
        }
    }

    private fun ensureWebView(existing: WebView?, isProton: Boolean): WebView {
        if (existing != null) return existing
        val wv = WebView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            settings.apply {
                javaScriptEnabled = true
                domStorageEnabled = true
                databaseEnabled = true
                loadWithOverviewMode = true
                useWideViewPort = true
                mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            }
            CookieManager.getInstance().setAcceptCookie(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
            }
            webChromeClient = WebChromeClient()
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    super.onPageFinished(view, url)
                    if (isProton) {
                        val lower = url.orEmpty().lowercase()
                        if (lower.contains("/mail") || lower.contains("inbox") || lower.contains("proton.me/u/")) {
                            isProtonLoggedIn = true
                            prefs.edit().putBoolean("proton_logged_in", true).apply()
                            if (currentMode == ScreenMode.PROTON_MAIL) {
                                topBarHost.removeAllViews()
                                topBarHost.addView(buildWebViewTopBar(showSwitchToProton = false, showSwitchToForm = false))
                            }
                        }
                    }
                }

                override fun onReceivedSslError(view: WebView?, handler: SslErrorHandler?, error: SslError?) {
                    handler?.cancel()
                }
            }
        }
        stageFrame.addView(wv)
        return wv
    }

    private fun openMetaCopyrightWebView() {
        nativeScrollView.visibility = View.GONE
        topBarHost.addView(
            buildWebViewTopBar(
                showSwitchToProton = isProtonLoggedIn,
                showSwitchToForm = false
            )
        )
        val wv = ensureWebView(metaFormWebView, isProton = false)
        metaFormWebView = wv
        wv.visibility = View.VISIBLE
        if (wv.url.isNullOrBlank()) {
            wv.loadUrl(META_COPYRIGHT_URL)
        }
    }

    private fun openProtonMailWebView() {
        nativeScrollView.visibility = View.GONE
        topBarHost.addView(
            buildWebViewTopBar(
                showSwitchToProton = false,
                showSwitchToForm = false
            )
        )
        val wv = ensureWebView(protonMailWebView, isProton = true)
        protonMailWebView = wv
        wv.visibility = View.VISIBLE
        if (wv.url.isNullOrBlank()) {
            wv.loadUrl(PROTON_MAIL_URL)
        }
    }
        private fun getSampleUsers(): List<JSONObject> {
        val ownUsername = prefs.getString("user_username", "uyrerare").orEmpty().ifBlank { "uyrerare" }
        val ownName = prefs.getString("user_display_name", "Aayu").orEmpty().ifBlank { "Aayu" }
        val ownBio = prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty()
        val ownLikes = prefs.getInt("user_likes", 34)
        val ownDeals = prefs.getInt("user_deals", 3)

        val list = mutableListOf(
            JSONObject()
                .put("key", "self")
                .put("username", ownUsername)
                .put("name", ownName)
                .put("bio", ownBio)
                .put("stories", 0)
                .put("likes", ownLikes)
                .put("deals", ownDeals)
                .put("bans", 12)
                .put("unbans", 9)
                .put("verified", true),
            JSONObject()
                .put("key", "meta_king")
                .put("username", "meta_king")
                .put("name", "Meta King")
                .put("bio", "Copyright & Account Specialist")
                .put("stories", 4)
                .put("likes", 1250)
                .put("deals", 48)
                .put("bans", 85)
                .put("unbans", 62)
                .put("verified", true),
            JSONObject()
                .put("key", "shadow_pro")
                .put("username", "shadowpro")
                .put("name", "Shadow Pro")
                .put("bio", "Trusted Escrow & Recovery")
                .put("stories", 2)
                .put("likes", 980)
                .put("deals", 41)
                .put("bans", 74)
                .put("unbans", 59)
                .put("verified", true),
            JSONObject()
                .put("key", "anime_soul")
                .put("username", "anime_soul")
                .put("name", "Anime Soul")
                .put("bio", "Fast Deal & Monitoring")
                .put("stories", 1)
                .put("likes", 640)
                .put("deals", 29)
                .put("bans", 52)
                .put("unbans", 40)
                .put("verified", true)
        )
        return list
    }

    private fun renderProfileScreen() {
        contentContainer.gravity = Gravity.TOP
        val targetKey = viewedProfileUserKey ?: "self"
        val isOwnProfile = targetKey == "self"
        val user = getSampleUsers().firstOrNull { it.optString("key") == targetKey } ?: getSampleUsers().first()

        val username = user.optString("username", "uyrerare")
        val displayName = user.optString("name", "Aayu")
        val bio = user.optString("bio", "Just tryin to DISAPPEAR!!")
        val storiesCount = user.optInt("stories", 0)
        val likesCount = user.optInt("likes", 34)
        val dealsCount = user.optInt("deals", 3)

        topBarHost.addView(buildTopHeaderForMainTabs(username, lightGlass = true) {
            if (isOwnProfile) {
                currentMode = ScreenMode.EDIT_PROFILE
                renderScreen()
            } else {
                showHomePlusMenu()
            }
        })

        val headerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        val avatarView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.CENTER_CROP
            background = glassPill(Color.parseColor("#E6FFFFFF"), Color.parseColor("#FFFFFFFF"), 46)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(92), dp(92)).apply { rightMargin = dp(14) }
            val savedAvatar = prefs.getString("user_avatar_uri", "").orEmpty()
            val pfpRes = resolveDrawableId("ic_default_pfp", "bg_profile_pink")
            if (isOwnProfile && savedAvatar.isNotBlank()) {
                try {
                    setImageURI(Uri.parse(savedAvatar))
                } catch (_: Exception) {
                    if (pfpRes != 0) setImageResource(pfpRes)
                }
            } else if (pfpRes != 0) {
                setImageResource(pfpRes)
            }
        }

        val statsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        statsCol.addView(TextView(this).apply {
            text = displayName
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })

        val numbersRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        listOf(storiesCount to "Stories", likesCount to "Like", dealsCount to "Deals").forEach { (num, lbl) ->
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            box.addView(TextView(this).apply {
                text = num.toString()
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#0F172A"))
            })
            box.addView(TextView(this).apply {
                text = lbl
                textSize = 13f
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#1E293B"))
            })
            numbersRow.addView(box)
        }
        statsCol.addView(numbersRow)

        headerRow.addView(avatarView)
        headerRow.addView(statsCol)
        contentContainer.addView(headerRow)

        contentContainer.addView(TextView(this).apply {
            text = bio
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10); bottomMargin = dp(12) }
        })

        contentContainer.addView(Button(this).apply {
            text = if (isOwnProfile) "Edit Profile" else "Like"
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            background = glassPill(Color.parseColor("#4F6BFF"), Color.parseColor("#818CF8"), 18)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
            setOnClickListener {
                if (isOwnProfile) {
                    currentMode = ScreenMode.EDIT_PROFILE
                    renderScreen()
                } else {
                    val nextLikes = prefs.getInt("peer_likes_${user.optString("key")}", likesCount) + 1
                    prefs.edit().putInt("peer_likes_${user.optString("key")}", nextLikes).apply()
                    Toast.makeText(this@MainActivity, "Liked @$username", Toast.LENGTH_SHORT).show()
                }
            }
        })

        val tabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(18) }
        }

        tabsRow.addView(Button(this).apply {
            text = "▦  Stories"
            isAllCaps = false
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = glassPill(Color.parseColor("#D9F8FAFC"), Color.parseColor("#FFFFFF"), 20)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) }
            setOnClickListener {
                Toast.makeText(this@MainActivity, "Stories ($storiesCount)", Toast.LENGTH_SHORT).show()
            }
        })

        tabsRow.addView(Button(this).apply {
            text = "🎁  Gifts"
            isAllCaps = false
            setTextColor(Color.parseColor("#0F172A"))
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            background = glassPill(Color.parseColor("#D9F8FAFC"), Color.parseColor("#FFFFFF"), 20)
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(6) }
            setOnClickListener {
                Toast.makeText(this@MainActivity, "Gifts are under maintenance", Toast.LENGTH_SHORT).show()
            }
        })
        contentContainer.addView(tabsRow)

        val emptyBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(10); bottomMargin = dp(12) }
        }
        emptyBox.addView(TextView(this).apply {
            text = "📷"
            textSize = 28f
            gravity = Gravity.CENTER
            background = glassPill(Color.parseColor("#66FFFFFF"), Color.parseColor("#0F172A"), 44)
            layoutParams = LinearLayout.LayoutParams(dp(88), dp(88)).apply { bottomMargin = dp(10) }
        })
        emptyBox.addView(TextView(this).apply {
            text = "No stories yet"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        })
        contentContainer.addView(emptyBox)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun renderEditProfileScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(circleButton("←", lightGlass = true) {
                currentMode = ScreenMode.PROFILE
                renderScreen()
            })
            addView(TextView(this@MainActivity).apply {
                text = "Edit Profile"
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#0F172A"))
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        })

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#E6FFFFFF"), Color.parseColor("#FFFFFF"), 24)
            setPadding(dp(16), dp(18), dp(16), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val nameInput = styledInput("Name (1 to 20 chars)")
        val userInput = styledInput("Username (5 to 20 chars)")
        val bioInput = styledInput("Bio")

        nameInput.setText(prefs.getString("user_display_name", "Aayu").orEmpty())
        userInput.setText(prefs.getString("user_username", "uyrerare").orEmpty())
        bioInput.setText(prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty())

        card.addView(Button(this).apply {
            text = "Change Profile Picture (PFP)"
            isAllCaps = false
            setTextColor(Color.parseColor("#0F172A"))
            background = glassPill(Color.parseColor("#F1F5F9"), Color.parseColor("#CBD5E1"), 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            setOnClickListener {
                val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                @Suppress("DEPRECATION")
                startActivityForResult(intent, REQ_PICK_AVATAR_MEDIA)
            }
        })
        card.addView(nameInput)
        card.addView(userInput)
        card.addView(bioInput)
        card.addView(primaryActionButton("Save Changes") {
            val (nameOk, cleanName) = validateDisplayName(nameInput.text?.toString().orEmpty())
            if (!nameOk) {
                Toast.makeText(this, cleanName, Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            val (userOk, cleanUser) = validateUsername(userInput.text?.toString().orEmpty())
            if (!userOk) {
                Toast.makeText(this, cleanUser, Toast.LENGTH_SHORT).show()
                return@primaryActionButton
            }
            val bioText = bioInput.text?.toString()?.trim().orEmpty()
            prefs.edit()
                .putString("user_display_name", cleanName)
                .putString("user_username", cleanUser)
                .putString("user_bio", bioText)
                .apply()
            Toast.makeText(this, "Profile updated", Toast.LENGTH_SHORT).show()
            currentMode = ScreenMode.PROFILE
            renderScreen()
        })

        contentContainer.addView(card)
    }
        private fun renderSearchScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Search", lightGlass = false) {
            showHomePlusMenu()
        })

        val searchBox = EditText(this).apply {
            hint = "Search username..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 15f
            setSingleLine(true)
            background = glassPill(Color.parseColor("#881E293B"), Color.parseColor("#6694A3B8"), 22)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10); bottomMargin = dp(12) }
        }

        val resultsColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        fun populateResults(queryText: String) {
            resultsColumn.removeAllViews()
            val q = queryText.trim().lowercase().removePrefix("@")
            val matches = getSampleUsers().filter { u ->
                val uname = u.optString("username").lowercase()
                val dname = u.optString("name").lowercase()
                q.isEmpty() || uname.contains(q) || dname.contains(q)
            }
            matches.forEach { u ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = glassPill(Color.parseColor("#880F172A"), Color.parseColor("#44CBD5E1"), 18)
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                    setOnClickListener {
                        viewedProfileUserKey = u.optString("key")
                        currentMode = ScreenMode.PROFILE
                        renderScreen()
                    }
                }
                row.addView(TextView(this).apply {
                    text = "@${u.optString("username")}"
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                })
                row.addView(TextView(this).apply {
                    text = u.optString("name")
                    textSize = 13f
                    setTextColor(Color.parseColor("#CBD5E1"))
                })
                resultsColumn.addView(row)
            }
        }

        searchBox.addTextChangedListener(object : android.text.TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                populateResults(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: android.text.Editable?) = Unit
        })

        populateResults("")
        contentContainer.addView(searchBox)
        contentContainer.addView(resultsColumn)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun getCompletedLeaderboardEntries(): List<JSONObject> {
        val completedArr = JSONArray(prefs.getString("completed_monitoring_events", "[]"))
        val extraDeals = mutableMapOf<String, Int>()
        val extraBans = mutableMapOf<String, Int>()
        val extraUnbans = mutableMapOf<String, Int>()

        for (i in 0 until completedArr.length()) {
            val ev = completedArr.optJSONObject(i) ?: continue
            if (ev.optString("status") != "COMPLETED") continue
            val uk = ev.optString("user_key", "self")
            when (ev.optString("category")) {
                "DEAL" -> extraDeals[uk] = (extraDeals[uk] ?: 0) + 1
                "BAN" -> extraBans[uk] = (extraBans[uk] ?: 0) + 1
                "UNBAN" -> extraUnbans[uk] = (extraUnbans[uk] ?: 0) + 1
            }
        }

        return getSampleUsers().map { u ->
            val key = u.optString("key")
            val deals = u.optInt("deals", 0) + (extraDeals[key] ?: 0)
            val bans = u.optInt("bans", 0) + (extraBans[key] ?: 0)
            val unbans = u.optInt("unbans", 0) + (extraUnbans[key] ?: 0)
            val metricValue = when (selectedLeaderboardFilter) {
                "DEALS" -> deals
                "BANS" -> bans
                "UNBANS" -> unbans
                else -> deals + bans + unbans
            }
            JSONObject()
                .put("key", key)
                .put("username", u.optString("username"))
                .put("name", u.optString("name"))
                .put("deals", deals)
                .put("bans", bans)
                .put("unbans", unbans)
                .put("score", metricValue)
        }.sortedByDescending { it.optInt("score", 0) }
    }

    private fun renderLeaderboardScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(circleButton("‹", lightGlass = true) {
                currentMode = ScreenMode.HOME
                renderScreen()
            })
            addView(TextView(this@MainActivity).apply {
                text = "Profiles"
                textSize = 20f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    leftMargin = dp(12)
                }
            })
            addView(Button(this@MainActivity).apply {
                text = "⧃  Filter"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#88CBD5E1"), Color.parseColor("#FFFFFFFF"), 20)
                setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener {
                    val filters = arrayOf("ALL", "DEALS", "BANS", "UNBANS")
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("Leaderboard Category")
                        .setItems(filters) { _, idx ->
                            selectedLeaderboardFilter = filters[idx]
                            renderScreen()
                        }
                        .show()
                }
            })
        })

        val ranked = getCompletedLeaderboardEntries()
        ranked.forEachIndexed { index, item ->
            val rank = index + 1
            val isTopOne = rank == 1
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPill(
                    if (isTopOne) Color.parseColor("#9993C5FD") else Color.parseColor("#88CBD5E1"),
                    if (isTopOne) Color.parseColor("#FFFFFFFF") else Color.parseColor("#CCFFFFFF"),
                    22
                )
                setPadding(dp(12), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = if (isTopOne) dp(14) else dp(8) }
                setOnClickListener {
                    viewedProfileUserKey = item.optString("key")
                    currentMode = ScreenMode.PROFILE
                    renderScreen()
                }
            }

            card.addView(TextView(this).apply {
                text = if (isTopOne) "👑 $rank" else rank.toString()
                textSize = if (isTopOne) 15f else 17f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#55FFFFFF"), Color.parseColor("#99FFFFFF"), 14)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(10) }
            })

            val nameCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            nameCol.addView(TextView(this).apply {
                text = "${item.optString("name")} ☑"
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            nameCol.addView(TextView(this).apply {
                text = "@${item.optString("username")}"
                textSize = 13f
                setTextColor(Color.parseColor("#E2E8F0"))
            })

            card.addView(nameCol)
            card.addView(TextView(this).apply {
                text = "★ ${item.optInt("score", 0)}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            contentContainer.addView(card)
        }
    }

    private fun recordCompletedMonitoringEvent(targetUsername: String, category: String, durationText: String) {
        val cleanTarget = targetUsername.trim().removePrefix("@").ifBlank { "account_target" }
        val completedArr = JSONArray(prefs.getString("completed_monitoring_events", "[]"))
        completedArr.put(
            JSONObject()
                .put("user_key", "self")
                .put("username", cleanTarget)
                .put("category", category)
                .put("status", "COMPLETED")
                .put("time_taken", durationText)
                .put("ts", System.currentTimeMillis())
        )
        prefs.edit().putString("completed_monitoring_events", completedArr.toString()).apply()

        val labelAction = if (category == "UNBAN") "unbanned" else "banned"
        val alertMsg = "Account has been $labelAction\nUsername: @$cleanTarget\nTime taken: $durationText"
        Toast.makeText(this, alertMsg, Toast.LENGTH_LONG).show()
        AlertDialog.Builder(this)
            .setTitle("Monitoring Complete")
            .setMessage(alertMsg)
            .setPositiveButton("OK", null)
            .show()
    }

    private fun renderMonitoringScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(circleButton("←", lightGlass = false) {
                currentMode = ScreenMode.BLUE_HUB
                renderScreen()
            })
            addView(TextView(this@MainActivity).apply {
                text = "Monitoring"
                textSize = 19f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        })

        val targetInput = styledInput("Enter target username (e.g. @creator_page)")
        val durationInput = styledInput("Time taken (e.g. 14m 20s)")
        durationInput.setText("12m 30s")

        contentContainer.addView(targetInput)
        contentContainer.addView(durationInput)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        btnRow.addView(Button(this).apply {
            text = "Mark Ban Completed"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#991E293B"), Color.parseColor("#66EF4444"), 16)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { rightMargin = dp(6) }
            setOnClickListener {
                recordCompletedMonitoringEvent(
                    targetInput.text?.toString().orEmpty(),
                    "BAN",
                    durationInput.text?.toString()?.trim().orEmpty().ifBlank { "10m 00s" }
                )
            }
        })

        btnRow.addView(Button(this).apply {
            text = "Mark Unban Completed"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#991E293B"), Color.parseColor("#6622C55E"), 16)
            layoutParams = LinearLayout.LayoutParams(0, dp(46), 1f).apply { leftMargin = dp(6) }
            setOnClickListener {
                recordCompletedMonitoringEvent(
                    targetInput.text?.toString().orEmpty(),
                    "UNBAN",
                    durationInput.text?.toString()?.trim().orEmpty().ifBlank { "10m 00s" }
                )
            }
        })

        contentContainer.addView(btnRow)
        contentContainer.addView(buildFloatingBottomNav())
    }
        private fun getChatStore(): JSONObject {
        val raw = prefs.getString("mm_chat_store", "").orEmpty()
        if (raw.isBlank()) {
            val init = JSONObject()
                .put("active_peer", "shadowpro")
                .put("deal_group_active", false)
                .put("deal_group_title", "MM deal")
                .put("deal_stage", "NONE")
                .put("deal_amount", "")
                .put("peer_joined", false)
                .put("messages", JSONArray().apply {
                    put(JSONObject().put("sender", "shadowpro").put("text", "Hey, ready for the deal? Type /group in chat to generate deal link."))
                })
            prefs.edit().putString("mm_chat_store", init.toString()).apply()
            return init
        }
        return JSONObject(raw)
    }

    private fun saveChatStore(obj: JSONObject) {
        prefs.edit().putString("mm_chat_store", obj.toString()).apply()
    }

    private fun appendChatMessage(store: JSONObject, sender: String, text: String, isQrCard: Boolean = false) {
        val msgs = store.optJSONArray("messages") ?: JSONArray()
        msgs.put(
            JSONObject()
                .put("sender", sender)
                .put("text", text)
                .put("is_qr", isQrCard)
                .put("ts", System.currentTimeMillis())
        )
        store.put("messages", msgs)
    }

    private fun notifyAdminEvent(title: String, detail: String) {
        val alerts = JSONArray(prefs.getString("admin_notifications", "[]"))
        alerts.put(
            JSONObject()
                .put("title", title)
                .put("detail", detail)
                .put("ts", System.currentTimeMillis())
        )
        prefs.edit().putString("admin_notifications", alerts.toString()).apply()
        Toast.makeText(this, "Admin Alert: $title", Toast.LENGTH_SHORT).show()
        AlertDialog.Builder(this)
            .setTitle("Admin Notification")
            .setMessage("$title\n\n$detail")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun handleChatInputCommand(rawInput: String) {
        val text = rawInput.trim()
        if (text.isEmpty()) return
        val store = getChatStore()
        val peer = store.optString("active_peer", "shadowpro")
        val groupActive = store.optBoolean("deal_group_active", false)
        val stage = store.optString("deal_stage", "NONE")

        if (text.equals("/group", ignoreCase = true)) {
            if (peer.isBlank()) {
                Toast.makeText(this, "/group only works inside a 1-on-1 user chat", Toast.LENGTH_SHORT).show()
                return
            }
            val link = "https://metacopyright.app/mm/join?peer=$peer"
            appendChatMessage(store, "self", "/group")
            appendChatMessage(
                store,
                "system",
                "MM Deal Link generated for you & @$peer:\n$link\n(Tap 'Both Joined' above when both join)"
            )
            store.put("deal_link_ready", true)
            saveChatStore(store)
            renderScreen()
            return
        }

        appendChatMessage(store, "self", text)

        if (groupActive) {
            when (stage) {
                "AWAIT_DETAILS" -> {
                    val foundHandles = Regex("@?[A-Za-z0-9_.]{3,20}").findAll(text).map { it.value }.toList()
                    if (foundHandles.size >= 2) {
                        store.put("deal_stage", "AWAIT_AMOUNT")
                        appendChatMessage(store, "mm_bot", "Enter your deal ammount")
                    } else {
                        appendChatMessage(
                            store,
                            "mm_bot",
                            "Please send both buyer & seller usernames in your deal details."
                        )
                    }
                }

                "AWAIT_AMOUNT" -> {
                    val cleanAmount = text.replace(Regex("[^0-9.]"), "")
                    if (cleanAmount.isBlank()) {
                        appendChatMessage(store, "mm_bot", "Enter your deal ammount")
                    } else {
                        val updatedTitle = "MM deal || $cleanAmount"
                        store.put("deal_amount", cleanAmount)
                        store.put("deal_group_title", updatedTitle)
                        store.put("deal_stage", "AWAIT_PAYMENT_SS")
                        appendChatMessage(
                            store,
                            "mm_bot",
                            "[QR CODE: MM-PAY-$cleanAmount]\npay $cleanAmount and send ss",
                            isQrCard = true
                        )
                    }
                }

                "AWAIT_PAYMENT_SS" -> {
                    if (text.contains("ss", ignoreCase = true) ||
                        text.contains("screenshot", ignoreCase = true) ||
                        text.contains("paid", ignoreCase = true) ||
                        text.contains("http", ignoreCase = true)
                    ) {
                        store.put("deal_stage", "PENDING_ADMIN_REVIEW")
                        notifyAdminEvent(
                            "Payment Screenshot Submitted",
                            "Group: ${store.optString("deal_group_title")}\nProof: $text\nAnalyze chat & approve to continue deal."
                        )
                        AlertDialog.Builder(this)
                            .setTitle("Admin Analysis")
                            .setMessage("Payment SS received for ${store.optString("deal_group_title")}. Approve to send 'you can continue your deal'?")
                            .setPositiveButton("Approve & Continue") { _, _ ->
                                val s2 = getChatStore()
                                s2.put("deal_stage", "ACTIVE_DEAL")
                                appendChatMessage(s2, "mm_bot", "you can continue your deal")
                                saveChatStore(s2)
                                renderScreen()
                            }
                            .setNegativeButton("Hold", null)
                            .show()
                    }
                }

                else -> Unit
            }
        }

        if (text.equals("/Release", ignoreCase = true)) {
            appendChatMessage(store, "mm_bot", "send qr")
            notifyAdminEvent(
                "/Release Requested",
                "Group: ${store.optString("deal_group_title")}\nBuyer requested release. Analyze chat and release payment to seller."
            )
        } else if (text.equals("/Support", ignoreCase = true)) {
            appendChatMessage(store, "system", "Support summoned in chat.")
            notifyAdminEvent(
                "/Support Triggered",
                "User requested middleman support in ${store.optString("deal_group_title", "chat")}."
            )
        }

        saveChatStore(store)
        renderScreen()
    }

    private fun renderChatScreen() {
        contentContainer.gravity = Gravity.TOP
        val store = getChatStore()
        val groupActive = store.optBoolean("deal_group_active", false)
        val headerTitle = if (groupActive) {
            store.optString("deal_group_title", "MM deal")
        } else {
            "Chats (@${store.optString("active_peer", "shadowpro")})"
        }

        topBarHost.addView(buildTopHeaderForMainTabs(headerTitle, lightGlass = false) {
            showHomePlusMenu()
        })

        val peerBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }

        listOf("shadowpro", "meta_king", "anime_soul").forEach { peerName ->
            peerBar.addView(Button(this).apply {
                text = "@$peerName"
                isAllCaps = false
                textSize = 11f
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#881E293B"), Color.parseColor("#6694A3B8"), 14)
                setPadding(dp(8), dp(4), dp(8), dp(4))
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) }
                setOnClickListener {
                    val s = getChatStore()
                    s.put("active_peer", peerName)
                    s.put("deal_group_active", false)
                    s.put("deal_stage", "NONE")
                    saveChatStore(s)
                    renderScreen()
                }
            })
        }

        if (store.optBoolean("deal_link_ready", false) && !groupActive) {
            peerBar.addView(Button(this).apply {
                text = "Both Joined"
                isAllCaps = false
                textSize = 11f
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#AA1D4ED8"), Color.parseColor("#93C5FD"), 14)
                setPadding(dp(8), dp(4), dp(8), dp(4))
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f)
                setOnClickListener {
                    val s = getChatStore()
                    s.put("deal_group_active", true)
                    s.put("deal_group_title", "MM deal")
                    s.put("deal_stage", "AWAIT_DETAILS")
                    appendChatMessage(
                        s,
                        "mm_bot",
                        "Send your deal details like\nWho's buyer\nWho's seller\nDeal about -"
                    )
                    saveChatStore(s)
                    renderScreen()
                }
            })
        }
        contentContainer.addView(peerBar)

        val msgs = store.optJSONArray("messages") ?: JSONArray()
        for (i in 0 until msgs.length()) {
            val m = msgs.optJSONObject(i) ?: continue
            val sender = m.optString("sender")
            val body = m.optString("text")
            val isSelf = sender == "self"
            val bubble = TextView(this).apply {
                text = if (isSelf) "You: $body" else body
                textSize = 14f
                setTextColor(Color.WHITE)
                background = glassPill(
                    if (isSelf) Color.parseColor("#AA1E3A8A") else Color.parseColor("#990F172A"),
                    Color.parseColor("#6694A3B8"),
                    16
                )
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            contentContainer.addView(bubble)
        }

        val cmdInput = styledInput("Type message, /group, /Release or /Support...")
        val sendBtn = primaryActionButton("Send") {
            handleChatInputCommand(cmdInput.text?.toString().orEmpty())
        }

        contentContainer.addView(cmdInput)
        contentContainer.addView(sendBtn)
        contentContainer.addView(buildFloatingBottomNav())
    }
        private fun showProxyStatusDialog() {
        AlertDialog.Builder(this)
            .setTitle("Proxy Status")
            .setMessage("Direct WebView connection active.\nNo external proxy override applied.")
            .setPositiveButton("OK", null)
            .show()
    }

    private fun buildCopyrightTemplates(): List<String> {
        val openings = listOf(
            "Formal notice is hereby submitted regarding unauthorized duplication and distribution of protected creative material across digital channels.",
            "This statement serves as a clear copyright notice concerning unlicensed reproduction and reposting of original works without permission.",
            "Original visual, written, and media assets referenced in this claim are protected by copyright and remain under exclusive ownership.",
            "Unauthorized use, republication, or re-upload of protected content undermines original authorship and distribution rights.",
            "A clear copyright concern is raised here regarding uncredited reuse and public display of protected creative work."
        )
        val bodyLines = listOf(
            "Every frame, layout, caption structure, and visual composition in original releases represents dedicated creative effort.",
            "No license, assignment, or permission was granted to copy, mirror, or redistribute the protected work in whole or in part.",
            "Repeated reposting without authorization creates confusion regarding source authenticity and rightful ownership.",
            "Original creation timestamps, editing records, and production files support exclusive rights over the material.",
            "Modifying colors, cropping borders, adding overlays, or re-encoding media does not remove underlying copyright protection.",
            "Distribution through third-party accounts or secondary pages without consent remains a direct infringement issue.",
            "Proper attribution alone does not replace explicit authorization when full works or substantial portions are reproduced.",
            "Protecting original creators requires timely action against unapproved copying across social and web platforms.",
            "All rights reserved over the original text, artwork, audio-visual arrangement, and accompanying creative elements.",
            "Unlicensed circulation harms the original publication and deprives the creator of control over their work.",
            "Each item covered by this notice originates from independent creative production rather than public domain material.",
            "Fair dealing or exception claims do not apply where entire works are reposted for engagement or reach.",
            "Consistent enforcement helps maintain a fair environment where creators can publish without unauthorized replication.",
            "Any re-upload made without prior written consent conflicts with standard copyright protection principles.",
            "The material at issue was created for official release and was never cleared for open re-distribution."
        )
        val closings = listOf(
            "Prompt removal of the infringing material and prevention of future unauthorized copies are requested accordingly.",
            "Please take appropriate action to address the unauthorized reproduction and preserve rightful creator protection.",
            "This notice is provided to document the infringement clearly and request timely removal of the unauthorized copy.",
            "Full compliance through removal of the unapproved upload is requested to resolve this copyright matter cleanly."
        )

        val list = mutableListOf<String>()
        for (idx in 0 until 35) {
            val sb = StringBuilder()
            sb.append("Copyright Notice #").append(idx + 1).append("\n")
            val opener = openings[idx % openings.size]
            val closer = closings[idx % closings.size]
            var lineCount = 1

            val openerChunks = opener.split(". ").filter { it.isNotBlank() }
            for (chunk in openerChunks) {
                val sentence = if (chunk.endsWith(".")) chunk else "$chunk."
                sb.append(sentence).append("\n")
                lineCount++
            }

            var bIdx = idx
            while (lineCount < 54) {
                val rawLine = bodyLines[bIdx % bodyLines.size]
                sb.append(rawLine).append("\n")
                lineCount++
                bIdx++
            }

            sb.append(closer).append("\n")
            list.add(sb.toString().trimEnd())
        }
        return list
    }

    private fun renderTextGeneratorScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            addView(circleButton("←", lightGlass = false) {
                currentMode = ScreenMode.BLUE_HUB
                renderScreen()
            })
            addView(TextView(this@MainActivity).apply {
                text = "Text Generator (35 Texts)"
                textSize = 18f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        })

        val templates = buildCopyrightTemplates()
        templates.forEachIndexed { index, textBlock ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPill(Color.parseColor("#990F172A"), Color.parseColor("#6638BDF8"), 18)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(10) }
            }

            val lineTotal = textBlock.lines().size
            card.addView(TextView(this).apply {
                text = "Template ${index + 1}  •  $lineTotal lines"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#38BDF8"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            })

            card.addView(TextView(this).apply {
                text = textBlock
                textSize = 12f
                maxLines = 8
                ellipsize = TextUtils.TruncateAt.END
                setTextColor(Color.parseColor("#E2E8F0"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            })

            card.addView(Button(this).apply {
                text = "Copy Full Text"
                isAllCaps = false
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#CC1D4ED8"), Color.parseColor("#93C5FD"), 14)
                setOnClickListener {
                    val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Copyright Text ${index + 1}", textBlock))
                    Toast.makeText(this@MainActivity, "Copied Template ${index + 1}", Toast.LENGTH_SHORT).show()
                }
            })

            contentContainer.addView(card)
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data?.data == null) return
        val uri: Uri = data.data!!

        try {
            contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: Exception) {
        }

        when (requestCode) {
            REQ_PICK_STORY_MEDIA -> {
                val mime = contentResolver.getType(uri).orEmpty()
                if (mime.startsWith("video/")) {
                    val durationMs = getVideoDurationMs(uri)
                    if (durationMs > MAX_STORY_VIDEO_MS) {
                        Toast.makeText(
                            this,
                            "Video exceeds 10 minutes limit. Please select a video up to 10 minutes.",
                            Toast.LENGTH_LONG
                        ).show()
                        return
                    }
                }
                val storiesArr = JSONArray(prefs.getString("user_stories", "[]"))
                storiesArr.put(
                    JSONObject()
                        .put("uri", uri.toString())
                        .put("type", if (mime.startsWith("video/")) "video" else "image")
                        .put("ts", System.currentTimeMillis())
                )
                prefs.edit().putString("user_stories", storiesArr.toString()).apply()
                Toast.makeText(this, "Story posted to your profile", Toast.LENGTH_SHORT).show()
            }

            REQ_PICK_AVATAR_MEDIA -> {
                prefs.edit().putString("user_avatar_uri", uri.toString()).apply()
                Toast.makeText(this, "Profile picture updated", Toast.LENGTH_SHORT).show()
                if (currentMode == ScreenMode.EDIT_PROFILE || currentMode == ScreenMode.PROFILE) {
                    renderScreen()
                }
            }
        }
    }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> {
                val wv = metaFormWebView
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                    return
                }
                currentMode = ScreenMode.HOME
                renderScreen()
            }
            ScreenMode.PROTON_MAIL -> {
                val wv = protonMailWebView
                if (wv != null && wv.canGoBack()) {
                    wv.goBack()
                    return
                }
                currentMode = ScreenMode.HOME
                renderScreen()
            }
            ScreenMode.BLUE_HUB,
            ScreenMode.LEADERBOARD,
            ScreenMode.TEXT_GENERATOR -> {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
            ScreenMode.EDIT_PROFILE -> {
                currentMode = ScreenMode.PROFILE
                renderScreen()
            }
            ScreenMode.LOGIN,
            ScreenMode.ONBOARD_USERNAME,
            ScreenMode.ONBOARD_NAME -> {
                @Suppress("DEPRECATION")
                super.onBackPressed()
            }
            else -> {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        }
    }
}
