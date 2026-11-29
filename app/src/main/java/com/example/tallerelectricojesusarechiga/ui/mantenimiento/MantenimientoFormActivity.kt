package com.example.tallerelectricojesusarechiga.ui.mantenimiento

import android.app.Activity
import android.app.DatePickerDialog
import android.content.DialogInterface
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.contract.ActivityResultContracts
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.data.model.Mantenimiento
import com.example.tallerelectricojesusarechiga.databinding.ActivityMantenimientoFormBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.clientes.ClienteFormActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor
import java.util.Calendar

/**
 * Programa el mantenimiento preventivo de cualquier equipo: cada cuánto, cuándo fue
 * el último y cuándo toca el siguiente, con las tareas que incluye el servicio.
 */
class MantenimientoFormActivity : BaseActivity() {

    private lateinit var b: ActivityMantenimientoFormBinding
    private var mant = Mantenimiento()
    private var clientes: List<Cliente> = emptyList()
    private var cliente: Cliente? = null
    private var ultimo = 0L
    private val proximo = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 10); set(Calendar.MINUTE, 0)
    }
    private var meses = 6

    /** Si el usuario ya eligió la frecuencia a mano, al cambiar el aparato no se pisa. */
    private var frecuenciaManual = false

    private val nuevoCliente = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val id = r.data?.getStringExtra(Extras.ID)
        if (r.resultCode == Activity.RESULT_OK && id != null) cargarClientes(id)
        else b.txtCliente.elegir(cliente?.nombre ?: "")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityMantenimientoFormBinding.inflate(layoutInflater)
        val id = intent.getStringExtra(Extras.ID)
        montar(b.root, getString(if (id == null) R.string.mant_nuevo else R.string.mant_editar))

        b.txtZona.opciones(resources.getStringArray(R.array.zonas).toList())
        b.txtAparato.opciones(resources.getStringArray(R.array.tipos_aparato).toList())
        b.txtMarca.opciones(resources.getStringArray(R.array.marcas).toList())
        b.txtFrecuencia.opciones(Plantillas.opcionesFrecuencia(this))
        pintarFrecuencia()
        pintarFechas()

        b.txtCliente.setOnItemClickListener { _, _, pos, _ ->
            if (pos == 0) nuevoCliente.launch(Intent(this, ClienteFormActivity::class.java))
            else elegirCliente(clientes[pos - 1])
        }
        b.txtAparato.setOnItemClickListener { _, _, _, _ -> aparatoElegido() }
        b.txtAparato.setOnFocusChangeListener { _, foco -> if (!foco) aparatoElegido() }
        b.txtFrecuencia.setOnItemClickListener { _, _, pos, _ ->
            meses = Plantillas.mesesFrecuencia(this)[pos]
            frecuenciaManual = true
            recalcularProximo()
        }
        b.btnUltimo.setOnClickListener { elegirUltimo() }
        b.btnProximo.setOnClickListener { elegirProximo() }
        b.btnPlantilla.setOnClickListener {
            val aparato = b.txtAparato.valor
            if (aparato.isEmpty()) b.campoTxtAparato.error = getString(R.string.mant_elige_aparato)
            else b.txtTareas.setText(Plantillas.tareas(this, aparato))
        }
        b.btnGuardar.setOnClickListener { guardar() }

        lanzar {
            if (id != null) Repositorio.mantenimiento(id)?.let { pintar(it) }
            else intent.getStringExtra(Extras.ORDEN_ID)?.let { desdeOrden(it) }
            cargarClientes(intent.getStringExtra(Extras.CLIENTE_ID) ?: mant.clienteId)
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (intent.hasExtra(Extras.ID)) menuInflater.inflate(R.menu.menu_form, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_eliminar) {
            confirmarEliminar { lanzar { Repositorio.borrarMantenimiento(mant.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun pintar(m: Mantenimiento) {
        mant = m
        b.txtTelefono.setText(m.telefono)
        b.txtDireccion.setText(m.direccion)
        b.txtZona.elegir(m.zona)
        b.txtAparato.elegir(m.aparato)
        b.txtMarca.elegir(m.marca)
        b.txtModelo.setText(m.modelo)
        b.txtSerie.setText(m.serie)
        b.txtUbicacion.setText(m.ubicacion)
        b.txtTareas.setText(m.tareas)
        b.txtPrecio.setText(Formatos.editable(m.precio))
        b.txtNotas.setText(m.notas)
        b.switchActivo.isChecked = m.activo
        meses = m.frecuenciaMeses
        ultimo = m.ultimo
        proximo.timeInMillis = m.proximo
        frecuenciaManual = true
        pintarFrecuencia()
        pintarFechas()
    }

    /** Desde una orden reparada: mismo equipo y el primer servicio a la frecuencia sugerida. */
    private suspend fun desdeOrden(ordenId: String) {
        val o = Repositorio.orden(ordenId) ?: return
        mant.ordenId = o.id
        mant.clienteId = o.clienteId
        b.txtAparato.elegir(o.aparato)
        b.txtMarca.elegir(o.marca)
        b.txtModelo.setText(o.modelo)
        b.txtSerie.setText(o.serie)
        if (o.domicilio) b.txtDireccion.setText(o.direccion)
        aparatoElegido()
        proximo.timeInMillis = Mantenimiento.sumarMeses(System.currentTimeMillis(), meses)
        proximo.set(Calendar.HOUR_OF_DAY, 10); proximo.set(Calendar.MINUTE, 0)
        pintarFechas()
    }

    private fun aparatoElegido() {
        val aparato = b.txtAparato.valor
        if (aparato.isEmpty()) return
        b.campoTxtAparato.error = null
        if (!frecuenciaManual) {
            meses = Plantillas.meses(aparato)
            pintarFrecuencia()
            recalcularProximo()
        }
        if (b.txtTareas.valor.isEmpty()) b.txtTareas.setText(Plantillas.tareas(this, aparato))
    }

    private fun recalcularProximo() {
        if (ultimo <= 0L) return
        val hora = proximo.get(Calendar.HOUR_OF_DAY)
        val min = proximo.get(Calendar.MINUTE)
        proximo.timeInMillis = Mantenimiento.sumarMeses(ultimo, meses)
        proximo.set(Calendar.HOUR_OF_DAY, hora); proximo.set(Calendar.MINUTE, min)
        pintarFechas()
    }

    private fun elegirUltimo() {
        val c = Calendar.getInstance().apply { if (ultimo > 0) timeInMillis = ultimo }
        val dialogo = DatePickerDialog(this, { _, y, m, d ->
            ultimo = Calendar.getInstance().apply { set(y, m, d, 12, 0, 0) }.timeInMillis
            recalcularProximo()
            pintarFechas()
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH))
        dialogo.datePicker.maxDate = System.currentTimeMillis()
        dialogo.setButton(DialogInterface.BUTTON_NEUTRAL, getString(R.string.mant_sin_registro)) { _, _ ->
            ultimo = 0
            pintarFechas()
        }
        dialogo.show()
    }

    private fun elegirProximo() {
        DatePickerDialog(this, { _, y, m, d ->
            proximo.set(y, m, d)
            pintarFechas()
        }, proximo.get(Calendar.YEAR), proximo.get(Calendar.MONTH), proximo.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun pintarFrecuencia() {
        b.txtFrecuencia.elegir(Plantillas.textoFrecuencia(this, meses))
    }

    private fun pintarFechas() {
        b.btnUltimo.text = if (ultimo > 0) getString(R.string.mant_ultimo_boton, Formatos.fecha(ultimo)) else getString(R.string.mant_nunca)
        b.btnProximo.text = getString(R.string.mant_proximo_boton, Formatos.fecha(proximo.timeInMillis))
    }

    private fun cargarClientes(seleccionar: String?) = lanzar {
        clientes = Repositorio.clientes()
        b.txtCliente.opciones(listOf(getString(R.string.orden_cliente_nuevo)) + clientes.map { it.nombre })
        clientes.firstOrNull { it.id == seleccionar }?.let { elegirCliente(it, rellenar = mant.telefono.isEmpty()) }
    }

    private fun elegirCliente(c: Cliente, rellenar: Boolean = true) {
        cliente = c
        b.txtCliente.elegir(c.nombre)
        b.campoTxtCliente.error = null
        if (rellenar) {
            b.txtTelefono.setText(c.telefono)
            if (b.txtDireccion.valor.isEmpty()) b.txtDireccion.setText(c.direccion)
            b.txtZona.elegir(c.zona)
        }
    }

    private fun guardar() {
        val c = cliente
        if (c == null) {
            b.campoTxtCliente.error = getString(R.string.orden_elige_cliente)
            b.scroll.smoothScrollTo(0, 0)
            return
        }
        if (b.txtAparato.valor.isEmpty()) {
            b.campoTxtAparato.error = getString(R.string.mant_elige_aparato)
            return
        }
        mant.clienteId = c.id
        mant.clienteNombre = c.nombre
        mant.telefono = Formatos.digitos(b.txtTelefono.valor)
        mant.direccion = b.txtDireccion.valor
        mant.zona = b.txtZona.valor
        mant.aparato = b.txtAparato.valor
        mant.marca = b.txtMarca.valor
        mant.modelo = b.txtModelo.valor
        mant.serie = b.txtSerie.valor
        mant.ubicacion = b.txtUbicacion.valor
        mant.frecuenciaMeses = meses
        mant.ultimo = ultimo
        mant.proximo = proximo.timeInMillis
        mant.tareas = b.txtTareas.valor
        mant.precio = Formatos.numero(b.txtPrecio.valor)
        mant.notas = b.txtNotas.valor
        mant.activo = b.switchActivo.isChecked

        b.btnGuardar.isEnabled = false
        lanzar {
            try {
                avisoGuardado(Repositorio.guardarMantenimiento(mant))
                setResult(Activity.RESULT_OK, Intent().putExtra(Extras.ID, mant.id))
                finish()
            } finally {
                b.btnGuardar.isEnabled = true
            }
        }
    }
}
