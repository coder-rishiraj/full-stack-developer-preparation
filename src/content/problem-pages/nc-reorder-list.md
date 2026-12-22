---
problemId: nc-reorder-list
title: Reorder List
source: neetcode
sourceUrl: https://leetcode.com/problems/reorder-list/
difficulty: medium
patterns: [linked-list, fast-slow-pointers, two-pointers]
relatedLessons: [a4-fast-slow-pointers, a4-reversal, a4-merge-lists, a4-singly-linked-lists]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get `head`, the first node of a singly linked list. Rearrange the list so that it takes nodes from the two ends in turn: the first node, then the last, then the second, then the second-to-last, and so on, until all nodes are used.

With the nodes called L0, L1, …, Ln, the new order is L0, Ln, L1, Ln−1, L2, Ln−2, …

You may **not change the values** inside the nodes. Only the links may change. The method returns nothing: the caller keeps `head` and looks at the list afterwards.

**Example 1**

- Input: `head = [1, 2, 3, 4]`
- Output: the list is now `[1, 4, 2, 3]`
- Why: 1 from the front, 4 from the back, 2 from the front, 3 from the back.

**Example 2**

- Input: `head = [1, 2, 3, 4, 5]`
- Output: the list is now `[1, 5, 2, 4, 3]`
- Why: 1, 5, 2, 4, and then only the middle node 3 is left. It comes last.

**What the problem statement guarantees**

- The list has between 1 and 5 × 10^4 nodes, so it is never empty.
- 1 ≤ `Node.val` ≤ 1000. Values may repeat.
- Only the nodes themselves may be moved. Their values must stay as they are.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The new order is easy to say. The work is to change the links without losing a part of the list. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw five boxes with arrows. Then draw the arrows you want at the end, in another colour.
3. Describe any correct method first, even a slow one or one with extra memory.
4. Say what makes "take the last node" hard in this kind of list.
5. Write the code, and draw every link after every step for 5 nodes and for 4 nodes.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The front nodes are needed in the order in which the list gives them. The back nodes are needed in the opposite order. Where does one kind end and the other begin?

> [!HINT] Hint 2: the kind of tool you need
> If all nodes were in an array, two indices from both ends would do it. Without an array, you can make the back part readable from the end by turning its links around.

> [!HINT] Hint 3: almost the whole plan
> Find the middle with two pointers, one moving twice as fast as the other. Cut the list after the middle. Reverse the second part. Then put the two parts together, one node from each in turn, and save the next nodes before you overwrite a link.

**Check yourself before revealing the walkthrough**

- [ ] The last node of my result links to `null`
- [ ] My method works for 1, 2 and 3 nodes
- [ ] It works for an even and an odd number of nodes
- [ ] I never write to `val`
- [ ] I can say how much extra memory I use

## 3. Interview script: understand the problem (≈3 min)

**Me:** I take the nodes from the front and the back in turn, until they meet in the middle. The result is the same nodes in a new order. Do I return the new head?

**Interviewer:** You return nothing. The list is changed in place.

**Me:** The first node stays first, so the caller's `head` is still the right start. Can I solve it by writing the values in the new order into the nodes?

**Interviewer:** No. You may not change the values. Only the links.

**Me:** Then I move nodes. Is the list doubly linked? Is there a pointer to the last node?

**Interviewer:** Singly linked, and you only get the head.

**Me:** That's the difficulty then. I can reach the last node by walking, but I can't step back from it. Can the list be empty?

**Interviewer:** At least one node. At most 50,000.

**Me:** Let me do both lengths by hand. First four nodes:

```text
before     1 -> 2 -> 3 -> 4 -> null
after      1 -> 4 -> 2 -> 3 -> null
```

**Me:** And five:

```text
before     1 -> 2 -> 3 -> 4 -> 5 -> null
after      1 -> 5 -> 2 -> 4 -> 3 -> null
                               ^
                               the middle node ends the list
```

**Me:** In both cases the new last node was in the middle before, and it had a link to another node. It must get the link `null`. If I forget that, the list has a cycle.

**Interviewer:** Good point.

