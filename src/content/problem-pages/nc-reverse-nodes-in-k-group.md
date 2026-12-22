---
problemId: nc-reverse-nodes-in-k-group
title: Reverse Nodes In K Group
source: neetcode
sourceUrl: https://leetcode.com/problems/reverse-nodes-in-k-group/
difficulty: hard
patterns: [linked-list]
relatedLessons: [a4-reversal, a4-singly-linked-lists, a1-recursion, a5-stack, a14-clean-coding]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get `head`, the first node of a singly linked list, and a number k. Split the list from the front into groups of k consecutive nodes. Reverse the order of the nodes inside each group. The groups themselves stay in their order. If fewer than k nodes are left at the end, those nodes stay exactly as they are. Return the first node of the resulting list.

You may not change the values in the nodes. Only the nodes themselves may change places.

**Example 1**

- Input: `head = [1, 2, 3, 4, 5]`, `k = 2`
- Output: `[2, 1, 4, 3, 5]`
- Why: the groups are 1, 2 and 3, 4. Each one is reversed. Node 5 is alone, so it is not a full group and stays.

**Example 2**

- Input: `head = [1, 2, 3, 4, 5]`, `k = 3`
- Output: `[3, 2, 1, 4, 5]`
- Why: 1, 2, 3 is a full group. Only two nodes are left after it, so 4 and 5 keep their order.

**What the problem statement guarantees**

- The list has n nodes, with 1 ≤ k ≤ n ≤ 5000.
- Every value lies between 0 and 1000.

The statement also asks a follow-up question: can you solve it with O(1) extra memory?

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. No single step is new if you have reversed a list before. The difficulty is to keep several references right at the same time, over many groups. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Draw Example 1 before and after. Mark the arrows that lead from one group to the next.
3. Say how you find out that the last group is too short, and at which moment you find out.
4. Write the code. Then trace it on both examples, on a list with no leftover nodes, and with k = 1.

> [!HINT] Hint 1: a small nudge
> Before you change any arrow in a group, you must know whether the group is complete. What does that cost, and what else do you learn on the way?

> [!HINT] Hint 2: the kind of tool you need
> You can already reverse one stretch of a list. So write a loop over the groups, and for each group: count, reverse, connect. An extra node in front of the list makes the first group look like all the others.

> [!HINT] Hint 3: almost the whole plan
> Remember the last node of the finished part. From there walk k steps to find the group's last node. If the list ends earlier, you are done. Save the node after the group. Turn the group's arrows around, and let the group's first node point at that saved node instead of at nothing. Then connect the finished part to the group's old last node. The group's old first node is now the last node of the finished part.

**Check yourself before revealing the walkthrough**

- [ ] My code returns `[3, 2, 1, 4, 5]` for Example 2, so a short group stays untouched
- [ ] It works when the last group is exactly full
- [ ] It works for k = 1 and for k = n
- [ ] I can say how much extra memory my version needs, including the call stack

## 3. Interview script: understand the problem (≈4 min)

**Me:** I cut the list into groups of k nodes, starting at the front, and reverse each group. What happens to the nodes at the end, if they don't fill a group?

**Interviewer:** They stay in their original order.

**Me:** So with five nodes and k = 3, I get 3, 2, 1, 4, 5. That means I can't start to reverse a group before I know that it is full.

**Interviewer:** Or you'd have to undo it. Right.

**Me:** May I exchange values between the nodes?

**Interviewer:** No. The values must not change. Only the nodes may move.

**Me:** Then I change `next` references only. Is k always between 1 and the length of the list?

**Interviewer:** Yes, and the list has at least one node, at most 5000.

**Me:** With k = 1 nothing changes. I don't want a special case for it, but I'll test it. How much extra memory may I use?

**Interviewer:** Start with whatever you like. I'd like to end at constant memory.

**Me:** Let me draw Example 1. Before: 1, 2, 3, 4, 5. After: 2, 1, 4, 3, 5. Inside the groups, 2 points at 1 and 4 points at 3. That's plain reversal. Between the groups it gets interesting: node 1 pointed at 2 and must now point at 4. So the last node of one finished group points at the *last* node of the next group. When I finish the first group, that connection isn't known yet.

**Interviewer:** So what will you do about it?

**Me:** Either I fix the connection one group later, or I handle the later groups first. Both should work. I'll start with something simple and come back to that.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 5000 | The list is never empty, and there is at least one full group. At this size, time is not a problem. A recursive solution can make up to about n/k nested calls, 5000 for k = 1. |
| 0 ≤ value ≤ 1000 | The values play no part. They can repeat. |
| The values may not be altered | This rules out exchanging numbers, which would be the first idea. |
| Leftover nodes stay as they are | Count before you reverse. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Groups are counted from the front | The short group, if there is one, is at the end. |
| Extra memory is allowed at first, constant memory is the goal | I can climb step by step: O(n), then O(k) or O(n/k), then O(1). |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The list ends with `null` and has no cycle | Otherwise there would be no last group. |
| I may change the list I was given | The statement says that nodes may be changed. I say it anyway, since the caller's `head` is no longer the first node afterwards. |
| One extra helper node is fine | It is constant memory. |

### Edge cases I will keep in mind

- Leftover nodes at the end: they must not be touched.
- No leftover: the last group is exactly full, and its new last node must point at `null`.
- k = n: one group, the whole list.
- k = 1: every group has one node, so the list stays the same.
- One node in total.

