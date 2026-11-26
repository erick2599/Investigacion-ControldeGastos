package com.example.controldegastos.domain

import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import java.util.Calendar

/** Periodos soportados por la pantalla de informes. */
enum class Periodo {
    MES_ACTUAL,
    ULTIMOS_3_MESES,
    TODO;

    /**
     * Un movimiento sin fecha conocida no se puede ubicar en un periodo
     * concreto, por lo que solo se muestra en "Todo".
     */
    fun incluye(fechaMillis: Long, ahoraMillis: Long): Boolean {
        if (this == TODO) return true
        if (fechaMillis <= 0L || fechaMillis > ahoraMillis) return false

        val ahora = Calendar.getInstance().apply { timeInMillis = ahoraMillis }
        val fecha = Calendar.getInstance().apply { timeInMillis = fechaMillis }

        return when (this) {
            MES_ACTUAL ->
                ahora.get(Calendar.YEAR) == fecha.get(Calendar.YEAR) &&
                    ahora.get(Calendar.MONTH) == fecha.get(Calendar.MONTH)

            ULTIMOS_3_MESES -> {
                val desde = Calendar.getInstance().apply {
                    timeInMillis = ahoraMillis
                    add(Calendar.MONTH, -2)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                fecha.timeInMillis >= desde.timeInMillis
            }

            TODO -> true
        }
    }
}

/** Total de una categoría dentro del resumen. */
data class ResumenCategoria(
    val categoria: String,
    val totalCentavos: Long,
    val porcentaje: Double,
    val cantidad: Int
)

/** Datos ya agregados que consume la pantalla de informes. */
data class ResumenAnalisis(
    val periodo: Periodo,
    val ingresosCentavos: Long,
    val gastosCentavos: Long,
    val balanceCentavos: Long,
    val porcentajeAhorro: Double,
    val gastosPorCategoria: List<ResumenCategoria>,
    val ingresosPorCategoria: List<ResumenCategoria>,
    val cantidadGastos: Int,
    val cantidadIngresos: Int
) {
    val sinDatos: Boolean
        get() = cantidadGastos == 0 && cantidadIngresos == 0
}

/**
 * Agrega los movimientos guardados por categoría y periodo.
 *
 * Toda la lógica es pura (sin Android ni Firebase) para poder probarla con
 * pruebas unitarias; los montos se manejan en centavos para evitar errores de
 * punto flotante.
 */
object AnalisisCalculator {

    fun calcular(
        gastos: List<Gasto>,
        ingresos: List<Ingreso>,
        periodo: Periodo,
        ahoraMillis: Long = System.currentTimeMillis()
    ): ResumenAnalisis {
        val gastosDelPeriodo = gastos.filter {
            periodo.incluye(Fechas.fechaOrdenable(it.fechaMillis, it.fecha), ahoraMillis)
        }
        val ingresosDelPeriodo = ingresos.filter {
            periodo.incluye(Fechas.fechaOrdenable(it.fechaMillis, it.fecha), ahoraMillis)
        }

        val gastosPorCategoria = agrupar(gastosDelPeriodo.map { it.categoriaLaboral to it.monto })
        val ingresosPorCategoria = agrupar(ingresosDelPeriodo.map { it.categoria to it.monto })
        val totalIngresos = Dinero.sumarEnCentavos(ingresosDelPeriodo.map { it.monto })
        val totalGastos = Dinero.sumarEnCentavos(gastosDelPeriodo.map { it.monto })

        return ResumenAnalisis(
            periodo = periodo,
            ingresosCentavos = totalIngresos,
            gastosCentavos = totalGastos,
            balanceCentavos = totalIngresos - totalGastos,
            porcentajeAhorro = if (totalIngresos > 0L) {
                (totalIngresos - totalGastos) * 100.0 / totalIngresos
            } else {
                0.0
            },
            gastosPorCategoria = gastosPorCategoria,
            ingresosPorCategoria = ingresosPorCategoria,
            cantidadGastos = gastosDelPeriodo.size,
            cantidadIngresos = ingresosDelPeriodo.size
        )
    }

    private fun agrupar(movimientos: List<Pair<String, Double>>): List<ResumenCategoria> {
        if (movimientos.isEmpty()) return emptyList()

        val total = Dinero.sumarEnCentavos(movimientos.map { it.second })
        return movimientos
            .groupBy({ it.first.ifBlank { CATEGORIA_SIN_NOMBRE } }, { Dinero.aCentavos(it.second) })
            .map { (categoria, centavos) ->
                val suma = centavos.fold(0L) { acc, valor -> acc + valor }
                ResumenCategoria(
                    categoria = categoria,
                    totalCentavos = suma,
                    porcentaje = if (total > 0L) suma * 100.0 / total else 0.0,
                    cantidad = centavos.size
                )
            }
            .sortedWith(compareByDescending<ResumenCategoria> { it.totalCentavos }
                .thenBy { it.categoria })

    }

    private const val CATEGORIA_SIN_NOMBRE = "Otros"
}
