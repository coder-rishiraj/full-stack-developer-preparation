---
problemId: nc-reverse-bits
title: Reverse Bits
source: neetcode
sourceUrl: https://leetcode.com/problems/reverse-bits/
difficulty: easy
patterns: [bit-manipulation, divide-and-conquer]
relatedLessons: [a13-and-or-xor, a13-set-bit, a13-powers-of-two, a14-manual-testing]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get an integer `n`, stored in 32 bits. Reverse the order of all 32 bits: the last bit becomes the first one, the second to last becomes the second one, and so on. Return the integer that these reversed bits stand for.

**Example 1**

- Input: `n = 43261596`
- Output: `964176192`
- Why: the bits `00000010100101000001111010011100`, read from right to left, are `00111001011110000010100101000000`.

**Example 2**

- Input: `n = 2147483644`
- Output: `1073741822`
- Why: `01111111111111111111111111111100` becomes `00111111111111111111111111111110`.

**What the problem statement guarantees**

- 0 ≤ n ≤ 2^31 − 2.
- n is even.
- Follow-up in the statement: how would you optimize the function if it is called many times?

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The idea is easy to say, but the zeros on the left side of the number cause many wrong answers. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Take n = 12. Write it with all 32 bits and reverse it on paper. Is the result a small or a large number?
3. Write code that builds the result step by step. How many steps does it need for n = 12?
4. Test with n = 12 and n = 2, not only with the examples.
5. Then think about the follow-up: what would you store between calls?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> You can read the bits of a number from right to left. If you write each one at the right end of a new number, in which order do they stand in the new number?

> [!HINT] Hint 2: the kind of tool you need
> `n & 1` gives the last bit. `n >>> 1` removes it. Shifting a result to the left makes a free place at its right end. How often do you have to do this, also when n is already 0?

> [!HINT] Hint 3: almost the whole plan
> Repeat exactly 32 times: shift `result` left by one, put the last bit of n into the free place, shift n right by one. Do not stop when n becomes 0, because the zeros on the left side of n belong on the right side of the result.

**Check yourself before revealing the walkthrough**

- [ ] My method returns 805306368 for n = 12
- [ ] It returns 1073741824 for n = 2, and 2 for n = 1073741824
- [ ] It returns 0 for n = 0
- [ ] Applying my method twice gives the original number

## 3. Interview script: understand the problem (≈3 min)

**Me:** I reverse the bits, not the decimal digits. And it's all 32 bits, including the zeros on the left?

**Interviewer:** Yes. The number always has 32 bits.

**Me:** That is important. If I take 12, which is `1100`, and reverse only these four digits, I get `0011`, which is 3. With all 32 bits, the two ones land near the left end, and the result is a large number.

**Interviewer:** Right. Which one do you want to return?

**Me:** The large one. Now the sign. Java's `int` uses the leftmost bit for the sign. That bit of the result is the rightmost bit of n. If n were odd, the result would be negative.

**Interviewer:** Look at the constraints. n is even.

**Me:** Then the last bit of n is 0, so the first bit of the result is 0, and the result is never negative. And n is at most 2^31 − 2, so its first bit is 0 too, and the result is even. So the result is a valid input again. That gives me a good test: reversing twice must return n.

**Interviewer:** Good observation.

**Me:** For 12, by hand:

```text
n        00000000 00000000 00000000 00001100     12
result   00110000 00000000 00000000 00000000     805306368
```

**Me:** The ones stand at positions 2 and 3, counted from the right. In the result they stand at 31 − 2 = 29 and 31 − 3 = 28. And 2^29 + 2^28 is 805306368.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n has 32 bits | Exactly 32 bits have to be moved, also the leading zeros. |
| 0 ≤ n ≤ 2^31 − 2 | The sign bit of n is 0. n can be 0. |
| n is even | The sign bit of the result is 0, so the result is not negative. |
| Follow-up: many calls | Preparing a table can pay off. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Leading zeros count | I may not stop when n becomes 0. |
| The result is an `int` | No conversion to a larger type is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I may use shifts and the operators `&` and `\|` | They are the natural tools here. I would not call `Integer.reverse`. |
| It is good if the code also works for odd or negative numbers | Not required, but the bit version gives it for free. |

