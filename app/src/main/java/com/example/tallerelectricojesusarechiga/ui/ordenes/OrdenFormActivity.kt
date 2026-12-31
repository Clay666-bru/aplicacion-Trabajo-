package com.example.tallerelectricojesusarechiga.ui.ordenes

import android.app.Activity
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.FileProvider
import androidx.core.view.isVisible
import androidx.core.widget.doAfterTextChanged
import androidx.recyclerview.widget.GridLayoutManager
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.data.model.EstadoOrden
import com.example.tallerelectricojesusarechiga.data.model.Evidencia
import com.example.tallerelectricojesusarechiga.data.model.Orden
import com.example.tallerelectricojesusarechiga.util.Imagenes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import com.example.tallerelectricojesusarechiga.databinding.ActivityOrdenFormBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.ui.clientes.ClienteFormActivity
import com.example.tallerelectricojesusarechiga.util.Contacto
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Alta y edición de la orden: cliente, equipo (marca, modelo, serie), falla y ubicación. */
class OrdenFormActivity : BaseActivity() {

    private lateinit var b: ActivityOrdenFormBinding
    private var orden = Orden()
    private var clientes: List<Cliente> = emptyList()
    private var otrasOrdenes: List<Orden> = emptyList()
    private var clienteElegido: Cliente? = null

    // Fotos opcionales del equipo: se suben a Firebase como evidencia "antes" al guardar
    private val fotos = mutableListOf<Pair<Evidencia, Bitmap?>>()
    private val adaptadorFotos = EvidenciaAdapter(::quitarFoto)
    private var uriFoto: Uri? = null

