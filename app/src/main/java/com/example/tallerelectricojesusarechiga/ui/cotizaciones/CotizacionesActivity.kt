package com.example.tallerelectricojesusarechiga.ui.cotizaciones

import android.content.Intent
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cotizacion
import com.example.tallerelectricojesusarechiga.data.model.EstadoCotizacion
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado

class CotizacionesActivity : ListaActivity<Cotizacion>() {

    override val titulo = R.string.cotizaciones_titulo
    override val textoBoton = R.string.cotizacion_nueva

    override fun filtros() = listOf("todas" to getString(R.string.todos)) +
        EstadoCotizacion.entries.map { it.clave to getString(it.etiqueta) }

    override suspend fun cargar() = Repositorio.cotizaciones()

    override fun pasaFiltro(item: Cotizacion, filtro: String) = filtro == "todas" || item.estado == filtro

    override fun coincide(item: Cotizacion, texto: String) =
        contiene(texto, item.folio, item.ordenFolio, item.clienteNombre, item.equipo)

    override fun dibujar(item: Cotizacion, v: ItemRegistroBinding) {
        v.icono.setImageResource(R.drawable.ic_receipt)
        v.txtTitulo.text = "${item.folio} · ${item.clienteNombre}"
        v.txtSubtitulo.text = listOf(item.equipo, item.ordenFolio).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtDetalle.text = Formatos.fecha(item.fecha)
        v.txtEstado.estado(item.estadoEnum.etiqueta, item.estadoEnum.color)
        v.txtExtra.text = Formatos.dinero(item.total)
    }

    override fun abrir(item: Cotizacion) {
        startActivity(Intent(this, CotizacionFormActivity::class.java).putExtra(Extras.ID, item.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, CotizacionFormActivity::class.java))
    }
}
