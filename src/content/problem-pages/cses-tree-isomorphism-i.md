---
problemId: cses-tree-isomorphism-i
title: Tree Isomorphism I
source: cses
sourceUrl: https://cses.fi/problemset/task/1700
difficulty: hard
patterns: [advanced-graphs, trees, hashing, dfs]
relatedLessons: [a6-serialization, a6-nary-trees, a6-dfs, a6-bfs, a2-hashing, a8-graph-representation]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get two trees with n nodes each. In both trees, node 1 is the root. Decide whether the two trees have the same shape.

"Same shape" means: you can draw both trees with the root at the top so that the drawings look the same. The labels of the nodes do not matter. The order of the children, from left to right, does not matter either. The formal word is **isomorphic**.

The input contains several tests. Print `YES` or `NO` for each one.

**Example 1** (the CSES example, two tests)

- Test 1: n = 3. First tree: edges `1 2`, `2 3`. Second tree: edges `1 2`, `1 3`.
- Output: `NO`. The first tree is a chain of three nodes. In the second one, the root has two children.
- Test 2: n = 3. First tree: edges `1 2`, `2 3`. Second tree: edges `1 3`, `3 2`.
- Output: `YES`. Both are chains. Only the labels 2 and 3 are exchanged.

**Example 2** (an extra example, two tests)

- Test 1: n = 6. First tree: `1 2`, `1 3`, `2 4`, `2 5`, `3 6`. Second tree: `1 2`, `1 3`, `2 4`, `3 5`, `3 6`.
- Output: `YES`. In both trees, the root has two children. One of them has two children, the other has one.
- Test 2: n = 5. First tree: `1 2`, `1 3`, `2 4`, `2 5`. Second tree: `1 2`, `1 3`, `2 4`, `3 5`.
- Output: `NO`. In the first tree, one child of the root has both lower nodes. In the second tree, each child has one.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000 tests, and 2 ≤ n ≤ 10^5 in each.
- The sum of all values of n is at most 10^5.
- Both trees of a test have the same number of nodes. Node 1 is the root.
- Each tree is given by n − 1 edges.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. It is easy to see by eye whether two small drawings match. The difficulty is in finding a method that never has to guess. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw two trees with 6 nodes that match, but with the children in a different order.
3. Write down in words how you would convince someone that they match.
4. Write a slow version first. Ask yourself what it does twice.
5. Then think about a chain of 100,000 nodes, and about a root with 99,999 children.

> [!HINT] Hint 1: a small nudge
> Comparing two trees directly forces you to decide which child belongs to which. Can you describe one tree alone, in such a way that trees of the same shape always get the same description?

> [!HINT] Hint 2: the kind of tool you need
> Work from the leaves to the root. The description of a node is made from the descriptions of its children. The order of the children must not matter, so bring the descriptions into a fixed order. And if descriptions get long, replace them with short names.

> [!HINT] Hint 3: almost the whole plan
> Give every shape a number. A leaf has the empty list of child numbers. For any other node, collect the numbers of its children and sort them. Look the sorted list up in a hash map: a known list gives its number, a new list gets the next free number. Use one map for both trees and compare the numbers of the two roots. Handle the nodes in reversed breadth-first order, without recursion.

**Check yourself before revealing the walkthrough**

- [ ] My program says `YES` when only the order of the children differs
- [ ] It says `NO` for the second test of Example 2, where both trees have the same number of nodes at each depth
- [ ] It handles a chain of 100,000 nodes without a stack overflow
- [ ] Nothing is carried over from one test to the next by mistake
- [ ] I can say what my program costs for a chain and for a root with 99,999 children

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get two trees and decide if they can be drawn the same way. Does the root have to stay at the top, or may I turn the tree and hang it from another node?

**Interviewer:** The root is fixed. It's node 1 in both trees.

**Me:** So a chain of three nodes with the root at the end is different from a chain with the root in the middle?

**Interviewer:** Yes. As rooted trees, those are different.

**Me:** And within the drawing, may I exchange children? If the root has a big subtree on the left and a leaf on the right, is that the same as the other way round?

**Interviewer:** The same. There's no left and right here.

**Me:** Do the labels matter at all, apart from the root?

**Interviewer:** No. They're only names.

**Me:** Is an edge always given with the parent first?

**Interviewer:** The example has the edge `3 2`, where 3 is the parent of 2. So in that input it is. But the statement promises nothing.

**Me:** Then I treat edges as undirected and find out the parents myself, starting at node 1. Let me take a small pair and compare it by hand.

```mermaid title="Example 2, test 1: the first tree (left) and the second tree (right)"
flowchart TD
    A1["1"] --> A2["2"]
    A1 --> A3["3"]
    A2 --> A4["4"]
    A2 --> A5["5"]
    A3 --> A6["6"]
    B1["1"] --> B2["2"]
    B1 --> B3["3"]
    B2 --> B4["4"]
    B3 --> B5["5"]
    B3 --> B6["6"]
```

**Me:** On the left, child 2 has two leaves and child 3 has one. On the right it's the other way round. So 2 on the left belongs to 3 on the right, and 3 belongs to 2. Then everything fits: `YES`.

**Interviewer:** How did you know that 2 belongs to 3?

**Me:** I looked at what hangs below them. The labels were misleading, because 2 is there on both sides. In a large tree I couldn't decide it by looking. I'd have to compare the subtrees, and for that the subtrees below them. So the question repeats itself on smaller trees.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n up to 10^5 | Comparing every node with every other node is 10^10 steps, too slow. I need about O(n log n). |
| Sum of all n ≤ 10^5 | The total work is that of one large test, if the work per test depends only on its own n. |
| t up to 1000 | No arrays of size 100,000 per test: that would be 10^8 steps for nothing. |
| No limit on the depth | A chain has a depth of n − 1. Recursion with 100,000 nested calls is a risk in Java. |
| Both trees have n nodes | I never have to compare the sizes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The root is fixed | Root goes to root. The rest follows from the top down. (The version without a root is a separate problem.) |
| The order of children does not matter | Children are a collection without order. Two equal children count twice. |
| Labels do not matter | They must not appear in any comparison between the trees. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| An edge may be given in either direction | The statement says only "edges". Reading them as undirected is always safe. |
| `YES` and `NO` in capital letters, one per line | That is the format of the example. |

