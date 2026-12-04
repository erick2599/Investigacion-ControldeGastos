package com.example.controldegastos.model

/** Un gasto puede ser puntual (variable) o formar parte de los gastos fijos. */
enum class TipoGasto { FIJO, VARIABLE }

/**
 * Gasto almacenado en Firestore.
 *
 * Se conserva [monto] como Double por compatibilidad con registros antiguos,
 * pero todos los cálculos y el formato se hacen en centavos (ver `Dinero`).
 * [fechaMillis] permite ordenar cronológicamente sin depender del texto.
 *
 * Los gastos fijos recurrentes son plantillas: cada mes se materializa una
 * copia para que el histórico no cambie al editar la plantilla y para que el
 * recibo de un mes no se reutilice en los siguientes. Las copias llevan
 * [origenFijoId] y `recurrente = false`.
 */
data class Gasto(
    val id: String = "",
    val titulo: String = "",
    val monto: Double = 0.0,
    val categoriaLaboral: String = "",
    val fecha: String = "",
    val fechaMillis: Long = 0L,
    val rutaFotoRecibo: String? = null,
    val rutaReciboStorage: String? = null,
    val tipo: TipoGasto = TipoGasto.VARIABLE,
    val recurrente: Boolean = false,
    val origenFijoId: String? = null,
    val ultimoMesGenerado: String? = null
) {
    val esFijo: Boolean get() = tipo == TipoGasto.FIJO
    val esGenerado: Boolean get() = origenFijoId != null
    val esPlantillaRecurrente: Boolean
        get() = esFijo && recurrente && !esGenerado
}
