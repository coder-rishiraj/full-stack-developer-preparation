---
problemId: nc-binary-tree-postorder-traversal
title: Binary Tree Postorder Traversal
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-postorder-traversal/
difficulty: easy
patterns: [trees, dfs, stack, recursion]
relatedLessons: [a6-binary-trees, a6-dfs, a1-recursion, a5-stack, a6-height-depth]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get `root`, the top node of a binary tree. Return a list with the values of all nodes in **postorder**.

Postorder means that a node comes after everything below it. First everything below its left child, then everything below its right child, and the node itself last.

It is the order in which you delete a folder: first the content of all its subfolders, then the folder.

The examples write a tree level by level, from left to right. `null` marks a missing child.

**Example 1**

- Input: `root = [1, null, 2, 3]`
- Output: `[3, 2, 1]`
- Why: 3 is below 2, and 2 is below 1. The deepest node comes first.

**Example 2**

- Input: `root = [1, 2, 3, 4, 5, null, 8, null, null, 6, 7, 9]`
- Output: `[4, 6, 7, 5, 2, 9, 8, 3, 1]`
- Why: the left side of 1 is written first (4, 6, 7, 5, 2), with 2 at its end. Then the right side (9, 8, 3). The root is the last value.

**What the problem statement guarantees**

- The tree has between 0 and 100 nodes. So it may be empty: `root = []` gives `[]`.
- −100 ≤ `Node.val` ≤ 100. Values may repeat.
- The statement adds a follow-up: solve it without recursion too.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The short solution takes a few minutes. The version without recursion is harder here than for the other common orders, so give it real time. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a tree with six nodes in which one node has two children and one has only a right child.
2. Write the answer by hand. Check that every node stands after all nodes below it.
3. Set a timer for 25 minutes. Write the short version first.
4. For the second version, look at one node with two children. How many times do you pass it? How do you know which time it is?
5. Test your code with two children that have the same value.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You pass a node with two children on the way down, then between its two sides, and once more when both are done. Only the last time counts. What tells the last time from the one before?

> [!HINT] Hint 2: the kind of tool you need
> Keep the nodes that are not finished on a stack. When you come back to the node on top, you need one more fact: whether its right side has been done. The node that you finished most recently answers this.

> [!HINT] Hint 3: almost the whole plan
> Go left and push every node. Then look at the top of the stack without removing it. If it has a right child, and that child is not the node you finished last, go into the right side. Otherwise both sides are done: write the value, remove the node, and remember it as the last one finished.

**Check yourself before revealing the walkthrough**

- [ ] The root is always the last value
- [ ] The empty tree gives an empty list
- [ ] My loop works for a node that has only a right child
- [ ] It works when two children have equal values
- [ ] I can say whether my code visits the nodes in postorder, or only returns the values in postorder

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each node comes after both of its subtrees, left subtree first. Is that right?

**Interviewer:** Yes. Left, right, node.

**Me:** Let me try it.

```text
        8
      /   \
     3     5
      \   / \
      6  2   7
```

**Me:** On the left side, 3 has only a right child, 6. So 6, then 3. On the right side, 5 has two children: 2, 7, then 5. The root is last. That gives 6, 3, 2, 7, 5, 8.

**Interviewer:** Good.

**Me:** I notice that I passed 8 early, but I may not write it until the very end. In between, I come back to it once, after its left side, and still have to wait.

**Interviewer:** That's the interesting part of this problem.

**Me:** Can the tree be empty, and can values repeat?

**Interviewer:** Yes to both. An empty tree gives an empty list. There are at most 100 nodes.

**Me:** One question about the goal. Do you only need the list at the end? Or should each node really be handled after its children, for example because something is computed or released there?

**Interviewer:** Why does it matter?

**Me:** There's a short trick that produces the values backwards and turns the list round. The result is right, but the nodes are touched in another order.

**Interviewer:** The list is enough for the task. But I'd like to see a version that handles the nodes in the true order as well.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | `root` can be `null`. Speed is no concern. A chain has at most 100 levels, so recursion is safe. |
| −100 ≤ `Node.val` ≤ 100 | Values can repeat. To recognise a node, I must compare references, not values. |
| Follow-up: solve it without recursion | The version with a stack needs a way to know when a node is ready. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The returned list is what counts | Building the list backwards and reversing it is a legal answer. |
| A version that handles nodes in the true order is welcome | I should end with one that writes each value at the right moment. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree must look the same after the call | The statement asks only for a list, so a caller expects an unchanged tree. |
| The links form a real tree | No node has two parents, and there is no cycle. |

### Edge cases I will keep in mind

- The empty tree.
- One node.
- A chain to the left: no node ever has a right side.
- A chain to the right: every node waits for its right side.
- Two children with the same value, and a tree with equal values only.
- Negative values.

## 4. Think out loud: from first idea to best solution

