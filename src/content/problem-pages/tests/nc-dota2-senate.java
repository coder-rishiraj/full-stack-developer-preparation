import java.util.HashMap;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Dota2 Senate page (run by `npm run problems:verify`).
 * "Best strategy" is checked with a full game search for up to 10 senators: each one may ban any
 * other senator, and the winner is whoever can force the victory. Larger answers come from a
 * second simulation on a string. All rungs run on n = 10^4; the slowest one (a scan for every ban)
 * needs at most about n^2 / 2 = 5 * 10^7 steps there.
 */
class Tests {
    static int cases = 0;
    static final Map<String, Boolean> firstWins = new HashMap<>();

    static void validate(String s) {
        if (s.length() < 1 || s.length() > 10_000) throw new IllegalStateException("bad n: " + s.length());
        for (char c : s.toCharArray()) if (c != 'R' && c != 'D') throw new IllegalStateException("bad party: " + c);
    }

    /** Can the party of the senator in front force the victory? The line is a circle, cut at the turn. */
    static boolean firstWins(String line) {
        char me = line.charAt(0);
        if (line.indexOf(me == 'R' ? 'D' : 'R') < 0) return true;
        Boolean known = firstWins.get(line);
        if (known != null) return known;
        boolean wins = false;
        for (int i = 1; i < line.length() && !wins; i++) {
            String next = line.substring(1, i) + line.substring(i + 1) + me;
            wins = firstWins(next) == (next.charAt(0) == me);
        }
        firstWins.put(line, wins);
        return wins;
    }

    static String name(char c) {
        return c == 'R' ? "Radiant" : "Dire";
    }

    static String byGame(String s) {
        char me = s.charAt(0);
        return name(firstWins(s) ? me : me == 'R' ? 'D' : 'R');
    }

    static String byString(String s) {
        StringBuilder line = new StringBuilder(s);
        while (true) {
            char me = line.charAt(0);
            int target = line.indexOf(me == 'R' ? "D" : "R");
            if (target < 0) return name(me);
            line.deleteCharAt(target).deleteCharAt(0).append(me);
        }
    }

    static void check(String s) {
        validate(s);
        String want = byString(s);
        if (s.length() <= 10 && !byGame(s).equals(want)) throw new IllegalStateException("the judges disagree on " + s);
        String got = new Solution().predictPartyVictory(s);
        String shown = s.length() > 200 ? s.substring(0, 200) + "..." : s;
        if (!got.equals(want)) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        cases++;
    }

    static void check(String want, String s) {
        validate(s);
        if (!byString(s).equals(want)) throw new IllegalStateException("bad expected value for " + s);
        check(s);
    }

    static void refuse(String s) {
        try {
            check("Radiant", s);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + s);
    }

    public static void main(String[] args) {
        refuse("");
        refuse("RX");
        refuse("R".repeat(10_001));
        refuse("DR");                                    // a wrong expected value

        // Examples, dry runs, edge cases and mistakes on the page
        check("Radiant", "RD");
        check("Dire", "RDD");
        check("Radiant", "RRDDD");
        check("Radiant", "R");
        check("Dire", "D");
        check("Dire", "DR");
        check("Radiant", "RRRR");
        check("Dire", "DDDDD");
        check("Dire", "DDRRR");

        // The largest sizes
        int n = 10_000;
        check("Radiant", "R".repeat(n));
        check("Radiant", "RD".repeat(n / 2));
        check("Dire", "DR".repeat(n / 2));
        check("Radiant", "R".repeat(n / 2) + "D".repeat(n / 2));
        check("Dire", "D".repeat(n / 2) + "R".repeat(n / 2));
        check("Dire", "R" + "D".repeat(n - 1));
        check("Radiant", "R".repeat(n - 1) + "D");
        Random random = new Random(649);
        for (int t = 0; t < 12; t++) {
            StringBuilder s = new StringBuilder();
            for (int i = 0; i < n; i++) s.append(random.nextInt(100) < 47 + t / 2 ? 'R' : 'D');
            check(s.toString());
        }

        // Every string of up to 10 senators, and random ones
        for (int len = 1; len <= 10; len++) {
            for (int mask = 0; mask < 1 << len; mask++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < len; i++) s.append((mask >> i & 1) == 1 ? 'R' : 'D');
                check(s.toString());
            }
        }
        for (int t = 0; t < 3_000; t++) {
            StringBuilder s = new StringBuilder();
            int len = 11 + random.nextInt(60);
            for (int i = 0; i < len; i++) s.append(random.nextBoolean() ? 'R' : 'D');
            check(s.toString());
        }
        System.out.println("PASS " + cases + " cases");
    }
}
