---
problemId: cses-playlist
title: Playlist
source: cses
sourceUrl: https://cses.fi/problemset/task/1141
difficulty: easy
patterns: [sorting-searching, sliding-window, two-pointers, hashing]
relatedLessons: [a2-sliding-window, a2-hashing, a2-two-pointers, a2-sorting-based, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

A radio station has played n songs, one after another, and each song has an id number. Find the longest stretch of **consecutive** songs in which no id appears twice, and print its length. Only the length is printed, not where the stretch is. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `8` on the first line, `1 2 1 3 2 7 4 2` on the second
- Output: `5`
- Why: the songs at positions 3 to 7 are `1 3 2 7 4`, five different ids. Adding the song before them (a `2`) or after them (another `2`) repeats the `2` at position 5, and no other stretch of five or more is repeat-free.

**Example 2** (an extra example: the statement has only one)

- Input: `4` / `1 2 2 1`
- Output: `2`
- Why: `1 2` and `2 1` both work. Any stretch of three contains the two neighbouring `2`s.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ k_i ≤ 10^9 (the song ids).
- Input: n on the first line, the n ids on the second. Output: one integer.
- Time limit: 1 second.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The problem is short, but the details (which positions are still worth considering after a repeat, and what to do with an id seen long ago) are where wrong answers come from. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes.
2. Write the slowest correct program and estimate how many steps it takes at n = 2 · 10^5.
3. Ask yourself: once a stretch starting at some position hits a repeat, what does that tell you about the stretches starting a little later?
4. Trace your final program on both examples, and on `1 2 3 1 4`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a stretch contains a repeated id, every longer stretch around it contains the same repeat. So for a fixed end position, the stretches that work are exactly those whose start is late enough.

> [!HINT] Hint 2: the kind of tool you need
> Keep a start and an end position for a repeat-free stretch, and move the end one song at a time. When the new song is already inside the stretch, move the start forward until it is not. The start never needs to move back. A record of where each id was last played lets the start jump in one step.

> [!HINT] Hint 3: almost the whole plan
> Remember, for each id, the last position where it was played. For each end position, if the new song's last position is at or after the current start, the start becomes that position plus one; take the larger of this and the current start, so an old occurrence cannot pull the start backwards. Record the new position, and keep the largest end − start + 1. The ids go up to 10^9, so either use a hash map, or first replace each id by its rank among the distinct ids so that a plain array works.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 5 for the CSES example and 2 for `1 2 2 1`
- [ ] It prints 4 for `1 2 3 1 4` and 1 for `3` / `5 5 5`
- [ ] I can say in one sentence what the start and end positions mean at every step
- [ ] I know why an array indexed directly by the id does not fit in memory

## 3. Interview script: understand the problem (≈1 min)

Treat it as if an interviewer had posed it. The questions that matter are about "successive", about the range of the ids, and about the output.

**Me:** I read n and then n song ids, and print the length of the longest run of consecutive songs with no id repeated. Consecutive means I can't skip songs: it's a contiguous subarray, not a subsequence?

**Interviewer:** Yes, successive songs.

**Me:** So I can't just count the distinct ids. In the example that count happens to be 5 as well, but for `1 2 2 3` there are 3 distinct ids and the longest repeat-free run is only 2. The count is an upper bound, not the answer.

**Interviewer:** Fine. What are the limits?

**Me:** n up to 2 · 10^5, ids from 1 to 10^9. So the answer is at most n, which fits in an `int`. Checking every run would be about n²/2 = 2 · 10^10 runs, far too slow for one second; I want something close to linear. The ids are too large to index an array directly: an `int` array of 10^9 entries is 4 GB. Can n be 1?

**Interviewer:** Yes, n ≥ 1.

**Me:** Then the answer is always at least 1, since a single song never repeats. Let me do the example by hand: `1 2 1 3 2 7 4 2`. From the start, `1 2`, then a `1` repeats, so a run must start after the first `1`. `2 1 3` is fine, then a `2` repeats, so start after that `2`: `1 3 2 7 4` is five, then a `2` again. Start after the `2` at position 5: `7 4 2`, three. Best 5.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | All runs is about 2 · 10^10: too slow. O(n) or O(n log n) is the target. n = 1 gives 1. |
| 1 ≤ k_i ≤ 10^9 | Ids cannot index an array directly (4 GB for an `int[10^9 + 1]`). A hash map, or a rank among the distinct ids, is needed. |
| Time limit 1 s | Fast input with `BufferedReader`; one number of output. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Successive songs: a contiguous run | The answer is a window over the array, not a set of chosen songs. |
| n ≥ 1 | No empty input; the answer is at least 1, and the loop always runs. |
| Print only the length | Track two positions and a best length; no need to store the run. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The ids may be split across lines differently from the statement | My reader takes tokens wherever they are. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- All ids equal (`5 5 5`): the answer is 1.
- All ids different: the answer is n, and the run never shrinks.
- A repeat whose earlier copy is already outside the current run (`1 2 2 1`): the start must not move backwards.
- A repeat that must not reset the whole run (`1 2 3 1 4`): the answer is 4 (`2 3 1 4`), not 3.
- Ids at the limit, 10^9: they must still work as keys.

## 4. Think out loud: from first idea to best solution

Every rung below answers the same question, "which runs have no repeated id, and which is longest?", and they differ in how much work they redo. The ladder: check every run separately; grow one run from every start and stop at the first repeat; slide one window with a set; let the window's start jump using a map of last positions; replace the map by an array after renaming the ids to small numbers.

### Approach 1: Check every run separately (too slow)

This rung is O(n³) in the worst case: 15 s measured at n = 2,000, so it is far from usable at n = 2 · 10^5 and I would not submit it.

#### What I say out loud

> "The most literal program: for every start i and every end j, check whether k[i..j] has a repeat by putting its songs in a fresh set, and keep the longest run that passes. It's correct by inspection, since it looks at every run, but there are about n²/2 runs and each check reads up to the whole run."

#### Intuition

There are only n(n + 1)/2 runs. If each is tested on its own, nothing can be missed, so this is the baseline to compare against and to test the faster programs with.

#### Algorithm

1. `best = 0`.
2. For every i from 0 to n − 1 and every j from i to n − 1: put k[i], k[i+1], …, k[j] into an empty set, stopping at the first id that is already there. If none was, `best = max(best, j − i + 1)`.
3. Print `best`.

#### Why it is correct

- **Only valid runs count:** a length is recorded only when every song of k[i..j] went into the set without finding a copy, so the run has no repeat.
- **None is missed:** every pair (i, j) is tried, so the longest valid run is tried and recorded.

#### Dry run

Example 1: `1 2 1 3 2 7 4 2` (positions 0 to 7 in the code). For each start i, the ends j that pass the check, and how many ids the checks read in total for that start:

| Start i | Ends j that pass | Longest from i | Ids read for this i | best |
|---|---|---|---|---|
| 0 | 0, 1 | 2 | 21 | 2 |
| 1 | 1, 2, 3 | 3 | 22 | 3 |
| 2 | 2, 3, 4, 5, 6 | 5 | 21 | 5 |
| 3 | 3, 4, 5, 6 | 4 | 15 | 5 |
| 4 | 4, 5, 6 | 3 | 10 | 5 |
| 5 | 5, 6, 7 | 3 | 6 | 5 |
| 6 | 6, 7 | 2 | 3 | 5 |
| 7 | 7 | 1 | 1 | 5 |

Prints 5, after reading 99 ids for an 8-song input. Notice the waste in row 0: once j = 2 fails (the second `1`), the checks for j = 3 to 7 fail at the same place, and each re-reads the run from the start.

#### Java code

```java title="Approach 1: check every run separately (O(n³), too slow at n = 2 · 10^5)"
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
        int n = nextInt();
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = nextInt();
        System.out.println(longestByCheckingEverySubarray(k));
    }

    /** Tries every subarray k[i..j] and keeps the longest one whose songs are all different. */
    static int longestByCheckingEverySubarray(int[] k) {
        int best = 0;
        for (int i = 0; i < k.length; i++) {
            for (int j = i; j < k.length; j++) {
                if (allDifferent(k, i, j)) {
                    best = Math.max(best, j - i + 1);
                }
            }
        }
        return best;
    }

    /** True when k[i..j] has no song twice; builds a fresh set every time. */
    static boolean allDifferent(int[] k, int i, int j) {
        Set<Integer> seen = new HashSet<>();
        for (int p = i; p <= j; p++) {
            if (!seen.add(k[p])) return false;                  // k[p] already appeared in k[i..p-1]
        }
        return true;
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

Let n be the number of songs. There are n(n + 1)/2 runs. A check of k[i..j] reads at most j − i + 1 ids, and stops earlier at the first repeat. When all ids are different, nothing stops early and the total is the sum of all run lengths, about n³/6: **O(n³) in the worst case**, each step a hash-set insertion that costs O(1) on average if the hash codes spread well, so the bound is expected. At n = 2 · 10^5 that is about 1.3 · 10^15 steps, hopeless even at a rough 10^8 simple operations per second. Measured (JDK 17, whole program, all ids different): 0.23 s at n = 500, 1.7 s at n = 1,000, 15 s at n = 2,000.

#### Space complexity

**O(n)** auxiliary: one set at a time, holding at most one run.

#### The bridge to the next approach

> "The waste is that the checks for the same start overlap. Once k[i..j] contains a repeat, so does every longer run from i, so I can stop extending i at the first repeat. And the check for k[i..j+1] is the check for k[i..j] plus one more id, so one set per start, grown one id at a time, does all of them together."

### Approach 2: Grow one run from every start, stop at the first repeat (too slow)

This rung is O(n²) in the worst case: 5.0 s measured at n = 20,000 with all ids different, so it cannot finish n = 2 · 10^5 in time and I would not submit it.

#### What I say out loud

> "For each start i, I extend to the right with one set of the ids seen since i. At the first id already in the set, I stop: every longer run from i contains the same repeat. The length just before the stop is the best run from i, and the answer is the best over all starts."

#### Intuition

For a fixed start, the valid runs are a prefix of the possible ends: they are valid up to the first repeat and invalid from there on. So only the first repeat after each start matters, and one growing set finds it.

#### Algorithm

1. `best = 0`.
2. For each start i: `seen` = an empty set. For j = i, i + 1, …: if k[j] is in `seen`, stop; otherwise add it and set `best = max(best, j − i + 1)`.
3. Print `best`.

#### Why it is correct

- **Only valid runs count:** a length j − i + 1 is recorded only after k[j] was added to a set holding exactly k[i..j−1] and was not already there, so k[i..j] has no repeat.
- **None is missed:** for start i, the loop stops at the first j where k[i..j] has a repeat. Any valid run from i ends before that j, so it is no longer than the last length recorded for i. Every run has some start, so `best` is the longest.

#### Dry run

Example 1: `1 2 1 3 2 7 4 2`.

| Start i | Run grown from i | Stops because | Length | best |
|---|---|---|---|---|
| 0 | `1 2` | k[2] = 1 repeats | 2 | 2 |
| 1 | `2 1 3` | k[4] = 2 repeats | 3 | 3 |
| 2 | `1 3 2 7 4` | k[7] = 2 repeats | 5 | 5 |
| 3 | `3 2 7 4` | k[7] = 2 repeats | 4 | 5 |
| 4 | `2 7 4` | k[7] = 2 repeats | 3 | 5 |
| 5 | `7 4 2` | end of input | 3 | 5 |
| 6 | `4 2` | end of input | 2 | 5 |
| 7 | `2` | end of input | 1 | 5 |

Prints 5, after reading 28 ids instead of 99.

#### Java code

```java title="Approach 2: grow a run from every start (O(n²), too slow at n = 2 · 10^5)"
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
        int n = nextInt();
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = nextInt();
        System.out.println(longestByExtendingEveryStart(k));
    }

    /** For each start i, grows k[i..j] with one set and stops at the first repeat. */
    static int longestByExtendingEveryStart(int[] k) {
        int best = 0;
        for (int i = 0; i < k.length; i++) {
            Set<Integer> seen = new HashSet<>();                // the songs of k[i..j-1]
            for (int j = i; j < k.length; j++) {
                if (!seen.add(k[j])) break;                     // every longer run from i repeats k[j] too
                best = Math.max(best, j - i + 1);
            }
        }
        return best;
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

Let L be the answer (the longest repeat-free run). From each start the inner loop reads at most L + 1 ids, the last one being the repeat, so the total is at most n(L + 1) set operations: **O(n · L) expected**, assuming the hash codes spread well. When all ids are different, L = n and the total is n(n + 1)/2, so the worst case is **O(n²)**: about 2 · 10^10 set operations at n = 2 · 10^5. Measured (JDK 17, whole program, all ids different): 0.31 s at n = 5,000 and 5.0 s at n = 20,000; scaling by 100 for ten times the n suggests several minutes at n = 2 · 10^5 (an extrapolation, not run).

If the ids came from a small set of m values, L ≤ m and this rung would be O(n · m), fast. Nothing in the statement limits the ids that way.

#### Space complexity

**O(min(n, L))** auxiliary for the set.

#### The bridge to the next approach

> "Start i stops at a repeat at position j. Then start i + 1 re-reads k[i+1..j−1], which I've just checked is repeat-free. In the example, starts 2, 3 and 4 all re-read `2 7 4`. Instead of throwing the set away, I keep it: to move from start i to start i + 1 I remove k[i] from the set, and the end stays where it was. The end never moves backwards."

### Approach 3: Sliding window with a set

#### What I say out loud

> "Two positions, left and right, and a set holding the ids of k[left..right−1], which has no repeat. For each new right, while its id is already in the set, I remove k[left] and move left forward. Then I add k[right] and record right − left + 1. Each id enters the set once and leaves at most once, so it's linear."

#### Intuition

Turn the previous rung around: instead of "for each start, how far can I go", ask "for each end, how far back can I start". A window k[left..right] that works for this end still works after dropping songs from its left. So the start for end right + 1 is never earlier than the start for end right, and one start pointer that only moves forward is enough (this is called a **sliding window**, or two pointers; see [[a2-sliding-window|sliding window]]).

```text
ids:     1  2  1  3  2  7  4  2
         0  1  2  3  4  5  6  7
               [left ......... right]     after right = 6: window 1 3 2 7 4, length 5
                                    ^ right = 7 brings a 2, which is inside the window:
                                      drop 1, 3, 2 from the left; window becomes 7 4 2
```

#### Algorithm

1. `left = 0`, `best = 0`, `window` = an empty set.
2. For each `right` from 0 to n − 1:
   1. While k[right] is in `window`: remove k[left], `left++`.
   2. Add k[right]; `best = max(best, right − left + 1)`.
3. Print `best`.

#### Why it is correct

**Invariant:** after step 2.2, `window` holds exactly the ids of k[left..right], they are all different, and left is the smallest start for which k[left..right] has no repeat.

- **It holds after each step:** before step 2.1, the window k[left..right−1] has no repeat. The only possible repeat involving k[right] is its own earlier copy. The while loop drops ids from the left until that copy is gone, and stops right then, so the new left is one past the copy. A start at or before the copy would contain k[right] twice; the starts between the old left and the copy were already ruled out for right − 1 and stay ruled out.
- **Only valid lengths count:** each recorded length is that of a repeat-free window.
- **None is missed:** any repeat-free run ends at some right and starts at or after that right's left, so it is no longer than the length recorded there.

#### Dry run

Example 1: `1 2 1 3 2 7 4 2`.

| right | k[right] | Removed (left moves) | Window after | left | Length | best |
|---|---|---|---|---|---|---|
| 0 | 1 | — | {1} | 0 | 1 | 1 |
| 1 | 2 | — | {1, 2} | 0 | 2 | 2 |
| 2 | 1 | 1 (left 0→1) | {2, 1} | 1 | 2 | 2 |
| 3 | 3 | — | {2, 1, 3} | 1 | 3 | 3 |
| 4 | 2 | 2 (left 1→2) | {1, 3, 2} | 2 | 3 | 3 |
| 5 | 7 | — | {1, 3, 2, 7} | 2 | 4 | 4 |
| 6 | 4 | — | {1, 3, 2, 7, 4} | 2 | 5 | 5 |
| 7 | 2 | 1 (left 2→3), 3 (left 3→4), 2 (left 4→5) | {7, 4, 2} | 5 | 3 | 5 |

Prints 5. At right = 7, the left end walks three steps to get past the `2` at position 4.

#### Java code

```java title="Approach 3: sliding window with a set"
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
        int n = nextInt();
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = nextInt();

        Set<Integer> window = new HashSet<>(2 * n);             // the songs of k[left..right-1]
        int left = 0, best = 0;
        for (int right = 0; right < n; right++) {
            while (window.contains(k[right])) {                 // k[right] is already in the window:
                window.remove(k[left]);                         // drop songs from the left until it is not
                left++;
            }
            window.add(k[right]);
            best = Math.max(best, right - left + 1);
        }
        System.out.println(best);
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

**O(n) expected.** `right` takes n values. `left` only increases and never passes `right`, so the while loop runs at most n times in total over the whole program, not per step. That is at most n additions, n removals and 2n `contains` checks, each O(1) on average if the hash codes spread well. Measured about 0.13 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up), with random ids and with all ids different.

The worst case depends on the hash table: see Approach 4, where the same caveat applies.

#### Space complexity

**O(min(n, d))** auxiliary, d being the number of distinct ids: the set holds the current window. With `new HashSet<>(2 * n)` the table is sized up front for n entries, plus one boxed `Integer` per id outside the small cached range.

#### The bridge to the next approach

> "At right = 7 the left end walked over 1, 3 and 2 just to find the old 2. But I know where the old 2 is: I saw it at position 4. If I store the last position of every id, left can jump straight to 5. The catch: the stored position might be from before the window, as in `1 2 2 1`, where the old 1 at position 0 is already outside. So the jump is left = max(left, last + 1)."

### Approach 4: Last-seen positions in a hash map, with a jump (recommended)

#### What I say out loud

> "A map from each id to the last position where it was played, and the left end of the window. For each right: if this id was played before, left becomes the larger of left and that position plus one. Then I store right as the id's last position and record right − left + 1. One map operation per song."

#### Intuition

The window k[left..right−1] has no repeat. The new song can only clash with its own previous occurrence. If that occurrence is inside the window, the window must start just after it; if it is before left, it is already out and changes nothing. The map tells us the position directly, so there is no walking.

```text
1 2 2 1      right = 3 brings a 1; last[1] = 0, but left is already 2
0 1 2 3      left = max(2, 0 + 1) = 2: the old 1 is outside the window, left stays
    [   ]    window 2 1, length 2
```

#### Algorithm

1. `last` = an empty map (id → last position), `left = 0`, `best = 0`.
2. For each `right` from 0 to n − 1:
   1. `prev = last.put(k[right], right)` (stores the new position and returns the old one, or `null`).
   2. If `prev != null`, `left = max(left, prev + 1)`.
   3. `best = max(best, right − left + 1)`.
3. Print `best`.

#### Why it is correct

**Invariant:** after processing `right`, k[left..right] has no repeated id, and left is the smallest start with that property for this right.

- **No repeat:** before the step, k[left..right−1] has none. The only new clash is k[right] with p = its previous position. If p ≥ left, left becomes p + 1 and excludes it. If p < left, it was already outside. Older copies are before p, so outside as well.
- **Smallest start:** the new left is either the old left, which was the smallest valid start for right − 1 (adding a song cannot make an earlier start valid), or p + 1, and any start at or before p contains the id twice.
- **Why the max:** left must never decrease. If it did, it would let back in a repeat that an earlier step had excluded; p + 1 can be smaller than left when p is before the window.
- Every repeat-free run ends at some right and is no longer than right − left + 1 at that step, so `best` is the answer.

**The 30-second version to say to the interviewer:**

> "The window from left to right never has a repeat, and it's the longest such window ending at right. A new song can only clash with its own last occurrence, which I keep in a map. If that occurrence is inside the window, left jumps just past it; if it's before left, nothing changes, which is why I take the max. Right moves n times and left only forward, so it's one pass, O(n) expected."

#### Dry run

Example 1: `1 2 1 3 2 7 4 2`.

| right | k[right] | prev (last position) | left = max(left, prev + 1) | Window | Length | best |
|---|---|---|---|---|---|---|
| 0 | 1 | — | 0 | `1` | 1 | 1 |
| 1 | 2 | — | 0 | `1 2` | 2 | 2 |
| 2 | 1 | 0 | max(0, 1) = 1 | `2 1` | 2 | 2 |
| 3 | 3 | — | 1 | `2 1 3` | 3 | 3 |
| 4 | 2 | 1 | max(1, 2) = 2 | `1 3 2` | 3 | 3 |
| 5 | 7 | — | 2 | `1 3 2 7` | 4 | 4 |
| 6 | 4 | — | 2 | `1 3 2 7 4` | 5 | 5 |
| 7 | 2 | 4 | max(2, 5) = 5 | `7 4 2` | 3 | 5 |

Prints 5. At right = 7, left jumps from 2 to 5 in one step, where Approach 3 walked three. Example 2, `1 2 2 1`, shows why the max is there:

| right | k[right] | prev | left = max(left, prev + 1) | Window | Length | best |
|---|---|---|---|---|---|---|
| 0 | 1 | — | 0 | `1` | 1 | 1 |
| 1 | 2 | — | 0 | `1 2` | 2 | 2 |
| 2 | 2 | 1 | max(0, 2) = 2 | `2` | 1 | 2 |
| 3 | 1 | 0 | max(2, 1) = 2 | `2 1` | 2 | 2 |

At right = 3, `prev + 1` alone would be 1 and the window `2 2 1` would be counted as 3.

#### Java code

```java title="Approach 4: last-seen map with a jump (recommended)"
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
        int n = nextInt();
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = nextInt();

        Map<Integer, Integer> last = new HashMap<>(2 * n);      // song -> last index where it was played
        int left = 0, best = 0;
        for (int right = 0; right < n; right++) {
            Integer prev = last.put(k[right], right);           // returns the previous index, or null
            if (prev != null) {
                left = Math.max(left, prev + 1);                // jump past it, but never move backwards
            }
            best = Math.max(best, right - left + 1);
        }
        System.out.println(best);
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

**O(n) expected**: n iterations, each one `put` (which also returns the old value) and constant work, each `put` O(1) on average if the hash codes spread well. Measured about 0.12 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up), with random ids and with all ids different.

