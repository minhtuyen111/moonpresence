package com.example.moonpresence

import android.app.Activity
import android.content.Context
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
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
        init { System.loadLibrary("moonpresence") }
    }

    private external fun nativeConnect(appId: Long)
    private external fun nativeSetPresence(
        name: ByteArray, details: ByteArray, state: ByteArray, image: ByteArray,
        btnLabel: ByteArray, btnUrl: ByteArray, timer: Boolean
    )
    private external fun nativeStop()
    private external fun nativeTick()
    private external fun nativeStatus(): String

    private val handler = Handler(Looper.getMainLooper())
    private var count = 0
    private lateinit var statusView: TextView
    private val prefs by lazy { getSharedPreferences("cfg", Context.MODE_PRIVATE) }

    private val fields = LinkedHashMap<String, EditText>()
    private lateinit var timerSwitch: Switch

    private val ticker = object : Runnable {
        override fun run() {
            nativeTick()
            if (++count % 30 == 0) statusView.text = nativeStatus()
            handler.postDelayed(this, 16)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun addField(root: LinearLayout, key: String, label: String, def: String = "",
                         numeric: Boolean = false) {
        root.addView(TextView(this).apply { text = label; setPadding(0, dp(12), 0, 0) })
        val et = EditText(this).apply {
            setText(prefs.getString(key, def))
            setSingleLine(false)
            if (numeric) inputType = InputType.TYPE_CLASS_NUMBER
        }
        fields[key] = et
        root.addView(et, LinearLayout.LayoutParams(
            ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
    }

    private fun text(key: String) = fields[key]!!.text.toString().trim()
    private fun bytes(key: String) = text(key).toByteArray(Charsets.UTF_8)

    private fun save() {
        val e = prefs.edit()
        fields.forEach { (k, v) -> e.putString(k, v.text.toString().trim()) }
        e.putBoolean("timer", timerSwitch.isChecked)
        e.apply()
    }

    private fun pushPresence() {
        nativeSetPresence(
            bytes("name"), bytes("details"), bytes("state"), bytes("image"),
            bytes("btnLabel"), bytes("btnUrl"), timerSwitch.isChecked
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(40), dp(20), dp(40))
        }
        root.addView(TextView(this).apply { text = "Lê Minh Tuyến"; textSize = 22f })

        addField(root, "appId", "Application ID (từ Discord Developer Portal)", numeric = true)
        addField(root, "name", "Tên hoạt động (dòng đậm trên cùng)", "Lost in the moonlight.")
        addField(root, "details", "Dòng 2", "i cant forget his voice...")
        addField(root, "state", "Dòng 3", "ThaoNguyen")
        addField(root, "image", "Ảnh lớn (key asset hoặc link ảnh https://…)", "moon")
        addField(root, "btnLabel", "Tên nút (để trống = không có nút)", "Trăng và Sao.")
        addField(root, "btnUrl", "Link của nút", "https://example.com")

        timerSwitch = Switch(this).apply {
            text = "Hiện đồng hồ (đếm từ lúc kết nối)"
            isChecked = prefs.getBoolean("timer", true)
            setPadding(0, dp(16), 0, dp(8))
        }
        root.addView(timerSwitch)

        root.addView(Button(this).apply {
            text = "Kết nối Discord"
            setOnClickListener {
                save()
                val id = text("appId").toLongOrNull()
                if (id == null) {
                    Toast.makeText(context, "Nhập Application ID (chỉ số)", Toast.LENGTH_SHORT).show()
                } else {
                    nativeConnect(id)
                    pushPresence()
                }
            }
        })
        root.addView(Button(this).apply {
            text = "Cập nhật presence"
            setOnClickListener { save(); pushPresence() }
        })
        root.addView(Button(this).apply {
            text = "Dừng"
            setOnClickListener { nativeStop() }
        })

        statusView = TextView(this).apply { text = "Chưa kết nối"; setPadding(0, dp(16), 0, 0) }
        root.addView(statusView)

        root.addView(TextView(this).apply {
            setPadding(0, dp(24), 0, 0)
            text = "Cần làm 1 lần trong Developer Portal của app bạn: OAuth2 → bật Public Client " +
                "và thêm Redirect: discord-moonpresence:/authorize/callback"
        })

        setContentView(ScrollView(this).apply { addView(root) })

        DiscordSocialSdkInit.setEngineActivity(this)
        handler.post(ticker)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }
}
