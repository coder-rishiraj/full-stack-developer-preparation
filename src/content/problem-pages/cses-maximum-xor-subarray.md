---
problemId: cses-maximum-xor-subarray
title: Maximum Xor Subarray
source: cses
sourceUrl: https://cses.fi/problemset/task/1655
difficulty: medium
patterns: [bit-manipulation, trie, prefix-sums, greedy]
relatedLessons: [a13-xor-tricks, a12-trie, a13-and-or-xor, a2-prefix-suffix, a1-time-complexity]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get an array of n integers. A subarray is a part without gaps: you choose a first and a last position, and everything between them belongs to it. Combine all its numbers with the operation xor. Print the largest result that any subarray can give.

Xor works on the binary digits (bits) of two numbers. A bit of the result is 1 if the two bits are different, and 0 if they are equal. For example, 5 xor 9 is `0101` xor `1001` = `1100`, which is 12.

**Example 1** (the CSES example)

```text
Input            Output
4                13
5 1 5 9
```

The best subarray is 1, 5, 9. First 1 xor 5 = 4, then 4 xor 9 = 13. The whole array gives only 8: a longer subarray can be worse.

**Example 2** (an extra example)

- Input: `3`, then `8 6 14`
- Output: `14`
- Why: the subarray 8, 6 gives 14, and so does the single number 14. All three numbers together give 0, because 14 xor 14 = 0.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. A slow solution takes five minutes. The way from there to a fast one has two separate ideas, and each of them is worth finding alone.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the direct solution. Count its steps for n = 200,000.
3. Express the result of one subarray with two stored numbers.
4. Then the array is gone, and a cleaner question is left. Write that question down in one sentence.
5. Test with a single number, with only zeros, and with 536870912 and 536870911.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A number xor itself is 0. Suppose you know the xor of the first 3 numbers and the xor of the first 7 numbers. What do you get if you combine these two?

> [!HINT] Hint 2: the kind of tool you need
> Now you look for two stored numbers whose xor is as large as possible. In a binary number, one high bit is worth more than all lower bits together. So decide from the highest bit downwards. A tree in which each step down is one bit (a binary trie) lets you ask "is there a number that continues with this bit?" in one step.

> [!HINT] Hint 3: almost the whole plan
> Start with prefix = 0 and store 0 in the trie. For each array number, update the prefix by xor. Walk down the trie from bit 29 to bit 0. At each bit, go to the opposite bit of the prefix if that child exists; the result gets a 1 there. Otherwise go to the other child. Keep the largest result, then store the prefix too.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 13 and Example 2 gives 14
- [ ] A single number 7 gives 7, not 0
- [ ] `536870912 536870911` gives 1073741823
- [ ] I can say how many steps one number costs
- [ ] I can say how much memory my solution needs for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** A subarray is contiguous, and it must contain at least one number?

**Interviewer:** Yes. Does the second part matter?

**Me:** Let me think. An empty subarray would give 0. All numbers are at least 0, so any single number gives at least 0. So the answer would be the same.

**Interviewer:** Good. Can you use the method for the maximum sum of a subarray?

**Me:** That one keeps only the best subarray that ends at each position. It works because a larger sum stays larger when I add the same number to both. With xor that's not true. Let me check with the example.

```text
array   5     1     5     9
bits    0101  0001  0101  1001

subarrays that end at the second number:
  5, 1   ->  0101 ^ 0001 = 0100 = 4     larger
  1      ->                0001 = 1     smaller

now the third number, 5 = 0101:
  5, 1, 5 -> 0100 ^ 0101 = 0001 = 1     smaller
  1, 5    -> 0001 ^ 0101 = 0100 = 4     larger
```

**Me:** The order has turned around. So I can't keep only the best one. A "bad" value now may be the right one for a later number.

**Interviewer:** So what do you have to keep?

