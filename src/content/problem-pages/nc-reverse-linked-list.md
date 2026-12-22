---
problemId: nc-reverse-linked-list
title: Reverse Linked List
source: neetcode
sourceUrl: https://leetcode.com/problems/reverse-linked-list/
difficulty: easy
patterns: [linked-list]
relatedLessons: [a4-reversal, a4-singly-linked-lists, a1-recursion, a5-stack, a14-manual-testing]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get `head`, the first node of a singly linked list. Every node holds a number and a reference `next` to the node behind it. The last node's `next` is `null`. Put the list in the opposite order and return its new first node.

**Example 1**

- Input: `head = [1, 2, 3, 4, 5]`
- Output: `[5, 4, 3, 2, 1]`
- Why: the node that was last now comes first, and the node that was first now comes last.

**Example 2**

- Input: `head = [1, 2]`
- Output: `[2, 1]`
- Why: the two nodes trade places.

**Example 3**

- Input: `head = []`
- Output: `[]`
- Why: an empty list has no nodes, so `head` is `null` and the answer is `null` too.

The square brackets are only a way to write a list down. Your method receives a node, not an array.

**What the problem statement guarantees**

- The list has between 0 and 5000 nodes.
- Every value lies between −5000 and 5000.

The statement also asks, as a follow-up, for two versions: an iterative one and a recursive one.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The finished code is short. The hard part is to change the list without losing a piece of it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Draw four boxes with arrows between them. Do the whole job on paper before you write code.
3. After every change you make on paper, ask: can I still reach every box?
4. Write the code. Then trace it on four nodes, on one node, and on an empty list.

> [!HINT] Hint 1: a small nudge
> Look at one node in the middle of your drawing. Which node does it point at now, and which node must it point at in the end?

> [!HINT] Hint 2: the kind of tool you need
> No node has to move and no value has to change. Only the arrows are wrong. Walk through the list once and turn each arrow around. At each node you need to know the node behind you, because a node does not store that itself.

> [!HINT] Hint 3: almost the whole plan
> Keep three references: the node behind you, the node you stand on, and the node ahead. At each step, first save the node ahead, then point the current node at the one behind, then move both references forward by one. The first node has nobody behind it, so start with `null` there. When you walk off the end, think about which of your references holds the new first node.

**Check yourself before revealing the walkthrough**

- [ ] My code returns the right answer for zero nodes, one node and two nodes
- [ ] The last node of my result points at `null`, so printing it ends
- [ ] I can say which line must come first inside the loop, and what goes wrong otherwise
- [ ] I can say how much extra memory each of my versions needs

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get the first node of a singly linked list, and I return the first node of the same list in reverse order. Is that right?

**Interviewer:** Yes.

**Me:** Should I move the nodes, or may I copy the numbers from node to node? Both would print the same thing.

**Interviewer:** Good question. I want the nodes themselves in the new order. Leave the values where they are.

**Me:** Then only the `next` references change. May I change the list I was given, or do you need the original afterwards?

**Interviewer:** Change it. Nobody needs the old order.

**Me:** Can the list be empty?

**Interviewer:** Yes, `head` can be `null`. There are at most 5000 nodes.

**Me:** And the list really ends? No node points back into it?

**Interviewer:** It ends with `null`.

**Me:** Let me do a small one by hand. The list is 1, 2, 3, 4. Today 1 points at 2, 2 points at 3, 3 points at 4, and 4 points at nothing. In the result, 4 points at 3, 3 at 2, 2 at 1, and 1 at nothing. So every single node gets a new `next`. And each node must point at the one that used to be in front of it, which it doesn't know. That is where the work is.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ number of nodes ≤ 5000 | The list can be empty, so `head.next` is not always safe. Even a slow method would run at this size, so the interview is about clean pointer work and memory, not speed. A recursive version makes up to 5000 nested calls, which I should mention. |
| −5000 ≤ value ≤ 5000 | The values play no part. They can repeat, so I must never use a value to recognise a node. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The nodes must change order, not the values | Copying numbers is only a baseline (Approach 1). LeetCode's statement does not forbid it, so this rule comes from my question. |
| The given list may be changed | I can work in place and create no new nodes. |
| The list ends with `null` | A walk along `next` always stops. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Nobody else reads the list while I change it | In the middle of the work the list is in two pieces. Another reader would see half of it. |
| The caller continues with the node I return | After the call, the old `head` is the last node. Code that still starts from it sees one node only. |