**Me:** I also see that the front half keeps its order: 1, 2, 3. The back half is turned round: 5, 4. That could be the key.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 5 × 10^4 nodes | Never empty, so `head.next` is safe to read. A quadratic method takes about 6 × 10^8 steps at the limit. A recursion with one call per node would be up to 5 × 10^4 calls deep. |
| 1 ≤ `Node.val` ≤ 1000 | The values play no role. They may repeat, so I must not use them to recognise a node. |
| Values must not be modified | Copying values into an array and writing them back in the new order is forbidden. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Nothing is returned | The first node must stay the first node. It does, since L0 comes first in the new order. |
| Singly linked, only `head` is given | Reaching the last node costs a walk, and there is no way back from it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input list has no cycle | The statement describes a list that ends. Otherwise the walk to the last node would not stop. |
| Nobody else reads the list during the call | The list is cut in two for a while. |

### Edge cases I will keep in mind

- One node: nothing to do.
- Two nodes: the order stays the same.
- Three nodes: the smallest list that changes.
- An even and an odd number of nodes: the middle is different.
- Equal values: the order of the nodes matters, although it cannot be seen in the values.

## 4. Think out loud: from first idea to best solution

> "I need the last node again and again. Walking to it each time is quadratic. An array of all nodes gives me both ends directly, for O(n) memory. To save the memory, I note that only the second half is needed backwards. So: find the middle, reverse the second half, and weave the two halves together. That's linear with O(1) memory."

### Approach 1: Walk to the last node each time (slow)

#### What I say out loud

> "I do what the statement says. Stand on the first node, walk to the last one, take it off, and put it behind the node I'm standing on. Then go on with the next front node. It needs no memory, but each walk is long, so it's quadratic."

#### Intuition

After the last node has moved behind the first, those two are in their final place. What is left is the same task on a list that is two nodes shorter.

#### Algorithm

1. `cur = head`.
2. While at least two nodes come after `cur`:
   - walk from `cur` to the node before the last one;
   - cut the last node off, and insert it between `cur` and `cur.next`;
   - set `cur` to the node after the inserted one.

#### Why it is correct

**Invariant:** the list up to and including `cur` is in its final order. From `cur` on, the remaining nodes are in their original order.

- One round puts the last remaining node behind `cur`. That is what the new order asks for. Then the next front node becomes `cur`.
- When `cur` has one node after it, or none, the rest is already in the right order.
- The node before the last one gets the link `null` in each round, so the list always ends.

#### Dry run

`1 -> 2 -> 3 -> 4 -> 5 -> null`

```text
start                1 -> 2 -> 3 -> 4 -> 5 -> null
                     cur

cut off 5            1 -> 2 -> 3 -> 4 -> null         5 -> null
5 links to 2         1 -> 2 -> 3 -> 4 -> null         5 -> 2
1 links to 5         1 -> 5 -> 2 -> 3 -> 4 -> null
                               cur

cut off 4            1 -> 5 -> 2 -> 3 -> null         4 -> null
4 links to 3         1 -> 5 -> 2 -> 3 -> null         4 -> 3
2 links to 4         1 -> 5 -> 2 -> 4 -> 3 -> null
                                         cur
```

Notice the order of the three writes. The moved node gets its new link before `cur` lets go of the rest. Otherwise the rest would be lost.

| Round | cur | Node before the last | last | List afterwards |
|---|---|---|---|---|
| 1 | 1 | 4 | 5 | 1, 5, 2, 3, 4 |
| 2 | 2 | 3 | 4 | 1, 5, 2, 4, 3 |
| end | 3 | | | nothing after 3: stop |

#### Java code

```java title="Approach 1: walk to the last node each time"
class Solution {
    public void reorderList(ListNode head) {
        ListNode cur = head;
        while (cur.next != null && cur.next.next != null) {   // three or more nodes from cur on
            ListNode beforeLast = nodeBeforeLast(cur);
            ListNode last = beforeLast.next;
            beforeLast.next = null;              // take the last node off the end
            last.next = cur.next;                // and put it between cur and cur.next
            cur.next = last;
            cur = last.next;                     // the next node of the front part
        }
    }

    private static ListNode nodeBeforeLast(ListNode node) {
        while (node.next.next != null) {
            node = node.next;
        }
        return node;
    }
}
```

#### Time complexity

**O(n²)**, where n is the number of nodes. Each round moves one node and shortens the rest by two, so there are about n/2 rounds. With m nodes left, the walk takes m − 2 steps. The sum is about n²/4. For n = 50,000 that is 624,975,000 steps, several seconds by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(1)**: a few references.

