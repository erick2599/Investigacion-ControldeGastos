@file:Suppress("DEPRECATION")

package com.example.controldegastos.view

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.InputMethodManager
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.Toast
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.PopupMenu
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.net.toUri
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.recyclerview.widget.LinearLayoutManager
import com.example.controldegastos.R
import com.example.controldegastos.databinding.ActivityMainBinding
import com.example.controldegastos.databinding.DialogAgregarGastoBinding
import com.example.controldegastos.databinding.DialogAgregarIngresoBinding
import com.example.controldegastos.databinding.DialogConfirmarContrasenaBinding
import com.example.controldegastos.databinding.DialogPresupuestoBinding
import com.example.controldegastos.databinding.DialogProgresoBinding
import com.example.controldegastos.domain.AnalisisCalculator
import com.example.controldegastos.domain.Dinero
import com.example.controldegastos.domain.ErrorValidacion
import com.example.controldegastos.domain.Fechas
import com.example.controldegastos.domain.Periodo
import com.example.controldegastos.domain.Recurrencia
import com.example.controldegastos.domain.Validador
import com.example.controldegastos.model.Gasto
import com.example.controldegastos.model.Ingreso
import com.example.controldegastos.model.ModoPresupuesto
import com.example.controldegastos.model.PresupuestoConfig
import com.example.controldegastos.model.TipoGasto
import com.example.controldegastos.model.TipoIngreso
import com.example.controldegastos.viewModel.GastosUiState
import com.example.controldegastos.viewModel.GastosViewModel
import com.example.controldegastos.viewModel.TipoMovimiento
import com.example.controldegastos.viewModel.UiEvent
import com.google.android.gms.auth.api.signin.GoogleSignIn
import com.google.android.gms.auth.api.signin.GoogleSignInClient
import com.google.android.gms.auth.api.signin.GoogleSignInOptions
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.firebase.auth.AuthCredential
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.GoogleAuthProvider
import java.util.UUID
import kotlin.math.roundToInt
import kotlin.math.roundToLong
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : AppCompatActivity() {

    companion object {
        private const val KEY_DIALOGO_GASTO = "dialogo_gasto"
        private const val KEY_DIALOGO_INGRESO = "dialogo_ingreso"
        private const val KEY_DIALOGO_PRESUPUESTO = "dialogo_presupuesto"
        private const val KEY_ID = "id"
        private const val KEY_TITULO = "titulo"
        private const val KEY_CONCEPTO = "concepto"
        private const val KEY_MONTO = "monto"
        private const val KEY_CATEGORIA = "categoria"
        private const val KEY_FECHA = "fecha"
        private const val KEY_FECHA_MILLIS = "fecha_millis"
        private const val KEY_RUTA_FOTO = "ruta_foto"
        private const val KEY_RUTA_STORAGE = "ruta_storage"
        private const val KEY_URI_RECIBO = "uri_recibo"
        private const val KEY_TEXTO_RECIBO = "texto_recibo"
        private const val KEY_MODO_PRESUPUESTO = "modo_presupuesto"
        private const val KEY_MONTO_PRESUPUESTO = "monto_presupuesto"
        private const val KEY_TIPO_INGRESO = "tipo_ingreso"
        private const val KEY_TIPO_GASTO = "tipo_gasto"
        private const val KEY_RECURRENTE = "recurrente"
        private const val KEY_ORIGEN_FIJO = "origen_fijo"
        private const val KEY_ULTIMO_MES = "ultimo_mes"
        private const val PREFS_ALERTAS = "alertas_presupuesto"
    }

    private lateinit var binding: ActivityMainBinding
    private lateinit var movimientosAdapter: MovimientosAdapter
    private val auth = FirebaseAuth.getInstance()
    private val viewModel: GastosViewModel by viewModels { GastosViewModel.Factory }

    private var uriReciboSeleccionado: Uri? = null
    private var actualizarTextoRecibo: ((String) -> Unit)? = null
    private var dialogoGastoBinding: DialogAgregarGastoBinding? = null
    private var dialogoIngresoBinding: DialogAgregarIngresoBinding? = null
    private var dialogoPresupuestoBinding: DialogPresupuestoBinding? = null
    private var gastoEditando: Gasto? = null
    private var ingresoEditando: Ingreso? = null

    private var googleSignInClient: GoogleSignInClient? = null
    private var dialogoProgreso: AlertDialog? = null
    private var eliminandoCuenta = false

    private val codigosCredencialesInvalidas = setOf(
        "ERROR_WRONG_PASSWORD",
        "ERROR_INVALID_CREDENTIALS",
        "ERROR_INVALID_LOGIN_CREDENTIALS"
    )

    private val prefsAlertas by lazy {
        getSharedPreferences(PREFS_ALERTAS, MODE_PRIVATE)
    }
    private var modoPresupuestoDialogo = ModoPresupuesto.MANUAL

    private val seleccionarFotoGaleria = registerForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            uriReciboSeleccionado = uri
            actualizarTextoRecibo?.invoke(getString(R.string.recibo_cargado))
            Toast.makeText(this, R.string.recibo_cargado, Toast.LENGTH_SHORT).show()
        }
    }

    private val launcherReautenticacionGoogle = registerForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) { resultado ->
        if (resultado.resultCode != RESULT_OK) {
            Toast.makeText(this, R.string.error_reauth_google, Toast.LENGTH_LONG).show()
            return@registerForActivityResult
        }

        lifecycleScope.launch {
            try {
                val cuenta = GoogleSignIn.getSignedInAccountFromIntent(resultado.data).await()
                val token = cuenta.idToken
                if (token.isNullOrBlank()) {
                    Toast.makeText(
                        this@MainActivity,
                        R.string.error_reauth_google,
                        Toast.LENGTH_LONG
                    ).show()
                    return@launch
                }
                reautenticar(
                    GoogleAuthProvider.getCredential(token, null),
                    esGoogle = true
                )
            } catch (e: Exception) {
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.error_reauth, e.localizedMessage.orEmpty()),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val usuario = auth.currentUser
        if (usuario == null || !usuario.isEmailVerified) {
            irALogin()
            return
        }

        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)
        aplicarInsetsSeguros(binding.root)

        configurarLista()
        configurarAcciones()
        observarEstado()
        restaurarDialogos(savedInstanceState)
    }

    private fun configurarLista() {
        movimientosAdapter = MovimientosAdapter(
            onEditar = ::editarMovimiento,
            onEliminar = ::confirmarEliminacion,
            onReciboClick = ::abrirRecibo
        )
        binding.rvGastos.layoutManager = LinearLayoutManager(this)
        binding.rvGastos.adapter = movimientosAdapter
    }

    private fun configurarAcciones() {
        val tipoInicial = viewModel.uiState.value.tipoSeleccionado
        binding.grupoTipo.check(
            if (tipoInicial == TipoMovimiento.GASTO) {
                R.id.btnFiltroGastos
            } else {
                R.id.btnFiltroIngresos
            }
        )
        binding.grupoTipo.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.cambiarTipo(
                if (checkedId == R.id.btnFiltroGastos) {
                    TipoMovimiento.GASTO
                } else {
                    TipoMovimiento.INGRESO
                }
            )
        }

        binding.fabAgregarGasto.setOnClickListener {
            when (viewModel.uiState.value.tipoSeleccionado) {
                TipoMovimiento.GASTO -> mostrarDialogoAgregarGasto()
                TipoMovimiento.INGRESO -> mostrarDialogoAgregarIngreso()
            }
        }

        binding.btnPresupuesto.setOnClickListener { mostrarDialogoPresupuesto() }

        binding.btnInformes.setOnClickListener {
            startActivity(Intent(this, InformesActivity::class.java))
        }

        binding.btnCerrarSesion.setOnClickListener { mostrarMenuCuenta() }
    }

    private fun observarEstado() {
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                launch {
                    viewModel.uiState.collect { estado -> renderizar(estado) }
                }
                launch {
                    viewModel.nombreUsuario.collect { nombre ->
                        binding.txtBienvenida.text = getString(
                            R.string.bienvenida_usuario,
                            nombre ?: getString(R.string.nombre_usuario_predeterminado)
                        )
                    }
                }
                launch {
                    viewModel.eventos.collect { evento -> mostrarEvento(evento) }
                }
            }
        }
    }

    private fun renderizar(estado: GastosUiState) {
        val esGasto = estado.tipoSeleccionado == TipoMovimiento.GASTO
        val movimientos: List<Movimiento> = if (esGasto) {
            estado.gastos.map { Movimiento.GastoItem(it) }
        } else {
            estado.ingresos.map { Movimiento.IngresoItem(it) }
        }

        binding.progressCargando.isVisible = estado.cargando
        binding.txtVacio.isVisible = !estado.cargando && movimientos.isEmpty()
        binding.txtVacio.text = getString(if (esGasto) R.string.sin_gastos else R.string.sin_ingresos)
        binding.lblHistorial.text =
            getString(if (esGasto) R.string.actividades_gastos else R.string.actividades_ingresos)
        binding.fabAgregarGasto.isEnabled = !estado.guardando
        binding.fabAgregarGasto.contentDescription =
            getString(if (esGasto) R.string.agregar_gasto else R.string.agregar_ingreso)

        // Sin presupuesto, el número grande mantiene el significado histórico:
        // ingresos del mes menos gastos del mes. Con presupuesto muestra lo que
        // queda por gastar.
        val disponibleMes = if (estado.sinPresupuesto) {
            AnalisisCalculator.calcular(
                estado.gastos,
                estado.ingresos,
                Periodo.MES_ACTUAL
            ).balanceCentavos
        } else {
            estado.disponibleCentavos
        }
        binding.txtDineroDisponible.text = Dinero.formatear(disponibleMes)
        binding.txtDineroDisponible.setTextColor(
            ContextCompat.getColor(
                this,
                if (disponibleMes < 0) R.color.rojo_gasto else R.color.verde_primario
            )
        )

        // Balance histórico: todo lo ingresado menos todo lo gastado. Sirve
        // como referencia del ahorro acumulado, sin depender del presupuesto.
        val balanceHistorico = AnalisisCalculator.calcular(
            estado.gastos,
            estado.ingresos,
            Periodo.TODO
        ).balanceCentavos
        binding.txtBalanceHistorico.text = Dinero.formatear(balanceHistorico)
        binding.txtBalanceHistorico.setTextColor(
            ContextCompat.getColor(
                this,
                if (balanceHistorico < 0) R.color.rojo_gasto else R.color.verde_primario
            )
        )

        renderizarPresupuesto(estado)

        movimientosAdapter.submitList(movimientos)
    }

    /**
     * El aviso visual es permanente: el progreso y el estado cambian de color al
     * acercarse al límite, sin depender de haber mostrado el diálogo.
     */
    private fun renderizarPresupuesto(estado: GastosUiState) {
        val config = estado.presupuestoConfig
        val uso = estado.porcentajeUso
        val sobreAviso = !estado.sinPresupuesto && uso >= config.avisoPorcentaje
        val sobreLimite = !estado.sinPresupuesto && uso >= config.limitePorcentaje

        binding.txtPresupuesto.text = if (estado.sinPresupuesto) {
            getString(R.string.sin_presupuesto)
        } else {
            Dinero.formatear(estado.presupuestoCentavos)
        }
        binding.txtTotalGastado.text = Dinero.formatear(estado.totalGastadoCentavos)
        binding.btnPresupuesto.setText(
            if (estado.sinPresupuesto) R.string.definir_presupuesto else R.string.ajustar_presupuesto
        )

        binding.progressPresupuesto.progress = uso.coerceIn(0.0, 100.0).roundToInt()
        val colorProgreso = when {
            estado.sinPresupuesto -> R.color.borde
            sobreLimite -> R.color.rojo_gasto
            sobreAviso -> R.color.naranja_aviso
            else -> R.color.verde_primario
        }
        binding.progressPresupuesto.setIndicatorColor(
            ContextCompat.getColor(this, colorProgreso)
        )

        val porcentajeUso = getString(R.string.porcentaje_formato, uso)
        val porcentajeAdherencia =
            getString(R.string.porcentaje_formato, estado.adherencia)
        binding.txtEstadoPresupuesto.text = when {
            estado.sinPresupuesto -> getString(R.string.presupuesto_sin_definir)
            uso > 100.0 -> getString(
                R.string.estado_presupuesto_excedido,
                porcentajeUso,
                porcentajeAdherencia
            )
            else -> getString(
                R.string.estado_presupuesto,
                porcentajeUso,
                porcentajeAdherencia
            )
        }
        binding.txtEstadoPresupuesto.setTextColor(
            ContextCompat.getColor(
                this,
                when {
                    sobreLimite -> R.color.rojo_gasto
                    sobreAviso -> R.color.naranja_aviso
                    else -> R.color.texto_secundario
                }
            )
        )
    }

    private fun mostrarEvento(evento: UiEvent) {
        val mensaje = when (evento) {
            UiEvent.CuentaEliminada -> {
                eliminandoCuenta = false
                ocultarProgreso()
                limpiarSesionLocal()
                Toast.makeText(this, R.string.cuenta_eliminada, Toast.LENGTH_LONG).show()
                irALogin()
                return
            }

            UiEvent.ErrorEliminarCuenta -> {
                eliminandoCuenta = false
                ocultarProgreso()
                Toast.makeText(this, R.string.error_eliminar_cuenta, Toast.LENGTH_LONG).show()
                return
            }

            is UiEvent.PresupuestoAlerta -> {
                mostrarAlertaPresupuesto(evento)
                return
            }

            UiEvent.GastoGuardado -> R.string.gasto_guardado
            UiEvent.IngresoGuardado -> R.string.ingreso_guardado
            UiEvent.GastoActualizado -> R.string.gasto_actualizado
            UiEvent.IngresoActualizado -> R.string.ingreso_actualizado
            UiEvent.GastoEliminado -> R.string.gasto_eliminado
            UiEvent.IngresoEliminado -> R.string.ingreso_eliminado
            UiEvent.PresupuestoGuardado -> R.string.presupuesto_guardado
            UiEvent.ErrorGuardarGasto -> R.string.error_guardar_gasto
            UiEvent.ErrorGuardarIngreso -> R.string.error_guardar_ingreso
            UiEvent.ErrorActualizarGasto -> R.string.error_actualizar_gasto
            UiEvent.ErrorActualizarIngreso -> R.string.error_actualizar_ingreso
            UiEvent.ErrorEliminarGasto -> R.string.error_eliminar_gasto
            UiEvent.ErrorEliminarIngreso -> R.string.error_eliminar_ingreso
            UiEvent.ErrorGuardarPresupuesto -> R.string.error_guardar_presupuesto
            UiEvent.ErrorCargarDatos -> R.string.error_cargar_datos
        }
        Toast.makeText(this, mensaje, Toast.LENGTH_SHORT).show()
    }

    /**
     * Solo se muestra un diálogo por umbral y mes. El aviso visual de la tarjeta
     * sigue activo aunque el diálogo ya se haya visto.
     */
    private fun mostrarAlertaPresupuesto(evento: UiEvent.PresupuestoAlerta) {
        val clave = "umbral_${Recurrencia.claveMes(System.currentTimeMillis())}"
        val umbralMostrado = prefsAlertas.getInt(clave, 0)
        if (evento.umbral <= umbralMostrado) return
        prefsAlertas.edit().putInt(clave, evento.umbral).apply()

        val estado = viewModel.uiState.value
        val porcentaje = getString(R.string.porcentaje_formato, evento.porcentajeUso)
        val gastadoCentavos = (estado.presupuestoCentavos * evento.porcentajeUso / 100.0)
            .roundToLong()
        val gastado = Dinero.formatear(gastadoCentavos)
        val presupuesto = Dinero.formatear(estado.presupuestoCentavos)
        val excedente = (gastadoCentavos - estado.presupuestoCentavos).coerceAtLeast(0L)
        val disponible = (estado.presupuestoCentavos - gastadoCentavos).coerceAtLeast(0L)

        val esLimite = evento.umbral >= estado.presupuestoConfig.limitePorcentaje
        val titulo = if (esLimite) {
            R.string.limite_presupuesto_titulo
        } else {
            R.string.aviso_presupuesto_titulo
        }
        val mensaje = if (esLimite) {
            getString(
                R.string.limite_presupuesto_mensaje,
                porcentaje,
                gastado,
                presupuesto,
                Dinero.formatear(excedente)
            )
        } else {
            getString(
                R.string.aviso_presupuesto_mensaje,
                porcentaje,
                gastado,
                presupuesto,
                Dinero.formatear(disponible)
            )
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(titulo)
            .setMessage(mensaje)
            .setPositiveButton(R.string.entendido, null)
            .show()
    }

    private fun editarMovimiento(movimiento: Movimiento) {
        when (movimiento) {
            is Movimiento.GastoItem -> mostrarDialogoAgregarGasto(movimiento.gasto)
            is Movimiento.IngresoItem -> mostrarDialogoAgregarIngreso(movimiento.ingreso)
        }
    }

    private fun confirmarEliminacion(movimiento: Movimiento) {
        when (movimiento) {
            is Movimiento.GastoItem -> confirmarEliminacion(
                tituloRes = R.string.eliminar_gasto,
                nombre = movimiento.gasto.titulo,
                alConfirmar = { viewModel.eliminarGasto(movimiento.gasto) }
            )

            is Movimiento.IngresoItem -> confirmarEliminacion(
                tituloRes = R.string.eliminar_ingreso,
                nombre = movimiento.ingreso.concepto,
                alConfirmar = { viewModel.eliminarIngreso(movimiento.ingreso) }
            )
        }
    }

    private fun confirmarEliminacion(
        tituloRes: Int,
        nombre: String,
        alConfirmar: () -> Unit
    ) {
        MaterialAlertDialogBuilder(this)
            .setTitle(tituloRes)
            .setMessage(getString(R.string.eliminar_movimiento_mensaje, nombre))
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.eliminar) { _, _ -> alConfirmar() }
            .show()
    }

    private fun abrirPoliticaPrivacidad() {
        val intent = Intent(
            Intent.ACTION_VIEW,
            getString(R.string.url_politica_privacidad).toUri()
        )
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(this, R.string.error_abrir_navegador, Toast.LENGTH_SHORT).show()
            }
    }

    private fun mostrarMenuCuenta() {
        PopupMenu(this, binding.btnCerrarSesion).apply {
            menuInflater.inflate(R.menu.menu_cuenta, menu)
            setOnMenuItemClickListener { item ->
                when (item.itemId) {
                    R.id.accion_privacidad -> {
                        abrirPoliticaPrivacidad()
                        true
                    }

                    R.id.accion_cerrar_sesion -> {
                        confirmarCierreSesion()
                        true
                    }

                    R.id.accion_eliminar_cuenta -> {
                        confirmarEliminacionCuenta()
                        true
                    }

                    else -> false
                }
            }
        }.show()
    }

    private fun confirmarEliminacionCuenta() {
        if (auth.currentUser == null) {
            irALogin()
            return
        }

        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.eliminar_cuenta)
            .setMessage(R.string.eliminar_cuenta_mensaje)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.eliminar_cuenta) { _, _ ->
                solicitarReautenticacion()
            }
            .show()
    }

    /**
     * Firebase exige una autenticación reciente para borrar la cuenta. Según
     * el proveedor se pide la contraseña o se vuelve a elegir la cuenta Google.
     */
    private fun solicitarReautenticacion() {
        val usuario = auth.currentUser ?: run {
            irALogin()
            return
        }
        val proveedores = usuario.providerData.map { it.providerId }

        when {
            "password" in proveedores -> mostrarDialogoContrasena()
            "google.com" in proveedores -> iniciarReautenticacionGoogle()
            else -> Toast.makeText(
                this,
                R.string.error_reauth_no_disponible,
                Toast.LENGTH_LONG
            ).show()
        }
    }

    private fun mostrarDialogoContrasena(error: String? = null) {
        val vista = DialogConfirmarContrasenaBinding.inflate(layoutInflater)
        vista.tilContrasena.error = error

        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.confirmar_identidad_titulo)
            .setView(vista.root)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.continuar, null)
            .create()

        dialogo.setOnShowListener {
            val boton = dialogo.getButton(AlertDialog.BUTTON_POSITIVE)
            boton.setOnClickListener {
                val contrasena = vista.etContrasena.text?.toString().orEmpty()
                if (contrasena.isBlank()) {
                    vista.tilContrasena.error =
                        getString(R.string.error_contrasena_requerida)
                    return@setOnClickListener
                }
                dialogo.dismiss()
                reautenticarConContrasena(contrasena)
            }

            vista.etContrasena.doAfterTextChanged { vista.tilContrasena.error = null }
            vista.etContrasena.setOnEditorActionListener { _, _, _ ->
                boton.performClick()
                true
            }
            vista.etContrasena.requestFocus()
        }
        dialogo.show()
    }

    private fun reautenticarConContrasena(contrasena: String) {
        val usuario = auth.currentUser ?: run {
            irALogin()
            return
        }
        val email = usuario.email
        if (email.isNullOrBlank()) {
            Toast.makeText(this, R.string.error_reauth_no_disponible, Toast.LENGTH_LONG).show()
            return
        }

        reautenticar(
            EmailAuthProvider.getCredential(email, contrasena),
            esGoogle = false
        )
    }

    private fun iniciarReautenticacionGoogle() {
        val cliente = clienteGoogle()
        if (cliente == null) {
            Toast.makeText(this, R.string.error_reauth_no_disponible, Toast.LENGTH_LONG).show()
            return
        }
        launcherReautenticacionGoogle.launch(cliente.signInIntent)
    }

    private fun clienteGoogle(): GoogleSignInClient? {
        googleSignInClient?.let { return it }

        val webClientId = getString(R.string.google_web_client_id)
        if (webClientId.isBlank()) return null

        val opciones = GoogleSignInOptions.Builder(GoogleSignInOptions.DEFAULT_SIGN_IN)
            .requestIdToken(webClientId)
            .requestEmail()
            .build()
        return GoogleSignIn.getClient(this, opciones).also { googleSignInClient = it }
    }

    private fun reautenticar(credencial: AuthCredential, esGoogle: Boolean) {
        val usuario = auth.currentUser ?: run {
            irALogin()
            return
        }

        mostrarProgreso(R.string.verificando)
        lifecycleScope.launch {
            try {
                usuario.reauthenticate(credencial).await()
                ocultarProgreso()
                ejecutarEliminacionCuenta()
            } catch (e: FirebaseAuthException) {
                ocultarProgreso()
                if (!esGoogle && e.errorCode in codigosCredencialesInvalidas) {
                    mostrarDialogoContrasena(getString(R.string.error_contrasena_actual))
                } else {
                    val mensaje = if (esGoogle) {
                        getString(R.string.error_reauth_google)
                    } else {
                        getString(R.string.error_reauth, e.localizedMessage.orEmpty())
                    }
                    Toast.makeText(this@MainActivity, mensaje, Toast.LENGTH_LONG).show()
                }
            } catch (e: Exception) {
                ocultarProgreso()
                Toast.makeText(
                    this@MainActivity,
                    getString(R.string.error_reauth, e.localizedMessage.orEmpty()),
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    private fun ejecutarEliminacionCuenta() {
        if (eliminandoCuenta) return
        eliminandoCuenta = true
        mostrarProgreso(R.string.eliminando_cuenta)
        viewModel.eliminarCuenta()
    }

    private fun mostrarProgreso(mensajeRes: Int) {
        ocultarProgreso()
        val vista = DialogProgresoBinding.inflate(layoutInflater)
        vista.txtProgreso.setText(mensajeRes)
        dialogoProgreso = MaterialAlertDialogBuilder(this)
            .setView(vista.root)
            .setCancelable(false)
            .create()
            .also { it.show() }
    }

    private fun ocultarProgreso() {
        dialogoProgreso?.dismiss()
        dialogoProgreso = null
    }

    private fun limpiarSesionLocal() {
        prefsAlertas.edit { clear() }
        googleSignInClient?.signOut()
        runCatching { auth.signOut() }
    }

    private fun confirmarCierreSesion() {
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cerrar_sesion)
            .setMessage(R.string.confirmar_cierre_sesion_mensaje)
            .setNegativeButton(R.string.cancelar, null)
            .setPositiveButton(R.string.cerrar_sesion) { _, _ ->
                auth.signOut()
                irALogin()
            }
            .show()
    }

    private fun irALogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    /**
     * Muestra el menú de categorías sin el teclado en pantalla.
     *
     * Con el teclado abierto la ventana del diálogo se encoge y el desplegable
     * no tiene espacio suficiente: las últimas categorías quedan ocultas y no
     * se pueden elegir. Al cerrar el teclado primero, el menú se despliega
     * completo hacia arriba o hacia abajo según el espacio disponible.
     */
    private fun desplegarCategorias(campo: AutoCompleteTextView) {
        val teclado = getSystemService(InputMethodManager::class.java)
        val enfocado = campo.rootView.findFocus()

        if (enfocado != null && enfocado !== campo) {
            teclado?.hideSoftInputFromWindow(enfocado.windowToken, 0)
            enfocado.clearFocus()
        } else {
            teclado?.hideSoftInputFromWindow(campo.windowToken, 0)
        }

        // Se espera a que la ventana recupere su tamaño antes de desplegar.
        campo.postDelayed({
            if (campo.isAttachedToWindow) campo.showDropDown()
        }, 150L)
    }

    private fun mostrarDialogoPresupuesto(estadoGuardado: Bundle? = null) {
        val dialogo = DialogPresupuestoBinding.inflate(layoutInflater)
        dialogoPresupuestoBinding = dialogo

        val estado = viewModel.uiState.value
        val config = estado.presupuestoConfig
        var modo = estadoGuardado?.getString(KEY_MODO_PRESUPUESTO)
            ?.let { guardado -> runCatching { ModoPresupuesto.valueOf(guardado) }.getOrNull() }
            ?: config.modo

        val alertDialog = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.titulo_dialogo_presupuesto)
            .setView(dialogo.root)
            .setCancelable(false)
            .create()

        alertDialog.setOnDismissListener { dialogoPresupuestoBinding = null }

        val botones = mapOf(
            ModoPresupuesto.MANUAL to R.id.btnModoManual,
            ModoPresupuesto.INGRESOS_FIJOS to R.id.btnModoIngresosFijos,
            ModoPresupuesto.PROMEDIO_GASTOS to R.id.btnModoPromedio
        )

        fun valorCalculado(): Long = when (modo) {
            ModoPresupuesto.MANUAL -> 0L
            ModoPresupuesto.INGRESOS_FIJOS -> estado.totalIngresosFijosCentavos
            ModoPresupuesto.PROMEDIO_GASTOS -> estado.promedioGastosCentavos
        }

        fun actualizarVista() {
            modoPresupuestoDialogo = modo
            val esManual = modo == ModoPresupuesto.MANUAL
            val calculado = valorCalculado()

            dialogo.tilPresupuestoMonto.isVisible = esManual
            dialogo.txtNotaPresupuesto.isVisible = esManual
            dialogo.txtValorCalculado.isVisible = !esManual
            dialogo.btnUsarCalculado.isVisible = !esManual && calculado > 0L
            dialogo.txtValorCalculado.text = if (calculado > 0L) {
                getString(R.string.presupuesto_calculado, Dinero.formatear(calculado))
            } else {
                getString(R.string.presupuesto_calculado_vacio)
            }
            dialogo.txtAyudaPresupuesto.setText(
                when (modo) {
                    ModoPresupuesto.MANUAL -> R.string.ayuda_presupuesto_manual
                    ModoPresupuesto.INGRESOS_FIJOS -> R.string.ayuda_presupuesto_ingresos
                    ModoPresupuesto.PROMEDIO_GASTOS -> R.string.ayuda_presupuesto_promedio
                }
            )
        }

        dialogo.grupoModoPresupuesto.check(botones.getValue(modo))
        dialogo.grupoModoPresupuesto.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            modo = botones.entries.first { it.value == checkedId }.key
            actualizarVista()
        }

        val montoInicial = estadoGuardado?.getString(KEY_MONTO_PRESUPUESTO)
            ?: if (config.montoManualCentavos > 0L) {
                montoEditableCentavos(config.montoManualCentavos)
            } else {
                ""
            }
        dialogo.etPresupuestoMonto.setText(montoInicial)
        dialogo.etPresupuestoMonto.doAfterTextChanged {
            dialogo.tilPresupuestoMonto.error = null
        }

        dialogo.btnUsarCalculado.setOnClickListener {
            val calculado = valorCalculado()
            if (calculado <= 0L) return@setOnClickListener
            modo = ModoPresupuesto.MANUAL
            dialogo.grupoModoPresupuesto.check(R.id.btnModoManual)
            dialogo.etPresupuestoMonto.setText(montoEditableCentavos(calculado))
            actualizarVista()
        }

        dialogo.btnCancelarPresupuesto.setOnClickListener { alertDialog.dismiss() }

        dialogo.btnGuardarPresupuesto.setOnClickListener {
            val montoCentavos = if (modo == ModoPresupuesto.MANUAL) {
                val monto = Validador.parsearMonto(
                    dialogo.etPresupuestoMonto.text?.toString().orEmpty()
                )
                when {
                    monto == null || monto < 0.0 -> {
                        dialogo.tilPresupuestoMonto.error =
                            getString(R.string.error_presupuesto_monto)
                        return@setOnClickListener
                    }

                    monto > Validador.MONTO_MAXIMO -> {
                        dialogo.tilPresupuestoMonto.error =
                            getString(R.string.error_presupuesto_excesivo)
                        return@setOnClickListener
                    }

                    else -> Dinero.aCentavos(monto)
                }
            } else {
                0L
            }

            // Al usar un modo calculado se conserva el último monto manual
            // para que el usuario lo recupere si vuelve a "Manual".
            val montoManual = if (modo == ModoPresupuesto.MANUAL) {
                montoCentavos
            } else {
                config.montoManualCentavos
            }
            viewModel.guardarPresupuesto(
                config.copy(modo = modo, montoManualCentavos = montoManual)
            )
            alertDialog.dismiss()
        }

        actualizarVista()
        alertDialog.show()
    }

    private fun mostrarDialogoAgregarGasto(
        gastoExistente: Gasto? = null,
        estadoGuardado: Bundle? = null
    ) {
        if (estadoGuardado == null) {
            gastoEditando = gastoExistente
            uriReciboSeleccionado = null
        } else {
            gastoEditando = estadoGuardado.gasto()
            uriReciboSeleccionado = estadoGuardado.getString(KEY_URI_RECIBO)
                ?.let { runCatching { Uri.parse(it) }.getOrNull() }
        }

        val dialogo = DialogAgregarGastoBinding.inflate(layoutInflater)
        dialogoGastoBinding = dialogo

        val categorias = resources.getStringArray(R.array.categorias_gasto)
        dialogo.spCategoria.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categorias)
        )

        val alertDialog = MaterialAlertDialogBuilder(this)
            .setTitle(
                if (gastoEditando == null) {
                    R.string.titulo_dialogo_gasto
                } else {
                    R.string.titulo_dialogo_editar_gasto
                }
            )
            .setView(dialogo.root)
            .setCancelable(false)
            .create()

        alertDialog.setOnDismissListener {
            dialogoGastoBinding = null
            gastoEditando = null
            uriReciboSeleccionado = null
            actualizarTextoRecibo = null
        }

        dialogo.btnGuardar.setText(
            if (gastoEditando == null) R.string.guardar else R.string.guardar_cambios
        )

        val tipoInicialGasto = estadoGuardado?.getString(KEY_TIPO_GASTO)
            ?.let { guardado -> runCatching { TipoGasto.valueOf(guardado) }.getOrNull() }
            ?: gastoEditando?.tipo
            ?: TipoGasto.VARIABLE
        val recurrenteInicialGasto = estadoGuardado?.getBoolean(KEY_RECURRENTE, false)
            ?: gastoEditando?.recurrente
            ?: false
        val esGeneradoGasto = gastoEditando?.esGenerado == true

        dialogo.grupoTipoGasto.check(
            if (tipoInicialGasto == TipoGasto.FIJO) {
                R.id.btnGastoFijo
            } else {
                R.id.btnGastoVariable
            }
        )
        dialogo.swGastoRecurrente.isChecked =
            tipoInicialGasto == TipoGasto.FIJO && recurrenteInicialGasto
        dialogo.swGastoRecurrente.isEnabled =
            tipoInicialGasto == TipoGasto.FIJO && !esGeneradoGasto
        dialogo.txtAyudaRecurrenteGasto.isVisible =
            tipoInicialGasto == TipoGasto.FIJO && recurrenteInicialGasto
        dialogo.txtGastoGenerado.isVisible = esGeneradoGasto
        if (esGeneradoGasto) {
            dialogo.btnGastoFijo.isEnabled = false
            dialogo.btnGastoVariable.isEnabled = false
        }

        dialogo.grupoTipoGasto.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val esFijoGasto = checkedId == R.id.btnGastoFijo
            dialogo.swGastoRecurrente.isEnabled = esFijoGasto && !esGeneradoGasto
            if (!esFijoGasto) {
                dialogo.swGastoRecurrente.isChecked = false
            } else if (!esGeneradoGasto && !dialogo.swGastoRecurrente.isChecked) {
                // Al marcar un gasto como fijo lo más común es que se repita.
                dialogo.swGastoRecurrente.isChecked = true
            }
            dialogo.txtAyudaRecurrenteGasto.isVisible =
                esFijoGasto && dialogo.swGastoRecurrente.isChecked
        }
        dialogo.swGastoRecurrente.setOnCheckedChangeListener { _, activo ->
            dialogo.txtAyudaRecurrenteGasto.isVisible =
                activo && dialogo.grupoTipoGasto.checkedButtonId == R.id.btnGastoFijo
        }

        if (estadoGuardado != null) {
            dialogo.etTitulo.setText(estadoGuardado.getString(KEY_TITULO).orEmpty())
            dialogo.etMonto.setText(estadoGuardado.getString(KEY_MONTO).orEmpty())
            dialogo.spCategoria.setText(estadoGuardado.getString(KEY_CATEGORIA).orEmpty(), false)
            dialogo.txtReciboSeleccionado.text =
                estadoGuardado.getString(KEY_TEXTO_RECIBO).orEmpty()
        } else {
            gastoEditando?.let { gasto ->
                dialogo.etTitulo.setText(gasto.titulo)
                dialogo.etMonto.setText(montoEditable(gasto.monto))
                dialogo.spCategoria.setText(gasto.categoriaLaboral, false)
            }
            dialogo.txtReciboSeleccionado.text = if (!gastoEditando?.rutaFotoRecibo.isNullOrBlank()) {
                getString(R.string.recibo_actual)
            } else {
                getString(R.string.sin_recibo)
            }
        }

        actualizarTextoRecibo = { texto -> dialogo.txtReciboSeleccionado.text = texto }

        dialogo.etTitulo.doAfterTextChanged { dialogo.tilTitulo.error = null }
        dialogo.etMonto.doAfterTextChanged { dialogo.tilMonto.error = null }
        dialogo.spCategoria.setOnItemClickListener { _, _, _, _ ->
            dialogo.tilCategoria.error = null
        }

        dialogo.btnAdjuntarRecibo.setOnClickListener {
            seleccionarFotoGaleria.launch(
                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
            )
        }

        dialogo.spCategoria.setOnClickListener {
            desplegarCategorias(dialogo.spCategoria)
        }
        dialogo.tilCategoria.setEndIconOnClickListener {
            desplegarCategorias(dialogo.spCategoria)
        }

        dialogo.btnCancelar.setOnClickListener {
            actualizarTextoRecibo = null
            uriReciboSeleccionado = null
            alertDialog.dismiss()
        }

        dialogo.btnGuardar.setOnClickListener {
            val titulo = dialogo.etTitulo.text?.toString().orEmpty().trim()
            val montoTexto = dialogo.etMonto.text?.toString().orEmpty().trim()
            val categoria = dialogo.spCategoria.text?.toString().orEmpty().trim()

            val validacion = Validador.validarGasto(titulo, montoTexto, categoria)
            if (!validacion.esValido) {
                mostrarErrorGasto(dialogo, validacion.error)
                return@setOnClickListener
            }

            val monto = Validador.parsearMonto(montoTexto) ?: return@setOnClickListener
            val sello = Fechas.ahora()
            val esFijoGasto = dialogo.grupoTipoGasto.checkedButtonId == R.id.btnGastoFijo
            val gasto = Gasto(
                id = gastoEditando?.id ?: UUID.randomUUID().toString(),
                titulo = titulo,
                monto = monto,
                categoriaLaboral = categoria,
                fecha = gastoEditando?.fecha ?: sello.texto,
                fechaMillis = gastoEditando?.fechaMillis ?: sello.millis,
                rutaFotoRecibo = gastoEditando?.rutaFotoRecibo,
                rutaReciboStorage = gastoEditando?.rutaReciboStorage,
                tipo = if (esFijoGasto) TipoGasto.FIJO else TipoGasto.VARIABLE,
                recurrente = esFijoGasto &&
                    gastoEditando?.esGenerado != true &&
                    dialogo.swGastoRecurrente.isChecked,
                origenFijoId = gastoEditando?.origenFijoId,
                ultimoMesGenerado = gastoEditando?.ultimoMesGenerado
            )

            if (gastoEditando == null) {
                viewModel.agregarGasto(gasto, uriReciboSeleccionado)
            } else {
                viewModel.actualizarGasto(gasto, uriReciboSeleccionado)
            }
            uriReciboSeleccionado = null
            actualizarTextoRecibo = null
            alertDialog.dismiss()
        }

        alertDialog.show()
    }

    private fun mostrarErrorGasto(
        dialogo: DialogAgregarGastoBinding,
        error: ErrorValidacion?
    ) {
        when (error) {
            ErrorValidacion.TITULO_VACIO ->
                dialogo.tilTitulo.error = getString(R.string.error_titulo)
            ErrorValidacion.TITULO_LARGO ->
                dialogo.tilTitulo.error = getString(R.string.error_titulo_largo)
            ErrorValidacion.MONTO_INVALIDO ->
                dialogo.tilMonto.error = getString(R.string.error_monto)
            ErrorValidacion.MONTO_NO_POSITIVO ->
                dialogo.tilMonto.error = getString(R.string.error_monto_positivo)
            ErrorValidacion.MONTO_EXCESIVO ->
                dialogo.tilMonto.error = getString(R.string.error_monto_excesivo)
            ErrorValidacion.CATEGORIA_VACIA ->
                dialogo.tilCategoria.error = getString(R.string.error_categoria)
            else -> Toast.makeText(this, R.string.campos_requeridos, Toast.LENGTH_SHORT).show()
        }
    }

    private fun mostrarDialogoAgregarIngreso(
        ingresoExistente: Ingreso? = null,
        estadoGuardado: Bundle? = null
    ) {
        ingresoEditando = if (estadoGuardado == null) {
            ingresoExistente
        } else {
            estadoGuardado.ingreso()
        }

        val dialogo = DialogAgregarIngresoBinding.inflate(layoutInflater)
        dialogoIngresoBinding = dialogo

        val categorias = resources.getStringArray(R.array.categorias_ingreso)
        dialogo.spCategoriaIngreso.setAdapter(
            ArrayAdapter(this, android.R.layout.simple_list_item_1, categorias)
        )

        val tipoInicial = estadoGuardado?.getString(KEY_TIPO_INGRESO)
            ?.let { guardado -> runCatching { TipoIngreso.valueOf(guardado) }.getOrNull() }
            ?: ingresoEditando?.tipo
            ?: TipoIngreso.VARIABLE
        val recurrenteInicial = estadoGuardado?.getBoolean(KEY_RECURRENTE, false)
            ?: ingresoEditando?.recurrente
            ?: false
        val esGenerado = ingresoEditando?.esGenerado == true

        dialogo.grupoTipoIngreso.check(
            if (tipoInicial == TipoIngreso.FIJO) {
                R.id.btnIngresoFijo
            } else {
                R.id.btnIngresoVariable
            }
        )
        dialogo.swIngresoRecurrente.isChecked =
            tipoInicial == TipoIngreso.FIJO && recurrenteInicial
        dialogo.swIngresoRecurrente.isEnabled =
            tipoInicial == TipoIngreso.FIJO && !esGenerado
        dialogo.txtAyudaRecurrente.isVisible =
            tipoInicial == TipoIngreso.FIJO && recurrenteInicial
        dialogo.txtIngresoGenerado.isVisible = esGenerado
        if (esGenerado) {
            dialogo.btnIngresoFijo.isEnabled = false
            dialogo.btnIngresoVariable.isEnabled = false
        }

        val alertDialog = MaterialAlertDialogBuilder(this)
            .setTitle(
                if (ingresoEditando == null) {
                    R.string.titulo_dialogo_ingreso
                } else {
                    R.string.titulo_dialogo_editar_ingreso
                }
            )
            .setView(dialogo.root)
            .setCancelable(false)
            .create()

        alertDialog.setOnDismissListener {
            dialogoIngresoBinding = null
            ingresoEditando = null
        }

        dialogo.grupoTipoIngreso.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            val esFijo = checkedId == R.id.btnIngresoFijo
            dialogo.swIngresoRecurrente.isEnabled = esFijo && !esGenerado
            if (!esFijo) {
                dialogo.swIngresoRecurrente.isChecked = false
            } else if (!esGenerado && !dialogo.swIngresoRecurrente.isChecked) {
                // Al marcar un ingreso como fijo lo más común es que se repita.
                dialogo.swIngresoRecurrente.isChecked = true
            }
            dialogo.txtAyudaRecurrente.isVisible =
                esFijo && dialogo.swIngresoRecurrente.isChecked
        }

        dialogo.swIngresoRecurrente.setOnCheckedChangeListener { _, checked ->
            dialogo.txtAyudaRecurrente.isVisible =
                checked && dialogo.grupoTipoIngreso.checkedButtonId == R.id.btnIngresoFijo
        }

        dialogo.btnGuardarIngreso.setText(
            if (ingresoEditando == null) R.string.agregar else R.string.guardar_cambios
        )

        if (estadoGuardado != null) {
            dialogo.etConceptoIngreso.setText(estadoGuardado.getString(KEY_CONCEPTO).orEmpty())
            dialogo.etMontoIngreso.setText(estadoGuardado.getString(KEY_MONTO).orEmpty())
            dialogo.spCategoriaIngreso.setText(
                estadoGuardado.getString(KEY_CATEGORIA).orEmpty(),
                false
            )
        } else {
            ingresoEditando?.let { ingreso ->
                dialogo.etConceptoIngreso.setText(ingreso.concepto)
                dialogo.etMontoIngreso.setText(montoEditable(ingreso.monto))
                dialogo.spCategoriaIngreso.setText(ingreso.categoria, false)
            }
        }

        dialogo.etConceptoIngreso.doAfterTextChanged {
            dialogo.tilConceptoIngreso.error = null
        }
        dialogo.etMontoIngreso.doAfterTextChanged { dialogo.tilMontoIngreso.error = null }
        dialogo.spCategoriaIngreso.setOnItemClickListener { _, _, _, _ ->
            dialogo.tilCategoriaIngreso.error = null
        }

        dialogo.btnCancelarIngreso.setOnClickListener { alertDialog.dismiss() }

        dialogo.spCategoriaIngreso.setOnClickListener {
            desplegarCategorias(dialogo.spCategoriaIngreso)
        }
        dialogo.tilCategoriaIngreso.setEndIconOnClickListener {
            desplegarCategorias(dialogo.spCategoriaIngreso)
        }

        dialogo.btnGuardarIngreso.setOnClickListener {
            val concepto = dialogo.etConceptoIngreso.text?.toString().orEmpty().trim()
            val montoTexto = dialogo.etMontoIngreso.text?.toString().orEmpty().trim()
            val categoria = dialogo.spCategoriaIngreso.text?.toString().orEmpty().trim()

            val validacion = Validador.validarIngreso(concepto, montoTexto, categoria)
            if (!validacion.esValido) {
                mostrarErrorIngreso(dialogo, validacion.error)
                return@setOnClickListener
            }

            val monto = Validador.parsearMonto(montoTexto) ?: return@setOnClickListener
            val sello = Fechas.ahora()
            val esFijo = dialogo.grupoTipoIngreso.checkedButtonId == R.id.btnIngresoFijo
            val ingreso = Ingreso(
                id = ingresoEditando?.id ?: UUID.randomUUID().toString(),
                concepto = concepto,
                monto = monto,
                categoria = categoria,
                fecha = ingresoEditando?.fecha ?: sello.texto,
                fechaMillis = ingresoEditando?.fechaMillis ?: sello.millis,
                tipo = if (esFijo) TipoIngreso.FIJO else TipoIngreso.VARIABLE,
                recurrente = esFijo &&
                    ingresoEditando?.esGenerado != true &&
                    dialogo.swIngresoRecurrente.isChecked,
                origenFijoId = ingresoEditando?.origenFijoId,
                ultimoMesGenerado = ingresoEditando?.ultimoMesGenerado
            )

            if (ingresoEditando == null) {
                viewModel.agregarIngreso(ingreso)
            } else {
                viewModel.actualizarIngreso(ingreso)
            }
            alertDialog.dismiss()
        }

        alertDialog.show()
    }

    private fun mostrarErrorIngreso(
        dialogo: DialogAgregarIngresoBinding,
        error: ErrorValidacion?
    ) {
        when (error) {
            ErrorValidacion.CONCEPTO_VACIO ->
                dialogo.tilConceptoIngreso.error = getString(R.string.error_concepto)
            ErrorValidacion.MONTO_INVALIDO ->
                dialogo.tilMontoIngreso.error = getString(R.string.error_monto)
            ErrorValidacion.MONTO_NO_POSITIVO ->
                dialogo.tilMontoIngreso.error = getString(R.string.error_monto_positivo)
            ErrorValidacion.MONTO_EXCESIVO ->
                dialogo.tilMontoIngreso.error = getString(R.string.error_monto_excesivo)
            ErrorValidacion.CATEGORIA_VACIA ->
                dialogo.tilCategoriaIngreso.error = getString(R.string.error_categoria)
            else -> Toast.makeText(this, R.string.campos_requeridos, Toast.LENGTH_SHORT).show()
        }
    }

    private fun abrirRecibo(gasto: Gasto) {
        val url = gasto.rutaFotoRecibo
        if (url.isNullOrBlank()) {
            Toast.makeText(this, R.string.recibo_no_disponible, Toast.LENGTH_SHORT).show()
            return
        }

        val uri = runCatching { Uri.parse(url) }.getOrNull()
        if (uri == null || (uri.scheme != "https" && uri.scheme != "http")) {
            Toast.makeText(this, R.string.recibo_no_disponible, Toast.LENGTH_SHORT).show()
            return
        }

        val intent = Intent(Intent.ACTION_VIEW, uri)
        runCatching { startActivity(intent) }
            .onFailure {
                Toast.makeText(this, R.string.error_abrir_recibo, Toast.LENGTH_SHORT).show()
            }
    }

    private fun montoEditable(monto: Double): String =
        Dinero.deCentavos(Dinero.aCentavos(monto)).stripTrailingZeros().toPlainString()

    private fun montoEditableCentavos(centavos: Long): String =
        Dinero.deCentavos(centavos).stripTrailingZeros().toPlainString()

    /** Reabre el formulario que estaba visible antes de girar el celular. */
    private fun restaurarDialogos(estado: Bundle?) {
        estado?.getBundle(KEY_DIALOGO_GASTO)?.let { mostrarDialogoAgregarGasto(estadoGuardado = it) }
        estado?.getBundle(KEY_DIALOGO_INGRESO)?.let {
            mostrarDialogoAgregarIngreso(estadoGuardado = it)
        }
        estado?.getBundle(KEY_DIALOGO_PRESUPUESTO)?.let {
            mostrarDialogoPresupuesto(estadoGuardado = it)
        }
    }

    /**
     * Los diálogos no son parte de la jerarquía de la Activity, así que Android
     * no guarda sus campos automáticamente. Se conservan aquí para que al girar
     * no se pierda lo que el usuario ya escribió.
     */
    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)

        dialogoGastoBinding?.let { dialogo ->
            val gasto = gastoEditando
            outState.putBundle(
                KEY_DIALOGO_GASTO,
                Bundle().apply {
                    putString(KEY_ID, gasto?.id)
                    putString(KEY_TITULO, dialogo.etTitulo.text?.toString().orEmpty())
                    putString(KEY_MONTO, dialogo.etMonto.text?.toString().orEmpty())
                    putString(KEY_CATEGORIA, dialogo.spCategoria.text?.toString().orEmpty())
                    putString(KEY_FECHA, gasto?.fecha)
                    putLong(KEY_FECHA_MILLIS, gasto?.fechaMillis ?: 0L)
                    putString(KEY_RUTA_FOTO, gasto?.rutaFotoRecibo)
                    putString(KEY_RUTA_STORAGE, gasto?.rutaReciboStorage)
                    putString(
                        KEY_TIPO_GASTO,
                        if (dialogo.grupoTipoGasto.checkedButtonId == R.id.btnGastoFijo) {
                            TipoGasto.FIJO.name
                        } else {
                            TipoGasto.VARIABLE.name
                        }
                    )
                    putBoolean(KEY_RECURRENTE, dialogo.swGastoRecurrente.isChecked)
                    putString(KEY_ORIGEN_FIJO, gasto?.origenFijoId)
                    putString(KEY_ULTIMO_MES, gasto?.ultimoMesGenerado)
                    putString(KEY_URI_RECIBO, uriReciboSeleccionado?.toString())
                    putString(
                        KEY_TEXTO_RECIBO,
                        dialogo.txtReciboSeleccionado.text?.toString().orEmpty()
                    )
                }
            )
        }

        dialogoIngresoBinding?.let { dialogo ->
            val ingreso = ingresoEditando
            outState.putBundle(
                KEY_DIALOGO_INGRESO,
                Bundle().apply {
                    putString(KEY_ID, ingreso?.id)
                    putString(KEY_CONCEPTO, dialogo.etConceptoIngreso.text?.toString().orEmpty())
                    putString(KEY_MONTO, dialogo.etMontoIngreso.text?.toString().orEmpty())
                    putString(
                        KEY_CATEGORIA,
                        dialogo.spCategoriaIngreso.text?.toString().orEmpty()
                    )
                    putString(KEY_FECHA, ingreso?.fecha)
                    putLong(KEY_FECHA_MILLIS, ingreso?.fechaMillis ?: 0L)
                    putString(
                        KEY_TIPO_INGRESO,
                        if (dialogo.grupoTipoIngreso.checkedButtonId == R.id.btnIngresoFijo) {
                            TipoIngreso.FIJO.name
                        } else {
                            TipoIngreso.VARIABLE.name
                        }
                    )
                    putBoolean(KEY_RECURRENTE, dialogo.swIngresoRecurrente.isChecked)
                    putString(KEY_ORIGEN_FIJO, ingreso?.origenFijoId)
                    putString(KEY_ULTIMO_MES, ingreso?.ultimoMesGenerado)
                }
            )
        }

        dialogoPresupuestoBinding?.let { dialogo ->
            outState.putBundle(
                KEY_DIALOGO_PRESUPUESTO,
                Bundle().apply {
                    putString(KEY_MODO_PRESUPUESTO, modoPresupuestoDialogo.name)
                    putString(
                        KEY_MONTO_PRESUPUESTO,
                        dialogo.etPresupuestoMonto.text?.toString().orEmpty()
                    )
                }
            )
        }
    }

    private fun Bundle.gasto(): Gasto? {
        val id = getString(KEY_ID).orEmpty()
        if (id.isBlank()) return null
        return Gasto(
            id = id,
            titulo = getString(KEY_TITULO).orEmpty(),
            monto = getString(KEY_MONTO)?.toDoubleOrNull() ?: 0.0,
            categoriaLaboral = getString(KEY_CATEGORIA).orEmpty(),
            fecha = getString(KEY_FECHA).orEmpty(),
            fechaMillis = getLong(KEY_FECHA_MILLIS, 0L),
            rutaFotoRecibo = getString(KEY_RUTA_FOTO),
            rutaReciboStorage = getString(KEY_RUTA_STORAGE),
            tipo = getString(KEY_TIPO_GASTO)
                ?.let { guardado -> runCatching { TipoGasto.valueOf(guardado) }.getOrNull() }
                ?: TipoGasto.VARIABLE,
            recurrente = getBoolean(KEY_RECURRENTE, false),
            origenFijoId = getString(KEY_ORIGEN_FIJO),
            ultimoMesGenerado = getString(KEY_ULTIMO_MES)
        )
    }

    private fun Bundle.ingreso(): Ingreso? {
        val id = getString(KEY_ID).orEmpty()
        if (id.isBlank()) return null
        return Ingreso(
            id = id,
            concepto = getString(KEY_CONCEPTO).orEmpty(),
            monto = getString(KEY_MONTO)?.toDoubleOrNull() ?: 0.0,
            categoria = getString(KEY_CATEGORIA).orEmpty(),
            fecha = getString(KEY_FECHA).orEmpty(),
            fechaMillis = getLong(KEY_FECHA_MILLIS, 0L),
            tipo = getString(KEY_TIPO_INGRESO)
                ?.let { guardado -> runCatching { TipoIngreso.valueOf(guardado) }.getOrNull() }
                ?: TipoIngreso.VARIABLE,
            recurrente = getBoolean(KEY_RECURRENTE, false),
            origenFijoId = getString(KEY_ORIGEN_FIJO),
            ultimoMesGenerado = getString(KEY_ULTIMO_MES)
        )
    }

    override fun onDestroy() {
        actualizarTextoRecibo = null
        ocultarProgreso()
        super.onDestroy()
    }
}
