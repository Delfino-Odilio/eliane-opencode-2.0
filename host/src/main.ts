// Entrada do host embarcado: NDJSON em stdin/stdout, logs em stderr.
// Uso: eliane-host [--workspace DIR] [--database ARQUIVO]
// Env: ELIANE_WORKSPACE, ELIANE_DATABASE. Nenhuma chave embutida:
// provedores sao configurados pelo usuario (config do OpenCode / app).
import { createHandler } from "./protocol";
import { createOpenCodeEngine } from "./engine-opencode";

const args = process.argv.slice(2);
function arg(name: string): string | undefined {
  const i = args.indexOf(name);
  return i >= 0 ? args[i + 1] : undefined;
}
const workspace = arg("--workspace") ?? process.env.ELIANE_WORKSPACE ?? process.cwd();
const database = arg("--database") ?? process.env.ELIANE_DATABASE;

const emit = (msg: Record<string, unknown>) => process.stdout.write(JSON.stringify(msg) + "\n");
const engine = await createOpenCodeEngine(database);
const handle = createHandler(engine, workspace, emit);
emit({ type: "ready", engine: "opencode-sdk", workspace });

const decoder = new TextDecoder();
let buffer = "";
for await (const chunk of process.stdin) {
  buffer += decoder.decode(chunk as Uint8Array, { stream: true });
  let nl: number;
  while ((nl = buffer.indexOf("\n")) >= 0) {
    const line = buffer.slice(0, nl).trim();
    buffer = buffer.slice(nl + 1);
    if (!line) continue;
    // Nao aguardar prompt longo para nao bloquear ping/abort/shutdown.
    handle(line).then((keep) => { if (!keep) process.exit(0); });
  }
}
await engine.close();
