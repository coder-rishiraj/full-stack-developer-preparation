---
problemId: cses-room-allocation
title: Room Allocation
source: cses
sourceUrl: https://cses.fi/problemset/task/1164
difficulty: medium
patterns: [sorting-searching, intervals, heap, greedy, sorting]
relatedLessons: [a10-interval-scheduling, a7-priority-queues, a10-heap-greedy, a2-intervals, a5-stack]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

A hotel gets n customers. For each one you know the day of arrival and the day of departure. Each customer needs a room for themselves, from the first to the last of these days. A room can be given to the next customer only on a day after the previous one has left. Find the smallest number of rooms, and say which room each customer gets.

**Example 1** (the CSES example)

- Input: 3 customers with the days `1 2`, `2 4` and `4 4`.
- Output: `2`, and then the rooms `1 2 1`.
- Why: customers 1 and 2 are both there on day 2, so they need two rooms. Customer 3 arrives on day 4. Customer 1 left on day 2, so room 1 is free. Room 2 is not, because customer 2 leaves on day 4 and still uses it that day.

`2` with `2 1 2` is also a correct output: the numbers of the two rooms are swapped.

**Example 2** (an extra example)

- Input: 5 customers with the days `4 6`, `1 4`, `2 3`, `5 8` and `4 5`.
- Output: `3`, and then for example `2 1 2 1 3`.
- Why: on day 4 the customers 1, 2 and 5 are there. The plan shows that three rooms are enough.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ a ≤ b ≤ 10^9 for the arrival day a and the departure day b of each customer.
- Two customers can have the same room if one departs on an earlier day than the other one arrives.
- Input: n, then one line `a b` per customer. Output: the number of rooms k, then the room number of each customer, in the order of the input. The rooms are numbered from 1 to k. Any valid solution is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. A receptionist could do it without a computer. The exercise is to write down exactly what the receptionist looks at, and to do it fast for 200,000 customers.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Do Example 2 by hand. In which order do you go through the customers?
3. Decide what happens when one customer leaves on day 4 and another one arrives on day 4.
4. Write a first version, and count its steps for 200,000 customers who are all there at the same time.
5. Check how your program gets the answers back into the order of the input.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A receptionist does not plan the whole year. Customers come to the desk one after the other. What does the receptionist need to know about the rooms when the next one is standing there?

> [!HINT] Hint 2: the kind of tool you need
> Among all rooms in use, one has the earliest departure day. If even that room is taken, all of them are. You need to find this room quickly, and to know its number.

> [!HINT] Hint 3: almost the whole plan
> Sort the customers by arrival, and remember each one's position in the input. Keep a min-heap with a pair for each room: the last day it is taken, and its number. If the smallest day is before the arrival, reuse that room. Otherwise open a room with the next number. Store the number at the customer's position in the input.

**Check yourself before revealing the walkthrough**

- [ ] For the customers `1 3` and `3 5` my program uses two rooms
- [ ] My room numbers are in the order of the input, not in the order of the arrivals
- [ ] All my room numbers are between 1 and k
- [ ] I can explain why k rooms are really needed
- [ ] I know how to test a program when many different outputs are correct

## 3. Interview script: understand the problem (≈3 min)

**Me:** I assign a room to every customer and use as few rooms as possible. I print the number of rooms, and then one room number per customer. In which order?

**Interviewer:** In the order of the input.

**Me:** I'll probably process them in another order, so I have to remember the positions. Now the days. One customer leaves on day 4, another one arrives on day 4. Can they have the same room?

**Interviewer:** What does the statement say?

**Me:** The departure day must be *earlier* than the arrival day. So no. Both days belong to the stay. In the example, the customers `2 4` and `4 4` get different rooms, which confirms it. That also explains how a stay `4 4` makes sense: one day, arrival and departure on the same day.

**Interviewer:** Right. In what way does that change your program?

**Me:** One comparison. A room is free if its last day is strictly before the arrival. With meetings it's often the other way round, and an equal time is fine. Next: is there only one correct output?

**Interviewer:** No. Any valid plan with the smallest number of rooms is accepted.

**Me:** Good, then I don't have to match a particular numbering. But I can't test by comparing texts either. I'd need a checker. Let me draw the second example: `4 6`, `1 4`, `2 3`, `5 8`, `4 5`.

