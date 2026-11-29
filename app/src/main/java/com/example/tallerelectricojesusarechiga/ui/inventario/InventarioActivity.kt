package com.example.tallerelectricojesusarechiga.ui.inventario

import android.content.Intent
import android.os.Bundle
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Refaccion
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.ListaActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.estado

/** Existencias en el taller y en la unidad móvil; qué falta o hay que pedir. */
class InventarioActivity : ListaActivity<Refaccion>() {

    override val titulo = R.string.inventario_titulo
    override val textoBoton = R.string.refaccion_nueva

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b.btnAccion.isVisible = true
        b.btnAccion.setText(R.string.inventario_lista_pedido)
        b.btnAccion.setIconResource(R.drawable.ic_share)
        b.btnAccion.setOnClickListener { compartirPedido() }
    }

    override fun filtros() = listOf(
        "todas" to getString(R.string.todos),
        "pedir" to getString(R.string.filtro_faltantes),
        "unidad" to getString(R.string.filtro_unidad_vacia)
    )

    override suspend fun cargar() = Repositorio.refacciones()

    override fun pasaFiltro(item: Refaccion, filtro: String) = when (filtro) {
        "pedir" -> item.porPedir
        "unidad" -> item.unidadVacia
        else -> true
    }

    override fun coincide(item: Refaccion, texto: String) =
        contiene(texto, item.nombre, item.codigo, item.compatible)

    override fun dibujar(item: Refaccion, v: ItemRegistroBinding) {
        v.icono.setImageResource(R.drawable.ic_inventory)
        v.txtTitulo.text = item.nombre
        v.txtSubtitulo.text = listOf(item.codigo, item.compatible).filter { it.isNotBlank() }.joinToString(" · ")
        v.txtDetalle.text = getString(R.string.refaccion_existencias, item.stockTaller, item.stockMovil, item.minimo)
        when {
            item.porPedir -> v.txtEstado.estado(R.string.refaccion_faltante, R.color.estado_cancelado)
            item.unidadVacia -> v.txtEstado.estado(R.string.refaccion_cargar_unidad, R.color.aviso)
        }
        v.txtExtra.text = Formatos.dinero(item.precio)
    }

    private fun compartirPedido() {
        val faltan = datos.filter { it.porPedir }
        if (faltan.isEmpty()) {
            aviso(R.string.inventario_pedido_vacio)
            return
        }
        val texto = buildString {
            appendLine(getString(R.string.inventario_pedido_titulo, Formatos.fecha(System.currentTimeMillis())))
            faltan.forEach {
                appendLine(getString(R.string.inventario_pedido_linea, it.nombre, it.codigo.ifBlank { "—" }, it.total, it.minimo))
            }
        }
        Contacto.compartirTexto(this, texto)
    }

    override fun abrir(item: Refaccion) {
        startActivity(Intent(this, RefaccionFormActivity::class.java).putExtra(Extras.ID, item.id))
    }

    override fun nuevo() {
        startActivity(Intent(this, RefaccionFormActivity::class.java))
    }
}