**The worst case depends on the hash table, not on the algorithm.** `Integer.hashCode()` is the value itself, and `HashMap` chooses a bucket from `h ^ (h >>> 16)` masked to the table size, so it is easy to build many ids that land in few buckets. The tests for this page include 2 · 10^5 different ids that share only 105 buckets. In a plain chained table each operation would then cost about O(n / 105). Current Java `HashMap` implementations (Java 8 onwards) turn a bucket with more than 8 entries into a balanced tree once the table is large enough, which for comparable keys such as `Integer` keeps an operation at about O(log n); that is implementation behaviour, not a promise of the `HashMap` API. Measured on that input: about 0.17 s for the whole program, against 0.12 s on random ids (in-process, about 90 ms against 58 ms for the first run).

#### Space complexity

**O(min(n, d)) expected** auxiliary, d being the number of distinct ids: one map entry per distinct id seen, each a node object plus a boxed key and value, tens of bytes per entry.

#### The bridge to the next approach

> "The algorithm is linear; only the map has an 'expected' attached, and it boxes every id and position. An array of last positions would make each step a plain index, but the ids go up to 10^9. What I need is a small name for each id: if there are d distinct ids, rename them 0 to d − 1. Sorting a copy of the ids and taking each id's position among the distinct ones does that. The order of the names doesn't matter for this problem, only that equal ids get equal names and different ids different names."

