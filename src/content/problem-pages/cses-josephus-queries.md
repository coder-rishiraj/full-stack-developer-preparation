---
problemId: cses-josephus-queries
title: Josephus Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2164
difficulty: medium
patterns: [mathematics, recursion, divide-and-conquer, simulation]
relatedLessons: [a1-recursion, a5-queue, a1-time-complexity, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

n children stand in a circle, numbered 1 to n. One child is skipped, the next one leaves, one is skipped, the next one leaves, around the circle until nobody is left. Child 1 is skipped first, so child 2 is the first to leave.

You get q questions. Each one has its own n and a number k: which child is the k-th to leave a circle of n children? Print one answer per question.

**Example 1** (the CSES example)

- Input: `4`, then the lines `7 1`, `7 3`, `2 2`, `1337 1313`
- Output: `2`, `6`, `1`, `1107`
- Why: seven children leave in the order 2, 4, 6, 1, 5, 3, 7. The first is 2 and the third is 6. Two children leave in the order 2, 1. The last answer is hard to check by hand.

**Example 2** (an extra example)

- Input: `1`, then the line `7 6`
- Output: `3`
- Why: the sixth child in the order 2, 4, 6, 1, 5, 3, 7 is 3.

**What the problem statement guarantees**

- The first line has q with 1 ≤ q ≤ 10^5. Then q lines follow with two integers n and k each.
- 1 ≤ k ≤ n ≤ 10^9.
- The output is q integers, one answer per question.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Write down the order of leaving for n = 7 and for n = 8 on paper. Draw a line each time you pass from the last child to the first.
2. Without playing the game: who is number 300,000,000 to leave if n = 10^9? You can answer this in your head.
3. Now try number 500,000,001. Who is still here at that moment, and whose turn is it?
4. Set a timer for 35 minutes and talk out loud. Test your program against a slow one for all n up to 50 and all k.

> [!HINT] Hint 1: a small nudge
> The children who leave the first time around are easy to name. How many are they, and which number does the k-th of them have? So a question with a small k is answered at once. What do you know about the circle when k is larger?

> [!HINT] Hint 2: the kind of tool you need
> After the first time around, about half of the children are left, and they play the same game. Only their numbers are wrong. Give them new numbers 1, 2, 3, …, starting with the one who is skipped next. Then a smaller question of the same kind is left. How do you get from a new number back to the old one?

> [!HINT] Hint 3: almost the whole plan
> If k ≤ n / 2 (rounded down), the answer is 2k. Otherwise, solve the question for n − n/2 children and k − n/2 with a recursive call. It gives a new number x. If n is even, child 1 is skipped next, and x stands for 2x − 1. If n is odd, child n is skipped next: x = 1 stands for n, and every other x stands for 2x − 3. With one child, the answer is 1.

**Check yourself before revealing the walkthrough**

- [ ] My program gives 2, 6, 1 and 1107 for the four questions of Example 1
- [ ] It gives 7 for `7 7` and 1 for `1 1`
- [ ] I can say who is skipped next after the first time around, for even and for odd n
- [ ] I can say how many steps one question takes for n = 10^9

## 3. Interview script: understand the problem (≈3 min)

**Me:** The same game as in the first Josephus problem: skip one, remove one. But now I only want the k-th child to leave, and there are many questions. Do they all have the same n?

**Interviewer:** No. Each question has its own n.

**Me:** How large?

**Interviewer:** n up to a billion, and 100,000 questions.

**Me:** Then I can't play the game even once: a billion turns take seconds. And an array of a billion children doesn't fit into 512 MB. I need something like log n steps per question.

**Interviewer:** Where would you start?

**Me:** With what I know for free. The first time around, 2, 4, 6 and so on leave. So for n = 10^9 the first 500 million answers are 2k. The question is what happens after that. Let me take n = 7. After 2, 4 and 6 have left, the children 1, 3, 5, 7 are here. 7 was skipped, so 1 leaves next. Then 3 is skipped, 5 leaves, 7 is skipped, 3 leaves, and 7 is the last.

**Interviewer:** And for n = 8?

**Me:** 2, 4, 6, 8 leave. The last step was a removal, so now 1 is skipped again. It starts over with 1, 3, 5, 7, and 3 leaves next. So even and odd n behave differently after the first time around. For even n the next round starts at child 1, for odd n it starts at the last child. I'll need to be careful there.

**Interviewer:** Good. Does k start at 1?

**Me:** In the example, `7 1` gives 2, so yes.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ k ≤ n ≤ 10^9 | No array of n children and no loop over n or k. Something that halves n needs only about 30 steps. |
| 1 ≤ q ≤ 10^5 | At 10^8 simple steps per second (a rough guide), about 1,000 steps per question are possible, not more. |
| Every question has its own n | The work for one circle does not help with the next one. |
| All numbers up to 10^9 | They fit in an `int`. I still have to check the results of my calculations. |
| Time limit 1 s, memory limit 512 MB | Reading 200,000 numbers should be done with a fast reader. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Questions are independent and have different n | One method answers one question. |
| Child 1 is skipped first, and k counts from 1 | `7 1` is 2. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Answers are printed in the order of the questions, one per line | As in the example. |
| The same question may appear twice | Nothing forbids it, and it does not matter for a method without memory. |

### Edge cases I will keep in mind

- `1 1`: one child, where half of n is 0.
- k = n/2 rounded down: the last child of the first time around, such as `8 4`.
- The next k after that, for even n (`8 5`) and for odd n (`7 4`).
- k = n for odd n, `7 7`: the answer is child n itself.
- n is a power of two and k = n, `8 8`: every round is even.
- `1000000000 1000000000`: the most steps and the largest numbers.

## 4. Think out loud: from first idea to best solution

> "Playing the game costs k turns and memory for n children. The memory can go: I can calculate backwards where a child stood before each removal. That still costs k steps. Then I take a whole round as one step instead of one removal. Half of the children leave per round, so there are only about 30 rounds. The core of the problem is the renumbering between two rounds."

### Approach 1: Play the game for every question (only for small n)

#### What I say out loud

> "For each question I put n children into a queue and play until the k-th one leaves. Skipping means moving from the front to the back. It's right by definition. For n = 10^9 it fits neither the time nor the memory, but I'll use it to test the others."

#### Intuition

This is the solution of [[cses-josephus-problem-i|Josephus Problem I]], stopped after k removals. A [[a5-queue|queue]] holds the children in the order of their turns.

#### Algorithm

For each question:

1. Add 1 to n to a queue.
2. Do k − 1 times: move the front child to the back, then remove the front child.
3. Move the front child to the back once more. The front child is the answer.

#### Why it is correct

At the start of each turn, the queue holds the children who are still here, in the order of the circle, beginning with the one who is skipped next. One turn removes the second of them and starts again with the third. So the k-th turn finds the k-th child to leave.

#### Dry run

`7 6`. States printed by the code.

| Turn | Queue before | Skipped | Leaves |
|---|---|---|---|
| 1 | 1 2 3 4 5 6 7 | 1 | 2 |
| 2 | 3 4 5 6 7 1 | 3 | 4 |
| 3 | 5 6 7 1 3 | 5 | 6 |
| 4 | 7 1 3 5 | 7 | 1 |
| 5 | 3 5 7 | 3 | 5 |
| 6 | 7 3 | 7 | 3: the answer |

Prints `3`.

#### Java code

```java title="Approach 1: play the game for every question (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.ArrayDeque;
import java.util.Queue;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int q = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
            out.append(kthBySimulation(n, k)).append('\n');
        }
        System.out.print(out);
    }

    /** Plays the game for n children until the k-th one leaves. */
    static int kthBySimulation(int n, int k) {
        Queue<Integer> circle = new ArrayDeque<>();
        for (int child = 1; child <= n; child++) {
            circle.add(child);
        }
        for (int removals = 1; removals < k; removals++) {
            circle.add(circle.remove());         // skipped
            circle.remove();                     // removed, but not the one we want
        }
        circle.add(circle.remove());
        return circle.remove();
    }
}
```

#### Time complexity

**O(n)** per question: n children are added, and k ≤ n turns are played. For 10^5 questions with n = 10^9 that is about 10^14 steps.

#### Space complexity

**O(n)**: the queue. For n = 10^9 the references alone need 4 GB or more, far over the limit of 512 MB.

#### The bridge to the next approach

> "I store a billion children to learn about one. Can I follow only this one child? At the moment it leaves I know exactly where it stands: it is the second one in the circle. And I know how many children are in the circle then: n − k + 1. If I can say where it stood one removal earlier, I can go back step by step to the start. There, the place is the number."

### Approach 2: Go back one removal at a time (only for small k)

#### What I say out loud

> "I number places instead of children. Place 0 is the one who is skipped next, place 1 is the one who leaves. After a removal, the child at place 2 becomes place 0. So everybody's place gets smaller by 2, around the circle. Backwards, it gets larger by 2, modulo the size of the larger circle. I start with place 1 in the circle of n − k + 1 children and go back k − 1 removals. No queue, no memory. But it's still a loop of length k."

#### Intuition

This is the classical way to solve the Josephus problem. Here is one removal in a circle of 4 children:

```text
place      0        1        2       3
child      A        B        C       D
           skipped  leaves

after the removal, the circle starts at C:

place      0        1        2
child      C        D        A
```

C moved from place 2 to 0, D from 3 to 1, and A from 0 to 2. Going back: old place = (new place + 2) modulo 4. For A that is (2 + 2) % 4 = 0. Notice that the divisor is the size of the circle *before* the removal.

#### Algorithm

For each question:

1. `size = n − k + 1`: the circle in which our child leaves. `place = 1`, or 0 if `size` is 1.
2. While `size < n`: raise `size` by 1, then `place = (place + 2) % size`.
3. The answer is `place + 1`.

#### Why it is correct

- **Start:** before the k-th removal, k − 1 children have left, so n − k + 1 are here. The child at place 1 leaves. With only one child, place 1 is place 0 again.
- **One step back:** in a circle of `size` children, the places 0 and 1 are used up by the turn, and the next turn starts at place 2. So the child with the new place p had the old place p + 2, around the circle.
- **End:** in the full circle of n children, place 0 is child 1. So the number is the place plus 1.

#### Dry run

`7 6`: the child leaves a circle of 7 − 6 + 1 = 2 children.

| size | place | Calculation |
|---|---|---|
| 2 | 1 | the start: the second child leaves |
| 3 | 0 | (1 + 2) % 3 |
| 4 | 2 | (0 + 2) % 4 |
| 5 | 4 | (2 + 2) % 5 |
| 6 | 0 | (4 + 2) % 6 |
| 7 | 2 | (0 + 2) % 7 |

The answer is 2 + 1 = `3`. Compare with the table of Approach 1, read from bottom to top: child 3 stands at place 1 of `7 3`, at place 0 of `3 5 7`, at place 2 of `7 1 3 5`, and so on.

#### Java code

```java title="Approach 2: go back one removal at a time (only for small k)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int q = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
            out.append(kthByRemovals(n, k)).append('\n');
        }
        System.out.print(out);
    }

    /** Builds the answer up from a small circle, adding back one removed child at a time. */
    static int kthByRemovals(int n, int k) {
        int size = n - k + 1;                    // so many children are left when number k is chosen
        int place = 1 % size;                    // places count from 0: the second child, or the only one
        while (size < n) {
            size++;
            place = (place + 2) % size;          // the same child's place, one removal earlier
        }
        return place + 1;
    }
}
```

#### Time complexity

**O(k)** per question: k − 1 steps. The single question `1000000000 1000000000` took about 4 seconds here. With 10^5 such questions there are 10^14 steps.

#### Space complexity

**O(1)** per question.

#### The bridge to the next approach

> "The memory problem is gone, but I go through k removals one by one. And most of them are boring: 'place plus 2' again and again, without touching the end of the circle. The interesting moment is when the circle closes, and that happens only once per round. In the first round I know everything already: 2, 4, 6, … leave. So let me use the same idea, renumbering what is left, but once per round and not once per removal."

### Approach 3: Halve the circle with every step (recommended)

#### What I say out loud

> "In the first round the even numbers leave, that's n/2 children, rounded down. If k is among them, the answer is 2k. Otherwise I give the children who are left new numbers, starting with the one who is skipped next. Then it's the same game with half as many children, and I ask for child k − n/2 there. A recursive call answers that. At the end I translate the new number back into the old one. For even n this is 2x − 1. For odd n it's 2x − 3, except that x = 1 means child n."

#### Intuition

The game after the first round is again a game of "skip one, remove one". The method can use itself for that, which is called [[a1-recursion|recursion]]. The only work is the translation between the numbers. We need the old number for each new number x, and this depends on how the round ends.

**Even n, for example 8.** The last child, 8, leaves. So child 1 is skipped next and gets the new number 1.

```text
old numbers    1  2  3  4  5  6  7  8
first round    s  R  s  R  s  R  s  R        ends with a removal

who is left    1  3  5  7
new number x   1  2  3  4                    old = 2x - 1
```

**Odd n, for example 7.** The last child, 7, is skipped. The next to leave is child 1, and that is only right if the child *before* it counts as skipped. That child is 7. So the new circle starts at 7.

```text
old numbers    1  2  3  4  5  6  7
first round    s  R  s  R  s  R  s           ends with a skip

who is left    7  1  3  5
new number x   1  2  3  4                    old = 2x - 3, but x = 1 is n
```

Compare the two lines "who is left". In the odd case everyone after the first has moved one place to the right. That is why 2x − 1 becomes 2(x − 1) − 1 = 2x − 3.

But was child 7 not skipped already? Yes. The new game "skips" it on paper as its first step. In the real game that is the same skip, the one at the end of the first round. Nobody is skipped twice. We only draw the line between the rounds one step earlier.

For `7 6` the calls are:

```mermaid title="The calls for n = 7, k = 6. Dotted arrows: the answers on the way back"
flowchart TD
    A["n = 7, k = 6: 3 leave, 6 > 3"] -->|"n = 4, k = 6 - 3"| B["n = 4, k = 3: 2 leave, 3 > 2"]
    B -->|"n = 2, k = 3 - 2"| C["n = 2, k = 1: 1 leaves, 1 ≤ 1"]
    C -. "x = 2 · 1 = 2" .-> B
    B -. "4 is even: 2 · 2 - 1 = 3" .-> A
    A --> D["7 is odd: 2 · 3 - 3 = 3"]
```

On the way down n is halved and k gets smaller. On the way back, a number is translated once per level.

#### Algorithm

`kthRemoved(n, k)`:

1. If n = 1, return 1.
2. `removed = n / 2`, rounded down. If `k ≤ removed`, return 2k.
3. `x = kthRemoved(n − removed, k − removed)`.
4. If n is even, return 2x − 1. If n is odd, return n for x = 1, and 2x − 3 otherwise.

#### Why it is correct

We show it for each n, and may assume that it is right for all smaller circles (this is called induction). For n = 1 the only child leaves.

- **First round.** The children 2, 4, 6, … leave, `removed` of them, in this order. So the k-th one is 2k for k ≤ `removed`.
- **Even n.** The round ends with the removal of n. The children 1, 3, 5, …, n − 1 are left, and 1 is skipped next. So the rest is a complete game with n/2 children, in which the x-th child is the x-th odd number, 2x − 1.
- **Odd n.** The round ends with n − 1 leaving and n being skipped. Move this last skip into the next round. Then the rest is a complete game that begins with skipping n, and its circle is n, 1, 3, …, n − 2. The first child is n. For x ≥ 2, the x-th child is the (x − 1)-th odd number, 2(x − 1) − 1 = 2x − 3.
- **The rest.** `removed` children left in the first round, so our child is number k − `removed` in the new game. That game has n − `removed` children, fewer than n for n ≥ 2, so the recursive call is right by assumption. And 1 ≤ k − `removed` ≤ n − `removed`, so the question is a legal one.

**Can a number get too large?** 2k is at most n. And x is at most n − `removed` ≤ (n + 1)/2, so 2x ≤ n + 1 ≤ 10^9 + 1. That is below 2^31 − 1, so `int` is enough everywhere.

**The 20-second version to say to the interviewer:**

> "The first round removes the even numbers, so the first n/2 answers are 2k. What's left is the same game with half the children, if I number them from the one who is skipped next. For even n that's child 1, so new number x was 2x − 1. For odd n it's child n, so x = 1 was n, and the others were 2x − 3. Each call halves n, so there are at most 31 calls."

#### Dry run

`7 6`. States printed by the code.

| Call | removed | k ≤ removed? | What happens | Returns |
|---|---|---|---|---|
| n = 7, k = 6 | 3 | no | asks for n = 4, k = 3 | |
| n = 4, k = 3 | 2 | no | asks for n = 2, k = 1 | |
| n = 2, k = 1 | 1 | yes | 2 · 1 | 2 |
| back in n = 4 | | | even: 2 · 2 − 1 | 3 |
| back in n = 7 | | | odd, x = 3: 2 · 3 − 3 | 3 |

Prints `3`. Check the middle level: the circle of 4 is 7, 1, 3, 5 with the new numbers 1 to 4. New number 3 is child 3.

#### Java code

```java title="Approach 3: halve the circle with every step (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int q = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
            out.append(kthRemoved(n, k)).append('\n');
        }
        System.out.print(out);
    }

    /** The k-th child to leave a circle of children 1..n, when child 1 is skipped first. */
    static int kthRemoved(int n, int k) {
        if (n == 1) {
            return 1;
        }
        int removed = n / 2;                     // this round removes 2, 4, 6, ...
        if (k <= removed) {
            return 2 * k;                        // at most n: no overflow
        }
        int x = kthRemoved(n - removed, k - removed);   // the answer in the next round's numbers
        if (n % 2 == 0) {
            return 2 * x - 1;                    // the next round starts at child 1: 1, 3, 5, ...
        }
        return x == 1 ? n : 2 * x - 3;           // the next round starts at child n: n, 1, 3, ...
    }
}
```

#### Time complexity

**O(log n)** per question. Each call goes from n to n/2, rounded up, and does a fixed number of steps. For n = 10^9 there are at most 31 calls: 30 halvings lead to 1. So 10^5 questions need at most 3.1 million calls, far below the rough guide of 10^8 simple steps per second. In total **O(q log n)**.

#### Space complexity

**O(log n)** for the waiting calls: at most 31 at the same time. That is no danger for the call stack. The collected output has at most 10^5 short lines.

#### The bridge to the next approach

> "This is fast enough by a wide margin, and I'd stop here. The recursion goes down to find the round, and then up again to translate the number. The way up is needed because I use new numbers in every round. What if I keep the old ones? In the first round the children are 1, 2, 3, …. After it they are every second number. After the next round they are every fourth number. So the circle always has a simple form in the old numbers, and I can describe it with a start and a gap."

### Approach 4: Keep the start and the gap of the circle

#### What I say out loud

> "In every round, the children who are still here have equal gaps: 1, 3, 5, 7 or 3, 7, 11. So I store the first one, the gap and how many they are. I also need one flag: is the first one skipped or removed in this round? Then a round is a few additions, and when k falls into the round, I calculate the child directly. No recursion and no way back."

#### Intuition

This is the view of the laps from [[cses-josephus-problem-i|Josephus Problem I]], but a whole lap is described by four numbers. This time I do not move the skip at the end of a round into the next one. So the first child is always the smallest number, and a flag says what happens to it.

```text
n = 7     first  gap  size  skip     children       leave
round 1     1     1     7   true     1 2 3 4 5 6 7  2 4 6    3 of 7
round 2     1     2     4   false    1 3 5 7        1 5      2 of 4
round 3     3     4     2   false    3 7            3        1 of 2
round 4     7     8     1   false    7              7
```

The gap doubles every time. The first child changes only if it was removed: then its neighbour is the new first one. The flag changes after a round with an odd number of children, because such a round ends the way it began. (Skip … skip means: next comes a removal.)

#### Algorithm

1. `first = 1`, `gap = 1`, `size = n`, `skip = true`.
2. `removed` = `size / 2` if the first one is skipped, otherwise `(size + 1) / 2`, both rounded down.
3. If `k ≤ removed`: the k-th to leave in this round stands at place 2k − 1 (first one skipped) or 2k − 2 (first one removed), counted from 0. Return `first + gap · place`.
4. Otherwise: subtract `removed` from k. If the first one was removed, add `gap` to `first`. If `size` is odd, turn `skip` around. Subtract `removed` from `size`, double the gap, and go to step 2.

#### Why it is correct

**Invariant:** at the start of each round, the children who are still here are `first`, `first + gap`, …, `size` of them, and `skip` says whether the first one is skipped.

- In one round, every second place leaves: 1, 3, 5, … if the first one is skipped, otherwise 0, 2, 4, …. That gives the two formulas in step 3 and the two counts in step 2.
- The others have places 0, 2, 4, … or 1, 3, 5, …. Their gap is doubled, and the first of them is `first` or `first + gap`.
- The turns alternate. After an even number of turns, the next round begins like this one, and after an odd number the other way.
- **It ends:** with one child, either the flag is false and it leaves, or the flag is true. Then nobody leaves in this round, the flag turns, and the child leaves in the next one.

**Can `gap` get too large?** While two or more children are here, `first + gap` is one of them, so `gap` is a power of two below 10^9: at most 2^29. With one child left it can still double twice, to 2^31, which is too large for an `int`. But then `place` is 0, so the gap does not matter. The largest gap I saw in 30 million random questions was 2^30, which fits.

#### Dry run

`7 6`. States printed by the code.

| Round | k | first | gap | size | skip | removed | What happens |
|---|---|---|---|---|---|---|---|
| 1 | 6 | 1 | 1 | 7 | true | 3 | 6 > 3: go on. Odd size, so the flag turns |
| 2 | 3 | 1 | 2 | 4 | false | 2 | 3 > 2: go on. Child 1 left, so `first` becomes 3 |
| 3 | 1 | 3 | 4 | 2 | false | 1 | 1 ≤ 1: place 2 · 1 − 2 = 0, child 3 + 4 · 0 |

Prints `3`.

#### Java code

```java title="Approach 4: keep the start and the gap of the circle"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int q = Integer.parseInt(in.readLine().trim());
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            StringTokenizer st = new StringTokenizer(in.readLine());
            int n = Integer.parseInt(st.nextToken()), k = Integer.parseInt(st.nextToken());
            out.append(kthRemoved(n, k)).append('\n');
        }
        System.out.print(out);
    }

    /** The children still here are always first, first + gap, first + 2 * gap, ... ("size" of them). */
    static int kthRemoved(int n, int k) {
        int first = 1, gap = 1, size = n;
        boolean skip = true;                     // is "first" skipped in this round?
        while (true) {
            int removed = skip ? size / 2 : (size + 1) / 2;
            if (k <= removed) {
                int place = skip ? 2 * k - 1 : 2 * k - 2;    // from 0, in this round's circle
                return first + gap * place;      // one of the numbers 1..n
            }
            k -= removed;
            if (!skip) first += gap;             // "first" was removed, its neighbour stays
            if (size % 2 == 1) skip = !skip;     // the last child's turn decides who comes next
            size -= removed;
            gap *= 2;
        }
    }
}
```

#### Time complexity

**O(log n)** per question: one pass of the loop per round, with a fixed number of steps. For n = 10^9 and k = n it is 31 rounds, as many as the calls of Approach 3. A lucky k ends earlier, in both versions.

#### Space complexity

**O(1)** per question: five variables, no recursion.

## 5. Comparison table

n and k belong to one question, q is the number of questions. The times are for one question.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Play the game | O(n) | O(n) | O(n), over the memory limit for large n |
| 2. Back by one removal | O(k) | O(n), for k = n; about 4 s for one question | O(1) |
| 3. Halve the circle | O(1) if k ≤ n/2, otherwise up to O(log n) | O(log n), 31 calls | O(log n) for the calls |
| 4. Start and gap | O(1) if k ≤ n/2, otherwise up to O(log n) | O(log n), 31 rounds | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Play the game | Right by definition | Neither time nor memory fit | To test the other programs |
| 2. Back by one removal | Very short; works for other step lengths, too | A loop of length k | When k is small, or n up to about 10^8 with one question |
| 3. Halve the circle | Short, and the proof follows the code | The case of odd n needs care | The answer to give |
| 4. Start and gap | No recursion; the state can be read as a picture | More variables that must change in the right order | When recursion is unwanted, or to describe the circle in some round |

## 6. Which solution to give, and when to stop optimizing

**The solution I recommend:** Approach 3. It has five lines of logic, and every line is one sentence of the proof. That makes it easy to explain, and easy to repair if a test fails.

**Is it optimal?** Every question has to be read and answered, so about q steps are needed. O(q log n) is a factor of about 30 above that. For the last child, k = n, there is a formula without a loop (section 10). I know no such formula for all k, and 31 short steps leave nothing to gain here.

**When another is better in practice:** Approach 4 needs no call stack. With 31 levels that is a matter of taste. For another step length, such as "skip two, remove one", Approach 2 still works after changing one number, while the halving has to be derived again.

**Where to stop:** at Approach 3. Do not try to combine or sort the questions. They are cheap on their own.

## 7. Interview script: code it and test it

### What I say while coding

> "First the end of the recursion: n = 1. Without it, `1 1` would ask for `1 1` again, because half of 1 is 0."

> "`n / 2` rounds down, and that's what I want: 7 children lose 3 in the first round. The rest is `n - removed`, so I don't have to think about rounding up."

> "Now the translation. I write the small table for 7 and 8 as a comment before I write the formula."

> "`int` is enough: 2x is at most n + 1. I say that out loud, because doubling near 10^9 looks dangerous."

> "Input: 10^5 lines, so a `BufferedReader`. Output: one `StringBuilder`."

### Testing out loud

**`7 6` (normal case):** traced in section 4. Prints `3`.

**`1337 1313` from the example:** n goes 1337, 669, 335, 168, 84, 42, and k goes 1313, 645, 311, 144, 60, 18. In the circle of 42, 18 ≤ 21, so the answer there is 36.

| Back in n | even or odd | x | Returns |
|---|---|---|---|
| 84 | even | 36 | 71 |
| 168 | even | 71 | 141 |
| 335 | odd | 141 | 279 |
| 669 | odd | 279 | 555 |
| 1337 | odd | 555 | 1107 |

Prints `1107`.

**`1 1`:** the first line returns `1`.

**`2 2`:** `removed` = 1, and 2 > 1. The call for one child returns 1. n is even: 2 · 1 − 1 = `1`.

**`8 4`, the last child of the first round:** `removed` = 4 and k = 4, so 2 · 4 = `8`.

**`8 5`, the first child of the second round, even n:** the call for n = 4, k = 1 returns 2. Then 2 · 2 − 1 = `3`. Child 1 was skipped, 3 leaves.

**`7 4`, the same for odd n:** `removed` = 3, and the call for n = 4, k = 1 returns 2. Then 2 · 2 − 3 = `1`. Child 7 was skipped, 1 leaves.

**`7 7`, child n itself:** the calls are (7, 7), (4, 4), (2, 2), (1, 1). They return 1, 1, 1, and in n = 7 we have x = 1 and odd n, so the answer is `7`.

**`8 8`, a power of two:** (8, 8), (4, 4), (2, 2), (1, 1), and all n above 1 are even. 2 · 1 − 1 = 1 on every level, so the answer is `1`.

**`1000000000 1000000000`:** 31 calls. The answer is `926258177`. The slow loop of Approach 2 gives the same number, and so does the formula for the last child: 2 · (10^9 − 2^29) + 1.

**Official tests:** the CSES data stored with this site contains no test file for this problem, so I could not run any. Instead, I compared all four programs with a simulation for every n up to 300 and every k. The fast ones were also compared with Approach 2 on large n, and with the formula on 100,000 last children.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Limits, own n for each question, k counts from 1 |
| Rule out the simulation | 3 min | 10^9 children do not fit, 10^5 questions |
| First round | 4 min | 2k for k ≤ n/2, and who is left |
| Renumbering | 12 min | Two small tables, n = 8 and n = 7, and the two formulas |
| Code | 5 min | About ten lines plus input |
| Test | 8 min | `7 6`, `7 4`, `7 7`, `1 1`, `2 2` |
| Follow-ups | 10 min | Last child, the inverse question, longer steps |

The renumbering decides the interview. Do not guess the formula from memory. Write the circle for n = 7 after the first round, with the child who is skipped next in front, and read the formula from the table. If you are stuck there, solve only even n first, and say so. The odd case then differs by one shifted place.

## 9. Interviewer challenges

### About the idea

#### For odd n you start the new circle at child n. But n was already skipped. Isn't it skipped twice?

**What they are testing:** the one step in the proof that is easy to wave through.

**How to reason:** write the sequence of turns without any line between the rounds, and then draw the line in two places.

**What I say:** "For n = 7 the turns are: skip 1, remove 2, skip 3, remove 4, skip 5, remove 6, skip 7, remove 1. There is one skip of 7. I can draw the line between the rounds after it or before it. The method needs a game that begins with a skip, so I draw it before 'skip 7'. Then the first round has six turns, and the new game starts with 7. No turn is added."

**Nuance:** you can draw the line after "remove 1" instead. Then odd rounds remove one child more, the circle starts at 3, and the formula becomes 2x + 1. Both ways are right, but the two must not be mixed.

#### Why don't you sort the questions by n and answer them all in one game?

**What they are testing:** whether a standard trick is used without checking that it applies.

**How to reason:** ask what a game with 7 children tells you about a game with 8.

**What I say:** "Sorting helps if the state for one question can be extended to the next. Here the orders for 7 and 8 children differ after the first round: 2 4 6 1 5 3 7 and 2 4 6 8 3 7 5 1. So one game answers only questions with the same n. And even one game with 10^9 children is too slow."

**Nuance:** with many questions for one n up to about 10^6, computing the whole order once and looking up the answers would be a good solution.

### About the code

#### Is the recursion safe? What if it is too deep?

**What they are testing:** whether you can state the depth, not only "it's logarithmic".

**How to reason:** follow n from call to call.

**What I say:** "Each call goes from n to n/2, rounded up. From 10^9, that reaches 1 after 30 halvings, because 10^9 is less than 2^30. So at most 31 calls wait at the same time. A Java stack holds thousands of such small calls. If I didn't want any recursion, I'd describe each round by its first child and its gap."

**Nuance:** the end of the recursion matters more than the depth. Without `n == 1`, the call (1, 1) repeats itself until the stack is full.

#### You double numbers near 10^9. Prove that nothing overflows.

**What they are testing:** care with limits, without using `long` everywhere out of fear.

**How to reason:** find the largest value of each product.

**What I say:** "There are two doublings. 2k happens only if k ≤ n/2, so it's at most n. 2x happens with x ≤ (n + 1)/2, because x is a number in the smaller circle. So 2x is at most n + 1, about 10^9. An `int` holds up to about 2.1 · 10^9."

**Nuance:** if the limit were 2 · 10^9, 2x would still fit. For n up to 10^18, change all types to `long`: nothing else changes, and there are 61 calls.

## 10. Follow-up questions the interviewer might ask

**"Only the last child, k = n."**
There is a formula: let p be the largest power of two with p ≤ n. The last child is 2 · (n − p) + 1. After n − p removals, p children are left, and child 2 · (n − p) + 1 is skipped next. In a circle whose size is a power of two, every round is even and starts with the same child, so this child is last. O(1) with `Integer.highestOneBit(n)`.

**"The other way around: when does child c leave?"**
Turn each case around. If c is even, it is number c / 2. Otherwise it leaves later: n/2 (rounded down) plus the answer for its new number in the smaller circle. The new number is (c + 1) / 2 for even n. For odd n it is 1 if c = n, otherwise (c + 3) / 2. For n = 1 the answer is 1. O(log n).

**"Two children are skipped each time."**
Approach 2 works at once: the child at place 2 leaves, modulo the size at the start, and each step back adds 3. That is O(k). A round now removes a third of the children, so rounds still give O(log n), but there are three ways in which a round can end.

**"Print the whole order for one n."**
Calling the method n times costs O(n log n). Playing the game with a queue costs O(n). See [[cses-josephus-problem-i|Josephus Problem I]].

**"The number of skipped children is an input, up to 10^9, and I need the whole order."**
Then a round has no simple form. Find each child by its position with a tree of counts, O(n log n) for n up to about 10^6. See [[cses-josephus-problem-ii|Josephus Problem II]].

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Letting every round start at child 1.** With 2x − 1 also for odd n, `7 4` gives 3 instead of 1, and `1337 1313` gives 1121 instead of 1107 (verified). `7 1`, `7 3` and `2 2` are still right.
- **Giving new numbers from left to right.** For odd n the circle of the next round starts at the last child, not at the smallest.
- **Looking for a pattern in the finished answers.** The answers jump around. The rule is in the round, not in the list.

### Implementation mistakes

> [!MISTAKE] Forgetting that x = 1 means child n
> Without the special case, 2x − 3 is −1 for x = 1. `7 7` then prints `-1` (verified). The official example does not show it: all four answers are still right.

- **No end for n = 1.** `1 1` and the example `2 2` end with a `StackOverflowError` (verified).
- **Rounding up the number of removed children.** With `(n + 1) / 2`, `7 4` gives 8, a child who does not exist (verified).
- **Not reducing k in the recursive call.** With `k` instead of `k - removed`, `7 6` gives 7 instead of 3 (verified).
- **In Approach 2, starting with place 1 in a circle of one child.** `7 7` gives 3 instead of 7 (verified).
- **In Approach 4, never turning the flag.** `7 6` gives 5 instead of 3, and `1 1` never ends (verified).
- **In Approach 4, turning the flag after `size` was changed.** Then the wrong number is tested for being odd: `7 4` gives 3 instead of 1 (verified).

## 12. Pattern recognition

**The pattern:** one round of a process leaves a smaller copy of the same process. Answer the question directly if it falls into this round. Otherwise renumber, ask the smaller copy, and translate the answer back.

**Signals in the problem statement:**

- n is far too large to simulate, but the process is very regular.
- Each round removes a fixed share of the elements.
- The question asks for one element, not for the whole result.

**Related problems in this list:**

- [[cses-josephus-problem-i|Josephus Problem I]]: the same game for one n up to 2 · 10^5, played completely.
- [[cses-josephus-problem-ii|Josephus Problem II]]: any number of skipped children, where counts in a tree replace the formula.
- [[cses-digit-queries|Digit Queries]]: many questions about a huge sequence, answered by jumping over whole blocks.
- [[nc-pow-x-n|Pow(x, n)]]: halving n in every call, with a special case for odd n.
- [[cses-tower-of-hanoi|Tower of Hanoi]]: trusting the recursive call for the smaller puzzle.

**Takeaway:** if you can't simulate the process, simulate its rounds. And when you renumber, start with the element whose turn is next.

## 13. 60-second revision card

**Key insight:** the first round removes 2, 4, 6, …. The rest is the same game with about half of the children, if they are numbered from the one who is skipped next.

**Invariant:** `kthRemoved(n, k)` is the k-th child to leave a circle 1..n in which child 1 is skipped first. New number x stands for 2x − 1 (n even), or for 2x − 3 with x = 1 standing for n (n odd).

**Complexity:** O(log n) time per question, at most 31 calls for n = 10^9. O(log n) space for the calls.

**Code skeleton:**

```java title="Josephus Queries, halving"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringBuilder out = new StringBuilder();
        for (int q = Integer.parseInt(in.readLine().trim()); q > 0; q--) {
            String[] line = in.readLine().trim().split(" ");
            out.append(kthRemoved(Integer.parseInt(line[0]), Integer.parseInt(line[1]))).append('\n');
        }
        System.out.print(out);
    }

    static int kthRemoved(int n, int k) {
        if (n == 1) return 1;
        int removed = n / 2;
        if (k <= removed) return 2 * k;
        int x = kthRemoved(n - removed, k - removed);
        if (n % 2 == 0) return 2 * x - 1;
        return x == 1 ? n : 2 * x - 3;
    }
}
```

**Main traps:**

- Odd n: the next round starts at child n.
- x = 1 is a special case for odd n.
- The end of the recursion at n = 1.
- `removed` is n / 2 rounded down.

**What to say in one breath:** "The first round removes the even numbers, so for k up to n/2 the answer is 2k. The others play the same game again. I number them from the one who is skipped next, child 1 for even n and child n for odd n, ask recursively, and translate back with 2x − 1 or 2x − 3. n halves in every call, so 31 calls are enough for a billion children."
