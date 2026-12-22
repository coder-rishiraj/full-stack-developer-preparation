---
problemId: nc-binary-tree-max-path-sum
title: Binary Tree Max Path Sum
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-maximum-path-sum/
difficulty: hard
patterns: [trees, recursion, depth-first-search, dynamic-programming]
relatedLessons: [a6-path-problems, a6-diameter, a11-tree-dp, a6-dfs, a1-recursion]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get the root of a binary tree. Every node holds a number, which may be negative.

A **path** is a sequence of nodes in which neighbours are connected in the tree. A path may start at any node and end at any node. It may go up to a parent and down to a child, but it may not use a node twice. A single node is a path too.

The sum of a path is the sum of the numbers in its nodes. Return the largest sum of any path. The path must contain at least one node.

**Example 1**

- Input: `root = [1, 2, 3]`
- Output: `6`
- Why: the path 2 – 1 – 3 uses all nodes: 2 + 1 + 3 = 6.

**Example 2**

- Input: `root = [-10, 9, 20, null, null, 15, 7]`
- Output: `42`
- Why: the path 15 – 20 – 7 gives 42. Going on through the root would cost 10. The path 9 – (−10) – 20 – 15 gives only 34.

The input lists the tree level by level, from left to right. `null` marks a missing child.

**What the problem statement guarantees**

- The tree has between 1 and 3 × 10^4 nodes.
- Every value is between −1000 and 1000.
- The path must not be empty, and it need not pass through the root.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The final code is about ten lines long. The hard part is to separate two questions that look the same. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw a tree with seven nodes and some negative numbers. Find the best path by eye.
3. Draw that path a second time, as a mountain: how does it start, where is it highest, how does it end?
4. Write down a method that is slow but certainly right.
5. Before you call your code finished, run it by hand on a tree with only negative numbers.

> [!HINT] Hint 1: a small nudge
> Every path has one node that is closest to the root. Suppose you know that node. What do the parts of the path on its left and on its right look like?

> [!HINT] Hint 2: the kind of tool you need
> Below its highest node, a path only goes down. So for each node you need one number: the largest sum of a path that starts at this node and only goes down. A node can compute it from the numbers of its two children.

> [!HINT] Hint 3: almost the whole plan
> Visit the children first. Each call returns what its subtree can add to a path from above: its value plus the better of the two children's results, or 0 if that is negative. On the way, compute value + left + right at each node, and keep the largest of these sums. Start that maximum with a number below −1000, not with 0.

**Check yourself before revealing the walkthrough**

- [ ] `[-3]` gives −3, and `[-5, -2, -8]` gives −2
- [ ] `[2, -1, -2]` gives 2: both sides are left out
- [ ] `[1, 2, null, 3, 4]` gives 9, not 10
- [ ] I can say how often my code visits a node in a chain

## 3. Interview script: understand the problem (≈4 min)

**Me:** I look for a path with the largest sum. Let me make sure I have the right idea of a path. Does it have to start at the root?

**Interviewer:** No. It can start and end anywhere.

**Me:** Does it have to end at a leaf?

**Interviewer:** No.

**Me:** And it may go up and down again, for example from a left child over the parent to the right child?

**Interviewer:** Yes. But no node twice.

**Me:** So it can't branch either. From a node it can't go to the parent and to both children, because then it would have to come back through the node. The values can be negative, I see. What if all of them are negative? Is the empty path allowed, with sum 0?

**Interviewer:** The path needs at least one node. So the answer can be negative.

**Me:** Then the answer for a single node −3 is −3. That's a trap for my starting value. Let me find a path by hand.

```text
              -3
            /    \
         -4        6
         /        / \
        3        5   4
```

**Me:** The nodes 5, 6 and 4 give 15. Could I go on to the root? From 6 upwards I'd have to give up either 5 or 4, since the path can't use both and the parent. 5 + 6 − 3 is 8, that's worse. And the left side: 3 − 4 is −1. It never helps. So the answer is 15.

**Interviewer:** What did you notice while you did that?

**Me:** Two things. At node 6 the best finished path was 15, but the best thing that 6 could offer to its parent was only 11. And at node −4 the best offer was −1, which the parent should refuse.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 3 × 10^4 nodes | The root is never `null`. There are about 4.5 × 10^8 pairs of nodes, so trying all pairs takes too long. A chain can be 3 × 10^4 nodes deep, which matters for a recursion. |
| −1000 ≤ `Node.val` ≤ 1000 | Longer is not always better. The sum of all nodes is at most 3 × 10^7 in size, so an `int` is enough. |
| The path is not empty | The answer can be negative. The maximum must not start at 0. |
| The path need not pass through the root | Every node can be the highest point. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A path may end at any node, not only at leaves | A part of the tree that does not help can be left out. |
| No node twice, so no branches | A node that passes a path up to its parent can use only one of its children. |
| A single node is a path | Every value itself is a candidate. For all-negative trees the answer is the largest value. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the sum is needed | The path itself is a follow-up. |
| The tree should not be changed | Writing results into `val` would save memory, but it destroys the caller's data. |

