---
problemId: cses-restaurant-customers
title: Restaurant Customers
source: cses
sourceUrl: https://cses.fi/problemset/task/1619
difficulty: easy
patterns: [sorting-searching, intervals, sorting, two-pointers]
relatedLessons: [a2-intervals, a2-difference-arrays, a2-sorting-based, a2-two-pointers, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A restaurant kept a list of its n customers. For each one it wrote down when the customer came in and when the customer left. How many customers were inside at the fullest moment of the day? Print that number.

**Example 1** (the CSES example)

- Input: 3 customers with the times `5 8`, `2 4` and `3 9`.
- Output: `2`
- Why: from 3 to 4 the second and the third customer are inside together. From 5 to 8 it is the first and the third. All three are never there at once, because the second one left at 4 and the first one came at 5.

**Example 2** (an extra example)

- Input: 5 customers with the times `3 10`, `1 4`, `6 12`, `5 7` and `11 14`.
- Output: `3`
- Why: from 6 to 7 the customers 1, 3 and 4 are inside.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a < b ≤ 10^9 for the arrival time a and the leaving time b of each customer.
- All arrival and leaving times are distinct: no number appears twice in the whole list.
- Input: n on the first line, then one line `a b` per customer. Output: one integer.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. The final program is short. The useful exercise is to find out which moments of the day matter, and what you need to know at each of them.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Draw the five customers of Example 2 as bars above a time line. Read the answer from the drawing.
3. Write a slow method that is certainly correct. Count its steps for n = 200,000.
4. Find what the slow method computes again and again.
5. Trace your final program on Example 2.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Stand at the door with a counter. When does the number on it change? When can it reach a new record?

> [!HINT] Hint 2: the kind of tool you need
> The door does not care who comes or goes. It only sees arrivals and departures, in the order of time. The input is not in that order.

> [!HINT] Hint 3: almost the whole plan
> Sort all arrival times. Sort all leaving times separately. Go through the arrivals in order. At each one, move a second position forward over the leaving times that are already in the past. The number inside is the arrivals so far minus the departures so far. Keep the largest value.

**Check yourself before revealing the walkthrough**

- [ ] My program prints `2` for Example 1 and `3` for Example 2
- [ ] I can say why I only need to look at the moments when somebody arrives
- [ ] I can say what my program does if one customer leaves at 5 and another arrives at 5, and why the judge never tests it
- [ ] I know how many steps my program needs for n = 200,000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get an arrival and a leaving time per customer, and I return the largest number of customers who are inside at the same moment. Only the number, not the moment?

**Interviewer:** Only the number.

**Me:** Is the list sorted by arrival?

**Interviewer:** Look at the example.

**Me:** 5, 2, 3. So it's in no order. What if one customer leaves at 5 and another one comes at 5? Do I count both?

**Interviewer:** What does the statement say about that?

**Me:** All arrival and leaving times are distinct. So two things never happen at the same time, and the question can't come up. I'd still like my code to have a defined behaviour. I'll let the leaving customer go first, as if a seat that is freed at 5 can be used at 5.

**Interviewer:** Fine. What sizes do you expect?

**Me:** Up to 200,000 customers and times up to 10^9, with one second. So I can't compare all pairs, and I can't keep one counter per moment of time either. Let me do an example by hand: `3 10`, `1 4`, `6 12`, `5 7`, `11 14`.

```text
time          1   2   3   4   5   6   7   8   9   10  11  12  13  14
customer 1            [==========================)
customer 2    [==========)
customer 3                        [======================)
customer 4                    [======)
customer 5                                            [==========)
inside        1   1   2   1   2   3   2   2   2   1   2   1   1   0
```

**Me:** The last line counts the bars above each time. The largest number is 3, at time 6. And I notice that the count goes up only where a bar begins.

The `[` stands at the arrival, which counts as inside. The `)` stands directly before the leaving time, because from then on the customer is gone.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | Comparing every customer with every other one takes 4 · 10^10 steps, far too many. Sorting is fine. |
| 1 ≤ a < b ≤ 10^9 | An `int` array with one entry per moment would take 4 GB, and the limit is 512 MB. The times fit in an `int`. |
| All times are distinct | No two events happen together, so the order of all events is unique. |
| a < b | Everybody stays for some time. The latest leaving time is after every arrival. |
| Time limit 1 s | 400,000 numbers to read: `BufferedReader`, not `Scanner`. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only the largest number is wanted | I don't store when it happened or who was there. |
| The list is in no particular order | If I need an order in time, I have to create it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| If a leaving time and an arrival were equal, the leaving customer would go first | The statement rules this out, so it cannot affect the answer. I fix it so that all versions of my code agree. |
| The input has exactly the format of the example | I read numbers separated by spaces or line breaks and check nothing. |

### Edge cases I will keep in mind

- One customer.
- Nobody ever meets anybody: `5 6`, `1 2`, `3 4`.
- Everybody is inside at the same time.
- One customer stays the whole day while others come and go: `1 10`, `2 3`, `4 5`.
- The times at the ends of the allowed range: `1 1000000000` and `2 999999999`.

## 4. Think out loud: from first idea to best solution

> "The number inside only grows when somebody arrives. So the maximum is reached at an arrival. I can count the customers at each arrival time: correct, but quadratic. Then I notice that from one arrival to the next, the count changes only a little. If I go through the events in the order of time, I can carry the count along. That costs a sort and one pass."

### Approach 1: Count the customers at every arrival (too slow)

#### What I say out loud

> "Between two events nothing changes. A departure makes the number smaller. So a new maximum can only appear at an arrival. There are n arrivals. For each of them I go through all customers and count who is inside at that time. The largest count is the answer."

#### Intuition

The day has up to 10^9 moments, but almost all of them are uninteresting. Look at the last line of the drawing in section 3: `1 1 2 1 2 3 2 2 2 1 2 1 1 0`. A number grows only below the start of a bar. If you know the count at the n arrivals, you know the maximum.

A customer (a, b) is inside at time t if a ≤ t and t < b: already here, and not gone yet.

#### Algorithm

1. Read all customers.
2. For each arrival time t, count the customers with a ≤ t < b.
3. Print the largest count.

#### Why it is correct

- **It never prints too much:** each count is the real number of customers inside at some moment.
- **It never prints too little:** take any moment with the maximum number inside. Go back in time to the latest arrival at or before it. Between that arrival and the chosen moment nobody arrived, so the number did not grow. At the arrival it was at least as large. The program looks at that arrival.

#### Dry run

Example 2: `3 10`, `1 4`, `6 12`, `5 7`, `11 14`.

| Arrival looked at | Customers inside then | Count | Best so far |
|---|---|---|---|
| 3 (customer 1) | 1, 2 | 2 | 2 |
| 1 (customer 2) | 2 | 1 | 2 |
| 6 (customer 3) | 1, 3, 4 | 3 | 3 |
| 5 (customer 4) | 1, 4 | 2 | 3 |
| 11 (customer 5) | 3, 5 | 2 | 3 |

Prints `3`. Each row needed a look at all five customers.

#### Java code

```java title="Approach 1: count the customers at every arrival (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[] arrive = new int[n], leave = new int[n];
        for (int i = 0; i < n; i++) {
            arrive[i] = nextInt();
            leave[i] = nextInt();
        }
        int best = 0;
        for (int i = 0; i < n; i++) {
            best = Math.max(best, countPresent(arrive, leave, arrive[i]));
        }
        System.out.println(best);
    }

    /** How many customers are in the restaurant at this time. */
    static int countPresent(int[] arrive, int[] leave, int time) {
        int present = 0;
        for (int i = 0; i < arrive.length; i++) {
            if (arrive[i] <= time && time < leave[i]) present++;
        }
        return present;
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n²)**: n arrivals, and for each a loop over all n customers. For n = 200,000 that is 4 · 10^10 checks. At a rough 10^8 simple operations per second, that is several minutes. The limit is one second.

#### Space complexity

**O(n)** for the two arrays with the input. Beyond them, a few variables.

#### The bridge to the next approach

> "At the arrival at 5 I count the customers 1 and 4. At the arrival at 6 I count again from zero, and find 1, 3 and 4. But between 5 and 6 only one thing happened: customer 3 came in. So the new count is the old one plus one. I want to carry the count along instead of recounting. For that I must go forward in time, and I must notice the departures in between as well. An array with a counter for each moment would need 10^9 entries, but only 2n moments matter. So I put those 2n events into one list and sort it."

### Approach 2: One sorted list of events

#### What I say out loud

> "Each customer is two events: plus one when they arrive, minus one when they leave. I sort all 2n events by time and keep a running count. The largest value it ever has is the answer. To sort with a plain `int` array, I put the kind of the event into the last bit of the number."

#### Intuition

This is the person at the door with a counter. Every arrival is a click up, every departure a click down. Who it was does not matter.

The list must be in the order of time. It also has to remember for each time whether it was an arrival. A small trick keeps this in one number: store `2 · time + 1` for an arrival and `2 · time` for a departure. Doubling keeps the order of the times, and it frees the last bit for the kind.

```text
customer 3 10   ->   arrival  3:  2*3+1  =  7     (odd: up)
                     leaving 10:  2*10   = 20     (even: down)

all events of Example 2, sorted:
 3    7    8   11   13   14   20   23   24   28
 1in  3in  4out 5in 6in  7out 10out 11in 12out 14out
```

The largest possible number is 2 · 10^9 + 1. That still fits in an `int`, whose limit is 2,147,483,647.

This way of moving an imaginary vertical line over the time axis, and stopping only where something changes, is called a **sweep line**. The lesson [[a2-intervals|Intervals]] introduces it.

#### Algorithm

1. Put `2a + 1` and `2b` into an array for each customer (a, b).
2. Sort the array.
3. Start with `present = 0`. For each event: add 1 if it is odd and update the maximum, or subtract 1 if it is even.
4. Print the maximum.

#### Why it is correct

**Invariant:** after an event is processed, `present` is the number of customers inside directly after that moment.

- It holds at the start, when nobody is there.
- Each event changes the number by exactly one, and the code makes the same change. All events before a moment are processed before it, because the list is sorted.
- So `present` takes on every value that the real number has during the day, and the maximum is right.

If a departure and an arrival had the same time, the even number would come first. That is the rule from my assumptions: leave first.

#### Dry run

| Event | Time | Kind | present | best |
|---|---|---|---|---|
| 3 | 1 | arrival | 1 | 1 |
| 7 | 3 | arrival | 2 | 2 |
| 8 | 4 | departure | 1 | 2 |
| 11 | 5 | arrival | 2 | 2 |
| 13 | 6 | arrival | 3 | 3 |
| 14 | 7 | departure | 2 | 3 |
| 20 | 10 | departure | 1 | 3 |
| 23 | 11 | arrival | 2 | 3 |
| 24 | 12 | departure | 1 | 3 |
| 28 | 14 | departure | 0 | 3 |

Prints `3`. At the end the count is 0, because everybody has left. That is a useful check while debugging.

#### Java code

```java title="Approach 2: one sorted list of events"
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
        int[] events = new int[2 * n];
        for (int i = 0; i < n; i++) {
            events[2 * i] = 2 * nextInt() + 1;       // odd: somebody arrives
            events[2 * i + 1] = 2 * nextInt();       // even: somebody leaves
        }
        Arrays.sort(events);                         // by time
        int present = 0, best = 0;
        for (int event : events) {
            if (event % 2 == 1) {
                present++;
                best = Math.max(best, present);
            } else {
                present--;
            }
        }
        System.out.println(best);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: sorting 2n numbers takes O(n log n), and the pass afterwards 2n steps. For n = 200,000 there are 400,000 events, and log₂ of that is about 19. That is on the order of 10^7 steps, far below the limit.

Java sorts `int` arrays with a quicksort variant that falls back to heapsort when it goes too deep. That is how current OpenJDK versions keep the bound even for unfriendly input. It is their implementation, not a promise of every Java version.

#### Space complexity

**O(n)**: the array with 2n events.

#### The bridge to the next approach

> "This is fast enough, and I could stop here. What I don't like is the encoding. I have to explain why the bit is there, why it doesn't overflow, and what happens on a tie. I need the bit only because arrivals and departures are mixed in one list. What if I keep them in two lists? The arrival list and the departure list can each be sorted without any trick. Then I walk through both at the same time."

### Approach 3: Sorted arrivals and sorted departures (recommended)

#### What I say out loud

> "I sort the arrival times, and separately the leaving times. That breaks up the pairs, and that's fine, because a counter doesn't need to know who left. At the arrival number i + 1, exactly i + 1 people have come so far. I subtract the number of leaving times up to now. A second index finds that number, and it only moves forward."

#### Intuition

At any moment:

**inside = how many have arrived so far − how many have left so far.**

Both numbers can be read from sorted lists. If the arrivals are sorted, then at the arrival with index i there are i + 1 arrivals so far. The number of departures so far is the number of entries at the front of the sorted leaving times that are not later than now.

```text
arrive (sorted)   1    3    5    6   11
leave  (sorted)   4    7   10   12   14

at the arrival at 6:   4 arrivals so far:    1 3 5 6
                       1 departure so far:   4
                       inside: 4 - 1 = 3
```

It looks wrong at first that `arrive[0]` and `leave[0]` can belong to different customers. In the example, 1 and 4 are the same customer, but 3 and 7 are not. The formula above does not contain any customer, only two counts. So nothing is lost.

#### Algorithm

1. Read the arrivals and the leaving times into two arrays and sort both.
2. `gone = 0`. For each i from 0 to n − 1:
   - while `leave[gone] <= arrive[i]`, add 1 to `gone`;
   - the number inside is `i + 1 - gone`; update the maximum.
3. Print the maximum.

Two indices that both only move forward are the [[a2-two-pointers|two-pointer technique]].

#### Why it is correct

**Invariant:** after the inner loop, `gone` is the number of customers who left at or before `arrive[i]`.

- The leaving times are sorted, so those at or before `arrive[i]` stand at the front. The loop stops at the first later one.
- `gone` never has to go back, because the next arrival is later. Whoever has left by now has also left by then.
- So `i + 1 - gone` is the real number inside at that arrival. As shown in Approach 1, the maximum over all arrivals is the answer.
- **The index stays in the array:** the latest leaving time belongs to some customer and is later than that customer's arrival. It is also later than all other arrivals, because every one of them comes before its own leaving time. So the loop always stops before the end of `leave`.

**The 20-second version to say to the interviewer:**

> "The number inside is arrivals so far minus departures so far. It only grows at an arrival, so I check it at each arrival. With both lists sorted, the arrivals so far are the index plus one, and the departures so far are found by a pointer that only moves forward. The pairs don't matter, because I only subtract two counts. It's O(n log n) for sorting, and the scan is linear."

#### Dry run

Example 2. Sorted: `arrive = [1, 3, 5, 6, 11]`, `leave = [4, 7, 10, 12, 14]`.

| i | arrive[i] | Leaving times passed | gone | i + 1 − gone | best |
|---|---|---|---|---|---|
| 0 | 1 | none, since 4 > 1 | 0 | 1 | 1 |
| 1 | 3 | none, since 4 > 3 | 0 | 2 | 2 |
| 2 | 5 | 4 | 1 | 2 | 2 |
| 3 | 6 | none, since 7 > 6 | 1 | 3 | 3 |
| 4 | 11 | 7 and 10 | 3 | 2 | 3 |

Prints `3`. The leaving times 12 and 14 were never needed: nobody arrives after them.

#### Java code

```java title="Approach 3: sorted arrivals and sorted departures (recommended)"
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
        int[] arrive = new int[n], leave = new int[n];
        for (int i = 0; i < n; i++) {
            arrive[i] = nextInt();
            leave[i] = nextInt();
        }
        Arrays.sort(arrive);                         // from here on, arrive[i] and leave[i]
        Arrays.sort(leave);                          // belong to different customers
        int gone = 0, best = 0;
        for (int i = 0; i < n; i++) {                // the arrival number i + 1
            while (leave[gone] <= arrive[i]) {
                gone++;                              // this departure came before the arrival
            }
            best = Math.max(best, i + 1 - gone);     // arrived so far minus left so far
        }
        System.out.println(best);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: two sorts of n numbers. The scan is O(n), although it has a loop inside a loop: `gone` starts at 0, only grows, and stays below n. So the inner loop runs fewer than n times in the whole program, not per arrival.

#### Space complexity

**O(n)** for the two arrays that hold the input. The sort works inside them, with some extra memory that depends on the Java version.

## 5. Comparison table

n = number of customers (at most 200,000). The bounds for sorting describe current OpenJDK versions. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count at every arrival | O(n²) | O(n²) | O(n) |
| 2. One sorted list of events | O(n log n) | O(n log n) | O(n) |
| 3. Sorted arrivals and sorted departures | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count at every arrival | Follows the definition; no sorting | 4 · 10^10 checks at the limit | As the stated baseline, and to test the others |
| 2. One sorted list of events | Works for any kind of change, such as groups of guests | Needs an encoding or a comparator, and a rule for ties | When the events have different sizes or kinds |
| 3. Sorted arrivals and sorted departures | Two plain arrays, no encoding; short loop | Needs the argument that the pairs don't matter | The answer here |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It has the least to explain and no number tricks. If you thought of the events first, give Approach 2. It has the same running time, and an interviewer will not ask you to change it.

**Is it optimal?** For methods that only compare times, yes. Take customers who each stay for a short moment. The answer is 1 exactly when no two of the stays overlap. Deciding that is known to need on the order of n log n comparisons in the worst case. A sort that uses the digits of the numbers, such as radix sort, can get around this bound.

**When another one is better in practice:** if the events already come in the order of time, for example from a sensor at the door, a counter is enough. Then there is nothing to sort: O(n) time and O(1) memory.

**When to stop:** after Approach 3 is written and traced. The input alone has 400,000 numbers, so the program can't get much faster than reading them.

## 7. Interview script: code it and test it

### What I say while coding

> "I read into two arrays, `arrive` and `leave`, and sort each one. I add a comment that the pairs are gone after this, because that surprises readers."

> "The loop runs over the arrivals. The inner `while` skips all leaving times that are in the past. It needs no bounds check: the last leaving time is after every arrival. I say that out loud, because it looks like a bug."

> "At the arrival with index i, there have been i + 1 arrivals, including this one. Minus `gone`. That's the number inside."

> "For the input I use a `BufferedReader` with a `StringTokenizer`. `Scanner` does much more work per number, and there are 400,000 of them."

### Testing out loud

**Normal case:** Example 1, sorted `arrive = [2, 3, 5]` and `leave = [4, 8, 9]`. At 2: 1 − 0 = 1. At 3: 2 − 0 = 2. At 5: the 4 is passed, 3 − 1 = 2. Prints `2`. Correct.

**One customer:** `4 9`. At 4: 1 − 0 = 1. Prints `1`. Correct.

**Nobody meets:** `5 6`, `1 2`, `3 4`. Sorted `[1, 3, 5]` and `[2, 4, 6]`. The counts are 1 − 0, 2 − 1 and 3 − 2, always 1. Prints `1`. Correct.

**Everybody together:** `4 5`, `1 6`, `2 7`, `3 8`. Sorted `[1, 2, 3, 4]` and `[5, 6, 7, 8]`. Nothing is passed, so the counts are 1, 2, 3, 4. Prints `4`. Correct.

**One long stay:** `1 10`, `2 3`, `4 5`. Sorted `[1, 2, 4]` and `[3, 5, 10]`. At 1: 1. At 2: 2. At 4 the 3 is passed: 3 − 1 = 2. Prints `2`. Correct.

**The largest times:** `1 1000000000` and `2 999999999`. Sorted `[1, 2]` and `[999999999, 1000000000]`. The counts are 1 and 2. Prints `2`. The code never adds two times, so nothing can overflow.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Order of the input, equal times, sizes |
| Draw an example | 3 min | Bars over a time line, and the count below |
| Counting at every arrival | 4 min | Say why arrivals are enough, and why O(n²) fails |
| Sweep | 6 min | Carry the count along; one list or two |
| Code | 6 min | Fast input, two sorts, one loop |
| Trace | 4 min | Example 2, one customer, nobody meets |
| Challenges and follow-ups | the rest, about 19 min | When was it, groups, live data |

**Where the time should go:** the drawing. Once you see the count written below the bars, all three approaches follow from it.

**If you get stuck:**

1. Go back to the drawing and write the number of bars below each time. Ask where the number changes.
2. If you don't trust the two separate lists, use Approach 2. It is slower to explain, but it follows the drawing directly.
3. If a result is one too high or too low, check `i + 1 - gone`. At the first arrival the answer has to be 1.

## 9. Interviewer challenges

### About correctness

#### After sorting, the arrival and the leaving time at the same index belong to different people. Why is this allowed?

**What they are testing:** whether you know what information the answer needs.

**How to reason:** write the formula for the number inside, and look for a place where a pair is used.

**What I say:** "The number inside at time t is the number of arrivals up to t minus the number of departures up to t. Each of these counts depends on one list only. Sorting a list doesn't change how many of its elements are at most t. So I never need to know which departure belongs to which arrival."

**Nuance:** the pairs do matter as soon as the question is about people. "Who was inside at the fullest moment?" or "who had the longest stay?" cannot be answered from the two separate lists.

#### Why do you check only at the arrivals?

**What they are testing:** whether your first observation has a reason.

**How to reason:** go through the three things that can happen to the count over time: up, down, or no change.

**What I say:** "The count goes up only at an arrival. So if some moment has the maximum, I can go back to the last arrival before it. Nobody came in between, so the count there was at least as large. That means one of the arrivals has the maximum too."

**Nuance:** the same argument works backwards in time: the maximum also occurs directly before some departure. A program that checks there is equally correct.

#### Your inner loop has no check that `gone` stays below n. Isn't that dangerous?

**What they are testing:** whether you left the check out on purpose.

**How to reason:** ask what would have to be true for the loop to pass the last leaving time.

**What I say:** "It would need an arrival that is not before the largest leaving time. But each customer arrives before they leave, and nobody leaves after the largest leaving time. So all arrivals are before it, and the loop stops there at the latest."

**Nuance:** this depends on a < b in the input. If I read data that I don't trust, I add `gone < n` to the condition. It costs nothing worth mentioning.

### About changed assumptions

#### What if the times were not distinct?

**What they are testing:** whether you see that the statement has made a decision for you.

**How to reason:** take the smallest case, `1 5` and `5 8`, and ask what each comparison does with it.

**What I say:** "Then I'd have to ask what happens at time 5. If the seat is free at once, the answer for `1 5` and `5 8` is 1, and my `<=` in the loop does that. If both count as present at time 5, the answer is 2, and I write `<` instead. With distinct times both versions give the same result."

**Nuance:** the two readings exist as separate problems. In [[nc-meeting-rooms-ii|Meeting Rooms II]] a meeting that starts at 5 can use the room of one that ends at 5. In [[cses-room-allocation|Room Allocation]] the departure day still belongs to the stay.

## 10. Follow-up questions the interviewer might ask

**"When was the restaurant at its fullest?"**
Remember `arrive[i]` whenever the maximum improves. The fullest period begins there and ends at the next departure, `leave[gone]`. Example 2 gives 6 to 7. The time stays O(n log n), and the extra memory is O(1).

**"Each entry is a group with a number of people."**
Now an event has a size, so the index no longer tells how many have arrived. Use the event list with pairs of time and change, or keep the group size next to each time. O(n log n) time, O(n) space. This is the core of [[nc-car-pooling|Car Pooling]].

**"The times are minutes of one day, so at most 1,440."**
Then an array with one counter per minute is small. Add 1 at the arrival and subtract 1 at the leaving time, then take running sums. That is a [[a2-difference-arrays|difference array]]. O(n + 1,440) time and no sorting.

**"The events arrive live, and I want the maximum so far at any time."**
If they come in the order of time, keep the current count and the maximum: O(1) per event, O(1) memory. If they can come late or out of order, a past maximum can change. Then one needs a balanced tree or a segment tree over the times that stores sums and maximum prefix sums: O(log n) per event, O(n) space.

**"Answer many questions of the form: how many were inside at time t?"**
Keep both sorted arrays. A binary search in each gives the arrivals up to t and the departures up to t. O(log n) per question after O(n log n) preparation. See [[a3-lower-upper-bounds|Lower and Upper Bounds]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

> [!MISTAKE] Counting how many others each customer meets
> For `1 10`, `2 3`, `4 5` the first customer meets two others. A program that takes the largest number of meetings plus one prints 3. But the two others were never there together. The right answer is 2. Overlapping with the same person does not mean being there at the same moment.

- **Making one counter per moment of time.** With times up to 10^9, an `int` array takes 4 GB. Only the 2n moments with an event matter.
- **Sorting the customers by arrival and forgetting the departures.** The arrivals alone tell you who came, not who is still there.
- **Worrying about ties for ten minutes.** The statement says that all times are distinct. Read the guarantees before you solve a problem that does not exist.

### Implementation mistakes

- **`i - gone` instead of `i + 1 - gone`.** The customer who arrives now is missing. Example 1 prints 1 instead of 2.
- **Swapping the bits in the event list,** with the odd number for the departure. With distinct times this has no effect on the order. With equal times it changes the answer: `1 5` and `5 8` would count as two at once.
- **Reading 400,000 numbers with `Scanner`,** or printing with a flush in a loop. With a limit of one second, slow input can cost more than the algorithm.
- **Using `if` instead of `while` for the departures.** I ran this version on 200,000 random inputs, and it printed the right maximum each time. But `i + 1 - gone` is then no longer the number of customers inside: at the arrival at 11 in Example 2 it gives 3 instead of 2. If you print or reuse that value, it is wrong.

## 12. Pattern recognition

**The pattern:** a sweep over time. Split each interval into a start and an end, sort, and keep a running count. The maximum of the count is the largest number of intervals that overlap in one point.

**Signals in the problem statement:**

- Pairs of start and end, in no order.
- "At the same time", "at any time", "maximum number".
- The question is about a number, not about particular intervals.
- The coordinates are large, but there are few intervals.

**Related problems in this list:**

- [[nc-meeting-rooms-ii|Meeting Rooms II]]: the same number, asked as "how many rooms are needed".
- [[cses-room-allocation|Room Allocation]]: also says who gets which room, so the pairs matter again.
- [[nc-car-pooling|Car Pooling]]: each interval has a weight, and the coordinates are small.
- [[nc-meeting-rooms|Meeting Rooms]]: only asks whether the maximum is above 1.
- [[cses-movie-festival|Movie Festival]]: the same input, but you choose intervals that do not overlap.

**Takeaway:** if only the number of overlapping intervals matters, forget the intervals. Two sorted lists, or one list of ups and downs, contain everything you need.

## 13. 60-second revision card

**Key insight:** inside = arrivals so far − departures so far. The value only grows at an arrival, so check it there.

**Invariant:** at arrival i (sorted), `gone` is the number of leaving times up to `arrive[i]`.

**Complexity:** O(n log n) time for sorting, O(n) for the scan, O(n) space.

**Code skeleton:**

```java title="Restaurant Customers: the core"
import java.util.Arrays;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // use fast input when you submit
        int n = in.nextInt(), gone = 0, best = 0;
        int[] arrive = new int[n], leave = new int[n];
        for (int i = 0; i < n; i++) {
            arrive[i] = in.nextInt();
            leave[i] = in.nextInt();
        }
        Arrays.sort(arrive);
        Arrays.sort(leave);
        for (int i = 0; i < n; i++) {
            while (leave[gone] <= arrive[i]) gone++;
            best = Math.max(best, i + 1 - gone);
        }
        System.out.println(best);
    }
}
```

**Main traps:**

- `i + 1 - gone`: the new customer counts.
- After sorting, equal indices no longer belong to the same customer. That is intended.
- Many overlaps with one customer are not an overlap of all of them.
- No array over 10^9 moments.
- Fast input.

**What to say in one breath:** "The number of customers inside is arrivals so far minus departures so far, and it only grows at arrivals. I sort both lists, go through the arrivals, and move a pointer over the departures that are already in the past. Index plus one minus that pointer is the number inside, and the largest one is the answer. O(n log n)."
