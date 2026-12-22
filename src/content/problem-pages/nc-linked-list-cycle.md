---
problemId: nc-linked-list-cycle
title: Linked List Cycle
source: neetcode
sourceUrl: https://leetcode.com/problems/linked-list-cycle/
difficulty: easy
patterns: [linked-list, fast-slow-pointers, hashing]
relatedLessons: [a4-cycle-detection, a4-fast-slow-pointers, a4-singly-linked-lists, a1-hashset, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get `head`, the first node of a singly linked list. Every node has a value and one link, `next`. Normally the last node links to `null`. In this problem the last node may instead link back to some node of the list, and then a walk along the links goes round forever.

Return `true` if the list contains such a cycle, and `false` if the walk from `head` reaches `null`.

The examples describe a list by its values and a number `pos`: the index of the node that the last node links to, or −1 if it links to `null`. Your method does **not** receive `pos`. It only receives `head`.

**Example 1**

- Input: `head = [3, 2, 0, -4]`, `pos = 1`
- Output: `true`
- Why: the last node (−4) links back to the node at index 1 (the 2). The walk is 3, 2, 0, −4, 2, 0, −4, 2, …

**Example 2**

- Input: `head = [1, 2]`, `pos = 0`
- Output: `true`
- Why: the 2 links back to the 1.

**Example 3**

- Input: `head = [1]`, `pos = -1`
- Output: `false`
- Why: the only node links to `null`.

**What the problem statement guarantees**

- The list has between 0 and 10^4 nodes, so `head` can be `null`.
- −10^5 ≤ `Node.val` ≤ 10^5. Values may repeat.
- `pos` is −1 or a valid index of the list.

The statement also asks a follow-up question: can you do it with O(1) memory?

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The code is short. The real exercise is to explain why it must stop, and why its answer is right. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Write the plain loop that walks to `null`, and say what it does on Example 1.
3. Find any correct method first, even one that uses extra memory.
4. Then look for a method that needs only a fixed number of variables.
5. Trace it on Example 1 and on a list of two nodes without a cycle.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> In a list with a cycle, you arrive at some node for the second time. What would you have to remember to notice that? Would the node's value be enough?

> [!HINT] Hint 2: the kind of tool you need
> A set of the nodes you have visited works, but it grows with the list. To get rid of it, imagine two people walking along the same links at different speeds. What happens if the road ends? What happens if it goes in a circle?

> [!HINT] Hint 3: almost the whole plan
> Start two pointers at the head. In each round, one moves one link and the other moves two. If the quicker one reaches the end, there is no cycle. If both stand on the same node after a round, there is one. Before each round, check that the quicker one really can take two steps.

**Check yourself before revealing the walkthrough**

- [ ] My method returns an answer for an empty list and for one node
- [ ] It returns `false` for `[1, 1, 1, 1]` without a cycle
- [ ] It works when the last node links to itself
- [ ] I can explain why the two pointers cannot miss each other
- [ ] I can say how many rounds my loop needs at most

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get the head of a singly linked list. I return whether following `next` ever brings me back to a node I have already visited. A yes or no, not the node itself?

**Interviewer:** Yes or no.

**Me:** The examples mention `pos`. Do I get that number?

**Interviewer:** No. It only describes how the test list is built.

**Me:** Then I have to find out from the links alone. Can the head be `null`?

**Interviewer:** Yes. The list can be empty.

**Me:** An empty list has no cycle, so I return `false`. Can two nodes hold the same value?

**Interviewer:** They can.

**Me:** That matters. "I have seen this 1 before" doesn't mean "I have been at this node before". I'll compare the node objects, not their values. Each node has one `next`, so once the walk enters a cycle, it can never leave it. Is that right?

**Interviewer:** That's right.

**Me:** So the walk has only two shapes. It ends at `null`, or it has a straight part and then a circle. Let me draw Example 1.

```text
index     0    1    2     3
          3 -> 2 -> 0 -> -4 --+
               ^              |
               +--------------+
```

**Me:** The walk is 3, 2, 0, −4, and then 2 again. My plain loop "walk until `null`" would never stop here. So the whole question is how to notice that I'm going round.

**Interviewer:** Good. And think about the memory you use.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 to 10^4 nodes | `head` may be `null`. Comparing every node with all earlier ones is about 5 × 10^7 steps, which would still run. |
| −10^5 ≤ `Node.val` ≤ 10^5 | Values cannot identify a node. They do leave room in an `int` for a mark, which Approach 4 uses. |
| `pos` is −1 or a valid index | The only irregular link is the last node's. Either it is `null`, or it goes back into the list. |
| Follow-up: O(1) memory | A set of visited nodes is correct, but it is not the final answer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `pos` is not passed to the method | I must detect the cycle from the links. |
| Values can repeat | I compare references with `==`, never `val`. |
| Only yes or no is needed | I can stop as soon as I am sure. I don't need to find where the cycle starts. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The list should look the same after the call | The statement does not forbid writing to nodes. But a method called `hasCycle` sounds like a question, so a caller will not expect changes. |
| Nobody changes the list while I walk | Otherwise no answer would stay true. |

### Edge cases I will keep in mind

- An empty list: `head` is `null`.
- One node that links to `null`, and one node that links to itself.
- Two nodes without a cycle: the smallest list where a two-link step falls off the end.
- Equal values without a cycle, such as `[1, 1, 1, 1]`.
- The last node links to itself, after a straight part.
- The whole list is the cycle: the last node links to the head.

## 4. Think out loud: from first idea to best solution

> "A plain walk ends or runs forever. First idea: the list has at most 10^4 nodes, so a longer walk proves a cycle. That leans on the limit. Without the limit, I need to recognise a node: compare with all earlier nodes, or keep them in a hash set. The set costs memory. I could store the mark in the node itself, but then I write to the caller's list. Two pointers at different speeds need neither."

### Approach 1: Walk with a step limit (relies on the size limit)

#### What I say out loud

> "The statement promises at most 10^4 nodes. If I follow the links and I'm still on a node after 10^4 moves, I have stood on more nodes than the list has. So one of them came twice. That's correct here, but it proves nothing once the promise is gone."

#### Intuition

A list of n nodes without a cycle reaches `null` after exactly n moves. So the size limit is also a limit on how long an honest walk can take. A walk that goes on longer must be repeating itself.

#### Algorithm

1. Start at `head` with 0 moves made.
2. If the current node is `null`, return `false`.
3. Otherwise move to `next`. Repeat the check for 0, 1, …, 10^4 moves.
4. If the node was never `null`, return `true`.

#### Why it is correct

- **`false` is right:** the walk reached `null`, so it ended.
- **`true` is right:** after 0, 1, …, 10^4 moves the walk stood on a node each time. That makes 10^4 + 1 visits, but there are at most 10^4 nodes. So some node was visited twice (this counting argument is the pigeonhole principle), and visiting a node twice is a cycle.

#### Dry run

Example 1: `3 -> 2 -> 0 -> -4`, and −4 links back to 2.

| moves | node | What happens |
|---|---|---|
| 0 | 3 | not `null`, move on |
| 1 | 2 | not `null`, move on |
| 2 | 0 | not `null`, move on |
| 3 | −4 | not `null`, move on |
| 4 | 2 | the second visit, but nothing notices it |
| … | … | round and round: 2, 0, −4, 2, 0, −4 |
| 9,999 | −4 | not `null`, move on |
| 10,000 | 2 | not `null`, and the loop ends: return `true` |

The cycle was closed after 4 moves. The method needed 10,000 to be sure.

#### Java code

```java title="Approach 1: walk with a step limit (relies on the size limit)"
class Solution {
    static final int MAX_NODES = 10_000;         // the statement's limit on the list's length

    public boolean hasCycle(ListNode head) {
        ListNode node = head;
        for (int moves = 0; moves <= MAX_NODES; moves++) {
            if (node == null) {
                return false;                    // the walk ended: no cycle
            }
            node = node.next;
        }
        return true;                             // more nodes visited than the list can have
    }
}
```

#### Time complexity

**O(M)**, where M is the limit on the number of nodes, here 10^4. A list without a cycle of n nodes takes n + 1 checks. With a cycle, the loop always runs M + 1 times, even for two nodes. At 10^4 steps that is far below a millisecond by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(1)**: one reference and one counter.

#### The bridge to the next approach

> "This passes, and it even uses O(1) memory. But the number 10,000 comes from the test data, not from the list. If someone builds a longer list, a list without a cycle would get the answer `true`. I want proof from the list itself. The proof is standing on a node for the second time. So at each node I should ask: is this one of the nodes I came through? The nodes I came through can be reached again from the head."

### Approach 2: Compare with every earlier node (slow)

#### What I say out loud

> "At each node, I walk again from the head over all earlier nodes and compare references. If one of them is this same object, I'm in a cycle. It uses no memory and no size limit, but it's quadratic."

#### Intuition

Give the visits numbers: 0, 1, 2, … Before the first repeat, every visit is at a new node. At the first repeat, the current node is one of the earlier ones. A second walk from the head passes exactly those earlier nodes, in the same order.

#### Algorithm

1. `visited = 0`: how many nodes were visited before the current one.
2. For each `node` on the walk from `head`:
   - walk `earlier` from `head` over `visited` nodes; if one of them is `node`, return `true`;
   - add 1 to `visited`.
3. If the walk reaches `null`, return `false`.

#### Why it is correct

- **`true` is right:** the same object appeared at two different points of the walk.
- **It cannot miss a cycle:** in a list with a cycle, the walk never ends, and there are only n nodes. So visit number n at the latest is a repeat, and the inner walk compares with all earlier visits.
- **It ends:** either at `null` or at the first repeat.

#### Dry run

Example 1.

| visited | node | Compared with | Result |
|---|---|---|---|
| 0 | 3 | nothing | new |
| 1 | 2 | 3 | new |
| 2 | 0 | 3, 2 | new |
| 3 | −4 | 3, 2, 0 | new |
| 4 | 2 | 3, then 2: the same object | return `true` |

#### Java code

```java title="Approach 2: compare with every earlier node"
class Solution {
    public boolean hasCycle(ListNode head) {
        int visited = 0;                         // how many nodes come before `node` on the walk
        for (ListNode node = head; node != null; node = node.next) {
            ListNode earlier = head;
            for (int i = 0; i < visited; i++) {
                if (earlier == node) {           // same object, not same value
                    return true;
                }
                earlier = earlier.next;
            }
            visited++;
        }
        return false;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Visit k compares with at most k earlier nodes. Without a cycle that is 0 + 1 + … + (n − 1) = n(n − 1)/2 comparisons, which is 49,995,000 for n = 10^4. With a cycle there is one more visit. By the rough guide that takes less than a second, so it would run here, but it grows badly.

#### Space complexity

**O(1)**: two references and two counters.

#### The bridge to the next approach

> "For every node, I walk through the same earlier nodes again, only to answer one question: have I been here? That's a membership question. A hash set answers it in one step on average, if I add each node when I leave it. The set must hold the nodes themselves, because values can repeat."

### Approach 3: Hash set of visited nodes

#### What I say out loud

> "I walk the list and put every node into a `HashSet`. If a node is already in the set, I've come back to it, so there's a cycle. If I reach `null`, there isn't. O(n) expected time and O(n) memory. This is my safe answer, and I can write it in a minute."

#### Intuition

The set is the memory of the walk. `ListNode` does not define `equals` or `hashCode`, so a [[a1-hashset|HashSet]] uses the versions from `Object`: two entries are equal only if they are the same object. That is exactly the comparison needed here.

#### Algorithm

1. Create an empty set `seen`.
2. For each node on the walk: try to add it. `add` returns `false` if it was already in the set. In that case return `true`.
3. If the walk reaches `null`, return `false`.

#### Why it is correct

**Invariant:** before `node` is looked up, `seen` holds exactly the nodes visited earlier.

- **`true` is right:** the node was visited earlier, so the links lead from it back to itself.
- **It cannot miss a cycle:** the first repeated visit is found at once, and in a cycle a repeat must come.

#### Dry run

Example 1. The set is shown by the nodes' values, but it holds the nodes.

| node | `seen` before | `add` returns | Action |
|---|---|---|---|
| 3 | {} | `true` | move on |
| 2 | {3} | `true` | move on |
| 0 | {3, 2} | `true` | move on |
| −4 | {3, 2, 0} | `true` | move on |
| 2 | {3, 2, 0, −4} | `false` | return `true` |

#### Java code

```java title="Approach 3: hash set of visited nodes"
import java.util.HashSet;
import java.util.Set;

class Solution {
    public boolean hasCycle(ListNode head) {
        Set<ListNode> seen = new HashSet<>();    // the nodes themselves, not their values
        for (ListNode node = head; node != null; node = node.next) {
            if (!seen.add(node)) {               // add returns false if the node is already there
                return true;
            }
        }
        return false;
    }
}
```

#### Time complexity

**O(n) expected, assuming hash codes spread well.** Each of the n nodes is added once, plus one last lookup. If many nodes fell into the same bucket, single operations would get slower, up to O(n) each in a plain bucket list.

#### Space complexity

**O(n)**: one set entry per node. An entry of a `HashSet` is an object of its own, so in practice the set can take more memory than the list.

#### The bridge to the next approach

> "Time is fine now. What remains is the memory. The set stores one bit of information per node: visited or not. Could that bit live somewhere else? Each node already has a field with free room. Values are at most 10^5, and an `int` goes up to about 2 billion. So I could change the value into something no legal value can be."

### Approach 4: Mark visited nodes (writes to the list)

This rung uses O(1) memory. The price is that it changes the caller's nodes while it runs, and it leans on the value range.

#### What I say out loud

> "I add 300,000 to each value as I pass. A legal value is at most 100,000, and a marked one is at least 200,000. If I meet a marked value, I've been there. Afterwards I walk again and take the 300,000 off. I'd mention this idea and its price, but I wouldn't choose it."

#### Intuition

The mark is stored in the node, so looking it up is one read. A second walk can undo everything, because the marked nodes are exactly the nodes on the walk from the head.

#### Algorithm

1. Walk from `head`. While the node is not `null` and its value is ≤ 100,000, add 300,000 and move on.
2. If the walk stopped on a node, that node is marked, so there is a cycle. If it stopped at `null`, there is none.
3. Walk from `head` again. While the node's value is above 100,000, subtract 300,000 and move on.
4. Return the answer.

#### Why it is correct

- **A mark cannot be confused with a value.** Legal values lie in [−100,000, 100,000]. Marked ones lie in [200,000, 400,000]. The ranges do not overlap, and nothing overflows.
- **Step 1 ends** at `null` or at the first node visited twice, which is the first marked one it meets.
- **Step 3 restores every node.** It follows the same path as step 1. In a cycle it stops when it comes back to a node that is already restored.

#### Dry run

Example 1. `*` means marked (+300,000).

```text
start          3  ->  2  ->  0  -> -4  -> (back to 2)
at node 2      3* ->  2  ->  0  -> -4  -> (back to 2)
at node 0      3* ->  2* ->  0  -> -4  -> (back to 2)
at node -4     3* ->  2* ->  0* -> -4  -> (back to 2)
at node 2      3* ->  2* ->  0* -> -4* -> (back to 2)     2 is marked: stop
restored       3  ->  2  ->  0  -> -4  -> (back to 2)     return true
```

Notice that for a while all four values are wrong. If the program stopped there, or if another thread read the list, the damage would be visible.

| Step | node | `node.val` | Action |
|---|---|---|---|
| 1 | 3 | 3 | mark: 300,003 |
| 2 | 2 | 2 | mark: 300,002 |
| 3 | 0 | 0 | mark: 300,000 |
| 4 | −4 | −4 | mark: 299,996 |
| 5 | 2 | 300,002 | above 100,000: a cycle |
| 6 | 3, 2, 0, −4 | marked | subtract 300,000 from each, stop at the restored 2 |

#### Java code

```java title="Approach 4: mark visited nodes (writes to the list)"
class Solution {
    static final int MAX_VALUE = 100_000;        // the statement's limit on |val|
    static final int SHIFT = 300_000;            // moves every legal value above MAX_VALUE

    public boolean hasCycle(ListNode head) {
        ListNode node = head;
        while (node != null && node.val <= MAX_VALUE) {
            node.val += SHIFT;                   // the mark: "I have been here"
            node = node.next;
        }
        boolean cycle = node != null;            // stopped on a marked node, not at the end
        restore(head);
        return cycle;
    }

    private static void restore(ListNode head) {
        for (ListNode node = head; node != null && node.val > MAX_VALUE; node = node.next) {
            node.val -= SHIFT;
        }
    }
}
```

#### Time complexity

**O(n)** in the worst case: n nodes marked and n nodes restored. No hashing, so nothing depends on luck.

#### Space complexity

**O(1)**: no memory beyond two references. The marks use bits that the nodes already have.

#### The bridge to the next approach

> "O(n) time and O(1) memory, but I pay with writes to the caller's data, and with a trick that needs spare room in the values. If the values used the full `int` range, it would break. So I want to use neither memory nor marks. What is left? Only the walk itself. One walker can't tell a long road from a circle. But suppose there are two walkers, and one is quicker. On a straight road the quick one gets to the end first. On a circle there is no end, so the quick one comes round again and catches the slow one from behind."

### Approach 5: Fast and slow pointers (recommended)

#### What I say out loud

> "Two pointers start at the head. In each round, `slow` moves one link and `fast` moves two. If `fast` runs out of links, there's no cycle. If there is a cycle, both end up in it. Then `fast` gains one node on `slow` in every round, so the gap closes one by one, and they must meet. The method is called Floyd's cycle detection, or the tortoise and the hare."

#### Intuition

Think of the walk as a straight tail followed by a circle.

```mermaid title="Example 1: a tail of one node, then a cycle of three"
flowchart LR
    H(["head"]) --> A["3"]
    A --> B["2"]
    B --> C["0"]
    C --> D["-4"]
    D --> B
```

Notice that the node 2 has two incoming links: one from the tail and one that closes the cycle. After that point, there is no way out.

Once both pointers are in the circle, forget the nodes and look only at the **gap**: how many links `fast` would have to follow to reach the node where `slow` stands now. In one round, `slow` moves away by 1 and `fast` comes closer by 2. So the gap gets smaller by exactly 1. A whole number that drops by 1 each round has to pass through 0. It cannot go from 1 to −1. That is why `fast` never jumps over `slow`.

The lesson on [[a4-fast-slow-pointers|fast and slow pointers]] uses the same pair to find the middle of a list. The lesson on [[a4-cycle-detection|cycle detection]] continues to the question where the cycle starts.

#### Algorithm

1. `slow = head`, `fast = head`.
2. While `fast` and `fast.next` are both not `null`:
   - move `slow` one link and `fast` two links;
   - if they are the same node, return `true`.
3. Return `false`.

#### Why it is correct

**Invariant:** after k rounds, `slow` has followed k links from the head, and `fast` has followed 2k.

**No cycle.** Number the nodes 0 to n − 1. After k ≥ 1 rounds, `slow` is at index k and `fast` at index 2k, which is further on. So they are never on the same node, and `true` is never returned. `fast` reaches the last node or `null` after ⌊n/2⌋ rounds, and the method returns `false`.

**A cycle.** Let L be the number of nodes before the cycle and C the number of nodes in it, so L + C = n.

- `fast` never meets `null`, so the loop can only end by returning `true`.
- After L rounds, `slow` is in the cycle, and `fast` got there no later. From now on the gap is a number from 0 to C − 1. If it is not 0, it drops by 1 in each round, until it is 0 and the pointers meet.

**How long does it take?** After k rounds, `fast` is k links ahead in total. Inside the cycle, "the same node" means that k is a multiple of C. So they meet after k rounds, where k is the smallest positive multiple of C that is at least L. That is never more than L + C = n.

**The 20-second version to say to the interviewer:**

> "If there's no cycle, fast is always ahead and hits the end first. If there is one, both get into it. Then the distance from fast forward to slow shrinks by exactly one per round, because fast gains one node. A distance that shrinks by one can't skip zero, so they meet. That takes at most n rounds, and I use two references."

#### Dry run

Example 1. `S` is `slow`, `F` is `fast`.

```text
start      3 -> 2 -> 0 -> -4 -> (back to 2)
           SF

round 1    3 -> 2 -> 0 -> -4 -> (back to 2)
                S    F                          F to S: 0, -4, 2   gap 2

round 2    3 -> 2 -> 0 -> -4 -> (back to 2)
                F    S                          F to S: 2, 0       gap 1

round 3    3 -> 2 -> 0 -> -4 -> (back to 2)
                          SF                    the same node      gap 0
```

Look at the gap on the right: 2, 1, 0. Between rounds 1 and 2, `fast` passed −4 and landed on 2, behind `slow`. It overtook nobody, it only came closer.

| Round | slow | fast | Same node? | Action |
|---|---|---|---|---|
| start | 3 | 3 | not compared yet | both can move |
| 1 | 2 | 0 | no | next round |
| 2 | 0 | 2 | no | next round |
| 3 | −4 | −4 | yes | return `true` |

Here L = 1 and C = 3. The smallest multiple of 3 that is at least 1 is 3, and they met after 3 rounds.

#### Java code

```java title="Approach 5: fast and slow pointers (recommended)"
class Solution {
    public boolean hasCycle(ListNode head) {
        ListNode slow = head;
        ListNode fast = head;
        while (fast != null && fast.next != null) {
            slow = slow.next;
            fast = fast.next.next;
            if (slow == fast) {                  // the same node object
                return true;
            }
        }
        return false;                            // fast reached the end
    }
}
```

#### Time complexity

**O(n) in the worst case.** Without a cycle there are ⌊n/2⌋ rounds. With a cycle there are at most n rounds, as shown above. Each round follows three links. For n = 10^4 that is at most 30,000 link steps.

#### Space complexity

**O(1)**: two references, whatever the length. The list is only read.

## 5. Comparison table

n is the number of nodes, M the statement's limit on n (10^4).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Step limit | O(M) | O(M) | O(1) |
| 2. Compare with earlier nodes | O(n²) | O(n²) | O(1) |
| 3. Hash set | O(n) | O(n²) if all hash codes collide in plain bucket lists | O(n) |
| 4. Mark visited nodes | O(n) | O(n) | O(1), but writes to the nodes |
| 5. Fast and slow pointers | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Step limit | A few lines, O(1) memory | Wrong as soon as the limit is wrong; slow on tiny cycles | As a safety net in production code, not as the answer |
| 2. Earlier nodes | Needs no memory and no limit | Quadratic | As a step towards the set |
| 3. Hash set | Easy to explain; also finds the first node of the cycle | O(n) memory | When memory does not matter, or as your first complete answer |
| 4. Marks | Linear with O(1) memory | Changes the caller's data; needs a limited value range | When you own the nodes and they have a spare field |
| 5. Fast and slow | Linear, O(1) memory, read-only | Needs the gap argument | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 5. Say Approach 3 first, in two sentences, because it is correct and shows that you compare nodes and not values. Then remove the memory.

**Is it optimal?** Yes, up to the constant. For a list without a cycle, a correct algorithm must follow essentially every link in the worst case: any link it did not look at could be the one that goes back. That is an Ω(n) worst-case lower bound for time, and O(1) memory cannot be improved.

**When another is better in practice:** the set, if you also need to know which node comes twice first and want the simplest code. A visited field in the node, if the node class is yours and has such a field.

**Where to stop:** after Approach 5 is written and traced. If the interviewer wants more, the natural next question is where the cycle starts.

## 7. Interview script: code it and test it

### What I say while coding

> "Both pointers start at the head. That's fine because I compare only after moving."

> "The guard has two parts. `fast` itself can be `null` when the length is even, and `fast.next` can be `null` when it is odd. I read `fast.next.next` in the loop, so I need both, in this order."

> "I compare with `==` on the references. Comparing values would be wrong when values repeat."

### Testing out loud

**Normal case:** Example 1, traced in section 4. The pointers meet at −4 in round 3. Returns `true`.

**Example 2, the whole list is the cycle:** `1 -> 2 -> (back to 1)`.

| Round | slow | fast | Action |
|---|---|---|---|
| start | 1 | 1 | both can move |
| 1 | 2 | 1 | not the same |
| 2 | 1 | 1 | same node: return `true` |

A longer one, `[1, 2, 3, 4, 5]` with `pos = 0`: the pairs are (2, 3), (3, 5), (4, 2), (5, 4), (1, 1). They meet after 5 rounds, which is n, the maximum.

**Empty list:** `fast` is `null`, the loop does not start. Returns `false`.

**One node, no cycle (Example 3):** `fast.next` is `null`, the loop does not start. Returns `false`.

**One node linked to itself:** round 1 moves both to the same node, since `next` leads back to it. Returns `true`.

**Two nodes, no cycle:** `[1, 2]`. Round 1: `slow` is on 2 and `fast` is `null`. They differ, and the guard stops the loop. Returns `false`.

**Equal values, no cycle:** `[1, 1, 1, 1]`. Round 1: `slow` on index 1, `fast` on index 2. Both hold a 1, but they are different objects. Round 2: `slow` on index 2, `fast` is `null`. Returns `false`.

**The last node links to itself:** `[1, 2, 3]` with `pos = 2`. Round 1: 2 and 3. Round 2: `slow` arrives at 3, and `fast` went from 3 to 3 to 3. Same node: `true`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | `pos` is not given, values repeat, empty list, O(1) memory wanted |
| First correct idea | 4 min | Hash set of nodes, with its cost |
| Better idea | 6 min | Two speeds, and the gap argument |
| Code | 4 min | About ten lines |
| Test | 5 min | Example 1, two nodes without a cycle, one node with a self link |
| Challenges | 8 min | Why they meet, other speeds, number of rounds |
| Follow-ups | 15 min | Where the cycle starts, its length, or a second problem |

This problem is short for a 45-minute slot, so expect a follow-up or a second question. Do not rush the explanation: the gap argument is what they want to hear.

**If you get stuck:** go back to the set. Say: "I can solve it with a set now. Let me think about what the set gives me and how to do without it." That keeps a complete answer on the table. Then draw a circle with two dots on it, move them by 1 and by 2, and write the distance next to each picture. The pattern 3, 2, 1, 0 usually gives the argument away.

## 9. Interviewer challenges

### About correctness

#### Can't the fast pointer jump over the slow one?

**What they are testing:** whether you know the argument, or only the code.

**How to reason:** look at the distance from `fast` forward to `slow`, not at the positions.

**What I say:** "No. Say fast is d links behind slow in the cycle. In one round slow moves on by 1 and fast by 2, so d becomes d − 1. To jump over slow, d would have to go from 1 to −1. But from 1 it goes to 0, and that means they are on the same node."

**Nuance:** this is a statement about positions after a full round. In the middle of its double step, `fast` may touch the node that `slow` stood on. That does not matter, since the comparison happens only after both have moved.

#### What if fast moved three links at a time?

**What they are testing:** whether you can adapt the argument instead of repeating it.

**How to reason:** the gap now drops by 2 per round, so it can jump from 1 to −1. Count total distances instead.

**What I say:** "Then fast can pass slow without landing on it: the gap goes down by 2 and may skip zero. But since both start at the head, they still meet. After k rounds, fast is 2k links ahead. If k is a multiple of the cycle length and slow is in the cycle, 2k is a whole number of laps, so they stand on the same node. So it still works, but the simple argument is gone, and I'd have to check one more link for `null`. Speeds 1 and 2 are the easiest to defend."

**Nuance:** I checked speeds 1 and 3 on every list shape up to 40 nodes, and the answer was always right. The result depends on the common start. With arbitrary starting nodes in a cycle of even length, an odd gap would never become 0 at these speeds.

#### Why isn't it enough to compare values?

**What they are testing:** object identity against equality.

**How to reason:** find a list without a cycle that has equal values at the two pointers.

**What I say:** "Values can repeat. For `[1, 1, 1, 1]` without a cycle, after the first round slow and fast stand on two different nodes that both hold 1. Comparing values would return `true`, and the right answer is `false`. `==` on references asks the question I mean: is it the same node?"

**Nuance:** the same trap exists in the set version. A `Set<Integer>` of values says `true` for `[1, 2, 1]` without a cycle.

### About cost

#### Fast could go round many times. Why is it still O(n)?

**What they are testing:** whether the complexity claim has a reason behind it.

**How to reason:** bound the number of rounds by looking at `slow`.

**What I say:** "I count rounds, and slow makes one step per round. Slow needs L rounds to reach the cycle. After that the gap is at most C − 1 and drops by one each round. So there are at most L + C rounds in total, and that's n. Each round is three link steps."

**Nuance:** `fast` can lap a short cycle many times while `slow` is still on a long tail. That is included in the count, since `fast` makes two steps per round whatever it does.

## 10. Follow-up questions the interviewer might ask

**"Return the node where the cycle starts."**
After the pointers meet, put one back to the head. Move both one link at a time. They meet at the first node of the cycle. The reason: they met after k rounds, and k is a multiple of C. So a pointer that starts at the meeting point and walks L links stands k + L links from the head, which is the first node of the cycle plus whole laps. The other pointer walks L links from the head to the same node. O(n) time, O(1) space. The full derivation is in the [[a4-cycle-detection|cycle detection lesson]].

**"How long is the cycle?"**
From the meeting point, walk until you come back to it and count the links. O(C) more time, O(1) space.

**"Repair the list by removing the cycle."**
Find the first node of the cycle, walk round to the node whose `next` is that node, and set its `next` to `null`. O(n) time, O(1) space.

**"There are no nodes, only a function that turns one number into the next."**
The same method works. A pointer becomes a number, and `next` becomes a call of the function. [[nc-happy-number|Happy Number]] is this problem. O(1) memory again.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing values.** With `slow.val == fast.val`, the list `[1, 1, 1, 1]` without a cycle gives `true` (verified).
- **Saying "they meet because fast is faster".** Being faster is not enough for the argument. The gap must also hit zero exactly, and it does because it drops by one at a time.
- **Trusting the step limit as a proof.** It is correct only while the size promise holds.

### Implementation mistakes

> [!MISTAKE] Checking only `fast.next`
> With `while (fast.next != null)`, the list `[1, 2]` without a cycle fails with a `NullPointerException`: after one round `fast` is `null`. The empty list fails too. A list of one or three nodes still works, so an odd-length test does not show the bug (verified).

- **Checking only `fast`.** With `while (fast != null)`, a single node without a cycle fails, because `fast.next.next` reads from `null` (verified).
- **Comparing before moving.** Both start at the head, so the first comparison is always true. `[1, 2]` without a cycle then gives `true` (verified). Move first, then compare.
- **A set of `Integer` values** instead of nodes: `[1, 2, 1]` without a cycle gives `true` (verified).
- **One check too few in Approach 1.** With `moves < MAX_NODES`, a list of exactly 10^4 nodes without a cycle gives `true` (verified). The walk needs 10^4 moves to reach `null`, and that last position must be checked as well.

## 12. Pattern recognition

**The pattern:** two pointers that follow the same links at different speeds. On a path that ends, the quick one finds the end. On a path that repeats, the quick one meets the slow one.

**Signals in the problem statement:**

- "Can some node be reached again?", "does the process repeat?"
- Every state has exactly one next state: a `next` link, a function, an array of jumps.
- O(1) memory is required, so storing the visited states is not allowed.

**Related problems in this list:**

- [[nc-happy-number|Happy Number]]: the same method on numbers instead of nodes.
- [[nc-find-the-duplicate-number|Find The Duplicate Number]]: an array read as a list. The answer is the first node of the cycle.
- [[nc-reorder-list|Reorder List]]: the same two speeds, used to find the middle.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End]]: two pointers with a fixed distance instead of two speeds.
- [[cses-round-trip|Round Trip]]: cycles in a general graph, where a node has many neighbours and visited marks are needed.

**Takeaway:** when every step is forced, two walkers at speeds 1 and 2 can tell a road from a circle, with no memory of the way.

## 13. 60-second revision card

**Key insight:** in a cycle, `fast` gains exactly one node per round on `slow`, so the gap runs down to 0 and they meet. Without a cycle, `fast` reaches the end first.

**Invariant:** after k rounds, `slow` has followed k links and `fast` 2k.

**Complexity:** O(n) time: ⌊n/2⌋ rounds without a cycle, at most n with one. O(1) memory. The hash set needs O(n) memory.

**Code skeleton:**

```java title="Linked List Cycle, the body of the method" fragment="public boolean hasCycle(ListNode head)"
ListNode slow = head, fast = head;
while (fast != null && fast.next != null) {
    slow = slow.next;
    fast = fast.next.next;
    if (slow == fast) return true;
}
return false;
```

**Main traps:**

- Check `fast` and `fast.next`, in this order.
- Move first, compare afterwards.
- Compare nodes, not values.

**What to say in one breath:** "Two pointers from the head, one link and two links per round. If fast runs out of links, there's no cycle. In a cycle, the distance from fast to slow drops by exactly one each round, so it can't skip zero and they meet within n rounds. O(n) time, O(1) memory, and I compare references, not values."
