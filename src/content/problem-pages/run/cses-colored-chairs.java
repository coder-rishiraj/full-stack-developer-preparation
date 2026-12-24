// Run-panel judge for cses-colored-chairs (see scripts/build-java-runner.mjs, "interactive").
// Input: chairs = "RBBRB". Prints whether the report is right, the reported pair, the number of questions, then the conversation.

/** Plays the CSES judge: answers "? i" lines, and accepts one "! i" line. */
class Judge {
    static final int SHOWN = 60;               // lines of the conversation that are printed
    static final int limit = 20;
    static int n;
    static String chairs;
    static String reported;
    static java.io.InputStream in;
    static java.io.PrintStream out;
    static int asked;
    private static StringBuilder log;
    private static StringBuilder pending;      // written by the program, not flushed yet
    private static java.util.ArrayDeque<Byte> answers;

    static void start(String s) {
        n = s.length();
        chairs = s;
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
        int i = number(line.substring(2).trim(), line);
        if (i < 1 || i > n) throw new IllegalStateException("\"" + line + "\" is not allowed: i must be from 1 to " + n);
        answer(line, String.valueOf(chairs.charAt(i - 1)));
    }

    static void printConversation() {
        System.out.print(log);
        if (asked > SHOWN) System.out.println("... and " + (asked - SHOWN) + " more");
    }

    /** Checks the report "! i": chairs i and i + 1 (chair n + 1 is chair 1). */
    static String verdict() {
        int i = number(reported, "! " + reported);
        if (i < 1 || i > n) return "wrong\n! " + i + ": there is no chair " + i;
        int next = i % n + 1;
        char a = chairs.charAt(i - 1);
        char b = chairs.charAt(next - 1);
        String pair = "\n! " + i + ": chair " + i + " is " + a + ", chair " + next + " is " + b;
        return (a == b ? "correct" : "wrong") + pair;
    }
}

class Harness {
    static void run(java.util.List<Object> in) throws Exception {
        String s = runner.In.toStr(runner.In.arg(in, 0, "chairs"));
        if (s.length() < 3 || s.length() >= 200_000 || s.length() % 2 == 0) {
            throw new IllegalArgumentException("the number of chairs must be odd and from 3 to 199999");
        }
        for (char c : s.toCharArray()) if (c != 'R' && c != 'B') throw new IllegalArgumentException("only R and B are allowed");
        Judge.start(s);
        Program.main(new String[0]);
        Judge.out.flush();
        if (Judge.reported == null) throw new IllegalStateException("the program ended without reporting \"! i\"");
        System.out.println(Judge.verdict());
        System.out.println("questions asked: " + Judge.asked + " (limit " + Judge.limit + ")");
        Judge.printConversation();
    }
}
