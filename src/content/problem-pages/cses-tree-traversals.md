---
problemId: cses-tree-traversals
title: Tree Traversals
source: cses
sourceUrl: https://cses.fi/problemset/task/1702
difficulty: hard
patterns: [advanced-graphs, trees, stack, divide-and-conquer]
relatedLessons: [a6-construction, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A binary tree has n nodes with the labels 1 to n. Somebody has walked through it three times and written down the labels in three orders:

- **Preorder:** the node, then its left side, then its right side.
- **Inorder:** the left side, then the node, then the right side.
- **Postorder:** the left side, then the right side, then the node.

You get the first two lists. Print the third one.

**Input:** the number n, then a line with the preorder, then a line with the inorder.

**Output:** the n labels in postorder, separated by spaces.

**Example 1** (the official one)

- Input:
  - `5`
  - `5 3 2 1 4`
  - `3 5 1 2 4`
- Output: `3 1 4 2 5`
- Why: 5 is the root. 3 is its left child and 2 its right child. 2 has the children 1 and 4. In postorder, the left side gives 3, the right side gives 1, 4, 2, and the root 5 comes last.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10⁵.
- The labels are 1, 2, …, n, and each one appears once in each line.
- The two lines belong to a binary tree.
- The time limit is 1 second, and the memory limit is 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, try it first. A version that works for small trees comes quickly. The interesting part is a program that also survives the largest and strangest trees.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw a tree with six nodes and write down all three lists. Mark the root in each of them.
3. Write a program that is right for small trees.
4. Think of the tree with 10⁵ nodes that is worst for your program. Generate it and run it.
5. Compare your output for a tree with two real sides, not only for a chain.

> [!HINT] Hint 1: a small nudge
> You are asked for a list, not for a tree. Where does the root of the whole tree stand in the output? You know its place before you know anything about its two sides.

> [!HINT] Hint 2: the kind of tool you need
> The labels are 1 to n, so an array can tell you where each label stands in the inorder line. With it, a part of the tree is described by three numbers. Now think about a tree with 10⁵ levels: what happens to a method that calls itself once per level?

> [!HINT] Hint 3: almost the whole plan
> Fill the output from the last place to the first. Keep a stack of parts, where a part is a start in preorder, a start in inorder and a size. Take the top part and write its root into the last free place. Then push the left part, and after it the right part, so that the right one is handled first.

**Check yourself before revealing the walkthrough**

- [ ] The official example and my own six-node tree are right
- [ ] A chain of 10⁵ nodes finishes, to the left and to the right
- [ ] I can say how many steps my program needs for that chain
- [ ] My input and output code can handle 200,000 numbers well within a second

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get preorder and inorder, and I print the postorder. Do I have to build the tree?

**Interviewer:** You have to print the right list. How you get there is up to you.

**Me:** Then I'll see whether I need nodes at all. The labels are exactly the numbers from 1 to n?

**Interviewer:** Yes, each one once.

**Me:** Good, then a label can be an array index. How large is n?

**Interviewer:** Up to 10⁵, with one second.

**Me:** So n squared, 10¹⁰, is out. And the shape? Could the tree be a single chain?

**Interviewer:** Why do you ask?

**Me:** Two reasons. A chain is often the slowest case for the simple method. And it's 10⁵ levels deep. A recursive method would then have 10⁵ open calls, and the call stack may not have room for that.

**Interviewer:** There's no promise about the shape.

**Me:** Then I plan for the chain. Let me do an example by hand.

> preorder: `4 6 2 5 1 3`
>
> inorder: `2 6 5 4 3 1`

**Me:** The root is 4, because preorder starts with it. In inorder, 2, 6, 5 stand before the 4, and 3, 1 after it. So the left side has three nodes and the right side has two. For the left side I have preorder 6, 2, 5 and inorder 2, 6, 5: the root is 6, with 2 and 5 below it. For the right side I have 1, 3 and 3, 1: the root is 1, and 3 is its left child.

```text
         4
       /   \
      6     1
     / \   /
    2   5 3

postorder:   2 5 6   3 1   4
             left    right root
```

**Me:** The output is 2 5 6 3 1 4. The 4 is last. And the last value of each block is the root of that block: 6 for the left one, 1 for the right one.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10⁵, time limit 1 s | O(n²) can mean 5·10⁹ steps. O(n) or O(n log n) is needed. |
| Labels are 1, …, n | An array of size n + 1 stores the place of each label. No hash map is needed, and no label is 0. |
| The two lines belong to a binary tree | Every root is found, and no check is needed. |
| Memory limit 512 MB | A few arrays with 10⁵ numbers are no problem. Copies on every level of a chain are. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the list counts | I do not have to create node objects. |
| There is no promise about the shape | The program must handle 10⁵ levels. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A space at the end of the output line is accepted | The official output files have one too. |
| I read numbers and do not rely on line breaks | It costs nothing, and the program works for any layout of the input. |

### Edge cases I will keep in mind

- One node.
- A chain to the left: `1 2 3 4` and `4 3 2 1`.
- A chain to the right: `1 2 3 4` and `1 2 3 4`.
- A chain that turns: `1 2 3 4` and `2 4 3 1`.
- A chain with 10⁵ nodes.

The three small chains have the same postorder, `4 3 2 1`. In a chain, every parent comes after its only child, on whichever side the child is. So chains test the speed and the depth, but they are weak tests for the order.

## 4. Think out loud: from first idea to best solution

> "I start with the drawing as code: cut the lists, solve both sides, join the answers. The copies go away with index ranges. The search goes away with an array of places. Then the time is fine, but the recursion is as deep as the tree. So the last step is about replacing the call stack."

n is the number of nodes, and h is the height: the number of nodes on the longest path from the root down. The first three approaches use the same splitting idea as [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]. That page derives every border slowly. Here I spend the time on the output and on the depth.

### Approach 1: Cut the lists and join the answers (too slow)

#### What I say out loud

> "A method gets the two lists of a tree and returns its postorder. The first preorder value is the root. I search for it in inorder and cut both lists there. The method gives me the postorder of both sides. I put left, right and the root behind each other."

#### Intuition

The definition of postorder is a building plan: *answer of the left side + answer of the right side + root.* So the answer for a tree needs only the answers for its two sides. The method calls itself for them. This is [[a1-recursion|recursion]].

Each call promises: *I return the postorder of the tree with these two lists.* The inner calls work on shorter lists, so their promises can be used.

#### Algorithm

1. If the lists are empty, return an empty array.
2. Take the root from the front of preorder. Count the inorder values before it: `leftSize`.
3. Left side: the `leftSize` values after the root in preorder, and the first `leftSize` values of inorder.
4. Right side: what remains of both lists.
5. Copy the left answer, the right answer and the root into one array.

#### Why it is correct

Inorder writes the left side before the root and the right side after it. The labels are different, so the cut is unique. Preorder writes the left side as one block after the root, and this block has `leftSize` values. So both sides get their own two lists. The joined array is the definition of postorder.

#### Dry run

`4 6 2 5 1 3` and `2 6 5 4 3 1`. The rows are in the order in which the calls finish. Calls with empty lists are left out.

| Preorder of the part | Left answer | Right answer | Root | Returns |
|---|---|---|---|---|
| `[2]` | `[]` | `[]` | 2 | `[2]` |
| `[5]` | `[]` | `[]` | 5 | `[5]` |
| `[6, 2, 5]` | `[2]` | `[5]` | 6 | `[2, 5, 6]` |
| `[3]` | `[]` | `[]` | 3 | `[3]` |
| `[1, 3]` | `[3]` | `[]` | 1 | `[3, 1]` |
| `[4, 6, 2, 5, 1, 3]` | `[2, 5, 6]` | `[3, 1]` | 4 | `[2, 5, 6, 3, 1, 4]` |

#### Java code

```java title="Approach 1: cut the lists and join the answers (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = readInts(in, 1)[0];
        int[] preorder = readInts(in, n);
        int[] inorder = readInts(in, n);
        print(joinedPostorder(preorder, inorder));
    }

    /** The postorder of the tree with these two traversals, as a new array. */
    private static int[] joinedPostorder(int[] preorder, int[] inorder) {
        int size = preorder.length;
        int[] result = new int[size];
        if (size == 0) {
            return result;
        }
        int root = preorder[0];
        int leftSize = 0;
        while (inorder[leftSize] != root) {
            leftSize++;
        }
        int[] left = joinedPostorder(
                Arrays.copyOfRange(preorder, 1, 1 + leftSize),
                Arrays.copyOfRange(inorder, 0, leftSize));
        int[] right = joinedPostorder(
                Arrays.copyOfRange(preorder, 1 + leftSize, size),
                Arrays.copyOfRange(inorder, leftSize + 1, size));
        System.arraycopy(left, 0, result, 0, left.length);
        System.arraycopy(right, 0, result, left.length, right.length);
        result[size - 1] = root;                             // the root comes last
        return result;
    }

    /** Reads the next n numbers, wherever the line breaks are. */
    private static int[] readInts(BufferedReader in, int n) throws IOException {
        int[] values = new int[n];
        StringTokenizer line = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!line.hasMoreTokens()) {
                line = new StringTokenizer(in.readLine());
            }
            values[i] = Integer.parseInt(line.nextToken());
        }
        return values;
    }

    private static void print(int[] values) {
        StringBuilder out = new StringBuilder();
        for (int value : values) {
            out.append(value).append(' ');
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n · h)**, which is O(n²) for a chain. A part of k nodes costs about k steps for the search and the copies. In a chain, the parts have n, n - 1, n - 2, … nodes. For n = 10⁵ the cut lists alone hold almost 10¹⁰ numbers.

#### Space complexity

**O(n²) in the worst case**: in a chain, all calls are open at once, and each one holds its lists. With 10⁵ nodes that is about 40 GB. My runs with a 4 GB heap ended with an `OutOfMemoryError`, for chains to the left, to the right and in a zigzag.

#### The bridge to the next approach

> "All these lists are blocks of the two input arrays. I can describe a block by its start and its length. And the answers? I join them only to print them in the end. If each call writes its own root at the right moment, there is nothing to join."

### Approach 2: Index ranges, and write the root last (too slow)

#### What I say out loud

> "The helper gets three numbers: the start of the part in preorder, its start in inorder, and its size. It finds the root, handles the left part, then the right part, and appends the root to the output. No array is copied."

#### Intuition

The new promise is about the output: *when the call returns, the postorder of my part has been appended.* Left call, right call, own label: this is the definition again, now in time instead of in space.

The borders come from one drawing. `mid` is the root's index in inorder:

```text
inorder     [ left side ] root [ right side ]
            ^ inLo        ^ mid  ^ mid + 1

preorder    root [ left side ] [ right side ]
            ^ preLo            ^ preLo + 1 + leftSize
                 ^ preLo + 1

leftSize = mid - inLo          size of the right side = size - 1 - leftSize
```

No node object is ever created. The tree exists only as the pattern of the calls.

#### Algorithm

1. If `size` is 0, return.
2. The root is `preorder[preLo]`. Search for it in inorder, from `inLo` on.
3. Call the helper for `(preLo + 1, inLo, leftSize)`.
4. Call it for `(preLo + 1 + leftSize, mid + 1, size - 1 - leftSize)`.
5. Append the root.

#### Why it is correct

The numbers describe the same parts as in Approach 1. After step 3 the output ends with the postorder of the left side, after step 4 with left and right. Step 5 adds the root.

#### Dry run

| Event | preLo | inLo | size | Root | Looked at | Output afterwards |
|---|---|---|---|---|---|---|
| enter | 0 | 0 | 6 | 4 | 4 | |
| enter the left side of 4 | 1 | 0 | 3 | 6 | 2 | |
| enter the left side of 6 | 2 | 0 | 1 | 2 | 1 | |
| both sides empty: write 2 | | | | | | 2 |
| enter the right side of 6 | 3 | 2 | 1 | 5 | 1 | 2 |
| both sides empty: write 5 | | | | | | 2 5 |
| both sides done: write 6 | | | | | | 2 5 6 |
| enter the right side of 4 | 4 | 4 | 2 | 1 | 2 | 2 5 6 |
| enter the left side of 1 | 5 | 4 | 1 | 3 | 1 | 2 5 6 |
| both sides empty: write 3 | | | | | | 2 5 6 3 |
| right side of 1 empty: write 1 | | | | | | 2 5 6 3 1 |
| both sides done: write 4 | | | | | | 2 5 6 3 1 4 |

The searches looked at 4 + 2 + 1 + 1 + 2 + 1 = 11 labels.

#### Java code

```java title="Approach 2: index ranges, and write the root last (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] preorder;
    static int[] inorder;
    static StringBuilder out = new StringBuilder();

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = readInts(in, 1)[0];
        preorder = readInts(in, n);
        inorder = readInts(in, n);
        out.setLength(0);
        searchAndWrite(0, 0, n);
        System.out.println(out);
    }

    /** Writes the postorder of the part with size nodes, from preLo in preorder and inLo in inorder. */
    private static void searchAndWrite(int preLo, int inLo, int size) {
        if (size == 0) {
            return;
        }
        int root = preorder[preLo];
        int mid = inLo;
        while (inorder[mid] != root) {
            mid++;
        }
        int leftSize = mid - inLo;
        searchAndWrite(preLo + 1, inLo, leftSize);
        searchAndWrite(preLo + 1 + leftSize, mid + 1, size - 1 - leftSize);
        out.append(root).append(' ');                        // both sides are written: now the root
    }

    /** Reads the next n numbers, wherever the line breaks are. */
    private static int[] readInts(BufferedReader in, int n) throws IOException {
        int[] values = new int[n];
        StringTokenizer line = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!line.hasMoreTokens()) {
                line = new StringTokenizer(in.readLine());
            }
            values[i] = Integer.parseInt(line.nextToken());
        }
        return values;
    }
}
```

#### Time complexity

**O(n · h)**, so O(n²) in the worst case, now because of the search alone. In a chain to the left, the root is the last label of every part. I counted the looked-at labels for n = 10⁵:

| Tree | Looked at |
|---|---|
| Chain to the left | 5,000,050,000 |
| Chain to the right | 100,000 |
| All levels full | 853,916 |

With the rough guide of 10⁸ simple steps per second, the first line means about 50 seconds. The limit is one.

#### Space complexity

**O(h) auxiliary space** for the open calls, and O(n) for the output text.

#### The bridge to the next approach

> "The same question again and again: where does label x stand in the inorder line? The line never changes. And the labels are 1 to n, so I can store all answers in an array before I start. Then each question is one array access."

### Approach 3: Look the places up (too deep for long chains)

#### What I say out loud

> "I fill `position[label]` once. The rest stays the same. Now each part costs constant work, so the time is linear. But I'm not finished: with a chain, this method calls itself 10⁵ times before the first call returns."

#### Intuition

`position` is the inorder line read the other way round. The line answers "which label stands at index i?". The array answers "at which index does label x stand?".

```text
index              0  1  2  3  4  5
inorder            2  6  5  4  3  1

