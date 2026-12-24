import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Robot Path page (run by `npm run problems:verify`).
 * Small paths are compared with a walk on a grid that is four times as fine: one unit is four steps. There the
 * robot stops at the first visited point, without a special rule for turning back: turning back costs one quarter
 * too much, and rounding down to whole units removes it. All other meetings happen at whole numbers.
 * Large paths (spirals, stairs, a comb) have a distance that is known by construction.
 * Slow rungs: the program that takes single steps (method "stepByStep") only gets paths with at most 3 million
 * steps, and the one that compares all pairs (method "compareWithAll") only paths with at most 5,000 commands.
 */
class Tests {
    static int cases = 0, mostCommands = 100_000;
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

    static void guard(String d, int[] x) {
        if (d.length() != x.length || x.length < 1 || x.length > 100_000) throw new IllegalStateException("bad n");
        for (int i = 0; i < x.length; i++) {
            if ("UDLR".indexOf(d.charAt(i)) < 0) throw new IllegalStateException("bad direction " + d.charAt(i));
            if (x[i] < 1 || x[i] > 1_000_000) throw new IllegalStateException("bad length " + x[i]);
        }
    }

    /** The walk on the fine grid. All coordinates must stay between -250 and 250 units. */
    static long walk(String d, int[] x) {
        boolean[][] seen = new boolean[2001][2001];
        int a = 1000, b = 1000;
        long quarters = 0;
        seen[a][b] = true;
        for (int i = 0; i < x.length; i++) {
            for (int step = 0; step < 4 * x[i]; step++) {
                switch (d.charAt(i)) {
                    case 'U' -> b++;
                    case 'D' -> b--;
                    case 'L' -> a--;
                    default -> a++;
                }
                quarters++;
                if (seen[a][b]) return quarters / 4;
                seen[a][b] = true;
            }
        }
        return quarters / 4;
    }

    static void compare(String d, int[] x, long expected) throws Exception {
        guard(d, x);
        long steps = 0;
        for (int v : x) steps += v;
        if (steps > mostSteps || x.length > mostCommands) return;
        StringBuilder in = new StringBuilder().append(x.length).append('\n');
        for (int i = 0; i < x.length; i++) in.append(d.charAt(i)).append(' ').append(x[i]).append('\n');
        String got = run(in.toString()).trim();
        if (!got.equals("" + expected)) {
            throw new AssertionError((x.length < 40 ? in : "n = " + x.length) + ": expected " + expected + " but got " + got);
        }
        cases++;
    }

    /** path as text, for example "U2 R3 D1". */
    static void check(long expected, String path) throws Exception {
        String[] parts = path.split(" ");
        StringBuilder d = new StringBuilder();
        int[] x = new int[parts.length];
        long reach = 0;
        for (int i = 0; i < x.length; i++) {
            d.append(parts[i].charAt(0));
            x[i] = Integer.parseInt(parts[i].substring(1));
            reach += x[i];
        }
        guard(d.toString(), x);
        if (reach <= 250 && walk(d.toString(), x) != expected) throw new IllegalStateException("bad expected value: " + path);
        compare(d.toString(), x, expected);
    }

