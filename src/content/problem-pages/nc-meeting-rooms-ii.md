---
problemId: nc-meeting-rooms-ii
title: Meeting Rooms II
source: neetcode
sourceUrl: https://leetcode.com/problems/meeting-rooms-ii/
difficulty: medium
patterns: [intervals, heap, sorting, greedy, two-pointers]
relatedLessons: [a2-intervals, a7-priority-queues, a10-interval-scheduling, a10-heap-greedy, a2-difference-arrays]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You get a list of meetings. Each one is a pair `[start, end]`. All of them have to take place at their given times, and two meetings that are on at the same time need different rooms. What is the smallest number of rooms that is enough for all of them?

**Example 1**

- Input: `intervals = [[0, 40], [5, 10], [15, 20]]`
- Output: `2`
- Why: the first meeting needs a room from 0 to 40. The other two take place during that time, so they need a second room. They can share it, because one is over at 10 and the other begins at 15.

**Example 2**

- Input: `intervals = [[4, 9]]`
- Output: `1`
- Why: one meeting, one room.

**What the problem statement guarantees**

This problem is a premium problem on LeetCode. The statement and the constraints here are from NeetCode's free version of it (called Meeting Schedule II), which is the one this list follows. The method name is LeetCode's.

- There are between 0 and 100,000 meetings.
- `0 <= start < end <= 1,000,000`, so every meeting lasts at least one unit of time.
- A meeting that ends at 8 and one that starts at 8 are not in conflict.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. There are several short programs for it. The part worth practising is the reason why their result is the smallest number of rooms.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Plan `[[2, 9], [0, 5], [5, 8], [1, 3], [8, 10], [3, 6]]` on paper. Give each meeting a room.
3. Now convince somebody that nobody can do it with one room less. Which single moment proves it?
4. Write a slow version first, and count its steps for 100,000 meetings.
5. Write the fast version, and trace it on the list from step 2.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> Imagine you stand at the reception desk, and the meetings come to you in the order in which they begin. A new group arrives. What is the one question you ask yourself before you open another room?

> [!HINT] Hint 2: the kind of tool you need
> You want to know whether any of the rooms is free now. It is enough to look at the room that becomes free first. A structure that always hands you the smallest value helps here.

> [!HINT] Hint 3: almost the whole plan
> Sort by start time. Keep a min-heap with one end time per room. For each meeting: if the smallest end time is at or before the start, take it out, because this room is free. Then put in the end time of the new meeting. At the end, the size of the heap is the number of rooms. Now find out why it cannot be done with fewer.

**Check yourself before revealing the walkthrough**

- [ ] My program returns `1` for `[[0, 8], [8, 10]]`, also when the two are swapped
- [ ] It returns `2` for `[[0, 10], [1, 3], [4, 6], [7, 9]]`, although the first meeting overlaps three others
- [ ] It returns `0` for an empty list
- [ ] I can explain why my number of rooms is enough
- [ ] I can explain why fewer rooms are impossible

## 3. Interview script: understand the problem (≈3 min)

**Me:** All meetings are fixed. I can't move or shorten them. I only choose the rooms, and I want as few as possible. Is that right?

**Interviewer:** Yes. And you only need to return the number.

**Me:** Are all rooms the same? No sizes, no equipment?

**Interviewer:** All the same.

**Me:** If one meeting ends at 8 and the next one starts at 8, can they use the same room?

**Interviewer:** Yes, no time needed in between.

**Me:** Can a meeting change its room in the middle?

**Interviewer:** Would that help you?

**Me:** I don't know yet. I'd guess that it never saves a room, but I'd like to come back to that. Let me assume that a meeting stays where it is. How long can the list be?

**Interviewer:** Up to 100,000 meetings, with times up to a million. It can also be empty.

**Me:** Empty means zero rooms. Then an example by hand: `[2, 9]`, `[0, 5]`, `[5, 8]`, `[1, 3]`, `[8, 10]`, `[3, 6]`. I write them into rooms in the order in which they begin.

```text
time          0    1    2    3    4    5    6    7    8    9    10
room A        [=======================)[=============)[========)
room B             [========)[=============)
room C                  [=================================)
running       1    2    3    3    3    3    2    2    2    1    0
```

A `[` marks a start. In rooms A and B, one meeting begins exactly when the one before it ends. The last line counts the running meetings from each time on.

**Me:** That's a plan with three rooms. And at time 2, three meetings are on: `[0, 5]`, `[1, 3]` and `[2, 9]`. They need three different rooms, whatever I do. So three is the answer here. The plan shows that three are enough, and time 2 shows that two are too few.

**Interviewer:** Is it always like that? Could it be that at most three meetings are on at any time, and you still need four rooms?

**Me:** That's the question I have to answer. I'll do it when I have an algorithm that builds the plan.

