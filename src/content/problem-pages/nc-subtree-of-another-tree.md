---
problemId: nc-subtree-of-another-tree
title: Subtree of Another Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/subtree-of-another-tree/
difficulty: easy
patterns: [trees, recursion, dfs, string-matching, hashing]
relatedLessons: [a6-binary-trees, a6-dfs, a6-serialization, a1-recursion, a2-hashing]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get two binary trees, `root` and `subRoot`. Return `true` if `subRoot` occurs in `root` as a **subtree**, and `false` otherwise.

A subtree is a node together with *everything* below it: its children, their children, and so on down to the last node. You may choose the node at the top, but you may not leave anything out below it. The whole tree is also a subtree of itself.

So there must be a node in `root` where the tree has the same shape and the same values as `subRoot`, and ends at the same places.

Trees are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [3, 4, 5, 1, 2]`, `subRoot = [4, 1, 2]`
- Output: `true`
- Why: the left child of 3 is a 4 with the children 1 and 2, and nothing more.

**Example 2**

- Input: `root = [3, 4, 5, 1, 2, null, null, null, null, 0]`, `subRoot = [4, 1, 2]`
- Output: `false`
- Why: here the 2 has a child 0. The subtree at 4 has four nodes, and `subRoot` has only three.

```text
root:      3            subRoot:    4
          / \                      / \
         4   5                    1   2
        / \
       1   2
          /
         0
```

**What the problem statement guarantees**

- `root` has between 1 and 2000 nodes.
- `subRoot` has between 1 and 1000 nodes.
- All values are between −10^4 and 10^4.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. A first solution is not hard to find. The interesting part is what you say when you are asked for a faster one. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write down the definition of a subtree in your own words. Check it with Example 2.
3. Find the slowest solution that is certainly right, and code it.
4. Draw two trees for which it does a lot of work in vain.
5. Then ask: how can I know, before I compare, that a comparison will fail?

> [!HINT] Hint 1: a small nudge
> If somebody told you the right node in `root`, what would be left to check? You may have solved that problem before.

> [!HINT] Hint 2: the kind of tool you need
> You need two methods that call themselves. One checks whether two trees are the same. The other one walks through `root` and tries each node as a start. For more speed, think about a number that you can compute for each node on the way back up.

> [!HINT] Hint 3: almost the whole plan
> Count the nodes of `subRoot`. Walk through `root` so that each call returns the number of nodes at and below its node. Only where this number is equal to the count of `subRoot`, compare the two trees node by node. Two different subtrees with the same number of nodes never overlap, so all these comparisons together are cheap.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `false` for Example 2
- [ ] It finds `[1]` in `[1, 1]`, where the value at the top is equal but the match is further down
- [ ] It returns `false` for `[12]` and `[2]`
- [ ] I can say how many steps my code needs for two long chains of equal values

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for a node in `root` where the tree below looks exactly like `subRoot`. The important word is "subtree". Does the match have to go down to the leaves?

**Interviewer:** What do you mean?

**Me:** Say the 4 has the children 1 and 2, and the 2 has another child 0. If I look for a 4 with the children 1 and 2, I can see it at the top of this part. But there is one more node below. Does that count?

**Interviewer:** No. A subtree is a node with all its descendants.

**Me:** Good, so the match may not have extra nodes. And the shape counts, not only the values?

**Interviewer:** Yes, both.

**Me:** Is the whole tree a subtree of itself?

**Interviewer:** Yes.

**Me:** Can values repeat?

**Interviewer:** They can.

**Me:** So there can be several nodes with the value of `subRoot`'s top, and I may have to try more than one. Can one of the trees be empty?

**Interviewer:** No, each has at least one node. At most 2000 and 1000.

**Me:** Is it possible that `subRoot` is larger than `root`?

**Interviewer:** The limits allow it.

**Me:** Then the answer is `false`. Let me take an example where the first candidate is wrong and the second one is right.

```text
root:         3            subRoot:    4
            /   \                     / \
           4     4                   1   2
          / \   / \
         1   2 1   2
            /
           0
```

**Me:** That is `[3, 4, 4, 1, 2, 1, 2, null, null, 0]`. The left 4 looks right at first: 4, 1 and 2 agree. But below the 2 there is a 0 too many. The right 4 fits completely. So the answer is `true`.

**Interviewer:** How much work can a wrong candidate cost?

**Me:** That's the question for the running time. If the difference is at the very end, the whole comparison was in vain.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| `root` has 1 to 2000 nodes, `subRoot` 1 to 1000 | Comparing at every node costs at most a few million steps. That is fast enough. No tree is empty at the start. |
| Values from −10^4 to 10^4 | They can have several digits and a minus sign. In a text, 2 must not be found inside 12. |
| A subtree contains all descendants | Both trees must end at the same places. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Shape and values both count | I compare empty places too. |
| Values may repeat | Finding an equal value is not enough, and one failed candidate does not end the search. |
| `subRoot` may be larger than `root` | The code must return `false` and not crash. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both inputs are real trees without loops | Otherwise the walks would not end. |
| The trees must not be changed | It is only a question about them. |
| There is one question, not many | With many questions about the same `root`, preparing it once would pay off. |

### Edge cases I will keep in mind

- `subRoot` is equal to the whole `root`.
- `subRoot` has more nodes than `root`.
- `subRoot` is a single node: it has to match a leaf, not an inner node with the same value.
- The same value is above the real match: `[1, 1]` and `[1]`.
- One value is a part of another in writing: 2 and 12.
- The same values with the sides exchanged.
- Two chains of 2000 and 1000 nodes with equal values.

## 4. Think out loud: from first idea to best solution

> "Checking one start node is the Same Tree problem. So I try every start node. That's quadratic in the worst case. To get rid of the repeated work, I can write both trees as text and search one text in the other, and with a good search method that is linear. But there is something simpler: most start nodes can't be right, because their trees have the wrong number of nodes. If I compare only where the size fits, the total work is linear, without any text."

I use m for the number of nodes in `root`, and n for the number of nodes in `subRoot`.

### Approach 1: Compare at every node

#### What I say out loud

> "Two methods. `same(a, b)` says whether two trees are equal. `isSubtree(root, subRoot)` asks: is it equal here? If not, is it somewhere on the left, or somewhere on the right?"

#### Intuition

Both methods call themselves, so they are **[[a1-recursion|recursive]]**. But they answer different questions, and it helps to say both promises out loud:

- `same(a, b)`: are the trees that start at `a` and `b` equal, down to the last node?
- `isSubtree(node, subRoot)`: does `subRoot` occur anywhere at or below `node`?

For the second one, there are only three places where a match can start: at the node itself, on the left, or on the right. The calls for the left and the right side work on smaller trees. They end at an empty tree, where nothing can start. So I may rely on their answers.

```text
isSubtree at 3   =   same tree at 3 ?
                 or  isSubtree at the left 4 ?
                 or  isSubtree at the right 4 ?
