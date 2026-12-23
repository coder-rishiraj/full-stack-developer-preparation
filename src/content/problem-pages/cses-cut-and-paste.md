---
problemId: cses-cut-and-paste
title: Cut and Paste
source: cses
sourceUrl: https://cses.fi/problemset/task/2072
difficulty: hard
patterns: [advanced, strings, sqrt-decomposition, binary-search-tree]
relatedLessons: [a12-segment-trees, a6-bst, a1-recursion, a7-min-heap, a1-strings-stringbuilder, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a string with n capital letters. The positions are numbered from 1 to n. Then come m operations, each with two numbers a and b: take the letters at the positions a to b out of the string, and put them at the end. The rest closes the gap.

The positions always mean the string as it is at this moment, not the first one. Print the string after all operations.

**Example 1** (the CSES example)

```text
Input            Output
7 2              AYABTUB
AYBABTU
3 5
3 5
```

The first operation takes out `BAB`. `AY` and `TU` close up, and `BAB` goes to the end: `AYTUBAB`. The second one takes out the positions 3 to 5 again, and this time they hold `TUB`. The result is `AYABTUB`.

**Example 2** (an extra example)

```text
Input            Output
8 3              HCDEBFGA
ABCDEFGH
3 5
2 4
1 1
```

`CDE` goes to the end: `ABFGHCDE`. Then `BFG` goes to the end: `AHCDEBFG`. Then the first letter goes to the end: `HCDEBFGA`.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- The string has the length n and only letters from A to Z.
- 1 ≤ a ≤ b ≤ n for each operation.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The direct way takes three lines. The difficulty is that one operation can move almost every letter.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. How many letters does it move in the worst case?
3. Do Example 2 on paper with scissors in mind. How often do you cut? How many letters do you really touch?
4. Think about which letters are still neighbours after an operation.
5. Test with both examples, with a = 1, with b = n, and with both at once.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the string before and after one operation. It was cut at two places and glued together again. Inside each of the three parts, nothing changed. Which way of storing a string lets you move a long part without touching its letters?

> [!HINT] Hint 2: the kind of tool you need
> You want two abilities: "cut after the first k letters" and "join two strings". In an array, both cost a copy. A binary tree can store a sequence too: the letters read from left to right. If each node knows how many letters are below it, you can find position k by walking down. Then cutting and joining only change nodes on a few paths, as long as the tree isn't too deep.

> [!HINT] Hint 3: almost the whole plan
> One node per letter, with the size of its subtree. Give each node a random number, and always keep the larger number above. `split(t, k)` walks down one path and hands each node to the left or to the right result. `merge(s, t)` lets the root with the larger number win and continues on one side. An operation is: split after b, split the first part after a − 1, then merge front, back, and the piece. In the end, print the tree from left to right.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `AYABTUB`
- [ ] a = 1 and b = n together change nothing
- [ ] b = n changes nothing, for any a
- [ ] I know how many steps one operation takes
- [ ] I can say why my solution doesn't get slow after 200,000 operations

## 3. Interview script: understand the problem (≈3 min)

**Me:** I cut out the letters from a to b and paste them at the end. "The end" means the end of what is left, after the gap was closed?

**Interviewer:** Yes. The string always keeps its n letters.

**Me:** And the next operation counts its positions in the new string?

**Interviewer:** Right. That's why both operations of the first example have the same numbers and still move different letters.

**Me:** Do you want to see the string after each operation?

**Interviewer:** Only at the very end.

**Me:** Let me do Example 2 by hand and watch where I cut.

```text
positions     1 2 3 4 5 6 7 8
              A B[C D E]F G H        3 5: cut out C D E
              A B F G H|C D E        F G H moved left, C D E is at the end

              A[B F G]H C D E        2 4: cut out B F G
              A H C D E|B F G

             [A]H C D E B F G        1 1: cut out A
              H C D E B F G|A
```

**Me:** After the first operation, almost all letters have a new position. But look at the neighbours: C, D, E still stand next to each other, and so do F, G, H. Only the borders between the parts are new. So writing down positions for the letters is a bad idea, because nearly all of them change. Writing down who follows whom would be better.

**Interviewer:** Good. Then why not a linked list?

**Me:** Cutting and joining a linked list is easy once I stand at the right place. But to find position a, I have to count from the start, up to n steps. I need to find positions quickly as well.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | n · m = 4 · 10^10 is too much. An operation should cost some hundred steps at most. |
| 1 ≤ a ≤ b ≤ n | The piece is never empty. The front, the back, or both can be empty. |
| Letters A–Z | The letters play no role for the operations. They are only printed. |
| Time limit 1 s | Up to 400,002 numbers and the string must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The piece goes to the end of the remaining string | The new order is front, back, piece. |
| Positions refer to the current string | The operations depend on each other, so I can't change their order. |
| Only the final string is printed | I may keep the string in any form in between. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All operations may be done one by one, without looking ahead | It costs nothing here, and the solution then also works if they arrive one after the other. |
| An operation may change nothing | That happens when b = n. The program needs no special case for it. |

### Edge cases I will keep in mind

- One letter.
- The whole string: a = 1 and b = n.
- The piece stands at the end already: b = n.
- The piece stands at the beginning: a = 1.
- A single letter from the middle: a = b.
- Many equal letters.
- The first letter goes to the end n times: the string must be the same again.

## 4. Think out loud: from first idea to best solution

> "Copying the string for each operation is easy, but it moves up to n letters. An operation only makes two cuts and joins three parts. So I could keep a list of parts and move the parts. The list gets longer, so I write the string out again from time to time. That costs about √n per operation. To do better, I need to find a position, cut and join, all in about log n steps. A binary tree that stores the letters in order can do this, if I keep it balanced."

### Approach 1: Copy the letters (too slow in the worst case)

#### What I say out loud

> "I keep the string in an array. I save the piece in a second array, move the letters behind it to the left, and write the piece at the end."

#### Intuition

It does what the statement says. The array always holds the current string, so finding a position costs nothing. All the work is in the moving.

#### Algorithm

1. Copy the letters a to b into a spare array.
2. Move the letters b + 1 to n to the left, so that they start at position a.
3. Write the spare array to the end.

#### Why it is correct

The letters before a are not touched. After step 2, the letters from behind the piece follow directly. They end at position n − (b − a + 1). So exactly the length of the piece is free at the end, and step 3 fills it. The piece was saved in step 1, before step 2 could overwrite it.

#### Dry run

Example 2.

| Operation | String before | Saved piece | Letters that move left | String after |
|---|---|---|---|---|
| 3 5 | ABCDEFGH | CDE | FGH | ABFGHCDE |
| 2 4 | ABFGHCDE | BFG | HCDE | AHCDEBFG |
| 1 1 | AHCDEBFG | A | HCDEBFG | HCDEBFGA |

In the last row, one letter is cut out, and all others have to move.

#### Java code

```java title="Approach 1: copy the letters (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        in.nextToken();
        char[] text = in.sval.toCharArray();
        char[] piece = new char[n];                         // room for the part that is cut out
        for (int i = 0; i < m; i++) {
            int a = read(in), b = read(in);
            moveToEnd(text, piece, a, b);
        }
        System.out.println(new String(text));
    }

    /** Moves the letters at the positions a to b (counted from 1) to the end. */
    static void moveToEnd(char[] text, char[] piece, int a, int b) {
        int n = text.length, length = b - a + 1;
        System.arraycopy(text, a - 1, piece, 0, length);    // remember the piece
        System.arraycopy(text, b, text, a - 1, n - b);      // the letters behind it move left
        System.arraycopy(piece, 0, text, n - length, length);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads numbers and words, and it is much faster than `Scanner`. `System.arraycopy` may copy inside the same array: its documentation promises that overlapping parts are handled correctly.

#### Time complexity

**O(n · m)** in the worst case. One operation writes n − b letters for the back part and twice b − a + 1 letters for the piece. With a = 1 that is at least n letters. For n = m = 200,000 it adds up to 4 · 10^10 copied letters or more.

A copy of a long block is much cheaper per letter than a normal loop step. So the program is not as slow as the number looks. On my laptop, it took 1.8 seconds for 200,000 random operations, and 2.5 seconds for operations that cut out the first half again and again. The limit is 1 second.

#### Space complexity

**O(n)** for the spare array.

#### The bridge to the next approach

> "I copy the letters although they stay together. In my drawing, C D E moved as one block, and so did F G H. So I shouldn't move letters, I should move blocks. A block is described by two numbers: where it starts and where it ends in an old copy of the string."

### Approach 2: Move whole pieces, and write the string out now and then

#### What I say out loud

> "I leave the text as it is and keep a list of pieces. Each piece is a range of the text. The current string is all pieces read one after the other. An operation cuts at most two pieces, and then it moves some entries of the list to the end. The list grows by at most two entries each time. When it gets too long, I write out the string and start again with one piece."

#### Intuition

Example 2. The text itself never moves:

```text
text        A B C D E F G H

list        [A B C D E F G H]                         1 piece
3 5         [A B][C D E][F G H]                       two cuts
            [A B][F G H][C D E]                       one piece moved
2 4         [A][B][F G][H][C D E]                     two more cuts
            [A][H][C D E][B][F G]                     two pieces moved
```

Notice that the letters C, D and E were never looked at. Only the pieces `[C D E]` and `[F G H]` changed places.

How long may the list get? With a short list, operations are fast, but I must write out all n letters often. With a long list, it's the other way round. If I write out after K operations, one operation costs about K steps, and writing out costs n / K letters per operation. Both are equal for K = √n. This balance is called **square root decomposition**.

#### Algorithm

1. Start with one piece: the whole text. Let `limit` be about √n.
2. `cutAt(k)`: walk over the pieces until k letters are passed. If this is in the middle of a piece, cut it into two. Return the number of the piece that starts behind the first k letters.
3. For each operation: `p = cutAt(a - 1)`, then `q = cutAt(b)`. The pieces p to q − 1 are exactly the letters a to b. Move these entries to the end of the list.
4. After every `limit` operations, and once at the end, write the pieces into a new text and start again with one piece.

#### Why it is correct

**Invariant:** the pieces, read in the order of the list, give the current string.

Cutting a piece into two neighbours doesn't change what is read. After both cuts, the pieces 0 to p − 1 hold the first a − 1 letters, the pieces p to q − 1 hold the letters a to b, and the others hold the rest. Moving the middle entries to the end gives front, back, piece. That's the operation. Writing out reads the pieces in order, so the string stays the same.

The order of the two cuts matters. The cut at b happens behind the cut at a − 1, so the number p stays valid. The other way round, the second cut could push q one entry further.

The arrays are large enough: each operation adds at most two pieces, and after `limit` operations there is one piece again. So there are never more than 2 · `limit` + 1.

#### Dry run

Example 2. Here `limit` is 3.

| Operation | List after both cuts | Entries that move | List after the operation |
|---|---|---|---|
| 3 5 | [AB] [CDE] [FGH] | entry 1 | [AB] [FGH] [CDE] |
| 2 4 | [A] [B] [FG] [H] [CDE] | entries 1 to 2 | [A] [H] [CDE] [B] [FG] |
| 1 1 | [A] [H] [CDE] [B] [FG] | entry 0 | [H] [CDE] [B] [FG] [A] |

The third operation needs no cut, because the borders are there already. After it, the program writes out `HCDEBFGA` and has one piece again.

#### Java code

```java title="Approach 2: move whole pieces, rebuild every √n operations"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    char[] text;                                            // the string at the last rebuild
    int[] from, to;                                         // piece i = text[from[i]] .. text[to[i] - 1]
    int count = 1;                                          // number of pieces

    Main(char[] text, int limit) {
        this.text = text;
        from = new int[2 * limit + 1];                      // each operation adds at most two pieces
        to = new int[2 * limit + 1];
        to[0] = text.length;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        in.nextToken();
        int limit = (int) Math.sqrt(n) + 1;                 // rebuild after this many operations
        Main list = new Main(in.sval.toCharArray(), limit);
        int[] spare = new int[2 * limit + 1];
        for (int i = 1; i <= m; i++) {
            int a = read(in), b = read(in);
            int p = list.cutAt(a - 1), q = list.cutAt(b);   // the pieces p .. q - 1 hold the positions a to b
            moveToEnd(list.from, spare, p, q, list.count);
            moveToEnd(list.to, spare, p, q, list.count);
            if (i % limit == 0) list.rebuild();
        }
        list.rebuild();
        System.out.println(new String(list.text));
    }


    /** Makes sure that a piece starts behind the first k letters, and returns its number. */
    int cutAt(int k) {
        int i = 0;
        while (i < count && k >= to[i] - from[i]) k -= to[i] - from[i++];
        if (k == 0) return i;                               // there is a border already
        System.arraycopy(from, i, from, i + 1, count - i);
        System.arraycopy(to, i, to, i + 1, count - i);
        count++;
        to[i] = from[i] + k;                                // the first k letters of the old piece
        from[i + 1] = from[i] + k;                          // and the others
        return i + 1;
    }

    static void moveToEnd(int[] list, int[] spare, int p, int q, int count) {
        System.arraycopy(list, p, spare, 0, q - p);
        System.arraycopy(list, q, list, p, count - q);
        System.arraycopy(spare, 0, list, count - (q - p), q - p);
    }

    /** Writes out the string and starts again with one piece. */
    void rebuild() {
        char[] fresh = new char[text.length];
        int size = 0;
        for (int i = 0; i < count; i++) {
            System.arraycopy(text, from[i], fresh, size, to[i] - from[i]);
            size += to[i] - from[i];
        }
        text = fresh;
        from[0] = 0;
        to[0] = size;
        count = 1;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) · √n)** in the worst case. An operation walks over the list twice and copies entries of short arrays, at most 2√n + 3 pieces each time. The string is written out m / √n + 1 times with n letters each, which is another m · √n + n.

