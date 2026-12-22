import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;

/**
 * Tests for every "class Solution" on the Lemonade Change page (run by `npm run problems:verify`).
 * Expected answers come from the page and from an independent brute force that keeps the set of all
 * tills (fives and tens) that are possible after each customer, whatever change was given.
 * The slow rung, the recursion over both ways to pay 15 (method "canServe"), can need about 2^k
 * calls for k twenties. It gets queues of at most 400 customers and at most 20 twenties. It is
 * also as deep as the queue is long, so the queue of 10^5 customers is only for the loop.
 */
class Tests {
    static int cases = 0;

    static void validate(int[] bills) {
        if (bills.length < 1 || bills.length > 100_000) throw new IllegalStateException("bad n: " + bills.length);
        for (int b : bills) {
            if (b != 5 && b != 10 && b != 20) throw new IllegalStateException("bad bill: " + b);
        }
    }

    /** Every till that can be reached, stored as fives * 1000000 + tens. */
    static boolean allTills(int[] bills) {
        Set<Long> tills = new HashSet<>();
        tills.add(0L);
        for (int bill : bills) {
            Set<Long> next = new HashSet<>();
            for (long till : tills) {
                long fives = till / 1_000_000, tens = till % 1_000_000;
                if (bill == 5) next.add(till + 1_000_000);
                for (int givenTens = 0; bill > 5 && givenTens <= tens && 10 * givenTens <= bill - 5; givenTens++) {
                    long givenFives = (bill - 5 - 10 * givenTens) / 5;
                    if (givenFives > fives) continue;
                    long tensNow = tens - givenTens + (bill == 10 ? 1 : 0);
                    next.add((fives - givenFives) * 1_000_000 + tensNow);
                }
            }
            tills = next;
        }
        return !tills.isEmpty();
    }

    static boolean slow() {
        for (Method m : Solution.class.getDeclaredMethods()) {
            if (m.getName().equals("canServe")) return true;
        }
        return false;
    }

    static void check(boolean expected, int... bills) {
        validate(bills);
        long twenties = Arrays.stream(bills).filter(b -> b == 20).count();
        if (slow() && (bills.length > 400 || twenties > 20)) return;
        int[] before = bills.clone();
        boolean got = new Solution().lemonadeChange(bills);
        String shown = bills.length <= 40 ? Arrays.toString(bills) : bills.length + " customers";
        if (got != expected) throw new AssertionError(shown + ": expected " + expected + ", got " + got);
        if (!Arrays.equals(before, bills)) throw new AssertionError("the input was changed: " + shown);
        cases++;
    }

    static void checkBoth(boolean expected, int... bills) {
        validate(bills);
        if (allTills(bills) != expected) throw new IllegalStateException("bad expected value " + Arrays.toString(bills));
        check(expected, bills);
    }

    static void rejects(int... bills) {
        try {
            check(true, bills);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid test case was not refused");
    }

    /** Blocks of `count` equal bills, one after the other. */
    static int[] blocks(int... billAndCount) {
        int n = 0;
        for (int i = 1; i < billAndCount.length; i += 2) n += billAndCount[i];
        int[] bills = new int[n];
        int at = 0;
        for (int i = 0; i < billAndCount.length; i += 2) {
            Arrays.fill(bills, at, at + billAndCount[i + 1], billAndCount[i]);
            at += billAndCount[i + 1];
        }
        return bills;
    }

    public static void main(String[] args) {
        rejects();
        rejects(5, 15);
        rejects(5, 0);
        rejects(new int[100_001]);
        rejects(blocks(5, 100_001));

        // The examples, the dry run and the edge cases traced on the page
        checkBoth(true, 5, 5, 5, 10, 20);
        checkBoth(false, 5, 5, 10, 10, 20);
        checkBoth(true, 5, 5, 5, 5, 10, 20, 10);
        checkBoth(true, 5);
        checkBoth(false, 10);
        checkBoth(false, 20);
        checkBoth(false, 5, 20);
        checkBoth(false, 5, 10, 10);
        checkBoth(true, 5, 5, 5, 20);
        checkBoth(false, 5, 5, 20);
        checkBoth(true, 5, 5, 5);
        checkBoth(true, 5, 5, 5, 5, 10, 10, 20, 20);

        // Every queue of up to 8 customers
        for (int n = 1; n <= 8; n++) {
            int count = (int) Math.pow(3, n);
            for (int code = 0; code < count; code++) {
                int[] bills = new int[n];
                for (int i = 0, c = code; i < n; i++, c /= 3) bills[i] = 5 * (1 << c % 3);
                check(allTills(bills), bills);
            }
        }
        Random random = new Random(7);
        for (int t = 0; t < 300; t++) {
            int[] bills = new int[10 + random.nextInt(50)];
            for (int i = 0; i < bills.length; i++) {
                int r = random.nextInt(10);
                bills[i] = i < 4 || r < 5 ? 5 : r < 7 + t % 2 ? 10 : 20;
            }
            check(allTills(bills), bills);
        }

        // Large: only fives, exactly enough change to the last bill, and one five too few
        check(true, blocks(5, 100_000));
        check(true, blocks(5, 50_000, 10, 50_000));
        check(false, blocks(5, 49_999, 10, 50_001));
        check(true, blocks(5, 75_000, 20, 25_000));
        check(false, blocks(5, 74_999, 20, 25_001));
        check(true, blocks(5, 50_000, 10, 25_000, 20, 25_000));
        int[] alternating = new int[100_000];
        for (int i = 0; i < alternating.length; i++) alternating[i] = new int[] {5, 5, 10, 20}[i % 4];
        check(true, alternating);
        alternating[99_998] = 20;                    // the last block is 5, 5, 20, 20
        check(false, alternating);
        System.out.println("PASS " + cases + " cases");
    }
}
