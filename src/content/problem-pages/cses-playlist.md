---
problemId: cses-playlist
title: Playlist
source: cses
sourceUrl: https://cses.fi/problemset/task/1141
difficulty: medium
patterns: [sorting-searching, sliding-window, two-pointers, hashing, binary-search]
relatedLessons: [a2-sliding-window, a2-two-pointers, a2-hashing, a3-binary-search-on-answer, a3-binary-search, a14-deriving-optimization, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A playlist plays n songs in a fixed order, and each song is identified by a number, its id. The same id can appear several times. You want to listen to a stretch of **consecutive** songs in which no song plays twice. Print the length of the longest such stretch. The program reads standard input and writes standard output.

Think of a radio station that repeats its hits: you tune in at some moment and keep listening until you would hear a song for the second time. The question is how long the best listening session can be, if you pick the best moment to tune in.

**Example 1**

- Input: `9` on the first line, `4 1 4 2 5 1 3 2 4` on the second
- Output: `5`
- Why: the songs at positions 3 to 7 (1-based) are `4 2 5 1 3`, all different. Extending that stretch to the right adds a second `2`, and extending it to the left adds a second `1`. No stretch of 6 consecutive songs is free of repeats, and the stretch `5 1 3 2 4` at the end is another one of length 5.

**Example 2**

- Input: `4` / `7 7 7 7`
- Output: `1`
- Why: any two consecutive songs are the same song, so only single songs qualify. A single song never repeats, so the answer is at least 1 whenever n ≥ 1.

**Example 3**

- Input: `5` / `10 20 30 40 50`
- Output: `5`
- Why: every id is different, so the whole playlist is one stretch without a repeat.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5: there is at least one song.
- 1 ≤ k_i ≤ 10^9 for every id k_i.
- The first line holds n, the second line the n ids.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here. A correct program is quick to write; the interview is about getting from it to one that handles 2 · 10^5 songs in well under a second, and about explaining why the fast version never skips the best stretch. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes.
2. Write the simplest program you are sure is correct. Estimate how many steps it takes when all 2 · 10^5 ids are different.
3. Look for work your program repeats. For each improvement, say in one sentence what it stops recomputing.
4. Before coding, decide how you will remember ids up to 10^9, and why a plain array indexed by id is not an option.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Suppose the songs from position a to position b have no repeat. Do the songs from a + 1 to b have a repeat? And if the songs from a to b do contain a repeat, can adding more songs at either end remove it? Use the answers to decide which stretches you never need to look at.

> [!HINT] Hint 2: the kind of tool you need
> Keep two markers, the first and the last song of the current stretch, and only ever move them forward. Move the last marker one song at a time. When the new song is already inside the stretch, the first marker has to move past the earlier copy. To do that fast you need to remember, for every id, something about where it last appeared.

> [!HINT] Hint 3: almost the whole plan
> Keep `left` (start of the stretch), `best`, and a map from id to the last index where that id was played. For each index `right`: if the id was last played at an index `p` with `p >= left`, set `left = p + 1`; then record `right` as the id's last index, and update `best` with `right - left + 1`. Watch out for copies that are older than `left`: they must not pull `left` backwards.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 5 for Example 1, 1 for four copies of the same id, and 5 for five different ids
- [ ] I can explain why moving the start of the stretch forward never loses the best answer
- [ ] I know what my program does with an id whose last copy is before the current stretch
- [ ] I can state my running time at n = 2 · 10^5 and what, if anything, it assumes about the input

## 3. Interview script: understand the problem (≈2 min)

I treat it as if an interviewer had posed it. The questions are about what "consecutive" and "repeat" mean, the size of the ids, and the input format.

**Me:** So I get n ids in playing order and I print one number: the length of the longest block of consecutive positions in which all ids are different. "Consecutive" means a contiguous block, not any subset of songs?

**Interviewer:** Contiguous. You may not skip songs.

**Me:** And two songs are "the same" exactly when their ids are equal, nothing fuzzy?

**Interviewer:** Equal ids, same song.

**Me:** n is at least 1, so the answer is at least 1: a single song never repeats. The ids go up to 10^9, so I can't make an array with one slot per possible id: 10^9 ints is 4 GB, against a 512 MB memory limit. I'll need a hash map, or I rename the ids first.

**Interviewer:** Fair. What about the output?

**Me:** A single integer and a newline. It's at most n = 2 · 10^5, so an `int` is enough, and the ids themselves fit in an `int` too (10^9 is below 2^31 − 1 ≈ 2.1 · 10^9).

**Me:** Let me do Example 1 by hand: `4 1 4 2 5 1 3 2 4`. Starting at the first song: `4 1`, then a second `4`, so 2. Starting at the second: `1 4 2 5`, then `1` again, so 4. Third: `4 2 5 1 3`, then `2` again, so 5. Fourth: `2 5 1 3`, stopped by the same `2`, so 4. Fifth: `5 1 3 2 4` reaches the end, so 5. The rest are shorter because they hit the end sooner. The answer is 5.

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
                 [-----------------]         indices 2..6: 4 2 5 1 3 (5 songs)
                         [-----------------] indices 4..8: 5 1 3 2 4 (5 songs)
```

**Me:** With n up to 2 · 10^5 and one second, checking every block one by one is out: there are about 2 · 10^10 blocks. I'm aiming for O(n) or O(n log n). I'll read input with a `BufferedReader` and a tokenizer, since 2 · 10^5 numbers through `Scanner` is noticeably slower.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | n² / 2 = 2 · 10^10 steps is far too slow for 1 s; aim for O(n) or O(n log n). The answer is at least 1. |
| 1 ≤ k_i ≤ 10^9 | Ids fit in an `int`, but an array indexed by id would need 10^9 slots: use a hash map, or rename ids to 0..d − 1 by sorting (d = number of distinct ids). |
| Time limit 1 s, memory 512 MB | Fast input. O(n) extra memory is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The block must be contiguous | This is a window problem over positions, not a "pick a subset" problem. |
| Same song means equal id | A set or map keyed by id decides repeats exactly. |
| Output is one integer | One `println`; no positions needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The ids may be split over lines differently from the statement | My reader takes tokens until it has n of them, wherever the line breaks are. |
| Hash codes of the ids spread reasonably well | The hash-based approaches are O(n) *expected*; Approach 4 removes this assumption. |

### Edge cases I will keep in mind

- n = 1: the answer is 1.
- All ids equal: the answer is 1.
- All ids different: the answer is n, the whole list (2 · 10^5 at the limit).
- A repeat whose earlier copy is already outside the current block, as the last `4` in Example 1: it must not shrink the block.
- The same id at both ends, such as `9 1 2 3 9`: the answer is 4, not 5.
- Ids at the limits, 1 and 10^9.

## 4. Think out loud: from first idea to best solution

Throughout: **n** is the number of songs, indices are 0-based, and **songs[i]** is the id at index i. A **window** `[left, right]` is the block of songs from index `left` to index `right`, inclusive; its length is `right − left + 1`. A window is **valid** if no id appears in it twice. **A** is the answer, the length of the longest valid window, and **d** is the number of distinct ids in the input (d ≤ n). The site's [[a2-sliding-window|sliding window lesson]] covers the general technique; this page builds it up from scratch for this problem.

One fact is used by every approach below, so I state it once:

> [!IMPORTANT] Validity is inherited by smaller windows
> If a window has no repeat, every window inside it has no repeat either, because removing songs cannot create a duplicate. The other way round: if a window has a repeat, every window that contains it also has that repeat.

### Alternative: every start, extended until a repeat

Too slow for the largest tests (4.2 s already at n = 20,000 with all ids different), so it is not a numbered approach. It is where everyone should start: the definition, with one easy saving built in. An even more literal version, which checks every one of the n(n + 1)/2 windows from scratch, is O(n³) and not worth writing down.

#### What I say out loud

> "For every starting song, I keep playing forward and remember the ids I've heard in a set. The moment the next id is already in the set, this start can't go further, so I record the length and move to the next start. It's correct by construction, but if all ids are different, each start plays to the end of the list: about n²/2 set operations, 2 · 10^10 at the limit."

#### Intuition

For a fixed start, the valid windows starting there are exactly the ones that end before the first repeat. So I extend until the first repeat and stop: there is no point looking further, by the fact above.

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
         [-----]                             start 0: 4 1, then 4 repeats -> 2
             [-------------]                 start 1: 1 4 2 5, then 1 repeats -> 4
                 [-----------------]         start 2: 4 2 5 1 3, then 2 repeats -> 5
                     [-------------]         start 3: stops at the same 2 -> 4
```

#### Algorithm

1. `best = 0`.
2. For each `start` from 0 to n − 1:
   - make an empty set `played` and set `end = start`;
   - while `end < n` and `songs[end]` is not in `played`: add it, and `end++`;
   - the window `[start, end − 1]` is valid and cannot be extended; `best = max(best, end − start)`.
3. Print `best`.

#### Why it is correct

- **It records only valid windows:** for a fixed start, `played` holds exactly the ids of `songs[start..end − 1]`, and the loop adds `songs[end]` only if it is not among them. So `songs[start..end − 1]` never contains a repeat.
- **It misses none:** the longest valid window starts at some index s. When the outer loop reaches s, it extends to the first repeat after s, which is at least as far as that window reaches. So `best ≥ A`.

#### Dry run

Input `9` / `4 1 4 2 5 1 3 2 4`.

| start | Songs played before the first repeat | Stopped by | end − start | best |
|---|---|---|---|---|
| 0 | 4 1 | 4 (index 2) | 2 | 2 |
| 1 | 1 4 2 5 | 1 (index 5) | 4 | 4 |
| 2 | 4 2 5 1 3 | 2 (index 7) | 5 | 5 |
| 3 | 2 5 1 3 | 2 (index 7) | 4 | 5 |
| 4 | 5 1 3 2 4 | end of list | 5 | 5 |
| 5 | 1 3 2 4 | end of list | 4 | 5 |
| 6 | 3 2 4 | end of list | 3 | 5 |
| 7 | 2 4 | end of list | 2 | 5 |
| 8 | 4 | end of list | 1 | 5 |

Prints `5`.

#### Java code

```java title="Alternative: every start, extended until a repeat (too slow at n = 2 · 10^5)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] songs = readNumbers(in, n);
        System.out.println(longestByExtendingEachStart(songs));
    }

    /** For every start, plays songs forward until one repeats, and keeps the longest run. */
    static int longestByExtendingEachStart(int[] songs) {
        int n = songs.length;
        int best = 0;
        for (int start = 0; start < n; start++) {
            HashSet<Integer> played = new HashSet<>();   // ids played since this start
            int end = start;                              // first index not yet in the run
            while (end < n && played.add(songs[end])) {   // add() returns false on a repeat
                end++;
            }
            best = Math.max(best, end - start);           // the run is songs[start..end-1]
        }
        return best;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Alternative: every start, extended until a repeat (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** For every start, plays songs forward until one repeats, and keeps the longest run. */
function longestByExtendingEachStart(songs) {
  const n = songs.length;
  let best = 0;
  for (let start = 0; start < n; start++) {
    const played = new Set();                     // ids played since this start
    let end = start;                              // first index not yet in the run
    while (end < n && !played.has(songs[end])) {
      played.add(songs[end]);
      end++;
    }
    best = Math.max(best, end - start);           // the run is songs[start..end-1]
  }
  return best;
}

const n = nextInt();
const songs = new Int32Array(n);
for (let i = 0; i < n; i++) songs[i] = nextInt();
process.stdout.write(longestByExtendingEachStart(songs) + '\n');
```

#### Time complexity

**O(n · A) expected, which is O(n²) in the worst case** (A = answer length).

- The outer loop runs n times.
- For start s, the inner loop adds every song of the longest valid window starting at s (at most A songs), plus one failed `add` for the repeat: at most A + 1 set operations, each O(1) expected if the hash codes spread well.
- Total: at most n · (A + 1) set operations. When all ids are different, start s plays n − s songs, so the total is n(n + 1)/2 ≈ 2 · 10^10 at n = 2 · 10^5.

Measured on my machine: 4.2 s (Java) and 18.2 s (Node.js) at n = 20,000 with all ids different; at n = 2 · 10^5 neither finished within 120 s. On inputs with short valid windows (many repeats) it is fast, which is why a small test like the official ones does not expose it.

#### Space complexity

**O(A)** beyond the input: one set of at most A ids at a time (each start makes a new one).

#### The bridge to the next approach

> "The waste is easy to see in the table: starts 2, 3 and 4 replay mostly the same songs. Before removing that waste, there is a different angle worth trying. The question 'what is the longest valid length?' has a yes/no version, 'is there a valid window of length L?', and the answers to that are yes, yes, ..., yes, no, no, ... as L grows. That shape is exactly what binary search needs, and 'is there a valid window of exactly length L' is a fixed-size window question I can answer in one pass."

### Approach 1: Binary search on the answer, checking each length with a fixed-size window

#### What I say out loud

> "If there's a valid window of length L, then there is one of every shorter length: just drop songs from its end. So 'some window of length L has no repeat' is true for L = 1 up to the answer and false after. I binary-search for the last true. To test one length L, I slide a window of exactly L songs across the list, keeping a count of each id inside, and check whether the number of distinct ids equals L somewhere. That's O(n) per test and about 18 tests: O(n log n)."

#### Intuition

This is **binary search on the answer** (see the [[a3-binary-search-on-answer|binary search on the answer lesson]]): instead of searching an array, search the range of possible answers 1..n with a yes/no test that is monotone. The test is a **fixed-size window**: every step one song enters on the right and one leaves on the left, so the window's counts are updated in O(1) instead of being rebuilt.

```text
length L:      1    2    3    4    5    6    7    8    9
has a valid    yes  yes  yes  yes  yes  no   no   no   no
window of L?                          ^
                                      the answer is the last "yes"
```

A window of length L has no repeat exactly when it holds L distinct ids. With a map from id to its number of copies inside the window, and removing an id when its count drops to 0, the map's size is the number of distinct ids inside.

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
         [-----------------]                 len 5 at 0..4: 4 1 4 2 5, 4 distinct
             [-----------------]             len 5 at 1..5: 1 4 2 5 1, 4 distinct
                 [-----------------]         len 5 at 2..6: 4 2 5 1 3, 5 distinct -> yes
```

#### Algorithm

1. `low = 1`, `high = n`. The answer is in `[low, high]`: length 1 always works.
2. While `low < high`:
   - `mid = low + (high − low + 1) / 2` (rounded **up**, see the note below);
   - if some window of length `mid` has no repeat, `low = mid`, else `high = mid − 1`.
3. Print `low`.

The test for one length `len`:

1. Empty map `count`.
2. For i from 0 to n − 1: add one copy of `songs[i]`; if `i ≥ len`, remove one copy of `songs[i − len]` (delete the key when its count reaches 0); if `i ≥ len − 1` and the map holds `len` keys, return true.
3. Return false.

> [!NOTE] Why round `mid` up
> When `low = 4` and `high = 5`, rounding down gives `mid = 4`; if the test succeeds, `low = mid = 4` and nothing changes, so the loop never ends. Rounding up gives `mid = 5`, and either branch shrinks the range.

#### Why it is correct

- **Monotone test:** if a window of length L has no repeat, its first L − 1 songs form a window of length L − 1 with no repeat. So the set of lengths that pass is exactly 1..A, and the binary search finds its last element A.
- **Range invariant:** the answer always lies in `[low, high]`. A passing `mid` proves A ≥ mid, so `low = mid` keeps it; a failing `mid` proves A < mid, so `high = mid − 1` keeps it. The range shrinks every iteration (thanks to rounding up), and it ends with `low = high = A`.
- **The test is exact:** after processing index i ≥ len − 1, the map holds exactly the ids of `songs[i − len + 1..i]` with their multiplicities (one added per step, the one that fell out removed). A window of len songs has no repeat exactly when it has len distinct ids.

#### Dry run

Input `9` / `4 1 4 2 5 1 3 2 4`.

| low | high | mid | Windows of length mid checked (distinct ids in each) | Valid one? | Then |
|---|---|---|---|---|---|
| 1 | 9 | 5 | 0..4 (4), 1..5 (4), 2..6 (5) | yes, at 2..6 | low = 5 |
| 5 | 9 | 7 | 0..6 (5), 1..7 (5), 2..8 (5) | no | high = 6 |
| 5 | 6 | 6 | 0..5 (4), 1..6 (5), 2..7 (5), 3..8 (5) | no | high = 5 |
| 5 | 5 | | loop ends | | print 5 |

The test for length 5 stops early at the first valid window, 2..6.

#### Java code

```java title="Approach 1: binary search on the length, fixed-size window test"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] songs = readNumbers(in, n);
        System.out.println(longestByBinarySearch(songs));
    }

    /** Binary search on the answer: the largest length that has a window with no repeat. */
    static int longestByBinarySearch(int[] songs) {
        int low = 1;                     // length 1 always works (n >= 1)
        int high = songs.length;         // no window is longer than the whole list
        while (low < high) {
            int mid = low + (high - low + 1) / 2;    // round up, or low = mid could loop forever
            if (hasWindowWithoutRepeat(songs, mid)) {
                low = mid;               // mid works, so every shorter length works too
            } else {
                high = mid - 1;          // mid fails, so every longer length fails too
            }
        }
        return low;
    }

    /** Slides a window of exactly len songs and reports whether some position has len distinct ids. */
    static boolean hasWindowWithoutRepeat(int[] songs, int len) {
        HashMap<Integer, Integer> count = new HashMap<>();   // id -> copies inside the window
        for (int i = 0; i < songs.length; i++) {
            count.merge(songs[i], 1, Integer::sum);          // songs[i] enters on the right
            if (i >= len) {
                int leaving = songs[i - len];                // songs[i - len] leaves on the left
                if (count.merge(leaving, -1, Integer::sum) == 0) {
                    count.remove(leaving);                   // keep size() = distinct ids inside
                }
            }
            if (i >= len - 1 && count.size() == len) {       // a full window, all ids different
                return true;
            }
        }
        return false;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 1: binary search on the length, fixed-size window test (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Slides a window of exactly len songs; true if some position has len distinct ids. */
function hasWindowWithoutRepeat(songs, len) {
  const count = new Map();                        // id -> copies inside the window
  for (let i = 0; i < songs.length; i++) {
    count.set(songs[i], (count.get(songs[i]) || 0) + 1);   // songs[i] enters
    if (i >= len) {
      const leaving = songs[i - len];             // songs[i - len] leaves
      const left = count.get(leaving) - 1;
      if (left === 0) count.delete(leaving);      // keep size = distinct ids inside
      else count.set(leaving, left);
    }
    if (i >= len - 1 && count.size === len) return true;
  }
  return false;
}

/** Binary search on the answer: the largest length that has a window with no repeat. */
function longestByBinarySearch(songs) {
  let low = 1;                                    // length 1 always works
  let high = songs.length;
  while (low < high) {
    const mid = low + Math.ceil((high - low) / 2);   // round up, or low = mid could loop forever
    if (hasWindowWithoutRepeat(songs, mid)) low = mid;
    else high = mid - 1;
  }
  return low;
}

const n = nextInt();
const songs = new Int32Array(n);
for (let i = 0; i < n; i++) songs[i] = nextInt();
process.stdout.write(longestByBinarySearch(songs) + '\n');
```

#### Time complexity

**O(n log n) expected.**

- The binary search halves the range 1..n each iteration: at most ⌈log₂ n⌉ = 18 tests for n = 2 · 10^5.
- One test makes, per index, one insertion, at most one removal and one size check: at most 3n map operations, O(n) expected under the usual assumption that hash codes spread well.
- Total: about 18 · 3n ≈ 10^7 map operations at the limit, plus O(n) for reading.

Measured on my machine at n = 2 · 10^5: up to 0.68 s in Java (all ids different, where every test fills a large map) and up to 0.58 s in Node.js. On an input built so that every id falls into one of 105 buckets of Java's `HashMap`, the Java version took 1.5 s: each map operation then walks a small tree inside the bucket instead of taking O(1), and the binary search multiplies that cost by 18. That behaviour (crowded buckets turned into trees, so about O(log n) per lookup for `Integer` keys) is how current Java implements `HashMap`, not an API guarantee.

#### Space complexity

**O(A)** beyond the input during a test, at most O(n): the map holds at most `len` ids.

#### The bridge to the next approach

> "It works and it's O(n log n), but I'm sliding across the whole list 18 times and throwing away what each pass learned. Looking at the brute-force table again: when start 2's run stops at the second `2`, start 3 will be stopped by the very same `2`. Rather than restarting, I can keep the window and just move its left end forward until the old `2` has left. Both ends then move only forward, and each song enters and leaves at most once."

### Approach 2: Sliding window with a set, shrinking one song at a time

#### What I say out loud

> "I keep one window `[left, right]` with no repeats and a set of the ids inside it. I move `right` forward one song at a time. If the new id is already in the set, the window would have a repeat, so I remove songs from the left, one by one, until the old copy is gone. Then I add the new song and record the length. `left` and `right` each move at most n times in total, so it's O(n) expected even though there's a loop inside a loop."

#### Intuition

This is the **variable-size sliding window**, also called **two pointers**: the right end explores, the left end gives up exactly as much as needed to stay valid. It is the "longest valid" shape from the [[a2-sliding-window|lesson]]: shrink while invalid, record after shrinking.

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
                 [-----------------]         right = 6: window 2..6, set {4 2 5 1 3}
song 2 arrives at index 7 and is already in the set:
                     [-------------]         remove song 4 (index 2), left = 3: 2 still inside
                         [---------]         remove song 2 (index 3), left = 4: 2 is gone
                         [-------------]     add song 2 (index 7): window 4..7
```

#### Algorithm

1. Empty set `inWindow`, `left = 0`, `best = 0`.
2. For `right` from 0 to n − 1:
   - while `songs[right]` is in `inWindow`: remove `songs[left]` from the set and `left++`;
   - add `songs[right]` to the set;
   - `best = max(best, right − left + 1)`.
3. Print `best`.

#### Why it is correct

- **Invariant:** after each step, `inWindow` holds exactly the ids of `songs[left..right]`, and they are all different. The `while` loop removes songs from the left until `songs[right]`'s earlier copy is out; only then is `songs[right]` added, so no id is ever in the window twice.
- **The window is the longest valid one ending at `right`:** the loop stops at the first `left` that removes the old copy. Any window ending at `right` that starts further left contains both copies of `songs[right]`, so it is invalid. (Before the new song arrived, the window was the longest valid window ending at `right − 1`; by the same argument applied step by step, nothing to its left can be valid either.)
- **So `best` reaches A:** the longest valid window ends at some index r, and at step r the window is the longest valid window ending at r, so its length is at least A.
- **Moving `left` forward never loses anything:** every window starting before the new `left` and ending at `right` or later contains a repeat, by the inherited-validity fact, so it can never be the answer.

#### Dry run

Input `9` / `4 1 4 2 5 1 3 2 4`.

| right | Song | Removed from the left | left after | Window | right − left + 1 | best |
|---|---|---|---|---|---|---|
| 0 | 4 | | 0 | 4 | 1 | 1 |
| 1 | 1 | | 0 | 4 1 | 2 | 2 |
| 2 | 4 | 4 | 1 | 1 4 | 2 | 2 |
| 3 | 2 | | 1 | 1 4 2 | 3 | 3 |
| 4 | 5 | | 1 | 1 4 2 5 | 4 | 4 |
| 5 | 1 | 1 | 2 | 4 2 5 1 | 4 | 4 |
| 6 | 3 | | 2 | 4 2 5 1 3 | 5 | 5 |
| 7 | 2 | 4, 2 | 4 | 5 1 3 2 | 4 | 5 |
| 8 | 4 | | 4 | 5 1 3 2 4 | 5 | 5 |

At `right = 8` the id 4 is not in the set (its copy at index 2 was removed at step 7), so nothing is removed. Prints `5`.

#### Java code

```java title="Approach 2: sliding window with a set"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashSet;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] songs = readNumbers(in, n);
        System.out.println(longestWithWindowSet(songs));
    }

    /** Sliding window: the set holds exactly the ids of songs[left..right]. */
    static int longestWithWindowSet(int[] songs) {
        HashSet<Integer> inWindow = new HashSet<>(2 * songs.length);
        int left = 0;
        int best = 0;
        for (int right = 0; right < songs.length; right++) {
            // Shrink from the left until the earlier copy of songs[right] has left the window.
            while (inWindow.contains(songs[right])) {
                inWindow.remove(songs[left]);
                left++;
            }
            inWindow.add(songs[right]);                  // now songs[left..right] has no repeat
            best = Math.max(best, right - left + 1);
        }
        return best;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 2: sliding window with a set (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Sliding window: the set holds exactly the ids of songs[left..right]. */
function longestWithWindowSet(songs) {
  const inWindow = new Set();
  let left = 0;
  let best = 0;
  for (let right = 0; right < songs.length; right++) {
    // Shrink from the left until the earlier copy of songs[right] has left the window.
    while (inWindow.has(songs[right])) {
      inWindow.delete(songs[left]);
      left++;
    }
    inWindow.add(songs[right]);                   // songs[left..right] has no repeat
    best = Math.max(best, right - left + 1);
  }
  return best;
}

const n = nextInt();
const songs = new Int32Array(n);
for (let i = 0; i < n; i++) songs[i] = nextInt();
process.stdout.write(longestWithWindowSet(songs) + '\n');
```

#### Time complexity

**O(n) expected.** The `while` inside the `for` looks quadratic, so count the work over the whole run instead of per step (amortised analysis):

- `right` takes n values: n `add` calls and n `best` updates.
- Each pass of the `while` body removes one song and moves `left` forward by one. `left` never decreases and never passes `right + 1 ≤ n`, so the body runs at most n times **in total**, not per step.
- Each `while` test is either followed by a body pass (at most n of those) or is the final failed test of its step (exactly n of those): at most 2n `contains` calls.
- Total: at most n + n + 2n = 4n set operations, each O(1) expected if the hash codes spread well, so O(n) expected.

Measured on my machine at n = 2 · 10^5: 0.14 to 0.19 s per run in Java including JVM start-up, 0.06 to 0.10 s in Node.js; 0.40 s in Java on the bucket-crowding input.

#### Space complexity

**O(A)**, at most O(n): the set holds only the ids of the current window, and that window is always valid, so it never holds more than A ids.

#### The bridge to the next approach

> "At step 7 the loop removed `4` and then `2`, one at a time, just to find out where the old `2` was. If I had remembered that the last `2` was at index 3, I could set `left = 4` in one move. So instead of a set of ids in the window, I keep a map from each id to the last index where it was played. The catch is that the map also remembers ids that have already left the window, and I must ignore those."

### Approach 3: Sliding window with last-seen positions (recommended)

#### What I say out loud

> "Same window, but the left end jumps. I keep a map from id to the last index where I saw it. When song `right` arrives, if its last index `p` is inside the window, meaning `p ≥ left`, the new left is `p + 1`. If `p` is before `left`, that old copy is already gone and I do nothing. Then I store `right` as the id's last index and record the length. One map lookup and one map update per song: O(n) expected, one pass."

#### Intuition

The only thing the set version learns from its inner loop is where the earlier copy of the new id was. Store that directly. The left end then moves in one jump instead of one step at a time, and the window is the same as in Approach 2 after every step.

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
                 [-----------------]         right = 6: window 2..6, best = 5
song 2 arrives at index 7; its last copy is at index 3, inside the window
                         [-------------]     right = 7: left jumps to 3 + 1 = 4
```

The case that needs care is an old copy that is no longer inside the window. Jumping to it would move `left` **backwards** and let a repeat back in:

```text
index:    0   1   2   3   4   5   6   7   8
song:     4   1   4   2   5   1   3   2   4
                         [-------------]     right = 7: left = 4
song 4 arrives at index 8; its last copy is at index 2, already outside
                         [-----------------] right = 8: left stays 4 (no jump back)
```

```mermaid title="One step of the last-seen window"
flowchart TD
    A["song = songs[right]"] --> B{"seen before?"}
    B -- "no" --> E["lastSeen[song] = right"]
    B -- "yes, at index p" --> C{"p >= left?"}
    C -- "yes: the copy is inside" --> D["left = p + 1"]
    C -- "no: the copy already left" --> E
    D --> E
    E --> F["best = max(best, right - left + 1)"]
```

#### Algorithm

1. Empty map `lastSeen`, `left = 0`, `best = 0`.
2. For `right` from 0 to n − 1:
   - `p = lastSeen.get(songs[right])`;
   - if `p` exists and `p ≥ left`: `left = p + 1`;
   - `lastSeen.put(songs[right], right)`;
   - `best = max(best, right − left + 1)`.
3. Print `best`.

The condition can also be written `left = max(left, p + 1)`: the same rule, "never move left backwards".

#### Why it is correct

- **Invariant:** after step `right`, `songs[left..right]` has no repeat and `left` is as small as possible for that, so the window is the longest valid window ending at `right`. (It is the same window Approach 2 keeps.)
- **Why the jump is right:** before the step, `songs[left..right − 1]` had no repeat. The new song can only clash with its own earlier copies, and the only one that can be inside the window is the latest one, at index p (any older copy is before p). If p ≥ left, the window must start after p, and starting at p + 1 removes the clash. If p < left, there is no clash and `left` stays.
- **Why `left` must never decrease:** a smaller `left` would bring back songs that were removed because they caused a repeat with something still in the window. The stale case in the diagram above shows it: going back to index 3 would put two copies of `2` in the window.
- **So `best = A`,** for the same reason as in Approach 2.

#### Dry run

Input `9` / `4 1 4 2 5 1 3 2 4`.

| right | Song | Last seen before (p) | Action | left | right − left + 1 | best | lastSeen after (id: index) |
|---|---|---|---|---|---|---|---|
| 0 | 4 | none | | 0 | 1 | 1 | 4: 0 |
| 1 | 1 | none | | 0 | 2 | 2 | 1: 1, 4: 0 |
| 2 | 4 | 0 | 0 ≥ 0: jump | 1 | 2 | 2 | 1: 1, 4: 2 |
| 3 | 2 | none | | 1 | 3 | 3 | 1: 1, 2: 3, 4: 2 |
| 4 | 5 | none | | 1 | 4 | 4 | 1: 1, 2: 3, 4: 2, 5: 4 |
| 5 | 1 | 1 | 1 ≥ 1: jump | 2 | 4 | 4 | 1: 5, 2: 3, 4: 2, 5: 4 |
| 6 | 3 | none | | 2 | 5 | 5 | 1: 5, 2: 3, 3: 6, 4: 2, 5: 4 |
| 7 | 2 | 3 | 3 ≥ 2: jump | 4 | 4 | 5 | 1: 5, 2: 7, 3: 6, 4: 2, 5: 4 |
| 8 | 4 | 2 | 2 < 4: stale, ignore | 4 | 5 | 5 | 1: 5, 2: 7, 3: 6, 4: 8, 5: 4 |

Prints `5`. The `left` column matches Approach 2's row for row.

#### Java code

```java title="Approach 3: sliding window with last-seen positions"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] songs = readNumbers(in, n);
        System.out.println(longestWithLastSeen(songs));
    }

    /** Sliding window where the left end jumps past the previous copy of the new song. */
    static int longestWithLastSeen(int[] songs) {
        HashMap<Integer, Integer> lastSeen = new HashMap<>(2 * songs.length);   // id -> last index
        int left = 0;
        int best = 0;
        for (int right = 0; right < songs.length; right++) {
            Integer previous = lastSeen.get(songs[right]);
            if (previous != null && previous >= left) {
                left = previous + 1;           // jump just past the earlier copy, never backwards
            }
            lastSeen.put(songs[right], right);
            best = Math.max(best, right - left + 1);
        }
        return best;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 3: sliding window with last-seen positions (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Sliding window where the left end jumps past the previous copy of the new song. */
function longestWithLastSeen(songs) {
  const lastSeen = new Map();                     // id -> last index where it played
  let left = 0;
  let best = 0;
  for (let right = 0; right < songs.length; right++) {
    const previous = lastSeen.get(songs[right]);  // undefined if never seen
    if (previous !== undefined && previous >= left) {
      left = previous + 1;                        // jump past the earlier copy, never backwards
    }
    lastSeen.set(songs[right], right);
    best = Math.max(best, right - left + 1);
  }
  return best;
}

const n = nextInt();
const songs = new Int32Array(n);
for (let i = 0; i < n; i++) songs[i] = nextInt();
process.stdout.write(longestWithLastSeen(songs) + '\n');
```

In JavaScript every id (at most 10^9) and every index is an exact `Number`, far below 2^53 − 1, so no `BigInt` is needed anywhere on this page. A `Map` with number keys compares keys by value; V8 hashes them internally, so the same "expected" caveat about hashing applies.

#### Time complexity

**O(n) expected.**

- Reading: n numbers, O(n).
- The loop runs n times. Each step does one `get`, one `put`, a comparison and a `max`: two map operations, O(1) expected each if the hash codes spread well.
- Total: 2n map operations plus O(n) other work. `left` moves by jumps, but jumps cost O(1) each, so there is no inner loop at all.

If many ids land in the same bucket, current Java `HashMap`s turn the bucket into a balanced tree, which for `Integer` keys keeps a lookup at about O(log n); that is implementation behaviour, not a guarantee. Measured on my machine at n = 2 · 10^5: 0.14 to 0.20 s in Java including JVM start-up, 0.06 to 0.11 s in Node.js, and 0.39 s in Java on the bucket-crowding input.

**Lower bound:** in the worst case a correct algorithm must look at essentially every id. With all ids different the answer is n, and changing any one id into a copy of another makes it smaller, so a program that skipped an id could not tell the two inputs apart. That gives an Ω(n) worst-case lower bound, which this approach matches in expectation.

#### Space complexity

**O(d)**, at most O(n), where d is the number of distinct ids: unlike the set in Approach 2, `lastSeen` keeps every id ever seen, including those that have left the window. That is the price of the jump. The Java map is pre-sized to 2n entries so it never has to grow.

#### The bridge to the next approach

> "The remaining weak spot is the hash map itself: its O(1) is an average that assumes the ids hash evenly, and the input chooses the ids. If an interviewer asks for a guarantee, I can remove hashing completely. The map is only there because ids go up to 10^9. But there are at most n different ids, so I can rename them to 0, 1, ..., d − 1 by sorting, and then `lastSeen` is a plain `int` array."

### Approach 4: Last-seen positions in an array, after renaming the ids (coordinate compression)

#### What I say out loud

> "I sort a copy of the ids, remove duplicates, and replace each id by its position in that sorted list. The window only compares ids for equality, and renaming keeps equal ids equal and different ids different, so the answer doesn't change. Now ids are 0..d − 1 with d ≤ n, and `lastSeen` is an `int` array filled with −1. The sort is O(n log n) with no assumption about the input, the loop is O(n), and there's no hashing left."

#### Intuition

**Coordinate compression** means replacing large values by their rank among the distinct values. The ids are only labels: 10^9 and 7 are as good as 4 and 0, as long as equal labels stay equal. After renaming, an array indexed by the new label replaces the map.

```text
original ids:        4   1   4   2   5   1   3   2   4
sorted, distinct:    1   2   3   4   5
                     0   1   2   3   4      <- new name = position in this list
renamed ids:         3   0   3   1   4   0   2   1   3
```

#### Algorithm

1. `sorted` = a sorted copy of the ids, with duplicates removed (`d` values left).
2. For each index i, `rank[i]` = position of `songs[i]` in `sorted`, by binary search.
3. `lastSeen` = an `int` array of size d, filled with −1. `left = 0`, `best = 0`.
4. For `right` from 0 to n − 1, with `id = rank[right]`: if `lastSeen[id] ≥ left`, `left = lastSeen[id] + 1`; then `lastSeen[id] = right`; `best = max(best, right − left + 1)`.
5. Print `best`.

The −1 needs no special case: `left` is never negative, so `−1 ≥ left` is false for an id not seen yet.

#### Why it is correct

- **Renaming preserves the answer:** `rank[i] = rank[j]` exactly when `songs[i] = songs[j]`, because both are the position of the same value in a list with no duplicates. Whether a window has a repeat depends only on which positions hold equal ids, so every window is valid after renaming exactly when it was valid before.
- **The loop is Approach 3** with the map replaced by an array over the new names, so the same invariant and argument apply.

#### Dry run

Input `9` / `4 1 4 2 5 1 3 2 4`, renamed to `3 0 3 1 4 0 2 1 3` (sorted distinct ids `1 2 3 4 5`).

| right | Song | id (renamed) | lastSeen[id] before | left | best | lastSeen after |
|---|---|---|---|---|---|---|
| 0 | 4 | 3 | −1 | 0 | 1 | [−1, −1, −1, 0, −1] |
| 1 | 1 | 0 | −1 | 0 | 2 | [1, −1, −1, 0, −1] |
| 2 | 4 | 3 | 0 | 1 | 2 | [1, −1, −1, 2, −1] |
| 3 | 2 | 1 | −1 | 1 | 3 | [1, 3, −1, 2, −1] |
| 4 | 5 | 4 | −1 | 1 | 4 | [1, 3, −1, 2, 4] |
| 5 | 1 | 0 | 1 | 2 | 4 | [5, 3, −1, 2, 4] |
| 6 | 3 | 2 | −1 | 2 | 5 | [5, 3, 6, 2, 4] |
| 7 | 2 | 1 | 3 | 4 | 5 | [5, 7, 6, 2, 4] |
| 8 | 4 | 3 | 2 | 4 | 5 | [5, 7, 6, 8, 4] |

At `right = 8`, `lastSeen[3] = 2 < left = 4`, so `left` stays. Prints `5`.

#### Java code

```java title="Approach 4: renamed ids and an int array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] songs = readNumbers(in, n);
        System.out.println(longestWithCompressedIds(songs));
    }

    /** The same window as with a map, but ids are renamed 0..d-1 so a plain array replaces it. */
    static int longestWithCompressedIds(int[] songs) {
        int n = songs.length;
        int[] rank = compress(songs);              // rank[i]: small name of songs[i]
        int distinct = 0;
        for (int r : rank) {
            distinct = Math.max(distinct, r + 1);
        }
        int[] lastSeen = new int[distinct];        // small name -> last index, -1 = not seen
        Arrays.fill(lastSeen, -1);
        int left = 0;
        int best = 0;
        for (int right = 0; right < n; right++) {
            int id = rank[right];
            if (lastSeen[id] >= left) {
                left = lastSeen[id] + 1;           // -1 is never >= left, so unseen ids do nothing
            }
            lastSeen[id] = right;
            best = Math.max(best, right - left + 1);
        }
        return best;
    }

    /** Replaces each value by its position among the sorted distinct values. */
    static int[] compress(int[] values) {
        int[] sorted = values.clone();
        Arrays.sort(sorted);
        int distinct = 0;
        for (int i = 0; i < sorted.length; i++) {
            if (i == 0 || sorted[i] != sorted[i - 1]) {
                sorted[distinct++] = sorted[i];    // keep one copy of each value
            }
        }
        int[] rank = new int[values.length];
        for (int i = 0; i < values.length; i++) {
            rank[i] = Arrays.binarySearch(sorted, 0, distinct, values[i]);
        }
        return rank;
    }

    static int[] readNumbers(BufferedReader in, int count) throws IOException {
        int[] a = new int[count];
        StringTokenizer st = new StringTokenizer("");
        for (int i = 0; i < count; i++) {
            while (!st.hasMoreTokens()) {
                st = new StringTokenizer(in.readLine());
            }
            a[i] = Integer.parseInt(st.nextToken());
        }
        return a;
    }
}
```

#### JavaScript code

```javascript title="Approach 4: renamed ids and a typed array (Node.js)"
const data = require('fs').readFileSync(0, 'utf8');
let pos = 0;

