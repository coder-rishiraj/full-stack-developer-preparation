---
problemId: nc-hand-of-straights
title: Hand of Straights
source: neetcode
sourceUrl: https://leetcode.com/problems/hand-of-straights/
difficulty: medium
patterns: [greedy, sorting, hashing]
relatedLessons: [a10-local-vs-global, a10-sorting-greedy, a2-frequency-counting, a2-hashing]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

You hold some cards. Each card has a number on it. Put **all** the cards into groups. Every group must have exactly `groupSize` cards, and their numbers must follow each other without a gap, such as 4, 5, 6. Return `true` if this is possible, and `false` if it is not. You do not have to say what the groups are.

**Example 1**

- Input: `hand = [1, 2, 3, 6, 2, 3, 4, 7, 8]`, `groupSize = 3`
- Output: `true`
- Why: the groups 1–2–3, 2–3–4 and 6–7–8 use every card once.

**Example 2**

- Input: `hand = [1, 2, 3, 4, 5]`, `groupSize = 4`
- Output: `false`
- Why: groups of 4 can never use up exactly 5 cards.

**What the problem statement guarantees**

- There are between 1 and 10^4 cards.
- Every number is between 0 and 10^9. The same number can be on several cards.
- `groupSize` is at least 1 and at most the number of cards.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. With real cards you would find the answer in a minute. The exercise is to notice what your hands do, and to say why it never goes wrong.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Write the numbers 4, 3, 1, 5, 2, 3 on scraps of paper and form groups of 3. Which card did you look at first?
3. Do it again, but start with the 4. How many groups could it belong to?
4. Find a hand where the number of cards fits and there are no gaps, but the answer is still `false`.
5. Write the code, and count its steps for 10,000 cards.

Open a hint only after two minutes without progress. After each hint, close it and try again before opening the next one.

> [!HINT] Hint 1: a small nudge
> A 4 could be the first, the middle or the last card of a group of three. Is there a card in your hand that has only one possible role?

> [!HINT] Hint 2: the kind of tool you need
> The smallest card must be the first card of its group. After you have removed that group, there is a new smallest card. You need to know how many cards of each number are left, and to visit the numbers from small to large.

> [!HINT] Hint 3: almost the whole plan
> Count the cards of each number in a sorted map. Go through the numbers from small to large. If c cards of the current number are left, they start c groups. So subtract c from this number and from each of the next groupSize − 1 numbers. If one of them has fewer than c cards, the answer is false.

**Check yourself before revealing the walkthrough**

- [ ] `[2, 1, 3]` with groups of 3 gives `true`: the order of the input does not matter
- [ ] `[1, 1, 2, 3, 3, 4]` with groups of 3 gives `false`, although 6 is divisible by 3 and there is no gap
- [ ] `[1, 1, 2, 2]` with groups of 2 gives `true`
- [ ] I can explain in two sentences why the smallest card leaves me no choice
- [ ] I know the cost of my solution for `groupSize = 1` and for `groupSize = n`

## 3. Interview script: understand the problem (≈3 min)

**Me:** I get a hand of cards and a group size. I split all the cards into groups of that size, and each group must be a run of consecutive numbers. I return whether it's possible. Must every card be used?

**Interviewer:** Yes, every card, exactly once.

**Me:** Can the same number appear twice inside one group, like 2, 2, 3?

**Interviewer:** No. Consecutive means each number is one larger than the one before.

**Me:** So two equal cards always go to different groups. Is the hand sorted?

**Interviewer:** No.

**Me:** And groups may overlap in their numbers? For example 1–2–3 and 2–3–4?

**Interviewer:** Yes, if you have enough cards.

**Me:** Then I can't treat it as a set of numbers. The number of copies matters. Let me take a small hand: 4, 3, 1, 5, 2, 3 with groups of 3.

```text
number      1   2   3   4   5
cards       #   #   #   #   #
                    #

group A     1   2   3
group B             3   4   5
```

**Me:** 1–2–3 and 3–4–5 work, so `true`. If I had started with 2–3–4, the cards 1, 3 and 5 would be left, and I'd be stuck. So the order of my decisions matters, or I need a rule that avoids the bad ones.

**Interviewer:** Good. What about a hand that fails?

**Me:** 1, 1, 2, 3, 3, 4. Six cards, so the count fits. But both 1s need a 2, and there is only one 2. So `false`.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^4 cards | n² is 10^8, at the edge of what is comfortable. n log n is about 1.3 · 10^5. |
| 0 ≤ number ≤ 10^9 | No array indexed by the number. I need a map or a sort. |
| 1 ≤ groupSize ≤ n | A group can be a single card, or the whole hand. The cost must be fine for both. |

