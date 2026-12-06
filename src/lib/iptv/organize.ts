import type { RawChannel } from "@/lib/iptv/types";

export type FamilyId =
  | "sports"
  | "news"
  | "kids"
  | "movies"
  | "series"
  | "religious"
  | "music"
  | "docs"
  | "entertainment"
  | "other";

export type Channel = RawChannel & {
  family: FamilyId;
};

export type Subgroup = {
  label: string;
  count: number;
};

export type FamilyBucket = {
  id: FamilyId;
  label: string;
  count: number;
  groups: Subgroup[];
};

export type Section =
  | { kind: "favorites" }
  | { kind: "recent" }
  | { kind: "all" }
  | { kind: "family"; family: FamilyId; group?: string };

export const FAMILY_META: { id: FamilyId; label: string }[] = [
  { id: "sports", label: "Sports" },
  { id: "kids", label: "Kids" },
  { id: "religious", label: "Religious" },
  { id: "movies", label: "Movies" },
  { id: "series", label: "Series" },
  { id: "music", label: "Music" },
  { id: "docs", label: "Docs" },
  { id: "news", label: "News" },
  { id: "entertainment", label: "Entertainment" },
  { id: "other", label: "Other" },
];

const RULES: { id: FamilyId; re: RegExp }[] = [
  {
    id: "sports",
    re: /sport|رياض|كره|كرة|bein|\bssc\b|dazn|espn|ufc|\bnba\b|\bnfl\b|كأس|كاس|دورى|دوري|football|soccer|يلا|كورة|كوره|\bwwe\b|\bf1\b|formula/i,
  },
  {
    id: "kids",
    re: /kids|\bkid\b|child|اطفال|أطفال|كرتون|cartoon|disney|nickel|spacetoon|سبيس|براعم|طيور|junior|baby|بيبي/i,
  },
  {
    id: "religious",
    re: /quran|قرآن|قران|اسلام|إسلام|islam|مجد|الرحمة|القرآن/i,
  },
  {
    id: "movies",
    re: /movie|film|cinema|افلام|أفلام|سينما|hollywood|بوليوود|اكشن|أكشن/i,
  },
  {
    id: "series",
    re: /series|مسلسل|drama|دراما|episodes|تركي/i,
  },
  {
    id: "music",
    re: /music|موسيق|اغاني|أغاني|\bmtv\b|راديو|غناء|مزيكا|mazika/i,
  },
  {
    id: "docs",
    re: /docu|وثائ|nat ?geo|discovery|تاريخ|planet|wildlife|ناشيونال|جيوغرافيك/i,
  },
  {
    id: "news",
    re: /news|اخبار|أخبار|جزيرة|العربية|\bbbc\b|\bcnn\b|sky news|france ?24|الحرة|euronews|إخبار/i,
  },
  {
    id: "entertainment",
    re: /entertain|ترفيه|\bmbc\b|rotana|روتانا|\bosn\b|منوع|منوعات/i,
  },
];

const PREFIX =
  /^(?:vip|premium|gold|raw|hevc|fhd|uhd|hd|sd|4k|ar|en|fr|tr|de|uk|us|ae|sa|eg)\s*[|:/\-]\s*/i;
const TRAILER = /\s*[|:/\-]\s*(?:vip|premium|hevc|fhd|uhd|hd|sd|4k)\s*$/i;

const EDGE_START = /^[^0-9A-Za-z\u0600-\u06FF\u0750-\u077F]+/;
const EDGE_END = /[^0-9A-Za-z\u0600-\u06FF\u0750-\u077F]+$/;

export function cleanGroupName(raw: string): string {
  let s = raw.replace(/\s+/g, " ").trim();
  for (let i = 0; i < 5; i++) {
    const next = s.replace(EDGE_START, "").replace(EDGE_END, "").replace(PREFIX, "").replace(TRAILER, "").trim();
    if (!next || next === s) {
      s = next || s;
      break;
    }
    s = next;
  }
  s = s
    .replace(/\s*[|]\s*/g, " ")
    .replace(/\s+/g, " ")
    .trim();
  return s || "Uncategorized";
}

function matchFamily(text: string): FamilyId | null {
  for (const rule of RULES) {
    if (rule.re.test(text)) return rule.id;
  }
  return null;
}

export function detectFamily(group: string, name: string): FamilyId {
  return matchFamily(group) ?? matchFamily(name) ?? "other";
}

export function familyLabel(id: FamilyId): string {
  return FAMILY_META.find((item) => item.id === id)?.label ?? "Other";
}

export function foldText(value: string): string {
  return value
    .toLowerCase()
    .replace(/[أإآ]/g, "ا")
    .replace(/ى/g, "ي")
    .replace(/ة/g, "ه");
}

export function prepareChannels(raw: RawChannel[]): Channel[] {
  const seen = new Set<string>();
  const out: Channel[] = [];
  for (const channel of raw) {
    if (!channel.id || seen.has(channel.id)) continue;
    seen.add(channel.id);
    const group = cleanGroupName(channel.group);
    out.push({
      ...channel,
      name: channel.name.replace(/\s+/g, " ").trim() || "Untitled",
      group,
      family: detectFamily(group, channel.name),
    });
  }
  out.sort((a, b) => {
    if (a.number != null && b.number != null && a.number !== b.number) return a.number - b.number;
    return a.name.localeCompare(b.name, "ar");
  });
  return out;
}

export function buildFamilies(channels: Channel[]): FamilyBucket[] {
  const byFamily = new Map<FamilyId, Map<string, number>>();
  for (const channel of channels) {
    let groups = byFamily.get(channel.family);
    if (!groups) {
      groups = new Map();
      byFamily.set(channel.family, groups);
    }
    groups.set(channel.group, (groups.get(channel.group) ?? 0) + 1);
  }
  return FAMILY_META.filter((meta) => byFamily.has(meta.id)).map((meta) => {
    const groups = [...(byFamily.get(meta.id)?.entries() ?? [])]
      .map(([label, count]) => ({ label, count }))
      .sort((a, b) => a.label.localeCompare(b.label, "ar"));
    return {
      id: meta.id,
      label: meta.label,
      count: groups.reduce((sum, group) => sum + group.count, 0),
      groups,
    };
  });
}

export function sectionChannels(
  channels: Channel[],
  section: Section,
  recentIds: string[],
  favorites: Set<string>,
): Channel[] {
  if (section.kind === "favorites") return channels.filter((channel) => favorites.has(channel.id));
  if (section.kind === "recent") {
    const map = new Map(channels.map((channel) => [channel.id, channel]));
    return recentIds
      .map((id) => map.get(id))
      .filter((channel): channel is Channel => Boolean(channel));
  }
  if (section.kind === "all") return channels;
  return channels.filter(
    (channel) =>
      channel.family === section.family && (!section.group || channel.group === section.group),
  );
}

export function sectionTitle(section: Section, families: FamilyBucket[]): string {
  if (section.kind === "favorites") return "Favorites";
  if (section.kind === "recent") return "Recent";
  if (section.kind === "all") return "All channels";
  const family = families.find((item) => item.id === section.family);
  if (section.group) return section.group;
  return family?.label ?? "Channels";
}

export function sectionKey(section: Section): string {
  if (section.kind !== "family") return section.kind;
  return `family:${section.family}:${section.group ?? ""}`;
}
