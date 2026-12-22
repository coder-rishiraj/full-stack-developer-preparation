---
problemId: nc-binary-tree-level-order-traversal
title: Binary Tree Level Order Traversal
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-level-order-traversal/
difficulty: medium
patterns: [trees, bfs, queue, dfs]
relatedLessons: [a6-bfs, a6-binary-trees, a6-dfs, a5-queue, a6-height-depth]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get `root`, the top node of a binary tree. Return the values of the tree level by level, from top to bottom. Inside a level, the values go from left to right.

The result is a list of lists: one inner list per level. The first one holds only the root. The second one holds the children of the root, the third one their children, and so on.

The examples write a tree in the same order, but as one flat list. There, `null` marks a missing child. The answer contains no `null`.

**Example 1**

- Input: `root = [3, 9, 20, null, null, 15, 7]`
- Output: `[[3], [9, 20], [15, 7]]`
- Why: 9 and 20 are the children of 3. Only 20 has children, 15 and 7. They form the third level.

**Example 2**

- Input: `root = [1]`
- Output: `[[1]]`
- Why: one node, one level.

**Example 3**

- Input: `root = []`
- Output: `[]`
- Why: a tree without nodes has no levels. The answer is an empty list, not a list with an empty list in it.

**What the problem statement guarantees**

- The tree has between 0 and 2,000 nodes.
- −1000 ≤ `Node.val` ≤ 1000. Values may repeat.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Many other tree problems are small changes of this one, so it pays to find the loop on your own. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a tree with four levels. Leave out some children, so that the levels have gaps.
2. Write the answer below it as a list of lists.
3. Set a timer for 25 minutes and talk out loud.
4. Describe any correct method first, even if it looks at some nodes many times.
5. Then ask: when I have one level in front of me, where do I get the next one from?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two nodes that stand next to each other on a level can have different parents, far apart in the tree. No link connects them. But their parents were on the level above. In which order did you read those?

> [!HINT] Hint 2: the kind of tool you need
> Read a level from left to right, and note the children of each node as you go. The first one noted must be the first one read later. Which container returns its elements in the order in which they came in?

> [!HINT] Hint 3: almost the whole plan
> Put the root in a queue. At the start of each round, the queue holds exactly one level. Remember how many nodes that is. Take out exactly that many, write their values into a new list, and put their children in at the back. Then the next level is waiting.

**Check yourself before revealing the walkthrough**

- [ ] The empty tree gives `[]`, and one node gives `[[value]]`
- [ ] My code knows where one level ends and the next one begins
- [ ] It works when the nodes of a level have different parents and there are gaps between them
- [ ] Every level is its own list object
- [ ] I can say how many nodes my container holds at most

## 3. Interview script: understand the problem (≈4 min)

**Me:** I return the values row by row, and each row is a separate list. So I need to know the boundaries of the rows, not only the order. Is that right?

**Interviewer:** Yes. One inner list per level.

**Me:** Let me draw a tree with gaps.

```text
            4                 level 0
          /   \
         2     7              level 1
          \   /
           3 6                level 2
          /
         5                    level 3
```

**Me:** Level 0 is 4. Level 1 is 2 and 7. On level 2, 3 is the right child of 2, and 6 is the left child of 7. So the level is 3, 6, although they have different parents. Level 3 has only 5. The answer is `[[4], [2, 7], [3, 6], [5]]`. No marks for the gaps?

**Interviewer:** No marks. Only the nodes that exist.

**Me:** The hard part is the step from 2 to 7, or from 3 to 6. The links go only downwards, so I can't walk sideways.

**Interviewer:** So how will you do it?

**Me:** I'll get there. First some limits. Can the tree be empty?

**Interviewer:** Yes. Return an empty list.

**Me:** How many nodes, and can the tree be very deep?

**Interviewer:** Up to 2,000 nodes, in any shape.

**Me:** So there can be 2,000 levels with one node each, or a few levels with about a thousand nodes in the last one. I'll check both extremes. Do you care about the order in which the inner lists are filled, or only about the result?

