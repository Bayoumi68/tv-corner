package tv.corner.app;

import java.util.regex.Pattern;

public final class Organize {
    public static final String[] ORDER = {
        "sports", "kids", "religious", "movies", "series", "music", "docs", "news", "entertainment", "other"
    };

    private static final String[][] RULES = {
        {"sports", "sport|رياض|كره|كرة|bein|\\bssc\\b|dazn|espn|ufc|\\bnba\\b|\\bnfl\\b|كأس|كاس|دورى|دوري|football|soccer|يلا|كورة|كوره|\\bwwe\\b|\\bf1\\b|formula"},
        {"kids", "kids|\\bkid\\b|child|اطفال|أطفال|كرتون|cartoon|disney|nickel|spacetoon|سبيس|براعم|طيور|junior|baby|بيبي"},
        {"religious", "quran|قرآن|قران|اسلام|إسلام|islam|مجد|الرحمة|القرآن"},
        {"movies", "movie|film|cinema|افلام|أفلام|سينما|hollywood|بوليوود|اكشن|أكشن"},
        {"series", "series|مسلسل|drama|دراما|episodes|تركي"},
        {"music", "music|موسيق|اغاني|أغاني|\\bmtv\\b|راديو|غناء|مزيكا|mazika"},
        {"docs", "docu|وثائ|nat ?geo|discovery|تاريخ|planet|wildlife|ناشيونال|جيوغرافيك"},
        {"news", "news|اخبار|أخبار|جزيرة|العربية|\\bbbc\\b|\\bcnn\\b|sky news|france ?24|الحرة|euronews|إخبار"},
        {"entertainment", "entertain|ترفيه|\\bmbc\\b|rotana|روتانا|\\bosn\\b|منوع|منوعات"}
    };

    private Organize() {}

    public static String label(String id) {
        if ("sports".equals(id)) return "Sports";
        if ("kids".equals(id)) return "Kids";
        if ("religious".equals(id)) return "Religious";
        if ("movies".equals(id)) return "Movies";
        if ("series".equals(id)) return "Series";
        if ("music".equals(id)) return "Music";
        if ("docs".equals(id)) return "Docs";
        if ("news".equals(id)) return "News";
        if ("entertainment".equals(id)) return "Entertainment";
        return "Other";
    }

    public static String family(String group, String name) {
        String g = fold(group);
        String n = fold(name);
        for (String[] rule : RULES) {
            Pattern re = Pattern.compile(rule[1], Pattern.CASE_INSENSITIVE);
            if (re.matcher(g).find() || re.matcher(n).find()) return rule[0];
        }
        return "other";
    }

    public static String cleanGroup(String raw) {
        String s = raw == null ? "" : raw.replaceAll("\\s+", " ").trim();
        for (int i = 0; i < 5; i++) {
            String next = s.replaceAll("^[^0-9A-Za-z\\u0600-\\u06FF]+", "")
                    .replaceAll("[^0-9A-Za-z\\u0600-\\u06FF]+$", "")
                    .replaceAll("(?i)^(?:vip|premium|gold|raw|hevc|fhd|uhd|hd|sd|4k|ar|en|fr|tr|de|uk|us|ae|sa|eg)\\s*[|:/\\-]\\s*", "")
                    .replaceAll("(?i)\\s*[|:/\\-]\\s*(?:vip|premium|hevc|fhd|uhd|hd|sd|4k)\\s*$", "")
                    .trim();
            if (next.isEmpty() || next.equals(s)) {
                s = next.isEmpty() ? s : next;
                break;
            }
            s = next;
        }
        s = s.replaceAll("\\s*[|]\\s*", " ").replaceAll("\\s+", " ").trim();
        return s.isEmpty() ? "Uncategorized" : s;
    }

    public static boolean matches(String name, String query) {
        String folded = fold(name);
        String needle = fold(query).replace("ـ", "").trim();
        if (needle.length() == 0) return true;
        String[] words = needle.split("\\s+");
        for (int i = 0; i < words.length; i++) {
            if (words[i].length() == 0) continue;
            if (!folded.contains(words[i])) return false;
        }
        return true;
    }

    public static String fold(String value) {
        if (value == null) return "";
        return value.toLowerCase()
                .replace("ـ", "")
                .replace("أ", "ا").replace("إ", "ا").replace("آ", "ا")
                .replace("ى", "ي").replace("ة", "ه");
    }
}
