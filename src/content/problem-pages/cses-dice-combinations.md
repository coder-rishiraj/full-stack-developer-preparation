---
problemId: cses-dice-combinations
title: Dice Combinations
source: cses
sourceUrl: https://cses.fi/problemset/task/1633
difficulty: easy
patterns: [dp, 1d-dp, memoization, counting]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a1-recursion, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You throw a normal dice one or more times and add up the results. Each throw gives a number from 1 to 6. You are given a number n. Count the different sequences of throws whose sum is exactly n, and print this count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3`
- Output: `4`
- Why: the sequences are 1 + 1 + 1, 1 + 2, 2 + 1, and 3. Note that 1 + 2 and 2 + 1 are both counted.

**Example 2** (an extra example)

- Input: `7`
- Output: `63`
- Why: one throw can show at most 6, so a single 7 is not possible. All other ways to split 7 into an ordered sum are.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. This is one of the best problems for a first contact with its technique. The page explains that technique from the beginning, so take your time.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down all sequences for n = 1, 2, 3 and 4. Count them.
3. Look at your list for n = 4. Group it by the last number of each sequence. What do the groups look like without that last number?
4. Say a first solution. Estimate how long it takes for n = 50.
5. Write a solution that can handle n = 1,000,000, and test it with n = 7.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose the last throw was a 2. What was the sum before that throw? In how many ways can you get that smaller sum?

> [!HINT] Hint 2: the kind of tool you need
> The count for one sum is made of the counts for smaller sums. If you compute this directly, you ask for the same small sums again and again. Work out each sum once, and write the result down.

> [!HINT] Hint 3: almost the whole plan
> Keep an array with one number for each sum from 0 to n. Sum 0 has one way: do not throw at all. Then go through the sums 1, 2, 3, … in this order. For each sum, add the numbers of the six sums before it, as far as they exist. Take the remainder modulo 10^9 + 7 after each addition.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 gives 1, and n = 3 gives 4
- [ ] n = 7 gives 63, not 64
- [ ] n = 50 gives 660641036
- [ ] n = 1,000,000 finishes within a second and does not crash
- [ ] I can say why the sum 0 has one way

## 3. Interview script: understand the problem (≈3 min)

**Me:** I throw a dice until the sum is n, and count the possible sequences. The title says "combinations". So is 1 + 2 the same as 2 + 1?

**Interviewer:** Look at the example.

**Me:** For n = 3 it lists both 1 + 2 and 2 + 1, and the answer is 4. So the order counts. In mathematics that's called a **composition** of n: an ordered sum. If the order didn't count, the answer for 3 would be 3.

**Interviewer:** Right. The order counts.

**Me:** The number of throws isn't fixed?

**Interviewer:** No. One or more, as many as you like.

**Me:** How large can n be?

**Interviewer:** Up to one million. You have one second.

**Me:** Then the count is enormous, and that's why I print it modulo 10^9 + 7. Let me do n = 4 by hand, sorted by the last throw.

```text
last throw 1:   1+1+1+1   1+2+1   2+1+1   3+1      4 ways, as for sum 3
last throw 2:   1+1+2     2+2                      2 ways, as for sum 2
last throw 3:   1+3                                1 way,  as for sum 1
last throw 4:   4                                  1 way,  as for sum 0
                                                   ------
                                                   8 ways