```text
day          1   2   3   4   5   6   7   8
customer 1               [=========]
customer 2   [=============]
customer 3       [=====]
customer 4                   [=============]
customer 5               [=====]
guests       1   2   2   3   3   2   1   1
```

**Me:** A bar covers every day of the stay, including the last one. On day 4 there are three guests: 1, 2 and 5. So I need at least three rooms. By hand: customer 2 gets room 1, customer 3 room 2. On day 4 room 2 is free since day 3, so customer 1 gets it. Customer 5 needs a third room. On day 5, room 1 is free, and customer 4 gets it.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | A search through all rooms for each customer can take 2 · 10^10 steps. O(n log n) is fine. |
| 1 ≤ a ≤ b ≤ 10^9 | No array over all days. The days fit in an `int`. A stay can be a single day. |
| Same room only if the departure is earlier than the arrival | The comparison is strict: `departure < arrival`. |
| Rooms are numbered 1 to k, answers in input order | Carry the input position of each customer through the sort. |
| Any valid solution is accepted | Free choice among free rooms. Tests need a checker. |
| Time limit 1 s | 400,000 numbers in, 200,000 out: buffered input, one output string. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The departure day still belongs to the stay | The customers `1 3` and `3 5` need two rooms. |
| The numbering of the rooms is up to me | I number them in the order in which I open them. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| A customer stays in one room for the whole stay | The output has one number per customer, so there is no way to express a move. |
| Extra spaces at the end of a line are accepted | The official outputs end with a space as well. |

### Edge cases I will keep in mind

- One customer who stays one day: `7 7`.
- Departure and arrival on the same day: `1 3` and `3 5`.
- Departure on the day before the arrival: `1 3` and `4 5`.
- Several customers with the same single day: three times `2 2`.
- Customers who are not sorted, and one room is enough: `3 4`, `1 2`, `5 6`.
- The largest days: `1 1000000000` and `1000000000 1000000000`.

## 4. Think out loud: from first idea to best solution

> "I act like a receptionist. I take the customers in the order of arrival and give each one a free room, or a new one. The simplest version looks through all rooms from the first to the last. That's too slow if there are many rooms. A min-heap by departure day gives me the room that becomes free first. And at the end there's a version without a heap: sort the departures as well, and keep the empty rooms on a stack."

### Approach 1: Search the rooms from the first to the last (too slow)

#### What I say out loud

> "I sort the customers by arrival day. For each room I store the last day on which it is taken. For a new customer, I go through the rooms 1, 2, 3 and so on, and take the first one whose last day is before the arrival. If there is none, I open a new room. That gives the smallest number of rooms, but the search can be long."

#### Intuition

This is a table on the reception desk, with one line per room. Because the customers come in the order of arrival, one number per room is enough: until when it is taken. The earlier guests of the room are history.

```text
customer 1 arrives on day 4       room 1   until day 4    taken today
                                  room 2   until day 3    free: take it

customer 5 arrives on day 4       room 1   until day 4    taken today
                                  room 2   until day 6    taken
                                  room 3   new
```

#### Algorithm

1. Store each customer as arrival, departure and position in the input. Sort by arrival.
2. For each customer, find the first room r with `lastDay[r] < arrival`. If there is none, open a new room.
3. Set `lastDay[r]` to the departure, and store r at the customer's input position.
4. Print the number of rooms, then all stored numbers.

#### Why it is correct

- **The plan is valid:** a customer gets a used room only if its last guest left on an earlier day. All guests before that one left even earlier.
- **No plan has fewer rooms:** suppose room k is opened for a customer who arrives on day a. Then all k − 1 other rooms have a last day of a or later. Their guests arrived on day a or before, because of the sorting. So on day a, k guests are in the hotel at the same time. Every plan needs k rooms on that day.

Which free room is taken plays no role in this argument. This will be useful soon.

#### Dry run

Example 2: `4 6`, `1 4`, `2 3`, `5 8`, `4 5`. In the order of arrival these are the customers 2, 3, 1, 5, 4. (Customers 1 and 5 arrive on the same day and keep their order from the input.)

