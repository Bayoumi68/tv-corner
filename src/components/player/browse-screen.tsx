import { LoaderCircle, Search, Star } from "lucide-react";
import { useEffect, useMemo, useState } from "react";
import { mediaProxyUrl } from "@/lib/iptv/paths";
import { buildFamilies, foldText, type Channel } from "@/lib/iptv/organize";

const PAGE = 12;

type Shelf = {
  id: string;
  kicker: string;
  title: string;
  channels: Channel[];
};

type BrowseScreenProps = {
  channels: Channel[];
  query: string;
  onQuery: (query: string) => void;
  recentIds: string[];
  favorites: Set<string>;
  onToggleFav: (id: string) => void;
  playingId: string | null;
  onPlay: (channel: Channel) => void;
  refreshing: boolean;
};

export function BrowseScreen({
  channels,
  query,
  onQuery,
  recentIds,
  favorites,
  onToggleFav,
  playingId,
  onPlay,
  refreshing,
}: BrowseScreenProps) {
  const shelves = useMemo(
    () => buildShelves(channels, query, recentIds, favorites),
    [channels, favorites, query, recentIds],
  );
  const [limits, setLimits] = useState<Record<string, number>>({});
  const shelfKey = shelves.map((shelf) => shelf.id).join("|");
  const [seenKey, setSeenKey] = useState(shelfKey);
  if (shelfKey !== seenKey) {
    setSeenKey(shelfKey);
    setLimits({});
  }

  useEffect(() => {
    const frame = requestAnimationFrame(() => {
      document.querySelector<HTMLElement>("[data-tv-primary]")?.focus();
    });
    return () => cancelAnimationFrame(frame);
  }, [shelfKey]);

  return (
    <div className="flex min-h-0 flex-1 flex-col">
      <div className="shrink-0 px-4 py-3">
        <label className="flex h-12 items-center gap-2 rounded-xl bg-surface px-3">
          <Search className="size-5 shrink-0 text-muted" />
          <input
            data-tv
            value={query}
            onChange={(event) => onQuery(event.target.value)}
            placeholder="Search channels"
            className="w-full bg-transparent text-lg text-fg outline-none placeholder:text-muted"
          />
          {refreshing ? <LoaderCircle className="size-5 shrink-0 animate-spin text-primary" /> : null}
        </label>
      </div>

      <div className="min-h-0 flex-1 overflow-y-auto pb-6">
        {shelves.length === 0 ? (
          <p className="px-4 py-8 text-base leading-relaxed text-muted">
            {query.trim() ? "No channel matches that name." : "Nothing on the launcher yet."}
          </p>
        ) : (
          shelves.map((shelf, shelfIndex) => {
            const shown = limits[shelf.id] ?? PAGE;
            const visible = shelf.channels.slice(0, shown);
            return (
              <section key={shelf.id} className="mt-2">
                <div className="px-4 pb-2">
                  <p className="text-sm font-medium text-primary">{shelf.kicker}</p>
                  <h2 className="channel-name text-2xl font-semibold leading-snug">{shelf.title}</h2>
                </div>
                <div className="flex gap-3 overflow-x-auto px-4 pb-3">
                  {visible.map((channel, index) => (
                    <ChannelCard
                      key={channel.id}
                      channel={channel}
                      primary={shelfIndex === 0 && index === 0}
                      playing={channel.id === playingId}
                      favored={favorites.has(channel.id)}
                      onPlay={() => onPlay(channel)}
                      onFav={() => onToggleFav(channel.id)}
                    />
                  ))}
                  {visible.length < shelf.channels.length ? (
                    <button
                      type="button"
                      data-tv
                      className="flex w-40 shrink-0 items-center justify-center rounded-2xl bg-surface-2 px-4 text-base font-medium"
                      onClick={() =>
                        setLimits((current) => ({
                          ...current,
                          [shelf.id]: (current[shelf.id] ?? PAGE) + PAGE,
                        }))
                      }
                    >
                      {shelf.channels.length - visible.length} more
                    </button>
                  ) : null}
                </div>
              </section>
            );
          })
        )}
      </div>
    </div>
  );
}

