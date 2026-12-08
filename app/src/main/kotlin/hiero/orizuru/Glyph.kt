package hiero.orizuru

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.view.View

/** The bar's own small pictures, drawn on a 24 x 24 grid. */
@SuppressLint("ViewConstructor")
class Glyph(c: Context, private val part: Part, private val color: Int) : View(c) {
    private val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { strokeWidth = 2f; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }

    override fun onDraw(canvas: Canvas) {
        canvas.scale(width / 24f, height / 24f)
        p.color = color
        p.style = Paint.Style.FILL
        when (part) {
            Part.DRAWER -> for (x in 0..2) for (y in 0..2) canvas.drawCircle(5f + 7 * x, 5f + 7 * y, 2f, p)
            Part.TORCH -> {
                canvas.drawPath(Path().apply { moveTo(6f, 2f); lineTo(18f, 2f); lineTo(18f, 6f); lineTo(15f, 11f); lineTo(15f, 22f); lineTo(9f, 22f); lineTo(9f, 11f); lineTo(6f, 6f); close() }, p)
            }
            Part.NOTICES -> {
                canvas.drawPath(Path().apply { moveTo(3f, 18f); lineTo(6f, 14f); lineTo(6f, 10f); cubicTo(6f, 1.5f, 18f, 1.5f, 18f, 10f); lineTo(18f, 14f); lineTo(21f, 18f); close() }, p)
                canvas.drawArc(9f, 16.5f, 15f, 22.5f, 0f, 180f, true, p)
            }
            Part.VOLUME -> {
                canvas.drawPath(Path().apply { moveTo(3f, 9f); lineTo(7f, 9f); lineTo(12f, 4f); lineTo(12f, 20f); lineTo(7f, 15f); lineTo(3f, 15f); close() }, p)
                p.style = Paint.Style.STROKE
                canvas.drawArc(10f, 8f, 17f, 16f, -60f, 120f, false, p)
                canvas.drawArc(9f, 4f, 21f, 20f, -55f, 110f, false, p)
            }
            else -> Unit
        }
    }
}
