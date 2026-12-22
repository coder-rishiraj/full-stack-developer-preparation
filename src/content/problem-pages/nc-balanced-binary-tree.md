---
problemId: nc-balanced-binary-tree
title: Balanced Binary Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/balanced-binary-tree/
difficulty: easy
patterns: [trees, recursion, depth-first-search]
relatedLessons: [a6-height-depth, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree. Return `true` if the tree is **height-balanced**, and `false` otherwise.

A tree is height-balanced if this holds at **every** node: the height of its left side and the height of its right side differ by at most 1. The height of a side is the number of levels in it. A missing side has height 0.

**Example 1**

- Input: `root = [3, 9, 20, null, null, 15, 7]`
- Output: `true`
- Why: the root has a left side of height 1 and a right side of height 2. Node 20 has two sides of height 1. The leaves have two empty sides.

**Example 2**

- Input: `root = [1, 2, 2, 3, 3, null, null, 4, 4]`
- Output: `false`
- Why: the left side of the root has height 3, the right side has height 1. The difference is 2.

**Example 3**

- Input: `root = []`
- Output: `true`
- Why: there is no node that could break the rule.

The input lists the tree level by level, from left to right. `null` marks a missing child.

**What the problem statement guarantees**

- The tree has between 0 and 5000 nodes, so it may be empty.
- Every value is between −10^4 and 10^4.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. A first solution is short. The interesting part is what it does more often than needed. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw one tree whose root looks fine although the tree is not balanced.
3. Write any correct version, even a slow one.
4. Pick a leaf in your drawing and count how often your code visits it.
5. Improve the code until every node is visited once.

> [!HINT] Hint 1: a small nudge
> The rule speaks about every node, not only about the root. What two numbers do you need at one node to check the rule there?

> [!HINT] Hint 2: the kind of tool you need
> Write a method that returns the height of a tree by calling itself for the two children. While it computes the height of a node, it already holds both numbers that the rule compares.

> [!HINT] Hint 3: almost the whole plan
> Let the method report two facts: the height, and whether something below was out of balance. Both fit into one number, because a height is never negative: return −1 for "out of balance". A node that receives −1 from a child passes it on.

**Check yourself before revealing the walkthrough**

- [ ] An empty tree gives `true`
- [ ] A chain of three nodes gives `false`
- [ ] My code finds a bad node far below a root that looks fine
- [ ] I can say how often a leaf is visited

## 3. Interview script: understand the problem (≈3 min)

**Me:** I have to say whether a tree is balanced. There are several meanings of that word, so let me ask. Do you mean that the two sides of each node have almost the same height?

**Interviewer:** Yes. They may differ by at most 1, at every node.

**Me:** So it's not about the number of nodes on each side, and not about how far apart the leaves are?

**Interviewer:** Only about the heights.

**Me:** I count the height in nodes: an empty side is 0, a leaf is 1. The rule only uses the difference, so counting edges would give the same answer. Can the tree be empty?

**Interviewer:** Yes. What would you return then?

**Me:** `true`. "Every node follows the rule" holds if there are no nodes. Do the values matter? Is it a search tree?

**Interviewer:** It's any binary tree. The values don't matter.

**Me:** Let me draw a case that could fool me.

```text
          1
        /   \
       2     3            heights at node 1: left 3, right 3
      /       \
     4         5          heights at node 2: left 2, right 0
    /           \
   6             7
```

**Me:** At the root both sides have height 3. That looks perfect. But node 2 has a left side of height 2 and no right side. So the answer is `false`. Checking the root alone is not enough.

**Interviewer:** Good. That's the point of the problem.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 5000 nodes | The root may be `null`, and that is a valid input. If every node measured its whole subtree on a chain, that would be about 25 million calls. It would run, but it is wasteful. |
| −10^4 ≤ `Node.val` ≤ 10^4 | The values play no role. They may repeat, so they cannot serve as names for nodes. |
| Nothing is said about the shape | A tree can be a chain. Then its height is n, and a recursion goes 5000 calls deep. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The rule holds at every node | One check at the root is not enough. |
| Only heights count | I need no node counts and no leaf depths. |
| An empty tree is balanced | The base case returns `true`, or height 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is a real tree: no node has two parents, and there are no cycles | "Binary tree" says so. With a cycle, the recursion would not end. |
| The tree should not be changed | The caller only asks a question. |

### Edge cases I will keep in mind

- The empty tree.
- One node.
- Two nodes: a difference of exactly 1, which is allowed.
- A chain of three nodes: the smallest tree that is not balanced.
- A root that looks fine above a node that does not: `[1, 2, 3, 4, null, null, 5, 6, null, null, 7]`.
- A tree where many nodes have a difference of 1: `[1, 2, 3, 4, 5, 6, null, 7]`.

## 4. Think out loud: from first idea to best solution

> "The definition uses heights, so I write a height method and check the rule at every node. That is correct, but the height method walks through the same nodes again and again. I can store the heights. And then I'll see that I don't even need to store them: a node gets both heights from its children at the moment it needs them."

### Approach 1: Measure both sides at every node (repeated work)

#### What I say out loud

> "I translate the definition. A helper gives the height of a subtree. At each node I compare the heights of the two sides. If they differ by more than 1, the answer is false. Otherwise I ask the same question for the left child and for the right child."

#### Intuition

The height of a tree can be described with the heights of its two sides: take the larger one and add 1 for the node itself. An empty tree has height 0. That is a **recursion**: a method that solves a problem by calling itself for smaller parts ([[a1-recursion|Recursion]]).

What does the call `height(node)` promise? It returns the number of levels in the subtree of `node`. While I write the method, I trust that promise for the two children. That is allowed, because each child has a smaller subtree. The calls go down until they reach `null`, and there the answer 0 is right without any trust.

`isBalanced(node)` has its own promise: it says whether **all** nodes in the subtree of `node` follow the rule.

#### Algorithm

1. An empty tree is balanced.
2. Compute the height of the left side and of the right side.
3. If they differ by more than 1, return `false`.
4. Otherwise return whether the left side and the right side are both balanced.

#### Why it is correct

- **`true` is right:** the method returns `true` only if the current node passes and both sides return `true`. So every node in the tree has passed.
- **`false` is right:** it is returned only because some node has sides that differ by more than 1.
- **No node is forgotten:** as long as everything passes, the calls reach every node.

#### Dry run

`root = [1, 2, 3, 4, null, null, 5, 6, null, null, 7]`, the tree from the interview.

| Call | Height left | Height right | What happens |
|---|---|---|---|
| `isBalanced(1)` | 3 | 3 | the node passes, so go on with the left child |
| `isBalanced(2)` | 2 | 0 | the difference is 2: return `false` |
| back in `isBalanced(1)` | | | the left side is `false`, so the right side is not asked |

The result is `false`. To measure the sides of node 1, the code visited the nodes 2, 4 and 6 (and 3, 5, 7). For node 2 it visited 4 and 6 a second time. In total `height` was called 20 times, including calls with `null`, for a tree with 7 nodes.

#### Java code

```java title="Approach 1: measure both sides at every node"
// TreeNode is provided by the judge.
class Solution {
    public boolean isBalanced(TreeNode root) {
        if (root == null) {
            return true;                         // no nodes, so no node breaks the rule
        }
        int difference = height(root.left) - height(root.right);
        return Math.abs(difference) <= 1 && isBalanced(root.left) && isBalanced(root.right);
    }

    /** Number of nodes on the longest way down from this node; 0 for an empty tree. */
    private static int height(TreeNode node) {
        if (node == null) {
            return 0;
        }
        return 1 + Math.max(height(node.left), height(node.right));
    }
}
```

#### Time complexity

Let n be the number of nodes and h the height of the tree. A node is visited by `height` once for each checked node above it. A node has at most h − 1 nodes above it, so **O(n · h)** is always an upper bound.

On a balanced tree, h is about log₂ n, and the work is **O(n log n)**. A complete tree with 5000 nodes needs 113,644 calls of `height` (counted).

You may expect the chain to be the worst case, with O(n²). It is not, for this code. On a chain of 5000 nodes the root already fails, and the method stops after 10,000 calls. The early stop helps, because a very tall and thin tree fails early.

The worst case is a tree in between: a long path on which every node passes.

```text
              a                 sides 4 and 3: passes
            /   \
           b     o              sides 3 and 2: passes
          / \     \
         c   o     o            sides 2 and 1: passes
        / \   \     \
       d   o   o     o          sides 1 and 0: passes
      /
     e
```

Look at the path a, b, c, d, e. All five nodes pass, and each one measures everything below it. But a node can only pass if its other side is almost as tall. These other sides need nodes too. For a path of d nodes, they need about d² / 2 nodes together. So with n nodes, the path has at most about √(2n) nodes.

On each level of the tree, the checked nodes measure separate parts, so one level costs at most n visits. That gives **O(n √n) in the worst case** for this code. For such a tree with 4951 nodes I counted 333,514 calls.

If you write it the other way round, and ask the children before you compare the heights, the early stop is gone. Then the chain costs n²: 25,005,000 calls for 5000 nodes.

#### Space complexity

**O(h) auxiliary space** for the waiting calls. That is about 13 levels for a complete tree with 5000 nodes, and up to 5000 for a chain.

#### The bridge to the next approach

> "Where is the waste? At node 1 I measured the side of node 2. During that, the code computed the height of node 4, used it for one addition, and threw it away. Then node 2 asked for the height of node 4 again. The tree doesn't change, so the answer is the same. If I write each height down the first time, I never have to measure again. I need a place to store one number per node: a map from node to height."

### Approach 2: Store every height in a map

#### What I say out loud

> "Two walks. The first computes all heights, from the bottom to the top, and stores them in a map. The second goes to each node, looks up the heights of its two children, and compares them. Each walk visits every node once, so it's linear. The price is a map with one entry per node."

#### Intuition

A **map** stores a value under a key ([[a1-hashmap|HashMap]]). Here the key is the node object and the value is its height. The key must not be `node.val`, because values may repeat.

`TreeNode` does not define its own `equals`. So the map compares the objects themselves, and two nodes with the same value stay two different keys. That is what I want.

#### Algorithm

1. Walk through the tree. For each node, compute the heights of the children first, then store its own height.
2. Walk through the tree again. At each node, look up both heights. A missing child counts as 0.
3. If any node has a difference above 1, return `false`. Otherwise return `true`.

#### Why it is correct

- The first walk computes a height from two finished heights, with the same formula as before. So every stored number is the right height.
- The second walk is Approach 1 with a lookup instead of a measurement. It makes the same decisions.

#### Dry run

The same tree. The first walk stores the heights in this order:

| Step | Stored |
|---|---|
| 1 | node 6: 1 |
| 2 | node 4: 2 |
| 3 | node 2: 3 |
| 4 | node 7: 1 |
| 5 | node 5: 2 |
| 6 | node 3: 3 |
| 7 | node 1: 4 |

A child always comes before its parent. The second walk:

| Node | Left | Right | Decision |
|---|---|---|---|
| 1 | 3 | 3 | passes, go on |
| 2 | 2 | 0 | the difference is 2: return `false` |

#### Java code

```java title="Approach 2: store every height in a map"
import java.util.HashMap;
import java.util.Map;

// TreeNode is provided by the judge.
class Solution {
    public boolean isBalanced(TreeNode root) {
        Map<TreeNode, Integer> heights = new HashMap<>();
        fillHeights(root, heights);
        return check(root, heights);
    }

    /** Stores the height of every node in this subtree and returns the height of the subtree. */
    private static int fillHeights(TreeNode node, Map<TreeNode, Integer> heights) {
        if (node == null) {
            return 0;
        }
        int height = 1 + Math.max(fillHeights(node.left, heights), fillHeights(node.right, heights));
        heights.put(node, height);
        return height;
    }

    private static boolean check(TreeNode node, Map<TreeNode, Integer> heights) {
        if (node == null) {
            return true;
        }
        int left = node.left == null ? 0 : heights.get(node.left);
        int right = node.right == null ? 0 : heights.get(node.right);
        return Math.abs(left - right) <= 1 && check(node.left, heights) && check(node.right, heights);
    }
}
```

#### Time complexity

**O(n) expected**, assuming hash codes spread well. The first walk makes one call per node and one per missing child: 2n + 1 calls. The second walk makes at most as many. Each call does a constant number of map operations. If the hash codes collided badly, a lookup could cost more than constant time. The default hash codes of objects make that very unlikely.

#### Space complexity

**O(n) auxiliary space**: the map holds one entry per node. The call stack adds O(h).

#### The bridge to the next approach

> "Look at the table of the first walk. When the height of node 2 is computed, the heights 2 and 0 of its sides are in local variables. Those are exactly the two numbers that I look up in the second walk. So I can check the rule right there, and I don't need the second walk or the map. One question is left. If node 2 fails, how do I tell the root? The method returns a height, and now it has a second thing to report."

### Approach 3: One walk that returns the height or −1 (recommended)

#### What I say out loud

> "I compute heights from the bottom up. At each node I get the heights of both sides from the children, and I compare them on the spot. If the difference is too large, I return −1 instead of a height. A real height is never negative, so nobody can confuse the two. A parent that gets −1 returns −1 as well. In the end, the tree is balanced if the root returns a real height."

#### Intuition

What does a parent need to know about a child's subtree? Two facts:

1. **How tall is it?** The parent needs this for its own comparison and its own height.
2. **Is it balanced inside?** If not, the whole tree is not balanced.

The two facts fit into one number. If the subtree is not balanced, nobody needs its height any more. So −1 can take the place of the height. A special value like this is called a **sentinel**.

Visiting the children before the node is called **postorder** ([[a6-dfs|Depth-First Search]]). It is the natural order when a node's answer depends on its children's answers.

```mermaid title="What each call returns for the dry-run tree"
flowchart TD
    A["1: returns -1"] --> B["2: heights 2 and 0, returns -1"]
    A --> C["3: never visited"]
    B --> D["4: returns 2"]
    D --> E["6: returns 1"]
```

Node 4 is the left child of node 2, and node 6 is the left child of node 4. Notice how the −1 of node 2 travels up. The root does not visit its right side any more, because nothing there could repair the tree.

#### Algorithm

`heightOrUnbalanced(node)`:

1. For `null`, return 0.
2. Get the result of the left child. If it is −1, return −1 at once.
3. Get the result of the right child. If it is −1, or if the two heights differ by more than 1, return −1.
4. Otherwise return 1 plus the larger height.

The tree is balanced exactly if the call for the root does not return −1.

#### Why it is correct

The promise of the call: **it returns the height of the subtree if all nodes in it follow the rule, and −1 otherwise.**

- For an empty tree, 0 is right.
- Assume the promise holds for both children. If one returns −1, there is a bad node below, so −1 is right for this node too.
- If both return heights, all nodes below are fine. Then only this node is left to check, and step 3 does that with the true heights.
- So the promise holds for the node. Step by step it holds up to the root.

**The 20-second version to say to the interviewer:**

> "Each call returns the height of its subtree, or −1 if something in it is out of balance. A node gets both values from its children. If one is −1, or they differ by more than 1, it returns −1. Otherwise one plus the larger height. Every node is visited at most once, so it's O(n) time, and the stack is as deep as the tree is tall."

#### Dry run

The same tree. The rows are in the order in which the calls finish. Calls with `null` return 0 and are left out.

| Node | From the left | From the right | Difference | Returns |
|---|---|---|---|---|
| 6 | 0 | 0 | 0 | 1 |
| 4 | 1 | 0 | 1 | 2 |
| 2 | 2 | 0 | 2 | −1 |
| 1 | −1 | not asked | | −1 |

The root returns −1, so the answer is `false`. The nodes 3, 5 and 7 were never visited. The code made 8 calls: 4 with a node and 4 with `null`. Approach 1 needed 20 calls of `height`.

#### Java code

```java title="Approach 3: one walk that returns the height or -1 (recommended)"
// TreeNode is provided by the judge.
class Solution {
    private static final int UNBALANCED = -1;    // a real height is never negative

    public boolean isBalanced(TreeNode root) {
        return heightOrUnbalanced(root) != UNBALANCED;
    }

    /** The height of this subtree in nodes, or UNBALANCED if some node in it breaks the rule. */
    private static int heightOrUnbalanced(TreeNode node) {
        if (node == null) {
            return 0;
        }
        int left = heightOrUnbalanced(node.left);
        if (left == UNBALANCED) {
            return UNBALANCED;                   // the right side cannot repair it: skip it
        }
        int right = heightOrUnbalanced(node.right);
        if (right == UNBALANCED || Math.abs(left - right) > 1) {
            return UNBALANCED;
        }
        return 1 + Math.max(left, right);
    }
}
```

#### Time complexity

**O(n) in the worst case.** Each node gets at most one call, and each missing child at most one. That is at most 2n + 1 calls: 10,001 for n = 5000. Each call does a constant number of steps. It can be much less: on the tree with 4951 nodes that was the worst case for Approach 1, the walk needs 118 calls, because it finds a bad node near the bottom and stops.

#### Space complexity

**O(h) auxiliary space** for the call stack, where h is the height. For a complete tree with 5000 nodes that is about 13 waiting calls. For a chain it is 5000. I ran chains of 5000 nodes to the left and to the right in a fresh JVM 17, and they finished with the default stack of 2 MB on my machine and with 1 MB. With 512 KB there was a `StackOverflowError`. So the depth fits here, but it depends on the settings of the JVM.

#### The bridge to the next approach

> "This is optimal. One thing can still be discussed: the −1. It works because heights are never negative. If the second fact did not fit into a free number, or if a colleague finds −1 hard to read, I would return both facts by name, in a small object."

### Alternative: Return both facts in a small object

#### What I say out loud

> "The same walk, but the method returns an object with two fields, `balanced` and `height`. Nobody has to know what −1 means. It costs one small object per call."

#### Intuition

A Java method returns one value. If you need two, you can put them into a small class. This is the general form of the trick. It also works when every number is a possible answer, so that no value is free for a sentinel.

#### Algorithm

1. For `null`, report `balanced = true, height = 0`.
2. Get the reports of both children.
3. The node is balanced if both reports say so and the heights differ by at most 1.
4. Report that, together with 1 plus the larger height.

#### Why it is correct

`height` is always the real height, also in a subtree that is not balanced. `balanced` is true exactly if the rule holds at this node and everywhere below. Both follow from the same facts about the children.

#### Dry run

The same tree. The order in which the calls finish:

| Node | Report from the left | Report from the right | Own report |
|---|---|---|---|
| 6 | true, 0 | true, 0 | true, 1 |
| 4 | true, 1 | true, 0 | true, 2 |
| 2 | true, 2 | true, 0 | **false**, 3 |
| 7 | true, 0 | true, 0 | true, 1 |
| 5 | true, 0 | true, 1 | true, 2 |
| 3 | true, 0 | true, 2 | **false**, 3 |
| 1 | false, 3 | false, 3 | false, 4 |

This version does not stop early. It visits node 3 as well, and finds that it is out of balance too.

#### Java code

```java title="Alternative: return both facts in a small object"
// TreeNode is provided by the judge.
class Solution {
    /** The two facts that a call reports about its subtree. */
    private static final class Report {
        final boolean balanced;
        final int height;

        Report(boolean balanced, int height) {
            this.balanced = balanced;
            this.height = height;
        }
    }

    public boolean isBalanced(TreeNode root) {
        return inspect(root).balanced;
    }

    private static Report inspect(TreeNode node) {
        if (node == null) {
            return new Report(true, 0);
        }
        Report left = inspect(node.left);
        Report right = inspect(node.right);
        boolean balanced = left.balanced && right.balanced
                && Math.abs(left.height - right.height) <= 1;
        return new Report(balanced, 1 + Math.max(left.height, right.height));
    }
}
```

In Java 16 or later, `record Report(boolean balanced, int height) {}` says the same in one line.

#### Time complexity

**O(n)**: always 2n + 1 calls, because there is no early stop. You can add one: return a report with `balanced = false` as soon as the left report says so.

#### Space complexity

**O(h) auxiliary space** for the stack and for the reports that are still in use. Over the whole run 2n + 1 small objects are created, and the garbage collector removes them.

## 5. Comparison table

n = number of nodes, h = height of the tree, between about log₂ n and n. Only the map of Approach 2 depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Measure both sides at every node | O(n log n) on balanced trees | O(n √n) as written; O(n²) if the children are asked first | O(h) |
| 2. Store every height in a map | O(n) | O(n²) if hash codes collide badly | O(n) |
| 3. One walk, height or −1 | O(n) | O(n) | O(h) |
| Alternative: both facts in an object | O(n) | O(n) | O(h) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Measure both sides at every node | Follows the definition word for word | Visits the same nodes again and again | As the first version |
| 2. Store every height in a map | Linear; the heights stay available | A map entry per node, and two walks | If you need all heights later anyway |
| 3. One walk, height or −1 | Linear, short, stops early | The meaning of −1 must be explained | The answer |
| Alternative: both facts in an object | Reads like the definition; extends to more facts | One object per call | In a code base, or when no value is free for a sentinel |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Name Approach 1 first, in two sentences, and say what it repeats. Then write Approach 3 directly.

**Is it optimal?** Yes in time. To answer `true`, an algorithm must have seen essentially every node: an unseen child could have a long chain below it. So Ω(n) is a lower bound in the worst case. The stack is O(h).

**When the object is better:** if the interviewer asks for readable code, or if more facts are needed, such as the lowest bad node.

**When to stop:** after the trace of a tree with a hidden bad node. A version without recursion is possible, but for 5000 nodes it is not needed.

## 7. Interview script: code it and test it

### What I say while coding

> "First a constant for −1 with a name. Then the code explains itself: `UNBALANCED`."

> "The public method only asks: did the root return a real height?"

> "In the helper, `null` has height 0. That is the base case, and it also handles the empty tree."

> "I call the left side and check the result at once. If it is `UNBALANCED`, I return and never look at the right side."

> "Then the right side. Here I check two things in one condition: the right side is bad, or the difference is above 1. The order matters: I must not calculate with −1 as if it were a height."

> "At the end one plus the larger height."

### Testing out loud

**Normal case, Example 1:** `[3, 9, 20, null, null, 15, 7]`. Node 9 returns 1. Nodes 15 and 7 return 1 each, so 20 returns 2. The root gets 1 and 2, the difference is 1. It returns 3, a real height: `true`. Correct.

**Empty tree:** the helper returns 0 for `null`. 0 is not −1: `true`. Correct.

**One node:** both sides return 0. The node returns 1: `true`. Correct.

**Two nodes, `[1, 2]`:** node 2 returns 1. The root gets 1 and 0, a difference of 1, which is allowed. It returns 2: `true`. Correct.

**Chain of three, `[1, 2, null, 3]`:** node 3 returns 1, node 2 returns 2. The root gets 2 and 0. The difference is 2: −1, so `false`. Correct.

**A hidden bad node:** the dry run above. Node 2 returns −1, the root passes it on: `false`. Correct.

**Many differences of 1, `[1, 2, 3, 4, 5, 6, null, 7]`:** 7 returns 1, 4 returns 2, 5 returns 1, so node 2 gets 2 and 1 and returns 3. Node 6 returns 1, node 3 gets 1 and 0 and returns 2. The root gets 3 and 2 and returns 4: `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | What "balanced" means, the empty tree |
| Draw | 2 min | A root that looks fine above a bad node |
| First version in words | 3 min | Height at every node, and what it repeats |
| Improve | 3 min | What a child must report: two facts |
| Code | 5 min | Helper with −1 |
| Trace | 4 min | The hidden bad node, the empty tree, a difference of 1 |
| Challenges and follow-ups | the rest, about 25 min | Cost of the naive version, depth, fixing the tree |

**Where the time should go:** the sentence "what does one call return?" Say it before you write the helper. If you can say it, the code is almost done.

**If you get stuck:**

1. Write the method for the height alone. Everyone can build on that.
2. Write Approach 1 with it. You then have a correct solution.
3. Ask which numbers are already known inside the height method. Both sides are there, in local variables.
4. If you cannot find a good way to report "bad", use a boolean field that you set to false. It works, and you can improve it later.

## 9. Interviewer challenges

### About correctness

#### What if a child returns −1 and you forget to check it?

**What they are testing:** whether you know what the check is for, or only copied it.

**How to reason:** drop the check and calculate with −1 as if it were a height. In which trees does the difference hide it?

**What I say:** "It fails when the other side has height 0. Take a chain of four nodes. The second node from the top has sides of height 2 and 0, so it returns −1. The root compares −1 with 0. That is a difference of 1, so the root would accept it and return 1. The result is `true` for a chain of four."

**Nuance:** the chain of three and Example 2 still give the right answer without the check, since there the root itself is the bad node. In the tree of the dry run, the bug shows: the nodes 2 and 3 are both out of balance, so the root gets −1 twice, finds a difference of 0, and returns 0. The result is `true`.

#### Is it the same to compare the deepest and the shallowest leaf?

**What they are testing:** whether you keep to the definition.

**How to reason:** look for a balanced tree with leaves on very different levels. Let every node have a difference of 1.

**What I say:** "No. The rule compares heights at each node, and small differences add up. Take the thinnest balanced tree of height 5. It has 12 nodes, its nearest leaf is 2 edges below the root and its farthest is 4. It is balanced, but a rule about leaves would refuse it."

**Nuance:** it goes wrong in the other direction too. In a chain there is only one leaf, so all leaves are on one level, and a chain is not balanced.

### About complexity

#### Your first version: is it O(n log n), or O(n²)?

**What they are testing:** whether you count, or repeat what you have heard.

**How to reason:** find out how many checked nodes lie above a node. Then ask what a tree must look like so that many nodes in a row pass.

**What I say:** "On a balanced tree it's n log n. On a chain it is linear, because the root fails at once. The bad case is a long path on which every node passes. To pass, a node needs another side that is almost as tall, and those sides use up nodes. So such a path has at most about √(2n) nodes, and the total is O(n √n). If the children are checked first, there is no early stop, and a chain costs n²."

**Nuance:** O(n · h) and O(n²) are also true as upper bounds. They are only not tight for this order. In an interview, "O(n²) as a safe bound, and better because of the early stop" is a good answer too.

#### How deep does the recursion get?

**What they are testing:** whether you say "log n" without thinking.

**How to reason:** the depth is the height of the tree. The input may be any tree.

**What I say:** "The method exists to find out whether the tree is balanced, so I can't assume that it is. A chain of 5000 nodes gives 5000 waiting calls. That is usually fine in Java, but it depends on the stack size. For much larger trees I would use a loop with my own stack."

**Nuance:** the early stop does not help here. The −1 is only found after the walk has gone all the way down.

## 10. Follow-up questions the interviewer might ask

**"Return the first bad node instead of a boolean."**
In postorder, the first node that would return −1 is a lowest one: everything below it is fine. Store it in a field at that moment. O(n) time, O(h) space.

**"The tree is not balanced. Make it balanced."**
For a binary search tree: read the values in sorted order, then build a new tree by always taking the middle value as the root. O(n) time, O(n) space. For a tree without an order, any arrangement of the nodes will do, so you can fill the levels from left to right.

**"Nodes get added, and I ask after every insertion."**
Store the height in every node. After an insertion only the nodes on the path to the root change. Update them from the bottom and check the difference on the way: O(h) per insertion. If you also repair a bad node with rotations, you get an AVL tree, and h stays O(log n).

**"How many nodes does a balanced tree of height h need at least?"**
Let the two sides have the heights h − 1 and h − 2. Then N(h) = 1 + N(h − 1) + N(h − 2), with N(0) = 0 and N(1) = 1. This grows like the Fibonacci numbers: N(5) = 12, N(17) = 4180, N(18) = 6764. So a balanced tree with 5000 nodes has at most 17 levels. The loop costs O(h) time.

**"The tree has a million nodes and may be a chain."**
Use a loop. List the nodes level by level, together with the position of the parent. Then go through the list backwards: every child comes before its parent. O(n) time and O(n) space, but no deep recursion. The page [[nc-house-robber-iii|House Robber III]] shows this technique.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only the root.** The tree of the dry run gives `true` then. Correct is `false`.
- **Comparing numbers of nodes.** For Example 1 the left side has 1 node and the right side 3. A rule about counts says `false`, although the tree is balanced.
- **Asking for equal heights.** `[1, 2]` has a difference of 1 and is balanced.
- **Saying the recursion is log n deep.** That holds for balanced trees only, and that is the question here.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Not checking the −1 of a child
> Without the two checks for `UNBALANCED`, the chain `[1, 2, null, 3, null, 4]` gives `true`, and so does the tree of the dry run. Example 2 still gives `false`, so the official examples do not find this bug.

> [!MISTAKE] Counting edges and keeping −1 as the signal
> If an empty tree has height −1, every leaf thinks that its empty side is out of balance. The code then returns `false` for every tree, even for a single node. The lesson on [[a6-height-depth|height and depth]] counts nodes for this reason.

- **Leaving out the `Math.abs`:** `left - right > 1` finds only nodes that lean to the left. `[1, null, 2, null, 3]` gives `true`.
- **Calling `height` inside the new helper:** then the work is repeated again. The helper must use the values that its own calls return.
- **Forgetting `null`:** `root.left` on an empty tree throws a `NullPointerException`.

## 12. Pattern recognition

**The pattern:** a walk from the bottom to the top, where each call reports to its parent exactly what the parent needs. Here these are two facts in one number.

**Signals in the problem statement:**

- A rule that must hold at every node.
- The rule compares something about the left and the right subtree.
- A first solution calls a tree walk at every node.

**Related problems in this list:**

- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the height alone, without the second fact.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: the same walk. The second fact is a number that goes into a record instead of up to the parent.
- [[nc-house-robber-iii|House Robber III]]: two numbers per node, and the parent needs both.
- [[nc-same-tree|Same Tree]]: a yes/no question that must hold everywhere, with two trees at once.

**Takeaway:** before you write a tree recursion, finish the sentence "for a node, my method returns …". If the parent needs two facts, return two facts.

## 13. 60-second revision card

**Key insight:** the height method already holds both heights at every node. Compare them there, and report "out of balance" as −1.

**Invariant:** a call returns the height of its subtree if every node in it follows the rule, otherwise −1.

**Complexity:** O(n) time, O(h) stack. Measuring at every node costs O(n log n) on balanced trees and O(n √n) at worst with the early stop.

**Code skeleton:**

```java title="Balanced tree: height or -1"
class Solution {
    public boolean isBalanced(TreeNode root) {
        return check(root) != -1;
    }

    static int check(TreeNode node) {
        if (node == null) return 0;
        int left = check(node.left);
        int right = check(node.right);
        if (left == -1 || right == -1 || Math.abs(left - right) > 1) return -1;
        return 1 + Math.max(left, right);
    }
}
```

**Main traps:**

- Check for −1 before you calculate with the heights.
- The rule holds at every node, not only at the root.
- A difference of 1 is allowed, and the empty tree is balanced.
- Count heights in nodes, so that 0 is the empty tree and −1 stays free.

**What to say in one breath:** "One postorder walk. Each call returns the height of its subtree, or −1 if something inside is out of balance. A node compares the two heights from its children, passes a −1 on, and otherwise returns one plus the larger. O(n) time, O(h) stack."