## 4. Think out loud: from first idea to best solution

> "The very first idea is to exchange values, and the statement forbids it. So I put the nodes in an array, arrange them there, and link them again: O(n) memory. Then I see that I only work on one group at a time, so k nodes in memory are enough. Recursion solves the connection between the groups nicely, but costs stack space. At the end I do the same with a loop and a few references: O(1)."

### Approach 1: Reverse the values group by group (breaks the rules)

This rung changes the values of the nodes, which the statement forbids. It is here because it is the first thing many people think of, and because its index work returns in Approach 2.

#### What I say out loud

> "If this were an array, I'd go through it in steps of k and reverse each block with two indices. I could copy the values out, do that, and write them back. But you said that the values must not change, so I can't hand this in. I only take the index logic from it."

#### Intuition

In an array, group number g covers the indices g·k to g·k + k − 1. A block is full if its last index still lies inside the array. So the condition `start + k <= n` decides whether a group is reversed.

#### Algorithm

1. Copy all values into `values`.
2. For `start` = 0, k, 2k, … while `start + k <= n`: reverse the block from `start` to `start + k − 1`.
3. Write the values back in order.

#### Why it is correct

As a sequence of numbers, the result is right. Each full block is reversed on its own, and the leftover block is skipped by the loop condition. But the rule "values may not be altered" is broken: the node that held 1 now holds 2.

#### Dry run

`head = [1, 2, 3, 4, 5]`, `k = 2`

| start | start + k ≤ 5? | What happens | values |
|---|---|---|---|
| – | – | copy | `[1, 2, 3, 4, 5]` |
| 0 | 2 ≤ 5, yes | reverse indices 0 to 1 | `[2, 1, 3, 4, 5]` |
| 2 | 4 ≤ 5, yes | reverse indices 2 to 3 | `[2, 1, 4, 3, 5]` |
| 4 | 6 ≤ 5, no | stop; the 5 stays | `[2, 1, 4, 3, 5]` |

#### Java code

```java title="Approach 1: reverse the values group by group (breaks the rules)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode reverseKGroup(ListNode head, int k) {
        List<Integer> values = new ArrayList<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            values.add(curr.val);
        }
        for (int start = 0; start + k <= values.size(); start += k) {   // full groups only
            for (int i = start, j = start + k - 1; i < j; i++, j--) {
                int t = values.get(i);
                values.set(i, values.get(j));
                values.set(j, t);
            }
        }
        overwriteValues(head, values);                // forbidden here: values must not change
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

**O(n)**, where n is the number of nodes. Copying and writing back take n steps each. The inner loop makes ⌊k/2⌋ exchanges for each of the ⌊n/k⌋ full groups, so at most n/2 in total. The two nested loops do not make it O(n·k), because every index belongs to one group only.

#### Space complexity

**O(n) auxiliary space** for the copied values.

#### The bridge to the next approach

> "The index logic is right, and the leftover rule is one loop condition. Only the contents are wrong. If the array holds the nodes instead of their values, the same loops give me the nodes in their final order. Then I link them one after the other, and no value changes."

### Approach 2: Collect all nodes and link them again

#### What I say out loud

> "I collect the nodes in an `ArrayList`, reverse each full block of k entries, and then link every entry to the next one. The last entry points at `null`. The first entry is the new head. That follows the rules and needs O(n) memory."

#### Intuition

The array is a plan of the finished list. In the plan, the connection from one group to the next is no problem at all: it is the step from one index to the next.

#### Algorithm

1. Collect all nodes in `nodes`.
2. Reverse each full block, as in Approach 1.
3. For each i from 0 to n − 2, set `nodes[i].next = nodes[i + 1]`.
4. Set the last entry's `next` to `null` and return `nodes[0]`.

#### Why it is correct

After step 2 the array contains every node once, in the required order. Steps 3 and 4 write every `next` once, following that order. So the list visits exactly these nodes in this order and then ends. The array refers to every node, so none is lost while the links change.

#### Dry run

`k = 2`. After the two block reversals, the array holds the nodes 2, 1, 4, 3, 5. Then the links are set:

```text
i = 0   2 <-> 1   3 -> 4 -> 5 -> null

i = 1   2 -> 1 -> 4 -> 5 -> null
        3 -> 4

i = 2   2 -> 1 -> 4 <-> 3   5 -> null