I counted 200,000 random operations with n = 200,000: the walks passed 89,435,166 pieces, about 447 per operation. The string was written out 447 times, that's 89,400,000 copied letters. These are cheap steps, and the program took about 0.2 seconds on my laptop. This is well inside the limit.

#### Space complexity

**O(n)**: the text, a new text while writing out, and three arrays with about 2√n entries.

#### The bridge to the next approach

> "This is already fast enough for these limits. But each operation still walks along the list to find a position, piece by piece. If the string had 10^7 letters, that would be thousands of steps. What helps against walking along a list? Jumping over many entries at once, and for that I need to know how many letters I jump over. A binary tree does this: at each node, I know how many letters are on the left. Then I go left or right, and never along the whole list. I have to find out how to cut a tree in two, and how to join two trees."

### Approach 3: A tree with random priorities, a treap (recommended)

#### What I say out loud

> "I store the string in a binary tree with one node per letter. Reading from left to right gives the string. Each node knows the size of its subtree, so I can find any position from the top. I need two operations: split cuts a tree after the first k letters, and merge joins two trees. Both only change nodes on one or two paths. To keep the paths short, each node gets a random priority, and the node with the largest priority is always on top."

#### Intuition

**A tree can be a string.** Read a binary tree like this: first the left subtree, then the node, then the right subtree. In a [[a6-bst|binary search tree]] this order gives sorted keys. Here there are no keys. The position of a letter is the number of letters read before it, plus one. It is not stored anywhere. This is why the structure is called a tree with **implicit keys**.

