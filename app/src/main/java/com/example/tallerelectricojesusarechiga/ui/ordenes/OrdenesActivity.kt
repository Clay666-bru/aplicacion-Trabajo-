package com.example.tallerelectricojesusarechiga.ui.ordenes

import android.content.Intent
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado

/** Órdenes de trabajo con filtro por estado del servicio. */
class OrdenesActivity : ListaActivity<Orden>() {

    override val titulo = R.string.ordenes_titulo
    override val textoBoton = R.string.orden_nueva

    override fun filtros() = listOf(
        "activas" to getString(R.string.filtro_activas),
        "todas" to getString(R.string.todos)
    ) + EstadoOrden.entries.map { it.clave to getString(it.etiqueta) }

    override suspend fun cargar() = Repositorio.ordenes()

    override fun pasaFiltro(item: Orden, filtro: String) = when (filtro) {
        "activas" -> item.activa
        "todas", "" -> true
        else -> item.estado == filtro
    }

    override fun coincide(item: Orden, texto: String) = contiene(
        texto, item.folio, item.clienteNombre, item.clienteTelefono, item.equipo, item.serie, item.falla
    )

    override fun dibujar(item: Orden, v: ItemRegistroBinding) {
        v.icono.setImageResource(if (item.domicilio) R.drawable.ic_truck else R.drawable.ic_assignment)
        v.txtTitulo.text = getString(R.string.orden_detalle, item.folio) + " · " + item.clienteNombre
        v.txtSubtitulo.text = item.equipo
        val lugar = getString(if (item.domicilio) R.string.ubicacion_domicilio else R.string.ubicacion_taller)
        v.txtDetalle.text = listOf(item.falla, lugar).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtEstado.estado(item.estadoEnum.etiqueta, item.estadoEnum.color)
        v.txtExtra.text = Formatos.fecha(item.fechaIngreso)
    }

    override fun abrir(item: Orden) {
        startActivity(Intent(this, OrdenDetalleActivity::class.java).putExtra(Extras.ID, item.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, OrdenFormActivity::class.java))
    }
}