> "Recursion does it: left, right, then the node. For a loop, I first find a shortcut: write node, right, left, and reverse the list. It's short, but it doesn't visit the nodes in postorder. For the true order, a node has to come back after both children. I can put it on the stack a second time with a mark. Or I leave it there and look at what I finished last. The second way needs no marks, and that's my answer."

In the costs below, n is the number of nodes. h is the **height**, counted here as the number of nodes on the longest path from the root downwards. A tree with all levels full has h ≈ log₂ n. A chain has h = n.

### Approach 1: Return a list from every call (copies values)

#### What I say out loud

> "The method returns the postorder of a tree. For a node, I take the list of the left child, add the list of the right child, and add my value at the end."

#### Intuition

A node with everything below it is a tree of its own, a **subtree**. The method calls itself for both subtrees. That is **recursion** ([[a1-recursion|lesson]]).

What a call promises: *I return the postorder list of the tree below this node.* The calls for the children work on smaller trees, so I may rely on their promise. The smallest tree, the empty one, is answered directly.

#### Algorithm

1. If the node is `null`, return an empty list.
2. Append the list of the left child, then the list of the right child.
3. Append the node's value and return the list.

#### Why it is correct

If the two lists are right, then "left list, right list, value" is the definition of postorder. The empty tree is right, and every other tree is built from smaller ones.

#### Dry run

The tree from the interview, `[8, 3, 5, null, 6, 2, 7]`.

```mermaid title="What each call returns"
flowchart TD
    A["call for 8"] -->|"6, 3"| B["call for 3 (left child)"]
    A -->|"2, 7, 5"| C["call for 5 (right child)"]
    B -->|"6"| D["call for 6 (right child)"]
    C -->|"2"| E["call for 2 (left child)"]
    C -->|"7"| F["call for 7 (right child)"]
```

| Call for | Left list | Right list | Returns |
|---|---|---|---|
| 6 | `[]` | `[]` | `[6]` |
| 3 | `[]` | `[6]` | `[6, 3]` |
| 2 | `[]` | `[]` | `[2]` |
| 7 | `[]` | `[]` | `[7]` |
| 5 | `[2]` | `[7]` | `[2, 7, 5]` |
| 8 | `[6, 3]` | `[2, 7, 5]` | `[6, 3, 2, 7, 5, 8]` |

Notice the first column: 6, 3, 2, 7, 5, 8. The calls finish in postorder. A call can only finish after the calls it made.

#### Java code

```java title="Approach 1: return a list from every call"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        if (root == null) {
            return result;                                   // an empty tree has no values
        }
        result.addAll(postorderTraversal(root.left));        // copies the whole left list
        result.addAll(postorderTraversal(root.right));       // copies the whole right list
        result.add(root.val);
        return result;
    }
}
```

#### Time complexity

**O(n · h)**: a value is copied once for every node above it. In the dry run that is 8 copies for 6 values. A chain of 100 nodes needs 0 + 1 + … + 99 = 4,950 copies, so the cost for chains is O(n²). For balanced trees it is O(n log n).

#### Space complexity

**O(n)** for the lists that are not joined yet, plus O(h) for the open calls. The returned list is the output and is not counted.

#### The bridge to the next approach

> "The table shows it: the calls already finish in postorder. If each call writes its value into one common list as its very last action, the list is right without any joining."

### Approach 2: One shared list

#### What I say out loud

> "The helper calls itself for the left child, then for the right child, and then adds the value to a shared list. That's three lines, and linear."

#### Intuition

The promise of the helper: *when the call returns, the postorder of its subtree has been appended to the list.*

#### Algorithm

1. Create `result` and call `collect(root)`.
2. `collect(node)`: return if `node` is `null`. Do the left child, then the right child, then add the value.

#### Why it is correct

The first call appends the left subtree, the second one the right subtree. The value comes directly after them. That is the definition.

#### Dry run

`[8, 3, 5, null, 6, 2, 7]`. Calls for `null` are left out.

| Event | Open calls | result |
|---|---|---|
| enter 8 | 8 | `[]` |
| enter 3; it has no left child | 8, 3 | `[]` |
| enter 6; it has no children: write 6 | 8, 3, 6 | `[6]` |
| 6 returns, write 3 | 8, 3 | `[6, 3]` |
| 3 returns, enter 5 | 8, 5 | `[6, 3]` |
| enter 2, write 2 | 8, 5, 2 | `[6, 3, 2]` |
| 2 returns, enter 7, write 7 | 8, 5, 7 | `[6, 3, 2, 7]` |
| 7 returns, write 5 | 8, 5 | `[6, 3, 2, 7, 5]` |
| 5 returns, write 8 | 8 | `[6, 3, 2, 7, 5, 8]` |

Look at node 8. Control comes back to it twice: after 3 and after 5. The first time the call goes on with the right child, the second time it writes. How does the call know which time it is? Java remembers the line at which each call goes on. A loop has no such memory, and that is the problem of this page.

