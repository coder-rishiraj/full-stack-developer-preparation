---
problemId: nc-count-good-nodes-in-tree
title: Count Good Nodes In Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/count-good-nodes-in-binary-tree/
difficulty: medium
patterns: [trees, dfs, recursion, stack]
relatedLessons: [a6-dfs, a6-binary-trees, a1-recursion, a5-stack]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree with a number in each node. Look at the path from the root down to a node X. X is called **good** if no node on this path has a greater value than X. Return the number of good nodes.

The root is always good, since its path contains only itself.

A tree is written as a list, row by row, with `null` for a missing child. A missing child has no children of its own in the list.

**Example 1**

- Input: `root = [3, 1, 4, 3, null, 1, 5]`
- Output: `4`
- Why: the good nodes are the root 3, the 4, the 5, and the lower 3 on the left. Its path is 3, 1, 3, and nothing on it is greater than 3. Both 1s have a 3 above them.

**Example 2**

- Input: `root = [3, 3, null, 4, 2]`
- Output: `3`
- Why: the 2 has a 3 above it, so it is not good. The other three nodes are.

**Example 3**

- Input: `root = [1]`
- Output: `1`

**What the problem statement guarantees**

- The tree has between 1 and 10^5 nodes.
- Every value lies between −10^4 and 10^4.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The definition talks about a whole path for each node. Think about how much of that path you really need. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Mark the good nodes in Example 1 by hand, and write the path next to each node.
3. Say a method that follows the definition, and find a tree for which it is slow.
4. Improve it, and test it with a tree that has only negative values.
5. Ask yourself what your code does with 10^5 nodes that form one long chain.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two nodes with the same parent have almost the same path. And to judge a node, you don't need to know every value above it. One number about the path is enough. Which one?

> [!HINT] Hint 2: the kind of tool you need
> Walk down from the root and carry the largest value of the path with you. Each node hands its own version of that number to its children.

> [!HINT] Hint 3: almost the whole plan
> Keep a stack of nodes that still have to be visited. Next to each node, store the largest value above it. Take one out: if its value is at least that large, count it, and use its value as the new largest. Then put both children on the stack together with this number.

**Check yourself before revealing the walkthrough**

- [ ] My code gives 4, 3 and 1 for the examples
- [ ] A tree with the single value −1 gives 1
- [ ] A node that equals the largest value above it is counted
- [ ] What happens in the left subtree does not change the result in the right one
- [ ] I tried a chain of 10^5 nodes, or I can say what might go wrong

## 3. Interview script: understand the problem (≈3 min)

**Me:** For each node I look at the values from the root down to it. If none of them is greater than the node's own value, the node counts. Are equal values allowed?

**Interviewer:** Yes. Only a greater value spoils it.

**Me:** So it's a "not greater than", and a repeated maximum is good. Is it enough to compare a node with its parent?

**Interviewer:** Try an example.

**Me:** 5, below it 1, below that 3. The 3 is greater than its parent, but the 5 is further up. So the 3 isn't good, and the parent alone doesn't tell me. Let me draw a larger one.

```text
              5  good
            /   \
     good 8       3  not good, 5 is above
         /       / \
        6       5   1
       /      good  not good, 5 is above
      9  good

6 is not good: 8 is above it
```

**Me:** I count 5, 8, 9 and the lower 5. That's 4. The 9 is good although its parent isn't. So I can't stop at a node that isn't good.

**Interviewer:** Right. And look at the lower 5.

**Me:** Its path is 5, 3, 5. Equal to the root, so it's good. The 8 and the 9 are in the other branch. They are not on its path, so they don't matter.

**Interviewer:** Good. What about the size?

**Me:** That's my next question. How large can the tree be, and is it balanced?

**Interviewer:** Up to 10^5 nodes. I don't promise any shape.

**Me:** So it could be one long chain with 10^5 levels. That's bad for a method that walks up the path of each node. And it matters if I use recursion. Can values be negative?

**Interviewer:** Down to −10^4.

