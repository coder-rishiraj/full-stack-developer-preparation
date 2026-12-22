---
problemId: nc-diameter-of-binary-tree
title: Diameter of Binary Tree
source: neetcode
sourceUrl: https://leetcode.com/problems/diameter-of-binary-tree/
difficulty: easy
patterns: [trees, recursion, depth-first-search, breadth-first-search]
relatedLessons: [a6-diameter, a6-height-depth, a6-path-problems, a6-dfs, a6-bfs]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get the root of a binary tree. Take any two nodes and walk from one to the other along the connections of the tree. Count the connections you use. Return the largest count that is possible.

This number is called the **diameter** of the tree. The connections are called **edges**. The longest walk may go through the root, but it does not have to.

**Example 1**

- Input: `root = [1, 2, 3, 4, 5]`
- Output: `3`
- Why: from node 4 to node 3 you go 4 – 2 – 1 – 3. That is 3 edges. From 5 to 3 it is also 3. No other pair is farther apart.

**Example 2**

- Input: `root = [1, 2]`
- Output: `1`
- Why: there are two nodes and one edge between them.

The input lists the tree level by level, from left to right. `null` marks a missing child.

**What the problem statement guarantees**

- The tree has between 1 and 10^4 nodes, so it is never empty.
- Every value is between −100 and 100.
- The length of a path is its number of edges.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The code is short, but one wrong assumption about the root breaks it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw a tree in which the longest path stays away from the root.
3. Describe a slow method that cannot be wrong.
4. In your drawing, mark the highest node of the longest path. What do you see on its left and on its right?
5. Write the code, and test it with one node and with your drawing.

> [!HINT] Hint 1: a small nudge
> Every path has one node that is closest to the root. Ask a smaller question: what is the longest path that has its highest point at this node?

> [!HINT] Hint 2: the kind of tool you need
> From its highest point, the path goes down on the left as far as possible, and down on the right as far as possible. How far you can go down is the height of a side. So you need heights, at every node.

> [!HINT] Hint 3: almost the whole plan
> Write one method that returns the height of a subtree, counted in nodes, by calling itself for the two children. Before it returns, it adds the two heights and keeps the largest sum of all nodes in a field. The sum is a number of edges.

**Check yourself before revealing the walkthrough**

- [ ] One node gives 0
- [ ] My code finds a longest path that does not touch the root
- [ ] I count edges, not nodes
- [ ] I can say how often my code visits a node in a chain

## 3. Interview script: understand the problem (≈3 min)

**Me:** I look for the two nodes that are farthest apart. The distance is the number of edges between them, not the number of nodes on the way?

**Interviewer:** Edges. A path with four nodes has length 3.

**Me:** So a tree with one node gives 0. May the path go up and then down again?

**Interviewer:** Yes, it follows the connections in both directions. But it can't use a node twice.

**Me:** Does it have to go through the root? Or end at leaves?

**Interviewer:** Neither is required.

**Me:** A longest path will still end at a leaf, or at a root with one child, because otherwise I could make it longer. But I won't need that. Let me draw a case where the root is not on the path.

```text
          1
         /
        2
       / \
      3   4
     /     \
    5       6
```

**Me:** From node 1 the farthest nodes are 5 and 6, with 3 edges. But from 5 to 6 it's 5 – 3 – 2 – 4 – 6, and that's 4 edges. The path turns at node 2, below the root.

**Interviewer:** Right. So what's the answer for this tree?

**Me:** 4. And I learn that I have to consider every node as the turning point, not only the root.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 10^4 nodes | The root is never `null`. There are about 5 × 10^7 pairs of nodes. Walking the whole tree from every node is about 10^8 steps: slow, but possible. |
| −100 ≤ `Node.val` ≤ 100 | The values play no role. They may repeat, so I cannot use them to name a node. |
| The length counts edges | One node gives 0. This decides whether a `+ 1` belongs in the code. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The path need not touch the root | One calculation at the root is not enough. |
| The path may go up and down, but uses no node twice | It can turn only once, because each node has only one parent. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the length is needed, not the path | The method returns an `int`. Returning the path is a follow-up. |
| The tree should not be changed | The caller only asks a question. |
| The method may be called more than once on the same object | A field must be reset at the start. |