```

The first method is explained slowly on the page [[nc-same-tree|Same Tree]]. The important detail for this problem: `same` compares the empty places too. That is what rejects the extra 0 below the 2.

#### Algorithm

1. `isSubtree`: if the node is `null`, return `false`.
2. If `same(node, subRoot)`, return `true`.
3. Otherwise try the left child, then the right child.
4. `same(a, b)`: if one of them is `null`, return whether both are. Otherwise the values must agree, and both pairs of children must be the same.

#### Why it is correct

- **Only right answers:** `true` comes from `same`, which has checked every node and every empty place of a real subtree of `root`.
- **No match is missed:** every node of `root` is tried as a start, until one fits. A failed start does not stop the search below it.

#### Dry run

`root = [3, 4, 4, 1, 2, 1, 2, null, null, 0]`, `subRoot = [4, 1, 2]`. Each pair shows a node of `root` and a node of `subRoot`. A dot stands for an empty place.

| Start in `root` | Pairs compared by `same` | Result |
|---|---|---|
| 3 | (3, 4) | the values differ |
| left 4 | (4, 4) (1, 1) (·, ·) (·, ·) (2, 2) (0, ·) | 0 against an empty place: no |
| 1 | (1, 4) | the values differ |
| 2 | (2, 4) | the values differ |
| 0 | (0, 4) | the values differ |
| right 4 | (4, 4) (1, 1) (·, ·) (·, ·) (2, 2) (·, ·) (·, ·) | everything agrees: return `true` |

That is 17 pairs. The left 4 needed six of them before the difference appeared. The last two starts, the 1 and the 2 below the right 4, were never tried.

#### Java code

```java title="Approach 1: compare at every node"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        if (root == null) {
            return false;                        // no start node left; subRoot has at least one node
        }
        return same(root, subRoot)
                || isSubtree(root.left, subRoot)
                || isSubtree(root.right, subRoot);
    }

    /** True if both trees have the same shape and the same values, down to the last node. */
    private static boolean same(TreeNode a, TreeNode b) {
        if (a == null || b == null) {
            return a == b;                       // equal only if both end here
        }
        return a.val == b.val && same(a.left, b.left) && same(a.right, b.right);
    }
}
```

#### Time complexity

**O(m · n) in the worst case.** There are m start nodes. Each comparison makes at most 2n + 1 calls, since it goes down only where `subRoot` has a node.

The worst case needs trees where the comparisons fail late. Take a chain of 2000 nodes to the right, all with the value 1. For `subRoot`, take a chain of 1000 nodes with 1s and a single 2 at the very end. I counted 3,000,998 calls of `same`. The bound m · (2n + 1) is about 4 · 10^6. At the rough guide of 10^8 simple steps per second, that is a few hundredths of a second.

On most inputs, the first pair of values already differs, and the time is close to O(m).

#### Space complexity

**O(m) in the worst case**, for the open calls. More exactly, the depth is limited by the **height** of `root`, the number of nodes on its longest way down: `isSubtree` goes down to the start node, and `same` goes on from there. With full levels, the height is about log₂ m, 11 for 2000 nodes. For a chain it is 2000. The tests run chains of that size to the left, to the right and in a zigzag.

#### The bridge to the next approach

> "In the chain, every start compares almost the same nodes again, and what I learned at one start is forgotten at the next. This looks like searching a word in a long text. For texts, this problem is well studied. So let me turn the trees into texts. If the text of a subtree is one connected piece of the text of the whole tree, I can use a ready-made search."

### Approach 2: Write both trees as text and search

#### What I say out loud

> "I write each tree as a text: a node, then its left side, then its right side. In this order, every subtree is one connected piece. I need a marker for each missing child and a separator in front of each number. Then I ask whether the long text contains the short one."

#### Intuition

Writing a tree as text is called **serialization** (see [[a6-serialization|Tree Serialization]]). The order "node, left, right" is called **preorder**. The code writes the whole subtree of a node before it goes on to anything else. So the subtree is one piece:

```text
root:     ,3,4,1,#,#,2,0,#,#,#,4,1,#,#,2,#,#
                              |------------|