### Approach 5: Rename the ids to 0..d−1, then a last-seen array

#### What I say out loud

> "First I compress the ids: sort a copy, remove duplicates, and replace each id by its index in that sorted list, found by binary search. Now every id is a number below n, so the last-seen map becomes an `int` array. I store 'last position + 1' so that 0 means 'never played', and then the jump is just left = max(left, after[id]). No hashing, so the bound holds for every input."

#### Intuition

The window logic is exactly Approach 4's. The only change is the lookup structure. Renaming values to their rank among the distinct values while keeping equality (this is called **coordinate compression**; the [[a2-sorting-based|sorting-based techniques]] lesson shows it) turns a huge key range into 0..d−1 with d ≤ n, which fits an array.

```text
ids:              1  2  1  3  2  7  4  2
distinct sorted:  1  2  3  4  7
id (rank):        0  1  0  2  1  4  3  1      equal ids, equal ranks
```

#### Algorithm

1. Read the ids into `k`.
2. `sorted` = a sorted copy of `k`; keep only the first of each run of equal values, giving d distinct ids in `sorted[0..d−1]`.
3. For each i, `id[i]` = the position of k[i] in `sorted[0..d−1]` (binary search).
4. `after` = an `int` array of size n, all 0 (after[s] = 1 + last position of the song with rank s, 0 if unseen). `left = 0`, `best = 0`.
5. For each right: `left = max(left, after[id[right]])`; `after[id[right]] = right + 1`; `best = max(best, right − left + 1)`.
6. Print `best`.

