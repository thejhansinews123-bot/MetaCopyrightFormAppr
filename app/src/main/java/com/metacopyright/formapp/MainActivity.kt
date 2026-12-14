package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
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
        HOME, PAYMENT, COPYRIGHT_FORM, PROTON_MAIL, MONITORING, VPN_PROXY
    }

    private val bgImages = listOf(
        "day_mountain", "night_castle", "castle_bg", "metacopyright_logo",
        "apple_logo", "payment_car", "qr_payment", "monitor_dark_bg", "purple_lambo"
    )

    private var bgIndex = 0
    private var isDarkTheme = false
    private var currentMode = ScreenMode.HOME
    private var protonSessionActive = false
    private var codeRequestedFromForm = false
    private var codeCopiedInProton = false
    private var vpnConnected = false
    private var selectedProxyNode = "Singapore Edge #01 (18 ms)"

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
            @Suppress("DEPRECATION")
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#0F172A")
            window.navigationBarColor = Color.parseColor("#0F172A")
        }

        val rootLayout = FrameLayout(this)
        bgImageView = ImageView(this).apply { scaleType = ImageView.ScaleType.CENTER_CROP }
        bgScrimView = View(this)

        val shell = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        topBarHost = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(12), dp(10), dp(12), dp(6))
        }
        stageFrame = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f)
        }
        nativeScrollView = ScrollView(this).apply {
            isFillViewport = true
            setPadding(dp(14), dp(6), dp(14), dp(24))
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

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() {
        when (currentMode) {
            ScreenMode.COPYRIGHT_FORM -> if (metaFormWebView?.canGoBack() == true) metaFormWebView?.goBack() else goHome()
            ScreenMode.PROTON_MAIL -> if (protonMailWebView?.canGoBack() == true) protonMailWebView?.goBack() else goHome()
            ScreenMode.HOME -> {
                @Suppress("DEPRECATION")
                super.onBackPressed()
            }
            else -> goHome()
        }
    }

    override fun onDestroy() {
        metaFormWebView?.destroy()
        protonMailWebView?.destroy()
        super.onDestroy()
    }

    private fun goHome() {
        currentMode = ScreenMode.HOME
        renderScreen()
    }

    private fun dp(v: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, v.toFloat(), resources.displayMetrics
    ).toInt()

    private fun sp(v: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, v, resources.displayMetrics
    )

    private fun primaryTextColor(): Int = Color.parseColor(if (isDarkTheme) "#F8FAFC" else "#0F172A")
    private fun secondaryTextColor(): Int = Color.parseColor(if (isDarkTheme) "#CBD5E1" else "#475569")

    private fun applyBackgroundAndScrim() {
        val id = resources.getIdentifier(bgImages[bgIndex], "drawable", packageName)
        if (id != 0) bgImageView.setImageResource(id)
        else bgImageView.setImageDrawable(ColorDrawable(Color.parseColor(if (isDarkTheme) "#090D16" else "#DCE8F5")))
        bgScrimView.setBackgroundColor(Color.parseColor(if (isDarkTheme) "#99050811" else "#59E6F2EE"))
    }

    private fun glassCard(accentHex: String? = null): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#CC111827" else "#D9FFFFFF"))
            setStroke(dp(1), Color.parseColor(accentHex ?: if (isDarkTheme) "#44FFFFFF" else "#99FFFFFF"))
        }
    }

    private fun pillBtn(label: String, tintHex: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(primaryTextColor())
        background = GradientDrawable().apply {
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#B81E293B" else "#D9FFFFFF"))
            setStroke(dp(1), Color.parseColor(tintHex))
        }
        setPadding(dp(14), dp(7), dp(14), dp(7))
        setOnClickListener { onClick() }
    }

    private fun actionBtn(label: String, bgHex: String, onClick: () -> Unit): Button = Button(this).apply {
        text = label
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
        setTypeface(typeface, Typeface.BOLD)
        isAllCaps = false
        setTextColor(Color.WHITE)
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
        rebuildTopBar()

        val webMode = currentMode == ScreenMode.COPYRIGHT_FORM || currentMode == ScreenMode.PROTON_MAIL
        nativeScrollView.visibility = if (webMode) View.GONE else View.VISIBLE
        metaFormWebView?.visibility = if (currentMode == ScreenMode.COPYRIGHT_FORM) View.VISIBLE else View.GONE
        protonMailWebView?.visibility = if (currentMode == ScreenMode.PROTON_MAIL) View.VISIBLE else View.GONE

        when (currentMode) {
            ScreenMode.HOME -> renderHomeScreen()
            ScreenMode.PAYMENT -> renderPaymentScreen()
            ScreenMode.COPYRIGHT_FORM -> ensureFormWebView()
            ScreenMode.PROTON_MAIL -> ensureMailWebView()
                        ScreenMode.MONITORING -> renderMonitoringScreen()
            ScreenMode.VPN_PROXY -> renderVpnProxyScreen()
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
        bar.addView(TextView(this).apply {
            text = BRAND_NAME
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(19f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        if (currentMode != ScreenMode.HOME) {
            val backLabel = if (currentMode == ScreenMode.PROTON_MAIL && protonSessionActive) "Back to Home" else "Home"
            bar.addView(pillBtn(backLabel, "#38BDF8") { goHome() }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(36)).apply { rightMargin = dp(6) }
            })
        }
        bar.addView(pillBtn("☀  ☾", if (isDarkTheme) "#FBBF24" else "#0F172A") {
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
                row.addView(pillBtn(if (codeRequestedFromForm) "Code Requested ✓" else "Request Code", "#2563EB") {
                    codeRequestedFromForm = true
                    Toast.makeText(this, "Code requested", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                if (codeRequestedFromForm) {
                    row.addView(pillBtn("Switch to Proton Mail →", "#8B5CF6") {
                        currentMode = ScreenMode.PROTON_MAIL
                        renderScreen()
                    }.apply {
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                    })
                }
            }
            ScreenMode.PROTON_MAIL -> {
                row.addView(pillBtn(if (codeCopiedInProton) "Code Copied ✓" else "Mark Code Copied", "#16A34A") {
                    codeCopiedInProton = true
                    Toast.makeText(this, "Code marked copied", Toast.LENGTH_SHORT).show()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn("Back to Copyright Form", "#2563EB") {
                    currentMode = ScreenMode.COPYRIGHT_FORM
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
            }
            else -> {
                row.addView(pillBtn("Wallpaper", "#06B6D4") {
                    bgIndex = (bgIndex + 1) % bgImages.size
                    prefs.edit().putInt("bg_index", bgIndex).apply()
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                })
                row.addView(pillBtn(if (vpnConnected) "VPN: Connected" else "VPN / Proxy", if (vpnConnected) "#16A34A" else "#F59E0B") {
                    currentMode = ScreenMode.VPN_PROXY
                    renderScreen()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
            }
        }
        scroll.addView(row)
        topBarHost.addView(scroll)
    }

    private fun renderHomeScreen() {
        contentContainer.removeAllViews()
        val hero = glassCard("#38BDF8").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        hero.addView(TextView(this).apply {
            text = "$BRAND_NAME Studio"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(20f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        hero.addView(TextView(this).apply {
            text = "Manage copyright form, Proton Mail codes, monitoring, and VPN proxy."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(4), 0, dp(12))
        })
        val row1 = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
               row1.addView(actionBtn("Copyright Form", "#2563EB") {
            currentMode = ScreenMode.COPYRIGHT_FORM
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
        })
        row1.addView(actionBtn("Proton Mail", "#7C3AED") {
            protonSessionActive = true
            currentMode = ScreenMode.PROTON_MAIL
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) }
        })
        hero.addView(row1)
        contentContainer.addView(hero)

        val tools = glassCard("#10B981").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        val row2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        row2.addView(actionBtn("Monitoring (${monitoredAccounts.size})", "#059669") {
            currentMode = ScreenMode.MONITORING
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(6) }
        })
        row2.addView(actionBtn("Payment / QR", "#D97706") {
            currentMode = ScreenMode.PAYMENT
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(6) }
        })
        tools.addView(row2)
        tools.addView(actionBtn(if (vpnConnected) "VPN: $selectedProxyNode" else "Configure VPN / Proxy", if (vpnConnected) "#0F766E" else "#334155") {
            currentMode = ScreenMode.VPN_PROXY
            renderScreen()
        })
        contentContainer.addView(tools)

        val status = glassCard()
        status.addView(TextView(this).apply {
            text = "Code requested: ${if (codeRequestedFromForm) "Yes" else "Pending"}\n" +
                "Code copied in Proton Mail: ${if (codeCopiedInProton) "Yes" else "Pending"}\n" +
                "Wallpaper: ${bgImages[bgIndex]}"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTextColor(secondaryTextColor())
        })
        contentContainer.addView(status)
    }

    private fun renderPaymentScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#F59E0B")
        card.addView(TextView(this).apply {
            text = "Payment & QR Reference"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        val qrId = resources.getIdentifier("qr_payment", "drawable", packageName)
        if (qrId != 0) {
            card.addView(ImageView(this).apply {
                setImageResource(qrId)
                scaleType = ImageView.ScaleType.FIT_CENTER
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)).apply {
                    topMargin = dp(8)
                    bottomMargin = dp(10)
                }
            })
        }
        val input = EditText(this).apply {
            hint = "Enter UPI ID or transaction reference"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        card.addView(input)
        card.addView(actionBtn("Copy UPI / Reference", "#16A34A") {
            val txt = input.text.toString().trim().ifEmpty { "metacopyright@upi" }
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Payment Ref", txt))
            Toast.makeText(this, "Copied: $txt", Toast.LENGTH_SHORT).show()
        })
        contentContainer.addView(card)
    }

    private fun createWebView(url: String): WebView = WebView(this).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        }
        CookieManager.getInstance().setAcceptCookie(true)
        webChromeClient = WebChromeClient()
        webViewClient = object : WebViewClient() {
            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, u: String?): Boolean {
                if (u.isNullOrBlank() || u.startsWith("http://") || u.startsWith("https://")) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                    true
                } catch (_: Exception) {
                    false
                }
            }
        }
        loadUrl(url)
    }

    private fun ensureFormWebView() {
        if (metaFormWebView == null) {
            metaFormWebView = createWebView(META_COPYRIGHT_URL).also { stageFrame.addView(it) }
        }
        metaFormWebView?.visibility = View.VISIBLE
    }

    private fun ensureMailWebView() {
        if (protonMailWebView == null) {
            protonMailWebView = createWebView(PROTON_MAIL_URL).also { stageFrame.addView(it) }
        }
        protonMailWebView?.visibility = View.VISIBLE
    }

    private fun renderMonitoringScreen() {
        contentContainer.removeAllViews()
        val addCard = glassCard("#10B981").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        addCard.addView(TextView(this).apply {
            text = "Account & Handle Monitoring"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        val input = EditText(this).apply {
            hint = "@handle or profile link"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(8)
                bottomMargin = dp(8)
            }
        }
        addCard.addView(input)
        addCard.addView(actionBtn("Add to Watchlist", "#059669") {
            val raw = input.text.toString().trim()
            if (raw.isEmpty()) {
                Toast.makeText(this, "Please enter a handle", Toast.LENGTH_SHORT).show()
            } else {
                val h = if (raw.startsWith("@") || raw.startsWith("http")) raw else "@$raw"
                monitoredAccounts.add(0, Triple(h, "Active", "Just now"))
                renderMonitoringScreen()
            }
        })
        contentContainer.addView(addCard)

        for ((handle, status, time) in monitoredAccounts) {
            val item = glassCard().apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            }
            item.addView(TextView(this).apply {
                text = "$handle  •  $status ($time)"
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryTextColor())
            })
            contentContainer.addView(item)
        }
    }

    private fun renderVpnProxyScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#F59E0B")
        card.addView(TextView(this).apply {
            text = "VPN & Proxy Diagnostics"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        val net = if (hasActiveNetwork()) "Online" else "Offline"
        card.addView(TextView(this).apply {
            text = "Network: $net\nVPN State: ${if (vpnConnected) "Active" else "Standby"}\nNode: $selectedProxyNode"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(6), 0, dp(10))
        })
        val nodes = listOf("Singapore Edge #01 (18 ms)", "Frankfurt Relay #04 (42 ms)", "US East Gateway #02 (68 ms)")
        for (n in nodes) {
            card.addView(pillBtn(if (selectedProxyNode == n) "✓ $n" else n, if (selectedProxyNode == n) "#16A34A" else "#64748B") {
                selectedProxyNode = n
                prefs.edit().putString("proxy_node", selectedProxyNode).apply()
                renderVpnProxyScreen()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            })
        }
        card.addView(actionBtn(if (vpnConnected) "Disable VPN State" else "Enable VPN State", if (vpnConnected) "#DC2626" else "#16A34A") {
            vpnConnected = !vpnConnected
            prefs.edit().putBoolean("vpn_connected", vpnConnected).apply()
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        })
        card.addView(pillBtn("Open Android VPN Settings", "#38BDF8") {
            try {
                startActivity(Intent(Settings.ACTION_VPN_SETTINGS))
            } catch (_: Exception) {
                AlertDialog.Builder(this).setTitle("VPN Settings").setMessage("Open Settings > VPN.").setPositiveButton("OK", null).show()
            }
        })
        contentContainer.addView(card)
    }

    private fun hasActiveNetwork(): Boolean {
        val cm = getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            val n = cm.activeNetwork ?: return false
            val c = cm.getNetworkCapabilities(n) ?: return false
            c.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
        } else {
            @Suppress("DEPRECATION")
            cm.activeNetworkInfo?.isConnected == true
        }
    }

    private fun attachSmoothPress(target: View, onAction: () -> Unit) {
        target.isClickable = true
        target.isFocusable = true
        target.setOnTouchListener { v, event ->
            when (event.action) {
                android.view.MotionEvent.ACTION_DOWN -> {
                    v.animate()
                        .scaleX(0.965f)
                        .scaleY(0.965f)
                        .alpha(0.92f)
                        .setDuration(90)
                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                        .start()
                }
                android.view.MotionEvent.ACTION_UP -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(150)
                        .setInterpolator(android.view.animation.OvershootInterpolator(1.3f))
                        .start()
                    v.performClick()
                    onAction()
                }
                android.view.MotionEvent.ACTION_CANCEL -> {
                    v.animate()
                        .scaleX(1f)
                        .scaleY(1f)
                        .alpha(1f)
                        .setDuration(140)
                        .setInterpolator(android.view.animation.DecelerateInterpolator())
                        .start()
                }
            }
            true
        }
    }

    private fun buildGateScreenUI() {
        bodyCol.removeAllViews()

        val planCard = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val rowTop = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val leftCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        val badge = TextView(this).apply {
            text = "👑  Premium Plan"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#3E2700"))
            background = pillBg("#F6D06F", 999f)
            setPadding(dp(12), dp(5), dp(12), dp(5))
        }
        val priceTv = TextView(this).apply {
            text = "₹359"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 30f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
            setPadding(0, dp(8), 0, 0)
        }
        val subTv = TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f)
            setTextColor(secondaryText())
            setPadding(0, dp(2), 0, 0)
        }
        leftCol.addView(badge)
        leftCol.addView(priceTv)
        leftCol.addView(subTv)

        val subBtn = TextView(this).apply {
            text = "Subscribe Now  →"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(18), dp(12), dp(18), dp(12))
        }
        attachSmoothPress(subBtn) {
            screen = Screen.PAYMENT
            render()
        }

        rowTop.addView(leftCol)
        rowTop.addView(subBtn)
        planCard.addView(rowTop)
        bodyCol.addView(planCard)
    }

        val keyCard = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val keyTitle = TextView(this).apply {
            text = "Enter Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 17f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
        }
        val keyInput = EditText(this).apply {
            hint = "Enter your access key"
            setTextColor(primaryText())
            setHintTextColor(secondaryText())
            background = pillBg(if (isDark) "#1A2234" else "#F2F6FA", 16f)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val loginBtn = TextView(this).apply {
            text = "→  Login"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(18), dp(14), dp(18), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        attachSmoothPress(loginBtn) {
            tryUnlockWithKey(keyInput.text.toString())
        }
        keyCard.addView(keyTitle)
        keyCard.addView(keyInput)
        keyCard.addView(loginBtn)
        bodyCol.addView(keyCard)
}

    private fun buildPaymentUI() {
        bodyCol.removeAllViews()

        val card = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val titleTv = TextView(this).apply {
            text = "Pay & Get Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 19f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
        }
        val qrId = resources.getIdentifier("qr_payment", "drawable", packageName)
        val qrView = ImageView(this).apply {
            scaleType = ImageView.ScaleType.FIT_CENTER
            if (qrId != 0) setImageResource(qrId)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(220)
            ).apply { topMargin = dp(14) }
        }
        val mailTv = TextView(this).apply {
            text = "mail at eduaughjk@proton.me for access key with payment ss and transaction I'd"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(primaryText())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val timeTv = TextView(this).apply {
            text = "within 1-48 hour you will get your access key"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(secondaryText())
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        }
        val backBtn = TextView(this).apply {
            text = "←  Back to Key Login"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(16) }
        }
        attachSmoothPress(backBtn) {
            screen = Screen.GATE
            render()
        }

        card.addView(titleTv)
        card.addView(qrView)
        card.addView(mailTv)
        card.addView(timeTv)
        card.addView(backBtn)
        bodyCol.addView(card)
    }
    
    private fun buildMainHubUI() {
        bodyCol.removeAllViews()

        val metaCard = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
        }
        val metaTitle = TextView(this).apply {
            text = "Meta Copyright"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
        }
        val metaSub = TextView(this).apply {
            text = "Open copyright request & form portal"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(secondaryText())
            setPadding(0, dp(4), 0, dp(12))
        }
        val metaBtn = TextView(this).apply {
            text = "Open Meta Copyright  →"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        attachSmoothPress(metaBtn) {
            screen = Screen.META_WEB
            render()
        }
        metaCard.addView(metaTitle)
        metaCard.addView(metaSub)
        metaCard.addView(metaBtn)
        bodyCol.addView(metaCard)

        val protonCard = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }
        val protonTitle = TextView(this).apply {
            text = "Proton Mail"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
        }
        val protonSub = TextView(this).apply {
            text = "Create or sign in to Proton Mail"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTextColor(secondaryText())
            setPadding(0, dp(4), 0, dp(12))
        }
        val protonBtn = TextView(this).apply {
            text = "Open Proton Mail  →"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
        }
        attachSmoothPress(protonBtn) {
            screen = Screen.PROTON_WEB
            render()
        }
        protonCard.addView(protonTitle)
        protonCard.addView(protonSub)
        protonCard.addView(protonBtn)
        bodyCol.addView(protonCard)
    }
    
    private fun buildTextGeneratorUI() {
        val templates = mutableListOf(
            "This user has copied my original reel from YouTube and uploaded it to Facebook without my permission. I created this video myself and hold full ownership rights over it. I am the authorised user of this content and never gave consent for reposting on another platform. Please review this report and remove the unauthorized copy.",
            "Someone has downloaded my reel from YouTube and reposted it on Facebook claiming or presenting it as their own without authorization. This content belongs strictly to me as its original creator. I am the authorised user with complete rights to manage and distribute this video. Kindly take appropriate action and take down the copied post.",
            "This account has taken my original reel originally published on YouTube and shared it onto Facebook without asking me. I am the rightful creator and authorised user of this work. No license or permission was granted to repost my video on Facebook or any external page. Please remove this infringing content promptly.",
            "An unauthorized user copied my video reel from YouTube and uploaded it to Facebook without my approval. Every clip, edit, and frame in this reel belongs to me as the original creator. I am the authorised user of this content and request immediate removal of this copied upload from the platform.",
            "This Facebook post contains my original reel that was originally posted on YouTube without any permission from me. I am the genuine creator and authorised user of this material. Copying and reuploading my work to another platform violates my rights. Please review my claim and remove the unauthorized video.",
            "This individual has copied my reel from YouTube and reuploaded it on Facebook without authorization. I am the sole creator and authorised user who owns the rights to this content. I have not permitted anyone to reuse or repost my reel elsewhere. Please take action and delete this duplicate post.",
            "Someone copied my original reel from YouTube and posted it on Facebook without my consent. I am the legitimate creator and authorised user of this content, and this upload infringes upon my rights. Please verify this report and remove the copied reel from Facebook as soon as possible.",
            "This user took my reel from YouTube and published it on Facebook without permission. As the original creator and authorised user, I hold full rights over this video. Unauthorized cross-posting of my work is not allowed. Kindly review this submission and remove the copied content.",
            "My original reel from YouTube has been copied and uploaded to Facebook by this user without my permission. I am the authorised user and rightful owner of this content. Please take down this unauthorized copy and protect my original work from further misuse on your platform.",
            "This account copied my reel from YouTube and shared it on Facebook without any authorization from me. I am the original creator and authorised user of this video. Because I never allowed reposting on Facebook, please review this claim and remove the infringing post.",
            "Someone downloaded my reel from YouTube and uploaded it to Facebook without my consent. I am the authorised user and original owner of this content. This repost infringes my rights as a creator. Please take action and remove the copied reel immediately.",
            "This user has copied my original video reel from YouTube to Facebook without permission. I am the authorised user and sole creator of this content, and I did not authorize this upload. Please review my copyright report and take down the unauthorized video.",
            "My original reel from YouTube was copied and posted on Facebook without my approval. I am the authorised user of this content and hold full ownership rights. Unauthorized reuploading of my work should not remain live. Please remove this copied post."
        )
        templates.addAll(
            listOf(
                "This user has copied my original reel from YouTube and posted it on Facebook without my permission. I am the authorised user of this content and hold full ownership rights. Unauthorized reuploading of my work should not remain live. Please remove this copied post.",
                "This account copied my original reel from YouTube and uploaded it to Facebook without asking me. I am the creator and authorised user who owns all rights to this video. No permission was granted for reposting on Facebook. Please take action and remove this infringing copy.",
                "Someone took my reel originally published on YouTube and shared it on Facebook without my consent. I am the authorised user and rightful owner of this content. Copying my work to another platform violates my rights. Please review this report and delete the copied video.",
                "This user downloaded my reel from YouTube and uploaded it to Facebook without my permission. I am the sole creator and authorised user of this material. I never gave permission for this repost. Kindly review my copyright claim and remove the unauthorized post.",
                "My original reel from YouTube has been copied and shared on Facebook without authorization. I am the authorised user of this content and hold complete rights over it. Please take down this unauthorized copy and prevent further misuse of my original reel.",
                "This account has copied my reel from YouTube and posted it on Facebook without my approval. I am the original creator and authorised user of this video. Unauthorized cross-posting of my content is not allowed. Please remove this copied reel from Facebook.",
                "Someone copied my video reel from YouTube and uploaded it to Facebook without my permission. I am the authorised user and legitimate owner of this content. This duplicate post infringes my creator rights. Please review and take down the unauthorized upload.",
                "This user took my original reel from YouTube and reuploaded it on Facebook without permission. I am the authorised user and creator who holds full rights over this content. I have not authorized this upload. Please remove the copied post promptly.",
                "My original reel from YouTube was copied and shared on Facebook without any permission from me. I am the authorised user of this content and own the rights to this video. Please take action and remove this unauthorized copy from the platform.",
                "This account copied my reel from YouTube and uploaded it to Facebook without my consent. I am the authorised user and original creator of this video. Unauthorized reposting infringes my rights. Please review my submission and delete the copied video.",
                "Someone has copied my reel from YouTube and posted it on Facebook without my authorization. I am the authorised user and rightful owner of this content. I never granted permission to repost my video there. Please remove this copied reel immediately.",
                "This user has copied my original reel from YouTube to Facebook without my permission. I am the authorised user of this content and hold full ownership rights. Please take down this unauthorized copy and protect my original content on your platform."
            )
        )

        var idx = 0

        val card = glassCard(24f).apply {
            setPadding(dp(18), dp(18), dp(18), dp(18))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(14) }
        }

        val titleTv = TextView(this).apply {
            text = "Copyright Text Generator (${templates.size} Texts)"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 18f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
        }

        val textBox = TextView(this).apply {
            text = templates[idx]
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTextColor(primaryText())
            background = pillBg(if (isDark) "#141C2B" else "#EEF3F8", 16f)
            setPadding(dp(14), dp(14), dp(14), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val nextBtn = TextView(this).apply {
            text = "Next Text"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
            background = pillBg(if (isDark) "#1E293B" else "#DCE6F2", 999f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }

        val copyBtn = TextView(this).apply {
            text = "Copy Text"
            gravity = Gravity.CENTER
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(16), dp(12), dp(16), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }

        attachSmoothPress(nextBtn) {
            idx = (idx + 1) % templates.size
            textBox.text = templates[idx]
            copyBtn.text = "Copy Text"
        }

        attachSmoothPress(copyBtn) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("Copyright Text", textBox.text.toString()))
            copyBtn.text = "Copied!"
        }

        card.addView(titleTv)
        card.addView(textBox)
        card.addView(nextBtn)
        card.addView(copyBtn)
        bodyCol.addView(card)
    }

    private fun buildWebViewUI(url: String, titleText: String) {
        bodyCol.removeAllViews()

        val barCard = glassCard(20f).apply {
            setPadding(dp(14), dp(12), dp(14), dp(12))
        }
        val barRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val backBtn = TextView(this).apply {
            text = "←  Back"
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.WHITE)
            background = pillBg("#0E6E47", 999f)
            setPadding(dp(14), dp(8), dp(14), dp(8))
        }
        attachSmoothPress(backBtn) {
            screen = Screen.HUB
            render()
        }
        val titleTv = TextView(this).apply {
            text = titleText
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 15.5f)
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryText())
            setPadding(dp(12), 0, 0, 0)
            layoutParams = LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f
            )
        }
        barRow.addView(backBtn)
        barRow.addView(titleTv)
        barCard.addView(barRow)
        bodyCol.addView(barCard)

        val webCard = glassCard(20f).apply {
            setPadding(dp(6), dp(6), dp(6), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(520)
            ).apply { topMargin = dp(12) }
        }
        val webView = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            webViewClient = WebViewClient()
            loadUrl(url)
        }
        webCard.addView(webView)
        bodyCol.addView(webCard)
    }
        private fun render() {
        when (screen) {
            Screen.GATE -> buildGateScreenUI()
            Screen.PAYMENT -> buildPaymentUI()
            Screen.HUB -> {
                buildMainHubUI()
                buildTextGeneratorUI()
            }
            Screen.META_WEB -> buildWebViewUI(
                "https://www.facebook.com/help/contact/208282075874130",
                "Meta Copyright"
            )
            Screen.PROTON_WEB -> buildWebViewUI(
                "https://account.proton.me/login",
                "Proton Mail"
            )
        }
        }
        

}
