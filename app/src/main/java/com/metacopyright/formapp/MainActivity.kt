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
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.TextUtils
import android.util.TypedValue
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
    private var templateIndex = 0

    private val prefs by lazy {
        getSharedPreferences("metacopyright_studio_prefs", Context.MODE_PRIVATE)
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
        isDarkTheme = prefs.getBoolean("dark_theme", true)
        isUnlocked = checkActiveAccessSession()
        currentMode = if (isUnlocked) ScreenMode.MAIN_HUB else ScreenMode.GATE

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#090D16")
            window.navigationBarColor = Color.parseColor("#090D16")
        }

        rootLayout = FrameLayout(this)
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

    private fun resolveDrawableId(vararg names: String): Int {
        for (name in names) {
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) return id
        }
        return 0
    }

    private fun applyBackgroundAndScrim() {
        val drawableId = when (currentMode) {
            ScreenMode.TEXT_GENERATOR -> resolveDrawableId(
                "bg_text_generator", "sports_car_bg", "car_bg", "bg_custom_wall", "castle_bg"
            )
            ScreenMode.GATE, ScreenMode.PAYMENT -> resolveDrawableId(
                "bg_premium_cross", "cross_bg", "premium_bg", "bg_custom_wall", "castle_bg"
            )
            ScreenMode.MAIN_HUB -> resolveDrawableId(
                "castle_bg", "mountain_bg", "bg_home", "bg_custom_wall"
            )
            ScreenMode.COPYRIGHT_FORM, ScreenMode.PROTON_MAIL -> resolveDrawableId(
                "bg_webview", "bg_custom_wall", "castle_bg"
            )
        }

        if (drawableId != 0) {
            bgImageView.setImageResource(drawableId)
            bgImageView.visibility = View.VISIBLE
        } else {
            bgImageView.visibility = View.GONE
        }
        rootLayout.setBackgroundColor(Color.parseColor("#0B0F19"))

        val scrimHex = when (currentMode) {
            ScreenMode.TEXT_GENERATOR -> "#59090D16"
            ScreenMode.GATE, ScreenMode.PAYMENT -> "#4D090D16"
            else -> if (isDarkTheme) "#66090D16" else "#4D0F172A"
        }
        bgScrimView.setBackgroundColor(Color.parseColor(scrimHex))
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
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val badge = TextView(this).apply {
            text = "©"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            background = pillBg("#9E1E293B", 12f, "#66CBD5E1")
            layoutParams = LinearLayout.LayoutParams(dp(40), dp(40))
        }

        val titleText = when (currentMode) {
            ScreenMode.GATE -> BRAND_NAME
            ScreenMode.PAYMENT -> "Payment"
            ScreenMode.MAIN_HUB -> BRAND_NAME
            ScreenMode.COPYRIGHT_FORM -> "Meta copyright form"
            ScreenMode.PROTON_MAIL -> "Proton Mail"
            ScreenMode.TEXT_GENERATOR -> "Text Generator"
        }

        val titleView = TextView(this).apply {
            text = titleText
            maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(10)
                marginEnd = dp(8)
            }
        }

        bar.addView(badge)
        bar.addView(titleView)

        if (currentMode != ScreenMode.GATE) {
            bar.addView(pillBtn("Back", "#38BDF8") { goHome() })
        }

        val isFirstPage = currentMode == ScreenMode.GATE && !isUnlocked
        if (isFirstPage) {
            val toggleBtn = pillBtn("☀  ☾", "#F59E0B") {
                isDarkTheme = !isDarkTheme
                prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
                renderScreen()
            }
            bar.addView(toggleBtn.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
            })
        }

        topBarHost.addView(bar)

        if (currentMode == ScreenMode.GATE || currentMode == ScreenMode.MAIN_HUB) {
            topBarHost.addView(pillBtn("Support", "#10B981") { showSupportDialog() }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            })
        }

        if (currentMode == ScreenMode.COPYRIGHT_FORM) {
            val webActions = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(8) }
            }
            webActions.addView(pillBtn("Switch to Home Page", "#38BDF8") { goHome() })
            webActions.addView(pillBtn("Reload Form", "#10B981") {
                metaFormWebView?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                metaFormWebView?.reload()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { marginStart = dp(8) }
            })
            topBarHost.addView(webActions)
        }
    }

    private fun configureReliableWebView(webView: WebView, initialUrl: String) {
        webView.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            loadsImagesAutomatically = true
            javaScriptCanOpenWindowsAutomatically = true
            setSupportMultipleWindows(true)
            useWideViewPort = true
            loadWithOverviewMode = true
            mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
            cacheMode = WebSettings.LOAD_DEFAULT
            userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Mobile Safari/537.36"
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            flush()
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            CookieManager.getInstance().setAcceptThirdPartyCookies(webView, true)
        }

        webView.webViewClient = object : WebViewClient() {
            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                val u = request?.url?.toString() ?: return false
                if (u.startsWith("http://") || u.startsWith("https://")) {
                    view?.loadUrl(u)
                    return true
                }
                return false
            }

            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, url: String?): Boolean {
                if (!url.isNullOrBlank() && (url.startsWith("http://") || url.startsWith("https://"))) {
                    view?.loadUrl(url)
                    return true
                }
                return false
            }

            override fun onReceivedError(
                view: WebView?,
                request: WebResourceRequest?,
                error: WebResourceError?
            ) {
                super.onReceivedError(view, request, error)
                if (request?.isForMainFrame == true) {
                    view?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
                    uiHandler.postDelayed({
                        if (!isFinishing && !isDestroyed) {
                            view?.reload()
                        }
                    }, 900L)
                }
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                handler?.proceed()
            }
        }
        webView.webChromeClient = WebChromeClient()
        webView.loadUrl(initialUrl)
    }

    private fun ensureFormWebView() {
        if (metaFormWebView == null) {
            metaFormWebView = WebView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            stageFrame.addView(metaFormWebView)
            configureReliableWebView(metaFormWebView!!, META_COPYRIGHT_URL)
        } else {
            metaFormWebView?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
            if (metaFormWebView?.url.isNullOrBlank()) {
                metaFormWebView?.loadUrl(META_COPYRIGHT_URL)
            }
        }
        metaFormWebView?.visibility = View.VISIBLE
    }

    private fun ensureMailWebView() {
        if (protonMailWebView == null) {
            protonMailWebView = WebView(this).apply {
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT
                )
            }
            stageFrame.addView(protonMailWebView)
            configureReliableWebView(protonMailWebView!!, PROTON_MAIL_URL)
        } else {
            protonMailWebView?.settings?.cacheMode = WebSettings.LOAD_DEFAULT
            if (protonMailWebView?.url.isNullOrBlank()) {
                protonMailWebView?.loadUrl(PROTON_MAIL_URL)
            }
        }
        protonMailWebView?.visibility = View.VISIBLE
    }
        private fun renderGateScreen() {
        contentContainer.removeAllViews()

        val planCard = glassCard("#10B981")
        planCard.addView(TextView(this).apply {
            text = "Premium Plan"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#F59E0B"))
        })
        planCard.addView(TextView(this).apply {
            text = "₹359 / 1 Month"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            setPadding(0, dp(4), 0, dp(2))
        })
        planCard.addView(TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
        })
        planCard.addView(actionBtn("Subscribe Now →", "#15803D") {
            currentMode = ScreenMode.PAYMENT
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        })
        contentContainer.addView(planCard)

        val keyCard = glassCard("#38BDF8").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        keyCard.addView(TextView(this).apply {
            text = "Enter Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        keyCard.addView(TextView(this).apply {
            text = "5-character key • Valid for 1 month • One-time use"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, dp(10))
        })
        val keyInput = EditText(this).apply {
            hint = "Enter 5-char access key"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillBg("#660F172A", 16f, "#55CBD5E1")
        }
        keyCard.addView(keyInput)
        keyCard.addView(actionBtn("→ Login", "#15803D") {
            val (ok, msg) = redeemAccessKey(keyInput.text?.toString().orEmpty())
            Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
            if (ok) {
                currentMode = ScreenMode.MAIN_HUB
                renderScreen()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        })
        contentContainer.addView(keyCard)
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
            setPadding(0, dp(2), 0, dp(12))
        })
        val utrInput = EditText(this).apply {
            hint = "Enter UTR / Transaction ID"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillBg("#660F172A", 16f, "#55CBD5E1")
        }
        val mailInput = EditText(this).apply {
            hint = "Give your working mail for access key"
            setHintTextColor(Color.parseColor("#94A3B8"))
            setTextColor(Color.WHITE)
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = pillBg("#660F172A", 16f, "#55CBD5E1")
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        card.addView(utrInput)
        card.addView(mailInput)
        card.addView(actionBtn("➤ Submit Payment Request", "#15803D") {
            val utr = utrInput.text?.toString()?.trim().orEmpty()
            val mail = mailInput.text?.toString()?.trim().orEmpty()
            if (utr.isEmpty() || mail.isEmpty()) {
                Toast.makeText(this, "Enter UTR and working email", Toast.LENGTH_SHORT).show()
            } else {
                Toast.makeText(this, "Payment request submitted", Toast.LENGTH_SHORT).show()
                currentMode = ScreenMode.GATE
                renderScreen()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        })
        contentContainer.addView(card)
    }

    private fun renderMainHubScreen() {
        contentContainer.removeAllViews()
        val mainCard = glassCard("#38BDF8")
        mainCard.addView(TextView(this).apply {
            text = "MetaCopyright  ›"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        attachSmoothPress(mainCard) {
            currentMode = ScreenMode.COPYRIGHT_FORM
            renderScreen()
        }
        contentContainer.addView(mainCard)

        val grid = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        fun addTile(title: String, sub: String, strokeHex: String, onTap: () -> Unit) {
            val t = glassCard(strokeHex).apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(12) }
            }
            t.addView(TextView(this).apply {
                text = title
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryTextColor())
            })
            t.addView(TextView(this).apply {
                text = sub
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
                setTextColor(secondaryTextColor())
                setPadding(0, dp(2), 0, 0)
            })
            attachSmoothPress(t, onTap)
            grid.addView(t)
        }

        addTile("Email", "Proton Mail", "#38BDF8") {
            currentMode = ScreenMode.PROTON_MAIL
            renderScreen()
        }
        addTile("Text Generator", "25 Notice Templates", "#F59E0B") {
            templateIndex = 0
            currentMode = ScreenMode.TEXT_GENERATOR
            renderScreen()
        }
        addTile("VPN", "Super Unlimited Proxy", "#10B981") {
            val launchIntent = packageManager.getLaunchIntentForPackage(VPN_PACKAGE)
            if (launchIntent != null) startActivity(launchIntent)
            else openExternalUrl("https://play.google.com/store/apps/details?id=$VPN_PACKAGE")
        }
        contentContainer.addView(grid)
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
        val counterView = TextView(this).apply {
            text = "Template ${templateIndex + 1} of ${copyrightTemplates.size}"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, dp(10))
        }
        val bodyView = TextView(this).apply {
            text = copyrightTemplates[templateIndex]
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(primaryTextColor())
            setPadding(dp(14), dp(14), dp(14), dp(14))
            background = pillBg("#660F172A", 16f, "#55CBD5E1")
        }
        card.addView(counterView)
        card.addView(bodyView)

        val btnRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        btnRow.addView(actionBtn("Next Template", "#2563EB") {
            templateIndex = (templateIndex + 1) % copyrightTemplates.size
            counterView.text = "Template ${templateIndex + 1} of ${copyrightTemplates.size}"
            bodyView.text = copyrightTemplates[templateIndex]
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginEnd = dp(6)
            }
        })
        btnRow.addView(actionBtn("Copy Text", "#15803D") {
            copyToClipboard("Copyright Template", copyrightTemplates[templateIndex])
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                marginStart = dp(6)
            }
        })
        card.addView(btnRow)
        contentContainer.addView(card)
    }
}