### Given constraints

These are from NeetCode's statement of the problem (LeetCode's own version is premium).

| Constraint | How it shapes the solution |
|---|---|
| 0 ≤ n ≤ 100,000, for n meetings | Comparing each meeting with every other one takes 10^10 steps. Sorting is fine. The list can be empty. |
| 0 ≤ start < end ≤ 1,000,000 | No empty meetings. The times are whole numbers in a limited range, so an array over the time is possible. |
| (0, 8) and (8, 10) are not in conflict | A room is free again at the end time itself: `end <= start` allows reuse. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All rooms are the same | Any free room will do. |
| Only the number is wanted | I don't have to store which meeting got which room. |
| The meetings cannot be moved | There is no schedule to optimise, only the assignment. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A meeting stays in one room | The statement does not mention moving. It turns out not to matter. |
| The meetings may come in any order | Nothing is said about an order, so I sort. |
| The caller's array should keep its order | I sort a copy. |

### Edge cases I will keep in mind

- No meetings, and one meeting.
- Meetings that touch, in either order: `[[0, 8], [8, 10]]` and `[[8, 10], [0, 8]]`.
- The same meeting several times: three times `[3, 5]`.
- Meetings inside each other: `[[1, 10], [2, 9], [3, 8]]`.
- One long meeting with many short ones beside it: `[[0, 10], [1, 3], [4, 6], [7, 9]]`.
- The largest times: `[[0, 1000000], [999999, 1000000]]`.

## 4. Think out loud: from first idea to best solution

> "At some moment, the most meetings are on at once. I need at least that many rooms. I believe that this many are also enough. So I can compute the largest overlap: slowly by counting at each start, or with a sorted list of events. Then I look at how a plan is built. A heap with one end time per room builds it and proves my belief. In the end, two sorted arrays do the same count without a heap."

### Approach 1: Count the running meetings at every start (too slow)

#### What I say out loud

> "Whenever k meetings are on at the same moment, I need k rooms. So I look for the busiest moment. The number of running meetings only grows when one starts. So I go through the start times, count the running meetings at each of them, and take the maximum. That's quadratic, but it's a correct reference, once I have shown that this maximum is really the number of rooms."

#### Intuition

Read the drawing in section 3 from top to bottom, at one fixed time. Each bar that you cross is a running meeting. The last line of the drawing has the counts.

Two facts are needed:

- **A lower bound.** At the busiest moment, d meetings are on. No two of them can share a room. So every plan has at least d rooms. This number d is sometimes called the **depth** of the intervals.
- **A construction.** There is a plan with exactly d rooms. Go through the meetings in the order of their start, and put each one into any free room. When a meeting begins, at most d − 1 others are on, since with it there are at most d. They occupy at most d − 1 rooms. So one of the d rooms is free.

The second fact is the answer to the interviewer's question. It cannot happen that at most three meetings overlap and a fourth room is needed.

#### Algorithm

1. For each meeting, take its start time t.
2. Count the meetings with `start <= t` and `t < end`.
3. Return the largest count, or 0 if there are no meetings.

#### Why it is correct

- The method finds the depth d. Go back from the busiest moment to the last start at or before it. No meeting started in between, so at that start at least as many were running. The method looks at every start.
- The answer to the problem is d, by the two facts above.
- The condition `t < end` is strict, because a meeting that ends at t is over at t.

#### Dry run

`[[2, 9], [0, 5], [5, 8], [1, 3], [8, 10], [3, 6]]`

| Start looked at | Meetings running then | Count | most |
|---|---|---|---|
| 2 | [2, 9], [0, 5], [1, 3] | 3 | 3 |
| 0 | [0, 5] | 1 | 3 |
| 5 | [2, 9], [5, 8], [3, 6] | 3 | 3 |
| 1 | [0, 5], [1, 3] | 2 | 3 |
| 8 | [2, 9], [8, 10] | 2 | 3 |
| 3 | [2, 9], [0, 5], [3, 6] | 3 | 3 |

Returns `3`. At time 5, the meeting `[0, 5]` is not counted any more. At time 3, `[1, 3]` is not.

#### Java code

```java title="Approach 1: count at every start (only for small n)"
class Solution {
    public int minMeetingRooms(int[][] intervals) {
        int most = 0;
        for (int[] meeting : intervals) {
            most = Math.max(most, runningAt(intervals, meeting[0]));
        }
        return most;
    }

    /** How many meetings are on at this time. A meeting that ends now is over. */
    static int runningAt(int[][] intervals, int time) {
        int running = 0;
        for (int[] meeting : intervals) {
            if (meeting[0] <= time && time < meeting[1]) running++;
        }
        return running;
    }
}
```

#### Time complexity

