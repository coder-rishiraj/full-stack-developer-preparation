---
problemId: nc-house-robber-iii
title: House Robber III
source: neetcode
sourceUrl: https://leetcode.com/problems/house-robber-iii/
difficulty: medium
patterns: [trees, dynamic-programming, recursion, memoization]
relatedLessons: [a11-tree-dp, a11-memoization, a6-dfs, a1-recursion]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

The houses of a neighbourhood form a binary tree. Every house except the first one, the root, is linked to exactly one parent house. Each house holds some money.

A thief wants to rob some of the houses in one night. If two houses that are directly linked are both robbed, the police are called. Return the largest amount of money that can be taken without that.

**Example 1**

- Input: `root = [3, 2, 3, null, 3, null, 1]`
- Output: `7`
- Why: take the root (3) and the two houses at the bottom (3 and 1). None of them are linked to each other. 3 + 3 + 1 = 7.

**Example 2**

- Input: `root = [3, 4, 5, 1, 3, null, 1]`
- Output: `9`
- Why: take the two houses in the middle, 4 + 5 = 9. Taking the root and the three houses at the bottom gives only 3 + 1 + 3 + 1 = 8.

The input lists the tree level by level, from left to right. `null` marks a missing child.

**What the problem statement guarantees**

- The tree has between 1 and 10^4 nodes.
- Every amount is between 0 and 10^4.
- Every house except the root has exactly one parent.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. It is easy to find a rule that gives the right answer for both examples and is still wrong. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down the first rule that comes to your mind. Then look for a small tree that breaks it.
3. Stand on one house. What are the two things you can do there, and what does each mean for the houses below?
4. Write a version that is certainly right, even if it is slow.
5. Count how often it solves the same part of the tree.

> [!HINT] Hint 1: a small nudge
> Look only at the root. Either it is robbed or it is not. What is allowed for its children in each case?

> [!HINT] Hint 2: the kind of tool you need
> Write a method that gives the best amount for a subtree and calls itself for smaller subtrees. Then find out which subtrees it solves more than once, and what a node would have to know so that this does not happen.

> [!HINT] Hint 3: almost the whole plan
> Let each call return two numbers for its subtree: the best amount if this house is robbed, and the best amount if it is not. If it is robbed, add the "not robbed" numbers of both children. If it is not, add the larger number of each child.

**Check yourself before revealing the walkthrough**

- [ ] `[20, 10, 30, null, 40, null, null, 15]` gives 70, not 60
- [ ] `[9, 1, null, 1, null, 9]` gives 18: two houses in a row are left out
- [ ] A tree of zeros gives 0 and does not take forever
- [ ] I can say what my method returns for one node, in one sentence

## 3. Interview script: understand the problem (≈4 min)

**Me:** The houses are nodes of a tree. I choose a set of nodes with the largest sum, and no chosen node may be the parent of another chosen node. Are two children of the same parent linked to each other?

**Interviewer:** No. Only parent and child are linked. Both children can be robbed on the same night.

**Me:** Can amounts be negative, or zero?

**Interviewer:** Not negative. Zero is possible.

**Me:** Good, then leaving houses out never needs a special case for negative totals. May I leave out as many houses in a row as I like?

**Interviewer:** Yes. The only rule is about two linked houses.

**Me:** My first thought is to take every second level. Let me test that on a small tree before I trust it.

```text
level 1            20                 sum 20
                  /  \
level 2         10    30              sum 40
                  \
level 3            40                 sum 40
                  /
level 4         15                    sum 15
```

**Me:** Levels 1 and 3 give 60. Levels 2 and 4 give 55. But I can take 40 and 30: they are on neighbouring levels, yet they are not linked. That's 70.

**Interviewer:** So what does that tell you?

**Me:** That the choice has to be made for each house, not for each level. The left part of the tree may follow another rhythm than the right part. Both official examples give the right answer with the level rule, so they would not have warned me.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 10^4 nodes | The root is never `null`. Trying all sets of houses, 2^n of them, is impossible. I aim for linear time. |
| 0 ≤ `Node.val` ≤ 10^4 | The total is at most 10^4 · 10^4 = 10^8, which fits into an `int`. Zeros are possible, so 0 cannot mean "not computed yet". |
| Each house except the root has one parent | The left and the right subtree have no link between them. They can be solved separately. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Brothers and sisters are not linked | Both children may be robbed together. |
| Any number of houses in a row may be left out | "Not robbed" for a node does not force its children to be robbed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the amount is needed, not the list of houses | The method returns an `int`. The list is a follow-up. |
| The tree should not be changed | I could store results in the nodes, but the input is not mine. |
| The tree may be a chain | The statement does not limit the height. It matters for the depth of a recursion. |

