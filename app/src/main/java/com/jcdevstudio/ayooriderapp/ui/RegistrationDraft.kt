package com.jcdevstudio.ayooriderapp.ui

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import android.util.Base64
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import com.jcdevstudio.ayooriderapp.core.config.AppEnvironment
import org.json.JSONObject
import java.io.File
import java.security.KeyStore
import java.security.MessageDigest
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

// App-private, encrypted, excluded from backup. Each field is committed when changed.
internal class RegistrationDraft(context: Context, identityScope: String = "") {
    private val namespace = MessageDigest.getInstance("SHA-256").digest((AppEnvironment.apiBaseUrl + if(identityScope.isBlank()) "" else "|google:$identityScope").toByteArray()).joinToString("") { "%02x".format(it) }
    private val directory = File(context.noBackupFilesDir, "registration-draft/$namespace").apply { mkdirs() }
    private var closed = false
    private val writer = java.util.concurrent.Executors.newSingleThreadExecutor()
    private var warned = false
    private val appContext = context.applicationContext
    private fun secret(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        val alias = "ayoo.registration.draft.v1"
        return (store.getKey(alias, null) as? SecretKey) ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }
    private fun file(key: String) = AtomicFile(File(directory, key))
    @Suppress("UNCHECKED_CAST")
    fun <T> read(key: String, fallback: T): T = runCatching {
        val raw = file(key).readFully()
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secret(), GCMParameterSpec(128, raw.copyOfRange(0, 12)))
        val json = JSONObject(String(cipher.doFinal(raw.copyOfRange(12, raw.size)), Charsets.UTF_8))
        val value: Any? = when (json.getString("kind")) {
            "null" -> null
            "bytes" -> Base64.decode(json.getString("value"), Base64.NO_WRAP)
            "map" -> json.getJSONObject("value").let { objectValue -> objectValue.keys().asSequence().associateWith { Base64.decode(objectValue.getString(it), Base64.NO_WRAP) } }
            "int" -> json.getInt("value")
            "double" -> json.getDouble("value")
            "boolean" -> json.getBoolean("value")
            else -> json.getString("value")
        }
        // Older versions wrote Boolean draft fields as strings. Normalize those
        // before returning T: the unchecked generic cast alone cannot catch them.
        val compatible: Any? = when (fallback) {
            is Boolean -> when (value) {
                is Boolean -> value
                is String -> value.toBooleanStrictOrNull() ?: fallback
                else -> fallback
            }
            is String -> value as? String ?: fallback
            is Int -> value as? Int ?: fallback
            is Double -> value as? Double ?: fallback
            is ByteArray -> value as? ByteArray ?: fallback
            is Map<*, *> -> value as? Map<*, *> ?: fallback
            else -> if (fallback == null && (key == "latitude" || key == "longitude")) value as? Double else value
        }
        compatible as T
    }.getOrDefault(fallback)
    private fun writeSaved(key: String, value: Any?) {
        if(closed) return
        val json = JSONObject()
        when(value) {
            null -> json.put("kind", "null")
            is ByteArray -> { json.put("kind", "bytes"); json.put("value", Base64.encodeToString(value, Base64.NO_WRAP)) }
            is Map<*, *> -> { json.put("kind", "map"); val data=JSONObject(); value.forEach { (k,v) -> data.put(k.toString(), Base64.encodeToString(v as ByteArray, Base64.NO_WRAP)) }; json.put("value", data) }
            is Boolean -> { json.put("kind", "boolean"); json.put("value", value) }
            is Int -> { json.put("kind", "int"); json.put("value", value) }
            is Double -> { json.put("kind", "double"); json.put("value", value) }
            else -> { json.put("kind", "string"); json.put("value", value.toString()) }
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secret())
        val encrypted = cipher.iv + cipher.doFinal(json.toString().toByteArray(Charsets.UTF_8))
        val target = file(key)
        val output = target.startWrite()
        try { output.write(encrypted); target.finishWrite(output) } catch(e: Exception) { target.failWrite(output); throw e }
    }
    fun write(key: String, value: Any?) {
        writer.execute {
            try { writeSaved(key,value) } catch(_: Exception) {
                if(!warned) { warned=true; android.os.Handler(android.os.Looper.getMainLooper()).post { android.widget.Toast.makeText(appContext,"Draft could not be saved. Keep the app open until you finish.",android.widget.Toast.LENGTH_LONG).show() } }
            }
        }
    }
    fun clear() { writer.execute { closed=true; directory.listFiles()?.forEach { it.delete() } } }
}

@Composable
internal fun rememberRegistrationDraft(identityScope: String = ""): RegistrationDraft {
    val context=LocalContext.current
    return remember(identityScope) { RegistrationDraft(context.applicationContext, identityScope) }
}

@Composable
internal fun <T> rememberDraftState(draft: RegistrationDraft, key: String, initial: T): MutableState<T> = remember(draft,key) {
    object : MutableState<T> {
        private val state=mutableStateOf(draft.read(key,initial))
        override var value: T
            get()=state.value
            set(value) { draft.write(key,value); state.value=value }
        override fun component1(): T = value
        override fun component2(): (T) -> Unit = { value=it }
    }
}
