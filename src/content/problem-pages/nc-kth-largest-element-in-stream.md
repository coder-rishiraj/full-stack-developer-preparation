---
problemId: nc-kth-largest-element-in-stream
title: Kth Largest Element In Stream
source: neetcode
sourceUrl: https://leetcode.com/problems/kth-largest-element-in-a-stream/
difficulty: easy
patterns: [heap, binary-search]
relatedLessons: [a7-top-k, a7-min-heap, c1-priorityqueue, a3-lower-upper-bounds, a3-counting-sort, a14-edge-cases]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

An admissions office receives test scores one after another. After each new score it wants to know the k-th highest score so far.

Write a class `KthLargest`:

- `KthLargest(int k, int[] nums)` stores k and the scores that are already there.
- `int add(int val)` adds one score and returns the k-th largest of all scores so far, the new one included.

"K-th largest" means the k-th position when all scores are written from high to low. Equal scores take one position each.

**Example 1**

`k = 3`, `nums = [4, 5, 8, 2]`

| Call | All scores, high to low | Returns |
|---|---|---|
| `add(3)` | 8, 5, **4**, 3, 2 | `4` |
| `add(5)` | 8, 5, **5**, 4, 3, 2 | `5` |
| `add(10)` | 10, 8, **5**, 5, 4, 3, 2 | `5` |
| `add(9)` | 10, 9, **8**, 5, 5, 4, 3, 2 | `8` |
| `add(4)` | 10, 9, **8**, 5, 5, 4, 4, 3, 2 | `8` |

In the second row, the two 5s take positions 2 and 3.

**Example 2**

`k = 4`, `nums = [7, 7, 7, 7, 8, 3]`. The calls `add(2)`, `add(10)`, `add(9)`, `add(9)` return `7`, `7`, `7`, `8`.

**What the problem statement guarantees**

- 0 ≤ `nums.length` ≤ 10^4, and 1 ≤ k ≤ `nums.length` + 1.
- All scores are between −10^4 and 10^4.
- `add` is called at most 10^4 times.

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. A version that works takes three minutes. The task is to find out how little you have to remember. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Write the version that keeps every score, and state the cost of one `add`.
3. Go through Example 1 on paper. After each call, cross out every score that can never be an answer again.
4. Look at what is left. How many scores are there?
5. Trace your class with `k = 1` and an empty array.

Open a hint only after two minutes without progress.

> [!HINT] Hint 1: a small nudge
> In Example 1, the scores 4, 5 and 8 are in the top three. Then a 3 arrives. Can this 3 ever be the third highest score, no matter what comes later?

> [!HINT] Hint 2: the kind of tool you need
> You keep a small group of the best scores. When a better one arrives, one member has to leave. Which one? You need a structure that shows you that member at once.

> [!HINT] Hint 3: almost the whole plan
> Keep the k best scores in a heap with the smallest on top. For a new score: add it, and if the heap now holds more than k, remove the top. The top that remains is the answer. Let the constructor use the same steps.

**Check yourself before revealing the walkthrough**

- [ ] My class returns 4, 5, 5, 8, 8 for Example 1
- [ ] It works for `k = 1` with an empty array
- [ ] It works for `k = 2` with `[0]` when the first new score is −1
- [ ] I can say how much memory it needs after a million calls

## 3. Interview script: understand the problem (≈3 min)

**Me:** After each `add`, I return the k-th largest of everything seen so far. Do equal scores count separately? With 8, 5, 5 and k = 3, is the answer 5?

**Interviewer:** Yes, 5. It's the position in the sorted list, not the third different value.

**Me:** Can the starting array hold fewer than k scores?

**Interviewer:** Yes. It can even be empty.

**Me:** Then there might be no k-th largest yet. When I look at the limits, k is at most the length plus one. So the array is at most one score short, and the first `add` fills the gap. Every call has an answer, but the constructor alone may not have one.

**Interviewer:** Correct. The constructor returns nothing, so that's fine.

**Me:** Are scores ever removed or corrected?

**Interviewer:** No, only added.

