package com.example.tallerelectricojesusarechiga.ui.ordenes

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.example.tallerelectricojesusarechiga.R
import com.example.tallerelectricojesusarechiga.data.model.Evidencia
import com.example.tallerelectricojesusarechiga.databinding.ItemEvidenciaBinding

/** Cuadrícula de fotos antes/después (los bitmaps ya vienen decodificados). */
class EvidenciaAdapter(
    private val alTocar: (Evidencia, Bitmap?) -> Unit
) : RecyclerView.Adapter<EvidenciaAdapter.Celda>() {

    class Celda(val b: ItemEvidenciaBinding) : RecyclerView.ViewHolder(b.root)

    private var items: List<Pair<Evidencia, Bitmap?>> = emptyList()

    fun enviar(lista: List<Pair<Evidencia, Bitmap?>>) {
        items = lista
        @Suppress("NotifyDataSetChanged")
        notifyDataSetChanged()
    }

    override fun getItemCount() = items.size

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) =
        Celda(ItemEvidenciaBinding.inflate(LayoutInflater.from(parent.context), parent, false))

    override fun onBindViewHolder(holder: Celda, position: Int) {
        val (ev, bmp) = items[position]
        holder.b.imagen.setImageBitmap(bmp)
        holder.b.txtTipo.setText(
            if (ev.tipo == Evidencia.TIPO_DESPUES) R.string.orden_evidencia_tipo_despues else R.string.orden_evidencia_tipo_antes
        )
        holder.b.txtTipo.setBackgroundResource(
            if (ev.tipo == Evidencia.TIPO_DESPUES) R.color.estado_listo else R.color.negro_translucido
        )
        holder.b.root.setOnClickListener { alTocar(ev, bmp) }
    }
}
