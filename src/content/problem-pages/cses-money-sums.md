---
problemId: cses-money-sums
title: Money Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/1745
difficulty: medium
patterns: [dp, knapsack, subset-sum, bitset]
relatedLessons: [a11-knapsack, a11-tabulation, a9-subsets, a13-bitmasking, b1-bitwise-operators, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have n coins, and each coin has a value. Take any one or more of them and add up their values. Find all totals that are possible in this way. Print first how many different totals there are, and then the totals themselves in increasing order.

**Example 1** (the CSES example)

- Input, two lines: `4`, then the coins `4 2 5 2`
- Output, two lines: `9`, then `2 4 5 6 7 8 9 11 13`
- Why: for example 8 = 4 + 2 + 2, and 9 = 4 + 5 = 5 + 2 + 2. The totals 1, 3, 10 and 12 cannot be made.

**Example 2** (an extra example)

- Input: `3`, then `2 2 2`
- Output: `3`, then `2 4 6`
- Why: it does not matter which of the equal coins are taken. Each total is listed once.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- Every coin has a value between 1 and 1000.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The code is short. The interesting part is to see why the problem is small, although it looks huge.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down all selections of the coins 4, 2, 5, 2 and their totals. How many selections are there? How many different totals?
3. Work out the largest total that any legal input can have.
4. Write a solution that adds one coin after the other, and test it with the example.
5. Say how many steps it takes for 100 coins of value 1000.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> There are 2^100 selections, but how many different totals can there be? Compare the two numbers.

> [!HINT] Hint 2: the kind of tool you need
> Suppose you know all totals of the first three coins. What can the fourth coin add to this list? Keep the list of possible totals, not the selections.

> [!HINT] Hint 3: almost the whole plan
> Keep an array of true and false with one place for each total from 0 to the sum of all coins. At the start only 0 is true. For each coin c, go through the totals s from the largest down to c, and set place s to true if place s − c is true. At the end, print the true places from 1 on.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 9 totals, and 10 is not one of them
- [ ] The first number printed is the count, and 0 is neither counted nor printed
- [ ] The coins 2 2 2 give 2 4 6
- [ ] I can say how many steps my program needs for 100 coins of value 1000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I choose some of the coins and add them. Can I use one coin several times?

**Interviewer:** No. You have exactly these n coins.

**Me:** In the example there are two coins of value 2. So 2 can be used twice, because there are two of them?

**Interviewer:** Yes.

**Me:** What about taking no coin at all? Is 0 a total?

**Interviewer:** Look at the output of the example.

**Me:** It starts with 2, and the count is 9 for nine numbers. So 0 isn't printed and isn't counted. And if two selections give the same total, I print it once?

**Interviewer:** Yes. The totals are distinct, and sorted.

**Me:** Let me write all 16 selections of the four coins, to see how many totals repeat.

```text
                   without 5 and the last 2 | last 2 | 5      | 5 and last 2
no 4, no first 2                      0     |   2    |   5    |    7
only the first 2                      2     |   4    |   7    |    9
only the 4                            4     |   6    |   9    |   11
4 and the first 2                     6     |   8    |  11    |   13
```

**Me:** 16 selections, but only the totals 0, 2, 4, 5, 6, 7, 8, 9, 11 and 13. The 2, 4, 6, 7, 9 and 11 come up twice. How large are n and the coins?

**Interviewer:** Up to 100 coins, each at most 1000.

**Me:** That helps. There are 2^100 selections, but no total is larger than 100 · 1000 = 100,000. So most selections must share their total with many others.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | 2^100 selections are far too many. A loop over the coins is cheap. |
| 1 ≤ coin ≤ 1000 | Together with n: every total is between 1 and 100,000. I can have an array place for each. |
| Print the count first | I must know all totals before I print the first line. |
| Print in increasing order | An array indexed by the total gives this order for free. |
| Time limit 1 s | 100 coins times 100,000 totals are 10^7 steps. That fits well. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each coin is used at most once | When I add a coin, I must build only on totals without this coin. |
| 0 is not a total | I need 0 as a starting point inside, but skip it in the output. |
| Equal totals are printed once | I store whether a total is possible, not how often. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| All coins are on one line | I read two lines. |
| Spaces at the end of a line don't matter | The official outputs even have one. I remove mine. |

### Edge cases I will keep in mind

- A single coin.
- Equal coins: `2 2 2`.
- Coins where only few totals are possible, although the sum is large: 100 coins of value 1000.
- Coins where every total is possible: 1, 2, 4, 8, …
- The largest output: about 91,000 totals.

## 4. Think out loud: from first idea to best solution

> "I can try all selections, but there are 2^100. The table by hand shows that totals repeat. And the future doesn't care which coins made a total. So I keep only the set of totals, and grow it coin by coin. A hash set can do that. Since the totals are small numbers, an array of true and false is simpler and gives the order for free. And there's a last trick: this array can be one long binary number, and adding a coin is a shift."

### Approach 1: Try every selection (too slow)

#### What I say out loud

> "For each coin I leave it or take it. After the last coin I have a total and put it into a sorted set. The set removes the repeats. At the end I take out 0 and print the size and the content."

#### Intuition

Each coin doubles the number of selections. Here is the whole tree for three coins with values 4, 2 and 2. A box shows the total so far, and each level decides about one coin.

```mermaid title="Every selection of the coins 4, 2, 2"
flowchart TD
    A["0"] -->|leave 4| B["0"]
    A -->|take 4| C["4"]
    B -->|leave 2| D["0"]
    B -->|take 2| E["2"]
    C -->|leave 2| F["4"]
    C -->|take 2| G["6"]
    D -->|leave 2| H["0"]
    D -->|take 2| I["2"]
    E -->|leave 2| J["2, again"]
    E -->|take 2| K["4"]
    F -->|leave 2| L["4, again"]
    F -->|take 2| M["6"]
    G -->|leave 2| N["6, again"]
    G -->|take 2| O["8"]
```

Notice the last row: 8 selections, but only the totals 0, 2, 4, 6 and 8.

#### Algorithm

1. `collect(i, sum)`: if all coins are decided, put `sum` into the set.
2. Otherwise call it for coin i + 1 with `sum` (leave) and with `sum + coins[i]` (take).
3. Start with `collect(0, 0)`. Remove 0 from the set. Print the size, then the content.

#### Why it is correct

- **Nothing is missing:** every selection is a list of leave-or-take decisions, and every such list is one path in the tree.
- **Nothing wrong is added:** each path takes each coin at most once, and `sum` is the value of the taken coins.
- **The total 0** comes only from the empty selection, because all coins are positive. So removing it removes nothing else.

#### Dry run

Coins `4 2 5 2`. The paths end in this order, always "leave" before "take":

| Decisions about 4 and the first 2 | Totals at the four ends below | New in the set |
|---|---|---|
| leave, leave | 0, 2, 5, 7 | 0, 2, 5, 7 |
| leave, take | 2, 4, 7, 9 | 4, 9 |
| take, leave | 4, 6, 9, 11 | 6, 11 |
| take, take | 6, 8, 11, 13 | 8, 13 |

There are 31 calls, and 16 of them reach an end. Without the 0 the set has 9 totals. The program prints `9` and `2 4 5 6 7 8 9 11 13`.

#### Java code

```java title="Approach 1: try every selection (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    static int[] coins;
    static TreeSet<Integer> sums;                           // sorted, and without repeats

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        coins = new int[Integer.parseInt(in.readLine().trim())];
        StringTokenizer line = new StringTokenizer(in.readLine());
        for (int i = 0; i < coins.length; i++) coins[i] = Integer.parseInt(line.nextToken());

        sums = new TreeSet<>();
        collect(0, 0);
        sums.remove(0);                                     // no coin at all is not a sum
        StringBuilder out = new StringBuilder().append(sums.size()).append('\n');
        for (int s : sums) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }

    /** Coins 0 to i - 1 are decided and have this sum. Decide about the rest. */
    static void collect(int i, int sum) {
        if (i == coins.length) {
            sums.add(sum);
            return;
        }
        collect(i + 1, sum);                                // leave coin i
        collect(i + 1, sum + coins[i]);                     // take coin i
    }
}
```

#### Time complexity

**O(2^n · log T)**, where T is the sum of all coins. There are 2^(n+1) − 1 calls and 2^n insertions into the sorted set, which has at most T + 1 elements. For n = 30 that is already 10^9 insertions. For n = 100 it is hopeless.

#### Space complexity

**O(n + T)**: the calls are at most n + 1 deep, and the set has at most T + 1 totals, with a node object for each.

#### The bridge to the next approach

> "Look at the tree for 4, 2, 2. The total 2 appears twice in the last row. If there were more coins, both boxes would get exactly the same tree below them. The coins that are left are the same, the total is the same. So on each level, one box per total is enough. A level then has at most 100,001 boxes instead of 2^100."

### Approach 2: Grow a set of totals, coin by coin

#### What I say out loud

> "I keep the set of all totals that the coins so far can make. At the start it's only 0. A new coin c gives each old total s a partner s + c. The old totals stay, because I may leave the coin. I have to make a copy of the old totals first. Otherwise I'd add the coin to totals that already contain it."

#### Intuition

This is the tree from before, with equal boxes on a level glued together. The tree became a small net.

```mermaid title="Coins 4, 2, 2: one box per total on each level"
flowchart TD
    A["no coin: 0"] --> B["0"]
    A -->|"+ 4"| C["4"]
    B --> D["0"]
    B -->|"+ 2"| E["2"]
    C --> F["4"]
    C -->|"+ 2"| G["6"]
    D --> H["0"]
    D -->|"+ 2"| I["2"]
    E --> I
    E -->|"+ 2"| J["4"]
    F --> J
    F -->|"+ 2"| K["6"]
    G --> K
    G -->|"+ 2"| L["8"]
```

Notice that `2`, `4` and `6` in the last row have two arrows coming in: once the coin was taken, once it was left. A tree doubles on each level. This net can never get wider than the largest total.

"Which totals can be reached with the first i coins" is the **state** of this problem. Keeping one answer per state, instead of one per path, is the idea of dynamic programming.

#### Algorithm

1. `sums` = a hash set with only 0.
2. For each coin: copy `sums` into a list. For each s in the list, add s + coin to `sums`.
3. Remove 0. Print the size, then the totals in sorted order.

#### Why it is correct

**Invariant:** after i coins, the set contains exactly the totals of all selections of the first i coins, and 0 for the empty selection.

- With no coin, only 0 is possible.
- A selection of the first i + 1 coins either leaves the new coin, and then its total was in the set. Or it takes it, and then its total is an old total plus the coin. Both kinds are in the new set, and nothing else is.

#### Dry run

Coins `4 2 5 2`.

| Coin | Old totals | Old total + coin | Really new | Size after |
|---|---|---|---|---|
| 4 | 0 | 4 | 4 | 2 |
| 2 | 0 4 | 2 6 | 2 6 | 4 |
| 5 | 0 2 4 6 | 5 7 9 11 | 5 7 9 11 | 8 |
| 2 | 0 2 4 5 6 7 9 11 | 2 4 6 7 8 9 11 13 | 8 13 | 10 |

The set was asked to add 1 + 2 + 4 + 8 = 15 totals. Without 0 it has 9. The program prints `9` and `2 4 5 6 7 8 9 11 13`.

#### Java code

```java title="Approach 2: grow a set of totals, coin by coin"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.StringTokenizer;
import java.util.TreeSet;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer line = new StringTokenizer(in.readLine());

        Set<Integer> sums = new HashSet<>();                // all sums of the coins so far
        sums.add(0);                                        // no coin
        for (int i = 0; i < n; i++) {
            int coin = Integer.parseInt(line.nextToken());
            List<Integer> old = new ArrayList<>(sums);      // a copy: only sums without this coin
            for (int s : old) sums.add(s + coin);
        }

        sums.remove(0);
        StringBuilder out = new StringBuilder().append(sums.size()).append('\n');
        for (int s : new TreeSet<>(sums)) out.append(s).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(n · T) expected**, plus O(T log T) for sorting at the end. T is the sum of all coins, at most 100,000. For each coin, the set has at most T + 1 totals, and adding to a `HashSet` takes O(1) time on average, assuming the hash codes spread well. For the coins 1, 2, 4, …, 512 and ninety coins of 1000, I counted 4,098,183 additions.

#### Space complexity

**O(T).** But the objects are expensive: every total is an `Integer` object in a node of the hash table.

#### The bridge to the next approach

> "The totals are whole numbers from 0 to 100,000. I don't need hashing for that. The total itself can be the index of an array, with true or false as the value. Then I don't need to sort either. And maybe I can get rid of the copy."

### Approach 3: A table of true and false (recommended)

#### What I say out loud

> "possible[s] says whether the coins so far can make the total s. possible[0] is true. For a coin c: a total s is possible if it was possible before, or if s − c was possible before. I go through s from large to small, so that possible[s − c] doesn't contain this coin yet. At the end I count and print the true places from 1 on."

#### Intuition

It is the same loop as in [[cses-book-shop|Book Shop]]: each thing at most once, one row, from right to left. There, an entry is a number of pages. Here it is only yes or no, and "the larger one" becomes "or". That page explains the direction in detail. In short: with an upward loop, `possible[s - c]` could already use the coin, and the coin would be used twice.

```text
total s       0  1  2  3  4  5  6  7  8  9 10 11 12 13
start         x  .  .  .  .  .  .  .  .  .  .  .  .  .
after coin 4  x  .  .  .  X  .  .  .  .  .  .  .  .  .
after coin 2  x  .  X  .  x  .  X  .  .  .  .  .  .  .
after coin 5  x  .  x  .  x  X  x  X  .  X  .  X  .  .
after coin 2  x  .  x  .  x  x  x  x  X  x  .  x  .  X
```

A small `x` is an old total, a large `X` a new one. Notice that each row is the row above, plus the same pattern moved to the right by the value of the coin. We will use this in the next approach.

There is also a nice symmetry. If some coins make s, the other coins make 13 − s. So the last row reads the same from both ends.

#### Algorithm

1. Read the coins and add them up: `total`.
2. Make `possible` with the places 0 to `total`. Set `possible[0] = true`.
3. For each coin, for s from `total` down to `coin`: if `possible[s - coin]`, set `possible[s] = true`.
4. For s from 1 to `total`: if it is possible, count it and add it to the output line.
5. Print the count, then the line.

#### Why it is correct

**Invariant:** after the round for a coin, `possible[s]` is true exactly if some of the coins so far have the total s.

- At the start this is right: only 0 can be made from nothing.
- In the round for coin c, the loop runs downwards. So when it reads `possible[s - c]`, this place still has its old value, from before the coin. A true value there means "s − c without this coin", so s can be made with it. And places that were true stay true, which is the case "leave the coin".

`possible[0]` stays true all the time, but the output starts at 1. No other total can be lost by this, because every coin is at least 1.

**The 20-second version to say to the interviewer:**

> "There are 2^100 selections, but at most a hundred thousand totals. So I keep one yes-or-no value for each total. A new coin makes s possible if s minus the coin was possible before. I go downwards, so each coin is used at most once. That's at most ten million steps, and the array is already in sorted order."

#### Dry run

Coins `4 2 5 2`, `total` = 13.

| Coin | s runs over | Places that become true | Why |
|---|---|---|---|
| start | | 0 | no coin |
| 4 | 13 to 4 | 4 | 0 was possible |
| 2 | 13 to 2 | 6, 2 | 4 and 0 were possible |
| 5 | 13 to 5 | 11, 9, 7, 5 | 6, 4, 2, 0 were possible |
| 2 | 13 to 2 | 13, 8 | 11 and 6 were possible; 11, 9, 7, 6, 4, 2 were true already |

The true places from 1 on are 2 4 5 6 7 8 9 11 13. The program prints `9` and this list.

#### Java code

```java title="Approach 3: a table of true and false (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int[] coins = new int[Integer.parseInt(in.readLine().trim())];
        StringTokenizer line = new StringTokenizer(in.readLine());
        int total = 0;
        for (int i = 0; i < coins.length; i++) {
            coins[i] = Integer.parseInt(line.nextToken());
            total += coins[i];
        }

        boolean[] possible = new boolean[total + 1];        // possible[s]: can some coins make s?
        possible[0] = true;                                 // no coin
        for (int coin : coins) {
            for (int s = total; s >= coin; s--) {           // downwards: each coin at most once
                if (possible[s - coin]) possible[s] = true;
            }
        }

        int count = 0;
        StringBuilder list = new StringBuilder();
        for (int s = 1; s <= total; s++) {                  // from 1: the sum 0 is not asked for
            if (possible[s]) {
                count++;
                list.append(s).append(' ');
            }
        }
        System.out.println(count);
        System.out.println(list.toString().trim());
    }
}
```

#### Time complexity

**O(n · T)**, with T the sum of all coins. For each coin c there are T − c + 1 steps. For 100 coins of value 1000, that is 9,900,100 steps, and it cannot be more than 10^7. At a rough 10^8 simple steps per second, this is about a tenth of the time limit.

#### Space complexity

**O(T)**: a `boolean` array with at most 100,001 places, about 100 KB. The output text can have more than 500 KB, which is more than the table.

#### The bridge to the next approach

> "This is fast enough. But each step only handles one yes or no, which is a single bit. A processor can handle 32 or 64 bits in one operation. And the picture shows that a round is 'the row, or the row moved to the right'. Moving a whole row is a shift."

### Approach 4: One long binary number

#### What I say out loud

> "I store the row as one big number. Bit s is 1 if the total s is possible. At the start only bit 0 is set, so the number is 1. For a coin c, I shift the number by c places. That adds c to every total at once. Then I combine it with the old number by OR. In Java, BigInteger can do both."

#### Intuition

Here are the rounds for the coins `4 2 5 2`. In a binary number, bit 0 is on the right. So a larger total is further left.

```text
total               13 12 11 10  9  8  7  6  5  4  3  2  1  0
start                                                       1
coin 4   shifted                               1  0  0  0  0
         OR old                                1  0  0  0  1
