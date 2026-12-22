---
problemId: nc-lca-of-a-bst
title: LCA of a BST
source: neetcode
sourceUrl: https://leetcode.com/problems/lowest-common-ancestor-of-a-binary-search-tree/
difficulty: medium
patterns: [trees, binary-search-tree, recursion]
relatedLessons: [a6-lca, a6-bst, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get the root of a **binary search tree** (BST) and two of its nodes, p and q. In a BST, all values in the left subtree of a node are smaller than the node's value, and all values in its right subtree are larger.

An **ancestor** of a node is any node on the path from the root down to it. In this problem a node also counts as its own ancestor. Among all nodes that are ancestors of both p and q, return the lowest one, the one farthest from the root. It is called the **lowest common ancestor** (LCA).

You return a node of the tree, not a number. The examples show its value. The trees are written level by level, and a missing child is written as `null`.

**Example 1**

- Input: `root = [6, 2, 8, 0, 4, 7, 9, null, null, 3, 5]`, `p = 2`, `q = 8`
- Output: `6`
- Why: 2 is on the left of the root and 8 is on the right. Only the root is above both.

**Example 2**

- Input: the same tree, `p = 2`, `q = 4`
- Output: `2`
- Why: 4 is below 2, and 2 counts as its own ancestor. The root 6 is a common ancestor too, but 2 is lower.

**What the problem statement guarantees**

- The tree has between 2 and 10^5 nodes, with different values between −10^9 and 10^9.
- p and q are different nodes, and both are in the tree.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw the tree of Example 1. Mark the way from the root to 3 and the way from the root to 5.
3. Find the last node that both ways share. What do you notice about its value?
4. Write the code. Then try it with p and q exchanged.
5. Think of a tree with 10^5 nodes that is as deep as possible. Does your code still work?

> [!HINT] Hint 1: a small nudge
> The way to p and the way to q start together at the root. At some node they part, or one of them ends. Which node are you looking for?

> [!HINT] Hint 2: the kind of tool you need
> You don't have to search for p or q. Compare their values with the value of the node where you are. What does it mean if both are smaller?

> [!HINT] Hint 3: almost the whole plan
> Start at the root. While both values are smaller than the node's value, go left. While both are larger, go right. Stop at the first node where neither is true.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 2 for p = 2 and q = 4
- [ ] It gives the same answer when p and q are exchanged
- [ ] I can explain why the first node where the values part is the lowest common ancestor, and not only some common ancestor
- [ ] I know how much memory my code uses for a tree that is one long chain

## 3. Interview script: understand the problem (≈2 min)

**Me:** I have a binary search tree and two nodes in it. I return the lowest node that has both below it. Let me check one case: if q is below p, is the answer p itself?

**Interviewer:** Yes. A node counts as its own ancestor.

**Me:** Good, that's the case where I'd expect mistakes. Are both nodes certainly in the tree?

**Interviewer:** Yes, and they are different.

**Me:** So there is always an answer, because the root is above everything. Do I know which of the two has the smaller value?

**Interviewer:** No, they come in any order.

**Me:** Then I must not assume p < q. Do the nodes have a link to their parent?

**Interviewer:** No, only `left` and `right`.

**Me:** So I can only go down. How large is the tree, and is it balanced?

**Interviewer:** Up to 10^5 nodes, and no promise about the shape.

**Me:** A chain of 10^5 nodes is deep for recursion in Java. I'll come back to that. Let me do one by hand.

> The root is 6, with 2 on the left and 8 on the right. Below 2 are 0 and 4. Below 4 are 3 and 5. I look for p = 3 and q = 5.

**Me:** Both are smaller than 6, so both are somewhere on the left. At 2, both are larger, so both are on the right of 2. At 4, 3 is smaller and 5 is larger. They go different ways here. Below 4 no node can have both, so 4 is the answer.

**Interviewer:** And you never looked for 3 or 5.

**Me:** Right. I only compared their values.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 2 to 10^5 nodes | The tree is not empty. A chain can be 10^5 nodes deep, which matters for recursion. |
| Values are different | A value identifies a node. "Equal" means that I'm standing on p or q. |
| Values between −10^9 and 10^9 | They fit in an `int`. Products of differences do not (section 9). |
| p ≠ q, and both are in the tree | An answer always exists. No check for a missing node. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A node is its own ancestor | If p is above q, the answer is p. The comparisons must be strict. |
| p and q come in any order | Every condition must treat them the same way. |
| No parent links | I can't climb from p and q. I start at the root. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I return the node object of the tree | The method returns a `TreeNode`. A new node with the same value would be wrong. |
| The tree must stay as it is | Nothing asks for a change. |

### Edge cases I will keep in mind

- p is above q, and the same with p and q exchanged.
- One of them is the root.
- The two nodes are on different sides of the root.
- The smallest tree: two nodes.
- The ends of the value range: −10^9 and 10^9.
- A chain of 10^5 nodes.

## 4. Think out loud: from first idea to best solution

> "Without the word 'search', I would find the path to p and the path to q and take the last node they share. For a general tree there is also a one-pass version. Both read the whole tree. In a search tree the values tell me where p and q are, so I can walk straight to the place where they part."

### Approach 1: Search the whole tree for both paths

#### What I say out loud

> "The definition talks about paths from the root. So I find the path to p and the path to q, and store both as lists. They start with the same nodes. The last node where they agree is the answer. For now I ignore that the tree is sorted."

#### Intuition

A tree has exactly one path from the root to each node. The common ancestors of p and q are the nodes that lie on both paths. Once the paths part, they never meet again. So the common ancestors form the beginning of both lists, and the lowest one is the last of them.

To find a path without knowing where the target is, try the left subtree, and if it is not there, the right one. Keep the current path in a list, and remove a node again when nothing was found below it.

#### Algorithm

1. `findPath(node, target, path)`: if there is no node, return false.
2. Add the node to the path. If it is the target, return true. If the target is found in the left or the right subtree, return true.
3. Otherwise remove the node from the path and return false.
4. Compare the two lists from the front. Return the last node that is the same in both.

#### Why it is correct

**What a call promises:** `findPath(node, …)` returns true exactly if the target is in the subtree of `node`, and then the path from `node` to the target was added to the list. If it returns false, the list is as it was before. For a missing node that is right. For a real node, I trust the calls for the two smaller subtrees, and add or remove only the node itself.

The two lists are the full paths, so the last shared entry is the lowest node on both.

#### Dry run

The tree of Example 1, `p = 3`, `q = 5`

```mermaid title="The example tree with p = 3 and q = 5"
flowchart TD
    N6((6)) --> N2((2))
    N6 --> N8((8))
    N2 --> N0((0))
    N2 --> N4((4))
    N8 --> N7((7))
    N8 --> N9((9))
    N4 --> N3(["p = 3"])
    N4 --> N5(["q = 5"])
```

The search for q:

| Visited | Path in the list | What happens |
|---|---|---|
| 6 | 6 | not q, try the left subtree |
| 2 | 6, 2 | not q, try the left subtree |
| 0 | 6, 2, 0 | nothing below: remove 0 again |
| 4 | 6, 2, 4 | not q, try the left subtree |
| 3 | 6, 2, 4, 3 | nothing below: remove 3 again |
| 5 | 6, 2, 4, 5 | found |

The search for p gives 6, 2, 4, 3. Compare the lists: index 0 is 6 in both, index 1 is 2, index 2 is 4, and index 3 differs. The last shared node is 4.

#### Java code

The judge provides the class `TreeNode`, so no block on this page declares it.

```java title="Approach 1: search the whole tree for both paths"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
        List<TreeNode> toP = new ArrayList<>();
        List<TreeNode> toQ = new ArrayList<>();
        findPath(root, p, toP);
        findPath(root, q, toQ);
        TreeNode lowest = root;
        for (int i = 0; i < Math.min(toP.size(), toQ.size()) && toP.get(i) == toQ.get(i); i++) {
            lowest = toP.get(i);
        }
        return lowest;
    }

    /** Adds the nodes from node down to target. Without target below node, the path stays as it was. */
    private static boolean findPath(TreeNode node, TreeNode target, List<TreeNode> path) {
        if (node == null) {
            return false;
        }
        path.add(node);
        if (node == target || findPath(node.left, target, path) || findPath(node.right, target, path)) {
            return true;
        }
        path.remove(path.size() - 1);          // the target is not below this node
        return false;
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes. Each search visits every node at most once, with constant work. For n = 10^5 that is a few hundred thousand steps in total, far below the rough guide of 10^8 per second.

#### Space complexity

**O(h) auxiliary space**, where h is the height of the tree: the two lists and the waiting calls. In a balanced tree of 10^5 nodes that is about 17 entries, in a chain up to 10^5.

The recursion is a real problem here. I ran it on chains with the default settings of OpenJDK 17 on my laptop. 10^4 nodes worked. 3 · 10^4 and 10^5 nodes ended with a `StackOverflowError` when the target was at the bottom.

#### The bridge to the next approach

> "I walk through the tree twice, once for each path, and then compare. Could one walk look for both? Each subtree could report what it found: nothing, one of the two, or already the answer. Then the paths don't have to be stored."

### Approach 2: One search for both, as in any binary tree

#### What I say out loud

> "I ask each subtree: what did you find? If the left side reports one node and the right side reports the other, they part here, and I'm the answer. If only one side reports something, I pass it up. This is the known solution for a tree without any order."

#### Intuition

The answer comes from below. A node first waits for the reports of its two children, and then decides. That order is called **postorder**. The lesson [[a6-lca|Lowest Common Ancestor]] derives this method step by step.

#### Algorithm

1. If the node is `null`, p or q, return it.
2. Ask the left and the right subtree.
3. If both return something, return this node.
4. Otherwise return the one that is not `null`, or `null`.

#### Why it is correct

**What a call promises:** it returns `null` if the subtree contains neither p nor q. If it contains one of them, it returns that one. If it contains both, it returns their LCA.

- If the node is p, the call returns it without looking further. If q is below, then p is the LCA. If not, p is the only one found. Both fit the promise.
- If both sides report a node, p and q are on different sides, so the paths part here.
- If only one side reports, everything that was found is on that side. The report is passed on unchanged.

#### Dry run

The tree of Example 1, `p = 3`, `q = 5`

| Node, in the order of finishing | From the left | From the right | Returns |
|---|---|---|---|
| 0 | `null` | `null` | `null` |
| 3 | – | – | 3, it is p |
| 5 | – | – | 5, it is q |
| 4 | 3 | 5 | 4, they part here |
| 2 | `null` | 4 | 4 |
| 7 | `null` | `null` | `null` |
| 9 | `null` | `null` | `null` |
| 8 | `null` | `null` | `null` |
| 6 | 4 | `null` | 4 |

Notice the rows for 7, 9 and 8. The answer was known, but the search still went through the whole right side.

#### Java code

```java title="Approach 2: one search for both, as in any binary tree"
// The judge provides TreeNode.
class Solution {
    public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
        if (root == null || root == p || root == q) {
            return root;
        }
        TreeNode left = lowestCommonAncestor(root.left, p, q);
        TreeNode right = lowestCommonAncestor(root.right, p, q);
        if (left != null && right != null) {
            return root;                       // one on each side
        }
        return left != null ? left : right;    // pass on what was found, or null
    }
}
```

#### Time complexity

**O(n)**: at most one call per node and per missing child. In the example there were 15 calls for 9 nodes.

#### Space complexity

**O(h) auxiliary space** on the call stack, up to 10^5 waiting calls in a chain. As in Approach 1, that overflowed the default stack in my runs from 3 · 10^4 nodes on.

#### The bridge to the next approach

> "This is what I'd write if the tree had no order. But I have a search tree, and I haven't compared a single value yet. In a search tree I never have to try both sides. One comparison tells me on which side the target is. So the path to p takes one step per level. Let me go back to the two paths, but find them that way."

### Approach 3: Follow the order to find both paths

#### What I say out loud

> "The two lists from the first version stay. Only the search changes: at each node I compare the values and go to one side. That's O(h) and not O(n)."

#### Intuition

If the target's value is smaller than the node's value, the target must be in the left subtree. So the right subtree can be ignored without a look. Nothing has to be tried and undone.

#### Algorithm

1. `pathTo(root, target)`: start at the root. While the node is not the target, add it to the list and go left or right by comparing values. At the end, add the target.
2. Compare the two lists as before.

#### Why it is correct

The BST rule says that a smaller value can only be in the left subtree, and a larger one only in the right. The target exists, so the walk arrives at it. The nodes on the way are exactly its ancestors. The comparison of the lists is unchanged.

#### Dry run

The tree of Example 1, `p = 3`, `q = 5`

| Target | At 6 | At 2 | At 4 | List |
|---|---|---|---|---|
| p = 3 | 3 < 6: left | 3 > 2: right | 3 < 4: left | 6, 2, 4, 3 |
| q = 5 | 5 < 6: left | 5 > 2: right | 5 > 4: right | 6, 2, 4, 5 |

The last shared node is 4. The nodes 0, 7, 8 and 9 were not visited.

#### Java code

```java title="Approach 3: follow the order to find both paths"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
        List<TreeNode> toP = pathTo(root, p);
        List<TreeNode> toQ = pathTo(root, q);
        TreeNode lowest = root;
        for (int i = 0; i < Math.min(toP.size(), toQ.size()) && toP.get(i) == toQ.get(i); i++) {
            lowest = toP.get(i);
        }
        return lowest;
    }

    /** All nodes from the root down to target, both included. */
    private static List<TreeNode> pathTo(TreeNode root, TreeNode target) {
        List<TreeNode> path = new ArrayList<>();
        TreeNode node = root;
        while (node != target) {
            path.add(node);
            node = target.val < node.val ? node.left : node.right;
        }
        path.add(target);
        return path;
    }
}
```

#### Time complexity

**O(h)**: two walks down and one comparison of the lists, each at most h + 1 steps. In a balanced tree of 10^5 nodes, h is 16. In a chain it is up to n − 1, so the worst case is still O(n).

#### Space complexity

**O(h) auxiliary space** for the two lists. There is no recursion any more, so a long chain only needs a longer list.

#### The bridge to the next approach

> "Look at the table. In the first columns, p and q make the same decision: left, then right. I walk the shared part twice, store it twice, and then compare it. But I can see during the walk when the decisions differ. So I send p and q down together. As long as they want the same side, I go there. The first time they don't, I'm at the answer. No lists."

### Approach 4: Send both down together, with recursion

#### What I say out loud

> "If both values are smaller than the node's value, the answer is in the left subtree, and that's the same question for a smaller tree. If both are larger, it's in the right subtree. In every other case the answer is this node."

#### Intuition

There are only three situations at a node:

```text
both smaller          both larger           neither of the two
     node                  node                    node
     /                        \                   /    \
   p, q                       p, q               p      q
 answer is on          answer is on           or node is p or q
 the left              the right              answer: this node
