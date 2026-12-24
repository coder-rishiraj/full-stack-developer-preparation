---
problemId: cses-hidden-permutation
title: Hidden Permutation
source: cses
sourceUrl: https://cses.fi/problemset/task/3139
difficulty: medium
patterns: [interactive, comparison-sorting, binary-search, divide-and-conquer]
relatedLessons: [a3-merge-sort, a3-lower-upper-bounds, a3-comparator-sorting, a1-recursion, a14-deriving-optimization]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

The judge hides a **permutation** a_1, …, a_n: a row in which each of the numbers 1, 2, …, n appears exactly once. Your program has to find the whole row.

It never gets to see a number. It may only name two positions i and j, and the judge says whether a_i < a_j. At most 10,000 such questions are allowed.

This is an **interactive** problem: the program first reads n, then prints a question, reads the answer, prints the next question, and so on.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `? i j`, with 1 ≤ i, j ≤ n | "Is a_i less than a_j?" | `YES` if a_i < a_j, otherwise `NO` |
| `! a_1 a_2 … a_n` | "This is the permutation." | nothing; your program must end |

**Example 1** (the conversation from the CSES statement, n = 3)

```text
program      judge
             3
? 3 2        NO        a_3 is not less than a_2
? 3 1        YES       a_3 is less than a_1
! 3 1 2
```

The answers say a_2 < a_3 < a_1. The three numbers are 1, 2 and 3, so a_2 = 1, a_3 = 2 and a_1 = 3.

**Example 2** (an extra example, a = [4, 1, 5, 2, 3])

- Suppose that you have found out a_2 < a_4 < a_5 < a_1 < a_3.
- Then position 2 holds 1, position 4 holds 2, position 5 holds 3, position 1 holds 4 and position 3 holds 5.
- The report is `! 4 1 5 2 3`.

**What the problem statement guarantees and requires**

- 1 ≤ n ≤ 1000.
- At most 10^4 questions. The report is not a question.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends after its report. Time limit: 1 second.

## 2. Practice first: try it before reading on

Stop here if you have not solved this yet. Finding *some* way to the permutation is not hard. Staying within 10,000 questions for n = 1000 is the task.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Write the numbers 1 to 6 on cards, shuffle them, and lay them face down. Ask a friend only "is this card less than that one?". Count your questions.
3. How many pairs are there for n = 1000? Compare with 10,000.
4. Look for a question whose answer you could have known before asking it. Why did you know?
5. Write the program and count its questions for a rising, a falling and a shuffled row of 1000 numbers.

Open a hint only after five minutes without progress. After each hint, close it and try again.

> [!HINT] Hint 1: a small nudge
> You never learn a number directly. What does the complete order of the positions, from the smallest hidden number to the largest, tell you about the numbers themselves?

> [!HINT] Hint 2: the kind of tool you need
> This is sorting, and the judge is your "less than". Which ways of sorting need only about n · log₂ n comparisons?

> [!HINT] Hint 3: almost the whole plan
> Keep a list of positions. Sort its left half and its right half in the same way, then merge the two sorted halves: ask which of the two front positions holds the smaller number, and move that one to the result. At the end, the r-th position in the list holds the number r.

**Check yourself before revealing the walkthrough**

- [ ] I can say why the order of the positions is enough to know all numbers
- [ ] My program asks at most 10,000 questions for every row of 1000 numbers, and I can prove it
- [ ] It prints the numbers by position, not the positions by number
- [ ] It asks nothing for n = 1
- [ ] It flushes after every line

## 3. Interview script: understand the problem (≈3 min)

**Me:** There is a hidden permutation of 1 to n. I can compare two positions, and I have to report all values.

**Interviewer:** Right.

**Me:** I never hear a value. But if I know the full order of the positions, the smallest one must be 1, the next one 2, and so on, because every number appears once.

**Interviewer:** Good. What about the 10,000?

**Me:** For n = 1000 there are 499,500 pairs, so I can't ask about all of them. 10,000 is ten questions per position, and 2 to the 10 is 1024. That smells like n log n.

**Interviewer:** Go on. What if you ask about the same position twice, `? 4 4`?

