package com.example.tallerelectricojesusarechiga.ui.ordenes

import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.recyclerview.widget.GridLayoutManager
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.data.model.Evidencia
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.databinding.ActivityOrdenDetalleBinding
import com.example.tallerelectricojesusarechiga.databinding.DialogImagenBinding
import com.example.tallerelectricojesusarechiga.databinding.ItemHistorialBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.mantenimiento.MantenimientoFormActivity
import com.example.tallerelectricojesusarechiga.ui.cobros.PagoFormActivity
import com.example.tallerelectricojesusarechiga.ui.cotizaciones.CotizacionFormActivity
import com.example.tallerelectricojesusarechiga.ui.firma.FirmaActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.Imagenes
import com.example.tallerelectricojesusarechiga.util.agregarFila
import com.example.tallerelectricojesusarechiga.util.estado
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.chip.Chip
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Expediente completo de la orden: estado del servicio, diagnóstico, evidencias
 * antes/después, firma del cliente, cotizaciones y cobros.
 */
class OrdenDetalleActivity : BaseActivity() {

    private lateinit var b: ActivityOrdenDetalleBinding
    private lateinit var ordenId: String
    private var orden: Orden? = null
    private val evidencias = EvidenciaAdapter(::verEvidencia)
    private var ignorarChips = false
    private var tipoFoto = Evidencia.TIPO_ANTES
    private var uriFoto: Uri? = null

