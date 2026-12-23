---
problemId: cses-removing-digits-ii
title: Removing Digits II
source: cses
sourceUrl: https://cses.fi/problemset/task/2174
difficulty: hard
patterns: [additional, digit-dp, dynamic-programming, greedy]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You are given an integer n. In one step you choose a digit that appears in the current number and subtract it. Repeat this until the number is 0. Print the smallest possible number of steps.

**Example 1** (the CSES example)

- Input: `27`
- Output: `5`
- Why: 27 → 20 → 18 → 10 → 9 → 0. The subtracted digits are 7, 2, 8, 1 and 9.

**Example 2** (an extra example)

- Input: `352`
- Output: `61`
- Why: the digits of a number are at most 9, and often the best available digit is much smaller. So it takes 61 steps, and not 352 / 9 ≈ 39.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^18.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is one of the hardest problems in this section. Solve it for small n first. Then look closely at what repeats.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve the problem for n up to 10^6. Which digit should you subtract in each step? Can you say why?
3. Write down the whole way from 352 to 0. Draw a line wherever the first digit changes.
4. Compare the parts. How does the part with the first digit 2 begin? What would you need to know to predict its length, without walking through it?
5. Think about n = 10^18. How many steps does your way have, and which parts of it look the same?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> While the last two digits run down to 0, the digits before them do not change. Of all these front digits, only one matters for your steps. Which one?

> [!HINT] Hint 2: the kind of tool you need
> When the last two digits go below 0, you borrow from the front, and the last two digits start again near 99. How near can only be one of nine values. So such a part of the way is described by two small numbers. Work out each kind of part once, and store its length.

> [!HINT] Hint 3: almost the whole plan
> For a block of k last digits, store two results for each pair (largest digit in front, distance from the top at the start): the number of steps until the block goes below 0, and how far below 0 it ends. A block of k digits is made of ten blocks of k − 1 digits, one after the other. So the tables for k follow from the tables for k − 1. At the end, use them for the digits of n from right to left.

**Check yourself before revealing the walkthrough**

- [ ] 27 gives 5, and 352 gives 61
- [ ] 100 gives 17
- [ ] 1005 gives 154
- [ ] 10^18 gives 113502443819651915, within a second
- [ ] I can explain why my choice of the digit is always a best one

## 3. Interview script: understand the problem (≈4 min)

**Me:** In each step I subtract one digit of the current number. The digits change after every step, so I always look at the new number. May I subtract a 0?

**Interviewer:** You may, but it's a wasted step.

**Me:** Can I get stuck above 0?

**Interviewer:** What do you think?

**Me:** No. A number larger than 0 has a digit that isn't 0, so I can always go down. And a digit is never larger than the number, so I never get below 0.

**Interviewer:** Right.

**Me:** I know this problem with n up to 10^6. How large is n here?

**Interviewer:** Up to 10^18.

**Me:** Then even the number of steps is huge. Each step subtracts at most 9, so for 10^18 I need more than 10^17 steps. That means I can't even walk along the best way step by step. I have to count the steps in large portions. Let me write down the way from 352, always with the largest digit.

```text
352 347 340 336 330 327 320 317 310 307 300                first digit 3
297 288 280 272 265 259 250 245 240 236 230 227 220 218
210 208 200                                                first digit 2
198 189 180 172 165 159 150 145 140 136 130 127 120 118
110 109 100                                                first digit 1
99 90 81 73 66 60 54 49 40 36 30 27 20 18 10 9 0           first digit 0
```

**Me:** Look at the lines for the first digits 2 and 1. From 259 on, the last two digits are for a long time the same as from 159 on: 59, 50, 45, 40, 36 and so on. So parts of the way repeat almost exactly. That's what I want to use.

**Interviewer:** Good observation. Go on.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^18 | No table over all numbers, and no loop over all steps. n fits in a `long`, and has at most 19 digits. |
| Only a digit of the current number may be subtracted | One step is at most 9. So the number of steps is at least n / 9, about 1.1 · 10^17 for the largest n. |
| Time limit 1 s | The work must depend on the number of digits, not on the value. |

The answer for the largest n is 113,502,443,819,651,915. It fits in a `long`, but not in an `int`.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Subtracting 0 is allowed but useless | I can ignore zeros. |
| The digits are taken from the current number, after each step | The largest digit changes on the way. A formula with only the first number is not possible. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Only the number of steps is wanted | The way itself would be far too long to print. |
| The input is one number without leading zeros | I read it as text, digit by digit. |

### Edge cases I will keep in mind

- One digit: `5` and `1`, one step.
- The smallest number with two digits: `10`, two steps.
- Only nines: `99`, 16 steps.
- A one with zeros: `100`, 17 steps.
- Zeros in the middle: `1005`, 154 steps.
- The largest input: `1000000000000000000`.

## 4. Think out loud: from first idea to best solution

> "For small n, I can compute the answer for every number from 1 to n. Then I prove that the largest digit is always a best choice, so there's only one way to follow. For 10^18 this way is too long. But it consists of parts that repeat. A part is fixed by two small numbers. So I store the length of each kind of part, first for short parts, then for parts that are ten times longer, and so on. After 18 rounds I can jump over 10^18."