```

**Me:** This is interesting. If I cover up the last number in the first row, I see 1+1+1, 1+2, 2+1 and 3. These are exactly the four sequences for the sum 3. And in the last row nothing is left: one empty sequence. So the answer for 4 is made of the answers for 3, 2, 1 and 0.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | A loop over all sums with six steps each is about 6 · 10^6 steps. That is fast. A recursion could get 10^6 calls deep, which is dangerous. |
| A throw is between 1 and 6 | Each sum depends on at most six smaller sums. |
| Print the result modulo 10^9 + 7 | I reduce after each addition, so that nothing overflows. |
| Time limit 1 s | Going through the sequences one by one is impossible. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order counts | 1 + 2 and 2 + 1 are two sequences. I look at the last throw, and must not sort or remove anything. |
| Any number of throws is allowed | I only need the sum in my table, not the number of throws. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is one number on one line | I read one line. There is no need for a tokenizer. |
| "One or more throws" does not rule out a helper value for the sum 0 | n is at least 1, so the empty sequence is never the answer itself. I use it only inside the table. |

### Edge cases I will keep in mind

- The smallest input: `1`. Only one throw is possible.
- The largest sum that one throw can reach: `6`, answer 32.
- The first sum that one throw cannot reach: `7`, answer 63.
- The first sum where the true count is larger than the modulus: `32`.
- The largest input: `1000000`.

## 4. Think out loud: from first idea to best solution

> "The last throw splits all sequences into six groups, and each group is the same question with a smaller sum. That is a recursion. It is right, but it asks for the same sums over and over. There are only n different sums. So I store the answer for each sum. Then I see that the answers are produced in the order 1, 2, 3, …, so a loop can do it without recursion. At the end I notice that only the last six numbers are ever read."

These four steps are the usual way into **dynamic programming**, a name for "solve each smaller question once, store it, and build the big answer from the stored ones". Four words come up on the way:

- A **state** is what I must know to ask a smaller question. Here it is one number: the sum s.
- **Overlapping subproblems** means that the same smaller question comes up many times.
- **Memoization** means storing the result of a recursive call and reading it the next time.
- A **table** holds one stored answer for each state, filled by a loop.

### Approach 1: Try every last throw (too slow)

#### What I say out loud

> "Let count(s) be the number of throw sequences with sum s. The last throw was 1, 2, 3, 4, 5 or 6. If it was d, then the throws before it have the sum s − d, and there are count(s − d) of those. I add up the six numbers. For s = 0, there's one way: no throw."

#### Intuition

Here is every call for n = 3. An arrow stands for one choice of the last throw.

```mermaid title="All calls of count(3)"
flowchart TD
    A["count(3) = 4"] -->|1| B["count(2) = 2"]
    A -->|2| C["count(1) = 1, again"]
    A -->|3| D["count(0) = 1"]
    B -->|1| E["count(1) = 1"]
    B -->|2| F["count(0) = 1"]
    C -->|1| G["count(0) = 1"]
    E -->|1| H["count(0) = 1"]