**Interviewer:** Only the result. But tell me if your method could deliver one level at a time.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 2,000 nodes | `root` can be `null`. A method with n² steps takes about 4 × 10^6, which still passes. So the reason to do better is not the time limit. |
| Any shape | Up to 2,000 levels. Recursion would be 2,000 calls deep. The widest level can have up to 999 nodes. |
| −1000 ≤ `Node.val` ≤ 1000 | An `int` is enough. Values can repeat, so a value does not identify a node or its level. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One list per level, without marks for gaps | I must know where a level ends. The gaps need no work. |
| An empty tree gives an empty list | Return `[]`, not `[[]]`. |
| Only the result counts, but one level at a time would be good | A method that finishes a level before it starts the next one has an advantage. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree must be unchanged after the call | Nothing in the task asks for a change. |
| The links form a real tree | Each node has one parent, so I will meet it only once. In a general graph I would need to remember visited nodes. |

### Edge cases I will keep in mind

- The empty tree.
- One node.
- A chain, to the left or to the right: every level has one node.
- Two neighbours on a level with different parents and a gap between them.
- A full tree: the last level holds more than half of all nodes.
- Equal values, and the value limits.

## 4. Think out loud: from first idea to best solution

> "I can compute how many levels there are and collect each level with its own walk from the root. That repeats the top of the tree again and again. One single walk is enough if each node knows its depth: the depth is the index of its list. That's linear. But it jumps between the levels. If I want to finish one level before the next, I use that the next level is made of the children of this one. First with two lists, then with one queue."

In the costs below, n is the number of nodes. h is the **height**: here, the number of levels. (The lesson [[a6-height-depth|Height and Depth]] counts the steps between them, one less.) A tree with all levels full has h ≈ log₂ n. A chain has h = n. w is the largest number of nodes on one level.

### Approach 1: One walk from the root per level (repeats the top of the tree)

#### What I say out loud

> "I find out how many levels there are. Then I collect level 0, level 1, and so on. To collect a level, I walk down from the root the right number of steps and write what I find there. It's correct, but each walk starts at the top again."

#### Intuition

The **depth** of a node is the number of steps from the root to it. All nodes with the same depth form a level.

Both helpers call themselves for the children. This is **recursion** ([[a1-recursion|lesson]]), and it works through promises:

- `height(node)` promises to return the number of levels below and including `node`. The answer for a node is 1 plus the larger answer of its two children.
- `collect(node, stepsDown, level)` promises to append all values that lie exactly `stepsDown` levels below `node`, from left to right. Seen from a child, they are one step nearer.

I may rely on the calls for the children, because their trees are smaller. An empty tree is answered without a further call.

#### Algorithm

1. Compute the height h.
2. For each depth from 0 to h − 1: make a new list and call `collect(root, depth, level)`.
3. `collect`: if the node is `null`, return. If `stepsDown` is 0, add the value and return. Otherwise call it for the left and for the right child with `stepsDown − 1`.

#### Why it is correct

- **The right nodes:** each call goes down one step and subtracts one. So a value is added exactly when its depth is the wanted one.
- **The right order:** the left subtree is searched before the right one. So everything on the left comes first.
- **No level is empty, and none is missing:** the height is the number of levels, and each of them has at least one node.

#### Dry run

The tree from the interview, `[4, 2, 7, null, 3, 6, null, 5]`. The height is 4. The calls include those for missing children.

| Depth | Nodes visited on the way | Calls of `collect` | Level |
|---|---|---|---|
| 0 | none | 1 | `[4]` |
| 1 | 4 | 3 | `[2, 7]` |
| 2 | 4, 2, 7 | 7 | `[3, 6]` |
| 3 | 4, 2, 7, 3, 6 | 11 | `[5]` |

```text
walk for depth 0        1        2        3

                4       4        4        4
                       2 7      2 7      2 7
                                3 6      3 6
                                          5
```

Notice how the same upper part appears in every walk. 22 calls were made for 6 nodes, and 13 more to find the height.

#### Java code

```java title="Approach 1: one walk from the root per level"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<List<Integer>> levelOrder(TreeNode root) {
        List<List<Integer>> levels = new ArrayList<>();
        int height = height(root);
        for (int depth = 0; depth < height; depth++) {
            List<Integer> level = new ArrayList<>();
            collect(root, depth, level);                     // starts at the root every time
            levels.add(level);
        }
        return levels;
    }

    /** The number of levels of this subtree. */
    private static int height(TreeNode node) {
        if (node == null) {
            return 0;
        }
        return 1 + Math.max(height(node.left), height(node.right));
    }

    /** Appends the values that lie exactly stepsDown levels below this node, from left to right. */
    private static void collect(TreeNode node, int stepsDown, List<Integer> level) {
        if (node == null) {
            return;
        }
        if (stepsDown == 0) {
            level.add(node.val);
            return;
        }
        collect(node.left, stepsDown - 1, level);
        collect(node.right, stepsDown - 1, level);
    }
}
```

