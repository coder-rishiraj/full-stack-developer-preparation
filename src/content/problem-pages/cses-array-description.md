---
problemId: cses-array-description
title: Array Description
source: cses
sourceUrl: https://cses.fi/problemset/task/1746
difficulty: medium
patterns: [dp, counting, memoization, space-optimization]
relatedLessons: [a11-1d-dp, a11-2d-dp, a11-memoization, a11-tabulation, a11-state-machine-dp]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

There is an array with n numbers, each between 1 and m. Two neighbours in the array differ by at most 1. You get a description of this array: some numbers are known, and a 0 stands for a number that is not known. Count the arrays that fit the description, and print the count modulo 10^9 + 7.

**Example 1** (the CSES example)

- Input: `3 5` and `2 0 2`
- Output: `3`
- Why: the hidden number can be 1, 2 or 3. A 4 would differ from its neighbours by 2.

**Example 2** (an extra example)

- Input: `4 3` and `0 2 0 3`
- Output: `6`
- Why: the first number can be 1, 2 or 3, since all of these are next to 2. The third one must be close to 2 and to 3, so it is 2 or 3. 3 · 2 = 6.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5.
- 1 ≤ m ≤ 100.
- 0 ≤ x_i ≤ m.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The two limits are very different: n is large and m is small. That is a hint about what you can afford.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve `4 3` with `0 2 0 3` by hand. Then replace the 3 at the end by a 0 and solve it again.
3. Suppose the first i places are filled. What do you need to know about them to fill the next one?
4. Write a solution whose work is proportional to n · m.
5. Test it with n = 1, with m = 1, and with a description that is impossible.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If the number at some place is 4, what can the number before it be? Does it matter what stands two places before?

> [!HINT] Hint 2: the kind of tool you need
> One count per place is not enough, because the next number depends on the last value. Keep one count for each possible value of the last number. For every new place, compute a new row of such counts from the old row.

> [!HINT] Hint 3: almost the whole plan
> Make a row with m entries: in how many ways can the places so far be filled so that the last number is v? For the first place each allowed value has one way. For every later place, an allowed value v gets the sum of the old entries for v − 1, v and v + 1. If the place is known, all other values get 0. The answer is the sum of the last row.

**Check yourself before revealing the walkthrough**

- [ ] `2 0 2` with m = 5 gives 3
- [ ] `0 2 0 3` with m = 3 gives 6
- [ ] `1 3` with m = 3 gives 0
- [ ] A single 0 with m = 5 gives 5
- [ ] n = 100,000 and m = 100 finish within a second

## 3. Interview script: understand the problem (≈3 min)

**Me:** I fill in the zeros so that neighbours differ by at most 1. May two neighbours be equal?

**Interviewer:** Yes. A difference of 0 is fine.

**Me:** So after a 4 there can be a 3, a 4 or a 5. If m is 4, there is no 5. And 0 is never a real value?

**Interviewer:** Right. The real values go from 1 to m. 0 only means "unknown".

**Me:** Can the description contradict itself, for example a 1 directly next to a 3?

**Interviewer:** That can happen. What would you print?

**Me:** 0, because no array fits. The statement doesn't promise that there is one. Let me do `0 2 0 3` with m = 3.

```text
place         1     2     3     4
given         0     2     0     3

possible     1 2 3  2    2 3    3        place 3 = 1 can't be before a 3
choices       3     1     2     1        3 * 1 * 2 * 1 = 6
```

**Me:** Here I could multiply the choices, because the known numbers separate the unknown ones. With two or more zeros in a row that doesn't work. After a 1 there are two choices, and after a 2 there are three. So I have to look at each last value separately.

**Interviewer:** And the limits?

