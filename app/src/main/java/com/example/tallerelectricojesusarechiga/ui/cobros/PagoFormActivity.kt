package com.example.tallerelectricojesusarechiga.ui.cobros

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.EstadoCotizacion
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.data.model.Pago
import com.example.tallerelectricojesusarechiga.databinding.ActivityPagoFormBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.ReciboPdf
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Registro de cobro y generación del comprobante PDF. */
class PagoFormActivity : BaseActivity() {

    private lateinit var b: ActivityPagoFormBinding
    private var pago = Pago()
    private var ordenes: List<Orden> = emptyList()
    private val editando get() = intent.hasExtra(Extras.ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityPagoFormBinding.inflate(layoutInflater)
        montar(b.root, getString(R.string.pago_nuevo))

        val metodos = resources.getStringArray(R.array.metodos_pago).toList()
        b.txtMetodo.opciones(metodos)
        b.txtMetodo.elegir(metodos.first())
        b.campoTxtRfc.isVisible = false
        b.switchFactura.setOnCheckedChangeListener { _, marcado -> b.campoTxtRfc.isVisible = marcado }
        b.txtOrden.setOnItemClickListener { _, _, pos, _ -> ordenElegida(ordenes[pos]) }
        b.btnGuardar.setOnClickListener { guardar(recibo = false) }
        b.btnRecibo.setOnClickListener { guardar(recibo = true) }

        lanzar {
            intent.getStringExtra(Extras.ID)?.let { id ->
                Repositorio.pago(id)?.let { p ->
                    pago = p
                    titulo(p.folio)
                    b.txtConcepto.setText(p.concepto)
                    b.txtMonto.setText(Formatos.editable(p.monto))
                    b.txtMetodo.elegir(p.metodo)
                    b.txtReferencia.setText(p.referencia)
                    b.switchFactura.isChecked = p.factura
                    b.txtRfc.setText(p.rfc)
                }
            }
            ordenes = Repositorio.ordenes()
            b.txtOrden.opciones(ordenes.map { etiqueta(it) })
            val ordenId = intent.getStringExtra(Extras.ORDEN_ID) ?: pago.ordenId
            ordenes.firstOrNull { it.id == ordenId }?.let {
                b.txtOrden.elegir(etiqueta(it))
                ordenElegida(it)
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (editando) menuInflater.inflate(R.menu.menu_form, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_eliminar) {
            confirmarEliminar { lanzar { Repositorio.borrarPago(pago.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun etiqueta(o: Orden) = "${o.folio} · ${o.clienteNombre} · ${o.equipo}"

    /** Sugiere concepto y el saldo pendiente según las cotizaciones aprobadas. */
    private fun ordenElegida(o: Orden) = lanzar {
        b.campoTxtOrden.error = null
        if (b.txtConcepto.valor.isEmpty()) b.txtConcepto.setText(getString(R.string.pago_concepto_default, o.equipo))
        val aprobado = Repositorio.cotizaciones()
            .filter { it.ordenId == o.id && it.estadoEnum == EstadoCotizacion.APROBADA }.sumOf { it.total }
        val pagado = Repositorio.pagos().filter { it.ordenId == o.id && it.id != pago.id }.sumOf { it.monto }
        val saldo = (aprobado - pagado).coerceAtLeast(0.0)
        b.txtSaldoSugerido.isVisible = aprobado > 0
        b.txtSaldoSugerido.text = getString(R.string.pago_saldo_sugerido, Formatos.dinero(saldo))
        if (!editando && b.txtMonto.valor.isEmpty() && saldo > 0) b.txtMonto.setText(Formatos.editable(saldo))
    }

    private fun guardar(recibo: Boolean) {
        val orden = ordenes.firstOrNull { etiqueta(it) == b.txtOrden.valor }
        var ok = true
        if (orden == null) { b.campoTxtOrden.error = getString(R.string.cotizacion_requiere_orden); ok = false }
        if (Formatos.numero(b.txtMonto.valor) <= 0) { b.campoTxtMonto.error = getString(R.string.campo_obligatorio); ok = false }
        if (!ok || orden == null) return

        pago.ordenId = orden.id
        pago.ordenFolio = orden.folio
        pago.clienteNombre = orden.clienteNombre
        pago.telefono = orden.clienteTelefono
        pago.concepto = b.txtConcepto.valor.ifBlank { getString(R.string.pago_concepto_default, orden.equipo) }
        pago.monto = Formatos.numero(b.txtMonto.valor)
        pago.metodo = b.txtMetodo.valor
        pago.referencia = b.txtReferencia.valor
        pago.factura = b.switchFactura.isChecked
        pago.rfc = if (pago.factura) b.txtRfc.valor.uppercase() else ""

        b.btnGuardar.isEnabled = false
        b.btnRecibo.isEnabled = false
        lanzar {
            try {
                avisoGuardado(Repositorio.guardarPago(pago))
                titulo(pago.folio)
                if (recibo) {
                    val archivo = withContext(Dispatchers.IO) { ReciboPdf.generar(this@PagoFormActivity, pago) }
                    ReciboPdf.compartir(
                        this@PagoFormActivity, archivo,
                        getString(R.string.msg_recibo, pago.clienteNombre, pago.folio, Formatos.dinero(pago.monto))
                    )
                } else finish()
            } finally {
                b.btnGuardar.isEnabled = true
                b.btnRecibo.isEnabled = true
            }
        }
    }
}
