---
problemId: nc-gcd-traversal
title: GCD Traversal
source: neetcode
sourceUrl: https://leetcode.com/problems/greatest-common-divisor-traversal/
difficulty: hard
patterns: [advanced-graphs, union-find, number-theory, bfs]
relatedLessons: [a8-union-find, a8-connected-components, a8-graph-interview-framework, a14-deriving-optimization]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You have an array of positive integers. You stand on one index and want to walk to others. You may step from index i to another index j if the numbers there have a common divisor greater than 1. In other words, their greatest common divisor (gcd) must be greater than 1. Return `true` if you can get from every index to every other index, maybe over several steps. Otherwise return `false`.

**Example 1**

- Input: `nums = [2, 3, 6]`
- Output: `true`
- Why: 2 and 3 have no common divisor except 1. But 6 shares the 2 with one of them and the 3 with the other. So you can walk from 2 over 6 to 3.

**Example 2**

- Input: `nums = [3, 9, 5]`
- Output: `false`
- Why: 5 has no common divisor greater than 1 with 3 or with 9. Nobody can get there.

**Example 3**

- Input: `nums = [4, 3, 12, 8]`
- Output: `true`
- Why: 12 connects the 3 with 4 and 8.

**What the problem statement guarantees**

- 1 ≤ `nums.length` ≤ 10^5.
- 1 ≤ `nums[i]` ≤ 10^5.

The numbers may repeat, and they may be 1.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a hard problem because two topics meet. Each of them alone is not that hard.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw `[10, 21, 9, 14]` with a line between any two numbers that share a divisor. Can you get from everywhere to everywhere? Write the reason next to each line.
3. Say a first solution that is certainly correct. How many pairs are there for 100,000 numbers?
4. Think about the number 1. What can you do from there? Then think about an array with a single 1.
5. Write the code, and test it with `[1, 1]` and `[5, 5]`.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at the reasons on your lines, and not at the lines. Many lines have the same reason. If 50,000 numbers are even, how many lines do you really need to say that they belong together?

> [!HINT] Hint 2: the kind of tool you need
> Two numbers have a common divisor greater than 1 exactly when they share a prime factor. So let each prime be a meeting point for all numbers that it divides. Then you need two things: a quick way to find the prime factors, and a structure that merges groups.

> [!HINT] Hint 3: almost the whole plan
> Return `true` for a single number, and `false` if there is a 1 among several. Compute the smallest prime factor of every number up to the maximum with a sieve. Use union-find with one node per number. Join each number of the array with each of its prime factors. At the end, all numbers of the array must have the same root.

**Check yourself before revealing the walkthrough**

- [ ] `[10, 21, 9, 14]` gives `true`
- [ ] `[1]` gives `true`, and `[1, 1]` gives `false`
- [ ] I can explain why primes are enough, and why I don't need all divisors
- [ ] I know how many different prime factors a number up to 100,000 can have
- [ ] I can say what my solution costs for 100,000 numbers

## 3. Interview script: understand the problem (≈4 min)

**Me:** I walk between indices. A step from i to j is allowed if the gcd of the two numbers is greater than 1. I want to know whether every index can reach every other one. Over several steps?

**Interviewer:** Yes, any number of steps.

**Me:** A step works in both directions, because gcd(a, b) is gcd(b, a). So the indices form an undirected graph, and the question is whether it's connected. What happens with a single number?

**Interviewer:** What do you think?

**Me:** The condition is about all pairs with i < j. With one number there is no pair, so nothing can fail. That's `true`, even for `[1]`. And a 1 in a longer array has gcd 1 with everything, also with another 1. So nobody can leave it, and the answer is `false`.

**Interviewer:** Correct. What about equal numbers?

**Me:** gcd(5, 5) is 5, so two fives are connected. Only for the 1 this fails. Let me draw an example that needs several steps.

```text
      10 ------ 14 ------ 21 ------ 9
     2 · 5     2 · 7     3 · 7     3 · 3

          2         7         3          <- the reason for each step
```

**Me:** 10 and 9 share nothing. But 10 and 14 share the 2, 14 and 21 share the 7, and 21 and 9 share the 3. So the answer is `true`.

**Interviewer:** How large is the graph for the biggest input?

**Me:** 100,000 nodes. If all numbers are even, every pair is connected. That's 5 · 10^9 lines. I can't even store them. But all these lines have the same reason, the 2. I'd like to store the reason once, and not the lines.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `nums.length` ≤ 10^5 | About 5 · 10^9 pairs. Checking all of them is too slow. |
| 1 ≤ `nums[i]` ≤ 10^5 | The values are small. A table with one entry per possible value is cheap: 100,001 numbers. |
| A value can be 1 | It shares no factor with anything. It needs a rule of its own. |
| The array can have length 1 | The answer is `true`, before any other rule. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any number of steps is allowed | The question is about connected groups, and not about direct neighbours. |
| `[1]` is `true` | The check for the length must come before the check for a 1. |
| Two equal numbers greater than 1 are connected | I can treat equal values as one node. Then 100,000 indices are at most 99,999 different nodes. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The array must not be changed | Nothing allows it. I don't need to sort it anyway. |
| Extra memory of the size of the largest value is fine | The values go up to 10^5, so this is about 1.2 MB for three `int` arrays. With values up to 10^9 I would choose another way. |

