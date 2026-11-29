package com.example.tallerelectricojesusarechiga.ui.firma

import android.graphics.Bitmap
import android.os.Bundle
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Firma
import com.example.tallerelectricojesusarechiga.databinding.ActivityFirmaBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.util.Imagenes
import com.example.tallerelectricojesusarechiga.util.valor

/** Recoge la firma del cliente al terminar el servicio. */
class FirmaActivity : BaseActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        val b = ActivityFirmaBinding.inflate(layoutInflater)
        val ordenId = intent.getStringExtra(Extras.ORDEN_ID) ?: run { finish(); return }
        montar(b.root, getString(R.string.firma_titulo))
        b.txtNombre.setText(intent.getStringExtra(Extras.NOMBRE))

        b.btnLimpiar.setOnClickListener { b.vistaFirma.limpiar() }
        b.btnGuardar.setOnClickListener {
            if (b.vistaFirma.vacia) {
                aviso(R.string.firma_vacia)
                return@setOnClickListener
            }
            if (b.txtNombre.valor.isEmpty()) {
                b.campoTxtNombre.error = getString(R.string.campo_obligatorio)
                return@setOnClickListener
            }
            b.btnGuardar.isEnabled = false
            val imagen = Imagenes.bitmapABase64(b.vistaFirma.exportar(), Bitmap.CompressFormat.PNG, 100)
            lanzar {
                try {
                    val ok = Repositorio.guardarFirma(Firma(ordenId, imagen, b.txtNombre.valor))
                    Repositorio.orden(ordenId)?.let { o ->
                        o.firmada = true
                        Repositorio.guardarOrden(o)
                    }
                    avisoGuardado(ok)
                    finish()
                } finally {
                    b.btnGuardar.isEnabled = true
                }
            }
        }
    }
}