**Me:** Information about all starts. I need a structure for that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | There are about 2 · 10^10 subarrays. I can't look at each one. |
| 0 ≤ x_i ≤ 10^9 | 10^9 is below 2^30. So 30 bits are enough, for the numbers and for every xor of them. |
| Time limit 1 s | About 30 steps per number are fine: 6 · 10^6 steps. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A subarray has no gaps | It is given by its two ends. With gaps it would be another problem. |
| Only the value is printed | I don't store positions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer can be larger than every number of the array | Example 1 shows it. The limit is 2^30 − 1 = 1,073,741,823, which fits into `int`. |
| Zeros are allowed | Then the answer can be 0. |

### Edge cases I will keep in mind

- A single number.
- Only zeros.
- Equal numbers, which cancel each other: `6 6 6`.
- The best subarray is the whole array: `3 12 0`.
- Very large numbers: `1000000000 1000000000`.
- An answer above 10^9: `536870912 536870911`.

## 4. Think out loud: from first idea to best solution

> "First I look at every subarray. Then I save the repeated work inside. That's still quadratic. After that I describe a subarray by two prefix values, and the task becomes: find two numbers with the largest xor. That can be decided bit by bit."

### Approach 1: Each subarray from the beginning (too slow)

#### What I say out loud

> "I choose a first and a last position. Then I go over the numbers between them, xor them, and keep the largest result."

#### Intuition

This is the statement turned into three loops. It gives me a program that I can compare all others with.

#### Algorithm

1. For each `first` and each `last` ≥ `first`: compute the xor of all numbers from `first` to `last`.
2. Keep the largest value.

#### Why it is correct

Each subarray has exactly one pair of ends, and the two outer loops go through all pairs. So the maximum is taken over all subarrays and nothing else.

#### Dry run

Example 1. Positions count from 0.

| first | last | xor | best |
|---|---|---|---|
| 0 | 0 | 5 | 5 |
| 0 | 1 | 4 | 5 |
| 0 | 2 | 1 | 5 |
| 0 | 3 | 8 | 8 |
| 1 | 1 | 1 | 8 |
| 1 | 2 | 4 | 8 |
| 1 | 3 | 13 | 13 |
| 2 | 2 | 5 | 13 |
| 2 | 3 | 12 | 13 |
| 3 | 3 | 9 | 13 |

#### Java code

```java title="Approach 1: each subarray from the beginning (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        int best = 0;
        for (int first = 0; first < n; first++) {
            for (int last = first; last < n; last++) {
                best = Math.max(best, xorOf(x, first, last));
            }
        }
        System.out.println(best);
    }

    /** x[first] ^ ... ^ x[last], from the beginning each time. */
    static int xorOf(int[] x, int first, int last) {
        int xor = 0;
        for (int i = first; i <= last; i++) xor ^= x[i];
        return xor;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another. It is much faster than `Scanner` for 200,000 numbers.

#### Time complexity

**O(n³)**, where n is the number of values. There are n(n + 1)/2 subarrays, and one of them has up to n numbers. For n = 200,000 that is about 10^15 steps.

#### Space complexity

**O(1)** besides the array.

#### The bridge to the next approach

> "For the ends 0 and 3, I xor four numbers. Three of them I had already combined for the ends 0 and 2. If I keep the last result, one more number costs one step."

### Approach 2: Extend each start (too slow)

#### What I say out loud

> "I fix the first position and move the last one to the right. The xor grows with it: one operation per step."

#### Intuition

The subarray from `first` to `last` is the subarray from `first` to `last - 1` plus one number. So one running value replaces the inner loop.

#### Algorithm

1. For each `first`, start with `xor = 0`.
2. For `last` from `first` to the end: `xor ^= x[last]`, and keep the largest value.

#### Why it is correct

After the step for `last`, `xor` holds the combination of exactly the numbers `first` to `last`. This is true for the first step, and each step adds the one number that is new. So the same values as in Approach 1 are compared.

#### Dry run

Example 1. The variable `xor` starts again for each `first`.

| first | xor after each step | best after this row |
|---|---|---|
| 0 | 5, 4, 1, 8 | 8 |
| 1 | 1, 4, 13 | 13 |
| 2 | 5, 12 | 13 |
| 3 | 9 | 13 |

#### Java code

```java title="Approach 2: extend each start (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        System.out.println(extendEachStart(x));
    }

    /** For each start, one running xor that grows to the right. */
    static int extendEachStart(int[] x) {
        int best = 0;
        for (int first = 0; first < x.length; first++) {
            int xor = 0;
            for (int last = first; last < x.length; last++) {
                xor ^= x[last];
                best = Math.max(best, xor);
            }
        }
        return best;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n²)**: n(n + 1)/2 steps. For n = 200,000 these are 20,000,100,000. With a rough 10^8 simple steps per second, that's minutes.

