---
problemId: cses-permutation-rounds
title: Permutation Rounds
source: cses
sourceUrl: https://cses.fi/problemset/task/3398
difficulty: medium
patterns: [mathematics, permutation-cycles, number-theory, prime-factorization]
relatedLessons: [a9-permutations, a4-cycle-detection, a8-connected-components, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You have the sorted array 1, 2, …, n and a list p that contains each number from 1 to n exactly once. In every round all elements move at the same time: the element at place i goes to place p_i. The list p stays the same in all rounds. After how many rounds is the array sorted again for the first time? Print this number modulo 10^9 + 7, so the remainder after dividing by 10^9 + 7.

**Example 1** (the CSES example)

```text
Input                 Output
8                     4
5 3 2 6 4 1 8 7
```

```text
start      1 2 3 4 5 6 7 8
round 1    6 3 2 5 1 4 8 7
round 2    4 2 3 1 6 5 7 8
round 3    5 3 2 6 4 1 8 7
round 4    1 2 3 4 5 6 7 8     sorted again
```

In round 1 the element 1 stands at place 1. As p_1 = 5, it goes to place 5.

**Example 2** (an extra example)

```text
Input                     Output
10                        12
4 7 1 9 10 2 5 6 3 8
```

The array is mixed up after each of the rounds 1 to 11. After round 12 it is sorted.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- p contains each number from 1 to n once.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Playing the rounds is easy to write. Find out why it can't be the final program, even if every round were very fast.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Take Example 1 and follow only the element 1. Then follow only the element 2. Write down the rounds in which each of them is at home.
3. Do the same with Example 2. How do you get 12 from what you wrote down?
4. Think about how large the answer can become for n = 200,000, and what that means for the remainder.
5. Test with both examples, with a list that changes nothing, and with n = 1.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Follow one element. It visits some places and then comes home. Which other elements walk along the same places? In which rounds is this one element at home, if you go on for ever?

> [!HINT] Hint 2: the kind of tool you need
> The places split into closed loops, called cycles. An element in a cycle of length L is at home after L, 2L, 3L, … rounds. All elements are at home together after the least common multiple of all cycle lengths.

> [!HINT] Hint 3: almost the whole plan
> Walk through every cycle once and mark its places, to get the lengths. The least common multiple can have hundreds of digits, and you can't compute it from remainders. So split each length into prime powers. For each prime, keep the largest power that occurs in any length. At the end, multiply these powers, with a remainder after each multiplication.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4, and not 16
- [ ] Example 2 gives 12, and not 24
- [ ] A list that changes nothing gives 1, and not 0
- [ ] I can say why I must not take a remainder too early
- [ ] I can say how often my program looks at one place

## 3. Interview script: understand the problem (≈3 min)

**Me:** All elements move at the same time, and always by the same list p. The element at place i goes to place p_i. So p says where something goes, not where it comes from?

**Interviewer:** Right. In the example, p_1 is 5, and the 1 is at place 5 after the first round.

**Me:** Let me follow single elements in Example 1 by hand.

```text
element 1:   place 1 -> 5 -> 4 -> 6 -> 1        at home after 4 rounds
element 2:   place 2 -> 3 -> 2                  at home after 2 rounds
element 7:   place 7 -> 8 -> 7                  at home after 2 rounds
```

**Me:** The elements 5, 4 and 6 walk on the same loop as element 1, so they also need 4 rounds. After round 2 the elements 2, 3, 7 and 8 are at home, but 1, 4, 5 and 6 are not. After round 4 all are at home.

**Interviewer:** What if p changes nothing?

**Me:** Then the array is sorted after every round. The question is "after how many rounds", so I'd say the first time is after round 1, not after 0 rounds.

**Interviewer:** Yes, the answer is 1.

**Me:** And you ask for a remainder, so the number of rounds can be huge. Then I can't count rounds one by one.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | One walk over all places is fine. A few hundred walks are not. |
| p contains each number from 1 to n once | Two elements never go to the same place. This is what makes every way a closed loop. |
| Answer modulo 10^9 + 7 | The exact answer may be too large for `long`. |
| Time limit 1 s | Fast input for 200,001 numbers. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The element at place i moves to place p_i | In a simulation it is `next[p[i]] = now[i]`. |
| At least one round is played | The answer is never 0 rounds. If nothing moves, it is 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| "Modulo" is applied to the exact number of rounds | So I look for the exact smallest number of rounds first, and reduce only what may be reduced. |
| 10^9 + 7 is larger than n | Then each number that I multiply is smaller than the modulus. |

### Edge cases I will keep in mind

- n = 1.
- A list that moves nothing.
- One pair that changes places.
- One loop through all places, with a prime length.
- Loops with common factors, such as 4 and 6.
- An exact answer above 10^9 + 7.

## 4. Think out loud: from first idea to best solution

> "Playing the rounds costs n steps per round, and the number of rounds can have hundreds of digits. So I follow single elements. Each walks on a loop, and it's home after every multiple of the loop length. That gives the least common multiple. Computing it exactly needs big numbers. If I look at its prime factors instead, small numbers are enough."

### Approach 1: Play the rounds (too slow)

#### What I say out loud

> "I keep the array. In each round I write every element to its new place in a second array. After the round I compare with the sorted array. This is the task word for word, so it's my reference for small inputs."

#### Intuition

One round for Example 1:

```text
place        1   2   3   4   5   6   7   8
now          1   2   3   4   5   6   7   8
goes to      5   3   2   6   4   1   8   7
next         6   3   2   5   1   4   8   7
```

Notice that the row "goes to" is the same in every round. It belongs to the places, not to the elements.

#### Algorithm

1. Start with the sorted array and `rounds` = 0.
2. Play a round: `next[p[i]] = now[i]` for every place i. Add 1 to `rounds`.
3. If the array is not sorted, go back to step 2.
4. Print `rounds` modulo 10^9 + 7.

#### Why it is correct

The program does what the statement says, and it stops at the first sorted array after a round. The check comes after the round, so a list that moves nothing gives 1.

Does it always stop? Every element walks on a closed loop; Approach 2 shows why. So there is a round in which all are at home.

#### Dry run

Example 1.

| Round | Array after the round | Sorted? |
|---|---|---|
| 1 | 6 3 2 5 1 4 8 7 | no |
| 2 | 4 2 3 1 6 5 7 8 | no |
| 3 | 5 3 2 6 4 1 8 7 | no |
| 4 | 1 2 3 4 5 6 7 8 | yes, print 4 |

After round 2 the elements 2, 3, 7 and 8 are at home for the first time. In round 3 they leave again.

#### Java code

```java title="Approach 1: play the rounds (only for small answers)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] p = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) p[i] = read(in);

        int[] sorted = new int[n + 1];
        for (int i = 1; i <= n; i++) sorted[i] = i;
        int[] now = sorted.clone();
        long rounds = 0;
        do {
            now = move(now, p);
            rounds++;
        } while (!Arrays.equals(now, sorted));
        System.out.println(rounds % MOD);
    }

    /** One round: the element at place i goes to place p[i]. */
    static int[] move(int[] now, int[] p) {
        int[] next = new int[now.length];
        for (int i = 1; i < now.length; i++) next[p[i]] = now[i];
        return next;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · R)**, where R is the exact number of rounds. R can be far beyond any counting. With loops of the lengths 2, 3, 5, 7, … up to 1663, all primes, n = 200,000 is enough for 261 loops, since the sum of these primes is 199,960. Their least common multiple is the product, a number with 706 digits.

#### Space complexity

**O(n)** for the arrays.

#### The bridge to the next approach

> "In the table, the elements 2 and 3 repeat the same two places again and again. I play these rounds, although I know after two rounds how it goes on. So for each element I only need one number: after how many rounds it's home. And elements on the same loop share this number."

### Approach 2: Loop lengths and an exact least common multiple

#### What I say out loud

> "I walk from place i to p_i and so on, until I'm back. That's a cycle. I mark its places, so each cycle is walked once. All elements of a cycle of length L are at home exactly after the multiples of L. So I need the smallest number that is a multiple of all lengths. It can be huge, so I use `BigInteger`."

#### Intuition

I draw an arrow from each place i to the place p_i.

```mermaid title="Example 1: the arrows i to p_i form three closed loops"
flowchart LR
    P1["1"] --> P5["5"] --> P4["4"] --> P6["6"] --> P1
    P2["2"] --> P3["3"] --> P2
    P7["7"] --> P8["8"] --> P7
```

Notice that every place has one arrow out and one arrow in. So no two loops can touch. A closed loop of a permutation is called a **cycle**. ([[cses-swap-round-sorting|Swap Round Sorting]] uses the same picture for another question.)

In each round, every element walks one arrow. In a cycle of length 4 it is at home after 4, 8, 12, … rounds. In a cycle of length 6 it is at home after 6, 12, 18, … rounds. For Example 2, which has these two cycles:

```text
rounds            1  2  3  4  5  6  7  8  9 10 11 12
cycle of 4                 H           H           H
cycle of 6                       H                 H
                                                   ^ first common H
```

The first common round is the **least common multiple** (lcm) of 4 and 6. That's 12, not 4 · 6 = 24, because 4 and 6 share the factor 2.

The lcm of two numbers a and b is a · b / gcd(a, b). Here gcd is the greatest common divisor, the largest number that divides both.

#### Algorithm

1. `rounds` = 1, no place is marked.
2. For each place that isn't marked: walk along the arrows until a marked place comes. Mark and count the places. The count is `length`.
3. `common` = gcd of `length` and `rounds`. Multiply `rounds` by `length / common`.
4. Print `rounds` modulo 10^9 + 7.

#### Why it is correct

**The walk comes back to its start.** There are only n places, so some place must come a second time. Take the first place that repeats. If it were not the start, two different places would have an arrow to it. But p contains each number once, so only one arrow goes to each place. So the first repeated place is the start.

**When is an element at home?** In a cycle of length L, the element is at its start again after L rounds, and not earlier. From there the same walk begins again. So it's at home exactly after the multiples of L.

**When is the array sorted?** When every element is at home, so when the number of rounds is a multiple of every cycle length. The smallest such number above 0 is the lcm. Taking the lengths in one after another gives the lcm of all of them.

#### Dry run

Example 1:

| Start | Places walked | `length` | `common` | `rounds` |
|---|---|---|---|---|
| 1 | 1, 5, 4, 6 | 4 | 1 | 1 · 4 = 4 |
| 2 | 2, 3 | 2 | 2 | 4 · 1 = 4 |
| 7 | 7, 8 | 2 | 2 | 4 · 1 = 4 |

The places 3, 4, 5, 6 and 8 are already marked when the outer loop comes to them.

Example 2:

| Start | Places walked | `length` | `common` | `rounds` |
|---|---|---|---|---|
| 1 | 1, 4, 9, 3 | 4 | 1 | 1 · 4 = 4 |
| 2 | 2, 7, 5, 10, 8, 6 | 6 | 2 | 4 · 3 = 12 |

#### Java code

```java title="Approach 2: cycle lengths and an exact least common multiple"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.math.BigInteger;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] p = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) p[i] = read(in);

        boolean[] seen = new boolean[n + 1];
        BigInteger rounds = BigInteger.ONE;                 // exact, no remainder yet
        for (int start = 1; start <= n; start++) {
            if (seen[start]) continue;                      // its cycle is already done
            int length = 0;
            for (int i = start; !seen[i]; i = p[i]) {
                seen[i] = true;
                length++;
            }
            int common = gcd(length, rounds.mod(BigInteger.valueOf(length)).intValue());
            rounds = rounds.multiply(BigInteger.valueOf(length / common));
        }
        System.out.println(rounds.mod(BigInteger.valueOf(MOD)));
    }

    /** The greatest common divisor; gcd(a, 0) is a. */
    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + c · w)**, where c is the number of cycles and w is the number of 32-bit words in the big number.

