---
problemId: cses-counting-numbers
title: Counting Numbers
source: cses
sourceUrl: https://cses.fi/problemset/task/2220
difficulty: medium
patterns: [dp, digit-dp, memoization, counting, combinatorics]
relatedLessons: [a11-memoization, a11-1d-dp, a1-recursion, a14-edge-cases, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You are given two integers a and b. Count the integers from a to b, both included, in which no two neighbouring digits are equal. So 121 counts, because its equal digits are not next to each other. 122 does not count.

**Example 1** (the CSES example)

- Input: `123 321`
- Output: `171`
- Why: there are 199 numbers in this range. 28 of them, such as 133, 200 or 311, have two equal digits side by side.

**Example 2** (an extra example)

- Input: `0 21`
- Output: `21`
- Why: of the 22 numbers from 0 to 21 only 11 is not allowed. The numbers 0 to 9 have one digit, so nothing can be wrong with them.

**What the problem statement guarantees**

- 0 ≤ a ≤ b ≤ 10^18.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea is not long, but the details are easy to get wrong. Test a lot of small ranges.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write a program that looks at each number. You will need it to check your better solution. How long would it take for the largest range?
3. How many allowed numbers have exactly one digit? Two digits? Three? Find these three counts without a list.
4. Count the allowed numbers from 0 to 321 by hand, in groups.
5. Write a fast solution. Compare it with your slow program for all ranges up to 200.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A range has two ends, and that is one too many. Can you get the answer from two counts that both start at 0?

> [!HINT] Hint 2: the kind of tool you need
> Write the number from left to right, one digit at a time. To choose the next digit you need only the digit before it, and whether you are still exactly on the limit. As soon as your number is below the limit, the remaining places are free.

> [!HINT] Hint 3: almost the whole plan
> Let f(x) be the count from 0 to x. The answer is f(b) − f(a − 1). For f(x), first take all shorter numbers. Then go through the digits of x. At each place, count the numbers that agree with x up to here and have a smaller digit in this place. Each later place is free and has nine choices. Stop when x itself has two equal neighbours.

**Check yourself before revealing the walkthrough**

- [ ] `123 321` gives 171
- [ ] `0 0` gives 1, and `1 100` gives 90
- [ ] `11 11` gives 0
- [ ] `0 1000000000000000000` gives 168856464709124011
- [ ] I can say what happens with numbers that have fewer digits than the limit

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count the numbers in a range without two equal neighbouring digits. Are both ends included?

**Interviewer:** Yes, both.

**Me:** Is 0 a number with one digit, and is it allowed?

**Interviewer:** Yes. It has one digit and no neighbours.

**Me:** What about leading zeros? If I write 7 as 007, there are two equal digits next to each other.

**Interviewer:** Numbers are written without leading zeros. So 7 is fine.

**Me:** Good, I'll have to be careful there, since padding with zeros is tempting. How large is b?

**Interviewer:** Up to 10^18.

**Me:** So I can't visit the numbers. Let me see if I can count in groups. With one digit there are 10, counting 0. With two digits: the first digit is 1 to 9, the second is any digit except the first. That's 9 · 9 = 81. With three digits, 9 · 9 · 9 = 729.

```text
place          1st        2nd           3rd
choices        1 to 9     not the 1st   not the 2nd
               9          9             9              = 729 numbers
```

**Me:** That's nice: always nine choices. In the first place the 0 is missing, and in every other place the digit before it is missing. The upper limit will disturb this pattern.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ a ≤ b ≤ 10^18 | Up to 10^18 + 1 numbers, so no loop over them. The values fit in a `long`. The largest limit has 19 digits, and all others have at most 18. |
| a can be 0 | Then a − 1 is −1. My count from 0 to x must return 0 for x = −1. |
| a and b can be equal | The answer is then 0 or 1. |
| Time limit 1 s | The work should depend on the number of digits, not on the value. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both ends are included | The answer is f(b) − f(a − 1), and not f(b) − f(a). |
| 0 is allowed | It needs its own place in the count, since its first digit is a 0. |
| No leading zeros | A shorter number has fewer digits. Zeros in front of it must never be compared with each other. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Both numbers are on one line, separated by a space | I read one line and split it. |
| The answer is printed exactly, without a modulus | The largest answer is about 1.7 · 10^17, which fits in a `long`. |

### Edge cases I will keep in mind

- The smallest range: `0 0`, answer 1.
- a = 0 with a larger b: `0 100`, answer 91.
- One single allowed number: `5 5`, and one that is not allowed: `11 11`.
- The number of digits changes inside the range: `98 101`.
- A limit with equal neighbours in the middle: `1000 1099`.
- The largest range: `0 1000000000000000000`.

## 4. Think out loud: from first idea to best solution

> "Checking each number is right and far too slow. The allowed numbers can also be built digit by digit, which never touches a forbidden number, but it still visits each allowed one. While building, I notice that most of the work repeats: after a digit 5 with ten places left, the count is always the same. Storing that makes it fast. And at the end I look at the stored values. They are powers of nine, so I don't even need the recursion."

If words like "state" and "memoization" are new to you, read [[cses-dice-combinations|Dice Combinations]] first. In short: a **state** is what I must know to answer the rest of the question, and each state should be worked out only once.

### Approach 1: Check every number (too slow)

#### What I say out loud

> "The baseline is a loop from a to b. For each number I take the last digit and the one before it, compare them, cut the last digit off, and go on. This is right by definition. For 10^18 numbers it can't work, but I'll use it to test the others."

#### Intuition

`x % 10` is the last digit of x. `x / 10` is x without its last digit. So `x / 10 % 10` is the second to last digit. Cutting off digits from the right shows me all neighbouring pairs.

```text
x = 1223    last 3, before it 2    different    cut
x = 122     last 2, before it 2    equal        not allowed
```

Notice that no text is needed, and that the loop stops when only one digit is left. A single digit has no neighbour.

#### Algorithm

1. For each x from a to b: while x has at least two digits, compare the last two. If they are equal, x is not allowed. Otherwise divide x by 10.
2. Count the allowed numbers and print the count.

#### Why it is correct

Each pair of neighbouring digits is at some moment the pair of the last two digits. So all pairs are checked, and every number of the range is looked at once.

#### Dry run

The range `98 101`.

| x | Pairs from the right | Allowed? | `found` |
|---|---|---|---|
| 98 | 8 and 9 | yes | 1 |
| 99 | 9 and 9 | no | 1 |
| 100 | 0 and 0 | no | 1 |
| 101 | 1 and 0, then 0 and 1 | yes | 2 |

It prints `2`.

#### Java code

```java title="Approach 1: check every number (only for small ranges)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        long a = Long.parseLong(st.nextToken()), b = Long.parseLong(st.nextToken());
        long found = 0;
        for (long x = a; x <= b; x++) {
            if (isGood(x)) found++;
        }
        System.out.println(found);
    }

    /** True if no two neighbouring digits of x are the same. */
    static boolean isGood(long x) {
        while (x >= 10) {
            if (x % 10 == x / 10 % 10) return false;        // last digit and the one before it
            x /= 10;
        }
        return true;
    }
}
```

#### Time complexity

**O((b − a + 1) · D)**, where D is the number of digits of b, at most 19. For the largest range that is more than 10^18 steps. At a rough 10^8 simple steps per second, this takes more than 300 years.

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the next approach

> "The loop looks at 11, 110, 111, 112 and so on, all with the same mistake in front. If I write numbers from left to right, I see this mistake at the second digit, and I can leave out everything behind it. So I want to build numbers instead of testing them. For a range with two ends that is clumsy. But the count from a to b is the count up to b minus the count up to a − 1. Then there's only an upper limit."

### Approach 2: Build the allowed numbers digit by digit (too slow)

#### What I say out loud

> "f(x) is the number of allowed numbers from 0 to x. The answer is f(b) − f(a − 1). To get f(x), I write numbers with as many places as x, from left to right. At each place I try all digits, with two rules. The digit differs from the one before it. And the number doesn't get larger than x. For the second rule I need one flag: am I still equal to x in all places so far? Numbers with fewer digits begin with zeros, and these zeros don't count as digits."

#### Intuition

What must I know when I choose the next digit? Three things:

- **pos**: the place I fill now.
- **last**: the digit in the place before, or `NONE` if no real digit was written yet.
- **tight**: true if all digits so far are equal to those of the limit. Then the next digit may be at most the limit's digit. If one digit was smaller, my number is below the limit for good, and every later place may use 0 to 9.

Here is the whole search for the limit 21. Each box says what is written so far.

```mermaid title="Building all allowed numbers from 0 to 21"
flowchart TD
    A["nothing, tight: 21 numbers"] -->|0| B["still nothing, free: 10"]
    A -->|1| C["1, free: 9"]
    A -->|2| D["2, tight: 2"]
    B --> E["0, 1, 2, ..., 9"]
    C --> F["10, 12, 13, ..., 19"]
    C --> G["11: equal neighbours, cut"]
    D --> H["20, 21"]
    D --> I["22 to 29: above the limit, cut"]
```

Notice the left branch. The first place is a 0, so the number is shorter than the limit. This 0 is not a digit of the number. That is why the box says "still nothing", and why the next place may be a 0 again. If the box said "last digit 0", the number 0 (written 00) would be lost.

#### Algorithm

1. `upTo(x)`: return 0 if x is negative. Otherwise start `build` at place 0 with `last = NONE` and `tight = true`.
2. `build`: if all places are filled, return 1.
3. The largest digit to try is the limit's digit if `tight`, else 9.
4. For each digit d from 0 to this maximum: skip it if it equals `last`. After a leading 0, `last` stays `NONE`. The number stays tight only if it was tight and d is the limit's digit.
5. Add up the results. Print `upTo(b) - upTo(a - 1)`.

#### Why it is correct

- **Each number from 0 to x is built once:** fill it with zeros in front until it has as many places as x. This text is unique, and the recursion makes exactly these texts.
- **Nothing above x is built:** compare a text with x at the first place where they differ. While tight, only smaller digits may differ.
- **The digit rule is checked for real digits only:** as long as nothing was written, `last` is `NONE`, which equals no digit.
- **The number 0** is the text of zeros only. All places are leading zeros, and at the end it counts as one number.
- **The difference:** f(b) counts 0 to b, and f(a − 1) counts 0 to a − 1. What remains is a to b. For a = 0, there is nothing to subtract, so f(−1) must be 0.

#### Dry run

`123 321`. First f(321). This is the loop of the first call; the calls below it are summed up.

| First digit | Situation after it | Numbers | Returns | Total |
|---|---|---|---|---|
| 0 | nothing written, free | 0 to 99 without 11, 22, …, 99 | 91 | 91 |
| 1 | last 1, free | 101 to 198, allowed ones | 81 | 172 |
| 2 | last 2, free | 201 to 298, allowed ones | 81 | 253 |
| 3 | last 3, tight | 301 to 321, allowed ones | 20 | 273 |

Inside the last row the second digit can be 0, 1 or 2. The digits 0 and 1 give 9 numbers each. The digit 2 is tight again, so the third digit is 0 or 1: the numbers 320 and 321. That makes 9 + 9 + 2 = 20.

In the same way f(122) = 91 + 11 = 102. The program prints 273 − 102 = `171`.

#### Java code

```java title="Approach 2: build the allowed numbers digit by digit (only for small b)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int NONE = 10;                             // no digit written yet

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        long a = Long.parseLong(st.nextToken()), b = Long.parseLong(st.nextToken());
        System.out.println(upTo(b) - upTo(a - 1));
    }

    /** How many good numbers there are from 0 to x. */
    static long upTo(long x) {
        if (x < 0) return 0;                                // happens for a = 0
        return build(Long.toString(x), 0, NONE, true);
    }

    /** Ways to fill the places from pos on. tight: so far the digits are equal to the limit's. */
    static long build(String limit, int pos, int last, boolean tight) {
        if (pos == limit.length()) return 1;                // one finished number
        int max = tight ? limit.charAt(pos) - '0' : 9;
        long ways = 0;
        for (int d = 0; d <= max; d++) {
            if (d == last) continue;                        // never true while last is NONE
            int next = last == NONE && d == 0 ? NONE : d;   // a leading zero is not a digit
            ways += build(limit, pos + 1, next, tight && d == max);
        }
        return ways;
    }
}
```

#### Time complexity

**O(f(b)) up to a small factor:** every allowed number has its own last call. I counted 309 calls for the limit 321 and 672,604 calls for 999,999, which has 597,871 allowed numbers. For 10^18 there would be more than 1.6 · 10^17 calls. This is about six times better than checking everything, and still decades.

#### Space complexity

**O(D)** for the call stack, one call for each place, at most 20.

#### The bridge to the next approach

> "Look at the dry run. After the first digit 1 I got 81, and after the first digit 2 also 81. Inside, the value 9 came up again and again. That's no accident. Once the number is below the limit, the limit plays no role any more. The rest depends on two things only: how many places are left, and which digit came last. With 18 places and 11 values for `last`, that's about 200 different questions. I store their answers."

### Approach 3: Store the count for each state (digit DP)

#### What I say out loud

> "I keep the recursion and add a table: `memo[left][last]` is the number of ways to fill the remaining `left` places when the digit before them is `last`, and no limit applies. I only store states that are not tight. A tight state belongs to one limit, and there's only one of them per place, so it's cheap to work out again."

#### Intuition

This is called **digit DP**: dynamic programming in which the state describes a partly written number. It is [[a11-memoization|memoization]] with a well-chosen state. Ask the usual question: what do I need to know about the digits I've already written?

```text
written so far        needed for the rest
5 0 3 7 _ _ _         last digit 7, three places left, below the limit
1 2 9 7 _ _ _         last digit 7, three places left, below the limit
                      -> the same number of ways, 729
```

Notice that the digits before the last one play no role. Millions of beginnings share one entry.

The tight states form a single path. For the limit 321 they are: nothing written, "3", "32", "321". All other states hang to the side of this path, and they are free.

```mermaid title="The tight path for the limit 321, and the free states beside it"
flowchart LR
    T0["nothing, tight"] -->|3| T1["3, tight"]
    T1 -->|2| T2["32, tight"]
    T2 -->|1| T3["321: one number"]
    T0 -->|0| F0["memo[2][NONE] = 91"]
    T0 -->|1 or 2| F1["memo[2][1] = memo[2][2] = 81"]
    T1 -->|0 or 1| F2["memo[1][0] = memo[1][1] = 9"]
    T2 -->|0| F3["320: one number"]
```

Notice the sum along the path: 91 + 2 · 81 + 2 · 9 + 1 + 1 = 273. Keep this picture in mind. The last approach is made of it.

#### Algorithm

1. Fill `memo` with −1.
2. `remember` is `build` with two more lines: if the state is free and stored, return the stored value. After working out a free state, store it.
3. Print `upTo(b) - upTo(a - 1)`. Both calls use the same table.

#### Why it is correct

- **The state is complete for free numbers:** the loop uses only `last` and the maximum 9, and the depth depends only on the places left. So two calls with the same `left` and `last` return the same value.
- **Why tight states must not be stored in this table:** for them the maximum comes from the limit. The state "one place left, last digit 2" has 9 ways if it is free, but only 2 ways after 32 with the limit 321.
- **Why the table can be shared by both limits:** I index it by the places **left**, not by the place counted from the front. A free state doesn't know the limit at all. With the place from the front as the index, limits of different lengths would mix up their entries.
- **Base case:** no places left means one finished number, so 1.

#### Dry run

`123 321`, starting with f(321). The table lists the states in the order in which they are finished.

| State | Digits that are tried | Value |
|---|---|---|
| 1 left, nothing written | 0 to 9 | 10 |
| 1 left, last 1, 2, …, 9 (nine states) | nine digits each | 9 each |
| 2 left, nothing written | 0 gives 10; 1 to 9 give 9 each | 91 |
| 1 left, last 0 | 1 to 9 | 9 |
| 2 left, last 1 | nine digits, 9 each, **eight of them read** | 81 |
| 2 left, last 2 | nine digits, 9 each, **all read** | 81 |
| 1 left, last 2, **tight** | 0 and 1 | 2, not stored |
| 2 left, last 3, **tight** | 0 and 1 read, 2 is the tight state above | 20, not stored |
| 3 left, nothing written, **tight** | 91 + 81 + 81 + 20 | 273 |

That took 138 calls instead of 309. Then f(122) needs only 7 further calls, because all its free states are stored:

| State | Digits that are tried | Value |
|---|---|---|
| 1 left, last 2, **tight** (after 12) | 0 and 1 | 2 |
| 2 left, last 1, **tight** | 0 gives 9, read; 2 gives 2 | 11 |
| 3 left, nothing written, **tight** | 0 gives 91, read; 1 gives 11 | 102 |

It prints 273 − 102 = `171`. The state "1 left, last 2, tight" has the value 2 in both tables, but for different reasons: the third digit of 321 is a 1, and the third digit of 122 is a 2, which is forbidden after the 2.

#### Java code

```java title="Approach 3: store the count for each state (digit DP)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int NONE = 10;                             // no digit written yet
    static final long UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        long a = Long.parseLong(st.nextToken()), b = Long.parseLong(st.nextToken());
        long[][] memo = new long[20][11];                   // [places left][last digit], free only
        for (long[] row : memo) Arrays.fill(row, UNKNOWN);
        System.out.println(upTo(b, memo) - upTo(a - 1, memo));
    }

    /** How many good numbers there are from 0 to x. */
    static long upTo(long x, long[][] memo) {
        if (x < 0) return 0;                                // happens for a = 0
        return remember(Long.toString(x), 0, NONE, true, memo);
    }

    static long remember(String limit, int pos, int last, boolean tight, long[][] memo) {
        int left = limit.length() - pos;
        if (left == 0) return 1;
        if (!tight && memo[left][last] != UNKNOWN) return memo[left][last];
        int max = tight ? limit.charAt(pos) - '0' : 9;
        long ways = 0;
        for (int d = 0; d <= max; d++) {
            if (d == last) continue;
            int next = last == NONE && d == 0 ? NONE : d;
            ways += remember(limit, pos + 1, next, tight && d == max, memo);
        }
        if (!tight) memo[left][last] = ways;                // tight states depend on the limit
        return ways;
    }
}
```

#### Time complexity

**O(D · 11 · 10)**, where D ≤ 19 is the number of digits: at most D · 11 free states with a loop over ten digits, and one tight state per place. For the limit 10^18 I counted 187 stored states and 1,705 calls. That is nothing for a computer, and it replaces 1.7 · 10^17 calls.

#### Space complexity

**O(D · 11)** for the table (20 · 11 numbers) and O(D) for the call stack, at most 20 deep.

#### The bridge to the next approach

> "Now I read the values in the table: 9, 81, 729. With `left` places and a last digit, there are always nine choices per place, so the entry is 9 to the power of `left`. The digit itself doesn't matter. Then I don't need the table. I walk along the tight path in the picture and add up what hangs beside it."

### Approach 4: Nine choices per place (recommended)

#### What I say out loud

> "f(x) has four parts. The number 0. All shorter numbers: 9 to the power k for each length k. Then the numbers with the same length that are smaller than x. I sort them by the first place in which they differ from x. In that place they have a smaller digit, but not the digit before it. After it, every place has nine choices. And finally x itself, if it's allowed. If x has two equal neighbours, I stop there, since every number that agrees with x up to this place is already spoiled."

#### Intuition

Each number of the same length that is smaller than x leaves the digits of x at exactly one place, and goes down there. This place sorts them into groups. For the limit 321:

```text
length 1 and 2, and 0            1 + 9 + 81            =  91
leave at the 1st place    1__ 2__        2 digits * 81  = 162
leave at the 2nd place    30_ 31_        2 digits *  9  =  18
leave at the 3rd place    320            1 digit  *  1  =   1
never leave               321            x itself       =   1
                                                         ----
                                                          273
```

Notice how the free places at the end give 81, 9 and 1. These are the entries of the table from Approach 3, without a table.

How many smaller digits are possible at one place? If the limit's digit is g, the digits 0 to g − 1 are smaller: g digits. One of them may be forbidden:

- In the first place it is the 0.
- In any other place it is the digit before it, called `last`. It is among the smaller ones only if `last < g`.

So the number of choices is g − 1 or g. In the code both cases are one line: I start with `last = 0`, so the first place forbids the 0 by the same rule.

#### Algorithm

1. Compute the powers of nine up to 9^18.
2. `upTo(x)`: for negative x return 0. Start with 1 for the number 0. Add 9^k for each length k that is smaller than the length of x.
3. For each place i of x with digit g: `smaller` is g − 1 if `last < g`, else g. Add `smaller` · 9^(places after i).
4. If g equals the digit before it, stop and return the total. Otherwise continue with `last = g`.
5. After the last place, add 1 for x itself. For x = 0 don't add it, because the 0 was counted at the start.

#### Why it is correct

- **Numbers with k digits:** nine choices for the first (not 0), nine for each further one (not the one before). That is 9^k.
- **Every smaller number of the same length is in one group:** compare it with x from the left. There is a first place with a different digit, and since the number is smaller, its digit there is smaller.
- **The count of one group:** the digits before this place are those of x. They must be allowed among themselves, and that is why I stop as soon as x has equal neighbours. The digit in this place has `smaller` choices. Each later place has nine, whatever the digit before it is. So I may multiply.
- **When I stop at place i:** the group for place i was still added, and that's right. Its numbers differ from x in place i, so they don't contain the equal pair.

**The 20-second version to say to the interviewer:**

> "I count up to b and subtract the count up to a − 1. Up to x: shorter numbers are powers of nine. Numbers of the same length leave x at some place, with a smaller digit that's not the one before. After that, nine choices per place. I stop when x itself has two equal neighbours. That's one pass over at most 19 digits."

#### Dry run

`123 321` again. First f(321). The shorter numbers and the 0 give 91.

| Place | Digit g | `last` before | `smaller` | times | Total |
|---|---|---|---|---|---|
| start | | | | | 91 |
| 1st | 3 | 0 | 2 (the digits 1, 2) | 81 | 253 |
| 2nd | 2 | 3 | 2 (the digits 0, 1) | 9 | 271 |
| 3rd | 1 | 2 | 1 (the digit 0) | 1 | 272 |
| end | | | x is allowed | | 273 |

Then f(122):

| Place | Digit g | `last` before | `smaller` | times | Total |
|---|---|---|---|---|---|
| start | | | | | 91 |
| 1st | 1 | 0 | 0 | 81 | 91 |
| 2nd | 2 | 1 | 1 (the digit 0, not the 1) | 9 | 100 |
| 3rd | 2 | 2 | 2 (the digits 0, 1) | 1 | 102 |
| stop | | | equal neighbours: 122 is not counted | | 102 |

It prints 273 − 102 = `171`.

#### Java code

```java title="Approach 4: nine choices per place (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final long[] NINES = new long[19];               // NINES[k] = 9^k

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        long a = Long.parseLong(st.nextToken()), b = Long.parseLong(st.nextToken());
        NINES[0] = 1;
        for (int k = 1; k < NINES.length; k++) NINES[k] = NINES[k - 1] * 9;
        System.out.println(upTo(b) - upTo(a - 1));
    }

    /** How many good numbers there are from 0 to x. */
    static long upTo(long x) {
        if (x < 0) return 0;                                // happens for a = 0
        String limit = Long.toString(x);
        int places = limit.length();
        long total = 1;                                     // the number 0
        for (int k = 1; k < places; k++) total += NINES[k]; // all shorter numbers

        int last = 0;                                       // the first digit must not be 0
        for (int i = 0; i < places; i++) {
            int digit = limit.charAt(i) - '0';
            int smaller = last < digit ? digit - 1 : digit; // digits below the limit's, without last
            total += smaller * NINES[places - 1 - i];       // after it, every place has 9 choices
            if (i > 0 && digit == last) return total;       // the limit's own prefix is not good
            last = digit;
        }
        return x == 0 ? total : total + 1;                  // x itself is good
    }
}
```

#### Time complexity

**O(D)**, one pass over the digits for each of the two limits. D is at most 19. Written with the value: O(log b). Some work per digit is needed in general, since each digit of the limits can change the answer.

#### Space complexity

**O(D)** for the text of the limit and the 19 powers. That is a fixed small size here.

## 5. Comparison table

D = the number of digits of b, at most 19. f(b) = the number of allowed numbers up to b. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every number | O((b − a + 1) · D) | O((b − a + 1) · D) | O(1) |
| 2. Build digit by digit | about f(b) calls | about f(b) calls | O(D) call stack |
| 3. Store the count for each state | O(D · 110) | O(D · 110) | O(D · 11) |
| 4. Nine choices per place | O(D) | O(D) | O(D) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every number | Impossible to get wrong | Only for small ranges | As a reference to test the others |
| 2. Build digit by digit | Shows the state: place, last digit, tight | Visits each allowed number | As a step on the way, or to list the numbers |
| 3. Store the count for each state | Works for almost any rule about digits | More lines; the flag and the leading zeros need care | If the rule is more complicated, or may change |
| 4. Nine choices per place | Shortest and fastest | Works only because each place has the same number of choices | The answer for exactly this rule |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4, if you see the nine choices. It has no recursion, no flag and no table. Mention digit DP in one sentence as the general method.

**If you don't see it:** give Approach 3. It is a full solution for these limits, and it is the pattern that interviewers usually have in mind. Then look at the table together. The powers of nine are easy to spot.

**When another one is better in practice:** Approach 3, as soon as the rule changes. "No three equal digits in a row", "the digit sum is divisible by 7", or "neighbours differ by at least 2" break the nine choices, but need only a small change of the state.

**Where to stop:** after Approach 4. With 19 digits there is nothing to gain. Spend the time on small tests against the slow program.

## 7. Interview script: code it and test it

### What I say while coding

> "`upTo(x)` counts from 0 to x, with x included. So I call it with b and with a − 1. For a = 0 that's −1, and I return 0 for it in the first line."

> "The powers of nine go up to 9^18, about 1.5 · 10^17. They must be `long`. I multiply them up in a loop. `Math.pow` works with `double`, which can't hold such large odd numbers exactly."

> "The total starts with 1. That's the number 0, the only one that starts with a zero."

> "At the first place, `last` is 0. So the rule 'not the digit before' also forbids a leading zero."

> "I add the group first and check for equal neighbours afterwards. The numbers of this group leave x here, so the pair in x doesn't concern them."

> "If the loop gets to the end, x has no equal neighbours, so x itself counts."

### Testing out loud

**Example 1 (normal case), `123 321`:** 273 − 102 = `171`, as in the tables above. Correct.

**The smallest range, `0 0`:** f(0): the total is 1. The only place has the digit 0, `last` is 0, so `smaller` is 0. The check for equal neighbours is not done at the first place. x is 0, so nothing is added: 1. f(−1) is 0. It prints `1`. Correct.

**a = 0 and a larger b, `0 100`:** f(100): 1 + 9 + 81 = 91. First place: no smaller digit except 0, so nothing. Second place: digit 0, nothing. Third place: digit 0, nothing, and it equals `last`: stop with 91. It prints `91`. From 1 on it would be 90, the first official test. Correct.

**One allowed number, `5 5`:** f(5) = 1 + 4 + 1 = 6, f(4) = 5. It prints `1`. Correct.

**One number that is not allowed, `11 11`:** f(11): 1 + 9 = 10. First place: nothing. Second place: digit 1, `last` 1, one smaller digit, the 0. That's the number 10, total 11. Equal neighbours: stop. f(10): 10, nothing at the first place, nothing at the second, and x itself: 11. It prints `0`. Correct.

**A new length inside the range, `98 101`:** f(101) = 92 and f(97) = 90. It prints `2`: the numbers 98 and 101. Correct.

**Equal neighbours in the middle, `1000 1099`:** f(1099) = 901 and f(999) = 820. It prints `81`: after "10" the third digit has nine choices (not 0), and the fourth has nine. Correct.

**The largest range, `0 1000000000000000000`:** the limit has 19 digits. The lengths 1 to 18 and the number 0 give 168,856,464,709,124,011. The limit itself starts 1, 0, 0 and adds nothing. It prints `168856464709124011`. Correct.

**Official tests:** all four approaches pass the 12 CSES tests stored with this site. These are small ones, the largest is `123456 654321`. For large numbers I compared Approaches 3 and 4 with a separate counting program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Both ends, the number 0, leading zeros |
| Slow program | 3 min | A loop with a check, for testing |
| By hand | 4 min | 9, 81, 729; the count up to 321 |
| Digits and state | 9 min | Place, last digit, tight; why states repeat |
| Formula | 6 min | Leave the limit at one place, nine choices after it |
| Code | 8 min | `upTo` and the difference |
| Test | 5 min | `0 0`, `11 11`, `98 101`, Example 1 |
| Challenges and follow-ups | 6 min | Other rules, large values |

**Where the time should go:** into the count up to 321 by hand, in groups. The code repeats exactly this calculation.

**If you get stuck:**

1. Forget the lower end. Solve "from 0 to x" first.
2. Forget the limit. Count all numbers with exactly k digits. Then bring the limit back, place by place.
3. If a result is off by a few, print f(x) next to the slow count for x = 0 to 130. The first difference shows the forgotten case.

## 9. Interviewer challenges

### About the method

#### Why do you count from 0 and subtract, instead of building only the numbers in the range?

**What they are testing:** whether you can make a problem smaller before you solve it.

**How to reason:** how many limits must be watched at the same time in each version?

**What I say:** "With both limits I'd need two flags, one for each end, and the lower limit may have fewer digits than the upper one. With the difference, I solve a simpler problem twice. There's only one limit, and f is a function I can test alone for every x."

**Nuance:** this works because the counts are exact numbers and can be subtracted. For "the largest allowed number in the range" there is nothing to subtract, and one would need both limits.

#### Why do you not store the tight states?

**What they are testing:** whether you understand what the table entry means.

**How to reason:** which things does the result of a tight state depend on?

**What I say:** "A tight state also depends on the remaining digits of the limit. If I store it under the same key, a later free state would read the wrong number. I tried it: for Example 1 the program then finds 280 numbers up to 321 instead of 273, and with the table shared it prints 0. And there's no gain in storing it, since each place has only one tight state."

**Nuance:** one can make "tight" a part of the key. Then the table must be cleared for each limit.

#### Does the nine-choices formula also work for "no digit appears twice in the whole number"?

**What they are testing:** whether you know the reason behind the formula.

**How to reason:** how many choices does a place have, and does this number depend on earlier digits?

**What I say:** "Not in this form. There the choices shrink: 9, 9, 8, 7 and so on. The number of choices still doesn't depend on which digits were used, only on how many. So a product works, but with other factors. The general test is: is the number of choices in a place always the same, whatever I wrote before? If yes, multiply. If no, use a table."

**Nuance:** for a rule such as "neighbours differ by at least 2", after a 0 there are eight choices and after a 5 only seven. There the digit itself matters, and digit DP is needed.

### About the details

#### What goes wrong if you pad shorter numbers with zeros and treat them as digits?

**What they are testing:** the main trap of this problem.

**How to reason:** write 5 with three places. Which pairs do you see?

**What I say:** "5 becomes 005, and the two zeros look like equal neighbours. So every number that is at least two digits shorter than the limit is lost. For `1 100` I'd get 80 instead of 90: all numbers from 1 to 9 are missing, and also one more, the number 0 is gone from the count up to 100, but not from the count up to 0."

**Nuance:** the bug hides well. Example 1 still gives 171, because the lost numbers are missing in both counts and cancel out. So the official example is not enough as a test.

## 10. Follow-up questions the interviewer might ask

**"Find the k-th allowed number."**
Go through the places from left to right and use the powers of nine to skip whole groups: first find the length, then each digit. O(D · 10) time, O(D) space. As an alternative, search with [[a3-binary-search-on-answer|binary search]] for the smallest x with f(x) − f(0) ≥ k, which takes O(D) for each of about 60 steps.

**"No three equal digits in a row."**
The state gets one more part: the length of the current run, 1 or 2. O(D · 10 · 2 · 10) time and O(D · 20) space with digit DP. The simple power formula is gone.

**"The sum of the allowed numbers instead of their count."**
Return two values per state: how many ways, and the sum of the remaining parts. When a digit d is put in front of `left` places, add d · 10^left once for each way. O(D · 110) time. The sum does not fit in a `long`, so use a modulus or `BigInteger`.

**"The numbers are written in base B."**
Then each place has B − 1 choices, and the powers of nine become powers of B − 1. O(D) time with D digits in base B. For base 2 there is one allowed number for each length: 1, 10, 101, and so on.

**"Many queries, up to 10^5 ranges."**
The powers are computed once. Each query costs O(D), so about 4 · 10^6 steps in total. O(D) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating leading zeros as digits.** `1 100` gives `80` instead of `90` (verified). Example 1 still gives the right answer, so test other ranges too.
- **Excluding the 0 from the first place without counting it separately.** Then `0 0` gives 0. The number 0 needs its own `+ 1`.
- **Going on after equal neighbours in the limit.** The numbers that agree with 122 up to the end contain the pair 22. Without the stop, Example 1 gives `170` instead of `171` (verified).
- **Subtracting f(a) instead of f(a − 1).** Then a itself is missing. `5 5` gives `0`, and Example 1 gives `170` (verified).

### Implementation mistakes

> [!MISTAKE] Forgetting the case x = −1
> For a = 0 the program calls `upTo(-1)`. Without the first line, the text "-1" is treated like a number with two places. The program then prints `17` for `0 0` and `107` for `0 100` (verified).

- **`Math.pow(9, 18)`.** It gives 150094635296999136 as a `long`, and the right value is 150094635296999121 (verified). A `double` has 53 bits for the digits, and 9^18 needs 58.
- **Powers as `int`.** 9^10 is about 3.5 · 10^9, more than an `int` can hold.
- **Allowing 0 in the first place.** Then `1 100` gives `171` instead of `90` (verified), because numbers with leading zeros are counted a second time.
- **Indexing the table by the place from the front.** A table that is shared by two limits of different length then mixes entries.

## 12. Pattern recognition

**The pattern:** **digit DP**: count numbers up to a limit by writing them from left to right, with a state for the rule and a flag for the limit. If the number of choices never depends on the state, it turns into a product.

**Signals in the problem statement:**

- "How many integers between a and b …" with limits like 10^18.
- The rule is about digits, not about the value.
- The rule can be checked while writing, with a small memory: the last digit, a sum, a remainder.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: states and stored results from the beginning.
- [[cses-removing-digits-ii|Removing Digits II]]: a harder problem where the digits of a number up to 10^18 are the state.
- [[cses-digit-queries|Digit Queries]]: skipping whole groups of numbers with the same length.
- [[cses-writing-numbers|Writing Numbers]]: counting how often digits are used in the numbers up to a limit.

**Takeaway:** a number below the limit leaves it at exactly one place. After this place, everything is free.

## 13. 60-second revision card

**Key insight:** answer = f(b) − f(a − 1). Each place has nine choices: the first is not 0, and every other one is not the digit before.

**Invariant:** before place i, the total contains all allowed numbers that are shorter than x or leave x before place i.

**Complexity:** O(D) time for D ≤ 19 digits. Digit DP: about 200 states with ten digits each.

**Code skeleton:**

```java title="Counting Numbers with powers of nine"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String[] range = in.readLine().trim().split(" ");
        System.out.println(upTo(Long.parseLong(range[1])) - upTo(Long.parseLong(range[0]) - 1));
    }

    static long upTo(long x) {
        if (x <= 0) return x + 1;                           // -1 gives 0, and 0 gives 1
        String limit = Long.toString(x);
        long total = 1, power = 1;                          // the number 0; power = 9^(places after i)
        for (int k = 1; k < limit.length(); k++) total += power *= 9;
        for (int i = 0, last = 0; i < limit.length(); i++, power /= 9) {
            int digit = limit.charAt(i) - '0';
            total += (last < digit ? digit - 1 : digit) * power;
            if (i > 0 && digit == last) return total;
            last = digit;
        }
        return total + 1;
    }
}
```

**Main traps:**

- f(−1) = 0, for a = 0.
- The number 0 is counted once, separately.
- Leading zeros are not digits.
- Stop when the limit has equal neighbours, after adding the group.
- `long` powers, no `Math.pow`.

**What to say in one breath:** "I count up to b and subtract the count up to a − 1. Shorter numbers are powers of nine. A number of the same length leaves the limit at one place with a smaller digit that isn't the one before it, and then has nine choices per place. If the limit has two equal neighbours, I stop there. For other digit rules I'd use digit DP with the state 'places left, last digit' and a flag for the limit."