subRoot:                      ,4,1,#,#,2,#,#
```

Two details decide whether this is right.

**Markers.** Without `#`, Example 2 goes wrong. The texts are `3,4,1,2,0,5,` and `4,1,2,`. The second one is contained in the first, although the 2 has another child. With markers, the 2 in `subRoot` is followed by `#`, and the 2 in `root` by 0.

**The separator goes in front of the number.** The usual habit is to write it behind. I ran both versions for `root = [12]` and `subRoot = [2]`:

| Separator | Text of `[12]` | Text of `[2]` | `contains` returns |
|---|---|---|---|
| behind | `12,#,#,` | `2,#,#,` | `true`, wrong |
| in front | `,12,#,#` | `,2,#,#` | `false`, right |

With the comma behind, the search may start in the middle of the number 12. With the comma in front, every match has to start where a number starts. At the end of the text there is no such problem: the last entry is always a `#`, and `#` is never the beginning of something longer.

#### Algorithm

1. `write(node)`: for a missing node append `,#`. Otherwise append a comma and the value, then the left side, then the right side.
2. Write both trees.
3. Return whether the text of `root` contains the text of `subRoot`.

#### Why it is correct

- **If `subRoot` occurs in `root`,** its text is a connected piece of the long text, because the walk writes each subtree without a break. So it is found.
- **If the text is found,** the match starts at a comma and ends with a `#`. So it covers whole entries. Its first entry is the value of some node in `root`. Read on from there: a text with markers says itself where the tree ends, namely when every value has got both of its children. The subtree at that node and `subRoot` are read from the same entries, so they end at the same entry and are equal.

#### Dry run

The same trees. The text of `root` is built like this. The rows show the text after each complete part:

| Part of `root` | Text added |
|---|---|
| 3 | `,3` |
| left 4 and its 1 | `,4,1,#,#` |
| the 2 with its child 0 | `,2,0,#,#,#` |
| right 4 and its 1 | `,4,1,#,#` |
| its 2 | `,2,#,#` |

The search for `,4,1,#,#,2,#,#` then has two interesting positions:

| Position in the text | What is compared | Result |
|---|---|---|
| 2 (left 4) | `,4,1,#,#,2,` agrees, then `0` against `#` | no |
| 20 (right 4) | all 14 characters agree | found: `true` |

At all other positions, the search stops after one or two characters.

#### Java code

```java title="Approach 2: write both trees as text and search"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        return textOf(root).contains(textOf(subRoot));
    }

    private static String textOf(TreeNode root) {
        StringBuilder out = new StringBuilder();
        write(root, out);
        return out.toString();
    }

    /** Appends the tree: the node, its left side, its right side. The comma comes first. */
    private static void write(TreeNode node, StringBuilder out) {
        if (node == null) {
            out.append(",#");                    // the marker: no node here
            return;
        }
        out.append(',').append(node.val);
        write(node.left, out);
        write(node.right, out);
    }
}
```

#### Time complexity

**Writing: O(m + n).** A tree with n nodes has n + 1 missing children, so its text has 2n + 1 entries of at most 7 characters each.

**Searching: O(m · n) in the worst case.** `contains` tries the positions one after the other. That is how OpenJDK does it. The documentation does not promise any running time. For the two chains from Approach 1, a simple search compares 4,005,998 characters. If the 1s are replaced by −10000, it is about 9 million. So the worst case is not better than before. For most inputs the search is fast, because it stops at the first different character.

#### Space complexity

**O(m + n) auxiliary space** for the two texts, plus the open calls of `write`, up to the height of the trees.

#### The bridge to the next approach

> "The tree problem is gone, but the slow part is still there: when a comparison fails late, the search moves one position to the right and starts again. It has read those characters a moment ago, though. If I know how the pattern overlaps with itself, I know how much of the match is still good. That is the idea of the KMP search. And if I write the search myself, I don't need characters at all. One number per entry is enough, and then 2 and 12 can't be mixed up."

### Approach 3: Search in linear time (KMP)

#### What I say out loud

> "I write each tree as a list of numbers, with a special number for a missing child. Then I search the short list in the long one with KMP. It never goes back in the long list. When an entry doesn't fit, a small table tells me how much of the current match I can keep."

#### Intuition

KMP is named after its authors Knuth, Morris and Pratt. Let me explain it with a small example in which the comparison fails late. `root = [1, 1, null, 1]` is a chain of three nodes to the left, and `subRoot = [1, 1]` is a chain of two.

```text
entries of root:      1 1 1 # # # #
entries of subRoot:   1 1 # # #

at the start 0:       1 1 1             third entry: 1 instead of #
                      1 1 #             a simple search starts again at 1

what KMP knows:       1 1 1             the last 1 it matched can also be
                        1 1 #           the first 1 of a new match
```

After the entries `1 1` have matched, the next one does not fit. But the second 1 can be the start of a new match. So the match is not lost. Its length only drops from 2 to 1, and then the same entry is tried again.

How far to drop depends only on the pattern. For each length, I need the longest part at the end of the match that is also a beginning of the pattern. This is called a **border**. For `1 1 # # #` the table is:

| Position i | 0 | 1 | 2 | 3 | 4 |
|---|---|---|---|---|---|
| Entry | 1 | 1 | # | # | # |
| `border[i]` | 0 | 1 | 0 | 0 | 0 |

`border[1] = 1` means: after two matched entries, the last one can be used again as the first one.

The table is built with the same method: the pattern is searched in itself. The problem [[cses-string-matching|String Matching]] is about this search alone.

#### Algorithm

