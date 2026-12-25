// Stub intencional (ver package.json). O OpenCode importa este modulo de
// forma preguicosa, so quando o provedor Claude Agent e usado; nesse caso
// falhamos com erro claro em vez de fingir funcionamento.
const unavailable = () => {
  throw new Error(
    "Provedor Claude Agent indisponivel na Eliane 2.0 (Android/Bionic): " +
    "o Claude Agent SDK real exige binario glibc. Use outro provedor do OpenCode."
  );
};
export const query = unavailable;
export const createSdkMcpServer = unavailable;
export const tool = unavailable;
export default { query, createSdkMcpServer, tool };
