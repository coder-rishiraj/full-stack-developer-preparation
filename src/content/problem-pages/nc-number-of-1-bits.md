---
problemId: nc-number-of-1-bits
title: Number of 1 Bits
source: neetcode
sourceUrl: https://leetcode.com/problems/number-of-1-bits/
difficulty: easy
patterns: [bit-manipulation, divide-and-conquer]
relatedLessons: [a13-set-bit, a13-and-or-xor, a13-powers-of-two, a14-complexity-in-interview]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get a positive integer `n`. Write it in binary and return how many of its digits are 1. This number is also called the Hamming weight of n.

**Example 1**

- Input: `n = 11`
- Output: `3`
- Why: 11 is `1011` in binary, because 8 + 2 + 1 = 11. That is three ones.

**Example 2**

- Input: `n = 128`
- Output: `1`
- Why: 128 is `10000000`, a single 1 followed by seven zeros.

**Example 3**

- Input: `n = 2147483645`
- Output: `30`
- Why: the binary form has 31 digits, and only one of them is 0.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2^31 − 1.
- Follow-up in the statement: how would you optimize the function if it is called many times?

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. There are several short solutions, and the interviewer will ask how many steps each one needs. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Write a version that looks at every position of the number. How many steps is that?
3. Test it on 128. How many of your steps found a 1?
4. Try to find a version that needs fewer steps for 128.
5. Then think about the follow-up: a million calls. What could you prepare once?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How do you find out whether the last binary digit of a number is 1? And how do you bring the next digit to the last place?

> [!HINT] Hint 2: the kind of tool you need
> Subtract 1 from a number and compare both in binary. Which digits change? Everything to the left of one certain digit stays the same.

> [!HINT] Hint 3: almost the whole plan
> `n & (n - 1)` is n without its lowest 1. Repeat `n = n & (n - 1)` until n is 0. The number of repetitions is the answer.

**Check yourself before revealing the walkthrough**

- [ ] My method returns 3 for 11, 1 for 128 and 30 for 2147483645
- [ ] It returns 1 for n = 1 and 31 for n = 2147483647
- [ ] I can say how many steps it needs for 128
- [ ] I have an answer for "what if it is called many times?"

## 3. Interview script: understand the problem (≈2 min)

**Me:** I count the ones in the binary form of n. Is n always positive?

**Interviewer:** Yes, from 1 up to 2^31 − 1.

**Me:** So it's the positive range of a Java `int`. The leftmost of the 32 bits, the sign bit, is always 0. That makes things easier. Would you also want it to work for negative numbers?

**Interviewer:** Not required. But you may tell me what your code does with them.

**Me:** Good, I'll keep that in mind when I choose the shift operator. May I use `Integer.bitCount`?

**Interviewer:** In a real project, yes. Here I want to see how you would do it.

**Me:** One more: is it called once, or many times? The first question is about one call, but I could prepare a table for many.

**Interviewer:** Think about one call first. We'll come to the other case.

**Me:** Let me take 11 by hand: 11 = 8 + 2 + 1, so `1011`, three ones. And 128 is one power of two, so a single 1. A good method should notice that there is only one thing to find in 128.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2^31 − 1 | n fits in an `int`. There are at most 31 digits, and the sign bit is 0. |
| n is at least 1 | There is always at least one 1. The answer is between 1 and 31. |
| Follow-up: many calls | A table that is prepared once can pay off. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Negative numbers are not required | `>>` and `>>>` give the same result here. I still choose `>>>`. |
| No built-in count | I write the loop myself. |
| One call first | I minimize the steps of a single call, without preparation. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I count in the 32-bit form of Java | Zeros on the left do not change the count. |
| I may change the parameter `n` | Java passes a copy, so the caller sees nothing. |

### Edge cases I will keep in mind

- n = 1: the smallest input.
- One 1 far to the left: 128 and 2^30 = 1073741824.
- Only ones: n = 2147483647.
- A zero between many ones: n = 2147483645.

