---
problemId: nc-clone-graph
title: Clone Graph
source: neetcode
sourceUrl: https://leetcode.com/problems/clone-graph/
difficulty: medium
patterns: [graphs, dfs, bfs, hashing]
relatedLessons: [a8-bfs, a8-graph-representation, a1-hashmap, a1-recursion, a14-clarifying-requirements]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get one node of a connected graph. Each node has a value and a list of its neighbours. Links always go in both directions. Make a complete copy of the graph: new nodes with the same values, linked in the same way. The copy must not contain any node of the original. Return the copy of the node that you were given.

```text
class Node {
    public int val;
    public List<Node> neighbors;
}
```

The examples write a graph as a list of lists. The first inner list holds the neighbours of the node with value 1, the second one those of node 2, and so on. The given node is always node 1.

**Example 1**

- Input: `adjList = [[2, 4], [1, 3], [2, 4], [1, 3]]`
- Output: `[[2, 4], [1, 3], [2, 4], [1, 3]]`
- Why: the four nodes form a square 1–2–3–4–1. The copy is a square of four new nodes. It looks the same when it is written down.

**Example 2**

- Input: `adjList = [[]]`
- Output: `[[]]`
- Why: there is one node, and it has no neighbours.

**Example 3**

- Input: `adjList = []`
- Output: `[]`
- Why: there is no node. Your method gets `null` and returns `null`.

**What the problem statement guarantees**

- There are between 0 and 100 nodes.
- The values are between 1 and 100, and no value appears twice.
- There are no repeated links, and no node is its own neighbour.
- The graph is connected: you can reach every node from the given one.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The solution is about ten lines long. The hard part is one question that you must be able to answer at every moment.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw two nodes that are neighbours of each other. Copy them by hand, and write down every step.
3. Say what a wrong copy could look like that still prints the same lists.
4. Write the code.
5. Trace it on the square of Example 1. How many new nodes did you make?

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> You copy node 1 and come to its neighbour 2. Node 2 has node 1 as a neighbour. What do you do now? What would you need to know?

> [!HINT] Hint 2: the kind of tool you need
> Walk through the graph with a depth-first or breadth-first search. While you walk, keep a hash map from each original node to its copy.

> [!HINT] Hint 3: almost the whole plan
> Write a method that returns the copy of a node. If the map has one already, return it. Otherwise make a new node, put it into the map at once, and only then go through the neighbours: call the method for each and add the result to the new list. Think about why "at once" is important.

**Check yourself before revealing the walkthrough**

- [ ] My program ends on two nodes that are neighbours of each other
- [ ] The square gives exactly four new nodes
- [ ] No list of the copy contains an original node
- [ ] `null` gives `null`
- [ ] I can explain which two jobs my map has

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get a reference to one node, not a list of all nodes. From there I reach everything over the neighbour lists. I return the copy of this node. Is that right?

**Interviewer:** Yes. It's a deep copy.

**Me:** "Deep" means that all nodes are new, not only the first one. So in the copy, no reference may lead back to an original node. And the original stays as it is?

**Interviewer:** Correct on both.

**Me:** Can I get `null`?

**Interviewer:** Yes, for the empty graph.

**Me:** Are the values unique? If they are, I could use them as names.

**Interviewer:** They are here. Would your solution need that?

**Me:** I'd rather not depend on it. I can use the node objects themselves as keys. Then equal values do no harm. Now let me look at the smallest graph with a problem: two nodes, 1 and 2.

```text
original:    1 <---> 2          1.neighbors = [2]
                                2.neighbors = [1]

copy 1:   make 1'.   1'.neighbors needs the copy of 2.
copy 2:   make 2'.   2'.neighbors needs the copy of 1.
          The copy of 1 exists already! It is 1', not a new node.
```

**Me:** So when I come to a node, I must know whether I've copied it before, and if so, where the copy is. "Visited: yes or no" is not enough. I need the copy itself, to put it into the list.

**Interviewer:** What would happen without it?

**Me:** I'd make a second copy of 1, then a second copy of 2, and so on without end.

**Me:** One more thing. Does the order of the neighbours matter?

