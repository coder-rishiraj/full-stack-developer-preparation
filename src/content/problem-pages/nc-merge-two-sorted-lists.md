---
problemId: nc-merge-two-sorted-lists
title: Merge Two Sorted Lists
source: neetcode
sourceUrl: https://leetcode.com/problems/merge-two-sorted-lists/
difficulty: easy
patterns: [linked-list, two-pointers]
relatedLessons: [a4-merge-lists, a4-singly-linked-lists, a1-recursion, a3-merge-sort, a14-edge-cases]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get two singly linked lists, `list1` and `list2`. In each of them the values never go down from one node to the next. Produce one list that contains every node of both, again with values that never go down, and return its first node.

The result must be made of the **original nodes**. You change where their `next` links point. You do not create new nodes for the answer.

**Example 1**

- Input: `list1 = [1, 2, 4]`, `list2 = [1, 3, 4]`
- Output: `[1, 1, 2, 3, 4, 4]`
- Why: all six nodes are there. Both 1s and both 4s stay, because nothing is removed.

**Example 2**

- Input: `list1 = []`, `list2 = []`
- Output: `[]`
- Why: there are no nodes at all, so the answer is `null`.

**Example 3**

- Input: `list1 = []`, `list2 = [0]`
- Output: `[0]`
- Why: one list adds nothing, so the answer is the other list.

**What the problem statement guarantees**

- Each list has between 0 and 50 nodes, so either one may be empty.
- −100 ≤ `Node.val` ≤ 100.
- Both lists are sorted in non-decreasing order.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. The idea takes a minute. The links are where people slip, so write real code and trace it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw both lists of example 1 as boxes with arrows. Build the answer by redrawing one arrow at a time.
3. Write the code. Then trace it with a pencil, crossing out each arrow you overwrite.
4. Run it in your head on `[]` and `[0]`, and on `[5]` and `[1, 2, 4]`.

> [!HINT] Hint 1: a small nudge
> Which nodes could possibly be the first node of the answer? Remember that both lists are already in order.

> [!HINT] Hint 2: the kind of tool you need
> Only the two front nodes compete. Keep one reference to the front of each list, and one reference to the last node of the answer so far. A temporary node placed in front of the answer saves you from treating the first node differently.

> [!HINT] Hint 3: almost the whole plan
> Create a dummy node and let `tail` point at it. While both lists have nodes, link the smaller front node after `tail`, move that list forward, and move `tail` forward. When one list is empty, link the whole rest of the other one after `tail`. Return the node after the dummy.

**Check yourself before revealing the walkthrough**

- [ ] My code returns the right thing when one list is empty, and when both are
- [ ] I never lose the rest of a list when I overwrite a `next` link
- [ ] The leftover part of the longer list ends up in the answer
- [ ] I create no new node that appears in the answer
- [ ] I can say how many comparisons my code makes at most

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get two lists that are each sorted, and I return the head of one sorted list with everything in it. If the same value appears in both, do both nodes stay?

**Interviewer:** Yes. Nothing is dropped.

**Me:** Should I build a new list, or relink the nodes I was given?

**Interviewer:** Relink the ones you were given.

**Me:** Then both input lists are consumed: after the call, `list1` no longer means what it meant before. Is that acceptable to the caller?

**Interviewer:** It is. Nobody uses the old lists afterwards.

**Me:** And a list can be empty, which I'd receive as `null`?

**Interviewer:** Right, either one or both.

