package com.example.controldegastos.model

/** Forma en la que el usuario define su presupuesto mensual. */
enum class ModoPresupuesto {
    /** Monto escrito por el usuario. */
    MANUAL,

    /** Suma de los ingresos fijos del mes actual. */
    INGRESOS_FIJOS,

    /** Promedio de gasto de los últimos meses completos. */
    PROMEDIO_GASTOS
}

/**
 * Configuración del presupuesto mensual del usuario.
 *
 * Se guarda en `usuarios/{uid}/configuracion/presupuesto`. Los umbrales se
 * mantienen en el modelo para poder ajustarlos en el futuro; la UI actual usa
 * 80 % (aviso) y 100 % (límite superado).
 */
data class PresupuestoConfig(
    val modo: ModoPresupuesto = ModoPresupuesto.MANUAL,
    val montoManualCentavos: Long = 0L,
    val avisoPorcentaje: Int = 80,
    val limitePorcentaje: Int = 100
)