### Edge cases I will keep in mind

- One node: 0.
- Two nodes: 1.
- A chain: the path goes from one end to the other, n − 1 edges.
- The longest path does not touch the root.
- Equal values in many nodes.

## 4. Think out loud: from first idea to best solution

> "The definition speaks about pairs of nodes. So the first version walks from every node to all others. That is quadratic. Then I look at the shape of a path: it goes up, turns once, and goes down. So for each turning point the best path is made of two heights. And the heights of all nodes can be computed in one walk."

### Approach 1: Walk through the tree from every node (slow)

#### What I say out loud

> "A path connects two nodes. I start at each node, find out how far all other nodes are, and keep the largest distance. The tree only has links down to the children, so first I build a list of neighbours for each node, with the parent in it. Then I can walk in all directions."

#### Intuition

If you forget the root for a moment, a tree is a set of nodes with connections: a **graph** without cycles. To find the distances from one node, go outwards in rings. First all neighbours, then their neighbours, and so on. This is **breadth-first search** ([[a6-bfs|BFS]]). A node that is reached in ring 3 has distance 3.

A **queue** keeps the order: nodes that were found first are processed first. So the node that comes out last belongs to the outermost ring. Its distance is the largest.

#### Algorithm

1. Number the nodes level by level: 0, 1, 2, … For each node, store the numbers of its children and of its parent.
2. For each node as the start, run a breadth-first search and take the distance of the last node.
3. Return the largest of these distances.

#### Why it is correct

- **Distances:** between two nodes of a tree there is only one path. So the ring in which a node is found is the length of that path.
- **No pair is missed:** a longest path has two ends. When the search starts at one of them, it finds the other.
- **Nothing is too large:** every distance that is compared belongs to a real pair of nodes.

#### Dry run

`root = [1, 2, null, 3, 4, 5, null, null, 6]`, the tree from the interview.

| Start | Distances to 1, 2, 3, 4, 5, 6 | Last node found | Its distance | `best` |
|---|---|---|---|---|
| 1 | 0, 1, 2, 2, 3, 3 | 6 | 3 | 3 |
| 2 | 1, 0, 1, 1, 2, 2 | 6 | 2 | 3 |
| 3 | 2, 1, 0, 2, 1, 3 | 6 | 3 | 3 |
| 4 | 2, 1, 2, 0, 3, 1 | 5 | 3 | 3 |
| 5 | 3, 2, 1, 3, 0, 4 | 6 | 4 | 4 |
| 6 | 3, 2, 3, 1, 4, 0 | 5 | 4 | 4 |

The answer is 4. The path between 5 and 6 was found twice, once from each end.

#### Java code