**Me:** That's helpful. If scores are only added, a score can only be pushed down in the ranking, never up. I'd like to use that. And how is it used: many calls, one at a time, with an answer after each?

**Interviewer:** Exactly. Up to 10^4 calls. You can't wait and process them together.

**Me:** Let me try the short array. `k = 2`, `nums = [0]`. `add(-1)`: the scores are 0, −1, so the second largest is −1. `add(1)`: 1, 0, −1, so 0. The answer went from −1 to 0. It can only go up.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ `nums.length` ≤ 10^4 | The array may be empty. The constructor must not read a smallest or largest score without a check. |
| 1 ≤ k ≤ `nums.length` + 1 | After the first `add`, there are always at least k scores. So `add` always has an answer. |
| −10^4 ≤ score ≤ 10^4 | Negative scores exist, so 0 and −1 can't stand for "no score". There are only 20,001 possible values. |
| At most 10^4 calls of `add` | At most 2 · 10^4 scores in total. One `add` with a full pass costs up to 2 · 10^4 steps, so all calls together about 2 · 10^8. That is near the limit of what feels fast. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal scores take separate positions | No sets. Duplicates must be kept. |
| Scores are never removed | A score that has dropped out of the top k never comes back. |
| An answer is needed after every call | I can't collect the scores and sort once at the end. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| One thread uses the object | Otherwise `add` would need a lock. |
| The caller's array stays unchanged | I read it in the constructor and keep no reference to it. |

### Edge cases I will keep in mind

- `k = 1` with an empty array: the first score is the answer at once.
- One score short, `k = 2` with `[0]`: the first `add` must keep a score even if it is small.
- Equal scores at the border: `k = 3` with `[5, 5]`, then 5, 6, 5.
- A new score that is too small to matter.
- The limits −10^4 and 10^4, both in the array and in `add`.

## 4. Think out loud: from first idea to best solution

Throughout, **n** is the length of `nums`, **m** is the number of `add` calls, and **s** is the number of scores stored at the moment, at most n + m.

### Approach 1: Keep everything, sort on every add

#### What I say out loud

> "The first version takes the statement literally. I store all scores in a list. `add` appends the new one, sorts the list and reads the k-th from the end. It's correct, and it sorts thousands of old scores again for every new one."

#### Intuition

In a list sorted from low to high, the largest score is at the last index, the second largest one before it, and so on. With s scores, the k-th largest is at index `s - k`. For k = 1 that is `s - 1`, the last index, so the formula fits.

#### Algorithm

1. Constructor: store k and copy `nums` into a list.
2. `add(val)`: append `val`, sort, return the element at index `size - k`.

#### Why it is correct

- The list always holds all scores seen so far, duplicates included.
- After sorting, index `size - k` has exactly k − 1 elements behind it, all at least as large. That is the k-th position from the top.
- The index is never negative, because after an `add` there are at least k scores.

#### Dry run

`k = 3`, `nums = [4, 5, 8, 2]`

| Call | List after sorting | Index size − k | Returns |
|---|---|---|---|
| `add(3)` | 2 3 4 5 8 | 2 | 4 |
| `add(5)` | 2 3 4 5 5 8 | 3 | 5 |
| `add(10)` | 2 3 4 5 5 8 10 | 4 | 5 |
| `add(9)` | 2 3 4 5 5 8 9 10 | 5 | 8 |
| `add(4)` | 2 3 4 4 5 5 8 9 10 | 6 | 8 |

#### Java code

```java title="Approach 1: keep everything, sort on every add"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

class KthLargest {
    private final int k;
    private final List<Integer> scores = new ArrayList<>();

    public KthLargest(int k, int[] nums) {
        this.k = k;
        for (int score : nums) {
            scores.add(score);
        }
    }

    public int add(int val) {
        scores.add(val);
        Collections.sort(scores);
        return scores.get(scores.size() - k);
    }
}
```

#### Time complexity

**O(s log s) per `add`** as a general bound for sorting s scores. The constructor is O(n).

