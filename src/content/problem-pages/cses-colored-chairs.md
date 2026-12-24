---
problemId: cses-colored-chairs
title: Colored Chairs
source: cses
sourceUrl: https://cses.fi/problemset/task/3273
difficulty: medium
patterns: [interactive, binary-search, parity, invariant]
relatedLessons: [a3-binary-search, a3-binary-search-on-answer, a14-deriving-optimization, a14-edge-cases, a2-array-string-traversal]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n chairs in a circle, and n is **odd**. Every chair is red or blue. Chair 1 stands next to chair 2, chair 2 next to chair 3, and so on, and chair n stands next to chair 1.

You cannot see the colors. Your program may ask for the color of one chair at a time, at most 20 times. Then it has to name two neighbouring chairs with the same color.

This is an **interactive** problem: the program first reads n, then prints a question, reads the answer, prints the next question, and so on.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `? i`, with 1 ≤ i ≤ n | "What color is chair i?" | `R` or `B` |
| `! i` | "Chairs i and i + 1 have the same color." For i = n, the second one is chair 1. | nothing; your program must end |

**Example 1** (the conversation from the CSES statement, n = 5)

```text
program      judge
             5
? 1          R
? 2          B
? 3          B
! 2
```

Chairs 2 and 3 are both blue. The colors of chairs 4 and 5 were never needed.

**Example 2** (an extra example, n = 3, colors R B R)

- Chairs 1 and 2 differ, and chairs 2 and 3 differ.
- Chairs 3 and 1 are neighbours too, because the chairs stand in a circle. Both are red, so the report is `! 3`.

If there are several pairs, any of them is accepted.

**What the problem statement guarantees and requires**

- 3 ≤ n ≤ 2 · 10^5, and n is odd.
- At most 20 questions. The report is not a question.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends after its report. Time limit: 1 second.

## 2. Practice first: try it before reading on

Stop here if you have not solved this yet. The code is about 15 lines. The idea behind it is what the interview is about.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Draw circles with 3, 5 and 7 chairs. Try to color them so that *no* two neighbours are equal. What happens?
3. Do the same with 4 and 6 chairs.
4. Now ask a friend to hide the colors of 9 chairs. After each answer, mark where you are *sure* that an equal pair must be.
5. Write the program and count its questions for n = 199,999 with only one equal pair, at different places.

Open a hint only after four minutes without progress. After each hint, close it and try again.

> [!HINT] Hint 1: a small nudge
> Walk from chair to chair and suppose that the color changes at every step. After an even number of steps, which color do you see? After an odd number? Now use that n is odd.

> [!HINT] Hint 2: the kind of tool you need
> Two known chairs already tell you something about all chairs between them: if their colors do not fit to "changes at every step", an equal pair must be hidden in between. Find a way to make such a stretch shorter with every question.

> [!HINT] Hint 3: almost the whole plan
> Ask for chair 1 and treat chair n + 1 as chair 1 again. This stretch has odd length and equal colors at its ends, so it contains an equal pair. Ask for the chair in the middle. At least one of the two halves does not fit to a perfect change of colors. Continue with that half until its ends are neighbours.

**Check yourself before revealing the walkthrough**

- [ ] I can say why an equal pair always exists
- [ ] My program finds the pair that consists of chair n and chair 1, and reports it as `! n`
- [ ] It never asks for chair n + 1
- [ ] It asks at most 20 questions for n = 199,999
- [ ] It works although red and blue may be mixed in any order

## 3. Interview script: understand the problem (≈3 min)

**Me:** An odd number of chairs in a circle, two colors, and I need two equal neighbours with at most 20 questions. Is it certain that such a pair exists?

**Interviewer:** What do you think?

**Me:** Suppose there were none. Then the color changes at each step around the circle. After n steps I'm back at chair 1. But an odd number of changes turns red into blue. Chair 1 would have to differ from itself. So a pair must exist.

**Interviewer:** Good. That is why n is odd.

**Me:** With 4 chairs, R B R B has no pair at all. So I should use the oddness, and not only for the existence.

**Interviewer:** Keep that in mind.

**Me:** I need only one pair, not all of them?

**Interviewer:** Any one.

**Me:** And for `! i` with i = n, the second chair is chair 1. Let me do an example by hand: R B B R B. Chair 1 is red, chair 3 is blue. Two steps with a change at each step would bring me back to red. So something went wrong between 1 and 3. I ask for chair 2: blue. Chairs 1 and 2 differ, so the pair is 2 and 3.

