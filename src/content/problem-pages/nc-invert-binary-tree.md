---
problemId: nc-invert-binary-tree
title: Invert Binary Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/invert-binary-tree/
difficulty: easy
patterns: [trees, recursion, dfs]
relatedLessons: [a6-binary-trees, a6-dfs, a1-recursion, a5-stack]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get the root of a **binary tree**: every node holds a value and has up to two children, a left one and a right one. Turn the tree into its mirror image and return the root.

In the mirror image, everything that was on the left of a node is on its right, and the other way round. This holds at every node, not only at the root.

Trees are written level by level, from left to right. A missing child is written as `null`, and missing children at the very end are left out.

**Example 1**

- Input: `root = [4, 2, 7, 1, 3, 6, 9]`
- Output: `[4, 7, 2, 9, 6, 3, 1]`
- Why: 7 and 2 change sides below the 4. Below the 7, the 9 now comes before the 6. Below the 2, the 3 now comes before the 1.

**Example 2**

- Input: `root = [5, 2, 8, 1, null, 6, 9]`
- Output: `[5, 8, 2, 9, 6, null, 1]`
- Why: the 1 was the left child of 2, and 2 had no right child. In the mirror image, 1 is the right child, and the left place is empty.

```text
before                  after

      5                       5
     / \                     / \
    2   8                   8   2
   /   / \                 / \   \
  1   6   9               9   6   1
```

**What the problem statement guarantees**

- The tree has between 0 and 100 nodes. So it can be empty.
- Every value is between −100 and 100.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The solution is short, but it is easy to write a version that passes a small example and loses half of a larger tree. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw a tree of six or seven nodes in which some children are missing. Draw its mirror image next to it.
3. Say in one sentence what has to happen at a single node.
4. Write the code. Then follow it on your drawing with a pencil, line by line, and cross out each link that it overwrites.

> [!HINT] Hint 1: a small nudge
> Look at the root of your drawing. Which two things changed places? Were they two numbers, or two whole pieces of the tree?

> [!HINT] Hint 2: the kind of tool you need
> Each of these two pieces is a tree too, only smaller, and it has to be mirrored as well. Use a method that calls itself for the two children. What should it do for an empty tree?

> [!HINT] Hint 3: almost the whole plan
> The method returns the root of the mirrored tree. For an empty tree it returns `null`. Otherwise the new left child is the mirrored old right child, and the new right child is the mirrored old left child. Be careful: after the first of these two assignments, one old link is gone. Put it into a variable before that.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `[5, 8, 2, 9, 6, null, 1]` for Example 2, with the 1 on the right
- [ ] It gives `[1, null, 2]` for `[1, 2]`
- [ ] It returns `null` for an empty tree
- [ ] I can say how much extra memory it needs when every node has only one child

## 3. Interview script: understand the problem (≈2 min)

**Me:** I return the mirror image of a binary tree. Let me check that I read "invert" correctly. Left and right are exchanged at every node, all the way down?

**Interviewer:** Yes, at every node.

**Me:** What if a node has only one child? Say 2 has a left child 1 and nothing on the right.

**Interviewer:** What do you think?

**Me:** In a mirror, the 1 appears on the other side. So it becomes the right child, and the left place is empty. An empty place is exchanged like anything else.

**Interviewer:** Right.

**Me:** So the numbers stay in their nodes, and the links change. May I change the given tree, or do you want a new one?

**Interviewer:** You may change it. Return the root.

**Me:** The root stays the root then. Can the tree be empty?

**Interviewer:** Yes. It has 0 to 100 nodes.

**Me:** Then for `null` I return `null`. Let me do one by hand, with a gap in it.

> `[5, 2, 8, 1, null, 6, 9]`: the root 5 has the children 2 and 8. The 2 has only a left child, 1. The 8 has 6 and 9.

**Me:** At the 5, the piece with 8 goes to the left, and the piece with 2 goes to the right. Then the same inside each piece. Below the 8: first 9, then 6. Below the 2: nothing on the left, 1 on the right. So `[5, 8, 2, 9, 6, null, 1]`.

**Interviewer:** Good. Is it enough to exchange the two children of the root?

