---
problemId: nc-delete-node-in-a-bst
title: Delete Node in a BST
source: neetcode
sourceUrl: https://leetcode.com/problems/delete-node-in-a-bst/
difficulty: medium
patterns: [trees, binary-search-tree, recursion]
relatedLessons: [a6-bst, a6-binary-trees, a6-dfs, a1-recursion]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get the root of a **binary search tree** (BST) and a key. In a BST, all values in the left subtree of a node are smaller than the node's value, and all values in its right subtree are larger. Remove the node whose value is the key, so that the rest is still a BST, and return the root.

If no node has this value, return the tree as it is. The root itself may be the node to remove, so the returned root can be a different node.

Several different trees can be correct. You may return any of them.

The trees below are written level by level, from left to right. A missing child is written as `null`.

**Example 1**

- Input: `root = [5, 3, 6, 2, 4, null, 7]`, `key = 3`
- Output: `[5, 4, 6, 2, null, null, 7]`
- Why: 3 is gone, and 2 and 4 are still on the left of 5, in a valid order. `[5, 2, 6, null, 4, null, 7]` is accepted too.

**Example 2**

- Input: the same tree, `key = 0`
- Output: `[5, 3, 6, 2, 4, null, 7]`
- Why: there is no 0 in the tree, so nothing changes.

**Example 3**

- Input: `root = []`, `key = 0`
- Output: `[]`

**What the problem statement guarantees**

- The tree has between 0 and 10^4 nodes and is a valid BST.
- All values are different. Values and the key lie between −10^5 and 10^5.

The statement also asks: can you do it in time proportional to the height of the tree?

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw this tree: the root 10 has the children 5 and 50. 50 has 30 and 70. 30 has 20 and 40. 70 has 60 and 80. 60 has only a right child, 65.
3. On paper, remove 65, then 60 from a fresh copy, then 50 from a fresh copy. Which one is hard, and why?
4. Write the code for the easy cases first.
5. Then write the hard case and trace it for the key 50.

> [!HINT] Hint 1: a small nudge
> A node without children can disappear. A node with one child leaves one free place and one subtree that needs a place. What is the problem with two children?

> [!HINT] Hint 2: the kind of tool you need
> If a node with two children goes away, some value has to stand between its two subtrees. Which values of the tree are larger than everything on the left and smaller than everything else on the right?

> [!HINT] Hint 3: almost the whole plan
> Take the smallest value of the right subtree. You find it by going right once and then left as far as possible. Put this value into the node that should go, and then remove it from the right subtree. That second removal is easy, because the smallest node has no left child.

**Check yourself before revealing the walkthrough**

- [ ] My code removes a leaf, a node with one child and a node with two children
- [ ] It works when the root is removed, and when the tree becomes empty
- [ ] It leaves the tree alone when the key is missing
- [ ] In my drawing, deleting 50 did not lose the 65

## 3. Interview script: understand the problem (≈3 min)

**Me:** I remove one value from a binary search tree and return the root. What if the value isn't there?

**Interviewer:** Then return the tree unchanged.

**Me:** And can the tree be empty?

**Interviewer:** Yes. Then there is nothing to remove.

**Me:** Are the values different? Otherwise I'd have to ask which one to remove, or whether to remove all.

**Interviewer:** All different.

**Me:** After the removal there can be several valid trees. Do you want a certain one?

**Interviewer:** Any valid search tree with the remaining values.

**Me:** May I copy a value from one node into another? Or do other parts of the program hold references to the nodes, so that each node must keep its value?

**Interviewer:** Good question. For now, copying is fine.

**Me:** I'll come back to that at the end. Let me sort out the cases with a drawing.

> The root is 10, with 5 on the left and 50 on the right. 50 has the children 30 and 70. 30 has 20 and 40. 70 has 60 and 80. 60 has one child, 65, on the right.

**Me:** Removing 65 is easy: a leaf, the link to it becomes `null`. Removing 60 is also easy: its only child 65 moves up. 65 is between 50 and 70 as before, so it may stand there. Removing 50 is the hard one. Two subtrees remain, 30 and 70, but the parent 10 has only one link for them.

**Interviewer:** So what do you do?

