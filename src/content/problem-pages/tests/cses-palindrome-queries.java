import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;
import java.util.TreeSet;

/**
 * Tests for every "public class Main" on the Palindrome Queries page (run by `npm run problems:verify`).
 * Small cases are compared with a program that cuts out each piece and reverses it. For the largest inputs the
 * string is a palindrome in which some letters are broken and repaired, and all questions have the same middle.
 * Then the set of broken pairs tells the answer without looking at the string.
 * Slow rungs: the programs that compare letters (method "isPalindrome") or correct all later sums (method "repair")
 * only get inputs for which this takes at most 60 million steps. All others get every input.
 */
class Tests {
    static int cases = 0;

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

    static boolean slowQuestion = false, slowChange = false;

    static boolean valid(int n, int m, String s, String[] operations) {
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000 || s.length() != n || operations.length != m) return false;
        for (int i = 0; i < n; i++) if (s.charAt(i) < 'a' || s.charAt(i) > 'z') return false;
        for (String operation : operations) {
            String[] p = operation.split(" ");
            if (p.length != 3) return false;
            int a = Integer.parseInt(p[1]);
            if (a < 1 || a > n) return false;
            if (p[0].equals("1")) {
                if (p[2].length() != 1 || p[2].charAt(0) < 'a' || p[2].charAt(0) > 'z') return false;
            } else {
                if (!p[0].equals("2") || Integer.parseInt(p[2]) < a || Integer.parseInt(p[2]) > n) return false;
            }
        }
        return true;
    }

    static String byReversing(String s, String[] operations) {
        StringBuilder now = new StringBuilder(s), answers = new StringBuilder();
        for (String operation : operations) {
            String[] p = operation.split(" ");
            int a = Integer.parseInt(p[1]);
            if (p[0].equals("1")) {
                now.setCharAt(a - 1, p[2].charAt(0));
            } else {
                String piece = now.substring(a - 1, Integer.parseInt(p[2]));
                answers.append(new StringBuilder(piece).reverse().toString().equals(piece) ? "YES " : "NO ");
            }
        }
        return answers.toString().trim();
    }

    /** expected = the answers separated by spaces, or null if they have to be found by reversing. */
    static void check(String s, String[] operations, String expected) throws Exception {
        int n = s.length();
        if (!valid(n, operations.length, s, operations)) throw new IllegalStateException("bad input");
        long questionSteps = 0, changeSteps = 0;
        StringBuilder in = new StringBuilder().append(n).append(' ').append(operations.length).append('\n').append(s).append('\n');
        for (String operation : operations) {
            String[] p = operation.split(" ");
            int a = Integer.parseInt(p[1]);
            if (p[0].equals("1")) changeSteps += 2 * (n - a + 1);
            else questionSteps += (Integer.parseInt(p[2]) - a) / 2;
            in.append(operation).append('\n');
        }
        if (slowQuestion && questionSteps > 60_000_000 || slowChange && changeSteps > 60_000_000) return;
        if (expected == null || questionSteps <= 1_000_000) {
            String found = byReversing(s, operations);
            if (expected != null && !found.equals(expected)) throw new IllegalStateException("bad expected answers");
            expected = found;
        }
        String got = String.join(" ", run(in.toString()).trim().split("\\s+"));
        if (!got.equals(expected)) {
            throw new AssertionError(in.length() < 300 ? "expected " + expected + " but got " + got + " for\n" + in : "wrong answer for n = " + n);
        }
        cases++;
    }

    static void refuse(String s, String... operations) throws Exception {
        try {
            check(s, operations, null);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid input was accepted: " + s + " " + Arrays.toString(operations));
    }

    static String random(Random random, int n, int letters) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < n; i++) b.append((char) ('a' + random.nextInt(letters)));
        return b.toString();
    }

    static String[] randomOperations(Random random, int n, int m, int letters, int width, int changesOfTen) {
        String[] operations = new String[m];
        for (int k = 0; k < m; k++) {
            int a = 1 + random.nextInt(n), b = Math.min(n, a + random.nextInt(width));
            operations[k] = random.nextInt(10) < changesOfTen ? "1 " + a + " " + (char) ('a' + random.nextInt(letters)) : "2 " + a + " " + b;
        }
        return operations;
    }

    /** All letters are a, broken ones are b. The questions are a..n+1-a. Changes hit places up to maxPlace or their mirror. */
    static void brokenPairs(Random random, int n, int m, int maxPlace, int changesOfTen) throws Exception {
        boolean[] b = new boolean[n + 2];
        TreeSet<Integer> broken = new TreeSet<>();
        String[] operations = new String[m];
        StringBuilder answers = new StringBuilder();
        for (int k = 0; k < m; k++) {
            if (random.nextInt(10) < changesOfTen) {
                int pair = 1 + random.nextInt(maxPlace);
                if (!broken.isEmpty() && random.nextInt(4) > 0) pair = broken.last();
                int place = random.nextBoolean() ? pair : n + 1 - pair;
                b[place] = !b[place];
                operations[k] = "1 " + place + " " + (b[place] ? "b" : "a");
                if (b[pair] == b[n + 1 - pair]) broken.remove(pair);
                else broken.add(pair);
            } else {
                int a = 1 + random.nextInt(random.nextBoolean() ? maxPlace : 3);
                operations[k] = "2 " + a + " " + (n + 1 - a);
                answers.append(broken.isEmpty() || broken.last() < a ? "YES " : "NO ");
            }
        }
        check("a".repeat(n), operations, answers.toString().trim());
    }

    public static void main(String[] args) throws Exception {
        for (Method method : Main.class.getDeclaredMethods()) {
            if (method.getName().equals("isPalindrome")) slowQuestion = true;
            if (method.getName().equals("repair")) slowChange = true;
        }
        refuse("ab", "2 2 1");
        refuse("ab", "2 0 1");
        refuse("ab", "2 1 3");
        refuse("ab", "1 3 a");
        refuse("ab", "1 1 A");
        refuse("ab", "3 1 1");
        refuse("aB", "2 1 1");
        refuse("ab");
        refuse("", "2 1 1");

        // Examples, dry runs and edge cases of the page
        check("aybabtu", new String[] {"2 3 5", "1 3 x", "2 3 5", "1 5 x", "2 3 5"}, "YES NO YES");
        check("level", new String[] {"2 1 5", "2 2 3", "1 2 v", "2 1 5", "2 2 3", "2 3 3"}, "YES NO NO YES YES");
        check("a", new String[] {"2 1 1", "1 1 z", "2 1 1"}, "YES YES");
        check("abba", new String[] {"2 1 4", "2 2 3", "2 1 3"}, "YES YES NO");
        check("abca", new String[] {"2 1 4", "1 3 b", "1 3 b", "2 1 4"}, "NO YES");
        check("zaz", new String[] {"1 1 a", "2 1 3", "1 3 a", "2 1 3"}, "NO YES");
        check("abc", new String[] {"1 2 x"}, "");

        // Every question on every short string over a, b, before and after a change
        Random random = new Random(2420);
        for (int n = 1; n <= 7; n++) {
            for (int code = 0; code < 1 << n; code++) {
                StringBuilder s = new StringBuilder();
                for (int i = 0; i < n; i++) s.append((code >> i) % 2 == 0 ? 'a' : 'b');
                String[] operations = new String[n * (n + 1) + 1];
                int size = 0;
                for (int round = 0; round < 2; round++) {
                    for (int a = 1; a <= n; a++) for (int b = a; b <= n; b++) operations[size++] = "2 " + a + " " + b;
                    if (round == 0) operations[size++] = "1 " + (1 + random.nextInt(n)) + " " + (char) ('a' + random.nextInt(3));
                }
                check(s.toString(), operations, null);
            }
        }
        for (int round = 0; round < 300; round++) {
            int n = 1 + random.nextInt(70), letters = 1 + random.nextInt(3);
            check(random(random, n, letters), randomOperations(random, n, 150, letters, 1 + random.nextInt(n), 3), null);
        }
        // Two different halves whose hash values are equal if long values are left to overflow
        StringBuilder trap = new StringBuilder();
        for (int i = 0; i < 2048; i++) trap.append(Integer.bitCount(i) % 2 == 0 ? 'a' : 'b');
        check(trap.toString(), new String[] {"2 1 2048", "2 1 1024", "2 2 2048"}, "NO YES NO");
        brokenPairs(random, 1000, 2000, 500, 5);
        brokenPairs(random, 1001, 2000, 500, 5);

        // The largest inputs
        int max = 200_000;
        check(random(random, max, 26), randomOperations(random, max, max, 26, 5, 0), null);
        check(random(random, max, 2), randomOperations(random, max, max, 2, 20, 5), null);
        for (int n : new int[] {131_071, 131_072, max}) brokenPairs(random, n, max, n / 2, 5);
        brokenPairs(random, max, max, max / 2, 0);
        brokenPairs(random, max, max, 5, 9);
        System.out.println("PASS " + cases + " cases");
    }
}