**Me:** It's allowed by the format, and the answer would be NO, because a number isn't less than itself. It tells me nothing, so I never ask it. For two different positions the numbers differ, so NO means that the second one is smaller. There are no ties.

**Interviewer:** Correct.

**Me:** Let me do one by hand, a = [4, 1, 5, 2, 3]. `? 1 2` gives NO, so a_2 < a_1. `? 1 3` gives YES, so a_1 < a_3. Now I know a_2 < a_3 without asking. Skipping such questions is what will save me.

**Interviewer:** Exactly. Does the permutation change while you ask?

**Me:** I'd assume it is fixed.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | Small enough for O(n²) work inside the program, about a million steps. |
| At most 10^4 questions | The real limit. All pairs would be 499,500. An average of 10 questions per position is allowed. |
| Each of 1..n appears once | The order determines the values, and two positions are never equal. |
| Flush after each line | Print, flush, then read. |
| 1 second | About 9,000 short messages in each direction, and little computation. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `? i i` is answered `NO` | It is a wasted question. The program must never ask it by accident. |
| For i ≠ j, `NO` means a_j < a_i | One question orders the pair completely. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The permutation is fixed before the first question | Conclusions from earlier answers stay true, also those that I draw without asking. |

### Edge cases I will keep in mind

- n = 1: the answer is `! 1`, without any question.
- n = 2: one question decides between `1 2` and `2 1`.
- A rising row (1, 2, …, n) and a falling one (n, …, 2, 1).
- The largest n with the most expensive order: it must still stay within 10,000.

## 4. Think out loud: from first idea to best solution

> "The program's own work is almost free. I pay per question. So for each idea I count the questions for n = 1000."

Every rung uses the same helper `isLess(i, j)`: it prints `? i j`, flushes, reads one line, and returns true for `YES`. The Run panel below plays the judge. You type the hidden row, for example `a = [4, 1, 5, 2, 3]`.

### Approach 1: Compare all pairs (too many questions)

#### What I say out loud

> "The value at a position is one more than the number of smaller values. So I compare every pair once and count for each position how many others are smaller."

#### Intuition

In a permutation of 1..n, the number 4 has exactly three smaller numbers: 1, 2 and 3. So "how many are smaller than you?" is the same as "what is your value minus 1?". The place of a value in the sorted order is called its **rank**. Here the rank *is* the value.

#### Algorithm

1. Give each position the rank 1.
2. For each pair i < j, ask `? i j`. On `YES`, add 1 to the rank of j. On `NO`, add 1 to the rank of i.
3. Report the ranks.

#### Why it is correct

Each pair is asked once, and the larger one of the two gets the point. So at the end, position p has 1 plus the number of positions with a smaller number. In a permutation of 1..n, exactly a_p − 1 numbers are smaller than a_p.

#### Dry run

a = [4, 1, 5, 2, 3]. The ranks start as 1 1 1 1 1.

| Question | Answer | Who gets the point | Ranks after it |
|---|---|---|---|
| `? 1 2` | NO | position 1 | 2 1 1 1 1 |
| `? 1 3` | YES | position 3 | 2 1 2 1 1 |
| `? 1 4` | NO | position 1 | 3 1 2 1 1 |
| `? 1 5` | NO | position 1 | 4 1 2 1 1 |
| `? 2 3` | YES | position 3 | 4 1 3 1 1 |
| `? 2 4` | YES | position 4 | 4 1 3 2 1 |
| `? 2 5` | YES | position 5 | 4 1 3 2 2 |
| `? 3 4` | NO | position 3 | 4 1 4 2 2 |
| `? 3 5` | NO | position 3 | 4 1 5 2 2 |
| `? 4 5` | YES | position 5 | 4 1 5 2 3 |

Ten questions for five positions. Look at `? 2 3`: from the first two answers we already knew a_2 < a_1 < a_3.

#### Java code

