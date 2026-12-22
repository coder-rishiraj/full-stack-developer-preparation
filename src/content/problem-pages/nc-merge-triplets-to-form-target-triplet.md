---
problemId: nc-merge-triplets-to-form-target-triplet
title: Merge Triplets to Form Target Triplet
source: neetcode
sourceUrl: https://leetcode.com/problems/merge-triplets-to-form-target-triplet/
difficulty: medium
patterns: [greedy, arrays]
relatedLessons: [a10-local-vs-global, a10-sorting-greedy, a9-subsets, a14-deriving-optimization]
companies: []
timeToSolve: 20
---

## 1. Problem restatement

You get a list of triplets. Each one has three numbers. You also get a target triplet.

There is one operation. Choose two different triplets of the list. Compare them place by place, and write the larger number of each place into the second one. For example, `[2, 5, 3]` and `[1, 7, 5]` turn the second one into `[2, 7, 5]`. The first one stays as it is.

You may do this as often as you like, also not at all. Return `true` if the target can appear as one of the triplets in the list, and `false` if it cannot.

**Example 1**

- Input: `triplets = [[2, 5, 3], [1, 8, 4], [1, 7, 5]]`, `target = [2, 7, 5]`
- Output: `true`
- Why: use the first and the last triplet. The larger numbers are 2, 7 and 5. That is the target.

**Example 2**

- Input: `triplets = [[3, 4, 5], [4, 5, 6]]`, `target = [3, 2, 5]`
- Output: `false`
- Why: the target has a 2 in the middle. No triplet has a 2 there, and no operation creates a new number.

**Example 3**

- Input: `triplets = [[2, 5, 3], [2, 3, 4], [1, 2, 5], [5, 2, 3]]`, `target = [5, 5, 5]`
- Output: `true`
- Why: the first triplet has the 5 in the middle, the third has it at the end, and the last has it at the front. All three together give the target.

**What the problem statement guarantees**

- There are between 1 and 10^5 triplets.
- Every triplet and the target have exactly three numbers.
- All numbers lie between 1 and 1000.

## 2. Practice first: try it before reading on

If you have not solved this problem yourself yet, stop here. The statement sounds as if you had to search for a sequence of operations. The solution is much shorter than that. The work is to see why.

**How to practise**

1. Set a timer for 20 minutes and talk out loud.
2. Do three operations on paper. Watch one place of one triplet. In which direction can its number change?
3. Take `[[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]` with the target `[5, 6, 7]`. Which triplet must you never use, and why?
4. Remove the last triplet of this example. What changes?
5. Write one sentence that explains why the order of the operations does not matter.

Open a hint only after some minutes without progress.

> [!HINT] Hint 1: a small nudge
> A number in a triplet can grow, but it can never become smaller again. What does that mean for a triplet with a number that is already larger than the target's number in that place?

> [!HINT] Hint 2: the kind of tool you need
> Put the triplets that can only do harm aside. Now suppose you merge all the others together, without choosing. Could the result be too large anywhere?

> [!HINT] Hint 3: almost the whole plan
> Skip each triplet that is larger than the target in at least one place. For the others, note in which places they are equal to the target. The answer is true if each of the three places was matched at least once. Explain why using all allowed triplets can never be worse than using only some of them.

**Check yourself before revealing the walkthrough**

- [ ] `[[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]` with target `[5, 6, 7]` gives true
- [ ] The same list without its last triplet gives false
- [ ] `[[3, 4, 5]]` with target `[3, 4, 5]` gives true, with no operation at all
- [ ] I can say what a list of operations produces in the end, without the operations
- [ ] I can explain why it is safe to use every allowed triplet

## 3. Interview script: understand the problem (≈3 min)

The operation is described with indices and an update. Translate it into plain words first, and check what an operation can do and what it cannot do.

**Me:** I choose two different triplets, take the maximum in each place, and store it in one of them. The other one stays in the list?

