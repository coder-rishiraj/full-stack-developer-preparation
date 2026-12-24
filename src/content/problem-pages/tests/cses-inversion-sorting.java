import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Inversion Sorting page (run by `npm run problems:verify`).
 *
 * System.in and System.out are replaced by a judge that reverses the subarray i..j for each flushed
 * "i j" line, answers with the number of inversions, rejects positions outside 1..n, counts the
 * operations, and rejects every line that comes after the answer 0.
 *
 * Every program must stay within 4n operations, except the slow approach that swaps neighbours
 * (recognised by its method swapNeighbours). It is only played up to n = 100, because its worst
 * case is about 2 n^2 operations (it gets a limit of 2n^2 + 1); the page's exact counts are checked.
 * The guard rejects anything that is not a permutation of 1..n with 1 <= n <= 1000.
 */
class Tests {
    static int cases = 0;
    static int asked;
    static int limit;
    static int[] start;
    static int[] now;
    static int inversions;
    static boolean won;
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
        if (++asked > limit) throw new AssertionError(name() + ": more than " + limit + " operations");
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
        return "a = " + (start.length > 20 ? "(n = " + start.length + ")" : Arrays.toString(start));
    }

    static void handle(String line) {
        check(!won, name() + ": \"" + line + "\" after the permutation was sorted");
        String[] w = line.split(" ");
        check(w.length == 2, name() + ": bad line \"" + line + "\"");
        int i = Integer.parseInt(w[0]);
        int j = Integer.parseInt(w[1]);
        check(i >= 1 && i <= j && j <= now.length, name() + ": illegal operation \"" + line + "\"");
        int length = j - i + 1;
        inversions += length * (length - 1) / 2 - 2 * inside(i - 1, j - 1);
        for (int x = i - 1, y = j - 1; x < y; x++, y--) {
            int t = now[x]; now[x] = now[y]; now[y] = t;
        }
        won = inversions == 0;
        answer(String.valueOf(inversions));
    }

    /** The inversions among now[from..to]: pairs for short parts, a Fenwick tree for long ones. */
    static int inside(int from, int to) {
        int count = 0;
        if (to - from < 40) {
            for (int x = from; x <= to; x++) for (int y = x + 1; y <= to; y++) if (now[x] > now[y]) count++;
            return count;
        }
        int[] tree = new int[now.length + 1];
        for (int x = from; x <= to; x++) {
            count += x - from;
            for (int v = now[x]; v > 0; v -= v & -v) count -= tree[v];
            for (int v = now[x]; v < tree.length; v += v & -v) tree[v]++;
        }
        return count;
    }

    static int play(int... a) throws Exception {
        validate(a);
        start = a;
        now = a.clone();
        won = false;
        inversions = inside(0, a.length - 1);
        limit = has("swapNeighbours") ? 1 + 2 * a.length * a.length : 4 * a.length;
        converse(String.valueOf(a.length));
        check(won, name() + ": the program ended before the judge said 0");
        for (int i = 0; i < now.length; i++) check(now[i] == i + 1, name() + ": not sorted");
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


    public static void main(String[] args) throws Exception {
        rejects(() -> play());
        rejects(() -> play(1, 1));
        rejects(() -> play(0, 1));
        rejects(() -> play(2, 3));
        rejects(() -> play(new int[1001]));

        Random random = new Random(3140);
        boolean slow = has("swapNeighbours");
        play(3, 1, 2);
        play(2, 4, 1, 3);
        play(1);
        play(1, 2);
        play(2, 1);
        play(1, 3, 4, 5, 2);                                   // official test 4
        for (int n = 1; n <= 7; n++) all(rising(n), 0);
        int perN = slow ? 0 : has("measureAndUndo") || has("insertWhileMeasuring") ? 3 : 2;
        for (int n : slow ? new int[] {8, 20, 50, 100} : new int[] {8, 20, 41, 100, 500, 999, 1000}) {
            for (int[] a : new int[][] {rising(n), falling(n), shuffled(n, random), shuffled(n, random)}) {
                int used = play(a);
                if (!slow) check(used <= perN * n - (perN - 1), "n = " + n + ": " + used + " operations");
                if (a[0] == 1 && a[n - 1] == n && a[1] == 2) check(used == 1, "sorted input: " + used);
            }
        }
        if (slow) {
            check(play(falling(4)) == 9 && play(falling(100)) == 14_457, "falling input: " + asked);
        } else {
            for (int t = 0; t < 4; t++) play(shuffled(1000, random));
        }
        for (int t = 0; t < 300; t++) play(shuffled(1 + random.nextInt(slow ? 15 : 60), random));
        System.out.println("PASS " + cases + " cases");
    }
}
