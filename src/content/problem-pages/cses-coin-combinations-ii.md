---
problemId: cses-coin-combinations-ii
title: Coin Combinations II
source: cses
sourceUrl: https://cses.fi/problemset/task/1636
difficulty: medium
patterns: [dp, knapsack, unbounded-knapsack, counting, 2d-dp]
relatedLessons: [a11-knapsack, a11-2d-dp, a11-tabulation, a11-1d-dp, a9-combinations]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are n kinds of coins with different positive values, and any number of each kind. In how many ways can you choose coins with the sum x? Two choices are the same if they use the same number of coins of each kind. So 2 + 5 and 5 + 2 are one way. Print the number of ways modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3 9` and then `2 3 5`
- Output: `3`
- Why: the three ways are 2 + 2 + 5, 3 + 3 + 3 and 2 + 2 + 2 + 3.

**Example 2** (an extra example)

- Input: `3 5` and then `5 3 2`
- Output: `2`
- Why: a single 5, or 2 + 3. The order in which the input lists the coins makes no difference.

**A remark about the statement.** The CSES text asks for "distinct ordered ways". Read alone, this could mean that the order counts. The example settles it: 2 + 2 + 5 appears once, and 2 + 5 + 2 does not appear. A good way to understand the phrase is that each way is written down in sorted order.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100, and 1 ≤ x ≤ 10^6.
- The coin values are distinct integers from 1 to 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The question is how to count each choice exactly once, without writing down the choices and comparing them.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all ways for the coins 2, 3, 5 and x = 9. Did you write some way twice? What rule helps you to avoid it?
3. Count the ways for x = 0 to 9 with the coin 2 only. Then allow the 3 as well, and update your numbers.
4. Write a solution, and count its steps for 100 coins and x = 1,000,000.
5. Test it with the coins in a different order. The result must not change.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Agree on a fixed order for the kinds of coins. First decide everything about the first kind, then about the second, and never go back.

> [!HINT] Hint 2: the kind of tool you need
> Keep an array with the number of ways for each sum, using only the kinds you have handled so far. Then find out how the array changes when one more kind is allowed.

> [!HINT] Hint 3: almost the whole plan
> Start with one way for the sum 0 and no way for any other sum. For each kind c, go through the sums s from c up to x, and add the entry for s − c to the entry for s. Reduce modulo 10^9 + 7. After the last kind, the entry for x is the answer.

**Check yourself before revealing the walkthrough**

- [ ] `2 3 5` with x = 9 gives 3, not 8
- [ ] `5 3 2` gives the same result as `2 3 5`
- [ ] `1 2` with x = 123,123 gives 61562, and I can explain this number
- [ ] I can say what an entry means in the middle of the program
- [ ] I can say why the sums go upwards

## 3. Interview script: understand the problem (≈3 min)

**Me:** The statement says "distinct ordered ways". Does the order of the coins count?

**Interviewer:** What would you conclude from the example?

**Me:** For x = 9 it lists only three ways. If the order counted, 2 + 5 + 2 would be there too, and the answer would be 8. So the order does not count. A way is defined by how many coins of each kind I take.

**Interviewer:** Correct. How is this different from the first version of the problem?

**Me:** In [[cses-coin-combinations-i|Coin Combinations I]] I count sequences. There I can say "the last coin is c" and split all ways by it. Here a way has no last coin, because it has no order. That's the difficulty. Let me list the ways for 9 in a table instead.

```text
number of coins     2s   3s   5s        sum
way 1                2    0    1        4 + 0 + 5 = 9
way 2                3    1    0        6 + 3 + 0 = 9
way 3                0    3    0        0 + 9 + 0 = 9
```

**Me:** Written like this, a way is a row of numbers, one per kind. Two different rows are two different ways. So I can decide column by column: how many 2s, then how many 3s, then how many 5s.

**Interviewer:** And if I give you the coins in another order?

**Me:** Then the columns change places, but the number of rows stays the same.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ x ≤ 10^6, 1 ≤ n ≤ 100 | Kinds times sums is 10^8. That is the budget for one second. An extra loop over the number of coins does not fit. |
| Memory limit 512 MB | A table with one row per kind would have 101 · 10^6 `int` entries, about 404 MB. I should keep fewer rows. |
| 1 ≤ c ≤ 10^6 | A coin can be larger than x. Then its loop does nothing. |
| The values are distinct | Two equal values would count as two kinds and give extra ways. This can't happen here. |
| Print the count modulo 10^9 + 7 | I reduce after each addition. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The order does not count | A way is a list of amounts, one for each kind. I go through the kinds one after the other. |
| Any number of each kind | From a sum that already contains c, I may add c again. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If there is no way, I print 0 | The statement gives no special text for this case. |
| The input may be unsorted | My method doesn't need sorted coins. |

### Edge cases I will keep in mind

- No way exists: `4 6` with x = 9, answer 0.
- Every coin is larger than x: the coin 1,000,000 with x = 1, answer 0.
- A coin equal to x: `1 1000000` with x = 1,000,000, answer 2.
- The coins in another order: `5 3 2` with x = 9, answer 3.
- A result that can be checked by a formula: `1 2` with x = 123,123.
- 100 small coins with x = 1,000,000: the largest amount of work.

## 4. Think out loud: from first idea to best solution

> "A way has no last coin, so I give it an order myself: I go through the kinds one by one. For each kind I decide whether to take one more coin or to finish with this kind. As a recursion that's right, but slow. Then I build the numbers kind by kind, for all sums at once. The first version adds up over the number of copies, which is too slow. Then I see that this long sum is almost the same as one I've already computed. At the end, one array is enough."

The general idea, to store the answers of smaller questions, is **dynamic programming**. [[cses-dice-combinations|Dice Combinations]] explains it from the start. The new part here is that a smaller question has *two* parts: which kinds are allowed, and which sum is left.

### Approach 1: Go through the kinds one by one (too slow)

#### What I say out loud

> "count(k, s) is the number of ways to pay s with only the first k kinds. I look at kind number k, with the value c. Either I take no more coin of this kind. Then k − 1 kinds are left for the sum s. Or I take one coin of it. Then the sum is s − c, and I may still use all k kinds. If s is 0, that's one finished way. If money is left but no kind, that's no way."

#### Intuition

This is the whole search for the coins 2, 3, 5 and the sum 5. An arrow "done" means that this kind is finished.

```mermaid title="All calls of count(3, 5): first the 5s, then the 3s, then the 2s"
flowchart TD
    A["3 kinds, sum 5: 2"] -->|"done with 5"| B["2 kinds, sum 5: 1"]
    A -->|"take 5"| C["3 kinds, sum 0: 1 way"]
    B -->|"done with 3"| D["1 kind, sum 5: 0"]
    B -->|"take 3"| E["2 kinds, sum 2: 1"]
    D -->|"done with 2"| F["0 kinds, sum 5: 0"]
    D -->|"take 2"| G["1 kind, sum 3: 0"]
    G -->|"done with 2"| H["0 kinds, sum 3: 0"]
    G -->|"take 2"| I["1 kind, sum 1: 0"]
    I -->|"done with 2"| J["0 kinds, sum 1: 0"]
    E -->|"done with 3"| K["1 kind, sum 2: 1"]
    K -->|"done with 2"| L["0 kinds, sum 2: 0"]
    K -->|"take 2"| M["1 kind, sum 0: 1 way"]
