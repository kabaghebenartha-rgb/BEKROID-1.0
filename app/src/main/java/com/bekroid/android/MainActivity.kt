package com.bekroid.android

import android.app.Activity
import android.app.DownloadManager
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("bekroid", MODE_PRIVATE) }
    private var dark = true
    private lateinit var page: LinearLayout
    private lateinit var scroll: ScrollView
    private val blue = Color.rgb(35, 116, 232)

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            if (uri != null) showSelectedFile(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", true)
        showDesktop()
    }

    private fun bg(): Int = if (dark) Color.rgb(12, 22, 42) else Color.rgb(239, 245, 253)
    private fun panel(): Int = if (dark) Color.rgb(25, 42, 68) else Color.WHITE
    private fun fg(): Int = if (dark) Color.WHITE else Color.rgb(24, 39, 60)
    private fun muted(): Int = if (dark) Color.rgb(174, 193, 218) else Color.rgb(83, 101, 126)

    private fun rounded(color: Int, radius: Float = 22f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = radius }

    private fun label(text: String, size: Float = 15f, color: Int = fg(), bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(2, 5, 2, 5)
        }

    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 14f
            setTextColor(Color.WHITE)
            background = rounded(blue, 16f)
            setPadding(12, 8, 12, 8)
            setOnClickListener { action() }
        }

    private fun tile(icon: String, title: String, subtitle: String, action: () -> Unit): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(14, 13, 14, 13)
            background = rounded(panel(), 20f)
            isClickable = true
            isFocusable = true
            setOnClickListener { action() }
        }
        box.addView(label(icon, 27f))
        box.addView(label(title, 15f, fg(), true))
        box.addView(label(subtitle, 11f, muted()))
        return box
    }

    private fun startPage(title: String, showStart: Boolean = true) {
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(16, 14, 16, 10)
            setBackgroundColor(bg())
        }
        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label("BEKROID", 20f, fg(), true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(label("●  " + networkLabel(), 11f, if (hasInternet()) Color.rgb(75, 205, 135) else Color.rgb(238, 174, 72)))
        page.addView(top)
        page.addView(label(title, 12f, muted(), true))
        scroll = ScrollView(this)
        scroll.isFillViewport = true
        val body = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 10, 0, 16)
        }
        scroll.addView(body)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 8, 0, 0)
        }
        nav.addView(button("⌂ Home") { showDesktop() }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("▦ Apps") { showApps() }, LinearLayout.LayoutParams(0, -2, 1f))
        nav.addView(button("⚙ Settings") { showSettings() }, LinearLayout.LayoutParams(0, -2, 1f))
        page.addView(nav)
        setContentView(page)
        bodyRef = body
    }

    private lateinit var bodyRef: LinearLayout

    private fun addGap(height: Int = 10) {
        bodyRef.addView(View(this), LinearLayout.LayoutParams(1, height))
    }

    private fun addText(text: String, size: Float = 15f, color: Int = fg(), bold: Boolean = false) {
        bodyRef.addView(label(text, size, color, bold))
    }

    private fun addButton(text: String, action: () -> Unit) {
        val b = button(text, action)
        bodyRef.addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun addTile(icon: String, title: String, subtitle: String, action: () -> Unit) {
        val t = tile(icon, title, subtitle, action)
        bodyRef.addView(t, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 9 })
    }

    private fun showDesktop() {
        startPage("YOUR DESKTOP")
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(18, 20, 18, 20)
            background = GradientDrawable(GradientDrawable.Orientation.TL_BR,
                intArrayOf(Color.rgb(18, 92, 190), Color.rgb(38, 155, 222))).apply { cornerRadius = 26f }
        }
        hero.addView(label("Welcome back", 25f, Color.WHITE, true))
        hero.addView(label("A workspace made by Bek.", 14f, Color.WHITE))
        hero.addView(label(networkLabel(), 12f, Color.WHITE))
        bodyRef.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 16 })
        addText("DESKTOP SHORTCUTS", 12f, muted(), true)
        addTile("📁", "Bek Files", "Browse documents on your device") { openFiles() }
        addTile("🌐", "Bek Browser", "Open the internet in your browser") { openUrl("https://www.google.com") }
        addTile("▶", "YouTube", "Open the official YouTube service") { openAppOrStore("com.google.android.youtube", "https://www.youtube.com", "https://play.google.com/store/apps/details?id=com.google.android.youtube") }
        addTile("G", "Google", "Search the web with Google") { openUrl("https://www.google.com") }
        addTile("📝", "Bek Notes", "Write and save notes") { showNotes() }
        addTile("▦", "App Library", "Open all Bekroid apps and services") { showApps() }
        addGap()
        addButton("☰  Open Start Menu") { showStartMenu() }
    }

    private fun showStartMenu() {
        startPage("START MENU")
        addText("Find an app", 23f, fg(), true)
        addText("Choose an app or service to open.", 13f, muted())
        addTile("📁", "Bek Files", "Browse device documents") { openFiles() }
        addTile("📝", "Bek Notes", "Saved notes") { showNotes() }
        addTile("▣", "Calculator", "Basic calculations") { showCalculator() }
        addTile("🌐", "Bek Browser", "Open web browser") { openUrl("https://www.google.com") }
        addTile("⚙", "Settings", "Network and appearance") { showSettings() }
        addTile("⏻", "Power options", "Android power settings are controlled by Android") { openSystemSettings() }
    }

    private fun showApps() {
        startPage("APP LIBRARY")
        addText("Bekroid applications", 22f, fg(), true)
        addTile("📁", "Bek Files", "Open a document") { openFiles() }
        addTile("📝", "Bek Notes", "Create and save notes") { showNotes() }
        addTile("▣", "Calculator", "Add, subtract, multiply and divide") { showCalculator() }
        addTile("🌐", "Bek Browser", "Use your installed browser") { openUrl("https://www.google.com") }
        addTile("⬇", "Downloads", "View Android downloads") { openDownloads() }
        addTile("🛍", "Bek Store", "Find apps through Google Play") { openStore() }
        addTile("Chrome", "Google Chrome", "Open Chrome or its official Play Store listing") { openAppOrStore("com.android.chrome", "https://www.google.com/chrome/", "https://play.google.com/store/apps/details?id=com.android.chrome") }
        addTile("▶", "YouTube", "Open YouTube or its official Play Store listing") { openAppOrStore("com.google.android.youtube", "https://www.youtube.com", "https://play.google.com/store/apps/details?id=com.google.android.youtube") }
        addTile("G", "Google Search", "Search using Google") { openUrl("https://www.google.com") }
        addTile("⚙", "Settings", "Network and appearance settings") { showSettings() }
    }

    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try { picker.launch(intent) } catch (_: Exception) {
            Toast.makeText(this, "No document picker is available.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showSelectedFile(uri: Uri) {
        var name = uri.lastPathSegment ?: "Selected document"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) name = cursor.getString(index) ?: name
        }
        startPage("BEK FILES")
        addText("Selected document", 13f, muted())
        addText(name, 22f, fg(), true)
        addText("The file was selected from Android's document picker.", 13f, muted())
        addButton("Choose another file") { openFiles() }
        addButton("Open with another app") {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { startActivity(viewIntent) } catch (_: Exception) {
                Toast.makeText(this, "No app can open this file type.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showNotes() {
        startPage("BEK NOTES")
        addText("Your notes are stored on this device.", 13f, muted())
        val editor = EditText(this).apply {
            minLines = 9
            gravity = Gravity.TOP
            textSize = 16f
            setText(prefs.getString("notes", ""))
            hint = "Write something..."
            setTextColor(fg())
            setHintTextColor(muted())
            setPadding(12, 12, 12, 12)
            background = rounded(panel(), 18f)
        }
        bodyRef.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        addGap()
        addButton("Save Notes") {
            prefs.edit().putString("notes", editor.text.toString()).apply()
            Toast.makeText(this, "Notes saved on this device.", Toast.LENGTH_SHORT).show()
        }
        addButton("Clear Notes") {
            editor.setText("")
            prefs.edit().remove("notes").apply()
            Toast.makeText(this, "Notes cleared.", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showCalculator() {
        startPage("CALCULATOR")
        val first = EditText(this).apply { hint = "First number"; inputType = 8194; textSize = 18f }
        val second = EditText(this).apply { hint = "Second number"; inputType = 8194; textSize = 18f }
        bodyRef.addView(first)
        bodyRef.addView(second)
        val result = label("Result appears here", 22f, fg(), true)
        bodyRef.addView(result)
        listOf("Add" to "+", "Subtract" to "-", "Multiply" to "*", "Divide" to "/").forEach { pair ->
            addButton(pair.first) {
                val a = first.text.toString().toDoubleOrNull()
                val b = second.text.toString().toDoubleOrNull()
                if (a == null || b == null) result.text = "Enter two valid numbers."
                else if (pair.second == "/" && b == 0.0) result.text = "Cannot divide by zero."
                else {
                    val answer = when (pair.second) {
                        "+" -> a + b
                        "-" -> a - b
                        "*" -> a * b
                        else -> a / b
                    }
                    result.text = "Result: " + answer
                }
            }
        }
    }

    private fun showSettings() {
        startPage("SETTINGS")
        addText("Appearance", 20f, fg(), true)
        val toggle = Switch(this).apply {
            text = "Dark mode"
            setTextColor(fg())
            isChecked = dark
            setOnCheckedChangeListener { _, checked ->
                dark = checked
                prefs.edit().putBoolean("dark", checked).apply()
                showSettings()
            }
        }
        bodyRef.addView(toggle)
        addGap()
        addText("NETWORK & INTERNET", 12f, muted(), true)
        addText(networkLabel(), 18f, fg(), true)
        addButton("Open Wi-Fi settings") { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        addButton("Open network settings") { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        addButton("Refresh network status") { showSettings() }
        addGap()
        addText("DEVICE", 12f, muted(), true)
        addButton("Device information") {
            startPage("DEVICE INFORMATION")
            addText("Android: " + android.os.Build.VERSION.RELEASE)
            addText("Device: " + android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL)
            addText("Bekroid Android: 0.2.0")
        }
        addButton("About Bekroid") { showAbout() }
    }

    private fun showAbout() {
        startPage("ABOUT BEKROID")
        addText("Bekroid Android 0.2.0", 23f, fg(), true)
        addText("A desktop-style workspace that runs as an Android app.")
        addText("It is not a replacement for Android itself.")
        addText("Some services open official websites or Android settings.")
    }

    private fun openUrl(url: String) {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
        catch (_: Exception) { Toast.makeText(this, "No browser is available.", Toast.LENGTH_LONG).show() }
    }

    private fun openAppOrStore(packageName: String, webUrl: String, storeUrl: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            try { startActivity(launch) } catch (_: Exception) { openUrl(webUrl) }
        } else {
            try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + packageName))) }
            catch (_: Exception) { openUrl(storeUrl) }
        }
    }

    private fun openStore() {
        try { startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=com.android.chrome"))) }
        catch (_: Exception) { openUrl("https://play.google.com/store") }
    }

    private fun openDownloads() {
        try { startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS)) }
        catch (_: Exception) { openUrl("https://www.google.com/chrome/") }
    }

    private fun hasInternet(): Boolean {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun networkLabel(): String {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        val network = cm.activeNetwork ?: return "Offline"
        val caps = cm.getNetworkCapabilities(network) ?: return "Offline"
        if (!caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)) return "Connected without internet"
        return when {
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> "Wi-Fi connected"
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "Mobile data connected"
            else -> "Internet connected"
        }
    }

    private fun openSystemSettings() {
        try { startActivity(Intent(Settings.ACTION_SETTINGS)) }
        catch (_: Exception) { showSettings() }
    }
}
