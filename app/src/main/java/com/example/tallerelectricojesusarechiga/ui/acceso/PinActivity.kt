package com.example.tallerelectricojesusarechiga.ui.acceso

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.activity.addCallback
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.seguridad.Candado
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.databinding.ActivityPinBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.util.valor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Candado de la app: se abre encima de la pantalla que se estaba usando y, al acertar,
 * se quita. Funciona sin internet.
 */
class PinActivity : BaseActivity() {

    override val barrasClaras = true
    override val soloTecnicos = false
    private lateinit var b: ActivityPinBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Sesion.lista || !Candado.tienePin) {
            pedirSesion()
            return
        }
        b = ActivityPinBinding.inflate(layoutInflater)
        montar(b.root)
        b.btnHuella.isVisible = Candado.usarHuella && huellaDisponible(this)

        // "Atrás" sale de la app; no descubre la pantalla que está debajo
        onBackPressedDispatcher.addCallback(this) { moveTaskToBack(true) }
        b.btnEntrar.setOnClickListener { continuar() }
        b.txtPin.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) { continuar(); true } else false
        }
        b.txtPin.doAfterTextChanged { if (!it.isNullOrEmpty()) b.campoTxtPin.error = null }
        b.btnHuella.setOnClickListener { pedirHuella() }
        b.btnOlvide.setOnClickListener { olvidePin(this) }
        if (savedInstanceState == null && b.btnHuella.isVisible) pedirHuella()
    }

    override fun onResume() {
        super.onResume()
        // Ya se abrió por otro lado (por ejemplo, dos avisos seguidos)
        if (Sesion.lista && !Candado.bloqueado) finish()
    }

    private fun continuar() {
        if (!b.btnEntrar.isEnabled) return  // ya se está validando
        val pin = b.txtPin.valor
        if (Candado.largoValido(pin)) entrar(pin) else b.campoTxtPin.error = getString(R.string.pin_corto)
    }

    private fun entrar(pin: String) {
        b.btnEntrar.isEnabled = false
        lanzar {
            try {
                when (val r = withContext(Dispatchers.Default) { Candado.verificar(pin) }) {
                    Candado.Resultado.Correcto -> finish()
                    is Candado.Resultado.Incorrecto -> fallo(getString(R.string.pin_incorrecto, r.intentosRestantes))
                    Candado.Resultado.Agotado -> {
                        Sesion.pedirPin()
                        aviso(R.string.pin_agotado)
                        pedirSesion()
                    }
                }
            } finally {
                b.btnEntrar.isEnabled = true
            }
        }
    }

    private fun fallo(texto: String) {
        b.txtPin.setText("")
        b.campoTxtPin.error = texto
    }

    // ---------------- Huella digital ----------------

    private fun pedirHuella() {
        val aviso = BiometricPrompt(this, ContextCompat.getMainExecutor(this), object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                Candado.abrirConHuella()
                finish()
            }
        })
        aviso.authenticate(
            BiometricPrompt.PromptInfo.Builder()
                .setTitle(getString(R.string.app_name))
                .setSubtitle(getString(R.string.huella_texto))
                .setNegativeButtonText(getString(R.string.huella_usar_pin))
                .setAllowedAuthenticators(BIOMETRIC_STRONG)
                .build()
        )
    }
}
