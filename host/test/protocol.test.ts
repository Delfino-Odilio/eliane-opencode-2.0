import { test, expect } from "bun:test";
import { createHandler, redact, type Engine } from "../src/protocol";

function fakeEngine(): Engine & { closed: boolean } {
  const e = {
    closed: false,
    async createSession(dir: string) { return { id: "ses_fake_" + dir.length }; },
    async prompt(sessionID: string, text: string) { return { sessionID, echo: text }; },
    async abort() { return { aborted: true }; },
    async subscribeEvents(onEvent: (ev: unknown) => void) {
      onEvent({ type: "session.created" });
      return () => {};
    },
    async close() { e.closed = true; },
  };
  return e;
}

test("ping, sessao, prompt, abort, shutdown via NDJSON", async () => {
  const out: any[] = [];
  const engine = fakeEngine();
  const handle = createHandler(engine, "/tmp/ws", (m) => out.push(m));
  expect(await handle('{"id":1,"method":"ping"}')).toBe(true);
  expect(out.at(-1).result.pong).toBe(true);
  await handle('{"id":2,"method":"session.create","params":{}}');
  const sid = out.find((m) => m.id === 2).result.sessionID;
  expect(sid).toStartWith("ses_fake_");
  expect(out.some((m) => m.type === "event")).toBe(true);
  await handle(JSON.stringify({ id: 3, method: "session.prompt", params: { sessionID: sid, text: "oi" } }));
  expect(out.find((m) => m.id === 3).result.echo).toBe("oi");
  await handle(JSON.stringify({ id: 4, method: "session.abort", params: { sessionID: sid } }));
  expect(out.find((m) => m.id === 4).result.aborted).toBe(true);
  expect(await handle('{"id":5,"method":"shutdown"}')).toBe(false);
  expect(engine.closed).toBe(true);
});

test("erros estruturados e redacao de segredos", async () => {
  const out: any[] = [];
  const handle = createHandler(fakeEngine(), "/tmp", (m) => out.push(m));
  await handle("nao-json");
  expect(out.at(-1).error.code).toBe("bad_json");
  await handle('{"id":9,"method":"session.prompt","params":{}}');
  expect(out.at(-1).error.code).toBe("bad_params");
  expect(redact("falha sk-1234567890abcdef")).not.toContain("sk-1234");
});

import { normalizarEvento } from "../src/events";
test("normaliza eventos reais 2.6.7 para timeline", () => {
  const t = normalizarEvento({ type: "session.text.delta", properties: { sessionID: "ses_1", delta: "Ola" } });
  expect(t.tipo).toBe("text.delta"); expect(t.resumo).toBe("Ola"); expect(t.sessionID).toBe("ses_1");
  const tool = normalizarEvento({ type: "session.tool.called", properties: { tool: "edit", part: { state: { input: { filePath: "a.ts" } } } } });
  expect(tool.tipo).toBe("tool.start"); expect(tool.resumo).toContain("edit");
  const perm = normalizarEvento({ type: "permission.asked", properties: { title: "Executar comando?" } });
  expect(perm.tipo).toBe("permission.request");
  const idle = normalizarEvento({ type: "session.idle", properties: {} });
  expect(idle.tipo).toBe("session.idle");
  const seg = normalizarEvento({ type: "session.tool.success", properties: { output: "sk-1234567890abcdef" } });
  expect(JSON.stringify(seg.detalhe)).not.toContain("sk-1234");
});
