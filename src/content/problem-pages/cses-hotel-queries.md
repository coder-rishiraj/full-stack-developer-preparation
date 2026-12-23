---
problemId: cses-hotel-queries
title: Hotel Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1143
difficulty: medium
patterns: [range-queries, segment-tree, tree-descent, binary-search]
relatedLessons: [a12-segment-trees, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n hotels on a street, numbered from 1 to n. You know how many free rooms each one has. Then m groups of tourists arrive one after another. A group needs a certain number of rooms, all in the same hotel. Each group gets the first hotel, counted from the start of the street, that has enough free rooms. The rooms are then taken. For each group, print the number of its hotel, or 0 if no hotel has enough rooms.

**Example 1** (the CSES example)

- Input: `8 5`, then the hotels `3 2 4 1 5 5 2 6`, then the groups `4 4 7 1 1`
- Output: `3 5 0 1 1`
- Why: the first group needs 4 rooms, and hotel 3 is the first one that has them. After that, hotel 3 is full, so the second group goes to hotel 5. No hotel has 7 rooms. The two single guests both fit into hotel 1.

**Example 2** (an extra example)

- Input: `5 6`, then the hotels `2 5 3 5 4`, then the groups `3 3 3 5 2 2`
- Output: `2 3 4 0 1 2`
- Why: three groups of 3 take hotels 2, 3 and 4. Now the free rooms are 2, 2, 0, 2, 4, so a group of 5 fits nowhere. The last two groups fill the hotels 1 and 2.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- 1 ≤ h_i ≤ 10^9 free rooms in each hotel at the start.
- 1 ≤ r_i ≤ 10^9 rooms for each group.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The task describes its own solution, and a direct program is short. The work lies in finding the same hotel without looking at all the hotels before it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the direct solution. Invent an input for which it is as slow as possible.
3. A group walks past 100 hotels, and all of them are too small. Which single number about these 100 hotels would have saved the walk?
4. That number can change when a group moves in. How expensive is it to correct?
5. Test with both examples, with one hotel, and with a group that fits nowhere.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the first half of the street. What must you know about it to decide whether the wanted hotel is there? You don't need to know which hotel it is.

> [!HINT] Hint 2: the kind of tool you need
> The largest number of free rooms in one hotel decides whether a part of the street can be skipped. Store this maximum for the whole street, for each half, for each quarter, and so on. This is a segment tree with maximums.

> [!HINT] Hint 3: almost the whole plan
> If the maximum of the whole street is too small, the answer is 0. Otherwise start at the root. If the left child's maximum is large enough, go to the left child, otherwise go to the right child. At the bottom you stand on the hotel. Subtract the rooms there. Then go back up and compute the maximum of each parent again from its two children.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3 5 0 1 1
- [ ] A group that needs exactly the free rooms of a hotel gets it
- [ ] A hotel with 0 rooms is never chosen
- [ ] After a group that fits nowhere, a smaller group can still find a hotel
- [ ] I can say why the chosen hotel is the first one, not only one that fits

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each group takes the first hotel with enough rooms. First means the smallest number, not the smallest hotel that fits?

**Interviewer:** The smallest number.

**Me:** So in the example, a guest who needs one room goes to hotel 1 with 3 rooms, although hotel 4 has exactly one. Good, I'll never choose by size. Can a hotel take several groups?

**Interviewer:** Yes, as long as there are rooms left.

**Me:** I'll follow the example by hand.

```text
hotel            1   2   3   4   5   6   7   8
free             3   2   4   1   5   5   2   6
group of 4               ^                         hotel 3, 0 left
free             3   2   0   1   5   5   2   6
group of 4                       ^                 hotel 5, 1 left
free             3   2   0   1   1   5   2   6
group of 7                                         none: print 0
group of 1       ^                                 hotel 1, 2 left
group of 1       ^                                 hotel 1, 1 left
```

**Me:** Something to notice: after the big groups went far down the street, the small ones came back to hotel 1. So I can't move a pointer to the right and forget the hotels behind it.

**Interviewer:** Correct. And do I get to see all groups first?

**Me:** I could read them all, but the order matters, since each group changes the hotels for the next one. I'll handle them one by one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | Walking along the street for each group can take 4 · 10^10 steps. I need something like log n steps per group. |
| h_i, r_i ≤ 10^9 | Rooms are only taken away, so all numbers stay between 0 and 10^9. `int` is enough. |
| r_i ≥ 1 | A full hotel with 0 rooms can never be chosen. So 0 is also a safe value for places without a hotel. |
| Time limit 1 s | There are up to 400,002 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| "First" means the smallest hotel number | I search by position, with a condition on the size. A structure sorted by size doesn't answer this. |
| A hotel can take several groups | I subtract the rooms and keep the hotel. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A group that fits nowhere changes nothing | It gets 0, and the next group sees the same hotels. |
| Rooms are never given back | The task only speaks of taking rooms. My solution could handle it anyway. |
| The answers may be printed on one line with spaces | The example shows it. |

### Edge cases I will keep in mind

- One hotel.
- A group that needs exactly the free rooms, so that 0 are left.
- Only the last hotel is large enough, and n is not a power of two.
- A group that fits nowhere, followed by one that fits.
- Values of 10^9.

## 4. Think out loud: from first idea to best solution

> "Each group asks for a position: the first hotel with at least r rooms. The direct way looks at one hotel after another. To skip a whole part of the street, I need to know that no hotel in it is large enough. One number tells me this: the maximum. So I store maximums of parts, and the question is which parts."

### Approach 1: Walk along the street (too slow)

#### What I say out loud

> "For each group I start at hotel 1 and stop at the first one with enough rooms. I subtract the rooms. If I reach the end, the answer is 0."

#### Intuition

It does what the statement says. The array always shows the current number of free rooms.

#### Algorithm

1. Read the free rooms.
2. For each group, go through the hotels 1, 2, 3, … until one has at least `need` rooms.
3. If there is one, subtract `need` there and print its number. Otherwise print 0.

#### Why it is correct

All hotels before the chosen one were looked at and were too small. So it is the first one that fits. If the loop reaches the end, every hotel was too small.

#### Dry run

Example 1.

| Group | Hotels looked at | Answer | Free rooms afterwards |
|---|---|---|---|
| 4 | 1, 2, 3 | 3 | `3 2 0 1 5 5 2 6` |
| 4 | 1, 2, 3, 4, 5 | 5 | `3 2 0 1 1 5 2 6` |
| 7 | all 8 | 0 | `3 2 0 1 1 5 2 6` |
| 1 | 1 | 1 | `2 2 0 1 1 5 2 6` |
| 1 | 1 | 1 | `1 2 0 1 1 5 2 6` |

The second group looks at the hotels 1 and 2 again, and they are still too small.

#### Java code

```java title="Approach 1: walk along the street (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int[] free = new int[n + 1];                        // hotels 1..n
        for (int i = 1; i <= n; i++) free[i] = read(in);

        StringBuilder out = new StringBuilder();
        for (int g = 0; g < m; g++) {
            int need = read(in);
            int hotel = walk(free, need);
            if (hotel > 0) free[hotel] -= need;
            out.append(hotel).append(' ');
        }
        System.out.println(out);
    }

    /** The first hotel with at least this many free rooms, or 0. */
    static int walk(int[] free, int need) {
        for (int i = 1; i < free.length; i++) {
            if (free[i] >= need) return i;
        }
        return 0;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers quickly, and one `StringBuilder` collects the output.

#### Time complexity

**O(n · m)** in the worst case. If each hotel has 1 room and each group needs 2, every group walks along the whole street. That is 4 · 10^10 comparisons. At a rough 10^8 simple steps per second, this takes several minutes.

#### Space complexity

**O(1)** besides the array of rooms. The output needs O(m), here and in all other approaches.

#### The bridge to the next approach

> "Most of the walk goes past hotels that are too small. If I knew that the largest hotel among the next 400 has 3 rooms, a group of 4 could skip all of them with one comparison. So I store maximums for blocks of hotels."

### Approach 2: Maximums of blocks

#### What I say out loud

> "I cut the street into blocks of √n hotels and store the maximum of each block. A group skips blocks until a maximum is large enough. The hotel must be in this block, so I walk there. Then I compute the maximum of this one block again."

#### Intuition

A maximum answers exactly the question I have: "is there any hotel here that is large enough?" If the maximum is too small, all hotels of the block are. If it is large enough, at least one hotel is.

```text
hotel         1   2 | 3   4 | 5   6 | 7   8
free          3   2 | 4   1 | 5   5 | 2   6
maximum         3   |   4   |   5   |   6

group of 4    skip     walk
                       3: 4 rooms, enough
```

Notice that the sum of a block would not help: block 1 has 5 free rooms together, but no hotel with 4.

#### Algorithm

1. Let `size` be √n, rounded down. Compute the maximum of each block.
2. For a group, skip blocks as long as their maximum is smaller than `need`.
3. If no block is left, the answer is 0. Otherwise walk through this block to the first hotel with enough rooms.
4. Subtract the rooms, and compute the maximum of this block from its hotels.

#### Why it is correct

A skipped block has no hotel that fits. So the first fitting hotel is not in any of them. The block where I stop has a hotel with `max` rooms, so the walk ends inside the block, and it ends at the first hotel that fits. Only this block has changed, so all other maximums are still right.

#### Dry run

Example 1, `size` = 2. The maximums are `3 4 5 6`.

| Group | Blocks skipped | Hotel | Rooms left there | Maximums afterwards |
|---|---|---|---|---|
| 4 | 1 | 3 | 0 | `3 1 5 6` |
| 4 | 1, 2 | 5 | 1 | `3 1 5 6` |
| 7 | all 4 | 0 | | `3 1 5 6` |
| 1 | none | 1 | 2 | `2 1 5 6` |
| 1 | none | 1 | 1 | `2 1 5 6` |

After the second group, block 3 still has the maximum 5, because hotel 6 has 5 rooms.

#### Java code

```java title="Approach 2: maximums of blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int size = (int) Math.sqrt(n);                      // hotels per block
        int[] free = new int[n];                            // hotels from 0
        for (int i = 0; i < n; i++) free[i] = read(in);
        int[] max = new int[(n - 1) / size + 1];            // max[c] = most free rooms in one hotel of block c
        for (int c = 0; c < max.length; c++) max[c] = blockMax(free, size, c);

        StringBuilder out = new StringBuilder();
        for (int g = 0; g < m; g++) {
            int need = read(in), c = 0, hotel = 0;
            while (c < max.length && max[c] < need) c++;    // skip blocks without a large enough hotel
            if (c < max.length) {
                int i = c * size;
                while (free[i] < need) i++;                 // must stop inside this block
                free[i] -= need;
                max[c] = blockMax(free, size, c);
                hotel = i + 1;
            }
            out.append(hotel).append(' ');
        }
        System.out.println(out);
    }

    /** The largest number of free rooms in one hotel of block c. */
    static int blockMax(int[] free, int size, int c) {
        int best = 0;
        for (int i = c * size; i < Math.min(free.length, (c + 1) * size); i++) best = Math.max(best, free[i]);
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · √n).** For n = 200,000 there are 448 blocks with up to 447 hotels. A group looks at up to 448 maximums, walks through one block, and reads this block again. That is at most 1,341 steps, so at most 2.7 · 10^8 for all groups.

