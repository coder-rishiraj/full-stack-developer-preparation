---
problemId: nc-binary-tree-preorder-traversal
title: Binary Tree Preorder Traversal
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-preorder-traversal/
difficulty: easy
patterns: [trees, dfs, stack, recursion]
relatedLessons: [a6-binary-trees, a6-dfs, a1-recursion, a5-stack, a6-serialization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get `root`, the top node of a binary tree. Return a list with the values of all nodes in **preorder**.

Preorder means that every node comes before everything below it. First the node, then everything below its left child, then everything below its right child. The same rule holds again inside each of these parts.

It is the order of a table of contents: a chapter, then its first section with all its subsections, then the next section.

The examples write a tree level by level, from left to right. `null` marks a missing child.

**Example 1**

- Input: `root = [1, null, 2, 3]`
- Output: `[1, 2, 3]`
- Why: 1 has only a right child, 2. And 2 has a left child, 3. Each node comes before the one below it.

**Example 2**

- Input: `root = [1, 2, 3, 4, 5, null, 8, null, null, 6, 7, 9]`
- Output: `[1, 2, 4, 5, 6, 7, 3, 8, 9]`
- Why: after 1 comes everything on its left side (2, 4, 5, 6, 7). Only then comes the right side (3, 8, 9).

**What the problem statement guarantees**

- The tree has between 0 and 100 nodes. So it may be empty: `root = []` gives `[]`.
- −100 ≤ `Node.val` ≤ 100. Values may repeat.
- The statement adds a follow-up: solve it without recursion too.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Of the usual orders in which one can visit a tree, this one is the friendliest. That makes it a good place to write the version without recursion on your own. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a tree with six nodes. At least one node should have two children, and one of these should have children again.
2. Number the nodes in the order in which they appear in the answer.
3. Set a timer for 20 minutes. Write the short version first.
4. Put your pencil on a node with two children. You go to one of them. Where do you write down the other one?
5. Write the version without recursion and compare the two outputs.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You can write a value as soon as you reach its node. So nothing has to be remembered about nodes you have already seen. What is it that you still have to remember?

> [!HINT] Hint 2: the kind of tool you need
> At a node with two children, one child has to wait until the whole side of the other one is finished. Meanwhile, more nodes start to wait. The one that began to wait last has its turn first. Which container works like that?

> [!HINT] Hint 3: almost the whole plan
> Put the root on a stack. Repeat until the stack is empty: take the top node, write its value, and put its children on the stack. The child that you put there last is taken first. So think about the order in which you add the two children.

**Check yourself before revealing the walkthrough**

- [ ] The root is always the first value
- [ ] The empty tree gives an empty list
- [ ] I tested a tree in which some node has two children, not only a chain
- [ ] I can say which nodes I am still remembering at any moment, and why
- [ ] I can say how many that are at most

## 3. Interview script: understand the problem (≈3 min)

**Me:** I list the values so that each node comes before its descendants, and the left side comes before the right side. Is that right?

**Interviewer:** Yes. Node, left subtree, right subtree.

**Me:** Let me say what this means for the two children of a node. They're next to each other in the drawing. In the output they can be far apart, because the whole left side comes between them.

**Interviewer:** Show me.

```text
          7
        /   \
       2     9
      / \     \
     4   1     3
```

**Me:** I start with 7. Then the left side: 2, and below it 4 and 1. After that the right side: 9 and 3. The output is 7, 2, 4, 1, 9, 3. Between the siblings 2 and 9 there are two other values.

**Interviewer:** Right.

**Me:** So while I'm in the left side, 9 has to wait. That will be the main point later. Can `root` be `null`?

**Interviewer:** Yes, return an empty list then.

**Me:** Are the values distinct?

**Interviewer:** Not necessarily.

**Me:** Then I work with nodes, not with values. How large is the tree?

**Interviewer:** Up to 100 nodes. Any shape.

**Me:** And what do you want to see, recursion or a loop?

**Interviewer:** The recursive version is short, so say it and move on. I'm interested in the loop.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | `root` can be `null`. The time is no concern at this size. A chain has up to 100 levels, which is fine for recursion. |
| −100 ≤ `Node.val` ≤ 100 | An `int` is enough. Values may repeat, so they do not identify a node. |
| Follow-up: solve it without recursion | The version with a stack is the one to prepare. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The left side comes completely before the right side | A right child has to wait. The data structure must keep it. |
| An empty tree gives an empty list | A check before the first `push`, since `ArrayDeque` does not accept `null`. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree should be unchanged after the call | The statement asks only for a list. A caller would be surprised by a changed tree. |
| The links form a real tree | With a cycle, the loop would not end. |

### Edge cases I will keep in mind

- The empty tree.
- One node.
- A chain to the left, and a chain to the right.
- A node on the left side that has two children, so that several nodes wait at once.
- Equal values, and negative values.

## 4. Think out loud: from first idea to best solution

> "Recursion follows the definition: write, go left, go right. With one shared list it's linear. For the loop I need a place for the right children that have to wait, and a stack gives them back in the right order. Then I notice that the left child goes on the stack and comes off again at once, so I can skip that. And at the very end, the waiting can be stored in the tree itself."

In the costs below, n is the number of nodes. h is the **height**, counted here as the number of nodes on the longest path from the root downwards. A tree with all levels full has h ≈ log₂ n. A chain has h = n.

### Approach 1: Join the lists of the children (copies values)

#### What I say out loud

> "The preorder of a tree is its root value, then the preorder of the left subtree, then the preorder of the right one. If the method returns a list, I can write that in three lines. It's correct, and it copies more than it should."

#### Intuition

A **subtree** is a node with everything below it. It is a tree itself. So the method can call itself for the two subtrees. This is **recursion** ([[a1-recursion|lesson]]).

The promise of a call: *I return the preorder list of the tree below the node you gave me.* I may rely on this promise for the children, because their trees are smaller. The smallest case, the empty tree, needs no call.

#### Algorithm

1. If the node is `null`, return an empty list.
2. Make a new list with the node's value.
3. Append the list for the left child, and then the list for the right child.

#### Why it is correct

If both calls return the right lists, then "own value, left list, right list" is the definition of preorder. The empty tree is right by step 1. Each larger tree is built from smaller ones, so all are right.

#### Dry run

The tree from the interview, `[7, 2, 9, 4, 1, null, 3]`. The calls in the order in which they finish:

| Call for | Left list | Right list | Returns |
|---|---|---|---|
| 4 | `[]` | `[]` | `[4]` |
| 1 | `[]` | `[]` | `[1]` |
| 2 | `[4]` | `[1]` | `[2, 4, 1]` |
| 3 | `[]` | `[]` | `[3]` |
| 9 | `[]` | `[3]` | `[9, 3]` |
| 7 | `[2, 4, 1]` | `[9, 3]` | `[7, 2, 4, 1, 9, 3]` |

The value 4 was written into three lists: its own, the one of 2 and the one of 7. The six values were copied 8 times in total.

#### Java code

```java title="Approach 1: join the lists of the children"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> preorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        if (root == null) {
            return result;                                   // an empty tree has no values
        }
        result.add(root.val);
        result.addAll(preorderTraversal(root.left));         // copies the whole left list
        result.addAll(preorderTraversal(root.right));        // copies the whole right list
        return result;
    }
}
```

#### Time complexity

**O(n · h)**. Each value is copied once for each node above it. For a chain of 100 nodes that is 0 + 1 + … + 99 = 4,950 copies, so chains cost O(n²). A complete tree with 100 nodes (all levels full, the last one filled from the left) needs 480 copies. For balanced trees the cost is O(n log n).

#### Space complexity

**O(n)** for the lists that have not been joined yet, plus O(h) for the open calls. The returned list is the output and is not counted.

#### The bridge to the next approach

> "The root value is known right at the start, and it's first in the output. The same holds for every subtree: its first value is known when I enter it. So I never have to wait for a child's list. If I write each value into one common list at the moment I enter the node, the list grows in its final order."

### Approach 2: One shared list

#### What I say out loud

> "One list for all calls. The helper writes the value of its node, then calls itself for the left and for the right child."

#### Intuition

The promise changes: *when the call returns, it has appended the preorder of its subtree to the shared list.*

Imagine following the outline of the tree with a finger: from the root down its left edge, around every node, and back up on the right. You pass each node when you go down to it, when you come back from its left side, and when you leave it. Preorder writes the value at the first of these moments:

```text
        1st: 7                       written when the node is entered
       /      \
    2nd: 2    5th: 9
    /    \        \
 3rd: 4  4th: 1   6th: 3
```

Notice that the positions 2, 3 and 4 are all on the left side of 7. The right side starts only after it is complete.

#### Algorithm

1. Create `result` and call `collect(root)`.
2. `collect(node)`: return if `node` is `null`. Add the value. Call `collect` for the left child, then for the right child.

#### Why it is correct

The call appends the node first. Then, by the promise, the whole left subtree, then the whole right subtree. That is preorder. Every node is entered exactly once, from its parent.

#### Dry run

`[7, 2, 9, 4, 1, null, 3]`. Calls for `null` are left out.

| Event | Open calls | result |
|---|---|---|
| enter 7, write | 7 | `[7]` |
| enter 2, write | 7, 2 | `[7, 2]` |
| enter 4, write | 7, 2, 4 | `[7, 2, 4]` |
| 4 returns, enter 1, write | 7, 2, 1 | `[7, 2, 4, 1]` |
| 1 and 2 return, enter 9, write | 7, 9 | `[7, 2, 4, 1, 9]` |
| enter 3, write | 7, 9, 3 | `[7, 2, 4, 1, 9, 3]` |
| 3, 9 and 7 return | none | `[7, 2, 4, 1, 9, 3]` |

Look at the row where 2 returns. The call for 7 still knows its node, and so it can find 9. That is all it is needed for.

#### Java code

```java title="Approach 2: one shared list"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> preorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        collect(root, result);
        return result;
    }

    /** Appends the values of this subtree to result, in preorder. */
    private static void collect(TreeNode node, List<Integer> result) {
        if (node == null) {
            return;
        }
        result.add(node.val);
        collect(node.left, result);
        collect(node.right, result);
    }
}
```

#### Time complexity

**O(n)**: one call per node and one per missing child, 2n + 1 calls in total. Each does constant work.

#### Space complexity

**O(h) auxiliary space** for the open calls. That is 7 levels for a balanced tree of 100 nodes, and 100 for a chain. I tested chains of 100 nodes in all directions. For trees that are thousands of levels deep, the call stack could overflow. Where the limit is depends on the JVM.

#### The bridge to the next approach

> "Now without recursion. What does an open call know that I still need? Its value is written already. Its left side is in progress. The only thing left is the right child. So the open calls are a list of right children that wait. The one that began to wait last is the deepest, and it comes first. A stack does that."

### Approach 3: A stack of subtrees still to do (recommended)

#### What I say out loud

> "I put the root on a stack. In each round I pop a node, write its value, and push its children. The stack turns the order round: what goes on last comes off first. The left child must come off first, so I push the right child before the left one."

#### Intuition

A **stack** returns the newest element first ([[a5-stack|lesson]]). Here it is a to-do list of subtrees. When I take a subtree from it, I replace it with its parts: the value goes to the output, the two smaller subtrees go back on the list.

```text
round     popped     pushed       stack (top on the right)

start                7            [7]
1         7          9, then 2    [9, 2]
2         2          1, then 4    [9, 1, 4]
3         4          none         [9, 1]
4         1          none         [9]
5         9          3            [3]
6         3          none         []
```

Notice how long 9 stays at the bottom. It was pushed in the first round, and it has to wait until 2 and everything below 2 are gone. Nobody checks for that. It follows from the position in the stack.

#### Algorithm

1. If `root` is not `null`, push it.
2. While the stack is not empty: pop a node and add its value.
3. Push its right child, if there is one. Then push its left child, if there is one.

#### Why it is correct

**Invariant** (true at the start of each round): the values still missing are the preorder of the top subtree, then the preorder of the one below it, and so on to the bottom.

- **At the start** the stack holds the whole tree.
- **One round** takes the top subtree away. Its preorder is "value, left subtree, right subtree". The value is written. The left subtree is then on top, and the right one is directly below it. So the missing values are still described by the stack.
- **At the end** the stack is empty, and nothing is missing.

Each node is pushed once, by its parent, so the loop has exactly n rounds.

**The 20-second version to say to the interviewer:**

> "The stack is a to-do list of subtrees, and the next one is on top. I pop one, write its root, and put its two children back, right below left. The left subtree is then done completely before the right one is touched, because everything it pushes goes on top. That is preorder. Each node is pushed and popped once."

#### Dry run

`[7, 2, 9, 4, 1, null, 3]`

| Stack before (top right) | Popped | Pushed | Stack after | result |
|---|---|---|---|---|
| `[7]` | 7 | 9, 2 | `[9, 2]` | `[7]` |
| `[9, 2]` | 2 | 1, 4 | `[9, 1, 4]` | `[7, 2]` |
| `[9, 1, 4]` | 4 | none | `[9, 1]` | `[7, 2, 4]` |
| `[9, 1]` | 1 | none | `[9]` | `[7, 2, 4, 1]` |
| `[9]` | 9 | 3 | `[3]` | `[7, 2, 4, 1, 9]` |
| `[3]` | 3 | none | `[]` | `[7, 2, 4, 1, 9, 3]` |

#### Java code

```java title="Approach 3: a stack of subtrees still to do (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> preorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<TreeNode> todo = new ArrayDeque<>();           // subtrees not started yet, the next one on top
        if (root != null) {
            todo.push(root);
        }
        while (!todo.isEmpty()) {
            TreeNode node = todo.pop();
            result.add(node.val);
            if (node.right != null) {                        // right first: it has to wait longer
                todo.push(node.right);
            }
            if (node.left != null) {                         // left last: it is popped next
                todo.push(node.left);
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**: n rounds, each with one pop and at most two pushes.

#### Space complexity

**O(h) auxiliary space**, and often much less. Below the top node, the stack holds only right children that wait. There is at most one of them per level below the root, so the stack never has more than h nodes.

- A chain, to the left or to the right: 1 node. The parent is popped before its only child is pushed.
- A complete tree of 100 nodes: 7.
- The worst kind of shape: a chain to the left in which every node also has a right child. With 99 nodes and h = 50, I counted 50 nodes on the stack.

So a chain, which is the worst case for the recursion, is the best case here.

#### The bridge to the next approach

> "Look at the left child in the dry run. It's pushed as the last thing in one round and popped as the first thing in the next. That happens every time. The stack does nothing for it. I can keep the left child in a variable and go straight to it. Then only the nodes that really wait are on the stack: the right children."

### Approach 4: Only right children on the stack

#### What I say out loud

> "I walk down to the left with a variable and write each value on the way. If a node has a right child, I push that child. When I can't go left any more, I take the next node from the stack. If the stack is empty, I'm done."

#### Intuition

```text
           7                walk 7, 2, 4: write each one
         /   \              waiting afterwards: 9, 1
        2     9
       / \     \            take 1 from the stack: write it
      4   1     3           take 9 from the stack: write it
                            take 3 from the stack: write it
```

Notice that 2 and 4 are never pushed. A node that is a left child is always the direct successor of its parent in preorder.

#### Algorithm

1. `node = root`. While `node` is not `null`:
2. Write its value. If it has a right child, push that child.
3. If it has a left child, go there. Otherwise take the top of the stack, or `null` if the stack is empty.

#### Why it is correct

It is Approach 3 with the top element kept in the variable `node`. In Approach 3, a pushed left child is popped directly afterwards, so nothing can happen in between. The order of the output is therefore the same.

`poll()` returns `null` for an empty deque. That ends the loop.

#### Dry run

`[7, 2, 9, 4, 1, null, 3]`

| `node` | Pushed | Next `node` | `rights` after the round (top right) | result |
|---|---|---|---|---|
| 7 | 9 | 2, the left child | `[9]` | `[7]` |
| 2 | 1 | 4, the left child | `[9, 1]` | `[7, 2]` |
| 4 | none | 1, from the stack | `[9]` | `[7, 2, 4]` |
| 1 | none | 9, from the stack | `[]` | `[7, 2, 4, 1]` |
| 9 | 3 | 3, from the stack | `[]` | `[7, 2, 4, 1, 9]` |
| 3 | none | `null`: stop | `[]` | `[7, 2, 4, 1, 9, 3]` |

There are 3 pushes. Approach 3 needed 6.

#### Java code

```java title="Approach 4: only right children on the stack"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> preorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<TreeNode> rights = new ArrayDeque<>();         // right children that still have to wait
        TreeNode node = root;
        while (node != null) {
            result.add(node.val);
            if (node.right != null) {
                rights.push(node.right);
            }
            node = node.left != null ? node.left : rights.poll();   // poll returns null when it is empty
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**: one round per node. The number of pushes is the number of right children: 49 for a complete tree of 100 nodes, instead of 100.

#### Space complexity

**O(h) auxiliary space**: at most h − 1 waiting nodes, one per level below the root. It is never more than in Approach 3. A chain to the left needs no stack entry at all.

#### The bridge to the next approach

> "The rest of the memory is for one question: where do I go when a left subtree is finished? The walk leaves the left subtree at its rightmost node, because every node sends it to the right in the end. That node has no right child, so it has a free link. If this link leads back to the parent, then I'm back after the left subtree, and from there I can go right. Then the tree stores the way back, and I need no stack."

### Approach 5: Morris traversal, no stack (changes links during the run)

#### What I say out loud

> "Before I go left from a node, I look for the rightmost node of its left subtree, and let its empty right link point back to me. I'll arrive a second time over this link. For preorder, I write the value at the first arrival. At the second one I only remove the link and go right."

#### Intuition

The temporary link is called a **thread**, and the method is **Morris traversal**. The page on [[nc-binary-tree-inorder-traversal|inorder traversal]] derives it in detail. Only one line has a different place here: the value is written when the thread is laid, not when it is removed.

```mermaid title="The links while node 4 is being visited"
flowchart TD
    A["7"] --> B["2 (left child)"]
    A --> C["9 (right child)"]
    B --> D["4 (left child)"]
    B --> E["1 (right child)"]
    C --> F["3 (right child)"]
    D -. "thread" .-> B
    E -. "thread" .-> A
```

Notice that two threads exist at once. 4 is the only node on the left side of 2, so it leads back to 2. The rightmost node on the left side of 7 is 1, so it leads back to 7.

#### Algorithm

1. `node = root`. While `node` is not `null`:
2. If there is no left child: write the value and go right.
3. Otherwise find `last`: go to the left child, then right as long as possible, but stop if the right link points to `node`.
4. If `last.right` is `null`: write the value, set `last.right = node`, and go left.
5. Otherwise: set `last.right = null` and go right.

#### Why it is correct

- **The way:** after the left subtree is finished, the walk is at `last`, the rightmost node, because each node sends the walk to its right side at the end. The thread leads from there to `node`.
- **The order:** the value is written before the walk enters the left subtree. The right subtree is entered after the second arrival. So the order is node, left, right.
- **Once each:** a node without a left child is reached once and written once. A node with a left child is reached twice and written only the first time.
- **The tree is restored:** each thread is removed at the second arrival.

#### Dry run

`[7, 2, 9, 4, 1, null, 3]`

| `node` | `last` | What happens | result | Next `node` |
|---|---|---|---|---|
| 7 | 1, right is `null` | write 7, set `1.right = 7` | `[7]` | 2 |
| 2 | 4, right is `null` | write 2, set `4.right = 2` | `[7, 2]` | 4 |
| 4 | none, no left child | write 4 | `[7, 2, 4]` | 2, through the thread |
| 2 | 4, right is 2 | set `4.right = null` | `[7, 2, 4]` | 1 |
| 1 | none, no left child | write 1 | `[7, 2, 4, 1]` | 7, through the thread |
| 7 | 1, right is 7 | set `1.right = null` | `[7, 2, 4, 1]` | 9 |
| 9 | none, no left child | write 9 | `[7, 2, 4, 1, 9]` | 3 |
| 3 | none, no left child | write 3 | `[7, 2, 4, 1, 9, 3]` | `null`: stop |

#### Java code

```java title="Approach 5: Morris traversal, no stack"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> preorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        TreeNode node = root;
        while (node != null) {
            if (node.left == null) {
                result.add(node.val);
                node = node.right;                           // a real child, or a thread back up
                continue;
            }
            TreeNode last = node.left;                       // the rightmost node of the left subtree
            while (last.right != null && last.right != node) {
                last = last.right;
            }
            if (last.right == null) {                        // first arrival
                result.add(node.val);                        // preorder: before the left subtree
                last.right = node;                           // lay the thread
                node = node.left;
            } else {                                         // second arrival: output nothing
                last.right = null;                           // take the thread away again
                node = node.right;
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**. Each node is reached at most twice. The search for `last` follows a path of right links that belongs to one node only, and it does so twice. So all searches together take fewer than 2n steps. For a complete tree of 100 nodes I counted 150 rounds and 88 search steps.

#### Space complexity

**O(1) auxiliary space**: two references. The output list is not counted.

## 5. Comparison table

n is the number of nodes, h the number of nodes on the longest path from the root down.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Join the lists | O(n log n) for a balanced tree | O(n · h), O(n²) for a chain | O(n) |
| 2. One shared list | O(n) | O(n) | O(h) call stack |
| 3. Stack of subtrees | O(n) | O(n) | O(h) on the heap, 1 for a chain |
| 4. Only right children | O(n) | O(n) | O(h) on the heap, 0 for a chain to the left |
| 5. Morris traversal | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Join the lists | Reads like the definition | Copies values once per level | As a first thought |
| 2. One shared list | Shortest | Depth limited by the call stack | When recursion is allowed |
| 3. Stack of subtrees | One simple loop; one clear invariant; works for any number of children | The push order looks wrong at first | The answer to give |
| 4. Only right children | About half the pushes | Two sources for the next node | When the interviewer asks how to do less work |
| 5. Morris traversal | No extra memory | Changes the tree during the run | When O(1) memory is demanded and the tree is yours alone |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It has one loop, no nested loop and no special state. The push order is the only thing to get right, and you can explain it in one sentence.

**Is it optimal?** The time is: n values have to be written. The memory is O(h). Approach 5 needs less, but it writes into the caller's tree.

**When is another one better?** Approach 4 is a nice improvement, and it takes a minute to explain. It does not change the order of growth. In everyday code with trees of normal depth, Approach 2 is fine.

**Where to stop:** after Approach 3. Mention that the left child does not need the stack. Name Morris traversal if you are asked for O(1) memory.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack is a `Deque<TreeNode>`. I call it `todo`, because it holds the subtrees I still have to do."

> "I check the root before the first push. `ArrayDeque` throws an exception for `null`. For the same reason I check both children."

> "The value is written right after the pop. Nothing about this node is needed later."

> "Now the order of the pushes: right first, then left. It's the reverse of the order I want, because a stack turns it round. I'll write a short comment there."

### Testing out loud

**Normal case:** `[7, 2, 9, 4, 1, null, 3]`, traced in section 4. Result `[7, 2, 4, 1, 9, 3]`.

**Empty tree:** nothing is pushed, and the loop does not start. Result `[]`.

**One node:** `[1]`. Pop 1, write it, push nothing. Result `[1]`.

**Chain to the left:** `[1, 2, null, 3]`. The stack goes `[1]`, `[2]`, `[3]`, `[]`. Result `[1, 2, 3]`.

**Chain to the right:** `[1, null, 2, null, 3]`. The same stack contents and the same result, `[1, 2, 3]`. A chain does not show whether the push order is right, so I need a test with two children.

**Several nodes waiting:** `[1, 2, 5, 3, 4]`. Here 2 has the children 3 and 4.

| Popped | Stack after (top right) | result |
|---|---|---|
| 1 | `[5, 2]` | `[1]` |
| 2 | `[5, 4, 3]` | `[1, 2]` |
| 3 | `[5, 4]` | `[1, 2, 3]` |
| 4 | `[5]` | `[1, 2, 3, 4]` |
| 5 | `[]` | `[1, 2, 3, 4, 5]` |

**Equal values:** `[5, 5, 5]`. Pop the root, push two nodes, pop both. Result `[5, 5, 5]`. The code compares no values.

**Negative values:** `[0, -100, 100, null, -1]`. Pop 0, push 100 and −100. Pop −100, push −1. Pop −1, then 100. Result `[0, -100, -1, 100]`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The order, the empty tree, recursion or loop |
| Example by hand | 3 min | Six nodes, one waiting right child marked |
| Recursion | 4 min | Three lines and the cost |
| The stack | 5 min | Who waits, and why the newest comes first |
| Code | 5 min | About ten lines |
| Test | 6 min | The table of stack contents |
| Challenges | 7 min | Push order, size of the stack |
| Follow-ups | 12 min | Fewer pushes, O(1) memory, saving a tree as text |

This problem alone does not fill 45 minutes. Expect a second question soon, often one of the follow-ups. So do not hurry, but do not stretch it either.

**If you get stuck:** play the stack with slips of paper. Write each node on a slip. Take the top slip, say its value, and lay its children on the pile. You will see which child has to be on top. If the loop does not work at all, write the recursion and ask yourself what is left to do after its last line.

## 9. Interviewer challenges

### About the stack

#### Why do you push the right child first?

**What they are testing:** whether you understand the reversal or learned the line by heart.

**How to reason:** say which child must come off first, and what the stack does to the order.

**What I say:** "The left subtree must be finished before the right one starts. The stack gives back the newest element. So the left child has to go on last. With the other order I get node, right, left. For my example that is 7, 9, 3, 2, 1, 4."

**Nuance:** a tree in which no node has two children gives the same output for both orders. Example 1 of the problem is such a tree. So passing it proves nothing about the push order.

#### What if you use a queue instead of the stack?

**What they are testing:** whether you know which part of the code decides the order.

**How to reason:** the loop stays the same. Only the choice of the next node changes: oldest instead of newest.

**What I say:** "Then the siblings come before the children, and I get the tree level by level. With my push order it would be each level from right to left: 7, 9, 2, 3, 1, 4. If I add the left child first, it's the normal level order. So the container decides: stack for depth, queue for levels."

**Nuance:** in Java, one word makes the difference. `Deque.add` puts an element at the end, `push` at the front. With `add` and `pop` on the same `ArrayDeque`, you have a queue without noticing it.

### About cost

#### How big does the stack get? Is it really the height?

**What they are testing:** whether you can prove a bound and find the shape that reaches it.

**How to reason:** ask who can be on the stack together with a given node.

**What I say:** "Below the top, there are only right children whose left sibling is on the path to the place where I'm working. There's one at most for each level, and none on the first level. With the top itself, that's at most h. A left chain where each node also has a right child reaches it. A plain chain needs only one place, because the parent has left the stack before the child comes."

**Nuance:** the recursion behaves differently. For a chain it has all n calls open.

## 10. Follow-up questions the interviewer might ask

**"Save the tree as text, so that it can be rebuilt."**
Write it in preorder, and write a mark for each missing child. The parent always comes before its children, so the reader can create each node at once and attach what follows. O(n) time, O(h) space besides the text. See [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]].

**"Is the plain preorder list enough to rebuild the tree?"**
No. `[1, 2]` belongs to two trees: 2 can be the left or the right child. With the inorder list as a second input, and distinct values, the tree is fixed: [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]. That takes O(n) expected time with a hash map, and O(n) space.

**"The nodes have a list of children instead of two."**
Push the children from the last to the first. Everything else stays. O(n) time. The stack can now hold several siblings per level, so O(n) space in the worst case, for example for a root with n − 1 children.

**"Turn the tree into a list in place: each node's right link leads to the next node in preorder."**
If a node has a left child, hang its right subtree below the rightmost node of its left subtree. Then move the left subtree to the right side, and go one step to the right. O(n) time, O(1) space. It is the idea of the threads, but the new links stay.

**"Give me an iterator."**
Keep the stack as a field. `next()` pops a node, pushes its children and returns the value. `hasNext()` asks whether the stack is empty. Each call does at most one pop and two pushes, and the stack takes O(h) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Testing only with chains.** They hide a wrong push order. Use a tree in which a node on the left has two children.
- **Mixing up preorder and level order.** They agree on the first value, and often on the second. In the example, preorder continues with 4, level order with 9.
- **Claiming that a chain is the worst case for the stack.** It is the worst case for the recursion. The stack in Approach 3 holds one node.

### Implementation mistakes

> [!MISTAKE] Left child pushed first
> The code runs and returns all values, but in the order node, right, left. `[7, 2, 9, 4, 1, null, 3]` gives `[7, 9, 3, 2, 1, 4]`. Example 1, `[1, null, 2, 3]`, still gives the right answer `[1, 2, 3]` (both verified).

- **Pushing `null`.** Without the checks, `ArrayDeque.push(null)` throws a `NullPointerException` at the first missing child (verified).
- **`add` instead of `push`.** On a `Deque`, `add` puts the node at the other end. `[7, 2, 9, 4, 1, null, 3]` then gives `[7, 9, 2, 3, 1, 4]` (verified).
- **`pop` instead of `poll` in Approach 4.** At the end the stack is empty. `poll` returns `null` and the loop stops. `pop` throws a `NoSuchElementException` (verified).
- **Never taking from the stack in Approach 4.** Going only to `node.left` writes the left edge of the tree, `[7, 2, 4]`, and stops (verified).
- **Morris: writing at the second arrival.** Then the output is the inorder list, `[4, 2, 1, 7, 9, 3]`. Writing at every arrival gives `[7, 2, 4, 2, 1, 7, 9, 3]` (both verified).

## 12. Pattern recognition

**The pattern:** depth-first traversal in which each node is handled before its subtrees. As a loop: take a subtree from a stack, handle its root, put its children back.

**Signals in the problem statement:**

- A parent must be handled before its children: copying a tree, writing it to a file, printing an outline.
- Information flows down from the root: a depth, a sum so far, the largest value on the path.
- "Preorder", or "root first".

**Related problems in this list:**

- [[nc-serialize-deserialize-tree|Serialize/Deserialize Tree]]: preorder with marks for missing children.
- [[nc-count-good-nodes-in-tree|Count Good Nodes In Tree]]: each node hands the largest value so far down to its children.
- [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]: the first preorder value is the root.
- [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]]: the node waits for its left side.
- [[nc-binary-tree-level-order-traversal|Binary Tree Level Order Traversal]]: the same kind of loop with a queue.

**Takeaway:** a loop with a to-do container visits any tree. A stack goes deep, and the element that should come first has to be pushed last.

## 13. 60-second revision card

**Key insight:** a value can be written as soon as its node is reached. Only the right children have to wait, and the newest one is needed first.

**Invariant:** the values still missing are the subtrees on the stack, from top to bottom, each in preorder.

**Complexity:** O(n) time, O(h) memory for the stack. Morris traversal needs O(1) memory, but changes links during the run.

**Code skeleton:**

```java title="Preorder with a stack, the body of the method" fragment="public List<Integer> preorderTraversal(TreeNode root)"
List<Integer> result = new ArrayList<>();
Deque<TreeNode> todo = new ArrayDeque<>();
if (root != null) todo.push(root);
while (!todo.isEmpty()) {
    TreeNode node = todo.pop();
    result.add(node.val);                               // before both subtrees
    if (node.right != null) todo.push(node.right);      // waits below the left child
    if (node.left != null) todo.push(node.left);        // popped in the next round
}
return result;
```

**Main traps:**

- Push right before left.
- Never push `null`.
- Test with a node that has two children.

**What to say in one breath:** "I keep a stack of subtrees that are still to do. I pop one, write its root, and push the right child and then the left child, so the left one is on top. The left subtree is finished before the right one is touched. Each node is pushed and popped once: O(n) time, and at most h nodes on the stack."
