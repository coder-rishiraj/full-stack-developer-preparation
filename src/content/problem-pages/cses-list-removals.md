---
problemId: cses-list-removals
title: List Removals
source: cses
sourceUrl: https://cses.fi/problemset/task/1749
difficulty: medium
patterns: [range-queries, order-statistics, fenwick-tree, sqrt-decomposition]
relatedLessons: [a12-fenwick, a12-segment-trees, a3-binary-search, a13-powers-of-two, a1-arraylist, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a list of n integers. Then you get n positions. For each position, take the element that stands there **now**, print it, and remove it from the list. The elements behind it move up by one. So the same position can mean a different element each time. After n removals the list is empty.

**Example 1** (the CSES example)

```text
Input                 Output
5                     1 2 2 6 4
2 6 1 4 2
3 1 3 1 1
```

The list changes like this: `[2, 6, 1, 4, 2]`, position 3 is the 1. Then `[2, 6, 4, 2]`, position 1 is the 2. Then `[6, 4, 2]`, position 3 is the other 2. Then `[6, 4]`, position 1 is the 6. The 4 is left for the end.

**Example 2** (an extra example)

- Input: `8`, then the list `10 20 30 40 50 60 70 80`, then the positions `2 2 2 4 1 3 1 1`
- Output: `20 30 40 70 10 80 50 60`
- Why: position 2 is asked three times. It is the 20 first, then the 30, then the 40, because the list closes up after each removal. After that, `[10, 50, 60, 70, 80]` is left, and position 4 is the 70.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for each element.
- 1 ≤ p_i ≤ n − i + 1. Before removal number i, there are n − i + 1 elements, so every position exists.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A correct program takes three minutes. The question is what it costs to find "the element at position p" in a list that keeps losing elements.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. How many elements move if position 1 is removed every time, for n = 200,000?
3. Try to do it without moving anything. What becomes slow now?
4. Decide which numbers you would store, so that you can find the element faster. Each removal has to update them too.
5. Test with both examples, with n = 1, and with a length that is not a power of two.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Leave every element where it was at the start, and only mark it as removed. Then "position p" becomes a new question: where is the p-th element without a mark?

> [!HINT] Hint 2: the kind of tool you need
> Counts let you skip. If you know that only 3 elements are left in the first half and you need number 5, you don't have to look into the first half at all. Which structure stores counts for many blocks, and can change one of the elements quickly?

> [!HINT] Hint 3: almost the whole plan
> Use a Fenwick tree with a 1 for each element that is still there and a 0 for each removed one. To find number p, try block sizes from the largest power of two down to 1. If the next block holds fewer than p ones, jump over it and subtract its count from p. Otherwise stay. The element is right behind the last jump. Then lower the counts of all blocks that contain it.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1 2 2 6 4
- [ ] Always removing position 1 gives the list in its own order
- [ ] Always removing the last position gives the list backwards
- [ ] n = 1 works
- [ ] I know how many steps one removal takes for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** The positions refer to the list as it is at that moment, not to the original list. Is that right?

**Interviewer:** Yes. Look at the example: position 1 is asked three times, and it gives three different elements.

**Me:** Let me write down Example 1 twice: once as the list really looks, and once with every element on its old place.

```text
          the list closes up          every element keeps its place
start     2  6  1  4  2               2  6  1  4  2
p = 3     2  6  4  2                  2  6  .  4  2
p = 1     6  4  2                     .  6  .  4  2
p = 3     6  4                        .  6  .  4  .
p = 1     4                           .  .  .  4  .
p = 1     (empty)                     .  .  .  .  .
```

**Me:** On the left, finding is easy: position 3 is index 3. But the elements have to move. On the right nothing moves, but I have to count: the third element that is still there. In the third row, that is on place 5.

**Interviewer:** Which one do you prefer?

**Me:** On the right, I only need to know counts. That looks easier to speed up than moving. I'd call the fixed numbers on the right **places** and the changing numbers **positions**, so that I don't mix them up. One more question: are all positions known at the start, or do I have to answer each one before I see the next?

**Interviewer:** They are all in the input. But I'd like a solution that doesn't depend on it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | n² / 2 = 2 · 10^10 moves or looks are too many. One removal may cost some hundred steps at most. |
| Exactly n removals | Every element is removed once. This helps to count the total work. |
| 1 ≤ p_i ≤ n − i + 1 | The element always exists. My search needs no "not found" case. |
| x_i ≤ 10^9 | The values fit in an `int`. They are only printed, never added. |
| Time limit 1 s, 512 MB | A few arrays with n numbers are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A position counts in the current list | I must translate a position into a place, again for each removal. |
| Nothing is ever inserted | The places can stay fixed from start to end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Values may repeat | Example 1 has two 2s. I work with places and never search for a value. |
| The answers go on one line, separated by spaces | The example shows it. |

### Edge cases I will keep in mind

- One element.
- Position 1 every time.
- The last position every time.
- A length that is not a power of two, starting with the last position.
- All values equal.
- The largest value, 10^9.

## 4. Think out loud: from first idea to best solution

> "I can mark removed elements and count my way to the p-th one that is left. Or I can close the gap each time, so that I find it at once. Both cost up to n steps per removal. With counts for blocks, I can skip whole groups. And with counts for blocks of the sizes 1, 2, 4, 8 and so on, I need only about 18 looks."

### Approach 1: Mark removed elements and walk (too slow)

#### What I say out loud

> "Every element stays on its place. I keep a mark for each removed one. To find position p, I walk from the left and count only the elements without a mark. When I have counted p of them, I'm there."

#### Intuition

It is the right side of my drawing from the clarification. This is the third removal of Example 1, with p = 3:

```text
place         1    2    3    4    5
element       .    6    .    4    2
count              1         2    3   <- this is number 3
```

Notice that I walk over the marks as well. A place costs one look, whether it is empty or not.

#### Algorithm

1. Read the list into the places 1 to n. No place has a mark.
2. For each position p: go from place to place. For each one without a mark, lower p by 1. Stop when p is 0.
3. Mark this place, and add its element to the output.

#### Why it is correct

The elements that are still there keep their order, since nothing moves. So the element at position p of the current list is the p-th place without a mark. The walk counts exactly these places from the left. It stops on a place without a mark, because only such a place lowers p.

#### Dry run

Example 1. A dot is a removed element.

| Places 1–5 | p | Walk ends on place | Places looked at | Removed |
|---|---|---|---|---|
| 2 6 1 4 2 | 3 | 3 | 3 | 1 |
| 2 6 . 4 2 | 1 | 1 | 1 | 2 |
| . 6 . 4 2 | 3 | 5 | 5 | 2 |
| . 6 . 4 . | 1 | 2 | 2 | 6 |
| . . . 4 . | 1 | 4 | 4 | 4 |

It prints `1 2 2 6 4`. The walks took 3 + 1 + 5 + 2 + 4 = 15 looks.

#### Java code

```java title="Approach 1: mark removed elements and walk (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = read(in);
        boolean[] gone = new boolean[n + 1];                // gone[i] = the element on place i was removed

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int place = walk(gone, read(in));
            gone[place] = true;
            out.append(x[place]).append(' ');
        }
        System.out.println(out);
    }

    /** The place of the p-th element that is still there. */
    static int walk(boolean[] gone, int p) {
        int place = 0;
        while (p > 0) {
            place++;
            if (!gone[place]) p--;
        }
        return place;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers one after another. It is much faster than `Scanner`, and there are up to 400,001 numbers. The output is collected in one `StringBuilder` and printed once.

#### Time complexity

**O(n²)**, and here it is not only the worst case. The walk to place i always takes i looks. Every place is removed exactly once. So the total is 1 + 2 + … + n = n(n + 1) / 2 looks, in whatever order the elements are removed. For n = 200,000 this is 20,000,100,000. By the rough rule of 10^8 simple steps per second, that is minutes. My laptop needed about 9 seconds, measured once from start to end with JDK 17.

#### Space complexity

**O(n)** for the marks, besides the list itself.

#### The bridge to the next approach

> "I walk over the same empty places again and again. If the list had no gaps, position p would be index p, and I'd need no walk. So let me close the gap after each removal."

### Approach 2: Close the gap in the array (too slow in the worst case)

#### What I say out loud

> "I keep the list without gaps in an array. Reading position p is one step. Then all elements behind it move one place to the left. That's what `ArrayList.remove(index)` does too. It's still up to n moves per removal, but the computer is very good at moving a piece of memory."

#### Intuition

The first removal of Example 1:

```text
before    2   6   1   4   2
                  ^ p = 3
after     2   6   4   2            the 4 and the 2 moved left
```

Notice the difference to Approach 1: now the elements **behind** the position cost time, not the places before it. Removing the last element is free. Removing the first one moves everything.

#### Algorithm

1. Read the list into an array.
2. For each position p: the element is at index p − 1. Add it to the output.
3. Copy everything behind it one index to the left. The list is one shorter now.

#### Why it is correct

**Invariant:** before each removal, the first `size` entries of the array are the current list, in the right order. It is true at the start. The copy removes one entry and keeps the order of the others, so it stays true for `size - 1`. Then position p is index p − 1, because the array counts from 0.

What stands behind the first `size` entries is old data. It is never read, since p ≤ `size`.

#### Dry run

Example 1.

| List before | p | Index | Removed | Elements moved | List after |
|---|---|---|---|---|---|
| 2 6 1 4 2 | 3 | 2 | 1 | 2 | 2 6 4 2 |
| 2 6 4 2 | 1 | 0 | 2 | 3 | 6 4 2 |
| 6 4 2 | 3 | 2 | 2 | 0 | 6 4 |
| 6 4 | 1 | 0 | 6 | 1 | 4 |
| 4 | 1 | 0 | 4 | 0 | (empty) |

#### Java code

```java title="Approach 2: close the gap in the array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] list = new int[n];
        for (int i = 0; i < n; i++) list[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int size = n; size > 0; size--) {
            int at = read(in) - 1;                          // the array counts from 0
            out.append(list[at]).append(' ');
            System.arraycopy(list, at + 1, list, at, size - 1 - at);    // close the gap
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`System.arraycopy` may copy inside the same array. Its documentation promises the result you would get with a temporary copy, so overlapping parts are safe.

#### Time complexity

**O(n²)** in the worst case. If position 1 is removed every time, there are n(n − 1) / 2 = 19,999,900,000 moves for n = 200,000. If the last position is removed every time, there are none.

This number looks hopeless, but moving a block of memory is much cheaper than a normal loop step, because the processor moves many numbers at once. On my laptop, the whole program took:

| Input with n = 200,000 | Elements moved | Time |
|---|---|---|
| Always position 1 | 19,999,900,000 | 2.0 s |
| Random positions | 10,000,302,850 | 1.0 s |
| Always the last position | 0 | 0.07 s |

These are times from one laptop with JDK 17, two runs each. A judge has another machine. With a limit of 1 second, I would not rely on it.

#### Space complexity

**O(1)** besides the list. The list is changed in place.

#### The bridge to the next approach

> "Closing the gap makes finding cheap and removing expensive. Marking makes removing cheap and finding expensive. I want something in the middle. The walk of Approach 1 is slow because it learns nothing: it passes the same places every time and counts them again. So I store the counts. I cut the places into blocks and remember for each block how many elements are left in it. Then I can skip a block with one look."

### Approach 3: Count what is left in each block

#### What I say out loud

> "The elements keep their places, with marks. I cut the places into blocks of about √n and store how many elements are left in each block. For position p, I skip blocks as long as they hold fewer elements than I still need. Then I walk inside one single block. A removal changes one mark and one count."

#### Intuition

This is called **square root decomposition**. Here is the third removal of Example 1, with p = 3 and blocks of 2 places:

```text
place         1    2  |  3    4  |  5
element       .    6  |  .    4  |  2
left             1    |     1    |  1

need 3:       block 1 has 1 < 3      skip it, 2 still needed
              block 2 has 1 < 2      skip it, 1 still needed
              block 3 has 1          not fewer: walk in here
```

Notice the comparison. I skip a block only if it holds **fewer** elements than I need. If it holds exactly as many, my element is the last one inside.

Why √n? With blocks of s places, there are about n / s blocks to skip and up to s places to walk over. If s is about √n, both parts are equally large.

#### Algorithm

1. Choose `size`, the root of n rounded down. Count the elements of each block in `left`.
2. For each position p: start with the first block. As long as `left[b] < p`, subtract it from p and go to the next block.
3. Walk through the block. Lower p for each place without a mark, until p is 0.
4. Mark the place and lower `left[b]` by 1.

#### Why it is correct

When a block is skipped, all its elements come before the wanted one, because it holds fewer than p. After subtracting, p is the number of the wanted element among those behind the skipped blocks. So this stays true: the wanted element is the p-th one from the start of block b on.

The loop stops at a block with at least p elements. So the wanted one is inside it, and the walk finds it as in Approach 1. The loop can't leave the array: all blocks together hold at least as many elements as the original p.

After the removal, one block has one element less. Its count is lowered, and all other counts are still right.

#### Dry run

Example 1. The root of 5 is rounded down to 2, so the blocks are the places 1–2, 3–4 and 5.

| `left` | p | Blocks skipped | p inside the block | Places looked at | Removed |
|---|---|---|---|---|---|
| 2, 2, 1 | 3 | first (2 < 3) | 1 | 3 | place 3: 1 |
| 2, 1, 1 | 1 | none | 1 | 1 | place 1: 2 |
| 1, 1, 1 | 3 | first (1 < 3), second (1 < 2) | 1 | 5 | place 5: 2 |
| 1, 1, 0 | 1 | none | 1 | 1, 2 | place 2: 6 |
| 0, 1, 0 | 1 | first (0 < 1) | 1 | 3, 4 | place 4: 4 |

#### Java code

```java title="Approach 3: count what is left in each block"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int size = (int) Math.sqrt(n);                      // places per block
        int[] x = new int[n];
        boolean[] gone = new boolean[n];
        int[] left = new int[n / size + 1];                 // left[b] = elements still there in block b
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            left[i / size]++;
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int p = read(in);
            int b = 0;
            while (left[b] < p) p -= left[b++];             // the element is behind block b
            int place = b * size;
            while (true) {                                  // walk inside block b
                if (!gone[place] && --p == 0) break;
                place++;
            }
            gone[place] = true;
            left[b]--;
            out.append(x[place]).append(' ');
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

This program counts places and blocks from 0. `left` has `n / size + 1` entries. If n is a multiple of `size`, the last one stays 0 and is never reached.

#### Time complexity

**O(n · √n).** A removal skips at most n / `size` blocks and looks at up to `size` places. For n = 200,000 the blocks have 447 places. The most expensive removal took 893 steps in a counted run.

As in Approach 1, the total doesn't depend on the order: reaching a place always costs the same. For n = 200,000 it is 44,642,784 skipped blocks and 44,775,552 places, so about 89 million steps. That should pass. My laptop needed between 0.11 and 0.19 seconds for the inputs from the table above.

#### Space complexity

**O(n)** for the marks and **O(√n)** for the counts, besides the list.

#### The bridge to the next approach

> "It's fast enough, but look at the blocks: I skip up to 447 of them one after the other. That is the walk of Approach 1 again, one level higher. What I really want to know is how many elements are left in the places 1 to i, for any i. This number only grows with i, so I could find the right place with a binary search. If I store these numbers directly, one removal changes up to n of them. A Fenwick tree gives me such a number in about log n steps, and it can also be changed in about log n steps."

### Approach 4: Fenwick tree and binary search

#### What I say out loud

> "I give each place a 1 if its element is still there and a 0 if not. The sum of the places 1 to i tells me how many are left up to i. The p-th element is on the first place where this sum reaches p. I find it with a binary search, and I get the sums from a Fenwick tree."

#### Intuition

Two parts work together.

**The binary search.** Example 1 again, third removal, p = 3:

```text
place               1    2    3    4    5
still there?        0    1    0    1    1
sum of 1 to i       0    1    1    2    3
                                        ^ first place with a sum of 3
```

The sums never go down from left to right. So "is the sum at least p?" is answered with no, no, …, yes, yes. That is what a [[a3-binary-search|binary search]] needs.

**The sums.** A [[a12-fenwick|Fenwick tree]] is one array. `tree[i]` holds the sum of a block that ends at place i. The length of the block is the lowest 1 bit of i, in Java `i & -i`. To add up the places 1 to i, read `tree[i]` and jump back over its block, again and again. To change place i, change `tree[i]` and go up to the next larger block with `i += i & -i`. Both take at most about log₂ n steps. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains and proves this from the beginning.

```text
place        1    2    3    4    5    6    7    8
tree[8]     [                  8                  ]
tree[4]     [        4         ]
tree[2]     [   2    ]
tree[6]                         [   2    ]
tree[odd]   [ 1 ]     [ 1 ]     [ 1 ]     [ 1 ]
```

This is the tree for Example 2 before the first removal. Notice that every count is equal to the length of its block, because every place holds a 1. So I can fill the tree at once with `tree[i] = i & -i`.

#### Algorithm

1. Fill the tree with `tree[i] = i & -i`.
2. For each position p: search in the range 1 to n for the smallest place whose sum is at least p.
3. Lower the count of this place by 1 in the tree, and print its element.

#### Why it is correct

Let s(i) be the number of elements left on the places 1 to i. The p-th one that is left is on place i exactly if s(i) = p and place i is not empty. Then s(i − 1) = p − 1. So i is the first place where s reaches p.

s never decreases, so the binary search finds this first place. During the search, the wanted place always lies in `lo` to `hi`. It exists, because s(n) is the number of elements left, and p is at most that.

It can't be an empty place: on an empty place, s(i) = s(i − 1), so the sum would have reached p earlier.

#### Dry run

Example 1. "3: 2" means that the sum of the places 1 to 3 is 2.

| `tree[1..5]` | p | Sums that are asked | Place | Removed |
|---|---|---|---|---|
| 1 2 1 4 1 | 3 | 3: 3, 2: 2 | 3 | 1 |
| 1 2 0 3 1 | 1 | 3: 2, 2: 2, 1: 1 | 1 | 2 |
| 0 1 0 2 1 | 3 | 3: 1, 4: 2 | 5 | 2 |
| 0 1 0 2 0 | 1 | 3: 1, 2: 1, 1: 0 | 2 | 6 |
| 0 0 0 1 0 | 1 | 3: 0, 4: 1 | 4 | 4 |

In the third row, the sum up to place 4 is 2, which is less than 3. So only place 5 is left, and the search ends without asking for it.

#### Java code

```java title="Approach 4: Fenwick tree and binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = read(in);
        int[] tree = new int[n + 1];                        // Fenwick tree: how many elements are still there
        for (int i = 1; i <= n; i++) tree[i] = i & -i;      // at the start every block is full

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int p = read(in);
            int lo = 1, hi = n;
            while (lo < hi) {                               // smallest place with at least p elements up to it
                int mid = (lo + hi) / 2;
                if (countUpTo(tree, mid) >= p) hi = mid;
                else lo = mid + 1;
            }
            remove(tree, lo);
            out.append(x[lo]).append(' ');
        }
        System.out.println(out);
    }

    /** How many elements are still there on the places 1 to i. */
    static int countUpTo(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static void remove(int[] tree, int i) {
        for (; i < tree.length; i += i & -i) tree[i]--;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log² n)** in the worst case. The binary search has at most 18 rounds for n = 200,000, and each sum reads up to 17 entries of the tree. In a counted run, all searches together read 29,467,122 entries, about 147 per removal. The updates changed 1,856,000 entries. My laptop needed about 0.1 seconds.

#### Space complexity

**O(n)** for the tree: n + 1 `int` values, 0.8 MB for the largest input.

#### The bridge to the next approach

> "Each round of the binary search starts a new sum from zero. But two sums that follow each other share most of their blocks. The Fenwick tree already has blocks of the sizes 1, 2, 4, 8 and so on. What if I don't search from outside, but walk from block to block, like in Approach 3? First the largest block, then half of it, then half again. Then each size needs one look."

### Approach 5: Walk down the Fenwick tree (recommended)

#### What I say out loud

> "I use the same tree, but I don't ask for whole sums. I stand before the first place and try the largest block. If it holds fewer elements than I need, I jump over it and subtract its count. If not, I stay. Then I try the block of half the size, and so on down to 1. After about 18 looks, I'm standing right before my element."

#### Intuition

It is Approach 3 with many block sizes. The variable `before` says how many places I have jumped over.

Take Example 2 after three removals. The 20, 30 and 40 are gone, and I need number p = 4:

```text
place         1    2    3    4    5    6    7    8
element      10    .    .    .   50   60   70   80

tree[8]     [                  5                  ]
tree[4]     [        1         ]
tree[2]     [   1    ]
tree[6]                         [   2    ]
tree[odd]   [ 1 ]     [ 0 ]     [ 1 ]     [ 1 ]
```

```mermaid title="Example 2, fourth removal: four looks instead of whole sums"
flowchart TD
    A["before = 0, p = 4: it is in the places 1–8"] -->|"block of 8: tree[8] = 5, stay"| B["before = 0, p = 4: places 1–8"]
    B -->|"block of 4: tree[4] = 1 < 4, jump"| C["before = 4, p = 3: places 5–8"]
    C -->|"block of 2: tree[6] = 2 < 3, jump"| D["before = 6, p = 1: places 7–8"]
    D -->|"block of 1: tree[7] = 1, stay"| E["before = 6: the answer is place 7, the 70"]
```

Notice two things. The range of possible places is halved by each of the last three looks. And the index of the block that I try is always `before + step`: 8, then 4, then 4 + 2 = 6, then 6 + 1 = 7.

#### Algorithm

1. Fill the tree with `tree[i] = i & -i`.
2. **Find:** set `before = 0`. For `step` = the largest power of two that is at most n, then half of it, down to 1: if `before + step` is at most n and `tree[before + step] < p`, add `step` to `before` and subtract the count of the block from p.
3. The element is on the place `before + 1`.
4. **Remove:** starting at this place, lower `tree[i]` by 1 and go on with `i += i & -i`, until i is larger than n.

#### Why it is correct

**`tree[before + step]` is the block right behind `before`.** All jumps so far were longer than `step`, and they were powers of two. So `before` is a multiple of 2 · `step`. Then the lowest 1 bit of `before + step` is `step` itself. So this entry holds the count for exactly the places `before + 1` to `before + step`. There is no gap and no overlap.

**Two facts stay true before each look:**

1. The wanted element is the p-th one that is left behind place `before`.
2. It is on one of the places `before + 1` to `before + 2 · step`.

At the start, `before` is 0, so the first fact is what the task says. The second one is true, because twice the largest power of two is more than n.

Now look at the block with `step` places:

- **It holds fewer than p elements:** the wanted one is behind it, in the second half of the range. I jump and subtract, and both facts are true for half the step.
- **It holds p or more:** the wanted one is inside, in the first half. I stay.
- **The block would end behind n:** the wanted place is at most n, so it is also in the first half. I stay. No look is needed.

After the look with `step` = 1, only one place is left: `before + 1`.

**The removal** lowers the counts of all blocks that contain the place, and no others. That is the normal update of a Fenwick tree.

**The 30-second version to say to the interviewer:**

> "Elements never move, I only count who is left. The Fenwick tree stores these counts for blocks of powers of two. To find the p-th element, I go from the largest block to the smallest. If the next block has fewer than p, I jump over it and subtract its count, otherwise I stay. Each look halves the range, so it's log n to find. Removing lowers at most log n counts. In total O(n log n)."

#### Dry run

Example 1. The step sizes are 4, 2, 1. "+2 (2 < 3)" means that the block holds 2 elements, 3 are needed, and the program jumps over 2 places. "stay (4)" shows the count of a block that is not jumped over.

| `tree[1..5]` | p | Step 4 | Step 2 | Step 1 | Place | Removed | Counts lowered |
|---|---|---|---|---|---|---|---|
| 1 2 1 4 1 | 3 | stay (4) | +2 (2 < 3) | stay (1) | 3 | 1 | `tree[3]`, `tree[4]` |
| 1 2 0 3 1 | 1 | stay (3) | stay (2) | stay (1) | 1 | 2 | `tree[1]`, `tree[2]`, `tree[4]` |
| 0 1 0 2 1 | 3 | +4 (2 < 3) | stay, outside | stay (1) | 5 | 2 | `tree[5]` |
| 0 1 0 2 0 | 1 | stay (2) | stay (1) | +1 (0 < 1) | 2 | 6 | `tree[2]`, `tree[4]` |
| 0 0 0 1 0 | 1 | stay (1) | +2 (0 < 1) | +1 (0 < 1) | 4 | 4 | `tree[4]` |

It prints `1 2 2 6 4`. In the third row, the block of 2 behind place 4 would end at place 6. The list has only 5 places, so the program stays.

#### Java code

```java title="Approach 5: walk down the Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = read(in);
        int[] tree = new int[n + 1];                        // Fenwick tree: how many elements are still there
        for (int i = 1; i <= n; i++) tree[i] = i & -i;      // at the start every block is full

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int place = find(tree, read(in));
            remove(tree, place);
            out.append(x[place]).append(' ');
        }
        System.out.println(out);
    }

    /** The place of the p-th element that is still there. */
    static int find(int[] tree, int p) {
        int n = tree.length - 1;
        int before = 0;                                     // the places 1 to before are jumped over
        for (int step = Integer.highestOneBit(n); step > 0; step /= 2) {
            if (before + step <= n && tree[before + step] < p) {
                before += step;
                p -= tree[before];
            }
        }
        return before + 1;
    }

    static void remove(int[] tree, int i) {
        for (; i < tree.length; i += i & -i) tree[i]--;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`Integer.highestOneBit(n)` is the largest power of two that is at most n. More about it is in [[a13-powers-of-two|Powers of two]].

#### Time complexity

**O(n log n)** in the worst case. A search has ⌊log₂ n⌋ + 1 looks. For n = 200,000 the steps go from 131,072 down to 1, which are 18 looks. So all searches together take exactly 3,600,000 looks, instead of the 29 million reads of Approach 4. The updates changed 1,856,000 entries in a counted run. This is far below one second. On my laptop the whole program needed less than 0.1 seconds, and much of that is starting Java and reading the input.

#### Space complexity

**O(n)** for the tree, 0.8 MB for the largest input. The search needs a few variables and no recursion.

#### The bridge to the next approach

> "I'm done here. If I don't remember how the blocks of a Fenwick tree lie, I can build the same idea with a tree that I can draw: a node for everything, two children for the two halves, and so on."

### Alternative: Segment tree with counts

#### What I say out loud

> "Each node of a binary tree covers a range of places and stores how many elements are left there. To find number p, I start at the root. If the left child has at least p elements, I go left. If not, I subtract its count and go right. On the way down I lower every count by 1, so the removal is already done when I arrive."

#### Intuition

This is a [[a12-segment-trees|segment tree]]. For Example 1, I use 8 leaves, since 8 is the first power of two that is at least 5. The leaves without an element have the count 0. This is the tree before the first removal:

```text
node 1                         5
node 2, 3             4                 1
node 4 to 7       2       2         1       0
node 8 to 15    1   1   1   1     1   0   0   0
place           1   2   3   4     5   -   -   -

p = 3:  node 1 -> left child has 4, go left
        node 2 -> left child has 2 < 3, go right, p = 1
        node 5 -> left child has 1, go left: node 10, place 3
```

Notice that no node has to be found by a bit trick: the children of node v are 2v and 2v + 1.

#### Algorithm

1. Choose the number of leaves: the first power of two that is at least n. A leaf gets 1 if it has an element, otherwise 0. Each inner node gets the sum of its two children.
2. For each position p: start at the root and lower its count. Go to the left child. If its count is less than p, subtract it from p and take the right child instead. Lower the count of the chosen child. Repeat until a leaf is reached.
3. Print the element of the leaf.

#### Why it is correct

On the way down, the wanted element is always the p-th one below the current node. If the left child has at least p elements, it is there. If not, it is in the right child, with a number that is smaller by the count of the left child. The nodes on this way are exactly the nodes that cover the place. So all counts that must change are lowered, and no others.

An empty leaf is never chosen: the current node always has at least p ≥ 1 elements below it.

#### Dry run

Example 1.

| Count of the nodes 1 to 7 | p | Way down | Leaf | Removed |
|---|---|---|---|---|
| 5 4 1 2 2 1 0 | 3 | left (4), right (2 < 3), left (1) | 10 | place 3: 1 |
| 4 3 1 2 1 1 0 | 1 | left (3), left (2), left (1) | 8 | place 1: 2 |
| 3 2 1 1 1 1 0 | 3 | right (2 < 3), left (1), left (1) | 12 | place 5: 2 |
| 2 2 0 1 1 0 0 | 1 | left (2), left (1), right (0 < 1) | 9 | place 2: 6 |
| 1 1 0 0 1 0 0 | 1 | left (1), right (0 < 1), right (0 < 1) | 11 | place 4: 4 |

The number in brackets is the count of the left child.

#### Java code

```java title="Alternative: segment tree with counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] x = new int[n];
        int[] count = new int[2 * leaves];                  // count[v] = elements still there below node v
        for (int i = 0; i < n; i++) {
            x[i] = read(in);
            count[leaves + i] = 1;
        }
        for (int v = leaves - 1; v > 0; v--) count[v] = count[2 * v] + count[2 * v + 1];

        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int p = read(in);
            int v = 1;                                      // the root covers the whole list
            count[v]--;
            while (v < leaves) {
                v *= 2;                                     // the left child
                if (count[v] < p) p -= count[v++];          // not enough there: go to the right child
                count[v]--;
            }
            out.append(x[v - leaves]).append(' ');
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n).** The tree has 2^18 = 262,144 leaves for n = 200,000, so each removal goes down 18 levels. Building the tree takes O(n).