**Interviewer:** Keep the order.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 100 nodes | Very small. A path makes a recursion 100 calls deep at most, so recursion is safe. The empty graph needs its own check. |
| Values from 1 to 100, all different | An array with 101 places could replace the map. I don't need that. |
| No repeated links, no node is its own neighbour | At most 100 · 99 / 2 = 4950 links. My solution would copy the special cases correctly as well. |
| The graph is connected | One search from the given node finds everything. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| No node of the original may appear in the copy | I only ever add nodes to new lists that come out of the map. |
| The original must not change | No marks inside the original nodes. |
| The order of the neighbours stays | I go through each list from front to back. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| `Node` does not override `equals` and `hashCode` | That is so in the class of the statement. Then a `HashMap` compares nodes by identity: two entries are the same only if they are the same object. |
| Nobody changes the graph while I copy it | A copy during a change would have no defined meaning. |

### Edge cases I will keep in mind

- No node: `null`.
- One node without neighbours: `[[]]`.
- Two nodes that point to each other: `[[2], [1]]`.
- A triangle: `[[2, 3], [3, 1], [1, 2]]`.
- A node with many neighbours: `[[4, 2, 3], [1], [1], [1]]`.
- All 100 nodes linked with each other, and a path of 100 nodes.

## 4. Think out loud: from first idea to best solution

> "The first idea is to copy a node and then copy its neighbours. That runs in circles, so I need to remember what was copied. I can keep two lists, originals and copies, and search in them. That's correct, but each question costs a walk through the list. A hash map answers it at once. Then only the way of walking is left: with recursion or with a queue."

**The idea that does not work.** For a tree, this would be enough: "make a new node, then copy each neighbour and add it to the list." In this problem, every link goes both ways. I ran this version on the square and stopped it after six calls:

```text
copyOf(1)
  copyOf(2)            first neighbour of 1
    copyOf(1)          first neighbour of 2: node 1 again
      copyOf(2)
        copyOf(1)
          copyOf(2)    ... and so on, with a new node each time
```

Without the stop, it ends with a `StackOverflowError`. The reason is not the recursion. The reason is that `copyOf(1)` does not know about the earlier `copyOf(1)`. All correct solutions below repair exactly this.

### Approach 1: Two lists and a search by position

#### What I say out loud

> "First I collect all original nodes in a list. Then I make one new node for each, at the same position in a second list. Then I go through all links. For a link from a to b, I look up the position of b in the first list, and I take the node at the same position in the second list. This is correct, but the lookup walks through the list each time."

#### Intuition

Separate the two tasks. Making the nodes is easy if you don't think about the links. Setting the links is easy if all new nodes exist already. The position in the list connects an original with its copy.

```text
position        0     1     2     3
originals       1     2     4     3
copies          1'    2'    4'    3'

link 2 -> 3:   3 stands at position 3,  so 2' gets 3'
```

The order is 1, 2, 4, 3, because node 1 names 2 and 4, and node 3 is found over node 2.

#### Algorithm

1. If the node is `null`, return `null`.
2. Put the given node into the list `originals`. Go through this list while it grows: add each neighbour that is not in it yet.
3. For each original, add a new node with the same value to `copies`.
4. For each original at position i and each of its neighbours: find the neighbour's position p, and add `copies[p]` to the list of `copies[i]`.
5. Return `copies[0]`.

#### Why it is correct

- **All nodes are found.** The graph is connected. Every neighbour of a node in the list is in the list as well. So no node on any path from the start can be missing.
- **One copy per original.** A node enters `originals` only if it is not there yet. The comparison uses `==`, so it is about the object, not the value.
- **The links are right.** Step 4 repeats every entry of every neighbour list, in the same order. It adds only nodes from `copies`, so no original gets into the copy.

#### Dry run

The square `[[2, 4], [1, 3], [2, 4], [1, 3]]`. Step 2, collecting:

| i | Node | Neighbours | `originals` afterwards |
|---|---|---|---|
| 0 | 1 | 2 is new, 4 is new | 1, 2, 4 |
| 1 | 2 | 1 is known, 3 is new | 1, 2, 4, 3 |
| 2 | 4 | 1 and 3 are known | 1, 2, 4, 3 |
| 3 | 3 | 2 and 4 are known | 1, 2, 4, 3 |

Step 4, setting the links:

| i | Copy | Positions of the neighbours | List of the copy |
|---|---|---|---|
| 0 | 1′ | 2 at 1, 4 at 2 | 2′, 4′ |
| 1 | 2′ | 1 at 0, 3 at 3 | 1′, 3′ |
| 2 | 4′ | 1 at 0, 3 at 3 | 1′, 3′ |
| 3 | 3′ | 2 at 1, 4 at 2 | 2′, 4′ |

