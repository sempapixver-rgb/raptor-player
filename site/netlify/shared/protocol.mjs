/**
 * Aceita o endereço da lista em http:// ou https://.
 *
 * A página de ativação é https, mas muitos provedores de IPTV só respondem
 * em http (ou só em https) na porta 8080. Testamos os dois protocolos no
 * servidor e gravamos para o MAC da TV aquele que realmente responde.
 */

function splitUrl(raw) {
  const value = String(raw || "").trim();
  const match = /^(https?):\/\/(.+)$/i.exec(value);
  if (!match) return { scheme: "http", rest: value.replace(/^\/+/, ""), valid: false };
  return { scheme: match[1].toLowerCase(), rest: match[2], valid: true };
}

export function otherSchemeUrl(raw) {
  const { scheme, rest, valid } = splitUrl(raw);
  if (!valid || !rest) return "";
  return (scheme === "http" ? "https://" : "http://") + rest;
}

async function responds(url, timeoutMs = 2500) {
  const controller = new AbortController();
  const timer = setTimeout(() => controller.abort(), timeoutMs);
  try {
    const response = await fetch(url, {
      method: "GET",
      headers: { "User-Agent": "Raptor/1.0", Range: "bytes=0-255" },
      redirect: "follow",
      signal: controller.signal,
    });
    // Qualquer resposta HTTP (inclusive 401/404) prova que o protocolo
    // conecta; o que importa é descartar o protocolo que nem abre conexão.
    await response.body?.cancel().catch(() => {});
    return true;
  } catch {
    return false;
  } finally {
    clearTimeout(timer);
  }
}

/** Devolve o URL que responde, testando o informado e depois o oposto. */
export async function detectWorkingUrl(raw) {
  const value = String(raw || "").trim();
  const { scheme, rest, valid } = splitUrl(value);
  if (!valid || !rest) return value;

  const first = `${scheme}://${rest}`;
  const second = `${scheme === "http" ? "https" : "http"}://${rest}`;
  if (await responds(first)) return first;
  if (await responds(second)) return second;
  return first;
}

export function urlProtocol(raw) {
  const { scheme, valid } = splitUrl(raw);
  return valid ? scheme : "http";
}
