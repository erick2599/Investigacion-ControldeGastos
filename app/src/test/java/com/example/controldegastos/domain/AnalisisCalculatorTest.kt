package com.example.controldegastos.domain

import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class AnalisisCalculatorTest {

    /** 15 de noviembre de 2026 a mediodía, en la zona horaria del dispositivo. */
    private val ahora: Long = fecha(2026, 11, 15)

    private fun fecha(año: Int, mes: Int, dia: Int): Long {
        val calendario = Calendar.getInstance().apply {
            clear()
            set(año, mes - 1, dia, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return calendario.timeInMillis
    }

    private fun gasto(monto: Double, categoria: String, fechaMillis: Long = ahora) = Gasto(
        id = "g",
        monto = monto,
        categoriaLaboral = categoria,
        fechaMillis = fechaMillis
    )

    private fun ingreso(monto: Double, categoria: String, fechaMillis: Long = ahora) = Ingreso(
        id = "i",
        monto = monto,
        categoria = categoria,
        fechaMillis = fechaMillis
    )

    @Test
    fun `agrupa los gastos por categoria de mayor a menor importe`() {
        val resumen = AnalisisCalculator.calcular(
            gastos = listOf(
                gasto(20.0, "Alimentación"),
                gasto(40.0, "Transporte"),
                gasto(10.0, "Alimentación")
            ),
            ingresos = emptyList(),
            periodo = Periodo.MES_ACTUAL,
            ahoraMillis = ahora
        )

        assertEquals(2, resumen.gastosPorCategoria.size)
        assertEquals("Transporte", resumen.gastosPorCategoria[0].categoria)
        assertEquals(4_000L, resumen.gastosPorCategoria[0].totalCentavos)
        assertEquals(57.1, resumen.gastosPorCategoria[0].porcentaje, 0.1)
        assertEquals("Alimentación", resumen.gastosPorCategoria[1].categoria)
        assertEquals(3_000L, resumen.gastosPorCategoria[1].totalCentavos)
        assertEquals(42.9, resumen.gastosPorCategoria[1].porcentaje, 0.1)
        assertEquals(2, resumen.gastosPorCategoria[1].cantidad)
    }

    @Test
    fun `calcula ingresos gastos balance y porcentaje de ahorro`() {
        val resumen = AnalisisCalculator.calcular(
            gastos = listOf(gasto(25.5, "Otros")),
            ingresos = listOf(ingreso(100.0, "Salario"), ingreso(50.0, "Bonos")),
            periodo = Periodo.MES_ACTUAL,
            ahoraMillis = ahora
        )

        assertEquals(15_000L, resumen.ingresosCentavos)
        assertEquals(2_550L, resumen.gastosCentavos)
        assertEquals(12_450L, resumen.balanceCentavos)
        assertEquals(83.0, resumen.porcentajeAhorro, 0.1)
        assertEquals(2, resumen.ingresosPorCategoria.size)
    }

    @Test
    fun `sin ingresos el ahorro no divide entre cero`() {
        val resumen = AnalisisCalculator.calcular(
            gastos = listOf(gasto(10.0, "Otros")),
            ingresos = emptyList(),
            periodo = Periodo.MES_ACTUAL,
            ahoraMillis = ahora
        )

        assertEquals(0.0, resumen.porcentajeAhorro, 0.0)
        assertEquals(-1_000L, resumen.balanceCentavos)
    }

    @Test
    fun `este mes excluye los movimientos de otros meses`() {
        val gastos = listOf(
            gasto(10.0, "Actual"),
            gasto(50.0, "Anterior", fecha(2026, 10, 31))
        )

        val mes = AnalisisCalculator.calcular(gastos, emptyList(), Periodo.MES_ACTUAL, ahora)
        val todo = AnalisisCalculator.calcular(gastos, emptyList(), Periodo.TODO, ahora)

        assertEquals(1_000L, mes.gastosCentavos)
        assertEquals(6_000L, todo.gastosCentavos)
    }

    @Test
    fun `ultimos tres meses incluye solo el periodo corriente`() {
        val gastos = listOf(
            gasto(10.0, "Noviembre", fecha(2026, 11, 15)),
            gasto(20.0, "Octubre", fecha(2026, 10, 2)),
            gasto(30.0, "Septiembre", fecha(2026, 9, 30)),
            gasto(40.0, "Agosto", fecha(2026, 8, 31))
        )

        val resumen = AnalisisCalculator.calcular(
            gastos, emptyList(), Periodo.ULTIMOS_3_MESES, ahora
        )

        assertEquals(6_000L, resumen.gastosCentavos)
        assertEquals(3, resumen.cantidadGastos)
    }

    @Test
    fun `los movimientos sin fecha conocida solo aparecen en todo`() {
        val sinFecha = gasto(10.0, "Sin fecha", 0L)

        val mes = AnalisisCalculator.calcular(
            listOf(sinFecha), emptyList(), Periodo.MES_ACTUAL, ahora
        )
        val todo = AnalisisCalculator.calcular(
            listOf(sinFecha), emptyList(), Periodo.TODO, ahora
        )

        assertEquals(0L, mes.gastosCentavos)
        assertEquals(1_000L, todo.gastosCentavos)
    }

    @Test
    fun `una categoria vacia se agrupa como otros`() {
        val resumen = AnalisisCalculator.calcular(
            listOf(gasto(10.0, ""), gasto(5.0, "Otros")),
            emptyList(),
            Periodo.MES_ACTUAL,
            ahora
        )

        assertEquals(1, resumen.gastosPorCategoria.size)
        assertEquals("Otros", resumen.gastosPorCategoria[0].categoria)
        assertEquals(1_500L, resumen.gastosPorCategoria[0].totalCentavos)
    }

    @Test
    fun `un periodo sin movimientos marca el resumen como vacio`() {
        val resumen = AnalisisCalculator.calcular(
            emptyList(), emptyList(), Periodo.MES_ACTUAL, ahora
        )

        assertTrue(resumen.sinDatos)
        assertTrue(resumen.gastosPorCategoria.isEmpty())
        assertTrue(resumen.ingresosPorCategoria.isEmpty())
    }
}