```

Notice the way 3 + 2: it is found by "take 3", "done with 3", "take 2". The other order, a 2 before a 3, is impossible. After "done with 3" there is no arrow back to the 3s. This is what makes every way appear once.

#### Algorithm

1. `count(k, s)`: if s is 0, return 1. If k is 0, return 0.
2. Start with `count(k - 1, s)`: no more coin of kind k.
3. If the coin c of kind k fits, add `count(k, s - c)`: one more coin of kind k.
4. Print `count(n, x)`.

#### Why it is correct

- **The two cases cover everything:** a way for s uses kind k at least once, or it doesn't use it.
- **They don't overlap,** for the same reason.
- **Taking a coin away is safe:** the ways for s that use kind k at least once correspond one to one to the ways for s − c with the same k kinds. Remove one coin c, or add it back.
- **The two ends are right:** if s is 0, the way is finished, and taking nothing more is the only choice. If money is left but no kind, there is no way.
- **It ends:** each call has a smaller k or a smaller s.

#### Dry run

Coins 2, 3, 5 and x = 9. The table follows the branches that lead to a way.

| Way | Decisions |
|---|---|
| 2 + 2 + 5 | take 5, done with 5, done with 3, take 2, take 2 |
| 3 + 3 + 3 | done with 5, take 3, take 3, take 3 |
| 2 + 2 + 2 + 3 | done with 5, take 3, done with 3, take 2, take 2, take 2 |

In the first call, `count(2, 9)` returns 2 after 25 calls, and `count(3, 4)` returns 1 after 10 calls. With the first call itself there are 36 calls. The program prints `3`.

#### Java code

```java title="Approach 1: go through the kinds one by one (only for small sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        System.out.println(count(n, x, coins));
    }

    /** Ways to pay s with the first k kinds of coins, without order, modulo MOD. */
    static int count(int k, int s, int[] coins) {
        if (s == 0) return 1;                               // paid: take nothing more
        if (k == 0) return 0;                               // money left, but no kind left
        int c = coins[k - 1];
        int ways = count(k - 1, s, coins);                  // no coin of kind k (any more)
        if (c <= s) ways = (ways + count(k, s - c, coins)) % MOD;   // one more coin of kind k
        return ways;
    }
}
```

#### Time complexity

**The number of calls grows at least as fast as the number of ways,** and this grows quickly with more kinds. For the coins 1 to 10, I counted 998,331 calls for x = 50 and 164,464,475 calls for x = 100. For the coins 1 to 20 and x = 80 it was 177,724,503. With 100 kinds and x = 10^6 there is no hope.

#### Space complexity

**O(n + x)** for the call stack: at most x coins are taken and n kinds are finished on one branch. So for x = 10^6 with small coins, the stack overflows before the time matters.

#### The bridge to the next approach

> "Different branches ask the same question again: how many ways for the sum s with the first k kinds? There are only 101 · 10^6 such questions. I could store the answers in the recursion, but it can be a million calls deep. So I use loops. First all sums with no kind, then all sums with one kind, and so on. Each kind turns one row of numbers into the next row."

### Approach 2: One row per kind, trying every number of copies (too slow)

#### What I say out loud

> "`old[s]` is the number of ways for the sum s with the kinds I've handled so far. Now I allow a new kind c. For each sum s, I decide how many coins of c I take: none, one, two, and so on. The rest must be paid with the old kinds. So the new entry is old[s] + old[s − c] + old[s − 2c] + …, as long as the index isn't negative."

#### Intuition

Without any coin, only the sum 0 can be paid, in one way. Here is how the row for the coins 2 and 3 comes from the row for the coin 2:

```text
s                 0   1   2   3   4   5   6   7   8   9
old (only 2)      1   0   1   0   1   0   1   0   1   0
                  ^           ^           ^           ^
                  three 3s    two 3s      one 3       no 3