### Edge cases I will keep in mind

- A single number: `[1]` and `[7]`.
- Only ones: `[1, 1]`.
- A 1 between other numbers: `[2, 1, 4]`.
- Equal primes: `[5, 5]`.
- Different primes: `[2, 3]`.
- Two groups with several numbers: `[4, 9, 8, 27]`.
- Large primes: `[99991, 99991]`.
- One number that holds everything together: `[30030, 13, 11, 7, 5, 3, 2]`.

## 4. Think out loud: from first idea to best solution

> "It's a graph question, but the edges are hidden in the numbers. First I compute edges whenever I need them. That's too many gcds. Then I ask why two numbers are connected, and make the reason a node of its own. After that, only one part is still slow: finding the prime factors. A table solves this."

### Approach 1: Search with a gcd for every pair (too slow)

#### What I say out loud

> "I start at index 0 and do a breadth-first search. For each index that I take from the queue, I compute the gcd with every index that I haven't reached yet. If it's greater than 1, I have reached this index. At the end I check whether all of them were reached. I never store the edges, I compute them."

#### Intuition

A graph in which each step works both ways is **connected** when one search from any node reaches all nodes. If index 0 reaches everybody, then any two indices reach each other over index 0.

The gcd comes from **Euclid's algorithm**: gcd(a, b) = gcd(b, a mod b), until the second number is 0. It needs only few rounds, because the numbers shrink quickly.

#### Algorithm

1. Mark index 0 and put it into the queue.
2. For each index `from` in the queue, go through all indices `to` that are not marked. If `gcd(nums[from], nums[to]) > 1`, mark `to` and put it into the queue.
3. Return whether all n indices were reached.

#### Why it is correct

The search follows exactly the allowed steps. An index is marked only if a step leads to it. And if an index can be reached at all, there is a path to it. Suppose an index of this path was never marked. The first such index has a marked index before it. This one was taken from the queue and compared with all unmarked indices, so the next index would have been marked. This is a contradiction.

#### Dry run

`nums = [10, 21, 9, 14]`

| From | Compared with | gcd | Queue afterwards (indices) |
|---|---|---|---|
| start | | | 0 |
| 0 (10) | 21, 9, 14 | 1, 1, 2 | 0, 3 |
| 3 (14) | 21, 9 | 7, 1 | 0, 3, 1 |
| 1 (21) | 9 | 3 | 0, 3, 1, 2 |
| 2 (9) | nobody left | | 0, 3, 1, 2 |

All four indices are reached: `true`. The number 9 was compared with 10, 14 and 21 before a partner was found.

#### Java code

```java title="Approach 1: search with a gcd for every pair (only for small arrays)"
class Solution {
    public boolean canTraverseAllPairs(int[] nums) {
        int n = nums.length;
        boolean[] seen = new boolean[n];
        int[] queue = new int[n];
        int reached = 0;
        queue[reached++] = 0;                          // start at index 0
        seen[0] = true;
        for (int i = 0; i < reached; i++) {
            int from = queue[i];
            for (int to = 0; to < n; to++) {           // try every index that is still missing
                if (!seen[to] && gcd(nums[from], nums[to]) > 1) {
                    seen[to] = true;
                    queue[reached++] = to;
                }
            }
        }
        return reached == n;
    }

    private static int gcd(int a, int b) {
        while (b != 0) {
            int rest = a % b;
            a = b;
            b = rest;
        }
        return a;
    }
}
```

#### Time complexity

**O(n² · log V)**, where n is the length of the array and V the largest value (at most 10^5). Each index in the queue looks at all n indices. The gcd takes O(log V) rounds.

How many gcds are really computed? If all numbers are equal, only n − 1, since the first index reaches everybody. It is bad when large parts stay unreached. For an array with 2000 twos and 2000 threes, I counted 4,001,999 gcds. That is about n² / 4. For n = 100,000 it would be 2.5 · 10^9 gcds, each with several divisions. With the rough guide of 10^8 simple steps per second, this takes minutes.

#### Space complexity

**O(n)**: the marks and the queue. The edges are not stored.

#### The bridge to the next approach

> "In the example, 9 waited for three comparisons until 21 came. The gcds with 10 and 14 told me nothing. What did I need to know? 9 is made of threes. So I need to find somebody with a 3. And that is all: it doesn't matter who it is, because all multiples of 3 are connected with each other. So the 3 is a meeting point. If each number is connected with its own meeting points, I never have to compare two numbers of the array."

### Approach 2: Primes as meeting points, found by trial division

#### What I say out loud

> "Two numbers have a common divisor greater than 1 exactly when they share a prime factor. So I add a node for each prime, and I connect each number with its prime factors. Two numbers that share a prime are then connected over this node. I find the prime factors by dividing: I try 2, 3, 4 and so on, up to the square root. The groups are kept by union-find."

#### Intuition

**Why primes?** Suppose d > 1 divides both a and b. Then every prime factor p of d divides both, too. The other way round, a common prime is a common divisor greater than 1. So "gcd > 1" and "a common prime factor" say the same.

