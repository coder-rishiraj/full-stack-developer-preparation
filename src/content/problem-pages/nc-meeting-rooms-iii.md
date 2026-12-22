---
problemId: nc-meeting-rooms-iii
title: Meeting Rooms III
source: neetcode
sourceUrl: https://leetcode.com/problems/meeting-rooms-iii/
difficulty: hard
patterns: [intervals, heap, simulation, sorting]
relatedLessons: [a7-priority-queues, a10-interval-scheduling, a2-intervals, a10-heap-greedy, a3-comparator-sorting, a14-edge-cases]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n rooms with the numbers 0 to n − 1. You get a list of meetings `[start, end]`. A meeting uses its room from `start` up to, but not including, `end`. No two meetings have the same start.

The rooms are given out by fixed rules:

- A meeting takes the free room with the lowest number.
- If no room is free, the meeting waits until one becomes free. Its length stays the same, so its end moves too.
- If several meetings are waiting when a room becomes free, the one with the earliest original start gets it.

Return the number of the room that held the most meetings. If several rooms held the most, return the lowest number among them.

**Example 1**

- Input: `n = 2`, `meetings = [[0, 10], [1, 5], [2, 7], [3, 4]]`
- Output: `0`
- Why: the first two meetings take rooms 0 and 1. The meeting `[2, 7]` waits until room 1 is free at 5 and runs until 10. The meeting `[3, 4]` waits until 10. Then both rooms are free, and it takes room 0. Each room held two meetings, so the lower number wins.

**Example 2**

- Input: `n = 3`, `meetings = [[1, 20], [2, 10], [3, 5], [4, 9], [6, 8]]`
- Output: `1`
- Why: the first three meetings take the rooms 0, 1 and 2. `[4, 9]` waits for room 2 and uses it from 5 to 10. `[6, 8]` waits until 10. Then rooms 1 and 2 are free, and it takes room 1. Rooms 1 and 2 held two meetings each, room 0 held one.

**What the problem statement guarantees**

- 1 ≤ n ≤ 100.
- There are between 1 and 10^5 meetings.
- 0 ≤ start < end ≤ 5 · 10^5, and all starts are different.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw a time line with one row per room for `n = 2` and `[3, 6]`, `[0, 5]`, `[10, 12]`, `[1, 3]`, `[4, 9]`, `[2, 4]`. The input is not sorted.
3. Write down what you need to know about a room at the moment when a meeting wants to start.
4. Write the version that you are sure of. Count its steps for the largest input before you call it slow.
5. Work out how late the last meeting can end.

> [!HINT] Hint 1: a small nudge
> Go through the meetings in the order of their original start. For each one, there are only two cases: some room is free at that time, or none is. Which room do you take in each case?

> [!HINT] Hint 2: the kind of tool you need
> You need two different minimums. Among the free rooms, you want the lowest number. Among the occupied rooms, you want the one that is free first. Two groups with two different orders suggest two min-heaps.

> [!HINT] Hint 3: almost the whole plan
> Sort the meetings by start. Keep a heap of free room numbers and a heap of occupied rooms as (end, room number). For each meeting, first move all rooms with `end ≤ start` to the free heap. If the free heap has a room, take it, and the new end is the meeting's own end. Otherwise take the top of the other heap, and the new end is that room's end plus the length of the meeting. Count per room. Use `long` for the ends.

**Check yourself before revealing the walkthrough**

- [ ] I get 0 and 1 for the examples, and 0 for the meetings from step 2
- [ ] A meeting that waits keeps its length
- [ ] A room whose meeting ends at time 5 can be used by a meeting that starts at 5
- [ ] If two rooms become free at the same moment, the lower number is taken first
- [ ] I know which type the end times need, and why

## 3. Interview script: understand the problem (≈5 min)

**Me:** Meetings are assigned to rooms by rules, and I return the room that held the most meetings. I don't optimize anything. I only simulate the rules?

**Interviewer:** Exactly.

**Me:** Let me go through them. A meeting takes the lowest free room. If a meeting ends at 5 and another one starts at 5, is the room free?

**Interviewer:** Yes. The end does not belong to the meeting.

**Me:** So "free" means `end ≤ start`. If all rooms are taken, the meeting waits. Does it keep its end time or its length?

**Interviewer:** Its length.

**Me:** Then a delay can cause more delays, and the times can grow far beyond the values in the input. I'll come back to that. Can a later meeting overtake one that is waiting?

**Interviewer:** No. The one with the earlier original start goes first.

**Me:** So I can handle the meetings one after another in the order of their starts. Are they sorted?

**Interviewer:** No.

**Me:** Let me do an example with two rooms: `[3, 6]`, `[0, 5]`, `[10, 12]`, `[1, 3]`, `[4, 9]`, `[2, 4]`. Sorted by start, I call them A `[0, 5]`, B `[1, 3]`, C `[2, 4]`, D `[3, 6]`, E `[4, 9]` and F `[10, 12]`.