function buildShelves(
  channels: Channel[],
  query: string,
  recentIds: string[],
  favorites: Set<string>,
): Shelf[] {
  const needle = foldText(query.trim());
  const pool = needle
    ? channels.filter(
        (channel) => foldText(channel.name).includes(needle) || foldText(channel.group).includes(needle),
      )
    : channels;
  const shelves: Shelf[] = [];
  if (!needle) {
    const favored = pool.filter((channel) => favorites.has(channel.id));
    if (favored.length > 0) {
      shelves.push({ id: "favorites", kicker: "Pinned", title: "Favorites", channels: favored });
    }
    const map = new Map(pool.map((channel) => [channel.id, channel]));
    const recent = recentIds
      .map((id) => map.get(id))
      .filter((channel): channel is Channel => Boolean(channel));
    if (recent.length > 0) {
      shelves.push({ id: "recent", kicker: "Back", title: "Recent", channels: recent });
    }
  }
  for (const family of buildFamilies(pool)) {
    for (const group of family.groups) {
      const list = pool.filter((channel) => channel.family === family.id && channel.group === group.label);
      if (list.length === 0) continue;
      const same = group.label === family.label;
      shelves.push({
        id: `${family.id}:${group.label}`,
        kicker: same ? "Group" : family.label,
        title: group.label,
        channels: list,
      });
    }
  }
  return shelves;
}

function ChannelCard({
  channel,
  primary,
  playing,
  favored,
  onPlay,
  onFav,
}: {
  channel: Channel;
  primary: boolean;
  playing: boolean;
  favored: boolean;
  onPlay: () => void;
  onFav: () => void;
}) {
  return (
    <div
      className={`relative w-80 shrink-0 rounded-2xl p-4 ${playing ? "bg-highlight" : "bg-surface"}`}
    >
      <button
        type="button"
        data-tv
        data-tv-primary={primary ? "" : undefined}
        className="flex w-full flex-col gap-3 pe-12 text-start"
        onClick={onPlay}
      >
        <span className="flex items-center gap-3">
          <Mark name={channel.name} logo={channel.logo} />
          <span className="text-sm text-muted tabular-nums">{channel.number ?? ""}</span>
        </span>
        <span className="channel-name text-xl font-medium leading-snug">{channel.name}</span>
      </button>
      <button
        type="button"
        className={`absolute top-3 end-3 flex size-11 items-center justify-center rounded-xl ${
          favored ? "text-primary" : "text-muted"
        }`}
        aria-pressed={favored}
        aria-label={favored ? "Remove from favorites" : "Add to favorites"}
        onClick={onFav}
      >
        <Star className={`size-5 ${favored ? "fill-primary" : ""}`} />
      </button>
    </div>
  );
}

function Mark({ name, logo }: { name: string; logo?: string }) {
  const [failed, setFailed] = useState(false);
  const [src, setSrc] = useState<string | null>(null);
  const letter = [...name].find((char) => char.trim() && !" |*-#".includes(char)) ?? "C";
  useEffect(() => {
    if (!logo) {
      setSrc(null);
      return;
    }
    const httpsPage = window.location.protocol === "https:";
    setSrc(httpsPage && logo.startsWith("http:") ? mediaProxyUrl(logo) : logo);
    setFailed(false);
  }, [logo]);
  if (!src || failed) {
    return (
      <span className="flex size-12 shrink-0 items-center justify-center rounded-lg bg-surface-2 text-lg font-semibold text-primary">
        {letter}
      </span>
    );
  }
  return (
    <span className="size-12 shrink-0 overflow-hidden rounded-lg bg-surface-2">
      <img src={src} alt="" className="size-full object-cover" onError={() => setFailed(true)} />
    </span>
  );
}
