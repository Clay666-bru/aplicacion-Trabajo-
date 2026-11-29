package com.example.tallerelectricojesusarechiga

import android.app.Application
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.sync.RecordatorioWorker
import com.example.tallerelectricojesusarechiga.data.sync.SyncWorker

class TallerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Repositorio.init(this)
        // Si quedaron cambios sin subir de la vez anterior, se suben en cuanto haya señal
        if (Repositorio.pendientes() > 0) SyncWorker.programar(this)
        // Aviso diario de mantenimientos preventivos que ya tocan
        RecordatorioWorker.crearCanal(this)
        RecordatorioWorker.programar(this)
    }
}