| Customer | Stay | Rooms looked at | Room | lastDay of the rooms 1, 2, 3 |
|---|---|---|---|---|
| 2 | 1–4 | there is none yet | 1, new | 4 |
| 3 | 2–3 | room 1 until 4: taken | 2, new | 4, 3 |
| 1 | 4–6 | room 1 until 4: taken; room 2 until 3: free | 2 | 4, 6 |
| 5 | 4–5 | room 1 until 4: taken; room 2 until 6: taken | 3, new | 4, 6, 5 |
| 4 | 5–8 | room 1 until 4: free | 1 | 8, 6, 5 |

Prints `3` and `2 1 2 1 3`: customer 1 got room 2, customer 2 room 1, and so on.

#### Java code

```java title="Approach 1: search all rooms (only for small n)"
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
        int[][] guests = new int[n][];
        for (int i = 0; i < n; i++) {
            guests[i] = new int[] {nextInt(), nextInt(), i};   // {arrival, departure, input position}
        }
        Arrays.sort(guests, (a, b) -> Integer.compare(a[0], b[0]));
        int[] lastDay = new int[n + 1];              // lastDay[r]: departure of the latest guest in room r
        int[] roomOf = new int[n];
        int rooms = 0;
        for (int[] guest : guests) {
            int room = firstFree(lastDay, rooms, guest[0]);
            if (room > rooms) rooms = room;          // no room was free: open a new one
            lastDay[room] = guest[1];
            roomOf[guest[2]] = room;
        }
        print(rooms, roomOf);
    }

    /** The first of the rooms 1..rooms that is free on this day, or rooms + 1. */
    static int firstFree(int[] lastDay, int rooms, int day) {
        int room = 1;
        while (room <= rooms && lastDay[room] >= day) room++;
        return room;
    }

    static void print(int rooms, int[] roomOf) {
        StringBuilder out = new StringBuilder();
        out.append(rooms).append('\n');
        for (int room : roomOf) out.append(room).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n + n · k)**, where k is the number of rooms. For each customer the search can pass all rooms. If all stays overlap, no room is ever free. Then the search looks at 0 + 1 + 2 + … + (n − 1) = n(n − 1) / 2 rooms. For n = 200,000 that is about 2 · 10^10, a few minutes at a rough 10^8 simple operations per second. If the hotel needs only a few rooms, this version is fast.

#### Space complexity

**O(n)**: the customers, one number per room, and the answers.

#### The bridge to the next approach

> "The slow part is the search for a free room. In the worst case I read the whole table and find that every room is taken. How could I know this after one look? If the table was sorted by the last day, the first line would tell me: if the room with the earliest last day is taken, all are. I don't need the full order, only the smallest entry. After each customer one entry changes. That's the job of a min-heap. And the proof doesn't care which free room I take, so I may take the one from the top."

### Approach 2: Min-heap of rooms by departure day (recommended)

#### What I say out loud

> "One heap entry per room: the departure day of its latest guest, and the room number. The smallest day is on top. For each customer in the order of arrival, I look at the top. If that day is before the arrival, I take the entry out and reuse its number. Otherwise I open room `size + 1`. Then I put the room back with the new departure day."

#### Intuition

A **min-heap** gives access to its smallest element at any time. In Java it is the class `PriorityQueue`, and the lesson [[a7-priority-queues|Priority Queues]] describes it. Each entry is one line of the table from Approach 1, and the heap keeps the most useful line on top.

The entry needs the room number as well, because it has to be printed. In [[nc-meeting-rooms-ii|Meeting Rooms II]], where only the number of rooms is asked, the day alone is enough.

```text
              before customer 5 (stay 4-5)        after
top           room 1 until day 4                  room 1 until day 4
              room 2 until day 6                  room 3 until day 5
                                                  room 2 until day 6

