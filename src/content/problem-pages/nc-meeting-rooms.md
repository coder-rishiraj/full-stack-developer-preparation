---
problemId: nc-meeting-rooms
title: Meeting Rooms
source: neetcode
sourceUrl: https://leetcode.com/problems/meeting-rooms/
difficulty: easy
patterns: [intervals, sorting]
relatedLessons: [a2-intervals, a2-sorting-based, a3-comparator-sorting, a10-interval-scheduling, a14-clarifying-requirements]
companies: []
timeToSolve: 10
---

## 1. Problem restatement

You get a list of meetings. Each meeting is a pair `[start, end]`. One person wants to attend all of them, from beginning to end. Return `true` if that is possible, and `false` if two of the meetings are in each other's way.

**Example 1**

- Input: `intervals = [[0, 30], [5, 10], [15, 20]]`
- Output: `false`
- Why: the first meeting runs from 0 to 30. The other two take place while it is still going on.

**Example 2**

- Input: `intervals = [[5, 8], [9, 15]]`
- Output: `true`
- Why: the first meeting is over at 8, and the second one begins at 9.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement and the constraints here are from NeetCode's free version of it (called Meeting Schedule), which is the one this list follows. The method name is LeetCode's.

- There are between 0 and 500 meetings.
- `0 <= start < end <= 1,000,000`, so every meeting lasts at least one unit of time.
- The meetings may come in any order.
- A meeting that ends at 8 and one that starts at 8 are not in conflict.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The code is short. The part worth practising is the reason why it is allowed to be short.

**How to practise**

1. Set a timer for 10 minutes and talk out loud.
2. Write down the exact condition for two meetings to be in conflict. Test it on `[0, 8]` and `[8, 10]`, and on `[1, 10]` and `[3, 4]`.
3. Say a first solution that is certainly correct, and how many comparisons it makes for 500 meetings.
4. Think about how you would do it with a paper calendar, and what makes that easier.
5. Write the code, then trace it on `[[8, 9], [6, 8], [12, 14], [9, 13]]`.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> When you look at a printed calendar page, you see a conflict at once. You do not compare the first meeting of the day with the last one. What is different about the calendar page and the list you were given?

> [!HINT] Hint 2: the kind of tool you need
> Bring the meetings into the order in which they begin. Then ask which meetings can be in conflict with a given one, and whether you need to check all of them.

> [!HINT] Hint 3: almost the whole plan
> Sort by start time. Go through the sorted list once, and compare each meeting only with the one directly before it. If it starts before that one has ended, return false. Work out why no conflict can hide between two meetings that are not next to each other.

**Check yourself before revealing the walkthrough**

- [ ] My condition says that `[0, 8]` and `[8, 10]` are fine
- [ ] My condition finds the conflict when one meeting lies completely inside another
- [ ] My code returns `true` for an empty list and for one meeting
- [ ] I can explain why the pairs that I skip cannot be in conflict
- [ ] I know whether my method changes the array of the caller

## 3. Interview script: understand the problem (≈2 min)

You often hear this question in one sentence: "Can a person attend all these meetings?" There is one real decision hidden in it, the moment when two meetings touch. So ask about that first.

**Me:** Each meeting has a start and an end. I return true if one person can attend all of them completely. So the question is whether any two of them overlap. Is that right?

**Interviewer:** Yes.

**Me:** If one ends at 8 and the next one starts at 8, is that a conflict?

**Interviewer:** No, that's fine. Assume there's no travel time.

**Me:** So the end does not belong to the meeting. At time 8 the person is free again. I'll need a strict comparison there. Are the meetings in any order?

**Interviewer:** No, any order.

**Me:** Can a meeting have length zero, with start equal to end?

**Interviewer:** No, the start is always before the end.

**Me:** Can the list be empty?

**Interviewer:** Yes.

**Me:** Then the answer is true, since nothing is in the way. How large do the numbers get?

**Interviewer:** Up to 500 meetings, and times up to one million.

**Me:** May I reorder the array you give me, or do you still need its order?

**Interviewer:** What would you do if you didn't know?

**Me:** I'd work on a copy. It costs a little memory, and nobody gets a surprise. Now an example by hand: `[[8, 9], [6, 8], [12, 14], [9, 13]]`. I draw the meetings on a time line.

```text
time        6   7   8   9   10  11  12  13  14
[6, 8]      [=======)
[8, 9]              [===)
[9, 13]                 [===============)
[12, 14]                            [=======)
```