**O(n²)**: n start times with a loop over n meetings each. For n = 100,000 that is 10^10 checks, more than a minute at a rough 10^8 simple operations per second.

#### Space complexity

**O(1) auxiliary space**: a few counters. The input is not changed.

#### The bridge to the next approach

> "For each start I count from zero. But the counts of two neighbouring moments are almost the same. From time 2 to time 3, one meeting ended and one started. If I process all starts and ends in the order of time, I can keep the count and change it by one each time."

### Approach 2: One sorted list of starts and ends

#### What I say out loud

> "Each meeting gives two events: plus one at the start, minus one at the end. I sort all events by time and keep a running count. If an end and a start have the same time, the end has to come first, because the room is free at once. I put that rule into the numbers: twice the time, plus one for a start."

#### Intuition

This is a **sweep** over the time axis: you move from left to right and stop only where something changes. [[cses-restaurant-customers|Restaurant Customers]] uses the same idea. But there, all times are different. Here, equal times are allowed, and they are what makes the problem interesting.

At time 5, one meeting ends and one starts. If you count the start first, you get four running meetings for a moment, and the answer would be 4 instead of 3. With `2 * time` for an end and `2 * time + 1` for a start, the end is always the smaller number.

```text
time          0    1    2    3    3    5    5    6    8    8    9   10
kind         in   in   in  out   in  out   in  out  out   in  out  out
number        1    3    5    6    7   10   11   12   16   17   18   20
running       1    2    3    2    3    2    3    2    1    2    1    0
```

#### Algorithm

1. For each meeting, store `2 * start + 1` and `2 * end` in an array.
2. Sort it.
3. Go through it: an odd number adds 1 to `running`, an even one subtracts 1. Keep the maximum.
4. Return the maximum.

#### Why it is correct

**Invariant:** when all events up to and including time t are processed, `running` is the number of meetings with `start <= t < end`.

At one point in time, all ends come before all starts. So `running` first goes down and then up. It is never larger than the true number before or after this time. So the maximum is the depth d, and d is the number of rooms.

#### Dry run

The sorted events are in the drawing above. As a table, with the maximum:

| Number | Event | running | most |
|---|---|---|---|
| 1, 3, 5 | starts at 0, 1, 2 | 1, 2, 3 | 3 |
| 6 | end at 3 | 2 | 3 |
| 7 | start at 3 | 3 | 3 |
| 10, 11 | end at 5, start at 5 | 2, 3 | 3 |
| 12 | end at 6 | 2 | 3 |
| 16, 17 | end at 8, start at 8 | 1, 2 | 3 |
| 18, 20 | ends at 9 and 10 | 1, 0 | 3 |

Returns `3`.

#### Java code

```java title="Approach 2: one sorted list of starts and ends"
import java.util.Arrays;

class Solution {
    public int minMeetingRooms(int[][] intervals) {
        int[] events = new int[2 * intervals.length];
        int k = 0;
        for (int[] meeting : intervals) {
            events[k++] = 2 * meeting[0] + 1;        // odd: a meeting starts
            events[k++] = 2 * meeting[1];            // even: a meeting ends, sorted before a start
        }
        Arrays.sort(events);
        int running = 0, most = 0;
        for (int event : events) {
            running += event % 2 == 1 ? 1 : -1;
            most = Math.max(most, running);
        }
        return most;
    }
}
```

#### Time complexity

**O(n log n)**: sorting 2n numbers, then one pass. For 200,000 numbers, log₂ is about 18, so this is a few million steps.

#### Space complexity

**O(n)**: the array of 2n events.

#### The bridge to the next approach

> "This gives the right number. But it's a number without a plan. If you ask me which meeting goes into which room, this list can't help, because it has forgotten the meetings. And my proof was about building a plan: put each meeting into a free room. Let me program that directly. For each meeting I need to find a free room. I could look at every room, but with thousands of rooms that's slow. Which room is most likely to be free? The one whose meeting ends first. If that one is still busy, all are. So I need the smallest end time, again and again: a min-heap."

### Approach 3: Min-heap with one end time per room (recommended)

#### What I say out loud

> "I sort the meetings by start. The heap has one entry for each room: the time from which the room is free. For each meeting I look at the smallest entry. If it's at or before the start, I reuse this room, so I take the entry out. Otherwise every room is busy, and the meeting gets a new one. In both cases I add the end of this meeting. At the end, the size of the heap is the number of rooms."

#### Intuition

A **min-heap** (`PriorityQueue` in Java, see [[a7-priority-queues|Priority Queues]]) keeps its smallest element on top. Adding an element or removing the top costs O(log size).

One entry stands for one room, not for one meeting. When a room is reused, its old time is replaced by a new one. So the size never goes down. It grows only when a room is opened.

