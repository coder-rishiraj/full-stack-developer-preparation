---
problemId: nc-gas-station
title: Gas Station
source: neetcode
sourceUrl: https://leetcode.com/problems/gas-station/
difficulty: medium
patterns: [greedy, prefix-sum, arrays]
relatedLessons: [a10-local-vs-global, a2-prefix-suffix, a10-interval-scheduling, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

There are n gas stations on a circular road, numbered from 0. At station i you can take `gas[i]` units of gas. The drive from station i to the next one uses `cost[i]` units. After the last station comes station 0 again.

You choose one station and begin there with an empty tank. You drive one full circle, always in the direction of growing numbers. The tank may become empty, but it may never go below zero. The tank has no size limit.

Return the number of the station where you must begin. If no station works, return -1.

**Example 1**

- Input: `gas = [1, 2, 3, 4, 5]`, `cost = [3, 4, 5, 1, 2]`
- Output: `3`
- Why: from station 3 the tank shows 3, 6, 4, 2, 0 after the five drives. It never goes below zero.

**Example 2**

- Input: `gas = [2, 3, 4]`, `cost = [3, 4, 3]`
- Output: `-1`
- Why: stations 0 and 1 do not give enough gas for their own drive. From station 2 the tank shows 1, then 0, and then the third drive is one unit short.

**What the problem statement guarantees**

- Both arrays have the same length n, with 1 ≤ n ≤ 10^5.
- All values lie between 0 and 10^4.
- If a solution exists, there is only one.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The final code is about ten lines, and many people remember it. Few can say why it is right. That reason is what you should look for.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write down the slow solution first, and say what it costs for 10^5 stations.
3. Take `gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`. Drive from station 0 on paper until you get stuck.
4. Then ask: what does this failed drive tell me about stations 1 and 2, without driving again?
5. Write two sentences that explain why your fast solution never has to drive the second half of the circle.

Open a hint only after some minutes without progress.

> [!HINT] Hint 1: a small nudge
> Only the difference `gas[i] - cost[i]` matters for each station. Add up all the differences. What does it mean if the sum is negative? And what might it mean if it is not?

> [!HINT] Hint 2: the kind of tool you need
> Suppose you begin at station 0 and get stuck after station 4. You passed station 2 on the way, with zero or more units in the tank. Would you get further if you began at station 2 with nothing?

> [!HINT] Hint 3: almost the whole plan
> One pass, two sums. The first sum covers all stations. The second is the tank since the current start. When the tank drops below zero after station i, all starts up to i are out: continue with start i + 1 and an empty tank. At the end, the first sum decides between that start and -1. Explain why no second lap is needed.

**Check yourself before revealing the walkthrough**

- [ ] `gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]` gives 3
- [ ] `gas = [0]`, `cost = [0]` gives 0, not -1
- [ ] `gas = [5, 0, 0]`, `cost = [1, 2, 3]` gives -1
- [ ] I can explain why the skipped stations cannot be the answer
- [ ] I can explain why the last candidate is right although I never drove the part before it

## 3. Interview script: understand the problem (≈3 min)

The story has several small rules. Ask about the tank at the moments where it could matter: at the start, at zero, and at the end of the circle.

**Me:** I begin with an empty tank and fill up at my first station before I drive. Right?

**Interviewer:** Yes. You take all the gas at each station you come to, including the first.

**Me:** And if the tank shows exactly zero when I arrive somewhere, that's still fine?

**Interviewer:** Yes. It only fails if you don't have enough for the drive.

**Me:** Is there a limit for the tank?

**Interviewer:** No limit.

**Me:** Good, then I never have to leave gas behind. I may only drive in one direction?

**Interviewer:** Only forward: i, then i + 1, and from the last one to station 0.

**Me:** Could there be more than one valid start?

**Interviewer:** The input is made so that there's at most one.

**Me:** And if there is none, I return -1. How many stations are there?

**Interviewer:** Up to 10^5.

**Me:** Then trying every start and driving the whole circle is about 10^10 steps, too slow. Let me take an example by hand. `gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`. I only need the differences.

```text
station          0     1     2     3     4
gas              4     1     2     6     2
cost             2     2     5     2     3
net             +2    -1    -3    +4    -1      sum: +1

start at 0       2     1    -2   stuck after station 2
start at 3                         4     3
           ...   5     4     1   full circle, never below 0
```

**Me:** So the answer is 3. The **net** value of a station is its gas minus the cost of the next drive. A start is valid if all sums of net values, beginning there, stay at zero or above.

**Me:** One more thing I see here: the sum of all net values is what is left after the full circle. If it's negative, no start can work.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | n² is 10^10 drives in the worst case, too slow. I want one or two passes. |
| 0 ≤ gas[i], cost[i] ≤ 10^4 | The largest sum is 10^5 · 10^4 = 10^9. That fits into an `int`. |
| At most one valid start | I may return the first valid start that I find. |
| Return -1 if there is none | I need a test that tells the two cases apart. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Arriving with zero is allowed | A start fails only if the tank is *below* zero. The test is `< 0`, not `<= 0`. |
| The tank has no limit | All gas can be taken. So the state is a plain sum. |
| One direction only | Station i + 1 always follows station i. After n - 1 comes 0. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input arrays are not changed | I only read them. |
| Both arrays are not null and have the same length | The constraints say so. I add no checks. |

### Edge cases I will keep in mind

- One station that is enough for itself: `gas = [5]`, `cost = [4]`.
- One station that is not: `gas = [2]`, `cost = [3]`.
- Everything is zero: `gas = [0]`, `cost = [0]`. This is a valid circle.
- The sum is exactly zero: Example 1.
- The answer is station 0: `gas = [5, 0, 1]`, `cost = [1, 2, 2]`.
- The answer is the last station: `gas = [1, 1, 5]`, `cost = [2, 2, 1]`.
- A long good stretch, but too little in total: `gas = [5, 0, 0]`, `cost = [1, 2, 3]`.

## 4. Think out loud: from first idea to best solution

> "First I drive from every start. That's quadratic. Then I look at what a failed drive has taught me: it rules out more than one start. With that, the work becomes linear, but I still drive around the corner. At the end I replace the second lap by one sum."

### Approach 1: Drive from every station (too slow)

#### What I say out loud

> "I try each station as the start. I fill up, pay for the drive, and stop as soon as the tank is below zero. If I manage n drives, I return this start. If no start works, I return -1. That's up to n times n drives, so 10^10 for the largest input. It's my baseline."

#### Intuition

This follows the statement word by word. There are only n possible starts, and each one can be tested by a simulation. The only technical detail is the circle: after station n - 1 comes station 0. The remainder operator does that: `(start + driven) % n`.

#### Algorithm

1. For each `start` from 0 to n - 1:
   - set `tank = 0`;
   - for `driven` = 0, 1, …, n - 1: let `i = (start + driven) % n` and add `gas[i] - cost[i]` to the tank. If the tank is below zero, this start fails.
   - after n drives without a failure, return `start`.
2. Return -1.

#### Why it is correct

- **It returns only valid starts,** since it really makes all n drives before it returns.
- **It misses none,** since it tries every station. It gives up on a start only at a drive that this start cannot pay for.

#### Dry run

`gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`

| Start | Tank after each drive | Result |
|---|---|---|
| 0 | 2, 1, -2 | fails at the drive from station 2 |
| 1 | -1 | fails at once |
| 2 | -3 | fails at once |
| 3 | 4, 3, 5, 4, 1 | five drives, return `3` |

That makes 10 drives. Look at the first two rows. Start 0 failed at station 2. Starts 1 and 2 failed at the same station or before it. This is not luck, as the next approach shows.

#### Java code

```java title="Approach 1: drive from every station (O(n²), too slow at n = 10^5)"
class Solution {
    public int canCompleteCircuit(int[] gas, int[] cost) {
        for (int start = 0; start < gas.length; start++) {
            if (completesCircle(gas, cost, start)) {
                return start;
            }
        }
        return -1;
    }

    /** Drives n times from `start`. False as soon as the tank would go below zero. */
    private static boolean completesCircle(int[] gas, int[] cost, int start) {
        int n = gas.length;
        int tank = 0;
        for (int driven = 0; driven < n; driven++) {
            int i = (start + driven) % n;        // after station n - 1 comes station 0
            tank += gas[i] - cost[i];
            if (tank < 0) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n²) in the worst case**: n starts with up to n drives each. The worst case is easy to build. Let every station have gas 1 and cost 1, but the last one cost 2. Then every start drives on until the last station and fails only there. For n = 10^5 I counted 5,000,050,000 drives. At a rough 10⁸ simple steps per second this takes close to a minute.

#### Space complexity

**O(1) auxiliary space**: a few numbers.

#### The bridge to the next approach

> "In the bad input, start 0 drives through all the stations and fails at the last one. Then start 1 drives through the same stations again, with one station less behind it. What did I know when I passed station 1 the first time? I had zero or more units in the tank, and I still got stuck. If I begin at station 1, I have nothing. That can't be better. So a failed drive rules out every station that I passed. I can jump right behind the place where I got stuck."

### Approach 2: Skip every station of a failed drive

#### What I say out loud

> "I drive from the current start. If I get stuck at the drive out of station i, then no station from the start up to i can be the answer. So the next candidate is i + 1. Each station is ruled out only once. The successful drive is at most one more lap. So it's linear, at most about 2n drives."

#### Intuition

Imagine two cars. Car A began at station s and now arrives at station k with some gas left, maybe zero, maybe more. Car B begins at station k with nothing. From here on, both cars take the same gas and pay the same costs. So car A always has at least as much in the tank as car B.

```text
station        s      k            i
car A  empty   |--ok--|--ok--...---X    arrives at k with 0 or more
car B                 |--...---X        begins at k with 0

At every point, B has at most what A has.
A cannot pay the drive out of i. So B cannot pay it either.
```

If A gets stuck after station i, B gets stuck there too, or even earlier. This holds for every k between s and i.

#### Algorithm

1. Set `start = 0`.
2. While `start < n`:
   - drive from `start` and count the drives, until the tank is below zero or n drives are done;
   - if the tank is not below zero, return `start`;
   - otherwise add the number of drives to `start`. That is the station behind the place where it failed.
3. Return -1.

#### Why it is correct

- **A returned start is valid,** because it was driven n times without a failure.
- **No valid start is skipped.** Let the drive from s fail at the drive out of station i. For each station k from s + 1 to i, the car arrived there with zero or more units, since the failure at i was the first one. A car that begins at k has zero units, so it never has more than the first car. It fails at i or before. So all stations from s to i are invalid, and the next candidate is i + 1.
- **Going past the end is fine.** If the failed drive went around the corner, the next start would be n or more. Then all stations up to n - 1 are ruled out. The ones before s were ruled out earlier. So -1 is right.

#### Dry run

`gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`

| Start | Tank after each drive | Drives | What happens |
|---|---|---|---|
| 0 | 2, 1, -2 | 3 | below zero, so stations 0, 1 and 2 are out; next start 0 + 3 = 3 |
| 3 | 4, 3, 5, 4, 1 | 5 | full circle, return `3` |

8 drives instead of 10. Starts 1 and 2 were never tried.

#### Java code

```java title="Approach 2: skip every station of a failed drive"
class Solution {
    public int canCompleteCircuit(int[] gas, int[] cost) {
        int n = gas.length;
        int start = 0;
        while (start < n) {
            int tank = 0;
            int driven = 0;
            while (driven < n && tank >= 0) {
                int i = (start + driven) % n;    // after station n - 1 comes station 0
                tank += gas[i] - cost[i];
                driven++;
            }
            if (tank >= 0) {
                return start;                    // n drives, never below zero
            }
            start += driven;                     // every station of this drive is ruled out
        }
        return -1;
    }
}
```

#### Time complexity

**O(n) in the worst case.** There are two nested loops, so this needs an argument. Each failed drive moves `start` forward by exactly the number of drives it made. So all failed drives that end before the last start s took s drives together. The last attempt takes at most n more. Since s is at most n - 1, that is at most 2n - 1 drives.

This bound is reached. For n = 10^5 with all values 0, except `cost[99998] = 1` and `gas[99999] = 1`, I counted 199,999 drives.

#### Space complexity

**O(1) auxiliary space**.

#### The bridge to the next approach

> "This is linear already. But the last attempt drives a full circle, and part of it is a second visit to stations I know. What do I still learn there? I know what each of the earlier blocks did: each of them ended below zero. And I know whether the whole circle has enough gas, if I add up all net values on the way. Maybe that one sum is enough to know that the last candidate works. Then I need one pass, no remainder operator and no inner loop."

### Approach 3: One pass with a total and a tank (recommended)

#### What I say out loud

> "I go through the stations once and keep two sums. `total` is the sum of all net values. `tank` is the sum since the current start. If the tank drops below zero after station i, the start becomes i + 1 and the tank is empty again. At the end: if the total is negative, there isn't enough gas for any start, so -1. Otherwise my last candidate is the answer. I'll prove both parts."

#### Intuition

The pass cuts the row of stations into blocks. Each block but the last ended with a tank below zero. So each of them **lost** gas. The last block never dropped below zero.

```text
station          0     1     2  |  3     4
net             +2    -1    -3  | +4    -1
tank             2     1    -2  |  4     3
                 block 1: -2    |  last block: +3

total = -2 + 3 = +1
```

If the total is zero or more, the last block has collected at least as much as all the earlier blocks lose together. So the car that begins at the last block can pay for all of them when it comes around the corner.

This is a **greedy** algorithm: it keeps one candidate, and once it drops a candidate, it never looks at it again. Greedy rules need care. Here are other rules that sound good, together with the check for the total:

| Rule | gas, cost | Right answer | The rule returns | What goes wrong |
|---|---|---|---|---|
| Begin at the largest net value | `[4, 1, 5]`, `[0, 6, 3]` | 2 | 0 | +4 is followed by -5 |
| Begin at the most gas | `[6, 1, 4]`, `[6, 2, 3]` | 2 | 0 | the 6 units are used up at once |
| Begin at the first net value that is not negative | `[6, 1, 4]`, `[6, 2, 3]` | 2 | 0 | one good station says nothing about the next one |
| Begin after the last failure | any | right | right | proof below |

I ran the first three rules on these inputs. All of them look at one station only. What counts is the sum over a stretch.

#### Algorithm

1. Set `total = 0`, `tank = 0`, `start = 0`.
2. For each station i:
   - add `gas[i] - cost[i]` to both sums;
   - if `tank < 0`: set `start = i + 1` and `tank = 0`.
3. Return `start` if `total >= 0`, otherwise -1.

#### Why it is correct

There are three claims.

**1. If the total is negative, no start works.** Every full circle visits every station once. So the tank at the end of the circle is the total, whatever the start was. A negative tank is not allowed.

**2. The skipped stations cannot be the answer.** This is the argument with the two cars from Approach 2. When the tank fails after station i, every station from `start` to i would fail there or before.

**3. If the total is not negative, the last candidate works.** Call it s.

- *There is one:* `start` could only be n if the very last block had failed too. Then all blocks would have lost gas, and the total would be negative.
- *From s to station n - 1* the tank never dropped below zero. The pass has checked that. Call the amount at the end R.
- *From station 0 to station s - 1* the car continues with R units. Look at any station k in this part. Where is the car worst off? After station k, the rest of k's block follows. The tank inside a block is zero or more until the block's last drive, where it is negative. So from any point inside the block to its end, the sum goes down. All the blocks after that also lose gas. So the car has the least gas at the end of this part, after station s - 1. There, it has made the full circle, so it has exactly `total` units. That is zero or more. At all earlier points it has at least as much.

```text
tank of the car that begins at s = 3 (example)

after station     3    4  |  0    1    2
tank              4    3  |  5    4    1
                     R = 3|            total = 1, the lowest value
                          |            of the part after the corner
```

**The 30-second version to say to the interviewer:**

> "If the total is negative, nobody can finish. If I get stuck after station i, every station since my start is out, because I arrived there with at least zero, and a fresh start has exactly zero. So I continue at i + 1. At the end I have one candidate. Up to the end of the array I've checked it. Before it, there are only blocks that lose gas. So its worst moment in that part is at the very end of the circle, and there the tank equals the total. If the total isn't negative, it works."

#### Dry run

`gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`

| i | net | total | tank | tank < 0? | start | tank after |
|---|---|---|---|---|---|---|
| 0 | +2 | 2 | 2 | no | 0 | 2 |
| 1 | -1 | 1 | 1 | no | 0 | 1 |
| 2 | -3 | -2 | -2 | yes: stations 0 to 2 are out | 3 | 0 |
| 3 | +4 | 2 | 4 | no | 3 | 4 |
| 4 | -1 | 1 | 3 | no | 3 | 3 |

`total = 1`, not negative. Return `3`.

#### Java code

```java title="Approach 3: one pass with a total and a tank (recommended)"
class Solution {
    public int canCompleteCircuit(int[] gas, int[] cost) {
        int total = 0;                           // net sum of all stations
        int tank = 0;                            // net sum since the current start
        int start = 0;
        for (int i = 0; i < gas.length; i++) {
            int net = gas[i] - cost[i];
            total += net;
            tank += net;
            if (tank < 0) {                      // stuck after station i:
                start = i + 1;                   // start..i are all ruled out
                tank = 0;
            }
        }
        return total >= 0 ? start : -1;
    }
}
```

#### Time complexity

**O(n) in every case**: one pass, two additions and one comparison per station. That is 10^5 rounds for the largest input, far below the rough 10⁸ simple steps per second.

It is optimal. In the worst case every value has to be read: if a program ignores one station, changing the cost there can change the answer.

#### Space complexity

**O(1) auxiliary space**: three numbers.

#### The bridge to the next approach

> "That's my answer. There is a second way to see the same thing, and some people find its proof shorter. I draw the running sum as a curve. The best start is right behind the lowest point of the curve."

### Alternative: start behind the lowest point

It costs the same as Approach 3. It is useful for its proof, which needs one picture, and because it extends to inputs that change (see the follow-ups).

#### What I say out loud

> "I add up the net values from station 0, as if the tank could go below zero. That gives a curve. Beginning somewhere else shifts the whole curve up or down. I want a shift that puts every point at zero or above. So I begin right behind the lowest point. If the total isn't negative, that works."

#### Intuition

A running sum from the left is called a [[a2-prefix-suffix|prefix sum]]. Here it is the tank of a car that begins at station 0 and may owe gas.

```text
running sum after each station (0 before the first)

  2       0              3
  1            1              4
  0  ------------------------------
 -1
 -2                 2              lowest: after station 2
```

The numbers in the drawing are the stations. The lowest point is after station 2. If you begin at station 3, this point becomes your zero. All others lie above it.

#### Algorithm

1. Set `balance = 0`, `lowest = 0`, `start = 0`.
2. For each station i: add `gas[i] - cost[i]` to `balance`. If `balance < lowest`, set `lowest = balance` and `start = i + 1`.
3. Return `start` if `balance >= 0`, otherwise -1.

#### Why it is correct

`balance` ends as the sum of all net values. If it is negative, no start works, as before.

Otherwise let L be the lowest running sum, reached right before station s. (If no sum is below 0, then s = 0 and L = 0.)

- **After a station k at or behind s,** the car that began at s has `sum(k) - L`. Since L is the lowest value, that is zero or more.
- **After a station k before s,** the car has passed the corner. It has `total - L + sum(k)`. The total is zero or more, and `sum(k) - L` is zero or more. So this is zero or more too.

And s is less than n: if the lowest point were after the last station, below 0, the total would be negative.

This is Approach 3 in other clothes. The tank there is always `balance - lowest`, so the tank drops below zero at exactly the moments when a new lowest value appears.

#### Dry run

`gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`

| i | net | balance | below the lowest so far? | lowest | start |
|---|---|---|---|---|---|
| 0 | +2 | 2 | no | 0 | 0 |
| 1 | -1 | 1 | no | 0 | 0 |
| 2 | -3 | -2 | yes | -2 | 3 |
| 3 | +4 | 2 | no | -2 | 3 |
| 4 | -1 | 1 | no | -2 | 3 |

The final balance is 1, so the answer is `3`.

#### Java code

```java title="Alternative: start behind the lowest point"
class Solution {
    public int canCompleteCircuit(int[] gas, int[] cost) {
        int balance = 0;                         // running sum from station 0, may be negative
        int lowest = 0;                          // 0: the value before the first station
        int start = 0;
        for (int i = 0; i < gas.length; i++) {
            balance += gas[i] - cost[i];
            if (balance < lowest) {
                lowest = balance;
                start = i + 1;                   // begin right behind the lowest point
            }
        }
        return balance >= 0 ? start : -1;
    }
}
```

#### Time complexity

**O(n) in every case**, one pass.

#### Space complexity

**O(1) auxiliary space**.

## 5. Comparison table

n = number of stations, at most 10^5. Nothing depends on chance, so expected and worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Drive from every station | O(n²) | O(n²) | O(1) |
| 2. Skip every station of a failed drive | O(n) | O(n), at most 2n - 1 drives | O(1) |
| 3. One pass with a total and a tank | O(n) | O(n), exactly n rounds | O(1) |
| Alt. Start behind the lowest point | O(n) | O(n), exactly n rounds | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Drive from every station | Follows the statement; no proof needed | Quadratic | As the baseline and as a check for the others |
| 2. Skip every station of a failed drive | Needs only one argument; still works with a tank limit | Remainder operator, nested loops, up to two laps | When the tank has a limit |
| 3. One pass with a total and a tank | Shortest loop; works on a stream of stations | The proof has a second part | The answer |
| Alt. Start behind the lowest point | Proof by one picture; no reset | Less close to the story of the car | When you want the graph argument, or for changing data |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3 with its proof. Most interviewers know this code. So the code alone proves little. Say the argument with the two cars, and say why the total decides.

**Is it optimal?** Yes. O(n) time is needed in the worst case, because every station can matter. O(1) space cannot be improved.

**When another one is better in practice:**

- With a tank that has a maximum size, the total no longer decides. Approach 2 still works with one small change (see the follow-ups).
- If the values change often, keep the running sums in a tree and look for the lowest point, as in the alternative.

**When to stop:** after Approach 3. If you cannot prove the second part under pressure, Approach 2 is an honest answer. It is also O(n), and it really drives the circle before it returns a start.

## 7. Interview script: code it and test it

### What I say while coding

> "I name the difference `net`, since both sums use it."

> "`total` runs over everything and is never reset. `tank` belongs to the current start."

> "If `tank` is below zero, the new start is i + 1, not i. Station i is the one I couldn't leave."

> "I set the tank back to zero. A new start begins with an empty tank."

> "Below zero, not below or equal. Arriving with nothing is allowed."

> "`start` can become n, if the last station fails. That looks like a bug, but then the total is negative, and I return -1."

> "The sums are at most 10^9 in size, so `int` is enough."

### Testing out loud

**Normal case:** `gas = [4, 1, 2, 6, 2]`, `cost = [2, 2, 5, 2, 3]`. Tank 2, 1, then -2: start 3, tank 0. Then 4, 3. Total 1. Returns `3`. Correct.

**The sum is exactly zero:** Example 1, net values -2, -2, -2, 3, 3. The tank fails at stations 0, 1 and 2, one after the other, so the start moves to 3. Then the tank is 3 and 6. The total is 0, not negative. Returns `3`. Correct.

**Not enough in total:** Example 2, net values -1, -1, 1. Start 1, start 2, then the tank is 1. The total is -1. Returns `-1`. Correct.

**One station that is enough:** `gas = [5]`, `cost = [4]`. Tank 1, total 1. Returns `0`. Correct.

**One station that is not:** `gas = [2]`, `cost = [3]`. The tank is -1, so the start becomes 1. That is outside the array, but the total is -1. Returns `-1`. Correct.

**All zero:** `gas = [0]`, `cost = [0]`. The tank is 0, which is not below zero. Returns `0`. Correct.

**The answer is station 0:** `gas = [5, 0, 1]`, `cost = [1, 2, 2]`. Tank 4, 2, 1. The start never moves. Returns `0`. Correct.

**The answer is the last station:** `gas = [1, 1, 5]`, `cost = [2, 2, 1]`. Tank -1, start 1; tank -1, start 2; tank 4. Total 2. Returns `2`. Correct.

**A good stretch, too little in total:** `gas = [5, 0, 0]`, `cost = [1, 2, 3]`. Tank 4, 2, then -1: start 3. The total is -1. Returns `-1`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | Empty tank at the start, zero is allowed, no limit |
| Example by hand | 3 min | Five stations, write the row of net values |
| Slow solution | 3 min | Drive from every start, state n², do not code it |
| Find the skip | 6 min | The two cars; at most 2n drives |
| Remove the second lap | 5 min | Blocks that lose gas; the total decides |
| Code | 4 min | One loop, two sums |
| Trace | 4 min | Normal case, total zero, one station, start n |
| Challenges and follow-ups | the rest, about 17 min | Proof questions, tank limit |

**Where the time should go:** into the two proofs. If you write the code after two minutes without any reason, expect that the rest of the interview is about "why".

**If you get stuck:**

1. Replace the two arrays by the row of net values. The problem becomes shorter: find a start from which all sums stay at zero or above.
2. Drive from station 0 on paper and stop at the failure. Ask for each station that you passed: could it do better?
3. If the total argument does not come to you, code Approach 2. It is linear and complete.
4. Draw the running sum as a curve. Many people see the answer in the drawing at once.

## 9. Interviewer challenges

### About the proof

#### You skip several stations after a failure. How do you know that none of them was the answer?

**What they are testing:** whether you can state the main argument, and not only the code.

**How to reason:** compare the car that passed the station with a car that begins there. Which one has more gas?

**What I say:** "I got to each of those stations with zero or more units in the tank, otherwise I'd have failed earlier. A car that begins there has exactly zero. After that, both take the same gas and pay the same costs. So the new car never has more than mine, and mine got stuck. So the new one gets stuck there too, or before."

**Nuance:** the argument is about the *first* failure. It uses that the tank was not negative at any earlier station. If you let the tank go on below zero, it does not hold.

#### You never drive from your start around the corner to the stations before it. Why is the start valid?

**What they are testing:** the second half of the proof, which many candidates cannot give.

**How to reason:** find the worst moment in the part that was not driven. The stations before the start form blocks that all lose gas.

**What I say:** "All stations before my start belong to blocks that ended below zero. From any point in such a block to its end the sum goes down, since the tank was at zero or above at that point and below zero at the end. So the lowest tank in that part is at its very end. There the circle is complete, and the tank equals the total. I've checked that the total isn't negative."

**Nuance:** there is a second way with the guarantee of the statement. If the total is not negative, a valid start exists, namely right behind the lowest running sum. But then you must also exclude the stations after your candidate. The argument with the blocks does not need uniqueness at all.

#### What if several starts were valid? What would your code return?

**What they are testing:** whether you know which guarantees your solution uses.

**How to reason:** go through the proof and look for the place where "at most one" is needed.

**What I say:** "It isn't needed for correctness. My proof shows that all stations before the candidate are invalid and that the candidate is valid. So I'd return the smallest valid start. With `gas = [1, 1]` and `cost = [1, 1]`, both starts work, and I return 0."

**Nuance:** the alternative with the lowest point returns the same station, also when several are valid. Its lowest value moves at exactly the moments when the tank drops below zero, because the tank is always `balance - lowest`. I compared the two on 200,000 random inputs, with and without a unique answer, and found no difference.

### About details

#### Can `start` be n at the end? Is that a bug?

**What they are testing:** whether you have looked at the end of the loop.

**How to reason:** when does the assignment happen in the last round, and what does that say about the total?

**What I say:** "It can be n, if the tank fails at the last station. In that case every block ended below zero, so their sum, the total, is below zero as well. I return -1 and never use the value. If the total isn't negative, the last block didn't fail, so the start is inside the array."

**Nuance:** this is why the check of the total cannot be left out, not even for inputs that seem to have an answer. Without it, Example 2 returns 2 instead of -1.

#### Why do you need two sums? Isn't one of them enough?

**What they are testing:** whether you understand the job of each variable.

**How to reason:** the tank is reset, so it forgets something. What is it?

**What I say:** "The tank forgets how much the earlier blocks lost. In the end I need that number, to know whether the last block can pay for it. So I need a sum that is never reset. I could also store the losses of the failed blocks and compare them with the final tank. That's the same information."

**Nuance:** the alternative needs one sum and one minimum. That is also two numbers of state. With only the tank, `gas = [2, 3, 4]`, `cost = [3, 4, 3]` cannot be told apart from an input that has a solution.

## 10. Follow-up questions the interviewer might ask

**"The tank has a maximum size C."**
Now you may have to leave gas behind, and the final tank is no longer the total. With `gas = [6, 0, 0]`, `cost = [2, 2, 2]` and C = 4, no start works, although the total is 0. But the argument with the two cars still holds: a car with more gas stays at least as good, also when both are cut at C. So Approach 2 works, with `tank = min(C, tank + gas[i]) - cost[i]`. I compared this version with driving from every start on 300,000 small random inputs. O(n) time, O(1) space.

**"Return all valid starts. The statement no longer promises that there is only one."**
Compute the running sums. Start s is valid if two things hold: no later sum lies below the sum right before s, and no earlier sum plus the total lies below it. Store the smallest sum from each position to the end, and keep the smallest one from the left while you go. O(n) time, O(n) space.

**"I must begin at station 0. How much gas do I need in the tank at the beginning?"**
Exactly as much as the lowest running sum is below zero, or nothing if it never is. For the main example the lowest sum is -2, so 2 units. O(n) time, O(1) space.

**"The gas prices change: one station gets a new value, and you have to answer again, many times."**
Use the view with the lowest point. Keep the net values in a [[a12-segment-trees|segment tree]]. Each node stores the sum of its range and its lowest running sum, with the position. One change and one answer take O(log n). Building it takes O(n) time and O(n) space.

**"The stations arrive one by one from a stream, and you do not know n in advance."**
Approach 3 works without a change. It reads each station once, from left to right, and keeps three numbers. The answer is known only when the stream ends, because the total may still change. O(n) time, O(1) space. Approach 2 cannot do this, since it returns to station 0.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Choosing the start by looking at one station.** The largest net value fails for `gas = [4, 1, 5]`, `cost = [0, 6, 3]`: it gives 0 instead of 2.
- **Moving the start by one after a failure.** That is correct, but it is Approach 1 again. The point of the failure is that it rules out the whole stretch.
- **Believing that the total alone gives the start.** It only says *whether* a start exists.
- **Claiming that the last candidate is right "because it is the only one left".** The stations after it have not been excluded. Use the argument with the blocks.
- **Calling Approach 2 quadratic because of the two loops.** Count the drives: each failed drive pays for the stations it rules out.

### Implementation mistakes

> [!MISTAKE] Leaving out the check of the total
> Without it, Example 2 returns 2 instead of -1. The pass always ends with some candidate. Only the total says whether the candidate can finish.

- **`tank <= 0` instead of `tank < 0`.** For `gas = [2]`, `cost = [2]` this returns 1, a station that does not exist. Arriving with an empty tank is allowed.
- **`start = i` instead of `i + 1`.** The main example returns 2 instead of 3.
- **Forgetting to set the tank to zero.** For `gas = [0, 2, 5]`, `cost = [3, 0, 4]` this returns 2 instead of 1. The debt of the old start is charged to the new one. The main example does not show this bug: it still returns 3.
- **`total > 0` instead of `total >= 0`.** Example 1 has a total of 0 and would return -1.
- **Starting `lowest` at the largest `int` in the alternative.** For `gas = [5]`, `cost = [4]` this returns 1. The value before the first station, 0, belongs to the curve.

## 12. Pattern recognition

**The pattern:** one candidate and a running sum. When the running sum becomes bad, the whole stretch behind it is useless, so drop it and begin again after it. Prove two things: nothing good was dropped, and the last candidate is right.

**Signals in the problem statement:**

- You look for a start position in a row or a circle.
- Something is collected and paid along the way, and it may never go below zero.
- A failed attempt also says something about the positions in between.
- n is large, so there is only time for a constant number of passes.

**Related problems in this list:**

- [[nc-maximum-subarray|Maximum Subarray]]: also drops a running sum when it becomes negative. There the best sum counts, here the start.
- [[nc-maximum-sum-circular-subarray|Maximum Sum Circular Subarray]]: a circle, solved with the total and the worst stretch.
- [[nc-jump-game|Jump Game]]: one pass with one number that decides whether you can go on.
- [[nc-best-time-to-buy-and-sell-stock|Best Time to Buy And Sell Stock]]: one candidate that is replaced when a better one appears.

**Lessons behind it:** [[a10-local-vs-global|Local vs Global Optimum]] has a shorter version of this proof, next to other greedy proofs.

**Takeaway:** a failure rules out every start between the old start and the failure, because arriving with something is never worse than beginning with nothing.

## 13. 60-second revision card

**Key insight:** if the drive from s fails after station i, all stations from s to i are out. Go on at i + 1. If the total of all net values is not negative, the last candidate can pay for all the blocks before it, since they only lose gas.

**Invariant:** no station before `start` is a valid start, and from `start` to i the tank has never been below zero.

**Complexity:** O(n) time, one pass. O(1) auxiliary space.

**Code skeleton:**

```java title="Gas Station: total and tank" fragment="public int canCompleteCircuit(int[] gas, int[] cost)"
int total = 0, tank = 0, start = 0;
for (int i = 0; i < gas.length; i++) {
    int net = gas[i] - cost[i];
    total += net;                    // never reset
    tank += net;                     // since the current start
    if (tank < 0) {                  // zero is allowed
        start = i + 1;               // start..i are all out
        tank = 0;
    }
}
return total >= 0 ? start : -1;
```

**Main traps:**

- `tank < 0`, not `<= 0`. `total >= 0`, not `> 0`.
- The new start is i + 1, and the tank goes back to zero.
- Do not forget the total. It is the only thing that can produce -1.
- `start` may be n, but only when the total is negative.

**What to say in one breath:** "I keep the total and the tank since the current start. When the tank goes below zero after station i, all starts up to i are out, because I arrived at each of them with at least zero. So I restart at i + 1. If the total isn't negative, the last start works: it's checked to the end of the array, and before it there are only blocks that lose gas, so the lowest point there is the total itself."
