---
problemId: cses-reversals-and-sums
title: Reversals and Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/2074
difficulty: hard
patterns: [advanced, range-queries, lazy-propagation, sqrt-decomposition, binary-search-tree]
relatedLessons: [a12-segment-trees, a2-prefix-suffix, a12-fenwick, a6-bst, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array with n numbers. The places are numbered from 1 to n. Then come m operations of two kinds, in any mixture:

- `1 a b`: reverse the part from place a to place b. The value at a goes to b, the next one to b − 1, and so on.
- `2 a b`: print the sum of the values that stand at the places a to b at this moment.

**Example 1** (the CSES example)

```text
Input                 Output
8 3                   8
2 1 3 4 5 3 4 4       9
2 2 4
1 3 6
2 2 4
```

The first question adds 1 + 3 + 4 = 8. Then the places 3 to 6 are reversed: `3 4 5 3` becomes `3 5 4 3`. Now the places 2 to 4 hold 1, 3 and 5, so the same question gives 9.

**Example 2** (an extra example)

```text
Input                 Output
7 5                   15
5 1 4 2 8 3 6         11
2 2 5                 29
1 2 5
1 4 7
2 3 5
2 1 7
```

At first, the places 2 to 5 hold 1 + 4 + 2 + 8 = 15. After the first reversal, the array is `5 8 2 4 1 3 6`. After the second one, it is `5 8 2 6 3 1 4`. The places 3 to 5 hold 2 + 6 + 3 = 11. The sum of everything is 29, no matter what was reversed.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5 and 1 ≤ m ≤ 10^5.
- 0 ≤ x_i ≤ 10^9 for each value.
- 1 ≤ a ≤ b ≤ n for each operation.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Each of the two operations is a short loop. The difficulty is to avoid both loops at the same time.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution, and compute its number of steps for the largest input.
3. Solve it for an array that never changes. Then reverse one part. What is still right, and what isn't?
4. A part was reversed. Which questions about this part have the same answer as before?
5. Test with both examples, with the same reversal twice, and with two reversals that overlap.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Reversing a group of numbers doesn't change its sum. So if you have the sum of a group, and the whole group is reversed, there is nothing to compute. What do you have to remember about the group instead?

> [!HINT] Hint 2: the kind of tool you need
> Fixed groups don't help, because a reversal can start and end anywhere. You need groups that can be cut and joined. Store the array in a balanced binary tree, in order from left to right. Each node knows the number of values and the sum below it. And each node can carry a note: "everything below me still has to be mirrored".

> [!HINT] Hint 3: almost the whole plan
> Use a tree with random priorities and the methods `split(t, k)` and `merge(s, t)`. For both kinds of operations, cut out the part a to b. For a question, print the sum at its root. For a reversal, toggle the note at its root. Then join the three parts again. Whenever a method visits a node with a note, it first swaps the two children, toggles their notes, and deletes its own.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 8 and 9
- [ ] Example 2 gives 15, 11 and 29, with two reversals that overlap
- [ ] Reversing the same part twice gives the old array
- [ ] The sum may be larger than 2^31
- [ ] I can say what a note means, in one exact sentence

## 3. Interview script: understand the problem (≈3 min)

**Me:** A reversal changes the array for all later operations?

**Interviewer:** Yes. All places refer to the array as it is at that moment.

**Me:** Is there a rule about the mixture? For example, first all reversals, then all questions?

**Interviewer:** No, they come in any order.

**Me:** I know a tool for sums in an array that never changes: store the sum of the first i values for every i. This is called a [[a2-prefix-suffix|prefix sum]]. Let me see what a reversal does to it, in Example 1.

```text
place              1    2    3    4    5    6    7    8
value              2    1    3    4    5    3    4    4
prefix sum         2    3    6   10   15   18   22   26

reverse 3 to 6     2    1    3    5    4    3    4    4
prefix sum         2    3    6   11   15   18   22   26
                                  ^
```

**Me:** Only one prefix sum changed here. But that's luck, because the numbers are similar. Inside the reversed part, all of them can change. What always stays right is everything outside, and the sum of the whole part. It was 15 before, and it's 15 after.

**Interviewer:** That's a useful observation. What does it give you?

**Me:** If the question is about a complete group, I don't need to know the order inside. So a reversal of a complete group could be postponed. I only need to look inside when somebody asks for a piece of it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5, m ≤ 10^5 | n · m = 2 · 10^10 is too much. An operation may cost some hundred steps, at most a few thousand. |
| 0 ≤ x_i ≤ 10^9 | A sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs `long`. |
| 1 ≤ a ≤ b ≤ n | No empty range, and no ends in the wrong order. |
| Time limit 1 s | Up to 500,002 numbers must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both kinds of operations come in any mixture | Neither of them may be slow. |
| Places refer to the current array | A later reversal can cut through the result of an earlier one. My structure must allow that. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There may be no question at all | Then the program prints nothing. |
| A reversal of a single value (a = b) is allowed | It changes nothing. I don't want a special case for it. |
| The final array isn't needed | The statement only asks for the sums. |

### Edge cases I will keep in mind

- One value.
- The same reversal twice, with a question after each one.
- A reversal with a = b.
- Sums above the limit of `int`.
- All values are 0.
- Only reversals and no question.

## 4. Think out loud: from first idea to best solution

> "With loops, both operations cost up to n steps. Prefix sums make the question cheap, but a reversal destroys them. What survives a reversal is the sum of the complete part. So I want to handle parts as a whole and remember that a part is read backwards. With a list of parts, I get about √n steps per operation. With a tree of parts that can be cut anywhere, I get about log n."

### Approach 1: Reverse and add in the array (too slow)

#### What I say out loud

> "I keep the plain array. For a reversal, I swap the two ends and move inwards. For a question, I add up the values in a loop."

#### Intuition

The array is always up to date. Nothing is prepared and nothing is remembered, so each operation pays the full price.

#### Algorithm

1. Read the array into places 1 to n.
2. For `1 a b`: swap the values at a and b, then at a + 1 and b − 1, until the two ends meet.
3. For `2 a b`: add up the places a to b in a `long`.

#### Why it is correct

The k-th swap exchanges the places a + k and b − k. These are exactly the pairs that a reversal exchanges. If the number of places is odd, the middle one stays, and that's right too. A question visits every place of the range once.

#### Dry run

Example 2.

| Operation | Array after the operation | Output |
|---|---|---|
| `2 2 5` | 5 1 4 2 8 3 6 | 1 + 4 + 2 + 8 = 15 |
| `1 2 5` | 5 8 2 4 1 3 6 | |
| `1 4 7` | 5 8 2 6 3 1 4 | |
| `2 3 5` | 5 8 2 6 3 1 4 | 2 + 6 + 3 = 11 |
| `2 1 7` | 5 8 2 6 3 1 4 | 29 |

#### Java code

```java title="Approach 1: reverse and add in the array (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 1) reverse(x, a, b);
            else out.append(walk(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** Swaps the outer pair, then the next one, until the two ends meet. */
    static void reverse(int[] x, int a, int b) {
        while (a < b) {
            int h = x[a];
            x[a++] = x[b];
            x[b--] = h;
        }
    }

    /** x[a] + ... + x[b]. */
    static long walk(int[] x, int a, int b) {
        long sum = 0;
        for (int i = a; i <= b; i++) sum += x[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another, much faster than `Scanner`. It returns `double` values, which are exact for whole numbers up to 2^53, so 10^9 is no problem. All answers go into one `StringBuilder`.

#### Time complexity

**O(n · m)** in the worst case. A reversal makes up to n / 2 swaps, a question up to n additions. For the largest input that is up to 2 · 10^10 additions. My laptop needed 3.4 seconds for random operations, and 9.9 seconds if all operations were about the whole array. The limit is 1 second.

#### Space complexity

**O(1)** besides the array. The printed text needs O(m) in all approaches.

#### The bridge to the next approach

> "I swap thousands of values, although the part stays together. It's only read in the other direction. So I can leave the values where they are and write down: this range, backwards. And because the ranges lie in an array that doesn't change, prefix sums work again. The sum of a range is the same in both directions."

### Approach 2: A list of ranges with a direction, and prefix sums

#### What I say out loud

> "I keep an old copy of the array with its prefix sums. The current array is a list of pieces. Each piece is a range of the old copy, read forwards or backwards. A reversal cuts at most two pieces, then it reverses the order of the pieces in the middle and flips their directions. A question walks over the pieces, and each piece costs one subtraction. When the list is too long, I write out the array and compute new prefix sums."

#### Intuition

Example 2. I write `<` behind a piece that is read backwards:

```text
old copy    5 1 4 2 8 3 6

start       [5 1 4 2 8 3 6]
1 2 5       [5][1 4 2 8]<[3 6]              read: 5   8 2 4 1   3 6
1 4 7       [5][2 8]<[3 6]<[1 4]            read: 5   8 2   6 3   1 4
```

Look at the second reversal. The border before place 4 lies inside the piece `[1 4 2 8]<`. It is read backwards, so its first two values are 8 and 2, the *last* ones in the old copy. The cut gives `[2 8]<` and `[1 4]<`. Then the pieces `[1 4]<` and `[3 6]` change places, and both change their direction.

Every reversal adds up to two pieces. With a long list, operations are slow. If I write out the array too often, that is slow as well. After about √n reversals is a good balance. This is called **square root decomposition**. [[cses-cut-and-paste|Cut and Paste]] uses the same list without directions.

#### Algorithm

1. Compute the prefix sums of the array. Start with one piece, read forwards.
2. `upTo(k)`, the sum of the first k values: walk over the pieces. A piece that belongs to the first k values completely costs one subtraction of prefix sums. For the last piece, only some values are needed: the first ones of the range, or the last ones if it is read backwards.
3. For `2 a b`: print `upTo(b) - upTo(a - 1)`.
4. `cutAt(k)`: make sure that a piece starts behind the first k values.
5. For `1 a b`: cut at a − 1 and at b. Turn around the order of the pieces in between, and flip each direction.
6. After every √n reversals, write out the array, compute the prefix sums again, and start with one piece.

#### Why it is correct

**Invariant:** the pieces, read one after the other, each in its direction, give the current array.

To reverse the sequence P Q R, where each letter is a piece, you read it from the end: first R backwards, then Q backwards, then P backwards. That's what step 5 does: reverse the order and flip each direction. A piece that was read backwards is then read forwards again.

A cut doesn't change what is read. For a piece `from .. to` that is read backwards, the first k values are at the places `to - k .. to - 1`, so this must become the first new piece.

The sum of a range doesn't depend on the direction. So `prefix[to] - prefix[from]` is right for both.

Questions don't cut anything. The list only grows with reversals.

#### Dry run

Example 2. Here √7 rounded down plus 1 is 3, so 3 reversals would be needed before the array is written out.

| Operation | List before | What happens | Output |
|---|---|---|---|
| `2 2 5` | [5 1 4 2 8 3 6] | upTo(5) − upTo(1) = 20 − 5 | 15 |
| `1 2 5` | [5 1 4 2 8 3 6] | cuts behind 1 and 5, one piece flips: [5] [1 4 2 8]< [3 6] | |
| `1 4 7` | [5] [1 4 2 8]< [3 6] | one cut, two pieces change places and flip: [5] [2 8]< [3 6]< [1 4] | |
| `2 3 5` | [5] [2 8]< [3 6]< [1 4] | upTo(5) − upTo(2) = 24 − 13 | 11 |
| `2 1 7` | [5] [2 8]< [3 6]< [1 4] | upTo(7) − upTo(0) = 29 − 0 | 29 |

#### Java code

```java title="Approach 2: ranges with a direction, rebuilt every √n reversals"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] x;                                                // the array at the last rebuild, places 0..n-1
    final long[] prefix;                                    // prefix[i] = x[0] + ... + x[i - 1]
    final int[] from, to;                                   // piece i = the places from[i] .. to[i] - 1 of x
    final boolean[] back;                                   // back[i]: piece i is read from right to left
    int count;                                              // number of pieces

    Main(int[] x, int limit) {
        this.x = x;
        prefix = new long[x.length + 1];
        from = new int[2 * limit + 1];                      // each reversal adds at most two pieces
        to = new int[2 * limit + 1];
        back = new boolean[2 * limit + 1];
        start();
    }

    /** One piece: the whole array x. */
    void start() {
        for (int i = 0; i < x.length; i++) prefix[i + 1] = prefix[i] + x[i];
        from[0] = 0;
        to[0] = x.length;
        back[0] = false;
        count = 1;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        int limit = (int) Math.sqrt(n) + 1;                 // rebuild after this many reversals
        Main list = new Main(x, limit);

        StringBuilder out = new StringBuilder();
        int reversals = 0;
        for (int i = 0; i < m; i++) {
            int type = read(in), a = read(in), b = read(in);
            if (type == 2) {
                out.append(list.upTo(b) - list.upTo(a - 1)).append('\n');
            } else {
                list.reverse(list.cutAt(a - 1), list.cutAt(b) - 1);
                if (++reversals % limit == 0) list.rebuild();
            }
        }
        System.out.print(out);
    }


    /** The sum of the first k values of the current array. */
    long upTo(int k) {
        long sum = 0;
        int i = 0;
        while (i < count && k >= to[i] - from[i]) {         // the whole piece belongs to the sum
            sum += prefix[to[i]] - prefix[from[i]];
            k -= to[i] - from[i++];
        }
        if (k == 0) return sum;
        if (back[i]) return sum + prefix[to[i]] - prefix[to[i] - k];
        return sum + prefix[from[i] + k] - prefix[from[i]];
    }

    /** Makes sure that a piece starts behind the first k values, and returns its number. */
    int cutAt(int k) {
        int i = 0;
        while (i < count && k >= to[i] - from[i]) k -= to[i] - from[i++];
        if (k == 0) return i;                               // there is a border already
        System.arraycopy(from, i, from, i + 1, count - i);
        System.arraycopy(to, i, to, i + 1, count - i);
        System.arraycopy(back, i, back, i + 1, count - i);
        count++;
        if (back[i]) {                                      // the first k values are the last ones in x
            from[i] = to[i] - k;
            to[i + 1] = to[i] - k;
        } else {
            to[i] = from[i] + k;
            from[i + 1] = from[i] + k;
        }
        return i + 1;
    }

    /** Reverses the order of the pieces p to q, and the direction of each one. */
    void reverse(int p, int q) {
        for (int i = p; i <= q; i++) back[i] = !back[i];
        for (; p < q; p++, q--) {
            int f = from[p], t = to[p];
            boolean d = back[p];
            from[p] = from[q];
            to[p] = to[q];
            back[p] = back[q];
            from[q] = f;
            to[q] = t;
            back[q] = d;
        }
    }

    /** Writes out the current array and starts again with one piece. */
    void rebuild() {
        int[] fresh = new int[x.length];
        int size = 0;
        for (int i = 0; i < count; i++) {
            if (back[i]) for (int k = to[i] - 1; k >= from[i]; k--) fresh[size++] = x[k];
            else for (int k = from[i]; k < to[i]; k++) fresh[size++] = x[k];
        }
        x = fresh;
        start();
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) · √n)** in the worst case. There are never more than 2√n + 3 pieces. A question walks over the list twice, a reversal walks over it twice and changes at most all entries. The array is written out at most m / √n times, with O(n) steps each.