/** Reads the next non-negative integer from the input text. */
function nextInt() {
  while (data.charCodeAt(pos) < 48) pos++;        // skip spaces and newlines (codes below '0')
  let value = 0;
  let code = data.charCodeAt(pos);
  while (code >= 48 && code <= 57) {
    value = value * 10 + (code - 48);             // at most 10^9: exact in a Number
    code = data.charCodeAt(++pos);
  }
  return value;
}

/** Replaces each value by its position among the sorted distinct values. */
function compress(values) {
  const sorted = Int32Array.from(values).sort();  // typed arrays sort numerically
  let distinct = 0;
  for (let i = 0; i < sorted.length; i++) {
    if (i === 0 || sorted[i] !== sorted[i - 1]) sorted[distinct++] = sorted[i];
  }
  const rank = new Int32Array(values.length);
  for (let i = 0; i < values.length; i++) {
    let lo = 0;
    let hi = distinct - 1;
    while (lo < hi) {                             // first position with sorted[pos] >= value
      const mid = (lo + hi) >> 1;
      if (sorted[mid] < values[i]) lo = mid + 1;
      else hi = mid;
    }
    rank[i] = lo;
  }
  return { rank, distinct };
}

/** The same window as with a map, but ids are renamed 0..d-1 so a plain array replaces it. */
function longestWithCompressedIds(songs) {
  const { rank, distinct } = compress(songs);
  const lastSeen = new Int32Array(distinct).fill(-1);   // small name -> last index, -1 = unseen
  let left = 0;
  let best = 0;
  for (let right = 0; right < songs.length; right++) {
    const id = rank[right];
    if (lastSeen[id] >= left) left = lastSeen[id] + 1;
    lastSeen[id] = right;
    best = Math.max(best, right - left + 1);
  }
  return best;
}

