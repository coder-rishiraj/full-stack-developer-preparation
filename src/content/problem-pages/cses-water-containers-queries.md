---
problemId: cses-water-containers-queries
title: Water Containers Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/3214
difficulty: medium
patterns: [additional, number-theory, gcd, bfs]
relatedLessons: [b1-number-methods, a8-bfs, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There are two water containers. Container A holds up to a units, container B up to b units. At the beginning both are empty. You have as much water as you like, and you may make these moves:

- Fill a container completely.
- Empty a container completely.
- Move water from one container to the other one, until the first is empty or the second is full.

At the end, container A must hold exactly x units. It doesn't matter what is in B. For each of n independent questions (a, b, x), print `YES` if this is possible, and `NO` otherwise.

**Example 1** (the CSES example)

```text
Input                 Output
7                     YES
5 3 4                 YES
1 1 1                 NO
1 1 2                 NO
2 2 1                 YES
123 456 42            YES
1000 999 123          NO
1000 998 123
```

For `5 3 4`: fill B and move the 3 units to A. Fill B again and move: 2 units fit, A is full, and 1 unit stays in B. Empty A, move the 1 unit, fill B and move its 3 units. Now A holds 4.

For `1 1 2`, A is too small. For `2 2 1`, only 0 or 2 units can be in A.

**Example 2** (an extra example)

```text
Input                 Output
3                     NO
6 4 3                 NO
3 5 4                 YES
3 5 1
```

With volumes 6 and 4, I can't get an odd number of units. For `3 5 4`, there would be room for 4 units in B, but the water must be in A.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000 questions.
- 1 ≤ a, b, x ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. With paper and small volumes, you can find the rule by yourself. The more interesting part is to say why the rule is right in both directions.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Take the volumes 5 and 3. Which amounts can A hold?
3. Do the same for 6 and 4, and for 6 and 3.
4. Guess a rule. Test it with `3 5 4`.
5. Explain why other amounts are impossible, and why all the ones you allow are possible.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose both volumes are even. Can an odd amount ever appear in a container? What about volumes that are both divisible by 3?

> [!HINT] Hint 2: the kind of tool you need
> The greatest common divisor g of a and b divides every amount that can appear. For the other direction, always do the same thing: fill B, pour it into A, and empty A whenever it is full. Watch the amount in A.

> [!HINT] Hint 3: almost the whole plan
> The answer is YES exactly if x ≤ a and x is divisible by gcd(a, b). After t fillings of B, container A holds the remainder of t · b divided by a. These remainders take every multiple of g below a. Compute the gcd by repeated division with remainder.

**Check yourself before revealing the walkthrough**

- [ ] All seven answers of Example 1 are right
- [ ] `3 5 4` gives NO, although B has room for 4 units
- [ ] x = a always gives YES
- [ ] I can show that every allowed amount is really possible

## 3. Interview script: understand the problem (≈3 min)

**Me:** When I move water, I can't stop where I want?

**Interviewer:** Right. You stop when one container is empty or the other one is full. There are no marks on the containers.

**Me:** The x units must be in container A at the end. Is it fine if B still holds water?

**Interviewer:** Yes. Only A counts.

**Me:** So x can't be larger than a. And do you want the moves, or only yes or no?

**Interviewer:** Only yes or no. The moves are another problem.

**Me:** Let me try 5 and 3 by hand, always pouring from B to A:

```text
fill B, move            A = 3   B = 0
fill B, move            A = 5   B = 1        A is full
empty A, move           A = 1   B = 0
fill B, move            A = 4   B = 0        4 is reached
```

**Me:** The amount in A goes 3, 1, 4. That is 3, 6 − 5 and 9 − 5: the remainders of 3, 6 and 9 when I divide by 5. That looks like a rule.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| a, b, x up to 10^9 | I can't walk through the possible amounts. I need a formula, or a number of steps like log a. |
| n ≤ 1000 questions | Each question may take thousands of steps, but not millions. |
| x ≥ 1 | The empty container at the start is never the answer. |
| The water must be in A | x ≤ a is necessary, even if b is larger. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A move ends when one container is empty or the other is full | All amounts come from adding and subtracting a and b. |
| B may hold anything at the end | I have only one condition to reach. |
| Yes or no is enough | A proof can replace the search for the moves. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The questions are independent | Each one starts with empty containers. |
| `YES` and `NO` in capital letters, one per line | That's how the example looks. |

### Edge cases I will keep in mind

- x = a: one filling is enough.
- x larger than a, but not larger than b.
- a = b.
- A volume of 1.
- One volume divides the other one.
- The largest values.

## 4. Think out loud: from first idea to best solution

> "I can visit all states of the two containers. Then I notice that one simple routine reaches everything that is possible. And then I see which numbers this routine produces: the multiples of the greatest common divisor."

### Approach 1: Visit all states (too slow)

#### What I say out loud

> "A state is a pair: water in A and water in B. I start with two empty containers and try all six moves from each state. If I ever see x units in A, the answer is yes."

#### Intuition

The past doesn't matter. What I can do next depends only on the two amounts. So this is a search in a graph, where the states are the nodes and the moves are the edges.

For the volumes 6 and 4, the search finds these ten states:

```mermaid title="All states (water in A, water in B) for the volumes 6 and 4, with the moves that matter"
flowchart LR
    S["(0,0)"] -- "fill A" --> A["(6,0)"]
    A -- "A to B" --> B["(2,4)"]
    B -- "empty B" --> C["(2,0)"]
    C -- "A to B" --> D["(0,2)"]
    D -- "fill A" --> E["(6,2)"]
    E -- "A to B" --> F["(4,4)"]
    F -- "empty B" --> G["(4,0)"]
    G -- "A to B" --> H["(0,4)"]
    S -- "fill B" --> H
    H -- "fill A" --> I["(6,4)"]
```

Notice that all numbers are even. And in each state, at least one container is empty or full, because every move ends like this.

#### Algorithm

1. Put the state (0, 0) into a queue and into a set of known states.
2. Take a state from the queue. If A holds x units, answer yes.
3. Compute the results of the six moves. Add each new state to the queue and to the set.
4. If the queue is empty, answer no.

#### Why it is correct

This is a [[a8-bfs|breadth-first search]]. It finds every state that can be reached by any sequence of moves, and no other one. A move that changes nothing leads to a known state and does no harm.

#### Dry run

`6 4 3` from Example 2.

| Step | State | New states | Known states |
|---|---|---|---|
| 1 | (0, 0) | (6, 0), (0, 4) | 3 |
| 2 | (6, 0) | (6, 4), (2, 4) | 5 |
| 3 | (0, 4) | (4, 0) | 6 |
| 4 | (6, 4) | – | 6 |
| 5 | (2, 4) | (2, 0) | 7 |
| 6 | (4, 0) | (4, 4) | 8 |
| 7 | (2, 0) | (0, 2) | 9 |
| 8 | (4, 4) | (6, 2) | 10 |
| 9, 10 | (0, 2), (6, 2) | – | 10 |

The queue is empty, and A never held 3 units. It prints `NO`.

#### Java code

```java title="Approach 1: visit all states (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int tests = read(in);
        StringBuilder out = new StringBuilder();
        for (int t = 0; t < tests; t++) {
            int a = read(in), b = read(in), x = read(in);
            out.append(search(a, b, x) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    /** Visits every state that can be reached. A state is {water in A, water in B}. */
    static boolean search(int a, int b, int x) {
        Set<Long> seen = new HashSet<>();
        Deque<int[]> queue = new ArrayDeque<>();
        visit(0, 0, seen, queue);
        while (!queue.isEmpty()) {
            int[] state = queue.poll();
            int p = state[0], q = state[1];
            if (p == x) return true;
            visit(a, q, seen, queue);                       // fill A
            visit(p, b, seen, queue);                       // fill B
            visit(0, q, seen, queue);                       // empty A
            visit(p, 0, seen, queue);                       // empty B
            int right = Math.min(p, b - q), left = Math.min(q, a - p);
            visit(p - right, q + right, seen, queue);       // move from A to B
            visit(p + left, q - left, seen, queue);         // move from B to A
        }
        return false;
    }

    static void visit(int p, int q, Set<Long> seen, Deque<int[]> queue) {
        if (seen.add((long) p << 32 | q)) queue.add(new int[] {p, q});
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(a + b)** expected per question, assuming the hash codes of the states spread well. In each reached state, one container is empty or full. There are fewer than 2(a + 1) + 2(b + 1) such states, with six moves each. For the volumes 1000 and 999, the search found 3,998 states. For 10^9 it would need billions of steps, and the memory would not be enough either.

#### Space complexity

**O(a + b)** for the set and the queue.

#### The bridge to the next approach

> "The search tries all orders of moves. But most moves are silly: filling a container and emptying it again leads nowhere. In my example by hand, one routine was enough: fill B, pour into A, empty A when it's full. If this routine reaches everything that is possible, I need no set and no queue, only one number."

### Approach 2: Pour B into A again and again (too slow)

#### What I say out loud

> "I only fill B and only empty A. After each filling of B, I pour everything into A, and whenever A is full, I empty it. What stays in A is the old amount plus b, modulo a. I follow this number until it comes back to 0."

#### Intuition

One round, with r units in A at the start:

```text
A holds r, B is empty
fill B                  A: r           B: b
move B to A             A: up to a     B: the rest
A full? empty it        A: 0           B: the rest
... repeat until B is empty ...
A holds (r + b) mod a, B is empty
```

All together, r + b units went to A, and some full loads of a units were thrown away. So the rest is the remainder of a division by a.

For a = 5 and b = 3, the amounts in A are:

```text
0  ->  3  ->  1  ->  4  ->  2  ->  0        all amounts below 5
```

For a = 6 and b = 4:

```text
0  ->  4  ->  2  ->  0                      only 2 and 4
```

Notice that the sequence always comes back to 0, and then it repeats.

#### Algorithm

1. If x > a, answer no. If x = a, answer yes: fill A once.
2. Start with `inA = 0`.
3. Replace `inA` by `(inA + b) % a`. If it's x, answer yes.
4. If it's 0, answer no. Otherwise repeat step 3.

#### Why it is correct

Each value of `inA` belongs to real moves, so a yes is right.

For the other direction, I need two things. The next approach proves them: every amount that is possible in any way is divisible by g = gcd(a, b), and the routine visits every multiple of g below a. So if the routine doesn't meet x before it comes back to 0, no other sequence of moves can reach it.

The loop ends, because there are at most a different remainders. And the first one that repeats is 0: from equal remainders I could go back step by step to earlier equal ones.

#### Dry run

| Question | `inA` after each round | Result |
|---|---|---|
| `5 3 4` | 3, 1, 4 | 4 is found: YES |
| `6 4 3` | 4, 2, 0 | back to 0: NO |
| `3 5 4` | no round, since 4 > 3 | NO |
| `3 5 1` | 2, 1 | 1 is found: YES |

#### Java code

```java title="Approach 2: pour B into A again and again (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int tests = read(in);
        StringBuilder out = new StringBuilder();
        for (int t = 0; t < tests; t++) {
            int a = read(in), b = read(in), x = read(in);
            out.append(pour(a, b, x) ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    /** Fills B again and again and pours it into A. A is emptied whenever it is full. */
    static boolean pour(int a, int b, int x) {
        if (x >= a) return x == a;                          // more than a doesn't fit, and a is one filling
        int inA = 0;
        do {
            inA = (inA + b) % a;                            // below 2 * 10^9 before %, so int is enough
            if (inA == x) return true;
        } while (inA != 0);
        return false;                                       // from here on, everything repeats
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(a)** per question in the worst case, because the sequence can visit all remainders. For `1000000000 999999999 1`, the program made 999,999,999 rounds and took about 4 seconds on my laptop. And there can be 1000 such questions.

#### Space complexity

**O(1).**

#### The bridge to the next approach

> "The routine visits its numbers in a complicated order. But I don't care about the order, only about the set. For 5 and 3 it was every amount. For 6 and 4 it was the even ones. If I can say in advance which remainders appear, I don't need to visit them."

### Approach 3: The greatest common divisor (recommended)

#### What I say out loud

> "Let g be the greatest common divisor of a and b. Every amount that appears is a multiple of g, because I only add and subtract a and b. And every multiple of g up to a does appear. So I check x ≤ a and x mod g = 0."

#### Intuition

Measure the water in portions of g units. Both containers hold a whole number of portions. A move never breaks a portion. So a target with a broken portion is impossible.

Why should every whole number of portions be possible? For a = 5 and b = 3, the steps of size 3 around a circle of 5 places visit all places:

```text
place           0    1    2    3    4
visited after   0    2    4    1    3     fillings of B
```

If the step and the size of the circle have no common divisor, the walk can't return to a place too early. With a common divisor g, the same picture is true for portions of g units.

#### Algorithm

1. Compute g = gcd(a, b) with **Euclid's algorithm**: replace (a, b) by (b, a mod b) until the second number is 0. The first one is g.
2. Print `YES` if x ≤ a and x mod g = 0. Otherwise print `NO`.

#### Why it is correct

**Only multiples of g are possible.** I show that both amounts are always multiples of g. At the start, both are 0. Filling sets an amount to a or b. Emptying sets it to 0. Moving changes one of these: a container becomes empty, and the other one gets the sum of both amounts. Or a container becomes full with a or b units, and the other one keeps the sum minus a or b. Sums and differences of multiples of g are multiples of g. And A can't hold more than a units.

**All multiples of g up to a are possible.** For x = a, fill A. For x < a, use the routine of Approach 2. After t rounds, A holds (t · b) mod a. Write a = g · a' and b = g · b'. Then a' and b' have no common divisor larger than 1. I look at the rounds t = 0, 1, …, a' − 1.

- Suppose two rounds s < t give the same remainder. Then a divides (t − s) · b, so a' divides (t − s) · b'. Since a' and b' have no common divisor, a' divides t − s. But t − s is between 1 and a' − 1. That's impossible.
- So these a' remainders are all different. Each one is a multiple of g, and each is at least 0 and below a. There are exactly a' such multiples: 0, g, 2g, …, a − g. So each of them appears.

This also completes the proof for Approach 2.

**Euclid's algorithm finds g:** a number that divides a and b also divides the remainder a mod b, because this is a minus a multiple of b. And a number that divides b and a mod b also divides a. So the common divisors never change, and for (g, 0) the largest one is g.

**The 30-second version to say to the interviewer:**

> "Both amounts always stay multiples of the gcd, because all moves add or subtract the volumes. In the other direction, I pour B into A again and again and empty A when it's full. After t fillings, A holds t · b mod a. The first a/g of these values are all different multiples of g below a, and there are exactly a/g of them. So every multiple appears. The answer is yes exactly if x ≤ a and g divides x."

#### Dry run

| Question | Pairs of Euclid's algorithm | g | x ≤ a? | x mod g | Answer |
|---|---|---|---|---|---|
| `5 3 4` | (5, 3), (3, 2), (2, 1), (1, 0) | 1 | yes | 0 | YES |
| `6 4 3` | (6, 4), (4, 2), (2, 0) | 2 | yes | 1 | NO |
| `3 5 1` | (3, 5), (5, 3), (3, 2), (2, 1), (1, 0) | 1 | yes | 0 | YES |
| `123 456 42` | (123, 456), (456, 123), (123, 87), (87, 36), (36, 15), (15, 6), (6, 3), (3, 0) | 3 | yes | 0 | YES |
| `3 5 4` | not computed, since 4 > 3 | | no | | NO |

If the first number is smaller, as in `3 5 1`, the first step only exchanges the two.

#### Java code

```java title="Approach 3: the greatest common divisor (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int tests = read(in);
        StringBuilder out = new StringBuilder();
        for (int t = 0; t < tests; t++) {
            int a = read(in), b = read(in), x = read(in);
            out.append(x <= a && x % gcd(a, b) == 0 ? "YES" : "NO").append('\n');
        }
        System.out.print(out);
    }

    /** The largest number that divides both a and b. */
    static int gcd(int a, int b) {
        while (b != 0) {
            int rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The check `x <= a` comes first. If it fails, Java doesn't evaluate the second part of `&&`, so the gcd isn't even computed.

#### Time complexity

**O(log(min(a, b)))** per question. After two steps, the larger number is less than half of what it was: a mod b is always smaller than a/2 for b ≤ a. So there are at most about 60 divisions for numbers up to 10^9. The worst pairs are neighbours in the Fibonacci sequence: `701408733 433494437` needs 42 divisions (counted). For 1000 questions, that's at most some ten thousand steps.

#### Space complexity

**O(1)** without the output.

## 5. Comparison table

a and b are the volumes. The table shows one question. Approach 1 uses a hash set, the others don't depend on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Visit all states | O(a + b) | O((a + b)²) if all hash codes collide | O(a + b) |
| 2. Pour again and again | O(a) | O(a) | O(1) |
| 3. Greatest common divisor | O(log(min(a, b))) | O(log(min(a, b))) | O(1) |

The worst case of the hash set is a theoretical one. In modern Java, a crowded bucket becomes a tree for keys such as `Long`, which makes it much better. That's a property of the implementation.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Visit all states | Needs no idea; can also give the moves | Impossible for 10^9 | To find the rule and to check it |
| 2. Pour again and again | Shows real moves, no memory | Up to 10^9 rounds per question | As the main step of the proof |
| 3. Greatest common divisor | A few divisions | Must be proved | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But don't state only the formula. The interviewer wants to hear both directions: why nothing else is possible, and how to reach each multiple.

**Is it optimal?** Reading the numbers is necessary, and 42 divisions at most are hardly more than that. There is nothing to improve for these limits.

**When another one is better in practice:** if the moves are wanted, Approach 2 gives a list of them. For the cheapest list, see [[cses-water-containers-moves|Water Containers Moves]].

**Where to stop:** after the proof. The code takes two minutes.

## 7. Interview script: code it and test it

### What I say while coding

> "I read all numbers with a fast reader and collect the answers in one string."

> "The gcd is a loop with a remainder. I don't need to sort a and b first, because the first step exchanges them if necessary."

> "The condition has two parts. x ≤ a is about the size of the container, and it's about a, not about the larger volume."

> "All numbers fit into `int`, and I never add or multiply. So nothing can overflow."

### Testing out loud

**A normal case, Example 1:** the gcds for the questions are 1, 1, –, 2, 3, 1 and 2. For the third question, x is larger than a. 4, 1, 42 and 123 are divisible by 1, 1, 3 and 1. The numbers 1 and 123 are not divisible by 2. The output is `YES YES NO NO YES YES NO`. Correct.

**x = a, `6 4 6`:** the gcd 2 divides 6. `YES`. In general, g divides a, so this case needs no extra line.

**x above a, `6 4 8` and `3 5 4`:** the first check fails. `NO` for both, although 8 is a multiple of 2 and B could hold 4 units.

**Equal volumes, `2 2 1`:** the gcd is 2. `NO`. Only 0 and 2 units are possible.

**A volume of 1, `1 1000000000 1`:** the pairs are (1, 10^9), (10^9, 1), (1, 0). The gcd is 1. `YES`.

**One volume divides the other, `6 3 3`:** the gcd is 3. `YES`: fill B and move it to A.

**The largest values, `1000000000 1000000000 500000000`:** the gcd is 10^9. `NO`. And `1000000000 999999999 500000000` has the gcd 1: `YES`.

**Official tests:** all programs pass the two stored CSES tests, which have 1000 questions with small volumes each. I also compared the rule with a table of all states for all volumes up to 14 and all x up to 16.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | How a move ends, x must be in A |
| Small examples | 6 min | 5 and 3, 6 and 4; guess the rule |
| Only multiples | 5 min | Go through the three kinds of moves |
| All multiples | 10 min | The routine, remainders, why they are different |
| Code | 5 min | gcd and one condition |
| Test | 4 min | `3 5 4`, x = a, equal volumes |
| Challenges and follow-ups | 9 min | The moves, more containers |
| Reserve | 2 min | |

**Where the time should go:** into the second direction of the proof. Many candidates know the rule but can't say why each multiple is reached.

**If you get stuck:**

1. List all amounts for small volumes. The pattern shows up after two or three pairs.
2. If the proof is hard, do it for volumes without a common divisor first. Then measure in portions of g.
3. If you forgot Euclid's algorithm, say the rule and write a slow gcd first: try all divisors up to the square root.

## 9. Interviewer challenges

### About the proof

#### You can also pour from A to B. Couldn't that give amounts that your routine misses?

**What they are testing:** whether you see that the two directions of the proof belong together.

**How to reason:** the first direction covers all moves, not only the ones of the routine.

**What I say:** "The first part of the proof looks at all six moves. Whatever I do, both amounts stay multiples of g. And the routine already reaches every multiple of g up to a. So nothing is left that another order of moves could add."

**Nuance:** other orders can be shorter or use less water. That matters for the sister problem, not here.

#### Why do the remainders not repeat before all multiples were visited?

**What they are testing:** the central step of the proof.

**How to reason:** assume that two rounds give the same amount, and look at the difference.

**What I say:** "If rounds s and t give the same remainder, then (t − s) · b is a multiple of a. In portions of g: (t − s) · b' is a multiple of a'. The two numbers a' and b' share no divisor, so a' must divide t − s. That means they are at least a' rounds apart. So the first a' rounds are all different, and there are only a' possible values."

**Nuance:** the step "a' shares nothing with b', so it divides the other factor" is a known fact about divisors. It follows from writing the numbers as products of primes.

### About the rule

#### What if the x units may be in either container?

**What they are testing:** whether you know where x ≤ a comes from.

**How to reason:** exchange the names of the containers.

**What I say:** "By symmetry, B can hold every multiple of g up to b. So the condition becomes x ≤ max(a, b), with the same gcd."

**Nuance:** if the x units may be split over both containers, the limit is a + b. Every multiple of g up to a + b is possible: for x ≥ a, bring x − a into B first, and then fill A.

#### Is the recursion or loop of Euclid's algorithm fast enough for the worst input?

**What they are testing:** whether you can bound it, instead of saying "it's logarithmic".

**How to reason:** compare a mod b with a/2.

**What I say:** "For b ≤ a, the remainder a mod b is smaller than a/2. If b is at most a/2, the remainder is smaller than b. If b is larger, the quotient is 1, and the remainder is a − b. So every second step halves the number. That's at most about 60 steps for 10^9. The worst real case is 42 or 43, for Fibonacci numbers."

**Nuance:** gcd by repeated subtraction can be slow: for 10^9 and 1 it needs 10^9 steps. That is the same trap as in Approach 2.

## 10. Follow-up questions the interviewer might ask

**"Print the moves."**
Follow the routine of Approach 2 and write down each move. The list can have about 2(a + b) / g moves. For the smallest amount of moved water, see [[cses-water-containers-moves|Water Containers Moves]].

**"There are three or more containers."**
All amounts stay multiples of the gcd of all volumes. And the routine works with a mix of rounds: each round may take a different second container, and A holds the sum modulo a. So the rule is the same with the gcd of all volumes. O(k + log V) time for k containers and volumes up to V, O(1) space.

**"How many fillings of B does the routine need?"**
Solve t · b ≡ x (mod a). After dividing by g, t is x' times the inverse of b' modulo a', where x' = x / g. The extended version of Euclid's algorithm gives the inverse. O(log a) time, O(1) space.

**"The volumes can have 10^18 as a value."**
The method stays, with `long`. There are at most about 90 divisions. O(log a) time.

**"Count the values of x that are possible."**
All multiples of g from g to a: that's a / g. O(log a) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Forgetting that x must fit into A.** Without `x <= a`, the question `1 1 2` gives YES instead of NO (verified).
- **Comparing x with the larger volume.** With `x <= max(a, b)`, all answers of Example 1 are still right. But `3 5 4` gives YES instead of NO (verified).
- **Giving only one direction of the proof.** "All amounts are multiples of g" doesn't show that each multiple is possible.
- **Assuming that one can stop pouring at any moment.** Then every amount would be possible.

### Implementation mistakes

> [!MISTAKE] Simulating the routine for large volumes
> It looks harmless, because one round is a single addition and a remainder. But the question `1000000000 999999999 1` needs 999,999,999 rounds (verified).

- **A table `boolean[a + 1][b + 1]` for the states.** For volumes of 10^9 it can't be created. Even for small volumes it's wasteful, because only the states at the border are used.
- **Printing `Yes` instead of `YES`.** The output must match exactly.
- **Using `Scanner` and `println` for each answer.** With 1000 questions it still works, but it's a bad habit for larger inputs.

## 12. Pattern recognition

**The pattern:** if all operations add or subtract two fixed numbers, every result is a multiple of their gcd. And by repeating one step modulo the other number, each multiple appears.

**Signals in the problem statement:**

- Two fixed step sizes, volumes or lengths.
- "Is it possible to reach exactly x?"
- Values up to 10^9, with only yes or no as the answer.
- Repeating a step in a circle.

**Related problems in this list:**

- [[cses-water-containers-moves|Water Containers Moves]]: the same containers, but with the cheapest list of moves.
- [[cses-common-divisors|Common Divisors]]: more about divisors that numbers share.
- [[nc-greatest-common-divisor-of-strings|Greatest Common Divisor of Strings]]: Euclid's algorithm for words.
- [[cses-bouncing-ball-cycle|Bouncing Ball Cycle]]: two lengths that come back to the start together.
- [[nc-open-the-lock|Open the Lock]]: a search over states, as in Approach 1.

**Takeaway:** look for a quantity that no move can break. Then show that one simple routine reaches everything that is left.

## 13. 60-second revision card

**Key insight:** A can hold exactly the multiples of gcd(a, b) from 0 to a.

**Invariant:** after every move, both amounts are multiples of gcd(a, b).

**Complexity:** O(log(min(a, b))) per question, O(1) space.

**Code skeleton:**

```java title="Water Containers Queries with the gcd"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        for (int tests = read(in); tests > 0; tests--) {
            int a = read(in), b = read(in), x = read(in);
            System.out.println(x <= a && x % gcd(a, b) == 0 ? "YES" : "NO");
        }
    }

    static int gcd(int a, int b) {
        return b == 0 ? a : gcd(b, a % b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- The limit is a, not the larger volume.
- x = a is possible.
- Don't simulate: up to 10^9 rounds.
- Know both directions of the proof.

**What to say in one breath:** "All moves add or subtract a and b, so both amounts stay multiples of the gcd. If I keep pouring B into A and empty A when it's full, A holds t · b mod a, and these values take every multiple of the gcd below a. So the answer is yes exactly if x is at most a and divisible by the gcd."