**Me:** Then 0 is not a safe start for a maximum. I'll start with the value of the root.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 10^5 nodes | The root exists, so I can read its value without a check. A method with n²/2 steps needs about 5 × 10^9 of them for a chain, which is too slow. |
| No statement about the shape | A path can have 10^5 nodes. Recursion could need as many nested calls. |
| −10^4 ≤ `Node.val` ≤ 10^4 | Values can be negative, so a starting maximum of 0 is wrong. An `int` holds them all with room to spare. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| An equal value does not spoil a node | The test is `node.val >= max`, not `>`. |
| All values on the path count, not only the parent | I need information about the whole path. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The tree should not be changed | Writing the maximum into the nodes would save memory, but the caller would get a different tree back. |
| The count fits into an `int` | It is at most 10^5. |

### Edge cases I will keep in mind

- One node: the answer is 1.
- Only negative values.
- Equal values everywhere: every node is good.
- Values that fall on every path: only the root is good.
- A node that is greater than its parent, but not good.
- A chain of 10^5 nodes.

## 4. Think out loud: from first idea to best solution

> "The definition gives me a first method: keep the path, and compare each node with everything on it. That's slow for long paths. But only the largest value of the path matters, and I can hand it down from parent to child. Then each node costs one comparison. The last question is the depth: with 10^5 nodes in a chain, plain recursion may run out of stack. So I replace the call stack with one of my own."

### Approach 1: Compare each node with its whole path (too slow)

#### What I say out loud

> "I walk down with recursion and keep a list of the values from the root to the current node. At each node I go through the list and look for a greater value. If there's none, I count the node. When I leave a node, I take its value off the list, so that the list fits the next branch."

#### Intuition

This is the definition as code. The only question is how to have the path at hand. A node knows its children, but not its parent. So you cannot walk up. Instead you bring the path along on the way down.

The list must always match the current node. When the walk goes from the left branch to the right one, the values of the left branch must be gone. So each call removes what it added. This undo step is known as **backtracking**.

```text
at the 9 (left branch)       path  5  8  6  9
back at the root             path  5              9, 6, 8 removed
at the 3 (right branch)      path  5  3
at the lower 5               path  5  3  5
```

Notice the second line. Without the removals, the 8 and the 9 would still be in the list, and the lower 5 would not be counted.

#### Algorithm

1. `countWithPath(node, path)`: if the node is `null`, return 0.
2. Append the node's value to `path`.
3. Go through `path`. If a value is greater than the node's value, the node is not good, and the search ends.
4. Add the results for the left and the right child.
5. Remove the last value from `path`, and return the sum.

What the call promises: *it returns the number of good nodes in this subtree, and it leaves `path` as it found it.* The second half is why the call for the right child may rely on the list after the call for the left child has returned.

#### Why it is correct

At step 3, `path` holds exactly the values from the root to the node. Each call appends its value before the children are visited, and removes it afterwards. So the comparison is the definition, word for word. Each node is visited once, so each one is counted at most once.

#### Dry run

The tree from the interview: `[5, 8, 3, 6, null, 5, 1, 9]`.

| Step | Node | path at the comparison | Greater value found | Good | Count so far |
|---|---|---|---|---|---|
| 1 | 5 | 5 | none | yes | 1 |
| 2 | 8 | 5, 8 | none | yes | 2 |
| 3 | 6 | 5, 8, 6 | 8 | no | 2 |
| 4 | 9 | 5, 8, 6, 9 | none | yes | 3 |
| | go back | 5 | 9, 6 and 8 are removed | | 3 |
| 5 | 3 | 5, 3 | 5 | no | 3 |
| 6 | 5 | 5, 3, 5 | none | yes | 4 |
| | go back | 5, 3 | the lower 5 is removed | | 4 |
| 7 | 1 | 5, 3, 1 | 5 | no | 4 |

The answer is 4. For 7 nodes, the code made 14 comparisons.

#### Java code