**Me:** Let me do `[1, 2, 4]` and `[1, 3, 4]` by hand. The fronts are 1 and 1: I take one of them, say the first list's. Now 2 against 1: take the 1. Then 2 against 3: take the 2. Then 4 against 3: take the 3. Then 4 against 4: take the first list's 4. The first list is empty now, and what is left of the second is the single node 4, so it goes at the end. That gives 1, 1, 2, 3, 4, 4. I only ever looked at the two front nodes.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 to 50 nodes in each list | Either head may be `null`, so I must not read `list1.val` before checking. With at most 100 nodes in total, any reasonable method is fast enough. The interview is about the links, not about speed. |
| −100 ≤ `Node.val` ≤ 100 | Comparing two `int`s is safe. No arithmetic on the values is needed. |
| Both lists are sorted in non-decreasing order | The smallest remaining node is always at the front of one of the two lists. This is the fact that replaces sorting. |
| The answer is made of the original nodes | I rewrite `next` links. Copying values into new nodes would break the rule. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal values are all kept | On a tie I take one node, and the other one waits for its turn. |
| The input lists may be consumed | I can rewrite links freely and need no copy. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The two lists share no node | If they ran into a common tail, relinking could make a cycle. Separate lists are the normal reading of "two lists". |
| On a tie I take the node from `list1` first | The statement does not ask for it. It costs nothing and keeps equal nodes in a predictable order, which is called **stability**. |

### Edge cases I will keep in mind

- Both lists empty: return `null`.
- One list empty, on either side: return the other list as it is.
- One list entirely before the other: the second one is attached in a single step.
- All values equal: ties at every comparison, and no node may be lost.
- A single node that belongs after everything in the other list.
- Values at the limits, −100 and 100, with ties.

## 4. Think out loud: from first idea to best solution

> "First idea: throw all nodes into an array, sort, relink. That ignores that both lists are sorted. The front nodes are the only candidates for the next spot, so I can take the smaller one and repeat. Recursion says that in five lines. A loop says it without the call stack."

Throughout, **m** and **n** are the lengths of `list1` and `list2`, and **N** = m + n is the number of nodes in the answer.

To tell nodes with equal values apart, I name them after their list: `a1`, `a2`, `a4` are the nodes of `list1`, and `b1`, `b3`, `b4` are the nodes of `list2`. The number is the value.

### Approach 1: Collect all nodes, sort them, relink

#### What I say out loud

> "The most direct thing: walk both lists and put every node into an `ArrayList`. Sort that by value. Then walk the array and point each node at the one after it. It reuses the original nodes, so it follows the rules. It costs O(N log N) time and O(N) extra memory, and it never uses the fact that the lists were sorted."

#### Intuition

A linked list is awkward to sort, because you can't jump around in it. An array is easy to sort. So move the references into an array, sort there, and write the links back at the end.

The array holds **references to nodes**, not numbers. That way each entry still is the original node.

#### Algorithm

1. Walk `list1`, then `list2`, and add every node to `nodes`.
2. If `nodes` is empty, return `null`.
3. Sort `nodes` by value.
4. For each i, set `nodes[i].next = nodes[i + 1]`. Set the last node's `next` to `null`.
5. Return `nodes[0]`.

#### Why it is correct

- Every node is added once, so the answer contains all nodes and no duplicates.
- After sorting, neighbours in the array never go down in value. Step 4 makes the links match the array.
- Every node's old `next` is overwritten, so no old link survives. The last one is set to `null`, so the list ends.

#### Dry run

`list1 = [1, 2, 4]`, `list2 = [1, 3, 4]`.

```text
collected   a1 a2 a4 b1 b3 b4
sorted      a1 b1 a2 b3 a4 b4
```

Then every link is rewritten:

| i | Node | Old `next` | New `next` |
|---|---|---|---|
| 0 | a1 | a2 | b1 |
| 1 | b1 | b3 | a2 |
| 2 | a2 | a4 | b3 |
| 3 | b3 | b4 | a4 |
| 4 | a4 | null | b4 |
| 5 | b4 | null | null |

Result: `a1 -> b1 -> a2 -> b3 -> a4 -> b4 -> null`, that is `[1, 1, 2, 3, 4, 4]`.

Look at the "collected" line. It is two sorted halves next to each other. The sort had to discover an order that was mostly there already.

#### Java code

