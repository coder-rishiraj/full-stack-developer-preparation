---
problemId: cses-replace-with-difference
title: Replace with Difference
source: cses
sourceUrl: https://cses.fi/problemset/task/3159
difficulty: hard
patterns: [additional, construction, subset-sum, bitset, invariant]
relatedLessons: [a11-knapsack, a11-1d-dp, a13-bitmasking, a10-local-vs-global, a5-stack]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You have n positive numbers. In one operation, you take two of them, a and b, out of the array, and put |a − b| in. That is the larger one minus the smaller one. After n − 1 operations, one number is left. Find operations so that this last number is 0. Print the two chosen numbers of each operation. If it can't be done, print only `-1`.

**Example 1** (the CSES example)

```text
Input             Output
5                 4 1
2 7 4 12 1        3 12
                  7 9
                  2 2
```

The array changes from 2 7 4 12 1 to 2 7 12 3, then to 2 7 9, then to 2 2, and then to 0. CSES shows another valid list.

**Example 2** (an extra example)

```text
Input             Output
5                 3 2
3 3 2 2 2         1 2
                  3 1
                  2 2
```

It's tempting to start with 3 3 and 2 2, since that gives zeros. But then 2, 0 and 0 are left, and they can only give 2.

**What the problem statement guarantees**

- 2 ≤ n ≤ 1000.
- 1 ≤ x_i ≤ 1000.
- Any valid list of operations is accepted.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The operations look like a game with endless possibilities. The way out is to ask what the last number can be, not how to play.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Take three numbers a, b, c. Write the final number as a formula, for each order of the operations.
3. Find an input with an even sum that has no solution.
4. When you have a condition for "possible", find a way to choose the operations.
5. Compute the largest possible sum of all numbers. What fits into memory?

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> |a − b| is either a − b or b − a. Replace the numbers by such expressions, step by step. At the end, the last number is an expression with all original numbers. What can you say about the signs in front of them?

> [!HINT] Hint 2: the kind of tool you need
> The last number is a sum of all numbers with plus and minus signs. If it is 0, the numbers with plus and the numbers with minus have the same sum. So split the numbers into two groups with equal sums. That is a subset sum problem with a target of at most 500,000. Remember for each sum how you reached it.

> [!HINT] Hint 3: almost the whole plan
> If the total is odd, or half of it can't be reached, print -1. Otherwise rebuild the group with half of the total. Now take one number from each group, print them, and put the difference back into the group of the larger one. Both sums go down by the smaller number, so they stay equal. Repeat until one group is empty. To be fast, store the reachable sums as bits in `long` values, and handle 64 sums at once.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 works, where the first idea leads to a 2
- [ ] `2 2 2` and `1 1 4` give -1, although their sums are even
- [ ] `5 5 5 5` gives exactly 3 operations, one of them with a 0
- [ ] I print exactly n − 1 lines
- [ ] I can say how many steps and how many bytes I need for 1000 numbers of 1000

## 3. Interview script: understand the problem (≈4 min)

**Me:** I must do exactly n − 1 operations, so one number is left. The new number |a − b| goes back and can be used again?

**Interviewer:** Yes.

**Me:** Can numbers become 0 in between?

**Interviewer:** Yes, if a and b are equal. A 0 is a normal number. You still have to use it.

**Me:** Then let me try the obvious plan: always take the two largest numbers. For Example 2:

```text
3 3 2 2 2   take 3 3   ->  2 2 2 0
2 2 2 0     take 2 2   ->  2 0 0
2 0 0       take 2 0   ->  2 0
2 0         take 2 0   ->  2        not 0
```

**Me:** That fails. But the sum of both 3s is 6, and that's also the sum of the three 2s. So let me cancel them against each other:

```text
3 3 | 2 2 2    3 - 2 = 1, stays on the left     1 3 | 2 2
1 3 | 2 2      2 - 1 = 1, stays on the right      3 | 1 2
3   | 1 2      3 - 1 = 2, stays on the left       2 | 2
2   | 2        2 - 2 = 0
```

**Me:** After each operation, both sides have the same sum. I think that's the key.

**Interviewer:** Is it also necessary that two such sides exist?

**Me:** I'll prove that. Each |a − b| only puts signs in front of the numbers.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 1000, x_i ≤ 1000 | The total is at most 10^6, so half of it is at most 500,000. A table over sums is possible. |
| Values are small, n is not | Trying all 2^1000 splits is impossible, but there are only 500,001 different sums to care about. |
| n − 1 operations must be printed | I need the actual split, not only yes or no. |
| Memory limit 512 MB | A table with 1000 · 500,001 `boolean` values would be 500 MB. That's too close to the limit. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| New numbers can be used again | The output may contain numbers that aren't in the input. |
| A 0 counts as a number | It must be used up by another operation, for example with q: the result is q. |
| Any valid list is fine | I can choose the split and the order. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The order of a and b in a line doesn't matter | The operation is symmetric. |
| The sum fits into an `int` | At most 10^6. |

