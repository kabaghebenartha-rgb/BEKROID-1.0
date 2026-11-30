package com.bekroid.android

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.OpenableColumns
import android.view.Gravity
import android.view.View
import android.widget.*
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

class MainActivity : AppCompatActivity() {
    private val prefs by lazy { getSharedPreferences("bekroid", MODE_PRIVATE) }
    private lateinit var root: LinearLayout
    private lateinit var content: LinearLayout
    private var dark = true

    private val pickDocument = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val uri: Uri? = result.data?.data
            if (uri != null) showFileResult(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        dark = prefs.getBoolean("dark", true)
        showHome()
    }

    private fun base(title: String) {
        val bg = if (dark) Color.rgb(13, 25, 43) else Color.rgb(239, 245, 252)
        val fg = if (dark) Color.WHITE else Color.rgb(20, 35, 55)
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(20, 22, 20, 16)
            setBackgroundColor(bg)
        }
        val header = TextView(this).apply {
            text = "BEKROID  •  $title"
            textSize = 21f
            setTextColor(fg)
            setPadding(4, 8, 4, 18)
        }
        root.addView(header)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        root.addView(content, LinearLayout.LayoutParams(-1, 0, 1f))
        val nav = LinearLayout(this).apply {
            gravity = Gravity.CENTER
            setPadding(0, 12, 0, 0)
        }
        nav.addView(smallButton("⌂ Home") { showHome() })
        nav.addView(smallButton("Apps") { showApps() })
        nav.addView(smallButton("⚙ Settings") { showSettings() })
        root.addView(nav)
        setContentView(root)
    }

    private fun addText(text: String, size: Float = 16f) {
        val fg = if (dark) Color.WHITE else Color.rgb(20, 35, 55)
        content.addView(TextView(this).apply {
            this.text = text
            textSize = size
            setTextColor(fg)
            setPadding(4, 8, 4, 8)
        })
    }

    private fun smallButton(label: String, action: () -> Unit) = Button(this).apply {
        text = label
        textSize = 12f
        setOnClickListener { action() }
    }

    private fun appButton(label: String, description: String, action: () -> Unit) {
        val button = Button(this).apply {
            text = "$label\n$description"
            textSize = 16f
            isAllCaps = false
            setOnClickListener { action() }
        }
        content.addView(button, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 8 })
    }

    private fun showHome() {
        base("DESKTOP")
        addText("Welcome to Bekroid", 25f)
        addText("Your Android desktop-style workspace.")
        appButton("Bek Files", "Browse documents on this device") { openFiles() }
        appButton("Bek Notes", "Write and save notes") { showNotes() }
        appButton("Calculator", "Basic calculations") { showCalculator() }
        appButton("App Library", "Open Bekroid applications") { showApps() }
        addText("Bekroid Android 0.1 • Preview build", 12f)
    }

    private fun showApps() {
        base("APP LIBRARY")
        appButton("Bek Files", "Android document picker") { openFiles() }
        appButton("Bek Notes", "Local notes") { showNotes() }
        appButton("Calculator", "Four basic operations") { showCalculator() }
        appButton("Settings", "Appearance and device information") { showSettings() }
        appButton("About Bekroid", "Project information") { showAbout() }
    }

    private fun openFiles() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
            addCategory(Intent.CATEGORY_OPENABLE)
            type = "*/*"
        }
        pickDocument.launch(intent)
    }

    private fun showFileResult(uri: Uri) {
        base("BEK FILES")
        var name = uri.lastPathSegment ?: "Selected document"
        contentResolver.query(uri, null, null, null, null)?.use { cursor ->
            val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (cursor.moveToFirst() && index >= 0) name = cursor.getString(index) ?: name
        }
        addText("Selected document:")
        addText(name, 20f)
        addText(uri.toString(), 11f)
        appButton("Choose another file", "Open Android document picker") { openFiles() }
    }

    private fun showNotes() {
        base("BEK NOTES")
        addText("Your notes are saved locally on this device.")
        val editor = EditText(this).apply {
            minLines = 8
            gravity = Gravity.TOP
            setText(prefs.getString("notes", ""))
            hint = "Write your notes here..."
            setTextColor(if (dark) Color.WHITE else Color.BLACK)
        }
        content.addView(editor, LinearLayout.LayoutParams(-1, 0, 1f))
        appButton("Save notes", "Keep your changes") {
            prefs.edit().putString("notes", editor.text.toString()).apply()
            Toast.makeText(this, "Notes saved", Toast.LENGTH_SHORT).show()
        }
        appButton("Clear notes", "Remove saved note text") {
            editor.setText("")
            prefs.edit().remove("notes").apply()
            Toast.makeText(this, "Notes cleared", Toast.LENGTH_SHORT).show()
        }
    }

    private fun showCalculator() {
        base("CALCULATOR")
        val first = EditText(this).apply { hint = "First number"; inputType = 8194 }
        val second = EditText(this).apply { hint = "Second number"; inputType = 8194 }
        val result = TextView(this).apply { textSize = 22f; setTextColor(if (dark) Color.WHITE else Color.BLACK) }
        content.addView(first)
        content.addView(second)
        content.addView(result)
        val operations = listOf("Add" to "+", "Subtract" to "-", "Multiply" to "×", "Divide" to "÷")
        operations.forEach { (label, op) ->
            appButton(label, "Calculate $op") {
                val a = first.text.toString().toDoubleOrNull()
                val b = second.text.toString().toDoubleOrNull()
                if (a == null || b == null) {
                    result.text = "Enter two valid numbers."
                } else if (op == "÷" && b == 0.0) {
                    result.text = "Cannot divide by zero."
                } else {
                    val answer = when (op) {
                        "+" -> a + b
                        "-" -> a - b
                        "×" -> a * b
                        else -> a / b
                    }
                    result.text = "Result: $answer"
                }
            }
        }
    }

    private fun showSettings() {
        base("SETTINGS")
        addText("Appearance")
        val toggle = Switch(this).apply {
            text = "Dark mode"
            setTextColor(if (dark) Color.WHITE else Color.BLACK)
            isChecked = dark
            setOnCheckedChangeListener { _, checked ->
                dark = checked
                prefs.edit().putBoolean("dark", checked).apply()
                showSettings()
            }
        }
        content.addView(toggle)
        appButton("Device information", "View Android version and device model") {
            base("DEVICE INFORMATION")
            addText("Android: ${android.os.Build.VERSION.RELEASE}")
            addText("Device: ${android.os.Build.MANUFACTURER} ${android.os.Build.MODEL}")
            addText("App version: 0.1.0")
        }
        appButton("About", "About this project") { showAbout() }
    }

    private fun showAbout() {
        base("ABOUT")
        addText("Bekroid Android 0.1.0", 23f)
        addText("A desktop-style Android application project.")
        addText("It runs inside Android. It is not a replacement operating system.")
    }
}