```

Notice two things. There are four boxes `count(0)`, one for each of the four sequences: reading the arrows from such a box up to the root gives the sequence. And `count(1)` appears twice, with the same work below it. For larger n, whole big trees are repeated.

#### Algorithm

1. If s is 0, return 1.
2. Go through the last throws d = 1 to 6, but only while d ≤ s.
3. Add up `count(s - d)`, modulo 10^9 + 7.
4. Print `count(n)`.

#### Why it is correct

- **Nothing is missing:** every sequence with sum s ≥ 1 has a last throw d, and the throws before it have the sum s − d.
- **Nothing is counted twice:** a sequence has only one last throw, so it is in only one of the six groups. Inside a group, different beginnings give different sequences.
- **Why `count(0)` is 1:** take a single throw that shows 3. Before it there is nothing, and "nothing" must count as one possible beginning. If it were 0, the sequence "3" would be lost.
- **It ends:** each call has a smaller sum, and the condition d ≤ s keeps the sum from getting negative.

#### Dry run

n = 4. The table shows the loop of the first call.

| Last throw d | Call | Returns | Calls made for it | `ways` after |
|---|---|---|---|---|
| 1 | `count(3)` | 4 | 8 | 4 |
| 2 | `count(2)` | 2 | 4 | 6 |
| 3 | `count(1)` | 1 | 2 | 7 |
| 4 | `count(0)` | 1 | 1 | 8 |
| 5 | | | | loop ends, 5 > 4 |

Together with the first call there are 8 + 4 + 2 + 1 + 1 = 16 calls. The program prints `8`.

#### Java code

```java title="Approach 1: try every last throw (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println(count(n));
    }

    /** The number of throw sequences with sum s, modulo MOD. */
    static int count(int s) {
        if (s == 0) return 1;                               // nothing left: stop throwing, one way
        int ways = 0;
        for (int d = 1; d <= 6 && d <= s; d++) {            // d = the last throw
            ways = (ways + count(s - d)) % MOD;
        }
        return ways;
    }
}
```

#### Time complexity

**Exponential in n.** Each sequence ends in its own call `count(0)`. So there are at least as many calls as sequences.

I counted the calls: 992 for n = 10, 935,680 for n = 20, and 882,329,660 for n = 30. Each step of n almost doubles the work. For n = 50 the same formula gives about 7.8 · 10^14 calls. At a rough 10^8 simple steps per second, that is about 90 days. The modulus does not help here: it makes the numbers small, but not the number of calls.

#### Space complexity

**O(n)** for the call stack. The deepest branch throws only ones: `count(n)`, `count(n - 1)`, …, `count(0)`.

#### The bridge to the next approach

> "What makes this slow? For n = 30 I make 882 million calls, but there are only 31 different questions: the sums 0 to 30. And the answer to count(17) is always the same, no matter which throws came after it. So these are overlapping subproblems. If I write each answer down, every question is worked out once."

### Approach 2: Remember each sum (only for sums that are not too large)

#### What I say out loud

> "I keep the recursion and add an array `memo` with one place for each sum. Before I compute a sum, I look whether it's there already. After I've computed it, I store it. As the sign for 'not known yet' I take −1, because a count is never negative."

#### Intuition

This is **[[a11-memoization|memoization]]**. It is allowed because the answer depends only on the state s. Nothing else goes into the calculation: not the throws made so far, and not the time of the call.

To check whether you have the right state, ask: "If I come to this call on two different routes, is the answer the same?" Here it is. After the throws 1, 2 and after the throw 3, the rest of the sum is the same, so the number of ways to fill it is the same.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(s)`: if s is 0, return 1. If `memo[s]` is not −1, return it.
3. Otherwise compute the sum over the last throws as before, store it in `memo[s]`, and return it.
4. Print `remember(n)`.

#### Why it is correct

It does the same calculation as Approach 1. The only difference is that a value which was computed before is read. When `memo[s]` is written, all calls it depends on have returned, so a stored value is always complete.

#### Dry run

n = 4. The state `?` means −1. Place 0 of the array is not used, because the first line of the method answers it.

| Moment | What happens | `memo[1..4]` |
|---|---|---|
| go down: 4 → 3 → 2 → 1 | the first choice is always d = 1, so nothing is known yet | `? ? ? ?` |
| finish sum 1 | asks sum 0, which is 1 | `1 ? ? ?` |
| finish sum 2 | 1 from sum 1, 1 from sum 0 | `1 2 ? ?` |
| finish sum 3 | 2 from sum 2, **1 read** for sum 1, 1 from sum 0 | `1 2 4 ?` |
| finish sum 4 | 4 from sum 3, **2 read** for sum 2, **1 read** for sum 1, 1 from sum 0 | `1 2 4 8` |

There are 11 calls instead of 16. It prints `8`. The difference looks small here. For n = 20 it is 106 calls instead of 935,680.

#### Java code

```java title="Approach 2: remember each sum (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] memo = new int[n + 1];
        Arrays.fill(memo, UNKNOWN);
        System.out.println(remember(n, memo));
    }

    /** The number of throw sequences with sum s, modulo MOD. Works out each sum once. */
    static int remember(int s, int[] memo) {
        if (s == 0) return 1;
        if (memo[s] != UNKNOWN) return memo[s];             // asked before
        int ways = 0;
        for (int d = 1; d <= 6 && d <= s; d++) {
            ways = (ways + remember(s - d, memo)) % MOD;
        }
        memo[s] = ways;
        return ways;
    }
}
```

#### Time complexity

**O(n).** The loop runs once for each sum from 1 to n, and has at most 6 steps. All calls come from these loops, plus the first call. I counted 5,986 calls for n = 1,000, and in general it is 6n − 14 for n ≥ 6. With n = 10^6 that would be about 6 · 10^6 calls, which is few.

#### Space complexity

