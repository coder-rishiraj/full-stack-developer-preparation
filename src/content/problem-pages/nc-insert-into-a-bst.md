---
problemId: nc-insert-into-a-bst
title: Insert into a BST
source: neetcode
sourceUrl: https://leetcode.com/problems/insert-into-a-binary-search-tree/
difficulty: medium
patterns: [trees, binary-search-tree, recursion]
relatedLessons: [a6-bst, a6-binary-trees, a1-recursion, a3-binary-search]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get the root of a **binary search tree** (BST) and a new value. In a BST, all values in the left subtree of a node are smaller than the node's value, and all values in the right subtree are larger. Add the new value to the tree, so that it is still a BST, and return the root.

Several different trees can be correct. You may return any of them.

The trees below are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [4, 2, 7, 1, 3]`, `val = 5`
- Output: `[4, 2, 7, 1, 3, 5]`
- Why: 5 is larger than 4 and smaller than 7. As the left child of 7 it fits both.
- Also accepted: `[5, 2, 7, 1, 3, null, null, null, null, null, 4]`, where 5 is the new root and 4 has moved below 3.

**Example 2**

- Input: `root = [40, 20, 60, 10, 30, 50, 70]`, `val = 25`
- Output: `[40, 20, 60, 10, 30, 50, 70, null, null, 25]`
- Why: 25 is smaller than 40, larger than 20 and smaller than 30. It becomes the left child of 30.

**What the problem statement guarantees**

- The tree has between 0 and 10^4 nodes. It may be empty.
- All values in the tree are different, and the new value is not in the tree yet.
- All values, also the new one, lie between −10^8 and 10^8.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw the tree of Example 2 and add 25, then 5, then 80 by hand.
3. Look at your drawing: did any old node have to move?
4. Write the code and trace it for the value 25.
5. Then ask what your code does with an empty tree.

> [!HINT] Hint 1: a small nudge
> Suppose somebody asks you whether 25 is in the tree. How do you search for it, and where does the search end?

> [!HINT] Hint 2: the kind of tool you need
> One comparison per node is enough to decide in which subtree the new value belongs. The other subtree does not have to be looked at.

> [!HINT] Hint 3: almost the whole plan
> Walk down from the root: left if the new value is smaller, right if it is larger. Stop when there is no node to go to. The new node belongs in that empty place. Remember the last real node, because it is the one whose link has to change.

**Check yourself before revealing the walkthrough**

- [ ] My code handles an empty tree
- [ ] The new node is really linked to the tree, and I return the old root
- [ ] I can explain why the new node is right for every node above it, and not only for its parent
- [ ] I can say how many steps my code needs in the worst case

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get a binary search tree and one new value. I add it and return the root. Are duplicates possible? What if the value is already there?

**Interviewer:** It isn't there. That's guaranteed.

**Me:** So I never see an equal value, and every comparison says left or right. Can the tree be empty?

**Interviewer:** Yes.

**Me:** Then the new node is the root, and that's why I have to return one. You said that several trees are correct. Must I keep the old nodes where they are, or keep the tree balanced?

**Interviewer:** Neither. Any valid search tree with these values is fine.

**Me:** Then I'll take the freedom that makes it easiest, and change as little as possible. May I change the tree that I get, or do you need the old version afterwards?

**Interviewer:** You may change it.

**Me:** Let me try one by hand.

> The root is 40, with the children 20 and 60. Node 20 has the children 10 and 30. I insert 25.

**Me:** 25 is smaller than 40, so it belongs on the left. It's larger than 20, so to the right. It's smaller than 30, so to the left of 30. There is nothing there, so I put it there. I looked at three nodes. No old node had to move.

**Interviewer:** Will there always be a free place like that?

**Me:** Yes. The walk goes one level down at each step, and the tree ends somewhere. When the walk leaves the tree, it is at an empty place.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 10^4 nodes | The empty tree is a real case. A chain of 10^4 nodes is possible, so recursion can be 10^4 calls deep. |
| All values are different, the new one is not in the tree | No equal case. "Smaller" and "not smaller" are the only two answers. |
| Values between −10^8 and 10^8 | They fit in an `int`. I only compare them, so nothing can overflow. |
| Any valid tree is accepted | I can choose the place that needs the fewest changes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The tree does not have to be balanced afterwards | One new link is enough. No rebuilding. |
| I may change the given tree | I can set a link in an existing node instead of copying nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The given tree is a valid BST | The statement calls it one. If it were not, one comparison per node would not tell me where to go. |

### Edge cases I will keep in mind

- An empty tree.
- One node, with a smaller and with a larger new value.
- The new value is smaller than all others, or larger than all others.
- A chain, with the new value at its end or in its middle: `[1, null, 5, null, 9]` and 4.
- The two ends of the value range: −10^8 and 10^8.

## 4. Think out loud: from first idea to best solution

> "Any valid tree is accepted, so the most careless solution is to forget the old tree: read all values, add the new one, and build a new tree. That works, but it touches everything to add one thing. The search for the new value ends at an empty place, and that place is exactly where it fits. So I need one walk down."

### Approach 1: Rebuild the whole tree

#### What I say out loud

> "If I only had a sorted list, I would know what to do. So I turn the tree into a sorted list, insert the value there, and build a tree from the list. The middle element becomes the root, and the two halves become the subtrees. It's more work than needed, but nothing in it is tricky."

#### Intuition

Walking through a search tree in the order "left subtree, node, right subtree" gives its values from small to large. This is called **inorder traversal** (see [[a6-dfs|Tree DFS]]).

The way back is also possible. If the middle of a sorted list becomes the root, everything before it is smaller and everything after it is larger. That is the BST rule.

#### Algorithm

1. Collect the values with an inorder walk.
2. Find the first position whose value is larger than the new one. Insert the new value there.
3. `build(from, to)`: if the part is empty, return `null`. Otherwise make a node of the middle value, and build its subtrees from the part before it and the part after it.

#### Why it is correct

- **The list is sorted** before the insertion because of the inorder walk, and afterwards because the new value stands between its neighbours.
- **What a call promises:** `build(from, to)` returns a valid search tree with exactly the values in that part of the list. For an empty part, `null` is right. For a larger part, I trust the two calls for the shorter parts. The left one contains only smaller values, the right one only larger values, so the node on top is allowed.

#### Dry run

`root = [40, 20, 60, 10, 30, 50, 70]`, `val = 25`

The list is 10, 20, 30, 40, 50, 60, 70. The new value goes to index 2: 10, 20, **25**, 30, 40, 50, 60, 70.

| Call | Values in this part | Middle value | Role in the new tree |
|---|---|---|---|
| `build(0, 8)` | 10, 20, 25, 30, 40, 50, 60, 70 | 40 | root |
| `build(0, 4)` | 10, 20, 25, 30 | 25 | left child of 40 |
| `build(0, 2)` | 10, 20 | 20 | left child of 25 |
| `build(0, 1)` | 10 | 10 | left child of 20 |
| `build(3, 4)` | 30 | 30 | right child of 25 |
| `build(5, 8)` | 50, 60, 70 | 60 | right child of 40 |
| `build(5, 6)` | 50 | 50 | left child of 60 |
| `build(7, 8)` | 70 | 70 | right child of 60 |

The result is `[40, 25, 60, 20, 30, 50, 70, 10]`. It differs from the output in Example 2, and it is valid too.

#### Java code

The judge provides the class `TreeNode`, so no block on this page declares it.

```java title="Approach 1: rebuild the whole tree"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public TreeNode insertIntoBST(TreeNode root, int val) {
        List<Integer> values = new ArrayList<>();
        collect(root, values);                       // from small to large
        int at = 0;
        while (at < values.size() && values.get(at) < val) {
            at++;
        }
        values.add(at, val);
        return build(values, 0, values.size());
    }

    private static void collect(TreeNode node, List<Integer> values) {
        if (node == null) {
            return;
        }
        collect(node.left, values);
        values.add(node.val);
        collect(node.right, values);
    }

    /** A search tree with the values at the indices from (included) to to (excluded). */
    private static TreeNode build(List<Integer> values, int from, int to) {
        if (from == to) {
            return null;
        }
        int mid = (from + to) >>> 1;
        TreeNode node = new TreeNode(values.get(mid));
        node.left = build(values, from, mid);
        node.right = build(values, mid + 1, to);
        return node;
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes. The walk, the search for the position, the insertion into the list and the building each take O(n). For n = 10^4 that is some tens of thousands of steps, far below the rough guide of 10^8 per second. It is fast enough here, but it is the price for a single value.

#### Space complexity

**O(n) auxiliary space**: the list and n + 1 new nodes. The walk also needs O(h) call stack, where h is the height of the old tree. Building needs only O(log n), because each part is half as long.

#### The bridge to the next approach

> "I throw away n nodes and make them again to add one. What does the new value change? In the list, it stands between two neighbours, and everything else stays the same. In the tree, it should be the same: one new link."

> "So where? I don't have to look at all values. At the root, one comparison tells me on which side the new value belongs. The other side has nothing to do with it. Then I have the same problem again with a smaller tree. That's a recursion with one call instead of a rebuild."

### Approach 2: Recursive descent

#### What I say out loud

> "My method gets a subtree and returns the subtree with the value in it. If the subtree is empty, the answer is the new node. Otherwise I compare, let the method insert into the left or the right subtree, and store what comes back as my child. Then I return the node itself."

#### Intuition

The method has a promise: **give me the root of a subtree, and I give you back the root of the same subtree with the new value in it.** The caller always stores the returned root. Most of the time it is the same node as before, and storing it changes nothing. Only at the empty place does something new come back.

```mermaid title="Inserting 25: one path down, everything else is untouched"
flowchart TD
    A((40)) -->|"25 < 40"| B((20))
    A --> C((60))
    B --> D((10))
    B -->|"25 > 20"| E((30))
    E -->|"25 < 30: empty, so the new node goes here"| F(["new: 25"])
    C --> G((50))
    C --> H((70))
```

Notice that the walk to 25 is the same walk that a search for 25 would make. The node goes to the place where the search fails. If anyone searches for 25 later, they take the same path and find it.

#### Algorithm

1. If the subtree is empty, return a new node with the value.
2. If the value is smaller than the node's value, set `root.left` to the result of the call for `root.left`.
3. Otherwise set `root.right` to the result of the call for `root.right`.
4. Return `root`.

#### Why it is correct

- **Empty subtree:** a single node is a valid BST with exactly the new value.
- **Larger subtree:** assume that the call for the child keeps its promise. I may assume that, because the child's subtree is smaller. If the new value is smaller than the node, it goes into the left subtree, where only smaller values are allowed. So the rule still holds at this node. The right subtree did not change.
- **Every ancestor is satisfied, not only the parent:** each node on the path made this check for itself before it sent the value on.

#### Dry run

`root = [40, 20, 60, 10, 30, 50, 70]`, `val = 25`. Indentation shows which call is inside which.

```text
insert into 40:  25 < 40, go left
  insert into 20:  25 > 20, go right
    insert into 30:  25 < 30, go left
      insert into null:  return the new node 25
    30.left  = 25      (was null)     return 30
  20.right = 30        (as before)    return 20
40.left  = 20          (as before)    return 40
```

Notice the way back. Three links are written, but only the first one changes anything.

#### Java code

```java title="Approach 2: recursive descent"
// The judge provides TreeNode.
class Solution {
    public TreeNode insertIntoBST(TreeNode root, int val) {
        if (root == null) {
            return new TreeNode(val);                // the empty place: the new node goes here
        }
        if (val < root.val) {
            root.left = insertIntoBST(root.left, val);
        } else {
            root.right = insertIntoBST(root.right, val);
        }
        return root;
    }
}
```

#### Time complexity

**O(h)**, where h is the height of the tree, counted in links. One call per level, at most h + 2 calls with the empty one. In a balanced tree with 10^4 nodes that is about 15 calls. In a chain, h is n − 1, so the worst case is O(n).

#### Space complexity

**O(h) auxiliary space** on the call stack: O(log n) for a balanced tree, O(n) for a chain. I ran a chain of 10^4 nodes with the new value at its end. It finishes with the default settings of OpenJDK 17 on my laptop. With a stack limited to 512 KB (`-Xss512k`), it ended with a `StackOverflowError`. The possible depth depends on the JVM and its settings.

#### The bridge to the next approach

> "The time is good. But look at what the waiting calls do on the way back: they write a link that was already there. Only the last link matters. So I don't need to remember the whole path, I need the last node on it. One reference for that, and the recursion becomes a loop."

### Approach 3: Walk down with two references (recommended)

#### What I say out loud

> "I walk down with `node`, and `parent` stays one step behind. When `node` is `null`, I've found the empty place, and `parent` is the node next to it. I create the new node and hang it on the correct side of `parent`. If there never was a parent, the tree was empty and the new node is the root."

#### Intuition

When the walk ends, `node` is `null`. A `null` cannot tell me where it came from. That is why the second reference is needed.

```text
start        parent = none     node = 40
25 < 40      parent = 40       node = 20
25 > 20      parent = 20       node = 30
25 < 30      parent = 30       node = null    <- stop

             30                    30
            /  \        ->        /  \
        null    null            25    null
```

Notice that at the stop, the two references say everything: which node gets a child, and that this child is missing now.

#### Algorithm

1. `parent = null`, `node = root`.
2. While `node` exists: set `parent = node`, then move `node` to the left if the value is smaller, otherwise to the right.
3. Create the new node.
4. If `parent` is `null`, return the new node.
5. Compare once more with `parent`, and hang the new node on that side.
6. Return `root`.

#### Why it is correct

**The invariant**, true before every round: the new value may be placed anywhere in the subtree at `node` as far as all nodes above it are concerned.

- **At the start** there are no nodes above.
- **Each round keeps it true.** If the value is smaller than `node`, the left subtree is the side where `node` allows it. The nodes above allow it there too, because the left subtree is a part of what they allowed before. The right side works the same way.
- **At the end** the subtree is empty, and all nodes above accept the value there. So the new node breaks no rule. It has no children, so there is nothing to check below it.
- **It ends,** because each round goes one level down.

**The 20-second version to say to the interviewer:**

> "Each comparison picks the only side where the current node allows the value. All earlier nodes on the path already agreed. So when I reach an empty place, everyone above accepts the new node there. I change one link and move nothing else."

#### Dry run

`root = [40, 20, 60, 10, 30, 50, 70]`, `val = 25`

| Round | `node` | Comparison | `parent` after | `node` after |
|---|---|---|---|---|
| 1 | 40 | 25 < 40: left | 40 | 20 |
| 2 | 20 | 25 > 20: right | 20 | 30 |
| 3 | 30 | 25 < 30: left | 30 | `null` |
| end | | 25 < 30 | | `30.left` = new node 25 |

Return the root 40: `[40, 20, 60, 10, 30, 50, 70, null, null, 25]`.

#### Java code

```java title="Approach 3: walk down with two references (recommended)"
// The judge provides TreeNode.
class Solution {
    public TreeNode insertIntoBST(TreeNode root, int val) {
        TreeNode parent = null;                      // the last real node on the path
        TreeNode node = root;
        while (node != null) {
            parent = node;
            node = val < node.val ? node.left : node.right;
        }
        TreeNode added = new TreeNode(val);
        if (parent == null) {
            return added;                            // the tree was empty
        }
        if (val < parent.val) {
            parent.left = added;
        } else {
            parent.right = added;
        }
        return root;
    }
}
```

#### Time complexity

**O(h)**: one comparison per node on the path, and one more at the end. That is O(log n) in a balanced tree and O(n) in the worst case. For a chain of 9999 nodes and a value beyond its end, the loop runs 9999 times.

#### Space complexity

**O(1) auxiliary space**: two references. The new node is part of the result. A chain cannot cause a `StackOverflowError`, because there is no recursion.

## 5. Comparison table

n = number of nodes, h = height of the tree in links (about log₂ n if balanced, n − 1 for a chain). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Rebuild the whole tree | O(n) | O(n) | O(n) |
| 2. Recursive descent | O(h) | O(h), up to O(n) | O(h) call stack |
| 3. Walk down with two references | O(h) | O(h), up to O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Rebuild the whole tree | The result is balanced | Reads and replaces every node for one value | When many values arrive at once and the tree has become a chain |
| 2. Recursive descent | Six lines, no special case for the empty tree | One waiting call per level | When the interviewer likes recursion, or as a step towards deletion |
| 3. Walk down with two references | O(1) memory, safe for a chain | Two extra cases: empty tree, and which side | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Approach 2 is equally acceptable, and many interviewers expect it. Pick the one you can write without a mistake, and describe the other in a sentence.

**Is it optimal?** For a plain tree without extra data, yes, in the worst case. The new value belongs between two neighbours in sorted order. In a chain, the only way to a node is through all nodes before it. As long as the comparisons say "further down", no algorithm can know that the next node is the right neighbour. So a path of length h must be walked.

**When another one is better in practice:** if insertions keep coming, the height decides everything, and then the tree should balance itself. In Java you would use a `TreeMap` or `TreeSet`.

**When to stop:** after the trace of a normal case and the empty tree. Don't offer balancing code. Name the problem and the structure that solves it.

## 7. Interview script: code it and test it

### What I say while coding

> "`parent` starts at `null`. If it is still `null` after the loop, the tree was empty."

> "In the loop, `parent = node` comes first. Then `node` moves on."

> "There is no equal case, because the value is guaranteed to be new. So one comparison decides."

> "After the loop I know the parent, but I've lost the side. One more comparison gives it back."

> "I return `root` and not `node` or `parent`. The root only changes for the empty tree."

### Testing out loud

**Normal case:** `[4, 2, 7, 1, 3]` and 5. 5 > 4, so go to 7. 5 < 7, so go left: `null`. The parent is 7, and 5 < 7, so 5 becomes its left child: `[4, 2, 7, 1, 3, 5]`. Correct.

**Empty tree:** `[]` and 5. The loop doesn't run, `parent` is `null`, and the new node is returned: `[5]`. Correct.

**One node:** `[10]` and 5. The parent is 10, and 5 goes to the left: `[10, 5]`. With 15, it goes to the right: `[10, null, 15]`. Correct.

**Smaller than all:** the tree of Example 2 and 5. The path is 40, 20, 10. 5 becomes the left child of 10: `[40, 20, 60, 10, 30, 50, 70, 5]`. Correct.

**Larger than all:** the same tree and 80. The path is 40, 60, 70. 80 becomes the right child of 70. Correct.

**A chain, at its end:** `[1, null, 2, null, 3]` and 4. The path is 1, 2, 3, and the result is a longer chain. Correct.

**A chain, in the middle:** `[1, null, 5, null, 9]` and 4. 4 > 1, so go to 5. 4 < 5, and 5 has no left child. The result is `[1, null, 5, 4, 9]`. The 9 was never looked at. Correct.

**The ends of the range:** `[-100000000]` and 100000000. The new value is larger: `[-100000000, null, 100000000]`. There is only a comparison, no subtraction. Correct.

## 8. Time plan for the interview

This problem is short. In a 45-minute interview it is often the first of two, or the start of a talk about deletion or balance.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Empty tree? Duplicates? Must it stay balanced? |
| Example by hand | 2 min | One value, with the path drawn |
| Simple idea | 1 min | Rebuild, said but not coded |
| Code | 4 min | Approach 3 or 2 |
| Trace | 3 min | Normal, empty tree, new smallest value |
| The other version | 3 min | Say what changes in memory |
| Follow-ups | the rest | Sorted input, balance, deletion |

**Where the time should go:** into the discussion about height. Everyone can walk down a tree. What interviewers want to hear is when O(h) is fast and when it isn't.

**If you get stuck:**

1. Write a search for the value first. Then ask what the search knows at the moment when it fails.
2. If the links confuse you in the loop, write the recursive version. It has no parent and no special case.
3. If you have the right path but the tree doesn't change, look for the line that writes into a node. There must be a `.left =` or `.right =`.

## 9. Interviewer challenges

### About correctness

#### The new node fits its parent. How do you know that it also fits its grandparents?

**What they are testing:** whether you understand that the rule of a BST is about whole subtrees.

**How to reason:** the value passed every node on the path before it reached the parent.

**What I say:** "Each node on the path compared itself with the new value and sent it to the side where it belongs. So for 25 in the example: 40 sent it left, 20 sent it right, 30 sent it left. All three relations hold. Nodes that are not on the path have no relation to it, because it is not in their subtrees."

**Nuance:** choosing a free place next to a fitting parent is not enough. In the example, 25 would also fit as a right child of 10, if I look at 10 only. But then it would be in the left subtree of 20, where only values below 20 are allowed.

#### Why does the recursive version write `root.left = …`? The child is usually the same.

**What they are testing:** whether you know how references work in Java.

**How to reason:** look at the call for the empty place. What does it know about its parent?

**What I say:** "The call for the empty place gets `null`. It can create a node, but it can't attach it, because it doesn't know the parent. So it returns the node, and the parent stores it. If I leave out the assignment, the new node is created and lost. Example 2 then returns the old seven nodes."

**Nuance:** you can avoid the repeated writes by checking whether the child is `null` before you go down. Then you attach the node right there. That needs a check on each side and an extra case for the empty tree.

### About complexity

#### You insert the values 1 to 10,000 in ascending order into an empty tree. What happens?

**What they are testing:** whether you see that O(h) can mean O(n).

**How to reason:** each new value is the largest. Where does it go?

**What I say:** "Each value becomes the right child of the previous one. The tree is a chain. The i-th insertion passes i − 1 nodes, so together that's 10,000 · 9,999 / 2, about 50 million comparisons. In a balanced tree it would be around 14 per insertion."

**Nuance:** sorted input is common in practice: IDs, dates, log entries. If the values come in random order, the expected height is O(log n). But that is an assumption about the input, not a guarantee.

#### What would you change to keep the tree balanced?

**What they are testing:** whether you know what self-balancing trees do, without all details.

**How to reason:** the shape has to be repaired on the way back up. Which operation changes the shape but not the order?

**What I say:** "A rotation. It swaps a node with its child and hangs the middle subtree on the other one. The inorder stays the same, so it is still a search tree. An AVL tree stores heights, a red-black tree stores colours, and both use rotations after an insertion to keep the height at O(log n). In Java I would use `TreeMap`, which is documented as a red-black tree."

**Nuance:** Approach 2 is the better start for this. Its way back up visits exactly the nodes whose balance may have changed.

## 10. Follow-up questions the interviewer might ask

**"The value may already be in the tree."**
Decide what should happen. For a set: stop when you meet an equal value and return the tree unchanged. For a multiset: keep a counter in each node, and add 1. O(h) time, O(1) memory with the loop.

**"Insert many values at once."**
Inserting m values one by one costs O(m · h). If m is about as large as n, sort the new values, merge them with the inorder list of the tree, and rebuild as in Approach 1. O(n + m log m) time, O(n + m) memory, and the result is balanced.

**"The old version of the tree must stay usable."**
Copy the nodes on the path and let the copies point to the untouched subtrees. With the recursive version, return a new node instead of changing `root`. O(h) time, O(h) new nodes. This is called a persistent tree.

**"The new value must become the root."**
Insert it at the bottom, then move it up with one rotation per level. O(h) time. The recursive version can do the rotation on the way back up, with O(h) memory.

**"Now delete a value."**
Finding the node is the same walk. Removing it is harder when it has two children. See [[nc-delete-node-in-a-bst|Delete Node in a BST]]. O(h) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to insert between two nodes.** It is allowed, but it is hard. For Example 2, putting 25 between 40 and 20 with all of 20's subtree below it gives `[40, 25, 60, 20, null, 50, 70, 10, 30]`. Now 30 is in the left subtree of 25, which is wrong. The empty place at the end of the path needs no such care.
- **Calling the time O(log n).** The statement does not promise a balanced tree.
- **Looking for the one correct output.** Several trees are valid. If your result differs from the example, check it with an inorder walk.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Assigning the new node to the local variable
> `node = new TreeNode(val)` after the loop changes only the variable `node`. No link in the tree changes. Example 2 returns `[40, 20, 60, 10, 30, 50, 70]`, without the 25.

> [!MISTAKE] Returning the result of the inner call
> `return root.left = insertIntoBST(root.left, val)` hands the new node up through all levels, and overwrites every link on the way. Example 2 returns `[25]`. The rest of the tree is lost.

- **Comparing with `root.val` instead of `parent.val` at the end:** for the tree of Example 2 and the value 35, the parent is 30. 35 is smaller than the root 40, so the node is hung on the left of 30, where only smaller values may be. With 25 the mistake doesn't show.
- **Forgetting the empty tree:** `parent.val` then throws a `NullPointerException`.
- **Looping with `while (node.left != null || node.right != null)`:** it stops only at leaves. A node with one child can lead it to `null`, and the next check fails.

## 12. Pattern recognition

**The pattern:** walk down one path in a search tree. Each comparison removes a whole subtree from the question, as in [[a3-binary-search|binary search]].

**Signals in the problem statement:**

- "Binary search tree" and a single value to find, add or remove.
- "Any valid result is accepted", which allows the change that is easiest to make.
- Nothing is asked about the rest of the tree.

**Related problems in this list:**

- [[nc-delete-node-in-a-bst|Delete Node in a BST]]: the same walk, followed by the harder repair.
- [[nc-lca-of-a-bst|LCA of a BST]]: one path down for two values together.
- [[nc-validate-bst|Validate BST]]: checks the rule that this insertion keeps.
- [[nc-search-insert-position|Search Insert Position]]: the same question for a sorted array.

**Takeaway:** a new value belongs where the search for it fails. Keep the parent, change one link.

## 13. 60-second revision card

**Key insight:** search for the new value. The empty place where the search ends is accepted by every node on the path.

**Invariant:** all nodes above `node` allow the new value anywhere in the subtree at `node`.

**Complexity:** O(h) time, O(1) memory. h is about log₂ n in a balanced tree and n − 1 in a chain.

**Code skeleton:**

```java title="Insert, the body of the method" fragment="public TreeNode insertIntoBST(TreeNode root, int val)"
TreeNode parent = null, node = root;
while (node != null) {
    parent = node;
    node = val < node.val ? node.left : node.right;
}
TreeNode added = new TreeNode(val);
if (parent == null) return added;
if (val < parent.val) parent.left = added;
else parent.right = added;
return root;
```

**Main traps:**

- An empty tree: the new node is the root.
- Write into `parent.left` or `parent.right`, not into a local variable.
- Compare with the parent at the end, not with the root.
- Return the old root.

**What to say in one breath:** "I search for the value: left if it is smaller, right if it is larger. The search ends at an empty place, and every node on the way agreed with that place. I hang the new node there and return the old root. That's O(h) time and O(1) memory, and O(h) is only O(log n) if the tree is balanced."