### Edge cases I will keep in mind

- An empty list: return `null`.
- One node: it is already reversed, and its `next` must stay `null`.
- Two nodes: the smallest list where a link really turns around.
- Equal values, such as `[3, 3, 1]`: nothing may depend on the values.

## 4. Think out loud: from first idea to best solution

> "The first idea is to copy the numbers out and write them back in reverse. You asked for the nodes, so next I'd collect the nodes on a stack and link them again. The call stack can play the role of that stack, which gives a recursive version. Then I ask what the stack is really for. It turns out one reference is enough."

### Approach 1: Copy the values and write them back (moves values, not nodes)

#### What I say out loud

> "The first thing that comes to mind treats the list like an array. I read all the numbers into a list, then walk again and write them back from the end. It prints the right answer. But the nodes stay where they are, and you asked me to move the nodes. So this is my baseline."

#### Intuition

A linked list can only be read from front to back. An `ArrayList` can be read in any direction. So copy the numbers into an `ArrayList` and read that one backwards.

#### Algorithm

1. Walk the list and add each value to `values`.
2. Walk the list again. Write the last value into the first node, the second-to-last into the second node, and so on.
3. Return `head`, which is still the first node.

#### Why it is correct

With n nodes, node number i (counted from 0) receives `values[n − 1 − i]`. That is the value from the mirrored position. All values were saved before the first one was overwritten, so none is lost.

It is correct only as a sequence of numbers. If other code holds a reference to the node with value 1, that node suddenly holds a 4.

#### Dry run

`head = [1, 2, 3, 4]`. After the first walk, `values = [1, 2, 3, 4]`.

| curr (node number) | i | Written into the node | The list now reads |
|---|---|---|---|
| 0 | 3 | 4 | `[4, 2, 3, 4]` |
| 1 | 2 | 3 | `[4, 3, 3, 4]` |
| 2 | 1 | 2 | `[4, 3, 2, 4]` |
| 3 | 0 | 1 | `[4, 3, 2, 1]` |

No `next` changed. Only the contents of the nodes did.

#### Java code

```java title="Approach 1: copy the values and write them back"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode reverseList(ListNode head) {
        List<Integer> values = new ArrayList<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            values.add(curr.val);
        }
        overwriteValues(head, values);
        return head;                                  // same first node, new contents
    }

    /** Writes the values into the nodes, last value first. No link changes. */
    static void overwriteValues(ListNode head, List<Integer> values) {
        int i = values.size() - 1;
        for (ListNode curr = head; curr != null; curr = curr.next) {
            curr.val = values.get(i);
            i--;
        }
    }
}
```

#### Time complexity

**O(n)**, where n is the number of nodes. Two walks, each with one constant-time step per node. Adding to an `ArrayList` is O(1) on average over all the additions. At n = 5000 that is about 10,000 steps, far below the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary space** for the copied values, each stored as an `Integer` object.

#### The bridge to the next approach

> "Two things bother me. The nodes didn't move, and that was the requirement. And if a node held a large record instead of one number, I'd be copying whole records. The order of a linked list is stored in the `next` references and nowhere else, so those are what I should change."

> "I can keep the shape of this idea. I needed something that I can read backwards. Instead of the numbers, I put the nodes themselves in there. I only ever take from the end, so a stack fits."

### Approach 2: Put the nodes on a stack and link them again

#### What I say out loud

> "I push every node on a stack while I walk. The last node is on top. Then I pop them one by one and hang each popped node behind the previous one. One thing to watch: the first node comes out last, and it still points at its old neighbour. I have to set that to `null`, or the list never ends."

#### Intuition

A [[a5-stack|stack]] gives things back in the opposite order: last in, first out. Push the nodes 1, 2, 3, 4, and they come out as 4, 3, 2, 1. That is the order we want.