The version with n up to 10^6 is the problem [[cses-removing-digits|Removing Digits]]. There the first two approaches are enough. This page repeats them only briefly, and then goes on from there. If "state" and "table" are new words, begin with [[cses-dice-combinations|Dice Combinations]].

### Approach 1: Try every digit, for every number (too slow)

#### What I say out loud

> "steps[v] is the smallest number of steps from v to 0. steps[0] is 0. For a larger v, the first step subtracts one of its digits d, and v − d is a smaller number. So steps[v] is 1 plus the smallest steps[v − d]. I fill the table from 1 to n."

#### Intuition

The question for v leads to the same question for at most as many smaller numbers as v has digits. If the table is filled from small to large, these answers are ready.

```text
v          18   19   20   21   22   23   24   25   26   27
steps[v]    3    3    4    4    5    5    5    5    5    ?

27 has the digits 2 and 7:   27 - 2 = 25   needs 5
                             27 - 7 = 20   needs 4   <- better
steps[27] = 1 + 4 = 5
```

Notice that the numbers in the table never fall when v grows. This will be the key to the next approach.

#### Algorithm

1. Set `steps[0] = 0`.
2. For v from 1 to n: take each digit of v that is not 0, and find the smallest `steps[v - digit]`. Add 1 and store it.
3. Print `steps[n]`.

#### Why it is correct

Each way from v starts with one of the digits of v. All of them are tried. After the first step, the rest of the way should be as short as possible, and that length is in the table. `steps[0]` is 0, because nothing remains to be done.

#### Dry run

n = 27. The last rows of the table:

| v | Digits | Candidates | `steps[v]` |
|---|---|---|---|
| 0 | | | 0 |
| 1 to 9 | v | `steps[0]` + 1 | 1 |
| 10 | 1 | `steps[9]` + 1 = 2 | 2 |
| 18 | 1, 8 | `steps[17]` + 1 = 4, `steps[10]` + 1 = 3 | 3 |
| 20 | 2 | `steps[18]` + 1 = 4 | 4 |
| 27 | 2, 7 | `steps[25]` + 1 = 6, `steps[20]` + 1 = 5 | 5 |

It prints `5`.

#### Java code

```java title="Approach 1: try every digit, for every number (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println(tryAllDigits(Integer.parseInt(in.readLine().trim())));
    }

    static int tryAllDigits(int n) {
        int[] steps = new int[n + 1];                       // steps[v] = fewest steps from v to 0
        for (int v = 1; v <= n; v++) {
            int best = Integer.MAX_VALUE;
            for (int rest = v; rest > 0; rest /= 10) {
                int digit = rest % 10;
                if (digit > 0) best = Math.min(best, steps[v - digit]);
            }
            steps[v] = best + 1;
        }
        return steps[n];
    }
}
```

#### Time complexity

**O(n · D)**, where D is the number of digits of n. For n = 10^6 that is about 7 · 10^6 steps. For n = 10^18 it is hopeless.

#### Space complexity

**O(n)**: one `int` for each number up to n. With 10^18 entries this is impossible, long before the time matters.

#### The bridge to the next approach

> "The table never falls. A smaller number never needs more steps than a larger one. If that's always true, then the largest digit is always the best choice, because it leads to the smallest number. Then I need no table. I only follow one way."

### Approach 2: Always subtract the largest digit (too slow)

#### What I say out loud

> "I always take the largest digit. This is a greedy rule, so it needs a proof. If it's right, a loop is enough: find the largest digit, subtract it, count one step."

#### Intuition

The goal is to get down quickly, so a large step looks good. But careful: a greedy choice can lead into a bad position. For example, 20 has only the digit 2, while 19 has a 9. Could it be better to be at 20 + something, with nice digits, than at a smaller number with bad digits? The proof shows that a smaller number is never worse. Its bad digits cost at most as much as it is ahead.

#### Algorithm

1. While n is larger than 0: subtract its largest digit and count one step.
2. Print the count.

#### Why it is correct

**Claim:** if a < b, then steps(a) ≤ steps(b).

I assume that this is known for all numbers smaller than b, and show it for b. Let d be the digit that is subtracted first on a best way from b. So steps(b) = 1 + steps(b − d).

- **If a ≤ b − d:** then steps(a) ≤ steps(b − d), and this is less than steps(b). Done.
- **If a lies between b − d and b:** I look for a digit e of a, larger than 0, that brings a down to b − d or lower. Then steps(a) ≤ 1 + steps(a − e) ≤ 1 + steps(b − d) = steps(b), and the claim holds. Which digit?
  - **a and b differ only in the last digit, and d is one of the front digits of b.** Then a has the digit d too, and a − d is less than b − d.
  - **a and b differ only in the last digit, and d is the last digit of b.** Then b − d ends in 0. I subtract the last digit of a and get to the same number. This digit isn't 0, since a is larger than b − d.
  - **a has a smaller front than b.** Then a is one ten lower, since a and b are less than 9 apart. I subtract the last digit of a and get to a number that ends in 0. It is ten below the ten of b, and b − d is at most nine below that ten. So I am lower than b − d. For the same reason the last digit of a isn't 0.