**Interviewer:** Yes. Only one of them is updated.

**Me:** So the number of triplets never changes, and I can use the same triplet again later.

**Interviewer:** Right.

**Me:** Can I take the maximum for one place only, for example only the first number?

**Interviewer:** No. All three places are merged at the same time.

**Me:** That's the hard part, then. A triplet may bring a number that I want, and also one that is too large. And the target must appear as one complete triplet in the list?

**Interviewer:** Yes, as one element.

**Me:** If it's in the list from the beginning, the answer is true without any operation?

**Interviewer:** Yes.

**Me:** How many triplets, and how large are the numbers?

**Interviewer:** Up to 10^5 triplets, numbers from 1 to 1000.

**Me:** So looking at all pairs is too slow, and certainly all sequences of operations. An example: target `[5, 6, 7]`.

```text
target        5   6   7

[5, 2, 3]     5   .   .        useful for the first place
[1, 6, 4]     .   6   .        useful for the second place
[5, 9, 7]     5   9!  7        9 is larger than 6: harmful
[4, 1, 7]     .   .   7        useful for the third place
```

**Me:** The third triplet looks good, because it has the 5 and the 7. But it has a 9 in the middle. Once a 9 is in there, no operation makes it smaller. So I can't use it. The other three together give 5, 6, 7. The answer is true. Without the last triplet it would be false, because then only the harmful one has a 7.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, for n triplets | One pass is fine. Pairs are already 5 · 10^9, too many. |
| Exactly three numbers per triplet | The number of places is a constant. Three yes-or-no notes are enough. |
| 1 ≤ all numbers ≤ 1000 | No zeros and no negative numbers. So 0 can stand for "nothing merged yet". |
| The operation takes the maximum | Numbers never become smaller. That is the key property. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All three places are merged together | I can't pick single numbers. A triplet is used as a whole or not at all. |
| A triplet can be used many times | No bookkeeping about which ones are used up. |
| No operation is needed if the target is there already | No special case should be necessary for it. I will test that. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The input should not be changed | The statement speaks of updates, but it asks only for yes or no. I do not carry out the operations on the caller's data. |
| No rows are null | The constraints say that each row has three numbers. I add no check. |

### Edge cases I will keep in mind

- One triplet that is the target: `[[3, 4, 5]]` with target `[3, 4, 5]` is true.
- One triplet that is too small in one place: `[[3, 4, 4]]` with the same target is false.
- One triplet that is too large in one place: `[[3, 4, 6]]` with the same target is false.
- The needed number occurs only in a harmful triplet: `[[5, 2, 3], [1, 6, 4], [5, 9, 7]]` with target `[5, 6, 7]` is false.
- Many matches, but all in the same place: `[[3, 1, 1], [3, 1, 1], [3, 1, 1]]` with target `[3, 4, 5]` is false.
- The limits of the numbers: `[[1000, 1, 1], [1, 1, 1000]]` with target `[1000, 1, 1000]` is true.

## 4. Think out loud: from first idea to best solution

> "First I get rid of the operations: what comes out in the end is the maximum over some group of triplets. So I could try all groups, exponential. Then: three places, so at most three triplets matter, that's cubic. And then I see that I can decide about each triplet alone: it's harmful or it isn't. After that there's nothing left to choose."

### Approach 1: Try every group of triplets (too slow)

#### What I say out loud

> "The order of the operations doesn't matter for a maximum. Every triplet that I can produce is the place-by-place maximum of some group of the original triplets. So I try every group: for each triplet I either take it or leave it, and at the end I compare with the target. That's 2 to the n groups, so only for tiny inputs."

#### Intuition

First, remove the operations from the problem. Two facts are needed.

- **Every triplet that ever stands in the list is the maximum over a group of originals.** At the start, each one is a group of one. An operation joins two groups, and the maximum of two maximums is the maximum of the joined group.
- **Every group can be produced.** Choose one member and merge all the other members into it, one after the other.