**O(n)** for the array and **O(n) for the call stack**, and the stack is the problem. The first call asks for n − 1, which asks for n − 2, and so on down to 0. So n + 1 calls are open at the same time.

I tried it with JDK 17 and default settings on my computer. n = 15,000 worked. n = 20,000 worked in some runs and ended with a `StackOverflowError` in others. n = 25,000 always failed. The exact limit depends on the JVM and its settings. But 10^6 is so far above it that this program is not an answer for the largest inputs.

#### The bridge to the next approach

> "The number of steps is right, the depth is wrong. Look at the order in which `memo` was filled: 1, 2, 3, 4. The recursion goes all the way down first, and only on the way back does it compute something. I know this order in advance. So I don't need to go down at all. I start at the bottom and fill the array with a loop."

### Approach 3: Fill a table from small sums to large ones (recommended)

#### What I say out loud

> "`ways[s]` is the number of throw sequences with sum s. `ways[0]` is 1. Then for s from 1 to n, `ways[s]` is the sum of the six values before it. When I get to s, these values are all final, because they belong to smaller sums. The answer is `ways[n]`."

#### Intuition

A table that is filled in order, from the smallest state to the largest, is called **[[a11-tabulation|tabulation]]** or bottom-up dynamic programming. In the picture, the box for the new value collects the six values to its left.

```text
s          0    1    2    3    4    5    6    7    8
ways[s]    1    1    2    4    8   16   32    ?
                |____________________________|
                 1 + 2 + 4 + 8 + 16 + 32 = 63     ways[7]
```

Notice that the 1 at s = 0 is outside the bracket. It would need a throw of 7. Up to s = 6 the value doubles each time, because all smaller sums are used. At s = 7 the doubling breaks: 63, not 64.

To design such a table, I answer five questions. They are the same for every problem of this kind.

| Question | Answer here |
|---|---|
| What does one entry mean? | `ways[s]`: the number of throw sequences with sum s |
| Which choice comes last? | The last throw, 1 to 6 |
| How do I combine the choices? | Add, since they are separate groups |
| Which entries are known at the start? | `ways[0] = 1` |
| In which order do I fill it, and where is the answer? | s = 1, 2, …, n; the answer is `ways[n]` |

#### Algorithm

1. Make an array `ways` with the places 0 to n. Set `ways[0] = 1`.
2. For s from 1 to n, and for d from 1 to 6 while d ≤ s: add `ways[s - d]` to `ways[s]`, modulo 10^9 + 7.
3. Print `ways[n]`.

#### Why it is correct

**Invariant:** when the outer loop starts with s, all entries `ways[0]` to `ways[s - 1]` are correct (modulo 10^9 + 7).

- At the start, only `ways[0]` is needed, and it is 1 for the empty sequence.
- In the round for s, each sequence with sum s is counted in the group of its last throw d, and in no other group. The group for d has `ways[s - d]` sequences. This entry is correct, since s − d is smaller than s. So `ways[s]` is correct too.
- **The modulus:** the remainder of a sum does not change if I replace the summands by their remainders. So I may reduce at every step.

**The 20-second version to say to the interviewer:**

> "Every sequence with sum s ends with one throw d from 1 to 6, and what comes before has the sum s minus d. These six groups don't overlap and cover everything, so I add their counts. I go from small to large sums, so the six values are ready when I need them. One million sums times six is six million additions."

#### Dry run

n = 8, so that the limit of six values becomes visible.

| s | Values that are added | `ways[s]` | Comment |
|---|---|---|---|
| 0 | | 1 | the empty sequence |
| 1 | 1 | 1 | only d = 1 fits |
| 2 | 1 + 1 | 2 | |
| 3 | 2 + 1 + 1 | 4 | Example 1 |
| 4 | 4 + 2 + 1 + 1 | 8 | the table I made by hand |
| 5 | 8 + 4 + 2 + 1 + 1 | 16 | |
| 6 | 16 + 8 + 4 + 2 + 1 + 1 | 32 | all six throws fit for the first time |
| 7 | 32 + 16 + 8 + 4 + 2 + 1 | 63 | `ways[0]` is out of reach: Example 2 |
| 8 | 63 + 32 + 16 + 8 + 4 + 2 | 125 | `ways[1]` is out of reach too |

