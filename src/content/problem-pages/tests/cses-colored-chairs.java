import java.io.InputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayDeque;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Colored Chairs page (run by `npm run problems:verify`).
 *
 * System.in and System.out are replaced by a judge that answers each flushed "? i" line, rejects
 * chairs outside 1..n, counts the questions, and accepts one "! i". Several reports can be right,
 * so the judge looks at the two chairs instead of comparing with one answer.
 *
 * Every program must stay within 20 questions, except the page's two slow approaches, recognised by
 * their method names (walkAround, checkBlocks). They get a higher limit, and the tests check the
 * largest numbers of questions that the page states.
 * The guard rejects even numbers of chairs, fewer than 3 or more than 2 * 10^5, and other letters.
 */
class Tests {
    static int cases = 0;
    static int asked;
    static int limit = 20;
    static String chairs;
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
        return chairs.length() > 40 ? "n = " + chairs.length() : chairs;
    }

    static void handle(String line) {
        if (reported != null) throw new AssertionError(name() + ": \"" + line + "\" after the report");
        if (line.startsWith("! ")) {
            reported = line.substring(2);
            return;
        }
        check(line.startsWith("? "), name() + ": bad line \"" + line + "\"");
        int i = Integer.parseInt(line.substring(2));
        check(i >= 1 && i <= chairs.length(), name() + ": illegal question \"" + line + "\"");
        answer(chairs.substring(i - 1, i));
    }

    static int play(String s) throws Exception {
        int n = s.length();
        if (n < 3 || n > 200_000 || n % 2 == 0) throw new IllegalArgumentException("n = " + n);
        for (int i = 0; i < n; i++) if (s.charAt(i) != 'R' && s.charAt(i) != 'B') throw new IllegalArgumentException("letter");
        chairs = s;
        reported = null;
        converse(String.valueOf(n));
        check(reported != null, name() + ": no report");
        int i = Integer.parseInt(reported);
        check(i >= 1 && i <= n, name() + ": reported " + i);
        check(s.charAt(i - 1) == s.charAt(i % n), name() + ": chairs " + i + " and " + (i % n + 1) + " differ");
        return asked;
    }

    /** A circle whose only equal neighbours are the chairs p and p + 1 (p = n: chairs n and 1). */
    static String onlyPair(int n, int p) {
        StringBuilder sb = new StringBuilder();
        for (int i = 1; i <= n; i++) sb.append((i % 2 == 1) == (i <= p) ? 'R' : 'B');
        return sb.toString();
    }

    static String random(int n, Random random) {
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < n; i++) sb.append(random.nextBoolean() ? 'R' : 'B');
        return sb.toString();
    }


    public static void main(String[] args) throws Exception {
        rejects(() -> play("RB"));
        rejects(() -> play("RBRB"));
        rejects(() -> play("R"));
        rejects(() -> play("RBG"));
        rejects(() -> play(onlyPair(200_001, 1)));

        boolean slow = has("walkAround") || has("checkBlocks");
        if (has("walkAround")) limit = 199_999;
        if (has("checkBlocks")) limit = 894;
        Random random = new Random(3273);
        play("RBBRB");
        play("RBRBRBBRB");
        play("RBR");
        play("RRR");
        play("BBBBB");
        play("BRRBRBRBR");
        play("BBBBBBBBBRRBRBRRBRRBBRBRBBRRBRBRBRBBRRBRRBRRRRRRBBRBBRBBBBRRBRRBBBRRRBRBBBBRBRBBBRRRBBBBRRBRRRRBRRB");  // official
        for (int n = 3; n <= 13; n += 2) {
            for (int mask = 0; mask < 1 << n; mask++) {
                StringBuilder sb = new StringBuilder();
                for (int i = 0; i < n; i++) sb.append((mask >> i & 1) == 1 ? 'R' : 'B');
                play(sb.toString());
            }
        }
        for (int n : new int[] {15, 17, 19, 21, 99, 129, 257, 999}) {
            int most = 0;
            for (int p = 1; p <= n; p++) most = Math.max(most, play(onlyPair(n, p)));
            int halvings = 32 - Integer.numberOfLeadingZeros(n - 1);
            if (!slow) check(most == 1 + halvings, "n = " + n + ": " + most + " questions");
        }
        int n = 199_999;
        int most = 0;
        for (int p : new int[] {1, 2, 3, 99_999, 100_000, 100_001, 199_808, 199_809, n - 2, n - 1, n}) most = Math.max(most, play(onlyPair(n, p)));
        for (int t = 0; t < (slow ? 5 : 60); t++) most = Math.max(most, play(onlyPair(n, 1 + random.nextInt(n))));
        for (int t = 0; t < 5; t++) play(random(n, random));
        for (int t = 0; t < 500; t++) play(random(3 + 2 * random.nextInt(500), random));
        if (has("walkAround")) check(most == n, "worst case: " + most);
        else if (has("checkBlocks")) check(most == 894, "worst case: " + most);
        else check(most == 19, "worst case: " + most);
        System.out.println("PASS " + cases + " cases");
    }
}
