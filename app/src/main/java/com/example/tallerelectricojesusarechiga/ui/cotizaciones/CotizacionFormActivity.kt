package com.example.tallerelectricojesusarechiga.ui.cotizaciones

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cotizacion
import com.example.tallerelectricojesusarechiga.data.model.EstadoCotizacion
import com.example.tallerelectricojesusarechiga.data.model.ItemCotizacion
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.data.model.Refaccion
import com.example.tallerelectricojesusarechiga.databinding.ActivityCotizacionFormBinding
import com.example.tallerelectricojesusarechiga.databinding.DialogLineaBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemCotizacionLineaBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Cotización rápida: mano de obra + refacciones del inventario, con envío para aprobación. */
class CotizacionFormActivity : BaseActivity() {

    private lateinit var b: ActivityCotizacionFormBinding
    private var cot = Cotizacion()
    private var ordenes: List<Orden> = emptyList()
    private var refacciones: List<Refaccion> = emptyList()
    private var estadoOriginal = EstadoCotizacion.PENDIENTE

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityCotizacionFormBinding.inflate(layoutInflater)
        montar(b.root, getString(R.string.cotizacion_nueva))
        b.grupoEstado.check(R.id.btnPendiente)

        b.txtManoObra.doAfterTextChanged { recalcular() }
        b.switchIva.setOnCheckedChangeListener { _, _ -> recalcular() }
        b.btnAgregarRefaccion.setOnClickListener { elegirRefaccion() }
        b.btnAgregarOtro.setOnClickListener { editarLinea(null, ItemCotizacion()) }
        b.btnGuardar.setOnClickListener { guardar(enviar = false) }
        b.btnEnviar.setOnClickListener { guardar(enviar = true) }

