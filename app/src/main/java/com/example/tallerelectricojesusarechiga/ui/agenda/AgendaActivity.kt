package com.example.tallerelectricojesusarechiga.ui.agenda

import android.content.Intent
import android.os.Bundle
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cita
import com.example.tallerelectricojesusarechiga.data.model.EstadoCita
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar

/** Citas a domicilio ordenadas por horario, con filtro por zona y ruta en mapas. */
class AgendaActivity : ListaActivity<Cita>() {

    override val titulo = R.string.agenda_titulo
    override val pestana = R.id.nav_agenda
    override val textoBoton = R.string.cita_nueva

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b.btnAccion.isVisible = true
        b.btnAccion.setText(R.string.agenda_ruta_zona)
        b.btnAccion.setIconResource(R.drawable.ic_place)
        b.btnAccion.setOnClickListener {
            // Ruta con las citas pendientes que se están viendo, en orden de horario
            val paradas = datos.filter { pasaFiltro(it, filtro) && it.estadoEnum.pendiente && it.direccion.isNotBlank() }
                .sortedBy { it.fecha }
                .map { listOf(it.direccion, it.zona).filter { s -> s.isNotBlank() }.joinToString(", ") }
            Contacto.ruta(this, paradas)
        }
    }

    override fun filtros() = listOf(
        "hoy" to getString(R.string.hoy),
        "proximas" to getString(R.string.agenda_proximas),
        "todas" to getString(R.string.todos)
    ) + resources.getStringArray(R.array.zonas).map { "zona:$it" to it }

    override suspend fun cargar() = Repositorio.citas()

    private fun inicioDeHoy() = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    override fun pasaFiltro(item: Cita, filtro: String) = when {
        filtro == "hoy" -> Formatos.esHoy(item.fecha)
        filtro == "proximas" -> item.estadoEnum.pendiente && item.fecha >= inicioDeHoy()
        filtro.startsWith("zona:") -> item.zona.equals(filtro.removePrefix("zona:"), true) && item.estadoEnum.pendiente
        else -> true
    }

    override fun coincide(item: Cita, texto: String) =
        contiene(texto, item.clienteNombre, item.direccion, item.zona, item.motivo, item.telefono)

    override fun resumen(visibles: List<Cita>) =
        if (visibles.isEmpty()) null else getString(R.string.agenda_resumen, visibles.count { it.estadoEnum.pendiente })

    override fun dibujar(item: Cita, v: ItemRegistroBinding) {
        v.icono.setImageResource(if (item.estadoEnum == EstadoCita.EN_CAMINO) R.drawable.ic_truck else R.drawable.ic_event)
        v.txtTitulo.text = "${Formatos.hora(item.fecha)} · ${item.clienteNombre}"
        v.txtSubtitulo.text = item.motivo
        v.txtDetalle.text = listOf(item.direccion, item.zona).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtEstado.estado(item.estadoEnum.etiqueta, item.estadoEnum.color)
        v.txtExtra.text = if (Formatos.esHoy(item.fecha)) getString(R.string.hoy) else Formatos.fecha(item.fecha)
    }

    override fun abrir(item: Cita) {
        val acciones = listOf(
            R.string.cita_confirmar to { confirmar(item) },
            R.string.cita_en_camino to { enCamino(item) },
            R.string.abrir_mapa to { Contacto.mapa(this, listOf(item.direccion, item.zona).filter { it.isNotBlank() }.joinToString(", ")) },
            R.string.llamar to { Contacto.llamar(this, item.telefono) },
            R.string.cita_completar to { cambiarEstado(item, EstadoCita.COMPLETADA) },
            R.string.editar to { editar(item) },
            R.string.cita_cancelar to { cambiarEstado(item, EstadoCita.CANCELADA) }
        )
        MaterialAlertDialogBuilder(this)
            .setTitle("${Formatos.diaLargo(item.fecha)} · ${item.clienteNombre}")
            .setItems(acciones.map { getString(it.first) }.toTypedArray()) { _, i -> acciones[i].second() }
            .show()
    }

    private fun confirmar(c: Cita) {
        val lugar = listOf(c.direccion, c.zona).filter { it.isNotBlank() }.joinToString(", ")
        Contacto.whatsapp(this, c.telefono, getString(R.string.msg_cita_confirmacion, c.clienteNombre, Formatos.diaLargo(c.fecha), lugar, c.motivo))
        if (c.estadoEnum == EstadoCita.PROGRAMADA) cambiarEstado(c, EstadoCita.CONFIRMADA)
    }

    private fun enCamino(c: Cita) {
        val lugar = listOf(c.direccion, c.zona).filter { it.isNotBlank() }.joinToString(", ")
        Contacto.whatsapp(this, c.telefono, getString(R.string.msg_en_camino, c.clienteNombre, lugar))
        cambiarEstado(c, EstadoCita.EN_CAMINO)
    }

    private fun cambiarEstado(c: Cita, e: EstadoCita) {
        c.estado = e.clave
        lanzar {
            avisoGuardado(Repositorio.guardarCita(c))
            recargar()
        }
    }

    private fun editar(c: Cita) {
        startActivity(Intent(this, CitaFormActivity::class.java).putExtra(Extras.ID, c.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, CitaFormActivity::class.java))
    }
}
