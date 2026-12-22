---
problemId: nc-binary-tree-inorder-traversal
title: Binary Tree Inorder Traversal
source: neetcode
sourceUrl: https://leetcode.com/problems/binary-tree-inorder-traversal/
difficulty: easy
patterns: [trees, dfs, stack, recursion]
relatedLessons: [a6-binary-trees, a6-dfs, a1-recursion, a5-stack, a6-bst]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get `root`, the top node of a binary tree. Every node has a value, and it may have a left child and a right child. Return a list with the values of all nodes in **inorder**.

Inorder is a rule for every node: first everything below its left child, then the node itself, then everything below its right child.

The examples write a tree level by level, from left to right. `null` marks a missing child.

**Example 1**

- Input: `root = [1, null, 2, 3]`
- Output: `[1, 3, 2]`
- Why: 1 has no left child, so 1 comes first. Its right child is 2. Below 2, on the left, is 3. So 3 comes before 2.

**Example 2**

- Input: `root = [1, 2, 3, 4, 5, null, 8, null, null, 6, 7, 9]`
- Output: `[4, 2, 6, 5, 7, 1, 3, 9, 8]`
- Why: everything to the left of the root (4, 2, 6, 5, 7) comes before 1. Everything to the right (3, 9, 8) comes after it. The same rule orders the values inside each part.

**What the problem statement guarantees**

- The tree has between 0 and 100 nodes. So it may be empty: `root = []` gives `[]`.
- −100 ≤ `Node.val` ≤ 100. Values may repeat.
- The statement adds a follow-up: solve it without recursion too.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. There is a short solution, and the statement asks for a second one. The second one is the real exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Draw a tree with five nodes. Give one node only a right child, and another node only a left child.
2. Write the answer below the drawing by hand.
3. Set a timer for 20 minutes. Write the shortest correct version first.
4. Then write a version in which no method calls itself.
5. Follow your code with a finger on the drawing. At each moment, say which nodes you will have to come back to.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The rule for the whole tree is also the rule for each smaller tree below a child. What would you do if somebody handed you the finished lists for the two children?

> [!HINT] Hint 2: the kind of tool you need
> A method that calls itself for the left child and then for the right child does the job. Without such calls, you need your own memory for the nodes you passed but have not written yet. Which of them do you need back first: the oldest or the newest?

> [!HINT] Hint 3: almost the whole plan
> Walk left as far as you can and put every node on a stack. When there is no left child any more, take the top node from the stack and write its value. Then step to its right child, and begin again with the walk to the left. Stop when there is no current node and the stack is empty.

**Check yourself before revealing the walkthrough**

- [ ] The empty tree gives an empty list, not `null` and not an exception
- [ ] My second version contains no method that calls itself
- [ ] It works when a node has only a right child
- [ ] I can say how many nodes I have to remember at once for a tree that is one long line to the left
- [ ] I do not expect the output to be sorted

## 3. Interview script: understand the problem (≈3 min)

**Me:** I visit every node and return the values. For each node, its left side comes first, then the node, then its right side. Does "left side" mean the left child only, or everything below it?

**Interviewer:** Everything below it.

**Me:** Then I'd like to check my reading with a small tree.

```text
        1
      /   \
     2     3
      \   /
       4 5
```

**Me:** The left side of 1 has the nodes 2 and 4. Inside it, 2 has no left child, so 2 comes first and then 4. Then comes 1. On the right side, 5 is below 3 on the left, so 5 comes before 3. The answer is 2, 4, 1, 5, 3.

**Interviewer:** Correct.

**Me:** The numbers are not in ascending order. Is the tree a search tree? For a search tree, this order would give sorted values.

**Interviewer:** No. It's any binary tree. The values can be in any place, and they can repeat.

**Me:** So I must not use the values to find my way. Can the tree be empty?

**Interviewer:** Yes. Then return an empty list.

**Me:** How deep can it get?

**Interviewer:** At most 100 nodes, in any shape.

**Me:** So in the worst case it is one line with 100 levels. Recursion is safe at that size. Do you want the recursive version, or one with a loop?

**Interviewer:** Tell me the recursive one first. Then I'd like to see it without recursion.

