---
problemId: cses-collecting-numbers-distribution
title: Collecting Numbers Distribution
source: cses
sourceUrl: https://cses.fi/problemset/task/3157
difficulty: hard
patterns: [counting, dynamic-programming, combinatorics, inclusion-exclusion]
relatedLessons: [a11-1d-dp, a11-2d-dp, a2-prefix-suffix, a9-permutations, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

An array contains each number from 1 to n exactly once. You collect the numbers in the order 1, 2, 3, …, n. In one round you walk through the array from left to right and take every number that is the next one you need. Then you start again at the left with the next round, until all numbers are taken.

For every k from 1 to n, count the arrays that need exactly k rounds. Print these n counts modulo 10^9 + 7, so the remainders after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input     Output
3         1 4 1
```

```text
array     rounds          what is taken
1 2 3     1               1 2 3
1 3 2     2               1 2 | 3
2 1 3     2               1 | 2 3
2 3 1     2               1 | 2 3
3 1 2     2               1 2 | 3
3 2 1     3               1 | 2 | 3
```

**Example 2** (an extra example)

```text
Input     Output
4         1 11 11 1
```

There are 24 arrays of the numbers 1 to 4, and 1 + 11 + 11 + 1 = 24.

**What the problem statement guarantees**

- 1 ≤ n ≤ 5000.
- Time limit: 1 second (memory limit 512 MB).

The example on CSES prints one count per line. Spaces between the counts are accepted as well: the stored official outputs use them.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. First find out what the number of rounds depends on. Then look for a way to get the counts for n from the counts for n − 1.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. For the array 2 3 1, find the rounds. Which pairs of numbers decide where a new round starts?
3. Make arrays of length 4 from it in different ways. How does the number of rounds change?
4. Try to find a step after which the number of rounds depends on as little as possible.
5. Test with both examples, with n = 1 and with n = 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A new round starts at the number v + 1 exactly if v + 1 stands to the left of v. So look at the chain 1, 2, 3, …, n and mark the places where the chain breaks. An array with k rounds has k − 1 breaks.

> [!HINT] Hint 2: the kind of tool you need
> Use dynamic programming over the length. Putting in the largest number needs the place of the second largest. Try to add a new *last place* instead: append a value v and raise all old values that are at least v by 1. What happens to the chain?

> [!HINT] Hint 3: almost the whole plan
> An array with k rounds and length i − 1 gives k arrays of length i with k rounds, and i − k arrays with k + 1 rounds. So the new count for k is k · old[k] + (i − k + 1) · old[k − 1]. Keep one row and go through k from large to small.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 1 4 1, Example 2 gives 1 11 11 1
- [ ] n = 1 gives 1
- [ ] The counts for n add up to n!
- [ ] I can say why a new last value keeps the number of rounds in exactly k cases
- [ ] I can say why the loop over k runs downwards

## 3. Interview script: understand the problem (≈4 min)

**Me:** I'm not given an array. I count all arrays by their number of rounds, for every k at once. So the output has n numbers?

**Interviewer:** Yes.

**Me:** Let me first look at one array, 2 3 1. In round 1, I pass 2 and 3 and take 1. In round 2, I take 2 and then 3. So 2 rounds. The new round starts at 2, because 2 is to the left of 1. The 3 is to the right of 2, so it's taken in the same round.

**Interviewer:** Can you say this in general?

**Me:** After taking v, I'm standing at its place. If v + 1 is further right, I take it in this round. If it's on the left, I need a new round. So the number of rounds is 1 plus the number of v for which v + 1 is left of v. I'll call that a break in the chain from 1 to n.

```text
array 2 3 1       chain   1 | 2 - 3          1 break,  2 rounds
array 3 2 1       chain   1 | 2 | 3          2 breaks, 3 rounds
array 1 2 3       chain   1 - 2 - 3          0 breaks, 1 round
```

**Interviewer:** Good. That's the known fact from the simpler problem.

**Me:** Yes, from [[cses-collecting-numbers|Collecting Numbers]]. Now I have to count arrays by their breaks. One quick check: reading an array backwards turns every break into a non-break and the other way round. So k − 1 breaks become n − k breaks. The output must be the same from both sides, like 1 4 1.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 5000 | n² = 2.5 · 10^7 steps are fine. n³ is far too much, and listing n! arrays is hopeless. |
| Each number appears once | The places of the numbers form a permutation too. |
| All k from 1 to n are asked | A whole row of counts is the answer. A table that ends with this row fits well. |
| Answers modulo 10^9 + 7 | Products of a count and a number up to 5000 fit into `long`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| In a round, several numbers can be taken | Only the breaks in the chain matter. |
| Every k gets a number, also if it's small | k = 1 and k = n are always possible, so no count is 0 before the remainder is taken. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be separated by spaces or by new lines | CSES compares the values. I print them in one line. |
| Only one n per run | I need only the last row of the table. |

### Edge cases I will keep in mind

- n = 1: only one array and one round.
- n = 2: 1 1.
- k = 1: only the sorted array.
- k = n: only the falling array.
- The largest n: counts far above the modulus.

## 4. Think out loud: from first idea to best solution

> "Listing arrays gives me the numbers for small n. To get further, I build longer arrays from shorter ones. If I put in the largest number, I must know where the second largest is. That's a table with three dimensions. If I add a last place instead, the number of rounds alone is enough. Then n² steps do it."

### Approach 1: List all arrays (too slow)

#### What I say out loud

> "I choose a place for 1, then for 2, and so on. With the places I can count the breaks directly. For each array I add 1 to the counter of its number of rounds."

#### Intuition

I store the array by its places: `pos[v]` is the place of the number v. For 2 3 1 this is `pos` = 3, 1, 2. A break is a place that is smaller than the one before it. So here 1 < 3 is a break, and 2 > 1 is none.

#### Algorithm

1. For v = 1 to n: try every place that is still free as `pos[v]`.
2. When all numbers have a place, count `rounds` = 1 + the number of v with `pos[v] < pos[v - 1]`.
3. Add 1 to `arrays[rounds]`. At the end, print the counters for k = 1 to n.

#### Why it is correct

Every array belongs to exactly one list of places, so each is counted once. The number of rounds is 1 plus the breaks, as I explained to the interviewer.

#### Dry run

n = 3, in the order of the program:

| `pos[1]`, `pos[2]`, `pos[3]` | Array | Breaks | `rounds` |
|---|---|---|---|
| 1, 2, 3 | 1 2 3 | none | 1 |
| 1, 3, 2 | 1 3 2 | 3 left of 2 | 2 |
| 2, 1, 3 | 2 1 3 | 2 left of 1 | 2 |
| 2, 3, 1 | 3 1 2 | 3 left of 2 | 2 |
| 3, 1, 2 | 2 3 1 | 2 left of 1 | 2 |
| 3, 2, 1 | 3 2 1 | both | 3 |

The counters are 1, 4, 1.

#### Java code

```java title="Approach 1: list all arrays (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long[] arrays = new long[n + 1];                    // arrays[k] = arrays with exactly k rounds
        fill(new int[n + 1], 1, arrays);
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(arrays[k]).append(' ');
        System.out.println(out);
    }

    /** Gives the numbers v, v + 1, ..., n every combination of free places; pos[v] = place of v. */
    static void fill(int[] pos, int v, long[] arrays) {
        int n = pos.length - 1;
        if (v > n) {
            arrays[rounds(pos)]++;
            return;
        }
        for (int place = 1; place <= n; place++) {
            boolean free = true;
            for (int u = 1; u < v; u++) if (pos[u] == place) free = false;
            if (!free) continue;
            pos[v] = place;
            fill(pos, v + 1, arrays);
        }
    }

    /** One round, and one more for each number that lies to the left of the number before it. */
    static int rounds(int[] pos) {
        int rounds = 1;
        for (int v = 2; v < pos.length; v++) if (pos[v] < pos[v - 1]) rounds++;
        return rounds;
    }
}
```

#### Time complexity

**O(n! · n²)** as a safe bound: n! arrays, and up to n steps for each of the places tried on the way. For n = 10 there are 3.6 million arrays, for n = 13 already 6 · 10^9.

#### Space complexity

**O(n)** for the places, the counters and the recursion of depth n.

#### The bridge to the next approach

> "The arrays of length 4 are the arrays of length 3 with a 4 put in somewhere. The chain from 1 to 3 doesn't change by that. Only the link from 3 to 4 is new: it's a break if the 4 is left of the 3. So if I know how many arrays have r rounds and their largest number at place p, I can go on without the arrays themselves."

### Approach 2: Put in the largest number, remember its place (too slow)

#### What I say out loud

> "`ways[r][p]` is the number of arrays of 1 to i with r rounds and the number i at place p. I put in i + 1 at place q. If q ≤ p, it's left of i, and a round is added. Otherwise the rounds stay the same. Prefix sums over p make each new entry cheap, but the table has two dimensions for every i."

#### Intuition

I put 4 into the array 2 3 1, which has 2 rounds. The 3 is at place 2.

```text
[4] 2 3 1      4 is left of 3        3 rounds
2 [4] 3 1      4 is left of 3        3 rounds
2 3 [4] 1      4 is right of 3       2 rounds
2 3 1 [4]      4 is right of 3       2 rounds
```

Notice that the array 1 3 2 also has 2 rounds and also its 3 at place 2. For the next step both are the same. But 2 1 3 has its 3 at place 3, and there only the last place keeps the 2 rounds. So the number of rounds alone is not enough here.

#### Algorithm

1. Start with i = 1: `ways[1][1] = 1`.
2. For i = 2 to n, for each r, for each new place q from 1 to i:
   - `same` = the sum of `ways[r][p]` for p < q (the old largest number is on the left),
   - `more` = the sum of `ways[r - 1][p]` for p ≥ q,
   - `next[r][q] = same + more`.
3. While q grows by 1, one entry moves into `same`, and one leaves `more`.
4. For each k, print the sum of row k.

#### Why it is correct

Every array of 1 to i comes from one array of 1 to i − 1 and one place q, by removing the i. The chain up to i − 1 has the same breaks before and after. After putting in i at place q, the old number at place p < q is still on the left of it, and one at place p ≥ q moves to the right. So exactly the arrays with p ≥ q get a new break.

#### Dry run

n = 4. The rows of `ways[r]`, for the places 1 to i:

| i | r = 1 | r = 2 | r = 3 | r = 4 |
|---|---|---|---|---|
| 1 | 1 | | | |
| 2 | 0 1 | 1 0 | | |
| 3 | 0 0 1 | 1 2 1 | 1 0 0 | |
| 4 | 0 0 0 1 | 1 2 4 4 | 4 4 2 1 | 1 0 0 0 |

For i = 4, r = 2 and q = 3: `same` is 1 + 2 = 3 from the row 1 2 1. `more` is 1, the last entry of the row 0 0 1. That gives 4. The sums of the last line are 1, 11, 11, 1.

#### Java code

```java title="Approach 2: put in the largest number, remember its place (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        int[][] ways = new int[n + 2][n + 2];               // ways[r][p]: r rounds, the last number at place p
        ways[1][1] = 1;                                     // only the number 1
        for (int i = 2; i <= n; i++) ways = insert(ways, i);

        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) {
            long sum = 0;
            for (int p = 1; p <= n; p++) sum += ways[k][p];
            out.append(sum % MOD).append(' ');
        }
        System.out.println(out);
    }

    /** Puts the number i into every array of 1..i-1, at each of the i places. */
    static int[][] insert(int[][] ways, int i) {
        int[][] next = new int[ways.length][ways.length];
        for (int r = 1; r <= i; r++) {
            long same = 0, more = 0;                        // number i - 1 left of place q; or at q or later, r - 1 rounds
            for (int p = 1; p < i; p++) more += ways[r - 1][p];
            for (int q = 1; q <= i; q++) {
                next[r][q] = (int) ((same + more) % MOD);
                same += ways[r][q];                         // for q + 1, place q is on the left
                more -= ways[r - 1][q];
            }
        }
        return next;
    }
}
```

#### Time complexity

**O(n³)**. For each i there are i rows with 2 loops of about i steps. In total that is about 2n³/3, so 8.3 · 10^10 steps for n = 5000. That is about a quarter of an hour by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(n²)**: two tables, with (n + 2)² `int` values each. For n = 5000 that would be about 200 MB.

#### The bridge to the next approach

> "The place of the largest number costs me a whole dimension. I need it only because the new number is linked to one certain number. Can I add something that doesn't care where the others are? A new last place! Whatever I put there is to the right of all others. Then its place is known, and only its value is open."

### Approach 3: Add a last place (recommended)

#### What I say out loud

> "I append a value v from 1 to i, and I raise all old values that are at least v by 1. So v goes into the chain between v − 1 and the old v. The new element is at the far right. The link to it is never a break, and the link from it always is one. If there was a break at this link already, the number of breaks stays the same. If not, it grows by one."

#### Intuition

The array 2 3 1 has the chain 1 | 2 – 3. There are four gaps for the new value v: before 1, between 1 and 2, between 2 and 3, and after 3.

```text
v    new array    chain (the new value in brackets)    breaks   rounds
1    3 4 2 1      [1] | 2 | 3 - 4                      2        3
2    3 4 1 2      1 - [2] | 3 - 4                      1        2
3    2 4 1 3      1 | 2 - [3] | 4                      2        3
4    2 3 1 4      1 | 2 - 3 - [4]                      1        2
```

Notice where the number of rounds stays 2: in the gap that was already a break (v = 2), and at the end of the chain (v = 4). In the two other gaps a new break appears.

So for an array of length i − 1 with k rounds:

- It has k − 1 breaks. With the end of the chain, that's **k gaps** in which the number of rounds stays k.
- There are i gaps in all. In the other **i − k gaps** it becomes k + 1.

This doesn't depend on the array any more, only on k. The diagram shows how many ways lead from one count to the next.

```mermaid title="From length to length: each arrow says how many gaps lead there"
flowchart LR
    A["length 1, k = 1: 1"] -->|"1 gap"| B["length 2, k = 1: 1"]
    A -->|"1 gap"| C["length 2, k = 2: 1"]
    B -->|"1 gap"| D["length 3, k = 1: 1"]
    B -->|"2 gaps"| E["length 3, k = 2: 4"]
    C -->|"2 gaps"| E
    C -->|"1 gap"| F["length 3, k = 3: 1"]
