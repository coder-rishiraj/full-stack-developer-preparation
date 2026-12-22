---
problemId: nc-construct-tree-from-pre-inorder
title: Construct Tree from Pre/Inorder
source: neetcode
sourceUrl: https://leetcode.com/problems/construct-binary-tree-from-preorder-and-inorder-traversal/
difficulty: medium
patterns: [trees, recursion, divide-and-conquer, hashing]
relatedLessons: [a6-construction, a6-binary-trees, a6-dfs, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

A binary tree was written down twice, in two different orders. The tree itself is gone. You get the two lists and must build the tree again and return its root.

- **Preorder** writes a node first, then everything in its left subtree, then everything in its right subtree.
- **Inorder** writes everything in the left subtree first, then the node, then everything in the right subtree.

A **subtree** is a node together with everything below it.

The judge prints a tree level by level. `null` stands for a missing child.

**Example 1**

- Input: `preorder = [3, 9, 20, 15, 7]`, `inorder = [9, 3, 15, 20, 7]`
- Output: `[3, 9, 20, null, null, 15, 7]`
- Why: 3 is the root with the children 9 and 20, and 20 has the children 15 and 7. Writing this tree in the two orders gives exactly the two lists.

**Example 2**

- Input: `preorder = [-1]`, `inorder = [-1]`
- Output: `[-1]`
- Why: one value, one node.

**What the problem statement guarantees**

- The lists have the same length, between 1 and 3000.
- Every value is between -3000 and 3000, and no value appears twice.
- Both lists contain the same values.
- They really are the preorder and the inorder of one tree.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it on paper. Most of the work is index arithmetic, and a drawing catches the mistakes that your eyes miss in the code.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw a tree with six nodes. Write down its two lists, cover the tree, and find it again from the lists.
3. Write down which values belong to the left side of the root, and where they are in each list.
4. Write the code. Run it by hand on your six nodes, not only on Example 1.
5. Then ask: which question does my code ask again and again?

> [!HINT] Hint 1: a small nudge
> One of the two lists tells you the root at once. Look for this value in the other list. What do you know about the values before it, and about the values after it?

> [!HINT] Hint 2: the kind of tool you need
> The two sides are smaller problems of the same kind, so use recursion. Do not copy the lists. A method can work on a part of them if it knows where the part starts and how long it is.

> [!HINT] Hint 3: almost the whole plan
> Describe a subtree by three numbers: its start in preorder, its start in inorder, and its size. The first preorder value is the root. Its place in inorder, minus the start in inorder, is the size of the left side. That size gives you the three numbers for both children. A map from value to inorder index finds the place without searching.

**Check yourself before revealing the walkthrough**

- [ ] My code builds the six-node tree, not only Example 1
- [ ] It works when every node has only a left child, and when every node has only a right child
- [ ] I can explain the start of the right side in preorder without trying out `+1` and `-1`
- [ ] I can say which input makes my first version slow

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get the same tree written in two orders, and I return the tree. Are the values all different?

**Interviewer:** Yes.

**Me:** That matters. I want to find one list's value in the other one, and with two equal values I wouldn't know which one is meant. Can I rely on the lists being consistent?

**Interviewer:** They always come from a real tree. You don't have to check that.

**Me:** Would one of the lists be enough?

**Interviewer:** What do you think?

**Me:** No. Take the preorder 1, 2. The 2 can be a left child or a right child, and both trees give that list. So I need the second list to decide between left and right.

**Interviewer:** Good. Anything else?

**Me:** How many nodes can there be? And how deep can the tree get?

**Interviewer:** Up to 3000 nodes, and there's no promise about the shape.

**Me:** So it can be one long chain of 3000 nodes. I'll keep that in mind for recursion. Let me do a small tree by hand, with sides of different sizes.

> preorder: `5 2 8 4 9 7`
>
> inorder: `8 2 4 5 9 7`

**Me:** Preorder starts with the root, so the root is 5. In inorder, 8, 2, 4 stand before the 5: they are its left side. 9 and 7 stand after it: the right side. The left side has three values. In preorder it comes directly after the root, so it is 2, 8, 4, and the rest, 9, 7, is the right side.

```text
              left side   root   right side
inorder       8  2  4      5       9  7

              root   left side   right side
preorder       5      2  8  4      9  7
```

**Me:** Now each side is again a pair of lists. Left: preorder 2, 8, 4 and inorder 8, 2, 4. The root is 2, with 8 on its left and 4 on its right. Right: preorder 9, 7 and inorder 9, 7. The root is 9. Nothing stands before the 9 in inorder, so it has no left child, and 7 is its right child.

```text
        5
       / \
      2   9
     / \   \
    8   4   7
```

**Interviewer:** That's the tree. Go ahead.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 3000 values | O(n²) is a few million steps, so even slow versions finish. The question is how good my explanation and my bounds are. |
| Values are between -3000 and 3000 | A negative value cannot be an array index directly. A map, or an array with an offset of 3000, can store positions. |
| All values are different | Each value has one place in inorder. |
| The lists belong to one tree | A search for the root always succeeds. No error handling is needed. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The input does not have to be checked | I may use the found positions without testing them. |
| There is no promise about the shape | The recursion can be 3000 calls deep, and the slow cases really can occur. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two arrays should stay unchanged | The caller may still need them, and no approach has to write into them. |
| n is at least 1, but my code also handles an empty part | Missing children are empty parts, so the recursion needs this case anyway. |

### Edge cases I will keep in mind

- One node.
- Only left children: `preorder = [1, 2, 3]`, `inorder = [3, 2, 1]`.
- Only right children: `preorder = [1, 2, 3]`, `inorder = [1, 2, 3]`.
- A chain that turns: `preorder = [1, 2, 3]`, `inorder = [2, 3, 1]`.
- Sides of different sizes, as in my drawing.

## 4. Think out loud: from first idea to best solution

> "The first value of preorder is the root. Inorder splits around the root. That gives me the two sides, and I repeat. I can write that with copied arrays first. Then I replace the copies by numbers, and the search by a map. At the end there's a version that needs neither the map nor the search."

In the costs below, n is the number of nodes. h is the **height**: the number of nodes on the longest path from the root down. If all levels are full, h is about log₂ n. In a chain, h = n.

### Approach 1: Copy the four parts

#### What I say out loud

> "My method takes two lists and returns the tree for them. The first preorder value is the root. I search for it in inorder. The number of values before it is the size of the left side. I cut both lists into a left and a right part, and call the method for each side."

#### Intuition

This is the drawing from above as code. The method calls itself for smaller inputs, which is called **[[a1-recursion|recursion]]**.

What a call promises: *give me the two lists of a tree, and I return that tree.* The calls inside get shorter lists. So I may trust their promise, in the same way as the caller trusts mine. The shortest input, two empty lists, is answered directly with `null`.

The link between the two lists is **one number**: the size of the left side. Inorder shows it. Preorder needs it, because nothing in preorder marks the place where the left side ends.

#### Algorithm

1. If the lists are empty, return `null`.
2. Create the root from `preorder[0]`.
3. Count how many inorder values stand before the root. This is `leftSize`.
4. The left side is the next `leftSize` values of preorder and the first `leftSize` values of inorder.
5. The right side is the rest of both lists, without the root.
6. Build both sides with the same method.

#### Why it is correct

- **The root is right:** preorder writes the root first.
- **The sides are right:** inorder writes the whole left side before the root and the whole right side after it. As all values are different, the place of the root is unique.
- **The cut in preorder is right:** preorder writes the complete left side before the right side. So the left side is one block with `leftSize` values, directly after the root.
- **Each part is a valid input again:** the block of a subtree is the traversal of this subtree. So the promise covers it.

There was no choice at any step. That is why only one tree fits the two lists.

#### Dry run

`preorder = [5, 2, 8, 4, 9, 7]`, `inorder = [8, 2, 4, 5, 9, 7]`. Calls with empty lists are left out.

| Call: preorder | Call: inorder | Root | Values looked at | leftSize | Right size |
|---|---|---|---|---|---|
| `[5, 2, 8, 4, 9, 7]` | `[8, 2, 4, 5, 9, 7]` | 5 | 4 | 3 | 2 |
| `[2, 8, 4]` | `[8, 2, 4]` | 2 | 2 | 1 | 1 |
| `[8]` | `[8]` | 8 | 1 | 0 | 0 |
| `[4]` | `[4]` | 4 | 1 | 0 | 0 |
| `[9, 7]` | `[9, 7]` | 9 | 1 | 0 | 1 |
| `[7]` | `[7]` | 7 | 1 | 0 | 0 |

The roots appear in the order 5, 2, 8, 4, 9, 7. That is the preorder list. Approach 4 will use this.

The searches looked at 10 values. The cuts copied 16 numbers, for a tree with 6 nodes.

#### Java code

```java title="Approach 1: copy the four parts"
import java.util.Arrays;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public TreeNode buildTree(int[] preorder, int[] inorder) {
        int n = preorder.length;
        if (n == 0) {
            return null;                                     // no values: no subtree
        }
        TreeNode root = new TreeNode(preorder[0]);
        int leftSize = 0;
        while (inorder[leftSize] != root.val) {              // everything before the root is on its left
            leftSize++;
        }
        root.left = buildTree(
                Arrays.copyOfRange(preorder, 1, 1 + leftSize),
                Arrays.copyOfRange(inorder, 0, leftSize));
        root.right = buildTree(
                Arrays.copyOfRange(preorder, 1 + leftSize, n),
                Arrays.copyOfRange(inorder, leftSize + 1, n));
        return root;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** A call for a part of k values copies 2(k - 1) numbers, and searches up to k values. The question is how fast k shrinks.

- **Balanced tree:** the parts halve at every level. All parts of one level together have at most n values, and there are about log₂ n levels: O(n log n). In general it is O(n · h).
- **Chain:** each part is only one shorter than the part before: n + (n - 1) + … + 1 values.

I counted for n = 3000. A tree with full levels copies 57,834 numbers. A chain copies 8,997,000, in whichever direction it goes.

#### Space complexity

**O(n²) in the worst case.** In a chain, all calls are open at the same time, and each one holds its own copies. For n = 3000 that adds up to 9 million numbers, or 36 MB. For a balanced tree it is O(n).

The tree itself is the output, and I do not count it.

#### The bridge to the next approach

> "What do I copy? Every part is a block of neighbours in the original array. The values never change and never move. So I don't need a copy. A start and a length describe the block."

### Approach 2: Index ranges and a linear search

#### What I say out loud

> "I keep the two arrays as they are. The method gets three numbers: where the subtree starts in preorder, where it starts in inorder, and its size. The size is the same in both lists, so I need it only once."

#### Intuition

Call the numbers `preLo`, `inLo` and `size`. Let `mid` be the index of the root in inorder. Then the picture gives all borders:

```text
inorder    | left side       | root | right side          |
           inLo               mid    mid + 1
           <--- leftSize --->        <--- the rest ------->

preorder   | root  | left side       | right side         |
           preLo   preLo + 1         preLo + 1 + leftSize
                   <--- leftSize --->
```

Read the numbers from the picture, one after the other:

- `leftSize = mid - inLo`. The left side fills the places from `inLo` up to the one before `mid`. It is **not** `mid`, because the subtree does not have to start at index 0.
- The left side starts at `preLo + 1` in preorder: one step over the root. In inorder it starts where the whole part starts, at `inLo`.
- The right side starts at `preLo + 1 + leftSize` in preorder: one step over the root, then `leftSize` steps over the left side. In inorder it starts at `mid + 1`.
- The size of the right side is `size - 1 - leftSize`: everything except the root and the left side.

There is no "last index" in this version. With a start and a size, an empty part is `size == 0`, and no border needs a `- 1`.

#### Algorithm

1. `build(preLo, inLo, size)`: if `size` is 0, return `null`.
2. The root is `preorder[preLo]`.
3. Search from `inLo` to the right until you meet the root. This index is `mid`.
4. Compute `leftSize = mid - inLo`.
5. Build the left side with `(preLo + 1, inLo, leftSize)`.
6. Build the right side with `(preLo + 1 + leftSize, mid + 1, size - 1 - leftSize)`.

#### Why it is correct

The three numbers describe the same parts that Approach 1 copied. The search starts at `inLo` and finds the root inside the part, because the root belongs to this subtree. The two sizes and the root add up to `size`, so no value is lost and none is used twice.

#### Dry run

The same tree. An index line helps:

```text
index       0  1  2  3  4  5
preorder    5  2  8  4  9  7
inorder     8  2  4  5  9  7
```

| preLo | inLo | size | Root | mid | leftSize | Left call | Right call |
|---|---|---|---|---|---|---|---|
| 0 | 0 | 6 | 5 | 3 | 3 | (1, 0, 3) | (4, 4, 2) |
| 1 | 0 | 3 | 2 | 1 | 1 | (2, 0, 1) | (3, 2, 1) |
| 2 | 0 | 1 | 8 | 0 | 0 | (3, 0, 0) empty | (3, 1, 0) empty |
| 3 | 2 | 1 | 4 | 2 | 0 | (4, 2, 0) empty | (4, 3, 0) empty |
| 4 | 4 | 2 | 9 | 4 | 0 | (5, 4, 0) empty | (5, 5, 1) |
| 5 | 5 | 1 | 7 | 5 | 0 | (6, 5, 0) empty | (6, 6, 0) empty |

Look at the row with root 9. `mid` is 4, but its left side is empty: `4 - 4 = 0`. Here you see why `inLo` has to be subtracted.

Look also at the row with root 4. The part starts at 3 in preorder and at 2 in inorder. The two starts are different numbers, so they cannot be exchanged.

#### Java code

```java title="Approach 2: index ranges and a linear search"
// The judge provides the class TreeNode (val, left, right).
class Solution {
    public TreeNode buildTree(int[] preorder, int[] inorder) {
        return build(preorder, 0, inorder, 0, preorder.length);
    }

    /** The subtree whose values are the size entries from preLo in preorder and from inLo in inorder. */
    private static TreeNode build(int[] preorder, int preLo, int[] inorder, int inLo, int size) {
        if (size == 0) {
            return null;
        }
        TreeNode root = new TreeNode(preorder[preLo]);
        int mid = inLo;
        while (inorder[mid] != root.val) {                   // linear search inside this subtree
            mid++;
        }
        int leftSize = mid - inLo;
        root.left = build(preorder, preLo + 1, inorder, inLo, leftSize);
        root.right = build(preorder, preLo + 1 + leftSize, inorder, mid + 1, size - 1 - leftSize);
        return root;
    }
}
```

#### Time complexity

**O(n²) in the worst case**, now only because of the search. The input that causes it is the chain of **left** children. There the root is the last value of its part, so the search looks at all of it: n + (n - 1) + … + 1 = n(n + 1)/2 values.

```text
preorder   1 2 3 4      root 1: looks at 4, 3, 2, 1
inorder    4 3 2 1      root 2: looks at 4, 3, 2
                        root 3: looks at 4, 3
                        root 4: looks at 4
```

Counted for n = 3000:

| Tree | Values looked at |
|---|---|
| Chain of left children | 4,501,500 |
| Chain of right children | 3,000 |
| Full levels | 18,082 |

A chain of right children is the best case, because every root is found at the first look. So a test with this chain does not show the problem.

By the rough guide of 10⁸ simple steps per second, 4.5 million steps are still far below a second.

#### Space complexity

**O(h) auxiliary space** for the open calls. No arrays are copied. For a balanced tree that is O(log n), for a chain O(n).

#### The bridge to the next approach

> "The copies are gone. What's left is the search. Every search asks the same kind of question: where is this value in inorder? The array never changes, so the answers never change. I can write them all down once, before I start: value to index. That's a hash map."

### Approach 3: Index ranges and a map (recommended)

#### What I say out loud

> "First I go through inorder once and store the index of every value in a map. Then the recursion is the same as before, but it looks `mid` up instead of searching for it. So each node costs constant work."

#### Intuition

A **hash map** stores pairs of a key and a value and finds a key in constant time on average. (See [[a1-hashmap|HashMap]].) Here the key is a node's value, and the stored number is its place in inorder.

```text
inorder    8  2  4  5  9  7
index      0  1  2  3  4  5

map        8 -> 0    2 -> 1    4 -> 2    5 -> 3    9 -> 4    7 -> 5
```

This only works because no value appears twice. A second equal value would overwrite the first index.

#### Algorithm

1. Fill the map: `position[inorder[i]] = i`.
2. `build(preLo, inLo, size)`: if `size` is 0, return `null`.
3. The root is `preorder[preLo]`, and `mid` comes from the map.
4. `leftSize = mid - inLo`.
5. Build the left side with `(preLo + 1, inLo, leftSize)`, and the right side with `(preLo + 1 + leftSize, mid + 1, size - 1 - leftSize)`.

#### Why it is correct

The map returns the same `mid` as the search, because each value has one place. Everything else is Approach 2.

**Invariant:** in every call, the `size` values from `preLo` in preorder and the `size` values from `inLo` in inorder are the same values, and they are the two traversals of one subtree.

It holds for the first call, by the problem statement. If it holds for a call, the picture of the borders shows that it holds for both calls inside.

**The 20-second version to say to the interviewer:**

> "The first preorder value of a part is its root. Its place in inorder splits the part into left and right. The distance from the start of the part to that place is the size of the left side, and with that size I can find the border in preorder too. A map gives me the place in constant time. Every node is created once, so it's linear."

#### Dry run

The map is the one above. The recursion makes the same calls as in Approach 2, in the same order. This picture shows them, with `(preLo, inLo, size)` in each box:

```mermaid title="The calls for the example, without the empty ones"
flowchart TD
    A["(0, 0, 6): root 5, leftSize 3"] -->|"left"| B["(1, 0, 3): root 2, leftSize 1"]
    A -->|"right"| C["(4, 4, 2): root 9, leftSize 0"]
    B -->|"left"| D["(2, 0, 1): root 8, leftSize 0"]
    B -->|"right"| E["(3, 2, 1): root 4, leftSize 0"]
    C -->|"right"| F["(5, 5, 1): root 7, leftSize 0"]
```

Notice that the picture has the shape of the tree. There is one call for each node, and the sizes of the two children add up to the parent's size minus one.

| preLo | inLo | size | Root | mid from the map | leftSize = mid - inLo | What it returns |
|---|---|---|---|---|---|---|
| 0 | 0 | 6 | 5 | 3 | 3 - 0 = 3 | 5 with children 2 and 9 |
| 1 | 0 | 3 | 2 | 1 | 1 - 0 = 1 | 2 with children 8 and 4 |
| 2 | 0 | 1 | 8 | 0 | 0 - 0 = 0 | 8, a leaf |
| 3 | 2 | 1 | 4 | 2 | 2 - 2 = 0 | 4, a leaf |
| 4 | 4 | 2 | 9 | 4 | 4 - 4 = 0 | 9 with only a right child, 7 |
| 5 | 5 | 1 | 7 | 5 | 5 - 5 = 0 | 7, a leaf |

#### Java code

```java title="Approach 3: index ranges and a map (recommended)"
import java.util.HashMap;
import java.util.Map;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public TreeNode buildTree(int[] preorder, int[] inorder) {
        Map<Integer, Integer> position = new HashMap<>();    // value -> its index in inorder
        for (int i = 0; i < inorder.length; i++) {
            position.put(inorder[i], i);
        }
        return build(preorder, 0, position, 0, preorder.length);
    }

    /** The subtree whose values are the size entries from preLo in preorder and from inLo in inorder. */
    private static TreeNode build(int[] preorder, int preLo, Map<Integer, Integer> position,
                                  int inLo, int size) {
        if (size == 0) {
            return null;
        }
        TreeNode root = new TreeNode(preorder[preLo]);
        int mid = position.get(root.val);
        int leftSize = mid - inLo;
        root.left = build(preorder, preLo + 1, position, inLo, leftSize);
        root.right = build(preorder, preLo + 1 + leftSize, position, mid + 1, size - 1 - leftSize);
        return root;
    }
}
```

#### Time complexity

**O(n) expected**, if the hash codes spread well. Filling the map takes n steps. The recursion makes 2n + 1 calls: one per node and one per missing child. Each does one lookup and a few additions.

In theory many keys could land in the same bucket. For `Integer` keys the hash code is the number itself, and the values here lie close together, so this is no concern. An array with 6001 places, indexed by `value + 3000`, would give O(n) in the worst case too, for the price of using the value limits.

#### Space complexity

**O(n) auxiliary space** for the map, plus O(h) for the open calls.

The depth is h plus one call for a missing child. A chain of 3000 nodes makes about 3000 nested calls. I ran chains to the left, to the right and in a zigzag in a fresh JVM 17. They finished with the default stack, which was 2 MB on my machine. With a stack limited to 512 KB (`-Xss512k`) they ended with a `StackOverflowError`. So the depth is something to mention.

#### The bridge to the next approach

> "The time is optimal. What about the map? I use it to find where the left side ends. But maybe I don't have to know the end before I start. The roots are created in the order of the preorder list, so one pointer can walk through it. And I could build the left side until I meet the root in inorder. Then I notice the end when I get there."

### Approach 4: Two pointers and a stop value

#### What I say out loud

> "I keep one pointer in each list. Every call gets a stop value: the value that comes directly after its subtree in inorder. If the inorder pointer already stands on the stop value, the subtree is empty. Otherwise the next preorder value is the root. The left side stops at the root itself. The right side stops where the whole subtree stops."

#### Intuition

In inorder, the block of a subtree ends directly before one particular value. For a left side, that value is its parent. For a right side, it is the same value as for the parent's whole subtree.

```text
inorder    8  2  4 | 5 | 9  7 | end