```text
time     0  1  2  3  4  5  6  7  8  9  10 11 12
room 0   |------A-------|---D----|     |--F--|
room 1      |--B--|--C--|------E-------|
```

**Me:** A takes room 0 and B takes room 1. C wants to start at 2, but both are taken. Room 1 is free at 3, so C runs from 3 to 5. D and E are waiting too. At 5 *both* rooms become free. D comes first and takes room 0 until 8. E takes room 1 from 5 to 10. F starts at 10. Room 0 is free since 8, and room 1 since this very moment. So F takes room 0. Both rooms held three meetings, and the answer is 0.

**Interviewer:** Correct. How late can a meeting end?

**Me:** With one room, everything runs one after another. 10^5 meetings with a length of up to 5 · 10^5 give up to 5 · 10^10. That's more than an `int` can hold, so I'll use `long` for the end times.

### Given constraints

Let m be the number of meetings.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 100 | Few rooms. Looking at all rooms for each meeting is at most 10^7 checks in total, which is fast. |
| 1 ≤ m ≤ 10^5 | Sorting the meetings costs about 1.7 · 10^6 comparisons. |
| 0 ≤ start < end ≤ 5 · 10^5 | Every meeting has a length of at least 1. Delayed ends can reach the order of 10^10, which needs `long`. |
| All starts are different | The order of the meetings is unique. No tie to break among them. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The end does not belong to the meeting | A room is free if `end <= start`, with the equal sign. |
| A delayed meeting keeps its length | New end = actual start + (end − start). |
| Waiting meetings go in the order of their original starts | One pass over the sorted meetings is enough. No queue is needed. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input should not be reordered | I sort a copy of the outer array. The rows are only read. |

### Edge cases I will keep in mind

- One room, so everything waits: `n = 1`, `[0, 4]`, `[1, 3]`, `[2, 9]`.
- More rooms than meetings, unsorted input: `n = 4`, `[5, 6]`, `[1, 3]`.
- A meeting starts exactly when another one ends: `n = 3`, `[0, 7]`, `[1, 2]`, `[2, 3]`.
- Several rooms became free before the next start: `n = 3`, `[0, 5]`, `[2, 3]`, `[5, 13]`.
- Two rooms become free at the same time while a meeting waits: `n = 2`, `[0, 5]`, `[2, 4]`, `[3, 8]`, `[4, 8]`, `[7, 9]`.
- Long meetings that push the ends beyond the range of `int`: `n = 2`, 8666 meetings `[i, 500000]` for i = 0, 1, 2, ….

## 4. Think out loud: from first idea to best solution

> "The rules describe a process in time, so my first idea is a clock that ticks. But with delays, the clock can run up to about 5 · 10^10, so that's out. Nothing happens at most ticks. What matters are the meetings: I go from meeting to meeting, and store for each room when it becomes free. With at most 100 rooms I can look through all of them each time, about 10^7 steps. Two heaps replace that search and make it O(log n) per meeting."

### Approach 1: Let a clock tick (too slow)

#### What I say out loud

> "I play it through literally. At each time unit, I put a meeting that starts now into a waiting queue. Then I go through the rooms from 0 up, and every free room takes the first meeting in the queue. I stop when all meetings have a room. The problem is the number of ticks."

#### Intuition

This is a **simulation**: the program does what the rules say, moment by moment. The queue holds the meetings that have reached their start but have no room yet. They are in the order of their starts, because they are added in that order. So the first one in the queue is always the right one.

#### Algorithm

1. Sort the meetings by start. All rooms are free at time 0, all counters are 0.
2. For `time = 0, 1, 2, …` until all meetings have a room:
   - if the next meeting starts now, add it to the queue;
   - for each room from 0 up, while the queue is not empty: if the room is free, take the first meeting out of the queue. The room is free again at `time + length`. Raise the room's counter.
3. Return the first room with the largest counter.

#### Why it is correct

At every moment the rules are applied directly: the lowest free room is looked at first, and the meeting with the earliest start is taken first. A meeting never starts too late, because every time unit is checked, and all times in this problem are whole numbers.

#### Dry run

`n = 2`, meetings by start: A `[0, 5]`, B `[1, 3]`, C `[2, 4]`, D `[3, 6]`, E `[4, 9]`, F `[10, 12]`

