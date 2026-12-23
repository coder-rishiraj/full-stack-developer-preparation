import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Open The Lock page (run by `npm run problems:verify`).
 * The expected answer comes from a table with one entry per code: in round t, every code that is still
 * empty and differs by one step on one wheel from a code of round t - 1 gets the number t.
 * No rung needs a smaller case: the rounds over all codes make at most a few dozen passes over
 * 10,000 codes with 8 neighbours each.
 */
class Tests {
    static int cases = 0;

    static void validate(String[] deadends, String target) {
        if (deadends.length < 1 || deadends.length > 500) throw new IllegalStateException("bad number of dead ends");
        if (!target.matches("[0-9]{4}")) throw new IllegalStateException("bad target " + target);
        for (String dead : deadends) {
            if (!dead.matches("[0-9]{4}")) throw new IllegalStateException("bad dead end " + dead);
            if (dead.equals(target)) throw new IllegalStateException("the target is a dead end");
        }
    }

    static int brute(String[] deadends, String target) {
        List<String> dead = Arrays.asList(deadends);
        int[][][][] turns = new int[10][10][10][10];
        for (int code = 0; code < 10_000; code++) {
            turns[code / 1000][code / 100 % 10][code / 10 % 10][code % 10] = dead.contains(String.format("%04d", code)) ? -2 : -1;
        }
        if (turns[0][0][0][0] == -2) return -1;
        turns[0][0][0][0] = 0;
        for (int t = 1; t <= 10_000; t++) {
            boolean any = false;
            for (int code = 0; code < 10_000; code++) {
                int a = code / 1000, b = code / 100 % 10, c = code / 10 % 10, d = code % 10;
                if (turns[a][b][c][d] != -1) continue;
                for (int s = 1; s < 10; s += 8) {
                    if (turns[(a + s) % 10][b][c][d] == t - 1 || turns[a][(b + s) % 10][c][d] == t - 1
                            || turns[a][b][(c + s) % 10][d] == t - 1 || turns[a][b][c][(d + s) % 10] == t - 1) {
                        turns[a][b][c][d] = t;
                        any = true;
                    }
                }
            }
            if (!any) break;
        }
        return turns[target.charAt(0) - '0'][target.charAt(1) - '0'][target.charAt(2) - '0'][target.charAt(3) - '0'];
    }

    static void check(String target, String... deadends) {
        validate(deadends, target);
        int want = brute(deadends, target);
        String[] given = deadends.clone();
        int got = new Solution().openLock(given, target);
        if (got != want) throw new AssertionError(String.join(",", deadends) + " -> " + target + ": expected " + want + " but got " + got);
        if (!Arrays.equals(given, deadends)) throw new AssertionError("the dead ends were changed");
        cases++;
    }

    static void check(int onPage, String target, String... deadends) {
        if (brute(deadends, target) != onPage) throw new IllegalStateException("the page is wrong about " + target);
        check(target, deadends);
    }

    static void refuse(String target, String... deadends) {
        try {
            check(target, deadends);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    public static void main(String[] args) {
        refuse("0000");
        refuse("0202", "0202");
        refuse("202", "0001");
        refuse("0202", "00a1");
        refuse("0202", new String[501]);

        // Examples, dry runs and edge cases on the page
        check(6, "0202", "0201", "0101", "0102", "1212", "2002");
        check(1, "0009", "8888");
        check(-1, "8888", "8887", "8889", "8878", "8898", "8788", "8988", "7888", "9888");
        check(3, "8001", "0001", "0009", "0010", "0090", "0100", "0900", "1000");
        check(-1, "8888", "0000");
        check(0, "0000", "8888");
        check(-1, "5555", "0001", "0009", "0010", "0090", "0100", "0900", "1000", "9000");
        check(20, "5555", "8888");
        check(1, "9000", "8888", "8888");
        check(4, "0002", "0001");

        // Random: few and many dead ends, far from the start or packed around it
        Random random = new Random(752);
        for (int t = 0; t < 150; t++) {
            int size = 1 + random.nextInt(t % 3 == 0 ? 20 : 500), wheel = t % 2 == 0 ? 10 : 4;
            String target = String.format("%04d", random.nextInt(10_000));
            List<String> dead = new ArrayList<>();
            while (dead.size() < size) {
                StringBuilder code = new StringBuilder();
                for (int i = 0; i < 4; i++) code.append((random.nextInt(wheel) + 9) % 10);
                if (!code.toString().equals(target) && (t % 10 == 0 || !code.toString().equals("0000"))) dead.add(code.toString());
                else size--;
            }
            if (dead.isEmpty()) dead.add(target.equals("1111") ? "2222" : "1111");
            Collections.shuffle(dead, random);
            check(target, dead.toArray(new String[0]));
        }
        System.out.println("PASS " + cases + " cases");
    }
}
