package com.example.tallerelectricojesusarechiga.ui.clientes

import android.content.Intent
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.estado

/** Clientes con su número de reparaciones y garantías vigentes. */
class ClientesActivity : ListaActivity<Cliente>() {

    override val titulo = R.string.clientes_titulo
    override val pestana = R.id.nav_clientes
    override val textoBoton = R.string.cliente_nuevo
    private var ordenesPorCliente: Map<String, List<Orden>> = emptyMap()

    override fun filtros() = listOf(
        "todos" to getString(R.string.todos),
        "garantia" to getString(R.string.cliente_garantias)
    )

    override suspend fun cargar(): List<Cliente> {
        ordenesPorCliente = Repositorio.ordenes().groupBy { it.clienteId }
        return Repositorio.clientes()
    }

    private fun garantias(c: Cliente) = ordenesPorCliente[c.id].orEmpty().count { it.garantiaVigente }

    override fun pasaFiltro(item: Cliente, filtro: String) = filtro != "garantia" || garantias(item) > 0

    override fun coincide(item: Cliente, texto: String) =
        contiene(texto, item.nombre, item.telefono, item.direccion, item.zona, item.email)

    override fun dibujar(item: Cliente, v: ItemRegistroBinding) {
        v.icono.setImageResource(R.drawable.ic_person)
        v.txtTitulo.text = item.nombre
        v.txtSubtitulo.text = item.telefono
        v.txtDetalle.text = listOf(item.direccion, item.zona).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtDetalle.isVisible = v.txtDetalle.text.isNotBlank()
        val ordenes = ordenesPorCliente[item.id].orEmpty()
        val g = garantias(item)
        if (g > 0) v.txtEstado.estado(getString(R.string.cliente_garantias_conteo, g), R.color.estado_listo)
        v.txtExtra.text = getString(R.string.cliente_ordenes, ordenes.size)
    }

    override fun abrir(item: Cliente) {
        startActivity(Intent(this, ClienteDetalleActivity::class.java).putExtra(Extras.ID, item.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, ClienteFormActivity::class.java))
    }
}