#### Space complexity

**O(1)** besides the array.

#### The bridge to the next approach

> "There are 2 · 10^10 subarrays, so I can't touch them one by one. I need a description of a subarray that uses less. For sums I'd take prefix sums. Is there something like this for xor?
>
> Yes: a number xor itself is 0. Let `p[i]` be the xor of the first i numbers. If I combine `p[i]` with `p[j]`, the common beginning appears twice and disappears. What's left is the subarray between them. So now I have n + 1 values, and I look for the pair with the largest xor. For one value, can I find its best partner without trying all?"

### Approach 3: Prefix xors in a binary trie (recommended)

#### What I say out loud

> "Each subarray is the xor of two prefix values. For the current prefix, I want an earlier one that differs from it in the highest possible bits. I store the earlier ones in a tree, one bit per level, highest bit first. On the way down I always take the opposite bit if I can."

#### Intuition

**Step 1: from subarrays to pairs.** Write `^` for xor. For the array 5, 1, 5, 9:

```text
i            0      1      2      3      4
x[i]                5      1      5      9
p[i]         0      5      4      1      8

p[4] ^ p[1] = (5 ^ 1 ^ 5 ^ 9) ^ 5
            = (5 ^ 5) ^ 1 ^ 5 ^ 9  =  1 ^ 5 ^ 9  =  8 ^ 5  =  13
```

The order of the operands doesn't matter for xor, so equal numbers can be moved together, and they give 0. Notice `p[0] = 0`: this is the empty beginning. It is needed for the subarrays that start at the first number. The page [[cses-range-xor-queries|Range Xor Queries]] uses the same trick, and [[a13-xor-tricks|XOR tricks]] explains the rules of xor.

**Step 2: the highest bit decides.** Compare two possible results. If one has a 1 at bit 3 and the other doesn't, and they agree above, then the first is larger, whatever the lower bits are: 8 is more than 4 + 2 + 1 = 7. So it's right to be greedy: get the highest bit first, and never give it up for lower bits.

**Step 3: a tree of bits.** A **trie** is a tree in which values with the same beginning share a path (see [[a12-trie|Tries]] and [[nc-implement-trie|Implement Trie]]). Here the "letters" are the bits 0 and 1. The picture shows the prefixes 0, 5, 4, 1 with four bits.

```mermaid title="The trie with 0, 5, 4, 1 and the walk for the prefix 8 = 1000"
flowchart TD
    R(["root"]) ==>|"0: opposite of 1"| A["0"]
    A -->|0| B["00"]
    A ==>|"1: opposite of 0"| C["01"]
    B -->|0| D["000"]
    C ==>|"0: there is no 1"| E["010"]
    D -->|0| F["0000 = 0"]
    D -->|1| G["0001 = 1"]
    E -->|0| H["0100 = 4"]
    E ==>|"1: opposite of 0"| I["0101 = 5"]
```

The thick arrows are the walk for 8 = `1000`. We wish for `0111`. The first two wishes are fulfilled. At bit 1 no stored value continues with 1, so we must take 0. At bit 0 the wish is fulfilled again. We arrive at 5, and the result has a 1 at each fulfilled wish: `1101` = 13.

Notice that one walk looks at one node per level. It never matters how many values are stored below.

#### Algorithm

1. Create an empty trie and store 0, the empty prefix.
2. For each array number: `prefix ^= number`.
3. **Ask:** start at the root. For the bits 29 down to 0, take the child with the opposite bit of `prefix` if it exists, and set this bit in the result. Otherwise take the other child.
4. Compare the result with `best`.
5. **Store:** walk down along the bits of `prefix` and create missing nodes.

