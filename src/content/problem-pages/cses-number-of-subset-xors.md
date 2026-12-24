---
problemId: cses-number-of-subset-xors
title: Number of Subset Xors
source: cses
sourceUrl: https://cses.fi/problemset/task/3211
difficulty: medium
patterns: [bit-manipulation, linear-basis, counting]
relatedLessons: [a13-xor-tricks, a13-and-or-xor, a13-powers-of-two, a9-subsets, a1-time-complexity]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You get an array of n integers. Every selection of its numbers has a result: the xor of all chosen numbers. Choosing nothing is allowed and gives 0. Print how many *different* results there are.

Xor compares two numbers bit by bit: a result bit is 1 if the two bits are different, and 0 if they are equal.

**Example 1** (the CSES example)

```text
Input            Output
3                4
3 6 5
```

The three numbers have 8 selections, but only four results: 0, 3, 5 and 6. For example, 5 is the number 5 alone, and it is also 3 xor 6.

**Example 2** (an extra example)

- Input: `4`, then `6 3 5 9`
- Output: `8`
- Why: the numbers 6, 3, 5 give 0, 3, 5, 6 as before. The 9 adds four more results: 9, 10, 12 and 15.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ x_i ≤ 10^9.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The program is short. The interesting part is a clean argument for the number that you print.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write down the results for 6, 3, 5, 9, adding one number at a time. Count after each number.
3. Which counts are possible at all? Look for a pattern.
4. What is the largest answer that can occur? Does it fit into an `int`?
5. Test with a single 0, with equal numbers, and with `1 2 4`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose you know all results for the first numbers. Now one more number x arrives. Look at what happens if x is one of the known results, and what happens if it isn't.

> [!HINT] Hint 2: the kind of tool you need
> The count doubles for each number that is not a result of the earlier ones, and otherwise it stays the same. So you need a fast test for "is x a xor of earlier numbers?". Keep at most 30 numbers with different highest bits for this. This is called a linear basis.

> [!HINT] Hint 3: almost the whole plan
> Start with answer = 1 and an empty place for each of the 30 bits. For each number x, go from bit 29 down. If x has a 1 at bit b and place b is taken, replace x by x xor the number stored there. If place b is empty, store x, double the answer and stop. If x becomes 0, nothing changes.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 4 and Example 2 gives 8
- [ ] `0` gives 1, because only the result 0 exists
- [ ] `5 5 5 0` gives 2
- [ ] I can say why the answer is always a power of two
- [ ] I know the largest possible answer

## 3. Interview script: understand the problem (≈3 min)

**Me:** I count results, not selections? With 3, 6, 5 there are 8 selections.

**Interviewer:** Results. The example has 4.

**Me:** And the empty selection counts, so 0 is always among them.

**Interviewer:** Yes.

**Me:** Then the answer is at least 1. Let me list the example, to see which selections fall together.

```text
result 0    { }        and  { 3, 6, 5 }
result 3    { 3 }      and  { 6, 5 }
result 5    { 5 }      and  { 3, 6 }
result 6    { 6 }      and  { 3, 5 }
```

**Me:** Each result appears exactly twice. The partner of a selection is the opposite selection here. The reason is that 3 ^ 6 ^ 5 = 0: all three together change nothing.

**Interviewer:** Is it always the same number of times for each result?

**Me:** It looks like it, but I don't have a proof yet. If it's true, the answer divides 2^n, so it's a power of two.

**Interviewer:** How large can it get?

**Me:** The numbers have 30 bits, so there are at most 2^30 results. That's 1,073,741,824, and it still fits into an `int`. But I can't list that many.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | 2^n selections can't be tried. |
| 0 ≤ x_i ≤ 10^9 | 10^9 < 2^30. Every result has at most 30 bits, so the answer is at most 2^30. |
| Time limit 1 s | A list of 2^30 values is too much. I must count without listing. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Different results are counted | Two selections with the same xor count once. |
| The empty selection counts | The answer starts at 1. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The exact number is printed, no remainder | It fits, and the statement names no modulus. |
| Equal numbers can appear | They must not raise the count. |

### Edge cases I will keep in mind

- A single number `5`, and a single `0`.
- Only zeros.
- Equal numbers and a zero: `5 5 5 0`.
- Numbers without any overlap: `1 2 4`.
- Large numbers that differ by little: `1000000000 999999999 1023`.
- The largest answer: all powers of two from 1 to 2^29.

## 4. Think out loud: from first idea to best solution

