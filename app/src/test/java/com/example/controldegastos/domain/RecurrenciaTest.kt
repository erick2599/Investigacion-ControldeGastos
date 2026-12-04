package com.example.controldegastos.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class RecurrenciaTest {

    private val zona: TimeZone = TimeZone.getTimeZone("UTC")

    private fun fecha(anio: Int, mes: Int, dia: Int, hora: Int = 12): Long =
        Calendar.getInstance(zona).apply {
            clear()
            set(anio, mes - 1, dia, hora, 0, 0)
        }.timeInMillis

    @Test
    fun `lista los meses posteriores hasta el mes actual`() {
        val meses = Recurrencia.mesesDespuesDe(
            Recurrencia.Mes(2026, 10),
            Recurrencia.Mes(2027, 1)
        )

        assertEquals(
            listOf(
                Recurrencia.Mes(2026, 11),
                Recurrencia.Mes(2026, 12),
                Recurrencia.Mes(2027, 1)
            ),
            meses
        )
    }

    @Test
    fun `no genera meses si el destino no es posterior`() {
        assertEquals(
            emptyList<Recurrencia.Mes>(),
            Recurrencia.mesesDespuesDe(
                Recurrencia.Mes(2026, 11),
                Recurrencia.Mes(2026, 11)
            )
        )
    }

    @Test
    fun `el siguiente mes de diciembre es enero del año siguiente`() {
        assertEquals(Recurrencia.Mes(2027, 1), Recurrencia.siguiente(Recurrencia.Mes(2026, 12)))
    }

    @Test
    fun `ajusta el dia al ultimo disponible del mes`() {
        val referencia = fecha(2026, 1, 31, 9)
        val febrero = Recurrencia.fechaEnMes(
            Recurrencia.Mes(2026, 2),
            referencia,
            zona
        )
        val calendario = Calendar.getInstance(zona).apply { timeInMillis = febrero }

        assertEquals(28, calendario.get(Calendar.DAY_OF_MONTH))
        assertEquals(9, calendario.get(Calendar.HOUR_OF_DAY))
    }

    @Test
    fun `interpreta y valida las claves de mes`() {
        assertEquals(Recurrencia.Mes(2026, 11), Recurrencia.parsearClave("202611"))
        assertNull(Recurrencia.parsearClave(null))
        assertNull(Recurrencia.parsearClave("2026"))
        assertNull(Recurrencia.parsearClave("202613"))
        assertNull(Recurrencia.parsearClave("abcdef"))
    }
}