### Edge cases I will keep in mind

- n = 2 with equal numbers, and with different ones.
- An odd total: `3 4`.
- An even total without a solution: `1 3`, `1 1 4`, `2 2 2`.
- Zeros in between: `5 5 5 5`.
- One number against all others: `6 1 2 3`.
- 1000 numbers with the value 1000: the largest total.
- Many large numbers without a solution: the longest run.

## 4. Think out loud: from first idea to best solution

> "Trying all operations is hopeless, but it helps me to check ideas. The better question is what the last number looks like. It's a sum with signs. So I look for two groups with the same sum, and that's a known problem. Then I need a safe way to turn the groups into operations. Finally I make the search for the groups fast enough."

### Approach 1: Try all operations (too slow)

#### What I say out loud

> "In each step I choose any two numbers, replace them, and go on with the shorter list. If one number is left and it is 0, I have a solution. Otherwise I go back and try another pair."

#### Intuition

This is backtracking over the rules of the game. The program needs no insight at all, so I can trust its answers for small inputs.

#### Algorithm

1. If one number is left, check if it's 0.
2. For each pair of numbers: remove both, add the difference, and solve the rest in the same way.
3. If the rest works, stop. If not, undo the step and take the next pair.

#### Why it is correct

It follows the rules directly, and it tries every possible operation in every situation. So it finds a solution if there is one.

#### Dry run

Example 2, `3 3 2 2 2`. The program first takes the pair 3 3 and tries everything below it. Some of its calls:

| Operations so far | Numbers | What happens |
|---|---|---|
| none | 3 3 2 2 2 | take 3 3 |
| 3 3 | 2 2 2 0 | take 2 2 |
| 3 3, 2 2 | 2 0 0 | take 2 0 |
| 3 3, 2 2, 2 0 | 0 2 | take 0 2 |
| 3 3, 2 2, 2 0, 0 2 | 2 | not 0: go back |
| … | … | all 18 complete games that start with 3 3 end with 2 |
| 3 2 | 3 2 2 1 | take 3 2 |
| 3 2, 3 2 | 2 1 1 | take 2 1 |
| 3 2, 3 2, 2 1 | 1 1 | take 1 1 |
| 3 2, 3 2, 2 1, 1 1 | 0 | success |

There were 48 calls. The output is `3 2`, `3 2`, `2 1`, `1 1`.

#### Java code

```java title="Approach 1: try all operations (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval;
        List<Integer> numbers = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            in.nextToken();
            numbers.add((int) in.nval);
        }
        List<String> steps = new ArrayList<>();
        if (!play(numbers, steps)) System.out.println(-1);
        else System.out.println(String.join("\n", steps));
    }

    /** Tries every pair as the next operation. */
    static boolean play(List<Integer> numbers, List<String> steps) {
        if (numbers.size() == 1) return numbers.get(0) == 0;
        for (int i = 0; i < numbers.size(); i++) {
            for (int j = i + 1; j < numbers.size(); j++) {
                int a = numbers.get(i), b = numbers.get(j);
                List<Integer> next = new ArrayList<>(numbers);
                next.remove(j);                             // j first, so that i is still right
                next.remove(i);
                next.add(Math.abs(a - b));
                steps.add(a + " " + b);
                if (play(next, steps)) return true;
                steps.remove(steps.size() - 1);
            }
        }
        return false;
    }
}
```

#### Time complexity

With k numbers there are k(k − 1)/2 pairs. So the number of complete games is **n! · (n − 1)! / 2^(n − 1)**. For n = 8 that's 1,587,600, and I counted 3,802,037 calls for the unsolvable input `1 1 1 1 1 1 1 9`. For n = 7 it was 135,787. A list with 1000 numbers is out of reach.

#### Space complexity

**O(n²)**: up to n lists are alive at the same time, with n, n − 1, n − 2, … numbers.

#### The bridge to the next approach

> "The program treats every order as a new game, but the last number is often the same. All 18 games that start with 3 3 ended with 2. So what decides the last number? Each |a − b| is a − b or b − a. If I write out the last number, it's all original numbers with plus or minus signs. Then I only have to choose signs."

### Approach 2: Choose two groups with equal sums by trying all splits (too slow in the worst case)

#### What I say out loud

> "If the last number is 0, the numbers with a plus and the numbers with a minus have the same sum. So first I search for a group with exactly half of the total. For each number I try both: in the group, or not. If I find one, I can always play the game to 0."

#### Intuition

**From operations to signs.** For Example 1, follow the last number back:

```text
0 = 2 - 2
  = 2 - (9 - 7)
  = 2 - ((12 - 3) - 7)
  = 2 - ((12 - (4 - 1)) - 7)
  = 2 - 12 + 4 - 1 + 7

plus:   2 + 4 + 7 = 13          minus:  12 + 1 = 13
```

