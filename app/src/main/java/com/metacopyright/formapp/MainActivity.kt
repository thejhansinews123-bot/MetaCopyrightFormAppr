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

    private fun dp(value: Int): Int = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics
    ).toInt()

    private fun sp(value: Float): Float = TypedValue.applyDimension(
        TypedValue.COMPLEX_UNIT_SP, value, resources.displayMetrics
    )

    private fun buildUi() {
        val matchParent = ViewGroup.LayoutParams.MATCH_PARENT
        val wrapContent = ViewGroup.LayoutParams.WRAP_CONTENT

        rootLayout = FrameLayout(this).apply { layoutParams = ViewGroup.LayoutParams(matchParent, matchParent) }
        bgImageView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(matchParent, matchParent)
            scaleType = ImageView.ScaleType.CENTER_CROP
        }
        bgScrimView = View(this).apply { layoutParams = FrameLayout.LayoutParams(matchParent, matchParent) }
        mainScrollView = ScrollView(this).apply {
            layoutParams = FrameLayout.LayoutParams(matchParent, matchParent)
            isFillViewport = true
            setPadding(dp(16), dp(20), dp(16), dp(28))
        }
        cardContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent)
            setPadding(dp(18), dp(20), dp(18), dp(22))
        }

        tvTitle = TextView(this).apply {
            text = "Meta Copyright Notice Form"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(22f))
            setTypeface(typeface, Typeface.BOLD)
        }
        tvSubtitle = TextView(this).apply {
            text = "Prepare, preview, save drafts, and export a copyright notice record locally."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setPadding(0, dp(6), 0, dp(12))
        }
        cardContainer.addView(tvTitle)
        cardContainer.addView(tvSubtitle)

        val topRow = HorizontalScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply { bottomMargin = dp(14) }
            isHorizontalScrollBarEnabled = false
        }
        val topBtns = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        btnSwitchBg = createActionButton("Change Wallpaper", "#2563EB") {
            bgIndex = (bgIndex + 1) % bgImages.size
            prefs.edit().putInt("bg_index", bgIndex).apply()
            applyCurrentWallpaper()
        }
        btnToggleTheme = createActionButton("Toggle Card Theme", "#475569") {
            isDarkTheme = !isDarkTheme
            prefs.edit().putBoolean("dark_theme", isDarkTheme).apply()
            applyThemeColors()
        }
        topBtns.addView(btnSwitchBg, LinearLayout.LayoutParams(wrapContent, dp(40)).apply { rightMargin = dp(8) })
        topBtns.addView(btnToggleTheme, LinearLayout.LayoutParams(wrapContent, dp(40)))
        topRow.addView(topBtns)
        cardContainer.addView(topRow)

        tvStatusBanner = TextView(this).apply {
            visibility = View.GONE
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply { bottomMargin = dp(14) }
        }
        cardContainer.addView(tvStatusBanner)

        addSectionHeader("1. Claimant / Reporter Information")
        etFullName = addLabeledInput("Full Legal Name *", "Enter your full name", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        etEmail = addLabeledInput("Contact Email Address *", "name@example.com", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS)
        etPageOrChannel = addLabeledInput("Page / Profile / Account Name", "Enter profile or page name (optional)", InputType.TYPE_CLASS_TEXT)

        addSectionHeader("2. Reported Content & Rights Details")
        etContentUrl = addLabeledInput("Reported Content URL *", "https://...", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        etRightsOwner = addLabeledInput("Copyright Owner Name *", "Person or organization owning the rights", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_WORDS)
        etDescription = addLabeledInput("Description of Original Work & Infringement *", "Describe original work and unauthorized copy", InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE, 3)

        cbDeclaration = CheckBox(this).apply {
            text = "I declare in good faith that the disputed use is not authorized and this notice is accurate."
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setPadding(dp(6), dp(8), dp(6), dp(8))
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply {
                topMargin = dp(8)
                bottomMargin = dp(14)
            }
        }
        cardContainer.addView(cbDeclaration)

        btnPreviewSummary = createActionButton("Preview Formatted Notice", "#0F766E") {
            if (validateForm(true)) showSummaryDialogLikeView(buildNoticeText())
        }
        cardContainer.addView(btnPreviewSummary, LinearLayout.LayoutParams(matchParent, dp(46)).apply { bottomMargin = dp(10) })

        val saveExportRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            weightSum = 2f
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply { bottomMargin = dp(10) }
        }
        btnSaveDraft = createActionButton("Save Draft", "#1D4ED8") { saveCurrentDraft() }
        btnExportText = createActionButton("Export .TXT File", "#15803D") {
            if (validateForm(true)) exportNoticeToFile()
        }
        saveExportRow.addView(btnSaveDraft, LinearLayout.LayoutParams(0, dp(44), 1f).apply { rightMargin = dp(6) })
        saveExportRow.addView(btnExportText, LinearLayout.LayoutParams(0, dp(44), 1f).apply { leftMargin = dp(6) })
        cardContainer.addView(saveExportRow)

        btnClearForm = createActionButton("Clear Fields", "#B91C1C") {
            clearInputs()
            showBanner("Form fields cleared.", false)
        }
        cardContainer.addView(btnClearForm, LinearLayout.LayoutParams(matchParent, dp(42)).apply { bottomMargin = dp(18) })

        tvSavedDraftsHeader = TextView(this).apply {
            text = "Saved Local Drafts"
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(16f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent).apply { bottomMargin = dp(8) }
        }
        draftsContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(matchParent, wrapContent)
        }
        cardContainer.addView(tvSavedDraftsHeader)
        cardContainer.addView(draftsContainer)

        mainScrollView.addView(cardContainer)
        rootLayout.addView(bgImageView)
        rootLayout.addView(bgScrimView)
        rootLayout.addView(mainScrollView)
        setContentView(rootLayout)
    }
 
    private fun addSectionHeader(title: String) {
        val tv = TextView(this).apply {
            text = title
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(15f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                topMargin = dp(6)
                bottomMargin = dp(8)
            }
        }
        sectionHeaders.add(tv)
        cardContainer.addView(tv)
    }

    private fun addLabeledInput(label: String, hint: String, inputType: Int, minLines: Int = 1): EditText {
        val tvLabel = TextView(this).apply {
            text = label
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
            setTypeface(typeface, Typeface.BOLD)
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(4)
            }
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
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                bottomMargin = dp(12)
            }
        }
        fieldInputs.add(editText)
        cardContainer.addView(editText)
        return editText
    }

    private fun createActionButton(label: String, bgHex: String, onClick: () -> Unit): Button = Button(this).apply {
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

    private fun applyCurrentWallpaper() {
        val resId = resources.getIdentifier(bgImages[bgIndex], "drawable", packageName)
        if (resId != 0) bgImageView.setImageResource(resId)
        else bgImageView.setImageDrawable(ColorDrawable(Color.parseColor("#1E293B")))
    }

    private fun applyThemeColors() {
        val dark = isDarkTheme
        bgScrimView.setBackgroundColor(Color.parseColor(if (dark) "#88090D16" else "#660F172A"))
        cardContainer.background = GradientDrawable().apply {
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor(if (dark) "#E6111827" else "#F2FFFFFF"))
            setStroke(dp(1), Color.parseColor(if (dark) "#33FFFFFF" else "#E2E8F0"))
        }
        tvTitle.setTextColor(Color.parseColor(if (dark) "#F9FAFB" else "#0F172A"))
        tvSubtitle.setTextColor(Color.parseColor(if (dark) "#CBD5E1" else "#475569"))
        tvSavedDraftsHeader.setTextColor(Color.parseColor(if (dark) "#F9FAFB" else "#0F172A"))
        cbDeclaration.setTextColor(Color.parseColor(if (dark) "#E2E8F0" else "#1E293B"))
        sectionHeaders.forEach { it.setTextColor(Color.parseColor(if (dark) "#93C5FD" else "#1D4ED8")) }
        fieldLabels.forEach { it.setTextColor(Color.parseColor(if (dark) "#E5E7EB" else "#1E293B")) }
        fieldInputs.forEach { et ->
            et.setTextColor(Color.parseColor(if (dark) "#FFFFFF" else "#0F172A"))
            et.setHintTextColor(Color.parseColor("#94A3B8"))
            et.background = GradientDrawable().apply {
                cornerRadius = dp(10).toFloat()
                setColor(Color.parseColor(if (dark) "#CC1F2937" else "#F8FAFC"))
                setStroke(dp(1), Color.parseColor(if (dark) "#4B5563" else "#CBD5E1"))
            }
        }
        refreshSavedDraftsList()
    }

    private fun showBanner(message: String, isError: Boolean) {
        tvStatusBanner.visibility = View.VISIBLE
        tvStatusBanner.text = message
        tvStatusBanner.background = GradientDrawable().apply {
            cornerRadius = dp(10).toFloat()
            setColor(Color.parseColor(if (isError) "#FEE2E2" else "#DCFCE7"))
            setStroke(dp(1), Color.parseColor(if (isError) "#EF4444" else "#22C55E"))
        }
        tvStatusBanner.setTextColor(Color.parseColor(if (isError) "#991B1B" else "#166534"))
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
            if (showErrors) showBanner("Please describe the original work and infringement.", true)
            return false
        }
        if (!cbDeclaration.isChecked) {
            if (showErrors) showBanner("Please confirm the good-faith declaration checkbox.", true)
            return false
        }
        tvStatusBanner.visibility = View.GONE
        return true
    }

    private fun buildNoticeText(): String {
        val timestamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        val page = etPageOrChannel.text.toString().trim().ifEmpty { "Not provided" }
        val declared = if (cbDeclaration.isChecked) "Yes" else "No"
        return buildString {
            appendLine("COPYRIGHT NOTICE SUMMARY")
            appendLine("Generated: " + timestamp)
            appendLine("----------------------------------------")
            appendLine("Claimant Name: " + etFullName.text.toString().trim())
            appendLine("Contact Email: " + etEmail.text.toString().trim())
            appendLine("Page / Profile / Account: " + page)
            appendLine("Copyright Owner: " + etRightsOwner.text.toString().trim())
            appendLine("Reported Content URL: " + etContentUrl.text.toString().trim())
            appendLine("----------------------------------------")
            appendLine("Description of Original Work & Infringement:")
            appendLine(etDescription.text.toString().trim())
            appendLine("----------------------------------------")
            appendLine("Good-Faith Declaration Confirmed: " + declared)
        }
    }

    private fun showSummaryDialogLikeView(noticeText: String) {
        val scroll = ScrollView(this).apply { setPadding(dp(18), dp(14), dp(18), dp(14)) }
        val tv = TextView(this).apply {
            text = noticeText
            setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13.5f))
            setTextIsSelectable(true)
        }
        scroll.addView(tv)
        AlertDialog.Builder(this)
            .setTitle("Formatted Copyright Notice")
            .setView(scroll)
            .setPositiveButton("Close", null)
            .show()
    }

    private fun getDraftsArray(): JSONArray = try {
        JSONArray(prefs.getString("saved_drafts_json", "[]") ?: "[]")
    } catch (_: Exception) {
        JSONArray()
    }

    private fun saveCurrentDraft() {
        val name = etFullName.text.toString().trim()
        val email = etEmail.text.toString().trim()
        val url = etContentUrl.text.toString().trim()
        val desc = etDescription.text.toString().trim()
        if (name.isEmpty() && email.isEmpty() && url.isEmpty() && desc.isEmpty()) {
            showBanner("Enter at least one field before saving a draft.", true)
            return
        }
        val draftObj = JSONObject().apply {
            put("timestamp", SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault()).format(Date()))
            put("fullName", name)
            put("email", email)
            put("pageOrChannel", etPageOrChannel.text.toString().trim())
            put("contentUrl", url)
            put("rightsOwner", etRightsOwner.text.toString().trim())
            put("description", desc)
            put("declaration", cbDeclaration.isChecked)
        }
        val currentArray = getDraftsArray()
        val updatedArray = JSONArray().apply {
            put(draftObj)
            for (i in 0 until currentArray.length()) {
                if (length() >= 10) break
                put(currentArray.get(i))
            }
        }
        prefs.edit().putString("saved_drafts_json", updatedArray.toString()).apply()
        refreshSavedDraftsList()
        showBanner("Draft saved locally on device.", false)
        Toast.makeText(this, "Draft saved", Toast.LENGTH_SHORT).show()
    }

    private fun loadLatestDraftIntoFields() {
        val drafts = getDraftsArray()
        if (drafts.length() > 0) drafts.optJSONObject(0)?.let { applyDraftToFields(it) }
    }

    private fun applyDraftToFields(obj: JSONObject) {
        etFullName.setText(obj.optString("fullName", ""))
        etEmail.setText(obj.optString("email", ""))
        etPageOrChannel.setText(obj.optString("pageOrChannel", ""))
        etContentUrl.setText(obj.optString("contentUrl", ""))
        etRightsOwner.setText(obj.optString("rightsOwner", ""))
        etDescription.setText(obj.optString("description", ""))
        cbDeclaration.isChecked = obj.optBoolean("declaration", false)
    }

    private fun deleteDraftAt(index: Int) {
        val currentArray = getDraftsArray()
        if (index < 0 || index >= currentArray.length()) return
        val updatedArray = JSONArray()
        for (i in 0 until currentArray.length()) {
            if (i != index) updatedArray.put(currentArray.get(i))
        }
        prefs.edit().putString("saved_drafts_json", updatedArray.toString()).apply()
        refreshSavedDraftsList()
        showBanner("Draft removed.", false)
    }

    private fun refreshSavedDraftsList() {
        if (!::draftsContainer.isInitialized) return
        draftsContainer.removeAllViews()
        val drafts = getDraftsArray()
        if (drafts.length() == 0) {
            draftsContainer.addView(TextView(this).apply {
                text = "No saved drafts yet."
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(13f))
                setTextColor(Color.parseColor(if (isDarkTheme) "#94A3B8" else "#64748B"))
            })
            return
        }
        for (i in 0 until drafts.length()) {
            val item = drafts.optJSONObject(i) ?: continue
            val itemCard = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(12), dp(10), dp(12), dp(10))
                background = GradientDrawable().apply {
                    cornerRadius = dp(10).toFloat()
                    setColor(Color.parseColor(if (isDarkTheme) "#B31F2937" else "#F1F5F9"))
                    setStroke(dp(1), Color.parseColor(if (isDarkTheme) "#374151" else "#CBD5E1"))
                }
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(8)
                }
            }
            val titleLine = item.optString("fullName", "Untitled Draft").ifEmpty { "Untitled Draft" }
            itemCard.addView(TextView(this).apply {
                text = titleLine + " (" + item.optString("timestamp", "") + ")\n" + item.optString("contentUrl", "")
                setTextSize(TypedValue.COMPLEX_UNIT_PX, sp(12.5f))
                setTextColor(Color.parseColor(if (isDarkTheme) "#E5E7EB" else "#1E293B"))
                layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply {
                    bottomMargin = dp(6)
                }
            })
            val actionsRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            actionsRow.addView(
                createActionButton("Load", "#2563EB") {
                    applyDraftToFields(item)
                    showBanner("Draft loaded into form.", false)
                },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34)).apply { rightMargin = dp(8) }
            )
            actionsRow.addView(
                createActionButton("Delete", "#DC2626") { deleteDraftAt(i) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(34))
            )
            itemCard.addView(actionsRow)
            draftsContainer.addView(itemCard)
        }
    }

    private fun exportNoticeToFile() {
        try {
            val fileName = "copyright_notice_" + SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date()) + ".txt"
            val baseDir = getExternalFilesDir(Environment.DIRECTORY_DOCUMENTS) ?: filesDir
            if (!baseDir.exists()) baseDir.mkdirs()
            val outFile = File(baseDir, fileName)
            FileOutputStream(outFile).use { it.write(buildNoticeText().toByteArray(Charsets.UTF_8)) }
            showBanner("Exported to: " + outFile.absolutePath, false)
            Toast.makeText(this, "Saved " + fileName, Toast.LENGTH_LONG).show()
        } catch (e: Exception) {
            showBanner("Export failed: " + (e.message ?: "Unknown error"), true)
        }
    }

    private fun clearInputs() {
        etFullName.setText("")
        etEmail.setText("")
        etPageOrChannel.setText("")
        etContentUrl.setText("")
        etRightsOwner.setText("")
        etDescription.setText("")
        cbDeclaration.isChecked = false
    }
}
