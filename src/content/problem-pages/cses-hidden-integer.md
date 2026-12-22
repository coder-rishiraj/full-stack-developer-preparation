---
problemId: cses-hidden-integer
title: Hidden Integer
source: cses
sourceUrl: https://cses.fi/problemset/task/3112
difficulty: easy
patterns: [interactive, binary-search]
relatedLessons: [a3-binary-search, a3-lower-upper-bounds, a14-deriving-optimization, a14-edge-cases, a13-powers-of-two]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

The judge has chosen a secret whole number x between 1 and 10^9. Your program has to find it by asking questions while it runs. One question names a number y, and the judge answers whether **y is less than x**. You may ask at most 30 questions, and then you report x once.

This is an **interactive** problem: there is no input to read at the start. Your program prints a question, the judge reads it and sends an answer back, and so on.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `? y`, with 1 ≤ y ≤ 10^9 | "Is y less than x?" | `YES` if y < x, otherwise `NO` |
| `! x` | "The hidden number is x." | nothing; your program must end |

**Example 1** (the conversation from the CSES statement, x = 7)

```text
program      judge
? 3          YES        3 < 7
? 6          YES        6 < 7
? 7          NO         7 is not less than 7
! 7
```

- Why the report is safe: 6 < x means x is at least 7, and "7 is not less than x" means x is at most 7.

**Example 2** (an extra example, x = 1)

- `? 1` is answered `NO`, because 1 is not less than 1.
- That one answer settles it: x is at most 1, and the statement says it is at least 1. The program prints `! 1`.

**What the problem statement guarantees and requires**

- 1 ≤ x ≤ 10^9.
- At most 30 questions of the form `? y`, each with 1 ≤ y ≤ 10^9. The report `! x` is not a question.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends after its report. Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The program is short, but the limit of 30 leaves no room for a careless question. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Play it with a friend, or on paper: one person hides a number from 1 to 20, the other asks "is y less than x?". Write down which numbers are still possible after every answer.
3. Look at your notes. Which questions removed many numbers whatever the answer was, and which removed only a few?
4. Write the program. Count its questions for x = 1, x = 7 and x = 10^9.
5. Check that it never asks about 0 or about a number above 10^9.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> After every answer, the numbers that are still possible form one unbroken block. How would you describe a block with as little information as possible?

> [!HINT] Hint 2: the kind of tool you need
> You do not know which answer will come. Choose the question for which the worse of the two answers still removes as many numbers as possible.

> [!HINT] Hint 3: almost the whole plan
> Keep `lo` and `hi`, the smallest and largest number still possible. Ask about the middle, rounded down. `YES` means x is above the middle, so `lo = mid + 1`. `NO` means x is the middle or below it, so `hi = mid`. When `lo` equals `hi`, report it.

**Check yourself before revealing the walkthrough**

- [ ] After a `NO`, my program still considers y itself possible
- [ ] It asks at most 30 questions for x = 1, x = 7, x = 999,999,999 and x = 10^9
- [ ] It never asks about 0 or about a number above 10^9
- [ ] It flushes after every line, the report included
- [ ] I can say why 29 questions could not be enough

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. There's a hidden integer from 1 to a billion. I can ask "is y less than x?", at most 30 times, and then I state x.

**Interviewer:** Right.

**Me:** So there are only two answers. If I ask about x itself, I get NO, the same as for a number that's too big?

**Interviewer:** Yes. The judge never says "correct".

**Me:** That's the main trap, then. A NO doesn't rule out the number I asked about. Let me check with x = 7: "3?" YES, so x is at least 4. "6?" YES, so x is at least 7. "7?" NO, so x is at most 7. Both limits meet, and I'm done without ever hearing "correct".

**Interviewer:** Good.

**Me:** Does the final report count as one of the 30 questions?

**Interviewer:** No, only the lines with a question mark.

**Me:** And x is fixed before I start?

**Interviewer:** Assume so.

**Me:** One practical point: the judge and my program wait for each other. If my question stays in an output buffer, the judge never sees it, and I wait for an answer that can't come. So I'll flush after every line.

