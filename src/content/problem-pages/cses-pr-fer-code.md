---
problemId: cses-pr-fer-code
title: Prüfer Code
source: cses
sourceUrl: https://cses.fi/problemset/task/1134
difficulty: hard
patterns: [advanced-graphs, trees, heap, two-pointers]
relatedLessons: [a6-serialization, a8-graph-representation, a7-min-heap, a7-priority-queues, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A tree with n nodes can be written down as a list of n − 2 numbers. The list is called its **Prüfer code**. The nodes have the labels 1 to n. The code is made like this:

1. Look at all **leaves**: the nodes with exactly one neighbour.
2. Take the leaf with the smallest label. Write down the label of its only neighbour.
3. Remove the leaf from the tree.
4. Repeat while at least three nodes are left.

You get n and the finished code. Print the n − 1 edges of the tree it came from. The edges may be printed in any order.

**Example 1** (the CSES example)

- Input: `5` / `2 2 4`.
- Output: the edges `1 2`, `2 3`, `2 4`, `4 5`, in any order.
- Why: in this tree, leaf 1 goes first and writes a 2. Then leaf 3 goes and writes a 2. Now 2 has only one neighbour left. It is the smallest leaf, and it writes a 4. Two nodes are left, 4 and 5, so the process stops. The code is `2 2 4`.

**Example 2** (an extra example)

- Input: `7` / `3 2 1 4 6`.
- Output: the edges `5 3`, `3 2`, `2 1`, `1 4`, `4 6`, `6 7`, in any order.
- Why: the tree is one long path 5, 3, 2, 1, 4, 6, 7. Its two ends are 5 and 7. The smaller end is removed again and again: 5, 3, 2, 1, 4. Each one writes down the next node on the path.

**What the problem statement guarantees**

- 3 ≤ n ≤ 2 · 10^5.
- The code has n − 2 numbers, each between 1 and n.
- Input: n on the first line, the code on the second line.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and take paper. The final program is about 20 lines. The work is in understanding what the list of numbers tells you. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw a tree with 6 or 7 nodes. Write its code by hand, exactly by the rule above.
3. Cover the drawing. Look only at the code. Which node was removed first? How do you know?
4. Write a slow program that is correct. Then ask which question it answers again and again.
5. Test with n = 3 and with a tree where one node is joined to all others.

> [!HINT] Hint 1: a small nudge
> A label gets written down when one of its neighbours is removed. What does it mean when a label is never written down at all? And how is the number of times it appears related to its number of neighbours?

> [!HINT] Hint 2: the kind of tool you need
> Count how often each label appears. That count plus one is the number of neighbours of the node. So you know all leaves at the start. Now replay the removals. In each step you need the smallest leaf, and at most one new leaf appears. Which data structure gives you the smallest of a changing set?

> [!HINT] Hint 3: almost the whole plan
> You can do it without any data structure. Let a pointer walk once from 1 to n and stop at leaves. When a removal turns the neighbour into a leaf, compare it with the pointer. If its label is smaller, it is the next leaf to remove, at once. If it is larger, the pointer will reach it later. The last edge joins the last leaf with node n.

**Check yourself before revealing the walkthrough**

- [ ] I can tell the leaves of the tree from the code alone, without drawing
- [ ] I can say why node n is never removed
- [ ] My program prints n − 1 edges, not n − 2
- [ ] It is right for `5` / `5 5 5`, where one node is joined to all others
- [ ] I know how many steps it needs for n = 200,000

## 3. Interview script: understand the problem (≈4 min)

**Me:** The code was made by removing the smallest leaf and writing down its neighbour. I have to go backwards, from the code to the tree. Let me check the forward direction first, so that I have the rule right. Which leaf goes first if several are there?

**Interviewer:** The one with the smallest label.

**Me:** And I write the label of the neighbour, not the label of the leaf itself?

**Interviewer:** Right. The leaf's own label isn't written.

**Me:** So that's the information that seems to be missing: who was removed. When does the process stop?

**Interviewer:** When two nodes are left.

**Me:** That explains the n − 2 numbers. But a tree has n − 1 edges. So one edge, the one between the last two nodes, never shows up in the code. I have to add it myself. Does it matter in which order I print the edges, or which end comes first?

**Interviewer:** No. Any order is fine.

**Me:** Can the input be a list that isn't the code of any tree?

**Interviewer:** What do you think? Try it with a small n.

**Me:** For n = 3, the code has one number: 1, 2 or 3. There are three trees with three nodes, one for each possible middle node. The middle node is what gets written. So all three lists belong to a tree. I expect that's true in general, and I'll come back to it once I have a method.

Let me encode a small tree by hand.

> I draw 1, 3 and 4 around 2, and I hang 5 below 4.

```text
start               remove 1          remove 3          remove 2
                    write 2           write 2           write 4

1 - 2 - 4 - 5       2 - 4 - 5         2 - 4 - 5         4 - 5
    |               |
    3               3

leaves: 1, 3, 5     leaves: 3, 5      leaves: 2, 5      two nodes: stop
```

**Me:** The code is 2, 2, 4. Notice node 2: it starts with three neighbours. It's written twice, and then it's a leaf itself. Nodes 1, 3 and 5 never appear in the code. They were leaves from the start.

**Interviewer:** Good. Is that a coincidence?

**Me:** I don't think so. Each time a node is written, it loses a neighbour. A node can only be removed when one neighbour is left. So before it goes, all its neighbours but one must have been removed, and each of them wrote its label.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 3 ≤ n ≤ 2 · 10^5 | The code has at least one number, so there is no empty second line. O(n²) means about 10^10 steps and is too slow. O(n log n) and O(n) are fine. |
| Labels are 1 to n | They can be used as array indices. |
| Time limit 1 second | Up to 200,000 numbers come in and 200,000 lines go out. I read with a tokenizer and collect the output in one `StringBuilder`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The smallest leaf goes first | To replay the process, I must know the smallest leaf in every step, not any leaf. |
| Only the neighbour is written | I have to find the removed leaf from the rest of the code. |
| Edges in any order and direction | I print an edge at the moment I find it. No sorting. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I do not check the input | The statement calls it the code of a tree. Section 9 shows that every list of n − 2 labels is one, so nothing could go wrong with labels in range. |
| The tree is not needed as an object | The task is to print edges, so I do not build neighbour lists. |

### Edge cases I will keep in mind

- n = 3: one number, two edges.
- A star around the largest node: `5` / `5 5 5`.
- A star around node 1: `5` / `1 1 1`. Node 1 becomes a leaf only at the very end.
- A path in rising order: `6` / `2 3 4 5`. Each removal creates the next leaf.
- A path that starts at a large label: Example 2. New leaves have small labels again and again.

## 4. Think out loud: from first idea to best solution

> "The code tells me one end of each edge, in the order of the removals. The other end is the removed leaf. So the whole problem is one question, asked n − 2 times: which leaf was removed in this step? The first version answers it from the definition. Then I count instead of searching. Then I keep the leaves in a heap. And at the end I'll see that a pointer is enough."

### Approach 1: Search the rest of the code for each label (too slow)

#### What I say out loud

> "In step i, a node is a leaf if its label doesn't appear in the rest of the code. So I try the labels 1, 2, 3 and so on. I skip those that are already removed. The first label that isn't in the rest of the code is the leaf that was removed. Its neighbour is the number at position i."

#### Intuition

Look at the code as a list of future events. If a label still appears in the rest of the code, one of its neighbours will be removed later, while this node is still there. So it has that neighbour and at least one more, because it must stay connected to the others. It is not a leaf now.

If a label no longer appears, none of its neighbours will be removed before it. So it has only one neighbour left: it is a leaf.

```text
code:      2   2   4
           ^
step 0     rest = 2 2 4     not in the rest: 1, 3, 5     smallest: 1
               ^
step 1     rest = 2 4       not in the rest: 3, 5        smallest: 3
                   ^
step 2     rest = 4         not in the rest: 2, 5        smallest: 2
```

Notice step 2. Node 2 was in the rest of the code before. As soon as its last occurrence is behind us, it is a leaf.

#### Algorithm

1. For each position i of the code:
   - Go through the labels from 1. Skip removed nodes and labels that occur at position i or later.
   - The first label that remains is the leaf. Print the edge from it to `code[i]`, and mark the leaf as removed.
2. Two nodes are left. One of them is n. Print the edge between them.

#### Why it is correct

- **Leaf means "not in the rest":** each time a node is written, it loses one neighbour. The node ends in one of two ways. Either it is removed as a leaf, with one neighbour left. Or it is one of the last two nodes, also with one neighbour left. So at any moment: number of neighbours now = number of occurrences in the rest of the code + 1. A leaf has one neighbour, so zero occurrences.
- **The smallest one is right:** the code was made by removing the smallest leaf. By the rule above, I see the same leaves as the person who made the code, so I choose the same one.
- **Why n is left at the end:** a tree with at least two nodes has at least two leaves. The smallest of them is therefore never the largest label. So n is never removed.

#### Dry run

Example 1: `5` / `2 2 4`.

| i | Rest of the code | Labels tried | Leaf | Edge printed |
|---|---|---|---|---|
| 0 | 2 2 4 | 1: not in the rest | 1 | `1 2` |
| 1 | 2 4 | 1: removed. 2: in the rest. 3: not in the rest | 3 | `3 2` |
| 2 | 4 | 1: removed. 2: not in the rest | 2 | `2 4` |
| end | empty | 1, 2, 3: removed. 4 is left | 4 | `4 5` |

The four edges are those of the example, in another order.

#### Java code

```java title="Approach 1: search the rest of the code (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] code = new int[n - 2];
        for (int i = 0; i < n - 2; i++) {
            in.nextToken();
            code[i] = (int) in.nval;
        }
        StringBuilder out = new StringBuilder();
        boolean[] removed = new boolean[n + 1];
        for (int i = 0; i < n - 2; i++) {
            int leaf = 1;                        // the smallest node that is still there and is a leaf
            while (removed[leaf] || occursFrom(code, i, leaf)) {
                leaf++;
            }
            out.append(leaf).append(' ').append(code[i]).append('\n');
            removed[leaf] = true;
        }
        int last = 1;
        while (removed[last]) {
            last++;
        }
        out.append(last).append(' ').append(n).append('\n');   // node n is never removed
        System.out.print(out);
    }

    /** Is the label somewhere in code[i], code[i + 1], …? Then its node is not a leaf yet. */
    static boolean occursFrom(int[] code, int i, int label) {
        for (int j = i; j < code.length; j++) {
            if (code[j] == label) {
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n³) in the worst case.** There are n − 2 steps. Each step may try up to n labels. Each try may read the whole rest of the code.

This really happens. Take the code n − 2, n − 3, …, 2, 1. The smallest labels appear at the very end, so each search for them is long. I counted the comparisons: 4,499,651 for n = 300 and 35,999,301 for n = 600. That is n³ / 6. For n = 200,000 it would be about 1.3 · 10^15.

#### Space complexity

**O(n) auxiliary space**: the marks for removed nodes, plus the output buffer. The code itself is input.

#### The bridge to the next approach

> "I keep asking: does this label occur later? For that, I read the same numbers again and again. But I don't need to know where a label occurs. I need to know how often it still occurs, and whether that is zero. One pass can count that for all labels at once. And when I move on by one position, only one count changes."

### Approach 2: Count the neighbours, then search the smallest leaf (too slow)

#### What I say out loud

> "The number of neighbours of a node is called its degree. It's the number of occurrences plus one. I compute all degrees in one pass. A leaf has degree 1. In each step, I search the smallest label with degree 1. Then I lower the degree of the leaf to 0, so it's gone, and the degree of the neighbour by one."

#### Intuition

The **degree** of a node is its number of neighbours. We saw the reason for the formula above. Here it is for every node of the example:

```text
code: 2 2 4

label         1    2    3    4    5
occurrences   0    2    0    1    0      sum 3 = n - 2
degree        1    3    1    2    1      sum 8 = 2 (n - 1)
```

And this is the tree behind the numbers:

```mermaid title="Example 1: how often each node is written"
flowchart LR
    A["1: written 0 times"] --- B["2: written 2 times"]
    C["3: written 0 times"] --- B
    B --- D["4: written once"]
    D --- E["5: written 0 times"]
```

Count the lines at each node: always one more than the number of times it is written.

The sums are a good check. Each edge gives one degree to each of its two ends, so all degrees together must be 2(n − 1). And indeed (n − 2) + n = 2(n − 1).

So the code tells us all degrees before we know a single edge. (More on degrees: [[a8-graph-representation|Graph Representation]].)

#### Algorithm

1. Count the occurrences of each label, then add 1: `degree`.
2. For each number `neighbour` of the code:
   - Search the smallest label with degree 1: `leaf`. Print the edge.
   - Lower `degree[leaf]` to 0 and `degree[neighbour]` by 1.
3. Search the smallest label with degree 1 again, and print its edge to n.

#### Why it is correct

`degree` always holds the number of neighbours in the tree that is still left. At the start this is the formula. In each step, exactly one edge disappears, and exactly the two ends of this edge are lowered. So "degree 1" is the same as "leaf", and the rest follows as in Approach 1. A removed node has degree 0. It can never be found again, because it does not appear in the rest of the code.

#### Dry run

| `neighbour` | Labels looked at | Leaf | Edge | Degrees of 1, 2, 3, 4, 5 afterwards |
|---|---|---|---|---|
| start | | | | 1, 3, 1, 2, 1 |
| 2 | 1 | 1 | `1 2` | 0, 2, 1, 2, 1 |
| 2 | 1, 2, 3 | 3 | `3 2` | 0, 1, 0, 2, 1 |
| 4 | 1, 2 | 2 | `2 4` | 0, 0, 0, 1, 1 |
| end | 1, 2, 3, 4 | 4 | `4 5` | |

In the second row, the degree of 2 falls to 1. In the third row it is found as a leaf.

#### Java code

```java title="Approach 2: degrees, search from 1 every time (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] code = new int[n - 2];
        int[] degree = new int[n + 1];
        for (int i = 0; i < n - 2; i++) {
            in.nextToken();
            code[i] = (int) in.nval;
            degree[code[i]]++;                   // how often the label occurs …
        }
        for (int v = 1; v <= n; v++) {
            degree[v]++;                         // … plus one is the number of neighbours
        }
        StringBuilder out = new StringBuilder();
        for (int neighbour : code) {
            int leaf = searchLeaf(degree);
            out.append(leaf).append(' ').append(neighbour).append('\n');
            degree[leaf]--;                      // now 0: removed
            degree[neighbour]--;                 // it has lost one neighbour
        }
        out.append(searchLeaf(degree)).append(' ').append(n).append('\n');   // node n stays
        System.out.print(out);
    }

    /** The smallest leaf. Degree 0 means removed, 2 or more means not a leaf. */
    static int searchLeaf(int[] degree) {
        int leaf = 1;
        while (degree[leaf] != 1) {
            leaf++;
        }
        return leaf;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Computing the degrees is O(n). Then n − 1 searches look at up to n labels each.

For the star around n, the leaf in step i is node i, so the search looks at i labels. Together that is n(n − 1) / 2: I counted 44,850 looks for n = 300. For n = 200,000 that is 2 · 10^10. With the rough guide of 10^8 simple steps per second, that takes minutes, not one second.

#### Space complexity

**O(n) auxiliary space** for the degrees and the output buffer.

#### The bridge to the next approach

> "Every search starts at 1 and walks over the same removed nodes. But between two steps, the set of leaves hardly changes: one leaf goes, and at most one new leaf comes, namely the neighbour. So I shouldn't search the leaves again. I should keep them. What I need is a container where I can add a number and take out the smallest one. That's a heap."

### Approach 3: Keep the leaves in a min-heap

#### What I say out loud

> "All leaves go into a min-heap. In each step I poll the smallest leaf, print its edge, and lower the degree of its neighbour. If the neighbour now has degree 1, it goes into the heap. At the end, exactly two nodes are left in the heap. They form the last edge."

#### Intuition

A **min-heap** gives the smallest element in O(1) and adds or removes one in O(log n). In Java it is a `PriorityQueue`. (See [[a7-min-heap|Min Heap]] and [[a7-priority-queues|Priority Queues]].)

Each node becomes a leaf once and is removed at most once. So the heap handles each node one time in, one time out.

```text
heap {1, 3, 5}     poll 1, neighbour 2: degree 3 -> 2    not a leaf yet
heap {3, 5}        poll 3, neighbour 2: degree 2 -> 1    add 2
heap {2, 5}        poll 2, neighbour 4: degree 2 -> 1    add 4
heap {4, 5}        code is finished: the last edge is 4 - 5
```

Notice the third line. The new leaf 2 is smaller than 3, the one that was removed before. The removed labels do not come in rising order. That is why a queue in the order of arrival would not be enough.

#### Algorithm

1. Compute the degrees. Put every node with degree 1 into the heap.
2. For each number `neighbour` of the code: poll `leaf`, print the edge, lower `degree[neighbour]`, and add `neighbour` if its degree is now 1.
3. Print the two nodes that are left in the heap.

#### Why it is correct

The heap always holds exactly the leaves of the remaining tree. At the start that is true. In a step, only the neighbour's degree changes, so only the neighbour can become a leaf. `poll` returns the smallest one, as the rule demands.

The heap is never empty when we poll: a tree with at least two nodes has at least two leaves. At the end, two nodes are left. Both have one neighbour, each other, so both are in the heap.

#### Dry run

| `neighbour` | Heap before | Leaf | Edge | Degree of the neighbour | Heap after |
|---|---|---|---|---|---|
| 2 | 1, 3, 5 | 1 | `1 2` | 3 → 2 | 3, 5 |
| 2 | 3, 5 | 3 | `3 2` | 2 → 1: add 2 | 2, 5 |
| 4 | 2, 5 | 2 | `2 4` | 2 → 1: add 4 | 4, 5 |
| end | 4, 5 | | `4 5` | | |

#### Java code

```java title="Approach 3: min-heap of leaves"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.PriorityQueue;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] code = new int[n - 2];
        int[] degree = new int[n + 1];
        for (int i = 0; i < n - 2; i++) {
            in.nextToken();
            code[i] = (int) in.nval;
            degree[code[i]]++;
        }
        PriorityQueue<Integer> leaves = new PriorityQueue<>();
        for (int v = 1; v <= n; v++) {
            degree[v]++;                         // occurrences + 1
            if (degree[v] == 1) {
                leaves.add(v);
            }
        }
        StringBuilder out = new StringBuilder();
        for (int neighbour : code) {
            int leaf = leaves.poll();            // the smallest leaf, removed from the tree
            out.append(leaf).append(' ').append(neighbour).append('\n');
            degree[neighbour]--;
            if (degree[neighbour] == 1) {
                leaves.add(neighbour);           // it has become a leaf
            }
        }
        out.append(leaves.poll()).append(' ').append(leaves.poll()).append('\n');
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n log n).** Every node enters the heap once: n insertions. There are n polls, counting the last two. Each costs at most O(log n), and log₂ of 200,000 is about 18. So the heap work is a few million steps, far below the limit.

#### Space complexity

**O(n) auxiliary space**: the degrees and the heap. For a star, the heap holds n − 1 leaves at the start, as `Integer` objects.

#### The bridge to the next approach

> "This would pass. But let me look at what the heap really does for me. New leaves come one at a time. If the new leaf is smaller than all others, it's polled at once, so it never needed to be stored. If it isn't, it has to wait. Could the waiting leaves be found by walking through the labels once from left to right? In Approach 2, I started every search at 1. Is it safe to continue where the last search ended?"

### Approach 4: One pointer that never goes back (recommended)

#### What I say out loud

> "A pointer walks from left to right and stops at the first leaf. That's the smallest one. I remove it. If its neighbour becomes a leaf and has a smaller label than the pointer, it's the smallest leaf now, so I take it next, without moving the pointer. This can repeat several times. Otherwise the pointer moves on to the next leaf. The pointer only moves right, so it takes at most n steps in total."

#### Intuition

Say that the pointer stands on the smallest leaf p. Then all other leaves have larger labels. Now p is removed. Only one node can become a new leaf: its neighbour v. There are three cases.

```text
v is not a leaf yet:       the next leaf is to the right of the pointer
v is a leaf and v > p:     v is also to the right, the pointer finds it
v is a leaf and v < p:     v is smaller than every other leaf: take it now
```

In the third case, the pointer stays where it is. Removing v may create another small leaf, and so on. I call this a chain. When the chain ends, the next leaf is to the right of the pointer again.

Example 2 is one long chain. The code is `3 2 1 4 6`, and the leaves at the start are 5 and 7:

```text
label      1   2   3   4   5   6   7
degree     2   2   2   2   1   2   1
                           ^ pointer

remove 5   neighbour 3 is a leaf, 3 < 5: take it
remove 3   neighbour 2 is a leaf, 2 < 5: take it
remove 2   neighbour 1 is a leaf, 1 < 5: take it
remove 1   neighbour 4 is a leaf, 4 < 5: take it
remove 4   neighbour 6 is a leaf, 6 > 5: the pointer moves on
                               ^ pointer at 6
last edge  6 - 7
```

Notice that the comparison is with the pointer, not with the leaf that was removed last. After removing 1, the new leaf 4 is larger than 1. It is still smaller than everything that is waiting, since all waiting leaves are to the right of 5.

#### Algorithm

1. Compute the degrees.
2. Move `pointer` to the first label with degree 1. Set `leaf = pointer`.
3. For each number `neighbour` of the code:
   - Print the edge from `leaf` to `neighbour`. Lower `degree[neighbour]`.
   - If `neighbour` now has degree 1 and is smaller than `pointer`, set `leaf = neighbour`.
   - Otherwise move `pointer` to the next label with degree 1, and set `leaf = pointer`.
4. Print the edge from `leaf` to n.

```mermaid title="One round of the loop"
flowchart TD
    A["print edge leaf - neighbour, lower degree of neighbour"] --> B{"degree of neighbour is 1?"}
    B -- "no" --> D["move pointer right to the next degree 1"]
    B -- "yes" --> C{"neighbour < pointer?"}
    C -- "no" --> D
    C -- "yes" --> E["next leaf = neighbour, pointer stays"]
    D --> F["next leaf = pointer"]
```

Notice that both "no" answers lead to the same place. So the code needs only one `if` with two conditions.

#### Why it is correct

The invariant, true before each step: **`leaf` is the smallest leaf of the remaining tree, and every other leaf is to the right of `pointer`.**

- **At the start** the pointer stands on the first leaf, so it holds.
- **A new small leaf:** all other leaves are to the right of the pointer, and the new one is to the left. So it is the smallest. The others are still to the right.
- **Otherwise** all leaves are to the right of the pointer, including the neighbour if it became one. The next label with degree 1 is the smallest of them.
- **No removed node is found again:** the code does not lower the degree of a removed leaf, so it keeps degree 1. But a removed leaf is either the old pointer position or a smaller label. The pointer has passed them all.
- **The pointer does not run past n:** the remaining tree has at least two nodes, so at least two leaves. If the next leaf is not a small new one, all of them are to the right.

After the last number of the code, two nodes are left. `leaf` is the smaller one, and n is the other.

**The 25-second version to say to the interviewer:**

> "The degree of a node is its number of occurrences plus one, so I know the leaves from the start. A pointer walks over the labels and stops at the smallest leaf. After a removal, only the neighbour can become a leaf. If it's left of the pointer, it beats all waiting leaves, so I take it at once. Otherwise the pointer moves on. It never goes back, so the whole thing is O(n). The last edge goes to node n."

#### Dry run

Example 1 again. The first row is the state before the loop.

| `leaf` | `neighbour` | Edge | Degree of the neighbour | Decision | `pointer` | Next `leaf` |
|---|---|---|---|---|---|---|
| | | | | first label with degree 1 | 1 | 1 |
| 1 | 2 | `1 2` | 3 → 2 | not a leaf: pointer moves over 2 to 3 | 3 | 3 |
| 3 | 2 | `3 2` | 2 → 1 | a leaf, and 2 < 3: take it | 3 | 2 |
| 2 | 4 | `2 4` | 2 → 1 | a leaf, but 4 > 3: pointer moves on | 4 | 4 |
| 4 | | `4 5` | | the last edge goes to n = 5 | | |

Both branches occur here. Rows 3 and 4 show why the comparison with the pointer is needed.

#### Java code

```java title="Approach 4: a pointer that never goes back (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] code = new int[n - 2];
        int[] degree = new int[n + 1];
        for (int i = 0; i < n - 2; i++) {
            in.nextToken();
            code[i] = (int) in.nval;
            degree[code[i]]++;
        }
        for (int v = 1; v <= n; v++) {
            degree[v]++;                         // occurrences + 1
        }
        int pointer = 1;
        while (degree[pointer] != 1) {
            pointer++;
        }
        int leaf = pointer;                      // always the smallest leaf
        StringBuilder out = new StringBuilder();
        for (int neighbour : code) {
            out.append(leaf).append(' ').append(neighbour).append('\n');
            degree[neighbour]--;
            if (degree[neighbour] == 1 && neighbour < pointer) {
                leaf = neighbour;                // a new leaf, smaller than all the others
            } else {
                pointer++;                       // the next leaf lies to the right
                while (degree[pointer] != 1) {
                    pointer++;
                }
                leaf = pointer;
            }
        }
        out.append(leaf).append(' ').append(n).append('\n');   // node n is never removed
        System.out.print(out);
    }
}
```

#### Time complexity

**O(n) in the worst case.** Reading and counting take O(n). The loop has n − 2 rounds. The inner `while` looks like a second loop, but `pointer` only grows and never passes n. So all inner steps together are at most n. In all my counted runs with n = 300, for a star, two paths and a mixed tree, the pointer looked at 299 labels in total.

For n = 200,000 that is well below a million steps. Reading and printing cost more than the algorithm.

#### Space complexity

**O(n) auxiliary space** for the degrees and the output buffer. The code must be stored too, because the degrees need a full pass before the first edge can be printed.

## 5. Comparison table

n is the number of nodes. Nothing here depends on chance, so expected and worst-case time differ only through the shape of the input.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search the rest of the code | up to O(n³), depends on the code | O(n³), about n³ / 6 comparisons on a falling path | O(n) |
| 2. Degrees, search from 1 | O(n²) | O(n²), about n² / 2 looks for a star | O(n) |
| 3. Min-heap of leaves | O(n log n) | O(n log n) | O(n), partly as objects |
| 4. Moving pointer | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search the rest of the code | Follows the definition; no counting needed | Hopeless for large n | To check other programs on small trees |
| 2. Degrees, search from 1 | Short; shows the degree formula | Repeats the same walk in every step | As a step in the explanation |
| 3. Min-heap of leaves | Short proof: the heap is the set of leaves | An extra log factor and `Integer` objects | If the pointer argument does not come to you; it is fast enough |
| 4. Moving pointer | Linear, only arrays | The comparison with the pointer needs an argument | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It has the same length as the heap version, and it is linear.

**Is it optimal?** Yes, up to constant factors. The output alone has n − 1 lines, so no program can be faster than O(n).

**When the heap is better in practice:** when you are short of time or unsure. "The heap holds all leaves" needs no further argument, and O(n log n) is easily fast enough here. If the rule were "remove the leaf with the smallest weight", with arbitrary weights, the heap would also adapt at once. The pointer would first need the nodes sorted by weight.

**Where to stop:** after Approach 4. There is nothing left to gain. Say the last-edge argument and the pointer bound out loud, then test.

## 7. Interview script: code it and test it

### What I say while coding

> "I read n and the n − 2 numbers with a `StreamTokenizer`. It doesn't care about line breaks. While reading, I count the occurrences. Then I add one to every label from 1 to n."

> "The pointer starts at 1 and walks to the first degree 1. There always is one, because every tree has leaves."

> "In the loop, I first print the edge, then lower the neighbour's degree. The order matters for the test after it: I want the degree without the removed leaf."

> "The condition has two parts: the neighbour is a leaf now, and it's left of the pointer. Only then I jump back to it. In the other case, I must do `pointer++` first, because the pointer still stands on a used leaf."

> "After the loop, one edge is missing: `leaf` and n."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `1 2`, `3 2`, `2 4`, `4 5`. These are the expected edges.

**Example 2, a path that starts at a large label:** `7` / `3 2 1 4 6`. The degrees are 2, 2, 2, 2, 1, 2, 1.

| `leaf` | `neighbour` | Edge | Decision | `pointer` | Next `leaf` |
|---|---|---|---|---|---|
| 5 | 3 | `5 3` | leaf, 3 < 5 | 5 | 3 |
| 3 | 2 | `3 2` | leaf, 2 < 5 | 5 | 2 |
| 2 | 1 | `2 1` | leaf, 1 < 5 | 5 | 1 |
| 1 | 4 | `1 4` | leaf, 4 < 5 | 5 | 4 |
| 4 | 6 | `4 6` | leaf, but 6 > 5 | 6 | 6 |
| 6 | | `6 7` | last edge | | |

**n = 3:** `3` / `1`. The degrees are 2, 1, 1. The pointer stops at 2. Edge `2 1`. Now 1 has degree 1, and 1 < 2, so it is the next leaf. The last edge is `1 3`. Correct: 1 is in the middle.

**Star around the largest node:** `5` / `5 5 5`. The degrees are 1, 1, 1, 1, 4. The leaves are 1, 2, 3, and the pointer moves by one each time. In the third step, 5 becomes a leaf, but 5 is not smaller than the pointer. So the pointer moves to 4. The last edge is `4 5`. Correct.

**Star around node 1:** `5` / `1 1 1`. The degrees are 4, 1, 1, 1, 1. The leaves are 2, 3, 4. After the third removal, 1 becomes a leaf and is smaller than the pointer 4. The last edge is `1 5`. Correct.

**Path in rising order:** `6` / `2 3 4 5`. The degrees are 1, 2, 2, 2, 2, 1. Each neighbour becomes a leaf right after the pointer. The pointer moves one step at a time and finds it. The edges are `1 2`, `2 3`, `3 4`, `4 5`, `5 6`. Correct.

**Official tests:** all four approaches give the expected edges on the 6 official CSES tests stored with this site. Those tests are small (n ≤ 10). For large inputs, my own tests go up to n = 200,000 with Approaches 3 and 4.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Smallest leaf, neighbour is written, stop at two nodes, order of edges |
| Encode by hand | 4 min | A tree with 5 nodes; see which labels never appear |
| The degree formula | 5 min | Occurrences + 1, with the reason |
| Slow versions in words | 4 min | Search for the leaf, O(n³) and O(n²) |
| Heap | 4 min | O(n log n), complete and safe |
| Pointer | 7 min | The three cases and the invariant |
| Code | 7 min | About 20 lines after the input |
| Test | 5 min | Example 1, n = 3, both stars |
| Follow-ups | 5 min | Encoding, counting trees |

**Where the time should go:** the degree formula. Without it you are guessing, and with it each approach is a short step.

**If you get stuck:**

1. Encode a tree by hand and write the removed leaf above each number of the code. Those leaves are exactly what you have to find.
2. Ask only about the first step: which labels can't be leaves at the start? Those that appear in the code.
3. If the pointer argument does not work out, write the heap. Say: "This is O(n log n) and passes. I think a linear version exists." Then come back to it if there is time.
4. If you wonder whether the pointer may skip something, take Example 2 and mark the waiting leaves after each step.

## 9. Interviewer challenges

### About the idea

#### How can a list without the removed leaves describe the tree completely?

**What they are testing:** whether you understand why decoding works, and not only how.

**How to reason:** show that each step has only one possible leaf.

**What I say:** "The missing leaf can be computed. A label that isn't in the rest of the code belongs to a leaf, and the rule says the smallest one was removed. So the first leaf is fixed by the code, and with it the first edge. Then the same argument holds for the rest of the code and the remaining nodes. No step has a choice, so at most one tree fits."

**Nuance:** the rule "smallest first" is essential. If the encoder could pick any leaf, the same list could come from different trees.

#### Is every list of n − 2 labels the code of a tree?

**What they are testing:** the other direction, and whether you can see it from your own algorithm.

**How to reason:** run the decoder on any list and ask what could go wrong.

**What I say:** "Yes. The degrees always add up to 2(n − 1), whatever the list is. Say m nodes are left. Then m − 2 numbers are left in the code, so at least two of the m labels are missing from it, and the decoder always finds a leaf. The number it is joined to is still in the code, so that node hasn't been removed yet. So read backwards, each edge adds one new node to a connected piece. That gives n − 1 edges and a tree."

**Nuance:** this proves a famous result. There are n^(n − 2) such lists, so there are n^(n − 2) trees with labels 1 to n. It is called Cayley's formula. For n = 3 this gives 3, and for n = 4 it gives 16.

### About the recommended approach

#### There is a loop inside a loop. Why isn't it O(n²)?

**What they are testing:** amortized counting.

**How to reason:** don't count per round. Count how often `pointer++` can run in the whole program.

**What I say:** "The pointer starts at 1 and only grows. It never passes n. So `pointer++` runs at most n times in total, no matter how these steps are spread over the rounds. The rest of each round is constant work."

**Nuance:** one single round can still move the pointer by almost n positions, for example when only 1, n − 1 and n are leaves at the start, and removing 1 creates no new leaf.

#### Why do you compare the new leaf with the pointer? Couldn't you always take it next?

**What they are testing:** whether you know what each half of the condition is for.

**How to reason:** find a code where the new leaf is larger than a waiting one.

**What I say:** "Because the new leaf may be large, and then a smaller one is waiting. Take the star `5 5 5`. After three removals, 5 becomes a leaf, but 4 is still there and smaller. Without the comparison, my program prints the edge 5 5, a node joined to itself."

**Nuance:** Example 1 and Example 2 both come out right without the comparison. In both, the new large leaf happens to be the next one to the right. So the usual tests do not find this bug.

#### Which node is still there at the end, and why?

**What they are testing:** a small proof that saves a search.

**How to reason:** ask when the largest label could be the smallest leaf.

**What I say:** "Node n. While at least two nodes are left, there are at least two leaves. The smallest of two is not the largest label. So n is never removed. The last edge joins n with the other node that is left."

**Nuance:** the heap version does not need this fact. It polls the last two nodes, and they come out in rising order, so the second one is n.

## 10. Follow-up questions the interviewer might ask

**"Write the other direction: tree to code."**
Store the neighbours, find the leaves, and replay the same process. To find a leaf's only remaining neighbour quickly, hang the tree from node n first and store each node's parent: n is never removed, so the parent is always the last neighbour left. The same pointer gives O(n) time and O(n) space.

**"How many trees with n labelled nodes are there?"**
n^(n − 2), by the argument in section 9. With modular arithmetic, the power takes O(log n) time and O(1) space, as in [[nc-pow-x-n|Pow(x, n)]].

**"How many trees have given degrees d1, …, dn?"**
Label v appears exactly dv − 1 times in the code. So count the arrangements: (n − 2)! divided by the product of all (dv − 1)!. O(n) multiplications modulo a prime, if factorials and their inverses are prepared.

**"Generate a random labelled tree, each with the same chance."**
Draw n − 2 labels independently and uniformly, and decode. Every tree has exactly one code, so all trees are equally likely. O(n) time and space. Joining each new node to a random earlier one is also a tree generator, but it does not give all trees the same chance.

**"Only the degrees or only the leaves are wanted, not the edges."**
Then no replay is needed. Count the occurrences: O(n) time, O(n) space. The leaves are the labels that do not appear.

**"The rule is 'remove the largest leaf' instead."**
Mirror everything: the pointer walks from n to 1, a new leaf is taken at once if it is larger than the pointer, and the last edge goes to node 1. Still O(n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that the code is a list of edges.** Two numbers next to each other in the code are not always joined. In `2 2 4` the pair 2, 2 is no edge at all. The code gives one end of each edge.
- **Removing leaves in the order in which they appear.** With an ordinary queue instead of a heap, Example 1 still gives the right four edges by luck, in the order `1 2`, `3 2`, `5 4`, `2 4`. Example 2 shows the mistake: the program prints `7 2` and `3 1`, which are not in the tree (verified).
- **Counting the pointer's loop as O(n) per round.** The steps add up to at most n over the whole run.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] Taking every new leaf at once, without `neighbour < pointer`
> For `5` / `5 5 5` the program prints `1 5`, `2 5`, `3 5`, `5 5`. Both examples of this page still pass, so test a star around the largest node.

- **Never going back at all.** Without the jump to the small new leaf, `5` / `1 1 1` prints `5 5` as its last edge. Example 1 ends with an `ArrayIndexOutOfBoundsException`, because the pointer runs past n.
- **Forgetting the + 1.** With `degree = occurrences`, the leaves have degree 0 and are never found. Example 1 also ends with an `ArrayIndexOutOfBoundsException`.
- **Forgetting `pointer++` before the search.** The pointer still stands on the leaf that was used. Example 1 prints `1 2`, `1 2`, `1 4`, `1 5`.
- **Forgetting the last edge.** The program then prints n − 2 edges. The code has n − 2 numbers, so the loop looks complete.
- **In the heap version, not adding the neighbour.** Example 1 prints `5 4` and then `null null`.
- **In Approach 1, searching the whole code instead of the rest.** A node that appears in the code would then never become a leaf. Example 2 fails with an `ArrayIndexOutOfBoundsException`.

## 12. Pattern recognition

**The pattern:** a process is described by its trace, and you replay it. Find out what the trace says about the state (here: the degrees), keep the state up to date, and always know the next candidate. When a candidate set grows by at most one element per step, a pointer can often replace a heap.

**Signals in the problem statement:**

- "The code is constructed as follows": the input is the record of a simple process.
- "The smallest leaf": repeated minimum of a slowly changing set.
- Leaves are removed one after the other, so new leaves appear. The same peeling is used for topological order.

**Related problems in this list:**

- [[nc-serialize-deserialize-tree|Serialize and Deserialize Binary Tree]]: another way to write a tree as a list and to get it back.
- [[cses-tree-traversals|Tree Traversals]]: rebuilding a tree from two lists.
- [[nc-course-schedule-ii|Course Schedule II]]: remove a node without open conditions, lower the counts of its neighbours, repeat.
- [[cses-tree-isomorphism-ii|Tree Isomorphism II]]: peeling leaves round by round to find the middle of a tree.
- [[cses-company-queries-i|Company Queries I]]: trees given in a compact form, one number per node.

The lesson [[a6-serialization|Serialization]] explains what an encoding of a tree must contain so that it can be decoded.

**Takeaway:** count first. The number of occurrences gave the degrees, the degrees gave the leaves, and the leaves gave the tree.

## 13. 60-second revision card

**Key insight:** each removal of a neighbour writes a node's label, and one neighbour is left at the end. So degree = occurrences + 1, and the leaves are the labels that do not appear in the rest of the code.

**Invariant:** `leaf` is the smallest leaf, and every other leaf is to the right of `pointer`.

**Complexity:** O(n) time, O(n) space. With a heap: O(n log n) time.

**Code skeleton:**

```java title="Prüfer code, decoded with one pointer"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] code = new int[n - 2], degree = new int[n + 1];
        for (int i = 0; i < n - 2; i++) {
            in.nextToken();
            degree[code[i] = (int) in.nval]++;
        }
        for (int v = 1; v <= n; v++) degree[v]++;
        int pointer = 1;
        while (degree[pointer] != 1) pointer++;
        int leaf = pointer;
        StringBuilder out = new StringBuilder();
        for (int v : code) {
            out.append(leaf).append(' ').append(v).append('\n');
            if (--degree[v] == 1 && v < pointer) {
                leaf = v;
            } else {
                do pointer++; while (degree[pointer] != 1);
                leaf = pointer;
            }
        }
        System.out.print(out.append(leaf).append(' ').append(n).append('\n'));
    }
}
```

**Main traps:**

- Take a new leaf at once only if it is smaller than the pointer.
- Move the pointer by one before you search the next leaf.
- Add the last edge, from the last leaf to n.
- Add 1 to the count of every label, also of those that do not appear.

**What to say in one breath:** "Each label appears once for every neighbour that is removed before it, so its degree is its count plus one. I replay the process: a pointer finds the smallest leaf, I print the edge to the next number of the code and lower that node's degree. If it becomes a leaf left of the pointer, it's next. Otherwise the pointer moves on. The last edge goes to n. The pointer never goes back, so it's O(n)."
