import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Hotel Queries page (run by `npm run problems:verify`).
 * Small and medium cases are compared with a plain loop over the hotels. Large ones are compared with maximums of
 * groups of 64 hotels and of groups of 64 such groups, all found by plain loops; for n <= 1,200 this reference is
 * itself compared with the plain loop. Some large answers are also known without any search.
 * Slow rung: the program that walks along the street (method "walk") only gets inputs for which this takes at most
 * 100 million steps. All others get every input, also n = m = 200,000 with groups that fit nowhere or only at the end.
 */
class Tests {
    static int cases = 0;
    static long mostSteps = Long.MAX_VALUE;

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

    static void compare(String input, int[] want) throws Exception {
        String printed = run(input).trim();
        String[] got = printed.isEmpty() ? new String[0] : printed.split("\\s+");
        if (got.length != want.length) throw new AssertionError("expected " + want.length + " numbers, got " + got.length);
        for (int i = 0; i < want.length; i++) {
            if (!got[i].equals("" + want[i])) {
                throw new AssertionError("answer " + (i + 1) + ": expected " + want[i] + " but got " + got[i]
                        + (input.length() < 500 ? " for\n" + input : ""));
            }
        }
        cases++;
    }

    static int[] plain(int[] start, int[] groups) {
        int[] rooms = start.clone(), answers = new int[groups.length];
        for (int g = 0; g < groups.length; g++) {
            int i = 0;
            while (i < rooms.length && rooms[i] < groups[g]) i++;
            if (i == rooms.length) continue;
            rooms[i] -= groups[g];
            answers[g] = i + 1;
        }
        return answers;
    }

    static int most(int[] values, int group) {
        int best = 0;
        for (int i = 64 * group; i < values.length && i < 64 * group + 64; i++) if (values[i] > best) best = values[i];
        return best;
    }

    static int[] threeLevels(int[] start, int[] groups) {
        int[] rooms = start.clone(), answers = new int[groups.length];
        int[] mid = new int[rooms.length / 64 + 1], top = new int[mid.length / 64 + 1];
        for (int i = 0; i < mid.length; i++) mid[i] = most(rooms, i);
        for (int i = 0; i < top.length; i++) top[i] = most(mid, i);
        for (int g = 0; g < groups.length; g++) {
            int t = 0;
            while (t < top.length && top[t] < groups[g]) t++;
            if (t == top.length) continue;
            int c = 64 * t;
            while (mid[c] < groups[g]) c++;
            int i = 64 * c;
            while (rooms[i] < groups[g]) i++;
            rooms[i] -= groups[g];
            mid[c] = most(rooms, c);
            top[t] = most(mid, t);
            answers[g] = i + 1;
        }
        return answers;
    }

    static int[] check(int[] hotels, int[] groups) throws Exception {
        int n = hotels.length, m = groups.length;
        if (n < 1 || n > 200_000 || m < 1 || m > 200_000) throw new IllegalStateException("bad size: " + n + " " + m);
        StringBuilder in = new StringBuilder().append(n).append(' ').append(m).append('\n');
        for (int h : hotels) {
            if (h < 1 || h > 1_000_000_000) throw new IllegalStateException("bad number of rooms: " + h);
            in.append(h).append(' ');
        }
        in.append('\n');
        for (int r : groups) {
            if (r < 1 || r > 1_000_000_000) throw new IllegalStateException("bad group: " + r);
            in.append(r).append(' ');
        }
        int[] want = threeLevels(hotels, groups);
        if (n <= 1200 && !Arrays.equals(want, plain(hotels, groups))) throw new IllegalStateException("the reference is wrong");
        long steps = 0;
        for (int a : want) steps += a == 0 ? n : a;
        if (steps <= mostSteps) compare(in.append('\n').toString(), want);
        return want;
    }

    static void check(int[] hotels, int[] groups, int... expected) throws Exception {
        if (!Arrays.equals(plain(hotels, groups), expected)) throw new IllegalStateException("bad expected values");
        check(hotels, groups);
    }

    static void refuse(int[] hotels, int... groups) throws Exception {
        try {
            check(hotels, groups);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static int[] random(Random random, int n, int most) {
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = 1 + random.nextInt(most);
        return x;
    }

    static int[] same(int n, int value) {
        int[] x = new int[n];
        Arrays.fill(x, value);
        return x;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("walk")) mostSteps = 100_000_000;
        }
        int max = 1_000_000_000;
        refuse(new int[] {1, 2}, 0);
        refuse(new int[] {1, 2}, max + 1);
        refuse(new int[] {0, 2}, 1);
        refuse(new int[] {max + 1}, 1);
        refuse(new int[0], 1);
        refuse(new int[] {1});

        // Examples, dry runs and edge cases of the page
        int[] cses = {3, 2, 4, 1, 5, 5, 2, 6};
        check(cses, new int[] {4, 4, 7, 1, 1}, 3, 5, 0, 1, 1);
        check(new int[] {2, 5, 3, 5, 4}, new int[] {3, 3, 3, 5, 2, 2}, 2, 3, 4, 0, 1, 2);
        check(cses, new int[] {6, 6}, 8, 0);
        check(new int[] {5}, new int[] {6, 3, 2, 1}, 0, 1, 1, 0);
        check(new int[] {4, 4, 4}, new int[] {4, 4, 4, 1}, 1, 2, 3, 0);
        check(new int[] {1, 1, 1, 1, 9}, new int[] {5, 5, 4}, 5, 0, 5);
        check(new int[] {1, 3}, new int[] {3, 1, 1}, 2, 1, 0);
        check(new int[] {max, max}, new int[] {max, max, 1}, 1, 2, 0);

        // Random small inputs, with many groups that fit nowhere and with few
        Random random = new Random(1143);
        for (int round = 0; round < 1500; round++) {
            int n = 1 + random.nextInt(35), most = 1 + random.nextInt(round % 5 == 0 ? max : 30);
            check(random(random, n, most), random(random, 1 + random.nextInt(60), Math.max(1, most / (1 + round % 4))));
        }
        for (int n : new int[] {1000, 1023, 1024, 1025}) {
            check(random(random, n, max), random(random, 5000, max / 3));
        }
        // Largest inputs
        int n = 200_000;
        for (int size : new int[] {131_072, n}) {
            check(random(random, size, max), random(random, n, max));
            check(random(random, size, max), random(random, n, max / 50));
        }
        int[] oneEach = check(same(n, 1), same(n, 1));
        int[] nowhere = check(same(n, 1), same(n, 2));
        int[] onlyLast = same(n, 1);
        onlyLast[n - 1] = max;
        onlyLast = check(onlyLast, same(n, 5000));
        for (int g = 0; g < n; g++) {
            if (oneEach[g] != g + 1 || nowhere[g] != 0 || onlyLast[g] != n) throw new IllegalStateException("reference");
        }
        System.out.println("PASS " + cases + " cases");
    }
}