**Why extra nodes?** Take 50,000 even numbers. Connecting each pair takes more than 10^9 edges. Connecting each number with a node "2" takes 50,000. Everybody reaches everybody in two steps. The same trick is used for the emails in [[nc-accounts-merge|Accounts Merge]]: there, a shared email connects the accounts. Here, a shared prime connects the numbers.

```mermaid title="The array 10, 21, 9, 14 (boxes) and its primes (circles)"
flowchart LR
    P5(("5")) --- N10["10"]
    N10 --- P2(("2"))
    P2 --- N14["14"]
    N14 --- P7(("7"))
    P7 --- N21["21"]
    N21 --- P3(("3"))
    P3 --- N9["9"]
```

Notice that no box is joined directly with another box. Every connection goes over a circle. The 5 hangs at the end and connects nothing, because only 10 is divisible by 5.

**How many edges are there?** Very few. The product of the first six primes is 2 · 3 · 5 · 7 · 11 · 13 = 30,030. With the next prime, 17, it is 510,510, and that is more than 100,000. So a number up to 100,000 has at most **6** different prime factors.

**Which nodes do I use?** I take one node for each number from 0 to the maximum. The node 14 stands for the value 14, and the node 7 stands for the prime 7. If 7 is also a value of the array, it is the same node. That does no harm: the value 7 is connected with the prime 7 anyway. And equal values share one node, which is right, because they are connected. The only exception is the value 1. Two ones would share a node, although no step leads from one to the other. So I handle the 1 before.

The groups are kept by **union-find**: each node points to a parent, and the root represents the group. [[cses-road-construction|Road Construction]] explains it from the start, and the lesson is [[a8-union-find|Union-Find]].

**How does trial division work?** Take 90. The 2 divides it: note the 2, and divide until it doesn't work any more. 45 is left. The 3 divides it: note it, and 5 is left. The next one to try is 4. But 4 · 4 > 5, so I can stop. What is left is greater than 1 and has no divisor up to its square root, so it is a prime: 5.

#### Algorithm

1. If the array has one number, return `true`.
2. If any number is 1, return `false`. Find the maximum.
3. Make a union-find with one node for each number from 0 to the maximum.
4. For each value of the array:
   - set `rest = value`. For d = 2, 3, 4, … while d · d ≤ rest: if d divides `rest`, join `value` with d, and divide `rest` by d as often as possible;
   - if `rest` is still greater than 1, it is a prime: join `value` with it.
5. Return whether all values have the same root.

#### Why it is correct

- **Every d that is joined is a prime.** When d divides `rest`, all smaller factors have been divided out before. If d had a smaller divisor, this one would divide `rest` as well. That is not possible any more.
- **Connected numbers get the same root.** If a step leads from a to b, they share a prime p. Both are joined with the node p. A path of several steps passes this on.
- **No false connection.** Suppose two values have the same root. Then a chain leads from one to the other, and it alternates between values and primes. Two values next to the same prime p are both divisible by p, so a step between them is allowed. So the chain is a real walk over the array.
- **The nodes that are not in the array do no harm.** Numbers that are neither a value nor a prime factor of a value stay alone. The final check doesn't look at them.

#### Dry run

`nums = [10, 21, 9, 14]`

| Value | d tried | Prime factors joined | What is left at the end |
|---|---|---|---|
| 10 | 2 | 2, then the rest 5 | 5, a prime |
| 21 | 2, 3 | 3, then the rest 7 | 7, a prime |
| 9 | 2, 3 | 3 | 1 |
| 14 | 2 | 2, then the rest 7 | 7, a prime |

For 10, the loop stops after d = 2, because the rest is 5 and 3 · 3 > 5. In total, six divisors were tried. The groups develop in the same way as in the dry run of Approach 3, where I show them in full. At the end, all four values have the same root: `true`.

#### Java code

```java title="Approach 2: primes as meeting points, found by trial division"
class Solution {
    public boolean canTraverseAllPairs(int[] nums) {
        if (nums.length == 1) return true;             // there is no pair to connect
        int max = 0;
        for (int value : nums) {
            if (value == 1) return false;              // 1 shares no factor with anything
            max = Math.max(max, value);
        }
        int[] parent = new int[max + 1];               // one node per number; a prime is a node too
        int[] size = new int[max + 1];
        for (int x = 0; x <= max; x++) {
            parent[x] = x;
            size[x] = 1;
        }

        for (int value : nums) {
            int rest = value;
            for (int d = 2; d * d <= rest; d++) {
                if (rest % d != 0) continue;
                union(parent, size, value, d);         // d is prime: smaller factors are gone
                while (rest % d == 0) rest /= d;
            }
            if (rest > 1) union(parent, size, value, rest);        // what is left is prime
        }

        int root = find(parent, nums[0]);
        for (int value : nums) {
            if (find(parent, value) != root) return false;
        }
        return true;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int[] size, int x, int y) {
        int a = find(parent, x), b = find(parent, y);
        if (a == b) return;
        if (size[a] < size[b]) {
            int t = a;
            a = b;
            b = t;
        }
        parent[b] = a;
        size[a] += size[b];
    }
}
```

