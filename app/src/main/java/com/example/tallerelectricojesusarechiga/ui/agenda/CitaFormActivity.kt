package com.example.tallerelectricojesusarechiga.ui.agenda

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cita
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.data.model.EstadoCita
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.databinding.ActivityCitaFormBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.clientes.ClienteFormActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import java.util.Calendar

/** Programa una cita a domicilio por fecha, hora y zona. */
class CitaFormActivity : BaseActivity() {

    private lateinit var b: ActivityCitaFormBinding
    private var cita = Cita()
    private var clientes: List<Cliente> = emptyList()
    private var ordenes: List<Orden> = emptyList()
    private var cliente: Cliente? = null
    private val fecha = Calendar.getInstance().apply {
        add(Calendar.HOUR_OF_DAY, 1); set(Calendar.MINUTE, 0)
    }

    private val nuevoCliente = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val id = r.data?.getStringExtra(Extras.ID)
        if (r.resultCode == Activity.RESULT_OK && id != null) cargarClientes(id)
        else b.txtCliente.elegir(cliente?.nombre ?: "")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityCitaFormBinding.inflate(layoutInflater)
        val id = intent.getStringExtra(Extras.ID)
        montar(b.root, getString(if (id == null) R.string.cita_nueva else R.string.cita_editar))

        b.txtZona.opciones(resources.getStringArray(R.array.zonas).toList())
        b.txtEstado.opciones(EstadoCita.entries.map { getString(it.etiqueta) })
        b.txtEstado.elegir(getString(EstadoCita.PROGRAMADA.etiqueta))
        pintarFecha()

        b.txtCliente.setOnItemClickListener { _, _, pos, _ ->
            if (pos == 0) nuevoCliente.launch(Intent(this, ClienteFormActivity::class.java))
            else elegirCliente(clientes[pos - 1])
        }
        b.btnFecha.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                fecha.set(y, m, d)
                pintarFecha()
            }, fecha.get(Calendar.YEAR), fecha.get(Calendar.MONTH), fecha.get(Calendar.DAY_OF_MONTH)).show()
        }
        b.btnHora.setOnClickListener {
            TimePickerDialog(this, { _, h, min ->
                fecha.set(Calendar.HOUR_OF_DAY, h)
                fecha.set(Calendar.MINUTE, min)
                pintarFecha()
            }, fecha.get(Calendar.HOUR_OF_DAY), fecha.get(Calendar.MINUTE), true).show()
        }
        b.btnGuardar.setOnClickListener { guardar() }

        lanzar {
            if (id != null) Repositorio.cita(id)?.let { c ->
                cita = c
                fecha.timeInMillis = c.fecha
                pintarFecha()
                b.txtTelefono.setText(c.telefono)
                b.txtDireccion.setText(c.direccion)
                b.txtZona.elegir(c.zona)
                b.txtMotivo.setText(c.motivo)
                b.txtEstado.elegir(getString(c.estadoEnum.etiqueta))
            }
            else {
                // Viene de "Agendar cita" en mantenimiento preventivo
                intent.getLongExtra(Extras.FECHA, 0L).takeIf { it > 0 }?.let { fecha.timeInMillis = it; pintarFecha() }
                intent.getStringExtra(Extras.MOTIVO)?.let { b.txtMotivo.setText(it) }
            }
            ordenes = Repositorio.ordenes().filter { it.activa }
            cargarClientes(intent.getStringExtra(Extras.CLIENTE_ID) ?: cita.clienteId)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (intent.hasExtra(Extras.ID)) menuInflater.inflate(R.menu.menu_form, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_eliminar) {
            confirmarEliminar { lanzar { Repositorio.borrarCita(cita.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun pintarFecha() {
        b.btnFecha.text = Formatos.fecha(fecha.timeInMillis)
        b.btnHora.text = Formatos.hora(fecha.timeInMillis)
    }

    private fun cargarClientes(seleccionar: String?) = lanzar {
        clientes = Repositorio.clientes()
        b.txtCliente.opciones(listOf(getString(R.string.orden_cliente_nuevo)) + clientes.map { it.nombre })
        clientes.firstOrNull { it.id == seleccionar }?.let { elegirCliente(it, rellenar = cita.id.isEmpty()) }
    }

    private fun elegirCliente(c: Cliente, rellenar: Boolean = true) {
        cliente = c
        b.txtCliente.elegir(c.nombre)
        b.campoTxtCliente.error = null
        if (rellenar) {
            b.txtTelefono.setText(c.telefono)
            b.txtDireccion.setText(c.direccion)
            b.txtZona.elegir(c.zona)
        }
        // Órdenes activas de ese cliente para ligar la cita
        val suyas = ordenes.filter { it.clienteId == c.id }
        b.txtOrden.opciones(listOf(getString(R.string.ninguno)) + suyas.map { "${it.folio} · ${it.equipo}" })
        val actual = suyas.firstOrNull { it.id == cita.ordenId }
        b.txtOrden.elegir(actual?.let { "${it.folio} · ${it.equipo}" } ?: getString(R.string.ninguno))
        if (b.txtMotivo.valor.isEmpty() && suyas.size == 1) b.txtMotivo.setText("${suyas[0].equipo}: ${suyas[0].falla}")
    }

    private fun guardar() {
        val c = cliente
        if (c == null) {
            b.campoTxtCliente.error = getString(R.string.orden_elige_cliente)
            return
        }
        val esNueva = cita.id.isEmpty()
        cita.clienteId = c.id
        cita.clienteNombre = c.nombre
        cita.telefono = Formatos.digitos(b.txtTelefono.valor)
        cita.direccion = b.txtDireccion.valor
        cita.zona = b.txtZona.valor
        cita.fecha = fecha.timeInMillis
        cita.motivo = b.txtMotivo.valor
        cita.ordenId = ordenes.firstOrNull { "${it.folio} · ${it.equipo}" == b.txtOrden.valor }?.id ?: ""
        cita.estado = (EstadoCita.entries.firstOrNull { getString(it.etiqueta) == b.txtEstado.valor } ?: EstadoCita.PROGRAMADA).clave

        b.btnGuardar.isEnabled = false
        lanzar {
            try {
                avisoGuardado(Repositorio.guardarCita(cita))
                if (esNueva && cita.telefono.isNotBlank()) ofrecerConfirmacion() else finish()
            } finally {
                b.btnGuardar.isEnabled = true
            }
        }
    }

    /** Aviso automático: confirmación de la cita por WhatsApp. */
    private fun ofrecerConfirmacion() {
        val lugar = listOf(cita.direccion, cita.zona).filter { it.isNotBlank() }.joinToString(", ")
        val mensaje = getString(R.string.msg_cita_confirmacion, cita.clienteNombre, Formatos.diaLargo(cita.fecha), lugar, cita.motivo)
        var confirmada = false
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.orden_avisar_titulo)
            .setMessage(mensaje)
            .setPositiveButton(R.string.cita_confirmar) { _, _ ->
                confirmada = true
                Contacto.whatsapp(this, cita.telefono, mensaje)
                cita.estado = EstadoCita.CONFIRMADA.clave
                // Se cierra hasta terminar de guardar, para no cancelar la escritura
                lanzar {
                    try { Repositorio.guardarCita(cita) } finally { finish() }
                }
            }
            .setNegativeButton(R.string.cerrar, null)
            .setOnDismissListener { if (!confirmada) finish() }
            .show()
    }
}
