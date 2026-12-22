---
problemId: nc-remove-nth-node-from-end
title: Remove Nth Node From End
source: neetcode
sourceUrl: https://leetcode.com/problems/remove-nth-node-from-end-of-list/
difficulty: medium
patterns: [linked-list, two-pointers]
relatedLessons: [a4-fast-slow-pointers, a4-singly-linked-lists, a1-recursion, a14-edge-cases]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get the head of a singly linked list and a number `n`. Take out the node that is `n`-th **counted from the end**, and return the head of the list that remains. The last node is number 1 from the end, the one before it is number 2, and so on.

**Example 1**

- Input: `head = [1, 2, 3, 4, 5]`, `n = 2`
- Output: `[1, 2, 3, 5]`
- Why: from the end, 5 is number 1 and 4 is number 2. So 4 goes.

**Example 2**

- Input: `head = [1]`, `n = 1`
- Output: `[]`
- Why: the only node is also the last one. Nothing remains, so the answer is `null`.

**Example 3**

- Input: `head = [1, 2]`, `n = 1`
- Output: `[1]`
- Why: the last node is removed.

**What the problem statement guarantees**

- The list has `sz` nodes, with 1 ≤ `sz` ≤ 30, so it is never empty.
- 0 ≤ `Node.val` ≤ 100.
- 1 ≤ `n` ≤ `sz`: the node to remove always exists.

The statement also asks a follow-up: could you do this in one pass?

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. Any correct method is a good start. Then look at the follow-up question.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw `1 -> 2 -> 3 -> 4 -> 5` and remove the 4. Which arrow changes? On which node do you have to stand to change it?
3. Write a first version, even if it walks the list twice.
4. Test it on a list of one node, and on a case where the *first* node has to go.

> [!HINT] Hint 1: a small nudge
> To take a node out, you change the link of the node *before* it. So the question is how to find that node, not the one you remove. What if there is no node before it?

> [!HINT] Hint 2: the kind of tool you need
> You could count the nodes first. To avoid that, use two references with a constant distance between them. When the front one falls off the end, the distance tells you where the back one is. An extra node in front of the head helps when the head itself must go.

> [!HINT] Hint 3: almost the whole plan
> Put a dummy node before the head. Start `lead` and `trail` on it. Move `lead` forward n + 1 times. Then move both, one step at a time, until `lead` is `null`. Now `trail` is on the node before the one to remove. Set `trail.next = trail.next.next` and return the node after the dummy.

**Check yourself before revealing the walkthrough**

- [ ] `[1]` with `n = 1` gives an empty list, and nothing crashes
- [ ] Removing the first node works: `[1, 2]` with `n = 2` gives `[2]`
- [ ] Removing the last node works too
- [ ] I can say on which node each of my references stands when the walk ends
- [ ] I can say what "one pass" really saves, and what it doesn't

## 3. Interview script: understand the problem (≈2 min)

**Me:** I count from the end, and the last node is number 1, not number 0?

**Interviewer:** Right. `n = 1` is the last node.

**Me:** Is `n` always valid, or do I need to handle an `n` larger than the list?

**Interviewer:** It's always between 1 and the length.

**Me:** So there is always exactly one node to remove. And `n` can be equal to the length. Then the head itself goes, and I return a different head.

**Interviewer:** Yes, that can happen.

**Me:** Do I get the length of the list?

**Interviewer:** No, only the head.

**Me:** And it's singly linked, so I can't walk backwards from the end. Can values repeat?

**Interviewer:** They can. Remove by position, not by value.

