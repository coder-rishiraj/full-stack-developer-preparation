---
problemId: cses-reversal-sorting
title: Reversal Sorting
source: cses
sourceUrl: https://cses.fi/problemset/task/2075
difficulty: hard
patterns: [additional, construction, sorting, lazy-propagation, binary-search-tree]
relatedLessons: [a12-segment-trees, a6-bst, a3-comparator-sorting, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 55
---

## 1. Problem restatement

You get an array with the numbers 1 to n in some order, each exactly once. You may reverse any part of the array, as often as you like, but not more than n times. Find reversals that sort the array.

Print the number k of reversals. Then print k lines with two numbers a and b: "reverse the part from place a to place b". They are done in this order, and each one refers to the array as the previous ones left it.

**Example 1** (the CSES example)

```text
Input            Output
4                2
2 3 1 4          1 3
                 2 3
```

Reversing the places 1 to 3 gives `1 3 2 4`. Reversing the places 2 to 3 gives `1 2 3 4`.

**Example 2** (an extra example)

```text
Input            Output
6                3
4 6 2 1 5 3      1 4
                 3 6
                 4 5
```

The array goes from `4 6 2 1 5 3` to `1 2 6 4 5 3`, then to `1 2 3 5 4 6`, then to `1 2 3 4 5 6`.

There are many correct answers. Any list of at most n reversals that sorts the array is accepted. It doesn't have to be the shortest one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- The array is a permutation: it contains each number from 1 to n once.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two questions: which reversals do you choose, and how do you find their places fast enough?

**How to practise**

1. Set a timer for 55 minutes and talk out loud.
2. First find any rule that sorts the array with at most n reversals. Don't think about speed.
3. Write it with loops. How many steps does it take for n = 200,000?
4. For your rule, list the two things that are slow. They need different ideas.
5. Test with both examples, a sorted array, an array in falling order, and n = 1. Check your answer by carrying out the reversals.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> One reversal can bring one value to its final place, without disturbing the ones that are placed already. Which value would you place first? How many reversals does this take in total?

> [!HINT] Hint 2: the kind of tool you need
> Step i needs the current place of the value i, and it reverses the part from place i to there. Both must be fast although the array changes all the time. A balanced binary tree that is read from left to right can reverse a part with one mark. If each node also knows the smallest value below it, you can find the next value by walking down.

> [!HINT] Hint 3: almost the whole plan
> Keep the values that are not placed yet in a tree with subtree sizes, subtree minimums, random priorities and reverse marks. In step i, the minimum of the tree is i. Walk down to it and count the values before it: c. If c > 0, print i and i + c. Cut the tree into the part before i, the value i, and the part behind it. Drop i, mark the first part as reversed, and join the two parts.

**Check yourself before revealing the walkthrough**

- [ ] My answer sorts Example 1 and Example 2, even if it isn't the printed one
- [ ] A sorted array gives 0 reversals, or only harmless ones
- [ ] I never use more than n reversals, and I can say why
- [ ] n = 1 works
- [ ] I know how many steps one placed value costs

## 3. Interview script: understand the problem (≈4 min)

**Me:** I print a list of reversals that sorts the array. Do you want the smallest possible number?

**Interviewer:** No. At most n reversals, that's all.

**Me:** That helps a lot. So I can choose a simple rule and prove the limit once. And several answers are correct?

**Interviewer:** Yes. A program checks yours by carrying out the reversals.

**Me:** Do the places in the second line refer to the array after the first reversal?

**Interviewer:** Yes, always to the current array.

**Me:** Is it allowed to reverse a part with only one element?

**Interviewer:** Yes, a = b is a legal reversal. It counts, though.

**Me:** Then let me try a rule: bring the 1 to place 1, then the 2 to place 2, and so on. For Example 2:

```text
place        1  2  3  4  5  6
             4  6  2 [1] 5  3       the 1 is at place 4: reverse 1 to 4
             1 [2] 6  4  5  3       the 2 is at place 2 already
             1  2  6  4  5 [3]      the 3 is at place 6: reverse 3 to 6
             1  2  3  5 [4] 6       the 4 is at place 5: reverse 4 to 5
             1  2  3  4  5  6       5 and 6 are fine
```

**Me:** Each step reverses the part from place i to the place of the value i. The value lands at place i, and the places before i are not touched. That's at most one reversal per value. When n − 1 values are in place, the last one has only one place left. So n − 1 reversals are always enough.

**Interviewer:** Good. So the problem is solved?

**Me:** The choice is solved. The hard part is the speed. In every step I must find a value in an array that changes, and carry out a reversal.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | A step may not cost n. That would be up to 4 · 10^10 steps in total. |
| The array is a permutation of 1 to n | No equal values. The value i belongs to place i, so I don't need to sort anything to know the goal. |
| At most n reversals | One per value is allowed, but no more. Swapping neighbours, as in bubble sort, would need too many. |
| Time limit 1 s | Fast input, and all output lines collected before printing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any valid answer counts | I don't have to match the printed example. My tests must carry out the reversals instead of comparing text. |
| The number doesn't have to be minimal | A simple rule is enough. |
| Places refer to the current array | I need the place of a value at this moment, not at the start. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I print no reversal if a value is at its place already | A reversal with a = b would be legal too. Leaving it out makes the output shorter. |
| For a sorted array, `0` alone is a valid output | One of the stored official tests has this output. |

### Edge cases I will keep in mind

- n = 1.
- The array is sorted already.
- The array is in falling order: one reversal is enough.
- Two values in the wrong order.
- The next value is always at the very end: every step is as long as possible.

## 4. Think out loud: from first idea to best solution

> "Placing one value per reversal gives at most n − 1 reversals. In step i, I need the place of the value i, and I reverse from place i to there. With loops, both cost up to n steps. If I only write down which parts are read backwards, each step costs about √n. A tree with reverse marks does it in about log n, if it can also find the next value. Since I always look for the smallest value that is left, a minimum in each node is enough."

### Approach 1: Search and reverse in the array (too slow)

#### What I say out loud

> "For i from 1 to n, I search the value i, starting at place i. If it isn't there, I reverse the part from place i to the place where I found it, and note the two places."

#### Intuition

It's like selection sort: fix the smallest value, then the next one. Selection sort swaps two values. Here, a reversal has to do that job. It also turns around everything in between, but these values are not placed yet, so it doesn't matter.

#### Algorithm

1. For i = 1 to n: walk from place i to the right until the value i is found, at place p.
2. If p > i, reverse the places i to p and note the line "i p".
3. Print the number of lines, then the lines.

#### Why it is correct

**Invariant:** after step i, the places 1 to i hold the values 1 to i.

Before step i, the places 1 to i − 1 hold the smaller values. So the value i is at place i or later, and the search finds it. The reversal from i to p brings the value from p to i. It doesn't touch the places before i. So the invariant holds for i too. After step n, the array is sorted.

**The limit:** each step prints at most one reversal. In step n, the only place left is n, so nothing is printed there. That makes at most n − 1.

#### Dry run

Example 2.

| Step i | Array before | Place p of i | Printed | Array after |
|---|---|---|---|---|
| 1 | 4 6 2 1 5 3 | 4 | 1 4 | 1 2 6 4 5 3 |
| 2 | 1 2 6 4 5 3 | 2 | | 1 2 6 4 5 3 |
| 3 | 1 2 6 4 5 3 | 6 | 3 6 | 1 2 3 5 4 6 |
| 4 | 1 2 3 5 4 6 | 5 | 4 5 | 1 2 3 4 5 6 |
| 5 | 1 2 3 4 5 6 | 5 | | 1 2 3 4 5 6 |
| 6 | 1 2 3 4 5 6 | 6 | | 1 2 3 4 5 6 |

#### Java code

```java title="Approach 1: search and reverse in the array (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) x[i] = read(in);

        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int i = 1; i <= n; i++) {
            int p = find(x, i);
            if (p > i) {                                    // otherwise i is at its place already
                reverse(x, i, p);
                out.append(i).append(' ').append(p).append('\n');
                count++;
            }
        }
        System.out.print(count + "\n" + out);
    }

    /** The place of the value i. The places before i hold smaller values, so start there. */
    static int find(int[] x, int i) {
        int p = i;
        while (x[p] != i) p++;
        return p;
    }

    static void reverse(int[] x, int a, int b) {
        while (a < b) {
            int h = x[a];
            x[a++] = x[b];
            x[b--] = h;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The lines are collected in a `StringBuilder`, because the number of reversals must be printed first.

#### Time complexity

**O(n²)** in the worst case. Step i looks at up to n − i + 1 places and makes up to half as many swaps.

For a random array with n = 200,000, I counted 9,959,086,401 looks and 4,979,493,083 swaps. It took 9 seconds on my laptop. The worst case is `2 4 6 … 5 3 1`: first the even numbers upwards, then the odd numbers downwards. There the next value is always at the very end. That's twice as much work, and it took 18 seconds.

#### Space complexity

**O(1)** besides the array and the output.

#### The bridge to the next approach

> "Two things are slow: the search and the reversal. For the search, I could remember the place of each value. But a reversal changes the places of all values in the part, so keeping them up to date costs as much as the reversal itself. So the reversal is the real problem. I shouldn't move the values. I leave them in an old copy of the array and note which ranges of it are read, in which order and in which direction. In the old copy, the place of each value is fixed."

### Approach 2: Ranges of an old copy, and a fixed index for each value

#### What I say out loud

> "I keep an old copy of the array and a table: where is the value v in this copy? The current array is a list of ranges of the copy, each read forwards or backwards. To find the value i, I look up its index in the copy, and then I search the range that contains this index. To reverse, I cut the list at two places and turn the middle entries around. After about √n reversals, I write out the array, build a new table and start again."

#### Intuition

Example 2 as the program does it. `<` behind a range means that it is read backwards:

```text
old copy     4 6 2 1 5 3        index:  the 1 is at 3, the 3 is at 5

start        [4 6 2 1 5 3]
reverse 1 4  [4 6 2 1]<[5 3]            read: 1 2 6 4   5 3
reverse 3 6  [2 1]<[5 3]<[4 6]          read: 1 2   3 5   4 6
```

For the 3: its index in the copy is 5. The second range `[5 3]` contains the index 5. Before this range there are 4 values, and the 3 is the second one in it. So its place is 6. The table never changed, although the 3 will move.

[[cses-substring-reversals|Substring Reversals]] uses the same kind of list for a string. New here is the way back: from a value to its place.

#### Algorithm

1. `index[v]` = place of the value v in the copy. Start with one range.
2. `placeOf(v)`: walk over the ranges and add up their lengths until a range contains `index[v]`. Then add the distance inside this range, counted from the left, or from the right if the range is read backwards.
3. For i = 1 to n: `p = placeOf(i)`. If p > i, cut the list behind i − 1 and behind p values. Turn the entries in between around and flip their directions. Note "i p".
4. After every √n reversals, write out the array, compute the table again, and start with one range.

#### Why it is correct

**Invariant:** the ranges, read in the order of the list and in their directions, give the current array. Each index of the copy lies in exactly one range.

Turning around the order and the directions of some neighbouring ranges reverses exactly this part. A cut doesn't change what is read. So the invariant stays true.

`placeOf` finds the only range with the index of v. The values before it are the complete ranges before, plus the values inside the range that are read earlier. In a backwards range `from .. to - 1`, the value at `to - 1` is read first. So the value at `index` is number `to - index`.

The choice of the reversals is the same as in Approach 1.

#### Dry run

Example 2. The indices in the copy start at 0. Here `limit` is 3.

| Step i | List before | Index of i | Place p | Printed | List after |
|---|---|---|---|---|---|
| 1 | [4 6 2 1 5 3] | 3 | 4 | 1 4 | [4 6 2 1]< [5 3] |
| 2 | [4 6 2 1]< [5 3] | 2 | 2 | | [4 6 2 1]< [5 3] |
| 3 | [4 6 2 1]< [5 3] | 5 | 6 | 3 6 | [2 1]< [5 3]< [4 6] |
| 4 | [2 1]< [5 3]< [4 6] | 0 | 5 | 4 5 | [2 1]< [3]< [4]< [5] [6], then written out |
| 5 | [1 2 3 4 5 6] | 4 | 5 | | [1 2 3 4 5 6] |
| 6 | [1 2 3 4 5 6] | 5 | 6 | | [1 2 3 4 5 6] |

#### Java code

```java title="Approach 2: ranges of an old copy, rebuilt every √n reversals"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] x;                                                // the array at the last rebuild, places 0..n-1
    final int[] index;                                      // index[v] = place of the value v in x
    final int[] from, to;                                   // piece i = the places from[i] .. to[i] - 1 of x
    final boolean[] back;                                   // back[i]: piece i is read from right to left
    int count;                                              // number of pieces

    Main(int[] x, int limit) {
        this.x = x;
        index = new int[x.length + 1];
        from = new int[2 * limit + 1];                      // each reversal adds at most two pieces
        to = new int[2 * limit + 1];
        back = new boolean[2 * limit + 1];
        start();
    }

    /** One piece: the whole array x. */
    void start() {
        for (int i = 0; i < x.length; i++) index[x[i]] = i;
        from[0] = 0;
        to[0] = x.length;
        back[0] = false;
        count = 1;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);
        int limit = (int) Math.sqrt(n) + 1;                 // rebuild after this many reversals
        Main list = new Main(x, limit);

        StringBuilder out = new StringBuilder();
        int reversals = 0;
        for (int i = 1; i <= n; i++) {
            int p = list.placeOf(i);
            if (p > i) {
                list.reverse(list.cutAt(i - 1), list.cutAt(p) - 1);
                out.append(i).append(' ').append(p).append('\n');
                if (++reversals % limit == 0) list.rebuild();
            }
        }
        System.out.print(reversals + "\n" + out);
    }


    /** The current place (1..n) of the value v. */
    int placeOf(int v) {
        int before = 0, i = 0;
        while (index[v] < from[i] || index[v] >= to[i]) {   // v is not in piece i
            before += to[i] - from[i];
            i++;
        }
        if (back[i]) return before + to[i] - index[v];
        return before + index[v] - from[i] + 1;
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

**O(n · √n)** in the worst case. The list has at most 2√n + 3 ranges. Each step walks over it at most three times: once for the search and twice for the cuts. Writing out happens at most √n times with O(n) steps.

For a random array with n = 200,000, I counted 66,759,390 passed ranges in the searches and 111,630,746 in the cuts, together about 890 per value. It took 0.43 seconds on my laptop. That's inside the limit of 1 second, but a slower judge could make it close.

#### Space complexity

**O(n)** for the copy and the table. The list has about 2√n entries.

#### The bridge to the next approach

> "I still walk over hundreds of ranges, and I do it three times per value. In a balanced tree, a walk has about 20 nodes. Cutting and reversing in such a tree is known to work with a reverse mark. But how do I find a value? The tree is ordered by place, not by value. I can't compare and go left or right. What else do I know about the value i? It's the smallest one that isn't placed yet. So if every node knows the smallest value below it, I see at each node on which side it is."

### Approach 3: A treap that finds its smallest value (recommended)

#### What I say out loud

> "I keep only the values that are not placed yet, in a treap, in the order of their places. Every node stores the size of its subtree, the smallest value in it, and a mark 'this subtree is mirrored'. In step i, the smallest value of the whole tree is i. I walk down to it and count how many values stand before it. If there are c, I print i and i + c. Then I cut out the part before i, drop i itself, mirror the first part, and join it with the rest."

#### Intuition

**The tree.** A treap is a binary tree that stores a sequence: left subtree, node, right subtree. Each node has a random priority, and the larger priority is above. This makes the expected path length O(log n). `split(t, k)` cuts off the first k values, `merge(s, t)` joins two trees. [[cses-cut-and-paste|Cut and Paste]] builds all this from the beginning. In this program, the node number *is* the value, so I need no extra array for the values.

**The mark.** The sequence backwards is the tree with left and right swapped at every node. One mark at the root says that this is still to be done. Whoever visits a marked node swaps its children, passes the mark to both, and clears it. [[cses-substring-reversals|Substring Reversals]] explains it with pictures.

**What is new: the minimum.** Example 2 at the start, with the smallest value of each subtree:

```mermaid title="4 6 2 1 5 3: value, size of the subtree, smallest value below"
flowchart TD
    N3["3: size 6, min 1"] --> N2["2: size 5, min 1"]
    N2 --> N6["6: size 2, min 4"]
    N2 --> N5["5: size 2, min 1"]
    N6 -->|left| N4["4: size 1, min 4"]
    N5 -->|left| N1["1: size 1, min 1"]
```

I look for the 1. At the 3, the left subtree has the minimum 1, so I go left. At the 2, the left subtree has the minimum 4, so the 1 isn't there. It isn't the node itself either. So I go right, and the values 4, 6 and 2 are before it: that's 3. At the 5, the left subtree has the minimum 1. There it is. Three values stand before the 1, so it is at place 1 + 3 = 4.

Notice that the numbers of the places never appear in the tree. I only count what I leave on my left.

**Dropping what is done.** After step i, the value i is at place i for ever. No later reversal touches it. So I can remove it from the tree. Then the tree holds the places i + 1 to n, and its minimum is i + 1. This makes each step the same: look for the minimum of the whole tree.

```text
step i   tree:    [ part before i ]  i  [ part behind i ]
print    i and i + (length of the part before i)
next     tree:    [ part before i, mirrored ][ part behind i ]
```

Why is this the array after the reversal? Reversing the places i to p turns `part i` into `i, part mirrored`. The i is now the first one, and it's taken away.

#### Algorithm

1. Create the nodes with random priorities and merge them in the order of the array.
2. For i = 1 to n: `before = countBefore(root, i)`.
3. If `before > 0`, note the line "i, i + before".
4. Split after `before` values: the front, and a rest that starts with i. Split the rest after 1 value. The single node i is dropped.
5. Toggle the mark of the front, and merge the front with the part behind i.
6. `countBefore(t, i)`: push the mark at t. If the left subtree has the minimum i, go left. Otherwise add its size. If t is the value i, stop. If not, add 1 for t and go right.

#### Why it is correct

**Invariant:** before step i, the values 1 to i − 1 are at their places, and the tree holds the current places i to n in order.

The tree then contains exactly the values i to n, so its smallest value is i. `countBefore` keeps this up on its way: the value i is always in the subtree of t. If the minimum of the left subtree is i, it is on the left. Otherwise it's t itself, or it is on the right. The counter grows by all values that are passed on the left. So at the end it is the number of values between place i and the place p of the value i, and p = i + `before`.

If the program prints "i p", the reversal brings i to place i, and the values before it stand behind it in the opposite order. That's the mirrored front, followed by the old rest. If `before` is 0, the front is empty and nothing changes. So the invariant holds for i + 1.

**The marks don't disturb the minimum.** Mirroring changes the order in a subtree, not its values. So `min` and `size` are always right. Only left and right may be out of date, and that's why `countBefore` pushes before it looks at a child.

**The limit.** One line per value at most, and none for the value n, because the tree has only one node then. So there are at most n − 1 reversals.

**The 30-second version to say to the interviewer:**

> "I place the values 1, 2, 3 and so on. Step i reverses from place i to the current place of i, so each value costs at most one reversal, and n − 1 are enough. The unplaced values are in a treap, ordered by place, with subtree sizes, subtree minimums and lazy reverse marks. The next value is the minimum of the tree. I walk down to it and count what's on the left. Then I cut the tree there, drop the value, mirror the front, and merge. That's O(log n) expected per value."

#### Dry run

Example 2. A star is a waiting mark, a point is an empty side. The ranks of the priorities are 1: 4, 2: 5, 3: 6, 4: 3, 5: 1, 6: 2.

| Step i | Tree | Before i | Printed | Front | Behind | Tree after mirroring and merging |
|---|---|---|---|---|---|---|
| 1 | (((. 4 6) 2 (. 1 5)) 3 .) | 3 | 1 4 | ((. 4 6) 2 .) | (5 3 .) | ((. 2 (6* 4 5)) 3 .) |
| 2 | ((. 2 (6* 4 5)) 3 .) | 0 | | empty | ((6 4 5) 3 .) | ((6 4 5) 3 .) |
| 3 | ((6 4 5) 3 .) | 3 | 3 6 | (6 4 5) | empty | (6 4* 5) |
| 4 | (6 4* 5) | 1 | 4 5 | 5 | 6 | (5* 6 .) |
| 5 | (5* 6 .) | 0 | | empty | 6 | 6 |
| 6 | 6 | 0 | | empty | empty | empty |

After step 1, the tree reads 2, 6, 4, 5, 3. These are the places 2 to 6 of the array `1 2 6 4 5 3`.

Step 4 shows why the search has to push:

```mermaid title="Before step 4: the mark at the root means 5 4 6, not 6 4 5"
flowchart TD
    N4["4 with a mark: min 4"] --> N6["6: drawn left, read right"]
    N4 --> N5["5: drawn right, read left"]
```

The tree is drawn as `6 4 5`, but the mark says that the array is `5 4 6`. Here, one value stands before the 4 in both readings, so a missing push would go unnoticed in this example. In general, the two sides have different sizes.

#### Java code

```java title="Approach 3: a treap that finds its smallest value (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final int[] left, right, size, priority;                // node v is the value v; 0 means "no node"
    final int[] min;                                        // the smallest value in the tree of v
    final boolean[] flip;                                   // the whole tree of v still has to be reversed
    int first, rest;                                        // the two results of split

    Main(int n) {
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        min = new int[n + 1];
        flip = new boolean[n + 1];
        min[0] = Integer.MAX_VALUE;                         // an empty tree has no smallest value
        int random = 2075;                                  // any start except 0
        for (int v = 1; v <= n; v++) {
            random ^= random << 13;                         // a small random generator (xorshift)
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
            size[v] = 1;
            min[v] = v;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Main tree = new Main(n);
        int root = 0;
        for (int i = 1; i <= n; i++) root = tree.merge(root, read(in));

        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int i = 1; i <= n; i++) {                      // the tree holds the places i to n
            int before = tree.countBefore(root, i);         // how many values stand before i
            if (before > 0) {
                out.append(i).append(' ').append(i + before).append('\n');
                count++;
            }
            tree.split(root, before);
            int front = tree.first;
            tree.split(tree.rest, 1);                       // first is now the value i alone: it stays at place i
            tree.flip[front] ^= true;
            root = tree.merge(front, tree.rest);
        }
        System.out.print(count + "\n" + out);
    }



    /** How many values stand before the value i, which is the smallest one in the tree t. */
    int countBefore(int t, int i) {
        int before = 0;
        while (true) {
            push(t);
            if (min[left[t]] == i) {
                t = left[t];
            } else {
                before += size[left[t]];
                if (t == i) return before;
                before++;                                   // t itself stands before i as well
                t = right[t];
            }
        }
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
        min[t] = Math.min(t, Math.min(min[left[t]], min[right[t]]));
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Things to point out:

- `min[0]` is the largest `int`, not 0. An empty side must never look like the place of the smallest value.
- `root = tree.merge(root, read(in))` uses the value as the node number. The priorities belong to the values, and they are random, so they have nothing to do with the order of the input.
- `countBefore` is a loop. `split` and `merge` are recursive, but only as deep as one path.
- After the second split, `first` is the single node i. The program doesn't use it any more.

#### Time complexity

**O(n log n)** expected. Building is n merges. Each step has one walk down, two splits and one merge. The expected length of each path is at most about 2 · ln n, that's 24 nodes for n = 200,000, and it gets shorter when the tree shrinks.

For a random array with n = 200,000, I counted 55.9 calls of `split` and `merge` per value, without the building. The program took 0.23 seconds on my laptop, and 0.11 seconds for the worst case of Approach 1.

The **worst case is O(n²)**, if the random priorities happen to form a chain. For an input that doesn't depend on my priorities, this is extremely unlikely.

#### Space complexity

**O(n)**: five `int` and one `boolean` per value, about 4.2 MB, and the output. The recursion went at most 46 calls deep in my run.

#### The bridge to the next approach

> "This is my answer. The search works because I always need the smallest value. If somebody asks for the place of *any* value, the minimum doesn't help. Then I'd start at the node of the value and climb up to the root. There is a tree that does this very naturally and needs no random numbers."

### Alternative: A splay tree that starts at the value

#### What I say out loud

> "I know the node of the value i: it's node i. If every node knows its parent, I can climb from there to the root. A splay tree does more than climb: it turns the node upwards until it is the root. Then everything on its left stands before it, and the size of the left side gives the place. The left part is a tree of its own already, so I don't even have to cut."

#### Intuition

A **rotation** exchanges a node with its parent and keeps the order from left to right:

```text
        p                      v
      /   \                  /   \
     v     C     becomes    A     p
   /   \                        /   \
  A     B                      B     C

read:  A v B p C            read:  A v B p C
```

**Splaying** a node means rotating it up to the root, in pairs of steps. If the node and its parent are both left children, or both right children, the parent is rotated first, then the node. Otherwise the node is rotated twice. This detail makes long paths shorter: after the walk, the nodes on it are only about half as deep.

After splaying i, the tree is: values before i on the left, i at the root, values behind i on the right. To place i, I take these two subtrees, mirror the left one, and join them. For joining, I splay the last node of the left tree. It becomes the root without a right side, and the right tree goes there.

#### Algorithm

1. The first tree is a chain: each value gets the value before it as its left child. A chain needs no recursion to build.
2. `splay(v)`: collect the nodes from v up to the root. Push their marks, starting at the root. Then rotate v up to the root.
3. For i = 1 to n: splay i. Let c be the size of its left side. If c = 0, cut off i and go on.
4. Otherwise note "i, i + c". Cut off i, and mark the left side as mirrored.
5. Find the last value of the left side, pushing marks on the way down. Splay it, and hang the right side under it.

#### Why it is correct

A rotation doesn't change the order from left to right, as the drawing shows. So the tree always holds the places i to n in order, as in Approach 3. After the splay, the left side of i contains exactly the values that stand before it.

The marks must be pushed before the first rotation, from the root down to v. When a node is pushed, no mark is waiting above it any more. After that, all nodes on the path have their real children, and rotations can use them.

The last value of a tree has no right child. After splaying it, everything else is on its left. So the right side is free for the other tree.

#### Dry run

Example 2.

| Step i | Tree after splaying i | Left size | Printed | Tree without i, joined again |
|---|---|---|---|---|
| start | | | | (((((4 6 .) 2 .) 1 .) 5 .) 3 .) |
| 1 | (((4 6 .) 2 .) 1 (. 5 3)) | 3 | 1 4 | ((2 6 .) 4 (. 5 3)) |
| 2 | (. 2 (. 6 (. 4 (. 5 3)))) | 0 | | (. 6 (. 4 (. 5 3))) |
| 3 | ((. 6 (4 5 .)) 3 .) | 3 | 3 6 | ((4 5* .) 6 .) |
| 4 | (5 4 6) | 1 | 4 5 | (. 5 6) |
| 5 | (. 5 6) | 0 | | 6 |
| 6 | 6 | 0 | | empty |

In step 1, the left side is 4, 6, 2. Mirrored it is 2, 6, 4. The last value of it is the 4, so 4 becomes the root, and `(. 5 3)` goes to its right.

#### Java code

```java title="Alternative: a splay tree that starts at the value"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final int[] left, right, parent, size;                  // node v is the value v; 0 means "no node"
    final boolean[] flip;                                   // the whole tree of v still has to be reversed
    final int[] way;                                        // the nodes from v up to the root

    Main(int n) {
        left = new int[n + 1];
        right = new int[n + 1];
        parent = new int[n + 1];
        size = new int[n + 1];
        flip = new boolean[n + 1];
        way = new int[n + 1];
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        Main tree = new Main(n);
        int top = 0;
        for (int i = 1; i <= n; i++) {                      // the first tree is a chain: each value above the one before
            int v = read(in);
            tree.setLeft(v, top);
            tree.update(v);
            top = v;
        }

        StringBuilder out = new StringBuilder();
        int count = 0;
        for (int i = 1; i <= n; i++) {                      // the tree holds the places i to n
            tree.splay(i);
            int front = tree.left[i], behind = tree.right[i];
            tree.parent[front] = 0;                         // take the value i out
            tree.parent[behind] = 0;
            if (front == 0) continue;                       // i is at place i already
            out.append(i).append(' ').append(i + tree.size[front]).append('\n');
            count++;
            tree.flip[front] ^= true;
            int last = tree.last(front);
            tree.splay(last);                               // now last is the root and has no right side
            tree.setRight(last, behind);
            tree.update(last);
        }
        System.out.print(count + "\n" + out);
    }



    /** The last value in the tree t. */
    int last(int t) {
        push(t);
        while (right[t] != 0) {
            t = right[t];
            push(t);
        }
        return t;
    }

    /** Turns v upwards until it is the root of its tree. */
    void splay(int v) {
        int length = 0;
        for (int u = v; u != 0; u = parent[u]) way[length++] = u;
        while (length > 0) push(way[--length]);             // from the root down to v
        while (parent[v] != 0) {
            int p = parent[v], g = parent[p];
            if (g != 0) rotate((left[g] == p) == (left[p] == v) ? p : v);
            rotate(v);
        }
    }

    /** Swaps v with its parent p. The order of the values stays the same. */
    void rotate(int v) {
        int p = parent[v], g = parent[p];
        boolean pIsLeft = left[g] == p;
        if (left[p] == v) {
            setLeft(p, right[v]);
            setRight(v, p);
        } else {
            setRight(p, left[v]);
            setLeft(v, p);
        }
        if (g == 0) parent[v] = 0;
        else if (pIsLeft) setLeft(g, v);
        else setRight(g, v);
        update(p);
        update(v);
    }

    void setLeft(int p, int child) {
        left[p] = child;
        parent[child] = p;                                  // parent[0] is never read
    }

    void setRight(int p, int child) {
        right[p] = child;
        parent[child] = p;
    }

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
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n)** in the worst case, for all steps together. This is a known result about splay trees: any sequence of m splays on a tree with n nodes takes O((n + m) log n) steps. It is an **amortized** bound: a single splay can be long, but not many of them.