**Interviewer:** Interesting. You knew that a pair was there before you had seen it.

**Me:** Yes. That's the lever, I think.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n is odd | An equal pair always exists, and the whole circle is a stretch that must contain one. |
| 3 ≤ n ≤ 2 · 10^5 | The largest odd n is 199,999. Halving it takes 18 steps, because 2^17 = 131,072 < 199,999 ≤ 2^18 = 262,144. |
| At most 20 questions | The real limit. It fits a halving with 18 steps and leaves two spare questions. |
| Chair n + 1 means chair 1 | The pair (n, 1) counts and is reported as `! n`. |
| `? i` needs 1 ≤ i ≤ n | The program must not send `? n+1`. It knows that color already. |
| Flush after each line | Print, flush, then read. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Any equal pair is accepted | I may follow one half and forget the other one, even if it also contains a pair. |
| The colors follow no pattern | I cannot assume anything about a single chair, only about distances. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The colors are fixed before the first question | Then the color of chair 1 from the start is still valid at the end of the circle. |

### Edge cases I will keep in mind

- n = 3, the smallest circle, with the pair at any of the three places.
- The only pair is (n, 1), as in R B R.
- The only pair is (1, 2).
- All chairs have the same color: many pairs.
- n = 199,999 with a single pair: the number of questions must stay at 20 or below.

## 4. Think out loud: from first idea to best solution

> "Existence is settled. Now I count questions. For each idea I ask: where can a single equal pair hide so that I find it late?"

Every rung uses the same helper `color(i)`: it prints `? i`, flushes, and returns `R` or `B`. In the Run panel you type the hidden colors, for example `chairs = "RBRBRBBRB"`. The panel's judge first says whether the report is correct, because different programs may find different pairs.

### Approach 1: Walk around the circle (too many questions)

#### What I say out loud

> "I ask for chair 1, chair 2, chair 3 and so on, and compare each color with the one before. At the first equal pair I stop."

#### Intuition

This is the direct reading of the task. With mixed colors it stops early: for random colors, each step finds a pair with probability 1/2. The bad case is a circle that alternates almost everywhere.

#### Algorithm

1. Ask for chair 1.
2. For i = 2, …, n: ask for chair i. If its color equals the previous one, report i − 1.
3. If the loop ends without a report, report n.

#### Why it is correct

A report inside the loop names two neighbours that were seen to be equal. If the loop ends, the pairs (1, 2), …, (n − 1, n) are all different. A pair must exist, because n is odd, and (n, 1) is the only one left.

#### Dry run

Colors R B R B R B B R B, so n = 9:

| Question | Answer | Previous color | Decision |
|---|---|---|---|
| `? 1` | R | – | nothing to compare |
| `? 2` | B | R | different, go on |
| `? 3` | R | B | different, go on |
| `? 4` | B | R | different, go on |
| `? 5` | R | B | different, go on |
| `? 6` | B | R | different, go on |
| `? 7` | B | B | equal: report 6 |

Seven questions.

#### Java code

```java title="Approach 1: walk around the circle (breaks the limit for some circles with n > 20)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println("! " + walkAround(n));
        System.out.flush();
    }

    static int walkAround(int n) throws IOException {
        char previous = color(1);
        for (int i = 2; i <= n; i++) {
            char current = color(i);
            if (current == previous) return i - 1;
            previous = current;
        }
        return n;                                // only the pair (n, 1) is left
    }

    /** Asks the judge for the color of chair i: 'R' or 'B'. */
    static char color(int i) throws IOException {
        System.out.println("? " + i);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().charAt(0);
    }
}
```

#### Time complexity

**O(n) questions** in the worst case: n of them if the only pair is (n − 1, n) or (n, 1). That is 199,999 for the largest n. For random colors, the expected number is about 3.

#### Space complexity

**O(1) auxiliary**: two colors.

#### The bridge to the next approach

> "I compare only neighbours, so each question checks one step. But I know more. If the color changed at every step, I could predict chair 100 from chair 1: 99 steps, an odd number, so the other color. If chair 100 has a different color than predicted, there must be an equal pair between them. One question then checks 99 steps. So I can jump."

### Approach 2: Check whole blocks by parity (too many questions)