To build the result I use a **dummy node**. That is an extra node that stands in front of the result, so that even the first popped node has something to hang behind. (See [[a4-singly-linked-lists|Singly Linked Lists]].)

#### Algorithm

1. Walk the list and push every node.
2. Create `dummy` and set `tail = dummy`.
3. While the stack is not empty: pop a node, set `tail.next` to it, and move `tail` to it.
4. Set `tail.next = null`.
5. Return `dummy.next`.

#### Why it is correct

- **Order:** nodes come out of the stack in reverse order, and each one is linked directly behind the previous one.
- **Nothing is lost:** every node is on the stack before the first link changes. So overwriting a link cannot cut us off from any node.
- **It ends:** step 4 closes the list behind the last popped node. For an empty list, `tail` is still `dummy`, so `dummy.next` is `null`, which is the right answer.

#### Dry run

`head = [1, 2, 3, 4]`. After the walk the stack holds 4, 3, 2, 1, with 4 on top. The nodes are drawn in their old places, so you can see each link turn. In all drawings on this page, a name starts right under the node it refers to.

```text
pop 4   1 -> 2 -> 3 -> 4 -> null
                       tail

pop 3   1 -> 2 -> 3 <-> 4
                  tail

pop 2   1 -> 2 <-> 3 <- 4
             tail

pop 1   1 <-> 2 <- 3 <- 4
        tail

end     null <- 1 <- 2 <- 3 <- 4
                tail
```

Look at the double arrow. After each pop, the tail and the node behind it point at each other: the new link is in place, and the old one has not been replaced yet. The next pop replaces it. After the last pop there is no next one, so the line `tail.next = null` has to do it.

| Popped | Link that is set | Stack afterwards (top first) | Result so far |
|---|---|---|---|
| 4 | `dummy.next = 4` | 3, 2, 1 | 4 |
| 3 | `4.next = 3` | 2, 1 | 4, 3 |
| 2 | `3.next = 2` | 1 | 4, 3, 2 |
| 1 | `2.next = 1` | empty | 4, 3, 2, 1 |
| – | `1.next = null` | empty | 4, 3, 2, 1, and now it ends |

#### Java code

```java title="Approach 2: a stack of nodes"
import java.util.ArrayDeque;
import java.util.Deque;

class Solution {
    public ListNode reverseList(ListNode head) {
        Deque<ListNode> stack = new ArrayDeque<>();
        for (ListNode curr = head; curr != null; curr = curr.next) {
            stack.push(curr);
        }
        ListNode dummy = new ListNode();              // stands in front of the result
        ListNode tail = dummy;                        // last node of the result so far
        while (!stack.isEmpty()) {
            tail.next = stack.pop();
            tail = tail.next;
        }
        tail.next = null;                             // the old head still points at its old neighbour
        return dummy.next;
    }
}
```

#### Time complexity

**O(n)**: n pushes and n pops, each O(1) on average over all of them (the array inside `ArrayDeque` is copied when it has to grow).

#### Space complexity

**O(n) auxiliary space**: the stack holds one reference per node, up to 5000. No node is copied. The dummy is one extra node.

#### The bridge to the next approach

> "This does what you asked for, with O(n) extra memory. Now, Java already keeps a stack for me: the call stack. If a method calls itself for the rest of the list, each waiting call remembers one node. That is the same stack, without me managing it. The follow-up asks for a recursive version anyway, so let me work it out."

### Approach 3: Recursion

#### What I say out loud

> "To reverse a list, I let the recursive call reverse everything behind the first node. I trust that it works and returns the new first node. Then one node is left over: my `head`. It has to go to the very end of the reversed part. And I know who is at the end there: the node that was right behind me. My `head.next` still points at it. So `head.next.next = head` hangs me behind it, and then I set my own `next` to `null`."

#### Intuition

**[[a1-recursion|Recursion]]** means that a method solves a smaller version of the same problem by calling itself. Here the smaller version is the list without its first node.

The line `head.next.next = head` looks strange, so look at the moment when it runs. Here `head` is node 2, and the call for the nodes behind it has finished:

