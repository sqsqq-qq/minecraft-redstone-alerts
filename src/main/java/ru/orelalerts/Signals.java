package ru.orelalerts;

import java.util.Locale;
import java.util.regex.Pattern;

record Signals(int drone, int missile) {
    // -1 unknown, 0 all clear, 1 active. The regional feed lists newest first.
    static final Signals UNKNOWN = new Signals(-1,-1);
    private static final Pattern TITLE = Pattern.compile("(?i)<article\\b[^>]*?\\bdata-title\\s*=\\s*[\"']([^\"']+)[\"']");
    static Signals parse(String page) {
        var matcher = TITLE.matcher(page);
        int d = -1, m = -1;
        boolean articles = false;
        while (matcher.find()) {
            articles = true;
            String title = matcher.group(1).toLowerCase(Locale.ROOT)
                .replace("&nbsp;", " ").replace('\u00a0',' ').strip().replaceAll("\\s+", " ");
            switch (title) {
                case "опасность по бпла в орловской области", "опасность бпла в орловской области" -> { if(d < 0) d = 1; }
                case "отбой опасности по бпла в орловской области", "отбой опасности бпла в орловской области" -> { if(d < 0) d = 0; }
                case "ракетная опасность в орловской области" -> { if(m < 0) m = 1; }
                case "орловская область: отбой ракетной опасности", "отбой ракетной опасности в орловской области" -> { if(m < 0) m = 0; }
            }
        }
        if(!articles) throw new IllegalArgumentException("Unrecognized regional feed");
        return new Signals(d,m);
    }
    boolean incomplete() { return drone < 0 || missile < 0; }
    Signals fill(Signals older) {
        return new Signals(drone < 0 ? older.drone : drone, missile < 0 ? older.missile : missile);
    }
    boolean output(int mode, boolean inverted, boolean previous) {
        int value = switch(mode) {
            case 1 -> drone;
            case 2 -> missile;
            default -> drone == 1 || missile == 1 ? 1 : Math.min(drone, missile);
        };
        return value < 0 ? previous : (value == 1) != inverted;
    }
}
