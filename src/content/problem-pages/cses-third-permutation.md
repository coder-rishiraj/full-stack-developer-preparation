---
problemId: cses-third-permutation
title: Third Permutation
source: cses
sourceUrl: https://cses.fi/problemset/task/3422
difficulty: medium
patterns: [construction, local-repair, randomized, permutation-cycles]
relatedLessons: [a9-permutations, a9-constraint-backtracking, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A permutation of size n contains each number from 1 to n once. You get two permutations a and b. At every place, their numbers are different. Print a third permutation c. At every place, c must differ from a and also from b. If there is no such c, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

```text
Input          Output
5              3 2 5 4 1
1 3 2 5 4
4 1 3 2 5
```

Look at the first column: 1, 4 and 3 are three different numbers. The same is true for every other column.

**Example 2** (an extra example)

```text
Input          Output
5              3 5 1 2 4
1 2 3 4 5
2 1 4 5 3
```

Other answers are right too, for example `3 4 5 1 2`.

**What the problem statement guarantees**

- 2 ≤ n ≤ 10^5.
- a and b are permutations, and a_i ≠ b_i at every place.
- Any valid c is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a very short solution. It is easy to write it down and hard to believe that it always works.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve n = 2. Then solve n = 3 with a = `1 2 3` and b = `3 1 2`.
3. Solve Example 2 by hand. Do you get stuck near the end? What do you do then?
4. How many numbers are forbidden at one place? How many places forbid one number?
5. Before you code, say why your method can't get stuck.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each place forbids only two numbers, and each number is forbidden at only two places. For large n, almost everything is allowed. So a careless c is already nearly right. How would you repair the few wrong places?

> [!HINT] Hint 2: the kind of tool you need
> Start with any permutation, for example a copy of a. If the number at place i is wrong, exchange it with the number at some place j, so that both places are fine afterwards. Count the places j that don't work. How many can there be?

> [!HINT] Hint 3: almost the whole plan
> At most three places j don't work, and i itself is one of them. So for n ≥ 4, one of the first four places always works. Go through all places once and repair each wrong one with such an exchange. For n = 3, only one number is left for each place: 6 − a_i − b_i. For n = 2 there is no solution.

**Check yourself before revealing the walkthrough**

- [ ] n = 2 prints `IMPOSSIBLE`
- [ ] n = 3 works, where nothing can be chosen
- [ ] a = `1 2 3 4` and b = `2 1 4 3` works
- [ ] After an exchange, both places are right, not only one
- [ ] My program doesn't recurse 100,000 calls deep

## 3. Interview script: understand the problem (≈3 min)

**Me:** So in each column, all three numbers must be different, and c must use each number once. Is a allowed to be any order, or is it sorted?

**Interviewer:** Any order.

**Me:** If a weren't sorted, I could still sort the columns by a, solve that, and put the columns back. So the order of a doesn't matter for the difficulty.

**Interviewer:** Right.

**Me:** Let me take Example 2 and fill c from left to right with the smallest number that fits.

```text
place   1   2   3   4   5
a       1   2   3   4   5
b       2   1   4   5   3
c       3   4   1   2   ?      only 5 is left, but a has 5 here
```

**Me:** The first four places were easy. The last one is stuck, because no choice is left there. That's typical: the trouble comes at the end.

**Interviewer:** And when is it really impossible?

**Me:** For n = 2, both numbers are forbidden at both places. For larger n, I don't know yet. I expect that there is always an answer, since each place forbids only two numbers. I have to prove that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | About n log n steps are fine, n² = 10^10 is not. A recursion with depth n is dangerous. |
| n ≥ 2 | n = 1 can't occur. It would be impossible anyway, since a_1 ≠ b_1. |
| a_i ≠ b_i at every place | So exactly two different numbers are forbidden at each place, never only one. |
| Any valid c is accepted | I can start with any permutation and repair it. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| a can have any order | I must not mix up places and numbers. |
| c is also a permutation of 1 to n | Exchanging two numbers of c keeps it a permutation. Overwriting one doesn't. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input is valid, as the statement says | I don't check whether a and b are permutations. |
| A space at the end of the line is fine | The official answers have one too. |

### Edge cases I will keep in mind

- n = 2: the only impossible size.
- n = 3: exactly one number is left at each place.
- n = 4 with a = `1 2 3 4`, b = `2 1 4 3`: two pairs of numbers that swap.
- n = 4 with a = `1 2 3 4`, b = `2 3 4 1`: one circle, only two solutions.
- n = 6 with three pairs that swap.
- n = 100,000.

## 4. Think out loud: from first idea to best solution

> "Filling from left to right works until the last few places. Going back and trying again would solve that. A random permutation is right surprisingly often. But best of all is to repair a wrong place directly, because very few exchanges are bad."

### Approach 1: Fill the places and go back when stuck (too slow)

#### What I say out loud

> "I fill c from left to right. At each place, I take the smallest number that is unused and not forbidden. If there is none, I go back to the place before and take the next number there."

#### Intuition

This is **backtracking**. In Example 2, it repairs the end like this:

```text
place      1  2  3  4  5
           3  4  1  2  -     5 is left, forbidden: go back
           3  4  2  1  -     5 is left, forbidden: go back
           3  4  5  1  2     done
```

Notice that places 1 and 2 never change. Only the last three places are filled again.

#### Algorithm

1. At place i, go through the numbers 1 to n. Skip used and forbidden ones.
2. Put the number there and fill the rest.
3. If the rest can't be filled, free the number and try the next one.
4. If nothing works at the first place, print `IMPOSSIBLE`.

#### Why it is correct

It places only allowed, unused numbers. It gives up a number only after all ways to fill the rest have failed. So it finds an answer if there is one.

#### Dry run

Example 2.

| Place | Forbidden | Number | What happened |
|---|---|---|---|
| 1 | 1, 2 | 3 | smallest allowed number |
| 2 | 2, 1 | 4 | 3 is used |
| 3 | 3, 4 | 1 | |
| 4 | 4, 5 | 2 | place 5 forbids 5, the only number left: go back |
| 3 | 3, 4 | 2 | no other number for place 4, so place 3 changes |
| 4 | 4, 5 | 1 | again only 5 is left: go back |
| 3 | 3, 4 | 5 | |
| 4 | 4, 5 | 1 | |
| 5 | 5, 3 | 2 | complete |

The program placed 9 numbers for 5 places.

#### Java code

```java title="Approach 1: fill the places and go back when stuck (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = read(in, n), b = read(in, n);
        int[] c = new int[n];
        if (!fill(0, a, b, c, new boolean[n + 1])) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder out = new StringBuilder();
        for (int v : c) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Fills place i and all later places with the numbers that are not used. */
    static boolean fill(int i, int[] a, int[] b, int[] c, boolean[] used) {
        if (i == c.length) return true;
        for (int v = 1; v <= c.length; v++) {
            if (used[v] || v == a[i] || v == b[i]) continue;
            used[v] = true;
            c[i] = v;
            if (fill(i + 1, a, b, c, used)) return true;
            used[v] = false;
        }
        return false;
    }

    static int[] read(BufferedReader in, int n) throws IOException {
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = Integer.parseInt(st.nextToken());
        return p;
    }
}
```

`BufferedReader` with a `StringTokenizer` reads the 200,000 numbers quickly.

#### Time complexity

**O(n²)** in the worst case. That may surprise you, because backtracking is often exponential. Here it never goes far back. When four places and four numbers are left, there is always a way to finish; Approach 3 shows why. So only the last four places can be tried again, with fewer than 100 placements. I compared this with all inputs for n up to 8 where a is sorted: no choice before the fourth-last place was ever taken back.

The n² comes from looking for the smallest unused number: at place i, the loop passes over up to i used numbers.

The real problem is the depth. The recursion is n calls deep. With n = 20,000 the program finished on my laptop. With n = 100,000 it ended with a `StackOverflowError`.

#### Space complexity

**O(n)** for the marks and for the n calls on the stack.

#### The bridge to the next approach

> "So almost any choice is fine, and the search is hardly used. Then why choose at all? I could take a random permutation and look whether it fits. How often does that work?"

### Approach 2: Shuffle until it fits

#### What I say out loud

> "I shuffle the numbers and test all places. If a place is wrong, I shuffle again. Each place is wrong with probability 2 / n, so on average only two places are wrong, no matter how large n is. So it's quite likely that none is wrong."

#### Intuition

There are n places, and each one is wrong with probability 2 / n. So the average number of wrong places is n · 2 / n = 2. If the places were independent, the chance of no wrong place would be (1 − 2/n)^n. For large n, this is about e^−2 ≈ 0.135. So about one shuffle in 7.4 should fit.

```text
n      permutations   that fit at least   tries on average at most
3                 6                   1                         6
4                24                   2                        12
5               120                  12                        10
6               720                  80                         9
7              5040                 578                       8.7
```

I counted these with a program over all possible pairs of a and b. Notice that n = 4 is the worst one, and then the number of tries falls towards 7.4.

#### Algorithm

1. If n = 2, print `IMPOSSIBLE`. Otherwise the loop would never end.
2. Shuffle c with the method of Fisher and Yates: from the last place to the first one, exchange with a random place that is not behind it.
3. If c is equal to a or b at some place, shuffle again.

#### Why it is correct

The program prints only a permutation that has passed the test at every place. Every permutation can come up in a shuffle, and Approach 3 proves that a fitting one exists for each n ≥ 3. So with real random numbers, the loop ends with probability 1.

This is a **Las Vegas** method: the answer is always right, only the time depends on chance.

#### Dry run

n = 4 with a = `1 2 3 4` and b = `2 3 4 1`. Only two of the 24 permutations fit: `3 4 1 2` and `4 1 2 3`.

| Try | c | Why it fails |
|---|---|---|
| 1 | 3 4 2 1 | 1 is in b at place 4 |
| 2 | 1 4 2 3 | 1 is in a at place 1 |
| 3 | 4 3 2 1 | 3 is in b at place 2 (and 1 more) |
| 4 | 2 3 4 1 | 2 is in b at place 1 (and 3 more) |
| 5 | 4 2 3 1 | 2 is in a at place 2 (and 2 more) |
| 6 | 4 2 1 3 | 2 is in a at place 2 |
| 7 | 1 2 3 4 | 1 is in a at place 1 (and 3 more) |
| 8 | 2 1 4 3 | 2 is in b at place 1 (and 1 more) |
| 9 | 2 3 4 1 | 2 is in b at place 1 (and 3 more) |
| 10 | 3 4 1 2 | it fits: print it |

The test stops at the first wrong place. Two of 24 permutations fit, so 12 tries are the average here, and 10 is a normal result.

#### Java code

```java title="Approach 2: shuffle until it fits"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int seed;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = read(in, n), b = read(in, n);
        if (n == 2) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        seed = 2026;
        int[] c = a.clone();
        do {
            shuffle(c);
        } while (!fits(a, b, c));
        StringBuilder out = new StringBuilder();
        for (int v : c) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Puts c into a random order; every order is about equally likely. */
    static void shuffle(int[] c) {
        for (int i = c.length - 1; i > 0; i--) {
            int j = random(i + 1);
            int x = c[i];
            c[i] = c[j];
            c[j] = x;
        }
    }

    /** A number from 0 to bound - 1 that looks random. */
    static int random(int bound) {
        seed = (seed * 1103515245 + 12345) & Integer.MAX_VALUE;
        return (int) ((long) seed * bound >> 31);
    }

    static boolean fits(int[] a, int[] b, int[] c) {
        for (int i = 0; i < c.length; i++) if (c[i] == a[i] || c[i] == b[i]) return false;
        return true;
    }

    static int[] read(BufferedReader in, int n) throws IOException {
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = Integer.parseInt(st.nextToken());
        return p;
    }
}
```

I wrote a small random generator with a fixed start. So the program does the same in every run, which makes testing easy. Its numbers aren't perfect, but good enough here.

#### Time complexity

**O(n) expected**, assuming the random numbers are good: one shuffle and one test take O(n), and the expected number of tries is at most 12 for small n and about 7.4 for large n. In 20,000 runs with n = 1000, I counted 7.40 tries on average.

There is **no bound in the worst case**. But the chance of a long run falls quickly: about (1 − 0.135)^100, less than 1 in a million, for more than 100 tries. For n = 100,000, my four test inputs needed 7 to 9 tries and about 0.1 seconds in total on my laptop.

#### Space complexity

**O(n)** for c.

#### The bridge to the next approach

> "On average only two of 100,000 places are wrong, and I throw everything away. I should keep the good places and repair the wrong ones. If I exchange a wrong number with another place, c stays a permutation. Which exchanges are safe?"

### Approach 3: Repair each wrong place with one exchange (recommended)

#### What I say out loud

> "I start with c = a, so everything is wrong. I go through the places. If place i is wrong, I look for a place j, so that after exchanging c_i and c_j both places are right. I claim that at most three places are unusable as j. So for n ≥ 4 I only have to look at the first four places."

#### Intuition

Say place i is wrong. It holds v, and v is one of its two forbidden numbers. Call the other one w. Which places j can't be used?

```text
place i holds v and forbids v and w

j = i               exchanging with itself changes nothing
j holds w           then w would come to place i: forbidden there too
j forbids v         then v would come to a place that forbids it
```

How many places are that? The first two lines are one place each. For the third one: the number v is forbidden at exactly two places, once by a and once by b. One of them is i itself. So this line adds only one more place.

Notice the total: **at most 3**. Whatever n is, among any four places at least one works.

#### Algorithm

1. If n = 2, print `IMPOSSIBLE`.
2. If n = 3, take the only number that is left at each place: 1 + 2 + 3 = 6, so c_i = 6 − a_i − b_i.
3. Otherwise start with c = a. For each place i that is wrong, try j = 0, 1, 2, 3. Take the first j where c_j is allowed at i and c_i is allowed at j. Exchange them.

#### Why it is correct

**c is always a permutation,** because it starts as a copy of a and numbers are only exchanged.

**A partner j is always found for n ≥ 4:** at most 3 places are unusable, as shown above. So the loop over j stops at 3 or earlier.

**Invariant:** after round i, all places up to i are right. An exchange changes only the places i and j, and both are right afterwards. So no place that was right becomes wrong. After the last round, all places are right.

**n = 3:** each place has one allowed number left. These numbers form a permutation: number v is forbidden at exactly two different places, because a and b differ everywhere. So it's allowed at exactly one place, and each v is used once.

**n = 2:** both numbers are forbidden at both places. So nothing can be placed.

So an answer exists for every n ≥ 3.

**The 30-second version to say to the interviewer:**

> "Start with c equal to a. When place i is wrong, exchange its number v with the number at some place j. That fails only if j is i, if j holds the other number forbidden at i, or if j is the other place where v is forbidden. That's at most three places, so one of the first four works. Both places are right after the exchange, and all others stay as they are. One pass over n places, constant work for each. For n = 3 there is only one choice per place, and n = 2 is impossible."

#### Dry run

Example 2, with places counted from 0 as in the code. a = `1 2 3 4 5`, b = `2 1 4 5 3`.

| i | c before | Wrong? | Tries for j | c after |
|---|---|---|---|---|
| 0 | 1 2 3 4 5 | 1 is forbidden | 0: itself; 1: holds 2 and forbids 1; 2 works | 3 2 1 4 5 |
| 1 | 3 2 1 4 5 | 2 is forbidden | 0: forbids 2; 1: itself; 2: holds 1; 3 works | 3 4 1 2 5 |
| 2 | 3 4 1 2 5 | 1 is allowed | | 3 4 1 2 5 |
| 3 | 3 4 1 2 5 | 2 is allowed | | 3 4 1 2 5 |
| 4 | 3 4 1 2 5 | 5 is forbidden | 0: holds 3; 1 works | 3 5 1 2 4 |

At i = 1, all three kinds of unusable places appear, and the fourth place works.

#### Java code

```java title="Approach 3: repair each wrong place with one exchange (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = read(in, n), b = read(in, n);
        if (n == 2) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] c = a.clone();
        for (int i = 0; i < n; i++) {
            if (n == 3) {
                c[i] = 6 - a[i] - b[i];                     // the only number that is left for this place
            } else if (bad(a, b, i, c[i])) {
                int j = 0;                                  // one of the places 0, 1, 2, 3 always works
                while (bad(a, b, i, c[j]) || bad(a, b, j, c[i])) j++;
                int x = c[i];
                c[i] = c[j];
                c[j] = x;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : c) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Is the number v forbidden at place i? */
    static boolean bad(int[] a, int[] b, int i, int v) {
        return v == a[i] || v == b[i];
    }

    static int[] read(BufferedReader in, int n) throws IOException {
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = Integer.parseInt(st.nextToken());
        return p;
    }
}
```

The loop over j has no upper limit in the code. The proof guarantees that it ends at 3 or before. If you like it safer, add `j < 4` and an error message.

#### Time complexity

**O(n)** in the worst case. Each place needs at most one exchange and at most 4 tries, with up to four comparisons each. For n = 100,000 that's below 2 million comparisons, far below the rough limit of 10^8 simple steps per second. The whole program needed about 0.1 seconds on my laptop, most of it for starting Java and reading.

#### Space complexity

**O(n)** for c. The array a must stay unchanged, because the test needs it.

#### The bridge to the next approach

> "This is the solution. There is also a way without any trying, which looks at a and b as arrows between numbers. It is longer, but it shows the structure behind the problem."

### Alternative: Follow the cycles

#### What I say out loud

> "In each column, draw an arrow from the number of a to the number of b. Each number has one arrow out and one arrow in, so the arrows form cycles. If I walk two steps instead of one, I get a third number, unless the cycle has only two numbers. Those pairs need a special treatment."

#### Intuition

Example 2 has the columns 1–2, 2–1, 3–4, 4–5 and 5–3:

```mermaid title="An arrow from each number of a to the number of b below it"
flowchart LR
    A["1"] --> B["2"]
    B --> A
    C["3"] --> D["4"]
    D --> E["5"]
    E --> C
```

In the cycle 3 → 4 → 5, two steps lead from 3 to 5. So in the column with a = 3 and b = 4, c can be 5. This works in every cycle with at least three numbers.

In the pair 1, 2, two steps lead back to the start. Notice that these are the pairs that swap. If there are several pairs, each pair takes the numbers of the next pair. If there is only one, it must be joined with a longer cycle.

#### Algorithm

1. `next[v]` is the number of b in the column where a has v.
2. Let `to[v] = next[next[v]]`: the number of c in the column where a has v.
3. Collect all pairs, which are the cycles with two numbers.
4. With two or more pairs: pair k takes the numbers of pair k + 1, and the last pair takes those of the first one.
5. With exactly one pair (x, y): choose a number u outside of it and let w = `next[u]`. Put x between u and `to[u]`: `to[u]` = x, and x gets the old `to[u]`. In the same way, put y between w and `to[w]`.

#### Why it is correct

c is a permutation if `to` uses every number once. Two steps along a cycle move all its numbers to different ones, so that holds in step 2. The steps 4 and 5 only pass on targets.

- **Long cycle:** `next[next[v]]` is not v, because the cycle has at least three numbers. It isn't `next[v]`, because no number points to itself.
- **Several pairs:** in the column with a = x and b = y, c gets a number of another pair.
- **One pair:** n ≥ 3, so there are other numbers, and they lie in longer cycles. In the columns of x and y, c gets a number from a long cycle. In the columns of u and w, c gets x or y, which are neither the column's a nor its b. And u ≠ w, so the two changes don't disturb each other.

#### Dry run

Example 2. `next` = 2, 1, 4, 5, 3 for the numbers 1 to 5.

| Step | `to[1..5]` | What happened |
|---|---|---|
| Two steps | 1 2 5 3 4 | wrong for 1 and 2: they are a pair |
| u = 3, w = 4 | | smallest number outside of the pair, and the next one |
| Join 1 after 3 | 5 2 1 3 4 | 3 gets 1, and 1 gets the old 5 |
| Join 2 after 4 | 5 3 1 2 4 | 4 gets 2, and 2 gets the old 3 |

a is sorted here, so c is `5 3 1 2 4`.

#### Java code

```java title="Alternative: follow the cycles"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = read(in, n), b = read(in, n);
        if (n == 2) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] next = new int[n + 1];                        // next[v] = number of b below the number v of a
        for (int i = 0; i < n; i++) next[a[i]] = b[i];
        int[] to = new int[n + 1];                          // where a has v, c gets to[v]
        int[] low = new int[n], high = new int[n];          // the pairs: next[low] = high, next[high] = low
        int pairs = 0;
        for (int v = 1; v <= n; v++) {
            to[v] = next[next[v]];                          // right for all cycles with three or more numbers
            if (to[v] == v && v < next[v]) {
                low[pairs] = v;
                high[pairs++] = next[v];
            }
        }
        if (pairs == 1) {                                   // put the single pair into a longer cycle
            int x = low[0], y = high[0], u = 1;
            while (u == x || u == y) u++;
            int w = next[u];
            to[x] = to[u];
            to[u] = x;
            to[y] = to[w];
            to[w] = y;
        } else {
            for (int k = 0; k < pairs; k++) {
                to[low[k]] = low[(k + 1) % pairs];
                to[high[k]] = high[(k + 1) % pairs];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : a) out.append(to[v]).append(' ');
        System.out.println(out);
    }

    static int[] read(BufferedReader in, int n) throws IOException {
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = Integer.parseInt(st.nextToken());
        return p;
    }
}
```

#### Time complexity

**O(n)**: a few passes over the numbers, no trying and no chance.

#### Space complexity

**O(n)** for `next`, `to` and the list of pairs.

## 5. Comparison table

n is the size of the permutations.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fill and go back | O(n²) | O(n²) | O(n), with a recursion of depth n |
| 2. Shuffle until it fits | O(n), assuming good random numbers | no bound | O(n) |
| 3. Repair with exchanges | O(n) | O(n) | O(n) |
| Alternative: cycles | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fill and go back | Finds the alphabetically smallest answer | Deep recursion, n² steps | For small n and as a check |
| 2. Shuffle until it fits | Very little thinking, fast in practice | Depends on chance; you must know that an answer exists | If you can't find a proof in time |
| 3. Repair with exchanges | Short, linear, easy proof | The number 4 needs an argument | The answer in an interview |
| Alternative: cycles | No trying, shows the structure | Special cases for pairs | If the interviewer asks about cycles |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the claim "at most three places are unusable" early, and count them out loud. That count is the whole problem.

**Is it optimal?** Yes. Any correct program must print n numbers, so it needs at least about n steps.

**When another one is better in practice:** the shuffle is a respectable answer if you are short of time. Say honestly that its time is an expected value.

**Where to stop:** after the repair loop. The cycles don't make it faster. Mention them only if you have time left.

## 7. Interview script: code it and test it

### What I say while coding

> "n = 2 is impossible, so I print that and leave."

> "c starts as a clone of a. If I wrote `c = a`, both names would mean the same array, and my exchanges would destroy a."

> "`bad(a, b, i, v)` answers one question: is v forbidden at place i? I need it three times, so it gets its own method."

> "For an exchange, I test both directions: c_j comes to place i, and c_i goes to place j."

> "For n = 3 the four-places argument doesn't hold. There, each place has one number left, 6 minus the other two."

### Testing out loud

**A normal case, Example 1:** a = `1 3 2 5 4`, b = `4 1 3 2 5`. The rounds give `2 3 1 5 4`, then `3 2 1 5 4`, nothing for i = 2, then `5 2 1 3 4`, and last `5 4 1 3 2`. Every column has three different numbers. Correct.

**n = 2:** it prints `IMPOSSIBLE`. Correct.

**n = 3, a = `1 2 3`, b = `3 1 2`:** 6 − 1 − 3 = 2, 6 − 2 − 1 = 3, 6 − 3 − 2 = 1. It prints `2 3 1`. Correct.

**Two pairs, a = `1 2 3 4`, b = `2 1 4 3`:** place 0 exchanges with place 2, and place 1 with place 3. It prints `3 4 1 2`. Correct.

**One circle, a = `1 2 3 4`, b = `2 3 4 1`:** the rounds give `3 2 1 4`, `3 1 2 4`, nothing for i = 2, and `4 1 2 3`. Correct.

**Three pairs, a = `1 2 3 4 5 6`, b = `2 1 4 3 6 5`:** it prints `5 6 1 2 3 4` after four exchanges. Correct.

**n = 100,000:** my tests use cycles of length 2, 3, 5, 99,998 and 100,000, with the columns in random order. Every output is checked place by place.

**Official tests:** all four programs pass the 9 CSES tests stored with this site. The largest of them has n = 100. I also tested all b with a = `1 2 … n` for n up to 6.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Any order, any valid answer, n = 2 |
| First idea | 6 min | Fill from the left, see that only the end is hard |
| Repair idea | 8 min | Start with a, exchange a wrong place |
| Proof | 8 min | Count the unusable places, n = 3 and n = 2 |
| Code | 6 min | `bad`, the loop over j, the exchange |
| Test | 5 min | Example 2, n = 3, n = 4 |
| Challenges and follow-ups | 7 min | Why 4, several given permutations |
| Reserve | 2 min | |

**Where the time should go:** into counting the unusable places. Without it, you can't say why the loop ends.

**If you get stuck:**

1. Offer the shuffle first and compute that about one try in seven works. Then you have a working solution.
2. Look at one wrong place only. Forget the rest and ask: with whom can it exchange?
3. If you can't bound the number of bad partners, scan all j and say that you suspect a small bound. Then look at which j fail in Example 2.

## 9. Interviewer challenges

### About the proof

#### Why exactly three unusable places? I count four conditions.

**What they are testing:** whether your count is careful.

**How to reason:** write the four equations, and see which places they describe.

**What I say:** "The conditions are: c_j is a_i, c_j is b_i, a_j is c_i, or b_j is c_i. Each one is true for exactly one place j, because a, b and c are permutations. But place i is wrong, so c_i is a_i or b_i. Say it is a_i. Then the first and the third condition both describe j = i. So there are at most three different places."

**Nuance:** if place i were right, there could be four unusable places. The argument needs that we only repair wrong places.

#### Can a later exchange destroy a place that was already right?

**What they are testing:** whether you have an invariant.

**How to reason:** ask which places change, and in which state they are left.

**What I say:** "An exchange changes only i and j. I choose j so that both are right afterwards. Place j may be one that I have already finished. It gets a new number, but an allowed one. All others keep their numbers. So the set of right places never loses a member."

**Nuance:** this is why both directions are tested. If you test only whether c_j fits at place i, then place j can become wrong. For a = `1 2 3 4` and b = `4 3 2 1`, this prints `4 3 1 2`, and the first number is the one of b.

### About alternatives

#### Is there a solution with a matching?

**What they are testing:** whether you connect the problem to a general tool, and know its price.

**How to reason:** places on one side, numbers on the other side, an edge for each allowed pair.

**What I say:** "Yes. Each place allows n − 2 numbers, and each number is allowed at n − 2 places. In such a regular graph a complete matching exists for n ≥ 3, by Hall's theorem. But the graph has about n² edges, that's 10^10. So I'd use the special structure instead."

**Nuance:** the theorem gives a second proof that an answer exists. The repair loop is a proof too, and it also builds the answer.

## 10. Follow-up questions the interviewer might ask

**"Print the alphabetically smallest c."**
Approach 1 finds it. To make it fast, replace the recursion with a loop and keep the unused numbers in a sorted set: take the smallest allowed one as long as more than four places are left, and search only the last four completely. O(n log n) time, O(n) space.

**"Given are k permutations that differ from each other at every place. Find one more."**
For a wrong place i, the unusable partners are at most 2k − 1 places by the same count. So for n ≥ 2k, one of the first 2k places works. O(n · k²) time with plain tests, O(n) extra space. For smaller n, use a matching: each number is allowed at n − k places, so an answer exists as long as k < n.

**"a and b may be equal at some places."**
Then a place may forbid only one number, which makes it easier. The count stays at most three for a wrong place, so for n ≥ 4 the same loop works. For n = 3 the formula 6 − a − b is wrong, and an answer may not exist: for a = `1 2 3` and b = `1 3 2`, only the answers `2 3 1` and `3 1 2` avoid a, and both hit b. Then search the few cases. O(n) time and space.

**"Each of the valid answers should be equally likely."**
Then the repair loop isn't good enough, but the shuffle is: if every order is equally likely before the test, it is also so among the ones that pass. O(n) expected time with a good random generator, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trusting the simple fill from the left.** In Example 2, the smallest-number rule ends with the 5 at a place that forbids it.
- **Believing that a shuffle works at once.** Only about 13.5 percent of the shuffles fit for large n. You need the test and the loop.
- **Moving a by one place.** c_i = a_(i+1) differs from a everywhere, but it can be equal to b. For a = `1 2 3 4` and b = `2 3 4 1`, it is exactly b.
- **Taking two steps along every cycle.** For a pair, two steps lead back. For a = `1 2 3 4` and b = `2 1 4 3`, that gives `1 2 3 4` again, which is a.

### Implementation mistakes

> [!MISTAKE] Testing only one direction of the exchange
> If you only test whether c_j fits at place i, the number c_i may land at a place that forbids it. For a = `1 2 3 4` and b = `4 3 2 1`, the program prints `4 3 1 2` (verified). The 4 at the first place is equal to b.

- **Forgetting n = 3.** The loop over j then runs out of the array. For a = `1 2 3`, b = `3 1 2`, the program ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Looking for j only to the right of i.** At the last place there is nobody to the right. Example 1 ends with an `ArrayIndexOutOfBoundsException` (verified).
- **Starting with `c = a` instead of a copy.** Then an exchange also changes a, and the test compares c with itself.
- **Shuffling for n = 2.** No permutation fits, so the loop never ends.

## 12. Pattern recognition

**The pattern:** start with something almost right and repair it locally. Count how many repairs are bad. If this number is smaller than the number of candidates, a good repair always exists.

**Signals in the problem statement:**

- Any valid answer is accepted.
- Each place has only a small, fixed number of conditions, while n is large.
- The object is a permutation, so exchanges keep it valid.

**Related problems in this list:**

- [[cses-permutation-prime-sums|Permutation Prime Sums]]: another permutation with a condition at each place, solved with blocks.
- [[cses-christmas-party|Christmas Party]]: counts the permutations that differ from one given permutation at every place.
- [[cses-school-dance|School Dance]]: the general tool, a matching between places and numbers.
- [[cses-grid-coloring-i|Grid Coloring I]]: change every square with few forbidden letters per square, also solved by counting what is forbidden.

**Takeaway:** don't search for the perfect answer. Count the bad choices: three bad ones among four candidates leave one good one.

## 13. 60-second revision card

**Key insight:** a wrong place has at most three useless partners for an exchange, itself included. So for n ≥ 4, one of the first four places works.

**Invariant:** c is a permutation, and after round i all places up to i differ from a and b.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="Third Permutation with repairs"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = read(in, n), b = read(in, n);
        if (n == 2) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        int[] c = a.clone();
        for (int i = 0; i < n; i++) {
            if (n == 3) {
                c[i] = 6 - a[i] - b[i];                     // the only number that is left for this place
            } else if (bad(a, b, i, c[i])) {
                int j = 0;                                  // one of the places 0, 1, 2, 3 always works
                while (bad(a, b, i, c[j]) || bad(a, b, j, c[i])) j++;
                int x = c[i];
                c[i] = c[j];
                c[j] = x;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : c) out.append(v).append(' ');
        System.out.println(out);
    }

    /** Is the number v forbidden at place i? */
    static boolean bad(int[] a, int[] b, int i, int v) {
        return v == a[i] || v == b[i];
    }

    static int[] read(BufferedReader in, int n) throws IOException {
        StringTokenizer st = new StringTokenizer(in.readLine());
        int[] p = new int[n];
        for (int i = 0; i < n; i++) p[i] = Integer.parseInt(st.nextToken());
        return p;
    }
}
```

**Main traps:**

- Test both directions of the exchange.
- n = 2 is impossible, and n = 3 needs its own formula.
- Copy a, don't share the array.
- Look for the partner among all places, not only to the right.

**What to say in one breath:** "I copy a into c and go through the places. If place i is wrong, I exchange its number with one of the first four places, such that both are right afterwards. At most three places can't be used: i itself, the one that holds the other forbidden number, and the other place that forbids my number. So for n of at least four it always works, in linear time. For n = 3 the number is 6 minus the other two, and n = 2 is impossible."
