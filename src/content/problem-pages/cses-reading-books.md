---
problemId: cses-reading-books
title: Reading Books
source: cses
sourceUrl: https://cses.fi/problemset/task/1631
difficulty: medium
patterns: [sorting-searching, greedy, scheduling]
relatedLessons: [a10-local-vs-global, a10-interval-scheduling, a10-sorting-greedy, a9-pruning]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n books, and you know how long it takes to read each one. Two people, Kotivalo and Justiina, both want to read all of them. They start at the same time. Each reads a book from beginning to end without a break. There is only one copy of each book, so they cannot read the same book at the same time. A person may wait between two books. Find the earliest time at which both have read everything.

**Example 1** (the CSES example)

- Input: `3` / `2 8 3`
- Output: `16`
- Why: the book of length 8 has to be read twice, and not at the same time. That alone takes 16. And 16 is possible: one person reads the 8 first, while the other one reads the 2 and the 3. Then they exchange.

**Example 2** (an extra example)

- Input: `4` / `3 5 4 2`
- Output: `14`
- Why: each person has to read for 3 + 5 + 4 + 2 = 14. There is a plan in which neither of them ever waits.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ t_i ≤ 10^9 for each book.
- Both people need the same time for the same book.
- Input: n on the first line, the n times on the second. Output: one integer, the minimum total time.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try it. The final program is one of the shortest in this list. Being sure that it is right is the real task. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw two time lines for Example 1, one per person, and fill in the books. Do the same for Example 2.
3. For each example, write down a reason why no plan can be faster.
4. Try three books of length 2. Can both people avoid waiting?
5. Only then write code, and test it with a single book.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Do not start with a plan. Start with the question: which times are too short for any plan? Look at one person alone, and then at one book alone.

> [!HINT] Hint 2: the kind of tool you need
> You get two lower bounds. Now try to build a plan that reaches the larger one. Which book causes the most trouble, and when should each of the two people read it?

> [!HINT] Hint 3: almost the whole plan
> The answer is the larger of two numbers: the sum of all times, and twice the longest time. One person starts with the longest book and then reads the others in some order. The other person reads those others first, in the same order, and the longest book at the end.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `16` for Example 1 and `14` for Example 2
- [ ] It prints `10` for a single book of length 5
- [ ] I can give two reasons why no plan is faster than my answer
- [ ] I can describe a plan that reaches it, and say why the two never need the same book at the same time
- [ ] I know how large the answer can become

## 3. Interview script: understand the problem (≈4 min)

**Me:** Two readers, one copy of each book. Both start at time 0. Do they have to read in the same order?

**Interviewer:** No. Each one chooses their own order.

**Me:** Can one of them stop in the middle of a book and continue later?

**Interviewer:** No, from beginning to end. But they may wait between books.

**Me:** Then I look at the example: 2, 8, 3. One person alone needs 13. So the answer is at least 13. Can both finish at 13? Nobody may wait then. The book of length 8 takes 16 for both together, one after the other. That doesn't fit into 13. So it's at least 16.

**Interviewer:** And is 16 possible?

**Me:** Kotivalo reads the 8 from 0 to 8. In that time Justiina reads the 2 and the 3, and is done with them at 5. Justiina waits until 8, then reads the 8 until 16. Kotivalo reads the 2 and the 3 from 8 to 13. They never need the same book. So yes, 16.

**Interviewer:** So what did you use there?

**Me:** Two things that no plan can avoid: one person has to read everything, and one book has to be read twice. I don't know yet whether these are the only obstacles. With many books of similar length there could be conflicts that force somebody to wait. That's what I have to find out.

**Me:** About the numbers: 200,000 books of 10^9 each is 2 · 10^14. I need a `long`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | There are far too many orders to try. O(n log n) or O(n) is fine. |
| 1 ≤ t_i ≤ 10^9 | The sum reaches 2 · 10^14. I cannot simulate second by second. |
| Both readers need the same time for a book | Twice the longest time is a lower bound. |
| Time limit 1 s, memory limit 512 MB | Read the input with a buffered reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Each reader has their own order | I may give them different plans. |
| No breaks inside a book, but waiting between books is allowed | A plan is a list of start times. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A book can be handed over with no loss of time | If one reader is done at 8, the other one can start it at 8. The CSES example needs this to reach 16. |
| The order of the input does not matter | Only the times matter, so I may pick any book first. |