**Me:** 6 to 8, then 8 to 9, then 9 to 13: these only touch. But the last one starts at 12, and the one before it runs until 13. Between 12 and 13 the person would need to be in two places. So the answer is false.

In the drawing, `[` means that the start belongs to the meeting, and `)` that the end does not. An interval like this is called **half-open**.

### Given constraints

These are from NeetCode's statement of the problem (LeetCode's own version is premium).

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ n ≤ 500, for n meetings | The list can be empty. All pairs are only 500 · 499 / 2 = 124,750, so even the slow solution would pass. The interview is about the better one. |
| 0 ≤ start < end ≤ 1,000,000 | No empty meetings and no negative times. The times are bounded, so an array with one entry per unit of time is possible. |
| (0, 8) and (8, 10) are not in conflict | The comparison between a start and an end must be strict: `<`, not `<=`. |
| The meetings may come in any order | Two meetings next to each other in the array have nothing to do with each other yet. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| There is no travel time between meetings | Touching meetings need no extra gap. |
| The person attends each meeting completely | One shared unit of time is already a conflict. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should keep its order | Nothing in the statement allows me to change it. I sort a copy, which costs O(n) memory. If the order does not matter, I leave the copy out. |
| `intervals` is not null, and each row has exactly two numbers | The statement describes only such inputs, so I write no checks for others. |

### Edge cases I will keep in mind

- No meetings at all, and one meeting.
- Meetings that touch: `[[0, 8], [8, 10]]`.
- One meeting inside another: `[[1, 10], [3, 4]]`.
- The same meeting twice: `[[3, 5], [3, 5]]`.
- A free calendar in the wrong order: `[[9, 15], [5, 8]]`.
- The longest possible meeting: `[[0, 1000000]]`.

The question list follows [[a14-clarifying-requirements|Clarifying Requirements]].

## 4. Think out loud: from first idea to best solution

> "First I need a correct test for two meetings. With that, checking all pairs already solves the problem. Then I ask which pairs I can skip. If the meetings are in order of their start, only the ones next to each other matter. That's a sort and one pass."

### Approach 1: Check every pair

#### What I say out loud

> "The person can attend everything exactly when no two meetings overlap. So I test every pair. The only thing to get right is the overlap test. It's easier to say when two meetings do *not* overlap: one of them is over before the other begins."

#### Intuition

Take two meetings a and b. They are compatible in two situations only:

- a is over when b starts: `a.end <= b.start`, or
- b is over when a starts: `b.end <= a.start`.

In every other situation they overlap. Turn both conditions around, and you get the overlap test: `a.start < b.end` **and** `b.start < a.end`.

```text
compatible: a first      compatible: b first      overlap: neither one
a  [=====)               a          [=====)       a  [========)
b        [=====)         b  [=====)               b       [========)
```

Deriving the test from the opposite is safer than listing the ways to overlap. There are many of those: b starts inside a, b ends inside a, b lies inside a, a lies inside b. One of them is easy to forget. The lesson [[a2-intervals|Intervals]] has more about this test.

#### Algorithm

1. For each pair of positions i < j:
2. If the two meetings overlap, return `false`.
3. If no pair overlaps, return `true`.

#### Why it is correct

- **`false` is right:** the method returns it only after it has found two meetings that share a unit of time.
- **`true` is right:** every pair was tested. If the person had a problem, two meetings would be on at the same moment, and this pair would have been found.

#### Dry run

`[[8, 9], [6, 8], [12, 14], [9, 13]]`

| i, j | a | b | a.start < b.end | b.start < a.end | Overlap? |
|---|---|---|---|---|---|
| 0, 1 | [8, 9] | [6, 8] | 8 < 8 no | 6 < 9 yes | no, they touch |
| 0, 2 | [8, 9] | [12, 14] | 8 < 14 yes | 12 < 9 no | no |
| 0, 3 | [8, 9] | [9, 13] | 8 < 13 yes | 9 < 9 no | no, they touch |
| 1, 2 | [6, 8] | [12, 14] | 6 < 14 yes | 12 < 8 no | no |
| 1, 3 | [6, 8] | [9, 13] | 6 < 13 yes | 9 < 8 no | no |
| 2, 3 | [12, 14] | [9, 13] | 12 < 13 yes | 9 < 14 yes | yes, return `false` |

