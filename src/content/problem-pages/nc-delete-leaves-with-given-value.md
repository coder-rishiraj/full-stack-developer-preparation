---
problemId: nc-delete-leaves-with-given-value
title: Delete Leaves With Given Value
source: neetcode
sourceUrl: https://leetcode.com/problems/delete-leaves-with-a-given-value/
difficulty: medium
patterns: [trees, dfs, recursion]
relatedLessons: [a6-dfs, a1-recursion, a6-binary-trees, a6-bfs]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree and a number `target`. A **leaf** is a node without children. Delete every leaf whose value is `target`.

A deletion can turn the parent into a leaf. If the parent also has the value `target`, delete it too. Go on until no leaf with the value `target` is left. Return the root of the tree that remains, or `null` if nothing remains.

A tree is written as a list, row by row, with `null` for a missing child. A missing child has no children of its own in the list.

**Example 1**

- Input: `root = [1, 2, 3, 2, null, 2, 4]`, `target = 2`
- Output: `[1, null, 3, null, 4]`
- Why: two leaves have the value 2 and go first. Then the left child of the root, also a 2, has no children any more. It goes as well.

**Example 2**

- Input: `root = [1, 3, 3, 3, 2]`, `target = 3`
- Output: `[1, 3, null, null, 2]`
- Why: two of the 3s are leaves. The other 3 still has the child 2, so it stays.

**Example 3**

- Input: `root = [1, 2, null, 2, null, 2]`, `target = 2`
- Output: `[1]`
- Why: the 2s form a chain. They disappear one after the other, from the bottom to the top.

**What the problem statement guarantees**

- The tree has between 1 and 3000 nodes.
- All values and the target lie between 1 and 1000.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The sentence "go on until no such leaf is left" sounds like a loop around the whole tree. Find out whether you need one. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a tree with a chain of three targets, and delete by hand. Number the deletions.
3. Write any correct method first, even one that looks at the tree many times.
4. Say which nodes you look at again without need.
5. Test your code with a tree that disappears completely.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> When you decide about a node, what must already be settled? Look at your numbered deletions: which numbers do the children have, compared with their parent?

> [!HINT] Hint 2: the kind of tool you need
> Use recursion that finishes both children before it looks at the node itself. Then a deletion further down has already happened when the parent is checked.

> [!HINT] Hint 3: almost the whole plan
> Let the method return what should stand in the place of the node: the node itself, or `null` if it is deleted. Store the two results in `left` and `right`. After that, check whether the node is a leaf now and has the value `target`.

**Check yourself before revealing the walkthrough**

- [ ] My code gives `[1]` for Example 3 with a single walk over the tree
- [ ] A target with a remaining child stays
- [ ] The root itself can be deleted, and I return `null` then
- [ ] I can say how many nested calls a tree with 3000 nodes can cause

## 3. Interview script: understand the problem (≈3 min)

**Me:** I delete leaves with the value `target`. After that, new leaves can appear, and the rule applies to them again. Is that right?

**Interviewer:** Yes, until there is nothing left to delete.

**Me:** What about a node with the target value that has one child?

**Interviewer:** It's not a leaf. It stays, as long as the child stays.

**Me:** So the value alone never decides. Let me draw a case with both kinds. The target is 2, and I give the 2s letters so that I can tell them apart.

```text
              1
            /   \
          2a     2b
         /      /  \
       2c     2d    3
         \
          2e
```

**Me:** At the start, 2e and 2d are leaves. They go. Now 2c is a leaf, it goes too, and then 2a. On the other side, 2b has lost 2d, but it still has the 3. The 3 is a leaf with another value, so it stays, and it keeps 2b alive. The result is 1, 2b and 3.

**Interviewer:** Correct. In the list form that is `[1, null, 2, null, 3]`.

**Me:** Can the root be deleted as well?

**Interviewer:** If it ends up as a leaf with the target value, yes. Then the tree is empty.

**Me:** Then I return `null`. That's worth remembering, because the root has no parent whose link I could change. May I change the given tree, or do you want a copy?

**Interviewer:** Change it in place and return the root.

**Me:** Does the order of the deletions matter for the result?

**Interviewer:** What do you think?

