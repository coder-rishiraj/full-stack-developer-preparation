---
problemId: nc-reverse-linked-list-ii
title: Reverse Linked List II
source: neetcode
sourceUrl: https://leetcode.com/problems/reverse-linked-list-ii/
difficulty: medium
patterns: [linked-list]
relatedLessons: [a4-reversal, a4-singly-linked-lists, a14-edge-cases, a14-manual-testing]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get `head`, the first node of a singly linked list, and two positions `left` and `right`. Positions count from 1. Reverse the order of the nodes from position `left` to position `right`, both included. All other nodes stay where they are. Return the first node of the resulting list.

**Example 1**

- Input: `head = [1, 2, 3, 4, 5]`, `left = 2`, `right = 4`
- Output: `[1, 4, 3, 2, 5]`
- Why: positions 2 to 4 hold the nodes 2, 3 and 4. They come out as 4, 3, 2. Node 1 stays in front and node 5 stays at the end.

**Example 2**

- Input: `head = [5]`, `left = 1`, `right = 1`
- Output: `[5]`
- Why: a part that consists of one node looks the same in both directions.

**What the problem statement guarantees**

- The list has n nodes, with 1 ≤ n ≤ 500.
- Every value lies between −500 and 500.
- 1 ≤ `left` ≤ `right` ≤ n.

The statement also asks a follow-up question: can you do it in one pass?

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Reversing is only half of the work here. The other half happens at the two borders of the part. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw Example 1 before and after. Mark every arrow that is different.
3. Say what your method returns when `left` is 1.
4. Write the code. Then trace it with `left = 2, right = 4`, with `left = 1`, and with `left = right`.

> [!HINT] Hint 1: a small nudge
> Compare your two drawings of Example 1. Two of the changed arrows are not inside the reversed part. They cross its borders. Which nodes do they start from?

> [!HINT] Hint 2: the kind of tool you need
> You need to hold on to the node before the part and to the part's first node. If `left` is 1, there is no node before the part. An extra node in front of the list gives you one, so you do not need a special case.

> [!HINT] Hint 3: almost the whole plan
> Put an extra node in front of `head` and walk `left − 1` steps from it. You are now on the node before the part. The part's first node will end up as its last one. So keep it where it is, and `right − left` times take the node behind it out of the list and insert it at the front of the part. Return what the extra node points at.

**Check yourself before revealing the walkthrough**

- [ ] My code works when the part starts at the first node, and I return the right node there
- [ ] It works when the part ends at the last node
- [ ] It changes nothing when `left` equals `right`
- [ ] I can say how often my code visits each node

## 3. Interview script: understand the problem (≈3 min)

**Me:** I reverse the nodes from position `left` to position `right`, and the rest of the list stays as it is. Do positions start at 1, and is `right` included?

**Interviewer:** Yes to both.

**Me:** Can I rely on `left ≤ right`, and on `right` being inside the list?

**Interviewer:** You can. The list has at least one node too.

**Me:** Good, then I don't need checks for running off the end. Should I move the nodes, or is it enough to exchange the values?

**Interviewer:** Move the nodes, please. The values stay where they are.

**Me:** And I may change the list in place?

**Interviewer:** Yes.

**Me:** Let me draw the example. Before: 1, 2, 3, 4, 5. After: 1, 4, 3, 2, 5. Inside the part, 4 now points at 3 and 3 points at 2. At the borders, 1 used to point at 2 and now points at 4. And 2 used to point at 3 and now points at 5. So two links reach across the borders: one from the node before the part, and one from the part's old first node.

**Interviewer:** What if the part starts at the very first node?

**Me:** Then there is no node before it, and the method has to return a different first node than the one I got. That's the case I expect to get wrong if I'm careless, so I'll put it on my list now.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 500 | The list is never empty. n is so small that speed is not the question. Clean links and little memory are. |
| 1 ≤ `left` ≤ `right` ≤ n | Both positions exist, so I can walk to them without `null` checks. The part has `right − left + 1` ≥ 1 nodes. |
| −500 ≤ value ≤ 500 | The values play no part. They can repeat, so positions decide, never values. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Positions start at 1 and `right` is included | In an array, position p has index p − 1. The part has `right − left + 1` nodes. |
| The nodes must move, not the values | Exchanging values is only a baseline (Approach 1). The rule comes from my question; the statement speaks of reversing the nodes and does not mention values. |
| The list may be changed in place | No copies of nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The list ends with `null` and has no cycle | "Position" has no clear meaning in a list that runs in a circle. |
| One extra helper node is fine | It uses constant memory, and it removes the special case for `left = 1`. |

### Edge cases I will keep in mind

- `left = 1`: the first node changes, and no node stands before the part.
- `right = n`: the part's new last node must point at `null`.
- `left = 1` and `right = n`: the whole list is reversed.
- `left = right`: nothing may change.
- One node in total.