> "I start with all selections and a set. Then I build the set number by number and look at its size. It doubles or it stays. So I only need to know how often it doubles, and this question can be answered without the set."

### Approach 1: Try all selections (too slow)

#### What I say out loud

> "I take or skip each number. At the end of each path I put the xor into a hash set. The size of the set is the answer."

#### Intuition

This is the definition as a program. The set removes the repetitions.

#### Algorithm

1. `takeOrSkip(i, xor)`: if all numbers are decided, add `xor` to the set.
2. Otherwise go on with "skip number i" and with "take number i".
3. Print the size of the set.

#### Why it is correct

Each selection belongs to exactly one path of decisions, and its xor is added. The set keeps each value once.

#### Dry run

Example 1:

| 3 | 6 | 5 | Result | In the set? |
|---|---|---|---|---|
| skip | skip | skip | 0 | new |
| skip | skip | take | 5 | new |
| skip | take | skip | 6 | new |
| skip | take | take | 3 | new |
| take | skip | skip | 3 | known |
| take | skip | take | 6 | known |
| take | take | skip | 5 | known |
| take | take | take | 0 | known |

#### Java code

```java title="Approach 1: try all selections (only for small n)"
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
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        Set<Integer> values = new HashSet<>();
        takeOrSkip(x, 0, 0, values);
        System.out.println(values.size());
    }

    /** Collects the xor of every subset; the numbers before i are decided and gave xor. */
    static void takeOrSkip(int[] x, int i, int xor, Set<Integer> values) {
        if (i == x.length) {
            values.add(xor);
            return;
        }
        takeOrSkip(x, i + 1, xor, values);
        takeOrSkip(x, i + 1, xor ^ x[i], values);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(2^n) expected**, assuming that hash codes spread well. At n = 30, there are more than 10^9 selections.

#### Space complexity

**O(n + A)**, where A is the answer: the recursion is n deep, and the set holds A values.

#### The bridge to the next approach

> "In the second half of the table, everything was known. That half begins with 'take 3'. The results 0, 5, 6, 3 were there already, and xor with 3 only changes their order. So I should not repeat whole selections. I keep the set, and let each number work on it once."

### Approach 2: Let the set grow (too slow)

#### What I say out loud

> "I start with the set {0}. If the next number is in the set already, it can't bring anything new, and I skip it. If not, I add `v ^ number` for each value v."

#### Intuition

```mermaid title="The set of results for 6, 3, 5, 9"
flowchart LR
    S0["0"] -->|"6 is new"| S1["0, 6"]
    S1 -->|"3 is new"| S2["0, 3, 5, 6"]
    S2 -->|"5 is known"| S3["0, 3, 5, 6"]
    S3 -->|"9 is new"| S4["0, 3, 5, 6, 9, 10, 12, 15"]
```

Notice the sizes: 1, 2, 4, 4, 8. There are only two kinds of steps, "double" and "nothing". This is the center of the whole problem, so I prove it below.

#### Algorithm

1. Start with the set {0}.
2. For each number: if it is in the set, skip it.
3. Otherwise add `v ^ number` for every v that was in the set before.
4. The answer is the size.

#### Why it is correct

Let S be the set of all results of the earlier numbers. S has a useful property: if a and b are in S, then a ^ b is in S. (Combine the two selections; numbers that are in both cancel.)

- **x is in S.** Then `v ^ x` is in S for each v in S. Nothing is new, and skipping is right.
- **x is not in S.** Then no `v ^ x` is in S. If it were, then `v ^ (v ^ x)` = x would be in S as well. And two different v give two different values. So exactly |S| new values appear, and the size doubles.

#### Dry run

Example 2:

| Number | In the set? | Set after it | Size |
|---|---|---|---|
| 6 | no | 0, 6 | 2 |
| 3 | no | 0, 3, 5, 6 | 4 |
| 5 | yes | 0, 3, 5, 6 | 4 |
| 9 | no | 0, 3, 5, 6, 9, 10, 12, 15 | 8 |

For Example 1, the sizes are 2, 4 and 4: the number 5 is known.

#### Java code

```java title="Approach 2: let the set grow (only for small results)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = read(in);

        System.out.println(doubleTheSet(x).size());
    }

    /** All different subset xors. A number that is already in the set changes nothing. */
    static Set<Integer> doubleTheSet(int[] x) {
        Set<Integer> values = new HashSet<>();
        values.add(0);                                      // the empty subset
        for (int number : x) {
            if (values.contains(number)) continue;
            List<Integer> old = new ArrayList<>(values);
            for (int value : old) values.add(value ^ number);       // all of them are new
        }
        return values;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + A) expected**, where A is the answer: each value is added once, and each number needs one look into the set. That sounds good, but A can be 2^30.

