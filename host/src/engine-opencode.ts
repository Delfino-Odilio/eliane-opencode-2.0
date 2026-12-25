// Motor real: OpenCode embarcado via @opencode/sdk (router HTTP em memoria,
// sem listener). API conforme README oficial do pacote 2.6.7 e
// https://opencode.ai/docs/build/sdk/
import { OpenCode } from "@opencode/sdk";
import type { Engine } from "./protocol";

export async function createOpenCodeEngine(databasePath?: string): Promise<Engine> {
  const oc: any = await OpenCode.create({
    ...(databasePath ? { database: { path: databasePath } } : {}),
    log: { level: "warn", emit: (e: any) => console.error("[opencode]", e?.message ?? "") },
  });
  return {
    async createSession(directory: string) {
      const s = await oc.sessions.create({ location: { directory } });
      return { id: s.id };
    },
    async prompt(sessionID: string, text: string) {
      return oc.sessions.prompt({ sessionID, text });
    },
    async abort(sessionID: string) {
      if (typeof oc.sessions.abort !== "function")
        throw Object.assign(new Error("abort nao exposto nesta versao do SDK"), { code: "unsupported" });
      return oc.sessions.abort({ sessionID });
    },
    async replyPermission(permissionID: string, approved: boolean) {
      // API exata a confirmar contra tipos do client na Fase 2/3 (CI/aparelho).
      const fn = oc.permissions?.reply ?? oc.permission?.reply ?? oc.sessions?.permission?.reply;
      if (typeof fn !== "function")
        throw Object.assign(new Error("permissions.reply nao exposto nesta versao do SDK"), { code: "unsupported" });
      return fn.call(oc.permissions ?? oc.permission ?? oc.sessions, {
        permissionID, response: approved ? "once" : "reject",
      });
    },
    async subscribeEvents(onEvent) {
      const sub = await oc.events.subscribe();
      const stream: AsyncIterable<unknown> = sub?.stream ?? sub;
      let alive = true;
      (async () => {
        try { for await (const ev of stream) { if (!alive) break; onEvent(ev); } }
        catch (err) { console.error("[host] eventos encerrados:", (err as Error)?.message); }
      })();
      return () => { alive = false; sub?.unsubscribe?.(); sub?.close?.(); };
    },
    async close() { await oc.close(); },
  };
}