1. Write both trees as lists of numbers in preorder. A missing child gets the number `NONE`, which cannot be a value.
2. Compute `border` for the pattern.
3. Go through the entries of `root`. `matched` is the number of pattern entries that match right now.
4. While the next pattern entry does not fit and `matched` is above 0, set `matched` to `border[matched - 1]`.
5. If it fits, add 1. If the whole pattern is matched, return `true`.
6. At the end, return `false`.

#### Why it is correct

The invariant, true after each entry of the long list: `matched` is the length of the longest beginning of the pattern that ends at this entry.

- If the next entry fits, the match grows by one.
- If not, a shorter beginning may still fit. All candidates are borders of the current match. The table gives the longest one first, so no longer match is skipped.
- When `matched` reaches the full length, the pattern occurs. By the argument from Approach 2, an occurrence of these entries is an occurrence of the subtree. Here every entry is one number, so a match cannot start inside a number.

#### Dry run

The dry-run trees give the pattern `4 1 # # 2 # #`. All its borders are 0, because the 4 occurs only at the beginning.

| Entries of `root` | What happens | `matched` afterwards |
|---|---|---|
| 3 | does not fit | 0 |
| 4, 1, #, #, 2 | each one fits | 1, 2, 3, 4, 5 |
| 0 | a # is needed: fall back from 5 to 0. The 0 does not fit a 4 either | 0 |
| #, #, # | do not fit | 0 |
| 4, 1, #, #, 2, #, # | each one fits | 1, 2, 3, 4, 5, 6, 7 |

7 is the full length: return `true`.

The small example shows a fallback that keeps something:

| Entry of `root` | `matched` before | Fallback | `matched` after |
|---|---|---|---|
| 1 | 0 | | 1 |
| 1 | 1 | | 2 |
| 1 | 2 | 2 to 1 | 2 |
| # | 2 | | 3 |
| # | 3 | | 4 |
| # | 4 | | 5: found |

In the third row, the match falls back to 1, and then the 1 fits as the second entry. No entry was read twice.

#### Java code

```java title="Approach 3: write both trees as numbers and search with KMP"
import java.util.ArrayList;
import java.util.List;

// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    private static final int NONE = Integer.MAX_VALUE;   // "no node here"; no value is that large

    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        int[] text = tokens(root);
        int[] pattern = tokens(subRoot);
        int[] border = borders(pattern);
        int matched = 0;                         // how many tokens of the pattern match right now
        for (int token : text) {
            while (matched > 0 && pattern[matched] != token) {
                matched = border[matched - 1];   // fall back to a shorter match, never re-read text
            }
            if (pattern[matched] == token) {
                matched++;
            }
            if (matched == pattern.length) {
                return true;
            }
        }
        return false;
    }

    /** border[i]: the longest proper prefix of pattern[0..i] that is also a suffix of it. */
    private static int[] borders(int[] pattern) {
        int[] border = new int[pattern.length];
        int len = 0;
        for (int i = 1; i < pattern.length; i++) {
            while (len > 0 && pattern[len] != pattern[i]) {
                len = border[len - 1];
            }
            if (pattern[len] == pattern[i]) {
                len++;
            }
            border[i] = len;
        }
        return border;
    }

    private static int[] tokens(TreeNode root) {
        List<Integer> out = new ArrayList<>();
        write(root, out);
        int[] result = new int[out.size()];
        for (int i = 0; i < result.length; i++) {
            result[i] = out.get(i);
        }
        return result;
    }

    /** Adds one number per node and one per missing child: node, left side, right side. */
    private static void write(TreeNode node, List<Integer> out) {
        if (node == null) {
            out.add(NONE);
            return;
        }
        out.add(node.val);
        write(node.left, out);
        write(node.right, out);
    }
}
```

#### Time complexity

**O(m + n) in the worst case.** The lists have 2m + 1 and 2n + 1 entries. `matched` grows by at most 1 per entry, and each fallback makes it smaller. So there cannot be more fallbacks than entries. The same holds for building the table. For the chains to the right with 2000 and 1000 nodes, I counted 8999 comparisons, instead of millions.

#### Space complexity

**O(m + n) auxiliary space**: the lists of entries (first as `Integer` objects, then as `int` arrays) and the table. The open calls of `write` add up to the height of the trees.

#### The bridge to the next approach

> "This is linear, even in the worst case. But I pay for it with lists for both trees and with a table that is easy to get wrong in an interview. Let me go back to Approach 1 and ask what was wasted there. In the chain of 2000 nodes, I compared at every node. But `subRoot` has exactly 1000 nodes, and only one subtree in the chain has 1000 nodes. All other comparisons had to fail. I only need to know the sizes."

### Approach 4: Compare only where the sizes agree (recommended)

#### What I say out loud

> "I count the nodes of `subRoot`. Then I walk through `root`, and each call returns the size of its subtree: left plus right plus one. Only if the size is the same, I call `same`. Two different subtrees with the same size can't overlap, so all comparisons together touch each node of `root` at most once. That makes it linear."

#### Intuition

Equal trees have the same number of nodes. So a node whose subtree has another size cannot be a match. Here are the sizes for the example. `subRoot` has 3 nodes:

```mermaid title="Subtree sizes in root: only one subtree has 3 nodes"
flowchart TD
    A["3: size 8"] --> B["4: size 4"]
    A --> C["4: size 3, compare"]
    B --> D["1: size 1"]
    B --> E["2: size 2"]
    E --> F["0: size 1"]
    C --> G["1: size 1"]
    C --> H["2: size 1"]
```

The left 4, which cost six pairs before, is now rejected by a single number: size 4 instead of 3. (The 0 is the left child of the 2.)

