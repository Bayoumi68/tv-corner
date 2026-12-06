export function rewriteM3u8(body: string, playlistUrl: string): string {
  return body
    .split(/\r?\n/)
    .map((line) => rewriteLine(line, playlistUrl))
    .join("\n");
}

function rewriteLine(line: string, playlistUrl: string): string {
  const trimmed = line.trim();
  if (!trimmed) return line;
  if (trimmed.startsWith("#")) {
    return line.replace(/URI="([^"]*)"/g, (full, uri: string) => {
      if (!uri) return full;
      return `URI="${proxyRef(resolveAgainst(uri, playlistUrl))}"`;
    });
  }
  return proxyRef(resolveAgainst(trimmed, playlistUrl));
}

function resolveAgainst(value: string, base: string): string {
  try {
    return new URL(value, base).toString();
  } catch {
    return value;
  }
}

function proxyRef(absolute: string): string {
  return `media?u=${encodeURIComponent(absolute)}`;
}
