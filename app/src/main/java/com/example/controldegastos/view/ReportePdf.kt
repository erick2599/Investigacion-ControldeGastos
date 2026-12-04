package com.example.controldegastos.view

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.core.content.ContextCompat
import com.example.controldegastos.R
import com.example.controldegastos.domain.Balance
import com.example.controldegastos.domain.Dinero
import com.example.controldegastos.domain.Fechas
import com.example.controldegastos.domain.ResumenAnalisis
import com.example.controldegastos.domain.ResumenCategoria
import java.io.File
import kotlin.math.min

/**
 * Genera el informe como PDF usando solo APIs de Android (PdfDocument).
 *
 * El PDF usa los mismos datos y la misma paleta que la pantalla de Informes;
 * las gráficas se dibujan directamente en el lienzo del PDF para que se lean
 * bien, en lugar de escalar capturas de la pantalla.
 */
object ReportePdf {

    private const val ANCHO = 794
    private const val ALTO = 1123
    private const val MARGEN = 48

    fun generar(
        context: Context,
        resumen: ResumenAnalisis,
        colorDe: (String, Boolean) -> Int,
        textoPeriodo: String,
        presupuesto: Balance? = null
    ): File {
        val documento = PdfDocument()
        val pagina = documento.startPage(
            PdfDocument.PageInfo.Builder(ANCHO, ALTO, 1).create()
        )
        val lienzo = pagina.canvas
        lienzo.drawColor(Color.WHITE)

        dibujarEncabezado(lienzo, context, textoPeriodo)
        var y = dibujarIndicadores(lienzo, context, resumen)
        if (presupuesto != null) {
            y = dibujarPresupuesto(lienzo, context, presupuesto, y + 16)
        }
        y = dibujarDona(lienzo, context, resumen, colorDe, y + 24)
        y = dibujarBarras(
            lienzo,
            context,
            context.getString(R.string.gastos_por_categoria),
            resumen.gastosPorCategoria,
            colorDe,
            true,
            y + 16
        )
        dibujarBarras(
            lienzo,
            context,
            context.getString(R.string.ingresos_por_categoria),
            resumen.ingresosPorCategoria,
            colorDe,
            false,
            y + 18
        )

        lienzo.drawText(
            context.getString(R.string.reporte_generado, Fechas.formatear(System.currentTimeMillis())),
            MARGEN.toFloat(),
            ALTO - 40f,
            paint(9f, gris(context))
        )

        documento.finishPage(pagina)

        val directorio = File(context.cacheDir, "reportes").apply { mkdirs() }
        directorio.listFiles()?.forEach { runCatching { it.delete() } }
        val archivo = File(
            directorio,
            "reporte-${resumen.periodo.name.lowercase()}-${System.currentTimeMillis()}.pdf"
        )
        archivo.outputStream().use { documento.writeTo(it) }
        documento.close()
        return archivo
    }

    private fun dibujarEncabezado(lienzo: Canvas, context: Context, textoPeriodo: String) {
        lienzo.drawText(
            context.getString(R.string.app_name),
            MARGEN.toFloat(),
            62f,
            paint(22f, verde(context), bold = true)
        )
        lienzo.drawText(
            context.getString(R.string.reporte_titulo),
            MARGEN.toFloat(),
            88f,
            paint(12f, gris(context))
        )
        lienzo.drawText(
            textoPeriodo,
            (ANCHO - MARGEN).toFloat(),
            62f,
            paint(13f, texto(context), bold = true, align = Paint.Align.RIGHT)
        )
    }

    private fun dibujarIndicadores(
        lienzo: Canvas,
        context: Context,
        resumen: ResumenAnalisis
    ): Int {
        val cajaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F6F4")
        }
        val valores = listOf(
            context.getString(R.string.kpi_ingresos) to Dinero.formatear(resumen.ingresosCentavos),
            context.getString(R.string.kpi_gastos) to Dinero.formatear(resumen.gastosCentavos),
            context.getString(R.string.kpi_balance) to Dinero.formatear(resumen.balanceCentavos),
            context.getString(R.string.kpi_ahorro) to context.getString(
                R.string.porcentaje_formato,
                resumen.porcentajeAhorro
            )
        )
        val colores = listOf(
            verde(context),
            rojo(context),
            if (resumen.balanceCentavos < 0) rojo(context) else texto(context),
            if (resumen.porcentajeAhorro < 0) rojo(context) else verde(context)
        )
        val anchoCaja = (ANCHO - 2 * MARGEN - 3 * 10) / 4f

