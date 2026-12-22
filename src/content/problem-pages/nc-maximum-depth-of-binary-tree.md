---
problemId: nc-maximum-depth-of-binary-tree
title: Maximum Depth of Binary Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/maximum-depth-of-binary-tree/
difficulty: easy
patterns: [trees, recursion, dfs, bfs]
relatedLessons: [a6-height-depth, a6-binary-trees, a6-dfs, a6-bfs, a1-recursion]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get the root of a **binary tree**: every node holds a value and has up to two children, a left one and a right one. A node without children is a **leaf**.

Go from the root down to a leaf, and count the nodes on the way, including the root and the leaf. The largest count that is possible is the **maximum depth** of the tree. Return it.

Trees are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [3, 9, 20, null, null, 15, 7]`
- Output: `3`
- Why: the way 3, 20, 15 has three nodes. So has 3, 20, 7. The way 3, 9 has only two.

```text
    3
   / \
  9   20
     /  \
   15    7
```

**Example 2**

- Input: `root = [1, null, 2]`
- Output: `2`
- Why: the only way down is 1, 2. It does not matter that the 1 has no left child.

**What the problem statement guarantees**

- The tree has between 0 and 10^4 nodes. So it can be empty.
- Every value is between −100 and 100.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It is a small problem, but the way of thinking that it needs comes back in almost every question about trees. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw a tree of about seven nodes with an uneven shape. Write next to every node how deep the tree is from there downwards.
3. Look at one node in the middle of your drawing. Which numbers did you need to find its number?
4. Write the code, and trace it on your drawing.
5. Find a second way that works differently, and compare the memory that both need.

> [!HINT] Hint 1: a small nudge
> Imagine that two friends measure the two parts below the root for you. One says "3", the other says "2". What is your answer for the whole tree?

> [!HINT] Hint 2: the kind of tool you need
> Your friends have the same problem as you, on a smaller tree. So one method that calls itself for both children is enough. Which tree is so small that the answer needs no friends at all?

> [!HINT] Hint 3: almost the whole plan
> For `null`, return 0. Otherwise ask for the depth of the left part and of the right part. Take the larger one and add 1 for the node itself. If you prefer to avoid calls inside calls, count how many levels the tree has: replace all nodes of a level by all their children, again and again, until nothing is left.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 3 and 2 for the two examples, and 0 for an empty tree
- [ ] I can say in one sentence what a call of my method returns
- [ ] I can explain why I may use the results for the children without following those calls
- [ ] I know how many calls wait at the same time for a tree of 10^4 nodes that is one long chain

## 3. Interview script: understand the problem (≈2 min)

**Me:** I look for the longest way from the root down to a leaf, and I return its length. Do I count nodes or steps between nodes?

**Interviewer:** Nodes.

**Me:** So a tree with one node has depth 1, not 0. And an empty tree?

**Interviewer:** That can happen. What would you return?

**Me:** 0, since there are no nodes to count.

**Interviewer:** Yes.

**Me:** Do I need the way itself, or only its length?

**Interviewer:** Only the length.

**Me:** Is there any promise about the shape? For example, that both sides are about equally deep?

**Interviewer:** No. Any shape, up to 10^4 nodes.

**Me:** Then all nodes can form one long chain, and the depth is 10^4. I'll keep that in mind, because it matters for methods that call themselves. Let me try an uneven example.

```text
      5
     / \
    3   8
   / \   \
  1   4   9
     /
    2