| time | Joins the queue | What the rooms take | Queue after | Room 0 free at | Room 1 free at | Counters |
|---|---|---|---|---|---|---|
| 0 | A | room 0 takes A | empty | 5 | 0 | 1, 0 |
| 1 | B | room 1 takes B | empty | 5 | 3 | 1, 1 |
| 2 | C | both are taken | C | 5 | 3 | 1, 1 |
| 3 | D | room 1 takes C | D | 5 | 5 | 1, 2 |
| 4 | E | both are taken | D, E | 5 | 5 | 1, 2 |
| 5 | | room 0 takes D, room 1 takes E | empty | 8 | 10 | 2, 3 |
| 6 to 9 | | nothing to do | empty | 8 | 10 | 2, 3 |
| 10 | F | room 0 takes F | empty | 12 | 10 | 3, 3 |

The counters are equal, so the answer is 0. Four of the eleven ticks did nothing.

#### Java code

```java title="Approach 1: let a clock tick (only for small times)"
import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.Comparator;
import java.util.Queue;

class Solution {
    public int mostBooked(int n, int[][] meetings) {
        int[][] byStart = meetings.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(byStart, Comparator.comparingInt((int[] meeting) -> meeting[0]));

        long[] freeAt = new long[n];             // when each room becomes free
        int[] held = new int[n];
        Queue<int[]> waiting = new ArrayDeque<>();               // started or delayed, in order of start
        int next = 0;
        for (long time = 0; next < byStart.length || !waiting.isEmpty(); time++) {
            if (next < byStart.length && byStart[next][0] == time) {
                waiting.add(byStart[next++]);    // the starts are unique: at most one per tick
            }
            giveRooms(waiting, freeAt, held, time);
        }
        return busiest(held);
    }

    /** Goes through the rooms from 0 up. Every free one takes the meeting that has waited longest. */
    private static void giveRooms(Queue<int[]> waiting, long[] freeAt, int[] held, long time) {
        for (int room = 0; room < freeAt.length && !waiting.isEmpty(); room++) {
            if (freeAt[room] <= time) {
                int[] meeting = waiting.remove();
                freeAt[room] = time + meeting[1] - meeting[0];
                held[room]++;
            }
        }
    }

    /** The room with the most meetings; the first one on a tie. */
    private static int busiest(int[] held) {
        int best = 0;
        for (int room = 1; room < held.length; room++) {
            if (held[room] > held[best]) best = room;
        }
        return best;
    }
}
```

#### Time complexity

**O(m log m + T · n)**, where T is the number of ticks until the last meeting has a room. T can get huge. Take one room and 10^5 meetings `[i, 500000]` for i = 0, 1, 2, …. They run one after another, and the last one ends at 45,000,050,000. That is about 4.5 · 10^10 ticks. By the rough guide of 10^8 simple operations per second, that takes several minutes.

#### Space complexity

**O(m + n)** for the sorted copy, the queue and the rooms.

#### The bridge to the next approach

> "Most ticks change nothing. Something happens only when a meeting gets a room. And I can compute that moment directly. If a room is free at the meeting's start, it's the start. If not, it's the earliest moment at which any room becomes free. Because waiting meetings go in the order of their starts, I can finish one meeting completely before I look at the next. So the loop runs over the meetings and not over the time."

### Approach 2: One loop over the meetings, look at every room

#### What I say out loud

> "For each room I store when it becomes free. For each meeting, in the order of the starts, I go through the rooms. The first room that is free at the start gets it. If there is none, the room that becomes free first gets it, and on a tie the lowest number. With 100 rooms that's at most 10^7 checks. That's fast enough for these limits."

#### Intuition

One number per room is enough: `freeAt[room]`. I don't need to know which meeting is in there, or which ones were there before.

Take a meeting that waits. It starts at `freeAt[room]`, and its length stays, so the new value is `freeAt[room] + end − start`. If it doesn't wait, the new value is its own end. Both cases are one formula: `max(start, freeAt[room]) + end − start`.

#### Algorithm

1. Sort a copy of the meetings by start. `freeAt` is 0 for all rooms.
2. For each meeting, go through the rooms from 0 up:
   - the first one with `freeAt ≤ start` is taken immediately;
   - otherwise remember the room with the smallest `freeAt`, the first one on a tie.
3. Set `freeAt[room] = max(start, freeAt[room]) + end − start`, and raise the room's counter.
4. Return the first room with the largest counter.

#### Why it is correct

**Invariant:** when a meeting is processed, all meetings with an earlier start have their final room and time, and `freeAt[r]` is the end of the last meeting in room r.

- If a room is free at the start, the rule asks for the lowest one. The loop goes up from 0 and stops at the first.
- If none is free, the meeting has to wait until the first room becomes free. That is the smallest `freeAt`. If several rooms become free at that moment, the rule for free rooms applies: the lowest number.
- No later meeting can disturb this. It has a later original start, so it stands behind this one in the line.

#### Dry run

The same input:

| Meeting | Room 0 free at | Room 1 free at | Decision | Runs | Counters |
|---|---|---|---|---|---|
| A `[0, 5]` | 0 | 0 | room 0 is free | 0 to 5 | 1, 0 |
| B `[1, 3]` | 5 | 0 | room 1 is free | 1 to 3 | 1, 1 |
| C `[2, 4]` | 5 | 3 | none is free; room 1 is first, at 3 | 3 to 5 | 1, 2 |
| D `[3, 6]` | 5 | 5 | none is free; a tie at 5, so room 0 | 5 to 8 | 2, 2 |
| E `[4, 9]` | 8 | 5 | none is free; room 1 is first, at 5 | 5 to 10 | 2, 3 |
| F `[10, 12]` | 8 | 10 | both are free, so room 0 | 10 to 12 | 3, 3 |

The answer is 0. There is one row per meeting now, and no row for idle time.

#### Java code

```java title="Approach 2: one loop over the meetings, look at every room"
import java.util.Arrays;
import java.util.Comparator;

class Solution {
    public int mostBooked(int n, int[][] meetings) {
        int[][] byStart = meetings.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(byStart, Comparator.comparingInt((int[] meeting) -> meeting[0]));

        long[] freeAt = new long[n];             // when each room becomes free
        int[] held = new int[n];
        for (int[] meeting : byStart) {
            int room = pickRoom(freeAt, meeting[0]);
            long start = Math.max(meeting[0], freeAt[room]);     // later than planned if it had to wait
            freeAt[room] = start + meeting[1] - meeting[0];      // the duration stays the same
            held[room]++;
        }
        return busiest(held);
    }

    /** The lowest room that is free at this time; if there is none, the one that is free first. */
    private static int pickRoom(long[] freeAt, int time) {
        int soonest = 0;
        for (int room = 0; room < freeAt.length; room++) {
            if (freeAt[room] <= time) return room;
            if (freeAt[room] < freeAt[soonest]) soonest = room;  // `<`: a tie keeps the lower number
        }
        return soonest;
    }

    /** The room with the most meetings; the first one on a tie. */
    private static int busiest(int[] held) {
        int best = 0;
        for (int room = 1; room < held.length; room++) {
            if (held[room] > held[best]) best = room;
        }
        return best;
    }
}
```

#### Time complexity

**O(m log m + m · n)**: sorting, and at most n checks per meeting. For the limits, m · n is 10^7. I counted 9,995,050 checks for 100 rooms and 10^5 meetings `[i, 500000]`, where nearly every meeting waits. By the rough guide of 10^8 simple operations per second, that is about a tenth of a second.

If the meetings are short, a low room is almost always free, and the loop stops early. With 10^5 random meetings of length 1 to 10 I counted only 168,584 checks.

#### Space complexity

**O(m + n)**: the sorted copy of the outer array, and two numbers per room.

#### The bridge to the next approach

> "For n ≤ 100 I could stop here. But the search doesn't scale: with 10^5 rooms it would be 10^10 checks. What does it look for? Either the lowest number among the free rooms, or the earliest end among the occupied ones. Both are minimums, over two different groups. Between two meetings only a few rooms change from one group to the other. So I keep one min-heap per group and move rooms between them."

### Approach 3: Two heaps, free rooms and occupied rooms (recommended)

#### What I say out loud

> "One heap holds the numbers of the free rooms. The other one holds the occupied rooms, ordered by end time and then by number. For each meeting in the order of the starts: first, every room whose meeting has ended by now goes back to the free heap. If there is a free room, I take the lowest. If not, I take the occupied room that ends first, and the meeting starts at that end. Then the room goes into the occupied heap with its new end."

#### Intuition

A **min-heap** gives its smallest entry immediately and adds or removes one in O(log size) steps. (See [[a7-priority-queues|Priority Queues]].) One heap can have only one order, and we need two orders: by number for the free rooms, by end time for the occupied ones.

```mermaid title="Every room moves between two heaps"
flowchart LR
    F["free: lowest number on top"] -->|"a room is free: take the top"| M["the meeting gets this room"]
    B["busy: earliest end on top, then lowest number"] -->|"no room is free: take the top and wait for its end"| M
    M -->|"add with its new end"| B
    B -->|"before each meeting: all with end <= start"| F
```

Notice the two arrows that leave "busy". The one to "free" is for rooms that are empty when the meeting starts. The one to the meeting is used only if there are no such rooms.

Why must the ended rooms be moved first? The top of "busy" is the room that ended *first*. The rule asks for the lowest *number* among all that have ended. Only after moving them do they compete by number.

#### Algorithm

1. Sort a copy of the meetings by start. Put all room numbers into `free`. `busy` is empty.
2. For each meeting `[s, e]`:
   - while the top of `busy` has `end ≤ s`, move its room to `free`;
   - if `free` is not empty, take its lowest number. The meeting starts at s;
   - otherwise take the top of `busy`. The meeting starts at that end;
   - add (actual start + e − s, room) to `busy`, and raise the room's counter.