**Me:** I think it doesn't. A node goes exactly if everything below it goes and its own value is the target. So it goes if its whole subtree consists of targets. That doesn't depend on an order.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 3000 nodes | The input is never empty. A quadratic method needs a few million steps and would pass. A recursion can be 3000 nodes deep, if the tree is a chain. |
| 1 ≤ `Node.val`, `target` ≤ 1000 | The target may be missing from the tree. Then nothing changes. |
| A parent that becomes a target leaf goes too | One look at the leaves is not enough. The children must be settled before their parent. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A target with a remaining child stays | I check "no children" and the value, both. |
| The root can be deleted | The method must be able to return `null`. |
| The tree is changed in place | I set links to `null`. I don't create nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Removing the link from the parent counts as deleting | Java frees a node when nothing refers to it any more. In a language without that, I would have to free it. |
| No other part of the program uses the tree during the call | The tree is changed step by step. |

### Edge cases I will keep in mind

- The whole tree consists of targets: the result is `null`.
- One node, with and without the target value.
- The target does not occur.
- A target with one child that stays.
- A long chain of targets: the slowest case for a method with several passes, and the deepest one for recursion.

## 4. Think out loud: from first idea to best solution

> "The statement describes rounds: delete leaves, look again, delete leaves. I can code that as it stands. Each round walks over the whole tree, and there can be as many rounds as the tree has levels. But a deletion only affects the parent. If I handle the children first, the parent sees the result at once, and a single walk is enough."

### Approach 1: Walk over the tree again until nothing changes (repeated passes)

#### What I say out loud

> "One pass over the tree cuts off all leaves that are targets now. If the pass has cut something, there may be new leaves, so I start another one. If a pass changes nothing, I'm finished. The root needs its own check, because it has no parent that could cut it off."

#### Intuition

This plays the statement round by round. To cut off a leaf, you need its parent, since the link to the leaf is stored there. So the pass stands on a node and looks at the two children.

```text
start                after pass 1         after pass 2      after pass 3

      1                    1                   1                 1
    /   \                /   \               /   \                 \
  2a     2b            2a     2b           2a     2b                2b
  /     /  \           /        \                   \                 \
2c    2d    3        2c          3                   3                 3
  \
   2e

                     2e, 2d gone          2c gone           2a gone
```

Notice how the chain on the left shrinks by one node per pass. The right side was finished after the first pass. It is still visited in every pass that follows.

#### Algorithm

1. If the root is a target leaf, return `null`.
2. Make one pass, `removeOnce(node)`: for each child of the node,
   - if the child is a target leaf, set the link to it to `null`;
   - otherwise go into the child and do the same there.
3. If the pass removed something, go back to step 1. Otherwise return the root.

#### Why it is correct

- **Only allowed deletions:** a node is cut off only at a moment when it has no children and has the target value.
- **Nothing is missed:** the method ends after a pass without a deletion. That pass looked at every node below the root, and step 1 looked at the root. So no target leaf is left.
- **It ends:** every pass but the last removes at least one node.

#### Dry run

The tree from the interview: `[1, 2, 2, 2, null, 2, 3, null, 2]`, `target = 2`. "Calls" counts how many nodes `removeOnce` was called for.

| Pass | Cut off | Calls | Tree afterwards |
|---|---|---|---|
| 1 | 2e, 2d | 5 | `[1, 2, 2, 2, null, null, 3]` |
| 2 | 2c | 4 | `[1, 2, 2, null, null, null, 3]` |
| 3 | 2a | 3 | `[1, null, 2, null, 3]` |
| 4 | nothing | 3 | unchanged: stop |

That makes 15 calls for a tree with 7 nodes. The fourth pass has the only task of finding out that nothing is left to do.

#### Java code

```java title="Approach 1: walk over the tree again until nothing changes"
// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public TreeNode removeLeafNodes(TreeNode root, int target) {
        while (!isTargetLeaf(root, target)) {
            if (!removeOnce(root, target)) {
                return root;                            // a whole pass without a deletion
            }
        }
        return null;                                    // the root itself goes
    }

    /** Cuts off all target leaves below node that exist now. Returns whether there were any. */
    private static boolean removeOnce(TreeNode node, int target) {
        boolean removed = false;
        if (node.left != null) {
            if (isTargetLeaf(node.left, target)) {
                node.left = null;
                removed = true;
            } else {
                removed = removeOnce(node.left, target);
            }
        }
        if (node.right != null) {
            if (isTargetLeaf(node.right, target)) {
                node.right = null;
                removed = true;
            } else if (removeOnce(node.right, target)) {
                removed = true;
            }
        }
        return removed;
    }

    private static boolean isTargetLeaf(TreeNode node, int target) {
        return node.left == null && node.right == null && node.val == target;
    }
}
```