#### Time complexity

**O(n · h)** in the worst case. There are h walks, and each visits at most all n nodes.

- **A chain of 2,000 nodes:** the walk for depth d passes d + 1 nodes. I counted 4,000,000 calls of `collect`. That is n², a few hundredths of a second by the rough guide of 10^8 simple steps per second.
- **A complete tree of 2,000 nodes** (all levels full, the last one filled from the left): 4,083 calls. Each level is about twice as large as the one above it. So the repeated upper part is small compared with the level itself, and the total is O(n).

#### Space complexity

**O(h) auxiliary space** for the open calls. The result is the output and is not counted. For a chain that is 2,000 nested calls.

#### The bridge to the next approach

> "For a deep tree I walk through the same upper nodes thousands of times. Why? Because each walk looks for only one depth and ignores the others. But the walk for the last level passes every node of the tree. It knows the depth of each one, since it counts the steps. If I put each value into the list of its depth at that moment, one walk fills all lists."

### Approach 2: One walk, with the depth as the index

#### What I say out loud

> "I walk through the tree once and carry the depth along. `levels.get(depth)` is the list for the current node. When I reach a depth for the first time, I create its list. I go left before right, so each list is in the right order."

#### Intuition

A walk that follows one branch to the end before it turns to the next one is called **depth-first search**, DFS ([[a6-dfs|lesson]]). It jumps between the levels, but that does not matter. Each value can go to its own list at any time.

```text
visited    depth    levels afterwards

4          0        [4]
2          1        [4] [2]
3          2        [4] [2] [3]
5          3        [4] [2] [3] [5]
7          1        [4] [2, 7] [3] [5]
6          2        [4] [2, 7] [3, 6] [5]
```

Notice the row for 7. Level 3 is complete already, while level 1 is still missing its second value.

#### Algorithm

1. `levels` is an empty list. Call `collect(root, 0)`.
2. `collect(node, depth)`: if `node` is `null`, return.
3. If `depth == levels.size()`, add a new empty list.
4. Add the value to `levels.get(depth)`. Then call `collect` for the left and the right child with `depth + 1`.

#### Why it is correct

- **The list exists when it is needed.** The walk goes down one step at a time. When it reaches depth d, all depths above have lists. So either the list for d exists, or `depth == levels.size()` holds and it is created now.
- **The order inside a level.** Take two nodes on the same level. Somewhere above, their paths split: one goes left and one goes right. At that point the left side is visited completely before the right side. So the left node is added first.
- **Each node once.** Every node is visited through its only parent.

What the call promises: *when it returns, every value of this subtree has been added to the end of the list of its depth.*

#### Dry run

`[4, 2, 7, null, 3, 6, null, 5]`

| Node | depth | `levels.size()` before | New list? | levels |
|---|---|---|---|---|
| 4 | 0 | 0 | yes | `[[4]]` |
| 2 | 1 | 1 | yes | `[[4], [2]]` |
| 3 | 2 | 2 | yes | `[[4], [2], [3]]` |
| 5 | 3 | 3 | yes | `[[4], [2], [3], [5]]` |
| 7 | 1 | 4 | no | `[[4], [2, 7], [3], [5]]` |
| 6 | 2 | 4 | no | `[[4], [2, 7], [3, 6], [5]]` |

#### Java code

```java title="Approach 2: one walk, with the depth as the index"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<List<Integer>> levelOrder(TreeNode root) {
        List<List<Integer>> levels = new ArrayList<>();
        collect(root, 0, levels);
        return levels;
    }

    /** Adds every value of this subtree to the list of its depth. */
    private static void collect(TreeNode node, int depth, List<List<Integer>> levels) {
        if (node == null) {
            return;
        }
        if (depth == levels.size()) {                        // the first node this deep opens the level
            levels.add(new ArrayList<>());
        }
        levels.get(depth).add(node.val);
        collect(node.left, depth + 1, levels);               // left first keeps each level in order
        collect(node.right, depth + 1, levels);
    }
}
```