```

The third case includes "node is p" and "node is q". A value cannot be strictly smaller or larger than itself, so the first two conditions fail there on their own.

#### Algorithm

1. If both values are smaller than `root.val`, return the answer for `root.left`.
2. If both are larger, return the answer for `root.right`.
3. Otherwise return `root`.

#### Why it is correct

**What a call promises:** if p and q are both in the subtree of `root`, it returns their LCA.

- **Both smaller:** both are in the left subtree. Then `root.left` is a common ancestor that is lower than `root`. So the LCA is in the left subtree, and the call for it gets a smaller tree and keeps its promise.
- **Both larger:** the same on the right.
- **Otherwise:** `root` is a common ancestor, since both are in its subtree. No lower node can be one. If one is on the left and the other on the right, every lower node has at most one of them below it. If `root` is p itself, every lower node is below p and cannot be its ancestor.

It ends, because each call goes one level down, and at the latest it stops at p or q.

#### Dry run

The tree of Example 1, `p = 3`, `q = 5`

| Call for | 3 and 5 compared with the node | Decision |
|---|---|---|
| 6 | both smaller | go left |
| 2 | both larger | go right |
| 4 | 3 is smaller, 5 is larger | return 4 |

The two waiting calls pass node 4 up unchanged.

#### Java code

```java title="Approach 4: send both down together, recursive"
// The judge provides TreeNode.
class Solution {
    public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
        if (p.val < root.val && q.val < root.val) {
            return lowestCommonAncestor(root.left, p, q);
        }
        if (p.val > root.val && q.val > root.val) {
            return lowestCommonAncestor(root.right, p, q);
        }
        return root;                           // they part here, or root is p or q
    }
}
```

#### Time complexity

**O(h)**: one call per level down to the answer, with at most four comparisons each. It stops at the LCA, so it is often shorter than a walk to p.

#### Space complexity

**O(h) auxiliary space** on the call stack. The calls wait for nothing but a value to pass on. Java keeps them all the same. On a chain of 10^5 nodes with p and q at the bottom, this version ended with a `StackOverflowError` in my run with default settings. The same happened with 3 · 10^4 nodes, while 10^4 worked.

#### The bridge to the next approach

> "The statement allows 10^5 nodes and doesn't promise balance. So the recursion can fail on a legal input. And it isn't needed: after a call returns, there's nothing left to do. Such a call is called a tail call. Instead of calling the method for the child, I move a reference to the child and repeat."

### Approach 5: Send both down together, with a loop (recommended)

#### What I say out loud

> "One reference starts at the root. Both values smaller: go left. Both larger: go right. Otherwise return the node. That's the same decision as before, without recursion. It needs one reference, whatever the shape of the tree."

#### Intuition

Think of p and q as two people who walk down from the root together. Each reads the value at a node and knows which way to go. As long as they choose the same way, they stay together. The place where they say goodbye is the lowest common ancestor. It is also the place where one of them has arrived.

#### Algorithm

1. Start with `node = root`.
2. If both values are smaller than `node.val`, set `node = node.left`.
3. If both are larger, set `node = node.right`.
4. Otherwise return `node`.

#### Why it is correct

**The invariant:** both p and q are in the subtree of `node`. So `node` is always a common ancestor.

- **At the start** it holds, because both are in the tree.
- **Each step keeps it.** Both smaller means that both are in the left subtree. Both larger means that both are in the right one.
- **At the stop** no lower node is a common ancestor, for the reason given in Approach 4.
- **It never reaches `null`.** The subtree of `node` contains p and q, so it isn't empty.

**The 20-second version to say to the interviewer:**

> "Both nodes are always below the node where I stand. If both values are on the same side, I follow them, because then the child is a lower common ancestor. If they are on different sides, or I'm standing on one of them, nothing below me can be above both. So this is the lowest."

#### Dry run

The tree of Example 1, `p = 3`, `q = 5`

```text
node = 6    3 < 6 and 5 < 6     both left       0  2  3  4  5 | 6  7  8  9
node = 2    3 > 2 and 5 > 2     both right      0 | 2 | 3  4  5
node = 4    3 < 4 but 5 > 4     they part       3 | 4 | 5
return 4
```

The right part shows the values in the subtree of `node`, sorted. Notice that p and q always stay in the part that is left, and that the answer is the first node whose value lies between them.

#### Java code

```java title="Approach 5: send both down together, iterative (recommended)"
// The judge provides TreeNode.
class Solution {
    public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q) {
        TreeNode node = root;
        while (true) {                         // ends at p or q at the latest
            if (p.val < node.val && q.val < node.val) {
                node = node.left;
            } else if (p.val > node.val && q.val > node.val) {
                node = node.right;
            } else {
                return node;                   // they part here, or node is p or q
            }
        }
    }
}
```

#### Time complexity

**O(h)**: one round per level, from the root to the LCA. In a balanced tree of 10^5 nodes that is at most 17 rounds. In a chain it can be almost n rounds: 10^5, which is still tiny compared with the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(1) auxiliary space**: one reference. The chain of 10^5 nodes, which overflows the call stack in the recursive versions, is no problem.

## 5. Comparison table

n = number of nodes, h = height of the tree in links (about log₂ n if balanced, n − 1 for a chain). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search the whole tree for both paths | O(n) | O(n) | O(h) lists and call stack |
| 2. One search for both | O(n) | O(n) | O(h) call stack |
| 3. Follow the order to find both paths | O(h) | O(h), up to O(n) | O(h) lists |
| 4. Both down together, recursive | O(h) | O(h), up to O(n) | O(h) call stack |
| 5. Both down together, loop | O(h) | O(h), up to O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search the whole tree for both paths | Follows the definition; gives the paths too | Two searches of the whole tree; deep recursion | As the first idea |
| 2. One search for both | Works for every binary tree | Ignores the order; visits everything; deep recursion | When the tree is not a search tree |
| 3. Follow the order to find both paths | O(h) and easy to explain | Stores what it could decide on the way | When you need the paths, for example for the distance |
| 4. Both down together, recursive | Reads like the definition | Can overflow the call stack on a long chain | When the tree is known to be balanced |
| 5. Both down together, loop | O(1) memory, any shape | None for this problem | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. It is shorter than the general solution, and it answers the question that the word "search" in the statement is asking.

**Is it optimal?** For a plain BST, yes. The memory is constant. The time is the length of the path to the answer, and without extra links or stored data there is no other way to reach a node than through its ancestors.

**When another one is better:** if the tree is not sorted, only Approaches 1 and 2 work. If you ask many questions on one deep tree that never changes, prepare it once (section 10).

**When to stop:** as soon as the loop is written and you have traced the case where p is above q. This problem has no hidden second level. Use the time for the general tree, which is the usual next question.

## 7. Interview script: code it and test it

### What I say while coding

> "`node` starts at the root. The loop has no condition of its own. It always ends, because it stops at p or q at the latest."

> "First test: both values smaller. I write `<` and not `<=`. If `node` is p, the test must fail, because then p is the answer."

> "Second test: the same with larger. I don't need to know which of p and q is smaller, since both tests look at both values."

> "In every other case I return `node`. That one line covers three cases: they part, `node` is p, `node` is q."

### Testing out loud

All with the tree `[6, 2, 8, 0, 4, 7, 9, null, null, 3, 5]`, unless I say otherwise.

**Normal case:** p = 7, q = 9. At 6, both are larger: go right. At 8, 7 is smaller and 9 is larger. Return 8. Correct.

**p above q:** p = 2, q = 4. At 6, both are smaller: go left. At 2, 2 is not larger than itself, so neither test holds. Return 2. Correct.

**Exchanged:** p = 4, q = 2. The same two steps, return 2. Correct.

**One of them is the root:** p = 6, q = 5. At 6, p is not smaller than 6. Return 6 in the first round. Correct.

**Different sides of the root:** p = 2, q = 8. 2 is smaller than 6 and 8 is larger. Return 6. Correct.

**Two nodes:** `[2, 1]`, p = 2, q = 1. At 2, p is equal. Return 2. Correct.

**The ends of the range:** `[0, -1000000000, 1000000000]` with the two children. One is smaller, one is larger. Return 0. I only compare, so nothing overflows. Correct.

**A chain of 10^5 nodes** with p and q at its end: the loop goes down node by node and returns the upper one of the two. No call stack is involved. Correct.

## 8. Time plan for the interview

The solution is a few lines long. In a 45-minute interview, expect the general binary tree as the second part.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Own ancestor? Both in the tree? Any order of p and q? |
| Example by hand | 2 min | One pair that parts, one pair where p is above q |
| Ideas | 3 min | Two paths, then "walk down together" |
| Code | 3 min | Approach 5 |
| Trace | 3 min | p above q, exchanged, root |
| General binary tree | 8–10 min | Code Approach 2 and explain what a call returns |
| Follow-ups | the rest | Parent links, missing nodes, many questions |

**Where the time should go:** into the reason why the first parting node is the lowest. The code alone takes three minutes, and an interviewer will want to hear the argument.

**If you get stuck:**

1. Draw the paths from the root to p and to q in two colours. The answer is the last node with both colours.
2. If you can't see how to use the order, write down for each node of the drawing whether p and q are smaller or larger.
3. If your code fails when p is above q, look for `<=`. It walks past the answer.

## 9. Interviewer challenges

### About correctness

#### Why is the first node where they part the lowest common ancestor? Couldn't there be a lower one?

**What they are testing:** whether you can argue about "lowest", and not only about "common".

**How to reason:** suppose there is a lower one. In which subtree would it be?

**What I say:** "Say I stop at 4, with 3 on the left and 5 on the right. A lower common ancestor would be inside the left or the right subtree of 4. Inside the left one, everything below it is smaller than 4, so 5 isn't there. On the right it's the same with 3. So no node below 4 has both."

**Nuance:** the case where the node is p itself needs its own sentence. Nodes below p can't be ancestors of p.

#### What if p or q might not be in the tree?

**What they are testing:** whether you know what your solution takes for granted.

**How to reason:** the loop only compares values. It never checks that it has seen p.

**What I say:** "My loop would still return a node, or run into `null` if both are missing. For the example tree with p = 3 and a value 100 that isn't there, it stops at 6. To be safe, I'd find the split node, and then search for p and for q from there. Both searches are O(h). If one fails, I return `null`."

**Nuance:** the general solution of Approach 2 has the same gap. When it returns p, it doesn't say whether q is below p or missing.

### About implementation

#### A common shortcut is `(node.val - p.val) * (node.val - q.val) > 0`. Is it right?

**What they are testing:** overflow.

**How to reason:** the product is positive if both differences have the same sign. How large can it get?

**What I say:** "The idea is right, but the product doesn't fit in an `int`. For the tree `[0, -1000000000, 1000000000]` with the two children, the product should be −10^18. As an `int` it comes out positive, and the loop goes on to the wrong side. It returns −1000000000 instead of 0. With `long` it works: each difference is at most 2 · 10^9, so the product is at most 4 · 10^18, which fits. But two comparisons are easier to read."

**Nuance:** the differences alone fit in an `int` here, since 2 · 10^9 is below 2,147,483,647. That is luck of the limits, not a rule.

#### Why not recursion? It's shorter.

**What they are testing:** whether you connect the constraints with the call stack.

**How to reason:** how many calls wait at the same time, in the worst shape?

**What I say:** "One per level. In a balanced tree of 10^5 nodes that's 17, no problem. But a chain is allowed. When I tried it with 10^5 nodes in a chain and the default stack, Java threw a `StackOverflowError`. The loop does the same steps with one reference."

**Nuance:** some languages turn a tail call into a jump, and then the recursive version is as good as the loop. The Java compiler doesn't do that.

## 10. Follow-up questions the interviewer might ask

**"The tree is not a search tree."**
Use Approach 2. A comparison no longer tells where p and q are, so the search has to look at both sides. O(n) time, O(h) memory.

**"Every node has a link to its parent, and you don't get the root."**
Climb from p to the top and count its depth. Do the same for q. Move the deeper one up until both have the same depth. Then climb together until they meet. O(h) time, O(1) memory. It works for any tree.

**"How far apart are p and q?"**
Find the LCA. Then count the steps from it down to p and down to q, and add them. O(h) time, O(1) memory.

**"The LCA of k nodes in a search tree."**
Only the smallest and the largest value matter, because every other value lies between them. Find both, then use the same loop. O(k + h) time, O(1) memory.

**"Many questions on the same tree, which is a long chain."**
Then O(h) per question is slow. Prepare for each node its ancestors at the distances 1, 2, 4, 8 and so on. This is called binary lifting, and the lesson [[a6-lca|Lowest Common Ancestor]] explains it. O(n log n) time and memory to prepare, O(log n) per question.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Writing the general solution and stopping there.** It is correct, but it ignores the only extra information that you were given.
- **Searching for p first and then for q.** You never have to reach either of them. Their values are enough.
- **Calling it O(log n).** The statement does not say that the tree is balanced.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Using `<=` and `>=`
> With `<=`, the loop walks past the answer when it stands on p or q. For p = 2 and q = 4 in the example tree, it goes from 2 to 4 to 3 and returns 3 instead of 2. For p = 6 and q = 5, it runs out of the tree. Pairs that lie on two sides of their LCA still come out right, so Example 1 hides the mistake.

> [!MISTAKE] Assuming that p is the smaller one
> A loop that goes left if `q.val < node.val` and right if `p.val > node.val` works when p < q. For p = 8 and q = 2 it goes left from 6 to 2, then right, and so on until it leaves the tree. It should return 6 in the first round. Either order the two values first, or test both values each time.

- **Testing only one value:** `if (p.val < node.val)` follows p alone and ends at p.
- **Returning a new node** with the right value. The judge wants the node of the tree.
- **Multiplying the differences as `int`:** see the challenge in section 9.

## 12. Pattern recognition

**The pattern:** one walk down a search tree with a decision per node, until the two targets need different directions.

**Signals in the problem statement:**

- "Binary search tree" and a question about two of its nodes.
- An answer that lies between two values in sorted order.
- A question about ancestors, which always means paths from the root.

**Related problems in this list:**

- [[nc-insert-into-a-bst|Insert into a BST]]: the same walk for one value.
- [[nc-validate-bst|Validate BST]]: the same picture of a range of values that gets smaller on the way down.
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: uses the sorted order instead of single comparisons.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: a longest path also has one highest node where its two arms meet.

**Takeaway:** in a search tree you rarely have to search for things. Compare values, and walk to the place where the answer must be.

## 13. 60-second revision card

**Key insight:** walk down from the root while p and q lie on the same side. The first node where they don't is the answer.

**Invariant:** p and q are both in the subtree of `node`.

**Complexity:** O(h) time, O(1) memory. h is about log₂ n in a balanced tree and n − 1 in a chain.

**Code skeleton:**

```java title="LCA in a BST, the body of the method" fragment="public TreeNode lowestCommonAncestor(TreeNode root, TreeNode p, TreeNode q)"
TreeNode node = root;
while (node != null) {
    if (p.val < node.val && q.val < node.val) node = node.left;
    else if (p.val > node.val && q.val > node.val) node = node.right;
    else return node;
}
```

**Main traps:**

- Strict comparisons: p can be the answer.
- p and q come in any order.
- Return the node, not a copy.
- Recursion can be 10^5 calls deep.

**What to say in one breath:** "Both nodes are below the root. If both values are smaller, I go left, if both are larger, I go right, and p and q stay below me. At the first node where they part, or where I stand on one of them, no lower node can have both. That's the answer, in O(h) time and O(1) memory."