subtree of 2     stops at 5
  left side      stops at 2      (its parent)
  right side     stops at 5      (the same stop as for 2)
subtree of 9     stops at the end
```

Think of `nextIn` as "the next node whose left side must be finished". When it equals the stop value, there is nothing left to build in this subtree.

The preorder pointer `nextPre` moves by one for each created node. No start index is needed, because the nodes are created exactly in preorder.

#### Algorithm

1. Set both pointers to 0. Call `build` with a stop value that never occurs.
2. `build(stop)`: if inorder is used up, or `inorder[nextIn]` is `stop`, return `null`.
3. Create the root from `preorder[nextPre]` and move `nextPre`.
4. Build the left side with the root's value as the stop.
5. Move `nextIn` by one: step over the root.
6. Build the right side with the same `stop` as this call.

#### Why it is correct

What a call promises: *`nextIn` stands at the first inorder value of my subtree, or at `stop` if the subtree is empty. I return the subtree. Afterwards, `nextIn` stands at `stop`, and `nextPre` stands behind my nodes.*

- **Empty subtree:** `nextIn` stands at `stop` already. Nothing moves.
- **Otherwise** the next preorder value is the root. The left side ends before the root, so by its promise `nextIn` then stands at the root. One step further is the start of the right side. The right side ends where this subtree ends.

The order of the two calls matters. The left side has to be built first, because its nodes come first in both lists.

#### Dry run

`preorder = [5, 2, 8, 4, 9, 7]`, `inorder = [8, 2, 4, 5, 9, 7]`. "none" is the stop value that never occurs. The pointers are shown when the call starts.

| Call | nextPre | nextIn | Value at nextIn | What happens |
|---|---|---|---|---|
| `build(none)` | 0 | 0 | 8 | create 5 |
| left of 5: `build(5)` | 1 | 0 | 8 | create 2 |
| left of 2: `build(2)` | 2 | 0 | 8 | create 8 |
| left of 8: `build(8)` | 3 | 0 | 8 | is the stop: `null`. Then step over 8 |
| right of 8: `build(2)` | 3 | 1 | 2 | is the stop: `null`. Then step over 2 |
| right of 2: `build(5)` | 3 | 2 | 4 | create 4 |
| left of 4: `build(4)` | 4 | 2 | 4 | is the stop: `null`. Then step over 4 |
| right of 4: `build(5)` | 4 | 3 | 5 | is the stop: `null`. Then step over 5 |
| right of 5: `build(none)` | 4 | 4 | 9 | create 9 |
| left of 9: `build(9)` | 5 | 4 | 9 | is the stop: `null`. Then step over 9 |
| right of 9: `build(none)` | 5 | 5 | 7 | create 7 |
| left of 7: `build(7)` | 6 | 5 | 7 | is the stop: `null`. Then step over 7 |
| right of 7: `build(none)` | 6 | 6 | end | `null` |

There are 13 calls: 6 create a node and 7 return `null`. After each `null` for a left side, `nextIn` moves over the parent.

#### Java code

```java title="Approach 4: two pointers and a stop value"
// The judge provides the class TreeNode (val, left, right).
class Solution {
    private int[] preorder;
    private int[] inorder;
    private int nextPre;                                     // the next node to create
    private int nextIn;                                      // the next node whose left side must be finished