### Edge cases I will keep in mind

- n = 1: the two readers must take turns, so the answer is 2t.
- Two equal books: both start with a different one and exchange. No waiting.
- All books equal, with n ≥ 3: the answer is the sum, but not every plan reaches it.
- The longest book is exactly as long as all the others together, such as 2, 5, 3: both bounds are equal.
- The largest values: an answer far above 2^31.

## 4. Think out loud: from first idea to best solution

> "I start with a search over all plans, which works for a few books and gives me numbers that I can trust. Then I use the two lower bounds and look for one plan that reaches the larger one. Starting one reader with the longest book does it: that book gives them a head start, and the other reader stays ahead for all the other books. Once this is proved, I don't need the plan any more, only the larger of two numbers."

### Approach 1: Search all plans (too slow)

#### What I say out loud

> "A plan consists of 2n readings: each of the two readers with each of the n books. I choose the next reading in every possible way, start it as early as possible, and continue. That's up to (2n)! sequences, so four or five books at most. But it needs no idea about good plans."

#### Intuition

When can a reading start? When the reader is free and the book is free. So I need only two kinds of clocks: one per reader and one per book. If I know the sequence in which the readings are placed, all start times follow.

I place one reading, solve the rest with a **recursive** call, take the reading back, and try the next one. This is **backtracking**. If the clock of one reader already shows a time that is not better than the best complete plan, I stop at once. Leaving out branches that cannot win is called [[a9-pruning|pruning]].

#### Algorithm

`tryNextReading(left)`:

1. `end` = the later of the two reader clocks. If `end` is not smaller than the best time so far, return.
2. If no readings are left, store `end` as the best time.
3. For each reader and each book that this reader has not read: `start` = the later of the reader's clock and the book's clock. Set both clocks to `start` + t.
4. Call the method for the remaining readings. Then restore both clocks.

#### Why it is correct

- **Only valid plans:** a reading starts only when its reader and its book are free. So no reader and no book is used twice at the same time.
- **Cannot miss the best time:** take a best plan and write down its readings in the order of their start times. The search tries this sequence too, and it starts each reading as early as possible. No reading starts later than in the best plan, because everything it waits for was placed before it and is also not later. So the search ends no later than the best plan.
- **Pruning is safe:** the clocks never go back.

#### Dry run

Two books, `2 3`. K is Kotivalo and J is Justiina. The picture shows everything below the first choice "K reads the 2":

```mermaid title="Books 2 and 3: all plans that start with K reading the 2"
flowchart TD
  R["K: 2 at 0-2"] --> A["K: 3 at 2-5"]
  R --> B["J: 2 at 2-4"]
  R --> C["J: 3 at 0-3"]
  A --> A1["J: 2 at 2-4, J: 3 at 5-8: best 8"]
  A --> A2["J: 3 at 5-8: cut, not better than 8"]
  B --> B1["K: 3 at 2-5, J: 3 at 5-8: cut"]
  B --> B2["J: 3 at 4-7, K: 3 at 7-10: cut"]
  C --> C1["K: 3 at 3-6, J: 2 at 3-5: best 6"]
  C --> C2["J: 2 at 3-5, K: 3 at 3-6: cut, not better than 6"]
```

Notice that the good plans are those in which the two readers start with different books.

| Placed so far | Clocks K, J | What happens | best |
|---|---|---|---|
| K 2, K 3, J 2, J 3 | 5, 8 | complete plan | 8 |
| K 2, K 3 | 5, 0 | both readings of J undone, try J 3 first: it ends at 8, cut | 8 |
| K 2, J 2 | 2, 4 | K 3 undone; both continuations end at 8 or later, cut | 8 |
| K 2, J 3, K 3, J 2 | 6, 5 | J 2 undone, J starts with the 3; complete plan | 6 |
| K 2, J 3, J 2, K 3 | 6, 5 | ends at 6, not better, cut | 6 |

