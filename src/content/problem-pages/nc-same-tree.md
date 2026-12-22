---
problemId: nc-same-tree
title: Same Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/same-tree/
difficulty: easy
patterns: [trees, recursion, dfs, bfs]
relatedLessons: [a6-binary-trees, a6-serialization, a6-dfs, a6-bfs, a1-recursion]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get the roots of two **binary trees**, `p` and `q`. Every node holds a value and has up to two children, a left one and a right one. Return `true` if the two trees are the same, and `false` otherwise.

Two trees are the same if both of these are true:

- They have the same shape: where one tree has a node, the other one has a node too.
- Nodes in the same place have the same value.

Trees are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `p = [1, 2, 3]`, `q = [1, 2, 3]`
- Output: `true`

**Example 2**

- Input: `p = [1, 2]`, `q = [1, null, 2]`
- Output: `false`
- Why: both trees have a 1 at the top and a 2 below it. But in `p` the 2 is a left child, and in `q` it is a right child.

```text
p:   1          q:   1
    /                 \
   2                   2
```

**Example 3**

- Input: `p = [1, 2, 1]`, `q = [1, 1, 2]`
- Output: `false`
- Why: the shape is the same, but the values 2 and 1 are in exchanged places.

**What the problem statement guarantees**

- Each tree has between 0 and 100 nodes. So one of them, or both, can be empty.
- Every value is between −10^4 and 10^4.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Most first versions either crash on a missing child or say "same" for two trees with different shapes. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw two trees that hold the same numbers but are not the same. Draw at least two different pairs.
3. Put one finger on the root of each tree. Say what you check, and where your fingers go next.
4. Write down everything that can happen when one finger, or both, point to an empty place.
5. Write the code and trace it on your pairs.

> [!HINT] Hint 1: a small nudge
> Suppose that the two roots hold the same value. What exactly is still left to check? How many smaller questions is that?

> [!HINT] Hint 2: the kind of tool you need
> The smaller questions are the same question again: are these two trees the same? So a method with two parameters can call itself for the two left sides and for the two right sides.

> [!HINT] Hint 3: almost the whole plan
> Start with the empty places. Both empty: `true`. Only one of them empty: `false`. After that, both nodes exist, and you may read their values. If the values are different, return `false`. Otherwise the answer is "left sides are the same" and "right sides are the same".

**Check yourself before revealing the walkthrough**

- [ ] My code returns `false` for Example 2, where only the shape is different
- [ ] It returns `true` for two empty trees, and `false` for one empty tree and one node
- [ ] It never reads the value of a missing node
- [ ] I can say how many nodes it visits when one tree has 3 nodes and the other one has 100

## 3. Interview script: understand the problem (≈2 min)

**Me:** I compare two binary trees. When do they count as the same? Is it enough that they contain the same values?

**Interviewer:** No. The structure has to be the same too.

**Me:** So left and right matter. A 1 with a left child 2 is not the same as a 1 with a right child 2.

**Interviewer:** Correct.

**Me:** And I compare the contents, not the objects? Two trees that were built separately can be the same?

**Interviewer:** Yes. Compare the values.

**Me:** Can a tree be empty?

**Interviewer:** Both can have 0 to 100 nodes.

**Me:** Then I'd say that two empty trees are the same, and an empty tree is different from any tree with a node. Is that what you expect?

**Interviewer:** Yes.

**Me:** Can values repeat inside one tree?

**Interviewer:** Yes, they can.

**Me:** Then I can't look a node up by its value. I have to compare place by place. Let me do one by hand that is meant to be difficult.

```text
p:     5            q:     5
      / \                 / \
     3   8               3   8
    /                     \
   1                       1
```

**Me:** That is `p = [5, 3, 8, 1]` and `q = [5, 3, 8, null, 1]`. The 5s agree, the 3s agree. Now the left child of 3: `p` has a 1, `q` has nothing. So the answer is `false`, and I don't have to look at the 8 any more.

**Interviewer:** And if you had listed the values in both trees, level by level?

**Me:** Both lists would be 5, 3, 8, 1. So a list of values is not enough. The empty places carry information.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes in each tree | Both can be empty, and they can have different sizes. Speed is no issue, and calls inside calls go at most about 100 deep. |
| Values from −10^4 to 10^4 | Numbers have one to five digits and may have a minus sign. This matters if I write them into a text. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The shape has to be the same | Empty places must be compared too. |
| Values are compared, not objects | `p == q` for two references is not the answer. |
| Two empty trees are the same | The smallest case returns `true`. |
| Values may repeat | Only the place identifies a node. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both inputs are real trees without loops | A loop would make the comparison run for ever. |
| The trees must not be changed | Comparing should have no side effects. |
| `p` and `q` may be the same object | Then the answer is `true`, and the normal code gives it. |

