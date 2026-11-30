package com.joncetified.travelexplorer

import android.content.Context
import android.graphics.*
import android.view.View

/** Ilustrasi vektor orisinal; bukan foto atau representasi akurat lokasi. */
class ScenicView(context: Context, private val scene: Int = 0) : View(context) {
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        val sea = scene == 0 || scene == 3 || scene == 4
        val sky = if (sea) Color.rgb(198, 225, 218) else Color.rgb(239, 212, 179)
        paint.shader = LinearGradient(0f, 0f, 0f, h, sky, Color.rgb(246, 234, 211), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w, h, paint); paint.shader = null
        paint.color = Color.rgb(255, 246, 215); canvas.drawCircle(w * .78f, h * .24f, h * .13f, paint)
        fun ridge(points: FloatArray, color: Int) {
            val path = Path(); path.moveTo(0f, h)
            for (i in points.indices step 2) path.lineTo(w * points[i], h * points[i + 1])
            path.lineTo(w, h); path.close(); paint.color = color; canvas.drawPath(path, paint)
        }
        ridge(floatArrayOf(0f,.70f,.12f,.43f,.25f,.60f,.43f,.26f,.61f,.66f,.78f,.42f,1f,.65f), Color.rgb(119, 159, 142))
        ridge(floatArrayOf(0f,.85f,.16f,.57f,.31f,.82f,.56f,.50f,.73f,.81f,1f,.62f), Color.rgb(56, 108, 91))
        if (sea) {
            paint.color = Color.rgb(77, 153, 157); canvas.drawRect(0f, h * .79f, w, h, paint)
            paint.color = Color.rgb(194, 226, 213); paint.strokeWidth = 2f
            for (i in 0..4) canvas.drawLine(w * (.05f + i * .19f), h * (.83f + (i % 2) * .06f), w * (.17f + i * .19f), h * (.83f + (i % 2) * .06f), paint)
            ridge(floatArrayOf(0f,.89f,.11f,.72f,.2f,.91f,.29f,1f,1f,1f), Color.rgb(34, 84, 69))
        } else if (scene == 1 || scene == 5) {
            paint.color = Color.rgb(68, 77, 65)
            for (i in 0..3) {
                val cx = w * (.23f + i * .18f); val base = h * .91f
                canvas.drawRect(cx - w * .08f, base - h * .12f, cx + w * .08f, base, paint)
                val path = Path(); path.moveTo(cx - w * .065f, base - h * .12f); path.lineTo(cx, base - h * (.42f + if (i == 1) .12f else 0f)); path.lineTo(cx + w * .065f, base - h * .12f); path.close(); canvas.drawPath(path, paint)
            }
        }
        paint.color = Color.argb(180,255,255,255); paint.textSize = 10 * resources.displayMetrics.scaledDensity
        canvas.drawText("ILUSTRASI LANSKAP", 16 * resources.displayMetrics.density, h - 12 * resources.displayMetrics.density, paint)
    }
}
