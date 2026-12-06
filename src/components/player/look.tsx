import { useEffect, useRef, useState } from "react";

type Kind = "live" | "movie" | "series";
type Item = { id: string; name: string; group: string; kind: Kind; hue: number };

const LIVE = rows("l", "live", [
  ["beIN Sports 1 HD", "Sports", 210],
  ["beIN Sports 2 HD", "Sports", 200],
  ["SSC Sport 1", "Sports", 190],
  ["Al Jazeera", "News", 12],
  ["Al Arabiya", "News", 18],
  ["MBC 1", "Entertainment", 330],
  ["MBC Drama", "Entertainment", 340],
  ["Spacetoon", "Kids", 150],
  ["Rotana Cinema", "Movies", 28],
]);
const MOVIES = rows("m", "movie", [
  ["Dune", "Action", 30],
  ["The Batman", "Action", 220],
  ["Inception", "Action", 200],
  ["The Notebook", "Drama", 350],
  ["Oppenheimer", "Drama", 25],
  ["Coco", "Kids", 40],
]);
const SERIES = rows("s", "series", [
  ["The Last Kingdom", "Action", 18],
  ["Breaking Bad", "Drama", 140],
  ["Dark", "Drama", 230],
  ["Wednesday", "Kids", 280],
]);
const FACTS: Record<string, { date: string; cast: string; plot: string }> = {
  Dune: { date: "2021", cast: "Timothée Chalamet, Zendaya", plot: "A son of a noble house is thrown into a war over a desert planet." },
  "The Batman": { date: "2022", cast: "Robert Pattinson, Zoë Kravitz", plot: "Batman hunts a killer who is exposing the city's secrets." },
  Inception: { date: "2010", cast: "Leonardo DiCaprio", plot: "A thief enters dreams to plant an idea." },
  "The Last Kingdom": { date: "2015", cast: "Alexander Dreymon", plot: "A Saxon raised by Danes is pulled between two sides of England." },
  "Breaking Bad": { date: "2008", cast: "Bryan Cranston, Aaron Paul", plot: "A teacher starts making drugs after a hard diagnosis." },
};

type Place =
  | { kind: "home"; focus: string }
  | { kind: "section"; section: Kind | "fav"; group: string; focus: string }
  | { kind: "seasons"; series: Item; focus: string }
  | { kind: "episodes"; series: Item; season: string; focus: string };