By the rough rule of 10^8 simple steps per second, that's more than one second. The steps are short loops over arrays, though. When every group had to go to the last hotel, three runs on one laptop took 0.1 to 0.2 seconds, including the start of the JVM (JDK 17). This input is not the worst one, since the last block has only 191 hotels.

#### Space complexity

**O(√n)** besides the array of rooms: 448 maximums.

#### The bridge to the next approach

> "Skipping blocks is a walk again, only with larger steps. I'd like to skip a large part of the street at once. The question 'is there a hotel with enough rooms among the first x?' has a useful form: if the answer is yes for x, it's yes for every larger x. So I can use binary search on x. For that, I need the maximum of the first x hotels quickly, although the numbers change. That's what a segment tree does."

### Approach 3: Segment tree with binary search

#### What I say out loud

> "I build a segment tree with maximums. For a group, I search for the smallest x such that the maximum of the hotels 1 to x is at least `need`. This x is the first hotel that fits. Each step of the search asks the tree for one range."

#### Intuition

A **[[a12-segment-trees|segment tree]]** is a binary tree over the array. Each leaf is one hotel, and each inner node stores the maximum of its two children. So a node knows the largest hotel in its block. A change corrects one node per level, and the maximum of a range is put together from at most two nodes per level. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] explains this from the beginning, with minimums.

