---
problemId: nc-validate-bst
title: Validate BST
source: neetcode
sourceUrl: https://leetcode.com/problems/validate-binary-search-tree/
difficulty: medium
patterns: [trees, binary-search-tree, recursion, inorder-traversal]
relatedLessons: [a6-bst, a6-dfs, a6-binary-trees, a1-recursion]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree. Decide whether it is a valid **binary search tree** (BST), and return true or false.

A binary tree is a valid BST if this holds for every node:

- All values in its left subtree are strictly smaller than the node's value.
- All values in its right subtree are strictly larger than the node's value.

The rule is about whole subtrees, and it must hold at every node. "Strictly" means that equal values are not allowed.

The trees below are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [2, 1, 3]`
- Output: `true`
- Why: 1 is smaller than 2, and 3 is larger.

**Example 2**

- Input: `root = [5, 1, 4, null, null, 3, 6]`
- Output: `false`
- Why: 4 is in the right subtree of 5, but it is smaller than 5.

**What the problem statement guarantees**

- The tree has between 1 and 10^4 nodes.
- Every value lies between −2^31 and 2^31 − 1. That is the full range of a Java `int`.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Many first solutions to this problem pass both examples and are wrong. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write down the rule in your own words, and underline the word "all".
3. Draw a tree that is not valid, although every node fits its own parent.
4. Write your solution and run it on that tree by hand.
5. Then try a single node with the largest possible `int`.

> [!HINT] Hint 1: a small nudge
> Take a node deep in the tree. How many nodes above it have a say in which values it may have?

> [!HINT] Hint 2: the kind of tool you need
> All these conditions together say: larger than this, smaller than that. Two numbers are enough. Another way to see it: in which order would you have to read the values of a valid tree, so that they come out sorted?

> [!HINT] Hint 3: almost the whole plan
> Walk from the root down and carry an open interval in which the value must lie. The root may be anything. On the way to the left child, the node's value becomes the new upper limit. On the way to the right child, it becomes the new lower limit. Think about what the first interval must be when the values can be as small and as large as an `int` can be.

**Check yourself before revealing the walkthrough**

- [ ] My code returns false for `[5, 4, 6, null, null, 3, 7]`
- [ ] It returns false for `[2, 2, 2]`
- [ ] It returns true for a single node with 2147483647, and for one with −2147483648
- [ ] I can say how often my code looks at each node

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get any binary tree and check whether it is a valid search tree. So smaller values on the left, larger on the right. Is that meant for the direct children, or for everything below a node?

**Interviewer:** For everything below. The whole left subtree must be smaller.

**Me:** That's a real difference. What about equal values?

**Interviewer:** Not allowed. Strictly smaller and strictly larger.

**Me:** What range can the values have?

**Interviewer:** Any `int`, including the smallest and the largest.

**Me:** Then I can't use `Integer.MIN_VALUE` as a sign for "no limit yet", because it can be a real value. I'll remember that. Can the tree be empty?

**Interviewer:** No, there is at least one node. At most 10^4.

**Me:** Is the depth limited? It could be a chain.

**Interviewer:** It could.

**Me:** Let me try to break my own first idea. The first idea is to compare each node with its two children.

> The root is 5, with the children 4 and 6. Node 6 has the children 3 and 7.

**Me:** 4 < 5 and 6 > 5: fine. 3 < 6 and 7 > 6: fine. Every node fits its parent. But 3 is in the right subtree of 5, and 3 < 5. So the tree is not valid, and comparing with the children says that it is. That idea is wrong, not only slow.

**Interviewer:** So what is missing?

**Me:** Node 3 has to respect all its ancestors: smaller than 6, but also larger than 5. I need a method that takes all of them into account.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 10^4 nodes | The root exists. A solution with n² steps would still run, about 5 · 10^7 comparisons for a chain. |
| Values cover the full `int` range | No `int` is free to mean "no limit". I need `long`, `null` or a flag. |
| Strictly smaller and larger | Every comparison is `<` or `>`. An equal value makes the tree invalid, on either side. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The rule covers whole subtrees | Comparing a node with its children is not enough. |
| The tree can be a chain | The height h can be n − 1, so recursion can be 10^4 calls deep. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input really is a tree | No node is reachable in two ways, and there are no cycles. "Binary tree" says so. |
| The tree must stay as it is | A check should not change anything. |

### Edge cases I will keep in mind

- One node, also with the smallest or the largest `int`.
- Equal values: on the left, on the right, and on both sides.
- A bad value that fits its parent, but not its grandparent: `[5, 4, 6, null, null, 3, 7]` and `[3, 1, 5, 0, 4]`.
- Both ends of the `int` range in one tree.
- A chain.

## 4. Think out loud: from first idea to best solution

> "Comparing each node with its children is wrong, as my example shows. The definition taken literally is right: for every node, look at its whole left and right subtree. That looks at a node once for each of its ancestors. Two ideas avoid the repetition. A valid tree read in inorder is sorted, so I can check neighbours. Or I summarize all ancestors in two limits and carry them down."

### Approach 1: Check both subtrees of every node

#### What I say out loud

> "I translate the definition. For each node: is everything in the left subtree smaller? Is everything in the right subtree larger? If both are true, ask the same for the two children. That's correct because it is the definition. But deep nodes are looked at again and again."

#### Intuition

The rule has two "for all": for all nodes, and for all values in their subtrees. So there are two kinds of methods. One goes through the nodes. The other goes through a subtree and compares every value with one limit.

#### Algorithm

1. `allBelow(node, limit)`: is every value in this subtree smaller than `limit`? An empty subtree: yes.
2. `allAbove(node, limit)`: the same with larger.
3. `isValidBST(root)`: an empty tree is valid. Otherwise the left subtree must be all below `root.val`, the right one all above it, and both must be valid themselves.

#### Why it is correct

**What a call promises:** `isValidBST(root)` says whether the rule holds at every node of this subtree. For an empty tree there is nothing to violate. For a node, the two helper calls check the rule at the node itself. The calls for the children check it at all nodes below. I may trust them, because they work on smaller subtrees.

The rule for the empty subtree matters: "all values are smaller" is true if there are no values.

#### Dry run

`root = [5, 4, 6, null, null, 3, 7]`

```mermaid title="Every node fits its parent, but 3 is on the wrong side of 5"
flowchart TD
    A((5)) --> B((4))
    A --> C((6))
    C --> D(["3: smaller than 5"])
    C --> E((7))
