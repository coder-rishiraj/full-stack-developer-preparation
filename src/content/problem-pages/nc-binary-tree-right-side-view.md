---
problemId: nc-binary-tree-right-side-view
title: Binary Tree Right Side View
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-right-side-view/
difficulty: medium
patterns: [trees, bfs, dfs, queue, recursion]
relatedLessons: [a6-tree-views, a6-bfs, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree. Imagine that the tree is drawn on paper, with the root at the top, and that you stand to the right of the drawing. In each row, the node furthest to the right hides all the others. Return the values of the nodes that you can see, from top to bottom.

A tree is written as a list, row by row, with `null` for a missing child. A missing child has no children of its own in the list.

**Example 1**

- Input: `root = [1, 2, 3, null, 5, null, 4]`
- Output: `[1, 3, 4]`
- Why: the rows are `1`, then `2 3`, then `5 4`. The last one of each row is visible.

**Example 2**

- Input: `root = [1, 2, 3, 4, null, null, null, 5]`
- Output: `[1, 3, 4, 5]`
- Why: `4` and `5` are on the left side of the tree. But nothing stands to the right of them in their rows, so you see them.

**Example 3**

- Input: `root = [1, null, 3]`
- Output: `[1, 3]`

**Example 4**

- Input: `root = []`
- Output: `[]`

**What the problem statement guarantees**

- The tree has between 0 and 100 nodes.
- Every value lies between −100 and 100.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It looks like a question about the right edge of the tree, and that first impression is worth testing. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a tree in which the left side reaches further down than the right side.
3. Mark what you see from the right, row by row.
4. Write down a rule for "visible" that needs no picture.
5. Write the code, and run it by hand on your drawing.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How many values does the answer have? Compare that with the number of rows. Which node of a row do you need, and how would you know that you have it?

> [!HINT] Hint 2: the kind of tool you need
> Visit the tree one row at a time, from left to right. A queue does this: take a node out at the front, and put its children in at the back.

> [!HINT] Hint 3: almost the whole plan
> At the start of a row, the queue holds exactly the nodes of that row. Remember how many there are. Take out that many nodes, and add their children, left before right. The last node you take out is the visible one.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `[1, 3, 4, 5]` for Example 2
- [ ] It works for an empty tree
- [ ] I can say what my queue or my call stack holds in the worst case
- [ ] I can explain why the node I pick is the furthest to the right in its row

## 3. Interview script: understand the problem (≈3 min)

**Me:** I'm looking at the tree from the right, and I list what I see from top to bottom. Is it one node per row, always?

**Interviewer:** Yes. One node per level, the one furthest to the right.

**Me:** My first thought was: start at the root and keep going to the right child. Let me test that on a tree with a longer left side before I believe it.

```text
depth 0            5             I see 5
                 /   \
depth 1         2     9          I see 9
               / \     \
depth 2       4   7     1        I see 1
                 /
depth 3         3                I see 3, from the left subtree
```

**Me:** Following the right children gives 5, 9, 1, and then it ends. But there is a fourth row. The 3 hangs on the left side, and nothing is to the right of it. So I see it too?

**Interviewer:** You do. The answer is 5, 9, 1, 3.

**Me:** Good, then the rule is about rows, not about the right edge. And it's not enough to turn left when there is no right child. Below 1 there is no child at all, and the answer goes on in a completely different branch.

**Interviewer:** Right.

**Me:** Can the tree be empty?

**Interviewer:** It can. Then return an empty list.

**Me:** Can values repeat?

**Interviewer:** Yes. Don't rely on them being different.

**Me:** Then I'll go by position and never by value. I return values, not nodes?

**Interviewer:** The values, as a list.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | The root may be `null`, so I must check it first. With 100 nodes, any method that visits each node once finishes at once. The choice between methods is about clarity and memory. |
| −100 ≤ `Node.val` ≤ 100 | The values play no role in the decision. No value is free to serve as a marker for "nothing seen yet" unless it lies outside this range. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| One node per level, the one furthest to the right | The answer has as many values as the tree has levels. |
| A node of the left subtree can be visible | I may not skip the left subtree, even if the root has a right child. |
| Values can repeat | I decide by position in the row. |
| An empty tree gives an empty list | An empty list, not `null`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree should not be changed | The task only reads. The caller may still need the tree. |
| "Furthest to the right" means the last one in the row, read from left to right | On paper, branches could overlap. The row order has no such problem, and it matches all four examples. |

### Edge cases I will keep in mind

- An empty tree.
- One node.
- Only left children: every node is visible.
- A left branch that reaches further down than the right one.
- Equal values in one row and in different rows.

## 4. Think out loud: from first idea to best solution

> "The answer is the last node of each row. The direct way: collect all rows, then take the last value of each. That stores every value, although I need one per row. So I keep the row-by-row walk and write down only the last node. There is also a way without rows: a depth-first walk that goes right first. The first node it meets at a new depth is the visible one. All three visit each node once. They differ in what they keep in memory."

One idea does not make it onto this list: following the right children from the root. It gives `[5, 9, 1]` for the tree above and misses the 3. It is wrong, not slow, so it is no step on the way.

### Approach 1: Collect all levels, then take the last value of each

#### What I say out loud

> "I know how to read a tree row by row: with a queue. I build the list of rows first. Then the answer is the last value of each row. It keeps more than I need, but each half is easy to check."

#### Intuition

A row of the tree is called a **level**. All nodes of a level have the same **depth**, which is the number of steps from the root.

Visiting a tree level by level is called **[[a6-bfs|breadth-first search]]**, or BFS. It uses a queue: a line where you join at the back and leave at the front. Each node that leaves puts its children at the back. So all nodes of one level leave before any node of the next level does.

How do you know where a level ends? At the moment when a level starts, the queue holds that level and nothing else. So its size at that moment is the number of nodes to take out.

```text
queue [2, 9]          level 1 starts, size = 2
take out 2            queue [9, 4, 7]       4 and 7 already wait
take out 9            queue [4, 7, 1]       two taken: level 1 ends
```

Notice the middle line. The queue mixes two levels there. That is why the size must be read before the first node leaves.

#### Algorithm

1. If the root is `null`, return an empty list.
2. Put the root into a queue.
3. While the queue is not empty:
   - read its size;
   - take out that many nodes, collect their values in a new list, and add their children to the queue, left before right;
   - add the list to `levels`.
4. For each list in `levels`, put its last value into the answer.

#### Why it is correct

**Claim:** when round d of the outer loop starts, the queue holds exactly the nodes of depth d, from left to right. Here d counts from 0.

- **Start:** the queue holds the root, the only node of depth 0.
- **One round:** the round takes out all nodes of depth d and adds all their children. Those are all nodes of depth d + 1. They stay in left-to-right order, because the parents leave in that order and each parent adds its left child first.

So every list in `levels` is one row from left to right, and its last value is the visible one. No row is missed, since the loop goes on as long as a row has nodes.

#### Dry run

The tree from the interview: `[5, 2, 9, 4, 7, null, 1, null, null, 3]`.

| Round | Queue at the start | size | Values collected | Queue at the end |
|---|---|---|---|---|
| 0 | 5 | 1 | [5] | 2, 9 |
| 1 | 2, 9 | 2 | [2, 9] | 4, 7, 1 |
| 2 | 4, 7, 1 | 3 | [4, 7, 1] | 3 |
| 3 | 3 | 1 | [3] | empty: stop |

`levels` is `[[5], [2, 9], [4, 7, 1], [3]]`. The last values are 5, 9, 1, 3.

#### Java code

```java title="Approach 1: collect all levels, then take the last value of each"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public List<Integer> rightSideView(TreeNode root) {
        List<Integer> view = new ArrayList<>();
        for (List<Integer> level : levels(root)) {
            view.add(level.get(level.size() - 1));      // a level always has a node
        }
        return view;
    }

    private static List<List<Integer>> levels(TreeNode root) {
        List<List<Integer>> levels = new ArrayList<>();
        if (root == null) {
            return levels;
        }
        Queue<TreeNode> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            int size = queue.size();                    // the number of nodes on this level
            List<Integer> level = new ArrayList<>();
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

**O(n)**, where n is the number of nodes. Each node enters the queue once and leaves it once. The inner loop looks nested, but over all rounds it runs n times in total. Reading the last value of each level adds at most n steps.

#### Space complexity

**O(n) auxiliary space**: `levels` holds all n values. The queue comes on top, but it never holds more than n nodes.

#### The bridge to the next approach

> "`levels` keeps every value, and at the end I read one per level. For a level of 50 nodes I store 50 values and throw 49 away. But I know during the walk which node is the last one: the one with index `size - 1`. So I can write it into the answer right away and never build the lists."

### Approach 2: Level by level, keep only the last node (recommended)

#### What I say out loud

> "The same walk with a queue. At the start of a level I read the size. While I take out the nodes, I count. When the counter is at `size - 1`, this node is the last of its level, so its value goes into the answer. Nothing else is stored."

#### Intuition

The queue delivers each level from left to right. The visible node is the last one of its level. Its position is known before the level starts: `size - 1`.

```text
level 2:   queue at the start  [4, 7, 1]     size = 3

           i = 0     i = 1     i = 2 = size - 1
             4         7         1  ->  add 1 to the answer
```

The levels are the same as before. Only the memory for the finished levels is gone.

#### Algorithm

1. If the root is `null`, return an empty list.
2. Put the root into a queue.
3. While the queue is not empty, read its size. Then, for `i` from 0 to `size - 1`:
   - take out a node;
   - if `i == size - 1`, add its value to the answer;
   - add its left child, then its right child, if they exist.

#### Why it is correct

The queue works as in Approach 1: at the start of round d it holds the nodes of depth d from left to right.

- **Only visible nodes:** a value is added for `i == size - 1` only. That is the last node of a level, and nothing stands to the right of it.
- **No visible node is missed:** each level has at least one node, so it has exactly one round and exactly one node with `i == size - 1`.
- **The order:** the rounds go from top to bottom, so the values do too.

**Invariant:** before round d, the answer holds the visible values of depths 0 to d − 1, and the queue holds depth d from left to right.

**The 20-second version to say to the interviewer:**

> "At the start of each round, the queue holds one complete level from left to right. I read its size, take out exactly that many nodes, and add their children, left before right. So the next level is again complete and in order. The last node of the round is the one furthest to the right, so I record it. Each node enters and leaves the queue once: O(n) time. The queue holds at most two neighbouring levels in part, so the memory is O(w), where w is the largest width."

#### Dry run

The same tree. One row per node, in the order in which the nodes leave the queue.

| Round | size | i | Node | Queue afterwards | Last of its level? | Answer |
|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 5 | 2, 9 | yes | 5 |
| 1 | 2 | 0 | 2 | 9, 4, 7 | no | 5 |
| 1 | 2 | 1 | 9 | 4, 7, 1 | yes | 5, 9 |
| 2 | 3 | 0 | 4 | 7, 1 | no | 5, 9 |
| 2 | 3 | 1 | 7 | 1, 3 | no | 5, 9 |
| 2 | 3 | 2 | 1 | 3 | yes | 5, 9, 1 |
| 3 | 1 | 0 | 3 | empty | yes | 5, 9, 1, 3 |

Look at the row for node 7. Its child 3 joins the queue behind 1. When 1 leaves, the level is finished, and 3 is alone on the next one. That is how a node of the left subtree becomes visible.

#### Java code

```java title="Approach 2: level by level, keep only the last node (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public List<Integer> rightSideView(TreeNode root) {
        List<Integer> view = new ArrayList<>();
        if (root == null) {
            return view;
        }
        Queue<TreeNode> queue = new ArrayDeque<>();
        queue.add(root);
        while (!queue.isEmpty()) {
            int size = queue.size();                    // read it before the children join
            for (int i = 0; i < size; i++) {
                TreeNode node = queue.remove();
                if (i == size - 1) {
                    view.add(node.val);                 // the last node of this level
                }
                if (node.left != null) {
                    queue.add(node.left);
                }
                if (node.right != null) {
                    queue.add(node.right);
                }
            }
        }
        return view;
    }
}
```

#### Time complexity

**O(n)**. Each node is added once and removed once, with a constant amount of work. With at most 100 nodes this is a few hundred steps, far below any limit.

#### Space complexity

**O(w) auxiliary space**, where w is the largest number of nodes on one level. While a level is being read, the queue holds the rest of it and the children found so far. That is at most two levels, so at most 2w nodes. The answer has one value per level. It is the output and is not counted.

How large is w? That depends on the shape:

| Shape with 100 nodes | Largest queue |
|---|---|
| Chain (each node has one child) | 1 |
| Tree filled level by level | 50 |

In a tree whose levels are all full, the last level holds about half of all nodes. So the worst case is O(n), the same bound as in Approach 1. But the typical amount is smaller, and the finished levels are gone.

#### The bridge to the next approach

> "The queue is small for a thin tree and large for a wide one. Is there a walk with the opposite behaviour? A depth-first walk keeps only the path from the root to the current node. It doesn't go level by level, so I can't ask for the last node of a level. But I can choose which side it visits first. If it goes right first, then the first node it reaches at a depth should be the visible one. Let me check that."

### Approach 3: Depth first, right child first

#### What I say out loud

> "I walk the tree with recursion and pass the depth down. The right child comes before the left one. If I reach a depth for the first time, this node is the one furthest to the right, so I add it. I can see whether the depth is new from the size of the answer: it has one value for each depth seen so far."

#### Intuition

Following one branch down to its end before trying the next is called **[[a6-dfs|depth-first search]]**, or DFS. With **[[a1-recursion|recursion]]**, it takes a few lines.

What does the call `visit(node, depth, view)` promise? *When it returns, `view` covers every depth that occurs in this subtree. And it has not changed what was there before.* A call for a child keeps the same promise for a smaller subtree, so the parent may rely on it. An empty subtree has nothing to add, and that is where the recursion ends.

The answer list does two jobs. It holds the values, and its size says how deep we have been. If the answer has 3 values, depths 0, 1 and 2 are done. So a node at depth 3 is the first one there.

```mermaid title="The order of the visits, right before left"
flowchart TD
    A["1st: node 5, depth 0, add"] --> D["4th: node 2, depth 1, taken"]
    A --> B["2nd: node 9, depth 1, add"]
    B --> C["3rd: node 1, depth 2, add"]
    D --> G["7th: node 4, depth 2, taken"]
    D --> E["5th: node 7, depth 2, taken"]
    E --> F["6th: node 3, depth 3, add"]