```java title="Approach 1: compare each node with its whole path (only for small trees)"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public int goodNodes(TreeNode root) {
        return countWithPath(root, new ArrayList<>());
    }

    /** Counts the good nodes of this subtree. path holds the values above node. */
    private static int countWithPath(TreeNode node, List<Integer> path) {
        if (node == null) {
            return 0;
        }
        path.add(node.val);
        int good = 1;
        for (int value : path) {
            if (value > node.val) {
                good = 0;
                break;
            }
        }
        good += countWithPath(node.left, path);
        good += countWithPath(node.right, path);
        path.remove(path.size() - 1);                   // undo: the next branch has another path
        return good;
    }
}
```

#### Time complexity

**O(n · h)** in the worst case, where n is the number of nodes and h is the height, counted as the number of levels. Each node is compared with at most h values.

- **A bushy tree is harmless.** For 10^5 equal values filled level by level, I counted 1,568,946 comparisons. The tree has only 17 levels.
- **A chain is the bad case.** With n equal values, node number k is compared with k values. The sum is n · (n + 1) / 2. For n = 10^5 that is 5,000,050,000 comparisons, far too many by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(h) auxiliary space**: the list and the call stack both follow the current path. In a chain, h = n.

#### The bridge to the next approach

> "Each node reads the whole list again. But what do I want to know from it? Only whether some value is greater than mine. If any value is greater, then the largest one is. So the largest value of the path answers the question alone. And I don't have to search for it: my path is my parent's path plus myself. So the new largest value is the larger one of the parent's number and my own value. I can hand that down as a parameter."

### Approach 2: Carry the maximum down with recursion (overflows on very deep trees)

#### What I say out loud

> "Each call gets a node and the largest value above it. If the node's value is at least that large, it's good. Then I compute the new maximum and hand it to both children. The result is my own 0 or 1, plus the results of the two children. For the root I start with its own value."

#### Intuition

Two kinds of information flow through the tree. The maximum goes **down**, as a parameter. The count comes **up**, as the return value. The lesson on [[a6-dfs|depth-first search]] describes both directions.

What does the call promise? *`countWithMax(node, max)` returns the number of good nodes in this subtree, if `max` is the largest value above it.* The parent can trust the calls for its children, because it gives them the right maximum and their subtrees are smaller. An empty subtree has 0 good nodes, and there the recursion ends.

There is nothing to undo any more. `max` is a parameter, so each call has its own copy. What the left branch does to its maximum never reaches the right branch.

```mermaid title="The maximum that each node receives from above"
flowchart TD
    A["5 (start with 5): good"] -->|"max 5"| B["8: good"]
    A -->|"max 5"| C["3: not good"]
    B -->|"max 8"| D["6: not good"]
    D -->|"max 8"| E["9: good"]
    C -->|"max 5"| F["5: good"]
    C -->|"max 5"| G["1: not good"]
```

Compare the two edges that leave the root. Both carry a 5. The 8 on the left raises the maximum only for the nodes below it. (In the picture, 6 and 9 are drawn straight below their parents. Both are left children.)

#### Algorithm

1. `countWithMax(node, max)`: if the node is `null`, return 0.
2. The node is good if `node.val >= max`.
3. The new maximum is the larger one of `max` and `node.val`.
4. Return 1 or 0 for the node, plus the results of both children with the new maximum.
5. Start with the root and the root's own value.

#### Why it is correct

**Invariant:** when a call starts, `max` is the largest value on the path above the node. For the root there is nothing above, and its own value stands in. That makes `node.val >= max` true, as it should be.

- If `node.val >= max`, no value above is greater, so the node is good.
- If `node.val < max`, the node that holds `max` is on the path and is greater. So the node is not good.
- The new maximum covers the path including the node, and that is the path above its children.

#### Dry run

The same tree. The calls for missing children return 0 and are left out.

