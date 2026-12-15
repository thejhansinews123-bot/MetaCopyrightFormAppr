package com.metacopyright.formapp

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Outline
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.view.ViewOutlineProvider
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream

class MainActivity : Activity() {

    enum class ScreenMode {
    LOGIN,
    HOME,
    MONITORING,
    CHAT,
    SEARCH,
    PROFILE,
    EDIT_PROFILE,
    META_COPYRIGHT
    }

    private data class GiftCatalogItem(
        val id: String,
        val title: String,
        val priceRs: Int,
        val drawableName: String,
        val emojiFallback: String
    )

    private companion object {
        const val PREFS_NAME = "app_state_prefs"
        const val REQ_PICK_AVATAR = 1001
        const val REQ_PICK_STORY = 1002
        const val SEVEN_DAYS_MS = 7L * 24L * 60L * 60L * 1000L
        const val THIRTY_DAYS_MS = 30L * 24L * 60L * 60L * 1000L
    }

    private lateinit var prefs: SharedPreferences
    private lateinit var rootContainer: FrameLayout
    private lateinit var contentContainer: LinearLayout
    private lateinit var topBarHost: FrameLayout

    private var currentMode: ScreenMode = ScreenMode.PROFILE
    private var viewedProfileUserKey: String? = "self"
    private var searchQueryText: String = ""