### Edge cases I will keep in mind

- n = 2: there is only one shape, so always `YES`.
- Two chains with different labels: `YES`.
- Two stars, where the root has all other nodes as children: `YES`.
- The same number of nodes at each depth, but a different shape: Example 2, test 2.
- The same tree when you ignore the root, but the root sits elsewhere: `1 2`, `2 3`, `3 4` against `2 1`, `1 3`, `3 4`. This is `NO`.
- A chain with 100,000 nodes: depth.

## 4. Think out loud: from first idea to best solution

> "Two trees match if their roots match. Two nodes match if their children can be paired so that each pair matches. So the first version tries out pairings. Then I notice that I never have to take back a good pair. Then I stop comparing trees with each other and give each shape a name. The names get long, so at the end I replace them with numbers."

### Approach 1: Try every way to pair the children (only for tiny trees)

#### What I say out loud

> "`same(a, b)` says whether the subtree of a in the first tree has the shape of the subtree of b in the second. They need the same number of children. Then I take the children of a one by one and try every unused child of b as a partner. If the rest doesn't work out, I undo the choice and try the next partner."

#### Intuition

The method makes a promise: `same(a, b)` returns the right answer for the two subtrees. While I write it, I may trust this promise for the children, because their subtrees are smaller. (That is the usual way to think about [[a6-dfs|depth-first search]] on trees.)

What is left is a matching puzzle: give each child on the left its own partner on the right. This is **backtracking**: choose, continue, undo if needed.

To see the undo, I need a pair of trees that does not match. Both have 6 nodes. The root has the children 2, 3, 4. Nodes 2 and 3 are leaves. In the first tree, a chain of two nodes hangs below 4. In the second tree, two leaves hang below 4.

```mermaid title="Pairs tried for the children 2, 3, 4 (X = the two do not match)"
flowchart TD
    R["start"] --> A["2 with 2"]
    R --> B["2 with 3"]
    R --> C["X: 2 with 4"]
    A --> D["3 with 3"]
    A --> E["X: 3 with 4"]
    D --> F["X: 4 with 4"]
    B --> G["3 with 2"]
    B --> H["X: 3 with 4"]
    G --> I["X: 4 with 4"]
```

Notice that `4 with 4` is tried twice and fails twice. Exchanging the two leaves cannot help. The program does not know that.

#### Algorithm

1. Read both trees. Find the children of each node, starting at node 1.
2. `same(a, b)`: if the numbers of children differ, return false. Otherwise start the pairing.
3. `assign(x, i, …)`: if all children have a partner, return true. Otherwise try each unused child of b for the child `x[i]`. If the two match, mark the partner as used and go on with `i + 1`. If that fails, unmark it.
4. The answer is `same(1, 1)`.

#### Why it is correct

It follows the definition. Two rooted trees have the same shape exactly when their roots' children can be paired so that the paired subtrees have the same shape. The program tries all pairings, so it finds one if there is one, and it accepts only pairs that match.

It ends, because each call of `same` goes one level down.

#### Dry run

Test 1 of Example 2, the pair from the drawing.

| Call | Children | What happens |
|---|---|---|
| `same(1, 1)` | 2 and 2 | find a partner for 2 |
| `same(2, 2)` | 2 and 1 | false: different numbers |
| `same(2, 3)` | 2 and 2 | find partners for 4 and 5 |
| `same(4, 5)` | 0 and 0 | true: pair 4–5 |
| `same(5, 6)` | 0 and 0 | true: pair 5–6, so 2–3 is a pair |
| `same(3, 2)` | 1 and 1 | 3 is unused, so its partner is 2. Find a partner for 6 |
| `same(6, 4)` | 0 and 0 | true: pair 6–4, so 3–2 is a pair |

All children have a partner: `YES`. For the pair of trees in the search tree above, the choices and undo steps are:

| Step | Choice | Result |
|---|---|---|
| 1 | 2–2, then 3–3 | 4 with 4: 1 child against 2, false |
| 2 | undo 3–3, try 3 with 4 | 0 against 2, false |
| 3 | undo 2–2, take 2–3, then 3–2 | 4 with 4: false again |
| 4 | undo 3–2, try 3 with 4 | false |
| 5 | undo 2–3, try 2 with 4 | false: no partner is left, `NO` |

#### Java code

```java title="Approach 1: try every pairing (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static List<List<Integer>> first, second;    // the children of every node in the two trees

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            first = readTree(in, n);
            second = readTree(in, n);
            out.append(same(1, 1) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Do node a of the first tree and node b of the second have subtrees of the same shape? */
    static boolean same(int a, int b) {
        List<Integer> x = first.get(a), y = second.get(b);
        return x.size() == y.size() && assign(x, 0, y, new boolean[y.size()]);
    }

    /** Can the children x[i], x[i + 1], … get different partners among the unused children in y? */
    static boolean assign(List<Integer> x, int i, List<Integer> y, boolean[] used) {
        if (i == x.size()) {
            return true;
        }
        for (int j = 0; j < y.size(); j++) {
            if (!used[j] && same(x.get(i), y.get(j))) {
                used[j] = true;                  // choose this partner
                if (assign(x, i + 1, y, used)) {
                    return true;
                }
                used[j] = false;                 // undo, try another partner
            }
        }
        return false;
    }

    /** Reads n - 1 edges and returns the list of children of every node, seen from the root 1. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> children = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            children.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            children.get(a).add(b);              // first all neighbours, in both directions
            children.get(b).add(a);
        }
        int[] order = new int[n];
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {            // from the root downwards
            Integer v = order[i];
            for (int child : children.get(v)) {
                children.get(child).remove(v);   // the way back up is not a child
                order[filled++] = child;
            }
        }
        return children;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Factorial in the worst case.** If a node has k equal leaves as children, there are k! ways to pair them. All of them are tried when the last child does not fit. I extended the example above to k leaves next to node 4 and counted the calls of `same`:

| k | n | Calls |
|---|---|---|
| 2 | 6 | 10 |
| 5 | 9 | 652 |
| 8 | 12 | 219,202 |
| 10 | 14 | 19,728,202 |

Each further leaf multiplies the work by about k. At n = 20 it would not finish in any useful time.

#### Space complexity

**O(n) auxiliary space**: the trees and the marks. The recursion is as deep as the tree is high, with two methods per level.

#### The bridge to the next approach

> "The time is lost in the undo steps. When is it useful to undo a pair that matched? Say 2 matches 2, and 2 matches 3 as well. Then 2 and 3 on the right have the same shape. It makes no difference which one I take. The other one is equally good for whoever comes next. So the first partner that matches can be final."

### Approach 2: Take the first partner that fits (too slow for large trees)

#### What I say out loud

> "I use the same recursion, but without undo. For each child on the left, I take the first unused child on the right with the same shape. If there is none, the answer is no."

#### Intuition

"Has the same shape as" behaves like "is equal to". If x matches both y and z, then y and z match each other. So the children fall into groups of equal shape. Two collections match if each group has the same size on both sides. Inside a group, any pairing is fine.

```text
left children:  leaf  leaf  chain      right children:  leaf  leaf  fork

