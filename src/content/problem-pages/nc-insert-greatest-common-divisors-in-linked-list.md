---
problemId: nc-insert-greatest-common-divisors-in-linked-list
title: Insert Greatest Common Divisors in Linked List
source: neetcode
sourceUrl: https://leetcode.com/problems/insert-greatest-common-divisors-in-linked-list/
difficulty: medium
patterns: [math-geometry, linked-list]
relatedLessons: [a4-singly-linked-lists, a1-time-complexity, a14-manual-testing, a14-edge-cases]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get the head of a singly linked list of positive integers. Between every two neighbouring nodes, put one new node. Its value is the **greatest common divisor** of the two neighbours: the largest positive integer that divides both without a remainder. Return the resulting list.

**Example 1**

- Input: `head = [18, 6, 10, 3]`
- Output: `[18, 6, 6, 2, 10, 1, 3]`
- Why: the greatest common divisor of 18 and 6 is 6, of 6 and 10 it is 2, and of 10 and 3 it is 1. Each one lands between its two numbers. The first 6 in the output is new, the second 6 is the original node.

**Example 2**

- Input: `head = [7]`
- Output: `[7]`
- Why: there is only one node, so there is no pair and nothing to insert.

**What the problem statement guarantees**

- The list has between 1 and 5000 nodes, so it is never empty.
- 1 ≤ `Node.val` ≤ 1000. There are no zeros and no negative numbers.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. There are two small jobs in this problem. Solve them separately, then put them together.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Job one: write a method that returns the greatest common divisor of two numbers. Any correct method will do at first.
3. Job two: draw `18 -> 6` with arrows, and insert a box between them. Write down which arrow you draw first and which one second.
4. Put both together, and trace the result on `[18, 6, 10, 3]` and on `[7]`.

> [!HINT] Hint 1: a small nudge
> The value you insert depends only on two neighbouring original nodes. So one walk along the list is enough. After an insertion, where does the next original pair start?

> [!HINT] Hint 2: the kind of tool you need
> Inserting a node after a known node takes two link changes, and their order matters. For the value there is a very old method: the common divisors of two numbers do not change when you replace the larger one by its remainder after division by the smaller one.

> [!HINT] Hint 3: almost the whole plan
> Keep `cur` on an original node. While it has a next node: compute the divisor by repeating "(a, b) becomes (b, a mod b)" until b is 0. Create the new node with its `next` set to `cur.next`, then set `cur.next` to the new node. Move `cur` two links forward, onto the next original node.

**Check yourself before revealing the walkthrough**

- [ ] A single node comes back unchanged
- [ ] My loop ends, and I can say why
- [ ] I set the new node's link before I change the old one, and I know what happens otherwise
- [ ] No inserted node is ever used to compute another inserted value
- [ ] I can say how many steps my divisor method needs for 1000 and 999

## 3. Interview script: understand the problem (≈3 min)

**Me:** For every two neighbours in the original list, I insert one node with their greatest common divisor. The pairs are the *original* neighbours, so an inserted node is never part of a pair?

**Interviewer:** Right. Only the original nodes form pairs.

**Me:** So a list of n nodes grows by n − 1 nodes. Can the list be empty?

**Interviewer:** No, there is at least one node.

**Me:** Good, then the head always exists. And it stays the head, because I only insert between nodes. Are the values positive?

**Interviewer:** Yes, from 1 to 1000.

**Me:** That helps: the divisor of two positive numbers always exists and is at least 1, so I don't need a rule for zero. May I change the list I'm given, or do you want a new one?

**Interviewer:** What would you prefer?

**Me:** To insert into the given list. That's what "insert" says, and it only needs memory for the new nodes.

**Interviewer:** Fine.