#### Time complexity

**O(n)**: one call per node and one per missing child. That is 2n + 1 calls, 4,001 for n = 2,000. `get` on an `ArrayList` takes constant time.

#### Space complexity

**O(h) auxiliary space** for the open calls. For a balanced tree of 2,000 nodes that is 11 levels. For a chain it is 2,000. I ran chains of 2,000 nodes to the left, to the right and in a zigzag, and they finished without an error. For much deeper trees the call stack could overflow. The limit depends on the JVM and its settings.

#### The bridge to the next approach

> "This is linear, and it's a good solution. But it has two properties I don't love. The recursion can be as deep as the tree. And no level is certain to be complete before the whole walk is over: in my example, 7 arrives after 5. You asked about one level at a time. So let me think in levels. If I have all nodes of a level in order, then the next level is their children, in the same order. I don't have to search for it at all."

### Approach 3: Two lists, this level and the next

#### What I say out loud

> "I keep the nodes of the current level in a list. I read it from left to right, write the values, and collect the children in a second list. When I'm through, the second list is the next level. I repeat this until a level is empty."

#### Intuition

The missing sideways links are not needed. The parents were in the right order, so their children come out in the right order too.

```text
current        values       children collected into next

[4]            [4]          4 gives 2, 7            next = [2, 7]
[2, 7]         [2, 7]       2 gives 3, 7 gives 6    next = [3, 6]
[3, 6]         [3, 6]       3 gives 5, 6 gives none next = [5]
[5]            [5]          none                    next = []    stop
```

Notice the second line. 3 and 6 become neighbours in the list, although no link connects them in the tree. That is how the step across the gap works.

Going through a structure level by level is called **breadth-first search**, BFS ([[a6-bfs|lesson]]).

#### Algorithm

1. `current` holds the root, or nothing for an empty tree.
2. While `current` is not empty: make a list `values` and a list `next`.
3. For each node in `current`: add its value to `values`, and add its children, left before right, to `next`.
4. Add `values` to the result. Set `current = next`.

#### Why it is correct

**Invariant:** at the start of round d (counting from 0), `current` holds exactly the nodes of depth d, from left to right.

- **Round 0:** only the root has depth 0.
- **The next round:** every node of depth d + 1 is the child of exactly one node of depth d. So `next` gets all of them, each once. Two children of one parent are added left before right. For two children with different parents, the parents were in order, so the children are too.
- **The end:** an empty level means that no deeper node exists.

#### Dry run

`[4, 2, 7, null, 3, 6, null, 5]`

| Round | `current` | `values` | `next` at the end of the round |
|---|---|---|---|
| 0 | `[4]` | `[4]` | `[2, 7]` |
| 1 | `[2, 7]` | `[2, 7]` | `[3, 6]` |
| 2 | `[3, 6]` | `[3, 6]` | `[5]` |
| 3 | `[5]` | `[5]` | `[]`: stop |

#### Java code

```java title="Approach 3: two lists, this level and the next"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<List<Integer>> levelOrder(TreeNode root) {
        List<List<Integer>> levels = new ArrayList<>();
        List<TreeNode> current = new ArrayList<>();
        if (root != null) {
            current.add(root);
        }
        while (!current.isEmpty()) {
            List<Integer> values = new ArrayList<>();
            List<TreeNode> next = new ArrayList<>();         // the children, from left to right
            for (TreeNode node : current) {
                values.add(node.val);
                if (node.left != null) {
                    next.add(node.left);
                }
                if (node.right != null) {
                    next.add(node.right);
                }
            }
            levels.add(values);
            current = next;
        }
        return levels;
    }
}
```

#### Time complexity

**O(n)**: each node is added to one `next` list and read once from it.

#### Space complexity

**O(w) auxiliary space**: two neighbouring levels at the same time, so at most 2w nodes. For a tree with 2,000 nodes and a last level of 999, I counted 1,499 nodes in both lists together. For a chain it is at most 2.

#### The bridge to the next approach

