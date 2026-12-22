---
problemId: nc-kth-smallest-element-in-a-bst
title: Kth Smallest Element In a BST
source: neetcode
sourceUrl: https://leetcode.com/problems/kth-smallest-element-in-a-bst/
difficulty: medium
patterns: [trees, binary-search-tree, inorder-traversal, stack]
relatedLessons: [a6-bst, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a **binary search tree** (BST) and a number k. In a BST, every value in the left subtree of a node is smaller than the node's value, and every value in its right subtree is larger.

Imagine all values of the tree written in a row from small to large. Return the k-th one. Counting starts at 1, so k = 1 asks for the smallest value.

The trees below are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [3, 1, 4, null, 2]`, `k = 1`
- Output: `1`
- Why: the values in order are 1, 2, 3, 4. The first one is 1.

**Example 2**

- Input: `root = [5, 3, 6, 2, 4, null, null, 1]`, `k = 3`
- Output: `3`
- Why: the values in order are 1, 2, 3, 4, 5, 6. The third one is 3.

**What the problem statement guarantees**

- The tree has n nodes, and 1 ≤ k ≤ n ≤ 10^4. So the answer always exists.
- Every value lies between 0 and 10^4.

The statement also asks a follow-up: what would you change if the tree is modified often and this question is asked often?

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the tree of Example 2 and number its nodes from smallest to largest by hand.
3. Watch your finger: in which order does it move over the drawing?
4. Write a first version that is correct, even if it does too much work.
5. Then ask: how many nodes does my code touch when k is 1?

> [!HINT] Hint 1: a small nudge
> Stand at the root. Which nodes come before the root in sorted order, and where in the drawing are they?

> [!HINT] Hint 2: the kind of tool you need
> There is a way to walk through a binary tree that finishes the whole left subtree, then takes the node, then the right subtree. What does that order mean in a search tree?

> [!HINT] Hint 3: almost the whole plan
> Go left as far as you can and remember the nodes you pass on a stack. The top of the stack is the next value in sorted order. Take it, count it, and stop when you have counted k. Otherwise go to its right child and go left again from there.

**Check yourself before revealing the walkthrough**

- [ ] My code returns 3 for Example 2
- [ ] It also works when the k-th node has to be reached through a right child, as with `[3, 1, 4, null, 2]` and k = 2
- [ ] I can say how many nodes my code touches for k = 1
- [ ] I have an idea for a tree that changes all the time

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get a binary search tree and a number k. I return the k-th smallest value. Is k counted from 1?

**Interviewer:** From 1.

**Me:** Can k be larger than the number of nodes, or can the tree be empty?

**Interviewer:** No. k is between 1 and n.

**Me:** Then an answer always exists, and I need no "not found" result. Are all values different? If 2 appeared twice, I'd have to ask whether it counts twice.

**Interviewer:** They are all different.

**Me:** Is the tree balanced? I mean, is its height close to log n?

**Interviewer:** Don't count on it.

**Me:** So in the worst case it is one long chain, with a height of about n. I'll keep that in mind for the running time and for recursion. Do you ask once per tree, or many times on the same tree?

**Interviewer:** Once. We can talk about many questions later.

**Me:** Good. Let me take a small tree.

> The root is 5. Its children are 3 and 6. Node 3 has the children 2 and 4. Node 2 has a left child 1.

**Me:** For k = 3, I look for the smallest value first. That is as far left as possible: 1. Then comes its parent 2, then 3. That's the third one, so the answer is 3. I never looked at 4 or 6. That tells me a good solution shouldn't have to look at them either.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n | The tree is not empty and the answer exists. No special return value. |
| n ≤ 10^4 | Even sorting all values is fast enough. The interview is about using the order of the tree. |
| 0 ≤ value ≤ 10^4 | Everything fits in an `int`. No arithmetic on values is needed. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All values are different | "k-th smallest" has one meaning. The statement does not say this in words. |
| The tree may be unbalanced | The height h can be n − 1. I state my costs with h, not with log n. |
| One question per tree | Preparing extra data does not pay off yet. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree must stay as it is | The caller did not ask for a change, and I don't need one. |

### Edge cases I will keep in mind

- One node, k = 1.
- k = n: the largest value, so nearly the whole tree must be passed.
- The answer is a right child: `[3, 1, 4, null, 2]` with k = 2.
- A chain to the left, `[3, 2, null, 1]`, and a chain to the right, `[1, null, 2, null, 3]`.

## 4. Think out loud: from first idea to best solution

> "Without thinking about the tree, I can collect all values, sort them, and take the k-th. But a search tree already contains the sorted order. If I walk through it in the right way, no sort is needed. And if I count while I walk, I can stop as soon as I have seen k values."

### Approach 1: Collect all values, then sort

#### What I say out loud

> "The first version treats the tree as a bag of numbers. I visit every node, put the values into a list, sort the list and return the entry at index k minus 1. It would work for any binary tree. That's a sign that I'm not using what I was given."

#### Intuition

A sorted list answers the question directly: the k-th smallest value is at index k − 1, because list indices start at 0. The order in which the values were collected does not matter.

To visit every node I use **[[a1-recursion|recursion]]**: the method handles one node and calls itself for the left and the right subtree.

#### Algorithm

1. `collect(node)`: if there is no node, return. Otherwise add its value and call `collect` for both children.
2. Sort the list.
3. Return the entry at index k − 1.

#### Why it is correct

The call `collect(node)` promises one thing: it adds every value of the subtree of `node` exactly once. For a missing node there is nothing to add. For a real node it adds the node's own value, and the calls for the children add the rest. I may trust these calls, because each one works on a smaller subtree and the smallest case is right.

After the sort, exactly k − 1 values stand before the entry at index k − 1. All values are different, so this entry is the k-th smallest.

#### Dry run

`root = [5, 3, 6, 2, 4, null, null, 1]`, `k = 3`

```mermaid title="The tree of Example 2; node 1 is the left child of node 2"
flowchart TD
    A((5)) --> B((3))
    A --> C((6))
    B --> D((2))
    B --> E((4))
    D --> F((1))
```

| Step | List |
|---|---|
| collected: node first, then left, then right | 5, 3, 2, 1, 4, 6 |
| sorted | 1, 2, 3, 4, 5, 6 |
| entry at index 2 | 3 |

#### Java code

The judge provides the class `TreeNode`, so no block on this page declares it.

```java title="Approach 1: collect and sort"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public int kthSmallest(TreeNode root, int k) {
        List<Integer> values = new ArrayList<>();
        collect(root, values);
        Collections.sort(values);
        return values.get(k - 1);
    }

    private static void collect(TreeNode node, List<Integer> values) {
        if (node == null) {
            return;
        }
        values.add(node.val);
        collect(node.left, values);
        collect(node.right, values);
    }
}
```

#### Time complexity

**O(n log n)**, where n is the number of nodes. Visiting the nodes takes O(n). The sort needs O(n log n) comparisons and dominates. For n = 10^4 that is about 10^4 · 14 = 140,000 comparisons, far below the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary space** for the list, plus temporary memory of the sort. The recursion adds one waiting call per level, O(h), where h is the height of the tree. In a chain, h is n − 1.

#### The bridge to the next approach

> "What am I paying for? The sort. It finds out the order of the values from nothing. But the tree knows the order: everything on the left of a node is smaller, everything on the right is larger. A heap with k entries would make the sort cheaper, but it would ignore that knowledge too."

> "So can I collect the values in an order that is already sorted? At each node, all smaller values must come first, and they are all in the left subtree. Then the node. Then the right subtree. That is one small change: the line that adds the value moves between the two calls."

### Approach 2: Walk in sorted order into a list

#### What I say out loud

> "I collect the left subtree first, then the node, then the right subtree. In a search tree that gives me the values from small to large. The sort is gone. The k-th value is again at index k minus 1."

#### Intuition

The order "left subtree, node, right subtree" is called **inorder traversal**. See [[a6-dfs|Tree DFS]] for its relatives.

In a BST it produces a sorted list, as the lesson [[a6-bst|Binary Search Trees]] shows. Look at node 3 in the example:

```text
     values in the           the node      values in the
     left subtree             itself       right subtree
        1, 2                    3                4
     all smaller than 3                    all larger than 3