## 4. Think out loud: from first idea to best solution

> "An `int` has 32 positions, so I can look at each of them. That is always 32 steps. I can stop earlier when nothing is left. And best of all, I would touch only the ones and skip the zeros."

### Approach 1: Check all 32 positions

#### What I say out loud

> "I take each position from 0 to 31, move that bit to the right end, and look whether it's a 1. It is always 32 steps, no matter which number. That's constant time, and it's hard to get wrong."

#### Intuition

`n >>> i` moves all bits i places to the right. The bit from position i is now the last one. `& 1` keeps only the last bit and clears all others.

```text
n = 11            0 ... 0 0 1 0 1 1
n >>> 3           0 ... 0 0 0 0 0 1     bit 3 is now the last one
(n >>> 3) & 1                     1     so bit 3 is a 1
```

#### Algorithm

1. `count = 0`.
2. For i from 0 to 31, add `(n >>> i) & 1` to `count`.
3. Return `count`.

#### Why it is correct

An `int` has exactly 32 bits. Each is looked at once and adds its own value, 0 or 1. So the sum is the number of ones.

#### Dry run

n = 11 = `1011`:

| i | n >>> i | Last bit | count after |
|---|---|---|---|
| 0 | `1011` | 1 | 1 |
| 1 | `101` | 1 | 2 |
| 2 | `10` | 0 | 2 |
| 3 | `1` | 1 | 3 |
| 4 to 31 | `0` | 0 | 3, twenty-eight steps for nothing |

#### Java code

```java title="Approach 1: check all 32 positions"
class Solution {
    public int hammingWeight(int n) {
        int count = 0;
        for (int i = 0; i < 32; i++) {
            count += (n >>> i) & 1;     // the bit at position i, moved to the right end
        }
        return count;
    }
}
```

#### Time complexity

**O(w)**, where w is the number of bits in the type. For an `int`, w = 32, so this is always 32 steps and counts as O(1).

#### Space complexity

**O(1)**: two variables.

#### The bridge to the next approach

> "For 11, the last 28 steps look only at zeros. After four steps the shifted number is 0. When it is 0 there can't be any more ones. So I shift n itself and stop at 0."

### Approach 2: Shift until nothing is left

#### What I say out loud

> "I look at the last digit, add it, and shift n to the right. When n is 0, I stop. Now the steps depend on the number: one step per binary digit. I use the shift with three arrows, because it fills with zeros on the left. Then the loop ends for every input, even a negative one."

#### Intuition

The number gets shorter by one digit with every step. After its highest 1 has left on the right, the number is 0.

Why three arrows? Java has two shifts to the right.

```text
-8               1111 1111 ... 1111 1000
-8 >>  1         1111 1111 ... 1111 1100     copies the sign bit on the left
-8 >>> 1         0111 1111 ... 1111 1100     puts a 0 on the left
```

With `>>`, a negative number never becomes 0. It ends at −1, which consists of ones only, and stays there. For the inputs of this problem both shifts give the same result, because the leftmost bit is 0. The lesson [[a13-and-or-xor|AND, OR and XOR]] shows both shifts on more values.

#### Algorithm

1. `count = 0`.
2. While n is not 0: add `n & 1` to `count`, then `n >>>= 1`.
3. Return `count`.

#### Why it is correct

**Invariant:** `count` plus the ones that are still in `n` is always the answer. It holds at the start, when `count` is 0. Each step moves the last digit from `n` into `count`. At the end `n` is 0 and has no ones, so `count` is the answer. The loop ends because `>>>` puts a 0 on the left each time, so after at most 32 steps nothing is left.

#### Dry run

n = 11:

| Step | n before | Last digit | count after | n after |
|---|---|---|---|---|
| 1 | `1011` | 1 | 1 | `101` |
| 2 | `101` | 1 | 2 | `10` |
| 3 | `10` | 0 | 2 | `1` |
| 4 | `1` | 1 | 3 | `0`, stop |

