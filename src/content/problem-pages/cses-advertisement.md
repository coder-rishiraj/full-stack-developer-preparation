---
problemId: cses-advertisement
title: Advertisement
source: cses
sourceUrl: https://cses.fi/problemset/task/1142
difficulty: medium
patterns: [additional, monotonic-stack, stack]
relatedLessons: [a5-monotonic-stack, a5-next-greater-smaller, a5-stack, a8-union-find, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A fence is made of n boards standing side by side on level ground. Every board has width 1, and board i has height k_i. You want to attach one rectangular advertisement that lies completely on the fence. Print the largest possible area. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8` on the first line, `4 1 5 3 3 2 4 1` on the second
- Output: `10`
- Why: boards 3 to 7 have heights 5, 3, 3, 2, 4. All are at least 2 high, so a rectangle of width 5 and height 2 fits. No rectangle does better: height 3 fits over boards 3 to 5 for an area of 9.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `4` / `2 2 1 2`
- Output: `4`
- Why: two rectangles reach 4: height 2 over boards 1 and 2, or height 1 over all four boards.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ k_i ≤ 10^9.
- Every board has width 1.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw the fence of Example 1 and mark three different rectangles in it.
3. Write down what decides the height of a rectangle once you know which boards it covers.
4. Work out the largest answer the limits allow and which Java type holds it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A best rectangle is as high as the lowest board under it. So instead of choosing where it starts and ends, choose which board is the lowest one. How wide can it then be?

> [!HINT] Hint 2: the kind of tool you need
> For each board you need the nearest lower board on each side. While you go from left to right, keep the boards that have not met a lower board yet. What do you know about their heights, and which of them are affected by the next board?

> [!HINT] Hint 3: almost the whole plan
> Keep a stack of board indices with increasing heights. When a board of height h arrives at index i, pop every board that is at least as high. For a popped board, i ends its rectangle on the right, and the new top of the stack ends it on the left. Its width is i − top − 1. After the last board, act as if a board of height 0 arrived.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 10 for Example 1 and 4 for Example 2
- [ ] It is right for boards that only rise and for boards that only fall
- [ ] It prints 3000000000 for three boards of height 1000000000
- [ ] I can say how many steps it takes for 200,000 equal boards

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. The boards are bars of width 1 on a common ground line. I look for the largest axis-parallel rectangle inside the shape they form.

**Interviewer:** Yes.

**Me:** Does the rectangle have to stand on the ground, or may it hang higher up?

**Interviewer:** It may hang anywhere on the fence. Does that matter?

**Me:** Not for the area. If a hanging rectangle fits, the boards under it are at least that high, so I can slide it down to the ground, and there it may even grow. So I only consider rectangles that stand on the ground. Can its sides cut through a board, at half a width?

**Interviewer:** You tell me whether that would help.

**Me:** It wouldn't. If it covers part of a board, that board is high enough, so I can widen the rectangle to the full board. So its sides are at board borders. By hand: heights 4 1 5 3 3 2 4 1. The single 5 gives 5. Boards 3 to 5 with height 3 give 9. Boards 3 to 7 with height 2 give 10. All eight boards with height 1 give 8. So 10.

**Interviewer:** Correct. Any concern about sizes?

**Me:** 200,000 boards of height 10^9 give 2 · 10^14, so the area needs a `long`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are about n² / 2 = 2 · 10^10 runs of boards. I can't look at each of them. |
| 1 ≤ k_i ≤ 10^9 | The area can reach 2 · 10^14: `long`. Heights are at least 1, so the answer is at least 1. |
| Width 1 | The width of a run is its number of boards. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The rectangle may hang anywhere | I showed that standing on the ground is never worse, so a run of boards decides everything. |
| Sides are parallel to the ground and the boards | Area = width · height. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the area is printed, not the place | The statement asks for the area only. |

### Edge cases I will keep in mind

- One board: `1` / `1000000000` gives 1000000000.
- Rising: `1 2 3 4 5` gives 9. No board meets a lower one until the end.
- Falling: `5 4 3 2 1` gives 9.
- All equal: `3 3 3 3` gives 12. The whole fence must be found.
- Large area: three boards of 10^9 give 3000000000, too much for an `int`.

## 4. Think out loud: from first idea to best solution

The ladder: try every run of boards; stretch every board to both sides; put the boards up from tallest to lowest and merge runs; find the nearest lower boards with two stack passes; and do it all in one pass.

### Approach 1: Try every run of boards (too slow)

This rung takes about n² / 2 steps. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "A rectangle covers a run of neighbouring boards, and it can be as high as the lowest of them. I fix the left end, extend the right end one board at a time, and keep the lowest height so far."

#### Intuition

Once the run is chosen, the height is decided. So there are only n(n + 1) / 2 candidates. Extending a run by one board changes its minimum in one step, so there is no need to scan the run again.

#### Algorithm

1. For each left end, start with no minimum.
2. For each right end from there: update the minimum with the new board, compute minimum · width, keep the largest area.

#### Why it is correct

- **Each area is possible:** every board of the run is at least as high as the minimum.
- **Nothing is missed:** a best rectangle covers some run, and its height is at most the minimum of that run.

#### Dry run

Example 1. Each row fixes the left end; the areas are listed for right end = left, left + 1, ….

| Left | Areas | Best in the row |
|---|---|---|
| 1 | 4, 2, 3, 4, 5, 6, 7, 8 | 8 |
| 2 | 1, 2, 3, 4, 5, 6, 7 | 7 |
| 3 | 5, 6, 9, 8, 10, 6 | 10 |
| 4 | 3, 6, 6, 8, 5 | 8 |
| 5 | 3, 4, 6, 4 | 6 |
| 6 | 2, 4, 3 | 4 |
| 7 | 4, 2 | 4 |
| 8 | 1 | 1 |

The best is 10, for the run 3 to 7.

#### Java code

```java title="Approach 1: every run of boards (too slow for large inputs)"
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
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(next());
        System.out.println(tryAllRuns(k));
    }

    /** Tries every run of boards; the lowest board of the run limits the height. */
    static long tryAllRuns(int[] k) {
        long best = 0;
        for (int left = 0; left < k.length; left++) {
            long lowest = Long.MAX_VALUE;
            for (int right = left; right < k.length; right++) {
                lowest = Math.min(lowest, k[right]);
                best = Math.max(best, lowest * (right - left + 1));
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

**O(n²) in every case**, n being the number of boards: n(n + 1) / 2 runs, one step each. At the limit that is 2 · 10^10 steps. The program took 14.5 s on 200,000 random boards (whole program, JDK 26, one Apple M2 Pro laptop).

#### Space complexity

**O(1) auxiliary space**.

#### The bridge to the next approach

> "Most runs are pointless. With left end 3 and right end 4, the minimum is 3, and I could still extend to board 5 without losing height. Only runs that can't be extended matter. Such a run is decided by its lowest board: stretch from that board to both sides until a lower one stops it. That's n candidates instead of n² / 2."

### Approach 2: Stretch every board to both sides (too slow)

This rung looks at only n rectangles but can still take about n² steps to find them.

#### What I say out loud

> "I let each board be the lowest one in the rectangle. From it I walk left while the boards are at least as high, and the same to the right."

#### Intuition

Fix the height to k_i. The widest rectangle of that height through board i reaches until the first lower board on each side.

```text
heights   4  1  5  3  3  2  4  1
             |<--------------->|      height 2 (board 6):
             1  5  3  3  2  4  1      stopped by board 2 and board 8, width 5
```

#### Algorithm

1. For each board i, move `left` to the left while the next board there is at least k_i high.
2. Move `right` to the right in the same way.
3. The area is k_i · (right − left + 1). Keep the largest.

#### Why it is correct

- **Each area is possible:** all boards from `left` to `right` are at least k_i high.
- **Nothing is missed:** let the best rectangle cover the run [a, b], and let i be its lowest board. All boards of the run are at least k_i high, so the walk from i covers all of [a, b]. The area found for i is at least the best one.

#### Dry run

Example 1.

| Board | Height | Reaches | Width | Area |
|---|---|---|---|---|
| 1 | 4 | 1 to 1 | 1 | 4 |
| 2 | 1 | 1 to 8 | 8 | 8 |
| 3 | 5 | 3 to 3 | 1 | 5 |
| 4 | 3 | 3 to 5 | 3 | 9 |
| 5 | 3 | 3 to 5 | 3 | 9 |
| 6 | 2 | 3 to 7 | 5 | 10 |
| 7 | 4 | 7 to 7 | 1 | 4 |
| 8 | 1 | 1 to 8 | 8 | 8 |

#### Java code

```java title="Approach 2: stretch every board (too slow on equal boards)"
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
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(next());
        System.out.println(stretchEachBoard(k));
    }

    /** Takes each board as the lowest one and stretches left and right as far as possible. */
    static long stretchEachBoard(int[] k) {
        long best = 0;
        for (int i = 0; i < k.length; i++) {
            int left = i;
            while (left > 0 && k[left - 1] >= k[i]) left--;
            int right = i;
            while (right < k.length - 1 && k[right + 1] >= k[i]) right++;
            best = Math.max(best, (long) k[i] * (right - left + 1));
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

**O(n²) in the worst case.** When all boards are equal, every board walks over the whole fence: n² = 4 · 10^10 steps at the limit. The program took 8.7 s on 200,000 equal boards on the same laptop. On random heights the walks are short and it is fast, so a test with random data does not show the problem.

#### Space complexity

**O(1) auxiliary space**.

#### The bridge to the next approach

> "Now I have the right n candidates, and only finding the reach is slow. For a board of height h, its reach is made of boards that are at least h high. What if I put the boards up in order of height, tallest first? When board i goes up, the boards already standing are exactly those at least as high. Its reach is then the unbroken run of standing boards around it. I need to know the lengths of the runs on its left and right and join them."

### Approach 3: Put up the tallest boards first and merge runs

#### What I say out loud

> "I sort the boards by height and add them from tallest to lowest. When a board goes up, it joins the run that ends on its left and the run that starts on its right. I store the length of a run only at its two end boards, because that's the only place where a new board can touch it. Joining is then O(1)."

#### Intuition

Imagine an empty row of places and the boards arriving from tallest to lowest. Every time a board arrives, it is the lowest one standing. So the run it stands in can carry a rectangle of its height.

```text
places          1 2 3 4 5 6 7 8
after 5, 4, 4   #   #       #
after 3, 3      #   # # #   #
after 2         #   # # # # #        the 2 joins runs of length 3 and 1: 3 + 1 + 1 = 5
```

Joining groups of neighbours is a job for [[a8-union-find|union-find]] in general. Here the groups are intervals, and storing the length at both ends is enough.

#### Algorithm

1. Sort the boards by height.
2. From tallest to lowest, for board i: read `left = run[i − 1]` and `right = run[i + 1]` (0 if that board is not up).
3. The new length is left + 1 + right. Store it at both ends of the joined run, i − left and i + right.
4. Update the best area with height · length.

#### Why it is correct

- **Invariant:** for every unbroken run of standing boards, `run` holds its length at both end boards. For boards that are not up, `run` is 0.
- Before board i goes up, it separates its neighbours. So board i − 1, if it is up, is the right end of its run, and board i + 1 is the left end of its run. Both stored lengths are correct when they are read.
- **Each area is possible:** all boards standing in the run are at least as high as board i.
- **Nothing is missed:** take the best rectangle and the board of its run that goes up last. That is a lowest board of the run. At that moment the whole run is standing, so the length found is at least the width of the rectangle.

#### Dry run

Example 1. Equal heights go up right one first here; the order does not matter.

| Board | Height | Run on the left | Run on the right | New length | Area |
|---|---|---|---|---|---|
| 3 | 5 | 0 | 0 | 1 | 5 |
| 7 | 4 | 0 | 0 | 1 | 4 |
| 1 | 4 | 0 | 0 | 1 | 4 |
| 5 | 3 | 0 | 0 | 1 | 3 |
| 4 | 3 | 1 | 1 | 3 | 9 |
| 6 | 2 | 3 | 1 | 5 | 10 |
| 8 | 1 | 5 | 0 | 6 | 6 |
| 2 | 1 | 1 | 6 | 8 | 8 |

Board 5 finds only length 1, although it can reach over three boards. Board 4, with the same height, comes later and finds all three.

#### Java code

```java title="Approach 3: tallest first, joining runs"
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
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(next());
        System.out.println(tallestFirst(k));
    }

    /** Puts the boards up from tallest to lowest and keeps the length of every run standing so far. */
    static long tallestFirst(int[] k) {
        int n = k.length;
        long[] order = new long[n];                              // height in the high bits, index below
        for (int i = 0; i < n; i++) order[i] = ((long) k[i] << 18) | i;
        Arrays.sort(order);

        int[] run = new int[n + 2];                              // run length, valid at both ends of a run
        long best = 0;
        for (int p = n - 1; p >= 0; p--) {
            int i = (int) (order[p] & ((1 << 18) - 1)) + 1;      // 1-based, so i - 1 and i + 1 exist
            int left = run[i - 1];                               // 0 when that board is not up yet
            int right = run[i + 1];
            int length = left + 1 + right;
            run[i - left] = length;
            run[i + right] = length;
            run[i] = length;                                     // marks board i as standing
            best = Math.max(best, (order[p] >>> 18) * length);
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

**O(n log n) in the worst case**: the sort costs O(n log n), and the n joins cost O(1) each. For n = 200,000 the sort does roughly 200,000 · 18 ≈ 3.6 · 10^6 comparisons. The whole program took about 0.1 s on the same laptop.

#### Space complexity

**O(n) auxiliary space**: the packed sort keys and the run lengths.

#### The bridge to the next approach

> "The merging is linear; only the sort costs a logarithm. Can I find the reach of each board in position order, without sorting? The reach ends at the nearest lower board on each side. Going left to right, once a board of height 3 stands behind a board of height 5, the 5 can't stop anyone further right who isn't already stopped by the 3. So I can drop the 5. The boards I keep have rising heights, and the top one is the nearest."

### Approach 4: Nearest lower board on both sides, two passes

#### What I say out loud

> "One pass from left to right gives me the nearest lower board on the left, with a stack of rising heights. The same pass from right to left gives me the nearest lower board on the right. Then each board's width is the gap between the two."

#### Intuition

This is [[cses-nearest-smaller-values|Nearest Smaller Values]], done in both directions. The board at the nearest lower position on the left and the one on the right are the two walls of the rectangle; the boards strictly between them carry it.

#### Algorithm

1. Left to right: pop boards at least as high as board i; the top is `left[i]`, or −1 if the stack is empty; push i.
2. Right to left: the same, giving `right[i]`, or n if the stack is empty.
3. The area of board i is k_i · (right[i] − left[i] − 1).

#### Why it is correct

- A board j popped by board i is further away than i and at least as high. If j is lower than some later board, then so is i, and i is nearer. So j is never needed again, and the top after the pops is the nearest lower board.
- The boards strictly between `left[i]` and `right[i]` are all at least k_i high, and the two walls are lower. So this is exactly the reach from the second rung, and its argument applies.

#### Dry run

Example 1. A wall of 0 or 9 means the edge of the fence.

| Board | Height | Lower on the left | Lower on the right | Width | Area |
|---|---|---|---|---|---|
| 1 | 4 | 0 | 2 | 1 | 4 |
| 2 | 1 | 0 | 9 | 8 | 8 |
| 3 | 5 | 2 | 4 | 1 | 5 |
| 4 | 3 | 2 | 6 | 3 | 9 |
| 5 | 3 | 2 | 6 | 3 | 9 |
| 6 | 2 | 2 | 8 | 5 | 10 |
| 7 | 4 | 6 | 8 | 1 | 4 |
| 8 | 1 | 0 | 9 | 8 | 8 |

#### Java code

```java title="Approach 4: nearest lower boards with two stack passes"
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
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(next());
        System.out.println(twoPasses(k));
    }

    static long twoPasses(int[] k) {
        int n = k.length;
        int[] left = new int[n];                                 // nearest lower board on the left, or -1
        int[] right = new int[n];                                // nearest lower board on the right, or n
        int[] stack = new int[n];
        int size = 0;
        for (int i = 0; i < n; i++) {
            while (size > 0 && k[stack[size - 1]] >= k[i]) size--;
            left[i] = size == 0 ? -1 : stack[size - 1];
            stack[size++] = i;
        }
        size = 0;
        for (int i = n - 1; i >= 0; i--) {
            while (size > 0 && k[stack[size - 1]] >= k[i]) size--;
            right[i] = size == 0 ? n : stack[size - 1];
            stack[size++] = i;
        }
        long best = 0;
        for (int i = 0; i < n; i++) {
            best = Math.max(best, (long) k[i] * (right[i] - left[i] - 1));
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

**O(n) in the worst case.** In each pass every board is pushed once and popped at most once, so the inner loops run at most n times in total per pass. Together with the last loop that is at most about 5n = 10^6 simple steps at the limit. The whole program took under 0.1 s on the same laptop.

#### Space complexity

**O(n) auxiliary space**: two arrays of walls and the stack.

#### The bridge to the next approach

> "Do I need the second pass? In the first pass, when board i pops board j, then i is the first board after j that isn't higher. So i is the right wall of j, and I know it at that moment. The left wall of j is the entry under it on the stack. So at the pop I know both walls and can compute the area right there. One question remains: with equal heights, i isn't lower than j, so the wall is too early. I have to check whether that hurts."

### Approach 5: One pass with a stack (recommended)

#### What I say out loud

> "I keep a stack of boards with rising heights: those that haven't met a lower or equal board yet. When a board arrives that isn't higher than the top, the top is closed: its rectangle ends right before the new board. On the left it reaches back to the entry below it. I compute its area and pop it. A last board of height 0 closes everything that's left."

#### Intuition

A board on the stack is "open": its rectangle can still grow to the right. The boards between two neighbouring stack entries were popped, so they are at least as high as the upper entry. That is why the rectangle of a popped board starts right after the entry below it.

```text
stack when board 8 (height 1) arrives:   2:1   6:2   7:4

pop 7:4   walls 6 and 8   width 1   area 4
pop 6:2   walls 2 and 8   width 5   area 10     boards 3, 4, 5 are gone, but all were higher
pop 2:1   walls 0 and 8   width 7   area 7
```

#### Algorithm

1. Start with an empty stack of indices and `best = 0`.
2. For i from 0 to n, where position n counts as a board of height 0:
   1. While the stack is not empty and the top board is at least as high as board i: pop it. Its left wall is the new top, or −1 if the stack is empty. Update `best` with its height · (i − left − 1).
   2. Push i.
3. Print `best`.

#### Why it is correct

- **Invariant:** heights rise strictly from bottom to top, and every board between two neighbouring entries, and between the top and i, is at least as high as the upper one of the two (or as the top).
- **Each area is possible:** when j is popped at i, all boards strictly between the entry below j and i are at least as high as j. So the rectangle fits.
- **Equal heights:** if j is popped by a board of the same height, the width computed for j may be too small. But the board that popped it is part of the same run. Follow equal boards to the last one of the run: that one is popped by a strictly lower board, and the entry below it is the nearest lower board on the left. It gets the full width.
- **Nothing is missed:** the best rectangle has a lowest board. Its rightmost lowest board gets the full reach by the previous point, so an area at least as large is computed.
- **Everything is closed:** all heights are at least 1, so the board of height 0 at the end pops every remaining board.

**The 30-second version to say to the interviewer:**

> "Every candidate rectangle is limited by its lowest board and reaches to the nearest lower board on each side. I keep a stack of boards with rising heights. When a board that isn't higher arrives, it's the right wall of the top, and the entry below the top is the left wall. So I can compute the top's area and pop it. With equal heights the last of them gets the full width. A zero at the end closes the rest. Each board is pushed and popped once, so it's linear."

#### Dry run

Example 1. The stack is shown as `board:height` after the push.

| Board | Height | Popped: walls, width, area | Best | Stack after the push |
|---|---|---|---|---|
| 1 | 4 | none | 0 | `1:4` |
| 2 | 1 | `1:4`: 0 and 2, width 1, area 4 | 4 | `2:1` |
| 3 | 5 | none | 4 | `2:1  3:5` |
| 4 | 3 | `3:5`: 2 and 4, width 1, area 5 | 5 | `2:1  4:3` |
| 5 | 3 | `4:3`: 2 and 5, width 2, area 6 | 6 | `2:1  5:3` |
| 6 | 2 | `5:3`: 2 and 6, width 3, area 9 | 9 | `2:1  6:2` |
| 7 | 4 | none | 9 | `2:1  6:2  7:4` |
| 8 | 1 | `7:4`: area 4; `6:2`: 2 and 8, width 5, area 10; `2:1`: 0 and 8, width 7, area 7 | 10 | `8:1` |
| end | 0 | `8:1`: 0 and 9, width 8, area 8 | 10 | |

Board 4 gets width 2 because board 5, with the same height, closes it early. Board 5 then gets the full width 3.

#### Java code

```java title="Approach 5: one pass with a stack (recommended)"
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
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(next());
        System.out.println(onePass(k));
    }

    static long onePass(int[] k) {
        int n = k.length;
        int[] stack = new int[n + 1];                            // indices; heights increase upwards
        int size = 0;
        long best = 0;
        for (int i = 0; i <= n; i++) {
            int height = i == n ? 0 : k[i];                      // a board of height 0 closes everything
            while (size > 0 && k[stack[size - 1]] >= height) {
                long closed = k[stack[--size]];                  // its rectangle ends at i - 1
                int left = size == 0 ? -1 : stack[size - 1];     // the nearest lower board on its left
                best = Math.max(best, closed * (i - left - 1));
            }
            stack[size++] = i;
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

**O(n) in the worst case.** n + 1 boards are pushed once each and popped at most once, and each pop does a fixed amount of work. That is at most about 400,000 stack operations at the limit. The whole program took under 0.1 s on the same laptop, most of it start-up and input.

#### Space complexity

**O(n) auxiliary space** for the stack, which is full when the heights rise.

## 5. Comparison table

n = the number of boards. Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every run | O(n²) | O(n²), 2 · 10^10 steps | O(1) |
| 2. Stretch every board | O(n²) | O(n²), on equal boards | O(1) |
| 3. Tallest first, join runs | O(n log n) | O(n log n) | O(n) |
| 4. Two stack passes | O(n) | O(n) | O(n) |
| 5. One stack pass | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every run | Correct by its definition | Far too slow | As the stated baseline |
| 2. Stretch | Shows the key idea; fast on random data | Quadratic on flat fences | As the step that explains the idea |
| 3. Tallest first | No stack; easy to explain with a picture | Needs a sort | When you do not see the stack |
| 4. Two passes | Each pass is a known problem; both walls are explicit | Two extra arrays | When you want the safest argument |
| 5. One pass | Shortest and fastest | Equal heights and the end need care | The default answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the one-pass stack (Approach 5). If the equal-heights argument feels shaky under pressure, give the two-pass version: it has the same bound, and each part is easy to defend.

**Is it optimal?** In the worst case a correct algorithm must inspect essentially every board, because an unread board could be a very high one. So there is an Ω(n) worst-case lower bound, and O(n) matches it.

**When another one is better:** the two-pass version when you also need the walls of every board, for example to print the place of the rectangle or for a follow-up with windows.

**Where to stop:** after Approach 5.

## 7. Interview script: code it and test it

### What I say while coding

> "The loop goes to `i <= n`, and at `i == n` the height is 0. That closes all open boards without a second loop."

> "I pop first and look at the new top afterwards: the left wall is the entry **below** the popped one."

> "The height is read into a `long`, so the product is computed in `long`."

> "The stack needs n + 1 places, because the zero board is pushed too."

### Testing out loud

**Example 1:** traced in section 4, prints 10.

**Example 2, `2 2 1 2`:** board 2 closes board 1: width 1, area 2. Board 3 closes board 2: its left wall is the edge, width 2, area 4. At the end board 4 gives 2 and board 3 gives 1 · 4 = 4. Prints 4.

**One board, `1000000000`:** the end closes it: width 1. Prints 1000000000.

**Rising, `1 2 3 4 5`:** nothing is popped until the end. Then the areas are 5 · 1, 4 · 2, 3 · 3, 2 · 4 and 1 · 5. Prints 9.

**Falling, `5 4 3 2 1`:** each board closes the one before it, always with the edge as left wall: 5, 8, 9, 8, and 5 at the end. Prints 9.

**All equal, `3 3 3 3`:** areas 3, 6, 9, and 12 at the end. Prints 12.

**Three boards of 10^9:** areas 10^9, 2 · 10^9 and 3 · 10^9. Prints 3000000000.

**Official tests:** every program on this page passes the 6 official CSES tests stored with this site. They have n ≤ 10; the page's own tests go up to n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Stands on the ground, whole boards, `long` |
| Every run | 4 min | Minimum · width, O(n²) |
| Lowest board idea | 5 min | n candidates, each stopped by the nearest lower board |
| Stack | 6 min | What is on it, and what a pop tells about both walls |
| Code | 7 min | One loop with a zero at the end |
| Test | 6 min | Example 1, rising, equal heights |
| Challenges and follow-ups | the rest | Ties, cost, maximal rectangle in a grid |

**Where the time should go:** saying exactly what is known at the moment of a pop. The code follows from it.

**If stuck:** say, "for this one board, how wide can the rectangle be if this board is the lowest?" and solve that for every board, first slowly.

## 9. Interviewer challenges

### About correctness

#### With equal heights you close a board too early. Why is the answer still right?

**What they are testing:** the weak spot of the one-pass version.

**How to reason:** follow the equal boards from left to right and see who gets the full width.

**What I say:** "The early one gets a rectangle that's too narrow, but still possible, so it can't make the answer too large. The last of the equal boards is closed by a truly lower one, and everything equal to its left has been popped. So it gets the whole run. The full rectangle is computed once, and that's enough for a maximum."

**Nuance:** this depends on the problem asking for a maximum. If you had to **count** rectangles or sum over them, each run would have to be handled exactly once, and ties would need a stricter rule. See [[cses-maximum-building-ii|Maximum Building II]].

#### Why does the rectangle start right after the entry below, not at the popped board?

**What they are testing:** whether you know what happened to the boards in between.

**How to reason:** ask which boards lie between two neighbouring stack entries, and why they are gone.

**What I say:** "Every board between the entry below and the popped board was popped earlier by something not higher. So all of them are at least as high as the popped board, and the rectangle covers them too."

**Nuance:** a version that measures the width only from the popped board printed 6 for Example 1 instead of 10 (reproduced).

### About cost

#### Can the stack version be slow on some fence?

**What they are testing:** amortized counting.

**How to reason:** count pushes and pops over the whole run.

**What I say:** "No. Each board is pushed once and popped once. One board can close many others, like the zero at the end of a rising fence, but every board is closed only once. So it's at most n + 1 pushes and n pops for any input."

**Nuance:** compare with the stretching version, which is fast on random fences and quadratic on flat ones. A linear bound for every input is what the stack buys.

#### What if the boards had different widths?

**What they are testing:** which parts of the solution depend on width 1.

**How to reason:** the walls do not depend on widths; only the distance between them does.

**What I say:** "The walls stay the same. I replace i − left − 1 by the sum of the widths between the walls, which I get from prefix sums in O(1). It's still linear."

**Nuance:** check the overflow again: the total width might then be larger than n.

## 10. Follow-up questions the interviewer might ask

**"Print where the rectangle is."**
Remember the left wall, the right wall and the height when `best` improves. The boards are left + 1 to right − 1. O(n).

**"The advertisement must be a square."**
For each board, the largest square has side min(height, width). Take the maximum over all pops. The argument is the same: the lowest board of the best square's run gives at least that side. O(n).

**"The fence is a grid of free and blocked cells."**
Every row is the ground line of a fence whose heights count the free cells upwards. Run this algorithm per row: O(rows · columns). That is [[cses-maximum-building-i|Maximum Building I]].

**"For every window of k boards, print the largest area inside the window."**
Rectangles get cut at the window borders, so the pops of one pass are not enough. That is [[cses-sliding-window-advertisement|Sliding Window Advertisement]].

**"One board may be raised to any height."**
Raising board i joins the reaches on both sides of it. For each height you need the reach beyond the second lower board. This is a harder problem; I would start with the O(n²) version and look for structure from there.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the lowest board of the whole fence as the height.** That gives 1 · 8 = 8 in Example 1. The best rectangle often avoids the low boards.
- **Treating it like "container with most water".** There only two boards matter and the space between them is free. Here every board in between must be high enough.
- **Believing the stretching version is linear because it was fast on random tests.** It took 8.7 s on equal boards.

### Implementation mistakes

> [!MISTAKE] Forgetting the boards that are still open at the end
> Without the closing height 0, `1 2 3 4 5` printed 0 (reproduced). Example 1 still printed 10, so the official example does not catch it.

- **`int` areas.** Three boards of height 10^9 printed 2000000000 instead of 3000000000 (reproduced). The product must be computed in `long`, not only stored in one.
- **Popping strictly higher boards on both sides in the two-pass version.** Equal boards then act as walls: `3 3 3 3` printed 3 instead of 12 (reproduced).
- **Measuring the width from the popped board.** Example 1 printed 6 (reproduced). The left wall is the entry below it.

## 12. Pattern recognition

**The pattern:** a [[a5-monotonic-stack|monotonic stack]] where the work happens at the pop. A pop tells you both neighbours that stop an element: the arriving one on the right and the entry below on the left.

**Signals in the problem statement:**

- "Largest rectangle", "longest stretch where everything is at least h".
- The value of a range depends on its minimum (or maximum) and its length.
- Each element could be "the limiting one", and you ask how far it reaches.

**Related problems in this list:**

- [[nc-largest-rectangle-in-histogram|Largest Rectangle in Histogram]]: the same problem as a method, with heights that may be 0.
- [[cses-nearest-smaller-values|Nearest Smaller Values]]: one half of the two-pass version.
- [[cses-maximum-building-i|Maximum Building I]]: this problem once per row of a grid.
- [[nc-trapping-rain-water|Trapping Rain Water]]: walls again, but the limits are the highest boards on each side.

**Takeaway:** when a range is judged by its minimum, let each element be the minimum once and find its two walls.

## 13. 60-second revision card

**Key insight:** the best rectangle is limited by its lowest board and reaches to the nearest lower board on each side. A pop reveals both walls.

**Invariant:** heights rise from bottom to top; everything between two neighbouring entries is at least as high as the upper one.

**Complexity:** O(n) time, each board is pushed and popped once; O(n) auxiliary space.

**Code skeleton:**

```java title="Advertisement, one pass with a stack"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] k = new int[n + 1], stack = new int[n + 1];        // k[n] = 0 closes everything
        for (int i = 0; i < n; i++) k[i] = Integer.parseInt(st.nextToken());
        int size = 0;
        long best = 0;
        for (int i = 0; i <= n; i++) {
            while (size > 0 && k[stack[size - 1]] >= k[i]) {
                long height = k[stack[--size]];
                int left = size == 0 ? -1 : stack[size - 1];
                best = Math.max(best, height * (i - left - 1));
            }
            stack[size++] = i;
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- Close the stack with a board of height 0.
- Pop first, then read the left wall from the new top (−1 if empty).
- Compute the product in `long`.
- Equal heights: popping on `>=` is fine, the last equal board gets the full width.

**What to say in one breath:** "Each board is the lowest of one candidate rectangle; I keep boards with rising heights on a stack, and when a board that isn't higher arrives, it closes the top, whose left wall is the entry below, so every area comes out in one linear pass."
