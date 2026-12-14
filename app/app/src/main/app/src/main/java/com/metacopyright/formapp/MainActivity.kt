package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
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

class MainActivity : Activity() {

    companion object {
        private const val BRAND_NAME = "Metacopyright"
        private const val META_COPYRIGHT_URL = "https://help.meta.com/requests/1523801815366035"
        private const val PROTON_MAIL_URL = "https://account.proton.me/mail/signup"
    }

    private enum class ScreenMode {
        HOME,
        PAYMENT,
        COPYRIGHT_FORM,
        PROTON_MAIL,
        MONITORING,
        VPN_PROXY
    }

    private val bgImages = listOf(
        "day_mountain",
        "night_castle",
        "castle_bg",
        "metacopyright_logo",
        "apple_logo",
        "payment_car",
        "qr_payment",
        "monitor_dark_bg",
        "purple_lambo"
    )

    private var bgIndex = 0
    private var isDarkTheme = false
    private var currentMode = ScreenMode.HOME

    // Workflow states
    private var protonSessionActive = false
    private var codeRequestedFromForm = false
    private var codeCopiedInProton = false
    private var vpnConnected = false
    private var selectedProxyNode = "Singapore Edge #01 (18 ms)"

    private val prefs by lazy {
        getSharedPreferences("metacopyright_studio_prefs", Context.MODE_PRIVATE)
    }

    private lateinit var rootLayout: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgScrimView: View

    private lateinit var mainVerticalShell: LinearLayout
    private lateinit var topBarHost: LinearLayout
    private lateinit var stageFrame: FrameLayout

    private lateinit var nativeScrollView: ScrollView
    private lateinit var contentContainer: LinearLayout

    private var metaFormWebView: WebView? = null
    private var protonMailWebView: WebView? = null

    private val monitoredAccounts = mutableListOf(
        Triple("@techworld", "Active", "09:41 AM"),
        Triple("@viralpage", "Unavailable", "09:40 AM"),
        Triple("@digitalcreator", "Active", "09:39 AM")
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bgIndex = prefs.getInt("bg_index", 0).coerceIn(0, bgImages.lastIndex)
        isDarkTheme = prefs.getBoolean("dark_theme", false)
        vpnConnected = prefs.getBoolean("vpn_connected", false)
        selectedProxyNode = prefs.getString("proxy_node", selectedProxyNode) ?: selectedProxyNode

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#0F172A")
            window.navigationBarColor = Color.parseColor("#0F172A")
        }

