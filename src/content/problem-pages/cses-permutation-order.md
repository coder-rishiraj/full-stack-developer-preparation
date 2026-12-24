---
problemId: cses-permutation-order
title: Permutation Order
source: cses
sourceUrl: https://cses.fi/problemset/task/3397
difficulty: medium
patterns: [mathematics, combinatorics, factorial-number-system, permutations]
relatedLessons: [a9-permutations, a1-arraylist, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

Write down all orders of the numbers 1 to n, sorted like words in a dictionary: compare the first number, then the second, and so on. The first line of this list has the number k = 1. There are two kinds of tests:

- `1 n k`: print the order that stands at line k.
- `2 n p_1 … p_n`: an order is given. Print its line number k.

**Example 1** (the CSES example)

```text
Input              Output
6
1 4 1              1 2 3 4
1 4 2              1 2 4 3
2 4 1 2 3 4        1
2 4 1 2 4 3        2
1 5 42             2 4 5 3 1
2 5 2 4 5 3 1      42
```

The last two tests belong together: the order 2 4 5 3 1 stands at line 42 of the list for n = 5.

**Example 2** (an extra example)

```text
Input              Output
2
1 4 15             3 2 1 4
2 4 3 2 1 4        15
```

For n = 4 the list has 24 lines. Six of them start with 1 and six start with 2. So line 15 is the third line that starts with 3. These lines are 3 1 2 4, then 3 1 4 2, then 3 2 1 4.

**What the problem statement guarantees**

- 1 ≤ t ≤ 1000 tests.
- 1 ≤ n ≤ 20.
- 1 ≤ k ≤ n!, where n! = 1 · 2 · … · n is the number of lines.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The number n is at most 20, which looks small. Compute 20! before you relax.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the list for n = 3, and the beginning of the list for n = 4. Look for groups.
3. Find line 15 for n = 4 without writing the lines before it.
4. Then do the opposite: take 3 2 1 4 and find its line number without the list.
5. Test with both examples, with n = 1, and with the last line for n = 20.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> How many lines start with the same number? What do the rest of these lines look like, if you cover the first number?

> [!HINT] Hint 2: the kind of tool you need
> For n numbers there are n blocks of (n − 1)! lines each. Count how many lines come before the wanted one. A division tells you the block, and the remainder tells you where you are inside the block. Then the same question starts again with n − 1 numbers.

> [!HINT] Hint 3: almost the whole plan
> Use k − 1, the number of lines before. Write it as d_1 · (n−1)! + d_2 · (n−2)! + … + d_n · 0!, where d_i is between 0 and n − i. You get the d's from the back: divide by 1, 2, 3, …, n and keep the remainders. Then d_i says: take the free number that has exactly d_i smaller free numbers. For the other direction, count for each place the smaller numbers to its right. That gives the same d's.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives the six expected lines
- [ ] `1 4 24` gives 4 3 2 1, and `1 1 1` gives 1
- [ ] Line 20! − 1 for n = 20 ends with 3 1 2
- [ ] I can say why I subtract 1 from k first
- [ ] I can say which number type I need for k, and for reading it

## 3. Interview script: understand the problem (≈3 min)

**Me:** The orders of 1 to n are sorted like words. Is "2 10" before or after "10 2"? As text, "10" would come first.

**Interviewer:** Compare the numbers, not the text. So 2 is before 10.

**Me:** Good. This matters as soon as n is 10 or more. And k starts at 1?

**Interviewer:** Yes, p(4, 1) is 1 2 3 4.

**Me:** Let me write the list for n = 3, to see its form.

```text
k = 1    1 | 2 3
k = 2    1 | 3 2
k = 3    2 | 1 3
k = 4    2 | 3 1
k = 5    3 | 1 2
k = 6    3 | 2 1
```

**Me:** There are blocks. Each first number has two lines, and inside a block the rest is again a sorted list, with the two numbers that are left.

**Interviewer:** How large can the list be?

**Me:** 20! is 2,432,902,008,176,640,000, about 2.4 · 10^18. The largest `long` is about 9.2 · 10^18, so k fits. But I can't walk through the list.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 20 | n² steps per test are only 400. But 20! lines are far too many. |
| k ≤ n! ≤ 2.43 · 10^18 | k fits into `long`, but not into `int`, and not exactly into `double`. |
| 1 ≤ k ≤ n! | The line always exists. I need no error case. |
| t ≤ 1000 | About 1000 · 400 = 4 · 10^5 steps in total. |
| Time limit 1 s | No problem for a method that jumps over blocks. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Numbers are compared as numbers | "Smaller" always means the normal order of numbers. |
| The first line is k = 1 | I will count the lines *before* the wanted one, which is k − 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| In a test of type 2 the numbers are a valid order of 1 to n | The statement writes p(n, k), so it is a line of the list. I don't check it. |
| Spaces at the end of a line don't matter | The usual way on CSES. |

### Edge cases I will keep in mind

- n = 1.
- The first line and the second line.
- The last line, k = n!.
- n = 20 with k = 20! and k = 20! − 1.

## 4. Think out loud: from first idea to best solution

> "Walking from line to line is correct but hopeless for 20!. The list has equal blocks, so I can jump over whole blocks. How many blocks I jump over at each place gives one digit. With these digits, both directions become the same small calculation."

### Approach 1: Walk from line to line (too slow)

#### What I say out loud

> "I start with 1, 2, …, n and compute the next line again and again. For type 1 I take k − 1 steps. For type 2 I count the steps until the given order appears. For that I need the rule for the next line."

#### Intuition

How does a dictionary list go on? It changes as little as possible, and as far to the right as possible. Take the line 1 4 3 2 for n = 4.

```text
1 | 4 3 2       behind the bar, the numbers fall: no larger order there
^               so this place must change
1 -> 2          the smallest larger number behind the bar
2 | 4 3 1       after the swap, the rest still falls
2 | 1 3 4       turn it around: the smallest order of the rest
```

Notice that the falling part at the end is the last line of its block. So the number in front of it has to grow.

#### Algorithm

One step to the next line:

1. From the right, find the first place i whose number is smaller than its right neighbour.
2. From the right, find the first number that is larger than the one at place i. Swap the two.
3. Turn around everything behind place i.

For type 1, do k − 1 steps from the first line. For type 2, count the steps until the line is equal to p.

#### Why it is correct

Behind place i the numbers fall, so no larger order is possible with the same beginning. The place i must get a larger number, and the smallest larger one gives the smallest change. After the swap, the rest still falls: the number that came in is smaller than all numbers left of it and larger than all right of it. Turned around, it is increasing, and that is the smallest order. So no line is skipped.

Such a place i exists for every line except the last one. The program never steps beyond the last line, since k ≤ n!.

#### Dry run

Example 2. The indices i and j count from 0.

| k | Line | i (number) | j (number) |
|---|---|---|---|
| 1 | 1 2 3 4 | 2 (3) | 3 (4) |
| 2 | 1 2 4 3 | 1 (2) | 3 (3) |
| 3 | 1 3 2 4 | 2 (2) | 3 (4) |
| 4 | 1 3 4 2 | 1 (3) | 2 (4) |
| 5 | 1 4 2 3 | 2 (2) | 3 (3) |
| 6 | 1 4 3 2 | 0 (1) | 3 (2) |
| 7 | 2 1 3 4 | 2 (3) | 3 (4) |
| 8 | 2 1 4 3 | 1 (1) | 3 (3) |
| 9 | 2 3 1 4 | 2 (1) | 3 (4) |
| 10 | 2 3 4 1 | 1 (3) | 2 (4) |
| 11 | 2 4 1 3 | 2 (1) | 3 (3) |
| 12 | 2 4 3 1 | 0 (2) | 2 (3) |
| 13 | 3 1 2 4 | 2 (2) | 3 (4) |
| 14 | 3 1 4 2 | 1 (1) | 3 (2) |
| 15 | 3 2 1 4 | | |

The places i and j in a row lead to the next row. The second test starts at the top again and finds 3 2 1 4 after the same 14 steps.

#### Java code

```java title="Approach 1: walk from line to line (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            int type = Integer.parseInt(line.nextToken()), n = Integer.parseInt(line.nextToken());
            if (type == 1) {
                for (int x : permutation(n, Long.parseLong(line.nextToken()))) out.append(x).append(' ');
                out.append('\n');
            } else {
                int[] p = new int[n];
                for (int i = 0; i < n; i++) p[i] = Integer.parseInt(line.nextToken());
                out.append(number(p)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The k-th permutation of 1..n: k - 1 steps from the first one. */
    static int[] permutation(int n, long k) {
        int[] p = first(n);
        for (long i = 1; i < k; i++) {
            step(p);
        }
        return p;
    }

    /** The number of p: step from the first permutation until p appears. */
    static long number(int[] p) {
        int[] now = first(p.length);
        long k = 1;
        while (!Arrays.equals(now, p)) {
            step(now);
            k++;
        }
        return k;
    }

    static int[] first(int n) {
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = i + 1;
        return p;
    }

    /** Changes p into the next permutation in lexicographical order. There must be one. */
    static void step(int[] p) {
        int i = p.length - 2;
        while (p[i] > p[i + 1]) i--;                        // behind place i, the numbers fall
        int j = p.length - 1;
        while (p[j] < p[i]) j--;                            // the smallest larger number behind place i
        swap(p, i, j);
        for (int l = i + 1, r = p.length - 1; l < r; l++, r--) swap(p, l, r);
    }

    static void swap(int[] p, int i, int j) {
        int x = p[i];
        p[i] = p[j];
        p[j] = x;
    }
}
```

#### Time complexity

**O(n · k)** per test, since a step looks at n places at most. For n = 20 and k = 20! that is more than 10^18 steps. At a rough 10^8 simple steps per second, this takes centuries.

#### Space complexity

**O(n)** for the current line.

#### The bridge to the next approach

> "In the table, the lines 1 to 6 all start with 1, and the lines 7 to 12 all start with 2. I know in advance that each first number has 3! = 6 lines. So for k = 15 I can jump over 6 and 6 lines without looking at them."

### Approach 2: Jump over whole blocks

#### What I say out loud

> "For the first place I try the numbers in increasing order. Each has (n − 1)! lines. While k is larger than that, I jump over the block and subtract its size. Otherwise the wanted line is inside this block, and I fix the number. Then the same for the next place, with the numbers that are left. For the other direction I add up the blocks that lie before p."

#### Intuition

```mermaid title="Line 15 for n = 4: only a few blocks are looked at"
flowchart TD
    R["k = 15"] --> A["1 …: 6 lines, jump, k = 9"]
    R --> B["2 …: 6 lines, jump, k = 3"]
    R --> C["3 …: 6 lines, take"]
    R --> D["4 …: not looked at"]
    C --> E["3 1 …: 2 lines, jump, k = 1"]
    C --> F["3 2 …: 2 lines, take"]
    C --> G["3 4 …: not looked at"]
    F --> H["3 2 1 …: 1 line, take"]
    H --> I["3 2 1 4"]
```

Notice how k shrinks. At each level it is the line number inside the current block. This is the search tree of all [[a9-permutations|permutations]], but only one way down is followed.

#### Algorithm

For type 1, with `block` = n!:

1. At place i (from 0), set `block = block / (n - i)`. That's (n − i − 1)!, the number of orders of the rest.
2. Go through the free numbers x in increasing order. If k ≤ `block`, take x and go to the next place. Otherwise subtract `block` from k and try the next x.

For type 2, with k = 1:

1. Compute `block` in the same way.
2. For each free number that is smaller than `p[i]`, add `block` to k. Then mark `p[i]` as used.

#### Why it is correct

**Invariant for type 1:** the wanted line begins with the numbers that are fixed so far, and it is line k among the lines with this beginning. At first nothing is fixed, so it's true. The lines with this beginning are ordered by their next number, and each next number has `block` lines. If k is larger than `block`, the wanted line is in a later block, and there its line number is smaller by `block`. If not, it is in this block. At the end, one line is left.

**Type 2:** a line stands before p exactly if, at the first place where they differ, it has a smaller number. For place i, these are the lines with the same numbers before i, a smaller free number at i, and any order behind it. That's `block` lines for each smaller free number. Adding 1 for p itself gives its line number.

#### Dry run

`1 4 15`:

| Place | Try | `block` | k | Decision |
|---|---|---|---|---|
| 1 | 1 | 6 | 15 | jump, k = 9 |
| 1 | 2 | 6 | 9 | jump, k = 3 |
| 1 | 3 | 6 | 3 | take 3 |
| 2 | 1 | 2 | 3 | jump, k = 1 |
| 2 | 2 | 2 | 1 | take 2 |
| 3 | 1 | 1 | 1 | take 1 |
| 4 | 4 | 1 | 1 | take 4 |

`2 4 3 2 1 4`:

| Place | `p[i]` | Smaller free numbers | `block` | k afterwards |
|---|---|---|---|---|
| 1 | 3 | 1, 2 | 6 | 1 + 12 = 13 |
| 2 | 2 | 1 | 2 | 13 + 2 = 15 |
| 3 | 1 | none | 1 | 15 |
| 4 | 4 | none | 1 | 15 |

#### Java code

```java title="Approach 2: jump over whole blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            int type = Integer.parseInt(line.nextToken()), n = Integer.parseInt(line.nextToken());
            if (type == 1) {
                for (int x : permutation(n, Long.parseLong(line.nextToken()))) out.append(x).append(' ');
                out.append('\n');
            } else {
                int[] p = new int[n];
                for (int i = 0; i < n; i++) p[i] = Integer.parseInt(line.nextToken());
                out.append(number(p)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The k-th permutation of 1..n: skip whole blocks until the k-th one is inside the block. */
    static int[] permutation(int n, long k) {
        boolean[] used = new boolean[n + 1];
        int[] p = new int[n];
        long block = factorial(n);
        for (int i = 0; i < n; i++) {
            block /= n - i;                                 // (n - i - 1)! permutations per choice
            for (int x = 1; x <= n; x++) {
                if (used[x]) continue;
                if (k <= block) {
                    used[x] = true;
                    p[i] = x;
                    break;
                }
                k -= block;
            }
        }
        return p;
    }

    /** The number of p: 1 plus all blocks that lie before p. */
    static long number(int[] p) {
        int n = p.length;
        boolean[] used = new boolean[n + 1];
        long block = factorial(n), k = 1;
        for (int i = 0; i < n; i++) {
            block /= n - i;
            for (int x = 1; x < p[i]; x++) {
                if (!used[x]) k += block;
            }
            used[p[i]] = true;
        }
        return k;
    }

    static long factorial(int n) {
        long f = 1;
        for (int i = 2; i <= n; i++) f *= i;
        return f;
    }
}
```

#### Time complexity

**O(n²)** per test: for each of the n places, at most n numbers are tried. That's at most 400 steps, and 400,000 for all 1000 tests.

#### Space complexity

**O(n)** for the marks and the line.

#### The bridge to the next approach

> "This is fast enough. What can be better? Subtracting the same block up to 19 times is a division. The number of jumps at a place is the quotient, and the remainder goes on to the next place. In the example the numbers of jumps are 2, 1, 0, 0. And type 2 adds up blocks with the same numbers 2, 1, 0, 0. So these digits describe the line completely. If I work with the digits, both directions are one idea, and I don't even need the factorials."

### Approach 3: The digits of k − 1 (recommended)

#### What I say out loud

> "I count from 0, so I use k − 1, the number of lines before the wanted one. At each place, the digit says how many free numbers are smaller than the one I take. I get the digits from the back by dividing by 1, 2, 3 and so on. Then I take numbers out of a sorted list. For the other direction I count the smaller numbers on the right, and put the digits together again."

#### Intuition

**Digits.** Think of a clock. 10,000 seconds are 2 hours, 46 minutes and 40 seconds. You divide by 60, keep the remainder as seconds, and divide the rest by 60 again. Here it's the same, but every digit has its own limit. For n = 4:

```text
place                      1        2        3        4
free numbers               4        3        2        1
possible digits          0..3     0..2     0..1       0
worth of one           6 lines  2 lines  1 line    1 line

14 = 15 - 1    =         2 · 6 +  1 · 2  + 0 · 1  + 0 · 1
```

This way to write numbers is called the **factorial number system**. The digits 2 1 0 0 are the jumps from Approach 2.

**From a digit to a number.** The digit d means that exactly d free numbers are smaller. If the free numbers are in a sorted list with indices from 0, this is the number at index d.

**From the back.** The place with c free numbers has a digit from 0 to c − 1. One step at the place before it is worth c steps here. So `rest % c` is the digit, and `rest / c` belongs to the places before.

#### Algorithm

For type 1:

1. `rest = k - 1`.
2. For c = 1, 2, …, n: the digit of place n − c (from 0) is `rest % c`. Then `rest = rest / c`.
3. Put 1 to n into a sorted list. For each place, remove the number at the index given by the digit, and append it to the result.

For type 2:

1. `before` = 0.
2. For each place i from the left: `smaller` = how many numbers to the right of i are smaller than `p[i]`. Set `before = before * (n - i) + smaller`.
3. The answer is `before + 1`.

#### Why it is correct

**The digits are the numbers of jumps.** The last c places have c! possible orders. Each of them is fixed by the digit d of the first of these places and by the position inside the block of (c − 1)! lines. So

```text
lines before  =  d_1 · (n-1)!  +  d_2 · (n-2)!  +  ...  +  d_n · 0!
```

with d_i = the number of smaller free numbers at place i. Approach 2 has shown this sum.

**Dividing from the back finds them.** I write the sum with brackets: every block size contains the later ones as a factor. For n = 4 it is

```text
((d_1 · 3 + d_2) · 2 + d_3) · 1 + d_4
```

The last digit is always 0, and it is the remainder modulo 1. Then the remainder modulo 2 is d_3, as d_3 < 2 and everything else is a multiple of 2. After dividing by 2, the remainder modulo 3 is d_2, and so on. Each digit is smaller than its divisor, so the remainder is exactly the digit.

**Type 2** computes the same brackets from the inside to the outside. The free numbers at place i are the ones at place i and to its right. So "smaller and to the right" is the same as "smaller and free".

**No overflow.** After each place, `before` is the number of beginnings of this length that stand before the beginning of p. It is at most 20! − 1, and 20! < 2^63.

**The 30-second version to say to the interviewer:**

> "All lines with the same beginning form a block, and its size is a factorial. So a line is described by one digit per place: how many free numbers are smaller than the one that is taken. The number of lines before it is the sum of digit times factorial. To get the digits, I take k − 1 and divide by 1, 2, 3, up to n. The remainders are the digits from the back. Then I pick from a sorted list. In the other direction I count smaller numbers on the right and multiply back."

#### Dry run

`1 4 15`: `rest` starts with 14.

| c | `rest` | Digit = `rest % c` | For place | `rest / c` |
|---|---|---|---|---|
| 1 | 14 | 0 | 4 | 14 |
| 2 | 14 | 0 | 3 | 7 |
| 3 | 7 | 1 | 2 | 2 |
| 4 | 2 | 2 | 1 | 0 |

| Place | Free numbers | Digit | Taken |
|---|---|---|---|
| 1 | 1 2 3 4 | 2 | 3 |
| 2 | 1 2 4 | 1 | 2 |
| 3 | 1 4 | 0 | 1 |
| 4 | 4 | 0 | 4 |

`2 4 3 2 1 4`: `before` starts with 0.

| Place | `p[i]` | Smaller on the right | `before` |
|---|---|---|---|
| 1 | 3 | 2 | 0 · 4 + 2 = 2 |
| 2 | 2 | 1 | 2 · 3 + 1 = 7 |
| 3 | 1 | 0 | 7 · 2 + 0 = 14 |
| 4 | 4 | 0 | 14 · 1 + 0 = 14 |

The answer is 14 + 1 = 15. Compare the last column with the column `rest` above: 14, 14, 7, 2 is the same way in the other direction.

#### Java code

```java title="Approach 3: the digits of k − 1 (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            int type = Integer.parseInt(line.nextToken()), n = Integer.parseInt(line.nextToken());
            if (type == 1) {
                for (int x : permutation(n, Long.parseLong(line.nextToken()))) out.append(x).append(' ');
                out.append('\n');
            } else {
                int[] p = new int[n];
                for (int i = 0; i < n; i++) p[i] = Integer.parseInt(line.nextToken());
                out.append(number(p)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** The k-th permutation of 1..n. */
    static int[] permutation(int n, long k) {
        long rest = k - 1;                                  // how many permutations come before it
        int[] digit = new int[n];
        for (int choices = 1; choices <= n; choices++) {    // from the last place to the first
            digit[n - choices] = (int) (rest % choices);
            rest /= choices;
        }
        List<Integer> free = new ArrayList<>();
        for (int x = 1; x <= n; x++) free.add(x);           // increasing at all times
        int[] p = new int[n];
        for (int i = 0; i < n; i++) {
            p[i] = free.remove(digit[i]);
        }
        return p;
    }

    /** The number of p. */
    static long number(int[] p) {
        int n = p.length;
        long before = 0;                                    // how many permutations come before p
        for (int i = 0; i < n; i++) {
            int smaller = 0;                                // the digit: smaller numbers that are still free
            for (int j = i + 1; j < n; j++) {
                if (p[j] < p[i]) smaller++;
            }
            before = before * (n - i) + smaller;
        }
        return before + 1;
    }
}
```

`digit` is an `int` array, so `free.remove(digit[i])` removes by index. With an `Integer` object, `remove` would look for the value instead.

#### Time complexity

**O(n²)** per test. The divisions are n steps. Removing from an `ArrayList` moves up to n entries, and counting smaller numbers looks at n(n − 1) / 2 pairs, which is 190 for n = 20. For 1000 tests that is below 4 · 10^5 steps.

#### Space complexity

**O(n)** for the digits and the list.

## 5. Comparison table

All costs are for one test. n = how many numbers, k = the line number. Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk from line to line (too slow) | O(n · k) | O(n · n!) | O(n) |
| 2. Jump over whole blocks | O(n²) | O(n²) | O(n) |
| 3. The digits of k − 1 | O(n²) | O(n²) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk from line to line (too slow) | Uses only the next-line rule | More than 10^18 steps for n = 20 | If you need all lines, one after another |
| 2. Jump over whole blocks | Follows directly from the picture of the blocks | Needs factorials; two loops that look different | If you find it easier to explain; it's fast enough |
| 3. The digits of k − 1 | One idea for both directions, no factorials | Needs the step to digits | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Start with the blocks of Approach 2, since the digits come from there. If you feel unsure about the digits, Approach 2 is a complete answer as well.

**Is it optimal?** A test has n numbers to read or to print, so O(n) is a lower bound. O(n²) with n = 20 is a few hundred steps. For a large n, a Fenwick tree could find and count free numbers in O(log n), but then k would be far too large for a `long`.

**When another one is better in practice:** if you need the lines k, k + 1, k + 2, … one after another, compute the first one with the digits and continue with the step from Approach 1.

**Where to stop:** after Approach 3. The data structure for large n is worth one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "First I subtract 1 from k. From then on I count the lines before the wanted one."

> "I read k with `Long.parseLong`. Some fast readers give numbers as `double`, and that's exact only up to 2^53, about 9 · 10^15."

> "The loop over `choices` starts at 1. That's the last place, where only one number is left. The digit there is always 0."

> "The list stays sorted, because `remove` moves the later entries one place to the left."

> "In the other direction I multiply first and then add the digit."

### Testing out loud

**A normal case, `1 5 42`:** 41 lines come before. Dividing by 1, 2, 3, 4, 5 gives the remainders 0, 1, 2, 2, 1. So the digits from the left are 1 2 2 1 0. From 1 2 3 4 5 I take index 1, which is 2. From 1 3 4 5 index 2 is 4. From 1 3 5 index 2 is 5. From 1 3 index 1 is 3. Then 1 is left. It prints 2 4 5 3 1. Correct.

**The way back, `2 5 2 4 5 3 1`:** the smaller numbers on the right are 1, 2, 2, 1, 0. `before` goes 1, 6, 20, 41, 41. It prints 42. Correct.

**n = 1:** `1 1 1` has `rest` = 0, the digit 0, and prints 1. `2 1 1` prints 0 + 1 = 1. Correct.

**The first and the second line for n = 4:** for k = 1 all digits are 0, so I always take the smallest number: 1 2 3 4. For k = 2, `rest` is 1. The remainder modulo 2 is 1, so place 3 gets the digit 1: 1 2 4 3. Correct.

**The last line, `1 4 24`:** `rest` = 23 gives the remainders 0, 1, 2, 3. These are the largest digits, so I always take the largest number: 4 3 2 1. The way back gives 3, 11, 23, 23, so 24. Correct.

**n = 20:** for k = 20! all digits are at their limit, and it prints 20 19 … 2 1. For k = 20! − 1 only the digit of place 19 changes from 1 to 0. So the last two numbers are 1 2 instead of 2 1. And 20 19 … 1 gives 2432902008176640000. Correct.

**Official tests:** the site stores two of the four CSES tests. They ask for all lines up to n = 6, in both directions. All programs on this page pass them. The large values are covered by my own tests, which compute the line number with `BigInteger` from the definition.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order of numbers, k starts at 1, size of 20! |
| Walking | 4 min | The rule for the next line, why it's too slow |
| Blocks | 8 min | Write the list for n = 3, jump to line 15 by hand |
| Digits | 8 min | k − 1, dividing from the back, the way back |
| Code | 9 min | Two functions |
| Test | 5 min | Both directions of one example, first and last line |
| Challenges and follow-ups | 6 min | Overflow, repeated numbers |
| Reserve | 2 min | |

**Where the time should go:** into the blocks. If you can find line 15 by hand, you can write the program.

**If you get stuck:**

1. Write the list for n = 3 and cover the first column.
2. If the digits confuse you, write Approach 2. It's as fast.
3. If you are off by one, test k = 1 and k = n! by hand. In almost all cases, k − 1 was forgotten or done twice.

## 9. Interviewer challenges

### About the idea

#### Why does every number from 0 to n! − 1 have exactly one row of digits?

**What they are testing:** whether you trust the number system for a reason.

**How to reason:** count the rows of digits, and use that the division gives one result.

**What I say:** "The division from the back gives one digit row for each number, and multiplying back gives the number again. So different numbers have different rows. There are n · (n − 1) · … · 1 = n! possible rows, and n! numbers from 0 to n! − 1. So every row is used exactly once."

**Nuance:** the same argument shows that every digit row belongs to exactly one line of the list. That's why the way there and the way back fit together.

#### What changes if you forget to subtract 1?

**What they are testing:** whether you know what goes wrong at the borders.

**How to reason:** try the first and the last line.

**What I say:** "Every answer is then the next line. For k = 1 and n = 4 it prints 1 2 4 3. For the last line, k = 24, the digits overflow. The leading part is lost, and it prints 1 2 3 4."

**Nuance:** I checked both outputs with the changed program. In Approach 2 there is no k − 1, but there the comparison must be `k <= block`. With `<` it fails for each line that is the last one of a block.

### About the code

#### Which overflow can happen in your program?

**What they are testing:** whether you computed the largest value.

**How to reason:** find the largest number that appears on the way.

**What I say:** "`before` is never larger than 20! − 1, about 2.4 · 10^18, and a `long` goes up to about 9.2 · 10^18. For n = 21 it would fail, because 21! is about 5.1 · 10^19. The more dangerous place is the input. If k is read as a `double`, 20! − 1 becomes 20!."

**Nuance:** I tested that. Read through a `double`, line 20! − 1 is printed as 20 19 … 3 2 1 instead of 20 19 … 3 1 2. The value 20! itself is read correctly, because it is a multiple of 2^18.

## 10. Follow-up questions the interviewer might ask

**"What if n is up to 10^5, and the order is given by its digits instead of k?"**
Then finding the d-th free number and counting smaller free numbers are the slow parts. A Fenwick tree does both in O(log n). O(n log n) time and O(n) space. [[cses-list-removals|List Removals]] shows the search for the d-th free number.

**"Give me the line that is 1000 lines after a given one."**
Compute the line number, add 1000, and go back. O(n²) time and O(n) space. For a distance of 1, the step from Approach 1 takes only O(n).

**"What if numbers may be repeated, such as 1 1 2 3?"**
Then a block has as many lines as the rest has different orders. That's a factorial divided by the factorials of the counts. With at most n different values per place, it takes O(n²) block sizes and O(n) space. The block sizes are the counts from [[cses-creating-strings-ii|Creating Strings II]].

**"Pick a random order, each with the same chance."**
Pick each digit at random: a number from 0 to c − 1 for a place with c free numbers. Every row of digits has the same chance, and so has every line. O(n²) with the list. Swapping the chosen number to the front instead of removing it makes it O(n); this is known as the Fisher–Yates shuffle.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the digit as the number.** The digit 1 at place 2 doesn't mean the number 1 or 2. It means "one free number is smaller".
- **Counting smaller numbers that are already used.** In type 2, only free numbers count. Without this check, Approach 2 gives 18 instead of 15 for 3 2 1 4 (verified).
- **Thinking that n ≤ 20 allows trying everything.** That holds for subsets, where 2^20 is about a million. The number of orders is 20!.

### Implementation mistakes

> [!MISTAKE] Replacing `remove` by a swap with the last number
> Removing by swapping is faster, but the list is not sorted any more. For `1 4 2` it prints 1 4 2 3 instead of 1 2 4 3 (verified). `1 4 15` still comes out right, so one example is not enough.

- **Forgetting k − 1.** `1 4 15` prints 3 2 4 1, which is line 16 (verified).
- **Forgetting + 1 at the end.** `2 4 1 2 3 4` prints 0 (verified).
- **`k < block` in Approach 2.** `1 4 15` prints 3 2 4 1 instead of 3 2 1 4 (verified).
- **`int` for the factorials.** 12! still fits into an `int`, but 13! doesn't. For `1 13 6227020800`, Approach 2 prints thirteen zeros (verified).
- **Reading k as a `double`.** See the challenge about overflow.

## 12. Pattern recognition

**The pattern:** find the k-th object of a sorted list without building the list. Fix the object place by place. For each choice, count how many objects begin like this, and jump over them. The way back adds up the same counts.

**Signals in the problem statement:**

- "The k-th … in lexicographical order", or "at which position does it stand".
- The list is far too long, but one can compute how many objects share a beginning.
- k is as large as a `long` allows.

**Related problems in this list:**

- [[nc-permutations|Permutations]]: builds all orders, the tree in which this page follows one way.
- [[cses-creating-strings|Creating Strings]]: prints the whole sorted list, with repeated letters.
- [[cses-creating-strings-ii|Creating Strings II]]: counts the orders with repeated letters, the block sizes for the harder version.
- [[cses-list-removals|List Removals]]: removes the d-th free entry fast.
- [[cses-permutation-inversions|Permutation Inversions]]: uses the same digits; their sum is the number of inversions.
- [[cses-digit-queries|Digit Queries]]: jumps over blocks of numbers with the same length.

**Takeaway:** if you can count the objects with a given beginning, you can jump to the k-th one, and you can say where a given one stands.

## 13. 60-second revision card

**Key insight:** a line is described by one digit per place: how many free numbers are smaller than the chosen one. The digits are k − 1, written in the factorial number system.

**Invariant:** going back, after place i, `before` is the number of different beginnings of length i that stand before the beginning of p.

**Complexity:** O(n²) per test, O(n) space.

**Code skeleton:**

```java title="Permutation Order with the digits of k − 1"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int t = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        while (t-- > 0) {
            StringTokenizer line = new StringTokenizer(in.readLine());
            int type = Integer.parseInt(line.nextToken()), n = Integer.parseInt(line.nextToken());
            if (type == 1) {
                for (int x : permutation(n, Long.parseLong(line.nextToken()))) out.append(x).append(' ');
                out.append('\n');
            } else {
                int[] p = new int[n];
                for (int i = 0; i < n; i++) p[i] = Integer.parseInt(line.nextToken());
                out.append(number(p)).append('\n');
            }
        }
        System.out.print(out);
    }

    static int[] permutation(int n, long k) {
        int[] p = new int[n];
        k--;
        for (int c = 1; c <= n; c++, k /= c - 1) p[n - c] = (int) (k % c);
        List<Integer> free = new ArrayList<>();
        for (int x = 1; x <= n; x++) free.add(x);
        for (int i = 0; i < n; i++) p[i] = free.remove(p[i]);
        return p;
    }

    static long number(int[] p) {
        long before = 0;
        for (int i = 0; i < p.length; i++) {
            int smaller = 0;
            for (int j = i + 1; j < p.length; j++) if (p[j] < p[i]) smaller++;
            before = before * (p.length - i) + smaller;
        }
        return before + 1;
    }
}
```

**Main traps:**

- k − 1 at the start, + 1 at the end.
- The list must stay sorted.
- k needs `long`, also while reading.
- Count only smaller numbers on the right.

**What to say in one breath:** "Lines with the same beginning form blocks of factorial size. I take k − 1 and divide by 1, 2, up to n. The remainders are digits from the back, and each digit says how many free numbers to skip. For the other direction, I count the smaller numbers on the right of each place and multiply the digits back together."
