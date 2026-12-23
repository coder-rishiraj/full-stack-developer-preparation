import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Reconstruct Itinerary page (run by `npm run problems:verify`).
 * Up to 12 tickets, the expected route comes from a table over all sets of unused tickets. For any size, a second
 * check follows the returned route and proves at each step that no smaller flight could be completed (by counting
 * arrivals and departures, and by reachability). Neither shares code with the page.
 * Slow rungs: the one with the method "tryAll" gets at most 9 tickets, the one with "extend" at most 14, apart from
 * large inputs without a real choice (marked easy), which "extend" also gets.
 */
class Tests {
    static int cases = 0;
    static int limit = 300;
    static boolean plain = false;                                // the rung that tries everything

    static List<List<String>> tickets(String text) {
        List<List<String>> list = new ArrayList<>();
        for (String t : text.trim().split("\\s+")) list.add(List.of(t.substring(0, 3), t.substring(4)));
        return list;
    }

    /** Can all these tickets be flown in one route that begins at start? Counts balances and what can be reached. */
    static boolean possible(String start, List<List<String>> tickets) {
        Map<String, Integer> balance = new HashMap<>();
        for (List<String> t : tickets) {
            balance.merge(t.get(0), 1, Integer::sum);
            balance.merge(t.get(1), -1, Integer::sum);
        }
        int extra = 0;
        for (Map.Entry<String, Integer> e : balance.entrySet()) {
            if (e.getValue() > 1 || e.getValue() == 1 && !e.getKey().equals(start)) return false;
            if (e.getValue() < 0) extra -= e.getValue();
        }
        if (extra > 1 || extra != Math.max(0, balance.getOrDefault(start, 0))) return false;
        List<String> reached = new ArrayList<>(List.of(start));
        for (boolean more = true; more; ) {
            more = false;
            for (List<String> t : tickets) {
                if (reached.contains(t.get(0)) && !reached.contains(t.get(1))) more = reached.add(t.get(1));
            }
        }
        for (List<String> t : tickets) if (!reached.contains(t.get(0))) return false;
        return true;
    }

    static void validate(List<List<String>> tickets) {
        if (tickets.isEmpty() || tickets.size() > 300) throw new IllegalStateException("bad number of tickets");
        for (List<String> t : tickets) {
            if (t.size() != 2 || t.get(0).equals(t.get(1))) throw new IllegalStateException("bad ticket " + t);
            for (String a : t) if (!a.matches("[A-Z]{3}")) throw new IllegalStateException("bad airport " + a);
        }
        if (!possible("JFK", tickets)) throw new IllegalStateException("no itinerary uses all tickets");
    }

    /** The smallest route text for the tickets in mask, starting at `at`, or null. */
    static String table(List<List<String>> tickets, String at, int mask, Map<String, String> memo) {
        if (mask == 0) return at;
        String key = at + mask;
        if (memo.containsKey(key)) return memo.get(key);
        String best = null;
        for (int i = 0; i < tickets.size(); i++) {
            if ((mask >> i & 1) == 0 || !tickets.get(i).get(0).equals(at)) continue;
            String rest = table(tickets, tickets.get(i).get(1), mask & ~(1 << i), memo);
            if (rest != null && (best == null || (at + rest).compareTo(best) < 0)) best = at + rest;
        }
        memo.put(key, best);
        return best;
    }

    /** Follows the route and checks that it is legal and that no smaller flight was possible at any step. */
    static String problem(List<List<String>> tickets, List<String> route) {
        if (route == null || route.size() != tickets.size() + 1 || !route.get(0).equals("JFK")) return "bad length or start";
        List<List<String>> left = new ArrayList<>(tickets);
        for (int i = 1; i < route.size(); i++) {
            String at = route.get(i - 1), to = route.get(i);
            if (!left.contains(List.of(at, to))) return "no unused ticket " + at + "-" + to;
            for (List<String> t : new ArrayList<>(left)) {
                if (!t.get(0).equals(at) || t.get(1).compareTo(to) >= 0) continue;
                left.remove(t);
                if (possible(t.get(1), left)) return "step " + i + " could go to " + t.get(1) + " instead of " + to;
                left.add(t);
            }
            left.remove(List.of(at, to));
        }
        return null;
    }

