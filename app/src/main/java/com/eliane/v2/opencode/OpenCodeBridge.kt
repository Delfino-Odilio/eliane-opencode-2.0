package com.eliane.v2.opencode

import android.content.Context
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.*
import org.json.JSONObject
import java.io.File
import java.util.concurrent.atomic.AtomicLong

/** Estado real do motor. HostAusente nunca finge resposta. */
sealed interface EngineStatus {
    data object Parado : EngineStatus
    data object Iniciando : EngineStatus
    data object Pronto : EngineStatus
    data class HostAusente(val detalhe: String) : EngineStatus
    data class Erro(val detalhe: String) : EngineStatus
}

/**
 * Ponte Kotlin <-> host OpenCode embarcado.
 * Inicia `nativeLibraryDir/libeliane_host.so` (ELF aarch64/Bionic) e fala
 * NDJSON em stdin/stdout. Sem localhost, sem TCP, sem Termux.
 */
class OpenCodeBridge(context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var process: Process? = null
    private val nextId = AtomicLong(1)
    private val pending = mutableMapOf<Long, CompletableDeferred<JSONObject>>()

    val status = MutableStateFlow<EngineStatus>(EngineStatus.Parado)
    val events = MutableSharedFlow<JSONObject>(extraBufferCapacity = 64)

    fun start() {
        if (process?.isAlive == true) return
        val host = File(appContext.applicationInfo.nativeLibraryDir, "libeliane_host.so")
        if (!host.exists()) {
            status.value = EngineStatus.HostAusente(
                "Host OpenCode nao embutido neste APK (libeliane_host.so ausente). " +
                "Gere pelo CI (bun build --compile --target=bun-android-arm64) e reinstale.")
            return
        }
        status.value = EngineStatus.Iniciando
        scope.launch {
            try {
                val workspace = File(appContext.filesDir, "workspace").apply { mkdirs() }
                val db = File(appContext.filesDir, "opencode-sessions.db")
                val p = ProcessBuilder(host.absolutePath,
                    "--workspace", workspace.absolutePath,
                    "--database", db.absolutePath)
                    .redirectErrorStream(false)
                    .start()
                process = p
                launch { // stderr -> log, sem segredos (host ja redige)
                    p.errorStream.bufferedReader().forEachLine { android.util.Log.w("ElianeHost", it) }
                }
                launch { // stdout NDJSON
                    p.inputStream.bufferedReader().forEachLine { line -> onLine(line) }
                    if (status.value == EngineStatus.Pronto || status.value == EngineStatus.Iniciando)
                        status.value = EngineStatus.Erro("Host encerrou inesperadamente.")
                }
                val pong = request("ping", JSONObject(), timeoutMs = 30_000)
                status.value = if (pong.optBoolean("pong")) EngineStatus.Pronto
                               else EngineStatus.Erro("Ping sem pong: $pong")
            } catch (e: Exception) {
                status.value = EngineStatus.Erro("Falha ao iniciar host: ${e.message}")
            }
        }
    }

    private fun onLine(line: String) {
        val msg = runCatching { JSONObject(line) }.getOrNull() ?: return
        when (msg.optString("type")) {
            "event" -> events.tryEmit(msg.optJSONObject("event") ?: JSONObject())
            "result", "error" -> {
                val id = msg.optLong("id", -1)
                synchronized(pending) { pending.remove(id) }?.complete(msg)
            }
        }
    }

    suspend fun request(method: String, params: JSONObject, timeoutMs: Long = 120_000): JSONObject {
        val p = process ?: throw IllegalStateException("Host nao iniciado")
        val id = nextId.getAndIncrement()
        val deferred = CompletableDeferred<JSONObject>()
        synchronized(pending) { pending[id] = deferred }
        val line = JSONObject().put("id", id).put("method", method).put("params", params).toString()
        withContext(Dispatchers.IO) {
            p.outputStream.write((line + "\n").toByteArray(Charsets.UTF_8)); p.outputStream.flush()
        }
        val resp = withTimeout(timeoutMs) { deferred.await() }
        if (resp.optString("type") == "error") {
            val err = resp.optJSONObject("error")
            throw IllegalStateException("${err?.optString("code")}: ${err?.optString("message")}")
        }
        return resp.optJSONObject("result") ?: JSONObject()
    }

    suspend fun createSession(): String =
        request("session.create", JSONObject()).getString("sessionID")

    suspend fun prompt(sessionID: String, text: String): JSONObject =
        request("session.prompt", JSONObject().put("sessionID", sessionID).put("text", text))

    suspend fun abort(sessionID: String) {
        runCatching { request("session.abort", JSONObject().put("sessionID", sessionID), 10_000) }
    }

    suspend fun replyPermission(permissionID: String, approved: Boolean) {
        request("permission.reply",
            JSONObject().put("permissionID", permissionID).put("approved", approved), 15_000)
    }

    fun stop() {
        scope.launch { runCatching { request("shutdown", JSONObject(), 5_000) } }
        process?.destroy(); process = null
        status.value = EngineStatus.Parado
    }
}