**Me:** n is up to 100,000, m only up to 100. A table with one entry for every place and value has 10 million entries. That's possible in one second.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | Up to 100,000 unknown numbers: trying all fillings is impossible. A recursion that goes one place deeper with each call is dangerous. |
| 1 ≤ m ≤ 100 | One count per value is cheap. n · m is 10^7. |
| 0 ≤ x_i ≤ m, 0 is unknown | A known value never lies outside the range. |
| Neighbours differ by at most 1 | Each value has at most three possible predecessors. |
| Result modulo 10^9 + 7 | I reduce after each sum of three. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal neighbours are allowed | v itself is one of the predecessors of v. |
| The description may be contradictory | The answer can be 0, and the program needs no special case for it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Two arrays are different if they differ in at least one place | This is the usual meaning, and the example agrees. |
| A single number has no neighbours, so any value from 1 to m is fine | It decides the answer for n = 1. |

### Edge cases I will keep in mind

- One known number: `1 5` with `3`, answer 1.
- One unknown number: `1 5` with `0`, answer m.
- Only one possible value: `3 1` with `0 0 0`, answer 1.
- Neighbours that contradict each other: `2 3` with `1 3`, answer 0.
- Known numbers that are too far apart for the gap between them: `3 5` with `2 0 5`, answer 0.
- The largest input: 100,000 zeros with m = 100.

## 4. Think out loud: from first idea to best solution

> "I fill the array from left to right. The next number depends only on the last one. So the small question has two parts: which place, and which value. As a recursion this repeats a lot of work. I store the results, then I turn it into a table with n rows and m columns. And since each row needs only the row before it, two rows are enough."

This is the same way of thinking as in [[cses-dice-combinations|Dice Combinations]], where the words **state**, **memoization** and **table** are explained. The new thing here is the state: one number is not enough.

### Approach 1: Fill the places one after another (too slow)

#### What I say out loud

> "`fill(i, v)` is the number of ways to fill the places from i to the end, if place i gets the value v. If v doesn't exist, or the description says something else for this place, that's 0. At the last place it's 1. Otherwise the next place gets v − 1, v or v + 1, and I add up the three results. The first place can have any value from 1 to m."

#### Intuition

This is Example 2. A box shows the place and its value. I left out the calls that return 0 at once, because the value doesn't exist or contradicts the description.

```mermaid title="Filling 0 2 0 3 with m = 3"
flowchart TD
    S["start"] --> A["place 1 = 1"]
    S --> B["place 1 = 2"]
    S --> C["place 1 = 3"]
    A --> D["place 2 = 2: 2 ways"]
    B --> E["place 2 = 2: 2 ways, again"]
    C --> F["place 2 = 2: 2 ways, again"]
    D --> G["place 3 = 1: 0 ways"]
    D --> H["place 3 = 2: 1 way"]
    D --> I["place 3 = 3: 1 way"]
    H --> J["place 4 = 3: done"]
    I --> K["place 4 = 3: done"]
```

Notice that the question "place 2 is 2, how many ways for the rest?" comes up three times. What stood at place 1 has no influence on the rest any more. I drew the part below it only once, but the program goes through it three times.

#### Algorithm

1. `fill(i, v)`: return 0 if v is smaller than 1 or larger than m.
2. Return 0 if place i is known and is not v.
3. Return 1 if i is the last place.
4. Return `fill(i + 1, v − 1) + fill(i + 1, v) + fill(i + 1, v + 1)`, modulo 10^9 + 7.
5. The answer is the sum of `fill(0, v)` for v = 1 to m.

#### Why it is correct

- **Every fitting array is counted once:** it has exactly one value at each place. So there is exactly one path of calls that chooses these values.
- **Nothing else is counted:** each call checks the range and the description, and the next value differs by at most 1.
- **The last place gives 1:** nothing is left to choose, and the array is complete. That is one finished array.

#### Dry run

Example 2. The table shows the three calls for the first place.

| First value | Next values tried | What remains | Result | Calls | Sum so far |
|---|---|---|---|---|---|
| 1 | 0, 1, 2 | only 2 fits the description | 2 | 16 | 2 |
| 2 | 1, 2, 3 | only 2 fits | 2 | 16 | 4 |
| 3 | 2, 3, 4 | only 2 fits | 2 | 16 | 6 |

