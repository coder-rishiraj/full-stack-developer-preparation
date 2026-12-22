---
problemId: cses-factory-machines
title: Factory Machines
source: cses
sourceUrl: https://cses.fi/problemset/task/1620
difficulty: medium
patterns: [sorting-searching, binary-search, heap-priority-queue]
relatedLessons: [a3-binary-search-on-answer, a3-binary-search, a3-lower-upper-bounds, a7-min-heap, a7-priority-queues, a1-java-syntax-competitive, a14-brute-force-first, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

A factory has n machines. Machine i needs k_i seconds to make one product, and it can make products one after another without a pause. All machines can run at the same time, and you decide who makes what. Print the smallest number of seconds after which t products can be finished. This is a whole program: it reads standard input and writes standard output.

**Example 1** (the CSES example)

- Input: `3 7` on the first line, `3 2 5` on the second
- Output: `8`
- Why: in 8 seconds the machines finish 2, 4 and 1 products, which is 7. In 7 seconds they finish 2, 3 and 1, which is only 6.

**Example 2** (an extra example: the CSES statement has only one)

- Input: `2 5` / `4 4`
- Output: `12`
- Why: products appear two at a time, at seconds 4, 8 and 12. After 8 seconds there are 4, so the fifth product has to wait for second 12, when 6 are finished. The total may pass t.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- 1 ≤ t ≤ 10^9.
- 1 ≤ k_i ≤ 10^9.
- The machines work simultaneously, and you may choose their schedule freely.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yourself yet, stop here. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Solve Example 1 by hand, second by second, and write down what you see.
3. Write down the largest answer the limits allow, and check which Java type holds it.
4. State your slowest correct method and how many steps it needs for that largest answer.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Turn the question around. If someone gives you a number of seconds, how many products can the factory finish by then, at most?

> [!HINT] Hint 2: the kind of tool you need
> With more time the factory never finishes fewer products. So over all possible times the answers to "is this enough?" read no, no, …, no, yes, yes, …. What finds the first yes without testing every time?

> [!HINT] Hint 3: almost the whole plan
> In T seconds machine i finishes ⌊T / k_i⌋ products. Add these up and compare with t. Search T between 1 and the time the fastest machine would need alone, halving the range after each test. Keep a time that is enough; discard a time that is not.

**Check yourself before revealing the walkthrough**

- [ ] My program prints 8 for Example 1 and 12 for Example 2
- [ ] I can argue that t products are impossible one second before my answer
- [ ] I computed the largest value of every variable, including the product counter, and it fits its type
- [ ] For `1 1000000000` / `1000000000` my program prints 1000000000000000000

## 3. Interview script: understand the problem (≈2 min)

**Me:** Let me say it back. Each machine has its own time per product. They all start at second 0 and run in parallel. I want the earliest second by which t products exist in total.

**Interviewer:** Yes.

**Me:** Can two machines share one product, or can a product be moved half-finished?

**Interviewer:** No. One product is made by one machine from start to end.

**Me:** So a machine that is halfway through a product at the end contributes nothing for it. And may the factory finish more than t? With two machines of 4 seconds and t = 5, products come in pairs.

**Interviewer:** Yes. At least t is what you need.

**Me:** Is there a setup time, or a gap between two products on the same machine?

**Interviewer:** No, neither.

**Me:** Then there is never a reason to let a machine stand idle, so "you decide the schedule" has an easy best choice: everybody works all the time. Let me check the example by hand. Times 3, 2, 5 and t = 7. After 6 seconds: 2 + 3 + 1 = 6 products. After 7 seconds: still 2 + 3 + 1 = 6. After 8: 2 + 4 + 1 = 7. So 8.

**Interviewer:** Good. What about the limits?

**Me:** Up to 2 · 10^5 machines, t up to 10^9, and k up to 10^9. The worst answer is one machine at 10^9 seconds making 10^9 products: 10^18 seconds. That needs a `long`, which holds up to about 9.2 · 10^18. And it tells me I can't walk through time second by second.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 2 · 10^5 | One pass over the machines is cheap. A few dozen passes are fine; a pass per second or per product is not. |
| 1 ≤ t ≤ 10^9 | Handling products one at a time costs up to 10^9 steps, each with extra work. |
| 1 ≤ k_i ≤ 10^9 | The answer can reach 10^9 · 10^9 = 10^18: `long`, and no loop over time. |
| Machines work simultaneously, free schedule | Every machine can work without a break, so its output depends only on the time. |
| Time limit 1 s | Roughly 10^8 simple operations, as a rough guide. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| A product belongs to one machine, start to finish | Machine i finishes ⌊T / k_i⌋ products in T seconds: round down. |
| Finishing more than t is fine | The test is "at least t", not "exactly t". |
| No setup time and no gaps | The c-th product of machine i is ready at second c · k_i. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Tokens may be split over lines differently from the statement | My reader takes tokens wherever they are, so this costs nothing. |

### Edge cases I will keep in mind

- One machine: the answer is t · k_1.
- t = 1: the answer is the fastest machine's time.
- As many equal machines as products: `4 4` / `1 1 1 1` gives 1, the smallest possible answer.
- One very slow machine next to a fast one: `2 3` / `1 1000000000` gives 3, and the slow machine never matters.
- The largest answer: `1 1000000000` / `1000000000` gives 10^18.

## 4. Think out loud: from first idea to best solution

The ladder: test every second in turn; jump from one finished product to the next with a heap; binary search the time; and finally jump straight to a time close to the answer and finish with the heap.

### Approach 1: Test every second in turn (too slow)

This rung costs one pass over the machines per second of the answer, and the answer can be 10^18. It is too slow for the largest tests, so it has no approach number.

#### What I say out loud

> "The simplest thing that is certainly right: for T = 1, 2, 3, … work out how many products are finished after T seconds, and stop at the first T with at least t. The count is easy, because a machine that never pauses finishes one product every k seconds."

#### Intuition

The hard part of the statement sounds like the schedule: who makes which product? But an idle machine never helps, so let every machine work without a break. Then the number of finished products depends on the time and on nothing else. After T seconds, machine i has finished ⌊T / k_i⌋ products. The brackets ⌊ ⌋ mean "round down": a half-finished product does not count.

```text
time      0  1  2  3  4  5  6  7  8
k = 3     |--------|--------|-----       2 finished by second 8
k = 2     |-----|-----|-----|-----|      4 finished by second 8
k = 5     |--------------|--------       1 finished by second 8
```

#### Algorithm

1. Set `time = 1`.
2. Add up `time / k_i` over all machines, using integer division.
3. If the sum is at least t, print `time`. Otherwise add 1 to `time` and go back to step 2.

#### Why it is correct

- **The count is the best possible.** In T seconds machine i has room for at most ⌊T / k_i⌋ whole products, and working without a break reaches that number. No schedule makes more.
- **It returns the smallest time.** Times are tried in increasing order, and it stops at the first one that is enough.
- **It stops.** After t · k_1 seconds, machine 1 alone has made t products.

#### Dry run

Example 1: k = 3, 2, 5 and t = 7.

| time | Finished by k = 3, 2, 5 | Sum | Enough (≥ 7)? |
|---|---|---|---|
| 1 | 0, 0, 0 | 0 | no |
| 2 | 0, 1, 0 | 1 | no |
| 3 | 1, 1, 0 | 2 | no |
| 4 | 1, 2, 0 | 3 | no |
| 5 | 1, 2, 1 | 4 | no |
| 6 | 2, 3, 1 | 6 | no |
| 7 | 2, 3, 1 | 6 | no |
| 8 | 2, 4, 1 | 7 | yes, print 8 |

The sum never goes down from one row to the next. Remember that; the third rung is built on it.

#### Java code

```java title="Approach 1: test every second (too slow for large answers)"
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
        int n = (int) nextLong();
        long t = nextLong();
        long[] k = new long[n];
        for (int i = 0; i < n; i++) k[i] = nextLong();
        System.out.println(scanTimes(k, t));
    }

    /** The first time T = 1, 2, 3, ... by which t products can be finished. */
    static long scanTimes(long[] k, long t) {
        long time = 1;
        while (productsBy(k, time) < t) {
            time++;
        }
        return time;
    }

    /** How many products all machines together finish within the given time. */
    static long productsBy(long[] k, long time) {
        long made = 0;
        for (long seconds : k) {
            made += time / seconds;
        }
        return made;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n · A) in the worst case**, where n is the number of machines and A is the answer in seconds. The outer loop runs A times, and each round does n divisions. A can be as large as min(k) · t = 10^18. Even with n = 1 that is 10^18 divisions, about 10^10 seconds at a rough 10^8 per second.

#### Space complexity

**O(1) auxiliary space**: a counter and a sum. The input array of n values is not counted.

#### The bridge to the next approach

> "Where does the time go? I test every second, but in most seconds nothing happens. In the example, nothing is finished at second 7. When k is a billion, nearly every second is empty. The interesting moments are the completions, and I need the t-th of them. So: can I jump from one completion to the next? I need the earliest upcoming completion among n machines, again and again, while the set changes. That is what a min-heap is for."

### Approach 2: Jump from completion to completion with a heap (too slow)

This rung costs one heap operation per product, up to 10^9 of them. It is also too slow for the largest tests.

#### What I say out loud

> "I keep, for each machine, the time of its next completion. I take the smallest one: that's the next finished product. Then this machine starts another product, so its next completion is k seconds later, and I put it back. After t takes, the time I took last is the answer."

#### Intuition

Think of all completion times written on one line: machine i contributes k_i, 2k_i, 3k_i, and so on. The answer is the t-th smallest number on that line. We never need the whole line, only the next number of each machine. A **min-heap** is a structure that hands out its smallest entry in O(log n) steps; Java's version is `PriorityQueue`. See [[a7-min-heap|Min Heap]].

#### Algorithm

1. Put one entry per machine in the heap: (next completion = k_i, seconds per product = k_i).
2. Repeat t times: take the entry with the smallest completion time and remember that time; add k_i to it; put it back.
3. Print the last remembered time.

#### Why it is correct

- **Invariant:** before each take, the heap holds, for every machine, its earliest completion that has not been taken yet.
- It holds at the start (the first completion of machine i is at k_i). Taking an entry and putting back the same machine's next completion keeps it true.
- So the smallest entry is the smallest completion not yet taken, and the takes come out in increasing order. The t-th take is the t-th smallest completion time.
- At that moment t products are finished. At any earlier second, only completions taken before it could have happened, and there are fewer than t of those.

#### Dry run

Example 1. Two entries tie at time 6; which one comes first does not change the answer.

| Product | Taken: machine, time | That machine's next completion |
|---|---|---|
| 1 | k = 2, time 2 | 4 |
| 2 | k = 3, time 3 | 6 |
| 3 | k = 2, time 4 | 6 |
| 4 | k = 5, time 5 | 10 |
| 5 | k = 2, time 6 | 8 |
| 6 | k = 3, time 6 | 9 |
| 7 | k = 2, time 8 | 10 |

The seventh product is ready at second 8.

#### Java code

```java title="Approach 2: simulate completions with a heap (too slow for large t)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        long t = nextLong();
        long[] k = new long[n];
        for (int i = 0; i < n; i++) k[i] = nextLong();
        System.out.println(simulateWithHeap(k, t));
    }

    /** Takes the t earliest completions one by one; the last one taken is the answer. */
    static long simulateWithHeap(long[] k, long t) {
        // {time at which this machine completes its next product, seconds per product}
        PriorityQueue<long[]> next = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (long seconds : k) {
            next.add(new long[] {seconds, seconds});
        }
        long time = 0;
        for (long made = 0; made < t; made++) {
            long[] machine = next.poll();
            time = machine[0];
            machine[0] += machine[1];                            // it starts another product at once
            next.add(machine);
        }
        return time;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O((n + t) log n) in the worst case**, t being the number of products: n inserts to fill the heap, then t rounds of one `poll` and one `add`, each O(log n). It no longer depends on the k values. With t = 10^9 and n = 2 · 10^5 that is 10^9 rounds of about 2 · 18 heap levels. I measured 1.8 s for t = 10^7 with n = 2 · 10^5 random machines (whole program, JDK 26, one Apple M2 Pro laptop), which extrapolates to about three minutes for t = 10^9. That last figure is an extrapolation, not a measurement.

#### Space complexity

**O(n) auxiliary space**: one heap entry per machine, each a small array object.

#### The bridge to the next approach

> "Now the cost is one step per product, and I still build products one at a time. But look back at the first idea: for a given time I can count all finished products with n divisions, without simulating any of them. Counting was never the problem. The problem was testing the times one after another."

> "And the counts never go down as time grows. So if some time is enough, every later time is enough, and if it isn't, no earlier time is. One test in the middle of the range tells me about a whole half. That is binary search, not over an array but over the possible answers."

### Approach 3: Binary search on the time (recommended)

#### What I say out loud

> "I search the answer itself. The smallest possible time is 1. The time that is surely enough is the fastest machine working alone: min(k) times t. I test the middle: add up mid / k over the machines. If that's at least t, mid is enough, so the answer is mid or earlier. If not, the answer is after mid. The range halves each time. Its size is at most 10^18, so that's about 60 tests of n divisions, 1.2 · 10^7 in total."

#### Intuition

Line up all times and write under each one whether it is enough for t products. For Example 1:

```text
time        1   2   3   4   5   6   7   8   9  10  ...
products    0   1   2   3   4   6   6   7   8  10  ...
≥ 7 ?      no  no  no  no  no  no  no  yes yes yes ...
                                       ^
                                       the answer: the first yes
```

A row of the form no, …, no, yes, …, yes is called **monotonic**: it changes at most once. Finding the first yes in it is an ordinary [[a3-lower-upper-bounds|lower bound]] search, although no array is stored anywhere. Each "is it enough?" is worked out when it is needed. This is [[a3-binary-search-on-answer|binary search on the answer]].

#### Algorithm

1. `lo = 1`, `hi = min(k) · t`.
2. While `lo < hi`:
   1. `mid = lo + (hi − lo) / 2`.
   2. Compute `made`, the sum of `mid / k_i`.
   3. If `made ≥ t`, set `hi = mid`. Otherwise set `lo = mid + 1`.
3. Print `lo`.

#### Why it is correct

- **The test is exact.** The sum of ⌊T / k_i⌋ is the most products any schedule can finish in T seconds (shown in the first rung).
- **The test is monotonic.** When T grows, no ⌊T / k_i⌋ gets smaller, so the sum does not either. Once a time is enough, all later times are.
- **The range contains the answer.** Time 0 gives 0 products, so the answer is at least 1. After min(k) · t seconds the fastest machine alone has made t products, so the answer is at most that.
- **Invariant:** `hi` is always enough, and every time below `lo` is not enough. If `mid` is enough, `hi = mid` keeps it. If `mid` is not, then nothing up to `mid` is, so `lo = mid + 1` keeps it.
- **It ends.** While `lo < hi`, `mid` is at least `lo` and less than `hi`, so both updates shrink the range. When `lo == hi`, that time is enough and everything before it is not: it is the answer.

**The 25-second version to say to the interviewer:**

> "In T seconds machine i finishes T over k_i products, rounded down, if it never pauses, and no schedule beats that. The sum never decreases as T grows, so 'enough' switches from no to yes once. I keep hi as a time that is enough and lo as a time with nothing enough before it. Each test halves the range, and when they meet I have the first time that is enough."

#### Dry run

Example 1: min(k) = 2 and t = 7, so `hi = 14`.

| lo | hi | mid | made | Action |
|---|---|---|---|---|
| 1 | 14 | 7 | 2 + 3 + 1 = 6 | 6 < 7: too short, `lo = 8` |
| 8 | 14 | 11 | 3 + 5 + 2 = 10 | 10 ≥ 7: enough, `hi = 11` |
| 8 | 11 | 9 | 3 + 4 + 1 = 8 | enough, `hi = 9` |
| 8 | 9 | 8 | 2 + 4 + 1 = 7 | enough, `hi = 8` |
| 8 | 8 | | | the range is one value: print 8 |

Four tests instead of eight. For an answer near 10^18 it would be about 60 instead of 10^18.

#### Java code

```java title="Approach 3: binary search on the time (recommended)"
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
        int n = (int) nextLong();
        long t = nextLong();
        long[] k = new long[n];
        for (int i = 0; i < n; i++) k[i] = nextLong();
        System.out.println(minTime(k, t));
    }

    /** The smallest time by which t products can be finished. */
    static long minTime(long[] k, long t) {
        long fastest = k[0];
        for (long seconds : k) {
            fastest = Math.min(fastest, seconds);
        }
        long lo = 1;
        long hi = fastest * t;                                   // the fastest machine alone; <= 10^18
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2;
            if (productsBy(k, mid) >= t) {
                hi = mid;                                        // mid is enough: the answer is mid or less
            } else {
                lo = mid + 1;                                    // mid is too short, and so is anything less
            }
        }
        return lo;
    }

    /** Products finished within time <= fastest * t: at most t per machine, so at most 2 * 10^14. */
    static long productsBy(long[] k, long time) {
        long made = 0;
        for (long seconds : k) {
            made += time / seconds;
        }
        return made;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n log(m · t)) in the worst case**, where m = min(k). The range starts with m · t values and halves each round, so there are at most ⌈log₂(m · t)⌉ rounds, and each round does n divisions. For the largest input, m · t = 10^18 gives 60 rounds (counted by running it), so 60 · 2 · 10^5 = 1.2 · 10^7 divisions. That is well inside one second: the whole program, reading included, took under 0.1 s on one laptop (JDK 26, Apple M2 Pro).

#### Space complexity

**O(1) auxiliary space**: a few `long` variables beside the input array. No recursion.

#### The bridge to the next approach

> "Sixty passes are plenty fast. But the first tests are far from the answer, and I can estimate the answer directly. Together the machines make 1/k_1 + 1/k_2 + … products per second, so t products take about t divided by that rate. Rounding down costs each machine less than one product, so at that time I'm short by at most about n products. And I already have a tool that adds a few products exactly: the heap."

### Approach 4: Jump to the average-rate time, then finish with the heap

#### What I say out loud

> "If products could be split, the factory would need exactly t / rate seconds, with rate the sum of the 1/k. The real answer can't be earlier than that. So I start a hair below that time, count what each machine has finished by division, and let the heap hand out the missing products, at most about two per machine. This is O(n log n) whatever the size of t and k."

#### Intuition

The heap rung was exact but started from zero. Start it late instead, at a time that is certainly before the answer yet close to it. The skipped part is counted with one division per machine.

How close? At time T machine i has finished ⌊T / k_i⌋ products, which is less than one below T / k_i. Added over n machines, we lose less than n products compared with the fractional total.

#### Algorithm

1. `rate` = the sum of 1 / k_i, as a `double`.
2. `start = ⌊(t / rate) · (1 − 10^−9)⌋`. The small margin keeps `start` below the true value of t / rate in spite of rounding in the `double` arithmetic.
3. For each machine: add `start / k_i` to `made`, and put its first completion after `start`, `(start / k_i + 1) · k_i`, in the heap.
4. While `made < t`: take the earliest completion, remember its time, put the machine's next completion back, add 1 to `made`.
5. Print the last remembered time.

#### Why it is correct

- **`start` is before the answer.** The true sum of `start / k_i` without rounding is `start · rate`, which is less than t. Rounding down only lowers it. So `made < t` when the loop begins, the answer is later than `start`, and the loop runs at least once.
- **The `double` error is covered.** Adding n positive numbers one by one gives a relative error of at most about n · 2^−53, which is about 2 · 10^−11 for n = 2 · 10^5. The margin 10^−9 is much larger.
- **The rest is the heap rung.** Every completion up to `start` is counted, and the heap holds each machine's earliest completion after `start`. From there the invariant of the heap rung applies word for word.
- **Few rounds remain.** `made` is more than `start · rate − n`. The margin and the rounding of `start` to a whole second cost at most n + 2 further products, because rate ≤ n. So the loop runs at most about 2n + 2 times.

#### Dry run

Example 1: rate = 1/3 + 1/2 + 1/5 ≈ 1.0333, and 7 / 1.0333 ≈ 6.774, so `start = 6`.

| Machine | Finished by second 6 | First completion after 6 |
|---|---|---|
| k = 3 | 2 | 9 |
| k = 2 | 3 | 8 |
| k = 5 | 1 | 10 |

`made = 6`, one product short. The heap's earliest completion is 8 (the k = 2 machine), and then `made = 7`. Print 8.

Note that ⌈6.774⌉ = 7 is not the answer. The average rate gives a lower bound, not the result.

#### Java code

```java title="Approach 4: start at the average-rate time, finish with a heap"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.PriorityQueue;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;
    static StringTokenizer st;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        st = new StringTokenizer("");
        int n = (int) nextLong();
        long t = nextLong();
        long[] k = new long[n];
        for (int i = 0; i < n; i++) k[i] = nextLong();
        System.out.println(jumpThenHeap(k, t));
    }

    static long jumpThenHeap(long[] k, long t) {
        double rate = 0;                                         // products per second, all machines
        for (long seconds : k) {
            rate += 1.0 / seconds;
        }
        // A time slightly below t / rate: the margin is far larger than the rounding error.
        long start = (long) (t / rate * (1 - 1e-9));

        long made = 0;
        PriorityQueue<long[]> next = new PriorityQueue<>((a, b) -> Long.compare(a[0], b[0]));
        for (long seconds : k) {
            long done = start / seconds;
            made += done;
            next.add(new long[] {(done + 1) * seconds, seconds}); // its first completion after start
        }
        long time = start;
        while (made < t) {                                       // at most about 2n + 2 rounds
            long[] machine = next.poll();
            time = machine[0];
            machine[0] += machine[1];
            next.add(machine);
            made++;
        }
        return time;
    }

    static long nextLong() throws IOException {
        while (!st.hasMoreTokens()) {
            st = new StringTokenizer(in.readLine());
        }
        return Long.parseLong(st.nextToken());
    }
}
```

#### Time complexity

**O(n log n) in the worst case**: one pass for the rate, n heap inserts, and at most about 2n + 2 rounds of two heap operations, each O(log n). Neither t nor the k values appear. On the largest input with all k = 10^9 the loop ran 200,000 times (counted). In running time it is no faster than Approach 3 here: both programs took under 0.1 s, most of it input and JVM start.

#### Space complexity

**O(n) auxiliary space** for the heap entries.

## 5. Comparison table

n = number of machines, t = number of products, A = the answer in seconds, m = min(k). Nothing is hashed or randomized, so expected and worst case agree.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every second | O(n · A) | O(n · A), with A up to 10^18 | O(1) |
| 2. Heap of completions | O((n + t) log n) | O((n + t) log n), 10^9 rounds at the limit | O(n) |
| 3. Binary search on the time | O(n log(m · t)) | O(n log(m · t)), about 1.2 · 10^7 divisions | O(1) |
| 4. Average-rate start + heap | O(n log n) | O(n log n) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every second | Shows the counting formula; nothing to get wrong | Hopeless when the answer is large | As the stated baseline |
| 2. Heap of completions | Independent of the k values; also tells who makes which product | One step per product | Small t, or when the schedule itself is wanted |
| 3. Binary search | Short, integers only, O(1) memory | Needs the monotonic argument and care with overflow | The default answer |
| 4. Average rate + heap | Bound does not depend on t or k | Floating point needs a safety margin; more code | Much larger t and k, where 60 rounds would become hundreds |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the binary search on the time (Approach 3). It is about ten lines, uses only integers, and its argument fits in three sentences.

**Is it optimal?** In the worst case a correct algorithm must look at essentially every machine, because an unread machine might be the fastest. So there is an Ω(n) worst-case lower bound. The binary search is above that by a factor of at most 60 for these limits. I do not claim it is the best possible bound.

**When Approach 4 is better:** when t and k are so large that the number of rounds matters more than log n. For the given limits it is not faster in practice, and it brings in floating point.

**Where to stop:** after Approach 3. Tightening the search range (with the average rate, for example) saves rounds but changes nothing the interviewer cares about. One sentence about it is enough.

## 7. Interview script: code it and test it

### What I say while coding

> "Everything is a `long`: the answer can be 10^18. `hi` is min(k) · t, at most 10^18, and `lo + (hi − lo) / 2` stays below `hi`."

> "Let me check the counter too. With `mid ≤ min(k) · t`, each machine makes at most `mid / min(k) ≤ t` products. So the sum is at most n · t = 2 · 10^14. No overflow, and no early exit is needed. That is a property of this upper bound; with a looser one I'd have to stop adding once I reach t."

> "Loop while `lo < hi`. Enough: keep mid with `hi = mid`. Not enough: `lo = mid + 1`."

> "Input has 2 · 10^5 numbers, so I read with a `BufferedReader` and a `StringTokenizer` instead of `Scanner`."

### Testing out loud

**Example 1:** traced in section 4, prints 8.

**Example 2, `2 5` / `4 4`:** `hi = 20`. mid 10 gives 4 < 5, `lo = 11`. mid 15 gives 6, `hi = 15`. mid 13 gives 6, `hi = 13`. mid 12 gives 6, `hi = 12`. mid 11 gives 4, `lo = 12`. Prints 12, although no time gives exactly 5 products.

**One machine, `1 3` / `4`:** `hi = 12`. mid 6 gives 1, `lo = 7`. mid 9 gives 2, `lo = 10`. mid 11 gives 2, `lo = 12`. Prints 12 = 3 · 4.

**t = 1, `3 1` / `5 2 9`:** `hi = 2`. mid 1 gives 0, `lo = 2`. Prints 2, the fastest machine.

**Smallest answer, `4 4` / `1 1 1 1`:** `hi = 4`. mid 2 gives 8, `hi = 2`. mid 1 gives 4, `hi = 1`. Prints 1.

**One very slow machine, `2 3` / `1 1000000000`:** `hi = 3`. mid 2 gives 2 + 0, `lo = 3`. Prints 3.

**Largest answer, `1 1000000000` / `1000000000`:** `hi = 10^18` and nothing below it is enough. Prints 1000000000000000000.

**Official tests:** Approaches 3 and 4 and the skeleton in section 13 pass the 12 official CSES tests stored with this site. The two slow rungs pass the ones they can finish.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Whole products only, at least t, no gaps, the answer up to 10^18 |
| Counting formula and slow rungs | 6 min | ⌊T / k⌋ per machine; second by second; heap of completions |
| Turn to the answer | 4 min | Monotonic, bounds 1 and min(k) · t |
| Correctness | 3 min | The invariant for `lo` and `hi` |
| Code | 7 min | Reader, bounds, loop, counter |
| Test | 6 min | Example 1, an overshoot (`4 4`), one machine, the largest answer |
| Challenges and follow-ups | the rest | Overflow, the average-rate bound, changed problems |

**Where the time should go:** the types and bounds. The algorithm is short; overflow is what breaks it.

**If stuck:** say, "I can't compute the time directly, but if you told me a time, could I check it?" That question is the whole solution.

## 9. Interviewer challenges

### About correctness

#### Why is the check monotonic, and what would break if it were not?

**What they are testing:** whether you know the one property binary search needs.

**How to reason:** look at one term, ⌊T / k⌋, as T grows. Then ask what the search throws away after each test.

**What I say:** "Each machine's count never goes down when T grows, so neither does the sum. So if T is enough, so is T + 1. The search relies on that twice: when mid is not enough it discards everything before mid without testing it, and when mid is enough it discards everything after."

**Nuance:** the count can stay equal from one second to the next (6 and 6 at seconds 6 and 7 in Example 1). That is fine: the search needs "never decreases", not "always increases".

#### The machines never coordinate in your check. Why can you ignore the schedule?

**What they are testing:** whether you noticed that the scheduling part of the statement needs an argument.

**How to reason:** find the most one machine can do in T seconds, then check that all machines can reach their maximum at once.

**What I say:** "In T seconds machine i has room for at most T over k_i whole products. Products are independent and nothing is shared, so all machines can reach their maximum at the same time by never pausing. If the total is above t, some of them can stop early."

**Nuance:** if machines shared a worker or a material, they could no longer all reach their maximum together, and the check would need its own algorithm.

### About bounds and overflow

#### Where can this overflow?

**What they are testing:** careful arithmetic at the limits.

**How to reason:** take each expression and insert the largest values: `hi`, `mid`, the counter.

**What I say:** "`hi` is at most 10^9 · 10^9 = 10^18, fine in a `long`, but only if the multiplication is done in `long`. The counter is at most n · t = 2 · 10^14, because mid never exceeds min(k) · t, so no machine counts more than t."

**Nuance:** with `hi = max(k) · t` the counter can overflow. On 199,999 machines with k = 1, one with k = 10^9 and t = 10^9, that version printed 567978089919968855 instead of 5001 (reproduced). If you prefer a loose bound, stop adding as soon as the counter reaches t.

#### Why not compute t divided by the total rate and round up?

**What they are testing:** whether you see the effect of rounding down per machine.

**How to reason:** test the formula on Example 1.

**What I say:** "That treats products as divisible. For 3, 2, 5 and t = 7 it gives 6.77, so 7, and the real answer is 8, because at second 7 three machines each hold an unfinished product. It is a valid lower bound, so it can start a faster search, but it isn't the answer."

**Nuance:** Approach 4 uses exactly this lower bound and repairs the difference with the heap.

## 10. Follow-up questions the interviewer might ask

**"Print how many products each machine makes."**
At the answer T, machine i can make ⌊T / k_i⌋. If the sum exceeds t, reduce some counts by the surplus. O(n) after the search.

**"Machine i becomes available only at second s_i."**
Its count is ⌊(T − s_i) / k_i⌋ when T ≥ s_i, and 0 otherwise. That still never decreases with T, so the same search works. Raise `hi` to s_j + k_j · t for some machine j, and stop adding once the counter reaches t, because the old overflow argument no longer holds.

**"Machine i may run for at most b_i products."**
Use min(b_i, ⌊T / k_i⌋). First check that the b_i add up to at least t. An upper bound for the time is then max(k_i · b_i). Same complexity.

**"Many queries, each with a different t, for the same machines."**
Run the search per query: O(n log(m · t)) each. Machines with equal k can be merged into one entry with a multiplicity, which helps when few distinct values occur.

**"We may buy one extra machine with a given k. How much time does that save?"**
Add it and search again, using the old answer as `hi`: O(n log A).

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Rounding the average rate.** ⌈t / Σ(1/k)⌉ gives 7 for Example 1; the answer is 8.
- **Giving the next product to whichever machine is free first.** With machines 1 and 10 and t = 2, that sends the second product to the idle slow machine and finishes at second 10. The fast machine alone finishes at second 2. What matters is who would *finish* first.
- **Looking for a time with exactly t products.** In Example 2 no time gives exactly 5. The test must be "at least t".

### Implementation mistakes

> [!MISTAKE] Multiplying in int
> With `int` values for min(k) and t, the product wraps before it is stored in the `long`. For `1 1000000000` / `1000000000` such a version printed 1 instead of 10^18 (reproduced).

- **`hi = mid − 1` when mid is enough.** It throws away a time that may be the answer: Example 2 printed 11 instead of 12 (reproduced). Example 1 still printed 8, so the official example does not catch it.
- **An `int` counter.** For `5 1000000000` / `1 1 1 1 1` it printed 1000000000 instead of 200000000 (reproduced).
- **`while (lo <= hi)` together with `hi = mid`.** Once `lo == hi` and mid is enough, nothing changes any more: an endless loop.

## 12. Pattern recognition

**The pattern:** binary search on the answer, with a check that counts. You cannot compute the smallest time directly, but for a given time you can count what is achievable, and that count never decreases.

**Signals in the problem statement:**

- "Shortest time", "minimum rate", "smallest capacity" for reaching a fixed amount of work.
- Workers in parallel, each with its own speed.
- An answer far too large to loop over (10^18), with an input small enough for a few dozen passes.

**Related problems in this list:**

- [[nc-koko-eating-bananas|Koko Eating Bananas]]: the same shape with roles swapped: search the speed, add up hours rounded *up*.
- [[nc-capacity-to-ship-packages-within-d-days|Capacity to Ship Packages Within D Days]]: search the capacity; the check is a greedy walk.
- [[cses-array-division|Array Division]]: search the largest allowed sum.
- [[cses-multiplication-table|Multiplication Table]]: the same counting check, used to find a median.

**Takeaway:** when the answer is a smallest amount of time or capacity, ask: "given the amount, can I check it in one pass, and does more never hurt?" Two yeses mean binary search.

## 13. 60-second revision card

**Key insight:** in T seconds the factory can finish the sum of ⌊T / k_i⌋ products, and this never decreases with T. Find the first T where it reaches t.

**Invariant:** `hi` is enough; every time below `lo` is not.

**Complexity:** O(n log(min(k) · t)) time, about 60 passes at the limits; O(1) auxiliary space.

**Code skeleton:**

```java title="Factory Machines, binary search on the time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        long t = Long.parseLong(st.nextToken()), fastest = Long.MAX_VALUE;
        long[] k = new long[n];
        st = new StringTokenizer(in.readLine());
        for (int i = 0; i < n; i++) {
            k[i] = Long.parseLong(st.nextToken());
            fastest = Math.min(fastest, k[i]);
        }
        long lo = 1, hi = fastest * t;
        while (lo < hi) {
            long mid = lo + (hi - lo) / 2, made = 0;
            for (long s : k) made += mid / s;
            if (made >= t) hi = mid; else lo = mid + 1;
        }
        System.out.println(lo);
    }
}
```

**Main traps:**

- `long` everywhere, and multiply in `long`.
- `hi = min(k) · t` keeps the counter at or below n · t. With a looser bound, stop adding at t.
- "At least t", not "exactly t".
- `hi = mid` when enough, `lo = mid + 1` when not.

**What to say in one breath:** "For a time T I can count the products with one division per machine, and more time never gives fewer. So I binary search T between 1 and the fastest machine's solo time, about 60 passes over the machines, all in `long`."