### Edge cases I will keep in mind

- One node, negative: `[-3]`.
- All values negative: `[-5, -2, -8]`.
- A good root with two bad sides: `[2, -1, -2]`.
- A bad node between two good ones that is worth crossing: `[2, -1, null, 4]`.
- A good node behind one that is too bad: `[1, -5, null, 10]`.
- A chain of 3 × 10^4 nodes.

## 4. Think out loud: from first idea to best solution

> "A path is fixed by its two ends, so I can try all pairs. That is quadratic and too slow here. Then I use the shape of a path. It has one highest node, and from there it goes down on at most two sides. So for each highest node I need the best way down on the left and on the right. Computing these again and again is the next waste. And then one walk from the bottom to the top is enough."

### Approach 1: Try every start and every end (too slow)

#### What I say out loud

> "In a tree there is only one path between two nodes. So if I go through all pairs of start and end, I see every path. I take each node as a start and walk through the whole tree from there. I carry the sum along. At every node that I reach, the sum belongs to one path. I keep the largest."

#### Intuition

The nodes only have links to their children. For a walk in all directions I also need the link to the parent. So I first number the nodes and write down the neighbours of each one. Now the tree is a **graph** without cycles, and I can walk through it from any node.

While I walk, I must not step back to the node I came from. Since there are no cycles, that is enough to never visit a node twice.

#### Algorithm

1. Number the nodes level by level. For each node, list its neighbours: parent and children.
2. For each start:
   - keep a stack of open ends. An entry holds the node, the node before it, and the sum so far;
   - take an entry, compare its sum with the best one, and add an entry for each neighbour except the one before.
3. Return the best sum of all starts.

#### Why it is correct

- **Every path is seen.** A path has a first and a last node. The walk from the first node reaches the last one, and it can only do so along this path, because there is no second way.
- **Every sum belongs to a real path.** The walk never turns back, so the nodes behind an entry are all different and connected.
- **Single nodes are included:** the first entry of each walk is the start alone.
- `best` starts with the smallest `int`, so it takes the first real sum, even if that is negative.

#### Dry run

`root = [-3, -4, 6, 3, null, 5, 4]`, the tree from the interview. One walk in detail, with start 5:

| Reached node | Path | Sum |
|---|---|---|
| 5 | 5 | 5 |
| 6 | 5, 6 | 11 |
| 4 | 5, 6, 4 | **15** |
| −3 | 5, 6, −3 | 8 |
| −4 | 5, 6, −3, −4 | 4 |
| 3 | 5, 6, −3, −4, 3 | 7 |

All starts:

| Start | Best sum of a path from here | `best` so far |
|---|---|---|
| −3 | 8 (down to 6 and 5) | 8 |
| −4 | 4 (over −3 and 6 to 5) | 8 |
| 6 | 11 (with 5) | 11 |
| 3 | 7 (the whole way to 5) | 11 |
| 5 | 15 (over 6 to 4) | 15 |
| 4 | 15 (over 6 to 5) | 15 |

The answer is 15. It was found twice, once from each end.

#### Java code

```java title="Approach 1: try every start and every end (only for small trees)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// TreeNode is provided by the judge.
class Solution {
    public int maxPathSum(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        List<List<Integer>> neighbours = new ArrayList<>();
        nodes.add(root);
        neighbours.add(new ArrayList<>());
        for (int i = 0; i < nodes.size(); i++) {         // number the nodes level by level
            link(nodes, neighbours, i, nodes.get(i).left);
            link(nodes, neighbours, i, nodes.get(i).right);
        }
        int best = Integer.MIN_VALUE;
        for (int start = 0; start < nodes.size(); start++) {
            best = Math.max(best, bestFrom(nodes, neighbours, start));
        }
        return best;
    }

    private static void link(List<TreeNode> nodes, List<List<Integer>> neighbours, int parent, TreeNode child) {
        if (child != null) {
            int number = nodes.size();
            nodes.add(child);
            neighbours.add(new ArrayList<>());
            neighbours.get(parent).add(number);
            neighbours.get(number).add(parent);
        }
    }

    /** The largest sum of a path that starts at the given node and may end anywhere. */
    private static int bestFrom(List<TreeNode> nodes, List<List<Integer>> neighbours, int start) {
        int best = Integer.MIN_VALUE;
        Deque<int[]> open = new ArrayDeque<>();
        open.push(new int[] {start, -1, nodes.get(start).val});   // node, where I came from, sum
        while (!open.isEmpty()) {
            int[] end = open.pop();
            best = Math.max(best, end[2]);
            for (int next : neighbours.get(end[0])) {
                if (next != end[1]) {
                    open.push(new int[] {next, end[0], end[2] + nodes.get(next).val});
                }
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Each of the n walks reaches all n nodes. For n = 3 × 10^4 that is 9 × 10^8 entries, each with a small array that is created and thrown away. With the rough guide of 10^8 simple steps per second, that is well beyond a few seconds.

#### Space complexity

**O(n) auxiliary space**: the neighbour lists have 2(n − 1) entries in total, and the stack holds at most n open ends. There is no recursion.

#### The bridge to the next approach

> "I treat the tree like any graph. I should use that it has a root. What does a path look like if I watch the levels? It goes up for some steps, reaches a highest node, and then goes down. It never goes up again after it went down: that would lead back to the node it came from. So each path has exactly one highest node. I call it the top. If I fix the top, the rest falls into two parts that don't influence each other: one way down on the left, one on the right. So I need one number per side: the best sum of a way down."

### Approach 2: Every node as the top, with the ways down measured again (repeated work)

#### What I say out loud

> "For each node I compute the best path whose top is this node. That's its value, plus the best way down on the left if it helps, plus the best way down on the right if it helps. 'If it helps' means: if the sum is positive. Otherwise I leave the side out and add 0. Then I do the same for all nodes below and take the maximum."

#### Intuition

Think of the top as the body and of the two ways down as **arms**. An arm starts at a child and goes down for as long as it is worth it. Then it stops. It may stop at any node.

```text
        the path   3 - 7 - 2 - 9 - 1        its top is 2

               2                            up:    3, 7, 2
             /   \                          down:  2, 9, 1
            7     9
           /       \                        left arm:  7, 3
          3         1                       right arm: 9, 1
