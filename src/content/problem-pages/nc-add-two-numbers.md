---
problemId: nc-add-two-numbers
title: Add Two Numbers
source: neetcode
sourceUrl: https://leetcode.com/problems/add-two-numbers/
difficulty: medium
patterns: [linked-list, math-geometry]
relatedLessons: [a4-singly-linked-lists, a4-merge-lists, a1-java-syntax-competitive, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

Two non-negative whole numbers are given as linked lists. Each node holds one digit, and the digits are stored **in reverse**: the first node is the ones digit, the second the tens digit, and so on. Add the two numbers and return the sum as a list in the same form.

**Example 1**

- Input: `l1 = [2, 4, 3]`, `l2 = [5, 6, 4]`
- Output: `[7, 0, 8]`
- Why: the lists stand for 342 and 465. Their sum is 807, and 807 written in reverse is 7, 0, 8.

**Example 2**

- Input: `l1 = [0]`, `l2 = [0]`
- Output: `[0]`
- Why: 0 + 0 = 0. The number zero is one node, not an empty list.

**Example 3**

- Input: `l1 = [9, 9, 9, 9, 9, 9, 9]`, `l2 = [9, 9, 9, 9]`
- Output: `[8, 9, 9, 9, 0, 0, 0, 1]`
- Why: 9,999,999 + 9,999 = 10,009,998. The lists have different lengths, and the sum has one digit more than either of them.

**What the problem statement guarantees**

- Each list has between 1 and 100 nodes, so neither is empty.
- 0 ≤ `Node.val` ≤ 9: every node is a single digit.
- There are no leading zeros, except for the number 0 itself. Since the digits are reversed, this means that the *last* node of a longer list is never 0.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. You have known the method since primary school. The work is in writing it as one clean loop.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Add 342 and 465 on paper, the way you learned it. Watch in which order you read the digits, and what you keep in mind between two columns.
3. Read the constraints again. How many digits can one number have? What does that rule out?
4. Write the code. Trace it on lists of different lengths, and on `[5]` and `[5]`.

> [!HINT] Hint 1: a small nudge
> On paper you start at the ones digit. Where in the list is the ones digit? Is the reversed order a difficulty or a gift?

> [!HINT] Hint 2: the kind of tool you need
> Work column by column. All you have to remember from one column to the next is a single small number: the carry. Walk both lists at the same time, and treat a list that has ended as if it had zeros.

> [!HINT] Hint 3: almost the whole plan
> Start with a dummy node, a `tail` on it, and `carry = 0`. While a list still has nodes *or* the carry is not zero: add the carry and the digits that exist, append `sum % 10` behind `tail`, and keep `sum / 10` as the new carry. Return the node after the dummy.

**Check yourself before revealing the walkthrough**

- [ ] `[5]` and `[5]` give `[0, 1]`
- [ ] Lists of different lengths work in both argument orders
- [ ] My code is right for 100 digits, and I can say why
- [ ] `[0]` and `[0]` give `[0]`, not an empty list
- [ ] I can say how many digits the answer can have at most

## 3. Interview script: understand the problem (≈3 min)

**Me:** Each list is a number with its digits reversed, so `[2, 4, 3]` is 342. I return the sum in the same reversed form.

**Interviewer:** Correct.

**Me:** How long can the lists be? I'm asking because my first thought is to turn them into ordinary integers.

**Interviewer:** Up to 100 nodes each.

**Me:** Then ordinary integers are out. A `long` holds every number of 18 digits, and only some with 19. A hundred digits is far beyond that. Can the lists have different lengths?

**Interviewer:** Yes.

**Me:** Can a list be empty, and can there be zeros at the end, like `[1, 0]`?

**Interviewer:** Neither. There is at least one node, and no leading zeros in the number. Zero itself is `[0]`.

**Me:** So my result shouldn't have leading zeros either. And may I create new nodes for the answer?

**Interviewer:** Yes, that's fine.

**Me:** Then I leave the inputs as they are and build a new list. By hand: 2 + 5 is 7, write 7. 4 + 6 is 10, write 0 and carry 1. 3 + 4 + 1 is 8, write 8. That gives 7, 0, 8. I read both lists from their first node, and that is exactly the order I need.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 to 100 nodes in each list | The numbers can have 100 digits. No primitive type holds them: `int` ends at 2,147,483,647 and `long` near 9.2 × 10^18. |
| 0 ≤ `Node.val` ≤ 9 | A column adds up to at most 9 + 9 + 1 = 19. So the carry is always 0 or 1. |
| No leading zeros except for 0 itself | The result must not get an extra zero at its end. A final carry node is always 1, so it is safe. |
| Digits in reverse order | The first nodes are the ones digits, which is where addition starts. The lists are lined up already. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The lists may differ in length | The loop must go on when one list has ended. |
| New nodes for the answer are fine | I build a fresh list. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller wants to keep the inputs unchanged | The statement does not say so. It is the safer default, and only the alternative at the end of section 4 breaks it. |
| The two lists share no node | It matters only for the version that writes into the input. |

### Edge cases I will keep in mind

- Both numbers are 0: the answer is `[0]`.
- Different lengths, with either list being the shorter one.
- A carry out of the last column: `[5]` and `[5]`, where the answer is longer than both inputs.
- A carry that runs through many nines: `[9, 9, 9]` and `[1]`.
- One number is 0 and the other is not: `[0]` and `[7, 3]`.
- A zero inside a number: `[0, 1]` and `[0, 2]`, which is 10 + 20.
- 100 nines in both lists: the answer has 101 digits.

## 4. Think out loud: from first idea to best solution

> "First idea: read both lists as numbers, add them, split the sum into digits. With `long` that breaks after 18 digits. `BigInteger` repairs it, but then the library does the exercise for me. Adding on paper needs no big numbers at all, only one column at a time and a carry."

Throughout, **m** and **n** are the lengths of `l1` and `l2`, and **D** is the larger of the two.

### Approach 1: Convert to `long` and back (breaks after 18 digits)

This rung gives wrong answers for long inputs. I keep it because it is the first thing many people write, and because the way it fails is worth seeing.

#### What I say out loud

> "The direct translation: turn each list into a number, add, and turn the sum back into a list. Before I write it I check the size. A hundred digits don't fit in a `long`. So this is only the idea, not an answer."

#### Intuition

A list `[2, 4, 3]` means 2 · 1 + 4 · 10 + 3 · 100. Going the other way, `sum % 10` is the last digit of a number, and `sum / 10` removes it. The digits come out from the ones upwards, which is the order the answer needs.

#### Algorithm

1. For each list, start with `value = 0` and `place = 1`. For every node, add `val * place` to `value` and multiply `place` by 10.
2. Add the two values.
3. Create a node for `sum % 10`, divide `sum` by 10, and repeat while `sum > 0`.

#### Why it is correct

It is correct as long as nothing overflows. Two numbers of at most 18 digits are each below 10^18, so their sum is below 2 × 10^18, and `long` goes up to about 9.2 × 10^18. Beyond that there is no guarantee, and the results become wrong **without any error**.

#### Dry run

`l1 = [2, 4, 3]`, `l2 = [5, 6, 4]`. Reading the lists:

| List | Digit | `place` | `value` afterwards |
|---|---|---|---|
| `l1` | 2 | 1 | 2 |
| `l1` | 4 | 10 | 42 |
| `l1` | 3 | 100 | 342 |
| `l2` | 5 | 1 | 5 |
| `l2` | 6 | 10 | 65 |
| `l2` | 4 | 100 | 465 |

The sum is 807. Writing it back:

| `sum` | Digit `sum % 10` | `sum / 10` | List so far |
|---|---|---|---|
| 807 | 7 | 80 | [7] |
| 80 | 0 | 8 | [7, 0] |
| 8 | 8 | 0 | [7, 0, 8] |

Now what happens with long inputs. These are real outputs of the code below:

```text
20 nines + [1]          right answer: 20 zeros, then 1
                        printed: [0, 2, 9, 1, 4, 2, 2, 5, 4, 1,
                                  3, 6, 9, 7, 2, 6, 6, 7, 7]

100 nines + 100 nines   right answer: 8, then 99 nines, then 1
                        printed: [-2]
```

There is no exception. When a `long` gets too large, Java throws away the high bits and goes on with what is left. For the hundred nines, what is left of each number happens to be −1, and −1 + −1 is −2.

A version that first writes the digits into a string and calls `Long.parseLong` fails louder. For 20 nines it throws `NumberFormatException: For input string: "99999999999999999999"`. That is better than a wrong answer, but it is still no answer.

#### Java code

```java title="Approach 1: convert to long (only for small numbers, up to 18 digits)"
class Solution {
    public ListNode addTwoNumbers(ListNode l1, ListNode l2) {
        long sum = toLong(l1) + toLong(l2);
        ListNode first = new ListNode((int) (sum % 10));   // at least one digit, also for 0
        ListNode tail = first;
        sum /= 10;
        while (sum > 0) {
            tail.next = new ListNode((int) (sum % 10));
            tail = tail.next;
            sum /= 10;
        }
        return first;
    }

    /** The number a list stands for. Overflows silently for long lists. */
    private long toLong(ListNode node) {
        long value = 0;
        long place = 1;                                    // 1, 10, 100, ...
        for (; node != null; node = node.next) {
            value += node.val * place;
            place *= 10;
        }
        return value;
    }
}
```

#### Time complexity

**O(m + n)**: one step per node to read, and at most 19 steps to write. The speed is fine. The range is the problem.

#### Space complexity

**O(1) auxiliary space**, apart from the answer.

#### The bridge to the next approach

> "The method is sound, only the container is too small. The quickest repair is a larger container. Java has a type for whole numbers of any length."

### Approach 2: Convert to `BigInteger` (correct, but the library does the work)

#### What I say out loud

> "`BigInteger` holds any number of digits. I collect the digits of a list in a string, reverse it, and build a `BigInteger`. Then I add, turn the sum into a string, and make nodes from its end to its start. It's correct for all inputs. I expect you to ask me to do it without the library, because adding is the exercise."

#### Intuition

The plan is the one from Approach 1. The number type grows with the input, so nothing overflows. Strings are the bridge between digits and `BigInteger`: it can be built from decimal text and turned back into it.

#### Algorithm

1. For each list, append all digits to a `StringBuilder` and reverse it. Now the highest digit comes first.
2. Build two `BigInteger`s and add them.
3. Convert the sum to a string. Create one node per character, from the last character to the first.

#### Why it is correct

- Reversing puts the digits into normal reading order, so each string is the decimal form of its number.
- `BigInteger` addition is exact.
- The decimal string of the sum has no leading zeros, and zero is `"0"`. Read backwards, it is exactly the form the answer needs.

#### Dry run

`l1 = [2, 4, 3]`, `l2 = [5, 6, 4]`.

| Step | Value |
|---|---|
| digits of `l1` as they come, then reversed | `"243"`, `"342"` |
| digits of `l2` as they come, then reversed | `"564"`, `"465"` |
| sum as a string | `"807"` |
| nodes, from the last character to the first | 7, then 0, then 8 |

The digits are turned around **twice**: once to form the number, once to form the answer. Keep that in mind for the bridge.

#### Java code

```java title="Approach 2: BigInteger"
import java.math.BigInteger;

class Solution {
    public ListNode addTwoNumbers(ListNode l1, ListNode l2) {
        BigInteger sum = new BigInteger(decimal(l1)).add(new BigInteger(decimal(l2)));
        String digits = sum.toString();                    // highest digit first
        int last = digits.length() - 1;
        ListNode first = new ListNode(digits.charAt(last) - '0');
        ListNode tail = first;
        for (int i = last - 1; i >= 0; i--) {
            tail.next = new ListNode(digits.charAt(i) - '0');
            tail = tail.next;
        }
        return first;
    }

    /** The list's number as decimal text, highest digit first. */
    private String decimal(ListNode node) {
        StringBuilder sb = new StringBuilder();
        for (; node != null; node = node.next) {
            sb.append(node.val);
        }
        return sb.reverse().toString();
    }
}
```

#### Time complexity

**O(D²)** for the two conversions if they work digit by digit, as the usual method does. `BigInteger` stores numbers in binary. So turning decimal text into it means multiplying a growing number by powers of ten, again and again, and turning it back means dividing. The addition itself is O(D). How well a certain Java version does the conversions is up to its implementation. With 100 digits, all of it is tiny.

#### Space complexity

**O(m + n) auxiliary space** for the strings and the `BigInteger` objects.

#### The bridge to the next approach

> "I reverse the digits to get a number, and then I reverse them back. Also, I convert decimal to binary and back to decimal. Why all that turning? On paper I never form the whole number. I add one column, write one digit, and remember one carry. Paper addition starts at the ones digit, and that is the *first* node of both lists. So the reversed order isn't in my way. It is the order I need."

### Approach 3: Digit by digit with a carry (recommended)

#### What I say out loud

> "I walk both lists together, one column at a time. In each column I add the two digits and the carry. The last digit of that sum becomes a new node, and the rest is the next carry. If one list has ended, it counts as zero. I continue while a list has nodes or a carry is left. A dummy head saves me a special case for the first node. No large number ever exists, so nothing can overflow."

#### Intuition

This is the addition you do on paper, with the columns written from left to right.

```text
on paper, right to left         in the lists, left to right

    3  4  2                     l1       2    4    3
 +  4  6  5                     l2       5    6    4
    1                           carry    0    0    1
 ----------                     ---------------------
    8  0  7                     result   7    0    8
```

Both pictures show the same three columns. The one that is worked on first is on the right side on paper, and on the left side in the lists.

Each column is a small machine. Two digits and a carry go in. One digit and a new carry come out:

```mermaid title="Example 1 as three columns: only the carry passes between them"
flowchart LR
  Z["carry 0"] --> C1["2 + 5 + 0 = 7"]
  C1 -->|"carry 0"| C2["4 + 6 + 0 = 10"]
  C2 -->|"carry 1"| C3["3 + 4 + 1 = 8"]
  C3 -->|"carry 0"| E["done"]
  C1 --> R1["write 7"]
  C2 --> R2["write 0"]
  C3 --> R3["write 8"]
```

The only thing that travels from one column to the next is the carry. That is why the numbers may be as long as they like.

The answer is a new list whose first node does not exist yet at the start. So I put a **dummy head** in front: an extra node with no meaning, so that "append behind `tail`" works from the first digit on. It is skipped when returning. [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]] uses it for the same reason, and the lesson [[a4-singly-linked-lists|Singly Linked Lists]] explains it.