I write n for the number of cards, k for `groupSize`, and d for the number of different values in the hand.

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every card is used exactly once | If n is not divisible by k, the answer is `false` at once. |
| Equal cards are allowed, but not in the same group | I need the number of copies of each value. |
| The hand is in no order | Any solution that needs an order has to create it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I should not change the array | The statement says nothing about it. My solution only reads the hand. |
| The largest sum `number + k` fits in an `int` | It is at most 10^9 + 10^4, and an `int` goes up to about 2.1 · 10^9. |

### Edge cases I will keep in mind

- One card: `[5]`, k = 1.
- Groups of one card: `[7, 0, 7]`, k = 1. Always `true`.
- The whole hand is one group: `[4, 2, 1, 3]`, k = 4.
- n not divisible by k: `[1, 2, 3, 4, 5]`, k = 4.
- Several groups with the same start: `[1, 1, 2, 2]`, k = 2.
- Too few cards of a middle number: `[1, 1, 2, 3, 3, 4]`, k = 3.
- A gap: `[1, 2, 3, 4, 6, 7]`, k = 3.
- Numbers far apart: `[1000000000, 0, 1, 999999999]`, k = 2.

## 4. Think out loud: from first idea to best solution

> "I could take any card and try all groups that it can be part of. That's a search, exponential in bad cases. Then I notice that one card has no options: the smallest one. If I always continue with the smallest, there's nothing to search. First I find it by scanning, which is n squared. Then I keep the numbers sorted with their counts. At the end I ask whether I really need the smallest card, and I don't. That gives a version without sorting."

### Approach 1: Try every group for the next card (too slow)

#### What I say out loud

> "I take the first card that has no group yet. With groups of three, a 4 can be in 2–3–4, 3–4–5 or 4–5–6. I try each of them: take the cards, solve the rest of the hand, and put the cards back if that fails. It's correct because it tries everything, but the number of attempts can grow exponentially."

#### Intuition

Every card must end up in some group. A group of k consecutive numbers that contains the number v can start at v − k + 1, v − k + 2, …, or v. That makes k possibilities.

The method `deal` makes a promise: it says whether all cards that are still unused can be grouped. To answer, it forms one group and asks the same question about the smaller hand. (See [[a1-recursion|Recursion]].) Trying something, and undoing it if it leads nowhere, is called **backtracking**.

```mermaid title="The hand 4, 3, 1, 5, 2, 3 with groups of 3"
flowchart TD
    A["take the 4"] -->|"start at 2"| B["2-3-4, left: 1, 5, 3"]
    A -->|"start at 3"| C["3-4-5, left: 1, 2, 3"]
    A -->|"start at 4"| N["not tried any more"]
    B -->|"take the 1"| X["no group: the 2 is gone. Undo"]
    C -->|"take the 1"| D["1-2-3, nothing left: true"]
```

Notice the left branch. 2–3–4 is a legal group, and it still ruins the hand. The search only finds out one step later, and has to go back.

#### Algorithm

1. Find the first unused card. If there is none, return `true`.
2. For each start from v − k + 1 to v: look for an unused card for each of the k numbers.
3. If all k cards exist, mark them as used and call the method for the rest. If that returns `true`, return `true`.
4. Otherwise unmark the cards and try the next start. If no start works, return `false`.

#### Why it is correct

- **`true` is only returned for a real grouping.** Each group is made of k unused cards with consecutive numbers, and at the end no card is left.
- **A possible grouping is never missed.** In that grouping, the first unused card belongs to some group. This group has one of the k starts, so the search tries it. Then the same holds for the rest. Which of several equal cards is taken makes no difference.

If n is not divisible by k, the last group can never be filled, so the search ends with `false` by itself.

#### Dry run

`hand = [4, 3, 1, 5, 2, 3]`, k = 3. I leave out the starts for which the first card is already missing (−1 and 0 for the card 1).

| Card | Start | Cards taken | Used positions | What happens |
|---|---|---|---|---|
| 4 (position 0) | 2 | 2, 3, 4 | 0, 1, 4 | a full group, go deeper |
| 1 (position 2) | 1 | 1, but no 2 | 0, 1, 2, 4 | missing 2, put the 1 back |
| back at 4 | 2 | undone | none | the rest failed, put 2, 3, 4 back |
| 4 (position 0) | 3 | 3, 4, 5 | 0, 1, 3 | a full group, go deeper |
| 1 (position 2) | 1 | 1, 2, 3 | all six | a full group, go deeper |
| none left | | | | return `true` |

#### Java code