### Edge cases I will keep in mind

- One house.
- All amounts zero.
- The root is worth more than both children: `[9, 2, 3]`.
- Two houses in a row must be left out: `[9, 1, null, 1, null, 9]`.
- The best choice uses neighbouring levels: `[20, 10, 30, null, 40, null, null, 15]`.
- A chain of 10^4 houses, all worth 10^4.

## 4. Think out loud: from first idea to best solution

> "At each house there are two choices. If I rob it, I must skip its children and may continue with the grandchildren. If I don't, I continue with the children. That gives a recursion that is right but solves the same subtrees many times. I can store the results. Or I ask why I have to go to the grandchildren at all: because a child does not tell me what I need. If it returns two numbers instead of one, I never look further than the children."

### Approach 1: Rob or skip, with a look at the grandchildren (too slow)

#### What I say out loud

> "Let `best(node)` be the most money from the subtree of `node`. Case one: I rob the node. Then its children are out, and I add the best of the up to four grandchildren. Case two: I leave it alone. Then I add the best of the two children. The answer is the larger case."

#### Intuition

A call for a node makes a promise: **it returns the largest amount for its whole subtree, no matter what happens above.** While I write the method, I trust this promise for children and grandchildren. That is allowed, because their subtrees are smaller, and the calls end at `null` with the right answer 0.

The two cases, seen from node 20:

```text
   rob 20                          leave 20 alone

      [20]                             20
      /  \                            /  \
    10    30     both are out      (10)  (30)    solve these two
      \                              \
     (40)        solve this one       40
      /                              /
    15                              15
```

In the second case node 10 is free. It may be robbed or not. The call for 10 finds out what is better.

#### Algorithm

1. For `null`, return 0.
2. `take` = the value of the node + the results of all existing grandchildren.
3. `skip` = the results of both children.
4. Return the larger one.

#### Why it is correct

- **Every allowed set is covered.** A set either contains the node or it does not. If it does, it contains no child, so the rest lies in the subtrees of the grandchildren. If it does not, the rest lies in the subtrees of the children.
- **The parts are independent.** Two different subtrees that are added up have no link between them. So the best total is the sum of the best parts.
- **Only allowed sets are counted.** A robbed node is never added together with its child.

#### Dry run

`root = [20, 10, 30, null, 40, null, null, 15]`, the tree from the interview. The rows are in the order in which the calls finish. Calls with `null` return 0 and are left out.

| Call | `take` | `skip` | Returns | Called because |
|---|---|---|---|---|
| `best(15)` | 15 | 0 | 15 | child of 40 |
| `best(40)` | 40 | 15 | 40 | grandchild of 20 |
| `best(15)` | 15 | 0 | 15 | grandchild of 10 |
| `best(15)` | 15 | 0 | 15 | child of 40 |
| `best(40)` | 40 | 15 | 40 | child of 10 |
| `best(10)` | 10 + 15 = 25 | 40 | 40 | child of 20 |
| `best(30)` | 30 | 0 | 30 | child of 20 |
| `best(20)` | 20 + 40 = 60 | 40 + 30 = 70 | 70 | the root |

The same calls as a tree:

```mermaid title="All calls of Approach 1: 40 is solved twice, 15 three times"
flowchart TD
    A["best(20)"] -->|"rob 20"| B["best(40)"]
    A -->|"leave 20"| C["best(10)"]
    A -->|"leave 20"| D["best(30)"]
    B -->|"leave 40"| E["best(15)"]
    C -->|"rob 10"| F["best(15)"]
    C -->|"leave 10"| G["best(40)"]
    G -->|"leave 40"| H["best(15)"]
```

Notice the two boxes for 40. Below each of them, the same work happens again. The deeper a node lies, the more often it is solved.

#### Java code