    public TreeNode buildTree(int[] preorder, int[] inorder) {
        this.preorder = preorder;
        this.inorder = inorder;
        nextPre = 0;
        nextIn = 0;
        return build(Integer.MAX_VALUE);                     // no value is that large: never stops early
    }

    /** Builds the subtree that ends directly before the value stop in inorder. */
    private TreeNode build(int stop) {
        if (nextIn == inorder.length || inorder[nextIn] == stop) {
            return null;                                     // nothing is left before stop
        }
        TreeNode root = new TreeNode(preorder[nextPre]);
        nextPre++;
        root.left = build(root.val);                         // the left side ends at the root itself
        nextIn++;                                            // step over the root
        root.right = build(stop);                            // the right side ends where this subtree ends
        return root;
    }
}
```

#### Time complexity

**O(n) in the worst case**, with no assumption about hashing. There are 2n + 1 calls with constant work, and each pointer walks through its list once.

#### Space complexity

**O(h) auxiliary space** for the open calls, and nothing else that grows. For a balanced tree that is O(log n) instead of the O(n) for the map. For a chain it is O(n) in both versions. The chains of 3000 nodes also ran here with the default stack.

## 5. Comparison table

n = number of nodes, h = height of the tree, between about log₂ n and n.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Copy the four parts | O(n · h) | O(n²) for a chain | O(n) balanced, O(n²) for a chain |
| 2. Index ranges and a linear search | O(n · h) | O(n²) for a chain of left children | O(h) |
| 3. Index ranges and a map | O(n), if the hash codes spread well | O(n) with a position array; the map gives no such guarantee | O(n) |
| 4. Two pointers and a stop value | O(n) | O(n) | O(h) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Copy the four parts | Closest to the drawing; the method has the judge's own signature | Copies a value once per level | To explain the idea in the first minutes |
| 2. Index ranges and a linear search | No copies, no map | Slow for left chains; borders need care | If a map is not wanted and trees are balanced |
| 3. Index ranges and a map | Every number can be read from a picture; linear | O(n) memory for the map | The answer |
| 4. Two pointers and a stop value | Linear without a map; short | Two shared pointers; the order of the calls is part of the logic | As the improvement, if you are asked to drop the map |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. You can derive every border from one drawing in front of the interviewer. If something is wrong, you can find it by looking at three numbers.

**Is it optimal?** In time, yes. The output has n nodes, so every algorithm needs at least n steps. The map costs O(n) extra memory, which Approach 4 saves when the tree is not too deep.

**When Approach 4 is better:** when memory for a map matters, or when the lists arrive as streams. It reads each list once, from left to right.

**When to stop:** after Approach 3 is traced on a tree whose sides have different sizes. Mention Approach 4 in two sentences. Write it only if you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with the map: value to index in inorder. This is safe because the values are all different."

> "The helper gets `preLo`, `inLo` and `size`. I don't pass end indices. An empty part is `size == 0`."

> "The root is at `preLo`. Its place in inorder is `mid`. The left size is `mid` minus `inLo`, not `mid`, because this part may start in the middle of the array."

> "Left call: one after the root in preorder, the same start in inorder, `leftSize` values. Right call: behind the root and behind the left side in preorder, behind `mid` in inorder. The size is what remains."

Then check the sum: `leftSize + (size - 1 - leftSize) + 1` is `size`. This takes five seconds and catches many mistakes.

### Testing out loud

**Normal case, sides of different sizes:** `[5, 2, 8, 4, 9, 7]` and `[8, 2, 4, 5, 9, 7]`. Root 5 at 3, left size 3. The calls are (1, 0, 3) and (4, 4, 2). The left one gives 2 with 8 and 4, the right one gives 9 with 7 on the right. Printed: `[5, 2, 9, 8, 4, null, 7]`. Correct.

**One node:** `[-1]`, `[-1]`. The call (0, 0, 1) finds `mid` 0 and `leftSize` 0. Both inner calls have size 0. The output is `[-1]`. Correct.

**Only left children:** `[1, 2, 3]`, `[3, 2, 1]`.

| preLo | inLo | size | Root | mid | leftSize | Right size |
|---|---|---|---|---|---|---|
| 0 | 0 | 3 | 1 | 2 | 2 | 0 |
| 1 | 0 | 2 | 2 | 1 | 1 | 0 |
| 2 | 0 | 1 | 3 | 0 | 0 | 0 |

The output is `[1, 2, null, 3]`. Correct.

**Only right children:** `[1, 2, 3]`, `[1, 2, 3]`.

| preLo | inLo | size | Root | mid | leftSize | Right size |
|---|---|---|---|---|---|---|
| 0 | 0 | 3 | 1 | 0 | 0 | 2 |
| 1 | 1 | 2 | 2 | 1 | 0 | 1 |
| 2 | 2 | 1 | 3 | 2 | 0 | 0 |

The output is `[1, null, 2, null, 3]`. Correct.

**A chain that turns:** `[1, 2, 3]`, `[2, 3, 1]`.

| preLo | inLo | size | Root | mid | leftSize | Right size |
|---|---|---|---|---|---|---|
| 0 | 0 | 3 | 1 | 2 | 2 | 0 |
| 1 | 0 | 2 | 2 | 0 | 0 | 1 |
| 2 | 1 | 1 | 3 | 1 | 0 | 0 |

2 is the left child of 1, and 3 is the right child of 2. The output is `[1, 2, null, null, 3]`. In the last row the two starts are 2 and 1. A version that mixes them up fails here.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different values, valid input, any shape |
| Example by hand | 5 min | A tree with sides of different sizes, both lists, the split |
| First version in words | 4 min | Copies and a search, with the chain as its worst case |
| Improve | 5 min | Three numbers instead of copies, a map instead of the search |
| Code | 8 min | Map, helper, the two calls |
| Trace | 6 min | The example and one chain |
| Challenges and follow-ups | the rest, about 14 min | Space without a map, postorder, equal values |

**Where the time should go:** into the drawing with the borders. Write `inLo`, `mid`, `preLo` and `leftSize` under it. The code is then a copy of the drawing.

**If you get stuck:**

1. Write the two lists for a tree you know, and circle the root in both. Then circle the left side in both.
2. If the borders confuse you, write the version with copied arrays. It has the same structure, and you can replace the copies later.
3. If an index is off, do not try `+1` and `-1`. Put the numbers of one call under the arrays and count.
4. If you doubt a border, use a size instead of an end index.

## 9. Interviewer challenges

### About correctness

#### Why is the start of the right side in preorder not `mid + 1`?

**What they are testing:** whether you know which index belongs to which list.

**How to reason:** `mid` is a place in inorder. Ask when the two lists are shifted against each other.

**What I say:** "`mid + 1` is where the right side starts in inorder. In preorder it starts at `preLo + 1 + leftSize`. The two are equal only while `preLo` and `inLo` are equal. As soon as I go into a left side, `preLo` moves by one and `inLo` doesn't."

**Nuance:** this mistake is hard to notice, because both official examples come out right with it. My six-node tree ends with an `ArrayIndexOutOfBoundsException`. I tried all 132 tree shapes with six nodes: the wrong version builds 32 of them correctly and fails with an exception on the other 100.

#### Can two different trees have the same two lists?

**What they are testing:** whether you see that the algorithm is also a proof.

**How to reason:** look for a step where the algorithm could have done something else.

**What I say:** "No, not with different values. The root is forced: it's the first preorder value. The split is forced by its place in inorder. The same is true in both sides. So there's one tree."

**Nuance:** with equal values the answer changes. A root 1 with a left child 1, and a root 1 with a right child 1, both have the lists `[1, 1]` and `[1, 1]`.

### About complexity

#### Which input is the worst for the version without the map?

**What they are testing:** whether you can build a worst case instead of only naming a bound.

**How to reason:** the search starts at the left border of the part. Where must the root be to make it long? And how large must the next part be?

**What I say:** "A chain of left children. Then inorder is preorder backwards. The root is the last value of every part, and the next part is only one shorter. For 3000 nodes that's 4,501,500 looked-at values. A chain of right children needs only 3000."

**Nuance:** you could search from both ends at the same time. Then the cost of a call is about twice the size of the smaller side, and the total becomes O(n log n) without a map. The reason is that a node lies in the smaller side at most log₂ n times.

#### How deep does your recursion go?

**What they are testing:** whether you use the height, not n or log n, without thinking.

**How to reason:** the open calls are the nodes on one path from the root down.

**What I say:** "As deep as the tree, plus one call for a missing child. With balanced trees that's about 12 levels for 3000 nodes. A chain gives 3000. That ran on my machine with the default settings, but the limit depends on the JVM and on its stack size. For much larger inputs I would use a loop with my own stack."

**Nuance:** with chains of 100,000 nodes, Approaches 2, 3 and 4 all ended with a `StackOverflowError` when I tried it. The page [[cses-tree-traversals|Tree Traversals]] has that size as its limit and solves the task without recursion.

## 10. Follow-up questions the interviewer might ask

**"What if you get inorder and postorder?"**
Postorder writes the root last. So the last value of the part is the root, the left side is the first `leftSize` values, and the right side is the block between them. The map stays the same. O(n) expected time, O(n) space.

**"What if you get preorder and postorder?"**
Then the tree is not always unique. A root 1 with one child 2 gives `1 2` and `2 1`, whether 2 is on the left or on the right. If every inner node has two children, it is unique: the second preorder value is the root of the left side, and its place in postorder gives the size. O(n) expected time, O(n) space.

**"The tree is a binary search tree, and you only get preorder."**
In a search tree, inorder is the sorted list. So you can sort preorder and use this solution: O(n log n) time. Or you use limits instead of a stop value: a call only takes the next value if it is below its upper limit. That is O(n) time and O(h) space.

**"Values can appear twice."**
Then several trees can fit, and the task is not well defined. You need more information, for example markers for missing children, as in [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]].

**"You only need the postorder, not the tree."**
Write the root's value after both calls instead of creating a node. The recursion stays the same. O(n) time. This is the task on the page [[cses-tree-traversals|Tree Traversals]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to do it with one list.** A single traversal does not show whether a lone child is on the left or on the right.
- **Calling the first version O(n log n).** That is true for balanced trees only. The statement does not promise one.
- **Testing the speed with a chain of right children.** The linear search finds every root at the first look there. The left chain is the slow one.

### Implementation mistakes

Every result below comes from running the mistake in Approach 3 or 4.

> [!MISTAKE] The right side starts at `mid + 1` in preorder too
> Example 1 still gives `[3, 9, 20, null, null, 15, 7]`. The tree with the lists `[5, 2, 8, 4, 9, 7]` and `[8, 2, 4, 5, 9, 7]` ends with `ArrayIndexOutOfBoundsException: Index 6 out of bounds for length 6`.

> [!MISTAKE] Using `mid` as the size of the left side
> `leftSize = mid` forgets that a part can start in the middle. A chain of left children still works, because all its parts start at 0. Example 1 ends with `ArrayIndexOutOfBoundsException: Index 5 out of bounds for length 5`.

- **Leaving out the root when skipping:** `preLo + leftSize` instead of `preLo + 1 + leftSize`. Example 1 ends with an `ArrayIndexOutOfBoundsException`. The left chain `[1, 2, 3]`, `[3, 2, 1]` hides this mistake as well.
- **Wrong end in `Arrays.copyOfRange`** (Approach 1): the second index is not included. With `copyOfRange(preorder, 1, leftSize)`, even one node fails: `IllegalArgumentException: 1 > 0`.
- **Forgetting to reset the pointers** (Approach 4): if the judge calls the same object twice, the second call for `[4, 5]`, `[4, 5]` returned `[]` in my run, after a first call with two nodes.
- **Building the right side first in Approach 4:** Example 1 ends with an `ArrayIndexOutOfBoundsException`. In Approach 3 the order of the two calls does not matter, because each call knows its own borders.

## 12. Pattern recognition

**The pattern:** divide and conquer on index ranges. One value splits the range, the sizes of the parts give the new borders, and a map answers "where is it?".

**Signals in the problem statement:**

- Two orders of the same values, where one shows the root and the other shows left and right.
- "All values are unique": a value can serve as a key.
- Each part of the input looks like the whole input, only smaller.

**Related problems in this list:**

- [[cses-tree-traversals|Tree Traversals]]: the same two lists with up to 10⁵ nodes, but only the postorder is asked for.
- [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]]: one list with markers is enough, even with equal values.
- [[nc-construct-quad-tree|Construct Quad Tree]]: another tree that is built from parts described by numbers.
- [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]]: the way from the tree to the list.
- [[nc-validate-bst|Validate Binary Search Tree]]: limits that are passed down, related to the stop value.

**Takeaway:** pass a start and a size instead of copies. Then derive every border from one drawing, and test with parts that do not start at 0.

## 13. 60-second revision card

**Key insight:** preorder shows the root, inorder shows how many nodes are on its left. This number is also the length of the left block in preorder.

**Invariant:** the `size` values from `preLo` and the `size` values from `inLo` are the two traversals of the same subtree.

**Complexity:** O(n) expected time, O(n) space for the map, O(h) call stack. With a linear search, a chain of left children costs O(n²).

**Code skeleton:**

```java title="Build a tree from preorder and inorder"
import java.util.HashMap;
import java.util.Map;