```java title="Approach 1: try every group for the next card (only for small hands)"
class Solution {
    public boolean isNStraightHand(int[] hand, int groupSize) {
        return deal(hand, new boolean[hand.length], groupSize);
    }

    /** Can all cards that are not used yet be put into groups? */
    private static boolean deal(int[] hand, boolean[] used, int groupSize) {
        int first = 0;
        while (first < hand.length && used[first]) {
            first++;
        }
        if (first == hand.length) {
            return true;                                 // every card has a group
        }
        for (int start = hand[first] - groupSize + 1; start <= hand[first]; start++) {
            int[] taken = new int[groupSize];            // the positions of this group's cards
            int count = 0;
            while (count < groupSize) {
                int at = find(hand, used, start + count);
                if (at < 0) {
                    break;
                }
                used[at] = true;
                taken[count++] = at;
            }
            if (count == groupSize && deal(hand, used, groupSize)) {
                return true;
            }
            while (count > 0) {
                used[taken[--count]] = false;            // undo: put the cards back
            }
        }
        return false;
    }

    /** The position of an unused card with this value, or -1. */
    private static int find(int[] hand, boolean[] used, int value) {
        for (int i = 0; i < hand.length; i++) {
            if (!used[i] && hand[i] == value) {
                return i;
            }
        }
        return -1;
    }
}
```

#### Time complexity

**Exponential.** There are n / k groups to form, and up to k starts for each: at most about k^(n/k) paths. Each attempt also scans the hand. How bad it is depends on the hand. I built one from many 3s, fewer 1s, 2s, 4s and 5s, and the useless cards 90, 91, 93 at the end. With 39 cards the method was called 128,821 times, with 48 cards 2,889,941 times.

#### Space complexity

**O(n) auxiliary space**: the array `used`, the recursion depth of at most n / k + 1, and k positions per level, which is n together.

#### The bridge to the next approach

> "The search goes wrong at the very first card. The 4 has three possible starts, and I cannot know which one is right. Is there a card with fewer options? The 1 had only one: it can't be in the middle or at the end of a group, because that group would need a 0. In general that's the smallest card. If I always deal with the smallest unused card, each step has exactly one option. Then there is nothing to undo."

### Approach 2: Always start with the smallest card

#### What I say out loud

> "In each round I scan for the smallest unused card. It has to be the first card of its group. So I look for the other k − 1 numbers and mark them. If one is missing, the answer is false, and I don't have to try anything else. That's n squared, about 10 to the 8 at most."

#### Intuition

Sort the cards in your mind and point at the leftmost one. Which group can it be in? Every group that contains it, but does not begin with it, would contain an even smaller card. There is no smaller card. So its group is known completely.

```text
left         1   2   3   3   4   5       smallest: 1 -> group 1-2-3
             ^---^---^
left                     3   4   5       smallest: 3 -> group 3-4-5
                         ^---^---^
left         nothing                     true
```

This is a **greedy** algorithm: it decides now and never takes the decision back. Usually that needs a proof that the choice is at least as good as others. Here the proof is even simpler: there are no others.

#### Algorithm

1. If n is not divisible by k, return `false`.
2. Repeat n / k times:
   - find the smallest unused card and call its number `start`;
   - for each number from `start` to `start + k − 1`, find an unused card and mark it. If there is none, return `false`.
3. Return `true`.

#### Why it is correct

Suppose the unused cards can be grouped. Let s be the smallest one. The group that contains s consists of k consecutive numbers, and none of them is smaller than s. So it is exactly s, s + 1, …, s + k − 1. The algorithm forms this group. The remaining cards can still be grouped, because they are the other groups of the same solution.

If a number is missing, the group of s cannot exist. Then no grouping exists, and `false` is right.

#### Dry run

`hand = [4, 3, 1, 5, 2, 3]`, k = 3. 6 is divisible by 3, so there are 2 rounds.

| Round | Smallest unused card | Group | Used positions afterwards |
|---|---|---|---|
| 1 | 1 (position 2) | 1, 2, 3 | 1, 2, 4 |
| 2 | 3 (position 5) | 3, 4, 5 | all six |

Returns `true`. The bad group 2–3–4 is never considered.

#### Java code