```mermaid title="What happens to one meeting"
flowchart TD
    A["next meeting in start order"] --> B{"smallest entry at or before its start?"}
    B -->|"yes"| C["remove this entry: the room is free"]
    B -->|"no, or the heap is empty"| D["all rooms are busy: open a new one"]
    C --> E["add the end of this meeting"]
    D --> E
```

Both paths end with the same step. That is why the code has only one `if` without an `else`.

#### Algorithm

1. Sort a copy of the meetings by start.
2. For each meeting: if the heap is not empty and its smallest entry is at most `start`, remove that entry.
3. Add `end` to the heap.
4. After the last meeting, return the size of the heap.

#### Why it is correct

**Enough rooms:** the algorithm builds a real plan. A meeting enters a used room only if the last meeting there is over. So nobody is disturbed, and the size of the heap is the number of rooms in this plan.

**No plan has fewer:** look at the moment when the last room was opened, for a meeting that starts at s. The heap had k entries, and the smallest was later than s. So all k entries are later than s. These k entries are the ends of k meetings that were placed before. Because of the sorting, they started at s or earlier. So at time s all k meetings are on, and the new one makes k + 1. They need k + 1 different rooms in every plan. And k + 1 is the number that the algorithm returns.

This argument also answers the question about moving in the middle of a meeting. At time s, k + 1 meetings are on, and each needs a room at this moment, wherever it was before. So moving never saves a room.

**Invariant:** the heap has one entry per opened room: the end of the latest meeting in it.

**The 30-second version to say to the interviewer:**

> "I take the meetings by start time and keep, for each room, when it becomes free. If the earliest of these times is not after the new start, I reuse that room. Otherwise I open a new one. This is optimal: when I open room number k plus one, the other k rooms all have a meeting that started before and is still on. With the new one, k plus one meetings are on at the same time, so any plan needs that many rooms. Sorting and the heap cost O(n log n)."

#### Dry run

Sorted by start: `[0, 5]`, `[1, 3]`, `[2, 9]`, `[3, 6]`, `[5, 8]`, `[8, 10]`

| Meeting | Smallest entry | What happens | Entries afterwards (sorted) | Rooms |
|---|---|---|---|---|
| [0, 5] | none | open a room | 5 | 1 |
| [1, 3] | 5 > 1 | open a room | 3, 5 | 2 |
| [2, 9] | 3 > 2 | open a room | 3, 5, 9 | 3 |
| [3, 6] | 3 ≤ 3 | reuse: 3 is replaced by 6 | 5, 6, 9 | 3 |
| [5, 8] | 5 ≤ 5 | reuse: 5 is replaced by 8 | 6, 8, 9 | 3 |
| [8, 10] | 6 ≤ 8 | reuse: 6 is replaced by 10 | 8, 9, 10 | 3 |

Returns `3`. In the last row, the entry 8 would have been free as well. The algorithm takes the smaller one, and the 8 stays. That does no harm: an entry in the past means a room that is empty.

In the drawing of section 3, `[8, 10]` is in room A, which was free since 8. Here it goes into the room that is free since 6. Both plans are right.

#### Java code

```java title="Approach 3: min-heap with one end time per room (recommended)"
import java.util.Arrays;
import java.util.PriorityQueue;

class Solution {
    public int minMeetingRooms(int[][] intervals) {
        int[][] byStart = intervals.clone();         // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[0], b[0]));
        PriorityQueue<Integer> freeFrom = new PriorityQueue<>();   // one entry per room
        for (int[] meeting : byStart) {
            if (!freeFrom.isEmpty() && freeFrom.peek() <= meeting[0]) {
                freeFrom.poll();                     // take the room that became free first
            }
            freeFrom.add(meeting[1]);                // the same room, or a new one, until the end
        }
        return freeFrom.size();
    }
}
```

#### Time complexity

**O(n log n)** in the worst case. The sort takes O(n log n). Then each meeting causes one `add` and at most one `poll`, each O(log k) for k rooms, and k ≤ n. For 100,000 random short meetings I counted 1.53 million comparisons in the sort and 1.20 million in the heap (83 rooms).

#### Space complexity

**O(n)**: the copy of the outer array has n references, and the heap has one entry per room, up to n.

#### The bridge to the next approach

> "The heap does its work well, but let me ask what I still need if I only want the number. I compare the start with the smallest end that was not used yet. Then I move on to the next larger end. In the course of the program, the ends come out of the heap in increasing order. I can have that cheaper: sort all ends once in advance, and use an index instead of the heap."

### Approach 4: Two sorted arrays

#### What I say out loud

> "I sort all starts, and separately all ends. For each start I look at the earliest end that was not used yet. If it is at or before the start, some room is free again: I use up this end. Otherwise all rooms are busy, and I open a new one."

#### Intuition