> "This is good code. One detail is wasteful: a node of the current level stays in memory after I've read it, until the round is over. And I create a new node list for every level. What I do with these lists is always the same: read from the front, add at the back. One queue can do both. I take a node out at the front, and its children go in at the back. Then the only question is where the level ends. At the start of the round, the queue holds this level and nothing else. So I ask for its size once, and take out exactly that many."

### Approach 4: One queue, one level per round (recommended)

#### What I say out loud

> "A queue starts with the root. In each round I read the size of the queue. That's the number of nodes on this level. I remove exactly that many nodes, write their values into a new list, and add their children at the back. After the round, the queue holds exactly the next level."

#### Intuition

A **queue** returns its elements in the order in which they came in: first in, first out ([[a5-queue|lesson]]). While a level is processed, the queue holds two parts:

```text
front                                         back
  | rest of this level | children found so far |

round for level 1, size = 2

start                   2   7
2 out, child 3 in       7 | 3
7 out, child 6 in         | 3   6     two nodes removed: level complete
```

Notice the bar. The queue does not store it anywhere. The code knows its place only by counting: 2 nodes belong to this level, and everything after them belongs to the next. That is why the size must be read before the first child is added.

#### Algorithm

1. If `root` is `null`, return an empty list.
2. Put the root in the queue.
3. While the queue is not empty:
   - `size` = number of nodes in the queue;
   - `size` times: remove a node, add its value to `level`, add its left child and then its right child to the queue, if they exist;
   - add `level` to the result.

#### Why it is correct

**Invariant:** at the start of each round, the queue holds exactly the nodes of one level, from left to right.

- **First round:** the root alone is level 0.
- **During a round:** the first `size` nodes in the queue are this level. Children go to the back, behind all of them. So the `size` removals take exactly this level, in order.
- **After the round:** the level is gone, and what remains are the children of all its nodes. That is the whole next level. It is in order, because the parents were read from left to right, and each added its left child first.
- **The end:** when a level has no children, the queue is empty and the loop stops. Each node enters the queue once.

**The 20-second version to say to the interviewer:**

> "At the start of each round, the queue holds exactly one level, from left to right. I read its size and remove that many nodes. Their children go to the back, so they can't mix with the current level. After the round, only the next level is left, again in the right order. Each node goes in once and out once, so it's O(n) time, and the queue holds at most about half of the nodes."

#### Dry run

`[4, 2, 7, null, 3, 6, null, 5]`. One row per removed node.

| Round | `size` | Removed | Added | Queue afterwards (front left) | `level` |
|---|---|---|---|---|---|
| 0 | 1 | 4 | 2, 7 | `[2, 7]` | `[4]`: complete |
| 1 | 2 | 2 | 3 | `[7, 3]` | `[2]` |
| 1 | 2 | 7 | 6 | `[3, 6]` | `[2, 7]`: complete |
| 2 | 2 | 3 | 5 | `[6, 5]` | `[3]` |
| 2 | 2 | 6 | none | `[5]` | `[3, 6]`: complete |
| 3 | 1 | 5 | none | `[]` | `[5]`: complete |

In the second row, the queue holds 7 and 3, which are on different levels. The counter keeps them apart: one of the two nodes of round 1 is still to come, and that is 7.

#### Java code

```java title="Approach 4: one queue, one level per round (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<List<Integer>> levelOrder(TreeNode root) {
        List<List<Integer>> levels = new ArrayList<>();
        if (root == null) {
            return levels;                                   // an ArrayDeque does not accept null
        }
        Queue<TreeNode> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            int size = queue.size();                         // read once: exactly this level is waiting
            List<Integer> level = new ArrayList<>(size);
            for (int i = 0; i < size; i++) {
                TreeNode node = queue.remove();
                level.add(node.val);
                if (node.left != null) {
                    queue.add(node.left);
                }
                if (node.right != null) {
                    queue.add(node.right);
                }
            }
            levels.add(level);
        }
        return levels;
    }
}
```

#### Time complexity

**O(n)**. The loops are nested, but every step of the inner loop removes one node from the queue. Each node is added once, so there are n steps in total. Adding to and removing from an `ArrayDeque` takes constant time on average over many calls (its array grows now and then).

#### Space complexity

**O(w) auxiliary space**, where w is the size of the widest level. The queue holds the rest of one level and part of the next, so fewer than 2w nodes.

