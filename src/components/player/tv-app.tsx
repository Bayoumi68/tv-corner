import { RefreshCw, Server, Tv } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { BrowseScreen } from "@/components/player/browse-screen";
import { ConnectScreen } from "@/components/player/connect-screen";
import { PlayerDock } from "@/components/player/player-dock";
import { moveTvFocus } from "@/components/player/use-spatial-nav";
import { DEMO_CHANNELS } from "@/lib/iptv/demo";
import { loadCatalog } from "@/lib/iptv/load";
import {
  prepareChannels,
  type Channel,
} from "@/lib/iptv/organize";
import {
  connectionKey,
  emptyStore,
  loadStore,
  readCache,
  saveStore,
  writeCache,
  type Store,
} from "@/lib/iptv/storage";
import type { Connection } from "@/lib/iptv/types";

export function TvApp() {
  const [store, setStore] = useState<Store>(emptyStore);
  const [booted, setBooted] = useState(false);
  const [screen, setScreen] = useState<"browse" | "connect">("browse");
  const [demo, setDemo] = useState(true);
  const [channels, setChannels] = useState<Channel[]>(() => prepareChannels(DEMO_CHANNELS));
  const [title, setTitle] = useState("Preview");
  const [truncated, setTruncated] = useState(false);
  const [query, setQuery] = useState("");
  const [playing, setPlaying] = useState<Channel | null>(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [activeKey, setActiveKey] = useState("demo");

  useEffect(() => {
    const stored = loadStore();
    setStore(stored);
    const active = stored.servers.find((item) => item.id === stored.activeId) ?? stored.servers[0];
    if (active) {
      const cache = readCache(active.id);
      if (cache) {
        const prepared = prepareChannels(cache.channels);
        setDemo(false);
        setChannels(prepared);
        setTitle(active.label);
        setTruncated(cache.truncated);
        setActiveKey(active.id);
      }
    }
    setBooted(true);
  }, []);

  useEffect(() => {
    if (!booted) return;
    saveStore(store);
  }, [booted, store]);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      const target = event.target as HTMLElement | null;
      const typing = Boolean(target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA"));
      if (target?.tagName === "VIDEO") return;

      if (isBack(event, typing)) {
        if (screen === "connect") {
          event.preventDefault();
          setScreen("browse");
          return;
        }
        if (playing) {
          event.preventDefault();
          setPlaying(null);
          return;
        }
        if (query) {
          event.preventDefault();
          setQuery("");
          return;
        }
        return;
      }

      const dir = arrowDir(event.key);
      if (!dir) return;
      if (typing && (dir === "left" || dir === "right")) return;
      event.preventDefault();
      moveTvFocus(dir);
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  }, [playing, query, screen]);

  const favorites = store.fav[activeKey] ?? [];
  const favoriteSet = useMemo(() => new Set(favorites), [favorites]);
  const recentIds = store.recent[activeKey] ?? [];

  async function connect(connection: Connection, label: string) {
    setBusy(true);
    setError(null);
    try {
      const result = await loadCatalog(connection);
      const prepared = prepareChannels(result.channels);
      const id = connectionKey(connection);
      const saved = { id, label: label || result.title, connection, updatedAt: Date.now() };
      setStore((current) => ({
        ...current,
        activeId: id,
        servers: [saved, ...current.servers.filter((item) => item.id !== id)].slice(0, 8),
      }));
      writeCache(id, result);
      setDemo(false);
      setChannels(prepared);
      setTitle(saved.label);
      setTruncated(result.truncated);
      setActiveKey(id);
      setPlaying(null);
      setQuery("");
      setScreen("browse");
    } catch (err) {
      setError(err instanceof Error ? err.message : "Could not reach the server");
    } finally {
      setBusy(false);
    }
  }

  function showDemo() {
    setDemo(true);
    setChannels(prepareChannels(DEMO_CHANNELS));
    setTitle("Preview");
    setActiveKey("demo");
    setTruncated(false);
    setPlaying(null);
    setQuery("");
    setError(null);
    setScreen("browse");
  }

  function toggleFav(id: string) {
    setStore((current) => {
      const list = current.fav[activeKey] ?? [];
      const next = list.includes(id) ? list.filter((item) => item !== id) : [...list, id];
      return { ...current, fav: { ...current.fav, [activeKey]: next } };
    });
  }

  function play(channel: Channel) {
    setPlaying(channel);
    setStore((current) => {
      const list = current.recent[activeKey] ?? [];
      const next = [channel.id, ...list.filter((item) => item !== channel.id)].slice(0, 30);
      return { ...current, recent: { ...current.recent, [activeKey]: next } };
    });
  }

  const playIndex = playing ? channels.findIndex((channel) => channel.id === playing.id) : -1;
  const prev = playIndex > 0 ? channels[playIndex - 1] : null;
  const next = playIndex >= 0 && playIndex < channels.length - 1 ? channels[playIndex + 1] : null;

  return (
    <main className="h-app flex flex-col overflow-hidden bg-bg text-fg">
      <header className="flex shrink-0 items-center gap-3 border-b border-border px-3 py-3 md:px-4">
        <span className="flex size-11 shrink-0 items-center justify-center rounded-xl bg-primary text-primary-fg">
          <Tv className="size-6" />
        </span>
        <div className="min-w-0 flex-1">
          <h1 className="text-xl font-semibold leading-none">TV Corner</h1>
          <p className="channel-name mt-1 text-sm text-muted">{title}</p>
        </div>
        {!demo && screen === "browse" ? (
          <button
            type="button"
            data-tv
            className="inline-flex h-12 items-center gap-2 rounded-xl bg-surface px-3 text-base"
            onClick={() => {
              const active = store.servers.find((item) => item.id === activeKey);
              if (active) void connect(active.connection, active.label);
            }}
            disabled={busy}
          >
            <RefreshCw className={`size-4 ${busy ? "animate-spin" : ""}`} />
            Refresh
          </button>
        ) : null}
        <button
          type="button"
          data-tv
          className="inline-flex h-12 items-center gap-2 rounded-xl bg-surface px-3 text-base"
          onClick={() => {
            setError(null);
            setScreen(screen === "connect" ? "browse" : "connect");
          }}
        >
          <Server className="size-4" />
          {screen === "connect" ? "Back" : "Server"}
        </button>
      </header>
      <a
        href="https://tmpfiles.org/dl/1796517375.16c0ed5d5bb293cc/wbAQzbZMROpw/tv-corner.apk"
        target="_blank"
        rel="noopener"
        className="flex h-14 shrink-0 items-center justify-center bg-primary text-lg font-semibold text-primary-fg"
      >
        Download TV-Corner.apk
      </a>

      {screen === "connect" ? (
        <ConnectScreen
          servers={store.servers}
          busy={busy}
          error={error}
          onConnect={(connection, label) => void connect(connection, label)}
          onDemo={showDemo}
          onDelete={(id) =>
            setStore((current) => ({
              ...current,
              servers: current.servers.filter((item) => item.id !== id),
              activeId: current.activeId === id ? undefined : current.activeId,
            }))
          }
        />
      ) : (
        <>
          {playing ? (
            <PlayerDock
              channel={playing}
              favored={favoriteSet.has(playing.id)}
              onFav={() => toggleFav(playing.id)}
              onStop={() => setPlaying(null)}
              onPrev={prev ? () => play(prev) : null}
              onNext={next ? () => play(next) : null}
            />
          ) : null}
          {demo ? (
            <p className="shrink-0 bg-highlight px-4 py-2 text-sm leading-relaxed text-fg">
              Preview launcher. Each group is its own row, and the channel name is shown in full. Connect your server to load your list.
            </p>
          ) : null}
          {truncated ? (
            <p className="shrink-0 px-4 py-2 text-sm text-muted">The list is large, so the first 15,000 channels are shown.</p>
          ) : null}
          <BrowseScreen
            channels={channels}
            query={query}
            onQuery={setQuery}
            recentIds={recentIds}
            favorites={favoriteSet}
            onToggleFav={toggleFav}
            playingId={playing?.id ?? null}
            onPlay={play}
            refreshing={busy}
          />
        </>
      )}
    </main>
  );
}

function arrowDir(key: string): "up" | "down" | "left" | "right" | null {
  if (key === "ArrowUp") return "up";
  if (key === "ArrowDown") return "down";
  if (key === "ArrowLeft") return "left";
  if (key === "ArrowRight") return "right";
  return null;
}

function isBack(event: KeyboardEvent, typing: boolean): boolean {
  if (event.key === "Escape" || event.key === "GoBack" || event.key === "BrowserBack") return true;
  if (!typing && event.key === "Backspace") return true;
  return event.keyCode === 4 || event.keyCode === 461;
}