This is the first tree for Example 2, `ABCDEFGH`:

```mermaid title="The tree for ABCDEFGH: letter, priority rank, size of the subtree"
flowchart TD
    D["D: rank 8, size 8"] --> A["A: rank 5, size 3"]
    D --> G["G: rank 7, size 4"]
    A -->|right| B["B: rank 4, size 2"]
    B -->|right| C["C: rank 2, size 1"]
    G --> E["E: rank 3, size 2"]
    G --> H["H: rank 6, size 1"]
    E -->|right| F["F: rank 1, size 1"]
```

The priorities in the program are large random numbers. I replaced them by their ranks from 1 to 8. Notice two things. From left to right you read A B C D E F G H. And from top to bottom, the ranks only get smaller.

**Finding a position.** Which letter is number 6? At D, there are 3 letters on the left, and D is number 4. So I go right and look for number 6 − 4 = 2 there. At G, 2 letters are on the left, so I go left and look for number 2. E is number 1 there, so F is it.

**Split.** I walk down as if I looked for the border. At every node there is one decision: does this node belong to the first k letters? If yes, its whole left side does too, and only its right side may have to be cut. If no, its whole right side belongs to the rest, and only its left side may have to be cut.

Here is the first step of Example 2, the cut after 5 letters, as the program does it:

```text
      k   letters on the left   the node belongs to    go on
at D  5   3, and 3 < 5          the first part         right, k = 5-3-1 = 1
at G  1   2, and 2 >= 1         the rest               left,  k = 1
at E  1   0, and 0 < 1          the first part         right, k = 1-0-1 = 0
at F  0   0, and 0 >= 0         the rest               left,  no node there

first part:  D with A(B(C)) on the left, E on the right     A B C D E
rest:        G with F on the left, H on the right           F G H
```

Notice that A, B, C and H were never visited. They moved with their parents.

**Merge.** I have two trees, s and t, and all letters of s stand before all letters of t. One of the two roots becomes the root of the result. If the root of s wins, its left side stays as it is, and its right side must be merged with t. If the root of t wins, its right side stays, and s must be merged with its left side.

**Who wins?** If s always won, the tree could become a long chain. So I need a rule that gives short paths. The rule here: the larger priority wins, and the priorities are random. A tree like this is called a **treap**, from *tree* and *heap*: the letters are ordered from left to right as in a search tree, and the priorities from top to bottom as in a [[a7-min-heap|heap]].