Four steps instead of 32. For n = 128 it takes 8 steps, and seven of them find a 0.

#### Java code

```java title="Approach 2: shift until n is 0"
class Solution {
    public int hammingWeight(int n) {
        int count = 0;
        while (n != 0) {
            count += n & 1;
            n >>>= 1;                   // fills with 0 on the left, so the loop always ends
        }
        return count;
    }
}
```

#### Time complexity

**O(log n)**: one step per binary digit, which is ⌊log₂ n⌋ + 1 steps. For the largest n that is 31.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "128 needs eight steps for a single 1, and 2^30 needs 31. The zeros between the ones still cost a step each. I would like to jump straight to the lowest 1. What happens if I subtract 1? The zeros at the end borrow from exactly that place."

### Approach 3: Remove the lowest 1 in each step (recommended)

#### What I say out loud

> "`n & (n - 1)` is n without its lowest 1. All other bits stay. So I repeat this until n is 0 and count the repetitions. The loop runs once per 1. For 128 that's one step instead of eight."

#### Intuition

Subtracting 1 changes the end of the number, from the lowest 1 to the right. The lowest 1 becomes 0 and the zeros behind it become ones. The left part does not change.

```text
n            1 0 1 1 0 0 0      88
n - 1        1 0 1 0 1 1 1      87
             -------------
n & (n - 1)  1 0 1 0 0 0 0      80
             |___| |
             same  the lowest 1 is gone
```

Notice the right part: wherever `n` has a 1, `n - 1` has a 0, and the other way round. AND gives 0 in all these columns. In the left part both are equal, and AND keeps them. This is **Kernighan's method**. [[a13-set-bit|The lesson on single bits]] derives it too.

#### Algorithm

1. `count = 0`.
2. While n is not 0: `n = n & (n - 1)` and `count++`.
3. Return `count`.

#### Why it is correct

If n is not 0, it has a lowest 1. The step removes this 1 and nothing else, as shown above. So each repetition reduces the number of ones by exactly one. The loop ends when there are no ones, and `count` is the number of ones that were removed. **Invariant:** `count` plus the ones left in `n` is the answer.

**The 20-second version:** "Subtracting one flips the lowest 1 and the zeros after it. AND with the old number clears exactly these places. So each round removes one 1, and the number of rounds is the number of ones."

#### Dry run

n = 11:

| Step | n before | n − 1 | n & (n − 1) | count after |
|---|---|---|---|---|
| 1 | `1011` (11) | `1010` | `1010` (10) | 1 |
| 2 | `1010` (10) | `1001` | `1000` (8) | 2 |
| 3 | `1000` (8) | `0111` | `0000` (0) | 3 |

Step 3 jumps over three zeros at once. Here are the steps of all three approaches, counted in a run:

| n | Ones | Approach 1 | Approach 2 | Approach 3 |
|---|---|---|---|---|
| 11 | 3 | 32 | 4 | 3 |
| 128 | 1 | 32 | 8 | 1 |
| 1073741824 (2^30) | 1 | 32 | 31 | 1 |
| 2147483645 | 30 | 32 | 31 | 30 |

#### Java code

```java title="Approach 3: remove the lowest 1 (one step per 1)"
class Solution {
    public int hammingWeight(int n) {
        int count = 0;
        while (n != 0) {
            n &= n - 1;                 // removes the lowest 1, keeps the rest
            count++;
        }
        return count;
    }
}
```

#### Time complexity

**O(k)**, where k is the number of ones in n, so it depends on the answer itself. In the worst case k = 31, for n = 2147483647. As a function of n that is O(log n).

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "For one call this is good. The follow-up asks about many calls. Then I would like to avoid a loop whose length depends on the number. There are two ideas. I can prepare the answers for small pieces of a number in a table. Or I can count in all parts of the number at the same time."

