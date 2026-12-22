---
problemId: cses-josephus-problem-ii
title: Josephus Problem II
source: cses
sourceUrl: https://cses.fi/problemset/task/2163
difficulty: medium
patterns: [sorting-searching, order-statistics, fenwick-tree, sqrt-decomposition]
relatedLessons: [a12-fenwick, a12-segment-trees, a1-arraylist, a5-queue, c1-treemap, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

n children stand in a circle, numbered 1 to n in the order in which they stand. We start at child 1 and go around the circle. Again and again, k children are skipped and the next one leaves. Children who have left are not counted any more. This goes on until nobody is left. Print the numbers in the order in which the children leave.

**Example 1** (the CSES example)

- Input: `7 2`
- Output: `3 6 2 7 5 1 4`
- Why: skip 1 and 2, child 3 leaves. Skip 4 and 5, child 6 leaves. Skip 7 and 1, child 2 leaves. Now 1, 4, 5 and 7 are here. Skip 4 and 5, child 7 leaves, and so on.

**Example 2** (an extra example)

- Input: `7 0`
- Output: `1 2 3 4 5 6 7`
- Why: nobody is skipped, so the children leave in their order.

**What the problem statement guarantees**

- The input is one line with two integers n and k.
- 1 ≤ n ≤ 2 · 10^5 and 0 ≤ k ≤ 10^9.
- The output is n integers: the order of leaving.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Play the game for n = 7 and k = 2 on paper. Rewrite the row of remaining children after every removal.
2. Play it again with k = 1,000,000,000. Find a way to do that by hand.
3. Set a timer for 35 minutes and talk out loud.
4. For every version, count two things: the steps to find the next child, and the steps to remove it.

> [!HINT] Hint 1: a small nudge
> With 7 children left, what is the difference between skipping 2 and skipping 9? Once you see it, you can name the position of the next child among the remaining ones with one calculation. What is still missing is the number of the child at that position.

> [!HINT] Hint 2: the kind of tool you need
> You have a position p and need the p-th child who is still here. Divide the row into groups and remember only how many are still here in each group. Then you can pass a whole group with one step. Now think about groups of different sizes.

> [!HINT] Hint 3: almost the whole plan
> Keep `at`, the number of remaining children before the starting point. Each turn: `at = (at + k) mod (children left)`. The child to remove is number at + 1 among those still here. Find it with a Fenwick tree that holds a 1 for each child still here: go through the block sizes from large to small, and jump over a block if it holds fewer children than you need. Then lower the counts for the removed child.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3 6 2 7 5 1 4` for `7 2` and `1 2 3 4 5 6 7` for `7 0`
- [ ] `7 1000000000` gives `7 5 6 1 3 4 2` at once, not after some seconds
- [ ] I can say which number I take the remainder by, and why that number changes
- [ ] I can say how many steps one turn costs, for finding and for removing

## 3. Interview script: understand the problem (≈3 min)

**Me:** A circle of n children. I skip k, and the next one leaves. So with k = 2, child 3 is the first to leave?

**Interviewer:** Yes.

**Me:** I ask because in some versions "k = 2" means that every second child leaves. Here k counts the skipped ones, so it's every (k + 1)-th. And k = 0 is allowed? Then the children leave in the order 1, 2, 3.

**Interviewer:** Right.

**Me:** Where does the next count start?

**Interviewer:** Right after the child who left.

**Me:** Can k be larger than the number of children?

**Interviewer:** Up to a billion.

**Me:** Then I go around the circle many times, and children are skipped more than once in the same turn. If m children are here, then m skips bring me back to the same place. So only the remainder of k divided by m matters. And m gets smaller with every turn, so the remainder is different every time.

**Interviewer:** Show me that for 7 children.

**Me:** k = 10^9. With 7 children the remainder is 6, so I skip 1 to 6, and 7 leaves. With 6 children the remainder is 4: skip 1, 2, 3, 4, and 5 leaves. With 5 children, 10^9 is a multiple of 5, so the remainder is 0. The next child after 5 leaves at once: that's 6. Good, that can be done by hand. The remaining question is how my program finds "the child 4 places further on" when many places in between are already empty. n is 200,000, I suppose?

**Interviewer:** Yes, and one second.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | n turns, so one turn may cost about log n or √n steps. A turn that costs n steps gives 4 · 10^10 in the worst case. |
| 0 ≤ k ≤ 10^9 | Skipping one by one is impossible: up to n · k = 2 · 10^14 steps. k = 0 is a legal input. |
| k fits in an `int`, and so does n + k | The largest sum in the program is 199,999 + 10^9 = 1,000,199,999, below 2^31 − 1. No `long` needed. |
| Time limit 1 s, memory limit 512 MB | A few arrays of n numbers cost nothing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| k children are skipped, the next one leaves | The step is k, not k − 1. |
| The count goes on right after the child who left | I keep a position from turn to turn. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Children who left are not counted as skipped | "Skipped" can only mean children in the circle. The example confirms it: after 3, 6 and 2, the skipped ones are 4 and 5. |
| A child can be skipped several times in one turn | That follows from k > n being allowed. |

### Edge cases I will keep in mind

- k = 0: nobody is skipped.
- n = 1 with a huge k: the only child leaves.
- k at least as large as the number of children: full laps must drop out, for example `8 5` in the later turns.
- k = 10^9 with a small n: `7 1000000000`.
- n that is not a power of two, such as 5: a jump may point behind the last child.
- n = 200,000: the time limit.

## 4. Think out loud: from first idea to best solution

> "Playing the game with a queue costs k steps per turn. The remainder removes the full laps. Then the position of the next child is one calculation in a list, but the list has to close a gap each time. Smaller gaps come from cutting the list into blocks. Blocks of blocks lead to a tree of counts, which finds and removes a child in log n steps."

### Approach 1: Skip one by one in a queue (too slow)

#### What I say out loud

> "The queue holds the children in the order of the circle, beginning at the starting point. To skip a child, I move it from the front to the back. After k skips, the front child leaves. That's the game as it is described. But it costs k steps per turn, and k can be a billion."

#### Intuition

A [[a5-queue|queue]] turns the circle in front of us, so there is no end and no beginning to think about. For k = 1 this is the best solution, see [[cses-josephus-problem-i|Josephus Problem I]]. Here it is a safe start, and a reference for testing the faster programs.

#### Algorithm

1. Add 1 to n to a queue.
2. While the queue is not empty: k times, move the front child to the back. Then remove the front child and print it.

#### Why it is correct

**Invariant:** at the start of each turn, the queue holds the children who are still here, in the order of the circle, beginning right after the child who left last.

Moving the front child to the back is what "skip" means: its next turn comes after all others. After k skips the front child is the one who has to leave, and behind it the queue continues in the order of the circle.

#### Dry run

`7 2`. States printed by the code, front on the left.

| Queue before | Queue after 2 skips | Removed |
|---|---|---|
| 1 2 3 4 5 6 7 | 3 4 5 6 7 1 2 | 3 |
| 4 5 6 7 1 2 | 6 7 1 2 4 5 | 6 |
| 7 1 2 4 5 | 2 4 5 7 1 | 2 |
| 4 5 7 1 | 7 1 4 5 | 7 |
| 1 4 5 | 5 1 4 | 5 |
| 1 4 | 1 4 | 1: two skips are a full lap |
| 4 | 4 | 4: two full laps |

Prints `3 6 2 7 5 1 4`. In the last two rows all skips are wasted: the queue looks the same as before.

#### Java code

```java title="Approach 1: skip one by one in a queue (only for small n · k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());

        Queue<Integer> circle = new ArrayDeque<>();
        for (int child = 1; child <= n; child++) {
            circle.add(child);
        }
        StringBuilder out = new StringBuilder();
        while (!circle.isEmpty()) {
            skipOneByOne(circle, k);
            out.append(circle.remove()).append(' ');
        }
        System.out.println(out);
    }

    /** Sends the next k children to the back, one at a time. */
    static void skipOneByOne(Queue<Integer> circle, int k) {
        for (int i = 0; i < k; i++) {
            circle.add(circle.remove());
        }
    }
}
```

#### Time complexity

**O(n · k)**: k skips in each of the n turns. At the limits that is 2 · 10^14 steps, which would take days. Even the official test `7 1000000000`, with seven children, took this program about 19 seconds.

#### Space complexity

**O(n)**: the queue.

#### The bridge to the next approach

> "Full laps change nothing, so k modulo the number of children left is enough. That saves the case with seven children. Does it save the large case? With 200,000 children left, the remainder can be anything up to 199,999. On average I'd still skip about half of the remaining children in each turn. For k = 10^9 I counted 9,983,906,092 skips after taking the remainder. That's 10 billion. So the remainder is necessary, but skipping one by one is still too slow. I need to jump to the right child in one step. In an array, a jump is an addition to the index."

### Approach 2: Remove by index from a list (too slow)

For n = 200,000 it took between 1.0 and 2.0 s here. The limit is 1 s.

#### What I say out loud

> "I keep the children in an ArrayList and an index `at` where the counting starts. The child to remove is at `(at + k) % size`. After the removal, the next child has moved into the same index, so `at` is already right for the next turn. Finding is O(1). Removing is O(n), because everyone behind the gap moves. But it's a block copy, so I would measure it before I call it hopeless."

#### Intuition

The index in the list is the position among the children who are still here. So skipping k children is adding k. If the sum runs over the end, the remainder brings it back, and it removes all full laps at the same time.

```text
7 2, second turn: 3 has left, the count starts at index 2