```

The same holds inside the left part and inside the right part, down to single nodes.

#### Algorithm

1. `inorder(node)`: if there is no node, return.
2. Call `inorder(node.left)`, add the node's value, call `inorder(node.right)`.
3. Return the entry at index k − 1.

#### Why it is correct

The promise of a call is now stronger: `inorder(node)` adds the values of the subtree **in ascending order**. No node, no values: true. Otherwise I trust the calls for the two smaller subtrees. The left one adds a sorted run of values that are all smaller than the node. Then comes the node. Then a sorted run of values that are all larger. Put together, the three pieces are sorted.

#### Dry run

`root = [5, 3, 6, 2, 4, null, null, 1]`, `k = 3`

| Value added | List afterwards |
|---|---|
| 1 | 1 |
| 2 | 1, 2 |
| 3 | 1, 2, 3 |
| 4 | 1, 2, 3, 4 |
| 5 | 1, 2, 3, 4, 5 |
| 6 | 1, 2, 3, 4, 5, 6 |

The entry at index 2 is 3. It was in the list after three steps. The last three steps did not matter.

#### Java code

```java title="Approach 2: inorder into a list"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public int kthSmallest(TreeNode root, int k) {
        List<Integer> sorted = new ArrayList<>();
        inorder(root, sorted);
        return sorted.get(k - 1);
    }

    private static void inorder(TreeNode node, List<Integer> sorted) {
        if (node == null) {
            return;
        }
        inorder(node.left, sorted);
        sorted.add(node.val);              // everything smaller is already in the list
        inorder(node.right, sorted);
    }
}
```

#### Time complexity

**O(n)**: one call per node and one per missing child, each with constant work. That holds for every k, also for k = 1.

#### Space complexity

**O(n) auxiliary space** for the list, plus O(h) for the recursion.

#### The bridge to the next approach

> "The dry run shows the waste. The answer was there after three values, and I went on to collect three more. And I keep a whole list to read one entry of it. I don't need the list. I need to know how many values I have passed. So I count down from k, and when the counter reaches zero, I'm standing on the answer. Then the walk should stop."

### Approach 3: Recursive walk that counts and stops

#### What I say out loud

> "The walk stays the same, but instead of adding to a list I lower a counter. When it hits zero, I store the value. The hard part is stopping. A `return` ends only the current call. All the calls above it are still waiting, and each of them would continue with its own node and its right subtree. So each call has to check whether the answer was found below it."

#### Intuition

`remaining` says how many values are still to be counted, including the answer. All calls must see the same counter, so it is a field of the class and not a parameter. A parameter of type `int` is copied for each call. A call could lower its own copy, and the caller would never notice.

#### Algorithm

1. Set `remaining = k` and start the walk.
2. In each call: stop if there is no node or if `remaining` is 0.
3. Walk through the left subtree. If `remaining` is 0 afterwards, return.
4. Count this node: lower `remaining`. If it is 0 now, store the value and return.
5. Walk through the right subtree.

#### Why it is correct

The nodes are counted in ascending order, for the same reason as in Approach 2. So `remaining` reaches 0 at the k-th smallest node, and its value is stored. After that no call counts another node, because step 2 and step 3 check the counter first. The stored value is never overwritten.

#### Dry run

`root = [5, 3, 6, 2, 4, null, null, 1]`, `k = 3`. Indentation shows which call is inside which.

```text
inorder(5)
  inorder(3)
    inorder(2)
      inorder(1)
        inorder(null)           returns at once
        count 1                 remaining 3 -> 2
        inorder(null)           returns at once
      count 2                   remaining 2 -> 1
      inorder(null)             returns at once
    count 3                     remaining 1 -> 0, answer = 3, return
  back in 5: remaining is 0     return, do not count 5