### Alternative: A table for one byte

#### What I say out loud

> "An `int` consists of four bytes. A byte has only 256 different values. I compute the count for all of them once and store it. Then each call is four lookups and three additions."

#### Intuition

The ones of a number are the ones of its four bytes together.

```text
2147483645 =  01111111  11111111  11111111  11111101
ones              7   +     8   +     8   +     7     = 30
```

A table for all numbers would need two billion entries. A table for one byte needs 256.

#### Algorithm

1. Once: for i from 1 to 255, `ONES[i] = ONES[i >> 1] + (i & 1)`. This is the table from [[nc-counting-bits|Counting Bits]].
2. For each call, cut n into four bytes with a shift and `& 255`.
3. Add the four table entries.

#### Why it is correct

The four bytes cover all 32 bits, and no bit belongs to two bytes. So the four counts add up to the count of the whole number. The table is correct because `i >> 1` is i without its last digit.

#### Dry run

n = 11:

| Byte | Bits | Value | Table entry | Sum |
|---|---|---|---|---|
| 1, highest | `00000000` | 0 | 0 | 0 |
| 2 | `00000000` | 0 | 0 | 0 |
| 3 | `00000000` | 0 | 0 | 0 |
| 4, lowest | `00001011` | 11 | 3 | 3 |

#### Java code

```java title="Alternative: a table for one byte (many calls)"
class Solution {
    private static final int[] ONES = buildTable();

    /** ONES[i] is the number of ones in i, for every value of one byte. */
    private static int[] buildTable() {
        int[] ones = new int[256];
        for (int i = 1; i < 256; i++) ones[i] = ones[i >> 1] + (i & 1);
        return ones;
    }

    public int hammingWeight(int n) {
        return ONES[n >>> 24]               // the highest byte
             + ONES[(n >>> 16) & 255]
             + ONES[(n >>> 8) & 255]
             + ONES[n & 255];               // the lowest byte
    }
}
```

#### Time complexity

**O(1)** per call: four lookups for every number. The table costs 255 steps, once.

#### Space complexity

**O(1)**: 256 entries, independent of n and of the number of calls.

#### The bridge to the next approach

> "The table needs memory that is read in every call. There is also a way without any table: add neighbouring bits, then neighbouring pairs, then groups of four. All groups are added in one operation."

### Alternative: Add up neighbouring groups in parallel

#### What I say out loud

> "I read the number as 32 small counters of one bit each. One line adds each counter to its neighbour, for all of them at once. After five lines there is one counter for the whole number."

#### Intuition

A single bit is already a count: how many ones are in this one place. Two neighbours together give a count from 0 to 2, and this fits into the two bits they occupy. So the counts can stay inside the number. This is divide and conquer, done in all places at the same time.

```mermaid title="Adding neighbours for the last eight bits of 11 = 00001011"
flowchart TD
  A["0 0 | 0 0 | 1 0 | 1 1"] -->|"add single bits"| B["pairs: 0, 0, 1, 2"]
  B -->|"add pairs"| C["groups of 4: 0, 3"]
  C -->|"add groups of 4"| D["byte: 3"]
```

The mask selects one half of the counters. The shift brings the other half to the same places.

```text
n                             1011
n & 0101                      0001     every second bit
(n >>> 1) & 0101              0101     the bits on their left
sum                           0110     read as pairs: 01 | 10 = 1 and 2
```

#### Algorithm

1. Add neighbouring bits with the mask `0101…`.
2. Add neighbouring pairs with the mask `0011…`.
3. Do the same for groups of 4, 8 and 16 bits.
4. The number itself is now the count.

#### Why it is correct

**Invariant:** after the line for size s, each group of 2s bits holds the number of ones that were in these 2s bits at the start. Each line adds the counts of the two halves of a group. The sum always fits: a group of 2 bits holds at most 2, a group of 4 at most 4, and so on up to 32. So no counter can spill into its neighbour. After size 16 there is one group with all 32 bits.