**Me:** Good. The question behind the second one is how I get back to a node after its left side is done, since a node has no link to its parent. May I change the tree while I work?

**Interviewer:** Let's say the tree must look the same when you return.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | `root` can be `null`. Any method is fast enough, so the approaches differ in ideas and memory, not in passing the tests. A chain gives at most 100 levels. |
| −100 ≤ `Node.val` ≤ 100 | Every value fits in an `int`, and nothing is added up. Values can repeat, so a value does not identify a node. |
| Follow-up: solve it without recursion | I should be ready to write the version with my own stack. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The tree is not a search tree | The output is not sorted in general. Collecting all values and sorting them would be wrong. |
| An empty tree gives an empty list | The start of the method must accept `null`. |
| The tree must be the same after the call | Reading is free. If I change a link for a while, I must restore it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The links form a real tree: no node has two parents, and there is no cycle | "Binary tree" says so. With a cycle, none of these methods would end. |
| Nobody else uses the tree during the call | Only the last approach depends on it. |

### Edge cases I will keep in mind

- The empty tree.
- One node.
- A chain that only goes left: the last node of the chain comes first in the output.
- A chain that only goes right: every node is written as soon as it is reached.
- A right child that has a left child, as in Example 1.
- Equal values, and negative values.

## 4. Think out loud: from first idea to best solution

> "The definition calls itself: a tree is done by doing two smaller trees. So recursion is the first idea. My first version returns a list per call and joins them, which copies a lot. With one shared list the copying is gone. Then I replace the call stack with my own stack, because the task asks for it. And if somebody wants no stack at all, the tree has unused links that can hold the way back."

In the costs below, n is the number of nodes. h is the **height**: here, the number of nodes on the longest path from the root downwards. (The lesson [[a6-height-depth|Height and Depth]] counts the steps between them, which is one less.) A tree with all levels full has h ≈ log₂ n. A chain has h = n.

### Approach 1: Return a list from every call (copies the values again and again)

#### What I say out loud

> "I take the definition word by word. The answer for a tree is the answer for the left child, then my value, then the answer for the right child. An empty tree gives an empty list. That's correct, but each value gets copied from list to list on its way up."

#### Intuition

A method that calls itself on smaller parts of the input is called **recursion**. Here is what a call promises: *give me the top of any tree, and I return the inorder list of exactly that tree.*

When I write the method, I use this promise for the two children. That is allowed because their trees are smaller. The smallest tree is the empty one, and it is answered without any further call. See [[a1-recursion|Recursion]].

#### Algorithm

1. Start with an empty list. If the node is `null`, return it.
2. Get the list of the left child and append all of it.
3. Append the node's own value.
4. Get the list of the right child and append all of it.

#### Why it is correct

- **The empty tree:** the empty list is right.
- **A tree with a node:** both children have fewer nodes. Suppose the calls for them keep their promise. Then the result is "left list, own value, right list", which is the definition of inorder.
- So the promise holds for size 0, then for size 1, then for size 2, and so on for every size.

#### Dry run

The tree from the interview, `[1, 2, 3, null, 4, 5]`. The labels are the lists that travel up.

```mermaid title="What each call returns"
flowchart TD
    A["call for 1"] -->|"returns 2, 4"| B["call for 2 (left child)"]
    A -->|"returns 5, 3"| C["call for 3 (right child)"]
    B -->|"returns 4"| D["call for 4 (right child)"]
    C -->|"returns 5"| E["call for 5 (left child)"]
```

The calls for `null` are not drawn. In the order in which the calls finish:

| Call for | Left list | Own value | Right list | Returns |
|---|---|---|---|---|
| 4 | `[]` | 4 | `[]` | `[4]` |
| 2 | `[]` | 2 | `[4]` | `[2, 4]` |
| 5 | `[]` | 5 | `[]` | `[5]` |
| 3 | `[5]` | 3 | `[]` | `[5, 3]` |
| 1 | `[2, 4]` | 1 | `[5, 3]` | `[2, 4, 1, 5, 3]` |

Notice the value 4. It is added once and then copied twice: into the list of 2 and into the list of 1. All calls together copy 6 values to add 5.

#### Java code