In practice, Java's sort for objects notices parts that are already in order. After the first call only the last element is out of place, so a sort needs about s comparisons and not s log s. That is how the current implementation works, not a promise. With n = m = 10^4 random scores, I counted 150,368,051 comparisons in total. That is about 15,000 per call.

#### Space complexity

**O(n + m)**: every score ever seen, plus the memory that the sort uses.

#### The bridge to the next approach

> "The list was already sorted before the new score came. Sorting again finds that out the hard way. All I need is the place of one new score. In a sorted list, that's what binary search is for."

### Approach 2: Keep a sorted list and insert

#### What I say out loud

> "I sort once in the constructor. For each new score, binary search finds the position, and I insert it there. The search is fast. The insert moves everything behind it one place to the right, so one call is still O(s) in the worst case. But moving is cheap compared with sorting."

#### Intuition

Binary search halves the possible places with each comparison, so 20,000 scores need about 15. But an array has no free slot in the middle.

```text
before    2  3  4  5  5  8  9  10          add(4)
place           ^ index 2
after     2  3  4  4  5  5  8  9  10
                   ^ six scores moved one place to the right
```

Binary search found one of the 4s. The new 4 goes in front of it. For equal scores it doesn't matter who stands first.

#### Algorithm

1. Constructor: copy and sort.
2. `add(val)`: call `Collections.binarySearch`. If the value exists, it returns an index of it. If not, it returns `-(place) - 1`, so turn that back into `place`.
3. Insert `val` at that place and return the element at index `size - k`.

#### Why it is correct

**Invariant:** the list is sorted before and after each call.

- The place that binary search gives has only values ≤ `val` before it and only values ≥ `val` from there on. Inserting there keeps the order.
- So the index `size - k` has the same meaning as in Approach 1.

#### Dry run

`k = 3`. The constructor makes the list 2 4 5 8.

| Call | Result of the search | Place | Scores moved | List after | Returns |
|---|---|---|---|---|---|
| `add(3)` | −2 | 1 | 3 | 2 3 4 5 8 | 4 |
| `add(5)` | 3 | 3 | 2 | 2 3 4 5 5 8 | 5 |
| `add(10)` | −7 | 6 | 0 | 2 3 4 5 5 8 10 | 5 |
| `add(9)` | −7 | 6 | 1 | 2 3 4 5 5 8 9 10 | 8 |
| `add(4)` | 2 | 2 | 6 | 2 3 4 4 5 5 8 9 10 | 8 |

In the first row, −2 means "not found, belongs at 1", since −(1) − 1 = −2.

#### Java code

```java title="Approach 2: sorted list with binary insertion"
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

class KthLargest {
    private final int k;
    private final List<Integer> sorted = new ArrayList<>();

    public KthLargest(int k, int[] nums) {
        this.k = k;
        for (int score : nums) {
            sorted.add(score);
        }
        Collections.sort(sorted);
    }

    public int add(int val) {
        int place = Collections.binarySearch(sorted, val);
        if (place < 0) {
            place = -place - 1;     // not found: this is where it belongs
        }
        sorted.add(place, val);     // moves everything behind it
        return sorted.get(sorted.size() - k);
    }
}
```

#### Time complexity

**O(log s) to search and O(s) to insert**, so O(s) per `add` in the worst case. The constructor is O(n log n).

With the same random scores as before, all searches together needed 131,836 comparisons, but the inserts moved 75,139,652 scores. The moves are now the whole cost. If every new score is smaller than all others, it is 149,995,000 moves.

#### Space complexity

**O(n + m)**, as before.

#### The bridge to the next approach

> "I'm keeping scores that can't matter any more. Once k scores are at least as large as some score, that score is outside the top k. New scores only push it further down. So I can throw it away for good and keep k scores."

> "That already helps if k is small: a sorted list of k scores costs O(k) per call. But k can be 10^4. So what do I do with those k scores? I read the smallest one, because that's the k-th largest. I remove the smallest when a better score arrives. And I add. I never ask for the order of the others. A min-heap does these three things, and no more."

### Approach 3: Min-heap with the k best scores (recommended)

#### What I say out loud