**Why are the remaining comparisons cheap?** Several nodes can have the right size. But two such subtrees never share a node. If two subtrees share a node, one of them lies completely inside the other. Then the inner one is smaller. So subtrees of equal size lie side by side:

```text
             o
           /   \
          o     o          subtrees with n nodes each:
         / \     \         side by side, never inside each other
      [ n ] [ n ] [ n ]    together at most m nodes
```

Notice what this means for the cost: at most m / n subtrees have the right size, and each comparison costs O(n). Together that is O(m).

**How do I get the sizes?** From the bottom to the top. The method `search(node)` promises two things: it returns the number of nodes at and below `node`, and it has set `found` if one of these subtrees is equal to `subRoot`. The sizes of the two children are enough to compute the size of the node. This is the same way of thinking as in [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]], with a sum instead of a maximum.

#### Algorithm

1. Count the nodes of `subRoot`: `wantedSize`.
2. `search(node)`: for `null`, return 0.
3. Compute `size` = result for the left child + result for the right child + 1.
4. If `size` is equal to `wantedSize` and nothing was found yet, set `found = same(node, subRoot)`.
5. Return `size`.
6. After the walk, return `found`.

#### Why it is correct

- **Only right answers:** `found` becomes `true` only through `same`.
- **No match is missed:** a match has exactly `wantedSize` nodes. Every node of `root` is visited, and every one with this size is compared, until a match is found.
- **The size is right:** an empty tree has 0 nodes. Any other tree has its left nodes, its right nodes and the top. The calls work on smaller trees, so their results can be relied on.

**The 25-second version to say to the interviewer:**

> "A match must have the same number of nodes as `subRoot`. So I compute all subtree sizes from the bottom up and compare only where the size fits. Subtrees of the same size never overlap, because one inside the other would be smaller. So all comparisons together cost at most O(m). Counting costs O(m + n). The time is linear in the worst case, and the extra memory is only the recursion depth."

#### Dry run

`root = [3, 4, 4, 1, 2, 1, 2, null, null, 0]`, `subRoot = [4, 1, 2]`, so `wantedSize = 3`. The rows are in the order in which the calls finish.

| Node | Size left | Size right | `size` | Compare? | `found` |
|---|---|---|---|---|---|
| 1 | 0 | 0 | 1 | no | false |
| 0 | 0 | 0 | 1 | no | false |
| 2 | 1 | 0 | 2 | no | false |
| left 4 | 1 | 2 | 4 | no: 4 is not 3 | false |
| 1 | 0 | 0 | 1 | no | false |
| 2 | 0 | 0 | 1 | no | false |
| right 4 | 1 | 1 | 3 | yes: all 7 pairs agree | true |
| 3 | 4 | 3 | 8 | no | true |

It returns `true`. There was one comparison with 7 pairs, instead of six comparisons with 17 pairs.

#### Java code

```java title="Approach 4: compare only where the sizes agree (recommended)"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    private TreeNode wanted;                     // the tree we look for
    private int wantedSize;                      // its number of nodes
    private boolean found;

    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        wanted = subRoot;
        wantedSize = count(subRoot);
        found = false;                           // reset: the judge may reuse this object
        search(root);
        return found;
    }

    /** Returns the number of nodes at and below node. Sets found if one of these subtrees fits. */
    private int search(TreeNode node) {
        if (node == null) {
            return 0;
        }
        int size = search(node.left) + search(node.right) + 1;
        if (size == wantedSize && !found) {
            found = same(node, wanted);          // compare only where the sizes agree
        }
        return size;
    }

    private static int count(TreeNode node) {
        return node == null ? 0 : count(node.left) + count(node.right) + 1;
    }

    /** True if both trees have the same shape and the same values, down to the last node. */
    private static boolean same(TreeNode a, TreeNode b) {
        if (a == null || b == null) {
            return a == b;                       // equal only if both end here
        }
        return a.val == b.val && same(a.left, b.left) && same(a.right, b.right);
    }
}
```

#### Time complexity

**O(m + n) in the worst case.**

- `count` visits the n nodes of `subRoot` once, `search` visits the m nodes of `root` once.
- At most m / n nodes have the right size. Each comparison makes at most 2n + 1 calls of `same`. That is at most 2m + m/n calls in total, so never more than 3m.

I counted the calls of `same` for some inputs:

| `root` | `subRoot` | Approach 1 | Approach 4 |
|---|---|---|---|
| chain to the right, 2000 nodes with 1 | chain, 1000 nodes, the last one is 2 | 3,000,998 | 1,999 |
| full levels, 1999 nodes with 1 | full levels, 511 nodes, the last one is 2 | 9,845 | 3,063 |

In the second row, three subtrees have 511 nodes, and all three were compared.

#### Space complexity

**O(h) auxiliary space**, where h is the larger height of the two trees. There are no lists and no tables, only the open calls. In the worst case, `root` is a chain, and 2000 calls for nodes are open. With full levels it is about log₂ m, so 11 for 2000 nodes.

#### The bridge to the alternative

> "For one question, this is as good as it gets. But suppose there are many patterns to look for, or I'm asked which subtrees occur twice. Then comparing pairs is the wrong tool. I'd like to give every subtree a name, so that equal subtrees have equal names."

### Alternative: Give every different subtree a number

Use this when there are many patterns, or when you look for repeated subtrees.

#### What I say out loud

> "I number the different subtrees. A subtree is described completely by the number of its left side, its value, and the number of its right side. I look this triple up in a hash map. If it is known, I reuse the number. If not, it gets the next free number. Then two subtrees are equal exactly when their numbers are equal."