#### Algorithm

1. `dummy = new ListNode()`, `tail = dummy`, `carry = 0`.
2. While `l1 != null` or `l2 != null` or `carry != 0`:
   - `sum = carry`;
   - if `l1` has a node, add its digit and move `l1` forward; the same for `l2`;
   - append a new node with `sum % 10` behind `tail`, and move `tail`;
   - `carry = sum / 10`.
3. Return `dummy.next`.

#### Why it is correct

**Invariant:** after k rounds, the k nodes behind the dummy are the last k digits of the sum, and `carry` is what the first k columns hand on to column k + 1.

- **Before the first round** there are no digits and no carry.
- **Each round** adds everything that belongs to one column: both digits, where a missing digit counts as 0, and the carry. `sum % 10` is the digit that stays, `sum / 10` goes on. That is the definition of column addition.
- **The carry is 0 or 1.** The largest sum is 9 + 9 + 1 = 19, and 19 / 10 is 1. So `sum % 10` is always a single digit.
- **The end:** the loop stops when no digits are left and nothing is carried. So no column is missing.
- **No extra zero:** if the last round is a carry alone, it writes a 1. Otherwise the last round has the highest digit of the longer number. If that digit is not 0, the written digit can be 0 only together with a carry, and then another round follows.
- **Zero:** both lists have at least one node, so there is at least one round. 0 + 0 writes one node with 0.

