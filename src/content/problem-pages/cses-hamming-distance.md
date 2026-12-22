---
problemId: cses-hamming-distance
title: Hamming Distance
source: cses
sourceUrl: https://cses.fi/problemset/task/2136
difficulty: medium
patterns: [advanced, bit-manipulation]
relatedLessons: [a13-and-or-xor, a13-xor-tricks, a13-bitmasking, a8-multi-source-bfs, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get n strings, all of the same length k. They consist of the characters `0` and `1`. The **Hamming distance** of two strings is the number of positions in which they differ. Find the two strings that are closest to each other in this sense, and print their distance.

**Example 1**

- Input: `5 6`, then the strings `110111`, `001000`, `100001`, `101000`, `101110`, one per line
- Output: `1`
- Why: `001000` and `101000` differ only in the first position. No two of the strings are equal, so 0 is not possible.

**Example 2** (an extra example)

- Input: `2 3`, then `101` and `010`
- Output: `3`
- Why: there is only one pair, and it differs in every position.

**What the problem statement guarantees**

- The first line has two integers n and k. Then follow n lines with one string of length k each.
- 2 ≤ n ≤ 2 · 10^4
- 1 ≤ k ≤ 30
- Time limit: 1 second. Memory limit: 512 MB.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. A direct program takes five minutes. Making it fast enough for the largest input is the exercise. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the direct program and test it with the first example.
3. Compute how many single characters it compares for n = 20,000 and k = 30.
4. Look at the limit for k again. Why 30, and not 100?
5. Write the faster version. Test two equal strings, and k = 30 with the strings `000…0` and `111…1`.

> [!HINT] Hint 1: a small nudge
> There are about 2 · 10^8 pairs. If you could compare a whole pair in one or two steps, would that be fast enough? How many steps does your comparison take now?

> [!HINT] Hint 2: the kind of tool you need
> A string of 30 zeros and ones is also a number in base 2, and it fits in an `int`. The processor works on all 32 bits of an `int` at the same time.

> [!HINT] Hint 3: almost the whole plan
> Read every string as a binary number. For two numbers, xor gives a 1 exactly in the positions where they differ. Count these ones with `Integer.bitCount`. Do this for all pairs and keep the minimum. Stop early if it is 0.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 1 for the first example, and 0 if a string appears twice
- [ ] I know the number of pairs for n = 20,000
- [ ] The largest input takes well under a second on my machine
- [ ] I can say what the 30 in the statement is good for

## 3. Interview script: understand the problem (≈2 min)

**Me:** I look for the pair of strings with the fewest different positions, and I print only this number, not the pair?

**Interviewer:** Yes, only the number.

**Me:** Can the same string appear more than once?

**Interviewer:** The statement doesn't exclude it.

**Me:** Then the answer can be 0, and I can stop as soon as I see that. How many strings, and how long?

**Interviewer:** Up to 20,000 strings with up to 30 characters.

**Me:** 20,000 strings make 20,000 · 19,999 / 2, that's 199,990,000 pairs. About 2 · 10^8. If I compare character by character, it's 30 times as much, 6 · 10^9. Too slow for one second.

**Interviewer:** So all pairs are out of the question?

**Me:** Not yet. 2 · 10^8 very cheap steps can be possible in one second. It depends on how cheap one pair can be. And 30 is a suspicious limit. It's barely short enough for a string to fit in an `int`, without the sign bit. I think that's the intended way.

**Interviewer:** Isn't there something clever, like sorting?

**Me:** Let me test that idea on the example. Sorted: `001000`, `100001`, `101000`, `101110`, `110111`. The closest pair is `001000` and `101000`, and they aren't neighbours. The neighbours have distances 3, 2, 2 and 3. So sorting doesn't bring close strings together. A difference in the first character throws them far apart.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^4 | 199,990,000 pairs. All pairs are possible only if one pair costs a few machine instructions. |
| k ≤ 30 | A string fits into one `int`, and the number is never negative. |
| Only `0` and `1` | The string can be read as a binary number. |
| Time limit 1 s | 6 · 10^9 character comparisons are too many. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal strings are possible | The answer can be 0. Nothing can be smaller, so the program may stop then. |
| Only the distance is printed | I do not have to remember the pair. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The strings come in no special order | I may not rely on close strings standing near each other. |

### Edge cases I will keep in mind

- Two equal strings: the answer is 0.
- n = 2: one single pair.
- All positions differ: the answer is k, also for k = 30.
- k = 1: the strings are `0` or `1`. With three strings, two are equal.
- n = 20,000 without equal strings: no early stop, all pairs are visited.

## 4. Think out loud: from first idea to best solution

> "All pairs, character by character: right, but 30 times too slow. I'll keep the pairs and make the comparison cheap: pack each string into an `int`, so that one xor compares all positions together. That's the expected solution. If k is small, there's another way that doesn't look at pairs at all. I'll show it as an alternative."

### Approach 1: Compare all pairs character by character (too slow)

#### What I say out loud

> "Two loops go over all pairs. For each pair, I walk through the k positions and count the differences. I keep the smallest count. It's the definition as a program. For 20,000 strings with 30 characters it's about 6 billion comparisons, so I'd use it only as a reference."

#### Intuition

Put two strings below each other and mark the positions that differ:

```text
001000
101000
^            1 difference

100001
101110
  ^^^^       4 differences
```

#### Algorithm

1. `best = k`. Two strings of length k cannot differ in more positions.
2. For each pair (i, j) with i < j: count the positions with different characters, and lower `best` if the count is smaller.
3. Print `best`.

#### Why it is correct

Every pair is visited once, and its distance is counted by the definition. The minimum over all pairs is the answer. The start value k is safe: if every pair has distance k, then k is the answer.

#### Dry run

The first example. The strings are numbered from 0.

| i | j | Strings | Distance | best |
|---|---|---|---|---|
| 0 | 1 | `110111`, `001000` | 6 | 6 |
| 0 | 2 | `110111`, `100001` | 3 | 3 |
| 0 | 3 | `110111`, `101000` | 5 | 3 |
| 0 | 4 | `110111`, `101110` | 3 | 3 |
| 1 | 2 | `001000`, `100001` | 3 | 3 |
| 1 | 3 | `001000`, `101000` | 1 | 1 |
| 1 | 4 | `001000`, `101110` | 3 | 1 |
| 2 | 3 | `100001`, `101000` | 2 | 1 |
| 2 | 4 | `100001`, `101110` | 4 | 1 |
| 3 | 4 | `101000`, `101110` | 2 | 1 |

10 pairs with 6 characters each are 60 comparisons. The answer is 1.

#### Java code

```java title="Approach 1: compare all pairs character by character (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int k = Integer.parseInt(first.nextToken());
        String[] strings = new String[n];
        for (int i = 0; i < n; i++) {
            strings[i] = in.readLine().trim();
        }

        int best = k;                            // no pair can differ in more than k positions
        for (int i = 0; i < n; i++) {
            for (int j = i + 1; j < n; j++) {
                best = Math.min(best, compare(strings[i], strings[j]));
            }
        }
        System.out.println(best);
    }

    /** Counts the positions where a and b have different characters. */
    static int compare(String a, String b) {
        int different = 0;
        for (int pos = 0; pos < a.length(); pos++) {
            if (a.charAt(pos) != b.charAt(pos)) {
                different++;
            }
        }
        return different;
    }
}
```

#### Time complexity

**O(n² · k)**: n(n − 1)/2 pairs with k character comparisons each. For the largest input that is 199,990,000 · 30 ≈ 6 · 10^9. The rough guide of 10^8 simple operations per second says one minute.

On my laptop (Apple M2 Pro, OpenJDK 17) the whole program took between 2.3 and 2.7 seconds in three runs, with 20,000 different random strings of length 30. The rough guide is pessimistic for such a simple loop. It is still above the limit of one second.

#### Space complexity

**O(n · k)** for the strings.

#### The bridge to the next approach

> "Could I stop a comparison early, as soon as it reaches `best`? That helps for many inputs, but it doesn't change the worst case, for example if all pairs have a large distance. The real waste is somewhere else. A character here carries one bit of information, and I handle it alone. A processor handles 32 bits in one instruction. So I should pack the characters of a string together. The limit k ≤ 30 says that they fit into one `int`."

### Approach 2: Pack each string into an int (recommended)

#### What I say out loud

> "I read each string as a binary number. Then xor compares all positions of a pair in one instruction: a 1 where they differ, a 0 where they agree. `Integer.bitCount` counts the ones. So a pair costs a few instructions instead of 30 rounds. All pairs together are 2 · 10^8 cheap steps. If I ever see distance 0, I stop."

#### Intuition

**Xor** is the operator for "different": 0 and 1 give 1, equal bits give 0. (See [[a13-and-or-xor|AND, OR and XOR]].) It works on all positions at once.

```text
101000     40              100001     33
001000      8              101110     46
------ xor                 ------ xor
100000   one 1             001111   four ones
         distance 1                 distance 4
```

So the distance of two strings is the number of ones in the xor of their numbers. Nothing is approximated. It is the same count as before, done for all columns together.

Why does k ≤ 30 matter? An `int` has 32 bits. The one at the far left is the sign. With at most 30 digits, every string fits and is a number that is not negative.

#### Algorithm

1. Read every string as a binary number: `Integer.parseInt(text, 2)`.
2. `best = k`.
3. For each i: go over all j > i, compute `bitCount(numbers[i] ^ numbers[j])`, and lower `best` if it is smaller. After each i: if `best` is 0, stop.
4. Print `best`.

#### Why it is correct

- **Packing loses nothing.** All strings have the same length, so position p of the string always becomes the same bit of the number. Leading zeros are no problem, because every string has them in the same places.
- **xor and count give the distance,** because the xor has a 1 exactly in the positions that differ.
- **All pairs are visited,** except after an early stop. That is safe, because no distance is below 0.

**The 20-second version to say to the interviewer:**

> "A string of up to 30 bits fits into an `int`. The xor of two such numbers has a 1 in each position where the strings differ, and `Integer.bitCount` counts them in about one instruction. That makes the comparison of a pair constant. With 20,000 strings there are 2 · 10^8 pairs, which is fine for a second with so little work per pair. I stop early if I find two equal strings."

#### Dry run

The first example. The numbers are 55, 8, 33, 40, 46.

| i | j | xor | Ones | best |
|---|---|---|---|---|
| 0 | 1 | `111111` | 6 | 6 |
| 0 | 2 | `010110` | 3 | 3 |
| 0 | 3 | `011111` | 5 | 3 |
| 0 | 4 | `011001` | 3 | 3 |
| 1 | 2 | `101001` | 3 | 3 |
| 1 | 3 | `100000` | 1 | 1 |
| 1 | 4 | `100110` | 3 | 1 |
| 2 | 3 | `001001` | 2 | 1 |
| 2 | 4 | `001111` | 4 | 1 |
| 3 | 4 | `000110` | 2 | 1 |

The same pairs and the same distances as before, with one xor per row. The answer is 1.

#### Java code

```java title="Approach 2: pack each string into an int (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int k = Integer.parseInt(first.nextToken());
        int[] numbers = new int[n];
        for (int i = 0; i < n; i++) {
            numbers[i] = Integer.parseInt(in.readLine().trim(), 2);   // read as binary
        }
        System.out.println(smallestDistance(numbers, k));
    }

    static int smallestDistance(int[] numbers, int k) {
        int best = k;                            // no pair can differ in more than k positions
        for (int i = 0; i < numbers.length; i++) {
            int current = numbers[i];
            for (int j = i + 1; j < numbers.length; j++) {
                // the xor has a 1 exactly where the two strings differ
                best = Math.min(best, Integer.bitCount(current ^ numbers[j]));
            }
            if (best == 0) {
                return 0;                        // two equal strings: nothing can be smaller
            }
        }
        return best;
    }
}
```

The check for 0 stands outside the inner loop on purpose. The inner loop stays short, and it is the part that runs 2 · 10^8 times.

#### Time complexity

**O(n² + n · k)**. Reading and packing costs n · k steps, at most 600,000. Then there are n(n − 1)/2 pairs with constant work: 199,990,000 for the largest input, unless two strings are equal.

By the rough guide, 2 · 10^8 steps are two seconds, so I measured it. The whole program, including the start of Java, took 0.42 seconds in each of three runs on my laptop (Apple M2 Pro, OpenJDK 17, 20,000 different random strings of length 30). A judge's machine may be slower. I could not measure there.

What makes it fast is `Integer.bitCount`. The JVM replaces it with an instruction of the processor where there is one. That is an implementation detail, not a promise. When I counted the ones with my own loop instead (`x &= x - 1` until 0), the same input took 3.2 seconds. That is slower than Approach 1.

#### Space complexity

**O(n)**: one `int` per string, 80 KB for the largest input.

#### The bridge to the alternative

> "This visits all pairs, and I know no method that is better for every input within these limits. But if k is small, there are only 2^k different strings at all. For k = 14 that's 16,384, so 20,000 strings must contain two equal ones. And for k = 20 it's about a million. That's much less than 2 · 10^8 pairs. So I can walk over all possible strings instead of over all pairs."

### Alternative: Search from all strings at once (only for small k)

This wins if n is large and k is at most about 20. It is no solution for k = 30: there it would need arrays with 2^30 entries.

#### What I say out loud

> "I imagine all 2^k possible strings as places. Two places are neighbours if they differ in one position. The Hamming distance is the number of steps between two places. Now I start a breadth-first search from all given strings at the same time. Each place remembers which given string reached it first. Where the areas of two different strings touch, I have found a path between them. The shortest of these paths is the answer."

#### Intuition

Think of ink drops on paper. They all grow at the same speed. The two drops that are closest touch first.

Take k = 3 and the two strings `000` and `011`:

```mermaid title="All strings of length 3. S: given strings. The number is the distance to the nearest one"
flowchart LR
    A["000 (S)"] --- B["001: 1, from 000"]
    A --- C["010: 1, from 000"]
    A --- D["100: 1, from 000"]
    B --- G["011 (S)"]
    C --- G
    B --- F["101: 2, from 000"]
    D --- F
    C --- E["110: 2, from 000"]
    D --- E
    G --- H["111: 1, from 011"]
    F --- H
    E --- H
```

The line between `001` and `011` connects two areas. `001` is 1 step from `000`, and `011` is 0 steps from itself. With the line itself, this is a path of 1 + 1 + 0 = 2 steps from `000` to `011`. Their distance is 2.

The line between `101` and `111` connects the areas too, but its path has 2 + 1 + 1 = 4 steps. So we must take the minimum over all such lines.

A breadth-first search from several starts is explained in [[a8-multi-source-bfs|Multi-source BFS]].

#### Algorithm

1. Put all given strings into the queue with `steps = 0`, each as its own `owner`. If one appears twice, the answer is 0.
2. Take a word from the queue. For each of its k neighbours (one bit flipped):
   - if it was not reached yet: set its `steps` to one more, copy the `owner`, and put it into the queue;
   - otherwise, if it has another owner: `steps[word] + 1 + steps[next]` is the length of a path between two given strings. Lower `best` if it is smaller.
3. Print `best`.

#### Why it is correct

- **No value is too small.** Each value is the length of a real path between two different given strings. A path cannot be shorter than their distance.
- **The minimum is found.** Take the closest pair u and v with distance D, and a shortest path between them. u belongs to itself and v to itself. So somewhere on the path, two neighbours a and b have different owners. a has at most as many steps as its distance to u, and b at most its distance to v. So the value for this line is at most D.

#### Dry run

k = 3, strings `000` and `011`. The order of the flips is the last position first.

| Word | steps | owner | New words | Lines to another owner | best |
|---|---|---|---|---|---|
| `000` | 0 | `000` | `001`, `010`, `100` | | 3 |
| `011` | 0 | `011` | `111` | `010`: 0+1+1 = 2, `001`: 2 | 2 |
| `001` | 1 | `000` | `101` | `011`: 2 | 2 |
| `010` | 1 | `000` | `110` | `011`: 2 | 2 |
| `100` | 1 | `000` | | | 2 |
| `111` | 1 | `011` | | `110`: 4, `101`: 4 | 2 |
| `101` | 2 | `000` | | `111`: 4 | 2 |
| `110` | 2 | `000` | | `111`: 4 | 2 |

The answer is 2.

#### Java code

```java title="Alternative: search from all strings at once (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer first = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(first.nextToken());
        int k = Integer.parseInt(first.nextToken());
        int[] numbers = new int[n];
        for (int i = 0; i < n; i++) {
            numbers[i] = Integer.parseInt(in.readLine().trim(), 2);
        }
        System.out.println(spread(numbers, k));
    }

    /** Breadth-first search from all given words at once, over all 2^k words. */
    static int spread(int[] numbers, int k) {
        int[] steps = new int[1 << k];           // distance to the nearest given word
        int[] owner = new int[1 << k];           // the given word that got here first
        int[] queue = new int[1 << k];
        int tail = 0;
        Arrays.fill(steps, -1);                  // -1: not reached yet
        for (int word : numbers) {
            if (steps[word] == 0) {
                return 0;                        // the same string twice
            }
            steps[word] = 0;
            owner[word] = word;
            queue[tail++] = word;
        }
        int best = k;
        for (int head = 0; head < tail; head++) {
            int word = queue[head];
            for (int bit = 0; bit < k; bit++) {
                int next = word ^ (1 << bit);    // one position flipped
                if (steps[next] == -1) {
                    steps[next] = steps[word] + 1;
                    owner[next] = owner[word];
                    queue[tail++] = next;
                } else if (owner[next] != owner[word]) {
                    best = Math.min(best, steps[word] + 1 + steps[next]);   // areas touch
                }
            }
        }
        return best;
    }
}
```

#### Time complexity

**O(n · k + k · 2^k)**: reading, and then each of the 2^k words is taken from the queue once and looks at k neighbours. For k = 20 that is about 21 million steps, ten times less than all pairs of 20,000 strings. For k = 30 it would be 3 · 10^10.

On my laptop, with 20,000 strings: for k = 20 it took 0.13 seconds against 0.42 for Approach 2. For k = 24 it took 3.6 seconds. So the turning point lies between them.

#### Space complexity

**O(2^k)**: three `int` arrays. For k = 20 that is 12 MB. For k = 30 it would be 12 GB, far above the limit of 512 MB.

## 5. Comparison table

n is the number of strings, k their length. The worst case has no two equal strings. There is no hashing and no randomness.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Character by character (too slow) | O(n² · k) | O(n² · k) | O(1) besides the strings |
| 2. Pack into an int | O(n² + n · k), less with equal strings | O(n² + n · k) | O(n) |
| Alternative: search from all strings (only for small k) | O(n · k + k · 2^k) | O(n · k + k · 2^k) | O(2^k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Character by character (too slow) | It is the definition; works for any characters | 6 · 10^9 comparisons | Small inputs, or to check the others |
| 2. Pack into an int | Short; one xor per pair | Still visits all pairs | The answer for these limits |
| Alternative: search from all strings (only for small k) | Hardly depends on n | Memory and time double with every further position | n large and k up to about 20 |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It is short, and the limits n ≤ 2 · 10^4 and k ≤ 30 fit it exactly.

**Is it optimal?** I do not claim that. It visits all pairs, and I have no proof that this is needed. There are methods that skip pairs for certain inputs (see the follow-ups). In the worst case they go back to n². Within these limits nothing more is needed.

**What to say about the number of steps:** 2 · 10^8 is at the edge of the rough guide. So do not say "it passes". Say that each step is an xor, a bit count and a minimum, that there is no memory access except for one array read in order, and that you would measure it.

**When to stop:** when the comparison of a pair is constant and the early stop is in place. Mention the search over all words only if the interviewer asks about small k.

## 7. Interview script: code it and test it

### What I say while coding

> "I read each line and convert it with `Integer.parseInt(text, 2)`. The 2 is the base. Without it, the text would be read as a decimal number."

> "`best` starts with k, the largest possible distance. It must not start with 0."

> "The inner loop starts at i + 1. If it started at 0, I would compare a string with itself and get 0."

> "I copy `numbers[i]` into a variable, so the inner loop reads only one array."

> "After each i, I check for 0 and stop. Two equal strings are the best possible result."

### Testing out loud

**Normal case, the first example:** 55, 8, 33, 40, 46. The pair 8 and 40 has the xor `100000`, one 1. All others have two or more. Result 1. Correct.

**Two equal strings, `01`, `10`, `01`:** the numbers are 1, 2, 1. For i = 0: 1 ^ 2 is `11`, distance 2. 1 ^ 1 is 0, distance 0. After this i the method returns 0. Correct.

**One pair, `101` and `010`:** 5 ^ 2 is `111`. Result 3. Correct.

**All positions differ, k = 30, `000…0` and `111…1`:** the numbers are 0 and 1,073,741,823, which is 2^30 − 1. It fits into an `int`. The xor has thirty ones. Result 30. Correct.

**k = 1 with `0`, `1`, `0`:** 0 ^ 1 has one 1, 0 ^ 0 none. Result 0. Correct.

**Largest input, 20,000 different strings:** 199,990,000 pairs, no early stop. This is the case that I would measure.

## 8. Time plan for the interview

For a 45-minute interview:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Equal strings? Only the number? n and k? |
| Direct version | 3 min | Say it, and count: pairs times characters |
| Other ideas | 4 min | Try sorting on the example and drop it |
| Pack the strings | 3 min | Why 30 fits, what xor and the count of ones give |
| Code | 5 min | Approach 2 with fast input |
| Trace | 3 min | First example, equal strings, k = 30 |
| Challenges and follow-ups | about 20 min | Small k, long strings, many strings |

**Where the time should go:** the estimate. Say the number of pairs aloud, and say what one pair costs. The step from 6 · 10^9 to 2 · 10^8 is the whole point.

**If you get stuck:**

1. Do not search for a way around the pairs for too long. Compute what all pairs cost first.
2. Ask what k ≤ 30 is good for. Limits slightly below 32 or 64 often mean "pack it into one number".
3. If you forget the name of the method for counting ones, say "population count", and look it up or write a loop. But mention that the loop costs time here.
4. If you doubt that 2 · 10^8 is fast enough, code it anyway and measure.

## 9. Interviewer challenges

### About the running time

#### 2 · 10^8 steps in one second. Are you sure?

**What they are testing:** whether you can tell a rough guide from a measurement.

**How to reason:** say what one step consists of, and what could make it slow.

**What I say:** "Not from the count alone. My rough guide of 10^8 steps per second would say two seconds. But a step is an xor, a bit count and a minimum, on an array that is read in order. That's much cheaper than an average step. On my machine the largest input took 0.42 seconds. I'd measure it on the target machine before I promise anything."

**Nuance:** the same loop with a hand-written count of the ones took 3.2 seconds. The order of growth in n is the same. So for this problem, constant factors decide.

#### Why not sort the numbers and compare neighbours?

**What they are testing:** whether you check a tempting idea with an example.

**How to reason:** find two strings that are close in Hamming distance but far apart as numbers.

**What I say:** "Sorting puts numbers of similar size next to each other. But a difference in the first position changes the number a lot, and the Hamming distance only by 1. In the first example, the sorted neighbours have the distances 3, 2, 2, 3. The answer is 1, between the first and the third."

**Nuance:** sorting does find equal strings, because these become neighbours. So it can answer "is the distance 0?" in O(n log n), but not more.

### About the code

#### What would you change for k = 60, or for k = 1000?

**What they are testing:** whether you know where the packing comes from.

**How to reason:** a machine word has 64 bits. Ask how many words a string needs.

**What I say:** "For k up to 63, a `long` with `Long.parseLong(text, 2)` and `Long.bitCount`. For k = 1000, sixteen `long` values per string. A pair then costs sixteen xors and sixteen counts. In general that's O(n² · k / 64)."

**Nuance:** with exactly 64 digits, `Long.parseLong` throws an exception for texts that start with 1, because the value is above the largest `long`. `Long.parseUnsignedLong` accepts them.

#### Why is the check for 0 not inside the inner loop?

**What they are testing:** whether you think about the hottest line of the program.

**How to reason:** compare what the check costs with what it can save.

**What I say:** "Inside, it runs up to 2 · 10^8 times. Outside, it runs at most 20,000 times. The price is that I may finish one inner loop too many, at most 20,000 steps. That's nothing."

**Nuance:** whether an extra check is really slower depends on the compiler. The argument is that the simple version cannot be worse by more than one inner loop.

## 10. Follow-up questions the interviewer might ask

**"Print the pair too."**
Remember i and j when `best` gets smaller. That needs an `if` instead of `Math.min`. Start with the first pair, so that a pair is stored even if all distances are k. Same time and memory.

**"Find the largest distance instead."**
The same loop with the maximum, and an early stop at k. O(n²) time.

**"There are a million strings, but k is 20."**
Use the alternative: O(k · 2^k), about 21 million steps. Before that, check whether n is larger than 2^k. Then two strings must be equal, and the answer is 0 without any search. O(2^k) memory.

**"There are many strings, and I only want to know whether a pair with distance at most 2 exists."**
Cut each string into three pieces. Two differences can touch at most two pieces, so at least one piece is the same in both strings. Group the strings by each piece in turn, and compare only within a group. For random strings with k = 30, a piece has 10 bits, so a group holds about n / 1024 strings. That gives about 3 · n² / 2048 comparisons. In the worst case, all strings share a piece, and it is O(n²) again. O(n) memory.

**"Give me the sum of the distances over all pairs."**
Count by column, as in [[cses-counting-bits|Counting Bits]]. If a position has z zeros and n − z ones, then z · (n − z) pairs differ there. Add this up over all k positions. O(n · k) time, O(k) memory. No pairs are visited. For the minimum this does not work, because it needs whole pairs.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Sorting and comparing neighbours.** The first example gives 2 instead of 1.
- **Giving up on all pairs too early.** 2 · 10^8 sounds like too much. First ask what one step costs.
- **Mixing up closeness of numbers and closeness of strings.** 7 (`0111`) and 8 (`1000`) are neighbours as numbers, and they differ in all four positions.
- **Using the search over all words for k = 30.** 2^30 entries per array do not fit into the memory limit.

### Implementation mistakes

I ran or checked each of these mistakes on the first example, unless another input is named.

> [!MISTAKE] Reading the strings as decimal numbers
> `Integer.parseInt(text)` without the base reads `110111` as 110,111. The first example then gives 5 instead of 1. For strings of 30 characters it throws a `NumberFormatException`.

> [!MISTAKE] Starting the inner loop at 0
> Then each string is compared with itself, and the result is always 0.

- **Starting `best` with 0:** no distance is smaller, so the program always prints 0. Start with k.
- **Using `&` instead of `^`:** it counts the positions where both have a 1. The first example gives 0.
- **Leaving out the check for the owner** in the alternative: a line inside one area counts as a path, for example the step from `001` back to `000`. For `000` and `111` the result is 2 instead of 3.

## 12. Pattern recognition

**The pattern:** pack many yes/no values into one machine word, and let one instruction handle all of them. The number of steps stays quadratic, but the factor k disappears. This is often called **bit parallelism**.

**Signals in the problem statement:**

- Strings or rows of zeros and ones.
- A length limit slightly below 32 or 64.
- n² fits, but n² times the length does not.
- "Differ in how many positions": xor and count the ones.

**Related problems in this list:**

- [[nc-number-of-1-bits|Number of 1 Bits]]: counting the ones of a single number.
- [[cses-corner-subgrid-count|Corner Subgrid Count]]: packs rows of a grid into words and compares all pairs of rows with an AND.
- [[cses-counting-bits|Counting Bits (CSES)]]: counts by column. That is the trick for the sum of all distances.
- [[nc-rotting-oranges|Rotting Oranges]]: a breadth-first search from many starts at once, like the alternative here.
- [[cses-gray-code|Gray Code]]: walks through all strings with steps of Hamming distance 1.

**Takeaway:** if a quadratic solution is too slow by a factor of 30, look for 30 things that one instruction can do together.

## 13. 60-second revision card

**Key insight:** a string of up to 30 bits is an `int`. The distance of two strings is the number of ones in the xor of their numbers.

**Invariant:** `best` is the smallest distance among all pairs visited so far, or k at the start.

**Complexity:** O(n² + n · k) time, 2 · 10^8 cheap steps at most. O(n) memory.

**Code skeleton:**

```java title="Closest pair of bit strings"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String[] first = in.readLine().trim().split(" ");
        int[] a = new int[Integer.parseInt(first[0])];
        for (int i = 0; i < a.length; i++) a[i] = Integer.parseInt(in.readLine().trim(), 2);
        int best = Integer.parseInt(first[1]);
        for (int i = 0; i < a.length && best > 0; i++) {
            int current = a[i];
            for (int j = i + 1; j < a.length; j++) {
                best = Math.min(best, Integer.bitCount(current ^ a[j]));
            }
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- Base 2 when parsing.
- `best` starts with k, and j with i + 1.
- Sorting does not bring close strings together.
- Use `Integer.bitCount`, not your own loop.

**What to say in one breath:** "There are 2 · 10^8 pairs, so one pair must cost almost nothing. Since k is at most 30, each string is an `int`. Xor marks the positions that differ, and `bitCount` counts them. I keep the minimum over all pairs and stop at 0. For small k, a breadth-first search from all strings over the 2^k words is faster."
