package com.example.controldegastos.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.text.TextPaint
import android.util.AttributeSet
import android.util.TypedValue
import android.view.View
import androidx.core.content.ContextCompat
import com.example.controldegastos.R
import kotlin.math.min

/** Barra horizontal de una categoría. */
data class BarraCategoria(
    val etiqueta: String,
    val totalCentavos: Long,
    val porcentaje: Double,
    val color: Int
)

/**
 * Ranking de categorías con barras horizontales.
 *
 * Las barras horizontales permiten leer nombres largos y comparar importes
 * mejor que una gráfica de pastel cuando hay varias categorías.
 */
class GraficaBarrasView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0
) : View(context, attrs, defStyleAttr) {

    var barras: List<BarraCategoria> = emptyList()
        set(value) {
            field = value
            requestLayout()
            invalidate()
        }

    /** La actividad inyecta el formateo de moneda para no acoplar la vista al dominio. */
    var formatearValor: (Long) -> String = { it.toString() }
        set(value) {
            field = value
            invalidate()
        }

    private val altoFila = dp(52)
    private val radioBarra = dp(6)
    private val rectFondo = RectF()
    private val rectBarra = RectF()

    private val fondoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#EBEEEB")
    }
    private val barraPaint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val etiquetaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.texto_principal)
        textSize = dp(13)
    }
    private val montoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.texto_principal)
        textSize = dp(13)
        isFakeBoldText = true
        textAlign = Paint.Align.RIGHT
    }
    private val porcentajePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = ContextCompat.getColor(context, R.color.texto_secundario)
        textSize = dp(11)
        textAlign = Paint.Align.RIGHT
    }

    override fun onMeasure(widthSpec: Int, heightSpec: Int) {
        val altoDeseado = paddingTop + paddingBottom + (barras.size * altoFila).toInt()
        setMeasuredDimension(
            resolveSize(dp(240).toInt(), widthSpec),
            resolveSize(altoDeseado, heightSpec)
        )
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        if (barras.isEmpty()) return

        val anchoEtiqueta = min(width * 0.34f, dp(120))
        val anchoValores = min(width * 0.25f, dp(110))
        val inicioBarra = paddingLeft + anchoEtiqueta
        val finBarra = width - paddingRight - anchoValores - dp(4)
        val anchoBarra = finBarra - inicioBarra
        if (anchoBarra <= 0f) return

        val maximo = barras.maxOf { it.totalCentavos }.coerceAtLeast(1L)
        val centroBarraY = dp(19)

        barras.forEachIndexed { indice, barra ->
            val filaTop = paddingTop + indice * altoFila
            val barraTop = filaTop + centroBarraY - dp(7)
            val barraBottom = filaTop + centroBarraY + dp(7)

            val ancho = if (barra.totalCentavos > 0L) {
                (barra.totalCentavos.toFloat() / maximo * anchoBarra).coerceAtLeast(dp(2))
            } else {
                0f
            }

            rectFondo.set(inicioBarra, barraTop, inicioBarra + anchoBarra, barraBottom)
            canvas.drawRoundRect(rectFondo, radioBarra, radioBarra, fondoPaint)
            if (ancho > 0f) {
                barraPaint.color = barra.color
                rectBarra.set(inicioBarra, barraTop, inicioBarra + ancho, barraBottom)
                canvas.drawRoundRect(rectBarra, radioBarra, radioBarra, barraPaint)
            }

            canvas.drawText(
                barra.etiqueta,
                paddingLeft.toFloat(),
                filaTop + centroBarraY + etiquetaPaint.textSize / 3f,
                etiquetaPaint
            )

            val derecha = width - paddingRight.toFloat()
            canvas.drawText(
                formatearValor(barra.totalCentavos),
                derecha,
                filaTop + centroBarraY,
                montoPaint
            )
            canvas.drawText(
                context.getString(R.string.porcentaje_formato, barra.porcentaje),
                derecha,
                filaTop + centroBarraY + dp(15),
                porcentajePaint
            )
        }
    }

    private fun dp(valor: Number): Float =
        TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            valor.toFloat(),
            resources.displayMetrics
        )
}