**Me:** Let me do the example by hand. 18 and 6: 6 divides 18, so the answer is 6. 6 and 10: the divisors of 6 are 1, 2, 3, 6; those that also divide 10 are 1 and 2; so it's 2. 10 and 3: 3 is prime and doesn't divide 10, so it's 1. The list becomes 18, 6, 6, 2, 10, 1, 3.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 5000 nodes | The head is never `null`, so I can read `head.next` at once. There are at most 4999 pairs. |
| 1 ≤ `Node.val` ≤ 1000 | Every pair has a greatest common divisor of at least 1. A slow method that tries up to 1000 candidates per pair costs about 5 × 10^6 tries in total, so even that would be fast enough here. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Pairs are made of original nodes only | After an insertion I must step over the new node. |
| I may insert into the given list | No copy of the original nodes is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Nobody else walks the list while I change it | In the middle of the work, only a part of the list has its new nodes. |
| The list has no cycle | It is given as a list with an end. My loop relies on reaching the last node. |

### Edge cases I will keep in mind

- One node: no pair, so nothing changes.
- Two nodes: one insertion, and the smallest case where the loop runs.
- Equal neighbours: the divisor is the number itself.
- Neighbours with no common divisor except 1, such as 5 and 8.
- One neighbour divides the other, in both orders: 3 and 12, or 18 and 6.
- A neighbour equal to 1: the divisor is 1.
- The largest values: 1000 and 1000, and 1000 and 999.

## 4. Think out loud: from first idea to best solution

> "Two independent questions. How do I compute a greatest common divisor? And how do I get the new nodes into the list? The naive answers are: try all candidates, and build a new list. I'll improve the list part first and the arithmetic second."

Throughout, **n** is the number of nodes in the given list, and **V** is the largest possible value, here 1000. I write **gcd** for "greatest common divisor".

### Approach 1: Build a new list, try every candidate

#### What I say out loud

> "The gcd of a and b can't be larger than the smaller of the two. So I start there and count down until I find a number that divides both. For the list, I play safe: I don't touch the input and write a new list, value, gcd, value, gcd. That's O(n · V) time and O(n) memory for copies I may not need."

#### Intuition

Both parts follow the definition word by word. "Largest number that divides both": try from the largest possible one downwards, and the first hit is the answer. "A list with extra values in between": write the values down in the right order.

#### Algorithm

1. Create the first node of the new list with the head's value. `tail` is the last node of the new list.
2. For every pair of neighbours in the old list:
   - find their gcd by counting down from the smaller value;
   - append a node with the gcd, then a node with the second value of the pair.
3. Return the first node of the new list.

#### Why it is correct

- **The gcd is right.** A common divisor can't exceed the smaller number. The countdown visits every candidate from there, largest first. So the first number that divides both is the greatest one. It always stops, because 1 divides everything.
- **The order is right.** Every pair adds its gcd and then its second value. So each gcd stands between the two values it came from.

#### Dry run

`head = [18, 6, 10, 3]`. The new list starts as `18`.

| Pair number | Pair | Candidates tried | gcd | New list so far |
|---|---|---|---|---|
| 1 | (18, 6) | 6 yes | 6 | 18, 6, 6 |
| 2 | (6, 10) | 6 no, 5 no, 4 no, 3 no, 2 yes | 2 | 18, 6, 6, 2, 10 |
| 3 | (10, 3) | 3 no, 2 no, 1 yes | 1 | 18, 6, 6, 2, 10, 1, 3 |

When it is finished, there are two lists in memory:

```text
old list, unchanged     18 -> 6 -> 10 -> 3 -> null

new list, all new       18 -> 6 -> 6 -> 2 -> 10 -> 1 -> 3 -> null
                              ^         ^          ^
                              the three gcd nodes
```

Seven new nodes were created, although only three values are new. The other four are copies.

#### Java code