```

**Every path has exactly one top.** This is the claim on which everything rests, so here is the reason. Each step of a path goes to a parent or to a child. Suppose a step down were followed by a step up. Down leads from a node p to its child c. Up from c leads to the parent of c, and that is p again. But p was already used. So after the first step down, all further steps go down. The path is: some steps up (maybe none), then some steps down (maybe none). The node between the two parts is the top. All other nodes lie below it, so there is only one.

**How good is an arm?** An arm that starts at `node` takes the value of `node`. Then it may go on to the left or to the right, or stop. It can't do both, or it would branch. So the best arm is

```text
value + the larger of (best arm on the left, best arm on the right, 0)
```

If the result is negative, the parent is better off without this arm. The parent then uses 0. This is the **cut at 0**.

#### Algorithm

`arm(node)`: the best sum of a way down from `node`, or 0 if none is worth it.

1. For `null` return 0.
2. Compute the arms of both children.
3. Return value + the larger arm, but at least 0.

`maxPathSum(node)`: the best path inside the subtree of `node`.

1. Start with value + left arm + right arm.
2. If there is a left child, compare with the best path in its subtree. The same on the right.
3. Return the largest number.

#### Why it is correct

What does `maxPathSum(node)` promise? The largest sum of all paths inside the subtree of `node`. I trust the calls for the children, because their subtrees are smaller.

- A path in the subtree of `node` has its top either at `node` or inside one of the two sides. The second kind is covered by the calls for the children.
- A path with its top at `node` consists of the node, and on each side of an arm or of nothing. The two arms lie in different subtrees, so they can be chosen separately. The best total takes the best arm on each side, or 0.
- The node itself is always included. So the path is never empty, even if both arms are 0.
- There is no 0 for a missing child in the comparison. `maxPathSum` is only called for nodes that exist. Otherwise an empty path with sum 0 would sneak in.

#### Dry run

The same tree. The rows are in the order in which the calls start.

| Top | Left arm | Right arm | Path with this top |
|---|---|---|---|
| −3 | 0 (−4 + 3 = −1 is cut) | 11 (6 + 5) | −3 + 0 + 11 = 8 |
| −4 | 3 | 0 | −4 + 3 + 0 = −1 |
| 3 | 0 | 0 | 3 |
| 6 | 5 | 4 | 6 + 5 + 4 = 15 |
| 5 | 0 | 0 | 5 |
| 4 | 0 | 0 | 4 |

The largest number is 15, with the top 6. The method `arm` was called 28 times, for a tree with 6 nodes. For the top −3 it went through all nodes below. For the top 6 it went to 5 and 4 again.

#### Java code

```java title="Approach 2: every node as the top, ways down measured again"
// TreeNode is provided by the judge.
class Solution {
    public int maxPathSum(TreeNode root) {
        int best = root.val + arm(root.left) + arm(root.right);   // the best path with its top here
        if (root.left != null) {
            best = Math.max(best, maxPathSum(root.left));
        }
        if (root.right != null) {
            best = Math.max(best, maxPathSum(root.right));
        }
        return best;
    }

