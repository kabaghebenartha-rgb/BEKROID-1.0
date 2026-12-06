package com.bekroid.android

import android.app.Activity
import android.content.Intent
import android.content.ClipData
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.DownloadListener
import android.app.DownloadManager
import android.webkit.URLUtil
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.documentfile.provider.DocumentFile
import androidx.appcompat.app.AppCompatActivity
import com.bekroid.android.vm.BekroidGuestInstaller
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import java.net.URLConnection
import java.io.File
import kotlin.math.max

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("bekroid", MODE_PRIVATE) }
    private val blue = Color.rgb(35, 117, 232)
    private val navy = Color.rgb(8, 22, 48)
    private lateinit var root: FrameLayout
    private lateinit var desktop: LinearLayout
    private lateinit var windowLayer: FrameLayout
    private var startPanel: View? = null
    private var z = 10
    private var dark = true
    private var selectedFile: Uri? = null
    private var fileTreeUri: Uri? = null
    private lateinit var taskbarStatus: TextView
    private lateinit var taskbarApps: LinearLayout
    private data class WindowEntry(val view: LinearLayout, val title: String, val button: TextView, var minimized: Boolean = false, var savedLayout: FrameLayout.LayoutParams? = null, var savedX: Float = 0f, var savedY: Float = 0f)
    private val openWindows = linkedMapOf<View, WindowEntry>()
    private var reduceMotion = false
    private val clockHandler = Handler(Looper.getMainLooper())
    private val clockUpdater = object : Runnable {
        override fun run() {
            if (::taskbarStatus.isInitialized) {
                taskbarStatus.text = "◉  ▰\n" + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
            }
            clockHandler.postDelayed(this, 30_000L)
        }
    }

    private val picker = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            selectedFile = result.data?.data
            selectedFile?.let { openFileDetails(it) }
        }
    }

    private val folderPicker = registerForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            } catch (_: Exception) {
                Toast.makeText(this, "Folder access could not be saved permanently", Toast.LENGTH_SHORT).show()
            }
            fileTreeUri = uri
            prefs.edit().putString("files_tree_uri", uri.toString()).apply()
            showFilesWindow()
        }
    }

    private val vmImagePicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try {
                contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: Exception) {
                // Some document providers do not offer persistable access.
            }
            prefs.edit().putString("vm_image_uri", uri.toString()).apply()
            Toast.makeText(this, "Boot image selected for the VM profile", Toast.LENGTH_SHORT).show()
            showVmWindow()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", true)
        reduceMotion = prefs.getBoolean("reduce_motion", false)
        buildDesktop()
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                val panel = startPanel
                if (panel != null) {
                    toggleStart()
                    return
                }
                val topWindow = if (::windowLayer.isInitialized) {
                    (windowLayer.childCount - 1 downTo 0)
                        .map { windowLayer.getChildAt(it) }
                        .firstOrNull { openWindows.containsKey(it) }
                } else null
                if (topWindow != null) {
                    val entry = openWindows[topWindow]
                    minimizeWindow(topWindow, entry?.title ?: "Application")
                } else {
                    isEnabled = false
                    onBackPressedDispatcher.onBackPressed()
                    isEnabled = true
                }
            }
        })
        applyImmersiveMode()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveMode()
    }

    @Suppress("DEPRECATION")
    private fun applyImmersiveMode() {
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_FULLSCREEN or
            View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or
            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY or
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE or
            View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN or
            View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
        )
    }

    override fun onResume() {
        super.onResume()
        clockHandler.removeCallbacks(clockUpdater)
        clockUpdater.run()
    }

    override fun onPause() {
        clockHandler.removeCallbacks(clockUpdater)
        persistWindowGeometry()
        super.onPause()
    }

    private fun windowPreferenceKey(title: String): String =
        title.lowercase(Locale.ROOT).replace(Regex("[^a-z0-9]+"), "_").trim('_')

    private fun persistWindowGeometry() {
        if (!::windowLayer.isInitialized) return
        val editor = prefs.edit()
        openWindows.values.forEach { entry ->
            val key = windowPreferenceKey(entry.title)
            val win = entry.view
            val params = win.layoutParams as? FrameLayout.LayoutParams
            if (params != null) {
                editor.putInt("window_${key}_width", params.width)
                editor.putInt("window_${key}_height", params.height)
                editor.putFloat("window_${key}_x", win.x)
                editor.putFloat("window_${key}_y", win.y)
            }
        }
        editor.apply()
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun animateView(view: View, duration: Long = 190L) {
        if (reduceMotion) return
        view.animate().cancel()
        view.alpha = 0f
        view.translationY = dp(9).toFloat()
        view.animate().alpha(1f).translationY(0f).setDuration(duration).start()
    }

    private fun appGlyph(title: String): String = when {
        title.contains("Browser", true) -> "🌐"
        title.contains("Download", true) -> "⬇"
        title.contains("Files", true) -> "📁"
        title.contains("Notes", true) -> "📝"
        title.contains("Store", true) -> "▣"
        title.contains("Library", true) -> "▦"
        title.contains("Calculator", true) -> "🧮"
        title.contains("Settings", true) -> "⚙"
        title.contains("Storage", true) -> "▤"
        title.contains("VM", true) -> "▥"
        title.contains("YouTube", true) -> "▶"
        else -> "▣"
    }

    private fun refreshTaskbarStates(active: View? = null) {
        openWindows.values.forEach { entry ->
            entry.button.alpha = if (entry.minimized) 0.68f else 1f
            entry.button.background = shape(
                if (entry.view === active) Color.argb(220, 45, 125, 235)
                else Color.argb(80, 255, 255, 255), 11
            )
            entry.button.text = appGlyph(entry.title) + if (entry.minimized) " ·" else ""
        }
    }

    private fun restoreWindow(win: View) {
        val entry = openWindows[win] ?: return
        if (entry.minimized) {
            entry.savedLayout?.let { win.layoutParams = FrameLayout.LayoutParams(it) }
            win.x = entry.savedX
            win.y = entry.savedY
            windowLayer.addView(win)
            entry.minimized = false
            animateView(win, 150L)
        }
        win.bringToFront()
        refreshTaskbarStates(win)
    }

    private fun closeWindow(win: View) {
        val entry = openWindows.remove(win)
        val finish = {
            windowLayer.removeView(win)
            entry?.let { taskbarApps.removeView(it.button) }
            refreshTaskbarStates()
        }
        if (reduceMotion) finish()
        else win.animate().alpha(0f).scaleX(0.96f).scaleY(0.96f).setDuration(130L)
            .withEndAction { finish() }.start()
    }
    private fun surface() = if (dark) Color.rgb(25, 42, 68) else Color.WHITE
    private fun textColor() = if (dark) Color.WHITE else Color.rgb(20, 35, 56)
    private fun muted() = if (dark) Color.rgb(185, 202, 226) else Color.rgb(90, 105, 125)
    private fun shape(color: Int, radius: Int = 18) = GradientDrawable().apply {
        setColor(color); cornerRadius = dp(radius).toFloat()
    }
    private fun gradient() = GradientDrawable(GradientDrawable.Orientation.TL_BR,
        intArrayOf(
            Color.rgb(5, 18, 48),
            Color.rgb(25, 45, 105),
            Color.rgb(77, 54, 145),
            Color.rgb(17, 112, 157),
            Color.rgb(8, 42, 76)
        )).apply { cornerRadius = dp(24).toFloat() }

    private fun styledSpinner(options: List<String>, selected: Int): Spinner {
        val adapter = object : ArrayAdapter<String>(this, android.R.layout.simple_spinner_item, options) {
            override fun getView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getView(position, convertView, parent) as TextView).apply {
                    setTextColor(textColor())
                    textSize = 16f
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                    background = shape(surface(), 10)
                }
            }
            override fun getDropDownView(position: Int, convertView: View?, parent: ViewGroup): View {
                return (super.getDropDownView(position, convertView, parent) as TextView).apply {
                    setTextColor(textColor())
                    textSize = 16f
                    setPadding(dp(14), dp(12), dp(14), dp(12))
                    setBackgroundColor(surface())
                }
            }
        }
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
        return Spinner(this).apply {
            this.adapter = adapter
            setSelection(selected.coerceIn(0, options.lastIndex))
            background = shape(surface(), 10)
        }
    }

    private fun text(value: String, size: Float = 14f, color: Int = textColor(), bold: Boolean = false) =
        TextView(this).apply {
            text = value; textSize = size; setTextColor(color)
            if (bold) setTypeface(typeface, Typeface.BOLD)
            setPadding(dp(3), dp(3), dp(3), dp(3))
        }

    private fun buildDesktop() {
        root = FrameLayout(this).apply { setBackgroundDrawable(gradient()) }
        desktop = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(15), dp(14), dp(15), dp(85))
        }
        val heading = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        heading.addView(text("BEKROID", 20f, Color.WHITE, true), LinearLayout.LayoutParams(0, -2, 1f))
        heading.addView(text(if (online()) "● ONLINE" else "● OFFLINE", 11f,
            if (online()) Color.rgb(110, 240, 180) else Color.YELLOW, true))
        desktop.addView(heading)
        desktop.addView(text(DateFormat.getDateInstance(DateFormat.FULL).format(Date()), 12f, Color.WHITE))
        desktop.addView(text("Your workspace  •  Apps, files and tools", 12f, Color.rgb(232, 242, 255)))
        val shortcutCatalog = listOf(
            Triple("📁", "Bek Files", "files"), Triple("🌐", "Bek Browser", "browser"),
            Triple("📝", "Bek Notes", "notes"), Triple("▦", "App Library", "apps"),
            Triple("▶", "YouTube", "youtube"), Triple("⚙", "Settings", "settings"),
            Triple("⌕", "Google", "google"), Triple("↓", "Downloads", "downloads"),
            Triple("▣", "Bek Store", "store"), Triple("▥", "Bek VM", "vm"), Triple("🌐", "Chrome", "chrome"), Triple("▶", "Play Store", "playstore")
        )
        val savedOrder = prefs.getString("desktop_order", "").orEmpty().split("|").filter { it.isNotBlank() }
        val shortcuts = shortcutCatalog.sortedBy { item ->
            val savedIndex = savedOrder.indexOf(item.third)
            if (savedIndex < 0) Int.MAX_VALUE else savedIndex
        }
        val iconGrid = GridLayout(this).apply {
            columnCount = if (resources.configuration.smallestScreenWidthDp >= 600) 4 else 3
            setPadding(dp(2), dp(10), dp(2), dp(4))
        }
        shortcuts.forEach { (icon, name, action) ->
            val item = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(dp(5), dp(8), dp(5), dp(8))
                isClickable = true
                isFocusable = true
                tag = action
                background = shape(Color.argb(52, 255, 255, 255), 16)
                elevation = dp(3).toFloat()
                addView(text(icon, 27f, Color.WHITE), LinearLayout.LayoutParams(-2, dp(38)))
                addView(text(name, 10.5f, Color.WHITE, true).apply { gravity = Gravity.CENTER })
                setOnClickListener {
                    if (reduceMotion) launch(action)
                    else animate().scaleX(0.94f).scaleY(0.94f).setDuration(70L).withEndAction {
                        animate().scaleX(1f).scaleY(1f).setDuration(90L).start()
                        launch(action)
                    }.start()
                }
                setOnLongClickListener { view ->
                    view.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS)
                    val dragData = ClipData.newPlainText("Bekroid shortcut", name)
                    view.startDrag(dragData, View.DragShadowBuilder(view), view, 0)
                    true
                }
            }
            val cell = GridLayout.LayoutParams().apply {
                width = 0
                height = dp(82)
                columnSpec = GridLayout.spec(GridLayout.UNDEFINED, 1f)
                setMargins(dp(4), dp(4), dp(4), dp(4))
            }
            iconGrid.addView(item, cell)
        }
        iconGrid.setOnDragListener { _, event ->
            when (event.action) {
                android.view.DragEvent.ACTION_DRAG_STARTED -> true
                android.view.DragEvent.ACTION_DROP -> {
                    val source = event.localState as? View
                    if (source != null && source.parent === iconGrid) {
                        var targetIndex = -1
                        for (index in 0 until iconGrid.childCount) {
                            val child = iconGrid.getChildAt(index)
                            val hit = android.graphics.Rect()
                            child.getHitRect(hit)
                            if (hit.contains(event.x.toInt(), event.y.toInt())) {
                                targetIndex = index
                                break
                            }
                        }
                        if (targetIndex >= 0 && source !== iconGrid.getChildAt(targetIndex)) {
                            val params = source.layoutParams
                            iconGrid.removeView(source)
                            iconGrid.addView(source, targetIndex.coerceIn(0, iconGrid.childCount), params)
                            val newOrder = (0 until iconGrid.childCount).mapNotNull { iconGrid.getChildAt(it).tag as? String }
                            prefs.edit().putString("desktop_order", newOrder.joinToString("|")).apply()
                        }
                    }
                    true
                }
                android.view.DragEvent.ACTION_DRAG_ENDED -> true
                else -> true
            }
        }
        desktop.addView(iconGrid, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        root.addView(desktop, FrameLayout.LayoutParams(-1, -1))

        windowLayer = FrameLayout(this)
        root.addView(windowLayer, FrameLayout.LayoutParams(-1, -1))

        val taskbar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(8), dp(6), dp(8), dp(6))
            background = shape(Color.argb(232, 10, 19, 42), 22)
            elevation = dp(16).toFloat()
        }
        val start = TextView(this).apply {
            text = "⊞"; textSize = 27f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); background = shape(blue, 14)
            setOnClickListener { toggleStart() }
        }
        taskbar.addView(start, LinearLayout.LayoutParams(dp(48), dp(44)))
        val search = TextView(this).apply {
            text = "  Search apps"; textSize = 12f; setTextColor(Color.WHITE)
            gravity = Gravity.CENTER_VERTICAL; background = shape(Color.rgb(39, 57, 83), 16)
            setOnClickListener { toggleStart() }
        }
        taskbar.addView(search, LinearLayout.LayoutParams(dp(118), dp(42)).apply { leftMargin = dp(8); rightMargin = dp(6) })
        val appScroll = HorizontalScrollView(this).apply {
            isHorizontalScrollBarEnabled = false
            overScrollMode = View.OVER_SCROLL_NEVER
        }
        taskbarApps = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        appScroll.addView(taskbarApps, ViewGroup.LayoutParams(-2, -1))
        taskbar.addView(appScroll, LinearLayout.LayoutParams(0, dp(46), 1f))
        taskbarStatus = TextView(this).apply {
            text = "◉  ▰\n" + DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
            textSize = 10f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            contentDescription = "Network and current time"
        }
        taskbar.addView(taskbarStatus, LinearLayout.LayoutParams(dp(70), -2))
        root.addView(taskbar, FrameLayout.LayoutParams(-1, dp(58), Gravity.BOTTOM).apply {
            setMargins(dp(10), 0, dp(10), dp(10))
        })
        setContentView(root)
        if (!reduceMotion) {
            desktop.alpha = 0f
            desktop.animate().alpha(1f).setDuration(380L).start()
            taskbar.translationY = dp(16).toFloat()
            taskbar.animate().translationY(0f).setDuration(280L).start()
        }
        window.statusBarColor = navy
        window.navigationBarColor = navy
    }

    private fun toggleStart() {
        startPanel?.let { panel ->
            startPanel = null
            if (reduceMotion) root.removeView(panel)
            else panel.animate().alpha(0f).translationY(dp(10).toFloat()).setDuration(120L)
                .withEndAction { root.removeView(panel) }.start()
            return
        }
        val panel = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(17), dp(16), dp(17), dp(14))
            background = shape(if (dark) Color.rgb(20, 37, 63) else Color.rgb(245, 249, 255), 24)
            elevation = dp(18).toFloat()
        }
        panel.addView(text("Start", 22f, textColor(), true))
        panel.addView(text("Search and open applications", 12f, muted()))

        val search = SearchView(this).apply {
            queryHint = "Search Bekroid and installed apps"
            isIconified = false
            isSubmitButtonEnabled = false
            setBackgroundColor(surface())
        }
        panel.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(9)
            bottomMargin = dp(8)
        })

        val builtInApps = listOf(
            "Bek Files" to "files", "Bek Browser" to "browser",
            "Bek Notes" to "notes", "Calculator" to "calculator",
            "Downloads" to "downloads", "Bek Store" to "store",
            "App Library" to "apps", "Settings" to "settings",
            "Storage" to "storage", "Bek VM" to "vm",
            "Google" to "google", "YouTube" to "youtube",
            "Chrome" to "chrome", "Play Store" to "playstore"
        )
        val excludedPackages = setOf(
            packageName, "com.android.chrome", "com.google.android.youtube",
            "com.google.android.googlequicksearchbox", "com.android.vending"
        )
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installedApps = try {
            packageManager.queryIntentActivities(launcherIntent, 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName !in excludedPackages }
                .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.ROOT) }
        } catch (_: Exception) {
            emptyList()
        }

        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val resultsScroll = ScrollView(this).apply { addView(results) }
        panel.addView(resultsScroll, LinearLayout.LayoutParams(-1, dp(300)))

        fun renderStartResults(query: String) {
            results.removeAllViews()
            val term = query.trim()
            val builtInMatches = builtInApps.filter { it.first.contains(term, true) }
            val installedMatches = installedApps.filter { app ->
                val label = try { app.loadLabel(packageManager).toString() } catch (_: Exception) {
                    app.activityInfo.packageName
                }
                label.contains(term, true) || app.activityInfo.packageName.contains(term, true)
            }

            if (builtInMatches.isEmpty() && installedMatches.isEmpty()) {
                results.addView(text("No matching applications found.", 12f, muted()))
                return
            }

            if (builtInMatches.isNotEmpty()) {
                results.addView(text("Bekroid applications", 12f, muted(), true))
                builtInMatches.forEach { (name, action) ->
                    addAction(results, "▣   $name") {
                        root.removeView(panel)
                        startPanel = null
                        launch(action)
                    }
                }
            }
            if (installedMatches.isNotEmpty()) {
                results.addView(text("Installed Android applications", 12f, muted(), true).apply {
                    setPadding(0, dp(10), 0, dp(3))
                })
                installedMatches.forEach { app ->
                    val appPackage = app.activityInfo.packageName
                    val appName = try { app.loadLabel(packageManager).toString() } catch (_: Exception) {
                        appPackage
                    }
                    addAction(results, "📱   $appName") {
                        root.removeView(panel)
                        startPanel = null
                        val intent = packageManager.getLaunchIntentForPackage(appPackage)
                        if (intent != null) {
                            try { startActivity(intent) } catch (_: Exception) {
                                Toast.makeText(this, "Android could not open $appName", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(this, "This app does not provide a launch screen", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
            }
        }
        renderStartResults("")
        search.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                renderStartResults(query.orEmpty())
                search.clearFocus()
                return true
            }
            override fun onQueryTextChange(newText: String?): Boolean {
                renderStartResults(newText.orEmpty())
                return true
            }
        })

        panel.addView(text("Power  •  Android settings", 12f, muted()).apply {
            setPadding(dp(5), dp(10), dp(5), dp(5))
            setOnClickListener {
                root.removeView(panel)
                startPanel = null
                openAndroidSettings()
            }
        })
        startPanel = panel
        root.addView(panel, FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM).apply {
            setMargins(dp(12), 0, dp(12), dp(76))
        })
        panel.bringToFront()
        animateView(panel, 170L)
    }

    private fun launch(id: String) {
        when (id) {
            "files" -> showFilesWindow()
            "browser" -> showBrowserWindow("https://www.google.com")
            "google" -> openOfficialAppOrStore(
                "com.google.android.googlequicksearchbox",
                "https://play.google.com/store/apps/details?id=com.google.android.googlequicksearchbox",
                "https://www.google.com"
            )
            "chrome" -> openOfficialAppOrStore(
                "com.android.chrome",
                "https://play.google.com/store/apps/details?id=com.android.chrome",
                "https://www.google.com/chrome/"
            )
            "playstore" -> openOfficialAppOrStore(
                "com.android.vending",
                "https://play.google.com/store",
                "https://play.google.com/store"
            )
            "youtube" -> openOfficialAppOrStore(
                "com.google.android.youtube",
                "https://play.google.com/store/apps/details?id=com.google.android.youtube",
                "https://m.youtube.com"
            )
            "store" -> showStoreWindow()
            "downloads" -> showDownloadsWindow()
            "apps" -> showAppsWindow()
            "notes" -> showNotesWindow()
            "calculator" -> showCalculatorWindow()
            "settings" -> showSettingsWindow()
            "storage" -> showStorageWindow()
            "vm" -> showVmWindow()
        }
    }

    private fun makeWindow(title: String, width: Int = 340, height: Int = 440, scrollContent: Boolean = true): LinearLayout {
        // Scale app windows up on tablets while keeping a safe margin on phones.
        val metrics = resources.displayMetrics
        val windowSize = WindowGeometry.initialSize(
            metrics.widthPixels, metrics.heightPixels, dp(width), dp(height)
        )
        val windowWidth = windowSize.width
        val windowHeight = windowSize.height
        val win = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = shape(if (dark) Color.rgb(18, 32, 54) else Color.rgb(249, 252, 255), 18)
            elevation = dp(20).toFloat()
        }
        val bar = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(12), dp(5), dp(6), dp(5)); background = shape(blue, 16)
        }
        bar.addView(text(title, 13f, Color.WHITE, true), LinearLayout.LayoutParams(0, dp(40), 1f))
        val minimize = TextView(this).apply {
            text = "—"; textSize = 18f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            setOnClickListener { minimizeWindow(win, title) }
        }
        var isMaximized = false
        var previousParams: FrameLayout.LayoutParams? = null
        var previousX = 0f
        var previousY = 0f
        val maximize = TextView(this).apply {
            text = "□"; textSize = 17f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            contentDescription = "Maximize or restore window"
            setOnClickListener {
                if (!isMaximized) {
                    previousParams = FrameLayout.LayoutParams(win.layoutParams as FrameLayout.LayoutParams)
                    previousX = win.x
                    previousY = win.y
                    val fullScreenParams = FrameLayout.LayoutParams(-1, -1, Gravity.TOP).apply {
                        setMargins(dp(5), dp(35), dp(5), dp(68))
                    }
                    win.layoutParams = fullScreenParams
                    isMaximized = true
                    text = "❐"
                } else {
                    val restoreParams = previousParams
                    if (restoreParams != null) win.layoutParams = FrameLayout.LayoutParams(restoreParams)
                    win.x = previousX
                    win.y = previousY
                    isMaximized = false
                    text = "□"
                }
            }
        }
        val close = TextView(this).apply {
            text = "×"; textSize = 23f; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            setOnClickListener { closeWindow(win) }
        }
        listOf(minimize, maximize, close).forEach { bar.addView(it, LinearLayout.LayoutParams(dp(35), dp(38))) }
        bar.setOnTouchListener { _, event ->
            when (event.action) {
                MotionEvent.ACTION_DOWN -> {
                    win.tag = floatArrayOf(event.rawX, event.rawY, win.x, win.y)
                    win.bringToFront()
                    refreshTaskbarStates(win)
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val p = win.tag as? FloatArray ?: return@setOnTouchListener true
                    val position = WindowGeometry.clampPosition(
                        p[2] + event.rawX - p[0],
                        p[3] + event.rawY - p[1],
                        win.width, win.height, root.width, root.height,
                        dp(24), dp(70)
                    )
                    win.x = position.x
                    win.y = position.y
                    true
                }
                else -> true
            }
        }
        win.addView(bar)
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(14), dp(12), dp(14), dp(14))
        }
        if (scrollContent) {
            val scroll = ScrollView(this).apply { addView(content) }
            win.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        } else {
            win.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        }

        // Touch-friendly resize grip, similar to desktop window managers.
        // The handle is separate from app content so it does not steal normal gestures.
        val resizeGrip = TextView(this).apply {
            text = "◢"
            textSize = 17f
            gravity = Gravity.CENTER
            setTextColor(if (dark) Color.rgb(180, 205, 240) else Color.rgb(65, 90, 125))
            contentDescription = "Resize $title window"
            isFocusable = true
            isClickable = true
            setOnTouchListener { _, event ->
                when (event.actionMasked) {
                    MotionEvent.ACTION_DOWN -> {
                        win.tag = floatArrayOf(event.rawX, event.rawY, win.width.toFloat(), win.height.toFloat())
                        true
                    }
                    MotionEvent.ACTION_MOVE -> {
                        val start = win.tag as? FloatArray ?: return@setOnTouchListener true
                        val maxWidth = max(dp(240), root.width - win.left - dp(8))
                        val maxHeight = max(dp(180), root.height - win.top - dp(70))
                        val width = (start[2] + event.rawX - start[0]).toInt()
                            .coerceIn(dp(240), maxWidth)
                        val height = (start[3] + event.rawY - start[1]).toInt()
                            .coerceIn(dp(180), maxHeight)
                        win.layoutParams = (win.layoutParams as FrameLayout.LayoutParams).apply {
                            this.width = width
                            this.height = height
                        }
                        true
                    }
                    MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                        win.tag = null
                        persistWindowGeometry()
                        true
                    }
                    else -> true
                }
            }
        }
        win.addView(resizeGrip, LinearLayout.LayoutParams(dp(30), dp(24)).apply {
            gravity = Gravity.END
            rightMargin = dp(6)
        })

        // Restore a window's last size and position after Activity/process recreation.
        // Coordinates are clamped again so rotation or a different screen size cannot strand it.
        val stateKey = windowPreferenceKey(title)
        val restoredWidth = prefs.getInt("window_${stateKey}_width", windowWidth)
            .coerceIn(dp(240), max(dp(240), (metrics.widthPixels * 0.96f).toInt()))
        val restoredHeight = prefs.getInt("window_${stateKey}_height", windowHeight)
            .coerceIn(dp(180), max(dp(180), (metrics.heightPixels * 0.88f).toInt()))
        val lp = FrameLayout.LayoutParams(restoredWidth, restoredHeight, Gravity.CENTER).apply { topMargin = dp(10) }
        windowLayer.addView(win, lp)
        win.post {
            val maxX = max(0f, root.width - win.width.toFloat())
            val maxY = max(dp(24).toFloat(), root.height - win.height - dp(70).toFloat())
            win.x = prefs.getFloat("window_${stateKey}_x", win.x).coerceIn(0f, maxX)
            win.y = prefs.getFloat("window_${stateKey}_y", win.y).coerceIn(dp(24).toFloat(), maxY)
        }
        win.bringToFront()
        val taskButton = TextView(this).apply {
            text = appGlyph(title)
            textSize = 18f
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            contentDescription = "$title taskbar window"
            background = shape(Color.argb(80, 255, 255, 255), 11)
            setOnClickListener {
                val entry = openWindows[win] ?: return@setOnClickListener
                if (entry.minimized) restoreWindow(win)
                else if (windowLayer.indexOfChild(win) == windowLayer.childCount - 1) minimizeWindow(win, title)
                else { win.bringToFront(); refreshTaskbarStates(win) }
            }
        }
        taskbarApps.addView(taskButton, LinearLayout.LayoutParams(dp(42), dp(40)).apply {
            leftMargin = dp(3); rightMargin = dp(3)
        })
        openWindows[win] = WindowEntry(win, title, taskButton)
        animateView(win, 180L)
        refreshTaskbarStates(win)
        return content
    }

    // Minimize keeps the actual window and its WebView/content alive.
    private fun minimizeWindow(win: View, title: String) {
        val entry = openWindows[win] ?: return
        entry.savedLayout = FrameLayout.LayoutParams(win.layoutParams as FrameLayout.LayoutParams)
        entry.savedX = win.x
        entry.savedY = win.y
        entry.minimized = true
        val remove = { windowLayer.removeView(win); refreshTaskbarStates() }
        if (reduceMotion) remove()
        else win.animate().alpha(0f).scaleX(0.94f).scaleY(0.94f).setDuration(130L)
            .withEndAction { remove() }.start()
    }

    private fun addAction(parent: LinearLayout, title: String, action: () -> Unit) {
        val b = TextView(this).apply {
            text = title; textSize = 14f; setTextColor(textColor())
            setPadding(dp(12), dp(13), dp(12), dp(13)); background = shape(surface(), 13)
            setOnClickListener { action() }
        }
        parent.addView(b, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(8) })
    }

    private fun showStoreWindow() {
        val c = makeWindow("Bek Store • Official app catalogue", 370, 520)
        c.addView(text("Discover Android apps", 21f, textColor(), true))
        c.addView(text("Choose an app to view its official Google Play listing. Installation is handled by Google Play.", 12f, muted()))
        val apps = listOf(
            Triple("Google Chrome", "Fast web browser", "com.android.chrome"),
            Triple("YouTube", "Videos and creator channels", "com.google.android.youtube"),
            Triple("Google", "Google Search app", "com.google.android.googlequicksearchbox"),
            Triple("VLC", "Open-source media player", "org.videolan.vlc")
        )
        apps.forEach { (name, description, packageName) ->
            c.addView(text(name, 16f, textColor(), true))
            c.addView(text(description, 11f, muted()))
            addAction(c, "View $name on Google Play") { openPlayStoreListing(packageName) }
        }
        addAction(c, "Browse Google Play Store inside Bekroid") {
            showBrowserWindow("https://play.google.com/store")
        }
        c.addView(text("Only install apps from sources you trust. Bekroid does not silently install APK files.", 11f, muted()))
    }

    private fun openPlayStoreListing(packageName: String) {
        // Use the official Google Play app for the secure install flow.
        // If Play Store is unavailable, fall back to its web listing inside Bekroid.
        val marketIntent = Intent(Intent.ACTION_VIEW,
            Uri.parse("market://details?id=" + Uri.encode(packageName)))
        try {
            if (marketIntent.resolveActivity(packageManager) != null) {
                startActivity(marketIntent)
            } else {
                showBrowserWindow("https://play.google.com/store/apps/details?id=" + Uri.encode(packageName))
            }
        } catch (_: Exception) {
            showBrowserWindow("https://play.google.com/store/apps/details?id=" + Uri.encode(packageName))
        }
    }

    @Suppress("DEPRECATION")
    private fun showAppsWindow() {
        val c = makeWindow("Bekroid • App Library", 360, 560)
        c.addView(text("Your Bekroid applications", 21f, textColor(), true))
        listOf("Bek Files" to "files", "Bek Browser" to "browser", "Bek Notes" to "notes",
            "Calculator" to "calculator", "Downloads" to "downloads", "Bek Store" to "store",
            "Google" to "google", "YouTube" to "youtube", "Chrome" to "chrome", "Play Store" to "playstore",
            "Settings" to "settings", "Storage" to "storage", "Bek VM" to "vm").forEach { (name, id) ->
            addAction(c, "▣   $name") { launch(id) }
        }

        c.addView(text("Installed Android apps", 17f, textColor(), true).apply {
            setPadding(0, dp(12), 0, dp(3))
        })
        c.addView(text(
            "Search apps installed on this device. Android opens ordinary apps separately; it cannot embed every app inside Bekroid windows.",
            11f, muted()
        ))
        val search = SearchView(this).apply {
            queryHint = "Search installed apps"
            isIconified = false
            isSubmitButtonEnabled = false
            setBackgroundColor(surface())
        }
        c.addView(search, LinearLayout.LayoutParams(-1, dp(48)).apply {
            topMargin = dp(7)
            bottomMargin = dp(7)
        })

        val bekroidPackages = setOf(
            packageName, "com.android.chrome", "com.google.android.youtube",
            "com.google.android.googlequicksearchbox", "com.android.vending"
        )
        val launcherIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val installedApps = try {
            packageManager.queryIntentActivities(launcherIntent, 0)
                .distinctBy { it.activityInfo.packageName }
                .filter { it.activityInfo.packageName !in bekroidPackages }
                .sortedBy { it.loadLabel(packageManager).toString().lowercase(Locale.ROOT) }
        } catch (_: Exception) {
            emptyList()
        }

        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        c.addView(results, LinearLayout.LayoutParams(-1, -2))
        fun renderInstalledApps(query: String) {
            results.removeAllViews()
            val matches = installedApps.filter { app ->
                val appName = try { app.loadLabel(packageManager).toString() } catch (_: Exception) {
                    app.activityInfo.packageName
                }
                appName.contains(query.trim(), ignoreCase = true) ||
                    app.activityInfo.packageName.contains(query.trim(), ignoreCase = true)
            }
            if (matches.isEmpty()) {
                val message = if (installedApps.isEmpty()) {
                    "No additional launchable apps were found."
                } else {
                    "No installed apps match \"$query\"."
                }
                results.addView(text(message, 12f, muted()))
                return
            }
            matches.forEach { app ->
                val appPackage = app.activityInfo.packageName
                val appName = try { app.loadLabel(packageManager).toString() } catch (_: Exception) {
                    appPackage
                }
                val appRow = LinearLayout(this).apply {
                    orientation = LinearLayout.HORIZONTAL
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(12), dp(9), dp(12), dp(9))
                    background = shape(surface(), 13)
                    isClickable = true
                    isFocusable = true
                }
                val appIcon = ImageView(this).apply {
                    try { setImageDrawable(app.loadIcon(packageManager)) } catch (_: Exception) { }
                    scaleType = ImageView.ScaleType.FIT_CENTER
                }
                appRow.addView(appIcon, LinearLayout.LayoutParams(dp(38), dp(38)))
                val appText = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(12), 0, 0, 0)
                }
                appText.addView(text(appName, 14f, textColor(), true))
                appText.addView(text(appPackage, 10f, muted()))
                appRow.addView(appText, LinearLayout.LayoutParams(0, -2, 1f))
                appRow.setOnClickListener {
                    val appIntent = packageManager.getLaunchIntentForPackage(appPackage)
                    if (appIntent == null) {
                        Toast.makeText(this, "This app does not provide a launch screen", Toast.LENGTH_SHORT).show()
                    } else {
                        try { startActivity(appIntent) }
                        catch (_: Exception) {
                            Toast.makeText(this, "Android could not open $appName", Toast.LENGTH_SHORT).show()
                        }
                    }
                }
                results.addView(appRow, LinearLayout.LayoutParams(-1, -2).apply {
                    bottomMargin = dp(7)
                })
            }
        }
        renderInstalledApps("")
        search.setOnQueryTextListener(object : SearchView.OnQueryTextListener {
            override fun onQueryTextSubmit(query: String?): Boolean {
                renderInstalledApps(query.orEmpty())
                search.clearFocus()
                return true
            }

            override fun onQueryTextChange(newText: String?): Boolean {
                renderInstalledApps(newText.orEmpty())
                return true
            }
        })
    }

    private fun showNotesWindow() {
        val c = makeWindow("Bek Notes", 360, 470)
        c.addView(text("Your notes", 20f, textColor(), true))
        val edit = EditText(this).apply {
            minLines = 10; gravity = Gravity.TOP; textSize = 16f
            setText(prefs.getString("notes", "")); hint = "Write something..."
            setTextColor(textColor()); setHintTextColor(muted()); background = shape(surface(), 12)
            setPadding(dp(10), dp(10), dp(10), dp(10))
        }
        c.addView(edit, LinearLayout.LayoutParams(-1, dp(245)))
        addAction(c, "Save notes on this device") {
            prefs.edit().putString("notes", edit.text.toString()).apply()
            Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show()
        }
        addAction(c, "Clear notes") { edit.setText(""); prefs.edit().remove("notes").apply() }
    }

    private fun showCalculatorWindow() {
        val c = makeWindow("Calculator", 330, 440)
        c.addView(text("Bek Calculator", 20f, textColor(), true))
        val a = EditText(this).apply { hint = "First number"; inputType = 8194 }
        val b = EditText(this).apply { hint = "Second number"; inputType = 8194 }
        c.addView(a); c.addView(b)
        val result = text("Result appears here", 19f, textColor(), true)
        c.addView(result)
        listOf("Add" to "+", "Subtract" to "-", "Multiply" to "*", "Divide" to "/").forEach { (name, op) ->
            addAction(c, name) {
                val x = a.text.toString().toDoubleOrNull(); val y = b.text.toString().toDoubleOrNull()
                result.text = when {
                    x == null || y == null -> "Enter two valid numbers."
                    op == "/" && y == 0.0 -> "Cannot divide by zero."
                    else -> "Result: " + when (op) { "+" -> x+y; "-" -> x-y; "*" -> x*y; else -> x/y }
                }
            }
        }
    }

    private fun showSettingsWindow() {
        val c = makeWindow("Bekroid Settings", 360, 480)
        c.addView(text("Settings", 22f, textColor(), true))
        c.addView(text("Appearance", 12f, muted()))
        val sw = Switch(this).apply {
            text = "Dark mode"; setTextColor(textColor()); isChecked = dark
            setOnCheckedChangeListener { _, checked ->
                dark = checked
                prefs.edit().putBoolean("dark", checked).apply()
                recreate()
            }
        }
        c.addView(sw)
        val motionSwitch = Switch(this).apply {
            text = "Reduce animations"
            setTextColor(textColor())
            isChecked = reduceMotion
            setOnCheckedChangeListener { _, checked ->
                reduceMotion = checked
                prefs.edit().putBoolean("reduce_motion", checked).apply()
                Toast.makeText(this@MainActivity,
                    if (checked) "Reduced animations enabled" else "Full animations enabled",
                    Toast.LENGTH_SHORT).show()
            }
        }
        c.addView(motionSwitch)
        c.addView(text("Android integration", 14f, muted(), true))
        c.addView(text(
            "Android controls device permissions, notifications, display, network and background limits. Bekroid opens the official Android settings screens instead of trying to bypass them.",
            11f, muted()
        ))
        c.addView(text("Network: " + networkName(), 14f, textColor()))
        addAction(c, "Open Wi-Fi settings") { startActivity(Intent(Settings.ACTION_WIFI_SETTINGS)) }
        addAction(c, "Open Android network settings") { startActivity(Intent(Settings.ACTION_WIRELESS_SETTINGS)) }
        addAction(c, "App permissions and storage access") {
            val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                Uri.parse("package:$packageName"))
            startActivity(intent)
        }
        addAction(c, "Notification permissions and channels") {
            val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            }
            startActivity(intent)
        }
        addAction(c, "Display and accessibility settings") {
            startActivity(Intent(Settings.ACTION_DISPLAY_SETTINGS))
        }
        addAction(c, "Device information") {
            val info = "Android " + android.os.Build.VERSION.RELEASE + "\n" +
                android.os.Build.MANUFACTURER + " " + android.os.Build.MODEL
            Toast.makeText(this, info, Toast.LENGTH_LONG).show()
        }
        addAction(c, "Storage information") { showStorageWindow() }
        addAction(c, "About Bekroid") {
            Toast.makeText(this, "Bekroid is a desktop-style Android workspace with an integrated Linux PC mode; it does not replace Android.", Toast.LENGTH_LONG).show()
        }
    }

    private fun showVmWindow() {
        val c = makeWindow("Bek VM • Virtual Computer", 370, 540)
        c.addView(text("Bek VM", 22f, textColor(), true))
        c.addView(text("A virtual computer that can run a separate guest operating system.", 12f, muted()))

        val memoryInfo = android.app.ActivityManager.MemoryInfo()
        (getSystemService(ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(memoryInfo)
        val host64Bit = android.os.Build.SUPPORTED_64_BIT_ABIS.isNotEmpty()
        val hostArm64 = android.os.Build.SUPPORTED_ABIS.any { it == "arm64-v8a" }
        val hostRamGb = memoryInfo.totalMem / (1024.0 * 1024.0 * 1024.0)
        val freeRamGb = memoryInfo.availMem / (1024.0 * 1024.0 * 1024.0)
        val candidateApiSupported = android.os.Build.VERSION.SDK_INT >= 30
        val kvmDevice = File("/dev/kvm")
        val kvmAccessible = kvmDevice.exists() && kvmDevice.canRead() && kvmDevice.canWrite()
        val cpuCores = Runtime.getRuntime().availableProcessors()
        val vmEdition = BuildConfig.HAS_VM_ENGINE && BuildConfig.HAS_BEKROID_PC_OS_GUEST && candidateApiSupported && hostArm64

        c.addView(text("This device", 13f, muted(), true))
        c.addView(text(
            "Android: ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})",
            12f, textColor()
        ))
        c.addView(text(
            "64-bit host ABI: " + if (host64Bit) android.os.Build.SUPPORTED_64_BIT_ABIS.first() else "not detected",
            12f, if (host64Bit) textColor() else Color.rgb(255, 190, 90)
        ))
        c.addView(text("ARM64 VM host: " + if (hostArm64) "supported" else "not supported by this APK", 12f, if (hostArm64) textColor() else Color.rgb(255, 190, 90)))
        c.addView(text("CPU cores: $cpuCores", 12f, muted()))
        c.addView(text("RAM: " + String.format(Locale.getDefault(), "%.1f GB total • %.1f GB free now", hostRamGb, freeRamGb), 12f, muted()))
        c.addView(text(
            "KVM hardware acceleration: " + if (kvmAccessible) "accessible" else "not accessible; software emulation will be used",
            12f, if (kvmAccessible) Color.rgb(110, 220, 160) else Color.rgb(255, 190, 90)
        ))

        c.addView(text("Engine", 13f, muted(), true))
        c.addView(text(
            if (vmEdition) "QEMU engine + Bekroid ARM64 PC OS guest included"
            else "The integrated PC Mode requires the Android 11+ VM edition",
            13f, if (vmEdition) Color.rgb(110, 220, 160) else Color.rgb(255, 190, 90), true
        ))
        c.addView(text(
            if (vmEdition) "PC Mode prepares the included Bekroid PC OS guest in private storage and opens it inside Bekroid. Your writable guest disk is preserved between launches."
            else "PC Mode requires the Android 11+ ARM64 VM edition and its bundled guest image.",
            11f, muted()
        ))

        val name = EditText(this).apply {
            setSingleLine(true)
            hint = "Virtual machine name"
            setText(prefs.getString("vm_name", "Bekroid PC"))
            setTextColor(textColor())
            setHintTextColor(muted())
            background = shape(surface(), 10)
            setPadding(dp(10), dp(8), dp(10), dp(8))
        }
        c.addView(text("Bekroid profile name", 12f, muted()))
        c.addView(name, LinearLayout.LayoutParams(-1, dp(46)).apply { bottomMargin = dp(10) })

        c.addView(text("Suggested settings for the first test", 12f, muted()))
        c.addView(text("Start with 1 virtual CPU and 512 MB guest RAM. Do not assign all your tablet's memory to the guest.", 11f, muted()))
        addAction(c, "Save Bekroid VM profile") {
            prefs.edit()
                .putString("vm_name", name.text.toString().ifBlank { "Bekroid PC" })
                .putInt("vm_cpu", 1)
                .putInt("vm_ram", 512)
                .apply()
            Toast.makeText(this, "Bekroid VM profile saved", Toast.LENGTH_SHORT).show()
        }

        val openVm = TextView(this).apply {
            text = if (vmEdition) "Start Bekroid PC Mode" else "PC Mode is unavailable in this edition"
            gravity = Gravity.CENTER
            setTextColor(Color.WHITE)
            background = shape(if (vmEdition) blue else Color.rgb(90, 100, 115), 12)
            setPadding(dp(10), dp(13), dp(10), dp(13))
            isEnabled = vmEdition
            alpha = if (vmEdition) 1f else 0.65f
            setOnClickListener {
                if (!vmEdition) return@setOnClickListener
                isEnabled = false
                text = "Preparing Bekroid PC OS…"
                Thread {
                    try {
                        val guest = BekroidGuestInstaller.ensureInstalled(applicationContext, prefs.getString("vm_name", "Bekroid PC") ?: "Bekroid PC")
                        runOnUiThread {
                            try {
                                val intent = Intent().setClassName(
                                    packageName,
                                    "com.bekroid.android.vm.BekVmActivity"
                                ).apply {
                                    putExtra("com.bekroid.android.vm.BEKROID_GUEST_MODE", true)
                                    putExtra("com.bekroid.android.vm.GUEST_PROFILE_NAME", prefs.getString("vm_name", "Bekroid PC") ?: "Bekroid PC")
                                    putExtra("com.bekroid.android.vm.GUEST_KERNEL_PATH", guest.kernel.absolutePath)
                                    putExtra("com.bekroid.android.vm.GUEST_DISK_PATH", guest.rootDisk.absolutePath)
                                    putExtra("com.bekroid.android.vm.GUEST_SOURCE_COMMIT", guest.sourceCommit)
                                }
                                startActivity(intent)
                            } catch (error: Exception) {
                                Toast.makeText(this@MainActivity, "Bek PC Mode could not open: ${error.message}", Toast.LENGTH_LONG).show()
                            } finally {
                                isEnabled = true
                                text = "Start Bekroid PC Mode"
                            }
                        }
                    } catch (error: Exception) {
                        runOnUiThread {
                            isEnabled = true
                            text = "Start Bekroid PC Mode"
                            Toast.makeText(
                                this@MainActivity,
                                "Bekroid could not prepare PC Mode: ${error.message}",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    }
                }.start()
            }
        }
        c.addView(openVm, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })

        c.addView(text(
            "PC Mode runs the actual ARM64 Bekroid Linux guest inside the VM; it does not replace Android. The first launch copies the guest image and creates a persistent writable disk. Software emulation may be slow without KVM.",
            10f, muted()
        ))
        c.addView(text(
            "Safety: VM disks stay in Bekroid's private storage by default. Never select Android system partitions or real device disks.",
            10f, muted()
        ))
    }

    private fun showStorageWindow() {
        val c = makeWindow("Device Storage", 330, 300)
        val stat = StatFs(Environment.getDataDirectory().path)
        val total = stat.totalBytes; val free = stat.availableBytes
        val used = (total - free).coerceAtLeast(0)
        c.addView(text("Storage available", 20f, textColor(), true))
        c.addView(text(formatBytes(free), 28f, blue, true))
        c.addView(text("Used: " + formatBytes(used), 14f, textColor()))
        c.addView(text("Total: " + formatBytes(total), 14f, textColor()))
        val progress = ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
            max = 100; progress = if (total > 0) (used * 100 / total).toInt() else 0
        }
        c.addView(progress, LinearLayout.LayoutParams(-1, dp(12)))
        addAction(c, "Open Android storage settings") { openAndroidSettings() }
    }

    private fun showFilesWindow() {
        val c = makeWindow("Bek Files", 380, 540)
        val saved = prefs.getString("files_tree_uri", null)
        if (fileTreeUri == null && !saved.isNullOrBlank()) {
            fileTreeUri = Uri.parse(saved)
        }
        val treeUri = fileTreeUri
        if (treeUri == null) {
            c.addView(text("Bek Files", 22f, textColor(), true))
            c.addView(text("Choose a folder that Bekroid can manage. Android will ask you to grant access.", 13f, muted()))
            addAction(c, "Choose folder") { folderPicker.launch(null) }
            addAction(c, "Open one file") { chooseFile() }
            return
        }
        val rootDoc = DocumentFile.fromTreeUri(this, treeUri)
        if (rootDoc == null || !rootDoc.canRead()) {
            c.addView(text("Folder access is unavailable. Choose the folder again.", 13f, muted()))
            addAction(c, "Choose folder again") { folderPicker.launch(null) }
            return
        }
        val stack = mutableListOf<DocumentFile>()
        fun showFolder(folder: DocumentFile) {
            c.removeAllViews()
            c.addView(text("Bek Files", 22f, textColor(), true))
            c.addView(text(folder.name ?: "Files", 12f, muted()))
            val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
            val change = TextView(this).apply {
                text = "Change folder"; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = shape(blue, 10); setPadding(dp(10), dp(9), dp(10), dp(9))
                setOnClickListener { folderPicker.launch(null) }
            }
            controls.addView(change)
            val newFolder = TextView(this).apply {
                text = "＋ Folder"; setTextColor(textColor()); gravity = Gravity.CENTER
                background = shape(surface(), 10); setPadding(dp(10), dp(9), dp(10), dp(9))
                isEnabled = folder.canWrite()
                alpha = if (isEnabled) 1f else 0.5f
                setOnClickListener {
                    val input = EditText(this@MainActivity).apply {
                        hint = "Folder name"
                        setSingleLine(true)
                    }
                    androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("Create folder")
                        .setView(input)
                        .setNegativeButton("Cancel", null)
                        .setPositiveButton("Create") { _, _ ->
                            val folderName = input.text.toString().trim()
                            if (folderName.isBlank() || folderName.contains("/") || folderName == "." || folderName == "..") {
                                Toast.makeText(this@MainActivity, "Enter a valid folder name", Toast.LENGTH_SHORT).show()
                            } else if (folder.createDirectory(folderName) != null) {
                                showFolder(folder)
                            } else {
                                Toast.makeText(this@MainActivity, "Could not create folder here", Toast.LENGTH_SHORT).show()
                            }
                        }.show()
                }
            }
            controls.addView(newFolder, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(6) })
            if (stack.isNotEmpty()) {
                val up = TextView(this).apply {
                    text = "  ↑ Up"; setTextColor(textColor()); gravity = Gravity.CENTER
                    background = shape(surface(), 10); setPadding(dp(12), dp(9), dp(12), dp(9))
                    setOnClickListener { stack.removeAt(stack.lastIndex); showFolder(stack.lastOrNull() ?: rootDoc) }
                }
                controls.addView(up)
            }
            c.addView(controls)
            val entries = try { folder.listFiles().sortedWith(compareBy<DocumentFile> { if (it.isDirectory) 0 else 1 }.thenBy { it.name?.lowercase(Locale.getDefault()) ?: "" }) }
                catch (_: Exception) { emptyList() }
            if (entries.isEmpty()) c.addView(text("This folder is empty, or Android could not read its contents.", 13f, muted()))
            entries.forEach { item ->
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    background = shape(surface(), 10)
                    setPadding(dp(10), dp(8), dp(10), dp(8))
                }
                row.addView(text((if (item.isDirectory) "📁  " else "📄  ") + (item.name ?: "Unnamed item"), 13f, textColor(), true))
                val detail = if (item.isDirectory) "Folder" else formatBytes(item.length())
                row.addView(text(detail, 10f, muted()))
                row.setOnClickListener {
                    if (item.isDirectory) {
                        stack.add(folder)
                        showFolder(item)
                    } else {
                        openDocument(item.uri, item.type)
                    }
                }
                row.setOnLongClickListener {
                    val actions = if (folder.canWrite() && item.canWrite()) arrayOf("Rename", "Delete") else arrayOf("Open")
                    androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle(item.name ?: "File")
                        .setItems(actions) { _, which ->
                            when (actions[which]) {
                                "Rename" -> {
                                    val input = EditText(this@MainActivity).apply {
                                        setSingleLine(true)
                                        setText(item.name ?: "")
                                        selectAll()
                                    }
                                    androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                                        .setTitle("Rename item")
                                        .setView(input)
                                        .setNegativeButton("Cancel", null)
                                        .setPositiveButton("Save") { _, _ ->
                                            val newName = input.text.toString().trim()
                                            if (newName.isBlank() || newName.contains("/") || newName == "." || newName == "..") {
                                                Toast.makeText(this@MainActivity, "Enter a valid name", Toast.LENGTH_SHORT).show()
                                            } else if (item.renameTo(newName)) {
                                                showFolder(folder)
                                            } else {
                                                Toast.makeText(this@MainActivity, "This storage provider could not rename the item", Toast.LENGTH_SHORT).show()
                                            }
                                        }.show()
                                }
                                "Delete" -> androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                                    .setTitle("Delete item?")
                                    .setMessage("Delete ${item.name ?: "this item"}? This cannot be undone.")
                                    .setNegativeButton("Cancel", null)
                                    .setPositiveButton("Delete") { _, _ ->
                                        if (item.delete()) showFolder(folder)
                                        else Toast.makeText(this@MainActivity, "Could not delete this item. The provider may restrict it or the folder may not be empty.", Toast.LENGTH_LONG).show()
                                    }.show()
                            }
                        }.show()
                    true
                }
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(6) })
            }
        }
        showFolder(rootDoc)
    }

    private fun openDocument(uri: Uri, mimeType: String?) {
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, mimeType ?: contentResolver.getType(uri) ?: "*/*")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        try {
            startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(this, "No installed app can open this file", Toast.LENGTH_SHORT).show()
        }
    }

    private fun chooseFile() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply { addCategory(Intent.CATEGORY_OPENABLE); type = "*/*" }
        picker.launch(intent)
    }

    private fun openFileDetails(uri: Uri) {
        val c = makeWindow("Bek Files • Selected file", 350, 300)
        var name = uri.lastPathSegment ?: "Selected file"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val col = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && col >= 0) name = cursor.getString(col) ?: name
        }
        c.addView(text("Selected file", 13f, muted()))
        c.addView(text(name, 20f, textColor(), true))
        c.addView(text("Android manages access to this selected document.", 12f, muted()))
        addAction(c, "Choose another file") { chooseFile() }
        addAction(c, "Open with another app") {
            val i = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, contentResolver.getType(uri) ?: "*/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            try { startActivity(i) } catch (_: Exception) { Toast.makeText(this, "No compatible app found", Toast.LENGTH_SHORT).show() }
        }
    }

    // Bek Browser is rendered inside a Bekroid window; web pages stay inside the app.
    private fun showBrowserWindow(startUrl: String = "https://www.google.com") {
        val c = makeWindow("Bek Browser", 390, 560, false)
        val address = EditText(this).apply {
            setSingleLine(true)
            textSize = 13f
            hint = "Search or enter website"
            setText(startUrl)
            setPadding(dp(10), dp(8), dp(10), dp(8))
            setTextColor(textColor())
            setHintTextColor(muted())
            background = shape(surface(), 12)
            imeOptions = android.view.inputmethod.EditorInfo.IME_ACTION_GO
        }
        val web = WebView(this).apply {
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.loadsImagesAutomatically = true
            settings.javaScriptCanOpenWindowsAutomatically = false
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            settings.mixedContentMode = android.webkit.WebSettings.MIXED_CONTENT_NEVER_ALLOW
            webViewClient = object : WebViewClient() {
                override fun onPageFinished(view: WebView?, url: String?) {
                    if (!url.isNullOrBlank()) address.setText(url)
                }
            }
            webChromeClient = WebChromeClient()
            // A long-press on a downloadable link/image exposes an explicit contextual action.
            setOnLongClickListener {
                val hit = hitTestResult
                val targetUrl = when (hit.type) {
                    WebView.HitTestResult.SRC_ANCHOR_TYPE,
                    WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE,
                    WebView.HitTestResult.IMAGE_TYPE -> hit.extra
                    else -> null
                }
                val parsed = try { targetUrl?.let { Uri.parse(it) } } catch (_: Exception) { null }
                if (parsed != null && (parsed.scheme == "http" || parsed.scheme == "https") &&
                    parsed.host?.isNotBlank() == true && parsed.userInfo.isNullOrBlank()) {
                    androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                        .setTitle("Link or image")
                        .setItems(arrayOf("Open link", "Download file")) { _, which ->
                            if (which == 0) loadUrl(parsed.toString())
                            else enqueueDirectDownload(parsed.toString())
                        }
                        .setNegativeButton("Cancel", null)
                        .show()
                    true
                } else {
                    false
                }
            }
            setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                try {
                    val cookie = android.webkit.CookieManager.getInstance().getCookie(url)
                    val headers = mutableMapOf<String, String>()
                    if (!cookie.isNullOrBlank()) headers["Cookie"] = cookie
                    if (!userAgent.isNullOrBlank()) headers["User-Agent"] = userAgent
                    enqueueDirectDownload(url, contentDisposition, mimeType, headers)

                } catch (_: Exception) {
                    Toast.makeText(this@MainActivity, "Could not start this download", Toast.LENGTH_SHORT).show()
                }
            })
        }
        address.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == android.view.inputmethod.EditorInfo.IME_ACTION_GO ||
                actionId == android.view.inputmethod.EditorInfo.IME_ACTION_DONE) {
                web.loadUrl(normalizeAddress(address.text.toString()))
                true
            } else false
        }
        val controls = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL }
        val go = TextView(this).apply {
            text = "GO"; gravity = Gravity.CENTER; setTextColor(Color.WHITE)
            background = shape(blue, 10); setPadding(dp(13), dp(11), dp(13), dp(11))
            setOnClickListener { web.loadUrl(normalizeAddress(address.text.toString())) }
        }
        controls.addView(address, LinearLayout.LayoutParams(0, dp(44), 1f))
        controls.addView(go, LinearLayout.LayoutParams(-2, dp(44)).apply { leftMargin = dp(6) })
        c.addView(controls)
        val nav = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        fun navButton(label: String, action: () -> Unit) {
            val b = TextView(this).apply {
                text = label; gravity = Gravity.CENTER; setTextColor(textColor())
                background = shape(surface(), 9); setPadding(dp(12), dp(8), dp(12), dp(8))
                setOnClickListener { action() }
            }
            nav.addView(b, LinearLayout.LayoutParams(0, dp(38), 1f).apply { setMargins(dp(2), dp(5), dp(2), dp(5)) })
        }
        navButton("‹") { if (web.canGoBack()) web.goBack() }
        navButton("›") { if (web.canGoForward()) web.goForward() }
        navButton("↻") { web.reload() }
        navButton("Home") { web.loadUrl("https://www.google.com"); address.setText("https://www.google.com") }
        navButton("Downloads") { showDownloadsWindow() }
        c.addView(nav)
        c.addView(web, LinearLayout.LayoutParams(-1, 0, 1f))
        web.loadUrl(startUrl)
    }

    private fun normalizeAddress(input: String): String {
        val value = input.trim()
        if (value.isEmpty()) return "https://www.google.com"
        return if (value.contains(" ") || (!value.contains(".") && !value.startsWith("http"))) {
            "https://www.google.com/search?q=" + Uri.encode(value)
        } else if (value.startsWith("http://") || value.startsWith("https://")) value
        else "https://$value"
    }

    private fun showDownloadsWindow() {
        val c = makeWindow("Bek Downloads", 370, 500)
        c.addView(text("Downloads managed by Bekroid", 19f, textColor(), true))
        c.addView(text("Shows Android Download Manager items. Remove deletes the download record and may also remove its downloaded file.", 12f, muted()))
        val directUrl = EditText(this).apply {
            setSingleLine(true)
            hint = "Paste a direct HTTP/HTTPS file link"
            textSize = 13f
            setTextColor(textColor())
            setHintTextColor(muted())
            background = shape(surface(), 10)
            setPadding(dp(10), dp(9), dp(10), dp(9))
            inputType = android.text.InputType.TYPE_CLASS_TEXT or android.text.InputType.TYPE_TEXT_VARIATION_URI
        }
        c.addView(directUrl, LinearLayout.LayoutParams(-1, dp(46)).apply { topMargin = dp(8); bottomMargin = dp(5) })
        addAction(c, "Download direct link") {
            enqueueDirectDownload(directUrl.text.toString())
        }
        val manager = getSystemService(DOWNLOAD_SERVICE) as DownloadManager
        fun refreshWindow() {
            val window = c.parent?.parent as? View
            if (window != null) windowLayer.removeView(window)
            showDownloadsWindow()
        }
        val cursor = manager.query(DownloadManager.Query().setFilterByStatus(
            DownloadManager.STATUS_PENDING or DownloadManager.STATUS_RUNNING or
                DownloadManager.STATUS_PAUSED or DownloadManager.STATUS_SUCCESSFUL or
                DownloadManager.STATUS_FAILED
        ))
        var count = 0
        var activeDownloads = 0
        val liveRows = mutableListOf<Triple<Long, TextView, ProgressBar?>>()
        val knownStatuses = mutableMapOf<Long, Int>()
        cursor?.use {
            val idCol = it.getColumnIndex(DownloadManager.COLUMN_ID)
            val titleCol = it.getColumnIndex(DownloadManager.COLUMN_TITLE)
            val statusCol = it.getColumnIndex(DownloadManager.COLUMN_STATUS)
            val downloadedCol = it.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
            val totalCol = it.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
            while (it.moveToNext()) {
                count++
                val id = if (idCol >= 0) it.getLong(idCol) else -1L
                val title = if (titleCol >= 0) it.getString(titleCol) ?: "Download" else "Download"
                val status = if (statusCol >= 0) it.getInt(statusCol) else -1
                val downloaded = if (downloadedCol >= 0) it.getLong(downloadedCol) else -1L
                val total = if (totalCol >= 0) it.getLong(totalCol) else -1L
                val state = when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                    DownloadManager.STATUS_FAILED -> "Failed"
                    DownloadManager.STATUS_RUNNING -> "Downloading"
                    DownloadManager.STATUS_PAUSED -> "Paused"
                    DownloadManager.STATUS_PENDING -> "Waiting"
                    else -> "Unknown status"
                }
                val row = LinearLayout(this).apply {
                    orientation = LinearLayout.VERTICAL
                    setPadding(dp(9), dp(7), dp(9), dp(7))
                    background = shape(surface(), 12)
                }
                row.addView(text(title, 13f, textColor(), true))
                val progressLabel = if (downloaded >= 0L && total > 0L) {
                    val percent = (downloaded * 100L / total).coerceIn(0L, 100L)
                    "$state • $percent% • ${formatBytes(downloaded)} / ${formatBytes(total)}"
                } else if (downloaded >= 0L && status == DownloadManager.STATUS_RUNNING) {
                    "$state • ${formatBytes(downloaded)} downloaded"
                } else state
                val statusView = text(progressLabel, 11f, muted())
                row.addView(statusView)
                val progressBar = if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING ||
                    status == DownloadManager.STATUS_PAUSED) {
                    ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal).apply {
                        isIndeterminate = total <= 0L
                        if (total > 0L) {
                            max = 100
                            progress = (downloaded * 100L / total).toInt().coerceIn(0, 100)
                        }
                    }.also { bar ->
                        row.addView(bar, LinearLayout.LayoutParams(-1, dp(7)).apply { bottomMargin = dp(7) })
                    }
                } else null
                if (id >= 0L) {
                    knownStatuses[id] = status
                    liveRows.add(Triple(id, statusView, progressBar))
                }
                if (status == DownloadManager.STATUS_RUNNING || status == DownloadManager.STATUS_PENDING) {
                    activeDownloads++
                }
                val actions = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
                if (status == DownloadManager.STATUS_SUCCESSFUL && id >= 0L) {
                    val open = TextView(this).apply {
                        text = if (title.lowercase(Locale.ROOT).endsWith(".apk")) "Install APK" else "Open"
                        gravity = Gravity.CENTER; textSize = 12f
                        setTextColor(Color.WHITE); background = shape(blue, 9)
                        setPadding(dp(15), dp(8), dp(15), dp(8))
                        setOnClickListener {
                            try {
                                val uri = manager.getUriForDownloadedFile(id)
                                if (uri == null) {
                                    Toast.makeText(this@MainActivity, "Downloaded file is unavailable", Toast.LENGTH_SHORT).show()
                                } else {
                                    val isApk = title.lowercase(Locale.ROOT).endsWith(".apk")
                                    val mime = if (isApk) "application/vnd.android.package-archive"
                                        else contentResolver.getType(uri) ?: "*/*"
                                    val intent = Intent(Intent.ACTION_VIEW).apply {
                                        setDataAndType(uri, mime)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    startActivity(intent)
                                    if (isApk) Toast.makeText(this@MainActivity,
                                        "Android will ask you to confirm APK installation. Bekroid cannot install it silently.",
                                        Toast.LENGTH_LONG).show()
                                }
                            } catch (_: Exception) {
                                Toast.makeText(this@MainActivity, "No app can open this file", Toast.LENGTH_SHORT).show()
                            }
                        }
                    }
                    actions.addView(open)
                }
                if (id >= 0L) {
                    val remove = TextView(this).apply {
                        text = "Remove"; gravity = Gravity.CENTER; textSize = 12f
                        setTextColor(textColor()); background = shape(Color.rgb(75, 85, 105), 9)
                        setPadding(dp(12), dp(8), dp(12), dp(8))
                        setOnClickListener {
                            androidx.appcompat.app.AlertDialog.Builder(this@MainActivity)
                                .setTitle("Remove download?")
                                .setMessage("Remove \"$title\" from Bek Downloads? Android may also delete the downloaded file.")
                                .setNegativeButton("Cancel", null)
                                .setPositiveButton("Remove") { _, _ ->
                                    val removed = manager.remove(id)
                                    val message = if (removed > 0) "Download removed" else "Could not remove this download"
                                    Toast.makeText(this@MainActivity, message, Toast.LENGTH_SHORT).show()
                                    refreshWindow()
                                }
                                .show()
                        }
                    }
                    actions.addView(remove, LinearLayout.LayoutParams(-2, -2).apply { leftMargin = dp(8) })
                }
                row.addView(actions)
                c.addView(row, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = dp(7) })
            }
        }
        if (count == 0) c.addView(text("No downloads yet. Start a download in Bek Browser and return here.", 14f, muted()))
        addAction(c, "Refresh downloads") { refreshWindow() }

        // Keep progress current while this window is visible. Stop polling when it is
        // closed or minimized, and rebuild the list when a transfer finishes or fails.
        if (activeDownloads > 0 && liveRows.isNotEmpty()) {
            val liveHandler = Handler(Looper.getMainLooper())
            lateinit var liveUpdater: Runnable
            liveUpdater = object : Runnable {
                override fun run() {
                    val window = c.parent?.parent as? View
                    if (window == null || window.parent !== windowLayer) return
                    val activeIds = liveRows.map { it.first }.toLongArray()
                    if (activeIds.isEmpty()) return
                    val liveCursor = manager.query(DownloadManager.Query().setFilterById(*activeIds))
                    var terminalTransition = false
                    liveCursor?.use { rows ->
                        val idColumn = rows.getColumnIndex(DownloadManager.COLUMN_ID)
                        val statusColumn = rows.getColumnIndex(DownloadManager.COLUMN_STATUS)
                        val downloadedColumn = rows.getColumnIndex(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR)
                        val totalColumn = rows.getColumnIndex(DownloadManager.COLUMN_TOTAL_SIZE_BYTES)
                        while (rows.moveToNext()) {
                            val rowId = if (idColumn >= 0) rows.getLong(idColumn) else -1L
                            val rowStatus = if (statusColumn >= 0) rows.getInt(statusColumn) else -1
                            val downloadedBytes = if (downloadedColumn >= 0) rows.getLong(downloadedColumn) else -1L
                            val totalBytes = if (totalColumn >= 0) rows.getLong(totalColumn) else -1L
                            val oldStatus = knownStatuses[rowId]
                            val stateText = when (rowStatus) {
                                DownloadManager.STATUS_SUCCESSFUL -> "Completed"
                                DownloadManager.STATUS_FAILED -> "Failed"
                                DownloadManager.STATUS_RUNNING -> "Downloading"
                                DownloadManager.STATUS_PAUSED -> "Paused"
                                DownloadManager.STATUS_PENDING -> "Waiting"
                                else -> "Unknown status"
                            }
                            val label = if (downloadedBytes >= 0L && totalBytes > 0L) {
                                val percent = (downloadedBytes * 100L / totalBytes).coerceIn(0L, 100L)
                                "$stateText • $percent% • ${formatBytes(downloadedBytes)} / ${formatBytes(totalBytes)}"
                            } else if (downloadedBytes >= 0L &&
                                (rowStatus == DownloadManager.STATUS_RUNNING || rowStatus == DownloadManager.STATUS_PAUSED)) {
                                "$stateText • ${formatBytes(downloadedBytes)} downloaded"
                            } else stateText
                            liveRows.firstOrNull { it.first == rowId }?.let { (_, labelView, bar) ->
                                labelView.text = label
                                if (bar != null) {
                                    bar.isIndeterminate = totalBytes <= 0L
                                    if (totalBytes > 0L) {
                                        bar.max = 100
                                        val nextProgress = (downloadedBytes * 100L / totalBytes).toInt().coerceIn(0, 100)
                                    if (!reduceMotion && android.os.Build.VERSION.SDK_INT >= 24) bar.setProgress(nextProgress, true)
                                    else bar.progress = nextProgress
                                    }
                                }
                            }
                            if (oldStatus != null && oldStatus != rowStatus &&
                                (rowStatus == DownloadManager.STATUS_SUCCESSFUL || rowStatus == DownloadManager.STATUS_FAILED)) {
                                terminalTransition = true
                            }
                            knownStatuses[rowId] = rowStatus
                        }
                    }
                    if (terminalTransition) {
                        refreshWindow()
                        return
                    }
                    liveHandler.postDelayed(this, 1000L)
                }
            }
            liveHandler.postDelayed(liveUpdater, 1000L)
        }
    }

    // One download path is shared by browser downloads, long-press actions and pasted links.
    // Android DownloadManager supports large files and resumes some interrupted transfers
    // when the remote server supports HTTP range requests.
    private fun enqueueDirectDownload(
        rawUrl: String,
        contentDisposition: String? = null,
        mimeType: String? = null,
        headers: Map<String, String> = emptyMap()
    ) {
        val url = rawUrl.trim()
        val uri = try { Uri.parse(url) } catch (_: Exception) { null }
        if (uri == null || (uri.scheme != "http" && uri.scheme != "https") ||
            uri.host.isNullOrBlank() || !uri.userInfo.isNullOrBlank()) {
            Toast.makeText(this, "This is not a direct HTTP/HTTPS file link. Try a direct file link instead.", Toast.LENGTH_LONG).show()
            return
        }
        try {
            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                .replace(Regex("[\\\\/:*?\\\"<>|]"), "_")
                .take(120).ifBlank { "bekroid-download" }
            val request = DownloadManager.Request(uri)
                .setTitle(fileName)
                .setDescription("Downloading inside Bekroid")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setAllowedOverMetered(true)
                .setAllowedOverRoaming(false)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
            val detectedMime = mimeType?.takeIf { it.isNotBlank() } ?: URLConnection.guessContentTypeFromName(fileName)
            if (!detectedMime.isNullOrBlank()) request.setMimeType(detectedMime)
            headers.forEach { (name, value) ->
                if (name.isNotBlank() && value.isNotBlank() && name.none { it == '\r' || it == '\n' } &&
                    value.none { it == '\r' || it == '\n' }) {
                    request.addRequestHeader(name, value)
                }
            }
            androidx.appcompat.app.AlertDialog.Builder(this)
                .setTitle("Download file?")
                .setMessage("$fileName\n\nSource: ${uri.host}\n\nDownload this file to Bekroid's Downloads folder?")
                .setNegativeButton("Cancel", null)
                .setPositiveButton("Download") { _, _ ->
                    try {
                        (getSystemService(DOWNLOAD_SERVICE) as DownloadManager).enqueue(request)
                        Toast.makeText(this, "Download queued in Bekroid. Open Bek Downloads to track it.", Toast.LENGTH_LONG).show()
                    } catch (_: Exception) {
                        Toast.makeText(this, "Android could not start this download. Check storage and the link.", Toast.LENGTH_LONG).show()
                    }
                }
                .show()
        } catch (_: Exception) {
            Toast.makeText(this, "Android could not start this download. Check storage and the link.", Toast.LENGTH_LONG).show()
        }
    }

    private fun openOfficialAppOrStore(packageName: String, storeUrl: String, webFallback: String) {
        val launchIntent = packageManager.getLaunchIntentForPackage(packageName)
        if (launchIntent != null) {
            try {
                startActivity(launchIntent)
                return
            } catch (_: Exception) {
                // Fall through to the official store listing.
            }
        }
        try {
            startActivity(Intent(Intent.ACTION_VIEW,
                Uri.parse("market://details?id=" + Uri.encode(packageName))))
        } catch (_: Exception) {
            try {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(storeUrl)))
            } catch (_: Exception) {
                showBrowserWindow(webFallback)
            }
        }
    }

    private fun openAndroidSettings() {
        try {
            startActivity(Intent(Settings.ACTION_SETTINGS))
        } catch (_: Exception) {
            Toast.makeText(this, "Android Settings could not be opened", Toast.LENGTH_SHORT).show()
        }
    }

    private fun online(): Boolean {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        return if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = manager.activeNetwork ?: return false
            val capabilities = manager.getNetworkCapabilities(network) ?: return false
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
        } else {
            @Suppress("DEPRECATION")
            manager.activeNetworkInfo?.isConnected == true
        }
    }

    private fun networkName(): String {
        val manager = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        if (!online()) return "Offline"
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            val network = manager.activeNetwork
            val capabilities = network?.let { manager.getNetworkCapabilities(it) }
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true) return "Wi-Fi"
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true) return "Mobile data"
            if (capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true) return "Ethernet"
        }
        return "Connected"
    }

    private fun formatBytes(bytes: Long): String {
        if (bytes < 0L) return "Unknown"
        if (bytes < 1024L) return "$bytes B"
        val units = arrayOf("KB", "MB", "GB", "TB")
        var value = bytes.toDouble()
        var unit = -1
        while (value >= 1024.0 && unit < units.lastIndex) {
            value /= 1024.0
            unit++
        }
        return String.format(Locale.ROOT, "%.1f %s", value, units[unit])
    }
}