#### Space complexity

**O(n)**: 524,288 counts, about 2.1 MB. That is up to four times as much as the Fenwick tree, because the number of leaves is rounded up.

## 5. Comparison table

n = number of elements, which is also the number of removals. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Mark and walk | O(n²) | O(n²), always n(n + 1) / 2 looks | O(n) |
| 2. Close the gap | O(n²) for random positions | O(n²), n(n − 1) / 2 moves | O(1) |
| 3. Counts for blocks | O(n · √n) | O(n · √n) | O(n) |
| 4. Fenwick tree and binary search | O(n log² n) | O(n log² n) | O(n) |
| 5. Walk down the Fenwick tree | O(n log n) | O(n log n) | O(n) |
| Alternative: segment tree | O(n log n) | O(n log n) | O(n) |

The list itself and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Mark and walk | Shows that elements need not move | Slow for every input of full size | As the first step of the explanation |
| 2. Close the gap | A few lines, no extra memory, fast memory moves | About 2 seconds for the worst input on my laptop | For lists up to some ten thousand elements |
| 3. Counts for blocks | Easy to derive, no tree needed | More steps; blocks and rest to handle | If you don't remember a tree structure |
| 4. Fenwick tree and binary search | Uses only the two standard operations | An extra factor log n | If you know the Fenwick tree, but not the walk down |
| 5. Walk down the Fenwick tree | 18 looks per search, short code, one array | The search must be understood, not only remembered | The answer in an interview |
| Alternative: segment tree | Easy to draw; finds and removes in one walk | More memory | If you prefer trees with visible children, or need more than counts |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. Say Approach 1 and 2 in one sentence each, because together they show the problem: either finding or removing is slow. Then introduce the counts.