**Me:** I need one value between the two subtrees. It must be larger than 20, 30 and 40, and smaller than the others on the right. In sorted order that's the next value after 50, so 60. I'd put 60 where 50 was. Then 65 takes the old place of 60.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 10^4 nodes | The empty tree is a real case. A chain of 10^4 nodes is possible, so recursion can be 10^4 calls deep. |
| All values are different | At most one node has the key. Every other comparison says left or right. |
| Values between −10^5 and 10^5 | They fit in an `int`, and I only compare them. |
| Any valid tree is accepted | I may choose how to fill the gap. |
| The follow-up asks for O(height) | I may walk along a path, but not through the whole tree. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A missing key changes nothing | The search needs a clean end at `null`. |
| Values may be copied between nodes | The short solution is allowed. If this changes, I have to move nodes instead. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may change the given tree | The task is to delete, and the root is "possibly updated". |
| Nobody needs the removed node afterwards | I leave it to the garbage collector. |

### Edge cases I will keep in mind

- An empty tree, and a key that is not in the tree.
- A tree with one node, which is removed: the result is empty.
- A leaf, and a node with one child.
- The root with two children, and the root with one child.
- The next larger value is the right child itself, or it sits deeper and has a right child of its own.

## 4. Think out loud: from first idea to best solution

> "I can always read all values, leave one out, and build a new tree. That's O(n), and the statement asks for O(height). So: search for the node, then repair the tree at that place. No child or one child is easy. With two children, one of the two subtrees could be hung under the other. Or a suitable value moves into the gap. The second one keeps the tree flat."

### Approach 1: Rebuild the tree without the key

#### What I say out loud

> "The simple way: write down all values in sorted order, skip the key, and build a new tree from the list. The middle value becomes the root, and the halves become the subtrees. There are no cases to think about. But I touch every node to remove one."

#### Intuition

Walking "left subtree, node, right subtree" through a search tree gives the values from small to large. This is called **inorder traversal** (see [[a6-dfs|Tree DFS]]). A sorted list can be turned back into a search tree. If its middle value stands at the top, everything before it is smaller and everything after it is larger.

#### Algorithm

1. Collect all values except the key with an inorder walk.
2. `build(from, to)`: if the part is empty, return `null`. Otherwise make a node of the middle value and build both subtrees from the two remaining parts.

#### Why it is correct

- The list has exactly the values that should remain. If the key is missing, nothing is skipped.
- **What a call promises:** `build(from, to)` returns a valid search tree with the values of that part. For an empty part that is `null`. For the rest I trust the two calls for shorter parts: the left one has only smaller values, the right one only larger values.

#### Dry run

`root = [10, 5, 50, null, null, 30, 70, 20, 40, 60, 80, null, null, null, null, null, 65]`, `key = 50`

```mermaid title="The example tree; 65 is the right child of 60"
flowchart TD
    A((10)) --> B((5))
    A --> C(["50: delete"])
    C --> D((30))
    C --> E((70))
    D --> F((20))
    D --> G((40))
    E --> H((60))
    E --> I((80))
    H --> J((65))
```

The list without 50 is 5, 10, 20, 30, 40, 60, 65, 70, 80.

| Call | Values in this part | Middle value |
|---|---|---|
| `build(0, 9)` | 5, 10, 20, 30, 40, 60, 65, 70, 80 | 40, the new root |
| `build(0, 4)` | 5, 10, 20, 30 | 20 |
| `build(0, 2)` | 5, 10 | 10, with 5 below it on the left |
| `build(3, 4)` | 30 | 30 |
| `build(5, 9)` | 60, 65, 70, 80 | 70 |
| `build(5, 7)` | 60, 65 | 65, with 60 below it on the left |
| `build(8, 9)` | 80 | 80 |

The calls for the single values 5 and 60 are left out. The result is `[40, 20, 70, 10, 30, 65, 80, 5, null, null, null, 60]`. It is valid, but it has little in common with the old tree.

#### Java code

The judge provides the class `TreeNode`, so no block on this page declares it.