i = 3   2 -> 1 -> 4 -> 3 -> 5 -> null
```

Look at i = 1. This is the connection between the groups: node 1, the last one of its group, points at node 4. The array knew that node 4 would come next. Without the array, we would have to find that out.

| i | Link that is set | Kind of link |
|---|---|---|
| 0 | `2 -> 1` | inside group 1 |
| 1 | `1 -> 4` | from group 1 to group 2 |
| 2 | `4 -> 3` | inside group 2 |
| 3 | `3 -> 5` | from group 2 to the leftover |
| end | `5 -> null` | the end of the list |

#### Java code

```java title="Approach 2: collect all nodes and link them again"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode reverseKGroup(ListNode head, int k) {
        List<ListNode> nodes = new ArrayList<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            nodes.add(curr);
        }
        for (int start = 0; start + k <= nodes.size(); start += k) {    // full groups only
            for (int i = start, j = start + k - 1; i < j; i++, j--) {
                ListNode t = nodes.get(i);
                nodes.set(i, nodes.get(j));
                nodes.set(j, t);
            }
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

**O(n)**: one walk, at most n/2 exchanges, n link assignments. At n = 5000 that is under 20,000 steps, a tiny part of the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary space**: one reference per node, up to 5000.

#### The bridge to the next approach

> "Correct, and within the rules. Now the memory. I hold all n nodes, but the groups have nothing to do with each other. While I reverse group 1, I don't need group 7. So it should be enough to hold the k nodes of the current group. I always take them from the back, so a stack gives me the right order by itself."

> "The stack answers a second question on the way. If I run out of nodes before it holds k of them, the group is too short, and I haven't changed anything yet."

### Approach 3: A stack for one group at a time

#### What I say out loud

> "I push up to k nodes on a stack. If I get fewer than k, I'm at the leftover, and I stop. Otherwise I pop them, and each popped node is linked behind the finished part. When the stack is empty, I connect the finished part to the rest of the list. Then the next group."

#### Intuition

A [[a5-stack|stack]] returns things in the opposite order. Push the nodes of a group from first to last, and they come out from last to first.

`groupPrev` is the last node of the finished part. Before the first group there is no such node, so I put a **dummy node** in front of the list. It also gives me the return value: `dummy.next` is always the first node. (See [[a4-singly-linked-lists|Singly Linked Lists]].)

#### Algorithm

1. Create `dummy` in front of `head`. `groupPrev = dummy`.
2. Starting at `groupPrev.next`, push nodes until the stack holds k of them or the list ends. `curr` is the node after the pushed ones.
3. If the stack holds fewer than k nodes, return `dummy.next`.
4. While the stack is not empty: pop a node, set `groupPrev.next` to it, and move `groupPrev` to it.
5. Set `groupPrev.next = curr` and go to step 2.

#### Why it is correct

**Invariant** (true before each group): everything from the dummy to `groupPrev` is finished, and `groupPrev.next` leads through the remaining nodes in their original order.

- It holds at the start, since the finished part is empty.
- A full group is popped from last to first and linked behind `groupPrev`, so it is reversed. Step 5 connects the rest, which has not been touched.
- A short group is only pushed, never linked. So its links are the original ones, and `groupPrev` already points at its first node.

#### Dry run

`k = 2`. Here is the first group in pictures. A name starts right under the node it refers to. If a state needs two lines, the same number in both lines is the same node.

```text
pushed 1, 2   dummy -> 1 -> 2 -> 3 -> 4 -> 5 -> null
              groupPrev          curr

popped 2      dummy -> 2 -> 3 -> 4 -> 5 -> null
                       groupPrev
                            curr
              1 -> 2

popped 1      dummy -> 2 <-> 1   3 -> 4 -> 5 -> null
                             groupPrev
                                 curr

connected     dummy -> 2 -> 1 -> 3 -> 4 -> 5 -> null
                            groupPrev
                                 curr
```

After "popped 1", the finished part and the rest are two separate pieces. Nodes 2 and 1 point at each other, and only `curr` knows the way to node 3. The last line of the loop repairs both at once.

| Step | Stack (top first) | groupPrev | curr | Link that is set |
|---|---|---|---|---|
| push group 1 | 2, 1 | dummy | 3 | – |
| pop | 1 | 2 | 3 | `dummy -> 2` |
| pop | empty | 1 | 3 | `2 -> 1` |
| connect | empty | 1 | 3 | `1 -> 3` (for now) |
| push group 2 | 4, 3 | 1 | 5 | – |
| pop | 3 | 4 | 5 | `1 -> 4` |
| pop | empty | 3 | 5 | `4 -> 3` |
| connect | empty | 3 | 5 | `3 -> 5` |
| push the rest | 5 | 3 | null | only 1 node, so return `dummy.next`, node 2 |

Node 1 is connected twice: first to node 3, and one group later to node 4. That is the answer to the question from the interview: connect to the untouched rest for now, and correct it when the next group is ready.

#### Java code

```java title="Approach 3: a stack for one group at a time"
import java.util.ArrayDeque;
import java.util.Deque;

class Solution {
    public ListNode reverseKGroup(ListNode head, int k) {
        ListNode dummy = new ListNode(0, head);
        ListNode groupPrev = dummy;                   // last node of the finished part
        Deque<ListNode> stack = new ArrayDeque<>();   // the nodes of one group
        while (true) {
            ListNode curr = groupPrev.next;
            while (curr != null && stack.size() < k) {
                stack.push(curr);
                curr = curr.next;
            }
            if (stack.size() < k) {
                return dummy.next;                    // short group: its links were never touched
            }
            while (!stack.isEmpty()) {                // last node of the group comes out first
                groupPrev.next = stack.pop();
                groupPrev = groupPrev.next;
            }
            groupPrev.next = curr;                    // hook the untouched rest back on
        }
    }
}
```

#### Time complexity

**O(n)**: every node is pushed once. Nodes of full groups are also popped once. Each push and pop is O(1) on average over all of them.

#### Space complexity

**O(k) auxiliary space**: the stack never holds more than k nodes. That is a real gain when k is small. But k can be as large as n, and then it is O(n) again.

#### The bridge to the next approach

> "O(k) is better, but it isn't constant. Before I attack that, look at the connection that I write twice. I connect group 1 to node 3 and correct it later, because I don't know yet who will be first in group 2. What if I did know? If the rest of the list were already finished, I could connect to it once and for all."

> "And 'the rest of the list, solved' is the same problem on a shorter list. That's recursion. It also lets me drop the stack: inside the group, I can turn the links with `prev` and `curr`, as in [[nc-reverse-linked-list|Reverse Linked List]]."

### Approach 4: Recursion, one call per group

#### What I say out loud

> "I walk k nodes ahead. If the list ends first, the group is short, and I return `head` unchanged. Otherwise I'm on the first node after the group. I call myself for that node and get back the finished rest. Then I reverse my own k nodes, but `prev` doesn't start at `null`. It starts at the finished rest. So my old first node is connected correctly from the beginning."

#### Intuition

In the plain reversal, `prev` starts as `null`, because the old first node has to end the list. Here the old first node has to be followed by the finished rest. So that is what `prev` starts with. The loop itself does not change.

**[[a1-recursion|Recursion]]** means that the method calls itself on a smaller input. Here is what happens for `[1, 2, 3, 4, 5]` with k = 2:

```mermaid title="One call per group: count on the way down, reverse on the way back"
flowchart LR
    A["call 1: nodes 1, 2"] -->|"rest from 3"| B["call 2: nodes 3, 4"]
    B -->|"rest from 5"| C["call 3: only node 5, too short"]
    C -->|"returns 5"| B
    B -->|"returns 4"| A
    A -->|"returns 2"| R["result: 2, 1, 4, 3, 5"]
```

Read it from right to left for the results: the last group is finished first.

#### Algorithm

1. Walk k steps from `head` to `groupNext`. If the list ends before k nodes were passed, return `head`.
2. `prev = reverseKGroup(groupNext, k)`, the finished rest.
3. `curr = head`. While `curr` is not `groupNext`: save `curr.next`, turn the link to `prev`, move both forward.
4. Return `prev`, the group's old last node.

#### Why it is correct

- **Short group:** the statement asks to leave it alone, and the call returns it unchanged. This includes the empty rest, where `groupNext` is `null` at once.
- **Full group:** assume the call for the rest returns the correct list. That call only changes nodes from `groupNext` on. So the links inside our group are still the original ones, and the loop can follow them. It turns k links. The first node then points at the finished rest, and every other node points at its predecessor.
- **It finishes:** each call works on a list that is k ≥ 1 nodes shorter.

The loop condition compares `curr` with the node `groupNext`. That node may have a new neighbour by now, but it is the same object, and node 2 still points at it.

#### Dry run

`k = 2`. All links change on the way back:

```text
back in call 2   1 -> 2 -> 3 -> 4 -> 5 -> null
                           curr      prev
                                     groupNext

node 3 turned    1 -> 2 -> 3 -> 5 -> null
                           prev
                 4 -> 5
                 curr

node 4 turned    1 -> 2 -> 3 -> 5 -> null
                                groupNext
                 4 -> 3
                 prev

back in call 1   1 -> 2 -> 3 -> 5 -> null
                 curr      groupNext
                 4 -> 3
                 prev

node 1 turned    1 -> 4 -> 3 -> 5 -> null
                 prev
                 2 -> 3
                 curr
                      groupNext

node 2 turned    2 -> 1 -> 4 -> 3 -> 5 -> null
                 prev           curr
```

Look at "back in call 1". The finished rest starts at node 4, and nothing of group 1 points there yet. Node 2 still points at node 3, which is the old way. The next step connects node 1 directly to node 4, and it is never corrected again.

| Call | What happens | prev after | curr after |
|---|---|---|---|
| 1 | nodes 1, 2 passed, `groupNext` = 3, call for 3 | – | – |
| 2 | nodes 3, 4 passed, `groupNext` = 5, call for 5 | – | – |
| 3 | node 5 passed, then the list ends: return 5 | – | – |
| 2 | back, `prev` = 5 | 5 | 3 |
| 2 | turn `3 -> 5` | 3 | 4 |
| 2 | turn `4 -> 3`; `curr` is `groupNext`, return 4 | 4 | 5 |
| 1 | back, `prev` = 4 | 4 | 1 |
| 1 | turn `1 -> 4` | 1 | 2 |
| 1 | turn `2 -> 1`; `curr` is `groupNext`, return 2 | 2 | 3 |

#### Java code

```java title="Approach 4: recursion, one call per group"
class Solution {
    public ListNode reverseKGroup(ListNode head, int k) {
        ListNode groupNext = head;                    // will be the first node after this group
        for (int i = 0; i < k; i++) {
            if (groupNext == null) {
                return head;                          // fewer than k nodes: leave them alone
            }
            groupNext = groupNext.next;
        }
        ListNode prev = reverseKGroup(groupNext, k);  // the finished rest of the list
        ListNode curr = head;
        while (curr != groupNext) {                   // turn the k links of this group
            ListNode next = curr.next;
            curr.next = prev;
            prev = curr;
            curr = next;
        }
        return prev;                                  // the group's old last node
    }
}
```

#### Time complexity

**O(n)**: each call walks k nodes to count and k nodes to reverse. There are ⌊n/k⌋ full groups, so that is at most 2n node visits. The last call counts fewer than k more.

#### Space complexity

**O(n/k) auxiliary space on the call stack**: one waiting call per full group. For k = n there is one. For k = 1 there are n of them, so the worst case is O(n).

I tested that worst case, n = 5000 with k = 1, which makes 5001 nested calls. It finishes with the default settings of OpenJDK 17 on my laptop. With the stack limited to 256 KB (`-Xss256k`) it ended with a `StackOverflowError`. The size of the call stack depends on the JVM and its settings, so I would not promise anything for longer lists.

#### The bridge to the next approach

> "Now I have two half solutions. The stack version needs O(k), the recursion O(n/k). What does each one still pay for? The stack is only there to reverse a group, and the recursion showed me how to do that with `prev` and `curr` alone. The nested calls are only there because I wanted the rest to be finished before I connect to it."

> "But Approach 3 didn't need that. It connected to the untouched rest and corrected the link one group later. That costs one extra write per group and no memory. So I take the loop over the groups from Approach 3, and the reversal from Approach 4."

### Approach 5: Loop over the groups with O(1) memory (recommended)

#### What I say out loud

> "`groupPrev` is the last node of the finished part, at first the dummy. From there I walk k steps to `kth`, the last node of the group. If I fall off the list, I'm done, and the leftover is untouched. `groupNext` is the node after the group. I reverse the group with `prev` starting at `groupNext`. So the old first node is connected to the rest right away. Then I connect `groupPrev` to `kth`, and the old first node becomes the new `groupPrev`."

#### Intuition

Each group goes through three steps: **count, turn, connect**. Four references hold the borders:

- `groupPrev`: the last node of the finished part.
- `kth`: the group's last node. It will be its first.
- `groupNext`: the first node after the group.
- `groupPrev.next`: the group's first node. It will be its last.

Here is the first group, step by step:

```text
counted         dummy -> 1 -> 2 -> 3 -> 4 -> 5 -> null
                groupPrev     kth  groupNext
                         curr      prev

node 1 turned   dummy -> 1 -> 3 -> 4 -> 5 -> null
                groupPrev     groupNext
                         prev
                2 -> 3
                curr

node 2 turned   dummy -> 1 -> 3 -> 4 -> 5 -> null
                groupPrev     groupNext
                2 -> 1
                prev

connected       dummy -> 2 -> 1 -> 3 -> 4 -> 5 -> null
                              groupPrev
```

In the third picture the group is already reversed and already connected at its end: 2, 1, 3. Only the dummy still points at node 1. So one more link is needed, `groupPrev.next = kth`, and not two.

The second group starts at `groupPrev` = 1 and does the same:

```text
counted       dummy -> 2 -> 1 -> 3 -> 4 -> 5 -> null
                            groupPrev      groupNext
                                 curr      prev
                                      kth

both turned   dummy -> 2 -> 1 -> 3 -> 5 -> null
                            groupPrev
                                      groupNext
              4 -> 3
              prev

connected     dummy -> 2 -> 1 -> 4 -> 3 -> 5 -> null
                                      groupPrev
```

Here you see the correction. Node 1 pointed at node 3 after the first group. Now it points at node 4, the new first node of group 2.

#### Algorithm

1. Create `dummy` in front of `head`. `groupPrev = dummy`.
2. **Count:** walk k steps from `groupPrev` to `kth`. If the list ends before that, return `dummy.next`.
3. `groupNext = kth.next`.
4. **Turn:** `prev = groupNext`, `curr = groupPrev.next`. While `curr` is not `groupNext`: save `curr.next`, set `curr.next = prev`, move both forward.
5. **Connect:** `groupLast = groupPrev.next`, then `groupPrev.next = kth`, then `groupPrev = groupLast`.
6. Go to step 2.

#### Why it is correct

**Invariant** (true whenever step 2 begins): the list from the dummy to `groupPrev` is finished, and `groupPrev.next` leads through the remaining nodes in their original order.

- **At the start** the finished part is empty, and `dummy.next` is `head`.
- **Counting changes nothing.** If fewer than k nodes remain, the method returns here. The leftover has its original links, and `groupPrev` already points at its first node. That is what the statement wants.
- **Turning is safe.** `groupNext` is saved before the first link changes. The loop visits exactly the k nodes of the group. Afterwards the group reads from `kth` down to its old first node, followed by `groupNext`.
- **Connecting completes the step.** `groupPrev.next = kth` hangs the reversed group behind the finished part. The old first node is the last one of the longer finished part, and its `next` is `groupNext`, the untouched rest. So the invariant holds again.
- **It finishes:** each round moves k ≥ 1 nodes to the finished part.

**The 20-second version to say to the interviewer:**

> "Everything up to `groupPrev` is finished, and everything behind it is untouched. I walk k nodes ahead. If there aren't that many, I return, and the leftover was never changed. Otherwise I reverse the group in place, with `prev` starting at the node after the group, so its end is already connected. Then I hook its new first node behind `groupPrev` and move on. Each node is counted once and turned once. That's O(n) time and O(1) memory."

#### Dry run

`head = [1, 2, 3, 4, 5]`, `k = 2`

| Step | groupPrev | kth | groupNext | prev | curr | Link that is set |
|---|---|---|---|---|---|---|
| count group 1 | dummy | 2 | 3 | 3 | 1 | – |
| turn | dummy | 2 | 3 | 1 | 2 | `1 -> 3` |
| turn | dummy | 2 | 3 | 2 | 3 | `2 -> 1`; `curr` is `groupNext`, stop |
| connect | 1 | 2 | 3 | – | – | `dummy -> 2` |
| count group 2 | 1 | 4 | 5 | 5 | 3 | – |
| turn | 1 | 4 | 5 | 3 | 4 | `3 -> 5` |
| turn | 1 | 4 | 5 | 4 | 5 | `4 -> 3`; `curr` is `groupNext`, stop |
| connect | 3 | 4 | 5 | – | – | `1 -> 4` |
| count group 3 | 3 | null | – | – | – | too short, return `dummy.next`, node 2 |

Result: `2 -> 1 -> 4 -> 3 -> 5 -> null`.

#### Java code

```java title="Approach 5: loop over the groups with O(1) memory (recommended)"
class Solution {
    public ListNode reverseKGroup(ListNode head, int k) {
        ListNode dummy = new ListNode(0, head);
        ListNode groupPrev = dummy;                   // last node of the finished part
        while (true) {
            ListNode kth = groupPrev;
            for (int i = 0; i < k && kth != null; i++) {
                kth = kth.next;
            }
            if (kth == null) {
                return dummy.next;                    // fewer than k nodes left: leave them alone
            }
            ListNode groupNext = kth.next;            // first node after the group
            ListNode prev = groupNext;                // the group's new last node must point here
            ListNode curr = groupPrev.next;
            while (curr != groupNext) {
                ListNode next = curr.next;
                curr.next = prev;
                prev = curr;
                curr = next;
            }
            ListNode groupLast = groupPrev.next;      // the old first node, now the group's last
            groupPrev.next = kth;                     // the old last node is the group's first now
            groupPrev = groupLast;
        }
    }
}
```

#### Time complexity

**O(n) in every case**, although there are loops inside a loop. For each full group, counting takes k steps and turning takes k steps. With ⌊n/k⌋ full groups that is at most 2n steps. The last, unsuccessful count takes at most k more, and it only passes leftover nodes and the end of the list. So each node is visited at most twice: about 10,000 steps at n = 5000.

#### Space complexity

**O(1) auxiliary space**: one dummy node and a fixed number of references, whatever n and k are.

## 5. Comparison table

n = number of nodes, k = group size. Nothing is hashed or sorted, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Reverse the values (breaks the rules) | O(n) | O(n) | O(n) |
| 2. Collect all nodes | O(n) | O(n) | O(n) |
| 3. Stack for one group | O(n) | O(n) | O(k) |
| 4. Recursion per group | O(n) | O(n) | O(n/k) call stack |
| 5. Loop over the groups | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Reverse the values (breaks the rules) | Pure index work | Forbidden by the statement | Never; mention it in one sentence |
| 2. Collect all nodes | The connections between groups come for free | O(n) memory | As a safe first version |
| 3. Stack for one group | Little memory for small k; a short group is noticed before any change | O(k) memory, up to O(n) | If you want a correct answer quickly and will improve it |
| 4. Recursion per group | Shortest code; every link is written once | Up to n + 1 nested calls for k = 1 | When the interviewer accepts stack space |
| 5. Loop over the groups | O(1) memory; no limit on the length | Most references to keep in mind | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 5. It is the one that satisfies the follow-up. On the way there, say Approach 2 in one or two sentences, so that the interviewer hears a correct baseline early.

**Is it optimal?** Yes. For k ≥ 2, every node in a full group ends up with a different `next`, and there are ⌊n/k⌋ · k ≥ n/2 such nodes. So any method that moves nodes needs time of order n. And the memory is constant.

The two visits per node cannot matter for the order of growth. They come from the leftover rule: you have to know that a group is full before you change it, or you must be ready to undo the change.

**When another one is better:** if the code must be easy to maintain and k is small, the stack version is a fair choice. The recursive version is fine when n/k is known to be small.

**When to stop:** after Approach 5 is written and traced with a leftover, without one, and with k = 1. Do not merge counting and turning into one walk. It saves one visit per node, and in return you must reverse the last short group a second time.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with a dummy in front of the list, so the first group has a node before it like every other group. `groupPrev` starts there."

> "The outer loop is `while (true)`, because the exit is in the middle: after counting."

> "I count from `groupPrev`, not from the group's first node. So after k steps I'm on the group's last node. The check for `null` is in the loop condition, so I never walk past the end."

> "`groupNext` I save now, before any link changes."

> "`prev` starts at `groupNext`, not at `null`. That's the one difference from the plain reversal. And the loop runs until `curr` reaches `groupNext`."

> "Now `groupPrev.next` still refers to the group's old first node. I save it as `groupLast` before I overwrite that link. Then I connect and move on."

If the method gets long for your taste, move the counting into a small helper, as [[a14-clean-coding|Clean Coding]] suggests. The logic does not change.

### Testing out loud

**Normal case with a leftover:** `[1, 2, 3, 4, 5]`, k = 2. Group 1: `[2, 1, 3, 4, 5]`, `groupPrev` = 1. Group 2: `[2, 1, 4, 3, 5]`, `groupPrev` = 3. Counting from 3 passes node 5 and then falls off the list, so `kth` is `null`. Return node 2. Correct.

**A longer leftover:** `[1, 2, 3, 4, 5]`, k = 3. Group 1: `kth` = 3, `groupNext` = 4. After turning: 3, 2, 1, 4, 5, and `groupPrev` = 1. Counting passes 4 and 5 and ends at `null`. Return node 3: `[3, 2, 1, 4, 5]`. Nodes 4 and 5 were never changed. Correct.

**No leftover:** `[1, 2, 3, 4]`, k = 2. Group 2 has `kth` = 4 and `groupNext` = `null`. So `prev` starts at `null`, and node 3 ends the list. `groupPrev` = 3, the next count finds `null` at once. Result `[2, 1, 4, 3]`. Correct.

**k = n:** `[1, 2, 3]`, k = 3. One group with `groupNext` = `null`. It behaves like a plain reversal: `[3, 2, 1]`. Correct.

**k = 1:** `[1, 2, 3]`. Each group is one node. `kth` is that node, `prev` starts at the node after it, and turning writes the link that was there before. `groupPrev` moves to 1, 2, 3. Result `[1, 2, 3]`. Correct, with no special case.

**One node:** `[7]`, k = 1. One group, `7.next` is set to `null` again. Return node 7. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3–4 min | Leftover rule, values fixed, range of k, memory goal |
| Example by hand | 3 min | Before and after for k = 2, with the links between the groups marked |
| Baseline | 2–3 min | Collect the nodes, O(n) memory, in words |
| Improve | 6–8 min | One group at a time; count first; how to connect the groups |
| Code Approach 5 | 8–10 min | Dummy, count, turn, connect |
| Trace | 6–7 min | k = 2 with a leftover, no leftover, k = 1 |
| Challenges and follow-ups | the rest, about 10 min | Why it is O(n), the recursive version, a changed leftover rule |

**Where the time should go:** the plan for the four border references, before you code. Write them down as a list and say what each one means. Most failed attempts at this problem have a correct reversal and a wrong connection.

**If you get stuck:**

1. **Split the problem.** Write a method that reverses the nodes from one node up to another, and test it alone. Then think only about the loop around it.
2. **If the connections are the problem,** code the recursion. There, the rest is finished before you connect to it, so there is one connection per group.
3. **If you lose track of references,** stop writing. Draw the state after the first group is reversed and before it is connected. Name every node that you still need.
4. **If time runs short,** the stack version is complete and correct. Offer it, name its O(k) memory, and describe how `prev` and `curr` replace the stack.

## 9. Interviewer challenges

### About correctness

#### Why do you start `prev` at `groupNext` instead of `null`?

**What they are testing:** whether you understand the reversal loop well enough to adapt it.

**How to reason:** ask where the first turned link points. It belongs to the group's old first node, which becomes the group's last.

**What I say:** "The first node I turn is the old first node of the group, and it will stand at the group's end. After it comes the rest of the list, which starts at `groupNext`. So its new link should point there. With `null` I would cut off the rest and need another line to connect it again."

**Nuance:** both ways are correct if the second one really has that extra line. Starting at `null` without it returns `[2, 1]` for Example 1. The rest of the list is lost.

#### How do you make sure that the leftover nodes stay as they are?

**What they are testing:** the rule that separates this problem from plain repetition.

**How to reason:** look at the order of the steps. Is any link changed before the count is complete?

**What I say:** "I count k nodes before I change a single link. If the list ends during the count, I return at once. The leftover still has its original links, and the last finished node already points at its first node, because each group is connected to the untouched rest when it's reversed."

**Nuance:** test this with at least two leftover nodes. In Example 1 the leftover is one node, and reversing one node changes nothing. A version that wrongly reverses the leftover returns the right answer there, and `[3, 2, 1, 5, 4]` for Example 2.

#### Why does `groupPrev` move to the old first node and not to `kth`?

**What they are testing:** whether you know which node is where after a reversal.

**How to reason:** the finished part must end at `groupPrev`. Who is last in the reversed group?

**What I say:** "After the reversal, `kth` is the first node of the group, and the old first node is the last one. The next group has to be connected behind the last one. So I save the old first node before I overwrite `groupPrev.next`, and then I move there."

**Nuance:** with `groupPrev = kth`, the next group would start inside the group that is already finished. Example 1 then gives `[2, 3, 4, 5, 1]`.

### About complexity

#### There is a loop inside a loop. Why isn't it O(n·k) or O(n²)?

**What they are testing:** whether you count work or count nesting.

**How to reason:** multiply the number of groups by the cost of a group.

**What I say:** "The outer loop runs once per group, not once per node. That's n divided by k rounds, and each round costs about 2k steps. The k cancels, so it's 2n in total. Another way to see it: each node is counted once and turned once."

**Nuance:** it would be different if each group were searched from the head again. Then group number g would cost g·k steps to reach, and the total would be O(n²/k).

#### The recursive version is shorter. Why don't you use it?

**What they are testing:** whether you count the call stack as memory.

**How to reason:** one waiting call per full group.

**What I say:** "It needs O(n/k) stack space, and you asked for O(1). With k = 1 and 5000 nodes, that's 5001 nested calls. It ran on my machine with default settings, but it failed there with a 256 KB stack. If you don't mind the stack space, I like it: every link is written once, and there's nothing to correct."

**Nuance:** the depth depends on n/k, not on n alone. For groups of 100 nodes and 5000 nodes in total it is only 51 calls.

## 10. Follow-up questions the interviewer might ask

**"Reverse the leftover nodes too."**
Drop the count and turn up to k links, stopping early if the list ends. Example 2 then gives `[3, 2, 1, 5, 4]`. Now one visit per node is enough. O(n) time, O(1) memory.

**"Count the groups from the end, so the short group is at the front."**
Count the list first. Skip the first n mod k nodes by moving `groupPrev` that far, and continue as before. For `[1, 2, 3, 4, 5]` and k = 2 the result is `[1, 3, 2, 5, 4]`. O(n) time, O(1) memory.

**"Swap every two neighbours."**
That is k = 2, and this code does it without a change. A shorter special version is possible, because each group has only two links to turn. O(n) time, O(1) memory.

**"Reverse only one group, from position `left` to position `right`."**
Then there is no loop over groups and nothing to count. See [[nc-reverse-linked-list-ii|Reverse Linked List II]]. O(right) time, O(1) memory.

**"The nodes arrive as a stream, and I want the output as early as possible."**
Keep the current group in a stack, as in Approach 3. When it holds k nodes, send them out in reverse. When the stream ends, send the remaining ones in their original order. O(1) time per node on average, O(k) memory. That memory cannot be avoided here: the first node you send out of a group is its last one, so the k − 1 nodes before it have to wait.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reversing first and counting later.** Then a short last group has to be reversed back. Counting first avoids that.
- **Connecting to the wrong end of the next group.** The finished part must point at the next group's old *last* node. When you finish a group, that node is not known yet, so the link is corrected one group later.
- **Calling the recursion O(1) memory,** because it creates no list. There is one waiting call per group.
- **Multiplying nested loops without looking.** The number of groups and the size of a group cancel each other.

### Implementation mistakes

Every result below comes from running the mistake on Example 1 (`[1, 2, 3, 4, 5]`, k = 2), unless another input is named.

> [!MISTAKE] Moving `groupPrev` to the wrong node
> `groupPrev = kth`, or reading `groupPrev.next` only after it was overwritten, gives `[2, 3, 4, 5, 1]`. Save the old first node before the line `groupPrev.next = kth`.

> [!MISTAKE] Turning links until `null`
> `while (curr != null)` instead of `while (curr != groupNext)` reverses the whole rest of the list and creates a cycle. On both examples, the program then never finishes.

- **Starting `prev` at `null`** without connecting the group's end: the result is `[2, 1]`.
- **Forgetting `groupPrev.next = kth`:** the reversed groups are never hooked in. The result is `[1, 3, 5]`.
- **Counting from `groupPrev.next` instead of `groupPrev`:** `kth` is one node too far, so each group has k + 1 nodes. The result is `[3, 2, 1, 4, 5]`, which looks like a correct answer for k = 3.
- **Stopping when `kth.next` is `null`:** Example 1 is still right. But for `[1, 2, 3, 4]` the last full group is skipped, and the result is `[2, 1, 3, 4]`.
- **Returning `head` in the recursive version** instead of `prev`: the result is `[1, 3, 5]`.
- **In the stack version, forgetting `groupPrev.next = curr`:** nodes 2 and 1 keep pointing at each other. The program walks in that circle and never finishes.

## 12. Pattern recognition

**The pattern:** in-place reversal of a linked list, repeated for one block after the other. Hold the last finished node, look ahead before you change anything, reverse the block, connect it, move on.

**Signals in the problem statement:**

- "k at a time", "in groups", "in pairs" on a linked list.
- A special rule for an incomplete block at the end: look ahead first.
- "Values may not be altered" together with "O(1) extra memory": only links, no arrays.

**Related problems in this list:**

- [[nc-reverse-linked-list|Reverse Linked List]]: the loop with `prev`, `curr` and `next` that turns the links.
- [[nc-reverse-linked-list-ii|Reverse Linked List II]]: one block, with a node before it and a node after it.
- [[nc-reorder-list|Reorder List]]: also several steps on one list: split, reverse, weave together.
- [[nc-merge-k-sorted-lists|Merge K Sorted Lists]]: another hard list problem that becomes manageable when you solve the small version first and repeat it.

The lesson [[a4-reversal|Linked List Reversal]] shows all three reversals next to each other.

**Takeaway:** a hard list problem is often an easy one inside a loop. Write down what is true between two rounds: finished up to here, untouched from here on. Then each round only has to restore that sentence.

## 13. 60-second revision card

**Key insight:** count k nodes first. Then reverse the group with `prev` starting at the node after it, so that its end is already connected.

**Invariant:** everything up to `groupPrev` is finished. `groupPrev.next` starts the untouched rest in its original order.

**Complexity:** O(n) time, since each node is counted once and turned once. O(1) memory. Recursion: O(n/k) stack. Stack of nodes: O(k).

**Code skeleton:**

```java title="Reverse Nodes in k-Group: count, turn, connect" fragment="public ListNode reverseKGroup(ListNode head, int k)"
ListNode dummy = new ListNode(0, head), groupPrev = dummy;
while (true) {
    ListNode kth = groupPrev;                                  // count
    for (int i = 0; i < k && kth != null; i++) kth = kth.next;
    if (kth == null) break;
    ListNode groupNext = kth.next, prev = groupNext, curr = groupPrev.next;
    while (curr != groupNext) {                                // turn
        ListNode next = curr.next;
        curr.next = prev;
        prev = curr;
        curr = next;
    }
    ListNode groupLast = groupPrev.next;                       // connect
    groupPrev.next = kth;
    groupPrev = groupLast;
}
return dummy.next;
```

**Main traps:**

- Count before you change a link, and test with at least two leftover nodes.
- `prev` starts at `groupNext`, and the loop stops at `groupNext`, not at `null`.
- Save the old first node before `groupPrev.next = kth`, then move `groupPrev` to it.
- Return `dummy.next`.

**What to say in one breath:** "A dummy in front, and `groupPrev` as the last finished node. I walk k nodes ahead; if they aren't there, I return and the leftover is untouched. Otherwise I reverse the group in place, starting `prev` at the node after it, hook its old last node behind `groupPrev`, and move `groupPrev` to its old first node. Each node is seen at most twice: O(n) time, O(1) space."