**From groups to operations.** Let the groups be A and B, with the same sum. Take p from A and q from B:

```mermaid title="One step: the sums of both groups go down by the same amount"
flowchart TD
    S["A and B have the same sum"] --> T["take p from A and q from B"]
    T --> C{"p at least q?"}
    C -->|"yes"| D["put p - q into A"]
    C -->|"no"| E["put q - p into B"]
    D --> F["both sums are smaller by q"]
    E --> G["both sums are smaller by p"]
    F --> H["still the same sum, one number less"]
    G --> H
```

Notice the first case: A loses p and gets p − q back, so its sum falls by q. B loses q. The other case is the same with changed roles.

#### Algorithm

1. If the total is odd, print -1.
2. `split`: go through the numbers. Take the number into group A, or leave it out. Stop if the sum is half of the total.
3. If no split exists, print -1.
4. `pairUp`: put both groups on stacks. While B isn't empty, take the top of each, print both, and push the difference onto the stack of the larger one. If they are equal, push the 0 onto A.

#### Why it is correct

**The condition is necessary.** At every moment, each number in the array is a sum of some original numbers with signs, and each original number is used in exactly one of them. At the start that's true. If a and b have this form, then a − b and b − a have it too. At the end, there is one number, so it uses all original numbers. If it's 0, the plus group and the minus group have equal sums, and each of them is half of the total.

**The condition is sufficient.** `pairUp` keeps both sums equal, as shown above. Now the details:

- *B never holds a 0.* The original numbers are positive, and q − p is pushed onto B only if it's positive.
- *A is never empty when B isn't.* B has a positive sum then, and A has the same sum.
- *It ends.* Each step removes two numbers and adds one.
- *Exactly one 0 is left.* When B is empty, its sum is 0, so A's sum is 0 too, and A holds only zeros. A 0 gets onto A only if p = q, and it lies on top. If B isn't empty, the next step takes this 0 away again: 0 and q give q, which goes to B. So A never has two zeros.
- *The number of lines.* The count goes from n to 1 with one less per step. That's n − 1 operations.

I also compared the rule "half of the total can be reached" with Approach 1's search over all games, for all inputs with up to 4 numbers from 1 to 5. They agree.

#### Dry run

Example 2. The total is 12, half of it is 6. `split` takes 3, then 3, and needs 0: done after 3 calls. The tops of the stacks are written first.

| Step | Operation | Difference goes to | Group A | Group B | Both sums |
|---|---|---|---|---|---|
| start | | | 3 3 | 2 2 2 | 6 |
| 1 | 3 2 | A gets 1 | 1 3 | 2 2 | 4 |
| 2 | 1 2 | B gets 1 | 3 | 1 2 | 3 |
| 3 | 3 1 | A gets 2 | 2 | 2 | 2 |
| 4 | 2 2 | A gets 0 | 0 | empty | 0 |

#### Java code

```java title="Approach 2: try all splits (only for small n in the worst case)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, total = 0;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            total += x[i];
        }
        boolean[] left = new boolean[n];
        if (total % 2 != 0 || !split(x, 0, total / 2, left)) System.out.println(-1);
        else System.out.print(pairUp(x, left));
    }

    /** Can some of the numbers from i on have the sum need? Marks them in left. */
    static boolean split(int[] x, int i, int need, boolean[] left) {
        if (need == 0) return true;
        if (i == x.length || need < 0) return false;
        left[i] = true;
        if (split(x, i + 1, need - x[i], left)) return true;
        left[i] = false;
        return split(x, i + 1, need, left);
    }

    /** Takes one number of each group again and again, and gives the difference to the group of the larger one. */
    static String pairUp(int[] x, boolean[] left) {
        ArrayDeque<Integer> a = new ArrayDeque<>(), b = new ArrayDeque<>();
        for (int i = 0; i < x.length; i++) (left[i] ? a : b).push(x[i]);
        StringBuilder out = new StringBuilder();
        while (!b.isEmpty()) {                              // then a isn't empty either: the sums are equal
            int p = a.pop(), q = b.pop();
            out.append(p).append(' ').append(q).append('\n');
            if (p >= q) a.push(p - q);                      // a 0 goes to group a as well
            else b.push(q - p);
        }
        return out.toString();
    }
}
```

#### Time complexity

**O(2^n)** in the worst case for `split`, and O(n) for `pairUp`. If a solution is easy to find, `split` is fast even for large n. The bad inputs have an even total and no solution. For 25 numbers with the value 2, I counted 43,955,031 calls, and for 27 numbers 174,334,327.

#### Space complexity

**O(n)** for the groups and for the recursion, which is up to n + 1 calls deep.

#### The bridge to the next approach

> "With 25 equal numbers, the search asks the same question millions of times: can the numbers from i on give the sum `need`? There are only n · 500,000 different questions, because the sums are small. So I should store for each sum whether it can be reached. And since I need the group itself, I also store how."

### Approach 3: Table over all sums