**A safe way to get there:** write `countUpTo` and the binary search first if you are not sure about the walk down. Approach 4 is fast enough for this problem, with about 30 million reads. Then offer the walk down as an improvement.

**Is it optimal?** For the limits here it is far more than enough. For one position at a time, O(log n) per removal is what trees like this give. There are more complicated structures with a slightly better bound for counting and searching, but I would not bring them into an interview. In the worst case, any correct program must read all the input, which is Ω(n).

**When another one is better in practice:** for short lists, `ArrayList.remove` is the right answer. It is one line, and moving a few thousand numbers costs almost nothing.

**Where to stop:** after Approach 5.

## 7. Interview script: code it and test it

### What I say while coding

> "I keep two words apart. A *place* is fixed from 1 to n. A *position* is what the input gives me, and it changes its meaning after each removal."

> "I count places from 1, because a Fenwick tree doesn't work with index 0: its lowest 1 bit would be 0, and the loop would not move."

> "At the start each block is full. So its count is its length, `i & -i`. I don't need n updates to build the tree."

> "In `find`, I compare with 'fewer than p'. If a block has exactly p elements, mine is the last one in it, and I must not jump over it."

> "I check `before + step <= n` first. For a length like 5, some blocks would lie outside of the array."

> "`remove` is the usual update with −1."