now[9] = old[9] + old[6] + old[3] + old[0] = 0 + 1 + 0 + 1 = 2
```

Notice what the two ones mean. `old[6]` is 2 + 2 + 2, with one 3 added. `old[0]` is the empty payment, with three 3s added.

I keep only two rows. The complete table with one row per kind would need about 404 MB for the largest input.

#### Algorithm

1. Start with the row for no kinds: 1 for the sum 0, and 0 everywhere else.
2. For each kind c, call the present row `old` and make a new row `now`. For each s, add up `old[s]`, `old[s - c]`, `old[s - 2c]`, …, take the remainder, and store it in `now[s]`.
3. `now` replaces the row. After the last kind, print its entry for x.

#### Why it is correct

**Invariant:** after handling some kinds, the entry for s in the row is the number of ways for s with exactly these kinds allowed.

Every way with the new kind has a fixed number j of coins c. The other coins form a way for s − j · c with the old kinds. Different j give different ways, and all possible j are tried. So the sum is right.

#### Dry run

Coins 2, 3, 5 and x = 9. This is the step of the kind 3, with the old row 1 0 1 0 1 0 1 0 1 0.

| s | Values added | `now[s]` | Ways |
|---|---|---|---|
| 0 | `old[0]` = 1 | 1 | empty |
| 1 | `old[1]` = 0 | 0 | |
| 2 | `old[2]` = 1 | 1 | 2 |
| 3 | `old[3]` = 0, `old[0]` = 1 | 1 | 3 |
| 4 | `old[4]` = 1, `old[1]` = 0 | 1 | 2 + 2 |
| 5 | `old[5]` = 0, `old[2]` = 1 | 1 | 2 + 3 |
| 6 | `old[6]` = 1, `old[3]` = 0, `old[0]` = 1 | 2 | 2 + 2 + 2, 3 + 3 |
| 7 | `old[7]` = 0, `old[4]` = 1, `old[1]` = 0 | 1 | 2 + 2 + 3 |
| 8 | `old[8]` = 1, `old[5]` = 0, `old[2]` = 1 | 2 | 2 + 2 + 2 + 2, 2 + 3 + 3 |
| 9 | `old[9]` = 0, `old[6]` = 1, `old[3]` = 0, `old[0]` = 1 | 2 | 2 + 2 + 2 + 3, 3 + 3 + 3 |

In the step of the kind 5, `now[9]` is `old[9]` + `old[4]` = 2 + 1 = 3. The program prints `3`.

#### Java code

```java title="Approach 2: one row per kind, trying every number of copies (only for small sums)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] ways = new int[x + 1];                        // no kinds yet
        ways[0] = 1;
        for (int c : coins) ways = everyNumberOfCopies(ways, c);
        System.out.println(ways[x]);
    }

    /** From the ways without coin c to the ways with it: 0, 1, 2, ... coins of value c. */
    static int[] everyNumberOfCopies(int[] old, int c) {
        int[] now = new int[old.length];
        for (int s = 0; s < old.length; s++) {
            long sum = 0;
            for (int rest = s; rest >= 0; rest -= c) sum += old[rest];
            now[s] = (int) (sum % MOD);
        }
        return now;
    }
}
```

#### Time complexity

**O(x² / c) for a kind c**, because each of the x sums adds up about s / c values. In total that is about x² / 2 times the sum of 1 / c over all kinds.

For the coins 1 to 100, I counted 259,921,192 additions for x = 10,000. For x = 10^6 the formula gives about 2.6 · 10^12. At a rough 10^8 simple steps per second, that is about seven hours.

#### Space complexity

**O(x)**: two rows of x + 1 `int` values. The program makes a new row for every kind, and the old ones can be cleaned up by the garbage collector.

#### The bridge to the next approach

> "Let me write two of these long sums below each other, for c = 3.
>
> now[9] = old[9] + old[6] + old[3] + old[0]
>
> now[6] = old[6] + old[3] + old[0]
>
> The second one is the first one without old[9]. And I've computed now[6] before now[9]. So I don't need the long sum at all: now[9] = old[9] + now[6]."

### Approach 3: Two rows, and one more coin

#### What I say out loud

> "The new entry has two parts. Either no coin c is used: that's `old[s]`. Or at least one coin c is used. I take one away, and what's left is any way for s − c in which c is still allowed: that's `now[s - c]`. Two reads instead of a long sum."

#### Intuition

This is the same split as in the recursion of Approach 1: done with this kind, or take one more. The picture shows where the two values come from.

```text
kind 3, s = 9

