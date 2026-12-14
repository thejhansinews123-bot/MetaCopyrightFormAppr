package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.webkit.CookieManager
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
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    companion object {
        private const val BRAND_NAME = "MetaCopyright"
        private const val META_COPYRIGHT_URL = "https://help.meta.com/requests/1523801815366035"
        private const val PROTON_MAIL_URL = "https://account.proton.me/mail/signup"
        private const val SUPPORT_EMAIL = "eduaughjk@proton.me"
        private const val TELEGRAM_CHANNEL_URL = "https://t.me/buyingdrugz"
        private const val TELEGRAM_COMMUNITY_URL = "https://t.me/zshrey"
        private const val TELEGRAM_METHODS_URL = "https://t.me/Ankitkat"
        private const val YOUTUBE_CHANNEL_URL = "https://youtube.com/@shreyportal"
        private const val TELEGRAM_SUPPORT_URL = "https://t.me/sshrey"
        private const val WHATSAPP_SUPPORT_NUMBER = "+1 (365) 395-7069"
        private const val VPN_PACKAGE = "com.free.vpn.super.hotspot.open"
        private const val ONE_MONTH_MILLIS = 30L * 24L * 60L * 60L * 1000L

        private val VALID_ACCESS_KEYS: Set<String> = setOf(
            "A7K3M", "B9P2Q", "C4X8R", "D6T5W", "E2Y9Z", "F8H4N", "G3J7V", "H5L2K", "J9M6P", "K4R8T",
            "L7W3X", "M2Z6Y", "N8Q4B", "P5V9C", "R3D7F", "S6G2H", "T9J4K", "W2L8M", "X5N3P", "Y7R6Q",
            "Z4T9V", "A2C8E", "B6F3G", "C9H5J", "D3K7L", "E6M2N", "F4P9R", "G8T2W", "H2X6Y", "J5Z9A",
            "K8B4C", "L3D6F", "M7G9H", "N2J5K", "P9L3M", "R6N8P", "S4Q2R", "T7V5W", "W9X3Y", "X2Z7B",
            "Y5C9D", "Z8E4F", "A4G6H", "B7J2K", "C3L8M", "D9N5P", "E5Q2R", "F8T6V", "G2W9X", "H6Y3Z",
            "J4A8B", "K7C5D", "L9E2F", "M3G7H", "N6J4K", "P2L9M", "R5N3P", "S8Q6R", "T4V2W", "W7X9Y",
            "X9Z4B", "Y2C6D", "Z5E8F", "A8G3H", "B4J9K", "C6L2M", "D2N7P", "E9Q5R", "F3T8V", "G6W4X",
            "H9Y2Z", "J2A5B", "K5C8D", "L8E4F", "M4G6H", "N7J2K", "P3L7M", "R9N4P", "S2Q8R", "T5V6W",
            "W8X2Y", "X4Z9B", "Y7C3D", "Z2E6F", "A5G9H", "B8J4K", "C2L6M", "D5N9P", "E7Q3R", "F2T5V",
            "G9W7X", "H3Y8Z", "J6A2B", "K9C5D", "L2E7F", "M6G4H", "N4J9K", "P7L2M", "R2N6P", "S9Q4R"
        )
    }

    private enum class ScreenMode {
        GATE, PAYMENT, MAIN_HUB, COPYRIGHT_FORM, PROTON_MAIL, TEXT_GENERATOR
    }

    private val copyrightTemplates = listOf(
        "I am the original creator of this video on YouTube. The linked Facebook post/reel re-uploads my copyrighted work without authorization or license.",
        "This Facebook upload copies my original YouTube video footage and audio track without permission. I hold exclusive rights to this content.",
        "Unauthorized re-upload of my original YouTube content on Meta platforms. Please remove this infringing post under copyright policy.",
        "The reported Facebook video is a direct rip of my YouTube broadcast/video with no transformative use or permission granted.",
        "I own full copyright to this video published first on YouTube. The Facebook page has duplicated my work without consent.",
        "Direct reposting of my copyrighted YouTube video on Facebook without my approval. Requesting removal of the infringing media.",
        "This content on Facebook infringes my copyright on an original YouTube video I created, filmed, and published.",
        "My original YouTube video has been mirrored on Facebook without permission, attribution license, or rights transfer.",
        "Unauthorized redistribution of my copyrighted YouTube video on Facebook/Instagram. I am the rightful copyright owner.",
        "The infringing post on Meta copies my original YouTube video segment verbatim without permission.",
        "I am submitting a copyright notice for my original YouTube video re-uploaded onto Facebook without authorization.",
        "This Facebook video duplicates my copyrighted YouTube work and violates my exclusive rights as the creator.",
        "No permission was given to upload my YouTube video to Facebook. Please take down this unauthorized copy.",
        "The reported Facebook post reproduces my original YouTube creation without consent or fair-dealing license.",
        "Exclusive copyright holder reporting unauthorized re-upload of my YouTube video onto Meta's platform.",
        "My YouTube video was downloaded and re-uploaded to Facebook without my knowledge or permission.",
        "This Facebook upload uses my copyrighted YouTube video without authorization. I request removal of the infringing content.",
        "Original YouTube video re-posted on Facebook without rights or permission from the copyright owner.",
        "The target Facebook post contains my copyrighted YouTube footage without license or authorization.",
        "I created and first published this video on YouTube; the Facebook post is an unauthorized copy.",
        "Unauthorized Facebook re-upload of my original YouTube video. Please process this copyright removal request.",
        "The Facebook post copies my copyrighted YouTube video without permission from the rights holder.",
        "I hold copyright to this original YouTube video and have not authorized its publication on Facebook.",
        "Direct re-upload of my YouTube video on Meta without consent. Requesting copyright takedown.",
        "This Facebook video infringes my copyright over the original YouTube video I produced and published."
    )

    private var isDarkTheme = true
    private var currentMode = ScreenMode.GATE
    private var isUnlocked = false
    private var codeRequestedFromForm = false
    private var protonLoggedIn = false
    private var templateIndex = 0

    private val prefs by lazy {
        getSharedPreferences("metacopyright_studio_prefs", Context.MODE_PRIVATE)
    }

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
        isDarkTheme = prefs.getBoolean("dark_theme", true)
        codeRequestedFromForm = prefs.getBoolean("code_requested_form", false)
        protonLoggedIn = prefs.getBoolean("proton_logged_in", false)
        isUnlocked = checkActiveAccessSession()
        currentMode = if (isUnlocked) ScreenMode.MAIN_HUB else ScreenMode.GATE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#090D16")
            window.navigationBarColor = Color.parseColor("#090D16")
        }

        val rootLayout = FrameLayout(this)
        bgImageView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        bgScrimView = View(this)

        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        topBarHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(14), dp(10), dp(14), dp(6))
        }
        stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        nativeScrollView = ScrollView(this).apply {
            isFillViewport = true
            setPadding(dp(14), dp(6), dp(14), dp(20))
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

    private fun checkActiveAccessSession(): Boolean {
        val activeKey = prefs.getString("active_access_key", null) ?: return false
        val expiryAt = prefs.getLong("access_expiry_ms", 0L)
        if (activeKey.isBlank() || System.currentTimeMillis() >= expiryAt) {
            prefs.edit().remove("active_access_key").putBoolean("unlocked", false).apply()
            return false
        }
        return true
    }

    private fun redeemAccessKey(rawInput: String): Pair<Boolean, String> {
        val code = rawInput.trim().uppercase()
        if (code.length != 5 || code !in VALID_ACCESS_KEYS) {
            return false to "Invalid 5-character access key"
        }
        val usedKeys = prefs.getStringSet("used_access_keys", emptySet())?.toMutableSet() ?: mutableSetOf()
        val currentActiveKey = prefs.getString("active_access_key", null)
        val expiryAt = prefs.getLong("access_expiry_ms", 0L)

        if (currentActiveKey == code && System.currentTimeMillis() < expiryAt) {
            prefs.edit().putBoolean("unlocked", true).apply()
            isUnlocked = true
            return true to "Access key active (valid for 1 month)"
        }

        if (code in usedKeys) {
            return false to "This access key has already been used"
        }

        val now = System.currentTimeMillis()
        val newExpiry = now + ONE_MONTH_MILLIS
        usedKeys.add(code)
        prefs.edit()
            .putStringSet("used_access_keys", usedKeys)
            .putString("active_access_key", code)
            .putLong("access_activated_ms", now)
            .putLong("access_expiry_ms", newExpiry)
            .putBoolean("unlocked", true)
            .apply()
        isUnlocked = true
        return true to "Access granted! Valid for 1 month (one-time key redeemed)"
    }
       @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> if (metaFormWebView?.canGoBack() == true) metaFormWebView?.goBack() else goHome()
            ScreenMode.PROTON_MAIL -> if (protonMailWebView?.canGoBack() == true) protonMailWebView?.goBack() else goHome()
            ScreenMode.GATE -> {
                @Suppress("DEPRECATION")
                super.onBackPressed()
            }
            else -> goHome()
        }
    }

    override fun onDestroy() {
        metaFormWebView?.destroy()
        protonMailWebView?.destroy()
        uiHandler.removeCallbacksAndMessages(null)
        super.onDestroy()
    }

    private fun goHome() {
        isUnlocked = checkActiveAccessSession()
        currentMode = if (isUnlocked) ScreenMode.MAIN_HUB else ScreenMode.GATE
        renderScreen()
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun sp(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics
    )

    private fun primaryTextColor(): Int = Color.parseColor("#F8FAFC")
    private fun secondaryTextColor(): Int = Color.parseColor("#CBD5E1")

    private fun applyBackgroundAndScrim() {
        val customId = resources.getIdentifier("bg_custom_wall", "drawable", packageName)
        val fallbackId = if (customId != 0) customId else resources.getIdentifier("castle_bg", "drawable", packageName)
        if (fallbackId != 0) {
            bgImageView.setImageResource(fallbackId)
            bgImageView.visibility = View.VISIBLE
        } else {
            bgImageView.visibility = View.GONE
            (bgImageView.parent as? ViewGroup)?.setBackgroundColor(Color.parseColor("#0B0F19"))
        }
        bgScrimView.setBackgroundColor(
            Color.parseColor(if (isDarkTheme) "#66090D16" else "#4D0F172A")
        )
    }

    private fun pillBg(fillHex: String, radiusDp: Float = 20f, strokeHex: String? = null): GradientDrawable =
        GradientDrawable().apply {
            cornerRadius = if (radiusDp >= 999f) dp(999).toFloat() else dp(radiusDp.toInt()).toFloat()
            setColor(Color.parseColor(fillHex))
            if (strokeHex != null) {
                setStroke(dp(1), Color.parseColor(strokeHex))
            }
        }

    private fun glassCard(accentHex: String? = null): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply {
            cornerRadius = dp(22).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#9E1E293B" else "#8A283548"))
            setStroke(dp(1), Color.parseColor(accentHex ?: "#55CBD5E1"))
        }
    }

    private fun attachSmoothPress(view: View, onClick: () -> Unit) {
        view.setOnClickListener {
            view.animate().scaleX(0.97f).scaleY(0.97f).setDuration(75).withEndAction {
                view.animate().scaleX(1f).scaleY(1f).setDuration(90).start()
                onClick()
            }.start()
        }
    }

    private fun pillBtn(label: String, tintHex: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(primaryTextColor())
        background = pillBg("#9E1E293B", 20f, tintHex)
        setPadding(dp(14), dp(7), dp(14), dp(7))
        attachSmoothPress(this, onClick)
    }

    private fun actionBtn(label: String, bgHex: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(Color.WHITE)
        background = pillBg(bgHex, 999f, "#55CBD5E1")
        setPadding(dp(16), dp(11), dp(16), dp(11))
        attachSmoothPress(this, onClick)
    }

    private fun copyToClipboard(label: String, value: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, "$label copied", Toast.LENGTH_SHORT).show()
    }

    private fun openExternalUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "Unable to open link", Toast.LENGTH_SHORT).show()
        }
    }

    private fun openWhatsappSupport() {
        val digitsOnly = WHATSAPP_SUPPORT_NUMBER.filter { it.isDigit() }
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/$digitsOnly")))
        } catch (_: Exception) {
            copyToClipboard("WhatsApp Support", WHATSAPP_SUPPORT_NUMBER)
        }
    }

    private fun showSupportDialog() {
        val container = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(14), dp(20), dp(8))
        }
        fun addLinkRow(title: String, valueText: String, onTap: () -> Unit) {
            container.addView(TextView(this).apply {
                text = "$title: $valueText"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
                setTextColor(Color.parseColor("#0F172A"))
                setPadding(0, dp(4), 0, dp(4))
                setOnClickListener { onTap() }
            })
        }
        container.addView(TextView(this).apply {
            text = "Stay connected with us\n"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(Color.parseColor("#0F172A"))
        })
        addLinkRow("Official Channel", TELEGRAM_CHANNEL_URL) { openExternalUrl(TELEGRAM_CHANNEL_URL) }
        addLinkRow("Our Community", TELEGRAM_COMMUNITY_URL) { openExternalUrl(TELEGRAM_COMMUNITY_URL) }
        addLinkRow("Methods", TELEGRAM_METHODS_URL) { openExternalUrl(TELEGRAM_METHODS_URL) }
        addLinkRow("YouTube Channel", YOUTUBE_CHANNEL_URL) { openExternalUrl(YOUTUBE_CHANNEL_URL) }

        container.addView(TextView(this).apply {
            text = "\nSupport Contacts"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#0F172A"))
        })
        addLinkRow("Telegram Support", TELEGRAM_SUPPORT_URL) { openExternalUrl(TELEGRAM_SUPPORT_URL) }
        addLinkRow("WhatsApp Support", WHATSAPP_SUPPORT_NUMBER) { openWhatsappSupport() }
        addLinkRow("Email", SUPPORT_EMAIL) { openExternalUrl("mailto:$SUPPORT_EMAIL") }

        container.addView(TextView(this).apply {
            text = "\nWe're here to help you! Feel free to reach out for any support or queries."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(Color.parseColor("#0F172A"))
        })

        AlertDialog.Builder(this)
            .setTitle("Support & Channels")
            .setView(container)
            .setPositiveButton("COPY EMAIL") { _, _ -> copyToClipboard("Support Email", SUPPORT_EMAIL) }
            .setNegativeButton("CLOSE", null)
            .show()
    }

    private fun renderScreen() {
        applyBackgroundAndScrim()
        rebuildTopBar()

        val webMode = currentMode == ScreenMode.COPYRIGHT_FORM || currentMode == ScreenMode.PROTON_MAIL
        nativeScrollView.visibility = if (webMode) View.GONE else View.VISIBLE
        metaFormWebView?.visibility = if (currentMode == ScreenMode.COPYRIGHT_FORM) View.VISIBLE else View.GONE
        protonMailWebView?.visibility = if (currentMode == ScreenMode.PROTON_MAIL) View.VISIBLE else View.GONE

        when (currentMode) {
            ScreenMode.GATE -> renderGateScreen()
            ScreenMode.PAYMENT -> renderPaymentScreen()
            ScreenMode.MAIN_HUB -> renderMainHubScreen()
            ScreenMode.COPYRIGHT_FORM -> ensureFormWebView()
            ScreenMode.PROTON_MAIL -> ensureMailWebView()
            ScreenMode.TEXT_GENERATOR -> renderTextGeneratorScreen()
        }
    }

    private fun rebuildTopBar() {
        topBarHost.removeAllViews()
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        }
        val logoBox = TextView(this).apply {
            text = "©"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            background = pillBg("#9E1E293B", 14f, "#55CBD5E1")
            layoutParams = LinearLayout.LayoutParams(dp(38), dp(38)).apply { rightMargin = dp(10) }
        }
        bar.addView(logoBox)

        val titleText = when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> "Meta copyright form"
            ScreenMode.PROTON_MAIL -> "Proton Mail"
            ScreenMode.PAYMENT -> "Payment"
            else -> BRAND_NAME
        }
        bar.addView(TextView(this).apply {
            text = titleText
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        if (currentMode != ScreenMode.GATE && currentMode != ScreenMode.MAIN_HUB) {
            bar.addView(pillBtn("Back", "#38BDF8") { goHome() }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)).apply { rightMargin = dp(6) }
            })
        }

        bar.addView(pillBtn("☀  ☾", "#FBBF24") {
            isDarkTheme = !isDarkTheme
            prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36))
        })
        topBarHost.addView(bar)

        val scroll = HorizontalScrollView(this).apply { isHorizontalScrollBarEnabled = false }
        val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> {
                row.addView(pillBtn("Switch to Home Page", "#38BDF8") {
                    goHome()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                if (protonLoggedIn) {
                    row.addView(pillBtn("Switch to Proton Mail", "#8B5CF6") {
                        currentMode = ScreenMode.PROTON_MAIL
                        renderScreen()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                    })
                }
                row.addView(pillBtn(if (codeRequestedFromForm) "Code Requested ✓" else "Request Code", "#2563EB") {
                    codeRequestedFromForm = true
                    prefs.edit().putBoolean("code_requested_form", true).apply()
                    Toast.makeText(this, "Code requested", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn("Reload Form", "#0E6E47") {
                    metaFormWebView?.reload()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
            }
            ScreenMode.PROTON_MAIL -> {
                row.addView(pillBtn("Switch to Home Page", "#38BDF8") {
                    goHome()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn(if (protonLoggedIn) "Proton Active ✓" else "Mark Code Copied", "#16A34A") {
                    protonLoggedIn = true
                    prefs.edit().putBoolean("proton_logged_in", true).apply()
                    Toast.makeText(this, "Proton session active", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn("Back to Copyright Form", "#2563EB") {
                    currentMode = ScreenMode.COPYRIGHT_FORM
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn("Reload Mail", "#8B5CF6") {
                    protonMailWebView?.reload()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
            }
            else -> {
                row.addView(pillBtn("Support", "#0E6E47") {
                    showSupportDialog()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
            }
        }
        topBarHost.addView(scroll.apply { addView(row) })
    }
        private fun renderGateScreen() {
        contentContainer.removeAllViews()

        val planCard = glassCard("#10B981").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        planCard.addView(TextView(this).apply {
            text = "Premium Plan"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#FBBF24"))
            background = pillBg("#33F59E0B", 999f, "#66FBBF24")
            setPadding(dp(12), dp(4), dp(12), dp(4))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })
        planCard.addView(TextView(this).apply {
            text = "₹359 / 1 Month"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(24f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        planCard.addView(TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2); bottomMargin = dp(12) }
        })
        planCard.addView(actionBtn("Subscribe Now  →", "#0E6E47") {
            currentMode = ScreenMode.PAYMENT
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        contentContainer.addView(planCard)

        val keyCard = glassCard("#38BDF8").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        keyCard.addView(TextView(this).apply {
            text = "Enter Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        keyCard.addView(TextView(this).apply {
            text = "5-character key • Valid for 1 month • One-time use"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2); bottomMargin = dp(10) }
        })

        val keyInput = EditText(this).apply {
            hint = "Enter 5-char access key"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            setTypeface(typeface, Typeface.BOLD)
            background = pillBg("#991E293B", 16f, "#55CBD5E1")
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        keyCard.addView(keyInput)
        keyCard.addView(actionBtn("→  Login", "#0E6E47") {
            val (ok, msg) = redeemAccessKey(keyInput.text.toString())
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            if (ok) {
                currentMode = ScreenMode.MAIN_HUB
                renderScreen()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        })
        contentContainer.addView(keyCard)

        val detailsCard = glassCard("#94A3B8")
        detailsCard.addView(TextView(this).apply {
            text = "ⓘ  Details  ›"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        detailsCard.addView(TextView(this).apply {
            text = "Your subscription includes premium access to all features with secure and reliable services."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6) }
        })
        contentContainer.addView(detailsCard)
    }

    private fun renderPaymentScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#10B981")

        card.addView(TextView(this).apply {
            text = "₹359 / 1 Month"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        card.addView(TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, dp(10))
        })

        val qrId = resources.getIdentifier("qr_payment", "drawable", packageName)
        if (qrId != 0) {
            card.addView(ImageView(this).apply {
                setImageResource(qrId)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(220)
                ).apply { bottomMargin = dp(10) }
            })
        }

        card.addView(actionBtn("↓  Download QR", "#0E6E47") {
            val saved = saveQrDrawableToDownloads()
            Toast.makeText(
                this,
                if (saved) "QR saved to Downloads" else "QR info copied; mail $SUPPORT_EMAIL",
                Toast.LENGTH_SHORT
            ).show()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        })

        card.addView(TextView(this).apply {
            text = "Enter Payment Details"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            setPadding(0, 0, 0, dp(8))
        })

        val savedUtr = prefs.getString("last_payment_utr", "") ?: ""
        val savedMail = prefs.getString("last_payment_mail", "") ?: ""
        val paymentSubmitted = prefs.getBoolean("payment_submitted", false)

        val utrInput = EditText(this).apply {
            hint = "Enter UTR / Transaction ID"
            setText(savedUtr)
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            background = pillBg("#991E293B", 14f, "#55CBD5E1")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        val mailInput = EditText(this).apply {
            hint = "Give your working mail for access key"
            setText(savedMail)
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            background = pillBg("#991E293B", 14f, "#55CBD5E1")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        card.addView(utrInput)
        card.addView(mailInput)

        val permanentBox = glassCard("#10B981").apply {
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10); bottomMargin = dp(10) }
            visibility = if (paymentSubmitted) View.VISIBLE else View.GONE
        }
        val permanentText = TextView(this).apply {
            text = buildPermanentPaymentNotice(savedUtr, savedMail)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14.5f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        }
        permanentBox.addView(permanentText)

        card.addView(actionBtn("➤  Submit Payment Request", "#0E6E47") {
            val utr = utrInput.text.toString().trim()
            val email = mailInput.text.toString().trim()
            if (utr.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Enter UTR and working email", Toast.LENGTH_SHORT).show()
            } else {
                prefs.edit()
                    .putBoolean("payment_submitted", true)
                    .putString("last_payment_utr", utr)
                    .putString("last_payment_mail", email)
                    .apply()
                permanentText.text = buildPermanentPaymentNotice(utr, email)
                permanentBox.visibility = View.VISIBLE
                copyToClipboard("Payment Request", "UTR: $utr | Mail: $email | Support: $SUPPORT_EMAIL")
                Toast.makeText(
                    this,
                    "Payment request saved. Mail screenshot & UTR to $SUPPORT_EMAIL.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        })

        card.addView(permanentBox)

        card.addView(TextView(this).apply {
            text = "ⓘ  You will get your access key within 1–48 business hours."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14.5f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            setPadding(0, dp(4), 0, 0)
        })
        contentContainer.addView(card)
    }

    private fun buildPermanentPaymentNotice(utr: String, email: String): String {
        val detailsPart = if (utr.isNotEmpty() && email.isNotEmpty()) {
            "\nUTR: $utr\nMail: $email\n"
        } else {
            "\n"
        }
        return "✓ Payment Request Submitted (Permanent)\n" +
            detailsPart +
            "Mail screenshot & UTR to $SUPPORT_EMAIL. Access key will be delivered within 1–48 business hours."
    }

    private fun renderMainHubScreen() {
        contentContainer.removeAllViews()

        val heroCard = glassCard("#38BDF8").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
            setPadding(dp(18), dp(22), dp(18), dp(22))
        }
        val heroRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val appleIcon = ImageView(this).apply {
            val appleId = resources.getIdentifier("apple_logo", "drawable", packageName)
            if (appleId != 0) {
                setImageResource(appleId)
                scaleType = ImageView.ScaleType.FIT_CENTER
            }
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(14) }
        }
        if (appleIcon.drawable == null) {
            heroRow.addView(TextView(this).apply {
                text = ""
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(30f))
                setTextColor(primaryTextColor())
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { rightMargin = dp(12) }
            })
        } else {
            heroRow.addView(appleIcon)
        }
        heroRow.addView(TextView(this).apply {
            text = BRAND_NAME
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        heroRow.addView(TextView(this).apply {
            text = "›"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(24f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        heroCard.addView(heroRow)
        attachSmoothPress(heroCard) {
            currentMode = ScreenMode.COPYRIGHT_FORM
            renderScreen()
        }
        contentContainer.addView(heroCard)

        fun buildHubTile(title: String, subtitle: String, strokeHex: String, onTap: () -> Unit): LinearLayout {
            return glassCard(strokeHex).apply {
                setPadding(dp(14), dp(16), dp(14), dp(16))
                addView(TextView(this@MainActivity).apply {
                    text = title
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(primaryTextColor())
                })
                addView(TextView(this@MainActivity).apply {
                    text = subtitle
                    maxLines = 1
                    ellipsize = TextUtils.TruncateAt.END
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
                    setTextColor(secondaryTextColor())
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.WRAP_CONTENT
                    ).apply { topMargin = dp(4) }
                })
                attachSmoothPress(this, onTap)
            }
        }

        val row1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        row1.addView(buildHubTile("Email", "Proton Mail", "#38BDF8") {
            currentMode = ScreenMode.PROTON_MAIL
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
        })
        row1.addView(buildHubTile("Text Generator", "25 Notice Templates", "#F59E0B") {
            currentMode = ScreenMode.TEXT_GENERATOR
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
        })
        contentContainer.addView(row1)

        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        row2.addView(buildHubTile("VPN", "Super Unlimited Proxy", "#10B981") {
            launchSuperVpnOrPlayStore()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
        })
        row2.addView(buildHubTile("Monitoring", "Status & Alerts", "#8B5CF6") {
            showUnderConstructionToast()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
        })
        contentContainer.addView(row2)
    }

    private fun showUnderConstructionToast() {
        val toast = Toast.makeText(this, "Under construction", Toast.LENGTH_SHORT)
        toast.setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL, 0, dp(36))
        toast.show()
        uiHandler.postDelayed({ toast.cancel() }, 2000L)
    }
        private fun launchSuperVpnOrPlayStore() {
        try {
            val launchIntent = packageManager.getLaunchIntentForPackage(VPN_PACKAGE)
            if (launchIntent != null) {
                launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                startActivity(launchIntent)
                return
            }
        } catch (_: Exception) {
            // Fall through to Play Store
        }

        try {
            startActivity(
                Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$VPN_PACKAGE")).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            )
        } catch (_: Exception) {
            openExternalUrl("https://play.google.com/store/apps/details?id=$VPN_PACKAGE")
        }
    }

    private fun renderTextGeneratorScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#F59E0B")

        card.addView(TextView(this).apply {
            text = "Copyright Text Generator"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        card.addView(TextView(this).apply {
            text = "Template ${templateIndex + 1} of ${copyrightTemplates.size}"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2); bottomMargin = dp(10) }
        })

        val templateView = TextView(this).apply {
            text = copyrightTemplates[templateIndex]
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(primaryTextColor())
            background = pillBg("#991E293B", 16f, "#55CBD5E1")
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        card.addView(templateView)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        btnRow.addView(actionBtn("Next Template", "#2563EB") {
            templateIndex = (templateIndex + 1) % copyrightTemplates.size
            templateView.text = copyrightTemplates[templateIndex]
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                rightMargin = dp(6)
            }
        })
        btnRow.addView(actionBtn("Copy Text", "#0E6E47") {
            copyToClipboard("Copyright Notice", copyrightTemplates[templateIndex])
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                leftMargin = dp(6)
            }
        })
        card.addView(btnRow)
        contentContainer.addView(card)
    }

    private fun ensureFormWebView() {
        if (metaFormWebView == null) {
            metaFormWebView = createWebView(META_COPYRIGHT_URL, isProton = false).also {
                stageFrame.addView(
                    it,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
        metaFormWebView?.visibility = View.VISIBLE
        protonMailWebView?.visibility = View.GONE
        val currentUrl = metaFormWebView?.url
        if (currentUrl.isNullOrBlank() || currentUrl == "about:blank") {
            metaFormWebView?.loadUrl(META_COPYRIGHT_URL)
        }
    }

    private fun ensureMailWebView() {
        if (protonMailWebView == null) {
            protonMailWebView = createWebView(PROTON_MAIL_URL, isProton = true).also {
                stageFrame.addView(
                    it,
                    FrameLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                )
            }
        }
        protonMailWebView?.visibility = View.VISIBLE
        metaFormWebView?.visibility = View.GONE
        val currentUrl = protonMailWebView?.url
        if (currentUrl.isNullOrBlank() || currentUrl == "about:blank") {
            protonMailWebView?.loadUrl(PROTON_MAIL_URL)
        }
    }

    private fun createWebView(initialUrl: String, isProton: Boolean): WebView = WebView(this).apply {
        setBackgroundColor(Color.parseColor("#0B0F19"))
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            mediaPlaybackRequiresUserGesture = false
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            cacheMode = WebSettings.LOAD_DEFAULT
            useWideViewPort = true
            loadWithOverviewMode = true
            userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }

                        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setAcceptThirdPartyCookies(this@createWebView, true)
                
            }
            flush()
        }

        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val targetUrl = view?.hitTestResult?.extra
                if (!targetUrl.isNullOrBlank()) {
                    view.loadUrl(targetUrl)
                }
                return false
            }
        }

        webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (url.isNullOrBlank()) return false
                if (url.startsWith("http://") || url.startsWith("https://")) {
                    return false
                }
                try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                } catch (_: Exception) {
                    // Ignore unsupported external schemes
                }
                return true
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                super.onPageFinished(view, url)
                CookieManager.getInstance().flush()
                if (isProton && !url.isNullOrBlank() && (url.contains("mail.proton.me") || url.contains("inbox"))) {
                    protonLoggedIn = true
                    prefs.edit().putBoolean("proton_logged_in", true).apply()
                    if (currentMode == ScreenMode.PROTON_MAIL) {
                        rebuildTopBar()
                    }
                }
            }

            @Suppress("DEPRECATION")
            override fun onReceivedError(
                view: WebView?,
                errorCode: Int,
                description: String?,
                failingUrl: String?
            ) {
                super.onReceivedError(view, errorCode, description, failingUrl)
                if (description?.contains("ERR_CACHE_MISS", ignoreCase = true) == true || errorCode == ERROR_UNKNOWN) {
                    view?.settings?.cacheMode = WebSettings.LOAD_NO_CACHE
                    val target = failingUrl ?: initialUrl
                    view?.postDelayed({ view.loadUrl(target) }, 250L)
                }
            }
        }

        loadUrl(initialUrl)
    }

    private fun saveQrDrawableToDownloads(): Boolean {
        val qrId = resources.getIdentifier("qr_payment", "drawable", packageName)
        if (qrId == 0) return false
        return try {
            val drawable = resources.getDrawable(qrId, theme)
            val width = if (drawable.intrinsicWidth > 0) drawable.intrinsicWidth else 600
            val height = if (drawable.intrinsicHeight > 0) drawable.intrinsicHeight else 600
            val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bitmap)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)

            val downloadsDir = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS)
            if (!downloadsDir.exists()) downloadsDir.mkdirs()
            val file = File(downloadsDir, "metacopyright_payment_qr.png")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                out.flush()
            }
            true
        } catch (_: Exception) {
            false
        }
    }
}