It prints `6`, after 48 calls. Each time, the same 2 comes from place 3: the value 1 gives 0 ways, 2 gives 1, and 3 gives 1.

#### Java code

```java title="Approach 1: fill the places one after another (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();

        int total = 0;
        for (int v = 1; v <= m; v++) total = (total + fill(x, m, 0, v)) % MOD;
        System.out.println(total);
    }

    /** In how many ways can the places i, i + 1, ... be filled if place i gets the value v? */
    static int fill(int[] x, int m, int i, int v) {
        if (v < 1 || v > m) return 0;                    // no such value
        if (x[i] != 0 && x[i] != v) return 0;            // the description says something else
        if (i == x.length - 1) return 1;                 // the array is complete
        int ways = 0;
        for (int w = v - 1; w <= v + 1; w++) ways = (ways + fill(x, m, i + 1, w)) % MOD;
        return ways;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(m · 3^n) in the worst case.** Each call makes up to three more. For ten zeros with m = 100, I counted 2,872,450 calls. For 15 zeros it was 690,773,290. Each further zero makes the work about three times as large.

#### Space complexity

**O(n)** for the array and the call stack, which goes one place deeper with each call.

#### The bridge to the next approach

> "In the picture, the same box comes up three times. How many different boxes are there at all? One for each place and each value: at most n · m, so 10 million in the largest case. The number of paths grows like 3^n, but the number of questions doesn't. So I store the answer for each pair of place and value."

### Approach 2: Remember each pair of place and value (too deep for this n)

#### What I say out loud

> "The recursion stays. I add an array `memo[i][v]`, filled with −1 for 'unknown'. 0 can't be the sign, because 0 ways is a real answer here, and a common one."

#### Intuition

What belongs into the **state**? Everything about the past that the future depends on, and nothing more. The place alone is not enough: after a 1 there are fewer choices than after a 2. The place and the last value are enough: all rules for the future use only these two. This is **[[a11-memoization|memoization]]** with two indices.

#### Algorithm

1. Fill `memo` with −1.
2. `remember(i, v)`: the three quick answers are the same as before.
3. If `memo[i][v]` is not −1, return it.
4. Otherwise add up the three results, store the sum and return it.

#### Why it is correct

`fill(i, v)` depends only on i, v and the input. So all calls with the same pair have the same result. A result is stored after its three calls have returned, so it is complete.

#### Dry run

Example 2. These are all pairs that are stored, in this order. The last place is never stored, because it is answered at once.

| Moment | Pair | Three results | Stored or read |
|---|---|---|---|
| 1 | place 3, value 1 | 0 + 0 + 0 | 0 stored |
| 2 | place 3, value 2 | 0 + 0 + 1 | 1 stored |
| 3 | place 3, value 3 | 0 + 1 + 0 | 1 stored |
| 4 | place 2, value 2 | 0 + 1 + 1 | 2 stored |
| 5 | place 1, value 1 | 0 + 0 + 2 | 2 stored |
| 6 | place 1, value 2 | 0 + 2 + 0, the 2 is **read** | 2 stored |
| 7 | place 1, value 3 | 2 + 0 + 0, the 2 is **read** | 2 stored |

2 + 2 + 2 = 6. It prints `6`, after 24 calls instead of 48.

#### Java code

```java title="Approach 2: remember each pair of place and value (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;    static final int MOD = 1_000_000_007;
    static final int UNKNOWN = -1;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] x = new int[n];
        for (int i = 0; i < n; i++) x[i] = nextInt();
        int[][] memo = new int[n][m + 1];
        for (int[] row : memo) Arrays.fill(row, UNKNOWN);

        int total = 0;
        for (int v = 1; v <= m; v++) total = (total + remember(x, m, 0, v, memo)) % MOD;
        System.out.println(total);
    }

    /** In how many ways can the places i, i + 1, ... be filled if place i gets the value v? */
    static int remember(int[] x, int m, int i, int v, int[][] memo) {
        if (v < 1 || v > m) return 0;
        if (x[i] != 0 && x[i] != v) return 0;
        if (i == x.length - 1) return 1;
        if (memo[i][v] != UNKNOWN) return memo[i][v];    // asked before
        int ways = 0;
        for (int w = v - 1; w <= v + 1; w++) ways = (ways + remember(x, m, i + 1, w, memo)) % MOD;
        memo[i][v] = ways;
        return ways;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m).** Each pair is computed at most once, with three calls. For ten zeros with m = 100, I counted 2,800 calls instead of 2,872,450.