leaf   -> first unused leaf on the right     final
leaf   -> next unused leaf                   final
chain  -> only the fork is left: no match    answer NO, nothing to undo
```

Notice that the wrong case ends at once: 4 calls of `same`, instead of 10.

#### Algorithm

1. `same(a, b)`: if the numbers of children differ, return false.
2. For each child of a: search the first unused child of b with the same shape. If there is none, return false. Otherwise mark it as used.
3. Return true.

#### Why it is correct

If it returns true, all children are paired and match. That is right.

Could it return false although a full pairing exists? Say that a full pairing exists, and the program pairs x with y, the first one that fits. In the full pairing, x has another partner z, and y has another partner w on the left. Then exchange them: x with y, and w with z. The pair w–z matches too, because w has the shape of y, y has the shape of x, and x has the shape of z. So a full pairing still exists that contains the program's choice. Repeat this for each choice.

#### Dry run

Test 1 of Example 2 gives the same calls as before, because no pair had to be undone:

| Call | Children | What happens |
|---|---|---|
| `same(1, 1)` | 2 and 2 | |
| `same(2, 2)` | 2 and 1 | false |
| `same(2, 3)` | 2 and 2 | 4–5 and 5–6 are final, after two calls for the leaves |
| `same(3, 2)` | 1 and 1 | 6–4 is final, after one call |

The pairs 2–3 and 3–2 are final: `YES`. For test 2 of Example 2, `same(1, 1)` calls `same(2, 2)` and `same(2, 3)`. Both compare 2 children with 1 child. No partner fits child 2: `NO`.

#### Java code

```java title="Approach 2: the first partner that fits is final (only for small trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static List<List<Integer>> first, second;    // the children of every node in the two trees

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            first = readTree(in, n);
            second = readTree(in, n);
            out.append(same(1, 1) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Do node a of the first tree and node b of the second have subtrees of the same shape? */
    static boolean same(int a, int b) {
        List<Integer> x = first.get(a), y = second.get(b);
        if (x.size() != y.size()) {
            return false;
        }
        boolean[] used = new boolean[y.size()];
        for (int child : x) {
            int j = 0;
            while (j < y.size() && (used[j] || !same(child, y.get(j)))) {
                j++;
            }
            if (j == y.size()) {
                return false;                    // no partner is left for this child
            }
            used[j] = true;                      // the first partner that fits is final
        }
        return true;
    }

    /** Reads n - 1 edges and returns the list of children of every node, seen from the root 1. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> children = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            children.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            children.get(a).add(b);              // first all neighbours, in both directions
            children.get(b).add(a);
        }
        int[] order = new int[n];
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {            // from the root downwards
            Integer v = order[i];
            for (int child : children.get(v)) {
                children.get(child).remove(v);   // the way back up is not a child
                order[filled++] = child;
            }
        }
        return children;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Each pair (a, b) is compared at most once, because it can only be reached from the pair of its parents. There are at most n² pairs. A star is such a case: for the i-th leaf, the program walks over i − 1 used partners. For n = 1000 I counted 499,500 looks, which is n(n − 1) / 2. For n = 10^5 that would be 5 · 10^9.

The factorial is gone: for the family in the last table with n = 14, this version needs 12 calls instead of 19,728,202.

#### Space complexity

**O(n) auxiliary space**, plus the recursion, which is as deep as the tree is high.

This depth is a real problem. For a chain, it is n calls. On my laptop with default settings, this program ended with a `StackOverflowError` for a chain of 20,000 nodes, and Approach 1 already at 10,000. The exact limit depends on the machine and the settings, so I would not build on it.

#### The bridge to the next approach

> "Two things are left to fix. First, I still compare trees with each other, and the same subtree gets compared with many others. Second, the recursion. What if I don't compare pairs at all? I could write a description of each subtree that depends only on its shape. Then two shapes are equal exactly when the descriptions are equal. Comparing the trees becomes comparing two strings. And I can build the descriptions from the leaves upwards in a loop."

### Approach 3: Give each shape a name made of brackets (too slow on deep trees)

#### What I say out loud

> "A leaf gets the name `()`. Any other node gets an opening bracket, then the names of its children, then a closing bracket. The order of the children must not matter, so I sort the names before I join them. At the end I compare the names of the two roots."

#### Intuition

Such a description is called a **canonical form**: a standard way to write something, so that equal things are always written in the same way. (The lesson [[a6-serialization|Serialization]] uses the same idea to find equal subtrees.)

```text
             first tree                          second tree

               1                                    1
             /   \                                /   \
           2       3                            2       3
          / \      |                            |      / \
         4   5     6                            4     5   6

node 2:  (()())                          node 2:  (())
node 3:  (())                            node 3:  (()())
sorted:  (()())  (())                    sorted:  (()())  (())
root:    ( (()()) (()) )                 root:    ( (()()) (()) )
```

Notice the two lines "sorted". The children come in a different order in the two trees. After sorting, the lists are the same.

**Why sorting is needed:** without it, the root of the second tree gets the name `((())(()()))`. That is a different string for the same shape. I ran the program without the sort: it prints `NO` for this pair.

**How to avoid recursion:** children must be finished before their parent. Walk through the tree in breadth-first order from the root ([[a6-bfs|BFS]]). In this order, each parent comes before its children. Read backwards, each child comes before its parent.

#### Algorithm

1. Find the BFS order from node 1.
2. Go through it backwards. For each node, collect the names of its children, sort them, join them, and put brackets around them.
3. Compare the names of the two roots.

#### Why it is correct

- **Same shape gives the same name.** By induction on the height: leaves all get `()`. If two nodes match, their children can be paired so that paired children match and so have equal names. Then the two collections of names are equal. After sorting they are equal lists.
- **Different shape gives a different name.** The shape can be read back from the name. The outer brackets are the node. Inside, count +1 for an opening bracket and −1 for a closing one. Each time the count returns to 0, one child ends. So the name determines the children's names, and by the same argument the whole tree.

#### Dry run

Test 1 of Example 2. The nodes are handled in the order 6, 5, 4, 3, 2, 1.

| Tree | Nodes | Sorted names of the children | Name |
|---|---|---|---|
| first | 6, 5, 4 | none | `()` |
| first | 3 | `()` | `(())` |
| first | 2 | `()`, `()` | `(()())` |
| first | 1 | `(()())`, `(())` | `((()())(()))` |
| second | 6, 5, 4 | none | `()` |
| second | 3 | `()`, `()` | `(()())` |
| second | 2 | `()` | `(())` |
| second | 1 | `(()())`, `(())` | `((()())(()))` |

The root names are equal: `YES`. For test 2, the names are `((()())())` and `((())(()))`: `NO`.

#### Java code

```java title="Approach 3: sorted bracket names (only for small or flat trees)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            String first = rootName(readTree(in, n));
            String second = rootName(readTree(in, n));
            out.append(first.equals(second) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The name of the whole tree. Equal shapes get equal names, different shapes different ones. */
    static String rootName(List<List<Integer>> children) {
        int n = children.size() - 1;
        int[] order = new int[n];                // parents before their children
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {
            for (int child : children.get(order[i])) {
                order[filled++] = child;
            }
        }
        String[] name = new String[n + 1];
        for (int i = n - 1; i >= 0; i--) {       // children before their parents
            int v = order[i];
            List<String> parts = new ArrayList<>();
            for (int child : children.get(v)) {
                parts.add(name[child]);
                name[child] = null;              // no longer needed: free the memory
            }
            Collections.sort(parts);             // the order of the children must not matter
            StringBuilder joined = new StringBuilder("(");
            for (String part : parts) {
                joined.append(part);
            }
            name[v] = joined.append(')').toString();
        }
        return name[1];
    }

    /** Reads n - 1 edges and returns the list of children of every node, seen from the root 1. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> children = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            children.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            children.get(a).add(b);              // first all neighbours, in both directions
            children.get(b).add(a);
        }
        int[] order = new int[n];
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {            // from the root downwards
            Integer v = order[i];
            for (int child : children.get(v)) {
                children.get(child).remove(v);   // the way back up is not a child
                order[filled++] = child;
            }
        }
        return children;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²) characters on a chain.** The name of a node has two characters for every node in its subtree. So the characters written for one tree are 2 · (sum of all subtree sizes). I counted them for both trees together:

| Shape, n = 10,000 | Characters written for both trees |
|---|---|
| Star | 79,996 |
| Complete binary tree | 494,524 |
| Chain | 200,020,000 |

For a chain, one tree needs 2 · (1 + 2 + … + n) = n(n + 1) characters. For n = 10^5 that is 10^10 per tree. Copying is fast per character, but that is still far too much.

With height h, the sum of the subtree sizes is at most n(h + 1). Sorting compares long names, which adds a factor of up to log n. So the bound is O(n · h · log n): good for flat trees, too slow for deep ones.

#### Space complexity

**O(n) auxiliary space.** The name of a child is dropped as soon as its parent has been named. So the names that are alive at any moment belong to separate subtrees, and together they have O(n) characters. If you keep all names, a chain needs O(n²) memory.

#### The bridge to the next approach

> "The name of a subtree is copied into its parent's name, then into the grandparent's name, and so on up to the root. On a chain, the lowest node is copied n times. But the parent doesn't need the text. It only needs to know which shape each child has. If each different shape had its own number, one number per child would be enough. And a dictionary can give out the numbers."

### Approach 4: Give each shape a number (recommended)

#### What I say out loud

> "I number the shapes in the order in which I meet them. For each node I collect the numbers of its children and sort them. This short list describes the node completely. I look it up in a hash map. If the list is known, the node gets the known number. If it's new, it gets the next free number. Both trees use the same map. At the end I compare the numbers of the two roots."

#### Intuition

The map is a dictionary: "a node whose children have the shapes 1 and 2 is called shape 3". Each entry uses the short names that were defined before it.

For Example 2, test 1, the dictionary ends like this:

```text
sorted child numbers     number     shape
[]                         0        a leaf
[0]                        1        a node with one leaf
[0, 0]                     2        a node with two leaves
[1, 2]                     3        a node with shape 1 and shape 2 below it
```

The key of a node has one entry per child, no matter how large the subtrees are. A chain of 100,000 nodes has keys of length 1.

**Why both trees must share the map.** A number has a meaning only together with its dictionary. Here is test 2 of Example 2, with a separate map for each tree:

```text
first tree, own map            second tree, own map
[]      -> 0                   []      -> 0
[0, 0]  -> 1                   [0]     -> 1       same number, other shape
[0, 1]  -> 2   (root)          [1, 1]  -> 2       (root)
```

Both roots get the number 2, and the program says `YES`. I ran this version, and it does print `YES`. With one shared map, the numbers are 2 and 4, and the answer is `NO`. (The official example still comes out right with separate maps, so it does not find this bug.)

#### Algorithm

1. For each test, create one empty map.
2. For each of the two trees: find the BFS order from node 1, and go through it backwards.
3. For each node: collect the numbers of its children, sort them, and look the list up in the map. If it is missing, store it with the next free number, which is the size of the map.
4. Print `YES` if the two roots have the same number.

#### Why it is correct

The claim: two nodes, from either tree, get the same number exactly when their subtrees have the same shape.

By induction on the height, from the bottom up:

- Two nodes get the same number exactly when their sorted lists are equal, because the map gives different lists different numbers.
- The sorted lists are equal exactly when the children have the same numbers, each the same number of times. Sorting removes the order but keeps repeated numbers.
- By the claim for the children, this means: the children can be paired so that each pair has the same shape. And that is the definition of the same shape for the two nodes.

There is no probability in this. A `HashMap` compares the keys with `equals`, so two different lists are never mixed up, even if their hash codes are the same.

**The 25-second version to say to the interviewer:**

> "I go from the leaves to the root and give each shape a number. A node's shape is the sorted list of its children's numbers, so I look that list up in a map that both trees share. Equal shapes get equal numbers, and different shapes get different ones. Then I compare the roots. All lists together have one entry per edge, so it's O(n log n) because of the sorting. I use reversed BFS order instead of recursion, so a long chain is no problem."

#### Dry run

Test 1 of Example 2. The map starts empty.

| Tree | Node | Sorted key | In the map? | Number |
|---|---|---|---|---|
| first | 6 | [] | new | 0 |
| first | 5, 4 | [] | yes | 0 |
| first | 3 | [0] | new | 1 |
| first | 2 | [0, 0] | new | 2 |
| first | 1 | [1, 2] | new | 3 |
| second | 6, 5, 4 | [] | yes | 0 |
| second | 3 | [0, 0] | yes | 2 |
| second | 2 | [0] | yes | 1 |
| second | 1 | [1, 2] | yes | 3 |

Both roots have the number 3: `YES`. Look at the second tree: it creates no new entry. In its last row, the children 2 and 3 have the numbers 1 and 2. In the first tree, they had 2 and 1. Sorting makes the keys equal.

#### Java code

```java title="Approach 4: numbers for shapes, one map for both trees (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            Map<List<Integer>, Integer> ids = new HashMap<>();   // one map for both trees
            int first = rootId(readTree(in, n), ids);
            int second = rootId(readTree(in, n), ids);
            out.append(first == second ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The number of the whole tree's shape. The map gives equal shapes equal numbers. */
    static int rootId(List<List<Integer>> children, Map<List<Integer>, Integer> ids) {
        int n = children.size() - 1;
        int[] order = new int[n];                // parents before their children
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {
            for (int child : children.get(order[i])) {
                order[filled++] = child;
            }
        }
        int[] id = new int[n + 1];
        for (int i = n - 1; i >= 0; i--) {       // children before their parents
            int v = order[i];
            List<Integer> key = new ArrayList<>();
            for (int child : children.get(v)) {
                key.add(id[child]);
            }
            Collections.sort(key);               // the order of the children must not matter
            Integer known = ids.get(key);
            if (known == null) {
                known = ids.size();              // a new shape gets the next free number
                ids.put(key, known);
            }
            id[v] = known;
        }
        return id[1];
    }

    /** Reads n - 1 edges and returns the list of children of every node, seen from the root 1. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> children = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            children.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            children.get(a).add(b);              // first all neighbours, in both directions
            children.get(b).add(a);
        }
        int[] order = new int[n];
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {            // from the root downwards
            Integer v = order[i];
            for (int child : children.get(v)) {
                children.get(child).remove(v);   // the way back up is not a child
                order[filled++] = child;
            }
        }
        return children;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n log n) expected per test, assuming hash codes spread well.**

- Reading, finding the children and the BFS order: O(n). Removing the parent from a list costs as much as the list is long, and it happens once per node.
- Sorting: a node with d children costs O(d log d). All d together are n − 1, one per edge. Since log d ≤ log n, the sum is at most O(n log n). There is no log factor for nodes with one child, and a star has only one sort.
- The map: computing the hash code of a list reads each entry once, so all lookups together read O(n) entries.

For n = 10^5, n · log₂ n is about 1.7 · 10^6. That is far below 10^8 simple steps.

**Worst case:** if all keys had the same hash code, each lookup could compare its list with all others, which gives a bound of O(n²). Section 9 says how close real trees come to this.

#### Space complexity

**O(n) auxiliary space**: the lists of children, the order, the numbers, and the map. The map has at most 2n keys, and all keys together have fewer than 2n entries.

#### The bridge to the alternative

> "This is exact, and it's fast enough. What I pay for is the map with its list objects, and the sort. If I accept a tiny chance of a wrong YES, I can drop both: I compute one number for each shape with a formula, in which the order of the children doesn't matter."

### Alternative: Random hashing with a product

#### What I say out loud

> "I pick one random number for each height. A leaf has the hash 1. For any other node, I multiply the terms 'random number of my height plus hash of the child', modulo a prime. A product doesn't depend on the order, so I need no sort and no map. Equal shapes always get equal hashes. Different shapes could collide, but I can bound the probability."

#### Intuition

The **height** of a node is the number of edges down to its deepest leaf. Call the random number for height h `secret[h]`.

Think of the secrets as unknowns, like x and y in algebra. Then a hash is a polynomial. For a node of height h with the children c₁, c₂, … it is

(xₕ + hash(c₁)) · (xₕ + hash(c₂)) · …

The unknown xₕ does not appear in the hashes of the children, because they are lower. So the factors can be read off from the product, as with the prime factors of a number. The factors give the children's hashes, without their order. So different shapes give different polynomials.

We do not compute the polynomial. We compute its value at a random point. Two different polynomials can have the same value, but only at few points.

#### Algorithm

1. For each test, draw `secret[h]` for every height, the same for both trees.
2. From the leaves upwards, compute the height and the hash of each node.
3. If the root hashes differ, print `NO`. If they agree, repeat once with new secrets. Print `YES` if they agree again.

#### Why it is correct

- **`NO` is always right:** equal shapes give the same product, for any secrets.
- **`YES` can be wrong, but rarely.** The polynomials of two different shapes differ. Their degree is at most the number of leaves, so less than n. By a known bound (the Schwartz–Zippel lemma), two different polynomials of degree at most d agree at a random point modulo a prime P with a probability of at most d / P. Here that is less than 10^5 / 10^9 = 10^−4 for one round. Two independent rounds give at most 10^−8.

The bound assumes that the secrets are truly random and independent. `java.util.Random` only imitates this. So treat the number as a good estimate, not as a guarantee.

#### Dry run

Test 1 of Example 2, with the secrets fixed by hand to `secret[1] = 10` and `secret[2] = 100`. The numbers stay below P.

| Tree | Node | Height | Calculation | Hash |
|---|---|---|---|---|
| both | 4, 5, 6 | 0 | leaf | 1 |
| first | 3 | 1 | 10 + 1 | 11 |
| first | 2 | 1 | (10 + 1) · (10 + 1) | 121 |
| first | 1 | 2 | (100 + 121) · (100 + 11) | 24531 |
| second | 3 | 1 | (10 + 1) · (10 + 1) | 121 |
| second | 2 | 1 | 10 + 1 | 11 |
| second | 1 | 2 | (100 + 11) · (100 + 121) | 24531 |

The hashes agree. For test 2 of Example 2, the roots get 221 · 101 = 22321 and 111 · 111 = 12321: `NO`.

#### Java code

```java title="Alternative: random hashing, two rounds"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class Main {
    static final int P = 1_000_000_007;          // a prime
    static final Random random = new Random();

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        StringBuilder out = new StringBuilder();
        for (int t = next(in); t > 0; t--) {
            int n = next(in);
            List<List<Integer>> first = readTree(in, n), second = readTree(in, n);
            boolean same = true;
            for (int round = 0; round < 2 && same; round++) {
                int[] secret = new int[n];       // one random number per height, for both trees
                for (int h = 0; h < n; h++) {
                    secret[h] = random.nextInt(P);
                }
                same = hash(first, secret) == hash(second, secret);
            }
            out.append(same ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Leaf: 1. Other nodes: the product of (secret[height] + hash of child), modulo P. */
    static long hash(List<List<Integer>> children, int[] secret) {
        int n = children.size() - 1;
        int[] order = new int[n];                // parents before their children
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {
            for (int child : children.get(order[i])) {
                order[filled++] = child;
            }
        }
        int[] height = new int[n + 1];
        long[] hash = new long[n + 1];
        for (int i = n - 1; i >= 0; i--) {       // children before their parents
            int v = order[i];
            for (int child : children.get(v)) {
                height[v] = Math.max(height[v], height[child] + 1);
            }
            hash[v] = 1;
            for (int child : children.get(v)) {
                hash[v] = hash[v] * ((secret[height[v]] + hash[child]) % P) % P;
            }
        }
        return hash[1];
    }

    /** Reads n - 1 edges and returns the list of children of every node, seen from the root 1. */
    static List<List<Integer>> readTree(StreamTokenizer in, int n) throws IOException {
        List<List<Integer>> children = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            children.add(new ArrayList<>());
        }
        for (int e = 0; e < n - 1; e++) {
            int a = next(in), b = next(in);
            children.get(a).add(b);              // first all neighbours, in both directions
            children.get(b).add(a);
        }
        int[] order = new int[n];
        order[0] = 1;
        int filled = 1;
        for (int i = 0; i < n; i++) {            // from the root downwards
            Integer v = order[i];
            for (int child : children.get(v)) {
                children.get(child).remove(v);   // the way back up is not a child
                order[filled++] = child;
            }
        }
        return children;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n) in the worst case.** Each edge causes one multiplication per round and a constant number of other steps. There is no sort and no map. Before the first multiplication, both numbers are reduced below P, so a product stays below about 10^18 and fits into a `long`.