```

Notice the 4: it's 2 · 1 + 2 · 1. The arrows that leave a box have as many gaps together as the new length.

#### Algorithm

1. `arrays[1] = 1` for the length 1. `arrays[0]` is always 0.
2. For i = 2 to n, for k = i down to 1:
   `arrays[k] = k · arrays[k] + (i - k + 1) · arrays[k - 1]`, modulo 10^9 + 7.
3. Print `arrays[1]` to `arrays[n]`.

The second factor is i − k + 1, because the old array has k − 1 rounds: i − (k − 1) gaps.

#### Why it is correct

**Each array is built once.** From an array of length i, take away the last element v and lower all larger values by 1. That gives one array of length i − 1 and one v. Appending v again gives the array back.

**The order of the old elements stays the same.** Raising all values from v on keeps the chain in its order. So all old links except the one at the gap are unchanged.

**The gap.** The new element is at the right end of the array.

- From v − 1 to v: v is on the right, so this is no break.
- From v to v + 1: v + 1 is on the left, so this is a break.

In a gap in the middle, one old link is replaced by a non-break and a break, so by one break. If the old link was a break, the number stays the same. If not, it grows by 1. Before the 1, only the second link appears: one more break. After the largest number, only the first link appears: no new break.

**The direction of the loop.** The entry k needs the old values at k and k − 1. Going down, `arrays[k - 1]` has not been changed yet.

**The 30-second version to say to the interviewer:**

> "The number of rounds is one plus the number of v with v + 1 left of v. I call these breaks. I make an array longer by appending a last value v and shifting the larger values up. The new element is right of everything, so it's no break when I reach it and a break when I leave it. The number of breaks stays the same if I put v into an old break or at the end of the chain. That's k gaps for k rounds. The other i − k gaps add one. So I get a rule with two terms, and n² / 2 steps."

These counts are known as the **Eulerian numbers**.

#### Dry run

n = 4. One line for each step of the inner loop:

| i | k | Calculation | `arrays[1]` to `arrays[4]` afterwards |
|---|---|---|---|
| 1 | | start | 1, 0, 0, 0 |
| 2 | 2 | 2 · 0 + 1 · 1 = 1 | 1, 1, 0, 0 |
| 2 | 1 | 1 · 1 + 2 · 0 = 1 | 1, 1, 0, 0 |
| 3 | 3 | 3 · 0 + 1 · 1 = 1 | 1, 1, 1, 0 |
| 3 | 2 | 2 · 1 + 2 · 1 = 4 | 1, 4, 1, 0 |
| 3 | 1 | 1 · 1 + 3 · 0 = 1 | 1, 4, 1, 0 |
| 4 | 4 | 4 · 0 + 1 · 1 = 1 | 1, 4, 1, 1 |
| 4 | 3 | 3 · 1 + 2 · 4 = 11 | 1, 4, 11, 1 |
| 4 | 2 | 2 · 4 + 3 · 1 = 11 | 1, 11, 11, 1 |
| 4 | 1 | 1 · 1 + 4 · 0 = 1 | 1, 11, 11, 1 |

After i = 3 the row is Example 1, and after i = 4 it is Example 2.

#### Java code

```java title="Approach 3: add a last place (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long[] arrays = new long[n + 1];                    // arrays[k] = arrays of length i with k rounds
        arrays[1] = 1;                                      // i = 1; arrays[0] stays 0
        for (int i = 2; i <= n; i++) {
            for (int k = i; k >= 1; k--) {                  // downwards: arrays[k - 1] is still the old value
                arrays[k] = (k * arrays[k] + (i - k + 1) * arrays[k - 1]) % MOD;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(arrays[k]).append(' ');
        System.out.println(out);
    }
}
```

#### Time complexity

**O(n²)**. The inner loop has i steps, so there are 2 + 3 + … + n steps. For n = 5000 that is 12,502,499, each with two multiplications and one remainder. That's about a tenth of a second by the rough rule.

#### Space complexity

**O(n)**: one row. The output text has n numbers with at most 10 digits.

#### The bridge to the next approach

> "This answers the question. It has to go through all lengths, even if somebody asks for one k only. For that case I'd like a direct formula. The number of rounds counts breaks exactly. Maybe it's easier to count arrays where I plan k rounds, and some of them are not needed."

### Alternative: A direct formula with planned rounds

#### What I say out loud

> "I give every place of the array a label from 1 to k: the round in which I plan to collect it. There are k to the power n such plans, without any rule. Each array fits to several plans, and I know how many. Turning this around gives a formula for a single k."

#### Intuition

**A plan.** Every place gets a round from 1 to k. Then the array is fixed: the smallest numbers go to the places of round 1 from left to right, the next numbers to the places of round 2, and so on. For n = 3 and k = 2, the plan 2 1 2 gives the array 2 1 3:

```text
place              1   2   3
planned round      2   1   2
number             2   1   3        round 1: 1,   round 2: 2 3
```

There are k^n plans, 8 here. Several plans can give the same array, since a round may be empty.

**How many plans belong to one array?** A plan cuts the chain 1, …, n into k parts, with k − 1 cuts. At each break there must be a cut. An array with r rounds has r − 1 breaks, so k − r cuts are free. They can go into any of the n + 1 gaps of the chain, also several into one. That's sharing k − r equal things among n + 1 gaps: C(k − r + n, n) ways, as in [[cses-distributing-apples|Distributing Apples]].

For n = 3, k = 2: the array with 1 round has C(4, 3) = 4 plans, and each of the 4 arrays with 2 rounds has 1. Together 4 + 4 = 8 = 2^3.

**Turning it around.** The answer is

```text
arrays[k] = k^n  -  C(n+1, 1) · (k-1)^n  +  C(n+1, 2) · (k-2)^n  -  ...
```

with alternating signs, as long as the base is positive.

#### Algorithm

1. `plans[k]` = k^n for k = 1 to n.
2. `sign[j]` = (−1)^j · C(n + 1, j), each one from the one before.
3. `arrays[k]` = the sum of `sign[j] · plans[k - j]` for j = 0 to k − 1.

#### Why it is correct

The part about the number of plans showed

```text
k^n  =    arrays[1] · C(k-1+n, n)
        + arrays[2] · C(k-2+n, n)
        + ...
        + arrays[k] · C(n, n)
