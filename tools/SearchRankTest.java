package com.bouncerz.ui;

/** Run with: tools/test_search_rank.sh — checks the drawer search ordering rules. */
public final class SearchRankTest {

    private static int failures;

    public static void main(String[] args) {
        expect("Gmail", "com.google.android.gm", "gmail", SearchRank.EXACT);
        expect("Gmail", "com.google.android.gm", "gmai", SearchRank.PREFIX);
        expect("Gmail", "com.google.android.gm", "g", SearchRank.PREFIX);
        expect("Google Maps", "com.google.android.apps.maps", "maps", SearchRank.WORD);
        expect("Google Maps", "com.google.android.apps.maps", "gle ma", SearchRank.CONTAINS);
        expect("Gmail", "com.google.android.gm", "gm", SearchRank.PREFIX);
        expect("Photos", "com.google.android.apps.photos", "phto", SearchRank.LOOSE);
        expect("Camera", "com.google.android.GoogleCamera", "googlecamera", SearchRank.PACKAGE);
        expect("Clock", "com.google.android.deskclock", "xyz", SearchRank.NONE);
        expect("", null, "notes", SearchRank.NONE);

        // Ordering: the intended app has to beat alphabetically earlier matches.
        String[] labels = {"Clock", "Gmail", "Google Maps", "Gemini", "Gallery"};
        String needle = "gm";
        String best = null;
        int bestRank = Integer.MAX_VALUE;
        for (String label : labels) {
            int rank = SearchRank.rank(label, "x." + label, needle);
            if (rank >= 0 && rank < bestRank) {
                bestRank = rank;
                best = label;
            }
        }
        check("Gmail".equals(best), "loose match gm puts Gmail first, got " + best);

        if (failures > 0) {
            System.out.println(failures + " check(s) failed");
            System.exit(1);
        }
        System.out.println("all search ranking checks passed");
    }

    private static void expect(String label, String pkg, String needle, int wanted) {
        int actual = SearchRank.rank(label, pkg, needle);
        check(actual == wanted, "rank(" + label + ", " + needle + ") = " + actual
                + ", wanted " + wanted);
    }

    private static void check(boolean ok, String message) {
        if (!ok) {
            failures++;
            System.out.println("FAIL: " + message);
        }
    }
}