```java title="Approach 1: walk through the tree from every node (only for small trees)"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// TreeNode is provided by the judge.
class Solution {
    public int diameterOfBinaryTree(TreeNode root) {
        List<List<Integer>> neighbours = numberNodes(root);
        int best = 0;
        for (int start = 0; start < neighbours.size(); start++) {
            best = Math.max(best, farthest(neighbours, start));
        }
        return best;
    }

    /** Gives every node a number, level by level, and lists the numbers next to each one. */
    private static List<List<Integer>> numberNodes(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        List<List<Integer>> neighbours = new ArrayList<>();
        nodes.add(root);
        neighbours.add(new ArrayList<>());
        for (int i = 0; i < nodes.size(); i++) {
            TreeNode node = nodes.get(i);
            for (TreeNode child : Arrays.asList(node.left, node.right)) {
                if (child != null) {
                    int number = nodes.size();
                    nodes.add(child);
                    neighbours.add(new ArrayList<>());
                    neighbours.get(i).add(number);       // down to the child
                    neighbours.get(number).add(i);       // and up to the parent
                }
            }
        }
        return neighbours;
    }

    /** The largest number of edges between start and any other node. */
    private static int farthest(List<List<Integer>> neighbours, int start) {
        int n = neighbours.size();
        int[] distance = new int[n];
        Arrays.fill(distance, -1);                       // -1: not reached yet
        int[] queue = new int[n];
        int size = 0;
        queue[size++] = start;
        distance[start] = 0;
        for (int i = 0; i < size; i++) {
            for (int next : neighbours.get(queue[i])) {
                if (distance[next] == -1) {
                    distance[next] = distance[queue[i]] + 1;
                    queue[size++] = next;
                }
            }
        }
        return distance[queue[size - 1]];                // the last one reached is a farthest one
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Each search visits all n nodes and looks at every connection from both sides, 2(n − 1) looks. There are n searches. For n = 10^4 that is 10^8 visits and about 2 × 10^8 looks. With the rough guide of 10^8 simple steps per second, this takes seconds.

#### Space complexity

**O(n) auxiliary space**: the neighbour lists hold 2(n − 1) entries, and each search uses two arrays of length n. There is no recursion.

#### The bridge to the next approach

> "I compare all pairs, but I ignore what a path in a tree looks like. Follow a path from one end. For some steps it goes up. Then it reaches a highest node and goes down. It can never go up again, because that would mean coming back through the same parent. So each path has exactly one highest node, where it turns. If I fix that node, I only need the longest way down on its left and the longest way down on its right. These are heights, and I know how to compute a height."

### Approach 2: Height of both sides at every node (repeated work)

#### What I say out loud

> "For each node I ask: what is the longest path that turns here? It goes down as far as possible on both sides. Its length is the height of the left side plus the height of the right side. The answer is the largest sum over all nodes."

#### Intuition

Let the **height** of a side be the number of nodes on its longest way down. An empty side has height 0. Why is the sum of two heights a number of edges?

```text
        2          the turning point
       / \
      3   4        left side:  nodes 3, 5   height 2
     /     \       right side: nodes 4, 6   height 2
    5       6
                   edges on the left:  2-3, 3-5   also 2
                   edges on the right: 2-4, 4-6   also 2
```

Every node on the way down has one edge above it. So the number of nodes below the turning point equals the number of edges. The path has 2 + 2 = 4 edges. No `+ 1` is needed, because the turning point itself brings no extra edge.

A path that goes only down fits in too. Then one of the two heights is 0.

What does the call for a node promise? `diameterOfBinaryTree(node)` returns the longest path that lies completely in the subtree of `node`. I trust this for the children, because their subtrees are smaller.

#### Algorithm

1. An empty tree has no path: return 0.
2. `through` = height of the left side + height of the right side.
3. `below` = the larger answer of the two children.
4. Return the larger of `through` and `below`.

#### Why it is correct

- Every path has exactly one highest node, so it is counted at that node.
- Among the paths with the highest node v, none is longer than `through`: on each side it can have at most as many nodes as the height of the side.
- `through` is reached by a real path. Take the longest way down on each side. The two ways have no node in common, since they are in different subtrees.
- So the maximum over all nodes is the diameter.

#### Dry run

The same tree. The rows are in the order in which the calls start.

| Node | Height left | Height right | Path that turns here |
|---|---|---|---|
| 1 | 3 | 0 | 3 |
| 2 | 2 | 2 | 4 |
| 3 | 1 | 0 | 1 |
| 5 | 0 | 0 | 0 |
| 4 | 0 | 1 | 1 |
| 6 | 0 | 0 | 0 |

The largest number is 4, at node 2. The root alone would say 3. The method `height` was called 34 times, for a tree with 6 nodes.

#### Java code

```java title="Approach 2: height of both sides at every node"
// TreeNode is provided by the judge.
class Solution {
    public int diameterOfBinaryTree(TreeNode root) {
        if (root == null) {
            return 0;
        }
        int through = height(root.left) + height(root.right);    // edges of the path that turns here
        int below = Math.max(diameterOfBinaryTree(root.left), diameterOfBinaryTree(root.right));
        return Math.max(through, below);
    }