#### Space complexity

**O(n · m)** for `memo`, up to 10^7 `int` values or about 40 MB. And **O(n) for the call stack**. This is the real problem. With JDK 17 and default settings on my computer, 10,000 zeros worked with m = 100, and 15,000 ended with a `StackOverflowError`. The exact limit depends on the JVM. The input can have 100,000 places.

#### The bridge to the next approach

> "The number of steps is fine, but the depth isn't. A loop has no depth. I go through the places from left to right, and for that I turn the question around. Not 'how many ways are there for the rest?', but 'how many ways are there for the beginning, up to this place?'. Then each row needs only the row before it, which is already there."

### Approach 3: A table with a row for each place

#### What I say out loud

> "`ways[i][v]` is the number of ways to fill the places 0 to i so that place i has the value v. In the first row, every allowed value has one way. Later, v can come after v − 1, v or v + 1, so I add three entries of the row above. If the description forbids v at this place, the entry stays 0. The answer is the sum of the last row."

#### Intuition

This is Example 2 as a table. The columns 0 and m + 1 don't belong to real values. They always hold 0.

```text
value             (0)    1     2     3    (4)
place 1, free      0     1     1     1     0
                          \    |    /
place 2, is 2      0     0     3     0     0
                          /    |    \
place 3, free      0     3     3     3     0
                                \   |
place 4, is 3      0     0     0     6     0       answer 6
```

Notice how a known place closes all columns but one, and how the next free place opens them again. The last entry adds 3 + 3 + 0. The 0 comes from the extra column 4. Without such a column, I would need an `if` for each border.

#### Algorithm

1. Make a table with n rows and m + 2 columns, all 0.
2. For each place i and each value v from 1 to m: if the place is known and is not v, leave the 0.
3. Otherwise: in the first row, write 1. In the other rows, write `ways[i − 1][v − 1] + ways[i − 1][v] + ways[i − 1][v + 1]`, modulo 10^9 + 7.
4. Print the sum of the last row, modulo 10^9 + 7.

#### Why it is correct

**Invariant:** when row i is finished, `ways[i][v]` is the number of ways to fill the places up to i that fit the description and end with v.

- **First row:** there is one way to fill one place with v, if v is allowed there.
- **Later rows:** take a filling that ends with v. Without its last number, it is a filling of the places before, and it ends with v − 1, v or v + 1. The other way round, each such filling can be continued with v. The three groups don't overlap, since they have different values at place i − 1. So the counts are added.
- **Forbidden values:** no filling may end with them, so 0 is right.
- **The answer:** each complete array ends with exactly one value. So the sum of the last row counts each array once.

#### Dry run

Example 2.

| Place | Given | `v = 1` | `v = 2` | `v = 3` | Comment |
|---|---|---|---|---|---|
| 1 | 0 | 1 | 1 | 1 | first row, everything is allowed |
| 2 | 2 | 0 | 1 + 1 + 1 = 3 | 0 | only 2 is allowed |
| 3 | 0 | 0 + 0 + 3 = 3 | 0 + 3 + 0 = 3 | 3 + 0 + 0 = 3 | all of them come from the 2 |
| 4 | 3 | 0 | 0 | 3 + 3 + 0 = 6 | only 3 is allowed |

The sum of the last row is 6. It prints `6`.

#### Java code