label              1  2  3  4  5  6
position[label]    5  0  4  3  2  1
```

#### Algorithm

1. For each index i, set `position[inorder[i]] = i`.
2. Do the same as in Approach 2, with `mid = position[root]`.

#### Why it is correct

Each label appears once in inorder, so `position` gives the same `mid` as the search. All parts and the order of the output are unchanged.

#### Dry run

| Event | preLo | inLo | size | Root | position | leftSize | Output afterwards |
|---|---|---|---|---|---|---|---|
| enter | 0 | 0 | 6 | 4 | 3 | 3 - 0 = 3 | |
| enter | 1 | 0 | 3 | 6 | 1 | 1 - 0 = 1 | |
| enter, then write 2 | 2 | 0 | 1 | 2 | 0 | 0 - 0 = 0 | 2 |
| enter, then write 5 | 3 | 2 | 1 | 5 | 2 | 2 - 2 = 0 | 2 5 |
| back in the call for 6: write 6 | | | | | | | 2 5 6 |
| enter | 4 | 4 | 2 | 1 | 5 | 5 - 4 = 1 | 2 5 6 |
| enter, then write 3 | 5 | 4 | 1 | 3 | 4 | 4 - 4 = 0 | 2 5 6 3 |
| back in the call for 1: write 1 | | | | | | | 2 5 6 3 1 |
| back in the call for 4: write 4 | | | | | | | 2 5 6 3 1 4 |

#### Java code

```java title="Approach 3: look the places up (only for small heights)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] preorder;
    static int[] position;                                   // position[label]: its index in inorder
    static StringBuilder out = new StringBuilder();

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = readInts(in, 1)[0];
        preorder = readInts(in, n);
        int[] inorder = readInts(in, n);
        position = new int[n + 1];
        for (int i = 0; i < n; i++) {
            position[inorder[i]] = i;
        }
        out.setLength(0);
        lookUpAndWrite(0, 0, n);
        System.out.println(out);
    }

    /** Writes the postorder of the part with size nodes, from preLo in preorder and inLo in inorder. */
    private static void lookUpAndWrite(int preLo, int inLo, int size) {
        if (size == 0) {
            return;
        }
        int root = preorder[preLo];
        int leftSize = position[root] - inLo;
        lookUpAndWrite(preLo + 1, inLo, leftSize);
        lookUpAndWrite(preLo + 1 + leftSize, position[root] + 1, size - 1 - leftSize);
        out.append(root).append(' ');
    }

    /** Reads the next n numbers, wherever the line breaks are. */
    private static int[] readInts(BufferedReader in, int n) throws IOException {
        int[] values = new int[n];
        StringTokenizer line = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!line.hasMoreTokens()) {
                line = new StringTokenizer(in.readLine());
            }
            values[i] = Integer.parseInt(line.nextToken());
        }
        return values;
    }
}
```

#### Time complexity

**O(n)** in the worst case: n steps for the array, and 2n + 1 calls with constant work.

#### Space complexity

**O(n)** for `position`, plus O(h) for the call stack. The second part is the problem. In a chain, h = n: every call waits for the one below it.

I ran chains in a fresh JVM 17 with the default stack, which is 2 MB on my machine:

| Nodes in the chain | To the left | To the right | Zigzag |
|---|---|---|---|
| 10,000 | finished | finished | finished |
| 20,000 | `StackOverflowError` | `StackOverflowError` | `StackOverflowError` |
| 100,000 | `StackOverflowError` | `StackOverflowError` | `StackOverflowError` |

The exact limit depends on the JVM, its settings and even on how far the code has been compiled at that moment. So a program that needs 10⁵ nested calls is a gamble. For balanced trees the version is fine: 10⁵ nodes with full levels have 17 levels.

#### The bridge to the next approach

> "The time is right, only the call stack is too small. A stack of my own lives on the heap, where 10⁵ entries are no problem. But what do I put on it? In the recursion, a root has to wait until both sides are done, so I would have to come back to it. Unless I can write it at once. And I can! The root of a part is always the last label of the part's output. If I fill the output from the back, the root comes first."

### Approach 4: Fill the output from the back with a stack of parts (recommended)

#### What I say out loud

> "I keep an array for the answer and fill it from the last place to the first. A stack holds the parts that are still to do. I take a part, write its root into the last free place, and push its left part and then its right part. The right part is on top, so it's next. That's right, because the right side stands directly before the root."

#### Intuition

Postorder is *left, right, root*. Read from the back it is *root, right, left*. In this direction a part starts with its root, and the root is known at once: it is the first preorder label of the part.

So no part ever has to wait for its children. When a part is taken from the stack, its root is written, and the part is replaced by its two sides. This is the step that recursion could not do in the forward direction.

```text
place in the output     0     1     2     3     4     5