coin 2   shifted                         1  0  0  0  1  0  0
         OR old                          1  0  1  0  1  0  1
coin 5   shifted          1  0  1  0  1  0  1  0  0  0  0  0
         OR old           1  0  1  0  1  1  1  1  0  1  0  1
coin 2   shifted    1  0  1  0  1  1  1  1  0  1  0  1  0  0
         OR old     1  0  1  0  1  1  1  1  1  1  0  1  0  1
```

Notice that no direction appears any more. The shift makes a new number from the old one, so the coin cannot be used twice. This technique is often called a **bitset**.

#### Algorithm

1. `sums` = 1.
2. For each coin: `sums = sums | (sums << coin)`.
3. The count is the number of 1 bits, minus one for the total 0.
4. For s from 1 to the highest bit: if bit s is 1, print s.

#### Why it is correct

Shifting by c places moves bit s to bit s + c. So the shifted number has exactly the totals "an old total plus the coin". The old number has the totals without the coin. OR takes both. That is the rule from Approach 3, for all s in one step.

#### Dry run

Coins `4 2 5 2`.

| Coin | `sums`, in binary | Number of 1 bits |
|---|---|---|
| start | `1` | 1 |
| 4 | `10001` | 2 |
| 2 | `1010101` | 4 |
| 5 | `101011110101` | 8 |
| 2 | `10101111110101` | 10 |

The count is 10 − 1 = 9. The 1 bits from place 1 on are 2 4 5 6 7 8 9 11 13, which is the output.

#### Java code

```java title="Approach 4: one long binary number"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.math.BigInteger;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        StringTokenizer line = new StringTokenizer(in.readLine());

        BigInteger sums = BigInteger.ONE;                   // bit s is 1 if the sum s is possible
        for (int i = 0; i < n; i++) {
            int coin = Integer.parseInt(line.nextToken());
            sums = sums.or(sums.shiftLeft(coin));           // without the coin, or with it
        }

        StringBuilder out = new StringBuilder().append(sums.bitCount() - 1).append('\n');
        for (int s = 1; s < sums.bitLength(); s++) {
            if (sums.testBit(s)) out.append(s).append(' ');
        }
        System.out.println(out.toString().trim());
    }
}
```

#### Time complexity

**O(n · T / w)** for the coins, where w is the number of bits handled in one operation, plus O(T) for reading the bits at the end. In the JDK, `BigInteger` stores 32 bits in each `int`. That is how it is implemented, not a promise of the class. So 100,001 bits are 3,126 pieces, and a coin needs one shift and one OR over at most that many pieces. For 100 coins these are at most about 625,000 piece operations, instead of 10^7 steps.

#### Space complexity

**O(T / 8) bytes**, about 12.5 KB for one number. Each round makes two new numbers, and the old ones become garbage.

For this problem the gain is not needed, because Approach 3 is already far below the limit. It gets important when n · T is around 10^9 or 10^10.

## 5. Comparison table

n = the number of coins, T = the sum of all coins (at most 100,000), w = the number of bits per operation (32 here).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every selection | O(2^n · log T) | O(2^n · log T) | O(n + T) |
| 2. Grow a set of totals | O(n · T + T log T) | depends on the hashing; O(n · T · log T) with the tree buckets of today's `HashMap` | O(T), as objects |
| 3. A table of true and false | O(n · T) | O(n · T) | O(T), 100 KB |
| 4. One long binary number | O(n · T / w + T) | O(n · T / w + T) | O(T / 8) bytes, 12.5 KB |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Every selection | Shows what is asked; good reference for tests | Hopeless from about 25 coins | To start the conversation |
| 2. Set of totals | Works for huge or negative values too | Objects, hashing, sorting | If the values are large but the number of totals is small |
| 3. Table | Two loops, sorted output for free | Needs a small largest total | The answer here |
| 4. Binary number | Very short, about 16 times fewer operations | Needs bit knowledge; only yes or no fits in a bit | If time is tight, or as an extra |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is easy to explain with a small table, and ten million steps are no problem.

**Is it optimal?** It is good enough for the limits. Approach 4 does the same with fewer operations. In the worst case the program must print about 91,000 totals or more, so no solution can avoid O(T) work for the output.

**When another one is better in practice:** Approach 2, if there are few coins with values like 10^9. Then an array is impossible, but the set has at most 2^n totals.

**Where to stop:** after Approach 3 is tested. I would mention the shift in one sentence, and write it if the interviewer is interested.

## 7. Interview script: code it and test it

### What I say while coding

> "First I read all coins and add them up. The sum is the largest possible total, so the array gets `total + 1` places."

> "`possible[0] = true`. It's the starting point, not an answer."

> "The loop runs downwards from `total` to `coin`, with `coin` included. At s = coin it reads `possible[0]`, so the coin alone becomes a total."

> "I only write `true`, never `false`. A total that was possible stays possible."

> "The count must be printed first. So I collect the totals in a `StringBuilder` and count at the same time. Printing 91,000 numbers one by one would be slow."

### Testing out loud

**A normal case, `4 2 5 2`:** I traced it above. It prints `9` and `2 4 5 6 7 8 9 11 13`. Correct.

**A single coin, `7`:** `total` = 7. The loop has one step, s = 7, and reads `possible[0]`. It prints `1` and `7`. Correct.

**Equal coins, `2 2 2`:** after the coins, the true places are 0 2, then 0 2 4, then 0 2 4 6. It prints `3` and `2 4 6`. Correct.

**100 coins of value 1000:** only multiples of 1000 are possible. It prints `100` and `1000 2000 … 100000`. Correct.

**Every total is possible, `1 2 4 8`:** true up to 1, then 3, then 7, then 15. It prints `15` and all numbers from 1 to 15. Correct.

**The largest output:** the coins 1, 2, 4, …, 512 make all totals from 0 to 1023. With ninety coins of 1000 every total up to 91,023 is possible. It prints `91023` and all of these numbers. Correct.

**Official tests:** all 11 CSES tests stored with this site pass for Approaches 2, 3 and 4. Approach 1 passes the six of them with at most 10 coins. The others have 100 coins.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Each coin once, no 0, distinct and sorted |
| By hand | 4 min | 16 selections, 10 totals |
| Every selection | 4 min | 2^n, and why the totals repeat |
| The set of totals | 5 min | What a new coin does |
| The table | 6 min | Meaning, direction |
| Code | 6 min | Two loops and the output |
| Test | 4 min | Example, one coin, equal coins |
| The shift, challenges, follow-ups | 11 min | Bits, coins used, large values |
| Reserve | 2 min | |

**Where the time should go:** into the sentence "many selections, few totals". After it, the solution is almost forced.

**If you get stuck:**

1. Do it by hand with a list on paper. Write the totals of one coin, then of two coins. How did you make the new list from the old one?
2. If totals appear that should not be there, test a single coin of value 2 next to a coin of value 5. If 4 is in the result, a coin was used twice.
3. If the program prints nothing, check whether `possible[0]` is set.

## 9. Interviewer challenges

### About the table

#### There are 2^100 selections. How can your program be sure without looking at them?

**What they are testing:** whether you can explain why throwing information away is allowed.

**How to reason:** take two selections of the first coins with the same total. Can they have a different future?

**What I say:** "They can't. The coins that are still open are the same for both, and the total is the same. Whatever I add later leads to the same results. So one entry can stand for all of them. My program doesn't skip them, it handles them as a group. And there are at most 100,001 groups, because no total is larger than 100,000."

**Nuance:** this is only right for this question. If I had to print the smallest number of coins for each total, the entry would need this number, and not only yes or no.

#### Why is it wrong to loop upwards here? The values are only true and false.

**What they are testing:** whether you connect the direction with "each coin once".

**How to reason:** follow the first coin alone.

**What I say:** "With the coin 4 and an upward loop, 4 becomes true from 0. Then 8 becomes true from 4, and 12 from 8. But I have only one 4. For the example, the program would print 11 totals instead of 9: also 10 and 12."

**Nuance:** it can stay hidden. For the coins 4, 2, 2 the wrong loop gives the right result, 2 4 6 8. So test with a coin list where the double use is visible.

#### Is the running time polynomial?

**What they are testing:** whether you see that the time depends on the values.

**How to reason:** what happens if every coin gets 1000 times more expensive?

**What I say:** "It's O(n · T), and T is a sum of values, not a number of inputs. If all coins were multiplied by 1000, the input would be only a little longer, but the array would be 1000 times larger. This is called pseudo-polynomial. Here T is at most 100,000, so it's fine."

**Nuance:** the question "can some coins make exactly s?" is the subset sum problem. It is NP-complete for arbitrary large values.

### About the binary number

#### How much does the BigInteger version really gain?

**What they are testing:** whether you can judge an optimization.

**How to reason:** count the operations, and compare with the limit.

**What I say:** "About a factor of 16: at most 625,000 piece operations instead of 10 million steps, because each coin needs a shift and an OR, over pieces of 32 bits. But 10 million steps are already fast, and in both versions the output is a big part of the work. So here I'd choose by readability. With T around 10^7, I'd take the bits."

**Nuance:** with my own `long[]` array, the pieces have 64 bits, and shift and OR can be done in one pass without new objects. It's more code, and the shift across the borders of the pieces is easy to get wrong.

## 10. Follow-up questions the interviewer might ask

**"For a given total, which coins make it?"**
Store for each total the index of the coin that made it possible for the first time. Walk back: from s go to s − coin, and so on until 0. Because a total is marked by a coin only when the rest was possible before this coin, no coin comes twice. O(n · T) time and O(T) space, and the walk has at most n steps.

**"In how many ways can each total be made?"**
Replace true and false by numbers, and "or" by "+": `ways[s] += ways[s - coin]`, downwards. O(n · T) time and O(T) space. The numbers get huge, so a modulus or big integers are needed. [[cses-two-sets-ii|Two Sets II]] is of this kind.

**"What is the smallest total that cannot be made?"**
There is no need for the table. Sort the coins and keep the largest total up to which everything is possible: [[cses-missing-coin-sum|Missing Coin Sum]]. O(n log n) time, and O(1) space besides the sorting.

**"There are many coins, but only few different values."**
Handle each value with its number of copies k, as packs of 1, 2, 4, … coins. With d different values that is O(T · d · log k) time for the table, and O(T) space.

**"Some coins are debts, so they have negative values."**
Shift the index: place s + D stands for the total s, where D is the sum of all debts as a positive number. For a negative coin the loop must run upwards, so that it reads places that are not changed yet. O(n · R) time and O(R) space, with R the distance between the smallest and the largest total. And then 0 can be a real total.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Being afraid of 2^100.** The number of selections is not the size of the answer. Ask how many different results there can be.
- **Counting 0.** Then the example gives `10` and a list that starts with 0 (verified).
- **Thinking that equal coins must be removed.** Two coins of value 2 can make 4. If I drop one of them, totals get lost.
- **Assuming that everything between the smallest and the largest total is possible.** In the example 3, 10 and 12 are missing.

### Implementation mistakes

> [!MISTAKE] The loop over the totals runs upwards
> For `4 2 5 2` the program then prints `11` and `2 4 5 6 7 8 9 10 11 12 13` instead of nine totals (verified). The coin 4 was used up to three times.

- **Forgetting `possible[0] = true`.** The program prints `0` and an empty line (verified).
- **Overwriting instead of adding.** `possible[s] = possible[s - coin]` forgets the old totals. The example gives `5` and `2 4 7 9 13` (verified).
- **Writing `s > coin`.** Then a coin never stands alone, nothing ever becomes true, and the output is `0` (verified).
- **Changing the hash set while going through it.** Without the copy, Approach 2 stops with a `ConcurrentModificationException` (verified).
- **Stopping the output at `s < total`.** The total of all coins is always possible. The example loses the 13 (verified).

## 12. Pattern recognition

**The pattern:** reachable sums, also called subset sum. It is the 0/1 knapsack with yes and no instead of a value. The lesson [[a11-knapsack|Knapsack]] has a section about it.

**Signals in the problem statement:**

- "All sums you can create", "can some of the numbers make exactly …"
- Each number may be used once.
- The numbers and their count are small, so that the largest sum fits in an array.
- The question is about the sum, not about the selection.

**Related problems in this list:**

- [[cses-book-shop|Book Shop]]: the same loop with a value to maximize. The direction is explained there.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: only one total is of interest, half of everything.
- [[nc-last-stone-weight-ii|Last Stone Weight II]]: which total is closest to one half?
- [[cses-two-sets-ii|Two Sets II]]: counts the selections for one total.
- [[cses-missing-coin-sum|Missing Coin Sum]]: the smallest total that is missing, with sorting only.

**Takeaway:** if there are many selections but few different results, store the results.

## 13. 60-second revision card

**Key insight:** a new coin c turns every possible total s into a second one, s + c. Which coins made s is not important.

**Invariant:** after each coin, `possible[s]` is true exactly if some of the coins so far have the total s.

**Complexity:** O(n · T) time, at most 10^7 steps. O(T) space, 100 KB.

**Code skeleton:**

```java title="Money Sums with a table"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);                // at most 101 numbers
        int n = in.nextInt(), total = 0, count = 0;
        boolean[] possible = new boolean[n * 1000 + 1];
        possible[0] = true;
        for (int i = 0; i < n; i++) {
            int coin = in.nextInt();
            total += coin;
            for (int s = total; s >= coin; s--) possible[s] |= possible[s - coin];
        }
        StringBuilder list = new StringBuilder();
        for (int s = 1; s <= total; s++) {
            if (possible[s]) {
                count++;
                list.append(s).append(' ');
            }
        }
        System.out.println(count + "\n" + list);
    }
}
```

**Main traps:**

- Downwards, so each coin is used once.
- `possible[0]` is true, but 0 is not printed and not counted.
- The count comes first.
- One `StringBuilder` for the output.

**What to say in one breath:** "2^100 selections, but at most 100,000 totals. I keep a yes or no for each total. For each coin I go downwards and mark s if s minus the coin was marked before. In the end I count and print the marked places from 1 on. As one long binary number, a coin is a shift and an OR."
