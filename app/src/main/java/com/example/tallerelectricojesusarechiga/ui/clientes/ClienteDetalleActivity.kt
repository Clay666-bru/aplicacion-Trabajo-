package com.example.tallerelectricojesusarechiga.ui.clientes

import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import android.widget.TextView
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.databinding.ActivityClienteDetalleBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.agenda.CitaFormActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientoFormActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.Plantillas
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenDetalleActivity
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenFormActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.agregarFila
import com.example.tallerelectricojesusarechiga.util.estado

/** Historial por cliente y aparato: reparaciones pasadas, garantías y notas técnicas. */
class ClienteDetalleActivity : BaseActivity() {

    private lateinit var b: ActivityClienteDetalleBinding
    private lateinit var clienteId: String
    private var cliente: Cliente? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityClienteDetalleBinding.inflate(layoutInflater)
        clienteId = intent.getStringExtra(Extras.ID) ?: run { finish(); return }
        montar(b.root, getString(R.string.clientes_titulo))

        b.btnLlamar.setOnClickListener { cliente?.let { Contacto.llamar(this, it.telefono) } }
        b.btnWhatsapp.setOnClickListener { cliente?.let { Contacto.whatsapp(this, it.telefono, "") } }
        b.btnMapa.setOnClickListener { cliente?.let { Contacto.mapa(this, listOf(it.direccion, it.zona).filter { s -> s.isNotBlank() }.joinToString(", ")) } }
        b.btnNuevaOrden.setOnClickListener {
            startActivity(Intent(this, OrdenFormActivity::class.java).putExtra(Extras.CLIENTE_ID, clienteId))
        }
        b.btnNuevaCita.setOnClickListener {
            startActivity(Intent(this, CitaFormActivity::class.java).putExtra(Extras.CLIENTE_ID, clienteId))
        }
        b.btnNuevoMant.setOnClickListener {
            startActivity(Intent(this, MantenimientoFormActivity::class.java).putExtra(Extras.CLIENTE_ID, clienteId))
        }
    }

    override fun onResume() {
        super.onResume()
        cargar()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_detalle, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.accion_editar -> {
            startActivity(Intent(this, ClienteFormActivity::class.java).putExtra(Extras.ID, clienteId))
            true
        }
        R.id.accion_eliminar -> {
            confirmarEliminar { lanzar { Repositorio.borrarCliente(clienteId); finish() } }
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun cargar() = lanzar {
        val c = Repositorio.cliente(clienteId) ?: run { finish(); return@lanzar }
        cliente = c
        titulo(c.nombre)
        b.txtNombre.text = c.nombre
        b.txtTelefono.text = c.telefono
        b.txtDireccion.text = listOf(c.direccion, c.zona).filter { it.isNotBlank() }.joinToString(" · ")
        b.txtDireccion.isVisible = b.txtDireccion.text.isNotBlank()
        b.txtNotas.text = c.notas
        b.txtNotas.isVisible = c.notas.isNotBlank()

        val ordenes = Repositorio.ordenes().filter { it.clienteId == clienteId }
        val vigentes = ordenes.filter { it.garantiaVigente }
        b.txtResumen.text = getString(R.string.cliente_ordenes_conteo, ordenes.size, vigentes.size)

        b.contGarantias.removeAllViews()
        if (vigentes.isEmpty()) {
            b.contGarantias.addView(TextView(this@ClienteDetalleActivity).apply {
                setText(R.string.cliente_sin_garantias)
                setTextColor(ContextCompat.getColor(this@ClienteDetalleActivity, R.color.texto_secundario))
            })
        }
        vigentes.forEach { o ->
            val f = b.contGarantias.agregarFila(this@ClienteDetalleActivity)
            f.icono.setImageResource(R.drawable.ic_shield)
            f.txtTitulo.text = o.equipo
            f.txtSubtitulo.text = getString(R.string.orden_garantia_vigente, Formatos.fecha(o.venceGarantia))
            f.txtDetalle.text = o.folio
            f.txtEstado.isVisible = false
            f.txtExtra.isVisible = false
            f.root.setOnClickListener { abrirOrden(o.id) }
        }

        b.contOrdenes.removeAllViews()
        ordenes.forEach { o ->
            val f = b.contOrdenes.agregarFila(this@ClienteDetalleActivity)
            f.icono.setImageResource(if (o.domicilio) R.drawable.ic_truck else R.drawable.ic_assignment)
            f.txtTitulo.text = o.equipo
            f.txtSubtitulo.text = "${o.folio} · ${Formatos.fecha(o.fechaIngreso)}"
            // Notas técnicas visibles para no repetir fallas
            f.txtDetalle.text = listOf(o.falla, o.diagnostico, o.notasTecnicas).filter { it.isNotBlank() }.joinToString(" · ")
            f.txtEstado.estado(o.estadoEnum.etiqueta, o.estadoEnum.color)
            f.txtExtra.isVisible = false
            f.root.setOnClickListener { abrirOrden(o.id) }
        }

        // Mantenimiento preventivo programado para sus equipos
        val mants = Repositorio.mantenimientos().filter { it.clienteId == clienteId }
        b.contMantenimientos.removeAllViews()
        if (mants.isEmpty()) {
            b.contMantenimientos.addView(TextView(this@ClienteDetalleActivity).apply {
                setText(R.string.mant_cliente_sin)
                setTextColor(ContextCompat.getColor(this@ClienteDetalleActivity, R.color.texto_secundario))
            })
        }
        mants.forEach { m ->
            val f = b.contMantenimientos.agregarFila(this@ClienteDetalleActivity)
            val e = m.estado()
            f.icono.setImageResource(R.drawable.ic_build)
            f.txtTitulo.text = Plantillas.equipoConUbicacion(m)
            f.txtSubtitulo.text = getString(R.string.mant_proximo_boton, Formatos.fecha(m.proximo))
            f.txtDetalle.text = Plantillas.textoFrecuencia(this@ClienteDetalleActivity, m.frecuenciaMeses)
            f.txtEstado.estado(e.etiqueta, e.color)
            f.txtExtra.isVisible = false
            f.root.setOnClickListener {
                startActivity(Intent(this@ClienteDetalleActivity, MantenimientoFormActivity::class.java).putExtra(Extras.ID, m.id))
            }
        }
    }

    private fun abrirOrden(id: String) {
        startActivity(Intent(this, OrdenDetalleActivity::class.java).putExtra(Extras.ID, id))
    }
}