#### Intuition

A whole subtree is replaced by one small number, its **canonical id**. "Canonical" means that equal things always get the same name. The number for the empty tree is 0. For any other tree, three small numbers are enough, however large the tree is:

```text
      4            left side  "1"  has id 1
     / \           right side "2"  has id 2
    1   2          key of the 4:   "1,4,2"   ->  new, gets id 3
```

The number is not a hash value. Different subtrees never get the same number, because each new key gets a new one. The [[a2-hashing|hash map]] is only used to find the key again.

#### Algorithm

1. `number(node)`: for `null`, return 0.
2. Number the left side and the right side. Build the key "left id, value, right id".
3. Look up the key. If it is new, give it the next free id.
4. First number `subRoot`, and remember its id.
5. Then number `root`. If a node gets the remembered id, there is a match.

#### Why it is correct

Equal subtrees have equal sides and equal values. So they build the same key and get the same id. The other way round: the same id means the same key, so the values are equal and the ids of both sides are equal. By the same argument on the smaller sides, these are equal trees, down to the empty tree with id 0.

#### Dry run

First `subRoot`, then `root`. Rows in the order in which the calls finish.

| Tree | Node | Key | Known? | Id |
|---|---|---|---|---|
| `subRoot` | 1 | `0,1,0` | new | 1 |
| `subRoot` | 2 | `0,2,0` | new | 2 |
| `subRoot` | 4 | `1,4,2` | new | 3, the wanted id |
| `root` | 1 | `0,1,0` | known | 1 |
| `root` | 0 | `0,0,0` | new | 4 |
| `root` | 2 | `4,2,0` | new | 5 |
| `root` | left 4 | `1,4,5` | new | 6 |
| `root` | 1 | `0,1,0` | known | 1 |
| `root` | 2 | `0,2,0` | known | 2 |
| `root` | right 4 | `1,4,2` | known | 3: found |
| `root` | 3 | `6,3,3` | new | 7 |

The extra 0 changes the id of the 2, and this changes the id of the left 4. So a difference far below is visible at the top.

#### Java code

```java title="Alternative: give every different subtree a number"
import java.util.HashMap;
import java.util.Map;

// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    private final Map<String, Integer> idOf = new HashMap<>();   // "left id,value,right id" -> id
    private int wantedId;
    private boolean found;

    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        idOf.clear();
        wantedId = -1;                           // no id is negative: nothing can be found yet
        found = false;
        wantedId = number(subRoot);
        number(root);
        return found;
    }

    /** Returns the id of the subtree at node. Equal subtrees get equal ids, others do not. */
    private int number(TreeNode node) {
        if (node == null) {
            return 0;                            // id 0 is the empty tree
        }
        String key = number(node.left) + "," + node.val + "," + number(node.right);
        Integer id = idOf.get(key);
        if (id == null) {
            id = idOf.size() + 1;
            idOf.put(key, id);
        }
        if (id == wantedId) {
            found = true;
        }
        return id;
    }
}
```

#### Time complexity

**O(m + n) expected**, assuming that the hash codes of the keys spread well. Each node builds one key of limited length (two ids of at most 4 digits and one value) and makes at most two map operations. If many keys collided, the lookups would be slower. Modern Java versions can turn a crowded bucket into a balanced tree, which softens this case. That is a property of the implementation, not a promise.

#### Space complexity

**O(m + n) auxiliary space**: up to one map entry for each different subtree, plus the open calls.

## 5. Comparison table