- Each place is marked once, so all walks together take n steps.
- For each cycle there is one remainder and one multiplication of the big number by a small one. Each takes O(w).
- How large is w? Different cycle lengths need at least 1 + 2 + 3 + … places. 1 + 2 + … + 631 = 199,396 still fits into 200,000, but 1 + 2 + … + 632 = 200,028 does not. So there are **at most 631 different lengths**, each below 2^18. The lcm is at most their product, so it has at most 631 · 18 = 11,358 bits, which is 355 words.

So c · w is at most 200,000 · 355 = 7.1 · 10^7. This bound is generous: many cycles and many different lengths don't go together. On my laptop, an input with 180 different prime lengths and more than 55,000 cycles of length 2 took about 0.1 seconds, with the start of the JVM.

#### Space complexity

**O(n)** for p and the marks. The big number adds at most 355 words.

#### The bridge to the next approach

> "This is fast enough. But it needs numbers with hundreds of digits, only to reduce them at the end. Can I reduce them on the way? No: the gcd needs the exact number. If I keep only a remainder, I lose the information which factors are already inside.
>
> So what do I really need to know about the lcm? Which prime powers it contains. These are small numbers, and I can keep them in an array."

### Approach 3: The largest power of each prime (recommended)

#### What I say out loud

> "I split each cycle length into prime powers. A number is a multiple of all lengths if it contains, for each prime, the largest power that occurs in any length. So I store that largest power per prime. In the end I multiply them modulo 10^9 + 7. Multiplications may be reduced, and there's no gcd any more."