**Me:** By hand: `1, 2, 3, 4, 5` with `n = 2`. Number 1 from the end is 5, number 2 is 4. To remove 4, I let 3 point at 5. So the node I have to find is 3, the third one from the end. In general it's number n + 1 from the end.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `sz` ≤ 30 | Tiny. Speed plays no role, and neither does memory. What counts is correct link handling and a clean argument. |
| 0 ≤ `Node.val` ≤ 100 | The values never matter. I work with positions only. |
| 1 ≤ `n` ≤ `sz` | No range check is needed. But `n = sz` is allowed, so the head may be the node that goes. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The last node is number 1 | It fixes the counting. The node before the target is number n + 1 from the end. |
| Values may repeat | I must not search for a value. |
| The length is not given | I count it, or I find a way that doesn't need it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may change the given list | "Remove" suggests it. All remaining nodes are the original ones, and exactly one link changes. |
| The removed node needs no cleaning up | In Java the garbage collector takes care of it once nobody refers to it. |

### Edge cases I will keep in mind

- One node, `n = 1`: the list becomes empty.
- Two nodes, `n = 1`: remove the last one.
- Two nodes, `n = 2`: remove the first one.
- `n = sz` in a longer list: the head goes, everything else stays.
- `n = 1` in a longer list: the last node goes.
- Repeated values, such as `[7, 7, 7]`: only the position decides.

## 4. Think out loud: from first idea to best solution

> "In an array I'd compute the index and be done. So first idea: put the nodes into an array. But all I use from the array is one node, and its position follows from the length. So counting is enough: two walks. And if I keep two references at a fixed distance, the end of the list tells me the position, and I don't need the length either."

Throughout, **sz** is the number of nodes and **n** is the given position from the end.

### Approach 1: Put the nodes into an array

#### What I say out loud

> "A list can't be read from the end, but an array can. I store a reference to every node in an `ArrayList`. The node to remove has index `size − n`, and its predecessor is one index before. Then I change one link. The first node has no predecessor, so that case is separate. O(sz) time, O(sz) memory."

#### Intuition

Counting from the end is hard only because the links go one way. An array gives every node a number. "Number n from the end" is then a subtraction.

#### Algorithm

1. Add every node to `nodes`.
2. `index = nodes.size() − n`.
3. If `index` is 0, the head has to go: return `head.next`.
4. Otherwise let `prev = nodes[index − 1]`, set `prev.next = prev.next.next`, and return `head`.

#### Why it is correct

- With 0-based indices, the last node has index sz − 1 and is number 1 from the end. So number n has index sz − n.
- Since 1 ≤ n ≤ sz, that index lies between 0 and sz − 1. The node exists.
- Setting `prev.next` to the node after the target takes out exactly that one node. All other links stay.
- The head has no predecessor. Without the head, the list starts at `head.next`, which is `null` for a single node.

#### Dry run

`head = [1, 2, 3, 4, 5]`, `n = 2`.

```text
index       0    1    2    3    4
node        1    2    3    4    5
from end    5    4    3    2    1
                      prev target
```

| Step | Value |
|---|---|
| `nodes.size()` | 5 |
| `index = 5 − 2` | 3, the node 4 |
| `prev = nodes[2]` | the node 3 |
| `prev.next = prev.next.next` | 3 now points at 5 |
| Result | `[1, 2, 3, 5]` |

The two number lines run in opposite directions. In every column they add up to sz: 0 + 5, 1 + 4, and so on. That is the whole trick behind `size − n`.

#### Java code

```java title="Approach 1: nodes in an array"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public ListNode removeNthFromEnd(ListNode head, int n) {
        List<ListNode> nodes = new ArrayList<>();
        for (ListNode cur = head; cur != null; cur = cur.next) {
            nodes.add(cur);
        }
        int index = nodes.size() - n;        // 0-based position of the node to remove
        if (index == 0) {
            return head.next;                // the head has no node before it
        }
        ListNode prev = nodes.get(index - 1);
        prev.next = prev.next.next;
        return head;
    }
}
```

#### Time complexity

**O(sz)**: one walk over the list, then a constant number of steps.

#### Space complexity

**O(sz) auxiliary space** for the array of references.

#### The bridge to the next approach

