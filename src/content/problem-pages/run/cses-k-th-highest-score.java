// Run-panel judge for cses-k-th-highest-score (see scripts/build-java-runner.mjs, "interactive").
// Input: k = 1, finland = [9, 4, 3], sweden = [8, 6, 1]. Prints the reported score, the number of questions, then the conversation.

/** Plays the CSES judge: answers "F i" and "S i" lines, and accepts one "! s" line. */
class Judge {
    static final int SHOWN = 60;               // lines of the conversation that are printed
    static final int limit = 100;
    static int n;
    static int[] finland;
    static int[] sweden;
    static String reported;
    static java.io.InputStream in;
    static java.io.PrintStream out;
    static int asked;
    private static StringBuilder log;
    private static StringBuilder pending;      // written by the program, not flushed yet
    private static java.util.ArrayDeque<Byte> answers;

    static void start(int[] f, int[] s, int k) {
        n = f.length;
        finland = f;
        sweden = s;
        reported = null;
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
                    throw new IllegalStateException("the program waits for an answer, but the judge has no question to answer"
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
        send(n + " " + k);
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

    /** Counts a legal question, stores it for the printed conversation and answers it. */
    private static void answer(String line, String text) {
        if (++asked > limit) throw new IllegalStateException("more than " + limit + " questions: number " + asked + " was \"" + line + "\"");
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
        if (reported != null) throw new IllegalStateException("the program printed \"" + line + "\" after its report");
        if (line.startsWith("!")) {
            reported = line.substring(1).trim();
            return;
        }
        boolean f = line.startsWith("F ");
        if (!f && !line.startsWith("S ")) throw new IllegalStateException("the judge does not understand \"" + line + "\"");
        int i = number(line.substring(2).trim(), line);
        if (i < 1 || i > n) throw new IllegalStateException("\"" + line + "\" is not allowed: i must be from 1 to " + n);
        answer(line, String.valueOf((f ? finland : sweden)[i - 1]));
    }

    static void printConversation() {
        System.out.print(log);
        if (asked > SHOWN) System.out.println("... and " + (asked - SHOWN) + " more");
    }
}

class Harness {
    static void run(java.util.List<Object> in) throws Exception {
        int k = runner.In.toInt(runner.In.arg(in, 0, "k"));
        int[] f = runner.In.toIntArray(runner.In.arg(in, 1, "finland"));
        int[] s = runner.In.toIntArray(runner.In.arg(in, 2, "sweden"));
        int n = f.length;
        if (n < 1 || n > 100_000 || s.length != n) throw new IllegalArgumentException("both lists need the same length, from 1 to 100000");
        if (k < 1 || k > 2 * n) throw new IllegalArgumentException("need 1 <= k <= 2n = " + 2 * n);
        java.util.HashSet<Integer> seen = new java.util.HashSet<>();
        for (int[] list : new int[][] {f, s}) {
            for (int i = 0; i < n; i++) {
                if (list[i] < 1 || list[i] > 1_000_000_000) throw new IllegalArgumentException("scores must be from 1 to 1000000000");
                if (i > 0 && list[i] > list[i - 1]) throw new IllegalArgumentException("list each country from the highest score down");
                if (!seen.add(list[i])) throw new IllegalArgumentException("the score " + list[i] + " appears twice");
            }
        }
        Judge.start(f, s, k);
        Program.main(new String[0]);
        Judge.out.flush();
        if (Judge.reported == null) throw new IllegalStateException("the program ended without reporting \"! s\"");
        System.out.println(Judge.reported);
        System.out.println("questions asked: " + Judge.asked + " (limit " + Judge.limit + ")");
        Judge.printConversation();
    }
}