From the claim the greedy rule follows: subtracting the largest digit leads to the smallest possible next number, and this number needs the fewest steps.

#### Dry run

n = 27.

| n | Largest digit | New n | `steps` |
|---|---|---|---|
| 27 | 7 | 20 | 1 |
| 20 | 2 | 18 | 2 |
| 18 | 8 | 10 | 3 |
| 10 | 1 | 9 | 4 |
| 9 | 9 | 0 | 5 |

It prints `5`. For 352 the program follows the four lines that I wrote in section 3, and prints `61`.

#### Java code

```java title="Approach 2: always subtract the largest digit (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        long steps = 0;
        while (n > 0) {
            n -= largest(n);
            steps++;
        }
        System.out.println(steps);
    }

    /** The largest digit of v. */
    static int largest(long v) {
        int max = 0;
        for (; v > 0; v /= 10) max = Math.max(max, (int) (v % 10));
        return max;
    }
}
```

#### Time complexity

**O(s · D)**, where s is the answer and D the number of digits. s is at least n / 9. For n = 10^6 there are 128,207 steps. For n = 10^18 there are 1.1 · 10^17. At a rough 10^8 steps per second that is more than 30 years.

#### Space complexity

**O(1).**

#### The bridge to the next approach

> "The way is right, but it's too long to walk. So I need to jump. Look at the last two digits, while the front stays the same. In each step I subtract the largest digit of the whole number. That's the larger one of two things: the largest digit in the front, and the largest digit in the last two places. So for a whole stretch, the front is one single small number to me. The numbers 352, 1352 and 90352 are different, but 1352 and 352 behave the same as long as the front has the maximum 3."

### Approach 3: Jump over blocks of 100 numbers (too slow for the largest n)

#### What I say out loud

> "I cut the number into a front and the last two digits, called low. The steps until low goes below 0 depend on two things only: the largest digit m of the front, and the value of low at the start. When low goes below 0, I borrow from the front: the front gets smaller by 1, and low gets 100 added. Because I'm at most 9 below 0, low restarts between 91 and 99. So there are only 10 times 9 different full blocks. I walk through each of them once and store the result. Then each block costs me one look into the table."

#### Intuition

This is the heart of the problem, so let me go through it very slowly, with n = 352.

**Cut the number.** The front is 3, and low is 52. The largest digit of the front is m = 3.

**Walk until low goes below 0.** In each step I subtract the larger one of m and the largest digit of low:

```text
front 3   low  52  47  40  36  30  27  20  17  10   7   0  -3
subtract         5   7   4   6   3   7   3   7   3   7   3
                                               11 steps, 3 below 0
```

Notice the end. At low = 0 the number is 300. It isn't 0, so I go on, and the front's digit 3 is subtracted. Low becomes −3. The number is now 300 − 3 = 297.

**Borrow.** 297 has the front 2 and the low part 97. This is the general rule: if low ends at −s, then the front gets smaller by 1, and low restarts at 100 − s. Here s = 3, so 97. I call s the **shortfall**.

**The next block.** Front 2, so m = 2, start at 100 − 3:

```text
front 2   low  97  88  80  72  65  59  50 ...  10   8   0  -2
                                               17 steps, 2 below 0
```

**What did I need to know?** Two small numbers: m = 2 and s = 3. The result is again two numbers: 17 steps, and the new shortfall 2. This is the state and the result of one block:

```mermaid title="One block: two small numbers go in, two numbers come out"
flowchart LR
    A["m: largest digit of the front"] --> C["walk from 100 - s until below 0"]
    B["s: shortfall of the block before"] --> C
    C --> D["number of steps"]
    C --> E["new shortfall"]
    E -->|"front minus 1: next block"| B
```

Notice the loop: the new shortfall is the input of the next block. The number of steps goes into the total. The other digits of the front, their order, and the steps before play no role.

**How many different blocks are there?** m is a digit, so there are 10 values. s is at least 1, because low is below 0, and at most 9, because the last step subtracts at most 9 from a value that was at least 0. That makes 10 · 9 = 90.

**The last block.** When the front is 0, m is 0. Then no digit of the front helps, and low never gets below 0: a number's largest digit is never larger than the number. The walk ends exactly at 0, and the whole number is 0.

#### Algorithm

1. For each m from 0 to 9 and each s from 1 to 9: walk from 100 − s, and store the steps and the new shortfall.
2. Cut n into front and low. Walk through the first block from low. It usually isn't a full block, so it is not in the table.
3. While the front is larger than 0: make it smaller by 1, find its largest digit m, look up the entry for m and the current shortfall, add its steps, and take over its shortfall.
4. Print the total.

#### Why it is correct

- **The steps are the same as in Approach 2:** inside a block the front doesn't change. The largest digit of the whole number is the larger one of m and the largest digit of low. If low has a leading zero, as in 07, this zero is never the largest digit unless everything is 0.
- **Nothing else matters inside a block:** each step depends on m and low only. So two walks with the same m and the same start are equal in every step.
- **The borrow is right:** front · 100 − s = (front − 1) · 100 + (100 − s).
- **The end:** the walk stops when low is below 0, or when m and low are both 0. The second case is the number 0.

#### Dry run

n = 352.