The other three first choices find nothing below 6. The program prints `6` after 47 calls. For Example 1 it needs 1,038 calls, for Example 2 it needs 30,429.

#### Java code

```java title="Approach 1: search over all plans, O((2n)!) (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] t;
    static boolean[][] read;     // read[r][b]: reader r (0 or 1) has been given book b
    static long[] readerFree;    // when each reader is done with their latest book
    static long[] bookFree;      // when each book is back on the table
    static long best;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        t = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            t[i] = (int) in.nval;
        }
        read = new boolean[2][n];
        readerFree = new long[2];
        bookFree = new long[n];
        best = Long.MAX_VALUE;
        tryNextReading(2 * n);
        System.out.println(best);
    }

    /** Tries every choice for the next reading. left = readings that are still to be placed. */
    static void tryNextReading(int left) {
        long end = Math.max(readerFree[0], readerFree[1]);
        if (end >= best) return;                         // cannot become better than the best plan
        if (left == 0) {
            best = end;
            return;
        }
        for (int r = 0; r < 2; r++) {
            for (int b = 0; b < t.length; b++) {
                if (read[r][b]) continue;
                long oldReader = readerFree[r], oldBook = bookFree[b];
                long start = Math.max(oldReader, oldBook);    // both must be free
                read[r][b] = true;
                readerFree[r] = bookFree[b] = start + t[b];
                tryNextReading(left - 1);
                read[r][b] = false;                      // undo, then try another choice
                readerFree[r] = oldReader;
                bookFree[b] = oldBook;
            }
        }
    }
}
```

#### Time complexity

**O(n · (2n)!)** in the worst case. There are at most (2n)! sequences: 24 for two books, 720 for three, 40,320 for four. I switched the pruning off and counted exactly these numbers of complete plans. The number of calls stays below 3 · (2n)!, and each call has a loop over 2n readings. Pruning saves a part, but five books already take more than two million calls: 2,289,368 for `3 5 4 2 6`.

#### Space complexity

**O(n)**: the marks, the clocks, and a recursion that is 2n calls deep.

#### The bridge to the next approach

> "The search gives me 16 for 2, 8, 3, then 14 for 3, 5, 4, 2, and 6 for 2, 3. I compare with my two lower bounds. The sum: 13, 14, 5. Twice the longest: 16, 10, 6. The answer is always the larger one! So maybe nothing else ever forces anybody to wait. To prove that, I need one plan that always reaches the larger bound."

> "The best plans begin with different books. In Example 1, the longest book was read at the start by one and at the end by the other. Let me try that in general."

### Approach 2: Build one plan around the longest book

#### What I say out loud

> "Kotivalo reads the longest book first, then the others in the order of the input. Justiina reads the others first, in the same order, and the longest one at the end. The long book gives Justiina a head start, so Justiina is always done with a book before Kotivalo wants it. I simulate this one plan with two clocks."

#### Intuition

Two readers with the same order would always want the same book. If I shift one of them by a single book, the second reader follows the first one through the same sequence. The danger is that the follower catches up: after a short book the follower is ready, but the reader in front is still busy with a long one.

The follower starts later by the length of the book they read alone at the beginning. If that is the longest book, no other book is long enough to use up this distance.

This is the plan for Example 2, `3 5 4 2`. The numbers in the boxes are the books:

```text
time        0                   5           8               12      14
Kotivalo    |         5         |     3     |       4       |   2   |
Justiina    |     3     |       4       |   2   |         5         |
time        0           3               7       9                   14
```

Notice each of the books 3, 4 and 2: Justiina closes it before Kotivalo opens it. Notice the 5: Kotivalo is done at 5, and Justiina needs it only at 9.

If the longest book is longer than all the others together, Justiina has to wait for it. This is Example 1:

```text
time        0                       8     10       13       16
Kotivalo    |           8           |  2  |   3    |
Justiina    |  2  |   3    |........|           8           |
time        0     2        5        8                       16
```

#### Algorithm

1. Find the longest book L.
2. Set the first reader's clock to L, because this reader starts with it. The second reader's clock starts at 0.
3. For each other book b in input order: the second reader reads it. Then the first reader reads it, but not before it is free.
4. The second reader reads L, but not before the first reader is done with it.
5. Print the later of the two clocks.