#### Time complexity

**O(n · h)** in the worst case, where n is the number of nodes and h is the height, counted as the number of levels. One pass visits each remaining node once, so it is O(n). How many passes are there? A node that is cut off in pass k was no leaf before, so one of its children was cut off in pass k − 1. Below that child is one from pass k − 2, and so on. That is a path of k nodes, and no path is longer than h. So at most h passes remove something, and one more finds nothing.

The worst input is a chain in which every node is a target. With n = 3000, I counted 2999 passes and 4,498,500 calls, which is n · (n − 1) / 2. That is well below the rough guide of 10^8 simple steps per second. So this approach would pass here. For a tree of 3000 targets filled level by level, it takes 11 passes and 2993 calls, because the tree shrinks so quickly.

#### Space complexity

**O(h) auxiliary space** for the call stack. In the chain that is up to 3000 nested calls.

#### The bridge to the next approach

> "In the chain, each pass goes all the way down to remove one node, and then forgets where it was. But I know exactly which node can become a leaf after a deletion: the parent, and nobody else. And in a recursion, the parent is the place I return to anyway. So if I check a node after its children instead of before, the parent sees the new situation at once. One walk should be enough."

### Approach 2: One walk, children first (recommended)

#### What I say out loud

> "My method returns what belongs in the place of the node: the node itself, or `null` if it's deleted. First I call it for the left and the right child and store the results in the links. Now both subtrees are finished. If the node has no children now and has the target value, I return `null`. Otherwise I return the node."

#### Intuition

What does the call for a node promise? *It returns the finished version of this subtree: every deletion that has to happen in it has happened. The result is `null` if nothing is left.*

Why may the node trust the calls for its children? They get smaller trees and follow the same rule. At the bottom is the empty subtree, which returns `null` without any calls. So every promise rests on smaller ones that are kept. This way of thinking is explained in [[a1-recursion|Recursion]].

Handling both children before the node itself is called **postorder**. (See [[a6-dfs|Depth-First Search]].) The order decides here:

```text
check first (preorder)             children first (postorder)

2c:  has the child 2e: keep it     2e:  a leaf: return null
2e:  a leaf: delete it             2c:  has no child any more: return null
     2c is not looked at again          the news has arrived in time
```

A deletion spreads from the bottom to the top. So the walk must take its decisions from the bottom to the top.

#### Algorithm

1. If the node is `null`, return `null`.
2. `node.left` = result for the left child. `node.right` = result for the right child.
3. If both links are `null` now, and the value is `target`, return `null`.
4. Otherwise return the node.

The method of the problem already has the right shape: a node and the target go in, a node comes out. So no helper is needed.

#### Why it is correct

Show the promise for a node, given that it holds for both children.

- After step 2, both subtrees are finished. No target leaf is left in them, and nothing was deleted that had to stay.
- **If a child remains,** the node is not a leaf. The remaining child never disappears, because its subtree is finished. So the node must stay, and step 4 keeps it.
- **If no child remains,** the node is a leaf. It must go exactly if its value is `target`. That is step 3.

The call for the root gives the finished tree, and it can be `null`. That covers the case in which the root itself is deleted.

**The 20-second version to say to the interviewer:**

> "Each call returns the finished subtree, or null. I finish both children first and store the results. Only then do I know whether the node is a leaf. If it is one and has the target value, I return null, and the parent stores that. So a chain of targets disappears from the bottom to the top in a single walk. Each node is visited once: O(n) time, and O(h) for the call stack."

#### Dry run

The same tree. The rows are in the order in which the calls finish.

| Node | Children before | Children after both calls | Leaf now, and a target? | Returns |
|---|---|---|---|---|
| 2e | none | none | yes | `null` |
| 2c | right: 2e | none | yes | `null` |
| 2a | left: 2c | none | yes | `null` |
| 2d | none | none | yes | `null` |
| 3 | none | none | a leaf, but the value is 3 | itself |
| 2b | left: 2d, right: 3 | right: 3 | no, 3 is still there | itself |
| 1 | left: 2a, right: 2b | right: 2b | no | itself |

The first three rows are the whole chain. Approach 1 needed three passes for it. Here it falls while the calls return.