```

Notice the last line. Node 5 is on the way back, and without the check it would go on. There were 7 calls. Nodes 4 and 6 were never visited.

#### Java code

```java title="Approach 3: recursive inorder that stops"
// The judge provides TreeNode.
class Solution {
    private int remaining;                 // values still to count, the answer included
    private int answer;

    public int kthSmallest(TreeNode root, int k) {
        remaining = k;
        inorder(root);
        return answer;
    }

    private void inorder(TreeNode node) {
        if (node == null || remaining == 0) {
            return;
        }
        inorder(node.left);
        if (remaining == 0) {
            return;                        // found in the left subtree: unwind
        }
        remaining--;
        if (remaining == 0) {
            answer = node.val;
            return;
        }
        inorder(node.right);
    }
}
```

#### Time complexity

**O(h + k).** The walk first goes down to the smallest node, at most h steps. After that it counts k nodes, and the steps between them stay inside the part that is already counted, or on the way back up. For k = n this is O(n). For small k in a balanced tree it is much less: with n = 10^4 nodes, height 13 and k = 1, I counted 15 calls. The version with the list makes 20,001 calls there, one per node and one per missing child.

#### Space complexity

**O(h) auxiliary space** on the call stack: about log₂ n waiting calls in a balanced tree, and n in a chain. I ran the maximum, a chain of 10^4 nodes. It finishes with the default settings of OpenJDK 17 on my laptop, but the possible depth depends on the JVM and its settings, so I would not promise it elsewhere.

#### The bridge to the next approach

> "This does no wasted work any more. What bothers me is the shape of the code. Two fields that live outside the method, and three checks whose only purpose is to stop. Stopping is hard because the waiting calls are not under my control."

> "What do these waiting calls hold? Each one holds a node whose left side is being worked on. I can keep these nodes on my own stack. Then the whole walk is one loop in one method, and stopping is a single `return`."

### Approach 4: Walk with my own stack and stop at k (recommended)

#### What I say out loud

> "I keep a stack of nodes that I have passed but not counted yet. I go left as far as possible and push everything on the way. The top of the stack is then the smallest value that is not counted. I pop it and count it. If it is the k-th, I return it. If not, the next larger values are in its right subtree, so I step to the right child and go left from there again."

#### Intuition

The stack answers the question "where do I continue?". Every node on it has the same status: its left side is finished or being worked on, and the node itself still has to be counted.

After the first descent, the example looks like this. The stack is drawn next to the tree.

```text
            5                   stack
           / \
          3   6                 | 1 |  <- top: smallest value
         / \                    | 2 |
        2   4                   | 3 |
       /                        | 5 |  <- bottom
      1                         +---+