**Me:** No. That would move the pieces, but inside them 6 would still come before 9. Each piece has to be mirrored too.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | The empty tree is a legal input. Speed is no issue. A method that calls itself goes at most 100 levels deep. |
| Values from −100 to 100 | The values play no role. They may repeat, so I cannot recognise a node by its value. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Left and right are exchanged at every node | One exchange at the root is not enough. |
| An empty place is exchanged too | I may not skip nodes with only one child. |
| The given tree may be changed | I can move links instead of making new nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input really is a tree | No node has two parents, and no link leads back up. Otherwise a piece could be mirrored twice. |
| Nobody else uses the tree while I change it | In the middle of the work, the links are in a mixed state. |

### Edge cases I will keep in mind

- The empty tree: the answer is `null`.
- One node: nothing to exchange.
- A node with only one child: `[1, 2]` becomes `[1, null, 2]`.
- A tree that is its own mirror image: the result looks like the input.
- A chain of 100 nodes: the deepest possible tree.

## 4. Think out loud: from first idea to best solution

> "I can build a second tree while I walk through the first one. That is the safest version, because I never change what I still have to read. Then I save the new nodes and exchange the links of the old ones, where I have to watch the order of the assignments. Last, I look at very deep trees, where calls inside calls are a risk, and replace them with my own list of open work."

### Approach 1: Build a new, mirrored tree

#### What I say out loud

> "My method returns the mirror image of the tree that starts at a node, as a new tree. For an empty tree that is `null`. Otherwise I make a new node with the same value. Its left child is the mirror image of the old right side, and its right child is the mirror image of the old left side."

#### Intuition

A binary tree is either empty, or a node with two smaller trees below it. These smaller trees are called the **left subtree** and the **right subtree**. So the mirror image can be described with smaller mirror images:

```text
 mirror of        node            is          node
                 /    \                      /    \
             left      right         mirror of    mirror of
             tree      tree          right tree   left tree
```

A method that calls itself for smaller parts is called **[[a1-recursion|recursive]]**. This is how to read such a method for a tree:

- **The promise.** `invertTree(node)` returns the root of the mirror image of the tree that starts at `node`. I decide this first, before I write any code.
- **The smallest case.** The empty tree is its own mirror image. So the answer for `null` is `null`.
- **The step.** Suppose the calls for the two children keep the promise. Then I have two finished mirror images in my hands, and I only connect them to a node, on exchanged sides.

Why may I suppose that? Each call is about a smaller tree than the one before. So the chain of calls ends at empty trees, where the answer is right without any further call. From there, each finished call makes the one above it right. I don't have to follow all calls in my head. I check the smallest case and one step.

#### Algorithm

1. If the node is `null`, return `null`.
2. Mirror the right subtree. This gives the new left child.
3. Mirror the left subtree. This gives the new right child.
4. Return a new node with the old value and these two children.

#### Why it is correct

- **The empty tree:** the result `null` is right.
- **Any other tree:** if both calls return correct mirror images, the new node has them on the exchanged sides. That is what the mirror image of the whole tree is.
- **Nothing is lost:** each old node gets one new node. A missing child gives `null`, so a gap moves to the other side as well.
- **The input stays as it was,** because the code only reads it.

#### Dry run

`root = [5, 2, 8, 1, null, 6, 9]`. Java works out the arguments of `new TreeNode(…)` from left to right, so the call for the right child comes first. The picture shows the calls with a node, in the order in which they start:

```mermaid title="The calls of Approach 1: the right child is called first"
flowchart TD
    A["1st call: node 5"] --> B["2nd call: node 8"]
    A --> E["5th call: node 2"]
    B --> C["3rd call: node 9"]
    B --> D["4th call: node 6"]
    E --> F["6th call: node 1"]
```

Notice that the picture of the calls already looks like the answer: 8 before 2, and 9 before 6. (The 1 is drawn straight below the 2. In the answer it is the right child.)

A call can only finish when its own calls are finished. So the rows are in the order in which the calls return. An empty tree is written as `[]`.

| Call for node | New left side (from the old right) | New right side (from the old left) | Returns |
|---|---|---|---|
| 9 | `[]` | `[]` | `[9]` |
| 6 | `[]` | `[]` | `[6]` |
| 8 | `[9]` | `[6]` | `[8, 9, 6]` |
| 1 | `[]` | `[]` | `[1]` |
| 2 | `[]` | `[1]` | `[2, null, 1]` |
| 5 | `[8, 9, 6]` | `[2, null, 1]` | `[5, 8, 2, 9, 6, null, 1]` |