(I write a copy with a prime: 1′ is the copy of 1.)

#### Java code

```java title="Approach 1: two lists and a search by position"
import java.util.ArrayList;
import java.util.List;

// The class Node is provided by the judge.
class Solution {
    public Node cloneGraph(Node node) {
        if (node == null) return null;

        // Step 1: list all nodes. The list grows while the loop walks over it.
        List<Node> originals = new ArrayList<>();
        originals.add(node);
        for (int i = 0; i < originals.size(); i++) {
            for (Node next : originals.get(i).neighbors) {
                if (placeOf(next, originals) == -1) originals.add(next);
            }
        }

        // Step 2: one new node for each, at the same place in a second list.
        List<Node> copies = new ArrayList<>();
        for (Node original : originals) copies.add(new Node(original.val));

        // Step 3: repeat every link between the copies.
        for (int i = 0; i < originals.size(); i++) {
            for (Node next : originals.get(i).neighbors) {
                copies.get(i).neighbors.add(copies.get(placeOf(next, originals)));
            }
        }
        return copies.get(0);
    }

    /** The index of this very object in the list, or -1. */
    private static int placeOf(Node node, List<Node> list) {
        for (int i = 0; i < list.size(); i++) {
            if (list.get(i) == node) return i;
        }
        return -1;
    }
}
```

#### Time complexity

**O(V · (V + E))**, where V is the number of nodes and E the number of links. There are 2E entries in all neighbour lists. For each entry, `placeOf` is called twice, once in step 2 and once in step 4. Each call looks at up to V places. For V = 100 with all 4950 links, I counted 999,801 looks. By the rough guide of 10^8 simple steps per second, that is about 10 ms. So it passes here. With 10^5 nodes and as many links, it would be on the order of 10^10.

#### Space complexity

**O(V)** beyond the output: two lists with V references. The new nodes and their lists are the output.

#### The bridge to the next approach

> "Almost all the work is in `placeOf`. It always answers the same question: which copy belongs to this original? A position is only a detour. I want to go from the original directly to its copy. That's a map: the key is the original node, the value is its copy. And with a map I don't need three separate steps any more. I can make the copy at the moment when I meet the node."

### Approach 2: Depth-first search with a map (recommended)

#### What I say out loud

> "I write a method `copyOf(node)` that returns the one copy of a node. If the map has a copy, I return it. Otherwise I make a new node, and I put it into the map right away, before I look at the neighbours. Then I go through the neighbours, call `copyOf` for each, and add the result to the list of the new node."

#### Intuition

What does a call promise? `copyOf(node)` returns the one and only copy of this node. Whoever calls it does not care whether the copy is new or old, or whether its list is complete already.

The last part is the surprising one. While node 1 is being copied, its copy 1′ exists, but its list is still empty. Node 2 gets a reference to this unfinished node. That is fine, because a reference to an object stays valid while the object is being filled. When all calls are done, all lists are complete.

So the map has two jobs:

- it says whether a node was visited, and so it stops the circles;
- it gives back the copy that belongs into the new list.

The search itself is a **depth-first search** (DFS): it follows the first neighbour as far as possible before it tries the second one. The lesson [[a8-bfs|BFS and DFS]] has a section about cloning, with the same map.

```mermaid title="The calls of copyOf for the square, in order"
flowchart TD
    A["copyOf(1): new"] --> B["copyOf(2): new"]
    B --> C["copyOf(1): known"]
    B --> D["copyOf(3): new"]
    D --> E["copyOf(2): known"]
    D --> F["copyOf(4): new"]
    F --> G["copyOf(1): known"]
    F --> H["copyOf(3): known"]
    A --> I["copyOf(4): known"]
```

Compare this with the endless version. The second `copyOf(1)` is there again, but now it is a leaf: it finds 1′ in the map and returns. There are nine calls: one from outside, and one for each of the eight list entries. Only four of them make a new node.

#### Algorithm

1. If the given node is `null`, return `null`.
2. `copyOf(node)`:
   - If the map contains the node, return its copy.
   - Make a new node with the same value and put the pair into the map.
   - For each neighbour in order: add `copyOf(neighbour)` to the list of the new node.
   - Return the new node.

#### Why it is correct

