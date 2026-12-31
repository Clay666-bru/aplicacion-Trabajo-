package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.databinding.ActivitySplashBinding
import com.example.tallerelectricojesusarechiga.ui.acceso.LoginActivity
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Pantalla de entrada con la foto del técnico (img_splash). */
class SplashActivity : BaseActivity() {

    override val soloTecnicos = false

    override val barrasClaras = true
    private lateinit var b: ActivitySplashBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivitySplashBinding.inflate(layoutInflater)
        montar(b.root)

        b.bloqueTitulo.alpha = 0f
        b.bloqueTitulo.translationY = -40f
        b.bloqueTitulo.animate().alpha(1f).translationY(0f).setDuration(700).start()
        b.imgFondo.scaleX = 1.08f
        b.imgFondo.scaleY = 1.08f
        b.imgFondo.animate().scaleX(1f).scaleY(1f).setDuration(1000).start()

        lifecycleScope.launch {
            delay(1000)
            val destino = if (Sesion.lista) MainActivity::class.java else LoginActivity::class.java
            startActivity(Intent(this@SplashActivity, destino))
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
            finish()
        }
    }

    override fun aplicarInsets(root: View, appBar: View?, barras: Insets, teclado: Int) {
        // La foto ocupa toda la pantalla; sólo se recorre el texto inferior
        b.bloqueInferior.updatePadding(bottom = barras.bottom + resources.getDimensionPixelSize(com.example.tallerelectricojesusarechiga.R.dimen.margen_grande))
    }
}