You can see this in the first step. The tree starts as a chain of 200,000 nodes, and in a random array the longest way up had 157,040 nodes. Still, all steps together made only 6,553,237 rotations, about 33 per value. It took 0.20 seconds on my laptop.

#### Space complexity

**O(n)**: five `int` arrays and one `boolean` array. No recursion is used.

## 5. Comparison table

n = length of the array. "Expected" is the average over the random priorities, for any fixed input. Only Approach 3 uses random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search and reverse in the array | O(n²) | O(n²) | O(1) |
| 2. Ranges of an old copy | O(n · √n) | O(n · √n) | O(n) |
| 3. Treap with minimums | O(n log n) | O(n²), extremely unlikely | O(n) |
| Alternative: splay tree | O(n log n) | O(n log n) | O(n) |

The output with up to n − 1 lines is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search and reverse in the array | Short, shows the rule clean and simple | 18 seconds in the worst case | To explain the rule, or for n up to some 10,000 |
| 2. Ranges of an old copy | Loops and short arrays only | Three walks per value, the slowest of the fast ones | If you don't remember a balanced tree |
| 3. Treap with minimums | Short methods, the search is one loop | Only finds the smallest value; needs random numbers | The answer in an interview |
| Alternative: splay tree | Finds the place of any value; guaranteed total time; no recursion | Rotations with parent links are easy to get wrong | If any value may be asked, or chance isn't allowed |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the rule from Approach 1 first, with its proof. Then Approach 3 for the speed. These are two separate results, and the first one is worth points on its own.