```text
call returned   1 -> 2 -> 3 <- 4
                     head      newHead
                (3 -> null)

link back       1 -> 2 <-> 3 <- 4
                     head       newHead

cut             1 -> 2 <- 3 <- 4
                     head      newHead
                (2 -> null)
```

In the first picture, the part behind node 2 is already the finished list 4, 3. Nobody told node 2 about it. Its `next` still points at node 3, and node 3 is now the last node of that finished list. That is the place where node 2 has to go. So "the node I point at must point at me" is the whole step.

#### Algorithm

1. If the list has no node or one node, return `head`. This is the **base case**, the input that needs no further call.
2. `newHead = reverseList(head.next)`.
3. `head.next.next = head`.
4. `head.next = null`.
5. Return `newHead`.

#### Why it is correct

- **Base case:** a list with zero or one node is its own reversal.
- **Step:** assume the call reverses the shorter list correctly. It returns the old last node as `newHead`, and its last node is the old second node. The call never touches `head`, so `head.next` still refers to that second node. Steps 3 and 4 put `head` behind it and end the list there. The result is the reversal of the whole list.
- **It finishes:** each call gets a list that is one node shorter.

`newHead` is found at the deepest call and handed up unchanged. Every level returns it.

#### Dry run

`head = [1, 2, 3, 4]`. The calls first go all the way down. All link changes happen on the way back.

```mermaid title="The calls for [1, 2, 3, 4]: down first, then the links change on the way back"
flowchart LR
    A["head = 1"] -->|"calls"| B["head = 2"]
    B -->|"calls"| C["head = 3"]
    C -->|"calls"| E["head = 4 (base case)"]
    E -->|"returns 4"| C
    C -->|"returns 4"| B
    B -->|"returns 4"| A
```

| Back in the call for | Finished part at that moment | `head.next.next = head` | `head.next = null` | Finished part afterwards |
|---|---|---|---|---|
| 4 | – | base case, returns 4 | – | `4 -> null` |
| 3 | `4 -> null` | `4 -> 3` | `3 -> null` | `4 -> 3 -> null` |
| 2 | `4 -> 3 -> null` | `3 -> 2` | `2 -> null` | `4 -> 3 -> 2 -> null` |
| 1 | `4 -> 3 -> 2 -> null` | `2 -> 1` | `1 -> null` | `4 -> 3 -> 2 -> 1 -> null` |

Every call returns node 4.

#### Java code

```java title="Approach 3: recursion"
class Solution {
    public ListNode reverseList(ListNode head) {
        if (head == null || head.next == null) {
            return head;                              // zero or one node: already reversed
        }
        ListNode newHead = reverseList(head.next);    // everything after head is now reversed
        head.next.next = head;                        // the last node of that part points back at head
        head.next = null;                             // head is the last node now
        return newHead;
    }
}
```

#### Time complexity

**O(n)**: one call per node, and constant work in each call.

#### Space complexity

**O(n) auxiliary space on the call stack.** At the deepest moment, n calls are waiting, up to 5000. Each one keeps a small block of memory, its **stack frame**.

The call stack has a limited size, and that size depends on the JVM and its settings. I tested the maximum, n = 5000: it finishes with the default settings of OpenJDK 17 on my laptop. With the stack limited to 256 KB (`-Xss256k`), the same input ended with a `StackOverflowError`. So it works for this problem, but nothing promises that it works for a longer list or in another environment.

#### The bridge to the next approach

> "Both versions keep all n nodes in memory, on my own stack or on the call stack. What do I use them for? When I handle a node, I need exactly one other node: the one that used to be in front of it. In the stack version, that's the next one I pop."

> "But if I walk from the front, I have passed that node one step earlier. I don't need to store all of them. I only need to remember the last one. So I can turn each link while I walk. The one danger: when I turn a link, I lose the way to the rest. So I save that first."

### Approach 4: Turn the links while walking (recommended)

#### What I say out loud

> "I walk through the list with `curr`, and `prev` is the node behind me. It starts as `null`, since nothing is behind the first node. At each node I save `curr.next`, then I point `curr.next` back at `prev`, and then both references move forward. When `curr` is `null`, I've turned every link, and `prev` is the old last node. That's the new head."