```

| Node | Check | Result |
|---|---|---|
| 5 | left subtree: 4 < 5? | yes |
| 5 | right subtree: 6 > 5? | yes |
| 5 | right subtree: 3 > 5? | no: return false |

The check at the root found the problem. The nodes 4 and 6 did not get their turn.

#### Java code

The judge provides the class `TreeNode`, so no block on this page declares it.

```java title="Approach 1: check both subtrees of every node"
// The judge provides TreeNode.
class Solution {
    public boolean isValidBST(TreeNode root) {
        if (root == null) {
            return true;
        }
        return allBelow(root.left, root.val) && allAbove(root.right, root.val)
                && isValidBST(root.left) && isValidBST(root.right);
    }

    private static boolean allBelow(TreeNode node, int limit) {
        return node == null
                || (node.val < limit && allBelow(node.left, limit) && allBelow(node.right, limit));
    }

    private static boolean allAbove(TreeNode node, int limit) {
        return node == null
                || (node.val > limit && allAbove(node.left, limit) && allAbove(node.right, limit));
    }
}
```

#### Time complexity

**O(n · h)**, where n is the number of nodes and h the height of the tree. A valid tree is the expensive case, because nothing stops the checks early. Each node is then compared once with each of its ancestors, and it has at most h of them.

- Balanced tree with 10^4 nodes: I counted 113,631 comparisons.
- Chain with 10^4 nodes: n(n − 1) / 2 = 49,995,000 comparisons. So the worst case is O(n²).

By the rough guide of 10^8 simple operations per second, even the chain takes about half a second.

#### Space complexity

**O(h) auxiliary space** for the waiting calls. In a chain that is up to n.

#### The bridge to the next approach

> "A node at depth 20 is compared with 20 ancestors, each time in a separate walk. What do I know about a valid tree as a whole? Its values have an order: left part, node, right part, and that at every node. If I read the tree in exactly this order, the values of a valid tree come out sorted. Then I don't need every pair. In a sorted list, comparing neighbours is enough."

### Approach 2: Write the values in order and check that they increase

#### What I say out loud

> "I walk through the tree in inorder: left subtree, node, right subtree. I write the values into a list. The tree is valid exactly if the list is strictly increasing. So one walk, and then one loop over neighbours."

#### Intuition

The walk "left subtree, node, right subtree" is called **inorder traversal** (see [[a6-dfs|Tree DFS]]). It reads a drawing of the tree from left to right.

```text
         5
       /   \
      4     6
           / \
          3   7

 order:  4   5   3   6   7
             ^   ^
             5 > 3: not increasing