```java title="Approach 1: rob or skip, with a look at the grandchildren (only for small heights)"
// TreeNode is provided by the judge.
class Solution {
    public int rob(TreeNode root) {
        return best(root);
    }

    /** The most money that can be taken from this subtree. */
    private static int best(TreeNode node) {
        if (node == null) {
            return 0;
        }
        int take = node.val;                     // rob this house: go on with the grandchildren
        if (node.left != null) {
            take += best(node.left.left) + best(node.left.right);
        }
        if (node.right != null) {
            take += best(node.right.left) + best(node.right.right);
        }
        int skip = best(node.left) + best(node.right);   // leave it: go on with the children
        return Math.max(take, skip);
    }
}
```

#### Time complexity

How often is a node solved? Once for each call of its parent, and once for each call of its grandparent. So the counts from the root downwards are 1, 1, 2, 3, 5, 8, … Each number is the sum of the two before it. These are the **Fibonacci numbers**, and they grow by a factor of about 1.6 per level.

- **On a chain** the time is **exponential, about 1.6^n**. I counted the calls, including those with `null`: 7,049,153 for 30 houses, and 78,176,335 for 35. For the allowed 10^4 houses, the count is a number with about 2000 digits.
- **On a balanced tree** the height is only about log₂ n, so the growth per level is not a disaster. One more full level doubles the houses and multiplies the calls by about 3.2. That is about n^1.7. A complete tree with 10^4 houses needs 6,676,535 calls, which is fast.

The bound for all trees is the one of the chain: **exponential in the height**.

#### Space complexity

**O(h) auxiliary space** for the waiting calls, where h is the height of the tree. The time runs out long before the stack does.

#### The bridge to the next approach

> "The tree of calls shows the waste: `best(40)` is computed twice with the same result. Nothing about it depends on who asks. There are only n different questions, one per node. So I write each answer down when I have it, and look it up the next time. That's called memoization. I need a place for one number per node: a map with the node as the key."

### Approach 2: Remember the answer of every node

#### What I say out loud

> "Same recursion, plus a map from node to result. Before I compute, I look into the map. After I compute, I store. Each node is now computed once, and the exponential growth is gone."

#### Intuition

**Memoization** means: store the result of a call, and return it when the same call comes again ([[a11-memoization|Memoization]]). It works here because the result depends only on the node.

`TreeNode` has no `equals` of its own, so a `HashMap` compares the objects. Two houses with the same amount stay different keys. Using `node.val` as the key would mix them up.

#### Algorithm

1. For `null`, return 0.
2. If the map has a result for this node, return it.
3. Compute `take` and `skip` as in Approach 1.
4. Store the larger one, then return it.

#### Why it is correct

The recursion is the same as before. A stored value is the value that the call would compute again, because neither the tree nor the amounts change while the method runs.

#### Dry run

The same tree.

| Event | `take` | `skip` | Map afterwards |
|---|---|---|---|
| `best(15)` computed | 15 | 0 | 15→15 |
| `best(40)` computed | 40 | 15 | 15→15, 40→40 |
| `best(15)` found, asked by 10 | | | unchanged |
| `best(40)` found, asked by 10 | | | unchanged |
| `best(10)` computed | 25 | 40 | 15→15, 40→40, 10→40 |
| `best(30)` computed | 30 | 0 | …, 30→30 |
| `best(20)` computed | 60 | 70 | …, 20→70 |

In the map, the left side of an arrow is the node and the right side its result. Five results for five nodes, and two answers from the map. The second `best(40)` ended at once, so the third `best(15)` never happened.

#### Java code

```java title="Approach 2: remember the answer of every node"
import java.util.HashMap;
import java.util.Map;

// TreeNode is provided by the judge.
class Solution {
    public int rob(TreeNode root) {
        return best(root, new HashMap<>());
    }

    /** The most money that can be taken from this subtree. Each answer is computed once. */
    private static int best(TreeNode node, Map<TreeNode, Integer> memo) {
        if (node == null) {
            return 0;
        }
        Integer known = memo.get(node);
        if (known != null) {
            return known;
        }
        int take = node.val;                     // rob this house: go on with the grandchildren
        if (node.left != null) {
            take += best(node.left.left, memo) + best(node.left.right, memo);
        }
        if (node.right != null) {
            take += best(node.right.left, memo) + best(node.right.right, memo);
        }
        int skip = best(node.left, memo) + best(node.right, memo);   // leave it: the children
        int result = Math.max(take, skip);
        memo.put(node, result);
        return result;
    }
}
```