> "I stored all nodes and used one of them. What did I need the array for? For its size, and to jump to index `size − n − 1`. The size is a counter. And the jump is a walk of known length from the front. So I can drop the array and walk a second time. While I'm at it: the special case for the head bothers me. The head is special only because nothing stands before it. I can put something there."

### Approach 2: Count first, then walk to the predecessor

#### What I say out loud

> "First pass: count the nodes. Then the node to remove has `sz − n` nodes in front of it. I put a dummy node before the head, start there, and take `sz − n` steps. Now I'm on the node before the target, even if the target is the head. I relink and return `dummy.next`. O(sz) time, O(1) memory."

#### Intuition

Once the length is known, "n-th from the end" becomes "so many steps from the front".

The extra node in front is called a **dummy head**. It is not a part of the answer. It exists so that every real node, the first one included, has a predecessor. With it, "change the link of the node before" is always possible, and the `if` from Approach 1 disappears. The lesson [[a4-singly-linked-lists|Singly Linked Lists]] introduces it. [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]] and [[nc-add-two-numbers|Add Two Numbers]] use the same node for a different purpose: there it is the place where a new list starts to grow.

#### Algorithm

1. Walk the list and count the nodes: `size`.
2. `dummy = new ListNode(0, head)`, `prev = dummy`.
3. Move `prev` forward `size − n` times.
4. `prev.next = prev.next.next`.
5. Return `dummy.next`.

#### Why it is correct

- The target is at 1-based position size − n + 1 from the front. The node before it is at position size − n. The dummy is position 0, so size − n steps from the dummy end exactly there.
- If n = size, there are 0 steps. `prev` is the dummy, and `dummy.next` changes from the old head to the second node.
- `prev.next` is the target, which exists. So `prev.next.next` can be read. It is `null` if the target is the last node, and that is the right new end.
- `dummy.next` is the head of what remains, whether the head changed or not.

#### Dry run

`head = [1, 2, 3, 4, 5]`, `n = 2`. The first pass counts 5 nodes. The second pass makes 5 − 2 = 3 steps:

| Step i | `prev` after the step |
|---|---|
| start | D |
| 0 | 1 |
| 1 | 2 |
| 2 | 3 |

```text
start of the second pass, D is the dummy
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
prev

after 3 steps
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
               prev target

after prev.next = prev.next.next
D -> 1 -> 2 -> 3 -> 5 -> null        cut off:  4 -> 5 -> null
               prev
```

Look at the node that was cut off. The 4 still points at 5. That does no harm: nothing in the list points at 4 any more, so nobody walking from the head can reach it.

#### Java code

```java title="Approach 2: count, then walk to the predecessor"
class Solution {
    public ListNode removeNthFromEnd(ListNode head, int n) {
        int size = 0;
        for (ListNode cur = head; cur != null; cur = cur.next) {
            size++;
        }
        ListNode dummy = new ListNode(0, head);   // gives the head a predecessor
        ListNode prev = dummy;
        for (int i = 0; i < size - n; i++) {
            prev = prev.next;
        }
        prev.next = prev.next.next;
        return dummy.next;
    }
}
```

#### Time complexity

**O(sz)**. The first pass follows sz links, the second one sz − n links. Together that is 2 · sz − n, so at most 59 steps for a list of 30 nodes.

#### Space complexity

**O(1) auxiliary space**: a counter, the dummy and two references.

#### The bridge to the next approach

> "This is a good answer already. The follow-up asks for one pass, so: what did I need the first pass for? Only for the length, to know when to stop. Is there something that tells me to stop without a number? The end of the list itself: `null`. My stopping place is a fixed distance before `null`, namely n + 1 links. So I send a second reference ahead by exactly that distance. When it arrives at `null`, I'm where I have to be."

### Approach 3: Two references with a fixed gap (recommended)

#### What I say out loud

> "Both `lead` and `trail` start on the dummy. I move `lead` n + 1 links ahead. Then both move one link at a time, so the gap never changes. When `lead` is `null`, `trail` is n + 1 links before `null`, and that is the node before the target. Relink, return `dummy.next`. One loop to the end of the list, no length, O(1) memory."