For 100,000 random operations with n = 200,000, I counted 44,635,798 passed pieces, about 446 per operation, and 112 rebuilds. On my laptop this took about 0.2 seconds. The slowest input I tried has 447 reversals, one fewer than a rebuild needs, and then 99,553 questions about the end of the array. It took between 0.23 and 0.27 seconds.

#### Space complexity

**O(n)** for the prefix sums, 1.6 MB as `long`, and a new array while writing out. The list itself has only about 2√n entries.

#### The bridge to the next approach

> "This is fast enough here. But to find a place, I still walk along the list, piece by piece. I'd like to jump over many pieces at once, with their number of values and their sum known. So I put them into a binary tree. A node stores the size and the sum of everything below it. I must be able to cut this tree at any place and join it again. And the direction becomes a note at a node that is valid for everything below it."

### Approach 3: A treap with sums and a waiting reversal (recommended)

#### What I say out loud

> "The array is stored in a treap: a binary tree that is read from left to right, with random priorities that keep it flat. Every node knows the size and the sum of its subtree. For each operation, I cut out the range a to b as a tree of its own. For a question, its sum is written at the root. For a reversal, I only flip a mark at the root. It says that everything below still has to be mirrored. The mark is pushed down when somebody visits the node."

#### Intuition

**The tree.** One node per value. Reading "left subtree, node, right subtree" gives the array. A node doesn't know its place. It follows from the sizes on the left. Each node also has a random priority, and the larger priority is always above. Because of this, the expected length of a path is O(log n). [[cses-cut-and-paste|Cut and Paste]] builds this structure step by step and proves the depth. Here is what I need from it:

