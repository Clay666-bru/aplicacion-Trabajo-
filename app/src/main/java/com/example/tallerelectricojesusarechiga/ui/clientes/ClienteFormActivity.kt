package com.example.tallerelectricojesusarechiga.ui.clientes

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Cliente
import com.example.tallerelectricojesusarechiga.databinding.ActivityClienteFormBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.elegir
import com.example.tallerelectricojesusarechiga.util.opciones
import com.example.tallerelectricojesusarechiga.util.valor

/** Alta/edición de cliente. Devuelve el id creado a quien la abrió (orden o cita). */
class ClienteFormActivity : BaseActivity() {

    private lateinit var b: ActivityClienteFormBinding
    private var cliente = Cliente()
    private val editando get() = intent.getStringExtra(Extras.ID) != null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityClienteFormBinding.inflate(layoutInflater)
        montar(b.root, getString(if (editando) R.string.cliente_editar else R.string.cliente_nuevo))
        b.txtZona.opciones(resources.getStringArray(R.array.zonas).toList())
        b.btnGuardar.setOnClickListener { guardar() }

        intent.getStringExtra(Extras.ID)?.let { id ->
            lanzar {
                Repositorio.cliente(id)?.let {
                    cliente = it
                    b.txtNombre.setText(it.nombre)
                    b.txtTelefono.setText(it.telefono)
                    b.txtEmail.setText(it.email)
                    b.txtDireccion.setText(it.direccion)
                    b.txtZona.elegir(it.zona)
                    b.txtNotas.setText(it.notas)
                }
            }
        }
    }

    override fun onCreateOptionsMenu(menu: Menu): Boolean {
        if (editando) menuInflater.inflate(R.menu.menu_form, menu)
        return true
    }

    override fun onOptionsItemSelected(item: MenuItem): Boolean {
        if (item.itemId == R.id.accion_eliminar) {
            confirmarEliminar { lanzar { Repositorio.borrarCliente(cliente.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun guardar() {
        var ok = true
        if (b.txtNombre.valor.isEmpty()) { b.campoTxtNombre.error = getString(R.string.campo_obligatorio); ok = false }
        if (Formatos.digitos(b.txtTelefono.valor).length < 10) { b.campoTxtTelefono.error = getString(R.string.cliente_telefono); ok = false }
        if (!ok) return

        cliente.nombre = b.txtNombre.valor
        cliente.telefono = Formatos.digitos(b.txtTelefono.valor)
        cliente.email = b.txtEmail.valor
        cliente.direccion = b.txtDireccion.valor
        cliente.zona = b.txtZona.valor
        cliente.notas = b.txtNotas.valor
        b.btnGuardar.isEnabled = false
        lanzar {
            try {
                avisoGuardado(Repositorio.guardarCliente(cliente))
                setResult(Activity.RESULT_OK, Intent().putExtra(Extras.ID, cliente.id))
                finish()
            } finally {
                b.btnGuardar.isEnabled = true
            }
        }
    }
}
