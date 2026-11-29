package com.example.tallerelectricojesusarechiga.ui

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.graphics.Insets
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Acceso
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.EstadoMantenimiento
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.databinding.ActivityMainBinding
import com.example.tallerelectricojesusarechiga.databinding.DialogCambiarPinBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemModuloBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemStatBinding
import com.example.tallerelectricojesusarechiga.ui.acerca.AcercaActivity
import com.example.tallerelectricojesusarechiga.ui.agenda.AgendaActivity
import com.example.tallerelectricojesusarechiga.ui.clientes.ClientesActivity
import com.example.tallerelectricojesusarechiga.ui.cobros.PagosActivity
import com.example.tallerelectricojesusarechiga.ui.cotizaciones.CotizacionesActivity
import com.example.tallerelectricojesusarechiga.ui.inventario.InventarioActivity
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientosActivity
import com.example.tallerelectricojesusarechiga.ui.ordenes.OrdenesActivity
import com.example.tallerelectricojesusarechiga.ui.portal.PortalActivity
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.Preferencias
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.async

/** Tablero del taller: indicadores del día y acceso a cada módulo. */
class MainActivity : BaseActivity() {

    private lateinit var b: ActivityMainBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityMainBinding.inflate(layoutInflater)
        montar(b.root)

        b.txtFecha.text = Formatos.diaLargo(System.currentTimeMillis()).replaceFirstChar { it.uppercase() }

        modulo(b.modOrdenes, R.drawable.ic_assignment, R.string.modulo_ordenes, R.string.modulo_ordenes_desc, OrdenesActivity::class.java)
        modulo(b.modClientes, R.drawable.ic_people, R.string.modulo_clientes, R.string.modulo_clientes_desc, ClientesActivity::class.java)
        modulo(b.modAgenda, R.drawable.ic_event, R.string.modulo_agenda, R.string.modulo_agenda_desc, AgendaActivity::class.java)
        modulo(b.modMantenimiento, R.drawable.ic_build, R.string.modulo_mantenimiento, R.string.modulo_mantenimiento_desc, MantenimientosActivity::class.java)
        modulo(b.modInventario, R.drawable.ic_inventory, R.string.modulo_inventario, R.string.modulo_inventario_desc, InventarioActivity::class.java)
        modulo(b.modCotizaciones, R.drawable.ic_receipt, R.string.modulo_cotizaciones, R.string.modulo_cotizaciones_desc, CotizacionesActivity::class.java)
        modulo(b.modCobros, R.drawable.ic_payments, R.string.modulo_cobros, R.string.modulo_cobros_desc, PagosActivity::class.java)
        modulo(b.modPortal, R.drawable.ic_search, R.string.modulo_portal, R.string.modulo_portal_desc, PortalActivity::class.java)
        modulo(b.modAcerca, R.drawable.ic_info, R.string.modulo_acerca, R.string.modulo_acerca_desc, AcercaActivity::class.java)

        stat(b.statOrdenes, R.string.stat_ordenes_activas, OrdenesActivity::class.java, "activas")
        stat(b.statCitas, R.string.stat_citas_hoy, AgendaActivity::class.java, "hoy")
        stat(b.statListos, R.string.stat_listos, OrdenesActivity::class.java, EstadoOrden.LISTO.clave)
        stat(b.statRefacciones, R.string.stat_refacciones_bajas, InventarioActivity::class.java, "pedir")