| Step | Node | max from above | Good? | max for the children | Returns |
|---|---|---|---|---|---|
| 1 | 5 | 5 | 5 ≥ 5: yes | 5 | 1 + 2 + 1 = 4 (last of all) |
| 2 | 8 | 5 | 8 ≥ 5: yes | 8 | 1 + 1 + 0 = 2 |
| 3 | 6 | 8 | no | 8 | 0 + 1 + 0 = 1 |
| 4 | 9 | 8 | 9 ≥ 8: yes | 9 | 1 + 0 + 0 = 1 |
| 5 | 3 | 5 | no | 5 | 0 + 1 + 0 = 1 |
| 6 | 5 | 5 | 5 ≥ 5: yes | 5 | 1 + 0 + 0 = 1 |
| 7 | 1 | 5 | no | 5 | 0 + 0 + 0 = 0 |

Look at step 5. The maximum is 5 again, although 9 was the last maximum in the left branch. The recursion went back to the root's call, and that call still has its own 5.

#### Java code

```java title="Approach 2: carry the maximum down with recursion"
// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public int goodNodes(TreeNode root) {
        return countWithMax(root, root.val);
    }

    /** Counts the good nodes of this subtree. max is the largest value above node. */
    private static int countWithMax(TreeNode node, int max) {
        if (node == null) {
            return 0;
        }
        int good = node.val >= max ? 1 : 0;
        int newMax = Math.max(max, node.val);
        return good + countWithMax(node.left, newMax) + countWithMax(node.right, newMax);
    }
}
```

#### Time complexity

**O(n)**. There is one call for each node and one for each missing child, 2n + 1 in total. For 10^5 nodes that is 200,001 calls with a constant amount of work each.

#### Space complexity

**O(h) auxiliary space** for the call stack. For a tree filled level by level, that is 17 levels. For a chain it is all n nodes, and that is a real problem here.

I ran this code on chains, on the main thread of JDK 17 on a Mac with its default stack size (2 MB there). Chains to the left, to the right and in a zigzag gave the same picture:

| Nodes in the chain | Result |
|---|---|
| 10,000 | correct |
| 20,000 | `StackOverflowError` |
| 100,000 | `StackOverflowError` |

The exact limit depends on the JVM, its settings and the machine. So do not learn these numbers. Learn that 10^5 nested calls are allowed by the constraints and not guaranteed by Java.

#### The bridge to the next approach

> "The time is optimal. What can fail is the depth, because each waiting call takes space on the thread's stack. What does a waiting call have to remember? Its right child, which still has to be visited, and the maximum for it. That's a node and a number. I can keep those two on a stack of my own. It lies on the heap, which has much more room."

### Approach 3: Carry the maximum on an explicit stack (recommended)

#### What I say out loud

> "The same idea without recursion. I have a stack of nodes that still wait, and a second stack with the maximum above each of them. I take out a node and its maximum. If the node is good, I count it, and its value becomes the maximum. Then I put its children on the stack with this maximum. When the stack is empty, all nodes have been visited."

#### Intuition

The call stack was only a store for work that waits. An entry is a pair: *visit this node, and the largest value above it is this one.* Each pair is complete. It does not depend on when it is processed, or on what happened in between.

```text
              top                                  what waits
start         (5, max 5)
after 5       (8, max 5)   (3, max 5)              both children of 5
after 8       (6, max 8)   (3, max 5)              3 still has its own max 5
after 6       (9, max 8)   (3, max 5)
after 9       (3, max 5)
after 3       (5, max 5)   (1, max 5)
```

Follow the pair (3, max 5). It waits while the left branch is processed, and the maximum there rises to 8 and 9. The pair does not change. That is the same protection that the parameter gave in Approach 2.

#### Algorithm

1. Push the root onto `nodes` and its value onto `maxima`.
2. While `nodes` is not empty, pop a node and pop its maximum.
3. If `node.val >= max`, count the node and set `max = node.val`.
4. Push the right child, then the left child, if they exist. Push `max` with each of them.
5. Return the count.

In step 3, no `Math.max` is needed. If the node is good, its value is the new maximum. If it is not good, the old maximum stays.

#### Why it is correct

**Invariant:** each waiting pair consists of a node and the largest value above that node. For the root, its own value stands in, as before.