**The 25-second version to say to the interviewer:**

> "It's addition on paper. The lists start at the ones digit, so I can go from the first nodes onwards. In each column I add both digits and the carry, write the sum mod 10, and carry the sum divided by 10. A list that has ended counts as zero. I also go on while there is a carry, for cases like 5 plus 5. The column sum is at most 19, so there's no overflow, however long the numbers are."

#### Dry run

`l1 = [2, 4, 3]`, `l2 = [5, 6, 4]`:

| Round | `l1` digit | `l2` digit | Carry in | `sum` | Digit written | Carry out | Result so far |
|---|---|---|---|---|---|---|---|
| 1 | 2 | 5 | 0 | 7 | 7 | 0 | [7] |
| 2 | 4 | 6 | 0 | 10 | 0 | 1 | [7, 0] |
| 3 | 3 | 4 | 1 | 8 | 8 | 0 | [7, 0, 8] |

The lists and the pointers after each round. `D` is the dummy:

```text
after round 1, carry 0
D -> 7 -> null                    4 -> 3 -> null    6 -> 4 -> null
     tail                         l1                l2

after round 2, carry 1
D -> 7 -> 0 -> null               3 -> null    4 -> null
          tail                    l1           l2

after round 3, carry 0
D -> 7 -> 0 -> 8 -> null          l1 = null    l2 = null
               tail
```