part with root 4     [  left: 3 nodes ][ right: 2 ]   4
part with root 1                       [  3 ]   1
part with root 6     [  2 ][  5 ]   6

written from right to left:   4, 1, 3, 6, 5, 2
```

Notice that the order of writing starts with a root each time, and that every root stands at the right end of its block.

A **stack** is a list where the last pushed entry is taken first. That fits here: after a part, its right side has to be finished completely, including everything below it, before the left side starts.

#### Algorithm

1. Read the input and fill `position`.
2. Push the part `(0, 0, n)`. All n places of the output are free.
3. Pop a part. Its root is `preorder[preLo]`. Write it into the last free place.
4. Compute `leftSize = position[root] - inLo` and `rightSize = size - 1 - leftSize`.
5. If the left side is not empty, push `(preLo + 1, inLo, leftSize)`.
6. If the right side is not empty, push `(preLo + 1 + leftSize, position[root] + 1, rightSize)`.
7. Repeat from step 3 until the stack is empty. Print the array.

#### Why it is correct

**Invariant:** the free places at the front of the output are exactly as many as the nodes in all parts on the stack. If you handle the parts from the top to the bottom, each one fills the places at the end of the free area with its own postorder.

- **At the start** there is one part with n nodes and n free places.
- **One round:** the top part must end up in the last `size` free places. Its last label is its root, so writing the root into the last free place is right. Before it come the right side and, before that, the left side. The right side is on top of the stack, so it gets the places directly before the root. The left side gets the ones before those.
- **At the end** no part is left, so no place is free.

Every round writes one label, so the loop has exactly n rounds.

**The 20-second version to say to the interviewer:**

> "Every part of the tree is a block in the output, and its root is the last label of the block. So I fill the output from the back: write the root, then do the right part, then the left part. A stack holds the parts, with the right one on top. An array gives me each label's place in inorder, so the split is constant work. n rounds, and no recursion."

#### Dry run

`4 6 2 5 1 3` and `2 6 5 4 3 1`. A part is written as (preLo, inLo, size). The top of the stack is on the right. A dot is a free place.

| Popped | Root | leftSize | rightSize | Output | Stack after pushing |
|---|---|---|---|---|---|
| (0, 0, 6) | 4 | 3 | 2 | `. . . . . 4` | (1, 0, 3) (4, 4, 2) |
| (4, 4, 2) | 1 | 1 | 0 | `. . . . 1 4` | (1, 0, 3) (5, 4, 1) |
| (5, 4, 1) | 3 | 0 | 0 | `. . . 3 1 4` | (1, 0, 3) |
| (1, 0, 3) | 6 | 1 | 1 | `. . 6 3 1 4` | (2, 0, 1) (3, 2, 1) |
| (3, 2, 1) | 5 | 0 | 0 | `. 5 6 3 1 4` | (2, 0, 1) |
| (2, 0, 1) | 2 | 0 | 0 | `2 5 6 3 1 4` | empty |

Check the invariant in the second row: four places are free, and the parts on the stack have 3 + 1 = 4 nodes.

The left part (1, 0, 3) waits at the bottom while the whole right side is done.

#### Java code

```java title="Approach 4: fill the output from the back with a stack of parts (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = readInts(in, 1)[0];
        int[] preorder = readInts(in, n);
        int[] inorder = readInts(in, n);
        int[] position = new int[n + 1];                     // position[label]: its index in inorder
        for (int i = 0; i < n; i++) {
            position[inorder[i]] = i;
        }

        int[] postorder = new int[n];
        int filledFrom = n;                                  // postorder is filled from here to the end
        Deque<int[]> parts = new ArrayDeque<>();             // {preLo, inLo, size}, never empty parts
        parts.push(new int[] {0, 0, n});
        while (!parts.isEmpty()) {
            int[] part = parts.pop();
            int preLo = part[0];
            int inLo = part[1];
            int size = part[2];
            int root = preorder[preLo];
            filledFrom--;
            postorder[filledFrom] = root;                    // the last free place
            int leftSize = position[root] - inLo;
            int rightSize = size - 1 - leftSize;
            if (leftSize > 0) {
                parts.push(new int[] {preLo + 1, inLo, leftSize});
            }
            if (rightSize > 0) {                             // pushed last, so it is popped first
                parts.push(new int[] {preLo + 1 + leftSize, position[root] + 1, rightSize});
            }
        }
        print(postorder);
    }

    /** Reads the next n numbers, wherever the line breaks are. */
    private static int[] readInts(BufferedReader in, int n) throws IOException {
        int[] values = new int[n];
        StringTokenizer line = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!line.hasMoreTokens()) {
                line = new StringTokenizer(in.readLine());
            }
            values[i] = Integer.parseInt(line.nextToken());
        }
        return values;
    }

    private static void print(int[] values) {
        StringBuilder out = new StringBuilder();
        for (int value : values) {
            out.append(value).append(' ');
        }
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n)** in the worst case. There are n rounds, one per label, for every shape. Each does one array access, a few additions and at most two pushes. Reading and printing 3 · 10⁵ numbers in total is linear too.