```java title="Approach 1: collect all nodes, sort, relink"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode mergeTwoLists(ListNode list1, ListNode list2) {
        List<ListNode> nodes = new ArrayList<>();        // the nodes themselves, not their values
        for (ListNode n = list1; n != null; n = n.next) {
            nodes.add(n);
        }
        for (ListNode n = list2; n != null; n = n.next) {
            nodes.add(n);
        }
        if (nodes.isEmpty()) {
            return null;
        }
        nodes.sort((x, y) -> Integer.compare(x.val, y.val));
        for (int i = 0; i + 1 < nodes.size(); i++) {
            nodes.get(i).next = nodes.get(i + 1);        // overwrites the old link
        }
        nodes.get(nodes.size() - 1).next = null;         // the list must end here
        return nodes.get(0);
    }
}
```

#### Time complexity

**O(N log N)**: two walks of N steps in total, a sort of N references, and N link writes. With N ≤ 100 that is a few hundred comparisons at most, which is nothing for a computer.

One detail for the curious: the sort in OpenJDK looks for stretches that are already in order and merges them. For two lists of 50 alternating values I counted 198 comparisons, about 2N. That is how this library happens to be written, not a promise of the API, so I quote O(N log N).

#### Space complexity

**O(N) auxiliary space** for the array of references, plus the sort's own working memory, which is also at most O(N).

#### The bridge to the next approach

> "What did the sort work out? Which node comes first, which comes second, and so on. But look at the first question. The smallest node of all is the front of `list1` or the front of `list2`, because everything behind a front node is at least as large. That's one comparison. And after I remove that node, I have the same problem again with one node less: two sorted lists. A problem that turns into a smaller copy of itself is what recursion describes."

### Approach 2: Recursion

#### What I say out loud

> "If one list is empty, the answer is the other. Otherwise the smaller front node is the head of the answer. Whatever comes after it is the merge of what remains, so I set its `next` to a recursive call and return it. O(N) time. The cost is a call stack as deep as the answer is long."

#### Intuition

Trust the function to do its job on a smaller input. I decide one node. The recursive call returns the correct merged rest. I hang that rest behind my node. The lesson [[a1-recursion|Recursion]] calls this delegating a smaller job.

#### Algorithm

`mergeTwoLists(list1, list2)`:

1. If `list1` is `null`, return `list2`. If `list2` is `null`, return `list1`.
2. If `list1.val <= list2.val`: set `list1.next` to the merge of `list1.next` and `list2`, and return `list1`.
3. Otherwise: set `list2.next` to the merge of `list1` and `list2.next`, and return `list2`.

#### Why it is correct

- **Base case:** merging with an empty list changes nothing.
- **Step:** the chosen node is at most the other front, and at most everything behind either front. So it may stand first.
- The recursive call gets one node less, and both its lists are still sorted. If it returns a correct merge, then the chosen node followed by that merge is correct too.
- Every call removes one node, so the recursion ends.

#### Dry run

Going down, each call decides one node:

| Call | `list1` starts at | `list2` starts at | Comparison | Keeps |
|---|---|---|---|---|
| 1 | a1 | b1 | 1 <= 1 | a1 |
| 2 | a2 | b1 | 2 > 1 | b1 |
| 3 | a2 | b3 | 2 <= 3 | a2 |
| 4 | a4 | b3 | 4 > 3 | b3 |
| 5 | a4 | b4 | 4 <= 4 | a4 |
| 6 | null | b4 | list1 is empty | b4 |

```mermaid title="The six calls: each one keeps a node and waits for the rest"
flowchart LR
  C1["call 1 keeps a1"] --> C2["call 2 keeps b1"]
  C2 --> C3["call 3 keeps a2"]
  C3 --> C4["call 4 keeps b3"]
  C4 --> C5["call 5 keeps a4"]
  C5 --> C6["call 6: list1 empty, returns b4"]
```

At call 6, the first five calls are all still open. None of them has written its link yet. The links are written on the way back:

```text
call 6                   returns b4 -> null
call 5  a4.next = b4     returns a4 -> b4 -> null
call 4  b3.next = a4     returns b3 -> a4 -> b4 -> null
call 3  a2.next = b3     returns a2 -> b3 -> a4 -> b4 -> null
call 2  b1.next = a2     returns b1 -> a2 -> b3 -> a4 -> b4 -> null
call 1  a1.next = b1     returns a1 -> b1 -> a2 -> b3 -> a4 -> b4 -> null
```

