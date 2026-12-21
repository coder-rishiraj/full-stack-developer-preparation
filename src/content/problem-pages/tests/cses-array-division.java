import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Random;

/**
 * Tests for every "public class Main" on the Array Division page (run by `npm run problems:verify`).
 *
 * Small inputs are compared with an independent brute force over all sets of cuts (bit masks).
 * Large inputs either have an answer known in closed form or are compared with a separate search
 * written with prefix sums and Arrays.binarySearch.
 *
 * Four rungs are too slow for the largest inputs. Each is recognised by its method name and skips
 * a case when its cost would be too high: `tryAllCuts` when n > 14, `dpAllStarts` when
 * k * n * n > 2 * 10^8, `dpMovingStart` when k * n > 5 * 10^7, and `scanLimits` when
 * n * (answer - max + 1) > 5 * 10^7.
 */
class Tests {
    static int cases = 0;
    static final boolean CUTS = declares("tryAllCuts");
    static final boolean DP = declares("dpAllStarts");
    static final boolean MOVING = declares("dpMovingStart");
    static final boolean SCAN = declares("scanLimits");

    public static void main(String[] args) throws Exception {
        // The examples and the dry runs of the page.
        check("5 3\n2 4 7 3 5\n", 8);
        check("4 2\n1 1 1 9\n", 9);

        // Official CSES tests stored with the site (public/tests/cses/cses-array-division.json).
        check("100 1\n879 179 364 181 12 134 508 539 847 641 281 39 316 363 975 900 649 721 53 492 "
            + "567 570 669 119 605 907 129 77 512 102 900 960 961 698 181 858 842 271 319 20 442 "
            + "405 914 679 375 114 581 630 599 948 65 646 432 100 332 419 147 833 206 87 966 731 "
            + "530 44 24 801 820 552 533 508 114 990 86 770 194 81 323 395 991 83 257 723 639 456 "
            + "769 206 562 721 916 474 395 78 681 582 149 936 392 664 838 265\n", 48533L);
        check("100 2\n302 503 384 774 675 522 588 143 981 105 5 670 710 75 467 733 361 835 463 695 "
            + "329 665 230 957 403 81 524 497 740 13 921 395 264 790 984 225 315 47 618 868 437 537 "
            + "342 29 914 401 210 992 438 144 724 676 238 222 234 720 494 516 672 166 41 171 265 "
            + "428 180 358 199 293 691 677 72 436 173 62 817 36 61 172 204 756 899 437 922 216 417 "
            + "560 466 62 588 125 509 677 11 971 310 403 344 816 59 316\n", 22116L);
        check("100 4\n549 68 76 896 358 942 723 480 940 797 504 655 616 920 584 288 396 237 85 100 "
            + "705 938 969 489 472 907 948 577 465 783 136 346 260 475 357 931 101 785 166 80 133 "
            + "982 976 804 301 588 40 812 510 334 56 46 263 670 173 732 474 57 210 117 44 322 255 "
            + "363 145 888 977 839 997 895 954 883 451 331 721 829 37 502 84 149 718 757 197 406 "
            + "616 795 321 294 433 284 842 480 245 142 427 336 767 650 691 917\n", 12826L);
        check("100 10\n845 8 527 1000 149 495 545 382 899 832 212 248 338 307 547 190 406 993 316 "
            + "628 124 331 348 687 683 758 41 915 852 572 152 281 91 443 99 3 678 444 496 192 364 "
            + "575 498 571 271 3 761 889 811 972 793 636 359 364 960 922 269 299 96 96 167 499 451 "
            + "412 274 143 893 154 738 371 767 748 199 92 696 258 229 613 158 171 21 192 856 987 "
            + "812 958 624 78 931 952 353 450 912 712 468 713 168 877 513 778\n", 5141L);
        check("100 20\n468 347 909 331 607 801 31 300 369 35 145 734 66 491 604 914 507 294 515 341 "
            + "681 654 912 766 367 868 695 862 597 94 356 720 58 949 855 929 907 111 97 73 366 357 "
            + "40 189 681 502 880 272 820 504 163 254 940 292 445 931 523 599 907 412 63 30 91 696 "
            + "247 187 978 540 417 95 179 571 961 929 107 894 255 279 998 571 779 743 497 33 323 "
            + "962 323 423 499 681 198 950 187 672 634 23 239 233 842 824\n", 2795L);
        check("100 50\n111 272 914 553 672 67 964 191 319 411 271 780 67 474 7 942 382 645 738 666 "
            + "604 598 255 376 207 961 731 798 994 320 683 344 223 183 886 582 754 899 366 146 690 "
            + "908 673 533 310 255 962 34 550 96 620 707 264 82 315 320 517 385 427 550 857 596 35 "
            + "40 518 256 126 46 167 87 711 330 767 350 257 331 322 126 722 390 565 482 1000 930 "
            + "990 406 917 507 461 34 432 415 333 588 671 199 222 546 814 823\n", 1297L);
        check("100 100\n460 464 207 712 844 329 168 357 620 398 158 30 576 443 497 506 634 863 272 "
            + "465 278 706 845 900 932 605 516 713 482 12 37 418 485 620 1000 284 929 405 180 523 "
            + "122 660 91 623 371 639 116 391 965 121 162 549 78 38 936 383 374 946 937 50 685 281 "
            + "200 959 492 615 185 457 931 339 992 161 928 972 104 112 657 754 419 529 862 104 416 "
            + "966 966 813 9 715 897 112 102 891 318 376 542 599 144 834 78 152\n", 1000L);
        check("1 1\n34\n", 34L);
        check("5 4\n1 2 3 4 5\n", 5L);
        check("4 3\n1 2 4 3\n", 4L);

        // Edge cases from section 3.
        check("1 1\n1000000000\n", 1_000_000_000L);
        check("3 1\n3 1 4\n", 8);
        check("4 4\n2 4 2 4\n", 4);
        check("2 2\n1 10\n", 10);
        check("6 3\n5 5 5 5 5 5\n", 10);

        // Random small inputs against every set of cuts.
        Random random = new Random(1085);
        for (int round = 0; round < 3000; round++) {
            int n = 1 + random.nextInt(10);
            int k = 1 + random.nextInt(n);
            long[] x = random(n, 1 + random.nextInt(round % 2 == 0 ? 5 : 100), random);
            check(input(x, k), bruteForce(x, k));
        }
        // Medium inputs against the separate search.
        for (int round = 0; round < 60; round++) {
            int n = 1 + random.nextInt(400);
            long[] x = random(n, 50, random);
            int k = 1 + random.nextInt(n);
            check(input(x, k), reference(x, k));
        }

        // The largest sizes and values.
        int max = 200_000;
        long bil = 1_000_000_000L;
        for (int k : new int[] {1, 2, 3, 447, 100_000, 199_999, max}) {
            check(input(filled(max, bil), k), bil * ((max + k - 1) / k));
            long[] x = random(max, bil, random);
            check(input(x, k), reference(x, k));
        }
        long[] ones = filled(max, 1);
        ones[max / 2] = bil;                                     // one huge element decides
        check(input(ones, max / 2), bil);
        check(input(ones, 3), bil);

        // The test inputs themselves must be valid.
        expectInvalid("2 3\n1 1\n");
        expectInvalid("2 0\n1 1\n");
        expectInvalid("2 1\n1 0\n");
        expectInvalid("2 1\n1 1000000001\n");
        expectInvalid("3 1\n1 1\n");

        System.out.println("PASS " + cases + " cases");
    }

