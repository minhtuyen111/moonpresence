package com.example.moonpresence

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.TextView
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("moonpresence")
        }
    }

    private external fun nativeStart(appId: Long, gameName: String)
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
            text = "MoonPresence\nSẵn sàng"
            textSize = 18f
            setPadding(0, 20, 0, 20)
        }

        val appIdInput = EditText(this).apply {
            hint = "Discord Application ID"
            singleLine = true
            inputType = android.text.InputType.TYPE_CLASS_NUMBER
        }

        val gameNameInput = EditText(this).apply {
            hint = "Tên game"
            singleLine = true
        }

        val start = Button(this).apply {
            text = "START"

            setOnClickListener {
                val appId = appIdInput.text.toString().trim().toLongOrNull()
                val gameName = gameNameInput.text.toString().trim()

                if (appId == null || appId <= 0) {
                    status.text = "MoonPresence\nApp ID không hợp lệ"
                    return@setOnClickListener
                }

                if (gameName.isEmpty()) {
                    status.text = "MoonPresence\nChưa nhập tên game"
                    return@setOnClickListener
                }

                nativeStart(appId, gameName)
                status.text = "MoonPresence\n$gameName đang kết nối Discord..."
            }
        }

        val stop = Button(this).apply {
            text = "STOP"

            setOnClickListener {
                nativeStop()
                status.text = "MoonPresence\nĐã tắt"
            }
        }

        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(32, 64, 32, 32)

            addView(status)
            addView(appIdInput)
            addView(gameNameInput)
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