### Edge cases I will keep in mind

- n = 0: all bits are 0.
- n = 2: a single 1 at the right end, which moves to the left end.
- n = 2^30 = 1073741824: the opposite case.
- n = 2147483646: `0111…1110` is the same in both directions.
- n = 2147483644: Example 2, close to the largest input.

## 4. Think out loud: from first idea to best solution

> "Reversing text is a task I know, so the first idea is to go through a string of 32 characters. Then I leave out the string and move the bits directly, one per step. At the end I look for a way to move many bits in one step."

### Approach 1: Reverse a text of 32 characters

#### What I say out loud

> "I turn the number into its binary text, fill it up with zeros to 32 characters, reverse the text and convert it back. It's easy to check with my eyes. It creates several objects for a job on a single number, so I would not stop here."

#### Intuition

A number written as text can be reversed like any other text. There is one trap: Java leaves out leading zeros when it writes a number in binary. For 12 it writes `1100`, four characters. The 28 missing zeros must be added before reversing.

#### Algorithm

1. `bits = Integer.toBinaryString(n)`.
2. Put `32 - bits.length()` zeros in front.
3. Reverse the text.
4. Read the text as a binary number and return it.

#### Why it is correct

After step 2 the text has one character for every bit of n, in order. Reversing moves the character at place i to place 31 − i, which is what the task asks for. The first character of the reversed text is the last bit of n. It is 0, because n is even. So the number fits into a non-negative `int`, and `Integer.parseInt` accepts it.

#### Dry run

n = 12:

| Step | Text |
|---|---|
| Binary text | `1100` |
| Filled to 32 characters | `00000000000000000000000000001100` |
| Reversed | `00110000000000000000000000000000` |
| As a number | 805306368 |

#### Java code

```java title="Approach 1: reverse a text of 32 characters"
class Solution {
    public int reverseBits(int n) {
        String bits = Integer.toBinaryString(n);             // without leading zeros
        String all = "0".repeat(32 - bits.length()) + bits;  // now exactly 32 characters
        String reversed = new StringBuilder(all).reverse().toString();
        return Integer.parseInt(reversed, 2);                // n is even, so this is not negative
    }
}
```

#### Time complexity

**O(w)**, where w = 32 is the number of bits. Four passes over at most 32 characters each. As w is fixed, this is O(1).

#### Space complexity

**O(w)** for the texts, about a hundred characters. This is constant too, but every call creates new objects.

#### The bridge to the next approach

> "I translate bits into characters, move them, and translate back. The bits are already there in the number. I can read the last one with `& 1` and write it into a result directly. Then there is no text, and also no problem with a first digit that means a sign."

### Approach 2: Move one bit per step (recommended)

#### What I say out loud

> "I take the last bit of n and append it on the right side of the result. Then I shift n to the right to get the next one. The first bit I take ends up at the far left of the result, because 31 others follow it. I do this exactly 32 times."

#### Intuition

Think of two stacks of cards. You take the top card of the first stack and put it on the second one, 32 times. The second stack then has the opposite order. Here the "top" is the right end of both numbers.

```text
n = 12, only the last bits of n and of result are shown

start      n  ...0 0 1 1 0 0     result  (empty, all zeros)
step 1     n  ...0 0 0 1 1 0     result  0
step 2     n  ...0 0 0 0 1 1     result  0 0
step 3     n  ...0 0 0 0 0 1     result  0 0 1
step 4     n  ...0 0 0 0 0 0     result  0 0 1 1
steps 5 to 32: n is 0, and result gets 28 more zeros on the right
```

Notice the last line. After step 4 nothing is left in n, but the result is only 3 at that moment. The 28 zeros push the two ones to their final places.

#### Algorithm

1. `result = 0`.
2. Repeat 32 times:
   - Shift `result` left by one place. Its last bit is now 0.
   - Put the last bit of n there: `result = (result << 1) | (n & 1)`.
   - Remove this bit from n: `n >>>= 1`.