#### Intuition

Imagine two people walking along a corridor in the dark, holding a rope of fixed length. When the one in front touches the end wall, the other one knows the distance to the wall without having counted a step.

How long must the rope be? Count links backwards from `null`, for n = 2:

```text
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
               |    |    |    |
links to null: 3    2    1    0
                    target
```

The target is n links before `null`. I need the node before it, so the gap is **n + 1**. The lesson [[a4-fast-slow-pointers|Fast and Slow Pointers]] calls this the fixed-gap version of two pointers: both move at the same speed, and the distance carries the information.

#### Algorithm

1. `dummy = new ListNode(0, head)`, `lead = dummy`, `trail = dummy`.
2. Move `lead` forward n + 1 times.
3. While `lead` is not `null`, move `lead` and `trail` one link forward.
4. `trail.next = trail.next.next`.
5. Return `dummy.next`.

#### Why it is correct

**Invariant:** during step 3, `lead` is exactly n + 1 links ahead of `trail`.

- **The head start always works.** From the dummy to `null` there are sz + 1 links. Since n ≤ sz, moving n + 1 links ends at `null` at the latest and never goes beyond it.
- **The gap stays.** Both references move by one link in each round.
- **The end.** When `lead` is `null`, `trail` is n + 1 links before `null`. The node n links before `null` is the target, so `trail` is its predecessor.
- **Removing the head.** If n = sz, `lead` is `null` right after the head start. `trail` has not moved and stands on the dummy, which is the predecessor of the head.
- `trail.next` is the target and never `null`, so reading `trail.next.next` is safe.

**The 25-second version to say to the interviewer:**

> "To remove a node, I need the node before it. That one is n + 1 links before `null`. So I put `lead` n + 1 links ahead of `trail` and move both together. The gap doesn't change, so when `lead` runs off the end, `trail` is in the right place. I start from a dummy node, so this also works when the head goes. One loop, constant memory."

#### Dry run

`head = [1, 2, 3, 4, 5]`, `n = 2`.

| Step | `trail` | `lead` | Gap in links | What happens |
|---|---|---|---|---|
| start | D | D | 0 | both on the dummy |
| i = 0 | D | 1 | 1 | head start |
| i = 1 | D | 2 | 2 | head start |
| i = 2 | D | 3 | 3 | head start done: n + 1 = 3 |
| move | 1 | 4 | 3 | both move |
| move | 2 | 5 | 3 | both move |
| move | 3 | null | 3 | `lead` is `null`: stop |

```text
after the head start
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
trail          lead

after the first move
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
     trail          lead

after the second move
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
          trail          lead

after the third move
D -> 1 -> 2 -> 3 -> 4 -> 5 -> null
               trail          lead

after trail.next = trail.next.next
D -> 1 -> 2 -> 3 -> 5 -> null        cut off:  4 -> 5 -> null
               trail
```

Compare the four pictures before the removal. The two names slide to the right together, and the distance between them never changes.

The case that breaks versions without a dummy is the removal of the head. `head = [1, 2]`, `n = 2`:

```text
after the head start: 3 links from the dummy, and lead is already null
D -> 1 -> 2 -> null
trail          lead

no move is needed; after trail.next = trail.next.next
D -> 2 -> null                       cut off:  1 -> 2 -> null
trail
```

`dummy.next` is now the node 2, and that is what the method returns. Returning `head` would give back the removed node.

#### Java code

```java title="Approach 3: two references with a fixed gap (recommended)"
class Solution {
    public ListNode removeNthFromEnd(ListNode head, int n) {
        ListNode dummy = new ListNode(0, head);   // gives the head a predecessor
        ListNode lead = dummy;
        ListNode trail = dummy;
        for (int i = 0; i <= n; i++) {            // n + 1 steps
            lead = lead.next;
        }
        while (lead != null) {                    // the gap stays n + 1
            lead = lead.next;
            trail = trail.next;
        }
        trail.next = trail.next.next;             // trail is right before the target
        return dummy.next;
    }
}
```