#### Intuition

Every number above 1 is a product of prime powers in one way. For example 12 = 4 · 3. ([[cses-counting-divisors|Counting Divisors]] explains this from the beginning.) A number M is a multiple of 6 = 2 · 3 if M contains at least one 2 and at least one 3. It's a multiple of 4 if it contains at least two 2s.

```text
length          power of 2     power of 3
4                    4
6                    2              3
----------------------------------------
largest              4              3         4 · 3 = 12
```

Notice that the 2 from the length 6 isn't needed any more. The 4 already contains it. This is the shared factor that the gcd removed in Approach 2.

#### Algorithm

1. Find the cycle lengths as before.
2. Split each length by trial division: for q = 2, 3, … while q · q ≤ `length`, divide by q as often as possible, and collect these factors in `power`. Set `best[q]` to the larger one of `best[q]` and `power`.
3. If a number above 1 is left, it is a prime. Treat it in the same way.
4. Multiply all entries of `best` that are not 0, with a remainder after each multiplication.

#### Why it is correct

**The rounds.** As in Approach 2, the answer is the lcm of the cycle lengths.

**The lcm from prime powers.** M is a multiple of `length` exactly if, for each prime q, M contains at least the power of q that is in `length`. For all lengths together, M needs the largest of these powers for each q. The product of these largest powers has all that is needed and nothing more. So it's the smallest one.