```java title="Approach 1: rebuild the tree without the key"
import java.util.ArrayList;
import java.util.List;

// The judge provides TreeNode.
class Solution {
    public TreeNode deleteNode(TreeNode root, int key) {
        List<Integer> values = new ArrayList<>();
        collect(root, key, values);
        return build(values, 0, values.size());
    }

    /** Adds all values except the key, from small to large. */
    private static void collect(TreeNode node, int key, List<Integer> values) {
        if (node == null) {
            return;
        }
        collect(node.left, key, values);
        if (node.val != key) {
            values.add(node.val);
        }
        collect(node.right, key, values);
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

**O(n)**, where n is the number of nodes: one walk and one new node per remaining value. For n = 10^4 that is a few tens of thousands of steps, far below the rough guide of 10^8 per second. But it does not meet the follow-up, and it costs the same if the key is not in the tree.

#### Space complexity

**O(n) auxiliary space** for the list and the new nodes. The walk needs O(h) call stack, where h is the height of the tree.

#### The bridge to the next approach

> "Only one value goes away, and still every node is replaced. The search tree lets me find the node along one path. After that, everything outside its subtree can stay. So the question is small: what do I put in the place of this one node?"

> "No children: nothing. One child: that child. Two children: I have two subtrees and one link. The simplest idea is to keep one of them in the free place and hang the other one under it."

### Approach 2: Hang the left subtree under the right one (the tree can grow deeper)

#### What I say out loud

> "For two children I use the right subtree as the replacement. The left subtree still needs a place. All its values are smaller than everything on the right. So it belongs under the smallest node on the right, as its left child. That place is free, because the smallest node has no left child."

#### Intuition

All values on the left of the removed node are smaller than all values on its right. So the whole left subtree can be attached at the far left end of the right subtree.

```text
          50                              70
        /    \                          /    \
      30      70          ->          60      80
     /  \    /  \                    /  \
   20   40  60   80                30    65
              \                   /  \
               65               20    40
```

Notice how the subtree of 30 moved as one piece. But it is lower than before: 20 and 40 were two levels below the top, and now they are three levels below it.

#### Algorithm

`deleteNode(root, key)` returns the root of this subtree without the key.

1. If the subtree is empty, return `null`. The key is not here.
2. If the key is smaller than the node's value, store the result of the call for the left subtree as the left child. If it is larger, do the same on the right. Return the node.
3. If the node has the key:
   - without a left child, return the right child (which may be `null`);
   - without a right child, return the left child;
   - otherwise find the smallest node of the right subtree, hang the left subtree on its left, and return the right child.

#### Why it is correct

**What a call promises:** it returns the root of a valid search tree with all values of this subtree except the key. The caller stores what comes back. So a call can replace its own node by returning another one, without knowing the parent.

- **Empty:** nothing to remove, so `null` is right.
- **Key on one side:** I trust the call for that smaller subtree. It returns only values that were on this side before, so the node on top still separates left from right.
- **At most one child:** that child's subtree has all remaining values and is already valid.
- **Two children:** the left subtree goes to a place that is smaller than everything else in the right subtree. Its values are smaller than all of them. So the order is kept.

#### Dry run

The example tree, `key = 50`

| Step | What happens |
|---|---|
| call for 10 | 50 > 10: go right |
| call for 50 | found, two children |
| look for the smallest on the right | 70, then 60; 60 has no left child: stop |
| `60.left = 30` | the subtree 30, 20, 40 now hangs under 60 |
| return 70 | the call for 10 stores 70 as its right child |

The result is `[10, 5, 70, null, null, 60, 80, 30, 65, null, null, 20, 40]`.

#### Java code

```java title="Approach 2: hang the left subtree under the right one"
// The judge provides TreeNode.
class Solution {
    public TreeNode deleteNode(TreeNode root, int key) {
        if (root == null) {
            return null;                             // the key is not in the tree
        }
        if (key < root.val) {
            root.left = deleteNode(root.left, key);
        } else if (key > root.val) {
            root.right = deleteNode(root.right, key);
        } else {
            return joinChildren(root);               // this node goes away
        }
        return root;
    }

