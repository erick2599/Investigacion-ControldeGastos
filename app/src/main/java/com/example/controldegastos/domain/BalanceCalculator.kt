package com.example.controldegastos.domain

import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.ModoPresupuesto
import com.example.controldegastos.model.PresupuestoConfig
import java.util.Calendar

/**
 * Resultado del balance mensual, expresado en centavos.
 *
 * [porcentajeUso] puede superar 100 cuando el gasto excede el presupuesto.
 * [adherencia] es 100 mientras no se excede y baja de forma proporcional al
 * exceso (un 12 % de exceso deja 88 % de adherencia).
 */
data class Balance(
    val presupuestoCentavos: Long,
    val totalGastadoCentavos: Long,
    val disponibleCentavos: Long,
    val totalIngresosFijosCentavos: Long = 0L,
    val promedioGastosCentavos: Long = 0L,
    val porcentajeUso: Double = 0.0,
    val adherencia: Double = 100.0,
    val sinPresupuesto: Boolean = true
)

object BalanceCalculator {

    fun calcular(
        gastos: List<Gasto>,
        ingresos: List<Ingreso>,
        config: PresupuestoConfig = PresupuestoConfig(),
        ahoraMillis: Long = System.currentTimeMillis()
    ): Balance {
        val gastosDelMes = gastos.filter { esDelMes(it.fechaMillis, it.fecha, ahoraMillis) }

        val totalGastado = Dinero.sumarEnCentavos(gastosDelMes.map { it.monto })

        // Los ingresos fijos se consideran parte del presupuesto desde el
        // primer día del mes, aunque su copia materializada tenga una fecha
        // posterior (por ejemplo, el día 31). Los gastos, en cambio, solo
        // cuentan cuando ya ocurrieron.
        val ingresosFijos = Dinero.sumarEnCentavos(
            ingresos.filter { it.esFijo && esMismoMes(it.fechaMillis, it.fecha, ahoraMillis) }
                .map { it.monto }
        )
        val promedio = promedioGastosUltimosMeses(gastos, ahoraMillis)

        val presupuesto = when (config.modo) {
            ModoPresupuesto.MANUAL -> config.montoManualCentavos.coerceAtLeast(0L)
            ModoPresupuesto.INGRESOS_FIJOS -> ingresosFijos
            ModoPresupuesto.PROMEDIO_GASTOS -> promedio
        }

        val uso = if (presupuesto > 0L) totalGastado * 100.0 / presupuesto else 0.0
        val adherencia = when {
            presupuesto <= 0L -> 100.0
            uso <= 100.0 -> 100.0
            else -> (100.0 - (uso - 100.0)).coerceAtLeast(0.0)
        }

        return Balance(
            presupuestoCentavos = presupuesto,
            totalGastadoCentavos = totalGastado,
            disponibleCentavos = presupuesto - totalGastado,
            totalIngresosFijosCentavos = ingresosFijos,
            promedioGastosCentavos = promedio,
            porcentajeUso = uso,
            adherencia = adherencia,
            sinPresupuesto = presupuesto <= 0L
        )
    }

    /**
     * Devuelve el umbral que se acaba de alcanzar (80, 100...) o null si el
     * gasto sigue por debajo del aviso. Se usa para no repetir alertas.
     */
    fun umbralAlcanzado(balance: Balance, config: PresupuestoConfig): Int? {
        if (balance.sinPresupuesto) return null
        if (balance.porcentajeUso >= config.limitePorcentaje) return config.limitePorcentaje
        if (balance.porcentajeUso >= config.avisoPorcentaje) return config.avisoPorcentaje
        return null
    }

    /**
     * Promedio del gasto de los últimos 3 meses completos (sin contar el mes
     * actual). Solo se promedian los meses que tienen al menos un gasto para no
     * castigar a quien acaba de empezar a usar la app.
     */
    fun promedioGastosUltimosMeses(
        gastos: List<Gasto>,
        ahoraMillis: Long = System.currentTimeMillis()
    ): Long {
        var suma = 0L
        var mesesConDatos = 0
        for (atras in 1..3) {
            val mes = mesRelativo(ahoraMillis, -atras)
            val delMes = gastos.filter { esDelMes(it.fechaMillis, it.fecha, mes) }
            if (delMes.isNotEmpty()) {
                suma += Dinero.sumarEnCentavos(delMes.map { it.monto })
                mesesConDatos++
            }
        }
        return if (mesesConDatos == 0) 0L else suma / mesesConDatos
    }

    private fun esDelMes(fechaMillis: Long, fechaTexto: String, ahoraMillis: Long): Boolean =
        Periodo.MES_ACTUAL.incluye(Fechas.fechaOrdenable(fechaMillis, fechaTexto), ahoraMillis)

    private fun esMismoMes(fechaMillis: Long, fechaTexto: String, ahoraMillis: Long): Boolean {
        val fecha = Fechas.fechaOrdenable(fechaMillis, fechaTexto)
        if (fecha <= 0L) return false
        return Recurrencia.mesDe(fecha) == Recurrencia.mesDe(ahoraMillis)
    }

    private fun esDelMes(fechaMillis: Long, fechaTexto: String, mes: Recurrencia.Mes): Boolean {
        val fecha = Fechas.fechaOrdenable(fechaMillis, fechaTexto)
        if (fecha <= 0L) return false
        return Recurrencia.mesDe(fecha) == mes
    }

    private fun mesRelativo(ahoraMillis: Long, meses: Int): Recurrencia.Mes {
        val calendario = Calendar.getInstance().apply {
            timeInMillis = ahoraMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, meses)
        }
        return Recurrencia.Mes(
            anio = calendario.get(Calendar.YEAR),
            mes = calendario.get(Calendar.MONTH) + 1
        )
    }
}
