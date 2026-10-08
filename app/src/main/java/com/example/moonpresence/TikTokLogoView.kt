package com.example.moonpresence

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** Biểu tượng nốt nhạc kiểu TikTok, tự vẽ bằng Canvas (không cần file ảnh). */
class TikTokLogoView(context: Context) : View(context) {

    private val flag = Path().apply {
        moveTo(14f, 3.5f)
        cubicTo(14.4f, 6.8f, 16.6f, 8.6f, 19.6f, 8.8f)
    }

    private fun stroke(color: Int) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        style = Paint.Style.STROKE
        strokeWidth = 3f
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    private val cyan = stroke(0xFF25F4EE.toInt())
    private val red = stroke(0xFFFE2C55.toInt())
    private val white = stroke(Color.WHITE)

    override fun onDraw(c: Canvas) {
        val s = minOf(width, height) / 24f
        c.save()
        c.scale(s, s)
        layer(c, cyan, -0.9f, -0.9f)
        layer(c, red, 0.9f, 0.9f)
        layer(c, white, 0f, 0f)
        c.restore()
    }

    private fun layer(c: Canvas, p: Paint, dx: Float, dy: Float) {
        c.save()
        c.translate(dx, dy)
        c.drawCircle(10f, 16f, 3.6f, p)
        c.drawLine(14f, 3.5f, 14f, 16f, p)
        c.drawPath(flag, p)
        c.restore()
    }
}