- **It ends.** A new node is made only for an original that is not in the map, and then it is in the map at once. So there are at most V calls that make a node. Only these calls start further calls.
- **One copy per original.** The map has one entry per original, and an entry is never replaced.
- **All links are there, in the right order.** The call that makes a copy goes through the whole neighbour list of its original. For each entry, it adds the copy of exactly this neighbour.
- **Nothing is shared.** Only results of `copyOf` go into the new lists, and these are always new nodes.
- **Nothing is missing.** The graph is connected, so every node is reached over some path, as in every search.

**Invariant:** whenever a call of `copyOf` starts, the map contains exactly the originals that were met before, each with its only copy.

**The 20-second version to say to the interviewer:**

> "The map goes from original to copy. It's my visited set and my address book at the same time. I register a copy before I follow the links, so a circle finds it and stops. Every node is created once, and every list entry is copied once. So it's O(V + E)."

#### Dry run

The square again.

| Step | Call | Map afterwards | What happens |
|---|---|---|---|
| 1 | `copyOf(1)` | 1 | new, make 1′ |
| 2 | `copyOf(2)` | 1, 2 | new, make 2′ |
| 3 | `copyOf(1)` | 1, 2 | known, so 2′ gets 1′: list of 2′ is 1′ |
| 4 | `copyOf(3)` | 1, 2, 3 | new, make 3′ |
| 5 | `copyOf(2)` | 1, 2, 3 | known: list of 3′ is 2′ |
| 6 | `copyOf(4)` | 1, 2, 3, 4 | new, make 4′ |
| 7 | `copyOf(1)` | all | known: list of 4′ is 1′ |
| 8 | `copyOf(3)` | all | known: list of 4′ is 1′, 3′; return 4′ |
| | back in 3 | all | list of 3′ is 2′, 4′; return 3′ |
| | back in 2 | all | list of 2′ is 1′, 3′; return 2′ |
| | back in 1 | all | list of 1′ is 2′ |
| 9 | `copyOf(4)` | all | known: list of 1′ is 2′, 4′; return 1′ |

In step 8, node 4′ gets the reference to 3′, although the list of 3′ is not complete yet. One line later, it is.

#### Java code

```java title="Approach 2: depth-first search with a map (recommended)"
import java.util.HashMap;
import java.util.Map;

// The class Node is provided by the judge.
class Solution {
    public Node cloneGraph(Node node) {
        return node == null ? null : copyOf(node, new HashMap<>());
    }

    /** Returns the one copy of this node. Makes it on the first visit. */
    private static Node copyOf(Node node, Map<Node, Node> copies) {
        Node known = copies.get(node);
        if (known != null) return known;

        Node copy = new Node(node.val);
        copies.put(node, copy);                        // before the loop: a cycle must find it
        for (Node next : node.neighbors) {
            copy.neighbors.add(copyOf(next, copies));
        }
        return copy;
    }
}
```

#### Time complexity

**O(V + E) expected**, assuming that the hash codes spread well. There is one call from outside and one per list entry, so 1 + 2E calls. Each call makes one or two map operations. V of the calls make a node. For the graph with 100 nodes and all 4950 links, I counted 9,901 calls. Approach 1 needed almost a million looks.

If many keys fell into the same bucket of the hash map, a lookup would take longer, up to O(V) in the worst case. The default hash code of an object does not depend on its values, so an input cannot cause this on purpose.

#### Space complexity

**O(V)** beyond the output: the map has V entries, and the recursion is at most V calls deep, plus one call that returns at once. In a path of 100 nodes it is that deep. The Java default stack handles this easily.

#### The bridge to the next approach

> "In time this is as good as it gets, because every link must be written once. The only weak point is the depth of the recursion. For 100 nodes it doesn't matter. For a path with a million nodes it would. The same map works with a queue instead of the recursion."

### Alternative: breadth-first search with a map

Use this version if the graph can be large and deep, or if the interviewer asks for a solution without recursion.

#### What I say out loud

> "The queue holds originals whose links I still have to copy. I take one out and go through its neighbours. If a neighbour has no copy yet, I make one and put the neighbour into the queue. In any case, I add the copy of the neighbour to the list. So each node enters the queue once."

#### Intuition

In the recursion, a node is made and its links are followed in one go. Here these two steps are apart in time. A copy is made when its original is seen for the first time. Its list is filled later, when the original comes out of the queue. The map remembers the copy in between.

#### Algorithm