#### Space complexity

**O(n) auxiliary space** for the trees and a few arrays.

## 5. Comparison table

n is the number of nodes of one tree, h its height, k the largest number of children. "Expected" refers to hashing in Approach 4.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every pairing | factorial in k | factorial in k; 19,728,202 calls at n = 14 | O(n), recursion O(h) |
| 2. First partner that fits | O(n²) | O(n²) | O(n), recursion O(h) |
| 3. Bracket names | O(n · h · log n) | O(n²) characters on a chain | O(n) characters |
| 4. Numbers for shapes | O(n log n) | O(n²) if all hash codes collide | O(n) |
| Alternative: random hashing | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every pairing | The definition as code | Unusable from about 15 nodes on | To check other programs on tiny trees |
| 2. First partner that fits | Short; no extra data structure | Quadratic; deep recursion | Small trees; as a step in the explanation |
| 3. Bracket names | Easy to print and to check by eye | Long strings on deep trees | Flat trees, or if a readable name is wanted |
| 4. Numbers for shapes | Exact; short keys; also finds equal subtrees | Needs a map with list keys | The answer to give |
| Alternative: random hashing | No sort, no map; constant work per edge | A `YES` can be wrong with a tiny probability; the proof needs algebra | Many trees, tight time limits, no need for certainty |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is exact, it handles every shape, and its proof is one sentence per step.