3. Return `result`.

#### Why it is correct

**Invariant:** after i steps, the last i bits of `result` are the last i bits of the original n, in opposite order.

- It holds for i = 0.
- Step i + 1 takes the next bit of n, the one at position i. It goes to the right of the bits that are already there. So the i + 1 bits are again in opposite order.

After 32 steps all bits are moved. The bit from position i was written in step i + 1 and then shifted 31 − i more times. So it stands at position 31 − i.

The 32 shifts of `result` lose nothing: the first bit written reaches the leftmost place only after the last step.

**The 20-second version:** "I read the bits of n from right to left and write them from left to right. Each new bit pushes the older ones one place to the left. After exactly 32 steps, the first bit is at the far left, and the order is reversed."

#### Dry run

n = 12:

| Step | Last bit of n | result after | n after | Remark |
|---|---|---|---|---|
| 1 | 0 | 0 | 6 | |
| 2 | 0 | 0 | 3 | |
| 3 | 1 | 1 | 1 | the first 1 arrives |
| 4 | 1 | 3 | 0 | n is empty, but the work is not done |
| 5 | 0 | 6 | 0 | from here on the result only doubles |
| 6 | 0 | 12 | 0 | |
| 16 | 0 | 12288 | 0 | |
| 31 | 0 | 402653184 | 0 | |
| 32 | 0 | 805306368 | 0 | done |

#### Java code

```java title="Approach 2: move one bit per step (32 steps)"
class Solution {
    public int reverseBits(int n) {
        int result = 0;
        for (int i = 0; i < 32; i++) {              // always 32 steps, also when n is 0
            result = (result << 1) | (n & 1);       // append the last bit of n
            n >>>= 1;                               // and remove it
        }
        return result;
    }
}
```

#### Time complexity

**O(w)** for w bits: 32 steps with four operations each, for every input. This is O(1) for an `int`.

#### Space complexity

**O(1)**: two numbers and a counter.

#### The bridge to the next approach

> "Each step moves a single bit, although every operation works on 32 bits at once. Can one operation move many bits to the right place? Think of the first and the second half of the number. In the result, the halves have changed places, and each half is reversed in itself. So I can swap the halves with two shifts, and then I have the same problem for numbers of 16 bits, twice. I can solve both at the same time."

### Approach 3: Swap halves, then quarters, down to single bits

#### What I say out loud

> "I swap the two halves of 16 bits. Then I swap neighbouring groups of 8 bits, then of 4, of 2 and of 1. Each swap needs a mask, two shifts and an OR, and works on the whole number. After five rounds all bits are reversed."

#### Intuition

Take a small case with eight letters instead of bits. Reverse it by swapping larger and then smaller groups.

```text
a b c d e f g h        start
e f g h | a b c d      halves swapped
g h | e f | c d | a b  pairs swapped inside each half
h g f e d c b a        neighbours swapped
```

Three rounds for eight letters. Five rounds for 32 bits, because 2^5 = 32.

How are groups swapped in a number? A **mask** is a number that has ones exactly in the places I want to keep. For groups of 4 bits, the mask `0xf0f0f0f0` keeps the left group of each pair, and `0x0f0f0f0f` keeps the right one. The left groups move right, the right groups move left, and OR puts both together. This is divide and conquer; [[nc-number-of-1-bits|Number of 1 Bits]] counts in the same groups.

#### Algorithm

1. Swap the two halves of 16 bits.
2. In each half, swap the two groups of 8 bits.
3. Do the same with groups of 4, 2 and 1 bits.

#### Why it is correct

Reversing a block means: swap its two halves, and reverse each half in itself. Round 1 swaps the halves of the block of 32 bits. Round 2 does the same in both blocks of 16 bits at once, and so on. After the round with single bits, the blocks have one bit, and there is nothing left to reverse.

Another way to see it: position i has five binary digits. Each round flips one of them: a swap of the 16-bit halves flips the digit worth 16, and so on. After all rounds every digit is flipped, and that turns i into 31 − i.