It prints `125`.

#### Java code

```java title="Approach 3: fill a table from small sums to large ones (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] ways = new int[n + 1];                        // ways[s] = throw sequences with sum s
        ways[0] = 1;                                        // the empty sequence
        for (int s = 1; s <= n; s++) {
            for (int d = 1; d <= 6 && d <= s; d++) {        // d = the last throw
                ways[s] = (ways[s] + ways[s - d]) % MOD;
            }
        }
        System.out.println(ways[n]);
    }
}
```

#### Time complexity

**O(n).** The outer loop runs n times, the inner one at most 6 times. With n = 10^6 that is about 6 · 10^6 additions and remainders. At a rough 10^8 simple steps per second, this is well below the limit of one second. With a dice of k faces it would be O(n · k).

#### Space complexity

**O(n)**: one `int` array with n + 1 places. For n = 10^6 that is about 4 MB, and 512 MB are allowed. There is no recursion.

#### The bridge to the next approach

> "Time is fine. What about memory? To compute `ways[s]` I read six values. Everything further back is never read again. So for one single answer, I could forget it. I need six places, not a million."

### Approach 4: Keep only the last six values

#### What I say out loud

> "I use an array with six places, and the value for sum s goes to place s modulo 6. The sums s − 6 and s share a place. That's perfect: s − 6 is the oldest value I need for s, and I don't need it any more afterwards. So I add up all six places, and then overwrite one."

#### Intuition

Such an array is called a **ring buffer**: the write position runs round in a circle. The rule for the new value gets very short: it is the sum of everything in the array.

```text
place          0     1     2     3     4     5
start          1     0     0     0     0     0     sum 0 has one way
after s = 5    1     1     2     4     8    16     the sums 0 to 5
after s = 6  [32]    1     2     4     8    16     sum 0 is gone
after s = 7   32   [63]    2     4     8    16     sum 1 is gone
```

Notice the zeros in the first row. They stand for the sums −5 to −1, which cannot be reached. So they are right: there are 0 ways. Because of them the condition `d <= s` is not needed any more.

#### Algorithm

1. Make an array `last` of six zeros. Set `last[0] = 1`.
2. For s from 1 to n: add up all six places modulo 10^9 + 7, and write the result to `last[s % 6]`.
3. Print `last[n % 6]`.

#### Why it is correct

**Invariant:** before the round for s, the six places hold the numbers of ways for the sums s − 6 to s − 1, in some order, with 0 for negative sums. Six sums in a row have six different remainders modulo 6, so no two of them share a place. The round adds all of them, which is the rule from Approach 3. Then it replaces s − 6 by s. This is the invariant for the next round.

The order in the array does not matter, because all six values are added.

#### Dry run

n = 8 again.

| s | Sum of all places | Written to place `s % 6` | `last` after |
|---|---|---|---|
| start | | | `1 0 0 0 0 0` |
| 1 | 1 | 1 | `1 1 0 0 0 0` |
| 2 | 2 | 2 | `1 1 2 0 0 0` |
| 3 | 4 | 3 | `1 1 2 4 0 0` |
| 4 | 8 | 4 | `1 1 2 4 8 0` |
| 5 | 16 | 5 | `1 1 2 4 8 16` |
| 6 | 32 | 0, over sum 0 | `32 1 2 4 8 16` |
| 7 | 63 | 1, over sum 1 | `32 63 2 4 8 16` |
| 8 | 125 | 2, over sum 2 | `32 63 125 4 8 16` |

It prints `last[8 % 6]`, which is `last[2]`: `125`.

#### Java code

```java title="Approach 4: keep only the last six values"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] last = new int[6];                            // last[s % 6] = ways for sum s
        last[0] = 1;                                        // sum 0; the other slots are "no way yet"
        for (int s = 1; s <= n; s++) {
            int sum = 0;
            for (int w : last) sum = (sum + w) % MOD;       // the six sums before s
            last[s % 6] = sum;                              // replaces the value of s - 6
        }
        System.out.println(last[n % 6]);
    }
}
```

