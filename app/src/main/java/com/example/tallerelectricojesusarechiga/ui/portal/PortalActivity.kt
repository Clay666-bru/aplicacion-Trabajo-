package com.example.tallerelectricojesusarechiga.ui.portal

import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.text.InputFilter
import android.view.Menu
import android.view.MenuItem
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Mantenimiento
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.Plantillas
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.databinding.ActivityPortalBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemHistorialBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.BienvenidaActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.Preferencias
import com.example.tallerelectricojesusarechiga.util.agregarFila
import com.example.tallerelectricojesusarechiga.util.estado
import com.example.tallerelectricojesusarechiga.util.valor

/**
 * Portal del cliente: con su folio y los últimos 4 dígitos de su teléfono
 * consulta el estatus del equipo y sus garantías sin tener que llamar.
 */
class PortalActivity : BaseActivity() {

    override val soloTecnicos = false

    private lateinit var b: ActivityPortalBinding
    private var folioActual = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        b = ActivityPortalBinding.inflate(layoutInflater)
        montar(b.root, getString(R.string.portal_titulo), atras = !esModoCliente())

        b.txtTelefono.filters = arrayOf(InputFilter.LengthFilter(4))
        b.cardResultado.isVisible = false
        b.cardEquipos.isVisible = false
        b.btnConsultar.setOnClickListener { consultar() }
        b.btnContactar.setOnClickListener {
            val mensaje = if (folioActual.isEmpty()) getString(R.string.acerca_mensaje)
            else getString(R.string.portal_mensaje, folioActual)
            Contacto.whatsapp(this, getString(R.string.taller_telefono), mensaje)
        }
    }

    private fun esModoCliente() = Preferencias.modo(this) == Preferencias.MODO_CLIENTE && isTaskRoot

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (Preferencias.modo(this) == Preferencias.MODO_CLIENTE) menuInflater.inflate(R.menu.menu_portal, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_cambiar_modo) {
            Preferencias.guardarModo(this, null)
            startActivity(Intent(this, BienvenidaActivity::class.java))
            finish()
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun consultar() {
        val folio = b.txtFolio.valor.uppercase()
        val ultimos = Formatos.digitos(b.txtTelefono.valor)
        b.campoTxtFolio.error = null
        if (folio.isEmpty()) { b.campoTxtFolio.error = getString(R.string.campo_obligatorio); return }
        if (ultimos.length != 4) { b.campoTxtTelefono.error = getString(R.string.portal_telefono); return }
        b.campoTxtTelefono.error = null

        b.progreso.isVisible = true
        b.btnConsultar.isEnabled = false
        lanzar {
            try {
                val ordenes = Repositorio.ordenes()
                val orden = ordenes.firstOrNull {
                    it.folio.equals(folio, true) && Formatos.digitos(it.clienteTelefono).endsWith(ultimos)
                }
                if (orden == null) {
                    b.cardResultado.isVisible = false
                    b.cardEquipos.isVisible = false
                    b.cardMantenimientos.isVisible = false
                    b.campoTxtFolio.error = getString(R.string.portal_no_encontrado)
                    return@lanzar
                }
                folioActual = orden.folio
                mostrar(orden)
                val tel = Formatos.digitos(orden.clienteTelefono)
                mostrarEquipos(ordenes.filter { Formatos.digitos(it.clienteTelefono) == tel })
                mostrarMantenimientos(Repositorio.mantenimientos().filter {
                    it.activo && (it.clienteId == orden.clienteId || (tel.isNotEmpty() && Formatos.digitos(it.telefono) == tel))
                })
            } finally {
                b.progreso.isVisible = false
                b.btnConsultar.isEnabled = true
            }
        }
    }

    private fun mostrar(o: Orden) {
        b.cardResultado.isVisible = true
        b.txtFolioResultado.text = o.folio
        b.txtEstado.estado(o.estadoEnum.etiqueta, o.estadoEnum.color)
        b.txtEquipo.text = listOf(o.equipo, o.falla).filter { it.isNotBlank() }.joinToString("\n")

        val pasos = EstadoOrden.entries
        val paso = pasos.indexOf(o.estadoEnum)
        b.barraPasos.max = pasos.size - 1
        b.barraPasos.setProgressCompat(paso, true)
        b.barraPasos.setIndicatorColor(ContextCompat.getColor(this, o.estadoEnum.color))
        b.txtPasos.text = getString(R.string.portal_progreso, paso + 1, pasos.size)

        val (texto, color) = when {
            o.fechaEntrega == 0L -> getString(R.string.orden_garantia_pendiente, o.garantiaDias) to R.color.texto_secundario
            o.garantiaVigente -> getString(R.string.orden_garantia_vigente, Formatos.fecha(o.venceGarantia)) to R.color.exito
            else -> getString(R.string.orden_garantia_vencida, Formatos.fecha(o.venceGarantia)) to R.color.error
        }
        b.txtGarantia.text = texto
        b.txtGarantia.setTextColor(ContextCompat.getColor(this, color))

        b.contHistorial.removeAllViews()
        o.historial.asReversed().forEach { c ->
            val fila = ItemHistorialBinding.inflate(layoutInflater, b.contHistorial, true)
            val e = EstadoOrden.de(c.estado)
            fila.txtEstado.setText(e.etiqueta)
            fila.txtFecha.text = Formatos.fechaHora(c.fecha)
            fila.punto.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, e.color))
        }
    }

    /** Próximos mantenimientos preventivos de sus equipos. */
    private fun mostrarMantenimientos(lista: List<Mantenimiento>) {
        b.cardMantenimientos.isVisible = lista.isNotEmpty()
        b.contMantenimientos.removeAllViews()
        lista.forEach { m ->
            val f = b.contMantenimientos.agregarFila(this)
            val e = m.estado()
            f.icono.setImageResource(R.drawable.ic_build)
            f.txtTitulo.text = Plantillas.equipoConUbicacion(m)
            f.txtSubtitulo.text = getString(R.string.mant_proximo_boton, Formatos.fecha(m.proximo))
            f.txtDetalle.text = Plantillas.resumenTareas(this, m)
            f.txtEstado.estado(e.etiqueta, e.color)
            f.txtExtra.isVisible = false
        }
    }

    /** Todos los equipos del mismo cliente con su garantía. */
    private fun mostrarEquipos(lista: List<Orden>) {
        b.cardEquipos.isVisible = lista.size > 1
        b.contEquipos.removeAllViews()
        lista.forEach { o ->
            val f = b.contEquipos.agregarFila(this)
            f.icono.setImageResource(if (o.garantiaVigente) R.drawable.ic_shield else R.drawable.ic_assignment)
            f.txtTitulo.text = o.equipo
            f.txtSubtitulo.text = "${o.folio} · ${Formatos.fecha(o.fechaIngreso)}"
            f.txtDetalle.text = when {
                o.garantiaVigente -> getString(R.string.orden_garantia_vigente, Formatos.fecha(o.venceGarantia))
                o.fechaEntrega > 0 -> getString(R.string.orden_garantia_vencida, Formatos.fecha(o.venceGarantia))
                else -> o.falla
            }
            f.txtEstado.estado(o.estadoEnum.etiqueta, o.estadoEnum.color)
            f.txtExtra.isVisible = false
            f.root.setOnClickListener {
                folioActual = o.folio
                mostrar(o)
                b.scroll.post { b.scroll.smoothScrollTo(0, b.cardResultado.top) }
            }
        }
    }
}
