package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.text.InputType
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.Button
import android.widget.CheckBox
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : Activity() {

    private val bgImages = listOf(
        "day_mountain",
        "night_castle",
        "castle_bg",
        "apple_logo",
        "payment_car",
        "qr_payment",
        "monitor_dark_bg",
        "purple_lambo"
    )
    private var bgIndex = 0
    private var isDarkTheme = false

    private val prefs by lazy {
        getSharedPreferences("meta_copyright_form_prefs", Context.MODE_PRIVATE)
    }

    private lateinit var rootLayout: FrameLayout
    private lateinit var bgImageView: ImageView
    private lateinit var bgScrimView: View
    private lateinit var mainScrollView: ScrollView
    private lateinit var cardContainer: LinearLayout

    private lateinit var tvTitle: TextView
    private lateinit var tvSubtitle: TextView
    private lateinit var tvStatusBanner: TextView

    private lateinit var etFullName: EditText
    private lateinit var etEmail: EditText
    private lateinit var etPageOrChannel: EditText
    private lateinit var etContentUrl: EditText
    private lateinit var etDescription: EditText
    private lateinit var etRightsOwner: EditText

    private lateinit var cbDeclaration: CheckBox
    private lateinit var btnPreviewSummary: Button
    private lateinit var btnSaveDraft: Button
    private lateinit var btnExportText: Button
    private lateinit var btnClearForm: Button
    private lateinit var btnSwitchBg: Button
    private lateinit var btnToggleTheme: Button

    private lateinit var tvSavedDraftsHeader: TextView
    private lateinit var draftsContainer: LinearLayout

    private val fieldLabels = mutableListOf<TextView>()
    private val fieldInputs = mutableListOf<EditText>()
    private val sectionHeaders = mutableListOf<TextView>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        bgIndex = prefs.getInt("bg_index", 0).coerceIn(0, bgImages.lastIndex)
        isDarkTheme = prefs.getBoolean("dark_theme", false)

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
            window.statusBarColor = Color.parseColor("#0F172A")
            window.navigationBarColor = Color.parseColor("#0F172A")
        }

        buildUi()
        applyCurrentWallpaper()
        applyThemeColors()
        loadLatestDraftIntoFields()
        refreshSavedDraftsList()
    }

    private fun dp(value: Int): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            value.toFloat(),
            resources.displayMetrics
        ).toInt()
    }

    private fun sp(value: Float): Float {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_SP,
            value,
            resources.displayMetrics
        )
    }

    private fun buildUi() {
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
        rootLayout.addView(bgImageView)

        bgScrimView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
        }
        rootLayout.addView(bgScrimView)

        mainScrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            isFillViewport = true
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }

        cardContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setPadding(dp(18), dp(20), dp(18), dp(22))
        }

        tvTitle = TextView(this).apply {
            text = "Meta Copyright Notice Form"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
        }
        cardContainer.addView(tvTitle)

        tvSubtitle = TextView(this).apply {
            text = "Prepare, preview, save drafts, and export a copyright notice record locally on your device."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setPadding(0, dp(6), 0, dp(12))
        }
        cardContainer.addView(tvSubtitle)

        val topActionRow = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
            isHorizontalScrollBarEnabled = false
        }

        val topButtonsLinear = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
        }

        btnSwitchBg = createActionButton("Change Wallpaper", "#2563EB") {
            bgIndex = (bgIndex + 1) % bgImages.size
            prefs.edit().putInt("bg_index", bgIndex).apply()
            applyCurrentWallpaper()
        }
        topButtonsLinear.addView(
            btnSwitchBg,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            ).apply { rightMargin = dp(8) }
        )

        btnToggleTheme = createActionButton("Toggle Card Theme", "#475569") {
            isDarkTheme = !isDarkTheme
            prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
            applyThemeColors()
        }
        topButtonsLinear.addView(
            btnToggleTheme,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                dp(40)
            )
        )

        topActionRow.addView(topButtonsLinear)
        cardContainer.addView(topActionRow)

        tvStatusBanner = TextView(this).apply {
            visibility = View.GONE
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                bottomMargin = dp(14)
            }
        }
        cardContainer.addView(tvStatusBanner)

        addSectionHeader("1. Claimant / Reporter Information")
        etFullName = addLabeledInput(
            label = "Full Legal Name *",
            hint = "Enter your full name",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        etEmail = addLabeledInput(
            label = "Contact Email Address *",
            hint = "name@example.com",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )
        etPageOrChannel = addLabeledInput(
            label = "Page / Profile / Account Name",
            hint = "Enter profile or page name (optional)",
            inputType = InputType.TYPE_CLASS_TEXT
        )

        addSectionHeader("2. Reported Content & Rights Details")
        etContentUrl = addLabeledInput(
            label = "Reported Content URL *",
            hint = "https://...",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )
        etRightsOwner = addLabeledInput(
            label = "Copyright Owner Name *",
            hint = "Person or organization owning the rights",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        etDescription = addLabeledInput(
            label = "Description of Original Work & Infringement *",
            hint = "Describe the original work and where the unauthorized copy appears",
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            minLines = 3
        )

        cbDeclaration = CheckBox(this).apply {
            text = "I have a good-faith belief that the disputed use is not authorized by the copyright owner, its agent, or the law, and the information in this notice is accurate."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(8)
                bottomMargin = dp(14)
            }
        }
        cardContainer.addView(cbDeclaration)

        btnPreviewSummary = createActionButton("Preview Formatted Notice", "#0F766E") {
            if (validateForm(showErrors = true)) {
                showSummaryDialogLikeView(buildNoticeText())
            }
        }
        cardContainer.addView(
            btnPreviewSummary,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
            ).apply { bottomMargin = dp(10) }
        )

        val saveExportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        btnSaveDraft = createActionButton("Save Draft", "#1D4ED8") {
            saveCurrentDraft()
        }
        saveExportRow.addView(
            btnSaveDraft,
            LinearLayout.LayoutParams(
                0,
                dp(44),
                1f
            ).apply { rightMargin = dp(6) }
        )

        btnExportText = createActionButton("Export .TXT File", "#15803D") {
            
