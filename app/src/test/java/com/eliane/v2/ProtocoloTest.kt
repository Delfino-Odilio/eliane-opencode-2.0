package com.eliane.v2

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Test

/** Formato NDJSON esperado pelo host (host/src/protocol.ts). */
class ProtocoloTest {
    @Test fun linhaDePing() {
        val linha = JSONObject().put("id", 1).put("method", "ping")
            .put("params", JSONObject()).toString()
        val lido = JSONObject(linha)
        assertEquals("ping", lido.getString("method"))
        assertEquals(1, lido.getInt("id"))
    }
}
