import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Permuted Binary Strings page (run by `npm run problems:verify`).
 *
 * System.in and System.out are replaced by a judge that answers each flushed "? b1...bn" line,
 * rejects strings of a wrong length or with other characters, counts the questions, and accepts one
 * "! a1 ... an".
 *
 * Every program must stay within 10 questions, except the page's two slow approaches, recognised by
 * their method names (oneByOne, blockAndOffset). They get a higher limit, and the tests check the
 * exact numbers of questions that the page states. Both are fast enough for n = 1000.
 * The guard rejects anything that is not a permutation of 1..n with 1 <= n <= 1000.
 */
class Tests {
    static int cases = 0;
    static int asked;
    static int limit = 10;
    static int[] hidden;
    static String reported;
    static final StringBuilder pending = new StringBuilder();
    static final ArrayDeque<Byte> answers = new ArrayDeque<>();

    static final InputStream JUDGE_IN = new InputStream() {
        @Override
        public int read() {
            if (answers.isEmpty()) throw new AssertionError(name() + ": waits for an answer to nothing (flush missing?)");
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

    static void send(String line) {
        for (int i = 0; i < line.length(); i++) answers.add((byte) line.charAt(i));
        answers.add((byte) '\n');
    }

    static void answer(String text) {
        if (++asked > limit) throw new AssertionError(name() + ": more than " + limit + " questions");
        send(text);
    }

    /** Runs the program against the judge, whose hidden data is set already. */
    static void converse(String firstLine) throws Exception {
        asked = 0;
        pending.setLength(0);
        answers.clear();
        send(firstLine);
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        try {
            System.setIn(JUDGE_IN);
            System.setOut(new PrintStream(JUDGE_OUT, false, "US-ASCII"));
            Main.main(new String[0]);
            // No flush here on purpose: a line that the program did not flush is a failure.
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        if (pending.length() > 0) throw new AssertionError(name() + ": not flushed: " + pending);
        cases++;
    }

    static boolean has(String method) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(method)) return true;
        }
        return false;
    }

    static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    interface Game {
        void play() throws Exception;
    }

    /** The test runner itself must reject invalid hidden data. */
    static void rejects(Game game) throws Exception {
        try {
            game.play();
        } catch (IllegalArgumentException e) {
            return;
        }
        throw new AssertionError("an invalid test case was accepted");
    }

    static String name() {
        return "a = " + (hidden.length > 20 ? "(n = " + hidden.length + ")" : Arrays.toString(hidden));
    }

    static void handle(String line) {
        if (reported != null) throw new AssertionError(name() + ": \"" + line + "\" after the report");
        if (line.startsWith("! ")) {
            reported = line.substring(2);
            return;
        }
        check(line.startsWith("? "), name() + ": bad line \"" + line + "\"");
        String b = line.substring(2);
        check(b.length() == hidden.length, name() + ": a string of length " + b.length());
        StringBuilder text = new StringBuilder();
        for (int i = 0; i < b.length(); i++) {
            check(b.charAt(i) == '0' || b.charAt(i) == '1', name() + ": bad character in \"" + line + "\"");
            text.append(b.charAt(hidden[i] - 1));
        }
        answer(text.toString());
    }

    static int play(int... a) throws Exception {
        validate(a);
        hidden = a;
        reported = null;
        converse(String.valueOf(a.length));
        StringBuilder want = new StringBuilder();
        for (int v : a) want.append(want.length() > 0 ? " " : "").append(v);
        check(want.toString().equals(reported), name() + ": reported " + reported);
        return asked;
    }

    static void validate(int[] a) {
        if (a.length < 1 || a.length > 1000) throw new IllegalArgumentException("n = " + a.length);
        boolean[] seen = new boolean[a.length + 1];
        for (int v : a) {
            if (v < 1 || v > a.length || seen[v]) throw new IllegalArgumentException("not a permutation");
            seen[v] = true;
        }
    }

    static int[] shuffled(int n, Random random) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            int j = random.nextInt(i + 1);
            a[i] = a[j];
            a[j] = i + 1;
        }
        return a;
    }

    static int[] rising(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = i + 1;
        return a;
    }

    static int[] falling(int n) {
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = n - i;
        return a;
    }

    /** Plays every permutation of 1..n. */
    static void all(int[] a, int from) throws Exception {
        if (from == a.length) {
            play(a.clone());
            return;
        }
        for (int i = from; i < a.length; i++) {
            int t = a[from]; a[from] = a[i]; a[i] = t;
            all(a, from + 1);
            t = a[from]; a[from] = a[i]; a[i] = t;
        }
    }


    /** The number of questions the page promises for this program. */
    static int promised(int n) {
        if (has("oneByOne")) return n - 1;
        if (has("blockAndOffset")) {
            int size = 1;
            while (size * size < n) size++;
            return (n + size - 1) / size - 1 + size - 1;
        }
        return 32 - Integer.numberOfLeadingZeros(n - 1);       // log2(n), rounded up
    }

    static void expect(int[] a) throws Exception {
        int q = play(a);
        check(q == promised(a.length), "n = " + a.length + ": " + q + " questions, the page says " + promised(a.length));
    }

    public static void main(String[] args) throws Exception {
        rejects(() -> play());
        rejects(() -> play(1, 1));
        rejects(() -> play(0, 1));
        rejects(() -> play(2, 3));
        rejects(() -> play(new int[1001]));

        if (has("oneByOne")) limit = 999;
        if (has("blockAndOffset")) limit = 62;
        Random random = new Random(3228);
        expect(new int[] {1, 3, 2});
        expect(new int[] {3, 1, 5, 2, 4});
        expect(new int[] {1});
        expect(new int[] {1, 2});
        expect(new int[] {2, 1});
        expect(new int[] {2, 5, 1, 8, 3, 9, 10, 6, 7, 4});     // official test 2
        for (int n = 1; n <= 7; n++) all(rising(n), 0);
        for (int n = 1; n <= 70; n++) expect(shuffled(n, random));
        for (int n : new int[] {127, 128, 129, 255, 256, 257, 511, 512, 513, 961, 962, 999, 1000}) {
            for (int[] a : new int[][] {rising(n), falling(n), shuffled(n, random)}) expect(a);
        }
        for (int t = 0; t < 10; t++) expect(shuffled(1000, random));
        System.out.println("PASS " + cases + " cases");
    }
}
