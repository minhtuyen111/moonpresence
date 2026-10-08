package com.example.moonpresence

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Outline
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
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
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        const val REDIRECT = "discord-moonpresence:/authorize/callback"
        const val TIKTOK_URL = "https://www.tiktok.com/@minhtuyen523"

        private const val BG = 0xFF0F1124.toInt()
        private const val CARD = 0xFF1A1D36.toInt()
        private const val FIELD = 0xFF252A4A.toInt()
        private const val MUTED = 0xFF9AA0C3.toInt()
        private const val ACCENT = 0xFF5865F2.toInt()
        private const val DANGER = 0xFFED4245.toInt()
        private const val NEUTRAL = 0xFF2E3358.toInt()
    }

    private val handler = Handler(Looper.getMainLooper())
    private lateinit var statusView: TextView
    private val prefs by lazy { Store.prefs(this) }

    private val fields = LinkedHashMap<String, EditText>()
    private lateinit var timerSwitch: Switch

    private val statusPoller = object : Runnable {
        override fun run() {
            statusView.text = Native.nativeStatus()
            handler.postDelayed(this, 500)
        }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply {
        setColor(color)
        cornerRadius = dp(radiusDp).toFloat()
    }

    private fun matchWrap(topDp: Int = 0) = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    ).apply { topMargin = dp(topDp) }

    private fun card(root: LinearLayout, topDp: Int = 14): LinearLayout {
        val c = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = rounded(CARD, 20)
            setPadding(dp(18), dp(16), dp(18), dp(18))
        }
        root.addView(c, matchWrap(topDp))
        return c
    }

    private fun caption(parent: LinearLayout, label: String, topDp: Int = 12) {
        parent.addView(TextView(this).apply {
            text = label
            setTextColor(MUTED)
            textSize = 12f
        }, matchWrap(topDp))
    }

    private fun addField(parent: LinearLayout, key: String, label: String, hint: String,
                         numeric: Boolean = false) {
        caption(parent, label)
        val running = prefs.getBoolean("running", false)
        val et = EditText(this).apply {
            this.hint = hint
            setHintTextColor(0xFF6B7199.toInt())
            setTextColor(Color.WHITE)
            textSize = 15f
            background = rounded(FIELD, 12)
            setPadding(dp(14), dp(12), dp(14), dp(12))
            inputType = if (numeric) InputType.TYPE_CLASS_NUMBER
            else InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS or
                InputType.TYPE_TEXT_FLAG_MULTI_LINE
            if (Build.VERSION.SDK_INT >= 26) importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO
            // Chỉ điền lại nội dung khi presence đang chạy, để không ghi đè nhầm
            if (key == "appId") setText(prefs.getString("appId", ""))
            else if (running) setText(prefs.getString("ui_$key", ""))
        }
        fields[key] = et
        parent.addView(et, matchWrap(6))
    }

    private fun styledButton(parent: LinearLayout, label: String, bg: Int, onClick: () -> Unit) {
        parent.addView(Button(this).apply {
            text = label
            isAllCaps = false
            setTextColor(Color.WHITE)
            textSize = 15f
            background = rounded(bg, 14)
            stateListAnimator = null
            setPadding(dp(16), dp(14), dp(16), dp(14))
            setOnClickListener { onClick() }
        }, matchWrap(10))
    }

    private fun text(key: String) = fields[key]!!.text.toString().trim()

    /** "giờ" | "giờ:phút" | "giờ:phút:giây" -> số giây, -1 nếu sai định dạng. */
    private fun parseSeconds(s: String): Long {
        if (s.isBlank()) return 0
        val parts = s.trim().split(":").map { it.trim().toLongOrNull() ?: return -1 }
        if (parts.any { it < 0 }) return -1
        return when (parts.size) {
            1 -> parts[0] * 3600
            2 -> parts[0] * 3600 + parts[1] * 60
            3 -> parts[0] * 3600 + parts[1] * 60 + parts[2]
            else -> -1
        }
    }

    /** Lưu cấu hình và gửi presence. Trả về false nếu dữ liệu không hợp lệ. */
    private fun pushPresence(restartTimer: Boolean): Boolean {
        val playedText = text("played")
        val offset = parseSeconds(playedText)
        if (offset < 0) {
            Toast.makeText(this, "Thời gian đã chơi sai định dạng (vd 140006:20:45)", Toast.LENGTH_LONG).show()
            return false
        }

        var url = text("btnUrl")
        if (url.isNotEmpty() && !url.startsWith("http://") && !url.startsWith("https://")) {
            url = "https://$url"
        }
        var label = text("btnLabel")
        if (url.isNotEmpty() && label.isEmpty()) label = "Mở link"
        label = label.take(32)

        val e = prefs.edit()
        fields.forEach { (k, v) -> e.putString("ui_$k", v.text.toString().trim()) }
        e.putString("name", text("name"))
        e.putString("details", text("details"))
        e.putString("state", text("state"))
        e.putString("btnLabel", label)
        e.putString("btnUrl", url)
        e.putBoolean("timer", timerSwitch.isChecked)

        // Mốc bắt đầu: chỉ tính lại khi kết nối mới hoặc khi bạn đổi ô "Thời gian đã chơi"
        val lastPlayed = prefs.getString("lastPlayed", null)
        if (restartTimer || prefs.getLong("startEpoch", 0L) == 0L || playedText != lastPlayed) {
            e.putLong("startEpoch", System.currentTimeMillis() / 1000 - offset)
            e.putString("lastPlayed", playedText)
        }
        e.apply()

        Store.applyPresence(prefs)
        return true
    }

    private fun startKeepAlive() {
        val i = Intent(this, PresenceService::class.java)
        if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.statusBarColor = BG
        window.navigationBarColor = BG

        if (Build.VERSION.SDK_INT >= 33) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(18), dp(28), dp(18), dp(36))
        }

        // ===== Header =====
        val header = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        header.addView(ImageView(this).apply {
            setImageResource(R.drawable.app_icon)
            scaleType = ImageView.ScaleType.CENTER_CROP
            outlineProvider = object : ViewOutlineProvider() {
                override fun getOutline(view: View, outline: Outline) {
                    outline.setRoundRect(0, 0, view.width, view.height, dp(16).toFloat())
                }
            }
            clipToOutline = true
        }, LinearLayout.LayoutParams(dp(60), dp(60)))
        val titles = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        titles.addView(TextView(this).apply {
            text = "Lê Minh Tuyến"
            setTextColor(Color.WHITE)
            textSize = 22f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        titles.addView(TextView(this).apply {
            text = "Discord Rich Presence"
            setTextColor(MUTED)
            textSize = 13f
        })
        header.addView(titles, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(14) })
        root.addView(header, matchWrap())

        // ===== TikTok (logo = ảnh bạn gửi: res/drawable/tiktok_logo.png) =====
        val tiktok = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = rounded(0xFF000000.toInt(), 20)
            setPadding(dp(16), dp(14), dp(16), dp(14))
            isClickable = true
            setOnClickListener {
                startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(TIKTOK_URL)))
            }
        }
        val tile = FrameLayout(this).apply {
            background = rounded(Color.WHITE, 12)
            setPadding(dp(5), dp(5), dp(5), dp(5))
        }
        tile.addView(ImageView(this).apply {
            setImageResource(R.drawable.tiktok_logo)
            scaleType = ImageView.ScaleType.FIT_CENTER
        }, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        tiktok.addView(tile, LinearLayout.LayoutParams(dp(46), dp(46)))
        val ttText = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        ttText.addView(TextView(this).apply {
            text = "Theo dõi mình trên TikTok"
            setTextColor(Color.WHITE)
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        ttText.addView(TextView(this).apply {
            text = "@minhtuyen523"
            setTextColor(MUTED)
            textSize = 13f
        })
        tiktok.addView(ttText, LinearLayout.LayoutParams(
            0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { leftMargin = dp(14) })
        tiktok.addView(TextView(this).apply {
            text = "›"
            setTextColor(MUTED)
            textSize = 26f
        })
        root.addView(tiktok, matchWrap(18))

        // ===== Form =====
        val form = card(root, 14)
        form.addView(TextView(this).apply {
            text = "Nội dung hiển thị"
            setTextColor(Color.WHITE)
            textSize = 16f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
        })
        addField(form, "appId", "Application ID", "Dán Application ID từ Developer Portal", numeric = true)
        addField(form, "name", "Tên hoạt động (dòng đậm trên cùng)", "Tên hoạt động")
        addField(form, "details", "Dòng 2", "Dòng 2")
        addField(form, "state", "Dòng 3", "Dòng 3")
        addField(form, "played", "Thời gian đã chơi (giờ:phút:giây)", "Ví dụ 140006:20:45 • để trống = bắt đầu từ 0")
        addField(form, "btnLabel", "Tên nút", "Để trống = tự đặt là \"Mở link\"")
        addField(form, "btnUrl", "Link của nút", "https://…")

        timerSwitch = Switch(this).apply {
            text = "Hiện đồng hồ thời gian chơi"
            setTextColor(Color.WHITE)
            isChecked = prefs.getBoolean("timer", true)
        }
        form.addView(timerSwitch, matchWrap(16))

        // ===== Nút điều khiển =====
        val actions = card(root, 14)
        styledButton(actions, "Kết nối Discord", ACCENT) {
            val id = text("appId").toLongOrNull()
            if (id == null) {
                Toast.makeText(this, "Nhập Application ID (chỉ số)", Toast.LENGTH_SHORT).show()
            } else if (pushPresence(restartTimer = true)) {
                prefs.edit().putString("appId", id.toString())
                    .putBoolean("running", true).remove("refresh").apply()
                startKeepAlive()
                Native.nativeConnect(id)
                Store.applyPresence(prefs)
            }
        }
        styledButton(actions, "Cập nhật presence", NEUTRAL) { pushPresence(restartTimer = false) }
        styledButton(actions, "Dừng", DANGER) {
            Native.nativeStop()
            prefs.edit().putBoolean("running", false).remove("refresh").apply()
            stopService(Intent(this, PresenceService::class.java))
        }
        styledButton(actions, "Tắt tối ưu pin (chạy ngầm bền hơn)", NEUTRAL) {
            startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
        }

        // ===== Trạng thái =====
        val status = card(root, 14)
        caption(status, "Trạng thái", 0)
        statusView = TextView(this).apply {
            text = if (prefs.getBoolean("running", false)) "Đang chạy ngầm" else "Chưa kết nối"
            setTextColor(Color.WHITE)
            textSize = 14f
        }
        status.addView(statusView, matchWrap(6))

        // ===== Hướng dẫn redirect =====
        val help = card(root, 14)
        help.addView(TextView(this).apply {
            text = "Cài đặt 1 lần: Developer Portal → OAuth2 → bật Public Client, thêm Redirect bên dưới rồi bấm Lưu thay đổi."
            setTextColor(MUTED)
            textSize = 13f
        })
        help.addView(TextView(this).apply {
            text = REDIRECT
            setTextColor(Color.WHITE)
            textSize = 13f
            background = rounded(FIELD, 10)
            setPadding(dp(12), dp(10), dp(12), dp(10))
            setTextIsSelectable(true)
        }, matchWrap(10))
        styledButton(help, "Sao chép Redirect", NEUTRAL) {
            val cm = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            cm.setPrimaryClip(ClipData.newPlainText("redirect", REDIRECT))
            Toast.makeText(this, "Đã sao chép", Toast.LENGTH_SHORT).show()
        }
        help.addView(TextView(this).apply {
            text = "Lưu ý: Discord thường không hiện nút link trên chính profile của bạn, hãy nhờ người khác xem để kiểm tra."
            setTextColor(MUTED)
            textSize = 12f
        }, matchWrap(12))

        setContentView(ScrollView(this).apply {
            setBackgroundColor(BG)
            isFillViewport = true
            addView(root)
        })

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