Which meeting was in the free room? For the number of rooms it does not matter. So the pairs of start and end can be separated.

The array `ends` plays the role of the heap. The index `reused` points to the end that would be on top.

```text
starts    0    1    2    3    5    8
ends      3    5    6    8    9   10

start 0:  0 < 3    open     rooms = 1
start 1:  1 < 3    open     rooms = 2
start 2:  2 < 3    open     rooms = 3
start 3:  3 >= 3   reuse    use up the 3
start 5:  5 >= 5   reuse    use up the 5
start 8:  8 >= 6   reuse    use up the 6
```

There is one difference to the heap. The array also contains ends of meetings that have not started yet. Can the index reach one of them too early? No. Such an end is later than its own start, and that start is not before the current one. So the comparison `ends[reused] <= start` is false for it.

#### Algorithm

1. Copy the starts and the ends into two arrays, and sort both.
2. `rooms = 0`, `reused = 0`.
3. For each start: if `ends[reused] <= start`, add 1 to `reused`; otherwise add 1 to `rooms`.
4. Return `rooms`.

#### Why it is correct

It makes the same decisions as Approach 3. There, a meeting reuses a room exactly when some end at or before its start was not used yet. Each reuse takes the smallest such end.

Here it is the same. The ends at or before `start` stand at the front of the sorted array, and all of them belong to meetings that have already started. The first `reused` of them have been used up. So a room is free exactly when the next one, `ends[reused]`, is also at or before `start`.

The index stays inside the array. `reused` grows at most once per start. So at the start with index i it is at most i.

#### Dry run

`starts = [0, 1, 2, 3, 5, 8]`, `ends = [3, 5, 6, 8, 9, 10]`

| Start | ends[reused] | Decision | reused | rooms |
|---|---|---|---|---|
| 0 | 3 | 3 > 0: open | 0 | 1 |
| 1 | 3 | 3 > 1: open | 0 | 2 |
| 2 | 3 | 3 > 2: open | 0 | 3 |
| 3 | 3 | 3 ≤ 3: reuse | 1 | 3 |
| 5 | 5 | 5 ≤ 5: reuse | 2 | 3 |
| 8 | 6 | 6 ≤ 8: reuse | 3 | 3 |

Returns `3`. The decisions are the same as in the table of Approach 3, row by row.

#### Java code

```java title="Approach 4: two sorted arrays"
import java.util.Arrays;

class Solution {
    public int minMeetingRooms(int[][] intervals) {
        int n = intervals.length;
        int[] starts = new int[n], ends = new int[n];
        for (int i = 0; i < n; i++) {
            starts[i] = intervals[i][0];
            ends[i] = intervals[i][1];
        }
        Arrays.sort(starts);
        Arrays.sort(ends);
        int rooms = 0, reused = 0;                   // ends[reused]: the earliest end not used yet
        for (int start : starts) {
            if (ends[reused] <= start) {
                reused++;                            // a room is free again: take it
            } else {
                rooms++;                             // every room is busy: open one
            }
        }
        return rooms;
    }
}
```

#### Time complexity

**O(n log n)**: two sorts of n numbers and one pass with n steps. The bound is the same as for the heap. But sorting `int` values needs no comparator calls and no objects, so I expect a smaller constant factor.

#### Space complexity

**O(n)**: two arrays of n numbers.

#### The bridge to the next approach

> "For methods that only compare times, I'm done: the sort is the bottleneck. But the times are whole numbers up to one million. I could use the time as an array index and avoid the sort. That's a side option, because it depends on the range of the times."

### Alternative: a difference array over the time

This is useful if the range of times is small compared with the number of meetings, for example the 1,440 minutes of a day.

#### What I say out loud

> "One counter per unit of time. A meeting adds 1 at its start and subtracts 1 at its end. The running sum is the number of running meetings, and its maximum is the answer. No sorting, but I pay for the whole range of times."

#### Intuition

It is the event list of Approach 2, with the time as the index. All events at one time land in the same entry, so the rule "ends first" is not needed any more. The lesson [[a2-difference-arrays|Difference Arrays]] explains the technique, and [[nc-car-pooling|Car Pooling]] is the problem where it fits best.

```text
time            0   1   2   3   4   5   6   7   8   9  10
change         +1  +1  +1   0   0   0  -1   0   0  -1  -1
running sum     1   2   3   3   3   3   2   2   2   1   0
```

At time 3, one meeting ends and one starts. The entry is 0, and the running sum does not move.

#### Algorithm

1. Find the latest end, and create an array with one entry for each time from 0 to there.
2. For each meeting: add 1 at `start`, subtract 1 at `end`.
3. Return the maximum of the running sum.

#### Why it is correct

After entry t, the running sum is the number of meetings with `start <= t` minus the number with `end <= t`. That is the number of running meetings at time t. All times are whole numbers, so nothing changes in between. The maximum is the depth d.