the top is taken on day 4  ->  all rooms are taken  ->  open room 3
```

The heap never loses a room. An entry is taken out only to be put back with a new day. So its size is always the number of rooms, and the next new room has the number `size + 1`.

#### Algorithm

1. Read the customers as `{arrival, departure, position}` and sort them by arrival.
2. For each customer:
   - if the heap is not empty and the day on top is before the arrival, remove the top and use its room;
   - otherwise use the room number `size + 1`;
   - add `{departure, room}` to the heap, and store `roomOf[position] = room`.
3. Print the size of the heap and then `roomOf`.

#### Why it is correct

**Invariant:** after each customer, the heap has exactly one entry per opened room, with the last day on which this room is taken. No room has had two guests on the same day.

- **The plan is valid:** a room is reused only if its last day is strictly before the arrival.
- **The number is the smallest possible:** a new room is opened only if the smallest last day is a or later, where a is the arrival. Then this holds for all k rooms. Each of their latest guests arrived on day a or before and leaves on day a or after. With the new customer, there are k + 1 guests on day a. So every plan needs at least k + 1 rooms.
- **The output order is right:** each room number is stored at the position the customer had in the input.

**The 30-second version to say to the interviewer:**

> "I process the customers by arrival. The heap tells me which room is free first. If its guest left before today, I reuse it. If not, every room is taken today, and I open a new one. That's optimal, because at that moment all rooms have a guest today, and the new customer is one more. So on this day every plan needs that many rooms. I carry the input position along to print the answers in the right order. It's O(n log n)."

#### Dry run

Example 2, in the order of arrival. The entries are written as `room:day`.

| Customer | Stay | Top of the heap | Decision | Room | Heap afterwards (by day) |
|---|---|---|---|---|---|
| 2 | 1–4 | empty | open | 1 | 1:4 |
| 3 | 2–3 | 1:4, and 4 < 2 is false | open | 2 | 2:3, 1:4 |
| 1 | 4–6 | 2:3, and 3 < 4 is true | reuse | 2 | 1:4, 2:6 |
| 5 | 4–5 | 1:4, and 4 < 4 is false | open | 3 | 1:4, 3:5, 2:6 |
| 4 | 5–8 | 1:4, and 4 < 5 is true | reuse | 1 | 3:5, 2:6, 1:8 |

The heap has 3 entries. Prints `3` and `2 1 2 1 3`. The fourth row is the important one: a room whose guest leaves today is not free today.

#### Java code

```java title="Approach 2: min-heap of rooms by departure day (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = nextInt();
        int[][] guests = new int[n][];
        for (int i = 0; i < n; i++) {
            guests[i] = new int[] {nextInt(), nextInt(), i};   // {arrival, departure, input position}
        }
        Arrays.sort(guests, (a, b) -> Integer.compare(a[0], b[0]));
        // One entry {departure of its latest guest, room number} per room.
        // Earliest departure on top. On equal days any order is right; the lower number makes the output fixed.
        PriorityQueue<int[]> rooms = new PriorityQueue<>(
                (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        int[] roomOf = new int[n];
        for (int[] guest : guests) {
            int room;
            if (!rooms.isEmpty() && rooms.peek()[0] < guest[0]) {
                room = rooms.poll()[1];              // its last guest left on an earlier day
            } else {
                room = rooms.size() + 1;             // all rooms are taken today: open one
            }
            rooms.add(new int[] {guest[1], room});
            roomOf[guest[2]] = room;
        }
        print(rooms.size(), roomOf);
    }

    static void print(int rooms, int[] roomOf) {
        StringBuilder out = new StringBuilder();
        out.append(rooms).append('\n');
        for (int room : roomOf) out.append(room).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)** in the worst case: the sort, then for each customer one `add` and at most one `poll`, each O(log k) for k ≤ n rooms. For 200,000 random short stays I counted about 3.27 million comparisons in the sort and 2.7 million in the heap.

#### Space complexity

**O(n)**: one small array per customer, one heap entry per room, and the answers.

#### The bridge to the next approach

> "This is fast enough, and it's what I'd hand in. One more observation. The heap decides at run time which departure comes next. But all departure days are in the input. I can sort them once in advance. Then, before each arrival, I go through the departures that are over, and put their rooms aside as empty. For a new customer I take any empty room. A plain stack is enough to hold them."

### Approach 3: Sorted departures and a stack of empty rooms

#### What I say out loud

> "Two sorted lists: customers by arrival, and customers by departure. A pointer walks over the departures. Before each arrival, everybody who left on an earlier day gives back the room, and I push its number onto a stack. If the stack has a room, the new customer gets it. If not, I open one."

#### Intuition

The heap in Approach 2 mixes two questions: "which guests have left?" and "which room is empty?". Here they are separated.

```mermaid title="The way of a room number"
flowchart LR
    N["new number: rooms + 1"] -->|"stack is empty"| G["room of a guest"]
    S["stack of empty rooms"] -->|"pop at an arrival"| G
    G -->|"push after the departure day"| S
```

The rooms go in circles between the guests and the stack. A new number appears only when the stack is empty at an arrival.

To sort plain numbers instead of objects, I put a day and a customer into one `long`: the day in the upper bits, the customer's position in the lower 18 bits. 18 bits are enough, because 2^18 = 262,144 is more than 200,000. Sorting these numbers sorts by day first.

#### Algorithm

1. For each customer i, create `arrival · 2^18 + i` and `departure · 2^18 + i`. Sort both arrays.
2. For each arrival in order:
   - while the next departure day is before the arrival day, push the room of that customer onto the stack;
   - pop a room from the stack, or open a new one if it is empty;
   - store it for this customer.
3. Print the number of opened rooms and the rooms of all customers.

#### Why it is correct

**Invariant:** at each arrival, after the inner loop, the stack holds exactly the opened rooms that are free on this day.

- A departure before day a belongs to a customer who arrived before day a. That customer has been processed, so the room number is known when it is pushed.
- Each departure is passed once, so no room gets onto the stack twice for the same guest.
- The pointer cannot leave the array: nobody who arrives today, or later, has left before today, so the loop stops at such a departure.
- A new room is opened only if no opened room is free on day a. That is the same condition as before, so the same argument shows that k is the smallest number.

#### Dry run

Departures in order (day: customer): `3: c3`, `4: c2`, `5: c5`, `6: c1`, `8: c4`.

| Customer | Arrival | Departures passed | Stack before the choice | Room | rooms |
|---|---|---|---|---|---|
| 2 | 1 | none | empty | 1, new | 1 |
| 3 | 2 | none | empty | 2, new | 2 |
| 1 | 4 | day 3: customer 3 gives back room 2 | 2 | 2 | 2 |
| 5 | 4 | none: day 4 is not before day 4 | empty | 3, new | 3 |
| 4 | 5 | day 4: customer 2 gives back room 1 | 1 | 1 | 3 |

Prints `3` and `2 1 2 1 3`. On this input the result is the same as before. In general the numbers can differ, because a stack hands out the room that was returned last.

#### Java code

```java title="Approach 3: sorted departures and a stack of empty rooms"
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
        long[] arrivals = new long[n], departures = new long[n];
        for (int i = 0; i < n; i++) {
            arrivals[i] = ((long) nextInt() << 18) | i;      // day in the high bits, guest in the low 18
            departures[i] = ((long) nextInt() << 18) | i;
        }
        Arrays.sort(arrivals);
        Arrays.sort(departures);
        int[] free = new int[n];                     // a stack of empty rooms
        int top = 0, rooms = 0, gone = 0;
        int[] roomOf = new int[n];
        for (long arrival : arrivals) {
            while (departures[gone] >> 18 < arrival >> 18) {
                free[top++] = roomOf[guest(departures[gone++])];   // left on an earlier day
            }
            roomOf[guest(arrival)] = top > 0 ? free[--top] : ++rooms;
        }
        print(rooms, roomOf);
    }

    static int guest(long packed) {
        return (int) (packed & ((1 << 18) - 1));
    }

    static void print(int rooms, int[] roomOf) {
        StringBuilder out = new StringBuilder();
        out.append(rooms).append('\n');
        for (int room : roomOf) out.append(room).append(' ');
        System.out.println(out);
    }

    static int nextInt() throws IOException {
        while (!st.hasMoreTokens()) st = new StringTokenizer(in.readLine());
        return Integer.parseInt(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n)**: two sorts of n numbers. The rest is O(n): each departure is passed at most once, and each arrival does one step on the stack. The bound is the same as in Approach 2, but there are no heap operations and no comparator calls.

#### Space complexity

**O(n)**: two arrays of `long`, the stack and the answers. For 200,000 customers that is about 5 MB.

## 5. Comparison table

n = number of customers (at most 200,000), k = number of rooms (at most n). The bound for sorting `long` arrays describes current OpenJDK versions. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search the rooms | O(n log n + n · k) | O(n²) | O(n) |
| 2. Min-heap by departure day | O(n log n) | O(n log n) | O(n) |
| 3. Sorted departures and a stack | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search the rooms | No special structure; always takes the lowest free number | About 2 · 10^10 steps when all stays overlap | A small hotel |
| 2. Min-heap by departure day | Short; one structure answers both questions; departures may be unknown until the guest arrives | Comparators and small objects | The answer |
| 3. Sorted departures and a stack | Only sorts and array steps | Packed numbers to explain; needs all departures in advance | Very large inputs |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. It needs one loop and one heap, and the proof fits into two sentences.

**Is it optimal?** For methods that only compare days, yes. k is 1 exactly when no two stays share a day. Deciding that is known to need on the order of n log n comparisons in the worst case.

**When another one is better in practice:**

- If a hotel has 20 rooms, the search of Approach 1 looks at 20 entries at most. Then it is as good as the heap, and it prefers low room numbers.
- If the program must handle many millions of stays, Approach 3 avoids an object per customer.

**When to stop:** after Approach 2 is traced with an equal day and with input that is not sorted. These two are where programs for this problem fail.

## 7. Interview script: code it and test it

### What I say while coding

> "Each guest is a small array: arrival, departure, position in the input. I sort by arrival. The position travels along, and that solves the output order."

> "The heap holds `{day, room}`. The comparator looks at the day first. Between two rooms with the same day, any choice is fine. I take the lower number, so that the output is always the same."

> "The condition is `rooms.peek()[0] < guest[0]`, strict. The guest who leaves today still has the room today."

> "I choose the room before I add anything. So `rooms.size() + 1` is the next unused number. In the other branch I took one entry out, and I put it back with the new day."

> "All numbers go into one `StringBuilder`. 200,000 separate prints would be too slow."

### Testing out loud

**Normal case:** Example 1, `1 2`, `2 4`, `4 4`. Customer 1 opens room 1, until 2. Customer 2 arrives on day 2: 2 < 2 is false, so room 2, until 4. Customer 3 arrives on day 4: the top is room 1 until 2, and 2 < 4, so room 1. Prints `2` and `1 2 1`. Correct.

**One customer, one day:** `7 7`. The heap is empty, so room 1. Prints `1` and `1`. Correct.

**Same day:** `1 3` and `3 5`. 3 < 3 is false. Prints `2` and `1 2`. Correct.

**The day after:** `1 3` and `4 5`. 3 < 4 is true. Prints `1` and `1 1`. Correct.

**Three times the same day:** `2 2`. 2 < 2 is false each time. Prints `3` and `1 2 3`. Correct.

**Not sorted:** `3 4`, `1 2`, `5 6`. The order is customer 2, 1, 3. Room 1 is free each time: 2 < 3, then 4 < 5. Prints `1` and `1 1 1`. Correct.

**The largest days:** `1 1000000000` and `1000000000 1000000000`. 10^9 < 10^9 is false. Prints `2` and `1 2`. No sums, so no overflow. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Is the departure day included, output order, any valid plan |
| Example by hand | 4 min | Five customers, order of arrival, day 4 as the proof |
| First version | 4 min | A table with one line per room; its cost |
| Heap | 5 min | Which entry decides, what an entry must contain |
| Code | 8 min | Input, sort, loop, output |
| Trace | 5 min | An equal day, input not sorted |
| Proof and testing | 5 min | Why k rooms are needed; how to check a plan |
| Challenges and follow-ups | the rest, about 10 min | Stack version, low numbers, limited rooms |

**Where the time should go:** half into the decision at the desk, "free or not free on this day", and half into carrying the right data: the room number in the heap, and the position in the customer.

**If you get stuck:**

1. Write the table version. It is correct, and the heap replaces only the search.
2. If you can't get the output order right, print customer and room as pairs first. Then store the room at the customer's position.
3. If the number of rooms is wrong by one, test `1 3` and `3 5`.

## 9. Interviewer challenges

### About correctness

#### How do you test a program when many outputs are correct?

**What they are testing:** whether you can state precisely what a correct output is.

**How to reason:** list the conditions from the statement, and find an independent way to check each of them.

**What I say:** "I don't compare with one expected output. I check four things. The first number is the smallest possible one, which I get from the largest number of guests on a single day. There is one room number per customer. All numbers are between 1 and k. And no room is used twice on one day: I sort the stays by room and arrival, and compare each stay with the next one in the same room."

**Nuance:** the first check must not use the same algorithm as the program. For small inputs one can count the guests on every day, or try all plans. The checker should also be tested with outputs that are wrong.

#### Why must the customers be sorted by arrival? Couldn't you process them as they come?

**What they are testing:** whether you know which step of the proof uses the order.

**How to reason:** drop the sort and look for a small example that goes wrong.

**What I say:** "Take `1 2`, `5 6`, `2 3`, `3 5`. In this order I put the first two into room 1. The third shares day 2 with the first, so it goes into room 2. The fourth shares day 5 with room 1 and day 3 with room 2, so it needs a third room. But never more than two guests are there on one day, and sorted by arrival, two rooms are enough. My proof says that the guests in the other rooms are all there on the arrival day. That's only true if they have arrived already."

**Nuance:** sorting by departure fails for the same reason. It is the right order for a different problem, where you choose which stays to accept; see [[a10-interval-scheduling|Interval Scheduling]].

#### Could a smarter choice among the free rooms save a room later?

**What they are testing:** whether the greedy choice is really harmless.

**How to reason:** compare the situation after two different choices.

**What I say:** "No. All rooms that are free today are also free on every later day until I use them. After my choice, one of them is taken until the departure day, and the others are free. For the future, only this set of days matters, not the numbers on the doors. And the proof shows directly that I never open a room without need, whichever free one I take."

**Nuance:** this holds because all rooms are equal. With categories or prices, the choice does matter.

### About the implementation

#### In the third approach you put two values into one `long`. What can go wrong?

**What they are testing:** care with bits and ranges.

**How to reason:** check the sizes of both parts, and then every place where the packed number is used.

**What I say:** "The day needs 30 bits, the position 18. That's 48, so an `int` is too small. I have to convert to `long` before I shift. And I compare only the days, by shifting both numbers back. If I compared the packed numbers themselves, a departure and an arrival on the same day would be ordered by the customers' positions."

**Nuance:** I tried both errors. Comparing the packed numbers gives 1 room for `1 3` and `3 5`. Shifting as an `int` gives `1` with the rooms `0 1` for `1 10000` and `2 3`, which is not even a valid room number.

## 10. Follow-up questions the interviewer might ask

**"Give each customer the free room with the lowest number."**
Use two heaps: the taken rooms by departure day, and the empty rooms by number. Before each arrival, move the rooms that are free again from the first to the second. Each room is moved once per guest. O(n log n) time, O(n) space.

**"The hotel has only k rooms. Accept as many customers as possible."**
Now you must reject some. Go through the customers by arrival. If more than k are there, reject the one with the latest departure. A sorted set of the departures does it in O(n log n) time and O(n) space. For k = 1 this is the problem [[cses-movie-festival|Movie Festival]], and for general k [[cses-movie-festival-ii|Movie Festival II]]. (There, touching times are allowed.)

**"Customers call one at a time, in any order, and want a room number at once."**
Then you cannot sort by arrival, and no method can promise the smallest number for every sequence of calls. Keep the bookings of each room in a `TreeMap`. The new stay fits if the last booking before it ends early enough and the next one starts late enough. O(log n) per room that is checked, O(n) space.

**"A room must stay empty for one day for cleaning."**
Add 1 to each departure day when you put it into the heap. The comparison stays strict. O(n log n) as before.

**"Only the number of rooms is asked."**
Then neither room numbers nor positions are needed. Sort the arrivals and the departures separately, and count how many guests are there at each arrival. O(n log n) time. That is [[cses-restaurant-customers|Restaurant Customers]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking over the rule from a meeting problem.** There, 8 to 10 may follow directly after 0 to 8. Here, the departure day is part of the stay. Read the sentence in the statement twice.
- **Assigning rooms in the order of the input.** For `1 2`, `5 6`, `2 3`, `3 5` that gives 3 rooms instead of 2.
- **Thinking that a wrong answer on the judge means a different numbering.** Every valid plan is accepted. If the judge refuses yours, the plan is wrong, the number is too large, or the order is wrong.

### Implementation mistakes

Each wrong result below comes from running the mistake.

> [!MISTAKE] `<=` instead of `<` when a room is reused
> Example 1 then prints `1` and `1 1 1`. All three customers are in one room, although the first two are both there on day 2.

> [!MISTAKE] Printing the rooms in the order of arrival
> Example 2 then prints `3` and `1 2 2 3 1`. This gives customer 2 and customer 3 the same room, and both are there on day 2. The number of rooms is right, which makes the bug hard to see.

- **Forgetting the room number in the heap.** With only the days, you know that a room is free, but not which one.
- **Numbering from 0.** The statement wants the numbers 1 to k.
- **Shifting an `int`.** `day << 18` overflows from day 8,192 on. Write `(long) day << 18`.
- **Printing each number with `System.out.print`.** 200,000 separate writes are slow. Collect them in one `StringBuilder`.

## 12. Pattern recognition

**The pattern:** interval partitioning with a plan. Take the intervals by start, and reuse the resource that becomes free first. The heap entry carries the name of the resource, and the interval carries its position in the input.

**Signals in the problem statement:**

- Every interval must be served, and equal resources are to be saved.
- The output says who gets which resource, not only how many are needed.
- "You can print any valid solution."
- The answer is wanted in input order, although the natural order of work is another one.

**Related problems in this list:**

- [[nc-meeting-rooms-ii|Meeting Rooms II]]: only the number of rooms, and touching meetings may share a room.
- [[cses-restaurant-customers|Restaurant Customers]]: the largest number of guests at one time.
- [[nc-car-pooling|Car Pooling]]: groups instead of single guests, and a fixed number of seats.
- [[nc-single-threaded-cpu|Single Threaded CPU]]: also sorts by arrival, uses a heap, and has to keep the input positions.
- [[cses-movie-festival-ii|Movie Festival II]]: a fixed number of resources, and as many intervals as possible.

**Takeaway:** decide first what a heap entry has to carry. The key says which one is on top. The rest is what you need to know once you have it in your hand.

## 13. 60-second revision card

**Key insight:** go by arrival. If the room with the earliest departure is not free, no room is. Then all rooms have a guest today, and a new room is unavoidable.

**Invariant:** the heap has one entry per opened room: the last day it is taken, and its number.

**Complexity:** O(n log n) time, O(n) space.

**Code skeleton:**

```java title="Room Allocation: the core"
import java.util.Arrays;
import java.util.PriorityQueue;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);         // use fast input when you submit
        int n = in.nextInt();
        int[][] guests = new int[n][];
        for (int i = 0; i < n; i++) guests[i] = new int[] {in.nextInt(), in.nextInt(), i};
        Arrays.sort(guests, (a, b) -> Integer.compare(a[0], b[0]));                // by arrival
        PriorityQueue<int[]> rooms = new PriorityQueue<>(
                (a, b) -> a[0] != b[0] ? Integer.compare(a[0], b[0]) : Integer.compare(a[1], b[1]));
        int[] roomOf = new int[n];
        for (int[] g : guests) {
            boolean reuse = !rooms.isEmpty() && rooms.peek()[0] < g[0];            // "<": strict
            int room = reuse ? rooms.poll()[1] : rooms.size() + 1;
            rooms.add(new int[] {g[1], room});
            roomOf[g[2]] = room;
        }
        StringBuilder out = new StringBuilder().append(rooms.size()).append('\n');
        for (int r : roomOf) out.append(r).append(' ');
        System.out.println(out);
    }
}
```

**Main traps:**

- `<`, not `<=`: the departure day belongs to the stay.
- Print in input order.
- Room numbers from 1 to k.
- Sort by arrival, not by departure.
- Test with a checker, because many outputs are right.

**What to say in one breath:** "I sort the customers by arrival and keep a heap of rooms, with the earliest departure on top. If that guest left before today, I reuse the room. Otherwise all rooms are taken today and I open a new one. So on that day there are as many guests as rooms, and no plan can do better. I store each room at the customer's input position. O(n log n)."