```java title="Approach 2: always start with the smallest card (O(n²))"
class Solution {
    public boolean isNStraightHand(int[] hand, int groupSize) {
        int n = hand.length;
        if (n % groupSize != 0) {
            return false;                                // the last group could not be full
        }
        boolean[] used = new boolean[n];
        for (int group = 0; group < n / groupSize; group++) {
            int smallest = -1;
            for (int i = 0; i < n; i++) {
                if (!used[i] && (smallest < 0 || hand[i] < hand[smallest])) {
                    smallest = i;
                }
            }
            int start = hand[smallest];                  // it must begin a group
            for (int value = start; value < start + groupSize; value++) {
                int at = 0;
                while (at < n && (used[at] || hand[at] != value)) {
                    at++;
                }
                if (at == n) {
                    return false;                        // no card for this place
                }
                used[at] = true;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n²) in the worst case.** Finding the smallest card costs n steps, n / k times. Finding a card for a place costs as many steps as its position in the hand, and each position is used once: together at most about n² / 2. For n = 10^4 and k = 1 the sum is about 1.5 · 10^8 simple steps, for large k about 5 · 10^7. At a rough 10⁸ steps per second this is one or two seconds at worst. It might pass, but I would not rely on it.

#### Space complexity

**O(n) auxiliary space** for the array `used`.

#### The bridge to the next approach

> "All the time goes into searching: the smallest card, and then each partner. Both questions are easy if the numbers are sorted. I also treat equal cards one by one, although they behave the same: if there are three 1s, all three must start a group. So I should store each number once, together with its count, in sorted order."

### Approach 3: Sorted counts (recommended)

#### What I say out loud

> "I count the cards in a TreeMap, which keeps its keys sorted. Then I go through the numbers from small to large. If c cards of the current number are left, each of them must begin a group, so I need c cards of each of the next k − 1 numbers too. I subtract c from all of them. If a count is too small, it's false. Each group is paid for by its own cards, so the total is about n map operations, n log n."

#### Intuition

Three cards with the number 1 go to three different groups, and all three groups start at 1. So handle them together: "I need three of each number from 1 to k".

```text
hand 1 1 2 2 3 3 3 4 5, groups of 3

number            1   2   3   4   5
cards             2   2   3   1   1
at 1: 2 groups   -2  -2  -2             two groups 1-2-3
left              0   0   1   1   1
at 2: 0 left                            nothing to do
at 3: 1 group            -1  -1  -1     one group 3-4-5
left              0   0   0   0   0     true
```

Notice that a count is only touched by groups that start at or before that number. When the walk reaches a number, everything smaller is already at 0. So whatever is left there is the smallest card now.

Some shorter rules sound right as well. I ran each of them:

| Rule | Hand, k = 3 | Right answer | The rule says | What goes wrong |
|---|---|---|---|---|
| Begin a group with the next card in input order | `[2, 1, 3]` | `true` | `false` | the 2 is not the start of its group |
| Sort, then cut into blocks of k | `[1, 2, 2, 3, 3, 4]` | `true` | `false` | the first block is 1, 2, 2; groups can overlap |
| n divisible by k, and no run of different numbers shorter than k | `[1, 1, 2, 3, 3, 4]` | `false` | `true` | it ignores the counts: two 1s, one 2 |

#### Algorithm

1. If n is not divisible by k, return `false`.
2. Count the cards per number in a `TreeMap`.
3. For each number `start` in ascending order, with c cards left:
   - if c = 0, go on;
   - for each number from `start` to `start + k − 1`: if fewer than c cards are left, return `false`. Otherwise subtract c.
4. Return `true`.

#### Why it is correct

**Invariant:** when the loop reaches the number `start`, all smaller numbers have a count of 0. The groups formed so far were forced: every valid grouping contains them.

- **It holds in the beginning:** there are no smaller numbers and no groups.
- **It stays true.** `start` is the smallest number that is left. By the argument of Approach 2, a card with this number can only be the first of its group. Equal cards are in different groups. So c cards mean exactly c groups from `start` to `start + k − 1`. The code removes these groups, and `start` drops to 0.
- **`false` is right:** c forced groups need c cards of each number. If one number has fewer, no grouping exists.
- **`true` is right:** at the end every count is 0, so every card is in a group.

**The 20-second version to say to the interviewer:**

> "Look at the smallest card that is left. It can't be in the middle or at the end of a group, since that would need a smaller card. So it must be the first, and its group is fixed. If there are c copies, there are c such groups. I never make a choice, so I can't make a wrong one. If a card for a forced group is missing, the answer is false."

#### Dry run

`hand = [4, 3, 1, 5, 2, 3]`, k = 3. The counts are 1:1, 2:1, 3:2, 4:1, 5:1.

| start | Cards left (c) | Action | Counts of 1, 2, 3, 4, 5 afterwards |
|---|---|---|---|
| 1 | 1 | one group 1–2–3 | 0, 0, 1, 1, 1 |
| 2 | 0 | skip | 0, 0, 1, 1, 1 |
| 3 | 1 | one group 3–4–5 | 0, 0, 0, 0, 0 |
| 4 | 0 | skip | unchanged |
| 5 | 0 | skip | unchanged |

Returns `true`.

And a hand that fails, `[1, 1, 2, 3, 3, 4]`: at start 1 there are 2 cards, so two groups are needed. The number 2 has only 1 card. 1 < 2, return `false`.

#### Java code

```java title="Approach 3: sorted counts (recommended)"
import java.util.TreeMap;

