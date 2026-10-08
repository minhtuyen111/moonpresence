package com.example.moonpresence

import android.app.Activity
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.widget.TextView
import com.discord.socialsdk.DiscordSocialSdkInit

class MainActivity : Activity() {

    companion object {
        init { System.loadLibrary("moonpresence") }
    }

    private external fun nativeStart(appId: Long)
    private external fun nativeTick()

    private val handler = Handler(Looper.getMainLooper())
    private val ticker = object : Runnable {
        override fun run() {
            nativeTick()
            handler.postDelayed(this, 16)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(TextView(this).apply {
            text = "Đang kết nối Discord…\nGiữ app này mở để presence hiển thị."
            setPadding(48, 96, 48, 48)
        })
        DiscordSocialSdkInit.setEngineActivity(this)
        nativeStart(BuildConfig.APP_ID)
        handler.post(ticker)
    }

    override fun onDestroy() {
        handler.removeCallbacks(ticker)
        super.onDestroy()
    }
}