### Testing out loud

**A normal case, Example 1:** the dry run above. The third removal is the interesting one: p = 3, jump over 4 places that hold 2 elements, the block of 2 is outside, stay at 1. It is place 5, the last 2. The program prints `1 2 2 6 4`. Correct.

**One element, `1`, `7`, `1`:** the only step is 1. `tree[1]` is 1, not fewer than 1, so it stays. Place 1, output `7`. Correct.

**Position 1 every time, `10 20 30 40` with `1 1 1 1`:** the places found are 1, 2, 3, 4. For the last one, the tree is `0 0 0 1`. Step 4 stays (1), step 2 jumps (0 < 1), step 1 jumps (0 < 1). It prints `10 20 30 40`. Correct.

**The last position every time, the same list with `4 3 2 1`:** the places are 4, 3, 2, 1. In the first search, step 4 finds exactly 4 elements and stays. Then it jumps over 2 and over 1. It prints `40 30 20 10`. Correct. With "at most" instead of "fewer than", this case would fail.

**A length that is not a power of two, `10 20 30 40 50 60` with `6 1 2 3 2 1`:** the first search jumps over 4 places (4 < 6), stays before the block 5–6 with 2 elements, and jumps over place 5 (1 < 2). That is place 6. All in all it prints `60 10 30 50 40 20`. Correct.

