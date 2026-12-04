package com.example.controldegastos.domain

import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.ModoPresupuesto
import com.example.controldegastos.model.PresupuestoConfig
import com.example.controldegastos.model.TipoIngreso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class BalanceCalculatorTest {

    private val ahora: Long = fecha(2026, 11, 15)

    private fun fecha(anio: Int, mes: Int, dia: Int, hora: Int = 12): Long =
        Calendar.getInstance().apply {
            clear()
            set(anio, mes - 1, dia, hora, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun gasto(monto: Double, fechaMillis: Long = ahora) =
        Gasto(id = "g", monto = monto, fechaMillis = fechaMillis)

    private fun ingreso(
        monto: Double,
        tipo: TipoIngreso = TipoIngreso.VARIABLE,
        fechaMillis: Long = ahora
    ) = Ingreso(id = "i", monto = monto, tipo = tipo, fechaMillis = fechaMillis)

    private fun manual(centavos: Long) =
        PresupuestoConfig(modo = ModoPresupuesto.MANUAL, montoManualCentavos = centavos)

    @Test
    fun `calcula presupuesto gastado y disponible`() {
        val balance = BalanceCalculator.calcular(
            gastos = listOf(gasto(10.50), gasto(0.25)),
            ingresos = emptyList(),
            config = manual(12_575L),
            ahoraMillis = ahora
        )

        assertEquals(12_575L, balance.presupuestoCentavos)
        assertEquals(1_075L, balance.totalGastadoCentavos)
        assertEquals(11_500L, balance.disponibleCentavos)
        assertEquals(8.55, balance.porcentajeUso, 0.01)
        assertEquals(100.0, balance.adherencia, 0.01)
        assertFalse(balance.sinPresupuesto)
    }

    @Test
    fun `devuelve ceros cuando no hay movimientos ni presupuesto`() {
        val balance = BalanceCalculator.calcular(emptyList(), emptyList(), ahoraMillis = ahora)

        assertEquals(0L, balance.presupuestoCentavos)
        assertEquals(0L, balance.totalGastadoCentavos)
        assertEquals(0L, balance.disponibleCentavos)
        assertEquals(0.0, balance.porcentajeUso, 0.0)
        assertEquals(100.0, balance.adherencia, 0.0)
        assertTrue(balance.sinPresupuesto)
    }

    @Test
    fun `el disponible puede ser negativo y la adherencia baja con el exceso`() {
        val balance = BalanceCalculator.calcular(
            gastos = listOf(gasto(112.0)),
            ingresos = emptyList(),
            config = manual(10_000L),
            ahoraMillis = ahora
        )

        assertEquals(-1_200L, balance.disponibleCentavos)
        assertEquals(112.0, balance.porcentajeUso, 0.01)
        assertEquals(88.0, balance.adherencia, 0.01)
    }

    @Test
    fun `la adherencia nunca baja de cero`() {
        val balance = BalanceCalculator.calcular(
            gastos = listOf(gasto(350.0)),
            ingresos = emptyList(),
            config = manual(10_000L),
            ahoraMillis = ahora
        )

        assertEquals(0.0, balance.adherencia, 0.01)
    }

    @Test
    fun `el modo de ingresos fijos usa solo los fijos del mes`() {
        val balance = BalanceCalculator.calcular(
            gastos = emptyList(),
            ingresos = listOf(
                ingreso(500.0, TipoIngreso.FIJO),
                ingreso(100.0, TipoIngreso.FIJO),
                ingreso(900.0, TipoIngreso.VARIABLE),
                ingreso(700.0, TipoIngreso.FIJO, fecha(2026, 10, 1))
            ),
            config = PresupuestoConfig(modo = ModoPresupuesto.INGRESOS_FIJOS),
            ahoraMillis = ahora
        )

        assertEquals(60_000L, balance.presupuestoCentavos)
        assertEquals(60_000L, balance.totalIngresosFijosCentavos)
    }

    @Test
    fun `un ingreso fijo cuenta desde el primer dia del mes aunque su fecha sea posterior`() {
        val balance = BalanceCalculator.calcular(
            gastos = emptyList(),
            ingresos = listOf(ingreso(500.0, TipoIngreso.FIJO, fecha(2026, 11, 30, 23))),
            config = PresupuestoConfig(modo = ModoPresupuesto.INGRESOS_FIJOS),
            ahoraMillis = ahora
        )

        assertEquals(50_000L, balance.presupuestoCentavos)
    }

    @Test
    fun `el modo promedio usa solo los meses con gastos`() {
        val balance = BalanceCalculator.calcular(
            gastos = listOf(
                gasto(100.0, fecha(2026, 10, 10)),
                gasto(300.0, fecha(2026, 9, 10)),
                gasto(999.0, fecha(2026, 11, 1))
            ),
            ingresos = emptyList(),
            config = PresupuestoConfig(modo = ModoPresupuesto.PROMEDIO_GASTOS),
            ahoraMillis = ahora
        )

        // Agosto no tiene gastos, así que solo se promedian octubre y septiembre.
        assertEquals(20_000L, balance.promedioGastosCentavos)
        assertEquals(20_000L, balance.presupuestoCentavos)
    }

    @Test
    fun `solo cuenta los gastos del mes actual`() {
        val balance = BalanceCalculator.calcular(
            gastos = listOf(
                gasto(10.0),
                gasto(50.0, fecha(2026, 10, 31))
            ),
            ingresos = emptyList(),
            config = manual(10_000L),
            ahoraMillis = ahora
        )

        assertEquals(1_000L, balance.totalGastadoCentavos)
    }

    @Test
    fun `los umbrales se alcanzan sin repetir avisos por debajo`() {
        val config = PresupuestoConfig()

        assertNull(BalanceCalculator.umbralAlcanzado(
            BalanceCalculator.calcular(listOf(gasto(10.0)), emptyList(), manual(10_000L), ahora),
            config
        ))
        assertEquals(80, BalanceCalculator.umbralAlcanzado(
            BalanceCalculator.calcular(listOf(gasto(85.0)), emptyList(), manual(10_000L), ahora),
            config
        ))
        assertEquals(100, BalanceCalculator.umbralAlcanzado(
            BalanceCalculator.calcular(listOf(gasto(120.0)), emptyList(), manual(10_000L), ahora),
            config
        ))
    }

    @Test
    fun `sin presupuesto no hay alertas`() {
        val balance = BalanceCalculator.calcular(
            listOf(gasto(100.0)),
            emptyList(),
            PresupuestoConfig(),
            ahora
        )

        assertTrue(balance.sinPresupuesto)
        assertNull(BalanceCalculator.umbralAlcanzado(balance, PresupuestoConfig()))
    }
}