export function Look() {
  const [stack, setStack] = useState<Place[]>([{ kind: "home", focus: "live" }]);
  const [favs, setFavs] = useState<string[]>(["l0", "m0"]);
  const [note, setNote] = useState("Hold a title to save the whole show, not one episode");
  const place = stack[stack.length - 1] ?? { kind: "home" as const, focus: "live" };
  const long = useRef(false);

  useEffect(() => {
    const onKey = (event: KeyboardEvent) => {
      if (event.key === "Escape" || event.key === "Backspace") {
        const target = event.target as HTMLElement | null;
        if (target && (target.tagName === "INPUT" || target.tagName === "TEXTAREA")) return;
        event.preventDefault();
        goBack();
      }
    };
    window.addEventListener("keydown", onKey);
    return () => window.removeEventListener("keydown", onKey);
  });

  function goBack() {
    setStack((current) => (current.length > 1 ? current.slice(0, -1) : current));
  }

  function push(next: Place) {
    setStack((current) => [...current, next]);
  }

  function remember(focus: string) {
    setStack((current) => current.map((item, index) => (index === current.length - 1 ? { ...item, focus } : item)));
  }

  function toggleWork(id: string, label: string) {
    setFavs((current) => {
      const on = current.includes(id);
      setNote(on ? `Removed ${label}` : `Saved ${label}`);
      return on ? current.filter((item) => item !== id) : [id, ...current];
    });
  }

  function hold(id: string, label: string) {
    const timer = window.setTimeout(() => {
      long.current = true;
      toggleWork(id, label);
    }, 550);
    const clear = () => window.clearTimeout(timer);
    return { onPointerDown: () => { long.current = false; }, onPointerUp: clear, onPointerLeave: clear, onPointerCancel: clear };
  }

  const sectionItems =
    place.kind === "section" && place.section === "movie"
      ? MOVIES
      : place.kind === "section" && place.section === "series"
        ? SERIES
        : place.kind === "section" && place.section === "fav"
          ? [...LIVE, ...MOVIES, ...SERIES].filter((item) => favs.includes(item.id))
          : LIVE;

  return (
    <div className="flex h-full min-h-screen flex-col bg-[#07090d] text-[#f4f7fb]">
      <header className="flex items-center gap-4 px-4 py-3">
        <p className="text-xl font-bold">TV Corner</p>
        <p className="flex-1 text-sm text-[#8e98ab]">{title(place)}</p>
        {place.kind !== "home" ? (
          <button type="button" className="rounded px-3 py-2 text-sm hover:bg-[#18263a]" onClick={goBack}>
            {place.kind === "episodes" ? "Seasons" : place.kind === "seasons" ? "Series" : "Home"}
          </button>
        ) : null}
      </header>
      <p className="px-4 pb-2 text-sm text-[#8e98ab]">
        {place.kind === "home"
          ? "Pick a section. Each Back returns one step."
          : place.kind === "episodes"
            ? "Back returns to this series’s seasons."
            : place.kind === "seasons"
              ? "Back returns to this series in its group."
              : "Click opens. Press and hold saves the whole title, not one episode."}
      </p>
      {note.startsWith("Saved") || note.startsWith("Removed") ? <p className="px-4 pb-2 text-sm text-[#4da3ff]">{note}</p> : null}

      {place.kind === "home" ? (
        <div className="grid flex-1 place-items-center px-6 pb-10">
          <div className="grid w-full max-w-3xl grid-cols-2 gap-4">
            {(
              [
                ["live", "Live TV", "Channels"],
                ["movie", "Movies", "Films"],
                ["series", "Series", "Seasons"],
                ["fav", "Favorites", "Saved titles"],
              ] as const
            ).map(([id, label, hint]) => (
              <button
                key={id}
                type="button"
                className={`flex h-36 flex-col items-center justify-center rounded-[10px] bg-[#141b27] focus:bg-[#2f6fed] ${place.focus === id ? "outline outline-2 outline-[#4da3ff]" : ""}`}
                onClick={() => {
                  remember(id);
                  push({ kind: "section", section: id, group: "All", focus: "" });
                }}
              >
                <span className="text-2xl font-bold">{label}</span>
                <span className="mt-1 text-sm text-[#c5d0e0]">{hint}</span>
              </button>
            ))}
          </div>
        </div>
      ) : place.kind === "seasons" ? (
        <List
          title={place.series.name}
          rows={SEASONS.map((season) => ({ id: season, name: season, hue: place.series.hue, poster: false }))}
          focus={place.focus}
          favs={favs}
          workId={place.series.id}
          onOpen={(id) => {
            remember(id);
            push({ kind: "episodes", series: place.series, season: id, focus: "" });
          }}
          onHold={() => toggleWork(place.series.id, place.series.name)}
          hold={hold(place.series.id, place.series.name)}
        />
      ) : place.kind === "episodes" ? (
        <List
          title={`${place.series.name} · ${place.season}`}
          rows={[1, 2, 3, 4, 5, 6].map((episode) => ({
            id: `${place.series.id}-${place.season}-${episode}`,
            name: `Episode ${episode}`,
            hue: place.series.hue,
            poster: true,
          }))}
          focus={place.focus}
          favs={favs}
          workId={place.series.id}
          onOpen={(id) => {
            remember(id);
            setNote(`Playing ${place.series.name}, ${place.season}`);
          }}
          onHold={() => toggleWork(place.series.id, place.series.name)}
          hold={hold(place.series.id, place.series.name)}
        />
      ) : (
        <Section
          items={sectionItems}
          group={place.group}
          focus={place.focus}
          favs={favs}
          onGroup={(group) => setStack((current) => current.map((item, index) => (index === current.length - 1 && item.kind === "section" ? { ...item, group, focus: "" } : item)))}
          onOpen={(item) => {
            remember(item.id);
            if (item.kind === "series") push({ kind: "seasons", series: item, focus: "" });
            else setNote(`Playing ${item.name}`);
          }}
          onHold={(item) => toggleWork(item.id, item.name)}
        />
      )}
    </div>
  );
}

