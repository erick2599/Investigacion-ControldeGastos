@file:Suppress("DEPRECATION")

package com.example.controldegastos.view

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.controldegastos.R
import com.example.controldegastos.databinding.ActivityInformesBinding
import com.example.controldegastos.domain.Balance
import com.example.controldegastos.domain.Dinero
import com.example.controldegastos.domain.Periodo
import com.example.controldegastos.domain.ResumenAnalisis
import com.example.controldegastos.domain.ResumenCategoria
import com.example.controldegastos.viewModel.GastosViewModel
import com.example.controldegastos.viewModel.InformesUiState
import com.google.firebase.auth.FirebaseAuth
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

class InformesActivity : AppCompatActivity() {

    private lateinit var binding: ActivityInformesBinding
    private val auth = FirebaseAuth.getInstance()
    private val viewModel: GastosViewModel by viewModels { GastosViewModel.Factory }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val usuario = auth.currentUser
        if (usuario == null || !usuario.isEmailVerified) {
            irALogin()
            return
        }

        binding = ActivityInformesBinding.inflate(layoutInflater)
        setContentView(binding.root)
        aplicarInsetsSeguros(binding.root)

        configurarPeriodo()
        binding.btnVolverInformes.setOnClickListener { finish() }
        binding.btnEnviarReporte.setOnClickListener { enviarReporte() }

        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.informesUiState.collect { estado -> renderizar(estado) }
            }
        }
    }

    private fun configurarPeriodo() {
        binding.grupoPeriodo.check(
            when (viewModel.periodo.value) {
                Periodo.MES_ACTUAL -> R.id.btnPeriodoMes
                Periodo.ULTIMOS_3_MESES -> R.id.btnPeriodo3Meses
                Periodo.TODO -> R.id.btnPeriodoTodo
            }
        )

        binding.grupoPeriodo.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (!isChecked) return@addOnButtonCheckedListener
            viewModel.cambiarPeriodo(
                when (checkedId) {
                    R.id.btnPeriodoMes -> Periodo.MES_ACTUAL
                    R.id.btnPeriodo3Meses -> Periodo.ULTIMOS_3_MESES
                    else -> Periodo.TODO
                }
            )
        }
    }

    private fun renderizar(estado: InformesUiState) {
        binding.progressInformes.isVisible = estado.cargando

        val resumen = estado.resumen
        val listo = !estado.cargando && resumen != null
        val sinDatos = listo && resumen?.sinDatos == true

        listOf(
            binding.cardKpis,
            binding.cardDistribucion,
            binding.cardGastosCategoria,
            binding.cardIngresosCategoria
        ).forEach { it.isVisible = listo && !sinDatos }
        binding.txtSinDatosInformes.isVisible = sinDatos

        val presupuesto = estado.presupuesto
        binding.cardPresupuestoInforme.isVisible = listo && presupuesto != null
        if (listo && presupuesto != null) renderizarPresupuesto(presupuesto)

        if (!listo || resumen == null || sinDatos) return

        binding.txtIngresos.text = Dinero.formatear(resumen.ingresosCentavos)
        binding.txtGastos.text = Dinero.formatear(resumen.gastosCentavos)
        binding.txtBalance.text = Dinero.formatear(resumen.balanceCentavos)
        binding.txtBalance.setTextColor(
            ContextCompat.getColor(
                this,
                if (resumen.balanceCentavos < 0) R.color.rojo_gasto else R.color.verde_primario
            )
        )
        binding.txtAhorro.text = getString(R.string.porcentaje_formato, resumen.porcentajeAhorro)
        binding.txtAhorro.setTextColor(
            ContextCompat.getColor(
                this,
                if (resumen.porcentajeAhorro < 0) R.color.rojo_gasto else R.color.verde_primario
            )
        )
        binding.txtResumenInformes.text = getString(
            R.string.resumen_movimientos,
            resumen.cantidadGastos,
            resumen.cantidadIngresos
        )

        renderizarGastos(resumen)
        renderizarIngresos(resumen)
    }

    private fun renderizarPresupuesto(presupuesto: Balance) {
        if (presupuesto.sinPresupuesto) {
            binding.txtPresupuestoInforme.text = getString(R.string.sin_presupuesto)
            binding.txtUsoPresupuestoInforme.text = getString(R.string.presupuesto_no_definido)
            binding.txtUsoPresupuestoInforme.setTextColor(
                ContextCompat.getColor(this, R.color.texto_secundario)
            )
            binding.progressPresupuestoInforme.progress = 0
            binding.progressPresupuestoInforme.setIndicatorColor(
                ContextCompat.getColor(this, R.color.borde)
            )
            binding.txtDetallePresupuestoInforme.isVisible = false
            return
        }

        val uso = presupuesto.porcentajeUso
        val esLimite = uso > 100.0
        binding.txtPresupuestoInforme.text = Dinero.formatear(presupuesto.presupuestoCentavos)
        binding.txtUsoPresupuestoInforme.text = getString(
            R.string.presupuesto_uso,
            getString(R.string.porcentaje_formato, uso),
            getString(R.string.porcentaje_formato, presupuesto.adherencia)
        )
        binding.progressPresupuestoInforme.progress = uso.coerceIn(0.0, 100.0).roundToInt()
        val color = when {
            esLimite -> R.color.rojo_gasto
            uso >= 80.0 -> R.color.naranja_aviso
            else -> R.color.verde_primario
        }
        binding.progressPresupuestoInforme.setIndicatorColor(ContextCompat.getColor(this, color))
        binding.txtUsoPresupuestoInforme.setTextColor(ContextCompat.getColor(this, color))

        binding.txtDetallePresupuestoInforme.isVisible = true
        binding.txtDetallePresupuestoInforme.text = if (esLimite) {
            getString(
                R.string.presupuesto_excedido_detalle,
                Dinero.formatear(presupuesto.totalGastadoCentavos),
                Dinero.formatear((-presupuesto.disponibleCentavos).coerceAtLeast(0L))
            )
        } else {
            getString(
                R.string.presupuesto_detalle,
                Dinero.formatear(presupuesto.totalGastadoCentavos),
                Dinero.formatear(presupuesto.disponibleCentavos)
            )
        }
    }

    private fun enviarReporte() {
        val resumen = viewModel.informesUiState.value.resumen
        val presupuesto = if (viewModel.periodo.value == Periodo.MES_ACTUAL) {
            viewModel.informesUiState.value.presupuesto
        } else {
            null
        }
        val correo = auth.currentUser?.email
        if (resumen == null || resumen.sinDatos || correo == null) {
            Toast.makeText(
                this,
                R.string.reporte_error,
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val archivo = runCatching {
            ReportePdf.generar(
                context = this,
                resumen = resumen,
                colorDe = { categoria, esGasto -> colorDe(categoria, esGasto) },
                textoPeriodo = textoPeriodo(),
                presupuesto = presupuesto
            )
        }.getOrNull()

        if (archivo == null) {
            Toast.makeText(
                this,
                R.string.reporte_error,
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val uri = FileProvider.getUriForFile(
            this,
            "${packageName}.fileprovider",
            archivo
        )
        val cuerpo = if (presupuesto != null && !presupuesto.sinPresupuesto) {
            getString(
                R.string.reporte_cuerpo_presupuesto,
                textoPeriodo(),
                Dinero.formatear(resumen.ingresosCentavos),
                Dinero.formatear(resumen.gastosCentavos),
                Dinero.formatear(resumen.balanceCentavos),
                Dinero.formatear(presupuesto.presupuestoCentavos),
                getString(R.string.porcentaje_formato, presupuesto.porcentajeUso),
                getString(R.string.porcentaje_formato, presupuesto.adherencia)
            )
        } else {
            getString(
                R.string.reporte_cuerpo,
                textoPeriodo(),
                Dinero.formatear(resumen.ingresosCentavos),
                Dinero.formatear(resumen.gastosCentavos),
                Dinero.formatear(resumen.balanceCentavos)
            )
        }
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_EMAIL, arrayOf(correo))
            putExtra(Intent.EXTRA_SUBJECT, getString(R.string.reporte_asunto, textoPeriodo()))
            putExtra(Intent.EXTRA_TEXT, cuerpo)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(Intent.createChooser(intent, getString(R.string.elegir_app_correo)))
    }

    private fun textoPeriodo(): String = getString(
        when (viewModel.periodo.value) {
            Periodo.MES_ACTUAL -> R.string.periodo_mes
            Periodo.ULTIMOS_3_MESES -> R.string.periodo_3_meses
            Periodo.TODO -> R.string.periodo_todo
        }
    )

    private fun renderizarGastos(resumen: ResumenAnalisis) {
        binding.graficaDona.sectores = resumen.gastosPorCategoria.map {
            SectorDona(
                categoria = it.categoria,
                totalCentavos = it.totalCentavos,
                porcentaje = it.porcentaje,
                color = colorDe(it.categoria, esGasto = true)
            )
        }
        binding.graficaDona.textoCentro = Dinero.formatear(resumen.gastosCentavos)
        binding.graficaDona.contentDescription =
            getString(R.string.distribucion_gastos) + ": " + resumen.gastosPorCategoria.joinToString {
                getString(
                    R.string.leyenda_categoria,
                    it.categoria,
                    Dinero.formatear(it.totalCentavos),
                    it.porcentaje
                )
            }

        binding.contenedorLeyenda.removeAllViews()
        resumen.gastosPorCategoria.forEach { categoria ->
            binding.contenedorLeyenda.addView(filaLeyenda(categoria, esGasto = true))
        }

        binding.graficaGastos.formatearValor = { Dinero.formatear(it) }
        binding.graficaGastos.barras = resumen.gastosPorCategoria.map {
            BarraCategoria(
                etiqueta = it.categoria,
                totalCentavos = it.totalCentavos,
                porcentaje = it.porcentaje,
                color = colorDe(it.categoria, esGasto = true)
            )
        }
        binding.graficaGastos.contentDescription = getString(R.string.gastos_por_categoria)
    }

    private fun renderizarIngresos(resumen: ResumenAnalisis) {
        binding.graficaIngresos.formatearValor = { Dinero.formatear(it) }
        binding.graficaIngresos.barras = resumen.ingresosPorCategoria.map {
            BarraCategoria(
                etiqueta = it.categoria,
                totalCentavos = it.totalCentavos,
                porcentaje = it.porcentaje,
                color = colorDe(it.categoria, esGasto = false)
            )
        }
        binding.graficaIngresos.contentDescription = getString(R.string.ingresos_por_categoria)
    }

    /** Misma categoría recibe el mismo color en la dona, la leyenda y las barras. */
    private fun colorDe(categoria: String, esGasto: Boolean): Int {
        val nombres = resources.getStringArray(
            if (esGasto) R.array.categorias_gasto else R.array.categorias_ingreso
        )
        val colores = resources.getIntArray(
            if (esGasto) R.array.colores_gasto else R.array.colores_ingreso
        )
        val indice = nombres.indexOfFirst { it.equals(categoria, ignoreCase = true) }
        val posicion = if (indice < 0) colores.lastIndex else indice % colores.size
        return colores[posicion]
    }

    private fun filaLeyenda(categoria: ResumenCategoria, esGasto: Boolean): LinearLayout {
        val fila = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            setPadding(0, dp(2).toInt(), 0, dp(2).toInt())
        }

        val muestra = View(this).apply {
            setBackgroundColor(colorDe(categoria.categoria, esGasto))
            layoutParams = LinearLayout.LayoutParams(dp(12).toInt(), dp(12).toInt()).apply {
                marginEnd = dp(8).toInt()
            }
        }

        val texto = TextView(this).apply {
            text = getString(
                R.string.leyenda_categoria,
                categoria.categoria,
                Dinero.formatear(categoria.totalCentavos),
                categoria.porcentaje
            )
            setTextColor(ContextCompat.getColor(this@InformesActivity, R.color.texto_secundario))
            textSize = 12f
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        }

        fila.addView(muestra)
        fila.addView(texto)
        return fila
    }

    private fun irALogin() {
        startActivity(
            Intent(this, LoginActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            }
        )
        finish()
    }

    private fun dp(valor: Number): Float =
        valor.toFloat() * resources.displayMetrics.density
}