**The trial division finds primes only.** When q is tried, all smaller factors are already divided out. So if q divides the rest, q is a prime. For other q, `power` stays 1 and `best[q]` becomes 1, which changes nothing in the product. What is left at the end has no factor q with q · q ≤ rest, so it is 1 or a prime.

**The remainder.** The last step only multiplies. In a product, each partial result may be replaced by its remainder. [[cses-exponentiation|Exponentiation]] shows why.

**The 30-second version to say to the interviewer:**

> "I draw an arrow from i to p_i. Each place has one arrow in and one out, so there are only closed cycles. An element is at home after every multiple of its cycle length, so the answer is the least common multiple of the lengths. This number can have hundreds of digits, and a gcd doesn't work with remainders. So I factor each length, keep the largest power of every prime, and multiply these modulo 10^9 + 7. Everything together is linear in n."

#### Dry run

Example 1:

| Start | `length` | Prime powers | `best` afterwards |
|---|---|---|---|
| 1 | 4 | 4 | `best[2]` = 4 |
| 2 | 2 | 2 | `best[2]` = 4, as 2 is smaller |
| 7 | 2 | 2 | `best[2]` = 4 |

The product is 4.

Example 2:

| Start | `length` | Prime powers | `best` afterwards |
|---|---|---|---|
| 1 | 4 | 4 | `best[2]` = 4 |
| 2 | 6 | 2 and 3 | `best[2]` = 4, `best[3]` = 3 |

The product is 4 · 3 = 12. For the length 6, the loop finds q = 2. Then 3 is left, and 2 · 2 > 3 ends the loop. So the 3 is stored by the line after the loop.

