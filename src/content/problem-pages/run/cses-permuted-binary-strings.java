// Run-panel judge for cses-permuted-binary-strings (see scripts/build-java-runner.mjs, "interactive").
// Input: a = [1, 3, 2]. Prints the reported permutation, the number of questions, then the conversation.

/** Plays the CSES judge: answers "? b1b2...bn" lines, and accepts one "! a1 a2 ... an" line. */
class Judge {
    static final int SHOWN = 60;               // lines of the conversation that are printed
    static final int limit = 10;
    static int n;
    static int[] hidden;
    static String reported;
    static java.io.InputStream in;
    static java.io.PrintStream out;
    static int asked;
    private static StringBuilder log;
    private static StringBuilder pending;      // written by the program, not flushed yet
    private static java.util.ArrayDeque<Byte> answers;

    static void start(int[] a) {
        n = a.length;
        hidden = a;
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
        if (!line.startsWith("? ")) throw new IllegalStateException("the judge does not understand \"" + line + "\"");
        String b = line.substring(2).trim();
        if (b.length() != n) throw new IllegalStateException("\"" + line + "\" is not allowed: the string must have " + n + " characters");
        for (char c : b.toCharArray()) {
            if (c != '0' && c != '1') throw new IllegalStateException("\"" + line + "\" is not allowed: only 0 and 1");
        }
        StringBuilder text = new StringBuilder();
        for (int v : hidden) text.append(b.charAt(v - 1));
        answer(line, text.toString());
    }

    static void printConversation() {
        System.out.print(log);
        if (asked > SHOWN) System.out.println("... and " + (asked - SHOWN) + " more");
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
        if (Judge.reported == null) throw new IllegalStateException("the program ended without reporting \"! a1 a2 ... an\"");
        System.out.println(Judge.reported);
        System.out.println("questions asked: " + Judge.asked + " (limit " + Judge.limit + ")");
        Judge.printConversation();
    }
}
