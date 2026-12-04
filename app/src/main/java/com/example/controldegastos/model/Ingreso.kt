package com.example.controldegastos.model

/** Un ingreso puede ser puntual (variable) o formar parte del ingreso fijo. */
enum class TipoIngreso { FIJO, VARIABLE }

/**
 * Ingreso almacenado en Firestore.
 *
 * [monto] se mantiene como Double por compatibilidad; los cálculos se hacen
 * en centavos. [fechaMillis] permite ordenar cronológicamente.
 *
 * Los ingresos fijos recurrentes son plantillas: cada mes se materializa una
 * copia para que el histórico no cambie al editar la plantilla. Las copias
 * llevan [origenFijoId] y `recurrente = false`.
 */
data class Ingreso(
    val id: String = "",
    val concepto: String = "",
    val monto: Double = 0.0,
    val categoria: String = "",
    val fecha: String = "",
    val fechaMillis: Long = 0L,
    val tipo: TipoIngreso = TipoIngreso.VARIABLE,
    val recurrente: Boolean = false,
    val origenFijoId: String? = null,
    val ultimoMesGenerado: String? = null
) {
    val esFijo: Boolean get() = tipo == TipoIngreso.FIJO
    val esGenerado: Boolean get() = origenFijoId != null
    val esPlantillaRecurrente: Boolean
        get() = esFijo && recurrente && !esGenerado
}
