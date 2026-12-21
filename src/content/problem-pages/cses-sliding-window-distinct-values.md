---
problemId: cses-sliding-window-distinct-values
title: Sliding Window Distinct Values
source: cses
sourceUrl: https://cses.fi/problemset/task/3222
difficulty: easy
patterns: [sliding-window, hashing, frequency-counting, coordinate-compression]
relatedLessons: [a2-sliding-window, a2-frequency-counting, a2-hashing, a3-binary-search, a2-sorting-based, a1-java-syntax-competitive, a14-brute-force-first]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

You get an array of n integers and a window size k. Place a frame over the first k elements, then move it one position to the right at a time until it covers the last k elements: that is n − k + 1 positions. For each position, report how many **different** values the frame contains. Print the n − k + 1 answers on one line, from left to right. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8 3` on the first line, `1 2 3 2 5 2 2 2` on the second
- Output: `3 2 3 2 2 1`
- Why: the six windows are `[1 2 3]`, `[2 3 2]`, `[3 2 5]`, `[2 5 2]`, `[5 2 2]` and `[2 2 2]`. The second one holds the values 2 and 3 (the 2 twice), so its answer is 2; the last one holds only the value 2.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `5 5` / `4 4 9 4 1`
- Output: `3`
- Why: k = n, so there is one window, the whole array, and its different values are 1, 4 and 9.

**What the problem statement guarantees**

- 1 ≤ k ≤ n ≤ 2 · 10^5, so there is always at least one window.
- 1 ≤ x_i ≤ 10^9.
- Input: n and k on the first line, then the n values. Output: n − k + 1 numbers.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The direct program is easy to write and too slow for the largest windows; the interesting part is what to remember between one window and the next. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Write the slowest correct program and estimate its cost at n = 2 · 10^5 with k = 10^5.
3. On Example 1, write down what changes between one window and the next. How many elements change?
4. Make the work per move constant, or close to it, and say which part of your program is only fast *on average*.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Moving the window right by one removes exactly one element and adds exactly one. When an element leaves, how can you tell whether its value is still somewhere else in the window?

> [!HINT] Hint 2: the kind of tool you need
> Keep, for every value, how many copies of it the window currently holds. The answer is the number of values whose count is above zero. A count goes from 0 to 1 when a value appears and from 1 to 0 when its last copy leaves.

> [!HINT] Hint 3: almost the whole plan
> Replace each value by its rank among the sorted distinct values (so the values become 0..m−1), keep an `int` count per rank and a running number of ranks with a non-zero count. For each new index i: increment the count of a[i] (if it became 1, the number grows); if i ≥ k, decrement the count of a[i−k] (if it became 0, the number shrinks); once i ≥ k − 1, print the number.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `3 2 3 2 2 1` for Example 1, `3` for Example 2, and `1 1 1 1 1` for `5 1` / `4 4 9 4 1`
- [ ] I can explain why my answer does not drop when a value leaves while another copy of it stays
- [ ] I know which of my solutions is O(n) only in expectation, and which one is deterministic
- [ ] I read the input and print the output fast enough for 2 · 10^5 numbers

## 3. Interview script: understand the problem (≈2 min)

Treat it as if an interviewer had posed it. The questions are about the window boundaries, what "distinct" counts, and the output format.

**Me:** I read n and k, then n values, and for every window of k consecutive elements I print how many different values it has. Windows start at positions 1 through n − k + 1, so there are n − k + 1 answers, printed on one line, separated by spaces?

**Interviewer:** Yes.

**Me:** "Distinct" means different values, so a value that occurs three times in a window counts once?

**Interviewer:** Right.

**Me:** Let me check the example: `1 2 3 2 5 2 2 2`, k = 3. Windows: `1 2 3` has 3; `2 3 2` has 2; `3 2 5` has 3; `2 5 2` has 2; `5 2 2` has 2; `2 2 2` has 1. That gives `3 2 3 2 2 1`, which matches.

**Interviewer:** Good. Limits?

**Me:** n up to 2 · 10^5, k between 1 and n, values from 1 to 10^9. Recounting each window from scratch costs about (n − k + 1) · k; at k = 10^5 that is 10^10 steps, far beyond one second. Values up to 10^9 are too large to index an array directly, so if I want an array of counts I will first have to renumber them. And there are up to 2 · 10^5 numbers to read, so I'll use a `BufferedReader`, not a `Scanner`, and build the output in one `StringBuilder`.

**Interviewer:** Any concern about overflow?

**Me:** No: I only count, and a count is at most k ≤ 2 · 10^5.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 2 · 10^5 | Recounting every window is (n − k + 1) · k, up to about 10^10 at k = 10^5: too slow. O(n) or O(n log n) is the target. There is always at least one window. |
| 1 ≤ x_i ≤ 10^9 | Values cannot index an array of counts directly (10^9 ints is 4 GB). A hash map, a sorted map, or renumbering the values is needed. |
| Time limit 1 s | Fast input reading and one buffered output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Repeated values count once | The answer is the number of values with at least one copy in the window, not the window length. |
| One line of n − k + 1 numbers, separated by spaces | Collect the answers in a `StringBuilder` and print once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The numbers may be split over lines differently from the statement | My reader takes tokens wherever they are. |
| A trailing space or a missing final newline is accepted | The official expected output ends with a space; judges of this kind compare tokens. I print the answers separated by single spaces. |

### Edge cases I will keep in mind

- k = 1: every window holds one element, so every answer is 1.
- k = n: a single window, the whole array.
- n = 1: one window, one answer, 1.
- All values equal: every answer is 1.
- All values different: every answer is k.
- A value leaves the window while another copy of it stays, or enters at the same step (`5 7 5 7` with k = 2).
- Values at the limit 10^9: nothing overflows, but they cannot be array indices.

## 4. Think out loud: from first idea to best solution

Each window is the previous one with one element removed on the left and one added on the right. The ladder: recount every window from scratch; keep a count per value in a hash map and update it with the one element in and the one element out; do the same with a sorted map, for a bound that does not depend on hashing; renumber the values once so the counts fit in a plain `int` array.

### Alternative: recount every window with a set

This rung is O(n · k): measured over 15 minutes without finishing at n = 2 · 10^5, k = 10^5, so it is not a numbered approach.

#### What I say out loud

> "For every starting position, put the k elements of the window in a `HashSet` and print its size. A set ignores repeated values, so the size is exactly the number of different values. It's correct by definition, but it's (n − k + 1) · k insertions, about 10^10 when k is half of n."

#### Intuition

A set is the definition of "distinct values" turned into code. Nothing carries over between windows, which is what makes it slow, but also what makes it hard to get wrong: it is the reference the later rungs are tested against.

#### Algorithm

1. For each start s from 0 to n − k: create an empty set, add a[s], …, a[s + k − 1], append the set's size to the output.
2. Print the output.

#### Why it is correct

- **Only valid answers:** a set holds each value at most once, so its size counts each value of the window once.
- **Cannot miss one:** every element of the window is added, so every value present is in the set; and every start position 0..n − k is visited.

#### Dry run

Example 1: `1 2 3 2 5 2 2 2`, k = 3 (the set contents as printed by the code).

| start | Window | Set after adding the window | Size printed |
|---|---|---|---|
| 0 | 1 2 3 | [1, 2, 3] | 3 |
| 1 | 2 3 2 | [2, 3]: the second 2 adds nothing | 2 |
| 2 | 3 2 5 | [2, 3, 5] | 3 |
| 3 | 2 5 2 | [2, 5] | 2 |
| 4 | 5 2 2 | [2, 5] | 2 |
| 5 | 2 2 2 | [2] | 1 |

Prints `3 2 3 2 2 1`.

#### Java code

```java title="Alternative: recount every window (O(n · k), too slow for large k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.Set;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        StringBuilder out = new StringBuilder();
        for (int start = 0; start + k <= n; start++) {
            out.append(distinctByRecount(a, start, k)).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    /** The number of distinct values in a[start..start+k-1], counted from scratch. */
    static int distinctByRecount(int[] a, int start, int k) {
        Set<Integer> seen = new HashSet<>();
        for (int i = start; i < start + k; i++) {
            seen.add(a[i]);                          // a repeated value is not added twice
        }
        return seen.size();
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O((n − k + 1) · k) expected**, n being the array length and k the window size: the outer loop runs n − k + 1 times and the inner loop k times, each a `HashSet.add` that is O(1) on average, assuming the hash codes spread well. The product is largest near k = n/2: about 10^5 · 10^5 = 10^10 insertions at n = 2 · 10^5. At a rough 10^8 simple operations per second that is minutes, not one second. Measured (JDK 17 on an Apple Silicon Mac, whole program including JVM start-up, wall clock): 2.7 s at n = 2 · 10^5, k = 1,000 (2 · 10^8 insertions), and over 15 minutes without finishing at k = 10^5. That k = 10^5 run was a single run with timeout 900 s, made while three other programs ran at the same time, so it is a rough figure. It is fast only when k is tiny or close to n.

#### Space complexity

**O(n)** for the array, plus **O(k)** expected for one window's set at a time.

#### The bridge to the next approach

> "Two neighbouring windows share k − 1 elements, and I rebuild all of them. Only two things change: a[s − 1] leaves and a[s + k − 1] enters. So I want a structure I can update for one element in and one element out. A set can't handle the 'out' part: if 2 leaves `2 3 2`, I can't remove 2 from the set, because another 2 is still inside. What I need is how *many* copies of each value the window holds. A map from value to count does that, and the number of distinct values is the number of keys whose count is above zero."

### Approach 1: Slide a hash map of counts

#### What I say out loud

> "I keep a `HashMap` from value to the number of its copies in the window. When a[i] enters, its count goes up. When a[i − k] leaves, its count goes down, and if that was its last copy I delete the key. Then the map's size is the number of distinct values, and I print it once the first window is complete, from i = k − 1 on."

#### Intuition

A count per value is enough information to undo a removal: the value is still present exactly when its count is above zero. Deleting a key when its count reaches 0 keeps the invariant "the keys are exactly the values in the window", so the answer is `size()`, with no counting at all.

#### Algorithm

1. `count = new HashMap<>()`.
2. For i from 0 to n − 1:
   1. Increment the count of a[i].
   2. If i ≥ k: let `old = a[i − k]`. If its count is 1, remove the key; otherwise decrement it.
   3. If i ≥ k − 1: append `count.size()`.
3. Print the answers.

#### Why it is correct

**Invariant:** after step 2.2 at index i, the map's keys are exactly the values present in the window a[max(0, i − k + 1)..i], and each key maps to its number of copies there.

- **Entering:** adding one to the count of a[i] (creating it at 1 if absent) adds a[i] to the window and keeps every other count right.
- **Leaving:** a[i − k] is in the map, because it entered at step i − k and has not left since. If its count was 1, this was its last copy, so the value is no longer present and its key goes; otherwise it is still present with one copy fewer.
- **The answer:** from i = k − 1 on, the window holds exactly k elements, and by the invariant the number of keys is the number of different values among them.

The order (add before removing) does not matter for correctness; adding first means a value that leaves and enters at the same step never has its key removed and re-created.

#### Dry run

Example 1: `1 2 3 2 5 2 2 2`, k = 3 (map contents as printed by the code after step 2.2).

| i | Enters | Leaves | Map after | Size | Printed? |
|---|---|---|---|---|---|
| 0 | 1 | none | {1=1} | 1 | no, the window is not full |
| 1 | 2 | none | {1=1, 2=1} | 2 | no |
| 2 | 3 | none | {1=1, 2=1, 3=1} | 3 | `3` |
| 3 | 2 | 1, its last copy: key removed | {2=2, 3=1} | 2 | `2` |
| 4 | 5 | 2, one copy stays | {2=1, 3=1, 5=1} | 3 | `3` |
| 5 | 2 | 3, its last copy | {2=2, 5=1} | 2 | `2` |
| 6 | 2 | 2: the count goes 2 → 3 → 2 | {2=2, 5=1} | 2 | `2` |
| 7 | 2 | 5, its last copy | {2=3} | 1 | `1` |

Prints `3 2 3 2 2 1`.

#### Java code

```java title="Approach 1: slide a hash map of counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        Map<Integer, Integer> count = new HashMap<>(2 * k);  // value -> copies in the window
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            count.merge(a[i], 1, Integer::sum);              // a[i] enters
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                int c = count.get(old);
                if (c == 1) {
                    count.remove(old);                       // its last copy: no longer present
                } else {
                    count.put(old, c - 1);
                }
            }
            if (i >= k - 1) out.append(count.size()).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n) expected**: n iterations, each with at most a `merge`, a `get` and a `put` or `remove`, O(1) on average assuming hash codes spread well. `Integer.hashCode()` is the value itself, so an input could be built whose values crowd a few buckets; current Java `HashMap` implementations (Java 8 onwards) turn a crowded bucket into a balanced tree, which for `Integer` keys keeps an operation around O(log k). That is implementation behaviour, not a guarantee of the API. Measured: 0.08–0.11 s for the whole program at n = 2 · 10^5 (median of 3 runs, JDK 17) (k = 1, 1,000, 10^5 and n; random values up to 10^9 or up to 100).

#### Space complexity

**O(k) expected** beyond the input: at most k keys, each a boxed key, a boxed count and a map node.

#### The bridge to the next approach

> "That's the answer an interviewer usually wants, but its bound is only expected. If I don't want to rely on hashing, the same counting works with any map that supports insert, lookup, delete and size. A `TreeMap` does all four in O(log k) worst case, so the program stays the same and the bound becomes deterministic."

### Approach 2: Slide a sorted map of counts

#### What I say out loud

> "Same algorithm, `TreeMap` instead of `HashMap`. A red-black tree keeps at most k keys, so each operation is O(log k) whatever the values are. I don't need the order of the keys; I'm paying a log factor only for a worst-case guarantee."

#### Intuition

The counting argument of Approach 1 never used hashing: it needs a map from value to count whose size tells how many keys it has. A balanced search tree gives that with a bound that no input can break.

#### Algorithm

The same as Approach 1, with `count = new TreeMap<>()`.

#### Why it is correct

The invariant and the argument of Approach 1 hold word for word: they only rely on the map's get, put, remove and size, which `TreeMap` provides with the same meaning.

#### Dry run

Example 1, same input. The code prints the same states as Approach 1; a `TreeMap` lists its keys in increasing order.

| i | Enters | Leaves | Map after | Size |
|---|---|---|---|---|
| 2 | 3 | none | {1=1, 2=1, 3=1} | 3 |
| 3 | 2 | 1 | {2=2, 3=1} | 2 |
| 4 | 5 | 2 | {2=1, 3=1, 5=1} | 3 |
| 5 | 2 | 3 | {2=2, 5=1} | 2 |
| 6 | 2 | 2 | {2=2, 5=1} | 2 |
| 7 | 2 | 5 | {2=3} | 1 |

Prints `3 2 3 2 2 1`.

#### Java code

```java title="Approach 2: slide a TreeMap of counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.TreeMap;
import java.util.Map;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        Map<Integer, Integer> count = new TreeMap<>();        // value -> copies in the window
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            count.merge(a[i], 1, Integer::sum);              // a[i] enters
            if (i >= k) {                                    // a[i - k] leaves
                int old = a[i - k];
                int c = count.get(old);
                if (c == 1) {
                    count.remove(old);                       // its last copy: no longer present
                } else {
                    count.put(old, c - 1);
                }
            }
            if (i >= k - 1) out.append(count.size()).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log k) in the worst case**: n iterations, each with a constant number of `TreeMap` operations on at most k + 1 keys, O(log k) each (the `TreeMap` documentation guarantees log(n) time for get, put and remove). Measured: 0.10–0.18 s at n = 2 · 10^5, slightly slower than the hash map at this size.

#### Space complexity

**O(k)**: at most k tree nodes, each with a boxed key and count.

#### The bridge to the next approach

> "Both maps exist only because the values go up to 10^9. If the values were 0..m − 1 with m ≤ n, I'd use an `int[]` of counts: no hashing, no tree, no boxing. I can make them so: sort a copy of the array, drop duplicates, and replace each value by its position in that sorted list. That's called coordinate compression. It costs one sort, and the sliding part becomes plain array operations. I'll also keep the number of non-zero counts in a variable, since an array has no `size()`."

### Approach 3: Coordinate compression and a count array (recommended)

#### What I say out loud

> "First I renumber the values: sort a copy, remove duplicates, and binary-search each value to get its rank, between 0 and m − 1, where m is the number of different values. Equal values get equal ranks. Then I slide with an `int[m]` of counts and a variable `distinct`: when a count goes from 0 to 1, `distinct` grows; when it goes from 1 to 0, it shrinks. I print `distinct` for every full window."

#### Intuition

The question only cares whether two values are equal, never how large they are. So any renaming that keeps equal values equal and different values different gives the same answers. Ranks in sorted order are such a renaming (keeping the order too, although this problem doesn't need it), and they are small enough to index an array.

The variable `distinct` replaces `size()`: it changes exactly when a count crosses zero, which is the moment a value appears in or disappears from the window.

#### Algorithm

1. `sorted = copy of a`, sort it, keep the first copy of each value: `sorted[0..m−1]` holds the m different values in increasing order.
2. For each i: `id[i] = binarySearch(sorted, 0, m, a[i])`, the rank of a[i].
3. `count = new int[m]`, `distinct = 0`.
4. For i from 0 to n − 1:
   1. If `count[id[i]]++ == 0`, then `distinct++` (the value was absent).
   2. If i ≥ k and `--count[id[i − k]] == 0`, then `distinct--` (its last copy left).
   3. If i ≥ k − 1, append `distinct`.
5. Print the answers.

#### Why it is correct

- **The renaming is faithful:** after removing duplicates, `sorted[0..m−1]` is strictly increasing, so each value has exactly one position, and binary search finds it because every a[i] is in the list. Two elements get the same rank exactly when their values are equal, so every window has as many different ranks as different values.
- **Invariant:** after step 4.2 at index i, `count[r]` is the number of copies of rank r in the window a[max(0, i − k + 1)..i], and `distinct` is the number of ranks with a non-zero count.
- **Maintaining it:** a count changes by one at a time, so the number of non-zero counts changes only when a count moves between 0 and 1, which is exactly when `distinct` is updated. The rank leaving at step i entered at step i − k, so its count is at least 1 before the decrement and never goes negative.

#### Dry run

Example 1: `1 2 3 2 5 2 2 2`, k = 3. After step 1, `sorted` = [1, 2, 3, 5] (m = 4), so the ranks are `id` = [0, 1, 2, 1, 3, 1, 1, 1]. The counts are indexed by rank: `count[1]` is the number of 2s.

| i | Enters (rank) | Leaves (rank) | count after | distinct | Why it changed |
|---|---|---|---|---|---|
| 0 | 1 (r0) | none | [1, 0, 0, 0] | 1 | count[0] went 0 → 1 |
| 1 | 2 (r1) | none | [1, 1, 0, 0] | 2 | count[1] went 0 → 1 |
| 2 | 3 (r2) | none | [1, 1, 1, 0] | 3 | prints `3` |
| 3 | 2 (r1) | 1 (r0) | [0, 2, 1, 0] | 2 | count[1] 1 → 2: no change; count[0] 1 → 0: −1 |
| 4 | 5 (r3) | 2 (r1) | [0, 1, 1, 1] | 3 | count[3] 0 → 1: +1; count[1] 2 → 1: no change |
| 5 | 2 (r1) | 3 (r2) | [0, 2, 0, 1] | 2 | count[2] 1 → 0: −1 |
| 6 | 2 (r1) | 2 (r1) | [0, 2, 0, 1] | 2 | count[1] 2 → 3 → 2: no change |
| 7 | 2 (r1) | 5 (r3) | [0, 3, 0, 0] | 1 | count[3] 1 → 0: −1 |

Prints `3 2 3 2 2 1`.

#### Java code

```java title="Approach 3: coordinate compression and a count array (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: replace each value by its rank among the distinct values.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;                                           // number of distinct values
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        int[] count = new int[m];                            // rank -> copies in the window
        int distinct = 0;                                    // ranks with count > 0
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (count[id[i]]++ == 0) distinct++;             // a new value enters
            if (i >= k && --count[id[i - k]] == 0) distinct--;   // the last copy leaves
            if (i >= k - 1) out.append(distinct).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n) in the worst case**, n being the array length: sorting the copy is O(n log n) (for `Arrays.sort(int[])` the JDK's implementation note describes a dual-pivot quicksort with O(n log n) performance on all inputs, which describes the implementation, not a contract), removing duplicates is O(n), the n binary searches are O(log m) each, and the slide is O(n) with constant work per index. Measured: 0.10–0.14 s for the whole program at n = 2 · 10^5, the same inputs as above. At this size reading the input costs about as much as the algorithm.

#### Space complexity

**O(n)**: the sorted copy, the rank array and the `int[m]` counts, about 12 bytes per element. No objects are created per element.

## 5. Comparison table

n is the array length, k the window size, m ≤ n the number of different values.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Recount every window | O((n − k + 1) · k) | O((n − k + 1) · k) for chained buckets; over 15 minutes without finishing at n = 2 · 10^5, k = 10^5 | O(k) |
| 1. Hash map of counts | O(n) | O(n · k) for chained buckets; about O(n log k) with current Java tree buckets (not an API guarantee) | O(k), boxed |
| 2. TreeMap of counts | O(n log k) | O(n log k) | O(k), boxed |
| 3. Compression + count array | O(n log n) | O(n log n) (the sort) | O(n) `int` arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Recount | Nothing to get wrong | Quadratic in the worst case | As the baseline and the test reference |
| 1. Hash map | One pass, the shortest code, works on a stream | Expected bound only; boxing | The usual interview answer, and when values arrive one at a time |
| 2. TreeMap | Deterministic, same code as the hash map | A log factor and boxing for an ordering the problem doesn't use | When you want a guarantee and the values can't be read in advance |
| 3. Compression | Deterministic, primitive arrays, the fastest slide | Needs all values up front for the sort | The CSES submission, and whenever the input is known in advance |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. Its bound does not depend on hashing, it uses only `int` arrays, and its slide is the clearest form of the idea: a count per value and a number that changes when a count crosses zero.

**In an interview,** Approach 1 is often the answer the interviewer expects first and it is fine, provided you say "O(n) expected" and what it assumes. Then mention the renaming as the way to get a deterministic bound and drop the boxing. On this problem all three are fast at n = 2 · 10^5 (measured 0.08–0.18 s each, whole program), so the choice is about guarantees and habits rather than about passing.

**Is it optimal?** Any correct program must read every value, since any one of them can change an answer: an Ω(n) worst-case lower bound, which the hash map meets in expectation. For algorithms that only compare values, the case k = n asks whether n values are all different, and the well-known lower bound for that question in the comparison (algebraic decision-tree) model is Ω(n log n), so the sort in Approach 3 cannot be avoided by comparisons alone. Stop here: the remaining cost is reading 2 · 10^5 numbers.

## 7. Interview script: code it and test it

### What I say while coding

> "Renaming first: sort a copy, keep one of each value, then `Arrays.binarySearch(sorted, 0, m, a[i])`. The range 0..m matters: after removing duplicates in place, the tail of the array beyond m is leftovers and not sorted."

> "In the loop I add before I remove. `count[id[i]]++ == 0` reads the old count, so it's true exactly when the value was absent."

> "The removal only starts at i = k, and printing starts at i = k − 1, when the first window is complete. That gives n − k + 1 answers."

> "Everything goes into one `StringBuilder`, printed once."

### Testing out loud

**Example 1** is the dry run above: `3 2 3 2 2 1`.

**Example 2, k = n (`5 5` / `4 4 9 4 1`):** ranks [1, 1, 2, 1, 0]; nothing ever leaves; `distinct` goes 1, 1, 2, 2, 3 and only the last is printed: `3`.

**k = 1 (`5 1` / `4 4 9 4 1`):** at i = 1 the 4 enters (count 1 → 2) and the previous 4 leaves (2 → 1): `distinct` stays 1. At i = 2 the 9 enters (+1) and the 4 leaves (1 → 0, −1): still 1. Output `1 1 1 1 1`.

**n = 1 (`1 1` / `7`):** one rank, `distinct` becomes 1, printed at i = 0: `1`.

**A value leaving as a copy enters (`4 2` / `5 7 5 7`):** at i = 2 the 5 enters (1 → 2) before the old 5 leaves (2 → 1), so `distinct` stays 2. Output `2 2 2`.

**Largest values (`4 2` / `1000000000 1 1000000000 1000000000`):** ranks [1, 0, 1, 1]; output `2 2 1`. The values are never used as indices, only their ranks.

**All equal / all different:** every answer is 1, or every answer is k; the tests for this page check both at n = 2 · 10^5.

**Official tests:** every program on this page prints the official output on the one official CSES test stored with this site (n = 100, k = 10), on a real JVM. That test is small, so the tests for this page add n = 2 · 10^5 inputs: k = 1, k = 50, k = n/2 and k = n, all-equal and all-different arrays, and random values, plus 2,000 random small inputs checked against a recount.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Window count n − k + 1, repeated values count once, value range, output on one line |
| Ladder | 3 min | Recount → hash map of counts → TreeMap → renaming plus count array, with costs |
| Choose | 1 min | Expected versus guaranteed; pick and say why |
| Code | 5 min | Renaming, the slide, the output |
| Test | 4 min | The example, k = 1, k = n, a value leaving while a copy enters |

If stuck, write two neighbouring windows one above the other and circle what changed: one element on each side. Then ask what you need to know about the element that leaves to decide whether the answer drops.

## 9. Interviewer challenges

### About the counting

#### Why not keep a set of the values in the window?

**What they are testing:** whether you see why a set cannot handle removals.

**How to reason:** take a window with a repeated value and remove one copy.

**What I say:** "A set forgets how many copies there are. In `2 3 2 5` with k = 3, when the first 2 leaves, the window `3 2 5` still contains a 2, but removing 2 from the set loses it: the program prints `2 2` instead of `2 3`, and `3 2 2 2 1 1` on Example 1 (both verified). Counts remember multiplicity, and a value is present exactly when its count is positive."

**Nuance:** a set does work if the problem guarantees the values in a window are all different, or if you only add and never remove, as in a growing prefix.

#### Your loop adds and removes in the same step. Does the order matter?

**What they are testing:** care with the boundary between windows.

**How to reason:** the case where the leaving and entering values are equal.

**What I say:** "Either order gives the same counts at the end of the step. With add first, a value that leaves and enters together goes 2 → 3 → 2 or 1 → 2 → 1, and `distinct` doesn't move. With remove first it goes 1 → 0 → 1 and `distinct` drops and comes back. Both end right, and I only print after both updates. What would be wrong is printing between them."

**Nuance:** the remove-first order briefly leaves a window of k − 1 elements, which matters for problems where a structure must never be empty, such as asking for a minimum.

### About the renaming

#### Why sort to rename? A hash map from value to rank would be O(n).

**What they are testing:** whether you know what each step costs and what it buys.

**How to reason:** what the renaming must guarantee, and what a hash map would reintroduce.

**What I say:** "A hash map that gives each new value the next free number is a valid renaming here, because this problem only needs equality, not order. It's O(n) expected, but it brings back the hashing assumption and the boxing that the sort removes. Sorting gives O(n log n) with no assumption, and the ranks are in value order, which the same template needs for Sliding Window Mode, where the smallest value wins ties."

**Nuance:** for n = 2 · 10^5 the sort is a few milliseconds; the input reading dominates.

#### Why `Arrays.binarySearch(sorted, 0, m, a[i])` and not `Arrays.binarySearch(sorted, a[i])`?

**What they are testing:** attention to the in-place deduplication.

**How to reason:** what is in `sorted` after position m.

**What I say:** "Deduplicating in place leaves the first m positions as the distinct values and the rest as old leftovers, which are not sorted relative to them. Binary search requires a sorted range, so I restrict it to 0..m. Searching the whole array works on Example 1, which makes the bug easy to miss, but on the official test (n = 100, values 1 to 10) it returns a position beyond m and the program throws `ArrayIndexOutOfBoundsException` (verified)."

**Nuance:** an alternative is `Arrays.copyOf(sorted, m)` after deduplication, at the cost of one more array.

## 10. Follow-up questions the interviewer might ask

**"Answer arbitrary ranges [l, r] instead of fixed-size windows."**
The windows no longer move by one, so the slide doesn't apply. Offline: sort the queries by r and keep, in a Fenwick tree, a 1 at the last occurrence of each value: O((n + q) log n). That is [[cses-distinct-values-queries|Distinct Values Queries]].

**"Count all subarrays with at most k distinct values."**
A variable-size window: for each right end, move the left end until the window has at most k values, using the same counts and `distinct` variable; add the window length. O(n) after renaming: [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]].

**"The values arrive one at a time and you must print each answer as soon as its window is complete."**
Approach 1 or 2: they need no look-ahead. The renaming needs all values first. Keep the last k values in a circular buffer to know which one leaves. O(1) expected per value with the hash map.

**"Values are between 1 and n."**
No renaming needed: an `int[n + 1]` of counts indexed by value. O(n) deterministic.

**"Also report the most frequent value of each window."**
Counts alone don't give the maximum count after a removal. That needs a structure ordered by count: [[cses-sliding-window-mode|Sliding Window Mode]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting the window length instead of the values.** Repeated values count once.
- **Removing a value from a set when one copy leaves.** Another copy may still be in the window (section 9).
- **Calling the hash map "O(n)" without "expected".** Its bound assumes well-spread hash codes.

### Implementation mistakes

> [!MISTAKE] Keeping keys whose count dropped to zero
> Writing `count.put(old, c - 1)` without removing the key at 0 makes `count.size()` include values that left. On Example 1 the program then prints `3 3 4 4 4 4` instead of `3 2 3 2 2 1`, and on `4 2` / `1 1 2 2` it prints `1 2 2` instead of `1 2 1` (both verified).

- **Decrementing `distinct` every time an element leaves.** It must drop only when a count reaches 0. Written as `--count[...]; distinct--;`, Example 1 prints `3 2 2 1 0 -1` (verified).
- **Printing before the first window is full, or from i = k instead of k − 1.** Either gives the wrong number of answers; there must be n − k + 1.
- **An array of counts indexed by the raw value.** Values go to 10^9: `new int[1_000_000_001]` is 4 GB.
- **Reading with `Scanner` or printing each answer with `System.out.println`.** Both are much slower per item at 2 · 10^5 items than a `BufferedReader` and one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** a fixed-size sliding window with a frequency table. Each move changes one element in and one element out, so keep counts and a summary that changes only when a count crosses a threshold (here, zero). When the values are too large to index, rename them to ranks first (coordinate compression).

**Signals in the problem statement:**

- "Each window of k elements, from left to right": a fixed-size slide.
- A property of the multiset of the window (how many different values, the most frequent one, the smallest missing one), not of the order inside it.
- Values far larger than n: rename before using an array.

**Related problems in this list:**

- [[cses-sliding-window-mode|Sliding Window Mode]]: the same counts, but the summary is the largest count, which can fall when an element leaves.
- [[cses-sliding-window-mex|Sliding Window Mex]]: the same counts, and the summary is the smallest value whose count is 0.
- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: a variable-size window kept free of repeats.
- [[cses-distinct-values-queries|Distinct Values Queries]]: distinct counts for arbitrary ranges, solved offline.
- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: a variable window with a count per character.

**Takeaway:** in a sliding window, a value is present exactly when its count is positive. Keep counts, update one element in and one out, and maintain the answer at the moments a count crosses zero.

## 13. 60-second revision card

**Key insight:** neighbouring windows differ by one element on each side. A count per value tells, when an element leaves, whether its value is still in the window. Rename values to ranks so the counts fit in an `int[]`.

**Invariant:** `count[r]` is the number of copies of rank r in the window, and `distinct` is the number of ranks with a non-zero count.

**Complexity:** O(n log n) time for the renaming sort, O(n) for the slide, O(n) space. The hash map version is O(n) expected.

**Code skeleton:**

```java title="Sliding Window Distinct Values, renaming and counts"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), k = nextInt();
        int[] a = new int[n];
        for (int i = 0; i < n; i++) a[i] = nextInt();

        // Coordinate compression: replace each value by its rank among the distinct values.
        int[] sorted = a.clone();
        Arrays.sort(sorted);
        int m = 0;                                           // number of distinct values
        for (int i = 0; i < n; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[m++] = sorted[i];
        }
        int[] id = new int[n];
        for (int i = 0; i < n; i++) id[i] = Arrays.binarySearch(sorted, 0, m, a[i]);

        int[] count = new int[m];                            // rank -> copies in the window
        int distinct = 0;                                    // ranks with count > 0
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < n; i++) {
            if (count[id[i]]++ == 0) distinct++;             // a new value enters
            if (i >= k && --count[id[i - k]] == 0) distinct--;   // the last copy leaves
            if (i >= k - 1) out.append(distinct).append(' ');
        }
        System.out.println(out.toString().trim());
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- `distinct` changes only when a count crosses zero, not on every move.
- Binary search the deduplicated range 0..m only.
- n − k + 1 answers: print from i = k − 1, remove from i = k.

**What to say in one breath:** "Each move adds one element and removes one. I keep a count per value: a value is in the window exactly when its count is positive, so the number of distinct values changes only when a count goes 0 → 1 or 1 → 0. Values go to 10^9, so I rename them to ranks with one sort, and the slide is O(n) with an `int` array: O(n log n) overall, deterministic. A hash map of counts gives O(n) expected."
