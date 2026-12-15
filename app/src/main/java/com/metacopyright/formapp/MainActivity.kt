package com.metacopyright.formapp

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.util.Patterns
import android.view.Gravity
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.setMargins

enum class AppScreen {
    AUTH,
    HOME,
    REELS,
    CHAT,
    CHAT_THREAD,
    SEARCH,
    PROFILE,
    BLUE_SWORD,
    PROTON_MAIL,
    COPYRIGHT_FORM,
    COPYRIGHT_TEXTS,
    MONITORING,
    LEADERBOARD
}

enum class ScreenWallpaperTheme(
    val drawableName: String,
    val fallbackDrawableName: String,
    val isLightSurface: Boolean,
    val primaryText: Int,
    val secondaryText: Int,
    val accentColor: Int,
    val glassFill: Int,
    val glassStroke: Int
) {
    HOME_SILK_CROSS(
        drawableName = "bg_home_silk_cross",
        fallbackDrawableName = "bg_custom_wall",
        isLightSurface = true,
        primaryText = Color.parseColor("#0F172A"),
        secondaryText = Color.parseColor("#475569"),
        accentColor = Color.parseColor("#111827"),
        glassFill = Color.parseColor("#B8FFFFFF"),
        glassStroke = Color.parseColor("#E0FFFFFF")
    ),
    PROFILE_ROSE_GLASS(
        drawableName = "bg_profile_pink",
        fallbackDrawableName = "bg_custom_wall",
        isLightSurface = true,
        primaryText = Color.parseColor("#18181B"),
        secondaryText = Color.parseColor("#3F3F46"),
        accentColor = Color.parseColor("#3B5BFF"),
        glassFill = Color.parseColor("#A6FFF5F8"),
        glassStroke = Color.parseColor("#E6FFFFFF")
    ),
    SEARCH_OBSIDIAN_VORTEX(
        drawableName = "bg_search_dark",
        fallbackDrawableName = "castle_bg",
        isLightSurface = false,
        primaryText = Color.parseColor("#F8FAFC"),
        secondaryText = Color.parseColor("#CBD5E1"),
        accentColor = Color.parseColor("#38BDF8"),
        glassFill = Color.parseColor("#881E242B"),
        glassStroke = Color.parseColor("#55E2E8F0")
    ),
    BLUE_SWORD_HUB(
        drawableName = "bg_premium_cross",
        fallbackDrawableName = "bg_home_silk_cross",
        isLightSurface = false,
        primaryText = Color.parseColor("#F0F9FF"),
        secondaryText = Color.parseColor("#BAE6FD"),
        accentColor = Color.parseColor("#38BDF8"),
        glassFill = Color.parseColor("#7A0B2545"),
        glassStroke = Color.parseColor("#887DD3FC")
    ),
    LEADERBOARD_MISTY_SKY(
        drawableName = "bg_leaderboard_clouds",
        fallbackDrawableName = "day_mountain",
        isLightSurface = true,
        primaryText = Color.parseColor("#0F172A"),
        secondaryText = Color.parseColor("#334155"),
        accentColor = Color.parseColor("#2563EB"),
        glassFill = Color.parseColor("#9CF8FAFC"),
        glassStroke = Color.parseColor("#D9FFFFFF")
    ),
    COPYRIGHT_TEXTS_WALL(
        drawableName = "bg_text_generator",
        fallbackDrawableName = "bg_premium_cross",
        isLightSurface = false,
        primaryText = Color.parseColor("#F8FAFC"),
        secondaryText = Color.parseColor("#CBD5E1"),
        accentColor = Color.parseColor("#38BDF8"),
        glassFill = Color.parseColor("#880F172A"),
        glassStroke = Color.parseColor("#667DD3FC")
    ),
    CHAT_WALL(
        drawableName = "castle_bg",
        fallbackDrawableName = "bg_custom_wall",
        isLightSurface = false,
        primaryText = Color.parseColor("#F8FAFC"),
        secondaryText = Color.parseColor("#CBD5E1"),
        accentColor = Color.parseColor("#2563EB"),
        glassFill = Color.parseColor("#8C111827"),
        glassStroke = Color.parseColor("#5593C5FD")
    ),
    MONITORING_WALL(
        drawableName = "day_mountain",
        fallbackDrawableName = "bg_premium_cross",
        isLightSurface = false,
        primaryText = Color.parseColor("#F8FAFC"),
        secondaryText = Color.parseColor("#E2E8F0"),
        accentColor = Color.parseColor("#22D3EE"),
        glassFill = Color.parseColor("#880B192C"),
        glassStroke = Color.parseColor("#6667E8F9")
    ),
    REELS_WALL(
        drawableName = "bg_custom_wall",
        fallbackDrawableName = "bg_search_dark",
        isLightSurface = false,
        primaryText = Color.parseColor("#FFFFFF"),
        secondaryText = Color.parseColor("#CBD5E1"),
        accentColor = Color.parseColor("#60A5FA"),
        glassFill = Color.parseColor("#7A090D16"),
        glassStroke = Color.parseColor("#4CE2E8F0")
    )
}

data class UserProfileItem(
    val id: String,
    var username: String,
    var displayName: String,
    var bio: String,
    var avatarUri: String? = null,
    var storiesCount: Int = 0,
    var likesCount: Int = 0,
    var dealsCount: Int = 0,
    var accountsRemoved: Int = 0,
    var accountsUnbanned: Int = 0,
    var verified: Boolean = false,
    val gifts: MutableList<String> = mutableListOf(),
    val storyCaptions: MutableList<String> = mutableListOf()
)

data class ChatMessageItem(
    val sender: String,
    val text: String,
    val timestamp: String,
    val isAdminAlert: Boolean = false,
    val isQrCard: Boolean = false,
    val groupInviteLink: String? = null,
    val hasScreenshot: Boolean = false
)

data class ChatThreadItem(
    val id: String,
    val title: String,
    val handle: String,
    val isDirectPerson: Boolean,
    val categoryType: String,
    var folderName: String = "All",
    var dealBuyer: String? = null,
    var dealSeller: String? = null,
    var dealTopic: String? = null,
    var dealAmount: String? = null,
    var paymentScreenshotSent: Boolean = false,
    var dealApproved: Boolean = false,
    val messages: MutableList<ChatMessageItem> = mutableListOf()
)

data class MonitoringRecord(
    val id: String,
    val targetUsername: String,
    val actionType: String,
    val statusText: String,
    val timeTaken: String,
    val completed: Boolean,
    val actorUsername: String
)

object ValidationRules {
    private val usernameRegex = Regex("^[A-Za-z0-9._]{5,20}$")

    fun isValidEmail(email: String): Boolean {
        val trimmed = email.trim()
        return trimmed.isNotEmpty() && Patterns.EMAIL_ADDRESS.matcher(trimmed).matches()
    }

    fun isValidPassword(password: String): Boolean {
        return password.length >= 6 && password.any { it.isLetter() } && password.any { it.isDigit() }
    }

    fun isValidUsername(username: String): Boolean {
        val trimmed = username.trim()
        return trimmed.length in 5..20 && usernameRegex.matches(trimmed)
    }

    fun isValidDisplayName(name: String): Boolean {
        val trimmed = name.trim()
        return trimmed.length in 1..20
    }
}

abstract class BaseGlassActivity : AppCompatActivity() {

    protected lateinit var rootContainer: FrameLayout
    protected lateinit var wallpaperLayer: ImageView
    protected lateinit var contentLayer: FrameLayout
    protected lateinit var navBarContainer: LinearLayout
    protected var currentTheme: ScreenWallpaperTheme = ScreenWallpaperTheme.HOME_SILK_CROSS
    protected var currentScreen: AppScreen = AppScreen.HOME

    private var imagePickerLauncher: ActivityResultLauncher<Intent>? = null
    private var onImagePickedCallback: ((Uri) -> Unit)? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT

        imagePickerLauncher = registerForActivityResult(
            ActivityResultContracts.StartActivityForResult()
        ) { result ->
            if (result.resultCode == Activity.RESULT_OK) {
                result.data?.data?.let { uri -> onImagePickedCallback?.invoke(uri) }
            }
        }

        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        wallpaperLayer = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        contentLayer = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                FrameLayout.LayoutParams.MATCH_PARENT
            )
        }

        navBarContainer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            ).apply {
                setMargins(dp(16), dp(8), dp(16), dp(18))
            }
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }

        rootContainer.addView(wallpaperLayer)
        rootContainer.addView(contentLayer)
        rootContainer.addView(navBarContainer)
        setContentView(rootContainer)
    }

    protected fun pickImageFromGallery(onPicked: (Uri) -> Unit) {
        onImagePickedCallback = onPicked
        imagePickerLauncher?.launch(Intent(Intent.ACTION_PICK).apply { type = "image/*" })
    }

    protected fun applyScreenWallpaper(theme: ScreenWallpaperTheme) {
        currentTheme = theme
        val primaryId = resources.getIdentifier(theme.drawableName, "drawable", packageName)
        val fallbackId = resources.getIdentifier(theme.fallbackDrawableName, "drawable", packageName)
        when {
            primaryId != 0 -> wallpaperLayer.setImageResource(primaryId)
            fallbackId != 0 -> wallpaperLayer.setImageResource(fallbackId)
            else -> wallpaperLayer.setBackgroundColor(
                if (theme.isLightSurface) Color.parseColor("#F1F5F9") else Color.parseColor("#0B0F19")
            )
        }
    }

    protected fun resolveGiftDrawable(giftKey: String): Int {
        val candidate = when (giftKey.lowercase()) {
            "car_black", "black_car" -> "gift_car_black"
            "car_bmw", "bmw" -> "gift_car_bmw"
            "car_green", "green_car" -> "gift_car_green"
            "cat_crystal", "crystal_cat" -> "gift_cat_crystal"
            "girlfriend" -> "gift_girlfriend"
            "blue_plush" -> "bg_gift_blue_plush"
            else -> giftKey
        }
        return resources.getIdentifier(candidate, "drawable", packageName)
    }

    protected fun glassCardDrawable(
        fillColor: Int = currentTheme.glassFill,
        strokeColor: Int = currentTheme.glassStroke,
        radiusDp: Float = 22f,
        strokeWidthDp: Int = 1
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.RECTANGLE
        cornerRadius = dp(radiusDp).toFloat()
        setColor(fillColor)
        setStroke(dp(strokeWidthDp), strokeColor)
    }

    protected fun pillDrawable(bgColor: Int, radiusDp: Float = 28f, strokeColor: Int? = null): GradientDrawable =
        GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(radiusDp).toFloat()
            setColor(bgColor)
            if (strokeColor != null) setStroke(dp(1), strokeColor)
        }

    protected fun circleGlassDrawable(
        fillColor: Int = currentTheme.glassFill,
        strokeColor: Int = currentTheme.glassStroke
    ): GradientDrawable = GradientDrawable().apply {
        shape = GradientDrawable.OVAL
        setColor(fillColor)
        setStroke(dp(1), strokeColor)
    }

    protected fun createMonogramBitmap(label: String, sizeDp: Int = 72, bgHex: String = "#1D4ED8"): Bitmap {
        val px = dp(sizeDp)
        val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(bgHex) }
        canvas.drawCircle(px / 2f, px / 2f, px / 2f, paint)

        val initials = label.trim().take(2).uppercase().ifEmpty { "MC" }
        val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = px * 0.36f
            typeface = Typeface.DEFAULT_BOLD
            textAlign = Paint.Align.CENTER
        }
        val yPos = (px / 2f) - ((textPaint.descent() + textPaint.ascent()) / 2f)
        canvas.drawText(initials, px / 2f, yPos, textPaint)
        return bmp
    }

    protected fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    protected fun dp(value: Float): Int = (value * resources.displayMetrics.density).toInt()
}
package com.metacopyright.formapp

import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.text.InputFilter
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.view.setMargins

abstract class AuthAndProfileActivity : BaseGlassActivity() {

    protected val usersDirectory: MutableList<UserProfileItem> = mutableListOf(
        UserProfileItem(
            id = "u_self",
            username = "metacopy_pro",
            displayName = "Meta Creator",
            bio = "Building clean iOS glass tools & escrow flows",
            storiesCount = 2,
            likesCount = 128,
            dealsCount = 14,
            accountsRemoved = 9,
            accountsUnbanned = 6,
            verified = true,
            gifts = mutableListOf("car_bmw", "cat_crystal"),
            storyCaptions = mutableListOf("Copyright hub live", "Escrow v2 testing")
        ),
        UserProfileItem(
            id = "u_2",
            username = "uyrerare",
            displayName = "आयु !!",
            bio = "Just tryin to DISAPPEAR!!",
            storiesCount = 0,
            likesCount = 34,
            dealsCount = 3,
            accountsRemoved = 19,
            accountsUnbanned = 12,
            verified = true,
            gifts = mutableListOf("car_black", "blue_plush"),
            storyCaptions = mutableListOf()
        ),
        UserProfileItem(
            id = "u_3",
            username = "meta_king",
            displayName = "Meta King",
            bio = "Copyright & account protection specialist",
            storiesCount = 4,
            likesCount = 540,
            dealsCount = 62,
            accountsRemoved = 48,
            accountsUnbanned = 31,
            verified = true,
            gifts = mutableListOf("car_bmw", "car_green"),
            storyCaptions = mutableListOf("Strike workflow", "Daily stats")
        ),
        UserProfileItem(
            id = "u_4",
            username = "shadowpro",
            displayName = "Shadow Pro",
            bio = "Verified middleman & monitoring lead",
            storiesCount = 1,
            likesCount = 219,
            dealsCount = 41,
            accountsRemoved = 29,
            accountsUnbanned = 22,
            verified = true,
            gifts = mutableListOf("cat_crystal"),
            storyCaptions = mutableListOf("Monitoring active")
        )
    )

    protected var loggedInUser: UserProfileItem = usersDirectory.first()
    protected var viewingProfileUser: UserProfileItem = usersDirectory[1]
    protected var isViewingSelfProfile: Boolean = false
    protected var searchQueryText: String = ""
    protected var activeProfileTab: String = "STORIES" // "STORIES" or "GIFTS"
    protected var protonMailAuthenticated: Boolean = false
    protected var isInsideProtonMailView: Boolean = false

