package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import androidx.annotation.PluralsRes
import androidx.annotation.StringRes
import androidx.core.content.ContextCompat
import androidx.core.graphics.Insets
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cita
import com.example.tallerelectricojesusarechiga.data.model.EstadoMantenimiento
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.databinding.ActivityMainBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemAccionBinding
import com.example.tallerelectricojesusarechiga.ui.agenda.AgendaActivity
import com.example.tallerelectricojesusarechiga.ui.agenda.CitaFormActivity
import com.example.tallerelectricojesusarechiga.ui.cobros.PagoFormActivity
import com.example.tallerelectricojesusarechiga.ui.inventario.InventarioActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientoFormActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientosActivity
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenFormActivity
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenesActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.agregarFila
import com.example.tallerelectricojesusarechiga.util.estado
import kotlinx.coroutines.async

/** Inicio: lo que más se hace en el día, lo que está pendiente y las citas de hoy. */
class MainActivity : BaseActivity() {

    private lateinit var b: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityMainBinding.inflate(layoutInflater)
        montar(b.root)
        montarNavegacion(b.navegacion, R.id.nav_inicio)

        accion(b.accOrden, R.drawable.ic_assignment, R.string.accion_orden, R.string.accion_orden_desc, OrdenFormActivity::class.java)
        accion(b.accCita, R.drawable.ic_event, R.string.accion_cita, R.string.accion_cita_desc, CitaFormActivity::class.java)
        accion(b.accCobro, R.drawable.ic_payments, R.string.accion_cobro, R.string.accion_cobro_desc, PagoFormActivity::class.java)
        accion(b.accMantenimiento, R.drawable.ic_build, R.string.accion_mantenimiento, R.string.accion_mantenimiento_desc, MantenimientoFormActivity::class.java)

        b.refresh.setColorSchemeResources(R.color.azul_marca)
        b.refresh.setOnRefreshListener { cargar() }
    }

    override fun onResume() {
        super.onResume()
        if (sinAcceso) return
        val nombre = Sesion.nombre.substringBefore(' ')
        b.txtSaludo.text = if (nombre.isBlank()) getString(R.string.app_name) else getString(R.string.inicio_hola, nombre)
        b.txtFecha.text = Formatos.dia(System.currentTimeMillis()).replaceFirstChar { it.uppercase() }
        cargar()
    }

    override fun aplicarInsets(root: View, appBar: View?, barras: Insets, teclado: Int) {
        // La foto del encabezado llega hasta arriba, detrás de la barra de estado
        root.updatePadding(left = barras.left, right = barras.right, bottom = barras.bottom)
    }

    private fun cargar() {
        b.refresh.isRefreshing = true
        lanzar {
            try {
                val ordenes = async { Repositorio.ordenes() }
                val citas = async { Repositorio.citas() }
                val refacciones = async { Repositorio.refacciones() }
                val mantenimientos = async { Repositorio.mantenimientos() }
                val o = ordenes.await()
                val citasHoy = citas.await().filter { Formatos.esHoy(it.fecha) && it.estadoEnum.pendiente }

                b.contPendientes.removeAllViews()
                pendiente(o.count { it.estadoEnum == EstadoOrden.LISTO }, R.plurals.pend_listos, R.drawable.ic_check,
                    R.color.estado_listo, OrdenesActivity::class.java, EstadoOrden.LISTO.clave)
                pendiente(o.count { it.activa && it.estadoEnum != EstadoOrden.LISTO }, R.plurals.pend_ordenes, R.drawable.ic_assignment,
                    R.color.azul_marca, OrdenesActivity::class.java, "activas")
                val porAtender = mantenimientos.await().count {
                    it.estado().let { e -> e == EstadoMantenimiento.VENCIDO || e == EstadoMantenimiento.ESTA_SEMANA }
                }
                pendiente(porAtender, R.plurals.pend_mantenimientos, R.drawable.ic_build,
                    R.color.aviso, MantenimientosActivity::class.java, "atender")
                pendiente(refacciones.await().count { it.porPedir }, R.plurals.pend_refacciones, R.drawable.ic_inventory,
                    R.color.error, InventarioActivity::class.java, "pedir")
                b.txtTodoAlDia.isVisible = b.contPendientes.childCount == 0

                pintarCitas(citasHoy)
                mostrarConexion(b.txtConexion)
                // Si dieron de baja a este técnico, se cierra la sesión y se borran los datos
                val acceso = Sesion.comprobar()
                if (acceso == Sesion.Acceso.REVOCADO || acceso == Sesion.Acceso.SIN_SESION) {
                    aviso(if (acceso == Sesion.Acceso.REVOCADO) R.string.login_revocada else R.string.login_vencida)
                    pedirSesion()
                }
            } finally {
                b.refresh.isRefreshing = false
            }
        }
    }

    private fun pintarCitas(citas: List<Cita>) {
        b.contCitas.removeAllViews()
        b.txtSinCitas.isVisible = citas.isEmpty()
        citas.forEach { c ->
            val f = b.contCitas.agregarFila(this)
            f.root.setCardBackgroundColor(ContextCompat.getColor(this, R.color.superficie))
            f.icono.setImageResource(R.drawable.ic_event)
            f.txtTitulo.text = getString(R.string.cita_renglon, Formatos.hora(c.fecha), c.clienteNombre)
            f.txtSubtitulo.text = c.motivo
            f.txtDetalle.text = listOf(c.direccion, c.zona).filter { it.isNotBlank() }.joinToString(" · ")
            f.txtDetalle.isVisible = f.txtDetalle.text.isNotBlank()
            f.txtEstado.estado(c.estadoEnum.etiqueta, c.estadoEnum.color)
            f.txtExtra.isVisible = false
            f.root.setOnClickListener {
                startActivity(Intent(this, AgendaActivity::class.java).putExtra(ListaActivity.EXTRA_FILTRO, "hoy"))
            }
        }
    }

    private fun accion(a: ItemAccionBinding, @DrawableRes icono: Int, @StringRes titulo: Int, @StringRes desc: Int, destino: Class<*>) {
        a.icono.setImageResource(icono)
        a.txtTitulo.setText(titulo)
        a.txtDesc.setText(desc)
        a.root.setOnClickListener { startActivity(Intent(this, destino)) }
    }

    /** Renglón "3 equipos listos para entregar"; si no hay ninguno, no se muestra. */
    private fun pendiente(n: Int, @PluralsRes texto: Int, @DrawableRes icono: Int, @ColorRes color: Int, destino: Class<*>, filtro: String) {
        if (n == 0) return
        val f = b.contPendientes.agregarFila(this)
        f.root.setCardBackgroundColor(ContextCompat.getColor(this, R.color.superficie))
        f.icono.setImageResource(icono)
        f.txtTitulo.text = resources.getQuantityString(texto, n)
        f.txtSubtitulo.isVisible = false
        f.txtDetalle.isVisible = false
        f.txtExtra.isVisible = false
        f.txtEstado.estado(n.toString(), color)
        f.txtEstado.textSize = 16f
        f.root.contentDescription = "$n ${f.txtTitulo.text}"
        f.root.setOnClickListener {
            startActivity(Intent(this, destino).putExtra(ListaActivity.EXTRA_FILTRO, filtro))
        }
    }
}