**Is it optimal?** In time, reading the input and printing up to n − 1 lines takes Ω(n) in the worst case. I don't claim that O(n log n) is the best possible bound.

The *number* of reversals is not minimal, and it doesn't have to be. For `4 1 2 3`, my rule needs 3 reversals: `1 2`, `2 3`, `3 4`. Two are enough: reverse 1 to 4, then 1 to 3. Finding the smallest number is a different and much harder problem. It is known to be NP-hard for permutations like these. But the limit can't be much lower: I searched all permutations up to n = 7 by computer, and for each n there is one that needs n − 1 reversals, for example `3 1 4 2`.

**When another one is better in practice:** if you want no random numbers and a guaranteed bound, take the splay tree. In my measurements, both trees were equally fast.

**Where to stop:** after Approach 3. Don't try to save reversals.

## 7. Interview script: code it and test it

### What I say while coding

> "The node number is the value. So `min[v]` starts as v, and I need no array for the values."

> "`min[0]` must be larger than every value. Then the test `min[left[t]] == i` is false for an empty side."

> "`push` first: swap the children, toggle both marks, clear mine. Then `split` and `merge`, with a push before each use of a child."

> "In `countBefore`, I push at every node before I look at the left side. Otherwise I'd count the wrong side."

> "I print `i + before`, because the tree starts at place i. The first i − 1 places are not in the tree any more."