```

Notice that the stack is sorted from top to bottom. Each node on it is the parent, or a higher ancestor, of the one above it, and we always went left from it. So it is larger than everything above it.

This is the stack version of inorder. [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]] builds it for a full walk.

#### Algorithm

1. Start with `node = root` and an empty stack.
2. While `node` exists: push it and go to its left child.
3. Pop the top node and lower `k` by 1.
4. If `k` is 0, return the value of the popped node.
5. Otherwise set `node` to its right child, which may be missing, and go to step 2.

#### Why it is correct

**The invariant**, true before every pop: the uncounted nodes are exactly the nodes on the stack and the nodes in their right subtrees, and the stack is sorted with the smallest value on top.

- **At the first pop** the stack holds the leftmost path. Every other node hangs in the right subtree of a node on this path.
- **The popped node is the smallest uncounted one.** It is smaller than the rest of the stack. The nodes in its own right subtree are larger than it. The nodes in the right subtrees of the others are larger than those others.
- **It stays true.** After the pop, only the right subtree of the popped node has lost its place. The next descent puts the leftmost path of that subtree on the stack. Its values are larger than the popped one, but smaller than the rest of the stack, because the whole subtree lies to the left of those nodes.

So the pops come in ascending order, and the k-th pop gives the answer. Because k ≤ n, the stack is never empty at a pop.

**The 20-second version to say to the interviewer:**

> "The stack holds the nodes I still owe a visit, smallest on top. Popping gives me the next value in sorted order. Its successors are in its right subtree, so I push the leftmost path of that subtree. The k-th pop is the answer, and I never touch what comes after it."

#### Dry run

`root = [5, 3, 6, 2, 4, null, null, 1]`, `k = 3`

| Stack before the pop (top first) | Popped | k after | Decision |
|---|---|---|---|
| 1, 2, 3, 5 | 1 | 2 | not yet; 1 has no right child, so nothing is pushed |
| 2, 3, 5 | 2 | 1 | not yet; 2 has no right child |
| 3, 5 | 3 | 0 | k is 0: return 3 |

Nodes 4 and 6 were never pushed. For k = 4, the third row would continue with the right child of 3. Node 4 is pushed on top of 5 and popped next.

#### Java code

```java title="Approach 4: iterative inorder with a stack (recommended)"
import java.util.ArrayDeque;
import java.util.Deque;