#### Why it is correct

**The first reader never waits.** Let b₁, b₂, … be the other books, in the common order.

- The second reader finishes b_i at time b₁ + … + b_i.
- The first reader wants to start b_i at time L + b₁ + … + b_(i−1).

The first number is not larger than the second one, because b_i ≤ L. So the book is free in time, and the first reader finishes at the sum S of all books.

**The second reader waits at most once.** Let R = S − L be the time for the other books. The second reader is done with them at R, and L is free at time L. So the last book starts at the later of R and L, and ends at the later of R + L = S and 2L.

**The end of the plan** is therefore the larger of S and 2L.

**No plan is faster:**

- Each reader has to read for S, one book after the other. So S is a lower bound.
- The longest book is read twice, and never at the same time. So 2L is a lower bound.

The plan reaches the larger of the two, so it is a best plan.

#### Dry run

Example 2, `3 5 4 2`. The longest book is 5.

| Book | Second reader done with it | First reader starts it | First reader done | Why |
|---|---|---|---|---|
| 5 | | 0 | 5 | the first reader starts with the longest |
| 3 | 3 | 5 | 8 | free since 3 |
| 4 | 7 | 8 | 12 | free since 7 |
| 2 | 9 | 12 | 14 | free since 9 |
| 5 | 14 | | | free since 5, the second reader comes at 9 |

Both clocks show 14, and it prints `14`.

#### Java code

```java title="Approach 2: simulate one good plan (O(n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        int[] t = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            t[i] = (int) in.nval;
        }
        System.out.println(endOfPlan(t));
    }

    /** One reader starts with the longest book, the other one leaves it for the end. */
    static long endOfPlan(int[] t) {
        int n = t.length;
        int longest = 0;
        for (int b = 1; b < n; b++) {
            if (t[b] > t[longest]) longest = b;
        }
        long first = t[longest];                         // the clock of the first reader
        long second = 0;                                 // the clock of the second reader
        for (int b = 0; b < n; b++) {
            if (b == longest) continue;
            second += t[b];                              // the second reader is done with book b ...
            first = Math.max(first, second);             // ... before the first reader may open it
            first += t[b];
        }
        second = Math.max(second, t[longest]) + t[longest];    // the longest book must be back
        return Math.max(first, second);
    }
}
```

The line `first = Math.max(first, second)` never changes anything, as the proof shows. I keep it, because the simulation should follow the rules of the problem and not my proof.

#### Time complexity

**O(n)**: one pass to find the longest book and one pass for the plan. There is no sort. A sorted order works as well, but it is not needed: only the longest book has a special role.

#### Space complexity

**O(n)** for the array. The simulation itself needs two clocks. It needs two passes, so the books must be stored.

#### The bridge to the next approach

> "I simulate a plan whose end I already know: the larger of S and 2L. The clocks add nothing. So I can leave the plan in the proof and compute only the two numbers. Then I don't even have to store the books."

### Approach 3: The larger of two lower bounds (recommended)

#### What I say out loud

> "Nobody can finish before the sum of all times, because each reader needs that long. And nobody can finish before twice the longest time, because that book is read twice. The larger of the two is always reachable: one reader starts with the longest book, the other one leaves it for the end, and all the other books are read in the same order. So the answer is max(sum, 2 · longest)."

#### Intuition

I compared some rules on small inputs. The numbers come from running them:

| Rule | `2 8 3` | `3 5 4 2` | `2 2 2` |
|---|---|---|---|
| The sum of all times | 13 (wrong) | 14 | 6 |
| Twice the longest time | 16 | 10 (wrong) | 4 (wrong) |
| Plan: a free reader takes the longest free book they have not read | 16 | 16 (wrong) | 8 (wrong) |
| Plan: the first book in the input gets the special role, not the longest | 19 (wrong) | 16 (wrong) | 6 |
| Larger of sum and twice the longest | 16 | 14 | 6 |

The third rule is worth a look, because it is a natural greedy rule. With the books A, B, C of length 2, Kotivalo takes A and Justiina takes B. Then they exchange. At time 4 both need C, and one of them has to wait until 6. Notice that no single step looked wrong. The mistake is that the last book was the same for both.