#### Space complexity

**O(A)**. A set with 2^30 entries doesn't fit into 512 MB. For numbers below 2^16 it works well.

#### The bridge to the next approach

> "The program is fast when the answer is small. The set is only used for one question: is x a result of the earlier numbers? The answer itself is 2 to the power of 'how often was the answer no'. So can I answer the question with less than the whole set? The set is described completely by the few numbers that doubled it, at most 30. I need to test x against these few numbers."

### Approach 3: Count the numbers in a linear basis (recommended)

#### What I say out loud

> "I keep the useful numbers in a reduced form, so that each has its own highest bit. A new number is reduced from the top. If something is left, it's a new direction: I store it and double the answer. If it becomes 0, it was a result already."

#### Intuition

I recap the **linear basis** in three sentences; the full story is on [[cses-maximum-xor-subset|Maximum Xor Subset]]. If x is kept, then replacing y by `y ^ x` doesn't change the set of results. With this exchange, I can give all kept numbers different highest bits. To test a new number, I look at its highest 1 bit: only one kept number can remove it.

```text
basis after 6 and 3:     bit 2: 6 = 0110      bit 1: 3 = 0011

test 5 = 0101:   bit 2 is 1, use 6   0101 ^ 0110 = 0011
                 bit 1 is 1, use 3   0011 ^ 0011 = 0000    known

test 9 = 1001:   bit 3 is 1, nobody has it                 new
```

Notice how short the test is. The set of Approach 2 may have a billion entries, and here two steps are enough.

The number of basis numbers is called the **rank** r. The answer is 2^r.

#### Algorithm

1. `answer = 1`, and an empty basis with 30 places.
2. For each number x, go from bit 29 down:
   - a 0 at bit b: go on;
   - a 1, and place b is empty: store x, double the answer, stop;
   - a 1, and place b is taken: `x ^= basis[b]`.
3. If x became 0, the answer doesn't change.

#### Why it is correct

**The test is right.** The basis has the same results as all numbers so far. If x becomes 0, then x is the xor of the basis numbers that were used, so x is a known result. If something is left, x can't be a known result. To see this, call the rest r. Its highest bit b is not the highest bit of any basis number. A xor of some basis numbers has as its highest bit the largest highest bit among them, because this bit appears only once there. So r is not such a xor, and then x isn't one either.

**The count is right.** By the proof in Approach 2, each new number doubles the count, and each known one leaves it. The count starts at 1. So it ends at 2^r.

There's also a direct way to see 2^r: every selection of basis numbers gives a different result. If two different selections gave the same result, the xor of both would be 0. But the numbers in which they differ would combine to 0, and by the argument above their highest bit survives.

**The 30-second version to say to the interviewer:**

> "The set of results is closed under xor. So a new number that is in it changes nothing, and a new number outside it doubles it. The answer is 2 to the number of doublings. To test this without the set, I keep a basis with different highest bits. I reduce the number from the top. If it becomes 0, it was a known result. If a bit is left that nobody owns, I store the rest and double. There are at most 30 basis numbers, so the answer is at most 2^30."

#### Dry run

Example 2:

| Number | Reduction | basis (bits 3, 2, 1, 0) | answer |
|---|---|---|---|
| 6 = `0110` | bit 2 is empty: store 6 | –, 6, –, – | 2 |
| 3 = `0011` | bit 1 is empty: store 3 | –, 6, 3, – | 4 |
| 5 = `0101` | bit 2: 5 ^ 6 = 3; bit 1: 3 ^ 3 = 0 | –, 6, 3, – | 4 |
| 9 = `1001` | bit 3 is empty: store 9 | 9, 6, 3, – | 8 |

Example 1, in the order 3, 6, 5: the answers after each number are 2, 4, 4.

#### Java code