So the question is: is there a group whose maximum is the target? A list of n triplets has 2ⁿ - 1 groups with at least one member. The lesson [[a9-subsets|Subsets]] shows how to list them with one yes-or-no decision per element.

This is the search for Example 1. A node shows the maximum so far.

```mermaid title="All calls for [2, 5, 3], [1, 8, 4], [1, 7, 5] with target [2, 7, 5]"
flowchart TD
    A["0, 0, 0"] -->|"take [2, 5, 3]"| B["2, 5, 3"]
    B -->|"take [1, 8, 4]"| C["2, 8, 4"]
    B -->|"leave [1, 8, 4]"| D["2, 5, 3"]
    C -->|"take [1, 7, 5]"| E["2, 8, 5: no"]
    C -->|"leave [1, 7, 5]"| F["2, 8, 4: no"]
    D -->|"take [1, 7, 5]"| G["2, 7, 5: the target"]
```

Notice the node `2, 8, 4`. The 8 is larger than the target's 7. Everything below this node is lost, but the search looks at it anyway.

#### Algorithm

`search(i, a, b, c)`, where a, b, c is the maximum of the group so far:

1. If i = n, return whether (a, b, c) is the target.
2. Take triplet i: search on with the maximum of (a, b, c) and the triplet. If that finds the target, return true.
3. Leave triplet i: search on with (a, b, c).

Begin with `search(0, 0, 0, 0)`.

#### Why it is correct

The search tries every group once, and by the two facts above the groups are exactly what the operations can produce. The empty group has the maximum (0, 0, 0). It can never be equal to the target, because all numbers in the target are at least 1.

#### Dry run

`triplets = [[2, 5, 3], [1, 8, 4], [1, 7, 5]]`, `target = [2, 7, 5]`

| Step | Group | Maximum | Result |
|---|---|---|---|
| 1 | all three | 2, 8, 5 | not the target; go back and leave the third |
| 2 | first and second | 2, 8, 4 | not the target; go back and leave the second |
| 3 | first and third | 2, 7, 5 | the target: return `true` |

7 calls. "Going back" needs no undo step here. The maximum is passed on as three parameters, so each call has its own.

#### Java code

```java title="Approach 1: try every group of triplets (only for small n)"
class Solution {
    public boolean mergeTriplets(int[][] triplets, int[] target) {
        return search(triplets, target, 0, 0, 0, 0);
    }

    /** (a, b, c) is the maximum of the group chosen from the triplets before i. */
    private static boolean search(int[][] triplets, int[] target, int i, int a, int b, int c) {
        if (i == triplets.length) {
            return a == target[0] && b == target[1] && c == target[2];
        }
        int[] t = triplets[i];
        return search(triplets, target, i + 1, Math.max(a, t[0]), Math.max(b, t[1]), Math.max(c, t[2]))
                || search(triplets, target, i + 1, a, b, c);   // leave triplet i out
    }
}
```

#### Time complexity

**O(2ⁿ) in the worst case**, for n triplets. If the answer is false, both decisions are tried for every triplet. I counted 2,047 calls for 10 triplets and 2,097,151 for 20. That is 2ⁿ⁺¹ - 1. For 10^5 triplets this is hopeless.

#### Space complexity

**O(n) auxiliary space** for the call stack, with a depth of n + 1. When I tried 100,000 triplets with Java's default settings, it ended with a `StackOverflowError`. The time rules this version out long before.

#### The bridge to the next approach

> "How many triplets does a good group need? The target has three places. For each place, some member of the group must have exactly the target's number. If I keep one such member for each place, that's at most three. The other members only add risk. So I don't need all groups, only those with up to three members."

### Approach 2: At most three triplets (too slow)

#### What I say out loud

> "If a group works, then I can shrink it to three members: one that provides the first number, one for the second, one for the third. The maximum can't grow when I remove members, and the three numbers are still there. So I try all combinations of three, where the same triplet may be used more than once. That's n cubed over six."