**The shift must be `>>>`.** During the work the leftmost bit can be 1. Then `>>` would fill the left side with ones, and these would be mixed into the result.

#### Dry run

n = 43261596, Example 1:

```text
start          0000 0010 1001 0100 0001 1110 1001 1100
halves of 16   0001 1110 1001 1100 0000 0010 1001 0100
groups of 8    1001 1100 0001 1110 1001 0100 0000 0010
groups of 4    1100 1001 1110 0001 0100 1001 0010 0000
groups of 2    0011 0110 1011 0100 0001 0110 1000 0000
single bits    0011 1001 0111 1000 0010 1001 0100 0000
```

Notice the third and the fourth line: in each byte the two groups of four have changed places, `1001 1100` became `1100 1001`. As numbers:

| Round | Groups of | Value after the round | Remark |
|---|---|---|---|
| 1 | 16 | 513540756 | |
| 2 | 8 | −1675717630 | negative: the leftmost bit is 1 for now |
| 3 | 4 | −907982560 | |
| 4 | 2 | 917771904 | |
| 5 | 1 | 964176192 | the expected answer |

For n = 12 the values are 786432, 201326592, −1073741824, 805306368 and 805306368. The last round changes nothing there, because it swaps two ones with each other and zeros with zeros.

#### Java code

```java title="Approach 3: swap groups of 16, 8, 4, 2 and 1 bits (5 rounds)"
class Solution {
    public int reverseBits(int n) {
        n = (n >>> 16) | (n << 16);
        n = ((n & 0xff00ff00) >>> 8) | ((n & 0x00ff00ff) << 8);
        n = ((n & 0xf0f0f0f0) >>> 4) | ((n & 0x0f0f0f0f) << 4);
        n = ((n & 0xcccccccc) >>> 2) | ((n & 0x33333333) << 2);
        n = ((n & 0xaaaaaaaa) >>> 1) | ((n & 0x55555555) << 1);
        return n;
    }
}
```

The masks in binary: `0xcccccccc` is `1100 1100 …` and `0xaaaaaaaa` is `1010 1010 …`. `0x33333333` and `0x55555555` are their opposites.

#### Time complexity

**O(log w)** rounds for w bits: five rounds for 32 bits. Counted in operations, that is 3 + 4 · 5 = 23, against 128 in Approach 2 (without the loop counter).

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "For one call there is nothing left to gain. The follow-up speaks of many calls. Then I can prepare something once and use it again. A table for all numbers is far too large, but I can cut the number into bytes. There are only 256 different bytes."

### Alternative: A prepared table for one byte

#### What I say out loud

> "I store the reversed form of all 256 bytes. For each call I cut n into four bytes, look up each one, and put them together in opposite order. That's four lookups per call."

#### Intuition

Reversing 32 bits means two things: reverse the order of the four bytes, and reverse the bits inside each byte. The table does the second part.

```mermaid title="n = 43261596 as four bytes"
flowchart LR
  A["byte 1: 00000010"] -->|"reversed"| E["byte 4: 01000000"]
  B["byte 2: 10010100"] -->|"reversed"| F["byte 3: 00101001"]
  C["byte 3: 00011110"] -->|"reversed"| G["byte 2: 01111000"]
  D["byte 4: 10011100"] -->|"reversed"| H["byte 1: 00111001"]
```

Each byte is reversed by the table and lands at the opposite place. Byte 4, the last one, becomes byte 1 of the result.

#### Algorithm

1. Once: for each i from 1 to 255, `REVERSED[i] = (REVERSED[i >> 1] >> 1) | ((i & 1) << 7)`.
2. For each call: take the last byte of n, look it up, and place it at the far left of the result. Do the same with the other bytes, each one place further to the right.

#### Why it is correct

**The table:** `i >> 1` is i without its last bit, with a 0 in front. Its reversed form therefore ends with a 0. Shifting it right by one removes this 0 and makes room at the left. There goes the last bit of i, which must be the first one in the reversed byte.

