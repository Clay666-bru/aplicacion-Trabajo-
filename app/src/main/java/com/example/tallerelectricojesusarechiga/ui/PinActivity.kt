package com.example.tallerelectricojesusarechiga.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.core.content.IntentCompat
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Acceso
import com.example.tallerelectricojesusarechiga.databinding.ActivityPinBinding
import com.example.tallerelectricojesusarechiga.ui.portal.PortalActivity
import com.example.tallerelectricojesusarechiga.util.Preferencias
import com.example.tallerelectricojesusarechiga.util.valor

/**
 * Candado del apartado de técnicos. Cualquier pantalla del taller manda aquí si el
 * teléfono no ha sido desbloqueado con el PIN vigente.
 */
class PinActivity : BaseActivity() {

    override val barrasClaras = true
    override val soloTecnicos = false
    private lateinit var b: ActivityPinBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityPinBinding.inflate(layoutInflater)
        montar(b.root)

        b.btnEntrar.setOnClickListener { entrar() }
        b.txtPin.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) { entrar(); true } else false
        }
        b.txtPin.doAfterTextChanged { b.campoTxtPin.error = null }
        b.btnSoyCliente.setOnClickListener {
            Preferencias.guardarModo(this, null)
            startActivity(Intent(this, PortalActivity::class.java))
            finish()
        }
    }

    private fun entrar() {
        if (!b.btnEntrar.isEnabled) return  // ya se está validando
        val pin = b.txtPin.valor
        if (pin.length !in 4..6) {
            b.campoTxtPin.error = getString(R.string.pin_corto)
            return
        }
        b.btnEntrar.isEnabled = false
        b.progreso.isVisible = true
        lanzar {
            try {
                when (val r = Acceso.verificar(this@PinActivity, pin)) {
                    Acceso.Resultado.Correcto -> abrirDestino()
                    is Acceso.Resultado.Incorrecto -> fallo(getString(R.string.pin_incorrecto, r.intentosRestantes))
                    is Acceso.Resultado.Bloqueado -> fallo(getString(R.string.pin_bloqueado, r.segundos))
                    Acceso.Resultado.SinConexion -> fallo(getString(R.string.pin_sin_conexion))
                }
            } finally {
                b.btnEntrar.isEnabled = true
                b.progreso.isVisible = false
            }
        }
    }

    private fun fallo(texto: String) {
        b.txtPin.setText("")
        b.campoTxtPin.error = texto
    }

    private fun abrirDestino() {
        val destino = IntentCompat.getParcelableExtra(intent, EXTRA_DESTINO, Intent::class.java)
            ?: Intent(this, MainActivity::class.java)
        startActivity(destino)
        finish()
    }

    companion object {
        private const val EXTRA_DESTINO = "destino"

        /** Pide el PIN y, si es correcto, abre [destino] (por defecto el tablero). */
        fun intent(context: Context, destino: Intent? = null): Intent =
            Intent(context, PinActivity::class.java).apply {
                if (destino != null) putExtra(EXTRA_DESTINO, Intent(destino).setFlags(0))
            }
    }
}