#### Intuition

The maximum of a place comes from one member. The other members do not change it. So in a working group, look who provides each number:

```text
group that works            keep one provider per place

[5, 2, 3]   5  .  .    -->  [5, 2, 3]   for the 5
[1, 6, 4]   .  6  .    -->  [1, 6, 4]   for the 6
[4, 1, 7]   .  .  7    -->  [4, 1, 7]   for the 7
[2, 2, 2]   .  .  .         not needed
```

It can also be fewer than three. In Example 1, `[1, 7, 5]` provides two numbers. To cover these cases, the three indices may be equal: i ≤ j ≤ k.

Two are not enough in general. In the drawing, each of the three numbers comes from a different triplet.

#### Algorithm

1. For all i ≤ j ≤ k: compute the maximum of the three triplets in each place.
2. If it is the target, return true.
3. If no combination works, return false.

#### Why it is correct

- **A yes is real:** the combination is a group, so it can be produced.
- **A no is real:** suppose some group works. For each place, choose a member with the target's number there. These up to three members form a smaller group. Its maximum is at least the target, since the three numbers are in it. And it is at most the target, since it is part of the working group. So it is equal, and the loops try it.

#### Dry run

`triplets = [[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]`, `target = [5, 6, 7]`

| i, j, k | Maximum | Is it the target? |
|---|---|---|
| 0, 0, 0 | 5, 2, 3 | no |
| 0, 0, 1 | 5, 6, 4 | no |
| 0, 0, 2 | 5, 9, 7 | no |
| 0, 0, 3 | 5, 2, 7 | no |
| 0, 1, 1 | 5, 6, 4 | no |
| 0, 1, 2 | 5, 9, 7 | no |
| 0, 1, 3 | 5, 6, 7 | yes, return `true` |

#### Java code

```java title="Approach 2: at most three triplets (only for small n)"
class Solution {
    public boolean mergeTriplets(int[][] triplets, int[] target) {
        int n = triplets.length;
        for (int i = 0; i < n; i++) {
            for (int j = i; j < n; j++) {        // equal indices: fewer than three triplets
                for (int k = j; k < n; k++) {
                    if (maxIsTarget(triplets[i], triplets[j], triplets[k], target)) {
                        return true;
                    }
                }
            }
        }
        return false;
    }

    /** True if the maximum of the three triplets is the target in every place. */
    private static boolean maxIsTarget(int[] a, int[] b, int[] c, int[] target) {
        for (int place = 0; place < 3; place++) {
            if (Math.max(a[place], Math.max(b[place], c[place])) != target[place]) {
                return false;
            }
        }
        return true;
    }
}
```

#### Time complexity

**O(n³) in the worst case.** There are n(n + 1)(n + 2) / 6 combinations. For n = 500 I counted 20,958,500. For n = 10^5 it would be about 1.7 · 10^14, which is far too slow by the rough guide of 10⁸ simple steps per second.

#### Space complexity

**O(1) auxiliary space**.

#### The bridge to the next approach

> "The three loops choose the providers together, because they could disturb each other: the triplet with the 7 could bring a 9 into the middle. When does that happen? Only if a triplet has a number that is larger than the target. And I can see that by looking at this triplet alone. So I throw these out first. What is left can never disturb anybody. Then I can look for each provider separately, or for all three at the same time in one pass."

### Approach 3: Skip harmful triplets, then check the three places (recommended)

#### What I say out loud

> "A triplet that is larger than the target in some place can never be used, because the maximum never goes down again. I skip those. All the others are at most the target in every place. So merging them all can't produce anything too large. So I use them all, and the only question is whether each place reaches the target's number. For that, some allowed triplet must have exactly this number. Three yes-or-no notes, one pass."

#### Intuition

There are only two kinds of triplets.