#### The bridge to the next approach

> "In each round I walk over almost the same nodes, only to find the last one. Then I need the one before it, and I walk again. The links go forward only, so I can't step back. But I could write down where every node is, once. With an array of nodes, the last one is at index n − 1, the one before at n − 2, and I can step back for free."

### Approach 2: Array of nodes, two pointers

#### What I say out loud

> "I put all nodes into a list by index. Then one index goes from the left, one from the right, and I link the nodes in turn: left to right, then right to the next left. At the end, the node where they meet gets the link `null`. O(n) time and O(n) memory."

#### Intuition

The array stores references to the nodes, not values. So setting `nodes.get(i).next` changes the real list. The old links are no longer needed after the array is filled, and it does no harm to overwrite them in any order. That makes this version the easiest to get right.

This is the two-pointer walk from both ends, as in [[nc-reverse-string|Reverse String]].

#### Algorithm

1. Put all nodes into `nodes`.
2. `left = 0`, `right = n − 1`. While `left < right`:
   - link `nodes[left]` to `nodes[right]`, and add 1 to `left`;
   - if `left == right`, stop;
   - link `nodes[right]` to `nodes[left]`, and subtract 1 from `right`.
3. Set the `next` of `nodes[left]` to `null`.

#### Why it is correct

**Invariant:** at the start of each round, the nodes outside `left..right` are linked in their final order, and the last of them links to `nodes[left]`.

- A round adds `nodes[left]` and then `nodes[right]` to the chain. That is the front-back order the statement wants.
- The indices move towards each other, so each node is added once.
- When they are equal, that node is the last one. For an odd length it is the middle node. For an even length it is the back node of the last pair. Setting its link to `null` ends the list.

#### Dry run

`1 -> 2 -> 3 -> 4 -> 5 -> null`. The array holds the nodes 1 to 5 at the indices 0 to 4.

| left | right | Link written | Chain so far |
|---|---|---|---|
| 0 | 4 | 1 → 5 | 1, 5 |
| 1 | 4 | 5 → 2 | 1, 5, 2 |
| 1 | 3 | 2 → 4 | 1, 5, 2, 4 |
| 2 | 3 | 4 → 3 | 1, 5, 2, 4, 3 |
| 2 | 2 | 3 → `null` | 1, 5, 2, 4, 3, end |

```text
index          0    1    2    3    4
node           1    2    3    4    5
               L                   R      write 1 -> 5
                    L              R      write 5 -> 2
                    L         R           write 2 -> 4
                         L    R           write 4 -> 3
                         LR               write 3 -> null
```

Notice the last line. Until then, node 3 still has its old link to node 4, and node 4 links to node 3. Without the last write, the list would go 4, 3, 4, 3, … forever.

#### Java code

```java title="Approach 2: array of nodes, two pointers"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public void reorderList(ListNode head) {
        List<ListNode> nodes = new ArrayList<>();
        for (ListNode node = head; node != null; node = node.next) {
            nodes.add(node);
        }
        int left = 0;
        int right = nodes.size() - 1;
        while (left < right) {
            nodes.get(left).next = nodes.get(right);
            left++;
            if (left == right) {
                break;                           // even length: the last two nodes are linked already
            }
            nodes.get(right).next = nodes.get(left);
            right--;
        }
        nodes.get(left).next = null;             // left == right: this node ends the list
    }
}
```

#### Time complexity

**O(n)** in the worst case: n nodes are added to the array, and at most n links are written. The array grows by copying, which costs O(n) in total.

#### Space complexity

**O(n)**: one reference per node, about 200 KB for 50,000 nodes with 4-byte references. The nodes themselves are not copied.

#### The bridge to the next approach

> "Time is linear now. The memory goes into an array of all nodes. Do I need all of it? For the front half, no: I read those nodes in list order, and `next` gives me that. Only the back half is read backwards. A stack of the back half would do, but that's still n/2 references. What I want is a back half whose links already go backwards. And I know how to do that without memory: reverse it. So I need the middle, a reversal, and a merge."

### Approach 3: Middle, reverse, weave (recommended)

#### What I say out loud

> "Three steps. First, slow and fast pointers find the end of the first half. Second, I cut the list there and reverse the second half. Third, I weave: one node from the first half, one from the second. Each step is one pass with a few variables, so O(n) time and O(1) memory."