#### Java code

```java title="Approach 2: one shared list"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        collect(root, result);
        return result;
    }

    /** Appends the values of this subtree to result, in postorder. */
    private static void collect(TreeNode node, List<Integer> result) {
        if (node == null) {
            return;
        }
        collect(node.left, result);
        collect(node.right, result);
        result.add(node.val);
    }
}
```

#### Time complexity

**O(n)**: one call per node and one per missing child, 2n + 1 calls in total, each with constant work.

#### Space complexity

**O(h) auxiliary space** for the open calls: 7 levels for a balanced tree of 100 nodes, 100 for a chain. I ran chains of 100 nodes to the left, to the right and in a zigzag. For very deep trees the call stack could overflow. The limit depends on the JVM and its settings.

#### The bridge to the next approach

> "Now without recursion. Preorder is easy with a stack: pop a node, write it, push its children. There the node comes first. Here it comes last. What if I read postorder from the back? It is node, right subtree, left subtree, and each part is again backwards. That's preorder with the two sides exchanged! So I write that, and reverse the list at the end."

### Approach 3: Write it backwards and reverse (does not visit in postorder)

#### What I say out loud

> "I use the preorder loop, but I take the right child before the left one. That writes node, right, left. The reverse of this is left, right, node. It's quick to write. One warning: the nodes are visited in the wrong order. Only the list is right."

#### Intuition

```text
postorder                    6   3   2   7   5   8
read from the back           8   5   7   2   3   6

rule for the back version    node, then right side, then left side
                             8     5 7 2            3 6
```

Notice that the second line starts with the root. So its values can be written on the way down, and no node has to wait. The stack is the to-do list from the page on [[nc-binary-tree-preorder-traversal|preorder traversal]].

#### Algorithm

1. Push the root, if there is one.
2. While the stack is not empty: pop a node and write its value. Push its left child, then its right child. The right one is popped first.
3. Reverse the list.

#### Why it is correct

The loop writes "node, right subtree, left subtree" for every subtree. Call this list B. Reversing B puts the left part first, then the right part, then the node, and each part is reversed inside too. For one node, both lists are equal. For larger trees, the reversed parts are right because they belong to smaller trees. So the reversed B is the postorder.

#### Dry run

`[8, 3, 5, null, 6, 2, 7]`

| Popped | Stack after pushing the children (top right) | result |
|---|---|---|
| 8 | `[3, 5]` | `[8]` |
| 5 | `[3, 2, 7]` | `[8, 5]` |
| 7 | `[3, 2]` | `[8, 5, 7]` |
| 2 | `[3]` | `[8, 5, 7, 2]` |
| 3 | `[6]` | `[8, 5, 7, 2, 3]` |
| 6 | `[]` | `[8, 5, 7, 2, 3, 6]` |
| reverse | | `[6, 3, 2, 7, 5, 8]` |

#### Java code

```java title="Approach 3: write it backwards and reverse"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<TreeNode> todo = new ArrayDeque<>();
        if (root != null) {
            todo.push(root);
        }
        while (!todo.isEmpty()) {                            // writes node, right, left
            TreeNode node = todo.pop();
            result.add(node.val);
            if (node.left != null) {
                todo.push(node.left);
            }
            if (node.right != null) {                        // right is pushed last, so it comes first
                todo.push(node.right);
            }
        }
        Collections.reverse(result);                         // now left, right, node
        return result;
    }
}
```

#### Time complexity

**O(n)**: n rounds, and at most n/2 swaps for the reversal.

#### Space complexity

**O(h) auxiliary space** for the stack, and only 1 node for a chain. The reversal works inside the output list.

But the list itself is needed until the end. The first correct value is known only after the whole tree has been visited.

#### The bridge to the next approach

> "The list is right, but I touch the root first. If the task were to delete the nodes, or to compute something from the children, this would not work: the parent is handled before its children. For the true order, a node has to come back after both sides. So what if I put it back on the stack, below its two children? Then it's popped a second time, at the right moment. I only need to mark that it is the second time."

### Approach 4: Every node goes on the stack twice

#### What I say out loud

> "A stack entry is a node and a flag: are its children done? When I pop an entry without the flag, I push the node again with the flag, and then the right and the left child. When I pop an entry with the flag, I write the value."

#### Intuition

One entry "open 5" is replaced by a small plan of three entries: open 2, open 7, write 5. In the picture, a star means "children done, write it".

```text
stack (top on the right)        what the top entry does

[8]                             open 8: plan 3, 5, then 8*
[8*, 5, 3]                      open 3: plan 6, then 3*
[8*, 5, 3*, 6]                  open 6: plan 6*
[8*, 5, 3*, 6*]                 write 6
[8*, 5, 3*]                     write 3
[8*, 5]                         open 5: plan 2, 7, then 5*
```