- **A chain:** never more than 1 node, although the tree has 2,000 levels.
- **A full tree with 1,023 nodes:** 512 nodes, the whole last level.
- **In general** at most (n + 1) / 2 nodes: no node in the queue lies below another one, so each has at least one leaf of its own below it or is a leaf. A binary tree with n nodes has at most (n + 1) / 2 leaves. For 2,000 nodes that is 1,000. A complete tree of that size reached it.

So a wide tree is the worst case here, and a chain is the best case. For the recursion of Approach 2 it is the other way round.

## 5. Comparison table

n is the number of nodes, h the number of levels, w the size of the widest level.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One walk per level | O(n) for a complete tree | O(n · h), O(n²) for a chain | O(h) call stack |
| 2. One walk with the depth | O(n) | O(n) | O(h) call stack |
| 3. Two lists | O(n) | O(n) | O(w), two levels at once |
| 4. One queue | O(n) | O(n) | O(w) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One walk per level | Needs no idea beyond "go down d steps" | Repeats the upper levels | As the baseline |
| 2. One walk with the depth | Short; little memory for wide trees | Levels fill up in a mixed order; deep recursion for a chain | When the tree is wide and not deep, or when a DFS is there already |
| 3. Two lists | Very readable; no counting | New lists of nodes for each level | When clarity matters most |
| 4. One queue | One container; level complete after each round; can stop early | The size must be read at the right moment | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is the form that most interviewers expect. It is linear, it has no recursion, and it finishes one level before it starts the next.

**Approach 3 is as good in every way that matters.** If the counting makes you nervous, write that one. Nobody should mark you down for it.

**Approach 2 is a fair second answer.** Mention it when you are asked about memory for wide trees: its stack has 11 levels for a complete tree of 2,000 nodes, while the queue holds up to 1,000 nodes.

**Is it optimal?** In time, yes: the output has n values. For the memory there is no single winner, since w and h are large for opposite shapes.

**Where to stop:** at Approach 4. The follow-ups change what happens inside a round, not the loop.

## 7. Interview script: code it and test it

### What I say while coding

> "First the empty tree. I return the empty result right away. Otherwise I'd add `null` to an `ArrayDeque`, and that throws an exception."

> "The outer loop runs once per level. The first thing in it is `int size = queue.size()`. I store it, because the queue changes inside the inner loop."

> "A new list for every level, created inside the loop. If I reused one list, all levels in the result would be the same object."

> "Inside: remove, write, add left, add right. I check the children for `null` before adding them."

> "I type the variable as `Queue`, not as `Deque`. Then I can't use the wrong end by accident."

### Testing out loud

**Normal case:** `[4, 2, 7, null, 3, 6, null, 5]`, traced in section 4. Result `[[4], [2, 7], [3, 6], [5]]`.

**Empty tree:** returned in the first lines. Result `[]`, without an inner list.

**One node:** `[1]`. Size 1, remove 1, no children. The queue is empty. Result `[[1]]`.

**Chain to the left:** `[1, 2, null, 3]`. Three rounds, each with size 1. Result `[[1], [2], [3]]`.

**Chain to the right:** `[1, null, 2, null, 3]`. The same rounds and the same result. The code does not care on which side a child is, as long as it's there.

**Neighbours with different parents:** `[1, 2, 3, 4, null, null, 5]`. 4 is the left child of 2, and 5 is the right child of 3.

| `size` | Removed | Queue afterwards |
|---|---|---|
| 1 | 1 | `[2, 3]` |
| 2 | 2 | `[3, 4]` |
| 2 | 3 | `[4, 5]` |
| 2 | 4, then 5 | `[]` |

Result `[[1], [2, 3], [4, 5]]`. The two missing children between 4 and 5 leave no trace.

**Full tree:** `[1, 2, 3, 4, 5, 6, 7]`. The sizes are 1, 2 and 4. Before the last round the queue is `[4, 5, 6, 7]`. Result `[[1], [2, 3], [4, 5, 6, 7]]`.

**Equal values:** `[5, 5, 5, 5]`. Sizes 1, 2, 1. Result `[[5], [5, 5], [5]]`. Values are only written, never compared.