**All values equal, `5 5 5` with `2 2 1`:** the places are 2, 3, 1. It prints `5 5 5`. The values are never compared, so equal ones make no difference.

**The largest value, `1000000000 1 1000000000` with `3 2 1`:** it prints `1000000000 1 1000000000`. Nothing is added to the values, so nothing can overflow.

**Official tests:** all programs on this page pass the 6 CSES tests stored with this site. They are tiny: at most 10 elements. So I also compared the programs with an `ArrayList` for all possible inputs of positions up to n = 6 and for random lists up to n = 5,000. All except Approach 1 also ran with n = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions in the current list, sizes, no inserts |
| Two slow ways | 4 min | Marks and walking, closing the gap, why both cost n |
| Counts for blocks | 5 min | "Fewer than p: skip, otherwise look inside" |
| Fenwick tree | 8 min | Ones and zeros, blocks of powers of two, the walk down |
| Code | 8 min | Build, `find`, `remove` |
| Test | 6 min | Example 1 and a length like 5 or 6 |
| Challenges and follow-ups | 9 min | Linked list, one pass, inserts |
| Reserve | 2 min | |

**Where the time should go:** into one drawn search. If the interviewer sees one jump and one "stay" on paper, the code is easy to follow.

**If you get stuck:**

1. Ask what you would need to know to skip half of the list. The answer is a count.
2. If the walk down doesn't come to mind, take the binary search over sums. It is correct and fast enough.
3. If you don't remember the Fenwick tree at all, write the blocks of √n places. Nothing in it needs to be memorized.