#### Time complexity

**O(V + n · (√V + log V · α(V)))**, where V is the largest value. The setup costs V steps. For each number, the loop tries at most √V divisors. For V = 100,000 that is 315. Each number has at most 6 different prime factors, in general O(log V), and each one costs one union. α is the inverse Ackermann function, at most 4 in practice.

The slowest numbers are large primes, because nothing makes `rest` smaller. For 100,000 times the value 99,991, I counted 31,500,000 tried divisors, exactly 315 per number. For all numbers from 2 to 100,000, it was 6,747,686. By the rough guide, even the bad case takes less than a second. So this approach passes.

#### Space complexity

**O(V)**: two arrays with V + 1 numbers.

#### The bridge to the next approach

> "For 99,991 I try 315 divisors, and none of them fits. If the number comes again, I do the same work again. And for 99,990 and 99,992 I try the same small divisors once more. This information doesn't depend on the array. So I can prepare it once for all numbers: a table that tells me for each number its smallest prime factor. With it, I never try a divisor that doesn't fit."

### Approach 3: A table of smallest prime factors (recommended)

#### What I say out loud

> "I build a table with a sieve: for each number up to the maximum, its smallest prime factor. Then I can factor a number by reading. For 90 the table says 2. I divide and get 45. The table says 3, and I get 5 after dividing twice. The table says 5, and I'm done. The rest stays the same: each number is joined with its primes, and at the end all must have one root."

#### Intuition

The **sieve of Eratosthenes** finds primes by crossing out multiples. Go through the numbers from 2 upwards. A number that nobody has crossed out is a prime. Then cross out its multiples. I change one thing: instead of only crossing out, I write down **who** did it first. The primes come in increasing order, so the first one to arrive at a number is its smallest prime factor.

```text
number       2  3  4  5  6  7  8  9 10 11 12 13 14 15 16 17 18 19 20 21
smallest     2  3  2  5  2  7  2  3  2 11  2 13  2  3  2 17  2 19  2  3

factor 21:   smallest[21] = 3,   21 / 3 = 7
             smallest[7]  = 7,    7 / 7 = 1,  done       ->  3 and 7

factor 20:   smallest[20] = 2,   20 / 2 / 2 = 5
             smallest[5]  = 5,    5 / 5 = 1,  done       ->  2 and 5
```

Notice the primes in the table. For them, the entry is the number itself.

The crossing out for a prime p may start at p · p. A smaller multiple, such as 3 · 2 or 5 · 3, has a smaller factor than p, so it was crossed out before.

Every division makes the number at least half as large. So a number up to 100,000 takes at most 16 divisions, because 2^17 is larger than 100,000.

#### Algorithm

1. If the array has one number, return `true`. If any number is 1, return `false`. Find the maximum.
2. Build the table `smallest`: for p from 2 to the maximum, if `smallest[p]` is still 0, p is a prime. Set `smallest[p] = p`, and set all entries p · p, p · p + p, … that are still 0 to p.
3. Make a union-find with one node per number.
4. For each value: set `rest = value`. While `rest > 1`, read `prime = smallest[rest]`, join `value` with `prime`, and divide `rest` by `prime` as often as possible.
5. Return whether all values have the same root.

#### Why it is correct

**The table is right.** Let x be a composite number with the smallest prime factor q. Then x = q · r, and all prime factors of r are at least q, so x ≥ q · q. That means the loop for q reaches x. No smaller prime divides x, so nobody wrote into the entry before. And later primes don't overwrite it. For a prime x, no smaller prime divides it, so its entry is 0 when the loop arrives, and it is set to x.

**The groups are right.** This is the argument of Approach 2: a common divisor greater than 1 means a common prime. Each value is joined with exactly its prime factors. So two values have the same root exactly when a walk leads from one to the other.

**Invariant:** after each value, two of the values read so far have the same root exactly when a walk over the values read so far connects them.

**The 30-second version to say to the interviewer:**

> "gcd greater than 1 means a common prime factor. So I don't compare numbers with each other. I give each prime a node and join each number with its at most six primes. Numbers with a common prime meet there. A sieve gives me the smallest prime factor for every value up to 100,000, so I can factor each number with at most 16 divisions. Union-find keeps the groups. The answer is true if all numbers have the same root. The number 1 has no prime, so it's a special case."

#### Dry run

`nums = [10, 21, 9, 14]`. The last column shows all groups with more than one node. A node can be a value, a prime, or both.

| Value | Prime from the table | Rest | Groups afterwards |
|---|---|---|---|
| 10 | 2 | 5 | {2, 10} |
| 10 | 5 | 1 | {2, 5, 10} |
| 21 | 3 | 7 | {2, 5, 10}, {3, 21} |
| 21 | 7 | 1 | {2, 5, 10}, {3, 7, 21} |
| 9 | 3 | 1 | {2, 5, 10}, {3, 7, 9, 21} |
| 14 | 2 | 7 | {2, 5, 10, 14}, {3, 7, 9, 21} |
| 14 | 7 | 1 | {2, 3, 5, 7, 9, 10, 14, 21} |