// The judge provides TreeNode.
class Solution {
    public int kthSmallest(TreeNode root, int k) {
        Deque<TreeNode> stack = new ArrayDeque<>();
        TreeNode node = root;
        while (true) {                     // ends at the k-th pop, because k <= n
            while (node != null) {
                stack.push(node);
                node = node.left;
            }
            node = stack.pop();            // the smallest value not counted yet
            k--;
            if (k == 0) {
                return node.val;
            }
            node = node.right;             // the next larger values are here, or up the stack
        }
    }
}
```

#### Time complexity

**O(h + k) in the worst case.** Count the pushes. A pushed node is either popped, which happens k times, or still on the stack at the end. Those left over all lie on the path from the root to the answer, so there are at most h of them. That gives at most h + k pushes, and everything else is constant work per push or pop.

For a balanced tree with n = 10^4 and k = 1, I counted 14 pushes. For k = 5000 it is 5001. In a left chain, the first descent pushes all n nodes, also for k = 1. So the worst case over all trees is O(n).

#### Space complexity

**O(h) auxiliary space** for the stack: about log₂ n nodes in a balanced tree, up to n in a left chain. In a right chain the stack never holds more than one node. The memory comes from the heap and not from the call stack, so a long chain cannot cause a `StackOverflowError`.

#### The bridge to the next approach

> "For one question I'm done. The follow-up is different: the tree changes often, and the question comes often. A large k in the middle of the tree costs me thousands of steps every time. All those steps only count nodes. If each node knew how many nodes are below it, I could skip a whole subtree with one subtraction."

### Alternative: Store the size of every subtree (for many questions on a changing tree)

#### What I say out loud

> "Each node stores how many nodes its subtree has. At a node, I look at the size of the left subtree. If k is at most that size, the answer is on the left. If k is exactly one more, this node is the answer. Otherwise I skip the left side and this node, reduce k by that many, and go right. That's one path down. And an insertion or deletion only changes sizes along one path."

#### Intuition

This is the same decision as in **binary search**, with positions instead of values.

```mermaid title="Subtree sizes in the example; looking for k = 4"
flowchart TD
    A["5, size 6"] -->|"k = 4, left size 4: go left"| B["3, size 4"]
    A --> C["6, size 1"]
    B --> D["2, size 2"]
    B -->|"k = 4, left size 2: go right with k = 1"| E["4, size 1"]
    D --> F["1, size 1"]
```

Notice the second step. The left subtree of 3 has two nodes, and 3 itself is one more. These three are smaller than everything on the right, so the fourth smallest of the whole is the first smallest on the right.

A tree whose nodes store sizes like this is called an **order statistic tree**.

#### Algorithm

1. Build a copy of the tree in which every node knows the size of its subtree.
2. Start at the root. Let `smaller` be the size of the left subtree.
3. If k ≤ `smaller`, go left with the same k.
4. If k = `smaller` + 1, return this value.
5. Otherwise go right with k − `smaller` − 1.

#### Why it is correct

At each node, the statement "the answer is the k-th smallest value of this subtree" is true. It holds at the root. In sorted order the subtree is: `smaller` values from the left, then the node, then the right side. So k falls into exactly one of the three parts, and the new k is the position inside that part.

#### Dry run

`root = [5, 3, 6, 2, 4, null, null, 1]`

| Question | Node | k here | `smaller` | Decision |
|---|---|---|---|---|
| k = 3 | 5 | 3 | 4 | 3 ≤ 4: go left |
| | 3 | 3 | 2 | 3 = 2 + 1: return 3 |
| k = 4 | 5 | 4 | 4 | 4 ≤ 4: go left |
| | 3 | 4 | 2 | go right with 4 − 3 = 1 |
| | 4 | 1 | 0 | 1 = 0 + 1: return 4 |

#### Java code

The judge's `TreeNode` has no field for the size, so the code copies the tree into its own node type. In a real system the size would live in the tree's nodes from the start.

```java title="Alternative: subtree sizes"
// The judge provides TreeNode.
class Solution {
    public int kthSmallest(TreeNode root, int k) {
        return select(withSizes(root), k);
    }

    /** One path from the root down: O(h). */
    private static int select(SizedNode node, int k) {
        while (true) {
            int smaller = size(node.left);
            if (k <= smaller) {
                node = node.left;
            } else if (k == smaller + 1) {
                return node.val;
            } else {
                k -= smaller + 1;          // skip the left subtree and this node
                node = node.right;
            }
        }
    }