```mermaid title="The decision for each triplet"
flowchart TD
    A["next triplet"] --> B{"larger than the target in some place?"}
    B -->|yes| C["harmful: skip the whole triplet"]
    B -->|no| D["allowed: use it"]
    D --> E["mark each place where it is equal to the target"]
    C --> F{"more triplets?"}
    E --> F
    F -->|yes| A
    F -->|no| G["true if all three places are marked"]
```

Notice that there is no choice in it. Whether a triplet is harmful depends only on the triplet and on the target, not on what was used before.

This is a **greedy** method in a mild form: it takes everything that is allowed, and never takes anything back. Three shorter rules sound reasonable and are wrong:

| Rule | Input, target | Right answer | The rule returns | What goes wrong |
|---|---|---|---|---|
| Each target number occurs somewhere in its place | `[[5, 2, 3], [1, 6, 4], [5, 9, 7]]`, `[5, 6, 7]` | false | true | the 7 comes only together with a 9 |
| Merge everything and compare | `[[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]`, `[5, 6, 7]` | true | false | the harmful triplet gives 5, 9, 7 |
| Try all pairs | the same as above | true | false | three triplets are needed |

I ran all three on these inputs.

#### Algorithm

1. Make three notes: `first`, `second`, `third`, all false.
2. For each triplet `[a, b, c]`:
   - if a, b or c is larger than the target's number in its place, skip the triplet;
   - otherwise, set the note of each place where the number is equal to the target's number.
3. Return true if all three notes are true.

#### Why it is correct

**A harmful triplet can never be part of a solution.** If one member of a group has a number that is too large, then the maximum of the group is too large in this place. No other member can lower it.

**Using all allowed triplets does no harm.** Each of them is at most the target in every place. So the maximum of all of them is at most the target too. Compare any working group with the group of *all* allowed triplets. The working group has only allowed members, so it is part of the large group. Adding members can only raise the maximum, and it cannot rise above the target. So the large group gives the target as well.

**So one group decides:** if any group works, the group of all allowed triplets works. Its maximum is equal to the target in a place exactly if one of the allowed triplets has the target's number there. That is what the three notes store.

This is a small exchange argument: replace any solution by the largest possible one, and nothing gets worse. (See [[a10-local-vs-global|Local vs Global Optimum]].)

**The 20-second version to say to the interviewer:**

> "The maximum never goes down. So a triplet that is too large in one place is useless, in any order. All the others are at most the target everywhere, so I can merge them all without going over. The result is the target if and only if each place is matched by at least one allowed triplet. So one pass and three flags."

#### Dry run

`triplets = [[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]`, `target = [5, 6, 7]`

| Triplet | Larger anywhere? | Equal in | first | second | third |
|---|---|---|---|---|---|
| [5, 2, 3] | no | place 1 | true | false | false |
| [1, 6, 4] | no | place 2 | true | true | false |
| [5, 9, 7] | yes, 9 > 6: skip | not looked at | true | true | false |
| [4, 1, 7] | no | place 3 | true | true | true |

All three are true. Return `true`.

#### Java code

```java title="Approach 3: skip harmful triplets, then check the three places (recommended)"
class Solution {
    public boolean mergeTriplets(int[][] triplets, int[] target) {
        boolean first = false, second = false, third = false;
        for (int[] t : triplets) {
            if (t[0] > target[0] || t[1] > target[1] || t[2] > target[2]) {
                continue;                        // too large somewhere: it can never be used
            }
            first |= t[0] == target[0];          // allowed: which places does it match?
            second |= t[1] == target[1];
            third |= t[2] == target[2];
        }
        return first && second && third;
    }
}
```

`first |= x` means `first = first || x` here: once a note is true, it stays true.

#### Time complexity

**O(n) in every case**: one pass with at most six comparisons per triplet, so at most 600,000 for n = 10^5. That is far below the rough 10⁸ simple steps per second.

It is optimal in order of growth. In the worst case, essentially every triplet has to be read: the only one with a needed number could be the last one you look at.