```java title="Approach 1: return a list from every call"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> inorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        if (root == null) {
            return result;                                   // an empty tree has no values
        }
        result.addAll(inorderTraversal(root.left));          // copies the whole left list
        result.add(root.val);
        result.addAll(inorderTraversal(root.right));         // copies the whole right list
        return result;
    }
}
```

#### Time complexity

**O(n · h)**. A value is copied once for every node above it, and a node has at most h − 1 nodes above it.

- A chain of 100 nodes: 0 + 1 + 2 + … + 99 = 4,950 copies. For chains this is O(n²).
- A complete tree of 100 nodes (every level full, the last one filled from the left): 480 copies. For balanced trees it is O(n log n).

At this size both are fast. For a chain of 100,000 nodes, the first formula gives about 5 × 10^9 copies.

#### Space complexity

**O(n)**: the partial lists that exist at the same time hold each value at most twice. The open calls add O(h). The list that is returned at the end is the output and is not counted.

#### The bridge to the next approach

> "The walk itself is fine: each node is visited once. The waste is in the joining. A value goes into a small list, then into a larger one, and so on. But look at the order in which the values are first added: 2, 4, 1, 5, 3. That is already the final order! So no list has to be joined. If all calls add to the same list, each value is written once and is in its place."

### Approach 2: One shared list

#### What I say out loud

> "I create one list and pass it down. The helper returns nothing. It appends the values of its subtree to the list: left side, own value, right side. One write per node."

#### Intuition

A **subtree** is a node together with everything below it. The promise of the helper changes a little: *when the call for a node returns, the values of its subtree have been added to the end of the list, in inorder.* What was in the list before stays untouched.

Java passes a reference to the list. So all calls work on the same object, and nothing has to be handed back.

#### Algorithm

1. Create `result`.
2. `collect(node)`: if `node` is `null`, return.
3. `collect(node.left)`, then add `node.val`, then `collect(node.right)`.

#### Why it is correct

By the promise, `collect(node.left)` appends the left subtree. The next line appends the node. The last call appends the right subtree. Together they append the subtree of `node` in inorder. The calls work on smaller trees and end at `null`, so the argument is the same as in Approach 1.

#### Dry run

`[1, 2, 3, null, 4, 5]`. "Open calls" are the calls that have started and not returned yet. Calls for `null` are left out.

| Event | Open calls | result |
|---|---|---|
| enter 1 | 1 | `[]` |
| enter 2 | 1, 2 | `[]` |
| 2 has no left child: add 2 | 1, 2 | `[2]` |
| enter 4 | 1, 2, 4 | `[2]` |
| add 4 | 1, 2, 4 | `[2, 4]` |
| 4 and 2 return | 1 | `[2, 4]` |
| add 1 | 1 | `[2, 4, 1]` |
| enter 3 | 1, 3 | `[2, 4, 1]` |
| enter 5 | 1, 3, 5 | `[2, 4, 1]` |
| add 5 | 1, 3, 5 | `[2, 4, 1, 5]` |
| 5 returns, add 3 | 1, 3 | `[2, 4, 1, 5, 3]` |
| 3 and 1 return | none | `[2, 4, 1, 5, 3]` |

Notice what happens after "4 and 2 return". Nobody searches for node 1. Its call was waiting, with `node = 1` still stored in it. This waiting is what the next approach has to replace.

#### Java code

```java title="Approach 2: one shared list"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> inorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        collect(root, result);
        return result;
    }

    /** Appends the values of this subtree to result, in inorder. */
    private static void collect(TreeNode node, List<Integer> result) {
        if (node == null) {
            return;
        }
        collect(node.left, result);
        result.add(node.val);
        collect(node.right, result);
    }
}
```

#### Time complexity

**O(n)**. There is one call per node and one per missing child. A tree with n nodes has n + 1 missing children. That makes 2n + 1 calls, 201 for n = 100, each with constant work.

#### Space complexity

**O(h) auxiliary space** for the open calls. A balanced tree of 100 nodes has h = 7. A chain has h = 100. I ran a chain of 100 nodes: at the deepest point 101 calls were open, one per node and one for the `null` at the end. That is safe here. For much deeper trees the call stack can overflow, and the depth it can take depends on the JVM and its settings.

