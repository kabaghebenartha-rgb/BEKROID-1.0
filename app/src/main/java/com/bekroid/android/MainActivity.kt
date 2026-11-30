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
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import java.text.DateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("bekroid", MODE_PRIVATE) }
    private var dark = true
    private lateinit var page: LinearLayout
    private lateinit var bodyRef: LinearLayout
    private val blue = Color.rgb(40, 125, 245)

    private data class AppTile(
        val icon: String,
        val title: String,
        val subtitle: String,
        val action: () -> Unit
    )

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri = result.data?.data
            if (uri != null) showSelectedFile(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", true)
        window.statusBarColor = bg()
        window.navigationBarColor = bg()
        showDesktop()
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
    private fun bg(): Int = if (dark) Color.rgb(8, 17, 34) else Color.rgb(235, 243, 254)
    private fun panel(): Int = if (dark) Color.rgb(22, 39, 65) else Color.WHITE
    private fun panel2(): Int = if (dark) Color.rgb(31, 54, 86) else Color.rgb(222, 235, 252)
    private fun fg(): Int = if (dark) Color.WHITE else Color.rgb(22, 39, 63)
    private fun muted(): Int = if (dark) Color.rgb(166, 188, 218) else Color.rgb(78, 99, 128)

    private fun rounded(color: Int, radius: Float = 22f): GradientDrawable =
        GradientDrawable().apply { setColor(color); cornerRadius = dp(radius.toInt()).toFloat() }

    private fun gradient(colors: IntArray, radius: Int = 26): GradientDrawable =
        GradientDrawable(GradientDrawable.Orientation.TL_BR, colors).apply {
            cornerRadius = dp(radius).toFloat()
        }

    private fun label(text: String, size: Float = 15f, color: Int = fg(), bold: Boolean = false): TextView =
        TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(2), dp(4), dp(2), dp(4))
        }

    private fun button(text: String, action: () -> Unit): Button =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            textSize = 13f
            minHeight = dp(46)
            setTextColor(Color.WHITE)
            background = rounded(blue, 15f)
            setPadding(dp(12), dp(6), dp(12), dp(6))
            setOnClickListener { action() }
        }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(14), dp(13), dp(14), dp(13))
        background = rounded(panel(), 19f)
    }

    private fun tile(item: AppTile): LinearLayout {
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(13), dp(13), dp(11), dp(12))
            minimumHeight = dp(116)
            background = rounded(panel(), 19f)
            isClickable = true
            isFocusable = true
            contentDescription = item.title + ". " + item.subtitle
            setOnClickListener { item.action() }
        }
        box.addView(label(item.icon, 27f))
        box.addView(label(item.title, 14f, fg(), true))
        box.addView(label(item.subtitle, 10.5f, muted()))
        return box
    }

    private fun addGrid(items: List<AppTile>) {
        var index = 0
        while (index < items.size) {
            val row = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            row.addView(tile(items[index]), LinearLayout.LayoutParams(0, -2, 1f).apply {
                rightMargin = dp(5)
            })
            if (index + 1 < items.size) {
                row.addView(tile(items[index + 1]), LinearLayout.LayoutParams(0, -2, 1f).apply {
                    leftMargin = dp(5)
                })
            } else {
                row.addView(View(this), LinearLayout.LayoutParams(0, dp(116), 1f).apply {
                    leftMargin = dp(5)
                })
            }
            bodyRef.addView(row, LinearLayout.LayoutParams(-1, -2).apply {
                bottomMargin = dp(10)
            })
            index += 2
        }
    }

    private fun startPage(title: String, subtitle: String = "") {
        page = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(10), dp(16), dp(9))
            setBackgroundColor(bg())
        }

        val top = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        top.addView(label("BEKROID", 19f, fg(), true), LinearLayout.LayoutParams(0, -2, 1f))
        top.addView(label(if (hasInternet()) "● ONLINE" else "● OFFLINE", 10f,
            if (hasInternet()) Color.rgb(70, 210, 145) else Color.rgb(238, 174, 72), true))
        page.addView(top)

        page.addView(label(title, 12f, muted(), true))
        if (subtitle.isNotBlank()) page.addView(label(subtitle, 11f, muted()))

        val scroll = ScrollView(this).apply { isFillViewport = true }
        bodyRef = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, dp(9), 0, dp(15))
        }
        scroll.addView(bodyRef)
        page.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))

        val nav = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
            setPadding(0, dp(7), 0, 0)
            background = rounded(panel(), 17f)
        }
        nav.addView(button("⌂  Home") { showDesktop() }, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            rightMargin = dp(4)
        })
        nav.addView(button("▦  Apps") { showApps() }, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            leftMargin = dp(4); rightMargin = dp(4)
        })
        nav.addView(button("⚙  Settings") { showSettings() }, LinearLayout.LayoutParams(0, dp(46), 1f).apply {
            leftMargin = dp(4)
        })
        page.addView(nav)
        setContentView(page)
        window.statusBarColor = bg()
        window.navigationBarColor = bg()
    }

    private fun addGap(height: Int = 10) {
        bodyRef.addView(View(this), LinearLayout.LayoutParams(1, dp(height)))
    }

    private fun addText(text: String, size: Float = 15f, color: Int = fg(), bold: Boolean = false) {
        bodyRef.addView(label(text, size, color, bold))
    }

    private fun addButton(text: String, action: () -> Unit) {
        bodyRef.addView(button(text, action), LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(8)
        })
    }

    private fun addTile(icon: String, title: String, subtitle: String, action: () -> Unit) {
        val item = AppTile(icon, title, subtitle, action)
        bodyRef.addView(tile(item), LinearLayout.LayoutParams(-1, -2).apply {
            bottomMargin = dp(9)
        })
    }

    private fun showDesktop() {
        startPage("DESKTOP", "Your Bekroid workspace")
        val hero = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(19), dp(19), dp(19), dp(18))
            background = gradient(intArrayOf(Color.rgb(12, 76, 173), Color.rgb(31, 139, 219), Color.rgb(44, 184, 208)))
        }
        hero.addView(label("Welcome to Bekroid", 24f, Color.WHITE, true))
        hero.addView(label(DateFormat.getDateInstance(DateFormat.FULL, Locale.getDefault()).format(Date()), 12f, Color.WHITE))
        hero.addView(label(DateFormat.getTimeInstance(DateFormat.SHORT, Locale.getDefault()).format(Date()), 30f, Color.WHITE, true))
        hero.addView(label("A workspace made for your Android device.", 12f, Color.WHITE))
        bodyRef.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(13) })

        addText("QUICK STATUS", 11f, muted(), true)
        val status = card()
        status.addView(label("Network   " + networkLabel(), 13f, fg(), true))
        status.addView(label("Battery   " + batteryLabel(), 12f, muted()))
        status.addView(label("Free storage   " + storageFreeLabel(), 12f, muted()))
        bodyRef.addView(status, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) })

        addText("PINNED APPS", 11f, muted(), true)
        addGrid(listOf(
            AppTile("📁", "Bek Files", "Browse documents") { openFiles() },
            AppTile("📝", "Bek Notes", "Write and save") { showNotes() },
            AppTile("🌐", "Bek Browser", "Open the web") { openUrl("https://www.google.com") },
            AppTile("▦", "App Library", "All apps and tools") { showApps() },
            AppTile("▶", "YouTube", "Official YouTube") {
                openAppOrStore("com.google.android.youtube", "https://www.youtube.com",
                    "https://play.google.com/store/apps/details?id=com.google.android.youtube")
            },
            AppTile("G", "Google", "Google Search") { openUrl("https://www.google.com") }
        ))
        addButton("☰  Open Start Menu") { showStartMenu() }
    }

    private fun showStartMenu() {
        startPage("START MENU", "Your apps, tools and system shortcuts")
        addText("Good to see you.", 22f, fg(), true)
        addText("Choose an app to open.", 12f, muted())
        addGrid(listOf(
            AppTile("📁", "Bek Files", "Device documents") { openFiles() },
            AppTile("📝", "Bek Notes", "Saved notes") { showNotes() },
            AppTile("▣", "Calculator", "Basic calculations") { showCalculator() },
            AppTile("🌐", "Bek Browser", "Open the web") { openUrl("https://www.google.com") },
            AppTile("⬇", "Downloads", "Downloaded files") { openDownloads() },
            AppTile("⚙", "Settings", "Device and app settings") { showSettings() },
            AppTile("▤", "Storage", "Space on this device") { showStorage() },
            AppTile("⏻", "Power", "Android power settings") { openSystemSettings() }
        ))
        addText("SYSTEM", 11f, muted(), true)
        addButton("Open Android Settings") { openSystemSettings() }
    }

    private fun showApps() {
        startPage("APP LIBRARY", "Apps and services available from Bekroid")
        addText("Bekroid applications", 21f, fg(), true)
        addGrid(listOf(
            AppTile("📁", "Bek Files", "Open a document") { openFiles() },
            AppTile("📝", "Bek Notes", "Create and save notes") { showNotes() },
            AppTile("▣", "Calculator", "Four basic operations") { showCalculator() },
            AppTile("🌐", "Bek Browser", "Use your browser") { openUrl("https://www.google.com") },
            AppTile("⬇", "Downloads", "Android downloads") { openDownloads() },
            AppTile("🛍", "Bek Store", "Official app marketplace") { openStore() },
            AppTile("Chrome", "Google Chrome", "Open or find Chrome") {
                openAppOrStore("com.android.chrome", "https://www.google.com/chrome/",
                    "https://play.google.com/store/apps/details?id=com.android.chrome")
            },
            AppTile("▶", "YouTube", "Open or find YouTube") {
                openAppOrStore("com.google.android.youtube", "https://www.youtube.com",
                    "https://play.google.com/store/apps/details?id=com.google.android.youtube")
            },
            AppTile("G", "Google Search", "Search the web") { openUrl("https://www.google.com") },
            AppTile("▤", "Storage", "See available space") { showStorage() },
            AppTile("⚙", "Settings", "Network and appearance") { showSettings() },
            AppTile("ℹ", "About", "Bekroid information") { showAbout() }
        ))
        addText("External services open through Android or their official websites.", 11f, muted())
    }

    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        try {
            picker.launch(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "No document picker is available.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showSelectedFile(uri: Uri) {
        var name = uri.lastPathSegment ?: "Selected document"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) name = cursor.getString(index) ?: name
        }
        startPage("BEK FILES", "Android document picker")
        addText("Selected document", 13f, muted())
        addText(name, 21f, fg(), true)
        addText("The document is selected. Android controls access to this file.", 12f, muted())
        addButton("Choose another file") { openFiles() }
        addButton("Open with another app") {
            val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try {
                startActivity(viewIntent)
            } catch (_: Exception) {
                Toast.makeText(this, "No app can open this file type.", Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun showNotes() {
        startPage("BEK NOTES", "Your notes stay on this device")
        val editor = EditText(this).apply {
            minLines = 10
            gravity = Gravity.TOP
            textSize = 16f
            setText(prefs.getString("notes", ""))
            hint = "Write something..."
            setTextColor(fg())
            setHintTextColor(muted())
            setPadding(dp(13), dp(13), dp(13), dp(13))
            background = rounded(panel(), 18f)
        }
        bodyRef.addView(editor, LinearLayout.LayoutParams(-1, dp(250)))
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
        startPage("CALCULATOR", "A simple Bekroid calculator")
        val first = EditText(this).apply {
            hint = "First number"
            inputType = 8194
            textSize = 18f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        val second = EditText(this).apply {
            hint = "Second number"
            inputType = 8194
            textSize = 18f
            setPadding(dp(12), dp(10), dp(12), dp(10))
        }
        bodyRef.addView(first, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        bodyRef.addView(second, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        val result = label("Result appears here", 22f, fg(), true)
        val resultCard = card()
        resultCard.addView(result)
        bodyRef.addView(resultCard, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })

        listOf("Add" to "+", "Subtract" to "-", "Multiply" to "*", "Divide" to "/").forEach { operation ->
            addButton(operation.first) {
                val a = first.text.toString().toDoubleOrNull()
                val b = second.text.toString().toDoubleOrNull()
                if (a == null || b == null) {
                    result.text = "Enter two valid numbers."
                } else if (operation.second == "/" && b == 0.0) {
                    result.text = "Cannot divide by zero."
                } else {
                    val answer = when (operation.second) {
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
        startPage("SETTINGS", "Personalize your Bekroid workspace")
        addText("APPEARANCE", 11f, muted(), true)
        val appearance = card()
        val toggle = Switch(this).apply {
            text = "Dark mode"
            textSize = 15f
            setTextColor(fg())
            isChecked = dark
            setOnCheckedChangeListener { _, checked ->
                dark = checked
                prefs.edit().putBoolean("dark", checked).apply()
                showSettings()
            }
        }
        appearance.addView(toggle)
        appearance.addView(label("Choose the appearance that is comfortable for your screen.", 11f, muted()))
        bodyRef.addView(appearance, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(15) })

        addText("NETWORK & INTERNET", 11f, muted(), true)
        val network = card()
        network.addView(label(networkLabel(), 16f, fg(), true))
        network.addView(label(if (hasInternet()) "Internet capability detected." else "No active internet connection detected.", 11f, muted()))
        bodyRef.addView(network, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
        addButton("Open Wi-Fi settings") { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        addButton("Open network settings") { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        addButton("Refresh status") { showSettings() }

        addGap(8)
        addText("DEVICE", 11f, muted(), true)
        addButton("Storage information") { showStorage() }
        addButton("Device information") { showDeviceInfo() }
        addButton("About Bekroid") { showAbout() }
    }

    private fun showStorage() {
        startPage("DEVICE STORAGE", "Storage figures are provided by Android")
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes
        val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0L)
        val summary = card()
        summary.addView(label(formatBytes(free), 28f, fg(), true))
        summary.addView(label("Available internal storage", 12f, muted()))
        summary.addView(label("Used: " + formatBytes(used), 13f, fg()))
        summary.addView(label("Total: " + formatBytes(total), 13f, fg()))
        bodyRef.addView(summary, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        val percent = if (total > 0L) ((used.toDouble() / total.toDouble()) * 100.0).toInt() else 0
        addText("Storage used: " + percent + "%", 15f, fg(), true)
        val bar = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100
            progress = percent.coerceIn(0, 100)
        }
        bodyRef.addView(bar, LinearLayout.LayoutParams(-1, dp(12)).apply { bottomMargin = dp(12) })
        addText("This is your device's shared internal data storage, not extra storage created by Bekroid.", 12f, muted())
        addButton("Open Android storage settings") {
            try { startActivity(Intent(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)) }
            catch (_: Exception) { openSystemSettings() }
        }
    }

    private fun showDeviceInfo() {
        startPage("DEVICE INFORMATION", "Details reported by Android")
        addText("Android version", 12f, muted())
        addText(android.os.Build.VERSION.RELEASE ?: "Unknown", 18f, fg(), true)
        addGap(5)
        addText("Device", 12f, muted())
        addText(android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL, 17f, fg(), true)
        addGap(5)
        addText("Bekroid version", 12f, muted())
        addText("0.3.0", 17f, fg(), true)
        addGap(5)
        addText("Network", 12f, muted())
        addText(networkLabel(), 15f, fg(), true)
        addGap()
        addButton("View storage information") { showStorage() }
    }

    private fun showAbout() {
        startPage("ABOUT BEKROID", "Project information")
        val hero = card()
        hero.addView(label("BEKROID", 25f, fg(), true))
        hero.addView(label("Android edition • Version 0.3.0", 14f, muted()))
        bodyRef.addView(hero, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(12) })
        addText("A desktop-style workspace that runs as an Android app.", 14f)
        addText("Bekroid provides its own home screen, app library, notes, calculator and device shortcuts.", 12f, muted())
        addGap()
        addText("Bekroid does not replace Android or become a separate bootable operating system on this device.", 12f, muted())
        addText("Chrome, YouTube, Google and the app marketplace are opened through installed Android apps or official services.", 12f, muted())
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "0 MB"
        val gb = bytes / (1024.0 * 1024.0 * 1024.0)
        return if (gb >= 1.0) String.format(Locale.getDefault(), "%.2f GB", gb)
        else String.format(Locale.getDefault(), "%.0f MB", bytes / (1024.0 * 1024.0))
    }

    private fun storageFreeLabel(): String {
        return try {
            formatBytes(StatFs(Environment.getDataDirectory().path).availableBytes) + " free"
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun batteryLabel(): String {
        return try {
            val intent = registerReceiver(null, android.content.IntentFilter(Intent.ACTION_BATTERY_CHANGED))
            val level = intent?.getIntExtra("level", -1) ?: -1
            val scale = intent?.getIntExtra("scale", -1) ?: -1
            if (level >= 0 && scale > 0) ((level * 100) / scale).toString() + "%"
            else "Unavailable"
        } catch (_: Exception) {
            "Unavailable"
        }
    }

    private fun openUrl(url: String) {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        } catch (_: Exception) {
            Toast.makeText(this, "No browser is available.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openAppOrStore(packageName: String, webUrl: String, storeUrl: String) {
        val launch = packageManager.getLaunchIntentForPackage(packageName)
        if (launch != null) {
            try {
                startActivity(launch)
            } catch (_: Exception) {
                openUrl(webUrl)
            }
        } else {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=" + packageName)))
            } catch (_: Exception) {
                openUrl(storeUrl)
            }
        }
    }

    private fun openStore() {
        try {
            startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://store")))
        } catch (_: Exception) {
            openUrl("https://play.google.com/store")
        }
    }

    private fun openDownloads() {
        try {
            startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
        } catch (_: Exception) {
            openUrl("https://www.google.com/chrome/")
        }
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
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) {
            showSettings()
        }
    }
}