The input and output code matters here. `Scanner` checks each number with text patterns, which is much more work than cutting a line into tokens. And one `StringBuilder` with a single print avoids 10⁵ separate writes.

#### Space complexity

**O(n)** for the arrays and the stack. The stack holds at most one waiting left part for each level. In a chain it never holds more than one part. The largest stack I found is for a chain to the right where every node also has a left child: 50,000 parts for n = 10⁵. These entries are on the heap, so there is no `StackOverflowError`. Chains of 10⁵ nodes to the left, to the right and in a zigzag all finished with the default settings.

#### The bridge to the next approach

> "This is linear and safe. Is there anything left to save? I still need the position array and the numbers of each part, because I split before I know the sides. In the forward direction, I could walk along the tree instead: go down with preorder, and let inorder tell me when a left side is finished. Then I need no positions at all."

### Approach 5: One walk with two stacks

#### What I say out loud

> "I walk through the tree in my head. One stack holds the path: all nodes that aren't written yet. A second stack holds those of them whose left side isn't finished. The next inorder label is always the next node whose left side gets finished. So comparing it with the top of the second stack tells me what to do."

#### Intuition

Think of standing at the last node of the path. There are three possible situations. Let `next` be the next inorder label, and let `w` be the top of the second stack: the lowest node on the path whose left side is still being worked on.