## 4. Think out loud: from first idea to best solution

> "Baseline: treat it like an array and exchange values. Then do the same with the nodes and link them again, which is what you asked for, at O(n) memory. Then I notice that I already know how to reverse a whole list in place. So I cut the part out, reverse it, and sew it back in. That visits the part twice. Finally I look for a way to do it in one pass."

### Approach 1: Reverse the values in an array (moves values, not nodes)

#### What I say out loud

> "I copy the values into a list. There I can reverse positions `left` to `right` with two indices, one from each end. Then I write the values back. The result reads correctly, but no node has moved. You asked for the nodes, so this is my baseline."

#### Intuition

In an array, reversing a range is well known: exchange the two ends and move inward, as in [[nc-reverse-string|Reverse String]]. A linked list has no indices, so borrow them from an `ArrayList`.

#### Algorithm

1. Copy all values into `values`.
2. Set `i = left − 1` and `j = right − 1`. While `i < j`, exchange `values[i]` and `values[j]`, then move both inward.
3. Write the values back into the nodes, in order.
4. Return `head`.

#### Why it is correct

The exchange loop pairs position `left` with `right`, `left + 1` with `right − 1`, and so on. That is the reversal of the range. Nothing outside the range is touched. Writing back in order puts each value at its new position.

As a sequence of numbers this is right. As a statement about nodes it is not: the node objects have not moved.

#### Dry run

`head = [1, 2, 3, 4, 5]`, `left = 2`, `right = 4`

| Step | i | j | What happens | values |
|---|---|---|---|---|
| copy | – | – | read all values | `[1, 2, 3, 4, 5]` |
| exchange | 1 | 3 | 2 and 4 trade places | `[1, 4, 3, 2, 5]` |
| stop | 2 | 2 | `i < j` is false; the middle stays | `[1, 4, 3, 2, 5]` |
| write back | – | – | nodes 2 and 4 get new contents | `[1, 4, 3, 2, 5]` |

#### Java code

```java title="Approach 1: reverse the values in an array"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode reverseBetween(ListNode head, int left, int right) {
        List<Integer> values = new ArrayList<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            values.add(curr.val);
        }
        for (int i = left - 1, j = right - 1; i < j; i++, j--) {   // positions are 1-based
            int t = values.get(i);
            values.set(i, values.get(j));
            values.set(j, t);
        }
        overwriteValues(head, values);
        return head;
    }

    /** Writes the values into the nodes, in order. No link changes. */
    static void overwriteValues(ListNode head, List<Integer> values) {
        int i = 0;
        for (ListNode curr = head; curr != null; curr = curr.next) {
            curr.val = values.get(i);
            i++;
        }
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes: one walk to copy, at most n/2 exchanges, one walk to write back. At n = 500 that is a little over 1000 steps, nothing by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary space** for the copied values.

#### The bridge to the next approach

> "The index work is right, and I want to keep it. What's wrong is what I store. If I put the nodes in the array instead of their values, I can reverse the range in the same way. Then the array holds the nodes in their final order, and I only have to link each one to the next."

### Approach 2: Collect the nodes and link them again

#### What I say out loud

> "Same plan, but with nodes. I collect all nodes in an `ArrayList`, reverse the range, and then go through the array and set each `next` to the following entry. The last entry gets `null`. After that, the array's first entry is the new head, also when `left` is 1."

#### Intuition

The array is a plan of the finished list. Once the plan is right, linking is one loop that does not need to know where the reversed part was.

#### Algorithm

1. Collect all nodes in `nodes`.
2. Reverse the entries from index `left − 1` to `right − 1`.
3. For each i from 0 to n − 2, set `nodes[i].next = nodes[i + 1]`.
4. Set the last entry's `next` to `null`.
5. Return `nodes[0]`.

#### Why it is correct

- After step 2 the array holds every node once, in the required order.
- Step 3 makes each node point at its successor in that order. Step 4 ends the list. Every `next` is written once, so no old link survives.
- No node can get lost while the links change, because the array refers to all of them.

#### Dry run

`left = 2`, `right = 4`. After step 2, the array holds the nodes 1, 4, 3, 2, 5. Then the links are set one by one:

```text
i = 0   1 -> 4 -> 5 -> null
        2 -> 3 -> 4

i = 1   1 -> 4 <-> 3   2 -> 3   5 -> null

i = 2   1 -> 4 -> 3 <-> 2   5 -> null