#### What I say out loud

> "I go through the numbers one by one, and keep track of all sums that can be made. For each sum, I store the number with which it was first reached. When half of the total is reached, I walk back: this number, then the sum without it, and so on."

#### Intuition

This is the **subset sum** problem, a form of the 0/1 knapsack ([[a11-knapsack|Knapsack]]). A sum s is possible with the new number v if s was possible before, or if s − v was.

A full table "number × sum" isn't necessary. One array is enough:

```text
last[s] = i     s was first reached when number i was added,
                so s - x[i] was reached with numbers before i

Example 2: 3 3 2 2 2, half = 6

sum           0   1   2   3   4   5   6
after 3       ok  -   -   1   -   -   -
after 3 3     ok  -   -   1   -   -   2       6 is reached: stop

walk back:  6 -> number 2 (value 3) -> 3 -> number 1 (value 3) -> 0
```

Notice that an entry is never changed after it was set. That is what makes the walk back safe: the numbers on the way have smaller and smaller indices, so no number is used twice.

#### Algorithm

1. If the total is odd, print -1.
2. For each number v with index i: for s from the largest useful sum down to v, if s isn't reached yet and s − v is, set `last[s] = i`.
3. Stop as soon as half of the total is reached.
4. Walk back from half: mark the number `last[s]`, and go on with s minus its value, until s is 0.
5. Call `pairUp` as in Approach 2.

#### Why it is correct

After number i, exactly those sums are marked that can be made from the first i numbers. This holds by induction: a new sum must use number i, and the rest s − v must be possible with the numbers before.

**Why downwards?** When s is handled, `last[s - v]` must still be the state without number i. Since s − v is smaller than s, it's visited later. Upwards, a sum that was marked with v in this round could be used again with the same v.

#### Dry run

Example 1, `2 7 4 12 1`. The total is 26, half is 13.

| Number | Largest useful sum | New sums | Marked with |
|---|---|---|---|
| 2 (i = 1) | 2 | 2 | 1 |
| 7 (i = 2) | 9 | 7, 9 | 2 |
| 4 (i = 3) | 13 | 4, 6, 11, 13 | 3 |

13 is reached, so the numbers 12 and 1 are not looked at. Walk back: 13 was reached with number 3 (value 4), then 9 with number 2 (value 7), then 2 with number 1 (value 2). Group A is 2, 7, 4, and group B is 12, 1.

Then `pairUp`, with the tops of the stacks written first:

| Operation | Group A | Group B |
|---|---|---|
| start | 4 7 2 | 1 12 |
| 4 1 | 3 7 2 | 12 |
| 3 12 | 7 2 | 9 |
| 7 9 | 2 | 2 |
| 2 2 | 0 | empty |

#### Java code

```java title="Approach 3: table over all sums"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, total = 0;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            total += x[i];
        }
        boolean[] left = total % 2 == 0 ? half(x, total / 2) : null;
        System.out.print(left == null ? "-1\n" : pairUp(x, left));
    }

    /** Marks numbers with the sum half, or returns null if there are none. */
    static boolean[] half(int[] x, int half) {
        int[] last = new int[half + 1];                     // last[s] = i: s was first reached with x[i - 1] as last number
        int highest = 0;                                    // the largest sum that is possible so far
        for (int i = 1; i <= x.length && last[half] == 0; i++) {
            int v = x[i - 1];
            highest = Math.min(half, highest + v);
            for (int s = highest; s >= v; s--) {            // downwards, so that x[i - 1] is used only once
                if (last[s] == 0 && (s == v || last[s - v] != 0)) last[s] = i;
            }
        }
        if (last[half] == 0) return null;
        boolean[] left = new boolean[x.length];
        for (int s = half; s > 0; s -= x[last[s] - 1]) left[last[s] - 1] = true;
        return left;
    }

    /** Takes one number of each group again and again, and gives the difference to the group of the larger one. */
    static String pairUp(int[] x, boolean[] left) {
        ArrayDeque<Integer> a = new ArrayDeque<>(), b = new ArrayDeque<>();
        for (int i = 0; i < x.length; i++) (left[i] ? a : b).push(x[i]);
        StringBuilder out = new StringBuilder();
        while (!b.isEmpty()) {                              // then a isn't empty either: the sums are equal
            int p = a.pop(), q = b.pop();
            out.append(p).append(' ').append(q).append('\n');
            if (p >= q) a.push(p - q);                      // a 0 goes to group a as well
            else b.push(q - p);
        }
        return out.toString();
    }
}
```

In this program the numbers are counted from 1 inside `last`, because 0 means "not reached".

#### Time complexity

**O(n · T)**, where T is half of the total, at most 500,000. The worst inputs have no solution, for example 999 numbers with the value 1000. The total is even, but half of it is 499,500, which isn't a multiple of 1000. I counted 373,501,999 steps of the inner loop. By the rough rule of 10^8 simple steps per second, that's too close to the limit or above it. On my laptop this run took 0.37 seconds in total, because the loop is very simple. On a slower judge I wouldn't rely on it.