**Is it optimal?** Almost. A correct program must read essentially the whole input in the worst case, so Ω(n) is a lower bound. Approach 4 has an extra log factor from the sort. There is a classic linear method by Aho, Hopcroft and Ullman. It goes level by level and sorts the lists with a kind of counting sort. For n = 10^5 the difference does not matter.

**When another one is better in practice:** bracket names are pleasant for debugging, because you can read them. Random hashing is useful when millions of small trees must be compared quickly and a second check is possible.

**Where to stop:** after Approach 4 without recursion. Mention the linear method in one sentence. Do not write it unless asked.

## 7. Interview script: code it and test it

### What I say while coding

> "I read the edges as undirected and store the neighbours. Then I walk down from node 1. When I go from v to a child, I delete v from the child's list. After that, the lists contain only children."

> "One detail in Java: `remove(v)` with an `int` removes the element at position v. I need the value, so v is an `Integer`."

> "The order array is filled while I read it. That's BFS without a queue object. Backwards, all children are finished before their parent."

> "For the key I create a new list per node. A key must not change after it's in the map, and I never touch it again."

> "The new number is `ids.size()` before the insertion: 0, 1, 2 and so on."

> "The map is created inside the loop over the tests and used by both trees of the test."

### Testing out loud

**Example 2 (normal cases):** test 1 is traced in section 4: both roots get 3, `YES`. Test 2:

| Tree | Node | Sorted key | Number |
|---|---|---|---|
| first | 5, 4, 3 | [] | 0 |
| first | 2 | [0, 0] | 1 (new) |
| first | 1 | [0, 1] | 2 (new) |
| second | 5, 4 | [] | 0 |
| second | 3, 2 | [0] | 3 (new) |
| second | 1 | [3, 3] | 4 (new) |

2 against 4: `NO`. Both trees have 1, 2 and 2 nodes at the depths 0, 1 and 2, so counting per depth would not be enough.

**Example 1, test 1:** the chain gives 0, 1, 2 from the bottom up. The root with two leaves has the new key [0, 0] and gets 3. 2 against 3: `NO`. **Test 2:** the second tree gives 2 → 0, 3 → 1, 1 → 2. 2 against 2: `YES`.

**n = 2:** both roots have the key [0] and the number 1: `YES`.

**Two chains with other labels:** `1 2`, `2 3`, `3 4` against `1 4`, `4 3`, `3 2`. Both give 0, 1, 2, 3 from the bottom up: `YES`.

**Two stars, n = 4:** both roots have the key [0, 0, 0] and the number 1: `YES`.

**The root in another place:** `1 2`, `2 3`, `3 4` against `2 1`, `1 3`, `3 4`. In the first tree, the root is the end of the chain and gets the number 3. In the second tree, the root has the children 2 and 3 with the numbers 0 and 1. The key [0, 1] is new and gets 4. `NO`. Without a root, both would be the same chain.