#### Time complexity

**O(sz)**. It is worth counting this honestly, because "one pass" sounds like half the work. `lead` follows all sz + 1 links from the dummy to `null`. `trail` follows sz − n links. That makes 2 · sz − n + 1 in total. I counted both versions with a counter in the code:

| `sz` | `n` | Links followed, two passes | Links followed, fixed gap |
|---|---|---|---|
| 5 | 2 | 8 | 9 |
| 30 | 1 | 59 | 60 |
| 30 | 15 | 45 | 46 |
| 30 | 30 | 30 | 31 |

So the fixed gap does **not** follow fewer links. It even follows one more, because `lead` starts on the dummy. What it saves is something else: the list is walked to its end only once, and the length is never needed. Section 9 says when that matters.

#### Space complexity

**O(1) auxiliary space**: the dummy and two references.

#### The bridge to the alternative

> "There is one more way to count from the end that people like to show: let the call stack walk back. It answers the same question, and it costs a stack frame per node."

### Alternative: Count on the way back with recursion

#### What I say out loud

> "A recursive walk goes to the end first and then comes back, node by node. On the way back, the first node I meet is number 1 from the end, the next one is number 2. So I count there. The node where the count reaches n returns its successor instead of itself. No dummy, no gap, but O(sz) stack."

#### Intuition

You can't walk a singly linked list backwards. But the call stack remembers the way you came. When the calls return, they visit the nodes in reverse order, for free in code and not for free in memory. The lesson [[a1-recursion|Recursion]] shows how that stack works.

It is useful when the interviewer asks for a recursive version, and as an exercise for problems where something has to happen on the way back.

#### Algorithm

1. Set the field `remaining` to n.
2. `remove(node)`:
   - if `node` is `null`, return `null`;
   - set `node.next = remove(node.next)`, which handles everything behind this node first;
   - decrease `remaining` by 1; if it is now 0, return `node.next`, otherwise return `node`.
3. Return `remove(head)`.

#### Why it is correct

- The calls return in the order last node, second to last, and so on. So `remaining` becomes 0 at exactly the n-th node from the end.
- Each call returns what its predecessor should point at. For the target that is its successor, which skips it. For every other node it is the node itself.
- After 0, `remaining` goes on to negative numbers and never gets back to 0. So only one node is removed.
- If the head is the target, the outermost call returns `head.next`. No special case is needed.

#### Dry run

`head = [1, 2, 3, 4, 5]`, `n = 2`. The calls first go down to `null`. This is the way back:

| Call for node | `remaining` after decreasing | Returns | List that starts there |
|---|---|---|---|
| 5 | 1 | 5 | 5 -> null |
| 4 | 0 | 5 | 5 -> null |
| 3 | -1 | 3 | 3 -> 5 -> null |
| 2 | -2 | 2 | 2 -> 3 -> 5 -> null |
| 1 | -3 | 1 | 1 -> 2 -> 3 -> 5 -> null |

The second row is the removal. The call for 4 answers "5", so node 3 stores 5 as its next node, and 4 is out.

#### Java code

```java title="Alternative: recursion, counting on the way back"
class Solution {
    private int remaining;               // how many nodes from the end are still to be counted

    public ListNode removeNthFromEnd(ListNode head, int n) {
        remaining = n;
        return remove(head);
    }

    /** Returns the list that starts at node, without the target if it lies in there. */
    private ListNode remove(ListNode node) {
        if (node == null) {
            return null;
        }
        node.next = remove(node.next);   // everything behind this node first
        remaining--;
        return remaining == 0 ? node.next : node;
    }
}
```

#### Time complexity

**O(sz)**: one call per node, plus the one for `null`. Each does constant work.

#### Space complexity

**O(sz) auxiliary space** for the call stack: 31 open calls at the largest input, which is harmless. For lists with many thousands of nodes this would risk a `StackOverflowError`.