| Block | m | Starts at | Steps | Ends at | Total | Comment |
|---|---|---|---|---|---|---|
| front 3 | 3 | 52 | 11 | −3 | 11 | not full, walked step by step |
| front 2 | 2 | 97 | 17 | −2 | 28 | table entry m = 2, s = 3 |
| front 1 | 1 | 98 | 17 | −1 | 45 | table entry m = 1, s = 2 |
| front 0 | 0 | 99 | 16 | 0 | 61 | table entry m = 0, s = 1; the number is 0 |

It prints `61`.

#### Java code

```java title="Approach 3: jump over blocks of 100 numbers (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int BLOCK = 100;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());

        int[][][] full = new int[10][10][];                 // full[m][s] = walk from 100 - s
        for (int m = 0; m <= 9; m++) {
            for (int s = 1; s <= 9; s++) full[m][s] = walk(m, BLOCK - s);
        }
        long front = n / BLOCK;
        int[] trip = walk(largest(front), (int) (n % BLOCK));       // the first block is not full
        long steps = trip[0];
        while (front > 0) {
            front--;                                        // the walk went below zero: borrow
            trip = full[largest(front)][trip[1]];
            steps += trip[0];
        }
        System.out.println(steps);
    }

    /** Greedy steps from low until it is below 0, next to front digits with maximum m: {steps, shortfall}. */
    static int[] walk(int m, int low) {
        int steps = 0;
        while (low >= 0 && Math.max(m, low) > 0) {          // stops too when the whole number is 0
            low -= Math.max(m, largest(low));
            steps++;
        }
        return new int[] {steps, -low};
    }

    static int largest(long v) {
        int max = 0;
        for (; v > 0; v /= 10) max = Math.max(max, (int) (v % 10));
        return max;
    }
}
```

#### Time complexity

**O(n / 100 · D)** plus a small fixed amount for the table. For n = 10^18 there are 10^16 blocks, about three years at a rough 10^8 per second. Larger blocks help, but not enough. Blocks of 10^6 numbers need about 10^7 steps for the table, and then 10^12 jumps.

#### Space complexity

**O(1)**: 90 entries with two numbers each.

#### The bridge to the next approach

> "One block size isn't enough. With small blocks there are too many jumps, with large ones the table is too expensive. But where do I get the entries of a large block? A block of 1000 numbers consists of ten blocks of 100. Their front digits are the old front and one more digit, which runs from 9 down to 0. So I don't have to walk through a large block. I put it together from ten smaller ones, which I already have in a table. And then the next size from this one."

### Approach 4: Tables for all block sizes (digit DP, recommended)

#### What I say out loud

> "I have one table for each block size: 10, 100, 1000 and so on. An entry says, for a block of k digits with front maximum m and shortfall s: how many steps until it goes below 0, and how far below. For k = 1 I walk, that's at most two steps. For k larger than 1, the first digit of the block goes from 9 down to 0, and for each value there's one block of k − 1 digits. So an entry needs ten additions. Then I go through the digits of n from right to left and use the tables to count each digit down to 0."

#### Intuition

Let me again go slowly. I build one entry by hand: **k = 2, m = 3, s = 3**. This is a block of two digits, the front has the largest digit 3, and the block starts at 100 − 3 = 97. With the front 3 it's the way from 397 to 297.

The block has two digits, d and the last one. The digit d goes 9, 8, 7, …, 0. While d stays the same, only the last digit changes. That's a block of size k = 1, and for this small block, the front is "3 and d". So its front maximum is the larger one of 3 and d.

```text
 d   front max   starts   numbers              steps   shortfall
 9       9       10 - 3   397 -> 388             1         2
 8       8       10 - 2   388 -> 380 -> 372      2         8
 7       7       10 - 8   372 -> 365             1         5
 6       6       10 - 5   365 -> 359             1         1
 5       5       10 - 1   359 -> 350 -> 345      2         5
 4       4       10 - 5   345 -> 340 -> 336      2         4
 3       3       10 - 4   336 -> 330 -> 327      2         3
 2       3       10 - 3   327 -> 320 -> 317      2         3
 1       3       10 - 3   317 -> 310 -> 307      2         3
 0       3       10 - 3   307 -> 300 -> 297      2         3
                                                 --
                                                 17        3
```

Notice how the shortfall of one line gives the start of the next line. And notice the front maximum: for d = 9 down to 4 it is d itself, and from 3 on it stays 3, because the 3 in front is larger. The entry is **17 steps, shortfall 3**.

I wrote the real numbers only to explain it. The program needs nothing but the ten entries of the smaller table.

**The same rule for every size:**

```mermaid title="A block of k digits is ten blocks of k - 1 digits, one after the other"
flowchart LR
    A["m, s"] --> B["d = 9: block of k-1, front max(m, 9), shortfall s"]
    B -->|new shortfall| C["d = 8: front max(m, 8)"]
    C -->|new shortfall| D["d = 7, 6, ..., 1"]
    D -->|new shortfall| E["d = 0: front max(m, 0) = m"]
    E --> F["sum of the ten step counts, last shortfall"]
```

