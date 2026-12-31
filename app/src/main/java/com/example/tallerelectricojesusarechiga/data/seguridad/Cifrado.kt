package com.example.tallerelectricojesusarechiga.data.seguridad

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.Mac
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

/**
 * Cifra todo lo que la app guarda en el teléfono (AES-256-GCM).
 *
 * Los datos se cifran con una llave aleatoria, y esa llave se guarda envuelta con otra
 * que vive en el Android Keystore y no se puede extraer. Copiar los archivos a otro
 * teléfono o a una computadora no sirve de nada.
 */
object Cifrado {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS_MAESTRA = "taller_maestra"
    private const val ALIAS_PIN = "taller_pin"
    private const val AES_GCM = "AES/GCM/NoPadding"
    private const val ARCHIVO = "cifrado"
    private const val K_LLAVE = "llave"
    private const val IV = 12
    private const val TAG_BITS = 128

    /** Primeros bytes de todo archivo cifrado; sirve para reconocer los de versiones viejas. */
    private val MARCA = byteArrayOf('T'.code.toByte(), 'A'.code.toByte(), 'C'.code.toByte(), 1)

    private lateinit var llave: SecretKey

    /**
     * Prepara la llave. Devuelve false si hubo que crear una nueva porque la anterior ya
     * no se puede usar: en ese caso lo cifrado antes es ilegible y hay que descartarlo.
     */
    fun init(context: Context): Boolean {
        val prefs = context.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE)
        val guardada = prefs.getString(K_LLAVE, null)
        if (guardada != null) {
            repeat(3) { intento ->
                try {
                    val maestra = keystore().getKey(ALIAS_MAESTRA, null) as? SecretKey
                    if (maestra != null) {
                        llave = SecretKeySpec(abrir(maestra, Base64.decode(guardada, Base64.NO_WRAP)), "AES")
                        return true
                    }
                } catch (_: Exception) {
                    // El Keystore falla a veces de forma pasajera: se reintenta antes de rendirse
                    Thread.sleep(150L * (intento + 1))
                }
            }
        }
        val nueva = ByteArray(32).also { SecureRandom().nextBytes(it) }
        val envuelta = cerrar(crearMaestra(), nueva)
        prefs.edit(commit = true) { putString(K_LLAVE, Base64.encodeToString(envuelta, Base64.NO_WRAP)) }
        llave = SecretKeySpec(nueva, "AES")
        return guardada == null
    }

    fun estaCifrado(datos: ByteArray) =
        datos.size > MARCA.size && MARCA.indices.all { datos[it] == MARCA[it] }

    fun cifrar(texto: String): ByteArray = MARCA + cerrar(llave, texto.toByteArray(Charsets.UTF_8))

    fun descifrar(datos: ByteArray): String {
        require(estaCifrado(datos)) { "Archivo sin cifrar" }
        return String(abrir(llave, datos.copyOfRange(MARCA.size, datos.size)), Charsets.UTF_8)
    }

    /**
     * Huella del PIN hecha con una llave del Keystore: sin este mismo teléfono es
     * imposible probar combinaciones, aunque alguien obtenga la huella guardada.
     */
    fun huella(texto: String): String {
        val ks = keystore()
        val k = ks.getKey(ALIAS_PIN, null) as? SecretKey ?: KeyGenerator
            .getInstance(KeyProperties.KEY_ALGORITHM_HMAC_SHA256, KEYSTORE)
            .apply { init(KeyGenParameterSpec.Builder(ALIAS_PIN, KeyProperties.PURPOSE_SIGN).build()) }
            .generateKey()
        val mac = Mac.getInstance("HmacSHA256").apply { init(k) }
        return Base64.encodeToString(mac.doFinal(texto.toByteArray(Charsets.UTF_8)), Base64.NO_WRAP)
    }

    private fun keystore() = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun crearMaestra(): SecretKey = KeyGenerator
        .getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        .apply {
            init(
                KeyGenParameterSpec.Builder(ALIAS_MAESTRA, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build()
            )
        }
        .generateKey()

    private fun cerrar(k: SecretKey, datos: ByteArray): ByteArray {
        val c = Cipher.getInstance(AES_GCM).apply { init(Cipher.ENCRYPT_MODE, k) }
        return c.iv + c.doFinal(datos)
    }

    private fun abrir(k: SecretKey, datos: ByteArray): ByteArray {
        val c = Cipher.getInstance(AES_GCM)
        c.init(Cipher.DECRYPT_MODE, k, GCMParameterSpec(TAG_BITS, datos, 0, IV))
        return c.doFinal(datos, IV, datos.size - IV)
    }
}