> "I collect the lines and count them, because the number has to come first."

### Testing out loud

**A normal case, Example 1:** the tree reads 2, 3, 1, 4. Two values stand before the 1, so the first line is `1 3`. The front 2, 3 is mirrored, and the tree reads 3, 2, 4. One value stands before the 2: the line `2 3`. Then 3, 4 is in order. It prints `2`, `1 3`, `2 3`. Carried out: `1 3 2 4`, `1 2 3 4`. Correct.

**n = 1:** the only step finds 0 values before the 1. It prints `0`. Correct.

**Sorted, `1 2 3 4 5`:** in each step the minimum is the first value of the tree. It prints `0`. Correct.

**Falling order, `5 4 3 2 1`:** four values stand before the 1, so the first line is `1 5`. The front is mirrored, and the tree reads 2, 3, 4, 5. All other steps find 0. It prints `1` and `1 5`. Correct.

**Two values, `2 1`:** one value stands before the 1. It prints `1` and `1 2`. Correct.

**The next value is always last, `2 4 6 5 3 1`:** the steps find 5, 4, 3, 2 and 1 values before. It prints `5` and the lines `1 6`, `2 6`, `3 6`, `4 6`, `5 6`. Five reversals, and 6 are allowed. Correct.

**Official tests:** all programs on this page give valid answers for the 12 CSES tests stored with this site (n = 10 and n = 1,000). My own test carries out the printed reversals and checks that the array is sorted, with at most n reversals. It covers all 5,913 permutations with n ≤ 7, 1,000 random ones, and seven kinds of arrays with n = 200,000. Approach 1 ran only on three of them, where it has little to do.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any valid answer, at most n, current places |
| The rule | 6 min | One reversal per value, invariant, why n − 1 |
| Slow version | 3 min | Two loops, O(n²), what exactly is slow |
| Ranges of a copy | 4 min | Idea only: fixed index, directions, √n |
| Tree | 9 min | Order by place, mark, minimum, dropping i |
| Code | 13 min | `push`, `split`, `merge`, `countBefore`, main loop |
| Test | 4 min | Example 1, falling order |
| Challenges and follow-ups | 3 min | |