```

Notice where 3 lands: directly behind 5. The order puts it next to exactly the ancestor that it violates.

#### Algorithm

1. Collect the values with an inorder walk.
2. For each value except the first: if it is not larger than the one before it, return false.
3. Return true.

#### Why it is correct

Two directions have to hold.

- **A valid tree gives an increasing list.** At each node, the values of the left subtree come before it and are smaller. Those of the right subtree come after it and are larger.
- **An increasing list means a valid tree.** Take any node. Its left subtree comes before it in the list, so all those values are smaller. Its right subtree comes after it, so all those values are larger. That is the rule at this node, and the node was arbitrary.

Neighbours are enough. If every value is larger than the one before it, it is larger than all values before it.

#### Dry run

`root = [5, 4, 6, null, null, 3, 7]`. The list is 4, 5, 3, 6, 7.

| i | Value before | Value at i | Increasing? |
|---|---|---|---|
| 1 | 4 | 5 | yes |
| 2 | 5 | 3 | no: return false |

#### Java code

```java title="Approach 2: inorder list, then compare neighbours"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public boolean isValidBST(TreeNode root) {
        List<Integer> values = new ArrayList<>();
        inorder(root, values);
        for (int i = 1; i < values.size(); i++) {
            if (values.get(i) <= values.get(i - 1)) {
                return false;                        // equal is wrong too
            }
        }
        return true;
    }

    private static void inorder(TreeNode node, List<Integer> values) {
        if (node == null) {
            return;
        }
        inorder(node.left, values);
        values.add(node.val);
        inorder(node.right, values);
    }
}
```

#### Time complexity

**O(n)**: each node is added once, and the loop makes at most n − 1 comparisons. The walk always covers the whole tree, even if the first two values are already wrong.

#### Space complexity

**O(n) auxiliary space** for the list, plus O(h) for the recursion.

#### The bridge to the next approach

> "The loop looks at two values at a time: this one and the one before. So I never need the list, only the last value. And then I can compare during the walk and stop at the first mistake. In a recursive walk, stopping means that every waiting call has to check for it. With my own stack, a `return` is enough."

### Approach 3: Walk in order and remember only the previous node

#### What I say out loud

> "I do the inorder walk with a stack. I push the way to the left, pop the next node, compare it with the previous one, and continue on its right. If the new value isn't larger, I return false at once. For `previous` I keep the node and not a number. `null` then means that there is no previous one, and no `int` has to play that role."

#### Intuition

The stack holds the nodes whose left side is being worked on. The top is always the next one in order. This is the loop from [[nc-binary-tree-inorder-traversal|Binary Tree Inorder Traversal]], with one comparison added.

#### Algorithm

1. `previous = null`, `node = root`, empty stack.
2. While there is a node or the stack is not empty:
   - push `node` and everything on the way to the left;
   - pop the top;
   - if there is a `previous` and the popped value is not larger, return false;
   - set `previous` to the popped node, and go to its right child.
3. Return true.

#### Why it is correct

The nodes are popped in inorder. So the comparisons are the same as in Approach 2, one after the other. If one fails, the list would not be increasing, and the rest does not matter.

#### Dry run

`root = [5, 4, 6, null, null, 3, 7]`

| Stack before the pop (top first) | Popped | `previous` | Decision |
|---|---|---|---|
| 4, 5 | 4 | none | nothing to compare; no right child |
| 5 | 5 | 4 | 5 > 4: go on, right child 6 |
| 3, 6 | 3 | 5 | 3 is not larger than 5: return false |

Node 7 was never touched.

#### Java code

```java title="Approach 3: inorder with a stack and the previous node"
import java.util.ArrayDeque;
import java.util.Deque;

