---
problemId: cses-binary-subsequences
title: Binary Subsequences
source: cses
sourceUrl: https://cses.fi/problemset/task/2430
difficulty: hard
patterns: [additional, construction, euclid, bfs, working-backwards]
relatedLessons: [a11-subsequences, a11-1d-dp, a8-bfs, b1-math, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A subsequence of a string is what remains if you delete some of its characters. The order stays the same. You get a number n. Find a string of zeros and ones that has exactly n *different* subsequences. The empty one doesn't count, the string itself does. Among all such strings, print one with the smallest length.

**Example 1** (the CSES example)

```text
Input     Output
6         101
```

The different subsequences of `101` are `0`, `1`, `01`, `10`, `11` and `101`. That's 6. The `1` can be taken from two places, but it counts once. With two bits you can get at most 3 subsequences, so three bits are necessary.

**Example 2** (an extra example)

```text
Input     Output
9         1011
```

The subsequences are `0`, `1`, `01`, `10`, `11`, `011`, `101`, `111` and `1011`. `0010` and `1101` are other correct answers with 4 bits.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Any valid solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There are two questions in one: how do you count different subsequences quickly, and how do you find a string for a given count?

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. List all different subsequences for `00`, `01`, `010` and `011` by hand.
3. Add one bit to `010`. Which subsequences are new, and which ones existed already?
4. Write a slow program that finds the answer for n up to 20. Look at the results.
5. Then ask: if I know the counts at the end, can I find out what the last bit was?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Don't store the subsequences, count them. Sort them into two groups: those that end in 0, and those that end in 1. What happens to the two counts when you add a 0 at the end of the string?

> [!HINT] Hint 2: the kind of tool you need
> Let x be 1 plus the number of subsequences ending in 0, and y the same for 1. A new 0 changes x to x + y, and a new 1 changes y to x + y. You start with (1, 1), and at the end x + y must be n + 2. Now go backwards from the end. The larger number tells you the last bit. You have seen this repeated subtraction before, in an old algorithm for two numbers.

> [!HINT] Hint 3: almost the whole plan
> Try every x from 1 to (n + 2) / 2, with y = n + 2 − x. Going back means: subtract the smaller number from the larger one until you reach (1, 1). This is Euclid's algorithm, so it works only if the greatest common divisor is 1. The number of subtractions is the length of the string. Count them quickly with divisions, keep the x with the fewest, and write down the bits for this pair.

**Check yourself before revealing the walkthrough**

- [ ] n = 6 gives a string with 3 bits, n = 9 one with 4 bits
- [ ] n = 1 gives one bit
- [ ] n = 4 gives four equal bits, and I can explain why nothing else works
- [ ] I can prove that no shorter string exists
- [ ] n = 10^6 needs well below a second

## 3. Interview script: understand the problem (≈4 min)

**Me:** I count different strings, not different ways to choose positions?

**Interviewer:** Right. In `101`, the subsequence `1` counts once.

**Me:** The empty subsequence doesn't count?

**Interviewer:** No. Your example with 6 confirms it.

**Me:** Does a solution always exist?

**Interviewer:** What do you think?

**Me:** With n equal bits, such as `1111`, the subsequences are `1`, `11`, `111`, `1111`. So there are exactly n. A solution exists for every n, but this one can be very long. Let me look at small strings.

```text
bits    different subsequences              count
0       0                                     1
00      0 00                                  2
01      0 1 01                                3
000     0 00 000                              3
001     0 1 00 01 001                         5
010     0 1 00 01 10 010                      6
011     0 1 01 11 011                         5
```

**Me:** Mixed strings have more subsequences than equal bits. And the count grows quickly, almost by a factor of 2 per bit. So for n = 10^6 I expect some 20 to 30 bits.

**Interviewer:** How would you find the string?

**Me:** I first need a way to count without listing. Then I'll think about the search.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | About n · log n steps are fine. n² is not. |
| Smallest length | A valid string is not enough. I must compare all possibilities, or prove that I look at the best one. |
| Any valid solution | Swapping all 0 and 1 gives another solution. I can use this symmetry. |
| Time limit 1 s | Trying all strings with 29 bits is impossible: that's 5 · 10^8 strings. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different strings count once | I can't use 2^length − 1. |
| The empty subsequence isn't counted | I must be careful with "plus 1". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer has at least one bit | n ≥ 1, and the empty string has no subsequence that counts. |

### Edge cases I will keep in mind

- n = 1: a single bit.
- n = 2: `00` or `11`, but not `01`.
- n = 4: four equal bits, a long answer for a small n.
- n = 6, the official example.
- The largest n, 10^6.

## 4. Think out loud: from first idea to best solution

> "I start by listing subsequences for all short strings. Then I replace the lists by two counters, and each string becomes a pair of numbers. From a pair I can walk forward to longer strings. But walking backwards is better: the last pair must have the sum n + 2, and from there, every step back is forced. So I only have to choose the last pair."

### Approach 1: List the subsequences of every string (too slow)

#### What I say out loud

> "I go through all bit strings, first length 1, then length 2 and so on. For each one, I build the set of its different subsequences. The first string whose set has n elements is a shortest one."

#### Intuition

A set stores each string once, so it counts different subsequences for free. When a new bit comes, every old subsequence can stay as it is, or get the new bit at its end. Also, the new bit alone is a subsequence.

#### Algorithm

1. For length 1, 2, 3, … go through all numbers from 0 to 2^length − 1, and write each as a bit string.
2. Build the set: for each bit, add the bit alone, and each old element with the bit at its end.
3. If the set has n elements, print the string and stop.

#### Why it is correct

The set contains exactly the subsequences: each one either uses the last bit or doesn't. The lengths go up, so the first string that fits has the smallest length. The program ends, because n equal bits have n subsequences.

#### Dry run

n = 9:

| Length | Strings and their counts | Is 9 there? |
|---|---|---|
| 1 | `0`: 1, `1`: 1 | no |
| 2 | `00`: 2, `01`: 3, `10`: 3, `11`: 2 | no |
| 3 | `000`: 3, `001`: 5, `010`: 6, `011`: 5, `100`: 5, `101`: 6, `110`: 5, `111`: 3 | no |
| 4 | `0000`: 4, `0001`: 7, `0010`: 9 | yes, print `0010` |

#### Java code

```java title="Approach 1: list the subsequences of every string (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int length = 1;
        while (true) {
            for (int code = 0; code < 1 << length; code++) {
                String bits = write(code, length);
                if (subsequences(bits).size() == n) {
                    System.out.println(bits);
                    return;
                }
            }
            length++;
        }
    }

    /** The number code as a bit string with the given length. */
    static String write(int code, int length) {
        StringBuilder bits = new StringBuilder();
        for (int i = length - 1; i >= 0; i--) bits.append(code >> i & 1);
        return bits.toString();
    }

    /** All different subsequences without the empty one. */
    static Set<String> subsequences(String bits) {
        Set<String> all = new HashSet<>();
        for (char bit : bits.toCharArray()) {
            List<String> old = new ArrayList<>(all);
            all.add("" + bit);
            for (String s : old) all.add(s + bit);          // the set drops repeated strings
        }
        return all;
    }
}
```

#### Time complexity

Let L be the length of the answer. There are fewer than 2^(L+1) strings. The sets have up to 2^L entries, and each entry is a string with up to L characters. So the time is at most **O(4^L · L)**. For n = 1,000 the answer has 14 bits, and one run took about half a second on my laptop. For n = 10^6 it has 29 bits, and then this method is hopeless.

#### Space complexity

**O(2^L · L)** for one set, but a string with more than n subsequences could be dropped earlier.

#### The bridge to the next approach

> "I build a large set only to ask for its size. Look at `010` and add a 0. The new subsequences are old ones with a 0 at the end. But some of them, like `00` and `10`, were there before. Can I compute how many are really new?"

### Approach 2: Two counters instead of sets, search forwards (too slow for large n)

#### What I say out loud

> "I only remember how many subsequences end in 0 and how many end in 1. If I add a 0, then afterwards the subsequences ending in 0 are: every subsequence from before, with a 0 at its end, and the 0 alone. With a small shift, this becomes 'x becomes x + y'. Then I search through the pairs by length."

#### Intuition

Let e0 be the number of different subsequences ending in 0, and e1 the same for 1. Add a 0 at the end of the string.

- **Ending in 0 afterwards:** take off the last 0. What remains is any old subsequence, or nothing. Different remainders give different results. So there are e0 + e1 + 1 of them. The old ones that ended in 0 are among them.
- **Ending in 1 afterwards:** nothing changes, since the new bit is a 0.

```text
string 010:  ending in 0:  0  00  10  010      e0 = 4
             ending in 1:  1  01               e1 = 2

add a 0 to   nothing  0   00   10   010   1   01
gives        0        00  000  100  0100  10  010

             e0 = 4 + 2 + 1 = 7,  e1 = 2,  together 9
```

The "+ 1" is annoying. Let x = e0 + 1 and y = e1 + 1. Then:

```text
add a 0:   (x, y)  ->  (x + y, y)
add a 1:   (x, y)  ->  (x, x + y)
empty string: (1, 1)            goal: x + y = n + 2
```

So each string is a way through pairs of numbers:

```mermaid title="Pairs (x, y) for all strings with up to two bits, and two longer ones"
flowchart TD
    A["empty: (1, 1)"] -->|0| B["0: (2, 1)"]
    A -->|1| C["1: (1, 2)"]
    B -->|0| D["00: (3, 1)"]
    B -->|1| E["01: (2, 3)"]
    C -->|0| F["10: (3, 2)"]
    C -->|1| G["11: (1, 3)"]
    D -->|1| H["001: (3, 4)"]
    H -->|0| I["0010: (7, 4), sum 11"]
```

Notice that the sum minus 2 is always the count: `01` has 2 + 3 − 2 = 3 subsequences, and `0010` has 9.

#### Algorithm

This is a **breadth-first search** over the pairs ([[a8-bfs|BFS]]):

1. Put (1, 1) with the empty string into a queue.
2. Take the next pair. If its sum is n + 2, print the string.
3. Otherwise add a 0 and add a 1. Drop a pair if its sum is larger than n + 2, because the sum only grows.

#### Why it is correct

The rule for the counts was derived above. The queue contains all strings with length 1 before those with length 2, and so on. So the first hit is a shortest string. Dropped pairs can't come back to n + 2.

There is no set of visited pairs in this program. It isn't needed: after a 0, x is larger than y, and after a 1, y is larger. So a pair tells us the last bit, and then the pair before it. Two different strings never have the same pair.

#### Dry run

n = 9, so the goal is the sum 11.

| Length | Pairs taken from the queue (sum) |
|---|---|
| 0 | (1, 1) (2) |
| 1 | `0` (2, 1) (3), `1` (1, 2) (3) |
| 2 | `00` (3, 1) (4), `01` (2, 3) (5), `10` (3, 2) (5), `11` (1, 3) (4) |
| 3 | `000` (4, 1) (5), `001` (3, 4) (7), `010` (5, 3) (8), `011` (2, 5) (7), `100` (5, 2) (7), `101` (3, 5) (8), `110` (4, 3) (7), `111` (1, 4) (5) |
| 4 | `0000` (5, 1) (6), `0001` (4, 5) (9), `0010` (7, 4) (11): found |

18 pairs, instead of 17 sets with up to 9 strings each.

#### Java code

```java title="Approach 2: search forwards over pairs (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println(search(n));
    }

    /** x = 1 + number of subsequences that end in 0, y = 1 + number of those that end in 1. */
    record State(int x, int y, String bits) {
    }

    static String search(int n) {
        ArrayDeque<State> queue = new ArrayDeque<>();
        queue.add(new State(1, 1, ""));                     // the empty string
        while (true) {
            State s = queue.remove();
            int sum = s.x + s.y;
            if (sum == n + 2) return s.bits;
            if (sum + s.y <= n + 2) queue.add(new State(sum, s.y, s.bits + "0"));
            if (sum + s.x <= n + 2) queue.add(new State(s.x, sum, s.bits + "1"));
        }
    }
}
```

#### Time complexity

**O(2^L · L)** in the worst case, where L is the length of the answer. For each length up to L, there can be up to 2^length strings, and copying a string costs up to L. The limit on the sum removes only some of them. I counted the pairs that were taken from the queue:

| n | 100 | 1,000 | 2,000 | 3,000 |
|---|---|---|---|---|
| Length of the answer | 10 | 14 | 16 | 17 |
| Pairs | 982 | 19,082 | 71,060 | 144,088 |

Between 1,000 and 2,000, the number grows by a factor of almost 4. For n = 10^6, the answer has 29 bits, and there are up to 2^28, about 270 million, strings with 28 bits before it.

#### Space complexity

**O(2^L · L)** for the queue with its strings.

#### The bridge to the next approach

> "The search builds a huge tree and needs a single way in it. I noticed that a pair tells me its last bit. So from the end, there's no choice at all. And I know something about the end: x + y = n + 2. That's only about n possible pairs. Let me walk back from each of them."

### Approach 3: Try every last pair and walk back

#### What I say out loud

> "The last pair is (x, n + 2 − x) for some x. From there I go back: if x is larger, the last bit was a 0, and the pair before was (x − y, y). If y is larger, it was a 1. If I arrive at (1, 1), I have found a string, and the number of steps is its length. I keep the shortest one."

#### Intuition

For n = 9, the pair (3, 8):

```text
(3, 8)   y is larger: last bit 1    ->  (3, 5)
(3, 5)   y is larger: bit 1         ->  (3, 2)
(3, 2)   x is larger: bit 0         ->  (1, 2)
(1, 2)   y is larger: bit 1         ->  (1, 1)   the empty string

bits from the end: 1 1 0 1          string: 1011
```

What if the walk doesn't end at (1, 1)? Take (4, 4): the numbers are equal, but no string has this pair. It's a dead end. This happens exactly if both numbers have a common divisor larger than 1, because a subtraction keeps every common divisor.

This repeated subtraction is the oldest form of **Euclid's algorithm** for the greatest common divisor.

**Half of the pairs are enough.** Swapping all 0 and 1 in a string swaps x and y. So (x, y) and (y, x) have the same length, and I only try x ≤ y.

#### Algorithm

1. For each x from 1 to (n + 2) / 2, let y = n + 2 − x.
2. While x and y are different, subtract the smaller one from the larger one, and count the steps. Stop early if the count reaches the best length so far.
3. If the walk ends at (1, 1), remember this x as the best one.
4. Walk back once more from the best pair, and write the bits. Print them in reverse order.

#### Why it is correct

- **Every string is considered.** Its last pair has the sum n + 2, so it's one of the pairs that I try, or the swapped version of one.
- **Every pair has at most one string.** Each step back is forced. So the number of steps is the length of the only string for this pair, and the minimum over all pairs is the smallest length.
- **A solution is always found.** The pair (1, n + 1) leads to (1, 1) in n steps. It's the string with n equal bits.

#### Dry run

n = 9, the sum is 11. `best` starts with 10.

| Pair | Walk back | Steps | `best` |
|---|---|---|---|
| (1, 10) | (1, 9), (1, 8), …, (1, 1) | 9 | 9 |
| (2, 9) | (2, 7), (2, 5), (2, 3), (2, 1), (1, 1) | 5 | 5 |
| (3, 8) | (3, 5), (3, 2), (1, 2), (1, 1) | 4 | 4 |
| (4, 7) | (4, 3), (1, 3), (1, 2), stop: not shorter than 4 | 4 | 4 |
| (5, 6) | (5, 1), (4, 1), (3, 1), stop: not shorter than 4 | 4 | 4 |

The program stops a walk when the step count reaches `best`, so the last subtraction in the rows 4 and 5 is made but not used. The best pair is (3, 8), and the output is `1011`.

#### Java code

```java title="Approach 3: walk back from every last pair"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int best = n + 1, bestX = 0;
        for (int x = 1; x <= (n + 2) / 2; x++) {
            int length = walkBack(x, n + 2 - x, best);
            if (length < best) {
                best = length;
                bestX = x;
            }
        }
        System.out.println(write(bestX, n + 2 - bestX));
    }

    /** The length of the string that leads to (x, y), or limit if it isn't shorter than that or doesn't exist. */
    static int walkBack(int x, int y, int limit) {
        int steps = 0;
        while (x != y) {
            if (x > y) x -= y;                              // the last bit was 0
            else y -= x;                                    // the last bit was 1
            steps++;
            if (steps == limit) return limit;
        }
        return x == 1 ? steps : limit;                      // only (1, 1) is the empty string
    }

    static String write(int x, int y) {
        StringBuilder bits = new StringBuilder();
        while (x != y) {
            if (x > y) {
                bits.append('0');
                x -= y;
            } else {
                bits.append('1');
                y -= x;
            }
        }
        return bits.reverse().toString();                   // the last bit was found first
    }
}
```

#### Time complexity

**O(n · B)**, where B is the average number of steps until a walk stops. Without the early stop, I counted 61,742,016 subtractions for n = 10^6. With it, there were 26,371,454. That's about 53 per pair, and it runs in a fraction of a second.

How large can the average be? A result by Yao and Knuth from 1975 says that it grows like (log n)² without the early stop. I quote this, I don't prove it here. Single walks can be long: (1, n + 1) takes n steps.

#### Space complexity

**O(L)** for the output, O(1) for everything else.

#### The bridge to the next approach

> "Some walks subtract the same number many times in a row, like 10, 9, 8, … with 1. A division does all of these at once: the quotient is the number of subtractions, and the remainder is what stays. That's how everybody writes Euclid's algorithm today."

### Approach 4: Count the steps with divisions (recommended)

#### What I say out loud

> "For each pair I run Euclid's algorithm with division, and add up the quotients. If the greatest common divisor is 1, the sum of the quotients minus 1 is the length of the string. I take the pair with the smallest sum, and write the bits only for this one."

#### Intuition

The pair (3, 8) again, larger number first:

```text
8 = 2 * 3 + 2       two subtractions:  8 -> 5 -> 2
3 = 1 * 2 + 1       one subtraction:   3 -> 1
2 = 2 * 1 + 0       two subtractions:  2 -> 1 -> 0
                    sum 5, minus 1 = 4 bits
```

Why minus 1? The divisions run until one number is 0. The last subtraction would go from (1, 1) to (1, 0). But (1, 1) is already the empty string, so this step isn't a bit.

For a short string, the quotients should be small. (5, 6) has the quotients 1 and 5: many equal bits in a row. (3, 8) has 2, 1, 2. So the best pairs are those whose quotients are nearly all 1 or 2. For n = 10^6, the program finds (276,455, 723,547). The larger number is 2.617 times the smaller one, close to 2.618, the square of the golden ratio 1.618. The golden ratio is the number whose quotients are all 1.

#### Algorithm

1. For each x from 1 to (n + 2) / 2, run Euclid's algorithm on (n + 2 − x, x), and add up the quotients.
2. If the last number that is not 0 is 1, the length is the sum minus 1. Otherwise there is no string.
3. Remember the x with the smallest length, and write the string by walking back with subtractions.

#### Why it is correct

The quotient a / b is the number of times that b can be subtracted from a while the result isn't negative. So the sum of the quotients counts the same steps as Approach 3, plus the last one from (1, 1) to (1, 0). Everything else is the same as before.

**The 30-second version for the interviewer:** "Let x and y be one plus the number of different subsequences that end in 0 and in 1. Adding a bit replaces one of them by the sum. So the last pair decides the whole string: the larger number belongs to the last bit, and I can go back by subtracting. Only pairs with sum n + 2 are possible, about n of them. For each one, the length is the sum of the quotients in Euclid's algorithm minus 1. I take the minimum over all pairs, so no shorter string exists."

#### Dry run

n = 9:

| x | Divisions | Quotients | Length |
|---|---|---|---|
| 1 | 10 / 1 | 10 | 9 |
| 2 | 9 / 2, 2 / 1 | 4, 2 | 5 |
| 3 | 8 / 3, 3 / 2, 2 / 1 | 2, 1, 2 | 4 |
| 4 | 7 / 4, 4 / 3, 3 / 1 | 1, 1, 3 | 4 |
| 5 | 6 / 5, 5 / 1 | 1, 5 | 5 |

The first smallest length is 4 at x = 3. Writing the string for (3, 8) gives the bits 1, 1, 0, 1 from the end. The output is `1011`.

#### Java code

```java title="Approach 4: Euclid's algorithm with divisions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int best = Integer.MAX_VALUE, bestX = 0;
        for (int x = 1; x <= (n + 2) / 2; x++) {
            int length = lengthFor(n + 2 - x, x);
            if (length < best) {
                best = length;
                bestX = x;
            }
        }
        System.out.println(write(bestX, n + 2 - bestX));
    }

    /** The length of the string for a pair with a >= b, or a huge number if there is none. */
    static int lengthFor(int a, int b) {
        int steps = 0;
        while (b > 0) {
            steps += a / b;                                 // so many subtractions in a row
            int rest = a % b;
            a = b;
            b = rest;
        }
        return a == 1 ? steps - 1 : Integer.MAX_VALUE;      // the last one, from (1, 1) to (0, 1), isn't a bit
    }

    static String write(int x, int y) {
        StringBuilder bits = new StringBuilder();
        while (x != y) {
            if (x > y) {
                bits.append('0');
                x -= y;
            } else {
                bits.append('1');
                y -= x;
            }
        }
        return bits.reverse().toString();                   // the last bit was found first
    }
}
```

#### Time complexity

**O(n log n)**. There are (n + 2) / 2 pairs. Euclid's algorithm needs O(log n) divisions for each, because after two divisions the larger number is less than half as large. For n = 10^6, I counted 5,504,617 divisions, about 11 per pair. Writing the string takes as many steps as it has bits.

#### Space complexity

**O(L)** for the output, O(1) for everything else.

## 5. Comparison table

n = the wanted number of subsequences, L = length of the answer (29 for n = 10^6). No approach uses random choices.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sets for every string | exponential in L | O(4^L · L) | O(2^L · L) |
| 2. Search forwards over pairs | about 144,000 pairs for n = 3,000 | O(2^L · L) | O(2^L · L) |
| 3. Walk back with subtractions | about 53 steps per pair for n = 10^6 | O(n²) as a crude bound: n/2 pairs, at most n steps each | O(L) |
| 4. Walk back with divisions | about 11 divisions per pair for n = 10^6 | O(n log n) | O(L) |

Approach 1 needs a hash set, and its bound assumes that hash codes spread well. The other approaches use no hashing.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sets for every string | Follows the definition, good for finding the pattern | Only for n up to some hundred | To test the counting rule |
| 2. Search forwards | Shows the rule for x and y, finds a shortest string directly | Too many pairs for large n | If n is at most a few thousand |
| 3. Subtractions | Very short, each step is one bit | No good bound per pair | Fine for these limits, and easy to explain |
| 4. Divisions | Proven bound, few steps | You must get the "minus 1" right | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. If you're unsure about the quotients, write Approach 3. It passes too, and you can replace the inner loop later.

**Is it optimal?** I don't know a proof that you must try all pairs. A search could stop when it finds a string whose length reaches a lower bound: with L bits, the alternating string has the most subsequences, and that gives a smallest possible L. But for many n, the best string is one or more bits longer than this bound, and then all pairs are tried anyway. For n = 10^6, there's no need for it.

**When another one is better in practice:** if you need the answers for all n up to 2,000 or so, the forward search finds them all in one run.

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "The sum of the pair is n + 2, because x and y are both one larger than the real counts."

> "The loop goes up to (n + 2) / 2 inclusive. Larger x are mirror images."

> "In `lengthFor`, the first argument is the larger number. I add the quotients. At the end, b is 0 and a is the greatest common divisor. If it isn't 1, this pair can't be reached."

> "Minus one, because the last subtraction would go below the empty string."

> "Now I write the bits for the best pair. They come from the end, so I reverse them."

### Testing out loud

**A normal case, Example 2, n = 9:** the lengths are 9, 5, 4, 4, 5. The first 4 is at x = 3, and the output is `1011`. Correct.

**The official example, n = 6:** the sum is 8. x = 1 gives 6. x = 2 and x = 4 have a common divisor. x = 3 gives (5, 3) with the quotients 1, 1, 2, so the length is 3. It prints `101`. Correct.

**n = 1:** the sum is 3, the only pair is (1, 2). The quotient is 2, so the length is 1. It prints `1`. Correct.

**n = 2:** the sum is 4. (1, 3) gives length 2, and (2, 2) has no string. It prints `11`. Correct.

**n = 4:** the sum is 6. (2, 4) and (3, 3) have common divisors. Only (1, 5) is left. It prints `1111`. Correct, since no shorter string has 4 subsequences: the counts for up to 3 bits are 1, 2, 3, 5 and 6.

**The largest input, n = 10^6:** it prints a string with 29 bits, `01101101001010011010010101011`. The tests count its subsequences with another method and compare the length with a second search. Correct.

**Official tests:** Approaches 3 and 4 pass all 12 CSES tests stored with this site. Approach 1 passes the four with n ≤ 100, and Approach 2 also the one with n = 4,466. The other tests, with n above 170,000, are too large for these two. The tests for this page check all n from 1 to 1,200, and up to n = 400 for Approach 2.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Different subsequences, empty one doesn't count, shortest string |
| Small table by hand | 4 min | All strings up to 3 bits |
| The counting rule | 9 min | Endings in 0 and 1, the shift by 1 |
| Walking back | 8 min | Last bit is known, sum n + 2, greatest common divisor |
| Code | 9 min | Approach 4 |
| Test | 5 min | n = 9, 6, 4, 1 |
| Challenges and follow-ups | 6 min | Why shortest, how long, bigger alphabet |
| Reserve | 1 min | |

**Where the time should go:** into the counting rule. Without it, there is no way forward. With it, the backward step is close.

**If you get stuck:**

1. If the counting rule doesn't come, add a bit to a short string and mark which results are new. Sort them by their last character.
2. If you have the rule but no idea for the search, write the forward search. It's a complete solution for small n.
3. Then print the pairs of the answers and ask: what do I know about the last pair?

## 9. Interviewer challenges

### About the counting

#### Why don't you count anything twice when you add a bit?

**What they are testing:** whether you can count different strings, not ways to choose.

**How to reason:** describe each subsequence by something unique.

**What I say:** "After adding a 0, I look at all subsequences that end in 0. I remove their last 0. The remainder is a subsequence of the old string, or empty. Two different subsequences have different remainders. And every remainder works, since I can always use the new 0 at the end. So their number is the old total plus 1. I don't add this to the old count for 0, I replace it."

**Nuance:** a common formula for the total is "double it, and subtract the total from before the last equal bit". It's the same rule in another form. The tests for this page use it as an independent check.

#### How do you know that no shorter string exists?

**What they are testing:** whether "shortest" is proved.

**How to reason:** connect all strings with all pairs.

**What I say:** "Take any string with n subsequences. Its pair has the sum n + 2. From this pair, the way back is forced, so its length is the number of subtractions for this pair. I compute this number for all pairs up to swapping. So the minimum is over all strings that exist."

**Nuance:** the program finds only one shortest string, but often there are several. For n = 9, the pairs (3, 8) and (4, 7) both give 4 bits.

### About Euclid

#### What happens if the two numbers have a common divisor?

**What they are testing:** the condition that is easiest to forget.

**How to reason:** what does a subtraction do to a common divisor?

**What I say:** "It stays. So from (4, 4) or (2, 6), I arrive at equal numbers larger than 1. The empty string has the pair (1, 1), so no string leads there. I have to skip such pairs. Otherwise (4, 4) would look like a perfect answer with zero steps."

**Nuance:** if n + 2 is a prime number, every pair is fine, and the mistake doesn't show. n = 9 is such a case, so test with n = 6.

#### Roughly how long is the answer for a given n?

**What they are testing:** estimation, and a feeling for the growth.

**How to reason:** how fast can the pair grow in the best case?

**What I say:** "The sum grows fastest if I always replace the smaller number. That means alternating bits, and the numbers are Fibonacci numbers: the sums are 2, 3, 5, 8, 13. After 27 bits, the sum is at most 832,040. So for n = 10^6, at least 28 bits are needed. My program finds 29."

**Nuance:** small n can be worse in proportion. n = 4 needs 4 bits, although 3 bits can give up to 6 subsequences.

## 10. Follow-up questions the interviewer might ask

**"Given a string, count its different subsequences."**
Use the two counters and go through the string once. O(length) time, O(1) space. The counts grow exponentially, so for long strings you need a modulus. [[cses-distinct-subsequences|Distinct Subsequences]] does this for 26 letters.

**"Print the first such string in alphabetical order."**
Now the choice among pairs of equal length matters. Collect all pairs with the smallest length, both (x, y) and (y, x), write each string, and take the smallest. The time is O(n log n) plus L for each candidate.

**"Any string is fine, it needn't be the shortest, but at most 100 characters."**
Don't try all pairs. Start with x near (n + 2) / 1.618 and go outwards, until a pair has the greatest common divisor 1 and few steps. In practice a few tries are enough, each O(log n). I have no proof for the number of tries.

**"There are three possible characters."**
Then there are three numbers x, y, z, each 1 plus the count for its last character. Adding a character replaces its number by x + y + z − 1. Going back is still forced, but there are about n² last triples, so the method is too slow for n = 10^6.

**"Answer many questions with different n up to 5,000."**
Run the forward search once, without a goal, over all pairs with a sum of at most 5,002, and store the first string for each sum. That's up to about 0.3 · n² pairs, 7.6 million. For larger n, answer each question alone in O(n log n).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting 2^L − 1 subsequences.** That counts positions, not different strings. `11` has 2 different ones, not 3.
- **Taking the most balanced pair.** For n = 9, (5, 6) looks good, but it gives `00001` with 5 bits (verified). The best pairs have small quotients everywhere.
- **Assuming that longer strings have more subsequences.** `1111` has 4, `101` has 6.
- **Searching for a formula for the length.** The lengths jump: 3 bits for n = 3 would be possible, 2 are enough, n = 4 needs 4 and n = 5 needs 3.

### Implementation mistakes

> [!MISTAKE] Forgetting the check for the greatest common divisor
> For n = 6, the pair (4, 4) has the quotient 1 and so the "length" 0. The program prints an empty line (verified). For n = 9, the result is still right, because 11 is a prime number.

- **Using the sum n instead of n + 2.** For n = 9, the program prints `0111`, which has only 7 subsequences (verified).
- **Ending the loop one step early.** With `x < (n + 2) / 2`, no pair is left for n = 1. The program then walks back from (0, 3) and never ends, until the memory is full (verified). For n = 9 it still works.
- **Forgetting the "minus 1" for the last step.** Then all lengths are too large by 1. The order of the pairs doesn't change, so the printed string is still right, but the length would be wrong if you print it.
- **Worrying about the reversed output.** Without `reverse()`, the program prints `1101` for n = 9, and that's also a correct answer. A string and its mirror image have the same number of different subsequences. Reverse it anyway, so that the string matches your pair.
- **Building the string for every pair.** That's a lot of extra work. Compute only the length, and write one string at the end.

## 12. Pattern recognition

**The pattern:** describe a growing object by a few numbers. If the last step can be read from these numbers, search backwards from the goal, where nothing has to be guessed.

**Signals in the problem statement:**

- "Exactly n", and you have to build the object.
- The number of objects grows exponentially, but the goal is only one number.
- The rule for one step adds one number to another. Backwards, that's a subtraction, and so Euclid's algorithm.
- "Any valid solution".

**Related problems in this list:**

- [[cses-distinct-subsequences|Distinct Subsequences]]: the counting part, for a given string.
- [[nc-distinct-subsequences|Distinct Subsequences (LeetCode)]]: counts ways to choose positions, which is the opposite of what we need here.
- [[cses-common-divisors|Common Divisors]]: greatest common divisors in another setting.
- [[cses-list-of-sums|List of Sums]]: also guesses one number, and everything else is forced.
- [[cses-inverse-inversions|Inverse Inversions]]: build an object with an exact count.

**Takeaway:** if going forward branches and going backward doesn't, start at the end.

## 13. 60-second revision card

**Key insight:** let x and y be 1 plus the number of different subsequences ending in 0 and in 1. A new bit replaces one of them by x + y. Backwards this is Euclid's algorithm on a pair with the sum n + 2.

**Invariant:** each pair with greatest common divisor 1 belongs to exactly one string, and the sum of the quotients minus 1 is its length.

**Complexity:** O(n log n) time, O(1) space besides the output.

**Code skeleton:**

```java title="Binary Subsequences with Euclid's algorithm"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int sum = new Scanner(System.in).nextInt() + 2, best = Integer.MAX_VALUE, x = 0;
        for (int first = 1; first <= sum / 2; first++) {
            int a = sum - first, b = first, steps = -1;
            while (b > 0) {
                steps += a / b;
                int rest = a % b;
                a = b;
                b = rest;
            }
            if (a == 1 && steps < best) {
                best = steps;
                x = first;
            }
        }
        int y = sum - x;
        StringBuilder bits = new StringBuilder();
        while (x != y) {
            bits.append(x > y ? '0' : '1');
            if (x > y) x -= y;
            else y -= x;
        }
        System.out.println(bits.reverse());
    }
}
```

**Main traps:**

- The sum is n + 2, not n.
- Skip pairs with a common divisor.
- The loop includes x = (n + 2) / 2, which matters for n = 1.
- Count with divisions, write with subtractions.

**What to say in one breath:** "I count subsequences by their last bit, plus one. Adding a bit replaces one counter by the sum of both. So the final pair adds up to n plus 2, and from it I can go back without any choice, by subtracting the smaller from the larger. That's Euclid. I try every pair, add up the quotients to get the length, take the shortest, and write its bits."