        override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        try {
            prefs = getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            seedDefaultIdentityIfNeeded()
            buildBaseLayout()
            renderScreen()
        } catch (e: Exception) {
            setContentView(TextView(this).apply {
                text = "Launch Error:\n${e::class.java.simpleName}: ${e.message}\n\n${e.stackTraceToString().take(1000)}"
                setTextColor(Color.WHITE)
                setBackgroundColor(Color.parseColor("#7F1D1D"))
                textSize = 12f
                setPadding(32, 48, 32, 48)
            })
        }
    }

    private fun seedDefaultIdentityIfNeeded() {
        val editor = prefs.edit()
        if (!prefs.contains("user_display_name")) {
            editor.putString("user_display_name", "Aayu")
        }
        if (!prefs.contains("user_username")) {
            editor.putString("user_username", "uyrerare")
        }
        if (!prefs.contains("user_bio")) {
            editor.putString("user_bio", "Just tryin to DISAPPEAR!!")
        }
        if (!prefs.contains("user_stories")) {
            editor.putString("user_stories", "[]")
        }
        if (!prefs.contains("chat_messages")) {
            editor.putString("chat_messages", "[]")
        }
        editor.apply()

        val defaultName = prefs.getString("user_display_name", "Aayu").orEmpty()
        val defaultUser = prefs.getString("user_username", "uyrerare").orEmpty()
        reserveClaimedValue(defaultName, "claimed_names", getSeedNames())
        reserveClaimedValue(defaultUser, "claimed_usernames", getSeedUsernames())
    }

    private fun buildBaseLayout() {
        rootContainer = FrameLayout(this).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#090D16"))
        }

        val bgView = ImageView(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            scaleType = ImageView.ScaleType.CENTER_CROP
            val bgRes = resolveDrawableId("bg_profile_pink", "bg_gift_blue_plush")
            if (bgRes != 0) {
                setImageResource(bgRes)
            }
        }
        rootContainer.addView(bgView)

        val scrimView = View(this).apply {
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.parseColor("#66090D16"))
        }
        rootContainer.addView(scrimView)

        contentContainer = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setPadding(dp(14), dp(12), dp(14), dp(10))
        }

        topBarHost = FrameLayout(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }
        contentContainer.addView(topBarHost)
        rootContainer.addView(contentContainer)
        setContentView(rootContainer)
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode != RESULT_OK || data == null) return
        val uri = data.data ?: return

        when (requestCode) {
            REQ_PICK_AVATAR -> {
                val cropped = decodeSquareCroppedBitmap(uri, 512)
                if (cropped != null) {
                    val outFile = File(cacheDir, "pfp_circle_cropped.png")
                    FileOutputStream(outFile).use { fos ->
                        cropped.compress(Bitmap.CompressFormat.PNG, 95, fos)
                    }
                    cropped.recycle()
                    prefs.edit().putString("user_avatar_path", outFile.absolutePath).apply()
                    Toast.makeText(this, "Profile photo cropped & updated", Toast.LENGTH_SHORT).show()
                    renderScreen()
                } else {
                    Toast.makeText(this, "Could not process selected image", Toast.LENGTH_SHORT).show()
                }
            }
            REQ_PICK_STORY -> {
                val stories = try {
                    JSONArray(prefs.getString("user_stories", "[]"))
                } catch (_: Exception) {
                    JSONArray()
                }
                val mime = contentResolver.getType(uri).orEmpty()
                val type = if (mime.startsWith("video")) "video" else "image"
                stories.put(
                    JSONObject()
                        .put("uri", uri.toString())
                        .put("type", type)
                        .put("created_at", System.currentTimeMillis())
                )
                prefs.edit().putString("user_stories", stories.toString()).apply()
                Toast.makeText(this, "Story posted to Reels", Toast.LENGTH_SHORT).show()
                renderScreen()
            }
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun resolveDrawableId(vararg names: String): Int {
        for (name in names) {
            if (name.isBlank()) continue
            val id = resources.getIdentifier(name, "drawable", packageName)
            if (id != 0) return id
        }
        return 0
    }

    private fun glassPill(fillColor: Int, strokeColor: Int, radiusDp: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            setColor(fillColor)
            setStroke(dp(1), strokeColor)
            cornerRadius = dp(radiusDp).toFloat()
        }
    }

    private fun applyCircularCrop(view: ImageView, sizeDp: Int, borderHex: String = "#CCFFFFFF") {
        view.layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp))
        view.scaleType = ImageView.ScaleType.CENTER_CROP
        view.background = glassPill(Color.parseColor("#221E293B"), Color.parseColor(borderHex), sizeDp / 2)
        view.outlineProvider = object : ViewOutlineProvider() {
            override fun getOutline(v: View, outline: Outline) {
                outline.setOval(0, 0, v.width, v.height)
            }
        }
        view.clipToOutline = true
    }

    private fun decodeSquareCroppedBitmap(uri: Uri, targetPx: Int): Bitmap? {
        val stream = contentResolver.openInputStream(uri) ?: return null
        val source = stream.use { BitmapFactory.decodeStream(it) } ?: return null
        val side = minOf(source.width, source.height)
        val xOff = (source.width - side) / 2
        val yOff = (source.height - side) / 2
        val square = Bitmap.createBitmap(source, xOff, yOff, side, side)
        val scaled = Bitmap.createScaledBitmap(square, targetPx, targetPx, true)
        if (square != source) square.recycle()
        return scaled
    }

    private fun getSampleUsers(): List<JSONObject> {
        val ownName = prefs.getString("user_display_name", "Aayu").orEmpty()
        val ownUser = prefs.getString("user_username", "uyrerare").orEmpty()
        val ownBio = prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty()
        val ownStoriesCount = try {
            JSONArray(prefs.getString("user_stories", "[]")).length()
        } catch (_: Exception) {
            0
        }
        return listOf(
            JSONObject()
                .put("key", "self")
                .put("name", ownName)
                .put("username", ownUser)
                .put("bio", ownBio)
                .put("stories", ownStoriesCount)
                .put("likes", prefs.getInt("self_likes", 34))
                .put("deals", prefs.getInt("self_deals", 3)),
            JSONObject()
                .put("key", "shadowpro")
                .put("name", "Shadow")
                .put("username", "shadowpro")
                .put("bio", "Creator & visual stories")
                .put("stories", 4)
                .put("likes", 128)
                .put("deals", 9),
            JSONObject()
                .put("key", "meta_king")
                .put("name", "MetaKing")
                .put("username", "meta_king")
                .put("bio", "Digital protection & brand deals")
                .put("stories", 2)
                .put("likes", 86)
                .put("deals", 14),
            JSONObject()
                .put("key", "anime_soul")
                .put("name", "Soul")
                .put("username", "anime_soul")
                .put("bio", "Daily reels & aesthetic drops")
                .put("stories", 6)
                .put("likes", 210)
                .put("deals", 5)
        )
    }

    private fun getSeedNames(): List<String> =
        getSampleUsers().filter { it.optString("key") != "self" }.map { it.optString("name") }

    private fun getSeedUsernames(): List<String> =
        getSampleUsers().filter { it.optString("key") != "self" }.map { it.optString("username") }

    private fun getClaimedSet(prefKey: String, seedList: List<String>): MutableSet<String> {
        val set = mutableSetOf<String>()
        val raw = prefs.getString(prefKey, "[]").orEmpty()
        try {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val item = arr.optString(i).trim().lowercase()
                if (item.isNotEmpty()) set.add(item)
            }
        } catch (_: Exception) {
        }
        seedList.forEach { s ->
            val clean = s.trim().lowercase()
            if (clean.isNotEmpty()) set.add(clean)
        }
        return set
    }

    private fun reserveClaimedValue(value: String, prefKey: String, seedList: List<String>) {
        val clean = value.trim().lowercase()
        if (clean.isEmpty()) return
        val set = getClaimedSet(prefKey, seedList)
        set.add(clean)
        val out = JSONArray()
        set.forEach { out.put(it) }
        prefs.edit().putString(prefKey, out.toString()).apply()
    }

    private fun isClaimAvailable(
        candidate: String,
        currentOwnValue: String,
        prefKey: String,
        seedList: List<String>
    ): Boolean {
        val norm = candidate.trim().lowercase()
        if (norm.isEmpty()) return false
        if (norm == currentOwnValue.trim().lowercase()) return true
        return !getClaimedSet(prefKey, seedList).contains(norm)
    }

    private fun getCooldownRemainingMessage(lastChangeKey: String): String? {
        val lastMs = prefs.getLong(lastChangeKey, 0L)
        if (lastMs <= 0L) return null
        val elapsed = System.currentTimeMillis() - lastMs
        if (elapsed >= SEVEN_DAYS_MS) return null
        val leftMs = SEVEN_DAYS_MS - elapsed
        val days = leftMs / (24L * 60L * 60L * 1000L)
        val hours = (leftMs % (24L * 60L * 60L * 1000L)) / (60L * 60L * 1000L)
        return "7-day limit active: you can change this again in ${days}d ${hours}h."
    }
        private fun renderScreen() {
        topBarHost.removeAllViews()
        contentContainer.removeAllViews()
        contentContainer.addView(topBarHost)

        when (currentMode) {
            ScreenMode.LOGIN -> renderLoginScreen()
            ScreenMode.HOME -> renderHomeScreen()
            ScreenMode.MONITORING -> renderMonitoringScreen()
            ScreenMode.CHAT -> renderChatScreen()
            ScreenMode.SEARCH -> renderSearchScreen()
            ScreenMode.PROFILE -> renderProfileScreen()
            ScreenMode.EDIT_PROFILE -> renderEditProfileScreen()
            ScreenMode.META_COPYRIGHT -> renderMetaCopyrightScreen()
        }
    }

    private fun buildTopHeaderForMainTabs(
        titleText: String,
        lightGlass: Boolean,
        onPlusClick: () -> Unit
    ): LinearLayout {
        val row = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }

        val bgFill = if (lightGlass) Color.parseColor("#E6F8FAFC") else Color.parseColor("#881E293B")
        val strokeCol = if (lightGlass) Color.parseColor("#FFFFFF") else Color.parseColor("#6694A3B8")
        val fgCol = if (lightGlass) Color.parseColor("#0F172A") else Color.WHITE

        val plusBtn = Button(this).apply {
            text = "+"
            isAllCaps = false
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fgCol)
            background = glassPill(bgFill, strokeCol, 22)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener { onPlusClick() }
        }

        val titleTv = TextView(this).apply {
            text = titleText
            textSize = 17f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(fgCol)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
        }

        val crownOrTrophyBtn = Button(this).apply {
            text = if (isPremiumUser()) "👑" else "🔒"
            isAllCaps = false
            textSize = 15f
            setTextColor(fgCol)
            background = glassPill(bgFill, strokeCol, 22)
            layoutParams = LinearLayout.LayoutParams(dp(44), dp(44))
            setOnClickListener {
                if (isPremiumUser()) {
                    Toast.makeText(this@MainActivity, "Premium Active", Toast.LENGTH_SHORT).show()
                } else {
                    showPremiumUpgradeDialog()
                }
            }
        }

        row.addView(plusBtn)
        row.addView(titleTv)
        row.addView(crownOrTrophyBtn)
        return row
    }

    private fun buildFloatingBottomNav(): LinearLayout {
        val tabs = listOf(
            Triple("🏠", ScreenMode.HOME, "Home"),
            Triple("🎬", ScreenMode.MONITORING, "Reels"),
            Triple("💬", ScreenMode.CHAT, "Chat"),
            Triple("🔍", ScreenMode.SEARCH, "Search"),
            Triple("👤", ScreenMode.PROFILE, "Profile")
        )

        return LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = glassPill(Color.parseColor("#F2F8FAFC"), Color.parseColor("#FFFFFF"), 28)
            setPadding(dp(8), dp(6), dp(8), dp(6))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply {
                gravity = Gravity.BOTTOM
                topMargin = 0
                bottomMargin = dp(4)
            }

            tabs.forEach { (iconEmoji, mode, labelText) ->
                val isSelected = currentMode == mode ||
                    (mode == ScreenMode.PROFILE && currentMode == ScreenMode.EDIT_PROFILE)

                val itemBtn = Button(this@MainActivity).apply {
                    text = "$iconEmoji\n$labelText"
                    isAllCaps = false
                    textSize = 10f
                    gravity = Gravity.CENTER
                    setTextColor(if (isSelected) Color.parseColor("#0F172A") else Color.parseColor("#475569"))
                    typeface = if (isSelected) Typeface.DEFAULT_BOLD else Typeface.DEFAULT
                    background = if (isSelected) {
                        glassPill(Color.parseColor("#DCEAFE"), Color.parseColor("#93C5FD"), 18)
                    } else {
                        null
                    }
                    setPadding(dp(2), dp(2), dp(2), dp(2))
                    layoutParams = LinearLayout.LayoutParams(0, dp(48), 1f)
                    setOnClickListener {
                        if (mode == ScreenMode.PROFILE) {
                            viewedProfileUserKey = "self"
                        }
                        currentMode = mode
                        renderScreen()
                    }
                }
                addView(itemBtn)
            }
        }
    }

    private fun showHomePlusMenu() {
        val options = arrayOf(
            "Post Story to Reels",
            "MetaCopyright Suite (Premium)",
            "Upgrade / Premium Status"
        )
        AlertDialog.Builder(this)
            .setTitle("Quick Actions")
            .setItems(options) { _, which ->
                when (which) {
                    0 -> launchStoryPicker()
                    1 -> openPremiumLockedFeature("MetaCopyright") {
                        currentMode = ScreenMode.META_COPYRIGHT
                        renderScreen()
                    }
                    2 -> showPremiumUpgradeDialog()
                }
            }
            .show()
    }

    private fun launchStoryPicker() {
        val intent = Intent(Intent.ACTION_GET_CONTENT).apply {
            type = "*/*"
            putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/*", "video/*"))
        }
        startActivityForResult(Intent.createChooser(intent, "Select Story"), REQ_PICK_STORY)
    }

    private fun isPremiumUser(): Boolean {
        val flag = prefs.getBoolean("is_premium_user", false)
        val expiryMs = prefs.getLong("premium_expires_at_ms", 0L)
        return flag && (expiryMs == 0L || expiryMs > System.currentTimeMillis())
    }

    private fun openPremiumLockedFeature(featureTitle: String, onAllowed: () -> Unit) {
        if (isPremiumUser()) {
            onAllowed()
            return
        }
        AlertDialog.Builder(this)
            .setTitle("Premium Required — $featureTitle")
            .setMessage("MetaCopyright, Email, and VPN are unlocked only for Premium users.")
            .setPositiveButton("Activate Premium") { _, _ ->
                showPremiumUpgradeDialog()
            }
            .setNegativeButton("Cancel", null)
            .show()
    }

    private fun showPremiumUpgradeDialog() {
        val codeInput = EditText(this).apply {
            hint = "Enter code (test: PRO2026)"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            background = glassPill(Color.parseColor("#331E293B"), Color.parseColor("#94A3B8"), 12)
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        AlertDialog.Builder(this)
            .setTitle("Unlock Premium")
            .setMessage("Premium unlocks MetaCopyright, Email, and VPN.")
            .setView(codeInput)
            .setPositiveButton("Verify & Unlock") { _, _ ->
                val entered = codeInput.text?.toString()?.trim().orEmpty()
                if (entered.equals("PRO2026", ignoreCase = true) || entered.length >= 6) {
                    prefs.edit()
                        .putBoolean("is_premium_user", true)
                        .putLong("premium_expires_at_ms", System.currentTimeMillis() + THIRTY_DAYS_MS)
                        .apply()
                    Toast.makeText(this, "Premium activated for 30 days", Toast.LENGTH_SHORT).show()
                    renderScreen()
                } else {
                    Toast.makeText(this, "Enter a valid code (6+ chars or PRO2026)", Toast.LENGTH_SHORT).show()
                }
            }
            .setNegativeButton("Close", null)
            .show()
    }

    private fun renderMetaCopyrightScreen() {
        if (!isPremiumUser()) {
            currentMode = ScreenMode.HOME
            renderScreen()
            showPremiumUpgradeDialog()
            return
        }

        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("MetaCopyright (VIP)", lightGlass = false) {
            showHomePlusMenu()
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        fun addModuleCard(title: String, subtitle: String, onAction: () -> Unit) {
            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPill(Color.parseColor("#AA0F172A"), Color.parseColor("#8894A3B8"), 18)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setOnClickListener { onAction() }
            }
            card.addView(TextView(this).apply {
                text = title
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = subtitle
                textSize = 13f
                setTextColor(Color.parseColor("#CBD5E1"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            })
            col.addView(card)
        }

        addModuleCard("MetaCopyright Form & Case", "Premium protection filing & status tracker") {
            Toast.makeText(this, "MetaCopyright Module Ready", Toast.LENGTH_SHORT).show()
        }
        addModuleCard("Email Vault (Premium Only)", "Encrypted alias inbox & dispatch tools") {
            Toast.makeText(this, "Email Tool Unlocked", Toast.LENGTH_SHORT).show()
        }
        addModuleCard("Shield VPN (Premium Only)", "Toggle secure tunnel status for protected sessions") {
            val enabled = !prefs.getBoolean("vpn_enabled", false)
            prefs.edit().putBoolean("vpn_enabled", enabled).apply()
            Toast.makeText(
                this,
                if (enabled) "VPN Connected" else "VPN Disconnected",
                Toast.LENGTH_SHORT
            ).show()
            renderScreen()
        }

        scroll.addView(col)
        contentContainer.addView(scroll)
        contentContainer.addView(buildFloatingBottomNav())
    }
        private fun renderLoginScreen() {
        contentContainer.gravity = Gravity.CENTER

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#B80F172A"), Color.parseColor("#9994A3B8"), 24)
            setPadding(dp(18), dp(20), dp(18), dp(20))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        card.addView(TextView(this).apply {
            text = "Welcome Back"
            textSize = 22f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })

        card.addView(TextView(this).apply {
            text = "Sign in with your username or email to continue"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4); bottomMargin = dp(14) }
        })

        val idInput = EditText(this).apply {
            hint = "Username or Email"
            setText(prefs.getString("user_username", "uyrerare"))
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            background = glassPill(Color.parseColor("#661E293B"), Color.parseColor("#6694A3B8"), 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        }

        val passInput = EditText(this).apply {
            hint = "Password"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            background = glassPill(Color.parseColor("#661E293B"), Color.parseColor("#6694A3B8"), 14)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(14) }
        }

        val loginBtn = Button(this).apply {
            text = "Login"
            isAllCaps = false
            textSize = 15f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 16)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                val rawUser = idInput.text?.toString()?.trim().orEmpty()
                val rawPass = passInput.text?.toString().orEmpty()
                if (rawUser.isEmpty() || rawPass.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Please enter username/email and password", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }
                val cleanHandle = rawUser.substringBefore("@").removePrefix("@").ifEmpty { "uyrerare" }
                prefs.edit()
                    .putBoolean("is_logged_in", true)
                    .putString("user_username", cleanHandle)
                    .apply()
                reserveClaimedValue(cleanHandle, "claimed_usernames", getSeedUsernames())
                currentMode = ScreenMode.HOME
                renderScreen()
            }
        }

        card.addView(idInput)
        card.addView(passInput)
        card.addView(loginBtn)
        contentContainer.addView(card)
    }

    private fun renderHomeScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Home", lightGlass = false) {
            showHomePlusMenu()
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }

        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val displayName = prefs.getString("user_display_name", "Aayu").orEmpty()
        val premiumBadge = if (isPremiumUser()) "👑 Premium Active" else "🔒 Free Tier"

        val heroCard = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#AA0F172A"), Color.parseColor("#8894A3B8"), 20)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        heroCard.addView(TextView(this).apply {
            text = "Hey, $displayName"
            textSize = 18f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
        })
        heroCard.addView(TextView(this).apply {
            text = "$premiumBadge  •  Tap Reels for random stories or open Premium tools."
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(4) }
        })
        col.addView(heroCard)

        fun addHomeAction(title: String, desc: String, onClick: () -> Unit) {
            val box = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPill(Color.parseColor("#881E293B"), Color.parseColor("#6694A3B8"), 18)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setOnClickListener { onClick() }
            }
            box.addView(TextView(this).apply {
                text = title
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            box.addView(TextView(this).apply {
                text = desc
                textSize = 12f
                setTextColor(Color.parseColor("#CBD5E1"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(3) }
            })
            col.addView(box)
        }

        addHomeAction("🎬 Random Stories (Reels)", "Browse stories posted by random users") {
            currentMode = ScreenMode.MONITORING
            renderScreen()
        }
        addHomeAction("💬 Chats", "Message users directly") {
            currentMode = ScreenMode.CHAT
            renderScreen()
        }
        addHomeAction("🛡️ MetaCopyright + Email + VPN", "Requires active Premium membership") {
            openPremiumLockedFeature("MetaCopyright") {
                currentMode = ScreenMode.META_COPYRIGHT
                renderScreen()
            }
        }

        scroll.addView(col)
        contentContainer.addView(scroll)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun getRandomCommunityStories(): List<JSONObject> {
        val ownStories = try {
            JSONArray(prefs.getString("user_stories", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
        val list = mutableListOf<JSONObject>()
        val ownUser = prefs.getString("user_username", "uyrerare").orEmpty()
        val ownName = prefs.getString("user_display_name", "Aayu").orEmpty()

        for (i in 0 until ownStories.length()) {
            val s = ownStories.optJSONObject(i) ?: continue
            list.add(
                JSONObject()
                    .put("username", ownUser)
                    .put("name", ownName)
                    .put("media_type", s.optString("type", "image").uppercase())
                    .put("caption", "Your posted story")
                    .put("time_ago", "Just now")
            )
        }

        val randomStories = listOf(
            JSONObject()
                .put("username", "shadowpro")
                .put("name", "Shadow")
                .put("media_type", "VIDEO")
                .put("caption", "Late night car & street edit story")
                .put("time_ago", "12m ago"),
            JSONObject()
                .put("username", "meta_king")
                .put("name", "MetaKing")
                .put("media_type", "IMAGE")
                .put("caption", "Daily protection tips & creator notes")
                .put("time_ago", "35m ago"),
            JSONObject()
                .put("username", "anime_soul")
                .put("name", "Soul")
                .put("media_type", "VIDEO")
                .put("caption", "Weekend reel story drop")
                .put("time_ago", "1h ago"),
            JSONObject()
                .put("username", "pixel_vault")
                .put("name", "PixelVault")
                .put("media_type", "IMAGE")
                .put("caption", "New blue & dark aesthetic story")
                .put("time_ago", "2h ago")
        )
        list.addAll(randomStories.shuffled())
        return list
    }

    private fun renderMonitoringScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Reels", lightGlass = false) {
            showHomePlusMenu()
        })

        val feedScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        val feedCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        getRandomCommunityStories().forEach { story ->
            val uname = story.optString("username")
            val dname = story.optString("name")
            val mType = story.optString("media_type")
            val caption = story.optString("caption")
            val timeAgo = story.optString("time_ago")

            val card = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                background = glassPill(Color.parseColor("#990F172A"), Color.parseColor("#6694A3B8"), 20)
                setPadding(dp(14), dp(12), dp(14), dp(12))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
                setOnClickListener {
                    AlertDialog.Builder(this@MainActivity)
                        .setTitle("@$uname ($dname)")
                        .setMessage("Story Type: $mType\nPosted: $timeAgo\n\n$caption")
                        .setPositiveButton("Close", null)
                        .show()
                }
            }
            card.addView(TextView(this).apply {
                text = "@$uname  •  $timeAgo"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            card.addView(TextView(this).apply {
                text = "[$mType] $caption"
                textSize = 13f
                setTextColor(Color.parseColor("#CBD5E1"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(4) }
            })
            feedCol.addView(card)
        }

        feedScroll.addView(feedCol)
        contentContainer.addView(feedScroll)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun renderChatScreen() {
        contentContainer.gravity = Gravity.TOP
        val activePeer = prefs.getString("active_chat_peer", "shadowpro").orEmpty()

        topBarHost.addView(buildTopHeaderForMainTabs("Chats (@$activePeer)", lightGlass = false) {
            showHomePlusMenu()
        })

        val peerRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        listOf("shadowpro", "meta_king", "anime_soul").forEach { peer ->
            peerRow.addView(Button(this).apply {
                text = "@$peer"
                isAllCaps = false
                textSize = 11f
                setTextColor(Color.WHITE)
                background = glassPill(
                    if (peer == activePeer) Color.parseColor("#2563EB") else Color.parseColor("#881E293B"),
                    Color.parseColor("#6694A3B8"),
                    14
                )
                setPadding(dp(6), dp(4), dp(6), dp(4))
                layoutParams = LinearLayout.LayoutParams(0, dp(36), 1f).apply { rightMargin = dp(4) }
                setOnClickListener {
                    prefs.edit().putString("active_chat_peer", peer).apply()
                    renderScreen()
                }
            })
        }
        contentContainer.addView(peerRow)

        val msgScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { bottomMargin = dp(8) }
        }
        val msgCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val allMsgs = try {
            JSONArray(prefs.getString("chat_messages", "[]"))
        } catch (_: Exception) {
            JSONArray()
        }
                for (i in 0 until allMsgs.length()) {
            val m = allMsgs.optJSONObject(i) ?: continue
            if (m.optString("peer") != activePeer) continue
            val msgBody = m.optString("text")
            val bubble = TextView(this).apply {
                text = "You: $msgBody"
                textSize = 13f
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#991E3A8A"), Color.parseColor("#6694A3B8"), 14)
                setPadding(dp(12), dp(8), dp(12), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }
            msgCol.addView(bubble)
        }
        msgScroll.addView(msgCol)
        contentContainer.addView(msgScroll)

        val inputBox = EditText(this).apply {
            hint = "Write a message..."
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#94A3B8"))
            background = glassPill(Color.parseColor("#E6F8FAFC"), Color.parseColor("#FFFFFF"), 14)
            setTextColor(Color.parseColor("#0F172A"))
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(6) }
        }

        val sendBtn = Button(this).apply {
            text = "Send"
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 14)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply { bottomMargin = dp(6) }
            setOnClickListener {
                val txt = inputBox.text?.toString()?.trim().orEmpty()
                if (txt.isEmpty()) return@setOnClickListener
                allMsgs.put(
                    JSONObject()
                        .put("peer", activePeer)
                        .put("text", txt)
                        .put("ts", System.currentTimeMillis())
                )
                prefs.edit().putString("chat_messages", allMsgs.toString()).apply()
                renderScreen()
            }
        }

        contentContainer.addView(inputBox)
        contentContainer.addView(sendBtn)
        contentContainer.addView(buildFloatingBottomNav())
    }
        private fun renderSearchScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Search", lightGlass = false) {
            showHomePlusMenu()
        })

        val box = EditText(this).apply {
            hint = "Search name or @username..."
            setText(searchQueryText)
            setTextColor(Color.parseColor("#0F172A"))
            setHintTextColor(Color.parseColor("#64748B"))
            background = glassPill(Color.parseColor("#E6F8FAFC"), Color.parseColor("#FFFFFF"), 14)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
            setOnEditorActionListener { _, _, _ ->
                searchQueryText = text?.toString()?.trim().orEmpty()
                renderScreen()
                true
            }
        }
        contentContainer.addView(box)

        val listScroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { bottomMargin = dp(8) }
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val q = searchQueryText.lowercase()
        getSampleUsers().filter { u ->
            q.isEmpty() ||
                u.optString("name").lowercase().contains(q) ||
                u.optString("username").lowercase().contains(q)
        }.forEach { u ->
            val key = u.optString("key")
            val name = u.optString("name")
            val uname = u.optString("username")

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPill(Color.parseColor("#990F172A"), Color.parseColor("#6694A3B8"), 18)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
                setOnClickListener {
                    viewedProfileUserKey = key
                    currentMode = ScreenMode.PROFILE
                    renderScreen()
                }
            }

            row.addView(TextView(this).apply {
                text = "$name  (@$uname)"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })

            row.addView(TextView(this).apply {
                text = "View ›"
                textSize = 13f
                setTextColor(Color.parseColor("#93C5FD"))
            })

            listCol.addView(row)
        }

        listScroll.addView(listCol)
        contentContainer.addView(listScroll)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun renderProfileScreen() {
        contentContainer.gravity = Gravity.TOP
        val targetKey = viewedProfileUserKey ?: "self"
        val userObj = getSampleUsers().firstOrNull { it.optString("key") == targetKey }
            ?: getSampleUsers().first()

        val isOwnProfile = userObj.optString("key") == "self"
        val displayName = userObj.optString("name")
        val username = userObj.optString("username")
        val bio = userObj.optString("bio")
        val storiesCount = userObj.optInt("stories", 0)
        val extraLikes = prefs.getInt("profile_likes_$targetKey", 0)
        val likesCount = userObj.optInt("likes", 0) + extraLikes
        val dealsCount = userObj.optInt("deals", 0)

        topBarHost.addView(buildTopHeaderForMainTabs("@$username", lightGlass = false) {
            showHomePlusMenu()
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val headerCard = FrameLayout(this).apply {
            background = glassPill(Color.parseColor("#B80F172A"), Color.parseColor("#8894A3B8"), 24)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        if (!isOwnProfile) {
            val topRightGiftBtn = Button(this).apply {
                text = "🎁 Send Gift"
                isAllCaps = false
                textSize = 11f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 14)
                setPadding(dp(10), dp(4), dp(10), dp(4))
                layoutParams = FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT,
                    Gravity.TOP or Gravity.END
                )
                setOnClickListener {
                    openSendGiftDialog(displayName, username, targetKey)
                }
            }
            headerCard.addView(topRightGiftBtn)
        }

        val innerProfileCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val avatarView = ImageView(this)
        applyCircularCrop(avatarView, 92)
        val avatarPath = prefs.getString("user_avatar_path", "").orEmpty()
        if (isOwnProfile && avatarPath.isNotBlank() && File(avatarPath).exists()) {
            avatarView.setImageBitmap(BitmapFactory.decodeFile(avatarPath))
        } else {
            val fallbackRes = resolveDrawableId("ic_launcher_foreground", "bg_gift_blue_plush")
            if (fallbackRes != 0) avatarView.setImageResource(fallbackRes)
        }
        innerProfileCol.addView(avatarView)

        innerProfileCol.addView(TextView(this).apply {
            text = displayName
            textSize = 20f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(8) }
        })

        innerProfileCol.addView(TextView(this).apply {
            text = "@$username"
            textSize = 13f
            setTextColor(Color.parseColor("#CBD5E1"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(2) }
        })

        innerProfileCol.addView(TextView(this).apply {
            text = bio
            textSize = 13f
            setTextColor(Color.parseColor("#E2E8F0"))
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(6); bottomMargin = dp(10) }
        })

        val statsRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }
        listOf(
            "$storiesCount" to "Stories",
            "$likesCount" to "Like",
            "$dealsCount" to "Deals"
        ).forEach { (num, lbl) ->
            statsRow.addView(TextView(this).apply {
                text = "$num\n$lbl"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }
        innerProfileCol.addView(statsRow)

        if (isOwnProfile) {
            val editBtn = Button(this).apply {
                text = "Edit Profile"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 16)
                setPadding(dp(18), dp(8), dp(18), dp(8))
                setOnClickListener {
                    currentMode = ScreenMode.EDIT_PROFILE
                    renderScreen()
                }
            }
            innerProfileCol.addView(editBtn)
        } else {
            val actionRow = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                )
            }
            actionRow.addView(Button(this).apply {
                text = "Message"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#1E293B"), Color.parseColor("#94A3B8"), 16)
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { rightMargin = dp(6) }
                setOnClickListener {
                    prefs.edit().putString("active_chat_peer", username).apply()
                    currentMode = ScreenMode.CHAT
                    renderScreen()
                }
            })
            actionRow.addView(Button(this).apply {
                text = "Like"
                isAllCaps = false
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 16)
                layoutParams = LinearLayout.LayoutParams(0, dp(40), 1f).apply { leftMargin = dp(6) }
                setOnClickListener {
                    val cur = prefs.getInt("profile_likes_$targetKey", 0)
                    prefs.edit().putInt("profile_likes_$targetKey", cur + 1).apply()
                    renderScreen()
                }
            })
            innerProfileCol.addView(actionRow)
        }

        headerCard.addView(innerProfileCol)
        col.addView(headerCard)
                col.addView(renderProfileGiftsSection(targetKey))

        if (storiesCount == 0) {
            col.addView(TextView(this).apply {
                text = "No stories yet"
                textSize = 14f
                setTextColor(Color.parseColor("#CBD5E1"))
                gravity = Gravity.CENTER
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(18); bottomMargin = dp(16) }
            })
        }

        scroll.addView(col)
        contentContainer.addView(scroll)
        contentContainer.addView(buildFloatingBottomNav())
    }

    private fun renderEditProfileScreen() {
        contentContainer.gravity = Gravity.TOP
        topBarHost.addView(buildTopHeaderForMainTabs("Edit Profile", lightGlass = false) {
            currentMode = ScreenMode.PROFILE
            renderScreen()
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                0,
                1f
            ).apply { topMargin = dp(8); bottomMargin = dp(8) }
        }
        val col = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#B80F172A"), Color.parseColor("#8894A3B8"), 22)
            setPadding(dp(16), dp(16), dp(16), dp(16))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        val currentName = prefs.getString("user_display_name", "Aayu").orEmpty()
        val currentUser = prefs.getString("user_username", "uyrerare").orEmpty()
        val currentBio = prefs.getString("user_bio", "Just tryin to DISAPPEAR!!").orEmpty()

        val pickAvatarBtn = Button(this).apply {
            text = "Change Photo (1:1 Circle Crop)"
            isAllCaps = false
            textSize = 13f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#1E293B"), Color.parseColor("#94A3B8"), 14)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(42)
            ).apply { bottomMargin = dp(12) }
            setOnClickListener {
                val intent = Intent(Intent.ACTION_GET_CONTENT).apply { type = "image/*" }
                startActivityForResult(Intent.createChooser(intent, "Select Profile Photo"), REQ_PICK_AVATAR)
            }
        }

        fun makeField(hintText: String, initial: String): EditText {
            return EditText(this).apply {
                hint = hintText
                setText(initial)
                setTextColor(Color.WHITE)
                setHintTextColor(Color.parseColor("#94A3B8"))
                background = glassPill(Color.parseColor("#661E293B"), Color.parseColor("#6694A3B8"), 14)
                setPadding(dp(12), dp(10), dp(12), dp(10))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
        }

        val nameInput = makeField("Unique Name (7-day cooldown)", currentName)
        val userInput = makeField("Unique @username (7-day cooldown)", currentUser)
        val bioInput = makeField("Bio", currentBio)

        val saveBtn = Button(this).apply {
            text = "Save Profile"
            isAllCaps = false
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            background = glassPill(Color.parseColor("#2563EB"), Color.parseColor("#93C5FD"), 16)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                dp(46)
            )
            setOnClickListener {
                val newName = nameInput.text?.toString()?.trim().orEmpty()
                val newUser = userInput.text?.toString()?.trim()?.removePrefix("@").orEmpty()
                val newBio = bioInput.text?.toString()?.trim().orEmpty()

                if (newName.isEmpty() || newUser.isEmpty()) {
                    Toast.makeText(this@MainActivity, "Name and username cannot be empty", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val nameChanged = !newName.equals(currentName, ignoreCase = true)
                val userChanged = !newUser.equals(currentUser, ignoreCase = true)

                if (nameChanged) {
                    val cdMsg = getCooldownRemainingMessage("last_name_change_ms")
                    if (cdMsg != null) {
                        Toast.makeText(this@MainActivity, cdMsg, Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    if (!isClaimAvailable(newName, currentName, "claimed_names", getSeedNames())) {
                        Toast.makeText(this@MainActivity, "Name '$newName' is already claimed", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                }

                if (userChanged) {
                    val cdMsg = getCooldownRemainingMessage("last_username_change_ms")
                    if (cdMsg != null) {
                        Toast.makeText(this@MainActivity, cdMsg, Toast.LENGTH_LONG).show()
                        return@setOnClickListener
                    }
                    if (!isClaimAvailable(newUser, currentUser, "claimed_usernames", getSeedUsernames())) {
                        Toast.makeText(this@MainActivity, "Username '@$newUser' is already claimed", Toast.LENGTH_SHORT).show()
                        return@setOnClickListener
                    }
                }

                val now = System.currentTimeMillis()
                val editor = prefs.edit()
                    .putString("user_display_name", newName)
                    .putString("user_username", newUser)
                    .putString("user_bio", newBio)

                if (nameChanged) {
                    editor.putLong("last_name_change_ms", now)
                    reserveClaimedValue(newName, "claimed_names", getSeedNames())
                }
                if (userChanged) {
                    editor.putLong("last_username_change_ms", now)
                    reserveClaimedValue(newUser, "claimed_usernames", getSeedUsernames())
                }
                editor.apply()

                Toast.makeText(this@MainActivity, "Profile updated", Toast.LENGTH_SHORT).show()
                currentMode = ScreenMode.PROFILE
                viewedProfileUserKey = "self"
                renderScreen()
            }
        }

        col.addView(pickAvatarBtn)
        col.addView(nameInput)
        col.addView(userInput)
        col.addView(bioInput)
        col.addView(saveBtn)
        scroll.addView(col)
        contentContainer.addView(scroll)
        contentContainer.addView(buildFloatingBottomNav())
    }

        private fun getFiveGiftsCatalog(): List<GiftCatalogItem> = listOf(
        GiftCatalogItem("car_1", "Black Roadster", 350, "gift_car_black", "🏎️"),
        GiftCatalogItem("car_2", "BMW Coupe", 350, "gift_car_bmw", "🚗"),
        GiftCatalogItem("car_3", "Green Tuner Car", 350, "gift_car_green", "🚘"),
        GiftCatalogItem("cat_1", "Crystal Cat", 499, "gift_cat_crystal", "🐱"),
        GiftCatalogItem("gf_1", "Girlfriend", 999, "gift_girlfriend", "💖")
    )

    private fun getUserGiftsJson(userKey: String): JSONArray {
        val raw = prefs.getString("user_gifts_$userKey", "[]").orEmpty()
        return try {
            JSONArray(raw)
        } catch (_: Exception) {
            JSONArray()
        }
    }

    private fun addBoughtGift(targetUserKey: String, item: GiftCatalogItem) {
        val arr = getUserGiftsJson(targetUserKey)
        arr.put(
            JSONObject()
                .put("id", item.id)
                .put("title", item.title)
                .put("price_rs", item.priceRs)
                .put("drawable_name", item.drawableName)
                .put("emoji", item.emojiFallback)
                .put("time_ms", System.currentTimeMillis())
        )
        prefs.edit().putString("user_gifts_$targetUserKey", arr.toString()).apply()
    }

    private fun openSendGiftDialog(displayName: String, username: String, targetUserKey: String) {
        val gifts = getFiveGiftsCatalog()
        val blueBgRes = resolveDrawableId("bg_gift_blue_plush")

        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#1D4ED8"))
            if (blueBgRes != 0) {
                background = ContextCompat.getDrawable(this@MainActivity, blueBgRes)
            }
            setPadding(dp(12), dp(14), dp(12), dp(14))
        }

        val overlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#880F172A"), Color.parseColor("#AAFFFFFF"), 22)
            setPadding(dp(12), dp(12), dp(12), dp(12))
            layoutParams = FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        overlay.addView(TextView(this).apply {
            text = "Send Gift to $displayName (@$username)"
            textSize = 16f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(10) }
        })

        val scroll = ScrollView(this).apply {
            layoutParams = LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(420))
        }
        val listCol = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            )
        }

        lateinit var dialogRef: AlertDialog

        gifts.forEach { g ->
            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                background = glassPill(Color.parseColor("#AA1E3A8A"), Color.parseColor("#BFFFFFFF"), 18)
                setPadding(dp(10), dp(8), dp(10), dp(8))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(8) }
            }

            val thumb = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(64), dp(64)).apply { rightMargin = dp(12) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = glassPill(Color.parseColor("#33FFFFFF"), Color.parseColor("#CCFFFFFF"), 14)
                clipToOutline = true
                outlineProvider = object : ViewOutlineProvider() {
                    override fun getOutline(v: View, outline: Outline) {
                        outline.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat())
                    }
                }
                val resId = resolveDrawableId(g.drawableName)
                if (resId != 0) setImageResource(resId)
            }

            val infoCol = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            }
            infoCol.addView(TextView(this).apply {
                text = "${g.emojiFallback}  ${g.title}"
                textSize = 15f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            })
            infoCol.addView(TextView(this).apply {
                text = "₹${g.priceRs}"
                textSize = 14f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.parseColor("#FDE047"))
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(2) }
            })

            val buyBtn = Button(this).apply {
                text = "Buy ₹${g.priceRs}"
                isAllCaps = false
                textSize = 12f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
                background = glassPill(Color.parseColor("#1D4ED8"), Color.parseColor("#BFDBFE"), 14)
                setPadding(dp(12), dp(6), dp(12), dp(6))
                setOnClickListener {
                    addBoughtGift(targetUserKey, g)
                    Toast.makeText(
                        this@MainActivity,
                        "Sent ${g.title} (₹${g.priceRs}) to @$username",
                        Toast.LENGTH_SHORT
                    ).show()
                    dialogRef.dismiss()
                    renderScreen()
                }
            }

            row.addView(thumb)
            row.addView(infoCol)
            row.addView(buyBtn)
            listCol.addView(row)
        }

        scroll.addView(listCol)
        overlay.addView(scroll)
        root.addView(overlay)

        dialogRef = AlertDialog.Builder(this)
            .setView(root)
            .setNegativeButton("Close", null)
            .create()
        dialogRef.show()
    }

    private fun renderProfileGiftsSection(userKeyId: String): View {
        val giftsArr = getUserGiftsJson(userKeyId)
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = glassPill(Color.parseColor("#880F172A"), Color.parseColor("#66FFFFFF"), 18)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(12) }
        }

        box.addView(TextView(this).apply {
            text = "Gifts (${giftsArr.length()})"
            textSize = 14f
            typeface = Typeface.DEFAULT_BOLD
            setTextColor(Color.WHITE)
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { bottomMargin = dp(8) }
        })

        if (giftsArr.length() == 0) {
            box.addView(TextView(this).apply {
                text = "No gifts yet"
                textSize = 13f
                setTextColor(Color.parseColor("#CBD5E1"))
            })
            return box
        }

        for (i in giftsArr.length() - 1 downTo 0) {
            val g = giftsArr.optJSONObject(i) ?: continue
            val title = g.optString("title", "Gift")
            val price = g.optInt("price_rs", 0)
            val dName = g.optString("drawable_name", "")
            val emoji = g.optString("emoji", "🎁")

            val row = LinearLayout(this).apply {
                orientation = LinearLayout.HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(6) }
            }

            val img = ImageView(this).apply {
                layoutParams = LinearLayout.LayoutParams(dp(42), dp(42)).apply { rightMargin = dp(10) }
                scaleType = ImageView.ScaleType.CENTER_CROP
                val resId = resolveDrawableId(dName)
                if (resId != 0) setImageResource(resId)
            }

            val txt = TextView(this).apply {
                text = "$emoji $title  •  ₹$price"
                textSize = 13f
                typeface = Typeface.DEFAULT_BOLD
                setTextColor(Color.WHITE)
            }

            row.addView(img)
            row.addView(txt)
            box.addView(row)
        }
        return box
    }
}