**The call:** bit p of byte b moves to bit 7 − p of byte 3 − b, counted from the right. The table does the first part and the shifts do the second. Together, position 8b + p goes to 8(3 − b) + (7 − p) = 31 − (8b + p).

#### Dry run

n = 43261596:

| Byte of n, from the right | Bits | Value | From the table | Shifted left by |
|---|---|---|---|---|
| last | `10011100` | 156 | 57 = `00111001` | 24 |
| third | `00011110` | 30 | 120 = `01111000` | 16 |
| second | `10010100` | 148 | 41 = `00101001` | 8 |
| first | `00000010` | 2 | 64 = `01000000` | 0 |

Together: `00111001 01111000 00101001 01000000` = 964176192.

#### Java code

```java title="Alternative: a table for one byte (many calls)"
class Solution {
    private static final int[] REVERSED = buildTable();

    /** REVERSED[i] holds the eight bits of i in opposite order. */
    private static int[] buildTable() {
        int[] table = new int[256];
        for (int i = 1; i < 256; i++) {
            table[i] = (table[i >> 1] >> 1) | ((i & 1) << 7);
        }
        return table;
    }

    public int reverseBits(int n) {
        return (REVERSED[n & 255] << 24)            // the last byte goes to the front
             | (REVERSED[(n >>> 8) & 255] << 16)
             | (REVERSED[(n >>> 16) & 255] << 8)
             | REVERSED[n >>> 24];                  // the first byte goes to the end
    }
}
```

#### Time complexity

**O(1)** per call: four lookups. The table is built once, in 255 steps.

#### Space complexity

**O(1)**: 256 entries, for any number of calls.

## 5. Comparison table

w = 32 is the number of bits. Since w is fixed, all approaches are O(1) in the size of the input. The table shows the dependence on w.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Text of 32 characters | O(w) | O(w) | O(w) characters |
| 2. One bit per step | O(w), always 32 steps | O(w) | O(1) |
| 3. Swap groups | O(log w), 5 rounds | O(log w) | O(1) |
| Alternative: byte table | 4 lookups | 4 lookups after 255 steps of preparation | O(1), 256 entries |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Text | Easy to follow | New objects in every call; fails for odd n | As a check for other versions |
| 2. One bit per step | Short, easy to derive, works for every `int` | 32 steps | The answer to give |
| 3. Swap groups | Few operations, no loop | Masks are easy to get wrong | As an improvement, if asked |
| Alternative: byte table | Few steps, easy to explain | Memory for the table | Follow-up: many calls |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 2. It is short, I can derive it in a minute, and it has one trap that I can name: exactly 32 steps.

**Is it optimal?** In the notation yes: the number of bits is fixed, so it is O(1). In the number of operations Approach 3 is better. If the interviewer wants fewer steps, I show how the swaps work.

**When another is better in practice:** real code calls `Integer.reverse(n)`. For many calls with my own code I would choose the byte table or the swaps.

**Where to stop:** after Approach 2 with tests. Offer the follow-up in one sentence and let the interviewer decide.

## 7. Interview script: code it and test it

### What I say while coding

> "The loop has a fixed number of 32 steps. I don't write `while (n != 0)`, because the leading zeros of n have to become zeros on the right."

> "First I shift the result, then I add the bit. If I did it the other way round, the last bit would be shifted once too often."

> "`n >>>= 1` with three arrows. For the allowed inputs two arrows would do the same, but three arrows say what I mean: these are 32 bits and not a signed number."

### Testing out loud

**n = 12 (normal case):** traced in section 4: 3 after four steps, then 28 doublings, 805306368.

**n = 0:** every step appends a 0. It returns 0.

**n = 2:**

| Step | Last bit | result after | n after |
|---|---|---|---|
| 1 | 0 | 0 | 1 |
| 2 | 1 | 1 | 0 |
| 3 to 32 | 0 | doubles 30 times | 0 |

It returns 2^30 = 1073741824.

**n = 2^30:** the first 30 bits are 0, so the result stays 0. Step 31 appends the 1, step 32 appends the sign bit 0. The result is `10` in binary: it returns 2. This is the opposite of the test before.