#### Algorithm

1. While reading the input, keep the sum and the longest time.
2. Print the larger of the sum and twice the longest time.

#### Why it is correct

The proof has two halves, and both are needed.

- **Lower bound:** no plan ends before S, and no plan ends before 2L. This says that the answer is at least the larger one.
- **Construction:** the plan of Approach 2 ends exactly at the larger one. This says that the answer is at most that.

Together they leave only one value.

**The 25-second version:** "Each reader needs the full sum, and the longest book needs twice its time. So the answer is at least the larger of the two. To reach it, one reader starts with the longest book and the other one reads it last. The remaining books are read in the same order. The longest book gives a head start that no other book can use up, so nobody ever waits for one of those. The plan ends at the sum, or at twice the longest."

#### Dry run

Example 1, `2 8 3`:

| t | sum | longest | 2 · longest |
|---|---|---|---|
| start | 0 | 0 | 0 |
| 2 | 2 | 2 | 4 |
| 8 | 10 | 8 | 16 |
| 3 | 13 | 8 | 16 |

max(13, 16) = 16. It prints `16`. For Example 2 the values are 14 and 10, and it prints `14`.

#### Java code

```java title="Approach 3: larger of sum and twice the longest (O(n))"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        long sum = 0, longest = 0;
        for (int i = 0; i < n; i++) {
            in.nextToken();
            long t = (long) in.nval;
            sum += t;
            longest = Math.max(longest, t);
        }
        System.out.println(Math.max(sum, 2 * longest));
    }
}
```

#### Time complexity

**O(n)**: one addition and one comparison per book. In the worst case an algorithm must look at essentially every time, because each one changes the sum. So this is optimal. For n = 2 · 10^5, reading the input is nearly all of the work.

#### Space complexity

**O(1)**: two numbers. The books are not stored.

## 5. Comparison table

n is the number of books.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search all plans | O(n · (2n)!), less with pruning | O(n · (2n)!) | O(n) |
| 2. One plan, simulated | O(n) | O(n) | O(1) besides the stored books |
| 3. Larger of two bounds | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search | Needs no idea about good plans | Five books at most | To find or test a formula |
| 2. One plan | Gives the times and the order, not only the end | Two passes, more code | When the plan itself is asked for |
| 3. Formula | One line after the input | Looks like magic without the plan | The answer to give, with the proof |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3 as code, with the plan of Approach 2 as the explanation. The code alone is not convincing. Someone could have guessed it from the two examples.

**Is it optimal?** Yes, in every sense. The answer is the minimum, by a lower bound and a plan that reaches it. The time is linear, and the space is constant.

**When another is better in practice:** if somebody has to follow the plan, they need the orders and not only the end time. Then I print the two lists of Approach 2.

**Where to stop:** here. The rest of the time belongs to the proof and to changes of the problem.

## 7. Interview script: code it and test it

### What I say while coding

> "I need two numbers, so I don't store the books."

> "Both are `long`. The sum can be 2 · 10^14, and even twice the longest can be 2 · 10^9, which is close to the limit of an `int`."

> "No special case for one book: the sum is t, twice the longest is 2t, and the larger one is right."

### Testing out loud

**Example 1 (normal case):** traced in section 4. It prints `16`.

**Example 2:** sum 14, longest 5. max(14, 10) = `14`.

**n = 1:** `1` / `5`. Sum 5, twice the longest 10. It prints `10`. One reads from 0 to 5, the other one from 5 to 10.

**Two equal books:** `2` / `4 4`. Sum 8, twice the longest 8. It prints `8`. Both start with a different book and exchange at 4.

**Three equal books:** `3` / `2 2 2`. Sum 6, twice the longest 4. It prints `6`.

**Both bounds equal:** `3` / `2 5 3`. Sum 10, twice the longest 10. It prints `10`. The second reader is done with the 2 and the 3 at time 5, exactly when the longest book becomes free.

**Largest values:** `3` / `1000000000 1000000000 1000000000`. Sum 3 · 10^9, twice the longest 2 · 10^9. It prints `3000000000`.

