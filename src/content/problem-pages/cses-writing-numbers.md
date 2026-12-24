---
problemId: cses-writing-numbers
title: Writing Numbers
source: cses
sourceUrl: https://cses.fi/problemset/task/1086
difficulty: medium
patterns: [additional, digit-counting, binary-search-on-answer, math]
relatedLessons: [a3-binary-search-on-answer, a3-binary-search, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You type the numbers 1, 2, 3, … one after the other on a keyboard. Each of the ten keys 0 to 9 can be pressed at most n times. At some point a key gives out in the middle of a number. Print the last number that you can write completely.

**Example 1** (the CSES example)

- Input: `5`
- Output: `12`
- Why: the numbers 1 to 12 contain the digit 1 five times: once in 1, once in 10, twice in 11 and once in 12. The number 13 needs a sixth press of key 1.

**Example 2** (an extra example)

- Input: `2`
- Output: `10`
- Why: 1 and 10 use key 1 twice. The number 11 needs it two more times.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^18.
- The input is one number.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Typing the numbers in a loop is easy. The real question is what to do when n has 19 digits.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct loop. Print how often each key was pressed after 12, 99, 100 and 213.
3. Look at these counts. Is there a key that is always in front?
4. Then think about how to get such a count without the loop.
5. Test with n = 1, 2, 3, 5 and 10^18.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose somebody gives you a number x and asks: "Can I write all numbers from 1 to x?" If the answer is yes for x, what do you know about the numbers below x? And if it is no?

> [!HINT] Hint 2: the kind of tool you need
> The answers to that question are first "yes" and later "no", without a change back. So you can use binary search on x. For each x you must count how often a digit appears in 1..x. Count each place by itself: how many numbers have a 1 as last digit, how many have a 1 as second last digit, and so on.

> [!HINT] Hint 3: almost the whole plan
> Only the digit 1 matters, because no key is pressed more often. For a place value p (1, 10, 100, …), cut x into three parts: `left = x / (10p)`, `here = x / p % 10`, `right = x % p`. The place shows a 1 in `left · p` numbers, plus p more if `here > 1`, or plus `right + 1` more if `here == 1`. Add this up over all places. Then search for the largest x below 10^18 with at most n ones.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 9, not 1
- [ ] n = 3 gives 10, although 3 presses are never reached exactly
- [ ] n = 5 gives 12
- [ ] I can say which key gives out first, and why
- [ ] I know the largest number that can appear in my calculation, and that it fits into a `long`

## 3. Interview script: understand the problem (≈3 min)

**Me:** The limit n is for each key separately? So I have n presses of key 0, n presses of key 1, and so on?

**Interviewer:** Yes, each key has its own n.

**Me:** And a number only counts if it's complete. If I can type the 1 of 13 but not the 3, then 12 is the answer.

**Interviewer:** Right. The last number that is written completely.

**Me:** Let me count by hand for n = 5.

```text
number     1 2 3 4 5 6 7 8 9 10 11 12 13
key 1      1 1 1 1 1 1 1 1 1  2  4  5  6
key 2      0 1 1 1 1 1 1 1 1  1  1  2  2
key 0      0 0 0 0 0 0 0 0 0  1  1  1  1
```

**Me:** Key 1 is in front the whole time here. I also see that its count is not always growing by one. It jumps from 2 to 4 at the number 11. So for n = 3 the count 3 never appears, and the answer is 10.

**Interviewer:** Good. Is key 1 always in front?

**Me:** I think so, because each new length starts with a 1. But I'd like a proof before I use it. My first solutions will check all ten keys.

**Interviewer:** And how large is the answer for the largest n?

**Me:** I don't know yet. A number has several digits, so the presses run out faster than one per number. But a digit 1 is not in every number. I'll compute a safe limit later.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^18 | Typing number by number is impossible for large n. I need a count without a loop over all numbers. |
| n fits into a `long` (at most about 9.2 · 10^18) | The counts must stay below that limit too. I have to check it. |
| Time limit 1 s | A few thousand steps are no problem. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each key has its own limit n | I need the largest of the ten counts, not their sum. |
| Only complete numbers count | The answer is the last x where all counts are at most n. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Numbers are written without leading zeros | 7 is typed as `7`, not `07`. This matters only for key 0. |
| Nothing else needs a digit key | Spaces or commas between the numbers cost nothing. |

### Edge cases I will keep in mind

- n = 1, the smallest limit: the answer has one digit.
- A count that jumps over n, as for n = 3.
- An answer directly before or after a new length: n = 20 gives 99, and n = 21 gives 100.
- An answer that is equal to n, or larger than n.
- n = 10^18.

## 4. Think out loud: from first idea to best solution

> "Typing in a loop is correct, but far too slow for 10^18. If I can compute the counts for the numbers 1 to x directly, I don't have to type. Then I can test any x, and a binary search finds the last one that works. After that I can ask whether I need all ten counts."

### Approach 1: Type every number (too slow)

#### What I say out loud

> "I do what the story says. I count the presses of every key. As soon as a key would be pressed n + 1 times, the number before was the last one."

#### Intuition

It's a simulation. No idea is needed, so I can trust the result and use it to test the faster programs.

#### Algorithm

1. Set ten counters to 0.
2. For the numbers 1, 2, 3, …: take off the last digit again and again, and add 1 to the counter of each digit.
3. If a counter becomes larger than n, return the number before.

#### Why it is correct

Before each number, the counters show the presses for all earlier numbers. If a counter passes n inside a number, this number can't be finished. All earlier ones were finished. The order of the digits inside a number doesn't matter, because only the total per key counts.

#### Dry run

n = 5. The counters are listed for the keys 0 to 9.

| Numbers | Counters afterwards | What happens |
|---|---|---|
| 1 to 9 | 0 1 1 1 1 1 1 1 1 1 | each of the keys 1 to 9 once |
| 10 | 1 2 1 1 1 1 1 1 1 1 | key 0, then key 1 |
| 11 | 1 4 1 1 1 1 1 1 1 1 | key 1 twice |
| 12 | 1 5 2 1 1 1 1 1 1 1 | key 2, then key 1; key 1 has reached the limit |
| 13 | 1 6 2 2 1 1 1 1 1 1 | key 3, then key 1: 6 > 5, so return 12 |

#### Java code

```java title="Approach 1: type every number (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        System.out.println(typeAll(n));
    }

    /** Types 1, 2, 3, ... and returns the last number that could be finished. */
    static long typeAll(long n) {
        long[] used = new long[10];                         // used[d] = how often key d was pressed
        for (long number = 1; ; number++) {
            for (long rest = number; rest > 0; rest /= 10) {
                int d = (int) (rest % 10);
                used[d]++;
                if (used[d] > n) return number - 1;         // key d gave out in the middle of this number
            }
        }
    }
}
```

#### Time complexity

**O(x · L)**, where x is the answer and L its number of digits. For n = 1,000,000 the answer is 1,199,999, and the program counts 7,288,896 presses. For n = 10^18 the answer is about 5.2 · 10^17. With a rough 10^8 steps per second, the numbers alone would take more than a hundred years.

#### Space complexity

**O(1)**: ten counters.

#### The bridge to the next approach

> "I look at every number, but I only need the counts. Take the last digit: it runs through 0 to 9 again and again. So among the numbers 1 to 1000 I know how often it is a 1, without a list. The same works for every other place. If I count place by place, I need one small calculation per place, so at most 19 of them."

### Approach 2: Count each key by formula, and search

#### What I say out loud

> "I write a function that tells me how often a digit appears in 1 to x. With it I can test whether x is possible. If x is possible, everything below is possible too. So I use a binary search for the largest possible x."

#### Intuition

**Counting one place.** Take x = 213 and ask: how many numbers from 1 to 213 have a 1 in the tens place? I cut x at this place.

```text
x = 213, place value 10:      left = 2 | here = 1 | right = 3

left part 0:   0 1 0 ... 0 1 9       10 numbers
left part 1:   1 1 0 ... 1 1 9       10 numbers
left part 2:   2 1 0 ... 2 1 3        4 numbers, because x ends here
                                     24 together
```

Notice the difference between the lines. For a smaller left part, the right part can be anything. For the same left part as x, it depends on the digit of x at this place:

- `here` is larger than the digit I count: all right parts are possible.
- `here` is equal to it: only the right parts from 0 to `right`, so `right + 1` of them.
- `here` is smaller: none.

The last place gives 22, the tens place gives 24, and the hundreds place gives 100. So there are 146 ones in 1 to 213.

**The digit 0 is special.** A number has no zeros in front. So the left part must be at least 1, and there is one left part less.

**The search.** Longer lists need more presses, never fewer. So the answers to "is x possible?" look like this for n = 5:

```text
x            9    10    11    12    13    14    15
possible?   yes   yes   yes   yes    no    no    no
                               ^     ^
                             good   bad
```

This is a [[a3-binary-search-on-answer|binary search on the answer]]: I keep one value that works and one that doesn't, and halve the gap.

**The upper limit.** How many ones are in the numbers 1 to 10^18? If I write all numbers below 10^18 with 18 places, each place shows a 1 in one tenth of them. That's 18 · 10^17, and the number 10^18 itself adds one more. So 10^18 needs about 1.8 times more than the largest n. It is never possible, and it is a safe start for the "bad" side.

#### Algorithm

1. `presses(x, d)`: for each place value 1, 10, 100, … up to x, add the count from above.
2. `enoughKeys(x, n)`: true if no digit d has more than n presses.
3. Start with `good = 0` and `bad = 10^18`. While the gap is larger than 1, test the middle and move one of the two ends.
4. Print `good`.

#### Why it is correct

**The count.** Each number with the digit d at the place has a left part and a right part. The left part is smaller than `left` or equal to `left`. In the first case, the number is below x, whatever the right part is. In the second case, comparing with x comes down to the digit at this place, and if that is equal too, to the right part. So every number is counted in one case only. Digits at different places are different presses, so I can add the places up. For d = 0, the left part 0 would mean a zero in front, which isn't written. Taking 1 off `left` removes these. And as `place` is at most x, there is always at least one left part to take off when `here` is 0. If `left` is 0, then `here` is the first digit of x, so it is above 0. The sum gets −place and +place, which is 0. That is right, because all these numbers would have a zero in front.

**The search.** `good` is always possible and `bad` is always impossible. It is true at the start: nothing is typed for 0, and 10^18 needs too many ones. Each step keeps it true. In the end the two are neighbours, so `good` is the last possible number.

#### Dry run

n = 5, the last seven of the 60 steps. The limits were halved until `bad` = 111.

| good | bad | Middle | Counts for the keys 0 to 9 | Possible? |
|---|---|---|---|---|
| 0 | 111 | 55 | 5 16 16 16 16 12 5 5 5 5 | no |
| 0 | 55 | 27 | 2 13 11 3 3 3 3 3 2 2 | no |
| 0 | 27 | 13 | 1 6 2 2 1 1 1 1 1 1 | no |
| 0 | 13 | 6 | 0 1 1 1 1 1 1 0 0 0 | yes |
| 6 | 13 | 9 | 0 1 1 1 1 1 1 1 1 1 | yes |
| 9 | 13 | 11 | 1 4 1 1 1 1 1 1 1 1 | yes |
| 11 | 13 | 12 | 1 5 2 1 1 1 1 1 1 1 | yes |

Now `good` = 12 and `bad` = 13, so the answer is 12. The counts for 12 and 13 are the same as in Approach 1.

#### Java code

```java title="Approach 2: count each key by formula, and search"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        long good = 0, bad = 1_000_000_000_000_000_000L;    // 0 can be reached, 10^18 never can
        while (bad - good > 1) {
            long middle = (good + bad) / 2;
            if (enoughKeys(middle, n)) good = middle;
            else bad = middle;
        }
        System.out.println(good);
    }

    /** Can the numbers 1..x be written with at most n presses of each key? */
    static boolean enoughKeys(long x, long n) {
        for (int d = 0; d <= 9; d++) if (presses(x, d) > n) return false;
        return true;
    }

    /** How often the digit d appears in the numbers 1..x. */
    static long presses(long x, int d) {
        long sum = 0;
        for (long place = 1; place <= x; place *= 10) {
            long left = x / (place * 10), here = x / place % 10, right = x % place;
            if (d == 0) left--;                             // with nothing to the left, a 0 is not written
            sum += left * place;                            // smaller left parts: every right part is possible
            if (here > d) sum += place;                     // the same left part: again every right part
            else if (here == d) sum += right + 1;           // the same left part: right parts 0..right
        }
        return sum;
    }
}
```

#### Time complexity

**O(log M · 10 · log₁₀ M)**, where M = 10^18 is the size of the search range. The search takes about 60 steps, because 2^60 is a little more than 10^18. Each step counts up to ten digits at up to 18 places. That's at most 60 · 10 · 18 = 10,800 rounds of the small loop.

#### Space complexity

**O(1)**: a few variables.

#### The bridge to the next approach

> "This is fast enough. But the digit 0 needed a special rule, and that is where I'd make a mistake. In every line of the table, key 1 has the largest count. If I can prove that this is always so, I check one key only, and the special rule disappears."

### Approach 3: Only key 1 matters (recommended)

#### What I say out loud

> "Key 1 is never behind any other key. For each number that shows some digit at a place, there is a smaller number that shows a 1 at the same place. So if there are enough presses of key 1, there are enough of every key. I count the ones, and search."

#### Intuition

Numbers are written in order. At every place, the 1 comes before the 2, the 3 and so on.

```text
place value 10:   10..19   20..29   30..39  ...  90..99  100..109  110..119
tens digit           1        2        3    ...     9        0         1
```

Notice that the 0 comes after the 9 here, not before the 1. The numbers 0 to 9 have no tens digit at all, since a leading zero isn't written. So 1 is the first digit that appears at each place, and it starts every new round. Another digit can catch up at the end of a round, but it can't get ahead.

#### Algorithm

1. `ones(x)`: for each place value 1, 10, 100, … up to x, add `left · place`. Add `place` more if `here > 1`, or `right + 1` more if `here == 1`.
2. Start with `good = 0` and `bad = 10^18`.
3. While the gap is larger than 1: if `ones(middle) <= n`, move `good` to the middle, else `bad`.
4. Print `good`.

#### Why it is correct

**Key 1 is never behind.** Fix a place with the value p, and a digit d other than 1. I give each number that shows d at this place a partner that shows 1 there.

- *d is 2 to 9:* the partner is the number minus (d − 1) · p. Only this one digit changes, from d to 1. For 57 and the tens place, the partner is 17.
- *d is 0:* the place is not a leading one, so there is something to the left. The partner is the number minus 9 · p. The digit 0 becomes 1, and the part to the left becomes smaller by one. For 204 and the tens place, the partner is 204 − 90 = 114.

The partner is always smaller than the number, and still positive. So if the number is in 1 to x, the partner is too. Two different numbers have different partners, because the same amount is subtracted from both. So at each place there are at least as many ones as there are d's. This holds for each place, and so for the sum.

That means: x is possible exactly if `ones(x) <= n`.

**The search.** `ones(x)` never gets smaller when x grows. So the invariant from before holds: `good` is possible, `bad` is not. The loop ends when they are neighbours.

**No overflow.** The largest x that is ever tested is below 10^18. Its count is at most 1.8 · 10^18, and `good + bad` is below 2 · 10^18. The variable `place` stops at 10^18 at the latest. All of this is far below 9.2 · 10^18.

**The 30-second version to say to the interviewer:**

> "At every place, the digit 1 comes first, before 2 to 9, and also before 0, because leading zeros aren't written. So key 1 has at least as many presses as any other key, and I only count ones. For each place I split x into the left part, the digit and the right part. That gives the count with a few divisions. The count never gets smaller, so I search for the last x with at most n ones, below 10^18."

#### Dry run

**The function**, `ones(213)`:

| place | left | here | right | left · place | Rest | Sum |
|---|---|---|---|---|---|---|
| 1 | 21 | 3 | 0 | 21 | 3 > 1: +1 | 22 |
| 10 | 2 | 1 | 3 | 20 | equal: +4 | 46 |
| 100 | 0 | 2 | 13 | 0 | 2 > 1: +100 | 146 |

**The search for n = 5.** It starts from 10^18, and the first middle value is 5 · 10^17 with 9.5 · 10^17 ones. The end looks like this:

| good | bad | Middle | ones(middle) | Decision |
|---|---|---|---|---|
| 0 | 111 | 55 | 16 | 16 > 5: bad = 55 |
| 0 | 55 | 27 | 13 | 13 > 5: bad = 27 |
| 0 | 27 | 13 | 6 | 6 > 5: bad = 13 |
| 0 | 13 | 6 | 1 | fits: good = 6 |
| 6 | 13 | 9 | 1 | fits: good = 9 |
| 9 | 13 | 11 | 4 | fits: good = 11 |
| 11 | 13 | 12 | 5 | fits: good = 12 |

The two ends are neighbours now. The program prints 12.

#### Java code

```java title="Approach 3: only key 1 matters (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long n = Long.parseLong(in.readLine().trim());
        long good = 0, bad = 1_000_000_000_000_000_000L;    // 0 can be reached, 10^18 never can
        while (bad - good > 1) {
            long middle = (good + bad) / 2;
            if (ones(middle) <= n) good = middle;
            else bad = middle;
        }
        System.out.println(good);
    }

    /** How often the digit 1 appears in the numbers 1..x, for 0 <= x <= 10^18. */
    static long ones(long x) {
        long sum = 0;
        for (long place = 1; place <= x; place *= 10) {
            long left = x / place / 10, here = x / place % 10, right = x % place;
            sum += left * place;                            // smaller left parts: every right part is possible
            if (here > 1) sum += place;                     // the same left part: again every right part
            else if (here == 1) sum += right + 1;           // the same left part: right parts 0..right
        }
        return sum;
    }
}
```

One number is read, so the speed of the input plays no role here.

#### Time complexity

**O(log M · log₁₀ M)** with M = 10^18: 60 search steps with at most 18 places each. For n = 10^18 I counted 1,080 rounds of the small loop in total. That is far below a millisecond by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(1)**.

#### The bridge to the next approach

> "There's nothing left to speed up. But the search throws away what it knows: each step counts from the beginning again. I could also build the answer from the left, digit by digit. That needs no search and no upper limit to prove. It's a nice second way to check the result."

### Alternative: Skip whole blocks of numbers

#### What I say out loud

> "I type in large blocks. The next 10^17 numbers cost a known amount of ones. If I have that many presses left, I skip the whole block. If not, the end is inside this block, and I go on with blocks that are ten times smaller."

#### Intuition

A block is a set of numbers with the same front and some free digits behind it. For example, 10 to 19 has the front 1 and one free digit. Its cost has two parts:

- The ones in the front, once for each number in the block: 1 · 10.
- The ones in the free digits. Each free digit is a 1 in one tenth of the numbers: 1 · (10 / 10) = 1.

So this block costs 11. Here is the whole way for n = 5:

```mermaid title="n = 5: skip a block if it fits, go into it if it does not"
flowchart TD
    S["5 presses left"] --> A["0 to 9: cost 1, skip, 4 left"]
    S --> B["10 to 19: cost 11, too much, go in"]
    B --> C["10: cost 1, skip, 3 left"]
    B --> D["11: cost 2, skip, 1 left"]
    B --> E["12: cost 1, skip, 0 left"]
    B --> F["13: cost 1, too much, stop"]
```

Notice that the block with 100 numbers was tried first and cost 20, so the program went down to blocks of 10 directly. The number 13 is the first that can't be written.

#### Algorithm

1. Start with `next = 0`, the first number that is not yet written. The number 0 costs nothing, so it does no harm.
2. For blocks of the size 10^17, 10^16, …, 1: compute the cost as (ones in the front) · size + (free digits) · size / 10.
3. While the cost is at most the number of presses left, pay it, skip the block, and raise the digit by one.
4. When a block doesn't fit, its digit becomes a part of the front. If that digit is 1, the front has one more 1.
5. In the end, `next` is the first number that doesn't fit. Print `next - 1`.

#### Why it is correct

The blocks are skipped in order, without a gap. So `presses` is always n minus the ones in the numbers below `next`. A block that doesn't fit contains the first impossible number, because the count never gets smaller. The next round searches inside it.

The digit never reaches 10. On the first level, ten blocks would be all numbers below 10^18, and they cost 1.8 · 10^18. On every later level, ten blocks are the larger block that didn't fit. As key 1 is never behind, no other key needs to be checked.

#### Dry run

n = 5. The blocks with 3 to 17 free digits all cost too much at the digit 0.

| Free digits | Digit | `next` | Presses left | Cost | Decision |
|---|---|---|---|---|---|
| 2 | 0 | 0 | 5 | 20 | too much, go in |
| 1 | 0 | 0 | 5 | 1 | skip 0 to 9 |
| 1 | 1 | 10 | 4 | 11 | too much, go in; the front has one 1 |
| 0 | 0 | 10 | 4 | 1 | skip 10 |
| 0 | 1 | 11 | 3 | 2 | skip 11 |
| 0 | 2 | 12 | 1 | 1 | skip 12 |
| 0 | 3 | 13 | 0 | 1 | too much, end |

`next` is 13, so the answer is 12.

#### Java code

```java title="Alternative: skip whole blocks of numbers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        long presses = Long.parseLong(in.readLine().trim());    // presses of key 1 that are left
        long next = 0;                                      // the first number that is not written yet
        int fixedOnes = 0;                                  // digits 1 among the digits fixed so far
        long size = 100_000_000_000_000_000L;               // 10^17 numbers in a block
        for (int free = 17; free >= 0; free--) {            // free = digits that run through 0..9 in a block
            int digit = 0;
            while (true) {
                int front = fixedOnes + (digit == 1 ? 1 : 0);
                long cost = front * size + free * (size / 10);
                if (cost > presses) break;                  // the block does not fit: go into it
                presses -= cost;
                next += size;
                digit++;
            }
            if (digit == 1) fixedOnes++;
            size /= 10;
        }
        System.out.println(next - 1);
    }
}
```

#### Time complexity

**O(10 · log₁₀ M)**: 18 levels with at most ten tries each, so at most 180 small steps.

#### Space complexity

**O(1)**.

## 5. Comparison table

x = the answer, M = 10^18, the upper limit of the search. No approach depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Type every number | O(x · log₁₀ x) | O(x · log₁₀ x) | O(1) |
| 2. Count each key, and search | O(10 · log M · log₁₀ M) | O(10 · log M · log₁₀ M) | O(1) |
| 3. Only key 1 | O(log M · log₁₀ M) | O(log M · log₁₀ M) | O(1) |
| Alternative: skip blocks | O(10 · log₁₀ M) | O(10 · log₁₀ M) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Type every number | No idea needed, good for testing | Impossible for large n | As the first answer and as a checker |
| 2. Count each key, and search | Needs no proof about key 1 | Special rule for the digit 0 | If the keys have different limits |
| 3. Only key 1 | Short, one simple formula | Needs the proof that 1 is never behind | The answer in an interview |
| Alternative: skip blocks | No search, fewest steps | Easier to get wrong: front, free digits, last block | To double-check, or if asked for a way without search |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the typing loop first, then the test "is x possible?", then the partner argument for key 1.

**Is it optimal?** The input has up to 19 digits, and 1,080 small rounds are enough. Any program has to read the input. So there is no gain that anybody could notice.

**When another one is better in practice:** if each key has its own limit, you need Approach 2. Then the proof about key 1 doesn't help any more.

**Where to stop:** after Approach 3. Mention the blocks in one sentence.

If you can't find the proof for key 1 in the interview, write Approach 2. It is fast enough and correct without it. That's better than an unproved claim.

## 7. Interview script: code it and test it

### What I say while coding

> "`good` is a number I can write up to, `bad` is one I can't. I start with 0 and 10^18. The numbers below 10^18 contain 18 · 10^17 ones, more than any allowed n."

> "The loop runs while there is a number between the two. So I need no plus one or minus one when I move an end."

> "In `ones`, I cut x at the place: left part, this digit, right part. I write the three cases in this order: smaller left part, same left part with a larger digit, same left part with the same digit."

> "`right + 1`, because the right part 0 counts too."

> "The place value goes up to 10^18 at most, so multiplying it by 10 doesn't overflow for my x below 10^18."

### Testing out loud

**A normal case, n = 5:** `ones(12)`: the last place gives 1 + 1 = 2 (the numbers 1 and 11), the tens place gives 2 + 1 = 3 (10, 11, 12). That's 5, so 12 fits. `ones(13)` is 6. The program prints `12`. Correct.

**n = 1:** the search ends with good = 9 and bad = 10, because `ones(9)` is 1 and `ones(10)` is 2. It prints `9`. Correct.

**A jump, n = 3:** `ones(10)` is 2 and `ones(11)` is 4. The value 3 never appears. The test is "at most n", so 10 fits and 11 doesn't. It prints `10`, the same as for n = 2. Correct.

**A new length, n = 20 and n = 21:** `ones(98)` and `ones(99)` are both 20, and `ones(100)` is 21. For 20 it prints `99`, for 21 it prints `100`. Correct.

**The answer is equal to n:** for n = 199,981 the last step tests 199,981 with exactly 199,981 ones. It prints `199981`. This is a coincidence, not a rule.

**The answer is larger than n:** for n = 1,000,000 it prints `1199999`. So n is not an upper limit for the search.

**The largest n, 10^18:** it prints `524638270000000000`. This number contains 10^18 ones up to itself, and the next one, which ends in 1, would need one more. The typing loop can't confirm this one, so my test counts with `BigInteger` in a different way: once for this number and once for the next.

**Official tests:** the site stores twelve CSES tests for this problem: n = 1 to 10 and two values with 17 and 18 digits. Approaches 2 and 3 and the alternative pass all of them. Approach 1 passes the ten small ones.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Limit per key, complete numbers, the size of n |
| Typing loop | 3 min | Say it, give its cost |
| Test for one x | 5 min | "Possible" is first yes, then no; binary search |
| Counting a place | 10 min | Draw 213 with left, here, right |
| Key 1 is enough | 5 min | The partner argument, also for the digit 0 |
| Code | 7 min | `ones`, the search |
| Test | 4 min | n = 1, 3, 5, 10^18 |
| Challenges and follow-ups | 6 min | Overflow, own limits per key |
| Reserve | 2 min | |

**Where the time should go:** into the count for one place. The formula has three cases, and a drawing with a real number is the safest way to find them.

**If you get stuck:**

1. If the counting formula doesn't come, count the last digit first. It is easy: one 1 in each group of ten, plus a rest. Then do the tens place in the same way.
2. If you don't trust the formula, compare it with a loop for x = 213.
3. If the proof for key 1 is missing, check all ten keys. It costs you the special rule for 0, but no speed.

## 9. Interviewer challenges

### About the idea

#### You say key 1 is always in front. What about key 0 at the numbers 100, 1000, 10000?

**What they are testing:** whether your proof covers the special digit, or only 2 to 9.

**How to reason:** find for each written 0 a different, earlier 1 at the same place.

**What I say:** "A 0 at the tens place needs something to its left, for example in 204. If I subtract 90, I get 114. It has a 1 at the tens place, and it is smaller. Every such number has its own partner, so there are at least as many ones as zeros at each place. For the numbers up to 100, key 0 was pressed 11 times and key 1 was pressed 21 times."

**Nuance:** if leading zeros were written, as on a counter with fixed length, the 0 would be in front. The argument depends on how numbers are written.

### About the search

#### How do you know that 10^18 is a safe upper end?

**What they are testing:** whether the limits of the search are chosen or guessed.

**How to reason:** count the ones below a power of ten exactly, and compare with the largest n.

**What I say:** "I write all numbers below 10^18 with 18 places. At each place, one tenth of them shows a 1. That's 18 · 10^17 = 1.8 · 10^18 ones, more than the largest n. So 10^18 is always impossible. It's also small enough, so that nothing overflows."

**Nuance:** a larger end is not safer. With `Long.MAX_VALUE` the sums overflow, and the program printed a negative number when I tried it.

#### Why can you use binary search although the count jumps?

**What they are testing:** whether you know what binary search really needs.

**How to reason:** it needs a yes/no question that changes its answer once. It doesn't need the value n to appear.

**What I say:** "I don't search for a count of exactly n. I ask whether the count is at most n. The count never goes down, so the answer is yes for a while and then no for ever. The jump from 2 to 4 at number 11 only means that n = 2 and n = 3 have the same answer."

**Nuance:** the count can also stay the same for several numbers, for example from 1 to 9. That's why the program must keep going to the last one with "yes".

## 10. Follow-up questions the interviewer might ask

**"What if each key has its own limit?"**
Then key 1 is not special. Use Approach 2 and compare `presses(x, d)` with the limit of d. The upper end is still safe if every limit is at most 10^18. O(10 · log M · log₁₀ M) time, O(1) space.

**"The numbers start at a instead of 1."**
Ask whether `presses(x, d) - presses(a - 1, d)` is at most n, for every key d. The proof for key 1 fails here, because partners below a are not typed. If you start at 20 and type only 20 to 29, key 2 is used more than key 1. The upper end has to be chosen again too, because it depends on a. O(10 · log M · log₁₀ M) time, O(1) space.

**"What if the numbers are written in another base, for example in binary?"**
Replace 10 by the base b. The formula and the proof stay the same, as nothing in them uses the ten. In base 2 the ones are still never behind the zeros. O(log M · log_b M) time, O(1) space. The largest count must be checked again for overflow.

**"Which digit is pressed last? I want the digit at position k of the long text 123456789101112…"**
Then lengths matter and not values. First skip the numbers with one digit, then those with two digits, and so on. O(log₁₀ k) time, O(1) space. This is [[cses-digit-queries|Digit Queries]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Dividing the total.** "There are 10 · n presses, so I divide by the length." The keys are not used equally, and the first key that gives out ends everything.
- **Searching for a count of exactly n.** For n = 3 there is no such number.
- **Taking n as the upper end of the search.** The answer can be larger than n. With `bad = n + 1`, the input 5 gives `5` instead of 12, and 1000000 gives `1000000` instead of 1199999 (verified).
- **Using the key 1 claim without a reason.** It is true, but an interviewer will ask for the digit 0.

### Implementation mistakes

> [!MISTAKE] Leaving out the special rule for the digit 0
> If you check all ten keys and forget `if (d == 0) left--`, then leading zeros are counted. The input 5 gives `9` instead of 12 (verified).

- **`right` instead of `right + 1`.** The right part 0 is missing. The input 5 gives `13` instead of 12, and 1 gives `10` instead of 9 (verified).
- **`here >= 1` instead of two cases.** Then the number 10 already counts as if 10 to 19 were typed. The input 5 gives `9` (verified).
- **`Long.MAX_VALUE` as the upper end.** For the inputs 5 and 10^18 the program prints `-2305843009213693953` (verified): the sums overflow, and wrong counts look possible.
- **Printing `bad`.** The input 5 gives `13` (verified).
- **In the loop: `used[d] >= n`.** This stops when the last allowed press is used. The input 5 gives `11`, and 1 gives `0` (verified).
- **In the block version: printing `next`.** It is the first number that doesn't fit. The input 5 gives `13` (verified).

## 12. Pattern recognition

**The pattern:** a condition that is first true and then false for ever, together with a fast way to test one value. Then a binary search finds the border. The fast test counts digits place by place.

**Signals in the problem statement:**

- "What is the last number …" or "the largest x such that …".
- The limit is around 10^18, so only a number of steps like the number of digits is possible.
- The question is about digits in all numbers of a range.
- More numbers always need more of something.

**Related problems in this list:**

- [[cses-digit-queries|Digit Queries]]: the digits of 1, 2, 3, … written in a row, skipped in blocks of equal length.
- [[cses-counting-numbers|Counting Numbers]]: also counts numbers by their digits, with a rule for neighbours.
- [[cses-multiplication-table|Multiplication Table]]: binary search on a value, with a count per row as the test.
- [[cses-factory-machines|Factory Machines]]: binary search on the time, and care with overflow.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: the same search idea with small numbers.

**Takeaway:** when you can test one candidate quickly and the answers change only once, don't construct the solution. Search for the border.

## 13. 60-second revision card

**Key insight:** at each place, the digit 1 is the first one that appears. So key 1 gives out first, and only the ones have to be counted.

**Invariant:** all numbers up to `good` can be written, and those up to `bad` can't.

**Complexity:** O(log M · log₁₀ M) time with M = 10^18, about 1,080 small rounds. O(1) space.

**Code skeleton:**

```java title="Writing Numbers: count ones, search the border"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        long n = new Scanner(System.in).nextLong();         // one number, so Scanner is fast enough
        long good = 0, bad = 1_000_000_000_000_000_000L;
        while (bad - good > 1) {
            long middle = (good + bad) / 2;
            if (ones(middle) <= n) good = middle;
            else bad = middle;
        }
        System.out.println(good);
    }

    static long ones(long x) {
        long sum = 0;
        for (long place = 1; place <= x; place *= 10) {
            long left = x / place / 10, here = x / place % 10, right = x % place;
            sum += left * place + (here > 1 ? place : here == 1 ? right + 1 : 0);
        }
        return sum;
    }
}
```

**Main traps:**

- n is not an upper limit for the answer; 10^18 is.
- `right + 1`, not `right`.
- "At most n", not "exactly n".
- Zeros in front are not written.

**What to say in one breath:** "The digit 1 appears first at every place, so key 1 gives out first. For a number x, I count the ones place by place from the left part, the digit and the right part. This count never goes down, so I search for the largest x below 10^18 with at most n ones."