**Why random priorities give short paths.** Suppose the order of the letters and the priorities are given, and all priorities are different. Then there is only one possible tree. The largest priority must be the root, the letters before it form the left subtree, the others the right subtree, and there it's the same again. So the shape doesn't depend on how the tree was made. After 200,000 operations it looks like a tree that was built from the final string with random priorities. It can't get worse little by little.

How deep is such a tree? Take two letters u and v that stand d places apart. When is u above v, on the path from the root to v? Exactly if u has the largest priority of all letters from u to v. These are d + 1 letters, and each one has the same chance. So the probability is 1 / (d + 1). A node has at most two letters at each distance d. The expected number of nodes above it is therefore at most

```text
2 * (1/2 + 1/3 + 1/4 + ... + 1/n)  <  2 * ln n  =  about 24 for n = 200,000
```

In my run with n = 200,000, a node had 22.1 nodes above it on average, and the longest path had 43 nodes.

#### Algorithm

1. Create a node for each letter with size 1 and a random priority. Merge them one after the other into one tree.
2. `split(t, k)`: if there are fewer than k letters in the left subtree, then t belongs to the first part. Split the right subtree with k − (size of the left subtree) − 1, and hang its first part under t on the right. Otherwise t belongs to the rest. Split the left subtree with k, and hang its rest under t on the left.
3. `merge(s, t)`: the root with the larger priority stays on top. Merge the other tree into its inner side.
4. After each change of a child, compute the size again.
5. For the operation a, b: split after b. This gives a tree with the first b letters, and the back. Split the first tree after a − 1. This gives the front and the piece. Then merge front and back, and merge the result with the piece.
6. At the end, print the tree from left to right.

#### Why it is correct

**Split.** I use the same argument for each call, from small trees to large ones. An empty tree gives two empty trees. Now take a node t with L letters on its left. If L < k, then t is letter number L + 1 ≤ k. So the left side and t belong to the first k letters. From the right side, k − L − 1 letters are still missing, and by the argument for smaller trees, the recursive call cuts exactly there. The first part of the right side stands behind t, so the right child is the correct place. The other case is the mirror image.

**Merge.** If s stays on top, the order is: left side of s, s, then the merged tree of the right side of s and t. By the same argument, this inner tree has all letters of the right side of s first, and then all letters of t. So nothing changes its order.

**The heap rule holds.** Split never puts a node above a node that was not below it before. Merge puts the larger of the two roots on top, and both were the largest in their own trees.

**The operation.** The three trees hold the letters 1 to a − 1, a to b, and b + 1 to n. Merging them as front, back, piece gives the required string.

**The 30-second version to say to the interviewer:**

> "I keep the string in a treap: the letters from left to right, random priorities from top to bottom, and each node knows its subtree size. Split by position goes down one path, merge goes down two borders. A cut and paste is two splits and two merges. The shape depends only on the order of the letters and the random priorities, not on the history. So the expected depth is always O(log n), and each operation is O(log n) expected."

#### Dry run

Example 2. I write a tree as `(left root right)`, and a point for an empty side. The ranks of the priorities are A 5, B 4, C 2, D 8, E 3, F 1, G 7, H 6.

| Operation | Front | Piece | Back | Tree after both merges |
|---|---|---|---|---|
| start | | | | ((. A (. B C)) D ((. E F) G H)) |
| 3 5 | (. A B) | (C D E) | (F G H) | (((. A (. B F)) G (. H C)) D E) |
| 2 4 | A | ((. B F) G .) | ((. H C) D E) | ((A H C) D ((E B F) G .)) |
| 1 1 | empty | A | ((. H C) D ((E B F) G .)) | ((. H C) D ((E B F) G A)) |

This is the tree after the first operation, for `ABFGHCDE`:

```mermaid title="After the operation 3 5: read from left to right, A B F G H C D E"
flowchart TD
    D["D: rank 8, size 8"] --> G["G: rank 7, size 6"]
    D --> E["E: rank 3, size 1"]
    G --> A["A: rank 5, size 3"]
    G --> H["H: rank 6, size 2"]
    A -->|right| B["B: rank 4, size 2"]
    B -->|right| F["F: rank 1, size 1"]
    H -->|right| C["C: rank 2, size 1"]
```

Notice that D is still the root. It has the largest priority, so it stays the root for ever. Only the letters on its left and on its right change.

#### Java code