    /** One search tree out of the two subtrees of node. */
    private static TreeNode joinChildren(TreeNode node) {
        if (node.left == null) {
            return node.right;
        }
        if (node.right == null) {
            return node.left;
        }
        TreeNode smallest = node.right;
        while (smallest.left != null) {
            smallest = smallest.left;
        }
        smallest.left = node.left;
        return node.right;
    }
}
```

#### Time complexity

**O(h)**: the search goes down one path, and the walk to the smallest node continues below it. Together that is at most one path from the root to the bottom. In a chain, h is n − 1, so the worst case is O(n).

But h is the height at this moment. Joining can put one subtree below the other, and so the height can nearly double. I tried it with a balanced tree of 1023 nodes and height 9. After deleting the root once, the height was 17. After deleting the current root five more times, it was 42. Each later operation pays for that.

#### Space complexity

**O(h) auxiliary space** for the waiting calls of the search. Joining needs O(1).

#### The bridge to the next approach

> "The time for one deletion is fine. The damage is the shape: a whole subtree sinks to the bottom. What I really need at the free place is only one value that separates left from right. The smallest value on the right does that, and it sits at the end of a path, where it is easy to take out. So I leave both subtrees where they are and bring up this one value."

### Approach 3: Copy the next larger value, then delete it below (recommended)

#### What I say out loud

> "The first steps are the same: search, and handle at most one child by returning the other side. With two children, I find the smallest value in the right subtree. I write it into this node, so the key is overwritten. Now this value is in the tree twice. So I delete it from the right subtree, with the same method. That second deletion is an easy case, because the smallest node has no left child."

#### Intuition

In sorted order, the values around 50 are … 40, **50**, 60, 65 …. If 50 goes away, its neighbour 60 can take over its role. 60 is larger than everything on the left of 50, and smaller than everything else on the right. This neighbour is called the **inorder successor** (see [[a6-bst|Binary Search Trees]]). For a node with a right subtree, it is the smallest value in that subtree.

```text
start                   copy 60 up              delete 60 below

      50                      60                      60
    /    \                  /    \                  /    \
  30      70              30      70              30      70
 /  \    /  \            /  \    /  \            /  \    /  \
20  40  60   80         20  40  60   80         20  40  65   80
          \                       \
           65                      65
```

Notice the middle picture. 60 appears twice for a moment. The tree is repaired by the second deletion, and there 60 has only one child, so 65 moves up. No subtree sank. The tree can't get higher this way, because no node ends up deeper than before.

The mirrored choice works too: the largest value of the left subtree, the **inorder predecessor**.

#### Algorithm

1. Empty subtree: return `null`.
2. Key smaller or larger: store the result of the call for that side. Return the node.
3. Key found, no left child: return the right child. No right child: return the left child.
4. Key found, two children: let `next` be the smallest value of the right subtree. Write it into the node. Delete `next` from the right subtree. Return the node.

#### Why it is correct

The promise of a call is the same as in Approach 2: it returns a valid search tree without the key. The empty case, the search and the cases with at most one child are unchanged. The new part is the case with two children:

- **The order is right.** `next` comes from the right subtree, so it is larger than the old key and larger than everything on the left. It is the smallest on the right, so after its removal everything there is larger than it.
- **The values are right.** The key was overwritten. `next` was added once and removed once.
- **It ends.** The second deletion works on a smaller subtree. It ends in one of the easy cases, because a smallest node with a left child would not be the smallest.

**The 30-second version to say to the interviewer:**

> "I search for the key like in any search tree. With at most one child, the other child takes the node's place. With two children, I need a value that separates both sides, and that's the next larger one: the leftmost node of the right subtree. I copy it up and delete it below. There it has no left child, so that's the easy case. Everything happens on one path, so it's O(height)."

#### Dry run

The example tree, `key = 50`. Indentation shows which call is inside which.

```text
delete 50 at 10:   50 > 10, go right
  delete 50 at 50:   found, two children
    smallest value on the right: 70 -> 60, so next = 60
    write 60 into this node
    delete 60 at 70:   60 < 70, go left
      delete 60 at 60:   found, no left child: return 65
    70.left = 65                      return 70
  right child = 70 (as before)        return this node, now 60
10.right = the same node as before    return 10
```

The result is `[10, 5, 60, null, null, 30, 70, 20, 40, 65, 80]`. The height was 4 and is now 3.

#### Java code

```java title="Approach 3: copy the successor, then delete it (recommended)"
// The judge provides TreeNode.
class Solution {
    public TreeNode deleteNode(TreeNode root, int key) {
        if (root == null) {
            return null;                             // the key is not in the tree
        }
        if (key < root.val) {
            root.left = deleteNode(root.left, key);
        } else if (key > root.val) {
            root.right = deleteNode(root.right, key);
        } else if (root.left == null) {
            return root.right;                       // a leaf, or only a right child
        } else if (root.right == null) {
            return root.left;                        // only a left child
        } else {
            int next = smallestValue(root.right);    // two children: the next larger value
            root.val = next;
            root.right = deleteNode(root.right, next);
        }
        return root;
    }