i = 3   1 -> 4 -> 3 -> 2 -> 5 -> null
```

In between, the list is a tangle. After i = 1, the nodes 4 and 3 even point at each other. That does no harm here, because the loop reads the array and never follows a link. The later approaches have no array, so they cannot afford such states without holding the right references.

| i | Link that is set | Old link it replaces |
|---|---|---|
| 0 | `1 -> 4` | 1 to 2 |
| 1 | `4 -> 3` | 4 to 5 |
| 2 | `3 -> 2` | 3 to 4 |
| 3 | `2 -> 5` | 2 to 3 |
| end | `5 -> null` | the same as before |

#### Java code

```java title="Approach 2: collect the nodes and link them again"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode reverseBetween(ListNode head, int left, int right) {
        List<ListNode> nodes = new ArrayList<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            nodes.add(curr);
        }
        for (int i = left - 1, j = right - 1; i < j; i++, j--) {   // positions are 1-based
            ListNode t = nodes.get(i);
            nodes.set(i, nodes.get(j));
            nodes.set(j, t);
        }
        for (int i = 0; i + 1 < nodes.size(); i++) {
            nodes.get(i).next = nodes.get(i + 1);
        }
        nodes.get(nodes.size() - 1).next = null;      // the last node may have changed
        return nodes.get(0);
    }
}
```

#### Time complexity

**O(n)**: one walk, at most n/2 exchanges, and n link assignments.

#### Space complexity

**O(n) auxiliary space**: one reference per node, up to 500.

#### The bridge to the next approach

> "This moves the nodes. But look at the table: only four links changed, and I stored and rewrote all of them. For a part of 3 nodes in a long list, almost all of that is wasted. And the memory is only there so that I don't lose a node."

> "I know a way to reverse a whole list with three references and no array: [[nc-reverse-linked-list|Reverse Linked List]]. My part isn't a whole list, because it's connected on both sides. But I can turn it into one: cut it out, reverse it, and connect it again. For that I must remember who stands at the borders."

### Approach 3: Cut the part out, reverse it, connect it again

#### What I say out loud

> "Four nodes matter: the one before the part, the part's first node, its last node, and the one after it. I find all four. Then I cut behind the last one, so the part is a list of its own. I reverse that with the loop everybody knows. Then I make two connections: before to the old last node, and the old first node to after."

> "For `left = 1` there is no node before the part, so I put a dummy node in front of the list."

#### Intuition

After the reversal, the part's old last node comes first and its old first node comes last. So the two border connections use the same four nodes with `first` and `last` in exchanged roles.

A **dummy node** is an extra node in front of the list. Position 1 then has a node before it like every other position. And `dummy.next` is always the first node of the list, even if that node changes. (See [[a4-singly-linked-lists|Singly Linked Lists]].)

In the drawings, a name starts right under the node it refers to. If a state needs two lines, the same number in both lines is the same node.

```text
found       1 -> 2 -> 3 -> 4 -> 5 -> null
            before         last
                 first          after

cut         1 -> 2 -> 3 -> 4 -> null   5 -> null
            before         last        after
                 first

reversed    4 -> 3 -> 2 -> null   5 -> null
            last      first       after
            1 -> 2
            before

connect 1   1 -> 4 -> 3 -> 2 -> null   5 -> null
            before         first       after
                 last

connect 2   1 -> 4 -> 3 -> 2 -> 5 -> null
            before         first
                 last           after
```

Look at the third picture. Node 1 still points at node 2, which now sits at the end of the reversed part. And node 5 hangs in the air: only the variable `after` still knows it. The two connections repair exactly these two places.

#### Algorithm

1. Create `dummy` in front of `head`. Walk `left − 1` steps from it to find `before`.
2. `first = before.next`. Walk `right − left` steps from it to find `last`. `after = last.next`.
3. Cut: `last.next = null`.
4. Reverse the list that starts at `first`.
5. Connect: `before.next = last` and `first.next = after`.
6. Return `dummy.next`.

#### Why it is correct

- **The right nodes are found.** The dummy is at position 0. So `left − 1` steps lead to position `left − 1`, and `right − left` steps from position `left` lead to position `right`.
- **The reversal touches only the part,** because after the cut the part ends with `null`.
- **The order is right:** first everything up to `before`, then the reversed part from `last` to `first`, then everything from `after` on. Those are all the nodes, each one once.
- **Nothing is lost,** because `before`, `first`, `last` and `after` were saved before any link changed.

If `right = n`, `after` is `null`, and `first.next = null` ends the list. If `left = right`, `first` and `last` are the same node: it is cut out and put back at the same place.

#### Dry run

`left = 2`, `right = 4`. The search finds `before` = 1, `first` = 2, `last` = 4, `after` = 5. The cut sets `4 -> null`. Then the loop in `reverse` runs:

| Turn | Link turned | prev after | curr after |
|---|---|---|---|
| 1 | `2 -> null` | 2 | 3 |
| 2 | `3 -> 2` | 3 | 4 |
| 3 | `4 -> 3` | 4 | null |

And the two connections:

| Step | Link that is set | List from the dummy on |
|---|---|---|
| `before.next = last` | `1 -> 4` | `1 -> 4 -> 3 -> 2 -> null` |
| `first.next = after` | `2 -> 5` | `1 -> 4 -> 3 -> 2 -> 5 -> null` |

#### Java code

```java title="Approach 3: cut out, reverse, connect again"
class Solution {
    public ListNode reverseBetween(ListNode head, int left, int right) {
        ListNode dummy = new ListNode(0, head);       // so that position 1 has a node before it
        ListNode before = dummy;
        for (int i = 1; i < left; i++) {
            before = before.next;
        }
        ListNode first = before.next;                 // first node of the segment
        ListNode last = first;
        for (int i = left; i < right; i++) {
            last = last.next;
        }
        ListNode after = last.next;                   // first node behind the segment, or null

        last.next = null;                             // cut: the segment is a list of its own
        reverse(first);
        before.next = last;                           // the old last node comes first now
        first.next = after;                           // the old first node comes last now
        return dummy.next;
    }

