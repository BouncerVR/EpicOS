package com.bouncerz.ui;

import java.util.Locale;

/**
 * Scores an app against what the user typed in the app drawer. Lower is better, so the
 * app they meant lands first in the grid instead of wherever the alphabet puts it.
 * Deliberately plain Java with no Android types, so the rules can be tested on their own.
 */
final class SearchRank {

    static final int EXACT = 0;
    static final int PREFIX = 1;
    static final int WORD = 2;
    static final int CONTAINS = 3;
    static final int PACKAGE = 4;
    /** Skipped letters: "gm" finds Gmail, "phto" finds Photos. */
    static final int LOOSE = 5;
    static final int NONE = -1;

    private SearchRank() {
    }

    static int rank(String label, String pkg, String needle) {
        if (needle == null || needle.isEmpty()) {
            return EXACT;
        }
        String name = label == null ? "" : label.toLowerCase(Locale.getDefault());
        String id = pkg == null ? "" : pkg.toLowerCase(Locale.getDefault());
        if (name.equals(needle)) {
            return EXACT;
        }
        if (name.startsWith(needle)) {
            return PREFIX;
        }
        if (startsAnyWord(name, needle)) {
            return WORD;
        }
        if (name.contains(needle)) {
            return CONTAINS;
        }
        if (id.contains(needle)) {
            return PACKAGE;
        }
        if (needle.length() >= 2 && initialsMatch(name, needle)) {
            return LOOSE;
        }
        return NONE;
    }

    private static boolean startsAnyWord(String label, String needle) {
        for (int i = 1; i < label.length(); i++) {
            char previous = label.charAt(i - 1);
            if ((previous == ' ' || previous == '-' || previous == '.')
                    && label.startsWith(needle, i)) {
                return true;
            }
        }
        return false;
    }

    private static boolean initialsMatch(String label, String needle) {
        int at = 0;
        for (int i = 0; i < label.length() && at < needle.length(); i++) {
            if (label.charAt(i) == needle.charAt(at)) {
                at++;
            }
        }
        return at == needle.length();
    }
}
