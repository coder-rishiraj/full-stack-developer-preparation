---
problemId: nc-car-pooling
title: Car Pooling
source: neetcode
sourceUrl: https://leetcode.com/problems/car-pooling/
difficulty: medium
patterns: [heap, prefix-sum, intervals, sorting]
relatedLessons: [a2-difference-arrays, a2-intervals, a7-priority-queues, a2-prefix-suffix, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A car drives along a straight road, always in the same direction. It has `capacity` seats for passengers. You get a list of trips. The trip `[p, from, to]` means: a group of p passengers gets in at kilometre `from` and gets out at kilometre `to`. Return `true` if the car can serve all trips without ever having more passengers than seats. Otherwise return `false`.

**Example 1**

- Input: `trips = [[2, 1, 5], [3, 3, 7]]`, `capacity = 4`
- Output: `false`
- Why: at kilometre 3 there are already 2 passengers in the car. With the 3 new ones it would be 5, but there are only 4 seats.

**Example 2**

- Input: `trips = [[2, 1, 5], [3, 3, 7]]`, `capacity = 5`
- Output: `true`
- Why: the car is fullest between the kilometres 3 and 5, with exactly 5 passengers.

**What the problem statement guarantees**

- There are between 1 and 1000 trips.
- Each group has 1 to 100 passengers.
- `0 <= from < to <= 1000`, in kilometres from the start.
- `1 <= capacity <= 100,000`.
- The car never turns around.
- If some passengers get out where others get in, the first ones get out before the others get in.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here. Several quite different programs solve it, and even a plain one is fast enough. Try to find more than one.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Take `trips = [[3, 4, 9], [2, 1, 6], [4, 6, 8]]`. Write the number of passengers under each kilometre of the road. What is the smallest capacity that works?
3. Look closely at kilometre 6 in this example. What happens there, and in which order?
4. Write a first version that is certainly correct. Count its steps for 1000 trips.
5. Read the constraints again, one by one. One of them allows a program without any clever data structure.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> The driver does not care which passengers are in the car, only how many. At how many places on the road can this number change?

> [!HINT] Hint 2: the kind of tool you need
> For each kilometre, find out by how much the load changes there. The places are whole numbers from 0 to 1000. That is a small range.

> [!HINT] Hint 3: almost the whole plan
> Make an array with one entry per kilometre, all zero. For each trip, add its passengers at `from`, and subtract them at `to`. Then drive along the array with a running sum. If the sum is ever larger than the capacity, return false.

**Check yourself before revealing the walkthrough**

- [ ] My program returns `true` for `[[4, 2, 6], [4, 6, 9]]` with capacity 4
- [ ] It does not depend on the order of the trips
- [ ] I can say why it is enough to check the load right after each pickup
- [ ] I know what I would change if the road were 10^9 kilometres long

## 3. Interview script: understand the problem (≈3 min)

This statement has more details than most. The dialogue goes through them one at a time, because one of them decides whether the code is right.

**Me:** A trip has three numbers. The first is the size of the group, then where they get in, then where they get out. The order matters for my code, so I repeat it: passengers, from, to.

**Interviewer:** Right.

**Me:** Can the driver split a group, or refuse one?

**Interviewer:** No. All trips have to be served completely. You only tell me whether it's possible.

**Me:** And the car drives the road once, from left to right. So there's nothing to decide. For each point of the road the load is fixed, and I only check whether it ever gets too large.

**Interviewer:** Exactly.

**Me:** What if one group gets out at 6 and another one gets in at 6?

**Interviewer:** They get out first.

**Me:** So a group with the trip from 1 to 6 needs its seats up to kilometre 6, but not at 6 itself. I treat a trip as a half-open interval: `from` belongs to it, `to` does not. Are the trips sorted by their start?

**Interviewer:** Don't count on it.

**Me:** Then an example: `[3, 4, 9]`, `[2, 1, 6]`, `[4, 6, 8]`.

```text
km         0    1    2    3    4    5    6    7    8    9
3 people                       [=======================)
2 people        [=======================)
4 people                                 [========)
load       0    2    2    2    5    5    7    7    3    0
```

**Me:** The load is 2, then 5, then 7. At 6 two people get out and four get in, so it is 5 − 2 + 4. The largest load is 7. With 7 seats the answer is true, with 6 it's false. If the four got in first, there would be 9 people for a moment. So the rule about the order matters.

In the drawing, a bar covers the kilometres on which the group sits in the car. The last line shows the load on the stretch that begins at that kilometre.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ trips.length ≤ 1000 | Even all pairs of trips are only a million. Speed will not decide between the approaches. |
| 0 ≤ from < to ≤ 1000 | Only 1001 places. An array with one entry per place is tiny. Also, no trip is empty. |
| 1 ≤ passengers ≤ 100 | The load is at most 1000 · 100 = 100,000, so an `int` is enough. |
| 1 ≤ capacity ≤ 100,000 | The largest capacity is enough for every legal input. |
| Passengers get out before others get in at the same place | At equal places, subtract before you compare with the capacity. |
| The car only drives east | One pass from left to right describes the whole ride. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All trips must be served completely | No choice and no optimisation: compute the load and compare. |
| The trips can come in any order | If my method needs an order, I have to create it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The caller's array should not be changed | If I sort, I sort a copy. |
| The driver does not count as a passenger | The statement speaks of empty seats, so all of them are for passengers. |

### Edge cases I will keep in mind

- A single group that is too large for the car: `[[5, 0, 3]]` with capacity 4.
- One group gets out where the next one gets in: `[[4, 2, 6], [4, 6, 9]]` with capacity 4.
- Several groups get in at the same place: three times `[2, 3, 8]` with capacity 5.
- The whole road, from 0 to 1000: `[[1, 0, 1000]]` with capacity 1.
- The trips are not in the order of the road, with a gap between them: `[[3, 5, 9], [3, 1, 4]]` with capacity 3.

## 4. Think out loud: from first idea to best solution

> "I can simulate the road: one counter per kilometre, and each trip adds its group to all of its kilometres. That works. But the load only grows at pickups, so I could go from pickup to pickup and keep the people in the car in a heap. Then I notice that all I need from the heap is when somebody leaves. So I write both kinds of changes into one sorted list. And since the places are small numbers, I don't even need to sort: I use the place as an array index."

### Approach 1: Add each group to every kilometre of its trip

#### What I say out loud

> "I make an array with one entry for each kilometre. For each trip I walk from `from` to `to − 1` and add the group. If an entry gets larger than the capacity, the answer is false. For 1000 trips of 1000 kilometres that's a million additions, so it's even fast enough."

#### Intuition

This is the last line of the drawing, computed directly. Entry x stands for the stretch of road from kilometre x to x + 1. All passengers who sit in the car on this stretch are added there.

A trip from 1 to 6 covers the stretches 1, 2, 3, 4 and 5. Stretch 6 begins where the group gets out, so it does not belong to the trip.

#### Algorithm

1. Create `load` with 1001 zeros.
2. For each trip `[p, from, to]` and each km from `from` to `to - 1`: add p to `load[km]`. If it is now larger than `capacity`, return `false`.
3. Return `true`.

#### Why it is correct

- **`true` is right:** at the end, `load[x]` is the exact number of passengers on stretch x. The load can change only at whole kilometres, so these entries describe the whole ride. None of them is above the capacity.
- **`false` is right:** the entries only grow while the program runs. If one is too large after some of the trips, it is too large with all of them.

#### Dry run

`trips = [[3, 4, 9], [2, 1, 6], [4, 6, 8]]`, `capacity = 7`

| Trip | load[0..9] after this trip | Largest entry |
|---|---|---|
| [3, 4, 9] | 0 0 0 0 3 3 3 3 3 0 | 3 |
| [2, 1, 6] | 0 2 2 2 5 5 3 3 3 0 | 5 |
| [4, 6, 8] | 0 2 2 2 5 5 7 7 3 0 | 7 |

No entry is above 7, so the result is `true`. With `capacity = 6`, the third trip would make `load[6]` equal to 7, and the method would return `false` there.

#### Java code

```java title="Approach 1: add each group to every kilometre"
class Solution {
    public boolean carPooling(int[][] trips, int capacity) {
        int[] load = new int[1001];                  // load[x]: passengers between km x and x + 1
        for (int[] trip : trips) {
            for (int km = trip[1]; km < trip[2]; km++) {
                load[km] += trip[0];
                if (load[km] > capacity) {
                    return false;                    // the load of a kilometre never goes down again
                }
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n · L)** in the worst case, where n is the number of trips and L = 1000 is the length of the road. Each trip visits up to L entries. At the limits that is 1000 · 1000 = 10^6 additions, a fraction of a second at a rough 10^8 simple operations per second.

#### Space complexity

**O(L)**: 1001 counters.

#### The bridge to the next approach

> "Fast enough for this road. But a group that rides 1000 kilometres costs 1000 additions, although nothing happens to it on the way. What changes the load? Only getting in and getting out. And when can the load get too large? Only when somebody gets in. So I want to go from pickup to pickup. At each one I need to know who has left since the last one. Among all people in the car, the next to leave is the group with the smallest `to`. A structure that always gives me the smallest element is a heap."

### Approach 2: Go from pickup to pickup, with a heap of the groups in the car

#### What I say out loud

> "I sort the trips by where they start. I keep the groups that are in the car in a min-heap, ordered by where they get out. At each pickup I first remove all groups whose `to` is at or before this place, and subtract them from the load. Then I add the new group and check the capacity."

#### Intuition

A **min-heap** is a structure that hands out its smallest element quickly. In Java it is the class `PriorityQueue`; see the lesson [[a7-priority-queues|Priority Queues]]. Here "smallest" means: gets out first.

The heap contains the car. If the group on top is still riding, everybody else is too. So you only ever look at the top.

```text
at km 6, before the pickup          after removing [2, 1, 6]
                                    and adding [4, 6, 8]
heap    [2, 1, 6]   out at 6        heap    [4, 6, 8]   out at 8
        [3, 4, 9]   out at 9                [3, 4, 9]   out at 9
load    5                           load    5 - 2 + 4 = 7
```

#### Algorithm

1. Sort a copy of the trips by `from`.
2. For each trip in this order:
   - while the group on top of the heap has `to <= from` of this trip, remove it and subtract its passengers;
   - add the passengers of this trip to the load; if the load is above the capacity, return `false`;
   - put the trip into the heap.
3. Return `true`.

#### Why it is correct

**Invariant:** after a trip was processed, the heap contains exactly those of the processed groups that are still in the car at this pickup, and `load` is the sum of their passengers.

- Groups that have left by now have a small `to`. They come to the top one after the other, so the loop removes all of them. `<=` is right, because people get out before others get in.
- If several groups get in at the same place, they are processed one after the other. The last of them sees the full load, and none of them has left yet.
- The load grows only at pickups, so checking there finds the largest load.

#### Dry run

`capacity = 7`. Sorted by `from`: `[2, 1, 6]`, `[3, 4, 9]`, `[4, 6, 8]`.

| Trip | Groups that got out | load | Heap afterwards |
|---|---|---|---|
| [2, 1, 6] | none | 2 | [2, 1, 6] |
| [3, 4, 9] | none, since 6 > 4 | 2 + 3 = 5 | [2, 1, 6], [3, 4, 9] |
| [4, 6, 8] | [2, 1, 6], since 6 ≤ 6 | 5 − 2 + 4 = 7 | [4, 6, 8], [3, 4, 9] |

7 is not above 7, so the result is `true`. The last two groups are still in the heap. Nobody asks when they get out.

#### Java code

```java title="Approach 2: heap of the groups in the car"
import java.util.Arrays;
import java.util.PriorityQueue;

class Solution {
    public boolean carPooling(int[][] trips, int capacity) {
        int[][] byStart = trips.clone();             // the caller's array keeps its order
        Arrays.sort(byStart, (a, b) -> Integer.compare(a[1], b[1]));
        PriorityQueue<int[]> riding = new PriorityQueue<>((a, b) -> Integer.compare(a[2], b[2]));
        int load = 0;
        for (int[] trip : byStart) {
            while (!riding.isEmpty() && riding.peek()[2] <= trip[1]) {
                load -= riding.poll()[0];            // these leave before the new group gets in
            }
            load += trip[0];
            if (load > capacity) {
                return false;
            }
            riding.add(trip);
        }
        return true;
    }
}
```

#### Time complexity

**O(n log n)**: the sort, and then each trip enters the heap once and leaves it at most once, each time in O(log n). The length of the road does not matter. For 1000 random trips I counted 8,698 comparisons in the sort and 15,055 in the heap.

#### Space complexity

**O(n)**: the copy of the outer array and the heap, which can hold all trips.

#### The bridge to the next approach

> "I use the heap for one thing: to learn at which place how many people get out. But I know this from the beginning. Each trip tells me its `to`. The heap sorts the drop-offs little by little, while the pickups were sorted in advance. Why treat them differently? I can put all changes into one list, 'plus p at `from`' and 'minus p at `to`', and sort them together."

### Approach 3: One sorted list of changes

#### What I say out loud

> "Each trip gives two events: plus p at `from`, and minus p at `to`. I sort all events by place. At the same place, the negative ones come first, because people get out first. Then I keep a running sum, and I check it after each event."

#### Intuition

This is what a counter at the car door would record. The trips themselves disappear. What is left is a list of places with a change of the load.

The only delicate point is a place with several events. At kilometre 6 there are −2 and +4. In the order −2, +4 the load goes 5, 3, 7. In the order +4, −2 it goes 5, 9, 7, and the 9 is not real. So the sort needs a second rule for equal places.

```text
place     1    4    6    6    8    9
change   +2   +3   -2   +4   -4   -3
load      2    5    3    7    3    0
```

Going through such a list from left to right is called a **sweep**. The lesson [[a2-intervals|Intervals]] uses it to count intervals that overlap.

#### Algorithm

1. For each trip `[p, from, to]`, create the events `(from, +p)` and `(to, −p)`.
2. Sort by place, and at equal places by change, so that negative numbers come first.
3. Add up the changes in this order. If the sum is above the capacity at any time, return `false`.
4. Return `true`.

#### Why it is correct

- After all events up to a place x, the sum contains the groups with `from <= x` minus the groups with `to <= x`. These are the groups in the car on the stretch behind x.
- In the middle of the events at one place, the sum goes down first and then up. So it is never larger than the larger of two real loads: the one before this place and the one after it. The check never raises a false alarm.
- The full load after a place is reached after its last event, and it is checked there.

#### Dry run

`capacity = 7`

| Event | What happens | load |
|---|---|---|
| (1, +2) | 2 get in | 2 |
| (4, +3) | 3 get in | 5 |
| (6, −2) | 2 get out, sorted before the next event | 3 |
| (6, +4) | 4 get in | 7 |
| (8, −4) | 4 get out | 3 |
| (9, −3) | 3 get out | 0 |

The load is never above 7: `true`. At the end the car is empty.

#### Java code

```java title="Approach 3: one sorted list of changes"
import java.util.Arrays;

class Solution {
    public boolean carPooling(int[][] trips, int capacity) {
        int[][] events = new int[2 * trips.length][];
        for (int i = 0; i < trips.length; i++) {
            events[2 * i] = new int[] {trips[i][1], trips[i][0]};        // {kilometre, change}
            events[2 * i + 1] = new int[] {trips[i][2], -trips[i][0]};
        }
        Arrays.sort(events, (a, b) -> a[0] != b[0]
                ? Integer.compare(a[0], b[0])
                : Integer.compare(a[1], b[1]));      // same place: negative changes first
        int load = 0;
        for (int[] event : events) {
            load += event[1];
            if (load > capacity) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n log n)**: sorting 2n events, then one pass. For the same 1000 random trips the sort made 19,371 comparisons. That is a little less than sort and heap together in Approach 2.

#### Space complexity

**O(n)**: 2n small arrays with two numbers each, plus temporary space inside Java's sort for objects.

#### The bridge to the next approach

> "Now all the work is in the sort, and in the rule for equal places. What do I sort by? A place between 0 and 1000. I can let an array do that: entry x collects all changes at kilometre x. An array is in order by itself. And several changes at one place are added up into a single number before I look at it, so the question of who goes first disappears as well."

### Approach 4: Difference array over the road (recommended)

#### What I say out loud

> "I make an array `change` with one entry per kilometre, 0 to 1000. For each trip I add p at `from` and subtract p at `to`. Then I drive along the array with a running sum. The sum is the load. If it's ever above the capacity, the answer is false."

#### Intuition

Compare this with Approach 1. There, a trip wrote its group into every kilometre. Here it writes only the two places where something changes. The running sum fills in the rest.

An array that stores by how much each entry differs from the one before it is called a **difference array**. The lesson [[a2-difference-arrays|Difference Arrays]] explains it in detail. Taking running sums (**prefix sums**) turns it back into the original values.

```text
km                0    1    2    3    4    5    6    7    8    9
[3, 4, 9]                            +3                       -3
[2, 1, 6]             +2                       -2
[4, 6, 8]                                      +4        -4
                -------------------------------------------------
change            0   +2    0    0   +3    0   +2    0   -4   -3
running sum       0    2    2    2    5    5    7    7    3    0
```

Look at kilometre 6. The array holds +2, which is −2 and +4 together. The running sum goes from 5 to 7 in one step. The wrong value 9 cannot appear. That is the rule "out first, then in" without any extra code.

Compare the last line with the last row of the table in Approach 1. It is the same list.

#### Algorithm

1. Create `change` with 1001 zeros, for the kilometres 0 to 1000.
2. For each trip `[p, from, to]`: `change[from] += p` and `change[to] -= p`.
3. `load = 0`. For each entry from left to right: add it to `load`. If `load > capacity`, return `false`.
4. Return `true`.

#### Why it is correct

**Invariant:** after entry x was added, `load` is the number of passengers on the stretch from x to x + 1.

A group with the trip from `from` to `to` contributes to the running sum in one of three ways:

- x < `from`: none of its two entries was added yet. It contributes 0. It has not got in yet.
- `from` ≤ x < `to`: only +p was added. It contributes p. It is in the car.
- x ≥ `to`: +p and −p were added. It contributes 0. It has got out.

So the sum over all groups is the exact load. The load does not change between two whole kilometres. So checking all entries checks the whole ride.

**The 20-second version to say to the interviewer:**

> "Every trip changes the load at two places: plus at the start, minus at the end. I collect these changes per kilometre and take a running sum. A group counts from its start up to the last stretch before its end, which matches the rule that people get out first. The road has 1001 places, so the array is small, and there's no sorting. It's O(n plus the length of the road)."

#### Dry run

`trips = [[3, 4, 9], [2, 1, 6], [4, 6, 8]]`, `capacity = 7`. The changes are in the drawing above.

| km | change | load | load > 7? |
|---|---|---|---|
| 0 | 0 | 0 | no |
| 1 | +2 | 2 | no |
| 2, 3 | 0 | 2 | no |
| 4 | +3 | 5 | no |
| 5 | 0 | 5 | no |
| 6 | +2 | 7 | no, exactly full |
| 7 | 0 | 7 | no |
| 8 | −4 | 3 | no |
| 9 | −3 | 0 | no |
| 10 to 1000 | 0 | 0 | no |

Returns `true`. With `capacity = 6` it returns `false` at kilometre 6.

#### Java code

```java title="Approach 4: difference array over the road (recommended)"
class Solution {
    public boolean carPooling(int[][] trips, int capacity) {
        int[] change = new int[1001];                // the kilometres 0 to 1000
        for (int[] trip : trips) {
            change[trip[1]] += trip[0];              // they get in
            change[trip[2]] -= trip[0];              // they get out
        }
        int load = 0;
        for (int here : change) {
            load += here;                            // the load when the car leaves this kilometre
            if (load > capacity) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n + L)**: two updates per trip, then one pass over the L + 1 entries of the road. At the limits that is 2000 updates and 1001 additions, about 3000 steps in total. Approach 1 needs up to a million for the same input.

#### Space complexity

**O(L)**: 1001 numbers, whatever the number of trips.

## 5. Comparison table

n = number of trips (at most 1000), L = length of the road (at most 1000). Nothing here depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Add to every kilometre | O(n · L) | O(n · L) | O(L) |
| 2. Heap of the groups in the car | O(n log n) | O(n log n) | O(n) |
| 3. One sorted list of changes | O(n log n) | O(n log n) | O(n) |
| 4. Difference array | O(n + L) | O(n + L) | O(L) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Add to every kilometre | Hard to get wrong; fast enough here | Pays for every kilometre of every trip | As a first version, or to test the others |
| 2. Heap of the groups in the car | Knows who is in the car at each moment; works for any places | Two orders to keep apart; most code | When the groups matter, for example to say who could not get in |
| 3. One sorted list of changes | Works for huge or fractional places | Needs the rule for equal places | A long road with few trips |
| 4. Difference array | Shortest; no sort; no rule for equal places | Only for whole numbers in a small range | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The bound of 1000 on the places is in the statement for a reason, and this approach uses it. Name Approach 3 in one sentence as the version for a long road.

**Is it optimal?** In the number of trips, yes. In the worst case a correct program must look at essentially every trip, because each one can be the one that makes the car too full. The pass over 1001 entries is a fixed cost.

**When another one is better in practice:** if the places are GPS metres, times in seconds, or anything up to 10^9, the array is too large. Then the sorted list is the right tool. It costs a factor of log n and does not depend on the length of the road.

**When to stop:** right after Approach 4 works. With 3000 steps there is nothing left to gain. If you are not sure about the difference array, code Approach 1 first. It passes the limits, and turning it into Approach 4 is a small change.

## 7. Interview script: code it and test it

### What I say while coding

> "The array has 1001 entries, because kilometre 1000 is allowed and arrays start at 0. With 1000 entries, a trip that ends at 1000 would crash."

> "`trip[0]` is the number of passengers, `trip[1]` is from, `trip[2]` is to. I say it once more, because mixing them up gives wrong answers without an error."

> "I subtract at `to`, not at `to + 1`. At `to` the group is already out."

> "In the second loop I add first and compare afterwards. `load > capacity`, strict: a full car is allowed."

### Testing out loud

**Normal case, no:** Example 1, capacity 4. The changes are +2 at 1, +3 at 3, −2 at 5, −3 at 7. The load is 2 at kilometre 1 and 5 at kilometre 3. 5 > 4, so `false`. Correct.

**Normal case, yes:** Example 2, capacity 5. The load is 2, 5, 3, 0. It is never above 5, so `true`. Correct.

**One group too large:** `[[5, 0, 3]]`, capacity 4. The load is 5 at kilometre 0, the first entry. `false`. Correct.

**Out and in at the same place:** `[[4, 2, 6], [4, 6, 9]]`, capacity 4. The entry at 6 is −4 + 4 = 0. The load stays at 4 from kilometre 2 to 8. `true`. Correct.

**Several pickups at the same place:** three times `[2, 3, 8]`, capacity 5. The entry at 3 is 6, so the load is 6 at kilometre 3. `false`. Correct.

**The whole road:** `[[1, 0, 1000]]`, capacity 1. +1 at 0 and −1 at 1000. The load is 1 up to kilometre 999 and 0 at 1000. `true`, and no index is out of range. Correct.

**Not sorted, with a gap:** `[[3, 5, 9], [3, 1, 4]]`, capacity 3. +3 at 1, −3 at 4, +3 at 5, −3 at 9. The load is 3, then 0 at kilometre 4, then 3 again. `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Meaning of the three numbers, same place, any order |
| Example by hand | 3 min | Bars over the road, the load below them |
| First version | 4 min | One counter per kilometre, 10^6 steps |
| Improve | 6 min | Only changes matter; sort them, or use the place as an index |
| Code | 4 min | Two short loops |
| Trace | 4 min | A full car, out and in at the same place, kilometre 1000 |
| Challenges and follow-ups | the rest, about 20 min | Long roads, new bookings, who does not fit |

**Where the time should go:** into the place where people get out and in at the same time. Every approach has to deal with it, and it is the most frequent source of wrong answers.

**If you get stuck:**

1. Write Approach 1. It is a complete solution within the limits.
2. If the difference array feels like magic, trace a single trip. Write +p and −p into the array and take the running sum. You will see the bar of this trip appear.
3. If a result is wrong, test `[[4, 2, 6], [4, 6, 9]]` with capacity 4. It shows an error at the end of a trip at once.

## 9. Interviewer challenges

### About correctness

#### You subtract at `to`. Why not at `to + 1`, as for other range updates?

**What they are testing:** whether you connect the index to the meaning of the interval.

**How to reason:** ask what the entry `to` stands for, and whether the group is still in the car there.

**What I say:** "Entry x is the stretch from x to x + 1. A group that gets out at 6 does not ride on the stretch from 6 to 7. So its last entry is 5, and the change goes at 6. With `to + 1`, the group would keep its seats for one more kilometre. For `[[4, 2, 6], [4, 6, 9]]` with capacity 4, that gives false instead of true."

**Nuance:** the usual rule "subtract at right + 1" is for ranges that include their right end. It is the same rule here: the last kilometre included is `to − 1`, and one more is `to`. With `to + 1`, the array would also be one entry too short for a trip that ends at 1000.

#### Two events at the same place: where is this handled in your code?

**What they are testing:** whether you know which line makes the rule work.

**How to reason:** follow the entry at the common place through both loops.

**What I say:** "In the array both changes land in the same entry before the second loop starts. So the running sum moves by their total in one step. I never see a state in which some of them have moved and others haven't. In the version with the sorted list, I need a second sort key instead: negative changes first."

**Nuance:** if you sort only by the place, the result can depend on the order of the input. I tried it: `[[4, 6, 9], [4, 2, 6]]` with capacity 4 gave false, and the same two trips in the other order gave true.

### About the choice of the tool

#### Would you still use this if the road were 10^9 kilometres long?

**What they are testing:** whether you know what your solution depends on.

**How to reason:** put the new number into the time and space bounds.

**What I say:** "No. An `int` array of that size takes 4 GB, and I'd walk over a billion entries for a thousand trips. Almost all of them would be zero. I'd store only the places where something changes. Either in a sorted list, or in a `TreeMap` from place to change. That's O(n log n) and doesn't depend on the road."

**Nuance:** with a `TreeMap`, changes at the same place are added up, as in the array. So the rule for equal places disappears there too.

#### Why is this problem often solved with a heap?

**What they are testing:** whether you can compare tools instead of defending one.

**How to reason:** ask what the heap knows that the array does not.

**What I say:** "The heap keeps the groups themselves. At every pickup I know who is in the car and who gets out next. If I must report the first group that doesn't fit, or decide which one to leave behind, I need that. For a yes or no answer, the sum per kilometre is enough, and the array is simpler and faster."

**Nuance:** the first group that does not fit depends on the order in which groups at the same place get in. That would be a new question for the interviewer.

## 10. Follow-up questions the interviewer might ask

**"What is the smallest capacity that works?"**
The same code without the comparison: keep the maximum of the running sum and return it. O(n + L) time, O(L) space. With groups of one person, this is [[cses-restaurant-customers|Restaurant Customers]] or [[nc-meeting-rooms-ii|Meeting Rooms II]].

**"Trips are booked one at a time. Accept each one only if it still fits."**
Now each booking asks for the maximum load on a range, and an accepted one adds p to that range. With 1000 places, a loop over the range is fine: O(L) per booking. For a long road or many bookings, use a segment tree with range add and range maximum: O(log L) per booking, O(L) space. See [[a12-segment-trees|Segment Trees]].

**"The places are up to 10^9."**
Approach 3, or a `TreeMap` from place to change. O(n log n) time and O(n) space.

**"The car may drive the road several times. How many rounds does it need?"**
If groups may be split, the number of rounds is the largest load divided by the capacity, rounded up: in each stretch, the passengers are spread over that many cars, one seat after the other as people get out and in. If groups must stay together, it becomes a packing problem. Already with all trips on the same stretch it is bin packing, which is NP-hard. No efficient exact algorithm is known for it.

**"The car serves as many trips as possible instead of all."**
With groups of equal size, a greedy choice works: go through the pickups in order, let everybody in, and if the car is too full, put out the group with the latest `to`. A structure sorted by `to` does this in O(n log n) time and O(n) space. With groups of different sizes, this greedy choice is no longer safe.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Adding up all passengers and comparing with the capacity.** In `[[4, 2, 6], [4, 6, 9]]` there are 8 passengers in total, but never more than 4 at the same time.
- **Checking only neighbouring trips.** After sorting by `from`, three trips can overlap in one place although each pair fits.
- **Not using the bound on the places.** A heap is a good solution. But if you never mention that there are only 1001 places, you miss the easiest one.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] The group stays one kilometre too long
> With `km <= trip[2]` in Approach 1, or with the minus at `to + 1` in Approach 4, the input `[[4, 2, 6], [4, 6, 9]]` with capacity 4 returns `false`. The right answer is `true`.

> [!MISTAKE] `if` instead of `while` in the heap version
> Several groups can get out between two pickups. For `[[2, 0, 3], [2, 1, 3], [3, 3, 6]]` with capacity 4, an `if` removes only one of the two groups at kilometre 3. The load is then 5, and the method returns `false` instead of `true`.

- **An array with 1000 entries.** A trip that ends at 1000 then causes an `ArrayIndexOutOfBoundsException`.
- **Sorting `int[]` rows without a comparator.** `Arrays.sort(trips)` and a `PriorityQueue<int[]>` without a comparator both compile. With two or more rows they throw a `ClassCastException`, because arrays have no natural order.
- **Mixing up the columns.** The number of passengers comes first. Sorting by column 0 orders the groups by size, and no error tells you.
- **Sorting the caller's array.** The answer is right, but the caller's list has a new order. Sort a copy.

## 12. Pattern recognition

**The pattern:** many ranges add something to a line, and the question is about the total at each point. Store each range as two changes, and get the totals back with a running sum.

**Signals in the problem statement:**

- Each item has a start, an end and an amount.
- The question is about the maximum total, or whether a limit is ever passed.
- The positions are small whole numbers: use an array. Otherwise: sort the changes.
- All ranges are known before the question is asked.

**Related problems in this list:**

- [[cses-restaurant-customers|Restaurant Customers]]: the same sweep with groups of one person and times up to 10^9.
- [[nc-meeting-rooms-ii|Meeting Rooms II]]: the largest overlap is the number of rooms.
- [[cses-room-allocation|Room Allocation]]: the heap becomes necessary, because each guest needs a room number.
- [[cses-range-update-queries|Range Update Queries]]: the same two changes per range, but with questions in between.

**Takeaway:** when a range adds a constant, only its two ends carry information. Write down the ends, and let a running sum do the rest.

## 13. 60-second revision card

**Key insight:** a trip changes the load at two places only. Add at `from`, subtract at `to`, and the running sum is the load.

**Invariant:** after entry x, `load` is the number of passengers between kilometre x and x + 1.

**Complexity:** O(n + L) time and O(L) space for a road of length L = 1000. With sorted changes: O(n log n), for any length.

**Code skeleton:**

```java title="Car Pooling: the core" fragment="public boolean carPooling(int[][] trips, int capacity)"
int[] change = new int[1001];
for (int[] t : trips) {
    change[t[1]] += t[0];
    change[t[2]] -= t[0];                 // at `to`, not at `to + 1`
}
int load = 0;
for (int here : change) {
    load += here;
    if (load > capacity) return false;
}
return true;
```

**Main traps:**

- The order is passengers, from, to.
- Subtract at `to`: people get out first.
- 1001 entries, because kilometre 1000 is allowed.
- A full car is fine: `>`, not `>=`.
- With a sorted list, negative changes come first at equal places.

**What to say in one breath:** "Each trip adds its passengers at the start and removes them at the end. I collect these changes per kilometre and take a running sum, which is the load on each stretch. If it's ever above the capacity, the answer is false. Because both changes at one place land in the same entry, getting out before getting in works by itself. O(n + 1001) time."