#### Intuition

At any moment the list is in two pieces. On the left is a finished piece that is already reversed. On the right is the piece that nobody has touched yet. Each step takes the first node of the right piece and puts it in front of the left piece.

- `prev` is the first node of the reversed piece.
- `curr` is the first node of the untouched piece.
- `next` is a short-lived helper. It holds the way forward during one step.

This is the main technique of the lesson [[a4-reversal|Linked List Reversal]].

```text
start          null   1 -> 2 -> 3 -> 4 -> null
               prev   curr

after turn 1   null <- 1   2 -> 3 -> 4 -> null
                       prev
                           curr

after turn 2   null <- 1 <- 2   3 -> 4 -> null
                            prev
                                curr

after turn 3   null <- 1 <- 2 <- 3   4 -> null
                                 prev
                                     curr

after turn 4   null <- 1 <- 2 <- 3 <- 4   null
                                      prev
                                          curr
```

Notice the gap between `prev` and `curr`. There is no link across it in either direction. The two references are the only thing that holds the two pieces together, so losing one of them loses a piece.

Here is one turn in slow motion, the second one:

```text
save next       null <- 1   2 -> 3 -> 4 -> null
                        prev     next
                            curr

turn the link   null <- 1 <- 2   3 -> 4 -> null
                        prev     next
                             curr

move both on    null <- 1 <- 2   3 -> 4 -> null
                             prev
                                 curr
```

In the middle picture, node 2 no longer knows node 3. Only `next` does. That is why the save comes first.

#### Algorithm

1. `prev = null`, `curr = head`.
2. While `curr` is not `null`:
   - `next = curr.next` (save the way forward);
   - `curr.next = prev` (turn the link);
   - `prev = curr`;
   - `curr = next`.
3. Return `prev`.

#### Why it is correct

An **invariant** is a statement that is true before every round of a loop. Here it is:

**`prev` leads through all nodes passed so far, in reverse order, ending in `null`. `curr` leads through all other nodes in their original order.**

- **At the start** no node has been passed. `prev = null` is the empty list and `curr` leads through everything.
- **Each round keeps it true.** The node `curr` leaves the untouched piece and is placed in front of the reversed piece. It was the next node in the original order, so in the reversed order it belongs in front. `next` keeps the rest of the untouched piece reachable.
- **At the end** `curr` is `null`, so the untouched piece is empty. All nodes are in the reversed piece, and `prev` is its first node.
- **It finishes,** because each round makes the untouched piece one node shorter.

The empty list needs no extra code: the loop does not run and `prev` is still `null`.

**The 20-second version to say to the interviewer:**

> "The list is always in two pieces: a reversed one that starts at `prev`, and an untouched one that starts at `curr`. Each step saves the next node, takes `curr` off the untouched piece and puts it in front of the reversed one. When the untouched piece is empty, `prev` is the new head. One pass, three references."

#### Dry run

`head = [1, 2, 3, 4]`

| Turn | next (saved) | Link turned | prev after | curr after | Reversed piece | Untouched piece |
|---|---|---|---|---|---|---|
| start | – | – | null | 1 | empty | `1 -> 2 -> 3 -> 4 -> null` |
| 1 | 2 | `1 -> null` | 1 | 2 | `1 -> null` | `2 -> 3 -> 4 -> null` |
| 2 | 3 | `2 -> 1` | 2 | 3 | `2 -> 1 -> null` | `3 -> 4 -> null` |
| 3 | 4 | `3 -> 2` | 3 | 4 | `3 -> 2 -> 1 -> null` | `4 -> null` |
| 4 | null | `4 -> 3` | 4 | null | `4 -> 3 -> 2 -> 1 -> null` | empty |

The loop stops because `curr` is `null`. Return `prev`, node 4.

#### Java code

```java title="Approach 4: turn the links while walking (recommended)"
class Solution {
    public ListNode reverseList(ListNode head) {
        ListNode prev = null;                         // first node of the reversed part
        ListNode curr = head;                         // first node of the untouched part
        while (curr != null) {
            ListNode next = curr.next;                // 1. save the way forward
            curr.next = prev;                         // 2. turn this link around
            prev = curr;                              // 3. the reversed part starts here now
            curr = next;                              // 4. go on with the untouched part
        }
        return prev;
    }
}
```

