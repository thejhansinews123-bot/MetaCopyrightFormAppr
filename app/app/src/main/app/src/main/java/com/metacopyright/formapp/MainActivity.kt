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
import android.os.Environment
import android.provider.Settings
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

            // Prismatic accent highlight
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

            // Leaf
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
                        currentMode = ScreenMode.PROTON_MAIL
                        renderScreen()
                    }.apply {
                   
    private fun renderHomeScreen() {
        contentContainer.removeAllViews()

        val paymentSubmitted = prefs.getBoolean("payment_submitted", false)
        val accessUnlocked = prefs.getBoolean("access_unlocked", false)

        val planCard = glassCard(20, 16, 16, if (paymentSubmitted) "#16A34A" else "#EAB308").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        if (paymentSubmitted) {
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val badge = TextView(this).apply {
                text = "✓"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                background = GradientDrawable().apply {
                    shape = GradientDrawable.OVAL
                    setColor(Color.parseColor("#16A34A"))
                }
                layoutParams = LinearLayout.LayoutParams(dp(46), dp(46)).apply {
                    rightMargin = dp(12)
                }
            }
            val textCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            textCol.addView(TextView(this).apply {
                text = "Payment Request Submitted"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryTextColor())
            })
            textCol.addView(TextView(this).apply {
                text = "You will get your access key within 1–48 business hours."
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
                setTextColor(secondaryTextColor())
                setPadding(0, dp(3), 0, 0)
            })
            row.addView(badge)
            row.addView(textCol)
            planCard.addView(row)
        } else {
            val badge = TextView(this).apply {
                text = "👑  Premium Plan"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#1E293B"))
                background = GradientDrawable().apply {
                    cornerRadius = dp(12).toFloat()
                    setColor(Color.parseColor("#FDE047"))
                }
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }
            planCard.addView(badge)

            val priceRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }
            val priceCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            priceCol.addView(TextView(this).apply {
                text = "₹359 / 1 Month"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryTextColor())
            })
            priceCol.addView(TextView(this).apply {
                text = "Unlock Premium Features"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
                setTextColor(secondaryTextColor())
            })
            val subBtn = solidActionButton("Subscribe Now →", "#15803D") {
                currentMode = ScreenMode.PAYMENT
                renderScreen()
            }
            priceRow.addView(priceCol)
            priceRow.addView(subBtn)
            planCard.addView(priceRow)
        }
        contentContainer.addView(planCard)

        contentContainer.addView(buildFeatureTilePair(
            leftTitle = "Secure VPN",
            leftIcon = "🛡",
            leftTint = "#2563EB",
            leftClick = {
                currentMode = ScreenMode.VPN_PROXY
                renderScreen()
            },
            rightTitle = "Proxy Service",
            rightIcon = "🗄",
            rightTint = "#8B5CF6",
            rightClick = {
                currentMode = ScreenMode.VPN_PROXY
                renderScreen()
            }
        ))

        contentContainer.addView(buildFeatureTilePair(
            leftTitle = "Emails",
            leftIcon = "✉",
            leftTint = "#16A34A",
            leftClick = {
                currentMode = ScreenMode.PROTON_MAIL
                renderScreen()
            },
            rightTitle = "Monitoring Tools",
            rightIcon = "📈",
            rightTint = "#EA580C",
            rightClick = {
                currentMode = ScreenMode.MONITORING
                renderScreen()
            }
        ))

        val strikeCard = glassCard(18, 16, 14, "#0EA5E9").apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
            setOnClickListener {
                currentMode = ScreenMode.COPYRIGHT_FORM
                renderScreen()
            }
        }
        val strikeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        strikeRow.addView(ImageView(this).apply {
            setImageDrawable(resolveBrandLogoDrawable())
            scaleType = ImageView.ScaleType.CENTER_CROP
            layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                rightMargin = dp(12)
            }
        })
        val strikeCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        strikeCol.addView(TextView(this).apply {
            text = "$BRAND_NAME Strike"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        strikeCol.addView(TextView(this).apply {
            text = "Open Meta Copyright Form in-app"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f))
            setTextColor(secondaryTextColor())
        })
        strikeRow.addView(strikeCol)
        strikeRow.addView(
            liquidGlassPillButton("BG", "#64748B") {
                bgIndex = (bgIndex + 1) % bgImages.size
                prefs.edit().putInt("bg_index", bgIndex).apply()
                renderScreen()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    dp(34)
                ).apply { rightMargin = dp(8) }
            }
        )
        strikeRow.addView(TextView(this).apply {
            text = ">"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
            setTextColor(secondaryTextColor())
        })
        strikeCard.addView(strikeRow)
        contentContainer.addView(strikeCard)

        val keyCard = glassCard(20, 16, 16).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }
        val keyTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        keyTop.addView(TextView(this).apply {
            text = "🔑"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#3338BDF8"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(48), dp(48)).apply {
                rightMargin = dp(12)
            }
        })
        val keyTitles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        keyTitles.addView(TextView(this).apply {
            text = "Enter Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        keyTitles.addView(TextView(this).apply {
            text = if (accessUnlocked) "Premium account active" else "Login to your premium account"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
        })
        keyTop.addView(keyTitles)
        keyCard.addView(keyTop)

        val etKey = EditText(this).apply {
            hint = "🔒  Enter your access key"
            setText(prefs.getString("saved_access_key", "") ?: "")
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(primaryTextColor())
            setHintTextColor(Color.parseColor("#94A3B8"))
            setSingleLine(true)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.parseColor(if (isDarkTheme) "#991E293B" else "#E6F8FAFC"))
                setStroke(dp(1), Color.parseColor("#5594A3B8"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        keyCard.addView(etKey)

        keyCard.addView(
            solidActionButton("➔  Login", "#15803D") {
                val keyVal = etKey.text.toString().trim()
                if (keyVal.isEmpty()) {
                    Toast.makeText(this, "Enter access key first", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit()
                        .putString("saved_access_key", keyVal)
                        .putBoolean("access_unlocked", true)
                        .apply()
                    Toast.makeText(this, "Access key saved & unlocked", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(46)
                )
            }
        )
        contentContainer.addView(keyCard)

        val detailsCard = glassCard(18, 16, 14).apply {
            setOnClickListener { showSupportChannelsDialog() }
        }
        val dRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        dRow.addView(TextView(this).apply {
            text = "ℹ"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            background = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#1D4ED8"))
            }
            layoutParams = LinearLayout.LayoutParams(dp(28), dp(28)).apply {
                rightMargin = dp(10)
            }
        })
        val dCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        dCol.addView(TextView(this).apply {
            text = "Details"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15.5f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        dCol.addView(TextView(this).apply {
            text = "Your subscription includes premium access to all features with secure and reliable services."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, 0)
        })
        dRow.addView(dCol)
        dRow.addView(TextView(this).apply {
            text = ">"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
            setTextColor(secondaryTextColor())
        })
        detailsCard.addView(dRow)
        contentContainer.addView(detailsCard)
    }

    private fun buildFeatureTilePair(
        leftTitle: String,
        leftIcon: String,
        leftTint: String,
        leftClick: () -> Unit,
        rightTitle: String,
        rightIcon: String,
        rightTint: String,
        rightClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        fun makeTile(
            title: String,
            icon: String,
            tint: String,
            click: () -> Unit,
            marginRight: Int,
            marginLeft: Int
        ): LinearLayout {
            return glassCard(16, 12, 12, tint).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply {
                    rightMargin = dp(marginRight)
                    leftMargin = dp(marginLeft)
                }
                setOnClickListener { click() }
                addView(TextView(this@MainActivity).apply {
                    text = icon
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
                    gravity = Gravity.CENTER
                    background = GradientDrawable().apply {
                        cornerRadius = dp(12).toFloat()
                        setColor(Color.parseColor("#33" + tint.removePrefix("#")))
                    }
                    layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply {
                        rightMargin = dp(10)
                    }
                })
                addView(TextView(this@MainActivity).apply {
                    text = title
                    setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
                    setTypeface(typeface, Typeface.BOLD)
                    setTextColor(primaryTextColor())
                    maxLines = 2
                    ellipsize = TextUtils.TruncateAt.END
                })
            }
        }

        row.addView(makeTile(leftTitle, leftIcon, leftTint, leftClick, 6, 0))
        row.addView(makeTile(rightTitle, rightIcon, rightTint, rightClick, 0, 6))
        return row
    }

    private fun renderPaymentScreen() {
        contentContainer.removeAllViews()

        val card = glassCard(20, 16, 18, "#16A34A")
        card.addView(TextView(this).apply {
            text = "₹359 / 1 Month"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            gravity = Gravity.CENTER
        })
        card.addView(TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, dp(14))
        })

        val qrBox = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(16), dp(18), dp(16), dp(18))
            background = GradientDrawable().apply {
                cornerRadius = dp(14).toFloat()
                setColor(Color.WHITE)
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        val qrResId = resources.getIdentifier("qr_payment", "drawable", packageName)
        if (qrResId != 0) {
            qrBox.addView(ImageView(this).apply {
                setImageResource(qrResId)
                layoutParams = LinearLayout.LayoutParams(dp(190), dp(190))
            })
        } else {
            qrBox.addView(TextView(this).apply {
                text = "▣  SCAN QR FOR ₹359  ▣"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(Color.parseColor("#0F172A"))
                gravity = Gravity.CENTER
            })
        }
        card.addView(qrBox)

        card.addView(
            solidActionButton("⬇  Download QR", "#15803D") {
                try {
                    val baseDir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
                    if (!baseDir.exists()) baseDir.mkdirs()
                    val qrFile = File(baseDir, "metacopyright_qr_359.txt")
                    FileOutputStream(qrFile).use {
                        it.write("$BRAND_NAME Plan: ₹359 / 1 Month\nQR Reference: MC-QR-359".toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(this, "Saved ${qrFile.name}", Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Toast.makeText(this, "QR save failed: ${e.message}", Toast.LENGTH_SHORT).show()
                }
            }.apply {
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    dp(44)
                ).apply { bottomMargin = dp(14) }
            }
        )

        val etUtr = EditText(this).apply {
            hint = "Enter UTR / Transaction ID"
            setText(prefs.getString("payment_utr", "") ?: "")
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(primaryTextColor())
            setHintTextColor(Color.parseColor("#94A3B8"))
            setSingleLine(true)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                cornerRadius = dp(12).toFloat()
                setColor(Color.parseColor(if (isDarkTheme) "#991E293B" else "#F8FAFC"))
                setStroke(dp(1), Color.parseColor("#5594A3B8"))
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }
        card.addView(etUtr)

        val etPayMail = EditText(this).apply {
            hint = "Give your working mail for access key"
            setText(prefs.getString("payment_mail", "") ?: "")
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
            setTextColor(primaryTextColor())
            setHintTextColor(Color.parseColor("#94A3B8"))
            setSingleLine(true)
            setPadding(dp(12), dp(11), dp(12), dp(11))
            background = GradientDrawable().apply {
                cornerR