## 9. Interviewer challenges

### About the choice of the structure

#### Removing from a linked list is O(1). Why don't you use one?

**What they are testing:** whether you count the whole operation, and not only its last step.

**How to reason:** ask how you get to the node that should be removed.

**What I say:** "Unlinking a node is O(1), but only if I already have it. Here I get a position, so I must walk through the nodes to find it. That's O(n) again. And it's a slow kind of O(n), because the nodes lie in different corners of the memory. I tried 200,000 random removals: `LinkedList` took about 10 seconds, `ArrayList` about 1 second."

**Nuance:** these are single runs on one laptop. Java's `LinkedList` starts walking from the nearer end, and it is still slower. A linked list is good if you hold a reference to the node, as in [[nc-lru-cache|LRU Cache]].

#### Your array solution is O(n²), but it took only about 2 seconds. Would you hand it in?

**What they are testing:** whether you can tell a growth rate from a constant factor, and judge a risk.

**How to reason:** what is the worst input, how close is it to the limit, and what happens if n doubles?

**What I say:** "Copying memory is very cheap per element, so 2 · 10^10 moves are possible in a few seconds. But the limit is 1 second, and the worst input is easy to write: position 1 every time. If n doubles, the time grows by four. For a list of 10,000 elements I'd use it without thinking twice, because it can't be wrong. For this limit I take the tree."

