package altmenu;

import java.util.*;

/** Karakter basina sinirli sohbet/olay gunlugu. */
final class Notes {
    private final List<String> lines = new ArrayList<>();
    private final int limit;
    Notes(int limit) { this.limit = limit; }

    synchronized void add(String s) {
        s = s.replaceAll("§.", "");
        if (s.isBlank() || (!lines.isEmpty() && lines.get(lines.size() - 1).equals(s))) return;
        lines.add(s);
        if (lines.size() > limit) lines.remove(0);
    }

    synchronized List<String> last(int n) {
        return new ArrayList<>(lines.subList(Math.max(0, lines.size() - n), lines.size()));
    }
}
