import type { RawChannel } from "@/lib/iptv/types";

const CLIPS = ["https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8"];

const ROWS: { name: string; group: string }[] = [
  {
    name: "beIN Sports Premium 1 HD — Premier League and Champions League, full name on the card",
    group: "beIN SPORTS HD",
  },
  { name: "beIN Sports 2 HD — highlights and league nights", group: "beIN SPORTS HD" },
  { name: "SSC Sport 1 live sports channel", group: "SSC Sports" },
  { name: "Abu Dhabi Sports 1 HD", group: "SSC Sports" },
  { name: "Alkass HD open match channel", group: "Alkass HD" },
  { name: "Spacetoon kids cartoon channel", group: "Kids Cartoon" },
  { name: "Baraem — the channel for younger children", group: "Kids Cartoon" },
  { name: "Majd Quran live recitation all day", group: "Quran" },
  {
    name: "Oscar Action — dubbed and subtitled action movies, full title visible",
    group: "Foreign Movies HD",
  },
  { name: "Rotana Cinema", group: "Foreign Movies HD" },
  { name: "Turkish series dubbed — channel one", group: "Turkish Series" },
  { name: "Rotana Music", group: "Music" },
  { name: "National Geographic Abu Dhabi — wildlife and the natural world", group: "Documentary HD" },
  { name: "Al Jazeera news live from Doha", group: "Arabic News" },
  { name: "Al Arabiya Al Hadath", group: "Arabic News" },
  { name: "BBC News live bulletin and continuous coverage", group: "EN NEWS" },
  { name: "MBC 1 entertainment", group: "MBC Variety" },
  { name: "MBC Drama", group: "MBC Variety" },
  {
    name: "House mix — a very long channel name so you can see it wraps in full and is never cut off",
    group: "Variety",
  },
];

export const DEMO_CHANNELS: RawChannel[] = ROWS.map((row, index) => ({
  id: `demo-${index + 1}`,
  name: row.name,
  group: row.group,
  url: CLIPS[index % CLIPS.length] ?? CLIPS[0]!,
  number: index + 1,
  kind: "live",
}));
