package com.android.launcher3;

import java.util.Locale;

/** Locale-independent search for arbitrary label fragments, including camel-case suffixes. */
public final class TitleMatch {
    private TitleMatch() {}

    public static String normalize(String query) {
        return query.trim().toLowerCase(Locale.ROOT);
    }

    public static boolean contains(String label, String normalizedQuery) {
        return label.toLowerCase(Locale.ROOT).contains(normalizedQuery);
    }
}