#### Time complexity

**O(n)**, with exactly 6 additions for each of the n sums. It is the same amount of work as in Approach 3.

#### Space complexity

**O(1)**: six numbers, whatever n is. For a dice with k faces it is O(k).

## 5. Comparison table

n = the wanted sum. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every last throw | exponential in n | exponential in n, almost 2^n | O(n) call stack |
| 2. Remember each sum | O(n) | O(n) | O(n) array, calls n deep |
| 3. Fill a table from small to large | O(n) | O(n) | O(n) array |
| 4. Keep only the last six values | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every last throw | It is the definition of the problem in five lines | Hopeless from about n = 35 | To explain the idea, and as a reference for tests |
| 2. Remember each sum | Two more lines than Approach 1; no thought about the order | Overflows the call stack for large n | If n is a few thousand, or if only few states are needed |
| 3. Fill a table | Easy to write, print and check | Keeps values that are not needed any more | The answer in an interview |
| 4. Last six values | Constant memory | A little harder to explain; the old values are lost | If the interviewer asks for less memory |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with one sentence about the recursion, because it contains the idea. Then write the table directly.

**Is it optimal?** For this limit it is as good as it needs to be: six million steps. It is not the best possible in theory. With powers of a 6 × 6 matrix, the answer needs only about log₂ n matrix products. That matters for n up to 10^18, as in [[cses-throwing-dice|Throwing Dice]], not for 10^6.

**When another one is better in practice:** Approach 4, if memory is scarce. If the program had to answer many different n, Approach 3 is much better: fill the table once, and read each answer in O(1).