```java title="Approach 3: a table with a row for each place"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[][] ways = new int[n][m + 2];                // columns 0 and m + 1 always stay 0
        for (int i = 0; i < n; i++) {
            int known = nextInt();
            for (int v = 1; v <= m; v++) {
                if (known != 0 && known != v) continue;  // not allowed here: stays 0
                if (i == 0) {
                    ways[i][v] = 1;
                } else {
                    long sum = (long) ways[i - 1][v - 1] + ways[i - 1][v] + ways[i - 1][v + 1];
                    ways[i][v] = (int) (sum % MOD);
                }
            }
        }
        int total = 0;
        for (int v = 1; v <= m; v++) total = (total + ways[n - 1][v]) % MOD;
        System.out.println(total);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m).** The two loops visit each entry once, with three additions. That is 10^7 entries in the largest case. At a rough 10^8 simple steps per second, this stays below the limit.

#### Space complexity

**O(n · m)**: 100,000 rows with 102 `int` values are about 41 MB, plus a small overhead for each row. 512 MB are allowed, so this would pass.

#### The bridge to the next approach

> "Row i reads only row i − 1. All older rows are never read again. So I can throw them away. I need the row before and the row I'm writing."

### Approach 4: Only two rows (recommended)

#### What I say out loud

> "`before` holds the counts for the previous place, `now` the counts for this one. For each place, I make a new row of zeros, fill in the allowed values, and then `now` becomes `before`. I don't even have to store the input. I read a number, handle its place, and forget it."

#### Intuition

```text
after place 2:    before =  0  [ 0  3  0 ]  0

place 3, free:    now    =  0  [ 3  3  3 ]  0    each reads 3 of before

then              before =  0  [ 3  3  3 ]  0        the old row is gone
```

Why not write into one single row? For v = 2, I need the old value for v = 1. If I had already written the new value there, it would be lost. The two rows keep "old" and "new" apart.

#### Algorithm

1. `before` = m + 2 zeros.
2. For each place i: read the given number. `now` = m + 2 zeros. For each allowed v: `now[v]` = 1 if i = 0, otherwise the sum of `before[v − 1]`, `before[v]` and `before[v + 1]`, modulo 10^9 + 7.
3. Set `before = now`.
4. Print the sum of `before`, modulo 10^9 + 7.

#### Why it is correct

**Invariant:** at the start of the round for place i > 0, `before` is row i − 1 of the table in Approach 3. The round computes row i with the same rule, and only then replaces `before`. So after the last round, `before` is the last row.

The new array in each round matters. The entries of forbidden values are not written at all. They are 0 because the array is fresh.

**The 25-second version to say to the interviewer:**

> "For each place, I keep one count per value: the number of ways to fill the array up to here so that it ends with this value. The value before v can only be v − 1, v or v + 1, so the new count is the sum of three old ones. If the place is known, all other values get 0. The answer is the sum of the last row. That's n times m, ten million steps, and only two rows of memory."

#### Dry run

Example 2. The rows are shown without the two extra columns.

| Place | Given | `before` | `now` |
|---|---|---|---|
| 1 | 0 | `0 0 0`, not used | `1 1 1` |
| 2 | 2 | `1 1 1` | `0 3 0` |
| 3 | 0 | `0 3 0` | `3 3 3` |
| 4 | 3 | `3 3 3` | `0 0 6` |

The sum of the last row is 6. It prints `6`.

#### Java code

```java title="Approach 4: only two rows (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;
    static final int MOD = 1_000_000_007;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt();
        int[] before = new int[m + 2];                   // the row for the previous place
        for (int i = 0; i < n; i++) {
            int known = nextInt();
            int[] now = new int[m + 2];                  // all 0; columns 0 and m + 1 stay 0
            for (int v = 1; v <= m; v++) {
                if (known != 0 && known != v) continue;  // not allowed here: stays 0
                long sum = (long) before[v - 1] + before[v] + before[v + 1];
                now[v] = i == 0 ? 1 : (int) (sum % MOD);
            }
            before = now;
        }
        int total = 0;
        for (int v = 1; v <= m; v++) total = (total + before[v]) % MOD;
        System.out.println(total);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n · m)**, the same 10^7 steps as in Approach 3. If a place is known, the inner loop still goes through all m values, but does the addition for one of them only.