    /** Reverses a whole list and returns its new first node. */
    private static ListNode reverse(ListNode head) {
        ListNode prev = null;
        ListNode curr = head;
        while (curr != null) {
            ListNode next = curr.next;
            curr.next = prev;
            prev = curr;
            curr = next;
        }
        return prev;
    }
}
```

`reverse` returns the new first node, but we do not need the result: it is `last`, which we already have.

#### Time complexity

**O(right)**, which is O(n) in the worst case. The search takes `right − 1` steps, plus one from the dummy to the first node, and the reversal visits the part a second time, `right − left + 1` nodes. In the worst case, `left = 1` and `right = n = 500`, that is about 1000 steps. Nodes behind position `right + 1` are never visited.

#### Space complexity

**O(1) auxiliary space**: the dummy and a handful of references.

#### The bridge to the next approach

> "Constant memory, linear time. In terms of order there's nothing left to win. But the follow-up asks for one pass, and I visit the part twice: once to find its end, and once to reverse it. Why do I need the end first? Only for the cut and for the connection."

> "What if I never disconnect anything? Then I don't have to connect anything again. Look at the result: node 2 stays the last one of the part, and first 3 and then 4 have been put in front of it. So I can leave node 2 where it is, and bring the nodes behind it to the front, one at a time. After each move the list is complete."

### Approach 4: Bring each node to the front, in one pass (recommended)

#### What I say out loud

> "I walk to `before`, the node in front of the part. `first` is the node behind it, and that one stays put. It slides to the end on its own, because everything else moves in front of it. Then `right − left` times: take the node right behind `first`, unlink it, and insert it right behind `before`. That's three assignments per move, and the list stays in one piece after every move."

#### Intuition

Think of a stack of three books on a table, 2 on top, then 3, then 4. Take the book under number 2 and put it on top: 3, 2, 4. Again take the book under number 2 and put it on top: 4, 3, 2. The stack is reversed, and you never had to move book 2.

This is called **head insertion**: each node is inserted at the head of the part. The lesson [[a4-reversal|Linked List Reversal]] uses it too.

```text
start          1 -> 2 -> 3 -> 4 -> 5 -> null
               before
                    first

after move 1   1 -> 3 -> 2 -> 4 -> 5 -> null
               before    first
                    moving

after move 2   1 -> 4 -> 3 -> 2 -> 5 -> null
               before         first
                    moving
```

Notice that `before` and `first` name the same nodes all the time. Only the nodes between them become more. And `first` always points at the rest of the list, so nothing has to be saved separately.

Now the second move in slow motion. It is more instructive than the first one, because the part's front is no longer `first`:

```text
before it     1 -> 3 -> 2 -> 4 -> 5 -> null
              before    first

1. take out   1 -> 3 -> 2 -> 5 -> null
              before    first
              4 -> 5
              moving

2. point      4 -> 3 -> 2 -> 5 -> null
              moving    first
              1 -> 3
              before

3. insert     1 -> 4 -> 3 -> 2 -> 5 -> null
              before         first
                   moving