1. If the node is `null`, return `null`.
2. Make the copy of the given node, and put the original into the queue.
3. While the queue is not empty: take out an original. For each neighbour:
   - if it has no copy, make one and put the neighbour into the queue;
   - add the copy of the neighbour to the list of the current copy.
4. Return the copy of the given node.

#### Why it is correct

A node enters the queue exactly when its copy is made, so once. When it is taken out, its complete list is copied. All nodes are reached, because the graph is connected. Only nodes from the map go into the lists.

#### Dry run

| Taken out | New copies | List of its copy | Queue afterwards |
|---|---|---|---|
| start | 1′ | | 1 |
| 1 | 2′, 4′ | 2′, 4′ | 2, 4 |
| 2 | 3′ | 1′, 3′ | 4, 3 |
| 4 | none | 1′, 3′ | 3 |
| 3 | none | 2′, 4′ | empty |

Four nodes were taken out, and eight list entries were written.

#### Java code

```java title="Alternative: breadth-first search with a map"
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

// The class Node is provided by the judge.
class Solution {
    public Node cloneGraph(Node node) {
        if (node == null) return null;
        Map<Node, Node> copies = new HashMap<>();
        ArrayDeque<Node> queue = new ArrayDeque<>();   // originals whose links are not copied yet
        copies.put(node, new Node(node.val));
        queue.add(node);
        while (!queue.isEmpty()) {
            Node original = queue.remove();
            Node copy = copies.get(original);
            for (Node next : original.neighbors) {
                if (!copies.containsKey(next)) {       // first meeting: make the copy
                    copies.put(next, new Node(next.val));
                    queue.add(next);
                }
                copy.neighbors.add(copies.get(next));  // for every neighbour, known or new
            }
        }
        return copies.get(node);
    }
}
```

#### Time complexity

**O(V + E) expected**, as before. Each node is taken out once, and each of the 2E entries is handled once with at most three map operations.

#### Space complexity

**O(V)** beyond the output: the map and the queue. There is no recursion, so the call stack stays flat.

## 5. Comparison table

V = number of nodes (at most 100), E = number of links (at most 4950). "Expected" assumes that hash codes spread well. The space is without the copy itself.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Two lists, search by position | O(V · (V + E)) | O(V · (V + E)) | O(V) |
| 2. Depth-first search with a map | O(V + E) | O(V · (V + E)) if all hash codes collide | O(V) |
| Alt. Breadth-first search with a map | O(V + E) | O(V · (V + E)) if all hash codes collide | O(V) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Two lists, search by position | No hashing; making and linking are separate | Walks through the list for each link | Tiny graphs, or as the first step |
| 2. Depth-first search with a map | Very short; the idea is in one method | Depth of the recursion | The answer |
| Alt. Breadth-first search with a map | No recursion | A few more lines; two places where copies are made | Large or deep graphs |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is short enough to write without mistakes, and it shows the one idea of this problem.

**Is it optimal?** Yes. The copy has V nodes and 2E list entries, and they must all be written. So every solution needs at least on the order of V + E steps.

**When another one is better in practice:** the version with a queue, if the graph can be deep. If you know that the values are 1 to 100 and unique, an array `Node[101]` with the value as the index can replace the map. That removes the hashing. But then the code is tied to a rule of this one statement.

**When to stop:** after you have traced two nodes that point to each other. If this works, the circles work.

## 7. Interview script: code it and test it

### What I say while coding

> "The method from the statement gets one node. I need the map in all calls, so I write a helper with the map as a parameter."

> "First the lookup. If there's a copy, I return it. This line stops the circles."

> "Then the new node, and in the next line it goes into the map. The order is important. If I filled the list first, a circle would come back here, find nothing, and start again."

> "In the loop I add `copyOf(next)`, never `next` itself. `next` is an original."

> "The `null` check is outside. Inside the graph there are no `null` neighbours."

### Testing out loud

**Normal case:** the square. Four new nodes, lists `[2, 4]`, `[1, 3]`, `[2, 4]`, `[1, 3]`. Correct.

**No node:** `null`. The method returns `null` at once. Correct.

**One node:** `[[]]`. New node 1′, no neighbours, the loop does not run. Returns 1′, a new object. Correct.

**Two nodes:** `[[2], [1]]`. `copyOf(1)` makes 1′ and calls `copyOf(2)`. That makes 2′ and calls `copyOf(1)`, which is known. So 2′ gets 1′, and then 1′ gets 2′. Two nodes. Correct.