Notice that all three references move by one node in every round. The input lists are only read; none of their links change.

The second case has different lengths and a carry that goes all the way: `l1 = [9, 9, 9]`, `l2 = [1]`, which is 999 + 1.

| Round | `l1` digit | `l2` digit | Carry in | `sum` | Digit written | Carry out | Result so far |
|---|---|---|---|---|---|---|---|
| 1 | 9 | 1 | 0 | 10 | 0 | 1 | [0] |
| 2 | 9 | null | 1 | 10 | 0 | 1 | [0, 0] |
| 3 | 9 | null | 1 | 10 | 0 | 1 | [0, 0, 0] |
| 4 | null | null | 1 | 1 | 1 | 0 | [0, 0, 0, 1] |

Round 4 happens only because the loop condition also asks for the carry. Both lists have ended, and still a digit is missing.

#### Java code

```java title="Approach 3: digit by digit with a carry (recommended)"
class Solution {
    public ListNode addTwoNumbers(ListNode l1, ListNode l2) {
        ListNode dummy = new ListNode();     // stands in front of the answer, never returned
        ListNode tail = dummy;
        int carry = 0;
        while (l1 != null || l2 != null || carry != 0) {
            int sum = carry;
            if (l1 != null) {                // a list that has ended counts as 0
                sum += l1.val;
                l1 = l1.next;
            }
            if (l2 != null) {
                sum += l2.val;
                l2 = l2.next;
            }
            tail.next = new ListNode(sum % 10);
            tail = tail.next;
            carry = sum / 10;                // 0 or 1, because sum <= 19
        }
        return dummy.next;
    }
}
```