**Value limits:** `[-1000, 1000, -1000]`. Result `[[-1000], [1000, -1000]]`. No arithmetic is done with values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | List of lists, no marks for gaps, empty tree, shapes |
| Baseline | 4 min | One walk per level, and why it repeats work |
| One walk with the depth | 4 min | Linear, but the levels fill up in a mixed order |
| From level to level | 5 min | Children in the order of their parents, the queue, the size |
| Code | 7 min | Approach 4, about 20 lines |
| Test | 6 min | A tree with a gap, then empty and one node |
| Challenges | 6 min | The size, the memory for wide and deep trees |
| Follow-ups | 9 min | View from the right, zigzag, smallest depth |

Follow-ups are very common here, so leave time for them. The code should be ready after about 25 minutes.

**If you get stuck:** write the nodes of one level on paper, and below them the next level. Watch your hand: it goes through the parents from left to right. If you can't find the end of a level with one queue, use two lists. You can merge them later, or leave them.

## 9. Interviewer challenges

### About the loop

#### Why do you store the size? Can't you write `i < queue.size()` in the loop?

**What they are testing:** whether you know what changes during the round.

**How to reason:** in each step, one node leaves and up to two come in. Follow the condition for the first few steps.

**What I say:** "The size in the condition would be read again after every step, when children are already in the queue. For my example, the first list would become `[4, 2]`: after 4 is removed, its two children are inside, and i = 1 is still smaller than 2. Levels get mixed. So I read the size once, before anything changes."

**Nuance:** a loop that counts down, `for (int i = queue.size(); i > 0; i--)`, reads the size only in its first part. That is correct and saves a variable.

#### How can you be sure that a level comes out from left to right, even with gaps?

**What they are testing:** whether you can argue across different parents.

**How to reason:** compare two nodes with the same parent, then two with different parents.

**What I say:** "With the same parent, the left child is added first. With different parents, the parent further left is removed first, by the same argument one level higher. So its children are added before those of the other one. At the root there's only one node, so it starts right. A missing child adds nothing, and it doesn't change the order of the others."

**Nuance:** "left" and "right" here refer to the paths from the root. In a drawing, nodes can be placed so that the picture looks different.

### About the choice

#### The recursive version is shorter. Why don't you give that one?

**What they are testing:** whether you compare on facts or by habit.

**How to reason:** both are linear. Compare the memory for each shape, and what is known at which time.

**What I say:** "Both are O(n). The recursion needs memory for the depth, the queue for the width. For a chain of 2,000 nodes that's 2,000 open calls against one queue entry. For a complete tree it's 11 calls against up to 1,000 entries. I prefer the queue because a level is finished when the round ends. I can return early, or hand each level on. With the recursion, the second level may get its last value at the very end."

**Nuance:** the depth of the recursion is also a risk, since the size of the call stack is fixed when the thread starts. The queue lives on the heap.

#### Do you need to mark visited nodes?

**What they are testing:** the difference between a tree and a graph.

**How to reason:** ask in how many ways a node can be reached.

**What I say:** "No. In a tree, each node except the root has exactly one parent, and it's added only by that parent. So it enters the queue once. In a graph, a node can have several neighbours that add it, and there can be cycles. There I need a set of visited nodes, or the loop may never end."

**Nuance:** the same loop on a graph gives the distance from the start, counted in edges. The round number is the distance.

## 10. Follow-up questions the interviewer might ask

**"Return only the last value of each level."**
That is the view from the right side. Keep the loop, and take the value of the node at `i == size - 1`. O(n) time, O(w) space. See [[nc-binary-tree-right-side-view|Binary Tree Right Side View]].

**"Every second level should go from right to left."**
Leave the queue as it is and reverse every second list when it is complete. All reversals together cost O(n). The order in which children are added must not change, or the next level is wrong. O(n) time, O(w) space.

**"Return the levels from the bottom to the top."**
Do the same loop and reverse the outer list at the end. O(n) time. Adding each level at index 0 of an `ArrayList` would move all earlier entries every time, up to O(h²) moves for h levels.

**"Find the depth of the nearest leaf."**
Stop at the first removed node that has no children. All shallower levels are complete at that point, so no nearer leaf exists. O(n) time in the worst case, often much less. O(w) space. A DFS cannot stop at its first leaf.

**"Return the average of each level."**
Add up the values of a round and divide by `size`. Use a `long` for the sum if values and levels can be large. Here the sum of a level is at most 999 × 1000, so an `int` would do. O(n) time, O(w) space.