```

**Me:** That is `[5, 3, 8, 1, 4, null, 9, null, null, 2]`. The ways down are 5, 3, 1 with three nodes, then 5, 3, 4, 2 with four, and 5, 8, 9 with three. So the answer is 4.

**Interviewer:** How did you know that you had found all ways?

**Me:** I went to every node. A deep place can be anywhere, so I don't see how to skip a part of the tree. The question is only how to keep track of the depth on the way.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 10^4 nodes | The empty tree is legal. Visiting every node once is cheap. |
| No promise about the shape | The depth can be as large as the number of nodes. Calls inside calls can be 10^4 deep. |
| Values from −100 to 100 | The values play no role at all. Only the links count. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nodes are counted, not the steps between them | A single node gives 1. |
| An empty tree has depth 0 | This is also the right answer for a missing child. |
| Only the length is needed | I store no paths. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is a real tree without loops | Otherwise "the longest way down" might not exist, and the code would not end. |
| The tree must not be changed | Nothing in the task asks for a change. |

### Edge cases I will keep in mind

- The empty tree: 0.
- One node: 1.
- A node with only one child: the missing side must not matter.
- The deepest node on the left side, and on the right side.
- A chain of 10^4 nodes: depth 10^4.

## 4. Think out loud: from first idea to best solution

> "My first idea is to do what I did with my finger: walk through the tree, always knowing how deep I am, and remember the largest number. That needs a variable outside the calls. Then I turn the question around, so that each call returns an answer and nothing is shared. Finally I look at the memory for very deep trees, and count levels instead."

### Approach 1: Count on the way down, remember the maximum

#### What I say out loud

> "I walk through the whole tree and carry a number: the depth of the node I'm at. The root has 1, and a child has one more than its parent. A field remembers the largest number I have seen."

#### Intuition

The number travels from the top to the bottom. A node does not know its own depth, so its parent has to tell it. In code, that is a parameter.

```text
        5                depth 1
       / \
      3   8              depth 2
     / \   \
    1   4   9            depth 3
       /
      2                  depth 4   <- the largest number seen