### Edge cases I will keep in mind

- Both trees empty, and only one empty.
- One node each, with equal and with different values.
- The same values in a different shape: `[1, 2]` and `[1, null, 2]`.
- One tree is the upper part of the other: `[1, 2, 3]` and `[1, 2, 3, 4]`.
- The only difference is in the last node.
- Two chains of 100 nodes.

## 4. Think out loud: from first idea to best solution

> "I know how to compare two texts. So my first idea is to write both trees down as text. I have to be careful that different trees never give the same text. Then I drop the texts and compare the trees directly, place by place, which can stop at the first difference. At the end I do the same without calls inside calls, for very deep trees."

### Approach 1: Write both trees as text and compare the texts

#### What I say out loud

> "I walk through each tree in a fixed order and write down what I see. If the two texts are equal, the trees are the same. This is only right if the text describes the tree completely. So I also write a sign for each missing child, and I put a separator after each number."

#### Intuition

Writing a tree as text is called **serialization**. (See [[a6-serialization|Tree Serialization]].) I write the node first, then its left side, then its right side. This order is called **preorder**.

The text must keep everything that matters. Two details are easy to forget.

**First detail: the empty places.** Look at what happens if only the values are written:

```text
p:     5            q:     5
      / \                 / \
     3   8               3   8
    /                     \
   1                       1

values only:       5,3,1,8,              5,3,1,8,          equal!
with # for empty:  5,3,1,#,#,#,8,#,#,    5,3,#,1,#,#,8,#,#,
```

The values come in the same order, although the trees are different. With `#` for each missing child, the texts differ in the third entry. That entry is the left child of 3: a node in `p`, and an empty place in `q`.

**Second detail: the separator.** Without the comma, the digits of neighbouring numbers run together:

```text
p = [1, 23]    1 with the left child 23     without commas:  123###
q = [12, 3]    12 with the left child 3     without commas:  123###

                                            with commas:     1,23,#,#,#,
                                                             12,3,#,#,#,
```

Notice that both mistakes give `true` for different trees. They never give `false` for equal trees. So a test with equal trees cannot find them.

#### Algorithm

1. `write(node)`: for a missing node, append `#,`.
2. Otherwise append the value and a comma, then write the left side, then the right side.
3. Do this for both trees. Return whether the two texts are equal.

What does a call of `write(node)` promise? It appends the complete description of the tree that starts at `node`, and nothing else. For `null` that is one `#`. For any other node, it relies on the same promise for the two smaller trees below. That is allowed, because every call works on a smaller tree, down to the empty one.

#### Why it is correct

- **Same trees give the same text,** because the method takes the same steps in both.
- **The same text means the same trees.** The tree can be read back from the text. The commas say where each entry ends. The first entry is the root, or `#` for an empty tree. After a value comes the complete left side. It is complete at the moment when every value in it has got both of its children. Then the right side follows. At no point is there a choice, so only one tree fits the text.

#### Dry run

`p = [5, 3, 8, 1]` and `q = [5, 3, 8, null, 1]`. One row per call of `write`:

| Call | `p`: at | Text of `p` | `q`: at | Text of `q` |
|---|---|---|---|---|
| 1 | 5 | `5,` | 5 | `5,` |
| 2 | 3 | `5,3,` | 3 | `5,3,` |
| 3 | 1 | `5,3,1,` | empty | `5,3,#,` |
| 4 | empty | `5,3,1,#,` | 1 | `5,3,#,1,` |
| 5 | empty | `5,3,1,#,#,` | empty | `5,3,#,1,#,` |
| 6 | empty | `5,3,1,#,#,#,` | empty | `5,3,#,1,#,#,` |
| 7 | 8 | `5,3,1,#,#,#,8,` | 8 | `5,3,#,1,#,#,8,` |
| 8 | empty | `5,3,1,#,#,#,8,#,` | empty | `5,3,#,1,#,#,8,#,` |
| 9 | empty | `5,3,1,#,#,#,8,#,#,` | empty | `5,3,#,1,#,#,8,#,#,` |