```

In step 2, node 4 has to point at node 3, the part's current front. That is `before.next`, and not `first`. Mixing the two up loses node 3.

#### Algorithm

1. Create `dummy` in front of `head`. Walk `left − 1` steps from it to find `before`.
2. `first = before.next`.
3. Repeat `right − left` times:
   - `moving = first.next`;
   - `first.next = moving.next` (take it out);
   - `moving.next = before.next` (it points at the part's front);
   - `before.next = moving` (it becomes the front).
4. Return `dummy.next`.

#### Why it is correct

**The invariant** (true before every round of the loop): after m moves, the list is complete and reads as follows. First the nodes up to `before`, unchanged. Then the part's first m + 1 nodes in reverse order, ending with `first`. Then all other nodes in their original order.

- **At the start,** m = 0. The part's first node alone is its own reversal, and the list is untouched.
- **Each move keeps it true.** The node behind `first` is the next one in the original order. It goes to the front of the reversed nodes, where the reversed order wants it. `first` takes over its link to the rest, so nothing is cut off.
- **At the end,** m = `right − left`, so `right − left + 1` nodes are reversed. That is the whole part.

`moving` is never `null`: before move number m + 1, `first` stands at position `left + m`, which is smaller than `right`, so there is a node behind it.

**The 20-second version to say to the interviewer:**

> "`first` starts as the part's first node and never moves by itself. Each round takes the node behind it and inserts it right after `before`. So after m rounds, the first m + 1 nodes of the part are reversed, and the list is still connected. After `right − left` rounds the whole part is reversed. The dummy covers the case where the part starts at the head."

#### Dry run

`left = 2`, `right = 4`: `before` is node 1, `first` is node 2, and there are two moves.

| i | moving | 1. `first.next` | 2. `moving.next` | 3. `before.next` | List afterwards |
|---|---|---|---|---|---|
| start | – | – | – | – | `1 -> 2 -> 3 -> 4 -> 5 -> null` |
| 2 | 3 | `2 -> 4` | `3 -> 2` | `1 -> 3` | `1 -> 3 -> 2 -> 4 -> 5 -> null` |
| 3 | 4 | `2 -> 5` | `4 -> 3` | `1 -> 4` | `1 -> 4 -> 3 -> 2 -> 5 -> null` |

i reaches 4, which is `right`, so the loop stops. Return `dummy.next`, node 1.

#### Java code

```java title="Approach 4: head insertion in one pass (recommended)"
class Solution {
    public ListNode reverseBetween(ListNode head, int left, int right) {
        ListNode dummy = new ListNode(0, head);       // so that position 1 has a node before it
        ListNode before = dummy;
        for (int i = 1; i < left; i++) {
            before = before.next;
        }
        ListNode first = before.next;                 // stays put, and ends up last in the segment
        for (int i = left; i < right; i++) {
            ListNode moving = first.next;             // the node to bring to the front
            first.next = moving.next;                 // 1. take it out
            moving.next = before.next;                // 2. it points at the segment's front
            before.next = moving;                     // 3. it becomes the segment's front
        }
        return dummy.next;
    }
}
```

You will also see this code with the names `prev`, `curr` and `next` for `before`, `first` and `moving`. On these pages, `prev` and `curr` are the two references that move along while links are turned around. Here neither of them moves, so I give them names that say what they are.

#### Time complexity

**O(right)**, which is O(n) in the worst case: `left − 1` steps to reach `before`, then `right − left` moves with four assignments each. Together that is `right − 1` rounds, at most 499 here. Each node is visited once, so this is the one pass that the follow-up asks for.

#### Space complexity

**O(1) auxiliary space**: one dummy node and three references.

#### The bridge to the next approach

> "That's my answer. There is one more way to do it in a single pass, and it's worth knowing, because it uses the loop from the basic problem without any change to its body. Approach 3 needed the part's end only for the cut. If I count the turns instead, I know when to stop without a cut."

### Alternative: turn the links in place, then connect both ends

This has the same cost as Approach 4. Pick it if the `prev`/`curr` loop is the one you can write without thinking, or if you will need to reverse groups next: [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]] builds on it.

#### What I say out loud

> "I walk to `before`. Then I run the ordinary reversal loop, but for exactly `right − left + 1` nodes. When it stops, `prev` is the part's old last node, and `curr` is the node behind the part. Those are the two nodes I need for the connections."

#### Intuition

The ordinary loop ends with `prev` on the last node it turned and `curr` on the first one it did not turn. In the basic problem, `curr` is `null` at that point. Here it is the rest of the list. So the loop finds `last` and `after` as a side effect.

```text
turn 1      1 -> 2   3 -> 4 -> 5 -> null
            before   curr
                 prev
            (2 -> null)

turn 2      1 -> 2 <- 3   4 -> 5 -> null
            before    prev
                          curr
            (2 -> null)

turn 3      1 -> 2 <- 3 <- 4   5 -> null
            before         prev
                 first         curr
            (2 -> null)

connect 1   1 -> 4 -> 3 -> 2 -> null   5 -> null
            before         first       curr
                 prev

connect 2   1 -> 4 -> 3 -> 2 -> 5 -> null
            before         first
                 prev           curr
