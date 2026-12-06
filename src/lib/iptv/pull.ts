import { CHANNEL_CAP, type Connection, type PullResult, type RawChannel } from "@/lib/iptv/types";
import { IPTV_AGENTS } from "@/lib/iptv/ua";
import { serverBase } from "@/lib/iptv/safe-url";

export class AuthError extends Error {
  constructor(message: string) {
    super(message);
    this.name = "AuthError";
  }
}

type Fetcher = typeof fetch;

function timeoutSignal(ms: number): AbortSignal | undefined {
  if (typeof AbortSignal !== "undefined" && typeof AbortSignal.timeout === "function") {
    return AbortSignal.timeout(ms);
  }
  if (typeof AbortController === "undefined") return undefined;
  const controller = new AbortController();
  setTimeout(() => controller.abort(), ms);
  return controller.signal;
}

async function readText(res: Response, limit: number): Promise<string> {
  const text = await res.text();
  if (text.length > limit) throw new Error("The server response is too large");
  return text;
}

async function requestOnce(
  url: string,
  fetcher: Fetcher,
  agent: string,
  accept: string,
  method: "GET" | "POST",
): Promise<Response> {
  try {
    return await fetcher(url, {
      method,
      headers: { "user-agent": agent, accept },
      signal: timeoutSignal(25000),
    });
  } catch (error) {
    if (error instanceof Error && error.name === "AbortError") throw new Error("The server took too long to respond");
    throw error;
  }
}

async function requestAccepted(url: string, fetcher: Fetcher, accept: string): Promise<Response> {
  let blocked: Response | null = null;
  for (const method of ["GET", "POST"] as const) {
    for (const agent of IPTV_AGENTS) {
      const res = await requestOnce(url, fetcher, agent, accept, method);
      if (res.ok) return res;
      if (res.status === 403 || res.status === 401) {
        blocked = res;
        continue;
      }
      if (method === "POST" && (res.status === 404 || res.status === 405 || res.status === 501)) continue;
      return res;
    }
  }
  return blocked ?? new Response(null, { status: 403 });
}

function refused(status: number): Error {
  if (status === 403 || status === 401) {
    return new Error("The server refused the connection. Check the address, username, and password.");
  }
  return new Error(`The server responded with ${status}`);
}

async function getJson(url: string, fetcher: Fetcher): Promise<unknown> {
  const res = await requestAccepted(url, fetcher, "application/json,text/plain,*/*");
  if (!res.ok) throw refused(res.status);
  const text = await readText(res, 30_000_000);
  try {
    return JSON.parse(text) as unknown;
  } catch {
    throw new Error("The server response is not a readable list");
  }
}

function asRecords(value: unknown): Record<string, unknown>[] {
  if (Array.isArray(value)) {
    return value.filter((item): item is Record<string, unknown> => Boolean(item) && typeof item === "object");
  }
  if (value && typeof value === "object") {
    return Object.values(value).filter(
      (item): item is Record<string, unknown> => Boolean(item) && typeof item === "object",
    );
  }
  return [];
}

function textOf(value: unknown): string {
  return typeof value === "string" ? value.trim() : "";
}

function cleanName(value: unknown): string {
  const name = textOf(value).replace(/\s+/g, " ").trim();
  return name || "Untitled";
}

function cleanLogo(value: unknown): string | undefined {
  const logo = textOf(value);
  if (!/^https?:\/\//i.test(logo)) return undefined;
  return logo;
}

function hashId(value: string): string {
  let hash = 0;
  for (let i = 0; i < value.length; i++) hash = (Math.imul(31, hash) + value.charCodeAt(i)) | 0;
  return (hash >>> 0).toString(36);
}

function enc(value: string): string {
  return encodeURIComponent(value);
}

export function parseM3u(text: string, baseUrl?: string): RawChannel[] {
  const lines = text.split(/\r?\n/);
  const channels: RawChannel[] = [];
  let pending: { name: string; group: string; logo?: string } | null = null;
  for (const line of lines) {
    const trimmed = line.trim();
    if (!trimmed) continue;
    if (trimmed.startsWith("#EXTINF")) {
      const group = /group-title="([^"]*)"/i.exec(trimmed)?.[1]?.trim() || "Uncategorized";
      const logo = cleanLogo(/tvg-logo="([^"]*)"/i.exec(trimmed)?.[1]);
      const comma = trimmed.lastIndexOf(",");
      pending = { name: cleanName(comma >= 0 ? trimmed.slice(comma + 1) : ""), group, logo };
      continue;
    }
    if (trimmed.startsWith("#")) continue;
    if (!pending) continue;
    let url = trimmed;
    if (!/^https?:\/\//i.test(url) && baseUrl) {
      try {
        url = new URL(url, baseUrl).toString();
      } catch {
        pending = null;
        continue;
      }
    }
    if (!/^https?:\/\//i.test(url)) {
      pending = null;
      continue;
    }
    channels.push({
      id: `m3u:${hashId(url)}`,
      name: pending.name,
      group: pending.group,
      logo: pending.logo,
      url,
      number: channels.length + 1,
      kind: "live",
    });
    pending = null;
    if (channels.length >= CHANNEL_CAP) break;
  }
  return channels;
}