        valores.forEachIndexed { indice, (etiqueta, valor) ->
            val x = MARGEN + indice * (anchoCaja + 10)
            lienzo.drawRoundRect(
                RectF(x, 108f, x + anchoCaja, 188f),
                10f,
                10f,
                cajaPaint
            )
            lienzo.drawText(etiqueta, x + 12, 132f, paint(10f, gris(context)))

            val valorPaint = paint(15f, colores[indice], bold = true)
            val anchoTexto = valorPaint.measureText(valor)
            if (anchoTexto > anchoCaja - 24 && anchoTexto > 0f) {
                valorPaint.textSize *= (anchoCaja - 24) / anchoTexto
            }
            lienzo.drawText(valor, x + 12, 166f, valorPaint)
        }
        return 188
    }

    private fun dibujarPresupuesto(
        lienzo: Canvas,
        context: Context,
        presupuesto: Balance,
        top: Int
    ): Int {
        lienzo.drawText(
            context.getString(R.string.presupuesto_mes),
            MARGEN.toFloat(),
            top.toFloat(),
            paint(14f, texto(context), bold = true)
        )

        if (presupuesto.sinPresupuesto) {
            lienzo.drawText(
                context.getString(R.string.presupuesto_no_definido),
                MARGEN.toFloat(),
                (top + 24).toFloat(),
                paint(10f, gris(context))
            )
            return top + 42
        }

        val colorUso = if (presupuesto.porcentajeUso > 100.0) rojo(context) else verde(context)
        val cajaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F4F6F4")
        }
        lienzo.drawRoundRect(
            RectF(MARGEN.toFloat(), (top + 8).toFloat(), (ANCHO - MARGEN).toFloat(), (top + 78).toFloat()),
            10f,
            10f,
            cajaPaint
        )

        val anchoColumna = (ANCHO - 2 * MARGEN) / 3f
        val valores = listOf(
            context.getString(R.string.presupuesto) to Dinero.formatear(presupuesto.presupuestoCentavos),
            context.getString(R.string.uso) to context.getString(
                R.string.porcentaje_formato,
                presupuesto.porcentajeUso
            ),
            context.getString(R.string.adherencia) to context.getString(
                R.string.porcentaje_formato,
                presupuesto.adherencia
            )
        )

        valores.forEachIndexed { indice, (etiqueta, valor) ->
            val x = MARGEN + indice * anchoColumna + 12
            lienzo.drawText(etiqueta.ifBlank { "-" }, x, (top + 30).toFloat(), paint(9f, gris(context)))
            lienzo.drawText(
                valor,
                x,
                (top + 58).toFloat(),
                paint(14f, if (indice == 1) colorUso else texto(context), bold = true)
            )
        }

        val detalle = if (presupuesto.porcentajeUso > 100.0) {
            context.getString(
                R.string.presupuesto_excedido_detalle,
                Dinero.formatear(presupuesto.totalGastadoCentavos),
                Dinero.formatear((-presupuesto.disponibleCentavos).coerceAtLeast(0L))
            )
        } else {
            context.getString(
                R.string.presupuesto_detalle,
                Dinero.formatear(presupuesto.totalGastadoCentavos),
                Dinero.formatear(presupuesto.disponibleCentavos)
            )
        }
        lienzo.drawText(
            detalle,
            MARGEN.toFloat(),
            (top + 100).toFloat(),
            paint(10f, gris(context))
        )
        return top + 118
    }

    private fun dibujarDona(
        lienzo: Canvas,
        context: Context,
        resumen: ResumenAnalisis,
        colorDe: (String, Boolean) -> Int,
        top: Int
    ): Int {
        lienzo.drawText(
            context.getString(R.string.distribucion_gastos),
            MARGEN.toFloat(),
            top.toFloat(),
            paint(14f, texto(context), bold = true)
        )

        val centroX = MARGEN + 92f
        val centroY = top + 100f
        val radio = 76f
        val grosor = 24f
        val caja = RectF(centroX - radio, centroY - radio, centroX + radio, centroY + radio)

        val fondo = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#E8ECE9")
            style = Paint.Style.STROKE
            strokeWidth = grosor
        }
        lienzo.drawArc(caja, 0f, 360f, false, fondo)

        val arco = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.STROKE
            strokeWidth = grosor
        }
        var acumulado = 0.0
        resumen.gastosPorCategoria.forEach { categoria ->
            if (categoria.porcentaje <= 0.0) return@forEach
            val fin = min(100.0, acumulado + categoria.porcentaje)
            arco.color = colorDe(categoria.categoria, true)
            lienzo.drawArc(
                caja,
                -90f + (acumulado * 3.6).toFloat(),
                ((fin - acumulado) * 3.6).toFloat(),
                false,
                arco
            )
            acumulado = fin
        }

        val totalPaint = paint(13f, texto(context), bold = true, align = Paint.Align.CENTER)
        val total = Dinero.formatear(resumen.gastosCentavos)
        if (totalPaint.measureText(total) > radio * 1.6f) {
            totalPaint.textSize *= (radio * 1.6f) / totalPaint.measureText(total)
        }
        lienzo.drawText(total, centroX, centroY + 4f, totalPaint)
        lienzo.drawText(
            context.getString(R.string.total_del_periodo),
            centroX,
            centroY + 22f,
            paint(9f, gris(context), align = Paint.Align.CENTER)
        )

        val leyendaX = MARGEN + 205f
        var leyendaY = top + 26f
        resumen.gastosPorCategoria.forEach { categoria ->
            val muestra = Paint().apply { color = colorDe(categoria.categoria, true) }
            lienzo.drawRect(leyendaX, leyendaY - 9f, leyendaX + 9f, leyendaY, muestra)
            lienzo.drawText(
                context.getString(
                    R.string.leyenda_categoria,
                    categoria.categoria,
                    Dinero.formatear(categoria.totalCentavos),
                    categoria.porcentaje
                ),
                leyendaX + 16f,
                leyendaY,
                paint(10f, texto(context))
            )
            leyendaY += 21f
        }
        return top + 205
    }

    private fun dibujarBarras(
        lienzo: Canvas,
        context: Context,
        titulo: String,
        items: List<ResumenCategoria>,
        colorDe: (String, Boolean) -> Int,
        esGasto: Boolean,
        top: Int
    ): Int {
        lienzo.drawText(
            titulo,
            MARGEN.toFloat(),
            top.toFloat(),
            paint(14f, texto(context), bold = true)
        )
        if (items.isEmpty()) return top + 20

        val inicioBarra = MARGEN + 185f
        val finBarra = ANCHO - MARGEN - 125f
        val anchoBarra = finBarra - inicioBarra
        val maximo = items.maxOf { it.totalCentavos }.coerceAtLeast(1L)
        val fondo = Paint().apply { color = Color.parseColor("#EBEEEB") }
        val barra = Paint(Paint.ANTI_ALIAS_FLAG)

        items.forEachIndexed { indice, item ->
            val y = top + 22f + indice * 26f
            val ancho = (item.totalCentavos.toFloat() / maximo * anchoBarra)
                .coerceAtLeast(1f)

            lienzo.drawRoundRect(
                RectF(inicioBarra, y - 9f, finBarra, y + 1f),
                5f,
                5f,
                fondo
            )
            barra.color = colorDe(item.categoria, esGasto)
            lienzo.drawRoundRect(
                RectF(inicioBarra, y - 9f, inicioBarra + ancho, y + 1f),
                5f,
                5f,
                barra
            )

            lienzo.drawText(
                item.categoria,
                (MARGEN + 4).toFloat(),
                y,
                paint(10f, texto(context))
            )
            lienzo.drawText(
                Dinero.formatear(item.totalCentavos),
                (ANCHO - MARGEN - 52).toFloat(),
                y,
                paint(10f, texto(context), bold = true, align = Paint.Align.RIGHT)
            )
            lienzo.drawText(
                context.getString(R.string.porcentaje_formato, item.porcentaje),
                (ANCHO - MARGEN).toFloat(),
                y,
                paint(9f, gris(context), align = Paint.Align.RIGHT)
            )
        }
        return (top + 22 + items.size * 26).toInt()
    }

    private fun paint(
        tamano: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ) = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        textSize = tamano
        this.color = color
        isFakeBoldText = bold
        textAlign = align
    }

    private fun verde(context: Context) = ContextCompat.getColor(context, R.color.verde_primario)
    private fun rojo(context: Context) = ContextCompat.getColor(context, R.color.rojo_gasto)
    private fun gris(context: Context) = ContextCompat.getColor(context, R.color.texto_secundario)
    private fun texto(context: Context) = ContextCompat.getColor(context, R.color.texto_principal)
}