The nodes live in one `int` array. The children of node v are at the places 2v (bit 0) and 2v + 1 (bit 1). A 0 there means "no child". This is safe because node 0 is the root, and the root is nobody's child.

#### Why it is correct

**Every subarray is considered.** The subarray from i + 1 to j has the value `p[j] ^ p[i]` with i < j. When j is processed, all p[i] with i < j are in the trie, including `p[0] = 0`. And every pair (i, j) with i < j is a real subarray.

**The walk finds the best partner.** Invariant: before each bit, the node is the beginning of at least one stored value, and no stored value gives a better beginning of the result. At the next bit there are two cases.

- The opposite child exists. Then a result with a 1 here is possible. It is larger than all results with a 0 here, whatever follows.
- It doesn't exist. Then all values below this node have the same bit as `prefix`, and the result must have a 0 here. The other child exists, because the node lies on the path of a stored value, and all paths have the same length.

After the last bit, the whole result is as large as possible.

**The 30-second version to say to the interviewer:**

> "With prefix xors, a subarray is the xor of two prefixes, since the common part cancels. For each prefix, I look for the earlier one with the largest xor. A high bit is worth more than all lower bits together, so I go from the top and take the opposite bit whenever some earlier prefix has it. In a trie, that's one step per bit. Before a prefix is stored, all earlier ones are in there, so I see every pair once."

#### Dry run

Example 1. The bits 29 to 4 are 0 everywhere: the wish for a 1 fails there, and the walk follows the zeros. The table shows the bits 3 to 0.

| Number | prefix | Wishes for the bits 3, 2, 1, 0 | Best partner | Result | best |
|---|---|---|---|---|---|
| 5 | 5 = `0101` | 1 no, 0 yes, 1 no, 0 yes | 0 = `0000` | 5 = `0101` | 5 |
| 1 | 4 = `0100` | 1 no, 0 yes, 1 no, 1 no | 0 = `0000` | 4 = `0100` | 5 |
| 5 | 1 = `0001` | 1 no, 1 yes, 1 no, 0 yes | 4 = `0100` | 5 = `0101` | 5 |
| 9 | 8 = `1000` | 0 yes, 1 yes, 1 no, 1 yes | 5 = `0101` | 13 = `1101` | 13 |

The number of nodes, with the root: 31 after storing 0, then 34, 35, 36 and 40. Prefix 4 needs only one new node, since it shares all other bits with 5.

#### Java code