```

After turn 3, node 1 and node 3 both point at node 2, and nothing points at node 4. Without `prev` it would be lost.

#### Algorithm

1. Find `before` as in Approach 4. `first = before.next`.
2. `prev = null`, `curr = first`.
3. Repeat `right − left + 1` times: save `curr.next`, point `curr.next` at `prev`, move `prev` and `curr` forward.
4. `before.next = prev` and `first.next = curr`.
5. Return `dummy.next`.

#### Why it is correct

The loop is the one from [[nc-reverse-linked-list|Reverse Linked List]], so after `right − left + 1` rounds `prev` leads through the part in reverse order, down to `first`. `curr` leads through everything behind the part, unchanged. Step 4 puts the three pieces together in the required order: up to `before`, the reversed part, the rest.

#### Dry run

`left = 2`, `right = 4`, so three turns.

| i | Link turned | prev after | curr after |
|---|---|---|---|
| 2 | `2 -> null` | 2 | 3 |
| 3 | `3 -> 2` | 3 | 4 |
| 4 | `4 -> 3` | 4 | 5 |
| connect 1 | `1 -> 4` | 4 | 5 |
| connect 2 | `2 -> 5` | 4 | 5 |

Result: `1 -> 4 -> 3 -> 2 -> 5 -> null`.

#### Java code

```java title="Alternative: turn the links in place, then connect both ends"
class Solution {
    public ListNode reverseBetween(ListNode head, int left, int right) {
        ListNode dummy = new ListNode(0, head);       // so that position 1 has a node before it
        ListNode before = dummy;
        for (int i = 1; i < left; i++) {
            before = before.next;
        }
        ListNode first = before.next;                 // first node of the segment; will end up last
        ListNode prev = null;
        ListNode curr = first;
        for (int i = left; i <= right; i++) {         // exactly right - left + 1 turns
            ListNode next = curr.next;
            curr.next = prev;
            prev = curr;
            curr = next;
        }
        before.next = prev;                           // prev is the segment's old last node
        first.next = curr;                            // curr is the node behind the segment, or null
        return dummy.next;
    }
}
```

#### Time complexity

**O(right)**, O(n) in the worst case: `left − 1` steps and `right − left + 1` turns, so exactly `right` rounds in total. One pass.

#### Space complexity

**O(1) auxiliary space.**

## 5. Comparison table

n = number of nodes. Nothing is hashed or sorted, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Reverse the values | O(n) | O(n) | O(n) |
| 2. Collect the nodes | O(n) | O(n) | O(n) |
| 3. Cut out, reverse, connect | O(right), two visits of the part | O(n) | O(1) |
| 4. Head insertion | O(right), one pass | O(n) | O(1) |
| Alternative: turn in place, then connect | O(right), one pass | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Reverse the values | No link can break | The nodes do not move; O(n) memory | Only as a first sentence |
| 2. Collect the nodes | Moves real nodes; hard to get wrong | O(n) memory; rewrites every link | As a fallback under stress |
| 3. Cut out, reverse, connect | Uses a method you can test on its own; easy to explain | Four references and two connections; visits the part twice | When clear steps matter more than one pass |
| 4. Head insertion | One pass; the list is whole after every move; nothing to connect at the end | The three assignments need care | The answer |
| Alternative: turn in place, then connect | One pass with the familiar loop | Two connections to remember | If that loop is your habit, or groups come next |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, head insertion. It answers the one-pass follow-up directly, and there is no final connection to forget.

**Is it optimal?** Yes, up to constant factors. Any method has to reach the node at position `right`, and in a singly linked list that takes `right − 1` steps from the head, unless `left = right` and there is nothing to do. The memory is constant.

**When another one is better:** if a tested `reverse` method already exists in the code base, Approach 3 is a good choice in practice. It reads like its own description. "One pass" saves following some links a second time; it does not change the order of growth.

**When to stop:** after Approach 4 is written and traced for a normal case and for `left = 1`. Do not try to combine the walk and the moves into one loop. That saves nothing and hides the idea.

## 7. Interview script: code it and test it

### What I say while coding

> "First the dummy, with `next` set to `head`. If `left` is 1, `before` stays on the dummy."

> "The loop from 1 to `left − 1` moves `before` to position `left − 1`. I count the dummy as position 0."

> "`first` is `before.next`. It won't change again; only its `next` will."

> "Now `right − left` moves. The part has one node more than that, but its first node doesn't need a move."

> "Inside: take `moving` out, point it at the current front, make it the front. The second line has to come before the third, because the third overwrites `before.next`, and the second still needs the old value."

> "I return `dummy.next`, not `head`. If `left` was 1, `head` is no longer the first node."

### Testing out loud

**Normal case:** `[1, 2, 3, 4, 5]`, 2 to 4. `before` = 1, `first` = 2. Move 3: `[1, 3, 2, 4, 5]`. Move 4: `[1, 4, 3, 2, 5]`. Correct.

**`left = 1`:** `[1, 2, 3, 4, 5]`, 1 to 3. `before` is the dummy, `first` = 1. Move 2: `[2, 1, 3, 4, 5]`. Move 3: `[3, 2, 1, 4, 5]`. The dummy now points at node 3, and that is what I return. Correct.

**`right = n`:** `[1, 2, 3, 4, 5]`, 3 to 5. `before` = 2, `first` = 3. Move 4: `[1, 2, 4, 3, 5]`. For the next move, `moving` is 5 and `moving.next` is `null`, so `3.next` becomes `null`. Result `[1, 2, 5, 4, 3]`, and it ends properly. Correct.

**The whole list:** `[1, 2, 3]`, 1 to 3. `before` is the dummy, `first` = 1. Move 2: `[2, 1, 3]`. Move 3: `[3, 2, 1]`. Correct.

**`left = right`:** `[1, 2, 3]`, 2 to 2. `before` = 1, `first` = 2, and the loop runs zero times. The list is unchanged. Correct.

**One node:** `[5]`, 1 to 1. `before` is the dummy, `first` = 5, no moves. Return node 5. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Positions from 1, `right` included, nodes or values, may the first node change? |
| Example by hand | 2–3 min | Before and after, with every changed link marked |
| Simple ideas | 3–4 min | Nodes in an array, O(n) memory; then cut, reverse, connect |
| Derive the one-pass version | 5–6 min | Draw the list after each move |
| Code | 5–6 min | Dummy, walk, moves, return |
| Trace | 5 min | The normal case, `left = 1`, `right = n`, `left = right` |
| Challenges and follow-ups | the rest, about 15 min | Why the dummy, why this order of lines, groups of k |

**Where the time should go:** the drawings. Draw the list as it is after every single assignment of one move. Two minutes there save ten minutes of searching for a lost node.

**If you get stuck:**

1. Fall back on what you know. Can you reverse a whole list? Then code Approach 3 with a separate `reverse` method. It is a full solution with O(1) memory.
2. If the borders confuse you, name the four nodes in your drawing: before, first, last, after. Then write which one must point at which in the end.
3. If `left = 1` breaks your code, do not add an `if`. Add the dummy node.
4. For the one-pass idea, look at your example after the reversal and ask which node of the part did not have to be touched first.

## 9. Interviewer challenges

### About the code

#### What is the dummy node for? Can you do without it?

**What they are testing:** whether the dummy is a tool you understand or a habit.

**How to reason:** find the lines that need a node before the part, and the line that returns the head.

**What I say:** "Two lines need it. Each move writes `before.next`, so there has to be a `before`, even if the part starts at position 1. And I return `dummy.next`, which is the right first node whether it changed or not. Without the dummy I would need a separate branch for `left = 1`, and I'd have to track the new head there."

**Nuance:** if you leave the dummy out and start `before` at `head`, the usual example still works. But `[1, 2, 3, 4, 5]` with 1 to 3 returns `[1, 4, 3, 2, 5]`: the wrong part is reversed. A test with `left = 1` is a must.

#### Why does `moving.next` get `before.next` and not `first`?

**What they are testing:** whether you know what each reference means after the first move.

**How to reason:** compare the two after one move. In the list 1, 3, 2, 4, 5, `before.next` is node 3 and `first` is node 2.

**What I say:** "The moved node goes to the front of the part, so it must point at the node that is the front now. That's `before.next`. In the first move that happens to be `first`. From the second move on it's a different node. With `first` I would skip everything that I already moved."

**Nuance:** with that bug, a part of two nodes still comes out right, because there is only one move. The example with 2 to 4 returns `[1, 4, 2, 5]`; node 3 is gone.

#### Is your solution really one pass? And does it matter?

**What they are testing:** whether you can count visits, and whether you know what they are worth.

**How to reason:** count how often the code follows a link into a new node.

**What I say:** "Yes. I walk to `before` in `left − 1` steps, and then each move handles one new node. No node is visited a second time. Approach 3 visits the part twice. But both are O(n) time and O(1) memory, so the difference is a constant factor. One pass really matters when the data can be read only once, for example from a stream."

**Nuance:** "one pass" is not a complexity class. A single pass that does twice the work per node costs about as much as two light passes.

### About the approach

#### Why not reverse the values? It would be much simpler.

**What they are testing:** whether you see a difference between a list of values and a list of nodes.

**How to reason:** ask who else could hold a reference to a node, and how large a node's contents could be.

**What I say:** "It would print the same list. But then a node changes its identity: other code that holds the node with value 2 suddenly sees a 4. And if the nodes carry large records, moving one reference is cheaper than copying a record. You also asked me to move the nodes."

**Nuance:** if neither of these matters, exchanging values is a reasonable engineering choice. Say that it depends, and on what.

## 10. Follow-up questions the interviewer might ask

**"Reverse every group of k nodes."**
Repeat the partial reversal group by group. Before each group, count whether k nodes are left. O(n) time, O(1) memory. See [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]].

**"Can you write it recursively?"**
Yes. While `left > 1`, set `head.next` to the result of the call for `head.next` with `left − 1` and `right − 1`. When `left` is 1, reverse the first `right` nodes recursively and remember the node behind them, so that `head` can be connected to it. O(right) time, and O(right) memory on the call stack, up to 500 calls here.

**"What if `right` can be larger than the length of the list?"**
Agree first on what should happen. If the part should then run to the end of the list, add `first.next != null` to the condition of the move loop, and stop the first walk if the list ends before `left`. Same complexity.

**"I give you many ranges, one after the other."**
Each range costs O(right), so q ranges cost O(q · n) in total, with O(1) memory. If q and n are both large, the list is the wrong structure. A balanced tree over the positions that stores a "reversed" mark in its nodes handles each range in O(log n) expected time, for example a treap (a search tree balanced by random priorities), with O(n) memory.

**"What if the list is doubly linked and I give you the two border nodes directly?"**
You save the walk to `left`. Inside the part, each node's two references still have to be exchanged, so the time is O(right − left + 1), with O(1) memory. Then connect both borders in both directions.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reversing the part and forgetting the borders.** The inside is the familiar problem. The two links across the borders are the new one.
- **Treating `left = 1` as an afterthought.** It changes the first node of the list, so it affects what you return, not only how you walk.
- **Counting nodes instead of moves.** The part has `right − left + 1` nodes, but head insertion needs `right − left` moves. The in-place version turns `right − left + 1` links. Decide which one you are writing.

### Implementation mistakes

Every result below comes from running the mistake on `[1, 2, 3, 4, 5]` with 2 to 4, unless another range is named.

> [!MISTAKE] Returning `head`
> With 1 to 3, returning `head` instead of `dummy.next` gives `[1, 4, 5]`. The old first node now stands in the middle of the list, and everything in front of it is missing. With 2 to 4 the result is right, so the usual example does not show the bug.

> [!MISTAKE] Exchanging the second and the third assignment
> With `before.next = moving` above `moving.next = before.next`, the moved node points at itself. The result is 1, 4, 4, 4, … without end.

- **One move too many** (`i <= right`): the result is `[1, 5, 4, 3, 2]`. If the part ends at the last node, there is nothing left to move, and the code throws a `NullPointerException`.
- **One step too far before the part** (`i = 0; i < left`): positions 3 to 5 are reversed instead, `[1, 2, 5, 4, 3]`.
- **In Approach 3, forgetting the cut:** `reverse` runs on to the end of the list. The result goes 1, 4, 3, 2, 5, 4, 3, 2, 5, … in a circle.
- **In Approach 3, forgetting `first.next = after`,** or reading `last.next` only after the cut: the rest of the list is missing, `[1, 4, 3, 2]`.
- **In Approach 2, forgetting the last `null`:** the example is still right, since node 5 stays last. With 2 to 5, the nodes 3 and 2 point at each other at the end, and the list never stops.

## 12. Pattern recognition

**The pattern:** partial reversal of a linked list. Hold the node before the part, change the links inside, and make sure that both borders are connected. A dummy node covers the case where the head changes.

**Signals in the problem statement:**

- "From position … to position …" in a linked list.
- The first node of the result may be a different one: think of a dummy node.
- "In one pass" or "O(1) extra memory", which rules out an array of nodes.

**Related problems in this list:**

- [[nc-reverse-linked-list|Reverse Linked List]]: the basic loop, without borders. Do it first.
- [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]]: many parts, one after the other.
- [[nc-reorder-list|Reorder List]]: cut a list in two, reverse one half, and put the halves together.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End]]: again a dummy, and a walk to the node before the place that changes.

**Takeaway:** when you change a part of a list, name the nodes at its borders before you touch a link. If the first node can change, start with a dummy.

## 13. 60-second revision card

**Key insight:** leave the part's first node where it is, and bring each node behind it to the front of the part. The list is whole after every move.

**Invariant:** after m moves, the part's first m + 1 nodes are reversed, they start at `before.next` and end at `first`, and `first.next` is the untouched rest.

**Complexity:** O(right) time, at most O(n), in one pass. O(1) memory.

**Code skeleton:**

```java title="Reverse Linked List II with head insertion" fragment="public ListNode reverseBetween(ListNode head, int left, int right)"
ListNode dummy = new ListNode(0, head), before = dummy;
for (int i = 1; i < left; i++) before = before.next;
ListNode first = before.next;
for (int i = left; i < right; i++) {
    ListNode moving = first.next;
    first.next = moving.next;        // take it out
    moving.next = before.next;       // point at the current front
    before.next = moving;            // become the front
}
return dummy.next;
```

**Main traps:**

- Use the dummy, and return `dummy.next`.
- `right − left` moves, not one more.
- `moving.next = before.next`, not `first`.
- Test `left = 1`, `right = n` and `left = right`.

**What to say in one breath:** "With a dummy in front, I walk to the node before the part. The part's first node stays, and `right − left` times I take the node behind it and insert it at the part's front. The list stays connected the whole time, so there is nothing to repair at the end. One pass, O(1) memory, and `left = 1` needs no special case."