m = nodes in `root`, n = nodes in `subRoot`, h = the larger height of the two trees: about log₂ of the number of nodes for full levels, and all nodes for a chain. Only the alternative depends on hashing. "Expected time" for the others is the same bound as the worst case.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare at every node | O(m · n) | O(m · n) | O(h) calls |
| 2. Write both trees as text and search | O(m · n) | O(m · n) | O(m + n) |
| 3. Search in linear time (KMP) | O(m + n) | O(m + n) | O(m + n) |
| 4. Compare only where the sizes agree | O(m + n) | O(m + n) | O(h) calls |
| Alternative: number every different subtree | O(m + n) | slower if many keys collide | O(m + n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare at every node | Follows the definition; short | Quadratic if comparisons fail late | As the first version; enough for these limits |
| 2. Write both trees as text and search | Very little code | Markers and separators are easy to get wrong; quadratic worst case | A quick solution when texts are needed anyway |
| 3. Search in linear time (KMP) | Linear without any assumption | The most code; a table to explain | If the trees already come as lists |
| 4. Compare only where the sizes agree | Linear, no extra structures | One idea to explain: equal sizes never overlap | The answer |
| Alternative: number every different subtree | Answers many questions at once | Needs a hash map | Many patterns, or repeated subtrees |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** say Approach 1 first, and code it with its two methods. It is right, and it is fast enough: at most about 4 · 10^6 calls. Then offer Approach 4. It keeps `same` as it is and changes the walk so that it returns sizes. This way you always have a working solution on the board.

**Is Approach 4 optimal?** In time, yes. In the worst case, essentially every node of both trees has to be read, since one different value can change the answer. So Ω(m + n) is needed. The memory is only the depth of the walk.

**When Approach 1 is the better choice:** if comparisons fail early, for example with random values. Then it does about the same work, and it stops at the first match.

**When to stop:** after Approach 4. Mention the text search with KMP in one sentence. Writing it from memory costs ten minutes and gives no better bound.

## 7. Interview script: code it and test it

### What I say while coding

> "`same` first. If one place is empty, both must be. Otherwise the values, then both sides."

> "`count` returns the number of nodes. Empty is 0, otherwise left plus right plus one."

> "Now `search`. It also returns the size, so it looks like `count`. After the size is known, I check whether it fits. If it does, I compare. That is the only new line."

> "The answer goes into the field `found`, since the return value is already used for the size. I reset it at the start, in case the object is used twice."

### Testing out loud

**Normal case:** the example with the two 4s. The left 4 has size 4 and is skipped. The right 4 has size 3, and all pairs agree. `true`. Correct.

**An extra node below, Example 2:** the sizes in `root` are 1, 1, 2, 4, 1, 6. None is 3. `false`, without a single comparison. Correct.

**The whole tree:** `[1, 2, 3]` in `[1, 2, 3]`. The leaves have size 1. The root has size 3 and is equal. `true`. Correct.

**`subRoot` is larger:** `root = [1]`, `subRoot = [1, 2]`. The only size is 1, and 2 is wanted. `false`. Correct.

**A single node:** `[3]` in `[1, 2, 3]`. The 2 has size 1, but another value. The 3 has size 1 and is equal. `true`. And `[1]` in `[1, 2]`: only the 2 has size 1, and it is not equal. The 1 at the top has size 2. `false`. Correct.

**The same value above the match:** `[1]` in `[1, 1]`. The lower 1 has size 1 and is equal. `true`. Correct.

**2 and 12:** `[2]` in `[12]`. The size fits, 12 is not 2. `false`. Correct. The code compares numbers, so digits play no role.

**Sides exchanged:** `[4, 2, 1]` in `[3, 4, 5, 1, 2]`. The 4 has size 3. The values 4 agree, then 1 against 2: no. `false`. Correct.

**Chains:** 2000 nodes and 1000 nodes with equal values. Exactly one node has size 1000. If all values agree, the answer is `true`, after one comparison. If the last value of `subRoot` is different, the answer is `false`, also after one comparison. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | "All descendants", repeated values, sizes |
| Example | 2 min | One wrong candidate and one right one |
| Approach 1 | 7 min | Two promises, code, O(m · n) |
| Trace | 3 min | Example 2 |
| Find the improvement | 6 min | A bad input for Approach 1, then the sizes |
| Approach 4 | 5 min | Change the walk, explain why it is linear |
| Trace again | 4 min | The example with sizes, one single node |
| Challenges and follow-ups | the rest, about 15 min | Text search, hashing, many patterns |

**Where the time should go:** into the argument that subtrees of equal size never overlap. The code changes by a few lines, but without this argument it looks like a small trick that does not improve the bound.

**If you get stuck:**

1. Write `same` alone. It is a complete, known problem, and you need it in any case.
2. For the improvement, take a chain of equal values and mark which comparisons were useless. Ask how you could have known that.
3. If the sizes do not come to mind, describe the text version. Say that you need markers and separators, and why.

## 9. Interviewer challenges

### About correctness

#### Why are two methods needed? Can `isSubtree` do the comparison itself?

**What they are testing:** whether you keep "equal here" and "somewhere below" apart.

**How to reason:** try to write it as one method, and look for a match that is torn apart.

**What I say:** "If I check the value and then call `isSubtree` for the two pairs of children, each side is allowed to start anywhere further down. I tried it: for `root = [1, 5, 3, 2]` and `subRoot = [1, 2, 3]`, that code returns `true`. It finds the 2 below the 5 and accepts the gap. Once a match has started, nothing may be skipped. So the comparison needs its own method."

**Nuance:** the wrong version still gives the right result for both examples of the statement. You need a tree with a gap to see the mistake.

#### Is it enough to compare where the root values agree, and return that result?

**What they are testing:** whether you think about repeated values.

**How to reason:** place the value of `subRoot` above the real match.

**What I say:** "Comparing only there is fine, and `same` does that anyway in its first step. But I may not return `false` from there. In `[1, 1]` with `subRoot = [1]`, the top has the right value and the wrong shape. The match is below. So after a failed comparison, the search has to go on."

**Nuance:** if all values in `root` were different, one candidate would be enough. The statement does not say so.

#### In the text version, why does the separator go in front?

**What they are testing:** whether you have a reason for the format, or copied it.

**How to reason:** think about where a match could begin.

**What I say:** "A match may begin at any character. With the comma behind the number, the text of `[12]` is `12,#,#,` and the text of `[2]` is `2,#,#,`. The second is contained in the first, so `[2]` is reported as a subtree of `[12]`. With the comma in front, a match has to begin at a comma, so at the start of a number."

**Nuance:** for comparing two complete trees, a comma behind is enough, because the comparison always starts at the beginning. Searching is the harder requirement.

### About complexity

#### Your comparison is still inside the walk. Why is that not O(m · n)?

**What they are testing:** whether you can count work across all calls, instead of multiplying the worst cases.

**How to reason:** how many nodes can have the right size at most?

**What I say:** "A comparison costs O(n), but it only runs at nodes whose subtree has exactly n nodes. Two of these subtrees can't overlap: if one was inside the other, it would be smaller. So there are at most m / n of them, and m / n times n is m."

**Nuance:** the argument needs "exactly n". With the filter "at least n", the chain to the right needs 2,000,999 calls of `same` instead of 1,999.

#### Would a hash value for each subtree be simpler than the ids?

**What they are testing:** whether you know that equal hashes prove nothing.

**How to reason:** compare what happens when two different trees get the same value.

**What I say:** "It is a little shorter: combine the hashes of both sides with the value, and compare with the hash of `subRoot`. But different trees can have the same hash. So a hit has to be confirmed with `same`. The ids don't have this problem, because the map compares the complete keys."

**Nuance:** with confirmation, the result is always right, and only the time depends on the quality of the hash. Without it, the answer itself may be wrong.

## 10. Follow-up questions the interviewer might ask

**"There are many patterns for the same `root`."**
Number all subtrees of `root` once and keep the map and the ids that occur. For each pattern, look up its keys from the bottom to the top. If a key is unknown, the pattern does not occur. O(m) expected time once, then O(size of the pattern) expected time for each one. O(m) memory.

**"Return all nodes where `subRoot` occurs."**
In Approach 4, remove the condition `!found` and collect every node where `same` says `true`. The bound for the comparisons does not change, because it already counts all nodes with the right size. O(m + n) time.

**"Extra nodes below the match are allowed."**
Then `subRoot` only has to fit at the top of a part. In `same`, an empty place in `subRoot` accepts anything. The size no longer has to be equal, so the filter is gone, and the simple solution takes O(m · n) time.

**"Which subtrees occur more than once in one tree?"**
Give every subtree a number and count how often each number is used. O(m) expected time and O(m) memory.

**"The trees are very deep, with millions of nodes."**
Then the recursion can fill the call stack. Visit the nodes with your own stack so that children come before their parent, and store the sizes in a map or in the nodes. `same` becomes a loop over a queue of pairs. The time stays O(m + n), and the memory moves to the heap, now O(m).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Accepting a match that does not go down to the leaves.** If `same` returns `true` as soon as `subRoot` ends, Example 2 gives `true`.
- **Stopping at the first node with the right value.** Values can repeat.
- **Saying that the text search is linear because it is one library call.** Its worst case is O(m · n) with the simple search that OpenJDK uses.
- **Saying O(m · n) for Approach 4 by multiplying.** Count how many subtrees can have the right size.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Returning the first comparison
> `if (root.val == subRoot.val) return same(root, subRoot);` gives `false` for `[1, 1]` and `[1]`. The match below is never tried.

> [!MISTAKE] A text without markers for missing children
> Example 2 then gives `true`: `4,1,2,` is contained in `3,4,1,2,0,5,`.

- **The separator behind the number:** `[2]` is found in `[12]`.
- **No check for `null` in `isSubtree`:** if there is no match, the walk runs past a leaf. `[1, 2]` with `subRoot = [3]` throws a `NullPointerException`.
- **Starting KMP again from 0** after a failed entry, instead of using the table: for `[1, 1, null, 1]` and `[1, 1]` the result is `false`, although the lower two nodes are a match.
- **Forgetting to reset the fields** `found` and `wantedSize` between two calls on the same object: a `true` from the first call stays.

## 12. Pattern recognition

**The pattern:** a method that walks through a tree and uses another method at each node. The improvement is typical too: let the walk return a number that tells where the expensive method is needed.

**Signals in the problem statement:**

- "Is there a node such that …", where the condition is about everything below the node.
- One tree is searched in another one.
- A cheap property, such as the size or the height, must be equal for a match.

**Related problems in this list:**

- [[nc-same-tree|Same Tree]]: the inner step of this problem.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: a number that is computed from the bottom to the top.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the same improvement, from asking again at every node to one walk.
- [[nc-serialize-deserialize-tree|Serialize and Deserialize Binary Tree]]: the text form, and why it needs markers.
- [[cses-string-matching|String Matching]]: the search of Approach 3 alone.
- [[cses-tree-isomorphism-i|Tree Isomorphism I]]: numbers for subtrees when the order of the children does not count.

**Takeaway:** before you compare two large things, compare a small number that must be equal. Then count how often the large comparison can still happen. That can turn a practical trick into a better bound.

## 13. 60-second revision card

**Key insight:** a match has exactly as many nodes as `subRoot`, and subtrees of equal size never overlap. So comparing only at the right sizes costs O(m) in total.

**Invariant:** `search(node)` returns the number of nodes at and below `node`, and `found` is `true` if one of these subtrees is equal to `subRoot`.

**Complexity:** O(m + n) time in the worst case, O(h) memory for the calls. Comparing at every node costs O(m · n).

**Code skeleton:** here, one method counts both trees. While it counts `subRoot`, the wanted size is 0, which no node has.

```java title="Subtree: compare only where the sizes agree"
class Solution {
    private int wantedSize;
    private boolean found;

    public boolean isSubtree(TreeNode root, TreeNode subRoot) {
        found = false;
        wantedSize = 0;                          // while counting subRoot, no size can match
        wantedSize = search(subRoot, null);
        search(root, subRoot);
        return found;
    }

    private int search(TreeNode node, TreeNode wanted) {
        if (node == null) return 0;
        int size = search(node.left, wanted) + search(node.right, wanted) + 1;
        if (size == wantedSize && !found) found = same(node, wanted);
        return size;
    }

    static boolean same(TreeNode a, TreeNode b) {
        if (a == null || b == null) return a == b;
        return a.val == b.val && same(a.left, b.left) && same(a.right, b.right);
    }
}
```

**Main traps:**

- A subtree contains all descendants, so empty places count.
- A failed comparison does not end the search.
- Keep "equal here" and "somewhere below" in two methods.
- As text: a marker for each missing child, and the separator in front.

**What to say in one breath:** "Checking one start node is the Same Tree problem. Trying all of them is O(m · n). A match must have the same number of nodes, so I compute the sizes from the bottom up and compare only where they agree. Subtrees of equal size can't overlap, so all comparisons together are linear, with only the recursion depth as extra memory."