#### Why it is correct

- **The renaming keeps exactly what the window needs:** two positions get the same rank if and only if they have the same id, because each id has exactly one position in the deduplicated sorted list. So "k[right] occurred at position p" and "id[right] occurred at position p" are the same statement.
- **The "+ 1" encoding:** `after[s]` is 0 before rank s is seen, and then the last position + 1, which is exactly the `prev + 1` of Approach 4. Since left ≥ 0, `max(left, 0)` leaves left unchanged for a new id, so no `null` check is needed.
- The rest is Approach 4's invariant, word for word.

#### Dry run

Example 1: distinct sorted ids `1 2 3 4 7`, ranks `0 1 0 2 1 4 3 1`.

| right | k[right] | rank | after[rank] before | left = max(left, after[rank]) | Length | best | after (ranks 0..4) after the step |
|---|---|---|---|---|---|---|---|
| 0 | 1 | 0 | 0 | 0 | 1 | 1 | [1, 0, 0, 0, 0] |
| 1 | 2 | 1 | 0 | 0 | 2 | 2 | [1, 2, 0, 0, 0] |
| 2 | 1 | 0 | 1 | 1 | 2 | 2 | [3, 2, 0, 0, 0] |
| 3 | 3 | 2 | 0 | 1 | 3 | 3 | [3, 2, 4, 0, 0] |
| 4 | 2 | 1 | 2 | 2 | 3 | 3 | [3, 5, 4, 0, 0] |
| 5 | 7 | 4 | 0 | 2 | 4 | 4 | [3, 5, 4, 0, 6] |
| 6 | 4 | 3 | 0 | 2 | 5 | 5 | [3, 5, 4, 7, 6] |
| 7 | 2 | 1 | 5 | 5 | 3 | 5 | [3, 8, 4, 7, 6] |

