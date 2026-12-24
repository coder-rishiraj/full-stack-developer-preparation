import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Hidden Permutation page (run by `npm run problems:verify`).
 *
 * System.in and System.out are replaced by a judge that answers each flushed "? i j" line, rejects
 * positions outside 1..n, counts the questions, and accepts one "! a1 ... an".
 *
 * Every program must stay within 10^4 questions, except the slow approach that compares all pairs
 * (recognised by its method countSmaller). It gets a limit of n(n-1)/2, and the tests check that it
 * needs exactly that many: 499,500 at n = 1000, which still runs in well under a second.
 * The guard rejects anything that is not a permutation of 1..n with 1 <= n <= 1000.
 */
class Tests {
    static int cases = 0;
    static int asked;
    static int limit = 10_000;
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
        String[] w = line.split(" ");
        check(w.length == 3 && w[0].equals("?"), name() + ": bad line \"" + line + "\"");
        int i = Integer.parseInt(w[1]);
        int j = Integer.parseInt(w[2]);
        check(i >= 1 && i <= hidden.length && j >= 1 && j <= hidden.length, name() + ": illegal question \"" + line + "\"");
        answer(hidden[i - 1] < hidden[j - 1] ? "YES" : "NO");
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


    /** The input on which every merge of merge sort needs all its questions: the values alternate. */
    static void alternate(int[] a, int from, int to, int[] values) {
        if (to - from == 1) {
            a[from] = values[0];
            return;
        }
        int mid = from + (to - from) / 2;
        int[] left = new int[mid - from];
        int[] right = new int[to - mid];
        int l = left.length;
        int r = right.length;
        for (int k = values.length - 1; k >= 0; k--) {        // from the greatest value down
            if (r > l || l == 0) right[--r] = values[k];
            else left[--l] = values[k];
        }
        alternate(a, from, mid, left);
        alternate(a, mid, to, right);
    }

    /** The sum of log2(k), rounded up, for k = 1..n: the worst case of both sorting programs. */
    static int bound(int n) {
        int sum = 0;
        for (int k = 1; k <= n; k++) sum += 32 - Integer.numberOfLeadingZeros(k - 1);
        return sum;
    }

    static int[] hard(int n) {
        int[] a = new int[n];
        alternate(a, 0, n, rising(n));
        return a;
    }

    public static void main(String[] args) throws Exception {
        rejects(() -> play());
        rejects(() -> play(1, 1));
        rejects(() -> play(0, 1));
        rejects(() -> play(2, 3));
        rejects(() -> play(new int[1001]));

        Random random = new Random(3139);
        boolean allPairs = has("countSmaller");
        if (allPairs) limit = 499_500;
        play(3, 1, 2);
        play(4, 1, 5, 2, 3);
        play(1);
        play(1, 2);
        play(2, 1);
        play(6, 2, 7, 10, 4, 3, 9, 8, 1, 5);                   // official test 2
        for (int n = 1; n <= 7; n++) all(rising(n), 0);
        for (int n : allPairs ? new int[] {8, 33, 141, 142, 300} : new int[] {8, 31, 32, 33, 100, 141, 142, 511, 512, 513, 999, 1000}) {
            for (int[] a : new int[][] {rising(n), falling(n), hard(n), shuffled(n, random)}) {
                int q = play(a);
                if (allPairs) check(q == n * (n - 1) / 2, "n = " + n + ": " + q);
                else check(q <= bound(n), "n = " + n + ": " + q + " questions, more than " + bound(n));
            }
        }
        check(bound(1000) == 8977, "the page says 8977, not " + bound(1000));
        if (has("insertByHalving")) {
            check(play(falling(1000)) == 8977, "worst case of the insertion: " + asked);
            check(play(rising(1000)) == 7987, "rising input: " + asked);
        } else if (!allPairs) {
            check(play(hard(1000)) == 8977, "worst case of the merge sort: " + asked);
            check(play(rising(1000)) == 4932, "rising input: " + asked);
            check(play(falling(1000)) == 5044, "falling input: " + asked);
        }
        for (int t = 0; t < (allPairs ? 2 : 40); t++) play(shuffled(1000, random));
        for (int t = 0; t < 300; t++) play(shuffled(1 + random.nextInt(60), random));
        System.out.println("PASS " + cases + " cases");
    }
}