The maximums of the first x hotels never go down when x grows:

```text
x                       1   2   3   4   5   6   7   8
free rooms of hotel x   3   2   4   1   5   5   2   6
maximum of 1..x         3   3   4   4   5   5   5   6
at least 4?            no  no  yes yes yes yes yes yes
                                ^
                        the first yes is hotel 3
```

Notice the bottom row: first only "no", then only "yes". That is the shape a [[a3-binary-search|binary search]] needs. The free rooms themselves are not sorted, so I can't search in them directly.

#### Algorithm

1. Build the tree: leaves for the hotels, each parent is the larger one of its children.
2. For a group, look at the root. If it is smaller than `need`, the answer is 0.
3. Otherwise search between `low = 1` and `high = n`. For the middle x, ask the tree for the maximum of 1 to x. If it is at least `need`, set `high = x`, otherwise `low = x + 1`.
4. The hotel is `low`. Subtract the rooms in its leaf, and compute all nodes above it again.

#### Why it is correct

Let f be the first hotel that fits. It exists, because the root is large enough. If the maximum of 1 to x is at least `need`, then a fitting hotel is among the first x, so f ≤ x. If not, f > x. So f always stays between `low` and `high`, and the search ends with `low = high = f`.

#### Dry run

Example 1.

| Group | Root | Steps of the search | Hotel |
|---|---|---|---|
| 4 | 6 | 1..8: max of 1..4 is 4, yes. 1..4: max of 1..2 is 3, no. 3..4: max of 1..3 is 4, yes | 3 |
| 4 | 6 | 1..8: max of 1..4 is 3, no. 5..8: max of 1..6 is 5, yes. 5..6: max of 1..5 is 5, yes | 5 |
| 7 | 6 | none, the root is too small | 0 |
| 1 | 6 | 1..8: max of 1..4 is 3, yes. 1..4: max of 1..2 is 3, yes. 1..2: max of 1..1 is 3, yes | 1 |
| 1 | 6 | the same steps with the maximums 2, 2, 2 | 1 |