index      0  1  2  3  4  5
circle     1  2  4  5  6  7
                 ^     ^
                 at    (2 + 2) % 6 = 4: child 6 leaves
```

Notice that the divisor is the size of the list now, not n. It falls by one every turn.

#### Algorithm

1. Fill a list with 1 to n. `at = 0`.
2. While the list is not empty: `at = (at + k) % size`. Remove the element at `at` and print it.

#### Why it is correct

**Invariant:** at the start of each turn, the list holds the children who are still here in increasing order, and `at` is the index where the counting starts. (If `at` equals the size, the counting starts at index 0.)

- With m children in the list, going one child further is adding 1 modulo m. So k skips lead from `at` to `(at + k) % m`, and the child there leaves.
- After the removal, the child that followed is at the same index. If the last one was removed, `at` equals the new size, which is 0 modulo that size. The next calculation takes the remainder anyway.

#### Dry run

`7 2`. States printed by the code.

| circle | (at + k) % size | Removed |
|---|---|---|
| 1 2 3 4 5 6 7 | (0 + 2) % 7 = 2 | 3 |
| 1 2 4 5 6 7 | (2 + 2) % 6 = 4 | 6 |
| 1 2 4 5 7 | (4 + 2) % 5 = 1 | 2 |
| 1 4 5 7 | (1 + 2) % 4 = 3 | 7 |
| 1 4 5 | (3 + 2) % 3 = 2 | 5 |
| 1 4 | (2 + 2) % 2 = 0 | 1 |
| 4 | (0 + 2) % 1 = 0 | 4 |

Prints `3 6 2 7 5 1 4`. After child 7 left, `at` was 3 in a list of 3 children. The next remainder repaired it.

#### Java code

```java title="Approach 2: remove by index from a list (O(n²), only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());

        List<Integer> circle = new ArrayList<>();
        for (int child = 1; child <= n; child++) {
            circle.add(child);
        }
        StringBuilder out = new StringBuilder();
        int at = 0;                              // index where the counting starts
        while (!circle.isEmpty()) {
            at = (at + k) % circle.size();       // at + k <= 1,000,199,999: fits in an int
            out.append(circle.remove(at)).append(' ');   // the next child slides into index at
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n²)**: each of the n removals moves all children behind the gap. The number of moves depends on k. I counted them for n = 200,000 and measured the whole program (median of five runs, OpenJDK 17 on a laptop that was busy with other work):