    /** Number of nodes on the longest way down from this node; 0 for an empty tree. */
    private static int height(TreeNode node) {
        if (node == null) {
            return 0;
        }
        return 1 + Math.max(height(node.left), height(node.right));
    }
}
```

#### Time complexity

**O(n · h)**, where h is the height of the tree. `height` visits a node once for each node above it, and there are at most h − 1 of those.

- For a balanced tree that is O(n log n). A complete tree with 10^4 nodes needs 247,262 calls of `height` (counted).
- For a chain, h = n, so it is O(n²). A chain of 10^4 nodes needs 100,010,000 calls. Unlike a check that may stop early, this method always has to look at every node.

#### Space complexity

**O(h) auxiliary space** for the waiting calls: about 14 for a complete tree with 10^4 nodes, and up to 10^4 for a chain.

#### The bridge to the next approach

> "At node 1 I call `height` for node 2. To answer, that call needs the heights of 3 and 4, both 2. It takes the larger one, adds 1, and forgets them. Right after that I go to node 2 and ask for the same two heights again. But their sum, 4, was within reach inside the first call. I could store all heights in a map. It's simpler to use them when they are there: inside `height`, add the two numbers and remember the largest sum. Then one walk does everything."

### Approach 3: One walk that returns the height and records the path (recommended)

#### What I say out loud

> "I write the height method and add one line to it. When it knows the heights of both sides, it adds them and updates a maximum. What it returns stays the height. So there are two different numbers. The sum is a finished path, it goes into the maximum. The height is what the parent can continue with."

#### Intuition

This is the main point of the problem: **what a call returns is not what it records.**

- **Returned:** 1 + the larger height. It is one way down from this node. The parent can add itself on top and make it longer.
- **Recorded:** left + right. It is a path that turns at this node. The parent cannot add itself to it, because the turning point already uses its links to both children. With the parent it would have three neighbours on the path, and a path does not branch.

```text
            1
            |            the parent can continue
            2            ONE side:   1 - 2 - 3 - 5
          /   \
         3     4         it cannot continue the path
        /       \        5 - 3 - 2 - 4 - 6,
       5         6       which already turns at 2
```

The children are finished before the node itself. That order is called **postorder** ([[a6-dfs|Depth-First Search]]).

#### Algorithm

1. Set the record `longest` to 0.
2. `height(node)`: for `null` return 0.
3. Get the heights of the left and of the right side.
4. If their sum is larger than `longest`, store it.
5. Return 1 + the larger height.
6. After `height(root)`, `longest` is the answer.

#### Why it is correct

- **The returned number is the height.** For `null` it is 0. For a node it is one more than the taller side. The new line does not change that.
- **After the call for a node, `longest` is at least as large as every path inside its subtree.** Such a path turns at the node itself or further down. The first kind is covered by `left + right`. The second kind was covered by the calls for the children.
- `longest` never gets too large, because each sum belongs to a real path.
- For the root, "every path in its subtree" means every path in the tree.

**The 20-second version to say to the interviewer:**

> "Every path has one highest node. The best path there has as many edges as the heights of the two sides together, counted in nodes. I compute the heights bottom-up. At each node I record left plus right in a maximum, and return one plus the larger of them. Each node is visited once: O(n) time, and O(h) for the stack."

#### Dry run

The same tree. The rows are in the order in which the calls finish. Calls with `null` return 0.

| Node | `left` | `right` | Path that turns here | `longest` | Returns |
|---|---|---|---|---|---|
| 5 | 0 | 0 | 0 | 0 | 1 |
| 3 | 1 | 0 | 1 | 1 | 2 |
| 6 | 0 | 0 | 0 | 1 | 1 |
| 4 | 0 | 1 | 1 | 1 | 2 |
| 2 | 2 | 2 | 4 | **4** | 3 |
| 1 | 3 | 0 | 3 | 4 | 4 |

Look at the row of node 2. It records 4 and returns 3. At node 1 the sum is only 3, so the record stays. The same as a picture:

```mermaid title="Returned height (goes up) and recorded path (stays) at each node"
flowchart TD
    A["1: returns 4, path 3"] --> B["2: returns 3, path 4 (record)"]
    B --> C["3: returns 2, path 1"]
    B --> D["4: returns 2, path 1"]
    C --> E["5: returns 1, path 0"]
    D --> F["6: returns 1, path 0"]