**A chain with 100,000 nodes:** there is no recursion, so the depth does not matter. My tests contain this case, and also stars, brooms (a chain with a star at its end), chains with a leaf at each node, and random trees of this size, plus one input with 1000 tests.

**Official tests:** all five programs print the expected answers on the 5 official CSES tests stored with this site. Those trees are small (n ≤ 15).

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Fixed root, order and labels do not matter, edges in both directions |
| Example by hand | 3 min | Two trees with exchanged children |
| Pairing | 5 min | The recursion, and why the first partner can be final |
| Names | 5 min | Brackets, sorting, why chains are expensive |
| Numbers | 6 min | The map, why both trees share it, the cost of sorting |
| Code | 10 min | Reading, order, numbers |
| Test | 6 min | Example 2, a chain, a star |
| Follow-ups | 6 min | No root, node values, counting |

**Where the time should go:** the step from comparing pairs to naming shapes. After that, the code is a loop over the nodes.

**If you get stuck:**

1. Compare the smallest trees first. How many shapes with 1, 2 or 3 nodes are there? Write them down and number them. You have then started the dictionary by hand.
2. If the pairing gets complicated, ask what you would write on a card for each child so that you can compare the cards.
3. If you cannot avoid recursion quickly, write the recursive version, say that a chain of 100,000 nodes can overflow the stack, and replace it afterwards.
4. If time is short, bracket names are a complete and correct solution. Say where they are slow.

## 9. Interviewer challenges

### About the idea

#### Why isn't it enough to compare the number of nodes at each depth?

**What they are testing:** whether you check a quick shortcut before you trust it.

**How to reason:** find two trees with the same counts and a different shape.

**What I say:** "Equal counts are necessary, but not enough. Take a root with two children and two more nodes below them. The two lower nodes can hang under the same child, or one under each. The counts are 1, 2, 2 in both cases, and the shapes differ."

**Nuance:** adding more counts, such as the numbers of children per depth, makes counterexamples larger, but does not remove them. Such counts are useful only for a quick `NO`.

#### In Approach 2, why is it safe to take the first partner that matches?

**What they are testing:** the exchange argument.

**How to reason:** assume that a better pairing exists and turn it into yours.

**What I say:** "If x matches y and also z, then y and z have the same shape. So whoever was going to take y can take z instead. My choice never destroys a solution."

**Nuance:** this works because the relation is an equality of shapes. For a relation like "fits into", x could fit into both y and z although y and z are different. Then the first choice can be wrong, and you need a real matching algorithm.

### About the recommended approach

#### What exactly does the sorting cost? You sort at every node.

**What they are testing:** whether you add up over the tree instead of multiplying the worst cases.

**How to reason:** the lists are small if there are many of them.

**What I say:** "A node with d children costs d log d. If I multiplied the largest d by the number of nodes, I'd get n² log n, but that can't happen. All the d's add up to n − 1, because each node is the child of one parent. So the total is at most n log n. The worst shape is one with large lists, such as a star."

**Nuance:** in a star, all numbers in the list are equal. Java's sort for objects recognises runs that are already in order, so this particular case takes linear time. That is implementation behaviour, and the bound does not need it.

#### Your keys are lists. How good is their hash code?

**What they are testing:** what stands behind "expected O(1)".

**How to reason:** `List.hashCode` multiplies by 31 and adds the next entry. Look for lists that collide.

**What I say:** "It's a weak hash. For example, [1, 31] and [2, 0] have the same hash code, because one more in the first place counts as much as 31 in the second. My sorted keys can collide like that too, such as [0, 63] and [1, 32]. The result stays correct, because the map compares the lists themselves. Only the time could suffer."

**Nuance:** I looked at four random trees of different kinds with n = 10^5. At most 8 different keys shared a hash code. If you want a bound without hashing, go level by level, sort all lists of one level, and number them in that order. That is O(n log n) in the worst case.

#### Why not write it recursively? The code would be shorter.

**What they are testing:** awareness of the input's worst shape.

**How to reason:** the recursion depth is the height of the tree, and nothing limits the height.

**What I say:** "A chain with 100,000 nodes needs 100,000 nested calls. With Java's default stack, I can't rely on that. My recursive version failed at 20,000 on my laptop. The BFS order costs one array and removes the question."

**Nuance:** starting a thread with a larger stack is a common trick in contests. The stack size is only a request to the platform, so it is not a guarantee.

## 10. Follow-up questions the interviewer might ask

**"The trees have no root."**
Then it is not known which nodes belong together at the top. Choose a node that every matching must respect: the centre of the tree. A tree has one or two centres. Hang both trees from their centres and use this method. See [[cses-tree-isomorphism-ii|Tree Isomorphism II]]. Still O(n log n) expected time and O(n) space.