**Where to stop:** after offering Approach 4. Saving 4 MB of 512 MB is a nice detail, and not worth a mistake.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[s]` is the number of throw sequences with sum s. I write this down as a comment first, since every line depends on it."

> "The array needs n + 1 places, because I also need the sum 0."

> "`ways[0] = 1`: the empty sequence. It's what comes before a sequence with only one throw."

> "The outer loop goes over the sums, the inner one over the last throw. This order is important. With the loops the other way round I would count combinations without order."

> "`d <= s` stops the inner loop before the index gets negative."

> "I reduce after every addition. Both summands are below 10^9 + 7, so their sum is at most 2,000,000,012, which still fits in an `int`."

### Testing out loud

**A normal case, n = 4:** 1, then 1, 2, 4, and 4 + 2 + 1 + 1 = 8. It prints `8`. That matches my list. Correct.

**The smallest input, n = 1:** the array has two places. In the round s = 1, only d = 1 fits, and it adds `ways[0]` = 1. It prints `1`. Correct.

**n = 6:** all six throws fit, 16 + 8 + 4 + 2 + 1 + 1 = 32. It prints `32`. I can check this without the program. Write six ones in a row. In each of the five gaps I may cut or not cut, which gives 2^5 = 32 ordered sums, and no piece is longer than 6. Correct.

**n = 7:** the same trick gives 2^6 = 64, but one of them is a single 7, and a dice can't show that. 64 − 1 = 63. It prints `63`. Correct.

**n = 32:** the true count is 1,721,441,096. Minus 1,000,000,007 that is 721,441,089. The program prints `721441089`. Correct.

**The largest input, n = 1,000,000:** the program prints `874273980`. I can't check this by hand. Matrix powers in my tests give the same number.

**Official tests:** Approaches 2, 3 and 4 pass all 12 CSES tests stored with this site. The largest of these has n = 50. Approach 1 passes those with n ≤ 10, and is too slow for n = 40 and n = 50.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | The order counts, n up to 10^6, modulus |
| By hand | 4 min | n = 4 grouped by the last throw |
| Recursion | 5 min | Meaning of count(s), sum 0, repeated calls |
| Memory and table | 7 min | Why one number per sum, depth, order of filling |
| Code | 6 min | Two loops |
| Test | 5 min | n = 1, 4, 6, 7 |
| Less memory | 5 min | Six places, if asked |
| Challenges and follow-ups | 8 min | Loop order, overflow, large n |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "the last throw was d, so the rest has the sum s − d". The code is short after that.

**If you get stuck:**

1. List all sequences for n = 3 and n = 4 and group them by the last number. The rule is visible there.
2. If the depth of the recursion is the problem, print the order in which sums are stored. The loop follows from it.
3. If the results are too small, check whether you count 1 + 2 and 2 + 1 as one.

## 9. Interviewer challenges

### About the counting

#### What happens if you swap the two loops?

**What they are testing:** whether you know why this program counts ordered sequences.

**How to reason:** with the dice value outside, first all ones are used, then all twos, and so on. Which sequences can be built that way?

**What I say:** "Then I'd count sums without order. If the outer loop goes over d, a 2 can only be added after all ones, so 1 + 2 is counted, but 2 + 1 is not. For n = 3 I'd get 3 instead of 4, and for n = 4 I'd get 5 instead of 8. With the sum outside, every sum may end with any throw, so all orders are there."

**Nuance:** both versions are useful. [[cses-coin-combinations-i|Coin Combinations I]] asks for ordered ways, and [[cses-coin-combinations-ii|Coin Combinations II]] for ways without order. The loop order is the difference.

#### Why does the sum 0 have one way? You must throw at least once.

**What they are testing:** whether the base case is a reason or a habit.

**How to reason:** look at a sequence with one throw. What must be counted before it?

**What I say:** "`ways[0]` counts beginnings, not answers. A sequence with the single throw 3 is made of an empty beginning and a 3. There's exactly one empty beginning, so the value is 1. With 0, every entry would be a sum of zeros, and the program would print 0 for every n. The answer itself is never the empty sequence, because n is at least 1."

**Nuance:** in a problem that asks for a smallest number of throws, the same place would hold 0, since the empty sequence has zero throws. The base case depends on what the table means.

### About the numbers and the memory

#### Would it be enough to take the modulus once per sum, after adding the six values?

**What they are testing:** whether you check the size of intermediate results.

**How to reason:** six values, each up to 10^9 + 6. How large is the sum, and what fits in an `int`?

**What I say:** "With a `long`, yes. Six values below 10^9 + 7 stay below 6.1 · 10^9. With an `int`, no. The largest `int` is about 2.1 · 10^9. I tried it: the first wrong value is at n = 33, where the program prints −880346272 instead of 414621003. All smaller inputs are right, so small tests don't show the mistake."

**Nuance:** reducing after each addition needs more remainder operations, but no `long`. For six million of them both ways are fast.

#### Your recursion with memory is also O(n). Why not use it?

**What they are testing:** whether you think of the call stack.

**How to reason:** how many calls are open at the same time for n = 10^6?

**What I say:** "All of them, one million. The first choice is always d = 1, so it goes down one by one. On my machine, it stopped working around n = 20,000 with a `StackOverflowError`. The table does the same additions without a call stack."

**Nuance:** memoization has its own strength. It works out only the states that are really asked for. Here every sum is needed, so there is nothing to save.

## 10. Follow-up questions the interviewer might ask

**"What if n is up to 10^18?"**
Six values determine the next one by a fixed rule, so one step is a multiplication by a 6 × 6 matrix. Its n-th power is found by repeated squaring, with about log₂ n ≈ 60 squarings. O(6³ · log n) time, O(6²) space. That is [[cses-throwing-dice|Throwing Dice]]; the smaller 3 × 3 version is explained in [[nc-n-th-tribonacci-number|N-th Tribonacci Number]].

**"What if the dice has k faces, and k is large?"**
The rule needs the sum of the last k values. Keep this sum in a variable: add the newest value, subtract the one that falls out of the window. Then each step is O(1). In total O(n) time and O(n) space. The subtraction can give a negative remainder in Java, so add 10^9 + 7 before taking the remainder.

**"Count the sequences with exactly t throws."**
Now the number of throws matters too, so it belongs to the state: `ways[t][s]` is the sum of `ways[t - 1][s - d]`. O(t · n · 6) time, and O(n) space if only the previous row is kept.

**"What is the probability that the running sum hits n at some point?"**
Replace each count by a probability: `p[s]` is the sum of `p[s - d] / 6`, with `p[0] = 1`. O(n) time. Sequences with different lengths have different probabilities, so dividing the count by some power of 6 would be wrong.

**"Print one of the sequences, chosen at random with equal chance."**
Fill the table with exact numbers. Then go backwards from n: choose the last throw d with the probability `ways[s - d] / ways[s]`, and continue with s − d. The remainders modulo 10^9 + 7 are not enough for that, so for large n it needs big integers. The walk back has at most n steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting without order.** The title says "combinations", but the example counts 1 + 2 and 2 + 1. With swapped loops, n = 3 gives `3` instead of `4` (verified).
- **Trusting the pattern 2^(n − 1).** It holds up to n = 6 and breaks at n = 7: 63, not 64. A formula found on small cases needs a reason.
- **Putting too much into the state.** The throws made so far, or their number, are not needed for this question. A second index makes the table larger without changing the answer.
- **Setting the entry for sum 0 to 0.** Then the program prints `0` for every n (verified for n = 3).

### Implementation mistakes

> [!MISTAKE] Adding six reduced values in an `int`
> `sum += ways[s - d]` for all six values, and `% MOD` at the end of the round, is right up to n = 32. For n = 33 the sum overflows and the program prints −880346272 (verified). Reduce after each addition, or use a `long`.

- **Forgetting `d <= s`.** For n = 3 the program stops with an `ArrayIndexOutOfBoundsException` for index −1 (verified).
- **An array with n places.** Then `ways[n]` does not exist. The sums 0 to n are n + 1 values.
- **Writing `d < 6`.** All results up to n = 5 are right, and n = 6 gives `31` instead of `32` (verified).
- **Recursion for n = 10^6.** With or without memory, the depth is n.

## 12. Pattern recognition

**The pattern:** one-dimensional dynamic programming for counting. One number per state, and each state is the sum of a few smaller ones. The lesson [[a11-1d-dp|1D Dynamic Programming]] shows more of its forms.

**Signals in the problem statement:**

- "Count the number of ways", often with "modulo 10^9 + 7".
- A total is built up from a small, fixed set of steps.
- The last step can be separated, and what remains is the same question with a smaller number.
- The limit is around 10^6: a loop with a few steps per value fits, but nothing that goes through all solutions.

**Related problems in this list:**

- [[nc-climbing-stairs|Climbing Stairs]]: the same counting with only two possible steps, without a modulus.
- [[cses-coin-combinations-i|Coin Combinations I]]: any set of coins instead of 1 to 6.
- [[cses-coin-combinations-ii|Coin Combinations II]]: the order does not count, so the loops are swapped.
- [[cses-minimizing-coins|Minimizing Coins]]: the smallest number of steps instead of the number of ways.
- [[cses-throwing-dice|Throwing Dice]]: this problem with n up to 10^18.

**Takeaway:** ask what the last step was. If the rest is the same question with a smaller number, one table is enough.

## 13. 60-second revision card

**Key insight:** group the sequences by their last throw d. Each group is as large as the count for the sum s − d.

**Invariant:** when s is worked out, the entries for all smaller sums are final.

**Complexity:** O(n) time with 6 steps per sum. O(n) space, or O(1) with six places.

**Code skeleton:**

```java title="Dice Combinations with a table"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] ways = new int[n + 1];
        ways[0] = 1;
        for (int s = 1; s <= n; s++) {
            for (int d = 1; d <= 6 && d <= s; d++) {
                ways[s] = (ways[s] + ways[s - d]) % 1_000_000_007;
            }
        }
        System.out.println(ways[n]);
    }
}
```

**Main traps:**

- `ways[0] = 1`.
- Sums outside, throws inside.
- Reduce after each addition, or use `long`.
- No recursion for 10^6.

**What to say in one breath:** "The last throw is 1 to 6, and the rest is the same question for a smaller sum. So the number of ways for s is the sum of the six values before it, with one way for sum 0. I fill a table from 1 to n, modulo 10^9 + 7. That's six million steps, and if you want, six places of memory are enough."