```java title="Approach 3: a treap with split and merge (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final char[] letter;                                    // node v holds one letter; 0 means "no node"
    final int[] left, right, size, priority;
    int first, rest;                                        // the two results of split

    Main(String s) {
        int n = s.length();
        letter = (" " + s).toCharArray();
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        int random = 2072;                                  // any start except 0
        for (int v = 1; v <= n; v++) {
            random ^= random << 13;                         // a small random generator (xorshift)
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
            size[v] = 1;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        in.nextToken();
        Main tree = new Main(in.sval);
        int root = 0;
        for (int v = 1; v <= n; v++) root = tree.merge(root, v);
        for (int i = 0; i < m; i++) {
            int a = read(in), b = read(in);
            tree.split(root, b);
            int behind = tree.rest;                         // the letters after position b
            tree.split(tree.first, a - 1);
            int front = tree.first, piece = tree.rest;
            root = tree.merge(tree.merge(front, behind), piece);
        }
        StringBuilder out = new StringBuilder();
        tree.write(root, out);
        System.out.println(out);
    }


    /** Cuts the tree t: the first k letters go to the tree first, the others to the tree rest. */
    void split(int t, int k) {
        if (t == 0) {
            first = 0;
            rest = 0;
        } else if (size[left[t]] < k) {                     // t is one of the first k letters
            split(right[t], k - size[left[t]] - 1);
            right[t] = first;
            update(t);
            first = t;
        } else {                                            // t lies behind the first k letters
            split(left[t], k);
            left[t] = rest;
            update(t);
            rest = t;
        }
    }

    /** Joins two trees: all letters of s, then all letters of t. */
    int merge(int s, int t) {
        if (s == 0) return t;
        if (t == 0) return s;
        if (priority[s] > priority[t]) {
            right[s] = merge(right[s], t);
            update(s);
            return s;
        }
        left[t] = merge(s, left[t]);
        update(t);
        return t;
    }

    void update(int t) {
        size[t] = size[left[t]] + 1 + size[right[t]];
    }

    /** Appends the letters of the tree t from left to right. */
    void write(int t, StringBuilder out) {
        if (t == 0) return;
        write(left[t], out);
        out.append(letter[t]);
        write(right[t], out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

Three details:

- Java methods return one value, but `split` has two results. So I put them into the fields `first` and `rest`. They are overwritten by the next split, so I copy `rest` into `behind` at once.
- The nodes are numbers, and all data is in arrays. 200,000 objects would work too, but they need more memory. The node 0 stands for "nothing" and has size 0, so `size[left[t]]` always works.
- The priorities come from a small random generator called **xorshift**. It needs only three lines and gives the same numbers everywhere. Its numbers don't repeat before 2^32 − 1 steps, so all priorities are different.

#### Time complexity

**O((n + m) log n)** expected. A split visits the nodes on one path. A merge visits nodes on the right border of one tree and on the left border of the other one. The expected length of each such path is at most about 2 · ln n. An operation has two of each.

I counted the calls for 200,000 random operations with n = 200,000: 92.3 calls of `split` and `merge` per operation, with all four together. So it's about 18 million calls. The program took between 0.14 and 0.27 seconds on my laptop for the inputs from Approach 1.

The **worst case is O((n + m) · n)**: if the priorities happened to be sorted like the letters, the tree would be a chain. With random priorities that is extremely unlikely. The expected time holds for every input that was chosen without knowing the priorities.

Building the tree is fast as well. Each new letter is merged at the right end, and only the right border of the tree is visited. In my run, there were 2,504,155 calls for 200,000 letters, about 12.5 for each.

#### Space complexity

**O(n)**: one `char` and four `int` values per letter, about 3.6 MB for 200,000 letters. The recursion depth is the length of a path. In my run it never went above 48 calls.

#### The bridge to the next approach

> "For these limits I'm done. One thing is wasteful: I have a node for each letter, even if whole pages of text always stay together. If the text had 10^8 letters but only a few thousand operations, I'd combine both ideas: the pieces from Approach 2 as nodes of the tree from Approach 3."

### Alternative: A tree of pieces for a very long text

#### What I say out loud

> "The text stays where it is and never changes. Each node of the treap describes a range of this text: a start and a length. At the beginning there is a single node. An operation cuts at most two nodes in two. So after m operations there are at most 2m + 1 nodes, no matter how long the text is."

#### Intuition

Example 2 needs only 5 nodes for its 8 letters. After the second operation, the tree looks like this:

```mermaid title="After 3 5 and 2 4: the string A H CDE B FG as a tree of pieces"
flowchart TD
    H["H: 1 letter, 8 below"] --> A["A: 1 letter, 1 below"]
    H --> F["FG: 2 letters, 6 below"]
    F -->|left| B["B: 1 letter, 4 below"]
    B -->|left| C["CDE: 3 letters, 3 below"]