Look at the row for 2. Its old right side was empty, so its new left side is empty. The gap changed sides without any special code.

#### Java code

```java title="Approach 1: build a new, mirrored tree"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public TreeNode invertTree(TreeNode root) {
        if (root == null) {
            return null;                         // the mirror of an empty tree is empty
        }
        // The new left side is the mirror of the old right side, and the other way round.
        return new TreeNode(root.val, invertTree(root.right), invertTree(root.left));
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes. There is one call for each node and one for each missing child. A tree with n nodes has n + 1 missing children, so there are 2n + 1 calls: 13 in the dry run, and 201 for 100 nodes. Each call does a constant amount of work.

#### Space complexity

**O(n)** for the new nodes, plus **O(h)** for the waiting calls. Here h is the **height**: the number of nodes on the longest way down. Every call on the way from the root to the current node is still waiting, and each of them needs memory on the **call stack**.

- If all levels are full, h is about log₂ n: 7 for 100 nodes.
- If every node has only one child, the tree is a chain and h = n: 100.

One could count the new tree as output. But the problem does not ask for a second tree, so I count it.

#### The bridge to the next approach

> "I make 100 new nodes that hold the same values as the old ones. Only the links are different. And I may change the given tree. So I can keep the nodes and exchange their links. The danger is that I now write into the thing I'm still reading: once `root.left` has a new value, the old left subtree is out of reach, unless I kept a reference to it."

### Approach 2: Exchange the links in place (recommended)

#### What I say out loud

> "The same recursion, without new nodes. I save the old left child in a variable. Then the left link gets the mirrored right side, and the right link gets the mirrored old left side. I return the node itself."

#### Intuition

A link is an arrow to a subtree. Exchanging the two arrows of a node moves two whole subtrees at once, however large they are.

Two assignments cannot exchange two variables on their own. The first one destroys a value that the second one needs:

```text
at the root, before               after  root.left = <mirror of right>

      5                                 5
     / \                               / \
    2   8                              \ /
                                        8      2   <- no link leads to 2
                                                      only oldLeft does
```

Notice the state on the right side. Both links of 5 lead to 8 for a moment. The subtree with the 2 can only be found through the variable `oldLeft`. Without that variable, it would be lost.

The promise of the method is almost the same as before: `invertTree(node)` mirrors the tree at `node` and returns its root, which is `node` itself.

#### Algorithm

1. If the node is `null`, return `null`.
2. Save the left child in `oldLeft`.
3. Set the left link to the result for the right child.
4. Set the right link to the result for `oldLeft`.
5. Return the node.

#### Why it is correct

- **The empty tree** needs no change.
- **Any other tree:** the left and the right subtree have no node in common. So mirroring one of them does not touch the other. Both calls return correct mirror images, and steps 3 and 4 put them on the exchanged sides.
- **`oldLeft` is safe:** it is a local variable. Every call has its own `oldLeft`, so the calls below cannot overwrite it.
- **No node is lost or doubled.** After step 4, each of the two subtrees hangs on exactly one link of the node.

**The 20-second version to say to the interviewer:**

> "The method mirrors the tree at a node and returns the node. An empty tree is done. Otherwise I save the left child, set left to the mirrored right child, and right to the mirrored old left child. The two subtrees don't share nodes, so the calls can't disturb each other. Every node is visited once: O(n) time, and O(h) memory for the calls."

#### Dry run

The same tree, `[5, 2, 8, 1, null, 6, 9]`. "Waits" means that the call has to wait for another call.

| Step | Call for node | What happens | `oldLeft` of this call | Its links (left, right) now |
|---|---|---|---|---|
| 1 | 5 | saves 2, calls for 8, waits | 2 | (2, 8) |
| 2 | 8 | saves 6, calls for 9, waits | 6 | (6, 9) |
| 3 | 9 | both children are missing, returns 9 | null | (null, null) |
| 4 | 8 | left link = 9. Calls for 6, waits | 6 | (9, 9) |
| 5 | 6 | both children are missing, returns 6 | null | (null, null) |
| 6 | 8 | right link = 6, returns 8 | 6 | (9, 6) |
| 7 | 5 | left link = 8. Calls for 2, waits | 2 | (8, 8) |
| 8 | 2 | saves 1. Left link = null. Calls for 1, waits | 1 | (null, null) |
| 9 | 1 | both children are missing, returns 1 | null | (null, null) |
| 10 | 2 | right link = 1, returns 2 | 1 | (null, 1) |
| 11 | 5 | right link = 2, returns 5 | 2 | (8, 2) |

Steps 4 and 7 are the dangerous moments: both links of the node lead to the same child. In step 8, the 1 hangs on no link at all. Each time, `oldLeft` still knows the missing part, and the next assignment puts it back.

The tree at three of these moments:

```text
start            after step 6         after step 11

    5                 5                    5
   / \               / \                  / \
  2   8             2   8                8   2
 /   / \           /   / \              / \   \