> "I keep only the k largest scores, in a min-heap, so the smallest of them is on top. That top is the k-th largest. When a new score comes, I add it. If there are now k + 1 scores, I remove the top, which is the weakest. Then I return the new top."

> "It may sound odd to use a min-heap for a question about the largest. But the member I need to see is the one at the border, and among the k largest that's the smallest."

#### Intuition

Think of k chairs for the best applicants. A newcomer doesn't compete with the best one, but with the weakest one who has a chair.

A **min-heap** is a tree in which every parent is at most as large as its children. So the smallest value is always at the top, and the rest is only loosely ordered. Adding a value and removing the top each follow one path through the tree. With k values there are about log₂ k levels.

```mermaid title="add(9) in Example 1: the heap before, with the extra score, and after"
flowchart TD
    subgraph P1["before: k = 3 scores"]
        A["5"] --> B["10"]
        A --> C["8"]
    end
    subgraph P2["9 was added: one too many"]
        D["5"] --> E["9"]
        D --> F["8"]
        E --> G["10"]
    end
    subgraph P3["top 5 removed"]
        H["8"] --> I["9"]
        H --> J["10"]
    end
    P1 --> P2 --> P3
```

Notice the top: 5 was the third largest, and now it's 8. The 5 is gone and will never be needed again. The lesson [[a7-top-k|Top-K Pattern]] uses the same idea for many other rankings.

#### Algorithm

1. `keep(score)`: add the score to the heap. If the size is larger than k, remove the top.
2. Constructor: call `keep` for every score in `nums`.
3. `add(val)`: call `keep(val)` and return the top.

#### Why it is correct

**Invariant:** the heap holds the k largest scores seen so far, or all of them if there are fewer than k.

- **Fewer than k scores before:** the new one is added and nothing is removed. The heap holds all scores.
- **Exactly k before:** among the old top k and the new score, the smallest one is removed. Every score that was thrown away earlier is at most as large as the k that were kept then. The smallest score in the heap never goes down after that. So no old score is missing from the top k.
- **The answer:** after an `add` there are at least k scores, so the heap has exactly k. The top is the smallest of the k largest, which is the k-th largest.

**The 25-second version to say to the interviewer:**

> "The heap holds the k largest scores so far, with the smallest on top. A score that falls out has k scores above or equal to it, and since nothing is ever removed from the stream, it can never come back. After an add there are always at least k scores, so the top is the k-th largest. One add is at most one insert and one removal, O(log k)."

#### Dry run

`k = 3`, `nums = [4, 5, 8, 2]`. The heap is written level by level, as Java stores it.

| Step | Heap after adding | Removed | Heap after | Returns |
|---|---|---|---|---|
| constructor: 4 | 4 | – | 4 | |
| constructor: 5 | 4 5 | – | 4 5 | |
| constructor: 8 | 4 5 8 | – | 4 5 8 | |
| constructor: 2 | 2 4 8 5 | 2 | 4 5 8 | |
| `add(3)` | 3 4 8 5 | 3 | 4 5 8 | 4 |
| `add(5)` | 4 5 8 5 | 4 | 5 5 8 | 5 |
| `add(10)` | 5 5 8 10 | 5 | 5 10 8 | 5 |
| `add(9)` | 5 9 8 10 | 5 | 8 9 10 | 8 |
| `add(4)` | 4 8 10 9 | 4 | 8 9 10 | 8 |

The 3 and the last 4 are too weak: they come in and leave in the same step. That needs no special case.

#### Java code

```java title="Approach 3: min-heap of size k (recommended)"
import java.util.PriorityQueue;

class KthLargest {
    private final int k;
    private final PriorityQueue<Integer> best = new PriorityQueue<>(); // the k largest, smallest on top

    public KthLargest(int k, int[] nums) {
        this.k = k;
        for (int score : nums) {
            keep(score);
        }
    }

    public int add(int val) {
        keep(val);
        return best.peek();
    }

    private void keep(int score) {
        best.offer(score);
        if (best.size() > k) {
            best.poll();            // the weakest of k + 1 leaves for good
        }
    }
}
```

#### Time complexity