#### Time complexity

**O(max(m, n))**, which is O(D). There is one round per column, plus one more if a carry is left at the end. That is at most 101 rounds here, each with a fixed amount of work.

#### Space complexity

**O(1) auxiliary space**: the dummy, `tail`, `carry` and `sum`. The answer itself has max(m, n) or max(m, n) + 1 nodes, which I count as output.

#### The bridge to the alternative

> "This creates a new node for every digit, although the inputs already are lists of the right shape. If the caller gives up the inputs, I can write the digits into the nodes of `l1` and need at most one new node. It's a side option, because it destroys the input."

### Alternative: Write the sum into the nodes of `l1` (changes the inputs)

#### What I say out loud

> "If memory for the output matters and you allow me to overwrite the inputs, I add into `l1`. If `l1` is the shorter one, I attach the rest of `l2` to it and go on there. And as soon as `l2` is used up and there's no carry, I can stop: the remaining digits are right already."

#### Intuition

The digit for a column has a place already: the node of `l1` in that column. Only two things can be missing. `l1` may be too short, and then the rest of `l2` can be moved over with one link. And there may be one final carry, which needs one new node.

#### Algorithm

1. `a = l1`, `b = l2`, `carry = 0`.
2. Repeat:
   - `sum` = `a.val` + `carry`, plus `b.val` if `b` has a node; move `b` forward;
   - write `sum % 10` into `a.val`; `carry = sum / 10`;
   - if `a` is the last node and `b` still has nodes, set `a.next = b` and `b = null`;
   - if `b` is `null` and `carry` is 0, return `l1`;
   - if `a` is the last node, append a node with the carry and return `l1`;
   - move `a` forward.

#### Why it is correct

- Every column gets the same sum as in Approach 3. Only the place where the digit is stored is different.
- After the rest of `l2` has been moved over, its digits belong to `l1`. `b` is `null`, so they are not added a second time.
- Stopping early is safe. With no carry and no digits of `b` left, every later digit of `a` plus 0 plus 0 is itself.
- When `a` is the last node and the code gets to the append step, `b` is `null`. So the carry must be 1, or the code would have returned already.

#### Dry run

The same input, `l1 = [2, 4, 3]`, `l2 = [5, 6, 4]`:

| Round | `a` | `b` | Carry in | `sum` | Written | Carry out | `l1` now |
|---|---|---|---|---|---|---|---|
| 1 | 2 | 5 | 0 | 7 | 7 | 0 | [7, 4, 3] |
| 2 | 4 | 6 | 0 | 10 | 0 | 1 | [7, 0, 3] |
| 3 | 3 | 4 | 1 | 8 | 8 | 0 | [7, 0, 8] |

The interesting case is a short `l1`: `[5]` and `[5, 9, 1]`, which is 5 + 195 = 200.

```text
start
5 -> null    5 -> 9 -> 1 -> null
a            b

after round 1: 5 + 5 = 10, write 0, carry 1; then a.next = b
0 -> 9 -> 1 -> null
a                       b = null

after round 2: 9 + 1 = 10, write 0, carry 1
0 -> 0 -> 1 -> null
     a                  b = null

after round 3: 1 + 1 = 2, write 2, carry 0, so return
0 -> 0 -> 2 -> null
          a             b = null
```

Notice that the nodes 9 and 1 came from `l2`. After the call, `l2` shares them with the answer, so `l2` is no longer a usable number.

#### Java code