#### Space complexity

**O(T)** for `last`, about 2 MB, and O(n) for the groups.

#### The bridge to the next approach

> "Most of these steps find nothing new. Each sum becomes reachable only once, but I ask for it up to 1000 times. The question 'reached or not' is one bit. If I pack 64 sums into one `long`, then adding v to all sums is a shift of the bits, and I see at once which bits are new."

### Approach 4: 64 sums at once with a bitset (recommended)

#### What I say out loud

> "Bit s says that the sum s is possible. To add the number v, I shift all bits by v. The new sums are the bits that are in the shifted row but not in the old one. For each new bit, I store the current number. Each sum is new at most once, so this costs little. The shift handles 64 sums per step."

#### Intuition

Example 2, with the sum 0 on the right. I show the bits 0 to 6 only:

```text
sums             6 5 4 3 2 1 0
start            0 0 0 0 0 0 1

add 3   shifted  0 0 0 1 0 0 0      new: 3
        reached  0 0 0 1 0 0 1

add 3   shifted  1 0 0 1 0 0 0      new: 6 (3 was there already)
        reached  1 0 0 1 0 0 1

add 2   shifted  0 1 0 0 1 0 0      new: 2, 5
        reached  1 1 0 1 1 0 1

add 2   shifted  1 0 1 1 0 0       (cut off at 6)    new: 4
```

Notice that `shifted & ~reached` gives exactly the new sums.

The sums go up to 500,000, so the row needs an array of `long` values, 64 bits each. Shifting by v = 64 · words + bits means: move by whole entries, and then by the remaining bits. The bits that leave one entry must enter the next one.

```text
v = 70 = 64 * 1 + 6

reached[w] gets   reached[w - 1] << 6        the main part
             and  reached[w - 2] >>> 58      the 6 bits that were pushed out
```

#### Algorithm

1. If the total is odd, print -1. Set bit 0.
2. For each number x[i], go through the entries from the highest to the lowest:
   - compute the shifted entry from two old entries,
   - find the new bits, set them, and store `last[s] = i` for each of them.
3. If the bit for half of the total isn't set, print -1.
4. Walk back and call `pairUp`.

#### Why it is correct

It computes the same sums as Approach 3. The entries are changed from high to low, and each one reads only itself and lower entries. So it sees the state without the current number. The entry itself is read before it's changed.

Some sums above half are also stored, because the last entry has unused places. They do no harm: no walk back from half reaches a larger sum.

**The 30-second version for the interviewer:** "The last number is a sum of all numbers with signs, so 0 needs two groups with the same sum. The other way round, if I have two such groups, I cancel one number of each against the other. The difference stays in the group of the larger one, so the sums stay equal, and at the end one 0 is left. To find a group with half of the total, I use a subset sum with bits, and store for each sum the number that reached it first."

#### Dry run

Example 2, `3 3 2 2 2`, half = 6. One entry is enough. Only sums up to 6 are listed.

| i | x[i] | New sums up to 6 | Reached sums up to 6 |
|---|---|---|---|
| start | | | 0 |
| 0 | 3 | 3 | 0, 3 |
| 1 | 3 | 6 | 0, 3, 6 |
| 2 | 2 | 2, 5 | 0, 2, 3, 5, 6 |
| 3 | 2 | 4 | 0, 2, 3, 4, 5, 6 |
| 4 | 2 | none | 0, 2, 3, 4, 5, 6 |

Walk back: 6 was reached with number 1 (value 3), then 3 with number 0 (value 3). So A = {3, 3} and B = {2, 2, 2}. The operations are the ones from Approach 2: `3 2`, `1 2`, `3 1`, `2 2`.

#### Java code

