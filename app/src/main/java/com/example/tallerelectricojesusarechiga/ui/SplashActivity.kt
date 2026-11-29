package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.core.graphics.Insets
import androidx.core.view.updatePadding
import androidx.lifecycle.lifecycleScope
import com.example.tallerelectricojesusarechiga.databinding.ActivitySplashBinding
import com.example.tallerelectricojesusarechiga.ui.portal.PortalActivity
import com.example.tallerelectricojesusarechiga.util.Preferencias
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
        b.imgFondo.animate().scaleX(1f).scaleY(1f).setDuration(1800).start()

        lifecycleScope.launch {
            delay(1900)
            val destino = when (Preferencias.modo(this@SplashActivity)) {
                Preferencias.MODO_TECNICO -> MainActivity::class.java
                Preferencias.MODO_CLIENTE -> PortalActivity::class.java
                else -> BienvenidaActivity::class.java
            }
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
