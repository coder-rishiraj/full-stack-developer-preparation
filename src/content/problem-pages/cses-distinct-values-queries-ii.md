---
problemId: cses-distinct-values-queries-ii
title: Distinct Values Queries II
source: cses
sourceUrl: https://cses.fi/problemset/task/3356
difficulty: hard
patterns: [range-queries, segment-tree, ordered-set, offline-queries]
relatedLessons: [a12-segment-trees, c1-treemap, a3-binary-search, a13-and-or-xor, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array with n numbers and q queries of two kinds, one after the other:

- `1 k u`: the value at place k becomes u.
- `2 a b`: are all values at the places a to b different from each other? Print `YES` or `NO`.

**Example 1** (the CSES example)

```text
Input                 Output
5 4                   YES
3 2 7 2 8             NO
2 3 5                 YES
2 2 5
1 2 9
2 2 5
```

The places 3 to 5 hold 7, 2, 8: all different. The places 2 to 5 hold 2, 7, 2, 8, and the 2 stands there twice. Then place 2 gets a 9. Now the places 2 to 5 hold 9, 7, 2, 8, and all are different.

**Example 2** (an extra example)

```text
Input                 Output
6 8                   NO
4 1 4 2 1 6           YES
2 1 3                 NO
2 2 4                 NO
1 3 1                 YES
2 2 3                 NO
2 3 5
1 5 9
2 3 6
2 1 6
```

The places 1 to 3 hold 4, 1, 4: the 4 is repeated. The places 2 to 4 hold 1, 4, 2. After place 3 has changed to 1, the array is `4 1 1 2 1 6`. Now 2 to 3 and 3 to 5 both contain two 1s. After place 5 has changed to 9, the array is `4 1 1 2 9 6`. The places 3 to 6 are fine, but the whole array still has two 1s.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- All values are between 1 and 10^9, at the start (x_i) and after a change (u).
- 1 ≤ k ≤ n for each change, and 1 ≤ a ≤ b ≤ n for each question.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Note that you don't have to count the different values. You only have to say whether there is a repetition.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. How many values does it look at for n = q = 200,000?
3. Suppose that the array never changes. What would you store for each place, so that a question is one comparison?
4. Take `4 1 4 2 1 6` and change place 3 to 1. Which of your stored numbers are different now?
5. Test with both examples, with equal neighbours, and with a change that writes the old value again.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a range contains a value twice, it also contains two copies of it with no third copy between them. So you don't need all pairs of equal values. For each place, it is enough to know one other place. Which one?

> [!HINT] Hint 2: the kind of tool you need
> Store for each place the next place with the same value. A range is bad if one of these arrows starts and ends inside of it. That is a question about the smallest arrow target in the range. A change bends only very few arrows. Which structure gives the minimum of a range while single entries change? And how do you find the neighbours with the same value?

> [!HINT] Hint 3: almost the whole plan
> Keep next[i], the next place with the same value, or n + 1. A segment tree stores the minimums. The range a..b has only different values exactly if the minimum of next[a..b] is greater than b. For a change at k, link the old left neighbour of k to its old right neighbour, find the new neighbours of k with the new value in a sorted set of (value, place), and set two more entries. That is at most three changes in the tree.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives YES, NO, YES
- [ ] Example 2 gives NO, YES, NO, NO, YES, NO
- [ ] A range with one place is always YES
- [ ] Changing a value to itself doesn't break anything
- [ ] I can say which stored numbers one change can affect

## 3. Interview script: understand the problem (≈3 min)

**Me:** So the answer is only YES or NO. I don't have to say how many different values there are, or which one is repeated?

**Interviewer:** Right.

**Me:** And a change stays for all later queries?

**Interviewer:** Yes. The queries are handled in the order of the input.

**Me:** Let me draw Example 2. I connect each value with its next copy.

```text
place     1   2   3   4   5   6
value     4   1   4   2   1   6
          |___|___|       |
              |___________|

arrow 1 -> 3 (the 4s), arrow 2 -> 5 (the 1s)
places 1-3 contain the arrow 1 -> 3 completely:    NO
places 2-4 contain no arrow completely:            YES
```

**Me:** A range is bad if it contains both ends of an arrow. If a value occurs many times, it's enough to connect neighbours, because any two copies have a neighbouring pair between them. What does a change do? If place 3 becomes 1, the arrow of the 4s disappears, and the 1s get a stop on the way.

**Interviewer:** And how many arrows can one change touch?

**Me:** Only those that start or end at the changed place, in the old and in the new state. That sounds like a constant number. Can the new value be equal to the old one?

**Interviewer:** The statement doesn't exclude it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much, both for a loop per question and for a rebuild per change. |
| Values up to 10^9 | They can't be indices. I need a sorted structure or a hash map to find equal values. |
| Up to n + q different values | New values come with the changes. |
| a ≤ b | No range is empty. A range with one place is always YES. |
| Time limit 1 s | About ten or twenty steps per query are fine, a thousand are risky. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only YES or NO | One repetition is enough for NO. I look for a minimum, not for a count. |
| Changes stay | Whatever I store must be repaired after each change. |
| The new value may be equal to the old one | Taking the old value out and putting the new one in must work in this case too. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| There may be no question at all | Nothing forbids it. The program prints nothing then. |
| Upper-case YES and NO, one per line | As in the example. |

### Edge cases I will keep in mind

- One place.
- A change that writes the same value again.
- All values equal.
- A value that is changed and later changed back.
- The value limits 1 and 10^9.
- No question in the input.

## 4. Think out loud: from first idea to best solution

> "A set per question finds a repetition, but it reads the whole range. For an array without changes, I could prepare for each start how far a range may go. A change destroys that. So I store something that a change hardly touches: for each place, the next place with the same value. Then a question is a minimum over a range."

### Approach 1: A set for each question (too slow)

#### What I say out loud

> "I put the values from a to b into a hash set, one after another. If a value is already there, the answer is NO. A change writes one number."

#### Intuition

A set tells me at once whether I have seen a value before. I can stop at the first repetition.

#### Algorithm

1. For `1 k u`, write u to place k.
2. For `2 a b`, start with an empty set. Add the values at the places a to b.
3. If an addition finds the value already in the set, the answer is NO.
4. If all additions work, the answer is YES.

#### Why it is correct

The array always holds the current values. If there are two equal values in the range, the second one is found in the set when it is added, since the first one is already in it. If there are none, no addition can fail.

#### Dry run

Example 2.

| Query | Array | What happens | Output |
|---|---|---|---|
| `2 1 3` | 4 1 4 2 1 6 | 4 new, 1 new, 4 seen before | NO |
| `2 2 4` | 4 1 4 2 1 6 | 1, 4, 2 new | YES |
| `1 3 1` | 4 1 1 2 1 6 | place 3 is 1 now | |
| `2 2 3` | 4 1 1 2 1 6 | 1 new, 1 seen before | NO |
| `2 3 5` | 4 1 1 2 1 6 | 1 new, 2 new, 1 seen before | NO |
| `1 5 9` | 4 1 1 2 9 6 | place 5 is 9 now | |
| `2 3 6` | 4 1 1 2 9 6 | 1, 2, 9, 6 new | YES |
| `2 1 6` | 4 1 1 2 9 6 | 4 new, 1 new, 1 seen before | NO |

For a change, the table shows the array after it.

#### Java code

```java title="Approach 1: a set for each question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashSet;
import java.util.Set;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = next(in);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = next(in), first = next(in), second = next(in);
            if (type == 1) x[first] = second;
            else out.append(allDifferent(x, first, second) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Whether no value stands twice at the places a to b. */
    static boolean allDifferent(int[] x, int a, int b) {
        Set<Integer> seen = new HashSet<>();
        for (int i = a; i <= b; i++) {
            if (!seen.add(x[i])) return false;              // this value was here before
        }
        return true;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another, much faster than `Scanner`. The answers go into one `StringBuilder`.

#### Time complexity

**O(n · q)** expected, assuming that the hash codes spread well. The bad case is an array where all values differ: then no question stops early, and long ranges need up to n additions. For 200,000 such questions that is 4 · 10^10 additions. By the rough rule of 10^8 simple steps per second, this takes minutes. On my laptop, 200 questions about nearly 200,000 different values took 2.8 seconds (one run).

If many values repeat, the program is fast, because it stops at the first repetition.

#### Space complexity

**O(n)** for the set. The array and the output are not counted, here and in all other approaches.

#### The bridge to the next approach

> "The questions repeat work. For a fixed start a, there is one place where the first repetition is completed. All shorter ranges are fine, and all longer ones are bad. So one number per start answers every question. Can I compute these numbers for all starts quickly?"

### Approach 2: Prepare how far each start can go (too slow with many changes)

#### What I say out loud

> "For each start a, I compute `limit[a]`: the first right end with which the range is bad. Then a question is one comparison: is b smaller than `limit[a]`? I can fill these numbers from right to left in one pass. After a change, I compute them again, but only if a question follows."

#### Intuition

Let `next[i]` be the next place with the same value as place i, or n + 1 if there is none. A range from a is bad as soon as it contains some place i ≥ a together with `next[i]`. So the first bad right end is the smallest `next[i]` of all i ≥ a.

```text
place         1    2    3    4    5    6
value         4    1    4    2    1    6
next          3    5    7    7    7    7        7 = does not come again
limit         3    5    7    7    7    7        smallest next from here on

start 1: right end 1 or 2 is fine, 3 and more is bad
start 2: right end 2, 3, 4 is fine, 5 and more is bad
```

Notice that the limits never go down from left to right. A later start can go at least as far.

#### Algorithm

1. Go from place n down to 1, with a map from value to the last visited place. This is the next copy to the right.
2. `limit[a]` is the minimum of `limit[a + 1]` and `next[a]`.
3. For a question, compute the limits again if a change came since the last time. Then compare b with `limit[a]`.

#### Why it is correct

If b < `limit[a]`, then every place i from a on has its next copy behind b. So no value of the range comes again inside of it.

If b ≥ `limit[a]`, there is a place i ≥ a with `next[i]` = `limit[a]` ≤ b. Since i < `next[i]`, both places are in the range, and they hold the same value.

#### Dry run

Example 2.

| Query | Prepare again? | `next` | `limit` | Comparison | Output |
|---|---|---|---|---|---|
| `2 1 3` | yes | 3 5 7 7 7 7 | 3 5 7 7 7 7 | 3 < 3? no | NO |
| `2 2 4` | no | | | 4 < 5? yes | YES |
| `1 3 1` | | | | | |
| `2 2 3` | yes | 7 3 5 7 7 7 | 3 3 5 7 7 7 | 3 < 3? no | NO |
| `2 3 5` | no | | | 5 < 5? no | NO |
| `1 5 9` | | | | | |
| `2 3 6` | yes | 7 3 7 7 7 7 | 3 3 7 7 7 7 | 6 < 7? yes | YES |
| `2 1 6` | no | | | 6 < 3? no | NO |

Compare the three rows with `next`. The first change alters three of its six entries, the second change only one. But all entries are computed again.

#### Java code

```java title="Approach 2: prepare how far each start can go (only for small inputs or few changes)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) x[i] = next(in);

        int[] limit = new int[n + 2];                       // a range from a is fine while b < limit[a]
        boolean fresh = false;                              // does limit belong to the current values?
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = next(in), first = next(in), second = next(in);
            if (type == 1) {
                x[first] = second;
                fresh = false;
            } else {
                if (!fresh) prepare(x, limit);
                fresh = true;
                out.append(second < limit[first] ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** Fills limit from right to left. */
    static void prepare(int[] x, int[] limit) {
        int n = x.length - 1;
        Map<Integer, Integer> place = new HashMap<>();      // value -> its first place to the right
        limit[n + 1] = n + 1;
        for (int a = n; a >= 1; a--) {
            Integer same = place.put(x[a], a);              // the next place with the same value
            limit[a] = Math.min(limit[a + 1], same == null ? n + 1 : same);
        }
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q + r · n)** expected, where r is the number of times a question follows a change, assuming that the hash codes spread well. With changes and questions in turns, r is 100,000. That means 100,000 · 200,000 = 2 · 10^10 map operations. On my laptop, 1,000 such rounds took 17.7 seconds (one run), so all of them would take around half an hour.

Without changes, this approach is the best one: one pass, and then O(1) per question.

#### Space complexity

**O(n)** for the limits and the map.

#### The bridge to the next approach

> "The limits are fast to ask and slow to repair, because one change can move many of them. But look at `next`: a change alters only a few entries. So I store `next` and compute the minimum when it is needed. A minimum over a range, with changes of single entries: that's a segment tree. What's left is to find the entries that change. They belong to the neighbours of k with the same value. For that I keep all places of a value in sorted order."

### Approach 3: Next copies, a segment tree and a sorted set (recommended)

#### What I say out loud

> "I store for each place the next place with the same value, in a segment tree with minimums. A range is fine if the minimum of its entries is greater than b. For a change at k, I take k out of the chain of the old value and put it into the chain of the new value, like in a linked list. A sorted set of pairs (value, place) gives me the neighbours."

#### Intuition

Think of all places with the same value as a chain, ordered by place. The change `1 3 1` of Example 2 takes place 3 out of one chain and puts it into another:

```text
before    4:  1 -> 3 -> end          next[1] = 3, next[3] = 7
          1:  2 -> 5 -> end          next[2] = 5, next[5] = 7

after     4:  1 -> end               next[1] = 7    changed
          1:  2 -> 3 -> 5 -> end     next[3] = 5    changed
                                     next[2] = 3    changed
```

Notice that there are never more than three changes: the old left neighbour, the place itself, and the new left neighbour. All other places keep their next copy.

The minimums are in a [[a12-segment-trees|segment tree]]. The leaves hold `next`, and every parent holds the smaller one of its two children. [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] builds this tree from the beginning. The tree at the start of Example 2, with leaf 0 unused:

```mermaid title="The tree of minimums over next = 3 5 7 7 7 7, before the first query"
flowchart TD
    A["places 0–7: 3"] --> B["0–3: 3"]
    A --> C["4–7: 7"]
    B --> D["0–1: 3"]
    B --> E["2–3: 5"]
    C --> F["4–5: 7"]
    C --> G["6–7: 7"]
```

And the same tree after the change at place 3:

```mermaid title="After the change 1 3 1: next = 7 3 5 7 7 7"
flowchart TD
    A["places 0–7: 3"] --> B["0–3: 3"]
    A --> C["4–7: 7"]
    B --> D["0–1: 7"]
    B --> E["2–3: 3"]
    C --> F["4–5: 7"]
    C --> G["6–7: 7"]
```

Notice how the 3 has moved from the box 0–1 to the box 2–3. The arrow that ends at place 3 now starts at place 2, not at place 1.

For the chains, one `TreeSet<Long>` is enough. It holds the number value · 2^18 + place for each place. Places are at most 200,000 < 2^18 = 262,144, so the pairs are sorted by value first and by place second. The neighbours of a pair in the set are the neighbours in its chain, if they have the same value.

#### Algorithm

1. Read the array. For each new place i, look up the pair before it. If it has the same value, its `next` is i. Then add the pair of i to the set. Build the tree of minimums.
2. For `1 k u`:
   1. Remove the pair (old value, k). If the pair before it has the same value, its place gets the old `next[k]`.
   2. Look up the pairs before and after (u, k). `next[k]` is the place of the pair after it if that one has the value u, or else n + 1.
   3. If the pair before it has the value u, its place gets k as `next`. Add (u, k) to the set.
3. For `2 a b`: print YES if the minimum of `next` over the places a to b is greater than b, or else NO.

#### Why it is correct

**The question.** Suppose the minimum of `next[a..b]` is at most b. Then a place i in the range has `next[i]` ≤ b. Both i and `next[i]` are in the range and hold the same value: NO is right.

Now suppose the range contains two equal values, at i < j. The next copy after i is at j or before it. So `next[i]` ≤ j ≤ b, and the minimum is at most b. In other words: if the minimum is greater than b, there are no two equal values, and YES is right.

**Invariant:** between two queries, the set holds one pair for each place with its current value, and `next[i]` is right for each i.

**A change keeps it.** `next[i]` depends only on the value of i and on the places behind i with this value. If k changes from v to u, then only these entries can be wrong:

- `next[k]` itself, because the value of k is new.
- `next[p]` for a place p before k with value v whose next copy was k. That is only the last v before k. Its new next copy is the one that came after k, the old `next[k]`.
- `next[p]` for a place p before k with value u that has no other u between p and k. That is only the last u before k. Its next copy is now k.

The program sets exactly these three. If u = v, the chain is opened and closed again in the same way, and the result is the old state.

**The 30-second version to say to the interviewer:**

> "For each place I store the next place with the same value. A range has a repetition exactly if one of these next places is still inside, so I compare the minimum over the range with b. A segment tree gives me this minimum. When place k changes, it leaves one chain of equal values and joins another one. That changes at most three next places. I find the neighbours with a sorted set of value and place. So every query is O(log n)."

#### Dry run

Example 2. The last column of a change shows the entries in the order in which the program writes them.

| Query | `next[1..6]` before | What happens | Output |
|---|---|---|---|
| `2 1 3` | 3 5 7 7 7 7 | minimum of 3, 5, 7 is 3, not above 3 | NO |
| `2 2 4` | 3 5 7 7 7 7 | minimum of 5, 7, 7 is 5, above 4 | YES |
| `1 3 1` | 3 5 7 7 7 7 | `next[1]` = 7, `next[3]` = 5, `next[2]` = 3 | |
| `2 2 3` | 7 3 5 7 7 7 | minimum of 3, 5 is 3, not above 3 | NO |
| `2 3 5` | 7 3 5 7 7 7 | minimum of 5, 7, 7 is 5, not above 5 | NO |
| `1 5 9` | 7 3 5 7 7 7 | `next[3]` = 7, `next[5]` = 7 | |
| `2 3 6` | 7 3 7 7 7 7 | minimum of 7, 7, 7, 7 is 7, above 6 | YES |
| `2 1 6` | 7 3 7 7 7 7 | minimum of all is 3, not above 6 | NO |

At the change `1 5 9`, there is no other 9. So no place gets 5 as its next copy, and only two entries are written.

#### Java code

```java title="Approach 3: next copies, a segment tree and a sorted set (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeSet;

public class Main {
    static final long SHIFT = 1 << 18;                      // larger than every place

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int size = Integer.highestOneBit(n) * 2;            // number of leaves, a power of two above n
        int[] tree = new int[2 * size];                     // leaf size + i holds next[i], a parent the minimum
        Arrays.fill(tree, n + 1);                           // n + 1 means: the value does not come again
        TreeSet<Long> places = new TreeSet<>();             // value * SHIFT + place, for every place
        int[] x = new int[n + 1];
        for (int i = 1; i <= n; i++) {
            x[i] = next(in);
            Long before = places.lower(x[i] * SHIFT + i);
            if (before != null && before / SHIFT == x[i]) tree[size + (int) (before % SHIFT)] = i;
            places.add(x[i] * SHIFT + i);
        }
        for (int v = size - 1; v >= 1; v--) tree[v] = Math.min(tree[2 * v], tree[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int type = next(in), first = next(in), second = next(in);
            if (type == 1) {
                long key = x[first] * SHIFT + first;
                int after = tree[size + first];             // the next place with the old value
                places.remove(key);
                Long before = places.lower(key);
                if (before != null && before / SHIFT == x[first]) set(tree, size + (int) (before % SHIFT), after);

                x[first] = second;
                key = second * SHIFT + first;
                Long later = places.higher(key);
                before = places.lower(key);
                set(tree, size + first, later != null && later / SHIFT == second ? (int) (later % SHIFT) : n + 1);
                if (before != null && before / SHIFT == second) set(tree, size + (int) (before % SHIFT), first);
                places.add(key);
            } else {
                out.append(min(tree, size + first, size + second) > second ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** Writes a value into the leaf v and repairs its parents. */
    static void set(int[] tree, int v, int value) {
        tree[v] = value;
        for (v /= 2; v >= 1; v /= 2) tree[v] = Math.min(tree[2 * v], tree[2 * v + 1]);
    }

    /** The smallest value in the leaves from l to r. */
    static int min(int[] tree, int l, int r) {
        int min = Integer.MAX_VALUE;
        for (; l <= r; l /= 2, r /= 2) {
            if (l % 2 == 1) min = Math.min(min, tree[l++]);
            if (r % 2 == 0) min = Math.min(min, tree[r--]);
        }
        return min;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`SHIFT` is a `long`, so the product with an `int` value is computed as `long`. The largest key is about 10^9 · 2^18 ≈ 2.6 · 10^14. The `next` values have no array of their own: they are the leaves of the tree.

#### Time complexity

**O((n + q) log n)** in the worst case. A `TreeSet` is a red-black tree, and its documentation guarantees log time for adding, removing and searching. A change needs five operations of the set, and at most three updates of the tree with 18 levels each. A question reads at most two nodes per level.

For large inputs with n = q = 200,000, my laptop needed between 0.3 and 0.9 seconds. The slowest one had 199,999 random changes. The time comes from one laptop with other programs running. It goes mostly into the set, whose nodes are objects all over the memory. So under a limit of 1 second there is not much room on a slower machine.

#### Space complexity

**O(n)**: the set has one entry per place, and the tree has at most 4n numbers.

#### The bridge to the next approach

> "This is the solution that I'd give. The set is the slow part, because every step follows a pointer. If I may read all queries first, I know every pair (value, place) that will ever occur. Then I can number the pairs once. The set becomes a row of bits, and a neighbour is the next bit that is 1."

### Alternative: Number all pairs first and find neighbours with bits

#### What I say out loud

> "I read everything and sort all pairs of value and place that ever occur. Each pair has an index in this order. A bit per index says whether the pair is there now. To find the neighbour in the chain, I search the next 1 bit. A `long` has 64 bits, so I can look at 64 pairs at once, and a second row of bits tells me which words are not empty."

#### Intuition

This only works **offline**, that is, if the queries are known in advance. [[cses-distinct-values-queries|Distinct Values Queries]] uses the same freedom in another way.

Example 2 has six pairs at the start and two more from the changes:

```text
index             0      1      2      3      4      5      6      7
(value, place)  (1,2)  (1,3)  (1,5)  (2,4)  (4,1)  (4,3)  (6,6)  (9,5)

at the start      1      0      1      1      1      1      1      0
after 1 3 1       1      1      1      1      1      0      1      0
after 1 5 9       1      1      0      1      1      0      1      1
```

Notice the change `1 3 1`. The bit of (4,3) goes off and the bit of (1,3) goes on. The next 1 bit after index 1 is index 2, the pair (1,5). It has the same value 1, so `next[3]` = 5.

With up to 400,000 pairs, a long search through empty words would be slow. So there are four rows. A bit in row 1 says whether a word of row 0 has any 1 bit, and so on. A search goes up until it finds a word with a 1 bit on the right side, and then goes down again.

#### Algorithm

1. Read everything. Collect the pairs of the start and of all changes as value · 2^18 + place, and sort them.
2. Switch on the bits of the start pairs. Fill the tree of minimums with `next`.
3. `after(j)` and `before(j)`: the nearest 1 bit on the right and on the left of j, or −1.
4. Handle the queries as in Approach 3. The neighbours come from `after` and `before`, and `place` checks whether they have the same value.

#### Why it is correct

The order of the pairs is the order that the `TreeSet` used. The 1 bits are exactly the pairs that the set would hold. So the nearest 1 bits are the same neighbours, and everything else is the proof of Approach 3.

A pair can occur several times in the sorted list, if a place gets the same value again later. The binary search is always asked for the same number in the same array, so it always returns the same index for it. The other copies never get a 1 bit.

#### Dry run

Example 2. The minimums are the same as in Approach 3, so the table shows the bits.

| Query | Bit off | Bit on | Neighbours of the new pair with the same value | `next` after the query |
|---|---|---|---|---|
| `1 3 1` | 5: (4,3) | 1: (1,3) | before: (1,2), after: (1,5) | 7 3 5 7 7 7 |
| `1 5 9` | 2: (1,5) | 7: (9,5) | none | 7 3 7 7 7 7 |

The six questions give NO, YES, NO, NO, YES, NO, as before.

#### Java code

```java title="Alternative: number all pairs first and find neighbours with bits"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final long SHIFT = 1 << 18;                      // larger than every place

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        long[] pairs = new long[n + q];                     // every pair (value, place) that ever occurs
        int[] now = new int[n + 1];                         // the current value, later its pair number
        for (int i = 1; i <= n; i++) {
            now[i] = next(in);
            pairs[i - 1] = now[i] * SHIFT + i;
        }
        int[] type = new int[q], first = new int[q], second = new int[q];
        int m = n;
        for (int i = 0; i < q; i++) {
            type[i] = next(in);
            first[i] = next(in);
            second[i] = next(in);
            if (type[i] == 1) pairs[m++] = second[i] * SHIFT + first[i];
        }
        pairs = Arrays.copyOf(pairs, m);
        Arrays.sort(pairs);

        long[][] bits = new long[4][];                      // bits[0]: is pair j there now? 64 per word
        for (int h = 0, length = m; h < 4; h++) {
            length = length / 64 + 1;
            bits[h] = new long[length];                     // bits[h + 1]: is word j of bits[h] not 0?
        }
        for (int i = 1; i <= n; i++) {
            now[i] = Arrays.binarySearch(pairs, now[i] * SHIFT + i);
            put(bits, now[i]);
        }
        int size = Integer.highestOneBit(n) * 2;            // leaves of the tree with the minimums
        int[] tree = new int[2 * size];
        Arrays.fill(tree, n + 1);
        for (int i = 1; i <= n; i++) tree[size + i] = place(pairs, now[i], after(bits, now[i]), n + 1);
        for (int v = size - 1; v >= 1; v--) tree[v] = Math.min(tree[2 * v], tree[2 * v + 1]);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int k = first[i];
            if (type[i] == 1) {
                int j = now[k];
                int before = place(pairs, j, before(bits, j), 0);
                if (before > 0) set(tree, size + before, tree[size + k]);
                take(bits, j);

                j = now[k] = Arrays.binarySearch(pairs, second[i] * SHIFT + k);
                before = place(pairs, j, before(bits, j), 0);
                set(tree, size + k, place(pairs, j, after(bits, j), n + 1));
                if (before > 0) set(tree, size + before, k);
                put(bits, j);
            } else {
                out.append(min(tree, size + k, size + second[i]) > second[i] ? "YES\n" : "NO\n");
            }
        }
        System.out.print(out);
    }

    /** The place of pair other if it has the same value as pair j, or else none. */
    static int place(long[] pairs, int j, int other, int none) {
        if (other < 0 || pairs[other] / SHIFT != pairs[j] / SHIFT) return none;
        return (int) (pairs[other] % SHIFT);
    }

    static void put(long[][] bits, int j) {
        for (long[] row : bits) {
            row[j / 64] |= 1L << j % 64;
            j /= 64;
        }
    }

    static void take(long[][] bits, int j) {
        for (long[] row : bits) {
            row[j / 64] &= ~(1L << j % 64);
            j /= 64;
            if (row[j] != 0) return;                        // the word is still in use
        }
    }

    /** The next number after j that is there, or -1. */
    static int after(long[][] bits, int j) {
        for (int h = 0; h < bits.length; h++, j /= 64) {
            long rest = bits[h][j / 64] & (-2L << j % 64);  // the bits above bit j % 64
            if (rest == 0) continue;
            j = j / 64 * 64 + Long.numberOfTrailingZeros(rest);
            while (h-- > 0) j = j * 64 + Long.numberOfTrailingZeros(bits[h][j]);
            return j;
        }
        return -1;
    }

    /** The last number before j that is there, or -1. */
    static int before(long[][] bits, int j) {
        for (int h = 0; h < bits.length; h++, j /= 64) {
            long rest = bits[h][j / 64] & ((1L << j % 64) - 1);     // the bits below bit j % 64
            if (rest == 0) continue;
            j = j / 64 * 64 + 63 - Long.numberOfLeadingZeros(rest);
            while (h-- > 0) j = j * 64 + 63 - Long.numberOfLeadingZeros(bits[h][j]);
            return j;
        }
        return -1;
    }

    /** Writes a value into the leaf v and repairs its parents. */
    static void set(int[] tree, int v, int value) {
        tree[v] = value;
        for (v /= 2; v >= 1; v /= 2) tree[v] = Math.min(tree[2 * v], tree[2 * v + 1]);
    }

    /** The smallest value in the leaves from l to r. */
    static int min(int[] tree, int l, int r) {
        int min = Integer.MAX_VALUE;
        for (; l <= r; l /= 2, r /= 2) {
            if (l % 2 == 1) min = Math.min(min, tree[l++]);
            if (r % 2 == 0) min = Math.min(min, tree[r--]);
        }
        return min;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`-2L << j % 64` has 1 bits above position j % 64 and 0 bits elsewhere. `(1L << j % 64) - 1` has 1 bits below it. `Long.numberOfTrailingZeros` gives the position of the lowest 1 bit, and 63 minus `Long.numberOfLeadingZeros` that of the highest one.

#### Time complexity

**O((n + q) log(n + q))** in the worst case, for sorting, the binary searches and the tree. A search for a neighbour looks at 7 words at most, four on the way up and three on the way down. For the same large inputs as before, my laptop needed between 0.2 and 0.5 seconds.

#### Space complexity

**O(n + q)** for the queries, the pairs, the bits and the tree. There are no objects per place.

## 5. Comparison table

n = length of the array, q = number of queries, r = number of times a question follows a change.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. A set per question | O(n) per question, O(1) per change | O(n · q) set operations, slower if hash codes collide | O(n) |
| 2. Prepared limits | O(q + r · n) | O(q + r · n) map operations, slower if hash codes collide | O(n) |
| 3. Next copies, tree and sorted set | O(log n) per query | O((n + q) log n) | O(n) |
| Alternative: numbered pairs and bits | O(log(n + q)) per query | O((n + q) log(n + q)) | O(n + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. A set per question | Very short, changes cost nothing | Up to 4 · 10^10 additions if all values differ | If ranges are short, or repetitions come early |
| 2. Prepared limits | A question is one comparison | A change destroys everything | If the array never changes |
| 3. Next copies, tree and sorted set | Works online, O(log n) for both kinds of queries | The set needs an object per place | The answer in an interview |
| Alternative: numbered pairs and bits | Faster, only arrays | Needs all queries in advance, more code | If the time limit is tight |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has two separate parts: the test "minimum greater than b", and the repair of three entries after a change. Explain them one after the other.

**Mention Approach 2 on the way.** It shows where the test comes from, and it is the right answer if the interviewer takes the changes away.

**Is it optimal?** A correct program must read essentially the whole input in the worst case, which is Ω(n + q). Approach 3 adds a factor of log n. I don't know a simple method that is faster for both kinds of queries, and I would say it like this.

**When another one is better in practice:** if most ranges are short, the set per question is fine and has no structure to repair. If the input is a file and the time limit is tight, the alternative saves time.

**Where to stop:** after Approach 3. Describe the alternative only if the interviewer asks about the constant factor.

## 7. Interview script: code it and test it

### What I say while coding

> "The number of leaves is a power of two above n. So place i is the leaf `size + i`, and leaf 0 stays unused with the value n + 1."

> "I build one key from value and place. The value is multiplied by 2^18 as a `long`. Sorting by the key means sorting by value, then by place."

> "`lower` and `higher` may return `null` or a pair with another value. In both cases there is no neighbour in this chain."

> "In a change, I read the old `next[k]` before I overwrite anything. The old left neighbour needs it."

> "I remove the old pair before I look for the new neighbours. Otherwise, place k could find itself."

> "The test is 'greater than b'. If the minimum is b itself, the second copy stands on the last place of the range."

### Testing out loud

**A normal case, Example 1:** `next` starts as 6 4 6 6 6. The places 3 to 5 have the minimum 6, greater than 5: YES. The places 2 to 5 have the minimum 4: NO. The change at place 2 finds no 2 before it and no other 9, so only `next[2]` = 6 is written. Now the minimum is 6. It prints `YES`, `NO`, `YES`. Correct.

**One place, `7` with `2 1 1`, `1 1 5`, `2 1 1`:** `next[1]` is 2, which is greater than 1, before and after the change. It prints `YES` and `YES`. Correct.

**The same value again, `4 4 5` with `2 1 2`, `1 2 4`, `2 1 2`:** `next` is 2 4 4. The change first sets `next[1]` = 4, because place 2 leaves the chain. Then it sets `next[2]` = 4 and `next[1]` = 2 again. It prints `NO` and `NO`. Correct.

**All values equal, `5 5 5 5` with `2 1 4`, `2 3 3`, `1 2 6`, `2 1 2`, `2 1 3`:** `next` is 2 3 4 5. The first minimum is 2: NO. For the place 3 alone it is 4: YES. The change makes `next` 3 5 4 5. The places 1 to 2 have the minimum 3: YES. The places 1 to 3 also have 3, which isn't greater than 3: NO. It prints `NO`, `YES`, `YES`, `NO`. Correct.

**A change and back again, `1 2 3` with `1 3 1`, `2 1 3`, `1 3 3`, `2 1 3`:** the first change sets `next[3]` = 4 and `next[1]` = 3. The second one sets `next[1]` back to 4. It prints `NO` and `YES`. Correct.

**The value limits, `1000000000 1` with `2 1 2`, `1 2 1000000000`, `2 1 2`:** at first, `next` is 3 3. After the change, `next[1]` = 2. It prints `YES` and `NO`. Correct.

**No question, `4 8` with `1 1 8`:** the program sets `next[1]` = 2 and prints nothing. Correct.

**Official tests:** all programs on this page pass the 3 CSES tests stored with this site. They are small, with at most 1,000 values and 1,000 queries. So I also compared the programs with a check of all pairs on 2,000 random arrays. Approach 3 and the alternative also ran on inputs with n = q = 200,000 and known answers.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | YES or NO only; changes stay; the same value again |
| Set per question | 3 min | Bad case: all values different |
| Without changes | 7 min | `next`, `limit`, one comparison |
| With changes | 9 min | Which entries of `next` change, minimum tree, sorted set |
| Code | 13 min | Key, start, change, question |
| Test | 5 min | Example 2, with the chains written down |
| Challenges and follow-ups | 4 min | Counting, `HashMap` of sets |
| Reserve | 1 min | |

**Where the time should go:** into the three entries of a change. Draw the two chains before you write code.

**If you get stuck:**

1. Leave out the changes. Find the numbers that make a question one comparison. Then ask which of them survive a change.
2. If you can't find the neighbours quickly, write a loop to the left and to the right first. The rest of the solution is right, and you can replace the loop later.
3. If the segment tree is a problem, store the minimum of `next` for each block of √n places. A change then repairs one block per entry.

## 9. Interviewer challenges

### About the test

#### You only look at the next copy. What about equal values that are further apart?

**What they are testing:** whether the reduction from all pairs to neighbours is understood.

**How to reason:** take two equal values at i < j. What can stand between them?

**What I say:** "If there is a third copy between them, then the next copy of i is even closer than j. So `next[i]` is at most j in every case. If i and j are both in the range, then so is `next[i]`. I never miss a repetition by looking only at neighbours."

**Nuance:** storing all pairs would be a problem: 200,000 equal values have about 2 · 10^10 pairs. The chain has at most n arrows.

#### Could you use the minimum from a to the end of the array instead of a to b?

**What they are testing:** whether you see what the places behind b contribute.

**How to reason:** for i > b, how large is `next[i]` at least?

**What I say:** "Yes. For a place i behind b, `next[i]` is greater than i, so it's greater than b as well. These places can never turn a YES into a NO. That's the reason why one number per start was enough in Approach 2."

**Nuance:** in the segment tree it saves nothing important. I ask for a to b, because this is what I prove.

### About the changes

#### Why one big TreeSet, and not a map from value to a set of places?

**What they are testing:** whether you can compare two designs without calling one wrong.

**How to reason:** what are the operations, what is guaranteed, and what must be created and cleaned up?

**What I say:** "Both work. With a map, I look up the set of the value first and then the neighbours in a smaller set. But I must create sets for new values, and I need two kinds of structures. With one set of combined keys, there is one structure, and all operations have a guaranteed log time. The price is a check whether the neighbour has the same value."

**Nuance:** in the map version, empty sets stay in memory if they are not removed. There can be up to n + q different values over time.

#### Can the same idea count the different values in a range?

**What they are testing:** whether you know the limits of the solution.

**How to reason:** which places of the range are the last copy of their value in it?

**What I say:** "The number of different values is the number of places i in a..b with `next[i]` greater than b. The minimum tells me whether this holds for all places, but not for how many. Counting needs a structure for two conditions, the place and the size of `next`. Without changes I'd sort the questions. With changes it needs a tree of trees or an offline method with one more log factor. The update still changes only three entries."

**Nuance:** [[cses-distinct-values-queries|Distinct Values Queries]] does the counting for an array that never changes.

## 10. Follow-up questions the interviewer might ask

**"For a start a, how far to the right can the range go without a repetition?"**
It's the minimum of `next` from a to n, minus 1. One question to the same tree: O(log n) time, O(n) space.

**"The array never changes."**
Prepare the limits once, as in Approach 2: O(n) expected for the preparation, O(1) per question, O(n) space. For the longest range without a repetition, two pointers are enough, as in [[cses-playlist|Playlist]].

**"Return a value that is repeated, not only NO."**
Store the place of the minimum in each node of the tree. If the minimum is at most b, the value at this place is repeated. O(log n) per query, O(n) space.

**"Each value may occur at most twice in the range."**
Store the copy after the next one instead of the next one. The test stays the same. A change now affects up to two places before k in each chain and k itself, so at most five entries. O(log n) per query, O(n) space.

**"Two places are swapped."**
That's two changes, one after the other. O(log n) per swap, no extra space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing only neighbouring places.** A repetition can have other values between its copies. For the places 2 to 5 of Example 1, such a program prints `YES` instead of `NO` (verified).
- **Counting how often each value occurs in the whole array.** A repeated value is harmless if its copies are not both in the range.
- **Believing that a change affects only `next[k]`.** The places that point to k, before and after the change, are affected too.
- **Trying to keep the limits of Approach 2 up to date.** One change can move the limits of many starts.

### Implementation mistakes

> [!MISTAKE] Forgetting the new left neighbour
> If only `next[k]` is set and the last copy before k isn't linked to k, repetitions are missed. In Example 2, the question `2 2 3` after the first change gives `YES` instead of `NO` (verified). Example 1 doesn't show this mistake.

- **Forgetting the old left neighbour.** It still points to k. In Example 2, the question `2 3 6` gives `NO` instead of `YES` (verified).
- **Testing "at least b" instead of "greater than b".** Then a second copy on the last place is overlooked. The first answer of Example 2 becomes `YES` instead of `NO` (verified).
- **Not removing the old pair from the set.** Both examples are still right. For `1 2 3` with `1 2 5`, `1 1 2`, `2 1 2`, the program finds the old 2 at place 2 and prints `NO` instead of `YES` (verified).
- **Computing the key with `int`.** The product overflows for values from 8,192 on. For `16385 16385` with `2 1 2`, the program prints `YES` instead of `NO` (verified). Both examples are too small to show it.
- **Comparing `Long` objects with `==`.** For two objects this compares references. On this page, `before / SHIFT` is a primitive `long`, so `==` is right there.

## 12. Pattern recognition

**The pattern:** replace a statement about all pairs in a range by one number per place, here the next equal place. Then the question becomes a minimum over a range, and a change repairs a few entries.

**Signals in the problem statement:**

- "Is every value distinct", "is there a repetition": a yes-or-no question about pairs.
- Changes of single places between the questions.
- Equal values form chains, and a change takes one place out of a chain and puts it into another one.

**Related problems in this list:**

- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: the tree of minimums from the beginning.
- [[cses-distinct-values-queries|Distinct Values Queries]]: how many different values, without changes.
- [[cses-playlist|Playlist]]: the longest range without a repetition, with two pointers.
- [[cses-hotel-queries|Hotel Queries]]: another tree with a minimum or maximum per block and changes of single places.
- [[cses-salary-queries|Salary Queries]]: another problem where reading all queries first makes numbering possible.

**Takeaway:** look for a number per place that answers the question and that a change hardly touches.

## 13. 60-second revision card

**Key insight:** a..b has only different values exactly if the minimum of `next[a..b]` is greater than b. A change at k alters at most three entries of `next`.

**Invariant:** between two queries, `next[i]` is the next place with the same value as place i (or n + 1), and the set holds the pair (value, place) of each place.

**Complexity:** O((n + q) log n) time, O(n) space.

**Code skeleton:**

```java title="Distinct Values Queries II with next copies and a sorted set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.TreeSet;

public class Main {
    static final long SHIFT = 1 << 18;                      // larger than every place

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in), size = Integer.highestOneBit(n) * 2;
        int[] x = new int[n + 1], tree = new int[2 * size];
        Arrays.fill(tree, n + 1);                           // leaf size + i: next place with the same value
        TreeSet<Long> places = new TreeSet<>();             // value * SHIFT + place
        for (int i = 1; i <= n; i++) insert(tree, places, x, i, next(in));

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = next(in), a = next(in), b = next(in);
            if (type == 2) {
                out.append(min(tree, size + a, size + b) > b ? "YES\n" : "NO\n");
                continue;
            }
            long key = x[a] * SHIFT + a;                    // take the old value out of its chain
            places.remove(key);
            Long before = places.lower(key);
            if (before != null && before / SHIFT == x[a]) set(tree, (int) (before % SHIFT), tree[size + a]);
            insert(tree, places, x, a, b);
        }
        System.out.print(out);
    }

    /** Writes value to place k and links it with its neighbours of the same value. */
    static void insert(int[] tree, TreeSet<Long> places, int[] x, int k, int value) {
        x[k] = value;
        long key = value * SHIFT + k;
        Long before = places.lower(key), later = places.higher(key);
        set(tree, k, later != null && later / SHIFT == value ? (int) (later % SHIFT) : x.length);
        if (before != null && before / SHIFT == value) set(tree, (int) (before % SHIFT), k);
        places.add(key);
    }

    static void set(int[] tree, int place, int value) {
        int v = tree.length / 2 + place;
        tree[v] = value;
        for (v /= 2; v >= 1; v /= 2) tree[v] = Math.min(tree[2 * v], tree[2 * v + 1]);
    }

    static int min(int[] tree, int l, int r) {
        int min = Integer.MAX_VALUE;
        for (; l <= r; l /= 2, r /= 2) {
            if (l % 2 == 1) min = Math.min(min, tree[l++]);
            if (r % 2 == 0) min = Math.min(min, tree[r--]);
        }
        return min;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton uses the same method `insert` for the start and for the second half of a change. The start is then a little slower, because the tree is repaired for each place, but there is less code.

**Main traps:**

- Repair the old left neighbour, the place itself and the new left neighbour.
- Remove the old pair before you search for the new neighbours.
- The test is "greater than b".
- Compute the key as `long`.

**What to say in one breath:** "For each place I store the next place with the same value, in a segment tree of minimums. A range is free of repetitions exactly if this minimum is greater than b. When a place changes, it leaves one chain of equal values and joins another one, so at most three entries change. A sorted set of value and place finds the neighbours. Everything is log n per query."