```java title="Approach 3: count the numbers in a linear basis (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        int[] basis = new int[30];                          // basis[b]: a number with highest bit b, or 0
        int answer = 1;                                     // the empty subset gives 0
        for (int i = 0; i < n; i++) {
            if (insert(basis, read(in))) answer *= 2;
        }
        System.out.println(answer);
    }

    /** True if x is not a subset xor of the earlier numbers. Then the basis gets one more number. */
    static boolean insert(int[] basis, int x) {
        for (int b = basis.length - 1; b >= 0; b--) {
            if ((x >> b & 1) == 0) continue;
            if (basis[b] == 0) {
                basis[b] = x;
                return true;
            }
            x ^= basis[b];                                  // bit b becomes 0
        }
        return false;                                       // x became 0
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B)** with B = 30 bits: at most 6,000,000 steps for n = 200,000. On my laptop, the whole program took about 0.08 seconds for random numbers up to 10^9 (three runs, JDK 17, including the start of the JVM).

#### Space complexity

**O(B)**: 30 numbers. The input isn't stored.

#### The bridge to the next approach

> "There's a shorter way to write the same test, without bit positions. It's worth knowing for a contest, but its proof is easier to get wrong."

### Alternative: A list and the minimum trick

#### What I say out loud

> "I keep the reduced numbers in a list, in the order in which they came. For each of them I replace x by the smaller one of x and x ^ y. If something is left, I add it to the list."

#### Intuition

Let h be the highest bit of y. x and x ^ y differ at h and maybe below, but not above. So the smaller one is the one with a 0 at bit h. In words, `min(x, x ^ y)` means: "if x has the highest bit of y, remove it".

```text
x = 0101 = 5,  y = 0110 = 6,  highest bit of y: bit 2

x      = 0101      bit 2 is 1
x ^ y  = 0011      bit 2 is 0      this one is smaller: 3
```

#### Algorithm

1. Start with an empty list.
2. For each number x: for each y in the list, in this order, `x = min(x, x ^ y)`.
3. If x is not 0, append it.
4. The answer is 2 to the size of the list.

#### Why it is correct

The list is not sorted, so one thing needs a proof: can a later step bring back a bit that was removed? Let y be an earlier and z a later number of the list, and let h be the highest bit of y. When z was added, it had been reduced by y, so z has a 0 at bit h. (The same argument, applied to all list numbers between them, shows that this 0 was not destroyed.) So `x ^ z` doesn't change bit h. After all steps, x has a 0 at the highest bit of every list number. If x is not 0, its highest bit is new, and as in Approach 3, x is a new number. If it is 0, x was a known result.

#### Dry run

Example 2:

| Number | Steps with the list | Left | List |
|---|---|---|---|
| 6 | the list is empty | 6 | 6 |
| 3 | with 6: min(3, 5) = 3 | 3 | 6, 3 |
| 5 | with 6: min(5, 3) = 3; with 3: min(3, 0) = 0 | 0 | 6, 3 |
| 9 | with 6: min(9, 15) = 9; with 3: min(9, 10) = 9 | 9 | 6, 3, 9 |

The list has 3 numbers, so the answer is 8. For Example 1, the list becomes 3 and then 5, since 6 is reduced to min(6, 5) = 5. The number 5 becomes 0.

#### Java code

```java title="Alternative: a list and the minimum trick"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in);
        List<Integer> basis = new ArrayList<>();            // in the order of their arrival
        for (int i = 0; i < n; i++) {
            int x = read(in);
            for (int y : basis) x = Math.min(x, x ^ y);     // clears the highest bit of y in x
            if (x != 0) basis.add(x);
        }
        System.out.println(1 << basis.size());
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · B)**: the list never has more than 30 numbers. The time on my laptop was about the same, 0.07 seconds.

#### Space complexity

**O(B)**.

## 5. Comparison table

n = number of values, B = 30 = number of bits, A = 2^r ≤ 2^30 = the answer.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All selections | O(2^n), if hash codes spread well | More with many hash collisions | O(n + A) |
| 2. Growing set | O(n + A), if hash codes spread well | More with many hash collisions | O(A) |
| 3. Linear basis | O(n · B) | O(n · B) | O(B) |
| Alternative: minimum trick | O(n · B) | O(n · B) | O(B) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All selections | The definition as code | Exponential | To check other programs |
| 2. Growing set | Gives the results themselves; shows the doubling | Up to 10^9 values | If the results have at most about 16 bits |
| 3. Linear basis | 30 numbers of memory, easy to argue | Needs the idea of the reduced form | The answer in an interview |
| Alternative: minimum trick | Very short | The proof is less direct | In a contest |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Show the growing set first, since it contains the proof. Then replace the set by the basis.

**Is it optimal?** In the worst case a correct program has to look at essentially every number: the last one could be the one that doubles the count. The work per number is at most 30 steps. That's good enough.

**When another one is better in practice:** if the numbers are small and the results themselves are needed, the growing set gives both.

