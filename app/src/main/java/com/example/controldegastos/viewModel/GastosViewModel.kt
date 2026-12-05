package com.example.controldegastos.viewModel

import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.controldegastos.data.FirebaseGastosRepository
import com.example.controldegastos.data.GastosRepository
import com.example.controldegastos.domain.AnalisisCalculator
import com.example.controldegastos.domain.Balance
import com.example.controldegastos.domain.BalanceCalculator
import com.example.controldegastos.domain.Periodo
import com.example.controldegastos.domain.ResumenAnalisis
import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.PresupuestoConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class TipoMovimiento { GASTO, INGRESO }

data class GastosUiState(
    val presupuestoConfig: PresupuestoConfig = PresupuestoConfig(),
    val presupuestoCentavos: Long = 0L,
    val gastos: List<Gasto> = emptyList(),
    val ingresos: List<Ingreso> = emptyList(),
    val tipoSeleccionado: TipoMovimiento = TipoMovimiento.GASTO,
    val totalGastadoCentavos: Long = 0L,
    val disponibleCentavos: Long = 0L,
    val totalIngresosFijosCentavos: Long = 0L,
    val promedioGastosCentavos: Long = 0L,
    val porcentajeUso: Double = 0.0,
    val adherencia: Double = 100.0,
    val sinPresupuesto: Boolean = true,
    val cargando: Boolean = false,
    val guardando: Boolean = false
)

/** Estado de la pantalla de informes. */
data class InformesUiState(
    val resumen: ResumenAnalisis? = null,
    val presupuesto: Balance? = null,
    val cargando: Boolean = false
)

sealed interface UiEvent {
    data object GastoGuardado : UiEvent
    data object IngresoGuardado : UiEvent
    data object GastoActualizado : UiEvent
    data object IngresoActualizado : UiEvent
    data object GastoEliminado : UiEvent
    data object IngresoEliminado : UiEvent
    data object PresupuestoGuardado : UiEvent
    data object ErrorGuardarGasto : UiEvent
    data object ErrorGuardarIngreso : UiEvent
    data object ErrorActualizarGasto : UiEvent
    data object ErrorActualizarIngreso : UiEvent
    data object ErrorEliminarGasto : UiEvent
    data object ErrorEliminarIngreso : UiEvent
    data object ErrorGuardarPresupuesto : UiEvent
    data object ErrorCargarDatos : UiEvent
    data object CuentaEliminada : UiEvent
    data object ErrorEliminarCuenta : UiEvent

    /** Se emite al guardar un gasto que cruza el aviso o el límite. */
    data class PresupuestoAlerta(val porcentajeUso: Double, val umbral: Int) : UiEvent
}

