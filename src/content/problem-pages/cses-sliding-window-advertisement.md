---
problemId: cses-sliding-window-advertisement
title: Sliding Window Advertisement
source: cses
sourceUrl: https://cses.fi/problemset/task/3227
difficulty: hard
patterns: [sliding-window, monotonic-stack, segment-tree]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a12-segment-trees, a12-sparse-tables, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 60
---

## 1. Problem restatement

A fence has n boards of width 1 side by side, and board i has height x_i. You look at it through a window that shows exactly k neighbouring boards. For each position of the window, from left to right, print the area of the largest rectangle that fits on the k visible boards. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `4 1 5 3 3 2 4 1` on the second
- Output: `5 6 9 6 6 4`
- Why: the third window shows 5, 3, 3. Height 3 over all three boards gives 9. The first window shows 4, 1, 5, where the single 5 is best.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `5 4` / `2 2 1 3 3`
- Output: `4 6`
- Why: the first window shows 2, 2, 1, 3. Height 2 over two boards, or height 1 over four, gives 4. Of the two boards of height 3, only one is visible. The second window shows both of them, for an area of 6.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9.
- The output has n − k + 1 numbers.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 60 minutes and talk out loud.
2. First solve the problem without a window: the largest rectangle on the whole fence.
3. Take one rectangle of Example 1 and write down how much of it each of the six windows shows.
4. State a correct method and its number of steps for n = 200,000 and k = 100,000.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not solve each window from scratch. Take one board as the lowest one and its widest rectangle on the whole fence. How large is the visible part of it when the window starts at s? Draw this as a function of s.

> [!HINT] Hint 2: the kind of tool you need
> The visible part grows by one board per step, stays constant, and then shrinks by one board per step: three straight pieces. You have n such functions and need the largest value at every s. Which data structure stores pieces of lines and answers "largest value at s"?

> [!HINT] Hint 3: almost the whole plan
> Find each board's span with a stack: the boards between its nearest lower neighbours, first to last. The area seen from s is height · overlap of the span with s … s + k − 1. The bends are at first and last − k + 1. Put the three pieces of every board into a Li Chao tree (a segment tree that keeps one line per node) and ask it for every s.

**Check yourself before revealing the walkthrough**

- [ ] My program prints the expected lines for both examples
- [ ] For k = n it prints one number, the answer for the whole fence
- [ ] For k = 1 it prints the heights themselves
- [ ] I can say how it treats a wide rectangle that sticks out of the window on both sides

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me say it back. I slide a window of k boards along the fence. In each position, only the visible boards count, and I want the largest rectangle on them.

**Interviewer:** Yes. One number per position, from left to right.

**Me:** A rectangle that is wider than the window: is it cut off at the border, or is it not allowed?

**Interviewer:** The advertisement must lie on the visible boards.

**Me:** So of a wide rectangle I may use the visible part, because a part of a rectangle is again a rectangle. That will matter. Do the window positions wrap around at the end?

**Interviewer:** No. There are n − k + 1 positions.

**Me:** By hand, windows of 3 on 4 1 5 3 3 2 4 1. Window 4 1 5: the 5 alone gives 5. Window 1 5 3: height 3 over two boards gives 6. Window 5 3 3: 9. Window 3 3 2: 6, either way. Window 3 2 4: height 2 over three boards gives 6. Window 2 4 1: 4. That's 5 6 9 6 6 4.

**Interviewer:** Right. Do you know the problem without the window?

**Me:** Yes, the largest rectangle in a histogram, O(n) with a stack. If I ran that per window, it would be about n · k steps, up to 10^10. So I need to share work between windows. Areas reach 2 · 10^14: `long`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | The number of windows times their length, (n − k + 1) · k, reaches about 10^10. I can't visit every board of every window. |
| 1 ≤ x_i ≤ 10^9 | Areas up to 2 · 10^14, and line equations with values of the same size: `long`. |
| n − k + 1 answers | The answer for a window depends on its start only, so I look for functions of the start. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. n log² n is about 6.5 · 10^7. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only visible boards count | A rectangle contributes its visible part, height · visible width. |
| No wrap-around | Window starts are 0 to n − k. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All input is known before the first answer is printed | It lets me work offline: collect all rectangles first, then answer all windows. |

### Edge cases I will keep in mind

- One board, one window: `1 1` / `1000000000`.
- k = 1: `4 1` / `3 1 4 1` gives the heights back.
- k = n: `4 4` / `3 1 4 1` gives one number, 4.
- All equal: `5 3` / `2 2 2 2 2` gives `6 6 6`. Every rectangle is wider than the window.
- Rising: `5 2` / `1 2 3 4 5` gives `2 4 6 8`.
- Large areas: three boards of 10^9 with k = 3 give 3000000000.

## 4. Think out loud: from first idea to best solution

The ladder: every run in every window; the histogram stack in every window; one span per board with its three line pieces in one tree; and three separate sweeps that save a logarithm.

### Approach 1: Every run in every window (too slow)

This rung takes about n · k² / 2 steps. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "For each window I try every run of visible boards and keep the lowest board while I extend it."

#### Intuition

A rectangle covers a run of boards and is at most as high as the lowest one. So a window has k(k + 1) / 2 candidates.

#### Algorithm

1. For each start s, for each left end in the window, extend the right end up to s + k − 1.
2. Update the minimum height and compare minimum · width with the best of this window.

#### Why it is correct

It is correct by inspection: all runs of all windows are tried, and each run gets its largest possible height.

#### Dry run

Example 1, all runs of each window.