const n = nextInt();
const songs = new Int32Array(n);
for (let i = 0; i < n; i++) songs[i] = nextInt();
process.stdout.write(longestWithCompressedIds(songs) + '\n');
```

`Int32Array.prototype.sort` compares numerically, unlike a plain array's default `sort`, which compares numbers as strings (`[10, 9].sort()` gives `[10, 9]`).

#### Time complexity

**O(n log n) worst case, with no assumption about the input.**

- Sorting the copy: O(n log n). For `Arrays.sort(int[])`, the JDK's implementation note (Java 14 and later) describes a dual-pivot quicksort offering O(n log n) performance on all data sets.
- Removing duplicates: one pass, O(n).
- Renaming: n binary searches over d ≤ n values, O(n log d).
- The window loop: n steps of O(1) array work, O(n).
- Total: O(n log n). The loop itself is linear; the log factor is the price of not hashing.

Measured on my machine at n = 2 · 10^5: 0.18 to 0.37 s in Java including JVM start-up, 0.07 to 0.14 s in Node.js, 0.31 s in Java on the bucket-crowding input (which no longer crowds anything).

#### Space complexity

**O(n)**: the sorted copy, the `rank` array and `lastSeen` (d ≤ n entries), all primitive `int`s, 4 bytes each, so about 2.4 MB at the limit; a `HashMap<Integer, Integer>` uses tens of bytes per entry.

## 5. Comparison table

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| Alt. Every start, extended | O(n · A) | O(n²): 4.2 s at n = 20,000, over 120 s at 2 · 10^5 | O(A) |
| 1. Binary search + fixed window | O(n log n), if hash codes spread well | Worse with crowded buckets: 1.5 s measured on such an input; about O(n log² n) with current Java tree buckets (not an API guarantee) | O(n) |
| 2. Window with a set | O(n), if hash codes spread well | O(n²) for chained buckets; about O(n log n) with current Java tree buckets | O(A) |
| 3. Window with last-seen map | O(n), if hash codes spread well | Same as Approach 2 | O(d) |
| 4. Renamed ids + array | O(n log n) | O(n log n) per the JDK implementation note | O(n), primitive arrays |

A is the answer length, d the number of distinct ids, n the number of songs.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| Alt. Every start | The definition; nothing to get wrong; good test oracle | Quadratic when runs are long | To state the baseline, or to check a fast version on small inputs |
| 1. Binary search on the answer | Teaches a general tool; each test is a simple fixed window | 18 passes instead of one; more code; slowest of the fast ones | When the "fixed length" test is easy but the variable window is not (it often is the other way round) |
| 2. Set window | Easy to explain; memory only for the current window | Inner loop needs the amortised argument | When memory matters more than speed, or as the first window version to say out loud |
| 3. Last-seen map | One pass, no inner loop, shortest code | Expected bound only; keeps every id seen; the stale-copy check is easy to forget | The standard interview answer and a fine CSES submission |
| 4. Renamed ids | Deterministic, primitive arrays, fast in practice | Extra sort and binary searches; more code | Adversarial inputs, or a language where hashing is slow or missing |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3, the last-seen map. It is one pass with one map lookup and one update per song, its code fits in ten lines, and on CSES-sized input it runs in about 0.2 s. Say "O(n) expected" and what that assumes. If you find the amortised argument easier to present than the stale-copy rule, Approach 2 is an equally good answer; it is worth mentioning that both keep exactly the same window.

**When another one is better:** if the interviewer asks for a guarantee or the input may be adversarial, Approach 4 is O(n log n) with no assumption and, in my runs, as fast as Approach 3. Approach 1 is mostly a teaching step: it shows that "longest window with a property" can be turned into a yes/no question, which is the right tool on problems where the variable window does not work but a fixed-length test is easy.

**Is it optimal?** In the worst case a correct algorithm must look at essentially every id (argued under Approach 3), so Ω(n) is a lower bound, and Approach 3 meets it in expectation. Stop there. The real risks left are the stale-copy check and input speed, not the algorithm.

**The 30-second spoken version:** "I keep a window with no repeated id and a map from each id to the last index where it was played. For each new song, if its last index is inside the window, the window has to start right after it, so I move `left` there; if it's before the window, I ignore it, because `left` must never move back. Then I record the window length. Each song costs one lookup and one update, so it's O(n) expected; the window is always the longest valid one ending at the current song, so the best length I record is the answer."

## 7. Interview script: code it and test it

### What I say while coding

> "Fast input: `BufferedReader` and a `StringTokenizer` that refills across lines, because 2 · 10^5 numbers through `Scanner` is several times slower."

> "`lastSeen` maps id to index. I pre-size it to 2n so it never resizes; that's a constant factor, not correctness."

> "The check is `previous >= left`, not just 'previous exists'. An old copy before the window must not pull `left` back."

> "I update `lastSeen` after the check, otherwise I'd compare the song with itself."

> "I record `best` after moving `left`, when the window is valid again."

### Testing out loud

**Example 1, `4 1 4 2 5 1 3 2 4`:** the table above; left jumps at indices 2, 5 and 7, and the last `4` is stale. Prints 5.

**All the same, `7 7 7 7`:** every song after the first jumps `left` to its own index: lengths 1, 1, 1, 1. Prints 1.

**All different, `10 20 30 40 50`:** no jumps, lengths 1 to 5. Prints 5.

**n = 1:** one step, length 1.

**Stale copy, `1 2 2 1`:** at index 2, `left` jumps to 2; at index 3, the `1` was last seen at index 0 < 2, so nothing moves. Lengths 1, 2, 1, 2: prints 2. Without the `>= left` check it jumps back to 1 and prints 3.

**Same id at both ends, `9 1 2 3 9`:** at index 4, the first `9` (index 0) is inside the window, so `left` becomes 1. Prints 4.

The table below lists what my programs printed on these inputs (Java Approach 3 and Node.js Approach 3 printed the same on every line, and so did every other program on this page, except that the brute-force alternative was not run on the n = 2 · 10^5 rows).

| Input | Output printed |
|---|---|
| `9` / `4 1 4 2 5 1 3 2 4` | `5` |
| `4` / `7 7 7 7` | `1` |
| `5` / `10 20 30 40 50` | `5` |
| `1` / `1000000000` | `1` |
| `4` / `1 2 2 1` | `2` |
| `5` / `9 1 2 3 9` | `4` |
| `4` / `1 1000000000 1 1000000000` | `2` |
| `6` / `1 2 1 2 1 2` | `2` |
| n = 2 · 10^5, ids 10^9, 10^9 − 1, …, all different | `200000` |
| n = 2 · 10^5, every id 10^9 | `1` |
| n = 2 · 10^5, the ids 1..10^5 played twice | `100000` |

**Official tests:** every program on this page prints the expected answer on the 9 official CSES tests stored with this site (n ≤ 10), in Java and in Node.js. The Java tests for this page (`tests/cses-playlist.java`) add the examples, the edge cases above, 2,200 random inputs checked against a brute force that compares every pair in every window, and n = 2 · 10^5 inputs: all different, all equal, alternating, a list played twice, random ids from three ranges (checked against an independent reference that finds previous copies by sorting), and the bucket-crowding input. All five programs pass all 2,231 checks (the brute-force alternative runs the large cases at n = 2,000). I ran the JavaScript programs on the same set of inputs and compared their output with the Java output: identical everywhere.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Contiguous block, equal ids, n ≥ 1, ids up to 10^9 (no id-indexed array) |
| Brute force | 3 min | Every start extended to the first repeat; O(n²) when ids are all different |
| Key observation | 2 min | Sub-windows of a valid window are valid, so the left end only moves forward |
| Optimize | 3 min | Set window (amortised O(n)), then last-seen jump; mention binary search on the answer as another route |
| Code | 6 min | Fast input, the `>= left` check, update after the check, record after moving `left` |
| Test | 4 min | Example, all equal, all different, `1 2 2 1`, n = 1 |

If stuck, write the indices under the example and ask: "when the second `2` arrives, which starts are still possible?" The answer, "only those after the first `2`", is the whole algorithm.

## 9. Interviewer challenges

### About correctness

#### Why `previous >= left` and not just "if I've seen it before"?

**What they are testing:** whether you understand what the map holds, or copied the line.

**How to reason:** the map holds the last index of every id ever seen, including ids whose copies have already left the window. Only a copy inside the window causes a repeat.

**What I say:** "The map is never cleaned up, so it remembers ids that are no longer in the window. If the last copy is before `left`, there's no clash, and jumping to it would move `left` backwards and readmit songs I threw out for a reason. On Example 1 the last `4` arrives when its old copy at index 2 is already outside; jumping to 3 would make the window `2 5 1 3 2 4` with two `2`s, and the program prints 6 instead of 5. On `1 2 2 1` it prints 3 instead of 2. I ran both."

**Nuance:** `left = Math.max(left, previous + 1)` expresses the same rule in one line. The set version (Approach 2) cannot have this bug, because the set only ever holds ids inside the window.

#### How do you know moving `left` forward never skips the best block?

**What they are testing:** a correctness argument, not just a working program.

**How to reason:** use the inherited-validity fact in the other direction: a window with a repeat stays invalid when it grows.

**What I say:** "When song `right` clashes with its copy at p, every window that ends at `right` or later and starts at or before p contains both copies, so it's invalid, and no future step can fix that because future windows only grow to the right. So the starts I give up can never begin a valid window again. And for each `right` my window is the longest valid one ending there, so the best block, which ends somewhere, is measured when `right` reaches its end."

**Nuance:** this is the "monotonicity condition" of sliding windows. It fails for properties like "sum equals x with negative numbers", where a bad window can become good again by growing; there a window is the wrong tool.

### About complexity

#### There's a `while` loop inside a `for` loop in your set version. Isn't that O(n²)?

**What they are testing:** amortised analysis.

**How to reason:** count how many times `left` can move over the whole run, not per iteration.

**What I say:** "Each pass of the inner loop moves `left` one step forward, and `left` never goes back and never passes n. So the inner body runs at most n times in total across the whole program, not n times per `right`. Together with the n steps of `right`, that's at most 2n pointer moves and about 4n set operations: O(n) expected."

**Nuance:** a single step can be expensive (step 7 of the dry run removes two songs), but the total is bounded; that is what "amortised" means. The last-seen version makes every step O(1) on its own.

#### Is your solution really O(n)?

**What they are testing:** expected versus worst-case bounds for hashing.

**How to reason:** the input chooses the ids, and the ids are the hash keys.

**What I say:** "It's O(n) expected, assuming the ids hash evenly. For an `Integer`, the hash code is the value itself, and Java picks a bucket from its low bits after mixing in the high ones, so I could build 2 · 10^5 different ids that land in only 105 of the 2^19 buckets. Current Java turns crowded buckets into trees, so each lookup costs about log of the bucket size, and the last-seen version still ran in 0.39 s on it, but that's implementation behaviour, not a promise. For a guarantee I rename the ids by sorting and use an array: O(n log n) with no assumption."

**Nuance:** judges with hacking phases (Codeforces) see inputs crafted against unseeded hash tables, C++ `unordered_map` in particular. The usual defences are sorting-based renaming, or hashing with a random seed and a strong mixing function.

### About the alternatives

#### Why binary search on the answer at all, if the window is faster?

**What they are testing:** whether you know when a technique applies and what it costs.

**How to reason:** binary search on the answer needs a monotone yes/no test; check that, then compare costs.

**What I say:** "It's valid because a repeat-free window of length L contains a repeat-free window of every shorter length, so the test is yes up to the answer and no after. It costs a log factor, 18 passes here, so I wouldn't submit it over the one-pass window. But it's a good fallback when I can test a fixed length easily and can't see how to grow and shrink a window."

**Nuance:** the test itself is a fixed-size window, the other main kind of sliding window: one song in, one song out per step.

## 10. Follow-up questions the interviewer might ask

**"Each song may appear at most twice in the block."**
Keep a count per id instead of a set; after adding `songs[right]`, shrink from the left while its count is above 2. Only the new id can be over the limit, so the check is on that id. O(n) expected.

**"The block may contain at most k different songs."**
Keep counts and the number of ids with a nonzero count; shrink while that number exceeds k. O(n) expected. The counting version is [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]].

**"Count all blocks with no repeat, instead of finding the longest."**
For each `right`, every start from `left` to `right` gives a valid block, so add `right − left + 1`. The answer can reach n(n + 1)/2 ≈ 2 · 10^10, so it needs a `long`. That is [[cses-distinct-values-subarrays|Distinct Values Subarrays]].

**"Print where the best block starts and ends, not only its length."**
Remember `left` and `right` whenever `best` improves. Same complexity.

**"The ids arrive one at a time from a stream, and after each one you must report the best so far."**
Approach 3 is already online: it reads each id once and never looks back, so `best` after each step is the answer for the prefix. Memory is the issue: `lastSeen` keeps every distinct id. If memory is tight, the set version keeps only the current window, but it must still remember the window's songs in order (a queue) to remove them from the left: O(A) memory.

**"The playlist repeats forever (it is circular)."**
Run the same window over the list written twice, and cap the answer at n, since a block longer than n would play some song twice anyway. O(n) expected.

**"Answer many questions: the longest repeat-free block inside positions a..b."**
Compute `start[r]`, the left end of the longest valid window ending at r; it never decreases as r grows. For a query, the windows ending before the first r with `start[r] ≥ a` are cut off at a, and the rest are whole. Binary search finds that r, and a sparse table gives the maximum of `r − start[r] + 1` over the rest: O(n log n) preprocessing, O(log n) per query. This is the hard exercise in section 12.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating "consecutive" as "any subset".** Then the answer would just be the number of distinct ids; the block must be contiguous.
- **An array indexed by id.** Ids go up to 10^9: `new int[1_000_000_001]` needs 4 GB, and with a 512 MB heap it fails with `OutOfMemoryError: Java heap space` (I ran it). Use a map, or rename the ids first.
- **Calling the map version "O(n)" without "expected".** Its bound assumes well-spread hash codes, and the input chooses the keys.
- **Restarting the window after a repeat** (clearing the set and setting `left = right`). That throws away the valid songs between the two copies: on `1 2 3 1 4 5` it prints `3` instead of `5` (verified), because `2 3` is dropped when the second `1` arrives.

### Implementation mistakes

> [!MISTAKE] Jumping to a copy that is already outside the window
> Writing `if (previous != null) left = previous + 1;` without `previous >= left` lets `left` move backwards. On Example 1 it prints `6` instead of `5`, and on `1 2 2 1` it prints `3` instead of `2` (verified). Use `previous >= left`, or `left = Math.max(left, previous + 1)`.

- **`if` instead of `while` in the set version.** Removing one song from the left is not always enough: at step 7 of Example 1 two songs must go. With `if`, the program prints `6` instead of `5` (verified), because the set and the window stop matching.
- **Recording the length before shrinking.** On `7 7 7 7` the program then counts the invalid window `7 7` and prints `2` instead of `1` (verified). Record after the window is valid again.
- **Binary search with `mid` rounded down and `low = mid`.** On `2` / `5 6` the loop never ends (my run was stopped after 5 s). Round up: `mid = low + (high − low + 1) / 2`.
- **Forgetting to delete ids with count 0 in the fixed-window test.** Then the map's size is no longer the number of distinct ids in the window, and valid windows are missed.
- **Reading with `Scanner`.** Much slower per token than `BufferedReader` with `StringTokenizer`; at 2 · 10^5 numbers it wastes a large part of the time limit.

## 12. Pattern recognition

**The pattern:** variable-size sliding window ("longest valid" shape), with a hash map or array of last positions as the window's state. It applies when the property is inherited by sub-windows: if a block is good, every block inside it is good.

**Signals in the problem statement:**

- "consecutive", "contiguous", "a stretch", "a substring" together with "longest".
- A condition that can only be broken by adding elements, never fixed: "no repeats", "at most k distinct", "at most twice each".
- n up to 10^5 or more, which rules out checking every block.
- Values too large to index an array: a map, or renaming by sorting.

**Related problems in this list:**

- [[nc-longest-substring-without-repeating-characters|Longest Substring Without Repeating Characters]]: the same problem on the characters of a string; with a small alphabet, the last-seen map can be an array from the start.
- [[cses-distinct-values-subarrays|Distinct Values Subarrays]]: the same window, but count all repeat-free blocks instead of finding the longest.
- [[cses-distinct-values-subarrays-ii|Distinct Values Subarrays II]]: "at most k distinct values" instead of "no repeats", counted.
- [[cses-sliding-window-distinct-values|Sliding Window Distinct Values]]: the fixed-size window of Approach 1's test, reporting the number of distinct values for every window of length k.
- [[nc-contains-duplicate-ii|Contains Duplicate II]]: a fixed-size window that asks whether any repeat exists within distance k.
- [[nc-longest-repeating-character-replacement|Longest Repeating Character Replacement]]: another "longest valid" window, where the validity test is a count condition instead of "no repeats".

**Takeaway:** when the best block's property survives removing elements, keep one window whose two ends only move forward. Store, for each value, where it was last seen, so the left end can jump; and never let it jump backwards.

### Practice exercises

**Easy: at most twice.** Find the length of the longest block of consecutive songs in which no id appears more than twice. For `1 2 1 1 3 2`, the answer is 5 (`2 1 1 3 2`).

> [!HINT] Hint
> Replace the set by a count per id. After adding the new song, only its own count can exceed 2, so shrink from the left while that count is above 2.

```java title="Practice (easy): longest block with each id at most twice"
/** Longest run in which no id appears more than twice. O(n) expected. */
static int longestAtMostTwice(int[] songs) {
    java.util.HashMap<Integer, Integer> count = new java.util.HashMap<>();   // id -> copies in the window
    int left = 0;
    int best = 0;
    for (int right = 0; right < songs.length; right++) {
        count.merge(songs[right], 1, Integer::sum);
        while (count.get(songs[right]) > 2) {             // only the new id can be over the limit
            count.merge(songs[left], -1, Integer::sum);
            left++;
        }
        best = Math.max(best, right - left + 1);
    }
    return best;
}
```

**Medium: at most k different songs.** Given the playlist and k ≥ 1, find the longest block that contains at most k different ids. For `5 1 5 2 2 3` and k = 2, the answer is 3 (`5 1 5`, `5 2 2` or `2 2 3`).

> [!HINT] Hint
> Keep a count per id and remove an id from the map when its count drops to 0, so the map's size is the number of different ids in the window. Shrink while the size is above k.

```java title="Practice (medium): longest block with at most k different ids"
/** Longest run that uses at most k different ids (k >= 1). O(n) expected. */
static int longestWithAtMostKIds(int[] songs, int k) {
    java.util.HashMap<Integer, Integer> count = new java.util.HashMap<>();   // id -> copies in the window
    int left = 0;
    int best = 0;
    for (int right = 0; right < songs.length; right++) {
        count.merge(songs[right], 1, Integer::sum);
        while (count.size() > k) {                        // one id too many: drop from the left
            if (count.merge(songs[left], -1, Integer::sum) == 0) {
                count.remove(songs[left]);                // size() must count only ids inside
            }
            left++;
        }
        best = Math.max(best, right - left + 1);
    }
    return best;
}
```

**Hard: many questions.** Given the playlist and q questions, each a range of positions [a, b] (0-based, inclusive), answer each with the length of the longest repeat-free block that lies entirely inside [a, b]. For Example 1 and the questions [0, 8], [0, 3], [5, 8] and [2, 2], the answers are 5, 3, 4 and 1.

> [!HINT] Hint
> Run the last-seen window once and store `start[r]`, the left end of the longest valid window ending at r. It never decreases as r grows. In a question, the windows ending at r with `start[r] < a` are cut at a, so their best is `r − a + 1`, largest for the last such r; the others are whole, so you need the maximum of `r − start[r] + 1` over a range. Binary search finds where `start[r]` reaches a, and a sparse table answers the range maximum.

```java title="Practice (hard): longest repeat-free block inside each query range"
/** For each query [a, b] (0-based, inclusive), the longest repeat-free run inside it.
 *  O(n log n) preprocessing (plus expected O(n) hashing), O(log n) per query. */