```java title="Approach 1: compare all pairs (breaks the limit for n > 141)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = countSmaller(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] countSmaller(int n) throws IOException {
        int[] a = new int[n + 1];
        for (int i = 1; i <= n; i++) a[i] = 1;   // rank 1 as long as nobody smaller is known
        for (int i = 1; i <= n; i++) {
            for (int j = i + 1; j <= n; j++) {
                if (isLess(i, j)) {
                    a[j]++;                      // a[i] is one of the smaller numbers
                } else {
                    a[i]++;
                }
            }
        }
        return a;                                // rank = value in a permutation
    }

    /** Asks the judge whether a[i] < a[j]. */
    static boolean isLess(int i, int j) throws IOException {
        System.out.println("? " + i + " " + j);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(n²) questions**: exactly n(n − 1) / 2, whatever the row looks like. For n = 141 that is 9,870, which is allowed. For n = 142 it is 10,011, and for n = 1000 it is 499,500, fifty times too many. The program's own work is O(n²) too.

#### Space complexity

**O(n) auxiliary** for the ranks. They are also the output.

#### The bridge to the next approach

> "I ask questions whose answers follow from earlier ones: if a_2 is less than a_1, and a_1 is less than a_3, then a_2 is less than a_3. This property is called transitivity. To use it, I should keep what I know in a form where it can be read off: a line of positions, sorted by their hidden numbers. A new position has to find its place in that line. And in a sorted line, one question about the middle settles half of the line at once."

### Approach 2: Insert each position by halving

#### What I say out loud

> "I keep the positions seen so far in a line, the smallest hidden number first. For the next position I compare with the middle of the line. If the middle one is smaller, the new one belongs somewhere behind it, otherwise before it. Each question halves the possible places."

#### Intuition

It is how many people sort playing cards in their hand, with one difference: they compare with the middle card instead of going through the cards one by one. This is **insertion sort with [[a3-lower-upper-bounds|binary search]]**.

With 4 positions in the line, a new one has 5 possible places, called gaps here:

```text
 line (positions)      2     4     1     3
 gaps               0     1     2     3     4

 new position 5:  ask "a_1 < a_5?"   NO   -> gaps 0, 1, 2 are left
                  ask "a_4 < a_5?"   YES  -> gap 2 is left