| Window | Boards | Areas by left end | Best |
|---|---|---|---|
| 1 | 4 1 5 | 4, 2, 3; 1, 2; 5 | 5 |
| 2 | 1 5 3 | 1, 2, 3; 5, 6; 3 | 6 |
| 3 | 5 3 3 | 5, 6, 9; 3, 6; 3 | 9 |
| 4 | 3 3 2 | 3, 6, 6; 3, 4; 2 | 6 |
| 5 | 3 2 4 | 3, 4, 6; 2, 4; 4 | 6 |
| 6 | 2 4 1 | 2, 4, 3; 4, 2; 1 | 4 |

#### Java code

```java title="Approach 1: every run in every window (far too slow)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        long[] best = allRunsPerWindow(x, k);
        StringBuilder out = new StringBuilder();
        for (long area : best) out.append(area).append(' ');
        System.out.println(out);
    }

    /** Tries every run of boards inside every window. */
    static long[] allRunsPerWindow(int[] x, int k) {
        long[] best = new long[x.length - k + 1];
        for (int s = 0; s < best.length; s++) {                  // the window is s .. s + k - 1
            for (int left = s; left < s + k; left++) {
                long lowest = Long.MAX_VALUE;
                for (int right = left; right < s + k; right++) {
                    lowest = Math.min(lowest, x[right]);
                    best[s] = Math.max(best[s], lowest * (right - left + 1));
                }
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n · k²) in the worst case**, n being the number of boards and k the window length: n − k + 1 windows with k(k + 1) / 2 runs each. With n = 2 · 10^5 and k = 10^5 that is about 5 · 10^14 steps.

#### Space complexity

**O(1) auxiliary space** beside the answers.

#### The bridge to the next approach

> "One window is the plain largest-rectangle problem, and that one has a linear solution with a stack. Let me at least use it."

### Approach 2: The histogram stack in every window (too slow)

This rung takes about (n − k + 1) · k steps, up to 10^10. It is too slow for windows of middle size.

#### What I say out loud

> "For each window I run the one-pass stack: a board that isn't higher than the top closes the top, and the two walls give the width. The borders of the window act as walls."

#### Intuition

Within a window, each board is the lowest of one candidate rectangle, which reaches to the nearest lower board or to the border of the window. The stack of rising heights finds these walls. The derivation is on the page [[cses-advertisement|Advertisement]].

#### Algorithm

1. For each window start s: begin with an empty stack.
2. Go through the boards s to s + k − 1, and then a board of height 0.
3. While the top is at least as high as the current board: pop it, and compute its area between the current board and the new top (or the window border s − 1).

#### Why it is correct

For a fixed window this is the histogram algorithm on k boards, so it finds the largest rectangle of the window. Nothing is carried from one window to the next.

#### Dry run

Example 1. Each entry is a closed board: height · width = area.

| Window | Closed boards, in order | Best |
|---|---|---|
| 1: 4 1 5 | 4·1 = 4, 5·1 = 5, 1·3 = 3 | 5 |
| 2: 1 5 3 | 5·1 = 5, 3·2 = 6, 1·3 = 3 | 6 |
| 3: 5 3 3 | 5·1 = 5, 3·2 = 6, 3·3 = 9 | 9 |
| 4: 3 3 2 | 3·1 = 3, 3·2 = 6, 2·3 = 6 | 6 |
| 5: 3 2 4 | 3·1 = 3, 4·1 = 4, 2·3 = 6 | 6 |
| 6: 2 4 1 | 4·1 = 4, 2·2 = 4, 1·3 = 3 | 4 |

#### Java code

```java title="Approach 2: the stack once per window (too slow for middle-sized windows)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        long[] best = stackPerWindow(x, k);
        StringBuilder out = new StringBuilder();
        for (long area : best) out.append(area).append(' ');
        System.out.println(out);
    }

    /** Solves the plain Advertisement problem again for every window. */
    static long[] stackPerWindow(int[] x, int k) {
        long[] best = new long[x.length - k + 1];
        int[] stack = new int[k + 1];
        for (int s = 0; s < best.length; s++) {
            int end = s + k;
            int size = 0;
            for (int i = s; i <= end; i++) {
                int height = i == end ? 0 : x[i];                // height 0 closes everything
                while (size > 0 && x[stack[size - 1]] >= height) {
                    long closed = x[stack[--size]];
                    int left = size == 0 ? s - 1 : stack[size - 1];
                    best[s] = Math.max(best[s], closed * (i - left - 1));
                }
                stack[size++] = i;
            }
        }
        return best;
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O((n − k + 1) · k) in every case.** It is largest for k near n / 2: 10^5 windows of 10^5 boards, 10^10 pushes. With n = 20,000 and k = 10,000, which is 10^8 pushes, the program took 0.45 s (whole program, JDK 26, one Apple M2 Pro laptop). Scaled by 100, the largest case would take about 45 s. That is an extrapolation, not a measurement.

#### Space complexity

**O(k) auxiliary space** for the stack.

#### The bridge to the next approach

> "Neighbouring windows share k − 1 boards, so most of this work is repeated. My first thought is to update the stack when the window moves. Adding a board on the right is easy. But removing the leftmost board changes the left wall of every rectangle that touched the border. That can be many."

> "So let me turn it around. Forget the windows for a moment. On the whole fence each board has one widest rectangle, and the stack gives me all n of them in linear time. A window shows a part of that rectangle. How large is the part when the window starts at s? If I have that as a formula in s, then each answer is the maximum of n formulas."

### Approach 3: One span per board, three line pieces, one Li Chao tree (recommended)

#### What I say out loud

> "Each board gets its span: from the first to the last board I can reach without meeting a lower one. In the window that starts at s, this board offers its height times the overlap of its span with the window. As s moves right, the overlap grows by one per step, then stays constant, then shrinks by one per step. So it's three straight pieces. I put the pieces of all boards into one structure that returns the largest value at a given s, a Li Chao tree, and ask it once per window."

#### Intuition

Board 6 of Example 1 has height 2 and the span 3 to 7. With k = 3:

```text
boards        1  2  3  4  5  6  7  8
span                [===========]
window 1     [-------]                overlap 1   area 2      growing
window 2        [-------]             overlap 2   area 4      growing
window 3           [-------]          overlap 3   area 6      constant
window 4              [-------]       overlap 3   area 6      constant
window 5                 [-------]    overlap 3   area 6      constant
window 6                    [-------] overlap 2   area 4      shrinking
```

**The formulas.** Count boards and starts from 0, as the code does. The window is s … s + k − 1 and the span is `first` … `last`. The overlap ends at the smaller of `last` and s + k − 1, and it begins at the larger of `first` and s. The bends are where these choices switch: at s = `first` and at s = `last` − k + 1. Call the smaller of the two a and the larger one b.

| Range of s | Overlap | Area as a line in s |
|---|---|---|
| first − k + 1 to a | s + k − first | h · s + h · (k − first) |
| a to b | min(k, last − first + 1) | constant |
| b to last | last + 1 − s | −h · s + h · (last + 1) |

If the span is longer than the window, the constant part is the window inside the span, with overlap k. If it is shorter, the constant part is the span inside the window, with the full span as the overlap.

**The tree.** We need "the largest value at s" over many pieces of lines. A [[a12-segment-trees|segment tree]] over the starts cuts each piece into O(log n) nodes. Each node keeps only one line, using this fact: two lines cross at most once. Compare them in the middle of the node's range. The better one stays. The other one can still win on only one side of the middle, so it moves down into that half. A segment tree used this way is called a **Li Chao tree**. To ask for s, look at the lines on the path from the leaf s to the root and take the largest value.

#### Algorithm

1. With a stack from left to right, find `first[i]`: one after the nearest lower board on the left. From right to left, find `last[i]`: one before the nearest lower board on the right.
2. For each board, add its three pieces to the tree. Cut off the parts outside the starts that exist.
3. For each s from 0 to n − k, ask the tree for the largest value.

#### Why it is correct

- **Every offered area is possible.** The overlap of a span with the window is a run of visible boards, all at least h high.
- **The best area is offered.** Take the best rectangle of a window. It covers a run of visible boards. Let i be a lowest board of that run. All boards of the run are at least x_i high, so the run lies inside the span of i, and also in the window. So the overlap of board i is at least as wide, and its area at least as large.
- **The pieces are exact.** On each range, the table above gives the overlap itself. At the bends two pieces have the same value, so it does no harm that both contain the bend.
- **The tree loses nothing.** When a line leaves a node, the line that stays is at least as good at the middle and on one whole side. The leaving line continues into the half where it may still win. If it wins at neither end, it wins nowhere in the range, because the difference of two lines has its largest value at an end.

**The 30-second version to say to the interviewer:**

> "On the whole fence each board is the lowest of one widest span, and a stack finds all spans in linear time. A window sees height times overlap. That's exact: the overlap is always a legal rectangle, and the best rectangle of a window is inside the span of its lowest board. As a function of the window start, the overlap rises, stays flat and falls, so it's three line pieces. A Li Chao tree stores the pieces of all boards, and one query per window gives the maximum. That's O(n log² n) in the worst case."

#### Dry run

Example 1 with k = 3. First the spans and what each board offers to the six windows:

| Board | Height | Span | Windows 1 to 6 |
|---|---|---|---|
| 1 | 4 | 1 to 1 | 4 0 0 0 0 0 |
| 2 | 1 | 1 to 8 | 3 3 3 3 3 3 |
| 3 | 5 | 3 to 3 | 5 5 5 0 0 0 |
| 4 | 3 | 3 to 5 | 3 6 9 6 3 0 |
| 5 | 3 | 3 to 5 | 3 6 9 6 3 0 |
| 6 | 2 | 3 to 7 | 2 4 6 6 6 4 |
| 7 | 4 | 7 to 7 | 0 0 0 0 4 4 |
| 8 | 1 | 1 to 8 | 3 3 3 3 3 3 |
| **largest** | | | **5 6 9 6 6 4** |

The tree does not store this table; it stores the lines. The pieces of board 6, with s counted from 0 (`first` = 2, `last` = 6, a = 2, b = 4):

| Piece | Starts s | Line | Values |
|---|---|---|---|
| growing | 0 to 2 | 2s + 2 | 2, 4, 6 |
| constant | 2 to 4 | 6 | 6, 6, 6 |
| shrinking | 4 to 6 (start 6 does not exist) | −2s + 14 | 6, 4 |

One question to the finished tree: window 4, so s = 3. The tree covers the starts 0 to 7.

| Node covers | Line stored there | Value at s = 3 |
|---|---|---|
| 3 | none (0) | 0 |
| 2 to 3 | −3s + 15 (boards 4 and 5, shrinking) | 6 |
| 0 to 3 | 3 (boards 2 and 8) | 3 |
| 0 to 7 | none (0) | 0 |

The largest is 6, as expected.

#### Java code

```java title="Approach 3: line pieces in one Li Chao tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        long[] best = piecesInOneTree(x, k);
        StringBuilder out = new StringBuilder();
        for (long area : best) out.append(area).append(' ');
        System.out.println(out);
    }

    static long[] piecesInOneTree(int[] x, int k) {
        int n = x.length;
        int starts = n - k + 1;                                  // windows start at 0 .. starts - 1
        int[] first = new int[n];
        int[] last = new int[n];
        findSpans(x, first, last);
        LineTree tree = new LineTree(starts);
        for (int i = 0; i < n; i++) {
            long h = x[i];
            int a = Math.min(first[i], last[i] - k + 1);         // the overlap grows up to s = a,
            int b = Math.max(first[i], last[i] - k + 1);         // stays constant up to s = b, then shrinks
            tree.add(first[i] - k + 1, a, h, h * (k - first[i]));
            tree.add(a, b, 0, h * Math.min(k, last[i] - first[i] + 1));
            tree.add(b, last[i], -h, h * (last[i] + 1));
        }
        long[] best = new long[starts];
        for (int s = 0; s < starts; s++) best[s] = tree.max(s);
        return best;
    }

    /** first[i] .. last[i]: the widest run around board i with no board lower than x[i]. */
    static void findSpans(int[] x, int[] first, int[] last) {
        int n = x.length;
        int[] stack = new int[n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            first[i] = size == 0 ? 0 : stack[size - 1] + 1;
            stack[size++] = i;
        }
        size = 0;
        for (int i = n - 1; i >= 0; i--) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            last[i] = size == 0 ? n - 1 : stack[size - 1] - 1;
            stack[size++] = i;
        }
    }

    /** Li Chao tree: stores pieces of lines, answers the largest value at one s. */
    static class LineTree {
        final int size;
        final long[] slope;
        final long[] base;

        LineTree(int points) {
            int p = 1;
            while (p < points) p *= 2;
            size = p;
            slope = new long[2 * size];
            base = new long[2 * size];                           // the line 0 everywhere: areas are positive
        }

        /** Adds slope * s + base for s = from .. to. */
        void add(int from, int to, long newSlope, long newBase) {
            from = Math.max(from, 0);
            to = Math.min(to, size - 1);
            if (from <= to) add(1, 0, size - 1, from, to, newSlope, newBase);
        }

        private void add(int node, int lo, int hi, int from, int to, long newSlope, long newBase) {
            if (to < lo || hi < from) return;
            if (from <= lo && hi <= to) {
                insert(node, lo, hi, newSlope, newBase);
                return;
            }
            int mid = (lo + hi) >>> 1;
            add(2 * node, lo, mid, from, to, newSlope, newBase);
            add(2 * node + 1, mid + 1, hi, from, to, newSlope, newBase);
        }

        /** The better line at the middle stays; the other one can only win on one side. */
        private void insert(int node, int lo, int hi, long a, long b) {
            while (true) {
                int mid = (lo + hi) >>> 1;
                if (a * mid + b > slope[node] * mid + base[node]) {
                    long t = slope[node]; slope[node] = a; a = t;
                    t = base[node]; base[node] = b; b = t;
                }
                if (lo == hi) return;
                if (a * lo + b > slope[node] * lo + base[node]) {
                    node = 2 * node;
                    hi = mid;
                } else if (a * hi + b > slope[node] * hi + base[node]) {
                    node = 2 * node + 1;
                    lo = mid + 1;
                } else {
                    return;
                }
            }
        }

        long max(int s) {
            long best = 0;
            for (int node = size + s; node >= 1; node /= 2) {
                best = Math.max(best, slope[node] * s + base[node]);
            }
            return best;
        }
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n log² n) in the worst case.** The stacks take O(n), since each board is pushed and popped at most once. There are at most 3n pieces. Each is cut into O(log n) nodes, and in each node a line moves down at most O(log n) levels. The queries cost O(log n) each. For n = 2 · 10^5 the logarithm is about 18, so the bound looks like 3 · 2 · 10^5 · 18² ≈ 2 · 10^8. In practice lines are dropped early: on the seven large inputs I tried, I counted between 0.2 and 10.2 million line comparisons in total. The whole program took 0.08 to 0.16 s on them.

#### Space complexity

**O(n) auxiliary space**: the spans, the stack, and a tree with one line per node, at most about 5.3 · 10^5 nodes.

#### The bridge to the next approach

> "One logarithm comes from cutting pieces into tree nodes. Do I need the cutting? Look at the growing piece. Left of its range the formula gives zero or less, so it can't do harm there. Only the right end matters, because beyond it the line promises too much. If I process the starts from right to left and insert a line when I reach its right end, then it's valid from then on. No cutting: whole lines only. The shrinking piece is the mirror image. And the constant pieces have no slope, so they don't need lines at all."

### Approach 4: Three sweeps, one per kind of piece

#### What I say out loud

> "I treat the three kinds separately. Growing lines: sweep from right to left and insert each line at its right end. Shrinking lines: sweep from left to right and insert each at its left end. Constant pieces: 'raise this interval to at least v' for many intervals, which a sparse table can do backwards. Each answer is the maximum of the three."

#### Intuition

**Whole lines instead of pieces.** The growing line of board i is h · (s + k − first). For s below first − k + 1 it is zero or negative, and real areas are positive, so it never wins there. For s above a it is too large, and it must not be in the tree yet. A sweep from the last start to the first one respects this: when s reaches a, the line goes in and stays.

**Constant pieces.** A [[a12-sparse-tables|sparse table]] normally answers "maximum of an interval" with two overlapping blocks whose length is a power of two. Here we do the opposite: we **write** the value to the two blocks that cover the interval. Afterwards every block passes its value down to its two halves, from long blocks to short ones. At length 1 each start has the largest value of all intervals that contain it.

```text
interval of length 6:   [ block of 4 ]
                              [ block of 4 ]
then each block of 4 passes its value to two blocks of 2, and those to blocks of 1
```

#### Algorithm

1. Compute the spans with two stack passes, as before.
2. For each board write its constant value to two blocks. Then push all levels down. This starts `best`.
3. Group the boards by a. For s from the last start down to 0: insert the growing lines with a = s, then ask the tree.
4. Group the boards by b. For s from 0 up: insert the shrinking lines with b = s, then ask a fresh tree.

#### Why it is correct

- **Growing lines.** At start s the tree holds exactly the lines with a ≥ s. For these, the line equals the true area if s ≥ first − k + 1, and is at most 0 otherwise. So the tree never promises too much and contains every growing piece that covers s.
- **Shrinking lines.** The same, mirrored: the lines with b ≤ s are in the tree, and for s > last the line is at most 0.
- **Boards that are skipped.** If a < 0, the growing piece ends before the first window. If b > n − k, the shrinking piece starts after the last window. Neither is needed.
- **Constant pieces.** The two blocks cover the interval completely and nothing else, and passing down keeps that true.
- The maximum of the three parts is the maximum over all pieces, which is the answer by the argument of Approach 3.

#### Dry run

Example 1 with k = 3.

| Window | 1 | 2 | 3 | 4 | 5 | 6 |
|---|---|---|---|---|---|---|
| Constant pieces | 5 | 5 | 9 | 6 | 6 | 4 |
| Growing lines inserted here | 2, 3, 8 | | 4, 5, 6 | | 7 | |
| Largest growing line | 5 | 6 | 9 | 0 | 4 | 0 |
| Shrinking lines inserted here | 1 | | 3, 4, 5 | | 6 | 2, 8 |
| Largest shrinking line | 4 | 0 | 9 | 6 | 6 | 4 |
| **Answer** | **5** | **6** | **9** | **6** | **6** | **4** |

The numbers in the "inserted" rows are boards. Growing lines are inserted from window 6 towards window 1, shrinking lines from window 1 towards window 6. Window 2 gets its 6 from a growing line only: the span 3 to 5 is entering the window.

#### Java code

```java title="Approach 4: three sweeps with whole lines"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        long[] best = threeSweeps(x, k);
        StringBuilder out = new StringBuilder();
        for (long area : best) out.append(area).append(' ');
        System.out.println(out);
    }

    static long[] threeSweeps(int[] x, int k) {
        int n = x.length;
        int starts = n - k + 1;                                  // windows start at 0 .. starts - 1
        int[] first = new int[n];
        int[] last = new int[n];
        findSpans(x, first, last);
        long[] best = new long[starts];

        // 1. Constant pieces: the largest value over intervals, as a sparse table read backwards.
        int levels = 32 - Integer.numberOfLeadingZeros(starts);
        long[][] cover = new long[levels][starts];               // cover[j][s]: for s .. s + 2^j - 1
        int[] growUntil = new int[n];
        int[] shrinkFrom = new int[n];
        for (int i = 0; i < n; i++) {
            growUntil[i] = Math.min(first[i], last[i] - k + 1);
            shrinkFrom[i] = Math.max(first[i], last[i] - k + 1);
            int from = Math.max(growUntil[i], 0);
            int to = Math.min(shrinkFrom[i], starts - 1);
            if (from > to) continue;
            int j = 31 - Integer.numberOfLeadingZeros(to - from + 1);
            long area = (long) x[i] * Math.min(k, last[i] - first[i] + 1);
            cover[j][from] = Math.max(cover[j][from], area);
            cover[j][to - (1 << j) + 1] = Math.max(cover[j][to - (1 << j) + 1], area);
        }
        for (int j = levels - 1; j > 0; j--) {
            int half = 1 << (j - 1);
            for (int s = 0; s + 2 * half <= starts; s++) {
                cover[j - 1][s] = Math.max(cover[j - 1][s], cover[j][s]);
                cover[j - 1][s + half] = Math.max(cover[j - 1][s + half], cover[j][s]);
            }
        }
        for (int s = 0; s < starts; s++) best[s] = cover[0][s];

        // 2. Growing pieces: line i counts for s <= growUntil[i], so sweep from right to left.
        LineTree tree = new LineTree(starts);
        int[] head = new int[starts];
        int[] next = new int[n];
        bucket(growUntil, head, next, starts);
        for (int s = starts - 1; s >= 0; s--) {
            for (int i = head[s]; i >= 0; i = next[i]) {
                tree.insert(x[i], (long) x[i] * (k - first[i]));
            }
            best[s] = Math.max(best[s], tree.max(s));
        }

        // 3. Shrinking pieces: line i counts for s >= shrinkFrom[i], so sweep from left to right.
        tree = new LineTree(starts);
        bucket(shrinkFrom, head, next, starts);
        for (int s = 0; s < starts; s++) {
            for (int i = head[s]; i >= 0; i = next[i]) {
                tree.insert(-x[i], (long) x[i] * (last[i] + 1));
            }
            best[s] = Math.max(best[s], tree.max(s));
        }
        return best;
    }

    /** Linked lists of the indices i with key[i] = s, for every window start s. */
    static void bucket(int[] key, int[] head, int[] next, int starts) {
        Arrays.fill(head, -1);
        for (int i = 0; i < key.length; i++) {
            if (key[i] < 0 || key[i] >= starts) continue;        // see "Why it is correct"
            next[i] = head[key[i]];
            head[key[i]] = i;
        }
    }

    /** first[i] .. last[i]: the widest run around board i with no board lower than x[i]. */
    static void findSpans(int[] x, int[] first, int[] last) {
        int n = x.length;
        int[] stack = new int[n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            first[i] = size == 0 ? 0 : stack[size - 1] + 1;
            stack[size++] = i;
        }
        size = 0;
        for (int i = n - 1; i >= 0; i--) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            last[i] = size == 0 ? n - 1 : stack[size - 1] - 1;
            stack[size++] = i;
        }
    }

    /** Li Chao tree: whole lines are inserted, the largest value at one s is asked. */
    static class LineTree {
        final int size;
        final long[] slope;
        final long[] base;

        LineTree(int points) {
            int p = 1;
            while (p < points) p *= 2;
            size = p;
            slope = new long[2 * size];
            base = new long[2 * size];                           // the line 0 everywhere: areas are positive
        }

        /** Adds the line a * s + b. The better line at the middle stays, the other moves down. */
        void insert(long a, long b) {
            int node = 1, lo = 0, hi = size - 1;
            while (true) {
                int mid = (lo + hi) >>> 1;
                if (a * mid + b > slope[node] * mid + base[node]) {
                    long t = slope[node]; slope[node] = a; a = t;
                    t = base[node]; base[node] = b; b = t;
                }
                if (lo == hi) return;
                if (a * lo + b > slope[node] * lo + base[node]) {
                    node = 2 * node;
                    hi = mid;
                } else if (a * hi + b > slope[node] * hi + base[node]) {
                    node = 2 * node + 1;
                    lo = mid + 1;
                } else {
                    return;
                }
            }
        }

        long max(int s) {
            long best = 0;
            for (int node = size + s; node >= 1; node /= 2) {
                best = Math.max(best, slope[node] * s + base[node]);
            }
            return best;
        }
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

#### Time complexity

**O(n log n) in the worst case.** The stacks are O(n). The sparse table has O(log n) levels of at most n entries, and each entry is passed down once. Each whole line starts at the root and moves down at most O(log n) levels, and each question looks at O(log n) nodes. In practice it was no faster than Approach 3: 0.08 to 0.15 s on the same inputs.

#### Space complexity

**O(n log n) auxiliary space** for the sparse table: at most 18 levels of 200,000 `long` values, about 29 MB. The rest is O(n).

## 5. Comparison table

n = the number of boards, k = the length of the window. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every run in every window | O((n − k + 1) · k²) | O(n · k²) | O(1) |
| 2. Stack in every window | O((n − k + 1) · k) | O((n − k + 1) · k), up to 10^10 | O(k) |
| 3. Line pieces in one tree | O(n log² n) | O(n log² n) | O(n) |
| 4. Three sweeps | O(n log n) | O(n log n) | O(n log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every run | Correct by its definition | Only for tiny inputs | As a checker for the fast versions |
| 2. Stack per window | Reuses a known algorithm | Repeats nearly all work | When k or n − k is small |
| 3. One tree | One mechanism for all three pieces; short main method | Needs the Li Chao tree | The default answer |
| 4. Three sweeps | Better bound | Three mechanisms, more memory, more places for mistakes | When asked to remove the extra logarithm |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** one Li Chao tree with all pieces (Approach 3). After the spans, the main method is a loop with three `add` calls.

**Is it optimal?** I don't claim that. In the worst case a correct algorithm must read essentially every board, so there is an Ω(n) worst-case lower bound. Approach 4 is a factor of log n above it. I don't know whether that factor is necessary.

**When another one is better:** the stack per window is fine when (n − k + 1) · k is below about 10^8. Approach 4 has the better bound, but I measured no gain at these limits.

**Where to stop:** after Approach 3. Describe the sweeps in two sentences if the interviewer asks about the second logarithm.

## 7. Interview script: code it and test it

### What I say while coding

> "First `findSpans`: two stack passes. I pop boards that are at least as high, so the walls are strictly lower."

> "Then the tree. Size: the next power of two above the number of windows. Every node starts with the line 0, which never beats a positive area."

> "`add` cuts the piece to the existing starts and walks down the segment tree. `insert` keeps the better line at the middle and moves the other one to the side where it wins at the end."

> "In the main loop I write `long h = x[i]`. All products are then in `long`."

> "The bends: a is the minimum of first and last − k + 1, b the maximum. Three calls. Empty pieces are ignored by `add`."

### Testing out loud

**Example 1:** traced in section 4, prints `5 6 9 6 6 4`.

**Example 2, `5 4` / `2 2 1 3 3`:** boards 1 and 2 have the span 1 to 2 and offer 4, 2. Board 3 has the full span and offers 4, 4. Boards 4 and 5 have the span 4 to 5 and offer 3, 6. The largest values are 4 and 6.

**One board, `1 1` / `1000000000`:** one span, one window, overlap 1. Prints 1000000000.

**k = 1, `4 1` / `3 1 4 1`:** the 3 is visible only in window 1 and the 4 only in window 3. The two 1s span everything and offer 1 in every window. Prints `3 1 4 1`.

**k = n, `4 4` / `3 1 4 1`:** one window. The boards offer 3, 4, 4, 4. Prints 4.

**All equal, `5 3` / `2 2 2 2 2`:** every span is 1 to 5, wider than the window. The overlap is 3 everywhere. Prints `6 6 6`.

**Rising, `5 2` / `1 2 3 4 5`:** board i offers up to 2 · i. In window 4, board 4 offers 8 and board 5 offers 5. Prints `2 4 6 8`.

**Large areas, three boards of 10^9 with k = 3:** 3 · 10^9 in `long`. Prints 3000000000.

**Official tests:** every program on this page passes the 2 official CSES tests stored with this site (n = 8 and n = 100). The page's own tests compare thousands of small inputs with a brute force and check samples of windows at n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Only the visible part counts; n − k + 1 answers |
| Slow versions | 5 min | Stack per window, up to 10^10 steps |
| Change the view | 8 min | One span per board; overlap as a function of s |
| Correctness | 4 min | The overlap is legal; the best one is covered |
| Structure | 5 min | Lines, one per node, the loser moves down |
| Code | 12 min | Spans, tree, three calls |
| Test | 5 min | Example 1 as a table, k = 1, k = n |
| Challenges and follow-ups | the rest | The second logarithm, overflow |

**Where the time should go:** the change of view, from windows to spans. An interviewer may be satisfied with that and a clear description of the tree.

**If stuck:** take one rectangle and ask what every window sees of it. Write the numbers down. The shape "up, flat, down" is what you need.

## 9. Interviewer challenges

### About the idea

#### Why can't you maintain the histogram stack while the window moves?

**What they are testing:** whether you tried the natural idea and know where it fails.

**How to reason:** list what changes when a board is added on the right, and what changes when one is removed on the left.

**What I say:** "Adding on the right is a normal stack step. Removing on the left moves the left wall of every open rectangle that touches the window border, and also shortens closed ones that I had already taken into the maximum. A maximum can't be taken back. So one step may change many areas."

**Nuance:** a [[a5-monotonic-queue|monotonic queue]] works for the maximum of a window because each element has a fixed value. Here the value of a board depends on the window.

#### Why is the overlap of the full span enough? The best rectangle of the window might be a different one.

**What they are testing:** the central correctness argument.

**How to reason:** start with the best rectangle in the window and find a board whose overlap is at least as large.

**What I say:** "Take the lowest board under the best rectangle. The rectangle's run lies in the window, and inside the board's span, because nothing in the run is lower. So it lies in the overlap. The overlap has the same height and at least the same width, so its area is at least as large. And the overlap is itself a legal rectangle, so it can't be larger than the best."

**Nuance:** counting only the spans that fit completely into the window is wrong: Example 1 then gives `5 5 9 0 4 4` (reproduced).

### About the tree

#### Why does the losing line only need to go into one half?

**What they are testing:** whether you understand the Li Chao tree or only remember it.

**How to reason:** the difference of two lines is a line, so its sign changes at most once.

**What I say:** "At the middle, the stored line is at least as good. If the other line were better on both sides, their difference would change its sign twice, and a line can't do that. So the loser wins on at most one side. I test the two ends of the range to find out which."

**Nuance:** equal lines are dropped at once, because the test asks for strictly larger. On a fence of equal boards that keeps the work small.

#### Can the values in the tree overflow?

**What they are testing:** careful arithmetic with lines that are evaluated outside their range.

**How to reason:** take the largest slope, the largest s and the largest constant.

**What I say:** "A slope is at most 10^9 in size, s is below 2^18, and the constant is at most 10^9 · 2 · 10^5. So every value is below 10^15 in size, far from the limit of a `long`."

**Nuance:** this holds only if the products are computed in `long`. With `int h = x[i]` the input of three boards of 10^9 printed 0 instead of 3000000000 (reproduced).

## 10. Follow-up questions the interviewer might ask

**"Answer any query [l, r], not only windows of fixed length."**
The overlap now depends on both ends: min(last, r) − max(first, l) + 1. The three cases stay, but the sorting by l and r becomes a two-dimensional problem. One way: process the queries offline, sorted by one end, with Li Chao trees inside a segment tree. That costs extra logarithms.

**"The boards arrive as a stream, and an answer is needed after each board."**
The last board of a span is unknown until a lower board arrives, so this solution does not apply directly. An alternative is to cut the fence into blocks of length k: each window is the end of one block and the start of the next, plus rectangles that cross the border. That needs a different derivation.

**"What if k changes and you get many values of k?"**
The spans stay the same. For each k, run the tree part again: O(n log² n) per value.

**"Print the position of the best rectangle too."**
Store the board's index with each line. The rectangle is the overlap of its span with the window. The complexity does not change.

**"Minimum over all windows of the largest area?"**
Compute all answers and take the smallest one. There may be a direct way by searching for the answer, but the simple one costs only O(n) more.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking only spans that lie completely in the window.** The visible part of a longer span counts too: `5 5 9 0 4 4` instead of `5 6 9 6 6 4` (reproduced).
- **Treating it like the window maximum.** A board has no fixed value that you could keep in a queue; its area depends on the window.
- **Forgetting that the window can be shorter than the span.** The constant part is h · min(k, length of the span). With h · length, Example 1 printed `8 8 10 10 10 8` (reproduced).

### Implementation mistakes

> [!MISTAKE] Letting a growing line live too long
> The line h · (s + k − first) is too large to the right of its end a. Added up to the last window, it made Example 1 print `12 16 20 24 28 32` (reproduced).

- **`int` products.** Three boards of 10^9 printed 0 (reproduced).
- **Wrong left border in the stack per window.** With an empty stack, the left wall is s − 1, not −1. With −1, Example 1 printed `5 6 15 15 15 14` (reproduced).
- **Mixing up indices from 0 and from 1.** The formulas s + k − first and last + 1 − s hold for indices from 0, with `last` included in the span.

## 12. Pattern recognition

**The pattern:** swap the roles. Instead of asking what each window contains, ask what each object contributes to every window. If the contribution is made of straight pieces, collect them in a structure for lines.

**Signals in the problem statement:**

- "For every window of length k" on top of a problem that is linear without the window.
- A value that is a maximum, so contributions can be combined in any order.
- Overlap of two intervals: it rises, stays flat and falls as one of them moves.

**Related problems in this list:**

- [[cses-advertisement|Advertisement]]: the same fence without a window. Solve it first.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: finds one side of the spans.
- [[nc-sliding-window-maximum|Sliding Window Maximum]]: the case in which a queue is enough.
- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the one-window version as a method.

**Takeaway:** when moving a window destroys your state, fix the objects instead and describe what each one gives as a function of the window's position.

## 13. 60-second revision card

**Key insight:** each board has one span on the whole fence. A window sees height · overlap, and as a function of the window's start this is a growing line, a constant and a shrinking line.

**Invariant:** for every start s, the largest value over all inserted pieces that cover s is found on some node between the leaf s and the root.

**Complexity:** O(n log² n) time in the worst case, O(n) auxiliary space. With three sweeps, O(n log n) time and O(n log n) space.

**Code skeleton:**

```java title="Sliding Window Advertisement, line pieces in a Li Chao tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = Integer.parseInt(next());
        int k = Integer.parseInt(next());
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = Integer.parseInt(next());
        long[] best = piecesInOneTree(x, k);
        StringBuilder out = new StringBuilder();
        for (long area : best) out.append(area).append(' ');
        System.out.println(out);
    }

    static long[] piecesInOneTree(int[] x, int k) {
        int n = x.length;
        int starts = n - k + 1;                                  // windows start at 0 .. starts - 1
        int[] first = new int[n];
        int[] last = new int[n];
        findSpans(x, first, last);
        LineTree tree = new LineTree(starts);
        for (int i = 0; i < n; i++) {
            long h = x[i];
            int a = Math.min(first[i], last[i] - k + 1);         // the overlap grows up to s = a,
            int b = Math.max(first[i], last[i] - k + 1);         // stays constant up to s = b, then shrinks
            tree.add(first[i] - k + 1, a, h, h * (k - first[i]));
            tree.add(a, b, 0, h * Math.min(k, last[i] - first[i] + 1));
            tree.add(b, last[i], -h, h * (last[i] + 1));
        }
        long[] best = new long[starts];
        for (int s = 0; s < starts; s++) best[s] = tree.max(s);
        return best;
    }

    /** first[i] .. last[i]: the widest run around board i with no board lower than x[i]. */
    static void findSpans(int[] x, int[] first, int[] last) {
        int n = x.length;
        int[] stack = new int[n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            first[i] = size == 0 ? 0 : stack[size - 1] + 1;
            stack[size++] = i;
        }
        size = 0;
        for (int i = n - 1; i >= 0; i--) {
            while (size > 0 && x[stack[size - 1]] >= x[i]) size--;
            last[i] = size == 0 ? n - 1 : stack[size - 1] - 1;
            stack[size++] = i;
        }
    }

    /** Li Chao tree: stores pieces of lines, answers the largest value at one s. */
    static class LineTree {
        final int size;
        final long[] slope;
        final long[] base;

        LineTree(int points) {
            int p = 1;
            while (p < points) p *= 2;
            size = p;
            slope = new long[2 * size];
            base = new long[2 * size];                           // the line 0 everywhere: areas are positive
        }

        /** Adds slope * s + base for s = from .. to. */
        void add(int from, int to, long newSlope, long newBase) {
            from = Math.max(from, 0);
            to = Math.min(to, size - 1);
            if (from <= to) add(1, 0, size - 1, from, to, newSlope, newBase);
        }

        private void add(int node, int lo, int hi, int from, int to, long newSlope, long newBase) {
            if (to < lo || hi < from) return;
            if (from <= lo && hi <= to) {
                insert(node, lo, hi, newSlope, newBase);
                return;
            }
            int mid = (lo + hi) >>> 1;
            add(2 * node, lo, mid, from, to, newSlope, newBase);
            add(2 * node + 1, mid + 1, hi, from, to, newSlope, newBase);
        }

        /** The better line at the middle stays; the other one can only win on one side. */
        private void insert(int node, int lo, int hi, long a, long b) {
            while (true) {
                int mid = (lo + hi) >>> 1;
                if (a * mid + b > slope[node] * mid + base[node]) {
                    long t = slope[node]; slope[node] = a; a = t;
                    t = base[node]; base[node] = b; b = t;
                }
                if (lo == hi) return;
                if (a * lo + b > slope[node] * lo + base[node]) {
                    node = 2 * node;
                    hi = mid;
                } else if (a * hi + b > slope[node] * hi + base[node]) {
                    node = 2 * node + 1;
                    lo = mid + 1;
                } else {
                    return;
                }
            }
        }

        long max(int s) {
            long best = 0;
            for (int node = size + s; node >= 1; node /= 2) {
                best = Math.max(best, slope[node] * s + base[node]);
            }
            return best;
        }
    }

    static String next() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return st.nextToken();
    }
}
```

**Main traps:**

- The visible part of a long span counts.
- a = min(first, last − k + 1), b = max of the same two; the constant is h · min(k, span length).
- The growing line must end at a, the shrinking line must start at b.
- `long` for heights and line values.

**What to say in one breath:** "I find each board's widest span with a stack, describe the area a window sees of it as three line pieces in the window's start, put all pieces into a Li Chao tree, and read off the maximum for every start, in O(n log² n)."