```java title="Alternative: write the sum into l1 (changes the inputs)"
class Solution {
    public ListNode addTwoNumbers(ListNode l1, ListNode l2) {
        addInto(l1, l2);
        return l1;
    }

    /** Adds the number in b to the number in a. Both lists are changed. */
    private void addInto(ListNode a, ListNode b) {
        int carry = 0;
        while (true) {
            int sum = a.val + carry;
            if (b != null) {
                sum += b.val;
                b = b.next;
            }
            a.val = sum % 10;
            carry = sum / 10;
            if (a.next == null && b != null) {
                a.next = b;                  // take over the rest of the longer list
                b = null;
            }
            if (b == null && carry == 0) {
                return;                      // the remaining digits are right already
            }
            if (a.next == null) {
                a.next = new ListNode(carry);
                return;
            }
            a = a.next;
        }
    }
}
```

#### Time complexity

**O(max(m, n))** in the worst case, when a carry runs to the end, as in 999 + 1. Without long carries it stops after min(m, n) rounds, because the rest of the longer list stays as it is.

#### Space complexity

**O(1) auxiliary space, and at most one new node in total.** That is the point of this version. The price is that both inputs are destroyed.

## 5. Comparison table

m and n are the lengths of the lists, D = max(m, n).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Convert to `long` | O(m + n) | O(m + n), wrong after 18 digits | O(1) |
| 2. Convert to `BigInteger` | O(D²) with digit-by-digit conversion | O(D²) with digit-by-digit conversion | O(m + n) |
| 3. Digit by digit with a carry | O(D) | O(D) | O(1) |
| Alternative: write into `l1` | O(min(m, n)) plus the length of the last carry chain | O(D) | O(1), at most one new node |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Convert to `long` | Shortest path from idea to code | Silently wrong for long numbers | Never for this problem; say why |
| 2. Convert to `BigInteger` | Correct for any length, little to get wrong | Two reversals, two conversions, skips the exercise | Quick scripts; as a check in tests |
| 3. Digit by digit with a carry | Correct for any length, one pass, inputs untouched | Three conditions in the loop to remember | The answer |
| Alternative: write into `l1` | At most one new node, may stop early | Destroys both inputs, more cases | When asked to avoid new nodes, and the inputs may be used up |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Mention the conversion to a number in one sentence, together with the reason why it fails: 100 digits.

**Is it optimal?** For a new output list, yes. The answer has at least max(m, n) nodes, and each one has to be created, which gives an Ω(max(m, n)) lower bound. The loop does one round per node of the answer. The alternative can do less only because it reuses the input's nodes.

**When another one is better:** in everyday Java code, numbers that large belong in a `BigInteger` from the start, not in a list. Use the in-place version only if the interviewer brings up memory and agrees to lose the inputs.

**What about recursion?** It works: a call handles one column and passes the carry on. It would be about 100 calls deep here, which is safe. But it does the same steps and adds an O(D) stack. It has no advantage, so I don't write it.

**When to stop:** when the loop is traced on a final carry and on different lengths.

## 7. Interview script: code it and test it

### What I say while coding

> "A dummy head and `tail`, because I'm building a new list. `carry` starts at 0."

> "The loop has three reasons to go on: digits in `l1`, digits in `l2`, or a carry. With all three in one condition I need no extra code after the loop."

> "`sum` starts with the carry. I add a digit only if the list still has one, and I move that list in the same `if`. So a list that has ended is never touched again."

> "I write `sum % 10` and carry `sum / 10`. Then I return `dummy.next`."

### Testing out loud

**Normal case:** `[2, 4, 3]` and `[5, 6, 4]`. The columns give 7, then 10, then 8. Result `[7, 0, 8]`, which is 807.

**Both zero:** `[0]` and `[0]`. One round: `sum` is 0, one node 0 is written, the carry is 0. Result `[0]`.

**Different lengths:** `[9, 9, 9, 9, 9, 9, 9]` and `[9, 9, 9, 9]`. The sums are 18, 19, 19, 19, then 10 three times with `l1` alone, then the carry alone. Result `[8, 9, 9, 9, 0, 0, 0, 1]`. With the shorter list first, `[1]` and `[9, 9]`: 10, 10, 1. Result `[0, 0, 1]`, which is 100.

**A carry out of the last column:** `[5]` and `[5]`. Round 1 writes 0 and carries 1. Both lists have ended, but the carry keeps the loop going. Round 2 writes 1. Result `[0, 1]`, which is 10.

**A carry through nines:** `[9, 9, 9]` and `[1]`. Four rounds, as in the dry run. Result `[0, 0, 0, 1]`.