    static void refuse(String path) throws Exception {
        try {
            check(1, path);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    static long sum(int[] x) {
        long sum = 0;
        for (int v : x) sum += v;
        return sum;
    }

    public static void main(String[] args) throws Exception {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals("stepByStep")) mostSteps = 3_000_000;
            if (m.getName().equals("compareWithAll")) mostCommands = 5000;
        }
        refuse("X1");
        refuse("U0");
        refuse("U1000001");

        // Examples, edge cases and the short official tests
        check(9, "U2 R3 D1 L5 U2");
        check(12, "R1 R3 U3 L2 D5 R4");
        check(1, "U1");
        check(5, "U5 D5");
        check(7, "U5 U2 D9 R1");
        check(10, "U5 U5");
        check(8, "R2 U2 L2 D2");
        check(8, "R2 U2 L2 D5");
        check(10, "R3 U1 L4 D1 R5");
        check(12, "R3 U1 L4 D2 R1 U5");
        check(21, "R4 U3 L6 D3 R1 U1 R3");
        check(11, "R4 U2 L2 D1 R2");
        check(11, "R4 U2 L3 D2 R9");
        check(25, "R10 D5 L5 U10");
        check(25, "U10 R5 D5 L10");
        check(25, "L10 U5 R5 D10");
        check(25, "D10 L5 U5 R10");
        check(10, "U2 R2 D3 L2 U2");
        check(26, "L11 L4 U3 R5 D7");
        check(8, "R2 U1 L3 D1 R100");
        check(8, "U2 R1 D3 L1 U100");
        check(1, "L1 R1");
        check(4_000_000, "R1000000 U1000000 L1000000 D1000000");
        check(3_000_000, "R1000000 R1000000 R1000000");

        // Random small paths
        Random random = new Random(1742);
        String sides = "UDLR";
        for (int round = 0; round < 3000; round++) {
            int n = 1 + random.nextInt(12), most = 1 + random.nextInt(6);
            StringBuilder d = new StringBuilder();
            int[] x = new int[n];
            for (int i = 0; i < n; i++) {
                char c = sides.charAt(random.nextInt(4));
                // mostly turns, so that the path does not end at once
                while (i > 0 && random.nextInt(8) > 0 && (c == 'U' || c == 'D') == (d.charAt(i - 1) == 'U' || d.charAt(i - 1) == 'D')) {
                    c = sides.charAt(random.nextInt(4));
                }
                d.append(c);
                x[i] = 1 + random.nextInt(most);
            }
            if (sum(x) <= 250) compare(d.toString(), x, walk(d.toString(), x));
        }
        // Random long paths: a command that would touch is usually replaced by another one
        for (int round = 0; round < 300; round++) {
            StringBuilder d = new StringBuilder();
            int[] x = new int[0];
            int want = 10 + random.nextInt(30);
            long moved = 0;
            for (int tries = 0; tries < 60 && x.length < want && moved < 240; tries++) {
                String nextD = d.toString() + sides.charAt(random.nextInt(4));
                int[] nextX = java.util.Arrays.copyOf(x, x.length + 1);
                nextX[x.length] = 1 + random.nextInt(9);
                if (sum(nextX) > 250) continue;
                boolean free = walk(nextD, nextX) == sum(nextX);
                if (!free && random.nextInt(25) > 0) continue;
                d = new StringBuilder(nextD);
                x = nextX;
                moved = sum(x);
                if (!free) break;
            }
            if (x.length > 0) compare(d.toString(), x, walk(d.toString(), x));
        }
        // Spirals outwards and inwards, with and without a last move that crosses the previous ring
        for (int n : new int[] {1000, 4000, 100_000}) {
            StringBuilder out = new StringBuilder(), in = new StringBuilder();
            int[] outX = new int[n], inX = new int[n];
            for (int i = 0; i < n; i++) {
                out.append("RULD".charAt(i % 4));
                in.append("RULD".charAt(i % 4));
                outX[i] = i / 2 + 1;
                inX[i] = (n - i + 1) / 2 + 1;
            }
            compare(out.toString(), outX, sum(outX));
            compare(in.toString(), inX, sum(inX));
            // The robot turns to the inside too early: after 2 steps beside the ring before, one unit away from it
            outX[n - 2] = 2;
            long before = sum(outX) - outX[n - 1];
            outX[n - 1] = 1_000_000;
            compare(out.toString(), outX, before + 1);
        }
        // Stairs up to the right, then left above all of them, then down onto the stairs
        for (int n : new int[] {2000, 100_000}) {
            StringBuilder d = new StringBuilder();
            int[] x = new int[n];
            long right = 0, up = 0;
            for (int i = 0; i < n - 2; i++) {
                d.append(i % 2 == 0 ? 'R' : 'U');
                x[i] = 1 + random.nextInt(n == 2000 ? 100 : 1_000_000);
                if (i % 2 == 0) right += x[i];
                else up += x[i];
            }
            d.append("LD");
            x[n - 2] = n == 2000 ? 5000 : 1_000_000;
            x[n - 1] = 1_000_000;
            long column = right - x[n - 2], at = 0, height = 0;
            for (int i = 0; at < column; i++) {                     // the highest point of the stairs in this column
                if (i % 2 == 0) at += x[i];
                else height += x[i];
            }
            long drop = up - height;
            compare(d.toString(), x, sum(x) - x[n - 1] + Math.min(drop, x[n - 1]));
        }
        // A comb: high teeth to the right, then back below all of them, and up against it
        int n = 100_000;
        StringBuilder d = new StringBuilder();
        int[] x = new int[n];
        for (int i = 0; i < n - 4; i++) {
            d.append("URDR".charAt(i % 4));
            x[i] = i % 2 == 0 ? 1_000_000 : 5;
        }
        // n - 4 is a multiple of 4: the robot stands at the right end on the line y = 0
        d.append("DLUR");
        x[n - 4] = 3;
        x[n - 3] = 2;                                               // below the last bottom line of the comb
        x[n - 2] = 1_000_000;                                       // up: that line is 3 units above
        x[n - 1] = 1;
        compare(d.toString(), x, sum(x) - 1 - 1_000_000 + 3);
        System.out.println("PASS " + cases + " cases");
    }
}
