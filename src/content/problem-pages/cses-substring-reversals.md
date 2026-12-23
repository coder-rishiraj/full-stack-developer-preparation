---
problemId: cses-substring-reversals
title: Substring Reversals
source: cses
sourceUrl: https://cses.fi/problemset/task/2073
difficulty: hard
patterns: [advanced, strings, lazy-propagation, sqrt-decomposition, binary-search-tree]
relatedLessons: [a12-segment-trees, a6-bst, a2-two-pointers, a1-recursion, a1-strings-stringbuilder, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a string with n capital letters, at the positions 1 to n. Then come m operations, each with two numbers a and b: reverse the part of the string from position a to position b. All other letters stay where they are.

The operations are done one after the other. Each one works on the string that the last one left behind. Print the string at the end.

**Example 1** (the CSES example)

```text
Input            Output
7 2              AYAUTBB
AYBABTU
3 4
4 7
```

The first operation turns `BA` at the positions 3 and 4 into `AB`: the string is now `AYABBTU`. The second one reverses `BBTU` at the positions 4 to 7 into `UTBB`.

**Example 2** (an extra example)

```text
Input            Output
7 3              BFGDEAC
ABCDEFG
2 5
4 7
1 6
```

`BCDE` becomes `EDCB`, so the string is `AEDCBFG`. Then `CBFG` becomes `GFBC`: `AEDGFBC`. Then the first six letters `AEDGFB` become `BFGDEA`.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 2 · 10^5.
- The string has the length n and only letters from A to Z.
- 1 ≤ a ≤ b ≤ n for each operation.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Reversing a part of an array is a well-known loop. The difficulty is that 200,000 long parts are reversed, and they overlap.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. How many swaps does it make if every operation is about the whole string?
3. Reverse the same part twice on paper. Which work was for nothing?
4. Do Example 2, but don't rewrite the letters. Invent a way to write down "this part is read backwards". What happens when a later operation cuts through such a part?
5. Test with both examples, with a = b, and with the whole string.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Nobody looks at the string before the end. So you don't have to do the swaps now, you only have to remember them. A part that is reversed twice needs no swap at all. What must you remember, and for which part?

> [!HINT] Hint 2: the kind of tool you need
> Keep the letters in a balanced binary tree, read from left to right. The mirrored sequence is the same tree with left and right exchanged at every node. That can be written as one mark at the root. To apply it to the positions a to b, you must be able to cut a tree at a position and to join two trees.

> [!HINT] Hint 3: almost the whole plan
> Use a tree with subtree sizes and random priorities. `split(t, k)` cuts off the first k letters, `merge(s, t)` joins. For an operation, split after b and after a − 1, toggle the mark at the root of the middle part, and merge the three parts in the old order. Before any method uses the children of a node with a mark, it swaps them, toggles both their marks, and clears its own. Do the same while printing.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `AYAUTBB`
- [ ] Example 2 gives `BFGDEAC`
- [ ] The same operation twice gives the old string
- [ ] I know in which moments a mark must be carried out
- [ ] The output doesn't forget marks that are still waiting

## 3. Interview script: understand the problem (≈3 min)

**Me:** Reversing means that the letters at a and b change places, then a + 1 and b − 1, and so on. The letters outside of the part don't move?

**Interviewer:** Right.

**Me:** Can the parts overlap, or can one lie inside the other?

**Interviewer:** Both. The parts are arbitrary.

**Me:** And you only look at the string at the end?

**Interviewer:** Yes.

**Me:** Then I could try to be lazy. Let me do Example 2 with arrows instead of swaps. An arrow says in which direction a part must be read.

```text
start    A B C D E F G        ->

2 5      A   B C D E   F G
         ->  <-------  ->     read: A EDCB FG

4 7      the part starts inside of the arrow <-------
         A   B C | D E   F G
         ->  <---  <---  ->   read in the order A, D E, then B C, then F G
```

**Me:** This is where it gets interesting. Position 4 lies inside the part that is read backwards. So I have to cut the arrow. In the current order, `D E` comes first, because the part is read from its right end. Then come `B C` and `F G`, and these two must be reversed together.

**Interviewer:** What happens to the arrow over B C?

**Me:** It was backwards, and it is reversed again, so B C is read forwards. The two reversals cancel. And F G becomes backwards and stands before B C. So I get A, then DE backwards, then FG backwards, then BC forwards: `A ED GF BC`. That is `AEDGFBC`, the string from the example.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m ≤ 2 · 10^5 | One operation makes up to n / 2 swaps. All together, up to 2 · 10^10 swaps, which is too much. |
| 1 ≤ a ≤ b ≤ n | Never an empty part. For a = b nothing changes. |
| Letters A–Z | No operation depends on the letters. |
| Time limit 1 s | Up to 400,002 numbers and the string must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The parts may overlap in any way | I must be able to cut through a part that was reversed before. |
| Only the last string is printed | Reversals can be postponed, and two of them can cancel. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I do the operations in the given order | They can't be sorted, since each one refers to the current positions. |
| The upper-case letters need no check | The statement guarantees them. |

### Edge cases I will keep in mind

- One letter.
- The whole string is reversed.
- A part with only one letter, a = b.
- The same part is reversed twice.
- A part that reads the same in both directions.
- Two halves are reversed, and then the whole string: the halves change places.

## 4. Think out loud: from first idea to best solution

> "Swapping letters costs up to n / 2 steps per operation. But nobody looks at the string before the end, so I can postpone the swaps and only write down directions. With a list of parts, each with a direction, one operation costs about √n. With a tree of parts, a single mark at the root of a subtree reverses everything below it, and an operation costs about log n."

### Approach 1: Swap the letters (too slow)

#### What I say out loud

> "Two indices start at the two ends of the part. I swap the letters and move both indices inwards until they meet."

#### Intuition

This is the usual way to reverse an array with [[a2-two-pointers|two pointers]]. It needs no extra memory, and the string is always up to date.

#### Algorithm

1. Read the string into a `char` array.
2. For each operation, set `l = a - 1` and `r = b - 1`, since the array starts at 0.
3. While l < r, swap the letters at l and r, then l + 1, r − 1.
4. Print the array at the end.

#### Why it is correct

The letter at distance d from the left end must go to distance d from the right end, and the other way round. The loop does this for each d until the middle. A middle letter stays, as it should.

#### Dry run

Example 2.

| Operation | String before | Swaps (positions) | String after |
|---|---|---|---|
| 2 5 | ABCDEFG | 2 and 5, 3 and 4 | AEDCBFG |
| 4 7 | AEDCBFG | 4 and 7, 5 and 6 | AEDGFBC |
| 1 6 | AEDGFBC | 1 and 6, 2 and 5, 3 and 4 | BFGDEAC |

#### Java code

```java title="Approach 1: swap the letters (only for small inputs)"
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
        for (int i = 0; i < m; i++) {
            int a = read(in), b = read(in);
            reverse(text, a - 1, b - 1);                    // positions 1..n are the indices 0..n-1
        }
        System.out.println(new String(text, 0, n));
    }

    /** Swaps the outer pair of letters, then the next pair, until the two ends meet. */
    static void reverse(char[] text, int l, int r) {
        while (l < r) {
            char h = text[l];
            text[l++] = text[r];
            text[r--] = h;
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads the numbers and the word, and it is much faster than `Scanner`.

#### Time complexity

**O(n · m)** in the worst case: at most n / 2 swaps for each operation. For 200,000 operations on the whole string, that's 200,000 · 100,000 = 2 · 10^10 swaps. In this case, my laptop needed about 17 seconds. For random operations, I counted 6,665,782,155 swaps, and it took 5.8 seconds. The limit is 1 second.

#### Space complexity

**O(n)** for the letters, O(1) besides them.

#### The bridge to the next approach

> "In the worst case I reverse the whole string again and again, and every second time undoes the time before. The letters of a part stay together, only the direction changes. So I leave the letters alone and keep a list of parts with a direction, like the arrows in my drawing."

### Approach 2: A list of parts with a direction

#### What I say out loud

> "The text stays as it is. My list has entries like 'from here to there, backwards'. For an operation, I cut the list at both ends of the range. Then I turn around the order of the entries in between and flip their directions. Each operation adds up to two entries, so after about √n operations I write out the string and start again."

#### Intuition

Example 2 as the program does it. The sign `<` means "read backwards":

```text
start    [ABCDEFG]
2 5      [A][BCDE]<[FG]                    read: A EDCB FG
4 7      [A][DE]<[FG]<[BC]                 read: A ED GF BC
1 6      [B]<[FG][DE][A]<[C]               read: B FG DE A C
```

In the second line of the operations, `[BCDE]<` was cut into `[DE]<` and `[BC]<`. Notice the order: the current string has E D C B there, so the part with the *last* letters of the text comes first.

In the last operation, only the order of a few entries changed. The letters F and G were never moved, although they were reversed twice.

A long list makes operations slow, and frequent writing is slow too. With √n operations between two rebuilds, both cost about the same. This is a **square root decomposition** of the operations.

#### Algorithm

1. Start with one part, the whole text, read forwards.
2. `cutAt(k)`: walk over the parts until k letters are passed. If this is inside a part, cut it in two. Return the number of the part that starts behind the first k letters. For a part that is read backwards, the first letters are at its right end in the text.
3. For each operation, cut at a − 1 and at b. The parts in between hold the letters a to b. Flip the direction of each one and turn their order around.
4. After every `limit` ≈ √n operations, and at the end, write out the string and start with one part again.

#### Why it is correct

**Invariant:** reading the parts in order, each in its direction, gives the current string.

To read a sequence of parts backwards, start with the last part and read it against its direction, then the one before it, and so on. That's what step 3 stores. A backwards part becomes a forwards part, so two reversals cancel.

A cut doesn't change what is read. Take a part `from .. to` that is read backwards. Its first k letters are at `to - k .. to - 1`. These must stay the first entry, and `from .. to - k - 1` the second one.

Each operation adds at most two parts. After `limit` operations there is one part again. So 2 · `limit` + 1 places are enough.

#### Dry run

Example 2. Here `limit` is 3.

| Operation | List before | After both cuts | Entries that turn around | List after |
|---|---|---|---|---|
| 2 5 | [ABCDEFG] | [A] [BCDE] [FG] | 1 | [A] [BCDE]< [FG] |
| 4 7 | [A] [BCDE]< [FG] | [A] [DE]< [BC]< [FG] | 2 to 3 | [A] [DE]< [FG]< [BC] |
| 1 6 | [A] [DE]< [FG]< [BC] | [A] [DE]< [FG]< [B] [C] | 0 to 3 | [B]< [FG] [DE] [A]< [C] |

After the third operation, the program writes out `BFGDEAC`.

#### Java code

```java title="Approach 2: a list of parts with a direction"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    char[] text;                                            // the string at the last rebuild
    final int[] from, to;                                   // piece i = text[from[i]] .. text[to[i] - 1]
    final boolean[] back;                                   // back[i]: piece i is read from right to left
    int count;                                              // number of pieces

    Main(char[] text, int limit) {
        this.text = text;
        from = new int[2 * limit + 1];                      // each operation adds at most two pieces
        to = new int[2 * limit + 1];
        back = new boolean[2 * limit + 1];
        start();
    }

    /** One piece: the whole string. */
    void start() {
        from[0] = 0;
        to[0] = text.length;
        back[0] = false;
        count = 1;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in);
        in.nextToken();
        int limit = (int) Math.sqrt(n) + 1;                 // rebuild after this many operations
        Main list = new Main(in.sval.toCharArray(), limit);
        for (int i = 1; i <= m; i++) {
            int a = read(in), b = read(in);
            int p = list.cutAt(a - 1), q = list.cutAt(b) - 1;   // the pieces p to q hold the positions a to b
            list.reverse(p, q);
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
        System.arraycopy(back, i, back, i + 1, count - i);
        count++;
        if (back[i]) {                                      // the first k letters are the last ones in text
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

    /** Writes out the current string and starts again with one piece. */
    void rebuild() {
        char[] fresh = new char[text.length];
        int size = 0;
        for (int i = 0; i < count; i++) {
            if (back[i]) for (int k = to[i] - 1; k >= from[i]; k--) fresh[size++] = text[k];
            else for (int k = from[i]; k < to[i]; k++) fresh[size++] = text[k];
        }
        text = fresh;
        start();
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + m) · √n)** in the worst case. The list never has more than 2√n + 3 parts. An operation walks over it twice, and changes the entries in between. The string is written out m / √n + 1 times, with n letters each time.

For 200,000 random operations, I counted 89,419,402 passed parts, about 447 per operation. It took 0.28 seconds on my laptop.

#### Space complexity

**O(n)** for the text and its new copy. The list has only about 2√n entries.

#### The bridge to the next approach

> "The list has two slow steps. I walk along it to find a position, and I visit every part between a and b to flip its direction. A binary tree solves the first one, because I can jump over whole subtrees if I know their sizes. And the second one? If the range is one subtree, a single mark at its root can say 'flip all of this'. So I need a tree where any range can become a subtree of its own."

### Approach 3: A treap with a reverse mark (recommended)

#### What I say out loud

> "One node per letter, read from left to right. The nodes have random priorities, the larger one is always above, and that keeps the paths short. Split cuts a tree by position, merge joins two trees. For an operation, I split out the range a to b, toggle a mark at its root, and merge everything back in the same order. The mark means: this whole subtree still has to be mirrored. When a method comes to a marked node, it swaps the two children, passes the mark to both, and goes on."

#### Intuition

**The tree in short.** Read the left subtree, then the node, then the right subtree: that's the string. A node stores the size of its subtree, so a position can be found from the top. `split(t, k)` gives a tree with the first k letters and a tree with the others. `merge(s, t)` puts the letters of t behind those of s. The random priorities make the expected path length O(log n). This kind of tree is called a **treap**. [[cses-cut-and-paste|Cut and Paste]] derives it from the beginning, with all proofs. New on this page is the mark.

**What is the mirror image of a tree?** Take the string `ABCDE` in this tree, which my program really builds:

```mermaid title="The tree for ABCDE"
flowchart TD
    D["D"] --> C["C"]
    D --> E["E"]
    C -->|left| B["B"]
    B -->|left| A["A"]
```

```mermaid title="Its mirror image, read from left to right: EDCBA"
flowchart TD
    D["D"] --> E["E"]
    D --> C["C"]
    C -->|right| B["B"]
    B -->|right| A["A"]
```

Every node swapped its left and right side, not only the root. If only D swapped, the string would be `E D A B C`. The part `ABC` would be in the right place, but in the wrong direction. Notice also that the priorities still fall from top to bottom, because no node changed its height. So the mirror image is a correct treap.

**The mark.** Swapping at every node costs as much as Approach 1. So I only write a mark at the root:

> `flip[t]` is true: every node in the subtree of t, t itself included, still has to swap its children.

**Pushing the mark down.** Suppose a method comes to t and wants to know its real left child. Then t can't wait any longer. It swaps its two children. After that, the two subtrees still have to be mirrored inside. That is exactly the meaning of the mark, so both children get one. This step is called `push`, and the whole method **lazy propagation**.

This is what happens while the program prints `ABCDE` after the operation `1 5`. The trees are written as `(left root right)`, a point is an empty side, and a star is a mark:

```text
one mark at the root    (((A B .) C .) D* E)
push D                  (E* D ((A B .) C* .))        D swapped
push E                  (E  D ((A B .) C* .))        nothing below E
push C                  (E  D (. C (A B* .)))        C swapped
push B                  (E  D (. C (. B A*)))        B swapped
push A                  (E  D (. C (. B A)))         nothing below A
```

Look at the marks: they move down in front of the reader. In each line, the tree with its marks means the same string, `EDCBA`. The work isn't gone, it's only done when somebody comes by. And if nobody comes by before the next reversal, two marks can cancel.

**Two marks cancel.** If t passes its mark to a child that has one already, the child would have to be mirrored twice. That's the same as not at all. So the mark is *toggled*: true becomes false.

#### Algorithm

1. Build the tree by merging the letters one after the other.
2. For each operation: split after b, split the first part after a − 1. This gives front, middle and behind.
3. Toggle the mark at the root of the middle part.
4. Merge front, middle, behind.
5. `push(t)`: if t has a mark, swap its children, toggle the marks of both, and clear the mark of t.
6. Call `push(t)` in `split`, in `merge` and while printing, always before the children of t are used.

#### Why it is correct

**The string of a marked tree** is the string you'd read after carrying out all marks.

**`push` doesn't change the string.** Let L and R be the strings of the two subtrees with their own marks. If t has a mark, the whole string is: R backwards, t, L backwards. After the push, the old right child is on the left, with a toggled mark. So it is read as R backwards. The other side is read as L backwards. t has no mark any more. It's the same string.

**`split` and `merge` stay correct.** Both decide at a node t only after `push(t)`. Then `left[t]` and `right[t]` are the real sides, and the sizes are right, because mirroring doesn't change a size. From there on, the methods are the same as in a tree without marks. A child that is handed on as a whole keeps its mark, and the mark still means the same.

**The operation is right.** After the two splits, the middle tree holds exactly the letters a to b. Toggling its mark reverses its string and nothing else. The merges put the three parts together in the old order.

**The output is right,** because `write` pushes each node before it goes to the left.

**The 30-second version to say to the interviewer:**

> "The string is a treap: letters from left to right, random priorities, subtree sizes. To reverse a to b, I split out this range, toggle a mark at its root and merge back. The mark says that the whole subtree is still to be mirrored. Mirroring means swapping children at every node, so I do it lazily: whoever visits a marked node swaps its children and passes the mark on. Two marks cancel. Each operation visits O(log n) expected nodes."

#### Dry run

Example 2. The ranks of the random priorities are A 2, B 3, C 5, D 7, E 6, F 1, G 4.

| Operation | Front | Middle, before the mark | Behind | Tree after merging | String |
|---|---|---|---|---|---|
| start | | | | (((A B .) C .) D (. E (F G .))) | ABCDEFG |
| 2 5 | A | ((B C .) D E) | (F G .) | ((A E .) D (. C ((. B F) G .))) | AEDCBFG |
| 4 7 | ((A E .) D .) | (. C ((. B F) G .)) | empty | ((A E .) D (. C* ((. B F) G .))) | AEDGFBC |
| 1 6 | empty | ((A E .) D (. G (F* B .))) | C | ((. G* (F* B .)) D (. E (A* C .))) | BFGDEAC |

In the first operation, all marks were carried out while merging. After the second one, a mark waits at C. Without it, the tree would read `AEDCBFG`. With it, the part behind D is read backwards: `GFBC`.

Now look at the third operation. The split after 6 letters comes to C and must push the mark. After that, C has the old right subtree on its left. The program pushed C, G and B. The letter F got a mark that nobody needed: it is a single node. That does no harm.

In the last tree, F has a mark and G above it has one too. When the program prints, it first pushes G. This toggles the mark at B, whose own mark is then pushed on to F. The two marks at F cancel: the trace shows a push for G, B and A, but none for F.

#### Java code

```java title="Approach 3: a treap with a reverse mark (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    final char[] letter;                                    // node v holds one letter; 0 means "no node"
    final int[] left, right, size, priority;
    final boolean[] flip;                                   // the whole tree of v still has to be reversed
    int first, rest;                                        // the two results of split

    Main(String s) {
        int n = s.length();
        letter = (" " + s).toCharArray();
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        flip = new boolean[n + 1];
        int random = 2073;                                  // any start except 0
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
            int front = tree.first, middle = tree.rest;     // the letters before a, and a to b
            tree.flip[middle] ^= true;
            root = tree.merge(tree.merge(front, middle), behind);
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
            return;
        }
        push(t);                                            // from here on, left and right are the real ones
        if (size[left[t]] < k) {                            // t is one of the first k letters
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

    /** Joins two trees: all letters of s, then all letters of t. */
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
    }

    /** Appends the letters of the tree t from left to right. */
    void write(int t, StringBuilder out) {
        if (t == 0) return;
        push(t);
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

Details to mention:

- `split` leaves its two results in `first` and `rest`. I save `rest` in `behind` before the second split overwrites it.
- Node 0 means "no node". `push` may toggle its mark, but no method ever looks at it.
- The priorities come from **xorshift**, a random generator with three lines. It must not start with 0.

#### Time complexity

**O((n + m) log n)** expected. The expected length of a path is at most about 2 · ln n, that is 24 nodes for n = 200,000. An operation has two splits and two merges, and `push` adds a constant number of steps per visited node.

I counted 200,000 random operations with n = 200,000: 92.2 calls of `split` and `merge` per operation, and 7,479,139 marks were carried out, about 37 per operation. Compare this with 6,665,782,155 swaps in Approach 1. The program took 0.31 seconds on my laptop.

The **worst case is O((n + m) · n)**, if the priorities happen to give a chain. For an input that was made without knowing the priorities, this is extremely unlikely.

#### Space complexity

**O(n)**: a letter, four `int` and one `boolean` per node, about 3.8 MB. The recursion went at most 49 calls deep in my runs.

#### The bridge to the next approach

> "I'm done with the task. The part that people get wrong is the mark: when to push, when to toggle. There is a way to do without it, if I pay twice the memory. I keep the string and its mirror image, both ready."

### Alternative: Two trees, the string and its mirror image

#### What I say out loud

> "I keep two treaps. One holds the string, the other one holds the string read backwards. To reverse a range, I cut it out of both trees. The mirror tree has the same letters in the opposite order. That's exactly what I need. So I exchange the two pieces. Nothing is marked and nothing is pushed."

#### Intuition

Example 2, first operation:

```text
string    A | B C D E | F G
mirror    G F | E D C B | A

exchange the pieces in the middle:

string    A | E D C B | F G
mirror    G F | B C D E | A
```

Notice that both lines are still mirror images of each other after the exchange. So the same trick works for the next operation.

Position p of the string is position n + 1 − p of the mirror. The range a to b of the string is therefore the range n + 1 − b to n + 1 − a of the mirror.

#### Algorithm

1. Build two treaps: one from the string, one from the reversed string.
2. Split the string tree after b and after a − 1: front, middle, behind.
3. Split the mirror tree after n − a + 1 and after n − b: mirror of behind, mirror of middle, mirror of front.
4. New string: front, mirror of middle, behind. New mirror: mirror of behind, middle, mirror of front.
5. Print the string tree at the end.

#### Why it is correct

**Invariant:** the second tree is the first one read backwards. Let the string be X Y Z, with Y as the range. I write X' for X backwards. Then the mirror is Z' Y' X'. The new string should be X Y' Z, and the algorithm builds exactly this. Its mirror image is Z' Y X', because Y' backwards is Y. The algorithm builds this too. So the invariant holds again.

#### Dry run

Example 2.

| Operation | String cut in three | Mirror cut in three | New string | New mirror |
|---|---|---|---|---|
| 2 5 | A, BCDE, FG | GF, EDCB, A | AEDCBFG | GFBCDEA |
| 4 7 | AED, CBFG, empty | empty, GFBC, DEA | AEDGFBC | CBFGDEA |
| 1 6 | empty, AEDGFB, C | C, BFGDEA, empty | BFGDEAC | CAEDGFB |

#### Java code

```java title="Alternative: two trees, the string and its mirror image"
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
        letter = new char[2 * n + 1];                       // nodes 1..n: the string, n+1..2n: its mirror image
        left = new int[2 * n + 1];
        right = new int[2 * n + 1];
        size = new int[2 * n + 1];
        priority = new int[2 * n + 1];
        int random = 2073;                                  // any start except 0
        for (int v = 1; v <= 2 * n; v++) {
            letter[v] = v <= n ? s.charAt(v - 1) : s.charAt(2 * n - v);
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
        int forward = 0, mirror = 0;                        // two trees: the string, and the string read backwards
        for (int v = 1; v <= n; v++) {
            forward = tree.merge(forward, v);
            mirror = tree.merge(mirror, n + v);
        }
        for (int i = 0; i < m; i++) {
            int a = read(in), b = read(in);
            tree.split(forward, b);
            int behind = tree.rest;
            tree.split(tree.first, a - 1);
            int front = tree.first, middle = tree.rest;

            tree.split(mirror, n - a + 1);                  // in the mirror, position p is position n + 1 - p
            int frontMirror = tree.rest;
            tree.split(tree.first, n - b);
            int behindMirror = tree.first, middleMirror = tree.rest;

            forward = tree.merge(tree.merge(front, middleMirror), behind);
            mirror = tree.merge(tree.merge(behindMirror, middle), frontMirror);
        }
        StringBuilder out = new StringBuilder();
        tree.write(forward, out);
        System.out.println(out);
    }


    /** Cuts the tree t: the first k letters go to the tree first, the others to the tree rest. */
    void split(int t, int k) {
        if (t == 0) {
            first = 0;
            rest = 0;
        } else if (size[left[t]] < k) {
            split(right[t], k - size[left[t]] - 1);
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

Both trees live in the same arrays. The nodes 1 to n start in the string, the nodes n + 1 to 2n in the mirror. Later they mix. Each position of the string has two nodes that hold its letter.

#### Time complexity

**O((n + m) log n)** expected, with four splits and four merges per operation. That's twice as many as in Approach 3. For random operations, it took 0.52 seconds on my laptop, compared to 0.31.

#### Space complexity

**O(n)**, twice as many nodes as in Approach 3, but without the marks: about 7.2 MB.

## 5. Comparison table

n = length of the string, m = number of operations. "Expected" is the average over the random priorities, for any fixed input. Approaches 1 and 2 use no random numbers.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Swap the letters | O(n) per operation | O(n · m) | O(1) |
| 2. Parts with a direction | O(√n) per operation | O((n + m) · √n) | O(n) |
| 3. Treap with a reverse mark | O(log n) per operation | O((n + m) · n), extremely unlikely | O(n) |
| Alternative: two trees | O(log n) per operation | O((n + m) · n), extremely unlikely | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Swap the letters | Six lines, no extra memory | Up to 2 · 10^10 swaps | If n · m is up to some 10^8 |
| 2. Parts with a direction | Only short arrays and loops | Cutting a backwards part needs care; √n steps | If you want to avoid trees, and n is around 10^5 |
| 3. Treap with a reverse mark | Short paths, one mark per operation | Every use of a child needs a push before | The answer in an interview |
| Alternative: two trees | No marks, so no mistakes with marks | Twice the work and memory | If you know split and merge, but don't trust yourself with marks |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The interviewer wants to hear two things: how a range becomes a subtree, and why one mark is enough to reverse it.

**Is it optimal?** Reading the input and printing the string is Ω(n + m). For the operations, I don't know a better practical bound than log n, and I don't claim that there is none.

**When another one is better in practice:** in my measurements, Approach 2 was as fast as the treap for these limits, and faster for some inputs. It uses no recursion and no random numbers. If the interviewer allows O(√n) per operation, it's a good answer too. For larger n, the treap pulls ahead.

**Where to stop:** after Approach 3. The alternative is a nice remark: it shows that you understand what the mark replaces.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with the definition of the mark, as a comment. It includes the node itself."

> "`push`: if there is no mark, return. Otherwise swap left and right, toggle both children, clear my mark. All three steps are needed."

> "In `split`, the push comes directly after the test for the empty tree. Only then `size[left[t]]` is the number of letters that are really before t."

> "In `merge`, the root that stays on top gets a new child on one side. I must know which side is really left or right, so I push it first. The other root isn't opened here, it is pushed in the next call if necessary."

> "In the main loop, I use XOR to toggle: `flip[middle] ^= true`."

> "And I must not forget the output. Marks may still be waiting, so `write` pushes too."

### Testing out loud

**A normal case, Example 1:** `3 4` cuts out `BA`. The tree then reads `AYABBTU`. `4 7` cuts out `BBTU` and marks its root. When the program prints, it pushes the marks and prints `AYAUTBB`. Correct.

**One letter, `Q` with `1 1`:** the only node gets a mark. While printing, it swaps two empty children. It prints `Q`. Correct.

**The whole string, `ABCDE` with `1 5`:** front and behind are empty, and D gets the mark. Printing pushes D, E, C, B and A. It prints `EDCBA`. Correct.

**A part with one letter, `ABCDE` with `3 3`:** the middle part is the node C. Its mark is pushed during the merge, and nothing changes. It prints `ABCDE`. Correct.

**The same part twice, `ABCDE` with `2 4` and `2 4`:** the first operation gives `ADCBE`, the second one `ABCDE` again. It prints `ABCDE`. Correct.

**The same in both directions, `ABCBA` with `1 5`:** the nodes are mirrored, but the letters look the same. It prints `ABCBA`. Correct.

**Two halves, then everything, `ABCDEF` with `1 3`, `4 6`, `1 6`:** `CBAFED` after the two halves, then the whole string backwards: `DEFABC`. The halves have changed places. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have n = m = 10 and n = m = 1,000. So I also compared the programs with a version that builds new strings, on 3,000 random inputs. For n = m = 200,000, the test follows 400 letters of the result back through all operations. Approach 1 was left out there.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Overlapping parts, output only at the end |
| Swaps | 2 min | n / 2 per operation, 2 · 10^10 in total |
| Parts with a direction | 6 min | Cutting a backwards part, order and direction flip |
| Tree, split, merge | 7 min | Position from sizes, random priorities |
| The mark | 7 min | Mirror image, definition, push, cancelling |
| Code | 12 min | `push` first, then `split`, `merge`, `write` |
| Test | 5 min | Example 1, the same part twice |
| Challenges and follow-ups | 3 min | |

**Where the time should go:** draw the mirror image of a small tree. After this picture, the mark explains itself.

**If you get stuck:**

1. Forget the tree. Draw arrows over parts, as in section 3. That's already Approach 2.
2. Write split and merge without marks, and test them with a program that changes nothing. Then add `push`.
3. If the marks confuse you, offer the two trees from the alternative. It is only split and merge, twice.

## 9. Interviewer challenges

### About the mark

#### Why is it enough to push at the nodes you visit? The others still have wrong children.

**What they are testing:** whether you understand that the tree is a description, not the final state.

**How to reason:** who can notice a wrong child? Only somebody who looks at it.

**What I say:** "The children are not wrong, they are described together with a mark somewhere above or at the node. Nobody can read a child without coming through all nodes above it. On the way, each mark is pushed one level down. So when I arrive at a node, no mark is waiting above it, and after its own push, its children are the real ones."

**Nuance:** this only works for walks from the top. If I jumped directly to a node, for example with an array from letters to nodes, there could be marks above it. Then I'd have to collect them on the way up first. [[cses-reversal-sorting|Reversal Sorting]] has such a case.

#### Why do you toggle the mark? Couldn't you set it to true?

**What they are testing:** whether you thought about two reversals of the same part.

**How to reason:** what should happen if a child has a mark, and its parent passes another one?

**What I say:** "Two mirror images give the original. So the marks must cancel. If `push` sets the marks of the children to true, a reversal gets lost. For `ABCD` with the operations `1 3` and `1 4`, my program with this mistake prints `DBAC` instead of `DABC`."

**Nuance:** at the root of the middle part, setting would even work in my program, because the split has visited this root and cleared its mark. I toggle there as well. I don't want my code to depend on such a detail.

### About the tree

#### Does mirroring destroy the balance of the tree?

**What they are testing:** whether you check that the operation keeps all rules of the structure.

**How to reason:** which rules does a treap have? Order from left to right, priorities from top to bottom.

**What I say:** "No node changes its height when left and right are swapped. So every parent still has a larger priority than its children, and all depths stay the same. The tree is still the one and only treap for the new order of the letters. The expected depth stays O(log n), no matter how many reversals were made."

**Nuance:** the expected depth relies on priorities that the input doesn't know. With a fixed seed, someone could construct a bad input for my program. Against that, I'd take a start value from the clock.

#### Could you do it without random numbers?

**What they are testing:** whether you know other balanced structures.

**How to reason:** I need split and join by position, and a mark that can be pushed down.

**What I say:** "A splay tree can do it. It moves each visited node to the root and needs no priorities. The cost is O(log n) per operation, averaged over all operations, and this is guaranteed. The mark works in the same way. Or I take the list of parts, which is O(√n) without any randomness."

**Nuance:** in a splay tree, a single operation can still take n steps. Only the sum over all operations is bounded.

## 10. Follow-up questions the interviewer might ask

**"After each operation, print the letter at position p."**
Walk down from the root with the sizes, and push at each node. O(log n) expected per question, no extra space.

**"Also cut parts and paste them somewhere else."**
The tree can already do it: split, and merge in a different order. [[cses-cut-and-paste|Cut and Paste]] is this problem. O(log n) expected per operation.

**"Is the current string the same in both directions?"**
Store two hash values per node, for the string of the subtree and for its mirror image. A mark swaps the two. Then compare both at the root. O(log n) expected per change, O(1) per question. Equal hashes can be a coincidence, so it's right with high probability only.

**"Exchange A and B in the letters from a to b."**
A second mark, "exchange A and B below". It is passed down in the same way as the reversal, and two of them cancel too. O(log n) expected per operation.

**"The string has 10^9 letters, but there are only 1,000 operations."**
Use one node per part instead of one node per letter, with a start, an end, and the mark for the direction. There are at most 2m + 1 parts. O(m log m) expected, plus the output. The alternative in [[cses-cut-and-paste|Cut and Paste]] shows how to cut a node.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Swapping only the children of the root.** Then the two halves change places, but each half is still in the old direction. If the push doesn't pass the mark on, Example 1 gives `AYATUBB` instead of `AYAUTBB` (verified).
- **In the list of parts, reversing the order but not the directions.** Example 1 gives `AYBBTUA` (verified).
- **Believing that marks change the sizes.** They don't. That's why the split can trust the sizes.
- **Trying to sort or combine the operations first.** Each one refers to positions after the previous one.

### Implementation mistakes

> [!MISTAKE] Printing without pushing
> The splits and merges are right, but the last marks are still waiting in the tree. Example 1 prints `AYABBTU`, the string before the last operation. Example 2 prints `GFBDEAC` instead of `BFGDEAC` (both verified).

- **No push in split.** Example 1 is still right by luck. Example 2 prints `CBFDEAG` (verified).
- **No push in merge.** Example 1 prints `AYBABTU`, as if nothing had happened (verified).
- **Not clearing the mark after the push.** The node swaps its children at every visit. Example 1 prints `TUBBAAY` (verified).
- **Setting the children's marks to true.** `ABCD` with `1 3` and `1 4` gives `DBAC` instead of `DABC` (verified).
- **In Approach 2, cutting a backwards part like a forwards one.** Example 1 prints `AYBUTBA` (verified).
- **In the alternative, using the positions of the string for the mirror.** Then letters are lost or doubled. Example 1 prints `AYBABYA` (verified).

## 12. Pattern recognition

**The pattern:** an operation on a whole range is written as one mark at the root of a tree that holds exactly this range. The mark is passed down only when somebody goes there.

**Signals in the problem statement:**

- "Reverse the part from a to b", many times, with parts that overlap.
- Only the final state or a few questions are asked.
- Doing the operation twice cancels it.
- n and m around 10^5, so a loop over the range is too slow.

**Related problems in this list:**

- [[cses-cut-and-paste|Cut and Paste]]: the tree itself, with split, merge and the proof of the depth.
- [[cses-reversals-and-sums|Reversals and Sums]]: reversals mixed with questions about sums.
- [[cses-reversal-sorting|Reversal Sorting]]: here you choose the reversals yourself.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: the same laziness for adding and setting values.
- [[nc-reverse-string|Reverse String]]: the two pointers of Approach 1.

**Takeaway:** don't carry out an operation as long as nobody looks. Write it down once, at the top, and make sure that everybody who passes takes it along.

## 13. 60-second revision card

**Key insight:** the reversed sequence is the mirror image of the tree. One mark at the root describes it, and a push hands it down one level.

**Invariant:** the tree, read with all marks, is the current string. After `push(t)`, the children of t are the real ones.

**Complexity:** O((n + m) log n) expected time, O(n) space.

**Code skeleton:**

```java title="Substring Reversals with a treap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    int[] left, right, size, priority;
    boolean[] flip;
    int first, rest;

    Main(int n) {
        left = new int[n + 1];
        right = new int[n + 1];
        size = new int[n + 1];
        priority = new int[n + 1];
        flip = new boolean[n + 1];
        for (int v = 1, random = 2073; v <= n; v++) {
            random ^= random << 13;
            random ^= random >>> 17;
            random ^= random << 5;
            priority[v] = random;
        }
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), root = 0;
        in.nextToken();
        String s = in.sval;
        Main t = new Main(n);
        for (int v = 1; v <= n; v++) root = t.merge(root, t.update(v));
        while (m-- > 0) {
            int a = read(in), b = read(in);
            t.split(root, b);
            int behind = t.rest;
            t.split(t.first, a - 1);
            int front = t.first, middle = t.rest;
            t.flip[middle] ^= true;
            root = t.merge(t.merge(front, middle), behind);
        }
        StringBuilder out = new StringBuilder();
        t.write(root, s, out);
        System.out.println(out);
    }

    void split(int t, int k) {                              // first = k letters, rest = the others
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
        return t;
    }

    void write(int t, String s, StringBuilder out) {
        if (t == 0) return;
        push(t);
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

**Main traps:**

- Push before each use of a child: in split, in merge, and while printing.
- Toggle the marks, don't set them.
- Clear your own mark after the push.
- Save `rest` before the next split.

**What to say in one breath:** "I keep the string in a treap with subtree sizes. To reverse a to b, I split out the range, toggle a mark at its root, and merge back. The mark means that the whole subtree is mirrored. Whoever visits a marked node swaps its children and passes the mark on to both, and two marks cancel. Printing pushes the last marks. O(log n) expected per operation."