```

The picture shows the tree as it is drawn, with left children on the left. Read the numbers: the walk takes the whole right side first. Node 1 has no children, node 3 is the left child of 7. Node 3 is visited late, but no earlier node had depth 3. So it is added.

#### Algorithm

1. `visit(node, depth, view)`: if the node is `null`, return.
2. If `depth == view.size()`, add the node's value.
3. Visit the right child with `depth + 1`.
4. Visit the left child with `depth + 1`.
5. Start with the root and depth 0.

#### Why it is correct

**Claim:** of all nodes at one depth, the walk reaches the one furthest to the right first.

Take two nodes a and b at the same depth, with b to the right of a. Go up from both until their paths meet. At that node, a lies in the left subtree and b in the right one. The walk finishes the right subtree before it starts the left one. So b is visited before a. This holds for every pair, so the node furthest to the right comes first.

**Why the size tells whether a depth is new:** the walk goes down one step at a time. Before it can reach depth d, it has visited an ancestor at each depth above. So the depths are added in the order 0, 1, 2, … without a gap, and the answer has d values exactly when depth d is next.

#### Dry run

The same tree. "Size" is the size of the answer before the visit.

| Visit | Node | depth | Size | New depth? | Answer |
|---|---|---|---|---|---|
| 1 | 5 | 0 | 0 | yes, add 5 | 5 |
| 2 | 9 | 1 | 1 | yes, add 9 | 5, 9 |
| 3 | 1 | 2 | 2 | yes, add 1 | 5, 9, 1 |
| 4 | 2 | 1 | 3 | no | 5, 9, 1 |
| 5 | 7 | 2 | 3 | no | 5, 9, 1 |
| 6 | 3 | 3 | 3 | yes, add 3 | 5, 9, 1, 3 |
| 7 | 4 | 2 | 4 | no | 5, 9, 1, 3 |

There is no step that takes something back. The answer only grows, and `depth` belongs to each call, so the caller still has its own value after a call returns:

```text
visit(5, 0)
  visit(9, 1)
    visit(1, 2)        returns; the caller still has depth 1
  visit(2, 1)          a sibling of 9: again depth 1, not 3
    visit(7, 2)
      visit(3, 3)
    visit(4, 2)
