package com.eliane.v2.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Segredos do usuario (ex.: chave de provedor) cifrados com AES-GCM,
 * chave no Android Keystore. Nunca texto puro, nunca embutido no APK.
 * TODO Fase 4: tela de configuracao do provedor usando esta classe.
 */
class SecureStore(context: Context) {
    private val prefs = context.getSharedPreferences("segredos", Context.MODE_PRIVATE)
    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val gen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        gen.init(KeyGenParameterSpec.Builder(ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return gen.generateKey()
    }
    fun guardar(nome: String, valor: String) {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, chave()) }
        val dados = cipher.doFinal(valor.toByteArray(Charsets.UTF_8))
        prefs.edit()
            .putString("$nome.iv", Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString("$nome.ct", Base64.encodeToString(dados, Base64.NO_WRAP))
            .apply()
    }
    fun ler(nome: String): String? {
        val iv = prefs.getString("$nome.iv", null) ?: return null
        val ct = prefs.getString("$nome.ct", null) ?: return null
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, chave(),
            GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)))
        return String(cipher.doFinal(Base64.decode(ct, Base64.NO_WRAP)), Charsets.UTF_8)
    }
    companion object { private const val ALIAS = "eliane2-segredos" }
}
