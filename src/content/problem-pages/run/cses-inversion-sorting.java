// Run-panel judge for cses-inversion-sorting (see scripts/build-java-runner.mjs, "interactive").
// Input: a = [3, 1, 2]. Prints whether the permutation was sorted, the number of operations, then the conversation.

/** Plays the CSES judge: reverses the subarray i..j for each line "i j" and answers with the number of inversions. */
class Judge {
    static final int SHOWN = 60;               // lines of the conversation that are printed
    static int limit;
    static int n;
    static int[] now;
    static int inversions;
    static boolean won;
    static java.io.InputStream in;
    static java.io.PrintStream out;
    static int asked;
    private static StringBuilder log;
    private static StringBuilder pending;      // written by the program, not flushed yet
    private static java.util.ArrayDeque<Byte> answers;

    static void start(int[] a) {
        n = a.length;
        limit = 4 * n;
        now = a.clone();
        won = false;
        inversions = inversionsInside(1, n);
        asked = 0;
        log = new StringBuilder();
        pending = new StringBuilder();
        answers = new java.util.ArrayDeque<>();
        out = new java.io.PrintStream(new java.io.OutputStream() {
            @Override
            public void write(int b) {
                pending.append((char) (b & 0xff));
            }

            @Override
            public void flush() {
                receive();
            }
        });
        in = new java.io.InputStream() {
            @Override
            public int read() {
                if (answers.isEmpty()) {
                    throw new IllegalStateException("the program waits for an answer, but the judge has no operation to answer"
                            + (pending.length() > 0 ? ": \"" + pending.toString().trim() + "\" was printed but not flushed" : ""));
                }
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
        send(String.valueOf(n));
    }

    /** Handles every complete line that has been flushed. */
    private static void receive() {
        int end;
        while ((end = pending.indexOf("\n")) >= 0) {
            String line = pending.substring(0, end).trim();
            pending.delete(0, end + 1);
            handle(line);
        }
    }

    private static void send(String line) {
        for (char c : (line + "\n").toCharArray()) answers.add((byte) c);
    }

    /** Counts a legal operation, stores it for the printed conversation and answers it. */
    private static void answer(String line, String text) {
        if (++asked > limit) throw new IllegalStateException("more than " + limit + " operations: number " + asked + " was \"" + line + "\"");
        if (asked <= SHOWN) log.append(line).append("   ").append(text).append('\n');
        send(text);
    }

    private static int number(String word, String line) {
        try {
            return Integer.parseInt(word);
        } catch (NumberFormatException e) {
            throw new IllegalStateException("the judge does not understand \"" + line + "\"");
        }
    }

    private static void handle(String line) {
        if (won) throw new IllegalStateException("the program printed \"" + line + "\" although the permutation was already reported as sorted");
        String[] w = line.split(" +");
        if (w.length != 2) throw new IllegalStateException("the judge does not understand \"" + line + "\"");
        int i = number(w[0], line);
        int j = number(w[1], line);
        if (i < 1 || j > n || i > j) throw new IllegalStateException("\"" + line + "\" is not allowed: need 1 <= i <= j <= " + n);
        // Reversing turns every pair inside the subarray around: the ordered ones become inversions.
        int length = j - i + 1;
        inversions += length * (length - 1) / 2 - 2 * inversionsInside(i, j);
        for (int x = i - 1, y = j - 1; x < y; x++, y--) {
            int t = now[x];
            now[x] = now[y];
            now[y] = t;
        }
        won = inversions == 0;
        answer(line, String.valueOf(inversions));
    }

    static void printConversation() {
        System.out.print(log);
        if (asked > SHOWN) System.out.println("... and " + (asked - SHOWN) + " more");
    }

    /** Counts the inversions among the positions i..j with a Fenwick tree over the values. */
    private static int inversionsInside(int i, int j) {
        int[] tree = new int[n + 1];
        int count = 0;
        for (int p = i; p <= j; p++) {
            int greater = p - i;
            for (int v = now[p - 1]; v > 0; v -= v & -v) greater -= tree[v];
            count += greater;
            for (int v = now[p - 1]; v <= n; v += v & -v) tree[v]++;
        }
        return count;
    }
}

class Harness {
    static void run(java.util.List<Object> in) throws Exception {
        int[] a = runner.In.toIntArray(runner.In.arg(in, 0, "a"));
        if (a.length < 1 || a.length > 1000) throw new IllegalArgumentException("need 1 <= n <= 1000");
        boolean[] seen = new boolean[a.length + 1];
        for (int v : a) {
            if (v < 1 || v > a.length || seen[v]) throw new IllegalArgumentException("a must contain each of 1.." + a.length + " exactly once");
            seen[v] = true;
        }
        Judge.start(a);
        Program.main(new String[0]);
        Judge.out.flush();
        if (!Judge.won) throw new IllegalStateException("the program ended before the judge reported 0 inversions");
        System.out.println("sorted");
        System.out.println("operations used: " + Judge.asked + " (limit 4n = " + Judge.limit + ")");
        Judge.printConversation();
    }
}