#### Space complexity

**O(1) auxiliary space**: three flags. The input is not changed.

## 5. Comparison table

n = number of triplets, at most 10^5. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every group of triplets | O(2ⁿ) | O(2ⁿ) | O(n), with a recursion depth of n + 1 |
| 2. At most three triplets | O(n³) | O(n³) | O(1) |
| 3. Skip harmful triplets, then check the three places | O(n) | O(n) | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every group of triplets | Follows from the meaning of the operation | Exponential | As the baseline, and to test other ideas on small inputs |
| 2. At most three triplets | Shows the structure: one provider per place | Cubic | As a step in the explanation only |
| 3. Skip harmful triplets, then check the three places | One pass, very short | You have to explain why nothing has to be chosen | The answer |

There is a variant of Approach 3 that some people find easier to say: start with (0, 0, 0), merge every allowed triplet into it, and compare the result with the target. It does the same work and gives the same answer.

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. The code is short, so the explanation carries the weight: operations become groups, harmful triplets are out, all others are in.

**Is it optimal?** Yes. O(n) time is needed in the worst case, and the extra space is constant.

**When another one is better in practice:** for this question, none. The small search of Approach 1 is useful as a test. If the task asked for the *smallest* group, you would need the thought behind Approach 2 again (see the follow-ups).

**When to stop:** after Approach 3. If you see it at once, do not build the slow versions first. Say in one sentence that all groups would be exponential, and give the reason why there is nothing to choose.

## 7. Interview script: code it and test it

### What I say while coding

> "Three flags, one per place. I could use an array, but three names are easier to read."

> "The condition for skipping uses *or*: one place that is too large is enough."

> "Larger, not larger or equal. Equal is what I'm looking for."

> "I check the whole triplet before I set any flag. Otherwise a harmful triplet could mark a place."

> "I don't change the array. The question is only yes or no."

> "At the end all three flags must be true, not only one."

### Testing out loud

**Normal case:** `[[5, 2, 3], [1, 6, 4], [5, 9, 7], [4, 1, 7]]`, target `[5, 6, 7]`. The first marks place 1, the second place 2, the third is skipped because of the 9, and the fourth marks place 3. Returns `true`. Correct.

**The target is there already:** `[[3, 4, 5]]`, target `[3, 4, 5]`. Nothing is larger, and all three places are equal. Returns `true`. Correct. No special case was needed.

**Too small in one place:** `[[3, 4, 4]]`, target `[3, 4, 5]`. Allowed, but place 3 is not matched. Returns `false`. Correct.

**Too large in one place:** `[[3, 4, 6]]`, target `[3, 4, 5]`. Skipped, no flag is set. Returns `false`. Correct.

**The number occurs only in a harmful triplet:** `[[5, 2, 3], [1, 6, 4], [5, 9, 7]]`, target `[5, 6, 7]`. Places 1 and 2 are marked. The 7 is in the skipped triplet. Returns `false`. Correct.

**Matches in one place only:** `[[3, 1, 1], [3, 1, 1], [3, 1, 1]]`, target `[3, 4, 5]`. Only the first flag is true. Returns `false`. Correct.

**The limits:** `[[1000, 1, 1], [1, 1, 1000]]`, target `[1000, 1, 1000]`. The first marks places 1 and 2, the second places 2 and 3. Returns `true`. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 3 min | What the operation does; all places together |
| Example by hand | 3 min | Four triplets, one of them harmful |
| Remove the operations | 4 min | The result is the maximum of a group |
| Find the filter | 5 min | Numbers never go down; allowed or harmful |
| Code | 3 min | One loop, three flags |
| Trace | 3 min | Normal case, only in the harmful one, one triplet |
| Challenges and follow-ups | the rest, about 24 min | The proof, more places, smallest group |

**Where the time should go:** into the sentence "I may use all allowed triplets". The code follows from it in three minutes.

**If you get stuck:**