#### Intuition

The new order reads the first half forwards and the second half backwards. After reversing the second half, both can be read forwards, and the task is to interleave two lists.

```text
original        1 -> 2 -> 3 -> 4 -> 5 -> null

two halves      1 -> 2 -> 3 -> null          4 -> 5 -> null
reversed        1 -> 2 -> 3 -> null          5 -> 4 -> null
woven           1 -> 5 -> 2 -> 4 -> 3 -> null
```

Each step is a known building block:

- **Middle:** when `fast` moves two links per round and `slow` one, `slow` is half-way when `fast` reaches the end. See [[a4-fast-slow-pointers|fast and slow pointers]].
- **Reverse:** turn each link round, one at a time. See [[a4-reversal|reversal]].
- **Weave:** like [[a4-merge-lists|merging two lists]], but strictly in turn, without comparing values.

#### Algorithm

1. `slow = fast = head`. While `fast.next` and `fast.next.next` exist, move `slow` one link and `fast` two. Now `slow` is the last node of the first half.
2. `second = slow.next`, then `slow.next = null`. Reverse `second`.
3. `first = head`. While `second` is not `null`:
   - save `first.next` and `second.next`;
   - link `first` to `second`, and `second` to the saved next node of `first`;
   - move both to their saved next nodes.

#### Why it is correct

**The middle.** After k rounds, `slow` is at index k and `fast` at index 2k. The loop stops when `fast` is on the last node (odd length) or on the one before it (even length).

- Odd length n = 2k + 1: the first half has k + 1 nodes, the second has k.
- Even length n = 2k + 2: both halves have k + 1 nodes.

So the first half has the same length as the second, or one node more. It is never shorter.

**The reversal.** The second half is now Ln, Ln−1, …, and ends with `null`. The first half ends with `null` because of the cut.

**The weave.** Invariant: at the start of each round, the finished part ends right before `first`, and it links to `first`. `first` and `second` are the heads of what is left of the two halves.

- One round adds the front node and then the back node. That is the required order.
- `second.next = firstNext` connects to the next front node, so the invariant holds again.
- The loop ends when the second half is used up. For an odd length, one node of the first half is left. It is already linked, and its own link is `null`. For an even length, the last back node was linked to `firstNext`, which is `null`. In both cases the list ends.

All nodes are used once, and no value is written.

**The 20-second version to say to the interviewer:**

> "The new order is the first half forwards and the second half backwards, in turn. So I find the middle with slow and fast, cut there, reverse the second half, and interleave. The first half is never shorter than the second, so there's always a front node for each back node. The cut puts a `null` at the end of the first half, so the result can't have a cycle."

#### Dry run

`1 -> 2 -> 3 -> 4 -> 5 -> null`

Step 1, the middle:

```text
start          1 -> 2 -> 3 -> 4 -> 5 -> null
               SF
round 1        1 -> 2 -> 3 -> 4 -> 5 -> null
                    S    F
round 2        1 -> 2 -> 3 -> 4 -> 5 -> null
                         S         F            fast.next is null: stop
```

Step 2, the cut and the reversal of `4 -> 5`:

```text
cut            1 -> 2 -> 3 -> null        4 -> 5 -> null
                                          cur             prev = null

after 4        1 -> 2 -> 3 -> null        null <- 4    5 -> null
                                                  prev cur

after 5        1 -> 2 -> 3 -> null        null <- 4 <- 5
                                                       prev, cur = null
```

Notice the middle picture: for a moment 4 and 5 are not connected at all. Only the variable `cur` still knows where 5 is.

Step 3, the weave:

```text
start          1 -> 2 -> 3 -> null        5 -> 4 -> null
               first                      second

round 1        1 -> 5 -> 2 -> 3 -> null   4 -> null
                         first            second

round 2        1 -> 5 -> 2 -> 4 -> 3 -> null
                                   first        second = null: stop
```

Notice that after each round the finished part already runs into the rest of the first half. So nothing is left to do when the second half is empty.

| Step | first | second | firstNext | secondNext | Links written |
|---|---|---|---|---|---|
| round 1 | 1 | 5 | 2 | 4 | 1 → 5, 5 → 2 |
| round 2 | 2 | 4 | 3 | `null` | 2 → 4, 4 → 3 |
| end | 3 | `null` | | | result: 1, 5, 2, 4, 3 |