#### Time complexity

**O(n) expected**, assuming hash codes spread well. Each node is computed once. A computation makes at most 6 further calls: 2 children and 4 grandchildren. I counted 39,999 calls for 10^4 houses, on a complete tree. With badly colliding hash codes, a lookup could take longer.

#### Space complexity

**O(n) auxiliary space** for the map, one entry per node, plus the call stack.

#### The bridge to the next approach

> "It's linear now, but the code is not nice: four grandchildren, two `null` checks, and a map. Why do I go to the grandchildren at all? Because the number from a child is not enough. `best(10)` is 40, but it does not say whether house 10 itself was robbed. If I want to rob 20, I must know the best amount for the left side *without* house 10. The child knows that number: it is its own `skip`. It computes both numbers, returns the larger one, and forgets the other. So let it return both."

### Approach 3: Two numbers per house (recommended)

#### What I say out loud

> "Each call returns two numbers for its subtree: the best amount if this house is robbed, and the best amount if it isn't. If I rob a house, I add the 'not robbed' numbers of both children. If I don't, each child can do what is best for it, so I add the larger number of each. Children come first, each node is visited once, and I need no map."

#### Intuition

Ask what the parent needs to know. If the parent is robbed, it must not add a robbed child. If it is not robbed, it does not care. So for each child it needs the best amount under both conditions:

- `take`: this house **is** robbed;
- `skip`: this house is **not** robbed.

```text
take(node) = value + skip(left) + skip(right)

skip(node) =   larger of take(left)  and skip(left)
             + larger of take(right) and skip(right)
```

These two lines are the whole solution. "Best answers for smaller parts, combined into the best answer for a larger part" is called **dynamic programming**. Here the parts are subtrees, so it is DP on a tree ([[a11-tree-dp|DP on Trees]]).

The word "skip" is easy to misread. `skip(node)` does not say that the children are robbed. It says that they are free. So two or more houses in a row can be left out.

#### Algorithm

1. `takeAndSkip(null)` returns 0 and 0.
2. Get the pairs of both children.
3. Compute `take` and `skip` with the two lines above, and return them.
4. The answer is the larger number of the root's pair.

#### Why it is correct

The promise of a call: `take` is the largest amount of an allowed set in this subtree that contains the node. `skip` is the largest amount of one that does not.

- **Empty tree:** no house, no money. Both numbers are 0.
- **`take`:** a set with the node contains neither child. So its left part is a set of the left subtree without the left child. The best of these is `skip(left)`. The same holds on the right.
- **`skip`:** the node is not in the set, so nothing is forbidden for the children. The best for the left subtree is the larger of its two numbers.
- **The sides do not disturb each other:** there is no link between the left and the right subtree.

An allowed set for the whole tree either contains the root or it does not. So the larger number is the answer.

**The 20-second version to say to the interviewer:**

> "For each node I return two values: the best for its subtree with the node robbed, and with the node not robbed. Robbed means its value plus the 'not robbed' values of both children. Not robbed means the better value of each child, added up. The parent has everything it needs, so each node is visited once. O(n) time, and only the call stack as memory."

#### Dry run

The same tree. The rows are in the order in which the calls finish. Pairs are written as (take, skip).

| House | Left pair | Right pair | `take` | `skip` |
|---|---|---|---|---|
| 15 | (0, 0) | (0, 0) | 15 | 0 |
| 40 | (15, 0) | (0, 0) | 40 + 0 + 0 = 40 | 15 + 0 = 15 |
| 10 | (0, 0) | (40, 15) | 10 + 0 + 15 = 25 | 0 + 40 = 40 |
| 30 | (0, 0) | (0, 0) | 30 | 0 |
| 20 | (25, 40) | (30, 0) | 20 + 40 + 0 = 60 | 40 + 30 = 70 |

The answer is the larger of 60 and 70: 70.

```mermaid title="Each house reports (take, skip) to its parent"
flowchart TD
    A["20: take 60, skip 70"] --> B["10: take 25, skip 40"]
    A --> C["30: take 30, skip 0"]
    B --> D["40: take 40, skip 15"]
    D --> E["15: take 15, skip 0"]
```