**O(log k) per `add`**, in the worst case: one `offer` and at most one `poll` on a heap of at most k + 1 scores. The array inside `PriorityQueue` sometimes has to grow, but only until it has room for k + 1 scores. Spread over the calls, this adds a constant amount. The constructor is **O(n log k)**.

For the 10^4 random calls from above, the heap needed 76,825 comparisons with k = 10, and 309,785 with k = 5000. The list versions needed 75 and 150 million steps.

#### Space complexity

**O(k)**, however long the stream gets. For a stream without an end this matters more than the time.

#### The bridge to the alternative

> "O(log k) is a very good answer for any kind of score. One fact in the statement is still unused: there are only 20,001 different scores. And I noticed that the answer never goes down. Together they allow something without a heap."

### Alternative: Count the scores and move a border upwards

Useful when the scores are whole numbers from a small, known range and `add` has to be as cheap as possible. It does not work for arbitrary numbers.

#### What I say out loud

> "I keep one counter per possible score and a border: the current k-th largest. I also keep how many scores are at or above the border. After a new score, I ask whether I can give up all scores exactly at the border and still have k. While I can, the border moves up. It never moves down, so all moves together are at most 20,000."

#### Intuition

Adding scores can only raise the k-th largest. So a pointer that only moves upwards can follow it.

```text
k = 3, scores 2 3 4 5 8, add(5)

score      2  3  4  5  6  7  8
count      1  1  1  2  0  0  1
border           ^               at or above it: 1 + 2 + 1 = 4
without the 4 there are 3 left, still k: move up
border              ^            at or above it: 2 + 1 = 3
without the two 5s there is 1 left, fewer than k: stop
```

The border stops at 5, the third largest score.

#### Algorithm

1. `count` has 20,001 entries; score v is at index `v + 10,000`. `border = 0` is the lowest score, `atLeast = 0`.
2. `keep(score)`: raise its counter. If its index is at or above `border`, raise `atLeast`.
3. While `atLeast - count[border] >= k`: subtract that counter from `atLeast` and raise `border`.
4. `add(val)`: call `keep(val)` and return `border - 10,000`.

#### Why it is correct

**Invariant:** `atLeast` is the number of scores with an index at or above `border`. Once there are k scores, it is at least k.

- When the loop stops, at least k scores are at or above `border`, but fewer than k are above it. This is exactly what "border is the k-th largest" means.
- With fewer than k scores the loop doesn't run, and the border waits at the bottom. No score can be missed there.
- The loop cannot run past the largest score, because above it there are 0 scores, and k is at least 1.

#### Dry run

`k = 3`, `nums = [4, 5, 8, 2]`. The border is written as a score.

| Step | Border before | atLeast after counting | Border after | atLeast after | Returns |
|---|---|---|---|---|---|
| constructor: 4 | −10000 | 1 | −10000 | 1 | |
| constructor: 5 | −10000 | 2 | −10000 | 2 | |
| constructor: 8 | −10000 | 3 | 4 | 3 | |
| constructor: 2 | 4 | 3 | 4 | 3 | |
| `add(3)` | 4 | 3 | 4 | 3 | 4 |
| `add(5)` | 4 | 4 | 5 | 3 | 5 |
| `add(10)` | 5 | 4 | 5 | 4 | 5 |
| `add(9)` | 5 | 5 | 8 | 3 | 8 |
| `add(4)` | 8 | 3 | 8 | 3 | 8 |

In the third row the border jumps over 10,004 empty scores. This long walk happens once.

#### Java code

```java title="Alternative: count the scores and move a border"
class KthLargest {
    private static final int LIMIT = 10_000;        // scores are between -LIMIT and LIMIT

    private final int k;
    private final int[] count = new int[2 * LIMIT + 1];
    private int border = 0;                         // index of the k-th largest score
    private int atLeast = 0;                        // how many scores are at or above the border

    public KthLargest(int k, int[] nums) {
        this.k = k;
        for (int score : nums) {
            keep(score);
        }
    }

    public int add(int val) {
        keep(val);
        return border - LIMIT;
    }

    private void keep(int score) {
        int index = score + LIMIT;
        count[index]++;
        if (index >= border) {
            atLeast++;
        }
        while (atLeast - count[border] >= k) {      // k scores remain even without this one
            atLeast -= count[border];
            border++;
        }
    }
}
```