**Interviewer:** Exactly.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ x ≤ 10^9 | A billion candidates. The search range starts at 1, not at 0. |
| At most 30 questions | The real limit of this problem. With two answers per question, 30 questions have at most 2^30 = 1,073,741,824 outcomes, only a little more than the 10^9 candidates. |
| 1 ≤ y ≤ 10^9 in every question | `? 0` and `? 1073741824` are errors, even if the algorithm would survive them. |
| Flush after each line | Print, flush, then read. |
| 1 second | About 30 short messages and almost no computation. Time is not the issue. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `NO` covers both "y equals x" and "y is above x" | After `NO`, y stays a candidate: `hi = mid`, not `mid - 1`. |
| The report is not counted | All 30 questions can be used to find x. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| x does not change during the conversation | Then every answer stays true, and a number that has been ruled out never comes back. |

### Edge cases I will keep in mind

- x = 1: every answer is `NO`, and the search runs to the low end. It must not ask `? 0`.
- x = 10^9: every answer is `YES`, and the search runs to the high end. It must not ask above 10^9.
- x = 2 and x = 999,999,999: the neighbours of the ends, where an off-by-one error shows.
- x equal to a number the program asks about, such as 500,000,000: the answer is `NO`, and x must stay possible.

## 4. Think out loud: from first idea to best solution

> "I'm paying per question, not per computation. So for each idea I count questions in the worst case and compare with 30."

Every rung below uses the same helper, `isLess(y)`: it prints `? y`, flushes, reads one line, and returns true for `YES`. The rungs differ only in which y they ask about.

The first three ask too many questions for the real judge; they are there to show how the idea grows. You can still run them here with a small x, because the Run panel plays the judge. Try `x = 987654321` to see the judge stop them after question 30, and to watch the later approaches succeed.

### Approach 1: Ask 1, 2, 3, … in order (too many questions)

#### What I say out loud

> "The first thing that works: ask about 1, then 2, then 3. As long as the answer is YES, x is bigger. The first NO is at x itself."

#### Intuition

The answers, listed for y = 1, 2, 3, …, are a row of `YES` followed by `NO` for ever. The hidden number is the position of the **first `NO`**.

```text
 y        1    2    3    4    5    6    7    8    9   …
 answer  YES  YES  YES  YES  YES  YES  NO   NO   NO  …
                                        ↑
                                        x = 7
```

This picture is worth keeping. Every rung looks for the same border and only walks to it differently.

#### Algorithm

1. Start with y = 1.
2. While y < 10^9 and the judge says `YES` to y, add 1 to y.
3. Report y.

#### Why it is correct

The loop moves from y to y + 1 only after `YES`, so every number below y is known to be less than x. When the answer is `NO`, x ≤ y; together, x = y. If y reaches 10^9, every smaller number is less than x, and x ≤ 10^9 is guaranteed, so x = 10^9 without another question.

#### Dry run

x = 7:

| Question | Answer | What I know |
|---|---|---|
| `? 1` | YES | x ≥ 2 |
| `? 2` | YES | x ≥ 3 |
| `? 3` | YES | x ≥ 4 |
| `? 4` | YES | x ≥ 5 |
| `? 5` | YES | x ≥ 6 |
| `? 6` | YES | x ≥ 7 |
| `? 7` | NO | x ≤ 7, so x = 7 |

#### Java code