House 40 is the right child of 10, and 15 is the left child of 40. Notice what the root does. For `take` it uses only the `skip` numbers, 40 and 0. For `skip` it uses 40 from the left, where house 10 is not robbed, and 30 from the right, where house 30 is. The two sides choose differently. This is what the level rule cannot do.

#### Java code

```java title="Approach 3: two numbers per house (recommended)"
// TreeNode is provided by the judge.
class Solution {
    public int rob(TreeNode root) {
        int[] result = takeAndSkip(root);
        return Math.max(result[0], result[1]);
    }

    /** {best for this subtree if this house is robbed, best if it is left alone}. */
    private static int[] takeAndSkip(TreeNode node) {
        if (node == null) {
            return new int[] {0, 0};
        }
        int[] left = takeAndSkip(node.left);
        int[] right = takeAndSkip(node.right);
        int take = node.val + left[1] + right[1];            // both children must be skipped
        int skip = Math.max(left[0], left[1])                // each child picks its better plan
                + Math.max(right[0], right[1]);
        return new int[] {take, skip};
    }
}
```

#### Time complexity

**O(n) in every case**: one call per node and one per missing child, so 2n + 1 calls, 20,001 for 10^4 houses. Each call does a few additions and comparisons, and creates one small array.

#### Space complexity

**O(h) auxiliary space** for the waiting calls and the pairs in use. For a complete tree with 10^4 houses that is 14 levels. For a chain it is 10^4 calls. I ran chains of 10^4 houses in a fresh JVM 17: they finished with the default stack of 2 MB on my machine, and gave a `StackOverflowError` with 1 MB. So at the limit it depends on the settings.

#### The bridge to the next approach

> "The time is optimal. The only weak point is the depth of the recursion on a very tall tree. The recursion does one thing for me: it makes sure that children are finished before their parent. I can get that order without recursion. If I list the nodes level by level, each child comes after its parent. Read backwards, each child comes before it."

### Alternative: The same two numbers without recursion

#### What I say out loud

> "I collect all nodes level by level and remember the position of each parent. Then I go through the list from the end to the start. When I reach a node, its children have already added their numbers to it. I finish it, and add its numbers to its own parent. The stack stays flat."

#### Intuition

In the recursion a parent collects from its children. Here a child delivers to its parent. The two formulas are the same. They are split into parts, one for each child.

#### Algorithm

1. Put the root into a list. Go through the list, and append the children of each node with the position of their parent.
2. Create the arrays `take` and `skip`, filled with 0.
3. For each position from the last to the first:
   - add the value of the node to `take`;
   - add this node's `skip` to the parent's `take`;
   - add the larger of this node's two numbers to the parent's `skip`.
4. Return the larger number at position 0.

#### Why it is correct

In the list, a child always has a higher position than its parent. So when the loop reaches a node, all its children have been handled. At that moment its `take` holds the `skip` numbers of its children, and its `skip` holds their larger numbers. With its own value added, these are the two formulas of Approach 3.

#### Dry run

The same tree. The list is 20, 10, 30, 40, 15 at the positions 0 to 4.

| Position | House | `take` | `skip` | Added to the parent |
|---|---|---|---|---|
| 4 | 15 | 15 | 0 | house 40: take + 0, skip + 15 |
| 3 | 40 | 40 | 15 | house 10: take + 15, skip + 40 |
| 2 | 30 | 30 | 0 | house 20: take + 0, skip + 30 |
| 1 | 10 | 15 + 10 = 25 | 40 | house 20: take + 40, skip + 40 |
| 0 | 20 | 40 + 20 = 60 | 70 | it is the root |

The answer is 70. The pairs are the same as in Approach 3. Only the order is different.

#### Java code

```java title="Alternative: the same two numbers without recursion"
import java.util.ArrayList;
import java.util.List;

// TreeNode is provided by the judge.
class Solution {
    public int rob(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        List<Integer> parents = new ArrayList<>();
        add(nodes, parents, root, -1);                       // the root has no parent
        for (int i = 0; i < nodes.size(); i++) {             // the lists grow level by level
            add(nodes, parents, nodes.get(i).left, i);
            add(nodes, parents, nodes.get(i).right, i);
        }
        int n = nodes.size();
        int[] take = new int[n];                             // so far: sum of the children's skip
        int[] skip = new int[n];                             // so far: sum of the children's better plan
        for (int i = n - 1; i >= 0; i--) {                   // children come before their parent
            take[i] += nodes.get(i).val;
            int parent = parents.get(i);
            if (parent >= 0) {
                take[parent] += skip[i];
                skip[parent] += Math.max(take[i], skip[i]);
            }
        }
        return Math.max(take[0], skip[0]);
    }

    private static void add(List<TreeNode> nodes, List<Integer> parents, TreeNode node, int parent) {
        if (node != null) {
            nodes.add(node);
            parents.add(parent);
        }
    }
}
```

