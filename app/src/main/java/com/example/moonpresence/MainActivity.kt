package com.example.moonpresence

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.animation.AlphaAnimation
import android.view.animation.ScaleAnimation
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast

class MainActivity : Activity() {

    companion object {
        private const val NOTIFICATION_PERMISSION_REQUEST = 1001

        init {
            System.loadLibrary("moonpresence")
        }
    }

    private external fun nativeStart(
        appId: Long,
        activityName: String,
        details: String,
        state: String,
        imageKey: String
    )

    private external fun nativeTick()

    private external fun nativeStop()

    private val handler = android.os.Handler(mainLooper)

    private var nativeRunning = false

    private val nativeTicker = object : Runnable {
        override fun run() {
            if (!nativeRunning) return

            try {
                nativeTick()
            } catch (_: Throwable) {
            }

            if (nativeRunning) {
                handler.postDelayed(this, 50L)
            }
        }
    }

    private fun startNativePresence(
        appId: Long,
        activityName: String,
        details: String,
        state: String,
        imageKey: String
    ) {
        nativeRunning = false
        handler.removeCallbacks(nativeTicker)

        nativeStart(
            appId,
            activityName,
            details,
            state,
            imageKey
        )

        nativeRunning = true
        handler.post(nativeTicker)
    }

    private fun stopNativePresence() {
        nativeRunning = false
        handler.removeCallbacks(nativeTicker)

        try {
            nativeStop()
        } catch (_: Throwable) {
        }
    }