**Where the time should go:** first the rule, and say it's proved. Then the search. The question "how do I find a value in a tree that isn't ordered by value?" is the heart of this problem.

**If you get stuck:**

1. If you find no rule, think of selection sort. Which step of it can a reversal imitate?
2. If the search blocks you, write down what is special about the value you look for. It's the smallest one left.
3. If you run out of time, Approach 2 is a complete answer within the limits. At least say how it finds the place of a value.

## 9. Interviewer challenges

### About the rule

#### Why do you never need more than n − 1 reversals?

**What they are testing:** whether you can prove a limit, not only observe it.

**How to reason:** find something that grows with each reversal and has a natural end.

**What I say:** "Each reversal puts one more value to its final place, and no later reversal touches it, because step i only works on the places from i on. After the values 1 to n − 1 are placed, only one place and one value are left, and they belong together. So there are at most n − 1 reversals."

**Nuance:** I could also print a reversal `i i` for values that are in place already. That gives exactly n lines, which is still allowed. With one more it would be wrong.

#### Isn't reversing the values in between a problem? You destroy parts that were nearly sorted.

**What they are testing:** whether you know which properties your solution needs, and which it doesn't.

**How to reason:** what does the proof use about the unplaced values?

**What I say:** "The proof only needs that the unplaced values are somewhere behind place i − 1. Their order doesn't matter. It's true that a better choice could save reversals. For `4 1 2 3`, I need 3 and the best is 2. But the task only sets a limit of n."

