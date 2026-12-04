package com.example.controldegastos.model

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GastoTest {

    @Test
    fun `un gasto normal es variable y no es plantilla`() {
        val gasto = Gasto(id = "g1", titulo = "Café", monto = 2.5)

        assertFalse(gasto.esFijo)
        assertFalse(gasto.esGenerado)
        assertFalse(gasto.esPlantillaRecurrente)
    }

    @Test
    fun `un gasto fijo recurrente es plantilla`() {
        val gasto = Gasto(
            id = "g1",
            titulo = "Luz",
            monto = 40.0,
            tipo = TipoGasto.FIJO,
            recurrente = true
        )

        assertTrue(gasto.esFijo)
        assertFalse(gasto.esGenerado)
        assertTrue(gasto.esPlantillaRecurrente)
    }

    @Test
    fun `la copia generada no vuelve a generar copias`() {
        val copia = Gasto(
            id = "gasto-fijo-g1-202612",
            titulo = "Luz",
            monto = 40.0,
            tipo = TipoGasto.FIJO,
            recurrente = false,
            origenFijoId = "g1"
        )

        assertTrue(copia.esFijo)
        assertTrue(copia.esGenerado)
        assertFalse(copia.esPlantillaRecurrente)
    }

    @Test
    fun `un gasto fijo sin recurrencia no se repite`() {
        val gasto = Gasto(
            id = "g1",
            titulo = "Colegio",
            monto = 120.0,
            tipo = TipoGasto.FIJO
        )

        assertTrue(gasto.esFijo)
        assertFalse(gasto.esPlantillaRecurrente)
    }
}