- **The pairs stay right:** after step 3, `max` is the largest value on the path including the node. That is the largest value above each child, and it is what step 4 pushes.
- **Each node is judged correctly:** by the same argument as in Approach 2, `node.val >= max` holds exactly for good nodes.
- **Each node is judged once:** a node is pushed only by its parent, and each pushed node is popped later. So no node is missed, and none is counted twice.

**The 20-second version to say to the interviewer:**

> "A node is good exactly if it's at least as large as the largest value above it. So I store each waiting node together with that value. When I take a node out, I compare once. If it's good, I count it and its value becomes the maximum for its children. The pairs are independent, so branches can't disturb each other. Each node is pushed and popped once: O(n) time. The stack is on the heap, so a chain of 10^5 nodes is no problem."

#### Dry run

The same tree. The stack is written with the top on the left, as node/maximum.

| Step | Popped | max | Good? | max for the children | Count | Stack afterwards |
|---|---|---|---|---|---|---|
| 1 | 5 | 5 | yes | 5 | 1 | 8/5, 3/5 |
| 2 | 8 | 5 | yes | 8 | 2 | 6/8, 3/5 |
| 3 | 6 | 8 | no | 8 | 2 | 9/8, 3/5 |
| 4 | 9 | 8 | yes | 9 | 3 | 3/5 |
| 5 | 3 | 5 | no | 5 | 3 | 5/5, 1/5 |
| 6 | 5 | 5 | yes | 5 | 4 | 1/5 |
| 7 | 1 | 5 | no | 5 | 4 | empty: stop |

The nodes come in the same order as in Approach 2, because the right child is pushed first and the left one is on top. For the count, the order does not matter.

#### Java code

```java title="Approach 3: carry the maximum on an explicit stack (recommended)"
import java.util.ArrayDeque;
import java.util.Deque;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public int goodNodes(TreeNode root) {
        Deque<TreeNode> nodes = new ArrayDeque<>();     // nodes that still have to be visited
        Deque<Integer> maxima = new ArrayDeque<>();     // for each of them, the largest value above it
        nodes.push(root);
        maxima.push(root.val);
        int good = 0;
        while (!nodes.isEmpty()) {
            TreeNode node = nodes.pop();
            int max = maxima.pop();
            if (node.val >= max) {
                good++;
                max = node.val;                         // the new maximum for the children
            }
            if (node.right != null) {
                nodes.push(node.right);
                maxima.push(max);
            }
            if (node.left != null) {
                nodes.push(node.left);                  // on top, so it comes next
                maxima.push(max);
            }
        }
        return good;
    }
}
```

#### Time complexity

**O(n)**. Each node is pushed once and popped once, and so is its maximum. That is 4n stack operations, 400,000 for 10^5 nodes. Each one is O(1) on average, since `ArrayDeque` now and then moves its content to a larger array.

#### Space complexity

**O(h) auxiliary space**, on the heap. At most one node waits for each level above the current one, plus the children pushed last. That makes at most h entries. I measured the largest stack for three shapes:

| Shape | Nodes | Levels | Largest stack |
|---|---|---|---|
| Chain | 100,000 | 100,000 | 1 |
| Tree filled level by level | 100,000 | 17 | 17 |
| Long chain of left children, each with a right leaf next to it | 99,999 | 50,000 | 50,000 |

The chain is a surprise at first. A popped node is really gone, and its only child takes its place. The recursion keeps a waiting call for every node of the chain, even if there is nothing left to do in it. The third shape is the expensive one: every right leaf waits until the whole left chain is finished.

The tests run this code on chains of 10^5 nodes in a thread that asks for only 256 KB of stack. It passes, since the depth of the tree no longer matters for the call stack.

## 5. Comparison table