Prints 5: the same lefts and lengths as Approach 4.

#### Java code

```java title="Approach 5: coordinate compression and a last-seen array"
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
        int n = nextInt();
        int[] k = new int[n];
        for (int i = 0; i < n; i++) k[i] = nextInt();

        int[] id = compress(k);                                 // id[i] in 0..d-1, equal songs get equal ids
        int[] after = new int[n];                               // after[s] = 1 + last index of song s, 0 if unseen
        int left = 0, best = 0;
        for (int right = 0; right < n; right++) {
            left = Math.max(left, after[id[right]]);            // jump past the previous copy, never backwards
            after[id[right]] = right + 1;
            best = Math.max(best, right - left + 1);
        }
        System.out.println(best);
    }

    /** Replaces each value by its rank among the distinct values (coordinate compression). */
    static int[] compress(int[] k) {
        int[] sorted = k.clone();
        Arrays.sort(sorted);
        int d = 0;                                              // remove duplicates in place
        for (int i = 0; i < sorted.length; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) sorted[d++] = sorted[i];
        }
        int[] id = new int[k.length];
        for (int i = 0; i < k.length; i++) {
            id[i] = Arrays.binarySearch(sorted, 0, d, k[i]);    // the value's position among the distinct ones
        }
        return id;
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

**O(n log n) in the worst case**, with no assumption about the input: sorting the copy, then n binary searches over at most n values at O(log n) each, then the O(n) window pass with array indexing. For `Arrays.sort(int[])` the JDK documentation's implementation note (Java 17) describes a dual-pivot quicksort that "offers O(n log(n)) performance on all data sets"; that describes the implementation, not a contract.

**Measured:** about 0.13 s for the whole program at n = 2 · 10^5 (JDK 17, wall time including JVM start-up) on random ids, all-different ids, and the 105-bucket input that slows the hash map; in-process, about 80 ms for the first run on each. So at this n it is **not faster** than the hash map: the sort and the binary searches cost about what the hashing saves. What it buys is a bound that does not depend on hash codes, and memory of 4 bytes per entry instead of a map node.

#### Space complexity

**O(n)** auxiliary: the sorted copy, the rank array and the `after` array, three `int[n]`, about 2.4 MB at n = 2 · 10^5.

## 5. Comparison table

n is the number of songs, L the answer (the longest repeat-free run), d the number of distinct ids.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every run | O(n² · min(n, L)) | O(n³) when all ids differ; 15 s at n = 2,000 | O(min(n, L)) |
| 2. Grow a run from every start | O(n · L) | O(n²) when all ids differ; 5.0 s at n = 20,000 | O(min(n, L)) |
| 3. Window with a set | O(n) | O(n) while hash operations stay O(1); with crowded buckets, about O(n log n) under current Java's tree buckets (implementation behaviour) | O(min(n, d)), boxed |
| 4. Last-seen map, jump | O(n) | as Approach 3 | O(min(n, d)), boxed |
| 5. Compression + array | O(n log n) | O(n log n), no assumption on the input | O(n) `int` arrays |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every run | Nothing to get wrong | Cubic | Only as the baseline, and as a test oracle |
| 2. Grow a run from every start | Simple; fast if the ids come from a small set | Quadratic when runs are long | As the stepping stone to the window |
| 3. Window with a set | Easy invariant, no stale-position trap | Left walks one song at a time; two set operations per song | If the max in Approach 4 feels risky under pressure |
| 4. Last-seen map, jump | One map operation per song; short code | Expected bound only; the `max` trap | The interview answer |
| 5. Compression + array | Guaranteed bound; no boxing; arrays are reusable for counting variants | More code; a sort; not faster at this n | When the bound must not depend on hashing, or the window state is an array of counts |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 4. It is one pass, about fifteen lines, and it passes the CSES limits with a wide margin (about 0.12 s measured). Say "O(n) expected", and say what the expectation assumes.

**When Approach 5 is better:** if the interviewer pushes on the hash-map worst case, or the judge is known for inputs built against hash tables, the compressed version gives an O(n log n) bound that holds for every input. It also matters when the window keeps per-id counts rather than one last position, because an `int[]` of counts is cheaper than a map of boxed counters. At n = 2 · 10^5 I measured no speed difference, so do not claim it is faster here.

**Is it optimal?** In the worst case a correct algorithm must read essentially every id (an unread id could repeat one inside the best run or extend it), so there is an Ω(n) worst-case lower bound, which Approach 4 meets in expectation. Deciding whether the answer is n is the same as deciding whether all n ids are different (element distinctness), and for that a classical lower bound of Ω(n log n) comparisons is known for comparison-based algorithms, so Approach 5's O(n log n) is the best possible among algorithms that only compare ids. Hashing escapes that model, which is why its bound is expected rather than guaranteed.

**Where to stop:** once you have the window, its invariant, the max, and a sentence about hashing. Faster input readers or a hand-written hash table are not worth interview time at this n.

## 7. Interview script: code it and test it

### What I say while coding

> "I read with a `BufferedReader` and a `StringTokenizer`; `Scanner` is much slower per token at 2 · 10^5 numbers."

> "`last` maps a song id to the last position I saw it. `last.put` returns the previous position, so one call does the lookup and the update."

> "If there was a previous position, left becomes the max of left and that position plus one: an old occurrence before the window must not pull left back."

> "The window is k[left..right], so its length is right − left + 1, at least 1."

### Testing out loud

**Example 1, `1 2 1 3 2 7 4 2`:** lefts 0, 0, 1, 1, 2, 2, 2, 5 and lengths 1, 2, 2, 3, 3, 4, 5, 3: prints 5.

**Example 2, `1 2 2 1`:** at right = 2, prev = 1, left = 2, length 1. At right = 3, prev = 0 but left stays max(2, 1) = 2, length 2. Prints 2.

**n = 1, `7`:** one iteration, prev is null, length 1. Prints 1.

**All equal, `5 5 5`:** prev is 0, then 1; left becomes 1, then 2; every length is 1. Prints 1.

**All different, `4 8 15 16`:** prev is always null, left stays 0, lengths 1 to 4. Prints 4.

**A repeat that must not reset the window, `1 2 3 1 4`:** at right = 3, prev = 0, left = 1, window `2 3 1`, length 3; at right = 4, window `2 3 1 4`, length 4. Prints 4.

**Ids at the limit, `1000000000 1 1000000000`:** at right = 2, prev = 0, left = 1, length 2. Prints 2: 10^9 is an ordinary key.

**Official tests:** all six programs on this page (the five rungs and the revision card) print the expected output on the 9 official CSES tests stored with this site (n ≤ 10), checked on a real JVM. Those tests are tiny, so the tests for this page add n = 2 · 10^5 inputs: all ids different, all equal, random ids, ids from a small range, a repeat at the two ends, and ids built to share a few `HashMap` buckets.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 1 min | Contiguous run, id range, n ≥ 1 |
| Ladder | 3 min | Every run → grow from every start → window with a set → last-seen jump; costs of each |
| Code | 4 min | Fast input, the map, the max, the length |
| Test | 3 min | Example 1, `1 2 2 1`, `1 2 3 1 4`, n = 1 |
| Discuss | 2 min | Expected vs guaranteed; compression |

The time should go into the invariant and the `1 2 2 1` test. If stuck on the jump, write Approach 3: it is linear and has no stale-position trap, and the jump is an easy follow-up once it works.

## 9. Interviewer challenges

### About correctness

#### Why `max(left, prev + 1)` and not `prev + 1`?

**What they are testing:** whether you see that the map remembers more than the window.

**How to reason:** the map holds the last position of every id in the whole prefix; the window covers only left..right.

**What I say:** "The previous occurrence can be before the window. In `1 2 2 1`, when the last 1 arrives, its previous position is 0 but left is already 2. Setting left to 1 brings back the window `2 2 1`, and the program prints 3 instead of 2. The max keeps left from moving backwards."

**Nuance:** Approach 3 cannot have this bug, because it removes ids from the set as they leave the window, so its set is never stale.

#### Why is one forward-only left pointer enough?

**What they are testing:** the monotonicity behind every variable-size window.

**How to reason:** compare the smallest valid start for right and for right + 1.

**What I say:** "If k[a..right+1] has no repeat, neither does k[a..right]. So the smallest valid start for right + 1 is at least the one for right. Left never needs to go back, and the total movement of left over the whole run is at most n."

**Nuance:** this "a valid window stays valid when it shrinks" property is what justifies two pointers. A condition without it (say, "the sum is exactly s" with negative numbers) cannot use this window.

### About complexity and hashing

#### You said O(n) expected. What could make it slower?

**What they are testing:** whether you know what "expected" hides.

**How to reason:** who chooses the input, and what happens when many keys share a bucket?

**What I say:** "Each map operation is O(1) on average only if the hash codes spread over the buckets. `Integer`'s hash code is the value itself, so an input can be built where many ids share a bucket; the tests for this page use 2 · 10^5 ids in 105 buckets. Current Java turns crowded buckets into balanced trees, so it slowed down only from about 0.12 s to 0.17 s here, but that's implementation behaviour, not a promise. If I want a bound that holds for every input, I compress the ids by sorting and use an array: O(n log n) guaranteed."

**Nuance:** contest sites with hacking phases (Codeforces especially) are known for inputs aimed at weak hash tables, often C++'s `unordered_map`. CSES tests are fixed, so this is about robustness, and it is worth saying that the measured difference at this n is small.

#### Why not index an array by the id directly?

**What they are testing:** memory estimates.

**How to reason:** size of an array over the whole value range.

**What I say:** "Ids go up to 10^9, so an `int` array indexed by id needs 10^9 + 1 entries, 4 GB. With a 512 MB heap, `new int[1_000_000_001]` throws `OutOfMemoryError` (I checked). Compression shrinks the range to the d ≤ n distinct ids, which is at most 2 · 10^5 entries."

**Nuance:** if the interviewer said ids are at most 10^6, the direct array would be the best answer: O(n) guaranteed with no sort.

#### Is your brute force really O(n³)? It stops at the first repeat.

**What they are testing:** honest analysis in terms of the input.

**How to reason:** the early stop helps only when repeats are close.

**What I say:** "The check stops at the first repeat, so with many repeats it's much faster. But when all ids differ, no check stops early, and the total work is the sum of all run lengths, about n³/6. With ids from a small set of m values the 'grow from every start' rung is O(n · m), which can be fine; the statement doesn't promise that, so I give the window."

**Nuance:** analysing with both n and the answer L, as in section 4, is more precise than a reflex O(n³).

## 10. Follow-up questions the interviewer might ask

**"Print the run itself, or its start and end positions."**
Also store `bestLeft` whenever `best` improves, and print positions `bestLeft + 1` to `bestLeft + best`. Same O(n) expected time.

**"Count the runs that have no repeated id, instead of finding the longest."**
For each right, every start from left to right works, so add right − left + 1 to a `long` total. That is [[cses-distinct-values-subarrays|Distinct Values Subarrays]]; the total can reach n(n + 1)/2 ≈ 2 · 10^10, which does not fit in an `int`.

**"Allow each id at most twice (or at most k distinct ids)."**
The jump no longer works, because one id leaving the window does not settle the condition. Keep a count per id (an array after compression), and shrink from the left while the condition fails. Still O(n) after the O(n log n) compression, or O(n) expected with a map. The "at most k distinct" version is [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]] in its counting form.

**"The songs arrive as a stream and you must report the current answer after each song."**
Approach 4 already works online: after each song, `best` is the answer so far, at O(1) expected per song. Memory is O(d) for the map, d being the number of distinct ids seen; Approach 5 does not work online, because compression needs all ids up front.

**"Same question for a string of characters."**
The same window: [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]. There the alphabet is small, so an array of 128 entries replaces the map without any compression.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting distinct ids instead of finding a run.** The number of distinct ids is only an upper bound: `1 2 2 3` has 3 distinct ids, but the longest repeat-free run is 2.
- **Resetting the window at a repeat.** Clearing the window and starting again at the repeated song loses the part after the earlier copy. On `1 2 3 1 4` that prints 3 instead of 4 (verified: the window restarts at the second 1, and `2 3 1 4` is never seen).
- **Calling the hash map "O(n)" with no qualifier.** It is O(n) expected; say what it assumes.

### Implementation mistakes

> [!MISTAKE] `left = prev + 1` without the max
> On `1 2 2 1` this prints 3: at the last 1, left moves back from 2 to 1 and the window `2 2 1` is counted (verified). On the CSES example it prints the right answer, 5, because no stale jump happens there, which is why this bug survives a test on the example alone.

- **Storing the last position itself in a zero-filled array.** With `after[id] = right` and `left = max(left, after[id] + 1)`, an unseen id looks as if it had been played at position 0: `1 2 3` prints 2 instead of 3 (verified). Store position + 1, or fill the array with −1.
- **An array indexed by the raw id.** `new int[1_000_000_001]` needs 4 GB and throws `OutOfMemoryError` with a 512 MB heap (verified).
- **Length `right − left`.** The window k[left..right] has right − left + 1 songs; the off-by-one prints 0 for n = 1.
- **Reading with `Scanner`.** Much slower per token than a `BufferedReader` with a `StringTokenizer` at 2 · 10^5 numbers.

## 12. Pattern recognition

**The pattern:** a variable-size sliding window over a condition that survives shrinking ("no repeated value"). The right end advances every step; the left end only moves forward, either one step at a time while the window is invalid, or in one jump using the last position of the value that caused the problem.

**Signals in the problem statement:**

- "Longest sequence of successive …" (a contiguous run) "where each … is unique".
- If a run breaks the condition, every longer run containing it breaks it too.
- n up to 2 · 10^5 with a 1-second limit, so O(n) or O(n log n).
- Values up to 10^9: a hash map or coordinate compression, not a direct array.

**Related problems in this list:**

- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the same window on a string, where the small alphabet allows a plain array.
- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: count the repeat-free runs instead of finding the longest; the same window adds right − left + 1.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: at most k distinct values in the window, with counts instead of last positions.
- [[nc-contains-duplicate-ii|Contains Duplicate II]]: a repeat within distance k, the fixed-size cousin.
- [[cses-subarray-sums-i|Subarray Sums I]]: a variable window driven by a sum of positive values instead of repeats.

**Takeaway:** for "longest contiguous run with no violation", move right every step and left only forward, just far enough to remove the violation. Remembering last positions makes left jump; compressing values lets an array replace the hash map when the bound must not depend on hashing.

## 13. 60-second revision card

**Key insight:** a new song can only clash with its own previous occurrence; if that is inside the window, the window starts just after it, and the start never moves back.

**Invariant:** after each step, k[left..right] is the longest repeat-free run ending at right.

**Complexity:** O(n) expected time and O(d) space with a hash map; O(n log n) guaranteed with compression and an array.

**Code skeleton:**

```java title="Playlist: last-seen jump"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        Map<Integer, Integer> last = new HashMap<>();            // id -> last position
        int left = 0, best = 0;
        for (int right = 0; right < n; right++) {
            in.nextToken();                                      // ids <= 10^9 are exact as a double
            Integer prev = last.put((int) in.nval, right);
            if (prev != null) left = Math.max(left, prev + 1);   // never backwards
            best = Math.max(best, right - left + 1);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- `left = prev + 1` without the max (`1 2 2 1` gives 3).
- Resetting the window on a repeat (`1 2 3 1 4` gives 3).
- An array indexed by ids up to 10^9 (4 GB).
- "O(n)" for a hash map without "expected".

**What to say in one breath:** "A window from left to right with no repeated id. Each new song can only clash with its last occurrence, which I keep in a map, so left jumps past it, with a max so it never moves back. Right moves n times and left only forward: O(n) expected. If the bound must hold for every input, I compress the ids by sorting and use an array instead: O(n log n) guaranteed."
