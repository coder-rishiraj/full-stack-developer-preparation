---
problemId: cses-removing-digits
title: Removing Digits
source: cses
sourceUrl: https://cses.fi/problemset/task/1637
difficulty: easy
patterns: [dp, 1d-dp, greedy, math]
relatedLessons: [a11-1d-dp, a11-memoization, a11-tabulation, a10-local-vs-global, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You start with an integer n. In one step you look at the digits of the current number, pick one of them, and subtract it from the number. The result is the new current number, with its own digits. Print the smallest number of steps that brings the number down to 0.

**Example 1** (the CSES example)

- Input: `27`
- Output: `5`
- Why: 27 → 20 → 18 → 10 → 9 → 0. The subtracted digits are 7, 2, 8, 1 and 9. No route has fewer steps.

**Example 2** (an extra example)

- Input: `12`
- Output: `3`
- Why: 12 → 10 → 9 → 0. After the first step the digits are 1 and 0, so only 1 is a useful choice.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^6.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. There is a safe solution and a shorter one. The shorter one is easy to guess, and the real exercise is to say why the guess is right.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Solve n = 12 and n = 27 by hand. Write down the digits you can choose from at every number.
3. Find the answers for all numbers from 1 to 20. Look at how they change from one number to the next.
4. Write a solution that is fast enough for n = 1,000,000.
5. If you have a rule for the best digit, try to prove it, or try to break it.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> After one step you have the same task with a smaller number. How does the answer for 27 depend on the answers for 20 and 25?

> [!HINT] Hint 2: the kind of tool you need
> Work out the answer for each number once, from small numbers to large ones, and keep the results in an array. Then compare neighbouring entries of this array. Does the answer ever get smaller when the number grows?

> [!HINT] Hint 3: almost the whole plan
> The entry for x is 1 plus the smallest entry among x − d, for all digits d of x except 0. If a smaller number never needs more steps, then the best next number is the smallest one you can reach. So one particular digit is always a best choice, and the array is not needed any more.

**Check yourself before revealing the walkthrough**

- [ ] n = 27 gives 5
- [ ] n = 9 gives 1 and n = 10 gives 2
- [ ] n = 100 gives 17
- [ ] n = 1,000,000 finishes within a second
- [ ] I can explain why my rule for the best digit never fails

## 3. Interview script: understand the problem (≈3 min)

**Me:** I subtract a digit, and then I have a new number. Do I use the digits of the new number in the next step, or still those of the original one?

**Interviewer:** The digits of the current number.

**Me:** So from 27 I can go to 20 or 25. From 20 I can subtract 2, or 0.

**Interviewer:** Is subtracting 0 useful?

**Me:** No. The number stays the same, and the step is wasted. I leave zeros out. Can I get stuck, or drop below 0?

**Interviewer:** What do you think?

**Me:** A positive number has at least one digit that isn't 0, so there's always a move. And no digit is larger than the number itself, so I never go below 0. Good: every route ends at 0. I want the shortest. Let me write all choices for 12.

```text
12  subtract 2 ->  10  subtract 1 ->   9  subtract 9 ->   0      3 steps
12  subtract 1 ->  11  subtract 1 ->  10 ->  9 ->  0              4 steps
```

**Me:** The larger digit was better here. That suggests a rule: always take the largest digit. But I know similar rules that fail, for example with coins. So I treat it as a guess until I can prove it.

**Interviewer:** That's a good attitude. How large is n?

**Me:** Up to one million, with one second. So one array over all numbers would be fine, but not all routes.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^6 | An array with one entry per number is possible. A number has at most 7 digits, so that is at most about 7 · 10^6 steps. |
| Time limit 1 s | Trying all routes is impossible. |
| The answer is a number of steps | Each useful step removes at least 1, so the answer is at most n. An `int` is enough. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The digits are read again after every step | The state is the current number. It is wrong to treat the digits of n as a fixed set of coins. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Subtracting 0 is allowed but never helps | I skip zeros. Otherwise an entry would depend on itself. |
| The input is one number on one line | I read one line. There is no need for a tokenizer. |

### Edge cases I will keep in mind

- The smallest input: `1`.
- The largest number with one digit: `9`, answer 1.
- The first number with a zero: `10`, answer 2.
- The largest digit is not the last one: `21`, answer 4.
- A number with several zeros: `100`, answer 17.
- The largest input: `1000000`.

## 4. Think out loud: from first idea to best solution

> "After one step I have the same question for a smaller number, so there's a recursion. It asks for the same numbers many times. A table over the numbers 1 to n fixes that, and it's fast enough. Then I look at the table and see that its values never go down. This gives me a proof for the guess with the largest digit, and then I need no table."

This is a problem for **dynamic programming**: solve each smaller question once, and build the larger answer from the stored ones. [[cses-dice-combinations|Dice Combinations]] introduces the technique step by step. There, each entry was a sum, because the task was to count. Here each entry is a minimum. The set of choices is new too: it depends on the number itself.

### Approach 1: Try every digit (too slow)

#### What I say out loud

> "Let steps(x) be the smallest number of steps from x to 0. For each digit d of x that isn't 0, I can go to x − d, and from there I need steps(x − d). I take the best of these and add 1. For x = 0 no step is needed."

#### Intuition

The first step decides which smaller number comes next. I do not know which digit is best, so I try each of them. Here are all calls for n = 12. An arrow shows the subtracted digit.

```mermaid title="All calls for n = 12"
flowchart TD
    A["steps(12) = 3"] -->|2| B["steps(10) = 2"]
    A -->|1| C["steps(11) = 3"]
    B -->|1| D["steps(9) = 1"]
    D -->|9| E["steps(0) = 0"]
    C -->|1| F["steps(10) = 2, again"]
    C -->|1| G["steps(10) = 2, again"]
    F -->|1| H["steps(9) = 1"]
    H -->|9| I["steps(0) = 0"]
    G -->|1| J["steps(9) = 1"]
    J -->|9| K["steps(0) = 0"]
```

Notice that `steps(10)` is worked out three times. Two of these come from 11, whose digits are equal. Each time, the same calls hang below it.

#### Algorithm

1. If x is 0, return 0.
2. Go through the digits of x from right to left. `rest % 10` is the last digit, and `rest / 10` removes it.
3. For each digit d > 0, compute `tryDigits(x - d)`. Keep the smallest result.
4. Return this smallest result plus 1.

#### Why it is correct

- **Nothing is missing:** a shortest route from x starts with some digit d of x. A zero can't be part of a shortest route, because leaving that step out gives a shorter one. So d is one of the digits I try.
- **The rest must be shortest too:** after the step, the route goes on from x − d. If that part were longer than needed, I could replace it by a shorter one. So `steps(x - d)` is the right number for it.
- **It ends:** each call gets a smaller number, and x − d is never negative.

#### Dry run

n = 27. The table shows the loop of the first call.

| Digit d | Call | Returns | Calls made for it | Best so far |
|---|---|---|---|---|
| 7 | `tryDigits(20)` | 4 | 36 | 4 |
| 2 | `tryDigits(25)` | 5 | 150 | 4 |

The method returns 4 + 1 = 5. Together with the first call, that is 187 calls. The program prints `5`.

#### Java code

```java title="Approach 1: try every digit (only for small n)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        System.out.println(tryDigits(n));
    }

    /** The smallest number of steps from x to 0. */
    static int tryDigits(int x) {
        if (x == 0) return 0;
        int best = Integer.MAX_VALUE;
        for (int rest = x; rest > 0; rest /= 10) {
            int d = rest % 10;
            if (d > 0) best = Math.min(best, tryDigits(x - d));
        }
        return best + 1;                                    // one step, then the best way on
    }
}
```

#### Time complexity

**Exponential in n**, as far as my counts show. I counted 187 calls for n = 27, 1,888 for n = 50 and 78,616 for n = 100. For n = 200, adding up the calls gives about 1.7 · 10^22. Numbers with two or three useful digits split the work at almost every step.

At a rough 10^8 simple steps per second, n = 100 is instant and n = 200 is hopeless.

#### Space complexity

**O(n)** for the call stack. Each call lowers the number by at least 1, so at most n + 1 calls are open at the same time.

#### The bridge to the next approach

> "For n = 200 there are only 201 different questions, but 10^22 calls. The answer for 10 is always 2, no matter how I got to 10. So I store each answer.
>
> I could keep the recursion and add an array. Then the routes are still very long: from 1,000,000, a route that always takes the smallest useful digit goes down through hundreds of thousands of numbers. That overflows the call stack. But I know the order: x needs only smaller numbers. So I fill the array from 1 upwards with a loop."

### Approach 2: A table from small numbers to large ones

#### What I say out loud

> "`steps[x]` is the smallest number of steps from x to 0. `steps[0]` is 0. For x from 1 to n, I read the digits of x, look at `steps[x - d]` for each digit that isn't 0, and take the smallest plus 1. The answer is `steps[n]`."

#### Intuition

This is the same rule as before, written as a table. The word for it is **[[a11-tabulation|tabulation]]**. What is different from many other tables: the distance I look back is not fixed. It is given by the digits of x.

```text
x           ...  18   19   20   21   22   23   24   25   26   27
steps[x]    ...   3    3    4    4    5    5    5    5    5    ?
                            ^                        ^
                            27 - 7                   27 - 2

steps[27] = 1 + min(4, 5) = 5
```

Notice something else in the second row: from left to right the values stay equal or go up. They never go down. I keep this in mind for the next approach.

#### Algorithm

1. Make an array `steps` with the places 0 to n. `steps[0]` is 0.
2. For x from 1 to n: go through the digits d of x. For d > 0, compare `steps[x - d]` with the best so far.
3. Set `steps[x]` to the best plus 1.
4. Print `steps[n]`.

#### Why it is correct

**Invariant:** when the loop comes to x, all entries from 0 to x − 1 are correct.

- `steps[0] = 0`, because the goal is already reached.
- For x ≥ 1, the first step of a shortest route takes some digit d > 0 and leads to x − d. This is smaller than x, so its entry is final. The loop tries all these digits and keeps the smallest entry. Adding 1 for the step gives the shortest route from x.
- `best` is always set, because x has at least one digit that isn't 0.

#### Dry run

n = 27. For x from 1 to 9 the number is its own digit, so `steps[x]` = `steps[0]` + 1 = 1. The other rows:

| x | Entries that are read | `steps[x]` |
|---|---|---|
| 10 | `steps[9]` = 1 | 2 |
| 11 | `steps[10]` = 2, twice | 3 |
| 12 | `steps[10]` = 2, `steps[11]` = 3 | 3 |
| 13 to 19 | `steps[10]` = 2 for the last digit, and 3 for the digit 1 | 3 |
| 20 | `steps[18]` = 3 | 4 |
| 21 | `steps[20]` = 4, `steps[19]` = 3 | 4 |
| 22 | `steps[20]` = 4, twice | 5 |
| 23 | `steps[20]` = 4, `steps[21]` = 4 | 5 |
| 24 | `steps[20]` = 4, `steps[22]` = 5 | 5 |
| 25 | `steps[20]` = 4, `steps[23]` = 5 | 5 |
| 26 | `steps[20]` = 4, `steps[24]` = 5 | 5 |
| 27 | `steps[20]` = 4, `steps[25]` = 5 | 5 |

It prints `5`. In each row, the entry for the largest digit is one of the smallest.

#### Java code

```java title="Approach 2: a table from small numbers to large ones"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int[] steps = new int[n + 1];                       // steps[x] = fewest steps from x to 0
        for (int x = 1; x <= n; x++) {
            int best = Integer.MAX_VALUE;
            for (int rest = x; rest > 0; rest /= 10) {
                int d = rest % 10;
                if (d > 0) best = Math.min(best, steps[x - d]);
            }
            steps[x] = best + 1;
        }
        System.out.println(steps[n]);
    }
}
```

#### Time complexity

**O(n log n)**: for each of the n numbers I go through its digits, and a number x has about log₁₀ x of them. For n = 10^6 I counted 5,888,896 digits. At a rough 10^8 simple steps per second, that is far below one second.

#### Space complexity

**O(n)**: one `int` array, about 4 MB for n = 10^6.

#### The bridge to the next approach

> "This is fast enough. But I work out a million entries, and a single route uses only some of them. In my table the values never went down from left to right. If that's always true, the choice is easy: the smallest number I can reach is the best one, and I get there with the largest digit. Then I follow one route and need no table. I have to prove that the values never go down."

### Approach 3: Always subtract the largest digit (recommended)

#### What I say out loud

> "In each step I subtract the largest digit of the current number, and I count the steps until I reach 0. This works because a smaller number never needs more steps than a larger one. So I want to be as low as possible after each step."

#### Intuition

A rule that takes the best-looking choice now and never comes back to it is called **greedy**. Greedy rules often fail, because a good first step can lead to a bad place. [[a10-local-vs-global|Local versus Global Optima]] shows such cases. So the rule needs a reason.

Here the places lie on a line. From 27 I can go to 20 or 25. If being lower is never a disadvantage, 20 is at least as good as 25.

```text
0 ------------------------- 20 ------------- 25 ---- 27
                             ^                ^
                             after the 7      after the 2

needs:                       4 steps          5 steps
```

Notice that the picture alone proves nothing. The digits of 20 are worse than those of 25: from 25 I can remove 5 at once, from 20 only 2. The proof must show that such a better digit never makes up for the higher start.

#### Algorithm

1. Set `steps = 0`.
2. While n is greater than 0: find the largest digit of n, subtract it, and add 1 to `steps`.
3. Print `steps`.

#### Why it is correct

Let f(x) be the smallest number of steps from x.

**Claim (monotonicity): f(x − 1) ≤ f(x) for every x ≥ 1.** In words: one less never costs more. By repeating this, f(a) ≤ f(b) for all a ≤ b.

**Proof.** I go through the numbers from small to large, and assume that the claim holds for all numbers below x. So among the numbers 0 to x − 1, smaller is never worse.

Take a shortest route from x. Its first step subtracts a digit d ≥ 1 and leads to x − d. So f(x) = 1 + f(x − d).

*Case d = 1.* Then x − d is x − 1. So f(x − 1) = f(x) − 1, which is less than f(x).

*Case d ≥ 2.* I show that x − 1 can answer with a step that gets at least as low. For this it needs a digit of at least d − 1. Then it lands on x − 1 − (d − 1) = x − d or lower. Does x − 1 have such a digit? Compare the digits of x and x − 1:

| Last digit of x | What changes from x to x − 1 | The digit I use in x − 1 |
|---|---|---|
| Not 0, and d is the last digit | the last digit gets smaller by 1 | the last digit, now d − 1 |
| Not 0, and d is another digit | only the last digit changes | d itself |
| 0 | the last digit becomes 9 | the 9, which is at least d − 1 |

So in each case x − 1 can reach a number that is at most x − d. Both numbers are below x, and there smaller is never worse. So f(x − 1) ≤ 1 + f(x − d) = f(x). This proves the claim.

**From the claim to the rule:** from n, each choice d leads to n − d. The largest digit leads to the smallest of these numbers. By the claim, this number needs the fewest steps among them. So a shortest route can start with the largest digit. The same argument holds for each later step.

**The 20-second version to say to the interviewer:**

> "One less never costs more. Suppose x subtracts d first. Then x − 1 has a digit of at least d − 1, because going down by one lowers only the last digit by one, or turns a 0 into a 9. So x − 1 gets at least as low with one step. That's the induction. So being lower is never worse, and the largest digit gets me lowest."

#### Dry run

n = 27.

| Current n | Its digits | Largest | New n | `steps` |
|---|---|---|---|---|
| 27 | 2, 7 | 7 | 20 | 1 |
| 20 | 2, 0 | 2 | 18 | 2 |
| 18 | 1, 8 | 8 | 10 | 3 |
| 10 | 1, 0 | 1 | 9 | 4 |
| 9 | 9 | 9 | 0 | 5 |

It prints `5`. This is the route of the CSES example.

#### Java code

```java title="Approach 3: always subtract the largest digit (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());

        int steps = 0;
        while (n > 0) {
            int largest = 0;
            for (int rest = n; rest > 0; rest /= 10) {
                largest = Math.max(largest, rest % 10);
            }
            n -= largest;                                   // lands as low as possible
            steps++;
        }
        System.out.println(steps);
    }
}
```

#### Time complexity

**O(n log n)** as an upper bound: at most n steps, and each reads the at most log₁₀ n + 1 digits. The number of steps can't be small either. No step removes more than 9, so there are at least n / 9 steps.

For n = 10^6 I counted 128,207 steps and 754,312 digits, compared with 5,888,896 digits for the table. The order of growth is the same. The gain is a constant factor of about 8, and the memory.

#### Space complexity

**O(1)**: three numbers.

## 5. Comparison table

n = the given number. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every digit | exponential in n | exponential in n | O(n) call stack |
| 2. Table | O(n log n) | O(n log n) | O(n) |
| 3. Largest digit | O(n log n), with fewer steps | O(n log n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every digit | Follows the statement word by word | Hopeless from about n = 150 | To explain the idea, and as a reference for small tests |
| 2. Table | Right without any proof about digits; answers all numbers up to n | An array for a single answer | If the proof doesn't come to you, or if many numbers are asked |
| 3. Largest digit | A few lines, no array | Needs a proof | The answer, together with the proof |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, with its proof. If you can't find the proof within a few minutes, give Approach 2. It is fast enough, and it is right without a further argument. Presenting the greedy rule without a reason is the weakest choice, even though the program passes.

**Is it optimal?** For this limit, there is nothing left to gain. Any program that performs the steps one by one needs at least n / 9 of them. For much larger n you can jump over whole blocks of numbers. That is the task [[cses-removing-digits-ii|Removing Digits II]].

**When another one is better in practice:** if many different n are asked, fill the table once and read each answer in O(1).

**Where to stop:** after the proof. Reading the digits faster, for example, does not matter here.

## 7. Interview script: code it and test it

### What I say while coding

> "The outer loop runs until n is 0. Each round is one step."

> "I read the digits from the right with `% 10` and `/ 10`. I do that on a copy named `rest`, because I still need n."

> "`largest` starts at 0. Since n is positive, at least one digit is larger than 0. So n gets smaller in each round, and the loop ends."

> "The largest digit is at most n itself, so n never gets negative."

### Testing out loud

**A normal case, n = 27:** 27, 20, 18, 10, 9, 0. That's five steps. It prints `5`. Correct.

**The smallest input, n = 1:** the largest digit is 1, and n becomes 0. It prints `1`. Correct.

**n = 9:** one step to 0. It prints `1`. Correct.

**n = 10:** the digits are 1 and 0. 10 → 9 → 0. It prints `2`. Correct.

**n = 21, where the largest digit comes first:** 21 → 19 → 10 → 9 → 0. It prints `4`. Correct. With the last digit first, 21 → 20 → 18 → 10 → 9 → 0 has five steps.

**n = 100:** 100, 99, 90, 81, 73, 66, 60, 54, 49, 40, 36, 30, 27, 20, 18, 10, 9, 0. It prints `17`. Correct: the table gives 17 as well.

**The largest input, n = 1,000,000:** it prints `128207`. I can't check that by hand. In a test, the table and the greedy rule agreed for every number up to 10^6.

**Official tests:** Approaches 2 and 3 pass all 12 CSES tests stored with this site, with n up to 999,993. Approach 1 passes the three tests with n ≤ 100 and is too slow for the others.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Digits of the current number, zeros, no dead ends |
| By hand | 4 min | n = 12 and n = 27 with all choices |
| Recursion and table | 8 min | Meaning of `steps[x]`, order, cost |
| Greedy and proof | 10 min | Smaller is never worse; largest digit |
| Code | 4 min | Two short loops |
| Test | 4 min | 1, 9, 10, 21, 27 |
| Challenges and follow-ups | 9 min | Coins, the route, large n |
| Reserve | 3 min | |

**Where the time should go:** into the proof. The code is ten lines in both good versions.

**If you get stuck:**

1. Write the table for 1 to 27 by hand. It shows that the values never go down.
2. If the proof fails, compare one pair, such as 30 and 29. Ask what 29 can do when 30 subtracts 3.
3. If time runs out, code the table and say: "I believe that the largest digit is always best, but I haven't proved it."

## 9. Interviewer challenges

### About the greedy rule

#### Taking the largest coin first fails for some coin sets. Why does the largest digit work here?

**What they are testing:** whether you trust greedy rules by feeling or by proof.

**How to reason:** what property makes "as low as possible" the best? Does it hold for coins?

**What I say:** "For coins, a smaller amount can need more coins. With the coins 1, 5 and 6, the amount 10 needs two coins, 5 + 5, but 9 needs four, 6 + 1 + 1 + 1. So getting lower can be bad. Here I proved that one less never costs more. This property is the whole difference."

**Nuance:** the proof uses how decimal digits change from x to x − 1. If somebody changed the rule, for example "you may only subtract digits that are even", I'd have to check the claim again. For the coin version see [[cses-minimizing-coins|Minimizing Coins]].

#### You said x − 1 always has a digit of at least d − 1. What happens for x = 30?

**What they are testing:** whether you can use your proof on a hard example.

**How to reason:** 30 ends with 0, so more than one digit changes. Which digits does 29 have?

**What I say:** "From 30, the only useful digit is 3, which leads to 27. 29 has lost the 3. But a 0 at the end always turns into a 9. 29 subtracts 9 and lands on 20, which is even lower than 27. In general, 9 is at least d − 1 for every digit d."

**Nuance:** for x = 1000, x − 1 = 999 and all digits have changed. The argument is the same, because it uses only the last digit.

### About the table

#### Could the table also be filled "forwards", from x to the numbers above it?

**What they are testing:** whether you understand the direction of the dependencies.

**How to reason:** from x, which larger numbers can reach x in one step?

**What I say:** "y reaches x if y − x is a digit of y. For a given x I'd have to test y = x + 1 to x + 9 and check whether the difference is a digit of y. That works, but it's more complicated. Reading the digits of x and looking back is more direct, because the choices belong to the larger number."

**Nuance:** in problems with a fixed set of steps, both directions are equally easy. Here the set of steps depends on the state, so looking back is the natural direction.

#### Your greedy solution has the same O(n log n) as the table. Is it really better?

**What they are testing:** an honest look at complexity.

**How to reason:** count the actual steps, and compare the memory.

**What I say:** "In growth they are the same. For one million, the greedy loop reads about 750,000 digits and the table almost six million. Both are far below a second. The real gain is the memory: three variables instead of an array. And the greedy code is easier to read. Its price is the proof."

**Nuance:** for many queries the table wins, because each further answer is a single look-up.

## 10. Follow-up questions the interviewer might ask

**"Print the route, not only its length."**
The greedy loop visits the numbers of a shortest route in order, so print n in each round. O(n log n) time and O(1) extra space. With the table, go from x to a neighbour x − d with `steps[x - d] = steps[x] - 1`.

**"What if n is up to 10^18?"**
Then the steps can't be done one by one. In the greedy route, the leading digits stay the same for a long time, and only their largest digit matters. So store results for blocks: for a block of k low digits, a largest leading digit p, and a start close to the top of the block, note how many steps it takes to leave the block and where the route comes out. There are about 18 · 10 · 10 such states, and each is put together from ten smaller blocks. That is roughly O(log n) block sizes with a constant number of states each, in time and space. The full task is [[cses-removing-digits-ii|Removing Digits II]].

**"What if the number is written in base b?"**
Replace 10 by b. The proof still holds: a 0 at the end turns into b − 1, which is at least d − 1 for every digit d. O(n log n) time, O(1) space. In base 2 the only useful digit is 1, so the answer is n.

**"In how many ways can you reach 0 with the fewest steps?"**
Now one route isn't enough, so the table comes back. Next to `steps[x]`, store `count[x]`: the sum of `count[x - d]` over all different digits d with `steps[x - d] + 1 = steps[x]`, with `count[0] = 1`. O(n log n) time, O(n) space. For large results, use a modulus.

**"Answer q different numbers."**
Fill the table once up to the largest number m, and read each answer. O(m log m + q) time, O(m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Using the digits of the first number all the time.** With the fixed "coins" 2 and 7, the answer for 27 would be `6` (7 + 7 + 7 + 2 + 2 + 2), not `5` (verified). The digits must be read again at each number.
- **Always taking the first digit.** For 27 that gives 27, 25, 23, 21, 19, 18, and then 17 down to 9, and 0. That is `15` steps instead of `5` (verified).
- **Giving the greedy rule without a reason.** The program is right, but the interviewer can't see whether you know it or guessed it.

### Implementation mistakes

> [!MISTAKE] Not skipping the digit 0 in the table
> For x = 10, the digit 0 reads `steps[10 - 0]`, the entry that is being computed. It still contains 0, so the program thinks that 10 needs one step. It prints `1` for n = 10, and `2` for n = 27 (verified).

- **The same in the recursion.** `tryDigits(x - 0)` calls itself with the same number for ever and ends with a `StackOverflowError`.
- **Taking the digits apart on n itself.** After `n /= 10` in the inner loop, n is 0 and the subtraction is wrong. Use a copy.
- **Filling the table from n downwards.** The entries for smaller numbers are not known then.
- **Recursion for n = 10^6.** Even with stored results, the calls get too deep.

## 12. Pattern recognition

**The pattern:** fewest steps to a target on a line. One entry per number, and each entry is 1 plus the best of a few smaller entries. See [[a11-1d-dp|1D Dynamic Programming]]. If the table never goes down, a greedy rule can replace it.

**Signals in the problem statement:**

- "The minimum number of steps" to make a number 0.
- After a step, the same question remains for a smaller number.
- The limit is about 10^6, so there is room for one entry per number.
- The possible steps depend on the current number.

**Related problems in this list:**

- [[cses-dice-combinations|Dice Combinations]]: the same kind of table, with a sum instead of a minimum.
- [[cses-minimizing-coins|Minimizing Coins]]: also the fewest steps, with fixed coins. The greedy rule fails there.
- [[nc-perfect-squares|Perfect Squares]]: the steps are square numbers, and greedy fails as well.
- [[nc-jump-game-ii|Jump Game II]]: another case where the farthest progress is provably best.
- [[cses-removing-digits-ii|Removing Digits II]]: this problem with a very large n.

**Takeaway:** fill the table first and look at it. If it never goes down, try to prove that, and a greedy rule follows.

## 13. 60-second revision card

**Key insight:** a smaller number never needs more steps. So the largest digit is always a best choice.

**Invariant:** after k rounds, n is the smallest number that can be reached with k steps from the start.

**Complexity:** O(n log n) time as an upper bound, at least n / 9 steps, O(1) space. The table needs O(n) space.

**Code skeleton:**

```java title="Removing Digits with the largest digit"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int steps = 0;
        while (n > 0) {
            int largest = 0;
            for (int rest = n; rest > 0; rest /= 10) largest = Math.max(largest, rest % 10);
            n -= largest;
            steps++;
        }
        System.out.println(steps);
    }
}
```

**Main traps:**

- Read the digits of the current number, not of the first one.
- Skip the digit 0 in the table.
- Take the digits from a copy of n.
- Have the proof ready: x − 1 has a digit of at least d − 1.

**What to say in one breath:** "The fewest steps from x is 1 plus the best of x − d over its digits, and a table does that in about six million steps. The table never goes down, because x − 1 always has a digit that gets it at least as low as x gets. So the lowest next number is the best, and I subtract the largest digit until I reach 0."