n = number of nodes, h = number of levels, between about log₂ n and n. Nothing depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare with the whole path | O(n · h) | O(n · h), up to O(n²) for a chain | O(h): list and call stack |
| 2. Carry the maximum, recursion | O(n) | O(n) | O(h) on the call stack |
| 3. Carry the maximum, explicit stack | O(n) | O(n) | O(h) on the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare with the whole path | Is the definition; easy to believe | Quadratic for long paths; needs the undo step | As the first idea, or as a check for tests |
| 2. Carry the maximum, recursion | Shortest code; nothing to undo | Failed on a chain of 20,000 nodes in my run | If the trees are known to be of moderate height |
| 3. Carry the maximum, explicit stack | Same idea and time; works for every legal shape | A few more lines; two stacks must stay in step | The answer for these constraints |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The constraints allow a chain of 10^5 nodes, and in my run the recursion did not survive that. Explain the idea with Approach 2, because it is easier to follow, and then say why you write the loop.

**Ask before you decide.** Many interviewers want to see the recursion, and it is the better code if the height is known to be moderate. A good sentence is: "I can write this in five lines with recursion. For a chain of 10^5 nodes that might overflow the stack. Do you want the short version, or one that is safe for every shape?" Either answer is fine then, and you have shown that you know the difference.

**Is it optimal?** In time, yes. In the worst case, every correct algorithm must look at every node, because the value of a leaf alone decides whether that leaf counts. So Ω(n) is a lower bound for the worst case.

**When to stop:** after the loop is traced on a tree with two branches and on negative values. Merging the two stacks into one with a small helper class is a matter of taste. Mention it and move on.

## 7. Interview script: code it and test it

### What I say while coding

> "Two stacks: the nodes that wait, and the largest value above each of them. They always have the same size."

> "I start with the root and its own value. With 0 as the start, a negative root would not be counted."

> "In the loop I pop from both stacks. That's the pair that belongs together."

> "`>=`, because an equal value above doesn't spoil the node. If it's good, I count it, and its value is the new maximum."

> "Then the children. Each push of a node comes with a push of `max`. I write the two lines together, so I don't forget one."

> "I go on below a node that isn't good. There can be good ones further down."

### Testing out loud

**Normal case:** `[5, 8, 3, 6, null, 5, 1, 9]`. The nodes come in the order 5, 8, 6, 9, 3, 5, 1. Counted are 5, 8, 9 and the lower 5. When 3 is popped, its maximum is 5 and not 9. The answer is 4. Correct.

**One node:** `[1]`. The pair (1, max 1) is popped, 1 ≥ 1, the count is 1. No children, so the loop ends. Correct.

**Only negative values:** `[-3, -5, -2, null, null, -2, -4]`. The root counts with maximum −3. −5 does not count. −2 counts and becomes the maximum for its children. The left child −2 is equal and counts. −4 does not. The answer is 3. Correct.

**Equal values:** `[2, 2, 2, 2]`. The maximum is 2 all the time, and 2 ≥ 2 holds for each node. The answer is 4. Correct.

**Falling values:** `[3, 2, null, 1]`. The maximum stays 3. Neither 2 nor 1 reaches it. The answer is 1. Correct.

**Greater than its parent, but not good:** `[5, 1, null, 3]`. The 1 is popped with maximum 5 and passes 5 on. The 3 is compared with 5, not with 1. The answer is 1. Correct.

**A chain of 10^5 nodes:** I don't trace that by hand. Each step pops one pair and pushes at most one, so the stack holds one entry the whole time. No call is nested. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Equal values, negative values, the shape of the tree |
| Example by hand | 3 min | Two branches, and a node that is greater than its parent but not good |
| First version in words | 3 min | Path list, O(n · h), with the chain as the bad case |
| Improve | 4 min | Only the maximum matters; hand it down |
| Agree on the form | 1–2 min | Recursion or a loop, with the depth as the reason |
| Code | 6 min | About 20 lines with two stacks |
| Trace | 5 min | Two branches, negative values, one node |
| Challenges and follow-ups | the rest, about 18 min | Global maximum, order of the visits, depth |

**Where the time should go:** the step from "the whole path" to "one number". Say why the largest value is enough. The code afterwards is a standard walk over a tree.

**If you get stuck:**