        lanzar {
            intent.getStringExtra(Extras.ID)?.let { id ->
                Repositorio.cotizacion(id)?.let { cot = it }
                titulo(getString(R.string.cotizacion_editar, cot.folio))
            }
            estadoOriginal = cot.estadoEnum
            ordenes = Repositorio.ordenes()
            refacciones = Repositorio.refacciones()
            b.txtOrden.opciones(ordenes.map { etiqueta(it) })
            val ordenId = intent.getStringExtra(Extras.ORDEN_ID) ?: cot.ordenId
            ordenes.firstOrNull { it.id == ordenId }?.let { b.txtOrden.elegir(etiqueta(it)) }
            b.txtManoObra.setText(Formatos.editable(cot.manoObra))
            b.switchIva.isChecked = cot.iva
            b.txtNotas.setText(cot.notas)
            b.grupoEstado.check(
                when (cot.estadoEnum) {
                    EstadoCotizacion.APROBADA -> R.id.btnAprobada
                    EstadoCotizacion.RECHAZADA -> R.id.btnRechazada
                    else -> R.id.btnPendiente
                }
            )
            pintarLineas()
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (intent.hasExtra(Extras.ID)) menuInflater.inflate(R.menu.menu_form, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_eliminar) {
            confirmarEliminar { lanzar { Repositorio.borrarCotizacion(cot.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun etiqueta(o: Orden) = "${o.folio} · ${o.clienteNombre} · ${o.equipo}"

    private fun pintarLineas() {
        b.contItems.removeAllViews()
        cot.items.forEach { item ->
            val f = ItemCotizacionLineaBinding.inflate(layoutInflater, b.contItems, true)
            f.txtDescripcion.text = item.descripcion
            f.txtCantidad.text = getString(R.string.cotizacion_linea, item.cantidad, Formatos.dinero(item.precio))
            f.txtImporte.text = Formatos.dinero(item.importe)
            f.btnQuitar.setOnClickListener {
                cot.items.remove(item)
                pintarLineas()
            }
            f.root.setOnClickListener { editarLinea(item, item) }
        }
        recalcular()
    }

    private fun recalcular() {
        cot.manoObra = Formatos.numero(b.txtManoObra.valor)
        cot.iva = b.switchIva.isChecked
        b.txtSubtotal.text = getString(R.string.cotizacion_subtotal, Formatos.dinero(cot.subtotal))
        b.txtIva.isVisible = cot.iva
        b.txtIva.text = getString(R.string.cotizacion_iva_monto, Formatos.dinero(cot.montoIva))
        b.txtTotal.text = getString(R.string.cotizacion_total, Formatos.dinero(cot.total))
    }

    private fun elegirRefaccion() {
        if (refacciones.isEmpty()) {
            aviso(R.string.sin_datos)
            return
        }
        val nombres = refacciones.map {
            "${it.nombre} · ${Formatos.dinero(it.precio)} (${getString(R.string.refaccion_existencias, it.stockTaller, it.stockMovil, it.minimo)})"
        }
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cotizacion_agregar_refaccion)
            .setItems(nombres.toTypedArray()) { _, i ->
                val r = refacciones[i]
                editarLinea(null, ItemCotizacion(r.id, r.nombre, 1, r.precio))
            }
            .show()
    }

    /** Agrega (original == null) o modifica una línea de la cotización. */
    private fun editarLinea(original: ItemCotizacion?, base: ItemCotizacion) {
        val v = DialogLineaBinding.inflate(layoutInflater)
        v.txtDescripcion.setText(base.descripcion)
        v.txtCantidad.setText(base.cantidad.toString())
        v.txtPrecio.setText(Formatos.editable(base.precio))
        MaterialAlertDialogBuilder(this)
            .setTitle(if (base.refaccionId.isNotEmpty()) R.string.cotizacion_agregar_refaccion else R.string.cotizacion_agregar_otro)
            .setView(v.root)
            .setPositiveButton(R.string.aceptar) { _, _ ->
                val linea = ItemCotizacion(
                    base.refaccionId,
                    v.txtDescripcion.valor.ifBlank { getString(R.string.cotizacion_refacciones) },
                    Formatos.entero(v.txtCantidad.valor).coerceAtLeast(1),
                    Formatos.numero(v.txtPrecio.valor)
                )
                val i = original?.let { cot.items.indexOf(it) } ?: -1
                if (i >= 0) cot.items[i] = linea else cot.items.add(linea)
                pintarLineas()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun guardar(enviar: Boolean) {
        val orden = ordenes.firstOrNull { etiqueta(it) == b.txtOrden.valor }
        if (orden == null) {
            b.campoTxtOrden.error = getString(R.string.cotizacion_requiere_orden)
            return
        }
        recalcular()
        if (cot.total <= 0.0) {
            aviso(R.string.cotizacion_vacia)
            return
        }
        cot.ordenId = orden.id
        cot.ordenFolio = orden.folio
        cot.equipo = orden.equipo
        cot.clienteNombre = orden.clienteNombre
        cot.telefono = orden.clienteTelefono
        cot.notas = b.txtNotas.valor
        val estado = when (b.grupoEstado.checkedButtonId) {
            R.id.btnAprobada -> EstadoCotizacion.APROBADA
            R.id.btnRechazada -> EstadoCotizacion.RECHAZADA
            else -> EstadoCotizacion.PENDIENTE
        }
        cot.estado = estado.clave

        lanzar {
            avisoGuardado(Repositorio.guardarCotizacion(cot))
            titulo(getString(R.string.cotizacion_editar, cot.folio))
            when {
                enviar -> {
                    Contacto.whatsapp(this@CotizacionFormActivity, cot.telefono, mensaje())
                }
                estado == EstadoCotizacion.APROBADA && estadoOriginal != EstadoCotizacion.APROBADA &&
                    !cot.inventarioDescontado && cot.items.any { it.refaccionId.isNotEmpty() } -> preguntarDescuento()
                else -> finish()
            }
            estadoOriginal = estado
        }
    }

    /** Al aprobarse, se pueden descontar las refacciones del taller o de la unidad móvil. */
    private fun preguntarDescuento() {
        val opciones = arrayOf(
            getString(R.string.cotizacion_descontar_taller),
            getString(R.string.cotizacion_descontar_unidad),
            getString(R.string.cotizacion_descontar_no)
        )
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.cotizacion_descontar_titulo)
            .setItems(opciones) { _, i ->
                if (i == 2) finish()
                else lanzar {
                    try { Repositorio.descontarInventario(cot, deUnidadMovil = i == 1) } finally { finish() }
                }
            }
            .setCancelable(false)
            .show()
    }

    private fun mensaje(): String {
        val lineas = mutableListOf<String>()
        if (cot.manoObra > 0) lineas += "• ${getString(R.string.cotizacion_mano_obra)}: ${Formatos.dinero(cot.manoObra)}"
        cot.items.forEach { lineas += "• ${it.descripcion} (${getString(R.string.cotizacion_linea, it.cantidad, Formatos.dinero(it.precio))}): ${Formatos.dinero(it.importe)}" }
        if (cot.iva) lineas += "• ${getString(R.string.cotizacion_iva_monto, Formatos.dinero(cot.montoIva))}"
        if (cot.notas.isNotBlank()) lineas += "\n${cot.notas}"
        return getString(R.string.msg_cotizacion, cot.clienteNombre, cot.folio, cot.equipo, lineas.joinToString("\n"), Formatos.dinero(cot.total))
    }
}