#### Java code

```java title="Approach 3: segment tree with binary search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] node = new int[2 * leaves];                   // node[v] = larger one of node[2v] and node[2v + 1]
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.max(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int g = 0; g < m; g++) {
            int need = read(in), hotel = 0;
            if (node[1] >= need) {
                int low = 1, high = n;                      // the first good hotel is in low..high
                while (low < high) {
                    int mid = (low + high) / 2;
                    if (rangeMax(node, leaves, leaves + mid - 1) >= need) high = mid;
                    else low = mid + 1;
                }
                hotel = low;
                int v = leaves + hotel - 1;
                node[v] -= need;
                for (v /= 2; v >= 1; v /= 2) node[v] = Math.max(node[2 * v], node[2 * v + 1]);
            }
            out.append(hotel).append(' ');
        }
        System.out.println(out);
    }

    /** The largest value in the leaves l..r. */
    static int rangeMax(int[] node, int l, int r) {
        int best = 0;
        while (l <= r) {
            if (l % 2 == 1) best = Math.max(best, node[l++]);
            if (r % 2 == 0) best = Math.max(best, node[r--]);
            l /= 2;
            r /= 2;
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · log² n).** The search has up to 18 steps for n = 200,000, and each step asks for a range, which takes O(log n). I counted the worst case over all possible hotels: a search uses up to 213 nodes. All groups together stay below about 6.5 · 10^7 rounds of the loop in `rangeMax`.

#### Space complexity

**O(n)**: 524,288 `int` values, about 2.1 MB.

#### The bridge to the next approach

> "This is fast enough. But look at the first step of the search: the maximum of hotels 1 to 4 is one node, the left child of the root. The next step asks for 1 to 2, or for 1 to 6. For 1 to 6 the tree looks at the first four hotels again, although I know already that they are all too small. The search and the tree cut the street at the same places. So I don't need two tools. I can walk down the tree itself."

### Approach 4: Walk down the segment tree (recommended)

#### What I say out loud

> "I start at the root. If its maximum is too small, nobody can take the group. Otherwise I look at the left child. If its maximum is large enough, the first hotel is on the left, and I go there. If not, it must be on the right. After 18 steps I'm at a leaf. I subtract the rooms and repair the maximums on the way back up."

#### Intuition

At each node there is only one question: is there a hotel on the left that fits? If yes, it comes before everything on the right. So I never need to look into both halves.

Here is the way of the first group of Example 1, which needs 4 rooms:

```mermaid title="Group of 4: from the root down to hotel 3"
flowchart TD
    N1["node 1: hotels 1–8, max 6"] -->|"left has 4: go left"| N2["node 2: hotels 1–4, max 4"]
    N1 --- N3["node 3: hotels 5–8, max 6"]
    N2 --- N4["node 4: hotels 1–2, max 3"]
    N2 -->|"left has only 3: go right"| N5["node 5: hotels 3–4, max 4"]
    N5 -->|"left has 4: go left"| L10["leaf 10: hotel 3, 4 rooms"]
    N5 --- L11["leaf 11: hotel 4, 1 room"]