#### Java code

```java title="Approach 3: the largest power of each prime (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] p = new int[n + 1];                           // places 1..n
        for (int i = 1; i <= n; i++) p[i] = read(in);

        boolean[] seen = new boolean[n + 1];
        int[] best = new int[n + 1];                        // best[q] = largest power of the prime q in any length
        for (int start = 1; start <= n; start++) {
            if (seen[start]) continue;                      // its cycle is already done
            int length = 0;
            for (int i = start; !seen[i]; i = p[i]) {
                seen[i] = true;
                length++;
            }
            for (int q = 2; q * q <= length; q++) {
                int power = 1;
                while (length % q == 0) {
                    length /= q;
                    power *= q;
                }
                best[q] = Math.max(best[q], power);
            }
            if (length > 1) best[length] = Math.max(best[length], length);  // a prime is left
        }

        long rounds = 1;
        for (int q = 2; q <= n; q++) {
            if (best[q] > 0) rounds = rounds * best[q] % MOD;
        }
        System.out.println(rounds);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n).**

- All walks together mark each place once: n steps.
- Splitting a length L tries at most √L values of q, plus at most log₂ L divisions that work. Both together are never more than about 2L. All lengths add up to n, so all splits together are O(n).
- The final loop has n steps.

For n = 200,000 that is well below 10^6 simple steps, far under the rough 10^8 per second. Reading the input takes longer than the calculation.

#### Space complexity

**O(n)**: three arrays with n + 1 places.

## 5. Comparison table

n = number of places, R = the exact number of rounds, c = number of cycles, w = words of the exact answer (at most 355 here). Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play the rounds (too slow) | O(n · R) | O(n · R), R can have 706 digits | O(n) |
| 2. Exact least common multiple | O(n + c · w) | O(n + c · w) | O(n + w) |
| 3. Largest power of each prime | O(n) | O(n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play the rounds (too slow) | The statement word for word | Hopeless for large answers | To check small inputs |
| 2. Exact least common multiple | Short, needs no prime factors | Needs big numbers | If the language has big numbers and you want the exact answer |
| 3. Largest power of each prime | Only small numbers | A few more lines | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Explain the cycles first, because that is the main idea. Then say why the lcm can't be computed from remainders.

**Is it optimal?** In the worst case a correct program must read essentially all of p, so O(n) is a lower bound. Approach 3 reaches it.

**When another one is better in practice:** if the exact number is asked, take Approach 2. It also passes the limits here. I prefer Approach 3 because it shows that I know what a remainder destroys.

**Where to stop:** after Approach 3. A table of smallest prime factors would make the splitting faster, but the splitting is not the slow part.

## 7. Interview script: code it and test it

### What I say while coding

> "Places count from 1, so all arrays have n + 1 places."

> "The inner loop stops at the first marked place. That's the start of this cycle, because no other cycle can lead into it."

> "I destroy `length` while I split it. That's fine, as I don't need it afterwards."

> "`best[q]` holds the whole power, 8 for example, and not the exponent 3. Then I only multiply at the end."

> "`rounds` is a `long`: a remainder below 10^9 + 7 times a power up to 200,000 is about 2 · 10^14."

### Testing out loud

**A normal case, Example 2:** the cycle 1, 4, 9, 3 has length 4, and `best[2]` = 4. The cycle 2, 7, 5, 10, 8, 6 has length 6 with the powers 2 and 3. So `best[2]` stays 4, `best[3]` = 3, and it prints 12. Correct.

**n = 1:** one cycle of length 1. The splitting loop doesn't start, as 2 · 2 > 1, and nothing is left. The product of nothing is 1. Correct.

**Nothing moves, `1 2 3 4 5`:** five cycles of length 1. It prints 1. Correct.

**One pair, `2 1`:** length 2. The loop doesn't start, because 4 > 2. The rest 2 is stored in `best[2]`. It prints 2. Correct.

**One loop with a prime length, `2 3 4 5 1`:** length 5. q = 2 doesn't divide it, so `best[2]` becomes 1, which is harmless. The rest 5 goes into `best[5]`. It prints 5. Correct.

**Loops with common factors:** Example 1 has the lengths 4, 2, 2 and prints 4. Example 2 has 4 and 6 and prints 12. Correct.

**An answer above the modulus:** ten cycles with the first ten primes 2, 3, 5, …, 29 as lengths need n = 129. The exact number of rounds is 6,469,693,230, and the program prints 469693188. That's the right remainder.

**Official tests:** the site stores three of the seven CSES tests, with n up to 16. All programs on this page pass them. For large n, my own tests build permutations from chosen cycle lengths and compare with the exact lcm of these lengths.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Direction of the move, at least one round |
| Simulation | 3 min | Say it, and say why R is too large |
| Cycles | 9 min | Draw the arrows, follow one element, lcm |
| The remainder problem | 6 min | Why gcd fails with remainders, prime powers |
| Code | 8 min | Marks, splitting, product |
| Test | 5 min | 4 and 6, nothing moves, a prime |
| Challenges and follow-ups | 9 min | Size of the answer, many rounds at once |
| Reserve | 2 min | |

**Where the time should go:** into the drawing with the arrows, and into the reason why the lcm must not be reduced on the way.

**If you get stuck:**

1. Stop looking at the whole array. Follow one element on paper until it's home.
2. If you see the cycles but not the lcm, write the rounds 1 to 12 in a line and mark when each cycle is at home.
3. If the prime powers don't come to you, write the version with `BigInteger`. It is correct and fast enough here.

## 9. Interviewer challenges

### About the idea

#### Why can't you compute the least common multiple modulo 10^9 + 7 step by step?

**What they are testing:** whether you know which operations work with remainders.

**How to reason:** adding and multiplying work with remainders. Look for the step that does something else.

**What I say:** "The step `lcm = lcm / gcd(lcm, length) * length` needs the gcd of the exact lcm. A remainder has other factors than the number itself. For example, 6,469,693,230 is a multiple of 5, but its remainder 469,693,188 isn't. So the gcd would be wrong as soon as the exact value passes the modulus."

**Nuance:** such a bug doesn't show up in small tests. With the lengths 2, 3, 5, …, 29 in this order the wrong program is even right, because the modulus is only passed at the last step. With 29 first and 2 last, it prints 78282198 instead of 469693188 (verified).

#### How do you know that the walk returns to the start, and doesn't run into a loop somewhere else?

**What they are testing:** whether you use the fact that p is a permutation.

**How to reason:** what would the picture look like if the walk entered a loop from outside?

**What I say:** "The place where it enters the loop would have two arrows in, one from the loop and one from outside. So p would contain this number twice. That's impossible here."

**Nuance:** if p may contain a number twice, the walk can have a tail before the loop. Then an array element could be overwritten, and the task itself would make no sense.

#### How large can the answer be, and does your program feel it?

**What they are testing:** whether you can estimate, and whether you chose the types for a reason.

**How to reason:** find lengths with a small sum and a large lcm.

**What I say:** "Prime lengths share no factors. All primes up to 1663 have the sum 199,960, so they fit into n = 200,000, and their product has 706 digits. My program never holds this number. It holds prime powers up to 200,000 and remainders."

**Nuance:** I don't claim that 706 digits is the maximum. Finding the best set of lengths is a problem of its own, known as Landau's function.

## 10. Follow-up questions the interviewer might ask

**"What does the array look like after r rounds, with r up to 10^18?"**
In a cycle of length L, an element moves r mod L places along the cycle. Write each cycle into a list and read the target place from it. O(n) time and O(n) space. [[cses-planets-queries-i|Planets Queries I]] asks this for single places, also without the permutation property.

**"The array is sorted by swaps instead. How many swaps of two elements do you need at least?"**
A swap can split one cycle into two, but not more. The sorted array has n cycles. So n − c swaps are needed, and they are enough. O(n) time and space.

**"For a given n, which permutation needs the most rounds?"**
Only lengths that are powers of different primes matter. This is a knapsack: dp[s] is the best product with the sum s, and each prime may be used with one of its powers. The products are huge, so I would compare logarithms or use `BigInteger`. That takes at most n steps for each prime power up to n, and O(n) stored values.

**"The array has equal elements. After how many rounds does it look the same again?"**
Then a cycle can look the same earlier. For each cycle, write down the values along it and find the smallest rotation that gives the same sequence. The answer is the lcm of these smaller periods. With the method of [[cses-finding-periods|Finding Periods]], it is O(n) time and space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying the lengths.** Without the gcd, Example 1 gives 16 instead of 4, and Example 2 gives 24 instead of 12 (verified).
- **Taking the longest cycle.** It's right for Example 1 by luck. Example 2 would give 6, but its answer is 12.
- **Reducing the lcm on the way.** See the first challenge. The error only shows up with large answers.
- **Thinking that the answer is at most n.** That's true for one cycle. Several cycles together can need far more rounds.

### Implementation mistakes

> [!MISTAKE] Forgetting the prime that is left
> Without the line after the splitting loop, `2 1` gives 1 instead of 2, and Example 2 gives 4 instead of 12 (verified). Example 1 still gives 4, so it doesn't reveal the bug.

- **Multiplying entries that are 0.** `best[q]` is 0 for values that were never reached. Without the test `best[q] > 0`, Example 1 gives 0 (verified).
- **Collecting powers instead of keeping the largest.** With `best[q]` multiplied by `power` for every length, Example 2 gives 24 (verified).
- **Checking before the first round.** With `while` instead of `do … while` in Approach 1, a sorted start gives 0 instead of 1 (verified).
- **Moving in the wrong direction.** `next[i] = now[p[i]]` plays the rounds backwards. The number of rounds stays the same, as the cycles keep their lengths, but each array on the way is different.

## 12. Pattern recognition

**The pattern:** a rule that is applied again and again to a permutation. Split the permutation into cycles, solve each cycle alone, and combine the lengths with the least common multiple.

**Signals in the problem statement:**

- "The element at place i moves to place p_i", the same in each round.
- Each number from 1 to n appears once.
- "For the first time", "again", "after how many rounds".
- The answer is asked modulo a prime, although the input is small.

**Related problems in this list:**

- [[cses-swap-round-sorting|Swap Round Sorting]]: cycles of a permutation, with swaps instead of moves.
- [[cses-planets-cycles|Planets Cycles]]: each place has one arrow out, but maybe several in, so there are tails before the loops.
- [[cses-counting-divisors|Counting Divisors]]: the prime factors that are used here, from the beginning.
- [[cses-divisor-analysis|Divisor Analysis]]: a huge number that is only known by its prime powers.
- [[cses-christmas-party|Christmas Party]]: counts permutations by looking at their cycles.

**Takeaway:** if everything repeats, find the period of each part. If the common period is too large to hold, hold its prime powers.

## 13. 60-second revision card

**Key insight:** the arrows i → p_i form closed cycles. The array is sorted after r rounds exactly if r is a multiple of every cycle length.

**Invariant:** after some cycles, the product of all `best[q]` is the lcm of their lengths. It is never multiplied out before the end.

**Complexity:** O(n) time and space.

**Code skeleton:**

```java title="Permutation Rounds with prime powers"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] p = new int[n + 1], best = new int[n + 1];
        for (int i = 1; i <= n; i++) p[i] = read(in);
        boolean[] seen = new boolean[n + 1];
        for (int start = 1; start <= n; start++) {
            int length = 0;
            for (int i = start; !seen[i]; i = p[i]) {
                seen[i] = true;
                length++;
            }
            for (int q = 2; q * q <= length; q++) {
                int power = 1;
                for (; length % q == 0; length /= q) power *= q;
                best[q] = Math.max(best[q], power);
            }
            if (length > 1) best[length] = Math.max(best[length], length);
        }
        long rounds = 1;
        for (int power : best) if (power > 1) rounds = rounds * power % 1_000_000_007;
        System.out.println(rounds);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- lcm, not product and not maximum.
- No gcd with remainders.
- The prime that is left after the splitting loop.
- If nothing moves, the answer is 1.

**What to say in one breath:** "Each place has one arrow in and one out, so the elements walk on cycles. An element is at home after every multiple of its cycle length, so I need the least common multiple. It's too large to hold, and a gcd doesn't work with remainders. So I keep the largest power of each prime over all lengths and multiply these at the end."