#### What I say out loud

> "I jump ahead by about the square root of n. At each stop I check whether the color fits to a perfect alternation since the last stop. If it does, I jump on. If it doesn't, an equal pair is inside this block, and I walk through it."

#### Intuition

**Parity** means whether a number is even or odd. For a stretch between two chairs with known colors, compare what should happen with what is there:

| Distance | If the color changes at every step | The stretch is **broken** if |
|---|---|---|
| even | the ends are equal | the ends are different |
| odd | the ends are different | the ends are equal |

A broken stretch must contain an equal pair, because without one the color would change at every step.

```text
 chair     1    2    3    4    5    6    7    8    9   (1)
 color     R    .    .    B    .    .    B    .    .    R
           |--- 3 steps --|--- 3 steps --|
             differ: fits   equal: BROKEN
```

Be careful with the other direction. A stretch that fits may still contain equal pairs: R R R B has distance 3 and different ends. Then it contains an even number of equal pairs, here two. The program may jump over them, because it needs only one pair somewhere.

#### Algorithm

1. `size` = the square root of n, rounded up. Ask for chair 1.
2. Look at the stretch from `lo` to `hi = lo + size`, but at most to chair n + 1, which is chair 1 with its known color. If the stretch is not broken, set `lo = hi` and repeat.
3. When a broken stretch is found, walk through it from `lo`. Report the first equal pair. If all pairs except the last one differ, report the last one.

#### Why it is correct

**A broken stretch is always found.** Suppose that all stretches fit. Then the color at each stop is the one that a perfect alternation from chair 1 would give there. The last stop is chair n + 1, at distance n from chair 1. The distance is odd, so the color there would have to differ from chair 1. But it is chair 1. So at least one stretch is broken.

**A broken stretch contains an equal pair**, as shown above. The walk checks its pairs from left to right. If all but the last one differ, the last one must be equal, and no question is needed for it.

#### Dry run

Colors R B R B R B B R B, n = 9, so `size` = 3:

| Phase | Question | Answer | Check | Decision |
|---|---|---|---|---|
| Start | `? 1` | R | – | `lo` = 1 |
| Jump | `? 4` | B | 1 to 4: odd distance, different | fits, `lo` = 4 |
| Jump | `? 7` | B | 4 to 7: odd distance, equal | broken: the pair is in 4..7 |
| Walk | `? 5` | R | 4 and 5 differ | go on |
| Walk | `? 6` | B | 5 and 6 differ | only 6 and 7 are left: report 6 |

Five questions instead of seven.

#### Java code

```java title="Approach 2: check whole blocks by parity (breaks the limit for some n > 109)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println("! " + checkBlocks(n));
        System.out.flush();
    }

    static int checkBlocks(int n) throws IOException {
        int size = 1;
        while (size * size < n) size++;          // the square root of n, rounded up
        char first = color(1);
        int lo = 1;
        char cLo = first;
        while (true) {
            int hi = Math.min(lo + size, n + 1);
            char cHi = hi == n + 1 ? first : color(hi);   // chair n + 1 is chair 1
            if (isBroken(lo, cLo, hi, cHi)) break;
            lo = hi;
            cLo = cHi;
        }
        int end = Math.min(lo + size, n + 1);    // an equal pair is somewhere in lo..end
        while (lo + 1 < end) {
            char next = color(lo + 1);
            if (next == cLo) return lo;
            lo++;
            cLo = next;
        }
        return lo;                               // only the last pair of the block is left
    }

    /** True if the colors at the two ends cannot belong to a perfect alternation between them. */
    static boolean isBroken(int i, char ci, int j, char cj) {
        boolean oddDistance = (j - i) % 2 == 1;
        return (ci == cj) == oddDistance;
    }

    /** Asks the judge for the color of chair i: 'R' or 'B'. */
    static char color(int i) throws IOException {
        System.out.println("? " + i);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().charAt(0);
    }
}
```

#### Time complexity

**O(√n) questions** in the worst case: at most about n / size jumps and size − 1 steps in one block. For random colors about 5 are enough, because each block is broken with probability 1/2. The largest count for n = 199,999 was 894, with a single pair in the last full block. Up to n = 109 the program stays within 20.

#### Space complexity

**O(1) auxiliary**.

#### The bridge to the next approach