class Solution {
    public TreeNode buildTree(int[] preorder, int[] inorder) {
        Map<Integer, Integer> position = new HashMap<>();
        for (int i = 0; i < inorder.length; i++) position.put(inorder[i], i);
        return build(preorder, 0, position, 0, preorder.length);
    }

    static TreeNode build(int[] pre, int preLo, Map<Integer, Integer> position, int inLo, int size) {
        if (size == 0) return null;
        TreeNode root = new TreeNode(pre[preLo]);
        int mid = position.get(root.val), left = mid - inLo;
        root.left = build(pre, preLo + 1, position, inLo, left);
        root.right = build(pre, preLo + 1 + left, position, mid + 1, size - 1 - left);
        return root;
    }
}
```

**Main traps:**

- `leftSize = mid - inLo`, not `mid`.
- In preorder, the right side starts at `preLo + 1 + leftSize`, not at `mid + 1`.
- Example 1 does not show the second mistake. Use a tree whose left side has two children.
- The depth is the height: 3000 for a chain.

**What to say in one breath:** "The first preorder value is the root. A map tells me its place in inorder. The distance from the start of the part to that place is the size of the left side. With it I know where both sides start in both lists, so I pass three numbers and copy nothing. Each node is created once: linear time, a map of n entries, and a recursion as deep as the tree."