```mermaid title="What one round does"
flowchart TD
    A{"next inorder label = w ?"} -->|"no"| B["a child is missing here: take the next preorder label and go down"]
    A -->|"yes"| C{"is w the last node of the path?"}
    C -->|"yes"| D["the left side of w is finished: remove w from waiting, move on in inorder"]
    C -->|"no"| E["the last node has both sides: write it, remove it from the path"]
```

Why does this comparison work? Inorder writes the whole left side of w and then w. As long as the next inorder label is not w, some node of this left side is still missing. When it is w, nothing is missing any more. Then all nodes below w on the path are complete.

At the end no node waits any more. A 0 at the end of inorder and a 0 at the bottom of the second stack make this case work without extra code, because no label is 0.

#### Algorithm

1. Put 0 behind the inorder line and at the bottom of `waiting`.
2. Compare the next inorder label with the top of `waiting`.
3. If they differ, put the next preorder label on both stacks.
4. If they are equal and this label is also the top of `open`, its left side is finished. Remove it from `waiting` and move on in inorder.
5. Otherwise, the top of `open` is finished. Write it and remove it.
6. Repeat until `open` is empty.

#### Why it is correct

**Invariant:** `open` is the path from the root to the current node. `waiting` contains the nodes of this path whose left side is not finished. The inorder labels before `next` are exactly the nodes that were removed from `waiting`.

- **Different:** a node is still missing before w in inorder. It belongs below the last node of the path. If the last node waits for its left side, the new node is its left child. If not, it is its right child. The next unused preorder label is this node, because preorder writes nodes in the order in which a walk enters them.
- **Equal, and w is the last node:** its left side is complete.
- **Equal, and w is higher up:** nothing is missing below w. The last node is not waiting, so its left side is done, and its right side is done too. Both sides are written, so writing it now is postorder.