```

Notice that node 3 with its larger maximum is never entered. It would lead to a hotel that fits, but not to the first one.

After the group has moved in, only the nodes on this way can have a new maximum:

```text
                 before                       after
node 1             6                            6
nodes 2, 3      4      6                     3      6
nodes 4 to 7  3   4  5   6                 3   1  5   6
hotels       3 2 4 1 5 5 2 6              3 2 0 1 5 5 2 6
                 ^                            ^
```

#### Algorithm

1. Take the smallest power of two that is at least n as the number of leaves. Unused leaves hold 0. Fill the inner nodes from the bottom up with the larger one of their children.
2. For a group, compare the root with `need`. If the root is smaller, the answer is 0.
3. Start at v = 1. While v is an inner node, go to the left child 2v. If its maximum is smaller than `need`, go one to the right, to 2v + 1.
4. The hotel is v − leaves + 1. Subtract `need` from this leaf.
5. Go to v / 2 again and again, and compute each maximum from both children, up to the root.

#### Why it is correct

**Invariant:** the first hotel that fits lies below node v.

- **At the root** it is true, because its maximum is at least `need`. So a fitting hotel exists.
- **Left child large enough:** then a fitting hotel is on the left. All hotels on the left have smaller numbers than those on the right. So the first one is on the left.
- **Left child too small:** then no hotel on the left fits. But by the invariant the first one is below v. So it is on the right. I don't need to compare the right child.
- **At a leaf** only one hotel is left, so it is the one.

**The maximums stay right:** taking rooms changes one leaf. Only its ancestors have this leaf below them, and all of them are computed again, from the bottom up.

**An unused leaf is never reached:** its value is 0, and every group needs at least 1 room.

**The 25-second version to say to the interviewer:**

> "Each node stores the largest number of free rooms in its part of the street. If the left half has a hotel that is large enough, the first one is there, because everything on the left comes before the right. If not, it must be on the right. So I go down with one comparison per level, to exactly the first hotel that fits. Then I subtract the rooms and correct the maximums on the way up. That's about 36 steps per group."

#### Dry run

Example 1. The nodes 1 to 7 start with `6 4 6 3 4 5 6`.

| Group | Way down | Answer | Repairs on the way up |
|---|---|---|---|
| 4 | root 6. Node 2 has 4: left. Node 4 has 3: right, to node 5. Leaf 10 has 4: left | 3 | leaf 10 = 0, node 5 = 1, node 2 = 3, node 1 = 6 |
| 4 | root 6. Node 2 has 3: right, to node 3. Node 6 has 5: left. Leaf 12 has 5: left | 5 | leaf 12 = 1, node 6 = 5, node 3 = 6, node 1 = 6 |
| 7 | root 6 is too small | 0 | none |
| 1 | root 6. Node 2 has 3, node 4 has 3, leaf 8 has 3: always left | 1 | leaf 8 = 2, node 4 = 2, node 2 = 2, node 1 = 6 |
| 1 | root 6. Node 2 has 2, node 4 has 2, leaf 8 has 2: always left | 1 | leaf 8 = 1, node 4 = 2, node 2 = 2, node 1 = 6 |

In the last row, node 4 stays at 2, because hotel 2 still has two rooms.

#### Java code

```java title="Approach 4: walk down the segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        int leaves = 1;
        while (leaves < n) leaves *= 2;                     // a power of two, so that all levels are full
        int[] node = new int[2 * leaves];                   // node[v] = larger one of node[2v] and node[2v + 1]
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.max(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int g = 0; g < m; g++) {
            out.append(assign(node, leaves, read(in))).append(' ');
        }
        System.out.println(out);
    }

    /** Gives the group rooms in the first hotel that has enough. Returns the hotel, or 0. */
    static int assign(int[] node, int leaves, int need) {
        if (node[1] < need) return 0;                       // even the largest hotel is too small
        int v = 1;
        while (v < leaves) {
            v *= 2;                                         // the left child
            if (node[v] < need) v++;                        // nothing there, so it is in the right child
        }
        int hotel = v - leaves + 1;
        node[v] -= need;
        for (v /= 2; v >= 1; v /= 2) node[v] = Math.max(node[2 * v], node[2 * v + 1]);
        return hotel;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m log n).** For n = 200,000 there are 262,144 leaves. A group makes one comparison at the root, 18 on the way down, and computes 18 nodes on the way up. For 200,000 groups that is about 7.4 · 10^6 steps, far below the rough 10^8 per second.