The texts are different, so the result is `false`. The code writes the whole text of `p` before it starts with `q`. The table shows them side by side, to make the difference in call 3 visible.

#### Java code

```java title="Approach 1: write both trees as text and compare"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public boolean isSameTree(TreeNode p, TreeNode q) {
        return textOf(p).equals(textOf(q));
    }

    private static String textOf(TreeNode root) {
        StringBuilder out = new StringBuilder();
        write(root, out);
        return out.toString();
    }

    /** Appends the tree: the node first, then its left side, then its right side. */
    private static void write(TreeNode node, StringBuilder out) {
        if (node == null) {
            out.append("#,");                    // the marker: no node here
            return;
        }
        out.append(node.val).append(',');        // the comma ends the number
        write(node.left, out);
        write(node.right, out);
    }
}
```

#### Time complexity

**O(n + m)**, where n and m are the numbers of nodes in `p` and `q`. A tree with n nodes has n + 1 missing children, so `write` runs 2n + 1 times for it. Each call appends at most 7 characters: a minus sign, five digits and a comma. Appending to a `StringBuilder` takes constant time per character, spread over all characters. Comparing the texts takes one pass.

It matters that all calls append to one `StringBuilder`. Building a new `String` in every call would copy the lower parts again on every level.

#### Space complexity

**O(n + m) auxiliary space** for the two texts. A tree with 100 nodes that all hold −10000 gives 902 characters. In addition, the open calls need O(h), where h is the **height**, the number of nodes on the longest way down.

#### The bridge to the next approach

> "In the example, the trees differ at the third place. But I wrote both texts to the end before I compared anything. And I turned numbers into text, which gave me two new ways to make mistakes. Why don't I compare while I walk? If I stand in the same place in both trees, I can compare the two nodes directly. Then I need no text, no separators, and I can stop at the first difference."

### Approach 2: Walk through both trees together (recommended)

#### What I say out loud

> "My method gets two nodes that are in the same place in both trees. First the empty places: both empty is fine, only one empty is a difference. Then the values. If they agree, the two left sides must be the same, and the two right sides must be the same. That is the same question again, so the method calls itself."

#### Intuition

`isSameTree(p, q)` promises to answer one question: are the trees that start at `p` and at `q` the same? A method that calls itself for smaller parts is **[[a1-recursion|recursive]]**. The parts here are pairs of trees:

```text
same( 5, 5 )?   =   5 == 5
      / \  / \
     A  B  C  D     and   same( A, C )     both left sides
                    and   same( B, D )     both right sides
```

I may rely on the answers for A, C and B, D because these trees are smaller. The pairs get smaller with every call, until one of the two trees is empty. There, the answer is known without another call.

There are four situations for two places, and the order of the checks matters:

| `p` | `q` | Answer |
|---|---|---|
| empty | empty | `true` |
| empty | node | `false` |
| node | empty | `false` |
| node | node | compare the values, then ask for both sides |

Only in the last row may the code read `p.val` and `q.val`. So the checks for empty places have to come first.

#### Algorithm

1. If both nodes are `null`, return `true`.
2. If only one of them is `null`, return `false`.
3. If the values are different, return `false`.
4. Return whether the left sides are the same and the right sides are the same.

#### Why it is correct

- **An empty place in at least one tree:** steps 1 and 2 give the answer by definition.
- **Two nodes:** the trees are the same exactly when the values agree, the left subtrees are the same, and the right subtrees are the same. The method checks these three things and nothing else.
- **It ends,** because every call goes one level down in both trees.
- **Stopping early is safe.** Java's `&&` does not evaluate its right side when the left side is `false`. One difference is enough for the answer `false`, wherever it is.

**The 20-second version to say to the interviewer:**

> "I compare two places at a time. Both empty: same. One empty: different. Two nodes: the values must agree, and the left sides and the right sides must be the same. The calls work on smaller trees, so I can rely on them. I visit each pair of places at most once and stop at the first difference. That is O(min(n, m)) time, and the memory is the depth of the calls."

#### Dry run

`p = [5, 3, 8, 1]` and `q = [5, 3, 8, null, 1]`.

| Call | Both empty? | One empty? | Values equal? | What happens |
|---|---|---|---|---|
| (5, 5) | no | no | yes | asks for the left sides |
| (3, 3) | no | no | yes | asks for the left sides |
| (1, empty) | no | yes | not read | returns `false` |
| back in (3, 3) | | | | left is `false`, so the right sides are skipped: returns `false` |
| back in (5, 5) | | | | the same: returns `false` |