- `split(t, k)` cuts a tree into the first k values and the rest. It goes down one path.
- `merge(s, t)` joins two trees, all values of s before all values of t. The root with the larger priority stays on top.

**The sums.** A node stores the sum of its subtree: sum on the left + own value + sum on the right. When a child changes, this is one addition per node on the path.

Example 2 at the start:

```mermaid title="The tree for 5 1 4 2 8 3 6: value, priority rank, sum of the subtree"
flowchart TD
    N1["1: rank 7, sum 29"] --> N5["5: rank 6, sum 5"]
    N1 --> N2["2: rank 5, sum 23"]
    N2 --> N4["4: rank 3, sum 4"]
    N2 --> N8["8: rank 4, sum 17"]
    N8 -->|right| N3["3: rank 2, sum 9"]
    N3 -->|right| N6["6: rank 1, sum 6"]
```

**Mirroring a tree.** To reverse the sequence of a tree, swap the left and the right child at *every* node. Try it with a node 2, a 4 on the left and an 8 on the right: `4 2 8` becomes `8 2 4`. For a large tree, that's a lot of swaps. But the sum and the size of the subtree don't change at all. So I can wait.

**The note.** `flip[t] = true` means exactly this: *every node in the subtree of t, t itself included, still has to swap its children.* The size and the sum at t are right already. Doing the work later, only where it is needed, is called **lazy propagation**.