#### Space complexity

**O(n)**: one array with 524,288 `int` values, about 2.1 MB. There is no recursion.

## 5. Comparison table

n = number of hotels, m = number of groups. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk along the street | O(sum of the hotels looked at) | O(n · m) | O(1) |
| 2. Maximums of blocks | O(n + m · √n) | O(n + m · √n) | O(√n) |
| 3. Segment tree with binary search | O(n + m log² n) | O(n + m log² n) | O(n) |
| 4. Walk down the segment tree | O(n + m log n) | O(n + m log n) | O(n) |

The array of rooms and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk along the street | Five lines, the statement as code | 4 · 10^10 steps if nothing fits | If the street is short, and as a reference for tests |
| 2. Maximums of blocks | No tree, easy to get right | Over a thousand steps per group in the worst case | If you can't write a tree, or as a step on the way |
| 3. Tree with binary search | Uses two tools you may know already | More code and more steps than Approach 4 | If you only have a finished tree that answers ranges |
| 4. Walk down the tree | One comparison per level, short code | You need access to the nodes of the tree | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the walk, say that a maximum lets you skip a part of the street, and draw the tree for eight hotels.

**Is it optimal?** In the worst case a correct program has to read essentially all n hotels and m groups, so O(n + m) is a lower bound. The tree adds a factor of about 37 small steps per group. For these limits nothing is gained by going lower.

**When another one is better in practice:** for a few hundred hotels the plain walk is fine and has no structure that can get out of date.

**Where to stop:** after Approach 4. If you came up with Approach 3 first, say that it's fast enough, and then offer to save the binary search.

## 7. Interview script: code it and test it

### What I say while coding

> "`node[v]` is the largest number of free rooms in one hotel below v. It's not a sum, because a group can't be split."

> "The number of leaves is a power of two. Hotel i is the leaf `leaves + i - 1`. The unused leaves stay 0, which means no rooms."

> "I check the root first. The walk down relies on the promise that a hotel exists. Without this check, it would end at some leaf that is too small."

> "In the loop I go to the left child. If it's too small, I add 1 and I'm at the right child."

> "The comparison is `<`, not `<=`: a hotel with exactly the needed rooms is large enough."

> "On the way up I take the maximum of both children. I can't subtract `need` from the parents, because another hotel may hold the maximum."

### Testing out loud

**A normal case, Example 1:** group 4 goes to leaf 10, hotel 3. The next group of 4 finds node 2 with 3, so it goes to the right half and to hotel 5. The group of 7 stops at the root. The single guests go to hotel 1. It prints `3 5 0 1 1`. Correct.

**One hotel, `5`, with the groups `6 3 2 1`:** there is one leaf, and it is the root. 6 is too many: 0. The group of 3 leaves 2 rooms, and the group of 2 leaves 0. Then the root is 0, and 1 is too many. The loops for going down and up don't run. It prints `0 1 1 0`. Correct.

**Exactly the free rooms, `4 4 4` with `4 4 4 1`:** the first group gets hotel 1, which then has 0 rooms. The second one sees leaf 4 with 0 and goes to hotel 2. The third one sees node 2 with 0 and goes to hotel 3. For the last one the root is 0. It prints `1 2 3 0`. Correct.

**Only the last hotel, `1 1 1 1 9` with `5 5 4`:** there are 8 leaves, three of them unused. The first group goes from node 2 with 1 over to node 3 with 9, then to node 6 and leaf 12: hotel 5, with 4 rooms left. The second group stops at the root with 4. The third one takes the last 4 rooms. It prints `5 0 5`. This is also the case of a group that fits nowhere, followed by one that fits. Correct.

**Values of 10^9, twice, with `1000000000 1000000000 1`:** both hotels are filled exactly. It prints `1 2 0`. The numbers never get larger than at the start, so `int` is enough. Correct.