**Nuance:** the time depends on the machine and on the Java version. That's why the number of moves is the better argument, and the time only a hint.

### About the search

#### Why "fewer than p" and not "at most p"?

**What they are testing:** the most common mistake in this search.

**How to reason:** take a block with exactly p elements. Where is the p-th one?

**What I say:** "It's inside, as the last one. If I jumped over the block, I'd look for the 0-th element behind it, which doesn't exist. With 'at most', a list with one element already fails: the search returns place 2."

**Nuance:** some people search for the largest `before` whose sum is still less than p. That is the same search in other words. The answer is always `before + 1`.

#### Can you find and remove in one pass?

**What they are testing:** whether you understand which blocks contain the element.

**How to reason:** at every step you either jump over a block, or you stay before it. What do you know about the blocks where you stay?

**What I say:** "If I stay, the element is inside the block that I looked at. And each block of the tree that contains the element is met this way: a block of length `step` which contains it starts right behind `before` when I try this step. So I can lower the count whenever I stay, and leave out the second loop. The number of looks is the same. I'd save the 1.9 million updates at the end."

**Nuance:** I compared this version with the two loops for all lengths up to 300, and the trees were equal after each removal. I still show two methods first: each of them can be tested alone.

## 10. Follow-up questions the interviewer might ask