#### Dry run

n = 11 and n = 2147483645:

| After the line for size | n = 11 | n = 2147483645, all 32 bits |
|---|---|---|
| start | `1011` | `01111111111111111111111111111101` |
| 1 | `0110`: 1 and 2 | `01101010101010101010101010101001` |
| 2 | `0011`: 3 | `00110100010001000100010001000011` |
| 4 | `0011` | `00000111000010000000100000000111`: 7, 8, 8, 7 |
| 8 | `0011` | `00000000000011110000000000001111`: 15, 15 |
| 16 | 3 | 30 |

Notice the line for size 4: 7, 8, 8 and 7 are the same four numbers as in the table version.

#### Java code

```java title="Alternative: add neighbouring groups (five lines, no loop)"
class Solution {
    public int hammingWeight(int n) {
        n = (n & 0x55555555) + ((n >>> 1) & 0x55555555);    // counts for 2 bits
        n = (n & 0x33333333) + ((n >>> 2) & 0x33333333);    // counts for 4 bits
        n = (n & 0x0f0f0f0f) + ((n >>> 4) & 0x0f0f0f0f);    // counts for 8 bits
        n = (n & 0x00ff00ff) + ((n >>> 8) & 0x00ff00ff);    // counts for 16 bits
        n = (n & 0x0000ffff) + ((n >>> 16) & 0x0000ffff);   // the count for all 32
        return n;
    }
}
```

#### Time complexity

**O(log w)** lines for w bits: five for an `int`. Each line has four operations, so 20 operations for every number.

#### Space complexity

**O(1)**: no table.

## 5. Comparison table

n is the number, k the number of ones in it, and w = 32 the number of bits of an `int`.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All 32 positions | O(w), always 32 steps | O(w) | O(1) |
| 2. Shift until 0 | O(log n) | O(log n), 31 steps | O(1) |
| 3. Remove the lowest 1 | O(k) | O(log n), 31 steps | O(1) |
| Alternative: byte table | O(1), 4 lookups | O(1) after 255 steps of preparation | O(1), 256 entries |
| Alternative: parallel groups | O(log w), 5 lines | O(log w) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All positions | No stop condition to get wrong | Same work for every number | As a safe first version |
| 2. Shift until 0 | Stops early for small numbers | Walks over zeros; `>>` is a trap | If n is small |
| 3. Remove the lowest 1 | One step per 1, short | The trick needs an explanation | The answer to give |
| Alternative: byte table | Same small work for every call | Needs a prepared table | Follow-up: many calls |
| Alternative: parallel groups | No loop, no memory | Hard to remember | Follow-up, if tables are not wanted |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. I would mention the 32 checks, then go to `n & (n - 1)` and explain it with one small picture.

**Is it optimal?** For a fixed size of 32 bits every approach here is O(1), so the notation cannot tell them apart. In steps, Approach 3 is the best of the simple loops: it never needs more rounds than Approach 2.

**When another is better in practice:** in real code, `Integer.bitCount(n)`. The Java runtime can replace it with one processor instruction where the hardware has it. If I have to write it myself for very many calls, the byte table or the parallel groups give the same small cost for each number.

**Where to stop:** after Approach 3, unless the interviewer asks for the follow-up. Do not try to recall the five masks without being asked.

## 7. Interview script: code it and test it

### What I say while coding

> "`count` starts at 0. The loop runs while n is not 0. I write 'not 0' and not 'greater than 0', so it would also work for a negative number."

> "`n &= n - 1` removes the lowest 1. Then I count it."

> "I change the parameter. That's fine, because Java passes a copy of the number."

### Testing out loud

**n = 11 (normal case):** traced in section 4: 11 → 10 → 8 → 0. Three rounds, it returns 3.

**n = 128:** `10000000 & 01111111` is 0. One round, it returns 1.