```java title="Approach 1: new list, try every candidate"
class Solution {
    public ListNode insertGreatestCommonDivisors(ListNode head) {
        ListNode first = new ListNode(head.val);     // the list has at least one node
        ListNode tail = first;
        for (ListNode cur = head; cur.next != null; cur = cur.next) {
            tail = append(tail, gcdByTrying(cur.val, cur.next.val));
            tail = append(tail, cur.next.val);       // a copy of the original value
        }
        return first;
    }

    /** Adds a new node behind tail and returns it as the new tail. */
    private ListNode append(ListNode tail, int val) {
        tail.next = new ListNode(val);
        return tail.next;
    }

    /** The largest number that divides both: count down from the smaller one. */
    private int gcdByTrying(int a, int b) {
        int d = Math.min(a, b);
        while (a % d != 0 || b % d != 0) {
            d--;                                     // stops at 1 at the latest
        }
        return d;
    }
}
```

#### Time complexity

**O(n · V)** in the worst case: n − 1 pairs, and up to min(a, b) candidates for each. The worst pair in the allowed range is 1000 and 999. They share only the divisor 1, so the countdown tries all 999 numbers. A full list of such pairs needs about 4999 × 999 ≈ 5 × 10^6 candidates, with one or two divisions each. At a rough 10^8 simple operations per second, that is well below a second. It is not too slow here. It is wasteful.

#### Space complexity

**O(n) auxiliary space** for the n copied nodes. The n − 1 gcd nodes are part of the answer itself.

#### The bridge to the next approach

> "Of the 2n − 1 nodes I create, n are copies of nodes that already exist. Why? Because I was afraid to touch the input. But look at what changes for an original node: only its `next`. And inserting behind a node I'm standing on takes two link changes. So I can leave the original nodes where they are and create only the gcd nodes."

### Approach 2: Insert into the given list, still trying every candidate

#### What I say out loud

> "I walk with `cur` over the original nodes. For the pair `cur` and `cur.next`, I create the gcd node. It points at `cur.next` first, and only then do I let `cur` point at it. Then I move `cur` past the new node to the next original one. No copies: O(1) extra memory besides the new nodes. The gcd is still the slow one."

#### Intuition

Think of a chain of people where everyone holds the next person's hand. A newcomer first takes the hand of the person on the right. Then the person on the left lets go and takes the newcomer's hand. If the left person lets go first, the right half of the chain walks away.

A **dummy head**, an extra node in front of the list, is not needed on this page. It helps when the first node can change or doesn't exist yet, as in [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]] and [[nc-remove-nth-node-from-end|Remove Nth Node From End]]. Here the first node stays first, and there always is one.

#### Algorithm

1. `cur = head`.
2. While `cur.next` is not `null`:
   - `mid` = a new node with the gcd of `cur.val` and `cur.next.val`;
   - `mid.next = cur.next`;
   - `cur.next = mid`;
   - `cur = mid.next`, which is the next original node.
3. Return `head`.

#### Why it is correct

**Invariant:** at the top of the loop, `cur` is an original node. Everything before it is finished, and everything from `cur` on is still the original list.

- At the start nothing is finished and `cur` is the first node, so it holds.
- One round inserts exactly one node between `cur` and its original neighbour. Then `cur` moves to that neighbour, and what lies behind it has not been touched. So it holds again.
- `cur` moves over original nodes only. So no inserted value is ever used in a pair.
- The loop stops when `cur` is the last original node. There is one round for each of the n − 1 pairs.

#### Dry run

`head = [18, 6, 10, 3]`. Inserted nodes are shown in parentheses.

First, one insertion in slow motion. This is round 1, with `cur` on 18:

```text
before
18 -> 6 -> 10 -> 3 -> null
cur

mid.next = cur.next       both 18 and (6) now point at the same node 6
following cur:   18 -> 6 -> 10 -> 3 -> null
following mid:  (6) -> 6 -> 10 -> 3 -> null

cur.next = mid, then cur = mid.next
18 -> (6) -> 6 -> 10 -> 3 -> null
      mid    cur
```

The middle picture is the important one. For a moment two nodes point at the original 6. That is what keeps the rest of the list reachable while `cur.next` changes.

All three rounds:

| Round | `cur` | `cur.next` | gcd | List after the round | `cur` moves to |
|---|---|---|---|---|---|
| 1 | 18 | 6 | 6 | 18 -> (6) -> 6 -> 10 -> 3 -> null | 6 |
| 2 | 6 | 10 | 2 | 18 -> (6) -> 6 -> (2) -> 10 -> 3 -> null | 10 |
| 3 | 10 | 3 | 1 | 18 -> (6) -> 6 -> (2) -> 10 -> (1) -> 3 -> null | 3 |

Now `cur` is 3 and has no next node, so the loop ends. The result is `[18, 6, 6, 2, 10, 1, 3]`.

#### Java code

```java title="Approach 2: insert in place, try every candidate"
class Solution {
    public ListNode insertGreatestCommonDivisors(ListNode head) {
        ListNode cur = head;
        while (cur.next != null) {
            ListNode mid = new ListNode(gcdByTrying(cur.val, cur.next.val));
            mid.next = cur.next;     // first hold on to the rest of the list
            cur.next = mid;          // then let cur point at the new node
            cur = mid.next;          // the next original node
        }
        return head;
    }

    /** The largest number that divides both: count down from the smaller one. */
    private int gcdByTrying(int a, int b) {
        int d = Math.min(a, b);
        while (a % d != 0 || b % d != 0) {
            d--;                     // stops at 1 at the latest
        }
        return d;
    }
}
```

#### Time complexity

**O(n · V)** in the worst case, as before. The list work is now three assignments per pair, but the countdown still tries up to 999 candidates.

#### Space complexity

**O(1) auxiliary space**: `cur`, `mid` and the loop variable. The n − 1 new nodes are the required output.

#### The bridge to the next approach

> "The list part is done: one step per pair, and no copies. What is left is the countdown. For 1000 and 999 it asks 999 questions, and each 'no' teaches me nothing about the next candidate. Can one division tell me more? Take 10 and 6. 10 is 6 plus 4. If a number divides 10 and 6, it also divides their difference, 4. And if it divides 6 and 4, it also divides their sum, 10. So the pairs (10, 6) and (6, 4) have exactly the same common divisors. I may replace the larger number by its remainder, and the numbers shrink fast."

### Approach 3: Insert in place, with Euclid's algorithm (recommended)

#### What I say out loud

> "The same walk. For the gcd I use Euclid's algorithm: while b isn't zero, replace the pair (a, b) by (b, a mod b). The common divisors stay the same in every step, and when b is zero, the answer is a. It takes a number of steps that grows with the logarithm of the values, at most 15 divisions here. In total O(n log V) time and O(1) extra memory."

#### Intuition

You want the largest tile that measures two lengths exactly, say 10 and 6. Lay the 6 along the 10. It fits once, and 4 is left over. A tile that measures both 10 and 6 must also measure those 4 left over. So ask the same question for 6 and 4. There, 2 is left over. Then 4 and 2: nothing is left over, so 2 measures everything.

```text
10 = 1 * 6 + 4      common divisors of (10, 6) = common divisors of (6, 4)
 6 = 1 * 4 + 2      common divisors of (6, 4)  = common divisors of (4, 2)
 4 = 2 * 2 + 0      2 divides 4, so the answer is 2
```

Read the last column downwards: the numbers get smaller, but the set of common divisors never changes. This is **Euclid's algorithm**. The remainder of a division, `a % b` in Java, is also called "a mod b".

#### Algorithm

The walk is the one from Approach 2. For the gcd of a and b:

1. While `b != 0`: compute `r = a % b`, then set `a = b` and `b = r`.
2. Return `a`.

It doesn't matter which number is larger. If a < b, then `a % b` is a itself, so the first step swaps the two.

#### Why it is correct

**The gcd never changes.** Write a = q · b + r, where r is the remainder.

- If d divides a and b, it also divides a − q · b, which is r. So d divides b and r.
- If d divides b and r, it also divides q · b + r, which is a. So d divides a and b.

The pairs (a, b) and (b, r) have the same common divisors, and so the same greatest one.

**It ends.** The remainder is always smaller than b, and it is never negative for these inputs. So b falls in every step until it is 0.