async function pullM3u(url: string, fetcher: Fetcher): Promise<PullResult> {
  const target = /^https?:\/\//i.test(url) ? url : `http://${url}`;
  const res = await requestAccepted(target, fetcher, "application/vnd.apple.mpegurl,application/x-mpegurl,*/*");
  if (!res.ok) throw refused(res.status);
  const text = await readText(res, 30_000_000);
  if (!text.includes("#EXTM3U") && !text.includes("#EXTINF")) {
    throw new Error("That file is not a channel list");
  }
  const channels = parseM3u(text, target);
  if (channels.length === 0) throw new Error("The playlist is empty");
  let title = "Playlist";
  try {
    title = new URL(target).host;
  } catch {
    title = "Playlist";
  }
  return { channels, title, truncated: channels.length >= CHANNEL_CAP };
}

function streamOrigin(panel: string, info: Record<string, unknown> | null): string {
  const host = textOf(info?.url);
  const protocol = textOf(info?.server_protocol) === "https" ? "https" : "http";
  const portValue = protocol === "https" ? info?.https_port || info?.port : info?.port;
  const port = typeof portValue === "number" || typeof portValue === "string" ? String(portValue) : "";
  if (host && port) return `${protocol}://${host}:${port}`;
  return panel;
}

function categoryMap(rows: Record<string, unknown>[]): Map<string, string> {
  const map = new Map<string, string>();
  for (const row of rows) {
    const id = row.category_id;
    if (id == null) continue;
    map.set(String(id), textOf(row.category_name) || "Uncategorized");
  }
  return map;
}

export async function pullConnection(conn: Connection, fetcher: Fetcher = fetch): Promise<PullResult> {
  if (conn.kind === "m3u") return pullM3u(conn.url.trim(), fetcher);
  return pullXtream(conn.server, conn.username.trim(), conn.password, fetcher);
}

async function pullXtream(server: string, username: string, password: string, fetcher: Fetcher): Promise<PullResult> {
  if (!username || !password) throw new Error("Enter the username and password");
  const panel = serverBase(server);
  try {
    return await pullXtreamApi(panel, username, password, fetcher);
  } catch (error) {
    if (error instanceof AuthError) throw error;
    const fallback = new URL(`${panel}/get.php`);
    fallback.searchParams.set("username", username);
    fallback.searchParams.set("password", password);
    fallback.searchParams.set("type", "m3u_plus");
    fallback.searchParams.set("output", "m3u8");
    try {
      return await pullM3u(fallback.toString(), fetcher);
    } catch {
      throw error;
    }
  }
}

async function pullXtreamApi(
  panel: string,
  username: string,
  password: string,
  fetcher: Fetcher,
): Promise<PullResult> {
  const api = (action?: string) => {
    const url = new URL(`${panel}/player_api.php`);
    url.searchParams.set("username", username);
    url.searchParams.set("password", password);
    if (action) url.searchParams.set("action", action);
    return url.toString();
  };

  const info = await getJson(api(), fetcher);
  if (!info || typeof info !== "object" || Array.isArray(info)) {
    throw new Error("The server did not return login details");
  }
  const record = info as Record<string, unknown>;
  const user = record.user_info;
  if (!user || typeof user !== "object" || Array.isArray(user)) {
    throw new Error("The server did not return login details");
  }
  const userInfo = user as Record<string, unknown>;
  const status = textOf(userInfo.status).toLowerCase();
  if (status === "expired") throw new AuthError("The subscription on this server has expired");
  if (status === "banned" || status === "disabled") throw new AuthError("This account is disabled on the server");
  if (String(userInfo.auth ?? "1") === "0") {
    throw new AuthError("The server refused the login. Check the address, username, and password");
  }

  const serverInfo =
    record.server_info && typeof record.server_info === "object" && !Array.isArray(record.server_info)
      ? (record.server_info as Record<string, unknown>)
      : null;
  const origin = streamOrigin(panel, serverInfo);

  const [liveCats, liveStreams, vodCats, vodStreams] = await Promise.all([
    getJson(api("get_live_categories"), fetcher).catch(() => []),
    getJson(api("get_live_streams"), fetcher).catch(() => []),
    getJson(api("get_vod_categories"), fetcher).catch(() => []),
    getJson(api("get_vod_streams"), fetcher).catch(() => []),
  ]);

  const liveMap = categoryMap(asRecords(liveCats));
  const vodMap = categoryMap(asRecords(vodCats));
  const channels: RawChannel[] = [];

  for (const row of asRecords(liveStreams)) {
    if (channels.length >= CHANNEL_CAP) break;
    const id = row.stream_id;
    if (id == null) continue;
    const number = typeof row.num === "number" ? row.num : channels.length + 1;
    channels.push({
      id: `live:${id}`,
      name: cleanName(row.name),
      group: liveMap.get(String(row.category_id ?? "")) || "Uncategorized",
      logo: cleanLogo(row.stream_icon),
      url: `${origin}/live/${enc(username)}/${enc(password)}/${id}.m3u8`,
      number,
      kind: "live",
    });
  }

  for (const row of asRecords(vodStreams)) {
    if (channels.length >= CHANNEL_CAP) break;
    const id = row.stream_id;
    if (id == null) continue;
    const ext = textOf(row.container_extension).toLowerCase().replace(/[^a-z0-9]/g, "") || "mp4";
    channels.push({
      id: `vod:${id}`,
      name: cleanName(row.name),
      group: vodMap.get(String(row.category_id ?? "")) || "Movies",
      logo: cleanLogo(row.stream_icon),
      url: `${origin}/movie/${enc(username)}/${enc(password)}/${id}.${ext}`,
      number: channels.length + 1,
      kind: "vod",
    });
  }

  if (channels.length === 0) throw new Error("The server returned no channels");
  let title = "Server";
  try {
    title = new URL(panel).host;
  } catch {
    title = "Server";
  }
  return { channels, title, truncated: channels.length >= CHANNEL_CAP };
}
