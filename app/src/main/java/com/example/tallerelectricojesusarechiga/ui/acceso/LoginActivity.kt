package com.example.tallerelectricojesusarechiga.ui.acceso

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Intent
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.seguridad.Candado
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.databinding.ActivityLoginBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.MainActivity
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Primera entrada en un teléfono: el PIN del taller se comprueba en Firebase, con internet.
 * En un teléfono que viene de la versión 2.0 sirve también para crear ese PIN.
 */
class LoginActivity : BaseActivity() {

    override val barrasClaras = true
    override val soloTecnicos = false
    private lateinit var b: ActivityLoginBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityLoginBinding.inflate(layoutInflater)
        montar(b.root)
        b.btnEntrar.setOnClickListener { entrar() }
        b.txtPin.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) { entrar(); true } else false
        }
        b.txtRepetir.setOnEditorActionListener { _, accion, _ ->
            if (accion == EditorInfo.IME_ACTION_DONE) { entrar(); true } else false
        }
        b.txtPin.doAfterTextChanged { if (!it.isNullOrEmpty()) b.campoTxtPin.error = null }
        b.txtRepetir.doAfterTextChanged { b.campoTxtRepetir.error = null }
        b.swHuella.isVisible = huellaDisponible(this)
        b.btnOlvide.setOnClickListener { olvidePin(this) }
        pintar()
    }

    private fun pintar() {
        val crear = Sesion.porCrearPin
        b.txtTitulo.setText(if (crear) R.string.pin_crear_titulo else R.string.login_titulo)
        b.txtTexto.setText(if (crear) R.string.pin_crear_texto else R.string.login_texto)
        b.btnEntrar.setText(if (crear) R.string.pin_crear_guardar else R.string.pin_entrar)
        b.txtPin.imeOptions = if (crear) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE
        b.campoTxtRepetir.isVisible = crear
        b.btnOlvide.isVisible = !crear
    }

    private fun ocupado(si: Boolean) {
        b.btnEntrar.isEnabled = !si
        b.progreso.isVisible = si
    }

    private fun entrar() {
        if (!b.btnEntrar.isEnabled) return
        val pin = b.txtPin.valor
        if (!Candado.largoValido(pin)) {
            b.campoTxtPin.error = getString(R.string.pin_corto)
            return
        }
        val crear = Sesion.porCrearPin
        if (crear && Candado.esDebil(pin)) {
            b.campoTxtPin.error = getString(R.string.pin_debil)
            return
        }
        if (crear && pin != b.txtRepetir.valor) {
            b.campoTxtRepetir.error = getString(R.string.pin_no_coincide)
            return
        }
        ocupado(true)
        lanzar {
            try {
                when (val r = if (crear) Sesion.crearPin(pin) else Sesion.iniciar(pin)) {
                    Sesion.Resultado.Correcto -> {
                        Candado.usarHuella = b.swHuella.isVisible && b.swHuella.isChecked
                        startActivity(Intent(this@LoginActivity, MainActivity::class.java))
                        finish()
                    }
                    is Sesion.Resultado.SinAutorizar -> sinAutorizar(r.uid, crear)
                    else -> {
                        if (r == Sesion.Resultado.DatosIncorrectos || r == Sesion.Resultado.YaExiste) b.txtPin.setText("")
                        b.campoTxtPin.error = textoDe(r)
                    }
                }
            } finally {
                ocupado(false)
                pintar()
            }
        }
    }

    /** El PIN es correcto, pero falta agregar la cuenta a /taller/tecnicos desde la consola. */
    private fun sinAutorizar(uid: String, recienCreado: Boolean) {
        MaterialAlertDialogBuilder(this)
            .setTitle(if (recienCreado) R.string.pin_creado_titulo else R.string.login_sin_autorizar)
            .setMessage(getString(if (recienCreado) R.string.pin_creado_texto else R.string.login_sin_autorizar_texto, uid))
            .setPositiveButton(R.string.login_copiar_codigo) { _, _ ->
                getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText(getString(R.string.login_codigo), uid))
            }
            .setNegativeButton(R.string.cerrar, null)
            .show()
    }
}