#### Java code

```java title="Approach 3: middle, reverse, weave (recommended)"
class Solution {
    public void reorderList(ListNode head) {
        // 1. Find the last node of the first half.
        ListNode slow = head;
        ListNode fast = head;
        while (fast.next != null && fast.next.next != null) {
            slow = slow.next;
            fast = fast.next.next;
        }

        // 2. Cut there and reverse the second half.
        ListNode second = slow.next;
        slow.next = null;
        second = reverse(second);

        // 3. Weave: one node of the first half, one of the second.
        ListNode first = head;
        while (second != null) {
            ListNode firstNext = first.next;     // save both before overwriting them
            ListNode secondNext = second.next;
            first.next = second;
            second.next = firstNext;
            first = firstNext;
            second = secondNext;
        }
    }

    private static ListNode reverse(ListNode head) {
        ListNode prev = null;
        ListNode cur = head;
        while (cur != null) {
            ListNode next = cur.next;
            cur.next = prev;
            prev = cur;
            cur = next;
        }
        return prev;
    }
}
```

#### Time complexity

**O(n)** in the worst case. Finding the middle takes about n/2 rounds, the reversal about n/2, and the weave about n/2. That is about 1.5n rounds of constant work, or 75,000 for n = 50,000.

#### Space complexity

**O(1)**: a fixed number of references. The reversal is a loop, not a recursion, so there is no call stack to count.

## 5. Comparison table

n is the number of nodes.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk to the last node | O(n²) | O(n²) | O(1) |
| 2. Array of nodes | O(n) | O(n) | O(n) |
| 3. Middle, reverse, weave | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk to the last node | Follows the statement word by word | About 6 × 10^8 steps at the limit | As the baseline, or for very short lists |
| 2. Array of nodes | No link can get lost; short proof | O(n) memory | When memory does not matter, or as a safe answer first |
| 3. Middle, reverse, weave | Linear, O(1) memory | Three steps, each with its own way to go wrong | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It is linear, needs no extra memory, and it shows three standard list techniques in one problem. This is usually what the interviewer wants to see.

**Say Approach 2 first.** It takes one minute to explain, and it is correct. If the interviewer is happy with O(n) memory, it is a fine solution, with fewer ways to fail.

**Is it optimal?** Yes, up to the constant. For three or more nodes, at most one node keeps its old link: only the front node of an even list's middle pair. So at least n − 1 links have to be written, and that is an Ω(n) lower bound for every input with n ≥ 3. The memory is constant.

**Where to stop:** at Approach 3. Doing the reversal and the search for the middle in one loop saves nothing important and makes the code harder to check.

## 7. Interview script: code it and test it

### What I say while coding

> "I use the guard with `fast.next` and `fast.next.next`. Then slow stops at the end of the first half, which is where I need to cut. The list has at least one node, so `fast` is never `null`."

> "I take `second = slow.next` first and cut afterwards. In the other order I would lose the second half."

> "The reversal goes into its own method. I have written it many times, and it keeps the main method readable."

> "In the weave I save both next nodes at the top. After that I can overwrite links in any order."

> "The loop runs while `second` is not `null`, because the second half is never the longer one."

### Testing out loud

**Normal case, odd length:** `[1, 2, 3, 4, 5]`, traced in section 4. Result `1, 5, 2, 4, 3`.

**Even length:** `[1, 2, 3, 4]`. After round 1, `slow` is 2 and `fast` is 3. `fast.next.next` is `null`, so the loop stops.

```text
cut            1 -> 2 -> null             3 -> 4 -> null
reversed       1 -> 2 -> null             4 -> 3 -> null
round 1        1 -> 4 -> 2 -> null        3 -> null
round 2        1 -> 4 -> 2 -> 3 -> null
```

In round 2, `firstNext` is `null`, and 3 gets that as its link. Result `1, 4, 2, 3`.

**One node:** `fast.next` is `null`, so `slow` stays on the node. `second` is `null`, and reversing `null` gives `null`. The weave does not run. The list is still `1`.

**Two nodes:** `fast.next.next` is `null`, so `slow` stays on 1. The halves are `1` and `2`. One round links 1 to 2 and 2 to `null`. The list is `1, 2`, as before.

