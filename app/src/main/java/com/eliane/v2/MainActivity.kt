package com.eliane.v2

import android.Manifest
import android.content.pm.PackageManager
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.compose.foundation.clickable
import com.eliane.v2.chat.Atividade
import com.eliane.v2.chat.ChatMessage
import com.eliane.v2.chat.ChatStore
import com.eliane.v2.opencode.EngineStatus
import com.eliane.v2.opencode.OpenCodeBridge
import com.eliane.v2.voice.VoiceController
import kotlinx.coroutines.launch

enum class Modo { LOCAL, ONLINE }

class MainActivity : ComponentActivity() {
    private lateinit var bridge: OpenCodeBridge
    private lateinit var voice: VoiceController
    private var onMicPermitido: (() -> Unit)? = null
    private val pedirMic = registerForActivityResult(
        ActivityResultContracts.RequestPermission()) { ok -> if (ok) onMicPermitido?.invoke() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        bridge = OpenCodeBridge(this)
        voice = VoiceController(this).apply { initTts() }
        bridge.start()
        val store = ChatStore(this)
        setContent {
            MaterialTheme {
                TelaChat(bridge, store,
                    onMic = { onTexto ->
                        val ouvir = { voice.ouvir(onTexto) { /* erro mostrado na tela via callback */ } }
                        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                            == PackageManager.PERMISSION_GRANTED) ouvir()
                        else { onMicPermitido = ouvir; pedirMic.launch(Manifest.permission.RECORD_AUDIO) }
                    },
                    onFalar = { voice.falar(it) },
                    onPararFala = { voice.interromperFala() })
            }
        }
    }
    override fun onDestroy() { voice.liberar(); bridge.stop(); super.onDestroy() }
}