function Section({
  items,
  group,
  focus,
  favs,
  onGroup,
  onOpen,
  onHold,
}: {
  items: Item[];
  group: string;
  focus: string;
  favs: string[];
  onGroup: (group: string) => void;
  onOpen: (item: Item) => void;
  onHold: (item: Item) => void;
}) {
  const names = ["Favorites", "All", ...new Set(items.map((item) => item.group))];
  const [opened, setOpened] = useState<string | null>(null);
  const [query, setQuery] = useState("");
  const [keysOpen, setKeysOpen] = useState(false);
  const searching = query.trim().length > 0;
  const visible = searching
    ? items.filter((item) => item.name.toLowerCase().includes(query.trim().toLowerCase()))
    : opened === group
      ? items.filter((item) => (group === "All" ? true : group === "Favorites" ? favs.includes(item.id) : item.group === group))
      : [];
  const current = visible.find((item) => item.id === focus) ?? visible[0];
  const long = useRef(false);
  return (
    <div className="grid min-h-0 flex-1 grid-cols-[minmax(180px,22%)_minmax(0,1fr)_minmax(180px,24%)]">
      <aside className="overflow-auto bg-[#10151e]">
        <p className="px-3 pt-2 text-xs text-[#4da3ff]">GROUPS</p>
        {names.map((name) => (
          <button key={name} type="button" className={`block w-full px-3 py-2.5 text-left text-sm ${group === name ? "bg-[#18263a] text-white" : "text-[#8e98ab]"} focus:bg-[#2f6fed] focus:text-white`} onClick={() => { setKeysOpen(false); setOpened(name); onGroup(name); }}>
            {name}
          </button>
        ))}
      </aside>
      <section className="min-h-0 overflow-auto px-3">
        <h2 className="py-2 text-lg font-bold">{searching ? "All titles" : group}</h2>
        <input value={query} onChange={(event) => setQuery(event.target.value)} onFocus={() => setKeysOpen(true)} placeholder="Search" className="mb-2 h-10 w-full rounded-md border border-[#2a3344] bg-[#10151e] px-3 text-sm caret-[#4da3ff] outline-none focus:border-[#4da3ff]" />
        {keysOpen ? (
          <div className="mb-2 grid grid-cols-10 gap-1">
            {"abcdefghijklmnopqrstuvwxyz".split("").map((letter) => (
              <button key={letter} type="button" className="h-8 rounded bg-[#18263a] text-sm focus:bg-[#2f6fed]" onClick={() => setQuery((value) => value + letter)}>
                {letter}
              </button>
            ))}
            <button type="button" className="col-span-2 h-8 rounded bg-[#18263a] text-sm focus:bg-[#2f6fed]" onClick={() => setQuery((value) => value.slice(0, -1))}>
              delete
            </button>
            <button type="button" className="col-span-2 h-8 rounded bg-[#18263a] text-sm focus:bg-[#2f6fed]" onClick={() => setKeysOpen(false)}>
              close
            </button>
          </div>
        ) : null}
        {visible.length === 0 ? <p className="py-6 text-sm text-[#8e98ab]">{searching ? "No matches in the whole list." : "Press a group to open it."}</p> : null}
        {visible.map((item) => (
          <button
            key={item.id}
            type="button"
            data-focus={item.id === focus ? "true" : undefined}
            ref={item.id === focus ? scrollTo : undefined}
            className={`mb-1 flex w-full items-center gap-3 rounded px-2 py-1.5 text-left focus:bg-[#2f6fed] ${focus === item.id ? "bg-[#18263a]" : ""}`}
            onPointerDown={() => {
              long.current = false;
              window.setTimeout(() => {
                long.current = true;
              }, 550);
              const started = Date.now();
              (item as Item & { down?: number }).down = started;
            }}
            onClick={() => {
              setKeysOpen(false);
              const down = (item as Item & { down?: number }).down ?? Date.now();
              if (Date.now() - down > 500) onHold(item);
              else onOpen(item);
            }}
          >
            <Poster item={item} />
            <span className="min-w-0 flex-1 text-sm">{item.name}</span>
            <span className="text-[#f5c451]">{favs.includes(item.id) ? "★" : "☆"}</span>
          </button>
        ))}
      </section>
      <aside className="px-3 pt-2">
        <p className="pb-2 text-xs text-[#4da3ff]">PREVIEW</p>
        {current ? <Poster item={current} wide /> : <div className="aspect-video rounded bg-[#18263a]" />}
        <p className="pt-3 text-base font-semibold">{current?.name ?? "Choose a title"}</p>
        {current && FACTS[current.name] ? (
          <>
            <p className="pt-1 text-sm text-[#8e98ab]">{FACTS[current.name].date}</p>
            <p className="pt-1 text-sm text-[#f4f7fb]">Cast {FACTS[current.name].cast}</p>
            <p className="pt-2 text-sm leading-5 text-[#8e98ab]">{FACTS[current.name].plot}</p>
          </>
        ) : (
          <p className="pt-1 text-sm text-[#8e98ab]">{current?.kind === "series" ? "Opens seasons" : current ? "Plays" : ""}</p>
        )}
      </aside>
    </div>
  );
}