#### Time complexity

**O(n) in every case.** The loop runs once per node, and each round does four assignments. At n = 5000 that is about 20,000 assignments, a tiny fraction of a second by the rough guide of 10^8 simple operations per second.

#### Space complexity

**O(1) auxiliary space**: three references, however long the list is. No node is created.

## 5. Comparison table

n = number of nodes. Nothing is hashed or sorted, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Copy the values | O(n) | O(n) | O(n) |
| 2. Stack of nodes | O(n) | O(n) | O(n) |
| 3. Recursion | O(n) | O(n) | O(n) call stack |
| 4. Turn the links while walking | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Copy the values | No link can break | The nodes do not move; O(n) memory | Only as a first sentence |
| 2. Stack of nodes | Moves real nodes; every node stays safe on the stack | O(n) memory; the last link must be closed by hand | As a fallback if the pointer version does not come to you |
| 3. Recursion | Very short; asked for as a follow-up | Up to n nested calls, which can overflow the call stack on long lists | When the interviewer asks for it |
| 4. Turn the links while walking | One pass, O(1) memory, no special cases | The order of the four lines matters | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say in one sentence that a stack or recursion would work with O(n) memory, then write the loop.

**Is it optimal?** Yes, in both time and memory. In a list with two or more nodes, every node's `next` has to change: the first node must end up pointing at `null`, and every other node at its old predecessor. That is n writes, so no method that moves the nodes can do better than order n in time. The memory is constant already.

**When another one is better:** if the original list must survive, do not change it. Build a reversed copy with new nodes instead (section 10).

**When to stop:** once the loop is written and traced on four nodes, one node and an empty list. Then offer the recursive version, because the statement asks for both.

## 7. Interview script: code it and test it

### What I say while coding

> "`prev` starts at `null`, because the old first node has to end the new list. `curr` starts at `head`."

> "The loop runs while `curr` is not `null`. I don't test `curr.next`, because the last node must be turned as well, and `head` itself may be `null`."

> "Inside, the save comes first. After `curr.next = prev`, the old value of `curr.next` is gone."

> "Then `prev = curr` before `curr = next`. The other way round, `prev` would skip ahead to the wrong node."

> "At the end `curr` is `null`, and `head` is now the last node. The new first node is `prev`."

### Testing out loud

I follow the code line by line, as in [[a14-manual-testing|Manual Testing]].

**Normal case:** `[1, 2, 3, 4, 5]`. After the five rounds, `prev` is 1, 2, 3, 4, 5 in turn, and `curr` is 2, 3, 4, 5, `null`. In the last round, `next` is `null` and node 5 is pointed at node 4. Return node 5: `[5, 4, 3, 2, 1]`. Correct.

**Empty list:** `[]`. `curr` is `null` at once, so the loop does not run. Return `prev`, which is `null`. Correct.

**One node:** `[7]`. One round: `next = null`, then `7.next = null`, which it was already. `prev` is node 7 and `curr` is `null`. Return node 7. Correct.

**Two nodes:** `[1, 2]`. Round 1: save node 2, set `1.next = null`; `prev` is 1, `curr` is 2. Round 2: save `null`, set `2.next` to node 1; `prev` is 2. Return node 2: `[2, 1]`. Correct.

**Equal values:** `[3, 3, 1]`. The code never looks at `val`, so the two threes are only two different nodes. The result is `[1, 3, 3]`. The second 3 now points at the first 3. Correct.

## 8. Time plan for the interview

This is often a warm-up, or the first part of a harder list problem. In a 45-minute interview, plan for about 15 minutes including the recursive version.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Nodes or values? May I change the list? Can it be empty? |
| Simple ideas | 1–2 min | Stack or recursion, O(n) memory, said but not coded |
| Drawing | 2 min | Four nodes in two pieces, with `prev` and `curr` under them |
| Code | 2–3 min | Approach 4 |
| Trace | 2–3 min | Four nodes, one node, empty list |
| Recursive version | 3–4 min | Code it, explain `head.next.next = head`, name the stack cost |
| The rest | about 30 min | A harder follow-up, such as reversing a part of the list |