#### Time complexity

**O(n)**: one loop builds the list, one loop goes back through it, each with constant work per node.

#### Space complexity

**O(n) auxiliary space** for the two lists and two arrays, for every shape. Nothing depends on the stack: a chain of 10^4 houses ran with a stack of 512 KB.

## 5. Comparison table

n = number of houses, h = height of the tree, between about log₂ n and n. Only the map of Approach 2 depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Rob or skip, grandchildren | about n^1.7 on full trees | exponential, about 1.6^n on a chain | O(h) |
| 2. Remember every answer | O(n) | O(n²) if hash codes collide badly | O(n) |
| 3. Two numbers per house | O(n) | O(n) | O(h) |
| Alternative: without recursion | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Rob or skip, grandchildren | Follows the rule directly | Impossible for tall trees | To find the recursion |
| 2. Remember every answer | Two or three extra lines make it linear | Map in memory; `null` checks for grandchildren | If you already have Approach 1 and little time |
| 3. Two numbers per house | Short, linear, no map, no grandchildren | You must state what the two numbers mean | The answer |
| Alternative: without recursion | No depth limit | More code, more memory for balanced trees | Very tall trees |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Describe Approach 1 in words, show one subtree that is solved twice, mention the map, and then go to the pair.

**Is it optimal?** In time, yes. With amounts that are zero or more, a house you never looked at could hold enough money to change the answer. So in the worst case essentially every house must be read: Ω(n). The memory is the call stack.

**When Approach 2 is fine:** if the pair does not come to your mind. It has the same time bound, and the step from Approach 1 is small. Offer the pair afterwards.

**When to stop:** after Approach 3 is traced on a tree where the two sides choose differently. Avoiding the small arrays is possible, for example by packing both numbers into one `long`. It makes the code harder to read and does not change any bound.

## 7. Interview script: code it and test it

### What I say while coding

> "The helper returns an `int[]` with two entries: index 0 is 'robbed', index 1 is 'not robbed'. I write this into a comment, because the order is easy to mix up."

> "`null` gives 0 and 0."

> "I call the left and the right child first. Then I have all I need."

> "`take` is the value plus `left[1]` plus `right[1]`. Index 1, because the children must stay untouched."

> "`skip` is the larger entry of the left pair plus the larger entry of the right pair. Two separate maximums. Each side decides for itself."

> "In the public method I return the larger entry of the root's pair. The root may be robbed or not."

With a small class or a `record` with the fields `take` and `skip`, the indices disappear. I offer that if the interviewer likes readable code.

### Testing out loud

**Normal case, Example 2:** `[3, 4, 5, 1, 3, null, 1]`. The leaves give (1, 0), (3, 0) and (1, 0). House 4: take 4, skip 1 + 3 = 4. House 5: take 5, skip 1. The root: take 3 + 4 + 1 = 8, skip 4 + 5 = 9. The answer is 9. Correct.

**One house, `[5]`:** the pair is (5, 0). The answer is 5. Correct.

**All zero, `[0, 0, 0]`:** all pairs are (0, 0). The answer is 0. Correct.

**A rich root, `[9, 2, 3]`:** the children give (2, 0) and (3, 0). The root: take 9, skip 5. The answer is 9. Correct.

**Two in a row left out, `[9, 1, null, 1, null, 9]`:** from the bottom: (9, 0). Then the lower 1: take 1, skip 9. The upper 1: take 1 + 9 = 10, skip 9. The root: take 9 + 9 = 18, skip 10. The answer is 18. The step that matters is the `skip` of the upper 1: it uses the 9 of a child that is not robbed either. Correct.

**Neighbouring levels:** the dry run, 70. Correct.