1. Forget the indices i and j. Ask what the final triplet consists of. It is a maximum over some originals.
2. Look at one place only. When would you be happy, and when is it too late?
3. Take a triplet and ask: "can it ever hurt me?" If not, there is no reason to leave it out.
4. If you see only the slow version, say the one with three providers. From there, ask what could disturb the three.

## 9. Interviewer challenges

### About the proof

#### Why are you allowed to merge all remaining triplets? Maybe a smaller selection would work and the large one does not.

**What they are testing:** the central step. Many candidates write the right code and cannot answer this.

**How to reason:** what can go wrong when one more triplet is added? The maximum can only rise. How far?

**What I say:** "Adding a triplet can only raise numbers. And each remaining triplet is at most the target in all three places. So the maximum can rise up to the target, but never above it. If a smaller selection already gives the target, adding more allowed triplets leaves it at the target. So the large selection is at least as good as every small one."

**Nuance:** this works because there is a limit that all allowed members respect on their own. If the operation were a sum, two allowed triplets could go over the target together, and the argument would fail.

#### The operations update the list step by step. How do you know that you do not lose anything by ignoring the order?

**What they are testing:** whether your translation from operations to groups is complete.

**How to reason:** describe what a triplet in the list is after any number of operations.

**What I say:** "By induction, each triplet in the list is always the maximum over some group of the original ones. An operation joins two groups. The maximum doesn't care about order or repetition. In the other direction, for a group I pick one member and merge the others into it. So groups and results of operations are the same thing."

**Nuance:** the updated triplet replaces the old one, so an original can disappear. That does no harm. To build one group, I update only one of its members and read the others.

### About details

#### What if the same triplet matches two places, or one place is matched several times?

**What they are testing:** whether you count or mark.

**How to reason:** is the number of matches important?

**What I say:** "One match per place is enough, and more don't hurt. That's why I use flags and not a counter. With a counter that waits for three matches, `[[3, 1, 1], [3, 1, 1], [3, 1, 1]]` with target `[3, 4, 5]` would return true, although only the first place is matched. And a triplet that matches two places sets two flags in one step."

**Nuance:** a bit mask with three bits does the same as three flags. It becomes practical if there are more places.

#### Could you return early?

**What they are testing:** small practical judgement.

**How to reason:** can a flag ever become false again? Does a later triplet matter once all flags are true?

**What I say:** "Yes, when all three flags are true, the answer is true, whatever follows. I could test that inside the loop. It doesn't change the worst case, because a false answer needs the whole list. For 10^5 triplets I leave it out and keep the loop shorter."

**Nuance:** that a later harmful triplet does not matter is worth saying. It is in the list, but nobody forces me to use it.

## 10. Follow-up questions the interviewer might ask

**"The tuples have k places instead of three."**
The same filter, with an inner loop over the k places and one flag per place. O(n · k) time, O(k) space. The proof does not use the number three.

**"What is the smallest number of triplets that you have to merge?"**
For each allowed triplet, write down which places it matches, as a number with three bits. There are only 8 different values. Then look for the fewest values that cover all three bits: one value alone, two, or three. O(n) time, O(1) space. For k places this becomes the set cover problem, for which no fast general method is known. For small k, a table over the 2ᵏ masks works, in O(4ᵏ + n · k) time.

**"Return a list of operations that produces the target."**
Remember one allowed index per place. Then merge the second and the third of these into the first, and leave out indices that are equal. That is at most two operations. O(n) time, O(1) space.

**"There are many targets for the same list."**
For each target, ask three questions. The first one is: is there a triplet with exactly x in place 1, at most y in place 2 and at most z in place 3? Prepare a table `smallest[x][y]`: the smallest third number among the triplets with exactly x and at most y. The other two questions get tables of the same kind. With numbers up to V = 1000 that is O(V² + n) time to prepare, O(1) per target, and O(V²) space, about three million entries.