static int[] longestInRanges(int[] songs, int[][] queries) {
    int n = songs.length;
    int[] start = new int[n];                 // start[r]: left end of the longest valid run ending at r
    java.util.HashMap<Integer, Integer> lastSeen = new java.util.HashMap<>();
    int left = 0;
    for (int r = 0; r < n; r++) {
        Integer previous = lastSeen.get(songs[r]);
        if (previous != null && previous >= left) left = previous + 1;
        lastSeen.put(songs[r], r);
        start[r] = left;                      // never decreases as r grows
    }
    // Sparse table: table[j][i] = max of len[i..i + 2^j - 1], where len[r] = r - start[r] + 1.
    int levels = 1;
    while ((1 << levels) <= n) levels++;
    int[][] table = new int[levels][];
    table[0] = new int[n];
    for (int r = 0; r < n; r++) table[0][r] = r - start[r] + 1;
    for (int j = 1; j < levels; j++) {
        int size = n - (1 << j) + 1;
        table[j] = new int[Math.max(size, 0)];
        for (int i = 0; i < size; i++) {
            table[j][i] = Math.max(table[j - 1][i], table[j - 1][i + (1 << (j - 1))]);
        }
    }
    int[] answers = new int[queries.length];
    for (int q = 0; q < queries.length; q++) {
        int a = queries[q][0], b = queries[q][1];
        int lo = a, hi = b + 1;               // first r in [a, b] with start[r] >= a, or b + 1
        while (lo < hi) {
            int mid = (lo + hi) >>> 1;
            if (start[mid] >= a) hi = mid; else lo = mid + 1;
        }
        int best = lo - a;                    // ends a..lo-1 are cut at a; the longest is lo - a
        if (lo <= b) {                        // ends lo..b keep their whole window
            int j = 31 - Integer.numberOfLeadingZeros(b - lo + 1);
            best = Math.max(best, Math.max(table[j][lo], table[j][b - (1 << j) + 1]));
        }
        answers[q] = best;
    }
    return answers;
}
```

I checked all three solutions against brute force on 4,000 random arrays (n ≤ 14, small id ranges so repeats are common), with up to 8 random questions each for the hard one; they agree everywhere, and print 5, 3 and `[5, 3, 4, 1]` on the examples above.

## 13. 60-second revision card

**Key insight:** a block without repeats stays without repeats when you remove songs, so the start of the best block ending at each position only moves forward. When a song repeats inside the window, the window must start right after the earlier copy.

**Invariant:** after step `right`, `songs[left..right]` has no repeat and `left` is as small as possible; `lastSeen[id]` is the last index of id among `songs[0..right]`.

**Complexity:** O(n) expected time, O(d) space with a hash map; O(n log n) guaranteed with renamed ids and an array. Binary search on the answer: O(n log n) expected.

**Code skeleton:**

```java title="Playlist, last-seen window"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        HashMap<Integer, Integer> lastSeen = new HashMap<>(2 * n);
        StringTokenizer st = new StringTokenizer("");
        int left = 0, best = 0;
        for (int right = 0; right < n; right++) {
            while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
            int song = Integer.parseInt(st.nextToken());
            Integer previous = lastSeen.get(song);
            if (previous != null && previous >= left) left = previous + 1;
            lastSeen.put(song, right);
            best = Math.max(best, right - left + 1);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- `previous >= left`: an old copy outside the window must not move `left` back.
- Update `lastSeen` after the check; record `best` after moving `left`.
- No array indexed by id (10^9); "O(n) expected" for the map.
- In the set version, `while`, not `if`.

**What to say in one breath:** "I keep a window with no repeated id and the last index of every id. For each song, if its last index is inside the window I move the window's start just past it, never backwards, then record the length. One lookup and one update per song: O(n) expected. For a guarantee I rename the ids by sorting and use an array, O(n log n)."