## 5. Comparison table

sz is the length of the list. Nothing depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Nodes in an array | O(sz) | O(sz) | O(sz) |
| 2. Count, then walk | O(sz) | O(sz) | O(1) |
| 3. Fixed gap | O(sz) | O(sz) | O(1) |
| Alternative: recursion | O(sz) | O(sz) | O(sz) call stack |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Nodes in an array | Positions from the end are a subtraction | Stores every node to use one | When you need many positions from the end |
| 2. Count, then walk | Easy to explain and hard to get wrong | Walks to the end once and then starts again | A good first answer, and good production code |
| 3. Fixed gap | One loop to the end, no length needed | The gap of n + 1 invites off-by-one mistakes | The answer to the follow-up |
| Alternative: recursion | Short, no dummy | O(sz) stack, a field that changes | When a recursive version is asked for |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** say Approach 2 first, in two sentences. It is correct and has the best complexity. Then give Approach 3, because the statement asks for one pass, and code that one.

**Is it optimal?** Yes. The position is counted from the end, and in a singly linked list the only way to find the end is to follow the links to it. As long as an algorithm has not seen the last node, it can't know which node is the n-th from the end. So at least sz links must be followed: an Ω(sz) lower bound. Both O(1)-space versions meet it up to a constant factor.

**When another one is better:** if the list object stores its length, as many library classes do, then Approach 2 without its first pass is the best choice.

**When to stop:** after Approach 3. Don't try to follow fewer links; the table in section 4 shows that there is nothing left to win.

## 7. Interview script: code it and test it

### What I say while coding

> "A dummy before the head, because the head might be the node that goes."

> "`lead` takes n + 1 steps. I write `i <= n` and say it out loud: I want the node *before* the target, so the gap is one more than n."

> "Then both move until `lead` is `null`. Not until `lead.next` is `null`; that would be one step too early."

> "Unlink with `trail.next = trail.next.next`, and return `dummy.next`. I don't return `head`, because it may be gone."

### Testing out loud

**Normal case:** `[1, 2, 3, 4, 5]`, `n = 2`. After the head start, `lead` is on 3. Three moves later `lead` is `null` and `trail` is on 3. Result `[1, 2, 3, 5]`.

**One node:** `[1]`, `n = 1`. `lead` takes two steps: to 1, then to `null`. `trail` is on the dummy. `dummy.next` becomes `null`. Result `[]`.

**Two nodes, remove the last:** `[1, 2]`, `n = 1`. `lead` goes to 2. One move: `lead` is `null`, `trail` is on 1. `1.next` becomes `null`. Result `[1]`.

**Two nodes, remove the first:** `[1, 2]`, `n = 2`. `lead` takes three steps and is `null`. No move. `dummy.next` becomes 2. Result `[2]`.

**Head of a longer list:** `[1, 2, 3, 4, 5]`, `n = 5`. `lead` takes six steps and is `null`. `trail` stays on the dummy. Result `[2, 3, 4, 5]`.

**Last node of a longer list:** `[1, 2, 3, 4, 5]`, `n = 1`. `lead` starts from 2. After four moves `trail` is on 4. Result `[1, 2, 3, 4]`.

**Repeated values:** `[7, 7, 7]`, `n = 2`. `trail` ends on the first 7, and the middle one is unlinked. Result `[7, 7]`. The values never took part in a decision.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Counting starts at 1, `n` is valid, the head may go |
| Two-pass solution | 2–3 min | Say it with its complexity; introduce the dummy |
| Fixed gap | 3–4 min | Why n + 1; draw the links back from `null` |
| Code | 3–4 min | Approach 3 |
| Test | 4–5 min | The example, one node, removing the head |
| Follow-ups | the rest | What one pass saves, invalid `n`, other fixed-gap problems |

Put your time into the size of the gap. If you can explain n + 1 with a drawing, the code follows.

**If you get stuck:**