    /** The best sum of a path that starts at this node and only goes down, or 0 to leave it out. */
    private static int arm(TreeNode node) {
        if (node == null) {
            return 0;
        }
        return Math.max(0, node.val + Math.max(arm(node.left), arm(node.right)));
    }
}
```

#### Time complexity

**O(n · h)**, where h is the height of the tree. `arm` visits a node once for each node above it, and there are at most h − 1 of them.

- On a balanced tree: O(n log n). A complete tree with 3 × 10^4 nodes needs 834,496 calls of `arm` (counted). That is fast.
- On a chain: O(n²). I counted 9,003,000 calls for 3000 nodes and 225,015,000 for 15,000. That is n² + n. For 3 × 10^4 nodes it gives about 9 × 10^8.

#### Space complexity

**O(h) auxiliary space** for the waiting calls: 15 levels for a complete tree with 3 × 10^4 nodes, and up to 3 × 10^4 for a chain.

#### The bridge to the next approach

> "For the top −3 I need the arm of 6. That call asks 5 and 4 for their arms, gets 5 and 4, and returns 6 + 5 = 11. A moment later I look at the top 6 and ask 5 and 4 again. But with these two numbers the first call could have computed 6 + 5 + 4 = 15 on the spot. All arms could go into a map, and it would be linear. But I don't need to store them: when `arm` works on a node, both arms of this node are in local variables. So I let `arm` also compute the path with this top, and record the best one."

### Approach 3: One walk, return one arm, record two (recommended)

#### What I say out loud

> "One method, one visit per node. It asks both children what they can add. With both answers it builds the best path that has its top here, and compares it with the best so far. Then it returns to its parent the value plus only the better side. If that is negative, it returns 0, which means: leave me out."

#### Intuition

Each call works with two numbers, and they answer two different questions.

| Question | Formula | Where it goes |
|---|---|---|
| What is the best path that has its top here? | value + left + right | into the record `best` |
| What can I add to a path that comes from my parent? | value + the larger side, at least 0 | back to the parent |

Why can't the parent get the first number? At node 6 it is 15, made from 5, 6 and 4. If the parent joined this path, node 6 would have three neighbours on it: 5, 4 and the parent. A path has no branches.

```text
   finished path, recorded          offer to the parent, returned

                                          -3
                                           |
          6                                6
         / \                              /
        5   4                            5

      5 + 6 + 4 = 15                   6 + 5 = 11
```

The returned number is often called the **gain** of the node: what the parent wins by including this side. The lesson on [[a6-path-problems|tree path problems]] calls the whole pattern "return one arm, record two".

The two numbers also differ in what they do with bad news. The gain may be cut to 0, because the parent is free to leave the side out. The recorded path is never cut. Its top is a real node, so it has at least one node, and its sum may be negative.

#### Algorithm

1. Set `best` to the smallest `int`.
2. `gain(node)`: for `null` return 0.
3. Get the gains of the left and of the right child.
4. Compare `best` with value + left + right.
5. Return the larger of 0 and value + the larger gain.
6. After `gain(root)`, `best` is the answer.

#### Why it is correct

**Claim 1: `gain(node)` returns the best sum of a way down from `node`, or 0 if all of them are negative.** For `null` there is no way down, so 0. For a node, a way down is the node alone, or the node and a way down from one child. The gains of the children are right by the same claim, since their subtrees are smaller. Adding the larger gain gives the best way down. A gain of 0 stands for "stop here".

**Claim 2: after the call for a node, `best` is at least as large as every path inside its subtree.** Such a path has its top at the node or below it. If the top is at the node, its sum is at most value + left + right by Claim 1. If the top is below, the call for a child has already covered it.

**Claim 3: `best` is never too large.** Each number that is compared is the sum of a real path: the node, and on each side a real way down or nothing. A real path is not empty.

For the root, Claim 2 speaks about all paths of the tree. Together with Claim 3, `best` is the answer.

**The 30-second version to say to the interviewer:**

> "Every path has exactly one highest node, because after a step down it can't go up again without using a node twice. For each highest node, the best path is its value plus the best way down on both sides, where a negative side counts as 0. I compute these ways down from the bottom to the top. Each call records value plus both sides, and returns value plus the better side, cut at 0. One visit per node, so O(n) time, and O(h) for the call stack."

#### Dry run

The same tree. The rows are in the order in which the calls finish. Calls with `null` return 0 and are left out.

| Node | `left` | `right` | Path with this top | `best` | Returns |
|---|---|---|---|---|---|
| 3 | 0 | 0 | 3 | 3 | 3 |
| −4 | 3 | 0 | −4 + 3 = −1 | 3 | −1 is cut to 0 |
| 5 | 0 | 0 | 5 | 5 | 5 |
| 4 | 0 | 0 | 4 | 5 | 4 |
| 6 | 5 | 4 | 6 + 5 + 4 = 15 | **15** | 6 + 5 = 11 |
| −3 | 0 | 11 | −3 + 0 + 11 = 8 | 15 | 8 |

The same as a picture. The number behind "gain" goes up to the parent. The number behind "path" is only compared with `best`.

```mermaid title="Gain (returned) and path (recorded) at each node"
flowchart TD
    A["-3: gain 8, path 8"] --> B["-4: gain 0, path -1"]
    A --> C["6: gain 11, path 15 (best)"]
    B --> D["3: gain 3, path 3"]
    C --> E["5: gain 5, path 5"]
    C --> F["4: gain 4, path 4"]