```java title="Approach 4: 64 sums at once with a bitset"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayDeque;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        in.nextToken();
        int n = (int) in.nval, total = 0;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) {
            in.nextToken();
            x[i] = (int) in.nval;
            total += x[i];
        }
        boolean[] left = total % 2 == 0 ? half(x, total / 2) : null;
        System.out.print(left == null ? "-1\n" : pairUp(x, left));
    }

    /** Marks numbers with the sum half, or returns null if there are none. */
    static boolean[] half(int[] x, int half) {
        long[] reached = new long[half / 64 + 1];           // bit s: the sum s is possible
        int[] last = new int[64 * reached.length];          // last[s] = i: s was first reached with x[i] as last number
        reached[0] = 1;
        for (int i = 0; i < x.length; i++) {
            int words = x[i] / 64, bits = x[i] % 64;
            for (int w = reached.length - 1; w >= words; w--) {
                long moved = reached[w - words] << bits;    // the old sums plus x[i]
                if (bits > 0 && w > words) moved |= reached[w - words - 1] >>> (64 - bits);
                long fresh = moved & ~reached[w];
                reached[w] |= fresh;
                for (; fresh != 0; fresh &= fresh - 1) last[64 * w + Long.numberOfTrailingZeros(fresh)] = i;
            }
        }
        if ((reached[half / 64] >> half % 64 & 1) == 0) return null;
        boolean[] left = new boolean[x.length];
        for (int s = half; s > 0; s -= x[last[s]]) left[last[s]] = true;
        return left;
    }

    /** Takes one number of each group again and again, and gives the difference to the group of the larger one. */
    static String pairUp(int[] x, boolean[] left) {
        ArrayDeque<Integer> a = new ArrayDeque<>(), b = new ArrayDeque<>();
        for (int i = 0; i < x.length; i++) (left[i] ? a : b).push(x[i]);
        StringBuilder out = new StringBuilder();
        while (!b.isEmpty()) {                              // then a isn't empty either: the sums are equal
            int p = a.pop(), q = b.pop();
            out.append(p).append(' ').append(q).append('\n');
            if (p >= q) a.push(p - q);                      // a 0 goes to group a as well
            else b.push(q - p);
        }
        return out.toString();
    }
}
```

#### Time complexity

**O(n · T / 64 + T)**. For each number, the loop goes through at most T/64 + 1 entries, which is at most 7,813. Each sum is new once, so the loop over the new bits costs O(T) in total. For 999 numbers with the value 1000, I counted 7,782,210 passes of the entry loop. That's 48 times fewer than the steps of Approach 3.

#### Space complexity

**O(T)**: 2 MB for `last`, and about 63 KB for the bits.

## 5. Comparison table

n = number of values, T = half of the total (at most 500,000). No approach uses random choices or hashing.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. All operations | more than exponential | O(n² · n! · (n − 1)! / 2^(n − 1)) | O(n²) |
| 2. All splits | fast if a split is easy to find | O(2^n) | O(n) |
| 3. Table over sums | often stops early if there is a solution | O(n · T) | O(n + T) |
| 4. Bitset | O(n · T / 64 + T) | O(n · T / 64 + T) | O(n + T) |

The printed operations, n − 1 lines, are not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. All operations | Follows the rules, needs no proof | Not usable beyond 8 numbers | To test the rule with equal sums |
| 2. All splits | Short, no table, works for huge values | Exponential if there is no solution | If n is at most about 25 |
| 3. Table over sums | Easy to write and to explain | Up to 3.7 · 10^8 steps | If T is some ten thousand, or as a first version |
| 4. Bitset | About 48 times fewer steps, still finds the group | The shift over two entries needs care | The answer in an interview for these limits |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the proof with the two groups, then Approach 4. If the time is short, write Approach 3 and explain the bitset. The step from one to the other changes only the function `half`.

**Is it optimal?** Not in theory. Subset sum with small values has faster methods. But every correct program must read n numbers and print n − 1 operations, and 7.8 million steps are far below the limit. There's no reason to go further.

**When another one is better in practice:** if the numbers are large but few, such as 40 numbers up to 10^12, a table over sums is impossible. Then split the numbers into two halves, list the sums of each half, and match them.

**Where to stop:** after the bitset. You don't need one row of sums per number. With bits, 1000 rows would fit too, in about 62 MB. But the first number per sum is enough to walk back, and it's less to store.

## 7. Interview script: code it and test it

### What I say while coding

> "First the total. If it's odd, the answer is -1."

> "`half` returns the marks for group A, or null. Bit 0 is set at the start, since the empty group has the sum 0."

> "I split the shift into whole entries and bits. If the bits are 0, I must not add the part from the entry below. In Java, a shift by 64 is a shift by 0, so this would be wrong."

> "I go from the highest entry down, because the lower ones must still be old."

> "For the pairs I use two stacks. The difference goes to the side of the larger number, and a 0 goes to A. The loop runs while B isn't empty."

### Testing out loud

**A normal case, Example 1, `2 7 4 12 1`:** the groups are 2, 7, 4 and 12, 1, both with the sum 13. It prints `4 1`, `3 12`, `7 9`, `2 2`. Correct.

**Two equal numbers, `7 7`:** half is 7, group A is the first 7. It prints `7 7`. Correct.

**An odd total, `3 4`:** it prints `-1`. Correct.

**Even totals without a solution:** `1 3` needs 2, and only 1 can be reached. `1 1 4` needs 3, and only 1 and 2 can be reached. `2 2 2` needs 3, and only even sums are possible. It prints `-1` each time. Correct.

**Zeros in between, `5 5 5 5`:** both groups are 5 5. It prints `5 5`, then `0 5`, then `5 5`. The 0 was used in the second operation. That's 3 lines. Correct.

**One number against the others, `6 1 2 3`:** group A is 6. It prints `6 3`, `3 2`, `1 1`. Correct.

**The largest total, 1000 numbers with the value 1000:** half is 500,000, reached after 500 numbers. It prints 999 lines. Correct.