**"The nodes have values, and the values must match too."**
Put the value into the key: value first, then the sorted numbers of the children. Same complexity.

**"The order of the children matters."**
Leave out the sort. Then the time is O(n) expected. For binary trees this is [[nc-same-tree|Same Tree]], where a simple walk through both trees is enough.

**"You get many trees. Group them by shape."**
Use one map for all of them, and group by the number of the root. O(N log N) expected time for N nodes in total. This shows the strength of names: the pairing method would have to compare every two trees.

**"How many different subtree shapes does one tree have?"**
That is the size of the map after one tree. O(n log n) expected time, O(n) space.

**"In how many ways can the tree be mapped onto itself?"**
For each node, multiply the results of its children, and for each group of g children with the same number also g!. A star with n nodes gives (n − 1)!. O(n log n) time, with the result modulo a prime.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing the labels.** Node 2 of the first tree has nothing to do with node 2 of the second. Only node 1 is special, because it is the root.
- **Pairing the children in the given order.** In Example 2, test 1, the partner of 2 is 3.
- **Using a set of child numbers instead of a list.** Two equal children then count once. For `1 2`, `1 3`, `1 4`, `2 5` against `1 2`, `1 3`, `2 4`, `2 5` the program says `YES`, but the root has three children in one tree and two in the other (verified).
- **Multiplying the sort by n.** The lists add up to n − 1 entries in total.

### Implementation mistakes

Every output below comes from running the mistake.

> [!MISTAKE] One map per tree
> Test 2 of Example 2 then prints `YES` instead of `NO`, because the numbers of the two trees have different meanings. The official example still passes.

> [!MISTAKE] Forgetting to sort
> Test 1 of Example 2 prints `NO` instead of `YES`. The official example still passes, because its nodes have at most two children, and these are both leaves.

- **Going through the nodes from the top down.** The numbers of the children are not ready yet and are all 0. Test 2 of Example 2 prints `YES`.
- **Bracket names without the opening bracket.** All names become `))…)`, one bracket per node. The official example prints `YES`, `YES`.
- **Comparing strings with `==`.** The official example prints `NO`, `NO`, since two equal strings built at run time are different objects.
- **`remove((int) v)` on a list of `Integer`.** This removes by position. The official example ends with an `IndexOutOfBoundsException`.
- **Keeping the parent in the list of children.** The walk goes back up and runs past the end of the order array: `ArrayIndexOutOfBoundsException`.
- **Clearing one large map for each test.** In OpenJDK, `HashMap.clear()` goes over the whole table, and the table stays as large as the largest test made it. With 1000 tests after a large one, that adds up. Create a new map per test.

## 12. Pattern recognition

**The pattern:** a canonical form, built from the bottom up. Give equal things equal names, so that comparing becomes looking up. Replace long names by numbers from a dictionary.

**Signals in the problem statement:**

- "Can be drawn so that they look the same", "equal up to renaming", "the order does not matter".
- Comparing one thing with many others: find a name for each instead of comparing pairs.
- A recursive structure in which a node is described completely by its children.

**Related problems in this list:**

- [[cses-tree-isomorphism-ii|Tree Isomorphism II]]: the same question without a root.
- [[nc-same-tree|Same Tree]]: the order of the children matters, so no names are needed.
- [[nc-subtree-of-another-tree|Subtree of Another Tree]]: equal numbers for equal subtrees answer this question too.
- [[nc-group-anagrams|Group Anagrams]]: sort the letters to get a name that does not depend on their order.
- [[cses-subordinates|Subordinates]]: a smaller example of going through a tree from the leaves upwards without recursion.

The lesson [[a6-nary-trees|N-ary Trees]] covers trees with any number of children.

**Takeaway:** do not compare everything with everything. Compute a name for each thing such that equal things get equal names, and compare the names.

## 13. 60-second revision card

**Key insight:** a rooted shape is determined by the shapes of its children, without their order. So number the shapes: the sorted list of the children's numbers is the key.

**Invariant:** two nodes that have been handled, from either tree, have the same number exactly when their subtrees have the same shape.

**Complexity:** O(n log n) expected time, O(n) space. All lists together have n − 1 entries per tree.

**Code skeleton:**

```java title="Tree Isomorphism I: numbers for shapes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class Main {
    static StreamTokenizer in;

    public static void main(String[] args) throws IOException {
        in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        for (int t = next(); t > 0; t--) {
            int n = next();
            Map<List<Integer>, Integer> ids = new HashMap<>();   // shared by both trees
            System.out.println(rootId(n, ids) == rootId(n, ids) ? "YES" : "NO");
        }
    }

    static int rootId(int n, Map<List<Integer>, Integer> ids) throws IOException {
        List<List<Integer>> near = new ArrayList<>(), keys = new ArrayList<>();
        for (int v = 0; v <= n; v++) {
            near.add(new ArrayList<>());
            keys.add(new ArrayList<>());
        }
        for (int e = 1; e < n; e++) {
            int a = next(), b = next();
            near.get(a).add(b);
            near.get(b).add(a);
        }
        int[] order = new int[n], parent = new int[n + 1];
        order[0] = 1;
        for (int i = 0, filled = 1; i < n; i++) {
            for (int w : near.get(order[i])) {
                if (w == parent[order[i]]) continue;
                parent[w] = order[i];
                order[filled++] = w;
            }
        }
        int id = 0;
        for (int i = n - 1; i >= 0; i--) {       // children first
            List<Integer> key = keys.get(order[i]);
            key.sort(null);
            ids.putIfAbsent(key, ids.size());
            id = ids.get(key);
            keys.get(parent[order[i]]).add(id);
        }
        return id;                               // the root comes last
    }

    static int next() throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Sort the numbers of the children, and keep repeated ones.
- Use one map for both trees, and a new map for each test.
- No recursion: a chain can have 100,000 nodes.
- Edges can come in either direction.

**What to say in one breath:** "From the leaves upwards, each node gets a number for its shape. The key is the sorted list of its children's numbers, looked up in one hash map for both trees. New lists get the next number. The trees match if the roots have the same number. The lists have n − 1 entries in total, so sorting costs O(n log n), and reversed BFS order replaces the recursion."