**Triangle:** `[[2, 3], [3, 1], [1, 2]]`. 1′ is made, then 2′, then 3′ (3 is the first neighbour of 2). 3′ gets 1′ and 2′. Back in 2, 2′ gets 3′ and 1′. Back in 1, 1′ gets 2′ and then the known 3′. The order in each list is kept. Correct.

**Many neighbours:** `[[4, 2, 3], [1], [1], [1]]`. 1′ calls for 4, 2 and 3 in this order. Each of them finds 1′ in the map. The list of 1′ is `[4, 2, 3]`. Correct.

**The largest cases:** all 100 nodes linked: 9,901 calls. A path of 100 nodes: 100 nested calls that make a node. Both are harmless.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Deep copy, `null`, unique values, order of the lists |
| Two nodes by hand | 3 min | See that a visited mark is not enough |
| First version | 3 min | Two lists; what the search by position costs |
| Map and recursion | 4 min | What `copyOf` promises; when to register the copy |
| Code | 5 min | Helper with the map, `null` check |
| Trace | 5 min | The square, with the unfinished copy |
| Challenges and follow-ups | the rest, about 20 min | Recursion depth, testing a deep copy, several components |

**Where the time should go:** into the moment when a copy is used before its list is complete. If you can explain why this is allowed, the interviewer knows that you understand references.

**If you get stuck:**

1. Do it in two passes: first make all copies and store them in the map, then set all links. It is the same running time and easier to think about.
2. If your program never ends, print the value at the start of each call. For two nodes, you will see 1, 2, 1, 2.
3. If the lists are wrong, check what you add: the copy or the original.

## 9. Interviewer challenges

### About the idea

#### Why do you put the copy into the map before you copy the neighbours?

**What they are testing:** whether you know the one line whose position matters.

**How to reason:** move the line behind the loop, and follow two nodes that point to each other.

**What I say:** "While I copy the neighbours of 1, I come back to 1. At this moment the map must know 1′. If I register it only after the loop, the lookup finds nothing. Then I copy 1 again, and it never ends. I tried it on the square: `StackOverflowError`."

**Nuance:** for a tree with links in one direction only, the later position would work. That is why this mistake often comes from code that was written for trees.

#### Node 2′ gets a reference to 1′, but the list of 1′ is not complete. Is that not a problem?

**What they are testing:** whether you can tell a reference from a value.

**How to reason:** ask when somebody reads the list of 1′, and what the reference points to.

**What I say:** "No. The list of 2′ stores a reference to the object 1′. It doesn't store the contents. While copying, nobody looks into the list of 1′. When the first call returns, it's complete, and 2′ sees the finished node, because it's the same object."

**Nuance:** it would be a problem if another thread used the copy before the method returns. Hand the result out only at the end.

#### Why is the key the node and not the value?

**What they are testing:** whether you depend on a guarantee without noticing.

**How to reason:** what identifies a node? The statement says that the values are unique, but a key by identity needs no such promise.

**What I say:** "With unique values, both work. But if two nodes had the value 7, a map by value would give both the same copy, and the graph would change its shape. A map by node has no such problem. `Node` doesn't override `equals`, so `HashMap` compares the objects."

**Nuance:** if the class did override `equals`, for example by value, I would use `IdentityHashMap`. It always compares with `==`.

### About testing

#### The output looks exactly like the input. How do you test that it is a real copy?

**What they are testing:** whether you see that comparing the printed lists is not enough. Returning the original itself would pass that test.

**How to reason:** what must be true for the objects, not for the values?

**What I say:** "Three checks. First, the same shape: the same values and the same lists. Second, no object of the copy is an object of the original. For that I put all originals into an identity set and walk through the copy. Third, there's exactly one new node per original. And I check that the original wasn't changed."

**Nuance:** the third check catches a quiet mistake, a node that was copied twice. The printed lists can still look right in that case, if they are written down by value.

## 10. Follow-up questions the interviewer might ask

**"The graph is not connected. You get a list of all nodes."**
Call `copyOf` for each node of the list, with the same map. Nodes that are copied already return at once. O(V + E) expected time, O(V) space.

**"The links have a direction."**
The code stays the same. It never uses that links go both ways. With a direction, you copy what can be reached from the given node.