Before 14, there are two groups. The number 14 joins the first group by its 2. Then its 7 pulls the second group in. For 9, the table gives a 3, and the rest is 1 at once, because 9 is divided by 3 twice. All four values have the same root: `true`.

If the last number were 25 instead of 14, it would be joined only with the 5. Two groups would remain, {2, 5, 10, 25} and {3, 7, 9, 21}, and the answer would be `false`.

#### Java code

```java title="Approach 3: a table of smallest prime factors (recommended)"
class Solution {
    public boolean canTraverseAllPairs(int[] nums) {
        if (nums.length == 1) return true;             // there is no pair to connect
        int max = 0;
        for (int value : nums) {
            if (value == 1) return false;              // 1 shares no factor with anything
            max = Math.max(max, value);
        }
        int[] smallest = smallestPrimeFactors(max);
        int[] parent = new int[max + 1];               // one node per number; a prime is a node too
        int[] size = new int[max + 1];
        for (int x = 0; x <= max; x++) {
            parent[x] = x;
            size[x] = 1;
        }

        for (int value : nums) {
            int rest = value;
            while (rest > 1) {
                int prime = smallest[rest];            // read the next prime factor from the table
                union(parent, size, value, prime);
                while (rest % prime == 0) rest /= prime;
            }
        }

        int root = find(parent, nums[0]);
        for (int value : nums) {
            if (find(parent, value) != root) return false;
        }
        return true;
    }

    /** smallest[x] is the smallest prime that divides x (for x from 2 to max). */
    private static int[] smallestPrimeFactors(int max) {
        int[] smallest = new int[max + 1];
        for (int p = 2; p <= max; p++) {
            if (smallest[p] != 0) continue;            // p has a smaller prime factor
            smallest[p] = p;                           // nobody crossed p out: p is prime
            for (long multiple = (long) p * p; multiple <= max; multiple += p) {
                if (smallest[(int) multiple] == 0) smallest[(int) multiple] = p;
            }
        }
        return smallest;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int[] size, int x, int y) {
        int a = find(parent, x), b = find(parent, y);
        if (a == b) return;
        if (size[a] < size[b]) {
            int t = a;
            a = b;
            b = t;
        }
        parent[b] = a;
        size[a] += size[b];
    }
}
```

#### Time complexity

**O(V log log V + n · log V · α(V))**, where V is the largest value and n the length of the array.

- **The sieve** writes or checks V / p entries for each prime p up to √V. The sum of 1 / p over the primes grows only like log log V. For V = 100,000, I counted 193,078 steps in the inner loop.
- **Factoring** needs at most log₂ V divisions per number. The worst number is 65,536 = 2^16 with 16 divisions. For all numbers from 2 to 100,000 together, I counted 343,614 divisions.
- **Union-find** needs at most 6 unions per number. The bound α is amortised over all calls.

For the largest input that is a few million steps at most. The 31,500,000 tried divisors for the value 99,991 become 100,000 divisions, plus the sieve.

The time is proportional to V, even if the array is short. For `[99991, 99991]`, the sieve does nearly all of the work. This is fine for V = 10^5.

#### Space complexity

**O(V)**: three `int` arrays with V + 1 numbers, for the table, the parents and the sizes. That is about 1.2 MB. The input is not changed.

#### The bridge to the alternative

> "I'm done here. But let me question one thing. I go from each number to its primes. I could also go the other way, from each divisor to its multiples. The sieve does this already. If I do the unions right there, I need no table and no factoring at all."

### Alternative: Join each divisor with its multiples

This is the shortest version. It is useful if you don't want to write a sieve and a factoring loop under time pressure.

#### What I say out loud

> "For each d from 2 to the maximum, I walk over the multiples of d. If a multiple is in the array, I join it with the node d. All these numbers are divisible by d, so they may be connected. I don't even check whether d is a prime. It costs a bit more, but it's still about a million steps."

#### Intuition

A number of the array that is divisible by d is joined with the node d. For a prime d, these are the joins of Approach 3. For a composite d, such as 6, the joins are not needed, because the numbers meet at 2 and at 3 already. But they are not wrong either: two multiples of 6 do have a common divisor.

Is it expensive to walk over all multiples of all numbers? There are V / 2 multiples of 2, V / 3 of 3, V / 4 of 4, and so on. The sum V · (1/2 + 1/3 + … + 1/V) is about V · ln V. It's a **harmonic sum**, and it grows slowly.

#### Algorithm

1. Handle the length 1 and the value 1 as before. Mark which values are present.
2. For d from 2 to the maximum, and for each multiple of d up to the maximum: if the multiple is present, join it with d.
3. Return whether all values have the same root.

#### Why it is correct

If two values share a prime p, both are joined with the node p in the round d = p. So nothing is missed.

For the other direction, look at one join of a value x with a node d. It means that d divides x. The node d may itself be a value of the array. Then d and x have the common divisor d > 1, so the step between them is allowed. If two values are joined with the same node d, they have the common divisor d. So every chain of joins is a real walk.

#### Dry run

`nums = [10, 21, 9, 14]`. Only the rounds in which a multiple is present are shown.