Each label is put on the stacks once, leaves `waiting` once and leaves `open` once.

#### Dry run

`4 6 2 5 1 3` and `2 6 5 4 3 1`. The tops are on the right.

| next | Top of waiting | What happens | open | waiting | Output |
|---|---|---|---|---|---|
| 2 | 0 | go down: 4 | 4 | 0 4 | |
| 2 | 4 | go down: 6 | 4 6 | 0 4 6 | |
| 2 | 6 | go down: 2 | 4 6 2 | 0 4 6 2 | |
| 2 | 2 | left side of 2 finished | 4 6 2 | 0 4 6 | |
| 6 | 6 | 2 is complete: write 2 | 4 6 | 0 4 6 | 2 |
| 6 | 6 | left side of 6 finished | 4 6 | 0 4 | 2 |
| 5 | 4 | go down: 5 | 4 6 5 | 0 4 5 | 2 |
| 5 | 5 | left side of 5 finished | 4 6 5 | 0 4 | 2 |
| 4 | 4 | write 5 | 4 6 | 0 4 | 2 5 |
| 4 | 4 | write 6 | 4 | 0 4 | 2 5 6 |
| 4 | 4 | left side of 4 finished | 4 | 0 | 2 5 6 |
| 3 | 0 | go down: 1 | 4 1 | 0 1 | 2 5 6 |
| 3 | 1 | go down: 3 | 4 1 3 | 0 1 3 | 2 5 6 |
| 3 | 3 | left side of 3 finished | 4 1 3 | 0 1 | 2 5 6 |
| 1 | 1 | write 3 | 4 1 | 0 1 | 2 5 6 3 |
| 1 | 1 | left side of 1 finished | 4 1 | 0 | 2 5 6 3 |
| 0 | 0 | write 1 | 4 | 0 | 2 5 6 3 1 |
| 0 | 0 | write 4 | | 0 | 2 5 6 3 1 4 |

18 rounds for 6 nodes: three for each. Look at the rows with 4 and 4. The numbers are the same in all three, but the last node of the path decides: 5 and 6 are written, and then the left side of 4 is finished.

#### Java code

```java title="Approach 5: one walk with two stacks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = readInts(in, 1)[0];
        int[] preorder = readInts(in, n);
        int[] inorder = Arrays.copyOf(readInts(in, n), n + 1);   // inorder[n] = 0 marks the end

        int[] open = new int[n];                             // the nodes that are not written yet
        int openCount = 0;
        int[] waiting = new int[n + 1];                      // those whose left side is not finished
        int waitingTop = 0;                                  // waiting[0] = 0 belongs to the end mark
        int nextPre = 0;
        int nextIn = 0;
        StringBuilder out = new StringBuilder();
        do {
            if (inorder[nextIn] != waiting[waitingTop]) {    // a child is still missing: go down
                int node = preorder[nextPre];
                nextPre++;
                open[openCount] = node;
                openCount++;
                waitingTop++;
                waiting[waitingTop] = node;
            } else if (open[openCount - 1] == waiting[waitingTop]) {
                waitingTop--;                                // the left side of this node is finished
                nextIn++;
            } else {
                openCount--;                                 // both sides are finished: write it
                out.append(open[openCount]).append(' ');
            }
        } while (openCount > 0);
        System.out.println(out);
    }

    /** Reads the next n numbers, wherever the line breaks are. */
    private static int[] readInts(BufferedReader in, int n) throws IOException {
        int[] values = new int[n];
        StringTokenizer line = new StringTokenizer("");
        for (int i = 0; i < n; i++) {
            while (!line.hasMoreTokens()) {
                line = new StringTokenizer(in.readLine());
            }
            values[i] = Integer.parseInt(line.nextToken());
        }
        return values;
    }
}
```

#### Time complexity

**O(n)** in the worst case: exactly 3n rounds with constant work. That is not faster than Approach 4 in the O-notation, and I make no claim about seconds.

#### Space complexity

**O(h)** for the two stacks. The code allocates arrays of size n for them, which is the simple choice when h can be n. Besides the stacks there is no array of positions. The output is written in its final order, so it could even be printed while the walk is running.

## 5. Comparison table

n = number of nodes, h = height of the tree, between about log₂ n and n. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Cut the lists and join the answers (too slow) | O(n · h) | O(n²) | O(n²) for a chain |
| 2. Index ranges, and write the root last (too slow) | O(n · h) | O(n²) for a chain to the left | O(h) call stack |
| 3. Look the places up (too deep for long chains) | O(n) | O(n) | O(n), and O(h) call stack |
| 4. Fill the output from the back with a stack of parts | O(n) | O(n) | O(n) on the heap |
| 5. One walk with two stacks | O(n) | O(n) | O(h) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Cut the lists and join the answers | The definition as code | Too slow and too much memory for chains | To explain the split; as a brute force for tests |
| 2. Index ranges, and write the root last | No copies, no node objects | The search is quadratic for chains to the left | As a step on the way |
| 3. Look the places up | Short and linear | 10⁵ nested calls for a chain | If the height is known to be small |
| 4. Fill the output from the back with a stack of parts | Safe for every shape; each step can be checked with one drawing | Needs the whole answer before printing | The answer |
| 5. One walk with two stacks | No position array; writes the output in order | The reasoning is harder to explain and easier to get wrong | If the output must be written while reading, or memory is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is linear, it has no recursion, and its idea fits into one sentence: the root is the last label of its block, so fill from the back.

**Is it optimal?** Yes, in time. The output has n labels, so at least n steps are needed. Approach 5 saves the position array, but both lines have 10⁵ numbers, and 512 MB are allowed. The saving does not matter here.