```

Node 3 is the left child of −4. Notice two places. At −4 the way down 3, −4 has the sum −1, and the parent sees a 0. At 6 the two numbers differ, because one arm has to be given up on the way to the parent.

Now the same method on a tree with only negative numbers, `[-5, -2, -8]`:

| Node | `left` | `right` | Path with this top | `best` | Returns |
|---|---|---|---|---|---|
| −2 | 0 | 0 | −2 | **−2** | 0 |
| −8 | 0 | 0 | −8 | −2 | 0 |
| −5 | 0 | 0 | −5 | −2 | 0 |

All gains are 0, but the record is a real node. The answer is −2.

#### Java code

```java title="Approach 3: one walk, return one arm, record two (recommended)"
// TreeNode is provided by the judge.
class Solution {
    private int best;                            // largest path sum seen so far

    public int maxPathSum(TreeNode root) {
        best = Integer.MIN_VALUE;                // not 0: every value may be negative
        gain(root);
        return best;
    }

    /** What this subtree can add to a path from its parent: the best downward sum, at least 0. */
    private int gain(TreeNode node) {
        if (node == null) {
            return 0;
        }
        int left = gain(node.left);
        int right = gain(node.right);
        best = Math.max(best, node.val + left + right);          // a finished path: two arms
        return Math.max(0, node.val + Math.max(left, right));    // for the parent: one arm, or none
    }
}
```

#### Time complexity

**O(n) in every case.** There is one call for each node and one for each missing child, 2n + 1 in total. For 3 × 10^4 nodes that is 60,001 calls, for every shape. Each call does a few additions and comparisons.

#### Space complexity

**O(h) auxiliary space** for the call stack, plus one field. For a complete tree with 3 × 10^4 nodes that is 15 levels.

For a chain, 3 × 10^4 calls wait at the same time. This is a real risk. I started a fresh JVM 17 with its default stack, 2 MB on my machine. A chain of 15,000 nodes finished. Chains of 20,000 and of 30,000 nodes ended with a `StackOverflowError`. In a program that had called the method many times before, 30,000 nodes went through, because Java had compiled the method by then and each call needed less stack. So for the tallest trees the result depends on the settings and on luck. Say this in the interview.

#### The bridge to the next approach

> "The time is optimal, and the method is short. What bothers me is the chain. The constraints allow 30,000 nodes in a row, and I shouldn't promise that the stack is large enough. The recursion uses the call stack for one purpose: to remember which nodes are still open, and what the finished sides returned. I can keep both in my own stacks on the heap."

### Alternative: The same walk with my own stacks

#### What I say out loud

> "I write the postorder walk as a loop. One stack holds the nodes on the way down that are not finished. A second stack holds the gains of finished subtrees. When both sides of a node are done, their gains are on top of the second stack. I take them off, compute the same two numbers, and push the gain of this node."

#### Intuition

The difficulty of a postorder loop is this: when I come back to a node, do I come from the left or from the right? In the first case the right side is still open. In the second case the node can be finished. I remember the node that was finished last. If it is the right child, both sides are done.

The page [[nc-binary-tree-postorder-traversal|Binary Tree Postorder Traversal]] is about this loop alone.

#### Algorithm

1. Go down to the left as far as possible and push each node on `path`.
2. Look at the node on top. If it has a right child that is not finished, go there and continue with step 1.
3. Otherwise the node is ready. Remove it from `path`.
4. Take the gain of the right child from `gains`, then the one of the left child. A missing child counts as 0 and has nothing on the stack.
5. Compare `best` with value + left + right. Push the gain of the node.
6. Remember the node as finished last, and go back to step 2. The loop ends when `path` is empty.

#### Why it is correct

- **The order:** a node is finished only when its left side is done (the loop went there first) and its right side is done (it is missing, or it was finished last). So the nodes are finished in the order of the recursion.
- **The gains:** at any time, `gains` holds one number for each finished subtree whose parent is still open. The right child finishes after the left child, so its gain lies on top. That is why the right one is taken first.
- **The numbers** are computed with the formulas of Approach 3.

#### Dry run

The same tree. Only the steps in which a node is finished or the walk turns to the right are shown. The top of each stack is on the left.

| Step | `path` afterwards | `gains` afterwards | `best` |
|---|---|---|---|
| go down to the left | 3, −4, −3 | empty | smallest `int` |
| finish 3: path 3, gain 3 | −4, −3 | 3 | 3 |
| finish −4: takes 3, path −1, gain 0 | −3 | 0 | 3 |
| −3 has an open right child: go to 6, then left to 5 | 5, 6, −3 | 0 | 3 |
| finish 5: path 5, gain 5 | 6, −3 | 5, 0 | 5 |
| 6 has an open right child: go to 4 | 4, 6, −3 | 5, 0 | 5 |
| finish 4: path 4, gain 4 | 6, −3 | 4, 5, 0 | 5 |
| finish 6: takes 4 and 5, path 15, gain 11 | −3 | 11, 0 | 15 |
| finish −3: takes 11 and 0, path 8, gain 8 | empty | 8 | 15 |

In the row "finish 4", look at `gains`: 4 is the right gain of node 6, 5 is its left gain, and 0 still waits for the root.

#### Java code

```java title="Alternative: the same walk with my own stacks"
import java.util.ArrayDeque;
import java.util.Deque;