```

The method calls itself for the two children. Such a method is called **[[a1-recursion|recursive]]**. Going down one side completely before the other side starts is called **[[a6-dfs|depth-first search]]**.

What does a call of `visit(node, depth)` promise? After it returns, `deepest` is at least as large as the depth of every node at or below `node`. It returns nothing. The answer is collected in the field `deepest`.

#### Algorithm

1. Set `deepest` to 0.
2. `visit(node, depth)`: if the node is `null`, return.
3. If `depth` is larger than `deepest`, store it.
4. Visit the left child and the right child with `depth + 1`.
5. Start with `visit(root, 1)` and return `deepest`.

#### Why it is correct

- **The parameter is right.** The root gets 1. A child is one node further down than its parent, so it gets one more.
- **No node is missed.** Every call goes on to both children, so each node of the tree is reached from its parent.
- **The maximum is the answer.** The deepest node is always a leaf, because a child would be deeper still. So the largest depth of any node is the length of the longest way to a leaf.

#### Dry run

`root = [5, 3, 8, 1, 4, null, 9, null, null, 2]`. Calls for missing children return at once and are left out.

| Visit | depth | `deepest` before | `deepest` after |
|---|---|---|---|
| 5 | 1 | 0 | 1 |
| 3 | 2 | 1 | 2 |
| 1 | 3 | 2 | 3 |
| 4 | 3 | 3 | 3 |
| 2 | 4 | 3 | 4 |
| 8 | 2 | 4 | 4 |
| 9 | 3 | 4 | 4 |

Returns 4. In the row for 8, the depth goes back from 4 to 2. Nobody subtracts anything there: the call for 8 was made by the root, and the root passes 1 + 1. Each call has its own copy of `depth`.

#### Java code

```java title="Approach 1: count on the way down, remember the maximum"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    private int deepest;                         // the largest depth seen so far

    public int maxDepth(TreeNode root) {
        deepest = 0;                             // reset: the judge may reuse this object
        visit(root, 1);
        return deepest;
    }

    /** Visits the tree at node; depth is the depth of node itself, counted in nodes. */
    private void visit(TreeNode node, int depth) {
        if (node == null) {
            return;                              // no node here, so nothing to count
        }
        deepest = Math.max(deepest, depth);
        visit(node.left, depth + 1);
        visit(node.right, depth + 1);
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes. There is one call per node and one per missing child. A tree with n nodes has n + 1 missing children, so there are 2n + 1 calls: 15 in the dry run, and 20,001 for 10^4 nodes. Each call does a constant amount of work.

#### Space complexity

**O(h) auxiliary space**, where h is the maximum depth itself. While a node is visited, the calls for all nodes above it are still open. Their data lies on the **call stack**, a limited part of the memory.

#### The bridge to the next approach

> "It works, but the answer appears in a field next to the recursion. I have to reset the field, and two threads can't use the same object. The calls themselves return nothing. What could a call return that would help its parent? In my interview example, the parent of 1 and 4 would only need two numbers: how deep it goes on the left, and how deep on the right. So let the numbers travel upwards."

### Approach 2: Ask both children, take the larger answer (recommended)

#### What I say out loud

> "`maxDepth(node)` returns the depth of the tree that starts at this node. An empty tree has depth 0. For any other node, I ask for the depth on the left and on the right. The longest way goes through the deeper side, and the node itself adds one."

#### Intuition

This is the step that makes tree problems easy, so let's take it slowly.

**First: what does a call promise?** `maxDepth(node)` returns the depth of the tree whose top is `node`. Not the depth of the node in the large tree. For the node 4 in the example, the promise is 2, because 4 and 2 are the nodes on its longest way down.

**Second: which tree is so small that I know the answer?** The empty tree. It has no nodes, so the answer is 0. This is the **base case**.

**Third: how do I get from the children to the node?** Take the root, 5. Cover everything below it with your hand, and suppose that somebody tells you two numbers:

```text
            5
          /   \
   +--------+ +--------+
   | left:  | | right: |
   |   3    | |   2    |
   +--------+ +--------+

   the longest way down goes through the left box: 3 nodes
   and the 5 itself is one more:                   3 + 1 = 4
```

You did not need to look into the boxes. You needed two numbers and one addition.

**But who fills the boxes?** The same method, on a smaller tree. And why may I trust these calls, when the method is not even finished yet? Look at the order in which they become right:

1. A call for `null` returns 0. This is right without any other call.
2. A call for a leaf only uses two calls for `null`. These are right, so its result max(0, 0) + 1 = 1 is right.
3. A call for the parent of leaves uses calls that we have already accepted. So it is right too.
4. The same argument carries on, one level at a time, up to the root.

Each call is about a smaller tree than the call above it. So there is no circle: no call ever uses its own result. This argument is called **induction**. In the interview, one sentence is enough: "I assume the calls for the children are right, because their trees are smaller, and the empty tree is right by definition."

What you should *not* do is follow every call down in your head while you write the code. Check the promise, the base case and the one step. If these three are right, every call is right.

Here are the real return values for the example. The arrows show who asks whom, and the answers travel in the opposite direction:

```mermaid title="Each node returns the larger answer of its children, plus 1"
flowchart TD
    A["5: max(3, 2) + 1 = 4"] --> B["3: max(1, 2) + 1 = 3"]
    A --> C["8: max(0, 1) + 1 = 2"]
    B --> D["1: max(0, 0) + 1 = 1"]
    B --> E["4: max(1, 0) + 1 = 2"]
    C --> F["9: max(0, 0) + 1 = 1"]
    E --> G["2: max(0, 0) + 1 = 1"]
```

Notice the zeros. The 8 has no left child, so its left answer is 0. A missing side can never win against a side with a node, so it needs no special treatment. (The 9 is the right child of 8, and the 2 is the left child of 4.)

#### Algorithm

1. If the node is `null`, return 0.
2. Get the depth of the left side.
3. Get the depth of the right side.
4. Return the larger one plus 1.

#### Why it is correct

By induction on the size of the tree:

- **Empty tree:** 0 nodes on any way, so 0 is right.
- **Any other tree:** suppose that both calls return the right depth of their sides. Every way down starts with the node itself. Then it either ends, or it goes on into one side. In a side of depth d, the longest way has d nodes. So the best total is 1 + the larger of both.
- **A leaf** is covered by the same line: both sides have depth 0, so the result is 1.

**The 20-second version to say to the interviewer:**

> "The method returns the depth of the tree below a node, including the node. An empty tree has depth 0. A longest way from a node goes through its deeper side, so the answer is the maximum of both sides plus one. The calls work on smaller trees and end at empty ones. Every node is visited once, so O(n) time, and the memory is the height of the tree."

#### Dry run

The same tree. A call can return only after both of its own calls have returned. So the rows are in the order of returning: children always come before their parent.

| Returns | Left answer | Right answer | Larger + 1 |
|---|---|---|---|
| call for 1 | 0 | 0 | 1 |
| call for 2 | 0 | 0 | 1 |
| call for 4 | 1 | 0 | 2 |
| call for 3 | 1 | 2 | 3 |
| call for 9 | 0 | 0 | 1 |
| call for 8 | 0 | 1 | 2 |
| call for 5 | 3 | 2 | 4 |

Compare the row for 4 with Approach 1. There, the 4 got the number 3, its distance from the top. Here it returns 2, the depth of what is below it. The first number comes from above, the second from below. The lesson [[a6-height-depth|Height and Depth]] explains the two directions.

The calls were deepest while the node 2 was handled. This is what the call stack held at that moment, with the newest call at the bottom:

```text
maxDepth(5)     waits for its left answer
maxDepth(3)     has left = 1, waits for its right answer
maxDepth(4)     waits for its left answer
maxDepth(2)     asks its two empty sides and returns 1
```

Every waiting call keeps its own `left` and `right`. The 1 that belongs to node 3 is not touched by the calls below it.

#### Java code

```java title="Approach 2: ask both children, take the larger answer (recommended)"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public int maxDepth(TreeNode root) {
        if (root == null) {
            return 0;                            // an empty tree has no nodes
        }
        int left = maxDepth(root.left);
        int right = maxDepth(root.right);
        return Math.max(left, right) + 1;        // the deeper side, plus this node
    }
}
```

#### Time complexity

**O(n).** One call per node and one per missing child: 2n + 1 calls, 20,001 at most here. Each one takes a maximum and adds 1. By the rough guide of 10^8 simple steps per second, that takes no noticeable time.

It is important that each result is stored in a variable. See the first challenge in section 9 for what happens otherwise.

#### Space complexity

**O(h) auxiliary space** for the open calls. h is the result itself:

- With full levels, h is about log₂ n. For 10^4 nodes the depth is 14.
- For a chain, h = n. With 10^4 nodes, 10,001 calls are open at the end, one of them for `null`.

The tests run chains of 10^4 nodes that go only to the left, only to the right, and in a zigzag. They passed with Java's default settings on my machine. That is an observation, not a promise: the size of the call stack depends on the Java version, the system and the settings.

#### The bridge to the next approach

> "The time can't get better, since every node may be the deepest one. The weak point is the depth of the calls. With 10^4 nodes it's fine, but with a million nodes in a chain I'd expect a stack overflow. The calls go down one way at a time. What if I go through the tree in the other direction, row by row? The maximum depth is the number of rows. For that I need no calls, only a list of the nodes in the current row."

### Approach 3: Count the levels with a queue

#### What I say out loud

> "The depth is the number of levels. I keep all nodes of one level in a queue. In each round I take all of them out and put their children in. That is the next level. I count the rounds until the queue is empty."

#### Intuition

A **[[a5-queue|queue]]** is a waiting line: the element that came first leaves first. Going through a tree level by level with a queue is called **[[a6-bfs|breadth-first search]]**, BFS for short.

```text
round 1     5              level 1
round 2     3  8           level 2: the children of 5
round 3     1  4  9        level 3: the children of 3 and 8
round 4     2              level 4: the child of 4
            (empty)        4 rounds, so the depth is 4
```

There is one difficulty. While I take out the nodes of a level, their children come into the same queue. So I note the size of the queue before the round starts, and take out exactly that many nodes.

#### Algorithm

1. If the root is `null`, return 0.
2. Put the root into the queue. Set `levels` to 0.
3. While the queue is not empty: add 1 to `levels`, and note the size of the queue.
4. Take out that many nodes. For each one, add its children that exist.
5. Return `levels`.

#### Why it is correct

The invariant, a statement that is true whenever the outer loop starts a round: the queue holds exactly the nodes of level `levels + 1`, and no others.

- At the start, `levels` is 0 and the queue holds the root, which is level 1.
- One round removes all nodes of a level and adds all their children. That is the whole next level.
- The loop ends when a level has no children. So `levels` is the number of the last level that has a node.

#### Dry run

| `levels` | Queue at the start of the round | `size` | Queue at the end of the round |
|---|---|---|---|
| 1 | 5 | 1 | 3, 8 |
| 2 | 3, 8 | 2 | 1, 4, 9 |
| 3 | 1, 4, 9 | 3 | 2 |
| 4 | 2 | 1 | empty |

Returns 4. In round 3, only the 4 has a child. One node is enough to make another round.

#### Java code

```java title="Approach 3: count the levels with a queue"
import java.util.ArrayDeque;
import java.util.Queue;

// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public int maxDepth(TreeNode root) {
        if (root == null) {
            return 0;
        }
        Queue<TreeNode> queue = new ArrayDeque<>();
        queue.add(root);
        int levels = 0;
        while (!queue.isEmpty()) {
            levels++;                            // the queue holds exactly one whole level now
            int size = queue.size();             // fixed before the loop: the queue grows inside it
            for (int i = 0; i < size; i++) {
                TreeNode node = queue.remove();
                if (node.left != null) {
                    queue.add(node.left);
                }
                if (node.right != null) {
                    queue.add(node.right);
                }
            }
        }
        return levels;
    }
}
```

#### Time complexity

**O(n).** Two loops inside each other do not mean O(n²) here. Every node enters the queue once and leaves it once. The inner loop runs n times in total, over all rounds.

#### Space complexity

**O(w) auxiliary space**, where w is the **width**: the largest number of nodes on one level. In the middle of a round, the queue holds the rest of one level and a part of the next, so never more than 2w.

- For a chain, the queue never holds more than 1 node.
- For a full tree with 8191 nodes, the last level has 4096 nodes, about half of the tree.
- For 10^4 nodes with filled levels, an instrumented run had up to 5000 nodes in the queue.

So this approach is best where the recursion is worst, and the other way round. A left chain of a million nodes is outside the limits of this problem. In a test with default settings, Approach 2 stopped there with a `StackOverflowError`, and this version returned 1,000,000.

## 5. Comparison table

n = number of nodes, h = maximum depth, w = largest number of nodes on one level. h is about log₂ n if the levels are full, and n for a chain. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count on the way down, remember the maximum | O(n) | O(n) | O(h) calls |
| 2. Ask both children, take the larger answer | O(n) | O(n) | O(h) calls |
| 3. Count the levels with a queue | O(n) | O(n) | O(w) in the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count on the way down, remember the maximum | Each node knows its distance from the root | Needs a shared field that must be reset | When every node needs its depth, for example to print it |
| 2. Ask both children, take the larger answer | Shortest; each call has a clear result | Calls as deep as the tree | The answer |
| 3. Count the levels with a queue | No deep calls; works on any shape | Up to about n/2 nodes in the queue | Very deep trees, or questions about levels |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is short, and it shows that you can say what a recursive method returns. That is what the interviewer wants to see in a first tree question.

**Is it optimal?** In time, yes. In the worst case, a correct solution has to look at essentially every node: below any node that it skips, there could be a longer way. So Ω(n) is needed. In memory, O(h) and O(w) are both good for one kind of shape and bad for the other.

**When Approach 3 is better:** when the tree can be much deeper than the 10^4 nodes here. Say that you know this risk, even if you don't write the code.

**When to stop:** when the code is written and traced. Don't write all three versions unless you are asked to. The time is better spent on the next question, which often builds on this one: balanced tree, or diameter.

## 7. Interview script: code it and test it

### What I say while coding

> "`maxDepth` returns the number of nodes on the longest way down from this node."

> "For `null` it returns 0. I count nodes, and here there are none."

> "I store the two answers in variables. I need each of them once, and I don't want to call twice."

> "The larger one plus 1, for the node I'm at."

### Testing out loud

**Normal case:** `[3, 9, 20, null, null, 15, 7]`. The 9 returns 1. The 15 and the 7 return 1, so the 20 returns 2. The 3 returns max(1, 2) + 1 = 3. Correct.

**Empty tree:** the first line returns 0. Correct.

**One node:** `[0]`. Both sides return 0, so the answer is 1. The value 0 does not matter. Correct.

**Only one child:** `[1, null, 2]`. The left side returns 0, the 2 returns 1. max(0, 1) + 1 = 2. Correct.

**Deepest node on the left:** `[1, 2, 3, 4, null, null, null, 5]`. The 5 returns 1, the 4 returns 2, the 2 returns 3, and the 3 returns 1. max(3, 1) + 1 = 4. Correct.

**Deepest node on the right:** `[1, 2, 3, null, null, null, 4, null, 5]`. The left side is the leaf 2 and returns 1. On the right, 5 returns 1, 4 returns 2, and 3 returns 3. max(1, 3) + 1 = 4. Correct.

**Chain of 10^4 nodes:** the last node returns 1, and each node above adds 1. The answer is 10^4, with 10,001 calls open at the deepest point. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Nodes or steps, empty tree, any shape |
| Example | 2 min | An uneven tree with the depth at each node |
| Say the idea | 3 min | What a call returns, the base case, the step |
| Code | 2 min | Approach 2 |
| Trace | 3 min | Example 1, then one child, then empty |
| Memory and deep trees | 5 min | O(h), the chain, Approach 3 in words or code |
| Follow-ups | the rest, about 28 min | Minimum depth, balanced tree, diameter |

**Where the time should go:** into the sentence that says what a call returns. If you can say it exactly, the code follows from it. If the sentence is vague, the code will be too.

**If you get stuck:**

1. Take a tree with three nodes and write the answer next to each of them, from the bottom to the top.
2. Ask what the parent did with the two numbers of its children.
3. If you cannot trust the calls yet, write Approach 1. It follows the movement of your finger. Then ask what each call could return.

## 9. Interviewer challenges

### About correctness and cost

#### Can I write it in one line, with the calls inside a comparison?

**What they are testing:** whether you see how often each call is made.

**How to reason:** count the calls in `maxDepth(left) > maxDepth(right) ? maxDepth(left) + 1 : maxDepth(right) + 1`.

**What I say:** "The result is right, but the cost is terrible. The deeper side is computed twice, once for the comparison and once for the answer. This happens again on every level, so the work doubles with each level. For a chain of 20 nodes I counted 3,145,726 calls instead of 41. With `Math.max(maxDepth(left), maxDepth(right)) + 1`, each side is called once."

**Nuance:** this version passes small tests. For a full tree with 1023 nodes it needs 88,573 calls, which nobody notices. The chain shows the problem: with 25 nodes, it is already over 100 million calls.

#### How do you know that the calls for the children return the right numbers?

**What they are testing:** whether you can explain recursion, and not only use it.

**How to reason:** name the smallest case, and show that each call only relies on smaller trees.

**What I say:** "The empty tree is right by definition. A leaf only uses two empty trees, so it is right. In general, a node only uses the results of two smaller trees. If these are right, the maximum plus one is right. So it is right for trees of every size, one after the other."

**Nuance:** the argument needs both parts, the smallest case and the step. Without the check for `null`, the code would read `root.left` of a missing node and throw a `NullPointerException`.

#### What if the depth is defined by the steps between nodes?

**What they are testing:** whether you know which part of the code holds the definition.

**How to reason:** one node must then give 0 instead of 1.

**What I say:** "Then I return −1 for `null` and change nothing else. A leaf gives max(−1, −1) + 1 = 0. For Example 1 the result is 2 instead of 3."

**Nuance:** textbooks often count the steps and call it the height. It is worth asking at the start, because both versions look right on paper.

### About memory

#### Which version uses less memory, the recursion or the queue?

**What they are testing:** whether you can compare O(h) with O(w) without saying that one is always better.

**How to reason:** look at the two extreme shapes, a chain and a full tree.

**What I say:** "It depends on the shape. In a full tree with 8191 nodes, the recursion is 13 levels deep, and the queue holds up to 4096 nodes. In a chain, the queue holds one node, and the recursion is as deep as the chain. If I know nothing about the shape, I prefer the queue for safety, since the heap is much larger than the call stack."

**Nuance:** there is a third way: my own stack that stores each node together with its depth. It needs O(h) memory in the heap, so it is good for both shapes. That is Approach 1 without the calls.

## 10. Follow-up questions the interviewer might ask

**"Find the minimum depth: the shortest way to a leaf."**
Replacing `max` by `min` is wrong. A node with one child would get 0 from its missing side, but a missing side is not a leaf. If one side is missing, use only the other one. With BFS, you can stop at the first leaf you meet, because the levels come in order. O(n) time in the worst case.

**"Is the tree balanced: do the two sides of every node differ by at most 1 in depth?"**
Let the same recursion return the depth, or −1 as a sign that something below is not balanced. O(n) time, O(h) memory. See [[nc-balanced-binary-tree|Balanced Binary Tree]].

**"Find the longest way between any two nodes."**
At each node, the longest way that bends there uses both sides: left + right. Compute this during the same recursion and remember the largest value, while the method still returns the depth. O(n) time, O(h) memory. See [[nc-diameter-of-binary-tree|Diameter of Binary Tree]].

**"Every node can have many children."**
Start with 0, take the maximum over all children, and add 1. O(n) time, since each child belongs to one parent. O(h) memory.

**"Nodes are added often, and you have to know the depth at any time."**
If each new node is attached below a known node, store the depth of every node. The new node gets the depth of its parent plus 1, and the maximum is updated. O(1) time per insertion and O(n) memory. Removing nodes is harder, because the maximum can shrink: count how many nodes each depth has, and lower the maximum while its count is 0.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Mixing up the two numbers.** The depth of a node, seen from the top, is not the depth of the tree below it. A method can work with either, but not with both under one name.
- **Computing the depth from the number of nodes.** Formulas such as "log₂ n, rounded down, plus 1" hold only when all levels are filled. For the chain `[1, null, 2, null, 3]` that would give 2 instead of 3.
- **Calling O(h) the same as O(log n).** That is true for balanced trees only. The statement does not promise balance.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Changing the depth between the two calls
> `visit(node.left, ++depth); visit(node.right, ++depth);` adds 1 twice before the right side starts. Example 1 gives 5 instead of 3. Pass `depth + 1` to both calls, so that `depth` itself never changes.

> [!MISTAKE] Reading `queue.size()` again in every step of the inner loop
> With `i < queue.size()` in the loop, the children that were added in this round count too. The levels get mixed. Both examples still come out right, and so do full trees. But `[1, 2, 3, 4, null, 6, 5]` gives 4 instead of 3.

- **Counting nodes instead of rounds,** by adding 1 for each node that is taken from the queue: Example 1 gives 5.
- **Returning 1 for `null`:** every result is one too large. Example 1 gives 4.
- **Forgetting the `+ 1`:** every tree has depth 0.
- **Stopping only at leaves** and not checking for `null`: `[1, null, 2]` throws a `NullPointerException`, because the 1 is no leaf and its left child is missing. Example 1 passes.
- **A `static` field for the maximum that is never reset:** after Example 1, a tree with one node also gives 3.

## 12. Pattern recognition

**The pattern:** the answer for a tree is put together from the answers for its two subtrees. The children come first, then the parent. Doing the work after both calls is called **postorder**.

**Signals in the problem statement:**

- A number for the whole tree: depth, size, sum, largest value.
- You could work it out by hand from two numbers, one per side.
- The empty tree has a natural answer.

**Related problems in this list:**

- [[nc-invert-binary-tree|Invert Binary Tree]]: the same two calls, with trees as results.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: compares the two depths at every node.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: returns one number and remembers another.
- [[nc-binary-tree-level-order-traversal|Binary Tree Level Order Traversal]]: the loop of Approach 3, with the nodes of each level collected.

**Takeaway:** before you write a tree method, finish this sentence: "for a node, the method returns …". Then write the answer for `null`, and then the step from two answers to one.

## 13. 60-second revision card

**Key insight:** the longest way down goes through the deeper side. So the depth is the larger answer of the two children, plus 1.

**Invariant:** `maxDepth(node)` returns the number of nodes on the longest way from `node` down to a leaf, and 0 for `null`.

**Complexity:** O(n) time. O(h) memory for the calls: 14 levels for 10^4 nodes with filled levels, 10^4 for a chain. The queue version needs O(w) instead.

**Code skeleton:**

```java title="Maximum depth" fragment="public int maxDepth(TreeNode root)"
if (root == null) return 0;
return Math.max(maxDepth(root.left), maxDepth(root.right)) + 1;
```

**Main traps:**

- Count nodes: `null` gives 0, one node gives 1.
- Call each side once, and use the result.
- In the queue version, fix the size before the inner loop starts.
- The height is not log n unless somebody promises balance.

**What to say in one breath:** "The method returns the depth of the tree below a node. An empty tree has depth 0. Otherwise it is the larger depth of the two sides, plus one for the node. Every node is visited once, so O(n) time, and the calls are as deep as the tree. If the tree can be very deep, I count levels with a queue instead."