**Counting the states.** n has at most 19 digits. The largest table is needed for the 18 digits behind the first one, so k goes from 1 to 18. For each k there are 10 values of m and 9 values of s: 18 · 10 · 9 = **1,620 entries**. The 90 entries for k = 1 are walked directly. The other 1,530 need ten additions each. That's 15,300 table reads instead of 10^17 steps.

This is a **digit DP**, like the one in [[cses-counting-numbers|Counting Numbers]]: the state describes the digits written so far by a few small facts. But there the last digit was enough. Here the state also needs the shortfall, because a block does not start at a round number.

#### Algorithm

1. For k = 1 and all m, s: walk from the digit 10 − s until it is below 0. Store steps and shortfall.
2. For k from 2 up, and all m, s: start with the shortfall s and 0 steps. For d from 9 to 0, use the entry (k − 1, max(m, d), current shortfall): add its steps, take over its shortfall. Store the result.
3. For each place i of n compute `front[i]`, the largest digit to the left of it.
4. Walk through the last digit of n with the front maximum `front[last]`. This gives the first shortfall.
5. Go through the other places from right to left. If the digit there is g, the k places to its right have gone below 0 for the first time. So the digit becomes g − 1, and then goes down to 0. For each d from g − 1 to 0, use the entry (k, max(`front[i]`, d), current shortfall).
6. Print the sum of all steps.

#### Why it is correct

**What an entry means:** `steps[k][m][s]` and `below[k][m][s]` describe the greedy way for the last k digits, starting at 10^k − s, behind a front with the largest digit m, until these k digits go below 0.

- **k = 1** is walked, so it's right.
- **From k − 1 to k:** while the first digit d of the block is fixed, the k − 1 digits after it see a front that consists of the old front and d. Its largest digit is max(m, d). When they go below 0 by s', the digit d becomes d − 1, and they restart at 10^(k−1) − s'. That is the start of the next entry. After d = 0 the whole block has gone below 0, by the last shortfall.
- **The first small block** starts at 10^(k−1) − s, since 10^k − s has the first digit 9, and the rest is 10^(k−1) − s.
- **m = 0:** the last small block, d = 0, has the front maximum 0. It ends at exactly 0, with the shortfall 0. This happens only when the whole number is 0, at the very end of the calculation.
- **The digits of n:** after step 4 the last digit has gone below 0. Then each place is counted down to 0 and goes below 0 itself. That makes the next place to the left borrow. The leftmost place has nothing in front of it, so it ends at 0.

Since the way is the one of Approach 2, and this one is the shortest, the sum is the answer.

**The 30-second version to say to the interviewer:**

> "Always subtract the largest digit; a smaller number never needs more steps. While the last k digits run down, the front matters only through its largest digit. When they go below zero, they restart at 10 to the k minus something from 1 to 9. So a block has 90 possible states, and it returns its steps and the new shortfall. A block of k digits is ten blocks of k − 1 digits in a row. That gives 1,620 entries with ten additions each."

#### Dry run

n = 352. The largest digits to the left of each place are `front = 0 3 5`.

First the last place: the digit 2 with the front maximum 5. 352 → 347 is one step, and the digit is 3 below 0. Total 1, shortfall 3.

Then the place of the 5. Its front maximum is 3, and behind it there is k = 1 digit. The 5 has become a 4 by the borrow.

| d | Entry (k, m, s) | Real numbers | Steps | New shortfall | Total |
|---|---|---|---|---|---|
| 4 | (1, 4, 3) | 347 → 340 → 336 | 2 | 4 | 3 |
| 3 | (1, 3, 4) | 336 → 330 → 327 | 2 | 3 | 5 |
| 2 | (1, 3, 3) | 327 → 320 → 317 | 2 | 3 | 7 |
| 1 | (1, 3, 3) | 317 → 310 → 307 | 2 | 3 | 9 |
| 0 | (1, 3, 3) | 307 → 300 → 297 | 2 | 3 | 11 |

Then the place of the 3. Nothing is in front of it, so its front maximum is 0, and behind it there are k = 2 digits. The 3 has become a 2.

| d | Entry (k, m, s) | Real numbers | Steps | New shortfall | Total |
|---|---|---|---|---|---|
| 2 | (2, 2, 3) | 297 → … → 198 | 17 | 2 | 28 |
| 1 | (2, 1, 2) | 198 → … → 99 | 17 | 1 | 45 |
| 0 | (2, 0, 1) | 99 → … → 0 | 16 | 0 | 61 |

It prints `61`. The totals 11, 28, 45 and 61 are the same as in Approach 3. The difference is that the large entries were never walked.

#### Java code