| d | Multiples in the array | Groups of values afterwards |
|---|---|---|
| 2 | 10, 14 | {10, 14}, {21}, {9} |
| 3 | 9, 21 | {10, 14}, {9, 21} |
| 5 | 10 | unchanged |
| 7 | 14, 21 | {10, 14, 9, 21} |
| 9, 10, 14, 21 | the number itself | unchanged |

After d = 7, everything is connected: `true`. The order is different from Approach 3, and the groups at the end are the same.

#### Java code

```java title="Alternative: join each divisor with its multiples"
class Solution {
    public boolean canTraverseAllPairs(int[] nums) {
        if (nums.length == 1) return true;
        int max = 0;
        for (int value : nums) {
            if (value == 1) return false;
            max = Math.max(max, value);
        }
        boolean[] present = new boolean[max + 1];
        for (int value : nums) present[value] = true;
        int[] parent = new int[max + 1];
        int[] size = new int[max + 1];
        for (int x = 0; x <= max; x++) {
            parent[x] = x;
            size[x] = 1;
        }

        for (int d = 2; d <= max; d++) {
            for (int multiple = d; multiple <= max; multiple += d) {
                if (present[multiple]) union(parent, size, d, multiple);           // both are divisible by d
            }
        }

        int root = find(parent, nums[0]);
        for (int value : nums) {
            if (find(parent, value) != root) return false;
        }
        return true;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int[] size, int x, int y) {
        int a = find(parent, x), b = find(parent, y);
        if (a == b) return;
        if (size[a] < size[b]) {
            int t = a;
            a = b;
            b = t;
        }
        parent[b] = a;
        size[a] += size[b];
    }
}
```

#### Time complexity

**O(n + V log V · α(V))** at most. The inner loop visits V/2 + V/3 + … + 1 multiples, about V ln V. For V = 100,000, I counted 1,066,750 visits. Only the present ones cause a union. The length of the array matters only for reading it.

You can skip a d that is not a prime, with a mark as in the sieve. Then it is O(n + V log log V · α(V)).

#### Space complexity

**O(V)**: two `int` arrays and one `boolean` array with V + 1 entries.

## 5. Comparison table

n = length of the array (at most 100,000), V = largest value (at most 100,000). α is the inverse Ackermann function, at most 4 in practice. There is no hashing and no randomness, so both time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search with a gcd for every pair | O(n² · log V) | O(n² · log V), about 2.5 · 10^9 gcds | O(n) |
| 2. Primes, found by trial division | O(V + n · (√V + log V · α(V))) | the same, about 3 · 10^7 divisions | O(V) |
| 3. A table of smallest prime factors | O(V log log V + n · log V · α(V)) | the same | O(V), three arrays |
| Alt. Join each divisor with its multiples | O(n + V log V · α(V)) | the same, about 10^6 visits | O(V) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search with a gcd for every pair | Follows the statement; needs no primes | Compares numbers that have nothing in common | A few thousand numbers; to test the others |
| 2. Primes, found by trial division | No table; easy to explain | Tries many divisors in vain | Few numbers, or values too large for a table |
| 3. A table of smallest prime factors | Factors a number with a few divisions | You have to know the sieve | The answer |
| Alt. Join each divisor with its multiples | Shortest code, no factoring | Always walks over the whole range of values | Dense values, or little time left |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you are not sure about the sieve, give Approach 2. It passes with these constraints. Say that the table is the next step, and why.

**Is it optimal?** It is close to linear in n + V. In the worst case, a correct algorithm must read essentially every number: one number that is changed to 1 turns `true` into `false`. So there is an Ω(n) lower bound. I know no proof that the part with V is needed. With V = 10^5, it doesn't matter.

**When another one is better in practice:** if the values go up to 10^9 and there are only a few hundred numbers, a table is impossible. Then trial division with a hash map from the prime to a node is the way.

**When to stop:** after the table. A linear sieve exists, but the sieve is not the slow part here.

## 7. Interview script: code it and test it

### What I say while coding

> "The first line handles a single number. It must come before the check for 1, because `[1]` is true."

> "Then one pass for the maximum. If I see a 1 on the way, I return false right away."

> "The sieve. The loop variable for the multiples is a `long`, because p · p is too large for an `int` when p is near 100,000. The check `smallest == 0` keeps the first prime that arrived."

> "The union-find has one node per number up to the maximum. So a prime needs no translation: the prime 7 is the node 7."

> "For each value, I read the next prime from the table and join. The inner `while` removes all copies of this prime. Without it the result would be the same, only with repeated unions."

> "At the end I compare the root of each value with the root of the first one. I don't count groups in the whole structure, because numbers that are not in the array are groups of their own."

### Testing out loud

**Normal case:** `[10, 21, 9, 14]`, as in the dry run. The 14 joins both groups. Returns `true`. Correct.

**A single number:** `[1]` and `[7]` return `true` in the first line. Correct.

**Only ones:** `[1, 1]`. The length is 2, and the first value is 1. Returns `false`. Correct.

**A 1 in between:** `[2, 1, 4]`. The loop meets the 1 and returns `false`. Correct, although 2 and 4 are connected.

**Equal primes:** `[5, 5]`. `smallest[5]` is 5. The value 5 is joined with the node 5, which is itself, so nothing happens. Both values have the root 5. Returns `true`. Correct.

