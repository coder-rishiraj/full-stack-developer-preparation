// Run-panel judge for cses-hidden-integer (see scripts/build-java-runner.mjs, "interactive").
// Input: x = 7. Prints the reported number, the number of questions, then the conversation.

/** Plays the CSES judge: answers "? y" lines, and accepts one "! x" line. */
class Judge {
    static final int LIMIT = 30;
    static final int MAX = 1_000_000_000;
    static java.io.InputStream in;
    static java.io.PrintStream out;
    static int hidden;
    static int asked;
    static String reported;
    static StringBuilder log;
    private static StringBuilder pending;      // written by the program, not flushed yet
    private static java.util.ArrayDeque<Byte> answers;

    static void start(int x) {
        hidden = x;
        asked = 0;
        reported = null;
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

    private static void handle(String line) {
        if (reported != null) throw new IllegalStateException("the program printed \"" + line + "\" after its report");
        if (line.startsWith("! ")) {
            reported = line.substring(2).trim();
            return;
        }
        if (!line.startsWith("? ")) throw new IllegalStateException("the judge does not understand \"" + line + "\"");
        long y = Long.parseLong(line.substring(2).trim());
        if (y < 1 || y > MAX) throw new IllegalStateException("\"" + line + "\" is not allowed: y must be from 1 to 10^9");
        if (++asked > LIMIT) throw new IllegalStateException("more than " + LIMIT + " questions: number " + asked + " was \"" + line + "\"");
        String answer = y < hidden ? "YES" : "NO";
        log.append(line).append("   ").append(answer).append('\n');
        for (char c : (answer + "\n").toCharArray()) answers.add((byte) c);
    }
}

class Harness {
    static void run(java.util.List<Object> in) throws Exception {
        int x = runner.In.toInt(runner.In.arg(in, 0, "x"));
        if (x < 1 || x > Judge.MAX) throw new IllegalArgumentException("need 1 <= x <= 1000000000");
        Judge.start(x);
        Program.main(new String[0]);
        Judge.out.flush();
        if (Judge.reported == null) throw new IllegalStateException("the program ended without reporting \"! x\"");
        System.out.println(Judge.reported);
        System.out.println("questions asked: " + Judge.asked + " (limit " + Judge.LIMIT + ")");
        System.out.print(Judge.log);
    }
}