**Official tests:** the site stores seven small CSES tests for this problem, with at most 10 hotels and 10 groups. All programs on this page pass them. As they are small, I also compared all programs with a plain loop on 1,500 random small inputs. Approaches 2, 3 and 4 also ran with n = m = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | First by number, several groups per hotel |
| Walk | 4 min | Code in words, the case where nothing fits |
| Maximums of parts | 6 min | Why a maximum lets you skip, blocks |
| Tree and way down | 9 min | Eight hotels, one group down and up |
| Code | 8 min | Build, root check, down, up |
| Test | 5 min | Example, one hotel, exact fit |
| Challenges and follow-ups | 8 min | Why first, why not sorted by size |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "if the left half has a hotel that fits, the first one is there".

**If you get stuck:**

1. Ask what you'd like to know about a hundred hotels in a row before walking past them.
2. If the walk down isn't clear, write the binary search over the first x hotels first. Then compare its steps with the tree.
3. If you can't write a tree at all, write blocks of √n hotels. The idea is the same with two levels.

## 9. Interviewer challenges

### About the idea

#### How do you know that you find the first hotel and not only one that fits?

**What they are testing:** whether you can say the invariant of the walk down.

**How to reason:** what is true about the hotels that you leave behind at each step?

**What I say:** "When I go left, I leave out the right half. All its numbers are larger, and there is a hotel on the left that fits. When I go right, I leave out the left half, and there no hotel fits. So I never leave out the first one. At the end one hotel is left."

**Nuance:** if I looked at the right child first, I'd get the *last* hotel that fits. For Example 1 this prints `8 6 0 8 8` (I ran it).

#### Why don't you keep the hotels in a structure sorted by free rooms, such as a TreeMap?

**What they are testing:** whether you notice which order the question is about.

**How to reason:** what does a search for "at least 1 room" return in a map sorted by rooms?

**What I say:** "It returns the smallest hotel that is large enough, and not the first one on the street. In Example 1, the single guest would go to hotel 4 with one room. The answers would be 3 5 0 4 5 instead of 3 5 0 1 1. The question has two conditions: enough rooms, and the smallest number. The tree is ordered by number and knows the maximum for the other condition."

**Nuance:** for the rule "take the tightest hotel", a sorted structure is the right one. [[cses-concert-tickets|Concert Tickets]] is a problem of that kind.

#### A group fits nowhere. Can you stop there, since later groups can't fit either?

**What they are testing:** whether you add assumptions that aren't given.

**How to reason:** are the groups sorted?

**What I say:** "No. The next group may be smaller. In Example 1, a group of 7 gets 0, and after it two single guests get hotel 1. What I can say is this: free rooms only go down. So once a group of 7 fits nowhere, no later group of 7 or more fits either. But the root check covers this with one comparison."

**Nuance:** the same mistake exists in another form: a pointer that moves along the street and never comes back. It prints `3 5 0 0 0` for Example 1 (I ran it).

### About the costs

#### Your binary search was fast enough. Why change it?

**What they are testing:** whether you can judge an improvement honestly.

**How to reason:** compare the steps, the code and the risk.

**What I say:** "With 200,000 hotels, a search used up to 213 nodes, and the walk down makes 18 comparisons. Both are fine for one second. I change it because the code gets shorter, not because I must. The function for ranges disappears."

**Nuance:** the walk down needs the condition to fit the stored number. "Is there a value of at least r?" can be answered by a maximum. For a condition that can't be answered per node, the binary search wouldn't help either.

## 10. Follow-up questions the interviewer might ask

**"Groups also leave, and their rooms become free again."**
Add the rooms to the leaf and repair the nodes above it, as after an arrival. Remember the hotel and the size of each group. O(log n) per event, O(n + m) space.

**"Assign the last hotel with enough rooms, not the first."**
Look at the right child first, and go left only if it is too small. O(log n) time, O(n) space.

**"A group wants the first hotel with enough rooms, starting from hotel a."**
Begin at the leaf of a. While the node is too small, go to the next block on the right: go up as long as v is a right child, then take v + 1. If a block is large enough, walk down in it as before. Stop with 0 if you leave the tree on the right. O(log n) time, O(n) space.

**"Take the hotel with the fewest free rooms that are still enough."**
Keep pairs (free rooms, hotel number) in a `TreeSet`. Find the first pair with at least r rooms, remove it, and insert it with fewer rooms. O(log n) per group, O(n) space.