```mermaid title="What each call returns to its parent"
flowchart BT
    E["2e returns null"] --> C["2c returns null"]
    C --> A["2a returns null"]
    A --> R["1 returns itself"]
    D["2d returns null"] --> B["2b returns itself"]
    T["3 returns itself"] --> B
    B --> R
```

Read it from the bottom to the top, in the direction of the arrows. A node returns `null` only if all arrows that arrive carry `null` and its own value is 2. The result is `[1, null, 2, null, 3]`.

#### Java code

```java title="Approach 2: one walk, children first (recommended)"
// The judge provides TreeNode with the fields val, left and right.
class Solution {
    /** Returns the finished subtree, or null if nothing of it is left. */
    public TreeNode removeLeafNodes(TreeNode root, int target) {
        if (root == null) {
            return null;
        }
        root.left = removeLeafNodes(root.left, target);
        root.right = removeLeafNodes(root.right, target);
        if (root.left == null && root.right == null && root.val == target) {
            return null;                                // a leaf now, and a target
        }
        return root;
    }
}
```

#### Time complexity

**O(n)**. There is one call for each node and one for each missing child, 2n + 1 in total. For 3000 nodes that is 6001 calls, whatever the shape. In the chain of targets, Approach 1 needs 4,498,500 calls.

#### Space complexity

**O(h) auxiliary space** for the call stack. For a tree filled level by level, h is about log₂ n: 12 levels for 3000 nodes. For a chain, h = n. The tests run chains of 3000 nodes to the left, to the right and in a zigzag, on the main thread of JDK 17 with its default settings. The call for the empty subtree at the end is number 3001. This worked, but the size of the call stack is a setting of the JVM, not a promise.

#### The bridge to the next approach

> "One visit per node is as good as it gets. What remains is the call stack, which can be as deep as the tree. With 3000 nodes I'm not worried. If the tree could be a chain of a million nodes, I'd want the same bottom-up order without recursion. A walk by levels gives me a list in which each parent stands before its children. If I read that list backwards, the children come first."

### Alternative: Read the level order backwards (no recursion)

#### What I say out loud

> "I collect all nodes level by level, and I note the parent of each one. Then I go through the list from the end to the start. Each node comes after all of its children, so it already knows what is left of them. If it's a target leaf, I remove it from its parent. No recursion, but O(n) memory."

#### Intuition

The recursion was needed for one thing: the order "children before their parent". A list in **level order** has each parent before its children. (See [[a6-bfs|Breadth-First Search]].) Backwards, it is the order that we need.

```text
index      0    1    2    3    4    5    6
node       1    2a   2b   2c   2d   3    2e
parent     -    0    0    1    2    2    3

           <----------- read in this direction
```

Every parent index is smaller than the index of the node itself. So on the way back, a node's children are always handled before the node.

#### Algorithm

1. Put the root into the list `order`, with `null` in the list `parents`.
2. Go through `order` from the front. Append the children of each node, and append the node itself to `parents` for each of them. The list grows while you read it.
3. Go through `order` from the back. If a node is a leaf now and has the target value:
   - if it is the root, return `null`;
   - otherwise set the link of its parent to `null`, on the side where the node hangs.
4. Return the root.

#### Why it is correct

When step 3 reaches a node, all nodes with a larger index are finished. All nodes of its subtree have larger indices. So the situation is the same as in Approach 2 after the two calls: the subtrees of both children are finished, and the same check decides.

#### Dry run

The same tree. Step 3, from the last index to the first:

| Index | Node | Children now | Decision |
|---|---|---|---|
| 6 | 2e | none | target leaf: `right` of 2c becomes `null` |
| 5 | 3 | none | a leaf, but not a target: keep |
| 4 | 2d | none | target leaf: `left` of 2b becomes `null` |
| 3 | 2c | none | target leaf: `left` of 2a becomes `null` |
| 2 | 2b | right: 3 | not a leaf: keep |
| 1 | 2a | none | target leaf: `left` of 1 becomes `null` |
| 0 | 1 | right: 2b | keep |

The result is again `[1, null, 2, null, 3]`. The order differs from Approach 2: both sides of the tree are handled in turn, level by level. But each child still comes before its parent, and nothing else matters.

#### Java code