**"Each link has a weight."**
Then a node has a list of edges, each with a target and a weight. Make a new edge object for each one, with `copyOf(edge.target)` and the same weight. The map still holds only nodes. O(V + E) expected time.

**"Copy a list whose nodes have an extra pointer to any other node."**
That is [[nc-copy-list-with-random-pointer|Copy List With Random Pointer]]. The map from original to copy is the same. Because it is a list, there is also a trick with O(1) extra space: put each copy directly behind its original. A general graph has no such place for the copy.

**"The graph has ten million nodes, and some are very deep."**
Use the version with the queue. The map becomes the largest part of the memory. If you may add a field to the original nodes, store the copy there and remove it afterwards. Or number the nodes and use an array.

**"Write the graph to a file and read it again."**
Give each node a number in the order of the first visit. Write the value and the numbers of the neighbours. When reading, first make all nodes, then set the links. These are the two passes of Approach 1, with the number as the position. See [[nc-serialize-deserialize-tree|Serialize Deserialize Tree]] for the version with trees.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using only a visited set.** It tells you that node 1 was seen. But the list of 2′ needs the node 1′, and a set cannot give it to you.
- **Copying as in a tree.** In a tree, no child leads back. Here every single link does.
- **Copying only the first node.** `new Node(node.val)` with the old list is a shallow copy: the neighbours are the original nodes.
- **Believing that equal output proves a deep copy.** `return node;` prints the same lists.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] Registering the copy after the loop
> On the square, the program ends with a `StackOverflowError`. The line `copies.put(node, copy)` must come before the first recursive call.

> [!MISTAKE] In the breadth-first version: adding the link only for new nodes
> If `copy.neighbors.add(...)` stands inside the `if`, the square becomes `[[2, 4], [3], [], []]`. Every link to a known node is lost. Making a copy depends on the `if`, but adding a link does not.

- **Adding `next` instead of its copy.** The printed lists look perfect, but the copy leads directly back into the original.
- **`copy.neighbors = node.neighbors`.** Both nodes then share one list, and a change in one shows up in the other.
- **Forgetting `null`.** `node.val` then throws a `NullPointerException` for the empty graph.
- **A map as a static field that is never cleared.** The next call would find nodes from the last graph.

## 12. Pattern recognition

**The pattern:** walk through a structure with circles and keep a map from old to new. The map is the visited set and gives you the partner at the same time.

**Signals in the problem statement:**

- "Deep copy" or "clone" of something with references.
- An object can be reached in more than one way.
- The result must have the same shape, not only the same values.

**Related problems in this list:**

- [[nc-copy-list-with-random-pointer|Copy List With Random Pointer]]: the same map for a list with extra pointers.
- [[nc-number-of-connected-components|Number of Connected Components]]: a search with a plain visited mark, where no partner is needed.
- [[nc-serialize-deserialize-tree|Serialize Deserialize Tree]]: copy a structure by way of text.
- [[nc-evaluate-division|Evaluate Division]]: another search that stores a result for every node it meets.

**Takeaway:** register first, then follow the links. That one rule makes copying safe for every kind of graph.

## 13. 60-second revision card

**Key insight:** when you meet a node again, you need its copy, not only the fact that you were there. So keep a map from original to copy.

**Invariant:** every original that was met has exactly one copy in the map, even if the list of this copy is still being filled.

**Complexity:** O(V + E) expected time, O(V) space besides the copy.

**Code skeleton:**

```java title="Clone Graph: the core"
import java.util.HashMap;
import java.util.Map;

class Solution {
    public Node cloneGraph(Node node) {
        return node == null ? null : copyOf(node, new HashMap<>());
    }

    private static Node copyOf(Node node, Map<Node, Node> copies) {
        if (copies.containsKey(node)) return copies.get(node);
        Node copy = new Node(node.val);
        copies.put(node, copy);                               // first register, then recurse
        for (Node next : node.neighbors) copy.neighbors.add(copyOf(next, copies));
        return copy;
    }
}
```

**Main traps:**

- `put` before the loop.
- Add `copyOf(next)`, not `next`.
- Add a link for known neighbours too.
- `null` in, `null` out.
- Test the objects, not only the printed lists.

**What to say in one breath:** "I walk through the graph with a DFS and a map from original to copy. If a node is in the map, I return its copy. Otherwise I create it, register it right away, so that circles stop, and then fill its list with the copies of its neighbours. Each node and each link is handled once: O(V + E)."
