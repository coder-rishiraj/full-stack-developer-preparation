---
problemId: cses-and-subset-count
title: And Subset Count
source: cses
sourceUrl: https://cses.fi/problemset/task/3141
difficulty: hard
patterns: [bit-manipulation, dynamic-programming, sum-over-subsets, counting, inclusion-exclusion]
relatedLessons: [a13-and-or-xor, a13-bitmasking, a11-bitmask-dp, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get an array of n whole numbers. Choose some of its elements, at least one, and combine them with the bitwise AND. The result is a number k. For each k from 0 to n, count the choices that give exactly k. Print these n + 1 counts modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `4`, then `3 1 3 4`
- Output: `7 4 0 3 1`
- Why: three choices give 3: the first 3 alone, the second 3 alone, and both together. One choice gives 4: the 4 alone. No choice gives 2. Four choices give 1: they contain the 1 and any of the two 3s. The other 7 choices contain the 4 and something else, and give 0.

**Example 2** (an extra example)

- Input: `3`, then `3 1 3`
- Output: `0 4 0 3`
- Why: it is the same array without the 4. Now no choice gives 0.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 0 ≤ a_i ≤ n for each element.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is a hard counting problem with a short solution. Expect to spend most of the time on paper.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write down all 15 choices for Example 1 with their results.
3. The result 1 needs that all chosen elements have a 1 at the last position. Is this enough? Which choices fulfil it and still don't give 1?
4. For each k, count the elements that have all ones of k. Compare these numbers with the output.
5. Say a first solution and count its steps for n = 200,000.
6. Write a solution for the full limits, and test it with both examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> "The result is exactly k" is hard to count. "The result has at least all the ones of k" is much easier. Which elements may be chosen for that?

> [!HINT] Hint 2: the kind of tool you need
> If c elements have all the ones of k, then 2^c − 1 choices give a result with at least the ones of k. You need c for every k, and that is a sum over all numbers that contain the ones of k. Such sums can be built one bit position at a time. At the end you must get from "at least" back to "exactly".

> [!HINT] Hint 3: almost the whole plan
> Take an array with one place for each number below the next power of two. Put in how often each value occurs. For each bit position, every number with a 0 there adds the entry of the same number with a 1 there. Replace each entry c by 2^c − 1. Then go through the bit positions again, and now subtract where you added before. The entries 0 to n are the answer. Keep everything modulo 10^9 + 7 and repair negative values.

**Check yourself before revealing the walkthrough**

- [ ] Both examples are right, also the zeros
- [ ] The array `0` gives `1 0`, and the array `1` gives `0 1`
- [ ] `3 3 3` gives `0 0 0 7`
- [ ] All printed numbers are between 0 and 10^9 + 6
- [ ] n = 200,000 finishes within a second

## 3. Interview script: understand the problem (≈5 min)

**Me:** I choose a non-empty subset of the elements, AND them all, and count by result. In the example, 3 is in the array twice. Are the two 3s different elements?

**Interviewer:** What does the example say?

**Me:** The count for 3 is 3. That's the first 3, the second 3, and both. If equal values were the same, it would be 1. So I choose positions of the array, and there are 2^4 − 1 = 15 choices. Indeed, 7 + 4 + 0 + 3 + 1 = 15.

**Interviewer:** A useful check. Go on.

**Me:** Can the result be larger than n? I print only 0 to n.

**Interviewer:** You tell me.

**Me:** AND only removes ones, so the result is never larger than any chosen element. The elements are at most n. So every choice is counted in one of the n + 1 numbers. Now let me look at the binary form of the example.

```text
element   binary     choices with 3a, 1, 3b, 4           result
  3a       011       3a  |  3b  |  3a 3b                 011 = 3
  1        001       1   |  1 3a  |  1 3b  |  1 3a 3b    001 = 1
  3b       011       4                                   100 = 4
  4        100       4 with any of the other 7 choices   000 = 0
```

**Me:** For the result to have a 1 at the last position, all chosen elements must have it. That's true for 3a, 1 and 3b. These make 7 choices, but only 4 of them give exactly 1. The other three give 3, which has an additional 1.

**Interviewer:** So what is the difficulty?

**Me:** "At least these ones" depends only on which elements I may use. "Exactly these ones" also needs that every other position is lost somewhere. The second one is the hard part.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are 2^n − 1 choices, so I can't list them. |
| 0 ≤ a_i ≤ n | All values are below 2^18 = 262,144. An array over all values is small. |
| Print modulo 10^9 + 7 | I reduce after each step. A subtraction can become negative. |
| Time limit 1 s | Some millions of steps are fine. n² = 4 · 10^10 is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal values at different positions are different elements | c elements have 2^c − 1 non-empty choices, equal or not. |
| The empty choice is not counted | I subtract 1 from each power of two. |
| All results are at most n | The n + 1 numbers together are 2^n − 1. That is a good test. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The n + 1 numbers are printed on one line, with spaces | The example shows it like this. |
| The value 0 can be in the array | The constraint allows it. A choice with a 0 always gives 0. |

### Edge cases I will keep in mind

- One element: `0` and `1`.
- Equal elements where n is all ones in binary: `3 3 3`.
- n is a power of two and occurs as a value: `4 4 4 4`. The array needs a place for 4.
- Some values k that can't be reached: `2 2`.
- Counts above the modulus, where a subtraction becomes negative: 30 elements, one 0 and 29 times the 30.
- The largest input: n = 200,000.

## 4. Think out loud: from first idea to best solution

> "I can build every subset, which is exponential. Then I notice that only the AND so far matters, and there are at most 2^18 different ones. That gives a table, but it's updated for each element, and that's still too slow. So I change the question. I count 'at least k' and subtract what is too large. Doing that for each k on its own takes 3^18 steps. In the end I see that both the counting and the subtracting can be done one bit position at a time."

In this page, a **mask** is a number that is read as a set of bit positions. A mask m **contains** k if m has a 1 wherever k has one. In code: `(m & k) == k`. For one position with the value `bit` = 1, 2, 4, 8, …, the expression `(m & bit) == 0` says "m has a 0 there", and `m | bit` is m with a 1 there. The lesson [[a13-bitmasking|Bitmasking]] has more on these expressions.

### Approach 1: Build every subset (too slow)

#### What I say out loud

> "For each element I decide: leave it out or take it. I carry the AND of the taken elements with me. At the end I add 1 to the count of this AND. I need a start value for 'nothing taken yet', and −1 is perfect: it has all 32 bits set, so −1 & a is a."

#### Intuition

The decisions form a tree. This is the complete tree for the array `1 2`. "none" stands for the start value −1.

```mermaid title="All calls for the array 1 2"
flowchart TD
    A["i = 0, none"] -->|leave 1| B["i = 1, none"]
    A -->|take 1| C["i = 1, AND 1"]
    B -->|leave 2| D["empty: not counted"]
    B -->|take 2| E["AND 2"]
    C -->|leave 2| F["AND 1"]
    C -->|take 2| G["AND 0"]
```

Notice that each of the four boxes at the bottom is one subset. The AND can only lose ones on the way down. The output for this array is `1 1 1`.

#### Algorithm

1. `choose(i, and)`: if all elements are decided, add 1 to `answer[and]`, unless nothing was taken.
2. Otherwise call `choose` for i + 1 twice: with the same AND, and with `and & a[i]`.
3. Start with `choose(0, -1)`, and print `answer`.

#### Why it is correct

Each subset belongs to exactly one sequence of decisions, so it is counted once. The elements are not negative, so the AND of at least one element is never −1. The start value can't be confused with a real result.

#### Dry run

Example 2, `3 1 3`. The rows are the ends of the tree, in the order in which the program reaches them.

| 3a | 1 | 3b | AND | `answer[0..3]` after |
|---|---|---|---|---|
| leave | leave | leave | none | 0 0 0 0 |
| leave | leave | take | 3 | 0 0 0 1 |
| leave | take | leave | 1 | 0 1 0 1 |
| leave | take | take | 1 | 0 2 0 1 |
| take | leave | leave | 3 | 0 2 0 2 |
| take | leave | take | 3 | 0 2 0 3 |
| take | take | leave | 1 | 0 3 0 3 |
| take | take | take | 1 | 0 4 0 3 |

There are 15 calls. It prints `0 4 0 3`.

#### Java code

```java title="Approach 1: build every subset (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;
    static final int NOTHING = -1;                          // all 32 bits are 1: no element chosen yet

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] a = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            a[i] = (int) in.nval;
        }
        int[] answer = new int[n + 1];
        choose(0, NOTHING, a, answer);
        StringBuilder out = new StringBuilder();
        for (int k = 0; k <= n; k++) out.append(answer[k]).append(' ');
        System.out.println(out.toString().trim());
    }

    /** Decides for a[i] and all elements after it; "and" is the AND of the elements chosen so far. */
    static void choose(int i, int and, int[] a, int[] answer) {
        if (i == a.length) {
            if (and != NOTHING) answer[and] = (answer[and] + 1) % MOD;
            return;
        }
        choose(i + 1, and, a, answer);                      // leave a[i] out
        choose(i + 1, and & a[i], a, answer);               // take a[i]
    }
}
```

#### Time complexity

**O(2^n).** The tree has 2^(n+1) − 1 calls: 31 for n = 4, and 2,097,151 for n = 20. For n = 40 it would be 2 · 10^12 calls, which is about six hours at a rough 10^8 steps per second.

#### Space complexity

**O(n)** for the open calls, which are n + 1 deep, and for the answers.

#### The bridge to the next approach

> "Two different choices from the first elements can have the same AND. After that, they behave the same: every later element changes both in the same way. So I don't need the subsets, only how many of them have each AND. And there are at most 2^18 different values."

### Approach 2: Count the subsets by their AND, element by element (too slow)

#### What I say out loud

> "`ways[v]` is the number of non-empty subsets of the elements so far whose AND is v. When a new element e comes, each old subset stays as it is, and each old subset can also take e, which moves it to v & e. And e alone is a new subset."

#### Intuition

This is **dynamic programming** over the elements, with the current AND as the state. The page [[cses-dice-combinations|Dice Combinations]] introduces such tables from the beginning. Here is the last step of Example 1, when the element 4 = 100 comes.

```text
v                 000   001   010   011   100
ways before        0     4     0     3     0

without the 4      0     4     0     3     0
with the 4        +7                             001 & 100 = 000: 4
                                                 011 & 100 = 000: 3
the 4 alone                              +1

ways after         7     4     0     3     1
```

Notice that all old subsets land at 000, because no old AND has a 1 at position 2.

#### Algorithm

1. `size` is the smallest power of two above n. Make `ways` with `size` zeros.
2. For each element e: copy `ways` to `after`. For each v add `ways[v]` to `after[v & e]`. Add 1 to `after[e]`. Then `after` becomes `ways`.
3. Print `ways[0]` to `ways[n]`.

#### Why it is correct

**Invariant:** after some elements, `ways[v]` is the number of non-empty subsets of these elements with the AND v, modulo 10^9 + 7.

With a new element e, there are three kinds of subsets: those without e, those with e and at least one older element, and e alone. The three kinds don't overlap and cover everything. For the second kind, the AND is the old AND combined with e.

#### Dry run

Example 1, `3 1 3 4`. n = 4, so `size` = 8. The entries 5, 6 and 7 stay 0.

| Element | `ways[0..4]` after | What happened |
|---|---|---|
| start | 0 0 0 0 0 | |
| 3 | 0 0 0 1 0 | 3 alone |
| 1 | 0 2 0 1 0 | 3 & 1 = 1, and 1 alone |
| 3 | 0 4 0 3 0 | the two subsets with AND 1 stay at 1 with the new 3; 3 & 3 = 3; 3 alone |
| 4 | 7 4 0 3 1 | all 7 old subsets go to 0; 4 alone |

It prints `7 4 0 3 1`.

#### Java code

```java title="Approach 2: count the subsets by their AND, element by element (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int size = 1;
        while (size <= n) size *= 2;                        // every AND is below this power of two
        int[] ways = new int[size];                         // ways[v] = subsets so far whose AND is v
        for (int i = 0; i < n; i++) {
            in.nextToken();
            ways = withOneMore(ways, (int) in.nval);
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k <= n; k++) out.append(ways[k]).append(' ');
        System.out.println(out.toString().trim());
    }

    static int[] withOneMore(int[] ways, int element) {
        int[] after = ways.clone();                         // subsets without the new element
        for (int v = 0; v < ways.length; v++) {             // subsets with it: their AND shrinks
            after[v & element] = (after[v & element] + ways[v]) % MOD;
        }
        after[element] = (after[element] + 1) % MOD;        // the new element alone
        return after;
    }
}
```

#### Time complexity

**O(n · S)**, where S is the array size, the smallest power of two above n. Since S ≤ 2n, this is O(n²). For n = 200,000 it is 200,000 · 262,144 = 52,428,800,000 steps, which is almost nine minutes at a rough 10^8 steps per second.

#### Space complexity

**O(S)** for `ways` and its copy. For the largest input each has 262,144 `int` values, about 1 MB.

#### The bridge to the next approach

> "The work is done again for each element, although I need the table only at the end. Can I count the subsets for one k directly? From my list by hand: for 'at least the ones of k', I may use exactly the elements that contain k. If there are c of them, every non-empty choice works, that's 2^c − 1. No table is needed. What's too much in this number are the subsets whose AND has more ones than k. And those are the answers for larger numbers. So I go from large k to small k and subtract."

### Approach 3: Count "at least k", then subtract the larger ones (slow)

#### What I say out loud

> "For each k, from the largest to 0: I walk through all masks that contain k. I add up how many elements they stand for, that's c. In the same walk, I add up the finished answers of the masks that are larger than k. Then exact[k] is 2^c − 1 minus this sum."

#### Intuition

For k = 1 = 001 in Example 1:

```text
masks that contain 001:    001    011    101    111
elements there:             1      2      0      0       c = 3
subsets of these 3 elements:                             2^3 - 1 = 7

their ANDs all contain 001. How many are at each mask?
                            ?      3      0      0
exact[1] = 7 - 3 - 0 - 0 = 4
```

Notice that the unknown is the only one in its row. All masks that contain 001 and are not 001 itself are larger numbers, so their answers are ready.

To list all masks that contain k, take the positions where k has a 0, and go through all subsets of these positions. The loop `extra = (extra - 1) & free` does that in falling order. It is explained with a picture on the page [[cses-sos-bit-problem|SOS Bit Problem]], in Approach 2.

#### Algorithm

1. `size` is the smallest power of two above n. `count[v]` says how often v occurs.
2. Prepare `power[c]` = 2^c modulo 10^9 + 7 for c from 0 to n.
3. For k from `size` − 1 down to 0: walk through all masks that contain k. Let `around` be the sum of their counts, and `larger` the sum of their `exact` values, without k itself.
4. `exact[k]` = `power[around]` − 1 − `larger`, modulo 10^9 + 7.
5. Print `exact[0]` to `exact[n]`.

#### Why it is correct

- **At least k:** the AND of a subset contains k exactly if every chosen element contains k. So these subsets are the non-empty subsets of the `around` elements.
- **Exactly k:** each of these subsets has one AND, and it is a mask that contains k. Taking away all subsets with another mask leaves those with k.
- **The order:** a mask that contains k and is not k has additional ones, so it is a larger number. Its `exact` value is ready.

#### Dry run

Example 1, `3 1 3 4`. The masks 7, 6 and 5 have no elements around them, so their answer is 0.

| k | Larger masks that contain k | `around` | 2^c − 1 | `larger` | `exact[k]` |
|---|---|---|---|---|---|
| 4 = 100 | 7, 6, 5 | 1 | 1 | 0 | 1 |
| 3 = 011 | 7 | 2 | 3 | 0 | 3 |
| 2 = 010 | 7, 6, 3 | 2 | 3 | 3 | 0 |
| 1 = 001 | 7, 5, 3 | 3 | 7 | 3 | 4 |
| 0 = 000 | 7, 6, 5, 4, 3, 2, 1 | 4 | 15 | 1 + 3 + 0 + 4 = 8 | 7 |

Look at k = 2. Both 3s contain 2, so there are three subsets with "at least 2". But all of them give 3. It prints `7 4 0 3 1`.

#### Java code

```java title="Approach 3: count at least k, then subtract the larger ones (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int size = 1;
        while (size <= n) size *= 2;
        int[] count = new int[size];                        // count[v] = how often v is in the array
        for (int i = 0; i < n; i++) {
            in.nextToken();
            count[(int) in.nval]++;
        }
        int[] power = new int[n + 1];                       // power[c] = 2^c
        power[0] = 1;
        for (int c = 1; c <= n; c++) power[c] = power[c - 1] * 2 % MOD; // below 2^31

        int[] exact = new int[size];                        // exact[k] = subsets whose AND is k
        for (int k = size - 1; k >= 0; k--) exact[k] = subtractLarger(k, count, exact, power);

        StringBuilder out = new StringBuilder();
        for (int k = 0; k <= n; k++) out.append(exact[k]).append(' ');
        System.out.println(out.toString().trim());
    }

    /** All subsets of the elements around k, minus those whose AND has more 1-bits than k. */
    static int subtractLarger(int k, int[] count, int[] exact, int[] power) {
        int free = (count.length - 1) ^ k;                  // the bits that k does not have
        int around = count[k];                              // elements that have all 1-bits of k
        long larger = 0;                                    // subsets whose AND is k plus extra bits
        for (int extra = free; extra > 0; extra = (extra - 1) & free) {
            around += count[k | extra];
            larger += exact[k | extra];
        }
        long result = (power[around] - 1 - larger) % MOD;
        return (int) (result < 0 ? result + MOD : result);
    }
}
```

#### Time complexity

**O(n + 3^B)**, where B is the number of bits, so S = 2^B. For each position, a pair (k, mask that contains k) has three possibilities: 0 and 0, 0 and 1, or 1 and 1. So there are 3^B pairs.

For n = 200,000, B is 18, and 3^18 = 387,420,489. At a rough 10^8 simple steps per second that is about four seconds. These steps are very small, so the real time is better: on my laptop with JDK 17, three runs of the complete program with n = 200,000 took about 0.53 seconds each. That may pass within one second, or not, on another machine. I would not rely on it. With each further bit the time is three times as long.

#### Space complexity

**O(S)** for `count` and `exact`, and O(n) for `power`. Together about 3 MB for the largest input.

#### The bridge to the next approach

> "I have two sums over all masks that contain k. The first one, the number of elements around k, is a well-known sum, and I can build it one bit position at a time in B · 2^B steps. The second one is harder, because it uses answers that I'm still working out. But look at what it says: the 'at least' numbers are the sums of the 'exactly' numbers over all masks that contain k. It's the same kind of sum! I know the sums and want the parts. So I run the bit-by-bit method backwards."

### Approach 4: Add bit by bit, then undo it bit by bit (recommended)

#### What I say out loud

> "Four steps on one array f. First, f is the number of elements with each value. Second, for each bit position, masks with a 0 there add the entry with a 1 there. Now f[m] is the number of elements that contain m. Third, f[m] becomes 2^f[m] − 1, the number of subsets whose AND contains m. Fourth, I go through the positions again, and masks with a 0 subtract the entry with a 1. That leaves the subsets whose AND is exactly m."

#### Intuition

**Step 2 in short.** The method is called sum over subsets, here in the direction of the larger masks. It is derived in detail in [[cses-sos-bit-problem|SOS Bit Problem]]. The idea: at first, `f[m]` counts only elements equal to m. Then I free one position after the other. When position i becomes free, a mask with a 0 there may also count the elements that have a 1 there, and these are stored at `m | bit`. The masks that are read have a 1 at this position and don't change in this round. So one array is enough.

**Step 4 is the same way back.** In one round, the masks form pairs: a with a 0 at the position, b with a 1. Going forward, the pair (a, b) became (a + b, b). Going back, (a + b, b) becomes (a, b) by one subtraction. The value b is still there, unchanged, so nothing was lost.

This way back has a name: the **Möbius transform** over subsets, or inverse sum over subsets.

```mermaid title="The four steps, with the entries for 000 and 001 in Example 1"
flowchart TD
    A["value counts<br/>f[000] = 0, f[001] = 1"] -->|"step 2: add, one bit at a time"| B["elements that contain m<br/>f[000] = 4, f[001] = 3"]
    B -->|"step 3: 2^c - 1"| C["subsets with AND at least m<br/>f[000] = 15, f[001] = 7"]
    C -->|"step 4: subtract, one bit at a time"| D["subsets with AND exactly m<br/>f[000] = 7, f[001] = 4"]
```

Notice that step 3 looks at each entry alone, while steps 2 and 4 mix entries. The hard question is easy in the middle: "at least m" has a formula, "exactly m" has none.

Now the way back in detail. In each round, the second entry of a pair is taken off the first one.

```text
mask                 000  001  010  011  100  101  110  111
at least m            15    7    3    3    1    0    0    0

position 0        000 - 001    010 - 011    100 - 101    110 - 111
gives                  8    7    0    3    1    0    0    0

position 1        000 - 010    001 - 011    100 - 110    101 - 111
gives                  8    4    0    3    1    0    0    0

position 2        000 - 100    001 - 101    010 - 110    011 - 111
gives                  7    4    0    3    1    0    0    0
```

Look at the entry for 000. After position 0 it is 15 − 7 = 8. These are the subsets whose AND has a 0 at position 0, and anything elsewhere. After position 1 it is still 8: none of these eight has a 1 at position 1. After position 2 it is 7: the subset with the 4 alone is gone.

#### Algorithm

1. `size` is the smallest power of two above n. Count the values in `f`.
2. For each `bit` = 1, 2, 4, … below `size`, and each m without this bit: `f[m] += f[m | bit]`.
3. For each m: replace the count c = `f[m]` by 2^c − 1, modulo 10^9 + 7, with prepared powers.
4. For each `bit` again, and each m without it: `f[m] -= f[m | bit]`, and add 10^9 + 7 if the result is negative.
5. Print `f[0]` to `f[n]`.

#### Why it is correct

**After step 2,** `f[m]` is the number of elements that contain m, as shown above.

**After step 3,** `f[m]` is the number of non-empty subsets whose AND contains m. The AND contains m exactly if all chosen elements contain m.

**Invariant of step 4:** after the rounds for some positions, `f[m]` is the number of subsets whose AND contains m and which, at the finished positions, is **equal** to m.

- Before the first round, no position is finished, so this is the result of step 3.
- Take the round for one position and a mask m with a 0 there. `f[m]` counts ANDs with 0 or 1 at this position. I want only those with 0. The ones with a 1 there contain `m | bit`, and at the finished positions they are equal to m, which is the same as equal to `m | bit`. So their number is `f[m | bit]`. This entry has a 1 at the position and doesn't change in this round. Subtracting it leaves what I want.
- For a mask with a 1 at the position, every AND that contains m has a 1 there too. Nothing has to change.
- After the last round, the AND is equal to m at every position.

**The modulus:** adding, subtracting and doubling are allowed with remainders. The counts in step 2 are not reduced. They are at most n, and they are used as an exponent, so they must stay exact.

**The 30-second version to say to the interviewer:**

> "The AND of a subset contains all ones of k exactly if each element does. So with c elements around k, there are 2^c − 1 subsets with an AND of at least k. I get all these c by a superset sum, one bit at a time. Then the 'at least' numbers are the superset sums of the numbers I want. So I undo the sum: for each bit, a mask without the bit loses the subsets whose AND has that bit, and that's exactly the entry with the bit set. Twice 18 rounds over 262,144 masks."

#### Dry run

Example 1, `3 1 3 4`, `size` = 8.

| Step | `f[0..7]` | What happened |
|---|---|---|
| 1. count | 0 1 0 2 1 0 0 0 | one 1, two 3s, one 4 |
| 2. add, bit 1 | 1 1 2 2 1 0 0 0 | 000 gets 1 from 001, 010 gets 2 from 011 |
| 2. add, bit 2 | 3 3 2 2 1 0 0 0 | 000 gets 2 from 010, 001 gets 2 from 011 |
| 2. add, bit 4 | 4 3 2 2 1 0 0 0 | 000 gets 1 from 100: all 4 elements contain 0 |
| 3. 2^c − 1 | 15 7 3 3 1 0 0 0 | each entry alone |
| 4. subtract, bit 1 | 8 7 0 3 1 0 0 0 | 15 − 7, 3 − 3, 1 − 0 |
| 4. subtract, bit 2 | 8 4 0 3 1 0 0 0 | 8 − 0, 7 − 3, 1 − 0 |
| 4. subtract, bit 4 | 7 4 0 3 1 0 0 0 | 8 − 1; the others lose 0 |

It prints the first five entries: `7 4 0 3 1`.

#### Java code

```java title="Approach 4: add bit by bit, then undo it bit by bit (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int size = 1;
        while (size <= n) size *= 2;                        // every value is below this power of two
        int[] f = new int[size];                            // step 1: f[v] = how often v is in the array
        for (int i = 0; i < n; i++) {
            in.nextToken();
            f[(int) in.nval]++;
        }

        for (int bit = 1; bit < size; bit *= 2) {           // step 2: f[m] = elements with all 1-bits of m
            for (int m = 0; m < size; m++) {
                if ((m & bit) == 0) f[m] += f[m | bit];
            }
        }

        int[] power = new int[n + 1];                       // power[c] = 2^c
        power[0] = 1;
        for (int c = 1; c <= n; c++) power[c] = power[c - 1] * 2 % MOD; // below 2^31
        for (int m = 0; m < size; m++) {                    // step 3: f[m] = subsets whose AND has
            f[m] = power[f[m]] - 1;                         //         at least the 1-bits of m
        }

        for (int bit = 1; bit < size; bit *= 2) {           // step 4: undo step 2, bit by bit
            for (int m = 0; m < size; m++) {                //         f[m] = subsets whose AND is m
                if ((m & bit) == 0) {
                    f[m] -= f[m | bit];
                    if (f[m] < 0) f[m] += MOD;
                }
            }
        }

        StringBuilder out = new StringBuilder();
        for (int k = 0; k <= n; k++) out.append(f[k]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

About the input: `StreamTokenizer` reads the numbers without making a `String` for each one. The output is one line, collected in a `StringBuilder` and printed once.

#### Time complexity

**O(n + S · log S)**, which is O(n log n), because S ≤ 2n. The steps 2 and 4 have B = log₂ S rounds over S masks each. For n = 200,000 that is 2 · 18 · 262,144 = 9,437,184 rounds of the inner loop, and half of them do an addition or subtraction. At a rough 10^8 simple steps per second, this is about a tenth of a second.

#### Space complexity

**O(S)** for `f` and O(n) for `power`: about 1 MB and 0.8 MB for the largest input. S ≤ 2n, so this is O(n).

## 5. Comparison table

n = number of elements, S = the smallest power of two above n (at most 2n), B = log₂ S, at most 18. No approach depends on chance, and the time does not depend on the values, so the two time columns are equal.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Build every subset | O(2^n) | O(2^n) | O(n) |
| 2. Element by element | O(n · S) | O(n · S) | O(S) |
| 3. At least k, minus the larger ones | O(n + 3^B) | O(n + 3^B) | O(S) |
| 4. Add and undo bit by bit | O(n + S · log S) | O(n + S · log S) | O(S) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Build every subset | The definition as a program | Hopeless from about n = 30 | As a reference for tests |
| 2. Element by element | No subtraction; works for OR and XOR in the same way | 52 billion steps | For a few thousand elements, or if the elements arrive one by one |
| 3. Subtract the larger ones | Each line can be explained with the example | 387 million steps, three times more with each bit | If you can't derive the way back in time |
| 4. Add and undo | Very fast, one array, short | The undo step needs a proof | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain "at least" and "exactly" with the example before you write anything, because all four steps follow from it. If the way back doesn't come to your mind, write Approach 3 and say that both of its sums run over the same masks.

**Is it optimal?** Reading n numbers and printing n + 1 numbers takes at least O(n) in the worst case. The solution is above that only by the factor log n, at most 18. I don't know of anything better that would matter for these limits.

**When another one is better in practice:** Approach 2, if there are few elements and the answers are needed after each new element.

**Where to stop:** after Approach 4. Making the array smaller than a power of two is possible (see section 9), but it saves less than a megabyte.

## 7. Interview script: code it and test it

### What I say while coding

> "`size` is the first power of two above n. The condition is `size <= n`, because n itself can be a value and needs a place."

> "I use one array for all steps, and I write its current meaning as a comment at each step."

> "The bit loop is outside, the mask loop inside. In one round, only masks without the bit change."

> "No reduction in step 2. These are counts up to n, and I need them exactly as exponents."

> "The powers are prepared once. The largest index is n, for k = 0."

> "Doubling a remainder gives at most 2,000,000,012, and that fits in an `int`. A power of two is never a multiple of 10^9 + 7, since that is an odd prime. So `power[c]` is at least 1, and `power[c] - 1` can't be negative."

> "Step 4 is the same loop with a minus. After a subtraction the value is above −(10^9 + 7), so adding the modulus once is enough."

### Testing out loud

**A normal case, `3 1 3 4`:** this is the dry run. It prints `7 4 0 3 1`. The sum is 15 = 2^4 − 1. Correct.

**One element, `0`:** `size` is 2, `f` = 1, 0. Adding changes nothing. 2^1 − 1 = 1 and 2^0 − 1 = 0. Subtracting 0 changes nothing. It prints `1 0`. Correct.

**One element, `1`:** `f` = 0, 1, then 1, 1. After step 3 it's 1, 1. Then 1 − 1 = 0. It prints `0 1`. Correct.

**All ones, `3 3 3`:** n = 3, `size` = 4. All four masks have 3 elements around them, so all are 7 after step 3. Bit 1 gives 0, 7, 0, 7. Bit 2 gives 0, 0, 0, 7. It prints `0 0 0 7`. Correct.

**A value equal to n = 4, `4 4 4 4`:** `size` is 8. After step 3 the entries 0 and 4 are 15. They are paired in the round for bit 4: 15 − 15 = 0. It prints `0 0 0 0 15`. Correct.

**Values that can't be reached, `2 2`:** after step 3: 3, 0, 3, 0. Bit 2 makes the first entry 0. It prints `0 0 3`. Correct.

**A negative intermediate value, one 0 and 29 times 30:** for k = 30 there are 2^29 − 1 = 536,870,911 subsets. For k = 0 step 3 gives 2^30 − 1 = 1,073,741,823, reduced to 73,741,816. In step 4 the subtraction gives −463,129,095, and with the modulus 536,870,912. This is 2^29, the number of subsets that contain the 0. Correct.

**The largest input:** n = 200,000 with random values, with the numbers 1 to 200,000, and with equal values. For equal values and k = that value, my tests know the answer: 2^200000 − 1 modulo 10^9 + 7. For the others they check that all numbers add up to 2^n − 1, and compare some values of k with a direct count.

**Official tests:** three CSES tests are stored with this site, with n = 4, 10 and 100. Approaches 2, 3 and 4 pass all of them. Approach 1 passes the first two. It can't finish n = 100. The tests are small, so the large sizes are covered only by my own tests.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Positions count, results at most n, the 15 choices |
| First solutions | 6 min | All subsets, table by AND |
| At least and exactly | 7 min | 2^c − 1, subtract the larger ones |
| Superset sums | 6 min | One bit at a time |
| The way back | 6 min | Pairs (a + b, b), invariant |
| Code | 6 min | Four steps on one array |
| Test | 4 min | `3 1 3 4`, `1`, the sum 2^n − 1 |
| Challenges and follow-ups | 4 min | Loop order, modulus |
| Reserve | 1 min | |

**Where the time should go:** into "at least" versus "exactly". The code has about 30 lines and two nearly equal loops.

**If you get stuck:**

1. If you have no idea for one k, take k = 1 of the example. List the elements you may use and see which subsets are too many.
2. If you can't see the way back, do it for one bit only: `at least 0` and `at least 1`. Then "exactly 0" is the difference of the two.
3. If an answer is wrong, add up all answers. If the total is not 2^n − 1, the mistake is in step 3 or 4, or in the size of the array.

## 9. Interviewer challenges

### About the way back

#### Why is one subtraction per bit enough? You subtract far fewer numbers than in Approach 3.

**What they are testing:** whether you understand the undo step or have learned it by heart.

**How to reason:** say what `f[m | bit]` means at the moment when it is subtracted.

**What I say:** "In the round for a bit, I want to remove all subsets whose AND has a 1 there. There are many masks with that bit, but the entry `m | bit` already holds all of them together. It counts every AND that contains m and has this bit. So one subtraction removes the whole group. After that, this position is settled, and I go on with the next one."

**Nuance:** you can also see it as a pure undo. Forward, a round turns (a, b) into (a + b, b), and backward it turns (a + b, b) into (a, b). The rounds of different bits may be undone in any order, because after each set of rounds, the meaning of the array depends only on which bits were handled.

#### What happens if the mask loop is outside in step 4?

**What they are testing:** whether you can predict the effect, not only repeat the rule.

**How to reason:** for m = 0, which entries are subtracted, and what do they contain at that time?

**What I say:** "With growing m, the entries above m are still 'at least' numbers. For 0 the program subtracts the entries of 1, 2 and 4: 15 − 7 − 3 − 1 = 4. But the subsets with AND 3 are in the entry of 1 and in the entry of 2, so they're removed twice. There are three of them, and 4 + 3 = 7 is the right answer. I ran it: the output is `4 4 0 3 1`."

**Nuance:** you could repair it by adding the entries with two additional bits, subtracting those with three, and so on. That is called inclusion–exclusion. It is correct, but it needs 3^B steps in total. The rounds do the same sum in B · 2^B steps.

### About the details

#### Is the "− 1" important? The empty subset has no AND.

**What they are testing:** whether you think about where a mistake would show up.

**How to reason:** with 2^c in place of 2^c − 1, the empty subset is counted at every mask in step 3. Where is it after step 4?

**What I say:** "The empty subset would behave like a subset whose AND has all ones. So after step 4 it's counted only at the last entry, `size` − 1. For the CSES example that's entry 7, which isn't printed, so the output is still right! But for `3 1 3`, entry 3 is printed, and the program gives `0 4 0 4` instead of `0 4 0 3`."

**Nuance:** I tried both. The mistake shows only if n is one below a power of two. That is a good reason to test with n = 1 or n = 3.

#### Does the array have to have a power of two as its size?

**What they are testing:** whether you know which entries matter.

**How to reason:** what is stored at masks above n?

**What I say:** "No element is larger than n, so no element contains a mask above n. These entries are 0 in every step. So an array with n + 1 places works, if I check `(m | bit) <= n` before I read. With the power of two I don't need this check, and the array is at most twice as large. Without the check, n + 1 places are a bug: the example stops with an index error."

**Nuance:** that is special to supersets. For sums over subsets, larger masks have entries that are not 0.

#### Can you tell from the output whether some k can't be reached at all?

**What they are testing:** care with remainders.

**How to reason:** what does a printed 0 mean?

**What I say:** "Not with certainty. A 0 can also mean that the true count is a multiple of 10^9 + 7. To be sure, I'd use another method: k can be reached exactly if the AND of all elements that contain k is k. I can compute this AND for all masks with the same rounds, with `&` in place of `+`."

**Nuance:** if no element contains k, there is nothing to combine, and k can't be reached.

## 10. Follow-up questions the interviewer might ask

**"What changes for OR instead of AND?"**
The direction. The OR of a subset is contained in k exactly if every element is contained in k. So step 2 adds from masks without the bit to masks with it, and step 4 subtracts in the same direction. The results can now be larger than n, up to S − 1. O(n + S · log S) time, O(S) space.

**"Count only subsets with exactly t elements."**
Replace 2^c − 1 by the number of ways to choose t of c elements, the binomial coefficient. With prepared factorials and their inverses, each is O(1), as in [[cses-binomial-coefficients|Binomial Coefficients]]. The rest stays the same: O(n + S · log S) time, O(S) space.

**"For each k, how many elements has the largest subset with AND k?"**
Take all c elements that contain k. If their AND is k, the answer is c. If not, no subset gives k, because fewer elements can't remove more ones. Run the rounds of step 2 twice, once with `+` for c and once with `&` for the AND. O(n + S · log S) time, O(S) space. No undo step is needed.

**"What about subarrays instead of subsets?"**
That is a different problem. For a fixed right end, the AND changes only when a bit is lost, so there are at most B + 1 different values for all left ends. Keep a small list of pairs (AND, number of left ends) and update it for each new element. O(n · B) time, O(B) extra space besides the answers.

**"What about the GCD instead of the AND?"**
The same plan with divisibility. The GCD of a subset is a multiple of k exactly if all elements are multiples of k. Count them with a loop over the multiples, take 2^c − 1, and subtract the answers of 2k, 3k, … from large k to small k. For values up to V that is O(n + V log V) time and O(V) space. This is [[cses-gcd-subsets|GCD Subsets]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Stopping at 2^c − 1.** This counts "at least k". For the CSES example it prints `15 7 3 3 1` (verified). The numbers add up to more than 15 choices, which can't be right.
- **Treating equal elements as one.** The two 3s give three subsets with AND 3, not one.
- **Thinking that "contains k" means "is larger than k".** 4 is larger than 3, but 100 does not contain 011. Only the other direction is true: a mask that contains k is at least k.
- **Reducing the counts of step 2 by the modulus or by anything else.** They are exponents. Here they are at most n, so the question does not come up, but with larger numbers a wrong reduction of an exponent is a typical mistake.

### Implementation mistakes

> [!MISTAKE] A negative remainder after the subtraction
> Without the line `if (f[m] < 0) f[m] += MOD`, small tests are right, because nothing was reduced yet. For 30 elements, one 0 and 29 times 30, the program prints −463129095 as its first number instead of 536870912 (verified).

- **Mask loop outside, bit loop inside in step 4.** The CSES example gives `4 4 0 3 1` (verified).
- **`size < n` when looking for the power of two.** For the CSES example the size is 4, and reading the value 4 ends with an `ArrayIndexOutOfBoundsException` (verified). It shows only if n is a power of two.
- **Forgetting the − 1.** `3 1 3` gives `0 4 0 4` (verified), while the CSES example stays right.
- **Printing `size` numbers.** Only n + 1 are asked for.
- **A `long` power with `Math.pow`.** A `double` holds only about 16 digits, and 2^200000 does not fit at all. Prepare the powers with a loop.

## 12. Pattern recognition

**The pattern:** count "at least", then get "exactly" by undoing a sum. For bit masks, both directions are done one bit position at a time.

**Signals in the problem statement:**

- "The AND (or OR) of a subset is equal to k", for every k.
- "Exactly" is hard, but "at least" or "divisible by" has a formula such as 2^c − 1.
- The values are not larger than about 10^6, so there is room for an array over all masks.
- The number of subsets is enormous, and the answer is asked modulo a prime.

**Related problems in this list:**

- [[cses-sos-bit-problem|SOS Bit Problem]]: the sums over subsets and supersets, without the way back. Solve it first.
- [[cses-gcd-subsets|GCD Subsets]]: the same plan with multiples in place of supersets.
- [[cses-counting-coprime-pairs|Counting Coprime Pairs]]: "share no prime factor" is counted by adding and subtracting "at least" numbers.
- [[cses-number-of-subset-xors|Number of Subset XORs]]: subsets and XOR. There "at least" has no meaning, and a different tool is needed.
- [[nc-bitwise-and-of-numbers-range|Bitwise AND of Numbers Range]]: how an AND loses its ones when more numbers join.

**Takeaway:** if "exactly k" resists, count "at least k" for all k at once and subtract.

## 13. 60-second revision card

**Key insight:** the AND of a subset contains k exactly if every chosen element contains k. With c such elements there are 2^c − 1 subsets "at least k". "Exactly k" follows by undoing the superset sum.

**Invariant of the way back:** after some bits, `f[m]` counts the subsets whose AND contains m and is equal to m at these bits.

**Complexity:** O(n + S · log S) time and O(S) space, S = the smallest power of two above n. About 9.4 million loop rounds for the largest input.

**Code skeleton:**

```java title="And Subset Count in four steps"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        final int mod = 1_000_000_007;
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, size = 1;
        while (size <= n) size *= 2;
        int[] f = new int[size], power = new int[n + 1];
        power[0] = 1;
        for (int i = 1; i <= n; i++) {
            in.nextToken();
            f[(int) in.nval]++;
            power[i] = power[i - 1] * 2 % mod;              // below 2^31 - 1
        }
        for (int bit = 1; bit < size; bit *= 2) {
            for (int m = 0; m < size; m++) if ((m & bit) == 0) f[m] += f[m | bit];
        }
        for (int m = 0; m < size; m++) f[m] = power[f[m]] - 1;
        for (int bit = 1; bit < size; bit *= 2) {
            for (int m = 0; m < size; m++) {
                if ((m & bit) == 0) f[m] = (f[m] - f[m | bit] + mod) % mod;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int k = 0; k <= n; k++) out.append(f[k]).append(' ');
        System.out.println(out.toString().trim());
    }
}
```

**Main traps:**

- Bit loop outside, in both directions.
- 2^c − 1, not 2^c.
- `size <= n`, since n itself can be a value.
- Repair negative remainders.

**What to say in one breath:** "Count each value. For each bit, masks without it add the entry with it: now I know how many elements contain each mask. Turn c into 2^c − 1: the subsets with at least this mask. Then for each bit subtract what I would have added: the subsets with exactly this mask. Print 0 to n."