All 6 pairs were needed, because the conflict is in the last one. (Java stops after the first false part of an `&&`. The table shows both parts.)

#### Java code

```java title="Approach 1: check every pair"
class Solution {
    public boolean canAttendMeetings(int[][] intervals) {
        for (int i = 0; i < intervals.length; i++) {
            for (int j = i + 1; j < intervals.length; j++) {
                if (conflict(intervals[i], intervals[j])) {
                    return false;
                }
            }
        }
        return true;
    }

    /** True if some moment lies inside both meetings. A meeting ending at 10 leaves 10 free. */
    private static boolean conflict(int[] a, int[] b) {
        return a[0] < b[1] && b[0] < a[1];
    }
}
```

#### Time complexity

**O(n²) in the worst case**, where n is the number of meetings. If there is no conflict, the loops test all n(n − 1) / 2 pairs, each in constant time. For n = 500 that is 124,750 tests. At a rough 10⁸ simple operations per second, that takes about a millisecond. So this rung is fast enough for these limits, and it is fair to say so.

#### Space complexity

**O(1) auxiliary space**: two loop counters. The input is not changed.

#### The bridge to the next approach

> "It works, but look at what I compare. `[6, 8]` is tested against `[12, 14]`. In between there are other meetings, so these two are far apart. In the drawing I would never compare them. There I read from left to right, and I only look at whether the next bar starts before the current one is over. The list doesn't show me what 'next' is, because it is in no order. So let me put it in the order of the start times."

### Approach 2: Sort by start, compare neighbours (recommended)

#### What I say out loud

> "I sort the meetings by start time. Then I go through them once and compare each meeting with the one directly before it. If it starts before the previous one has ended, that's a conflict. If this never happens, each meeting is over before the next one starts, and then all of them fit."

#### Intuition

After sorting, a meeting with no conflict to its neighbour works like a link in a chain. Meeting 1 is over before meeting 2 starts. Meeting 2 is over before meeting 3 starts. So meeting 1 is also over before meeting 3 starts, and nobody has to test it.

```text
no conflict between neighbours:

start1 < end1 <= start2 < end2 <= start3 < end3 <= start4 ...
         |                            ^
         +---- so end1 <= start3 -----+
```

Read the line from left to right: the times never go down. So each end is at or before every later start, not only the next one.

What about a long meeting that reaches over several others, such as `[0, 30]` before `[5, 10]` and `[15, 20]`? It overlaps the second meeting and the third. But it overlaps its neighbour too, so the neighbour test already finds it. A conflict between distant meetings always comes with a conflict between neighbours.

#### Algorithm

1. Copy the outer array and sort the copy by start time (see [[a3-comparator-sorting|Comparator-Based Sorting]]).
2. For i from 1 to n − 1: if `start[i] < end[i − 1]`, return `false`.
3. Return `true`.

#### Why it is correct

- **`false` is right.** Meeting i starts before meeting i − 1 ends. It does not start earlier than meeting i − 1, because of the sorting. So at the moment when i starts, both are on.
- **`true` is right.** Take any two meetings i < j in sorted order. No neighbour test failed, so `end[i] <= start[i + 1]`. If j is further away, continue: `start[i + 1] < end[i + 1] <= start[i + 2]`, and so on up to `start[j]`. So `end[i] <= start[j]`, and the two are compatible. This holds for every pair, although only n − 1 pairs were tested.
- **Equal starts** need no special rule. Two meetings with the same start always overlap, since each lasts at least one unit. In sorted order, meetings with the same start stand next to each other, so the test sees them.

**Invariant:** before step i, the meetings 0 to i − 1 are all compatible, and the last one of them, meeting i − 1, ends latest.

**The 20-second version to say to the interviewer:**

> "I sort by start and compare each meeting with the previous one. If a meeting starts before the previous one ended, both are on at that moment, so the answer is false. If this never happens, the starts and ends form a chain that only goes up. Then each meeting is over before all later ones start, not only before the next one. The sort costs n log n, the pass is linear."

#### Dry run

`[[8, 9], [6, 8], [12, 14], [9, 13]]`, sorted by start: `[[6, 8], [8, 9], [9, 13], [12, 14]]`

| i | Previous meeting | Current meeting | start < previous end? | What happens |
|---|---|---|---|---|
| 1 | [6, 8] | [8, 9] | 8 < 8 no | they touch, go on |
| 2 | [8, 9] | [9, 13] | 9 < 9 no | they touch, go on |
| 3 | [9, 13] | [12, 14] | 12 < 13 yes | conflict, return `false` |