**Where the time should go:** the drawing. Almost every mistake in this problem is visible on paper before it is in the code.

**If you get stuck:**

1. Draw three nodes and write down the arrows you want at the end.
2. Pick one node in the middle and ask which nodes you need in order to fix its arrow.
3. If you keep losing nodes, say it: "When I change this arrow I lose the rest, so I need to save it first." That sentence is the key step of the solution.
4. If the loop still does not come together, code the stack version. It is correct, and you can improve it from there.

## 9. Interviewer challenges

### About correctness

#### Why do you save `curr.next` first? What happens if you turn the link first?

**What they are testing:** whether you understand the order of the lines or learned them by heart.

**How to reason:** follow the first round with the two lines exchanged. `prev` is `null` there.

**What I say:** "After `curr.next = prev`, node 1 points at `null`. If I read `curr.next` now, I get `null` and not node 2. The loop stops after one round and returns a list with node 1 only. The other nodes are lost, because nothing in my code refers to them any more."

**Nuance:** "Lost" means unreachable from here. If the caller holds a reference to one of those nodes, it still exists. Otherwise Java's garbage collector may remove it.

#### Why return `prev` and not `head` or `curr`?

**What they are testing:** whether you know what each reference means when the loop ends.

**How to reason:** use the invariant at the end of the loop, when the untouched piece is empty.

**What I say:** "The loop ends when `curr` is `null`, so returning `curr` would return an empty list. `head` still refers to the old first node, and that's the last node now. `prev` is the first node of the reversed piece, which is the whole list at that point."

**Nuance:** the caller has the same problem. After `reverseList(head)`, its own variable `head` refers to the last node, so it has to continue with the returned node.

### About the recursive version

#### What does `head.next.next = head` do, and why must `head.next = null` follow?

**What they are testing:** whether you can explain the recursive version, which many people can only recite.

**How to reason:** draw the moment after the recursive call has returned. Who does `head` still point at?

**What I say:** "The call has reversed everything behind `head`. `head.next` still refers to the old second node, and that's now the last node of the reversed part. So `head.next.next = head` puts `head` behind it. Now the two nodes point at each other, so I cut `head`'s old link by setting it to `null`."

**Nuance:** without the cut, `[1, 2, 3, 4]` becomes 4, 3, 2, 1, 2, 1, 2, … without end. In every call but the outermost one, the caller overwrites that link anyway. So the line matters only for the first node of the original list, but there it is essential.

#### Would you use the recursive version in production?

**What they are testing:** whether you count the call stack as memory and know its risk.

**How to reason:** one waiting call per node, and a call stack of limited size.

**What I say:** "No. It needs one stack frame per node, so O(n) memory, and a long list ends in a `StackOverflowError`. For 5000 nodes it ran on my machine with default settings, but it failed there with a 256 KB stack. The loop has no such limit and isn't longer."

**Nuance:** Java does not guarantee to optimise tail calls away (a tail call is a recursive call that is the very last action of a method). This version is not tail-recursive in any case, since two lines run after the call.

## 10. Follow-up questions the interviewer might ask

**"Reverse only the nodes from position `left` to position `right`."**
Walk to the node before the part, reverse the part, and connect both of its ends again. O(n) time, O(1) memory. This is [[nc-reverse-linked-list-ii|Reverse Linked List II]].

**"Reverse the list in groups of k nodes."**
Repeat the partial reversal for each full group, and count k nodes ahead before you touch a group. O(n) time, O(1) memory. This is [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]].

**"The original list must not change."**
Walk through the original and put a new node with the same value in front of the result each time: `result = new ListNode(curr.val, result)`. For `[1, 2, 3, 4]` this gives `[4, 3, 2, 1]`, and the original is still `[1, 2, 3, 4]`. O(n) time and O(n) memory, which the new list needs in any case.

