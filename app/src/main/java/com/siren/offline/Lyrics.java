package com.siren.offline;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class Lyrics {
    private static final Pattern LRC = Pattern.compile(
            "\\[(?:\\d{1,3}:\\d{2}(?:[.:]\\d{1,3})?|[a-zA-Z]+:[^\\]\\r\\n]*)\\]");
    private static final Pattern TIME = Pattern.compile(
            "\\[(\\d{1,3}):(\\d{2})(?:[.:](\\d{1,3}))?\\]");

    record Line(long timeMs, String text) {}

    private Lyrics() {}

    static String text(String raw) {
        return raw == null ? "" : LRC.matcher(raw.replace("\uFEFF", "")).replaceAll("").trim();
    }

    static List<String> lines(String raw) {
        List<String> result = new ArrayList<>();
        for (String value : text(raw).split("\\r\\n|\\r|\\n")) {
            String line = value.trim();
            if (!line.isEmpty()) result.add(line);
        }
        return result;
    }

    static List<Line> parse(String raw) {
        List<Line> timed = new ArrayList<>();
        if (raw == null || raw.isEmpty()) return timed;
        String clean = raw.replace("\uFEFF", "");
        for (String row : clean.split("\\r\\n|\\r|\\n")) {
            Matcher matcher = TIME.matcher(row);
            List<Long> stamps = new ArrayList<>();
            while (matcher.find()) {
                long minutes = Long.parseLong(matcher.group(1));
                long seconds = Long.parseLong(matcher.group(2));
                String frac = matcher.group(3);
                long millis = 0;
                if (frac != null) {
                    millis = Long.parseLong(frac);
                    if (frac.length() == 1) millis *= 100;
                    else if (frac.length() == 2) millis *= 10;
                }
                stamps.add(minutes * 60_000L + seconds * 1000L + millis);
            }
            if (stamps.isEmpty()) continue;
            String content = LRC.matcher(row).replaceAll("").trim();
            if (content.isEmpty()) continue;
            for (long stamp : stamps) timed.add(new Line(stamp, content));
        }
        if (timed.isEmpty()) {
            List<Line> plain = new ArrayList<>();
            for (String line : lines(clean)) plain.add(new Line(-1, line));
            return plain;
        }
        timed.sort(Comparator.comparingLong(Line::timeMs));
        List<Line> merged = new ArrayList<>();
        for (Line item : timed) {
            if (!merged.isEmpty() && merged.get(merged.size() - 1).timeMs() == item.timeMs()) {
                Line prev = merged.get(merged.size() - 1);
                merged.set(merged.size() - 1, new Line(prev.timeMs(), prev.text() + "\n" + item.text()));
            } else {
                merged.add(item);
            }
        }
        return merged;
    }

    static int activeIndex(List<Line> lines, long positionMs) {
        if (lines.isEmpty() || lines.get(0).timeMs() < 0) return -1;
        int active = -1;
        for (int i = 0; i < lines.size(); i++) {
            if (lines.get(i).timeMs() <= positionMs + 150) active = i;
            else break;
        }
        return active;
    }
}