Three calls were enough. The picture shows the pairs. The pairs with a dotted arrow were never compared, because the left side had already decided the answer:

```mermaid title="Pairs of places compared by Approach 2"
flowchart TD
    A["(5, 5): values equal"] --> B["(3, 3): values equal"]
    A -.-> C["(8, 8): never compared"]
    B --> D["(1, empty): false"]
    B -.-> E["(empty, 1): never compared"]
```

Now two equal trees, `[1, 2, 3]` twice. Here nothing can be skipped, because only the last pair can complete the answer `true`:

```text
(1, 1)  equal, go on
  (2, 2)  equal, go on
    (empty, empty)  true
    (empty, empty)  true
  (2, 2)  returns true
  (3, 3)  equal, go on
    (empty, empty)  true
    (empty, empty)  true
  (3, 3)  returns true
(1, 1)  returns true
```

Notice that a `true` for the left side is not an answer yet. The right side is still open.

#### Java code

```java title="Approach 2: walk through both trees together (recommended)"
// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public boolean isSameTree(TreeNode p, TreeNode q) {
        if (p == null && q == null) {
            return true;                         // both trees end here
        }
        if (p == null || q == null) {
            return false;                        // only one of them ends here
        }
        return p.val == q.val
                && isSameTree(p.left, q.left)
                && isSameTree(p.right, q.right);
    }
}
```

#### Time complexity

**O(min(n, m))** in the worst case. The method goes further down only if both places hold a node. The smaller tree has min(n, m) nodes, so there are at most that many pairs of nodes. Each pair makes at most two more calls. That gives at most 2 · min(n, m) + 1 calls: 201 for two trees with 100 nodes.

If the trees differ early, it is much less. If one tree has 3 nodes and the other one 100, there are at most 7 calls.

#### Space complexity

**O(h) auxiliary space** for the open calls, where h is the smaller of the two heights, for the same reason. If all levels are full, h is about log₂ n: 7 for 100 nodes. If both trees are the same chain, where every node has one child, h = n = 100. The tests run chains of 100 nodes to the left, to the right and in a zigzag.

#### The bridge to the next approach

> "For 100 nodes this is what I'd write. The only limit is the depth: if both trees were chains with a million nodes, the calls would fill the call stack. The open calls only remember which pairs still have to be compared. I can store these pairs in a queue myself. The new difficulty is that a queue in Java doesn't like `null`, and my empty places are `null`."

### Approach 3: Compare pairs from a queue (for very deep trees)

#### What I say out loud

> "I keep a queue of pairs that still need their children compared. Before a pair goes in, I compare it: both empty is fine and needs no entry, one empty or different values is a `false`. So the queue only holds pairs of real nodes with equal values."

#### Intuition

A **[[a5-queue|queue]]** is a waiting line: first in, first out. With a queue, the trees are compared level by level. That is **[[a6-bfs|breadth-first search]]** on two trees at once.

I put the two nodes of a pair into the queue one after the other and take them out in the same way. So the first of two is always from `p`, and the second one from `q`.

The important choice is *when* to compare. `ArrayDeque`, the usual queue in Java, throws a `NullPointerException` when you add `null`. If I compare before I add, empty places never get into the queue.

```text
queue: (3, 3) (8, 8)          take (3, 3), compare its children:

   left children:   1 and empty    ->  different, return false
```

#### Algorithm

1. `addPair(a, b)`: both `null`: return `true`. One `null`, or different values: return `false`. Otherwise add both to the queue and return `true`.
2. Call `addPair` for the two roots. If it says `false`, return `false`.
3. While the queue is not empty: take out a pair. Call `addPair` for the two left children and for the two right children. If one of them says `false`, return `false`.
4. Return `true`.

#### Why it is correct

The invariant, true before every round of the loop: all places compared so far agree, and every place that was not compared yet is below a pair in the queue.

- At the start, the roots were compared, and everything else is below them.
- One round compares the children of a pair. If they exist and agree, they go into the queue, so the places below them are still covered.
- If the queue is empty, no place is left. So all places agree, and the trees are the same.
- A `false` is only returned when a real difference was found.

#### Dry run

The same two trees.