**The longest run, 999 numbers with the value 1000:** half is 499,500 and can't be reached. It prints `-1`. Correct.

**Official tests:** Approaches 3 and 4 pass all 12 CSES tests stored with this site. Approach 2 passes 11 of them, some with 1000 numbers, because a split is found quickly there or the total is odd. I stopped it after 6 seconds on the last one. Approach 1 can finish only four. The tests for this page play all printed operations.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Zeros count, n − 1 operations, reuse of new numbers |
| Failed first idea | 3 min | Two largest first, Example 2 |
| Signs and groups | 9 min | Both directions of the proof |
| Subset sum with memory of the choice | 7 min | One array, walk back, downwards |
| Bitset | 4 min | Shift, new bits |
| Code | 11 min | `half`, `pairUp` |
| Test | 5 min | Example 2, `5 5 5 5`, `1 1 4` |
| Challenges and reserve | 3 min | Memory, large values |

**Where the time should go:** into the proof of both directions. Subset sum is standard once you know that you need it.

**If you get stuck:**

1. Take three numbers and write down the last number as a formula. Look at the signs.
2. If you know the groups but not the operations, use coins: two people owe each other the same total. Pay the smaller amount, and keep the rest.
3. If the bitset doesn't work, go back to the simple loop over all sums. It's correct, and only 48 times slower.

## 9. Interviewer challenges

### About the proof

#### You found two groups. Why does your process never get stuck?

**What they are testing:** whether you thought about the moment when a group runs empty.

**How to reason:** compare the two sums at that moment.

**What I say:** "Both groups always have the same sum. As long as B has a number, its sum is positive, because B never contains a 0. So A has a positive sum too, and it isn't empty. When B gets empty, A has the sum 0. It has exactly one number then, a single 0."

**Nuance:** "exactly one" depends on the stack. A 0 lies on top of A and is used in the next step. If I put the differences at the other end, several zeros can remain. For `1 1 2 2`, such a program prints only two operations instead of three. Then I'd have to add lines `0 0` until one number is left.

#### Isn't it enough to always take the two largest numbers?

**What they are testing:** whether you know the similar problem with another goal.

**How to reason:** look for a case where equal numbers should not be cancelled.

**What I say:** "No. For 3 3 2 2 2, this gives 2 at the end. The right split has both 3s on the same side, so they must not be combined with each other. The largest two are only a guess for the signs."

**Nuance:** [[nc-last-stone-weight|Last Stone Weight]] prescribes exactly this rule, so there it's right by definition. [[nc-last-stone-weight-ii|Last Stone Weight II]] lets you choose, and it needs a subset sum as well.

### About the table

#### You keep only one array. How can you be sure that the walk back uses no number twice?

**What they are testing:** the usual weak point of a compressed table.

**How to reason:** what do I know about the entry of s − x[i] at the time when s is marked with i?

**What I say:** "When s was marked with number i, the sum s − x[i] was already reached, with numbers before i. Its entry never changes later. So it has a smaller index than i. On the way back, the indices only go down."

**Nuance:** this works because I store the *first* number that reaches a sum. If I overwrote the entry each time, the way back could use the same number twice.

#### What if the values were up to 10^9 instead of 1000?

**What they are testing:** whether you know what your running time depends on.

**How to reason:** the table has one place per sum, not per number.

**What I say:** "Then a table over sums is impossible. The running time depends on the size of the numbers, not only on how many there are. For general large numbers, this is the partition problem, which is NP-hard. For up to about 40 numbers, I could split them into two halves and match about a million sums from each side."

**Nuance:** a time like O(n · T) is called pseudo-polynomial. It looks polynomial, but T grows exponentially with the number of digits.

## 10. Follow-up questions the interviewer might ask

**"Make the last number as small as possible, if 0 isn't possible."**
Let s be the largest reachable sum that is at most half of the total. No signed sum is closer to 0 than total − 2s, so nothing smaller is possible. Play the same process with these two groups until the smaller one is empty, and then combine what is left. There can't be two positive numbers left: their difference would lead to a result below total − 2s. O(n · T / 64 + T) time, O(n + T) space.

**"Only answer yes or no."**
Then a `BigInteger` is enough: `sums = sums.or(sums.shiftLeft(v))`, and test the bit for half of the total. O(n · T / 64) time and O(T / 64) space for each intermediate number.

**"You may also put a + b into the array instead of |a − b|."**
For the target 0, nothing changes. The last number is still a signed sum of all numbers, so equal groups are necessary. And they are enough, since the process with differences still works. Same time and space.

**"Many equal values, n up to 10^5, values up to 1000, total up to 10^6."**
There are only 1000 different values. Three equal numbers v can be replaced by one v and one 2v. This leaves at most two of each value, so the number of items is small, and the bitset stays fast. When walking back, split the combined numbers again.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Combining the two largest numbers.** For Example 2, 2 remains (verified). For Example 1, it happens to work (verified).
- **Believing that an even total is enough.** `1 1 4` and `2 2 2` have even totals and no solution.
- **Showing only one direction.** "Equal groups give 0" doesn't tell you that -1 is right when there are no equal groups.
- **Ignoring zeros.** They count as numbers, and they need an operation.

