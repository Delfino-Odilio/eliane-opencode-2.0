package com.eliane.v2.chat

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class ChatMessage(val autor: String, val texto: String, val ts: Long = System.currentTimeMillis())

/**
 * Historico leve em arquivo JSON no filesDir (Fase 1).
 * Justificativa: sem dependencia nova, suficiente para validar fluxo;
 * migrar para Room na Fase 5 (busca, fixar, renomear) sem perder dados
 * (formato versionado abaixo). Memoria pessoal fica em memory/ (Fase 5).
 */
class ChatStore(context: Context) {
    private val file = File(context.filesDir, "historico-v1.json")
    fun carregar(): List<ChatMessage> = runCatching {
        val arr = JSONObject(file.readText()).getJSONArray("mensagens")
        List(arr.length()) { i ->
            val o = arr.getJSONObject(i)
            ChatMessage(o.getString("autor"), o.getString("texto"), o.optLong("ts"))
        }
    }.getOrDefault(emptyList())

    fun salvar(mensagens: List<ChatMessage>) {
        val arr = JSONArray()
        mensagens.takeLast(500).forEach {
            arr.put(JSONObject().put("autor", it.autor).put("texto", it.texto).put("ts", it.ts))
        }
        file.writeText(JSONObject().put("versao", 1).put("mensagens", arr).toString())
    }
}
