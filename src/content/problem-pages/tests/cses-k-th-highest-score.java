import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "public class Main" on the K-th Highest Score page (run by `npm run problems:verify`).
 *
 * System.in and System.out are replaced by a judge that answers each flushed "F i" or "S i" line,
 * rejects places outside 1..n, counts the questions, and accepts one "! s". The expected score comes
 * from sorting all 2n scores.
 *
 * Every program must stay within 100 questions, except the page's two slow approaches, recognised by
 * their method names (mergeFromTheTop, searchByRank). They get a higher limit: 2n questions for the
 * merge, and 612 for the search by rank.
 * The guard rejects lists of different lengths, k outside 1..2n, unsorted lists and equal scores.
 */
class Tests {
    static int cases = 0;
    static int asked;
    static int limit = 100;
    static int[] finland;
    static int[] sweden;
    static int place;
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
        return "k = " + place + ", " + (finland.length > 12 ? "n = " + finland.length : Arrays.toString(finland) + " " + Arrays.toString(sweden));
    }

    static void handle(String line) {
        if (reported != null) throw new AssertionError(name() + ": \"" + line + "\" after the report");
        if (line.startsWith("! ")) {
            reported = line.substring(2);
            return;
        }
        check(line.startsWith("F ") || line.startsWith("S "), name() + ": bad line \"" + line + "\"");
        int i = Integer.parseInt(line.substring(2));
        check(i >= 1 && i <= finland.length, name() + ": illegal question \"" + line + "\"");
        answer(String.valueOf((line.charAt(0) == 'F' ? finland : sweden)[i - 1]));
    }

    static void validate(int[] f, int[] s) {
        if (f.length != s.length || f.length < 1 || f.length > 100_000) throw new IllegalArgumentException("lengths");
        Set<Integer> seen = new HashSet<>();
        for (int[] list : new int[][] {f, s}) {
            for (int i = 0; i < list.length; i++) {
                if (list[i] < 1 || list[i] > 1_000_000_000) throw new IllegalArgumentException("score " + list[i]);
                if (i > 0 && list[i] > list[i - 1]) throw new IllegalArgumentException("not sorted");
                if (!seen.add(list[i])) throw new IllegalArgumentException("equal scores");
            }
        }
    }

    /** Asks for each given k (all of 1..2n if none is given) and returns the most questions used. */
    static int play(int[] f, int[] s, int... ks) throws Exception {
        validate(f, s);
        int n = f.length;
        int[] all = new int[2 * n];
        System.arraycopy(f, 0, all, 0, n);
        System.arraycopy(s, 0, all, n, n);
        Arrays.sort(all);
        if (ks.length == 0) {
            ks = new int[2 * n];
            for (int k = 1; k <= 2 * n; k++) ks[k - 1] = k;
        }
        int most = 0;
        for (int k : ks) {
            if (k < 1 || k > 2 * n) throw new IllegalArgumentException("k = " + k);
            finland = f;
            sweden = s;
            place = k;
            reported = null;
            converse(n + " " + k);
            check(String.valueOf(all[2 * n - k]).equals(reported), name() + ": reported " + reported);
            most = Math.max(most, asked);
        }
        return most;
    }

    /** Splits 2n different scores: who[i] tells whether the i-th highest one is Finnish. */
    static int[][] deal(boolean[] who, int[] falling) {
        int n = who.length / 2;
        int[][] lists = new int[2][n];
        int f = 0;
        int s = 0;
        for (int i = 0; i < 2 * n; i++) {
            if (who[i]) lists[0][f++] = falling[i];
            else lists[1][s++] = falling[i];
        }
        return lists;
    }

    static int[] fallingScores(int count, boolean spread) {
        int[] a = new int[count];
        for (int i = 0; i < count; i++) a[i] = spread ? 1_000_000_000 - i * 5_000 : count - i;
        return a;
    }

    static boolean[] shuffled(int n, Random random) {
        boolean[] who = new boolean[2 * n];
        int left = n;
        for (int i = 0; i < 2 * n; i++) {
            who[i] = random.nextInt(2 * n - i) < left;
            if (who[i]) left--;
        }
        return who;
    }


    public static void main(String[] args) throws Exception {
        rejects(() -> play(new int[] {1}, new int[] {1}));
        rejects(() -> play(new int[] {1}, new int[] {2, 3}));
        rejects(() -> play(new int[] {1, 2}, new int[] {4, 3}));
        rejects(() -> play(new int[] {1}, new int[] {2}, 3));
        rejects(() -> play(new int[] {1}, new int[] {2}, 0));
        rejects(() -> play(new int[] {0}, new int[] {1_000_000_001}));

        boolean merge = has("mergeFromTheTop");
        if (merge) limit = 200_000;
        if (has("searchByRank")) limit = 612;
        Random random = new Random(3305);
        play(new int[] {9, 4, 3}, new int[] {8, 6, 1});
        play(new int[] {90, 70, 65, 40, 20}, new int[] {85, 80, 60, 30, 10});
        play(new int[] {5}, new int[] {7});
        play(new int[] {1_000_000_000}, new int[] {1});
        play(new int[] {29}, new int[] {48});                  // official test 1
        play(new int[] {91, 80, 68, 39, 38, 37, 31, 30, 7, 1}, new int[] {100, 95, 87, 71, 67, 41, 33, 18, 17, 11}, 10);  // official
        for (int n = 1; n <= 5; n++) {
            for (int mask = 0; mask < 1 << 2 * n; mask++) {
                if (Integer.bitCount(mask) != n) continue;
                boolean[] who = new boolean[2 * n];
                for (int i = 0; i < 2 * n; i++) who[i] = (mask >> i & 1) == 1;
                int[][] lists = deal(who, fallingScores(2 * n, false));
                play(lists[0], lists[1]);
            }
        }
        for (int t = 0; t < 40; t++) {
            int n = 1 + random.nextInt(40);
            int[][] lists = deal(shuffled(n, random), fallingScores(2 * n, true));
            play(lists[0], lists[1]);
        }
        int n = 100_000;
        int most = 0;
        for (int shape = 0; shape < 6; shape++) {
            boolean[] who = shape == 0 ? shuffled(n, random) : new boolean[2 * n];
            for (int i = 0; i < 2 * n && shape > 0; i++) {
                who[i] = shape == 1 ? i < n                    // every Finn beats every Swede
                        : shape == 2 ? i >= n                  // the other way round
                        : shape == 3 ? i % 2 == 0
                        : shape == 4 ? i % 2 == 1
                        : i >= n / 2 && i < n / 2 + n;         // Finland fills the middle
            }
            int[][] lists = deal(who, fallingScores(2 * n, true));
            most = Math.max(most, play(lists[0], lists[1], 1, 2, 3, n - 1, n, n + 1, 2 * n - 1, 2 * n));
            int[] ks = new int[merge ? 2 : 60];
            for (int i = 0; i < ks.length; i++) ks[i] = 1 + random.nextInt(2 * n);
            most = Math.max(most, play(lists[0], lists[1], ks));
        }
        if (merge) check(most == 200_000, "most questions: " + most);
        if (has("findSplit")) check(most <= 36, "most questions: " + most);
        if (has("dropHalves")) check(most <= 38, "most questions: " + most);
        System.out.println("PASS " + cases + " cases");
    }
}