Read it from top to bottom: the answer is built **from its end to its start**. Each call puts one node in front of a list that is already finished.

#### Java code

```java title="Approach 2: recursion"
class Solution {
    public ListNode mergeTwoLists(ListNode list1, ListNode list2) {
        if (list1 == null) return list2;
        if (list2 == null) return list1;
        if (list1.val <= list2.val) {
            list1.next = mergeTwoLists(list1.next, list2);   // the merged rest goes behind list1
            return list1;
        }
        list2.next = mergeTwoLists(list1, list2.next);
        return list2;
    }
}
```

#### Time complexity

**O(m + n)** in the worst case. Each call does a fixed amount of work and removes one node. At most m + n − 1 calls compare values, because the last node never needs a comparison. If one list runs out early, the recursion stops there.

#### Space complexity

**O(m + n) auxiliary space** in the worst case, for the call stack. Two lists of 50 nodes that alternate reach a depth of 100 calls: 99 that compare, and the one that finds an empty list. That is safe.

It would not stay safe if the lists grew. I ran this code with Java's default settings on longer lists that alternate. It handled 10,000 nodes in total and threw a `StackOverflowError` at 50,000. The exact limit depends on the machine and its settings, so I would not promise a number.

#### The bridge to the next approach

> "Why do a hundred calls stay open? Each one waits for a single thing: the node that comes after its own, so it can write one link. But I can know that link's place earlier. If I build the answer from the front, the place where the next node goes is always the end of what I have so far. One reference to that last node replaces the whole stack of waiting calls."

### Approach 3: A loop with a dummy head (recommended)

#### What I say out loud

> "I build the answer from the front and keep `tail`, its last node. Each round I compare the two fronts, link the smaller one behind `tail`, and move on. The first round has a small problem: there is no last node yet. So I start with a throwaway node, a dummy head, and hang everything behind it. At the end I attach whatever is left of the longer list, and return the node after the dummy."

#### Intuition

Think of two queues of people, each sorted by height, that become one queue. You look at the two people in front, let the shorter one through, and look again.

Two details make this short in code.

**The dummy head.** Every new node is attached with `tail.next = node`. That needs a `tail` that exists. At the start the answer is empty, so without help you would need an `if` for the first node. A **dummy head** is an extra node placed in front of the real first node. It carries no meaning, and it is never returned. Because it is always there, "attach behind the last node" works from the very first round. The lesson [[a4-singly-linked-lists|Singly Linked Lists]] teaches it, and it returns on three neighbouring pages: [[nc-add-two-numbers|Add Two Numbers]], where it starts a new list, [[nc-remove-nth-node-from-end|Remove Nth Node From End]], where it protects the head, and as an unneeded extra in [[nc-insert-greatest-common-divisors-in-linked-list|Insert Greatest Common Divisors]], where the head never changes.

**The leftover.** When one list is empty, the rest of the other is already sorted and already linked. One assignment attaches all of it.

#### Algorithm

1. `dummy = new ListNode()`, `tail = dummy`.
2. While both lists have a node:
   - if `list1.val <= list2.val`, set `tail.next = list1` and move `list1` forward;
   - otherwise set `tail.next = list2` and move `list2` forward;
   - move `tail` to `tail.next`.
3. Set `tail.next` to the list that still has nodes, or to `null` if neither has.
4. Return `dummy.next`.

#### Why it is correct

**Invariant** (what is true every time the loop condition is checked): the nodes from `dummy.next` to `tail` are the smallest nodes of both lists, in sorted order, and `list1` and `list2` point to the first nodes that are not placed yet.

- **At the start** nothing is placed, so it holds.
- **Each round** takes the smaller of the two fronts. No unplaced node is smaller, because both lists are sorted. So it belongs right behind `tail`.
- **No node is lost.** The code moves `list1` to `list1.next` *before* the next round overwrites that link. The rest of the list is always held by one of the two references.
- **At the end** one list is empty. All nodes left in the other are at least as large as `tail`, and they are sorted. Attaching them finishes the answer.