When a method visits t and wants to use its children, it must first carry out the note. It swaps the two children of t. For everything deeper, it leaves the note at both children. This method is called `push`:

```text
before push(2)            after push(2)

     2  *                      2
   /   \                     /   \
  4     8                 8 *     4 *

read with the note:        read with the notes:
8 2 4                      8 2 4
```

The star is the note. Notice that the sequence is the same before and after. `push` doesn't change the array, it only moves the unfinished work one level down.

If a child has a note already, the two notes cancel. Mirroring twice is the same as not mirroring. That's why the note is *toggled*, not set.

#### Algorithm

1. Create a node per value and merge them one after the other.
2. For each operation, split after b, then split the first part after a − 1. This gives front, middle and behind.
3. For `2 a b`: print `sum[middle]`.
4. For `1 a b`: toggle `flip[middle]`.
5. Merge front, middle and behind in this order.
6. `split` and `merge` call `push(t)` before they use a child of t, and `update(t)` after they changed one.

#### Why it is correct

**What a tree means.** The sequence of a tree with notes is what you'd read after carrying out all notes. The claim is: before each operation, the sequence of the tree is the current array, and size and sum at each node are right for its subtree.

- `push(t)` doesn't change the sequence. A mirrored tree is: the mirrored right side, t, the mirrored left side. After the swap, the old right child is on the left with a toggled note. So it is read mirrored, as required. The same holds for the other side.
- `split` and `merge` decide by the children, and they do it after `push`. At this moment, left and right are the real ones. So both methods work as in a tree without notes.
- Toggling the note at the root of the middle part reverses exactly the places a to b. If the root had a note already, the two reversals cancel.
- Sizes and sums don't depend on the order of the children. So they are right even if a note is waiting. That's why the question can read `sum[middle]` directly.

**Why the waiting work never gets too much.** `push` is a constant number of steps, and it is only called for nodes that are visited anyway. The notes further down may wait for ever.

**The 30-second version to say to the interviewer:**