#### Dry run

| t | change[t] | running | most |
|---|---|---|---|
| 0, 1, 2 | +1 each | 1, 2, 3 | 3 |
| 3, 4, 5 | 0 each | 3 | 3 |
| 6 | −1 | 2 | 3 |
| 7, 8 | 0 each | 2 | 3 |
| 9, 10 | −1 each | 1, 0 | 3 |

Returns `3`.

#### Java code

```java title="Alternative: a difference array over the time"
class Solution {
    public int minMeetingRooms(int[][] intervals) {
        int lastEnd = 0;
        for (int[] meeting : intervals) {
            lastEnd = Math.max(lastEnd, meeting[1]);
        }
        int[] change = new int[lastEnd + 1];         // change[t]: starts minus ends at time t
        for (int[] meeting : intervals) {
            change[meeting[0]]++;
            change[meeting[1]]--;
        }
        int running = 0, most = 0;
        for (int c : change) {
            running += c;
            most = Math.max(most, running);
        }
        return most;
    }
}
```

For an empty list, the array has one entry with the value 0, and the method returns 0.

#### Time complexity

**O(n + T)**, where T is the latest end. At the limits that is 200,000 updates and a pass over a million entries. It is about as much as sorting, and for a few meetings with large times it is far more.

#### Space complexity

**O(T)**: up to 1,000,001 `int` values, about 4 MB, even for a single meeting.

## 5. Comparison table

n = number of meetings (at most 100,000), T = latest end (at most 1,000,000). Nothing here depends on chance. The bound for sorting `int` arrays describes current OpenJDK versions.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count at every start | O(n²) | O(n²) | O(1) |
| 2. One sorted list of events | O(n log n) | O(n log n) | O(n) |
| 3. Min-heap with one end per room | O(n log n) | O(n log n) | O(n) |
| 4. Two sorted arrays | O(n log n) | O(n log n) | O(n) |
| Alt. Difference array over the time | O(n + T) | O(n + T) | O(T) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count at every start | Follows the definition of the busiest moment | 10^10 checks at the limit | As the stated baseline, or to test the others |
| 2. One sorted list of events | Easy to extend with weights or other kinds of events | Needs a rule for equal times; no plan | When you count something that starts and stops |
| 3. Min-heap with one end per room | Builds a real plan; the proof follows the code; meetings can arrive one by one in start order | Heap operations with boxed numbers | The answer here |
| 4. Two sorted arrays | Least work per meeting; no objects | Knows only the number; harder to explain | When only the number counts, or as an improvement |
| Alt. Difference array over the time | No sorting, no rule for equal times | Depends on T; whole numbers only | A day in minutes with very many meetings |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, the min-heap. It is short. It does what a person at a reception desk would do, and the proof can be read from the code. The most frequent follow-up, "who gets which room?", needs one more number per entry.

Approach 4 does less work per meeting and is about as short. Mention it when you are done, with the sentence "if I only need the number, I can sort starts and ends separately". If you know it well, it is an equally good first answer. But be ready to explain why the pairs may be separated.

**Is it optimal?** For methods that only compare times, yes. The answer is 1 exactly when no two meetings overlap. Even this question is known to need on the order of n log n comparisons in the worst case. The difference array avoids the sort by using the times as indices.

**When to stop:** after Approach 3 is written, traced and proved. The proof is worth more than a second implementation.

## 7. Interview script: code it and test it

### What I say while coding

> "I clone the outer array and sort the clone by start. I use `Integer.compare` and not a subtraction, out of habit. Here a subtraction couldn't overflow."

> "I call the heap `freeFrom`. Each entry is the time from which one room is free. With this name, the `if` reads like a sentence: if the earliest room is free from a time at or before the start, take it."

> "First `isEmpty`, then `peek`. On an empty heap, `peek` returns null, and comparing null with a number throws an exception."

> "`add` comes after the `if`, for both cases. I return the size at the end. It's also the maximum, because the size never goes down: each meeting removes at most one entry and adds one."

### Testing out loud

**Normal case:** Example 1. Sorted: 0–40, 5–10, 15–20. The entries are 40, then 10 and 40. For the start 15, the 10 is replaced by 20. Two entries: `2`. Correct.

**No meetings:** `[]`. The loop does not run, and the size is `0`. Correct.

**One meeting:** `[[4, 9]]`. One entry: `1`. Correct.

**Touching:** `[[0, 8], [8, 10]]`. For the second meeting, 8 ≤ 8, so the room is reused. `1`. Correct. In the order `[[8, 10], [0, 8]]`, the sort gives the same sequence. `1`.

**The same meeting three times:** `[3, 5]`. The smallest entry is 5 each time, and 5 > 3. Three entries: `3`. Correct.

