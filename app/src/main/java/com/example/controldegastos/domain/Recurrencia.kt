package com.example.controldegastos.domain

import java.util.Calendar
import java.util.Locale

/**
 * Cálculos de meses para los ingresos fijos recurrentes. Sin Android para poder
 * probarse en la JVM.
 */
object Recurrencia {

    /** Mes calendario con el mes en rango 1..12. */
    data class Mes(val anio: Int, val mes: Int) : Comparable<Mes> {
        val clave: String get() = String.format(Locale.US, "%04d%02d", anio, mes)

        override fun compareTo(other: Mes): Int =
            compareValuesBy(this, other, { it.anio }, { it.mes })
    }

    fun claveMes(millis: Long): String = mesDe(millis).clave

    fun mesDe(millis: Long): Mes {
        val calendario = Calendar.getInstance().apply { timeInMillis = millis }
        return Mes(
            anio = calendario.get(Calendar.YEAR),
            mes = calendario.get(Calendar.MONTH) + 1
        )
    }

    fun parsearClave(clave: String?): Mes? {
        if (clave.isNullOrBlank() || clave.length != 6) return null
        val anio = clave.substring(0, 4).toIntOrNull() ?: return null
        val mes = clave.substring(4, 6).toIntOrNull() ?: return null
        if (mes !in 1..12) return null
        return Mes(anio, mes)
    }

    /**
     * Meses estrictamente posteriores a [desde] y hasta [hasta] inclusive.
     * Si [hasta] no es posterior, devuelve una lista vacía.
     */
    fun mesesDespuesDe(desde: Mes, hasta: Mes): List<Mes> {
        val meses = mutableListOf<Mes>()
        var actual = desde
        while (actual < hasta) {
            actual = siguiente(actual)
            meses += actual
        }
        return meses
    }

    fun siguiente(mes: Mes): Mes =
        if (mes.mes == 12) Mes(mes.anio + 1, 1) else Mes(mes.anio, mes.mes + 1)

    /**
     * Construye una fecha dentro de [mes] conservando el día y la hora de
     * [referenciaMillis]. Si el mes tiene menos días (por ejemplo 31 de enero a
     * febrero), se usa el último día disponible.
     */
    fun fechaEnMes(
        mes: Mes,
        referenciaMillis: Long,
        zonaHoraria: java.util.TimeZone = java.util.TimeZone.getDefault()
    ): Long {
        val referencia = Calendar.getInstance(zonaHoraria).apply {
            timeInMillis = referenciaMillis
        }
        return Calendar.getInstance(zonaHoraria).apply {
            clear()
            set(mes.anio, mes.mes - 1, 1,
                referencia.get(Calendar.HOUR_OF_DAY),
                referencia.get(Calendar.MINUTE),
                0)
            val ultimoDia = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, referencia.get(Calendar.DAY_OF_MONTH).coerceIn(1, ultimoDia))
        }.timeInMillis
    }
}
