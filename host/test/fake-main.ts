// Host falso SO para testar transporte NDJSON + ausencia de listener.
// NAO e o motor: motor real e src/main.ts com @opencode/sdk.
import { createHandler, type Engine } from "../src/protocol";
const engine: Engine = {
  async createSession() { return { id: "ses_fake" }; },
  async prompt(_id, text) { return { text: "eco: " + text }; },
  async abort() { return { aborted: true }; },
  async subscribeEvents(onEvent) { onEvent({ type: "fake.ready" }); return () => {}; },
  async close() {},
};
const emit = (m: Record<string, unknown>) => process.stdout.write(JSON.stringify(m) + "\n");
const handle = createHandler(engine, "/tmp", emit);
emit({ type: "ready", engine: "fake" });
let buf = "";
for await (const chunk of process.stdin) {
  buf += new TextDecoder().decode(chunk as Uint8Array);
  let i: number;
  while ((i = buf.indexOf("\n")) >= 0) {
    const line = buf.slice(0, i).trim(); buf = buf.slice(i + 1);
    if (line) handle(line).then((keep) => { if (!keep) process.exit(0); });
  }
}
