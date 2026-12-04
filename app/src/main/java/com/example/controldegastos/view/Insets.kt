package com.example.controldegastos.view

import android.app.Activity
import android.os.Build
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Android 15 y posteriores dibujan a pantalla completa por obligación. Se
 * reserva el espacio de las barras del sistema en la vista raíz y se usan
 * iconos oscuros porque el fondo de la app es claro.
 *
 * En versiones anteriores el tema ya coloca el contenido bajo la barra de
 * estado, por lo que añadir este relleno dejaría un espacio doble.
 */
fun Activity.aplicarInsetsSeguros(raiz: View) {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.VANILLA_ICE_CREAM) return

    ViewCompat.setOnApplyWindowInsetsListener(raiz) { vista, insets ->
        val barras = insets.getInsets(
            WindowInsetsCompat.Type.systemBars() or WindowInsetsCompat.Type.displayCutout()
        )
        val teclado = insets.getInsets(WindowInsetsCompat.Type.ime())
        vista.setPadding(
            barras.left,
            barras.top,
            barras.right,
            maxOf(barras.bottom, teclado.bottom)
        )
        WindowInsetsCompat.CONSUMED
    }

    WindowInsetsControllerCompat(window, raiz).apply {
        isAppearanceLightStatusBars = true
        isAppearanceLightNavigationBars = true
    }

    ViewCompat.requestApplyInsets(raiz)
}