```

The calls for missing children are left out here. With them, there are 15 calls: 7 for the nodes and 8 for `null`.

#### Java code

```java title="Approach 3: depth first, right child first"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public List<Integer> rightSideView(TreeNode root) {
        List<Integer> view = new ArrayList<>();
        visit(root, 0, view);
        return view;
    }

    /** Makes sure that view has a value for every depth of this subtree. */
    private static void visit(TreeNode node, int depth, List<Integer> view) {
        if (node == null) {
            return;
        }
        if (depth == view.size()) {
            view.add(node.val);                         // the first node at this depth
        }
        visit(node.right, depth + 1, view);             // right before left
        visit(node.left, depth + 1, view);
    }
}
```

#### Time complexity

**O(n)**. There is one call for each node and one for each missing child. A tree with n nodes has n + 1 missing children, so that makes 2n + 1 calls: 201 for 100 nodes. The walk may not stop early after the right side, because a deeper level can hide in the last branch.

#### Space complexity

**O(h) auxiliary space** for the call stack, where h is the height, counted here as the number of levels. Again the shape decides:

| Shape with 100 nodes | Nodes on the deepest path | Largest queue in Approach 2 |
|---|---|---|
| Chain | 100 | 1 |
| Tree filled level by level | 7 | 50 |

So the two approaches are opposites. In the worst case both need O(n). The tests run this code on chains of 100 nodes to the left, to the right and in a zigzag. That is the deepest tree the constraints allow, and it is a small depth for Java.

## 5. Comparison table

n = number of nodes, w = largest number of nodes on one level, h = number of levels. Nothing depends on chance, so expected and worst-case time are the same. The answer itself is not counted as extra space.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Collect all levels | O(n) | O(n) | O(n) |
| 2. Level by level, keep only the last node | O(n) | O(n) | O(w), at most O(n) |
| 3. Depth first, right child first | O(n) | O(n) | O(h), at most O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Collect all levels | Two easy halves; the levels can be printed for checking | Stores all values and uses one per level | If you already have a method that returns the levels |
| 2. Level by level, keep only the last node | Follows the definition word for word; no recursion | The queue is large for a wide tree | The answer |
| 3. Depth first, right child first | Shortest code; little memory for a bushy tree | The reason for "first means rightmost" must be explained; deep trees need a deep call stack | If the trees are bushy, or as the second solution when asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. "The last node of each level" is the problem itself, so the code needs almost no proof. It also has no risk with deep trees.

**Is it optimal?** In time, yes. In the worst case, every correct algorithm must look at every node. A leaf that was not looked at might have a child on a new, deeper level, and that child would be visible. So Ω(n) is a lower bound for the worst case.

**In memory, there is no winner between 2 and 3.** For a bushy tree, w is about n/2 and h is about log₂ n, so the depth-first walk needs less. For a chain it is the other way round. If you know that your trees are balanced, Approach 3 is the better choice in practice.

**When Approach 1 is good enough:** always, with at most 100 nodes. But the step to Approach 2 makes the code shorter, so take it.

**When to stop:** after Approach 2 is traced on a tree with a deep left branch. Offer Approach 3 in two sentences. There are walks that need O(1) extra memory by changing links in the tree for a while, but they are far more code than this problem calls for.

## 7. Interview script: code it and test it

### What I say while coding

> "The answer list first. Then the empty tree: I return the empty list. I do it here because `ArrayDeque` doesn't accept `null`."

> "The queue starts with the root. While it isn't empty, there's another level."

> "I store the size in a variable now, before the loop. Inside the loop the queue grows, so I can't use `queue.size()` as the limit."

> "I take a node out. If `i` is `size - 1`, it's the last one of this level, and I add its value."

> "Then the children, left first, and only if they exist. The order matters: it keeps the next level sorted from left to right."

### Testing out loud

**Normal case:** `[5, 2, 9, 4, 7, null, 1, null, null, 3]`. The levels start with the queues 5, then 2 9, then 4 7 1, then 3. The last nodes are 5, 9, 1, 3. Correct.

**Left branch deeper than the right:** that is the same tree. The last level holds 3 alone. It is the left child of 7, which is in the left subtree of the root. It is still found. Example 2 shows the same: `[1, 2, 3, 4, null, null, null, 5]` gives `[1, 3, 4, 5]`. Correct.

**Empty tree:** `[]`. The root is `null`, so the empty list is returned before the queue exists. Correct.

**One node:** `[7]`. Size is 1, and `i = 0` equals `size - 1`. The answer is `[7]`. No children are added, and the loop ends. Correct.

**Only left children:** `[1, 2, null, 3]`. Three rounds, each with size 1. Each node is the first and the last of its level. The answer is `[1, 2, 3]`. Correct.

**Equal values:** `[1, 1, 1, 1]`. The levels have 1, 2 and 1 nodes. One value per level gives `[1, 1, 1]`. The code never compares values, so repeated ones cannot confuse it. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | One node per level, empty tree |
| Draw a tree with a deep left branch | 2–3 min | Show that following right children fails |
| Plan | 4 min | Levels with a queue, then keep only the last node |
| Code | 6–7 min | The queue loop with the size read first |
| Trace | 5 min | The drawing, one node, empty tree |
| Second solution and memory | 6 min | Depth first with right before left; width against height |
| Challenges and follow-ups | the rest, about 15 min | Left view, top view, a very wide tree |

**Where the time should go:** the drawing at the start. It takes two minutes, and it stops you from coding the wrong rule. The code itself is short, so there is time for the second solution.

**If you get stuck:**

1. Forget the view. Print the tree row by row. From there, the answer is the last value of each row.
2. If you can't tell where a row ends, look at the queue in the moment before the first node of the row leaves. What is in it?
3. If the queue does not come to mind, use recursion and pass the depth down. Put each value into a list for its depth. That also gives you the rows.
4. If your first idea was the chain of right children, say so, and show the tree that breaks it. Finding your own mistake is a good sign, not a bad one.

## 9. Interviewer challenges

### About correctness

#### Why isn't it enough to follow the right children, and to go left when there is no right child?

**What they are testing:** whether you test a rule against a tree that you chose to break it.

**How to reason:** the rule follows one single path. Look for a tree where the visible nodes do not lie on one path.

**What I say:** "In my drawing, the visible nodes are 5, 9, 1 and 3. The 1 is in the right subtree, and the 3 is in the left one. No single path from the root contains both. Any method that follows one path stops at 1 and returns 5, 9, 1. So I need a walk that visits every level."

**Nuance:** Examples 1 and 3 come out right even with only the right children. Example 2 is the one that shows the mistake.

#### In the depth-first version, what happens if you visit the left child first?

**What they are testing:** whether you know which line carries the correctness.

**How to reason:** the condition records the first node at each depth. Ask which node comes first now.

**What I say:** "Then I get the view from the left: 5, 2, 4, 3 for my tree. The first node at each depth is now the one furthest to the left. I could keep the left-first order if I overwrite instead: each node writes its value to the place for its depth, and the last one wins. That's the right view again."

**Nuance:** with an only-left chain both orders give the same answer, so such a test does not find the mistake. Use a tree with two nodes on one level.

### About complexity

#### Which of your two solutions needs less memory?

**What they are testing:** whether you avoid a general answer to a question that depends on the shape.

**How to reason:** take two extreme trees with the same number of nodes, and count for both.

**What I say:** "It depends on the shape. With 100 nodes filled level by level, my queue holds up to 50 nodes, and the recursion is 7 nodes deep. In a chain, the queue holds one node, and the recursion is 100 deep. In the worst case both are O(n). So for balanced trees I'd take the recursion, and for unknown shapes the queue."

**Nuance:** the two kinds of memory are also different. A queue lives on the heap. A deep recursion uses the thread's call stack, which has a limit that depends on the JVM's settings. With at most 100 levels this plays no role here.

#### Two nested loops: why isn't it O(n²)?

**What they are testing:** whether you count work instead of loops.

**How to reason:** count how often the inner body runs in total.

**What I say:** "Each run of the inner body takes one node out of the queue. A node is added only once, by its parent. So the body runs n times over the whole program, no matter how the nodes are spread over the levels. That's O(n)."

**Nuance:** the same argument works for every level-by-level walk on a tree. In a graph, a node can be reached from several others, and you need a set of visited nodes to keep it true.

## 10. Follow-up questions the interviewer might ask

**"Return the view from the left."**
Record the node with `i == 0` instead of `i == size - 1`. In the depth-first version, visit left before right. O(n) time, O(w) or O(h) space.

**"Return both views in one walk."**
On each level, record the node with `i == 0` and the node with `i == size - 1`. A level with one node gives the same value twice, so agree on what to do then. O(n) time, O(w) space.

**"Now look at the tree from above."**
Then each column has one visible node, the highest one. Give the root column 0, a left child column − 1, and a right child column + 1. Walk level by level and keep the first node of each column. The lesson on [[a6-tree-views|tree views]] shows why a plain depth-first walk goes wrong there. O(n) expected time with a hash map from column to value, O(n) space.

**"The tree has any number of children per node."**
Nothing changes in the idea. Add all children from left to right, and record the last node of the level. O(n) time, O(w) space.

**"Nodes are added all the time, and the view is asked for often."**
Store the visible node for each depth, together with its position in the row. A new leaf at depth d is compared with the stored node at depth d only. To compare positions, compare the two paths from the root: at the first difference, the path that goes right wins. That costs O(h) per new node, and reading the view costs O(h). Deleting nodes is harder, because the next node of the row must be known.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **"The right view is the chain of right children."** It is the last node of each level. The two are the same only if the right side reaches the deepest level through right children.
- **Skipping the left subtree when a right one exists.** The left one can be deeper.
- **Stopping the depth-first walk when the right side is finished.** The last branch can still hold a new depth.
- **Calling the queue O(log n) for a balanced tree.** The height is about log n. The width is about n/2.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Using `queue.size()` as the loop limit
> With `for (int i = 0; i < queue.size(); i++)` and the test `i == queue.size() - 1`, the limit moves while children join. The tree from the dry run gives `[1]` instead of `[5, 9, 1, 3]`, and Example 1 gives `[3]`.

> [!MISTAKE] Following only the right children
> Example 2 gives `[1, 3]` instead of `[1, 3, 4, 5]`. Going left where no right child exists does not repair it: the result is again `[1, 3]`, because node 3 is a leaf.

- **Adding the right child first, but still recording the last node.** Each level is then in reverse order, and you get the left view: `[5, 2, 4, 3]`. Right first works if you record the node with `i == 0`.
- **Left first in the depth-first version.** The same wrong answer, `[5, 2, 4, 3]`.
- **Overwriting in the right-first version.** If each node writes its value to the place for its depth, the last visit wins. That is the node furthest to the left: `[5, 2, 4, 3]` again.
- **Adding children without a `null` check.** `ArrayDeque` throws a `NullPointerException` for `null`. Its documentation says that it does not allow null elements.

## 12. Pattern recognition

**The pattern:** one answer per level of a tree. Walk level by level and pick the node you need, or walk depth first and use the depth as an index.

**Signals in the problem statement:**

- "From top to bottom", "each level", "each row", "at depth d".
- A picture of the tree and a question about what is visible.
- The answer has one entry per level.

**Related problems in this list:**

- [[nc-binary-tree-level-order-traversal|Binary Tree Level Order Traversal]]: returns all levels. It is the first half of Approach 1.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the length of this answer is that depth.
- [[nc-binary-tree-preorder-traversal|Binary Tree Preorder Traversal]]: the depth-first order that Approach 3 mirrors.
- [[nc-count-good-nodes-in-tree|Count Good Nodes In Tree]]: another walk that passes a value down with each call, there the largest value on the path.

**Takeaway:** if a question asks for one node per level, define its place in the level first. Then choose the walk that meets it at a moment you can recognise: last in a queue round, or first at a new depth.

## 13. 60-second revision card

**Key insight:** the visible nodes are the last nodes of the levels. They do not have to lie on one path.

**Invariant:** at the start of a round, the queue holds exactly one level, from left to right.

**Complexity:** O(n) time. O(w) memory for the queue, about n/2 for a full tree and 1 for a chain. The depth-first version needs O(h).

**Code skeleton:**

```java title="Right side view, the body of the method" fragment="public List<Integer> rightSideView(TreeNode root)"
List<Integer> view = new ArrayList<>();
Queue<TreeNode> queue = new ArrayDeque<>();
if (root != null) queue.add(root);
while (!queue.isEmpty()) {
    int size = queue.size();                 // one level
    for (int i = 0; i < size; i++) {
        TreeNode node = queue.remove();
        if (i == size - 1) view.add(node.val);
        if (node.left != null) queue.add(node.left);
        if (node.right != null) queue.add(node.right);
    }
}
return view;
```

**Main traps:**

- Following right children misses a deeper left branch.
- Read the size before the loop.
- Left child before right child, and record the last node.
- The empty tree gives an empty list.

**What to say in one breath:** "The visible node of each level is its last one. I walk level by level with a queue. At the start of a level I read the queue's size, take out that many nodes, add their children from left to right, and record the last node. Each node is handled once: O(n) time, and the queue holds at most about two levels."
