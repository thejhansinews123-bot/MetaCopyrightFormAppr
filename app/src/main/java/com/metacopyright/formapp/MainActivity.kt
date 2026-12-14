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
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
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
    }

    private enum class ScreenMode {
        GATE, PAYMENT, MAIN_HUB, COPYRIGHT_FORM, PROTON_MAIL, VPN_PROXY, TEXT_GENERATOR
    }

    private val bgImages = listOf(
        "day_mountain", "castle_bg", "night_castle", "payment_car",
        "qr_payment", "metacopyright_logo", "apple_logo", "purple_lambo"
    )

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

    private var bgIndex = 0
    private var isDarkTheme = false
    private var currentMode = ScreenMode.GATE
    private var isUnlocked = false
    private var codeRequestedFromForm = false
    private var codeCopiedInProton = false
    private var vpnConnected = false
    private var templateIndex = 0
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

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bgIndex = prefs.getInt("bg_index", 0).coerceIn(0, bgImages.lastIndex)
        isDarkTheme = prefs.getBoolean("dark_theme", false)
        vpnConnected = prefs.getBoolean("vpn_connected", false)
        isUnlocked = prefs.getBoolean("unlocked", false)
        selectedProxyNode = prefs.getString("proxy_node", selectedProxyNode) ?: selectedProxyNode
        currentMode = if (isUnlocked) ScreenMode.MAIN_HUB else ScreenMode.GATE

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
        super.onDestroy()
    }

    private fun goHome() {
        currentMode = if (isUnlocked) ScreenMode.MAIN_HUB else ScreenMode.GATE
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
        val activeBg = when (currentMode) {
            ScreenMode.PAYMENT -> "payment_car"
            ScreenMode.MAIN_HUB -> "castle_bg"
            else -> bgImages[bgIndex]
        }
        val id = resources.getIdentifier(activeBg, "drawable", packageName)
        if (id != 0) bgImageView.setImageResource(id)
        else bgImageView.setImageDrawable(ColorDrawable(Color.parseColor(if (isDarkTheme) "#090D16" else "#DCE8F5")))
        bgScrimView.setBackgroundColor(Color.parseColor(if (isDarkTheme) "#99050811" else "#48E6F2EE"))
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
            cornerRadius = dp(20).toFloat()
            setColor(Color.parseColor(if (isDarkTheme) "#CC111827" else "#D9FFFFFF"))
            setStroke(dp(1), Color.parseColor(accentHex ?: if (isDarkTheme) "#44FFFFFF" else "#99FFFFFF"))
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
        background = pillBg(if (isDarkTheme) "#B81E293B" else "#D9FFFFFF", 20f, tintHex)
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
        background = pillBg(bgHex, 999f, "#44FFFFFF")
        setPadding(dp(16), dp(11), dp(16), dp(11))
        attachSmoothPress(this, onClick)
    }

    private fun copyToClipboard(label: String, value: String) {
        val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText(label, value))
        Toast.makeText(this, "$label copied", Toast.LENGTH_SHORT).show()
    }

    private fun showSupportDialog() {
        val msg = "Stay connected with us\n\n" +
            "Official Channel: $TELEGRAM_CHANNEL_URL\n" +
            "Our Community: $TELEGRAM_COMMUNITY_URL\n" +
            "Methods: $TELEGRAM_METHODS_URL\n" +
            "YouTube Channel: $YOUTUBE_CHANNEL_URL\n\n" +
            "Support Contacts\n" +
            "Telegram Support: $TELEGRAM_SUPPORT_URL\n" +
            "WhatsApp Support: $WHATSAPP_SUPPORT_NUMBER\n" +
            "Email: $SUPPORT_EMAIL\n\n" +
            "We're here to help you! Feel free to reach out for any support or queries."
        AlertDialog.Builder(this)
            .setTitle("Support & Channels")
            .setMessage(msg)
            .setPositiveButton("Copy Email") { _, _ -> copyToClipboard("Support Email", SUPPORT_EMAIL) }
            .setNegativeButton("Close", null)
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
            ScreenMode.VPN_PROXY -> renderVpnProxyScreen()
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
            background = pillBg(if (isDarkTheme) "#CC1E293B" else "#E6FFFFFF", 14f, "#55FFFFFF")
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
                        layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38)).apply { rightMargin = dp(8) }
                    })
                }
                row.addView(pillBtn("Reload Form", "#0E6E47") {
                    metaFormWebView?.reload()
                }.apply {
                    layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
                })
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
        scroll.addView(row)
        topBarHost.addView(scroll)
    }

    private fun createTileCard(title: String, subtitle: String, accentHex: String, onClick: () -> Unit): LinearLayout =
        glassCard(accentHex).apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            addView(TextView(this@MainActivity).apply {
                text = title
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14.5f))
                setTypeface(typeface, Typeface.BOLD)
                setTextColor(primaryTextColor())
            })
            addView(TextView(this@MainActivity).apply {
                text = subtitle
                maxLines = 1
                ellipsize = TextUtils.TruncateAt.END
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(11.5f))
                setTextColor(secondaryTextColor())
                setPadding(0, dp(2), 0, 0)
            })
            attachSmoothPress(this, onClick)
        }

    private fun renderGateScreen() {
        contentContainer.removeAllViews()

        val planCard = glassCard("#0E6E47").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        planCard.addView(TextView(this).apply {
            text = "👑  Premium Plan"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(Color.parseColor("#92400E"))
            background = pillBg("#FDE68A", 999f)
            setPadding(dp(10), dp(4), dp(10), dp(4))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(6)
            }
        })
        val planRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val priceCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }
        priceCol.addView(TextView(this).apply {
            text = "₹359  / 1 Month"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        priceCol.addView(TextView(this).apply {
            text = "Unlock Premium Features"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
        })
        planRow.addView(priceCol)
        planRow.addView(actionBtn("Subscribe Now  →", "#0E6E47") {
            currentMode = ScreenMode.PAYMENT
            renderScreen()
        })
        planCard.addView(planRow)
        contentContainer.addView(planCard)

        val lockMsg = {
            Toast.makeText(this, "Pehle Access Key login karein ya Subscribe karein", Toast.LENGTH_SHORT).show()
        }
        val gridRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        gridRow1.addView(createTileCard("Secure VPN", "Shield & Relay", "#2563EB", lockMsg).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) }
        })
        gridRow1.addView(createTileCard("Proxy Service", selectedProxyNode.substringBefore(" ("), "#7C3AED", lockMsg).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) }
        })
        contentContainer.addView(gridRow1)

        val gridRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        gridRow2.addView(createTileCard("Emails", "Proton & Meta Form", "#10B981", lockMsg).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) }
        })
        gridRow2.addView(createTileCard("Text Generator", "25 Notice Templates", "#F59E0B", lockMsg).apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) }
        })
        contentContainer.addView(gridRow2)

        val keyCard = glassCard("#0E6E47").apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        keyCard.addView(TextView(this).apply {
            text = "Enter Access Key"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        keyCard.addView(TextView(this).apply {
            text = "Login to your premium account"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, dp(8))
        })
        val keyInput = EditText(this).apply {
            hint = "🔒  Enter your access key"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            background = pillBg(if (isDarkTheme) "#991E293B" else "#EEF2F7", 14f, "#5594A3B8")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        keyCard.addView(keyInput)
        keyCard.addView(actionBtn("→  Login", "#0E6E47") {
            val entered = keyInput.text.toString().trim()
            if (entered.length >= 4) {
                isUnlocked = true
                prefs.edit().putBoolean("unlocked", true).apply()
                currentMode = ScreenMode.MAIN_HUB
                renderScreen()
            } else {
                Toast.makeText(this, "Enter valid access key", Toast.LENGTH_SHORT).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        contentContainer.addView(keyCard)

        val detailsCard = glassCard().apply {
            attachSmoothPress(this) { showSupportDialog() }
        }
        detailsCard.addView(TextView(this).apply {
            text = "ⓘ  Details  ›"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        detailsCard.addView(TextView(this).apply {
            text = "Your subscription includes premium access to all features with secure and reliable services."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(4), 0, 0)
        })
        contentContainer.addView(detailsCard)
    }

    private fun renderMainHubScreen() {
        contentContainer.removeAllViews()

        val strikeCard = glassCard("#2563EB").apply {
            setPadding(dp(16), dp(18), dp(16), dp(18))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(14)
            }
            attachSmoothPress(this) {
                currentMode = ScreenMode.COPYRIGHT_FORM
                renderScreen()
            }
        }
        val strikeRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val appleId = resources.getIdentifier("apple_logo", "drawable", packageName)
        if (appleId != 0) {
            strikeRow.addView(ImageView(this).apply {
                setImageResource(appleId)
                scaleType = ImageView.ScaleType.CENTER_CROP
                layoutParams = LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) }
            })
        }
        strikeRow.addView(TextView(this).apply {
            text = "Meta Copyright Strike"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(17f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        strikeRow.addView(TextView(this).apply {
            text = "›"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(secondaryTextColor())
        })
        strikeCard.addView(strikeRow)
        contentContainer.addView(strikeCard)

        val hubRow1 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        hubRow1.addView(createTileCard("Email", "Proton Mail", "#8B5CF6") {
            currentMode = ScreenMode.PROTON_MAIL
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(5) }
        })
        hubRow1.addView(createTileCard("Proxy", if (vpnConnected) "Connected" else "VPN & Nodes", "#0E6E47") {
            currentMode = ScreenMode.VPN_PROXY
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(5) }
        })
        contentContainer.addView(hubRow1)

        val hubRow2 = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        hubRow2.addView(createTileCard("Text Generator", "${copyrightTemplates.size} Notice Templates", "#2563EB") {
            currentMode = ScreenMode.TEXT_GENERATOR
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        })
        contentContainer.addView(hubRow2)

        contentContainer.addView(pillBtn("Lock / Gate View", "#94A3B8") {
            isUnlocked = false
            prefs.edit().putBoolean("unlocked", false).apply()
            currentMode = ScreenMode.GATE
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(38))
        })
    }

    private fun renderPaymentScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#0E6E47")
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
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(220)).apply {
                    bottomMargin = dp(10)
                }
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
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        })

        card.addView(TextView(this).apply {
            text = "Enter Payment Details"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
            setPadding(0, 0, 0, dp(8))
        })

        val utrInput = EditText(this).apply {
            hint = "Enter UTR / Transaction ID"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            background = pillBg(if (isDarkTheme) "#991E293B" else "#EEF2F7", 14f, "#5594A3B8")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        val mailInput = EditText(this).apply {
            hint = "Give your working mail for access key"
            setTextColor(primaryTextColor())
            setHintTextColor(secondaryTextColor())
            background = pillBg(if (isDarkTheme) "#991E293B" else "#EEF2F7", 14f, "#5594A3B8")
            setPadding(dp(14), dp(10), dp(14), dp(10))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        }
        card.addView(utrInput)
        card.addView(mailInput)
        card.addView(actionBtn("➤  Submit Payment Request", "#0E6E47") {
            val utr = utrInput.text.toString().trim()
            val email = mailInput.text.toString().trim()
            if (utr.isEmpty() || email.isEmpty()) {
                Toast.makeText(this, "Enter UTR and working email", Toast.LENGTH_SHORT).show()
            } else {
                copyToClipboard("Payment Request", "UTR: $utr | Mail: $email | Support: $SUPPORT_EMAIL")
                Toast.makeText(
                    this,
                    "Mail screenshot & UTR to $SUPPORT_EMAIL. Key in 1–48 business hours.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(10)
            }
        })

        card.addView(TextView(this).apply {
            text = "ⓘ  You will get your access key within 1–48 business hours."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
        })
        contentContainer.addView(card)
    }

    private fun saveQrDrawableToDownloads(): Boolean {
        val id = resources.getIdentifier("qr_payment", "drawable", packageName)
        if (id == 0) return false
        return try {
            val dir = getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: filesDir
            val outFile = File(dir, "metacopyright_qr.png")
            resources.openRawResource(id).use { input ->
                FileOutputStream(outFile).use { output -> input.copyTo(output) }
            }
            true
        } catch (_: Exception) {
            false
        }
    }

    private fun createWebView(url: String): WebView = WebView(this).apply {
        settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            databaseEnabled = true
            allowFileAccess = true
            allowContentAccess = true
            setSupportMultipleWindows(true)
            javaScriptCanOpenWindowsAutomatically = true
            loadWithOverviewMode = true
            useWideViewPort = true
            mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
            userAgentString = "Mozilla/5.0 (Linux; Android 13; Mobile) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        }
            val webViewTarget = this
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                setAcceptThirdPartyCookies(webViewTarget, true)
            }
        }

        webChromeClient = object : WebChromeClient() {
            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                transport.webView = view
                resultMsg.sendToTarget()
                return true
            }
        }
        webViewClient = object : WebViewClient() {
            @Deprecated("Deprecated in Java")
            override fun shouldOverrideUrlLoading(view: WebView?, u: String?): Boolean {
                if (u.isNullOrBlank() || u.startsWith("http://") || u.startsWith("https://")) return false
                return try {
                    startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(u)))
                    true
                } catch (_: Exception) {
                    true
                }
            }
        }
        loadUrl(url)
    }

    private fun ensureFormWebView() {
        if (metaFormWebView == null) {
            metaFormWebView = createWebView(META_COPYRIGHT_URL).apply {
                visibility = View.GONE
            }
            stageFrame.addView(metaFormWebView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        metaFormWebView?.visibility = View.VISIBLE
    }

    private fun ensureMailWebView() {
        if (protonMailWebView == null) {
            protonMailWebView = createWebView(PROTON_MAIL_URL).apply {
                visibility = View.GONE
            }
            stageFrame.addView(protonMailWebView, ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
        }
        protonMailWebView?.visibility = View.VISIBLE
    }

    private fun renderVpnProxyScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#0E6E47")
        card.addView(TextView(this).apply {
            text = "VPN & Proxy Status"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        card.addView(TextView(this).apply {
            text = "Node: $selectedProxyNode\nStatus: ${if (vpnConnected) "Connected" else "Disconnected"}"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(6), 0, dp(12))
        })

        val nodes = listOf(
            "Singapore Edge #01 (18 ms)",
            "Mumbai Shield #02 (24 ms)",
            "Frankfurt Relay #04 (96 ms)"
        )
        for (node in nodes) {
            card.addView(pillBtn(node, if (selectedProxyNode == node) "#0E6E47" else "#38BDF8") {
                selectedProxyNode = node
                prefs.edit().putString("proxy_node", node).apply()
                renderScreen()
            }.apply {
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            })
        }

        card.addView(actionBtn(if (vpnConnected) "Disconnect" else "Connect VPN / Proxy", if (vpnConnected) "#DC2626" else "#0E6E47") {
            vpnConnected = !vpnConnected
            prefs.edit().putBoolean("vpn_connected", vpnConnected).apply()
            renderScreen()
        })
        contentContainer.addView(card)
    }

    private fun renderTextGeneratorScreen() {
        contentContainer.removeAllViews()
        val card = glassCard("#0E6E47")
        card.addView(TextView(this).apply {
            text = "Copyright Text Generator (${templateIndex + 1}/${copyrightTemplates.size})"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(18f))
            setTypeface(typeface, Typeface.BOLD)
            setTextColor(primaryTextColor())
        })
        card.addView(TextView(this).apply {
            text = "YouTube-to-Facebook Copyright Notice Templates"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
            setTextColor(secondaryTextColor())
            setPadding(0, dp(2), 0, dp(10))
        })

        val box = glassCard().apply {
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        box.addView(TextView(this).apply {
            text = copyrightTemplates[templateIndex]
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextColor(primaryTextColor())
        })
        card.addView(box)

        val navRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(8)
            }
        }
        navRow.addView(pillBtn("← Previous", "#38BDF8") {
            templateIndex = if (templateIndex - 1 < 0) copyrightTemplates.lastIndex else templateIndex - 1
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { rightMargin = dp(6) }
        })
        navRow.addView(pillBtn("Next Template →", "#2563EB") {
            templateIndex = (templateIndex + 1) % copyrightTemplates.size
            renderScreen()
        }.apply {
            layoutParams = LinearLayout.LayoutParams(0, dp(42), 1f).apply { leftMargin = dp(6) }
        })
        card.addView(navRow)

        card.addView(actionBtn("Copy Notice Text", "#0E6E47") {
            copyToClipboard("Copyright Notice #${templateIndex + 1}", copyrightTemplates[templateIndex])
        }.apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)
        })
        contentContainer.addView(card)
    }
}

        
