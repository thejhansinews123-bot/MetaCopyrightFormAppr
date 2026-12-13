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
            "Full Legal Name *",
            "Enter your full name",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        etEmail = addLabeledInput(
            "Contact Email Address *",
            "name@example.com",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        )
        etPageOrChannel = addLabeledInput(
            "Page / Profile / Account Name",
            "Enter profile or page name (optional)",
            InputType.TYPE_CLASS_TEXT
        )

        addSectionHeader("2. Reported Content & Rights Details")
        etContentUrl = addLabeledInput(
            "Reported Content URL *",
            "https://...",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI
        )
        etRightsOwner = addLabeledInput(
            "Copyright Owner Name *",
            "Person or organization owning the rights",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS
        )
        etDescription = addLabeledInput(
            "Description of Original Work & Infringement *",
            "Describe original work and unauthorized copy",
            InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE,
            3
        )

        cbDeclaration = CheckBox(this).apply {
            text = "I declare in good faith that the disputed use is not authorized and this notice is accurate."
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
            if (validateForm(true)) {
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
            LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) }
        )

        btnExportText = createActionButton("Export .TXT File", "#15803D") {
            if (validateForm(true)) {
                exportNoticeToFile()
            }
        }
        saveExportRow.addView(
            btnExportText,
            LinearLayout.LayoutParams(0, dp(44), 1f).apply { leftMargin = dp(6) }
        )

        cardContainer.addView(saveExportRow)

        btnClearForm = createActionButton("Clear Fields", "#B91C1C") {
            clearInputs()
            showBanner("Form fields cleared.", false)
        }
        cardContainer.addView(
            btnClearForm,
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply { bottomMargin = dp(18) }
        )

        tvSavedDraftsHeader = TextView(this).apply {
            text = "Saved Local Drafts"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        }
        cardContainer.addView(tvSavedDraftsHeader)

        draftsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        cardContainer.addView(draftsContainer)

        mainScrollView.addView(cardContainer)
        rootLayout.addView(mainScrollView)
        setContentView(rootLayout)
    }

    private fun addSectionHeader(title: String) {
        val tv = TextView(this).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                topMargin = dp(6)
                bottomMargin = dp(8)
            }
        }
        sectionHeaders.add(tv)
        cardContainer.addView(tv)
    }

    private fun addLabeledInput(
        label: String,
        hint: String,
        inputType: Int,
        minLines: Int = 1
    ): EditText {
        val tvLabel = TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(4) }
        }
        fieldLabels.add(tvLabel)
        cardContainer.addView(tvLabel)

        val editText = EditText(this).apply {
            this.hint = hint
            this.inputType = inputType
            this.minLines = minLines
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(14.5f))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            if (minLines > 1) {
                gravity = Gravity.TOP or Gravity.START
            } else {
                gravity = Gravity.CENTER_VERTICAL or Gravity.START
                setSingleLine(true)
                ellipsize = TextUtils.TruncateAt.END
            }
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        fieldInputs.add(editText)
        cardContainer.addView(editText)
        return editText
    }

    private fun createActionButton(label: String, bgHex: String, onClick: () -> Unit): Button {
        return Button(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTypeface(typeface, Typeface.BOLD)
            isAllCaps = false
            background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(bgHex))
            }
            setPadding(dp(14), dp(8), dp(14), dp(8))
            setOnClickListener { onClick() }
        }
    }

    private fun applyCurrentWallpaper() {
        val resName = bgImages[bgIndex]
        val resId = resources.getIdentifier(resName, "drawable", packageName)
        if (resId != 0) {
            bgImageView.setImageResource(resId)
        } else {
            bgImageView.setImageDrawable(ColorDrawable(Color.parseColor("#1E293B")))
        }
    }

    private fun applyThemeColors() {
        if (isDarkTheme) {
            bgScrimView.setBackgroundColor(Color.parseColor("#88090D16"))
            cardContainer.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#E6111827"))
                setStroke(dp(1), Color.parseColor("#33FFFFFF"))
            }
            tvTitle.setTextColor(Color.parseColor("#F9FAFB"))
            tvSubtitle.setTextColor(Color.parseColor("#CBD5E1"))
            tvSavedDraftsHeader.setTextColor(Color.parseColor("#F9FAFB"))
            cbDeclaration.setTextColor(Color.parseColor("#E2E8F0"))
            sectionHeaders.forEach { it.setTextColor(Color.parseColor("#93C5FD")) }
            fieldLabels.forEach { it.setTextColor(Color.parseColor("#E5E7EB")) }
            fieldInputs.forEach { et ->
                et.setTextColor(Color.parseColor("#FFFFFF"))
                et.setHintTextColor(Color.parseColor("#94A3B8"))
                et.background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#CC1F2937"))
                    setStroke(dp(1), Color.parseColor("#4B5563"))
                }
            }
        } else {
            bgScrimView.setBackgroundColor(Color.parseColor("#660F172A"))
            cardContainer.background = GradientDrawable().apply {
                cornerRadius = dp(18).toFloat()
                setColor(Color.parseColor("#F2FFFFFF"))
                setStroke(dp(1), Color.parseColor("#E2E8F0"))
            }
            tvTitle.setTextColor(Color.parseColor("#0F172A"))
            tvSubtitle.setTextColor(Color.parseColor("#475569"))
            tvSavedDraftsHeader.setTextColor(Color.parseColor("#0F172A"))
            cbDeclaration.setTextColor(Color.parseColor("#1E293B"))
            sectionHeaders.forEach { it.setTextColor(Color.parseColor("#1D4ED8")) }
            fieldLabels.forEach { it.setTextColor(Color.parseColor("#1E293B")) }
            fieldInputs.forEach { et ->
                et.setTextColor(Color.parseColor("#0F172A"))
                et.setHintTextColor(Color.parseColor("#94A3B8"))
                et.background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor("#F8FAFC"))
                    setStroke(dp(1), Color.parseColor("#CBD5E1"))
                }
            }
        }
        refreshSavedDraftsList()
    }

    private fun showBanner(message: String, isError: Boolean) {
        tvStatusBanner.visibility = View.VISIBLE
        tvStatusBanner.text = message
        tvStatusBanner.background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(
                if (isError) Color.parseColor("#FEE2E2")
                else Color.parseColor("#DCFCE7")
            )
            setStroke(
                dp(1),
                if (isError) Color.parseColor("#EF4444")
                else Color.parseColor("#22C55E")
            )
        }
        tvStatusBanner.setTextColor(
            if (isError) Color.parseColor("#991B1B")
            else Color.parseColor("#166534")
        )
    }

    private fun validateForm(showErrors: Boolean): Boolean {
        val name = etFullName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val url = etContentUrl.text.toString().trim()
        val owner = etRightsOwner.text.toString().trim()
        val desc = etDescription.text.toString().trim()

        if (name.isEmpty()) {
            if (showErrors) showBanner("Please enter your full legal name.", true)
            return false
        }
        if (email.isEmpty() || !email.contains("@") || !email.contains(".")) {
            if (showErrors) showBanner("Please enter a valid contact email address.", true)
            return false
        }
        if (url.isEmpty()) {
            if (showErrors) showBanner("Please enter the reported content URL.", true)
            return false
        }
        if (owner.isEmpty()) {
            if (showErrors) showBanner("Please enter the copyright owner name.", true)
            return false
        }
        if (desc.isEmpty()) {
            if (showErrors) showBanner("Pleas