| Taken pair | Compared | Result | Queue afterwards |
|---|---|---|---|
| | (5, 5) | equal, added | (5, 5) |
| (5, 5) | left: (3, 3) | equal, added | (3, 3) |
| | right: (8, 8) | equal, added | (3, 3) (8, 8) |
| (3, 3) | left: (1, empty) | different | (8, 8) |

It returns `false`. The pair (8, 8) was compared here before the 1, but not in Approach 2. The order is different: level by level, not one side first. Both orders find a difference if there is one.

#### Java code

```java title="Approach 3: compare pairs from a queue"
import java.util.ArrayDeque;
import java.util.Queue;

// TreeNode is provided by the judge: int val, TreeNode left, TreeNode right.
class Solution {
    public boolean isSameTree(TreeNode p, TreeNode q) {
        Queue<TreeNode> queue = new ArrayDeque<>();   // pairs: a node of p, then its partner in q
        if (!addPair(queue, p, q)) {
            return false;
        }
        while (!queue.isEmpty()) {
            TreeNode a = queue.remove();
            TreeNode b = queue.remove();
            if (!addPair(queue, a.left, b.left) || !addPair(queue, a.right, b.right)) {
                return false;
            }
        }
        return true;
    }

    /** Compares two positions. False if they differ. Queues them if both hold a node. */
    private static boolean addPair(Queue<TreeNode> queue, TreeNode a, TreeNode b) {
        if (a == null && b == null) {
            return true;                         // equal, and nothing below to look at
        }
        if (a == null || b == null || a.val != b.val) {
            return false;
        }
        queue.add(a);
        queue.add(b);
        return true;
    }
}
```

#### Time complexity

**O(min(n, m))** in the worst case. Each pair of nodes enters the queue at most once, and `addPair` runs at most 2 · min(n, m) + 1 times, like the calls in Approach 2.

#### Space complexity

**O(w) auxiliary space**, where w is the largest number of nodes on one level of the smaller tree.

- For two equal chains, the queue never holds more than 1 pair.
- For two equal trees with 100 nodes and filled levels, an instrumented run had at most 50 pairs in the queue.

A test with two left chains of a million nodes is outside the limits, but it shows the use. With Java's default settings on my machine, Approach 2 ended in a `StackOverflowError`. Approach 3 returned `true`.

## 5. Comparison table

n and m = numbers of nodes in the two trees, h = the smaller height, w = the largest level of the smaller tree. For Approach 1, h is the larger height. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Write both trees as text and compare | O(n + m) | O(n + m) | O(n + m) |
| 2. Walk through both trees together | O(min(n, m)) | O(min(n, m)) | O(h) calls |
| 3. Compare pairs from a queue | O(min(n, m)) | O(min(n, m)) | O(w) in the heap |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Write both trees as text and compare | The text can be stored, sent, or used as a key | Always reads everything; markers and separators can be forgotten | One tree has to be compared with many others |
| 2. Walk through both trees together | Shortest; stops at the first difference | Calls as deep as the trees | The answer |
| 3. Compare pairs from a queue | Works at any depth | More code; care with `null` | Trees can be very deep |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is the definition of "the same tree" written as code.

**Is it optimal?** Yes. If the trees are the same, a correct solution has to look at essentially every node of both: a different value could be in any place that it skips. So Ω(n) is needed in the worst case. If they are different, Approach 2 stops at the first difference in its order.

**When Approach 1 is better:** if you have one tree and a thousand candidates, or if the trees are on different machines. A text can be computed once and used again.

**When to stop:** after a trace with a missing child. This problem is often a part of a larger one, for example "is one tree a part of another?". So keep time for that.

## 7. Interview script: code it and test it

### What I say while coding

> "Two parameters: the nodes in the same place in both trees."

> "First, both `null`: true. Then, if one of them is `null`: false. When I get to this second line, I already know that they are not both `null`. So `||` is enough."

> "From here on, both nodes exist, and I can read the values."

> "Values equal, and left sides the same, and right sides the same. I compare the values first, because that is cheap and can save the two calls."

The first two checks can be combined: `if (p == null || q == null) return p == q;`. If at least one is `null`, the comparison `p == q` is true only when both are. It is shorter, but explain it, because `==` on references looks like a mistake at first.

### Testing out loud

**Normal case, different:** `[5, 3, 8, 1]` and `[5, 3, 8, null, 1]`. 5 and 5 agree, 3 and 3 agree, then 1 against empty: `false`. Correct.