**Where to stop:** after the basis. The minimum trick is a remark, not an improvement.

## 7. Interview script: code it and test it

### What I say while coding

> "The answer starts at 1, for the empty selection."

> "`insert` returns true if the number was new. That's the only information the count needs."

> "`x ^= basis[b]` clears bit b. Higher bits are already 0, so x gets smaller each time."

> "At most 30 doublings are possible, so the answer is at most 2^30. This fits into an `int`, whose limit is 2^31 − 1."

### Testing out loud

**A normal case, Example 2:** 6 and 3 are new, 5 is reduced to 3 and then to 0, 9 is new. It prints 8. Correct.

**A single number, `5`:** new, so the answer is 2: the results 0 and 5. Correct.

**A single `0`, and `0 0 0`:** no bit is 1, so nothing is stored. It prints 1. Correct.

**Equal numbers and a zero, `5 5 5 0`:** the first 5 is new. The others become 5 ^ 5 = 0, and the 0 has no 1 bit. It prints 2. Correct.

**No overlap, `1 2 4`:** all three are stored at once. It prints 8: all numbers from 0 to 7. Correct.

**Large numbers, `1000000000 999999999 1023`:** 10^9 is stored at bit 29. 999999999 ^ 10^9 = 1023 is stored at bit 9. Then 1023 becomes 0. It prints 4. Correct.

**The largest answer, all powers of two from 1 to 2^29:** each one is new. It prints 1073741824. Correct.

**Official tests:** the site stores 3 of the CSES tests, with n up to 1000. Approaches 2 and 3 and the alternative pass all of them. Approach 1 passes the two small ones; it can't finish the one with n = 1000. Approach 3 and the alternative also ran with n = 200,000 against a reference that computes the rank from the columns.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Results, not selections; the empty one counts |
| All selections, growing set | 7 min | Sizes 1, 2, 4, 4, 8 |
| Proof of the doubling | 6 min | Closed under xor, two cases |
| Basis | 7 min | Test without the set |
| Code | 6 min | Insert with a yes/no result |
| Test | 5 min | Example, zeros, largest answer |
| Challenges and follow-ups | 9 min | How often each result appears |
| Reserve | 2 min | |

**Where the time should go:** into the proof that the count doubles or stays. The code is ten lines.

**If you get stuck:**

1. Write down the sizes of the set for a small example. 1, 2, 4, 4, 8 is hard to overlook.
2. If the test without the set doesn't come to you, look at the highest bit of x. Which earlier number could remove it?
3. If the interviewer doubts the power of two, use the partner argument from the next section.

## 9. Interviewer challenges

### About the idea

#### How many selections give each result?

**What they are testing:** whether you can turn the observation from the example into a proof.

**How to reason:** first count the selections with the result 0. Then connect any other result with them.

**What I say:** "Exactly 2^(n − r), for every result. Take one selection that gives the value v. If I combine it with any selection that gives 0, the result is v again. And if two selections both give v, their combination gives 0. So the selections for v and the selections for 0 match one to one. All 2^r results share the 2^n selections equally."

**Nuance:** in Example 1, n = 3 and r = 2, so each result appears twice. That's what the list showed. This fact is the start of [[cses-k-subset-xors|K Subset Xors]].

#### Could two numbers with the same highest bit both be useful?

**What they are testing:** whether you confuse "highest bits of the input" with "highest bits of the basis".

**How to reason:** take two small numbers with the same highest bit and list the results.

**What I say:** "Yes. 4 and 7 have the same highest bit, and the results are 0, 4, 7 and 3. So the answer is 4. In the basis, 7 becomes 7 ^ 4 = 3 with the highest bit 1. If I counted the different highest bits in the input, I would get 2."

**Nuance:** I ran this wrong version: it prints 2 for `4 7`. For both examples on this page it happens to print the right answer.

### About the implementation

#### What changes if the numbers go up to 10^18?

**What they are testing:** whether you know which parts of the program depend on the limits.

**How to reason:** 10^18 < 2^60. Look at the types, the loop and the answer.

**What I say:** "The numbers and the basis become `long`, with 60 places. The shift must start from a `long`, too. The answer can be 2^60, which still fits into `long`. The time doubles to 60 steps per number."

**Nuance:** for `1 << b` with an `int` 1, Java uses only the lowest five bits of b. So `1 << 40` is 256. For `long`, write `1L << b`.

## 10. Follow-up questions the interviewer might ask