**"Each node has a list of children."**
Replace the two `add` lines by a loop over the children. O(n) time. The queue can hold up to n − 1 nodes, when all of them are children of the root.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Solving only half of the task.** A queue without the size gives the right order in one flat list. The boundaries of the levels are missing.
- **Saying the queue holds at most one level.** It holds the rest of one level and part of the next. The bound is still O(w), with a factor below 2.
- **Calling BFS memory O(log n) for balanced trees.** That is the recursion. The last level of a full tree has more than half of all nodes, so BFS needs O(n) there.

### Implementation mistakes

> [!MISTAKE] The size is read again in every step
> With `for (int i = 0; i < queue.size(); i++)`, the tree `[4, 2, 7, null, 3, 6, null, 5]` gives `[[4, 2], [7, 3], [6], [5]]`. All values are there and in the right order, but the levels are cut in the wrong places (verified).

- **One list for all levels.** With `level.clear()` instead of a new list, the result holds the same object four times: `[[5], [5], [5], [5]]` (verified).
- **Adding `null`.** `ArrayDeque.add(null)` throws a `NullPointerException`, for a missing child and also for an empty tree. With a `LinkedList` the `null` goes in, and the exception comes later at `node.val` (all verified).
- **A stack by accident.** With `push` and `pop` on a `Deque`, the example gives `[[4], [7, 6], [2], [3], [5]]` (verified).
- **Approach 2 without creating the list.** `levels.get(0)` on the empty list throws an `IndexOutOfBoundsException` at the root (verified).
- **Approach 2 with the right child first.** The levels are right, but each one is in reverse order: `[[4], [7, 2], [6, 3], [5]]` (verified).
- **Returning `[[]]` for the empty tree.** This happens if a list is added before the check. The expected answer is `[]`.

## 12. Pattern recognition

**The pattern:** breadth-first search on a tree, one level per round. The queue holds a level, its size marks the end, and the children form the next level.

**Signals in the problem statement:**

- "Level by level", "row", "depth", "from top to bottom".
- The nearest node with some property, or the smallest number of steps from a start.
- One result per level: a maximum, a sum, the first or the last node.

**Related problems in this list:**

- [[nc-binary-tree-right-side-view|Binary Tree Right Side View]]: the last node of each round.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the number of rounds.
- [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]]: level order with marks for missing children is one way to write a tree as text.
- [[nc-rotting-oranges|Rotting Oranges]]: the same rounds on a grid, with several starting cells.
- [[nc-binary-tree-preorder-traversal|Binary Tree Preorder Traversal]]: a loop of the same form with a stack.

**Takeaway:** the next level is the children of this one, in the same order. A queue keeps that order, and its size at the start of a round tells where the level ends.

## 13. 60-second revision card

**Key insight:** neighbours on a level have no link, but their parents were read in the right order. So the children, added at the back of a queue, are in the right order too.

**Invariant:** at the start of each round, the queue holds exactly one level, from left to right.

**Complexity:** O(n) time, O(w) memory, where w is the widest level: 1 node for a chain, about n/2 for a full tree. The DFS version needs O(h) instead.

**Code skeleton:**

```java title="Level order with a queue, the body of the method" fragment="public List<List<Integer>> levelOrder(TreeNode root)"
List<List<Integer>> levels = new ArrayList<>();
Queue<TreeNode> queue = new ArrayDeque<>();
if (root != null) queue.add(root);
while (!queue.isEmpty()) {
    List<Integer> level = new ArrayList<>();
    for (int left = queue.size(); left > 0; left--) {       // the size is read once per level
        TreeNode node = queue.remove();
        level.add(node.val);
        if (node.left != null) queue.add(node.left);
        if (node.right != null) queue.add(node.right);
    }
    levels.add(level);
}
return levels;
```

**Main traps:**

- Read the size once, before the inner loop.
- A new list for every level.
- Never add `null` to an `ArrayDeque`; the empty tree gives `[]`.

**What to say in one breath:** "The queue starts with the root. Each round, I read its size, remove that many nodes into a new list, and add their children at the back. So the queue always holds exactly one level when a round starts, from left to right. Each node goes in and out once: O(n) time, and memory for the widest level."