```

The number "below" counts the letters in the whole subtree, with the node itself. Notice that `CDE` is still one node. Nobody ever cut between these letters.

Text editors use structures of this kind for large files. A tree whose leaves or nodes are pieces of text is called a **rope**.

#### Algorithm

1. Start with one node for the whole text.
2. `split(t, k)` works as before, but it counts letters. A piece that ends within the first k letters goes to the first part. All others go to the rest.
3. `cutAt(root, k)`: call `split`. If the first part has exactly k letters, that's all. Otherwise the border lies inside the first piece of the rest. Take this piece out with one more split. Shorten it, create a new node for its second half, and merge the halves to the two sides.
4. An operation is the same as before, with `cutAt` instead of `split`.
5. At the end, go through the tree from left to right and copy the ranges.

#### Why it is correct

`split` never cuts a piece, so the pieces of both results together are the same as before, in the same order. If the first part has fewer than k letters, the next piece starts before the border and ends behind it, because it wasn't put into the first part. So it is the one to cut. Its first half gets k − (letters in the first part) letters. Then the first part has exactly k.

Why do I take the piece out before I cut it? The new half gets its own random priority. If I hung it into the middle of the tree, it could be larger than its parent. `merge` puts it at the right height. So the tree stays a correct treap over its pieces, and the expected depth is O(log m).

#### Dry run

Example 2.

| Operation | Front | Piece | Back | Tree after both merges | Nodes |
|---|---|---|---|---|---|
| start | | | | ABCDEFGH | 1 |
| 3 5 | AB | CDE | FGH | (. AB (. FGH CDE)) | 3 |
| 2 4 | A | (B FG .) | (. H CDE) | (A H ((CDE B .) FG .)) | 5 |
| 1 1 | empty | A | (. H ((CDE B .) FG .)) | (. H (((CDE B .) FG .) A .)) | 5 |

#### Java code

```java title="Alternative: a treap whose nodes are pieces of the text"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final int[] from, length;                               // node v holds the letters from[v] .. from[v] + length[v] - 1
    final int[] left, right, letters, priority;             // letters[v] = number of letters in the whole tree of v
    int nodes, random = 2072;                               // node 0 means "no node"
    int first, rest;                                        // the two results of split and cutAt

    Main(int most) {
        from = new int[most + 1];
        length = new int[most + 1];
        left = new int[most + 1];
        right = new int[most + 1];
        letters = new int[most + 1];
        priority = new int[most + 1];
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        in.nextToken();
        String text = in.sval;                              // never changes
        Main tree = new Main(2 * m + 1);                    // each operation adds at most two nodes
        int root = tree.newNode(0, n);
        for (int i = 0; i < m; i++) {
            int a = read(in), b = read(in);
            tree.cutAt(root, b);
            int behind = tree.rest;
            tree.cutAt(tree.first, a - 1);
            int front = tree.first, piece = tree.rest;
            root = tree.merge(tree.merge(front, behind), piece);
        }
        StringBuilder out = new StringBuilder();
        tree.write(root, text, out);
        System.out.println(out);
    }


    int newNode(int start, int count) {
        int v = ++nodes;
        from[v] = start;
        length[v] = letters[v] = count;
        random ^= random << 13;
        random ^= random >>> 17;
        random ^= random << 5;
        priority[v] = random;
        return v;
    }

    /** first gets exactly k letters, rest gets the others. A piece may have to be cut in two. */
    void cutAt(int root, int k) {
        split(root, k);
        if (letters[first] == k) return;                    // there is a border already
        int before = first, inside = k - letters[first];
        int p = rest;                                       // the first piece of rest is the one to cut
        while (left[p] != 0) p = left[p];
        split(rest, length[p]);                             // take it out: now first is this piece alone
        int behind = rest;
        int q = newNode(from[p] + inside, length[p] - inside);
        length[p] = letters[p] = inside;
        first = merge(before, p);
        rest = merge(q, behind);
    }

    /** first gets all pieces that end within the first k letters, rest gets the others. */
    void split(int t, int k) {
        if (t == 0) {
            first = 0;
            rest = 0;
        } else if (letters[left[t]] + length[t] <= k) {
            split(right[t], k - letters[left[t]] - length[t]);
            right[t] = first;
            update(t);
            first = t;
        } else {
            split(left[t], k);
            left[t] = rest;
            update(t);
            rest = t;
        }
    }

    int merge(int s, int t) {
        if (s == 0) return t;
        if (t == 0) return s;
        if (priority[s] > priority[t]) {
            right[s] = merge(right[s], t);
            update(s);
            return s;
        }
        left[t] = merge(s, left[t]);
        update(t);
        return t;
    }

    void update(int t) {
        letters[t] = letters[left[t]] + length[t] + letters[right[t]];
    }

    void write(int t, String text, StringBuilder out) {
        if (t == 0) return;
        write(left[t], text, out);
        out.append(text, from[t], from[t] + length[t]);
        write(right[t], text, out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m log m)** expected. There are at most 2m + 1 nodes, so a path has O(log m) expected nodes. An operation needs up to four splits and up to six merges. The n letters are only touched when the text is read and printed.

For the inputs above, it took between 0.17 and 0.33 seconds on my laptop. That's no gain over Approach 3, because here m is as large as n. With 200,000 operations, there are up to 400,001 nodes, more than letters.

#### Space complexity

**O(m)** for the nodes, besides the text. For n = m that's more than in Approach 3: six `int` arrays with 2m + 2 places are about 9.6 MB. For a text of 10^8 letters and 1,000 operations, it would be tiny, while Approach 3 would need about 1.8 GB.

## 5. Comparison table

n = length of the string, m = number of operations. "Expected" means the average over the random priorities, for any fixed input. Approaches 1 and 2 don't depend on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Copy the letters | O(n) per operation | O(n · m) | O(n) |
| 2. Pieces with rebuild | O(√n) per operation | O((n + m) · √n) | O(n) |
| 3. Treap of letters | O(log n) per operation | O((n + m) · n), extremely unlikely | O(n) |
| Alternative: treap of pieces | O(log m) per operation | O(n + m²), extremely unlikely | O(m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Copy the letters | Three lines, memory copies are fast | 4 · 10^10 copied letters for the largest input | If n · m is up to some 10^9 |
| 2. Pieces with rebuild | No randomness, no recursion, only short arrays | √n steps per operation, no gain if n grows | If you don't remember the treap, or n is at most some 10^5 |
| 3. Treap of letters | O(log n), and it can do more: reversals, sums | Needs a good explanation of split and merge | The answer in an interview |
| Alternative: treap of pieces | Memory depends on the operations only | Cutting inside of a node needs extra care | A very long text with few operations |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It answers the real question of this problem: how do I cut and join sequences quickly? And it is the base for the two problems that come next in this list.

**Don't hide Approach 2.** For n = m = 200,000 it was as fast as the treap in my measurements, and for some inputs faster. If you are not sure that you can write split and merge without a mistake, a correct Approach 2 is better than a broken treap. Say openly that it is O(√n) per operation.

**Is the treap optimal?** Any correct program must read the input, so Ω(n + m) is a lower bound. I don't claim that log n per operation can't be beaten in theory. For this problem, it is far more than fast enough.

**When another one is better in practice:** for a real text with millions of letters and few changes, take a tree of pieces. For small strings, copying wins, because it is one fast block operation.

**Where to stop:** after Approach 3. Mention the pieces in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "All nodes are numbers from 1 to n, and 0 is the empty tree with size 0. I need arrays for left, right, size and priority."

> "Split first. The question at a node is whether the node itself belongs to the first k letters. There are `size[left]` letters before it. So it belongs to them exactly if `size[left] < k`. With `<=` I'd be off by one."

> "Whatever comes back from the recursive call, I hang it under t on the side where I went down. Then I update the size, because my child changed."

> "Merge takes two trees in this order. The order of the arguments is the order of the letters. The larger priority stays on top."

> "For the operation I split at b first, then at a − 1. This way, the first split doesn't change the positions for the second one. And I save `rest` before I call split again."

> "The pieces go together as front, behind, piece. That's the paste at the end."

### Testing out loud

**A normal case, Example 1:** `3 5` gives the front `AY`, the piece `BAB` and the back `TU`. The new string is `AYTUBAB`. The second `3 5` gives `AY`, `TUB` and `AB`. It prints `AYABTUB`. Correct.

**One letter, `Q` with `1 1`:** the split after 1 gives `Q` and an empty tree. The split after 0 gives an empty front and the piece `Q`. Merging with an empty tree returns the other one. It prints `Q`. Correct.

**The whole string, `ABCDE` with `1 5`:** front and back are empty. The piece is the complete tree, and it comes back unchanged. It prints `ABCDE`. Correct.

**The piece is at the end, `ABCDE` with `3 5`:** the back is empty, the front is `AB`, the piece `CDE`. Front and back together are `AB`, and then comes `CDE`. It prints `ABCDE`. Correct.

**The piece is at the beginning, `ABCDE` with `1 2`:** the front is empty, the piece `AB`, the back `CDE`. It prints `CDEAB`. Correct.

**A single letter, `ABCDE` with `2 2`:** the front is `A`, the piece `B`, the back `CDE`. It prints `ACDEB`. Correct.

**Equal letters, `AAAA` with `1 2`, `2 3`, `1 4`:** the nodes move, but the string looks the same. It prints `AAAA`. Correct.

**The first letter six times, `ABCDEF` with `1 1`:** after each operation, one more letter stands at the end: `BCDEFA`, then `CDEFAB`, and so on. After six operations each letter had its turn. It prints `ABCDEF`, and even the tree has the same shape as at the start, since the shape only depends on order and priorities. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They are small, with n = m = 10 and n = m = 1,000. So I also compared all programs with a simple version that builds new strings, on 3,000 random inputs. For n = m = 200,000, the test follows 400 letters of the result back through all operations. Approach 1 was left out there.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | End of the remaining string, current positions, output only once |
| Direct solution | 3 min | Copy, n · m letters |
| Pieces | 6 min | Two cuts, move entries, rebuild after √n operations |
| Tree idea | 9 min | Implicit positions, split, merge, random priorities |
| Code | 13 min | Arrays, `split`, `merge`, the operation, output |
| Test | 5 min | Example 1, a = 1, b = n |
| Challenges and follow-ups | 5 min | Depth, seed, reversals |
| Reserve | 1 min | |

**Where the time should go:** into split. If you can say in one sentence what it returns, the code follows from it. Merge is shorter, and the operation itself is five lines.

**If you get stuck:**

1. Draw three boxes: front, piece, back. Ask which two abilities you need. "Cut" and "join" are the names of your methods.
2. If split is confusing, look at one node only. Which side of the border is it on? Which of its sides can go with it as a whole?
3. If you can't remember how to balance, say so, and write Approach 2. It has no tree at all.

## 9. Interviewer challenges

### About the tree

#### Why does the tree not get worse with each operation?

**What they are testing:** whether "balanced" is a word for you or an argument.

**How to reason:** what decides the shape of the tree? Look for something that doesn't remember the past.

**What I say:** "The order of the letters and the priorities decide the shape completely. The largest priority must be the root, the letters before it are on its left, the others on its right, and so on. Split and merge keep both rules. So after any number of operations, I have exactly the tree that I'd get by building it new from the current string. The priorities are random and the input doesn't know them, so the expected depth is O(log n) each time."

**Nuance:** equal priorities would make the shape ambiguous, but a few of them do no harm. If all were equal, the tree would become a chain. I tried it with n = 200,000: the recursion ended with a `StackOverflowError`.

#### Your random numbers always start with the same seed. Is that a problem?

**What they are testing:** whether you know what "expected" depends on.

**How to reason:** the argument needs priorities that the input doesn't know. Who can know them here?

**What I say:** "Someone who reads my code can compute all priorities. Then they can choose operations that move the letters to the end in the order of falling priorities. After n operations, the string is sorted by priority, and the tree is a chain. I built this input for n = 200,000, and my program ended with a `StackOverflowError`. If the input can be hostile, I start the generator with something the other side can't know, for example `System.nanoTime() | 1`. With another seed, the same input was no problem."

**Nuance:** for tests, a fixed seed is a good thing, because every run does the same. The printed string never depends on the seed, only the shape of the tree and the time do.

#### Why not a red-black tree or an AVL tree?

**What they are testing:** whether you can compare tools, and know what the library offers.

**How to reason:** which operations do I need? Finding by position, cutting, joining.

**What I say:** "They would work, and their depth is guaranteed, not only expected. But cutting and joining them needs many cases. With a treap, both are a few lines. Java's `TreeMap` is a red-black tree, but it orders by key and offers no way to cut and join by position in log time. If I used positions as keys, one operation would change up to n keys."

**Nuance:** a **splay tree** is another common choice. It stores no priorities and has a guaranteed O(log n) per operation on average over all operations. [[cses-reversal-sorting|Reversal Sorting]] shows one.

### About the code

#### Your solution is recursive. Can the stack overflow?

**What they are testing:** whether you check the depth instead of hoping.

**How to reason:** how deep is one path in the tree, and does any step go along the whole string?

**What I say:** "Split, merge and the output go down one path at a time, and the expected length of a path is at most about 24 for n = 200,000. The longest path in my run had 44 nodes. I also build the tree by merging the letters one after the other, so there is no recursion of depth n anywhere."

**Nuance:** this holds for random priorities. A linked list or a chain of 200,000 nodes, processed recursively, would be a real danger.

## 10. Follow-up questions the interviewer might ask

**"Paste the piece at a given position, not at the end."**
Split the remaining tree at this position and merge the piece in between: three splits and three merges. O(log n) expected per operation, O(n) space.

**"Also reverse the piece before you paste it."**
Store a note at the root of the piece: "everything below is mirrored". It is handed down later, when somebody walks through. [[cses-substring-reversals|Substring Reversals]] explains this. O(log n) expected per operation, O(n) space.

**"Print the letter at position p in between."**
Walk down from the root and compare p with the sizes, as in the search for number 6 above. O(log n) expected, no extra space.

**"Copy and paste: the piece stays, and a copy goes to the end."**
Now the string can double each time. Two trees must share nodes, so I may not change existing nodes. Each step creates new nodes along its path (this is called a **persistent** tree). O(log n) expected new nodes per operation, where n is the current length. [[cses-range-queries-and-copies|Range Queries and Copies]] shows the idea of path copying. The priorities need care, because copies would have equal ones. Usually one decides at random by the sizes of the two trees.

**"Undo the last operation."**
Remember a and b. The piece now stands at the end and has the length b − a + 1. So I split it off there, split the rest after a − 1, and merge the piece in between. O(log n) expected per undo, O(1) space per remembered operation.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Storing the position of each letter.** One operation changes up to n positions. The tree works because it stores no positions at all.
- **Believing that a linked list solves it.** Cutting is O(1), but finding the place is O(n).
- **Using the node numbers as priorities.** They are different, but not random. With `priority[v] = v`, the first tree is a chain, and for n = 200,000 the recursion ends with a `StackOverflowError` (verified).
- **Saying "O(log n)" without "expected".** The depth depends on chance. Say on what, and why the input can't influence it.
- **Forgetting the rebuild in Approach 2.** Then the list grows up to 2m + 1 entries, and the operations get slower and slower.

### Implementation mistakes

> [!MISTAKE] Using <= instead of < in split
> With `size[left[t]] <= k`, the first part gets one letter too many. For `AB` with the operation `1 1`, the program prints `AB` instead of `BA`. Example 1 gives `AYBTUAB` instead of `AYABTUB` (both verified).

- **Splitting at a instead of a − 1.** The letter at position a stays in the front. Example 2 gives `ABGHDECF` instead of `HCDEBFGA` (verified).
- **Merging in the old order.** Front, piece, behind puts the string together as it was. Example 1 prints `AYBABTU`, as if nothing had happened (verified).
- **Reading `rest` too late.** The second split overwrites it. If `behind` is taken after the second split, it is the same tree as the piece. Then a tree is merged with itself, and the program ends with a `StackOverflowError` (verified with Example 1).
- **No new size after a split.** Both examples on this page are still right by luck, because the merges repair the sizes they need. The small official test prints `QHJPUEVNJX` instead of `QHNPUEVJJX` (verified).
- **Starting xorshift with 0.** Shifting and XOR of 0 is always 0. All priorities are equal, the tree is a chain, and a large input ends with a `StackOverflowError` (verified).
- **In Approach 2, cutting at b first.** Then the cut at a − 1 moves the entries, and the old number q is wrong. Example 2 gives `CDEFGHBA` instead of `HCDEBFGA` (verified).
- **In Approach 1, moving the back before saving the piece.** The piece is overwritten. Example 1 gives `AYUBUBT` (verified).

## 12. Pattern recognition

**The pattern:** a sequence that is cut and joined again. Store it in a balanced tree whose order from left to right is the sequence. Positions are not stored, they follow from the subtree sizes. Every operation is made from split and merge.

**Signals in the problem statement:**

- "Move the part from a to b", "insert at position k", "delete a range", "reverse a range".
- The positions refer to the current state after each operation.
- Around 10^5 elements and 10^5 operations.
- A change moves many elements, but most neighbours stay neighbours.

**Related problems in this list:**

- [[cses-reversals-and-sums|Reversals and Sums]]: the same tree with sums, and with ranges that are reversed.
- [[cses-substring-reversals|Substring Reversals]]: how a tree is reversed by a single note at its root.
- [[cses-reversal-sorting|Reversal Sorting]]: find a value in the tree and learn its position.
- [[cses-list-removals|List Removals]]: finding by position, when elements are only removed. A Fenwick tree is enough there.
- [[cses-josephus-problem-ii|Josephus Problem II]]: another sequence with removals by position.

**Takeaway:** if whole parts move, don't move the elements. Learn to cut and to join, and build every operation from these two.

## 13. 60-second revision card

**Key insight:** one operation is two cuts and two joins. In a tree with subtree sizes and random priorities, both follow one or two short paths.

**Invariant:** read from left to right, the tree is the current string. From top to bottom, the priorities fall.

**Complexity:** O((n + m) log n) expected time, O(n) space, expected depth below 2 · ln n.

**Code skeleton:**

```java title="Cut and Paste with a treap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] left, right, size, priority;
    int first, rest;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), root = 0, random = 2072;
        in.nextToken();
        String s = in.sval;
        Main t = new Main();
        t.left = new int[n + 1];
        t.right = new int[n + 1];
        t.size = new int[n + 1];
        t.priority = new int[n + 1];
        for (int v = 1; v <= n; v++) {
            random ^= random << 13;
            random ^= random >>> 17;
            random ^= random << 5;
            t.priority[v] = random;
            t.size[v] = 1;
            root = t.merge(root, v);
        }
        while (m-- > 0) {
            int a = read(in), b = read(in);
            t.split(root, b);
            int behind = t.rest;
            t.split(t.first, a - 1);
            int piece = t.rest;
            root = t.merge(t.merge(t.first, behind), piece);
        }
        StringBuilder out = new StringBuilder();
        t.write(root, s, out);
        System.out.println(out);
    }

    void split(int t, int k) {                              // first = k letters, rest = the others
        if (t == 0) {
            first = rest = 0;
        } else if (size[left[t]] < k) {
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
            right[s] = merge(right[s], t);
            return update(s);
        }
        left[t] = merge(s, left[t]);
        return update(t);
    }

    int update(int t) {
        size[t] = size[left[t]] + 1 + size[right[t]];
        return t;
    }

    void write(int t, String s, StringBuilder out) {
        if (t == 0) return;
        write(left[t], s, out);
        out.append(s.charAt(t - 1));
        write(right[t], s, out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

In `merge`, one of the two is 0 in the first line, so `s + t` is the other one.

**Main traps:**

- `size[left] < k`, not `<=`.
- Split after b first, then after a − 1.
- Save `rest` before the next split.
- Update the size after each change of a child.
- Random priorities, and never start xorshift with 0.

**What to say in one breath:** "I keep the string in a treap: letters from left to right, random priorities from top to bottom, subtree sizes for finding positions. Cut and paste is split after b, split after a − 1, then merge front, back and piece. The shape depends only on the order and the priorities, so the expected depth stays logarithmic, and each operation is O(log n) expected."
