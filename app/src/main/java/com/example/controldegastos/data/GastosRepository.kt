package com.example.controldegastos.data

import android.net.Uri
import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.PresupuestoConfig
import kotlinx.coroutines.flow.Flow

/**
 * Contrato de acceso a datos. La implementación real usa Firebase, pero al
 * depender de esta interfaz el ViewModel se puede probar con un fake.
 */
interface GastosRepository {

    fun observarGastos(): Flow<List<Gasto>>

    fun observarIngresos(): Flow<List<Ingreso>>

    /** Configuración del presupuesto mensual; emite valores por defecto si no existe. */
    fun observarPresupuesto(): Flow<PresupuestoConfig>

    suspend fun obtenerNombreUsuario(): String?

    suspend fun agregarGasto(gasto: Gasto, reciboUri: Uri?): Result<Gasto>

    suspend fun actualizarGasto(gasto: Gasto, reciboUri: Uri?): Result<Gasto>

    suspend fun agregarIngreso(ingreso: Ingreso): Result<Unit>

    suspend fun actualizarIngreso(ingreso: Ingreso): Result<Unit>

    suspend fun eliminarGasto(gasto: Gasto): Result<Unit>

    suspend fun eliminarIngreso(ingreso: Ingreso): Result<Unit>

    suspend fun guardarPresupuesto(config: PresupuestoConfig): Result<Unit>

    /** Materializa los ingresos fijos del mes actual y de los meses pendientes. */
    suspend fun sincronizarIngresosFijos(): Result<Unit>

    /** Materializa los gastos fijos del mes actual y de los meses pendientes. */
    suspend fun sincronizarGastosFijos(): Result<Unit>

    /** Copia los datos antiguos guardados por email a la ruta segura por UID. */
    suspend fun migrarDatosLegacy(): Result<Unit>

    /**
     * Elimina los recibos, los datos de Firestore y, al final, la cuenta de
     * Firebase Auth. El usuario debe haberse reautenticado antes de llamarla.
     */
    suspend fun eliminarCuenta(): Result<Unit>
}