@Composable
fun TelaChat(bridge: OpenCodeBridge, store: ChatStore,
             onMic: ((String) -> Unit) -> Unit, onFalar: (String) -> Unit, onPararFala: () -> Unit) {
    val status by bridge.status.collectAsState()
    var modo by remember { mutableStateOf(Modo.LOCAL) } // padrao do dono: local (OpenCode embarcado)
    var mensagens by remember { mutableStateOf(store.carregar()) }
    var entrada by remember { mutableStateOf("") }
    var sessionID by remember { mutableStateOf<String?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var vozAtiva by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    // Timeline ao vivo: tudo que o OpenCode esta fazendo (sem fingir atividade).
    var atividades by remember { mutableStateOf<List<Atividade>>(emptyList()) }
    var textoParcial by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        bridge.events.collect { ev ->
            val a = Atividade.deJson(ev)
            if (a.tipo == "text.delta") textoParcial += a.resumo
            if (a.tipo == "session.idle") textoParcial = ""
            // deltas de texto nao viram card um a um: vao para o balao parcial
            if (a.tipo != "text.delta" && a.tipo != "reasoning.delta")
                atividades = (atividades + a).takeLast(200)
            else if (atividades.lastOrNull()?.tipo != a.tipo)
                atividades = (atividades + a.copy(resumo = "…")).takeLast(200)
        }
    }

    fun registrar(m: ChatMessage) { mensagens = mensagens + m; store.salvar(mensagens) }

    fun enviar(textoBruto: String) {
        val texto = textoBruto.trim(); if (texto.isEmpty() || ocupado) return
        entrada = ""; registrar(ChatMessage("voce", texto))
        if (status != EngineStatus.Pronto) {
            registrar(ChatMessage("sistema",
                "Motor OpenCode indisponivel agora (${status}). Nenhuma resposta foi inventada."))
            return
        }
        ocupado = true
        scope.launch {
            try {
                val sid = sessionID ?: bridge.createSession().also { sessionID = it }
                val resp = bridge.prompt(sid, texto)
                val resposta = resp.optString("text").ifBlank { resp.toString() }
                registrar(ChatMessage("eliane", resposta))
                if (vozAtiva) onFalar(resposta)
            } catch (e: Exception) {
                registrar(ChatMessage("sistema", "Erro do motor: ${e.message}"))
            } finally { ocupado = false }
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Text("Eliane 2.0", style = MaterialTheme.typography.headlineMedium)
        Text(when (val s = status) {
            EngineStatus.Pronto -> "Motor: OpenCode embarcado pronto"
            EngineStatus.Iniciando -> "Motor: iniciando OpenCode embarcado..."
            EngineStatus.Parado -> "Motor: parado"
            is EngineStatus.HostAusente -> "Motor: ${s.detalhe}"
            is EngineStatus.Erro -> "Motor: erro — ${s.detalhe}"
        }, style = MaterialTheme.typography.bodySmall)
        Row(Modifier.padding(vertical = 8.dp)) {
            // Local = OpenCode embarcado no aparelho (provedor pode ser online).
            // Modelo 100% offline e outra peca, pesada, ainda NAO incluida (ver docs/VIABILIDADE.md).
            FilterChip(selected = modo == Modo.LOCAL, onClick = { modo = Modo.LOCAL },
                label = { Text("Local (embarcado)") })
            Spacer(Modifier.width(8.dp))
            FilterChip(selected = modo == Modo.ONLINE, onClick = { modo = Modo.ONLINE },
                label = { Text("Online (provedor)") })
        }
        if (modo == Modo.LOCAL) Text(
            "Aviso honesto: 'local' aqui e o OpenCode rodando no aparelho; sem modelo offline " +
            "instalado, as respostas ainda dependem do provedor configurado.",
            style = MaterialTheme.typography.bodySmall)
        if (atividades.isNotEmpty() || textoParcial.isNotEmpty()) {
            Text("Atividade do OpenCode (ao vivo)", style = MaterialTheme.typography.titleSmall)
            LazyColumn(Modifier.heightIn(max = 220.dp).fillMaxWidth()) {
                items(atividades) { a -> CardAtividade(a) { aprovado ->
                    val pid = a.detalhe?.let { runCatching {
                        org.json.JSONObject(it).optString("id").ifBlank {
                            org.json.JSONObject(it).optString("permissionID") } }.getOrNull() }
                    if (!pid.isNullOrBlank()) scope.launch {
                        runCatching { bridge.replyPermission(pid, aprovado) }
                            .onFailure { registrar(ChatMessage("sistema", "Permissao: ${it.message}")) }
                    } else registrar(ChatMessage("sistema",
                        "Pedido de permissao sem id utilizavel no evento; nao foi respondido."))
                } }
                if (textoParcial.isNotEmpty()) item {
                    Text("✍ Eliane (escrevendo): $textoParcial", Modifier.padding(vertical = 4.dp))
                }
            }
        }
        LazyColumn(Modifier.weight(1f).fillMaxWidth()) {
            items(mensagens) { m ->
                Text("${m.autor}: ${m.texto}", Modifier.padding(vertical = 4.dp))
            }
        }
        if (ocupado) Row {
            CircularProgressIndicator(Modifier.size(20.dp))
            Text("  Executando tarefa...", Modifier.padding(start = 4.dp))
            TextButton(onClick = { scope.launch { sessionID?.let { bridge.abort(it) } } }) { Text("Cancelar") }
        }
        Row(Modifier.fillMaxWidth()) {
            OutlinedTextField(entrada, { entrada = it }, Modifier.weight(1f),
                placeholder = { Text("Mensagem para a Eliane") })
            Button(onClick = { vozAtiva = true; onPararFala(); onMic { enviar(it) } }) { Text("🎤") }
            Button(onClick = { vozAtiva = false; enviar(entrada) }, enabled = !ocupado) { Text("Enviar") }
        }
    }
}


@Composable
fun CardAtividade(a: Atividade, onPermissao: (Boolean) -> Unit) {
    var expandido by remember { mutableStateOf(false) }
    Card(Modifier.fillMaxWidth().padding(vertical = 2.dp).clickable { expandido = !expandido }) {
        Column(Modifier.padding(8.dp)) {
            Text("${a.icone} ${a.rotulo}" + if (a.resumo.isNotBlank() && a.resumo != a.tipoOriginal) " — ${a.resumo}" else "")
            if (a.tipo == "permission.request") Row {
                Button(onClick = { onPermissao(true) }) { Text("Aprovar") }
                Spacer(Modifier.width(8.dp))
                OutlinedButton(onClick = { onPermissao(false) }) { Text("Negar") }
            }
            if (expandido && !a.detalhe.isNullOrBlank())
                Text(a.detalhe, style = MaterialTheme.typography.bodySmall)
        }
    }
}