    private val prefs by lazy {
        getSharedPreferences("moonpresence", MODE_PRIVATE)
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private fun rounded(
        color: Int,
        radius: Int,
        strokeColor: Int? = null
    ): GradientDrawable {
        return GradientDrawable().apply {
            setColor(color)
            cornerRadius = dp(radius).toFloat()

            if (strokeColor != null) {
                setStroke(dp(1), strokeColor)
            }
        }
    }

    private fun pressAnimation(view: View) {
        view.startAnimation(
            ScaleAnimation(
                1f,
                0.96f,
                1f,
                0.96f,
                ScaleAnimation.RELATIVE_TO_SELF,
                0.5f,
                ScaleAnimation.RELATIVE_TO_SELF,
                0.5f
            ).apply {
                duration = 90
                repeatCount = 1
                repeatMode = ScaleAnimation.REVERSE
            }
        )
    }

    private fun statusAnimation(view: View) {
        view.startAnimation(
            AlphaAnimation(0.3f, 1f).apply {
                duration = 350
                repeatCount = 1
                repeatMode = AlphaAnimation.REVERSE
            }
        )
    }

    private fun createField(
        hint: String,
        value: String
    ): EditText {
        return EditText(this).apply {
            setHint(hint)
            setText(value)
            setTextColor(Color.WHITE)
            setHintTextColor(Color.rgb(105, 105, 118))
            textSize = 15f
            isSingleLine = true

            setPadding(
                dp(18),
                0,
                dp(18),
                0
            )

            background = rounded(
                Color.rgb(24, 24, 32),
                18,
                Color.rgb(45, 45, 56)
            )
        }
    }

    private fun saveSettings(
        appId: String,
        imageKey: String,
        activityName: String,
        details: String,
        state: String
    ) {
        prefs.edit()
            .putString("app_id", appId)
            .putString("image_key", imageKey)
            .putString("activity_name", activityName)
            .putString("details", details)
            .putString("state", state)
            .apply()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(
                arrayOf(
                    Manifest.permission.POST_NOTIFICATIONS
                ),
                NOTIFICATION_PERMISSION_REQUEST
            )
        }

        window.statusBarColor = Color.rgb(9, 9, 13)
        window.navigationBarColor = Color.rgb(9, 9, 13)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundColor(
                Color.rgb(9, 9, 13)
            )
        }

        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(22),
                dp(28),
                dp(22),
                dp(22)
            )
        }

        val title = TextView(this).apply {
            text = "leminhtuyen"
            textSize = 30f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }

        val subtitle = TextView(this).apply {
            text = "Discord Rich Presence"
            textSize = 14f
            setTextColor(
                Color.rgb(145, 145, 158)
            )
            gravity = Gravity.CENTER

            setPadding(
                0,
                dp(4),
                0,
                dp(22)
            )
        }

        content.addView(title)
        content.addView(subtitle)

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL

            setPadding(
                dp(16),
                dp(18),
                dp(16),
                dp(18)
            )

            background = rounded(
                Color.rgb(17, 17, 23),
                24,
                Color.rgb(36, 36, 47)
            )
        }

        fun addField(
            labelText: String,
            edit: EditText
        ) {
            val label = TextView(this).apply {
                text = labelText
                textSize = 11f
                setTextColor(
                    Color.rgb(125, 125, 140)
                )
                typeface = Typeface.DEFAULT_BOLD

                setPadding(
                    0,
                    dp(4),
                    0,
                    dp(7)
                )
            }

            card.addView(label)

            card.addView(
                edit,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(52)
                ).apply {
                    bottomMargin = dp(14)
                }
            )
        }

        val appId = createField(
            "Discord Application ID",
            prefs.getString(
                "app_id",
                ""
            ) ?: ""
        )

        val imageKey = createField(
            "Large Image Key",
            prefs.getString(
                "image_key",
                ""
            ) ?: ""
        )

        val activityName = createField(
            "Activity Name",
            prefs.getString(
                "activity_name",
                ""
            ) ?: ""
        )

        val details = createField(
            "Details",
            prefs.getString(
                "details",
                ""
            ) ?: ""
        )

        val state = createField(
            "State",
            prefs.getString(
                "state",
                ""
            ) ?: ""
        )

        addField(
            "DISCORD APPLICATION ID",
            appId
        )

        addField(
            "LARGE IMAGE KEY",
            imageKey
        )

        addField(
            "ACTIVITY NAME",
            activityName
        )

        addField(
            "DETAILS",
            details
        )

        addField(
            "STATE",
            state
        )

        content.addView(card)

        val statusArea = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER

            setPadding(
                0,
                dp(20),
                0,
                dp(20)
            )
        }

        val statusDot = View(this).apply {
            background = rounded(
                Color.rgb(90, 90, 100),
                10
            )
        }

        val status = TextView(this).apply {
            text = "ACTIVITY STOPPED"
            textSize = 11f
            setTextColor(
                Color.rgb(145, 145, 155)
            )
            gravity = Gravity.CENTER
            typeface = Typeface.DEFAULT_BOLD
            letterSpacing = 0.08f

            setPadding(
                0,
                dp(8),
                0,
                0
            )
        }

        statusArea.addView(
            statusDot,
            LinearLayout.LayoutParams(
                dp(8),
                dp(8)
            ).apply {
                gravity = Gravity.CENTER
            }
        )

        statusArea.addView(status)

        content.addView(
            statusArea,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1f
            )
        )

        val startButton = Button(this).apply {
            text = "START ACTIVITY"
            textSize = 13f
            isAllCaps = false
            setTextColor(Color.WHITE)
            typeface = Typeface.DEFAULT_BOLD

            background = rounded(
                Color.rgb(88, 101, 242),
                28
            )

            stateListAnimator = null

            setOnClickListener {
                pressAnimation(this)

                val idText =
                    appId.text.toString().trim()

                if (idText.isEmpty()) {
                    appId.error =
                        "Nhập Discord Application ID"
                    return@setOnClickListener
                }

                val id =
                    idText.toLongOrNull()

                if (id == null || id <= 0L) {
                    appId.error =
                        "Application ID không hợp lệ"
                    return@setOnClickListener
                }

                val name =
                    activityName.text
                        .toString()
                        .trim()

                if (name.isEmpty()) {
                    activityName.error =
                        "Nhập Activity Name"
                    return@setOnClickListener
                }

                val image =
                    imageKey.text
                        .toString()
                        .trim()

                val detailText =
                    details.text
                        .toString()
                        .trim()

                val stateText =
                    state.text
                        .toString()
                        .trim()

                saveSettings(
                    idText,
                    image,
                    name,
                    detailText,
                    stateText
                )

                try {
                    startNativePresence(
                        id,
                        name,
                        detailText,
                        stateText,
                        image
                    )
                } catch (e: Throwable) {
                    Toast.makeText(
                        this@MainActivity,
                        "Native error: ${e.javaClass.simpleName}",
                        Toast.LENGTH_LONG
                    ).show()
                    return@setOnClickListener
                }

                text = "ACTIVITY RUNNING"

                status.text =
                    "ACTIVITY RUNNING"

                status.setTextColor(
                    Color.rgb(
                        120,
                        220,
                        150
                    )
                )

                statusDot.background =
                    rounded(
                        Color.rgb(
                            120,
                            220,
                            150
                        ),
                        10
                    )

                statusAnimation(status)

                Toast.makeText(
                    this@MainActivity,
                    "Discord Activity started",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }

        val stopButton = Button(this).apply {
            text = "STOP"
            textSize = 13f
            isAllCaps = false
            setTextColor(
                Color.rgb(
                    225,
                    225,
                    230
                )
            )
            typeface = Typeface.DEFAULT_BOLD

            background = rounded(
                Color.rgb(27, 27, 36),
                28,
                Color.rgb(48, 48, 60)
            )

            stateListAnimator = null

            setOnClickListener {
                pressAnimation(this)

                stopNativePresence()

                startButton.text =
                    "START ACTIVITY"

                status.text =
                    "ACTIVITY STOPPED"

                status.setTextColor(
                    Color.rgb(
                        145,
                        145,
                        155
                    )
                )

                statusDot.background =
                    rounded(
                        Color.rgb(
                            90,
                            90,
                            100
                        ),
                        10
                    )

                statusAnimation(status)
            }
        }

        content.addView(
            startButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56)
            ).apply {
                bottomMargin = dp(10)
            }
        )

        content.addView(
            stopButton,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                dp(56)
            )
        )

        val footer = TextView(this).apply {
            text = "TEST MODE - runs only while app is open"
            textSize = 10f
            setTextColor(
                Color.rgb(
                    75,
                    75,
                    88
                )
            )
            gravity = Gravity.CENTER

            setPadding(
                0,
                dp(14),
                0,
                0
            )
        }

        content.addView(footer)

        val scroll = ScrollView(this).apply {
            isFillViewport = true
            addView(content)
        }

        root.addView(
            scroll,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.MATCH_PARENT
            )
        )

        setContentView(root)
    }

    override fun onDestroy() {
        stopNativePresence()
        super.onDestroy()
    }


}
