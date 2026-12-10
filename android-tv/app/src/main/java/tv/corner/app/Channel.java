package tv.corner.app;

public class Channel {
    public String cast;
    public String date;
    public boolean factsLoaded;
    public final String family;
    public final String group;
    public final String icon;
    public final String id;
    public final String name;
    public final int number;
    public String plot;
    public String rating;
    public final String url;

    public Channel(String id, String name, String group, String url, int number) {
        this(id, name, group, url, number, "");
    }

    public Channel(String id, String name, String group, String url, int number, String icon) {
        this.plot = "";
        this.cast = "";
        this.date = "";
        this.rating = "";
        this.id = id;
        this.name = (name == null || name.trim().isEmpty()) ? "Untitled" : name.trim().replaceAll("\\s+", " ");
        this.group = (group == null || group.trim().isEmpty()) ? "Uncategorized" : group.trim().replaceAll("\\s+", " ");
        this.url = url == null ? "" : url;
        this.number = number;
        this.family = "other";
        this.icon = icon != null ? icon.trim() : "";
    }
}
