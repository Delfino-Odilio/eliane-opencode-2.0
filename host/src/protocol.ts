// Protocolo NDJSON entre o app Android (Kotlin) e o host OpenCode embarcado.
// Uma linha JSON por mensagem em stdin/stdout. Logs apenas em stderr.
// NENHUM listener TCP: proibido Bun.serve, net.createServer, localhost, 127.0.0.1.

import { normalizarEvento } from "./events";

export interface Engine {
  createSession(directory: string): Promise<{ id: string }>;
  prompt(sessionID: string, text: string): Promise<unknown>;
  abort(sessionID: string): Promise<unknown>;
  replyPermission?(permissionID: string, approved: boolean): Promise<unknown>;
  subscribeEvents(onEvent: (event: unknown) => void): Promise<() => void>;
  close(): Promise<void>;
}

export interface Request { id?: string | number; method: string; params?: Record<string, unknown> }
export type Emit = (msg: Record<string, unknown>) => void;

export function createHandler(engine: Engine, workspace: string, emit: Emit) {
  let unsubscribe: (() => void) | null = null;
  const inflight = new Set<Promise<unknown>>();
  async function ensureEvents() {
    if (!unsubscribe) {
      unsubscribe = await engine.subscribeEvents((event) =>
        emit({ type: "event", event: normalizarEvento(event) }));
    }
  }
  async function handleInner(line: string): Promise<boolean> {
    let req: Request;
    try { req = JSON.parse(line); }
    catch { emit({ type: "error", error: { code: "bad_json", message: "linha nao e JSON valido" } }); return true; }
    const id = req.id ?? null;
    try {
      switch (req.method) {
        case "ping":
          emit({ type: "result", id, result: { pong: true, engine: "opencode-sdk", workspace } });
          return true;
        case "session.create": {
          await ensureEvents();
          const dir = typeof req.params?.directory === "string" ? req.params.directory : workspace;
          const s = await engine.createSession(dir);
          emit({ type: "result", id, result: { sessionID: s.id } });
          return true;
        }
        case "session.prompt": {
          const sessionID = String(req.params?.sessionID ?? "");
          const text = String(req.params?.text ?? "");
          if (!sessionID || !text) throw Object.assign(new Error("sessionID e text sao obrigatorios"), { code: "bad_params" });
          const tarefa = engine.prompt(sessionID, text); inflight.add(tarefa);
          const result = await tarefa.finally(() => inflight.delete(tarefa));
          emit({ type: "result", id, result: safe(result) ?? { accepted: true } });
          return true;
        }
        case "session.abort": {
          const sessionID = String(req.params?.sessionID ?? "");
          if (!sessionID) throw Object.assign(new Error("sessionID obrigatorio"), { code: "bad_params" });
          emit({ type: "result", id, result: safe(await engine.abort(sessionID)) ?? { aborted: true } });
          return true;
        }
        case "permission.reply": {
          const permissionID = String(req.params?.permissionID ?? "");
          const approved = req.params?.approved === true;
          if (!permissionID) throw Object.assign(new Error("permissionID obrigatorio"), { code: "bad_params" });
          if (!engine.replyPermission)
            throw Object.assign(new Error("resposta de permissao nao exposta nesta versao do SDK"), { code: "unsupported" });
          emit({ type: "result", id, result: safe(await engine.replyPermission(permissionID, approved)) ?? { ok: true } });
          return true;
        }
        case "shutdown":
          await Promise.allSettled([...inflight]); // nao perder respostas pendentes
          emit({ type: "result", id, result: { bye: true } });
          if (unsubscribe) unsubscribe();
          await engine.close();
          return false;
        default:
          emit({ type: "error", id, error: { code: "unknown_method", message: `metodo desconhecido: ${req.method}` } });
          return true;
      }
    } catch (err) {
      const e = err as Error & { code?: string };
      emit({ type: "error", id, error: { code: e.code ?? "engine_error", message: redact(e.message ?? String(err)) } });
      return true;
    }
  }

  return function handle(line: string): Promise<boolean> {
    const tarefa = handleInner(line);
    if (!line.includes('"shutdown"')) {
      inflight.add(tarefa);
      tarefa.finally(() => inflight.delete(tarefa));
    }
    return tarefa;
  };
}

// Remove possiveis segredos de mensagens de erro antes de emitir/logar.
export function redact(s: string): string {
  return s.replace(/(sk-[A-Za-z0-9_-]{8,}|Bearer\s+\S+|api[_-]?key["']?\s*[:=]\s*\S+)/gi, "[redigido]");
}
function safe(v: unknown): unknown {
  try { return JSON.parse(JSON.stringify(v ?? null)); } catch { return { unserializable: true }; }
}
