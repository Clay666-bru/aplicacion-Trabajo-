package com.example.tallerelectricojesusarechiga.ui.cobros

import android.content.Intent
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Pago
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado

/** Pagos en efectivo, transferencia o tarjeta, con su recibo. */
class PagosActivity : ListaActivity<Pago>() {

    override val titulo = R.string.cobros_titulo
    override val textoBoton = R.string.pago_nuevo

    override fun filtros() = listOf(
        "todos" to getString(R.string.todos),
        "hoy" to getString(R.string.hoy)
    ) + resources.getStringArray(R.array.metodos_pago).map { "metodo:$it" to it }

    override suspend fun cargar() = Repositorio.pagos()

    override fun pasaFiltro(item: Pago, filtro: String) = when {
        filtro == "hoy" -> Formatos.esHoy(item.fecha)
        filtro.startsWith("metodo:") -> item.metodo == filtro.removePrefix("metodo:")
        else -> true
    }

    override fun coincide(item: Pago, texto: String) =
        contiene(texto, item.folio, item.ordenFolio, item.clienteNombre, item.concepto, item.referencia)

    override fun resumen(visibles: List<Pago>): String =
        getString(R.string.cobros_total_hoy, Formatos.dinero(datos.filter { Formatos.esHoy(it.fecha) }.sumOf { it.monto }))

    override fun dibujar(item: Pago, v: ItemRegistroBinding) {
        v.icono.setImageResource(R.drawable.ic_payments)
        v.txtTitulo.text = "${item.folio} · ${item.clienteNombre}"
        v.txtSubtitulo.text = item.concepto
        v.txtDetalle.text = listOf(item.ordenFolio, Formatos.fechaHora(item.fecha)).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtEstado.estado(item.metodo, R.color.azul_marca)
        v.txtExtra.text = Formatos.dinero(item.monto)
    }

    override fun abrir(item: Pago) {
        startActivity(Intent(this, PagoFormActivity::class.java).putExtra(Extras.ID, item.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, PagoFormActivity::class.java))
    }
}
