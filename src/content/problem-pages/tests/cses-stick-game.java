import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Stick Game page (run by `npm run problems:verify`).
 * Expected results come from a reference that marks sets of positions with BitSet operations (all positions that
 * can reach a losing one), a different way of working than the programs on the page. Two families have an answer
 * that is known from an argument: only odd moves (W and L alternate) and the moves 1..k (L at multiples of k + 1).
 * Slow rung: the recursion without memory (method "wins" with two parameters) only gets heaps up to 22 sticks.
 */
class Tests {
    static int cases = 0;
    static int mostSticks = 1_000_000;

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }

    static void guard(int n, int[] moves) {
        if (n < 1 || n > 1_000_000 || moves.length < 1 || moves.length > 100) throw new IllegalStateException("bad size");
        boolean one = false;
        int[] sorted = moves.clone();
        Arrays.sort(sorted);
        for (int i = 0; i < sorted.length; i++) {
            if (sorted[i] < 1 || sorted[i] > n) throw new IllegalStateException("bad move: " + sorted[i]);
            if (i > 0 && sorted[i] == sorted[i - 1]) throw new IllegalStateException("a move appears twice");
            one |= sorted[i] == 1;
        }
        if (!one) throw new IllegalStateException("move 1 is missing");
    }

    /** Splits the heap sizes into rounds: the smallest size without a mark is losing; mark all sizes above it by one move. */
    static String reference(int n, int[] moves) {
        java.util.BitSet marked = new java.util.BitSet(n + 1);
        char[] row = new char[n];
        Arrays.fill(row, 'W');
        for (int losing = 0; losing <= n; losing = marked.nextClearBit(losing + 1)) {
            if (losing > 0) row[losing - 1] = 'L';
            for (int m : moves) if (m <= n - losing) marked.set(losing + m);
        }
        return new String(row);
    }

    static void compare(int n, int[] moves, String want) throws Exception {
        guard(n, moves);
        if (want.length() != n) throw new IllegalStateException("bad expected length");
        if (n > mostSticks) return;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(moves.length).append('\n');
        for (int m : moves) in.append(m).append(' ');
        String got = run(in.append('\n').toString()).trim();
        if (!got.equals(want)) {
            throw new AssertionError("n = " + n + ", moves " + Arrays.toString(moves) + ": expected " + shorten(want) + " but got " + shorten(got));
        }
        cases++;
    }

    static String shorten(String s) {
        return s.length() > 60 ? s.substring(0, 60) + "..." : s;
    }

    static void check(String want, int... moves) throws Exception {
        guard(want.length(), moves);
        if (!reference(want.length(), moves).equals(want)) throw new IllegalStateException("bad expected value: " + want);
        compare(want.length(), moves, want);
    }

    static void random(int n, int[] moves) throws Exception {
        compare(n, moves, reference(n, moves));
    }

    static void refuse(int n, int... moves) throws Exception {
        try {
            random(n, moves);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** 1 and k - 1 other different moves up to limit, shuffled. */
    static int[] moves(Random random, int k, int limit) {
        java.util.Set<Integer> set = new java.util.LinkedHashSet<>();
        set.add(1);
        while (set.size() < k) set.add(1 + random.nextInt(limit));
        java.util.List<Integer> list = new java.util.ArrayList<>(set);
        java.util.Collections.shuffle(list, random);
        int[] out = new int[k];
        for (int i = 0; i < k; i++) out[i] = list.get(i);
        return out;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("wins") && m.getParameterCount() == 2) mostSticks = 22;
        }
        refuse(5, 2, 3);
        refuse(5, 1, 6);
        refuse(5, 1, 1);
        refuse(0, 1);

        check("WLWWWWLWLW", 1, 3, 4);                       // the CSES example
        check("WLWLWLWLWL", 1);
        check("WWWLWWWLWW", 1, 2, 3);
        check("WWWWLWWWWL", 4, 2, 1, 3);
        check("W", 1);
        check("WL", 1);
        check("WLWLW", 1, 5);
        check("WLWLWWLWLW", 1, 6, 8);
        check("WWLWW", 2, 1, 5);
        check("WLWWWWLWLWWWWLWLWWWWLW", 4, 3, 1);           // period 7
        check("WLWWLWW", 1, 4, 7);

        Random random = new Random(57);
        for (int round = 0; round < 400; round++) {
            int n = 1 + random.nextInt(round < 200 ? 14 : 22);
            random(n, moves(random, 1 + random.nextInt(Math.min(n, 5)), n));
        }
        for (int round = 0; round < 200; round++) {
            int n = 1 + random.nextInt(400);
            random(n, moves(random, 1 + random.nextInt(Math.min(n, 100)), n));
        }

        int n = 1_000_000;
        int[] first = new int[100], odd = new int[100];
        for (int i = 0; i < 100; i++) {
            first[i] = 100 - i;
            odd[i] = 2 * i + 1;
        }
        char[] a = new char[n], b = new char[n];
        for (int s = 1; s <= n; s++) {
            a[s - 1] = s % 101 == 0 ? 'L' : 'W';
            b[s - 1] = s % 2 == 0 ? 'L' : 'W';
        }
        compare(n, first, new String(a));
        compare(n, odd, new String(b));
        compare(n, new int[] {1}, new String(b));           // the longest possible game
        random(n, moves(random, 100, n));
        random(n, moves(random, 100, 1000));
        random(n, new int[] {1, n});
        System.out.println("PASS " + cases + " cases");
    }
}