### Implementation mistakes

> [!MISTAKE] Dropping the 0 when both numbers are equal
> For `5 5 5 5`, the program then prints only `5 5` and `5 5` (verified). That's two operations instead of three. For Example 2, nothing is wrong, because the only 0 appears at the very end.

- **Giving the difference to the wrong group.** Always pushing onto A makes Example 1 stop after `4 1` and `3 12` (verified). The sums are no longer equal.
- **Going through the sums upwards.** For `4 1 1`, the single 1 is used three times to reach 3. The program believes in a split and ends with a `NoSuchElementException` (verified). The answer is -1.
- **Forgetting the case `bits == 0` in the shift.** For `64 64 128`, the shift by 64 − 0 moves nothing in Java, so 128 seems to be reached with a single 64. The program ends with a `NoSuchElementException` (verified).
- **Going through the entries upwards.** For `600 100 100`, the answer should be -1, but the program ends with the same exception (verified).
- **Leaving out the check for an odd total.** For `3 4`, half is rounded down to 3, and the program prints `3 4`, which leaves 1 (verified).
- **A table with one row per number as `boolean[][]`.** That can be 500 MB.

## 12. Pattern recognition

**The pattern:** a sequence of operations hides a simple choice. Write the final value as a formula, find the condition, then turn a solution of the condition back into operations.

**Signals in the problem statement:**

- Differences are taken again and again, and the order is free.
- The target is 0, so two sides must balance.
- The values are small (1000), and so is the total (10^6).
- Any valid list is accepted, and `-1` for impossible.

**Related problems in this list:**

- [[nc-last-stone-weight-ii|Last Stone Weight II]]: the same operation, but asks only for the smallest last number.
- [[nc-partition-equal-subset-sum|Partition Equal Subset Sum]]: the condition alone.
- [[cses-two-sets|Two Sets]]: equal groups of 1 to n, where a direct construction exists.
- [[cses-money-sums|Money Sums]]: all sums that can be made.
- [[cses-same-sum-subsets|Same Sum Subsets]]: two groups with equal sums, but not all numbers must be used.

**Takeaway:** absolute differences are hidden signs. Choose the signs first, and the order of the operations afterwards.

## 13. 60-second revision card

**Key insight:** 0 can be reached exactly if the numbers can be split into two groups with equal sums.

**Invariant:** in the process, both groups have the same sum, and B contains no 0.

**Complexity:** O(n · T / 64 + T) time and O(n + T) space, with T = half of the total, at most 500,000.

**Code skeleton:**

```java title="Replace with Difference: bitset and two stacks"
import java.util.ArrayDeque;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt(), total = 0;
        int[] x = new int[n];
        for (int i = 0; i < n; i++) total += x[i] = in.nextInt();
        int half = total / 2;
        long[] reached = new long[half / 64 + 1];
        int[] last = new int[64 * reached.length];
        reached[0] = 1;
        for (int i = 0; i < n; i++) {
            int words = x[i] / 64, bits = x[i] % 64;
            for (int w = reached.length - 1; w >= words; w--) {
                long moved = reached[w - words] << bits;
                if (bits > 0 && w > words) moved |= reached[w - words - 1] >>> (64 - bits);
                long fresh = moved & ~reached[w];
                reached[w] |= fresh;
                for (; fresh != 0; fresh &= fresh - 1) last[64 * w + Long.numberOfTrailingZeros(fresh)] = i;
            }
        }
        if (total % 2 != 0 || (reached[half / 64] >> half % 64 & 1) == 0) {
            System.out.println(-1);
            return;
        }
        boolean[] left = new boolean[n];
        for (int s = half; s > 0; s -= x[last[s]]) left[last[s]] = true;
        ArrayDeque<Integer> a = new ArrayDeque<>(), b = new ArrayDeque<>();
        for (int i = 0; i < n; i++) (left[i] ? a : b).push(x[i]);
        StringBuilder out = new StringBuilder();
        while (!b.isEmpty()) {
            int p = a.pop(), q = b.pop();
            out.append(p).append(' ').append(q).append('\n');
            if (p >= q) a.push(p - q);
            else b.push(q - p);
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- Odd total: -1.
- Store the first number for each sum, and go from high to low.
- No part from the lower entry if the shift has 0 bits.
- Keep the 0 when both numbers are equal.

**What to say in one breath:** "The last number is a signed sum of all numbers. So 0 is possible exactly if two groups have the same sum. I find one group with a bitset over the sums, up to half a million, and remember for each sum which number reached it first. Then I cancel the groups against each other: one number from each, and the difference goes to the group of the larger one. That gives n minus 1 operations and a 0."