// The judge provides TreeNode.
class Solution {
    public boolean isValidBST(TreeNode root) {
        Deque<TreeNode> stack = new ArrayDeque<>();
        TreeNode previous = null;                    // the last node in sorted order, none yet
        TreeNode node = root;
        while (node != null || !stack.isEmpty()) {
            while (node != null) {
                stack.push(node);
                node = node.left;
            }
            node = stack.pop();
            if (previous != null && node.val <= previous.val) {
                return false;
            }
            previous = node;
            node = node.right;
        }
        return true;
    }
}
```

#### Time complexity

**O(n) in the worst case**: every node is pushed once, popped once and compared at most once. An invalid tree ends earlier. How early depends on where the mistake is in the order.

#### Space complexity

**O(h) auxiliary space** for the stack: about log₂ n nodes in a balanced tree, up to n in a left chain. There is no recursion, so no `StackOverflowError`.

#### The bridge to the next approach

> "This is linear, and it stops early. I can't expect a better bound. But the reason why it works needs an extra step: I check that a list is sorted and conclude something about the tree. Let me see if I can also check the rule itself in one walk."

> "In the first version, a node is compared with all its ancestors. Which of them really matter? If it must be larger than 5 and larger than 2, then 5 is enough. So only the largest lower limit and the smallest upper limit count. That's two numbers, and I can carry them down."

### Approach 4: Carry a lower and an upper limit down (recommended)

#### What I say out loud

> "Each call gets a node and the open interval in which its value must lie. The root has no limits. When I go left, the node's value becomes the upper limit. When I go right, it becomes the lower limit. The other limit is passed on unchanged. That's the part that the comparison with the children forgets. I use `long` for the limits, so that they can lie outside the range of `int`."

#### Intuition

Every step to the left says "smaller than me", and every step to the right says "larger than me". A node deep in the tree has collected one such condition from each ancestor. Together they form one interval. The lesson [[a6-bst|Binary Search Trees]] uses the same picture.

```mermaid title="The interval for each node; 3 is outside of its interval"
flowchart TD
    A["5 in (−∞, +∞): fits"] -->|"left: upper limit 5"| B["4 in (−∞, 5): fits"]
    A -->|"right: lower limit 5"| C["6 in (5, +∞): fits"]
    C -->|"left: upper limit 6"| D["3 in (5, 6): does not fit"]
    C -->|"right: lower limit 6"| E["7 in (6, +∞): not checked any more"]
```

Notice node 3. The upper limit 6 comes from its parent. The lower limit 5 comes from its grandparent, and that is the one it violates.

#### Algorithm

1. `fits(node, low, high)`: an empty subtree fits.
2. If the value is not larger than `low` or not smaller than `high`, return false.
3. Return whether the left subtree fits into `(low, value)` and the right subtree into `(value, high)`.
4. Start with the root and limits that every `int` fits between.

#### Why it is correct

**What a call promises:** `fits(node, low, high)` is true exactly if the subtree is a valid BST and all its values lie strictly between `low` and `high`.

- **Empty subtree:** true, there is no value that could be wrong.
- **The node itself** must lie in the interval. That is checked first.
- **The left subtree** must lie in the interval and also be smaller than the node. Both together are the interval `(low, value)`. The right subtree in the same way gets `(value, high)`.
- I trust the calls for the two smaller subtrees. If both are true, the rule holds at this node and at all nodes below.

**The invariant on the way down:** `low` is the largest value among the ancestors from which we went right, and `high` is the smallest among those from which we went left. So comparing with these two is the same as comparing with all ancestors.

**The 25-second version to say to the interviewer:**

> "A node has to respect all its ancestors, not only its parent. From each ancestor it gets one condition: larger, or smaller. The strongest two of them form an interval. Going left lowers the upper limit to the current value, going right raises the lower limit. If every value lies strictly inside its interval, the rule holds everywhere."

#### Dry run

`root = [5, 4, 6, null, null, 3, 7]`

| Call for | `low` | `high` | `low < value < high`? | Next |
|---|---|---|---|---|
| 5 | −∞ | +∞ | yes | left child with (−∞, 5) |
| 4 | −∞ | 5 | yes | both children are missing: true |
| 6 | 5 | +∞ | yes | left child with (5, 6) |
| 3 | 5 | 6 | no, 3 < 5 | return false |

The `&&` in the code then skips the call for 7. Here −∞ and +∞ stand for `Long.MIN_VALUE` and `Long.MAX_VALUE`.

#### Java code

```java title="Approach 4: carry a lower and an upper limit down (recommended)"
// The judge provides TreeNode.
class Solution {
    public boolean isValidBST(TreeNode root) {
        return fits(root, Long.MIN_VALUE, Long.MAX_VALUE);   // every int lies between them
    }