```java title="Alternative: read the level order backwards"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode with the fields val, left and right.
class Solution {
    public TreeNode removeLeafNodes(TreeNode root, int target) {
        List<TreeNode> order = new ArrayList<>();       // every parent before its children
        List<TreeNode> parents = new ArrayList<>();     // parents.get(i) is the parent of order.get(i)
        order.add(root);
        parents.add(null);
        for (int i = 0; i < order.size(); i++) {        // the list grows while it is read
            TreeNode node = order.get(i);
            if (node.left != null) {
                order.add(node.left);
                parents.add(node);
            }
            if (node.right != null) {
                order.add(node.right);
                parents.add(node);
            }
        }
        for (int i = order.size() - 1; i >= 0; i--) {
            TreeNode node = order.get(i);
            if (node.left != null || node.right != null || node.val != target) {
                continue;                               // not a target leaf
            }
            TreeNode parent = parents.get(i);
            if (parent == null) {
                return null;                            // the root itself goes
            }
            if (parent.left == node) {
                parent.left = null;
            } else {
                parent.right = null;
            }
        }
        return root;
    }
}
```

#### Time complexity

**O(n)**: one loop forwards and one backwards, with a constant amount of work per node. Appending to an `ArrayList` is O(1) on average over all appends.

#### Space complexity

**O(n) auxiliary space** in every case, for the two lists. For a bushy tree that is much more than the few calls of Approach 2. For a chain it is about the same bound, but the memory lies on the heap and not on the call stack.

## 5. Comparison table

n = number of nodes, h = number of levels, between about log₂ n and n. Nothing depends on chance, so expected and worst-case time are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk again until nothing changes | O(n · h) | O(n · h), up to O(n²) for a chain | O(h) call stack |
| 2. One walk, children first | O(n) | O(n) | O(h) call stack |
| Alternative: level order backwards | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk again until nothing changes | Follows the statement word for word | Visits finished parts again; the root needs its own check | As the first idea, in words |
| 2. One walk, children first | Shortest code; one visit per node; the root is no special case | Nested calls as deep as the tree | The answer |
| Alternative: level order backwards | No recursion, so a chain is no danger | Two lists of n entries; the root is a special case again | If the tree can be very deep |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is a few lines long, it visits each node once, and it shows that you know what your recursion returns.

**Is it optimal?** In time, yes. In the worst case, every correct algorithm must look at every node. If all nodes have the target value, the result is `null`. If one node that was not looked at had another value, it would have to stay. So Ω(n) is a lower bound for the worst case.

**When the alternative is better:** if the input can be a chain with far more nodes than the 3000 here. Then the depth of the recursion becomes a real risk, and O(n) memory on the heap is the safer choice.

**When to stop:** after Approach 2 is traced for a chain of targets and for a tree that disappears completely. Mention the depth of the recursion in one sentence. Write the alternative only if the interviewer asks for it.

## 7. Interview script: code it and test it

### What I say while coding

> "The given method already takes a node and returns a node, so I can call it recursively. I read its result as: what stands in this place afterwards?"

> "An empty subtree stays empty. That's the base case."

> "Now I store the results for the children in the links. The assignment is important. If I only made the calls, the deleted children would stay attached."

> "Now, after both assignments, I check whether the node is a leaf. Before them, I would see the old children."

> "If it's a leaf with the target value, I return `null`. Otherwise the node itself."

### Testing out loud

**Normal case:** `[1, 2, 2, 2, null, 2, 3, null, 2]`, target 2. On the left, the lowest 2 returns `null`, then the one above it, then the left child of the root. On the right, one 2 goes and the 3 stays, so its parent stays. The result is `[1, null, 2, null, 3]`. Correct.

**The whole tree goes:** `[2, 2, 2]`, target 2. Both children return `null`. Now the root is a leaf with the value 2, so the outermost call returns `null`. The caller gets an empty tree. Correct.

**One node, a target:** `[5]`, target 5. Both calls get `null` and return `null`. The node is a leaf with the target value: the result is `null`. Correct.

**One node, another value:** `[5]`, target 4. It is a leaf, but the value differs. The result is `[5]`. Correct.

**The target does not occur:** `[1, 2, 3]`, target 9. No call returns `null` for an existing node, so every assignment stores the child that was there before. The tree is unchanged. Correct.

**A target with a child that stays:** `[2, null, 3]`, target 2. The 3 returns itself. The root still has a right child, so it stays. The result is `[2, null, 3]`. Correct.