**n = 2147483646:** the bits `0111…1110` read the same in both directions. It returns the same number.

**n = 2147483644:** two zeros come first, then 29 ones, then a 0. After 31 steps the result consists of 29 ones, and the last step appends a 0: `00` + 29 ones + `0`. It returns 1073741822, as in Example 2.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | All 32 bits, sign, why n is even |
| First idea | 3 min | Text with leading zeros |
| Bit by bit | 6 min | Two rows of bits, the fixed number of steps |
| Code | 3 min | Loop with 32 steps |
| Test | 5 min | 12, 0, 2, reversing twice |
| Follow-up: many calls | 10 min | Byte table |
| Fewer steps | 8 min | Swap groups, if there is interest |
| Reserve | 6 min | |

Spend the first minutes on the example n = 12 with 32 bits. It prevents the most common mistake.

**When stuck on the direction:** draw two rows of boxes. Take the right box of the upper row and write it into the lower row. Ask where the next bit has to go relative to it.

**When a test fails:** look at the result in binary, not in decimal. For 12 a wrong result of 3 is `11`, which shows at once that the zeros on the right are missing.

**If you cannot recall the masks:** do not guess. Explain the swaps with eight letters, and derive the mask for groups of 4 from "keep the left group of each pair".

## 9. Interviewer challenges

### About the idea

#### Your loop runs 32 times even for n = 2. Can you stop when n is 0?

**What they are testing:** whether you know what the leading zeros do.

**How to reason:** ask where the zeros of the left side go.

**What I say:** "Not without a correction. For n = 12 the loop would stop after four steps with 3. The remaining 28 zeros still have to be written. I could count the steps and shift the result by the rest at the end: `result << (32 - steps)`. That saves steps for small numbers."

**Nuance:** this correction has its own trap. For n = 0 the rest is 32, and in Java a shift of an `int` by 32 is a shift by 0. Here the result is 0 as well, so it does no harm.

#### How would you optimize it for many calls?

**What they are testing:** the follow-up from the statement.

**How to reason:** find a part that repeats between calls and is small enough to store.

**What I say:** "Single bytes repeat, there are only 256 of them. I store each byte reversed, and one call is four lookups. I wouldn't store whole numbers in a map. There can be about a billion different inputs, and a hash lookup costs more than the work I save."

**Nuance:** the swaps of Approach 3 are a good answer too: no memory at all, and a fixed number of operations. Which one is faster depends on the machine, so I would measure.

#### What if n is odd?

**What they are testing:** how signed numbers behave in Java.

**How to reason:** follow the last bit of n.

**What I say:** "Its last bit goes to the sign position, so the result is negative. For n = 1 the bit version returns −2147483648. The bits are right, only Java reads them as a signed number. `Integer.toUnsignedString` prints the value without a sign. The version with the text would fail, because `parseInt` doesn't accept 2147483648."

**Nuance:** older versions of this problem used any unsigned 32-bit number. The constraint "n is even" avoids this question.

### About the code

#### Why does Approach 3 need `>>>`, if n is never negative?

**What they are testing:** whether you look at intermediate values.

**How to reason:** check the leftmost bit after each round, not only at the start.

**What I say:** "n itself isn't negative, but after a swap the leftmost bit can be 1. In Example 1 it is 1 after the second round. With `>>` the sign bit is copied into the places on its right, and the OR keeps those ones. Example 1 then gives −109565632."

**Nuance:** another common form masks after the shift: `(n >>> 8) & 0x00ff00ff`. There the mask removes copied bits, so `>>` would do no harm in the rounds with a mask.

## 10. Follow-up questions the interviewer might ask

**"Reverse only the last k bits, and leave the others."**
Take the last k bits out with a mask, reverse them with k steps of the loop, and put them back: O(k) time, O(1) space. For k = 32 the mask `(1 << k) - 1` is 0 in Java, so this case needs care.

**"Reverse a `long`."**
64 steps with `long` variables, or six rounds of swaps. With the byte table, eight lookups.