```java title="Approach 4: tables for all block sizes (digit DP, recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    // A block of k digits that starts at 10^k - s, behind digits with maximum m:
    static long[][][] steps;                                // steps[k][m][s] = steps until below 0
    static int[][][] below;                                 // below[k][m][s] = how far below 0
    // The walk that is being followed right now:
    static long taken;                                      // steps so far
    static int shortfall;                                   // how far the last block went below 0

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String n = in.readLine().trim();
        int places = n.length();
        fillTables(places);

        int[] front = new int[places];                      // front[i] = largest digit left of place i
        for (int i = 1; i < places; i++) front[i] = Math.max(front[i - 1], n.charAt(i - 1) - '0');

        taken = 0;
        lastPlace(front[places - 1], n.charAt(places - 1) - '0');
        for (int i = places - 2; i >= 0; i--) {             // from right to left
            countDown(places - 1 - i, front[i], n.charAt(i) - '0' - 1);
        }
        System.out.println(taken);
    }

    static void fillTables(int places) {
        steps = new long[places][10][10];
        below = new int[places][10][10];
        for (int k = 1; k < places; k++) {
            for (int m = 0; m <= 9; m++) {
                for (int s = 1; s <= 9; s++) {
                    taken = 0;
                    shortfall = s;
                    if (k == 1) lastPlace(m, 10 - s);
                    else countDown(k - 1, m, 9);            // ten blocks of k - 1 digits
                    steps[k][m][s] = taken;
                    below[k][m][s] = shortfall;
                }
            }
        }
    }

    /** Walks through blocks of k digits while the digit before them goes d, d - 1, ..., 0. */
    static void countDown(int k, int m, int d) {
        for (; d >= 0; d--) {
            int max = Math.max(m, d);                       // the largest digit before this block
            int s = shortfall;
            taken += steps[k][max][s];
            shortfall = below[k][max][s];
        }
    }

    /** One single digit behind digits with maximum m, step by step. */
    static void lastPlace(int m, int digit) {
        while (digit >= 0 && Math.max(m, digit) > 0) {      // m = 0 and digit = 0: the number is 0
            digit -= Math.max(m, digit);
            taken++;
        }
        shortfall = -digit;
    }
}
```

#### Time complexity

**O(D · 10 · 9 · 10)**, where D is the number of digits of n, at most 19. For the largest n these are 15,300 table reads to build the tables. For the way itself there are at most 9 reads per place, so at most 153 for a number with 18 nines. In general O(D · B³) for numbers written in base B. As a function of n it is O(log n).

#### Space complexity

**O(D · 100)**: two tables with 19 · 10 · 10 places each. There is no recursion.

## 5. Comparison table

n = the given number, D = the number of its digits (at most 19), s = the answer, between n / 9 and n. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every digit, for every number | O(n · D) | O(n · D) | O(n) |
| 2. Always subtract the largest digit | O(s · D) | O(s · D) | O(1) |
| 3. Jump over blocks of 100 numbers | O(n / 100 · D) | O(n / 100 · D) | O(1) |
| 4. Tables for all block sizes | O(D · 900) | O(D · 900) | O(D · 100) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every digit | Needs no proof | Memory for every number up to n | n up to about 10^7, or to check the greedy rule |
| 2. Largest digit | Three lines, no memory | Needs a proof; one step at a time | n up to about 10^8 |
| 3. Blocks of 100 | Shows the state with a small table | Still depends on n | As a step on the way, or for n up to about 10^10 |
| 4. All block sizes | 15,300 reads for any n | The meaning of an entry must be exact | The answer for n up to 10^18 and beyond |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. But don't start with it. Say the greedy rule with the reason, then show one block of 100 on an example, and only then the tables. Without the example nobody can follow the state.

**Is it optimal?** The number of table reads is fixed by the number of digits. For 19 digits it is far below anything that can be measured. Fewer would not help.

**When another one is better in practice:** for n up to 10^6, as in the first version of the problem, Approach 1 or 2. They are much shorter and nothing can go wrong.

**Where to stop:** after Approach 4. One could leave out entries that are never used, but that only makes the code harder to read.

## 7. Interview script: code it and test it

### What I say while coding

> "First I write the meaning of an entry as a comment: a block of k digits, starting at 10^k − s, behind digits with maximum m."

> "`taken` and `shortfall` describe the walk that I'm following. `countDown` changes both. I use it for building the tables and for the number itself, because both do the same: a digit runs down to 0, and there's one block for each of its values."

> "For the table a digit starts at 9. For a place of n it starts at the digit minus 1. The minus 1 is the borrow from the places to the right."

> "`lastPlace` walks step by step. At most two steps: first the digit itself, if it's larger than m, then m."

> "Its loop has a second condition, `max(m, digit) > 0`. Without it, the walk would never end when the whole number is 0."

> "The steps are `long`. The shortfall is a digit from 0 to 9."

### Testing out loud

**A normal case, `352`:** 1 for the last place, 10 for the middle, 50 for the first: `61`, as in the tables above. Correct.

**Example 1, `27`:** last place 7 with front maximum 2: 27 → 20 → 18, two steps, shortfall 2. Then the 2 becomes 1. d = 1: entry (1, 1, 2), 18 → 10 → 9, two steps, shortfall 1. d = 0: entry (1, 0, 1), 9 → 0, one step. Total `5`. Correct.

**One digit, `5` and `1`:** there is only the last place, with front maximum 0. One step to 0. The tables are empty, and the loop over other places doesn't run. It prints `1` for both. Correct.

**`10`:** last place 0 with front maximum 1: 10 → 9, one step, shortfall 1. Then the 1 becomes 0: entry (1, 0, 1), 9 → 0, one step. It prints `2`. Correct.

**`99`:** last place 9 with front maximum 9: 99 → 90 → 81, two steps, shortfall 9. Then d = 8 to 0 give 1, 1, 2, 1, 2, 2, 2, 2 and 1 steps, together 14. It prints `16`. Correct.