3. Return the first room with the largest counter.

#### Why it is correct

**Invariant:** after the `while` loop, `free` contains exactly the rooms that are empty at time s, and `busy` contains the others with the end of their last meeting.

- If `free` is not empty, its top is the lowest empty room, as the rule demands.
- If `free` is empty, all rooms are occupied at time s. The first one to become free has the smallest end, and that is the top of `busy`. If several end at the same moment, the second key of the comparator picks the lowest number.
- The meetings are processed in the order of their original starts. So a waiting meeting always gets its room before any later one is considered.

These are the same decisions as in Approach 2, found without a search.

**The 20-second version to say to the interviewer:**

> "I process the meetings by start. Before each one I release all rooms that have ended, so the free heap holds exactly the empty rooms, and its top is the lowest number. If it's empty, the busy heap's top is the room that ends first, with the lowest number on ties. That's where the rules send the meeting. It starts at that end and keeps its length."

#### Dry run

The same input. `busy` is written as end:room, earliest first.

| Meeting | Released | free | busy | Takes | Runs | Counters |
|---|---|---|---|---|---|---|
| A `[0, 5]` | | 0, 1 | empty | room 0 | 0 to 5 | 1, 0 |
| B `[1, 3]` | | 1 | 5:0 | room 1 | 1 to 3 | 1, 1 |
| C `[2, 4]` | | empty | 3:1, 5:0 | room 1, waits until 3 | 3 to 5 | 1, 2 |
| D `[3, 6]` | | empty | 5:0, 5:1 | room 0, waits until 5 | 5 to 8 | 2, 2 |
| E `[4, 9]` | | empty | 5:1, 8:0 | room 1, waits until 5 | 5 to 10 | 2, 3 |
| F `[10, 12]` | 0, 1 | 0, 1 | empty | room 0 | 10 to 12 | 3, 3 |

The answer is 0. In the row of D, both rooms end at 5, and the second key decides. In the row of F, both rooms have ended, room 0 at 8 and room 1 at 10.

#### Java code

```java title="Approach 3: two heaps, free rooms and occupied rooms (recommended)"
import java.util.Arrays;
import java.util.Comparator;
import java.util.PriorityQueue;

class Solution {
    public int mostBooked(int n, int[][] meetings) {
        int[][] byStart = meetings.clone();      // a new outer array: the caller's order stays as it is
        Arrays.sort(byStart, Comparator.comparingInt((int[] meeting) -> meeting[0]));

        PriorityQueue<Integer> free = new PriorityQueue<>();     // room numbers, lowest first
        for (int room = 0; room < n; room++) {
            free.add(room);
        }
        PriorityQueue<long[]> busy = new PriorityQueue<>(        // {end, room}: earliest end, then lowest room
                Comparator.comparingLong((long[] entry) -> entry[0]).thenComparingLong(entry -> entry[1]));
        int[] held = new int[n];
        for (int[] meeting : byStart) {
            while (!busy.isEmpty() && busy.peek()[0] <= meeting[0]) {
                free.add((int) busy.poll()[1]);  // this room is empty again when the meeting starts
            }
            long start = meeting[0];
            int room;
            if (!free.isEmpty()) {
                room = free.poll();
            } else {
                long[] first = busy.poll();      // everything is taken: wait for the first room
                start = first[0];
                room = (int) first[1];
            }
            busy.add(new long[] {start + meeting[1] - meeting[0], room});
            held[room]++;
        }
        return busiest(held);
    }

    /** The room with the most meetings; the first one on a tie. */
    private static int busiest(int[] held) {
        int best = 0;
        for (int room = 1; room < held.length; room++) {
            if (held[room] > held[best]) best = room;
        }
        return best;
    }
}
```

#### Time complexity

**O(m log m + (m + n) log n)**:

- sorting takes O(m log m);
- each meeting adds one entry to `busy`. Each entry leaves `busy` once at most, either to `free` or directly to the next meeting. So the `while` loop runs at most m times in total;
- every heap has at most n entries, so each step costs O(log n).

How much does this gain here? I counted comparisons inside the heaps, for 100 rooms and 10^5 meetings:

| Input | Checks in Approach 2 | Heap comparisons in Approach 3 |
|---|---|---|
| `[i, 500000]`, nearly every meeting waits | 9,995,050 | 1,288,851 |
| Random starts, length 1 to 10, nobody waits | 168,584 | 1,727,573 |

So with n ≤ 100, the heaps save a factor of about 8 in the bad case, and they do more work in the easy case. A heap step also costs more than a look into an array. For these limits, both are fast. The heaps win when n is large.

#### Space complexity

**O(m + n)**: the sorted copy of the outer array, two heaps with n entries together, and the counters.

## 5. Comparison table