function List({
  title,
  rows,
  focus,
  favs,
  workId,
  onOpen,
  onHold,
}: {
  title: string;
  rows: { id: string; name: string; hue: number; poster: boolean }[];
  focus: string;
  favs: string[];
  workId: string;
  onOpen: (id: string) => void;
  onHold: () => void;
  hold: Record<string, unknown>;
}) {
  return (
    <div className="min-h-0 flex-1 overflow-auto px-4">
      <h2 className="py-2 text-lg font-bold">{title}</h2>
      {rows.map((row) => (
        <button
          key={row.id}
          type="button"
          ref={row.id === focus ? scrollTo : undefined}
          className={`mb-1 flex w-full items-center gap-3 rounded px-2 py-2 text-left focus:bg-[#2f6fed] ${focus === row.id ? "bg-[#18263a]" : ""}`}
          onClick={(event) => {
            if (event.detail === 0) return;
            onOpen(row.id);
          }}
          onContextMenu={(event) => {
            event.preventDefault();
            onHold();
          }}
          onPointerDown={(event) => {
            const timer = window.setTimeout(() => onHold(), 550);
            const stop = () => window.clearTimeout(timer);
            event.currentTarget.addEventListener("pointerup", stop, { once: true });
            event.currentTarget.addEventListener("pointerleave", stop, { once: true });
          }}
        >
          <span className={`grid place-items-center font-bold ${row.poster ? "h-16 w-12" : "h-10 w-24"} rounded`} style={{ background: `linear-gradient(160deg, hsl(${row.hue} 70% 42%), hsl(${row.hue} 40% 16%))` }}>
            {row.poster ? "" : row.name}
          </span>
          <span className="flex-1 text-left">{row.name}</span>
          <span className="text-[#f5c451]">{favs.includes(workId) ? "★" : "☆"}</span>
        </button>
      ))}
    </div>
  );
}

function Poster({ item, wide }: { item: Item; wide?: boolean }) {
  const live = item.kind === "live" && !wide;
  return (
    <span className={`grid shrink-0 place-items-center font-bold ${wide ? "aspect-video w-full text-2xl" : live ? "size-10 text-[10px]" : "h-20 w-14 text-[10px]"} rounded`} style={{ background: `linear-gradient(160deg, hsl(${item.hue} 70% 42%), hsl(${item.hue} 40% 16%))` }}>
      {wide ? item.name : item.name.slice(0, 8)}
    </span>
  );
}

function scrollTo(node: HTMLButtonElement | null) {
  node?.scrollIntoView({ block: "nearest" });
}

function title(place: Place) {
  if (place.kind === "home") return "Home";
  if (place.kind === "seasons") return place.series.name;
  if (place.kind === "episodes") return `${place.series.name} · ${place.season}`;
  if (place.section === "movie") return "Movies";
  if (place.section === "series") return "Series";
  if (place.section === "fav") return "Favorites";
  return "Live TV";
}

function rows(prefix: string, kind: Kind, source: (string | number)[][]): Item[] {
  return source.map((row, index) => ({
    id: `${prefix}${index}`,
    name: String(row[0]),
    group: String(row[1]),
    hue: Number(row[2]),
    kind,
  }));
}