#### The bridge to the next approach

> "The time is optimal now. The task asks for a version without recursion, so what did the recursion give me? The open calls. Each one remembers one node and the place in the code where it goes on. Which open calls matter? A call in its last line, the one for the right child, has nothing left to do afterwards. So I only need to remember the nodes that wait for their left side. The newest one is needed first. That's a stack."

### Approach 3: An explicit stack (recommended)

#### What I say out loud

> "I keep a stack of nodes that wait for their left subtree. From the current node I walk left and push every node. When I can't go further left, the top of the stack is the next value. I pop it, write it, and move to its right child. There the same thing starts again. The loop ends when there's no current node and nobody is waiting."

#### Intuition

A **stack** gives back the element that was added last. That fits, because the node passed last is the deepest one, and its left side is finished first. See [[a5-stack|Stack]].

Two things describe the whole state:

- `node`: the subtree that has to be done next, or `null` if there is none;
- `waiting`: nodes I passed on the way down. Their left subtree is in progress. They and their right subtrees are not written yet.

```text
              tree           waiting (top on the right)     result

start           1            [1, 2]     walked left         []
              /   \
             2     3
              \   /          [1]        popped 2            [2]
               4 5           [1, 4]     went to 4, pushed   [2]
                             [1]        popped 4            [2, 4]
                             []         popped 1            [2, 4, 1]
```

Notice the third line. When 4 is pushed, 2 is not on the stack any more. Node 2 has been written, and nothing has to go back to it. The recursion of Approach 2 still had the call for 2 open at that moment.

#### Algorithm

1. `node = root`, the stack is empty.
2. While `node` is not `null` or the stack is not empty:
   - while `node` is not `null`: push it and go to its left child;
   - pop a node and add its value;
   - set `node` to its right child, which may be `null`.

#### Why it is correct

**Invariant** (true at the start of every round of the outer loop): the values still missing are, in this order, the subtree of `node`, and then for each waiting node from top to bottom: its own value and its right subtree.

- **At the start** `node` is the root and nobody waits. The missing values are the whole tree.
- **Walking left** does not change the order. The subtree of `node` is "left subtree, `node`, right subtree". Pushing `node` and going left describes exactly that.
- **After the walk** `node` is `null`, so its part is empty. The next missing value is the top of the stack. The code pops it and writes it. What follows is its right subtree, and `node` is set to that.
- **At the end** `node` is `null` and the stack is empty, so nothing is missing.

Each node is pushed once and popped once, so the loop ends.

**The 20-second version to say to the interviewer:**

> "The stack holds the nodes whose left side I'm working on, the deepest on top. When I can't go left any more, the left side of the top node is complete, so its value is next. After it comes its right subtree, so I continue there. Every node is pushed once and popped once. That's O(n) time, and the stack is never larger than the height."

#### Dry run

`[1, 2, 3, null, 4, 5]`. One row per round of the outer loop.

| `node` at the start | Pushed | Stack after pushing (top right) | Popped and written | result | Next `node` |
|---|---|---|---|---|---|
| 1 | 1, 2 | `[1, 2]` | 2 | `[2]` | 4 |
| 4 | 4 | `[1, 4]` | 4 | `[2, 4]` | `null` |
| `null` | none | `[1]` | 1 | `[2, 4, 1]` | 3 |
| 3 | 3, 5 | `[3, 5]` | 5 | `[2, 4, 1, 5]` | `null` |
| `null` | none | `[3]` | 3 | `[2, 4, 1, 5, 3]` | `null`: stack empty, stop |

Rounds 3 and 5 start with `node = null`. That is the step back up: nothing to push, so the pop returns the next waiting node.

#### Java code