**Official tests:** the site stores 9 of the 13 official tests. Approaches 2 and 3 pass all of them. The search passes the four with at most 5 books. I did not run it on the five tests with 10 books.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Own orders, no breaks inside a book, one copy |
| Lower bounds | 5 min | One reader needs the sum, one book needs twice its time |
| Look for a plan | 9 min | Draw both time lines, longest book first and last |
| Prove the plan | 7 min | Nobody waits, except possibly for the longest book |
| Code | 3 min | Two numbers, one line |
| Test | 4 min | Both examples, one book, equal books, large values |
| Follow-ups | 10 min | Printing the plan, different speeds, a fixed order |
| Reserve | 3 min | |

The code takes less time than any other phase. Do not be nervous about writing so little. The interviewer wants the reasons.

**When stuck:** ask what makes a time impossible, not what makes a plan good. Lower bounds are often easier to find, and they tell you what to aim for.

**When the plan does not work out:** draw three equal books. If both readers have the same book left at the end, change the plan so that they end with different books.

**If you guess the formula first:** say that it is a guess. Then check it with a search for small n, or build the plan. An honest guess that is proved later is fine.

## 9. Interviewer challenges

### About the idea

#### A lower bound is not an answer. How do you know that it is reached?

**What they are testing:** whether you know that both halves are needed.

**How to reason:** give a plan and compute when it ends.

**What I say:** "Kotivalo starts with the longest book L and then reads the others in some order. Justiina reads the others in the same order and L at the end. Justiina finishes the i-th of the others at the sum of the first i. Kotivalo starts it at L plus the sum of the first i − 1. The i-th book is at most L, so it is free in time. Kotivalo ends at the sum. Justiina ends at the sum, or at 2L if L was not free yet."

**Nuance:** without the plan, "the answer is at least max(sum, 2L)" would be true and useless as a proof of the program.

#### Why must it be the longest book? Would any other one do?

**What they are testing:** the exact place where the proof uses the longest one.

**How to reason:** look for the inequality and break it.

**What I say:** "The distance between the two readers is the length of the special book. If some other book is longer, the follower catches up and has to wait. In `2 8 3`, with the 2 in the special role, Justiina reads the 8 from 0 to 8. Kotivalo is done with the 2 at time 2 and wants the 8 as well, but has to wait until 8. That plan ends at 19 and not at 16."

**Nuance:** the order of the remaining books does not matter at all. It only has to be the same for both readers.

#### Many people sort the books. Do you need that?

**What they are testing:** whether you know which property of a solution is really used.

**How to reason:** go through the proof and mark each use of the order.

**What I say:** "No. The proof needs only that the first book is at least as long as every other one. For that, finding the maximum is enough. Sorting would also put the longest book at one end, but it costs O(n log n) and gives nothing more."

**Nuance:** in the final program, not even the plan is needed. The input order has no influence on a sum and a maximum.

### About the code

#### When does an `int` fail here?

**What they are testing:** range thinking at the boundary.

**How to reason:** compute the largest value of each expression.

**What I say:** "Twice the longest is at most 2 · 10^9, and that still fits. The sum does not. Three books of 10^9 make 3 · 10^9. With `int`, the sum becomes negative, the maximum takes the other value, and the program prints `2000000000`. That looks like a plausible answer, so the bug is easy to miss."

**Nuance:** the official test with one book of 10^9 and nine books of 1 has the answer 2,000,000,000. It passes with `int` as well, so it does not find this bug.

## 10. Follow-up questions the interviewer might ask

**"Print a plan."**
Find the longest book. Print its number and then all others for the first reader, and all others and then its number for the second one. The start times follow from the two clocks in Approach 2. O(n) time, O(n) space for the output.

**"The two readers have different speeds, so each book has two times."**
Now there are three lower bounds: the sum of the first reader, the sum of the second reader, and the largest value of (first time + second time) of one book. The larger one is the answer again. This is known in scheduling as the two-machine open shop. The formula takes O(n) time and O(1) space. I checked it against a search for up to three books. The plan that reaches it needs more care than the one here.