**Normal case, same:** `[1, 2, 3]` twice. All three pairs agree, and all four pairs of empty places give `true`. Result `true`. Correct.

**Both empty:** the first line returns `true`. **Only one empty:** the first line does not apply, the second returns `false`. Correct.

**One node each:** `[7]` and `[7]`: the values agree, and the empty sides agree: `true`. `[7]` and `[-7]`: the values differ: `false`. Correct.

**Same values, different shape:** `[1, 2]` and `[1, null, 2]`. 1 and 1 agree. Left: 2 against empty: `false`. Correct.

**One tree goes on:** `[1, 2, 3]` and `[1, 2, 3, 4]`. 1 and 1 agree, 2 and 2 agree. Left of the 2: empty against 4: `false`. Correct.

**Difference in the last node:** `[1, 2, 3, 4, 5, 6, 7]` and `[1, 2, 3, 4, 5, 6, 8]`. All pairs agree until (7, 8), the last pair of nodes: `false`. Correct.

**Chains of 100 nodes:** if they are equal, there are 201 calls and the answer is `true`. If only the value at the bottom differs, the call at depth 100 returns `false`, and every call above it passes that on. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Shape and values, empty trees, contents instead of objects |
| Example | 2 min | Two trees with the same values and different shapes |
| Say the idea | 2–3 min | Text in one sentence, then the four situations |
| Code | 3 min | Approach 2 |
| Trace | 4 min | A missing child, both empty, equal trees |
| Deep trees | 4 min | The queue of pairs, in words |
| Follow-ups | the rest, about 27 min | Mirror images, one tree inside another |

**Where the time should go:** into the four situations with empty places. Write them down as a small table before you code. The rest of the method is one line.

**If you get stuck:**

1. Forget the values. Write a method that only checks whether two trees have the same shape.
2. Then add the comparison of the values in the one place where both nodes exist.
3. If the calls confuse you, write Approach 1. It handles one tree at a time. Say that you know it reads more than necessary.

## 9. Interviewer challenges

### About correctness

#### Why do you check for `null` before you compare the values?

**What they are testing:** whether the order of your lines is a decision or an accident.

**How to reason:** ask for each line what has to be true before it may run.

**What I say:** "`p.val` is only allowed if `p` is not `null`. If I compare the values first, even Example 1 fails: below the leaves, both places are empty, and `p.val` throws a `NullPointerException`. The two checks at the top make sure that both nodes exist from the third line on."

**Nuance:** checking `p.left != null` before each call also works, but it needs four checks instead of two. It is easier to let the call handle an empty place.

#### Two trees with the same preorder list of values: are they the same?

**What they are testing:** whether you know what a list of values leaves out.

**How to reason:** look for the smallest pair of different trees with equal lists.

**What I say:** "No. `[1, 2]` and `[1, null, 2]` both give 1, 2. The list doesn't say on which side the 2 is. If I also write a marker for each missing child, the preorder list is unique."

**Nuance:** the order matters as well. Inorder (left side, node, right side) is not unique even with markers. The trees `[1, 2]` and `[2, null, 1]` both give `#, 2, #, 1, #`.

#### Can you compare hash values of the trees instead?

**What they are testing:** whether you know what equal hashes prove.

**How to reason:** there are far more trees than hash values.

**What I say:** "As a quick first test, yes. If the hashes are different, the trees are different. If they are equal, the trees are very probably the same, but it is not proven. So I'd compare the nodes afterwards. For a single comparison it gains nothing, because computing the hash already visits every node."

**Nuance:** it pays off if the hashes are stored in the nodes. Then two large trees can be compared from the top, and only the parts with different hashes are opened. Version control systems compare directories in this way.

### About complexity

#### What is the running time if one tree is much larger?

**What they are testing:** whether you look at the code or repeat "O(n)".

**How to reason:** when does the method go one level down?

**What I say:** "Only when both places hold a node. So the number of pairs is limited by the smaller tree. That gives O(min(n, m)). The text version reads both trees completely, so it needs O(n + m)."

**Nuance:** a check of the sizes at the start would need a count, and that is a full walk through both trees. It makes the code slower, unless the sizes are already known.

## 10. Follow-up questions the interviewer might ask

**"Are the two trees mirror images of each other?"**
The same method with exchanged sides: compare `p.left` with `q.right`, and `p.right` with `q.left`. O(min(n, m)) time, O(h) memory. Calling it with the two children of one root tells whether a tree is symmetric.