**Different primes:** `[2, 3]`. No join has an effect. The roots are 2 and 3. Returns `false`. Correct.

**Two groups:** `[4, 9, 8, 27]`. The groups are {2, 4, 8} and {3, 9, 27}. The root of 9 is not the root of 4. Returns `false`. Correct.

**Large primes:** `[99991, 99991]`. The sieve runs up to 99,991, and nobody crosses it out. Its table entry is the number itself. Returns `true`. Correct, and no overflow, because `multiple` is a `long`.

**One number that holds everything:** `[30030, 13, 11, 7, 5, 3, 2]`. The first number joins the primes 2, 3, 5, 7, 11 and 13 in one group. All others are in there already. Returns `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Several steps, the number 1, a single number, equal numbers |
| First solution | 4 min | A search with gcds; why the number of pairs is the problem |
| Primes as nodes | 7 min | gcd > 1 means a common prime; the drawing with boxes and circles |
| Factoring | 5 min | Trial division, its cost, then the table |
| Code | 12 min | Special cases, sieve, union-find, final check |
| Trace | 4 min | `[10, 21, 9, 14]`, `[1]`, `[1, 1]` |
| Challenges and follow-ups | the rest, about 9 min | Why primes are enough, larger values |

**Where the time should go:** into the step from pairs to primes. As soon as the primes are nodes, everything else is known technique. Write the helpers `find` and `union` without a long discussion.

**If you get stuck:**

1. If you see only the pairs, write the reason on each line of your drawing. The repeated reasons are the nodes that you need.
2. If you forgot the sieve, write trial division. It passes, and you can replace it later without touching the rest.
3. If a test with a 1 fails, check the order of the first two rules.

## 9. Interviewer challenges

### About the model

#### Why is it enough to look at prime factors? What about a common divisor like 6?

**What they are testing:** whether the main step of the solution has a reason.

**How to reason:** ask what a common divisor contains.

**What I say:** "If 6 divides both numbers, then 2 divides both as well. In general, any divisor greater than 1 has a prime factor, and this prime divides everything that the divisor divides. So two numbers with a gcd greater than 1 always meet at a prime. And if they meet at a prime, this prime is a common divisor."

**Nuance:** using all divisors would be correct too, and the alternative does this. It only adds connections that exist already.

#### A prime such as 7 can also be a number of the array. Do you mix up two different things?

**What they are testing:** whether you noticed that one node plays two roles.

**How to reason:** ask who gets connected with the node 7, and whether these connections are allowed for the value 7.

**What I say:** "The node 7 collects all multiples of 7. If the value 7 is in the array, it's a multiple of 7 itself, so it belongs into this group. If it's not in the array, the node is only a meeting point. And my final check looks only at values of the array. So both roles fit together."

**Nuance:** this works because the array contains no 1 at this point. The 1 is the only value for which 'the same node' doesn't mean 'connected'. Without the check, `[1, 1]` returns `true`.

### About the cost

#### Is the sieve worth it? Trial division would pass as well.

**What they are testing:** whether you compare costs with real numbers.

**How to reason:** count both for the worst input, and ask what happens if the limits change.

**What I say:** "The worst case for trial division is 100,000 large primes with 315 tried divisors each, about 3 · 10^7 steps. That passes. The sieve costs about 200,000 steps once, and then each number takes at most 16 divisions. So the table is better by a factor of ten or more for bad inputs. If the array were short, trial division would win, because the sieve always covers the whole range up to the maximum."

**Nuance:** trial division can also try only the primes up to 316. There are 65 of them. That is a good middle way.

#### Why can the sieve start at p · p, and what goes wrong with `int`?

**What they are testing:** care with details that small tests don't show.

**How to reason:** look at a multiple k · p with k < p. Then look at the size of p · p for the largest p.

**What I say:** "A multiple k · p with k smaller than p has a prime factor smaller than p, so its entry was written before. The first new one is p · p. For p = 46,349, the square is larger than the largest `int`. With an `int` variable it becomes negative, the loop condition is true, and I get an `ArrayIndexOutOfBoundsException` with a negative index. I tried it with 99,991 in the array. With `long`, the loop ends at once."

**Nuance:** another way is to stop the outer loop at p · p ≤ max. Then the primes above the square root keep the entry 0, and the factoring has to treat 0 as "it's a prime".

## 10. Follow-up questions the interviewer might ask

**"The values go up to 10^9, and there are at most 1000 numbers."**
A table of this size is not possible. Factor each number by trial division with the primes up to 31,623. There are about 3400 of them, so this is about 3.4 · 10^6 divisions. The large primes that are left don't fit into an array, so use a hash map from each prime to the first index that has it, as in [[nc-accounts-merge|Accounts Merge]]. O(n · √V / log V) expected time, and O(n · log V) space in addition to the primes.

**"How many groups are there, and how large is the largest one?"**
The same structure. Afterwards, count for each root how many indices have it. Now each 1 is a group of its own, with size 1. O(n + V) in addition. Watch out for equal values: count indices, and not nodes.

**"Many queries: can I get from i to j?"**
Build the groups once. Then each query compares two roots, almost O(1) amortised. If i = j, the answer is yes, and if one of two different indices holds a 1, it is no.

**"What is the smallest number of steps from i to j?"**
Union-find can't tell. Use a breadth-first search on the graph with numbers and primes. Going over a prime takes two edges, so the number of steps is half of the distance. Each prime's list is read only once. O(n · log V) after factoring. The lesson [[a8-graph-interview-framework|Graph Interview Framework]] shows the same trick with a hub node.

**"Numbers are added one by one. After each one, tell me whether all are connected."**
Factor the new number with the table and join it with its primes. Count the groups that contain at least one value: a new value adds one, and a merge of two such groups subtracts one. For this, mark at each root whether its group contains a value. O(log V · α(V)) amortised per number.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only neighbours in the array.** For `[2, 3, 6]`, gcd(2, 3) = 1, but the answer is `true`. The path may use any order.
- **Asking for one common divisor of all numbers.** In `[10, 21, 9, 14]`, no prime divides all of them. The groups are connected by chains.
- **Building all edges first.** With 100,000 even numbers, there are about 5 · 10^9 of them.
- **Thinking that equal numbers are always connected.** This is wrong for exactly one value, the 1.
- **Counting the groups of the whole union-find.** Numbers that are not in the array are groups, too. Compare only the roots of the values.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] No rule for the number 1
> Without `if (value == 1) return false;`, `[1, 1]` gives `true`. Both ones are the same node, so they have the same root. But gcd(1, 1) is 1.

> [!MISTAKE] Checking for a 1 before the length
> If the line for a single number is missing, `[1]` gives `false`. There is no pair that could fail, so `true` is right.

> [!MISTAKE] Forgetting the rest in trial division
> After the loop, `rest` can be a large prime. Without the line `if (rest > 1)`, the array `[10, 21, 9, 14]` gives `false`: the 7, which connects 14 and 21, is never found.

- **`int multiple = p * p`.** With 99,991 in the array, this ends with an `ArrayIndexOutOfBoundsException`, since the product overflows.
- **Arrays with `max` places.** The largest value needs its own place, so use `max + 1`.
- **Joining primes that belong together only by their number.** The primes of one value are joined over this value. Joining 2 and 3 for any other reason creates false connections.

## 12. Pattern recognition

**The pattern:** when edges come from a shared property, make the property a node. Then each item needs only a few connections, instead of one to every partner.

**Signals in the problem statement:**

- "Two items are connected if they have something in common."
- So many items that comparing all pairs is impossible.
- The question is only whether everything is connected, and not how.
- Divisors or gcd, together with values that are small enough for a table.

**Related problems in this list:**

- [[nc-accounts-merge|Accounts Merge]]: the shared property is an email.
- [[cses-road-construction|Road Construction]]: union-find with given edges, explained from the start.
- [[nc-number-of-connected-components|Number of Connected Components]]: the plain question about groups.
- [[cses-counting-divisors|Counting Divisors]]: the same table of prime factors, used for another question.
- [[cses-common-divisors|Common Divisors]]: walks over the multiples of each d, as in the alternative.
- [[nc-word-ladder|Word Ladder]]: patterns such as `h*t` are meeting points for words.

**Takeaway:** don't compare items with each other. Connect each item with the reasons it has, and let the items meet there.

## 13. 60-second revision card

**Key insight:** gcd(a, b) > 1 means that a and b share a prime. Give each prime a node and join every number with its primes. There are at most 6 per number.

**Invariant:** after each value, two values have the same root exactly when a walk over the values so far connects them.

**Complexity:** O(V log log V + n · log V · α(V)) time and O(V) space, with V the largest value.

**Code skeleton:** this short version leaves out the union by size, and it lets the sieve start at p itself.

```java title="GCD Traversal: the core"
class Solution {
    private int[] parent;