```

Notice that two questions were enough for five gaps. The first `NO` settled the comparison with position 3 without asking.

#### Algorithm

1. Start with an empty line `order`.
2. For each position i from 1 to n:
   1. `lo = 0`, `hi` = the length of the line. The place of i is one of the gaps lo..hi.
   2. While `lo < hi`: ask whether the number at `order[mid]` is less than the one at i. `YES`: `lo = mid + 1`. `NO`: `hi = mid`.
   3. Move the positions from gap `lo` on one step to the right, and put i there.
3. The r-th position of the line holds the number r.

#### Why it is correct

**Invariant:** after round i, the line contains the positions 1..i, sorted by their hidden numbers.

Within a round, the right gap always stays in lo..hi. If `order[mid]` is smaller, then so is everything before it, and i belongs behind `mid`. If it is larger, then so is everything behind it, and i belongs at gap `mid` or before. Both updates make the range smaller, so one gap is left at the end, and inserting i there keeps the line sorted.

After the last round the line is the complete order, and the r-th smallest number of 1..n is r.

#### Dry run

a = [4, 1, 5, 2, 3]:

| i | lo | hi | mid | Question | Answer | What happens |
|---|---|---|---|---|---|---|
| 1 | 0 | 0 | – | none | – | line: 1 |
| 2 | 0 | 1 | 0 | `? 1 2` | NO | hi = 0, insert at gap 0; line: 2 1 |
| 3 | 0 | 2 | 1 | `? 1 3` | YES | lo = 2, insert at gap 2; line: 2 1 3 |
| 4 | 0 | 3 | 1 | `? 1 4` | NO | hi = 1 |
| 4 | 0 | 1 | 0 | `? 2 4` | YES | lo = 1, insert at gap 1; line: 2 4 1 3 |
| 5 | 0 | 4 | 2 | `? 1 5` | NO | hi = 2 |
| 5 | 0 | 2 | 1 | `? 4 5` | YES | lo = 2, insert at gap 2; line: 2 4 5 1 3 |

Six questions instead of ten. The line says a_2 = 1, a_4 = 2, a_5 = 3, a_1 = 4 and a_3 = 5, so the report is `! 4 1 5 2 3`.

#### Java code

```java title="Approach 2: insert each position by halving"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = insertByHalving(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] insertByHalving(int n) throws IOException {
        int[] order = new int[n];                // positions, the smallest hidden value first
        for (int i = 1; i <= n; i++) {
            int lo = 0;
            int hi = i - 1;                      // i - 1 positions are in the line already
            while (lo < hi) {
                int mid = lo + (hi - lo) / 2;
                if (isLess(order[mid], i)) {
                    lo = mid + 1;                // position i belongs behind order[mid]
                } else {
                    hi = mid;                    // position i belongs before order[mid]
                }
            }
            for (int s = i - 1; s > lo; s--) order[s] = order[s - 1];
            order[lo] = i;
        }
        int[] a = new int[n + 1];
        for (int r = 0; r < n; r++) a[order[r]] = r + 1;
        return a;
    }

    /** Asks the judge whether a[i] < a[j]. */
    static boolean isLess(int i, int j) throws IOException {
        System.out.println("? " + i + " " + j);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(n log n) questions.** The k-th position has k possible gaps, and halving k gaps needs at most log₂ k questions, rounded up. For n = 1000:

- No position needs more than 10 questions, because 2^10 = 1024 ≥ 1000. So the total is at most 10 · 1000 = 10,000, within the limit.
- The exact worst case is the sum of ⌈log₂ k⌉ for k = 1..1000, which is **8,977**. A falling row reaches it, because each new position goes to the front of the line, and with this `mid` a `NO` always leaves the larger part.
- The fewest questions were 7,987, for a rising row. The average over 300 shuffled rows was about 8,587.

Moving the positions costs O(n²) steps in total, at most 499,500 for n = 1000. That is far below a rough 10^8 simple operations per second.

#### Space complexity

**O(n) auxiliary** for the line.

#### The bridge to the next approach

> "The questions are fine now. What is left is the shifting: each insertion may move the whole line. For n = 1000 nobody would notice, but the program's work is still O(n²). And there is a second waste: I treat the new positions one at a time, although they could be sorted among themselves first. If I had two sorted lines, I could combine them by looking only at their fronts, and nothing would ever be shifted."

### Approach 3: Merge sort with the judge as "less than" (recommended)

#### What I say out loud

> "I split the positions into two halves, sort each half in the same way, and merge them. For the merge I look at the two fronts, ask which hidden number is smaller, and take that position. When one half is used up, the rest of the other half follows without questions."

#### Intuition

Two sorted lines are easy to combine: the smallest number of all must be at the front of one of them. One question finds out which. Take it away, and the same argument holds for what is left. This is **[[a3-merge-sort|merge sort]]**. The only change is that "less than" is a message to the judge.

```mermaid title="Merging for a = [4, 1, 5, 2, 3]: each box is a sorted line of positions"
flowchart TD
    A["1"] --> E["2 1 (1 question)"]
    B["2"] --> E
    C["4"] --> F["4 5 (1 question)"]
    D["5"] --> F
    G["3"] --> H["4 5 3 (2 questions)"]
    F --> H
    E --> I["2 4 5 1 3 (4 questions)"]
    H --> I
```

Notice the questions per box: a merge with m positions never needs more than m − 1 questions, since the last position is taken without one.

#### Algorithm

1. `order` = 1, 2, …, n.
2. `sort(from, to)`: if the part has fewer than two positions, it is sorted. Otherwise:
   1. Sort the left half and the right half.
   2. Copy the part. Fill it again from the two fronts: ask whether the left front is less than the right front, and take the smaller one.
   3. If one half is used up, take the rest of the other one without asking.
3. For each r, the r-th position in `order` holds the number r.

#### Why it is correct

- **A part of length 0 or 1 is sorted.**
- **Merging keeps the order.** Assume that both halves are sorted. The smallest number that has not been taken is at one of the two fronts, and the question finds it. So the result receives the positions from the smallest number to the largest.
- **It ends**, because the halves are always shorter than the part.
- **The order gives the values.** The numbers are exactly 1..n, so the r-th smallest one is r.
- **No question is wasted.** Two positions meet only in the merge where their halves come together, and after the question one of them leaves for the result. So no pair is asked twice, and `? i i` never happens.

**Why 10,000 questions are enough.** Halving 1000 positions gives parts of at most 500, 250, 125, 63, 32, 16, 8, 4, 2 and 1, so there are 10 levels of merges. On one level, every position is moved once, and every merge moves its last position for free. So a level costs fewer than 1000 questions, and ten levels cost fewer than 10,000.

**The 25-second version to say to the interviewer:**

> "I sort the positions by their hidden numbers with merge sort, and each comparison is one question. In a merge, the smallest remaining number is at one of the two fronts, so one question places one position. With 1000 positions there are 10 levels, each below 1000 questions, so I stay under 10,000. In the end the r-th position in the order holds the value r."

#### Dry run

a = [4, 1, 5, 2, 3]. The halves are the positions {1, 2} and {3, 4, 5}.

| Merge | Fronts | Question | Answer | Taken | Result so far |
|---|---|---|---|---|---|
| 1 with 2 | 1, 2 | `? 1 2` | NO | 2 | 2 |
| | 1, – | none | – | 1 | 2 1 |
| 4 with 5 | 4, 5 | `? 4 5` | YES | 4 | 4 |
| | –, 5 | none | – | 5 | 4 5 |
| 3 with 4 5 | 3, 4 | `? 3 4` | NO | 4 | 4 |
| | 3, 5 | `? 3 5` | NO | 5 | 4 5 |
| | 3, – | none | – | 3 | 4 5 3 |
| 2 1 with 4 5 3 | 2, 4 | `? 2 4` | YES | 2 | 2 |
| | 1, 4 | `? 1 4` | NO | 4 | 2 4 |
| | 1, 5 | `? 1 5` | NO | 5 | 2 4 5 |
| | 1, 3 | `? 1 3` | YES | 1 | 2 4 5 1 |
| | –, 3 | none | – | 3 | 2 4 5 1 3 |

Eight questions. For this tiny row the insertion was cheaper (six). In the worst case both need the same number, as the next part shows.

#### Java code

```java title="Approach 3: merge sort with the judge as less-than (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = mergeSorted(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] mergeSorted(int n) throws IOException {
        int[] order = new int[n];
        for (int r = 0; r < n; r++) order[r] = r + 1;
        sort(order, new int[n], 0, n);
        int[] a = new int[n + 1];
        for (int r = 0; r < n; r++) a[order[r]] = r + 1;   // the r-th smallest value is r + 1
        return a;
    }

    /** Sorts the positions order[from..to) by their hidden values. */
    static void sort(int[] order, int[] copy, int from, int to) throws IOException {
        if (to - from < 2) return;               // one position is sorted
        int mid = from + (to - from) / 2;
        sort(order, copy, from, mid);
        sort(order, copy, mid, to);
        for (int r = from; r < to; r++) copy[r] = order[r];
        int left = from;
        int right = mid;
        for (int r = from; r < to; r++) {
            // Ask only while both halves still have a front.
            if (right == to || (left < mid && isLess(copy[left], copy[right]))) {
                order[r] = copy[left++];
            } else {
                order[r] = copy[right++];
            }
        }
    }

    /** Asks the judge whether a[i] < a[j]. */
    static boolean isLess(int i, int j) throws IOException {
        System.out.println("? " + i + " " + j);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(n log n) questions and O(n log n) steps.** There are ⌈log₂ n⌉ levels, and each one handles every position once.

For n = 1000 the worst case is again exactly **8,977**: the worst case W(n) = W(⌊n/2⌋) + W(⌈n/2⌉) + n − 1 adds up to the same sum of ⌈log₂ k⌉. I built a row in which the two largest numbers of every merge lie in different halves, and the program asked 8,977 questions. The average over 300 shuffled rows was about 8,708, a little more than for the insertion. Rows with order in them are much cheaper: 4,932 for a rising row and 5,044 for a falling one.

#### Space complexity

**O(n) auxiliary**: the list, one copy, and a recursion of about 10 calls.

## 5. Comparison table

The cost that counts is the number of questions. No approach uses random numbers, so "expected" means the average over shuffled rows.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare all pairs | O(n²): 499,500 questions for n = 1000 | O(n²): 499,500 questions | O(n) |
| 2. Insert by halving | O(n log n) questions (about 8,587), O(n²) steps | O(n log n) questions (8,977), O(n²) steps | O(n) |
| 3. Merge sort | O(n log n) questions (about 8,708) and steps | O(n log n) questions (8,977) and steps | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare all pairs | Two loops; the questions do not depend on the answers | Breaks the limit for n > 141 | When all questions must be sent at once |
| 2. Insert by halving | Shortest correct program; slightly fewer questions on average | Shifts O(n²) entries | When positions arrive one after another |
| 3. Merge sort | Simple bound of 10 levels; cheap on nearly sorted rows; no shifting | A little more code; recursion | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** merge sort (Approach 3). The proof for the limit fits in one sentence, and the program's own work is O(n log n) as well.

Insertion by halving is an equally good answer to *this* problem. Its worst case has the same number of questions. If you are more confident in writing it without an off-by-one error, write that one and mention the O(n²) shifting yourself.

**Is it optimal?** Almost. A program that asks at most q questions sees at most 2^q different answer sequences, and it needs a different one for each of the n! permutations. For n = 1000, log₂(1000!) is about 8,529.4, so in the worst case at least 8,530 questions are needed. We use at most 8,977. In terms of growth, O(n log n) cannot be improved.

**When to stop:** as soon as the proof for 10,000 stands. Saving a few hundred more questions is possible (see section 10), but it makes the program much longer and gains nothing here.

## 7. Interview script: code it and test it

### What I say while coding

> "First the helper for one question: print, flush, read, compare with YES. The rest of the program only calls isLess."

> "The array `order` holds positions, not values. I don't know any values until the very end."

> "In the merge, I first check whether the right half is used up, then whether the left half still has a front. Only if both do, I ask. So the order of the conditions matters: Java evaluates them from left to right and stops early."

> "At the end, `order[r]` is the position of the value r + 1. The report wants it the other way round: for each position its value. So I fill `a[order[r]] = r + 1`."

### Testing out loud

**Normal case, a = [4, 1, 5, 2, 3]:** the table in Approach 3. The final list is 2 4 5 1 3, eight questions, and the report is `! 4 1 5 2 3`.

**The CSES example, a = [3, 1, 2]:** the halves are {1} and {2, 3}. `? 2 3` gives YES, so the right half is 2 3. `? 1 2` gives NO, `? 1 3` gives NO, and position 1 follows without a question. The list is 2 3 1, and the report is `! 3 1 2`. My questions differ from the ones in the statement, which is allowed.

**n = 1:** the list has one position, `sort` returns at once, no question is asked, and the report is `! 1`.

**n = 2:** for [1, 2], `? 1 2` gives YES, and the report is `! 1 2`. For [2, 1] it gives NO, and the report is `! 2 1`.

**Rising row, a = [1, 2, 3, 4]:** `? 1 2`, `? 3 4`, `? 1 3`, `? 2 3`, all YES. Then the left half is used up, and 3 and 4 follow for free. Four questions.

**Falling row, a = [4, 3, 2, 1]:** `? 1 2`, `? 3 4`, `? 2 4`, `? 2 3`, all NO. The list becomes 4 3 2 1 and the report `! 4 3 2 1`. Again four questions.

**The most expensive row for n = 1000:** I'd generate it with a small test program. It takes 8,977 questions, 1,023 below the limit.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand the protocol | 4 min | Only comparisons, no ties, flushing, the limit of 10,000 |
| From order to values | 3 min | The r-th smallest number is r |
| All pairs, and why it fails | 4 min | 499,500 questions; transitivity saves most of them |
| Choose the sorting method | 5 min | Count: 10 levels of fewer than 1000 questions |
| Code | 10 min | The helper, `sort`, the report |
| Test | 6 min | n = 1, n = 2, the example, a count for n = 1000 |
| Discussion | 13 min | Lower bound, library sort, wrong answers |

**Where the time should go:** the count. An interviewer who gives a limit wants to see it compared with a worst case, not only "it's n log n".

**If you are stuck:** play it with five cards. After three or four questions you will notice that you already know some answers. Say why. That sentence leads to keeping the known positions sorted.

## 9. Interviewer challenges

### About the number of questions

#### Why not call `Collections.sort` with a comparator that asks the judge?

**What they are testing:** whether you know what the library promises, and what it does not.

**How to reason:** separate correctness from the number of comparisons.

**What I say:** "It would sort correctly, because the hidden numbers are consistent and never equal. But the documentation gives no exact limit for the number of comparisons, and here that number is the whole problem. With my own merge sort I can prove at most 8,977."

**Nuance:** I counted the comparisons of `Arrays.sort` with a comparator on JDK 17: at most 8,742 over 20,000 shuffled rows of 1000. So it would very likely pass. That is a measurement of one implementation, not a proof.

#### Can you do it with fewer than 8,000 questions?

**What they are testing:** the information argument for a lower bound.

**How to reason:** count how many different results the program must be able to give, and how many conversations exist.

**What I say:** "Not in the worst case. With q yes-or-no answers there are at most 2^q conversations, and each one leads to one report. I need 1000 factorial different reports, so q must be at least log₂(1000!), which is about 8,530."

**Nuance:** for special rows it can be far fewer: merge sort needs 4,932 for a rising row. The bound speaks about the worst case, and also about the average over all rows.

#### Would quicksort work?

**What they are testing:** whether you check the constant, not only the growth.

**How to reason:** compare its expected and worst-case number of comparisons with 10,000.

**What I say:** "It's risky. With random pivots, quicksort needs about 1.39 · n · log₂ n comparisons for large n, minus a term proportional to n. For n = 1000 the exact expected value is about 10,986, which is above the limit already. In the worst case it needs 499,500."

**Nuance:** better pivots, such as the median of three, lower the average, but a guarantee is still missing. This limit was chosen so that the choice of the sorting method matters.

### About the answers

#### What if the judge answered `YES` for a_i ≤ a_j instead?

**What they are testing:** whether the program depends on details of the answer.

**How to reason:** ask when `<` and `≤` differ.

**What I say:** "Only when both numbers are equal, that is for i = j. My program never compares a position with itself, so nothing would change."

**Nuance:** if equal numbers were possible, the values could not be recovered from the order alone, and we would need another kind of question.

## 10. Follow-up questions the interviewer might ask

**"Get closer to the lower bound."**
The merge-insertion method of Ford and Johnson sorts pairs first and then inserts in an order in which every binary search has a full 2^t − 1 candidates. Its known worst case is the sum of ⌈log₂(3k / 4)⌉ for k = 1..n, which is 8,641 for n = 1000. It is O(n log n) questions and O(n) space, but much more code.

**"I only want to know where the number 1 and the number n are."**
Pair up the positions and compare within each pair. The winners compete for the maximum, the losers for the minimum. That takes about 3n / 2 questions and O(n) space.

**"I only want the position of the k-th smallest number."**
Use quickselect ([[a3-quickselect|Quickselect]]): split by a random pivot and continue on one side. O(n) questions expected, O(n²) in the worst case.

**"The numbers are not 1..n but arbitrary different numbers."**
The order can still be found with the same questions. The values cannot, because comparisons only reveal the order.

**"The judge gives one wrong answer somewhere."**
Ask every question twice. Two equal answers are right, because only one can be wrong. If they differ, a third question decides, and from then on the judge has used up its wrong answer. That is at most 2 · 8,977 + 1 = 17,955 questions, still O(n log n), so it would need a larger limit.

**"You may ask many questions at the same time and get the answers together."**
Then the number of rounds counts. All pairs take one round with O(n²) questions. Merging level by level still needs many rounds, while sorting networks such as Batcher's need O(log² n) rounds with O(n log² n) questions.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Trying to find each value on its own.** Finding out the rank of one position takes n − 1 questions if nothing is remembered. Knowledge about one position must help the others.
- **Stopping at "O(n log n)".** The limit is a number. Quicksort is O(n log n) on average and still needs about 10,986 questions here.
- **Reading `NO` as "greater or equal, so ask again".** For different positions, equality is impossible. One question settles the pair.

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Reporting the order instead of the values
> With `a[r + 1] = order[r]`, the program prints the position of each value instead of the value at each position. For [3, 1, 2] it reports `2 3 1`. For [2, 1] both are the same, so a small test can hide the mistake.

> [!MISTAKE] Asking when one half is used up
> Without the two bounds checks, `isLess` is called with an index beyond the end. For [3, 1, 2] the program crashes with `ArrayIndexOutOfBoundsException`. For [1, 2] it asks the pointless question `? 2 2`, and still reports the right answer.

> [!MISTAKE] `hi = mid - 1` in the insertion
> `NO` means that the new position belongs at gap `mid` or before it. With `mid - 1`, the gap `mid` is lost. For [3, 1, 2] the report is `3 2 1`.

> [!MISTAKE] Not flushing
> The question stays in the program's buffer, the judge never sees it, and both sides wait. In the Run panel the judge says so. On CSES it would end as an error or a timeout.

- **Swapping the two positions in the question.** With `isLess(copy[right], copy[left])` the program sorts from the largest to the smallest. For [3, 1, 2] it reports `1 3 2`, which is n + 1 minus each value.

## 12. Pattern recognition

**The pattern:** sorting with an expensive comparison. The data can be reached only through "is this less than that?", so the number of comparisons is the cost, and everything else is free.

**Signals in the problem statement:**

- Only the relation between two elements can be asked, never a value.
- The limit is close to n · log₂ n: 1000 · 10 = 10,000.
- The hidden data is a permutation, so its order determines it.

**Related problems in this list:**

- [[cses-hidden-integer|Hidden Integer]]: one hidden number and yes-or-no answers. Each insertion in Approach 2 is this game with at most 1000 candidates.
- [[nc-sort-an-array|Sort an Array]]: merge sort with visible numbers.
- [[nc-merge-two-sorted-lists|Merge Two Sorted Lists]]: the merge step alone.
- [[cses-inversion-sorting|Inversion Sorting]]: also a hidden permutation, but each answer is a number that says much more than yes or no.
- [[cses-permuted-binary-strings|Permuted Binary Strings]]: a hidden permutation where one question speaks about all positions, so 10 questions are enough.

**Takeaway:** when a judge offers "less than", think of sorting first, and compare the exact worst case of the sorting method with the limit.

## 13. 60-second revision card

**Key insight:** in a permutation of 1..n, the order of the positions determines the values: the r-th smallest is r. So sort the positions, and let the judge be the comparison.

**Invariant:** after `sort(from, to)`, the positions in that part are ordered by their hidden numbers.

**Complexity:** at most 8,977 questions for n = 1000 (10 levels, each below 1000), O(n log n) steps, O(n) space. At least 8,530 questions are needed in the worst case.

**Code skeleton:**

```java title="Hidden Permutation, compact version"
import java.util.Scanner;

public class Main {
    static Scanner in;

    public static void main(String[] args) {
        in = new Scanner(System.in);
        int n = in.nextInt();
        int[] order = new int[n], a = new int[n];
        for (int r = 0; r < n; r++) order[r] = r + 1;
        sort(order, 0, n);
        for (int r = 0; r < n; r++) a[order[r] - 1] = r + 1;
        StringBuilder report = new StringBuilder("!");
        for (int v : a) report.append(' ').append(v);
        System.out.println(report);
        System.out.flush();
    }

    static void sort(int[] order, int from, int to) {
        if (to - from < 2) return;
        int mid = (from + to) / 2;
        sort(order, from, mid);
        sort(order, mid, to);
        int[] copy = order.clone();
        for (int r = from, i = from, j = mid; r < to; r++) {
            if (j == to || (i < mid && isLess(copy[i], copy[j]))) order[r] = copy[i++];
            else order[r] = copy[j++];
        }
    }

    static boolean isLess(int i, int j) {
        System.out.println("? " + i + " " + j);
        System.out.flush();
        return in.next().equals("YES");
    }
}
```

**Main traps:**

- `order` holds positions. The report needs values by position: `a[order[r]] = r + 1`.
- Ask only while both halves have a front.
- Flush after every line.
- n = 1 needs no question.

**What to say in one breath:** "Knowing the order of the positions means knowing the permutation. I sort the positions with merge sort and ask the judge for each comparison. Ten levels with fewer than 1000 questions each stay below 10,000, and log₂ of 1000 factorial shows that about 8,530 are necessary."
