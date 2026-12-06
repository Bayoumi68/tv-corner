import type { Connection, PullResult, RawChannel } from "@/lib/iptv/types";
import { hostLabel } from "@/lib/iptv/safe-url";

export type SavedServer = {
  id: string;
  label: string;
  connection: Connection;
  updatedAt: number;
};

export type Store = {
  servers: SavedServer[];
  activeId?: string;
  fav: Record<string, string[]>;
  recent: Record<string, string[]>;
};

const STORE_KEY = "rukn.v1";

export const emptyStore = (): Store => ({ servers: [], fav: {}, recent: {} });

export function connectionKey(connection: Connection | "demo"): string {
  if (connection === "demo") return "demo";
  if (connection.kind === "m3u") return `m3u:${connection.url.trim()}`;
  return `xtream:${hostLabel(connection.server)}/${connection.username.trim()}`;
}

export function loadStore(): Store {
  if (typeof localStorage === "undefined") return emptyStore();
  try {
    const raw = localStorage.getItem(STORE_KEY);
    if (!raw) return emptyStore();
    const parsed = JSON.parse(raw) as Partial<Store>;
    return {
      servers: Array.isArray(parsed.servers) ? parsed.servers.slice(0, 8) : [],
      activeId: typeof parsed.activeId === "string" ? parsed.activeId : undefined,
      fav: parsed.fav && typeof parsed.fav === "object" ? parsed.fav : {},
      recent: parsed.recent && typeof parsed.recent === "object" ? parsed.recent : {},
    };
  } catch {
    return emptyStore();
  }
}

export function saveStore(store: Store): void {
  try {
    localStorage.setItem(STORE_KEY, JSON.stringify(store));
  } catch {
    /* the TV browser may refuse a full store; favorites still work this session */
  }
}

type CachePayload = { channels: RawChannel[]; truncated: boolean; savedAt: number };

export function readCache(key: string): PullResult | null {
  try {
    const raw = localStorage.getItem(`rukn.cache.${key}`);
    if (!raw) return null;
    const parsed = JSON.parse(raw) as CachePayload;
    if (!Array.isArray(parsed.channels) || Date.now() - parsed.savedAt > 1000 * 60 * 60 * 12) return null;
    return { channels: parsed.channels, truncated: Boolean(parsed.truncated), title: "" };
  } catch {
    return null;
  }
}

export function writeCache(key: string, result: PullResult): void {
  try {
    const payload: CachePayload = {
      channels: result.channels,
      truncated: result.truncated,
      savedAt: Date.now(),
    };
    localStorage.setItem(`rukn.cache.${key}`, JSON.stringify(payload));
  } catch {
    /* quota */
  }
}