        rootLayout = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        bgImageView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
        }

        bgScrimView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        mainVerticalShell = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }

        topBarHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        }

        nativeScrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
            setPadding(dp(14), dp(6), dp(14), dp(24))
        }

        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        nativeScrollView.addView(contentContainer)
        stageFrame.addView(nativeScrollView)

        mainVerticalShell.addView(topBarHost)
        mainVerticalShell.addView(stageFrame)

        rootLayout.addView(bgImageView)
        rootLayout.addView(bgScrimView)
        rootLayout.addView(mainVerticalShell)
        setContentView(rootLayout)

        renderScreen()
    }

    override fun onBackPressed() {
        when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> {
                if (metaFormWebView?.canGoBack() == true) {
                    metaFormWebView?.goBack()
                } else {
                    currentMode = ScreenMode.HOME
                    renderScreen()
                }
            }
            ScreenMode.PROTON_MAIL -> {
                if (protonMailWebView?.canGoBack() == true) {
                    protonMailWebView?.goBack()
                } else {
                    currentMode = ScreenMode.HOME
                    renderScreen()
                }
            }
            ScreenMode.HOME -> super.onBackPressed()
            else -> {
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        }
    }

    override fun onDestroy() {
        metaFormWebView?.destroy()
        protonMailWebView?.destroy()
        super.onDestroy()
    }

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
    )

    private fun createBrandLogoDrawable(): Drawable = object : Drawable() {
        override fun draw(canvas: Canvas) {
            val w = bounds.width().toFloat()
            val h = bounds.height().toFloat()
            if (w <= 0f || h <= 0f) return

            val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f, 0f, w, h,
                    intArrayOf(
                        Color.parseColor("#F1F5F9"),
                        Color.parseColor("#CBD5E1"),
                        Color.parseColor("#94A3B8")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawRoundRect(0f, 0f, w, h, w * 0.28f, h * 0.28f, bgPaint)

            val cx = w * 0.5f
            val cy = h * 0.54f
            val rx = w * 0.26f
            val ry = h * 0.25f

            val bodyPath = Path().apply {
                addOval(cx - rx, cy - ry, cx + rx, cy + ry, Path.Direction.CW)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    cx - rx, cy - ry, cx + rx, cy + ry,
                    intArrayOf(
                        Color.parseColor("#1E293B"),
                        Color.parseColor("#475569"),
                        Color.parseColor("#E2E8F0"),
                        Color.parseColor("#0F172A")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawPath(bodyPath, bodyPaint)

            val prismPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = (w * 0.045f).coerceAtLeast(1.5f)
                shader = LinearGradient(
                    cx - rx, cy - ry, cx + rx, cy + ry,
                    intArrayOf(
                        Color.parseColor("#38BDF8"),
                        Color.parseColor("#F97316"),
                        Color.parseColor("#A855F7")
                    ),
                    null,
                    Shader.TileMode.CLAMP
                )
            }
            canvas.drawArc(
                cx - rx * 0.85f,
                cy - ry * 0.85f,
                cx + rx * 0.85f,
                cy + ry * 0.85f,
                215f,
                110f,
                false,
                prismPaint
            )

            val leafPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#0F172A")
            }
            canvas.drawOval(
                cx + w * 0.02f,
                h * 0.14f,
                cx + w * 0.17f,
                h * 0.29f,
                leafPaint
            )
        }

        override fun setAlpha(alpha: Int) {}
        override fun setColorFilter(colorFilter: android.graphics.ColorFilter?) {}
        @Deprecated("Deprecated in Java")
        override fun getOpacity(): Int = android.graphics.PixelFormat.TRANSLUCENT
    }

    private fun resolveBrandLogoDrawable(): Drawable {
        val names = listOf("metacopyright_logo", "app_logo", "logo", "apple_logo")
        for (name in names) {
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) {
                @Suppress("DEPRECATION")
                val d = resources.getDrawable(id)
                if (d != null) return d
            }
        }
        return createBrandLogoDrawable()
    }

    private fun applyBackgroundAndScrim() {
        val resId = resources.getIdentifier(bgImages[bgIndex], "drawable", packageName)
        if (resId != 0) {
            bgImageView.setImageResource(resId)
        } else {
            bgImageView.setImageDrawable(
                ColorDrawable(Color.parseColor(if (isDarkTheme) "#090D16" else "#DCE8F5"))
            )
        }
        bgScrimView.setBackgroundColor(
            Color.parseColor(if (isDarkTheme) "#99050811" else "#59E6F2EE")
        )
    }

    private fun primaryTextColor(): Int =
        Color.parseColor(if (isDarkTheme) "#F8FAFC" else "#0F172A")

    private fun secondaryTextColor(): Int =
        Color.parseColor(if (isDarkTheme) "#CBD5E1" else "#475569")

    private fun glassCard(
        cornerDp: Int = 18,
        padH: Int = 16,
        padV: Int = 16,
        accentHex: String? = null
    ): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(padH), dp(padV), dp(padH), dp(padV))
        background = GradientDrawable().apply {
            cornerRadius = dp(cornerDp).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#CC111827" else "#D9FFFFFF"))
            val strokeCol = when {
                accentHex != null -> accentHex
                isDarkTheme -> "#44FFFFFF"
                else -> "#99FFFFFF"
            }
            setStroke(dp(1), Color.parseColor(strokeCol))
        }
    }

    private fun liquidGlassPillButton(
        label: String,
        tintHex: String = "#16A34A",
        textHex: String? = null,
        onClick: () -> Unit
    ): Button = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(
            Color.parseColor(textHex ?: if (isDarkTheme) "#F8FAFC" else "#0F172A")
        )
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#B81E293B" else "#D9FFFFFF"))
            setStroke(dp(1), Color.parseColor(tintHex))
        }
        setPadding(dp(14), dp(7), dp(14), dp(7))
        setOnClickListener { onClick() }
    }

    private fun solidActionButton(
        label: String,
        bgHex: String,
        textHex: String = "#FFFFFF",
        onClick: () -> Unit
    ): Button = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(Color.parseColor(textHex))
        background = GradientDrawable().apply {
            cornerRadius = dp(14).toFloat()
            setColor(Color.parseColor(bgHex))
            setStroke(dp(1), Color.parseColor("#44FFFFFF"))
        }
        setPadding(dp(14), dp(10), dp(14), dp(10))
        setOnClickListener { onClick() }
    }

    private fun renderScreen() {
        applyBackgroundAndScrim()
        rebuildTopLiquidChrome()

        nativeScrollView.visibility =
            if (currentMode == ScreenMode.COPYRIGHT_FORM || currentMode == ScreenMode.PROTON_MAIL) {
                View.GONE
            } else {
                View.VISIBLE
            }

        metaFormWebView?.visibility =
            if (currentMode == ScreenMode.COPYRIGHT_FORM) View.VISIBLE else View.GONE

        protonMailWebView?.visibility =
            if (currentMode == ScreenMode.PROTON_MAIL) View.VISIBLE else View.GONE

        when (currentMode) {
            ScreenMode.HOME -> renderHomeScreen()
            ScreenMode.PAYMENT -> renderPaymentScreen()
            ScreenMode.COPYRIGHT_FORM -> ensureMetaFormWebView()
            ScreenMode.PROTON_MAIL -> ensureProtonMailWebView()
            ScreenMode.MONITORING -> renderMonitoringScreen()
            ScreenMode.VPN_PROXY -> renderVpnProxyScreen()
        }
    }

    private fun rebuildTopLiquidChrome() {
        topBarHost.removeAllViews()

        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }

        val logoFrame = FrameLayout(this).apply {
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(if (isDarkTheme) "#B31E293B" else "#E6FFFFFF"))
                setStroke(dp(1), Color.parseColor("#66FFFFFF"))
            }
            setPadding(dp(3), dp(3), dp(3), dp(3))
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                rightMargin = dp(8)
            }
        }
        logoFrame.addView(ImageView(this).apply {
            setImageDrawable(resolveBrandLogoDrawable())
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        })
        bar.addView(logoFrame)

        bar.addView(TextView(this).apply {
            text = BRAND_NAME
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(19f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })

        if (currentMode == ScreenMode.PROTON_MAIL && protonSessionActive) {
            bar.addView(
                liquidGlassPillButton("Back to Home", "#38BDF8") {
                    currentMode = ScreenMode.HOME
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(36)
                    ).apply { rightMargin = dp(6) }
                }
            )
        } else if (currentMode != ScreenMode.HOME) {
            bar.addView(
                liquidGlassPillButton("Home", "#38BDF8") {
                    currentMode = ScreenMode.HOME
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(36)
                    ).apply { rightMargin = dp(6) }
                }
            )
        }

        bar.addView(
            liquidGlassPillButton(
                "☀  ☾",
                if (isDarkTheme) "#FBBF24" else "#0F172A"
            ) {
                isDarkTheme = !isDarkTheme
                prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
                renderScreen()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(36)
                )
            }
        )

        topBarHost.addView(bar)

        val stripScroll = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            isHorizontalScrollBarEnabled = false
        }
        val stripRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        if (currentMode == ScreenMode.COPYRIGHT_FORM) {
            stripRow.addView(
                liquidGlassPillButton(
                    if (codeRequestedFromForm) "Code Requested ✓" else "Request Code",
                    "#2563EB"
                ) {
                    codeRequestedFromForm = true
                    Toast.makeText(
                        this,
                        "Code requested — Switch to Proton Mail enabled",
                        Toast.LENGTH_SHORT
                    ).show()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.WRAP_CONTENT,
                        dp(38)
                    ).apply { rightMargin = dp(8) }
                }
            )

            if (codeRequestedFromForm) {
                stripRow.addView(
                    liquidGlassPillButton("Switch to Proton Mail →", "#8B5CF6") {
                  
