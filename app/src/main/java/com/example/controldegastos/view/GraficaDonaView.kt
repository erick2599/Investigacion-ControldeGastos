package com.example.controldegastos.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.example.controldegastos.R
import kotlin.math.min

/** Parte de la dona correspondiente a una categoría. */
data class SectorDona(
    val categoria: String,
    val totalCentavos: Long,
    val porcentaje: Double,
    val color: Int
)

/**
 * Gráfica de dona dibujada con Canvas, sin dependencias externas.
 *
 * Los porcentajes son los que calcula [com.example.controldegastos.domain.AnalisisCalculator];
 * esta clase solo los pinta. El texto del centro muestra el total del periodo.
 */
class GraficaDonaView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var sectores: List<SectorDona> = emptyList()
        set(value) {
            field = value
            invalidate()
        }

    var textoCentro: String = ""
        set(value) {
            field = value
            invalidate()
        }

    private val caja = RectF()

    private val fondoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E8ECE9")
        style = Paint.Style.STROKE
    }
    private val arcoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
    }
    private val textoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.texto_principal)
        textAlign = Paint.Align.CENTER
        isFakeBoldText = true
    }
    private val etiquetaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.texto_secundario)
        textAlign = Paint.Align.CENTER
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)

        val izquierda = paddingLeft
        val derecha = width - paddingRight
        val arriba = paddingTop
        val abajo = height - paddingBottom
        val diametro = min(derecha - izquierda, abajo - arriba)
        if (diametro <= 0f) return

        val centroX = (izquierda + derecha) / 2f
        val centroY = (arriba + abajo) / 2f

        // El trazo se dibuja centrado sobre la circunferencia: si el radio
        // llegara hasta el borde, la mitad exterior del grosor se recortaría.
        val grosor = diametro * 0.16f
        val radio = (diametro - grosor) / 2f - dp(2)
        if (radio <= 0f) return

        caja.set(centroX - radio, centroY - radio, centroX + radio, centroY + radio)

        fondoPaint.strokeWidth = grosor
        arcoPaint.strokeWidth = grosor
        canvas.drawArc(caja, 0f, 360f, false, fondoPaint)

        var acumulado = 0.0
        sectores.forEach { sector ->
            if (sector.porcentaje <= 0.0) return@forEach
            val fin = min(100.0, acumulado + sector.porcentaje)
            val inicioGrados = -90f + (acumulado * 3.6).toFloat()
            val barrido = ((fin - acumulado) * 3.6).toFloat()
            arcoPaint.color = sector.color
            canvas.drawArc(caja, inicioGrados, barrido, false, arcoPaint)
            acumulado = fin
        }

        val espacioCentro = (radio - grosor / 2f) * 1.65f
        textoPaint.textSize = dp(16)
        val anchoTexto = textoPaint.measureText(textoCentro)
        if (anchoTexto > espacioCentro && anchoTexto > 0f) {
            textoPaint.textSize *= espacioCentro / anchoTexto
        }
        etiquetaPaint.textSize = dp(11)

        canvas.drawText(textoCentro, centroX, centroY + textoPaint.textSize / 3f, textoPaint)
        canvas.drawText(
            context.getString(R.string.total_del_periodo),
            centroX,
            centroY + dp(22),
            etiquetaPaint
        )
    }

    private fun dp(valor: Number): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            valor.toFloat(),
            resources.displayMetrics
        )
}