#### Time complexity

**O(n + m + V) for the constructor and all calls together**, where V = 20,001 is the number of possible scores. Apart from the loop, `keep` is constant. The loop raises `border` each time, and it can do so at most V − 1 times in the life of the object. A single call can take O(V). Averaged over many calls the cost is constant; this is called **amortized** O(1).

#### Space complexity

**O(V)**: 20,001 counters, even for k = 1.

## 5. Comparison table

n = length of `nums`, m = number of `add` calls, s = scores stored so far (up to n + m), V = number of possible scores (20,001). No approach depends on chance. The times are per `add`.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort on every add | O(s log s) | O(s log s) | O(n + m) |
| 2. Sorted list, binary insertion | O(s) | O(s) | O(n + m) |
| 3. Min-heap of size k | O(log k) | O(log k) | O(k) |
| Alternative: counters and a border | O(1) amortized | O(V) for one call, O(n + m + V) for all | O(V) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort on every add | Three lines, right by definition | Repeats almost all of its work | As the baseline |
| 2. Sorted list, binary insertion | Can answer for any k at once | Moves up to s scores, keeps all scores | If k changes from call to call and there are few scores |
| 3. Min-heap of size k | Fast for every k, memory does not grow | Knows only this one k | The answer |
| Alternative: counters and a border | Cheapest per call, no objects | Only for a small range of whole numbers | Very many calls with bounded scores |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the min-heap of size k. On the way, say the reason out loud: a score that has left the top k never returns.

**Is it optimal?** For arbitrary scores it is hard to do much better. If each `add` cost far less than log k comparisons, you could sort with it: fill the heap with k numbers, then push very large ones, and the answers come out in sorted order. So sorting k numbers would become too cheap, and comparison sorting is known to need about k log k comparisons. With a small range of whole numbers this argument does not apply, and the counters win.

**When another one is better:** if the office asks for a different k every time, the heap can't help, but a sorted list can. If there are millions of scores between 0 and 100, use the counters.

**When to stop:** after the heap version, traced once with too few starting scores. Mention the counters in one sentence if there is time.

## 7. Interview script: code it and test it

### What I say while coding

> "Two fields: k, and a `PriorityQueue` of `Integer`. Java's default order puts the smallest on top, and that's what I want here."

> "The constructor and `add` do the same thing with a score, so I write one private method, `keep`. If I put only the first k scores into the heap by hand, I'd have two versions of the same rule."

> "`keep`: offer, then if the size is above k, poll. I add first and remove second. Then the new score takes part in the comparison and leaves again if it is the weakest."

> "`add` calls `keep` and returns `peek`. The heap can't be empty here, since I have added a score and k is at least 1."

### Testing out loud

**Normal case:** `k = 3`, `[4, 5, 8, 2]`. After the constructor the heap holds 4, 5, 8. `add(3)`: the 3 leaves, return 4. `add(5)`: the 4 leaves, return 5. `add(10)`: a 5 leaves, 5, 8, 10 stay, return 5. `add(9)`: the other 5 leaves, return 8. `add(4)`: the 4 leaves, return 8. Correct.

**Empty array:** `k = 1`, `[]`. The constructor does nothing. `add(-3)`: return −3. `add(-2)`: −3 leaves, return −2. `add(-4)`: −4 leaves, return −2. `add(0)`: return 0. `add(4)`: return 4. Correct.

**One score short:** `k = 2`, `[0]`. `add(-1)`: the heap holds −1 and 0, nothing leaves, return −1. `add(1)`: −1 leaves, return 0. `add(-2)`: return 0. `add(-4)`: return 0. `add(3)`: 0 leaves, return 1. Correct.

**Equal scores at the border:** `k = 3`, `[5, 5]`. `add(5)`: three 5s, return 5. `add(6)`: one 5 leaves, return 5. `add(5)`: one 5 leaves, return 5. Correct.

