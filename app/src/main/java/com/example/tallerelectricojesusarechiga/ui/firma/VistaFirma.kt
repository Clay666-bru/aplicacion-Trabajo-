package com.example.tallerelectricojesusarechiga.ui.firma

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.util.AttributeSet
import android.view.MotionEvent
import android.view.View
import androidx.core.content.ContextCompat
import com.example.tallerelectricojesusarechiga.R

/** Lienzo donde el cliente firma con el dedo. */
class VistaFirma @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null
) : View(context, attrs) {

    private val trazo = Path()
    private val pincel = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.azul_marca_oscuro)
        style = Paint.Style.STROKE
        strokeWidth = 5f * resources.displayMetrics.density
        strokeCap = Paint.Cap.ROUND
        strokeJoin = Paint.Join.ROUND
    }

    var vacia = true
        private set

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        canvas.drawPath(trazo, pincel)
    }

    @SuppressLint("ClickableViewAccessibility")
    override fun onTouchEvent(event: MotionEvent): Boolean {
        parent?.requestDisallowInterceptTouchEvent(true) // que el scroll no robe el trazo
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> trazo.moveTo(event.x, event.y)
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.historySize) trazo.lineTo(event.getHistoricalX(i), event.getHistoricalY(i))
                trazo.lineTo(event.x, event.y)
                vacia = false
            }
            MotionEvent.ACTION_UP -> parent?.requestDisallowInterceptTouchEvent(false)
        }
        invalidate()
        return true
    }

    fun limpiar() {
        trazo.reset()
        vacia = true
        invalidate()
    }

    /** Firma sobre fondo blanco, lista para guardarse como PNG. */
    fun exportar(): Bitmap {
        val bmp = Bitmap.createBitmap(width.coerceAtLeast(1), height.coerceAtLeast(1), Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.WHITE)
        c.drawPath(trazo, pincel)
        val max = 800
        return if (bmp.width > max) Bitmap.createScaledBitmap(bmp, max, bmp.height * max / bmp.width, true) else bmp
    }
}