    /** Copies the tree once; every node of the copy knows the size of its subtree. */
    private static SizedNode withSizes(TreeNode node) {
        return node == null ? null : new SizedNode(node.val, withSizes(node.left), withSizes(node.right));
    }

    private static int size(SizedNode node) {
        return node == null ? 0 : node.size;
    }

    private static class SizedNode {
        final int val;
        final SizedNode left;
        final SizedNode right;
        final int size;

        SizedNode(int val, SizedNode left, SizedNode right) {
            this.val = val;
            this.left = left;
            this.right = right;
            this.size = size(left) + 1 + size(right);
        }
    }
}
```

#### Time complexity

**O(n)** to prepare the sizes once, then **O(h) per question**, for any k. For a single question this is worse than Approach 4. An insertion adds 1 to the size of every node on its path, and a deletion subtracts 1, so both stay O(h).

O(h) is only good if h is small. A tree that changes often should therefore also balance itself, as red-black trees do. Then h is O(log n), and a question with n = 10^4 needs a few dozen steps at most.

#### Space complexity

**O(n)**: one number per node, and here also the copied nodes. Building the copy uses O(h) call stack. A question itself needs O(1).

## 5. Comparison table

n = number of nodes, h = height of the tree in edges (about log₂ n if balanced, n − 1 for a chain). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Collect, then sort | O(n log n) | O(n log n) | O(n) |
| 2. Inorder into a list | O(n) | O(n) | O(n) |
| 3. Recursive walk that stops | O(h + k) | O(h + k) | O(h) call stack |
| 4. Own stack, stop at k | O(h + k) | O(h + k) | O(h) |
| Alternative: subtree sizes | O(n) once, O(h) per question | O(n) once, O(h) per question | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Collect, then sort | Works for any binary tree | Ignores the order in the tree | As a first sentence, or if the tree is not a search tree |
| 2. Inorder into a list | Very short, hard to get wrong | Reads all nodes even for k = 1 | When you need many values of k and the tree never changes |
| 3. Recursive walk that stops | Touches only what it must | Two fields and extra checks to stop; deep recursion on a chain | If you are more fluent with recursion |
| 4. Own stack, stop at k | One method, stops with `return`, no deep recursion | The loop takes practice | The answer |
| Alternative: subtree sizes | O(h) for any k, survives changes | Extra field that every change must maintain | Many questions on a tree that changes |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Name Approach 2 first, because it contains the main idea in one sentence: inorder of a search tree is sorted. Then say that you want to stop early, and write the loop.

**Is it optimal?** For one question on a plain tree, essentially yes. To know that a value is the k-th smallest, you have to know that k − 1 nodes are smaller, and without stored sizes you have to visit them to count them. You also have to walk down to the smallest one. That is the h + k.

**When another one is better:** with many questions on a tree that never changes, build the list of Approach 2 once and answer each question in O(1). With changes, use the stored sizes.

**When to stop:** after the loop is traced once with a right child. Don't code the sizes unless you are asked. Explaining them takes a minute and answers the follow-up.

## 7. Interview script: code it and test it

### What I say while coding

> "A stack of nodes, and `node` starts at the root. I use `ArrayDeque`, the usual choice for a stack in Java."

> "The outer loop has no condition. It ends at the k-th pop, and k is at most n, so there is always something to pop."

> "The inner loop pushes a node and goes left. It pushes the node itself, not the child, so `null` never gets on the stack. `ArrayDeque` would refuse it."

> "Pop, count, and return if it was the last one."

> "Otherwise `node` becomes the right child. If there is none, `node` is `null`, the inner loop does nothing, and the next pop takes the next ancestor. So I need no special case."

### Testing out loud

**Normal case:** `[5, 3, 6, 2, 4, null, null, 1]`, k = 4. Pushed: 5, 3, 2, 1. Pop 1, k is 3. Pop 2, k is 2. Pop 3, k is 1. The right child of 3 is 4: push it. The stack is 4, 5. Pop 4, k is 0. Return 4. Correct.

**One node:** `[7]`, k = 1. Push 7, pop 7, k is 0. Return 7. Correct.

**k = n:** the same tree with k = 6. The pops are 1, 2, 3, 4, 5. After 5 the stack is empty, but `node` is 6, so the loop pushes 6 and pops it. k is 0. Return 6. Correct.

**The answer is a right child:** `[3, 1, 4, null, 2]`, k = 2. Push 3 and 1. Pop 1, k is 1. The right child 2 is pushed. Pop 2, k is 0. Return 2. Correct.

**Chain to the left:** `[3, 2, null, 1]`, k = 3. Push 3, 2, 1. The three pops give 1, 2, 3. Return 3. Correct.

**Chain to the right:** `[1, null, 2, null, 3]`, k = 2. Push 1, pop 1, k is 1. Push 2, pop 2, k is 0. Return 2. The stack never held more than one node. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | k counts from 1, values differ, no promise about balance |
| Example by hand | 2 min | Number the nodes of a small drawing |
| First ideas | 3 min | Sort; then inorder without a sort |
| Early stop | 3 min | Why recursion is awkward to stop, and what the stack holds |
| Code | 6 min | Approach 4 |
| Trace | 5 min | One case with a right child, one node, k = n |
| Follow-up | 8–10 min | Subtree sizes, updates, balance |
| Reserve | the rest | Challenges, or a second problem |

**Where the time should go:** the first version is quick. Plan real time for the follow-up in the statement. Interviewers like it, because it asks for a data structure and not for a loop.

**If you get stuck:**

1. Write the recursive walk into a list. It is correct, it is O(n), and it takes three minutes.
2. If the stack loop does not come out right, draw the stack after the first descent. Then ask what has to be on it after one pop.
3. If you cannot stop the recursion, let it run on. Say that it costs O(n) instead of O(h + k), and move on.

## 9. Interviewer challenges

### About correctness

#### Why is the inorder order sorted in a BST?

**What they are testing:** whether you can prove the one fact that everything rests on.

**How to reason:** use the rule of the tree for a single node, then apply it to the subtrees.

**What I say:** "Take any node. All values in its left subtree are smaller, and inorder prints them before the node. All values in its right subtree are larger, and they are printed after it. The two subtrees are search trees too, so the same argument sorts them inside. For an empty tree there is nothing to sort."

**Nuance:** the argument needs the rule for the whole subtree, not only for the direct children. In `[5, 4, 6, null, null, 3, 7]` every child is on the right side of its parent, but the inorder is 4, 5, 3, 6, 7. That is the topic of [[nc-validate-bst|Validate BST]].

#### In your recursive version, what happens if you leave out the check after the left call?

**What they are testing:** whether you know what `return` does in a recursion.

**How to reason:** follow the call that waits above the answer.

**What I say:** "For Example 2 the result is still 3. The waiting call for 5 lowers the counter to −1, and from then on it never hits zero again, so the stored answer is not overwritten. But the walk no longer stops. It makes 10 calls instead of 7 here. In a balanced tree with 10,000 nodes and k = 1, it makes 20,000 calls instead of 15."

**Nuance:** this is a bug that no test of the result can find. You only see it by counting calls. The loop version doesn't have the problem, because there is nothing waiting.

### About complexity

#### You say O(h + k). Isn't that O(n) anyway?

**What they are testing:** whether you can explain a bound with two variables.

**How to reason:** look at small and large k, and at both extremes of the shape.

**What I say:** "In the worst case yes, since h and k can both be close to n. But the bound tells more. In a balanced tree with 10,000 nodes, h is 13. For k = 1, I push 14 nodes instead of visiting 10,000. For k = 5000 I need about 5000 pushes. The list version always reads everything."

**Nuance:** if k is larger than n / 2 and you know n, walk from the other side: right subtree, node, left subtree. Then you count n − k + 1 nodes from the largest down.

#### Could you do it with O(1) extra memory?

**What they are testing:** whether you know a traversal that needs neither a stack nor recursion.

**How to reason:** the stack only stores the way back up. Could the tree store it?

**What I say:** "Yes, with a Morris traversal. Before I go left from a node, I let the rightmost node of its left subtree point back to it. Those pointers use fields that are `null` anyway. I follow them up again and remove them. The time is O(n), and the memory is O(1)."

**Nuance:** it changes the tree for a while. If you return at the k-th value, some of these pointers are still in place, and the tree is damaged. So you must finish the walk, or clean up first. With other threads reading the tree, it is not an option.

## 10. Follow-up questions the interviewer might ask

**"The tree changes often, and you need the k-th smallest often."**
This is the question in the statement. Store the size of the subtree in every node, as in the Alternative. A question takes O(h) time and O(1) memory. Insert and delete correct the sizes along one path, O(h). Use a self-balancing tree, so that h stays O(log n). A rotation, the step that such trees use to rebalance, changes the sizes of only two nodes.

**"Return the k-th largest value."**
Mirror the walk: go right first, then the node, then left. Or ask for the (n − k + 1)-th smallest if n is known. O(h + k) time, O(h) memory.

**"Return all values between lo and hi."**
Walk inorder, but skip the left subtree of a node that is already below `lo`, and the right subtree of a node above `hi`. O(h + m) time for m results, O(h) memory besides the result.

**"What position does a given value have?"**
This is the question backwards. Walk down as in a search. Each time you go right, add the size of the left subtree plus 1. O(h) time with stored sizes, O(1) memory.

**"Give me the values one by one, whenever I ask."**
Keep the stack as a field of an object. Each request does one pop and one descent. A single request can take O(h) time, but over a full walk each node is pushed once, so a request costs O(1) on average. O(h) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting the values without a comment.** It is correct, but it tells the interviewer that you missed the word "search" in search tree. Say it as a first idea and improve it.
- **Calling the time O(log n + k).** That holds for a balanced tree only. The height can be n − 1.
- **Thinking that the k-th smallest is always on the leftmost path.** For `[3, 1, 4, null, 2]` with k = 2, it is a right child.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Passing k down as a parameter and lowering it
> Each call then lowers its own copy. For Example 2 with k = 3, no call ever reaches zero at the right moment, and a version that uses −1 for "not found" returns −1. With k = 2 it returns 4 instead of 2. With k = 1 it is right, so Example 1 does not show the mistake.

> [!MISTAKE] Not going to the right child after a pop
> The loop then only pops the leftmost path. For `[3, 1, 4, null, 2]` with k = 2 it returns 3 instead of 2. Example 2 with k = 3 still gives 3.

- **`values.get(k)` instead of `values.get(k - 1)`:** Example 2 gives 4 instead of 3. For k = n it throws an exception.
- **Counting when a node is pushed.** That counts from the top down, and the first node counted is the root.
- **Not resetting the fields.** If one `Solution` object answers several questions, `remaining` must be set at the start of each one.

## 12. Pattern recognition

**The pattern:** walk through a search tree in inorder and treat it as a sorted list that is produced value by value.

**Signals in the problem statement:**

- "Binary search tree" together with "smallest", "largest", "next", "closest" or "in order".
- A question about a position in sorted order.
- A result that needs only the beginning of the sorted order. That calls for a walk that can stop.

**Related problems in this list:**

- [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]]: the same loop without counting.
- [[nc-validate-bst|Validate BST]]: checks that the inorder is sorted instead of relying on it.
- [[nc-insert-into-a-bst|Insert into a BST]] and [[nc-delete-node-in-a-bst|Delete Node in a BST]]: the changes that the follow-up talks about.
- [[nc-kth-largest-element-in-array|Kth Largest Element in an Array]]: the same question when there is no order to use.

**Takeaway:** in a search tree, "sorted order" costs nothing extra: walk left, node, right. Keep your own stack when you want to stop in the middle.

## 13. 60-second revision card

**Key insight:** inorder of a BST gives the values from small to large. Count the pops and stop at the k-th.

**Invariant:** the stack holds uncounted nodes with the smallest on top. All other uncounted nodes are in their right subtrees.

**Complexity:** O(h + k) time, O(h) memory. Both are O(n) for a chain.

**Code skeleton:**

```java title="Kth smallest, the body of the method" fragment="public int kthSmallest(TreeNode root, int k)"
Deque<TreeNode> stack = new ArrayDeque<>();
TreeNode node = root;
while (node != null || !stack.isEmpty()) {
    while (node != null) {
        stack.push(node);
        node = node.left;
    }
    node = stack.pop();
    if (--k == 0) return node.val;
    node = node.right;
}
```

**Main traps:**

- After a pop, go to the right child.
- A lowered `int` parameter does not reach the other calls.
- k starts at 1, list indices start at 0.
- The height is not always log n.

**What to say in one breath:** "Inorder of a search tree is sorted. I push the leftmost path on a stack, pop the smallest node, count it, and continue with its right subtree. The k-th pop is the answer: O(h + k) time and O(h) memory. If the tree changes often, I store subtree sizes and find the k-th value on one path down."