    private static int smallestValue(TreeNode node) {
        while (node.left != null) {
            node = node.left;
        }
        return node.val;
    }
}
```

#### Time complexity

**O(h)**, where h is the height of the tree. The search goes down to the key. Then the part from there to the successor is walked twice: once to read its value, once to delete it. The second deletion never starts a third walk, because it ends in an easy case. So it is at most about 2h steps. That is O(log n) in a balanced tree and O(n) in a chain.

I counted the worst shape for n = 10^4: the root has two children, and the successor is at the bottom of a chain. That took 19,996 steps for a height of 9997.

#### Space complexity

**O(h) auxiliary space** on the call stack: about log₂ n waiting calls in a balanced tree, up to n in a chain. I ran the maximum, chains of 10^4 nodes in both directions. They finish with the default settings of OpenJDK 17 on my laptop, but the possible depth depends on the JVM and its settings.

#### The bridge to the next approach

> "That's the version I'd hand in. Two properties can still matter in a real program. It copies a value from one node to another. If a node held a large record, or if other code kept a reference to it, that would be wrong or expensive. And it uses the call stack. Both go away if I walk with a loop and move the successor node itself."

### Alternative: Move the successor node, with a loop (when nodes must keep their values)

#### What I say out loud

> "I don't touch any value. I take the successor node out of its place and put it where the deleted node was. For that I need two parents: the parent of the deleted node and the node above the successor. There is one special case. If the successor is the right child itself, it already has the correct right subtree."

#### Intuition

Moving node 60 into the place of 50 takes four links:

```text
          10
            \  (4)
             50 .......... 60 comes here
           /    \
         30      70        (1) 70.left  = 65   the gap below is closed
                /  \       (2) 60.right = 70
              60    80     (3) 60.left  = 30
                \          (4) 10.right = 60
                 65
```

Notice the order. Link (1) must come before link (2). Link (2) overwrites `60.right`, and until then this is the only link to 65.

#### Algorithm

1. Walk down to the key with `node`, and keep `parent` one step behind. If the key is missing, return `root`.
2. Find the replacement:
   - at most one child: the other child;
   - two children: go right once, then left to the end. `next` is the last node, `above` the one before it.
   - If `above` is not the deleted node itself, do links (1) and (2).
   - Do link (3). `next` is the replacement.
3. If there is no parent, the replacement is the new root. Otherwise do link (4) on the side where the node was.

#### Why it is correct

The resulting tree is the same as in Approach 3, so the order argument is the same. It remains to check that no subtree gets lost. The deleted node had two subtrees. The left one gets `next` as its parent, the right one too. The successor had at most a right subtree, and that takes its old place. If the successor is the right child itself, its right subtree stays with it, and there is no gap to close.

#### Dry run

The example tree, `key = 50`

| Step | `parent` | `node` | `above` | `next` | Link written |
|---|---|---|---|---|---|
| search | 10 | 50 | | | |
| go right once | 10 | 50 | 50 | 70 | |
| go left | 10 | 50 | 70 | 60 | |
| 60 has no left child | 10 | 50 | 70 | 60 | `70.left = 65` |
| | 10 | 50 | 70 | 60 | `60.right = 70` |
| | 10 | 50 | 70 | 60 | `60.left = 30` |
| back in the main method | 10 | 50 | | | `10.right = 60` |

The result is `[10, 5, 60, null, null, 30, 70, 20, 40, 65, 80]`, as in Approach 3.

#### Java code

```java title="Alternative: move the successor node, with a loop"
// The judge provides TreeNode.
class Solution {
    public TreeNode deleteNode(TreeNode root, int key) {
        TreeNode parent = null;
        TreeNode node = root;
        while (node != null && node.val != key) {
            parent = node;
            node = key < node.val ? node.left : node.right;
        }
        if (node == null) {
            return root;                             // the key is not in the tree
        }
        TreeNode replacement = replacementFor(node);
        if (parent == null) {
            return replacement;                      // the root was removed
        }
        if (parent.left == node) {
            parent.left = replacement;
        } else {
            parent.right = replacement;
        }
        return root;
    }