1   6   9         1   9   6            9   6   1
```

Notice that after step 6 the subtree at 8 is finished, although the 5 above it has not changed yet. The work is completed from the bottom to the top.

#### Java code

```java title="Approach 2: exchange the links in place (recommended)"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public TreeNode invertTree(TreeNode root) {
        if (root == null) {
            return null;                         // nothing to swap
        }
        TreeNode oldLeft = root.left;            // save it: the next line overwrites the link
        root.left = invertTree(root.right);
        root.right = invertTree(oldLeft);
        return root;
    }
}
```

#### Time complexity

**O(n).** Again 2n + 1 calls, one per node and one per missing child, each with a constant amount of work. For 100 nodes that is 201 calls.

#### Space complexity

**O(h) auxiliary space** for the waiting calls, and no new nodes. h is the height: about log₂ n if the levels are full, and n for a chain. With 100 nodes, at most 101 calls are open at the same time (the last one is for `null`). The tests run chains of 100 nodes in three shapes: only left children, only right children, and alternating.

#### The bridge to the next approach

> "With 100 nodes I'm done. But the depth of the calls is the height of the tree, and the call stack of a thread is limited. A chain with a million nodes would break it. Do I need the calls at all? They only remember which nodes still have to be handled. I can keep that list myself, in the normal memory, where there is much more room."

### Approach 3: Exchange the links with my own stack (for very deep trees)

#### What I say out loud

> "I keep a collection of nodes whose children still have to be exchanged. At first that is the root. I take one node, exchange its two links, and add its children. When the collection is empty, every node has been handled."

#### Intuition

Exchanging the links of a node is a small, complete step. It does not matter whether the children were handled before or come later: their subtrees move as a whole. So the nodes can be handled in any order, as long as each one gets its turn once.

I use a **[[a5-stack|stack]]**, a pile where the element that was added last is taken first. A queue would work too. The result is the same.

There is no recursion here, and so no promise about finished subtrees. Instead, the open work is written down:

```text
before the loop          stack: 5
take 5, exchange         stack: 2 8        2 is on top
take 2, exchange         stack: 1 8
take 1                   stack: 8
take 8, exchange         stack: 6 9
take 6                   stack: 9
take 9                   stack: empty      done
```

Notice that the stack holds the roots of the subtrees that have not been visited yet, and nothing else.

#### Algorithm

1. If the root is `null`, return `null`.
2. Put the root on the stack.
3. While the stack is not empty: take a node, exchange its two links, and put its children on the stack, if they exist.
4. Return the root.

#### Why it is correct

The **invariant**, a statement that is true before every round of the loop: every node that has been taken has its links exchanged, and every other node is on the stack or below a node on the stack.

- At the start, all nodes are the root or below it.
- One round handles the taken node. Its children go on the stack, so everything below it is still covered.
- At the end the stack is empty. So no node is left, and every node had its links exchanged.
- Each node is added once, by its only parent. So no node is exchanged twice, which would undo the work.

#### Dry run

The same tree. The top of the stack is on the left.

| Taken | Links before | Links after | Stack after | The whole tree |
|---|---|---|---|---|
| 5 | (2, 8) | (8, 2) | 2, 8 | `[5, 8, 2, 6, 9, 1]` |
| 2 | (1, null) | (null, 1) | 1, 8 | `[5, 8, 2, 6, 9, null, 1]` |
| 1 | (null, null) | (null, null) | 8 | `[5, 8, 2, 6, 9, null, 1]` |
| 8 | (6, 9) | (9, 6) | 6, 9 | `[5, 8, 2, 9, 6, null, 1]` |
| 6 | (null, null) | (null, null) | 9 | `[5, 8, 2, 9, 6, null, 1]` |
| 9 | (null, null) | (null, null) | empty | `[5, 8, 2, 9, 6, null, 1]` |

The first row shows the difference from Approach 2. The 5 is exchanged first, while the subtrees below are still in their old state: 6 still comes before 9. The work goes from the top to the bottom.

#### Java code

```java title="Approach 3: exchange the links with my own stack"
import java.util.ArrayDeque;
import java.util.Deque;

// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public TreeNode invertTree(TreeNode root) {
        if (root == null) {
            return null;
        }
        Deque<TreeNode> todo = new ArrayDeque<>();   // nodes whose children are not swapped yet
        todo.push(root);
        while (!todo.isEmpty()) {
            TreeNode node = todo.pop();
            TreeNode oldLeft = node.left;
            node.left = node.right;
            node.right = oldLeft;
            if (node.left != null) {
                todo.push(node.left);
            }
            if (node.right != null) {
                todo.push(node.right);
            }
        }
        return root;
    }
}
```

#### Time complexity

**O(n).** Every node is put on the stack once and taken once. Both operations cost O(1). When the array inside `ArrayDeque` is full, it grows and its contents are copied. Spread over all insertions, that is still a constant amount per insertion.

#### Space complexity

**O(h) auxiliary space**, in the heap instead of the call stack. When a node is taken, it leaves one element and adds at most two. So while the code works at some depth, at most one other child per level above is waiting.

- With 100 nodes and full levels, an instrumented run never had more than 7 nodes on the stack.
- For a chain, it is never more than 1. That is better than the recursion, which needs n waiting calls.

A left chain of a million nodes is far beyond the limits of this problem, but it shows the point. With Java's default settings on my machine, Approach 2 ended in a `StackOverflowError` there. Approach 3 returned the right chain. How deep the calls may go depends on the Java version and its settings.

## 5. Comparison table

n = number of nodes, h = height (nodes on the longest way down). h is about log₂ n if the levels are full, and n for a chain. Nothing depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build a new, mirrored tree | O(n) | O(n) | O(n) new nodes + O(h) calls |
| 2. Exchange the links in place | O(n) | O(n) | O(h) calls |
| 3. Exchange the links with my own stack | O(n) | O(n) | O(h) in the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build a new, mirrored tree | The input stays intact; no order of assignments to get wrong | Doubles the memory | The old tree is still needed, or nodes cannot be changed |
| 2. Exchange the links in place | Shortest; no new nodes | Old left child must be saved; deep calls on a chain | The answer |
| 3. Exchange the links with my own stack | Works on trees of any depth | A few more lines | Trees can be very deep |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is six lines, and each line has a reason that you can say out loud.

**Is it optimal?** In time, yes. In the worst case, every node with two different subtrees needs its links changed, so a solution that works on this kind of tree has to visit essentially every node. That is Ω(n). The memory O(h) is what a normal walk through a tree needs.

**When another one is better:** Approach 1 if the caller still needs the old tree. Approach 3 if the depth is not limited. Here it is limited to 100, so the recursion is safe.

**When to stop:** when the code is traced on a tree with a missing child. There are ways to walk through a tree with O(1) extra memory, but nobody expects them here.

## 7. Interview script: code it and test it

### What I say while coding

> "First the empty tree: return `null`. This line also covers missing children, so I need no other checks."

> "Now I save the left child. The next line overwrites that link."

> "Left becomes the mirrored right child. Right becomes the mirrored `oldLeft`, not `root.left`: that one is already new."

> "And I return `root`, because the call above assigns my result to one of its links."

### Testing out loud

**Normal case:** `[5, 2, 8, 1, null, 6, 9]`. The 5 saves the 2. The call for 8 returns 8 with the children 9 and 6. That goes to the left. The call for 2 returns 2 with an empty left side and 1 on the right. Result: `[5, 8, 2, 9, 6, null, 1]`. Correct.

**Empty tree:** the first line returns `null`. Correct.

**One node:** `[1]`. `oldLeft` is `null`, both calls return `null`, and both links stay empty. Result: `[1]`. Correct.

**Only one child:** `[1, 2]`. `oldLeft` is 2. The left link becomes the result for the missing right child: `null`. The right link becomes 2. Result: `[1, null, 2]`. Correct.

**Its own mirror image:** `[1, 2, 2, 3, null, null, 3]`. The two nodes with value 2 change places. The left one had a left child 3, now it has a right child 3, and it stands on the right. Result: the same list as the input. The node objects moved, although it cannot be seen from the values. Correct.

**Chain of 100 nodes:** every node has only a left child. Each call gives `null` to the left link and the rest of the chain to the right link. The result is a chain with only right children, with the values in the same order from the top. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Every level, gaps move too, may I change the tree |
| Draw an example | 2 min | Six nodes, one missing child |
| Say the idea | 2 min | The promise of the method, the empty tree, the step |
| Code | 3 min | Approach 2 |
| Trace | 4 min | The example, then `[1, 2]` |
| Deep trees | 5 min | Name the depth problem, write Approach 3 if asked |
| Follow-ups | the rest, about 25 min | Usually a second, harder tree question |

**Where the time should go:** into the trace. The code is short enough to write from memory, and interviewers know that. Following `oldLeft` with your finger shows that you know why it is there.

**If you get stuck:**

1. Draw a root with two boxes below it, labelled "left tree" and "right tree". Which picture do you want in the end?
2. Write the version that builds a new tree. There is no order to get wrong.
3. Then replace `new TreeNode` by assignments, and ask which old link you still need.

## 9. Interviewer challenges

### About correctness

#### Why do you need the variable `oldLeft`?

**What they are testing:** whether you see that the two assignments depend on each other.

**How to reason:** write the two lines without the variable and run them on three nodes.

**What I say:** "Without it, the second line reads `root.left` after the first line has changed it. For `[2, 1, 3]`, left becomes 3, and then right becomes the mirror image of the new left, which is 3 again. The result is `[2, 3, 3]`, and the 1 is gone. Worse, both links lead to the same object, so the result is not a tree any more."

**Nuance:** you can also save both results first, `mirroredRight` and `mirroredLeft`, and then assign. What matters is that everything is read before the first write.

#### Could you exchange the values and leave the links alone?

**What they are testing:** whether you think about the shape of the tree, not only about its numbers.

**How to reason:** look for a tree where the shape has to change.

**What I say:** "Not in general. `[1, 2]` has to become `[1, null, 2]`. That is a different shape, and changing values can't produce it. Even in a full tree, exchanging the values of two children is not enough, because their subtrees have to move with them. For `[4, 2, 7, 1, 3, 6, 9]` I'd get `[4, 7, 2, 3, 1, 9, 6]`: the bottom level still hangs below the wrong parents."

**Nuance:** `[2, 1, 3]` comes out right with exchanged values. A test with three nodes cannot find this bug.

#### Can you exchange the links between the two calls?

**What they are testing:** whether you keep track of what `left` means at each line.

**How to reason:** after the exchange, the subtree that was on the left is on the right.

**What I say:** "Only with care. If I call for the left child, exchange, and then call for the right child, the second call gets the same subtree again and turns it back. The other subtree is never visited. For the example with seven nodes that gives `[4, 7, 2, 6, 9, 1, 3]`. After the exchange I'd have to call for the left child a second time, since the old right subtree is there now."

**Nuance:** exchanging before both calls, or after both calls, is fine. Then each subtree gets exactly one call.

### About memory

#### Is the extra memory O(1), since you make no new nodes?

**What they are testing:** whether you count the call stack.

**How to reason:** how many calls are waiting at the deepest point?

**What I say:** "No, it's O(h). Each waiting call keeps its node, its `oldLeft` and the place where it has to continue. In a chain that is one waiting call per node, so 100 here."

**Nuance:** in Approach 3 a chain needs only one element on the stack. There, a node is finished before its child is handled, so nothing has to wait.

## 10. Follow-up questions the interviewer might ask

**"Is a tree its own mirror image?"**
Compare the left and the right subtree with two references that move in opposite directions: the left child of one with the right child of the other. No need to invert anything. O(n) time and O(h) memory. The comparison itself is [[nc-same-tree|Same Tree]] with exchanged sides.

**"The tree may not be changed, and it is shared by several threads."**
Then use Approach 1. The old tree is only read. O(n) time, O(n) memory for the new tree.

**"Every node can have any number of children, kept in a list."**
Reverse the list of children at every node, and do the same for each child. O(n) time in total, since every child is in one list. O(h) memory for the calls.

**"The tree is huge, and you often have to switch between the tree and its mirror image."**
Don't change the tree at all. Keep one flag, `mirrored`, and let the methods that read the tree exchange "left" and "right" when the flag is set. Switching costs O(1) time and memory.

**"Invert only the nodes on every second level."**
Pass the depth along with each call. Exchange the links only if the depth is even, but always continue with both children. O(n) time, O(h) memory.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reversing the values of each level.** Collect the values of a level, write them back in reverse order. That works for full levels, so Example 1 passes. For `[5, 2, 8, 1, null, 6, 9]` it gives `[5, 8, 2, 9, null, 6, 1]`: the values are in the right order, but the gap did not move.
- **Exchanging only at the root.** `[4, 2, 7, 1, 3, 6, 9]` becomes `[4, 7, 2, 6, 9, 1, 3]`.
- **Following every call in the head.** After three levels, everyone gets lost. Check the empty tree and one step instead.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Overwriting the left link before it was saved
> `root.left = invertTree(root.right); root.right = invertTree(root.left);` gives `[4, 7, 7, 9, 9, 9, 9]` for Example 1. Half of the tree is lost, and the other half is linked twice.

> [!MISTAKE] Skipping nodes with a missing child
> `if (root.left == null || root.right == null) return root;` looks like a sensible shortcut. `[1, 2]` then stays `[1, 2]`.

- **Exchanging values instead of links:** `[1, 2]` stays `[1, 2]`, and Example 1 gives `[4, 7, 2, 3, 1, 9, 6]`.
- **Building a new tree with the sides not exchanged,** `new TreeNode(val, invertTree(left), invertTree(right))`: this returns an exact copy.
- **Pushing missing children on an `ArrayDeque`:** it does not accept `null` and throws a `NullPointerException`. Check before you push.

## 12. Pattern recognition

**The pattern:** a change that is the same at every node. Do a small constant step at the node, and let the same method handle the two subtrees.

**Signals in the problem statement:**

- "At every node", or a rule for a tree that also holds for each of its parts.
- The result is a tree with the same nodes and other links.
- The empty tree is a legal input. That is often your smallest case.

**Related problems in this list:**

- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the same two calls, but they return a number that has to be combined.
- [[nc-same-tree|Same Tree]]: the same walk through two trees at once.
- [[nc-delete-leaves-with-given-value|Delete Leaves With a Given Value]]: also assigns the results of the calls to the links. There the order "children first" matters.
- [[nc-reverse-linked-list|Reverse Linked List]]: the same danger of overwriting a link that is still needed.

The lesson [[a6-dfs|Depth-First Search]] shows this walk in general.

**Takeaway:** when you change links, first save what the next line will overwrite. When you change a tree, move subtrees, not values.

## 13. 60-second revision card

**Key insight:** the mirror image of a tree is its root with the two mirrored subtrees on exchanged sides.

**Invariant:** `invertTree(node)` returns the root of the finished mirror image of everything at and below `node`.

**Complexity:** O(n) time. O(h) memory for the calls: about log₂ n if the levels are full, n for a chain.

**Code skeleton:**

```java title="Invert in place" fragment="public TreeNode invertTree(TreeNode root)"
if (root == null) return null;
TreeNode oldLeft = root.left;
root.left = invertTree(root.right);
root.right = invertTree(oldLeft);
return root;
```

**Main traps:**

- Save the left child before you assign to `root.left`.
- A node with one child has to be exchanged too.
- Move links, not values.
- Exchange before both calls or after both calls, not between them.

**What to say in one breath:** "The method mirrors the tree at a node and returns the node. For `null` it returns `null`. Otherwise I save the left child, set left to the mirrored right child and right to the mirrored old left child. Every node is visited once, so O(n) time, and the calls are as deep as the tree is high. For very deep trees I use my own stack."