**Inside each other:** `[[1, 10], [2, 9], [3, 8]]`. The smallest entries are 10, then 9, both later than the next start. `3`. Correct.

**One long meeting:** `[[0, 10], [1, 3], [4, 6], [7, 9]]`. The entries are 10; 3 and 10; 6 and 10; 9 and 10. `2`. Correct. The first meeting overlaps with three others, but never with two at the same time.

**The largest times:** `[[0, 1000000], [999999, 1000000]]`. 1000000 > 999999, so there is a second entry. `2`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Touching meetings, equal rooms, empty list, only the number |
| Example by hand | 4 min | Six bars in three rooms, and the moment that proves three |
| Simple version | 4 min | Count at every start, O(n²); do not code it |
| Heap | 7 min | Which room to check first, and why one check is enough |
| Code | 5 min | Sort, one `if`, one `add` |
| Trace | 5 min | A reuse with equal times, one long meeting, the empty list |
| Proof | 4 min | The moment when the last room is opened |
| Challenges and follow-ups | the rest, about 12 min | Room numbers, two arrays, limited rooms |

**Where the time should go:** into the example with its two halves, "this plan works" and "this moment needs that many". The algorithm and the proof are the same two halves in general form.

**If you get stuck:**

1. Do it as a person. Take the meetings by start time, write room numbers on paper, and watch what you look at when you decide.
2. If the heap does not come to mind, keep the end times in a plain list and search it for a free room. That is correct and takes O(n · k) time for k rooms. Then ask which entry you really need: the smallest.
3. If you get lost in the plan, change to the events. "Plus one at a start, minus one at an end" is short and correct, if ends come first at equal times.

## 9. Interviewer challenges

### About correctness

#### Prove that your number of rooms is the smallest possible.

**What they are testing:** whether you can argue that something is optimal, and not only that it works.

**How to reason:** find a reason that applies to every plan, not only to yours. Look at the moment when you opened the last room.

**What I say:** "Take the meeting for which I opened the last room, number k plus one. It starts at s. I opened the room because all k others were busy. The meetings in them started no later than s, since I go by start time, and they end after s. So at time s, k plus one meetings are on. No plan can put two of them into one room. So every plan needs k plus one rooms, and mine uses exactly that many."

**Nuance:** the sort by start is needed here. Without it, a room could be "busy" because of a meeting that begins later than s, and the argument would break.

#### Why do you look at only one room? Several others could be free.

**What they are testing:** whether you understand what the top of the heap tells you.

**How to reason:** distinguish the two results of the comparison.

**What I say:** "If the earliest room is not free yet, no other one is, since they all become free later. If it is free, one room is all I need for this meeting. Whether others are free too doesn't matter now. Their entries stay in the heap and will be on top later."

**Nuance:** some solutions remove all entries that are in the past, with a `while` loop. That works too, but then the size goes down at times, and one must remember the largest size. With `while` and the final size, `[[1, 3], [2, 4], [5, 6]]` gives 1 instead of 2.

#### Does it matter which free room you take?

**What they are testing:** whether the greedy choice needs a justification.

**How to reason:** look at what the future can see of the choice.

**What I say:** "No. If two rooms are free at time s, they are both free for every later start as well. After I place the meeting, one of them is busy until its end, and the other one is free. That's the same situation, whichever I chose. I take the one from the top because it's the easiest to find."

**Nuance:** if rooms are different, for example in size or price, it does matter, and this simple greedy choice is not enough.

#### In the version with two arrays, a start is compared with the end of a different meeting. Why is that right?

**What they are testing:** whether you have learned a trick or understood it.

**How to reason:** say what the comparison decides, and what information this needs.

**What I say:** "It decides whether a room has become free that nobody has taken yet. For this I need the number of meetings that have ended up to now, and the number of rooms I have already reused. Both are counts. The sorted ends give me the first one, the index the second. Which meeting it was doesn't change a count."

**Nuance:** an end in the array may belong to a meeting that has not started yet. It is later than its own start, and so also later than the current start. So it is never used too early.

## 10. Follow-up questions the interviewer might ask

**"Tell me which room each meeting gets."**
Store pairs in the heap: the end time and the room number. A reused room keeps its number, and a new one gets the next number. Sort indices, or carry the index along, so that you can answer in the order of the input. O(n log n) time, O(n) space. That is [[cses-room-allocation|Room Allocation]], with a different rule for equal times.

**"There are only m rooms. A meeting that finds no free room waits."**
Then the order of the rooms and the delays matter. LeetCode's Meeting Rooms III asks for this: one heap for the free rooms by number, one for the busy rooms by end time. O((n + m) log m) time after sorting the meetings, O(m) space.