    /** Is this subtree a valid BST with all values strictly between low and high? */
    private static boolean fits(TreeNode node, long low, long high) {
        if (node == null) {
            return true;
        }
        if (node.val <= low || node.val >= high) {
            return false;
        }
        return fits(node.left, low, node.val) && fits(node.right, node.val, high);
    }
}
```

#### Time complexity

**O(n) in the worst case**: one call per node and one per missing child, with two comparisons each. For 10^4 nodes that is about 20,000 calls. In an invalid tree the walk stops at the first node that does not fit.

#### Space complexity

**O(h) auxiliary space** on the call stack. A balanced tree with 10^4 nodes has a height of 13. For a chain, h is n − 1. I ran chains of 10^4 nodes in both directions: they finish with the default settings of OpenJDK 17 on my laptop. With the stack limited to 512 KB (`-Xss512k`), they ended with a `StackOverflowError`. If that is a risk, use Approach 3.

## 5. Comparison table

n = number of nodes, h = height of the tree in links (about log₂ n if balanced, n − 1 for a chain). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check both subtrees of every node | O(n · h) | O(n · h), up to O(n²) | O(h) call stack |
| 2. Inorder list, compare neighbours | O(n) | O(n) | O(n) |
| 3. Inorder with the previous node | O(n) | O(n) | O(h) |
| 4. Limits carried down | O(n) | O(n) | O(h) call stack |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check both subtrees of every node | It is the definition, word for word | Looks at deep nodes once per ancestor | As the correct baseline, or to test the others |
| 2. Inorder list, compare neighbours | Easy to write and to explain | Needs a list; never stops early | When you need the sorted values anyway |
| 3. Inorder with the previous node | Stops early; safe for a chain | The loop takes practice; the argument is indirect | When the tree can be very deep |
| 4. Limits carried down | Checks the rule directly; very short | Recursion depth h; the first limits need care | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. It is short, and its explanation is the explanation of the problem: each node has an interval. Approach 3 is equally good. Mention it as the version without recursion.

**Is it optimal?** In time, yes. To answer "true", an algorithm must have looked at every node, because a single changed value can make the tree invalid. So Ω(n) is a lower bound in the worst case. For the memory, a Morris traversal needs only O(1), but it changes links while it runs. That is rarely worth it.

**When to stop:** when the counterexample `[5, 4, 6, null, null, 3, 7]`, equal values and the ends of the `int` range are traced. More speed is not possible, and these three cases are what the interviewer waits for.

## 7. Interview script: code it and test it

### What I say while coding

> "The public method only starts the recursion. The helper gets the node and the two limits."

> "The limits are `long`. Values can be any `int`, so I need something below the smallest and above the largest one."

> "An empty subtree is fine: return true."

> "Then the test. `<=` and `>=`, because an equal value is not allowed."

> "Left: the lower limit stays, the upper limit is my value. Right: my value is the lower limit, and the upper one stays. If I passed no limit instead of the old one, I'd be back at the wrong first idea."

### Testing out loud

**Normal case, valid:** `[8, 3, 10, 1, 6, null, 14, null, null, 4, 7]`. 8 has no limits. 3 is in (−∞, 8), 1 in (−∞, 3), 6 in (3, 8), 4 in (3, 6), 7 in (6, 8). On the right, 10 is in (8, +∞) and 14 in (10, +∞). Return true. Correct.

**Fits its parent, not its grandparent:** `[5, 4, 6, null, null, 3, 7]` fails at 3 with the interval (5, 6). In `[3, 1, 5, 0, 4]`, the 4 is a right child of 1. Its interval is (1, 3), and 4 is too large. Return false both times. Correct.

**One node:** `[1]`. No limits, no children: true. Correct.

**The largest and the smallest `int`:** `[2147483647]` lies below `Long.MAX_VALUE`: true. `[-2147483648]` lies above `Long.MIN_VALUE`: true. Correct.

**Both ends in one tree:** `[-2147483648, null, 2147483647]`. The right child lies in (−2147483648, +∞): true. Correct.

**Equal values:** `[2, 2]`: the left child must be in (−∞, 2), and 2 is not. False. `[2, null, 2]`: the right child must be in (2, +∞). False. `[2, 2, 2]` already fails on the left. Correct.

**A chain:** `[3, 2, null, 1]`. The intervals are (−∞, +∞), (−∞, 3), (−∞, 2). All fit: true. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Whole subtrees, equal values, range of the values |
| Counterexample | 3 min | Say the wrong idea yourself and break it |
| Ideas | 5 min | The definition in O(n · h), then limits or inorder |
| Code | 5 min | Approach 4 |
| Trace | 5 min | The counterexample, equal values, one extreme `int` |
| Second version | 6 min | Inorder with the previous node, if asked |
| Challenges and follow-ups | the rest | Correctness, recursion depth, largest valid subtree |

**Where the time should go:** into the three minutes with the counterexample. Showing why the first idea fails proves more than a fast solution without a word.

**If you get stuck:**

1. Take the drawing of your counterexample. Write next to each node which values would be allowed there.
2. If the limits confuse you, write the inorder walk into a list and check that it is sorted. It is correct and O(n).
3. If a test with an extreme value fails, look at your start values.

## 9. Interviewer challenges

### About correctness

#### Why isn't it enough to compare each node with its two children?

**What they are testing:** the central point of the problem.

**How to reason:** look for a node that is fine for its parent, but wrong for someone above.

**What I say:** "In `[5, 4, 6, null, null, 3, 7]`, 3 is a fine left child for 6. But it is in the right subtree of 5, where everything must be larger than 5. Comparing with the children returns true here, and the right answer is false. A search for 3 would go left at 5 and never find it."

**Nuance:** the statement's Example 2 doesn't show this, because there the 4 is a direct child of 5. A wrong solution passes both examples.

#### In your first version, could you look only at the largest value of the left subtree, by going right as far as possible?

**What they are testing:** whether you notice which facts depend on which.

**How to reason:** the rightmost node is the largest one only if the left subtree is a valid BST. Do I know that?

**What I say:** "At first it looks circular, but it works. If the left subtree isn't valid, the recursive call for it returns false, and the result is false whatever I compared. If it is valid, its rightmost node really is the largest value. And it's fast: each node lies on at most one such walk to the right and one to the left. So the walks take O(n) together."

**Nuance:** it is only right together with the recursive calls. As a check for one node alone it can miss a violation. I compared this version with the limits on 200,000 random small trees, and the answers never differed.

### About implementation

#### Why `long`? What goes wrong with `int`?

**What they are testing:** whether you check the ends of the range.

**How to reason:** the start values must allow every legal value of the root.

**What I say:** "With `Integer.MAX_VALUE` as the first upper limit, a root with exactly this value fails the test, because it is not strictly smaller. For `[2147483647]` the code would return false, and the answer is true. `long` has room on both sides."

**Nuance:** `long` helps only because the values are `int`. If they were `long` too, use `null` for "no limit" with the type `Long`, or pass the ancestor nodes themselves as limits. The second also works for any type that can be compared.

#### Which version would you use for a very deep tree?

**What they are testing:** whether you see the hidden memory of recursion.

**How to reason:** compare where the two O(h) are stored.

**What I say:** "Approach 3. Both need O(h) memory, but its stack is an `ArrayDeque` on the heap. The recursive version uses the call stack, which is much smaller. A chain of 10^4 nodes worked for me with the default size and failed with 512 KB."

**Nuance:** the limits also work with an own stack. Each entry then needs the node and its two limits.

## 10. Follow-up questions the interviewer might ask

**"Equal values are allowed on the right side."**
Then a node may be equal to its lower limit: the test becomes `node.val < low || node.val >= high`. With the inorder version this is harder. The list 2, 2 comes from a tree with the equal value on the left and from one with it on the right, so the list alone can't tell them apart. O(n) time, O(h) memory.

**"Two values were swapped by mistake. Find them."**
Walk in inorder and look for places where a value is smaller than the one before it. There are one or two such places. The first wrong value is the larger one at the first place, the second is the smaller one at the last place. O(n) time, O(h) memory.

**"Find the largest subtree that is a valid BST."**
Now each node needs an answer from below. Let each call return whether its subtree is valid, its smallest value, its largest value and its size. A node is valid if both sides are, and its value lies between the largest on the left and the smallest on the right. O(n) time, O(h) memory.

**"The tree changes. Can you keep the answer up to date?"**
If the tree was valid and one new leaf is added, check only the path to it. The limits along this path are the interval for the new value. O(h) time, O(1) memory with a loop.

**"The values come as an inorder list, not as a tree."**
Then the check is one pass with one remembered value. O(n) time, O(1) memory. It works for a stream too.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "left child" where the definition says "left subtree".** This is the most common mistake, and both examples of the statement hide it.
- **Allowing equal values.** Ask for it. Here they make the tree invalid.
- **Believing that the inorder check proves less than the definition.** For different values it is equivalent, in both directions. Know the reason.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Passing on only one limit
> `fits(node.right, node.val, Long.MAX_VALUE)` instead of `fits(node.right, node.val, high)` forgets the older ancestors, and the same can happen on the left. With both sides wrong, the code is the comparison with the children again: it returns true for `[5, 4, 6, null, null, 3, 7]` and for `[3, 1, 5, 0, 4]`.

> [!MISTAKE] `int` limits
> Starting with `Integer.MIN_VALUE` and `Integer.MAX_VALUE` returns false for `[2147483647]` and for `[-2147483648]`. Both trees are valid.

- **`previous = Integer.MIN_VALUE` in the inorder version:** `[-2147483648]` gives false. `[2147483647]` is right, so testing only the largest value misses the mistake.
- **`<` instead of `<=` in the neighbour check:** `[2, 2, 2]` gives true.
- **Comparing `List<Integer>` entries with `==`:** that compares objects. The code on this page uses `<=`, which compares the numbers.
- **Creating `previous` as a local variable in a recursive helper.** Each call then has its own copy, and changes are lost. A 5 with the left child 6 then counts as valid. It must be a field, or you use the loop.

## 12. Pattern recognition

**The pattern:** a condition that depends on all ancestors is summarized in a few values and passed down as parameters.

**Signals in the problem statement:**

- "All nodes in the subtree" or "every node on the path from the root".
- A naive check that compares each node with everything above or below it.
- A search tree in which sorted order can be checked instead of built.

**Related problems in this list:**

- [[nc-count-good-nodes-in-tree|Count Good Nodes in Binary Tree]]: passes the largest ancestor down, so half of this idea.
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: the same walk as in Approach 3, with a counter.
- [[nc-lca-of-a-bst|LCA of a BST]]: uses the intervals to decide where to go.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the other direction, where information comes up from the children.
- [[nc-insert-into-a-bst|Insert into a BST]]: finds the one place whose interval contains a new value.

**Takeaway:** ask what a node has to know about its ancestors. If the answer is a small summary, one walk is enough.

## 13. 60-second revision card

**Key insight:** each node must lie strictly inside an interval. Going left replaces the upper limit by the node's value, going right replaces the lower limit.

**Invariant:** `low` and `high` are the strictest limits that the ancestors set.

**Complexity:** O(n) time, O(h) call stack. For a chain, h is n − 1.

**Code skeleton:**

```java title="Validate a BST with limits"
class Solution {
    public boolean isValidBST(TreeNode root) {
        return fits(root, Long.MIN_VALUE, Long.MAX_VALUE);
    }

    static boolean fits(TreeNode node, long low, long high) {
        if (node == null) return true;
        if (node.val <= low || node.val >= high) return false;
        return fits(node.left, low, node.val) && fits(node.right, node.val, high);
    }
}
```

**Main traps:**

- Comparing only with the direct children.
- Dropping the older limit on the way down.
- `int` limits, when values can be the smallest or largest `int`.
- Equal values are invalid.

**What to say in one breath:** "A node must fit all its ancestors, so I carry the open interval that they leave. Going left, the node's value becomes the upper limit, going right the lower one. Every value must lie strictly inside. I start with `long` limits, because the values use the full `int` range. That's O(n) time and O(h) stack. The alternative is an inorder walk that checks that every value is larger than the previous one."
