package com.android.launcher3;

import java.util.Locale;

/** Locale-independent search for arbitrary label fragments, including camel-case suffixes. */
public final class TitleMatch {
    private TitleMatch() {}

    public static String normalize(String text) {
        if (text == null || text.isEmpty()) {
            return "";
        }
        StringBuilder sb = new StringBuilder(text.length());
        boolean prevSpace = true;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == '\u200B' || c == '\uFEFF') {
                continue;
            }
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                if (!prevSpace) {
                    sb.append(' ');
                    prevSpace = true;
                }
            } else {
                sb.append(c);
                prevSpace = false;
            }
        }
        int len = sb.length();
        if (len > 0 && sb.charAt(len - 1) == ' ') {
            sb.setLength(len - 1);
        }
        return sb.toString().toLowerCase(Locale.ROOT);
    }

    public static boolean contains(String label, String normalizedQuery) {
        if (label == null || normalizedQuery == null || normalizedQuery.isEmpty()) {
            return false;
        }
        return normalize(label).contains(normalizedQuery);
    }
}
