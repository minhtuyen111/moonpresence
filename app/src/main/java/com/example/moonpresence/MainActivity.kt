package com.example.moonpresence

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.InputType
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.CheckBox
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("moonpresence")
        }
    }

    private external fun nativeStart(
        appId: Long,
        gameName: String,
        details: String,
        state: String,
        showTime: Boolean
    )

    private external fun nativeTick()
    private external fun nativeStop()

    private val handler = Handler(Looper.getMainLooper())

    private val ticker = object : Runnable {
        override fun run() {
            nativeTick()
            handler.postDelayed(this, 16)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        DiscordSocialSdkInit.setEngineActivity(this)

        val status = TextView(this).apply {
            text = "Lê Minh Tuyến\nSẵn sàng"
            textSize = 20f
            setPadding(0, 20, 0, 20)
        }

        val appId = EditText(this).apply {
            hint = "Discord App ID"
            setSingleLine(true)
            inputType = InputType.TYPE_CLASS_NUMBER
        }

        val game = EditText(this).apply {
            hint = "Tên game / hoạt động"
            setSingleLine(true)
        }

        val details = EditText(this).apply {
            hint = "Mô tả"
            setSingleLine(true)
        }

        val state = EditText(this).apply {
            hint = "Trạng thái"
            setSingleLine(true)
        }

        val time = CheckBox(this).apply {
            text = "Hiện thời gian chơi"
            isChecked = true
        }

        val start = Button(this).apply {
            text = "START"

            setOnClickListener {
                val id = appId.text.toString().trim().toLongOrNull()
                val name = game.text.toString().trim()

                if (id == null || id <= 0) {
                    status.text = "Lê Minh Tuyến\nApp ID không hợp lệ"
                    return@setOnClickListener
                }

                if (name.isEmpty()) {
                    status.text = "Lê Minh Tuyến\nChưa nhập tên game"
                    return@setOnClickListener
                }

                nativeStart(
                    id,
                    name,
                    details.text.toString().trim(),
                    state.text.toString().trim(),
                    time.isChecked
                )

                status.text = "Lê Minh Tuyến\nĐang kết nối..."
            }
        }

        val stop = Button(this).apply {
            text = "STOP"

            setOnClickListener {
                nativeStop()
                status.text = "Lê Minh Tuyến\nĐã tắt"
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 48, 32, 32)

            addView(status)
            addView(appId)
            addView(game)
            addView(details)
            addView(state)
            addView(time)
            addView(start)
            addView(stop)
        }

        setContentView(layout)
        handler.post(ticker)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        nativeStop()
        super.onDestroy()
    }
}