**The largest chain:** 10^4 houses worth 10^4 each. Every second one can be taken: 5000 · 10^4 = 5 × 10^7. That fits into an `int`. My tests run this for chains in all directions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3–4 min | Who is linked to whom; zeros; houses in a row |
| Break the level rule | 2 min | One small tree with 60 instead of 70 |
| Recursion in words | 4 min | Rob or skip, and the subtree that is solved twice |
| The pair | 5 min | What does the parent need? Write the two formulas |
| Code | 5 min | About ten lines |
| Trace | 5 min | The tree from the start, then one house |
| Challenges and follow-ups | the rest, about 20 min | Growth of the naive version, depth, which houses |

**Where the time should go:** the two formulas. Write them in words before you write code. If someone reads them and agrees, the rest is typing.

**If you get stuck:**

1. Solve the row of houses first, where each house has only one neighbour on each side. Rob or skip works there too.
2. Write Approach 1 and draw its calls for four or five houses. You will see the repeated ones.
3. Add the map. You then have a correct and fast solution.
4. To find the pair, ask: "why was the number from my child not enough?"

## 9. Interviewer challenges

### About correctness

#### Why can't you always take the richest house that is still allowed?

**What they are testing:** whether you can break a greedy idea quickly.

**How to reason:** find a rich house whose neighbours are worth more together.

**What I say:** "Take a root with 5 and two children with 4 each. The greedy rule takes the 5, and then both children are blocked. The result is 5, but the children give 8. One choice can block up to three neighbours, so its own value does not say enough."

**Nuance:** on both official examples, and also on my own tree with 70, this greedy rule gives the right answer. A rule that passes the examples is not proved.

#### Could you treat each level as one house and solve the row of levels?

**What they are testing:** whether you see exactly what is wrong with levels, not only that alternating fails.

**How to reason:** the row version may leave out two levels in a row. Is that enough freedom?

**What I say:** "That is better than strict alternation, but it still takes or leaves a whole level. In my tree the level sums are 20, 40, 40, 15, and the best allowed choice is 60. The real answer needs 30 from level 2 and 40 from level 3, but not the 10 from level 2. The rule is about links, not about levels."

**Nuance:** for a chain, each level has one house. There the idea is right, and the problem becomes [[nc-house-robber|House Robber]].

#### In `skip`, why the larger of both numbers? Why not add what the children give when they are robbed?

**What they are testing:** the most common bug in this solution.

**How to reason:** find a tree in which two linked houses are both left out.

**What I say:** "Leaving a house alone gives its children freedom, not a duty. In the chain 9, 1, 1, 9 the best is to take both nines and leave both ones. If `skip` always used the children's `take`, the result would be 10 instead of 18."

**Nuance:** both official examples still give the right answer with that bug. The chain 9, 1, 1, 9 is a good test to keep in mind.

### About complexity

#### How slow is the plain recursion? Is it 2^n?

**What they are testing:** whether you can count calls.

**How to reason:** count how often a node is reached: from its parent and from its grandparent.

**What I say:** "A node at depth d is solved as often as the Fibonacci number there. So on a chain it grows by a factor of about 1.6 per house. 35 houses already take 78 million calls. On a balanced tree the depth is only about log n, and the total is about n to the power 1.7. So a test with a balanced tree would not reveal the problem, but a chain would."

**Nuance:** O(2^n) is a correct upper bound, but not a tight one.

#### Is this dynamic programming? I see no table.

**What they are testing:** whether you know the idea behind the name.

**How to reason:** what are the subproblems, how many are there, and in which order are they solved?

**What I say:** "Yes. There are 2n subproblems: each node, robbed or not. Each one is computed once from smaller ones. The tree itself gives the order, children before parents. I don't need a table, because each result is used only by the parent, right after it is computed."

**Nuance:** Approach 2 is DP as well. It starts from the root and needs the map because two callers ask for the same result.

## 10. Follow-up questions the interviewer might ask

**"Which houses are robbed?"**
Keep the pair of every node. Then walk down from the root. At a node that may be robbed, rob it if `take` is larger than `skip`. If it is robbed, its children may not be. O(n) time and O(n) memory.

**"A house can have any number of children."**
`take` = value + the sum of all `skip` numbers of the children. `skip` = the sum of the larger numbers. Each child is used once by its parent, so it stays O(n) time.