**"A group may be split over several hotels, always filling the first free rooms on the street."**
Keep a pointer to the first hotel that isn't full, and the total number of free rooms. If the total is too small, print 0. Otherwise take rooms from the hotel at the pointer and move on when it's full. Each hotel gets full only once, so all groups together take O(n + m) steps, with O(1) extra space. The total can reach 2 · 10^14, so it needs `long`.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing by size.** The tightest hotel is not the first one. Example 1 then gives `3 5 0 4 5` (verified).
- **A pointer that only moves right.** Example 1 gives `3 5 0 0 0` (verified). A small group may fit into a hotel that was too small for the one before.
- **Storing sums.** A block with five free rooms in total may have no hotel with four.
- **Binary search directly in the rooms.** They are not sorted. If the search compares hotel x itself instead of the maximum of 1 to x, Example 1 gives `5 6 0 1 1` (verified).

### Implementation mistakes

> [!MISTAKE] No check at the root
> Without `if (node[1] < need) return 0;`, the walk always ends at some leaf. Example 1 prints `3 5 8 1 1` instead of `3 5 0 1 1` (verified). The group of 7 is put into hotel 8, which then has −1 rooms. If n is not a power of two, the answer can be a hotel that doesn't exist.

- **`<=` instead of `<` when going down.** An exact fit is refused. For the hotels `4 4 4` and a group of 4, the program prints `4`, an unused leaf (verified).
- **Not repairing the nodes above the leaf.** Example 1 prints `3 4 0 1 1` (verified): the second group of 4 is sent to hotel 4, which has one room.
- **Subtracting `need` from all ancestors.** This works for sums, not for maximums. Example 1 prints `3 0 0 5 5` (verified).
- **Hotel number off by one.** The leaves start at `leaves`, and hotels are counted from 1. With `v - leaves`, Example 1 prints `2 4 0 0 0` (verified).
- **In the block solution: not computing the maximum again.** For the hotels `3 1 1 2` and two groups of 3, the walk leaves the block and runs past the end of the array: `ArrayIndexOutOfBoundsException` (verified). Example 1 looks right even with this mistake (verified).

## 12. Pattern recognition

**The pattern:** walk down a segment tree. Each node stores a number that tells whether the wanted thing exists below it. If it exists on the left, go left, otherwise go right.

**Signals in the problem statement:**

- "The first position with …", asked many times.
- The condition is a comparison, so a maximum or minimum of a block answers it.
- Each answer changes the data for the next question.
- n and m are around 10^5.

**Related problems in this list:**

- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the same tree, asked for ranges.
- [[cses-list-removals|List Removals]]: finds the k-th remaining element by walking down with counts.
- [[cses-josephus-problem-ii|Josephus Problem II]]: the same search by counts, in a circle.
- [[cses-concert-tickets|Concert Tickets]]: looks similar, but chooses by price, so a sorted structure is right.
- [[cses-prefix-sum-queries|Prefix Sum Queries]]: nodes with more than one stored number.

**Takeaway:** when you look for the first place where something holds, store for each block whether it holds somewhere inside. Then one comparison per level is enough.

## 13. 60-second revision card

**Key insight:** the maximum of a part of the street says whether a group fits there. If the left half has a hotel that fits, the first one is on the left.

**Invariant:** on the way down, the first hotel with enough rooms is below the current node.

**Complexity:** O(n) to build, O(log n) per group, O(n) space.

**Code skeleton:**

```java title="Hotel Queries: walk down a tree of maximums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), leaves = 1;
        while (leaves < n) leaves *= 2;
        int[] node = new int[2 * leaves];
        for (int i = 0; i < n; i++) node[leaves + i] = read(in);
        for (int v = leaves - 1; v >= 1; v--) node[v] = Math.max(node[2 * v], node[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        while (m-- > 0) {
            int need = read(in), hotel = 0;
            if (node[1] >= need) {
                int v = 1;
                while (v < leaves) {
                    v *= 2;
                    if (node[v] < need) v++;
                }
                hotel = v - leaves + 1;
                node[v] -= need;
                for (v /= 2; v >= 1; v /= 2) node[v] = Math.max(node[2 * v], node[2 * v + 1]);
            }
            out.append(hotel).append(' ');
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

- Check the root before walking down.
- `<` when comparing, so that an exact fit counts.
- Repair the parents with the maximum of both children, not by subtracting.
- The hotel number is `v - leaves + 1`.

**What to say in one breath:** "A walk along the street is slow because it passes many hotels that are too small. The maximum of a block tells me whether I can skip it. So I keep the maximums in a segment tree. If the root is too small, the answer is 0. Otherwise I go left whenever the left maximum is enough, and right if not, down to the first hotel that fits. I take the rooms and repair the maximums on the way up. That's O(log n) per group."