**One number is zero:** `[0]` and `[7, 3]`. The columns give 7 and 3. Result `[7, 3]`.

**A zero inside a number:** `[0, 1]` and `[0, 2]`. The columns give 0 and 3. Result `[0, 3]`, which is 30.

**The largest input:** 100 nines and 100 nines. The first column gives 18, all others 19. So the digits are 8, then 99 nines, then the last carry 1. That is 101 nodes, and no variable was ever larger than 19.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | Reversed digits, up to 100 of them, different lengths, new nodes allowed |
| First idea and its limit | 2 min | Convert to a number; why `long` is not enough |
| Paper addition | 2–3 min | Show the columns; the reversed order helps |
| Code | 5–6 min | Approach 3 |
| Test | 4–5 min | Example 1, a final carry, different lengths |
| Complexity and follow-ups | the rest | Forward order, no new nodes, more than two numbers |

The size check at the start is worth the most. An interviewer who sees you calculate "100 digits, a `long` has room for 18" knows that you read constraints.

**If you get stuck:**

1. Add two numbers on paper and say each step out loud. Those sentences are the loop body.
2. If different lengths make the code messy, start with lists of equal length. Then add the rule "a missing digit is 0".
3. If you end up with three loops, one for both lists and one for each leftover, that is correct. Finish it, then fold them into one.
4. If you can only think of the conversion, write it with `BigInteger`, say that it avoids the exercise, and improve from there.

## 9. Interviewer challenges

### About the design

#### Why not turn the lists into numbers, add them, and convert back?

**What they are testing:** whether you compare the constraints with the range of your types.

**How to reason:** count digits. `Integer.MAX_VALUE` has 10 digits, `Long.MAX_VALUE` has 19. The input has up to 100.

**What I say:** "It overflows. A `long` is safe up to 18 digits per number. Beyond that Java drops the high bits without any error, and I'd return wrong digits. `BigInteger` would be correct, but it converts to binary and back, and it hides the addition you asked me to write."

**Nuance:** a `double` doesn't help either. It has a huge range but only about 15 to 17 exact decimal digits, so the low digits would be wrong. `(long) (9007199254740992.0 + 1)` still gives 9007199254740992.

#### Why is `carry != 0` part of the loop condition?

**What they are testing:** the one case that the examples with short numbers don't show.

**How to reason:** ask what is still missing when both lists have ended.

**What I say:** "The sum can be one digit longer than both inputs. For 5 plus 5, both lists end after the first column, but a 1 is still in the carry. With the carry in the condition, the loop runs once more and writes it. Without it I'd return `[0]`."

**Nuance:** an `if (carry != 0)` after the loop does the same. Example 1 passes even without either one, because its last column doesn't carry. So test with a case that does.

#### Can the carry ever be larger than 1?

**What they are testing:** whether you can bound a value instead of hoping.

**How to reason:** take the largest digits and the largest carry, and check that the result stays inside.

**What I say:** "No. The first column adds at most 9 + 9 = 18, so its carry is at most 1. Every later column adds at most 9 + 9 + 1 = 19, so its carry is at most 1 again."

**Nuance:** with k numbers the same argument gives a carry of at most k − 1. The code with `% 10` and `/ 10` stays right; code that assumes `carry = 1` would not.

### About space

#### Do you have to create new nodes?

**What they are testing:** whether you know the difference between auxiliary space and output, and whether you ask before you destroy an input.

**How to reason:** the digits need a place. The input nodes are the only place that exists already.

**What I say:** "No. I can write the digits into `l1`, take over the rest of `l2` if it is longer, and add one node for a last carry. But both inputs are lost, so I'd ask first. The new list is output, so my auxiliary space is O(1) either way."

**Nuance:** if the same list object is passed for both arguments, the in-place version still doubles the number correctly, since it reads the digit twice before it writes. If the two lists shared only a tail at different positions, it would not be safe.

## 10. Follow-up questions the interviewer might ask

**"What if the digits are in normal order, highest first?"**
Then the ones digits are at the far ends. Push both lists on two stacks and pop them together, or reverse both lists first with [[nc-reverse-linked-list|Reverse Linked List]] and use the code above. Build the answer by putting each new node in *front*. O(m + n) time. The stacks need O(m + n) space, reversing needs O(1) but changes the inputs.

**"Add k numbers instead of two."**
Keep a reference into each list and add all digits of a column. The carry can reach k − 1, and the loop runs until all lists have ended and the carry is 0. O(k · D) time with D the longest length, O(k) space.