**Three nodes:** `slow` is 2, the halves are `1, 2` and `3`. One round links 1 to 3 and 3 to 2. The list is `1, 3, 2`.

**Equal values:** `[7, 7, 7, 7]`. The values look the same before and after. The code never compares values, so it works as for `[1, 2, 3, 4]`. My tests compare the node objects, to see that they really moved.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | In place, no value changes, singly linked; draw 4 and 5 nodes |
| Baseline and array | 5 min | Quadratic walk, then the array of nodes with its cost |
| The three steps | 5 min | Why the second half must be reversed, and where to cut |
| Code | 10 min | Middle, reverse, weave, about 30 lines |
| Test | 8 min | 5 nodes with all links drawn, then 4, 2 and 1 |
| Challenges | 6 min | The cut, the guard, the memory |
| Follow-ups | 8 min | Restore the list, palindrome check |

Spend your time on the drawings. Most errors here are single links, and they are easy to see in a picture and hard to see in code.

**If you get stuck:** write the three steps as three method calls and fill them in one by one. If the reversal does not come to mind, code Approach 2 completely. If the weave confuses you, draw two rows of boxes, and number the arrows in the order in which you write them.

## 9. Interviewer challenges

### About the links

#### Why do you have to cut the list after the middle?

**What they are testing:** whether you know which old links survive your changes.

**How to reason:** follow the link of `slow` when the cut is missing.

**What I say:** "Slow is the last node of the first half, and its link still goes to the first node of the second half. After the reversal, that is the last node of the second half. In the weave it gets linked in front of slow. Then the two point to each other. For 1 to 5 I get 1, 5, 2, 4, 3, 4, 3, and so on without an end. The cut removes that link."

**Nuance:** some solutions cut later, by setting the last node's link to `null` at the very end. That works too, but you must then know which node is last. Cutting first is easier to check.

#### Which middle do you need for an even length? Does it matter?

**What they are testing:** whether you chose the guard on purpose.

**How to reason:** compare the lengths of the halves for both guards, and check what the weave needs.

**What I say:** "The weave needs a first half that is not shorter than the second. My guard gives two equal halves for an even length. The other common guard, `fast != null && fast.next != null`, stops one node later. Then the first half has two nodes more. That also works here, because the extra nodes are already in the right order at the end. I prefer equal halves, since they are easier to argue about."

**Nuance:** I ran both guards on lists of 1 to 6 nodes, and both gave the right order. It would be different if the guard made the first half shorter: the weave would run out of front nodes.

### About trade-offs

#### Could you write it recursively?

**What they are testing:** whether you count the call stack, and think about its depth.

**How to reason:** a recursion could go to the end of the list and link the back nodes on the way back. It needs one open call for each node it has to come back to.

**What I say:** "Yes. The recursion reaches the end first, and on the way back it has the nodes in reverse order, which is what I need. But that uses O(n) stack instead of an array. With 50,000 nodes the calls would be very deep, and whether the stack is large enough depends on the JVM's settings. So it has the memory cost of Approach 2 and an extra risk. I'd stay with loops."

**Nuance:** the same holds for a recursive reversal of the second half: up to 25,000 nested calls.

#### Why not put the values into an array and write them back in the new order?

**What they are testing:** whether you read the rule, and why such a rule makes sense.

**How to reason:** think about who else may hold a reference to a node.

**What I say:** "The statement forbids it. In real code there is a reason too: other parts of the program may hold references to nodes. If I move the values, their node suddenly means something else. If I move the nodes, each node keeps its identity."

**Nuance:** a checker that only prints the values could not tell the difference. That doesn't make it a valid answer, and an interviewer will see it in the code.

## 10. Follow-up questions the interviewer might ask

**"Undo it: given the reordered list, restore the original."**
Split the list by position: nodes at even indices form the first half, nodes at odd indices form the reversed second half. Reverse the second list and append it to the first. O(n) time, O(1) space.

**"Check whether a linked list is a palindrome, with O(1) memory."**
Use the first two steps: find the middle and reverse the second half. Then compare the values of both halves instead of weaving them. Reverse the second half back at the end, so the caller's list is unchanged. O(n) time, O(1) space.

**"What if the list is doubly linked and you also get the tail?"**
Then no reversal is needed. One pointer walks from the head, one from the tail, and you link them in turn as in Approach 2, saving the next and previous nodes first. O(n) time, O(1) space. Each `prev` link must be set as well.