class GastosViewModel(
    private val repositorio: GastosRepository
) : ViewModel() {

    private val _guardando = MutableStateFlow(false)
    private val _eliminandoCuenta = MutableStateFlow(false)
    private val _eventos = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val eventos: SharedFlow<UiEvent> = _eventos.asSharedFlow()

    private val _nombreUsuario = MutableStateFlow<String?>(null)
    val nombreUsuario: StateFlow<String?> = _nombreUsuario

    private val _tipoSeleccionado = MutableStateFlow(TipoMovimiento.GASTO)

    val uiState: StateFlow<GastosUiState> = combine(
        repositorio.observarGastos().conManejoDeError(),
        repositorio.observarIngresos().conManejoDeError(),
        repositorio.observarPresupuesto().conManejoDeErrorPresupuesto(),
        _guardando,
        _tipoSeleccionado
    ) { gastos, ingresos, presupuesto, guardando, tipoSeleccionado ->
        val balance = BalanceCalculator.calcular(gastos, ingresos, presupuesto)
        GastosUiState(
            presupuestoConfig = presupuesto,
            presupuestoCentavos = balance.presupuestoCentavos,
            gastos = gastos,
            ingresos = ingresos,
            tipoSeleccionado = tipoSeleccionado,
            totalGastadoCentavos = balance.totalGastadoCentavos,
            disponibleCentavos = balance.disponibleCentavos,
            totalIngresosFijosCentavos = balance.totalIngresosFijosCentavos,
            promedioGastosCentavos = balance.promedioGastosCentavos,
            porcentajeUso = balance.porcentajeUso,
            adherencia = balance.adherencia,
            sinPresupuesto = balance.sinPresupuesto,
            cargando = false,
            guardando = guardando
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = GastosUiState(cargando = true)
    )

    private val _periodo = MutableStateFlow(Periodo.MES_ACTUAL)
    val periodo: StateFlow<Periodo> = _periodo.asStateFlow()

    /** Reutiliza los movimientos ya observados en [uiState], sin nuevas lecturas. */
    val informesUiState: StateFlow<InformesUiState> = combine(
        uiState,
        _periodo
    ) { estado, periodo ->
        val ahora = System.currentTimeMillis()
        InformesUiState(
            resumen = AnalisisCalculator.calcular(
                estado.gastos,
                estado.ingresos,
                periodo,
                ahora
            ),
            presupuesto = if (periodo == Periodo.MES_ACTUAL) {
                BalanceCalculator.calcular(
                    estado.gastos,
                    estado.ingresos,
                    estado.presupuestoConfig,
                    ahora
                )
            } else {
                null
            },
            cargando = estado.cargando
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = InformesUiState(cargando = true)
    )

    init {
        viewModelScope.launch {
            repositorio.migrarDatosLegacy().onFailure {
                Log.w(TAG, "No se pudo migrar la ruta antigua por email", it)
            }
            repositorio.sincronizarIngresosFijos().onFailure {
                Log.w(TAG, "No se pudieron generar los ingresos fijos del mes", it)
            }
            repositorio.sincronizarGastosFijos().onFailure {
                Log.w(TAG, "No se pudieron generar los gastos fijos del mes", it)
            }
            _nombreUsuario.value = repositorio.obtenerNombreUsuario()
        }
    }

    fun agregarGasto(gasto: Gasto, reciboUri: Uri?) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.agregarGasto(gasto, reciboUri)
                .onSuccess {
                    _eventos.emit(UiEvent.GastoGuardado)
                    emitirAlertaPresupuesto(gasto)
                    repositorio.sincronizarGastosFijos().onFailure {
                        Log.w(TAG, "No se pudieron generar los gastos fijos tras guardar", it)
                    }
                }
                .onFailure { _eventos.emit(UiEvent.ErrorGuardarGasto) }
            _guardando.value = false
        }
    }

    fun actualizarGasto(gasto: Gasto, reciboUri: Uri?) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.actualizarGasto(gasto, reciboUri)
                .onSuccess {
                    _eventos.emit(UiEvent.GastoActualizado)
                    emitirAlertaPresupuesto(gasto)
                    repositorio.sincronizarGastosFijos().onFailure {
                        Log.w(TAG, "No se pudieron generar los gastos fijos tras actualizar", it)
                    }
                }
                .onFailure { _eventos.emit(UiEvent.ErrorActualizarGasto) }
            _guardando.value = false
        }
    }

    fun agregarIngreso(ingreso: Ingreso) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.agregarIngreso(ingreso)
                .onSuccess {
                    _eventos.emit(UiEvent.IngresoGuardado)
                    repositorio.sincronizarIngresosFijos().onFailure {
                        Log.w(TAG, "No se pudieron generar los ingresos fijos tras guardar", it)
                    }
                }
                .onFailure { _eventos.emit(UiEvent.ErrorGuardarIngreso) }
            _guardando.value = false
        }
    }

    fun actualizarIngreso(ingreso: Ingreso) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.actualizarIngreso(ingreso)
                .onSuccess {
                    _eventos.emit(UiEvent.IngresoActualizado)
                    repositorio.sincronizarIngresosFijos().onFailure {
                        Log.w(TAG, "No se pudieron generar los ingresos fijos tras actualizar", it)
                    }
                }
                .onFailure { _eventos.emit(UiEvent.ErrorActualizarIngreso) }
            _guardando.value = false
        }
    }

    fun eliminarGasto(gasto: Gasto) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.eliminarGasto(gasto)
                .onSuccess { _eventos.emit(UiEvent.GastoEliminado) }
                .onFailure { _eventos.emit(UiEvent.ErrorEliminarGasto) }
            _guardando.value = false
        }
    }

    fun eliminarIngreso(ingreso: Ingreso) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.eliminarIngreso(ingreso)
                .onSuccess { _eventos.emit(UiEvent.IngresoEliminado) }
                .onFailure { _eventos.emit(UiEvent.ErrorEliminarIngreso) }
            _guardando.value = false
        }
    }

    fun guardarPresupuesto(config: PresupuestoConfig) {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            repositorio.guardarPresupuesto(config)
                .onSuccess { _eventos.emit(UiEvent.PresupuestoGuardado) }
                .onFailure { _eventos.emit(UiEvent.ErrorGuardarPresupuesto) }
            _guardando.value = false
        }
    }

    /**
     * Borra la cuenta y todos sus datos. La reautenticación se hace en la
     * pantalla antes de llamar aquí, porque Firebase la exige para eliminar.
     */
    fun eliminarCuenta() {
        if (_guardando.value) return
        viewModelScope.launch {
            _guardando.value = true
            _eliminandoCuenta.value = true
            repositorio.eliminarCuenta()
                .onSuccess { _eventos.emit(UiEvent.CuentaEliminada) }
                .onFailure {
                    _eliminandoCuenta.value = false
                    _eventos.emit(UiEvent.ErrorEliminarCuenta)
                }
            _guardando.value = false
        }
    }

    fun cambiarTipo(tipo: TipoMovimiento) {
        _tipoSeleccionado.value = tipo
    }

    fun cambiarPeriodo(periodo: Periodo) {
        _periodo.value = periodo
    }

    /**
     * Calcula el estado con el gasto recién guardado (la instantánea de
     * Firestore puede tardar un instante) y emite la alerta si corresponde.
     */
    private suspend fun emitirAlertaPresupuesto(gasto: Gasto) {
        val estado = uiState.value
        val gastos = estado.gastos.filterNot { it.id == gasto.id } + gasto
        val balance = BalanceCalculator.calcular(
            gastos,
            estado.ingresos,
            estado.presupuestoConfig,
            System.currentTimeMillis()
        )
        val umbral = BalanceCalculator.umbralAlcanzado(balance, estado.presupuestoConfig)
            ?: return
        _eventos.emit(UiEvent.PresupuestoAlerta(balance.porcentajeUso, umbral))
    }

    private fun <T> Flow<List<T>>.conManejoDeError(): Flow<List<T>> = catch { error ->
        if (error is CancellationException) throw error
        // Al eliminar la cuenta los listeners pierden permisos a propósito.
        if (!_eliminandoCuenta.value) {
            Log.e(TAG, "No se pudieron cargar los datos", error)
            _eventos.tryEmit(UiEvent.ErrorCargarDatos)
        }
        emit(emptyList())
    }

    private fun Flow<PresupuestoConfig>.conManejoDeErrorPresupuesto(): Flow<PresupuestoConfig> =
        catch { error ->
            if (error is CancellationException) throw error
            if (!_eliminandoCuenta.value) {
                Log.e(TAG, "No se pudo cargar el presupuesto", error)
            }
            emit(PresupuestoConfig())
        }

    companion object {
        private const val TAG = "GastosViewModel"

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                GastosViewModel(FirebaseGastosRepository())
            }
        }
    }
}