    static void check(String input, long want) throws Exception {
        long[] v = numbers(input);
        double n = v[0], k = v[1];
        if (CUTS && n > 14) return;
        if (DP && k * n * n > 2e8) return;
        if (MOVING && k * n > 5e7) return;
        if (SCAN) {
            long largest = 0;
            for (int i = 2; i < v.length; i++) largest = Math.max(largest, v[i]);
            if (n * (want - largest + 1) > 5e7) return;
        }
        expect(input, want);
    }

    /** Tries every set of exactly k - 1 cuts, one bit per gap. */
    static long bruteForce(long[] x, int k) {
        int n = x.length;
        long best = Long.MAX_VALUE;
        for (int cuts = 0; cuts < 1 << (n - 1); cuts++) {
            if (Integer.bitCount(cuts) != k - 1) continue;
            long largest = 0, sum = 0;
            for (int i = 0; i < n; i++) {
                sum += x[i];
                largest = Math.max(largest, sum);
                if ((cuts >> i & 1) == 1) sum = 0;
            }
            best = Math.min(best, largest);
        }
        return best;
    }

    /** A separate implementation: bit-by-bit search, with library binary search for each piece. */
    static long reference(long[] x, int k) {
        int n = x.length;
        long[] prefix = new long[n + 1];
        for (int i = 0; i < n; i++) prefix[i + 1] = prefix[i] + x[i];
        long tooSmall = 0;                                       // k pieces cannot stay within this limit
        for (long bit = 1L << 48; bit > 0; bit >>= 1) {
            if (!coverable(prefix, k, tooSmall + bit)) tooSmall += bit;
        }
        return tooSmall + 1;
    }

