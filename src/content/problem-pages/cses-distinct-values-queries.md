---
problemId: cses-distinct-values-queries
title: Distinct Values Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/1734
difficulty: medium
patterns: [range-queries, offline-queries, fenwick-tree, mos-algorithm]
relatedLessons: [a12-fenwick, a12-segment-trees, a3-comparator-sorting, b1-array-sort, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get an array with n numbers and q questions. Each question names a range of places, from a to b. How many different values stand in this range? A value that occurs several times in the range counts once.

**Example 1** (the CSES example)

```text
Input                 Output
5 3                   2
3 2 3 1 2             3
1 3                   3
2 4
1 5
```

The places 1 to 3 hold 3, 2, 3. These are two different values, 2 and 3. The places 2 to 4 hold 2, 3, 1: three values. The whole array also has only the values 1, 2 and 3.

**Example 2** (an extra example)

```text
Input                 Output
6 5                   3
4 1 4 4 2 1           3
2 5                   1
1 6                   2
3 4                   1
1 3
5 5
```

The places 2 to 5 hold 1, 4, 4, 2, so there are three different values. The places 3 and 4 both hold a 4: one value.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ x_i ≤ 10^9 for all values.
- 1 ≤ a ≤ b ≤ n for each question.
- The array never changes.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One question is easy. The difficulty is that the answers for two neighbouring ranges can't be added.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. How many values does it look at for n = q = 200,000?
3. Take the array `4 1 4 4 2 1`. Count the different values in the left half, in the right half, and in the whole array. Why doesn't the sum fit?
4. Suppose that all questions had the same right end. Could you prepare the array for them?
5. Test with both examples, with equal values only, and with several questions that end at the same place.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A value can stand at many places of the range, but it must count once. So choose one of these places to speak for the value. If the right end of the range is fixed, one choice works for every left end. Which place is it?

> [!HINT] Hint 2: the kind of tool you need
> You don't have to answer the questions in the order of the input. Read all of them, put them into a better order, and print the answers in the old order at the end. Then you also need a structure that switches single places on and off and counts the active places in a range.

> [!HINT] Hint 3: almost the whole plan
> Move the right end from 1 to n. Keep a mark at the last place of every value seen so far: when a value comes again, its mark moves from the older place to the new one. Keep the marks in a Fenwick tree. After the step for place b, answer all questions that end at b: the answer is the number of marks at the places a to b.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, 3, 3
- [ ] Example 2 gives the answers in the order of the input, not in my own order
- [ ] An array with equal values only gives 1 for every question
- [ ] Several questions with the same right end all get an answer
- [ ] I can say why no value is counted twice, and why none is missing

## 3. Interview script: understand the problem (≈3 min)

**Me:** So I count values, not places. If a 4 stands three times in the range, it counts once?

**Interviewer:** Yes.

**Me:** Not "values that occur exactly once"? The 4 still counts, even though it is repeated?

**Interviewer:** Right. Every value that occurs at least once in the range counts one.

**Me:** Let me do Example 2 by hand, and check whether I can put answers together.

```text
place     1   2   3 | 4   5   6
value     4   1   4 | 4   2   1

places 1-3:  {4, 1}       2 different values
places 4-6:  {4, 2, 1}    3 different values
places 1-6:  {4, 1, 2}    3 different values, not 2 + 3 = 5
```

**Me:** The 4 and the 1 stand in both halves, so adding counts them twice. That is the difference to sums and minimums. I can't combine two parts if I only know their counts. Does the array change between the questions?

**Interviewer:** No, it stays the same.

**Me:** And do I have to answer each question before I see the next one?

**Interviewer:** No. You get the whole input at once. Only the output must be in the order of the input.

**Me:** Good, that gives me the freedom to change the order. I will use it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | n · q = 4 · 10^10 is too much. A question may cost some hundred steps, better some ten. |
| Values up to 10^9 | I can't use a value as an array index. At most n different values occur, so I can number them. |
| a ≤ b | No range is empty, so each answer is at least 1. |
| The array never changes | I can prepare things once. |
| Time limit 1 s | 600,000 numbers must be read quickly, and the output needs one buffer. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A repeated value counts once | I need one place per value that is counted, and all other places must be ignored. |
| All questions are known at the start | I can answer them in any order. |
| The output follows the order of the input | I must remember the number of each question. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same question may come twice | Nothing forbids it. Each one gets its own line. |
| Many questions may end at the same place | I must keep a list of questions per place, not a single one. |

### Edge cases I will keep in mind

- One place.
- All values equal.
- All values different, and a range with one place.
- Several questions with the same right end.
- The same question twice.
- The limits 1 and 10^9 as values.

## 4. Think out loud: from first idea to best solution

> "A set per question is the direct way, but long ranges cost too much. Two questions with similar ranges share most of their work, so a good order of the questions helps. Even better: if I fix the right end, each value has one natural representative, the last place where it stands. Then a question is only a count of marked places."

### Approach 1: A set for each question (too slow)

#### What I say out loud

> "For a question, I put all values from a to b into a hash set. A set keeps each value once. Its size is the answer."

#### Intuition

This is the statement written as code. The set does the removal of repetitions for me.

#### Algorithm

1. Read the array.
2. For each question, start with an empty set.
3. Add the values at the places a to b.
4. Print the size of the set.

#### Why it is correct

A set contains each value at most once, and every value of the range is added. So the size is the number of different values in the range.

#### Dry run

Example 2, array `4 1 4 4 2 1`.

| Question | Values in the order they are added | New ones | Set at the end | Answer |
|---|---|---|---|---|
| 2 5 | 1, 4, 4, 2 | 1, 4, 2 | {1, 2, 4} | 3 |
| 1 6 | 4, 1, 4, 4, 2, 1 | 4, 1, 2 | {1, 2, 4} | 3 |
| 3 4 | 4, 4 | 4 | {4} | 1 |
| 1 3 | 4, 1, 4 | 4, 1 | {1, 4} | 2 |
| 5 5 | 2 | 2 | {2} | 1 |

The question `1 6` reads the places 2 to 5 again, although the question before has read exactly these places.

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
            int a = next(in), b = next(in);
            out.append(scan(x, a, b)).append('\n');
        }
        System.out.print(out);
    }

    /** How many different values stand at the places a to b. */
    static int scan(int[] x, int a, int b) {
        Set<Integer> seen = new HashSet<>();
        for (int i = a; i <= b; i++) {
            seen.add(x[i]);
        }
        return seen.size();
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` reads one number after another, much faster than `Scanner`. All values are at most 10^9, so the `double` that it uses inside holds them exactly. The answers go into one `StringBuilder`.

#### Time complexity

**O(n · q)** expected, assuming that the hash codes spread well. A question adds b − a + 1 values, up to n. For 200,000 questions about nearly the whole array, that is about 4 · 10^10 additions to a set. By the rough rule of 10^8 simple steps per second, this takes minutes, and an addition to a hash set is not a simple step. On my laptop, 200 such questions about 200,000 different values took 2.8 seconds (one run).

If hash codes collide, a set operation is slower. `HashSet` in current Java turns a crowded bucket into a balanced tree, which limits the damage for `Integer` keys. That is how it is implemented, not a promise of the API.

#### Space complexity

**O(n)** for the set. The array and the output are not counted, here and in all other approaches.

#### The bridge to the next approach

> "The ranges 2 to 5 and 1 to 6 differ by two places, but I started from nothing for the second one. If I keep the state of the last range, I can move its borders. One new place comes in, or one place goes out. A set isn't enough for that: when a 4 leaves, I must know whether another 4 is still there. So I count how often each value occurs. And I may choose the order of the questions, so that the borders move as little as possible."

### Approach 2: Move two borders, questions sorted in blocks (Mo's algorithm)

#### What I say out loud

> "I keep a window with a counter per value, and the number of counters that are not zero. Moving a border by one place is one counter change. In the order of the input, the borders could jump across the whole array each time. So I sort the questions first: by the block of their left end, and inside a block by the right end. Then the right border walks steadily, and the left border stays near."

#### Intuition

Reading all questions first, answering them in a better order, and printing the answers in the old order is called working **offline**. This special order for two moving borders is called **Mo's algorithm**.

The left ends are cut into blocks. In Example 2, a block has 2 places:

```text
place            1   2 | 3   4 | 5   6
value            4   1 | 4   4 | 2   1
block of a         0   |   1   |   2

question 4: 1-3  [ . . ]                    block 0, b = 3
question 1: 2-5      [ . . . ]              block 0, b = 5
question 2: 1-6  [ . . . . . ]              block 0, b = 6
question 3: 3-4          [ . ]              block 1
question 5: 5-5                  []         block 2
```

Notice the first three lines. The right end only grows: 3, 5, 6. The left end goes 1, 2, 1. It never leaves its block. With this order, the borders move 15 places in total. In the order of the input it would be 21. For large inputs the difference is huge.

A small trick is included: in blocks with an odd number, the right ends are sorted downwards. The right border is far on the right when a block ends. So the next block starts there and comes back.

#### Algorithm

1. Give equal values the same small number (`id`), from 1 to at most n. Then the counters fit into an array.
2. Choose the block width n / √q.
3. Sort the questions by block of a, then by b: upwards in even blocks, downwards in odd blocks.
4. Keep a window `left..right`, the array `count`, and `distinct`, the number of ids with a count above 0.
5. For each question, move the two borders one place at a time. If a count goes from 0 to 1, raise `distinct`. If it goes from 1 to 0, lower it.
6. Store `distinct` as the answer of this question. Print all answers at the end.

#### Why it is correct

**Invariant:** after the four loops, `count[v]` is the number of places in `left..right` with id v, and `distinct` is the number of ids with a count above 0. Each step changes the window by one place and repairs exactly the one counter that is affected.

When the loops are done, `left` = a and `right` = b. So `distinct` is the number of different values from a to b. The order of the questions doesn't matter for this argument. It only matters for the speed. The number i of the question is a part of the sort key, so each answer goes to the right line.

#### Dry run

Example 2. The ids are 3, 1, 3, 3, 2, 1, because the sorted values 1, 2, 4 get the numbers 1, 2, 3. `+p` means that place p comes in, `−p` that it goes out.

| Question | Block of a | Moves | Counts of the ids 1, 2, 3 | `distinct` |
|---|---|---|---|---|
| 4: 1 3 | 0 | +1 +2 +3 | 1, 0, 2 | 2 |
| 1: 2 5 | 0 | +4 +5 −1 | 1, 1, 2 | 3 |
| 2: 1 6 | 0 | +1 +6 | 2, 1, 3 | 3 |
| 3: 3 4 | 1 | −1 −2 −6 −5 | 0, 0, 2 | 1 |
| 5: 5 5 | 2 | +5 −3 −4 | 0, 1, 0 | 1 |

In the second row, one 4 leaves with place 1. The count of id 3 is still 2, so `distinct` doesn't go down. Sorted back by the number of the question, the output is `3 3 1 2 1`.

#### Java code

```java title="Approach 2: move two borders, questions sorted in blocks"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] id = new int[n + 1];                          // equal values get the same small number
        for (int i = 1; i <= n; i++) id[i] = next(in);
        toRanks(id);
        int[] a = new int[q], b = new int[q];
        long[] order = new long[q];
        int width = Math.max(1, (int) (n / Math.sqrt(q)));  // places per block
        for (int i = 0; i < q; i++) {
            a[i] = next(in);
            b[i] = next(in);
            long block = (a[i] - 1) / width;
            long right = block % 2 == 0 ? b[i] : n - b[i];  // even blocks: b goes up, odd blocks: b goes down
            order[i] = block << 40 | right << 20 | i;
        }
        Arrays.sort(order);

        int[] count = new int[n + 1];                       // count[v] = how often id v is in the window
        int[] answer = new int[q];
        int left = 1, right = 0, distinct = 0;              // the window is left..right, empty at first
        for (long key : order) {
            int i = (int) (key & ((1 << 20) - 1));          // the number of the question
            while (left > a[i]) {
                if (count[id[--left]]++ == 0) distinct++;
            }
            while (right < b[i]) {
                if (count[id[++right]]++ == 0) distinct++;
            }
            while (left < a[i]) {
                if (--count[id[left++]] == 0) distinct--;
            }
            while (right > b[i]) {
                if (--count[id[right--]] == 0) distinct--;
            }
            answer[i] = distinct;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    /** Replaces each value at the places 1 to n by its place in the sorted order. Equal values stay equal. */
    static void toRanks(int[] x) {
        int[] sorted = Arrays.copyOfRange(x, 1, x.length);
        Arrays.sort(sorted);
        int m = 0;                                          // number of different values
        for (int v : sorted) if (m == 0 || sorted[m - 1] != v) sorted[m++] = v;
        for (int i = 1; i < x.length; i++) x[i] = Arrays.binarySearch(sorted, 0, m, x[i]) + 1;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The sort key packs three numbers into one `long`: the block, the right end, and the number of the question. Each of the last two gets 20 bits, and 200,000 < 2^20. So an ordinary sort of `long` values gives the right order, without a comparator and without objects.

#### Time complexity

**O(n log n + q log q + n√q)** in the worst case. With the width n / √q:

- The left border moves less than one width per question inside a block, together at most q · n / √q = n√q. Changing to later blocks costs at most about 2n more.
- The right border walks at most n places per block, and there are about √q blocks: again about n√q.

For n = q = 200,000, n√q is about 9 · 10^7. I counted the moves: 74,698,856 for random questions, and 89,261,576 when the left ends jump between the two ends of their blocks. In the order of the input, the random questions would need 21,292,575,213 moves.

A move is very cheap, so on my laptop the whole program took between 0.2 and 0.6 seconds for large inputs, with JDK 17. This is one laptop, and other programs were running. On a judge with a limit of 1 second, I would not feel safe.

#### Space complexity

**O(n + q)** for the ids, the counters, the sort keys and the answers.

#### The bridge to the next approach

> "Now I have about 450 moves per question. The reason is that I need an exact window for both borders. Can I get rid of one border? If I sort by the right end only, the right border walks through the array once. Then I need a structure that knows the answer for every left end at the same time. For a fixed right end, each value should be counted at one single place, and this place must work for all left ends. The first place in the range depends on a. But the last place before the right end does not."

### Approach 3: Marks at the last places and a Fenwick tree (recommended)

#### What I say out loud

> "I walk with the right end through the array. Each value has one mark, at the last place where I have seen it. If the value comes again, the mark moves there. A question from a to the current place is the number of marks from a on. I keep the marks in a Fenwick tree, so moving a mark and counting marks both take log n steps."

#### Intuition

Fix the right end at place 5 of Example 2. Which values are in the range from a to 5? A value is in it if its last place up to 5 is not before a.

```text
place               1    2    3    4    5
value               4    1    4    4    2
last place?              ^         ^    ^
                         1         4    2

a = 1:   marks from 1 on: places 2, 4, 5      3 different values
a = 3:   marks from 3 on: places 4, 5         2 different values
a = 5:   marks from 5 on: place 5             1 different value
```

Notice that the marks are the same for all three left ends. The 4 stands at three places, but only place 4 has a mark. So nobody counts it twice.

Now the right end goes to place 6, where the second 1 stands. The mark of the 1 moves from place 2 to place 6. All other marks stay.

This only works if the right end never goes back. So the questions are sorted by their right end:

```mermaid title="Example 2: the questions in a new order, the answers in the old one"
flowchart LR
    I["input: q1 2–5, q2 1–6, q3 3–4, q4 1–3, q5 5–5"] --> A["b = 3: q4 = 2"]
    A --> B["b = 4: q3 = 1"]
    B --> C["b = 5: q5 = 1, q1 = 3"]
    C --> D["b = 6: q2 = 3"]
    D --> O["output q1 to q5: 3 3 1 2 1"]
```

Notice that q4 is answered first but printed fourth. The array `answer` puts each result into its own line.

The marks change, and I need sums over ranges of marks. A [[a12-fenwick|Fenwick tree]] does both: one array, where `tree[i]` holds the sum of a block that ends at i, and the length of the block is the lowest 1 bit of i. [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] builds it from the beginning.

#### Algorithm

1. Give equal values the same id, as before.
2. Make a list of questions for each right end: `first[b]` is one question, `more[i]` the next one with the same end.
3. For `right` from 1 to n:
   1. If the id at `right` has been seen before, take its mark away from the old place. Otherwise there is one more mark in total.
   2. Set a mark at `right`, and remember `right` as the last place of this id.
   3. For each question that ends at `right`: the answer is all marks minus the marks at the places 1 to a − 1.
4. Print the answers in the order of the input.

#### Why it is correct

**Invariant:** after the steps 1 and 2 for `right`, there is a mark at place p if and only if p is the last place of its value among the places 1 to `right`. The new place is the last one of its value, so it gets the mark. The old last place of the same value loses it. For all other values, nothing changes.

Now take a question from a to b, at the moment `right` = b.

- **No value is missing.** If a value stands somewhere in a..b, then its last place up to b is at least that place. So it is also in a..b, and it has a mark.
- **No value is counted twice.** Each value has exactly one mark.
- **Nothing foreign is counted.** A mark at a place from a to b stands on a value of this range.

So the number of marks from a to b is the number of different values. There are no marks behind b yet. That's why "all marks minus the marks before a" is enough.

**The 30-second version to say to the interviewer:**

> "I sort the questions by their right end and move the right end through the array. Each value has a mark at the last place where it occurred so far. A value is in the range from a to b exactly if its last place up to b is at least a. So the answer is the number of marks from a on. When a value comes again, I move its mark. A Fenwick tree does the moves and the counts in log n, and everything together is n plus q times log n."

#### Dry run

Example 2, with the ids 3, 1, 3, 3, 2, 1.

| `right` | id | Older mark | Marks at places 1–6 | `tree[1..6]` | `marks` | Questions that end here |
|---|---|---|---|---|---|---|
| 1 | 3 | none | 1 0 0 0 0 0 | 1 1 0 1 0 0 | 1 | |
| 2 | 1 | none | 1 1 0 0 0 0 | 1 2 0 2 0 0 | 2 | |
| 3 | 3 | leaves place 1 | 0 1 1 0 0 0 | 0 1 1 2 0 0 | 2 | q4, a = 1: 2 − 0 = 2 |
| 4 | 3 | leaves place 3 | 0 1 0 1 0 0 | 0 1 0 2 0 0 | 2 | q3, a = 3: 2 − 1 = 1 |
| 5 | 2 | none | 0 1 0 1 1 0 | 0 1 0 2 1 1 | 3 | q5, a = 5: 3 − 2 = 1; q1, a = 2: 3 − 0 = 3 |
| 6 | 1 | leaves place 2 | 0 0 0 1 1 1 | 0 0 0 1 1 2 | 3 | q2, a = 1: 3 − 0 = 3 |

At `right` = 4, the mark of the 4 moves from place 3 to its neighbour. The question from 3 to 4 finds only one mark, although both places hold a 4.

#### Java code

```java title="Approach 3: marks at the last places and a Fenwick tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] id = new int[n + 1];                          // equal values get the same small number
        for (int i = 1; i <= n; i++) id[i] = next(in);
        toRanks(id);
        int[] a = new int[q];
        int[] first = new int[n + 1];                       // first[b] = a question that ends at b, -1 = none
        int[] more = new int[q];                            // more[i] = the next question with the same end
        Arrays.fill(first, -1);
        for (int i = 0; i < q; i++) {
            a[i] = next(in);
            int b = next(in);
            more[i] = first[b];
            first[b] = i;
        }

        int[] tree = new int[n + 1];                        // Fenwick tree over the marks
        int[] last = new int[n + 1];                        // last[v] = last place of id v so far, 0 = none
        int[] answer = new int[q];
        int marks = 0;                                      // number of marks = different values so far
        for (int right = 1; right <= n; right++) {
            int old = last[id[right]];
            if (old > 0) add(tree, old, -1);                // the mark leaves the older place
            else marks++;
            add(tree, right, 1);
            last[id[right]] = right;
            for (int i = first[right]; i >= 0; i = more[i]) {
                answer[i] = marks - sum(tree, a[i] - 1);    // marks at the places a to right
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    static void add(int[] tree, int i, int change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    /** The number of marks at the places 1 to i. */
    static int sum(int[] tree, int i) {
        int sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    /** Replaces each value at the places 1 to n by its place in the sorted order. Equal values stay equal. */
    static void toRanks(int[] x) {
        int[] sorted = Arrays.copyOfRange(x, 1, x.length);
        Arrays.sort(sorted);
        int m = 0;                                          // number of different values
        for (int v : sorted) if (m == 0 || sorted[m - 1] != v) sorted[m++] = v;
        for (int i = 1; i < x.length; i++) x[i] = Arrays.binarySearch(sorted, 0, m, x[i]) + 1;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

There is no sort of the questions. The lists `first` and `more` collect the questions per right end, which gives the same order in O(n + q).

#### Time complexity

**O((n + q) log n)** in the worst case. Sorting the values takes O(n log n). For each place there are at most two updates, and for each question one sum. Each of them takes at most 18 steps, since 200,000 < 2^18.

In counted runs with n = q = 200,000 and random questions, the updates wrote 1,856,000 entries of the tree if all values differ, and 3,706,486 with 1,000 different values. The sums read about 1,657,000 entries. That's a few million steps, compared to 75 million for Mo's algorithm. My laptop needed about 0.2 seconds for the whole program.

#### Space complexity

**O(n + q)**: ids, tree, last places, the lists of questions and the answers. Each array has at most 200,001 entries.

#### The bridge to the next approach

> "This is my answer. It has one condition: I know all questions before I answer the first one. If each question must be answered at once, I can't choose the order. Then I'd have to keep the state for every right end. Copying it n times is too much memory, but two neighbouring states differ very little, so they can share almost everything."

### Alternative: Answer each question at once with a persistent tree

#### What I say out loud

> "For each place, I store the previous place with the same value, or 0. In a range from a to b, a place holds the first copy of its value exactly if its previous place is before a. So I count the places from a to b whose previous place is smaller than a. For that I build a tree of these numbers for each b, and all trees share their common parts."

#### Intuition

Example 2 with the previous places:

```text
place          1   2   3   4   5   6
value          4   1   4   4   2   1
previous       0   0   1   3   0   2

question 2-5:  previous of the places 2-5:  0, 1, 3, 0
               smaller than 2:              0, 1,    0     3 values
```

Notice the 3. Its place holds a 4, and the 4 before it at place 3 is inside of the range, so this place isn't counted.

For each i there is a tree that contains the numbers `previous[1]` to `previous[i]`, with a count for each half, quarter and so on of the possible numbers. The tree for i differs from the tree for i − 1 only on one way from the root to a leaf. Only this way is copied. Such a structure, where all old versions stay usable, is called **persistent**. [[cses-range-queries-and-copies|Range Queries and Copies]] explains it step by step.

```mermaid title="The trees for i = 5 and i = 6 of Example 2 share one part"
flowchart TD
    R5["tree 5, numbers 0–7: 5"] --> A5["0–3: 5"]
    R6["tree 6, numbers 0–7: 6"] --> A6["0–3: 6"]
    A5 --> B["0–1: 4"]
    A6 --> B
    A5 --> C5["2–3: 1"]
    A6 --> C6["2–3: 2"]
```

Notice the box "0–1: 4". Both trees point to it. Tree 6 adds the number 2, so only the boxes on the way to 2 are new. The leaves are left out in the picture.

One more trick saves half of the work. For a place i before a, the previous place is smaller than i, so it is smaller than a as well. All a − 1 places before a are therefore counted in the tree for b. I ask only this one tree and subtract a − 1.

#### Algorithm

1. For i from 1 to n, find the previous place with the same value in a hash map.
2. Copy the way of this number from tree i − 1, with counts that are one higher. This is tree i.
3. For a question, walk down tree b and count the numbers smaller than a. At each level, if the way goes right, add the count of the left child.
4. Print this count minus (a − 1).

#### Why it is correct

Take a value that occurs in a..b. Its first place in the range has a previous place before a (or 0). Every further place of this value in the range has a previous place that is at least a. So exactly one place per value is counted.

Tree b contains the numbers of the places 1 to b. Among them, all places before a are counted too, as shown above. These are a − 1 places. What remains are the counted places in a..b.

Node 0 stands for an empty tree. Its count is 0 and both children are 0, so the walk may go through it without a special case.

#### Dry run

Example 2. The numbers `previous` are 0, 0, 1, 3, 0, 2, and the leaves cover 0 to 7.

| Question | Tree | Parts that are added | Smaller than a | Minus a − 1 | Answer |
|---|---|---|---|---|---|
| 2 5 | 5 | 0–1: 4 | 4 | 1 | 3 |
| 1 6 | 6 | 0: 3 | 3 | 0 | 3 |
| 3 4 | 4 | 0–1: 3, then 2: 0 | 3 | 2 | 1 |
| 1 3 | 3 | 0: 2 | 2 | 0 | 2 |
| 5 5 | 5 | 0–3: 5, then 4: 0 | 5 | 4 | 1 |

Here the questions are answered in the order of the input.

#### Java code

```java title="Alternative: a persistent tree over the previous places"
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
        int size = 1, levels = 0;                           // the leaves are the numbers 0 to size - 1
        while (size < n) {
            size *= 2;
            levels++;
        }
        int[] left = new int[n * (levels + 1) + 1];         // children of a node; node 0 is the empty tree
        int[] right = new int[left.length];
        int[] count = new int[left.length];
        int[] root = new int[n + 1];                        // root[i] = tree with previous[1..i]
        int nodes = 1;

        Map<Integer, Integer> last = new HashMap<>();
        for (int i = 1; i <= n; i++) {
            Integer before = last.put(next(in), i);
            int previous = before == null ? 0 : before;     // the last place with the same value, 0 = none
            int old = root[i - 1], node = nodes++;
            root[i] = node;
            count[node] = count[old] + 1;
            for (int half = size / 2; half > 0; half /= 2) {
                int child = nodes++;
                if ((previous & half) == 0) {               // left half: only this child is new
                    left[node] = child;
                    right[node] = right[old];
                    old = left[old];
                } else {                                    // right half: only this child is new
                    left[node] = left[old];
                    right[node] = child;
                    old = right[old];
                }
                node = child;
                count[node] = count[old] + 1;
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = next(in), b = next(in);
            int smaller = countBelow(left, right, count, root[b], size, a);
            out.append(smaller - (a - 1)).append('\n');
        }
        System.out.print(out);
    }

    /** How many numbers in this tree are smaller than limit. */
    static int countBelow(int[] left, int[] right, int[] count, int node, int size, int limit) {
        if (limit >= size) return count[node];
        int sum = 0;
        for (int half = size / 2; half > 0; half /= 2) {
            if ((limit & half) == 0) {
                node = left[node];
            } else {
                sum += count[left[node]];                   // the whole left half is smaller
                node = right[node];
            }
        }
        return sum;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

If `limit` is equal to `size`, all numbers are smaller, because every previous place is at most n − 1. Then the count of the root is the result.

#### Time complexity

**O((n + q) log n)**, plus the hash map with O(n) expected, assuming that the hash codes spread well. Each place creates 19 nodes for n = 200,000, and each question walks down 18 levels. My laptop needed between 0.2 and 0.4 seconds.

#### Space complexity

**O(n log n)**. For n = 200,000 the program creates 3,800,000 nodes. With three `int` arrays, that is about 46 MB. Approach 3 needs only a few megabytes.

## 5. Comparison table

n = length of the array, q = number of questions.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. A set per question | O(n · q) | O(n · q) set operations, slower if hash codes collide | O(n) |
| 2. Two borders, sorted in blocks | O(n log n + q log q + n√q) | O(n log n + q log q + n√q) | O(n + q) |
| 3. Last places and Fenwick tree | O((n + q) log n) | O((n + q) log n) | O(n + q) |
| Alternative: persistent tree | O((n + q) log n) | O((n + q) log n), slower map operations if hash codes collide | O(n log n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. A set per question | Short, no preparation, works online | Up to 4 · 10^10 set operations | If the ranges are short or there are few questions |
| 2. Two borders, sorted in blocks | Works for many other questions about ranges, for example how often the most frequent value occurs | Offline, about 450 moves per question | If a value can be updated when one place comes or goes, but no better idea is found |
| 3. Last places and Fenwick tree | Fast, little memory, short code | Offline, made for this one question | The answer in an interview |
| Alternative: persistent tree | Answers each question at once | More memory, more code | If the next question is only known after the last answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The idea fits into one sentence: count each value at its last place. The code is a loop with a Fenwick tree.

**Is Mo's algorithm a good answer too?** Yes, if you say what it costs. It is a general method, and many candidates know it. In my runs it was fast enough, but it does about 14 to 21 times as many steps as the tree in my counted runs. Offer it first if the idea with the last places doesn't come.

**Is it optimal?** In the worst case, a correct program must read essentially the whole input, so Ω(n + q) is a lower bound. Approach 3 is a factor of log n above it. I don't claim that nothing faster exists. For these limits, the reading already takes a good part of the time.

**When another one is better in practice:** if questions arrive one by one, the persistent tree is right. If an approximate count is enough, as in web statistics, there are small summaries that can be combined, such as HyperLogLog. They give estimates, not exact answers.

**Where to stop:** after Approach 3. Describe the online version in two sentences.

## 7. Interview script: code it and test it

### What I say while coding

> "First I give the values small numbers. I only care about equal or not equal, so sorting and a binary search are enough."

> "I don't sort the questions. I hang them on their right end, in a linked list made of two arrays. `first` starts with −1, because question 0 exists."

> "In the loop, the mark moves before I answer. The question includes its right end, so the current place must already count."

> "I subtract the marks up to a − 1, not up to a. Place a belongs to the range."

> "I store the answers under the number of the question and print them after the loop."

### Testing out loud

**A normal case, Example 1:** the values 3 2 3 1 2 get the ids 3 2 3 1 2. At `right` = 3, the mark of the 3 moves from place 1 to place 3, and there are 2 marks. Question 1 is 2 − 0 = 2. At `right` = 4 there are 3 marks at the places 2, 3, 4, so question 2 is 3 − 0 = 3. At `right` = 5, the mark of the 2 moves to place 5, and question 3 is 3 − 0 = 3. It prints `2`, `3`, `3`. Correct.

**One place, `7` with `1 1`:** one mark, 1 − 0. It prints `1`. Correct.

**All values equal, `5 5 5 5` with `1 4` and `2 3`:** the single mark walks along. At `right` = 3, only place 3 has a mark: 1 − 0. At `right` = 4 the same: 1 − 0. It prints `1` and `1`. Correct.

**All values different, `9 8 7 6` with `1 4` and `3 3`:** no mark ever leaves. At `right` = 3, there are 3 marks, 2 of them before place 3: 3 − 2 = 1. At the end 4 − 0 = 4. It prints `4` and `1`. Correct.

**The same right end, `1 2 1 2` with `1 4`, `2 4`, `3 4`, `4 4`:** all four are answered at `right` = 4, with marks at the places 3 and 4. The program handles them in the order 4, 3, 2, 1: 2 − 1, 2 − 0, 2 − 0, 2 − 0. It prints `2`, `2`, `2`, `1`. Correct.

**The same question twice, `4 4 6` with `1 2`, `1 2`, `1 3`:** both copies are in the list of place 2, and both get 1 − 0. The last one gets 2 − 0. It prints `1`, `1`, `2`. Correct.

**The limits, `1000000000 1 1000000000` with `1 3` and `2 3`:** the ids are 2, 1, 2. At `right` = 3, the marks are at the places 2 and 3. It prints `2` and `2`. Correct.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They are tiny: 100 places with 100 questions, and one place with 10 questions. So I also compared the programs with a plain pair-by-pair count on 1,500 random arrays. All except Approach 1 also ran on arrays with n = q = 200,000 and a known structure.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Count values once; no changes; all questions known |
| Set per question | 4 min | Cost n · q, and why counts of two halves can't be added |
| Better order | 8 min | Mo's algorithm as an idea, about n√q moves |
| Last places | 8 min | Fixed right end, one mark per value, the proof |
| Code | 10 min | Ids, lists per right end, tree, answers |
| Test | 5 min | Example 2 with the marks drawn |
| Challenges and follow-ups | 5 min | Online version, changes |
| Reserve | 1 min | |

**Where the time should go:** into the sentence "a value is in the range exactly if its last place up to b is at least a". If the interviewer agrees with it, the rest is standard code.

**If you get stuck:**

1. Fix one right end and write down the answers for all left ends. For `4 1 4 4 2` they are 3, 3, 2, 2, 1. Look where the number goes down. These are the last places.
2. If you can't find the marks, write Mo's algorithm. It needs only counters, and you can say honestly that it costs about 10^8 moves.
3. If you forgot the Fenwick tree, use blocks of about √n places with the number of marks in each block. The rest of the program stays the same.

## 9. Interviewer challenges

### About the idea

#### Why can't a segment tree store the number of different values per block?

**What they are testing:** whether you know what makes a value fit for such a tree.

**How to reason:** a parent must be computed from its two children. Try it with an example where the same value is in both.

**What I say:** "Because two counts don't tell me the count of both parts together. In `4 1 4 | 4 2 1`, the halves have 2 and 3 different values, and the whole has 3. In `4 1 4 | 5 2 3`, the halves also have 2 and 3, but the whole has 5. Same counts below, different counts above. So the parent can't be computed. With the marks, I count places instead of values, and places can be added."

**Nuance:** a node could store its whole set of values. Then merging is possible, but a question would have to merge large sets, which is as slow as the first approach in the worst case.

#### Why the last place, and not the first one?

**What they are testing:** whether the choice is understood or learned by heart.

**How to reason:** which end is fixed while I answer, and which one is different for each question?

**What I say:** "The right end is fixed, and left ends are arbitrary. A mark must be inside of the range whenever the value is. If I mark the first place, a range that starts later loses the value. In Example 1 the 2 stands at the places 2 and 5. For the range 3 to 5, the first place is outside, but the last place is inside. By symmetry, I could also walk from right to left with the left end. Then the first place is the right choice."

**Nuance:** I tried a version that leaves the mark at the first place. It prints `2 2 3` for Example 1 instead of `2 3 3`.

### About the order of the questions

#### In Mo's algorithm, does it matter which border you move first?

**What they are testing:** whether you see that the window can be broken for a moment.

**How to reason:** go from the window 1 to 1 to the window 5 to 5, and shrink first. What do the counters do?

**What I say:** "If I move the left border first, it runs past the right border. Then I take out places that never came in, and some counters go to −1. With plain counters that repairs itself: later the place comes in and the counter is 0 again. And `distinct` only changes between 0 and 1. I tested the other order, and the answers were the same. But I prefer to grow first and shrink afterwards. Then the window is always real, and the same code also works with structures that can't go below zero."

**Nuance:** an example of such a structure is an array "how many values occur exactly c times", as in a question about the most frequent value. An index of −1 would crash there.

#### What if I send you the questions one at a time?

**What they are testing:** whether you know the condition behind the offline order.

**How to reason:** the state for the right end b is needed again after I have moved on. How can it be kept?

**What I say:** "Then I need the state for every right end. I store it as a tree over the previous places and copy only one way per step, 19 nodes for this n. A question walks down one of these trees. It's the same O(log n), but with about 46 MB instead of a few."

**Nuance:** a sorted list per node of a segment tree also works, with less thinking about versions, but with log² n steps per question.

## 10. Follow-up questions the interviewer might ask

**"The array can change between the questions."**
Then the time becomes a third border. Mo's algorithm can be extended with it, about O(n^(5/3)) moves if n and q are similar. Another way is to count pairs (place, previous place) with a structure for two conditions, offline in O((n + q) log² n). O(n + q) space. If the question is only whether all values differ, it's much easier: see [[cses-distinct-values-queries-ii|Distinct Values Queries II]].

**"Return the sum of the different values, not their number."**
Put the value into the tree instead of a 1 at the last place. The sum can be 200,000 · 10^9 = 2 · 10^14, so it needs `long`. O((n + q) log n) time, O(n + q) space.

**"Count the values that occur at least twice in the range."**
Mark the second to last place of each value instead of the last one. A value occurs twice in a..b exactly if this place is at least a. O((n + q) log n) time, O(n + q) space.

**"How often does the most frequent value occur?"**
There is no single place that can speak for a value now. Mo's algorithm works with one more array, which counts how many values occur exactly c times. O(n log n + q log q + n√q) time, O(n + q) space.

**"All ranges have the same length k."**
Then it's a window that slides once over the array, with a counter per value: O(n) expected with a hash map, O(k) space for it. See [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding the counts of blocks.** A value in two blocks is counted twice. In Example 2, the two halves have 2 and 3 different values, but the whole array has 3.
- **Marking the first place of each value.** A range that starts behind this place misses the value. Example 1 gives `2`, `2`, `3` instead of `2`, `3`, `3` (verified).
- **Sorting the questions for Mo's algorithm only by a.** Then b can jump by up to n for each question. The answers are right, but the number of moves is not limited by n√q any more.
- **Believing that offline means "sorted input".** The questions come in any order. The program brings them into its own order.

### Implementation mistakes

> [!MISTAKE] Not taking away the older mark
> If the old marks stay and each place has one, the program counts places, not values. Example 1 prints `3`, `3`, `5` instead of `2`, `3`, `3` (verified).

- **Subtracting the marks up to a instead of a − 1.** Place a is lost if it has a mark. Example 1 prints `2`, `2`, `3` (verified). The first answer is right by luck, because place 1 has lost its mark at that moment.
- **Printing the answers in the order in which they are found.** Example 2 prints `2 1 1 3 3` instead of `3 3 1 2 1` (verified). Example 1 doesn't show this mistake, since its right ends are already sorted.
- **Using the values as indices.** Both examples work, because their values are small. The input `9 9` with the question `1 2` stops with an `ArrayIndexOutOfBoundsException` (verified).
- **In the persistent tree: forgetting to subtract a − 1.** Example 1 prints `2`, `4`, `3` (verified). The questions with a = 1 are still right.
- **In the persistent tree: counting "at most a" instead of "smaller than a".** If the previous copy stands exactly at a, the value is counted twice. Example 1 prints `3`, `3`, `4` (verified).

## 12. Pattern recognition

**The pattern:** answer the questions in an order that you choose. Fix one end of the range by sorting. Then find one representative place for each thing you count, so that counting things becomes counting marked places.

**Signals in the problem statement:**

- Many questions about ranges, and the array never changes.
- "Distinct", "different", "at least once": the parts of a range can't be added.
- The whole input is known at the start.
- n and q around 10^5, so log n per question is fine and n per question is not.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the Fenwick tree that holds the marks.
- [[cses-range-interval-queries|Range Interval Queries]]: also offline by place, but with two halves per question.
- [[cses-distinct-values-queries-ii|Distinct Values Queries II]]: the array changes, and the question is only whether all values differ.
- [[cses-increasing-array-queries|Increasing Array Queries]]: another problem where the questions are sorted by one end.
- [[cses-distinct-colors|Distinct Colors]]: counting different values in the subtrees of a tree.
- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: one window with a fixed length.

**Takeaway:** if you may read all questions first, ask which order makes them easy. For "how many different", let the last place speak for the value.

## 13. 60-second revision card

**Key insight:** a value is in a..b exactly if its last place up to b is at least a. So the answer is the number of last places from a on.

**Invariant:** after the step for place r, exactly the last place of each value among 1..r has a mark.

**Complexity:** O((n + q) log n) time, O(n + q) space.

**Code skeleton:**

```java title="Distinct Values Queries with last places and a Fenwick tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in), marks = 0;
        int[] x = new int[n + 1], first = new int[n + 1], tree = new int[n + 1];
        int[] a = new int[q], more = new int[q], answer = new int[q];
        for (int i = 1; i <= n; i++) x[i] = next(in);
        Arrays.fill(first, -1);
        for (int i = 0; i < q; i++) {
            a[i] = next(in);
            int b = next(in);
            more[i] = first[b];                             // questions with the same right end
            first[b] = i;
        }
        Map<Integer, Integer> last = new HashMap<>();
        for (int r = 1; r <= n; r++) {
            Integer old = last.put(x[r], r);
            if (old == null) marks++;
            else add(tree, old, -1);
            add(tree, r, 1);
            for (int i = first[r]; i >= 0; i = more[i]) answer[i] = marks - sum(tree, a[i] - 1);
        }
        StringBuilder out = new StringBuilder();
        for (int v : answer) out.append(v).append('\n');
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

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton finds the last place with a hash map instead of ids. That is shorter. The map operations are O(1) expected, assuming that the hash codes spread well.

**Main traps:**

- Take the older mark away before you count.
- Move the mark first, then answer the questions for this right end.
- Subtract the marks up to a − 1.
- Print in the order of the input.

**What to say in one breath:** "I read all questions and handle them by right end. Each value has one mark, at its last place so far. When the value comes again, the mark moves. A question from a to b counts the marks from a on, because a value is in the range exactly if its last place is. The marks are in a Fenwick tree, so it's log n per place and per question."