**"The nodes must not be changed. Return a new list in the new order."**
Use the array of Approach 2 and create a new node for each step. O(n) time and O(n) space, and the output needs O(n) anyway.

**"Take two nodes from the front, then one from the back, and so on."**
The array version only needs a different order of index moves: O(n) time, O(n) space. With O(1) memory, cut after about two thirds of the list, reverse the rest, and weave two nodes against one.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only at the values.** Swapping values gives the right print-out and breaks the rule.
- **Calling the array version O(1) because no node is copied.** The array holds n references. That is O(n) memory.
- **Forgetting the new end of the list.** Every method here must give one node the link `null` that did not have it before.

### Implementation mistakes

> [!MISTAKE] No cut after the middle
> Without `slow.next = null`, the list `[1, 2, 3, 4, 5]` becomes 1, 5, 2, 4, 3, 4, 3, 4, … It never ends. For `[1, 2, 3, 4]` the node 3 links to itself (verified). The method itself returns normally. The program hangs later, when somebody walks over the list.

- **Not saving `first.next`.** With `first.next = second; second.next = first.next;`, the second line reads the link that was overwritten one line earlier. It links the node to itself: 1, 5, 5, 5, … (verified).
- **`while (first != null)` in the weave.** For an odd length, the first half has one node more. In the last round `second` is `null`, and `second.next` throws a `NullPointerException`. With 5 nodes it fails, with 4 it works (verified).
- **No `null` at the end in Approach 2.** `[1, 2, 3, 4, 5]` ends in 4, 3, 4, 3, … With two nodes the result is still right, so that test does not show the bug (verified).
- **No cut in Approach 1.** If the node before the last one keeps its link, the moved node is still reachable from it. The list is a cycle, and the next search for the last node never stops (verified: I ended the run after 60 seconds).

## 12. Pattern recognition

**The pattern:** a singly linked list that has to be read from both ends. Split it at the middle, reverse the second half, and walk over both halves together.

**Signals in the problem statement:**

- "First, last, second, second-to-last", or any rule that pairs node i with node n − 1 − i.
- "In place", "do not change the values", O(1) memory.
- You get only the head of a singly linked list.

**Related problems in this list:**

- [[nc-reverse-linked-list|Reverse Linked List]]: step 2 alone.
- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: step 3 with a comparison instead of strict turns.
- [[nc-linked-list-cycle|Linked List Cycle]]: the same two speeds with another question. It also describes the bug you get when the cut is missing.
- [[nc-reverse-nodes-in-k-group|Reverse Nodes In K Group]]: cutting, reversing and reconnecting, many times in one list.
- [[nc-valid-palindrome|Valid Palindrome]]: pairs from both ends, on a string where stepping back is free.

**Takeaway:** a singly linked list cannot be read backwards, but half of it can be turned round in O(n) time and O(1) memory.

## 13. 60-second revision card

**Key insight:** the new order is the first half forwards and the second half backwards, in turn. Reverse the second half and interleave.

**Invariant:** in the weave, the finished part links to `first`, and the first half is never shorter than the second.

**Complexity:** O(n) time, O(1) memory. With an array of nodes: O(n) time, O(n) memory.

**Code skeleton:**

```java title="Reorder List, the body of the method" fragment="public void reorderList(ListNode head)"
ListNode slow = head, fast = head;
while (fast.next != null && fast.next.next != null) {
    slow = slow.next;
    fast = fast.next.next;
}
ListNode cur = slow.next, second = null;
slow.next = null;                                  // cut
while (cur != null) {                              // reverse the second half
    ListNode next = cur.next;
    cur.next = second;
    second = cur;
    cur = next;
}
for (ListNode first = head; second != null; ) {    // weave
    ListNode firstNext = first.next, secondNext = second.next;
    first.next = second;
    second.next = firstNext;
    first = firstNext;
    second = secondNext;
}
```

**Main traps:**

- Cut after the middle, or the result has a cycle.
- Save both next nodes before writing a link.
- Weave while `second` is not `null`.

**What to say in one breath:** "Slow and fast find the end of the first half. I cut there, reverse the second half, and interleave the two, one node from each. The first half is never shorter, so the loop runs until the second half is empty. The cut makes sure the list ends. O(n) time, O(1) memory, and no value is touched."