**"Is this list a palindrome? Use O(1) memory."**
Find the middle with a slow and a fast pointer ([[a4-fast-slow-pointers|Fast and Slow Pointers]]), reverse the second half with this loop, and compare the halves node by node. O(n) time. Reverse the second half back afterwards if the caller still needs the list.

**"What if it is a doubly linked list?"**
Each node also stores the node before it. Walk through the list and exchange the two references in every node, then return the old last node. O(n) time, O(1) memory. Nothing has to be saved in advance if you move on through the exchanged reference.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Not asking whether values may be copied.** Both versions print the same list. If the interviewer wanted the nodes moved, a solution that copies values misses the point.
- **Calling the recursive version O(1) memory** because it creates no list. The waiting calls are memory: one per node.
- **Thinking of positions instead of links.** "Swap the first and the last node" works for an array. In a singly linked list you cannot step back from the last node.

### Implementation mistakes

Every result below comes from running the mistake on `[1, 2, 3, 4]`, unless another input is named.

> [!MISTAKE] Turning the link before saving the way forward
> With `curr.next = prev` above `next = curr.next`, the result is `[1]`. The other three nodes are lost in the first round.

> [!MISTAKE] Leaving the old link in place in the recursive version
> Without `head.next = null`, the result is 4, 3, 2, 1, 2, 1, 2, … and any code that walks the list never stops. The stack version has the same trap: it needs `tail.next = null` at the end. Neither bug shows on a list with one node.

- **Returning `curr`:** the result is `[]`. **Returning `head`:** the result is `[1]`.
- **Looping while `curr.next != null`:** the last node is never attached. The result is `[3, 2, 1]`, and an empty list throws a `NullPointerException`.
- **Exchanging the last two lines** (`curr = next` before `prev = curr`): `prev` moves too far, ends as `null`, and the result is `[]`.
- **Starting with `prev = head` and `curr = head.next`:** the first node keeps its old link to the second one, so the result runs in a circle at the end. An empty list throws a `NullPointerException`.
- **Writing `newHead.next = head` in the recursive version:** `newHead` is the first node of the reversed part, not the last. The result is `[4, 1]`. For two nodes it is correct by luck, so test with at least three.

## 12. Pattern recognition

**The pattern:** in-place reversal of a linked list. Walk once, keep the node behind you, save the node ahead, turn the link.

**Signals in the problem statement:**

- A singly linked list has to be read or used from the back.
- "Reverse", "in groups", "from the end", or a comparison of the front with the back.
- O(1) extra memory is asked for, which rules out a stack.

**Related problems in this list:**

- [[nc-reverse-linked-list-ii|Reverse Linked List II]]: the same turn, for one part of the list, with two ends to connect.
- [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]]: the partial reversal, repeated.
- [[nc-reorder-list|Reorder List]]: reverse the second half, then weave the two halves together.
- [[nc-reverse-string|Reverse String]]: reversal in an array, where two indices from both ends do the work instead.

**Takeaway:** a list's order lives in its links. Save the next node before you change a link, and keep the pieces reachable at all times.

## 13. 60-second revision card

**Key insight:** each node must point at the node that used to be in front of it, and while you walk you have passed that node one step ago.

**Invariant:** `prev` starts the reversed piece and `curr` starts the untouched piece. Together they hold every node.

**Complexity:** O(n) time, O(1) memory. Recursion and a stack take O(n) memory.

**Code skeleton:**

```java title="Reverse Linked List in one loop" fragment="public ListNode reverseList(ListNode head)"
ListNode prev = null, curr = head;
while (curr != null) {
    ListNode next = curr.next;   // save
    curr.next = prev;            // turn
    prev = curr;                 // move both on
    curr = next;
}
return prev;
```

**Main traps:**

- Save `next` before you turn the link.
- Return `prev`, not `head` or `curr`.
- In the recursive version: `head.next.next = head`, then `head.next = null`.
- Recursion needs one stack frame per node.

**What to say in one breath:** "I keep the list in two pieces, a reversed one at `prev` and an untouched one at `curr`. I save the next node, point `curr` back at `prev`, and move both forward. When `curr` is `null`, `prev` is the new head. O(n) time, O(1) space, and the empty list needs no special case."