```java title="Approach 3: explicit stack (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> inorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        Deque<TreeNode> waiting = new ArrayDeque<>();        // nodes whose left subtree is in progress
        TreeNode node = root;                                // the subtree to do next, or null
        while (node != null || !waiting.isEmpty()) {
            while (node != null) {                           // go left as far as possible
                waiting.push(node);
                node = node.left;
            }
            node = waiting.pop();                            // its left subtree is finished
            result.add(node.val);
            node = node.right;                               // then comes its right subtree
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**. There is a loop inside a loop, but count the pushes: every node is pushed once and popped once. The inner loop runs n times in total, not n times per round. The outer loop runs once per pop, so n rounds.

#### Space complexity

**O(h) auxiliary space**. The waiting nodes lie on one path from the root, so there are at most h. A left chain of 100 nodes needs all 100 places. A right chain needs only 1, because each node is popped before its right child is pushed. The stack lives on the heap, so a deep tree cannot overflow the call stack.

#### The bridge to the next approach

> "Time can't get better, since every value has to be written. The memory is the stack. What is it for? Only for the way back: after the left subtree, return to this node. Which node is written right before we go back? The last one of the left subtree, the one furthest to the right in it. And that node has no right child, so its `right` link is `null`. An unused link, exactly where I need one. I can store the way back there."

### Approach 4: Morris traversal, no stack (changes links during the run)

#### What I say out loud

> "Before I go into a left subtree, I find its rightmost node. Its right link is empty, so I let it point to my current node. When the walk reaches the end of the left subtree, it follows that link and is back. Then I remove the link and write the value. At the end the tree is as before. I'd warn that the tree is changed during the run."

#### Intuition

The temporary link is called a **thread**. The method is known as **Morris traversal**.

```mermaid title="The tree while the left side of 1 is being visited"
flowchart TD
    A["1"] --> B["2 (left child)"]
    A --> C["3 (right child)"]
    B --> D["4 (right child)"]
    C --> E["5 (left child)"]
    D -. "thread: 4.right = 1" .-> A
```

Notice that the thread starts at 4. In inorder, 4 is the last value before 1. The walk goes 2, 4, and its next step "to the right" leads to 1, as if 1 were a child.

A node with a left child is reached twice: once from above, and once through the thread. The code finds out which one it is by looking at the rightmost node again. If its right link is `null`, this is the first arrival. If it points to the current node, the left side is finished.

#### Algorithm

1. `node = root`. While `node` is not `null`:
2. If `node` has no left child: write it and go right.
3. Otherwise go to the left child, and from there right as long as possible. Stop also when the right link points to `node`. Call the node you stop at `before`.
4. If `before.right` is `null`: set it to `node`, and go left.
5. Otherwise: set `before.right` back to `null`, write `node`, and go right.

#### Why it is correct

- **The search finds the right node.** The last value of the left subtree is at its rightmost node. The search follows real right links until a link is missing or leads to `node`. Threads to other nodes do not disturb it: they start at the end of a different right path.
- **The value is written at the right time.** The thread is followed after `before` has been written, and `before` is the last node of the left subtree. So `node` comes directly after its left side.
- **Every thread is removed.** Following the thread leads to `node`, and there step 5 deletes it.
- **It ends.** Each node is reached at most twice, and the rightmost node of the whole tree has a right link that stays `null`.

#### Dry run

`[1, 2, 3, null, 4, 5]`. One row per round.

| `node` | `before` | What happens | result | Next `node` |
|---|---|---|---|---|
| 1 | 4, right is `null` | set `4.right = 1` | `[]` | 2 |
| 2 | none, no left child | write 2 | `[2]` | 4 |
| 4 | none, no left child | write 4 | `[2, 4]` | 1, through the thread |
| 1 | 4, right is 1 | set `4.right = null`, write 1 | `[2, 4, 1]` | 3 |
| 3 | 5, right is `null` | set `5.right = 3` | `[2, 4, 1]` | 5 |
| 5 | none, no left child | write 5 | `[2, 4, 1, 5]` | 3, through the thread |
| 3 | 5, right is 3 | set `5.right = null`, write 3 | `[2, 4, 1, 5, 3]` | `null`: stop |

Seven rounds for five nodes: 1 and 3 have a left child, so they were reached twice.

#### Java code

```java title="Approach 4: Morris traversal, no stack"
import java.util.ArrayList;
import java.util.List;

