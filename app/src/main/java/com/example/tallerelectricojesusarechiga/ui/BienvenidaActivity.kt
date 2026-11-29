package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.os.Bundle
import com.example.tallerelectricojesusarechiga.databinding.ActivityBienvenidaBinding
import com.example.tallerelectricojesusarechiga.ui.portal.PortalActivity
import com.example.tallerelectricojesusarechiga.util.Preferencias

/** Elige el modo de entrada: técnico (todo el sistema) o cliente (portal de seguimiento). */
class BienvenidaActivity : BaseActivity() {

    override val soloTecnicos = false

    override val barrasClaras = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityBienvenidaBinding.inflate(layoutInflater)
        montar(b.root)

        b.cardTecnico.setOnClickListener {
            if (b.chkRecordar.isChecked) Preferencias.guardarModo(this, Preferencias.MODO_TECNICO)
            startActivity(Intent(this, MainActivity::class.java))
            finish()
        }
        b.cardCliente.setOnClickListener {
            if (b.chkRecordar.isChecked) Preferencias.guardarModo(this, Preferencias.MODO_CLIENTE)
            startActivity(Intent(this, PortalActivity::class.java))
        }
    }
}