#### Space complexity

**O(m)** at any moment: two rows with at most 102 numbers. The program makes a new small array for each place, and Java's garbage collector removes the old ones. If you want to avoid that, use two arrays, swap them, and fill the new one with zeros first.

## 5. Comparison table

n = the length of the array, m = the largest value. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Fill the places one after another | exponential in the number of zeros | O(m · 3^n) | O(n) with the call stack |
| 2. Remember each pair | O(n · m) | O(n · m) | O(n · m), and calls n deep |
| 3. A table with n rows | O(n · m) | O(n · m) | O(n · m) |
| 4. Two rows | O(n · m) | O(n · m) | O(m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Fill the places | The rules of the problem, one line each | Hopeless from about 15 zeros in a row | To explain the idea, and as a test reference |
| 2. Remember each pair | Shows which facts the state needs | Overflows the call stack for large n | If n is a few thousand |
| 3. Table with n rows | Every step can be printed and checked | 41 MB for the largest input | If a filling must be found from the table |
| 4. Two rows | Small memory, reads the input as it comes | The old rows are gone | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain it with the table of Approach 3, since the rule is the same. If two rows make you nervous, write the full table first. It also fits the limits.

**Is it optimal?** For these limits it is all you need: 10^7 steps. In special cases one can do better, for example for very long runs of zeros with a small m. See the follow-up with n = 10^18.

**When another one is better in practice:** Approach 3, if you must print one of the arrays.

**Where to stop:** at two rows. One row with a helper variable saves 100 more numbers, and invites mistakes.

## 7. Interview script: code it and test it

### What I say while coding

> "The row has m + 2 places. The values are 1 to m, and the places 0 and m + 1 stay 0. So `before[v - 1]` and `before[v + 1]` always exist."

> "If the place is known and isn't v, I skip it. The new row is full of zeros, so this value has 0 ways."

> "The first place has no predecessor. So each allowed value has one way."

> "Three numbers below 10^9 + 7 can add up to about 3 · 10^9. That's too much for an `int`, so the sum is a `long`."

> "At the end I add up the row. It doesn't matter which value the last place has."

### Testing out loud

**A normal case, `2 0 2` with m = 5:** the rows are 0 1 0 0 0, then 1 1 1 0 0, then 0 3 0 0 0. It prints `3`. Correct.

**One known number, `3` with m = 5:** the row is 0 0 1 0 0. It prints `1`. Correct.

**One unknown number, `0` with m = 5:** the row is 1 1 1 1 1. It prints `5`. Correct.

**Only one possible value, `0 0 0` with m = 1:** the row has the places 0, 1 and 2. Each time, the 1 in the middle gets 0 + 1 + 0. It prints `1`. Correct.

**A contradiction, `1 3` with m = 3:** the first row is 1 0 0. The 3 can come after 2, 3 or 4, and these are all 0. It prints `0`. Correct.

**A gap that is too short, `2 0 5` with m = 5:** after the zero, the row is 1 1 1 0 0. The 5 needs a 4 or a 5 before it, and both are 0. It prints `0`. Correct.

**The largest input, 100,000 zeros with m = 100:** it prints `879725732`. A second program in my tests, which fills the table from the last place to the first, gives the same number.

**Official tests:** all approaches pass the 12 CSES tests that are stored with this site. They are small, with n ≤ 10.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Equal neighbours, 0 means unknown, contradictions |
| By hand | 4 min | `0 2 0 3`, and why multiplying is not enough |
| State | 7 min | Place and last value, three predecessors |
| Table | 6 min | First row, known places, answer as a sum |
| Code | 7 min | Two rows, border columns |
| Test | 5 min | n = 1, m = 1, contradiction |
| Challenges and follow-ups | 10 min | Overflow, other rules, very large n |
| Reserve | 3 min | |

**Where the time should go:** into the sentence "ways to fill the places so far, ending with v". The special rules for known places and for the borders are then small.

**If you get stuck:**

1. If you try to multiply choices and it doesn't work out, take two zeros in a row and list all pairs. The number of second values depends on the first one.
2. If the borders confuse you, write the row for m = 3 with a 0 on each side.
3. If known numbers seem to need many cases, first solve the problem with only zeros. Then add one line that keeps forbidden values at 0.

## 9. Interviewer challenges

### About the state

#### Why isn't one number per place enough, as in Dice Combinations?

**What they are testing:** whether you can say what a state must contain.

**How to reason:** find two beginnings of the same length that can be continued in a different number of ways.

**What I say:** "Because the last value decides what may follow. With m = 3, after a 1 there are two possible next values, and after a 2 there are three. If I only know 'there are 7 ways to fill the first three places', I can't tell how many ways there are for four. I need to know how many of the 7 end with 1, with 2 and with 3."

**Nuance:** more than the last value is not needed either. The rule talks only about direct neighbours. If it talked about the last two numbers, the state would need both of them.

#### What does your program do with a known number that can't be reached?

**What they are testing:** whether impossible inputs work by design.

**How to reason:** follow the zeros through the rows.

**What I say:** "Its entry becomes the sum of three zeros, so 0. All other entries of this row are 0 as well. From then on every row is 0, and so is the answer. I don't need a special check."

**Nuance:** this works only because a known place still uses the sum. If I wrote a 1 for each known number, `1 3` would give 1 instead of 0.

### About the code

#### Is `long` really necessary, if you reduce every sum?

**What they are testing:** whether you check the size before the reduction, not after it.

**How to reason:** how large can three reduced numbers be together?

**What I say:** "Up to 3 · (10^9 + 6), and an `int` ends at about 2.1 · 10^9. I tried it with only zeros and m = 100. Up to 20 places the result was right. For 21 places, the program with `int` printed 942859406 instead of 532793935. Small tests don't show it."

**Nuance:** two additions with a remainder after each one would also work with `int`. In the last loop, only two reduced numbers are added at a time, so `int` is fine there.

#### Can you do it with a single row?

**What they are testing:** whether you see which old values are still needed.

**How to reason:** go through v from 1 to m. Which old entry gets overwritten too early?

**What I say:** "Yes, with a helper. When I write the new value for v, I still need the old one for the next step, v + 1. So I keep it in a variable before I overwrite it. I must also write the 0 for forbidden values myself. It saves about 100 numbers, so I prefer two rows."

**Nuance:** without the helper variable, new values are mixed into the sums. For Example 2, that gives 4 instead of 6.

## 10. Follow-up questions the interviewer might ask

**"Neighbours may differ by at most d instead of 1."**
Then each entry is the sum of up to 2d + 1 old entries. With prefix sums over the old row, each such sum is one subtraction. O(n · m) time for every d, O(m) space. After the subtraction, add 10^9 + 7 before taking the remainder, because it can be negative.

**"Print one array that fits."**
Keep the whole table of Approach 3, but store only whether an entry is possible. Counts modulo 10^9 + 7 can be 0 by accident. Take any possible value in the last row, and go backwards: at each place choose a possible neighbour value. O(n · m) time and space.

**"All numbers are unknown, and n is up to 10^18."**
Then every row is made from the row before by the same rule. This is a multiplication by a fixed m × m matrix, with a 1 wherever two values differ by at most 1. Repeated squaring needs about log₂ n multiplications of matrices: O(m³ · log n) time, O(m²) space. With m = 100, that is about 60 · 2 · 10^6 steps. The idea is used in [[cses-throwing-dice|Throwing Dice]].

**"The array is a circle: the last and the first number are neighbours too."**
Now the first value matters until the end. Fix it: run the program once for each first value f, with a 1 only at f in the first row. At the end, add the entries for f − 1, f and f + 1. O(n · m²) time, O(m) space. That is 10^9 steps for the largest limits, so it is slow, but it fits smaller ones.

**"Two neighbours must never be equal."**
Leave out the middle part of the sum: `before[v − 1] + before[v + 1]`. O(n · m) time, O(m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Multiplying the number of choices per place.** It worked in Example 2, because each zero stands next to known numbers. For `0 0` with m = 3 there are 7 arrays, not 3 · 3 = 9: the pairs 1 3 and 3 1 are missing.
- **Writing 1 for each known number.** Then all counts from before are lost. `0 2 0 3` gives `1` instead of `6`, and the impossible `1 3` gives `1` instead of `0` (verified).
- **Printing only one entry of the last row.** With `before[m]`, Example 2 gives 6 by luck, because its last number is known to be m. Example 1 gives `0` instead of `3` (verified).

### Implementation mistakes

> [!MISTAKE] Writing the new row over the old one
> With `now = before`, the entry for v − 1 is already new when v is computed. Even if forbidden values are set to 0 correctly, Example 2 gives `4` instead of `6`, and Example 1 gives `4` instead of `3` (verified). Without setting them to 0, the results are `29` and `12`.

- **A row with only m + 1 places.** For v = m, the program reads `before[m + 1]` and stops with an `ArrayIndexOutOfBoundsException` (verified for both examples).
- **Adding three numbers in an `int`.** The first wrong result for zeros and m = 100 comes at n = 21 (verified).
- **0 as the sign for "unknown" in `memo`.** 0 ways is a frequent result, so these pairs would be computed again and again.
- **Recursion for n = 100,000.** Even with stored results, the depth is n.

## 12. Pattern recognition

**The pattern:** a table with a state per position and last value. Each row is computed from the row before it, and only a few neighbouring columns are read. The lesson [[a11-2d-dp|2D Dynamic Programming]] shows more tables with two indices, and [[a11-state-machine-dp|State Machine DP]] explains the view "a fixed set of states, one step per element".

**Signals in the problem statement:**

- A sequence is built from left to right, and the rule connects direct neighbours only.
- The number of possible values is small (here 100), and the sequence is long.
- "Count the number of", with a modulus.
- Some positions are fixed. That only removes entries from the table.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: counting with one index, the first step to this problem.
- [[cses-counting-towers|Counting Towers]]: a state per height and shape of the last row.
- [[cses-grid-paths-i|Grid Paths I]]: rows computed from the row above, with blocked cells that stay 0.
- [[nc-best-time-to-buy-and-sell-stock-with-cooldown|Best Time to Buy and Sell Stock with Cooldown]]: a few states per day, with a maximum instead of a sum.
- [[cses-increasing-subsequence-ii|Increasing Subsequence II]]: also counts by the last value, but the value before it can be any smaller one.

**Takeaway:** if the next element depends on the last one, make the last value part of the state. If only the previous row is read, keep only that row.

## 13. 60-second revision card

**Key insight:** the number of ways that end with v is the sum of the ways that ended with v − 1, v and v + 1 one place earlier.

**Invariant:** after each place, `before[v]` is the number of fitting beginnings that end with v.

**Complexity:** O(n · m) time, O(m) space.

**Code skeleton:**

```java title="Array Description with two rows"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt(), m = nextInt(), mod = 1_000_000_007, total = 0;
        int[] before = new int[m + 2];
        for (int i = 0; i < n; i++) {
            int known = nextInt();
            int[] now = new int[m + 2];
            for (int v = 1; v <= m; v++) {
                if (known != 0 && known != v) continue;
                now[v] = i == 0 ? 1 : (int) ((0L + before[v - 1] + before[v] + before[v + 1]) % mod);
            }
            before = now;
        }
        for (int w : before) total = (total + w) % mod;
        System.out.println(total);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- m + 2 columns, so that both borders are 0.
- A fresh row of zeros for each place.
- Known place: all other values stay 0, but the known one still gets the sum.
- The sum of three needs a `long`.

**What to say in one breath:** "For each place and each value v, I count the ways to fill the array up to there so that it ends with v. The number before v must be v − 1, v or v + 1, so I add three entries of the previous row. A known number keeps only its own entry. The answer is the sum of the last row, in n times m steps and with two rows of memory."