**The end is right.** Every number divides 0, since 0 = 0 · d. So the common divisors of a and 0 are the divisors of a, and the greatest of them is a.

The list part is correct for the reasons given in Approach 2.

**The 25-second version to say to the interviewer:**

> "I stand on an original node, compute the gcd with its neighbour, link the new node to the neighbour first and then to me, and move on to the neighbour. So only original nodes form pairs. For the gcd, a common divisor of a and b also divides the remainder a mod b, and the other way around. So I can replace (a, b) by (b, a mod b) until b is zero. That's a logarithmic number of divisions."

#### Dry run

The walk and the links are those of Approach 2. What is new is how each gcd is found. For `head = [18, 6, 10, 3]`:

| Pair | a | b | a % b | What happens |
|---|---|---|---|---|
| (18, 6) | 18 | 6 | 0 | 6 divides 18, continue with (6, 0) |
| | 6 | 0 | stop | b is 0, so the gcd is 6 |
| (6, 10) | 6 | 10 | 6 | a is the smaller one: this step swaps them |
| | 10 | 6 | 4 | continue with (6, 4) |
| | 6 | 4 | 2 | continue with (4, 2) |
| | 4 | 2 | 0 | 2 divides 4 |
| | 2 | 0 | stop | the gcd is 2 |
| (10, 3) | 10 | 3 | 1 | continue with (3, 1) |
| | 3 | 1 | 0 | 1 divides 3 |
| | 1 | 0 | stop | the gcd is 1 |

And the list after each round, with `mid` and `cur` where the code leaves them:

```text
start
18 -> 6 -> 10 -> 3 -> null
cur

after round 1, gcd(18, 6) = 6
18 -> (6) -> 6 -> 10 -> 3 -> null
      mid    cur

after round 2, gcd(6, 10) = 2
18 -> (6) -> 6 -> (2) -> 10 -> 3 -> null
                  mid    cur

after round 3, gcd(10, 3) = 1
18 -> (6) -> 6 -> (2) -> 10 -> (1) -> 3 -> null
                               mid    cur
```

Notice that `cur` never stops on a node in parentheses. To the left of `cur` everything is finished. To the right the list looks as it did at the start.

The difference to the countdown shows on hard pairs. For 1000 and 999, Euclid needs two divisions: 1000 % 999 = 1, then 999 % 1 = 0. The countdown needed 999 candidates.

#### Java code

```java title="Approach 3: insert in place, Euclid's algorithm (recommended)"
class Solution {
    public ListNode insertGreatestCommonDivisors(ListNode head) {
        ListNode cur = head;
        while (cur.next != null) {
            ListNode mid = new ListNode(gcd(cur.val, cur.next.val));
            mid.next = cur.next;     // first hold on to the rest of the list
            cur.next = mid;          // then let cur point at the new node
            cur = mid.next;          // the next original node
        }
        return head;
    }

    /** Euclid: (a, b) and (b, a % b) have the same common divisors. */
    private int gcd(int a, int b) {
        while (b != 0) {
            int r = a % b;
            a = b;
            b = r;
        }
        return a;
    }
}
```

#### Time complexity

**O(n log V)** in the worst case.

- There are n − 1 pairs, and the list work for each is constant.
- For the gcd, look at two steps together. When a ≥ b, the remainder a mod b is less than half of a. (If b is at most half of a, the remainder is below b. If b is more than half of a, the remainder is a − b.) So after two steps the first number has more than halved. That can happen only about log₂ V times.
- I checked every pair up to 1000: the most expensive one is (610, 987), with 15 divisions. These are neighbouring Fibonacci numbers, where every quotient is as small as possible.

So 5000 nodes need at most 4999 × 15 ≈ 75,000 divisions, against about 5 × 10^6 candidates in the countdown.

#### Space complexity

**O(1) auxiliary space**: a few variables. The loop form of Euclid's algorithm needs no call stack. The n − 1 inserted nodes are the output.

## 5. Comparison table

