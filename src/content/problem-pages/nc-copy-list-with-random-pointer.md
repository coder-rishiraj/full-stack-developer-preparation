---
problemId: nc-copy-list-with-random-pointer
title: Copy List With Random Pointer
source: neetcode
sourceUrl: https://leetcode.com/problems/copy-list-with-random-pointer/
difficulty: medium
patterns: [linked-list, hashing]
relatedLessons: [a4-singly-linked-lists, a1-hashmap, a2-hashing, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get `head`, the first node of a linked list. Each node has a value and two links: `next`, as usual, and `random`, which leads to any node of the list or to `null`. It can lead forwards, backwards, or to the node itself.

Build a **deep copy** of the list and return its first node. The copy consists of n brand-new nodes. Each new node has the same value as its original. If original X links to original Y, then the copy of X must link to the copy of Y, for `next` and for `random`. No link of the copy may lead to an original node.

The examples write a list as pairs `[value, index of the random target]`, with `null` for no target. Your method does not get these indices. It only gets `head`.

**Example 1**

- Input: `head = [[7, null], [13, 0], [11, 4], [10, 2], [1, 0]]`
- Output: `[[7, null], [13, 0], [11, 4], [10, 2], [1, 0]]`
- Why: five new nodes. The new 13 links to the new 7 (index 0), the new 11 to the new 1 (index 4), and so on.

**Example 2**

- Input: `head = [[1, 1], [2, 1]]`
- Output: `[[1, 1], [2, 1]]`
- Why: both random links lead to the second node. In the copy they lead to the new second node. The second one links to itself.

**Example 3**

- Input: `head = [[3, null], [3, 0], [3, null]]`
- Output: `[[3, null], [3, 0], [3, null]]`
- Why: all values are equal, but these are three different nodes. The copy also has three.

**What the problem statement guarantees**

- 0 ≤ n ≤ 1000, so the list can be empty.
- −10^4 ≤ `Node.val` ≤ 10^4. Values may repeat.
- `random` is `null` or leads to a node of the list.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. Copying a normal list is a five-line loop. The second link is what needs an idea. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw three nodes with a forward, a backward and a self link. Draw the copy next to it.
3. Write the loop that copies the values and `next`. Then say exactly what is missing for `random`.
4. Find any correct method, even a slow one.
5. Afterwards, ask whether you can do it with only a fixed number of extra variables.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You stand on an original node, and its random link leads to some original node Y. Which one question do you have to answer to set the link in the copy? Why doesn't the value of Y answer it?

> [!HINT] Hint 2: the kind of tool you need
> You need a way to get from any original node to its copy, quickly. A lookup table with the node itself as the key does that. Make sure all copies exist before you look them up.

> [!HINT] Hint 3: almost the whole plan
> Walk over the list twice. First create one copy per node and store it under its original. Then set both links of each copy by looking up the originals' targets. To save the table, think about where you could put each copy so that its original leads to it.

**Check yourself before revealing the walkthrough**

- [ ] My method returns `null` for an empty list
- [ ] It works when a random link leads to its own node
- [ ] It works when all values are equal
- [ ] No link of my copy leads to an original node
- [ ] The original list is unchanged when my method returns

## 3. Interview script: understand the problem (≈3 min)

**Me:** I create a new node for each node of the list, and the links between the new nodes must have the same shape as the links between the old ones. May the copy share nodes with the original?

**Interviewer:** No. All n nodes must be new.

**Me:** Do I get the index of the random target?

**Interviewer:** No. The indices are only used to write the examples. You get the head, and the links are references.

**Me:** Can `random` be `null`? Can it lead backwards, or to the node itself?

**Interviewer:** All of that.

**Me:** Can values repeat?

**Interviewer:** Yes.

**Me:** Then a value doesn't identify a node. I'll work with the nodes themselves. Can the list be empty?

**Interviewer:** Yes. Return `null` then.

**Me:** I'll use a small example that has every kind of random link: 7 leads forward to 11, 13 leads back to 7, 11 leads to itself, and 10 has none.

```mermaid title="The working example: solid links are next, dotted links are random"
flowchart LR
    A["7"] --> B["13"]
    B --> C["11"]
    C --> D["10"]
    D --> N(["null"])
    A -.-> C
    B -.-> A
    C -.-> C
```

**Me:** Suppose I copy it from left to right. I create the new 7 and want to set its random link. It must lead to the new 11, and that node doesn't exist yet. For the 13 it's different: its target, the new 7, exists, but how do I find it? The original 7 knows nothing about its copy.

**Interviewer:** That is the problem in two sentences.

**Me:** So I need a way from an original node to its copy, and I should create all copies before I set the random links. May I change the original list while I work, if I restore it?

**Interviewer:** If it's restored when you return, that's fine. Tell me if you do it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ n ≤ 1000 | `head` can be `null`. Even a quadratic method needs only about 10^6 steps. |
| −10^4 ≤ `Node.val` ≤ 10^4, repeats allowed | The value cannot be the key of a lookup table. |
| `random` is `null` or a node of the list | No link leaves the list. So the walk along `next` reaches every node that I have to copy. |
| The copy has n new nodes, with links only among them | Setting `copy.random = original.random` is wrong, although the printed values would look right. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Random links can go forwards, backwards and to the node itself | I cannot rely on the target's copy being there already. |
| The original may be changed for a while, if it is restored | This allows Approach 3. |
| An empty list gives `null` | No special case is needed if the code handles it by itself. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The `next` links have no cycle | The statement calls it a list of length n, so it ends with `null`. |
| `Node` does not define its own `equals` or `hashCode` | Then a `HashMap` compares nodes by identity, which is what I want. In the given class this is so. |

### Edge cases I will keep in mind

- The empty list.
- One node without a random link, and one node that links to itself.
- Equal values, as in Example 3.
- No random links at all: a normal list.
- All random links lead to the same node.
- Random links that form a loop, such as 1 → 3 → 2 → 1.

## 4. Think out loud: from first idea to best solution

> "Values and next links are easy. For a random link I need the partner of a node: the copy that belongs to it. The partner is at the same position in the copy, so I can count my way there, in quadratic time. Or I store original and copy in a hash map, and look it up. Or I put each copy directly behind its original. Then the partner is one step away, and I need no map at all."

### Approach 1: Find the partner by position (quadratic)

#### What I say out loud

> "First I copy the list as if there were no random links. Now original and copy have the same length. For each random link, I walk both lists in step from their heads. When the original walk stands on the target, the copy walk stands on the target's copy. It's quadratic, but it's correct and needs no extra memory."

#### Intuition

The copy of the node at position i is the node at position i in the copy. A position can be found by walking. Two walkers that start together and move together are always at the same position, so I don't even need to count.

#### Algorithm

1. Copy the values and the `next` links into a new list.
2. Walk over both lists together. For each original node with a random target:
   - walk again from both heads in step, until the original walk stands on the target;
   - the copy walk now stands on the wanted node: set the random link of the current copy to it.
3. Return the head of the copy.

#### Why it is correct

- **The right partner:** both inner walks make the same number of steps from their heads, so they are at the same position. The copies were made in list order, so equal positions are partners.
- **The inner walk ends:** the target is a node of the list, and the walk passes every node.
- **Only new nodes:** every link of the copy is set to a node that was created in pass 1.
- **No random link is missed:** each original is visited once, and a `null` target leaves the copy's link at `null`, its start value.

#### Dry run

The working example: 7 → 13 → 11 → 10, with random links 7 → 11, 13 → 7, 11 → 11, 10 → `null`. A copy is written with a prime: 7′ is the copy of 7.

After pass 1:

```text
original       7  -> 13  -> 11  -> 10  -> null
copy           7' -> 13' -> 11' -> 10' -> null      all random links null
```

Pass 2:

| cur | Random target | Inner walk (original, copy) | Link written |
|---|---|---|---|
| 7 | 11 | (7, 7′), (13, 13′), (11, 11′) | 7′ random → 11′ |
| 13 | 7 | (7, 7′) | 13′ random → 7′ |
| 11 | 11 | (7, 7′), (13, 13′), (11, 11′) | 11′ random → 11′ |
| 10 | none | no walk | stays `null` |

The walk to 11 was made twice, step for step.

#### Java code

```java title="Approach 1: find the partner by position (quadratic)"
class Solution {
    public Node copyRandomList(Node head) {
        // Pass 1: copy the values and the next links.
        Node dummy = new Node(0);
        Node tail = dummy;
        for (Node cur = head; cur != null; cur = cur.next) {
            tail.next = new Node(cur.val);
            tail = tail.next;
        }

        // Pass 2: for each random link, find the node at the same position in the copy.
        Node copy = dummy.next;
        for (Node cur = head; cur != null; cur = cur.next) {
            if (cur.random != null) {
                copy.random = samePosition(head, cur.random, dummy.next);
            }
            copy = copy.next;
        }
        return dummy.next;
    }

    /** Walks both lists in step until the original walk stands on target. */
    private static Node samePosition(Node head, Node target, Node copyHead) {
        Node original = head;
        Node copy = copyHead;
        while (original != target) {
            original = original.next;
            copy = copy.next;
        }
        return copy;
    }
}
```

#### Time complexity

**O(n²)** in the worst case, where n is the number of nodes. Pass 1 is O(n). In pass 2, each of the n nodes can need a walk of up to n − 1 steps. If all random links lead to the last node, that is n(n − 1) = 999,000 steps for n = 1000. By the rough guide of 10^8 simple steps per second, that is about 10 ms, so it would pass here. It would not for 10^5 nodes.

#### Space complexity

**O(1)** beyond the output: a few references. The n new nodes are the result, so I don't count them as extra.

#### The bridge to the next approach

> "The outer walk is needed. The inner walk answers one question: what is the copy of this node? I knew the answer in pass 1, when I created the copy, and then I forgot it. If I write it down as a pair, original and copy, each question becomes one lookup. The key must be the node object, since values can repeat. That's a hash map."

### Approach 2: Hash map from original to copy (recommended)

#### What I say out loud

> "Two passes. In the first, I create a copy of each node and put it into a map, with the original as the key. In the second, I set both links of each copy: look up the original's next, and look up the original's random. Since all copies exist after the first pass, it doesn't matter whether random leads forwards or backwards. O(n) expected time, O(n) memory."

#### Intuition

The map is the missing way from an original node to its copy.

```mermaid title="The map leads from each original to its copy (dotted: random)"
flowchart LR
    A["7"] -->|map| A2["7 copy"]
    B["13"] -->|map| B2["13 copy"]
    C["11"] -->|map| C2["11 copy"]
    D["10"] -->|map| D2["10 copy"]
    A -.-> C
    A2 -.-> C2
```

Follow the random link of 7 in the diagram. In the original it leads to 11. The map leads from 11 to its copy. So the copy of 7 must link there. Every link of the copy is built in this way: **one step in the original, then one step through the map.**

The two passes solve the other problem, that a target may not exist yet. Pass 1 creates all nodes without links. Pass 2 only connects nodes that are all there.

#### Algorithm

1. For each original node, put `original → new Node(value)` into the map.
2. For each original node, take its copy and set:
   - `copy.next = map.get(original.next)`;
   - `copy.random = map.get(original.random)`.
3. Return `map.get(head)`.

`HashMap.get(null)` returns `null` when `null` was never stored as a key. So the last node's `next`, an empty `random` and an empty list need no special case.

#### Why it is correct

**After pass 1:** the map holds one entry for each original node, and its value is a new node with the same value. The keys are compared by identity, because `Node` does not define `equals`. So three nodes with the value 3 are three keys.

**Pass 2, for any original X with X.random = Y:**

- If Y is a node, it is in the list, so it is in the map. The copy of X gets a link to the copy of Y.
- If Y is `null`, the lookup gives `null`.

The same holds for `next`. So the copy has the same shape as the original. All links of the copy come out of the map, and the map's values are only new nodes. So no link leads back to the original, and the original is never written.

**The 20-second version to say to the interviewer:**

> "The map takes me from any original node to its copy. The first pass creates all copies, so in the second pass every target exists. For each node, copy.next is the copy of next, and copy.random is the copy of random. All links come from the map's values, so nothing leads into the old list. I key by node, not by value, because values can repeat."

#### Dry run

The working example. After pass 1, the map is {7 → 7′, 13 → 13′, 11 → 11′, 10 → 10′}, and no copy has a link yet.

| cur | cur.next | copy.next | cur.random | copy.random |
|---|---|---|---|---|
| 7 | 13 | 13′ | 11 | 11′ |
| 13 | 11 | 11′ | 7 | 7′ |
| 11 | 10 | 10′ | 11 | 11′ |
| 10 | `null` | `null` | `null` | `null` |

```text
after cur = 7     7' -> 13'      11'      10'         random: 7' to 11'
after cur = 13    7' -> 13' -> 11'      10'           random: 13' to 7'
after cur = 11    7' -> 13' -> 11' -> 10' -> null     random: 11' to 11'
after cur = 10    no change: both links are null
```

Notice the first line: 7′ already has a random link to 11′, although 11′ is not connected to anything yet. That is possible because it exists.

#### Java code

```java title="Approach 2: hash map from original to copy (recommended)"
import java.util.HashMap;
import java.util.Map;

class Solution {
    public Node copyRandomList(Node head) {
        Map<Node, Node> copyOf = new HashMap<>();    // original node -> its copy
        for (Node cur = head; cur != null; cur = cur.next) {
            copyOf.put(cur, new Node(cur.val));
        }
        for (Node cur = head; cur != null; cur = cur.next) {
            Node copy = copyOf.get(cur);
            copy.next = copyOf.get(cur.next);        // get(null) is null: fine for the tail
            copy.random = copyOf.get(cur.random);    // and for an empty random
        }
        return copyOf.get(head);                     // null for an empty list
    }
}
```

#### Time complexity

**O(n) expected, assuming hash codes spread well.** Pass 1 makes n insertions. Pass 2 makes three lookups per node. For n = 1000 that is about 4,000 map operations. If many keys fell into one bucket, a single operation could take up to O(n) in a plain bucket list, and the total O(n²).

#### Space complexity

**O(n)** for the map: one entry with two references per node. The new nodes are the output.

#### The bridge to the next approach

> "The time is optimal. The map costs O(n) memory, and all it stores is one reference per node: where is your copy? Could the original node hold that reference itself? It has no spare field. But it has `next`. If I let `next` lead to the copy, the way from original to copy is one step. I must not lose the old `next`, though. The copy has a `next` field that is still unused, so the copy can keep it. That means: each copy sits directly behind its original."

### Approach 3: Interleaved copies (O(1) extra space)

This version changes the original list while it runs, and restores it before it returns.

#### What I say out loud

> "Three passes. First, I insert each copy right behind its original. Then the copy of any node x is x.next, so in the second pass I set copy.random to random.next. In the third pass, I take the two lists apart and give the originals their old links back. Linear time, and no map."

#### Intuition

After the first pass, the original and its copy are neighbours. "The copy of Y" is now `Y.next`. That replaces the map lookup.

```text
before        7 -> 13 -> 11 -> 10 -> null

pass 1        7 -> 7' -> 13 -> 13' -> 11 -> 11' -> 10 -> 10' -> null

pass 2        random of 7 is 11, and 11.next is 11'
              so the random of 7' becomes 11'

pass 3        7  -> 13  -> 11  -> 10  -> null
              7' -> 13' -> 11' -> 10' -> null
```

Notice that in the middle there is only one list with 2n nodes. The originals are at the even positions and the copies at the odd ones.

#### Algorithm

1. **Insert.** For each original `cur`: create the copy, let it link to `cur.next`, and let `cur.next` be the copy. Move on by two links.
2. **Random links.** For each original `cur` with a random target: `cur.next.random = cur.random.next`. Move on by two links.
3. **Separate.** For each original `cur`: the copy is `cur.next`. Give `cur` its old link back, `cur.next = copy.next`, and append the copy to the new list.
4. Return the head of the new list.

#### Why it is correct

- **Pass 1:** the copy takes over the old link of its original before the original gets a new one. So no part of the list is lost. The walk goes on at the next original.
- **Pass 2, invariant:** for every original x, `x.next` is its copy. Pass 2 changes only random links of copies, so this stays true during the whole pass. That makes `cur.random.next` right for targets in front, behind, and for the node itself.
- **Pass 3:** `copy.next` is the next original (or `null`), so `cur.next` gets its first value back. Each copy is appended behind the one before it. The last copy has `next = null` since pass 1, because the last original had it.

The passes must stay separate. Pass 2 needs the neighbours for **all** nodes. If pass 3 has already separated an earlier node, a random link back to that node finds the wrong neighbour.

#### Dry run

The working example.

Pass 1, inserting the copies:

```text
start         7 -> 13 -> 11 -> 10 -> null
cur = 7       7 -> 7' -> 13 -> 11 -> 10 -> null
cur = 13      7 -> 7' -> 13 -> 13' -> 11 -> 10 -> null
cur = 11      7 -> 7' -> 13 -> 13' -> 11 -> 11' -> 10 -> null
cur = 10      7 -> 7' -> 13 -> 13' -> 11 -> 11' -> 10 -> 10' -> null
```

Pass 2, the random links. The `next` links do not change.

| cur | cur.random | cur.random.next | Written |
|---|---|---|---|
| 7 | 11 | 11′ | 7′ random → 11′ |
| 13 | 7 | 7′ | 13′ random → 7′ |
| 11 | 11 | 11′ | 11′ random → 11′ |
| 10 | `null` | not read | 10′ random stays `null` |

Pass 3, separating. The first line of each picture starts at the original head, the second at the new head. Where the second line stops, it runs into the first.

```text
cur = 7       7 -> 13 -> 13' -> 11 -> 11' -> 10 -> 10' -> null
              7' -> 13                        tail = 7'

cur = 13      7 -> 13 -> 11 -> 11' -> 10 -> 10' -> null
              7' -> 13' -> 11                 tail = 13'

cur = 11      7 -> 13 -> 11 -> 10 -> 10' -> null
              7' -> 13' -> 11' -> 10          tail = 11'

cur = 10      7 -> 13 -> 11 -> 10 -> null
              7' -> 13' -> 11' -> 10' -> null
```

Notice the second line of each picture. The last copy still links to an original for a moment: 7′ leads to 13. The next round corrects that link, when 13′ is appended. The last copy already ends with `null`.

#### Java code

```java title="Approach 3: interleaved copies (O(1) extra space)"
class Solution {
    public Node copyRandomList(Node head) {
        // Pass 1: put each copy directly behind its original.
        for (Node cur = head; cur != null; cur = cur.next.next) {
            Node copy = new Node(cur.val);
            copy.next = cur.next;
            cur.next = copy;
        }

        // Pass 2: the copy of any node x is x.next.
        for (Node cur = head; cur != null; cur = cur.next.next) {
            if (cur.random != null) {
                cur.next.random = cur.random.next;
            }
        }

        // Pass 3: separate the two lists and restore the original.
        Node dummy = new Node(0);
        Node tail = dummy;
        for (Node cur = head; cur != null; cur = cur.next) {
            Node copy = cur.next;
            cur.next = copy.next;                    // back to the original's own next node
            tail.next = copy;
            tail = copy;
        }
        return dummy.next;
    }
}
```

#### Time complexity

**O(n)** in the worst case: three passes over the list with constant work per node. No hashing is involved, so there is no difference between expected and worst case.

#### Space complexity

**O(1)** beyond the output: a few references and one helper node (`dummy`), which is not part of the result.

## 5. Comparison table

n is the number of nodes. The n nodes of the copy are the output and are not counted.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Partner by position | O(n²) if the targets are spread over the list | O(n²) | O(1) |
| 2. Hash map | O(n) | O(n²) if all hash codes collide in plain bucket lists | O(n) |
| 3. Interleaved copies | O(n) | O(n) | O(1), but changes the original during the call |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Partner by position | No memory, no trick, original untouched | Quadratic | As the baseline; fine for n = 1000 |
| 2. Hash map | Short; original untouched; the idea works for any graph | O(n) memory | The answer to give first |
| 3. Interleaved copies | Linear with O(1) extra memory | Writes to the original while it runs; three passes to get right | When the interviewer asks for constant extra space |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. It is linear, short, and never touches the input. With n up to 1000, the map is small. The statement does not ask for constant space.

**Then offer Approach 3.** Say in two sentences how the copies can sit behind their originals, and name the price: the original is changed for a while. Write it if the interviewer wants it. Many do ask, so be ready to code it.

**Is it optimal?** In time, yes: the output has n new nodes, so every method needs at least n steps. In space, Approach 3 is better by the map. You pay with writes to shared data.

**When Approach 3 is a bad idea:** when other threads read the list at the same time, or when the nodes are read-only. During the call, a reader would see 2n nodes.

**Where to stop:** after Approach 3. Nothing is left to gain, in time or in extra space.

## 7. Interview script: code it and test it

### What I say while coding

> "The map's key is the node. If I used the value, equal values would share one entry."

> "The first pass only creates nodes. I don't set any links yet, because a random target may still be missing."

> "In the second pass, `get(null)` returns `null` with a `HashMap`. So I don't need an `if` for the last node or for an empty random link."

> "I return `copyOf.get(head)`. For an empty list, that's `null` as well."

### Testing out loud

**Normal case:** the working example, traced in section 4. The result is `[[7, 2], [13, 0], [11, 2], [10, null]]`, and the original is unchanged.

**Example 1:** the second pass sets 7′ → `null`, 13′ → 7′, 11′ → 1′, 10′ → 11′, 1′ → 7′. That is `[[7, null], [13, 0], [11, 4], [10, 2], [1, 0]]`.

**Empty list:** both loops do nothing. `get(null)` is `null`. In Approach 3, the `dummy` node has no next node, so the result is `null` too.

**One node, no random:** the map is {5 → 5′}. Both lookups are `get(null)`. The result is `[[5, null]]`.

**One node, random to itself:** `get(5)` for the random link gives 5′. So 5′ links to 5′, not to 5. In Approach 3: after pass 1 the list is `5 -> 5'`. The random target of 5 is 5, and `5.next` is 5′. The result is `[[5, 0]]`.

**Equal values (Example 3):** three nodes with the value 3 are three different keys. I call them a, b, c. The random link of b leads to a, so b′ links to a′. The result is `[[3, null], [3, 0], [3, null]]`.

**No random links:** `[[1, null], [2, null], [3, null]]`. All random lookups give `null`. It is a normal list copy.

**All to one node:** four nodes that all link to index 2. Four lookups give the same copy, and that is right: the four copies share one target. The result is `[[1, 2], [2, 2], [3, 2], [4, 2]]`.

**A loop of random links:** `[[1, 2], [2, 0], [3, 1]]`. The random links go 1 → 3 → 2 → 1. The code never follows random links in a chain. It looks each one up once, so the loop is no danger.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | New nodes only, random kinds, equal values, empty list; draw an example |
| Baseline | 3 min | The partner is at the same position: quadratic |
| Map solution | 5 min | Why two passes, why the node is the key |
| Code | 5 min | About ten lines |
| Test | 5 min | A forward, a backward, a self and an empty link |
| Constant space | 13 min | Interleaving: drawing, code, why the passes stay separate |
| Challenges and follow-ups | 10 min | Shared references, graphs, other threads |

**If you get stuck:** ask yourself what you would do if every node had its index as a field. Then the random target would be `copies[index]`. You don't have the index, but a map gives you the same thing. This step usually leads to Approach 2.

**If the interleaving gets confusing:** draw two nodes and their copies, and number the links in the order in which you write them. If time is short, say that you have a complete solution with the map, and explain the three passes in words.

## 9. Interviewer challenges

### About correctness

#### Could you do it in one pass over the list?

**What they are testing:** whether you know why there were two passes.

**How to reason:** the first pass guarantees that every target exists. To drop it, targets must be created on demand.

**What I say:** "Yes. I use a helper that returns the copy of a node, and creates it if it isn't in the map yet. Then I can set both links in the first pass. If random leads forward, the target's copy is created early, and the loop finds it in the map later. It's the same O(n) time and memory. I prefer two passes, since each one does a single thing."

**Nuance:** what doesn't work is one pass that only looks up and never creates. Then forward links are lost: in my example, 7′ gets `null` instead of 11′.

#### How do you know that nothing in the copy leads to the original?

**What they are testing:** the meaning of a deep copy.

**How to reason:** list every place where a link of a new node is written, and ask where the value comes from.

**What I say:** "There are two such places, `copy.next` and `copy.random`. Both get a value from the map, and I only ever put new nodes in as values. So a link of the copy is a new node or `null`. To test it, I'd collect all original nodes in an identity set, walk over the copy, and check that no node and no random target is in the set."

**Nuance:** comparing the printed values is not enough. With the bug `copy.random = cur.random`, the values at the end of the links are all right, but the links lead into the old list.

### About the constant-space version

#### Why can't you set the random links and separate the lists in one loop?

**What they are testing:** whether you see which property each pass needs.

**How to reason:** look at a random link that leads backwards.

**What I say:** "To find the copy of a target, I use `target.next`. That's only right while the two lists are mixed. If I separate node by node, the nodes behind me have their old links back. In my example, 13 has a random link back to 7. By then, `7.next` is 13 again, not 7′. So 13′ would link to the original 13."

**Nuance:** the bug hides when all random links lead forwards or to the node itself. A test needs at least one link that leads backwards.

#### Is it acceptable to change the input?

**What they are testing:** judgement about side effects.

**How to reason:** think about what others can see during the call and after it.

**What I say:** "After the call, the original is as it was, and I'd test that. During the call, it isn't. So with other threads reading the list, or if something fails between the passes, the damage is visible. Here I asked, and you said it's fine if I restore it. In production I'd use the map, unless memory is really the limit."

**Nuance:** creating nodes can fail with an `OutOfMemoryError` in pass 1. Then the list stays half mixed. The map version leaves the original alone in every case.

## 10. Follow-up questions the interviewer might ask

**"Copy a graph instead of a list."**
The map stays, the walk changes. There is no `next` chain that reaches every node, so walk over the graph with a queue or a recursion, and create the copy of a node when you first meet it. O(V + E) expected time for V nodes and E edges, O(V) memory. This is [[nc-clone-graph|Clone Graph]].

**"Each node has k extra links instead of one."**
Pass 1 is the same. Pass 2 looks up k + 1 links per node. O(n·k) expected time, O(n) memory. The interleaved version also works: pass 2 handles k links.

**"What if `random` could lead to a node outside the list?"**
Then `next` does not reach every node, and `map.get` would return `null` for such a target. You would have to copy it on demand, and everything that it links to. That is the graph version again.

**"Write the list to a file and read it back."**
Give each node its position with a map from node to index. Write the pairs `[value, index of random]`, as in the examples. To read, create all nodes in an array first, and then set the links by index. O(n) expected time and O(n) memory.

**"The node class defines `equals` by value. What changes?"**
Then a `HashMap` would treat nodes with equal values as one key. Use `IdentityHashMap`, which compares keys with `==`. The interleaved version needs no change, because it never compares nodes.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the value as the key.** With a `Map<Integer, Node>`, Example 3 gives `[[3, null]]`: one node instead of three (verified). All tests with different values still pass.
- **Copying the reference instead of the relation.** `copy.random = cur.random` compiles and prints the right values, but it links the new list to the old one. In the working example, 7′, 13′ and 11′ all lead to original nodes (verified).
- **Setting random links before all copies exist.** With only lookups in the first pass, the forward link of 7′ is lost: the result is `[[7, null], [13, 0], [11, 2], [10, null]]` (verified).

### Implementation mistakes

> [!MISTAKE] Setting random links while separating
> If passes 2 and 3 of Approach 3 are one loop, 13′ gets the original 13 as its random target, instead of 7′ (verified). The links of 7′ and 11′ are right, since they lead forwards and to the node itself.

- **No check for an empty `random` in Approach 3.** `cur.random.next` throws a `NullPointerException` at node 10 (verified).
- **`cur.random` instead of `cur.random.next`.** All random links of the copy lead to originals (verified).
- **Moving one link instead of two in pass 2.** Then the loop also treats the copies as originals and overwrites random links. The copy becomes `[[7, 2], [13, 3], [11, null], [10, null]]`, and the original gets the same wrong links (verified).
- **Not restoring the original in pass 3.** The returned copy is right, but a walk from the old head now runs into the copies (verified). LeetCode's statement asks for a separate list, and a caller will notice.

## 12. Pattern recognition

**The pattern:** copying a linked structure with a table from old nodes to new ones. Create the nodes first, then translate every link through the table.

**Signals in the problem statement:**

- "Deep copy", "brand-new nodes", "no links to the original".
- Links that can lead anywhere, also backwards or in circles.
- Values that do not identify a node.

**Related problems in this list:**

- [[nc-clone-graph|Clone Graph]]: the same map, on a graph, with a search instead of a walk along `next`.
- [[nc-lru-cache|LRU Cache]]: a hash map that leads into a linked list.
- [[nc-reverse-linked-list|Reverse Linked List]]: practice in changing `next` without losing the rest.
- [[nc-reorder-list|Reorder List]]: weaving two lists together, the opposite of pass 3.

**Takeaway:** when links can lead anywhere, separate creating from connecting. And ask how to get from an old node to its new partner: by a map, or by placing the partner next to it.

## 13. 60-second revision card

**Key insight:** the copy of a link is the link between the copies. All you need is a way from an original node to its copy.

**Invariant:** after pass 1, every original node has exactly one copy in the map. In the interleaved version: during pass 2, `x.next` is the copy of x for every original x.

**Complexity:** hash map: O(n) expected time, O(n) extra memory. Interleaved: O(n) time, O(1) extra memory.

**Code skeleton:**

```java title="Copy List With Random Pointer, with a map" fragment="public Node copyRandomList(Node head)"
Map<Node, Node> copyOf = new HashMap<>();
for (Node cur = head; cur != null; cur = cur.next) {
    copyOf.put(cur, new Node(cur.val));
}
for (Node cur = head; cur != null; cur = cur.next) {
    copyOf.get(cur).next = copyOf.get(cur.next);
    copyOf.get(cur).random = copyOf.get(cur.random);
}
return copyOf.get(head);
```

**Main traps:**

- The key is the node, not its value.
- Create all copies before you connect them.
- Interleaved: check for an empty random link, keep the three passes separate, restore the original.

**What to say in one breath:** "First pass: one new node per original, stored in a map under the original. Second pass: the copy's next is the copy of next, and its random is the copy of random. O(n) expected time and O(n) memory. For O(1) extra memory, I put each copy right behind its original, so the copy of x is x.next, set the random links, and then take the two lists apart again."