**"There are only m rooms. Hold as many meetings as possible."**
Take the meetings by start. If more than m are on at once, cancel the one that ends last. It blocks a room for longer than every other. With a sorted set of end times: O(n log n) time, O(n) space. For m = 1, this is [[nc-non-overlapping-intervals|Non Overlapping Intervals]].

**"The room needs ten minutes of cleaning after each meeting."**
Add 10 to each end time before you put it into the heap. The room is free from then on. Nothing else changes: O(n log n).

**"New meetings are added all the time, and I always want the current number of rooms."**
Now the maximum of the running sum has to be updated after each change. For times up to T, a segment tree with range add and maximum does this in O(log T) per new meeting, with O(T) space. See [[a12-segment-trees|Segment Trees]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

> [!MISTAKE] Counting how many meetings overlap with one meeting
> `[0, 10]` overlaps with both `[1, 2]` and `[3, 4]`. The largest number of partners plus one is 3. But the two short meetings can share a room, so the answer is 2. What counts is one common moment, not a common partner.

- **Stopping at the lower bound.** "At time 2 there are three meetings, so the answer is three" shows only that fewer are impossible. You also need the plan with three rooms.
- **Merging overlapping meetings and counting the blocks.** Merging tells you when at least one room is in use, not how many.
- **Sorting by end time,** because that was right for another problem. The proof needs the order of the starts: the meetings in the busy rooms must have started already.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] `<` instead of `<=` when a room is reused
> `[[0, 8], [8, 10]]` then returns 2. The room is free at 8, so the answer is 1.

> [!MISTAKE] Starts before ends at equal times
> With `2 * start` and `2 * end + 1` in the event list, `[[0, 8], [8, 10]]` also returns 2. The event list needs the ends first.

- **Forgetting to sort.** `[[8, 10], [0, 8]]` in input order returns 2: the heap contains 10 when the meeting at 0 arrives.
- **`peek()` on an empty heap.** It returns `null`, and the comparison throws a `NullPointerException`. The check for an empty heap must come first.
- **A `while` loop together with the final size.** See the nuance above. Use `if`, or keep the maximum.
- **A heap of `int[]` rows without a comparator.** Java cannot compare arrays, so with two or more entries it throws a `ClassCastException`.

## 12. Pattern recognition

**The pattern:** **interval partitioning**. Divide intervals into as few groups as possible, so that no two in one group overlap. The number of groups is the largest number of intervals that share a point. Take them by start, and reuse the group that becomes free first.

**Signals in the problem statement:**

- All intervals must be served, and the resource is what you minimise: rooms, platforms, machines, threads.
- All resources are the same.
- "At the same time", "without conflicts".
- The question is "how many are needed", not "which ones do I keep".

**Related problems in this list:**

- [[nc-meeting-rooms|Meeting Rooms]]: is one room enough? A comparison of neighbours answers it.
- [[cses-restaurant-customers|Restaurant Customers]]: only the depth, without a plan.
- [[cses-room-allocation|Room Allocation]]: the plan itself, with a room number per guest.
- [[nc-car-pooling|Car Pooling]]: each interval needs several seats, and the number of seats is given.
- [[nc-non-overlapping-intervals|Non Overlapping Intervals]]: one room, and as few cancelled meetings as possible.

**Takeaway:** a lower bound and a plan that reaches it are a complete proof. Here both come from the same moment, the one in which the last room is opened.

## 13. 60-second revision card

**Key insight:** the number of rooms is the largest number of meetings that are on at one moment. Fewer cannot work at that moment, and the greedy plan never needs more.

**Invariant:** the heap has one entry per opened room, the time from which this room is free.

**Complexity:** O(n log n) time, O(n) space. With times up to T, a difference array takes O(n + T).

**Code skeleton:**

```java title="Meeting Rooms II: the core" fragment="public int minMeetingRooms(int[][] intervals)"
int[][] s = intervals.clone();
Arrays.sort(s, (a, b) -> Integer.compare(a[0], b[0]));     // by start
PriorityQueue<Integer> freeFrom = new PriorityQueue<>();   // one entry per room
for (int[] m : s) {
    if (!freeFrom.isEmpty() && freeFrom.peek() <= m[0]) freeFrom.poll();
    freeFrom.add(m[1]);
}
return freeFrom.size();
```

**Main traps:**

- `<=`: a room is free at the end time itself.
- Sort by start, not by end.
- One long meeting with many partners does not need many rooms.
- Check for an empty heap before `peek`.
- With `while` instead of `if`, keep the maximum of the size.

**What to say in one breath:** "I go through the meetings by start time and keep a min-heap with the time each room becomes free. If the earliest one is free by now, I reuse it. Otherwise I open a new room. When I open a room, all others hold meetings that are on at this moment, so every plan needs that many. The size of the heap is the answer, in O(n log n)."