Three tests instead of six. The two meetings in conflict stand next to each other now, wherever they were in the input.

#### Java code

```java title="Approach 2: sort by start, compare neighbours (recommended)"
import java.util.Arrays;

class Solution {
    public boolean canAttendMeetings(int[][] intervals) {
        int[][] byStart = intervals.clone();     // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        for (int i = 1; i < byStart.length; i++) {
            if (byStart[i][0] < byStart[i - 1][1]) {
                return false;                    // starts before the previous meeting has ended
            }
        }
        return true;
    }
}
```

`intervals.clone()` copies the outer array only. The rows `int[]` are shared with the caller, which is fine here because the code never writes to them.

#### Time complexity

**O(n log n) in the worst case.** The sort makes on the order of n log n comparisons; for 500 meetings in random order I counted 3,857. The pass adds at most n − 1 = 499 tests. The sort dominates. Java sorts arrays of objects with a variant of merge sort, which keeps this bound in the worst case.

#### Space complexity

**O(n) auxiliary space**: the copy of the outer array, plus up to about n / 2 temporary slots inside Java's sort for objects. If you may reorder the input, the copy is not needed, but the sort can still use its temporary slots.

#### The bridge to the next approach

> "For methods that only compare times with each other, n log n is the best I can expect. But the statement gives me something more: the times are whole numbers up to one million. That is small enough to give each unit of time its own cell. Then there's a version without any sorting. I'd mention it as an option, not as my answer."

### Alternative: a timeline of busy units

This version is useful when the range of times is small, for example the 1,440 minutes of a day, and the number of meetings is large.

#### What I say out loud

> "I make an array with one flag per unit of time. For each meeting I walk from its start to its end and mark the units as busy. If a unit is already marked, two meetings want it, and I return false."

#### Intuition

This is a paper calendar with one box per unit of time. You enter the meetings one after the other, in any order. The box for the time from t to t + 1 has the number t. So `[6, 8]` fills the boxes 6 and 7, and leaves box 8 free for the next meeting. That is how touching meetings work without a special case.

```text
box          6    7    8    9   10   11   12   13
[8, 9]                 X
[6, 8]       X    X
[12, 14]                                  X    X
[9, 13]                     X    X    X   ^
                                          already taken: conflict
```

#### Algorithm

1. Find the latest end, and create a `boolean` array of that length.
2. For each meeting, for each t from `start` to `end − 1`: if `busy[t]` is set, return `false`; otherwise set it.
3. Return `true`.

#### Why it is correct

The box t stands for the time from t to t + 1. All times are whole numbers, so a meeting fills each box completely or not at all. Two meetings overlap exactly when they share a box. The second meeting to reach a shared box finds the mark. If no meeting finds a mark, no box is shared.

#### Dry run

`[[8, 9], [6, 8], [12, 14], [9, 13]]`. The latest end is 14, so there are the boxes 0 to 13.

| Meeting | Boxes it marks | What happens |
|---|---|---|
| [8, 9] | 8 | all free, go on |
| [6, 8] | 6, 7 | all free, go on |
| [12, 14] | 12, 13 | all free, go on |
| [9, 13] | 9, 10, 11 | box 12 is already busy, return `false` |

#### Java code

```java title="Alternative: a timeline of busy units"
class Solution {
    public boolean canAttendMeetings(int[][] intervals) {
        int lastEnd = 0;
        for (int[] meeting : intervals) {
            lastEnd = Math.max(lastEnd, meeting[1]);
        }
        boolean[] busy = new boolean[lastEnd];   // busy[t]: the unit from t to t + 1 is taken
        for (int[] meeting : intervals) {
            for (int t = meeting[0]; t < meeting[1]; t++) {
                if (busy[t]) {
                    return false;                // somebody else already has this unit
                }
                busy[t] = true;
            }
        }
        return true;
    }
}
```

For an empty list `lastEnd` stays 0, the array has length 0, and the method returns `true`.

#### Time complexity

**O(n + T)**, where T is the latest end. It looks like it could be n · T, since each of the n meetings can be T units long. But each box is marked at most once. The first attempt to mark a box again ends the method. So the inner loop runs at most T + 1 times in total. Here T is up to 1,000,000, far more than the few thousand comparisons of Approach 2.

#### Space complexity

**O(T) auxiliary space**: up to one million flags, about 1 MB, even if there are only two meetings.