```java title="Approach 1: ask 1, 2, 3, … (breaks the 30-question limit)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MAX = 1_000_000_000;
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("! " + scanUp());
        System.out.flush();
    }

    static int scanUp() throws IOException {
        int y = 1;
        while (y < MAX && isLess(y)) {           // YES: x is bigger than y, try the next number
            y++;
        }
        return y;                                // the first y with "NO", or MAX
    }

    /** Asks the judge whether y < x. */
    static boolean isLess(int y) throws IOException {
        System.out.println("? " + y);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(x) questions**: exactly x of them for x < 10^9, and 10^9 − 1 for x = 10^9. The limit of 30 is broken as soon as x > 30. Each question costs a constant amount of work, so the running time is O(x) too.

#### Space complexity

**O(1) auxiliary**: one number.

#### The bridge to the next approach

> "Each question here removes a single candidate when the answer is YES. That's the waste: after 'YES, 1 is less than x', I ask about 2, whose YES tells me almost nothing new. A YES to a larger y would remove everything up to y in one go. So let me take bigger steps, and look closely only at the end."

### Approach 2: Jump in blocks, then scan one block (too many questions)

#### What I say out loud

> "I ask about the end of each block of numbers. As long as I hear YES, the whole block is below x and I skip it. The first NO tells me which block x is in, and I scan that block one by one. Blocks of about the square root of a billion balance the two phases."

#### Intuition

It is like finding a chapter in a book: turn many pages at a time until you have gone too far, then go page by page within the last bundle.

With blocks of size B there are at most about 10^9 / B jumps and B − 1 small steps. Large blocks make the first phase short and the second one long. The sum is smallest when both are equal, at B = √(10^9) ≈ 31,623.

#### Algorithm

1. `below = 0`: a number known to be less than x.
2. While `below + B` is under 10^9 and the judge says `YES` to it, set `below = below + B`.
3. Now `below < x ≤ below + B` (or 10^9, whichever is smaller). Scan upwards from `below + 1`.

#### Why it is correct

`below` only moves to numbers with a `YES`, so `below < x` always holds. The jump phase ends with a `NO` at the end of the block, or at the end of the whole range, so x lies in the block. The scan inside the block is the previous rung.

#### Dry run

x = 7:

| Phase | Question | Answer | What I know |
|---|---|---|---|
| Jump | `? 31623` | NO | 1 ≤ x ≤ 31,623 |
| Scan | `? 1` to `? 6` | YES, six times | x ≥ 7 |
| Scan | `? 7` | NO | x = 7 |

Eight questions, one more than before: for a tiny x the jump does not help. For x = 32,768 the difference is large: 1,147 questions instead of 32,768.

#### Java code

```java title="Approach 2: jump in blocks, then scan one block (breaks the limit)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MAX = 1_000_000_000;
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("! " + jumpThenScan());
        System.out.flush();
    }

    static final int BLOCK = 31_623;             // about the square root of MAX

    static int jumpThenScan() throws IOException {
        int below = 0;                           // known: below < x
        while (below + BLOCK < MAX && isLess(below + BLOCK)) {
            below += BLOCK;
        }
        int end = Math.min(below + BLOCK, MAX);  // now below < x <= end
        int y = below + 1;
        while (y < end && isLess(y)) {
            y++;
        }
        return y;
    }

    /** Asks the judge whether y < x. */
    static boolean isLess(int y) throws IOException {
        System.out.println("? " + y);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(√M) questions**, where M = 10^9 is the size of the range: at most about M / B jumps plus B − 1 steps. The worst case is 63,244 questions, for example at x = 999,982,505 (I ran that one). That is 15,000 times better than a billion and 2,000 times too many.

#### Space complexity

**O(1) auxiliary**.

#### The bridge to the next approach

> "The jumps have a fixed size, so I need many of them for a large x. After one YES at B, why ask about 2B next? If x is huge, I should speed up. What if every step is twice as long as the last one? Then 30 doublings pass a billion. And inside the final block, scanning one by one is the same waste again. There I can ask about the middle and throw away half of the block, whatever the answer is."

### Approach 3: Double, then halve (too many questions)

#### What I say out loud

> "I ask about 1, 2, 4, 8, and so on, until I get a NO. Now x is between two neighbouring powers of two. Then I repeatedly ask about the middle of that range: YES keeps the upper half, NO keeps the lower half."

#### Intuition

Two ideas work together. Doubling finds the right **size** of x quickly, even if nobody told us an upper limit. This is called **exponential search**. Halving then finds the exact place: each answer removes half of what is left. That second phase is **binary search** ([[a3-binary-search|Binary Search]]).

#### Algorithm

1. `lo = 1`, `hi = 1`. While `hi < 10^9` and the judge says `YES` to `hi`: set `lo = hi + 1` and double `hi`, but never beyond 10^9.
2. While `lo < hi`: ask about `mid`, the middle rounded down. `YES`: `lo = mid + 1`. `NO`: `hi = mid`.
3. Report `lo`.

#### Why it is correct

`lo ≤ x` always holds, because `lo` moves only past numbers with a `YES`. The first loop ends with a `NO` at `hi`, or with `hi = 10^9`, so then `x ≤ hi` too. The second loop keeps `lo ≤ x ≤ hi` with every answer and shrinks the range each time, until one number is left.

#### Dry run

x = 7:

| Phase | Question | Answer | lo | hi |
|---|---|---|---|---|
| Double | `? 1` | YES | 2 | 2 |
| Double | `? 2` | YES | 3 | 4 |
| Double | `? 4` | YES | 5 | 8 |
| Double | `? 8` | NO | 5 | 8 |
| Halve | `? 6` | YES | 7 | 8 |
| Halve | `? 7` | NO | 7 | 7 |

Six questions, the fewest so far.

#### Java code

```java title="Approach 3: double, then halve (breaks the limit when x > 32,768)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MAX = 1_000_000_000;
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("! " + doubleThenHalve());
        System.out.flush();
    }

    static int doubleThenHalve() throws IOException {
        int lo = 1;                              // always: lo <= x
        int hi = 1;
        while (hi < MAX && isLess(hi)) {         // YES: x is above hi, so look twice as far
            lo = hi + 1;
            hi = Math.min(2 * hi, MAX);          // "? y" with y > 10^9 is not allowed
        }
        while (lo < hi) {                        // now lo <= x <= hi
            int mid = lo + (hi - lo) / 2;
            if (isLess(mid)) {
                lo = mid + 1;
            } else {
                hi = mid;
            }
        }
        return lo;
    }

    /** Asks the judge whether y < x. */
    static boolean isLess(int y) throws IOException {
        System.out.println("? " + y);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(log x) questions.** If x lies between 2^k + 1 and 2^(k+1), below the cap at 10^9, the doubling phase asks k + 2 questions and the halving phase k more, 2k + 2 together. For x up to 2^15 = 32,768 that is at most 30. For x = 32,769 it is 32, and the limit is broken. The largest count I measured was 59, at x = 569,548,986 (two million values tried).

#### Space complexity

**O(1) auxiliary**.

#### The bridge to the next approach

> "Logarithmic, but about twice as many questions as I'm allowed. Where do they go? Half of them find an upper bound for x. But I already have one: the statement says x is at most a billion. So the doubling phase answers a question that nobody asked. I drop it and start halving from the full range."

### Approach 4: Halve the range (recommended)

#### What I say out loud

> "I keep the range of possible values, from lo to hi, starting with 1 to a billion. I ask about the middle, rounded down. YES means the middle is less than x, so x is above it: lo becomes mid plus 1. NO means x is at most the middle: hi becomes mid. I keep mid in that case, because NO is also the answer when mid is x. When one number is left, that's x."

#### Intuition

The candidates always form one block, and each answer cuts the block in two. I don't know which part the judge will leave me, so I make both parts as equal as possible. Then even the worse answer removes half.

```text
 lo                     mid                     hi
 |———————————————————————|——————————————————————|
        NO: x is here,          YES: x is here,
        mid included            mid excluded
```

This is a [[a3-lower-upper-bounds|lower-bound search]]: it finds the first y whose answer is `NO`.

#### Algorithm

1. `lo = 1`, `hi = 10^9`.
2. While `lo < hi`:
   1. `mid = lo + (hi − lo) / 2`, rounded down.
   2. If the judge says `YES` to `mid`, set `lo = mid + 1`. Otherwise set `hi = mid`.
3. Report `lo`.

#### Why it is correct

**The invariant:** `lo ≤ x ≤ hi` before every question.

- **It holds at the start**, because the statement guarantees 1 ≤ x ≤ 10^9.
- **`YES` keeps it.** `mid < x` and both are whole numbers, so `x ≥ mid + 1`.
- **`NO` keeps it.** It means `x ≤ mid`.
- **The range shrinks every time.** With `lo < hi` and `mid` rounded down, `lo ≤ mid < hi`. So `hi = mid` makes the range smaller, and so does `lo = mid + 1`.
- **At the end** `lo = hi`, and x is between them, so x = `lo`. No confirming question is needed.
- **Every question is legal**, since `mid` lies between 1 and 10^9.

**Why 30 questions are enough.** Of s candidates, the larger part after a question has s / 2, rounded up. Repeating that 30 times on 10^9 gives 10^9 / 2^30 rounded up, which is 1.

**The 25-second version to say to the interviewer:**

> "x is always between lo and hi. I ask about the middle: YES moves lo to the number after it, NO moves hi onto it, because NO also covers equality. Both answers shrink the range, so it ends with one number, and that must be x. A billion is less than 2 to the 30, so 30 halvings are enough."

#### Dry run

x = 7. The first 27 answers are all `NO`, and each one halves the range from above:

| Question no. | lo | hi | mid | Answer | Action |
|---|---|---|---|---|---|
| 1 | 1 | 1,000,000,000 | 500,000,000 | NO | hi = 500,000,000 |
| 2 | 1 | 500,000,000 | 250,000,000 | NO | hi = 250,000,000 |
| 3 | 1 | 250,000,000 | 125,000,000 | NO | hi = 125,000,000 |
| … | 1 | halved each time | … | NO | … |
| 26 | 1 | 30 | 15 | NO | hi = 15 |
| 27 | 1 | 15 | 8 | NO | hi = 8 |
| 28 | 1 | 8 | 4 | YES | lo = 5 |
| 29 | 5 | 8 | 6 | YES | lo = 7 |
| 30 | 7 | 8 | 7 | NO | hi = 7 |

`lo = hi = 7`, so the program prints `! 7`. All 30 questions were used. The full list appears when you run the program below.

#### Java code

```java title="Approach 4: halve the range (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MAX = 1_000_000_000;
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("! " + findHidden());
        System.out.flush();
    }

    static int findHidden() throws IOException {
        int lo = 1;
        int hi = MAX;                            // invariant: lo <= x <= hi
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;        // rounded down, so mid < hi
            if (isLess(mid)) {
                lo = mid + 1;                    // mid < x: mid itself is ruled out
            } else {
                hi = mid;                        // x <= mid: mid may be the answer, keep it
            }
        }
        return lo;                               // one candidate left
    }

    /** Asks the judge whether y < x. */
    static boolean isLess(int y) throws IOException {
        System.out.println("? " + y);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(log M) questions**, where M = 10^9: always 29 or 30. After 29 halvings, one or two candidates are left, and only two need another question. x = 10^9 takes 29 questions, and x = 1 and x = 7 take 30. The computation around the questions is a few additions each.

#### Space complexity

**O(1) auxiliary**: three integers.

#### The bridge to the next approach

> "This meets the limit and can't be improved in the worst case. There's another way to see the same 30 questions, which avoids the choice between mid and mid plus 1. A number below 2 to the 30 has 30 binary digits. Can each question tell me one digit?"

### Approach 5: Build x − 1 bit by bit

#### What I say out loud

> "I look for the largest number that is less than x, which is x minus 1. I build it from its highest binary digit down. For each power of two, from 2 to the 29 to 1, I ask: if I add this, am I still below x? On YES I keep it, on NO I leave it out. At the end I add 1."

#### Intuition

It is like weighing an object with weights of 512, 256, 128, … grams. Start with the heaviest one. If the pan with the weights is still too light, leave the weight on, otherwise take it off. The weights left on the pan are the binary digits of the result ([[a13-powers-of-two|Powers of Two]]).

Why x − 1 and not x? The judge says `YES` exactly to the numbers below x, and the largest of those is x − 1.

#### Algorithm

1. `base = 0`.
2. For `step` = 2^29, 2^28, …, 2, 1: let `y = base + step`. If y < 10^9 and the judge says `YES` to y, set `base = y`.
3. Report `base + 1`.

#### Why it is correct

**The invariant:** before each step, `base < x ≤ base + 2 · step`.

- **At the start** it says 0 < x ≤ 2^30, which is true since x ≤ 10^9.
- **`YES`** means `base + step < x`. Moving `base` there leaves an interval of length `step`, twice the next step.
- **`NO`** means `x ≤ base + step`, which is the invariant for the next step with the same `base`.
- **If y ≥ 10^9**, the answer would be `NO`, because x ≤ 10^9 ≤ y. So the program skips the question. For y above 10^9 it has to: such a question is not allowed.
- **After step 1**, `base < x ≤ base + 1`, so x = `base + 1`.

Every y asked is at least 1, because `step ≥ 1`.

#### Dry run

x = 7, so the target is x − 1 = 6, which is 110 in binary:

| step | y = base + step | Answer | base after |
|---|---|---|---|
| 2^29 | 536,870,912 | NO | 0 |
| … | each smaller power down to 8 | NO | 0 |
| 4 | 4 | YES | 4 |
| 2 | 6 | YES | 6 |
| 1 | 7 | NO | 6 |

The program reports 6 + 1 = 7 after 30 questions.

#### Java code

```java title="Approach 5: build x − 1 bit by bit"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static final int MAX = 1_000_000_000;
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        System.out.println("! " + buildFromBits());
        System.out.flush();
    }

    static int buildFromBits() throws IOException {
        int base = 0;                            // always: base < x <= base + 2 * step
        for (int step = 1 << 29; step > 0; step >>= 1) {
            int y = base + step;
            if (y < MAX && isLess(y)) {          // y >= MAX cannot be below x: no need to ask
                base = y;                        // this bit of x - 1 is 1
            }
        }
        return base + 1;                         // base is x - 1
    }

    /** Asks the judge whether y < x. */
    static boolean isLess(int y) throws IOException {
        System.out.println("? " + y);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().equals("YES");
    }
}
```

#### Time complexity

**O(log M) questions**: the loop runs 30 times and asks at most once per round. A few skipped questions make it shorter near the top of the range: x = 10^9 takes 21.

#### Space complexity

**O(1) auxiliary**: two integers.

## 5. Comparison table

M = 10^9 is the size of the range. The cost that counts is the number of questions. Nothing is randomised, so expected and worst case have the same bound.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Ask 1, 2, 3, … | O(x) | O(M): 999,999,999 questions | O(1) |
| 2. Jump in blocks | O(√M) | O(√M): 63,244 questions | O(1) |
| 3. Double, then halve | O(log x) | O(log M): 59 questions measured | O(1) |
| 4. Halve the range | O(log M) | O(log M): 30 questions | O(1) |
| 5. Bit by bit | O(log M) | O(log M): 30 questions | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Ask 1, 2, 3, … | Never needs more than one `NO` | Breaks the limit for x > 30 | When a `NO` is very expensive and allowed once |
| 2. Jump in blocks | Never needs more than two `NO`s | Far too many questions | When only a few `NO`s are allowed |
| 3. Double, then halve | Needs no upper bound; cheap for small x | Breaks the limit for x > 32,768 | When the range has no known end |
| 4. Halve the range | Meets the limit; one clear invariant | The two updates are not symmetric | The answer to give |
| 5. Bit by bit | No midpoint, no `lo` and `hi` to confuse | Must skip y ≥ 10^9; finds x − 1 | When you prefer building a number from its digits |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** halving the range (Approach 4). It uses 29 or 30 questions, and its correctness is one invariant.

**Is it optimal?** In the worst case, yes. A program that asks at most q questions can see at most 2^q different sequences of answers, and it must report the same number whenever it sees the same sequence. It has to be able to report 10^9 different numbers, so 2^q ≥ 10^9. Since 2^29 = 536,870,912 is too small, q must be at least 30.

**When another approach is better in practice:** if the range had no known upper end, double first and then halve. If a `NO` cost much more than a `YES`, the slow rungs become interesting; section 10 has that case.

**When to stop:** when the count is 30 and you have checked x = 1 and x = 10^9. Saving a question for some values of x does not improve the worst case.

## 7. Interview script: code it and test it

### What I say while coding

> "First the helper: print the question, flush, read the answer, compare with YES. Everything about the protocol is in one place."

> "lo is 1, not 0. With lo at 0, the search could ask about 0, which isn't allowed."

> "The loop runs while lo < hi. On YES, lo = mid + 1. On NO, hi = mid. And mid is rounded down, so it's always below hi and the range always shrinks."

> "Then I print the report and flush once more."

### Testing out loud

**Normal case, x = 7:** the table in Approach 4. The last questions are 8, 4, 6, 7, and the report is 7 after 30 questions.

**x = 1:** every answer is `NO`. `hi` falls to 15, 8, 4, 2, and the last question is `? 1`, answered `NO`, so `hi = 1`. The program reports 1 after 30 questions and never asks about 0.

**x = 2:** the same path until `lo = 1`, `hi = 2`. `? 1` is answered `YES`, so `lo = 2`. It reports 2 after 30 questions.

**x = 10^9:** every answer is `YES`. `lo` climbs to 999,999,998, and `mid` is 999,999,999. `YES` makes `lo = 10^9`. It reports 10^9 after 29 questions, without asking about it.

**x = 999,999,999:** the same path up to `? 999999999`, now answered `NO`, so `hi = 999,999,999`. One more question, `? 999999998`, is answered `YES`. It reports 999,999,999 after 30 questions.

**x = 500,000,000:** the first question is about x itself. The answer is `NO`, `hi` becomes 500,000,000, and x stays in the range to the end.

## 8. Time plan for the interview

This problem is short. In a 45-minute interview it should take 15 to 20 minutes, and the rest goes to follow-ups or a second problem.

| Phase | Time | What to get done |
|---|---|---|
| Understand the protocol | 2–3 min | Only two answers, equality gives `NO`, flushing, the report is not counted |
| Count questions | 3 min | One by one is too slow; two answers each, so 2^30 outcomes |
| State the invariant | 2 min | `lo ≤ x ≤ hi`, and what each answer does to it |
| Code | 4 min | The helper and the loop |
| Test | 4 min | x = 7, x = 1, x = 10^9 |
| Discussion | the rest | Why 30 is the minimum, unknown range, wrong answers |

**Where the time should go:** the two updates. Say aloud what `YES` and `NO` mean for `mid` itself before you write them.

**If you are stuck:** play the game with the numbers 1 to 8 on paper. Cross out what each answer rules out. The rule for the next question, and the reason for keeping the middle after a `NO`, can both be read off the paper.

## 9. Interviewer challenges

### About the updates

#### Why `lo = mid + 1` but `hi = mid`? It looks inconsistent.

**What they are testing:** whether the updates come from the question asked or from memory.

**How to reason:** translate each answer into an inequality, then ask whether `mid` satisfies it.

**What I say:** "The question is 'mid < x?'. YES means x is strictly above mid, so mid is out. NO means x is at most mid, so mid is still in. The updates differ because the two answers treat equality differently."

**Nuance:** with `hi = mid - 1`, the program loses x whenever it asks about x itself. For x = 7 it then reports 6. It does not fail for every x: it reports 1, 2 and 8 correctly, because it never asks about them at the wrong moment.

#### What happens if you round the middle up?

**What they are testing:** whether you check that the loop ends.

**How to reason:** take the smallest range, `hi = lo + 1`, and apply both updates.

**What I say:** "With two candidates, rounding up gives mid = hi. A NO then sets hi = mid, which changes nothing, and the same question is asked for ever. With rounding down, mid = lo, and both answers leave one candidate."

**Nuance:** rounding up is right for the mirrored pair of updates, `lo = mid` and `hi = mid - 1`, which would fit the question "is y ≤ x?".

### About the limit

#### Could a smarter strategy do it in 29 questions?

**What they are testing:** whether you can argue about all possible programs, not only yours.

**How to reason:** count the different conversations.

**What I say:** "No. With 29 yes-or-no answers, there are at most 2^29, about 537 million, different conversations. The program's report depends only on the conversation, so it can report at most 537 million different numbers. It needs a billion."

**Nuance:** this is about the worst case. A strategy may be faster for some values: doubling finds x = 7 in 6 questions. It pays for that with up to 59 for others.

#### Would you use the search from "Guess Number", which stops at equality?

**What they are testing:** whether you notice that the answers carry less information here.

**How to reason:** see what it takes to detect equality with this question.

**What I say:** "There, the judge has three answers and says when I've hit the number. Here I'd have to simulate that with a second question, 'mid + 1 < x?' or similar, in many rounds. That can double the count, and the limit is exactly 30. So I don't look for equality. I shrink the range until one number is left."

**Nuance:** [[nc-guess-number-higher-or-lower|Guess Number Higher or Lower]] uses `while (lo <= hi)` with `mid - 1` and `mid + 1`. Copying only its loop condition into this problem breaks it: at `lo = hi`, a `NO` changes nothing, and the program repeats that question until the judge stops it.

## 10. Follow-up questions the interviewer might ask

**"There is no upper bound on x."**
Double until the first `NO`, then halve between the last two powers: about 2 log₂ x questions. That is the third rung above without the cap. Use `long` if x can pass the `int` range.

**"The judge may give a wrong answer once during the whole conversation."**
Ask every question twice. If the two answers agree, they are right, because two wrong answers are impossible. If they differ, ask a third time and trust that answer: the one lie is used up. That takes at most 2 · 30 + 1 = 61 questions. Cleverer schemes need fewer.

**"The judge may say `NO` only once."**
After the first `NO` I need to know x, so I can never skip a number: ask 1, 2, 3, …, up to 10^9 − 1 questions. This is the well-known egg-drop problem with one egg.

**"And if it may say `NO` twice?"**
Jump until the first `NO`, then scan upwards from the last `YES`. Make each jump one shorter than the previous one, so that the total stays the same wherever the first `NO` comes. Jumps of t, t − 1, t − 2, … cover t(t + 1) / 2 numbers, which reaches 10^9 at t = 44,721 questions.

**"You may ask k questions at once and get all the answers together."**
k questions cut the range into k + 1 parts. Choose equal parts: about log(M) / log(k + 1) rounds instead of log₂ M.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating `NO` as "y is too big".** It means "y is too big, or y is x".
- **Spending a question to confirm the answer.** When one candidate is left, it is x. With a limit of exactly 30, a confirming question is one too many.
- **Trusting a search because it is O(log n).** Doubling and then halving is logarithmic, and it still breaks the limit for x > 32,768. Count the questions.

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Not flushing
> The question stays in the program's buffer, the judge waits for a question, and the program waits for an answer. On the real judge this ends as a timeout or an error, although the logic is right. It happens as soon as you print through a `PrintWriter` or a `BufferedWriter` without calling `flush()`.

> [!MISTAKE] `hi = mid - 1` after `NO`
> x = 7 is reported as 6, and x = 774,378,498 as 774,378,497.

> [!MISTAKE] Starting with `lo = 0`
> For x = 1 the range shrinks to 0..1 after 29 questions, and the next one is `? 0`, which is not allowed. Only x = 1 triggers it, so the bug is easy to miss.

> [!MISTAKE] `while (lo <= hi)` with `hi = mid`
> When `lo = hi = x`, the question about x is answered `NO`, nothing changes, and the program asks it again until question 31.

- **`lo = mid` after `YES`.** With `lo = 6`, `hi = 7` the middle is 6, the answer is `YES`, and `lo` stays 6: an endless loop for x = 7.
- **Forgetting `+ 1` in Approach 5.** The loop finds x − 1, so x = 7 is reported as 6.
- **Not skipping large y in Approach 5.** For x = 10^9, the fourth question would be `? 1006632960`, which is above the allowed 10^9.

**Is `(lo + hi) / 2` a bug here?** No. Both are at most 10^9, so the sum is at most 2 · 10^9, which is below the largest `int`, 2,147,483,647. I still write `lo + (hi - lo) / 2`, because it stays correct if the range grows.

## 12. Pattern recognition

**The pattern:** binary search with an oracle. The data is not in memory; a yes-or-no question tells you on which side of a border you are.

**Signals in the problem statement:**

- "Interactive", with a small limit on the number of questions.
- The limit is close to a logarithm: 30 for 10^9, since 2^30 is a little more than 10^9.
- The answers are monotone: once `NO`, always `NO` for larger y.

**Related problems in this list:**

- [[nc-guess-number-higher-or-lower|Guess Number Higher or Lower]]: the same game with a third answer, "correct", which allows the symmetric updates.
- [[nc-search-insert-position|Search Insert Position]]: the same lower-bound loop on a sorted array.
- [[nc-find-in-mountain-array|Find in Mountain Array]]: another limit on calls, where three searches share the budget.
- [[nc-koko-eating-bananas|Koko Eating Bananas]]: here you compute the oracle's answer yourself, and look for the first value that works.

**Takeaway:** write down what each answer proves about `mid` itself, and derive the update from that sentence. Then count the questions.

## 13. 60-second revision card

**Key insight:** the answers are `YES … YES NO … NO`, and x is the first `NO`. Asking about the middle removes half of the candidates, whatever the answer.

**Invariant:** `lo ≤ x ≤ hi`.

**Complexity:** 29 or 30 questions for 10^9 candidates, and 30 is the minimum for the worst case, because 2^29 < 10^9. O(1) space.

**Code skeleton:**

```java title="Hidden Integer, compact version"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // about 30 short lines: Scanner is fast enough
        int lo = 1, hi = 1_000_000_000;              // lo <= x <= hi
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            System.out.println("? " + mid);
            System.out.flush();
            if (in.next().equals("YES")) lo = mid + 1;   // mid < x
            else hi = mid;                               // x <= mid
        }
        System.out.println("! " + lo);
        System.out.flush();
    }
}
```

**Main traps:**

- `NO` keeps `mid`: `hi = mid`.
- Start at `lo = 1`, so that `? 0` never happens.
- Flush after every line.
- No confirming question: when `lo == hi`, report.

**What to say in one breath:** "x is always between lo and hi. I ask whether the middle is less than x: YES moves lo past the middle, NO moves hi onto it. A billion is less than 2 to the 30, so 30 questions are enough, and no strategy can guarantee fewer."