s                 0   1   2   3   4   5   6   7   8   9
old (only 2)      1   0   1   0   1   0   1   0   1   0
                                                      |  no 3 at all
now (2 and 3)     1   0   1   1   1   1   2   1   2   ?
                                          |___________|  one more 3
now[9] = old[9] + now[6] = 0 + 2 = 2
```

Notice that the second value comes from the *new* row. The ways in `now[6]` may contain 3s already, and I add one more. If I read `old[6]` instead, I would allow the kind 3 only once.

#### Algorithm

1. `old` is the row for no kinds.
2. For each kind c, and for s from 0 to x: set `now[s]` to `old[s]`. If c ≤ s, add `now[s - c]`, modulo 10^9 + 7.
3. `now` becomes `old`. At the end, print `old[x]`.

#### Why it is correct

The invariant is the same as before. For the new kind, the ways for s are split into two groups that do not overlap: those without c, and those with at least one c. The first group has `old[s]` members. Removing one coin c turns the second group into all ways for s − c with the new set of kinds, one to one. That is `now[s - c]`, which is ready, because the loop goes from small to large sums.

#### Dry run

Coins 2, 3, 5 and x = 9. These are the complete rows.

| Row after | 0 | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 |
|---|---|---|---|---|---|---|---|---|---|---|
| no kind | 1 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |
| kind 2 | 1 | 0 | 1 | 0 | 1 | 0 | 1 | 0 | 1 | 0 |
| kind 3 | 1 | 0 | 1 | 1 | 1 | 1 | 2 | 1 | 2 | 2 |
| kind 5 | 1 | 0 | 1 | 1 | 1 | 2 | 2 | 2 | 3 | 3 |

The last entry is 2 from above plus 1 from `now[4]`. The program prints `3`.

#### Java code

```java title="Approach 3: two rows, and one more coin"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] old = new int[x + 1];                         // no kinds yet
        old[0] = 1;
        for (int c : coins) {
            int[] now = new int[x + 1];                     // the same kinds, and c as well
            for (int s = 0; s <= x; s++) {
                now[s] = old[s];                            // no coin c
                if (c <= s) now[s] = (now[s] + now[s - c]) % MOD;   // at least one coin c
            }
            old = now;
        }
        System.out.println(old[x]);
    }
}
```

#### Time complexity

**O(n · x)**: at most 100 · 10^6 = 10^8 rounds with a constant amount of work.

#### Space complexity

**O(x)**: two rows, about 8 MB at any time for x = 10^6. But the program creates 100 rows of 4 MB one after the other, which gives the garbage collector some work.

#### The bridge to the next approach

> "`now[s]` starts as a copy of `old[s]`. After that, the old value is never used again: larger sums read only from the new row. So I can write the new value into the same place. Before the update the place holds the old value, after the update the new one. One array is enough."

### Approach 4: One row, kinds outside and sums upwards (recommended)

#### What I say out loud

> "One array `ways`. For each kind c, I go through the sums from c up to x and add `ways[s - c]` to `ways[s]`. At this moment, `ways[s]` still has the value without c, and `ways[s - c]` already has the value with c. These are exactly the two numbers I need."

#### Intuition

Here is the array in the middle of the step for the kind 3. The loop has reached s = 6.

```text
s            0   1   2   3   4   5 | 6   7   8   9
ways         1   0   1   1   1   1 | 1   0   1   0
             new: 2 and 3 allowed  | old: only 2 allowed