// The judge provides the class TreeNode (val, left, right).
class Solution {
    public List<Integer> inorderTraversal(TreeNode root) {
        List<Integer> result = new ArrayList<>();
        TreeNode node = root;
        while (node != null) {
            if (node.left == null) {
                result.add(node.val);
                node = node.right;                           // a real child, or a thread back up
                continue;
            }
            TreeNode before = node.left;                     // find the node that comes before this one
            while (before.right != null && before.right != node) {
                before = before.right;
            }
            if (before.right == null) {                      // first arrival: lay the thread
                before.right = node;
                node = node.left;
            } else {                                         // second arrival: the left side is finished
                before.right = null;                         // take the thread away again
                result.add(node.val);
                node = node.right;
            }
        }
        return result;
    }
}
```

#### Time complexity

**O(n)**, although there is a search inside the loop. The search for one node walks along one path of right links, and that path belongs to this node only. It is walked twice: before the thread is laid, and before it is removed. So all searches together follow each right link at most twice, fewer than 2n steps. The worst shape I counted for n = 100 is a root whose left child starts a long chain to the right: 196 search steps and 101 rounds.

#### Space complexity

**O(1) auxiliary space**: two references. The output list is not counted.

## 5. Comparison table

n is the number of nodes, h the number of nodes on the longest path from the root down.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List from every call | O(n log n) for a balanced tree | O(n · h), O(n²) for a chain | O(n) |
| 2. One shared list | O(n) | O(n) | O(h) call stack |
| 3. Explicit stack | O(n) | O(n) | O(h) on the heap |
| 4. Morris traversal | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List from every call | The definition as code | Copies values once per level | As a first thought |
| 2. One shared list | Shortest; hard to get wrong | Depth limited by the call stack | When recursion is allowed and the tree is not extremely deep |
| 3. Explicit stack | No recursion; can stop or pause at any value | The loop condition and the two states need care | The answer to give here |
| 4. Morris traversal | No extra memory | Changes the tree during the run; two readers would disturb each other | When memory is very tight and the tree is yours alone |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. The statement itself asks for a version without recursion, so an interviewer will want to see it. It is also the base for many later problems, because you can stop it after any value.

**Say Approach 2 first,** and write it if the interviewer agrees. It takes a minute, and it gives you correct answers to compare with.

**Is it optimal?** In time, yes: the output has n values, so every method needs at least n steps. In memory, Morris is better. But it writes into the tree, and that is a high price for saving a stack of at most 100 references.

**Where to stop:** at Approach 3. Explain the idea of Morris in three sentences if you are asked for O(1) memory. Code it only on request.

## 7. Interview script: code it and test it

### What I say while coding

> "The stack is a `Deque`, and I use `push` and `pop`. I call it `waiting`, because that's what the nodes do."

> "The outer condition has two parts. If `node` isn't `null`, there's a subtree to enter. If the stack isn't empty, somebody is waiting. I'm finished when neither is true."

> "The inner loop walks left. After it, `node` is `null` and the stack can't be empty: either I pushed something, or it wasn't empty before."

> "The last line sets `node` to the right child, without a check. `null` is fine there. It makes the next round pop."

### Testing out loud

**Normal case:** `[1, 2, 3, null, 4, 5]`, traced in section 4. Result `[2, 4, 1, 5, 3]`.

**Empty tree:** `node` is `null` and the stack is empty. The loop doesn't start. Result `[]`.

**One node:** `[1]`. Push 1, pop 1, write it. The right child is `null` and the stack is empty. Result `[1]`.

**Left chain:** `[3, 2, null, 1]`.

| `node` | Stack after pushing | Written | Next `node` |
|---|---|---|---|
| 3 | `[3, 2, 1]` | 1 | `null` |
| `null` | `[3, 2]` | 2 | `null` |
| `null` | `[3]` | 3 | `null` |

Result `[1, 2, 3]`. The stack held all three nodes.

**Right chain:** `[1, null, 2, null, 3]`. Each round pushes one node, pops it and steps to the right. The stack never holds more than one node. Result `[1, 2, 3]`.

**A right child with a left child:** Example 1, `[1, null, 2, 3]`. Push 1, pop and write 1, go to 2. Push 2 and 3. Write 3, then 2. Result `[1, 3, 2]`.

**Equal values:** `[5, 5, 5]`. Push the root and its left child, write the child, write the root, then push and write the right child. Result `[5, 5, 5]`. No line of the code compares values.

**Negative values:** `[0, -100, 100, null, -1]`. Push 0 and −100. Write −100, go to −1, write it. Then 0, then 100. Result `[-100, -1, 0, 100]`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any binary tree, may be empty, follow-up without recursion |
| Example by hand | 3 min | Five nodes, one with only a right child |
| Recursion | 5 min | Approach 2 in code, with its cost |
| From calls to a stack | 6 min | Which nodes wait, and in which order they are needed |
| Code | 7 min | The two nested loops |
| Test | 6 min | The example with the stack contents, then empty and one-sided trees |
| Challenges | 7 min | Why it is linear, what the stack holds |
| Follow-ups | 8 min | O(1) memory, iterator, k-th value |

The recursion should not take long. Keep your time for the sentence that says what is on the stack. Whoever can say it can also write the loop.

**If you get stuck:** draw the tree and put a coin on each node that you passed but did not write yet. Move your finger as the recursion would. The coins show the stack. If the two loops confuse you, write the inner part as three comments first: "go left", "write", "go right".

## 9. Interviewer challenges

### About the loop

#### There is a loop inside a loop. Why is that not quadratic?

**What they are testing:** whether you count work or count brackets.

**How to reason:** look at one node. How often can it be pushed during the whole run?

**What I say:** "The inner loop pushes one node per step. A node is pushed when I arrive at it from its parent, and that happens once. So the inner loop makes n steps over the whole run. A long walk in one round means short ones later. The outer loop pops one node per round, so it has n rounds. Together that's O(n)."

**Nuance:** this way of counting over the whole run is called amortized analysis. One single round can still cost O(h).

#### What exactly is on the stack at a given moment?

**What they are testing:** whether you have an invariant or only a remembered piece of code.

**How to reason:** compare with the recursion. Which open calls are still needed?

**What I say:** "The nodes that I passed while going left and whose left side isn't finished. They lie on the path from the root to my current place, but not every node of the path is there. When I go right from a node, it was popped before. So for a chain to the right, the stack holds only one node, while the recursion has all calls open."

**Nuance:** for a chain that turns left and right in turn, 100 nodes long, I counted at most 51 nodes on the stack and 101 open calls in the recursion.

### About trade-offs

#### Why not use the O(1) memory version in real code?

**What they are testing:** whether you see the cost of changing shared data.

**How to reason:** ask who else could look at the tree during the run, and what happens if the run stops early.

**What I say:** "It writes into the tree. While it runs, a node deep down points back up, so the structure has a cycle. If another part of the program reads the tree at that time, it can loop forever. If I stop at the third value and return, the threads stay in. The stack costs one reference per level. I'd only drop it if memory were extremely tight and I owned the tree."

**Nuance:** stopping early is possible with Morris too, but then the remaining threads must be removed first. In practice that means finishing the walk without output.

## 10. Follow-up questions the interviewer might ask

**"Return only the k-th value in inorder."**
Use Approach 3 and count the pops. Stop at the k-th one. For a search tree, that is the k-th smallest value, as in [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element In a BST]]. O(h + k) time, O(h) space.

**"Write an iterator with `hasNext()` and `next()`."**
Keep the stack as a field. The constructor walks left from the root. `next()` pops a node, walks left from its right child, and returns the value. A single call can cost O(h), but n calls cost O(n) together, so O(1) on average. O(h) space.

**"Check whether the tree is a search tree."**
Walk in inorder and compare each value with the previous one. All values must be strictly increasing if equal values are not allowed. O(n) time, O(h) space. See [[nc-validate-bst|Validate BST]].

**"Every node also has a link to its parent. Do you still need a stack?"**
No. If the current node has a right child, the next one is the leftmost node below it. Otherwise climb until you come up from a left child. Each link is walked down once and up once: O(n) time, O(1) space, and the tree is not changed.

**"Do the same for preorder and postorder."**
Preorder is easier, because a node is written before its children: [[nc-binary-tree-preorder-traversal|Binary Tree Preorder Traversal]]. Postorder is harder, because a node has to wait for both sides: [[nc-binary-tree-postorder-traversal|Binary Tree Postorder Traversal]]. Both take O(n) time and O(h) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Expecting a sorted output.** Only a search tree gives sorted values. `[1, 2, 3, null, 4, 5]` gives `[2, 4, 1, 5, 3]`.
- **Reading "left" as "the left child".** The whole left subtree comes before the node.
- **Saying O(log n) memory.** That holds for balanced trees. The bound is O(h), and for a chain h is n.
- **Calling the nested loops O(n²).** Each node is pushed once in the whole run.

### Implementation mistakes

> [!MISTAKE] The outer loop checks only one of the two conditions
> With `while (node != null)`, the tree `[1, 2, 3, null, 4, 5]` gives `[2, 4]`: the loop stops the first time a right child is missing, although 1 is still waiting. With `while (!waiting.isEmpty())` the result is `[]`, because the stack is empty at the start (both verified).

- **Moving right only if there is a right child.** `if (node.right != null) node = node.right;` leaves `node` on the popped node when there is none. The next round pushes it again. The output is 2, 4, 4, 4, … without an end (verified). Assign `node.right` in every case.
- **Throwing away the lists of the recursive calls.** A method that returns a list but calls itself without using the result gives `[1]` for the example (verified). Use a shared list or `addAll`.
- **A `static` list as the result.** A second call finds the values of the first one. For `[1, 2, 3]`, the second call returned `[2, 1, 3, 2, 1, 3]` (verified). Create the list inside the public method.
- **Morris without the second check in the search.** The loop `while (before.right != null)` follows the thread back up and runs in a circle forever (verified). It also has to stop at `before.right == node`.
- **Morris without removing the thread.** The returned list is still right, so a test that only looks at the output passes. But afterwards `4.right` is 1 and `5.right` is 3: the caller's tree has cycles (verified).

## 12. Pattern recognition

**The pattern:** depth-first traversal in which the node is handled between its two subtrees. Written with a loop, it is "go left and push, pop and use, go right".

**Signals in the problem statement:**

- "Inorder", or "sorted order" together with a binary search tree.
- The next or the previous value in a search tree, the k-th smallest value, two values in the wrong place.
- "Without recursion", or an iterator over a tree.

**Related problems in this list:**

- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element In a BST]]: this loop, stopped after k pops.
- [[nc-validate-bst|Validate BST]]: the inorder values must increase.
- [[nc-binary-tree-preorder-traversal|Binary Tree Preorder Traversal]]: the same walk, written on the way down.
- [[nc-binary-tree-postorder-traversal|Binary Tree Postorder Traversal]]: the same walk, written on the way up.
- [[nc-construct-tree-from-pre-inorder|Construct Tree from Pre/Inorder]]: the way back, from the lists to the tree.

**Takeaway:** a stack replaces recursion once you can say which nodes are still waiting, and for what. In inorder they wait for their left subtree.

## 13. 60-second revision card

**Key insight:** a node's value comes right after its left subtree. So walk left, remember the way on a stack, and write a node when it is popped.

**Invariant:** still missing are the subtree of `node`, and then each waiting node with its right subtree, from the top of the stack to the bottom.

**Complexity:** O(n) time, O(h) memory. Morris traversal: O(n) time, O(1) memory, but it changes links during the run.

**Code skeleton:**

```java title="Inorder with a stack, the body of the method" fragment="public List<Integer> inorderTraversal(TreeNode root)"
List<Integer> result = new ArrayList<>();
Deque<TreeNode> waiting = new ArrayDeque<>();
TreeNode node = root;
while (node != null || !waiting.isEmpty()) {
    while (node != null) {               // go left, everything on the way has to wait
        waiting.push(node);
        node = node.left;
    }
    node = waiting.pop();                // its left subtree is finished
    result.add(node.val);
    node = node.right;                   // may be null: then the next round pops again
}
return result;
```

**Main traps:**

- The outer loop needs both conditions.
- Always assign `node.right`, also when it is `null`.
- The output is sorted only for a search tree.

**What to say in one breath:** "Inorder is left subtree, node, right subtree. I walk left and push every node. The top of the stack is the node whose left side is finished, so I pop it, write it and continue with its right child. Each node is pushed and popped once, so it's O(n) time, and the stack holds at most h nodes."