    private val tomarFoto = registerForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = uriFoto
        if (ok && uri != null) agregarFoto(uri)
    }

    private val elegirFoto = registerForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) agregarFoto(uri)
    }

    private val nuevoCliente = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val id = r.data?.getStringExtra(Extras.ID)
        if (r.resultCode == Activity.RESULT_OK && id != null) cargarClientes(id)
        else b.txtCliente.elegir(clienteElegido?.let { etiqueta(it) } ?: "")
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityOrdenFormBinding.inflate(layoutInflater)
        val id = intent.getStringExtra(Extras.ID)
        montar(b.root, getString(if (id == null) R.string.orden_nueva else R.string.orden_editar))

        b.txtAparato.opciones(resources.getStringArray(R.array.tipos_aparato).toList())
        b.txtMarca.opciones(resources.getStringArray(R.array.marcas).toList())
        b.txtEstado.opciones(EstadoOrden.entries.map { getString(it.etiqueta) })
        b.txtEstado.elegir(getString(EstadoOrden.RECIBIDO.etiqueta))
        b.txtGarantia.setText(orden.garantiaDias.toString())

        b.txtCliente.setOnItemClickListener { _, _, pos, _ ->
            if (pos == 0) {
                nuevoCliente.launch(Intent(this, ClienteFormActivity::class.java))
            } else {
                clienteElegido = clientes[pos - 1]
                b.campoTxtCliente.error = null
                if (b.btnDomicilio.isChecked && b.txtDireccion.valor.isEmpty()) {
                    b.txtDireccion.setText(clienteElegido?.direccion)
                }
                revisarRepetidos()
            }
        }
        b.grupoUbicacion.addOnButtonCheckedListener { _, boton, marcado ->
            if (!marcado) return@addOnButtonCheckedListener
            val domicilio = boton == R.id.btnDomicilio
            b.campoTxtDireccion.isVisible = domicilio
            if (domicilio && b.txtDireccion.valor.isEmpty()) b.txtDireccion.setText(clienteElegido?.direccion)
        }
        b.campoTxtDireccion.isVisible = false
        b.txtSerie.doAfterTextChanged { revisarRepetidos() }
        b.txtModelo.doAfterTextChanged { revisarRepetidos() }
        b.btnGuardar.setOnClickListener { guardar() }
        b.btnMasDatos.setOnClickListener { mostrarMasDatos(!b.contMasDatos.isVisible) }
        // Al editar se ve todo; en una orden nueva sólo lo indispensable
        mostrarMasDatos(id != null)

        uriFoto = savedInstanceState?.getString(ESTADO_URI_FOTO)?.let(Uri::parse)
        b.listaFotos.layoutManager = GridLayoutManager(this, 3)
        b.listaFotos.adapter = adaptadorFotos
        b.btnFotoCamara.setOnClickListener { abrirCamara() }
        b.btnFotoGaleria.setOnClickListener {
            elegirFoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
        }
        pintarFotos()

        lanzar {
            if (id != null) Repositorio.orden(id)?.let { orden = it; llenar() }
            otrasOrdenes = Repositorio.ordenes().filter { it.id != orden.id }
            cargarClientes(intent.getStringExtra(Extras.CLIENTE_ID) ?: orden.clienteId)
        }
    }

    private fun mostrarMasDatos(si: Boolean) {
        b.contMasDatos.isVisible = si
        b.btnMasDatos.setText(if (si) R.string.orden_menos_datos else R.string.orden_mas_datos)
    }

    private fun etiqueta(c: Cliente) = if (c.telefono.isBlank()) c.nombre else "${c.nombre} · ${c.telefono}"

    private fun cargarClientes(seleccionar: String?) = lanzar {
        clientes = Repositorio.clientes()
        b.txtCliente.opciones(listOf(getString(R.string.orden_cliente_nuevo)) + clientes.map { etiqueta(it) })
        clientes.firstOrNull { it.id == seleccionar }?.let {
            clienteElegido = it
            b.txtCliente.elegir(etiqueta(it))
            revisarRepetidos()
        }
    }

    private fun llenar() {
        b.txtAparato.elegir(orden.aparato)
        b.txtMarca.elegir(orden.marca)
        b.txtModelo.setText(orden.modelo)
        b.txtSerie.setText(orden.serie)
        b.txtFalla.setText(orden.falla)
        b.grupoUbicacion.check(if (orden.domicilio) R.id.btnDomicilio else R.id.btnTaller)
        b.txtDireccion.setText(orden.direccion)
        b.campoTxtDireccion.isVisible = orden.domicilio
        b.txtEstado.elegir(getString(orden.estadoEnum.etiqueta))
        b.txtGarantia.setText(orden.garantiaDias.toString())
    }

    /** Avisa si el mismo equipo ya vino antes, para revisar notas y no repetir la falla. */
    private fun revisarRepetidos() {
        val serie = b.txtSerie.valor
        val modelo = b.txtModelo.valor
        val previas = otrasOrdenes.filter {
            (serie.isNotEmpty() && it.serie.equals(serie, true)) ||
                (serie.isEmpty() && modelo.isNotEmpty() && it.clienteId == clienteElegido?.id && it.modelo.equals(modelo, true))
        }
        b.txtAvisoRepetido.isVisible = previas.isNotEmpty()
        if (previas.isNotEmpty()) {
            val notas = previas.mapNotNull { o ->
                listOf(o.diagnostico, o.notasTecnicas).filter { it.isNotBlank() }.joinToString(" / ")
                    .takeIf { it.isNotBlank() }?.let { "• ${o.folio} (${Formatos.fecha(o.fechaIngreso)}): $it" }
            }
            b.txtAvisoRepetido.text = (listOf(getString(R.string.orden_mismo_equipo, previas.size)) + notas).joinToString("\n")
        }
    }

    private fun guardar() {
        val cliente = clienteElegido
        var ok = true
        if (cliente == null) { b.campoTxtCliente.error = getString(R.string.orden_elige_cliente); ok = false }
        if (b.txtAparato.valor.isEmpty()) { b.campoTxtAparato.error = getString(R.string.campo_obligatorio); ok = false }
        if (b.txtFalla.valor.isEmpty()) { b.campoTxtFalla.error = getString(R.string.campo_obligatorio); ok = false }
        if (!ok || cliente == null) return

        val esNueva = orden.id.isEmpty()
        orden.clienteId = cliente.id
        orden.clienteNombre = cliente.nombre
        orden.clienteTelefono = cliente.telefono
        orden.aparato = b.txtAparato.valor
        orden.marca = b.txtMarca.valor
        orden.modelo = b.txtModelo.valor
        orden.serie = b.txtSerie.valor
        orden.falla = b.txtFalla.valor
        orden.domicilio = b.btnDomicilio.isChecked
        orden.direccion = if (orden.domicilio) b.txtDireccion.valor else ""
        orden.garantiaDias = Formatos.entero(b.txtGarantia.valor).coerceAtLeast(0)
        val estado = EstadoOrden.entries.firstOrNull { getString(it.etiqueta) == b.txtEstado.valor } ?: EstadoOrden.RECIBIDO
        orden.cambiarEstado(estado)

        b.btnGuardar.isEnabled = false
        lanzar {
            try {
                var enLinea = Repositorio.guardarOrden(orden)
                // Fotos del equipo: van a /taller/evidencias/{ordenId}/ como evidencia "antes"
                if (fotos.isNotEmpty()) {
                    aviso(getString(R.string.orden_fotos_subiendo, fotos.size))
                    fotos.toList().forEach { (ev, _) ->
                        enLinea = Repositorio.guardarEvidencia(orden.id, ev) && enLinea
                        fotos.removeAt(0)
                    }
                    pintarFotos()
                }
                avisoGuardado(enLinea)
                if (esNueva) ofrecerAviso(cliente) else finish()
            } finally {
                b.btnGuardar.isEnabled = true
            }
        }
    }

    /** Aviso automático al cliente con su folio para que consulte el estatus. */
    private fun ofrecerAviso(cliente: Cliente) {
        if (cliente.telefono.isBlank()) {
            abrirDetalle()
            return
        }
        val mensaje = getString(R.string.msg_orden_recibida, cliente.nombre, orden.equipo, orden.folio)
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.orden_avisar_titulo)
            .setMessage(mensaje)
            .setPositiveButton(R.string.whatsapp) { _, _ -> Contacto.whatsapp(this, cliente.telefono, mensaje) }
            .setNegativeButton(R.string.cerrar, null)
            .setOnDismissListener { abrirDetalle() }
            .show()
    }

    // ---------------- Fotos del equipo ----------------

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        // Si Android cierra la pantalla mientras la cámara está abierta, no se pierde la foto
        uriFoto?.let { outState.putString(ESTADO_URI_FOTO, it.toString()) }
    }

    private fun abrirCamara() {
        val carpeta = File(cacheDir, "fotos").apply { mkdirs() }
        val archivo = File(carpeta, "orden_${System.currentTimeMillis()}.jpg")
        val uri = FileProvider.getUriForFile(this, "$packageName.archivos", archivo)
        uriFoto = uri
        tomarFoto.launch(uri)
    }

    private fun agregarFoto(uri: Uri) {
        aviso(R.string.orden_foto_procesando)
        lanzar {
            val (base64, mini) = withContext(Dispatchers.IO) {
                val b64 = Imagenes.uriABase64(this@OrdenFormActivity, uri)
                b64 to b64?.let { Imagenes.miniatura(it) }
            }
            if (base64 == null) return@lanzar
            fotos.add(Evidencia(tipo = Evidencia.TIPO_ANTES, imagen = base64) to mini)
            pintarFotos()
        }
    }

    private fun quitarFoto(ev: Evidencia, @Suppress("UNUSED_PARAMETER") bmp: Bitmap?) {
        MaterialAlertDialogBuilder(this)
            .setMessage(R.string.orden_foto_quitar)
            .setPositiveButton(R.string.quitar) { _, _ ->
                fotos.removeAll { it.first === ev }
                pintarFotos()
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }

    private fun pintarFotos() {
        adaptadorFotos.enviar(fotos.toList())
        b.listaFotos.isVisible = fotos.isNotEmpty()
        b.txtFotosAyuda.text = if (fotos.isEmpty()) getString(R.string.orden_fotos_ayuda)
        else getString(R.string.orden_fotos_contador, fotos.size)
    }

    private fun abrirDetalle() {
        startActivity(Intent(this, OrdenDetalleActivity::class.java).putExtra(Extras.ID, orden.id))
        finish()
    }

    companion object {
        private const val ESTADO_URI_FOTO = "uri_foto"
    }
}
