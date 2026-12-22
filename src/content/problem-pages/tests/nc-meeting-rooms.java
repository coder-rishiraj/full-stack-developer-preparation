import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Solution" on the Meeting Rooms page (run by `npm run problems:verify`).
 * LeetCode's version is premium and has no stored tests, so every answer is compared with two
 * independent brute forces: counting the meetings in each unit of time (small times) and
 * intersecting every pair (all cases). No rung is slow here: n is at most 500, so checking all
 * pairs needs at most 124,750 tests, and the timeline has at most 1,000,000 units. The input must
 * be unchanged after the call.
 */
class Tests {
    static int cases = 0;

    static void validate(int[][] intervals) {
        if (intervals.length > 500) throw new IllegalStateException("too many meetings: " + intervals.length);
        for (int[] m : intervals) {
            if (m.length != 2 || m[0] < 0 || m[0] >= m[1] || m[1] > 1_000_000) {
                throw new IllegalStateException("bad meeting: " + Arrays.toString(m));
            }
        }
    }

    static boolean byUnits(int[][] intervals) {
        int[] count = new int[2_000];
        for (int[] m : intervals) for (int t = m[0]; t < m[1]; t++) count[t]++;
        for (int c : count) if (c > 1) return false;
        return true;
    }

    static boolean byPairs(int[][] intervals) {
        for (int i = 0; i < intervals.length; i++) {
            for (int j = 0; j < i; j++) {
                int shared = Math.min(intervals[i][1], intervals[j][1]) - Math.max(intervals[i][0], intervals[j][0]);
                if (shared > 0) return false;
            }
        }
        return true;
    }

    static boolean check(int[][] intervals) {
        validate(intervals);
        boolean want = byPairs(intervals);
        int last = 0;
        for (int[] m : intervals) last = Math.max(last, m[1]);
        if (last <= 2_000 && byUnits(intervals) != want) throw new IllegalStateException("the brute forces disagree");
        int[][] before = intervals.clone();
        String text = Arrays.deepToString(intervals);
        boolean got = new Solution().canAttendMeetings(intervals);
        String shown = text.length() > 300 ? text.substring(0, 300) + "..." : text;
        if (got != want) throw new AssertionError(shown + ": expected " + want + " but got " + got);
        for (int i = 0; i < before.length; i++) {
            if (before[i] != intervals[i]) throw new AssertionError("the input was reordered: " + shown);
        }
        if (!text.equals(Arrays.deepToString(intervals))) throw new AssertionError("the input was changed: " + shown);
        cases++;
        return got;
    }

    static void check(boolean expected, int[][] intervals) {
        if (check(intervals) != expected) throw new IllegalStateException("bad expected value for " + Arrays.deepToString(intervals));
    }

    static void refuse(int[][] intervals) {
        try {
            check(intervals);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted: " + Arrays.deepToString(intervals));
    }

    public static void main(String[] args) {
        refuse(new int[][] {{5, 5}});
        refuse(new int[][] {{6, 5}});
        refuse(new int[][] {{-1, 5}});
        refuse(new int[][] {{0, 1_000_001}});
        refuse(new int[501][]);

        // Examples, dry runs, edge cases and mistakes on the page
        check(false, new int[][] {{0, 30}, {5, 10}, {15, 20}});
        check(true, new int[][] {{5, 8}, {9, 15}});
        check(true, new int[][] {{0, 8}, {8, 10}});
        check(false, new int[][] {{8, 9}, {6, 8}, {12, 14}, {9, 13}});
        check(true, new int[][] {{8, 9}, {6, 8}, {13, 14}, {9, 13}});
        check(true, new int[][] {});
        check(true, new int[][] {{7, 10}});
        check(true, new int[][] {{0, 1_000_000}});
        check(true, new int[][] {{9, 15}, {5, 8}});
        check(false, new int[][] {{3, 5}, {3, 5}});
        check(false, new int[][] {{3, 9}, {3, 4}});
        check(false, new int[][] {{1, 10}, {3, 4}});
        check(false, new int[][] {{6, 9}, {12, 14}, {8, 11}});
        check(false, new int[][] {{1, 5}, {7, 9}, {4, 6}});
        check(false, new int[][] {{999_998, 1_000_000}, {999_999, 1_000_000}});
        check(true, new int[][] {{999_999, 1_000_000}, {0, 1}});

        // Largest inputs
        int[][] full = new int[500][];
        for (int i = 0; i < 500; i++) full[i] = new int[] {2000 * i, 2000 * (i + 1)};
        check(true, full);
        int[][] reversed = full.clone();
        Collections.reverse(Arrays.asList(reversed));
        check(true, reversed);
        reversed[0] = new int[] {997_999, 1_000_000};
        check(false, reversed);

        // Every set of up to 3 meetings with times 0..4
        List<int[]> all = new ArrayList<>();
        for (int s = 0; s < 5; s++) for (int e = s + 1; e < 5; e++) all.add(new int[] {s, e});
        for (int[] a : all) for (int[] b : all) {
            check(new int[][] {a.clone(), b.clone()});
            for (int[] c : all) check(new int[][] {a.clone(), b.clone(), c.clone()});
        }

        // Random calendars: free ones cut from a line, some with one meeting made longer
        Random random = new Random(229);
        int free = 0;
        for (int t = 0; t < 4_000; t++) {
            int n = random.nextInt(9), time = 0;
            List<int[]> list = new ArrayList<>();
            for (int i = 0; i < n; i++) {
                int start = time + random.nextInt(3), end = start + 1 + random.nextInt(4);
                list.add(new int[] {start, end});
                time = end;
            }
            if (n > 0 && t % 2 == 0) list.get(random.nextInt(n))[1] += 1 + random.nextInt(2);
            Collections.shuffle(list, random);
            if (check(list.toArray(new int[0][]))) free++;
        }
        if (free < 1_000 || free > 3_500) throw new IllegalStateException("random cases are one-sided: " + free);
        for (int t = 0; t < 20; t++) {
            int[][] big = new int[500][];
            for (int i = 0; i < 500; i++) {
                int start = 2000 * i + random.nextInt(900);
                big[i] = new int[] {start, Math.min(1_000_000, start + 1 + random.nextInt(t % 2 == 0 ? 1_100 : 1_300))};
            }
            Collections.shuffle(Arrays.asList(big), random);
            check(big);
        }
        System.out.println("PASS " + cases + " cases");
    }
}
