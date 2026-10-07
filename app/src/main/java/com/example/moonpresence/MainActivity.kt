package com.example.moonpresence

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        init {
            System.loadLibrary("moonpresence")
        }
    }

    private external fun nativeStart(appId: Long)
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
            setPadding(48, 48, 48, 48)
        }

        val start = Button(this).apply {
            text = "START ARK"
            setOnClickListener {
                nativeStart(BuildConfig.APP_ID)
                status.text = "MoonPresence\nARK đang hiển thị trên Discord"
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