// TreeNode is provided by the judge.
class Solution {
    public int maxPathSum(TreeNode root) {
        int best = Integer.MIN_VALUE;
        Deque<TreeNode> path = new ArrayDeque<>();       // nodes that are not finished yet
        Deque<Integer> gains = new ArrayDeque<>();       // gains of finished subtrees
        TreeNode node = root;
        TreeNode finished = null;                        // the node that was finished last
        while (node != null || !path.isEmpty()) {
            if (node != null) {
                path.push(node);
                node = node.left;                        // go down on the left first
                continue;
            }
            TreeNode top = path.peek();
            if (top.right != null && top.right != finished) {
                node = top.right;                        // the right side is still open
                continue;
            }
            path.pop();
            int right = top.right == null ? 0 : gains.pop();   // pushed last, so it comes off first
            int left = top.left == null ? 0 : gains.pop();
            best = Math.max(best, top.val + left + right);
            gains.push(Math.max(0, top.val + Math.max(left, right)));
            finished = top;
        }
        return best;
    }
}
```

#### Time complexity

**O(n)**: each node is pushed once and removed once. Between these, it is looked at once more at most, when the walk turns to its right child.

#### Space complexity

**O(h) auxiliary space**, now on the heap: `path` holds the open nodes, and `gains` holds at most one waiting number per open node, plus one. A chain of 3 × 10^4 nodes ran even with a call stack of 512 KB.

## 5. Comparison table

n = number of nodes, h = height of the tree, between about log₂ n and n. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Every start and every end | O(n²) | O(n²) | O(n) |
| 2. Every node as the top | O(n · h): O(n log n) if balanced | O(n²) for a chain | O(h) |
| 3. One walk, return one arm, record two | O(n) | O(n) | O(h) call stack |
| Alternative: my own stacks | O(n) | O(n) | O(h) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every start and every end | Needs no idea about the shape of a path; hard to get wrong | Quadratic for every shape, needs links to the parents | As a check in tests |
| 2. Every node as the top | Contains the main idea in two clean methods | Computes the same arms again; slow on chains | As a step towards Approach 3 |
| 3. One walk, return one arm, record two | Linear and very short | Recursion as deep as the tree | The answer |
| Alternative: my own stacks | Linear, safe for the tallest trees | Longer; the order of two stacks must be right | If the tree may be a long chain |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The path from the claim "one top per path" to the code takes a few minutes, and the code is short enough to check line by line.

**Is it optimal?** In time, yes. In the worst case a correct algorithm must look at essentially every node: a node it skips could have the value 1000, connected to the rest or not. So Ω(n) is a lower bound. The memory is O(h).

**The honest weak point:** the depth. The constraints allow a chain of 3 × 10^4 nodes, and in my test a fresh JVM with 2 MB of stack did not survive that. Say it, and offer the version with your own stacks. Another way is to run the recursion in a `Thread` that is created with a larger stack. I did that in my tests. Java treats this size as a hint, so it is not a guarantee.

**When to stop:** after Approach 3 is traced on a mixed tree and on an all-negative one. Write the loop version only if the interviewer asks for it.

## 7. Interview script: code it and test it

### What I say while coding

> "A field `best`. I set it to `Integer.MIN_VALUE` in the public method. Not to 0: with only negative values, 0 would win, and no path has this sum."

> "The helper is called `gain`. It returns what a parent can win from this subtree, and that's never negative."

> "`null` gives 0: nothing to win there."

> "I get both gains first. They are already cut at 0, so I can add them without any `if`."

> "Now the record: value plus left plus right. This is the path with its top here. I don't cut this one."

> "And the return: value plus the larger of the two, at least 0. One side only, since the parent needs the other end of this node."

> "Can the sums overflow? At most 30,000 times 1000, so 30 million. No."

### Testing out loud

**Normal case, Example 2:** `[-10, 9, 20, null, null, 15, 7]`. Node 9 records 9 and returns 9. Node 15 records 15. Node 7 returns 7. Node 20 gets 15 and 7: it records 42 and returns 35. The root gets 9 and 35: −10 + 9 + 35 = 34, no new record. The answer is 42. Correct.

**One negative node, `[-3]`:** both gains are 0. The record becomes −3. The call returns 0, which nobody uses. The answer is −3. Correct.

**All negative, `[-5, -2, -8]`:** the records are −2, −8, −5. The answer is −2. Correct.

**A good root with two bad sides, `[2, -1, -2]`:** both children return 0. The root records 2 + 0 + 0 = 2. Correct.

**A bad node worth crossing, `[2, -1, null, 4]`:** node 4 returns 4. Node −1 records 3 and returns 3. The root records 2 + 3 = 5. The answer is 5, more than 4 alone. Correct.

**A node that is too bad, `[1, -5, null, 10]`:** node 10 records 10 and returns 10. Node −5 records 5 and returns 5. The root records 6. The answer is 10, from the node 10 alone. Here crossing −5 still gives the root a small gain, but it does not beat the single node. Correct.

**A chain of 3 × 10^4 nodes with the value 1000:** the sum is 3 × 10^7. It fits into an `int`. The recursion is 3 × 10^4 calls deep. My tests run it in a thread with a larger stack, and the loop version needs no such help.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Any start and end, no branches, all negative, not empty |
| Example | 3 min | A drawing with a top below the root and one bad side |
| Baseline in words | 2 min | All pairs, O(n²) |
| Shape of a path | 6 min | One top; two arms; cut at 0 |
| Return versus record | 4 min | Two questions, two formulas, written down |
| Code | 6 min | About ten lines |
| Trace | 6 min | The mixed tree, then `[-3]` or all negative |
| Challenges and follow-ups | 14 min | Proof of the one top, depth, returning the path |

**Where the time should go:** the two formulas. This is a hard problem with an easy program. Interviewers listen for the reason why one number is returned and another one is recorded.

**If you get stuck:**

1. Take away the negative numbers. Then every arm goes down to a leaf, and the problem is close to finding the longest path.
2. Solve it for one fixed top, the root. What do you need from each side?
3. Write that need as a method of its own, `arm`. Then call it at every node. That is Approach 2, and it is correct.
4. If your result is too large, check whether a branched path got through. If it is 0 or positive for negative values, check the starting value.

## 9. Interviewer challenges

### About correctness

#### Prove that every path has exactly one highest node.

**What they are testing:** whether the base of your solution is an argument or a feeling.

**How to reason:** look at two steps in a row. Which orders of "up" and "down" are possible?

**What I say:** "A step goes to the parent or to a child. If I go down from p to c, and the next step goes up, it leads to the parent of c. A node has only one parent, so that is p, and p was already used. So after a step down, only steps down can follow. That means the path is a part that goes up, followed by a part that goes down. Either part may be empty. The node where they meet lies above all others, so it is the only highest one."

**Nuance:** this is also why no path is lost or counted under two tops. For a maximum, counting twice would do no harm. For the follow-up "count all paths with sum k", it would.

#### Why is it safe to cut at 0? Couldn't a negative side be needed to reach something good further down?

**What they are testing:** whether you see that the cut is applied to a finished best value.

**How to reason:** what does the negative number stand for: one node, or the best of all ways down?

**What I say:** "The cut doesn't look at the value of one node. It looks at the best way down through it. In `[2, -1, null, 4]` the node −1 is negative, but its best way down is −1 + 4 = 3, so it is kept. Only if every way down has a negative sum do I return 0. Then no way through this side can help."

**Nuance:** cutting the value itself, `max(0, node.val)`, would be wrong. It would let the path walk through bad nodes for free.

#### If the gain is cut at 0, how can the answer be negative?

**What they are testing:** whether you can keep the two numbers apart.

**How to reason:** follow `[-3]`. Which number is cut, and which one is compared?

**What I say:** "The cut only applies to what goes up to the parent. The record uses the full value of the node, plus two gains that are 0 at worst. So for −3 it compares −3. The top is always part of its path, so there is no empty path in the comparison."

**Nuance:** that only works if `best` starts below −1000. With a start at 0, `[-3]` gives 0.

### About trade-offs

#### Your recursion on 30,000 nodes in a row: does it work?

**What they are testing:** whether you connect the constraints to the memory of the call stack, and whether you are honest.

**How to reason:** the depth is the height of the tree. A chain has height n.

**What I say:** "I can't promise it. The depth is 30,000 calls. In a fresh JVM with a stack of 2 MB I saw an overflow for that size, and success for 15,000. If tall trees are realistic, I'd use the loop with my own stacks. It has the same O(n) time and keeps its memory on the heap."

**Nuance:** a balanced tree with 30,000 nodes has only 15 levels. The loop is worth its extra lines only for unbalanced input.

#### Can you avoid the field?

**What they are testing:** clean code, and whether you see the general form.

**How to reason:** a call has two results. Java returns one value. What are the choices?

**What I say:** "Yes. I can pass an `int[]` with one element to the helper. Or each call returns both numbers, the gain and the best path in its subtree, in a small object. Then the parent takes the maximum of three candidates: its own path and the best ones of both children. That creates an object per call, but there is no shared state."

**Nuance:** with a field, reset it in the public method. A static field that is never reset keeps the record of the previous tree.

#### How does this relate to the maximum subarray problem?

**What they are testing:** whether you recognise the same idea in another form.

**How to reason:** what is a path in a tree that is a chain?

**What I say:** "In a chain, a path is a piece of a row of numbers. So it is the maximum subarray problem. There, too, I keep the best sum that ends at the current position, and I drop it when it is negative. The tree version adds one thing: two such sums can meet at a node."

**Nuance:** the method for arrays is called Kadane's algorithm. See [[nc-maximum-subarray|Maximum Subarray]].

## 10. Follow-up questions the interviewer might ask

**"Return the path itself, not only the sum."**
Store the top whenever the record improves, and store the gain of each node. In the end, go down from the top on each side with a positive gain, always to the child with the larger gain, and stop when both gains are 0. O(n) time and O(n) memory for the gains.

**"The path must go from one leaf to another leaf."**
Then no side may be left out. A node with one child cannot be a top, but it must pass on its only side. So there is no cut at 0. The record is updated only at nodes with two children. O(n) time, O(h) stack.

**"The path may only go down, from a node to one of its descendants."**
The record becomes value + the larger gain. Nothing turns any more. The returned number stays the same. O(n) time, O(h) stack.

**"Each node may have many children."**
Keep the two largest gains among the children. Record value + both, return value + the largest, cut at 0. O(n) time in total, because each child is looked at once.

**"The tree has no root. It is given as a list of edges."**
Choose any node as the root. The set of paths does not depend on that choice. Go through the nodes in the order of a breadth-first search, and handle them backwards, so children come first. O(n) time and memory.

**"The path must have at least k nodes."**
One number per node is not enough now. Each node needs the best way down for each length up to k. A simple version combines the lengths of both sides in O(k²) per node, so O(n · k²) time at most, and it stores up to k numbers per open node. For k = 1 it is this problem.

**"Values change, and I ask again after each change."**
Store the gain and the best path of the subtree in each node. A change affects only the nodes on the way up to the root: O(h) per change. That is good for balanced trees. A chain needs a different structure.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only checking the root as the top.** Example 2 gives 34 instead of 42.
- **Believing that more nodes are better.** With negative values, a path often stops before a leaf.
- **Treating a tree with only negative values as answer 0.** The path must have at least one node.
- **Using the two farthest nodes, as for the longest path.** Two searches from the farthest point work for lengths, not for sums with negative values.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Starting `best` with 0
> `[-3]` gives 0 instead of −3, and `[-5, -2, -8]` gives 0 instead of −2. Both official examples come out right.

> [!MISTAKE] Returning both sides
> With `node.val + left + right` as the return value, `[1, 2, null, 3, 4]` gives 10 instead of 9. The 10 belongs to a "path" that branches at node 2. The tree of the dry run still gives 15, by luck.

> [!MISTAKE] No cut at 0
> If the call returns `node.val + max(left, right)` as it is, `[2, -1, -2]` gives −1 instead of 2: the root is forced to use both bad sides. Both official examples and `[-5, -2, -8]` still come out right.

- **Returning `gain(root)`** as the answer. That is only the best way down from the root. Example 2 gives 25.
- **Cutting the value instead of the sum,** `max(0, node.val) + …`. For `[2, -1, null, 4]` the result is 6 instead of 5, because the −1 is crossed for free.
- **In the loop version, taking the left gain first.** The right one lies on top. For the sum of both this makes no difference, but the code is then right only by accident, and breaks as soon as the sides are treated differently.

## 12. Pattern recognition

**The pattern:** walk from the bottom to the top. Return what the parent can extend, and record what is finished here. It is a form of [[a11-tree-dp|DP on trees]].

**Signals in the problem statement:**

- Paths between any two nodes, with a sentence like "does not need to pass through the root".
- A best value over all paths, not a list of them.
- The best path at a node is made of one part from the left, the node, and one part from the right.
- Negative values: then ask at once where to cut and how to start the maximum.

**Related problems in this list:**

- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: the same walk with lengths. No cut is needed, since a length never hurts.
- [[nc-house-robber-iii|House Robber III]]: two values per node, and the parent uses both.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the same step from "measure again at every node" to "return it once".
- [[nc-maximum-subarray|Maximum Subarray]]: this problem on a chain.
- [[cses-tree-diameter|Tree Diameter]]: the longest path in a tree without a root.

**Takeaway:** when a path may turn, look for its highest node. Ask what is finished there and what can still grow. Record the first, return the second.

## 13. 60-second revision card

**Key insight:** every path has exactly one highest node. The best path there is value + left gain + right gain, where a gain is the best way down, cut at 0.

**Invariant:** a call returns the gain of its subtree. After it, `best` covers every path inside that subtree.

**Complexity:** O(n) time, O(h) stack. Every node as the top with new measurements costs O(n²) on a chain.

**Code skeleton:**

```java title="Max path sum: return one arm, record two"
class Solution {
    public int maxPathSum(TreeNode root) {
        int[] best = {Integer.MIN_VALUE};
        gain(root, best);
        return best[0];
    }

    static int gain(TreeNode node, int[] best) {
        if (node == null) return 0;
        int left = gain(node.left, best);
        int right = gain(node.right, best);
        best[0] = Math.max(best[0], node.val + left + right);
        return Math.max(0, node.val + Math.max(left, right));
    }
}
```

**Main traps:**

- Start the maximum with `Integer.MIN_VALUE`: all values may be negative.
- Return only one side, record both.
- Cut the returned sum at 0, never the recorded one.
- A chain makes the recursion as deep as the tree has nodes.

**What to say in one breath:** "Each path turns at one highest node. From the bottom up, each node takes the gains of its children, records its value plus both, and returns its value plus the better one, or 0 if that is negative. The record starts at the smallest `int`, because the path can't be empty. O(n) time, O(h) stack."