**"Elements can also be inserted at a position."**
Then the places are no longer fixed, and a Fenwick tree doesn't fit directly. Use blocks of about √n elements in which you can insert, O(√n) per operation. Or use a balanced tree that stores the size of each subtree, O(log n) per operation. If all operations are known in advance, you can find out the final order first and give every element a place in it.

**"For an original place, tell me its current position."**
That is the opposite direction. The position is the number of elements left on the places 1 to i: one sum in the Fenwick tree. O(log n) time, no extra space.

**"Support undo of the last removal."**
Keep the removed places on a stack. Undo takes the last one and adds 1 to its place in the tree. O(log n) time per undo, O(n) space for the stack.

**"Only k removals happen, and then you print the remaining list."**
Do the k removals in O(k log n), after O(n) for building. Then go once over all places and print those without a mark, O(n).

**"The elements stand in a circle, and each time we skip k of them."**
This is [[cses-josephus-problem-ii|Josephus Problem II]]. The next position is computed with a remainder, and the element is found with the same search. O(n log n) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading p as a place in the original list.** For Example 1, this prints `1 2 1 2 2` instead of `1 2 2 6 4` (verified).
- **Counting only the unlinking of a linked list.** Finding the node costs O(n).
- **Storing the count for each start 1 to i directly.** Reading is one step, but one removal changes up to n of them.
- **Searching for the value.** Values can repeat. Only the place tells you which element is meant.

### Implementation mistakes

> [!MISTAKE] Leaving out the check `before + step <= n`
> For Example 2 with n = 8 everything is right, since all blocks lie inside of the array. For Example 1 with n = 5 the program stops with an `ArrayIndexOutOfBoundsException` for index 6 (verified). Always test a length that is not a power of two.

- **Using `<=` instead of `<` in the search.** Both examples end with an exception, and even the list with one element does (verified).
- **Forgetting to subtract the count after a jump.** Example 2 prints `20 40 40 80 10 80 50 60` (verified): the 40 appears twice.
- **Subtracting before the jump.** `p -= tree[before]` must come after `before += step`. In the other order it subtracts the wrong block, and Example 2 gives the same wrong output as above (verified).
- **Starting with half of the largest power of two.** Example 2 is still right, but Example 1 prints `1 2 4 6 4` (verified).
- **Filling the tree with ones.** `tree[i]` counts a whole block, so it must start with `i & -i`. With ones, both examples end with an exception (verified).
- **In the block solution: forgetting `left[b]--`.** Example 1 prints `1 2 4 6 2` (verified).
- **`ArrayList<Integer>` and the two `remove` methods.** `remove(2)` with an `int` removes the element at index 2. With an `Integer` object, it removes the first element that equals 2. For `[2, 6, 4, 2]`, the second kind leaves `[6, 4, 2]` (verified).

## 12. Pattern recognition

**The pattern:** find the p-th element that is still there. This is called an **order statistic**. Keep the elements on fixed places, store a 1 or a 0 for each, and search in the counts.

**Signals in the problem statement:**

- Positions refer to a list that shrinks.
- "The p-th remaining", "the k-th free seat", "the k-th smallest so far".
- Elements disappear, but no new ones come in between.
- n is around 2 · 10^5, so O(n) per operation is too slow.

**Related problems in this list:**

- [[cses-josephus-problem-ii|Josephus Problem II]]: the same search, with a position that you compute yourself.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree from the beginning.
- [[cses-salary-queries|Salary Queries]]: counts per value instead of per place, and the opposite question: how many are there?
- [[cses-sliding-window-median|Sliding Window Median]]: the middle element of a set that changes.
- [[cses-hotel-queries|Hotel Queries]]: walking down a tree with maximums instead of counts.

**Takeaway:** if elements disappear, don't move the others. Count who is left, and let the counts lead you to the right place.

## 13. 60-second revision card

**Key insight:** position p in the shrinking list is the p-th place that still holds a 1. Counts for blocks of powers of two let you find it with one look per block size.

**Invariant:** before each look, the wanted element is the p-th one behind `before`, and it lies within the next 2 · `step` places.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="List Removals with a walk down the Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n + 1], tree = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            x[i] = read(in);
            tree[i] = i & -i;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k < n; k++) {
            int p = read(in), before = 0;
            for (int step = Integer.highestOneBit(n); step > 0; step /= 2) {
                if (before + step <= n && tree[before + step] < p) {
                    before += step;
                    p -= tree[before];
                }
            }
            out.append(x[before + 1]).append(' ');
            for (int i = before + 1; i <= n; i += i & -i) tree[i]--;
        }
        System.out.println(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Jump only if the block holds fewer than p.
- Check `before + step <= n`.
- Add the step first, then subtract `tree[before]`.
- The tree starts with `i & -i`, not with 1.

**What to say in one breath:** "The elements stay where they are, and I only count who is left. Each place has a 1 or a 0 in a Fenwick tree. For position p, I try blocks from the largest power of two down to 1. If a block has fewer than p, I jump over it and subtract its count. The element is right behind my last jump. Then I lower the counts of its blocks. That's log n for finding and log n for removing."
