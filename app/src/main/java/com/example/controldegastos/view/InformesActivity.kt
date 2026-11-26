@file:Suppress("DEPRECATION")

package com.example.controldegastos.view

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import com.example.controldegastos.R
import com.example.controldegastos.databinding.ActivityInformesBinding
import com.example.controldegastos.domain.Dinero
import com.example.controldegastos.domain.Periodo
import com.example.controldegastos.domain.ResumenAnalisis
import com.example.controldegastos.domain.ResumenCategoria
import com.example.controldegastos.viewModel.GastosViewModel
import com.example.controldegastos.viewModel.InformesUiState
import com.google.firebase.auth.FirebaseAuth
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

        configurarPeriodo()
        binding.btnVolverInformes.setOnClickListener { finish() }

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