| k | Moved elements | Time |
|---|---|---|
| 0 | 19,999,900,000 | 1.96 s |
| 1 | 13,333,134,736 | 1.33 s |
| 1,000,000,000 | 9,997,424,858 | 1.01 s |

By the rough guide of 10^8 simple operations per second, 10^10 moves would need 100 seconds. The guide is far off here, because `ArrayList.remove` calls `System.arraycopy`, which copies many elements at once. So this program is not hopeless. It is at the limit or up to twice over it, and that depends on the machine. I would not hand it in. (k = 0 is the worst case: always the first child leaves, and everyone else moves.)

#### Space complexity

**O(n)**: the list with n `Integer` objects.

#### The bridge to the next approach

> "Finding the child is one step now, and removing it costs up to n moves. In the queue it was the other way around. I'd like both to be cheap. The moves are expensive because the list is one long piece. If I cut it into pieces of a few hundred children, a gap only affects its own piece. But then the pieces get different lengths, and the index of a child in the whole row is not known directly. So I store the length of each piece, and I can pass a whole piece by subtracting its length."

### Approach 3: Blocks of about √n children

#### What I say out loud

> "I cut the row into blocks of about √n children, for the largest n that is 448 blocks of up to 447. For every block I know how many children it still has. To find the child at position `at`, I pass blocks as long as the position lies behind them, and subtract their sizes. Then I'm in the right block, and I remove the child there by moving at most 446 others. So a turn costs at most about 900 steps."

#### Intuition

This is called **square root decomposition**. Two costs work against each other: many short blocks make the search long, few long blocks make the removal long. If a block has w children, there are n/w blocks. The sum n/w + w is smallest when both parts are equal, at w = √n.

```text
7 2, second turn (3 has left), at = 4, blocks of width 2

block      0         1        2         3
children   [1 2]     [4]      [5 6]     [7]
size       2         1        2         1
j          4 - 2 =   2 - 1 =  1         j = 1 is inside: child 6
```

`j` is the position counted from the start of the current block. It is inside the block as soon as j < size.

#### Algorithm

1. Choose `width = √n`, rounded down. Fill the blocks with 1 to n and store their sizes.
2. In each turn with `left` children: `at = (at + k) % left`, then `b = 0`, `j = at`.
3. While `j ≥ size[b]`: subtract `size[b]` from `j` and go to the next block.
4. Print `block[b][j]`. Move the children behind it in this block one place forward, and lower `size[b]` by 1.

#### Why it is correct

- **`at` is the same number as in Approach 2:** how many remaining children stand before the one we want. The blocks written one after the other are the list of Approach 2.
- **Step 3 finds the right child.** If `j ≥ size[b]`, the child is not in block b, and `size[b]` of the children before it are. An empty block has size 0, so it is always passed.
- **It ends in a real block.** `at < left`, and the sizes add up to `left`. So the search stops before the blocks run out.
- **Removing keeps the order** within the block, and does not touch other blocks.

#### Dry run