**"Subtract instead."**
First find out which number is larger: by length, and at equal length by the highest digit that differs. Subtract the smaller from the larger with a borrow in place of the carry. Then cut off zeros at the end of the list, since 100 − 99 is 1 and not 001. O(D) time, O(1) space.

**"Multiply them."**
Every digit of one number meets every digit of the other. O(m · n) time and O(m + n) space for the columns. [[nc-multiply-strings|Multiply Strings]] is that problem with strings.

**"The digits arrive one pair at a time, ones digit first, and never stop."**
The loop body works as it is: read a pair, output one digit, keep the carry. O(1) time per digit and O(1) space. With the highest digit first this is not possible, because a later carry can still change the first digit.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Not checking the size.** Converting to `int` or `long` passes the examples and fails on long lists. With `int`, already ten nines plus 1 is wrong.
- **Reversing the lists first.** The ones digits come first, which is what addition needs.
- **Reading `[2, 4, 3]` as 243.** Then 243 + 564 is 807 as well, and writing it as `[8, 0, 7]` looks plausible. The right answer is `[7, 0, 8]`.

### Implementation mistakes

> [!MISTAKE] Losing the last carry
> Without `carry != 0` in the condition, `[5]` and `[5]` give `[0]`, and `[9, 9, 9]` and `[1]` give `[0, 0, 0]`. Example 1 still passes, so the bug can hide.

> [!MISTAKE] Stopping when the shorter list ends
> With `l1 != null && l2 != null`, `[1, 2, 3]` and `[4]` give `[5]` instead of `[5, 2, 3]`.

- **Setting the carry to 1 and never back to 0.** With `if (sum > 9) carry = 1;` alone, example 1 writes 7, 0, 8 and then 1s without an end.
- **Mixing up `% 10` and `/ 10`.** `[5]` and `[5]` then give `[1]`: the carry is written, and the digit is carried.
- **Attaching the rest of the longer list too early.** When the shorter list ends there may still be a carry. `[9, 9, 9]` and `[1]` need it in every remaining column.
- **Returning `dummy`.** The answer then starts with an extra 0.

## 12. Pattern recognition

**The pattern:** walk two lists in step, combine one node of each per round, and carry one small piece of state. Build the output behind a dummy head.

**Signals in the problem statement:**

- Numbers given digit by digit, with more digits than a primitive type can hold.
- The digits start at the end where the calculation starts.
- Two sequences of different length, where a missing element has a natural neutral value such as 0.

**Related problems in this list:**

- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: the same walk with a dummy head, but a comparison decides instead of a sum.
- [[nc-add-binary|Add Binary]]: the same loop on strings in base 2, walking from the end.
- [[nc-plus-one|Plus One]]: a number in an array, and a carry through nines.
- [[nc-multiply-strings|Multiply Strings]]: column by column again, with many digits per column.
- [[nc-remove-nth-node-from-end|Remove Nth Node From End]]: the dummy head in a different role, protecting a head that may be removed.

**Takeaway:** never build a number you can't hold. Process it digit by digit, let only the carry travel, and go on until the digits *and* the carry are used up.

## 13. 60-second revision card

**Key insight:** the lists start at the ones digit, so paper addition runs along the lists from the first node. Only a carry of 0 or 1 passes from column to column.

**Invariant:** after k rounds, the output holds the last k digits of the sum, and `carry` belongs to the next column.

**Complexity:** O(max(m, n)) time, O(1) auxiliary space, at most max(m, n) + 1 output nodes.

**Code skeleton:**

```java title="Add two numbers, core" fragment="public ListNode addTwoNumbers(ListNode l1, ListNode l2)"
ListNode dummy = new ListNode(), tail = dummy;
int carry = 0;
while (l1 != null || l2 != null || carry != 0) {
    int sum = carry;
    if (l1 != null) { sum += l1.val; l1 = l1.next; }
    if (l2 != null) { sum += l2.val; l2 = l2.next; }
    tail = tail.next = new ListNode(sum % 10);
    carry = sum / 10;
}
return dummy.next;
```

**Main traps:**

- Up to 100 digits: no `int`, no `long`.
- The last carry: `[5]` and `[5]` give `[0, 1]`.
- Use `||`, not `&&`, and check each list before reading its value.
- Return `dummy.next`.

**What to say in one breath:** "It's addition on paper. Both lists start at the ones digit, so I add column by column with a carry, treat an ended list as zeros, and keep going while there is a digit or a carry. O(max(m, n)) time, and no number larger than 19 ever appears."
