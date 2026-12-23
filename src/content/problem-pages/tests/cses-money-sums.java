import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.Random;
import java.util.StringTokenizer;

/**
 * Tests for every "public class Main" on the Money Sums page (run by `npm run problems:verify`).
 * Up to 14 coins the expected sums come from all 2^n selections. Larger inputs are compared with a table
 * that stores, for each sum, the smallest number of the coin with which it can be made ("first coin that
 * completes it"). The output is compared token by token: the count, then every sum in order.
 * Slow rung: the program that tries every selection (method "collect") only gets up to 16 coins.
 */
class Tests {
    static int cases = 0;
    static int limit = 100;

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

    static boolean[] allSelections(int[] coins, int total) {
        boolean[] made = new boolean[total + 1];
        for (int mask = 0; mask < 1 << coins.length; mask++) {
            int sum = 0;
            for (int i = 0; i < coins.length; i++) sum += (mask >> i & 1) * coins[i];
            made[sum] = true;
        }
        return made;
    }

    /** first[s] = the smallest i so that some of the first i coins make s. */
    static boolean[] byFirstCoin(int[] coins, int total) {
        int[] first = new int[total + 1];
        Arrays.fill(first, Integer.MAX_VALUE);
        first[0] = 0;
        for (int i = 1; i <= coins.length; i++) {
            for (int s = coins[i - 1]; s <= total; s++) {
                if (first[s - coins[i - 1]] < i && first[s] > i) first[s] = i;
            }
        }
        boolean[] made = new boolean[total + 1];
        for (int s = 0; s <= total; s++) made[s] = first[s] != Integer.MAX_VALUE;
        return made;
    }

    static void check(int... coins) throws Exception {
        boolean ok = coins.length >= 1 && coins.length <= 100;
        for (int c : coins) ok &= c >= 1 && c <= 1000;
        if (!ok) throw new IllegalStateException("invalid case");
        if (coins.length > limit) return;

        int total = Arrays.stream(coins).sum();
        boolean[] made = coins.length <= 14 ? allSelections(coins, total) : byFirstCoin(coins, total);
        int count = 0;
        StringBuilder in = new StringBuilder().append(coins.length).append('\n');
        for (int c : coins) in.append(c).append(' ');
        in.setCharAt(in.length() - 1, '\n');
        for (int s = 1; s <= total; s++) if (made[s]) count++;

        String name = coins.length > 20 ? coins.length + " coins" : Arrays.toString(coins);
        StringTokenizer got = new StringTokenizer(run(in.toString()));
        same(name, count, got);
        for (int s = 1; s <= total; s++) if (made[s]) same(name, s, got);
        if (got.hasMoreTokens()) throw new AssertionError(name + ": too much output, " + got.nextToken());
        cases++;
    }

    static void same(String name, int want, StringTokenizer got) {
        String token = got.hasMoreTokens() ? got.nextToken() : "nothing";
        if (!token.equals("" + want)) throw new AssertionError(name + ": expected " + want + " but got " + token);
    }

    static void expect(String output, int... coins) throws Exception {
        boolean[] made = allSelections(coins, Arrays.stream(coins).sum());
        StringBuilder list = new StringBuilder();
        for (int s = 1; s < made.length; s++) if (made[s]) list.append(' ').append(s);
        if (!list.toString().trim().equals(output)) throw new IllegalStateException("bad expected value " + output);
        check(coins);
    }

    static void refuse(int... coins) throws Exception {
        try {
            check(coins);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int max) {
        int[] coins = new int[n];
        for (int i = 0; i < n; i++) coins[i] = 1 + random.nextInt(max);
        return coins;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) if (m.getName().equals("collect")) limit = 16;
        refuse();
        refuse(0);
        refuse(5, 1001);
        refuse(new int[101]);

        expect("2 4 5 6 7 8 9 11 13", 4, 2, 5, 2);          // Example 1 and all dry runs
        expect("2 4 6", 2, 2, 2);                           // Example 2
        expect("2 4 6 8", 4, 2, 2);                         // the coins of the diagrams
        expect("7", 7);
        expect("1", 1);
        expect("1000", 1000);
        expect("1 2 3 4 5 6 7 8 9 10 11 12 13 14 15", 1, 2, 4, 8);
        expect("1 1000 1001", 1000, 1);
        check(5, 2, 2, 4);
        check(87, 98, 17, 57, 14, 98, 66, 33, 79, 79);
        check(267, 958, 467, 482, 321, 452, 331, 895, 377, 414);

        Random random = new Random(36);
        for (int t = 0; t < 400; t++) check(random(random, 1 + random.nextInt(9), 1 + random.nextInt(30)));
        for (int t = 0; t < 10; t++) check(random(random, 15 + random.nextInt(2), 1000));
        for (int t = 0; t < 12; t++) check(random(random, 17 + random.nextInt(84), 1 + random.nextInt(300)));
        check(random(random, 100, 1000));
        Integer[] same = Collections.nCopies(100, 1000).toArray(new Integer[0]);
        check(Arrays.stream(same).mapToInt(Integer::intValue).toArray());   // the largest total, 100 sums
        int[] ones = new int[100], full = new int[100];
        for (int i = 0; i < 100; i++) {
            ones[i] = 1;
            full[i] = i < 10 ? 1 << i : 1000;               // every sum up to 91,023 is possible
        }
        check(ones);
        check(full);
        System.out.println("PASS " + cases + " cases");
    }
}