```java title="Approach 3: prefix xors in a binary trie (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int BITS = 30;                             // 10^9 < 2^30

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] child = new int[2 * (BITS * (n + 1) + 1)];    // node v: child for bit 0 at 2v, for bit 1 at 2v + 1
        int nodes = insert(child, 1, 0);                    // the empty prefix; node 0 is the root
        int prefix = 0, best = 0;
        for (int i = 0; i < n; i++) {
            prefix ^= read(in);
            best = Math.max(best, bestPartner(child, prefix));
            nodes = insert(child, nodes, prefix);
        }
        System.out.println(best);
    }

    /** Adds the path of value. nodes = number of nodes before, the result = number of nodes after. */
    static int insert(int[] child, int nodes, int value) {
        int node = 0;
        for (int b = BITS - 1; b >= 0; b--) {
            int slot = 2 * node + (value >> b & 1);
            if (child[slot] == 0) child[slot] = nodes++;    // 0 means "no child": the root is nobody's child
            node = child[slot];
        }
        return nodes;
    }

    /** The largest value ^ p over all stored p. */
    static int bestPartner(int[] child, int value) {
        int node = 0, xor = 0;
        for (int b = BITS - 1; b >= 0; b--) {
            int wanted = 1 - (value >> b & 1);              // the opposite bit gives a 1 in the xor
            if (child[2 * node + wanted] != 0) {
                xor |= 1 << b;
                node = child[2 * node + wanted];
            } else {
                node = child[2 * node + 1 - wanted];
            }
        }
        return xor;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B)** with B = 30 bits. For each number, the question takes 30 steps and the storing takes 30 steps. For n = 200,000 that's 12,000,000 steps. On my laptop, the whole program took about 0.1 seconds for random numbers up to 10^9 (four runs, JDK 17, including the start of the JVM).

#### Space complexity

**O(n · B)**. At most 30 new nodes per stored prefix, so at most 30 · 200,001 + 1 = 6,000,031 nodes with two `int` values each: 48 MB. The limit is 512 MB.

The real number of nodes is smaller, because the levels near the root are shared. With n = 200,000 random numbers, I counted 2,700,046 nodes. It can't be more than 2,862,156: level d has at most 2^d nodes and at most 200,001.

#### The bridge to the next approach

> "This is fast enough and I'd hand it in. If somebody dislikes the 48 MB or the node arithmetic, there's a version of the same greedy idea that needs only a hash set."

### Alternative: Guess the answer bit by bit with a set

#### What I say out loud

> "I build the answer from the highest bit. At each bit I ask: is there any pair of prefixes whose xor begins with what I have so far, plus a 1? With a hash set of the beginnings, this is one pass."

#### Intuition

The trie asks for each prefix separately. This version asks for all prefixes at once, one bit after another.

It uses one rule: if a ^ b = w, then a ^ w = b. So for a beginning a and a wanted result w, only one partner is possible, and I can look it up. It is the same trick as in [[nc-two-sum|Two Sum]].

```text
wanted beginning 11 (two bits)      beginnings: 00 01 01 00 10