n is the number of given nodes, V the largest value (1000).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. New list, try candidates | depends on the values, at most O(n · V) | O(n · V) | O(n) for copied nodes |
| 2. In place, try candidates | depends on the values, at most O(n · V) | O(n · V) | O(1) |
| 3. In place, Euclid | O(n log V) | O(n log V) | O(1) |

There is no "expected" case in the sense of chance here: the running time depends only on the values. The countdown is fast when the gcd is close to the smaller number, and slow when the gcd is small.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. New list, try candidates | Follows the definition, the input stays untouched | Copies n nodes, slow gcd | When the caller needs the old list as well |
| 2. In place, try candidates | No copies, no number theory needed | Up to 999 tries per pair | When you can't recall Euclid's algorithm; it passes at these limits |
| 3. In place, Euclid | Fast for any values, no copies, short | You should be able to explain why it works | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If Euclid's algorithm does not come to you, write Approach 2, say its cost, and note that 5 × 10^6 tries are fine for these limits. Then derive Euclid from "a common divisor also divides the remainder". A working answer first is better than a silent search for a formula.

**Is it optimal?** For the list part, yes. The answer has n − 1 new nodes that must be created, so there is an Ω(n) lower bound. For the arithmetic, Euclid's algorithm is what everybody uses for numbers of this size. With V = 1000 the logarithm is at most 15 divisions, so in practice the whole thing is linear.

**When another one is better:** if the original list must survive, use the list-building of Approach 1 together with Euclid's gcd.

**When to stop:** right after Approach 3. A table with all gcds up to 1000 would have a million entries to fill, for at most 4999 questions. That is more work, not less.

## 7. Interview script: code it and test it

### What I say while coding

> "`cur` starts at the head. The loop condition is `cur.next != null`, because I need a pair. The list is never empty, so reading `cur.next` is safe."

> "I create the new node, link it to the rest, and only then change `cur.next`. In the other order I would lose the rest of the list."

> "Then `cur = mid.next`. I skip the inserted node, because pairs are made of original nodes only."

> "The gcd goes into its own method. That keeps the list code readable, and I can test it alone."

### Testing out loud

**Normal case:** `[18, 6, 10, 3]`. Three rounds insert 6, 2 and 1. Result `[18, 6, 6, 2, 10, 1, 3]`: seven nodes, which is 2 · 4 − 1.

**One node:** `[7]`. `cur.next` is `null` at once, the loop does not run. Result `[7]`.

**Two nodes, equal:** `[6, 6]`. gcd(6, 6): 6 % 6 = 0, so (6, 0), and the answer is 6. Result `[6, 6, 6]`.

**No common divisor except 1:** `[5, 8]`. (5, 8), (8, 5), (5, 3), (3, 2), (2, 1), (1, 0). Result `[5, 1, 8]`.

**One divides the other, smaller first:** `[3, 12]`. (3, 12) swaps to (12, 3), then (3, 0). Result `[3, 3, 12]`. With the larger one first, as in 18 and 6, the swap is not needed.

**A neighbour equal to 1:** `[1, 1000]`. (1, 1000), (1000, 1), (1, 0). Result `[1, 1, 1000]`.

**Largest values:** `[1000, 1000]` gives `[1000, 1000, 1000]` after one division. `[1000, 999]` gives `[1000, 1, 999]` after two.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Original pairs only, never empty, positive values, in place or copy |
| Naive solution | 2 min | Count down from the smaller number, build a new list, say O(n · V) |
| Insert in place | 3 min | Draw the two link changes and their order |
| Derive Euclid | 4–5 min | 10 and 6 share their divisors with 6 and 4 |
| Code | 5 min | The walk, then the gcd method |
| Test | 4–5 min | The example, one node, 1000 and 999 |
| Complexity and follow-ups | the rest | Why logarithmic, larger values, undoing the insertion |

The time belongs to two spots: the order of the two link changes, and the reason why Euclid's algorithm works. Everything else is routine.

**If you get stuck:**