**n = 1:** `1 & 0` is 0. One round, it returns 1.

**n = 2^30:** `n - 1` consists of 30 ones, and AND gives 0. One round, it returns 1.

**n = 2147483647, only ones:** each round removes the last 1: `…1111`, `…1110`, `…1100`. After 31 rounds n is 0. It returns 31.

**n = 2147483645, one zero:** the last eight bits are `11111101`. The first round gives `11111100`, the next one `11111000`. The zero at position 1 costs no extra round. After 30 rounds it returns 30.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Range, sign, built-in function, number of calls |
| First version | 4 min | 32 positions, then shift until 0 |
| Better version | 6 min | Picture of n and n − 1, one round per 1 |
| Code | 2 min | Four lines |
| Test | 4 min | 11, 128, only ones |
| Follow-up: many calls | 12 min | Byte table, then parallel groups |
| Other follow-ups | 10 min | All numbers up to n, two numbers |
| Reserve | 5 min | |

The first solution takes a few minutes. The rest of the interview is about reasons and about the follow-up, so prepare the byte table.

**When stuck:** write the shift version. It is correct and short. Then take 128 and say what bothers you: seven steps for zeros. This leads to the question how to jump to the next 1.

**If you forget the trick:** write a number like `101100` and subtract 1 on paper. Compare both lines column by column.

## 9. Interviewer challenges

### About the idea

#### Why does `n & (n - 1)` remove exactly one 1?

**What they are testing:** whether you understand the trick or only remember it.

**How to reason:** split the number at its lowest 1.

**What I say:** "The number ends with a 1 followed by some zeros, maybe none. Subtracting 1 has to borrow from that 1. It becomes 0, and the zeros become ones. To the left nothing changes. AND keeps the equal left part and clears the end. So exactly the lowest 1 is gone."

**Nuance:** the same expression tests for a power of two: such a number has a single 1, so the result is 0. For that test, 0 itself must be excluded. See [[a13-powers-of-two|powers of two]].

#### You say O(1) for all of them. Then why is one better?

**What they are testing:** honest use of complexity.

**How to reason:** name the variable that you hold fixed.

**What I say:** "With 32 bits fixed, everything is bounded by a constant. So I compare the number of steps: always 32, or the number of digits, or the number of ones. If the number of bits w were a variable, the first loop would be O(w) and the last one O(k), where k is the number of ones."

**Nuance:** for random numbers about half of the bits are ones, so the gain is about a factor of two. For numbers with few ones it is much larger.

### About the code

#### What happens with a negative number?

**What they are testing:** knowledge of the two right shifts.

**How to reason:** ask when each loop ends.

**What I say:** "The statement excludes it. My loop counts the ones of the 32-bit form, so −1 gives 32. With `>>` the shift version would never end, because the sign bit is copied and the number stops at −1. With `>>>` it ends."

**Nuance:** the condition matters too. With `while (n > 0)`, a negative number returns 0 at once, for example for −8, which has 29 ones.

#### A million calls. What do you change?

**What they are testing:** the follow-up from the statement.

**How to reason:** move work out of the call. Ask what can be prepared, and how large it may be.

**What I say:** "I prepare a table with the counts for all 256 bytes. Each call adds four entries. A table for 16 bits works too: 65,536 entries and two lookups. If the same numbers come again and again, I could store results in a map, but a hash lookup costs more than four array reads, so I wouldn't."

**Nuance:** a larger table is not always faster. It may not fit into the fast memory near the processor. I would measure before I choose the 16-bit version.

## 10. Follow-up questions the interviewer might ask

**"Return the counts for all numbers from 0 to n."**
Reuse smaller answers: `ans[i] = ans[i >> 1] + (i & 1)`. O(n) time in total. This is [[nc-counting-bits|Counting Bits]].

**"In how many positions do two numbers differ?"**
XOR has a 1 exactly where they differ. So count the ones of `a ^ b`. The steps are the number of differences, O(1) space. [[cses-hamming-distance|Hamming Distance]] does this for many strings.