**Nuance:** in the worst case, saving isn't possible anyway. `3 1 4 2` needs 3 reversals, whatever you do. I checked this with a search over all possibilities.

### About the tree

#### How can you search for a value in a tree that is ordered by place?

**What they are testing:** the central idea of the solution.

**How to reason:** at each node, I need a safe decision between left, here, and right. What information gives it?

**What I say:** "I don't search for an arbitrary value. The value i is the smallest one in the tree. If the minimum of the left subtree is i, it's there. If not, it is the node itself or on the right. The minimum of a subtree doesn't change by mirroring. So waiting marks don't make it wrong, and I only push them to know which side is really left."

**Nuance:** for an arbitrary value, I'd store parent links and climb up from its node. The marks on the way must be handled from the top down first. The splay tree does exactly this.

#### Do you have to remove the placed values? Couldn't they stay in the tree?

**What they are testing:** whether you see the simplification and its reason.

**How to reason:** what would change in the search and in the cuts?

**What I say:** "They could stay. Then I'd cut the tree into three parts, before i, i to p, and behind, as in the other reversal problems. But the minimum of the whole tree would always be 1. I'd have to search only among the places from i on. Removing the value keeps every step the same, and the tree gets smaller."

**Nuance:** nothing is really deleted. The node i is only not merged again. In a language without garbage collection nothing would leak either, because all nodes are entries of arrays.