**"Justiina may read a book only after Kotivalo has read it."**
Then Justiina cannot do anything while Kotivalo reads the first book. With equal reading times, the answer is the sum plus the longest time. If both use the same order, whatever it is, they reach it: Justiina's waiting times add up to the longest book. O(n) time, O(1) space. I checked this against a search for up to three books.

**"They may put a book down and continue later."**
Nothing changes. Both lower bounds hold for this case too: each reader still needs the sum, and the longest book still needs twice its time without overlap. The plan reaches them without any break. O(n) time, O(1) space.

**"Books are added one by one, and I want the answer after each."**
Update the sum and the longest time: O(1) per book. If books are also removed, the longest time needs an ordered multiset: O(log n) per change, O(n) space.

**"Three readers."**
The lower bounds become the sum and three times the longest time. I searched all plans for up to three books with times up to 4, and the larger bound was always reached. That is not a proof. The plan from this page does not carry over directly, so I would not promise the formula.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Answering with the sum.** Example 1 gives `13` (verified), but the book of length 8 needs 16.
- **Answering with twice the longest time.** Example 2 gives `10` (verified), but each reader needs 14.
- **Doubling the sum.** That is the answer if only one person can read at a time. Example 1 would be `26` (verified).
- **Trusting a rule such as "take the longest free book".** For `2 2 2` it ends at 8, and 6 is possible (verified).
- **Stopping after the lower bound.** A bound that no plan reaches would give an answer that is too small.

### Implementation mistakes

> [!MISTAKE] The sum in an `int`
> Three books of 1000000000 print `2000000000` instead of `3000000000` (verified). The wrong number even looks reasonable.

- **Not waiting for the longest book in the simulation.** If the second reader starts it at once, Approach 2 prints `13` for Example 1 (verified). In that plan both would read the same book from 5 to 8.
- **Giving the special role to the first book of the input.** Example 1 prints `19`, Example 2 prints `16` (verified).
- **A special case for n = 1 that returns t.** One book still has to be read twice, so the answer is 2t.
- **Reading 200,000 numbers with `Scanner`.** It is much slower than a buffered reader, and the limit is one second.

## 12. Pattern recognition

**The pattern:** find lower bounds, then build a solution that reaches the largest one. The program computes only the bound. The construction is the proof.

**Signals in the problem statement:**

- "Minimum total time" with several workers who share something.
- Each worker has a fixed amount of work, and each shared thing can serve one worker at a time.
- The limits forbid trying orders, and the output is one number, not a plan.
- One very large item changes the answer completely.

**Related problems in this list:**

- [[nc-task-scheduler|Task Scheduler]]: also the larger of two bounds, reached by a plan built around the most frequent task.
- [[cses-tasks-and-deadlines|Tasks and Deadlines]]: a scheduling problem in which the order is the answer.
- [[cses-room-allocation|Room Allocation]]: a lower bound (how many are there at once) that a simple plan reaches.
- [[cses-stick-lengths|Stick Lengths]]: a lower bound from pairs, reached by the median.

**Takeaway:** ask first what no plan can avoid. If you can build a plan that needs only that, you are done.

## 13. 60-second revision card

**Key insight:** each reader needs the sum S, and the longest book L is read twice. The answer is the larger of S and 2L.

**Plan that reaches it:** one reader starts with the longest book, the other one ends with it. All other books are read in the same order. The follower is L behind, so no other book is ever missing.

**Complexity:** O(n) time, O(1) space. No sort.

**Code skeleton:**

```java title="Reading Books: larger of two bounds"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        long sum = 0, longest = 0;
        for (int left = (int) in.nval; left > 0; left--) {
            in.nextToken();
            sum += (long) in.nval;
            longest = Math.max(longest, (long) in.nval);
        }
        System.out.println(Math.max(sum, 2 * longest));
    }
}
```

**Main traps:**

- Both bounds are needed.
- A bound is not a proof: know the plan.
- The sum needs a `long`.
- One book costs 2t.

**What to say in one breath:** "Nobody is faster than the sum of all times, and nobody is faster than twice the longest book. One reader starts with the longest book, the other one leaves it for the end, and the rest is read in the same order. The head start is as long as the longest book, so nobody waits for the others. That plan ends at max(sum, 2 · longest), so this is the answer, in one pass."