**A long chain of targets:** Example 3, `[1, 2, null, 2, null, 2]`. The three 2s return `null` one after the other, and the root 1 stays: `[1]`. A chain of 3000 targets works the same way, with 6001 calls. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | New leaves count, a target with a child stays, the root can go |
| Draw and delete by hand | 3 min | A chain of targets, and a target that is kept alive by its child |
| First version in words | 3 min | Repeated passes, O(n · h), with the chain as the bad case |
| Improve | 4 min | Children first, and what a call returns |
| Code | 4–5 min | One short method |
| Trace | 6 min | The drawing, a tree that disappears, a single node |
| Challenges and follow-ups | the rest, about 20 min | Order of the walk, depth, similar deletions |

**Where the time should go:** the sentence "my call returns what stands in this place afterwards". Once you have said it, the code follows almost line by line. Without it, people pass parents around and get lost with the root.

**If you get stuck:**

1. Solve one round first: delete the leaves that are targets now. Then put a loop around it. That is Approach 1, and it is correct.
2. If you don't know how to remove a node from its parent, let the call return the new child. The parent does the assignment.
3. If you are unsure about the order, take a chain of two targets, and ask which one can be deleted first.
4. If the root causes trouble, compare it with any other node. The caller of your method plays the role of its parent.

## 9. Interviewer challenges

### About correctness

#### What goes wrong if you check the node before the recursive calls?

**What they are testing:** whether you chose the order on purpose.

**How to reason:** take a chain of two targets below another node, and follow the code.

**What I say:** "Take Example 3. The upper 2s still have children when I check them, so they are kept. The lowest 2 is a leaf and goes. After that, its parent is a leaf with the target value, but its check is already over. I get `[1, 2, null, 2]` instead of `[1]`. It would be the same as a single round of the first approach."

**Nuance:** Example 2 comes out right even with the wrong order, because no deletion there creates a new target leaf. A test needs at least two targets, one above the other.

#### Can you describe the result without talking about rounds or an order?

**What they are testing:** whether you understand the rule behind the process.

**How to reason:** ask which nodes can never be deleted. A node with another value stays forever, and so do all nodes above it.

**What I say:** "A node disappears exactly if every value in its subtree is the target. If one node in the subtree has another value, that node stays, and it keeps all its ancestors alive. If all values are targets, the subtree falls apart from the leaves upwards. So the result doesn't depend on the order of the deletions."

**Nuance:** this also gives a second way to code it: return whether the subtree consists of targets only. I used the same idea in the tests, where I compare it with the rounds of the statement.

### About the code

#### Why does the method return a node? Couldn't it return a boolean?

**What they are testing:** whether you see alternatives and can weigh them.

**How to reason:** a boolean "this node must go" carries the same information. Look at where the link is set to `null`, and at the root.

**What I say:** "It could. Then each parent tests the answer and sets its link to `null` itself, once for the left and once for the right side. And the root needs its own test, because it has no parent. If the call returns the new child, the assignment does all of that, and the root is an ordinary case."

**Nuance:** "return what belongs in this place" is a common way to change a tree. Inserting into a binary search tree and deleting from it are often written like this.

#### Every node is assigned its old child most of the time. Isn't that wasteful?

**What they are testing:** whether you can judge a cost instead of reacting to it.

**How to reason:** count the assignments: two per node.

**What I say:** "It's two assignments per node, so the bound stays O(n). An `if` around each of them would cost about as much and make the code longer. If the nodes were watched by something that reacts to every write, I'd write only on a change."

**Nuance:** that is a real point in some systems, for example if the nodes are records that get saved after each write. In this problem they are plain objects in memory.

### About complexity

#### How deep can your recursion get, and is that a problem?

**What they are testing:** whether you say O(h) and know what h can be.

**How to reason:** the tree need not be balanced. Take the worst shape for 3000 nodes.

**What I say:** "The depth is the height of the tree, not log n in general. In a chain it's all 3000 nodes. I'd expect Java to manage that with its default settings, and in my tests it does. For millions of nodes in a chain I wouldn't rely on it. Then I'd collect the nodes level by level and go through that list backwards."

**Nuance:** Approach 1 has the same depth, and in addition it walks down again in every pass. Repeating a pass does not make it less deep.

## 10. Follow-up questions the interviewer might ask