**"The input is a `long`."**
The loop stays the same with a `long` variable, and at most 64 rounds. The table version needs eight lookups.

**"The number has a million bits, in an `int` array."**
Add the count of each element. For m elements that is O(m) work with the byte table, and O(1) extra space.

**"Is the number of ones even or odd?"**
Count and take `& 1`. Or fold the number with XOR: `n ^= n >>> 16`, then 8, 4, 2, 1, and look at the last bit. Five steps for 32 bits, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Saying Approach 3 needs one step per digit.** It needs one per 1. For 128 that is 1 step and not 8.
- **Calling 32 steps "slow".** It is constant. The reason to improve it is many calls, or numbers with few ones.
- **Building a table for every `int`.** Two billion entries do not fit. The table must be for a small piece.
- **Writing the digits into a string first.** It gives the right count, but it creates a new object of up to 31 characters in every call.

### Implementation mistakes

> [!MISTAKE] The wrong right shift
> `n >>= 1` in a loop `while (n != 0)` never ends for a negative number. For −8 I stopped my test after 100,000 steps, and n was −1 (verified). The inputs here are positive, so tests do not show this bug.

- **`(n & (1 << i)) == 1`.** The result of the AND is `1 << i`, not 1. For 11 this counts only the bit at position 0 and returns 1 (verified). Compare with `!= 0`.
- **`n & 1 == 1` without parentheses.** `==` binds stronger than `&` in Java. The compiler rejects it: "bad operand types for binary operator" (verified).
- **Computing `n & (n - 1)` without storing it.** Then n does not change, and the loop does not end.
- **No `& 255` in the table version.** `ONES[n >>> 16]` for 2147483645 asks for index 32767 and throws an `ArrayIndexOutOfBoundsException` (verified).

## 12. Pattern recognition

**The pattern:** walk over the ones of a number, not over all positions. `n & (n - 1)` removes the lowest one.

**Signals in the problem statement:**

- "Number of set bits", "Hamming weight", "how many positions differ".
- A set is stored as bits, and you need its size or its elements.
- A power of two has to be recognized: it has one 1.

**Related problems in this list:**

- [[nc-counting-bits|Counting Bits]]: the same count for all numbers up to n.
- [[cses-hamming-distance|Hamming Distance]]: counts the ones of an XOR for many pairs.
- [[nc-reverse-bits|Reverse Bits]]: reads the digits with `& 1` and `>>>`, and uses the same groups of 1, 2, 4, 8 and 16 bits.
- [[nc-bitwise-and-of-numbers-range|Bitwise AND of Numbers Range]]: can be solved by removing the lowest 1 again and again.
- [[nc-single-number|Single Number]]: another short bit trick with a longer reason.

**Takeaway:** if only the ones matter, use a step that goes from one to the next.

## 13. 60-second revision card

**Key insight:** `n - 1` differs from `n` only from the lowest 1 to the right. So `n & (n - 1)` removes that 1.

**Invariant:** `count` plus the ones left in `n` is the answer.

**Complexity:** O(k) time for k ones, at most 31 rounds here. O(1) space.

**Code skeleton:**

```java title="Number of 1 Bits: remove the lowest 1" fragment="public int hammingWeight(int n)"
int count = 0;
while (n != 0) {
    n &= n - 1;     // one 1 less
    count++;
}
return count;
```

**Main traps:**

- `>>` copies the sign bit. Use `>>>` when you shift until 0.
- `!= 0` as the condition, not `> 0`.
- Test a bit with `!= 0`, not with `== 1`.
- Follow-up with many calls: 256 table entries, four lookups.

**What to say in one breath:** "Subtracting one flips the lowest 1 and everything to its right. AND with the original number clears exactly that part. So each round removes one 1, and I count the rounds. For many calls I use a table with the counts of all 256 bytes."