1. Offer the two-pass version, and code it if the interviewer agrees. It is a complete, correct solution.
2. If the one-pass idea doesn't come, ask yourself: "When my walk ends in the right place, where is the end of the list, seen from there?" The answer is a distance, and that distance is the gap.
3. If you are not sure whether the gap is n or n + 1, test with `[1]` and `n = 1`. The predecessor is the dummy, and `null` is two links away. So it is n + 1.
4. If the head causes trouble, say so: "The first node has no predecessor." The dummy is the reply to that.

## 9. Interviewer challenges

### About the solution

#### Is your one-pass version really faster than two passes?

**What they are testing:** honesty. Many candidates claim that it halves the work.

**How to reason:** count followed links, not loops. Two references that walk side by side both do work.

**What I say:** "Not in the number of links. Two passes follow 2 · sz − n links, and the gap version follows one more than that. Both are O(sz). The real difference is that the gap version reaches the end only once and never needs the length. If the nodes came from a source I can read only once, I'd only have to remember the last n + 1 nodes."

**Nuance:** on very long lists, there can be an effect in memory. When n is small, `trail` visits nodes that `lead` touched a moment ago, so they are likely still in the processor's cache. That is a constant factor that depends on the machine. I'd mention it only if asked.

#### Why n + 1 and not n?

**What they are testing:** the off-by-one, which is the main risk here.

**How to reason:** say which node `trail` has to end on, and count its distance to `null`.

**What I say:** "The target is n links before `null`. In a singly linked list I can only remove the node *after* the one I stand on. So `trail` must stop one node earlier, n + 1 links before `null`. With a gap of n it would stand on the target and remove the node behind it."

**Nuance:** a gap of n also works if the loop runs while `lead.next != null`. Both are fine. Mixing the two conventions is not.

#### What does the dummy do here, and what if you leave it out?

**What they are testing:** whether you see which case it covers.

**How to reason:** look for the input where `trail` has nowhere to stand.

**What I say:** "If the head is the target, there is no node before it. The dummy is that node. Without it I'd add a check after the head start: if `lead` has run off the end, return `head.next`. That works too. The dummy puts both cases into one code path."

**Nuance:** it must be `dummy.next` that is returned. With `return head`, the code works for every input except the ones where the head is removed: `[1]` with `n = 1` comes back as `[1]`.

#### What if `n` could be larger than the list?

**What they are testing:** whether you know which line relies on the guarantee.

**How to reason:** follow the head start when the list is too short.

**What I say:** "Then `lead` would become `null` before it has finished its n + 1 steps, and the next `lead.next` throws a `NullPointerException`. The statement rules that out. If it didn't, I'd check for `null` inside the loop, and either return the list unchanged or throw an `IllegalArgumentException`. I'd ask which one you want."

**Nuance:** n = 0 would be a problem as well. The gap would be 1, `trail` would end on the last node, and `trail.next` is `null` there.

## 10. Follow-up questions the interviewer might ask

**"Return the n-th node from the end, don't remove it."**
Now `trail` should end on the target itself, so the gap is n, and no dummy is needed. O(sz) time, O(1) space.

**"Find the middle node."**
The distance is no longer fixed; it is half of an unknown length. So the speeds differ: one reference takes two steps while the other one takes one. O(sz) time, O(1) space. That is the first step of [[nc-reorder-list|Reorder List]].

**"Rotate the list to the right by k places."**
The last k nodes move to the front. Find the node before them with a gap, cut there, and link the old end to the old head. First take k modulo the length, which does need a count. O(sz) time, O(1) space.

**"Remove several positions, given as a list of numbers from the end."**
Count the length once and turn all numbers into positions from the front. Then remove them in one walk, using a `boolean` array of marks. O(sz) time and O(sz) space for q ≤ sz positions. Calling the function q times would cost O(q · sz), and the positions would shift after every removal.