**"Do only k rounds of deletions, then stop."**
Let each call return the round in which the node disappears: 1 for a target leaf, otherwise 1 + the larger number of its children, or "never" if the value differs or a child never goes. Delete a node if its number is at most k. O(n) time, O(h) space, for every k.

**"Return how many nodes were deleted."**
Add 1 to a counter whenever `null` is returned for an existing node. Or count the nodes before and after. O(n) time, O(h) space.

**"Delete every node with the target value, also the inner ones."**
Then the tree falls into several trees. Handle the children first again. If a node is deleted, each child that remains becomes the root of its own tree, and you add it to a list. O(n) time, O(h) space plus the list.

**"Remove all subtrees that contain no 1. The values are 0 and 1."**
It is the same problem with target 0. A subtree without a 1 consists of 0s only, and those are exactly the subtrees that disappear. O(n) time, O(h) space.

**"The input must not be changed."**
Build a new tree. Each call gets the new left and right child first. If both are `null` and the value is the target, return `null`. Otherwise return a new node with these children. O(n) time, and O(n) space for the copy.

**"A node may have any number of children."**
Replace the child list by the list of results that are not `null`. If it is empty and the value is the target, return `null`. O(n) time for n nodes, O(h) call stack.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Deleting by value alone.** A target with a child that stays must stay too.
- **Thinking that one round is enough.** The sentence about the parent is the core of the problem.
- **Saying O(log n) for the call stack.** That holds for balanced trees. A chain needs O(n).
- **Forgetting the root.** It can be deleted, and then the result is `null`.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Checking the node before its children
> Example 3 gives `[1, 2, null, 2]` instead of `[1]`. Example 1 gives `[1, 2, 3, null, null, null, 4]`. Example 2 comes out right, so it does not reveal the mistake.

> [!MISTAKE] Calling the method without using the result
> With `removeLeafNodes(root.left, target);` and no assignment, no link ever changes. Example 1 returns the whole tree, `[1, 2, 3, 2, null, 2, 4]`. The result is right only if there is nothing to delete, or if the tree is a single node.

- **Leaving out the leaf check:** `if (root.val == target) return null;` gives `[1]` for Example 2, because the 3 is deleted together with its child 2. Example 1 comes out right.
- **`||` instead of `&&` between the two child checks:** a node with one child then counts as a leaf. `[2, null, 3]` with target 2 becomes an empty tree.
- **Returning `root` in any case from the public method,** after a helper has done the work: `[2, 2, 2]` with target 2 gives `[2]` instead of an empty tree.

## 12. Pattern recognition

**The pattern:** change a tree from the bottom to the top. Each call finishes its children first and returns what belongs in its place.

**Signals in the problem statement:**

- "Repeat until nothing changes", where one change only affects the parent.
- A rule about leaves, and a deletion that creates new leaves.
- The method returns a root that may differ from the given one.

**Related problems in this list:**

- [[nc-invert-binary-tree|Invert Binary Tree]]: also stores the results of two calls in the links of a node. There the order does not matter.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the same step from asking again at each level to one walk from the bottom.
- [[nc-binary-tree-postorder-traversal|Binary Tree Postorder Traversal]]: the order of this walk, on its own.
- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: the smallest example of a result that comes from both children.

**Takeaway:** when a process repeats until nothing changes, ask whom a change can affect. If it is only the parent, one walk with the children first replaces all repetitions.

## 13. 60-second revision card

**Key insight:** a node can be judged only after its children are finished. So check it after the two calls, not before.

**Invariant:** each call returns the finished subtree, or `null` if nothing of it is left.

**Complexity:** O(n) time, O(h) call stack: about log n for a balanced tree, n for a chain. Repeated passes need O(n · h).

**Code skeleton:**

```java title="Delete target leaves, the body of the method" fragment="public TreeNode removeLeafNodes(TreeNode root, int target)"
if (root == null) return null;
root.left = removeLeafNodes(root.left, target);       // children first
root.right = removeLeafNodes(root.right, target);
boolean leaf = root.left == null && root.right == null;
return leaf && root.val == target ? null : root;
```

**Main traps:**

- Check the node after both calls.
- Store the results in `left` and `right`.
- A target with a remaining child stays.
- The root can disappear: return `null`.

**What to say in one breath:** "Each call returns the finished subtree or null. I finish the left and the right child first and store the results. If the node is a leaf now and has the target value, I return null, otherwise the node. A chain of targets then disappears in one walk. O(n) time, and a call stack as deep as the tree."