    static void check(List<List<String>> tickets, boolean easy) {
        validate(tickets);
        if (tickets.size() > limit && (plain || !easy)) return;
        List<List<String>> given = new ArrayList<>();
        for (List<String> t : tickets) given.add(new ArrayList<>(t));
        List<String> got = new Solution().findItinerary(given);
        String wrong = problem(tickets, got);
        if (wrong == null && tickets.size() <= 12) {
            String want = table(tickets, "JFK", (1 << tickets.size()) - 1, new HashMap<>());
            if (!String.join("", got).equals(want)) wrong = "expected " + want;
        }
        if (wrong != null) throw new AssertionError(wrong + (tickets.size() <= 20 ? " for " + tickets + ", got " + got : ""));
        if (!given.equals(tickets)) throw new AssertionError("the input was changed");
        cases++;
    }

    static void expect(String tickets, String route) {
        List<List<String>> t = tickets(tickets);
        List<String> want = List.of(route.split(" "));
        if (problem(t, want) != null) throw new IllegalStateException("bad expected route: " + problem(t, want));
        check(t, false);
    }

    static void refuse(List<List<String>> tickets) {
        try {
            check(tickets, false);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + tickets);
    }

    static String name(int i) {
        return i == 0 ? "JFK" : "" + (char) ('A' + i / 676 % 26) + (char) ('A' + i / 26 % 26) + (char) ('A' + i % 26);
    }

    /** A random walk over a few airports: its flights, shuffled, always form an itinerary. */
    static List<List<String>> walk(int flights, int airports, Random r) {
        List<List<String>> list = new ArrayList<>();
        int shift = r.nextInt(10_000);
        int at = 0;
        for (int i = 0; i < flights; i++) {
            int to = (at + 1 + r.nextInt(airports - 1)) % airports;
            list.add(List.of(name(at == 0 ? 0 : at * 7 + shift), name(to == 0 ? 0 : to * 7 + shift)));
            at = to;
        }
        Collections.shuffle(list, r);
        return list;
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("tryAll")) {
                limit = 9;
                plain = true;
            }
            if (m.getName().equals("extend")) limit = 14;
        }
        refuse(new ArrayList<>());
        refuse(tickets("JFK-JFK"));
        refuse(tickets("JFK-Abc"));
        refuse(tickets("ATL-JFK"));
        refuse(tickets("JFK-ATL JFK-BOS"));
        refuse(tickets("JFK-ATL ATL-JFK BOS-DEN DEN-BOS"));

        // Examples, dry runs, edge cases and the examples for mistakes
        expect("MUC-LHR JFK-MUC SFO-SJC LHR-SFO", "JFK MUC LHR SFO SJC");
        expect("JFK-SFO JFK-ATL SFO-ATL ATL-JFK ATL-SFO", "JFK ATL JFK SFO ATL SFO");
        expect("ATL-BER JFK-ATL BOS-JFK ATL-DEN JFK-BOS DEN-ATL", "JFK BOS JFK ATL DEN ATL BER");
        expect("JFK-ATL", "JFK ATL");
        expect("JFK-KUL JFK-NRT NRT-JFK", "JFK NRT JFK KUL");
        expect("JFK-ATL ATL-JFK JFK-ATL ATL-JFK", "JFK ATL JFK ATL JFK");
        expect("JFK-ATL ATL-JFK JFK-ATL", "JFK ATL JFK ATL");
        expect("JFK-BOS BOS-JFK JFK-ATL ATL-JFK", "JFK ATL JFK BOS JFK");

        Random r = new Random(44);
        for (int t = 0; t < 1_500; t++) check(walk(1 + r.nextInt(9), 2 + r.nextInt(5), r), false);
        for (int t = 0; t < 300; t++) check(walk(10 + r.nextInt(3), 3 + r.nextInt(5), r), false);
        for (int t = 0; t < 40; t++) check(walk(13 + r.nextInt(60), 3 + r.nextInt(20), r), false);
        check(walk(300, 2, r), true);
        check(walk(300, 12, r), false);
        check(walk(300, 100, r), false);

        // 300 tickets: one long line, one long circle, and a dead end that comes first in the alphabet
        List<List<String>> line = new ArrayList<>(), circle, trap = new ArrayList<>();
        for (int i = 0; i < 300; i++) line.add(List.of(name(i), name(i + 1)));
        circle = new ArrayList<>(line.subList(0, 299));
        circle.add(List.of(name(299), "JFK"));
        trap.add(List.of("JFK", "AAA"));
        for (int i = 1; i <= 149; i++) {
            trap.add(List.of(i % 2 == 0 ? "JFK" : "AAA", name(i)));
            trap.add(List.of(name(i), i % 2 == 0 ? "JFK" : "AAA"));
        }
        Collections.reverse(line);
        check(line, true);
        check(circle, true);
        check(trap, false);
        System.out.println("PASS " + cases + " cases");
    }
}