> "I store the array in a treap with subtree sizes and sums. For each operation I split out the range a to b. A question reads the sum at its root. A reversal toggles a mark at its root, which means that the whole subtree is mirrored. The mark is pushed down one level whenever split or merge visits the node: swap the children and toggle their marks. Sums and sizes don't change by mirroring. Everything is O(log n) expected per operation."

#### Dry run

Example 2. I write a tree as `(left root right)`, a point for an empty side, and a star behind a node with a waiting note.

| Operation | Front | Middle | Behind | Tree after merging | Output |
|---|---|---|---|---|---|
| start | | | | (5 1 (4 2 (. 8 (. 3 6)))) | |
| `2 2 5` | 5 | (. 1 (4 2 8)), sum 15 | (. 3 6) | (5 1 (4 2 (. 8 (. 3 6)))) | 15 |
| `1 2 5` | 5 | (. 1 (4 2 8)), sum 15 | (. 3 6) | ((. 5 (4 2* 8)) 1 (. 3 6)) | |
| `1 4 7` | (. 5 (8* 2 .)) | (4 1 (. 3 6)), sum 14 | empty | ((. 5 (8* 2 (. 3* 6))) 1 4*) | |
| `2 3 5` | (. 5 8) | (. 2 (6* 3 .)), sum 11 | (. 1 4*) | ((. 5 (8 2 (6* 3 .))) 1 4*) | 11 |
| `2 1 7` | empty | ((. 5 (8 2 (6* 3 .))) 1 4), sum 29 | empty | ((. 5 (8 2 (6* 3 .))) 1 4) | 29 |

Look at the row `1 2 5`. The middle part got a note at its root, the 1. While merging, the 1 was visited, so its note was carried out: the subtree `(4 2 8)` is now on its left and has the note itself. Nobody went deeper, so the note waits at the 2:

```mermaid title="After the first reversal: the note waits at the node 2"
flowchart TD
    N1["1: sum 29"] --> N5["5: sum 19"]
    N1 --> N3["3: sum 9"]
    N5 -->|right| N2["2 with a note: sum 14"]
    N3 -->|right| N6["6: sum 6"]
    N2 --> N4["4: drawn left, read right"]
    N2 --> N8["8: drawn right, read left"]
```

Read it with the note in mind: 5, then the mirrored subtree 8 2 4, then 1, 3, 6. That's the array `5 8 2 4 1 3 6`. The sum 14 of this subtree is right, although its children are still in the wrong order.

In the next operation, the split after 3 values goes through the node 2. There the note is carried out, and the 8 gets a note of its own. The 8 is a single node, so mirroring it changes nothing, but the program doesn't check that.

#### Java code

