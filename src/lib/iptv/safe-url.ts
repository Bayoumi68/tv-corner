export function isBlockedHost(hostname: string): boolean {
  const host = hostname.toLowerCase().replace(/\.$/, "").replace(/^\[|\]$/g, "");
  if (!host) return true;
  if (
    host === "localhost" ||
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    host.endsWith(".internal") ||
    host === "metadata.google.internal"
  ) {
    return true;
  }
  if (host.includes(":")) {
    return host === "::1" || host.startsWith("fe80") || host.startsWith("fc") || host.startsWith("fd");
  }
  const match = /^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$/.exec(host);
  if (!match) return false;
  const parts = match.slice(1).map(Number);
  if (parts.some((part) => part > 255)) return true;
  const a = parts[0] ?? 0;
  const b = parts[1] ?? 0;
  if (a === 0 || a === 10 || a === 127) return true;
  if (a === 169 && b === 254) return true;
  if (a === 172 && b >= 16 && b <= 31) return true;
  if (a === 192 && b === 168) return true;
  if (a === 100 && b >= 64 && b <= 127) return true;
  return false;
}

export function parseHttpUrl(raw: string): URL {
  let url: URL;
  try {
    url = new URL(raw);
  } catch {
    throw new Error("That link is not valid");
  }
  if (url.protocol !== "http:" && url.protocol !== "https:") {
    throw new Error("The link must be http or https");
  }
  return url;
}

export function assertPublicUrl(raw: string): URL {
  const url = parseHttpUrl(raw);
  if (isBlockedHost(url.hostname)) {
    throw new Error(
      "This server is on a private network and cannot be reached from outside. On the same Wi-Fi, the TV can open it directly.",
    );
  }
  return url;
}

export function normalizeServer(input: string): URL {
  const trimmed = input.trim();
  if (!trimmed) throw new Error("Enter the server address");
  const withProto = /^https?:\/\//i.test(trimmed) ? trimmed : `http://${trimmed}`;
  const url = parseHttpUrl(withProto);
  url.pathname = url.pathname.replace(/\/(player_api|get|xmltv)\.php$/i, "/");
  url.search = "";
  url.hash = "";
  url.username = "";
  url.password = "";
  return url;
}

export function serverBase(input: string): string {
  const url = normalizeServer(input);
  const path = url.pathname.replace(/\/+$/, "");
  return `${url.origin}${path}`;
}

export function hostLabel(input: string): string {
  try {
    const withProto = /^https?:\/\//i.test(input) ? input : `http://${input}`;
    return new URL(withProto).host;
  } catch {
    return "Server";
  }
}