class Solution {
    public boolean isNStraightHand(int[] hand, int groupSize) {
        if (hand.length % groupSize != 0) {
            return false;                                // the last group could not be full
        }
        TreeMap<Integer, Integer> left = new TreeMap<>();   // value -> cards not in a group yet
        for (int card : hand) {
            left.merge(card, 1, Integer::sum);
        }
        // higherKey: the next larger number in the map, or null
        for (Integer start = left.firstKey(); start != null; start = left.higherKey(start)) {
            int groups = left.get(start);                // each of these cards must begin a group
            if (groups == 0) {
                continue;                                // all used by earlier groups
            }
            for (int value = start; value < start + groupSize; value++) {
                int have = left.getOrDefault(value, 0);
                if (have < groups) {
                    return false;
                }
                left.put(value, have - groups);          // the key exists, so only its count changes
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n log d) in the worst case**, with d ≤ n different numbers.

- Counting: n `merge` calls, O(log d) each.
- The inner loop looks like it could cost d · k. It does not. A start with c ≥ 1 uses up c · k ≥ k cards for its k steps. All starts together use at most n cards, so there are at most n steps. (A start that fails takes at most k ≤ n more steps, and then the method ends.)
- Each step is one `getOrDefault` and one `put`, O(log d) each. Walking to the next number costs one `get` and one `higherKey` per different number.

For n = 10^4 that is at most about 5 · 10^4 map operations of about 14 comparisons, some 7 · 10^5 steps. By the rough guide of 10⁸ simple steps per second, a few milliseconds.

#### Space complexity

**O(d) auxiliary space** for the map, at most n entries. The hand itself is not changed.

#### The bridge to the next approach

> "What is the sorting for? I use it to be sure that a card is the first of its group. But being the smallest of all is more than I need. A card is also forced to be a first card if no card with the number *one below* is left. The 6 in 1, 2, 3, 6, 7, 8 is not the smallest, but nobody can stand before it. That's a local question, and a hash map can answer it. So I can drop the order."

### Approach 4: Walk down to the start of the run

#### What I say out loud

> "I count the cards in a HashMap. For each card I walk down, 4, 3, 2, 1, as long as a card with the number one below is left. Where the walk ends, a group must begin. I clear groups from there upwards until my card's number is used up. Every number is cleared once, so it's O(n) expected."

#### Intuition

Think of the numbers as steps of a staircase with gaps. Stand on any step and go down until the next lower step is missing. You stand at the bottom of a **run**. The card there has no predecessor, so it must start a group.

```text
card 4:   walk down 4 -> 3 -> 2 -> 1, stop: there is no 0

number      1   2   3   4   5
cards       1   1   2   1   1
start 1    -1  -1  -1                    then move up: 2 has 0 left
start 3            -1  -1  -1            then 4 has 0 left: done
```

After the numbers from the bottom up to the card are all at 0, they never have to be visited by a walk again.

The same trick, "begin only where there is no predecessor", solves [[nc-longest-consecutive-sequence|Longest Consecutive Sequence]].

#### Algorithm

1. If n is not divisible by k, return `false`. Count the cards in a `HashMap`.
2. For each card of the hand:
   - set `start` to the card's number, and lower it while a card with number `start − 1` is left;
   - for each `start` up to the card's number: if c > 0 cards are left, subtract c from the k numbers beginning there, or return `false` if one has too few.
3. Return `true`.

#### Why it is correct

- **Every group is forced.** When the walk stops, no card with number `start − 1` is left. So a card with number `start` can only be the first of its group. After its count is 0, the same is true for `start + 1`, and so on.
- **All cards get a group.** After the loop body has run for a card, the count of its number is 0. Every number in the map belongs to some card, so at the end all counts are 0.

The groups are the same ones as in Approach 3. Only the order in which they are found is different.

#### Dry run

`hand = [4, 3, 1, 5, 2, 3]`, k = 3.

| Card | Walk down to | Groups formed | Counts of 1, 2, 3, 4, 5 afterwards |
|---|---|---|---|
| 4 | 1 (three steps) | at 1: one 1–2–3; at 2: none left; at 3: one 3–4–5; at 4: none left | 0, 0, 0, 0, 0 |
| 3 | 3 | none left | unchanged |
| 1 | 1 | none left | unchanged |
| 5 | 5 | none left | unchanged |
| 2 | 2 | none left | unchanged |
| 3 | 3 | none left | unchanged |

Returns `true`. The first card did all the work.

#### Java code

```java title="Approach 4: walk down to the start of the run"
import java.util.HashMap;
import java.util.Map;

class Solution {
    public boolean isNStraightHand(int[] hand, int groupSize) {
        if (hand.length % groupSize != 0) {
            return false;                                // the last group could not be full
        }
        Map<Integer, Integer> left = new HashMap<>();    // value -> cards not in a group yet
        for (int card : hand) {
            left.merge(card, 1, Integer::sum);
        }
        for (int card : hand) {
            int start = card;
            while (left.getOrDefault(start - 1, 0) > 0) {
                start--;                                 // walk down to a card without a predecessor
            }
            for (; start <= card; start++) {
                int groups = left.getOrDefault(start, 0);
                if (groups == 0) {
                    continue;
                }
                for (int value = start; value < start + groupSize; value++) {
                    int have = left.getOrDefault(value, 0);
                    if (have < groups) {
                        return false;
                    }
                    left.put(value, have - groups);
                }
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n) expected, assuming hash codes spread well.**

- Counting takes n map operations.
- The walks: a walk goes over numbers that still have cards. When the loop for this card ends, all of them are at 0, and counts never grow. So each number is walked over at most once, d steps in total. Each card adds one more check that ends its walk.
- The groups take at most n steps, as in Approach 3.

If many keys fall into the same bucket, a map operation can cost more, up to O(d). Current Java versions turn large buckets into trees, which limits this to about O(log d) for `Integer` keys. That is how the implementation works today, not a promise of `HashMap`.

#### Space complexity

**O(d) auxiliary space** for the map.

## 5. Comparison table

n = number of cards, at most 10^4. k = `groupSize`. d = number of different values, at most n.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every group for the next card | exponential on bad hands | about k^(n/k) paths | O(n) |
| 2. Always start with the smallest card | O(n²) | O(n²) | O(n) |
| 3. Sorted counts | O(n log d) | O(n log d) | O(d) |
| 4. Walk down to the start of the run | O(n), if hash codes spread well | O(n · d) if all keys collide; about O(n log d) with today's Java | O(d) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every group for the next card | Needs no insight; works for any kind of group | Exponential | As a judge for small tests, or if groups have no smallest card to begin with |
| 2. Always start with the smallest card | Has the key idea already; only an array | Quadratic | As a spoken step on the way |
| 3. Sorted counts | Short; the proof is two sentences; guaranteed bound | Needs a sorted map | The answer |
| 4. Walk down to the start of the run | Linear, no order needed | The cost argument is harder; the bound is only expected | If the interviewer asks for better than n log n |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, its bound is guaranteed, and its proof fits into two sentences.

**Is it optimal?** Not in the number of steps: Approach 4 is linear on average. In the worst case a correct algorithm must look at essentially every card, since one changed card can change the answer. So O(n) cannot be beaten. For 10^4 cards the factor log d is at most about 14, and a `HashMap` operation has its own costs. The difference does not matter here.

**When another one is better in practice:**

- Many millions of cards: Approach 4 saves the sorted order.
- All numbers lie in a small range, such as 1 to 13: use a plain array of counts and Approach 3's loop. That is O(n + range), with no map.

**When to stop:** after Approach 3 with its proof. Mention Approach 4 in one sentence: "a card also starts a group if its predecessor is gone, so a hash map is enough." Write it only if asked.

## 7. Interview script: code it and test it

### What I say while coding

> "First the cheap check: if the number of cards isn't divisible by the group size, it's false. The loop would find that out as well, but this makes it visible."

> "`merge(card, 1, Integer::sum)` counts. The TreeMap keeps the numbers in ascending order."

> "`groups` is the number of cards that are left for this number. I read it before the inner loop, because the inner loop sets it to 0."

> "Missing numbers count as 0, so I use `getOrDefault`. A plain `get` would return null."

> "I walk with `firstKey` and `higherKey`, from each number to the next larger one. So no iterator is open while I write the new counts with `put`."

### Testing out loud

**Normal case:** `[4, 3, 1, 5, 2, 3]`, k = 3. One group at 1, one group at 3, all counts 0. `true`. Correct.

**One card:** `[5]`, k = 1. One group with one card. `true`. Correct.

**Groups of one card:** `[7, 0, 7]`, k = 1. At 0: one group. At 7: two groups. The inner loop only touches the number itself. `true`. Correct.

**The whole hand is one group:** `[4, 2, 1, 3]`, k = 4. At 1: one group that uses 1, 2, 3 and 4. The others have 0 left. `true`. Correct.

**Not divisible:** `[1, 2, 3, 4, 5]`, k = 4. 5 mod 4 is 1. `false` at once. Correct.

**Several groups with the same start:** `[1, 1, 2, 2]`, k = 2. At 1: two groups, 2 cards of the number 2 are there. All 0. `true`. Correct.

**Too few cards of a middle number:** `[1, 1, 2, 3, 3, 4]`, k = 3. At 1: two groups, but only one 2. `false`. Correct.

**A gap:** `[1, 2, 3, 4, 6, 7]`, k = 3. At 1: one group. At 4: one group needs a 5, and there are 0. `false`. Correct.

**Numbers far apart:** `[1000000000, 0, 1, 999999999]`, k = 2. At 0: 0–1. At 999999999: the group with 1000000000. `true`. Only four keys are visited, so the large distance costs nothing. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | All cards used, equal cards, no order |
| Example by hand | 3 min | The hand 4, 3, 1, 5, 2, 3; show that 2–3–4 is a bad group |
| Correct but slow | 3 min | Try every group; say that it is exponential |
| Find the rule | 5 min | Which card has no choice? The smallest |
| Prove it | 2 min | Two sentences |
| Code | 6 min | Counts, outer loop, inner loop |
| Trace | 5 min | Normal case, two equal cards, a gap |
| Challenges and follow-ups | the rest, about 18 min | Cost of the inner loop, without sorting, return the groups |

**Where the time should go:** into the sentence "the smallest card has no choice", and into the cost of the inner loop. The code is short.

**If you get stuck:**

1. Take real scraps of paper and watch your hands. Most people sort first and start on the left.
2. Ask for each card: in how many ways can it be used? Look for the card with the fewest ways.
3. If the counting confuses you, write Approach 2. It has the same idea without counts. Then say how you would speed it up.
4. If you doubt a rule, test it on `[1, 1, 2, 3, 3, 4]` and on `[1, 2, 2, 3, 3, 4]`. They break most of the shortcuts.

## 9. Interviewer challenges

### About the rule

#### How do you know that greedy works here?

**What they are testing:** whether you can prove a greedy choice, or only believe in it.

**How to reason:** look at the smallest card and list the groups that could contain it.

**What I say:** "A group with the smallest card s can't contain anything below s, because no such card is left. So the group starts at s, and it is s to s + k − 1. That isn't the best of several choices. It's the only one. So if a grouping exists, it contains my group, and I can take it out and repeat."

**Nuance:** in most greedy problems you must show that your choice is as good as others, with an exchange argument, as in [[nc-non-overlapping-intervals|Non Overlapping Intervals]]. Here you show that there are no others. This is a stronger statement: the grouping is even unique, up to swapping equal cards.

#### Could you start with the largest card instead?

**What they are testing:** whether you understood the reason, or only learned the rule.

**How to reason:** mirror the argument. What role must the largest card have?

**What I say:** "Yes. The largest card must be the *last* of its group, for the same reason. I'd go through the numbers from large to small and subtract from the k − 1 numbers below. What doesn't work is starting in the middle, because such a card can have several roles."

**Nuance:** Approach 4 shows the general form. A card is forced as soon as one of its two neighbours in number is gone.

### About the cost

#### You have a loop of length k inside a loop over all numbers. Why isn't that O(n · k)?

**What they are testing:** whether you can count work across loops instead of multiplying loop bounds.

**How to reason:** ask who pays for the inner loop. It only runs if at least one card is left, and it removes at least one card per step.

**What I say:** "The inner loop runs only for numbers that still have cards. In its k steps it takes at least k cards out of the hand. There are n cards, so all inner loops together have at most n steps. For k = n there's one long inner loop. For k = 1 there are up to n short ones."

**Nuance:** this only holds because of the `continue` for numbers with 0 cards left. Without it, the inner loop would run for every number and subtract 0: d · k steps, which is 5 · 10^7 for d = n and k = n / 2. It would also call `put` for numbers that do not exist. Each of them becomes a new key, and the walk visits it too. When I removed the line, the main example had already visited 1,000 numbers when I stopped it.

#### Why do you walk with `higherKey` and not with a for-each loop over the map?

**What they are testing:** knowledge of Java's collections.

**How to reason:** think about what happens to an iterator if the map changes under it.

**What I say:** "I change the map while I walk through it. A for-each loop has an iterator, and it throws a `ConcurrentModificationException` at its next step if a key was added or removed. With `higherKey` I ask the map again each time, so any change is fine. Each call costs log d."

**Nuance:** in the standard Java library, a `put` that only changes the value of an existing key does not disturb the iterator. So a for-each loop over `entrySet()` is correct there as well. It depends on that rule, though: the library that runs this page's programs in your browser counts such a `put` as a change and throws the exception. Keys that reach 0 can stay in the map, since the walk skips them.

## 10. Follow-up questions the interviewer might ask

**"Return the groups."**
At each start, add the group `start … start + k − 1` to a list c times. The grouping is unique up to equal cards. Same time, O(n log d), and O(n) space for the output.

**"The cards arrive one by one, already sorted, and you may not store them all."**
Go through the numbers with their counts. Keep a queue of open groups as pairs (start, number of groups), and the total number of open groups. A new number must have at least as many cards as there are open groups. The extra cards open new groups. Groups that reach length k leave the queue. If a number is skipped while groups are open, return `false`. O(n) time, and O(k) space, since only the last k − 1 starts can be open. (See [[a5-queue|Queues]].)

**"Not all cards have to be used. What is the largest number of full groups?"**
Still from small to large. At each number v, form as many groups v … v + k − 1 as the cards allow: the minimum of the k counts. Cards that are left at v can never be used later, so nothing is lost by using them now. The minimum costs k steps per number: O(n log d + d · k) time, O(d) space.

**"The cards have suits, and a group must have one suit."**
Groups of different suits do not share cards. So count per suit, and run the same check for each suit. O(n log d) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Starting with whatever card comes first.** For `[2, 1, 3]` and k = 3 this looks for 2–3–4 and returns `false`. The answer is `true`.
- **Sorting and cutting into blocks.** The groups may overlap in their numbers. `[1, 2, 2, 3, 3, 4]` gives the blocks 1, 2, 2 and 3, 3, 4, and the wrong answer `false`.
- **Forgetting the counts.** `[1, 1, 2, 3, 3, 4]` has six cards and the run 1–2–3–4. A check for divisibility and gaps returns `true`. The answer is `false`.
- **Saying O(n · k)** because there are two nested loops. Count the cards that the inner loop removes.

### Implementation mistakes

> [!MISTAKE] Handling only one copy of each number
> If the code forms one group per number instead of c groups, `[1, 1, 2, 2]` with k = 2 returns `false`. After one group 1–2, the walk goes on to the 2 and looks for a 3. The second 1 is never visited again.

- **Using a `HashMap` in Approach 3.** Its order is not sorted. `[15, 16]` with k = 2 returned `false` when I tried it: the number 16 came first and looked for a 17. The main example `[4, 3, 1, 5, 2, 3]` still returned `true`, because small numbers happen to come out in ascending order.
- **`left.get(value)` without a default.** For `[1, 2, 3, 4, 6, 7]` and k = 3 there is no key 5. `get` returns `null`, and unboxing it throws a `NullPointerException`.
- **Removing keys inside a for-each loop over the map.** The main example ends with a `ConcurrentModificationException`.
- **An array indexed by the number.** Numbers go up to 10^9. An `int` array of that length needs about 4 GB.

## 12. Pattern recognition

**The pattern:** find the element that has only one option, do what is forced, remove it, repeat. For runs of consecutive numbers this is the smallest element that is left.

**Signals in the problem statement:**

- Everything must be used exactly once, and the parts have a rigid shape.
- "Consecutive" numbers, and the order of the input does not matter.
- Equal elements are allowed: think of counts, not of single elements.

**Related problems in this list:**

- [[nc-longest-consecutive-sequence|Longest Consecutive Sequence]]: also begins only where there is no predecessor, with a hash set.
- [[nc-lemonade-change|Lemonade Change]]: counts of few values, and a choice that is safe because of how the values can be used.
- [[nc-partition-labels|Partition Labels]]: cuts a sequence into parts, where each part is forced by its first letter.
- [[cses-missing-coin-sum|Missing Coin Sum]]: sorted order, and the smallest unused value decides.
- [[nc-task-scheduler|Task Scheduler]]: counts of equal items, with an argument about what is unavoidable.

**Takeaway:** before you search through options, look for the element that has no options. Start there.

## 13. 60-second revision card

**Key insight:** the smallest card left must be the first card of its group. So its group is fixed, and c equal smallest cards mean c equal groups.

**Invariant:** when the walk reaches a number, all smaller numbers are used up, and all groups so far were forced.

**Complexity:** O(n log d) time, O(d) space. With a hash map and a walk to the start of each run: O(n) expected.

**Code skeleton:**

```java title="Hand of Straights: sorted counts" fragment="public boolean isNStraightHand(int[] hand, int groupSize)"
TreeMap<Integer, Integer> left = new TreeMap<>();
for (int card : hand) left.merge(card, 1, Integer::sum);
for (Integer start = left.firstKey(); start != null; start = left.higherKey(start)) {
    int groups = left.get(start);                  // all of them must start here
    for (int v = start; groups > 0 && v < start + groupSize; v++) {
        int have = left.getOrDefault(v, 0);
        if (have < groups) return false;
        left.put(v, have - groups);
    }
}
return true;
```

The skeleton leaves out the check `n % groupSize`. If n is not divisible, some group misses a card, and the loop returns `false` as well.

**Main traps:**

- Counts matter, not only which numbers exist.
- Subtract the whole count c, not 1.
- `TreeMap`, not `HashMap`, if the proof uses "smallest".
- `getOrDefault` for missing numbers.
- The inner loops cost n steps together, not n · k.

**What to say in one breath:** "The smallest card can't have anything before it, so it starts a group, and that group is fixed. I count the cards in a TreeMap and go up: c cards left at a number means c groups starting there, so I subtract c from the next k numbers. If one has too few, it's false. Every step of the inner loop removes a card, so it's n log n."