1. On the gcd: write the countdown and move on. Say "I'll improve this method later". It sits in its own method, so nothing else has to change.
2. On deriving Euclid: take two concrete numbers, subtract the smaller from the larger, and ask which divisors survive. Repeated subtraction is already a correct method, and the remainder does many subtractions at once.
3. On the links: draw two boxes and a third one between them. Number the arrows in the order in which you draw them.

## 9. Interviewer challenges

### About the links

#### What happens if you swap the two link assignments?

**What they are testing:** whether you know which reference keeps the rest of the list alive.

**How to reason:** after `cur.next = mid`, who still knows the old neighbour? Nobody, unless it was saved before.

**What I say:** "If I write `cur.next = mid` first, then `mid.next = cur.next` makes `mid` point at itself. The rest of the list is lost. And my loop never ends, because `cur` moves to `mid.next`, which is `mid` again, and it always has a next node. It would keep creating nodes until memory runs out."

**Nuance:** passing the neighbour to the constructor, `cur.next = new ListNode(g, cur.next)`, does it in one line. Java evaluates the right-hand side first, so the old link is read before it is overwritten.

#### Why do you move two links forward and not one?

**What they are testing:** whether you can tell the original nodes from the inserted ones.

**How to reason:** follow one link and see which pair comes next.

**What I say:** "One link forward is the node I inserted. The next pair would be the gcd node and the original neighbour. For 18 and 6 that is 6 and 6, whose gcd is 6, so I'd insert another 6, and then another one. The list grows forever, and 10 and 3 are never reached."

**Nuance:** the invariant catches this without a trace. `cur` must be an original node at the top of the loop, and `mid` is not one.

### About the arithmetic

#### Why is Euclid's algorithm logarithmic?

**What they are testing:** whether you can argue a bound instead of quoting it.

**How to reason:** a single step may shrink the numbers only a little. Look at two steps.

**What I say:** "With a at least b, the remainder a mod b is always less than half of a. If b is at most a half, the remainder is smaller than b. If b is more than a half, b fits once and the remainder is a minus b, again less than a half. After two steps that remainder is the first number. So the first number more than halves every two steps, and that can happen about log V times."

**Nuance:** if a is smaller than b, the first step only swaps them. That is one extra step, and it is why (610, 987) needs 15 divisions while (987, 610) needs 14.

#### With values up to 1000, does Euclid matter at all?

**What they are testing:** honesty about constraints.

**How to reason:** count both and compare them with the rough speed of a computer.

**What I say:** "For passing the tests, no. The countdown needs about five million tries at most, which is well below a second. I still prefer Euclid: it is shorter, it doesn't depend on the values being small, and at a billion the countdown would need up to a billion tries for one pair."

**Nuance:** say this without being asked if you start with the countdown. It shows that you chose it with open eyes.

#### Would you write the gcd recursively?

**What they are testing:** whether you see the call stack as a cost, and whether you can judge its size.

**How to reason:** the depth equals the number of divisions plus one.

**What I say:** "`return b == 0 ? a : gcd(b, a % b);` is one line and fine here, because the depth is at most 16 calls. The loop uses no stack at all, so I write the loop. That is taste, not a correction."

**Nuance:** compare that with a recursion over the *list*. It would be up to 5000 calls deep, which is a different risk.

## 10. Follow-up questions the interviewer might ask

**"The values can be as large as 10^9, or even `long`."**
The same code with `long`. The number of divisions grows with the logarithm, so it stays at a few dozen per pair. The countdown would be hopeless. O(n log V) time, O(1) space.

**"What if a value can be 0?"**
The gcd of 0 and x is x, because every number divides 0. Euclid's loop handles it without a change: (0, 5) becomes (5, 0), and the answer is 5. The countdown would start at 0 and fail with an `ArithmeticException`, a division by zero. For (0, 0) there is no greatest common divisor, and by convention the result is 0. The time and space stay the same.

**"Insert the least common multiple instead."**
The least common multiple of a and b is `a / gcd(a, b) * b`. Dividing first keeps the numbers small. Here the result is at most 1000 · 999, which fits in an `int`. O(n log V) time, O(1) space.