        b.txtAvisoMant.setOnClickListener {
            startActivity(Intent(this, MantenimientosActivity::class.java).putExtra(ListaActivity.EXTRA_FILTRO, "atender"))
        }
        b.cardPromo.setOnClickListener { startActivity(Intent(this, AcercaActivity::class.java)) }
        b.root.setColorSchemeResources(R.color.azul_marca)
        b.root.setOnRefreshListener { cargar() }
        b.btnSync.setOnClickListener {
            lanzar {
                val ok = Repositorio.sincronizar()
                aviso(if (ok) R.string.sincronizado else R.string.guardado_offline)
                cargar()
            }
        }
        b.btnPin.setOnClickListener { cambiarPin() }
        b.btnSalir.setOnClickListener {
            // Bloquea el teléfono: para volver a entrar se pide el PIN
            Acceso.bloquear(this)
            Preferencias.guardarModo(this, null)
            startActivity(Intent(this, BienvenidaActivity::class.java))
            finish()
        }
    }

    override fun onResume() {
        super.onResume()
        cargar()
    }

    override fun aplicarInsets(root: View, appBar: View?, barras: Insets, teclado: Int) {
        // La foto del encabezado llega hasta arriba, detrás de la barra de estado
        b.barraSuperior.updatePadding(top = barras.top)
        b.scroll.updatePadding(left = barras.left, right = barras.right, bottom = barras.bottom)
    }

    private fun cargar() {
        b.root.isRefreshing = true
        lanzar {
            try {
                val ordenes = async { Repositorio.ordenes() }
                val citas = async { Repositorio.citas() }
                val refacciones = async { Repositorio.refacciones() }
                val mantenimientos = async { Repositorio.mantenimientos() }
                val o = ordenes.await()
                b.statOrdenes.txtValor.text = o.count { it.activa }.toString()
                b.statListos.txtValor.text = o.count { it.estadoEnum == EstadoOrden.LISTO }.toString()
                b.statCitas.txtValor.text = citas.await()
                    .count { Formatos.esHoy(it.fecha) && it.estadoEnum.pendiente }.toString()
                b.statRefacciones.txtValor.text = refacciones.await().count { it.porPedir }.toString()
                val porAtender = mantenimientos.await().count {
                    it.estado().let { e -> e == EstadoMantenimiento.VENCIDO || e == EstadoMantenimiento.ESTA_SEMANA }
                }
                b.txtAvisoMant.isVisible = porAtender > 0
                b.txtAvisoMant.text = getString(R.string.mant_aviso_tablero, porAtender)
                mostrarConexion(b.txtConexion)
                // Si otro técnico cambió el PIN, este teléfono lo vuelve a pedir
                if (!Acceso.refrescar(this@MainActivity)) {
                    startActivity(PinActivity.intent(this@MainActivity))
                    finish()
                }
            } finally {
                b.root.isRefreshing = false
            }
        }
    }

    /** Cambia el PIN de técnicos para todo el taller. */
    private fun cambiarPin() {
        val d = DialogCambiarPinBinding.inflate(layoutInflater)
        val dialogo = MaterialAlertDialogBuilder(this)
            .setTitle(R.string.pin_cambiar)
            .setView(d.root)
            .setPositiveButton(R.string.guardar, null)
            .setNegativeButton(R.string.cancelar, null)
            .create()
        dialogo.setOnShowListener {
            dialogo.getButton(android.content.DialogInterface.BUTTON_POSITIVE).setOnClickListener {
                d.campoTxtActual.error = null
                d.campoTxtNuevo.error = null
                d.campoTxtConfirmar.error = null
                val nuevo = d.txtNuevo.valor
                when {
                    d.txtActual.valor.length !in 4..6 -> { d.campoTxtActual.error = getString(R.string.pin_corto); return@setOnClickListener }
                    nuevo.length !in 4..6 || !nuevo.all { it.isDigit() } -> { d.campoTxtNuevo.error = getString(R.string.pin_corto); return@setOnClickListener }
                    nuevo != d.txtConfirmar.valor -> { d.campoTxtConfirmar.error = getString(R.string.pin_no_coincide); return@setOnClickListener }
                }
                lanzar {
                    if (Acceso.cambiar(this@MainActivity, d.txtActual.valor, nuevo)) {
                        aviso(R.string.pin_cambiado)
                        dialogo.dismiss()
                    } else {
                        d.campoTxtActual.error = getString(R.string.pin_actual_mal)
                    }
                }
            }
        }
        dialogo.show()
    }

    private fun modulo(m: ItemModuloBinding, @DrawableRes icono: Int, @StringRes titulo: Int, @StringRes desc: Int, destino: Class<*>) {
        m.icono.setImageResource(icono)
        m.txtTitulo.setText(titulo)
        m.txtDesc.setText(desc)
        m.root.setOnClickListener { startActivity(Intent(this, destino)) }
    }

    private fun stat(s: ItemStatBinding, @StringRes etiqueta: Int, destino: Class<*>, filtro: String) {
        s.txtEtiqueta.setText(etiqueta)
        s.root.setOnClickListener {
            startActivity(Intent(this, destino).putExtra(ListaActivity.EXTRA_FILTRO, filtro))
        }
    }
}
