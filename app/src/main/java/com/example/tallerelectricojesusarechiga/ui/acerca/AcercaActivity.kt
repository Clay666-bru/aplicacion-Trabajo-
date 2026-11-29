package com.example.tallerelectricojesusarechiga.ui.acerca

import android.os.Bundle
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.databinding.ActivityAcercaBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.util.Contacto

/** Publicidad y contacto del taller (img_servicios e img_flyer). */
class AcercaActivity : BaseActivity() {

    override val soloTecnicos = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val b = ActivityAcercaBinding.inflate(layoutInflater)
        montar(b.root, getString(R.string.acerca_titulo))
        b.btnWhatsapp.setOnClickListener {
            Contacto.whatsapp(this, getString(R.string.taller_telefono), getString(R.string.acerca_mensaje))
        }
        b.btnLlamar.setOnClickListener { Contacto.llamar(this, getString(R.string.taller_telefono)) }
    }
}