    /** The root of the subtree of node after node itself is taken out. */
    private static TreeNode replacementFor(TreeNode node) {
        if (node.left == null) {
            return node.right;
        }
        if (node.right == null) {
            return node.left;
        }
        TreeNode above = node;
        TreeNode next = node.right;                  // will be the successor
        while (next.left != null) {
            above = next;
            next = next.left;
        }
        if (above != node) {                         // the successor is not the right child itself
            above.left = next.right;                 // first save the right subtree of next
            next.right = node.right;
        }
        next.left = node.left;
        return next;
    }
}
```

#### Time complexity

**O(h)**: one path from the root through the deleted node to its successor, walked once. Then at most four links.

#### Space complexity

**O(1) auxiliary space**: a few references. No recursion, so a long chain is no problem.

## 5. Comparison table

n = number of nodes, h = height of the tree in links (about log₂ n if balanced, n − 1 for a chain). Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Rebuild without the key | O(n) | O(n) | O(n) |
| 2. Hang the left subtree under the right one | O(h) | O(h), up to O(n) | O(h) call stack |
| 3. Copy the successor, delete it below | O(h) | O(h), up to O(n) | O(h) call stack |
| Alternative: move the successor node | O(h) | O(h), up to O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Rebuild without the key | No cases; the result is balanced | O(n), all nodes are new | When you delete many values at once |
| 2. Hang the left subtree under the right one | Easy to see and to code; nodes keep their values | The height can nearly double with one deletion | As a step in the explanation |
| 3. Copy the successor, delete it below | Short; the tree never gets higher; reuses its own easy case | Copies a value; walks part of the path twice | The answer |
| Alternative: move the successor node | O(1) memory; nodes keep their values | Four links in the right order, two special cases | When nodes hold large records or are referenced from outside |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The three cases are visible in the code, and the hard case is reduced to an easy one. Say that you know the version that moves nodes, and why somebody might need it.

**Is it optimal?** In time, yes, for a plain tree: the node must be found, and the only way to it is its path. In the worst case that is h steps. In memory, no: the loop version needs O(1). In an interview the shorter code is worth more than the saved stack, unless the tree can be very deep.

**When another one is better in practice:** in real programs, nodes often hold a key and a large value, and iterators point to nodes. Then moving nodes is safer. If deletions and insertions go on for long, use a self-balancing tree. In Java that is `TreeMap`.

**When to stop:** after a trace with two children where the successor has a right child. That is the case in which mistakes show.

## 7. Interview script: code it and test it

### What I say while coding

> "The method returns the root of the subtree after the deletion. So every recursive call is written as an assignment to a child."

> "First `null`: the key isn't here. Then the two search cases."

> "Now the node is found. If there is no left child, I return the right one. That covers a leaf too, because then the right child is `null`. If there is no right child, I return the left one."

> "Two children: I look up the smallest value on the right and write it into this node. Then I delete that value from the right subtree. It has to be the successor's value here, not the key."

> "At the end I return `root`, for all cases that didn't return already."

### Testing out loud

**Normal case:** the tree `[5, 3, 6, 2, 4, null, 7]` with key 3. 3 < 5, so go left. 3 is found with two children. The smallest on its right is 4. Write 4, then delete 4 from the right subtree. That is a leaf, so the result is `null`. The tree is `[5, 4, 6, 2, null, null, 7]`. Correct.

**The key is missing:** key 0. The calls go to 5, 3, 2 and then to `null`. Each one writes back the child that it already had. Nothing changes. Correct.

**Empty tree:** `null` comes back at once. Correct.

**One node:** `[5]` with key 5. No left child, so return the right one, `null`. The tree is empty. Correct.

**A leaf:** key 2. The call for 2 returns `null`, and 3 stores it as its left child: `[5, 3, 6, null, 4, null, 7]`. Correct.

**One child:** key 6. It has no left child, so 7 comes back and becomes the right child of 5: `[5, 3, 7, 2, 4]`. Correct.

**The root with two children:** key 5. The successor is 6, the right child itself. Write 6 into the root, then delete 6 from the right subtree: 7 comes back. The tree is `[6, 3, 7, 2, 4]`. Correct.

**The root with one child:** `[5, 3]` with key 5. No right child, so the left child 3 is returned. The new root is 3. Correct.

**The successor sits deeper and has a right child:** the example tree with key 50, as in the dry run. 65 is still there. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Missing key, any valid tree, may values be copied? |
| Draw the cases | 4 min | Leaf, one child, two children in one drawing |
| Two children | 5 min | Which value can fill the gap, and why its own removal is easy |
| Code | 7 min | Approach 3 |
| Trace | 6 min | Two children with a deeper successor, the root, a missing key |
| Challenges | 8 min | Height, copying against moving |
| Reserve | the rest | Loop version or a follow-up |

**Where the time should go:** into the drawing, before any code. Someone who starts coding with "if left is null and right is null" often finds the hard case with ten minutes left.

**If you get stuck:**

1. Code the search and the cases with at most one child. That is already a working solution for many trees.
2. For two children, write the values in sorted order and cross out the key. Look at its neighbours.
3. If the successor confuses you, use Approach 2. It is correct and O(h). Say that it can make the tree deeper.

## 9. Interviewer challenges

### About correctness

#### Why does deleting the successor not lead to the hard case again?

**What they are testing:** whether you see why the recursion ends quickly.

**How to reason:** what do I know about the smallest node of a subtree?

**What I say:** "The successor is the smallest node on the right. If it had a left child, that child would be smaller, and then the successor wouldn't be the smallest. So it has at most a right child, and its deletion returns that child."

**Nuance:** this argument needs a node with a right subtree. In general the inorder successor of a node without a right child is one of its ancestors. That case never comes up here, because I only look for the successor when there are two children.

#### Could you take the largest value of the left subtree instead?

**What they are testing:** whether you understood the reason, or learned one recipe.

**How to reason:** which condition must the replacing value satisfy?

**What I say:** "Yes. It has to be larger than the rest of the left side and smaller than the whole right side. In sorted order, the key has two neighbours, and both satisfy that. For Example 1 and the key 3, the left neighbour is 2. That gives `[5, 2, 6, null, 4, null, 7]`, the other accepted answer."

**Nuance:** always taking the same side removes nodes from one side only. Over many random insertions and deletions that can make the tree lopsided. Some implementations alternate between the two sides. A guarantee needs a self-balancing tree.

### About implementation

#### You copy a value. When is that a problem?

**What they are testing:** whether you think of a node as more than a number.

**How to reason:** who else could hold a reference to a node?

**What I say:** "Suppose other code holds a reference to the node with 60. After my deletion of 50, the old 60 node is no longer in the tree, and the node that was 50 now says 60. So the reference points to a node that was removed, although nobody deleted 60. The version that moves the node has no such effect. Only the deleted node leaves the tree."

**Nuance:** the second cost is the copy itself, if a node holds a lot of data by value. In Java a field usually holds a reference, so the copy is cheap. The problem of outside references remains.

#### Does deletion keep the tree balanced?

**What they are testing:** whether you overstate what O(h) means.

**How to reason:** separate one deletion from many.

**What I say:** "One deletion with the successor never makes the tree higher, because no node moves down. But it can make it less even. If I delete all nodes on one side, the rest is not balanced any more. So O(h) stays true, but h is no longer close to log n. Balanced trees repair the shape after each deletion, with rotations."

**Nuance:** compare this with Approach 2, where one deletion raised the height from 9 to 17 in my test with 1023 nodes.

## 10. Follow-up questions the interviewer might ask

**"Do it without recursion."**
The Alternative: keep the parent while searching, then set the links by hand. O(h) time, O(1) memory. If copying is allowed, it gets shorter: copy the successor's value, and unlink the successor from the node above it.

**"Delete all values between lo and hi."**
Work from the bottom up. First fix both subtrees with the same call. Then, if the node itself is in the range, remove it by joining its two subtrees. O(n) time is a safe bound, O(h) memory. Whole subtrees outside the range can be skipped.

**"Values can occur several times."**
Store a counter in each node. A deletion lowers the counter, and the node is removed only when it reaches 0. O(h) time.

**"Each node also stores the size of its subtree."**
Lower the size of each node on the path by one, also on the way to the successor. First check that the key exists, or correct the sizes on the way back up. O(h) time. [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]] shows what the sizes are good for.

**"Many threads read the tree while you delete."**
Mark the node as deleted instead of removing it, and let searches skip marked nodes. Remove them later in one rebuild, as in Approach 1. A deletion takes O(h) time, and the marks need O(n) memory. The marked nodes still count for the height until the rebuild.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting with the code for a leaf and hoping for the rest.** Draw a node with two children first. It decides the structure of the solution.
- **Filling the gap with the right child.** 70 in the place of 50 is allowed only if 70 has no left child. Otherwise two subtrees compete for `70.left`.
- **Taking the smallest value of the whole tree as the successor.** It must be the smallest of the right subtree.

### Implementation mistakes

Every result below comes from running the mistake on the example tree with key 50.

> [!MISTAKE] Copying the successor up and not deleting it
> The result is `[10, 5, 60, null, null, 30, 70, 20, 40, 60, 80, null, null, null, null, null, 65]`. The value 60 is in the tree twice.

> [!MISTAKE] Deleting the old key from the right subtree
> `deleteNode(root.right, key)` instead of `deleteNode(root.right, next)` looks for 50, which isn't there any more. The result is the same tree with 60 twice.

> [!MISTAKE] Forgetting the right child of the successor
> A loop version that writes `above.left = null` instead of `above.left = next.right` gives `[10, 5, 60, null, null, 30, 70, 20, 40, null, 80]`. The 65 is lost. If the successor is a leaf, the mistake does not show.

- **Leaving out the check `above != node` in the loop version:** for `[5, 3, 6, 2, 4, null, 7]` and key 5, node 6 becomes its own right child. A walk through the tree then never ends.
- **Calling `deleteNode(root.left, key)` without storing the result.** A child that should disappear stays linked.
- **Moving the right child up and dropping the left subtree** when the right child has a left child already: 20, 30 and 40 are gone, and the result is `[10, 5, 70, null, null, 60, 80, null, 65]`.

## 12. Pattern recognition

**The pattern:** find a node along one path, then turn the hard case into an easy one by exchanging the node with its neighbour in sorted order.

**Signals in the problem statement:**

- "Binary search tree" and a change to one value.
- "Return the root, possibly updated". It suggests a method that returns the new root of each subtree.
- A required time of O(height), which rules out any walk through the whole tree.

**Related problems in this list:**

- [[nc-insert-into-a-bst|Insert into a BST]]: the same walk and the same "return the subtree" style, without the hard case.
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: the inorder that defines the successor.
- [[nc-validate-bst|Validate BST]]: a good test for the result of a deletion.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End of List]]: closing a gap in a chain of links, with the head as special case.

**Takeaway:** when something can't be removed where it is, exchange it with something that can. The neighbour in sorted order always has at most one child when the node has two.

## 13. 60-second revision card

**Key insight:** a node with two children is replaced by the smallest value of its right subtree. That value is easy to delete, because its node has no left child.

**Invariant:** each call returns a valid search tree with the values of its subtree except the key.

**Complexity:** O(h) time, O(h) call stack. With a loop O(1) memory. h is n − 1 for a chain.

**Code skeleton:**

```java title="Delete, the body of the method" fragment="public TreeNode deleteNode(TreeNode root, int key)"
if (root == null) return null;
if (key < root.val) root.left = deleteNode(root.left, key);
else if (key > root.val) root.right = deleteNode(root.right, key);
else {
    if (root.left == null) return root.right;
    if (root.right == null) return root.left;
    TreeNode next = root.right;
    while (next.left != null) next = next.left;
    root.val = next.val;
    root.right = deleteNode(root.right, next.val);
}
return root;
```

**Main traps:**

- Store the result of every recursive call.
- After the copy, delete the successor's value, not the key.
- The successor can have a right child, and it must not get lost.
- The removed node can be the root.

**What to say in one breath:** "I search for the key. With at most one child, the other child takes its place. With two, I copy the smallest value of the right subtree into the node and delete that value below, where it has no left child. Each call returns the root of its subtree, so the parent stores the change. That's O(height) time."