**When Approach 3 is enough:** for trees that are known to be balanced. Say this only together with the depth problem.

**When to stop:** after Approach 4 has passed the example and a chain. If there is time left, describe Approach 5 as the version without positions. Do not switch to it in the middle of coding.

## 7. Interview script: code it and test it

### What I say while coding

> "First the input: n, then two lines with n numbers. I read with a `BufferedReader` and cut the lines into tokens, because `Scanner` is slow for 200,000 numbers."

> "`position` has n + 1 places, because the labels start at 1."

> "The stack holds arrays of three numbers: start in preorder, start in inorder, size. I only push parts that aren't empty. So every popped part has a root."

> "I write the root into the last free place. Then I push left, then right. This order is important: the last pushed part is popped first, and the right side belongs directly before the root."

> "At the end I put everything into one `StringBuilder` and print once."

### Testing out loud

**Normal case, the official example:** `5 3 2 1 4` and `3 5 1 2 4`.

| Popped | Root | leftSize | rightSize | Output | Stack after pushing |
|---|---|---|---|---|---|
| (0, 0, 5) | 5 | 1 | 3 | `. . . . 5` | (1, 0, 1) (2, 2, 3) |
| (2, 2, 3) | 2 | 1 | 1 | `. . . 2 5` | (1, 0, 1) (3, 2, 1) (4, 4, 1) |
| (4, 4, 1) | 4 | 0 | 0 | `. . 4 2 5` | (1, 0, 1) (3, 2, 1) |
| (3, 2, 1) | 1 | 0 | 0 | `. 1 4 2 5` | (1, 0, 1) |
| (1, 0, 1) | 3 | 0 | 0 | `3 1 4 2 5` | empty |

It prints 3 1 4 2 5. Correct.

**One node:** the part (0, 0, 1) has root 1 and two empty sides. Nothing is pushed. It prints 1. Correct.

**A chain to the left:** `1 2 3 4` and `4 3 2 1`. The parts are (0, 0, 4), (1, 0, 3), (2, 0, 2), (3, 0, 1). Only `preLo` moves. The roots 1, 2, 3, 4 fill the output from the back: 4 3 2 1. Correct.

**A chain to the right:** `1 2 3 4` and `1 2 3 4`. The parts are (0, 0, 4), (1, 1, 3), (2, 2, 2), (3, 3, 1). Both starts move. The output is 4 3 2 1. Correct.

**A chain that turns:** `1 2 3 4` and `2 4 3 1`. The parts are (0, 0, 4), (1, 0, 3), (2, 1, 2), (3, 1, 1). 2 is a left child, 3 a right child, 4 a left child. The output is 4 3 2 1. Correct.

**A chain with 10⁵ nodes:** the stack never holds more than one part, and there are 10⁵ rounds. The program finished for chains in all directions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Labels 1 to n, only the list counts, no promise about the shape |
| Example by hand | 4 min | Six nodes, the split, the output as blocks |
| Recursive version in words | 5 min | Three numbers per part, the position array, O(n) |
| The depth problem | 4 min | A chain of 10⁵, and the idea to fill from the back |
| Code | 9 min | Input, positions, loop, output |
| Trace | 5 min | The official example and one chain |
| Challenges and follow-ups | the rest, about 15 min | Stack size, order of the pushes, streaming |

**Where the time should go:** into the step from recursion to the loop. The interviewer wants to hear why you do not trust the call stack, and why filling from the back makes the waiting unnecessary.

**If you get stuck:**

1. Write the recursive version first. It is short, and it is right for all trees that are not too deep. Then you have something to change.
2. If you cannot replace the recursion, write down what a call remembers: its three numbers, and that the root is still to be written. Ask whether the root really has to wait.
3. If the output is mixed up, print the order of the popped parts for the six-node tree. It has to be root, right, left.
4. If you mistrust the borders, put the numbers of one part under the two lines and count.

## 9. Interviewer challenges

### About correctness

#### What happens if you push the right part before the left part?

**What they are testing:** whether you can say what the stack order means, not only that it works.

**How to reason:** then the left part is popped first. Which order is written from the back? What is it when read from the front?

**What I say:** "From the back I would write root, left, right. That's preorder. So the output would be the preorder list backwards. For the official example that's 4 1 2 3 5 instead of 3 1 4 2 5."

**Nuance:** all chains still come out right with this mistake, because there one of the two parts is always empty. If your only large test is a chain, you do not see it. Test a tree where a node has two children.

#### Your loop writes the root before its children are done. Why is that allowed here?

**What they are testing:** whether you see the difference between visiting in an order and placing in an order.

**How to reason:** what does writing the root need? Only its label and its place.

**What I say:** "The task only asks where each label stands. The place of the root is the last one in its block, and I know that without looking at the children. If the task needed a result from the children, for example the height, I would have to come back to the node after them."

**Nuance:** this is also why the program cannot print anything before the end. The first label of the output is the last one that is found. Approach 5 does it in the forward direction.

### About complexity

#### Could you keep the recursion and give it a larger stack?

**What they are testing:** whether you know your platform, and whether you know the limits of a promise.

**How to reason:** Java lets you ask for a stack size when you create a thread. What does the documentation promise about it?

**What I say:** "Yes, with a `Thread` and the constructor that takes a stack size. That's common in contests. But the Java documentation calls the number a suggestion: a platform may ignore it. I prefer the loop, because it needs no such setting."

**Nuance:** I tried Approach 3 in a thread with a requested stack of 64 MB, and chains of 10⁵ nodes finished on my machine. That is an observation about one JVM, not a guarantee.

#### How large can your own stack get?

**What they are testing:** whether you can bound a data structure instead of saying "at most n".