## 10. Follow-up questions the interviewer might ask

**"Print the inverse: reversals that turn the sorted array into the given one."**
Print the same reversals in the opposite order. Each reversal undoes itself, so going backwards leads from the sorted array to the given one. O(n log n) expected, O(n) space.

**"The array can contain equal values, or any numbers."**
Give each element its place in the sorted order as a new value, and equal ones from left to right. Then it is a permutation. O(n log n) for the sort, O(n) space.

**"Only reversals that start at place 1 are allowed."**
This is known as **pancake sorting**. Bring the largest value to the front, then reverse the part that isn't fixed yet, and it lands at the end. That's at most 2 reversals per value, about 2n in total. With the same kind of tree, using maximums: O(n log n) expected.

**"Swap two values instead of reversing a part."**
Much easier: put each value to its place with one swap and remember the places in an array. A swap only changes two places. O(n) time. The smallest number of swaps is n minus the number of cycles of the permutation.

**"Someone else gives you the reversals. Print the final array."**
That's [[cses-substring-reversals|Substring Reversals]] with numbers instead of letters. O((n + m) log n) expected.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to find the smallest number of reversals.** Nobody asks for it, and it's a much harder problem.
- **Using the places from the start.** After the first reversal, many values are somewhere else. The place must be the current one.
- **Sorting with neighbour swaps.** Each swap is a reversal of length 2, but an array in falling order needs n(n − 1) / 2 of them. That's far above n.
- **Believing that a table "value to place" solves everything.** It makes the search fast, but each reversal has to repair up to n entries.
- **Forgetting that the places in between are turned around.** Then you print reversals for an array that doesn't exist. Without the mark on the front, the program prints only `1 3` for Example 1, and the array ends as `1 3 2 4` (verified).