1. Write the version with the path list. It is correct, and it makes the repeated work visible.
2. If you don't know how the information gets to a node, draw one edge and write on it what the parent should tell the child.
3. If the loop with two stacks confuses you, write the recursion first. Its parameters are exactly what goes onto the stacks.
4. If a branch seems to influence another one, check whether your maximum is a field or a parameter.

## 9. Interviewer challenges

### About correctness

#### Could you keep the maximum in one variable for the whole walk?

**What they are testing:** whether you know that a path is not the same as "everything visited so far".

**How to reason:** put a large value into the left branch and see what it does to the right one.

**What I say:** "No. In my example the left branch contains 8 and 9. With one shared variable, the maximum is 9 when I reach the right branch, and the lower 5 is not counted. I get 3 instead of 4. The maximum belongs to a path, so each waiting node needs its own. A shared variable would work only if I put the old value back whenever I leave a node."

**Nuance:** all three official examples give the right answer even with the shared variable. So this mistake survives them. Test with a large value on the left and a good node on the right.

#### Why do you start with the value of the root, and not with 0 or `Integer.MIN_VALUE`?

**What they are testing:** care with starting values.

**How to reason:** the root must always be counted. Check that for the smallest legal value.

**What I say:** "0 is wrong, since values can be negative. A tree with the single node −1 would give 0 instead of 1. `Integer.MIN_VALUE` is right, because no value is smaller. The root's own value is right too, and it needs no thought about limits: the root is always at least as large as itself."

**Nuance:** if the test were "strictly greater than everything above", the root's own value would be the wrong start, because the root would fail against itself. Then you would need a start below all values.

#### Does the order of the visits matter?

**What they are testing:** whether you know what your invariant depends on.

**How to reason:** look at one waiting pair. What could change it?

**What I say:** "No. Each pair already holds everything that's needed to judge its node. I could push the left child first, or use queues instead of stacks and go level by level. The count is the same. Only the memory differs: a queue can hold a whole level, which is about half of the nodes in a full tree. The stack holds at most one entry per level there."

**Nuance:** it is different for the path list of Approach 1. The list belongs to one current position, so there the walk must be depth-first.

### About robustness

#### Isn't the call stack memory like any other? Why does the loop survive when the recursion doesn't?

**What they are testing:** whether you can explain the difference instead of repeating "recursion is bad".

**How to reason:** compare where the memory lies, how large it may get, and what one entry holds.

**What I say:** "Both are memory, but the call stack of a thread has a fixed limit, usually far below the limit of the heap. Each waiting call stores a frame with its parameters, local variables and the return address. In a chain there are 10^5 such frames. My loop stores a reference and a number per waiting node, and in a chain only one node waits. So it needs less, and it has more room."

**Nuance:** you can also run the recursion in a thread that asks for a larger stack. The Java documentation says that a JVM may treat this number as a hint or ignore it. My tests do it for Approaches 1 and 2, and I wouldn't do it in an interview answer.

## 10. Follow-up questions the interviewer might ask

**"Return the good nodes instead of their number."**
Add the node to a list where the counter goes up. With the push order from above, the list is in preorder: a node, then its left subtree, then its right one. O(n) time, O(h) space plus the list.

**"Count the nodes that are strictly greater than everything above them."**
Use `>` instead of `>=`, and start with a value below all others, such as `Integer.MIN_VALUE`, so that the root still counts. O(n) time, O(h) space.

**"What is the largest difference between a node and one of its ancestors?"**
Carry two numbers down, the smallest and the largest value of the path. At each node, compare its value with both. O(n) time, O(h) space.

**"A node is good if at most k values on its path are greater."**
Then one number is not enough. Keep counters for the values of the current path in a Fenwick tree with V = 20,001 places, one for each possible value. Add a value on the way down, remove it on the way back, and ask how many are greater. O(n log V) time, O(h + V) space. Here the undo step is needed again.

**"One value changes. Update the count."**
Only the changed node and the nodes below it can become good or stop being good. Recount this subtree with the maximum of the path above it, once with the old value and once with the new one. O(s + h) time for a subtree with s nodes. That is still O(n) if the root changes.