```

Node 2 is the left child of node 1, node 5 is the left child of 3, and node 6 is the right child of 4.

#### Java code

```java title="Approach 3: one walk, return the height and record the path (recommended)"
// TreeNode is provided by the judge.
class Solution {
    private int longest;                         // most edges on any path seen so far

    public int diameterOfBinaryTree(TreeNode root) {
        longest = 0;
        height(root);
        return longest;
    }

    /** Returns the height in nodes, and records the longest path that turns at this node. */
    private int height(TreeNode node) {
        if (node == null) {
            return 0;
        }
        int left = height(node.left);
        int right = height(node.right);
        longest = Math.max(longest, left + right);   // both sides: a finished path
        return 1 + Math.max(left, right);            // one side: what the parent can extend
    }
}
```

#### Time complexity

**O(n) in every case.** There is one call for each node and one for each missing child: 2n + 1 calls. For n = 10^4 that is 20,001 calls, on a chain as well as on a complete tree. Approach 2 needed 10^8 on the chain.

#### Space complexity

**O(h) auxiliary space** for the call stack, and one field. For a complete tree with 10^4 nodes about 14 calls wait at the same time. For a chain all 10^4 do. I ran chains of 10^4 nodes in a fresh JVM 17. With the default stack of 2 MB on my machine they finished. With a stack of 1 MB I got a `StackOverflowError`. So at this limit the recursion is close to the edge, and whether it fits depends on the settings.

#### The bridge to the next approach

> "In time this is optimal. Two things could still push me to another method: a very tall tree, where the recursion is too deep, or a tree without a root, given as a list of connections. For both I can go back to the walk of Approach 1. I started it from every node. It turns out that two starts are enough."

### Alternative: Two searches

#### What I say out loud

> "I search from any node and take a node that is farthest away. That node is always an end of some longest path. So I search again from there, and the largest distance is the answer. No recursion, and I don't need a root."

#### Intuition

Hold the tree at any node and let it hang down. The lowest point is one end of a longest path. Now hold the tree at that point. The new lowest point is the other end.

#### Algorithm

1. Build the neighbour lists as in Approach 1.
2. Search from node 0. Call the last node found `a`.
3. Search from `a`. The distance of the last node found is the diameter.

#### Why it is correct

It is enough to show: `a` is an end of some longest path. Take a longest path from u to v, and let s be the start. Let x be the node of the path u–v that is closest to s.

- **The way from s to `a` passes x.** From x it can go towards u or towards v or away from both. In each case, at least one of the two, say v, lies in another direction. `a` is farthest from s, and all these ways lead through x. So `a` is at least as far from x as u is. Then the path from `a` through x to v is at least as long as u–v.
- **The way from s to `a` does not pass x.** Then it leaves the way from s to x earlier, at a node y. From y, the node `a` is at least as far as u, and the way from y to u includes the way to x. So the path from x through y to `a` is longer than the one from x to u. The path from `a` over y and x to v would then be longer than u–v. That is impossible, since u–v is a longest path.

#### Dry run

The same tree. Node v has the number v − 1.

| Search | Start | Distances to 1, 2, 3, 4, 5, 6 | Last node found |
|---|---|---|---|
| first | 1 | 0, 1, 2, 2, 3, 3 | 6, with distance 3 |
| second | 6 | 3, 2, 3, 1, 4, 0 | 5, with distance 4 |

The answer is 4. In the first search, 5 and 6 are equally far away. Either of them works.

#### Java code

```java title="Alternative: two searches"
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

// TreeNode is provided by the judge.
class Solution {
    public int diameterOfBinaryTree(TreeNode root) {
        List<List<Integer>> neighbours = numberNodes(root);
        int[] first = farthest(neighbours, 0);           // start anywhere, here at the root
        int[] second = farthest(neighbours, first[0]);   // start again at the end that was found
        return second[1];
    }