**"The list is doubly linked and you have the tail."**
Walk n − 1 links back from the tail and unlink the node through its `prev` and `next`. O(n) time, O(1) space. [[nc-lru-cache|LRU Cache]] relies on this kind of removal.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the target instead of its predecessor.** Standing on the target is one node too far.
- **Claiming that one pass does half the work.** It follows one link more than the two passes together.
- **Forgetting that the head can be the target.** `n = sz` is allowed.
- **Comparing values.** `[7, 7, 7]` shows that a value doesn't identify a node.

### Implementation mistakes

> [!MISTAKE] A head start of n instead of n + 1
> With `i < n` in the first loop, `[1, 2, 3, 4, 5]` and `n = 2` give `[1, 2, 3, 4]`: the 5 is gone instead of the 4. With `n = 1` there is nothing behind the target, and the code throws a `NullPointerException`.

> [!MISTAKE] Returning `head`
> `[1, 2]` with `n = 2` returns `[1, 2]`, as if nothing had happened. `dummy.next` is right, but the old head still points at the rest.

- **Starting on `head` without a dummy.** With a head start of n and a loop on `lead.next != null`, most cases work. For `[1]` with `n = 1`, `lead` is already `null`, and reading `lead.next` throws a `NullPointerException`.
- **Mixing the conventions.** A head start of n + 1 together with `while (lead.next != null)` stops one step early. `[1, 2, 3, 4, 5]` with `n = 2` gives `[1, 2, 4, 5]`.
- **Counting from the front.** Removing the second node from the *start* turns example 1 into `[1, 3, 4, 5]`. With `[1, 2, 3]` and `n = 2` both directions agree, so that input would hide the mistake.

## 12. Pattern recognition

**The pattern:** two references at a fixed distance. The front one finds the end, and the distance turns that into a position. A dummy head gives the first node a predecessor.

**Signals in the problem statement:**

- "From the end", "last k", in a structure that can only be read forwards.
- "In one pass", or the length is not known.
- The head itself may be removed or replaced: use a dummy.

**Related problems in this list:**

- [[nc-linked-list-cycle|Linked List Cycle]]: two references again, but with different speeds instead of a fixed gap.
- [[nc-reorder-list|Reorder List]]: finds the middle with two speeds, then relinks.
- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: the dummy head as the start of an answer.
- [[nc-add-two-numbers|Add Two Numbers]]: a dummy head again, in front of a list of digits.
- [[nc-insert-greatest-common-divisors-in-linked-list|Insert Greatest Common Divisors in Linked List]]: the opposite step, putting a node in after the current one.
- [[nc-reverse-linked-list-ii|Reverse Linked List II]]: also needs the node *before* a position, and also protects the head with a dummy.

**Takeaway:** to change a node in a singly linked list, stand on the one before it; to find a place counted from the end, let a second reference run ahead by that distance.

## 13. 60-second revision card

**Key insight:** the node before the target is n + 1 links before `null`. Keep two references n + 1 links apart, and stop when the front one is `null`.

**Invariant:** `lead` is always n + 1 links ahead of `trail`.

**Complexity:** O(sz) time, O(1) auxiliary space. It follows about as many links as two passes do, but it needs no length.

**Code skeleton:**

```java title="Remove n-th from the end, core" fragment="public ListNode removeNthFromEnd(ListNode head, int n)"
ListNode dummy = new ListNode(0, head), lead = dummy, trail = dummy;
for (int i = 0; i <= n; i++) lead = lead.next;                   // gap n + 1
while (lead != null) { lead = lead.next; trail = trail.next; }
trail.next = trail.next.next;                                    // skip the target
return dummy.next;
```

**Main traps:**

- The gap is n + 1, because you need the predecessor.
- Start both references on the dummy, or removing the head breaks.
- Return `dummy.next`, never `head`.

**What to say in one breath:** "I need the node before the target, which is n + 1 links before the end. So one reference starts n + 1 links ahead of the other, both move together, and when the first one falls off the end, the second one is in place. A dummy covers removing the head. O(sz) time, O(1) space."
