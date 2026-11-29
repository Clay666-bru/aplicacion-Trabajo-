package com.example.tallerelectricojesusarechiga.ui.inventario

import android.os.Bundle
import android.view.Menu
import android.view.MenuItem
import androidx.core.view.isVisible
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.model.Refaccion
import com.example.tallerelectricojesusarechiga.databinding.ActivityRefaccionFormBinding
import com.example.tallerelectricojesusarechiga.databinding.DialogCantidadBinding
import com.example.tallerelectricojesusarechiga.ui.BaseActivity
import com.example.tallerelectricojesusarechiga.ui.Extras
import com.example.tallerelectricojesusarechiga.util.Formatos
import com.example.tallerelectricojesusarechiga.util.valor
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/** Alta/edición de refacción y traspaso del taller a la unidad móvil. */
class RefaccionFormActivity : BaseActivity() {

    private lateinit var b: ActivityRefaccionFormBinding
    private var refaccion = Refaccion()
    private val editando get() = intent.hasExtra(Extras.ID)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (sinAcceso) return
        b = ActivityRefaccionFormBinding.inflate(layoutInflater)
        montar(b.root, getString(if (editando) R.string.refaccion_editar else R.string.refaccion_nueva))
        b.btnMover.isVisible = editando
        b.txtMinimo.setText(refaccion.minimo.toString())
        b.btnGuardar.setOnClickListener { guardar() }
        b.btnMover.setOnClickListener { moverAUnidad() }

        intent.getStringExtra(Extras.ID)?.let { id ->
            lanzar {
                Repositorio.refaccion(id)?.let {
                    refaccion = it
                    b.txtNombre.setText(it.nombre)
                    b.txtCodigo.setText(it.codigo)
                    b.txtCompatible.setText(it.compatible)
                    b.txtStockTaller.setText(it.stockTaller.toString())
                    b.txtStockMovil.setText(it.stockMovil.toString())
                    b.txtMinimo.setText(it.minimo.toString())
                    b.txtCosto.setText(Formatos.editable(it.costo))
                    b.txtPrecio.setText(Formatos.editable(it.precio))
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
            confirmarEliminar { lanzar { Repositorio.borrarRefaccion(refaccion.id); finish() } }
            return true
        }
        return super.onOptionsItemSelected(item)
    }

    private fun leerCampos(): Boolean {
        if (b.txtNombre.valor.isEmpty()) {
            b.campoTxtNombre.error = getString(R.string.campo_obligatorio)
            return false
        }
        refaccion.nombre = b.txtNombre.valor
        refaccion.codigo = b.txtCodigo.valor
        refaccion.compatible = b.txtCompatible.valor
        refaccion.stockTaller = Formatos.entero(b.txtStockTaller.valor).coerceAtLeast(0)
        refaccion.stockMovil = Formatos.entero(b.txtStockMovil.valor).coerceAtLeast(0)
        refaccion.minimo = Formatos.entero(b.txtMinimo.valor).coerceAtLeast(0)
        refaccion.costo = Formatos.numero(b.txtCosto.valor)
        refaccion.precio = Formatos.numero(b.txtPrecio.valor)
        return true
    }

    private fun guardar() {
        if (!leerCampos()) return
        b.btnGuardar.isEnabled = false
        lanzar {
            try {
                avisoGuardado(Repositorio.guardarRefaccion(refaccion))
                finish()
            } finally {
                b.btnGuardar.isEnabled = true
            }
        }
    }

    /** Pasa piezas del taller a la unidad móvil antes de salir a ruta. */
    private fun moverAUnidad() {
        if (!leerCampos()) return
        val vista = DialogCantidadBinding.inflate(layoutInflater)
        vista.txtCantidad.setText("1")
        MaterialAlertDialogBuilder(this)
            .setTitle(R.string.inventario_mover)
            .setMessage(R.string.inventario_mover_cantidad)
            .setView(vista.root)
            .setPositiveButton(R.string.aceptar) { _, _ ->
                val n = Formatos.entero(vista.txtCantidad.valor)
                if (n <= 0 || n > refaccion.stockTaller) {
                    aviso(R.string.inventario_sin_stock)
                    return@setPositiveButton
                }
                refaccion.stockTaller -= n
                refaccion.stockMovil += n
                b.txtStockTaller.setText(refaccion.stockTaller.toString())
                b.txtStockMovil.setText(refaccion.stockMovil.toString())
                lanzar { avisoGuardado(Repositorio.guardarRefaccion(refaccion)) }
            }
            .setNegativeButton(R.string.cancelar, null)
            .show()
    }
}