**"The operation takes the minimum instead of the maximum."**
Turn everything around. A triplet is harmful if it is *smaller* than the target in some place. The rest is the same. O(n) time, O(1) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Simulating operations.** The order plays no role, and the number of possible sequences explodes. Ask what the result looks like instead.
- **Checking each place without the filter.** `[[5, 2, 3], [1, 6, 4], [5, 9, 7]]` with target `[5, 6, 7]` then returns true instead of false. A triplet comes as a whole.
- **Merging everything.** One harmful triplet spoils the result. Example 1 gives 2, 8, 5 and thus false.
- **Believing that two triplets are always enough.** Example 3 needs three.
- **Searching for the best selection.** There is nothing to select. Use all the allowed ones.

### Implementation mistakes

> [!MISTAKE] Testing each place on its own
> `if (t[0] <= target[0] && t[0] == target[0]) first = true;` and the same for the other two places looks like a filter, but it lets harmful triplets set flags. The whole triplet must pass the test before any flag is set. This version returns true for `[[5, 9, 7], [1, 6, 4]]` with target `[5, 6, 7]`, where false is right.

- **`>=` instead of `>` in the skip condition.** Then a triplet with an equal number is skipped, and no flag is ever set. `[[3, 4, 5]]` with target `[3, 4, 5]` returns false.
- **`&&` instead of `||` in the skip condition.** Then only triplets that are too large in all three places are skipped.
- **Counting matches instead of marking places.** Three matches in the same place are not enough.
- **`return first || second || third`.** All three are needed.
- **Writing the maximum into the input array.** It is not needed, and it changes the caller's data.

## 12. Pattern recognition

**The pattern:** a process that only goes in one direction, with a limit that must not be crossed. Remove everything that crosses the limit on its own. If the rest cannot cross it together, use all of it.

**Signals in the problem statement:**

- An operation that can be repeated "any number of times", with a maximum, a minimum, or a bitwise OR.
- Numbers can only grow or only shrink.
- The question is whether a certain state can be reached, not how.
- The operations sound complicated, but the order does not matter.

**Related problems in this list:**

- [[nc-jump-game|Jump Game]]: also asks whether a goal can be reached, and tracks a reach that only grows.
- [[nc-gas-station|Gas Station]]: also throws out candidates that can never work, and proves that nothing is lost.
- [[nc-partition-labels|Partition Labels]]: also has decisions that do not influence each other, so all allowed ones are taken.
- [[nc-subsets|Subsets]]: lists all groups, the idea behind Approach 1.

**Takeaway:** before you search for the best selection, ask whether an element can ever do harm. If it cannot, take it.

## 13. 60-second revision card

**Key insight:** the maximum never goes down. A triplet that is larger than the target anywhere can never be used. All the others can be merged together without going over the target, so use them all.

**Invariant:** each flag says whether an allowed triplet seen so far has exactly the target's number in this place.

**Complexity:** O(n) time, one pass. O(1) auxiliary space.

**Code skeleton:**

```java title="Merge Triplets: filter, then three flags" fragment="public boolean mergeTriplets(int[][] triplets, int[] target)"
boolean first = false, second = false, third = false;
for (int[] t : triplets) {
    // Too large in any place: skip the whole triplet.
    if (t[0] > target[0] || t[1] > target[1] || t[2] > target[2]) continue;
    first |= t[0] == target[0];
    second |= t[1] == target[1];
    third |= t[2] == target[2];
}
return first && second && third;
```

**Main traps:**

- Check the whole triplet before you set a flag.
- Skip with `>`, not with `>=`.
- Flags per place, not a counter.
- Three different triplets may be needed.

**What to say in one breath:** "Whatever I do, a result is the maximum over a group of the original triplets. A triplet that is too large somewhere spoils every group, so I skip it. The others are at most the target everywhere, so I can merge them all and never go over. So the answer is yes exactly if each of the three places is matched by some allowed triplet. One pass, three flags."