```

Now I remove the free cuts gap by gap. Think of the n + 1 gaps of the chain. In a plan, each gap holds some number of free cuts. I only want the plans without any free cut, because each array with exactly k rounds has one of these.

This is inclusion-exclusion over the gaps ([[cses-prime-multiples|Prime Multiples]] explains the idea). Choose j of the n + 1 gaps, and demand at least one free cut in each. Taking one cut away from each of them leaves the plans of the same array with k − j rounds. So for all arrays together, there are (k − j)^n of them. The sum over all choices with the sign (−1)^j counts a plan without free cuts once. A plan with free cuts in b ≥ 1 gaps is counted by all subsets of these gaps, with alternating signs, and that gives 0.

#### Dry run

n = 4: `plans` = 1, 16, 81, 256 and `sign` = 1, −5, 10, −10, 5.

| k | Sum | `arrays[k]` |
|---|---|---|
| 1 | 1 · 1 | 1 |
| 2 | 1 · 16 − 5 · 1 | 11 |
| 3 | 1 · 81 − 5 · 16 + 10 · 1 | 11 |
| 4 | 1 · 256 − 5 · 81 + 10 · 16 − 10 · 1 | 1 |

The program holds −5 and −10 as remainders, 1000000002 and 999999997.

#### Java code

```java title="Alternative: a direct formula with planned rounds"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long[] plans = new long[n + 1];                     // plans[k] = k^n
        long[] sign = new long[n + 1];                      // sign[j] = (-1)^j * (n + 1 over j)
        sign[0] = 1;
        for (int k = 1; k <= n; k++) {
            plans[k] = power(k, n);
            sign[k] = (MOD - sign[k - 1]) * (n + 2 - k) % MOD * power(k, MOD - 2) % MOD;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) {
            long sum = 0;
            for (int j = 0; j < k; j++) sum = (sum + sign[j] * plans[k - j]) % MOD;
            out.append(sum).append(' ');
        }
        System.out.println(out);
    }

    /** base^e modulo MOD. */
    static long power(long base, long e) {
        long result = 1;
        for (long square = base % MOD; e > 0; e >>= 1) {
            if ((e & 1) == 1) result = result * square % MOD;
            square = square * square % MOD;
        }
        return result;
    }
}
```

#### Time complexity

**O(n² + n log p)** with p = 10^9 + 7 for all k: the double loop has n(n + 1)/2 = 12,502,500 steps for n = 5000. For a single k it's only O(k · log p + k · log n), because one row of k terms is enough.

#### Space complexity

**O(n)** for the two arrays. For a single k, the terms can be computed one after another with O(1) space.

## 5. Comparison table

n = length of the array, p = 10^9 + 7. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. List all arrays (too slow) | O(n! · n²) | O(n! · n²) | O(n) |
| 2. Put in the largest number (too slow) | O(n³) | O(n³) | O(n²) |
| 3. Add a last place | O(n²) | O(n²) | O(n) |
| Alternative: planned rounds | O(n² + n log p) | O(n² + n log p) | O(n) |

The output text is not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. List all arrays (too slow) | The definition | Ends at about n = 10 | To check the others |
| 2. Put in the largest number (too slow) | The first step that comes to mind | One dimension too many | If you also need the place of the largest number |
| 3. Add a last place | Two terms, one row, short code | Needs the idea with the last place | The answer |
| Alternative: planned rounds | A single k without a table | Harder to prove | If only a few values of k are asked |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the breaks in the chain. If the new last place doesn't come to you, say Approach 2 first and ask what makes it expensive.

**Is it optimal?** The output has n numbers, so O(n) is a lower bound. The formula of the alternative has the form of a convolution, so a fast Fourier transform would bring all n counts down to O(n log n). For n = 5000, 12.5 million steps are enough, and I'd stop there.

**When another one is better in practice:** for one k and a large n, take the formula.

**Where to stop:** after Approach 3. If time is left, mention the symmetry: only the first half of the row has to be computed.

## 7. Interview script: code it and test it

### What I say while coding

> "`arrays[k]` belongs to the current length i. I start with length 1: one array, one round."

> "The array has the places 0 to n. Place 0 stays 0. So k = 1 needs no special case."

> "I go down with k. Otherwise I'd read the new value at k − 1."

> "The products are at most 5000 · 10^9, two of them. That's far below the limit of `long`, so one remainder per step is enough."

> "The output goes into one `StringBuilder`."

### Testing out loud

**A normal case, n = 3:** from the row 1, 1 I get for k = 3: 3 · 0 + 1 · 1 = 1. For k = 2: 2 · 1 + 2 · 1 = 4. For k = 1: 1. It prints 1 4 1. Correct.

**n = 1:** the loop doesn't start. It prints 1. Correct.

**n = 2:** k = 2 gives 2 · 0 + 1 · 1 = 1, and k = 1 stays 1. It prints 1 1, for the arrays 1 2 and 2 1. Correct.

**k = 1:** in each round it is 1 · `arrays[1]` + i · 0, so it stays 1. That's the sorted array.

**k = n:** the new last entry is n · 0 + 1 · 1 = 1 in each round. That's the falling array.

**Large n:** the sum of all counts must be n! modulo 10^9 + 7, and the row must be the same from both sides. My tests check both for n = 5000, and also the second and the third count against closed formulas.

**Official tests:** the site stores six of the eight CSES tests, up to n = 666. Approaches 2 and 3 and the alternative pass all of them. Approach 1 passes the five with n up to 5; I did not run it on n = 666.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Breaks in the chain, the row for n = 3, symmetry |
| Listing | 2 min | Name it and move on |
| Largest number | 6 min | Rule with the place, n³ |
| Last place | 12 min | The four gaps for 2 3 1, count k and i − k |
| Code | 5 min | One row, downwards |
| Test | 4 min | n = 1, 2, 3, the sum n! |
| Challenges and follow-ups | 10 min | The proof, a single k |
| Reserve | 2 min | |

**Where the time should go:** into the table with the four gaps. The code is five lines.

**If you get stuck:**

1. Go back to one array and write its chain with breaks.
2. If the largest number needs too much memory, ask what else you could add: the smallest number, the first place, the last place.
3. If you can't prove the factors, check them with the sum: k + (i − k) = i, because an old array gives i new ones.

## 9. Interviewer challenges

### About the idea

#### Why is the number of rounds enough in Approach 3, but not in Approach 2?

**What they are testing:** whether you understand what a state must contain.

**How to reason:** which old links does the new element touch, and what do I know about them?

**What I say:** "The new largest number is linked to one element, the old largest number. Whether this link is a break depends on the place of that element, so I must store it. The new last element is right of all others. Its two links are the same in every array: no break on the way in, a break on the way out. What matters is only whether the gap was a break before. And how many gaps are breaks is exactly the number of rounds minus 1."

**Nuance:** a new first place would work as well. Then the link into the new element is a break, and the link out of it is none.

#### How do you check the rule without trusting your proof?

**What they are testing:** whether you can test a counting rule.

**How to reason:** find sums and symmetries that must hold.

**What I say:** "The counts for n must add up to n!. The rule keeps this: each array gives k + (i − k) = i new ones. The row must be symmetric, because an array read backwards has all breaks exchanged. And a program that lists all arrays confirms the rows up to n = 7."

**Nuance:** the sum alone is not enough. If I swap the two factors, the sum for n = 3 isn't 6 any more, but a mistake that moves a count to a neighbour would keep the sum.

### About the code

#### What happens if the inner loop runs upwards?

**What they are testing:** whether you know why the direction matters in a one-row table.

**How to reason:** which value of `arrays[k - 1]` does the rule need?

**What I say:** "The rule needs the count for the old length. Going up, `arrays[k - 1]` already belongs to the new length. For n = 3 the program then prints 1 4 4 instead of 1 4 1."

**Nuance:** I checked this output with the changed program. For n = 1 and k = 1 or 2 the numbers are still right, so the error shows up at the end of the row.

## 10. Follow-up questions the interviewer might ask

**"Only one k is asked, and n is up to 10^18."**
If k is small, use the formula with k terms: powers by fast exponentiation, and C(n + 1, j) from the one before. With n above the modulus, the factors are taken modulo p; j must stay below p. O(k · log n + k · log p) time, O(1) space.

**"All counts for n up to 10^5."**
Write the formula as a product of two polynomials: `sign` and `plans`. With a fast Fourier transform it takes O(n log n) time and O(n) space. [[cses-apples-and-bananas|Apples and Bananas]] explains the transform. The modulus 10^9 + 7 needs an extra step there, for example splitting the numbers or using several moduli.

**"What is the average number of rounds of a random array?"**
Reading backwards pairs k rounds with n + 1 − k rounds. So the average is (n + 1) / 2. O(1) time and space.

**"Many questions (n, k) with n up to 5000."**
Sort the questions by n. Build the row once, and answer each question when its length is reached. O(N² + q log q) for the largest n = N and q questions, with O(N + q) space.

**"The array is given, and two elements are swapped again and again."**
Then only the links next to the swapped values change, at most four of them. That's [[cses-collecting-numbers-ii|Collecting Numbers II]]: O(1) time per swap and O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Putting in the largest number and using only k.** The two arrays 2 3 1 and 2 1 3 both have 2 rounds. With a 4 put in, the first gives 3, 3, 2, 2 rounds for the four places, and the second 3, 3, 3, 2 (verified). So there's no rule from k alone.
- **Counting pairs of neighbouring places.** Breaks are about neighbouring *values*. For a single array that gives another number. The counts over all arrays are the same, but only because the places of an array form a permutation too.
- **Forgetting the gap at the end of the chain.** With k − 1 instead of k in the first factor, the sorted array would never be counted.

### Implementation mistakes

> [!MISTAKE] Running k upwards
> For n = 3 the program prints 1 4 4 instead of 1 4 1, and for n = 4 it prints 1 11 34 34 (verified).

- **Using i − k as the second factor.** The old array has k − 1 rounds, so it's i − k + 1. With i − k, n = 3 gives 1 1 0 (verified).
- **Swapping the two factors.** n = 3 gives 6 8 6 (verified).
- **Starting with `arrays[0] = 1`.** n = 3 gives 5 4 0 (verified).
- **In the formula: C(n, j) instead of C(n + 1, j).** n = 3 gives 1 5 6 (verified).
- **Negative remainders in the formula.** With `-sign[k - 1]` instead of `MOD - sign[k - 1]`, n = 4 is still right, but n = 13 prints negative numbers (verified).

## 12. Pattern recognition

**The pattern:** count permutations by a number that is made of links between neighbours. Build them step by step, and choose the step so that the change depends only on the count itself.

**Signals in the problem statement:**

- "For each k, count the permutations with exactly k …".
- The quantity is a sum over neighbours, such as breaks, runs or rounds.
- n is a few thousand, so n² is allowed, but no third dimension.

**Related problems in this list:**

- [[cses-collecting-numbers|Collecting Numbers]]: the rounds for one given array.
- [[cses-collecting-numbers-ii|Collecting Numbers II]]: the same with swaps.
- [[cses-permutation-inversions|Permutation Inversions]]: counts permutations by wrong pairs instead of breaks.
- [[cses-counting-permutations|Counting Permutations]]: puts in the largest number, and there the count of bad links is enough.
- [[cses-raab-game-ii|Raab Game II]]: another count of permutations with a closely related rule.

**Takeaway:** if a step needs too much information about the old object, try another step. The last place, the first place and the largest value are different choices.

## 13. 60-second revision card

**Key insight:** rounds = 1 + breaks in the chain 1, …, n. A new last value keeps the number of rounds in k gaps and raises it in the other i − k gaps.

**Invariant:** after round i, `arrays[k]` is the number of arrays of length i with k rounds.

**Complexity:** O(n²) time, O(n) space.

**Code skeleton:**

```java title="Collecting Numbers Distribution with one row"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        int n = Integer.parseInt(new BufferedReader(new InputStreamReader(System.in)).readLine().trim());
        long[] arrays = new long[n + 1];
        arrays[1] = 1;
        for (int i = 2; i <= n; i++) {
            for (int k = i; k >= 1; k--) arrays[k] = (k * arrays[k] + (i - k + 1) * arrays[k - 1]) % 1_000_000_007;
        }
        StringBuilder out = new StringBuilder();
        for (int k = 1; k <= n; k++) out.append(arrays[k]).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- k runs downwards.
- The second factor is i − k + 1.
- Place 0 stays 0.
- Check with the sum n! and the symmetry.

**What to say in one breath:** "A new round starts when v + 1 is left of v. I append a last value and shift the larger values up. Reaching the new element is never a break, leaving it always is. So k gaps keep the number of rounds, and i − k gaps add one. That gives k · old[k] + (i − k + 1) · old[k − 1]."