ways[6] = ways[6] + ways[3] = 1 + 1 = 2
          old       new
```

Notice the border. Everything to its left is new, everything to its right is old. The loop direction decides what `ways[s - c]` means: upwards it is new, so c can be used again. Downwards it would be old, and every kind could be used at most once.

Now compare the loops with the ones of [[cses-coin-combinations-i|Coin Combinations I]]:

```text
kinds outside, sums inside      2 + 3 yes, 3 + 2 no       without order
sums outside, kinds inside      2 + 3 yes, 3 + 2 yes      with order

for 2 3 5, sums 0 to 9:
without order       1  0  1  1  1  2  2  2  3  3
with order          1  0  1  1  1  3  2  5  6  8
```

When the kinds are outside, the program finishes with the 2s before it starts with the 3s. It is the same promise as "never go back" in Approach 1.

#### Algorithm

1. Fill `ways` with zeros, and set `ways[0] = 1`.
2. For each kind c, and for s from c up to x: set `ways[s]` to `(ways[s] + ways[s - c]) % MOD`.
3. Print `ways[x]`.

#### Why it is correct

**Invariant:** in the step for kind c, when the inner loop reaches s, all entries below s count the ways with c allowed, and all entries from s on count the ways without c.

- This is true at the start of the step, for s = c: a sum below c can't contain the coin c, so its old value is also its new value.
- The update adds the ways without c and the ways with at least one c. So `ways[s]` becomes the new value, and the border moves one place to the right.
- At the end of the step, all entries are new. After the last kind, every kind is allowed.

**The 20-second version to say to the interviewer:**

> "I allow the kinds one after the other. When kind c is added, a payment for s either has no c, that's the old entry, or it has at least one c. Then I remove one, and that's the new entry for s minus c. Because a finished kind never comes back, each set of coins is counted once. That's n times x steps and one array."

#### Dry run

Coins 2, 3, 5 and x = 9. The table shows the changes only.

| Kind c | s | Old `ways[s]` | `ways[s - c]` | New `ways[s]` |
|---|---|---|---|---|
| 2 | 2, 4, 6, 8 | 0 | 1 | 1 |
| 2 | 3, 5, 7, 9 | 0 | 0 | 0 |
| 3 | 3 | 0 | `ways[0]` = 1 | 1 |
| 3 | 4 | 1 | `ways[1]` = 0 | 1 |
| 3 | 5 | 0 | `ways[2]` = 1 | 1 |
| 3 | 6 | 1 | `ways[3]` = 1 | 2 |
| 3 | 7 | 0 | `ways[4]` = 1 | 1 |
| 3 | 8 | 1 | `ways[5]` = 1 | 2 |
| 3 | 9 | 0 | `ways[6]` = 2 | 2 |
| 5 | 5 | 1 | `ways[0]` = 1 | 2 |
| 5 | 6 | 2 | `ways[1]` = 0 | 2 |
| 5 | 7 | 1 | `ways[2]` = 1 | 2 |
| 5 | 8 | 2 | `ways[3]` = 1 | 3 |
| 5 | 9 | 2 | `ways[4]` = 1 | 3 |

The program prints `3`.

#### Java code

```java title="Approach 4: one row, kinds outside and sums upwards (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int x = Integer.parseInt(st.nextToken());
        int[] coins = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) coins[i] = Integer.parseInt(st.nextToken());

        int[] ways = new int[x + 1];                        // with the kinds used so far
        ways[0] = 1;                                        // the empty payment
        for (int c : coins) {                               // kinds outside: the order does not count
            for (int s = c; s <= x; s++) {                  // upwards: c may be used again
                ways[s] = (ways[s] + ways[s - c]) % MOD;    // the sum stays below 2 * MOD
            }
        }
        System.out.println(ways[x]);
    }
}
```

#### Time complexity

**O(n · x)**, more exactly the sum of x − c + 1 over all kinds c ≤ x. That is at most about 10^8 rounds. Each round has two reads, an addition, a remainder and a write.

I measured whole programs on my laptop (Apple M2 Pro, JDK 17), with 100 coins and x = 10^6, for coins up to 100, up to 10,000 and up to 10^6:

| Inner step | up to 100 | up to 10,000 | up to 10^6 |
|---|---|---|---|
| `% MOD`, two rows (Approach 3) | 0.16 s | 0.15 s | 0.13 s |
| `% MOD`, one row (Approach 4) | 0.12 s | 0.12 s | 0.06 s |
| `sum >= MOD ? sum - MOD : sum` | 0.42 s | 0.37 s | 0.05 s |

The last line surprised me. It is often recommended to replace the remainder by a subtraction. Here it was more than three times slower for the first two inputs. A likely reason: the entries behave like random numbers, so the comparison is true about half of the time without a pattern, and the processor often guesses wrong which way the program goes. For the third input most entries are small, and the guess is almost always right. A subtraction without a branch, done with a bit mask, took 0.10 to 0.11 seconds for the first two inputs, which fits this explanation. These numbers are from one machine. The lesson is to measure before believing such advice.

The memory access is friendly in this problem: the inner loop reads two places that move through the array side by side.

#### Space complexity

**O(x)**: one array of 10^6 + 1 `int` values, about 4 MB.

## 5. Comparison table

n = the number of kinds, x = the wanted sum, c = the value of a kind. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Kinds one by one, recursive | at least the number of ways | at least the number of ways | O(n + x) call stack |
| 2. Every number of copies | O(x² · sum of 1/c) | O(x² · sum of 1/c) | O(x), two rows |
| 3. Two rows, one more coin | O(n · x) | O(n · x) | O(x), two rows |
| 4. One row, sums upwards | O(n · x) | O(n · x) | O(x), one row |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Kinds one by one, recursive | Shows why nothing is counted twice; can list the ways | Exponential for many kinds | For small sums, or if the ways must be printed |
| 2. Every number of copies | Easy to believe; works for a limited number of copies too | Too slow here | If each kind has a small limit |
| 3. Two rows | Old and new are separate, so the reason is visible | Twice the memory | To derive Approach 4, or while debugging it |
| 4. One row | Three lines, fast, little memory | The direction of the loop carries a hidden meaning | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Draw the two rows of Approach 3 first, because they are the reason for the short loop. Without them, "coins outside" is only a rule learned by heart.

**Is it optimal?** For these limits it is good enough: about 10^8 cheap steps. In theory, the same numbers can be found faster with power series. That is not expected in an interview.

**When another one is better in practice:** Approach 1, if the ways themselves are wanted and there are few of them.

**Where to stop:** after Approach 4. Do not replace the remainder by hand-made tricks unless a measurement shows that you need it.

## 7. Interview script: code it and test it

### What I say while coding

> "`ways[s]` is the number of ways for s with the kinds handled so far. The words 'so far' are important."

> "`ways[0] = 1`: with no kinds at all, the sum 0 can be paid in one way, by taking nothing."

> "The kinds are the outer loop. This is what makes the order irrelevant."

> "The inner loop starts at c, because smaller sums can't contain the coin c. It goes upwards, so that c can be used again."

> "Both entries are below 10^9 + 7, so their sum is at most 2,000,000,012. This fits in an `int`, whose limit is 2,147,483,647."

### Testing out loud

**A normal case, `2 3 5` with x = 9:** the rows end with 0, 2 and 3 at the place 9. It prints `3`. Correct.

**Another order, `5 3 2` with x = 9:** the place 9 holds 0 after the 5, 1 after the 3, and 3 after the 2. The numbers in between are different, the final number is the same. It prints `3`. Correct.

**No way exists, `4 6` with x = 9:** only even sums ever get a value. It prints `0`. Correct.

**The coin is too large, 1,000,000 with x = 1:** the inner loop doesn't run. It prints `0`. Correct.

**A coin equal to x, `1 1000000` with x = 1,000,000:** the coin 1 gives one way for every sum. The large coin runs for a single s, and adds `ways[0]` = 1. It prints `2`. Correct.

**A check by formula, `1 2` with x = 123,123:** I choose the number of 2s, from 0 to 61,561. The rest are 1s. That's 61,562 ways. It prints `61562`. Correct.

**The largest amount of work, the coins 1 to 100 with x = 1,000,000:** the program prints `869167734`, the expected output of an official test.

**Official tests:** Approaches 3 and 4 pass all 12 CSES tests stored with this site. Approach 2 passes the five with small sums or few steps, and is too slow for the others. Approach 1 passes three.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | The word "ordered" and the example |
| By hand | 4 min | Ways as rows of amounts |
| Recursion | 5 min | Kinds in a fixed order, take or finish |
| Rows | 9 min | Copies, then the step to `now[s - c]` |
| Code | 5 min | One array, two loops |
| Test | 5 min | 9, another order, a formula |
| Comparison with version I | 4 min | What each loop order counts |
| Challenges and follow-ups | 7 min | Direction, limited copies |
| Reserve | 2 min | |

**Where the time should go:** into the meaning of an entry in the middle of the program.

**If you get stuck:**

1. Fill the row for the coin 2 alone. Then ask what the coin 3 changes.
2. If you get 8 instead of 3, your loops are in the other order.
3. If you get results that are too small, check the direction of the inner loop.

## 9. Interviewer challenges

### About the loops

#### Prove that each set of coins is counted exactly once.

**What they are testing:** whether you can argue, and not only remember the loop order.

**How to reason:** find one fixed path through the program for each set.

**What I say:** "Take a set, for example two 2s and one 5. Sort its coins by the order of the outer loop: 2, 2, 5. The program can build this list in one way: in the step of the 2s it goes from 0 to 2 and from 2 to 4, and in the step of the 5s from 4 to 9. No other list of the same coins can be built, because it would need a coin of a kind that's already finished. So there's one list per set."

**Nuance:** "sorted" means sorted by the position in the input, not by value. That's why unsorted input is no problem.

#### What happens if the inner loop goes downwards?

**What they are testing:** the difference between unlimited and single coins.

**How to reason:** when s is handled, has `ways[s - c]` been updated in this step?

**What I say:** "Downwards, `ways[s - c]` is still the old value, without c. So at most one coin of each kind is used. For the example I'd get 0: no choice of single coins from 2, 3 and 5 gives 9. For the sum 8 I'd get 1, for 3 + 5."

**Nuance:** this is not an error in general. It is the right loop for items that exist only once, as in [[cses-book-shop|Book Shop]].

### About the numbers

#### Would two coins of the same value break your solution?

**What they are testing:** what the guarantee "distinct" is good for.

**How to reason:** run the outer loop twice with the same value.

**What I say:** "They would count as two different kinds, like a red and a blue coin of value 2. For the coins 2 and 2 with the sum 4, the program gives 3: two red, two blue, one of each. If they should be the same kind, I'd remove duplicates first. The statement promises distinct values, so I don't need to."

**Nuance:** for the smallest number of coins, duplicates do no harm. For counting they do.

#### Could you compute this with the recursion and a memory?

**What they are testing:** whether you see the size of the state and the depth.

**How to reason:** the state is a pair. How many pairs are there, and how deep does the recursion go?

**What I say:** "There are 100 kinds times a million sums, so 10^8 stored numbers, about 400 MB as `int`. And with a coin of value 1 the recursion is a million calls deep. The loops avoid both problems, because they need only one row at a time."

**Nuance:** with smaller limits it's a good solution. On LeetCode, the amount is at most 5,000: see [[nc-coin-change-ii|Coin Change II]].

## 10. Follow-up questions the interviewer might ask

**"The order of the coins counts."**
Swap the loops: sums outside, coins inside. O(n · x) time, O(x) space. That is [[cses-coin-combinations-i|Coin Combinations I]].

**"There are only m coins of each kind."**
Use two rows. With one more coin, at most m + 1 copies are reached, so I subtract the ways with exactly m + 1 copies: `now[s] = old[s] + now[s - c] - old[s - (m + 1) * c]`, where entries with a negative index are 0. O(n · x) time, O(x) space. After the subtraction, the remainder may be negative and needs a correction.

**"A kind of coin is taken out of circulation. Update the table."**
Undo its step. The step was "new = old + new[s − c]", going upwards. So `old[s]` is `ways[s] - ways[s - c]`, and I go **downwards**, so that `ways[s - c]` still has the value with c. O(x) time and no extra space. It works for any kind, not only for the one that was added last, because the order of the kinds makes no difference.

**"Count the ways with exactly k coins."**
The number of coins becomes a second index: `ways[j][s] += ways[j - 1][s - c]`, with the kinds outside and j and s upwards. O(n · k · x) time, O(k · x) space.

**"List all ways."**
Use Approach 1 and keep the chosen coins in a list. The time is at least the number of ways times their length, so this is only possible if there are few. [[nc-combination-sum|Combination Sum]] is this problem.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading "ordered" and stopping there.** The example shows three ways for 9, not eight. When a statement and its example seem to disagree, ask, or trust the example.
- **Swapping the loops.** With the sums outside, the program prints `8` instead of `3` (verified).
- **Dividing the count with order by something.** Each set has a different number of orders, so no single factor works.
- **Thinking that the coins must be sorted.** They only need *some* fixed order. The input order is one.

### Implementation mistakes

> [!MISTAKE] The inner loop goes downwards
> Then every kind can be used at most once. For the example the program prints `0` instead of `3` (verified). It is a small change that compiles and looks reasonable.

- **Reading the old row in Approach 3.** `old[s] + old[s - c]` has the same effect: at most one coin of each kind.
- **Forgetting the remainder.** With the coins 1 to 100, the counts leave the range of an `int` at the sum 122, where the entry becomes negative (verified).
- **Starting the inner loop at 0.** Then `s - c` is a negative index.
- **A table with one row per kind.** About 404 MB for the largest input. That is under the limit of 512 MB on paper, but close, and it isn't needed.

## 12. Pattern recognition

**The pattern:** unbounded knapsack, counting sets. The outer loop fixes the order of the kinds, and one array holds the counts for "the kinds so far". The lesson [[a11-knapsack|Knapsack]] derives it together with the versions for single items.

**Signals in the problem statement:**

- "In how many ways", and the example lists each set once.
- Pieces can be reused without a limit.
- The number of kinds times the total is up to about 10^8.

**Related problems in this list:**

- [[cses-coin-combinations-i|Coin Combinations I]]: the order counts. Compare the two programs line by line.
- [[nc-coin-change-ii|Coin Change II]]: the same counting on LeetCode, with a smaller table and no modulus.
- [[cses-book-shop|Book Shop]]: single items, so the loop goes downwards.
- [[cses-two-sets-ii|Two Sets II]]: counting sets of numbers, each used at most once.
- [[nc-combination-sum|Combination Sum]]: list the sets instead of counting them.

**Takeaway:** if the order does not count, choose an order yourself and never go back. In code: kinds outside, sums inside.

## 13. 60-second revision card

**Key insight:** a way for s has no coin c (old entry), or at least one (new entry for s − c).

**Invariant:** after some kinds, `ways[s]` counts the sets with the sum s that use only these kinds.

**Complexity:** O(n · x) time, about 10^8 steps at most. O(x) space, about 4 MB.

**Code skeleton:**

```java title="Coin Combinations II with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static int[] numbers(BufferedReader in) throws IOException {
        String[] parts = in.readLine().trim().split(" +");
        int[] a = new int[parts.length];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(parts[i]);
        return a;
    }

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int x = numbers(in)[1], MOD = 1_000_000_007;
        int[] coins = numbers(in), ways = new int[x + 1];
        ways[0] = 1;
        for (int c : coins) {
            for (int s = c; s <= x; s++) {
                ways[s] = (ways[s] + ways[s - c]) % MOD;
            }
        }
        System.out.println(ways[x]);
    }
}
```

**Main traps:**

- Kinds outside, sums inside.
- Sums upwards, starting at c.
- `ways[0] = 1`.
- "Ordered" in the statement does not mean that the order counts.

**What to say in one breath:** "I allow the kinds one after the other, and keep the number of ways for every sum. For a new kind c, a payment has no c, or I remove one c and look up s minus c in the same row. Upwards, so c can be used again. Finished kinds never return, so each set is counted once."