**"Print the largest result."**
Go through the basis from the top, and take a number if the value grows. O(B) after building the basis. See [[cses-maximum-xor-subset|Maximum Xor Subset]].

**"Print the k smallest results."**
With a fully reduced basis, the results can be written down in sorted order. O(n · B + k) time, O(B + k) space. See [[cses-k-subset-xors|K Subset Xors]].

**"Give the answer after each number."**
It's already there: `answer` is right after each insertion. O(B) per number.

**"The empty selection is not allowed."**
Only the result 0 can disappear. It stays if some non-empty selection gives 0, and that's the case exactly if r < n. So the answer is 2^r if r < n, and 2^r − 1 if r = n. Same time.

**"Numbers can also be removed."**
A basis can't undo an insertion easily. If all operations are known in advance, order them by time intervals and use a basis that remembers old states, or keep in each basis place the number that is removed last. The second way costs O(B) per operation and O(q) space to store the operations.

**"How many different results do subarrays have?"**
That's another problem, since only contiguous parts are allowed, and the answer needn't be a power of two. [[cses-all-subarray-xors|All Subarray Xors]] solves it with a transform in O(n + V log V) time, for values below V.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Answering 2^n.** That's the number of selections. Example 1 would give 8 instead of 4 (verified).
- **Removing only equal numbers.** 3, 6, 5 are all different, but 5 brings nothing new. Skipping a number only if it is equal to an earlier one gives 8 for Example 1 (verified).
- **Counting different highest bits of the input.** `4 7` gives 2 instead of 4 (verified).
- **Forgetting the empty selection.** The result 0 always counts. If only non-empty selections go into the set, the array `5` gives 1 instead of 2 (verified). Example 1 doesn't show this mistake, because 3, 6 and 5 together give 0 as well.

### Implementation mistakes

> [!MISTAKE] Not stopping after storing
> Without `return true` after `basis[b] = x`, the next line computes x ^ x = 0, and the method reports "nothing new". The program then prints 1 for every input that I tried, for example for both examples (verified).

- **Always using `x ^ y` instead of the minimum.** In the list version, Example 1 then gives 8 instead of 4 (verified): bits are added that x didn't have.
- **Starting the answer at 0.** Doubling 0 gives 0.
- **A set for the largest inputs.** 2^30 entries don't fit into memory. Compute the largest answer before choosing the data structure.

## 12. Pattern recognition

**The pattern:** the set of all xors is closed, so each number doubles it or changes nothing. Its size is 2 to the size of the basis.

**Signals in the problem statement:**

- "How many different values" for xors of any selection.
- Many numbers with few bits.
- Small examples whose answers are all powers of two.

**Related problems in this list:**

- [[cses-maximum-xor-subset|Maximum Xor Subset]]: teaches the basis, and asks for the largest result.
- [[cses-k-subset-xors|K Subset Xors]]: uses that each result appears equally often.
- [[cses-square-subsets|Square Subsets]]: counts the selections with the result 0, for vectors of prime numbers.
- [[cses-money-sums|Money Sums]]: counts different sums; there, no such structure helps.
- [[nc-sum-of-all-subsets-xor-total|Sum of All Subsets XOR Total]]: adds the results of all selections.

**Takeaway:** don't list the results. Count how many numbers are independent, and take 2 to that power.

## 13. 60-second revision card

**Key insight:** if x is a known result, nothing changes. If not, every old result gives one new one, so the count doubles.

**Invariant:** `answer` = 2^(number of basis numbers) = number of results of all numbers so far.

**Complexity:** O(30 · n) time, O(30) space.

**Code skeleton:**

```java title="Number of Subset Xors with a linear basis"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), rank = 0;
        int[] basis = new int[30];
        while (n-- > 0) {
            int x = read(in);
            for (int b = 29; b >= 0 && x != 0; b--) {
                if ((x >> b & 1) == 0) continue;
                if (basis[b] == 0) {
                    basis[b] = x;
                    rank++;
                    x = 0;                                  // done with this number
                } else {
                    x ^= basis[b];
                }
            }
        }
        System.out.println(1 << rank);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Start with 1: the empty selection gives 0.
- Stop after storing a number.
- Different numbers are not always independent.
- The answer can be 2^30: fine for `int`, too much for a set.

**What to say in one breath:** "The results are closed under xor. A number that is already a result adds nothing. A number that isn't doubles the count. I test this with at most 30 kept numbers that have different highest bits: reduce x from the top, and if a rest is left, store it and double the answer."
