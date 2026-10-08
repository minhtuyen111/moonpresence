package com.example.moonpresence

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.text.InputType
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        const val REDIRECT = "discord-moonpresence:/authorize/callback"
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusView: TextView
    private val prefs by lazy { getSharedPreferences("cfg", Context.MODE_PRIVATE) }

    private val fields = LinkedHashMap<String, EditText>()
    private lateinit var timerSwitch: Switch

    private val statusPoller = object : Runnable {
        override fun run() {
            statusView.text = Native.nativeStatus()
            handler.postDelayed(this, 500)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addField(root: LinearLayout, key: String, label: String, hint: String,
                         numeric: Boolean = false) {
        root.addView(TextView(this).apply { text = label; setPadding(0, dp(12), 0, 0) })
        val et = EditText(this).apply {
            this.hint = hint
            inputType = if (numeric) InputType.TYPE_CLASS_NUMBER
            else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            if (Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            if (key == "appId") setText(prefs.getString("appId", ""))
        }
        fields[key] = et
        root.addView(et, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun text(key: String) = fields[key]!!.text.toString().trim()
    private fun bytes(key: String) = text(key).toByteArray(Charsets.UTF_8)

    private fun pushPresence() {
        Native.nativeSetPresence(
            bytes("name"), bytes("details"), bytes("state"), bytes("image"),
            bytes("btnLabel"), bytes("btnUrl"), timerSwitch.isChecked
        )
    }

    private fun startKeepAlive() {
        val i = Intent(this, PresenceService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(40))
        }
        root.addView(TextView(this).apply { text = "Lê Minh Tuyến"; textSize = 22f })

        addField(root, "appId", "Application ID", "Dán Application ID từ Developer Portal", numeric = true)
        addField(root, "name", "Tên hoạt động (dòng đậm trên cùng)", "Tên hoạt động")
        addField(root, "details", "Dòng 2", "Dòng 2")
        addField(root, "state", "Dòng 3", "Dòng 3")
        addField(root, "image", "Ảnh lớn", "Key asset hoặc link ảnh https://…")
        addField(root, "btnLabel", "Tên nút", "Để trống = không có nút")
        addField(root, "btnUrl", "Link của nút", "https://…")

        timerSwitch = Switch(this).apply {
            text = "Hiện đồng hồ (đếm từ lúc kết nối)"
            isChecked = true
            setPadding(0, dp(16), 0, dp(8))
        }
        root.addView(timerSwitch)

        root.addView(Button(this).apply {
            text = "Kết nối Discord"
            setOnClickListener {
                val id = text("appId").toLongOrNull()
                if (id == null) {
                    Toast.makeText(context, "Nhập Application ID (chỉ số)", Toast.LENGTH_SHORT).show()
                } else {
                    prefs.edit().putString("appId", id.toString()).apply()
                    startKeepAlive()
                    Native.nativeConnect(id)
                    pushPresence()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Cập nhật presence"
            setOnClickListener { pushPresence() }
        })
        root.addView(Button(this).apply {
            text = "Dừng"
            setOnClickListener {
                Native.nativeStop()
                stopService(Intent(context, PresenceService::class.java))
            }
        })
        root.addView(Button(this).apply {
            text = "Tắt tối ưu pin cho app (giữ presence lâu hơn)"
            setOnClickListener {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        })

        statusView = TextView(this).apply { text = "Chưa kết nối"; setPadding(0, dp(16), 0, 0) }
        root.addView(statusView)

        root.addView(TextView(this).apply {
            setPadding(0, dp(24), 0, 0)
            text = "Developer Portal → OAuth2: bật Public Client, thêm đúng Redirect sau rồi bấm Save Changes:\n$REDIRECT"
        })
        root.addView(Button(this).apply {
            text = "Sao chép Redirect"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                cm.setPrimaryClip(ClipData.newPlainText("redirect", REDIRECT))
                Toast.makeText(context, "Đã sao chép", Toast.LENGTH_SHORT).show()
            }
        })

        setContentView(ScrollView(this).apply { addView(root) })

        DiscordSocialSdkInit.setEngineActivity(this)
    }

    override fun onResume() {
        super.onResume()
        handler.post(statusPoller)
    }

    override fun onPause() {
        handler.removeCallbacks(statusPoller)
        super.onPause()
    }
}
