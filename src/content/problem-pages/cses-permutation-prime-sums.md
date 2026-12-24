---
problemId: cses-permutation-prime-sums
title: Permutation Prime Sums
source: cses
sourceUrl: https://cses.fi/problemset/task/3423
difficulty: medium
patterns: [construction, number-theory, greedy, bipartite-matching]
relatedLessons: [a9-permutations, a10-local-vs-global, a8-bipartite, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a number n. Print two rows. Each row contains the numbers 1 to n, each of them once, in an order that you choose. If you add the two numbers that stand above each other, the sum must be a prime number at every place. If this can't be done, print `IMPOSSIBLE`.

**Example 1** (the CSES example)

```text
Input      Output
5          2 1 3 5 4
           5 1 4 2 3
```

The sums are 7, 2, 7, 7 and 7. All of them are prime.

**Example 2** (an extra example)

```text
Input      Output
7          1 2 3 4 5 6 7
           1 3 2 7 6 5 4
```

The sums are 2, 5, 5, 11, 11, 11 and 11.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- Any valid pair of rows is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need no special knowledge about primes to find the idea. One fact about primes makes it complete, and you may guess it.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Solve n = 1, 2, 3, 4, 5, 6 by hand. Write the first row in sorted order.
3. For n = 4, look at your sums. How many different primes did you use?
4. Which partners can the number n have? Try it for n = 8.
5. Describe a method that works for n = 100,000 without searching.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The order of the columns doesn't matter. So let the first row be 1, 2, …, n. Then you only need a partner for each number. Different columns may have the same sum. What happens if you want the same sum in many neighbouring columns?

> [!HINT] Hint 2: the kind of tool you need
> If a grows by 1 and the partner falls by 1, the sum stays the same. So a reversed block of numbers gives one sum for all its columns. Start with the largest number n, which is hardest to place. Which prime do you take, and how far down does its block reach?

> [!HINT] Hint 3: almost the whole plan
> Take the smallest prime p that is larger than n. Pair a with p − a for all a from p − n to n. This uses exactly the numbers p − n to n in both rows. The numbers 1 to p − n − 1 are left, and that's the same problem with a smaller n. Repeat until nothing is left. There is always a prime between n + 1 and 2n.

**Check yourself before revealing the walkthrough**

- [ ] n = 1 prints `1` and `1`, because 1 + 1 = 2 is prime
- [ ] n = 7 needs several blocks, and all of them fit together
- [ ] n = 10 needs only one block
- [ ] I can say why no number is used twice in the second row
- [ ] I can say why `IMPOSSIBLE` is never printed

## 3. Interview script: understand the problem (≈3 min)

**Me:** Both rows are mine to choose. And if I swap two columns, the sums stay the same?

**Interviewer:** Yes, the condition is about each column alone.

**Me:** Then I can fix the first row as 1, 2, …, n without losing anything. What remains is a partner b[a] for each a, with all partners different.

**Interviewer:** Agreed.

**Me:** May a number be its own partner, and may the same prime come up in several columns?

**Interviewer:** Both are fine.

**Me:** For n = 1 that gives 1 + 1 = 2, which is prime. Let me do n = 4 by hand.

```text
a         1   2   3   4
partner   ?   ?   ?   3      4 can take 1 (5) or 3 (7)
          ?   ?   4   3      now 3 can take 4: also 7
          2   1   4   3      1 and 2 are left: 3 and 3
```

**Me:** The 4 had only two choices. The large numbers are the difficult ones, because their sums are large and few of them are prime. And I see pairs that swap: 3 with 4, 1 with 2. Is there always a solution?

**Interviewer:** That's for you to find out. The statement only says what to print if there is none.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | Testing all pairs means 10^10 steps, which is too slow. I need about n steps. |
| Sums are at most 2n | So at most 200,000. Testing one of them with all divisors up to its root takes at most 447 steps. |
| Any valid answer is accepted | I may use a very regular answer that is easy to prove. |
| n can be 1 | The only column is 1 + 1 = 2, and 2 is prime. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Columns may be swapped freely | The first row can be 1, 2, …, n. Only the partners are open. |
| A number may be its own partner | For example 1 with 1. No special rule is needed. |
| Primes may repeat | A whole block of columns can share one sum. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Extra spaces at the end of a row are fine | The official answers have them too. |

### Edge cases I will keep in mind

- n = 1: a number that is its own partner.
- n = 2 and n = 3: the smallest cases with more than one column.
- n = 10 or 12: n + 1 is prime, so one block is enough.
- n = 5: n itself is prime. The sum must still be larger than n.
- n = 89: the smallest n that needs four blocks.
- n = 100,000: the largest input.

## 4. Think out loud: from first idea to best solution

> "I fix the first row and look for partners. First I try partners one after the other and go back when I'm stuck. Then I use a known method for pairing. But both ignore that the numbers are special. If I begin with the largest number, the choices become forced, and a pattern of reversed blocks appears."

### Approach 1: Try partners and go back when stuck (too slow)

#### What I say out loud

> "I go through a = 1, 2, 3, … and give each one the smallest free partner with a prime sum. If some number finds no partner, I go back and change an earlier choice."

#### Intuition

This is **backtracking**: choose, go on, and undo the choice if it leads nowhere. For n = 4, the first choice is already wrong:

```mermaid title="The whole search for n = 4: each box is a number and its partner"
flowchart TD
    S["start"] --> A["1 with 1"]
    S --> B["1 with 2"]
    A --> C["2 with 3"]
    C --> D["3 with 2"]
    C --> E["3 with 4"]
    D --> F["4: only 4 is free, 8 is not prime"]
    E --> G["4: only 2 is free, 6 is not prime"]
    B --> H["2 with 1"]
    H --> I["3 with 4"]
    I --> J["4 with 3: done"]
```

Notice where it fails: at the 4, the largest number. The small numbers took partners without caring about it.

#### Algorithm

1. For a, try all free partners v from 1 to n with a prime sum a + v.
2. Mark v as used, and solve the rest for a + 1.
3. If the rest fails, free v and try the next one.
4. If a is larger than n, all numbers have partners: print them.

#### Why it is correct

It accepts only prime sums and only free partners, so the second row is a permutation. It tries every possible partner of every number, so it would find an answer if there is one, and it would print `IMPOSSIBLE` only after trying everything.

#### Dry run

n = 7.

| a | Partner | Sum | Why this one |
|---|---|---|---|
| 1 | 1 | 2 | the smallest number, and 2 is prime |
| 2 | 3 | 5 | 1 is used, 2 + 2 = 4 is not prime |
| 3 | 2 | 5 | 1 is used |
| 4 | 7 | 11 | 4 + 4 = 8, 4 + 5 = 9, 4 + 6 = 10 are not prime |
| 5 | 6 | 11 | 5 + 4 = 9, 5 + 5 = 10 are not prime |
| 6 | 5 | 11 | 6 + 4 = 10 is not prime |
| 7 | 4 | 11 | the last free number |

By luck, no step had to be undone here. For n = 4, three were wrong, as the picture shows.

#### Java code

```java title="Approach 1: try partners and go back when stuck (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[] b = new int[n + 1];                           // b[a] = partner of the number a
        if (!choose(1, b, new boolean[n + 1])) {
            System.out.println("IMPOSSIBLE");
            return;
        }
        StringBuilder first = new StringBuilder(), second = new StringBuilder();
        for (int a = 1; a <= n; a++) {
            first.append(a).append(' ');
            second.append(b[a]).append(' ');
        }
        System.out.println(first);
        System.out.println(second);
    }

    /** Finds partners for a, a + 1, ..., n among the numbers that are not used. */
    static boolean choose(int a, int[] b, boolean[] used) {
        if (a == b.length) return true;
        for (int v = 1; v < b.length; v++) {
            if (used[v] || !isPrime(a + v)) continue;
            used[v] = true;
            b[a] = v;
            if (choose(a + 1, b, used)) return true;
            used[v] = false;
        }
        return false;
    }

    static boolean isPrime(int x) {
        for (int d = 2; d * d <= x; d++) if (x % d == 0) return false;
        return x >= 2;
    }
}
```

#### Time complexity

**O(n! · n · √n)** at most: there are up to n! ways to give out partners, and each step looks at n candidates with a prime test. The real numbers are smaller, but they grow quickly. I counted how often a partner was placed: 676 times for n = 10, 8,973 for n = 12, 126,682 for n = 14, and 1,536,598 for n = 16. n = 20 didn't finish in 3 seconds on my laptop. Odd n such as 15 and 19 were much luckier.

#### Space complexity

**O(n)** for the partners, the marks and the recursion, which is n calls deep.

#### The bridge to the next approach

> "When the 4 is stuck, I throw away everything back to the 1. That's too much. Maybe it's enough that one number gives its partner to the 4 and takes another one. Then all other pairs stay."

### Approach 2: Let numbers change their partners (matching) (too slow)

#### What I say out loud

> "I have two groups: the numbers of the first row and the numbers of the second row. Two of them fit if their sum is prime. I want to pair everybody. That's a bipartite matching. A new number may take a partner that already belongs to someone, if this someone finds another partner."

#### Intuition

This is the method of Kuhn for a **bipartite matching**. [[cses-school-dance|School Dance]] teaches it from the beginning. In short: a new number asks a value v. If v is free, they are paired. If v has an owner, the owner is asked to move to another value. The chain ends when somebody finds a free value.

This is the last round for n = 7, when the 7 needs a partner:

```mermaid title="n = 7, last round: the 7 takes the 4, and five others move"
flowchart LR
    A["7 takes 4"] --> B["3 loses 4, takes 2"]
    B --> C["1 loses 2, takes 1"]
    C --> D["6 loses 1, takes 5"]
    D --> E["2 loses 5, takes 3"]
    E --> F["4 loses 3, takes 7 (free)"]
```

Notice that nobody ends without a partner. Each one in the chain gets a new one, and the free value 7 is used up.

#### Algorithm

1. Mark all primes up to 2n with the sieve of Eratosthenes.
2. For each a from 1 to n, start a new round with no value asked.
3. `findPartner(a)`: go through the values v with a + v prime that weren't asked in this round. If v is free, or if its owner finds another partner, give v to a.
4. If some a finds no partner, print `IMPOSSIBLE`.

#### Why it is correct

Every value has at most one owner, and every number that got a partner keeps one, perhaps a different one. So after n successful rounds, all are paired, and only prime sums were used.

If a round fails, then no complete pairing exists. This is the known theorem of Berge about such chains; School Dance explains it. Here it never happens, as Approach 3 will prove.

#### Dry run

n = 7. A chain such as "3 → 2, 1 → 1, 2 → 3" means: 3 takes 2 from 1, 1 takes 1 from 2, and 2 takes the free 3.

| Round | Chain | Pairs after it (number–partner) |
|---|---|---|
| 1 | 1 → 1 | 1–1 |
| 2 | 2 → 1, 1 → 2 | 1–2, 2–1 |
| 3 | 3 → 2, 1 → 1, 2 → 3 | 1–1, 2–3, 3–2 |
| 4 | 4 → 1, 1 → 2, 3 → 4 | 1–2, 2–3, 3–4, 4–1 |
| 5 | 5 → 2, 1 → 1, 4 → 3, 2 → 5 | 1–1, 2–5, 3–4, 4–3, 5–2 |
| 6 | 6 → 1, 1 → 2, 5 → 6 | 1–2, 2–5, 3–4, 4–3, 5–6, 6–1 |
| 7 | 7 → 4, 3 → 2, 1 → 1, 6 → 5, 2 → 3, 4 → 7 | 1–1, 2–3, 3–2, 4–7, 5–6, 6–5, 7–4 |

#### Java code

```java title="Approach 2: let numbers change their partners (only for small inputs)"
import java.util.Scanner;

public class Main {
    static int n;
    static boolean[] prime;
    static int[] owner;                                     // owner[v] = number a whose partner is v, 0 = free
    static boolean[] asked;                                 // values v that were looked at in this round

    public static void main(String[] args) {
        n = new Scanner(System.in).nextInt();
        prime = sieve(2 * n);
        owner = new int[n + 1];
        for (int a = 1; a <= n; a++) {
            asked = new boolean[n + 1];
            if (!findPartner(a)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder first = new StringBuilder(), second = new StringBuilder();
        for (int v = 1; v <= n; v++) {
            first.append(owner[v]).append(' ');
            second.append(v).append(' ');
        }
        System.out.println(first);
        System.out.println(second);
    }

    /** Gives a partner to a. Owners that lose their partner get another one. */
    static boolean findPartner(int a) {
        for (int v = 1; v <= n; v++) {
            if (asked[v] || !prime[a + v]) continue;
            asked[v] = true;
            if (owner[v] == 0 || findPartner(owner[v])) {
                owner[v] = a;
                return true;
            }
        }
        return false;
    }

    static boolean[] sieve(int max) {
        boolean[] prime = new boolean[max + 1];
        for (int x = 2; x <= max; x++) prime[x] = true;
        for (int d = 2; d * d <= max; d++) {
            if (prime[d]) for (int x = d * d; x <= max; x += d) prime[x] = false;
        }
        return prime;
    }
}
```

#### Time complexity

**O(n³)** in the worst case: n rounds, and in each round every number looks at up to n values. The real work was much smaller. For n = 1000, 248,570 values were asked, and 3,986,859 for n = 4000, plus the tests that failed. On my laptop, n = 4000 took about 2 seconds, which is already over the limit.

#### Space complexity

**O(n)** for the owners, the marks and the primes up to 2n. A chain can contain many numbers, and each one is a call on the stack, at most n.

#### The bridge to the next approach

> "The matching treats the numbers as strangers. But in the rounds, the largest number always disturbs the others. So I turn the order around. The largest number has the fewest choices, so it goes first."

### Approach 3: Largest number first, largest free partner (too slow for large n)

#### What I say out loud

> "I go from a = n down to 1. Each number takes the largest free partner that gives a prime. I'm not sure yet whether this can get stuck. Let me look at an example and see why it works."

#### Intuition

Large numbers are hard to place, in both rows. This **greedy** rule uses them up first. For n = 7:

```text
a         7   6   5   4   3   2   1
partner   6   7   2   3   4   5   1
sum      13  13   7   7   7   7   2
         [----]  [------------]  [-]
```

Notice the blocks. After the 7 took the 6, the sum 13 was also possible for the 6 with the 7. Then the same happens with the sum 7: when a falls by 1, the partner grows by 1.

#### Algorithm

1. Mark all primes up to 2n.
2. For a = n, n − 1, …, 1, walk with v from n downwards until v is free and a + v is prime.
3. Give v to a.

#### Why it is correct

Look at the moment when a block begins: the numbers 1 to `left` are free in both rows, and a = `left`. At the start, `left` = n.

Let p be the largest prime with p ≤ 2 · `left`. There is a prime larger than `left` in this range. That is **Bertrand's postulate**: for every m ≥ 1, there is a prime p with m < p ≤ 2m. It was proved by Chebyshev in the 19th century; I use it without a proof, and I also checked it by program for all m up to 10^5.

- The number `left` takes p − `left`. It is between 1 and `left`, and no larger partner gives a prime, since p is the largest one in reach.
- The next number, `left` − 1, has sums up to 2 · `left` − 1. A prime above p isn't among them. So the best sum is p again, with the partner p − `left` + 1, which is free.
- This goes on until a = p − `left`, whose partner is `left`.

So the block uses exactly the numbers p − `left` to `left`, in both rows. The numbers 1 to p − `left` − 1 are free in both rows. The next block begins in the same situation. The rule never gets stuck, and `IMPOSSIBLE` is never needed.

#### Dry run

n = 7.

| a | Free partners before | Partner | Sum |
|---|---|---|---|
| 7 | 1 2 3 4 5 6 7 | 6 (7 + 7 = 14 is not prime) | 13 |
| 6 | 1 2 3 4 5 7 | 7 | 13 |
| 5 | 1 2 3 4 5 | 2 (sums 10, 9, 8 are not prime) | 7 |
| 4 | 1 3 4 5 | 3 (sums 9, 8 are not prime) | 7 |
| 3 | 1 4 5 | 4 (3 + 5 = 8 is not prime) | 7 |
| 2 | 1 5 | 5 | 7 |
| 1 | 1 | 1 | 2 |

#### Java code

```java title="Approach 3: largest number first (only for small inputs)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        boolean[] prime = sieve(2 * n);
        int[] b = new int[n + 1];                           // b[a] = partner of the number a
        boolean[] used = new boolean[n + 1];
        for (int a = n; a >= 1; a--) {
            int v = largestFree(n, a, used, prime);
            used[v] = true;
            b[a] = v;
        }
        StringBuilder first = new StringBuilder(), second = new StringBuilder();
        for (int a = 1; a <= n; a++) {
            first.append(a).append(' ');
            second.append(b[a]).append(' ');
        }
        System.out.println(first);
        System.out.println(second);
    }

    /** The largest unused v for which a + v is prime. */
    static int largestFree(int n, int a, boolean[] used, boolean[] prime) {
        int v = n;
        while (used[v] || !prime[a + v]) v--;
        return v;
    }

    static boolean[] sieve(int max) {
        boolean[] prime = new boolean[max + 1];
        for (int x = 2; x <= max; x++) prime[x] = true;
        for (int d = 2; d * d <= max; d++) {
            if (prime[d]) for (int x = d * d; x <= max; x += d) prime[x] = false;
        }
        return prime;
    }
}
```

The loop in `largestFree` has no test for v = 0, because the proof says that a partner is always found.

#### Time complexity

**O(n²)** for every n. The walk to the partner v takes n − v steps down. Every v is used once, so all walks together take 0 + 1 + … + (n − 1) = n(n − 1)/2 steps. For n = 100,000 that's 4,999,950,000. My laptop needed 2.35 seconds for it, so it breaks the limit of 1 second. The sieve adds only O(n log log n).

#### Space complexity

**O(n)** for the primes up to 2n, the marks and the partners.

#### The bridge to the next approach

> "The proof tells me the whole block in advance: it has one prime p, and a gets p − a. So I don't have to search for each partner. I need one prime per block. And any prime between `left` + 1 and 2 · `left` works for the block. If I take the smallest one, the block is as long as possible."

### Approach 4: Reverse a block for each prime (recommended)

#### What I say out loud

> "I take the smallest prime p larger than n. The numbers from p − n to n are paired so that each sum is p. That's this range, reversed. Then the numbers 1 to p − n − 1 are left, and I do the same with them."

#### Intuition

```text
n = 7: the smallest prime above 7 is 11, and 11 - 7 = 4

a          1   2   3 | 4   5   6   7
partner    .   .   . | 7   6   5   4        sum 11

left = 3: the smallest prime above 3 is 5, and 5 - 3 = 2

a          1 | 2   3 | 4   5   6   7
partner    . | 3   2 | 7   6   5   4        sum 5

left = 1: the smallest prime above 1 is 2, and 2 - 1 = 1

a          1 | 2   3 | 4   5   6   7
partner    1 | 3   2 | 7   6   5   4        sum 2
```

Notice that every block is closed: it uses the same numbers above and below. That's why the rest is the same problem again, only smaller.

#### Algorithm

1. Set `left` = n: the numbers 1 to `left` have no partner yet.
2. Find the smallest prime p > `left` by testing `left` + 1, `left` + 2, and so on.
3. For a from p − `left` to `left`, set the partner of a to p − a.
4. Set `left` = p − `left` − 1. Repeat while `left` > 0.

#### Why it is correct

**Invariant:** before each round, the numbers above `left` have partners, these partners are exactly the numbers above `left`, and all their sums are prime.

- By Bertrand's postulate, p ≤ 2 · `left`. So p − `left` ≤ `left`, and the block contains at least one number. And p > `left`, so p − `left` ≥ 1.
- When a runs from p − `left` up to `left`, the partner p − a runs from `left` down to p − `left`. So the block uses each of its numbers once in each row.
- Every sum in the block is p, a prime.
- The new `left` is p − `left` − 1, which is smaller than the old one. So the loop ends, and at the end all numbers have partners.

There is an answer for every n, so the program doesn't need the word `IMPOSSIBLE`.

**The 30-second version to say to the interviewer:**

> "The first row is 1 to n. I take the smallest prime p above n, which is at most 2n by Bertrand's postulate. For a from p − n to n, the partner is p − a. That reverses this range, so the same numbers are used in both rows, and each sum is p. What's left is 1 to p − n − 1 in both rows, the same problem with a smaller n. So a solution always exists, and the work is linear."

#### Dry run

n = 7.

| `left` | Tests for p | p | Block | Partners in the block | New `left` |
|---|---|---|---|---|---|
| 7 | 8, 9, 10 fail | 11 | 4 to 7 | 7, 6, 5, 4 | 3 |
| 3 | 4 fails | 5 | 2 to 3 | 3, 2 | 1 |
| 1 | none fails | 2 | 1 to 1 | 1 | 0 |

The second row is `1 3 2 7 6 5 4`.

#### Java code

```java title="Approach 4: reverse a block for each prime (recommended)"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[] b = new int[n + 1];                           // b[a] = partner of the number a
        int left = n;                                       // the numbers 1 to left have no partner yet
        while (left > 0) {
            int p = left + 1;
            while (!isPrime(p)) p++;                        // the smallest prime above left
            for (int a = p - left; a <= left; a++) b[a] = p - a;
            left = p - left - 1;
        }
        StringBuilder first = new StringBuilder(), second = new StringBuilder();
        for (int a = 1; a <= n; a++) {
            first.append(a).append(' ');
            second.append(b[a]).append(' ');
        }
        System.out.println(first);
        System.out.println(second);
    }

    static boolean isPrime(int x) {
        for (int d = 2; d * d <= x; d++) if (x % d == 0) return false;
        return x >= 2;
    }
}
```

There is no sieve. The program tests so few numbers that trial division is enough.

#### Time complexity

**O(n + g · √n)**, where g is the number of tested numbers. The blocks don't overlap, so filling them takes n steps together. One test tries divisors up to √(2n), at most 447.

How large is g? I checked all n up to 10^5 by program. The distance from n to the next prime is at most 72 (for n = 31,397). So after the first block, at most 71 numbers are left, and there are never more than four blocks. All prime tests together are far below 10^5 steps. The program needed 0.07 seconds for n = 100,000 on my laptop, including the start of Java.

For general n, the proof only gives that `left` shrinks. It doesn't matter for the limits here.

#### Space complexity

**O(n)** for the partners and the output text. Without the array, the blocks could be printed directly, and only the output would remain.

## 5. Comparison table

n is the input. g is the number of tested candidates for primes, below 100 for each block. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try partners, go back | exponential, very uneven | O(n! · n · √n) | O(n) |
| 2. Matching | about n² in my runs | O(n³) | O(n) |
| 3. Largest first | O(n²) | O(n²) | O(n) |
| 4. Reversed blocks | O(n + g · √n) | O(n + g · √n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try partners, go back | No idea needed | Ends below n = 20 | To see small answers |
| 2. Matching | Works for any rule about sums, and can prove "impossible" | Too slow above a few thousand | If the condition has no structure |
| 3. Largest first | A short rule, leads to the proof | n²/2 steps | As the step that shows the blocks |
| 4. Reversed blocks | Linear, short, full proof | Needs a fact about primes | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Say that the first row is fixed, show one reversed block, and explain why the rest is the same problem.

**Is it optimal?** Yes, up to small terms. The output has 2n numbers, so no program can be faster than about n steps.

**When another one is better in practice:** if the condition were something irregular, such as a list of allowed pairs, then the matching is the right tool. [[cses-school-dance|School Dance]] is that problem.

**Where to stop:** after the blocks. A sieve would be faster per test, but there are so few tests that nobody would notice.

**What to say about Bertrand's postulate:** name it, and say that you use it as a known theorem. If you don't remember the name, say: "I believe there is always a prime between n and 2n. For n up to 10^5 I could check it by program." Both are honest.

## 7. Interview script: code it and test it

### What I say while coding

> "`left` tells me that the numbers 1 to `left` are still open in both rows."

> "I look for a prime that is larger than `left`, so I start with `left` + 1. If I started with `left` itself, the partner of `left` could be 0."

> "The block goes from p − `left` to `left`. The partner of a is p − a."

> "Then the numbers below the block remain: `left` becomes p − `left` − 1."

> "I collect both rows in StringBuilders, because printing 200,000 numbers one by one is slow."

### Testing out loud

**A normal case, n = 7:** p = 11 gives the block 4 to 7, p = 5 the block 2 to 3, p = 2 the block 1. The rows are `1 2 3 4 5 6 7` and `1 3 2 7 6 5 4`. Correct.

**n = 1:** p = 2, block 1 to 1, partner 1. It prints `1` and `1`. The sum 2 is prime. Correct.

**n = 2:** p = 3, block 1 to 2. It prints `1 2` and `2 1`. Both sums are 3. Correct.

**n = 3:** p = 5, block 2 to 3, then p = 2 for the 1. It prints `1 2 3` and `1 3 2`. Correct.

**n = 5, itself a prime:** the search starts at 6, so p = 7 and the block is 2 to 5. Then 1 remains. It prints `1 2 3 4 5` and `1 5 4 3 2`. Correct.

**n = 10 and n = 12:** n + 1 is prime, so the block begins at 1. The second row is the first one reversed, and nothing is left. Correct.

**n = 89, four blocks:** p = 97 for 8 to 89, p = 11 for 4 to 7, p = 5 for 2 to 3, p = 2 for 1. Correct.

**n = 100,000:** p = 100,003, the block goes from 3 to 100,000. Then `left` = 2, p = 3, and the block is 1 to 2. Correct.

**Official tests:** Approaches 2, 3 and 4 pass the 11 CSES tests stored with this site. My own tests check the rows for every n up to 2000 and for about a hundred larger values.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Columns can be swapped, so fix the first row |
| Small cases | 7 min | n = 4 and n = 7, large numbers have few partners |
| Slow ideas | 5 min | Backtracking or matching, with their costs |
| Blocks | 10 min | Same sum in a reversed range, what remains |
| Proof | 5 min | p − n ≥ 1 and p − n ≤ n, Bertrand |
| Code and test | 8 min | One loop, n = 1, n = 5, n = 10 |
| Challenges and follow-ups | 5 min | Other conditions, other primes |
| Reserve | 2 min | |

**Where the time should go:** into the small cases. The reversed block is easy to see once the first row is sorted.

**If you get stuck:**

1. Sort your small answers by the first row. Random orders hide the pattern.
2. Ask what the largest number can do. It has the fewest options.
3. Aim for the same sum in all columns first. That works if n + 1 is prime. Then ask what to do with n = 7, where 8 isn't prime.

## 9. Interviewer challenges

### About the proof

#### How do you know that such a prime exists?

**What they are testing:** whether you notice the one step that isn't your own proof.

**How to reason:** say exactly which statement you need, and where it comes from.

**What I say:** "I need a prime p with n < p ≤ 2n for each n ≥ 1. That's Bertrand's postulate, a proved theorem. I don't prove it here. For this problem, it's enough up to 100,000, and that can be checked by a short program with a sieve. I did that, and the next prime was never more than 72 away."

**Nuance:** the limit 2n is used only to see that the block isn't empty. If p were larger than 2n, then p − n > n, and the block would contain nothing.

#### Why does the rest work independently of the block?

**What they are testing:** whether you see that the block is closed.

**How to reason:** compare the numbers that the block uses above and below.

**What I say:** "Above, the block uses p − n to n. Below, it uses p − a for the same a, which is again p − n to n. So in both rows exactly the numbers 1 to p − n − 1 are left. That's the original problem with a smaller n."

**Nuance:** a block with other limits would not be closed. If I used all a from 1 to n with p = 11 and n = 7, the partner of 1 would be 10, which doesn't exist.

### About the choice

#### Could you take the smallest partner for the smallest number first?

**What they are testing:** whether you know that a greedy rule needs a reason.

**How to reason:** try it on the smallest cases.

**What I say:** "No. For n = 4 it gives 1 to 1, 3 to 2, and 2 to 3. Then only 4 is left for the 4, and 8 isn't prime. Starting from the top works because the largest numbers have the fewest partners, and I can prove that they fill a block."

**Nuance:** the direction alone isn't enough either. Going from the top with the smallest partner each time gets stuck for n = 3 already: 3 takes 2, 2 takes 1, and 1 is left with 3, sum 4. I tested four such rules for n up to 119. Only "largest first, largest partner" never failed.

## 10. Follow-up questions the interviewer might ask

**"The sums must be prime, and all partners must be different from the number itself."**
In a block with sum p, a number is its own partner only if 2a = p, so p = 2 and a = 1. For n = 1 and n = 3 it's impossible. If the last block is only the 1, repair it with a matching on the few small numbers, or by a search for tiny n. O(n) time and space for the blocks, plus the small search.

**"The sums must be square numbers."**
The same block idea works if some square s with n < s ≤ 2n exists and the rest can be solved too. For small n there are gaps: for n = 1 the sum is 2, not a square. So I would compute for each n whether a good square exists whose rest is solvable. O(n · √n) time, O(n) space.

**"Print the answer in which the second row is alphabetically smallest."**
Then the first free partner for 1, 2, 3, … must be tested for "can the rest still be completed?". Each test is a matching that is repaired. O(n²) tests with one chain each in the worst case, O(n) space. That's only for small n.

**"Given is a fixed first row and a fixed set for the second row, not 1 to n."**
Then the structure is gone. Use a bipartite matching. A sum of two whole numbers above 1 is prime only if one is even and the other one odd. O(n³) with Approach 2, less with the algorithm of Hopcroft and Karp, O(n) space if pairs are tested on the fly.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reversing the whole row.** Then every sum is n + 1. For n = 5 that's 6, not a prime. It works only if n + 1 is prime.
- **Using one prime for all numbers.** With p = 7 for n = 5, the second row would be `6 5 4 3 2` (verified). The 6 doesn't exist, and the 1 is missing. Only the numbers from p − n upwards may take part.
- **Printing IMPOSSIBLE after a greedy rule got stuck.** A stuck rule says nothing about other answers. For n = 4 there is one: `2 1 4 3`.

### Implementation mistakes

> [!MISTAKE] Starting the search for the prime at `left`
> If `left` is prime itself, the block begins at a = 0, and the partner of `left` is 0. For n = 5, the program prints `4 3 2 1 0` as the second row (verified). Start with `left` + 1. The case n = 10 doesn't show the bug.

- **Setting `left = p - left`.** The number p − `left` already has a partner. For `left` = 1, it stays 1, and the loop never ends (verified with n = 5, 7 and 10).
- **Testing primes only up to n.** The sums go up to 2n, so a sieve needs the size 2n.
- **Searching a partner for each number.** The answer is right, but it needs n(n − 1)/2 steps. See Approach 3.

## 12. Pattern recognition

**The pattern:** a construction by blocks. Find one block that solves the hardest part and is closed in itself. What remains is the same problem with a smaller size.

**Signals in the problem statement:**

- "You can print any valid solution", and the input is a single number.
- A condition on the sum of two numbers: a reversed range has a constant sum.
- Primes and a range from n to 2n.

**Related problems in this list:**

- [[cses-two-sets|Two Sets]]: pairs with the same sum split 1 to n into two halves.
- [[cses-school-dance|School Dance]]: the matching for pairs without any structure.
- [[cses-third-permutation|Third Permutation]]: another permutation with a condition at each place.
- [[cses-monotone-subsequences|Monotone Subsequences]]: also solved with blocks of neighbouring numbers.

**Takeaway:** if one goes up while the other goes down, the sum stays the same. Place the largest number first, and see what its sum does for all others.

## 13. 60-second revision card

**Key insight:** for a prime p with n < p ≤ 2n, the numbers p − n to n can be paired with each other so that every sum is p. The numbers 1 to p − n − 1 are the same problem again.

**Invariant:** the numbers above `left` are finished in both rows, and each of their sums is prime.

**Complexity:** O(n) for the blocks, plus fewer than 100 prime tests per block. O(n) space.

**Code skeleton:**

```java title="Permutation Prime Sums with reversed blocks"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        int n = new Scanner(System.in).nextInt();
        int[] b = new int[n + 1];                           // b[a] = partner of the number a
        int left = n;                                       // the numbers 1 to left have no partner yet
        while (left > 0) {
            int p = left + 1;
            while (!isPrime(p)) p++;                        // the smallest prime above left
            for (int a = p - left; a <= left; a++) b[a] = p - a;
            left = p - left - 1;
        }
        StringBuilder first = new StringBuilder(), second = new StringBuilder();
        for (int a = 1; a <= n; a++) {
            first.append(a).append(' ');
            second.append(b[a]).append(' ');
        }
        System.out.println(first);
        System.out.println(second);
    }

    static boolean isPrime(int x) {
        for (int d = 2; d * d <= x; d++) if (x % d == 0) return false;
        return x >= 2;
    }
}
```

**Main traps:**

- The prime must be larger than `left`, not equal to it.
- The block starts at p − `left`, and the rest ends at p − `left` − 1.
- There is always an answer, also for n = 1.

**What to say in one breath:** "I keep the first row sorted. I take the smallest prime above n and pair a with p minus a, for all a from p minus n to n. This reverses the range, so the block is closed. Then I repeat it with the numbers below. By Bertrand's postulate the prime is at most 2n, so every block has at least one number and there is always an answer."