**How to reason:** each round removes one part and adds at most two. Which parts have to wait for a long time?

**What I say:** "Only left parts wait, one per level at most. In a chain, no part ever waits. The worst case is a long path to the right where every node also has a left child. Then half of the nodes wait: 50,000 parts for 10⁵ nodes."

**Nuance:** the bound can be better if every part also carries its own place in the output. Then the order of the parts is free, and you can always handle the smaller side first while the larger one waits. The size of the handled part at least halves each time, so at most about log₂ n parts wait.

## 10. Follow-up questions the interviewer might ask

**"You get postorder and inorder, and you print preorder."**
Mirror the idea. The root is the last label of a part in postorder, and preorder starts with it. So fill the output from the front: write the root, push the right part, then the left part, so that the left one is popped first. O(n) time and space.

**"Check whether the two lines belong to a tree at all."**
Use one stack. Go through inorder. While the top of the stack is not the wanted label, push the next preorder label. If preorder is used up, the lines do not fit together. Otherwise pop the label. O(n) time and space.

**"Print the height of the tree as well."**
Put a fourth number into each part: its level. The root has level 1, and both sides get one more. The answer is the largest level that you pop. O(n) time and space.

**"The labels are arbitrary numbers up to 10⁹."**
Then `position` cannot be an array indexed by label. Use a `HashMap`: O(n) expected time. Or use Approach 5, which only compares labels. It then needs a different end mark if 0 can be a label.

**"There are many queries: where does label x stand in the postorder?"**
Fill the answer once and store the place of each label in a second array. Preparing costs O(n), and each query costs O(1).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the time.** Approach 3 is linear, and still fails for a chain of 10⁵ nodes because of its depth.
- **Assuming that a tree has about log₂ n levels.** Only balanced trees do. This statement does not promise one.
- **Testing the order with chains.** All chains with the preorder 1, 2, 3, 4 have the postorder 4, 3, 2, 1. They cannot show a mistake in the order of the two sides.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Pushing the right part first
> The official example gives `4 1 2 3 5`, the preorder backwards. The six-node tree gives `3 1 5 2 6 4`. Every chain is still right.

> [!MISTAKE] Pushing empty parts
> An empty part has no root, but the loop writes a label for it anyway. Even for one node, the program ends with an `ArrayIndexOutOfBoundsException`. In the recursive versions, the check for size 0 at the start of the method takes care of this.

- **Filling the array from the front:** the official example gives `5 2 4 1 3`. That is the right answer backwards.
- **Appending the root before the two calls** (Approach 3): the program prints the preorder line again, `5 3 2 1 4`.
- **`leftSize = position[root]` without subtracting `inLo`:** the official example ends with an `ArrayIndexOutOfBoundsException`. A chain to the left hides the mistake, because there every part starts at 0 in inorder.
- **A position array of size n:** label n has no place in it. Every input fails with an `ArrayIndexOutOfBoundsException`.
- **Forgetting the end mark in Approach 5:** when inorder is used up, the program reads behind the array.

## 12. Pattern recognition

**The pattern:** split a range by its root, and replace deep recursion by your own stack of ranges. If the result for a range has a fixed place, write it at once.

**Signals in the problem statement:**

- Two orders of the same labels, where one names the root and the other separates left from right.
- Labels 1 to n: an array can answer "where is it?".
- n up to 10⁵ and no word about the shape: think of a chain before you write a recursive method.

**Related problems in this list:**

- [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]: the same split, with node objects as the result.
- [[nc-binary-tree-postorder-traversal|Binary Tree Postorder Traversal]]: writing root, right, left and reversing it, for a tree that exists.
- [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]]: how one list can be enough.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: another recursion that can be turned into a stack of open tasks.

**Takeaway:** ask where the result of a part ends up. If the place is known early, nothing has to wait, and the recursion becomes a loop.

## 13. 60-second revision card

**Key insight:** every part of the tree is a block in the postorder, and the root is its last label. Filled from the back, the order is root, right, left.

**Invariant:** the parts on the stack have as many nodes as there are free places, and the top part belongs at the end of the free places.

**Complexity:** O(n) time and O(n) memory, with no recursion.

**Code skeleton:**

```java title="Postorder from preorder and inorder"
import java.util.ArrayDeque;
import java.util.Deque;
import java.io.*;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] pre = new int[n], position = new int[n + 1], post = new int[n];
        for (int i = 0; i < n; i++) { in.nextToken(); pre[i] = (int) in.nval; }
        for (int i = 0; i < n; i++) { in.nextToken(); position[(int) in.nval] = i; }
        Deque<int[]> parts = new ArrayDeque<>();
        parts.push(new int[] {0, 0, n});
        for (int at = n - 1; at >= 0; at--) {
            int[] p = parts.pop();                           // preLo, inLo, size
            int root = pre[p[0]], left = position[root] - p[1], right = p[2] - 1 - left;
            post[at] = root;
            if (left > 0) parts.push(new int[] {p[0] + 1, p[1], left});
            if (right > 0) parts.push(new int[] {p[0] + 1 + left, position[root] + 1, right});
        }
        StringBuilder out = new StringBuilder();
        for (int v : post) out.append(v).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- Push left first, then right.
- Do not push empty parts.
- `leftSize = position[root] - inLo`.
- Recursion overflowed the default stack on my machine for a chain of 20,000 nodes. The limit here is 10⁵.

**What to say in one breath:** "The first preorder label of a part is its root, and its place in inorder gives the size of the left side. The root is the last label of its block in postorder. So I fill the answer from the back: take a part from the stack, write its root, push left, push right. Each label is written once, the time is linear, and a chain of 10⁵ nodes is no problem because there is no recursion."