**The 25-second version to say to the interviewer:**

> "Everything from the dummy to `tail` is finished, and it holds the smallest nodes so far. The next node must be one of the two fronts, because the lists are sorted. I take the smaller one and link it behind `tail`. When one list runs out, the rest of the other is sorted and larger, so one link attaches it. Each round places one node: O(m + n) time, and a dummy plus a tail reference as extra memory."

#### Dry run

`list1 = [1, 2, 4]`, `list2 = [1, 3, 4]`. The fronts and the comparison are taken before the step, the last two columns after it.

| Round | `list1` | `list2` | Comparison | Taken | Finished part | New `list1` | New `list2` |
|---|---|---|---|---|---|---|---|
| 1 | a1 | b1 | 1 <= 1 | a1 | a1 | a2 | b1 |
| 2 | a2 | b1 | 2 > 1 | b1 | a1 b1 | a2 | b3 |
| 3 | a2 | b3 | 2 <= 3 | a2 | a1 b1 a2 | a4 | b3 |
| 4 | a4 | b3 | 4 > 3 | b3 | a1 b1 a2 b3 | a4 | b4 |
| 5 | a4 | b4 | 4 <= 4 | a4 | a1 b1 a2 b3 a4 | null | b4 |

After the loop, `list1` is empty and `list2` still holds b4, so `tail.next = b4`.

The links tell more than the table. `D` is the dummy, and these are all links as they really are:

```text
start
D -> null    a1 -> a2 -> a4 -> null    b1 -> b3 -> b4 -> null
tail         list1                     list2

after round 1: D.next = a1
D -> a1 -> a2 -> a4 -> null    b1 -> b3 -> b4 -> null
     tail  list1               list2

after round 2: a1.next = b1, which cuts a1 off from a2
D -> a1 -> b1 -> b3 -> b4 -> null    a2 -> a4 -> null
           tail  list2               list1

after round 3: b1.next = a2, which cuts b1 off from b3
D -> a1 -> b1 -> a2 -> a4 -> null    b3 -> b4 -> null
                 tail  list1         list2

after round 4: a2.next = b3
D -> a1 -> b1 -> a2 -> b3 -> b4 -> null    a4 -> null
                       tail  list2         list1

after round 5: b3.next = a4
D -> a1 -> b1 -> a2 -> b3 -> a4 -> null    b4 -> null
                             tail          list2       list1 = null

after the loop: a4.next = b4
D -> a1 -> b1 -> a2 -> b3 -> a4 -> b4 -> null
                             tail
```

Notice two things. First, `tail` still points into the list it came from: after round 1, `a1.next` is still `a2`. That old link does no harm, because the next round overwrites it. Second, each time a link is cut, the part that falls off is held by `list1` or `list2`. That is why nothing gets lost.

#### Java code

```java title="Approach 3: loop with a dummy head (recommended)"
class Solution {
    public ListNode mergeTwoLists(ListNode list1, ListNode list2) {
        ListNode dummy = new ListNode();     // stands in front of the answer, never returned
        ListNode tail = dummy;               // last node of the finished part
        while (list1 != null && list2 != null) {
            if (list1.val <= list2.val) {    // <=: on a tie, list1's node goes first
                tail.next = list1;
                list1 = list1.next;
            } else {
                tail.next = list2;
                list2 = list2.next;
            }
            tail = tail.next;
        }
        tail.next = (list1 != null) ? list1 : list2;   // the rest is already sorted and linked
        return dummy.next;
    }
}
```

#### Time complexity

**O(m + n)** in the worst case. Each round compares once and places one node, and the loop ends when one list is empty. So there are at most m + n − 1 rounds, which is 99 here. The final attachment is one step, however long the rest is. In the best case, one list lies entirely before the other, and the loop takes only as many rounds as that list has nodes.

#### Space complexity

**O(1) auxiliary space**: one dummy node and one extra reference, whatever the lengths. No node of the answer is new.

## 5. Comparison table