n = number of rooms, m = number of meetings, T = number of ticks until the last meeting has a room, up to about 4.5 · 10^10. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Let a clock tick | O(m log m + T · n) | O(m log m + T · n) | O(m + n) |
| 2. One loop over the meetings, look at every room | O(m log m + m · n), less if low rooms are often free | O(m log m + m · n) | O(m + n) |
| 3. Two heaps, free rooms and occupied rooms | O(m log m + (m + n) log n) | O(m log m + (m + n) log n) | O(m + n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Let a clock tick | Follows the rules word for word | Pays for every time unit | To test the others on small times |
| 2. One loop over the meetings, look at every room | Short; one array; both rules in one loop | Grows with the number of rooms | With n ≤ 100, a correct and fast answer |
| 3. Two heaps, free rooms and occupied rooms | Stays fast for many rooms | Two orders; the release step is easy to forget | The answer most interviewers expect |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But say openly that Approach 2 is enough for n ≤ 100, with at most 10^7 checks. It is a good idea to describe it first, and to ask whether the number of rooms can grow. If the time is short, write Approach 2. A correct simple solution is worth more than two heaps with a mistake.

**Is it optimal?** The sort dominates with O(m log m). The starts are whole numbers up to 5 · 10^5 and all different. So one could place the meetings into an array indexed by start and read them in order, without comparing. That would bring the sorting part down to O(m + 500,000). It does not matter for m = 10^5.

**When something else is better in practice:** for few rooms, the plain array of Approach 2. It has no objects, no comparator, and the processor reads 100 neighbouring numbers quickly.

**When to stop:** when the two ties are right (lowest number among free rooms, lowest number among rooms that end together), and the end times are `long`.

## 7. Interview script: code it and test it

### What I say while coding

> "I copy the outer array and sort the copy by start. All starts are different, so one key is enough."

> "`free` is a heap of room numbers. `busy` holds pairs of end and room. The end needs a `long`, so I store the pair as `long[]`. The comparator has two keys, the end first and then the room number."

> "At the top of the loop I release rooms: `while`, not `if`, because several can have ended since the last start. And `<=`, because the end doesn't belong to the meeting."

> "Then there are two cases. A free room: the meeting starts on time. No free room: I poll the busy heap, and the meeting starts when that one ends. In both cases, the new end is the actual start plus the length."

> "At the end I look for the largest counter with `>`, so the first room wins on a tie."

### Testing out loud

**Normal case:** the six meetings from the table give the counters 3, 3 and the answer 0. This includes waiting, a tie between two ends, and a release of two rooms. Correct.

**One room:** `n = 1`, `[0, 4]`, `[1, 3]`, `[2, 9]`. The meetings run from 0 to 4, 4 to 6 and 6 to 13. The room is polled from `busy` each time. The answer is 0. Correct.

**More rooms than meetings:** `n = 4`, `[5, 6]`, `[1, 3]`. Sorted: `[1, 3]` takes room 0. At 5 it is released, and `free` contains 0, 1, 2, 3. So `[5, 6]` takes room 0 again. Counters 2, 0, 0, 0, answer 0. Correct.

**Start equals end:** `n = 3`, `[0, 7]`, `[1, 2]`, `[2, 3]`. Rooms 0 and 1 are taken. At 2, room 1 is released, since 2 ≤ 2. It is lower than room 2, so it is taken again. Counters 1, 2, 0, answer 1. Correct.

**Several releases:** `n = 3`, `[0, 5]`, `[2, 3]`, `[5, 13]`. At 5, first room 1 is released (end 3), then room 0 (end 5). The lowest is room 0. Counters 2, 1, 0, answer 0. Correct.

**Two rooms end together while a meeting waits:** `n = 2`, `[0, 5]`, `[2, 4]`, `[3, 8]`, `[4, 8]`, `[7, 9]`. Room 0 holds `[0, 5]`, and room 1 holds `[2, 4]`. `[3, 8]` waits for room 1 and runs from 4 to 9. `[4, 8]` waits for room 0 and runs from 5 to 9. `[7, 9]` finds both occupied until 9. The tie goes to room 0. Counters 3, 2, answer 0. Correct.

**Beyond `int`:** `n = 2`, 8666 meetings `[i, 500000]`. The ends grow by almost 500,000 per meeting and room. The meeting with i = 8664 would end at 2,147,727,278. That is above the largest `int`, 2,147,483,647. With `long`, the answer is 0. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | End not included, length is kept, order of waiting, tie in the answer |
| Example by hand | 5 min | A time line with a delayed meeting and two rooms that end together |
| First version in words | 3 min | A loop over the meetings with `freeAt` per room, 10^7 checks |
| Improve | 5 min | Two groups, two orders, two heaps |
| Code | 10 min | Sort, release, two cases, counters |
| Trace | 7 min | Waiting, both ties, start equals end |
| Challenges and follow-ups | the rest, about 10 min | Overflow, why two heaps, many rooms |

**Where the time should go:** the example. The rules have four details, and each of them can be wrong in code that looks fine: the length, the equal sign, and the two ties.

**If you get stuck:**

1. Write Approach 2. It needs one array, and it is fast enough for the limits.
2. If you mix up the heaps, write one sentence above each: "free: who has the lowest number?" and "busy: who is finished first?"
3. If the times confuse you, separate the original start, which decides the order, from the actual start, which decides the end.

## 9. Interviewer challenges

### About correctness

#### Why do you need two heaps? The busy heap already knows which room is free first.

**What they are testing:** whether you see the difference between "free first" and "lowest number".

**How to reason:** look for a moment in which two rooms are free, and the one with the higher number became free earlier.

**What I say:** "If a meeting has to wait, the room that ends first is right. But if rooms are free at the start, the lowest number is right, no matter since when. Take three rooms and `[0, 5]`, `[2, 3]`, `[5, 13]`. At time 5, room 1 has been free since 3 and room 0 since this moment. The rule says room 0. With the busy heap alone I'd take room 1 and return 1, and the correct answer is 0."

**Nuance:** for the problem "how many rooms are needed", any free room is as good as another. There, one heap with end times is enough. See [[nc-meeting-rooms-ii|Meeting Rooms II]].

#### Show me that `int` really fails here.

**What they are testing:** whether the range check is real or a habit.

**How to reason:** find the input with the latest ends, and ask what a negative end does to the comparisons.

**What I say:** "The bound is about 5 · 10^10, for one room and long meetings. With one room the answer is always 0, so nobody would notice. With two rooms and meetings `[i, 500000]`, the end of meeting 8664 is 2,147,727,278. As an `int` that becomes −2,147,240,018. Then this room looks free all the time, and the next meetings go there. With 8666 meetings, the `int` version returns 1, and the correct answer is 0."

**Nuance:** with many rooms the ends grow more slowly, because the work is shared. For the same family of meetings and 100 rooms, the latest end is 450,000,599, and an `int` is enough. So a test with many rooms does not show the mistake.

#### Why may you process the meetings one by one? A later meeting could start before a delayed one.

**What they are testing:** whether you have an argument for the order.

**How to reason:** assume that a meeting is delayed until time t, and ask what the rooms are doing before t.

**What I say:** "A meeting is delayed until t only if all rooms are occupied until t. So a later meeting can't start before t either. It stands behind the delayed one, so it starts at t or after that. The actual starts never go backwards in the sorted order. That's why I can finish one meeting before I look at the next."

**Nuance:** this depends on the rule for waiting meetings. If short meetings could overtake, one would need a real waiting line with its own order.

### About complexity

#### Are the heaps worth it with at most 100 rooms?

**What they are testing:** whether you choose by numbers or by habit.

**How to reason:** put the limits into both formulas, then think about constant factors.

**What I say:** "For these limits, hardly. Scanning costs at most 100 · 10^5 = 10^7 checks. I counted about 1.3 · 10^6 comparisons in the heaps for the input with the most waiting, so that's a factor of 8. Each heap step is more expensive than an array access, so the real gain is smaller. If most meetings are short, the scan even does less work. I'd choose the heaps if n could be in the thousands."

**Nuance:** the scan also has the smaller risk of mistakes. It has one tie rule in one loop.

## 10. Follow-up questions the interviewer might ask

**"There can be 10^5 rooms."**
Approach 3 stays as it is: O(m log m + (m + n) log n) time. The scan would need up to 10^10 checks. One small saving is possible: at most m rooms are ever used, and always the lowest ones first. So rooms with a number of m or more can be left out.

**"Return the room and the actual times of each meeting."**
Sort indices in place of the meetings, and store room, start and end under the original index when the meeting is processed. O(m) more space, the same time.

**"Meetings must not be delayed. How many rooms do you need?"**
That is [[nc-meeting-rooms-ii|Meeting Rooms II]]: the largest number of meetings that run at the same time. O(m log m) time.

**"Take the free room that was used least so far."**
Order the free heap by the counter first and the number second. This works because a counter only changes while the room is outside the free heap. Keys inside a heap must not change. If two rooms end together while a meeting waits, the busy heap needs the same rule. So release all rooms with that end first, and choose from the free heap. O(m log m + (m + n) log n) time.

**"Waiting meetings have priorities."**
Then the order of the starts is not enough. Keep a third heap with the waiting meetings, ordered by priority. The time jumps from event to event: the next start or the next end. At each event, give free rooms to the best waiting meetings. There are at most 2m events, so O(m (log m + log n)) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Letting the clock tick.** The input times are small, but the delayed times are not.
- **Thinking of it as an optimization problem.** The rules leave no choice. A smarter assignment would be a wrong answer.
- **Taking the room that became free first when several are free.** The rule is the lowest number. The end time matters only if none is free.

### Implementation mistakes

Every result below comes from running the mistake.

> [!MISTAKE] A delayed meeting keeps its original end
> Writing `meeting[1]` in place of `start + length`, Example 1 returns 1 instead of 0, and Example 2 returns 2 instead of 1.

> [!MISTAKE] Releasing with `if` in place of `while`
> `n = 3`, `[0, 5]`, `[2, 3]`, `[5, 13]` returns 1 instead of 0. Only room 1 is released, and room 0 is still in the busy heap. Both official examples pass.

> [!MISTAKE] Ordering the busy heap by the end only
> `n = 2`, `[0, 5]`, `[2, 4]`, `[7, 9]`, `[4, 8]`, `[3, 8]` returns 1 instead of 0. Both rooms end at 9, and the heap happened to give out room 1. Both official examples pass.

- **Releasing with `<` in place of `<=`:** `n = 3`, `[0, 7]`, `[1, 2]`, `[2, 3]` returns 0 instead of 1. The third meeting goes to room 2.
- **Not sorting:** the meetings from the dry run in input order give 1 instead of 0.
- **`>=` when looking for the largest counter:** the last room wins a tie. Example 1 returns 1 instead of 0.
- **In Approach 2, `<=` when looking for the smallest `freeAt`:** the highest room wins a tie. Example 1 returns 1.
- **`int` for the end times:** 8666 meetings `[i, 500000]` in two rooms return 1 instead of 0.

## 12. Pattern recognition

**The pattern:** simulate by events, with one heap per question. Things move between groups, and each group has its own order.

**Signals in the problem statement:**

- Fixed rules say what happens next. Nothing has to be optimized.
- A limited number of resources, here rooms, that become free at certain times.
- "The lowest number that is free" and "the first one that becomes free" appear next to each other.

**Related problems in this list:**

- [[nc-meeting-rooms-ii|Meeting Rooms II]]: one heap of end times, because the numbers of the rooms don't matter.
- [[cses-room-allocation|Room Allocation]]: rooms get numbers, but nobody waits, and any valid assignment is accepted.
- [[nc-single-threaded-cpu|Single Threaded CPU]]: one resource, and the choice is among the waiting tasks.
- [[nc-task-scheduler|Task Scheduler]]: also a heap for what is ready and a second group for what has to pause.
- [[nc-minimum-interval-to-include-each-query|Minimum Interval to Include Each Query]]: sorted intervals enter a heap and leave it when they have ended.

The lesson [[a10-interval-scheduling|Interval Scheduling]] has the version in which every meeting starts on time.

**Takeaway:** write down each question that the rules ask. Two questions with different orders need two structures.

## 13. 60-second revision card

**Key insight:** go through the meetings by original start. If rooms are free, the lowest number counts. If none is free, the earliest end counts. Those are two groups with two orders.

**Invariant:** after the release step, the free heap contains exactly the rooms that are empty at the meeting's start, and the busy heap contains the others with their ends.

**Complexity:** O(m log m + (m + n) log n) time, O(m + n) space.

**Code skeleton:**

```java title="Meeting rooms III: a heap of free rooms and a heap of ends" fragment="public int mostBooked(int n, int[][] meetings)"
int[][] byStart = meetings.clone();
Arrays.sort(byStart, Comparator.comparingInt((int[] m) -> m[0]));
PriorityQueue<Integer> free = new PriorityQueue<>();
for (int room = 0; room < n; room++) free.add(room);
PriorityQueue<long[]> busy = new PriorityQueue<>(
        Comparator.comparingLong((long[] e) -> e[0]).thenComparingLong(e -> e[1]));
int[] held = new int[n];
for (int[] m : byStart) {
    while (!busy.isEmpty() && busy.peek()[0] <= m[0]) free.add((int) busy.poll()[1]);
    long[] first = free.isEmpty() ? busy.poll() : new long[] {m[0], free.poll()};
    busy.add(new long[] {first[0] + m[1] - m[0], first[1]});
    held[(int) first[1]]++;
}
int best = 0;
for (int room = 1; room < n; room++) if (held[room] > held[best]) best = room;
return best;
```

**Main traps:**

- A delayed meeting keeps its length, not its end.
- `end <= start` means free, and the release is a `while`.
- The busy heap needs the room number as its second key.
- End times are `long`.
- On equal counters, the lowest room wins.

**What to say in one breath:** "I sort the meetings by start and keep two heaps: free rooms by number, busy rooms by end and then number. Before each meeting I release what has ended. If a room is free, I take the lowest. Otherwise I take the one that ends first, and the meeting starts then with its full length. I count per room. O(m log m + (m + n) log n), with `long` for the times."