**`100`:** last place: 100 → 99, one step, shortfall 1. The middle digit is 0, so `countDown` starts at −1 and does nothing. That's right: the borrow goes through it, and the two last digits together stand at 99. The first digit: entry (2, 0, 1), 16 steps. It prints `17`. Correct.

**Zeros in the middle, `1005`:** 1005 → 1000 → 999, two steps, shortfall 1. Both zeros do nothing. Then the entry (3, 0, 1) with 152 steps. It prints `154`. Correct.

**The largest input, `1000000000000000000`:** one step to 999,999,999,999,999,999. All zeros do nothing. Then one entry, (18, 0, 1), with 113,502,443,819,651,914 steps. It prints `113502443819651915`, the expected output of the last official test. Correct.

**Official tests:** Approach 4 passes all 9 CSES tests stored with this site. Approaches 1, 2 and 3 pass the five tests with n up to 123,456,789. The other four have n above 10^16 and are too large for them.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Digits of the current number, size of n |
| Greedy rule | 6 min | Smaller numbers never need more steps |
| Why it's too slow | 2 min | At least n / 9 steps |
| One block by hand | 9 min | 352: front maximum, borrow, shortfall |
| From size k − 1 to k | 7 min | Ten blocks in a row, number of states |
| Code | 10 min | One helper for tables and number |
| Test | 5 min | 27, 100, 352 |
| Questions | 3 min | |

**Where the time should go:** into the block by hand. Two things must be seen there: the front counts only through its largest digit, and the restart is at most 9 below the top.

**If you get stuck:**

1. Write the greedy loop and say honestly that it works for n up to about 10^8. It is also the best tool for testing.
2. Print the way for a number with three digits, and start a new line whenever the first digit changes, as in section 3.
3. If your tables are wrong, compare them with a walk for k = 2. There are only 90 entries.

## 9. Interviewer challenges

### About the greedy rule

#### Is it not better sometimes to subtract a smaller digit, to get better digits next?

**What they are testing:** whether your greedy rule has a proof.

**How to reason:** compare two numbers a < b. Can b be in a better position?

**What I say:** "No. I can show that a smaller number never needs more steps. Take the best first step from b, down to b − d. Either a is already at or below that number, or a has a digit that brings it there or lower, in one step. So a can always keep up. The largest digit gives the smallest next number, so nothing beats it."

**Nuance:** this depends on the digits. If one could subtract, for example, only the first digit or only the last one, the argument would have to be made again.

### About the state

#### Why is the largest digit of the front enough? The front may have many digits.

**What they are testing:** whether you can say what a state must contain.

**How to reason:** what do I read from the front during a block, and when does the front change?

**What I say:** "In each step I need the largest digit of the whole number. That's the maximum of the front's largest digit and the block's largest digit. The front doesn't change until the block goes below zero. So the other digits of the front are never looked at in this time. After that, the front is smaller by 1, and its maximum is computed again. In the tables this happens by itself, because each level adds one digit d to the maximum."

**Nuance:** if the rule was "subtract the second largest digit", I'd need the two largest digits of the front in the state.

#### Can the shortfall be larger than 9, or 0?

**What they are testing:** the limits of the table.

**How to reason:** look at the last step before the block goes below 0.

**What I say:** "Before the last step, the block's value is at least 0, and I subtract at most 9. So it's at most 9 below. And the block isn't finished before it's below 0, so it's at least 1. The value 0 comes up only when the front is 0 and the whole number has reached 0. After that nothing is read from the table any more."

**Nuance:** that's also why the smallest block has ten numbers and not one. With blocks of size 1, a step of 9 would jump over several blocks at once.

### About the effort

#### How many states are there really, and does each one take constant time?

**What they are testing:** whether you can count your own table.

**How to reason:** multiply the ranges of the three indices, then look at the loop inside.

**What I say:** "18 sizes, 10 maxima, 9 shortfalls: 1,620. The ones of size 1 take at most two steps. All others take ten reads. So 15,300 reads for the tables, and at most 153 for n itself."

**Nuance:** not all entries are needed. For n = 10^18 a version that computes only what it is asked for would need fewer, but it needs recursion and a check for each entry. With numbers this small, the plain loops are the better choice.

## 10. Follow-up questions the interviewer might ask

**"Which number do you have after t steps?"**
Go along the same way, but before each table entry check if its steps still fit into t. If not, go one level down and look at the ten smaller blocks inside. O(D · 10) reads with the finished tables, O(D · 100) space.

**"There are 10^5 numbers n."**
Build the tables once for 18 digits. Each number then needs at most 9 reads per place, about 160. That's 1.6 · 10^7 reads for all. O(D · 100) space.

**"n has up to 1000 digits."**
The same method works, since it never uses n as a number, only its digits. The step counts get about 1000 digits long, so they must be `BigInteger`. There are 90,000 entries with ten additions of long numbers each. Keeping all of them needs a lot of memory, but each size needs only the size before it, and the walk through n goes from small to large sizes too. So two levels are enough.

**"How often is each digit subtracted?"**
Store ten counters per entry instead of one. The state stays the same. O(D · 900 · 10) time.