m and n are the lengths of the two lists, N = m + n. Nothing here is hashed, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Collect, sort, relink | O(N log N) | O(N log N) | O(N) |
| 2. Recursion | O(m + n) | O(m + n) | O(m + n) call stack |
| 3. Loop with a dummy head | O(m + n) | O(m + n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Collect, sort, relink | Hard to get wrong, works for unsorted lists too | Ignores the given order, O(N) memory | As the opening sentence, or when the lists are not sorted |
| 2. Recursion | Five lines, no dummy, no tail | One stack frame per node | When the interviewer asks for it, or in a language made for recursion |
| 3. Loop with a dummy head | O(1) memory, any length, one pass | Three references to keep in order | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention Approach 1 in one sentence as the baseline. Mention the recursion as the short version, together with its stack cost.

**Is it optimal?** Yes, up to constant factors. Take two lists of equal length whose values alternate, such as `[1, 3, 5]` and `[2, 4, 6]`. In the answer, no node is followed by the node that followed it before. So every link but the last has to be written, which is N − 1 writes. That gives an Ω(N) lower bound in the worst case, and the loop meets it with O(1) extra memory.

**When another one is better:** if the lists were not sorted, Approach 1 would still work and Approach 3 would not. In production code with short lists, the recursive version is acceptable and easy to read.

**When to stop:** once the loop is written and traced with one empty list and with a leftover. There is nothing further to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "A dummy node, and `tail` starting on it. The dummy means I don't need a special case for the first node."

> "The loop runs while *both* lists have a node, because I read both values. On a tie I take the first list's node, so equal nodes keep their order."

> "I link first, then I move that list forward, then I move `tail`. After the loop at most one list has nodes left, and I attach it whole. I return `dummy.next`, not `dummy`."

### Testing out loud

**Normal case:** `[1, 2, 4]` and `[1, 3, 4]`. The rounds take a1, b1, a2, b3, a4. Then `list1` is `null`, and b4 is attached. Result `[1, 1, 2, 3, 4, 4]`.

**Both empty:** the loop does not run. `list1` is `null`, so `tail.next = list2`, which is `null` too. `dummy.next` is `null`: the empty list.

**One empty:** `[]` and `[0]`. The loop does not run, and `tail` is still the dummy. `tail.next` becomes the node 0. Result `[0]`. With the arguments swapped, the other branch of the conditional gives the same result.

**One list entirely before the other:** `[1, 2, 3]` and `[4, 5, 6]`. Three rounds take 1, 2 and 3. Then the node 4 is attached, and 5 and 6 come along with it. Result `[1, 2, 3, 4, 5, 6]`. With the arguments swapped, the three rounds take from `list2`, and the result is the same.

**All equal:** `[2, 2]` and `[2, 2]`. Two ties, both won by `list1`. Then `list1` is empty and both nodes of `list2` are attached. Four 2s, none lost.

**A single node that goes last:** `[5]` and `[1, 2, 4]`. The rounds take 1, 2 and 4, and `list2` runs out. The leftover is the node 5. Result `[1, 2, 4, 5]`.

**Limits with ties:** `[-100, 100]` and `[-100, 0, 100]`. The rounds take −100 from `list1`, −100 from `list2`, 0, and 100 from `list1`. The leftover is the 100 of `list2`. Result `[-100, -100, 0, 100, 100]`.

## 8. Time plan for the interview

In a 45-minute interview this is a warm-up, or the first half of "now do it for k lists".

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 1–2 min | Reuse the nodes, duplicates stay, a list may be `null` |
| Baseline and key fact | 1 min | Sorting everything; then "only the two fronts compete" |
| Explain the loop | 1–2 min | Dummy, tail, leftover, with a small drawing |
| Code | 3–4 min | Approach 3 |
| Test | 3 min | Example 1, one empty list, a leftover |
| Follow-ups | the remaining 30 min | Recursion, k lists, a second problem |

Spend your care on the drawing. Two boxes and three arrows prevent most mistakes in linked-list code.

**If you get stuck:**

1. Say the baseline, with its cost. You can code it if nothing better comes.
2. Merge the example by hand with a finger on each list. The two fingers are your two references.
3. If the links confuse you, write a version that appends *values* to an `ArrayList` first. The loop is the same. Then replace "append the value" by "link the node behind `tail`".
4. If the first node is the problem, say so: "I need something to attach to." That sentence leads to the dummy.

## 9. Interviewer challenges

### About correctness

#### You overwrite `tail.next`. How do you know you are not losing the rest of a list?

**What they are testing:** whether you can reason about who still holds a node after its link is changed.

**How to reason:** list every reference to the rest of the list at the moment of the write. If the overwritten link is the only one, the rest is lost.

**What I say:** "The link I overwrite is the old `next` of the node I placed in the round before. In that round I moved the list's own reference past that node. So the rest is held by `list1` or `list2` at that moment, and I can overwrite the link safely."

**Nuance:** the order inside one round matters too. `tail.next = list1` changes the node *before* `list1`, not `list1` itself. So `list1.next` is still intact when I read it on the next line.

#### What does the dummy buy you? Can you do it without one?

**What they are testing:** whether you use the dummy because you understand it, or because you saw it.

**How to reason:** remove it and see which line breaks. `tail.next = …` needs a `tail`, and before the first node there is none.

**What I say:** "Without it I handle the first node separately: check both lists for `null`, compare the fronts once, make the smaller one `head` and `tail`, and then run the same loop. It's the same algorithm with the comparison written twice. The dummy removes that copy for the price of one small object."

**Nuance:** forgetting to skip it is the classic slip. Returning `dummy` instead of `dummy.next` on example 1 gives `[0, 1, 1, 2, 3, 4, 4]`, with the dummy's default value 0 in front.

#### Why `<=` and not `<`?

**What they are testing:** whether you know what stability is, and whether you claim more than is true.

**How to reason:** both choices give sorted values. The difference is which of two equal nodes comes first.

**What I say:** "The values come out the same either way, so for this problem both pass. With `<=`, ties go to `list1`, so equal nodes keep their original order. That property is called stability. It matters when the nodes carry more than the sort key, and when this merge is a part of merge sort."

**Nuance:** stability is my choice here, not a requirement of the statement. I say that, so it doesn't sound like a rule of the problem.

### About complexity

#### The recursion is also O(m + n). Why do you prefer the loop?

**What they are testing:** whether you count the call stack as memory.

**How to reason:** every call waits for the one below it, so all of them are open at the deepest point.

**What I say:** "Same time, different memory. The recursion keeps up to one stack frame per node, so O(m + n) space. At 100 nodes that's harmless. With tens of thousands it can end in a `StackOverflowError`, and the loop has no such limit."

**Nuance:** the recursive call is not in tail position, because the assignment to `next` happens after it returns. So even a language that removes tail calls could not remove these.

## 10. Follow-up questions the interviewer might ask

**"Now merge k sorted lists."**
The next node is the smallest of k fronts. Keep the fronts in a min-heap: O(N log k) time for N nodes in total, O(k) space. Or merge the lists in pairs, round by round, with the function above: also O(N log k). Merging them one after another costs up to O(N · k), because the first nodes are walked again and again. See [[nc-merge-k-sorted-lists|Merge K Sorted Lists]].

**"Sort an unsorted linked list."**
Merge sort: split the list in the middle, sort both halves, and merge them with this function. O(n log n) time and O(log n) stack. The lesson [[a4-merge-lists|Merge Lists]] has the full version, and [[a3-merge-sort|Merge Sort]] explains the idea on arrays.

**"The same for two sorted arrays, where the first one has room for both."**
Links become slots, and writing from the front would overwrite values that are still needed. So fill the array from the back, largest first. O(m + n) time, O(1) space. That is [[nc-merge-sorted-array|Merge Sorted Array]].

**"Leave out duplicates."**
Before linking a node, compare it with `tail.val`, and skip it if they are equal (and `tail` is not the dummy). The leftover can no longer be attached in one step, because it may contain duplicates itself. O(m + n) time, O(1) space.

**"The caller still needs the original lists."**
Then create a new node for every value placed, including the leftover. O(m + n) time and O(m + n) space for the output. This breaks this problem's rule about original nodes, so it is a different contract.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Copying values into new nodes.** The printed list looks right, but the statement asks for the original nodes. A test that only compares values would not notice; an interviewer does.
- **Attaching the leftover node by node.** It is correct but unneeded. The rest is linked already, so one assignment is enough.
- **Calling the recursion O(1) space** because it creates no nodes. Its stack frames are memory.

### Implementation mistakes

> [!MISTAKE] Forgetting the leftover
> Without `tail.next = …` after the loop, `[1, 2, 4]` and `[1, 3, 4]` give `[1, 1, 2, 3, 4]`: one 4 is missing. `[1, 2, 3]` and `[4, 5, 6]` give `[1, 2, 3]`.

> [!MISTAKE] Forgetting to move `tail`
> Every round then overwrites `dummy.next`. On example 1 the result is `[4]`, the leftover alone.

- **`||` instead of `&&` in the loop condition.** The loop keeps going after one list is empty and then reads its `val`. Example 1 ends in a `NullPointerException`.
- **Returning `dummy` instead of `dummy.next`.** Example 1 becomes `[0, 1, 1, 2, 3, 4, 4]`.
- **In the recursion, calling without storing the result.** `mergeTwoLists(list1.next, list2);` instead of `list1.next = mergeTwoLists(…)` writes no link at all. Example 1 returns `[1, 2, 4]`, which is `list1` unchanged.

## 12. Pattern recognition

**The pattern:** merging. One reference per sorted input, always take the smaller front, append behind a `tail` that starts on a dummy head.

**Signals in the problem statement:**

- Two or more inputs that are **already sorted**, and one sorted output.
- "Reuse the nodes" or "in place" on a linked list: the work is in the links.
- A new head that is not known in advance: use a dummy.

**Related problems in this list:**

- [[nc-merge-k-sorted-lists|Merge K Sorted Lists]]: the same step with k fronts, so finding the smallest needs a heap or rounds of pairs.
- [[nc-merge-sorted-array|Merge Sorted Array]]: the same idea on arrays, filled from the back.
- [[nc-add-two-numbers|Add Two Numbers]]: walks two lists side by side and appends behind a dummy, with a carry instead of a comparison.
- [[nc-reorder-list|Reorder List]]: ends with a merge that alternates between two lists without comparing.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End]]: the dummy head again, this time so that the first node can be removed.

