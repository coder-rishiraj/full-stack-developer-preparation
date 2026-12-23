---
problemId: cses-salary-queries
title: Salary Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1144
difficulty: medium
patterns: [range-queries, coordinate-compression, fenwick-tree, offline-queries]
relatedLessons: [a12-fenwick, a3-binary-search, a12-segment-trees, c1-treemap, b1-array-sort, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

A company has n employees, numbered from 1 to n, and each one has a salary. You get q queries of two kinds, one after the other:

- `! k x`: employee k earns x from now on.
- `? a b`: how many employees earn at least a and at most b at this moment? Print the number.

**Example 1** (the CSES example)

```text
Input                 Output
5 3                   3
3 7 2 2 5             2
? 2 3
! 3 6
? 2 3
```

At first, three employees earn between 2 and 3: the salaries 3, 2 and 2. Then employee 3 goes from 2 to 6. After that, only the 3 and one 2 are left in this range.

**Example 2** (an extra example)

```text
Input                 Output
4 7                   3
10 40 20 40           1
? 15 45               0
! 2 5                 2
? 1 9                 4
? 41 50
! 4 20
? 20 20
? 5 40
```

The salaries 40, 20 and 40 are between 15 and 45. Nobody has to earn exactly 15 or 45. After employee 2 changes to 5, one salary is between 1 and 9, and none is between 41 and 50. After employee 4 changes to 20, two employees earn exactly 20. All four are between 5 and 40.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- All salaries are between 1 and 10^9, at the start (p_i) and after a change (x).
- 1 ≤ k ≤ n for each change, and 1 ≤ a ≤ b ≤ 10^9 for each question.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Counting is easy, and so is changing one salary. The difficulty is to do both quickly, with salaries up to a billion.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. How many salaries does it look at for n = q = 200,000?
3. Solve the version without changes. Then ask what one change destroys.
4. Suppose all salaries were at most 100. What would you store? What stops you from doing the same here?
5. Test with both examples, with equal salaries, and with a range that contains nobody.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The question doesn't ask who earns the money, only how many. So think of a long row with one counter per salary. A change lowers one counter and raises another one. A question adds up neighbouring counters. Now the row is too long. How many of its counters are ever used?

> [!HINT] Hint 2: the kind of tool you need
> At most n + q different salaries ever occur, because each starting salary and each change brings at most one. If you read the whole input first, you can give them the numbers 1, 2, 3, … in sorted order. Which structure can change one counter and add up a range of counters, both quickly?

> [!HINT] Hint 3: almost the whole plan
> Read everything. Sort all starting salaries and all new salaries; the index in this order is the rank. Keep a Fenwick tree with the number of employees per rank. A change is −1 at the old rank and +1 at the new one. For a question, find by binary search how many known salaries are at most b, and how many are less than a. The answer is the difference of the two sums up to these ranks.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 3 and 2
- [ ] Example 2 works, where a and b are not salaries of anybody
- [ ] Several employees with the same salary are all counted
- [ ] Changing the same employee twice works
- [ ] I know how much memory I need, and why it isn't a billion counters

## 3. Interview script: understand the problem (≈3 min)

**Me:** Let me check the two kinds of queries. An exclamation mark sets a salary, it doesn't add to it. And a question mark counts employees, with both limits included?

**Interviewer:** Yes to both.

**Me:** If two employees earn the same, they count as two?

**Interviewer:** Right. You count people, not different salaries.

**Me:** Then I need more than a set of salaries. Do a and b have to be salaries that somebody has?

**Interviewer:** No. They can be any numbers.

**Me:** Let me do Example 2 by hand. I sort the salaries and mark the range.

```text
salaries      10    20    40    40
? 15 45           [               ]        20, 40, 40: 3 employees

! 2 5         employee 2 goes from 40 to 5
salaries       5    10    20    40
? 1 9        [   ]                         only the 5: 1 employee
```

**Me:** In sorted order the matching salaries are neighbours. So the answer is "how many are at most b" minus "how many are less than a". But a change moves a salary through the sorted order. One more thing: may I read all queries before I answer the first one?

**Interviewer:** The input is a file, so you may. What would you gain?

**Me:** I'd know all salaries that will ever occur. I'll come back to it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. A query may cost some hundred steps at most. |
| Salaries up to 10^9 | One counter per possible salary would be 10^9 counters, 4 GB as `int`. That doesn't fit into 512 MB. |
| At most n + q salaries occur | That's at most 400,000 different values. So few counters are enough, if I know which ones. |
| a ≤ b | No empty or reversed range. The answer can still be 0. |
| Time limit 1 s | Up to 800,000 tokens must be read quickly. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `!` sets the salary | I must know the old salary to take it out. So I keep the current salary of each employee. |
| Employees are counted, not different salaries | I need counters, not a set. |
| a and b can be any numbers | I can't look them up directly among the known salaries. I need "how many are at most this number". |
| All queries may be read first | I can sort all salaries that will ever occur. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The new salary may be equal to the old one | Nothing forbids it. Taking one out and putting one in must then cancel. |
| There may be no question at all | One of the stored official tests is like this. The program prints nothing. |

### Edge cases I will keep in mind

- One employee.
- All salaries equal, and a change to the same salary.
- Ranges that contain nobody: between two salaries, below all, above all.
- The same employee changes twice.
- The limits 1 and 10^9.
- No question in the input.

## 4. Think out loud: from first idea to best solution

> "Looking at everybody costs n per question. With a sorted array a question is fast, but a change moves many entries. If I count people per salary, a change is two steps, but there are too many possible salaries. I solve that by numbering only the salaries that occur. Then I need sums over ranges of counters, and there a Fenwick tree does both parts in log time."

### Approach 1: Look at every employee (too slow)

#### What I say out loud

> "I store the salary of each employee. A change writes one number. For a question, I go through all employees and count who is between a and b."

#### Intuition

It does exactly what the statement says. Changes are as cheap as they can be, and questions are as expensive as they can be.

#### Algorithm

1. Read the salaries into an array.
2. For `! k x`, write x to place k.
3. For `? a b`, compare every salary with a and b, and count the ones in between.

#### Why it is correct

The array always holds the current salaries, because each change is written at once. A question looks at every employee once and counts exactly those who fit.

#### Dry run

Example 2.

| Query | Salaries of employees 1–4 | Counted | Answer |
|---|---|---|---|
| `? 15 45` | 10, 40, 20, 40 | 40, 20, 40 | 3 |
| `! 2 5` | 10, 5, 20, 40 | | |
| `? 1 9` | 10, 5, 20, 40 | 5 | 1 |
| `? 41 50` | 10, 5, 20, 40 | nobody | 0 |
| `! 4 20` | 10, 5, 20, 20 | | |
| `? 20 20` | 10, 5, 20, 20 | 20, 20 | 2 |
| `? 5 40` | 10, 5, 20, 20 | 10, 5, 20, 20 | 4 |

For a change, the table shows the salaries after it.

#### Java code

```java title="Approach 1: look at every employee (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        int[] salary = new int[n + 1];
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) salary[k] = Integer.parseInt(st.nextToken());

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            char type = st.nextToken().charAt(0);
            int first = Integer.parseInt(st.nextToken()), second = Integer.parseInt(st.nextToken());
            if (type == '!') salary[first] = second;
            else out.append(scan(salary, first, second)).append('\n');
        }
        System.out.print(out);
    }

    /** How many employees earn a to b. */
    static int scan(int[] salary, int a, int b) {
        int count = 0;
        for (int k = 1; k < salary.length; k++) {
            if (a <= salary[k] && salary[k] <= b) count++;
        }
        return count;
    }
}
```

I read line by line and split with a `StringTokenizer`, because the first token of a query is a sign and not a number. `BufferedReader` is much faster than `Scanner`. All answers go into one `StringBuilder`.

#### Time complexity

**O(n · q)** in the worst case, if most queries are questions: 200,000 · 200,000 = 4 · 10^10 comparisons. By the rough rule of 10^8 simple steps per second, that is minutes. My laptop needed about 14 seconds, measured once from start to end with JDK 17. The limit is 1 second.

#### Space complexity

**O(n)** for the salaries. The answers need O(q) more.

#### The bridge to the next approach

> "Each question looks at everybody again, although almost nothing changed. In my drawing, the matching salaries were neighbours in the sorted order. So I keep the salaries sorted. Then I only need to find the two borders."

### Approach 2: Keep all salaries in a sorted array (too slow in the worst case)

#### What I say out loud

> "I keep a second array with all salaries in sorted order. For a question, I find with a binary search how many are less than b + 1 and how many are less than a. The difference is the answer. For a change, I take the old salary out and put the new one in. Everything between the two places moves by one."

#### Intuition

The first change of Example 2: employee 2 goes from 40 to 5.

```text
index        0    1    2    3
before      10   20   40   40        a 40 leaves at index 2
               \    \                the 5 belongs to index 0
after        5   10   20   40        10 and 20 moved right
```

Notice that the entries outside of the two places stay where they are. And it doesn't matter which of the two 40s leaves, because the sorted array holds no names.

#### Algorithm

1. Copy the salaries and sort the copy.
2. `below(v)`: a binary search for the number of entries smaller than v. This is also the index of the first entry that is at least v.
3. For `? a b`, print `below(b + 1) - below(a)`.
4. For `! k x`: let `gap` be the index of the old salary and `target` the index where x belongs. If x is larger, move the entries between them one to the left. Otherwise, move them one to the right. Write x into the free place.

#### Why it is correct

The salaries are whole numbers. So "at most b" is the same as "less than b + 1". The entries less than a are a part of the entries less than b + 1, since a ≤ b. What is left after subtracting are exactly the salaries from a to b, and equal salaries are counted separately.

The sorted array always contains the same salaries as the array of the employees. A change removes one old value and adds one new value. The moved entries keep their order, and the new value goes behind all smaller ones and before all others. So the array stays sorted.

If x is larger, `target` was counted with the old salary still in the array. One smaller entry disappears, so the place is `target - 1`.

#### Dry run

Example 2.

| Query | Sorted array before | What happens | Answer |
|---|---|---|---|
| `? 15 45` | 10, 20, 40, 40 | below(46) = 4, below(15) = 1 | 3 |
| `! 2 5` | 10, 20, 40, 40 | gap 2, target 0: 10 and 20 move right | |
| `? 1 9` | 5, 10, 20, 40 | below(10) = 1, below(1) = 0 | 1 |
| `? 41 50` | 5, 10, 20, 40 | below(51) = 4, below(41) = 4 | 0 |
| `! 4 20` | 5, 10, 20, 40 | gap 3, target 2: 20 moves right | |
| `? 20 20` | 5, 10, 20, 20 | below(21) = 4, below(20) = 2 | 2 |
| `? 5 40` | 5, 10, 20, 20 | below(41) = 4, below(5) = 0 | 4 |

#### Java code

```java title="Approach 2: keep all salaries in a sorted array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        int[] salary = new int[n + 1];
        int[] sorted = new int[n];
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) {
            salary[k] = Integer.parseInt(st.nextToken());
            sorted[k - 1] = salary[k];
        }
        Arrays.sort(sorted);

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            char type = st.nextToken().charAt(0);
            int first = Integer.parseInt(st.nextToken()), second = Integer.parseInt(st.nextToken());
            if (type == '!') {
                move(sorted, salary[first], second);
                salary[first] = second;
            } else {
                out.append(below(sorted, second + 1) - below(sorted, first)).append('\n');
            }
        }
        System.out.print(out);
    }

    /** Replaces one entry with the value from by the value to, and keeps the array sorted. */
    static void move(int[] sorted, int from, int to) {
        int gap = below(sorted, from), target = below(sorted, to);
        if (target > gap) {
            target--;                                       // the entries behind the gap move left
            System.arraycopy(sorted, gap + 1, sorted, gap, target - gap);
        } else {
            System.arraycopy(sorted, target, sorted, target + 1, gap - target);
        }
        sorted[target] = to;
    }

    /** How many entries are smaller than value. */
    static int below(int[] sorted, int value) {
        int lo = 0, hi = sorted.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (sorted[mid] < value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

`System.arraycopy` may copy inside the same array. Overlapping parts are safe, as its documentation promises.

#### Time complexity

**O(n log n + q · n)** in the worst case. A question takes two binary searches with about 18 steps each. A change can move almost all entries.

Moving memory is cheap per entry, so the numbers look worse than they are. On my laptop, the whole program took these times:

| Input with n = q = 200,000 | Entries moved | Time |
|---|---|---|
| Only questions | 0 | 0.17 s |
| Half questions, half random changes | 6,636,122,895 | 0.8 s |
| Random changes | 13,350,989,944 | 1.4 s |
| One employee jumps between 1 and 10^9 | 39,999,703,118 | 3.7 s |

These are times from one laptop with JDK 17, two runs each. A judge has another machine. For a limit of 1 second, this is not safe.

#### Space complexity

**O(n)** for the sorted copy and the current salaries.

#### The bridge to the next approach

> "The sorted array stores each employee as one entry, and entries have to move. What if I store counters instead? One counter per salary: a change is −1 at one place and +1 at another place, and nothing moves. The problem is the size. 10^9 counters need 4 GB. But at most 400,000 different salaries ever occur. If I read all queries first, I know them all. I sort them and use the index as the name of the salary. Then the counters fit."

### Approach 3: Number the salaries and count in blocks

#### What I say out loud

> "I read the whole input first. I collect all starting salaries and all new ones, sort them, and remove repetitions. The place in this list is the rank of a salary. For each rank I store how many employees have it. So that I don't have to add up every counter for a question, I also store the sum for each block of about √m ranks."

#### Intuition

Replacing large numbers by their place in the sorted order is called **coordinate compression**. It works here because a question only depends on the order of the salaries, not on their distance. Answering after reading everything is called working **offline**.

Example 2, before the first query:

```text
salary             5     10     20     40          the 5 comes later: ! 2 5
rank               1      2      3      4
employees          0      1      1      2

? 15 45                      [             ]
known salaries <= 45: 4      the range ends at rank 4
known salaries <= 14: 1 + 1  it starts behind rank 2
```

Notice that 15 and 45 have no rank of their own. I don't need one. I count how many known salaries are at most 45, and how many are at most 14. The ranks in between are the ones I want: 3 and 4.

The counters are cut into blocks, and each block knows its sum. This is a **square root decomposition**. For a question, whole blocks cost one step, and only the ends are read counter by counter.

#### Algorithm

1. Read everything. Put all starting salaries and all new salaries x into `values`. Sort it and remove repetitions. Let m be the number of different salaries.
2. `upTo(v)`: a binary search for the number of known salaries that are at most v. For a known salary, this is its rank, counted from 1.
3. Count each employee at the rank of the starting salary: in `count` and in the sum of the block.
4. For `! k x`: −1 at the old rank, remember x as the salary of k, +1 at the new rank.
5. For `? a b`: add up the counters from rank `upTo(a - 1) + 1` to rank `upTo(b)`. If a whole block lies in the range, take its sum.

#### Why it is correct

**The ranks keep the order:** a smaller salary has a smaller rank, and equal salaries have the same rank. So the known salaries from a to b are exactly those that are at most b, but not at most a − 1. These are the ranks from `upTo(a - 1) + 1` to `upTo(b)`.

**No salary is missing:** every salary that an employee has at any time is a starting salary or the x of some change. All of them are in `values`.

**The counters are right at each moment:** although all salaries are known from the beginning, the counters only change when the change comes in the input. A salary that comes later has the count 0 until then. So each question sees the state of its own moment.

If nobody can be in the range, the first rank is larger than the last one, and the sum is 0.

#### Dry run

Example 2, with the ranks 1 to 4 for 5, 10, 20, 40. The blocks have 2 places: the first one holds rank 1 (and the unused place 0), the second one the ranks 2 and 3, the third one rank 4.

| Query | `count` of ranks 1–4 before | Block sums before | What happens | Answer |
|---|---|---|---|---|
| `? 15 45` | 0, 1, 1, 2 | 0, 2, 2 | ranks 3 to 4: 1 + 2 | 3 |
| `! 2 5` | 0, 1, 1, 2 | 0, 2, 2 | rank 4: −1, rank 1: +1 | |
| `? 1 9` | 1, 1, 1, 1 | 1, 2, 1 | ranks 1 to 1: 1 | 1 |
| `? 41 50` | 1, 1, 1, 1 | 1, 2, 1 | ranks 5 to 4: nothing | 0 |
| `! 4 20` | 1, 1, 1, 1 | 1, 2, 1 | rank 4: −1, rank 3: +1 | |
| `? 20 20` | 1, 1, 2, 0 | 1, 3, 0 | ranks 3 to 3: 2 | 2 |
| `? 5 40` | 1, 1, 2, 0 | 1, 3, 0 | rank 1: 1, second block: 3, rank 4: 0 | 4 |

#### Java code

```java title="Approach 3: number the salaries and count in blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        int[] salary = new int[n + 1];
        int[] values = new int[n + q];                      // every salary that ever occurs
        int size = 0;
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) values[size++] = salary[k] = Integer.parseInt(st.nextToken());
        char[] type = new char[q];
        int[] first = new int[q], second = new int[q];
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            type[i] = st.nextToken().charAt(0);
            first[i] = Integer.parseInt(st.nextToken());
            second[i] = Integer.parseInt(st.nextToken());
            if (type[i] == '!') values[size++] = second[i];
        }
        values = Arrays.copyOf(values, size);
        Arrays.sort(values);
        int m = 0;                                          // number of different salaries
        for (int v : values) if (m == 0 || values[m - 1] != v) values[m++] = v;

        int width = (int) Math.sqrt(m);                     // ranks per block
        int[] count = new int[m + 1];                       // count[r] = employees with the salary of rank r
        int[] block = new int[m / width + 1];               // block[b] = sum of count over block b
        for (int k = 1; k <= n; k++) add(count, block, width, upTo(values, m, salary[k]), 1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            if (type[i] == '!') {
                add(count, block, width, upTo(values, m, salary[first[i]]), -1);
                salary[first[i]] = second[i];
                add(count, block, width, upTo(values, m, second[i]), 1);
            } else {
                int r = upTo(values, m, first[i] - 1) + 1, last = upTo(values, m, second[i]);
                int sum = 0;
                while (r <= last) {
                    if (r % width == 0 && r + width - 1 <= last) {      // a whole block lies in the range
                        sum += block[r / width];
                        r += width;
                    } else {
                        sum += count[r++];
                    }
                }
                out.append(sum).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(int[] count, int[] block, int width, int rank, int change) {
        count[rank] += change;
        block[rank / width] += change;
    }

    /** How many of the m known salaries are at most value. For a known salary this is its rank. */
    static int upTo(int[] values, int m, int value) {
        int lo = 0, hi = m;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (values[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

#### Time complexity

**O((n + q) log(n + q) + q · √m)**, where m is the number of different salaries, at most n + q = 400,000. The first part is for sorting and for the binary searches. For a question, there are at most m / `width` blocks and fewer than 2 · `width` single counters. With m = 399,919, a question over the whole range took 1,758 steps in a counted run.

An input with 200,000 questions over nearly the whole range took 213,000,000 steps, and about 0.5 seconds on my laptop. A change needs only two binary searches and four additions.

#### Space complexity

**O(n + q)** for the stored queries, the values and the counters.

#### The bridge to the next approach

> "Now changes are very cheap, and questions need up to a thousand steps or more. I can balance that better. I change one counter and ask for the sum of the counters up to some rank. That's exactly what a Fenwick tree is for, with about log m steps for both."

### Approach 4: Ranks and a Fenwick tree (recommended)

#### What I say out loud

> "I keep the ranks from before. The counters go into a Fenwick tree. A change is an update with −1 at the old rank and one with +1 at the new rank. For a question, I ask the tree for the number of employees up to the rank of b, and subtract the number of employees below a."

#### Intuition

A [[a12-fenwick|Fenwick tree]] is one array. `tree[i]` holds the sum of a block of counters that ends at i, and its length is the lowest 1 bit of i, in Java `i & -i`. A sum from 1 to i reads `tree[i]`, then jumps back over the block with `i -= i & -i`, and so on. A change at i updates `tree[i]` and climbs with `i += i & -i`. Both take about log₂ m steps at most. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds this from the beginning and proves it.

Example 2 before the first query. An arrow goes to the next larger block that must be updated too:

```mermaid title="The tree over the ranks of 5, 10, 20, 40 with the counts 0, 1, 1, 2"
flowchart BT
    A["tree[1] = 0: rank 1"] --> B["tree[2] = 1: ranks 1–2"]
    B --> D["tree[4] = 4: ranks 1–4"]
    C["tree[3] = 1: rank 3"] --> D
```

Notice the box `tree[4]`. It holds the count of everybody, not only of the two employees with rank 4. A change at rank 1 goes through three boxes, and a change at rank 4 only through one.

The whole program works in two rounds:

```text
round 1   read all queries -> collect salaries -> sort -> ranks
round 2   go through the stored queries again:
            ! k x    tree: -1 at rank(old salary), +1 at rank(x)
            ? a b    tree: sum up to b  minus  sum up to a - 1
```

#### Algorithm

1. Read everything, collect the salaries, sort them and remove repetitions, as in Approach 3.
2. Add each employee to the tree at the rank of the starting salary.
3. For `! k x`: `add(rank of the old salary, -1)`, store x as the salary of k, `add(rank of x, +1)`.
4. For `? a b`: print `sum(upTo(b)) - sum(upTo(a - 1))`.

#### Why it is correct

The ranks are right for the reasons given in Approach 3. What is new is the sum.

**Invariant:** before each query, the counter of each rank is the number of employees who earn this salary now, and the tree holds the sums of these counters. The start adds each employee once. A change takes the employee out of the old counter and puts them into the new one, and all others stay.

So `sum(upTo(b))` is the number of employees with at most b, because every current salary is a known one, and the known ones up to b have exactly the ranks 1 to `upTo(b)`. In the same way, `sum(upTo(a - 1))` is the number of employees with less than a. Everyone in the second group is also in the first. The difference is the number of employees from a to b.

**The 30-second version to say to the interviewer:**

> "I only need the order of the salaries. At most 400,000 different ones occur, so I read everything first and replace each salary by its rank. A Fenwick tree counts the employees per rank. A change is minus one at the old rank and plus one at the new rank. A question is the count up to b minus the count up to a − 1, and I find both ranks by binary search. Each query is O(log n)."

#### Dry run

Example 2.

| Query | `tree[1..4]` before | What happens | Answer |
|---|---|---|---|
| `? 15 45` | 0, 1, 1, 4 | up to rank 4: 4, up to rank 2: 1 | 3 |
| `! 2 5` | 0, 1, 1, 4 | −1 at `tree[4]`; +1 at `tree[1]`, `tree[2]`, `tree[4]` | |
| `? 1 9` | 1, 2, 1, 4 | up to rank 1: 1, up to rank 0: 0 | 1 |
| `? 41 50` | 1, 2, 1, 4 | up to rank 4: 4, up to rank 4: 4 | 0 |
| `! 4 20` | 1, 2, 1, 4 | −1 at `tree[4]`; +1 at `tree[3]`, `tree[4]` | |
| `? 20 20` | 1, 2, 2, 4 | up to rank 3: 2 + 2 = 4, up to rank 2: 2 | 2 |
| `? 5 40` | 1, 2, 2, 4 | up to rank 4: 4, up to rank 0: 0 | 4 |

In the row `? 20 20`, the sum up to rank 3 reads two entries: `tree[3]` = 2 for rank 3, and `tree[2]` = 2 for the ranks 1 and 2.

#### Java code

```java title="Approach 4: ranks and a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        int[] salary = new int[n + 1];
        int[] values = new int[n + q];                      // every salary that ever occurs
        int size = 0;
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) values[size++] = salary[k] = Integer.parseInt(st.nextToken());
        char[] type = new char[q];
        int[] first = new int[q], second = new int[q];
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            type[i] = st.nextToken().charAt(0);
            first[i] = Integer.parseInt(st.nextToken());
            second[i] = Integer.parseInt(st.nextToken());
            if (type[i] == '!') values[size++] = second[i];
        }
        values = Arrays.copyOf(values, size);
        Arrays.sort(values);
        int m = 0;                                          // number of different salaries
        for (int v : values) if (m == 0 || values[m - 1] != v) values[m++] = v;

        int[] tree = new int[m + 1];                        // Fenwick tree: employees per rank
        for (int k = 1; k <= n; k++) add(tree, upTo(values, m, salary[k]), 1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            if (type[i] == '!') {
                add(tree, upTo(values, m, salary[first[i]]), -1);
                salary[first[i]] = second[i];
                add(tree, upTo(values, m, second[i]), 1);
            } else {
                int high = sum(tree, upTo(values, m, second[i]));       // employees with at most b
                int low = sum(tree, upTo(values, m, first[i] - 1));     // employees with less than a
                out.append(high - low).append('\n');
            }
        }
        System.out.print(out);
    }

    static void add(int[] tree, int rank, int change) {
        for (; rank < tree.length; rank += rank & -rank) tree[rank] += change;
    }

    /** How many employees have a salary of rank 1 to rank. */
    static int sum(int[] tree, int rank) {
        int sum = 0;
        for (; rank > 0; rank -= rank & -rank) sum += tree[rank];
        return sum;
    }

    /** How many of the m known salaries are at most value. For a known salary this is its rank. */
    static int upTo(int[] values, int m, int value) {
        int lo = 0, hi = m;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (values[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

The binary search is always about the known salaries, never about the employees. That's why it doesn't change when somebody gets a new salary.

#### Time complexity

**O((n + q) log(n + q))** in the worst case. Sorting at most n + q = 400,000 numbers takes O((n + q) log(n + q)). Each query needs two binary searches and two walks through the tree, with at most 19 steps each, because 2^18 < 400,000 < 2^19.

In a counted run with n = q = 200,000, half questions and half random changes, all sums together read 1,794,372 entries of the tree, and all updates, including the start, changed 3,907,998. My laptop needed between 0.2 and 0.3 seconds for each of the inputs from Approach 2.

`Arrays.sort` for `int` values is a kind of quicksort. The documentation of Java 17 says that it offers O(n log n) performance on all data sets.

#### Space complexity

**O(n + q)**: the salaries, the stored queries, the values and the tree. Every array has at most 400,001 entries, so all together it is a few megabytes.

#### The bridge to the next approach

> "For this problem I'm done. There is one condition: I had to know all salaries in advance. If the queries came one by one, and each had to be answered at once, I couldn't build the ranks. Then I'd use a tree over all possible salaries, but create only the parts that are used."

### Alternative: A tree over all salaries that grows when needed

#### What I say out loud

> "Imagine a binary tree over the numbers 0 to 2^30 − 1. Each node counts the employees in its range of salaries. The complete tree would be far too large. But most ranges are empty. I create a node only when an employee gets a salary in its range. A change walks down 30 levels, and so does a question. I don't need to know any query in advance."

#### Intuition

This is called a **dynamic [[a12-segment-trees|segment tree]]**. At each level, one bit of the salary decides: 0 means the left half, 1 means the right half.

This picture shows the upper levels for Example 2 before the first query. To keep it small, the root covers only 0 to 63 here, instead of 0 to 2^30 − 1:

```mermaid title="Salaries 10, 40, 20, 40: only ranges with employees get a node"
flowchart TD
    A["0–63: 4"] --> B["0–31: 2"]
    A --> C["32–63: 2"]
    B --> D["0–15: 1"]
    B --> E["16–31: 1"]
    C --> F["32–47: 2"]
    C --> G["48–63: not created"]
```

Notice how a count is found. For "less than 46", the way goes to the right at the root. So everybody in 0–31 earns less, and the count 2 is added at once, without looking into that part.

#### Algorithm

1. Start with the root only.
2. `add(value, change)`: go down from the root. The bits of the value, from the highest to the lowest, choose the side. Create a missing child. Change the count of each node on the way.
3. `below(value)`: go down in the same way. Each time the way goes right, add the count of the left child. Stop at a missing child.
4. `! k x` is `add(old, -1)` and `add(x, 1)`. `? a b` is `below(b + 1) - below(a)`.

#### Why it is correct

Every node counts the employees in its range, because `add` changes exactly the nodes whose range contains the value.

For `below(v)`, look at a salary s that is smaller than v. At the first bit where they differ, s has a 0 and v has a 1. So at this level, the way of v goes right, and s is counted with the left child. A salary that is equal to v or larger never lies in such a left child. So each smaller salary is counted exactly once.

A missing child means that nobody was ever in this range. Node 0 stands for "missing", and its count is always 0.

The largest number that is asked is b + 1 = 10^9 + 1. It is smaller than 2^30 = 1,073,741,824, so 30 bits are enough.

#### Dry run

Example 2. As in the picture, I ran a copy of the program whose root covers 0 to 63, with 6 levels instead of 30.

| Query | Parts that are added | Result | Nodes after |
|---|---|---|---|
| `? 15 45` | below(46): 0–31 has 2, 32–39 has 0, 40–43 has 2. below(15): 0–7 has 0, 8–11 has 1 | 4 − 1 = 3 | 18 |
| `! 2 5` | −1 on the way to 40, +1 on the way to 5 | | 22 |
| `? 1 9` | below(10): 0–7 has 1, 8–9 has 0. below(1): nothing | 1 − 0 = 1 | 22 |
| `? 41 50` | below(51): 0–31 has 3, 32–47 has 1. below(41): 0–31 has 3, 32–39 has 0, 40 has 1 | 4 − 4 = 0 | 22 |
| `! 4 20` | −1 on the way to 40, +1 on the way to 20 | | 22 |
| `? 20 20` | below(21): 0–15 has 2, 16–19 has 0, 20 has 2. below(20): 0–15 has 2, 16–19 has 0 | 4 − 2 = 2 | 22 |
| `? 5 40` | below(41): 0–31 has 4, 32–39 has 0, 40 has 0. below(5): 0–3 has 0, 4 has 0 | 4 − 0 = 4 | 22 |

The nodes for 40 stay after the second change, with the count 0. They are not deleted.

#### Java code

```java title="Alternative: a tree over all salaries that grows when needed"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    static final int TOP = 1 << 29;                         // the root covers the salaries 0 to 2^30 - 1
    int[] count = new int[1024];                            // employees below this node
    int[] child = new int[2048];                            // children of v: child[2v], child[2v + 1]; 0 = none
    int nodes = 2;                                          // node 1 is the root, 0 means "not there"

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken());
        Main tree = new Main();
        int[] salary = new int[n + 1];
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) {
            salary[k] = Integer.parseInt(st.nextToken());
            tree.add(salary[k], 1);
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            char type = st.nextToken().charAt(0);
            int first = Integer.parseInt(st.nextToken()), second = Integer.parseInt(st.nextToken());
            if (type == '!') {
                tree.add(salary[first], -1);
                salary[first] = second;
                tree.add(second, 1);
            } else {
                out.append(tree.below(second + 1) - tree.below(first)).append('\n');
            }
        }
        System.out.print(out);
    }

    void add(int value, int change) {
        int v = 1;
        count[v] += change;
        for (int bit = TOP; bit > 0; bit /= 2) {
            int side = (value & bit) == 0 ? 2 * v : 2 * v + 1;
            if (child[side] == 0) {
                int fresh = newNode();                      // may replace the array child, so call it first
                child[side] = fresh;
            }
            v = child[side];
            count[v] += change;
        }
    }

    /** How many employees earn less than value. */
    int below(int value) {
        int v = 1, sum = 0;
        for (int bit = TOP; bit > 0 && v != 0; bit /= 2) {
            if ((value & bit) == 0) {
                v = child[2 * v];
            } else {
                sum += count[child[2 * v]];                 // the whole left half is smaller
                v = child[2 * v + 1];
            }
        }
        return sum;
    }

    int newNode() {
        if (nodes == count.length) {
            count = Arrays.copyOf(count, 2 * nodes);
            child = Arrays.copyOf(child, 4 * nodes);
        }
        return nodes++;
    }
}
```

#### Time complexity

**O((n + q) · log V)**, where V = 2^30 is the size of the range of salaries. Each change takes two walks of 30 levels, each question two walks of at most 30 levels. My laptop needed between 0.2 and 0.4 seconds for the inputs from Approach 2.

#### Space complexity

**O((n + q) · log V)** in the worst case, since each new salary can create up to 30 nodes. The upper levels are shared, so the real number is smaller: 200,000 random salaries and 199,999 random changes created 4,959,872 nodes. The arrays double when they are full, so they had 8,388,608 places, with three `int` values each. That is about 100 MB, much more than Approach 4 needs.

## 5. Comparison table

n = number of employees, q = number of queries, m = number of different salaries that occur (at most n + q), V = size of the range of salaries (2^30). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Look at every employee | O(n) per question, O(1) per change | O(n · q) | O(1) |
| 2. Sorted array | O(log n) per question, O(n) per change | O(n log n + q · n) | O(n) |
| 3. Ranks and blocks | O(√m) per question, O(log m) per change | O((n + q) log(n + q) + q · √m) | O(n + q) |
| 4. Ranks and Fenwick tree | O(log m) per query | O((n + q) log(n + q)) | O(n + q) |
| Alternative: growing tree | O(log V) per query | O((n + q) log V) | O((n + q) log V) |

The current salaries (n numbers) and the output are not counted here.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Look at every employee | Very short, changes cost nothing | Up to 4 · 10^10 comparisons | If there are few questions |
| 2. Sorted array | Works online, little memory, fast questions | A change can move all entries | If changes are rare, or n is some ten thousand |
| 3. Ranks and blocks | Changes are very cheap, no tree | A thousand steps for a long range; offline | If there are many more changes than questions |
| 4. Ranks and Fenwick tree | Both kinds of queries are fast; short tree code | Needs all queries in advance | The answer in an interview |
| Alternative: growing tree | Works online, for any salary | About 100 MB for the largest random input, more code | If each query must be answered before the next one is known |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The way to it has two independent ideas: ranks make the counters fit into memory, and the Fenwick tree makes both kinds of queries fast. Say them one after the other.

**Ask before you go offline.** "May I read all queries first?" is a real question here. If the interviewer says no, go to the alternative.

**Is it optimal?** For this input it is as fast as you need, about 20 steps per walk. In the worst case, any correct program must read the whole input, which is Ω(n + q). I don't know a simpler method that beats O(log n) for both kinds of queries together.

**When another one is better in practice:** a real company with a few thousand employees doesn't need a tree. A sorted array, or even a loop, is easier to maintain. In a real system, this would be a database column with an index.

**Where to stop:** after Approach 4. Describe the alternative in two sentences, and write it only if the interviewer asks for the online version.

## 7. Interview script: code it and test it

### What I say while coding

> "First I only read. I store each query as a type and two numbers. The x of a change goes into my list of salaries, but the a and b of a question don't."

> "I sort the list and remove repetitions. Then the rank of a salary is the number of known salaries that are at most this one. So the ranks start with 1, which the Fenwick tree needs."

> "I write one search function, `upTo`. It works for every number, known or not. That's why I can use it for a − 1 and b as well."

> "For a change, the order matters: first take out the old salary, then overwrite it, then add the new one."

> "The answer is 'up to b' minus 'up to a − 1'. With 'up to a', I'd lose the employees who earn exactly a."

### Testing out loud

**A normal case, Example 1:** the known salaries are 2, 3, 5, 6, 7. The tree starts as `2 3 1 4 1`. `? 2 3` asks up to rank 2 and up to rank 0: 3 − 0 = 3. The change takes one from rank 1 and gives one to rank 4, so the tree is `1 2 1 4 1`. Now the same question gives 2 − 0 = 2. It prints `3` and `2`. Correct.

**One employee, salary 7, with `? 7 7`, `? 1 6`, `? 8 9`:** there is one rank. The differences are 1 − 0, 0 − 0 and 1 − 1. It prints `1`, `0`, `0`. Correct.

**All equal, `5 5 5` with `? 5 5`, `! 2 5`, `? 5 5`, `? 1 4`:** the only counter is 3. The change makes it 2 and then 3 again. It prints `3`, `3`, `0`. Correct.

**Ranges that contain nobody, `10 20 30` with `? 11 19`, `? 1 9`, `? 31 99`, `? 15 25`:** the pairs of ranks are 1 and 1, 0 and 0, 3 and 3, 2 and 1. It prints `0`, `0`, `0`, `1`. The last question contains the 20. Correct.

**The same employee twice, `10 20` with `! 1 30`, `! 1 10`, `? 1 15`, `? 30 30`:** the second change must take out the 30, not the 10. The tree goes from `1 2 0` to `0 1 1` and back to `1 2 0`. It prints `1` and `0`. Correct.

**The limits, `1 1000000000` with `? 1 1000000000`, `? 1000000000 1000000000`, `! 1 1000000000`, `? 1000000000 1000000000`, `? 1 1`:** for a = 1, the program searches for 0 and gets rank 0. It prints `2`, `1`, `2`, `0`. Correct.

**No question, `4 8` with `! 1 8` and `! 2 4`:** the program changes the tree and prints nothing. Correct.

**Official tests:** all programs on this page pass the 6 CSES tests stored with this site. They are tiny, with at most 10 employees and 10 queries. So I also compared the programs with a plain count on 1,500 random companies, and all except Approach 1 on random inputs with n = q = 200,000.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Set, not add; count people; a and b are any numbers; offline allowed? |
| Two slow ways | 5 min | Loop over everybody, sorted array with moves |
| Counters and ranks | 7 min | Why 10^9 counters don't fit, why the order is enough |
| Fenwick tree | 5 min | −1 and +1, difference of two sums |
| Code | 12 min | Reading, ranks, `upTo`, `add`, `sum` |
| Test | 5 min | Example 2, with limits that nobody earns |
| Challenges and follow-ups | 6 min | `TreeMap`, online version |
| Reserve | 1 min | |

**Where the time should go:** into the ranks of a and b. Most mistakes happen there. The tree itself is standard code.

**If you get stuck:**

1. Pretend that salaries are at most 100. Write the solution with 100 counters. Then ask how to shrink the real salaries.
2. If the search for a and b is confusing, use one meaning only: "how many known salaries are at most v". Use it with b and with a − 1.
3. If you don't remember the Fenwick tree, take blocks of counters as in Approach 3. The rest of the program stays the same.

## 9. Interviewer challenges

### About the data structure

#### Java has TreeMap. Isn't that enough, with a count per salary?

**What they are testing:** whether you know what the library can do, and what it costs.

**How to reason:** finding a border is O(log n). But the question asks how many employees are between two borders.

**What I say:** "A `TreeMap` from salary to count makes changes easy. It also finds the first salary that is at least a. But its nodes don't store how many employees are below them. To count, I'd have to walk through all salaries in the range and add up the counts, up to n steps. Even `subMap(a, true, b, true).size()` has to count. I tried it with a million keys: 20 calls took about 110 milliseconds, so 200,000 of them would take many minutes."

**Nuance:** in the source of Java 17, `size()` of such a part goes through all its entries. That is a property of this implementation. A `TreeSet` of the salaries alone would even be wrong, because equal salaries appear only once. For Example 1, it finds 2 salaries from 2 to 3, but there are 3 employees.

#### Why don't you use one counter for each possible salary? It's one array.

**What they are testing:** whether you compute memory before you decide.

**How to reason:** multiply the number of possible salaries with the size of a counter.

**What I say:** "10^9 `int` counters are 4 GB, and I have 512 MB. The time would be fine, about 30 steps per walk. So only the memory is the problem. Ranks solve it, since at most 400,000 counters are ever used."

**Nuance:** a hash map as a tree, with entries only for the indices that are touched, would also work, also online. It has the same number of steps, but each one is a hash lookup, and the map holds up to 30 entries per salary.

### About the ranks

#### a and b are not in your list of salaries. Why is the answer still right?

**What they are testing:** whether you understand the search, or only copied it.

**How to reason:** a question is about employees. Which salaries can employees have?

**What I say:** "Every employee has a known salary at every moment. If b isn't known, nobody earns exactly b. So 'at most b' means the same as 'at most the largest known salary that is not above b'. Its rank is the number of known salaries that are at most b, and my search returns exactly this number. For the lower limit I do the same with a − 1."

**Nuance:** you could also put all a and b into the list. Then every number has a rank, but the list has up to n + 2q entries. It's correct, only larger.

#### What if the queries arrive one by one?

**What they are testing:** whether you see the condition behind the ranks.

**How to reason:** what would happen to the ranks if a new salary came in between?

**What I say:** "A new salary between two known ones would move all ranks behind it. So this solution doesn't work online. I'd take a tree over the whole range from 0 to 2^30, and create its nodes only when they are needed. That's 30 levels per walk, and no preparation."

**Nuance:** a sorted list cut into blocks also works online, with about √n steps per change. A balanced tree with subtree sizes works too, but Java has none in its library.

## 10. Follow-up questions the interviewer might ask

**"Return the sum of the salaries from a to b, not the number of employees."**
Use the same ranks and a tree that stores money: −old at the old rank, +x at the new rank. The sum can be 200,000 · 10^9 = 2 · 10^14, so it needs `long`. O(log m) per query, O(n + q) space.

**"What is the k-th smallest salary at this moment?"**
Walk down the Fenwick tree: jump over a block if it holds fewer than k employees. [[cses-list-removals|List Removals]] explains this search. O(log m) per query, no extra space.

**"Employees join and leave."**
Joining is +1 at the rank of the salary, leaving is −1. The salaries of new employees must be collected in the first round too. O(log m) per event, O(n + q) space.

**"All salaries are at most 10^6."**
Then leave out the ranks and use the salary as the index of the tree. This works online: O(log V) per query with V = 10^6, and 4 MB for the tree.

**"The employees are ordered, and a question is only about the employees from l to r."**
Now there are two conditions, on the number of the employee and on the salary. Without changes, sort the questions by their border and use one Fenwick tree, O((n + q) log n). With changes, it is much harder: a tree of trees, or blocks. O(log² n) per query and O((n + q) log n) space is possible.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting different salaries.** A set drops equal salaries. In Example 1, two employees earn 2.
- **Taking only the starting salaries for the ranks.** Then a new salary has no rank of its own. Example 1 is still right by luck. In Example 2, the salary 5 gets rank 0, and the update at index 0 never ends, because `0 & -0` is 0 (verified).
- **Believing that a sorted array is enough because the search is fast.** The search is O(log n), but a change moves up to n entries.
- **Answering the questions while collecting the salaries.** The ranks are only final after the last query was read.

### Implementation mistakes

> [!MISTAKE] Subtracting the count up to a instead of up to a − 1
> Everybody who earns exactly a is lost. Example 1 prints `1` and `1` instead of `3` and `2` (verified). In Example 2, the first question is still right, because nobody earns 15.

- **Forgetting to store the new salary.** Both examples are still right, since no employee changes twice. For `10 20` with `! 1 30`, `! 1 10`, `? 1 15`, `? 30 30`, the program prints `0` and `1` instead of `1` and `0` (verified).
- **Overwriting the salary before taking out the old one.** Then −1 and +1 go to the same rank, and nothing changes. Example 1 prints `3` and `3` (verified).
- **Using `Arrays.binarySearch` for a and b.** For a number that is not in the array, it returns a negative value. With this value as a rank, the first answer of Example 2 is `0` instead of `3` (verified).
- **Reading the signs with a helper for numbers.** After a `!` or `?`, `StreamTokenizer` leaves the old number in `nval`. Look at the type of the token, or read lines as on this page.
- **In the sorted array: forgetting `target--`.** If the new salary is larger, it lands one place too far right. For `10 20 30 40` with `! 1 25`, `? 20 25`, `? 1 99`, the program prints `3` and `4` instead of `2` and `4` (verified).
- **In the growing tree: `child[side] = newNode()`.** Java looks up the array `child` first and calls the method second. If the method replaces the array by a larger one, the number is written into the old array and lost. In my tests, an input with 100 employees gave 21 instead of 17 (verified). Small examples don't show it, because the first arrays are large enough.

## 12. Pattern recognition

**The pattern:** count objects by value, not by name. If the values are too large to be indices, replace them by their ranks. Then "how many are between a and b" is a sum over a range of counters.

**Signals in the problem statement:**

- "How many have a value between a and b", with changes in between.
- Values up to 10^9, but only some 10^5 of them.
- Only the order of the values matters, not their distance.
- The whole input is known at the start.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree from the beginning, with positions instead of values.
- [[cses-list-removals|List Removals]]: the opposite question, find the p-th element by its count.
- [[cses-sliding-window-inversions|Sliding Window Inversions]]: the same counters per rank, for a window that moves.
- [[cses-nested-ranges-count|Nested Ranges Count]]: ranks and counting for the ends of ranges.
- [[cses-distinct-values-queries|Distinct Values Queries]]: another problem that gets easier if you read all questions first.

**Takeaway:** large values are no problem if only their order counts. Sort them, use the rank, and count.

## 13. 60-second revision card

**Key insight:** a question is "employees with at most b" minus "employees with at most a − 1". Only the order of the salaries matters, so at most n + q ranks are enough.

**Invariant:** before each query, the counter of each rank is the number of employees who earn this salary now.

**Complexity:** O((n + q) log(n + q)) time, O(n + q) space.

**Code skeleton:**

```java title="Salary Queries with ranks and a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), q = Integer.parseInt(st.nextToken()), size = 0;
        int[] salary = new int[n + 1], values = new int[n + q], u = new int[q], v = new int[q];
        boolean[] ask = new boolean[q];
        st = new StringTokenizer(in.readLine());
        for (int k = 1; k <= n; k++) values[size++] = salary[k] = Integer.parseInt(st.nextToken());
        for (int i = 0; i < q; i++) {
            st = new StringTokenizer(in.readLine());
            ask[i] = st.nextToken().equals("?");
            u[i] = Integer.parseInt(st.nextToken());
            v[i] = Integer.parseInt(st.nextToken());
            if (!ask[i]) values[size++] = v[i];
        }
        values = Arrays.copyOf(values, size);               // repeated values do no harm here
        Arrays.sort(values);

        int[] tree = new int[values.length + 1];
        for (int k = 1; k <= n; k++) add(tree, upTo(values, salary[k]), 1);
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            if (ask[i]) {
                out.append(sum(tree, upTo(values, v[i])) - sum(tree, upTo(values, u[i] - 1))).append('\n');
            } else {
                add(tree, upTo(values, salary[u[i]]), -1);
                salary[u[i]] = v[i];
                add(tree, upTo(values, v[i]), 1);
            }
        }
        System.out.print(out);
    }

    static void add(int[] tree, int i, int change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    static int sum(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    /** How many known salaries are at most value. */
    static int upTo(int[] values, int value) {
        int lo = 0, hi = values.length;
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (values[mid] <= value) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }
}
```

The skeleton keeps repeated values in the list. This is allowed: `upTo` always returns the last index of equal salaries, so equal salaries still share one counter. The list is only a little longer.

**Main traps:**

- Collect the new salaries of all changes too.
- Use a − 1 for the lower limit.
- Take out the old salary before you overwrite it.
- a and b need a search that works for unknown numbers.

**What to say in one breath:** "I count employees per salary. The salaries go up to a billion, but only 400,000 of them occur, so I read everything first and use ranks. A Fenwick tree over the ranks stores the counts. A change is minus one at the old rank and plus one at the new one. A question is the sum up to b minus the sum up to a − 1, with both ranks found by binary search. Log n for each query."