    static boolean coverable(long[] prefix, int k, long limit) {
        int at = 0, n = prefix.length - 1;
        for (int piece = 0; piece < k && at < n; piece++) {
            int found = Arrays.binarySearch(prefix, prefix[at] + limit);
            int end = found >= 0 ? found : -found - 2;
            if (end == at) return false;
            at = end;
        }
        return at == n;
    }

    static void requireValid(String input) {
        long[] v = numbers(input);
        require(v.length >= 2 && v[0] >= 1 && v[0] <= 200_000 && v.length == 2 + v[0], "bad n");
        require(v[1] >= 1 && v[1] <= v[0], "bad k");
        for (int i = 2; i < v.length; i++) require(v[i] >= 1 && v[i] <= 1_000_000_000, "bad x");
    }

    static String input(long[] values, long second) {
        StringBuilder sb = new StringBuilder();
        sb.append(values.length).append(' ').append(second).append('\n');
        for (int i = 0; i < values.length; i++) sb.append(i == 0 ? "" : " ").append(values[i]);
        return sb.append('\n').toString();
    }

    static long[] filled(int n, long value) {
        long[] a = new long[n];
        Arrays.fill(a, value);
        return a;
    }

    static long[] random(int n, long range, Random random) {
        long[] a = new long[n];
        for (int i = 0; i < n; i++) a[i] = 1 + (long) (random.nextDouble() * range);
        return a;
    }

    static boolean declares(String name) {
        for (Method m : Main.class.getDeclaredMethods()) {
            if (m.getName().equals(name)) return true;
        }
        return false;
    }

    static void expect(String input, long want) throws Exception {
        requireValid(input);
        String got = run(input).trim();
        if (!got.equals(Long.toString(want))) {
            String shown = input.length() > 200 ? input.substring(0, 200) + "..." : input;
            throw new AssertionError("input:\n" + shown + "\nexpected " + want + ", got " + got);
        }
        cases++;
    }

    static void expectInvalid(String input) {
        try {
            requireValid(input);
        } catch (IllegalArgumentException e) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid test input: " + input);
    }

    static void require(boolean ok, String message) {
        if (!ok) throw new IllegalArgumentException(message);
    }

    static long[] numbers(String input) {
        String[] t = input.trim().split("\\s+");
        long[] v = new long[t.length];
        for (int i = 0; i < t.length; i++) v[i] = Long.parseLong(t[i]);
        return v;
    }

    static String run(String input) throws Exception {
        InputStream oldIn = System.in;
        PrintStream oldOut = System.out;
        ByteArrayOutputStream buf = new ByteArrayOutputStream();
        try {
            System.setIn(new ByteArrayInputStream(input.getBytes(StandardCharsets.US_ASCII)));
            System.setOut(new PrintStream(buf, true, "US-ASCII"));
            Main.main(new String[0]);
        } finally {
            System.setIn(oldIn);
            System.setOut(oldOut);
        }
        return buf.toString("US-ASCII");
    }
}