**A score too small to matter:** that was `add(3)` in the first case. The heap is the same before and after.

**The limits:** `k = 2`, `[-10000, 10000]`. `add(10000)`: −10000 leaves, return 10000. `add(-10000)`: it leaves at once, return 10000. `add(10000)`: return 10000. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Duplicates, short starting array, no removals |
| Example by hand | 2 min | Example 1 with scores crossed out |
| First ideas | 3 min | Sort every time, sorted list; what each repeats |
| Key fact | 3 min | Out of the top k means out for good |
| Code | 5 min | Approach 3 |
| Trace | 4 min | Example 1 and one with a missing score |
| Follow-ups | 10 min | Changing k, removals, several machines |
| Reserve | the rest | Challenges, or a second problem |

**Where the time should go:** the class is short. Use the time for the argument about throwing scores away, and for the follow-ups. They show whether you know what the heap can't do.

**If you get stuck:**

1. Write the sorted list first. It answers every call correctly, and you have something that runs.
2. Take a small k, such as 2, and a stream on paper. Cross out what you don't need. The two scores that remain show you the size of the structure.
3. If you can't decide between min-heap and max-heap, ask which element you want to remove next. That one has to be on top.

## 9. Interviewer challenges

### About the design

#### Why a min-heap, when the question is about the largest?

**What they are testing:** whether you can derive the direction or only remember it.

**How to reason:** list the operations on the k kept scores, and see which element they touch.

**What I say:** "I keep the k largest, and I need the smallest of them twice: it's the answer, and it's the one that leaves. So it has to be on top. With a max-heap of size k, the top would be the best score. I tried it with Example 1: it removes the best one each time and returns 4 for all five calls."

**Nuance:** a max-heap of all scores also contains the answer, but k − 1 scores are above it. You'd have to take them out and put them back for every call.

#### May I compare with the top first and skip the insert?

**What they are testing:** whether you see the condition that this shortcut needs.

**How to reason:** the shortcut says "not larger than the top, so it can't matter". When is that false?

**What I say:** "Yes, but only when the heap is full. Then a score that is not larger than the top can be ignored with one comparison. If the heap is not full, every score must go in. Without that check, `k = 2`, `[0]`, `add(-1)` returns 0 instead of −1. For an empty array, `peek` returns `null` and the comparison crashes."

**Nuance:** on random data most scores are ignored after a while, so the shortcut saves time. It doesn't change the worst case: if the scores rise all the time, each one goes in.

### About memory

#### The stream has a billion scores. What does your object hold?

**What they are testing:** whether you noticed the largest advantage of the heap.

**How to reason:** look at the largest size that the heap can have.

**What I say:** "At most k + 1 scores, no matter how many have come. The two list versions keep everything, so they'd grow without a limit. In Java each `Integer` is an object, so for a large k I might write the heap on an `int` array to save memory. The number of elements stays k."

**Nuance:** if k itself grows with the stream, for example "the top 1 percent", this no longer holds. Then you need a different structure.

## 10. Follow-up questions the interviewer might ask

**"What if k can change between the calls?"**
If k gets smaller, remove from the top until k scores are left: O(log k) for each one. If it gets larger, the missing scores were thrown away, so the heap can't answer. Then keep all scores in a balanced search tree that stores subtree sizes, as on the page [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]. Every operation is O(log s), and the memory is O(s).

**"What if scores can be withdrawn?"**
Then a score outside the top k can come back, so nothing may be thrown away. Use two heaps: the k best with the smallest on top, and the rest with the largest on top. A withdrawn score is marked in a map and removed when it reaches the top of its heap. An operation is O(log s) amortized, plus the expected O(1) of the map. The memory is O(s).

**"Return all k best scores, not only the k-th."**
They are all in the heap. Copying them takes O(k), and O(k log k) if they must be in order. Copy first, so that the heap stays intact.

