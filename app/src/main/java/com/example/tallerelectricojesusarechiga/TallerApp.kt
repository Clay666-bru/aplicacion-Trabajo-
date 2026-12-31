package com.example.tallerelectricojesusarechiga

import android.app.Application
import com.example.tallerelectricojesusarechiga.data.Repositorio
import com.example.tallerelectricojesusarechiga.data.seguridad.Boveda
import com.example.tallerelectricojesusarechiga.data.seguridad.Candado
import com.example.tallerelectricojesusarechiga.data.seguridad.Cifrado
import com.example.tallerelectricojesusarechiga.data.seguridad.Sesion
import com.example.tallerelectricojesusarechiga.data.sync.RecordatorioWorker
import com.example.tallerelectricojesusarechiga.data.sync.SyncWorker
import java.io.File

class TallerApp : Application() {
    override fun onCreate() {
        super.onCreate()
        // Primero el cifrado: todo lo demás guarda sus archivos a través de él
        if (!Cifrado.init(this)) File(filesDir, "offline").deleteRecursively()
        Boveda.init(this)
        Sesion.init(this)
        Repositorio.init(this)
        registerActivityLifecycleCallbacks(Candado)
        // Restos de la versión 1 (PIN compartido y modo cliente)
        deleteSharedPreferences("acceso")
        deleteSharedPreferences("taller_prefs")
        // Si quedaron cambios sin subir de la vez anterior, se suben en cuanto haya señal
        if (Repositorio.pendientes() > 0) SyncWorker.programar(this)
        // Aviso diario de mantenimientos preventivos que ya tocan
        RecordatorioWorker.crearCanal(this)
        RecordatorioWorker.programar(this)
    }
}
