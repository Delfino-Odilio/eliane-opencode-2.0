package com.eliane.v2.chat

import org.json.JSONObject

/**
 * Item da timeline ao vivo do OpenCode (requisito do dono, Fase 3):
 * a interface mostra o que o motor esta fazendo, nao so um spinner.
 * Tipos estaveis vindos do host (host/src/events.ts), normalizados dos
 * eventos reais session.* / permission.* / file.* do SDK 2.6.7.
 */
data class Atividade(
    val tipo: String,          // status|text.delta|reasoning.delta|tool.start|...
    val tipoOriginal: String,  // ex.: session.tool.called
    val ts: Long,
    val sessionID: String?,
    val resumo: String,
    val detalhe: String?,      // JSON redigido, exibido ao expandir o card
) {
    val icone: String get() = when {
        tipo.startsWith("tool.") -> "🛠"
        tipo.startsWith("command.") -> "⌨"
        tipo == "file.change" -> "📄"
        tipo == "permission.request" -> "🔐"
        tipo.startsWith("reasoning") -> "💭"
        tipo.startsWith("text") -> "✍"
        tipo == "usage" -> "📊"
        tipo == "error" || tipo == "tool.error" -> "⚠"
        tipo == "session.idle" -> "✅"
        else -> "•"
    }
    val rotulo: String get() = when (tipo) {
        "status" -> "Trabalhando"
        "text.delta", "text.start" -> "Escrevendo resposta"
        "reasoning.delta", "reasoning.start" -> "Raciocinando"
        "tool.start" -> "Ferramenta iniciada"
        "tool.progress" -> "Ferramenta em andamento"
        "tool.end" -> "Ferramenta concluida"
        "tool.error" -> "Ferramenta falhou"
        "command.start" -> "Comando iniciado"
        "command.end" -> "Comando concluido"
        "file.change" -> "Arquivo alterado"
        "permission.request" -> "Aguardando sua permissao"
        "permission.replied" -> "Permissao respondida"
        "usage" -> "Tokens/custo"
        "session.idle" -> "Concluido"
        "error" -> "Erro"
        else -> tipoOriginal
    }
    companion object {
        fun deJson(o: JSONObject) = Atividade(
            tipo = o.optString("tipo", "outro"),
            tipoOriginal = o.optString("tipoOriginal"),
            ts = o.optLong("ts"),
            sessionID = o.optString("sessionID").ifBlank { null },
            resumo = o.optString("resumo"),
            detalhe = o.optJSONObject("detalhe")?.toString(2),
        )
    }
}