**Takeaway:** when inputs are sorted, the next output is always at one of the fronts; a dummy head and a tail reference turn "take the smaller one" into a loop without special cases.

## 13. 60-second revision card

**Key insight:** both lists are sorted, so the smallest unplaced node is one of the two front nodes. One comparison places one node.

**Invariant:** `dummy.next` … `tail` is the finished, sorted part. `list1` and `list2` hold everything that is not placed yet.

**Complexity:** O(m + n) time, at most m + n − 1 comparisons, O(1) auxiliary space. Recursion: the same time, O(m + n) stack.

**Code skeleton:**

```java title="Merge two sorted lists, core" fragment="public ListNode mergeTwoLists(ListNode list1, ListNode list2)"
ListNode dummy = new ListNode(), tail = dummy;
while (list1 != null && list2 != null) {
    if (list1.val <= list2.val) { tail.next = list1; list1 = list1.next; }
    else                        { tail.next = list2; list2 = list2.next; }
    tail = tail.next;
}
tail.next = list1 != null ? list1 : list2;   // the rest, in one step
return dummy.next;
```

**Main traps:**

- Attach the leftover after the loop.
- Move `tail` in every round.
- The loop needs both lists: `&&`, not `||`.
- Return `dummy.next`, not `dummy`.
- Link the original nodes, do not copy values.

**What to say in one breath:** "Both lists are sorted, so the next node is always one of the two fronts. I link the smaller one behind a tail that starts on a dummy head, and when one list runs out I attach the rest of the other in one step. O(m + n) time, O(1) extra space, all original nodes."