**"The scores arrive on ten machines."**
Each machine keeps its own heap of k. A score that is not in the top k of its own machine can't be in the top k overall. So a coordinator collects at most 10 · k scores and picks from them: O(p · k · log k) time for p machines and O(k) memory in its own heap.

**"Report the median instead of the k-th largest."**
The position now moves with the number of scores. Two heaps that meet in the middle solve it in O(log s) per call and O(s) memory: [[nc-find-median-from-data-stream|Find Median from Data Stream]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting different values instead of positions.** With a `TreeSet` that keeps k values, Example 1 returns 4, 4, 5, 8, 8. The second answer is wrong, because the two 5s count as one.
- **Not noticing that the starting array can be too short.** The limit k ≤ n + 1 tells you so.
- **Saying that the heap is sorted.** Only the top is in a known place. After `add(10)` the heap is stored as 5 10 8.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] Not trimming the heap in the constructor
> Adding all of `nums` and trimming only in `add`, with one `poll` per call, leaves too many scores in the heap. Example 1 has four starting scores and k = 3, so the heap stays one too large. It returns 3, 4, 5, 5, 5 instead of 4, 5, 5, 8, 8.

> [!MISTAKE] Removing before adding
> If a full heap polls first and then offers, a strong score leaves even when the new one is weaker. Example 1 returns 3, 5, 5, 8, 4. The last call throws out an 8 to make room for a 4.

- **Skipping a score because it is not above the top, without checking the size.** `k = 2`, `[0]` returns 0, 1, 1, 1, 3 for the calls −1, 1, −2, −4, 3. The right answers are −1, 0, 0, 0, 1.
- **Reading index `k - 1` of a list sorted from low to high.** That is the k-th smallest. Example 1 returns 4 every time, so the first answer looks right.
- **Ignoring the encoding of `binarySearch`.** For a missing value the result is `-(place) - 1`. Using `-place` puts the 3 one position too far, and Example 1 begins with 3 instead of 4.

## 12. Pattern recognition

**The pattern:** keep the k best items of a stream in a heap whose top is the weakest of them.

**Signals in the problem statement:**

- "K-th largest", "top k" or "k best", with new items arriving over time.
- Items are only added, never removed.
- An answer is needed after every item, or memory is limited.

**Related problems in this list:**

- [[nc-kth-largest-element-in-array|Kth Largest Element in an Array]]: the same question asked once, with all numbers available. That allows other methods.
- [[nc-k-closest-points-to-origin|K Closest Points to Origin]]: the k smallest by a computed distance, so the heap is turned around.
- [[nc-top-k-frequent-elements|Top K Frequent Elements]]: the ranking is a count.
- [[nc-find-median-from-data-stream|Find Median from Data Stream]]: a stream in which the wanted position moves.
- [[nc-last-stone-weight|Last Stone Weight]]: a heap that is asked for its largest value in every round.

**Takeaway:** to keep the k largest, put the smallest of them on top. It is both the answer and the next one to leave.

## 13. 60-second revision card

**Key insight:** a score that drops out of the top k never comes back. So k scores are enough.

**Invariant:** the min-heap holds the k largest scores so far, or all of them if there are fewer than k.

**Complexity:** O(log k) per `add`, O(n log k) for the constructor, O(k) memory.

**Code skeleton:**

```java title="Kth largest in a stream, the whole class in short form"
import java.util.PriorityQueue;

class KthLargest {
    private final int k;
    private final PriorityQueue<Integer> best = new PriorityQueue<>();

    public KthLargest(int k, int[] nums) {
        this.k = k;
        for (int score : nums) keep(score);
    }

    public int add(int val) {
        keep(val);
        return best.peek();
    }

    private void keep(int score) {
        best.offer(score);
        if (best.size() > k) best.poll();
    }
}
```

**Main traps:**

- Min-heap, not max-heap.
- The starting array may have fewer than k scores, or none.
- Trim the heap in the constructor too.
- Add first, then remove.

**What to say in one breath:** "I keep the k largest scores in a min-heap. Each new score goes in, and if there are more than k, the smallest leaves. It can never matter again, because scores are only added. The top is the k-th largest: O(log k) per call and O(k) memory."