`7 2`: width 2, four blocks. States printed by the code.

| Blocks | left | at | Blocks passed | Found | Removed |
|---|---|---|---|---|---|
| [1 2] [3 4] [5 6] [7] | 7 | 2 | 0 | block 1, j = 0 | 3 |
| [1 2] [4] [5 6] [7] | 6 | 4 | 0, 1 | block 2, j = 1 | 6 |
| [1 2] [4] [5] [7] | 5 | 1 | none | block 0, j = 1 | 2 |
| [1] [4] [5] [7] | 4 | 3 | 0, 1, 2 | block 3, j = 0 | 7 |
| [1] [4] [5] [ ] | 3 | 2 | 0, 1 | block 2, j = 0 | 5 |
| [1] [4] [ ] [ ] | 2 | 0 | none | block 0, j = 0 | 1 |
| [ ] [4] [ ] [ ] | 1 | 0 | 0 (empty) | block 1, j = 0 | 4 |

Prints `3 6 2 7 5 1 4`.

#### Java code

```java title="Approach 3: blocks of about √n children"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());

        int width = (int) Math.sqrt(n);          // children per block at the start
        int blocks = (n + width - 1) / width;    // rounded up: the last block may be shorter
        int[][] block = new int[blocks][];
        int[] size = new int[blocks];            // how many children block b still has
        for (int b = 0; b < blocks; b++) {
            size[b] = Math.min(width, n - b * width);
            block[b] = new int[size[b]];
            for (int j = 0; j < size[b]; j++) {
                block[b][j] = b * width + j + 1;
            }
        }
        StringBuilder out = new StringBuilder();
        int at = 0;                              // how many remaining children stand before the start
        for (int left = n; left > 0; left--) {
            at = (at + k) % left;
            int b = 0, j = at;
            while (j >= size[b]) {               // not in this block: pass all of it in one step
                j -= size[b];
                b++;
            }
            out.append(block[b][j]).append(' ');
            size[b]--;
            System.arraycopy(block[b], j + 1, block[b], j, size[b] - j);   // close the gap in this block
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n · √n).** With w = √n, a turn looks at up to about √n sizes and moves fewer than √n children. For n = 200,000 I counted 44,842,784 looks at a size. This number is the same for every k: a child never changes its block, so finding child c costs a fixed number of looks. The moves within the blocks were 44,575,552 for k = 0, the most of the ten values of k I tried, and 22,313,926 for k = 10^9. So it's below 10^8 steps in total, and it fits.

#### Space complexity

**O(n)**: all blocks together have n places, plus about √n sizes. No objects per child.

#### The bridge to the next approach

> "This passes, and it is a fine answer. But look at the search: in the last block I have passed 447 sizes one after the other. That's the same problem again, one level higher: a long row that I go through step by step. So I do the same trick again: group the blocks, and remember the count of each group. And again, until one group covers everything. With groups that double in size, I need about 18 levels for 200,000 children, and one look per level. Then I also don't need to move children at all: a child who leaves is a count that goes down by one on each level. A structure that stores counts for blocks of sizes 1, 2, 4, 8, … in one array is a Fenwick tree."

### Approach 4: Find the child by counts in a Fenwick tree (recommended)

#### What I say out loud

> "I put a 1 for each child who is still here and a 0 for each who has left. The child I want is the one where the sum of the ones reaches `at + 1`. A Fenwick tree stores sums of blocks whose lengths are powers of two. I go from the largest block to the smallest. If a block holds fewer ones than I need, I jump over it and subtract its count. After about 18 looks I stand right before my child. Then I lower the counts of the blocks that contain it. Both parts are O(log n)."

#### Intuition

A [[a12-fenwick|Fenwick tree]] is one array. `tree[i]` stores the count for a block that ends at i. The length of the block is the lowest 1-bit of i, in Java `i & -i`. For 7 children:

```text
child        1    2    3    4    5    6    7
tree[4]     [        4         ]
tree[2]     [   2    ]
tree[6]                         [   2    ]
tree[odd]   [ 1 ]     [ 1 ]     [ 1 ]     [ 1 ]
```

At the start everyone is here, so each count equals the length of its block.

**Finding child number `rank`.** `before` says how many places we have jumped over. We try the jumps 4, 2, 1. The block that ends at `before + step` begins right after `before`, so the blocks fit together without a gap. Here is the second turn of `7 2`. Child 3 has left, and we look for number 5 of the six who are still here:

```text
here         1    2    .    4    5    6    7

