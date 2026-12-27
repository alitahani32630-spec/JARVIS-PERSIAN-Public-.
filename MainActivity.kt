package com.jarvis.persian

import android.Manifest
import android.app.Activity
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognizerIntent
import android.speech.tts.TextToSpeech
import android.view.Gravity
import android.view.View
import android.widget.*
import android.graphics.Color
import android.graphics.Typeface
import android.content.Context
import java.util.Locale

class MainActivity : Activity(), TextToSpeech.OnInitListener {
    private lateinit var tts: TextToSpeech
    private lateinit var status: TextView
    private lateinit var answer: TextView
    private lateinit var input: EditText
    private lateinit var history: LinearLayout
    private val prefs by lazy { getSharedPreferences("jarvis_data", Context.MODE_PRIVATE) }
    private val cyan = Color.rgb(0, 220, 235)
    private val dark = Color.rgb(7, 14, 25)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = dark
        window.navigationBarColor = dark
        tts = TextToSpeech(this, this)
        buildScreen()
        createNotificationChannel()
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 22)
        }
    }

    private fun buildScreen() {
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(22, 28, 22, 18)
            setBackgroundColor(dark)
        }
        val scroll = ScrollView(this)
        val content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val title = TextView(this).apply {
            text = "J.A.R.V.I.S"
            textSize = 30f
            setTextColor(cyan)
            typeface = Typeface.create("sans-serif", Typeface.BOLD)
            gravity = Gravity.CENTER
        }
        val subtitle = TextView(this).apply {
            text = "دستیار هوشمند فارسی  •  نسخه ۱.۰"
            textSize = 14f; setTextColor(Color.LTGRAY); gravity = Gravity.CENTER
        }
        status = TextView(this).apply {
            text = "● آماده به کار"
            textSize = 14f; setTextColor(cyan); gravity = Gravity.CENTER
            setPadding(0, 18, 0, 16)
        }
        val orb = TextView(this).apply {
            text = "◉"
            textSize = 82f
            setTextColor(cyan)
            gravity = Gravity.CENTER
            setPadding(0, 2, 0, 4)
        }
        answer = TextView(this).apply {
            text = "سلام. من جارویس فارسی هستم. چه کاری برایتان انجام بدهم؟"
            textSize = 17f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            setPadding(12, 14, 12, 18)
        }
        input = EditText(this).apply {
            hint = "دستور خود را بنویسید..."
            textSize = 16f; setTextColor(Color.WHITE); setHintTextColor(Color.GRAY)
            setSingleLine(true)
            setPadding(14, 12, 14, 12)
            setBackgroundColor(Color.rgb(23, 35, 51))
        }
        val send = makeButton("ارسال دستور") { handleCommand(input.text.toString()) }
        val voice = makeButton("🎙 فرمان صوتی") { startVoice() }
        val speak = makeButton("🔊 خواندن پاسخ") { speak(answer.text.toString()) }
        val reminder = makeButton("🔔 آزمایش اعلان") { showNotification() }
        val savedTitle = TextView(this).apply {
            text = "دستورات ذخیره‌شده"
            textSize = 17f; setTextColor(cyan); setPadding(0, 20, 0, 8)
        }
        history = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val saved = prefs.getString("commands", "") ?: ""
        if (saved.isNotBlank()) {
            saved.split("\n").takeLast(8).forEach { addHistory(it) }
        } else {
            addHistory("هنوز دستوری ذخیره نشده است.")
        }
        content.addView(title); content.addView(subtitle); content.addView(status)
        content.addView(orb); content.addView(answer); content.addView(input)
        content.addView(send); content.addView(voice); content.addView(speak)
        content.addView(reminder); content.addView(savedTitle); content.addView(history)
        scroll.addView(content)
        root.addView(scroll, LinearLayout.LayoutParams(-1, 0, 1f))
        setContentView(root)
    }

    private fun makeButton(label: String, action: () -> Unit): Button {
        return Button(this).apply {
            text = label; textSize = 15f; setTextColor(Color.BLACK)
            setBackgroundColor(cyan)
            setOnClickListener { action() }
            val p = LinearLayout.LayoutParams(-1, -2); p.setMargins(0, 7, 0, 4)
            layoutParams = p
        }
    }

    private fun handleCommand(raw: String) {
        val cmd = raw.trim()
        if (cmd.isEmpty()) return
        val normalized = cmd.lowercase(Locale("fa"))
        val response = when {
            normalized.contains("سلام") -> "سلام. در خدمتم."
            normalized.contains("ساعت") -> "برای دیدن ساعت دقیق، ساعت گوشی را بررسی کنید."
            normalized.contains("یادداشت") || normalized.contains("ذخیره کن") -> {
                val old = prefs.getString("notes", "") ?: ""
                prefs.edit().putString("notes", (old + "\n" + cmd).trim()).apply()
                "یادداشت شما در حافظه محلی گوشی ذخیره شد."
            }
            normalized.contains("چه کار") || normalized.contains("قابلیت") -> "می‌توانم فرمان متنی و صوتی بگیرم، پاسخ را با صدا بخوانم و یادداشت‌ها را روی گوشی ذخیره کنم."
            else -> "فرمان دریافت شد: $cmd . برای این فرمان هنوز مهارت اختصاصی تعریف نشده است."
        }
        answer.text = response
        status.text = "● فرمان دریافت شد"
        saveCommand(cmd)
        addHistory("› $cmd")
        input.setText("")
        speak(response)
    }

    private fun saveCommand(cmd: String) {
        val old = prefs.getString("commands", "") ?: ""
        val updated = (old + "\n" + cmd).trim().lines().takeLast(30).joinToString("\n")
        prefs.edit().putString("commands", updated).apply()
    }

    private fun addHistory(text: String) {
        val tv = TextView(this).apply {
            this.text = text; textSize = 13f; setTextColor(Color.LTGRAY)
            setPadding(8, 7, 8, 7)
        }
        history.addView(tv)
    }

    private fun startVoice() {
        try {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "fa-IR")
                putExtra(RecognizerIntent.EXTRA_PROMPT, "با جارویس صحبت کنید")
            }
            startActivityForResult(intent, 100)
        } catch (_: Exception) {
            answer.text = "سرویس تشخیص گفتار روی گوشی در دسترس نیست. ورودی متنی را امتحان کنید."
        }
    }

    @Deprecated("Deprecated in Android API but supported for broad compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 100 && resultCode == RESULT_OK) {
            val words = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            if (!words.isNullOrEmpty()) {
                input.setText(words[0])
                handleCommand(words[0])
            }
        }
    }

    override fun onInit(result: Int) {
        if (result == TextToSpeech.SUCCESS) {
            val resultFa = tts.setLanguage(Locale("fa", "IR"))
            if (resultFa == TextToSpeech.LANG_MISSING_DATA || resultFa == TextToSpeech.LANG_NOT_SUPPORTED) {
                status?.text = "● موتور گفتار فارسی روی گوشی بررسی شود"
            }
        }
    }

    private fun speak(text: String) {
        if (::tts.isInitialized) tts.speak(text, TextToSpeech.QUEUE_FLUSH, null, "jarvis_reply")
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            val channel = NotificationChannel("jarvis_channel", "اعلان‌های جارویس", NotificationManager.IMPORTANCE_DEFAULT)
            getSystemService(NotificationManager::class.java).createNotificationChannel(channel)
        }
    }

    private fun showNotification() {
        if (Build.VERSION.SDK_INT >= 33 && checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            answer.text = "ابتدا اجازه اعلان را از تنظیمات گوشی فعال کنید."
            return
        }
        val manager = getSystemService(NotificationManager::class.java)
        val builder = if (Build.VERSION.SDK_INT >= 26)
            android.app.Notification.Builder(this, "jarvis_channel")
        else android.app.Notification.Builder(this)
        builder.setSmallIcon(android.R.drawable.ic_dialog_info)
            .setContentTitle("JARVIS فارسی")
            .setContentText("اعلان آزمایشی جارویس")
            .setAutoCancel(true)
        manager.notify(1, builder.build())
        answer.text = "اعلان آزمایشی ارسال شد."
    }

    override fun onDestroy() {
        if (::tts.isInitialized) { tts.stop(); tts.shutdown() }
        super.onDestroy()
    }
}