```java title="Approach 3: a treap with sums and waiting reversals (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final int[] value, left, right, size, priority;         // node v holds one value; 0 means "no node"
    final long[] sum;                                       // sum of all values in the tree of v
    final boolean[] flip;                                   // the whole tree of v still has to be reversed
    int first, rest;                                        // the two results of split

    Main(int n) {
        value = new int[n + 1];
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        sum = new long[n + 1];
        flip = new boolean[n + 1];
        int random = 2074;                                  // any start except 0
        for (int v = 1; v <= n; v++) {
            random ^= random << 13;                         // a small random generator (xorshift)
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        Main tree = new Main(n);
        int root = 0;
        for (int v = 1; v <= n; v++) {
            tree.value[v] = read(in);
            tree.update(v);                                 // a tree with one node
            root = tree.merge(root, v);
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < m; i++) {
            int type = read(in), a = read(in), b = read(in);
            tree.split(root, b);
            int behind = tree.rest;                         // the values after place b
            tree.split(tree.first, a - 1);
            int front = tree.first, middle = tree.rest;     // the places before a, and a to b
            if (type == 1) tree.flip[middle] ^= true;
            else out.append(tree.sum[middle]).append('\n');
            root = tree.merge(tree.merge(front, middle), behind);
        }
        System.out.print(out);
    }


    /** Cuts the tree t: the first k values go to the tree first, the others to the tree rest. */
    void split(int t, int k) {
        if (t == 0) {
            first = 0;
            rest = 0;
            return;
        }
        push(t);                                            // from here on, left and right are the real ones
        if (size[left[t]] < k) {                            // t is one of the first k values
            split(right[t], k - size[left[t]] - 1);
            right[t] = first;
            update(t);
            first = t;
        } else {                                            // t lies behind them
            split(left[t], k);
            left[t] = rest;
            update(t);
            rest = t;
        }
    }

    /** Joins two trees: all values of s, then all values of t. */
    int merge(int s, int t) {
        if (s == 0) return t;
        if (t == 0) return s;
        if (priority[s] > priority[t]) {
            push(s);
            right[s] = merge(right[s], t);
            update(s);
            return s;
        }
        push(t);
        left[t] = merge(s, left[t]);
        update(t);
        return t;
    }

    /** Carries out a waiting reversal at t, and hands it on to both sides. */
    void push(int t) {
        if (!flip[t]) return;
        int h = left[t];
        left[t] = right[t];
        right[t] = h;
        flip[left[t]] ^= true;                              // for the empty node 0 this does no harm
        flip[right[t]] ^= true;
        flip[t] = false;
    }

    void update(int t) {
        size[t] = size[left[t]] + 1 + size[right[t]];
        sum[t] = sum[left[t]] + value[t] + sum[right[t]];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Some details:

- `split` has two results, so it leaves them in the fields `first` and `rest`. The second split overwrites them. That's why `behind` is saved in between.
- Node 0 stands for "no node". Its size and its sum are 0, so `update` needs no special case. Its note may be toggled by `push`, but nobody ever reads it, because all methods stop at 0.
- The priorities come from a small random generator called **xorshift**. It never repeats a number for 200,000 nodes.

#### Time complexity

**O((n + m) log n)** expected. Each operation has two splits and two merges, and each of them goes along paths with an expected length of at most about 2 · ln n, that's 24 nodes for n = 200,000. At every node, there is a constant number of steps, `push` and `update` included.

In a counted run with 100,000 random operations, all splits and merges together made 92.5 calls per operation. The longest path in the first tree had 42 nodes. The program took between 0.11 and 0.22 seconds on my laptop for the inputs above.

The **worst case is O((n + m) · n)**, if the random priorities happen to form a chain. For input that was chosen without knowing the priorities, this is extremely unlikely. If somebody can read my seed and wants to do harm, I take a start value that they can't know, for example from the clock.

#### Space complexity

**O(n)**: per value five `int`, one `long` and one `boolean`, about 5.8 MB for 200,000 values. The recursion went at most 46 calls deep in my runs.

## 5. Comparison table

n = length of the array, m = number of operations. "Expected" means the average over the random priorities, for any fixed input. Approaches 1 and 2 don't use chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Reverse and add in the array | O(n) per operation | O(n · m) | O(1) |
| 2. Ranges with a direction | O(√n) per operation | O((n + m) · √n) | O(n) |
| 3. Treap with sums and notes | O(log n) per operation | O((n + m) · n), extremely unlikely | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Reverse and add in the array | Two short loops | Up to 2 · 10^10 steps | If n · m is up to some 10^8 |
| 2. Ranges with a direction | No tree, no randomness, sums from plain prefix sums | A long walk per operation; doesn't work if single values change often | If you don't trust yourself with split and merge |
| 3. Treap with sums and notes | Short paths; takes more operations easily | The notes must be handed down at the right moments | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. All operations have the same form: cut out, do one step at the root, join. The code for this is short, and new kinds of operations fit in without a new idea.

**Is it optimal?** Reading the input takes Ω(n + m). For the operations, log n is expected. I don't know a practical method that is better for both operations, and I wouldn't claim that none exists.

**When another one is better in practice:** Approach 2 was as fast as the treap in most of my measurements, and only about twice as slow in the worst input I tried. It is a serious solution for n around 10^5. For 10^7 values, its lists get long, and the treap wins.

**Where to stop:** after Approach 3. There is a tempting improvement: a question could walk down without cutting anything. It saves some work, but the same three lines for both operations are easier to get right.

## 7. Interview script: code it and test it

### What I say while coding

> "I write down what the note means, as a comment, before I write any code: the whole tree of v still has to be reversed. The size and the sum at v are right already."

> "`push` has three parts: swap my children, toggle the notes of both, delete my own note."

> "The rule for the other methods: push before I look at a child, update after I changed a child. In split, the push is the first line after the test for the empty tree. In merge, I only push the root that stays on top, because only its child is used."

> "Each operation cuts at b first and then at a − 1. For a question I read `sum[middle]`. For a reversal I toggle. After that, I always join, also after a question."

> "The sum is a `long`, because 200,000 times 10^9 doesn't fit into an `int`."

### Testing out loud

**A normal case, Example 1:** the first question cuts out 1, 3, 4 with the sum 8. The reversal puts a note at the root of `3 4 5 3`. The next question cuts through this part. On the way, the notes are carried out, and the middle part is 1, 3, 5 with the sum 9. It prints `8` and `9`. Correct.

**One value, `7` with `2 1 1`, `1 1 1`, `2 1 1`:** front and behind are empty each time. The reversal leaves a note at the only node. The next split carries it out and swaps two empty children. It prints `7` and `7`. Correct.

**The same reversal twice, `1 2 3 4` with `1 1 4`, `2 1 2`, `1 1 4`, `2 1 2`:** after the first reversal, the array is `4 3 2 1`, and the sum of the first two values is 7. After the second one, it is `1 2 3 4` again, and the sum is 3. It prints `7` and `3`. Correct.

**A reversal with a = b, `1 2 3 4 5` with `1 3 3`, `2 3 3`, `1 2 4`, `2 2 2`:** the first reversal puts a note at the node 3 and changes nothing. The second one gives `1 4 3 2 5`. It prints `3` and `4`. Correct.

**Large sums, three times 10^9 and a 0, with `2 1 3`, `1 1 4`, `2 1 1`, `2 1 4`:** it prints `3000000000`, then `0`, because the 0 is now at place 1, and then `3000000000`. Correct.

**Only zeros, `0 0 0` with `2 1 3`, `1 1 2`, `2 2 2`:** it prints `0` and `0`. Correct.

**No question, `1 2 3` with `1 1 2`, `1 2 3`:** the two reversals run, and nothing is printed. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have n = m = 10 and n = m = 1,000. So I also compared the programs with a plain loop on 3,000 random inputs. For n = 200,000 and m = 100,000, the test uses groups of three reversals that together rotate the array. Then prefix sums of the first array give the right answers. Approach 1 was left out there.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Current places, any mixture, size of the sums |
| Loops and prefix sums | 4 min | What a reversal destroys, and what survives |
| Ranges with a direction | 6 min | Order and directions flip; rebuild after √n |
| Treap | 6 min | Recap: split, merge, sizes, sums |
| The note | 6 min | Exact meaning, `push`, why sums stay right |
| Code | 12 min | `split`, `merge`, `push`, `update`, main loop |
| Test | 4 min | Example 1, the same reversal twice |
| Challenges and follow-ups | 4 min | |

**Where the time should go:** into the one sentence that defines the note. Every mistake with lazy notes comes from an unclear definition.

**If you get stuck:**

1. Leave out the reversals. A tree with sums, split and merge answers the questions. Then add the note.
2. If you don't know where `push` belongs, use the safe rule: it's the first line of every method that looks at `left[t]` or `right[t]`.
3. If the treap is too much, say so and write Approach 2. Explain that it needs about 450 steps per random operation, and that this is enough for these limits.

## 9. Interviewer challenges

### About the notes

#### You read the sum at the root while notes are still waiting below. Why is it right?

**What they are testing:** whether you know which stored values a waiting change affects.

**How to reason:** the sum is a property of the values in the subtree. What does mirroring change?

**What I say:** "Mirroring changes the order of the values, not the set of values. The sum and the size only depend on the set. So a waiting note can't make them wrong. This is different from a lazy 'add 5 to all', where the sum at the node must be changed at once."

**Nuance:** if I stored something that depends on the order, for example the best sum of a prefix, mirroring would matter. Then I'd also store the best sum of a suffix, and toggling a note would swap the two at once.

#### What happens if you forget the push in merge?

**What they are testing:** whether you placed the pushes by a rule or by trial.

**How to reason:** find the moment when a child is used while the note is waiting.

**What I say:** "Suppose the root s has a note and stays on top. Merge attaches t at the right side of s. But with the note, the right side is really the left one. So t would end up at the wrong end, and it would be mirrored too. I tried it: Example 1 gives 8 and 8 instead of 8 and 9."

**Nuance:** without the push in `split`, Example 1 is still right by luck. Example 2 prints 13 instead of 11. So one passed example doesn't prove that the notes are handled correctly.

### About the choice

#### Could a Fenwick tree or a segment tree do this?

**What they are testing:** whether you know why the usual tools for sums fail.

**How to reason:** in these trees, the blocks have fixed places. What would a reversal do to the blocks?

**What I say:** "Both have fixed blocks: a node always stands for the places l to r. If a reversal covers a whole block, I could mark it. But a reversal from 2 to 5 sends values from one block into another one, and a mark can't express that. I'd have to change up to n single values. I need a tree whose blocks can be cut anywhere."

**Nuance:** if every reversal covered exactly one block of the segment tree, a segment tree with swapped children would work. The statement allows any a and b.

#### Why do you cut the tree for a question? A question changes nothing.

**What they are testing:** whether you see unnecessary work and can judge it.

**How to reason:** what would a question look like without cutting?

**What I say:** "I could walk down and add up the sums on the left, like `upTo` in Approach 2. That visits two paths and changes nothing except for notes that are pushed down. It would be faster by some factor. I use split and merge for both, because then both operations share all their code, and it's fast enough."

**Nuance:** if questions are far more frequent than reversals, the walk is worth it. It could even run without pushing, if it carries the information "mirrored or not" along on the way down.

## 10. Follow-up questions the interviewer might ask

**"Print the minimum of the range instead of the sum."**
Store the minimum of the subtree. It doesn't depend on the order either, so nothing else changes. O(log n) expected per operation, O(n) space.

**"Add v to all values from a to b."**
A second note, "add v to everything below". When it is set at t, the value of t grows by v, and the sum by v · size at once. When it is pushed, both children get it. The two notes don't disturb each other, because adding doesn't depend on the order. [[cses-range-updates-and-sums|Range Updates and Sums]] explains such notes in a segment tree. O(log n) expected per operation.

**"Print the largest sum of neighbouring values within a range."**
Store four numbers per node: sum, best prefix, best suffix, and best part. [[cses-subarray-sum-queries|Subarray Sum Queries]] shows how to combine them. A reversal swaps best prefix and best suffix, at the moment when the note is set. O(log n) expected per operation.

**"Insert and delete values."**
Insert: split and merge with one new node in between. Delete: cut out one node and forget it. O(log n) expected per operation.

**"Print the final array too."**
Go through the tree from left to right, with `push` at each node before its children. O(n) for the output. The recursion depth is the depth of the tree, O(log n) expected.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Repairing prefix sums after a reversal.** All prefix sums inside the range can change, so a reversal costs up to n steps again.
- **Reversing the order of the pieces, but not their directions.** In Approach 2, both must change. `P Q` backwards is "Q backwards, P backwards".
- **Thinking that a note is a reversal of the children only.** It is about the whole subtree. That's why it must be handed down to both children.
- **An unclear note.** "This node was swapped" and "this node must be swapped" need different code. Choose one meaning and write it down.

### Implementation mistakes

> [!MISTAKE] Setting the children's notes to true instead of toggling them
> If a child has a waiting note already, a second one must cancel it. With `flip[left[t]] = true`, both examples on this page are still right by luck. For `1 2 3 4` with `1 2 4`, `1 1 4`, `2 2 2`, the program prints `4` instead of `3` (verified).

- **No push in split.** Example 2 prints `15`, `13`, `29` instead of `15`, `11`, `29` (verified).
- **No push in merge.** Example 1 prints `8` and `8` (verified).
- **`int` for the sums.** Three values of 10^9 give `-1294967296` instead of `3000000000` (verified).
- **Not joining the tree after a question.** The variable `root` then still points to a tree that was cut. Example 1 prints `8` and `11` (verified).
- **No update after a split.** The sum at the root still counts the values that were cut off. The first answer of Example 1 is `22` instead of `8` (verified).
- **Splitting at a instead of a − 1.** The value at place a is lost. Example 1 prints `7` and `6` (verified).
- **In Approach 2, forgetting that a piece can be read backwards when only a part of it is needed.** Example 2 prints `17` instead of `11` for the second question (verified).

## 12. Pattern recognition

**The pattern:** a range changes as a whole, and the stored value of the range survives the change. Then store the change as a note at the root of the range, and hand it down only when somebody looks inside.

**Signals in the problem statement:**

- "Reverse a subarray" together with questions about ranges.
- The operations refer to the current places, and they overlap.
- The question asks for something that doesn't depend on the order: a sum, a minimum, a count.
- 10^5 operations on 10^5 values.

**Related problems in this list:**

- [[cses-cut-and-paste|Cut and Paste]]: split and merge from the beginning, with the proof of the depth.
- [[cses-substring-reversals|Substring Reversals]]: the same reversal, where the final order is asked.
- [[cses-reversal-sorting|Reversal Sorting]]: the same tree, now it must also find a value.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: lazy notes in a segment tree with fixed blocks.
- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: sums with changes of single values, where a Fenwick tree is enough.

**Takeaway:** ask which stored values survive an operation. If the sum survives, the operation can wait.

## 13. 60-second revision card

**Key insight:** reversing a complete part doesn't change its sum. So cut out the part as a tree, toggle one note at its root, and join again.

**Invariant:** the tree, read with all its notes, is the current array. Size and sum are right at every node, also where a note is waiting.

**Complexity:** O((n + m) log n) expected time, O(n) space.

**Code skeleton:**

```java title="Reversals and Sums with a treap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] left, right, size, priority, value;
    long[] sum;
    boolean[] flip;
    int first, rest;

    Main(int n) {
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        flip = new boolean[n + 1];
        value = new int[n + 1];
        sum = new long[n + 1];
        for (int v = 1, random = 2074; v <= n; v++) {
            random ^= random << 13;
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), root = 0;
        Main t = new Main(n);
        for (int v = 1; v <= n; v++) {
            t.value[v] = read(in);
            root = t.merge(root, t.update(v));
        }
        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            int type = read(in), a = read(in), b = read(in);
            t.split(root, b);
            int behind = t.rest;
            t.split(t.first, a - 1);
            int front = t.first, middle = t.rest;
            if (type == 1) t.flip[middle] ^= true;
            else out.append(t.sum[middle]).append('\n');
            root = t.merge(t.merge(front, middle), behind);
        }
        System.out.print(out);
    }

    void split(int t, int k) {                              // first = k values, rest = the others
        if (t == 0) {
            first = rest = 0;
            return;
        }
        push(t);
        if (size[left[t]] < k) {
            split(right[t], k - size[left[t]] - 1);
            right[t] = first;
            first = update(t);
        } else {
            split(left[t], k);
            left[t] = rest;
            rest = update(t);
        }
    }

    int merge(int s, int t) {                               // the larger priority is the root
        if (s == 0 || t == 0) return s + t;
        if (priority[s] > priority[t]) {
            push(s);
            right[s] = merge(right[s], t);
            return update(s);
        }
        push(t);
        left[t] = merge(s, left[t]);
        return update(t);
    }

    void push(int t) {                                      // carry out the waiting reversal of t
        if (!flip[t]) return;
        int h = left[t];
        left[t] = right[t];
        right[t] = h;
        flip[left[t]] ^= true;
        flip[right[t]] ^= true;
        flip[t] = false;
    }

    int update(int t) {
        size[t] = size[left[t]] + 1 + size[right[t]];
        sum[t] = sum[left[t]] + value[t] + sum[right[t]];
        return t;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Push before you look at a child, update after you changed one.
- Toggle notes, never set them.
- `long` for the sums.
- Join the three parts again after a question too.

**What to say in one breath:** "The array is a treap with subtree sizes and sums. Every operation splits out the range a to b. A question reads the sum at the root, a reversal toggles a mark there. The mark means that the whole subtree is mirrored, and split and merge push it down one level when they pass. Mirroring doesn't change sizes or sums, so a waiting mark does no harm. O(log n) expected per operation."
