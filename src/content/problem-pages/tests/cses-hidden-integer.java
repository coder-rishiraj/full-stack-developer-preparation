import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Hidden Integer page (run by `npm run problems:verify`).
 *
 * The problem is interactive, so System.in and System.out are replaced by a judge that answers
 * each flushed "? y" line, rejects y outside 1..10^9, counts the questions, and accepts one "! x".
 *
 * Every program must stay within 30 questions, except the page's three slow approaches, which are
 * recognised by their method names (scanUp, jumpThenScan, doubleThenHalve). Those exceed the limit
 * by design, so they get a higher one, and the tests check the exact question counts the page
 * states. The one-by-one scan is only run up to x = 3,000: its worst case is 10^9 - 1 questions.
 */
class Tests {
    static final int MAX = 1_000_000_000;
    /** The hidden numbers of the 10 official CSES tests. */
    static final int[] OFFICIAL = {8, 1, 69, 4_361_287, 123_456_789, 500_000_000, 774_378_498, 987_654_321, 998_244_353, MAX};
    static int cases = 0;
    static int limit = 30;
    static int hidden;
    static int asked;
    static String reported;
    static final StringBuilder pending = new StringBuilder();
    static final ArrayDeque<Byte> answers = new ArrayDeque<>();

    static final InputStream JUDGE_IN = new InputStream() {
        @Override
        public int read() {
            if (answers.isEmpty()) throw new AssertionError("x = " + hidden + ": waits for an answer to nothing (flush missing?)");
            return answers.poll();
        }

        @Override
        public int read(byte[] buffer, int off, int len) {
            if (len == 0) return 0;
            int n = 0;
            do {
                buffer[off + n++] = (byte) read();
            } while (n < len && !answers.isEmpty());
            return n;
        }

        @Override
        public int available() {
            return answers.size();
        }
    };

    static final OutputStream JUDGE_OUT = new OutputStream() {
        @Override
        public void write(int b) {
            pending.append((char) b);
        }

        @Override
        public void flush() {
            int end;
            while ((end = pending.indexOf("\n")) >= 0) {
                String line = pending.substring(0, end).trim();
                pending.delete(0, end + 1);
                handle(line);
            }
        }
    };

    static void handle(String line) {
        if (reported != null) throw new AssertionError("x = " + hidden + ": \"" + line + "\" after the report");
        if (line.startsWith("! ")) {
            reported = line.substring(2);
            return;
        }
        if (!line.startsWith("? ")) throw new AssertionError("x = " + hidden + ": bad line \"" + line + "\"");
        long y = Long.parseLong(line.substring(2));
        if (y < 1 || y > MAX) throw new AssertionError("x = " + hidden + ": illegal question \"" + line + "\"");
        if (++asked > limit) throw new AssertionError("x = " + hidden + ": more than " + limit + " questions");
        for (char c : (y < hidden ? "YES\n" : "NO\n").toCharArray()) answers.add((byte) c);
    }

    /** Runs the program against the hidden number x and returns how many questions it asked. */
    static int play(int x) throws Exception {
        if (x < 1 || x > MAX) throw new IllegalArgumentException("invalid test case: x = " + x);
        hidden = x;
        asked = 0;
        reported = null;
        pending.setLength(0);
        answers.clear();
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        try {
            System.setIn(JUDGE_IN);
            System.setOut(new PrintStream(JUDGE_OUT, false, "US-ASCII"));
            Main.main(new String[0]);
            // No flush here on purpose: a report that the program did not flush is a failure.
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        if (!String.valueOf(x).equals(reported)) throw new AssertionError("x = " + x + ": reported " + reported);
        cases++;
        return asked;
    }

    static void expect(int x, int questions) throws Exception {
        int got = play(x);
        if (got != questions) throw new AssertionError("x = " + x + ": " + got + " questions, the page says " + questions);
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    public static void main(String[] args) throws Exception {
        // The test runner itself must reject an invalid hidden number.
        for (int bad : new int[] {0, -1, MAX + 1}) {
            boolean rejected = false;
            try {
                play(bad);
            } catch (IllegalArgumentException e) {
                rejected = true;
            }
            if (!rejected) throw new AssertionError("invalid x accepted: " + bad);
        }

        Random random = new Random(3112);
        if (has("scanUp")) {
            limit = 3_000;
            for (int x = 1; x <= 3_000; x++) expect(x, x);
        } else if (has("jumpThenScan")) {
            limit = 63_244;
            expect(7, 8);
            expect(1, 2);
            expect(30, 31);
            expect(999_982_505, 63_244);           // the worst case
            expect(MAX, 49_115);
            for (int x : OFFICIAL) play(x);
            for (int i = 0; i < 40; i++) play(1 + random.nextInt(MAX));
            for (int x = 31_600; x <= 31_650; x++) play(x);
        } else {
            boolean overLimit = has("doubleThenHalve");
            if (overLimit) {
                limit = 59;
                expect(1, 1);
                expect(7, 6);
                expect(32_768, 30);
                expect(32_769, 32);                // the first x that breaks the limit
                expect(569_548_986, 59);
                expect(MAX, 58);
            } else {
                play(7);
                if (asked != 30) throw new AssertionError("x = 7: " + asked + " questions");
            }
            // Official CSES test values, then both ends, powers of two, and random numbers.
            for (int x : OFFICIAL) play(x);
            for (int i = 0; i < 1_000; i++) {
                play(1 + i);
                play(MAX - i);
                play(1 + random.nextInt(MAX));
            }
            for (int p = 1; p > 0 && p <= MAX; p <<= 1) {
                for (int x = Math.max(1, p - 1); x <= p + 1; x++) play(x);
            }
        }
        System.out.println("PASS " + cases + " cases");
    }
}