Notice that 8* lies at the bottom. Nothing can reach it before everything above it is gone, and that is its whole subtree.

#### Algorithm

1. Push the root without the flag, if there is one.
2. Pop an entry. If it has the flag, write the value.
3. Otherwise push the same node with the flag, then the right child, then the left child, both without the flag.

#### Why it is correct

**Invariant:** reading the stack from top to bottom, "open" stands for the whole postorder of a subtree, and "write" for one value. Together they give exactly the missing part of the output.

Replacing "open x" by "open left, open right, write x" does not change what is described, because that is the definition of postorder. When the stack is empty, nothing is missing.

#### Dry run

`[8, 3, 5, null, 6, 2, 7]`. The star is the flag.

| Popped | Stack after the round (top right) | result |
|---|---|---|
| 8 | `[8*, 5, 3]` | `[]` |
| 3 | `[8*, 5, 3*, 6]` | `[]` |
| 6 | `[8*, 5, 3*, 6*]` | `[]` |
| 6* | `[8*, 5, 3*]` | `[6]` |
| 3* | `[8*, 5]` | `[6, 3]` |
| 5 | `[8*, 5*, 7, 2]` | `[6, 3]` |
| 2 | `[8*, 5*, 7, 2*]` | `[6, 3]` |
| 2* | `[8*, 5*, 7]` | `[6, 3, 2]` |
| 7 | `[8*, 5*, 7*]` | `[6, 3, 2]` |
| 7* | `[8*, 5*]` | `[6, 3, 2, 7]` |
| 5* | `[8*]` | `[6, 3, 2, 7, 5]` |
| 8* | `[]` | `[6, 3, 2, 7, 5, 8]` |

Twelve rounds for six nodes.

#### Java code

```java title="Approach 4: every node goes on the stack twice"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    /** One entry of the to-do stack: open the node, or write its value. */
    private static final class Task {
        final TreeNode node;
        final boolean childrenDone;

        Task(TreeNode node, boolean childrenDone) {
            this.node = node;
            this.childrenDone = childrenDone;
        }
    }

    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<Task> todo = new ArrayDeque<>();
        if (root != null) {
            todo.push(new Task(root, false));
        }
        while (!todo.isEmpty()) {
            Task task = todo.pop();
            TreeNode node = task.node;
            if (task.childrenDone) {
                result.add(node.val);
                continue;
            }
            todo.push(new Task(node, true));                 // comes back after both children
            if (node.right != null) {
                todo.push(new Task(node.right, false));
            }
            if (node.left != null) {
                todo.push(new Task(node.left, false));
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**: each node is pushed twice and popped twice, so 2n rounds with constant work.

#### Space complexity

**O(h) auxiliary space**: per level, at most the marked node of the path and one waiting right child. So fewer than 2h entries. A complete tree of 100 nodes (h = 7) needed 13, a chain of 100 nodes needed 100. Each entry is a small object of its own.

#### The bridge to the next approach

> "This is correct and easy to argue about. But each node gets two entries, only to know whether its sides are done. Can I find that out without the mark? I leave the node on the stack until it's written. When I come back to it, I came from somewhere: from its left side or from its right side. If the node I finished last is its right child, both sides are done. One variable replaces all the flags."

### Approach 5: One stack and the node finished last (recommended)

#### What I say out loud

> "I walk left and push every node. Then I look at the top node, without popping it. If it has a right child that isn't the one I finished last, I still have to do the right side, so I go there. Otherwise both sides are done: I write it, pop it, and remember it as the last one finished."

#### Intuition

A node stays on the stack from the moment it is entered until it is written. So the stack always holds the path from the root to the current place.

When the walk looks at the top node, its left side is always finished. The only open question is the right side. There are three cases:

```text
top node has          last finished node        meaning