**"A node may have any number of children."**
Push all children with the same maximum. O(n) time. The stack can now hold several waiting siblings per level, so the space is O(n) in the worst case.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing with the parent only.** The greater value can be further up.
- **Stopping at a node that is not good.** Its descendants can be good, like the 9 below the 6.
- **Mixing up "path" and "visited so far".** The other branch does not belong to the path.
- **Assuming a balanced tree.** The statement promises nothing about the shape. "The recursion is only log n deep" is not true in general.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] One shared maximum for all branches
> With a field that is never put back, `[5, 8, 3, 6, null, 5, 1, 9]` gives 3 instead of 4. The three official examples still come out right.

> [!MISTAKE] Starting with a maximum of 0
> `[-1]` gives 0 instead of 1, and `[-3, -5, -2, null, null, -2, -4]` gives 0 instead of 3. Trees whose root is not negative hide the mistake.

- **`>` instead of `>=`:** with the root's value as the start, Example 1 gives 2 instead of 4. The root itself is lost, and so is the lower 3.
- **Handing down `node.val` instead of the maximum:** this compares with the parent only. `[5, 1, null, 3]` gives 2 instead of 1. Example 1 still gives 4.
- **Forgetting the removal in Approach 1:** the list then holds other branches too, and the result is the same as with the shared maximum: 3 instead of 4.
- **Pushing a child without its maximum:** the two stacks no longer match. If either of the two `maxima.push(max)` lines is missing, Example 1 ends with a `NoSuchElementException`, because `maxima` is empty too early.

## 12. Pattern recognition

**The pattern:** a walk from the root down that carries a summary of the path. Here the summary is one number, the largest value.

**Signals in the problem statement:**

- "On the path from the root to X", "all ancestors", "above it".
- A property of a node that depends only on the nodes above it.
- A whole path that can be replaced by one or two numbers.

**Related problems in this list:**

- [[nc-binary-tree-right-side-view|Binary Tree Right Side View]]: carries the depth down instead of a maximum.
- [[nc-binary-tree-preorder-traversal|Binary Tree Preorder Traversal]]: the same loop with a stack, without the second number.
- [[nc-delete-leaves-with-given-value|Delete Leaves With Given Value]]: the opposite direction. There the decision needs the results from below.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: can be solved in both directions, which makes it good for comparing them.

**Takeaway:** ask whether a node's answer depends on what is above it or on what is below it. From above: hand it down as a parameter. From below: return it.

## 13. 60-second revision card

**Key insight:** a node is good exactly if its value is at least the largest value above it. So hand down one number instead of the path.

**Invariant:** each waiting node is stored together with the largest value above it.

**Complexity:** O(n) time, O(h) memory on the heap. With a path list: O(n · h) time.

**Code skeleton:**

```java title="Count good nodes, the body of the method" fragment="public int goodNodes(TreeNode root)"
Deque<TreeNode> nodes = new ArrayDeque<>();
Deque<Integer> maxima = new ArrayDeque<>();      // the largest value above each waiting node
nodes.push(root);
maxima.push(root.val);
int good = 0;
while (!nodes.isEmpty()) {
    TreeNode node = nodes.pop();
    int max = maxima.pop();
    if (node.val >= max) {
        good++;
        max = node.val;
    }
    if (node.right != null) { nodes.push(node.right); maxima.push(max); }
    if (node.left != null) { nodes.push(node.left); maxima.push(max); }
}
return good;
```

**Main traps:**

- Start with the root's value, never with 0.
- `>=`, because equal values are good.
- Each branch needs its own maximum.
- Go on below nodes that are not good.
- Recursion can be 10^5 calls deep in a chain.

**What to say in one breath:** "A node is good if it's at least as large as the largest value above it. I keep a stack of waiting nodes, each with that value. I pop one, compare, count it if it's good, and push its children with the updated maximum. Every node is handled once: O(n) time. The stack is my own, so even a chain of 10^5 nodes can't overflow the call stack."