> "The jumps gave me something valuable: a stretch that surely contains a pair. And then I walk through it chair by chair, as if I had forgotten the trick. Why not apply the parity check inside the broken stretch again? If I ask for its middle chair, I get two shorter stretches. Can both of them fit? No, because then the whole stretch would fit. So at least one half is broken. And I don't need the jumps to find a first broken stretch: the whole circle is one."

### Approach 3: Halve the broken stretch (recommended)

#### What I say out loud

> "I ask for chair 1. From chair 1 once around to chair 1 again is a stretch of odd length n with equal ends, so it's broken. I ask for the chair in the middle and check the left part. If it's broken, I continue there. If it fits, the right part must be broken, and I continue there. When the two ends are neighbours, a broken stretch means that they have the same color."

#### Intuition

This is [[a3-binary-search|binary search]], but not in a sorted row. Nothing here is sorted, and there is no point from which on everything is "large". What gets halved is a **promise**: "between these two chairs there is an equal pair".

Here is the picture. Under every chair, write whether its color fits to a perfect alternation that starts at chair 1 (R B R B …):

```text
 chair          1  2  3  4  5  6  7  8  9  (10 = chair 1)
 color          R  B  R  B  R  B  B  R  B   R
 alternation    R  B  R  B  R  B  R  B  R   B
 fits?          +  +  +  +  +  +  -  -  -   -
                                 ^
                       the sign changes: chairs 6 and 7 are equal
```

Two neighbours have the same color exactly where the sign changes. The row starts with `+`. It ends with `-`, because n is odd. So there must be a change somewhere, and asking for the middle keeps a `+` on the left end and a `-` on the right end. There may be several changes. The search finds one of them, and that is enough.

```mermaid title="One question of the search"
flowchart TD
    A["lo..hi is broken"] --> B{"hi - lo = 1?"}
    B -->|"yes"| C["report lo"]
    B -->|"no"| D["ask for the middle chair"]
    D --> E{"is lo..mid broken?"}
    E -->|"yes"| F["hi = mid"]
    E -->|"no"| G["lo = mid"]
    F --> A
    G --> A
```

Notice that both answers lead back to the same box: a shorter stretch that is broken again.

#### Algorithm

1. Ask for chair 1. Set `lo = 1` and `hi = n + 1`.
2. While `hi − lo > 1`:
   1. `mid` = the middle of `lo` and `hi`, rounded down. Ask for its color.
   2. If the stretch from `lo` to `mid` is broken, set `hi = mid`.
   3. Otherwise set `lo = mid` and remember its color.
3. Report `lo`.

The color at `hi` is never needed. The invariant takes care of that end.

#### Why it is correct

**The invariant:** the stretch from `lo` to `hi` is broken.

- **At the start** the distance is n, which is odd, and both ends are chair 1. Equal ends at an odd distance: broken.
- **If the left half is broken**, it becomes the new stretch.
- **If the left half fits, the right half is broken.** Suppose both halves fit. Then `mid` has the color that a perfect alternation from `lo` gives there, and `hi` has the color that a perfect alternation from `mid` gives. Together, `hi` fits to an alternation from `lo`. But the whole stretch is broken, a contradiction.
- **It ends**, because `mid` lies strictly between `lo` and `hi` as long as they are not neighbours.
- **At the end** the distance is 1, which is odd, so "broken" means that the two ends have the same color. The report is right, also for `lo = n`, where the neighbour is chair 1.
- **All questions are legal**: `mid` is always between 2 and n.

**Why 20 questions are enough.** One question goes to chair 1. After that, each question replaces the length by at most its half, rounded up. 199,999 ≤ 2^18, so 18 more questions reach the length 1. That makes 19.

**The 25-second version to say to the interviewer:**

> "If the color changed at every step, chair i would be determined by chair 1 and the distance. Going around the full circle is an odd number of steps back to the same color, so somewhere the change is missing. I ask for the middle chair. At least one half must also have the wrong colors for its length, and I keep that half. After 18 halvings, two neighbours are left, and they are equal."

#### Dry run

Colors R B R B R B B R B, n = 9:

| Question | Answer | lo | hi | Check of lo..mid | Action |
|---|---|---|---|---|---|
| `? 1` | R | 1 | 10 | – | the whole circle is broken |
| `? 5` | R | 1 | 10 | 1 to 5: even, equal: fits | lo = 5 |
| `? 7` | B | 5 | 10 | 5 to 7: even, different: broken | hi = 7 |
| `? 6` | B | 5 | 7 | 5 to 6: odd, different: fits | lo = 6 |