    /** Gives every node a number, level by level, and lists the numbers next to each one. */
    private static List<List<Integer>> numberNodes(TreeNode root) {
        List<TreeNode> nodes = new ArrayList<>();
        List<List<Integer>> neighbours = new ArrayList<>();
        nodes.add(root);
        neighbours.add(new ArrayList<>());
        for (int i = 0; i < nodes.size(); i++) {
            TreeNode node = nodes.get(i);
            for (TreeNode child : Arrays.asList(node.left, node.right)) {
                if (child != null) {
                    int number = nodes.size();
                    nodes.add(child);
                    neighbours.add(new ArrayList<>());
                    neighbours.get(i).add(number);       // down to the child
                    neighbours.get(number).add(i);       // and up to the parent
                }
            }
        }
        return neighbours;
    }

    /** A node as far from start as possible, and its distance: {node, edges}. */
    private static int[] farthest(List<List<Integer>> neighbours, int start) {
        int n = neighbours.size();
        int[] distance = new int[n];
        Arrays.fill(distance, -1);                       // -1: not reached yet
        int[] queue = new int[n];
        int size = 0;
        queue[size++] = start;
        distance[start] = 0;
        for (int i = 0; i < size; i++) {
            for (int next : neighbours.get(queue[i])) {
                if (distance[next] == -1) {
                    distance[next] = distance[queue[i]] + 1;
                    queue[size++] = next;
                }
            }
        }
        int last = queue[size - 1];
        return new int[] {last, distance[last]};
    }
}
```

#### Time complexity

**O(n)**: building the lists is one walk, and each of the two searches visits n nodes and looks at 2(n − 1) neighbour entries.

#### Space complexity

**O(n) auxiliary space** for the lists and arrays, for every shape of the tree. The call stack stays flat. A chain of 10^4 nodes ran even with a stack of 512 KB.

## 5. Comparison table

n = number of nodes, h = height of the tree, between about log₂ n and n. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk from every node | O(n²) | O(n²) | O(n) |
| 2. Height of both sides at every node | O(n · h): O(n log n) if balanced | O(n²) for a chain | O(h) |
| 3. One walk, return height, record path | O(n) | O(n) | O(h) |
| Alternative: two searches | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk from every node | Follows the definition; cannot miss a pair | Quadratic for every shape; needs links to the parents | As a check in tests |
| 2. Height of both sides at every node | Uses the key idea; two short methods | Computes the same heights again | As a step on the way |
| 3. One walk, return height, record path | Linear, short, little memory | Recursion as deep as the tree | The answer |
| Alternative: two searches | No recursion; works without a root | More code; its proof is not easy; wrong with negative lengths | Trees given as edges, or very tall trees |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the turning point first, then write the height method with the extra line.

**Is it optimal?** In time, yes. A correct algorithm has to look at essentially all nodes in the worst case, because an unseen node could make the longest path longer. So Ω(n) is a lower bound. The memory is the call stack, O(h).

**When the two searches are better:** if the input is a list of connections, as in [[cses-tree-diameter|Tree Diameter]] on CSES. Or if the tree can be so tall that the recursion is dangerous.

**When to stop:** after Approach 3 is traced on a tree whose longest path avoids the root. Mention the depth of the recursion yourself. A loop version is a good follow-up, not part of the first answer.

## 7. Interview script: code it and test it

### What I say while coding

> "I need one field for the record. I set it to 0 in the public method, not only where it is declared. Otherwise a second call on the same object would start with the old record."

> "The helper is called `height`, because that is what it returns. The record is a side effect, so I write that into the comment."

> "`null` has height 0. I count nodes, and so left plus right is a number of edges."

> "First both calls, then the maximum, then the return. In the maximum I use both sides. In the return I use the larger one."

> "The public method ignores the result of `height(root)`. It returns the record."

If you prefer no field, pass an `int[]` with one element to the helper, or return both numbers.

### Testing out loud

**Normal case, Example 1:** `[1, 2, 3, 4, 5]`. Nodes 4 and 5 return 1 and record 0. Node 2 gets 1 and 1: it records 2 and returns 2. Node 3 returns 1. The root gets 2 and 1 and records 3. The answer is 3. Correct.

**One node:** both sides are 0. The record stays 0. Correct.

**Two nodes, `[1, 2]`:** node 2 returns 1. The root gets 1 and 0 and records 1. Correct.

**A chain, `[1, 2, null, 3, null, 4]`:** the calls return 1, 2, 3, 4 from the bottom up. The sums are 0, 1, 2, 3. The answer is 3 = n − 1. Correct.

**The path avoids the root:** the dry run. The record 4 is set at node 2, and the root with its 3 does not change it. Correct.

**Equal values, `[7, 7, 7, 7, 7]`:** the shape of Example 1. The code never reads `val`, so the answer is 3 again. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Edges or nodes, the root is not required |
| Draw | 3 min | A tree whose longest path avoids the root |
| Slow version in words | 2 min | All pairs, O(n²) |
| Key idea | 4 min | One highest node per path; two heights |
| Code | 5 min | Height method plus one line |
| Trace | 4 min | Your drawing, then one node |
| Challenges and follow-ups | the rest, about 25 min | Return versus record, depth, returning the path |

**Where the time should go:** the difference between the returned and the recorded number. Say it before you code, with your drawing at hand.

**If you get stuck:**

1. Solve it for the root only: how long is the longest path that turns at the root?
2. Then ask the same question for every node. That is Approach 2, and it is correct.
3. Write the height method next to it and look for numbers that are computed twice.
4. If you are unsure about a `+ 1`, test a single node. It must give 0.

## 9. Interviewer challenges

### About correctness

#### Why does the method not return the longest path it has found?

**What they are testing:** whether you understand the two numbers.

**How to reason:** ask what the parent would do with the value. Can it make that path longer?

**What I say:** "Because the parent could not use it. The parent needs a way down that starts at its child, so that it can put itself on top. A path that turns at the child cannot be continued upwards. If I returned left plus right plus 1, then for my example the root would get 5 from node 2. It would report 5 instead of 4."

**Nuance:** you may return both numbers, height and best path, in a small object. Then you don't need a field. But they must stay two separate numbers.

#### Can a path have more than one highest node?

**What they are testing:** whether the central claim is proved or only felt.

**How to reason:** look at the depth of the nodes along the path. What would a second turn from down to up need?

**What I say:** "No. Each step goes either to the parent or to a child. Suppose the path goes down to a node and then up. Up from that node means to its parent, and that is the node it came from. A path can't use a node twice. So once it goes down, it stays down. It goes up for some steps, maybe none, and then only down. The point between is the only highest node."

**Nuance:** this holds because each node has only one parent. In a general graph there is no such argument, and finding a longest path is a hard problem there.

### About complexity

#### Is Approach 2 quadratic? The tree could be balanced.

**What they are testing:** whether you separate the typical shape from the worst one.

**How to reason:** each node is visited once per node above it. Add up the depths.

**What I say:** "It depends on the height. In a balanced tree each node has at most about log n nodes above it, so it's n log n. In a chain the depths add up to about n² / 2. The statement allows chains. For 10,000 nodes that is 10^8 calls, if I also count the calls with `null`."

**Nuance:** storing the heights in a map makes it O(n) expected. It is right, but the map holds numbers that one walk gives you for free.

#### What if the tree is a chain of a million nodes?

**What they are testing:** whether you think of the call stack.

**How to reason:** the depth of the recursion is the height of the tree.

**What I say:** "The recursion would be a million calls deep, and Java would throw a `StackOverflowError` with usual settings. I would use the two searches with a queue. Or I list the nodes level by level and compute the heights backwards through the list. Both take linear time and keep their data on the heap."

**Nuance:** for 10^4 nodes, the limit here, my run fitted into 2 MB of stack and not into 1 MB. It's worth saying that you know this.

## 10. Follow-up questions the interviewer might ask

**"Return the nodes on the longest path."**
Store the turning point when the record improves. After the walk, go down from it: on each side, always to the child with the larger height. For that the heights must be stored, or computed once more for this subtree. O(n) time, and O(n) memory if the heights are stored.

**"Each node may have many children."**
Keep the two largest heights among the children. Record their sum, return 1 + the largest. O(n) time in total, since each child is looked at once.

**"The edges have lengths."**
A side then counts as its best way down plus the length of the edge to it. If lengths can be negative, cut a side at 0 if it does not help. O(n) time. The two searches still work for lengths that are not negative, but not for negative ones.

**"The tree is given as a list of edges, with up to 2 × 10^5 nodes."**
That is [[cses-tree-diameter|Tree Diameter]]. Use the two searches: O(n) time and memory, and no deep recursion.

**"How far is each node from the node that is farthest from it?"**
The farthest node is always one of the two ends of a longest path. So find the ends, then run a search from each, and take the larger distance for every node. O(n) time. See [[cses-tree-distances-i|Tree Distances I]].

**"The nodes have values. Find the path with the largest sum."**
The same walk with sums instead of heights. New questions come up when values are negative. See [[nc-binary-tree-max-path-sum|Binary Tree Max Path Sum]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Only looking at the root.** Height left plus height right at the root gives 3 for the dry-run tree. Correct is 4. Both official examples come out right, so they do not find this mistake.
- **Taking twice the height.** The two longest ways down may lie on the same side. For the dry-run tree this gives 6.
- **Mixing up edges and nodes.** Decide on one meaning for the height and test it on a single node.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Returning the path instead of the height
> With `return 1 + left + right`, the dry-run tree gives 5 instead of 4, and Example 1 gives 4 instead of 3. A chain still comes out right, because one side is always empty.

> [!MISTAKE] Adding 1 for the turning point
> `left + right + 1` counts nodes. Example 1 gives 4, and a single node gives 1 instead of 0.

- **Height −1 for `null` without changing the sum.** If a leaf has height 0, the sum must be `left + right + 2`. With `left + right`, Example 1 gives 1.
- **A static field that is never reset.** Run Example 1 first and then `[1, 2]`: the second answer is 3 instead of 1. Each case alone is right, so this only shows when several tests run in one program.
- **Returning `height(root)`** from the public method. For Example 1 that is 3, which happens to be right. For a single node it is 1.

## 12. Pattern recognition

**The pattern:** one walk from the bottom to the top that returns one value to the parent and records another value for the answer. It is a small case of [[a11-tree-dp|DP on trees]].

**Signals in the problem statement:**

- "The longest", "the best" or "the number of" paths between **any** two nodes.
- The sentence that the path need not go through the root.
- The best path at a node is made of one part from the left and one from the right.

**Related problems in this list:**

- [[nc-maximum-depth-of-binary-tree|Maximum Depth of Binary Tree]]: only the returned half.
- [[nc-balanced-binary-tree|Balanced Binary Tree]]: the same walk. The two heights are compared, not added.
- [[nc-binary-tree-max-path-sum|Binary Tree Max Path Sum]]: sums instead of lengths, and sides that can hurt.
- [[cses-tree-diameter|Tree Diameter]]: the same question for a tree without a root.

**Takeaway:** ask two questions at each node. What is the best answer that is finished here? What can my parent continue with? If the answers differ, record the first and return the second.

## 13. 60-second revision card

**Key insight:** every path has one highest node. The longest path there has height left + height right edges, with heights counted in nodes.

**Invariant:** a call returns the height of its subtree. After it, the record covers every path inside that subtree.

**Complexity:** O(n) time, O(h) stack. Computing the heights again at every node costs O(n²) on a chain.

**Code skeleton:**

```java title="Diameter: return the height, record the sum"
class Solution {
    public int diameterOfBinaryTree(TreeNode root) {
        int[] longest = {0};
        height(root, longest);
        return longest[0];
    }

    static int height(TreeNode node, int[] longest) {
        if (node == null) return 0;
        int left = height(node.left, longest);
        int right = height(node.right, longest);
        longest[0] = Math.max(longest[0], left + right);
        return 1 + Math.max(left, right);
    }
}
```

**Main traps:**

- Record the sum of both sides, return only the larger one plus 1.
- Edges, not nodes: a single node gives 0.
- The longest path may avoid the root.
- Reset the record at the start of each call.

**What to say in one breath:** "Each path turns at one highest node. There it has as many edges as the two sides have levels. I compute heights bottom-up, record left plus right at each node, and return one plus the larger. O(n) time, O(h) stack."