    public boolean canTraverseAllPairs(int[] nums) {
        if (nums.length == 1) return true;
        int max = 0;
        for (int value : nums) {
            if (value == 1) return false;              // 1 is stuck where it stands
            max = Math.max(max, value);
        }
        int[] smallest = new int[max + 1];             // smallest prime factor of each number
        parent = new int[max + 1];
        for (int p = 2; p <= max; p++) {
            parent[p] = p;
            if (smallest[p] != 0) continue;
            for (int m = p; m <= max; m += p) if (smallest[m] == 0) smallest[m] = p;
        }
        for (int value : nums) {
            for (int rest = value; rest > 1; rest /= smallest[rest]) {
                parent[find(value)] = find(smallest[rest]);        // the prime connects its multiples
            }
        }
        for (int value : nums) if (find(value) != find(nums[0])) return false;
        return true;
    }

    private int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- `[1]` is `true`, but a 1 among several numbers means `false`.
- In the sieve, p · p needs a `long`.
- After trial division, the rest can be a prime.
- Compare the roots of the values only.

**What to say in one breath:** "Two numbers are connected if they share a prime. So primes become nodes, and I join each number with its prime factors in a union-find. A sieve gives the smallest prime factor of every value, so factoring takes at most 16 divisions. All numbers must end up with one root. A single number is always fine, and a 1 among others never is."