    private val tomarFoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = uriFoto
        if (ok && uri != null) subirFoto(uri)
    }

    private val elegirFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) subirFoto(uri)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityOrdenDetalleBinding.inflate(layoutInflater)
        ordenId = intent.getStringExtra(Extras.ID) ?: run { finish(); return }
        montar(b.root, getString(R.string.ordenes_titulo))

        b.listaEvidencias.layoutManager = GridLayoutManager(this, 3)
        b.listaEvidencias.adapter = evidencias

        EstadoOrden.entries.forEach { e ->
            val chip = layoutInflater.inflate(R.layout.chip_filtro, b.chipsEstado, false) as Chip
            chip.id = android.view.View.generateViewId()
            chip.setText(e.etiqueta)
            chip.tag = e
            chip.chipStrokeColor = ColorStateList.valueOf(ContextCompat.getColor(this, e.color))
            b.chipsEstado.addView(chip)
        }
        b.chipsEstado.setOnCheckedStateChangeListener { grupo, ids ->
            if (ignorarChips) return@setOnCheckedStateChangeListener
            val nuevo = ids.firstOrNull()?.let { grupo.findViewById<Chip>(it)?.tag as? EstadoOrden } ?: return@setOnCheckedStateChangeListener
            cambiarEstado(nuevo)
        }

        b.btnSiguiente.setOnClickListener { orden?.estadoEnum?.siguiente?.let(::cambiarEstado) }
        b.btnLlamar.setOnClickListener { orden?.let { Contacto.llamar(this, it.clienteTelefono) } }
        b.btnWhatsapp.setOnClickListener { orden?.let { Contacto.whatsapp(this, it.clienteTelefono, mensajeEstado(it)) } }
        b.btnMapa.setOnClickListener { orden?.let { Contacto.mapa(this, it.direccion) } }
        b.btnGuardarNotas.setOnClickListener { guardarNotas() }
        b.btnFotoAntes.setOnClickListener { abrirCamara(Evidencia.TIPO_ANTES) }
        b.btnFotoDespues.setOnClickListener { abrirCamara(Evidencia.TIPO_DESPUES) }
        b.btnGaleria.setOnClickListener { elegirDeGaleria() }
        b.btnFirma.setOnClickListener {
            startActivity(
                Intent(this, FirmaActivity::class.java)
                    .putExtra(Extras.ORDEN_ID, ordenId)
                    .putExtra(Extras.NOMBRE, orden?.clienteNombre)
            )
        }
        b.btnNuevaCotizacion.setOnClickListener {
            startActivity(Intent(this, CotizacionFormActivity::class.java).putExtra(Extras.ORDEN_ID, ordenId))
        }
        b.btnMantenimiento.setOnClickListener {
            startActivity(
                Intent(this, MantenimientoFormActivity::class.java)
                    .putExtra(Extras.ORDEN_ID, ordenId)
                    .putExtra(Extras.CLIENTE_ID, orden?.clienteId)
            )
        }
        b.btnNuevoPago.setOnClickListener {
            startActivity(Intent(this, PagoFormActivity::class.java).putExtra(Extras.ORDEN_ID, ordenId))
        }
    }

    override fun onResume() {
        super.onResume()
        cargar()
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        menuInflater.inflate(R.menu.menu_detalle, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean = when (item.itemId) {
        R.id.accion_editar -> {
            startActivity(Intent(this, OrdenFormActivity::class.java).putExtra(Extras.ID, ordenId))
            true
        }
        R.id.accion_eliminar -> {
            confirmarEliminar { lanzar { Repositorio.borrarOrden(ordenId); finish() } }
            true
        }
        else -> super.onOptionsItemSelected(item)
    }

    private fun cargar() = lanzar {
        val o = Repositorio.orden(ordenId) ?: run { finish(); return@lanzar }
        orden = o
        pintarOrden(o)

        val todas = Repositorio.ordenes()
        pintarRepetidos(o, todas.filter { it.id != o.id })

        val evs = Repositorio.evidencias(ordenId)
        val conImagen = withContext(Dispatchers.Default) { evs.map { it to Imagenes.base64ABitmap(it.imagen) } }
        evidencias.enviar(conImagen)
        b.txtSinEvidencias.isVisible = evs.isEmpty()

        val firma = Repositorio.firma(ordenId)
        val bmpFirma = firma?.let { withContext(Dispatchers.Default) { Imagenes.base64ABitmap(it.imagen) } }
        b.imgFirma.isVisible = bmpFirma != null
        b.imgFirma.setImageBitmap(bmpFirma)
        b.txtFirma.text = if (firma != null) getString(R.string.orden_firmado_por, firma.nombre, Formatos.fechaHora(firma.fecha))
        else getString(R.string.orden_sin_firma)

        pintarCotizacionesYPagos()
    }

    private fun pintarOrden(o: Orden) {
        titulo(getString(R.string.orden_detalle, o.folio))
        b.txtFolio.text = o.folio
        b.txtEstado.estado(o.estadoEnum.etiqueta, o.estadoEnum.color)
        val siguiente = o.estadoEnum.siguiente
        b.btnSiguiente.isVisible = siguiente != null
        if (siguiente != null) b.btnSiguiente.text = getString(R.string.orden_siguiente, getString(siguiente.etiqueta))
        b.txtCliente.text = o.clienteNombre
        b.txtTelefono.text = o.clienteTelefono
        b.btnMapa.isVisible = o.domicilio && o.direccion.isNotBlank()

        b.txtEquipo.text = o.equipo
        b.txtSerie.text = listOf(o.modelo, o.serie).filter { it.isNotBlank() }.joinToString(" · S/N ")
        b.txtSerie.isVisible = b.txtSerie.text.isNotBlank()
        b.txtFalla.text = o.falla
        b.txtUbicacion.text = if (o.domicilio) getString(R.string.ubicacion_domicilio) + ": " + o.direccion
        else getString(R.string.ubicacion_taller)
        val fechas = mutableListOf(getString(R.string.orden_ingreso, Formatos.fechaHora(o.fechaIngreso)))
        if (o.fechaEntrega > 0) fechas += getString(R.string.orden_entregado_el, Formatos.fechaHora(o.fechaEntrega))
        b.txtFechas.text = fechas.joinToString("\n")
        pintarGarantia(o)

        ignorarChips = true
        for (i in 0 until b.chipsEstado.childCount) {
            val chip = b.chipsEstado.getChildAt(i) as Chip
            chip.isChecked = chip.tag == o.estadoEnum
        }
        ignorarChips = false

        b.contHistorial.removeAllViews()
        o.historial.asReversed().forEach { c ->
            val fila = ItemHistorialBinding.inflate(layoutInflater, b.contHistorial, true)
            val e = EstadoOrden.de(c.estado)
            fila.txtEstado.setText(e.etiqueta)
            fila.txtFecha.text = Formatos.fechaHora(c.fecha)
            fila.punto.backgroundTintList = ColorStateList.valueOf(ContextCompat.getColor(this, e.color))
        }

        if (!b.txtDiagnostico.hasFocus()) b.txtDiagnostico.setText(o.diagnostico)
        if (!b.txtNotas.hasFocus()) b.txtNotas.setText(o.notasTecnicas)
    }

    private fun pintarGarantia(o: Orden) {
        val (texto, color) = when {
            o.fechaEntrega == 0L -> getString(R.string.orden_garantia_pendiente, o.garantiaDias) to R.color.texto_secundario
            o.garantiaVigente -> getString(R.string.orden_garantia_vigente, Formatos.fecha(o.venceGarantia)) to R.color.exito
            else -> getString(R.string.orden_garantia_vencida, Formatos.fecha(o.venceGarantia)) to R.color.error
        }
        b.txtGarantia.text = texto
        b.txtGarantia.setTextColor(ContextCompat.getColor(this, color))
        b.txtGarantia.setCompoundDrawablesRelativeWithIntrinsicBounds(R.drawable.ic_shield, 0, 0, 0)
        b.txtGarantia.compoundDrawableTintList = ColorStateList.valueOf(ContextCompat.getColor(this, color))
    }

    /** Historial del mismo aparato: evita repetir fallas ya atendidas. */
    private fun pintarRepetidos(o: Orden, otras: List<Orden>) {
        val previas = otras.filter {
            (o.serie.isNotBlank() && it.serie.equals(o.serie, true)) ||
                (o.serie.isBlank() && it.clienteId == o.clienteId && it.aparato == o.aparato && it.marca == o.marca && it.fechaIngreso < o.fechaIngreso)
        }
        b.txtRepetido.isVisible = previas.isNotEmpty()
        if (previas.isEmpty()) return
        val lineas = mutableListOf(getString(R.string.orden_mismo_equipo, previas.size))
        previas.forEach { p ->
            val nota = listOf(p.diagnostico, p.notasTecnicas).filter { it.isNotBlank() }.joinToString(" / ")
            lineas += "• ${p.folio} (${Formatos.fecha(p.fechaIngreso)}): ${nota.ifBlank { p.falla }}"
        }
        b.txtRepetido.text = lineas.joinToString("\n")
    }

    private suspend fun pintarCotizacionesYPagos() {
        val cotizaciones = Repositorio.cotizaciones().filter { it.ordenId == ordenId }
        b.contCotizaciones.removeAllViews()
        if (cotizaciones.isEmpty()) agregarVacio(b.contCotizaciones, R.string.orden_sin_cotizaciones)
        cotizaciones.forEach { c ->
            val f = b.contCotizaciones.agregarFila(this)
            f.icono.setImageResource(R.drawable.ic_receipt)
            f.txtTitulo.text = c.folio
            f.txtSubtitulo.text = Formatos.fecha(c.fecha)
            f.txtDetalle.isVisible = false
            f.txtEstado.estado(c.estadoEnum.etiqueta, c.estadoEnum.color)
            f.txtExtra.text = Formatos.dinero(c.total)
            f.root.setOnClickListener {
                startActivity(Intent(this, CotizacionFormActivity::class.java).putExtra(Extras.ID, c.id))
            }
        }

        val pagos = Repositorio.pagos().filter { it.ordenId == ordenId }
        b.contPagos.removeAllViews()
        if (pagos.isEmpty()) agregarVacio(b.contPagos, R.string.orden_sin_pagos)
        pagos.forEach { p ->
            val f = b.contPagos.agregarFila(this)
            f.icono.setImageResource(R.drawable.ic_payments)
            f.txtTitulo.text = p.folio
            f.txtSubtitulo.text = p.metodo
            f.txtDetalle.text = Formatos.fechaHora(p.fecha)
            f.txtExtra.text = Formatos.dinero(p.monto)
            f.root.setOnClickListener {
                startActivity(Intent(this, PagoFormActivity::class.java).putExtra(Extras.ID, p.id))
            }
        }
        val aprobado = cotizaciones.filter { it.estadoEnum == com.example.tallerelectricojesusarechiga.data.model.EstadoCotizacion.APROBADA }.sumOf { it.total }
        val pagado = pagos.sumOf { it.monto }
        b.txtSaldo.text = getString(R.string.orden_total_pagado, Formatos.dinero(pagado), Formatos.dinero((aprobado - pagado).coerceAtLeast(0.0)))
    }

    private fun agregarVacio(cont: android.widget.LinearLayout, texto: Int) {
        val tv = android.widget.TextView(this)
        tv.setText(texto)
        tv.setTextColor(ContextCompat.getColor(this, R.color.texto_secundario))
        cont.addView(tv)
    }

    // ---------------- Estado y avisos ----------------

    private fun mensajeEstado(o: Orden): String {
        val extra = if (o.estadoEnum == EstadoOrden.LISTO) getString(R.string.msg_estado_listo_extra) else ""
        return getString(R.string.msg_estado, o.clienteNombre, o.equipo, o.folio, getString(o.estadoEnum.etiqueta), extra).trim()
    }

    private fun cambiarEstado(nuevo: EstadoOrden) {
        val o = orden ?: return
        if (o.estadoEnum == nuevo) return
        o.cambiarEstado(nuevo)
        lanzar {
            avisoGuardado(Repositorio.guardarOrden(o))
            pintarOrden(o)
            if (o.clienteTelefono.isNotBlank()) {
                val mensaje = mensajeEstado(o)
                MaterialAlertDialogBuilder(this@OrdenDetalleActivity)
                    .setTitle(R.string.orden_avisar_titulo)
                    .setMessage(mensaje)
                    .setPositiveButton(R.string.orden_avisar_estado) { _, _ -> Contacto.whatsapp(this@OrdenDetalleActivity, o.clienteTelefono, mensaje) }
                    .setNegativeButton(R.string.cerrar, null)
                    .show()
            }
        }
    }

    private fun guardarNotas() {
        val o = orden ?: return
        o.diagnostico = b.txtDiagnostico.valor
        o.notasTecnicas = b.txtNotas.valor
        lanzar { avisoGuardado(Repositorio.guardarOrden(o)) }
    }

    // ---------------- Evidencias ----------------

    private fun abrirCamara(tipo: String) {
        tipoFoto = tipo
        val carpeta = File(cacheDir, "fotos").apply { mkdirs() }
        val archivo = File(carpeta, "foto_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.archivos", archivo)
        uriFoto = uri
        tomarFoto.launch(uri)
    }

    private fun elegirDeGaleria() {
        val opciones = arrayOf(getString(R.string.orden_foto_antes), getString(R.string.orden_foto_despues))
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.orden_galeria)
            .setItems(opciones) { _, i ->
                tipoFoto = if (i == 0) Evidencia.TIPO_ANTES else Evidencia.TIPO_DESPUES
                elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
            }
            .show()
    }

    private fun subirFoto(uri: Uri) {
        aviso(R.string.orden_foto_procesando)
        val tipo = tipoFoto
        lanzar {
            val base64 = withContext(Dispatchers.IO) { Imagenes.uriABase64(this@OrdenDetalleActivity, uri) } ?: return@lanzar
            avisoGuardado(Repositorio.guardarEvidencia(ordenId, Evidencia(tipo = tipo, imagen = base64)))
            cargar()
        }
    }

    private fun verEvidencia(ev: Evidencia, bmp: Bitmap?) {
        val vista = DialogImagenBinding.inflate(layoutInflater)
        vista.imagen.setImageBitmap(bmp)
        MaterialAlertDialogBuilder(this)
            .setTitle(if (ev.tipo == Evidencia.TIPO_DESPUES) R.string.orden_evidencia_tipo_despues else R.string.orden_evidencia_tipo_antes)
            .setView(vista.root)
            .setPositiveButton(R.string.cerrar, null)
            .setNeutralButton(R.string.eliminar) { _, _ ->
                MaterialAlertDialogBuilder(this)
                    .setMessage(R.string.orden_evidencia_eliminar)
                    .setPositiveButton(R.string.eliminar) { _, _ ->
                        lanzar { Repositorio.borrarEvidencia(ordenId, ev.id); cargar() }
                    }
                    .setNegativeButton(R.string.cancelar, null)
                    .show()
            }
            .show()
    }
}