00 needs 11   not there
01 needs 10   not there yet
10 needs 01   there: 10 ^ 01 = 11, so the answer begins with 11
```

#### Algorithm

1. Compute all prefix xors, with `prefix[0] = 0`.
2. For b from 29 down to 0: let `wanted` be `best` with a 1 appended.
3. Go through the prefixes without their last b bits (`p >> b`). If the partner `(p >> b) ^ wanted` is in the set, `wanted` is possible. Otherwise add `p >> b` to the set.
4. If a pair was found, `best = wanted`. If not, append a 0 instead.

#### Why it is correct

**Invariant:** `best` is the largest beginning that the xor of two prefixes can have. At the start it is empty. The best longer beginning must start with the best shorter one: a pair with the best longer beginning also shows its shorter beginning, and a smaller shorter one can't be made up for by one more bit. So only two candidates are left, with a 1 or with a 0. The set decides which one is possible.

A prefix can't be its own partner: `wanted` ends with 1, so the two beginnings differ.

#### Dry run

Example 1, prefixes 0, 5, 4, 1, 8. For the bits 29 to 4, no pair is found, and `best` stays 0.

| b | Beginnings `p >> b` | wanted | Pair found? | best |
|---|---|---|---|---|
| 3 | 0, 0, 0, 0, 1 | `1` | yes | `1` |
| 2 | 00, 01, 01, 00, 10 | `11` | yes | `11` |
| 1 | 000, 010, 010, 000, 100 | `111` | no | `110` |
| 0 | 0000, 0101, 0100, 0001, 1000 | `1101` | yes | `1101` = 13 |

#### Java code

```java title="Alternative: guess the answer bit by bit with a set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] prefix = new int[n + 1];                      // prefix[0] = 0
        for (int i = 1; i <= n; i++) prefix[i] = prefix[i - 1] ^ read(in);

        int best = 0;                                       // the first bits of the answer
        for (int b = 29; b >= 0; b--) {
            int wanted = 2 * best + 1;                      // try to append a 1
            best = pairExists(prefix, b, wanted) ? wanted : wanted - 1;
        }
        System.out.println(best);
    }

    /** Are there two prefixes whose xor, without its last b bits, is wanted? */
    static boolean pairExists(int[] prefix, int b, int wanted) {
        Set<Integer> beginnings = new HashSet<>();
        for (int p : prefix) {
            if (beginnings.contains((p >> b) ^ wanted)) return true;
            beginnings.add(p >> b);
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B) expected**, assuming that the hash codes spread well: 30 passes over n + 1 prefixes, with two set operations each. In the worst case, many equal bucket positions make single operations slower. For the random input from above it took about 0.08 seconds on my laptop, similar to the trie. One reason is that a pass stops as soon as it finds a pair.

#### Space complexity

**O(n)**: the prefixes and one set at a time. Each set entry is an object, so this is more than 4 bytes per value.

## 5. Comparison table

n = number of values, B = 30 = number of bits.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Each subarray from the beginning | O(n³) | O(n³) | O(1) |
| 2. Extend each start | O(n²) | O(n²) | O(1) |
| 3. Binary trie | O(n · B) | O(n · B) | O(n · B) |
| Alternative: bit by bit with a set | O(n · B), if hash codes spread well | Depends on the hash set; with many collisions more | O(n) |

The array of the first two programs is input and not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Each subarray from the beginning | Direct copy of the statement | About 10^15 steps | To check other programs |
| 2. Extend each start | Short, no extra memory | 2 · 10^10 steps | For n up to about 10,000 |
| 3. Binary trie | Guaranteed 30 steps per question; works while numbers arrive | 48 MB of arrays | The answer in an interview |
| Alternative: bit by bit with a set | Short code, no tree | Needs all prefixes in advance; hashing | If you forget the trie code |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Say the quadratic solution in two sentences. Then write down `p[j] ^ p[i]`, and say the new question: "two numbers with the largest xor".

**Is it optimal?** In the worst case a correct program must read essentially all n numbers, and each has B bits. The trie does about two steps per bit of the input. In this sense there is no room for a real improvement.

**When another one is better in practice:** if memory is tight, the set version needs less for large B. If n is small, Approach 2 has less that can go wrong.

**Where to stop:** after the trie. Mention the set version in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "10^9 is less than 2^30, so I use the bits 29 to 0."

> "I store 0 first. This is the empty prefix, and without it the subarrays from the first position would be missing."

> "The children of node v are at 2v and 2v + 1. 0 means that there's no child, since the root has no parent."

> "The array size is an upper bound: 30 new nodes for each of the n + 1 prefixes, and the root."

> "In the question, I don't need a check for the other child. The trie is never empty, and all paths have the same length. So one of the two exists."

### Testing out loud

**A normal case, Example 1:** the prefixes are 5, 4, 1, 8, and the results are 5, 4, 5, 13. It prints 13. Correct.

**A single number, `7`:** the prefix is 7. The only partner is the stored 0. The bits 2, 1 and 0 are fulfilled wishes, so the result is 7. It prints 7. Correct.

**Only zeros, `0 0 0`:** each prefix is 0, and so is each partner. No wish is fulfilled, and no node is added after the first 31. It prints 0. Correct.

**Equal numbers, `6 6 6`:** the prefixes are 6, 0, 6. The results are 6, 6, 6: for the second prefix 0, the partner is the stored 6. It prints 6. Correct.

**The whole array is best, `3 12 0`:** the prefixes are 3, 15, 15, with the results 3, 15, 15. The partner of 15 is the empty prefix. It prints 15. Correct.

**Large numbers, `1000000000 1000000000`:** the prefixes are 10^9 and 0, and both results are 10^9. It prints 1000000000. Correct.

**An answer above 10^9, `536870912 536870911`:** the first number has only bit 29, the second has all bits below. The second prefix has all 30 bits, and with the empty prefix it gives 1073741823. That's the largest possible answer, and it fits into `int`. Correct.

**Official tests:** the site stores 7 of the CSES tests, with n up to 100. All programs on this page pass them. Approaches 1 and 2 ran with smaller inputs only; the trie and the set version also ran with n = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Contiguous, size of the numbers |
| Quadratic solution | 4 min | Say it, count the steps |
| Prefix idea | 6 min | `p[j] ^ p[i]`, the new question |
| Trie idea | 9 min | High bit first, draw a small trie |
| Code | 10 min | Store, ask, main loop |
| Test | 5 min | Example, single number, large answer |
| Challenges and follow-ups | 6 min | Greedy proof, memory |
| Reserve | 2 min | |

**Where the time should go:** into the reason why the greedy walk is right. The code follows from the picture.

**If you get stuck:**

1. If you try to repair the maximum-sum method, test it on `5 1 5 9`. It fails, and this tells you that all starts must be kept.
2. If you have the pairs but no structure, ask for the highest bit only: "is there a pair that differs at bit 29?" Then ask for the next bit. This leads to the set version, and from there to the trie.
3. If the array version of the trie confuses you, write a class `Node` with two references. It needs more memory, but the logic is the same.

## 9. Interviewer challenges

### About the idea

#### Why is it allowed to be greedy at each bit?

**What they are testing:** whether you can prove a greedy choice.

**How to reason:** compare the best result with a 1 at this bit and the best result with a 0. The bits above are equal.

**What I say:** "Take bit b. A 1 there is worth 2^b. All lower bits together are worth 2^b − 1. So any result with a 1 at bit b beats any result with a 0 there, if the higher bits are equal. That's why I never have to go back and try the other child."

**Nuance:** this is true for the maximum of a xor. For the question "how many pairs have a xor below K", you need both children at some nodes.

#### Why doesn't the maximum-sum method (Kadane) work here?

**What they are testing:** whether you check the conditions of a known method.

**How to reason:** which property of addition does it use? Find a counterexample for xor.

**What I say:** "It relies on this: if a ≥ b, then a + x ≥ b + x. For xor that's false. 4 is more than 1, but 4 ^ 5 = 1 and 1 ^ 5 = 4. If I write `run = max(x, run ^ x)` anyway, Example 1 gives 12 instead of 13."

**Nuance:** I ran this version to be sure: it prints 12. With Example 2 it gives the right 14, so one example is not enough as a test.

### About the implementation

#### How large does the array have to be, and could it be smaller?

**What they are testing:** whether you can bound a data structure before you allocate it.

**How to reason:** count new nodes per stored value. Then look at the levels near the root.

**What I say:** "Each of the n + 1 prefixes adds at most 30 nodes, plus the root. That's 6,000,031 nodes, and 48 MB with two ints each. A sharper bound counts per level: level d has at most 2^d nodes and at most n + 1. The sum over the levels 0 to 30 is 2,862,156, so 23 MB would be enough. I take the simple bound, as the limit is 512 MB."

**Nuance:** a guess such as "4n nodes" fails. With 800,000 nodes, my program stopped with an `ArrayIndexOutOfBoundsException` for 200,000 random numbers.

## 10. Follow-up questions the interviewer might ask

**"Print the subarray too."**
Store the index of the prefix in the last node of its path. When a better result is found at position j with the partner i, the subarray is i + 1 to j. O(n · B) time, one more `int` per node or per leaf.

**"The numbers arrive one after another, and I want the maximum after each one."**
The trie version does that already: `best` is right after each number. The set version doesn't, since it needs all prefixes for each bit. O(B) per number.

**"Only subarrays of length at most L."**
A prefix may be used only while it is recent. Store in each node the latest index that passed through it. A child counts as existing only if its index is at least j − L. O(n · B) time and space.

**"How many subarrays have a xor of exactly K?"**
For each prefix p, count the earlier prefixes equal to p ^ K with a hash map. O(n) expected time, O(n) space. It has the form of [[cses-subarray-sums-ii|Subarray Sums II]].

**"Which values can a subarray have at all?"**
Then every pair counts, and not only the best one. [[cses-all-subarray-xors|All Subarray Xors]] solves this with a transform. O(V log V) time for values below V, plus O(n).

**"What if I may choose any numbers, not only neighbours?"**
Then prefixes don't help. You need a small set of numbers that can build all results: [[cses-maximum-xor-subset|Maximum Xor Subset]]. O(n · B) time and O(B) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the whole array.** More numbers don't mean a larger xor. For Example 1 that gives 8 instead of 13 (verified).
- **Using the maximum-sum method.** It gives 12 for Example 1 (verified).
- **Always wishing for a 1 in the partner.** The wish is the *opposite* bit. With 1 as the fixed wish, Example 1 gives 5 (verified).
- **Greedy from the lowest bit.** The argument needs the highest bit first. A lower bit must never decide before a higher one.

### Implementation mistakes

> [!MISTAKE] Forgetting the empty prefix
> Without `insert(child, 1, 0)`, the array `7` gives 0 instead of 7, and `3 12 0` gives 12 instead of 15 (verified). Example 1 still gives 13, because its best subarray doesn't start at the first number.

- **Too few bits.** With 29 bits, `536870912 536870911` gives 536870911 instead of 1073741823 (verified). Compute the number of bits from the constraint: 2^29 < 10^9 < 2^30.
- **Using node number 0 for a real child.** 0 means "no child". If the counter starts at 0 instead of 1, the array `7` gives 6 (verified), and Example 1 is still right by luck.
- **An array that is too small.** Count 30 nodes per stored prefix, not one.
- **Building nodes as objects without thinking about memory.** Up to 2.8 million objects are possible here. Say this number before you choose that version.

## 12. Pattern recognition

**The pattern:** turn subarrays into pairs of prefix values. Then find the best pair greedily by bits, with a binary trie.

**Signals in the problem statement:**

- "xor" together with "subarray": think of prefix xors.
- "maximum xor": the highest bit decides, so go from the top.
- Values with a fixed number of bits, and n around 10^5.

**Related problems in this list:**

- [[cses-range-xor-queries|Range Xor Queries]]: prefix xors without the search for the best pair.
- [[cses-all-subarray-xors|All Subarray Xors]]: all values that a pair of prefixes can give.
- [[cses-maximum-xor-subset|Maximum Xor Subset]]: any selection of numbers instead of a contiguous part.
- [[nc-implement-trie|Implement Trie]]: the same tree with letters.
- [[nc-maximum-subarray|Maximum Subarray]]: the sum version, where one running value is enough.
- [[nc-subarray-sum-equals-k|Subarray Sum Equals K]]: pairs of prefixes with a hash map.

**Takeaway:** a subarray is a pair of prefixes, and the largest xor of a pair is found from the highest bit downwards.

## 13. 60-second revision card

**Key insight:** `p[j] ^ p[i]` is the xor of the subarray between i and j. A high bit is worth more than all lower bits together.

**Invariant:** before prefix j is asked, the trie contains exactly the prefixes 0 to j − 1. On the walk, no stored value allows a better beginning of the result.

**Complexity:** O(30 · n) time, O(30 · n) space.

**Code skeleton:**

```java title="Maximum Xor Subarray with a binary trie"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[][] child = new int[2][30 * (n + 1) + 1];
        int nodes = 1, prefix = 0, best = 0;
        for (int i = 0; i <= n; i++) {
            if (i > 0) prefix ^= read(in);                  // i = 0: the empty prefix
            int node = 0;
            for (int b = 29; b >= 0; b--) {                 // store the prefix
                int bit = prefix >> b & 1;
                if (child[bit][node] == 0) child[bit][node] = nodes++;
                node = child[bit][node];
            }
            int walk = 0, xor = 0;
            for (int b = 29; b >= 0; b--) {                 // prefer the opposite bit
                int bit = prefix >> b & 1;
                if (child[1 - bit][walk] != 0) {
                    xor |= 1 << b;
                    walk = child[1 - bit][walk];
                } else {
                    walk = child[bit][walk];
                }
            }
            best = Math.max(best, xor);
        }
        System.out.println(best);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton stores each prefix before it asks. That is allowed: the partner "itself" gives 0, and 0 never beats a real answer.

**Main traps:**

- Store the empty prefix 0.
- 30 bits, from 29 down to 0.
- Wish for the opposite bit, not for 1.
- Node 0 is the root, so the first new node has number 1.

**What to say in one breath:** "The xor of a subarray is the xor of two prefixes. I put the earlier prefixes into a binary trie, highest bit first. For each new prefix, I walk down and take the opposite bit whenever it exists, because one high bit beats all lower bits. That's 30 steps per number. I must not forget the empty prefix."