`lo` = 6 and `hi` = 7 are neighbours, so the report is `! 6`. Four questions. The program has seen that both are blue, but it did not have to compare them.

#### Java code

```java title="Approach 3: halve the broken stretch (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println("! " + halveBrokenStretch(n));
        System.out.flush();
    }

    static int halveBrokenStretch(int n) throws IOException {
        int lo = 1;
        int hi = n + 1;                          // chair n + 1 is chair 1 again
        char cLo = color(1);                     // odd distance n, same color: broken
        while (hi - lo > 1) {                    // invariant: the stretch lo..hi is broken
            int mid = lo + (hi - lo) / 2;
            char c = color(mid);
            if (isBroken(lo, cLo, mid, c)) {
                hi = mid;                        // an equal pair is in the left part
            } else {
                lo = mid;                        // then the right part must be broken
                cLo = c;
            }
        }
        return lo;                               // neighbours lo and lo + 1 are equal
    }

    /** True if the colors at the two ends cannot belong to a perfect alternation between them. */
    static boolean isBroken(int i, char ci, int j, char cj) {
        boolean oddDistance = (j - i) % 2 == 1;
        return (ci == cj) == oddDistance;
    }

    /** Asks the judge for the color of chair i: 'R' or 'B'. */
    static char color(int i) throws IOException {
        System.out.println("? " + i);
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim().charAt(0);
    }
}
```

#### Time complexity

**O(log n) questions**: at most 1 + ⌈log₂ n⌉. For n = 199,999 that is 19. The work around the questions is constant.

#### Space complexity

**O(1) auxiliary**: two positions and one color.

## 5. Comparison table

The cost that counts is the number of questions. "Expected" means the average over random colors; I measured it over 300 random circles with n = 199,999.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk around | O(1): about 3 questions | O(n): 199,999 questions | O(1) |
| 2. Blocks by parity | O(1): about 5 questions | O(√n): 894 questions | O(1) |
| 3. Halve the stretch | O(log n): 18 or 19 for the largest n | O(log n): 19 questions | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk around | Very fast on mixed colors; needs no idea | One hidden pair can cost n questions | When the colors are known to be random |
| 2. Blocks by parity | Introduces the parity check with a simple loop | Breaks the limit; two phases | As a step in the explanation |
| 3. Halve the stretch | Meets the limit for every circle; short | The invariant needs an explanation | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** halving the broken stretch (Approach 3).

**Is it optimal?** In the worst case, yes. Imagine a judge that decides the colors as late as possible. After the first question, the circle is one broken stretch of length n. Whenever the program asks inside the broken stretch, the judge chooses the color so that the *longer* part stays broken and the shorter part fits, and it lets the shorter part alternate perfectly. So there is always one broken stretch, and its length shrinks at most to its half, rounded up. As long as that length is more than 1, the only pair can still be at several places, so no report is safe. A program therefore needs at least 1 + ⌈log₂ n⌉ questions, which is what we use.

**When another approach is better in practice:** for random colors, walking finds a pair after about 3 questions. A program could walk for one or two steps and then start the search. That does not help the worst case.

**When to stop:** at 19 questions with a limit of 20, there is nothing to gain.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the parity check as its own function. `isBroken` compares two facts: are the colors equal, and is the distance odd? If both are true or both are false, the stretch can't alternate perfectly."

> "`hi` starts at n + 1. That is chair 1 again, and I know its color, so I never ask for it. The middle is always strictly between, so I never send `? n+1`."

> "When I move `lo`, I must also update its color. When I move `hi`, I don't need the color, because I only ever check the left part."

> "At the end I report `lo`. If `lo` is n, this means the pair of chair n and chair 1, which is what the statement asks for."

### Testing out loud

**Normal case, R B R B R B B R B:** the table in Approach 3: chairs 1, 5, 7, 6, then `! 6`.

**The CSES example, R B B R B:** `? 1` R, `? 3` B: even distance, different, so 1..3 is broken and `hi = 3`. `? 2` B: odd distance, different, so it fits and `lo = 2`. Report `! 2`.

**n = 3, only pair (3, 1), R B R:** `? 2` B: fits, `lo = 2`. `? 3` R: fits, `lo = 3`. `hi` is 4, so the report is `! 3`.