no right child        anything                  nothing to wait for: write
a right child R       not R                     right side missing: enter R
a right child R       R                         back from the right: write
```

Notice why looking at one node is enough. The right child is always the last node of the right subtree to be written, because it is the root of that subtree. After it, the very next thing is a look at its parent.

#### Algorithm

1. `node = root`, `lastDone = null`, the stack `open` is empty.
2. While `node` is not `null` or the stack is not empty:
   - while `node` is not `null`: push it and go left;
   - look at the top node, `top`;
   - if `top.right` exists and is not `lastDone`: set `node = top.right`;
   - otherwise write `top.val`, pop it, and store it in `lastDone`.

#### Why it is correct

**Invariant** (at the moment of `peek`): the left subtree of `top` is written completely, and `top` itself is not.

- **After walking left**, the top node has no left child. So its left subtree is empty.
- **After writing a left child** L, its parent is on top. L was the last node of the left subtree.
- **After writing a right child** R, its parent is on top, and `lastDone` is R. The left side was done before the walk entered R.

So the decision is right in each case. If the last finished node is `top.right`, both sides are complete. If it is another node, or `null`, the right side has not been entered, because it would have ended with `top.right`.

After entering a right side, `lastDone` cannot be `top.right` by accident, since the code compares **references** and each node object exists only once in the tree.

Each node is pushed once, entered to the right at most once, and popped once. So the loop ends.

**The 20-second version to say to the interviewer:**

> "A node stays on the stack until both sides are done. When I look at the top node, its left side is finished. For the right side I check whether the node I finished last is the right child, because the right child is always the last one written in the right subtree. If it is, or if there's no right child, I write the node. Otherwise I go right. That's O(n) time and O(h) memory, and the nodes are handled in true postorder."

#### Dry run

`[8, 3, 5, null, 6, 2, 7]`. One row per round of the outer loop.

| Pushed | `open` (top right) | `top.right` | `lastDone` | Decision | result |
|---|---|---|---|---|---|
| 8, 3 | `[8, 3]` | 6 | `null` | enter 6 | `[]` |
| 6 | `[8, 3, 6]` | `null` | `null` | write 6 | `[6]` |
| none | `[8, 3]` | 6 | 6 | write 3 | `[6, 3]` |
| none | `[8]` | 5 | 3 | enter 5 | `[6, 3]` |
| 5, 2 | `[8, 5, 2]` | `null` | 3 | write 2 | `[6, 3, 2]` |
| none | `[8, 5]` | 7 | 2 | enter 7 | `[6, 3, 2]` |
| 7 | `[8, 5, 7]` | `null` | 2 | write 7 | `[6, 3, 2, 7]` |
| none | `[8, 5]` | 7 | 7 | write 5 | `[6, 3, 2, 7, 5]` |
| none | `[8]` | 5 | 5 | write 8 | `[6, 3, 2, 7, 5, 8]` |

Compare rows 4 and 9. Both times 8 is on top, alone on the stack. Only `lastDone` is different: 3 is the left child, 5 is the right one.

#### Java code

```java title="Approach 5: one stack and the node finished last (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<TreeNode> open = new ArrayDeque<>();           // nodes that are not written yet
        TreeNode node = root;                                // the subtree to enter next, or null
        TreeNode lastDone = null;                            // the node written most recently
        while (node != null || !open.isEmpty()) {
            while (node != null) {                           // enter: go left as far as possible
                open.push(node);
                node = node.left;
            }
            TreeNode top = open.peek();                      // look at it, but leave it on the stack
            if (top.right != null && top.right != lastDone) {
                node = top.right;                            // its right subtree is still missing
            } else {
                result.add(top.val);                         // both subtrees are finished
                lastDone = open.pop();
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**. Each round either enters a right child or writes a node. So there are at most n − 1 + n rounds. All steps to the left together are at most n pushes. A chain to the right of 100 nodes needed 199 rounds.

#### Space complexity

**O(h) auxiliary space**. The stack holds the path from the root to the current node, so it reaches exactly h nodes at the deepest point: 7 for a complete tree of 100 nodes, 100 for a chain in any direction. This differs from inorder, where a node leaves the stack before its right side.

#### The bridge to the alternative

> "Can the stack go away completely? In principle yes: the unused links of the tree can hold the way back. For postorder this is awkward, because at the second return to a node, the right side is still missing. But Approach 3 only needs a preorder walk, and that one works well without a stack. So I combine the two."

### Alternative: O(1) extra memory with threads and a reversal (changes links during the run)

#### What I say out loud

> "I take the backwards order from Approach 3: node, right, left. Instead of a stack I use Morris traversal, with left and right exchanged. Then I reverse the list. It needs no memory besides the output. But it changes links during the run, and it doesn't handle the nodes in postorder."

#### Intuition

A node without a left child has a free `left` link. Before entering the right subtree of a node, the code goes to the leftmost node in there and lets its `left` link point back to the node. This temporary link is a **thread**. The page on [[nc-binary-tree-inorder-traversal|inorder traversal]] explains the idea step by step.

```mermaid title="The links while node 7 is being visited"
flowchart TD
    A["8"] --> B["3 (left child)"]
    A --> C["5 (right child)"]
    B --> D["6 (right child)"]
    C --> E["2 (left child)"]
    C --> F["7 (right child)"]
    F -. "thread" .-> C
    E -. "thread" .-> A
```

Notice where the threads lead. After 7, the walk goes back to 5 and from there to 2. After 2, it goes back to 8 and from there to 3.

#### Algorithm

1. `node = root`. While `node` is not `null`:
2. If there is no right child: write the value and go left.
3. Otherwise find `last`: go to the right child, then left as long as possible, but stop if the left link points to `node`.
4. If `last.left` is `null`: write the value, set `last.left = node`, go right.
5. Otherwise: set `last.left = null` and go left.
6. At the end, reverse the list.

#### Why it is correct

It is the Morris preorder walk in the mirror. A node is written before its right subtree is entered, and the left subtree follows after the thread leads back. So the list is node, right, left, the same list as in Approach 3, and its reverse is the postorder. Every thread is removed at the second arrival.

#### Dry run

`[8, 3, 5, null, 6, 2, 7]`

| `node` | `last` | What happens | result | Next `node` |
|---|---|---|---|---|
| 8 | 2 | write 8, set `2.left = 8` | `[8]` | 5 |
| 5 | 7 | write 5, set `7.left = 5` | `[8, 5]` | 7 |
| 7 | none, no right child | write 7 | `[8, 5, 7]` | 5, through the thread |
| 5 | 7 | set `7.left = null` | `[8, 5, 7]` | 2 |
| 2 | none, no right child | write 2 | `[8, 5, 7, 2]` | 8, through the thread |
| 8 | 2 | set `2.left = null` | `[8, 5, 7, 2]` | 3 |
| 3 | 6 | write 3, set `6.left = 3` | `[8, 5, 7, 2, 3]` | 6 |
| 6 | none, no right child | write 6 | `[8, 5, 7, 2, 3, 6]` | 3, through the thread |
| 3 | 6 | set `6.left = null` | `[8, 5, 7, 2, 3, 6]` | `null`: stop |
| | | reverse | `[6, 3, 2, 7, 5, 8]` | |

#### Java code

```java title="Alternative: threads and a reversal"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> postorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        TreeNode node = root;
        while (node != null) {                               // writes node, right, left
            if (node.right == null) {
                result.add(node.val);
                node = node.left;                            // a real child, or a thread back up
                continue;
            }
            TreeNode last = node.right;                      // the leftmost node of the right subtree
            while (last.left != null && last.left != node) {
                last = last.left;
            }
            if (last.left == null) {                         // first arrival: write, lay the thread
                result.add(node.val);
                last.left = node;
                node = node.right;
            } else {                                         // second arrival: take the thread away
                last.left = null;
                node = node.left;
            }
        }
        Collections.reverse(result);                         // now left, right, node
        return result;
    }
}
```

#### Time complexity

**O(n)**: each node is reached at most twice, and the searches for `last` follow each left link at most twice.

#### Space complexity

**O(1) auxiliary space** besides the output list. If the values must be handled one by one without a list, this method does not help.

## 5. Comparison table

n is the number of nodes, h the number of nodes on the longest path from the root down.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List from every call | O(n log n) for a balanced tree | O(n · h), O(n²) for a chain | O(n) |
| 2. One shared list | O(n) | O(n) | O(h) call stack |
| 3. Backwards and reverse | O(n) | O(n) | O(h), 1 for a chain |
| 4. Every node twice | O(n) | O(n) | O(h), fewer than 2h entries |
| 5. Node finished last | O(n) | O(n) | O(h), exactly h nodes |
| Alt. Threads and a reversal | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List from every call | The definition as code | Copies values once per level | As a first thought |
| 2. One shared list | Shortest; true postorder | Depth limited by the call stack | When recursion is allowed |
| 3. Backwards and reverse | Very short loop | Not a true postorder visit; nothing is ready before the end | When only the list matters and time is short |
| 4. Every node twice | Easy to explain; works for any order by moving one line | Two entries per node, extra objects | When you want the safest true version |
| 5. Node finished last | One stack of nodes; true postorder | The condition has three cases | The answer to give |
| Alt. Threads and a reversal | No extra memory | Changes the tree during the run; not a true postorder visit | When O(1) memory is demanded and only the list matters |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 5. It answers the follow-up fully: no recursion, one stack, and each node is handled after both of its subtrees.

**A good path through the interview:** say Approach 2, mention Approach 3 with its limit, then write Approach 5. If you lose the thread in the condition, fall back to Approach 4. It is a little longer and hard to get wrong.

**Is it optimal?** In time, yes, because n values have to be written. In memory, O(h) is what a stack costs. The alternative saves it, but it changes the tree and gives up the true order.

**Where to stop:** at Approach 5. A Morris version that handles the nodes in true postorder exists. It has to reverse whole paths of links and turn them back. Mention it, but do not write it unless you are asked.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack is called `open`, because its nodes are entered and not finished."

> "The first half is the walk to the left, the same as for inorder."

> "Now I use `peek`, not `pop`. The node may have to stay for its right side."

> "The condition has two parts. No right child means nothing to wait for. And if the right child is the node I finished last, I'm coming back from it. I compare with `!=` on the nodes. That's a comparison of references, and that's what I want here. Values could be equal."

> "When I write a node, I pop it and store it in `lastDone`. `node` is `null` at this point, so the next round looks at the parent."

### Testing out loud

**Normal case:** `[8, 3, 5, null, 6, 2, 7]`, traced in section 4. Result `[6, 3, 2, 7, 5, 8]`.

**Empty tree:** `node` is `null`, the stack is empty, the loop does not start. Result `[]`.

**One node:** `[1]`. Push 1. There is no right child: write it and pop it. Result `[1]`.

**Chain to the left:** `[1, 2, null, 3]`. Push 1, 2, 3 in the first round. Then three rounds in which the top node has no right child: write 3, 2, 1. Result `[3, 2, 1]`.

**Chain to the right:** `[1, null, 2, null, 3]`.

| `open` (top right) | `top.right` | `lastDone` | Decision |
|---|---|---|---|
| `[1]` | 2 | `null` | enter 2 |
| `[1, 2]` | 3 | `null` | enter 3 |
| `[1, 2, 3]` | `null` | `null` | write 3 |
| `[1, 2]` | 3 | 3 | write 2 |
| `[1]` | 2 | 2 | write 1 |

Result `[3, 2, 1]`.

**Two equal children:** `[1, 2, 2]`. After the left 2 is written, 1 is on top, and `lastDone` is the left 2. The right child is another object, so the code enters it. Result `[2, 2, 1]`. With a comparison of values, the right 2 would be skipped.

**Equal values only:** `[5, 5, 5]`. The same steps. Result `[5, 5, 5]`.

**Negative values:** `[0, -100, 100, null, -1]`. −100 has the right child −1, so −1 is written first, then −100. Then 100, then 0. Result `[-1, -100, 100, 0]`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The order, the empty tree, equal values; list only or true order |
| Example by hand | 3 min | Six nodes, one with only a right child |
| Recursion | 4 min | Approach 2 with its cost |
| The backwards trick | 4 min | Why it works, and what it does not do |
| The true order | 6 min | The three cases for the node on top |
| Code | 8 min | Approach 5 |
| Test | 7 min | The table with `lastDone`, a right chain, equal children |
| Challenges and follow-ups | 10 min | References or values, height, deleting a tree |

The time belongs to the three cases. Write them down as a small table before you code. The code is then a copy of the table.

**If you get stuck:** act it out for one node with two children. Say aloud each time you come back to it, and what you know at that moment. If the condition still does not come, write Approach 4. Say that the flag is the thing you would like to save.

## 9. Interviewer challenges

### About the order

#### Your reversing version returns the right list. What is wrong with it?

**What they are testing:** whether you see the difference between the output and the visit.

**How to reason:** imagine that "write the value" is replaced by another action, one that needs the children to be finished.

**What I say:** "Nothing, if the list is all you want. But the loop handles the root first and the leaves late. Suppose I had to compute the height of each node from its children, or free each node after its children. Then the actions would run in the wrong order, and I can't reverse actions that have happened. It also can't deliver the first value early."

**Nuance:** you could store the nodes in that order and go through them backwards in a second pass. That works, but it needs O(n) memory for the nodes instead of O(h).

#### How do you know that `lastDone` is enough? Why not a set of visited nodes?

**What they are testing:** whether the variable is a guess or a conclusion.

**How to reason:** ask which node is written directly before the walk looks at a parent again.

**What I say:** "The right child is the root of the right subtree, so it's the last one written there. Directly after that, its parent is on top. So at the only moment when I need the answer, it's in `lastDone`. A set of finished nodes would work too. It would cost O(n) memory and hashing for something one variable tells me."

**Nuance:** a `HashSet` of nodes compares references as long as the class does not define `equals`. A set of values would be wrong, since values repeat.

### About details

#### What happens if you compare values instead of nodes?

**What they are testing:** care with equal values, which the constraints allow.

**How to reason:** find a tree in which the node finished last has the value of the right child but is another node.

**What I say:** "Take `[1, 2, 2]`. After the left 2, I look at 1. Its right child has the value 2, and the last value is 2. The code thinks the right side is done and writes 1. The result is `[2, 1]`, and one node is missing. With references it is right."

**Nuance:** the bug hides well. For my example with six different values, the wrong version gives the right answer.

#### How do the three orders differ in what the stack holds?

**What they are testing:** whether you see one idea behind three programs.

**How to reason:** say for each order when a node leaves the stack.

**What I say:** "In preorder, a node leaves before its children are pushed, so the stack holds only subtrees that have not been started. In inorder, it leaves after its left side. In postorder, it leaves after both sides. So only here is the whole path from the root on the stack."

**Nuance:** this makes the postorder loop useful for questions about paths. At any moment the stack is the list of ancestors.

## 10. Follow-up questions the interviewer might ask

**"Compute the height of the tree without recursion."**
The stack always holds the path from the root. So the height is the largest size it reaches, counted in nodes. O(n) time, O(h) space. With recursion: [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]].

**"Delete all leaves with a given value, again and again until none is left."**
A node can become a leaf when its children are removed. So the children must be handled first, and that is postorder in its true sense. O(n) time, O(h) space. See [[nc-delete-leaves-with-given-value|Delete Leaves With Given Value]].

**"Evaluate an expression tree: numbers in the leaves, operators in the inner nodes."**
An operator needs both results first. Walk in postorder, and keep the results on a second stack: a number is pushed, an operator takes two results and pushes one. O(n) time, O(h) space. The postorder list of such a tree is the input of [[nc-evaluate-reverse-polish-notation|Evaluate Reverse Polish Notation]].

**"Each node has any number of children."**
Approach 4 changes least: push the marked node, then its children from the last to the first. O(n) time. The stack can hold all children of a node, so O(n) space in the worst case.

**"The tree is given as preorder and postorder lists. Is it fixed?"**
Not always, even with distinct values. If a node has one child, the lists do not say whether it is the left or the right one. `[1, 2]` and `[2, 1]` fit two trees. With the inorder list it is fixed. O(n) expected time with a hash map, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reversing the plain preorder.** Preorder is node, left, right. Its reverse is right, left, node, with the sides exchanged. For the example it gives `[7, 2, 5, 6, 3, 8]` instead of `[6, 3, 2, 7, 5, 8]` (verified). The children must be taken right before left.
- **Calling the reversing version a postorder visit.** It handles every parent before its children.
- **Thinking that the second return is the last one.** After the left side, a node with a right child still has to wait.

### Implementation mistakes

> [!MISTAKE] No check for the right side being done
> With only `if (top.right != null) node = top.right;`, the code comes back to 3, sees that it has a right child, and enters 6 again. The output for the example is 6, 6, 6, … and it never ends (verified).

- **Comparing values.** `top.right.val != lastDone.val` gives `[2, 1]` for `[1, 2, 2]` (verified). Compare the nodes.
- **`pop` instead of `peek`.** If the node is popped and written before its right side, the output is the inorder list: `[3, 6, 8, 2, 5, 7]` (verified).
- **Leaving out the `null` check.** With only `top.right != lastDone`, a leaf that is reached after another node was written counts as "right side missing", because `null` is not `lastDone`. The loop then never ends. For one single node it works, since both are `null` (both verified).
- **Approach 4 with the marked node pushed last.** Then it is popped at once, before its children. The output is the preorder list, `[8, 3, 6, 5, 2, 7]` (verified).
- **Forgetting the reversal in Approach 3.** The output starts with the root: `[8, 5, 7, 2, 3, 6]` (verified).

## 12. Pattern recognition

**The pattern:** depth-first traversal in which a node is handled after both subtrees. In a loop, the node stays on the stack, and the code finds out whether it came back from the left or from the right.

**Signals in the problem statement:**

- The answer for a node depends on the answers of its children: height, size, sum, balance.
- Children must be removed or released before their parent.
- "Bottom-up", or "from the leaves".

**Related problems in this list:**

- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the smallest calculation that needs both children first.
- [[nc-balanced-binary-tree|Balanced Binary Tree]] and [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: two results per node, combined on the way up.
- [[nc-delete-leaves-with-given-value|Delete Leaves With Given Value]]: removing nodes from the bottom.
- [[nc-evaluate-reverse-polish-notation|Evaluate Reverse Polish Notation]]: working through a postorder list with a stack.
- [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]]: the same walk to the left, with only one side to wait for.

**Takeaway:** when a node has to wait for two things, the loop needs to know which of them was finished last. In a tree, the last finished node tells it.

## 13. 60-second revision card

**Key insight:** a node stays on the stack until both subtrees are written. It is ready when it has no right child, or when the node finished last is its right child.

**Invariant:** when the top node is looked at, its left subtree is complete. The stack is the path from the root.

**Complexity:** O(n) time, O(h) memory. The reversing version has the same cost, but it does not visit in postorder.

**Code skeleton:**

```java title="Postorder with one stack, the body of the method" fragment="public List<Integer> postorderTraversal(TreeNode root)"
List<Integer> result = new ArrayList<>();
Deque<TreeNode> open = new ArrayDeque<>();
TreeNode node = root, lastDone = null;
while (node != null || !open.isEmpty()) {
    while (node != null) {                                  // enter: go left
        open.push(node);
        node = node.left;
    }
    TreeNode top = open.peek();
    if (top.right != null && top.right != lastDone) {
        node = top.right;                                   // the right side is still missing
    } else {
        result.add(top.val);                                // both sides are finished
        lastDone = open.pop();
    }
}
return result;
```

**Main traps:**

- `peek` first, `pop` only when writing.
- Compare nodes, not values.
- For the reversing version: node, right, left. Not plain preorder.

**What to say in one breath:** "I go left and push. Then I look at the top node. If it has a right child that isn't the node I finished last, I go there. Otherwise both sides are done, so I write it, pop it and remember it. The right child is always the last one written in the right subtree, so one variable is enough. O(n) time, O(h) memory, and a true postorder visit."