**"The amounts change, and I ask again after each change."**
Store the pair of each node and a link to its parent. A change affects only the nodes on the way up to the root: O(h) per change. For very tall trees there are advanced methods with O(log² n) or O(log n) per change, which are beyond a normal interview.

**"Two robbed houses must have at least two houses between them."**
The parent now needs more: whether the child is robbed, or one of the child's children is robbed, or neither. That gives three numbers per node instead of two. O(n) time, O(h) stack.

**"Count the number of best sets."**
Return a count next to each amount. Multiply the counts of the two sides. If two cases give the same amount, add their counts. O(n) time. The counts can become very large, so ask for a remainder or use `BigInteger`.

**"Choose links instead of houses: as many as possible, and no two may share a house."**
That is a matching. Again there are two numbers per node: the node is used by a link to a child, or it is still free. O(n) time. See [[cses-tree-matching|Tree Matching]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking every second level.** It gives 7 and 9 for the examples, which is right, and 60 instead of 70 for the tree of the dry run.
- **Taking the richest house first.** `[5, 4, 4]` gives 5 instead of 8.
- **Believing that a balanced test proves the speed.** The plain recursion handles 10^4 houses in a complete tree with 6.7 million calls, and fails on a chain of 100.
- **Returning one number and guessing the rest.** The best amount of a child does not say whether the child was robbed.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] `skip = left[0] + right[0]`
> This forces both children to be robbed. `[9, 1, null, 1, null, 9]` gives 10 instead of 18, and the dry-run tree gives 60 instead of 70. Both official examples still come out right.

> [!MISTAKE] The wrong index in `take`
> With `left[0] + right[0]` in `take`, linked houses are robbed together. Example 1 gives 12 instead of 7.

- **Returning only `take` of the root:** Example 2 gives 8 instead of 9.
- **`node.val` as the key of the map:** in the chain 1, 2, 1, 2 the result of the lower 1 is used for the upper 1 too. The answer is 3 instead of 4.
- **Testing the map with "value greater than 0":** results that are 0 are computed again and again. A chain of 30 empty houses needed 7,049,153 calls, as many as without a map. With the correct check it needs 119.
- **Forgetting `null` before asking for grandchildren:** `node.left.left` throws a `NullPointerException` if there is no left child.

## 12. Pattern recognition

**The pattern:** DP on a tree. Each node returns one number for each state that its parent has to distinguish.

**Signals in the problem statement:**

- Choose nodes of a tree so that a sum is as large or as small as possible.
- The rule concerns only direct neighbours, parent and child.
- A recursion with one result per node has to look past the children.

**Related problems in this list:**

- [[nc-house-robber|House Robber]]: the same rule on a row of houses. A chain is exactly that.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: a call that reports two facts, height and balance.
- [[nc-diameter-of-binary-tree|Diameter of Binary Tree]]: one value for the parent, another one for the answer.
- [[cses-tree-matching|Tree Matching]]: two states per node, with links chosen instead of nodes.

**Takeaway:** if the result of a child is not enough for its parent, do not look at the grandchildren. Let the child return more.

## 13. 60-second revision card

**Key insight:** the parent must know the best amount of each child's subtree with and without the child. Return both.

**Invariant:** a call returns (best with this house robbed, best with this house left alone) for its subtree.

**Complexity:** O(n) time, O(h) stack. The plain recursion is exponential on a chain, about 1.6^n.

**Code skeleton:**

```java title="House Robber III: take and skip"
class Solution {
    public int rob(TreeNode root) {
        int[] r = pair(root);
        return Math.max(r[0], r[1]);
    }

    static int[] pair(TreeNode node) {              // {robbed, left alone}
        if (node == null) return new int[2];
        int[] a = pair(node.left);
        int[] b = pair(node.right);
        int take = node.val + a[1] + b[1];
        int skip = Math.max(a[0], a[1]) + Math.max(b[0], b[1]);
        return new int[] {take, skip};
    }
}
```

**Main traps:**

- `take` uses the children's `skip`. `skip` uses the larger number of each child.
- Levels do not matter, links do.
- Take the larger number at the root.
- In a map, use the node as the key, and check for `null`, not for 0.

**What to say in one breath:** "For every house I return the best amount for its subtree with the house robbed and without it. Robbed is its value plus the children's 'without' numbers. Without is the better number of each child. Children first, one visit per node: O(n) time, O(h) stack."