### Implementation mistakes

> [!MISTAKE] Printing the place inside the tree instead of the place in the array
> The tree starts at place i, not at place 1. With `1 + before`, Example 2 gives the lines `1 4`, `3 4`, `4 2`. The last one isn't even a legal reversal (verified).

- **No push in the search.** Both examples are still right by luck. For `5 4 3 2 1`, the program walks to a wrong side and never ends (verified).
- **`min[0] = 0`.** Then an empty subtree lowers the minimum of its parent to 0. The search never finds the value i and doesn't end (verified).
- **Not computing `min` again after a change.** The search follows an old minimum and doesn't end either (verified).
- **Setting the children's marks to true instead of toggling.** For `2 4 6 5 3 1`, the program prints only four reversals, and the array isn't sorted (verified).
- **In the splay tree, forgetting to push from the root down.** Example 2 gives only `1 4` and `3 6`, and the array isn't sorted (verified).
- **In the splay tree, rotating only the node itself, without the pairs of steps.** The answers are right, but the guarantee is lost. For a sorted array with n = 200,000, my program didn't finish within 10 seconds, instead of 0.1 (verified).
- **Comparing your output with the example.** Any valid answer counts. Test by carrying out the reversals.

## 12. Pattern recognition

**The pattern:** build a solution step by step, one element per step, with a proof that nothing already done is destroyed. Then ask which questions a step needs, and choose a structure that answers exactly these.

**Signals in the problem statement:**

- "You can construct any solution that has at most n …": a simple rule with one operation per element is expected.
- The operations change the places of many elements at once.
- Each step needs the smallest or the next element, together with its place.
- n is 2 · 10^5, so simulating with loops is too slow.

**Related problems in this list:**

- [[cses-substring-reversals|Substring Reversals]]: the reverse mark, explained from the beginning.
- [[cses-cut-and-paste|Cut and Paste]]: split, merge, and why random priorities keep the tree flat.
- [[cses-reversals-and-sums|Reversals and Sums]]: the same tree with sums instead of minimums.
- [[cses-hotel-queries|Hotel Queries]]: walking down a tree with the help of a stored maximum.
- [[cses-inversion-sorting|Inversion Sorting]]: another problem about sorting under a rule.

**Takeaway:** separate the rule from the simulation. First prove which operations you choose. Then make each step fast.

## 13. 60-second revision card

**Key insight:** one reversal places one value: reverse from place i to the current place of i. The value i is always the smallest one left, so a tree with minimums finds it.

**Invariant:** before step i, the values 1 to i − 1 are at their places, and the tree holds the places i to n in order.

**Complexity:** O(n log n) expected time, O(n) space, at most n − 1 reversals.

**Code skeleton:**

```java title="Reversal Sorting with a treap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] left, right, size, priority, min;
    boolean[] flip;
    int first, rest;

    Main(int n) {
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        flip = new boolean[n + 1];
        min = new int[n + 1];
        min[0] = n + 1;
        for (int v = 1, random = 2075; v <= n; v++) {
            random ^= random << 13;
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), root = 0, count = 0;
        Main t = new Main(n);
        for (int i = 1; i <= n; i++) root = t.merge(root, t.update(read(in)));
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= n; i++) {
            int before = t.countBefore(root, i);
            if (before > 0) {
                out.append(i).append(' ').append(i + before).append('\n');
                count++;
            }
            t.split(root, before);
            int front = t.first;
            t.split(t.rest, 1);                             // drops the value i
            t.flip[front] ^= true;
            root = t.merge(front, t.rest);
        }
        System.out.print(count + "\n" + out);
    }

    int countBefore(int t, int i) {                         // values before i, the smallest one in t
        int before = 0;
        while (true) {
            push(t);
            if (min[left[t]] == i) {
                t = left[t];
            } else {
                before += size[left[t]];
                if (t == i) return before;
                before++;
                t = right[t];
            }
        }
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
        min[t] = Math.min(t, Math.min(min[left[t]], min[right[t]]));
        return t;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The place in the array is i + `before`.
- `min[0]` must be larger than all values.
- Push in the search too.
- Print the number of reversals first.

**What to say in one breath:** "I bring the values 1, 2, 3 and so on to their places, one reversal each, so n − 1 are enough. The unplaced values are in a treap ordered by place, with sizes, minimums and reverse marks. The next value is the minimum. I walk down to it, count the values before it, and print i and i plus this count. Then I cut there, drop the value, mirror the front and merge. O(log n) expected per value."