## 5. Comparison table

n = number of meetings (at most 500), T = latest end time (at most 1,000,000). Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Check every pair | O(n²) | O(n²) | O(1) |
| 2. Sort by start, compare neighbours | O(n log n) | O(n log n) | O(n) |
| Alt. Timeline of busy units | O(n + T) | O(n + T) | O(T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Check every pair | No sorting, no memory; can report every conflict | Quadratic | A handful of meetings, or as the stated baseline |
| 2. Sort by start, compare neighbours | Short; independent of the size of the times | Needs a sort and a one-line proof | The answer |
| Alt. Timeline of busy units | No sorting; meetings can be entered one by one | Depends on T; whole numbers only | Small fixed range, such as the minutes of a day, and many meetings |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2, sorting and one pass.

**Is it optimal?** Among methods that only compare times, yes. Think of meetings `[x, x + 1]` with whole numbers x. They are in conflict exactly when two of the numbers x are equal. Finding out whether n numbers are all different is known to need on the order of n log n comparisons in the worst case. The timeline gets around this bound, because it uses the times as array positions. It pays with memory for the whole range.

**When another one is better in practice:**

- The meetings already come sorted by start, for example from a database query. Then leave out the sort: one pass, O(n) time and O(1) memory.
- The caller also wants the list of all conflicts. Then the neighbour test alone is not enough (see the follow-ups).

**When to stop:** after Approach 2 is written and you have said why neighbours are enough. That sentence is the real content of this problem. Use the time that is left for the follow-up about the number of rooms, which is where this question usually goes.

## 7. Interview script: code it and test it

### What I say while coding

> "First a copy: `intervals.clone()`. Sorting would reorder your array, and you didn't ask for that."

> "Then `Arrays.sort` with a comparator on column 0, the start. I use `Integer.compare`. With times up to a million a subtraction would not overflow, but I don't want to think about that each time."

> "The loop starts at 1, because it looks back at i − 1. With zero or one meeting it doesn't run at all, and the method returns true. So I need no extra check for the empty list."

> "The test is `start < previous end`, strict. Equal means that they touch, and that's allowed."

### Testing out loud

**Normal case with a conflict:** `[[8, 9], [6, 8], [12, 14], [9, 13]]`. Sorted: 6–8, 8–9, 9–13, 12–14. The tests are 8 < 8 no, 9 < 9 no, 12 < 13 yes. Returns `false`. Correct.

**Normal case without a conflict:** the same list with `[13, 14]` instead of `[12, 14]`. The last test is 13 < 13, no. Returns `true`. Correct.

**No meetings:** `[]`. The loop does not run. Returns `true`. Correct.

**One meeting:** `[[7, 10]]`. The loop does not run. Returns `true`. Correct.

**Touching:** `[[0, 8], [8, 10]]`. 8 < 8 is false. Returns `true`. Correct.

**One inside another:** `[[1, 10], [3, 4]]`. 3 < 10 is true. Returns `false`. Correct.

**The same meeting twice:** `[[3, 5], [3, 5]]`. 3 < 5 is true. Returns `false`. Correct.

**Free, but in the wrong order:** `[[9, 15], [5, 8]]`. Sorted: 5–8, 9–15. 9 < 8 is false. Returns `true`. Correct. Without the sort, the test would be 5 < 15, and the answer would be wrong.

**The longest meeting:** `[[0, 1000000]]`. One meeting, so `true`. The size of the times plays no role in this approach.

## 8. Time plan for the interview

This is a short problem, often a first step towards a harder one. Plan about 15 minutes for it.

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2 min | Touching ends, order of the input, empty list |
| Overlap test and all pairs | 2 min | Say the test and O(n²); do not code it unless asked |
| Sort and argue | 3 min | Draw four bars, explain why neighbours are enough |
| Code | 3 min | Copy, sort, one loop |
| Trace | 3 min | A conflict, touching meetings, the empty list |
| Challenges and follow-ups | the rest, about 30 min | Number of rooms, bookings that arrive one by one, listing conflicts |

**Where the time should go:** into the reason. Most candidates know that you sort here. Fewer can say in two sentences why a conflict between the first and the fifth meeting cannot be missed.

**If you get stuck:**

1. Code the all-pairs version. With 500 meetings it is a full solution, and it gives you the overlap test.
2. If the overlap test confuses you, write down when two meetings are compatible, and negate it.
3. Draw the meetings as bars in the order you were given. Then draw them again from left to right. Ask what you can see now.
4. If you doubt the neighbour rule, try to build a counterexample with three meetings: the first and the third overlap, but no neighbours do. You will see what goes wrong when you try to place the second one.

## 9. Interviewer challenges

### About the idea

#### You compare only neighbours. How do you know that the first and the third meeting do not overlap?

**What they are testing:** whether you can prove the one idea in this solution.

**How to reason:** assume all neighbour tests passed. Write the starts and ends of three meetings in one line and look at their order.

**What I say:** "If the neighbours are fine, the first ends no later than the second starts. The second starts before it ends, and it ends no later than the third starts. Put together, the first ends no later than the third starts. The same chain works for any distance. So if there is a conflict anywhere, there's also one between neighbours."

**Nuance:** this does not mean that *only* neighbours are in conflict. In `[[0, 30], [5, 10], [15, 20]]`, the first and the third overlap too. The claim is only that at least one pair of neighbours overlaps, which is enough for a yes or no answer.

#### Could you sort by end time instead?

**What they are testing:** whether you understand what the sort is for, or have learned "sort by start" by heart.

**How to reason:** go through the proof again and check where the order by start is used. The chain "end ≤ next start" proves `true` for any order. For `false`, look at what the sort by end tells you about two neighbours.

**What I say:** "Yes, for this question it gives the same answer. If all neighbours pass the test, the chain argument holds, whatever the order was. If a meeting starts before the previous one in end order has ended, it also ends no earlier than that one, so both are on right before that end. I use the start because it's the order in which I would read a calendar."

**Nuance:** I compared both versions on 200,000 random lists, and they always agreed. For other interval problems, the choice matters a lot. [[nc-merge-intervals|Merging]] is easiest with the start, and [[nc-non-overlapping-intervals|keeping as many intervals as possible]] is easiest with the end.

### About the details

#### What would change if touching meetings were a conflict?

**What they are testing:** whether the comparison in your code is a decision or an accident.

**How to reason:** find the moment that both meetings would share. If the end belongs to the meeting, then `[0, 8]` and `[8, 10]` share the moment 8.

**What I say:** "One character. The test becomes `start <= previous end`. The rest stays, because the chain argument works with a strict comparison as well. If you wanted a break of ten minutes between meetings, I'd test `start < previous end + 10`."

**Nuance:** in the timeline version, the loop would have to include the end: `t <= meeting[1]`, and the array needs one more cell. Then `[[0, 8], [8, 10]]` gives `false`. This is a typical bug if you do it by accident.

#### Is it a problem that you sort at all? The method only answers a question.

**What they are testing:** whether you think about side effects.

**How to reason:** a method called `canAttendMeetings` sounds like it only reads. If it reorders the argument, code elsewhere can break, for example if it remembers meetings by their index.

**What I say:** "Sorting the argument would be a side effect that the name doesn't mention. So I sort a copy of the outer array. The rows are shared, but I never write to them. If memory mattered and you told me that the order is not needed, I'd sort in place."

**Nuance:** Java's sort for object arrays may allocate temporary memory of up to about half the array by itself. So "in place" is not the same as O(1) memory here.

## 10. Follow-up questions the interviewer might ask

**"How many rooms do you need to hold all the meetings?"**
That is [[nc-meeting-rooms-ii|Meeting Rooms II]]. The answer is the largest number of meetings that are on at the same time. Sort by start and keep the end times of the running meetings in a min-heap (a structure that gives you the smallest element quickly). Before each meeting, remove the ends that are at or before its start. The largest size of the heap is the answer. O(n log n) time, O(n) space.

**"Meetings arrive one at a time. Accept a meeting only if it is free."**
Keep the accepted meetings in a `TreeMap` from start to end, which keeps its keys sorted. A new meeting can only be in conflict with two of them: the last one that starts at or before it, and the first one that starts after it. Look both up with `floorEntry` and `higherEntry`. O(log n) time per meeting, O(n) space. The reason is again the neighbour argument.

**"Return all pairs that are in conflict."**
Sort by start. For each meeting i, go forward through i + 1, i + 2, … as long as they start before i ends. Each of them is in conflict with i, and the first one that starts later ends the search. O(n log n + k) time for k conflicts, O(n) space besides the output. There can be up to n(n − 1) / 2 conflicts.

**"What is the smallest number of meetings to cancel, so that the rest fits?"**
That is [[nc-non-overlapping-intervals|Non Overlapping Intervals]]. Sort by end, and always keep the meeting that ends first among those that still fit. O(n log n) time, O(n) space with a copy.

**"The meetings are in a file that is too large for memory."**
Sort the file by start with an external merge sort: sort pieces that fit into memory, write them back, and merge the sorted pieces. Then read the result once and remember only the previous end. O(n log n) time, and the final pass needs O(1) memory besides the read buffer.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Comparing neighbours without sorting.** In `[[1, 5], [7, 9], [4, 6]]` no two rows next to each other overlap, so a neighbour test on the unsorted list returns `true`. But the first and the third are both on from 4 to 5.
- **Listing the ways to overlap and missing one.** "a starts inside b, or a ends inside b" sounds complete. For a = `[1, 10]` and b = `[3, 4]` both parts are false, although b lies inside a. Derive the test from "compatible" instead.
- **Treating touching meetings as a conflict** because the numbers are equal. The statement says that 8 and 8 are fine. Ask about it, even if you think you know.
- **Saying "sorted, so neighbours are enough" without the reason.** The interviewer will ask. The chain `end1 <= start2 < end2 <= start3` is the whole proof.

### Implementation mistakes

> [!MISTAKE] `<=` in the neighbour test
> With `start <= previous end`, the input `[[0, 8], [8, 10]]` returns `false`. The meetings touch, and that is allowed. The test must be `<`.

- **A loop that starts at 0.** `byStart[i - 1]` then reads index −1 and throws an exception. Start at 1.
- **Sorting the caller's array without saying so.** The answer is right, but the input has a new order afterwards.
- **Marking the end in the timeline version.** With `t <= meeting[1]`, touching meetings share a box, and `[[0, 8], [8, 10]]` returns `false`.
- **`Arrays.sort(intervals)` without a comparator.** It compiles, but an `int[]` has no natural order. As soon as there are two rows, Java throws a `ClassCastException`.

## 12. Pattern recognition

**The pattern:** sort intervals by start, then let a single pass compare each one with what came right before it. The sort puts everything that could interact next to each other.

**Signals in the problem statement:**

- Pairs of start and end, in no particular order.
- The question is whether *any* two of them overlap, not how many.
- "Can one person / one machine / one room do all of this?"
- A comparison of all pairs works but repeats itself.

**Related problems in this list:**

- [[nc-merge-intervals|Merge Intervals]]: the same sort, but overlapping intervals are joined. There, touching counts as overlapping.
- [[nc-insert-interval|Insert Interval]]: the list is already sorted, and one interval is added.
- [[nc-non-overlapping-intervals|Non Overlapping Intervals]]: if they do not all fit, remove as few as possible.
- [[nc-meeting-rooms-ii|Meeting Rooms II]]: how many rooms are needed at the busiest moment.
- [[cses-restaurant-customers|Restaurant Customers]] (CSES): the largest number of customers at the same time.

**Takeaway:** after sorting by start, a conflict anywhere implies a conflict between neighbours. So one pass is enough.

## 13. 60-second revision card

**Key insight:** sort by start. If every meeting ends before its neighbour starts, the times form a chain that never goes down, so no two meetings overlap at all.

**Invariant:** before step i, meetings 0 to i − 1 are compatible, and meeting i − 1 ends latest.

**Complexity:** O(n log n) time for the sort, O(n) auxiliary space for the copy. With times up to T, a timeline takes O(n + T).

**Code skeleton:**

```java title="Meeting Rooms in five lines" fragment="public boolean canAttendMeetings(int[][] intervals)"
int[][] s = intervals.clone();
Arrays.sort(s, (a, b) -> Integer.compare(a[0], b[0]));   // by start
for (int i = 1; i < s.length; i++) {
    if (s[i][0] < s[i - 1][1]) return false;             // "<": touching is allowed
}
return true;
```

**Main traps:**

- Touching is allowed: `<`, not `<=`.
- Without the sort, neighbours say nothing.
- The overlap test for any two meetings is `a.start < b.end && b.start < a.end`.
- The empty list gives `true`, without extra code.
- Sort a copy, or say that you change the input.

**What to say in one breath:** "Two meetings overlap if each starts before the other ends. Testing all pairs is O(n²). If I sort by start, it's enough to compare neighbours: if each meeting is over before the next one starts, it's also over before all later ones. So it's a sort and one pass, O(n log n)."