**"Is the bit pattern of n the same in both directions?"**
Compare n with its reversed form, or compare the bits from both ends with two positions, 16 comparisons for 32 bits. O(1) space.

**"Reverse the decimal digits instead."**
The same loop with `% 10` and `/ 10`. It does stop at 0, because leading zeros do not count for decimal numbers, and the result can overflow. This is [[nc-reverse-integer|Reverse Integer]].

**"Reverse the order of the bytes, but keep the bits inside each byte."**
Stop Approach 3 after the first two rounds. This is used when data is exchanged between machines that store the bytes of a number in different orders. O(1).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting the leading zeros.** Reversing `1100` alone gives 3 for n = 12 instead of 805306368 (verified).
- **Reversing the decimal digits.** 12 does not become 21. The task is about the binary form.
- **Expecting a small number for a small input.** A 1 near the right end moves to the left end, so small inputs give large results.
- **Testing only with symmetric numbers.** 0 and 2147483646 give themselves, so they do not show an error.

### Implementation mistakes

> [!MISTAKE] Stopping when n becomes 0
> `while (n != 0)` returns 3 for n = 12, and 15065253 for Example 1 (verified). The loop needs exactly 32 steps.

- **Adding the bit first and shifting afterwards.** The result is shifted once too often: 1610612736 for n = 12, twice the right value (verified).
- **31 steps.** For n = 12 this gives 402653184, half of the right value (verified).
- **No parentheses with `+`.** `result << 1 + (n & 1)` shifts by 1 or 2 and adds nothing. It returns 0 for n = 12 (verified). With `|` in place of `+` the parentheses are not needed, but they help the reader.
- **`>>` in the swaps.** Example 1 gives −109565632, and n = 12 gives −268435456 (verified). For n = 2^30 the result is right by luck.
- **`Integer.parseInt` for an odd n.** The text starts with a 1, and the method throws a `NumberFormatException` (verified for n = 1). The constraints exclude this case.

## 12. Pattern recognition

**The pattern:** take a number apart from the right with `& 1` and `>>>`, and build another number from the left with `<<` and `|`. The faster version swaps groups of equal size with masks.

**Signals in the problem statement:**

- "32 bits" is mentioned: the leading zeros matter.
- The position of the bits matters, not only their number.
- Position i goes to position 31 − i.
- The follow-up asks for many calls: think of a table for small pieces.

**Related problems in this list:**

- [[nc-number-of-1-bits|Number of 1 Bits]]: the same loop over the bits, and the same groups of 1, 2, 4, 8 and 16.
- [[nc-counting-bits|Counting Bits]]: the table there is built like the byte table here, from `i >> 1`.
- [[nc-reverse-integer|Reverse Integer]]: the same idea with decimal digits, where the end of the loop is different.
- [[nc-reverse-string|Reverse String]]: reversing by swapping from both ends.
- [[nc-single-number|Single Number]]: works on all 32 columns at once.

**Takeaway:** say how many bits the number has before you write the loop. For this problem the answer is 32, always.

## 13. 60-second revision card

**Key insight:** read bits from the right end of n, append them at the right end of the result. The first bit read is pushed to the far left.

**Invariant:** after i steps, the last i bits of `result` are the last i bits of the original n in opposite order.

**Complexity:** 32 steps, so O(1) time and O(1) space. With swaps: 5 rounds.

**Code skeleton:**

```java title="Reverse Bits: one bit per step" fragment="public int reverseBits(int n)"
int result = 0;
for (int i = 0; i < 32; i++) {              // not: while (n != 0)
    result = (result << 1) | (n & 1);
    n >>>= 1;
}
return result;
```

**Main traps:**

- Always 32 steps.
- Shift the result first, then add the bit.
- `>>>` when the leftmost bit can be 1.
- Many calls: table with 256 reversed bytes.

**What to say in one breath:** "I take the last bit of n and append it to the result, 32 times. Each new bit pushes the others to the left, so the order is reversed. I can't stop early, because the leading zeros of n become zeros on the right. For many calls I use a table of reversed bytes."
