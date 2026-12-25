// Normalizacao dos eventos reais do OpenCode 2.6.7 (nomes lidos em
// @opencode/schema event-manifest.d.ts) para tipos estaveis da interface.
// Nada essencial e filtrado: tipo original e payload util sao preservados,
// com redacao de segredos e truncamento de saidas enormes.
import { redact } from "./protocol";

export type TipoAtividade =
  | "status" | "text.delta" | "text.start" | "text.end"
  | "reasoning.delta" | "reasoning.start" | "reasoning.end"
  | "tool.start" | "tool.progress" | "tool.end" | "tool.error"
  | "file.change" | "command.start" | "command.end"
  | "permission.request" | "permission.replied"
  | "usage" | "session.idle" | "session.created" | "error" | "outro";

const MAPA: Record<string, TipoAtividade> = {
  "session.execution.started": "status",
  "session.execution.succeeded": "status",
  "session.execution.failed": "error",
  "session.execution.interrupted": "status",
  "session.status": "status",
  "session.step.started": "status",
  "session.step.ended": "status",
  "session.step.failed": "error",
  "session.step.first-token": "status",
  "session.step.streamed": "status",
  "session.text.delta": "text.delta",
  "session.text.started": "text.start",
  "session.text.ended": "text.end",
  "session.reasoning.delta": "reasoning.delta",
  "session.reasoning.started": "reasoning.start",
  "session.reasoning.ended": "reasoning.end",
  "session.tool.called": "tool.start",
  "session.tool.input.started": "tool.start",
  "session.tool.input.delta": "tool.progress",
  "session.tool.input.ended": "tool.progress",
  "session.tool.progress": "tool.progress",
  "session.tool.success": "tool.end",
  "session.tool.failed": "tool.error",
  "session.shell.started": "command.start",
  "session.shell.ended": "command.end",
  "command.executed": "command.end",
  "file.edited": "file.change",
  "filesystem.changed": "file.change",
  "permission.asked": "permission.request",
  "permission.replied": "permission.replied",
  "session.usage.updated": "usage",
  "session.idle": "session.idle",
  "session.created": "session.created",
  "session.retry.scheduled": "status",
  "session.compaction.started": "status",
  "session.compaction.delta": "reasoning.delta",
  "session.compaction.ended": "status",
  "session.compaction.failed": "error",
};

export interface Atividade {
  tipo: TipoAtividade;
  tipoOriginal: string;
  ts: number;
  sessionID?: string;
  resumo: string;
  detalhe?: unknown;
}

function texto(v: unknown): string | undefined {
  return typeof v === "string" && v ? v : undefined;
}

export function normalizarEvento(bruto: unknown): Atividade {
  const e = (bruto ?? {}) as Record<string, any>;
  const props = (e.properties ?? e.data ?? e) as Record<string, any>;
  const tipoOriginal = texto(e.type) ?? "desconhecido";
  const tipo = MAPA[tipoOriginal] ?? "outro";
  const sessionID = texto(props.sessionID) ?? texto(props.sessionId) ?? texto(e.sessionID);
  const delta = texto(props.delta) ?? texto(props.text) ?? texto(props.part?.text);
  const ferramenta = texto(props.tool) ?? texto(props.name) ?? texto(props.part?.tool);
  const arquivo = texto(props.file) ?? texto(props.path) ?? texto(props.part?.state?.input?.filePath);
  const comando = texto(props.command) ?? texto(props.part?.state?.input?.command);
  const resumo =
    tipo === "text.delta" || tipo === "reasoning.delta" ? (delta ?? "") :
    tipo.startsWith("tool.") ? `${ferramenta ?? "ferramenta"}${arquivo ? " · " + arquivo : ""}` :
    tipo.startsWith("command.") ? (comando ?? "comando") :
    tipo === "file.change" ? (arquivo ?? "arquivo alterado") :
    tipo === "permission.request" ? (texto(props.title) ?? texto(props.permission) ?? "permissao solicitada") :
    tipo === "usage" ? "uso de tokens/custo atualizado" :
    tipoOriginal;
  let detalhe: unknown;
  try {
    const s = redact(JSON.stringify(props));
    detalhe = JSON.parse(s.length > 8000 ? s.slice(0, 8000) + "…[truncado]" : s);
  } catch { detalhe = undefined; }
  return { tipo, tipoOriginal, ts: Date.now(), sessionID, resumo: redact(resumo).slice(0, 500), detalhe };
}