**n = 3, pair (2, 3), B R R:** `? 2` R: fits, `lo = 2`. `? 3` R: odd distance, equal: broken, `hi = 3`. Report `! 2`.

**Only pair (1, 2), R R B R B R B R B:** `? 5` B: even, different: broken. `? 3` B: broken again. `? 2` R: odd, equal: broken. `hi = 2`, report `! 1`.

**All equal, B B B B B:** `? 3` B: even, equal: fits, although it contains two pairs. `lo = 3`. `? 4` B: odd, equal: broken, `hi = 4`. Report `! 3`.

**n = 199,999 with one pair:** I'd place the pair at many different positions and count. The largest number of questions is 19.

## 8. Time plan for the interview

This problem should take 20 to 25 minutes of a 45-minute interview.

| Phase | Time | What to get done |
|---|---|---|
| Understand the protocol | 3 min | Circle, `! n` means n and 1, any pair is accepted |
| Why a pair exists | 3 min | An odd number of changes cannot return to the same color |
| The parity check for a stretch | 4 min | Broken or fits; a small table |
| Halving and its invariant | 4 min | One half must be broken |
| Code | 5 min | `isBroken`, the loop, the report |
| Test | 4 min | n = 3 in all variants, the example, a count for the largest n |
| Discussion | the rest | Lower bound, even n, more colors |

**Where the time should go:** the sentence "if both halves fit, the whole fits". It is the reason why the search works without any sorted data.

**If you are stuck:** color a circle of 5 chairs on paper so that only one pair is equal. Cover all chairs except two. Ask yourself on which side of them the pair must be, and how you know.

## 9. Interviewer challenges

### About the idea

#### Binary search needs sorted data. What is sorted here?

**What they are testing:** whether you know what binary search really relies on.

**How to reason:** name the property that is kept in every step.

**What I say:** "Nothing is sorted. The search needs only a property of the whole stretch that at least one half always inherits. Here the property is 'the colors at the ends don't fit to the length'. If the whole has it, one of the halves has it."

**Nuance:** with sorted data, the search finds *the* border. Here there may be several pairs, and the search finds one of them, not necessarily the first. For five equal chairs it reports 3, not 1.

#### Why must n be odd?

**What they are testing:** whether you can point to the exact place where the condition is used.

**How to reason:** look at the start of the invariant, and at an example with even n.

**What I say:** "It is used once: for the first stretch. Odd length and equal ends means broken. With an even n the first stretch would fit, and there may be no pair at all, as in R B R B."

**Nuance:** if n were even but someone told me one broken stretch, the same loop would work from there.

#### You skip a half that fits. Could you miss pairs there?

**What they are testing:** whether you distinguish "contains no pair" from "need not contain one".

**How to reason:** think of a stretch with two equal pairs.

**What I say:** "Yes, I may miss some. A stretch that fits contains an even number of equal pairs, and that can be two or more. But I need one pair, and the other half certainly has one."

**Nuance:** so this method cannot count the pairs, and it cannot find the first one. Both can need essentially all n colors in the worst case.

### About the number of questions

#### Can you save the question about chair 1?

**What they are testing:** whether you see which information starts the search.

**How to reason:** try to start without a known color.

**What I say:** "No. The check compares two colors, so I need the color of one end. Without a first color, the second question would tell me nothing about a stretch."

**Nuance:** the lower bound in section 6 includes this question: 1 + ⌈log₂ n⌉ is necessary in the worst case. For n = 3 this gives 3 questions, all chairs.

## 10. Follow-up questions the interviewer might ask

**"The chairs stand in a row, and chair 1 and chair n are known to be different, with n odd."**
The distance n − 1 is even, and the ends differ, so the stretch 1..n is broken. Start with it: about log₂ n questions, O(1) space.

**"There are three colors."**
Then a circle without equal neighbours exists for every n ≥ 3, for example R B G. So a pair is no longer certain. Two known chairs also say nothing about the chairs between them if the distance is at least 2. In the worst case all n chairs are needed: O(n) questions.

**"Find all equal pairs."**
Every chair matters. If one color is unknown, both of its pairs are open. That needs n questions, O(n), and O(1) space besides the output.

**"Find a pair in a circle where the judge may repaint chairs between the questions."**
Then old answers can become wrong, and the invariant breaks. If the judge repaints only chairs that were not asked yet, nothing changes: the proof uses only the known colors at the ends and the finished path between them. So 19 questions are still enough for the largest n.