    protected fun renderAuthOnboardingScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.HOME_SILK_CROSS)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardDrawable(
                fillColor = Color.parseColor("#D9FFFFFF"),
                strokeColor = Color.parseColor("#FFFFFF"),
                radiusDp = 28f,
                strokeWidthDp = 1
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(18), dp(42), dp(18), dp(28)) }
            setPadding(dp(20), dp(24), dp(20), dp(24))
        }

        val titleTv = TextView(this).apply {
            text = "MetaCopyright Login"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        }

        val subTv = TextView(this).apply {
            text = "Real email + password login, then set username (5–20) & name (1–20)"
            textSize = 13f
            setTextColor(Color.parseColor("#475569"))
            setPadding(0, dp(6), 0, dp(16))
        }

        val emailInput = styledInput("Email address (e.g. name@domain.com)", InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS, 60)
        val passwordInput = styledInput("Password (min 6 chars, letter + number)", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD, 32)
        val usernameInput = styledInput("Username (5–20 chars, letters/numbers/._)", InputType.TYPE_CLASS_TEXT, 20)
        val nameInput = styledInput("Display Name (1–20 chars)", InputType.TYPE_CLASS_TEXT, 20)

        usernameInput.isEnabled = false
        nameInput.isEnabled = false
        usernameInput.alpha = 0.55f
        nameInput.alpha = 0.55f

        val stepStatusTv = TextView(this).apply {
            text = "Step 1 of 3: Enter valid Email & Password to unlock Username & Name"
            textSize = 12f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#1D4ED8"))
            setPadding(0, dp(10), 0, dp(12))
        }

        val verifyAuthBtn = Button(this).apply {
            text = "Verify Email & Password"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#0F172A"), 18f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        val completeOnboardingBtn = Button(this).apply {
            text = "Equip Username & Enter App"
            isAllCaps = false
            isEnabled = false
            alpha = 0.5f
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }

        verifyAuthBtn.setOnClickListener {
            val email = emailInput.text.toString().trim()
            val pass = passwordInput.text.toString()
            if (!ValidationRules.isValidEmail(email)) {
                Toast.makeText(this, "Enter a valid email address", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!ValidationRules.isValidPassword(pass)) {
                Toast.makeText(this, "Password must be 6+ chars with letters & digits", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            usernameInput.isEnabled = true
            nameInput.isEnabled = true
            usernameInput.alpha = 1f
            nameInput.alpha = 1f
            completeOnboardingBtn.isEnabled = true
            completeOnboardingBtn.alpha = 1f
            stepStatusTv.text = "Step 2 & 3: Enter Username (5–20) and Display Name (1–20)"
            Toast.makeText(this, "Email & password verified", Toast.LENGTH_SHORT).show()
        }

        completeOnboardingBtn.setOnClickListener {
            val uname = usernameInput.text.toString().trim()
            val dname = nameInput.text.toString().trim()
            if (!ValidationRules.isValidUsername(uname)) {
                Toast.makeText(this, "Username must be 5 to 20 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            if (!ValidationRules.isValidDisplayName(dname)) {
                Toast.makeText(this, "Name must be 1 to 20 characters", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            loggedInUser.username = uname
            loggedInUser.displayName = dname
            viewingProfileUser = loggedInUser
            isViewingSelfProfile = true
            navigateTo(AppScreen.HOME)
        }

        card.addView(titleTv)
        card.addView(subTv)
        card.addView(emailInput)
        card.addView(spacer(10))
        card.addView(passwordInput)
        card.addView(stepStatusTv)
        card.addView(verifyAuthBtn)
        card.addView(spacer(14))
        card.addView(usernameInput)
        card.addView(spacer(10))
        card.addView(nameInput)
        card.addView(completeOnboardingBtn)

        scroll.addView(card)
        contentLayer.addView(scroll)
    }

    protected fun renderSearchScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.SEARCH_OBSIDIAN_VORTEX)
        navBarContainer.visibility = View.VISIBLE
        contentLayer.removeAllViews()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(26), dp(16), dp(96))
        }

        val searchBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillDrawable(
                bgColor = Color.parseColor("#99272B33"),
                radiusDp = 28f,
                strokeColor = Color.parseColor("#5594A3B8")
            )
            setPadding(dp(16), dp(6), dp(10), dp(6))
        }

        val searchIcon = TextView(this).apply {
            text = "🔍"
            textSize = 16f
            setTextColor(Color.parseColor("#E2E8F0"))
            setPadding(0, 0, dp(10), 0)
        }

        val queryBox = EditText(this).apply {
            hint = "Search username..."
            setText(searchQueryText)
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 15f
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            singleLine = true
        }

        val resultsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(18) }
        }

        fun rebuildMatches(q: String) {
            resultsCol.removeAllViews()
            val clean = q.trim().lowercase()
            val matches = usersDirectory.filter {
                clean.isEmpty() || it.username.lowercase().contains(clean) || it.displayName.lowercase().contains(clean)
            }
            for (u in matches) {
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = glassCardDrawable(
                        fillColor = Color.parseColor("#88181C22"),
                        strokeColor = Color.parseColor("#33E2E8F0"),
                        radiusDp = 20f
                    )
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(10) }
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    setOnClickListener {
                        viewingProfileUser = u
                        isViewingSelfProfile = (u.id == loggedInUser.id)
                        activeProfileTab = "STORIES"
                        navigateTo(AppScreen.PROFILE)
                    }
                }
                val av = ImageView(this).apply {
                    setImageBitmap(createMonogramBitmap(u.username, 46, "#1E293B"))
                    layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(12) }
                }
                val info = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
                }
                val uNameTv = TextView(this).apply {
                    text = "@${u.username}"
                    textSize = 15f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                }
                val dNameTv = TextView(this).apply {
                    text = "${u.displayName} • ${u.dealsCount} deals"
                    textSize = 12f
                    setTextColor(Color.parseColor("#CBD5E1"))
                }
                info.addView(uNameTv)
                info.addView(dNameTv)
                row.addView(av)
                row.addView(info)
                resultsCol.addView(row)
            }
        }

        val ringBadge = ImageView(this).apply {
            setImageBitmap(createMonogramBitmap("GO", 34, "#2563EB"))
            setOnClickListener {
                searchQueryText = queryBox.text.toString()
                rebuildMatches(searchQueryText)
            }
        }

        queryBox.setOnEditorActionListener { _, _, _ ->
            searchQueryText = queryBox.text.toString()
            rebuildMatches(searchQueryText)
            true
        }

        searchBar.addView(searchIcon)
        searchBar.addView(queryBox)
        searchBar.addView(ringBadge)

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(6) }
        }
        scroll.addView(resultsCol)
        rebuildMatches(searchQueryText)

        root.addView(searchBar)
        root.addView(scroll)
        contentLayer.addView(root)
    }

    protected fun renderProfileScreen() {
        val isOtherUser = !isViewingSelfProfile && viewingProfileUser.id != loggedInUser.id
        if (isOtherUser) {
            applyScreenWallpaper(ScreenWallpaperTheme.PROFILE_ROSE_GLASS)
        } else {
            applyScreenWallpaper(ScreenWallpaperTheme.LEADERBOARD_MISTY_SKY)
        }
        navBarContainer.visibility = View.VISIBLE
        contentLayer.removeAllViews()

        val target = if (isOtherUser) viewingProfileUser else loggedInUser
        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(16), dp(22), dp(16), dp(104))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val leftPlus = TextView(this).apply {
            text = "+"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#18181B"))
            background = circleGlassDrawable(Color.parseColor("#99FFFFFF"), Color.parseColor("#E6FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            setOnClickListener { openChatCreationSheet("GROUP") }
        }

        val centerHandle = TextView(this).apply {
            text = target.username
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#18181B"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val rightTrophy = TextView(this).apply {
            text = "🏆"
            textSize = 18f
            gravity = Gravity.CENTER
            background = circleGlassDrawable(Color.parseColor("#99FFFFFF"), Color.parseColor("#E6FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            setOnClickListener { navigateTo(AppScreen.LEADERBOARD) }
        }

        topRow.addView(leftPlus)
        topRow.addView(centerHandle)
        topRow.addView(rightTrophy)

        val statsHeader = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(20) }
        }

        val avatarView = ImageView(this).apply {
            val customUri = target.avatarUri
            if (customUri != null) {
                setImageURI(Uri.parse(customUri))
            } else {
                setImageBitmap(createMonogramBitmap(target.displayName, 84, "#18181B"))
            }
            background = circleGlassDrawable(Color.parseColor("#88FFFFFF"), Color.WHITE)
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(86), dp(86)).apply { rightMargin = dp(16) }
            if (!isOtherUser) {
                setOnClickListener {
                    pickImageFromGallery { uri ->
                        target.avatarUri = uri.toString()
                        renderProfileScreen()
                    }
                }
            }
        }

        val rightStatsCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val nameTv = TextView(this).apply {
            text = target.displayName
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#18181B"))
        }

        val metricsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }

        metricsRow.addView(metricBlock(target.storiesCount.toString(), "Stories"))
        metricsRow.addView(metricBlock(target.likesCount.toString(), "Like"))
        metricsRow.addView(metricBlock(target.dealsCount.toString(), "Deals"))

        rightStatsCol.addView(nameTv)
        rightStatsCol.addView(metricsRow)
        statsHeader.addView(avatarView)
        statsHeader.addView(rightStatsCol)

        val bioTv = TextView(this).apply {
            text = target.bio
            textSize = 14f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)
            setTextColor(Color.parseColor("#18181B"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }

        val primaryActionBtn = Button(this).apply {
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
                        background = pillDrawable(Color.parseColor("#3B5BFF"), 26f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
            setPadding(dp(16), dp(12), dp(16), dp(12))
            if (isOtherUser) {
                text = "Like"
                setOnClickListener {
                    target.likesCount += 1
                    renderProfileScreen()
                }
            } else {
                text = "Edit Profile"
                setOnClickListener { openSelfEditDialog(target) }
            }
        }

        val subTabsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val storiesPill = Button(this).apply {
            text = "▦  Stories"
            isAllCaps = false
            setTextColor(Color.parseColor("#18181B"))
            background = pillDrawable(
                if (activeProfileTab == "STORIES") Color.parseColor("#D9FFFFFF") else Color.parseColor("#88FFF5F8"),
                24f,
                Color.parseColor("#E6FFFFFF")
            )
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
            setOnClickListener {
                activeProfileTab = "STORIES"
                renderProfileScreen()
            }
        }

        val giftsPill = Button(this).apply {
            text = "🎁  Gifts"
            isAllCaps = false
            setTextColor(Color.parseColor("#18181B"))
            background = pillDrawable(
                if (activeProfileTab == "GIFTS") Color.parseColor("#D9FFFFFF") else Color.parseColor("#88FFF5F8"),
                24f,
                Color.parseColor("#E6FFFFFF")
            )
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
            setOnClickListener {
                activeProfileTab = "GIFTS"
                renderProfileScreen()
            }
        }

        subTabsRow.addView(storiesPill)
        subTabsRow.addView(giftsPill)

        val tabContentBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(34) }
        }

        if (activeProfileTab == "STORIES") {
            if (target.storyCaptions.isEmpty()) {
                val camBadge = TextView(this).apply {
                    text = "📷"
                    textSize = 42f
                    gravity = Gravity.CENTER
                    background = circleGlassDrawable(Color.parseColor("#55FFFFFF"), Color.parseColor("#18181B"))
                    layoutParams = LinearLayout.LayoutParams(dp(96), dp(96))
                }
                val emptyTv = TextView(this).apply {
                    text = "No stories yet"
                    textSize = 18f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#18181B"))
                    setPadding(0, dp(14), 0, 0)
                }
                tabContentBox.addView(camBadge)
                tabContentBox.addView(emptyTv)
            } else {
                for (cap in target.storyCaptions) {
                    val itemCard = TextView(this).apply {
                        text = "• $cap"
                        textSize = 14f
                        setTextColor(Color.parseColor("#18181B"))
                        background = glassCardDrawable(Color.parseColor("#B8FFFFFF"), Color.WHITE, 16f)
                        layoutParams = LinearLayout.LayoutParams(
                            ViewGroup.LayoutParams.MATCH_PARENT,
                            ViewGroup.LayoutParams.WRAP_CONTENT
                        ).apply { bottomMargin = dp(8) }
                        setPadding(dp(14), dp(12), dp(14), dp(12))
                    }
                    tabContentBox.addView(itemCard)
                }
            }
        } else {
            for (giftKey in target.gifts) {
                val gCard = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    background = glassCardDrawable(Color.parseColor("#B8FFFFFF"), Color.WHITE, 16f)
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { bottomMargin = dp(8) }
                    setPadding(dp(14), dp(10), dp(14), dp(10))
                }
                val gIcon = ImageView(this).apply {
                    val resId = resolveGiftDrawable(giftKey)
                    if (resId != 0) setImageResource(resId)
                    else setImageBitmap(createMonogramBitmap(giftKey, 40, "#3B5BFF"))
                    layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
                }
                val gLabel = TextView(this).apply {
                    text = "Gift: $giftKey"
                    textSize = 14f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#18181B"))
                }
                gCard.addView(gIcon)
                gCard.addView(gLabel)
                tabContentBox.addView(gCard)
            }
        }

        col.addView(topRow)
        col.addView(statsHeader)
        col.addView(bioTv)
        col.addView(primaryActionBtn)
        col.addView(subTabsRow)
        col.addView(tabContentBox)

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    protected val chatThreads: MutableList<ChatThreadItem> = mutableListOf(
        ChatThreadItem(
            id = "chat_uyrerare",
            title = "uyrerare",
            handle = "@uyrerare",
            isDirectPerson = true,
            categoryType = "DIRECT",
            folderName = "Deals",
            messages = mutableListOf(
                ChatMessageItem("uyrerare", "Ready for escrow or copyright setup?", "19:40")
            )
        ),
        ChatThreadItem(
            id = "chat_meta_king",
            title = "Meta King",
            handle = "@meta_king",
            isDirectPerson = true,
            categoryType = "DIRECT",
            folderName = "All",
            messages = mutableListOf(
                ChatMessageItem("Meta King", "Type /group here to spin up an MM deal room.", "19:45")
            )
        )
    )

    protected val chatFolders: MutableList<String> = mutableListOf("All", "Deals", "Groups", "Broadcasts")
    protected var selectedChatFolder: String = "All"
    protected var activeChatThread: ChatThreadItem? = null
    protected val adminNotifications: MutableList<String> = mutableListOf()
    protected fun renderChatListScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.CHAT_WALL)
        navBarContainer.visibility = View.VISIBLE
        contentLayer.removeAllViews()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(22), dp(16), dp(96))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val titleTv = TextView(this).apply {
            text = "Chats"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val plusBtn = TextView(this).apply {
            text = "+"
            textSize = 24f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = circleGlassDrawable(Color.parseColor("#662563EB"), Color.parseColor("#9993C5FD"))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { openChatPlusMenuDialog() }
        }

        topBar.addView(titleTv)
        topBar.addView(plusBtn)

        val folderStrip = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val folderRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        for (folder in chatFolders) {
            val active = (folder == selectedChatFolder)
            val chip = TextView(this).apply {
                text = folder
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(if (active) Color.WHITE else Color.parseColor("#CBD5E1"))
                background = pillDrawable(
                    if (active) Color.parseColor("#2563EB") else Color.parseColor("#661E293B"),
                    20f,
                    Color.parseColor("#5594A3B8")
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(8) }
                setPadding(dp(14), dp(7), dp(14), dp(7))
                setOnClickListener {
                    selectedChatFolder = folder
                    renderChatListScreen()
                }
            }
            folderRow.addView(chip)
        }
        folderStrip.addView(folderRow)

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(12) }
        }

        val listCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val filtered = chatThreads.filter {
            selectedChatFolder == "All" || it.folderName.equals(selectedChatFolder, ignoreCase = true)
        }

        for (thread in filtered) {
            val itemCard = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassCardDrawable(
                    fillColor = Color.parseColor("#8C0F172A"),
                    strokeColor = Color.parseColor("#557DD3FC"),
                    radiusDp = 20f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setPadding(dp(14), dp(12), dp(14), dp(12))
                setOnClickListener {
                    activeChatThread = thread
                    navigateTo(AppScreen.CHAT_THREAD)
                }
            }

            val avatar = ImageView(this).apply {
                val bgHex = if (thread.categoryType == "ESCROW_MM") "#0284C7" else "#1E293B"
                setImageBitmap(createMonogramBitmap(thread.title, 48, bgHex))
                layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply { rightMargin = dp(12) }
            }

            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }

            val nameTv = TextView(this).apply {
                text = thread.title
                textSize = 16f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            }

            val lastMsg = thread.messages.lastOrNull()?.text ?: "No messages yet"
            val previewTv = TextView(this).apply {
                text = lastMsg
                textSize = 13f
                maxLines = 1
                setTextColor(Color.parseColor("#CBD5E1"))
            }

            val tagTv = TextView(this).apply {
                text = thread.folderName
                textSize = 11f
                setTextColor(Color.parseColor("#7DD3FC"))
            }

            textCol.addView(nameTv)
            textCol.addView(previewTv)
            itemCard.addView(avatar)
            itemCard.addView(textCol)
            itemCard.addView(tagTv)
            listCol.addView(itemCard)
        }

        listScroll.addView(listCol)
        root.addView(topBar)
        root.addView(folderStrip)
        root.addView(listScroll)
        contentLayer.addView(root)
    }

    private fun openChatPlusMenuDialog() {
        val actions = arrayOf("Create Group", "Create Broadcast", "Create Folder")
        AlertDialog.Builder(this)
            .setTitle("New Chat Action")
            .setItems(actions) { _, which ->
                when (which) {
                    0 -> promptNewChatEntity("GROUP", "Groups")
                    1 -> promptNewChatEntity("BROADCAST", "Broadcasts")
                    2 -> promptNewFolder()
                }
            }
            .show()
    }

    private fun promptNewChatEntity(type: String, defaultFolder: String) {
        val input = styledInput(
            if (type == "GROUP") "Group name" else "Broadcast name",
            android.text.InputType.TYPE_CLASS_TEXT,
            40
        )
        AlertDialog.Builder(this)
            .setTitle(if (type == "GROUP") "Create Group" else "Create Broadcast")
            .setView(input)
            .setPositiveButton("Create") { _, _ ->
                val name = input.text.toString().trim().ifEmpty {
                    if (type == "GROUP") "New Group" else "New Broadcast"
                }
                if (!chatFolders.contains(defaultFolder)) chatFolders.add(defaultFolder)
                val created = ChatThreadItem(
                    id = "${type.lowercase()}_${System.currentTimeMillis()}",
                    title = name,
                    handle = "@${name.lowercase().replace(" ", "_")}",
                    isDirectPerson = false,
                    categoryType = type,
                    folderName = defaultFolder,
                    messages = mutableListOf(ChatMessageItem("System", "$name created.", "Now"))
                )
                chatThreads.add(0, created)
                activeChatThread = created
                navigateTo(AppScreen.CHAT_THREAD)
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun promptNewFolder() {
        val input = styledInput("Folder name (e.g. VIP, Escrow)", android.text.InputType.TYPE_CLASS_TEXT, 24)
        AlertDialog.Builder(this)
            .setTitle("Create Folder")
            .setView(input)
            .setPositiveButton("Save") { _, _ ->
                val folder = input.text.toString().trim()
                if (folder.isNotEmpty() && !chatFolders.contains(folder)) {
                    chatFolders.add(folder)
                    selectedChatFolder = folder
                }
                renderChatListScreen()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    protected fun renderChatThreadScreen() {
        val thread = activeChatThread ?: run {
            renderChatListScreen()
            return
        }
        applyScreenWallpaper(ScreenWallpaperTheme.CHAT_WALL)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(14))
        }

        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassCardDrawable(Color.parseColor("#990F172A"), Color.parseColor("#667DD3FC"), 18f)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }

        val backBtn = TextView(this).apply {
            text = "‹ Back"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#7DD3FC"))
            setPadding(0, 0, dp(12), 0)
            setOnClickListener { navigateTo(AppScreen.CHAT) }
        }

        val roomTitleTv = TextView(this).apply {
            text = thread.title
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val ssBtn = Button(this).apply {
            text = "Send SS"
            isAllCaps = false
            textSize = 12f
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 14f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            setOnClickListener { handlePaymentScreenshotSent(thread) }
        }

        header.addView(backBtn)
        header.addView(roomTitleTv)
        header.addView(ssBtn)

        val msgScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(10); bottomMargin = dp(10) }
        }

        val msgCol = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        for (m in thread.messages) {
            val bubble = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassCardDrawable(
                    if (m.isAdminAlert) Color.parseColor("#991E3A8A") else Color.parseColor("#991E293B"),
                    Color.parseColor("#6693C5FD"),
                    16f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
            }
            bubble.addView(TextView(this).apply {
                text = "${m.sender} • ${m.timestamp}"
                textSize = 11f
                setTextColor(Color.parseColor("#93C5FD"))
            })
            bubble.addView(TextView(this).apply {
                text = m.text
                textSize = 14f
                setTextColor(Color.WHITE)
            })
            if (m.isQrCard) {
                bubble.addView(ImageView(this).apply {
                    setImageBitmap(createMonogramBitmap("QR", 92, "#FFFFFF"))
                    layoutParams = LinearLayout.LayoutParams(dp(92), dp(92)).apply { topMargin = dp(8) }
                })
            }
            msgCol.addView(bubble)
        }
        msgScroll.addView(msgCol)

        val composer = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassCardDrawable(Color.parseColor("#B80F172A"), Color.parseColor("#777DD3FC"), 22f)
            setPadding(dp(12), dp(6), dp(8), dp(6))
        }

        val inputBox = EditText(this).apply {
            hint = "Message, /group, /Realise, /Support..."
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            textSize = 14f
            background = null
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val sendBtn = Button(this).apply {
            text = "Send"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 16f)
            setOnClickListener {
                val raw = inputBox.text.toString().trim()
                if (raw.isNotEmpty()) {
                    processChatCommandOrMessage(thread, raw)
                    inputBox.setText("")
                    renderChatThreadScreen()
                }
            }
        }

        composer.addView(inputBox)
        composer.addView(sendBtn)

        root.addView(header)
        root.addView(msgScroll)
        root.addView(composer)
        contentLayer.addView(root)
    }

    private fun processChatCommandOrMessage(thread: ChatThreadItem, text: String) {
        thread.messages.add(ChatMessageItem(loggedInUser.username, text, "Now"))

        when {
            text.equals("/group", ignoreCase = true) -> {
                if (!thread.isDirectPerson) {
                    thread.messages.add(
                        ChatMessageItem("EscrowBot", "/group works only inside a 1-on-1 person chat.", "Now")
                    )
                    return
                }
                val mmRoom = ChatThreadItem(
                    id = "mm_${System.currentTimeMillis()}",
                    title = "Mm deal",
                    handle = "@mm_escrow",
                    isDirectPerson = false,
                    categoryType = "ESCROW_MM",
                    folderName = "Deals",
                    messages = mutableListOf(
                        ChatMessageItem(
                            "EscrowBot",
                            "Send your deal details like\nWho's buyer\nWho's seller\nDeal about - ",
                            "Now"
                        )
                    )
                )
                chatThreads.add(0, mmRoom)
                val inviteLink = "https://metacopyright.app/join/${mmRoom.id}"
                val linkMsg = ChatMessageItem(
                    "EscrowBot",
                    "Group generated for ${loggedInUser.username} & ${thread.title}: $inviteLink\nTap here to join Mm deal",
                    "Now",
                    groupInviteLink = inviteLink
                )
                thread.messages.add(linkMsg)
                activeChatThread = mmRoom
            }

            text.equals("/Realise", ignoreCase = true) -> {
                if (!thread.dealApproved) {
                    thread.messages.add(
                        ChatMessageItem("EscrowBot", "Deal is not approved yet for release.", "Now")
                    )
                    return
                }
                thread.messages.add(
                    ChatMessageItem("EscrowBot", "send qr", "Now")
                )
                adminNotifications.add(0, "/Realise requested in ${thread.title} — verify chat & release to seller")
            }

            text.equals("/Support", ignoreCase = true) -> {
                adminNotifications.add(0, "/Support triggered in ${thread.title} by ${loggedInUser.username}")
                thread.messages.add(
                    ChatMessageItem("EscrowBot", "Admin/middleman has been notified via /Support.", "Now", isAdminAlert = true)
                )
            }

            thread.categoryType == "ESCROW_MM" -> {
                handleEscrowRoomStep(thread, text)
            }
        }
    }

    private fun handleEscrowRoomStep(room: ChatThreadItem, text: String) {
        val mentionedHandles = Regex("@?[A-Za-z0-9._]{3,20}").findAll(text).map { it.value }.toList()
        if (room.dealAmount == null && mentionedHandles.size >= 2) {
            room.dealBuyer = mentionedHandles[0]
            room.dealSeller = mentionedHandles[1]
            room.dealTopic = text
            room.messages.add(ChatMessageItem("EscrowBot", "Enter your deal ammount", "Now"))
            return
        }

        val amountMatch = Regex("^\\d+(?:\\.\\d+)?$").find(text.trim())
        if (room.dealBuyer != null && room.dealAmount == null && amountMatch != null) {
            val amt = amountMatch.value
            room.dealAmount = amt
            // Dynamic group title update to Mm deal || <amount>
            val updatedTitle = "Mm deal || $amt"
            val idx = chatThreads.indexOfFirst { it.id == room.id }
            val renamed = ChatThreadItem(
                id = room.id,
                title = updatedTitle,
                handle = room.handle,
                isDirectPerson = false,
                categoryType = room.categoryType,
                folderName = room.folderName,
                dealBuyer = room.dealBuyer,
                dealSeller = room.dealSeller,
                dealTopic = room.dealTopic,
                dealAmount = amt,
                paymentScreenshotSent = room.paymentScreenshotSent,
                dealApproved = room.dealApproved,
                messages = room.messages
            )
            if (idx >= 0) chatThreads[idx] = renamed
            activeChatThread = renamed
            renamed.messages.add(
                ChatMessageItem(
                    "EscrowBot",
                    "pay $amt and send ss",
                    "Now",
                    isQrCard = true
                )
            )
        }
    }

    private fun handlePaymentScreenshotSent(thread: ChatThreadItem) {
        thread.paymentScreenshotSent = true
        thread.messages.add(
            ChatMessageItem(loggedInUser.username, "[Payment Screenshot Sent]", "Now", hasScreenshot = true)
        )
        adminNotifications.add(
            0,
            "Payment SS uploaded in ${thread.title} (${thread.dealAmount ?: "deal"}) — review & approve"
        )
        thread.dealApproved = true
        thread.messages.add(
            ChatMessageItem("Middleman", "you can continue your deal", "Now", isAdminAlert = true)
        )
        renderChatThreadScreen()
    }
        protected var protonMailLoggedIn: Boolean = false
    protected var insideProtonMailSession: Boolean = false
    protected var selectedLeaderboardCategory: String = "ALL" // "ALL", "BANS", "UNBANS", "DEALS"

    protected val monitoringLogs: MutableList<MonitoringRecord> = mutableListOf(
        MonitoringRecord(
            id = "mon_1",
            targetUsername = "spam_clone_01",
            actionType = "BAN",
            statusText = "Account has been banned",
            timeTaken = "14m 20s",
            completed = true,
            actorUsername = "meta_king"
        ),
        MonitoringRecord(
            id = "mon_2",
            targetUsername = "creator_acc_99",
            actionType = "UNBAN",
            statusText = "Account has been unbanned",
            timeTaken = "28m 05s",
            completed = true,
            actorUsername = "shadowpro"
        ),
        MonitoringRecord(
            id = "mon_3",
            targetUsername = "pending_case_77",
            actionType = "BAN",
            statusText = "Pending ban review",
            timeTaken = "In progress",
            completed = false,
            actorUsername = "uyrerare"
        )
    )

    protected val copyrightTemplates: List<String> by lazy {
        (1..35).map { idx ->
            buildString {
                appendLine("COPYRIGHT NOTICE TEMPLATE #$idx — GENERAL INTELLECTUAL PROPERTY STATEMENT")
                appendLine("--------------------------------------------------------------------------")
                for (lineNo in 1..54) {
                    appendLine(
                        "Line ${String.format("%02d", lineNo)}: Original visual media, artwork, and creative materials are protected under applicable copyright law."
                    )
                }
                append("End of template #$idx — no case-specific or personal details included.")
            }
        }
    }

    protected fun renderHomeScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.HOME_SILK_CROSS)
        navBarContainer.visibility = View.VISIBLE
        contentLayer.removeAllViews()

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(22), dp(16), dp(104))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP
            )
        }

        val leftPlus = TextView(this).apply {
            text = "+"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
            background = circleGlassDrawable(Color.parseColor("#B8FFFFFF"), Color.parseColor("#E6FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { openChatCreationSheet("GROUP") }
        }

        val centerTitle = TextView(this).apply {
            text = "Metacopyright"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val rightTrophy = TextView(this).apply {
            text = "🏆"
            textSize = 18f
            gravity = Gravity.CENTER
            background = circleGlassDrawable(Color.parseColor("#B8FFFFFF"), Color.parseColor("#E6FFFFFF"))
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { navigateTo(AppScreen.LEADERBOARD) }
        }

        topBar.addView(leftPlus)
        topBar.addView(centerTitle)
        topBar.addView(rightTrophy)

        val centerTrigger = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = pillDrawable(
                bgColor = Color.parseColor("#E6F8FAFC"),
                radiusDp = 32f,
                strokeColor = Color.parseColor("#FFFFFF")
            )
            val lp = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL
            )
            lp.setMargins(dp(16), dp(16), dp(16), dp(12))
            layoutParams = lp
            setPadding(dp(18), dp(10), dp(24), dp(10))
            setOnClickListener {
                insideProtonMailSession = false
                navigateTo(AppScreen.BLUE_SWORD)
            }
        }

        val appleBadge = TextView(this).apply {
            text = ""
            textSize = 20f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#090D16"), 14f)
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(12) }
        }

        val triggerText = TextView(this).apply {
            text = "Metacopyright"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
        }

        centerTrigger.addView(appleBadge)
        centerTrigger.addView(triggerText)

        root.addView(topBar)
        root.addView(centerTrigger)
        contentLayer.addView(root)
    }

    protected fun renderBlueSwordScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.BLUE_SWORD_HUB)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val root = FrameLayout(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(16), dp(22), dp(16), dp(22))
        }

        // Top-left label only: NOT clickable
        val topLeftLabel = TextView(this).apply {
            text = "©  Meta copyright form"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = pillDrawable(
                bgColor = Color.parseColor("#66081B33"),
                radiusDp = 20f,
                strokeColor = Color.parseColor("#557DD3FC")
            )
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.TOP or Gravity.START
            )
            setPadding(dp(14), dp(8), dp(16), dp(8))
        }

        val bottomStack = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT,
                Gravity.BOTTOM
            )
        }

        // Middle Apple + MetaCopyright clickable strike trigger
        val strikeBtnCard = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassCardDrawable(
                fillColor = Color.parseColor("#880C2D52"),
                strokeColor = Color.parseColor("#AA7DD3FC"),
                radiusDp = 28f
            )
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(24) }
            setPadding(dp(18), dp(14), dp(18), dp(14))
            setOnClickListener { navigateTo(AppScreen.COPYRIGHT_FORM) }
        }

        val appleBox = TextView(this).apply {
            text = ""
            textSize = 22f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#040B14"), 14f)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(14) }
        }

        val strikeLabel = TextView(this).apply {
            text = "Meta Copyright Strike"
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val chevTv = TextView(this).apply {
            text = "›"
            textSize = 22f
            setTextColor(Color.parseColor("#BAE6FD"))
        }

        strikeBtnCard.addView(appleBox)
        strikeBtnCard.addView(strikeLabel)
        strikeBtnCard.addView(chevTv)

        val tileRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        tileRow.addView(hubTile("📈", "Monitoring") { navigateTo(AppScreen.MONITORING) })
        tileRow.addView(hubTile("✉️", "Email") {
            insideProtonMailSession = true
            navigateTo(AppScreen.PROTON_MAIL)
        })
        tileRow.addView(hubTile("📄", "Texts") { navigateTo(AppScreen.COPYRIGHT_TEXTS) })

        bottomStack.addView(strikeBtnCard)
        bottomStack.addView(tileRow)

        if (protonMailLoggedIn && !insideProtonMailSession) {
            val switchProtonBtn = Button(this).apply {
                text = "Switch to Proton Mail"
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = pillDrawable(Color.parseColor("#2563EB"), 18f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                setOnClickListener {
                    insideProtonMailSession = true
                    navigateTo(AppScreen.PROTON_MAIL)
                }
            }
            bottomStack.addView(switchProtonBtn)
        }

        val backHomeBtn = Button(this).apply {
            text = "Switch to Home Page"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = glassCardDrawable(Color.parseColor("#661E293B"), Color.parseColor("#887DD3FC"), 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
            setOnClickListener {
                insideProtonMailSession = false
                navigateTo(AppScreen.HOME)
            }
        }
        bottomStack.addView(backHomeBtn)

        root.addView(topLeftLabel)
        root.addView(bottomStack)
        contentLayer.addView(root)
    }

    private fun hubTile(icon: String, title: String, onClick: () -> Unit): LinearLayout {
        return LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            background = glassCardDrawable(
                fillColor = Color.parseColor("#7A0A2444"),
                strokeColor = Color.parseColor("#887DD3FC"),
                radiusDp = 22f
            )
            layoutParams = LinearLayout.LayoutParams(0, dp(88), 1f).apply {
                setMargins(dp(4), 0, dp(4), 0)
            }
            setOnClickListener { onClick() }
        }.also { card ->
            card.addView(TextView(this).apply {
                text = icon
                textSize = 22f
                gravity = Gravity.CENTER
            })
            card.addView(TextView(this).apply {
                text = title
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                setPadding(0, dp(4), 0, 0)
            })
        }
    }
        protected fun renderProtonMailScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.BLUE_SWORD_HUB)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()
        insideProtonMailSession = true

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(22), dp(14), dp(16))
        }

        // Only Switch to Home Page while inside Proton Mail (no Switch to MetaCopyright here)
        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        val switchHomeBtn = Button(this).apply {
            text = "Switch to Home Page"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 18f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(8)
            }
            setOnClickListener {
                insideProtonMailSession = false
                navigateTo(AppScreen.HOME)
            }
        }

        val markLoggedInBtn = Button(this).apply {
            text = if (protonMailLoggedIn) "Proton Signed In ✓" else "Complete Proton Login"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#0EA5E9"), 18f)
            setOnClickListener {
                protonMailLoggedIn = true
                Toast.makeText(this@AuthAndProfileActivity, "Proton Mail session active", Toast.LENGTH_SHORT).show()
                renderProtonMailScreen()
            }
        }

        topBar.addView(switchHomeBtn)
        topBar.addView(markLoggedInBtn)

        val webView = android.webkit.WebView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(12) }
            settings.javaScriptEnabled = true
            webViewClient = android.webkit.WebViewClient()
            loadUrl("https://mail.proton.me")
        }

        root.addView(topBar)
        root.addView(webView)
        contentLayer.addView(root)
    }

    protected fun renderCopyrightFormScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.BLUE_SWORD_HUB)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassCardDrawable(Color.parseColor("#CC0A2240"), Color.parseColor("#997DD3FC"), 24f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(dp(16), dp(28), dp(16), dp(24)) }
            setPadding(dp(18), dp(20), dp(18), dp(20))
        }

        val handleEt = styledInput("Target account handle (@username)", android.text.InputType.TYPE_CLASS_TEXT, 40)
        val urlEt = styledInput("Infringing content URL", android.text.InputType.TYPE_CLASS_TEXT, 160)
        val notesEt = styledInput("Copyright statement notes", android.text.InputType.TYPE_CLASS_TEXT, 240)

        val submitBtn = Button(this).apply {
            text = "Submit Meta Copyright Strike"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
            setOnClickListener {
                Toast.makeText(this@AuthAndProfileActivity, "Meta Copyright Strike form prepared", Toast.LENGTH_SHORT).show()
                navigateTo(AppScreen.BLUE_SWORD)
            }
        }

        val backBtn = Button(this).apply {
            text = "Back"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = glassCardDrawable(Color.parseColor("#661E293B"), Color.parseColor("#887DD3FC"), 18f)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
            setOnClickListener { navigateTo(AppScreen.BLUE_SWORD) }
        }

        card.addView(TextView(this).apply {
            text = "Meta Copyright Strike Form"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        card.addView(spacer(12))
        card.addView(handleEt)
        card.addView(spacer(8))
        card.addView(urlEt)
        card.addView(spacer(8))
        card.addView(notesEt)
        card.addView(submitBtn)
        card.addView(backBtn)

        scroll.addView(card)
        contentLayer.addView(scroll)
    }

    protected fun renderCopyrightTextsScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.COPYRIGHT_TEXTS_WALL)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(28))
        }

        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topRow.addView(Button(this).apply {
            text = "‹ Back"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 16f)
            setOnClickListener { navigateTo(AppScreen.BLUE_SWORD) }
        })
        topRow.addView(TextView(this).apply {
            text = "  Copyright Texts (${copyrightTemplates.size} templates, ~56 lines each)"
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        col.addView(topRow)
        col.addView(spacer(12))

        copyrightTemplates.forEachIndexed { idx, tpl ->
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassCardDrawable(Color.parseColor("#B80F172A"), Color.parseColor("#887DD3FC"), 18f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setPadding(dp(14), dp(12), dp(14), dp(12))
            }
            val lineCount = tpl.lines().size
            card.addView(TextView(this).apply {
                text = "Template #${idx + 1} ($lineCount lines — Normal Copyright Text)"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = tpl.lines().take(3).joinToString("\n")
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                setPadding(0, dp(4), 0, dp(8))
            })
            card.addView(Button(this).apply {
                text = "Copy Full Text"
                isAllCaps = false
                setTextColor(Color.WHITE)
                background = pillDrawable(Color.parseColor("#0284C7"), 14f)
                setOnClickListener {
                    val cm = getSystemService(CLIPBOARD_SERVICE) as android.content.ClipboardManager
                    cm.setPrimaryClip(android.content.ClipData.newPlainText("Copyright Template #${idx + 1}", tpl))
                    Toast.makeText(this@AuthAndProfileActivity, "Copied Template #${idx + 1}", Toast.LENGTH_SHORT).show()
                }
            })
            col.addView(card)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    protected fun renderMonitoringScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.MONITORING_WALL)
        navBarContainer.visibility = View.GONE
        contentLayer.removeAllViews()

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(24), dp(16), dp(28))
        }

        val hdr = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        hdr.addView(Button(this).apply {
            text = "‹ Back"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#2563EB"), 16f)
            setOnClickListener { navigateTo(AppScreen.BLUE_SWORD) }
        })
        hdr.addView(TextView(this).apply {
            text = "  Monitoring (Completed → Leaderboard)"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        col.addView(hdr)
        col.addView(spacer(12))

        val targetInput = styledInput("Target @username", android.text.InputType.TYPE_CLASS_TEXT, 25)
        val durationInput = styledInput("Time taken (e.g. 19m 40s)", android.text.InputType.TYPE_CLASS_TEXT, 20)
        col.addView(targetInput)
        col.addView(spacer(8))
        col.addView(durationInput)
        col.addView(spacer(10))

        val actionRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        actionRow.addView(Button(this).apply {
            text = "Complete Ban"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#DC2626"), 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
            setOnClickListener {
                recordCompletedMonitoring(
                    rawTarget = targetInput.text.toString(),
                    duration = durationInput.text.toString(),
                    actionType = "BAN"
                )
            }
        })
        actionRow.addView(Button(this).apply {
            text = "Complete Unban"
            isAllCaps = false
            setTextColor(Color.WHITE)
            background = pillDrawable(Color.parseColor("#16A34A"), 16f)
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) }
            setOnClickListener {
                recordCompletedMonitoring(
                    rawTarget = targetInput.text.toString(),
                    duration = durationInput.text.toString(),
                    actionType = "UNBAN"
                )
            }
        })
        col.addView(actionRow)
        col.addView(spacer(14))

        for (rec in monitoringLogs) {
            col.addView(TextView(this).apply {
                text = "${rec.statusText}\nUsername: ${rec.targetUsername} • Time taken: ${rec.timeTaken}\nCompleted: ${if (rec.completed) "Yes (In Leaderboard)" else "Pending (Not in Leaderboard)"}"
                textSize = 13f
                setTextColor(Color.WHITE)
                background = glassCardDrawable(Color.parseColor("#880F172A"), Color.parseColor("#667DD3FC"), 16f)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setPadding(dp(12), dp(10), dp(12), dp(10))
            })
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    private fun recordCompletedMonitoring(rawTarget: String, duration: String, actionType: String) {
        val uname = rawTarget.trim().ifEmpty { "target_account" }
        val timeStr = duration.trim().ifEmpty { "12m 15s" }
        val statusMsg = if (actionType == "UNBAN") "account has been unbanned" else "account has been banned"

        val record = MonitoringRecord(
            id = "mon_${System.currentTimeMillis()}",
            targetUsername = uname,
            actionType = actionType,
            statusText = statusMsg,
            timeTaken = timeStr,
            completed = true,
            actorUsername = loggedInUser.username
        )
        monitoringLogs.add(0, record)

        if (actionType == "UNBAN") loggedInUser.accountsUnbanned += 1 else loggedInUser.accountsRemoved += 1

        AlertDialog.Builder(this)
            .setTitle("Monitoring Notification")
            .setMessage("Status: $statusMsg\nUsername: $uname\nTime taken: $timeStr")
            .setPositiveButton("OK", null)
            .show()
        renderMonitoringScreen()
    }

    protected fun renderLeaderboardScreen() {
        applyScreenWallpaper(ScreenWallpaperTheme.LEADERBOARD_MISTY_SKY)
        navBarContainer.visibility = View.VISIBLE
        contentLayer.removeAllViews()

        val scroll = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(22), dp(16), dp(104))
        }

        val topBar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        topBar.addView(TextView(this).apply {
            text = "‹"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
            background = circleGlassDrawable(Color.parseColor("#B8FFFFFF"), Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42))
            setOnClickListener { navigateTo(AppScreen.HOME) }
        })
        topBar.addView(TextView(this).apply {
            text = "Profiles"
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            gravity = Gravity.CENTER
            setTextColor(Color.parseColor("#0F172A"))
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        topBar.addView(TextView(this).apply {
            text = "▼ Filter"
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.parseColor("#0F172A"))
            background = pillDrawable(Color.parseColor("#B8FFFFFF"), 20f, Color.WHITE)
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener {
                val cats = arrayOf("ALL", "BANS", "UNBANS", "DEALS")
                AlertDialog.Builder(this@AuthAndProfileActivity)
                    .setTitle("Select Leaderboard Category")
                    .setItems(cats) { _, which ->
                        selectedLeaderboardCategory = cats[which]
                        renderLeaderboardScreen()
                    }
                    .show()
            }
        })
        col.addView(topBar)
        col.addView(spacer(14))

        val completedOnly = monitoringLogs.filter { it.completed }
        val sortedUsers = usersDirectory.sortedByDescending { u ->
            when (selectedLeaderboardCategory) {
                "BANS" -> u.accountsRemoved + completedOnly.count { it.actorUsername == u.username && it.actionType == "BAN" }
                "UNBANS" -> u.accountsUnbanned + completedOnly.count { it.actorUsername == u.username && it.actionType == "UNBAN" }
                "DEALS" -> u.dealsCount
                else -> u.dealsCount + u.accountsRemoved + u.accountsUnbanned
            }
        }

        sortedUsers.forEachIndexed { index, u ->
            val bansTotal = u.accountsRemoved + completedOnly.count { it.actorUsername == u.username && it.actionType == "BAN" }
            val unbansTotal = u.accountsUnbanned + completedOnly.count { it.actorUsername == u.username && it.actionType == "UNBAN" }
            val scoreVal = when (selectedLeaderboardCategory) {
                "BANS" -> "$bansTotal Bans"
                "UNBANS" -> "$unbansTotal Unbans"
                "DEALS" -> "${u.dealsCount} Deals"
                else -> "${u.dealsCount} Deals • $bansTotal Ban • $unbansTotal Unban"
            }

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassCardDrawable(
                    fillColor = if (index == 0) Color.parseColor("#C8EBF5FF") else Color.parseColor("#9CF8FAFC"),
                    strokeColor = if (index == 0) Color.parseColor("#60A5FA") else Color.WHITE,
                    radiusDp = 24f
                )
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setPadding(dp(12), dp(10), dp(14), dp(10))
                setOnClickListener {
                    viewingProfileUser = u
                    isViewingSelfProfile = (u.id == loggedInUser.id)
                    navigateTo(AppScreen.PROFILE)
                }
            }

            row.addView(TextView(this).apply {
                text = if (index == 0) "👑 1" else "${index + 1}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                gravity = Gravity.CENTER
                setTextColor(Color.parseColor("#0F172A"))
                background = glassCardDrawable(Color.parseColor("#88FFFFFF"), Color.WHITE, 14f)
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(10) }
            })

            row.addView(ImageView(this).apply {
                setImageBitmap(createMonogramBitmap(u.displayName, 46, "#0F172A"))
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply { rightMargin = dp(10) }
            })

            val midCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            midCol.addView(TextView(this).apply {
                text = "${u.displayName} ${if (u.verified) "✓" else ""}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#0F172A"))
            })
            midCol.addView(TextView(this).apply {
                text = "@${u.username}"
                textSize = 12f
                setTextColor(Color.parseColor("#475569"))
            })
            row.addView(midCol)

            row.addView(TextView(this).apply {
                text = "★ $scoreVal"
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.parseColor("#1D4ED8"))
            })

            col.addView(row)
        }

        scroll.addView(col)
        contentLayer.addView(scroll)
    }

    protected fun renderBottomNavigation() {
        navBarContainer.removeAllViews()
        navBarContainer.background = pillDrawable(
            bgColor = if (currentTheme.isLightSurface) Color.parseColor("#E6F8FAFC") else Color.parseColor("#D9111827"),
            radiusDp = 34f,
            strokeColor = Color.parseColor("#88FFFFFF")
        )
        val iconTint = if (currentTheme.isLightSurface) Color.parseColor("#0F172A") else Color.WHITE

        val tabs = listOf(
            Triple("🏠", AppScreen.HOME, "Home"),
            Triple("🎬", AppScreen.REELS, "Reels"),
            Triple("💬", AppScreen.CHAT, "Chat"),
            Triple("🔍", AppScreen.SEARCH, "Search"),
            Triple("👤", AppScreen.PROFILE, "Profile")
        )

        for ((glyph, targetScreen, _) in tabs) {
            val active = (currentScreen == targetScreen)
            navBarContainer.addView(TextView(this).apply {
                text = glyph
                textSize = if (active) 22f else 19f
                gravity = Gravity.CENTER
                setTextColor(if (active) Color.parseColor("#2563EB") else iconTint)
                layoutParams = LinearLayout.LayoutParams(0, dp(44), 1f)
                setOnClickListener {
                    if (targetScreen == AppScreen.PROFILE) {
                        viewingProfileUser = loggedInUser
                        isViewingSelfProfile = true
                    }
                    navigateTo(targetScreen)
                }
            })
        }
    }

    override fun navigateTo(screen: AppScreen) {
        currentScreen = screen
        renderBottomNavigation()
        when (screen) {
            AppScreen.AUTH -> renderAuthOnboardingScreen()
            AppScreen.HOME -> renderHomeScreen()
            AppScreen.REELS -> {
                applyScreenWallpaper(ScreenWallpaperTheme.REELS_WALL)
                navBarContainer.visibility = View.VISIBLE
                contentLayer.removeAllViews()
                contentLayer.addView(TextView(this).apply {
                    text = "Reels Feed"
                    textSize = 22f
                    typeface = Typeface.DEFAULT_BOLD
                    setTextColor(Color.WHITE)
                    gravity = Gravity.CENTER
                })
            }
            AppScreen.CHAT -> renderChatListScreen()
            AppScreen.CHAT_THREAD -> renderChatThreadScreen()
            AppScreen.SEARCH -> renderSearchScreen()
            AppScreen.PROFILE -> renderProfileScreen()
            AppScreen.BLUE_SWORD -> renderBlueSwordScreen()
            AppScreen.PROTON_MAIL -> renderProtonMailScreen()
            AppScreen.COPYRIGHT_FORM -> renderCopyrightFormScreen()
            AppScreen.COPYRIGHT_TEXTS -> renderCopyrightTextsScreen()
            AppScreen.MONITORING -> renderMonitoringScreen()
            AppScreen.LEADERBOARD -> renderLeaderboardScreen()
        }
    }

    override fun openChatCreationSheet(defaultMode: String) {
        navigateTo(AppScreen.CHAT)
    }
}

class MainActivity : AuthAndProfileActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        renderAuthOnboardingScreen()
    }
}
