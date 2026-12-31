package com.example.tallerelectricojesusarechiga.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.annotation.StringRes
import androidx.core.graphics.Insets
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.databinding.ActivityListaBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemRegistroBinding
import com.google.android.material.chip.Chip

/** Adaptador único para todas las listas: cada pantalla decide cómo dibujar su registro. */
class RegistroAdapter<T>(
    private val dibujar: (T, ItemRegistroBinding) -> Unit,
    private val alTocar: (T) -> Unit
) : RecyclerView.Adapter<RegistroAdapter.Fila>() {

    class Fila(val b: ItemRegistroBinding) : RecyclerView.ViewHolder(b.root)

    private var items: List<T> = emptyList()

    fun enviar(lista: List<T>) {
        items = lista
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Fila(ItemRegistroBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Fila, position: Int) {
        val item = items[position]
        holder.b.txtEstado.isVisible = false
        holder.b.txtExtra.isVisible = true
        holder.b.txtDetalle.isVisible = true
        dibujar(item, holder.b)
        holder.b.root.setOnClickListener { alTocar(item) }
    }
}

/**
 * Pantalla de lista genérica (búsqueda + filtros + jalar para actualizar + botón agregar).
 * La usan órdenes, clientes, agenda, inventario, cotizaciones y cobros.
 */
abstract class ListaActivity<T> : BaseActivity() {

    protected lateinit var b: ActivityListaBinding
    private lateinit var adapter: RegistroAdapter<T>
    protected var datos: List<T> = emptyList()
        private set
    protected var filtro: String = ""
        private set

    @get:StringRes
    protected abstract val titulo: Int

    @get:StringRes
    protected open val textoBoton: Int = R.string.agregar

    /** Filtros como (clave, etiqueta). El primero queda seleccionado. */
    protected open fun filtros(): List<Pair<String, String>> = emptyList()

    /** Botón de la barra de abajo que corresponde a esta pantalla (null = no lleva barra). */
    protected open val pestana: Int? = null

    protected abstract suspend fun cargar(): List<T>
    protected abstract fun dibujar(item: T, v: ItemRegistroBinding)
    protected abstract fun abrir(item: T)
    protected open fun nuevo() {}
    protected open fun coincide(item: T, texto: String): Boolean = true
    protected open fun pasaFiltro(item: T, filtro: String): Boolean = true
    protected open fun resumen(visibles: List<T>): String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityListaBinding.inflate(layoutInflater)
        montar(b.root, getString(titulo), atras = pestana == null)
        pestana?.let { montarNavegacion(b.navegacion, it) }
        b.navegacion.isVisible = pestana != null

        adapter = RegistroAdapter(::dibujar, ::abrir)
        b.lista.layoutManager = LinearLayoutManager(this)
        b.lista.adapter = adapter
        b.lista.addOnScrollListener(object : RecyclerView.OnScrollListener() {
            override fun onScrolled(rv: RecyclerView, dx: Int, dy: Int) {
                if (dy > 8) b.fab.shrink() else if (dy < -8) b.fab.extend()
            }
        })

        b.fab.setText(textoBoton)
        b.fab.setOnClickListener { nuevo() }
        b.refresh.setColorSchemeResources(R.color.azul_marca)
        b.refresh.setOnRefreshListener { recargar() }
        b.txtBuscar.doAfterTextChanged { aplicar() }

        val lista = filtros()
        b.scrollFiltros.isVisible = lista.isNotEmpty()
        val inicial = intent.getStringExtra(EXTRA_FILTRO)
        lista.forEachIndexed { i, (clave, etiqueta) ->
            val chip = layoutInflater.inflate(R.layout.chip_filtro, b.chipsFiltro, false) as Chip
            chip.id = ViewGroupIds.nuevo()
            chip.text = etiqueta
            chip.tag = clave
            b.chipsFiltro.addView(chip)
            if (clave == inicial || (inicial == null && i == 0)) chip.isChecked = true
        }
        if (b.chipsFiltro.checkedChipId == -1 && b.chipsFiltro.childCount > 0) {
            (b.chipsFiltro.getChildAt(0) as Chip).isChecked = true
        }
        filtro = b.chipsFiltro.findViewById<Chip>(b.chipsFiltro.checkedChipId)?.tag as? String ?: ""
        b.chipsFiltro.setOnCheckedStateChangeListener { grupo, ids ->
            filtro = ids.firstOrNull()?.let { grupo.findViewById<Chip>(it)?.tag as? String } ?: ""
            aplicar()
        }
    }

    override fun onResume() {
        super.onResume()
        recargar()
    }

    override fun aplicarInsets(root: View, appBar: View?, barras: Insets, teclado: Int) {
        super.aplicarInsets(root, appBar, barras, teclado)
        // Con el teclado abierto la barra estorba para ver los resultados
        b.navegacion.isVisible = pestana != null && teclado == 0
    }

    protected fun recargar() {
        b.refresh.isRefreshing = true
        lanzar {
            try {
                datos = cargar()
                aplicar()
                mostrarConexion(b.txtConexion)
            } finally {
                b.refresh.isRefreshing = false
            }
        }
    }

    protected fun aplicar() {
        val texto = b.txtBuscar.text?.toString()?.trim()?.lowercase().orEmpty()
        val visibles = datos.filter { pasaFiltro(it, filtro) && (texto.isEmpty() || coincide(it, texto)) }
        adapter.enviar(visibles)
        b.txtVacio.isVisible = visibles.isEmpty()
        b.txtVacio.setText(if (datos.isEmpty()) R.string.sin_datos else R.string.sin_resultados)
        val r = resumen(visibles)
        b.txtResumen.isVisible = r != null || b.btnAccion.isVisible
        b.txtResumen.text = r
    }

    /** Une textos ignorando vacíos, para buscar en varios campos a la vez. */
    protected fun contiene(texto: String, vararg campos: String) =
        campos.any { it.lowercase().contains(texto) }

    companion object {
        const val EXTRA_FILTRO = "filtro"
    }
}

/** Ids únicos para vistas creadas desde código (chips). */
object ViewGroupIds {
    fun nuevo(): Int = android.view.View.generateViewId()
}