**"You may ask for k chairs at once."**
Cut the broken stretch into k + 1 parts of equal length. At least one of them is broken. That takes about log(n) / log(k + 1) rounds, with O(k) work per round.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing the colors without the distance.** "Both ends are red, so a pair must be between them" is false for R B R. The color and the parity of the distance belong together.
- **Asking random neighbours.** For random colors this works at once. For a circle with a single pair, a random pair of neighbours is the right one with probability 1/n.
- **Forgetting that the chairs stand in a circle.** In R B R, the only pair is (3, 1).

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Leaving the parity out
> With `return ci == cj` in `isBroken`, the program reports 2 for R B R B R B B R B, but chair 2 is blue and chair 3 is red. For the CSES example it reports 5, which is wrong as well. For B R R the answer happens to be right.

> [!MISTAKE] Starting with `hi = n`
> The stretch 1..n need not be broken, and the pair (n, 1) can never be reported. For R B R the program reports 2, which is wrong. For R B R B R B B R B it still finds 6, so a test with the pair at the end is needed.

> [!MISTAKE] Moving `lo` without its color
> If `cLo` keeps the color of chair 1, the check uses a wrong color as soon as `lo` has moved by an odd distance. For R B R the program reports 2, and for B R R it reports 3. Both are wrong. The CSES example still works.

- **Asking for chair n + 1.** If Approach 2 asks for every stop, it sends `? 4` for n = 3, which is not allowed. Chair n + 1 is chair 1, and its color is known.
- **Not flushing.** The program and the judge wait for each other.

## 12. Pattern recognition

**The pattern:** binary search on a promise. Keep an interval for which you can prove "something is in here", and show that one half inherits the proof.

**Signals in the problem statement:**

- Existence follows from a parity or counting argument ("n is odd").
- The limit is close to a logarithm: 20 questions for 2 · 10^5 chairs.
- Any solution is accepted, so you may drop a part of the data without searching it.

**Related problems in this list:**

- [[cses-hidden-integer|Hidden Integer]]: the same kind of game with a sorted row of answers and exactly one border.
- [[nc-find-minimum-in-rotated-sorted-array|Find Minimum in Rotated Sorted Array]]: the two ends of a range tell in which half the break lies.
- [[nc-find-in-mountain-array|Find in Mountain Array]]: a limit on calls, and a row that is not sorted as a whole.
- [[cses-k-th-highest-score|K-th Highest Score]]: another limit on questions, where two lists are searched together.

**Takeaway:** binary search does not need order. It needs a statement about an interval that always survives in one of its halves.

## 13. 60-second revision card

**Key insight:** if the colors changed at every step, the ends of a stretch would be equal at an even distance and different at an odd one. A stretch that violates this contains an equal pair, and so does one of its halves.

**Invariant:** the stretch `lo..hi` is broken: (ends equal) = (distance odd).

**Complexity:** at most 1 + ⌈log₂ n⌉ = 19 questions, which is the minimum for the worst case. O(1) space.

**Code skeleton:**

```java title="Colored Chairs, compact version"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int lo = 1, hi = in.nextInt() + 1;           // chair n + 1 is chair 1
        String cLo = ask(in, 1);
        while (hi - lo > 1) {                        // lo..hi hides an equal pair
            int mid = (lo + hi) / 2;
            String c = ask(in, mid);
            boolean oddDistance = (mid - lo) % 2 == 1;
            if (c.equals(cLo) == oddDistance) {      // left part is broken
                hi = mid;
            } else {
                lo = mid;
                cLo = c;
            }
        }
        System.out.println("! " + lo);
        System.out.flush();
    }

    static String ask(Scanner in, int i) {
        System.out.println("? " + i);
        System.out.flush();
        return in.next();
    }
}
```

**Main traps:**

- `hi` starts at n + 1, and its color is the one of chair 1.
- Check the color *and* the parity of the distance.
- Update the color together with `lo`.
- Report `lo`; `! n` means the chairs n and 1.

**What to say in one breath:** "Around the whole circle I take an odd number of steps and return to the same color, so somewhere two neighbours are equal. I ask for the middle chair. One half still has the wrong end colors for its length, so I keep that half. After 18 halvings two equal neighbours are left."