**"The numbers are written in base B."**
Then there are B values for m and B − 1 for the shortfall, and B blocks in a row. O(D · B³) time, O(D · B²) space, with D digits in base B. The proof of the greedy rule works in the same way.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Estimating the answer as n / 9.** That is only a lower bound. For 10^18 it gives 1.11 · 10^17 instead of 1.135 · 10^17, and for 352 it gives 40 instead of 61.
- **Forgetting the front.** If a block uses only its own digits, `352` gives `10` instead of `61` (verified). `27` still gives 5, so the official example does not show it.
- **Letting every block start at 99…9.** The start depends on the shortfall. With a fixed shortfall of 1, `352` gives `70` and `123` gives `25` instead of `22` (verified). Again `27` gives 5.
- **Storing the start value of a block in the state.** It seems to have 10^k possible values. The observation that only nine of them occur is what makes the table small.

### Implementation mistakes

> [!MISTAKE] `int` for the number of steps
> The entries for large blocks are far above 2.1 · 10^9. With an `int` total, 12345678987654321 gives 428124853 instead of 1410755450940085 (verified). All tests with small n still pass.

- **Counting a place from its digit g instead of g − 1.** The places to the right have borrowed 1 from it before its first full block starts.
- **Treating a digit 0 in the middle as a special case.** It needs none: the loop from −1 down to 0 does not run, and the shortfall is kept.
- **Computing `front` once and forgetting d.** The front maximum of a smaller block is max(m, d), and it changes with d.
- **Going through n from left to right.** The first shortfall comes from the last digit. So the order is right to left.
- **An endless loop at 0.** If m and the digit are both 0, nothing is subtracted any more. The loop needs a stop for this case.

## 12. Pattern recognition

**The pattern:** a process that is fixed in every step, but far too long to simulate. Cut it into blocks with few possible starts, store the result of each kind of block, and build larger blocks from smaller ones. If the blocks are the last k digits of a number, this is a form of **digit DP**.

**Signals in the problem statement:**

- A limit of 10^18, together with a process that takes about as many steps.
- Each step depends on the digits of the current number.
- The simple version with n up to 10^6 exists, so the rule itself is known.
- The effect of a step on the high digits is small and rare.

**Related problems in this list:**

- [[cses-removing-digits|Removing Digits]]: the same question with n up to 10^6.
- [[cses-counting-numbers|Counting Numbers]]: digit DP with a simpler state.
- [[cses-planets-queries-i|Planets Queries I]]: also jumps over many steps, with tables for 1, 2, 4, 8, … steps.
- [[cses-dice-combinations|Dice Combinations]]: the basics of states and tables.

**Takeaway:** if a process is too long to follow, ask what a long part of it needs to know at its start, and what it hands over at its end.

## 13. 60-second revision card

**Key insight:** while the last k digits run down, the front matters only through its largest digit m. They restart at 10^k − s with s from 1 to 9.

**Invariant:** an entry (k, m, s) holds the exact number of greedy steps until k digits go below 0, and how far below they end.

**Complexity:** 1,620 entries with ten reads each for 19 digits, O(log n) in total.

**Code skeleton:**

```java title="Removing Digits II with tables for all block sizes"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static long[][][] steps = new long[19][10][10];         // [digits in the block][front maximum][s]
    static int[][][] below = new int[19][10][10];
    static long taken;
    static int shortfall;

    public static void main(String[] args) throws IOException {
        String n = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        for (int k = 1; k < n.length(); k++) {
            for (int m = 0; m <= 9; m++) {
                for (int s = 1; s <= 9; s++) {
                    taken = 0;
                    shortfall = s;
                    if (k == 1) lastPlace(m, 10 - s);
                    else countDown(k - 1, m, 9);
                    steps[k][m][s] = taken;
                    below[k][m][s] = shortfall;
                }
            }
        }
        taken = 0;
        int last = n.length() - 1;
        lastPlace(front(n, last), n.charAt(last) - '0');
        for (int i = last - 1; i >= 0; i--) countDown(last - i, front(n, i), n.charAt(i) - '0' - 1);
        System.out.println(taken);
    }

    static int front(String n, int i) {
        int max = 0;
        for (int j = 0; j < i; j++) max = Math.max(max, n.charAt(j) - '0');
        return max;
    }

    static void countDown(int k, int m, int d) {
        for (; d >= 0; d--) {
            int max = Math.max(m, d), s = shortfall;
            taken += steps[k][max][s];
            shortfall = below[k][max][s];
        }
    }

    static void lastPlace(int m, int digit) {
        for (; digit >= 0 && Math.max(m, digit) > 0; taken++) digit -= Math.max(m, digit);
        shortfall = -digit;
    }
}
```

**Main traps:**

- The front maximum of a smaller block is max(m, d).
- The shortfall is handed from block to block.
- A place with digit g counts down from g − 1.
- `long` for the steps.

**What to say in one breath:** "The largest digit is always the best choice, because smaller numbers never need more steps. The way is too long to walk, so I jump over blocks. A block of k digits needs two facts: the largest digit in front, and how far below the top it starts, 1 to 9. It returns its steps and how far it ends below zero. Ten blocks of k − 1 digits make one block of k digits. With these tables I count the digits of n down from right to left."
