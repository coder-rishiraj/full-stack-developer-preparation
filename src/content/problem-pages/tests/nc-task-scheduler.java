import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Task Scheduler page (run by `npm run problems:verify`).
 * Small inputs are compared with a breadth-first search over all states, in which every slot may
 * run any ready letter or stay idle. Large inputs are compared with a count per block of n + 1 slots.
 * The rung that tries every order (method "search") only gets inputs with at most 8 tasks.
 */
class Tests {
    static int cases = 0;
    static boolean slow = false;

    static void requireValid(char[] tasks, int n) {
        boolean ok = tasks.length >= 1 && tasks.length <= 10_000 && n >= 0 && n <= 100;
        for (char t : tasks) ok &= t >= 'A' && t <= 'Z';
        if (!ok) throw new IllegalStateException("bad test case: " + tasks.length + " tasks, n = " + n);
    }

    /** Level by level: all states (copies left, slots to wait) reachable after 0, 1, 2, … slots. */
    static int bruteForce(char[] tasks, int n) {
        char[] letters = distinct(tasks);
        int k = letters.length;
        byte[] start = new byte[2 * k];
        for (char t : tasks) start[Arrays.binarySearch(letters, t)]++;
        Set<String> level = new HashSet<>();
        level.add(new String(start, java.nio.charset.StandardCharsets.ISO_8859_1));
        for (int slots = 0; ; slots++) {
            Set<String> next = new HashSet<>();
            for (String code : level) {
                byte[] state = code.getBytes(java.nio.charset.StandardCharsets.ISO_8859_1);
                int todo = 0;
                for (int i = 0; i < k; i++) todo += state[i];
                if (todo == 0) return slots;
                for (int run = -1; run < k; run++) {
                    if (run >= 0 && (state[run] == 0 || state[k + run] > 0)) continue;
                    byte[] to = state.clone();
                    for (int i = 0; i < k; i++) if (to[k + i] > 0) to[k + i]--;
                    if (run >= 0) {
                        to[run]--;
                        to[k + run] = (byte) n;
                    }
                    next.add(new String(to, java.nio.charset.StandardCharsets.ISO_8859_1));
                }
            }
            level = next;
        }
    }

    static char[] distinct(char[] tasks) {
        StringBuilder seen = new StringBuilder();
        char[] sorted = tasks.clone();
        Arrays.sort(sorted);
        for (char t : sorted) if (seen.length() == 0 || seen.charAt(seen.length() - 1) != t) seen.append(t);
        return seen.toString().toCharArray();
    }

    /** Blocks of n + 1 slots; each block runs the n + 1 letters with the most copies left. */
    static int byBlocks(char[] tasks, int n) {
        int[] left = new int[26];
        for (char t : tasks) left[t - 'A']++;
        int todo = tasks.length, slots = 0;
        while (todo > 0) {
            Arrays.sort(left);
            int ran = 0;
            for (int i = 25; i >= 0 && ran <= n && left[i] > 0; i--) {
                left[i]--;
                ran++;
            }
            todo -= ran;
            slots += todo > 0 ? n + 1 : ran;
        }
        return slots;
    }

    static void check(char[] tasks, int n, int want) {
        requireValid(tasks, n);
        if (slow && tasks.length > 8) return;
        char[] given = tasks.clone();
        int got = new Solution().leastInterval(given, n);
        String name = tasks.length > 30 ? tasks.length + " tasks" : new String(tasks);
        if (got != want) throw new AssertionError(name + ", n = " + n + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, tasks)) throw new AssertionError(name + ": the input was changed");
        cases++;
    }

    static void check(String tasks, int n, int want) {
        if (tasks.length() <= 9 && n <= 100 && bruteForce(tasks.toCharArray(), n) != want) {
            throw new IllegalStateException("wrong expected value for " + tasks + ", n = " + n);
        }
        check(tasks.toCharArray(), n, want);
    }

    static void refuse(String tasks, int n) {
        try {
            requireValid(tasks.toCharArray(), n);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + tasks + ", n = " + n);
    }

    public static void main(String[] args) {
        for (Method m : Solution.class.getDeclaredMethods()) if (m.getName().equals("search")) slow = true;
        refuse("", 1);
        refuse("AbA", 1);
        refuse("AA", 101);
        refuse("AA", -1);

        // Examples, dry run, edge cases and traces on the page
        check("AAABBB", 2, 8);
        check("ACABDB", 1, 6);
        check("AAABBB", 3, 10);
        check("AAABBC", 2, 7);
        check("AAAABBCCC", 2, 10);
        check("ACCC", 0, 4);
        check("A", 100, 1);
        check("AAAA", 3, 13);
        check("AABBCCDD", 2, 8);
        check("ABCDEF", 5, 6);
        check("ABCCC", 1, 5);

        // Largest sizes
        char[] same = new char[10_000], even = new char[10_000];
        Arrays.fill(same, 'Z');
        for (int i = 0; i < even.length; i++) even[i] = (char) ('A' + i % 26);
        check(same, 100, 1_009_900);
        check(same, 0, 10_000);
        check(even, 100, 38_800);
        check(even, 25, 10_000);
        check(even, 0, 10_000);

        Random random = new Random(212);
        for (int t = 0; t < 1500; t++) {
            char[] tasks = new char[1 + random.nextInt(8)];
            int letters = 1 + random.nextInt(4), n = random.nextInt(5);
            for (int i = 0; i < tasks.length; i++) tasks[i] = (char) ('A' + random.nextInt(letters));
            check(tasks, n, bruteForce(tasks, n));
        }
        for (int t = 0; t < 300; t++) {
            char[] tasks = new char[1 + random.nextInt(t < 280 ? 300 : 10_000)];
            int letters = 1 + random.nextInt(26), n = random.nextInt(t % 2 == 0 ? 8 : 101);
            boolean skewed = random.nextBoolean();
            for (int i = 0; i < tasks.length; i++) {
                tasks[i] = (char) ('A' + (skewed && random.nextInt(3) == 0 ? 0 : random.nextInt(letters)));
            }
            check(tasks, n, byBlocks(tasks, n));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