step 4   tree[4] = 3 < 5     jump over 1..4, 5 - 3 = 2 to go
step 2   tree[6] = 2         not fewer than 2: the child is in 5..6, stay
step 1   tree[5] = 1 < 2     jump over 5, 2 - 1 = 1 to go
answer   before + 1 = 6
```

Notice the comparison. We jump only if the block holds *fewer* than `rank`. If it holds exactly `rank`, our child is the last one of that block, so we must not jump over it.

#### Algorithm

1. `tree[i] = i & -i` for all i: everyone is here.
2. For `left` from n down to 1: `at = (at + k) % left`, and look for number `rank = at + 1`.
3. **Find:** `before = 0`. For `step` = largest power of two ≤ n, then half of it, down to 1: if `before + step ≤ n` and `tree[before + step] < rank`, subtract this count from `rank` and add `step` to `before`. The child is `before + 1`.
4. **Remove:** starting at the child, lower `tree[i]` by 1 and go on with `i += i & -i`, until i > n.

#### Why it is correct

**`at`** is the number of remaining children before the one we want, exactly as in Approach 2. So the child is number `at + 1`.

**The search.** Two facts stay true after every step:

- Exactly (original rank − current `rank`) children who are still here stand in the places 1 to `before`, and `rank` is at least 1. So our child stands behind `before`.
- Before a step is tried, our child stands at most at place `before + 2 · step`. After a jump or a stay, only half of this range is left.

At the start, the range is everything: twice the largest power of two is more than n. If the block of length `step` behind `before` has fewer children than `rank`, our child is behind it, so we jump. Otherwise it is inside, so we stay. After step 1 only one place is left: `before + 1`.

**Why `tree[before + step]` is the right block.** All jumps so far were longer than `step`, so `before` is a multiple of `2 · step`. Then the lowest 1-bit of `before + step` is `step`, and `tree[before + step]` counts exactly the places `before + 1` to `before + step`.

**The removal** lowers all blocks that contain the child, and only those. That is the normal update of a Fenwick tree.

**The 20-second version to say to the interviewer:**

> "After the remainder, I need the p-th child who is still here. The tree stores how many are here in blocks of powers of two. From the largest block down, I jump over a block if it has fewer children than I need. That halves the range each time, so it's log n for finding. Removing lowers at most log n counts. In total O(n log n), whatever k is."

#### Dry run

`7 2`. States printed by the code. The search tries the jumps 4, 2, 1. "+4" means a jump, "stay" means none.

| tree[1..7] | left | at | rank | Jumps 4, 2, 1 | Child | Counts lowered |
|---|---|---|---|---|---|---|
| 1 2 1 4 1 2 1 | 7 | 2 | 3 | stay (4), +2 (2 < 3), stay (1) | 3 | tree[3], tree[4] |
| 1 2 0 3 1 2 1 | 6 | 4 | 5 | +4 (3 < 5), stay (2), +1 (1 < 2) | 6 | tree[6] |
| 1 2 0 3 1 1 1 | 5 | 1 | 2 | stay (3), stay (2), +1 (1 < 2) | 2 | tree[2], tree[4] |
| 1 1 0 2 1 1 1 | 4 | 3 | 4 | +4 (2 < 4), +2 (1 < 2), stay (1) | 7 | tree[7] |
| 1 1 0 2 1 1 0 | 3 | 2 | 3 | +4 (2 < 3), stay (1), stay (1) | 5 | tree[5], tree[6] |
| 1 1 0 2 0 0 0 | 2 | 0 | 1 | stay (2), stay (1), stay (1) | 1 | tree[1], tree[2], tree[4] |
| 0 0 0 1 0 0 0 | 1 | 0 | 1 | stay (1), +2 (0 < 1), +1 (0 < 1) | 4 | tree[4] |

Prints `3 6 2 7 5 1 4`. The number in brackets is the count of the block that is tried. In the last row, the places 1 to 3 are empty. They are passed with two jumps, not three steps.

#### Java code

```java title="Approach 4: find the child by counts in a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());

        int[] tree = new int[n + 1];             // tree[i]: children still here among the (i & -i) up to i
        for (int i = 1; i <= n; i++) {
            tree[i] = i & -i;                    // at the start everyone is here
        }
        StringBuilder out = new StringBuilder();
        int at = 0;                              // how many remaining children stand before the start
        for (int left = n; left > 0; left--) {
            at = (at + k) % left;                // at + k <= 1,000,199,999: fits in an int
            int child = find(tree, at + 1);      // index at means: number at + 1 from the left
            out.append(child).append(' ');
            for (int i = child; i <= n; i += i & -i) {
                tree[i]--;                       // every block that contains the child
            }
        }
        System.out.println(out);
    }

    /** The child who is number "rank" (from 1) among the children still here. */
    static int find(int[] tree, int rank) {
        int n = tree.length - 1;
        int before = 0;                          // children 1..before all stand before the answer
        for (int step = Integer.highestOneBit(n); step > 0; step >>= 1) {
            int end = before + step;
            if (end <= n && tree[end] < rank) {  // too few in this block: the answer is behind it
                before = end;
                rank -= tree[end];
            }
        }
        return before + 1;
    }
}
```

#### Time complexity

**O(n log n)** for every k. Finding takes one look per power of two up to n: 18 for n = 200,000, so 3,600,000 in total. Removing lowered 1,856,000 counts in total. Both numbers are the same for all k, because in the end each child is found once and removed once. That is far below 10^8.

Filling the tree is O(n), since `i & -i` gives each start value directly.

#### Space complexity

**O(n)**: one `int` array of n + 1 numbers, 0.8 MB at the largest n.

## 5. Comparison table

n is the number of children, k the number of children skipped per turn.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Queue, one by one | O(n · k) | O(n · k), up to 2 · 10^14 | O(n) |
| 2. List with index | O(n²) moves, as block copies | O(n²); 1.0 to 2.0 s measured at n = 200,000 | O(n) |
| 3. Blocks of √n | O(n · √n) | O(n · √n), below 10^8 steps counted | O(n) |
| 4. Fenwick tree | O(n log n) | O(n log n), about 5.5 · 10^6 steps counted | O(n) |

None of the programs uses random choices, and there is no "typical" input. So the first two columns agree in order of growth.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Queue | Follows the statement; no index | Useless for large k | Tiny inputs, and as a check for the others |
| 2. List | Four lines; shows the remainder | Over the time limit here | n up to some 10^4 |
| 3. Blocks | Easy to derive without knowing a tree | More lines than the tree; several small details | When the Fenwick search does not come to mind |
| 4. Fenwick tree | Fast for all k; short; one array | The search from large to small steps has to be known or derived | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. Say Approach 2 first, because it contains the formula for the position. The tree then replaces only two things: "get the element at index `at`" and "remove it".

**Is it optimal?** It is close to it. Printing n numbers needs at least about n steps, and this needs n log n. I don't know a linear method for general k, and I would not claim that none exists. For k = 1 there is one: the queue of [[cses-josephus-problem-i|Josephus Problem I]].

**When another is better in practice:** at n = 200,000 the blocks and the tree both finish in about 0.1 s here, and most of that is the start of the Java machine. So blocks are not a bad answer. If the row also had to accept new children in the middle, blocks would even be the easier structure, since a block can grow.

**A segment tree** also works: each node stores the number of children in its range, and the search goes down from the root, left if the left part has enough children, otherwise right. (See [[a12-segment-trees|Segment Trees]].) It has the same cost, needs about twice the memory or more, and is longer. Use it if you know it better.

**Where to stop:** at the Fenwick tree.

## 7. Interview script: code it and test it

### What I say while coding

> "`at` counts from 0, `rank` counts from 1. I convert at exactly one place: `find(tree, at + 1)`."

> "The remainder is by `left`, the number of children at this moment. Not by n."

> "`at + k` is at most 1,000,199,999, so `int` is enough. If k could be anything up to the `int` limit, I would take k modulo `left` first, or use `long`."

> "In `find` I check `end <= n` before I read the tree. n is usually not a power of two, so a jump can point behind the array."

> "The comparison is strictly less. If the block has exactly as many as I need, my child is in it."

### Testing out loud

**`7 2` (normal case):** traced in section 4. Prints `3 6 2 7 5 1 4`.

**`7 0`, nobody is skipped:** `at` is (0 + 0) % left = 0 in every turn, so the rank is always 1: the first child who is still here. Prints `1 2 3 4 5 6 7`.

**`1 1000000000`, one child:** `left` = 1, `at` = 10^9 % 1 = 0, rank 1. The only step is 1, and `tree[1]` = 1 is not less than 1, so we stay: child 1. Prints `1`.

**`8 5`, k gets larger than the number of children:** from the turn with 5 children on, the remainder removes at least one full lap.

| left | (at + k) % left | rank | Child |
|---|---|---|---|
| 8 | (0 + 5) % 8 = 5 | 6 | 6 |
| 7 | (5 + 5) % 7 = 3 | 4 | 4 |
| 6 | (3 + 5) % 6 = 2 | 3 | 3 |
| 5 | (2 + 5) % 5 = 2 | 3 | 5 |
| 4 | (2 + 5) % 4 = 3 | 4 | 8 |
| 3 | (3 + 5) % 3 = 2 | 3 | 7 |
| 2 | (2 + 5) % 2 = 1 | 2 | 2 |
| 1 | (1 + 5) % 1 = 0 | 1 | 1 |

Prints `6 4 3 5 8 7 2 1`.

**`7 1000000000`, a huge k:**

| left | (at + k) % left | rank | Child |
|---|---|---|---|
| 7 | (0 + 10^9) % 7 = 6 | 7 | 7 |
| 6 | (6 + 10^9) % 6 = 4 | 5 | 5 |
| 5 | (4 + 10^9) % 5 = 4 | 5 | 6 |
| 4 | (4 + 10^9) % 4 = 0 | 1 | 1 |
| 3 | (0 + 10^9) % 3 = 1 | 2 | 3 |
| 2 | (1 + 10^9) % 2 = 1 | 2 | 4 |
| 1 | (1 + 10^9) % 1 = 0 | 1 | 2 |

Prints `7 5 6 1 3 4 2`, the expected output of an official test.

**`5 2`, n is not a power of two:** in the third turn the children 2, 4 and 5 are left, and the rank is 3. Step 4: `tree[4]` = 2 < 3, jump, 1 to go. Step 2 points to place 6, behind the last child, so it is not tried. Step 1: `tree[5]` = 1, stay. Child 5. The whole output is `3 1 5 2 4`.

**`200000 1000000000`, the largest input:** the output starts with 1, 5002 and ends with 163999. It takes 3,600,000 looks for finding, as for every k.

**Official tests:** all four programs print the expected output on the 10 official tests stored with this site. Approach 1 needs 3 seconds for `1 1000000000` and 19 seconds for `7 1000000000`. The stored tests have at most 7 children, so I tested the large sizes against a second program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | k skipped or every k-th, k = 0, k larger than n |
| Remainder | 4 min | Full laps drop out; the divisor is the number of children left |
| List version | 5 min | The formula for the position, and the cost of `remove` |
| Towards counts | 8 min | Two costs, find and remove; blocks; then blocks of all sizes |
| Code | 10 min | Fill, find, lower |
| Test | 6 min | `7 2` with the tree, k = 0, n = 5 |
| Follow-ups | 9 min | Different k per turn, last child, other direction |

The hard part is the search in the tree. If you do not remember it, write the blocks for n = 7 on paper and ask: "which block can I pass with one look?" If that does not work either, code the blocks of √n. A finished O(n √n) program is better than half a tree.

## 9. Interviewer challenges

### About the data structure

#### Java has TreeSet, an ordered set. Why don't you use it?

**What they are testing:** whether you know what an ordered set can answer, and what it cannot.

**How to reason:** separate two kinds of questions: "which element comes next after this value?" and "which element is at this position?"

**What I say:** "`TreeSet` answers the first kind in O(log n): `higher`, `floor`, `first`. I need the second kind: the element at position p. There is no method for that, because the nodes of the tree don't know how many elements are below them. I could walk p elements with an iterator, but then I'm back at skipping one by one. The structure I need is an ordered set with counts. It's called an order statistics tree. For the fixed numbers 1 to n, a Fenwick tree with zeros and ones does the same job."

**Nuance:** `headSet(x).size()` looks like the opposite question, "how many are smaller than x?". It compiles and is right, but in OpenJDK the size of such a view is found by counting its elements one by one, so it is O(n). (See [[c1-treemap|TreeMap]].)

#### You could also do a binary search over prefix sums. What is the difference?

**What they are testing:** whether you understand why the search in the tree saves a factor log n.

**How to reason:** count the looks into the tree for one search.

**What I say:** "A binary search tries about 18 places, and each prefix sum adds up to 18 blocks. That's O(log² n), in total about 200,000 · 324 = 6.5 · 10^7 steps at most, which would still pass. The jump search does the same halving, but it keeps the sum of what it has passed. So each step needs one new block, not a whole prefix sum."

**Nuance:** if you are not sure about the jump search, the binary search is a good fallback: it uses only the two standard methods of the tree.

### About the cost and the numbers

#### Why can you take the remainder by the children left, and not once by n at the start?

**What they are testing:** whether the remainder is understood or copied.

**How to reason:** say what a full lap is in the turn you look at.

**What I say:** "A full lap has as many skips as there are children now. With 6 children left, I may drop multiples of 6, not of 7. Taking k modulo n at the start would change the later turns. For `7 1000000000` it turns k into 6. The second turn would then use 6 modulo 6, which is 0, but the right value is 10^9 modulo 6, which is 4."

**Nuance:** with this mistake the program prints `7 1 3 6 2 4 5` instead of `7 5 6 1 3 4 2`, but it passes the example `7 2`, because there k < n and nothing changes.

#### Your list version is O(n²). You measured one second. Would you submit it?

**What they are testing:** judgement about constants, and honesty about measurements.

**How to reason:** separate the order of growth from the speed of one step, and look at the worst input.

**What I say:** "O(n²) here means block copies, which are very fast, so 10^10 moves take about a second and not a hundred. But my worst case is k = 0 with 2 seconds, and I don't know the judge's machine. The tree does the same with about 5 million steps. I would only keep the list if n were ten times smaller, because then the copies cost a hundredth."

**Nuance:** the time for k = 0 could be saved by storing the list backwards, but then another k becomes the bad one. Repairing single inputs does not change the growth.

## 10. Follow-up questions the interviewer might ask

**"Each turn has its own k."**
Nothing changes: `at = (at + k_i) % left`. The tree never knew k. O(n log n).

**"Who is the last child?"**
You don't need the tree. Think backwards: with one child, the position is 0. If the circle had one more child, the position was `(pos + k + 1) % size`. Repeat for size = 2, 3, …, n, and add 1 at the end. O(n) time, O(1) space. For `7 2` this gives 4.

**"We count in the other direction."**
Now the next child is the one before the gap, at index `at − 1`. So the position is `(at − 1 − k)` modulo `left`, starting with `at = 1`. In Java use `Math.floorMod`, because `%` can give negative results. O(n log n).

**"A child who left may come back to its old place."**
Raise the counts of its blocks by 1, which is the removal with the opposite sign: O(log n). If the child stands before the starting point, `at` must grow by 1 as well.

**"New children join between two others."**
A Fenwick tree has fixed places, so it does not fit. Use blocks of about √n children in which you can insert, or a balanced tree that stores the size of each subtree: O(√n) or O(log n) per change.

**"n is 10^9, k is 1, and I ask only for the m-th child to leave."**
No array of n counts is possible. For k = 1 the laps have a regular form, and O(log n) per question is enough. See [[cses-josephus-queries|Josephus Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading k as "every k-th child".** Here k children are skipped. With k − 1 in place of k, `7 2` prints `2 4 6 1 5 3 7`, which is the answer for k = 1 (verified).
- **Believing that the remainder alone makes the queue fast.** It still needs about n²/4 skips, 10 billion for n = 200,000 and k = 10^9.
- **Looking for "the k-th element" in `TreeSet`.** It has no such method, and counting with an iterator costs O(n).

### Implementation mistakes

> [!MISTAKE] Taking k modulo n once, at the start
> A full lap has as many steps as there are children now, and that number changes. With `k %= n` before the loop, `7 1000000000` prints `7 1 3 6 2 4 5` instead of `7 5 6 1 3 4 2` (verified). The example `7 2` still passes.

- **Using n as the divisor in every turn.** For `7 2`, `at` becomes 6 when only 5 children are left. The list version ends with an `IndexOutOfBoundsException` (verified).
- **Jumping if the block has exactly as many as needed.** With `<=` instead of `<`, the search passes its own child. `7 2` prints `4 7 3 8 6 2 5`, with a child 8 who does not exist (verified).
- **Mixing up position and rank.** With `find(tree, at)`, `7 2` prints `2 5 1 6 4 1 3`: child 1 leaves twice (verified).
- **No check of `end <= n`.** For `7 2` nothing happens, because the jumps 4, 2, 1 never point beyond 7. For `5 2` the program ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Lowering only one count.** If only `tree[child]` is lowered and not the blocks above it, `7 2` prints `3 5 2 4 4 1 2` (verified).
- **In the block version, `j > size[b]` instead of `j >= size[b]`.** Position 2 in a block of size 2 does not exist: `ArrayIndexOutOfBoundsException` for `7 2` (verified).

## 12. Pattern recognition

**The pattern:** a row from which elements disappear, and the question "which one is at position p now?" Store counts, not positions. Then find the element by going down through blocks of counts. This is called an order statistics query.

**Signals in the problem statement:**

- Elements are removed, and later steps count only the remaining ones.
- You need the p-th smallest or p-th remaining element, again and again.
- Finding is cheap and removing is expensive, or the other way around.

**Related problems in this list:**

- [[cses-josephus-problem-i|Josephus Problem I]]: k = 1, where a queue is enough.
- [[cses-list-removals|List Removals]]: the same find and remove, with given positions.
- [[cses-salary-queries|Salary Queries]]: counts in a tree, asked in the other direction: how many values are in a range?
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: finding by position in a search tree, and subtree sizes as the follow-up.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree in its basic form.

**Takeaway:** if removing changes all positions, do not store positions. Store how many are left in blocks, and let the position lead you to the element.

## 13. 60-second revision card

**Key insight:** the next child is number `(at + k) mod left` among those still here, counted from 0. Finding an element by its position while others disappear is a search over counts.

**Invariant:** `at` is the number of remaining children before the starting point. `tree[i]` counts the remaining children in the block of length `i & -i` that ends at i.

**Complexity:** O(n log n) time for every k, O(n) space. List: O(n²) moves. Blocks: O(n · √n).

**Code skeleton:**

```java title="Josephus Problem II, Fenwick tree"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // two numbers: Scanner is fast enough
        int n = in.nextInt(), k = in.nextInt(), at = 0;
        int[] tree = new int[n + 1];
        for (int i = 1; i <= n; i++) tree[i] = i & -i;
        StringBuilder out = new StringBuilder();
        for (int left = n; left > 0; left--) {
            at = (at + k) % left;
            int child = find(tree, at + 1);
            out.append(child).append(' ');
            for (int i = child; i <= n; i += i & -i) tree[i]--;
        }
        System.out.println(out);
    }

    static int find(int[] tree, int rank) {
        int before = 0;
        for (int step = Integer.highestOneBit(tree.length - 1); step > 0; step >>= 1) {
            if (before + step < tree.length && tree[before + step] < rank) {
                before += step;
                rank -= tree[before];
            }
        }
        return before + 1;
    }
}
```

**Main traps:**

- The divisor is the number of children left, not n.
- Jump only if the block has fewer children than you need.
- `at` counts from 0, the rank from 1.
- Check that the jump stays within the array.

**What to say in one breath:** "k skips move the position by k, modulo the number of children left. So each turn asks for the p-th child who is still here. I keep a Fenwick tree of ones and zeros. I find the p-th one by jumping over blocks from large to small, and I remove it by lowering the counts of its blocks. That's log n for each of the n children, whatever k is."