**"Is `q` a part of `p`, somewhere inside?"**
Call this method for every node of `p` as a possible start. That is O(n · m) in the worst case, and there are faster ways. See [[nc-subtree-of-another-tree|Subtree of Another Tree]].

**"Two trees also count as the same if some left and right children are exchanged."**
If all values in a tree are different, look at which child of `q` has the same value as `p.left`, and continue with that one. This is still O(min(n, m)) time. If values can repeat, both ways have to be tried, or each subtree gets a canonical name that ignores the order of its children.

**"Return the first place where they differ."**
Return the way to that place, for example "LLR", or `null` if there is no difference. Build the way as you go down. O(min(n, m)) time and O(h) extra memory for the way.

**"Compare one tree with 10^5 stored trees."**
Write each stored tree as text once and put the texts into a hash set. A question then costs the time to write one tree, O(n), plus one expected O(n) lookup, assuming that hash codes spread well. The memory is the total size of all texts.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing only the values,** as a list, a set or a sum. Example 2 has equal lists and different shapes.
- **Comparing the references.** `p == q` asks whether both variables lead to the same object. Two separate trees `[1, 2, 3]` give `false`.
- **Believing that a found match ends the search.** In this problem, one difference decides, not one match. A `true` from the left side only means "go on".

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] `||` instead of `&&` between the two sides
> Then one equal side is enough. `[1, 2, 3]` and `[1, 2, 4]` give `true`. Examples 1, 2 and 3 all still pass.

> [!MISTAKE] Ignoring the result of the first call
> `isSameTree(p.left, q.left); return isSameTree(p.right, q.right);` throws away the answer for the left side. `[1, 2, 3]` and `[1, 4, 3]` give `true`.

- **Returning `true` when only one place is empty,** with `if (p == null || q == null) return true;`: Example 2 gives `true`.
- **Reading the values before the check for `null`:** a `NullPointerException` for Example 1.
- **Text without markers:** Example 2 gives `true`, because both texts are `1,2,`.
- **Text without separators:** `[1, 23]` and `[12, 3]` give `true`, because both texts are `123###`.
- **Comparing two `StringBuilder` objects with `equals`:** this compares the objects, not the characters. The result is `false` even for two equal trees. Call `toString()` first.
- **Adding missing children to an `ArrayDeque`:** it throws a `NullPointerException`. A `LinkedList` accepts `null`, but then every taken element needs a check.

## 12. Pattern recognition

**The pattern:** walk through two trees at the same time. The method has two parameters, one for each tree, and both always stand in the same place.

**Signals in the problem statement:**

- Two trees, and a question that compares them or combines them.
- "Same structure", "mirror", "identical".
- The answer is yes or no, and one counterexample decides.

**Related problems in this list:**

- [[nc-subtree-of-another-tree|Subtree of Another Tree]]: uses this method as its inner step.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the same recursion with one tree and a number as the result.
- [[nc-serialize-deserialize-tree|Serialize and Deserialize Binary Tree]]: Approach 1 in detail, and the way back.
- [[cses-tree-isomorphism-i|Tree Isomorphism I]]: the comparison when the order of the children does not count.

**Takeaway:** with two trees, list the four cases of "empty or not" first. Three of them have an immediate answer. Only the fourth one needs values and calls.

## 13. 60-second revision card

**Key insight:** two trees are the same if their roots agree, their left sides are the same, and their right sides are the same.

**Invariant:** `isSameTree(p, q)` always gets two places that are reached by the same way from the two roots.

**Complexity:** O(min(n, m)) time. O(h) memory for the calls: about log₂ n for full levels, n for a chain.

**Code skeleton:**

```java title="Same tree" fragment="public boolean isSameTree(TreeNode p, TreeNode q)"
if (p == null || q == null) return p == q;
return p.val == q.val && isSameTree(p.left, q.left) && isSameTree(p.right, q.right);
```

**Main traps:**

- Empty places first, then values.
- Both empty is `true`, one empty is `false`.
- Combine the two sides with `&&`.
- As text: a marker for each missing child, and a separator after each number.

**What to say in one breath:** "I compare the two trees place by place. Both empty is fine, one empty is a difference, different values are a difference. Otherwise the left sides and the right sides have to be the same. It stops at the first difference and visits at most as many pairs as the smaller tree has nodes. The memory is the depth of the calls."