**"Undo it: remove the inserted nodes again."**
They are every second node. Walk over the original nodes and set `cur.next = cur.next.next` before moving on. O(n) time, O(1) space. Removing a node by relinking its predecessor is the core of [[nc-remove-nth-node-from-end|Remove Nth Node From End]].

**"The numbers arrive as a stream."**
Keep only the previous number. When a new one arrives, output the gcd of the two and then the new number. O(log V) time per number, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Pairing an inserted node with its neighbour.** The pairs are the neighbours of the *given* list.
- **Believing Euclid needs the larger number first.** If it doesn't come first, the first step swaps the two.
- **Calling the new nodes "extra space".** They are the output. The auxiliary space of the in-place versions is O(1).

### Implementation mistakes

> [!MISTAKE] Changing `cur.next` before saving it
> With `cur.next = mid; mid.next = cur.next;` the new node points at itself. On `[18, 6, 10, 3]` the original 6, 10 and 3 are cut off, and the loop goes on inserting 6s without an end.

> [!MISTAKE] Moving to the inserted node
> With `cur = cur.next` at the end of the round, the list `[18, 6, 10, 3]` is `[18, 6, 6, 6, 6, 6, 6, 6, 10, 3]` after six rounds, and still growing. The code never gets past the first pair.

- **Looping while `cur != null`.** At the last node, `cur.next.val` throws a `NullPointerException`. It happens even for `[7]`.
- **Forgetting to link the new node to the rest.** Without `mid.next = …`, a version that then moves `cur` to `mid` returns `[18, 6]` for example 1. The rest of the list is gone.
- **Returning `cur`.** After the loop, `cur` is the last node. The head never changed, so return `head`.

## 12. Pattern recognition

**The pattern:** a walk over neighbouring pairs with an insertion after the current node, combined with Euclid's algorithm for the value.

**Signals in the problem statement:**

- "Between every pair of adjacent nodes": stand on the left node of the pair and look one ahead.
- "Insert" in a linked list: two link changes, the new node's link first.
- "Greatest common divisor", "divides both", "largest equal pieces": Euclid.

**Related problems in this list:**

- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: Euclid's algorithm on two string lengths.
- [[nc-copy-list-with-random-pointer|Copy List With Random Pointer]]: its O(1)-space solution also inserts one new node behind every original node.
- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: more practice with overwriting a link only after the rest of the list is safe.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End]]: the opposite operation, taking a node out by relinking its predecessor.
- [[nc-add-two-numbers|Add Two Numbers]]: small arithmetic at every step of a list walk.

**Takeaway:** to insert behind a node, let the new node hold the rest first; to find a greatest common divisor, keep replacing the larger number by a remainder.

## 13. 60-second revision card

**Key insight:** each new value depends only on two original neighbours, so one walk is enough. The pairs (a, b) and (b, a mod b) have the same common divisors.

**Invariant:** `cur` is always an original node. Left of it everything is finished, right of it nothing has changed.

**Complexity:** O(n log V) time, at most 15 divisions per pair for values up to 1000. O(1) auxiliary space, plus n − 1 output nodes.

**Code skeleton:**

```java title="Insert gcd nodes, core" fragment="public ListNode insertGreatestCommonDivisors(ListNode head)"
for (ListNode cur = head; cur.next != null; cur = cur.next.next) {
    int a = cur.val, b = cur.next.val;
    while (b != 0) { int r = a % b; a = b; b = r; }   // Euclid
    cur.next = new ListNode(a, cur.next);             // reads the old link before overwriting it
}
return head;
```

**Main traps:**

- Link the new node to the rest before changing `cur.next`.
- Move two links forward, past the inserted node.
- Loop on `cur.next != null`, so that a single node works.

**What to say in one breath:** "I walk over the original nodes. For each neighbouring pair I compute the gcd with Euclid's algorithm, link a new node to the right neighbour first and to the left one second, and jump over it. O(n log V) time, and no extra memory apart from the new nodes."
