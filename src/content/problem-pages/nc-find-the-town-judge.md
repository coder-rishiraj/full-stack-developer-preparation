---
problemId: nc-find-the-town-judge
title: Find the Town Judge
source: neetcode
sourceUrl: https://leetcode.com/problems/find-the-town-judge/
difficulty: easy
patterns: [graphs, degree-counting, arrays]
relatedLessons: [a8-graph-representation, a8-connected-components]
companies: []
timeToSolve: 15
---

## 1. Problem restatement

A town has n people with the labels 1 to n. You get a list of pairs. The pair `[a, b]` means: person a trusts person b. If a pair is not in the list, that trust does not exist.

One person may be the town judge. A judge fulfils two rules:

1. The judge trusts nobody.
2. Everybody else trusts the judge.

Return the label of the judge. If nobody fulfils both rules, return −1.

**Example 1**

- Input: `n = 2, trust = [[1, 2]]`
- Output: `2`
- Why: 2 trusts nobody, and the only other person trusts 2.

**Example 2**

- Input: `n = 3, trust = [[1, 3], [2, 3]]`
- Output: `3`
- Why: 1 and 2 both trust 3, and 3 trusts nobody.

**Example 3**

- Input: `n = 3, trust = [[1, 3], [2, 3], [3, 1]]`
- Output: `-1`
- Why: everybody trusts 3, but 3 trusts 1. That breaks the first rule.

**What the problem statement guarantees**

- 1 ≤ n ≤ 1000, and there are between 0 and 10^4 pairs.
- All labels in the pairs are between 1 and n.
- Nobody trusts themselves: a and b are different.
- No pair occurs twice.

## 2. Practice first: try it before reading on

If you have not solved this problem yet, stop here and try it. The code is short. The interesting part is to find out how little you have to remember. Everything below this section stays hidden until you ask for it.

**How to practise**

1. Set a timer for 15 minutes and talk out loud.
2. Draw four people and some arrows between them. Find the judge by hand, and watch what your eyes do.
3. Write any version that is right.
4. Run it by hand for one person and no pairs.

> [!HINT] Hint 1: a small nudge
> Pick one person in your drawing. Which two facts about the arrows at this person decide whether they are the judge? You do not need to know who is at the other end of the arrows.

> [!HINT] Hint 2: the kind of tool you need
> Two numbers per person are enough: how many arrows leave, and how many arrive. The labels run from 1 to n, so an array can hold one number per person. One pass over the pairs fills it.

> [!HINT] Hint 3: almost the whole plan
> Give a point for every arrow that arrives and take one away for every arrow that leaves. What is the highest score a person can have? Who is able to reach it? Search for that score at the end.

**Check yourself before revealing the walkthrough**

- [ ] My code returns 1 for n = 1 without pairs
- [ ] It returns −1 for Example 3, where the person everybody trusts trusts somebody
- [ ] It returns −1 for n = 3 with the single pair [1, 2]
- [ ] I can say why there can never be two judges

## 3. Interview script: understand the problem (≈2 min)

**Me:** I get pairs "a trusts b" and look for a person who trusts nobody and is trusted by everybody else. Can there be more than one such person?

**Interviewer:** What do you think?

**Me:** Suppose there were two. Then the first has to trust the second, because everybody trusts the second one. But a judge trusts nobody. So no, there is at most one, and I can return the first that I find.

**Interviewer:** Right.

**Me:** What about a town with one person and an empty list?

**Interviewer:** Go through the rules.

**Me:** That person trusts nobody. "Everybody else" is an empty group, so the second rule holds as well. The answer is 1. Can the same pair be in the list twice? I ask because I may want to count pairs.

**Interviewer:** No, all pairs are different. And nobody trusts themselves.

**Me:** Good. Then the number of pairs that end at a person is the number of people who trust them. Let me try a small town.

> n = 4, and the pairs are [1, 3], [4, 3], [1, 4], [2, 3].

**Me:** Person 1 trusts 3 and 4, so not 1. Person 2 trusts 3, so not 2. Person 4 trusts 3. Person 3 has no pair of their own, and 1, 2 and 4 trust them. The judge is 3.

**Interviewer:** How did you check 3?

**Me:** I counted the pairs that end at 3 and got n − 1 = 3. I never looked at who they were.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000, at most 10^4 pairs | Even reading all pairs again for every person is at most 10^7 steps. Speed is not the difficulty here. |
| Labels are 1 to n | An array with n + 1 places can hold one number per person. No hash map is needed. |
| All pairs are different | Counting pairs is the same as counting people. |
| a and b are different | Nobody can add to their own count. |
| The list may be empty | With n = 1 the answer is 1, otherwise −1. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Two judges are impossible | The search may stop at the first hit. |
| One person without pairs is the judge | The rule "trusted by n − 1 people" gives 0 here. The general code covers it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The pairs come in any order | Both examples look sorted, but the statement does not say so. |
| The input should not be changed | No approach needs to change it. |

### Edge cases I will keep in mind

- n = 1 with no pairs: the answer is 1.
- n = 2 with no pairs: nobody is trusted, so −1.
- The most trusted person trusts somebody (Example 3): −1.
- Several people trust nobody, but not everybody trusts one of them: −1.
- Two people trust each other: −1.

## 4. Think out loud: from first idea to best solution

> "I could test each person against the two rules by reading all pairs. That repeats the reading n times. Both rules only ask for counts, and one pass can count for all people at once. After that I look whether I need both counts, or whether one number per person is enough."

### Approach 1: Test every person against all pairs

#### What I say out loud

> "For person 1, I read the whole list. If I see a pair that starts with 1, person 1 trusts somebody and is out. If a pair ends with 1, I count it. At the end the count must be n − 1. Then the same for person 2, and so on."

#### Intuition

The two rules talk about one person. So write a method that checks one person, and call it for everybody.

```text
pairs:        [1,3]   [4,3]   [1,4]   [2,3]

person 1:     starts with 1: out
person 2:       -       -       -     starts with 2: out
person 3:     +1      +1        -     +1          count 3 = n - 1: judge
```

Notice that the same four pairs are read again in every line.

#### Algorithm

1. For each person from 1 to n, set a counter to 0 and read the pairs.
2. If the pair starts with this person, the person is not the judge. Stop reading.
3. If the pair ends with this person, add 1.
4. If all pairs were read and the counter is n − 1, return the person.
5. If no person passed, return −1.

#### Why it is correct

- **Rule 1:** a person passes only if no pair starts with them, so they trust nobody.
- **Rule 2:** all pairs are different, and nobody trusts themselves. So the counter is the number of other people who trust this person. There are n − 1 others. The counter reaches n − 1 exactly when all of them do.
- **Nobody is missed:** every person is tested.

#### Dry run

n = 4, pairs [1, 3], [4, 3], [1, 4], [2, 3].

| Person | Pairs read | Counter | Decision |
|---|---|---|---|
| 1 | [1, 3] | 0 | starts with 1: out |
| 2 | [1, 3], [4, 3], [1, 4], [2, 3] | 0 | the last pair starts with 2: out |
| 3 | [1, 3], [4, 3], [1, 4], [2, 3] | 3 | 3 = n − 1: return 3 |

The code read 9 pairs in total. Person 4 was never tested.

#### Java code

```java title="Approach 1: test every person against all pairs"
class Solution {
    public int findJudge(int n, int[][] trust) {
        for (int person = 1; person <= n; person++) {
            if (isJudge(person, n, trust)) {
                return person;
            }
        }
        return -1;
    }

    /** Reads all pairs and tests the two rules for one person. */
    private static boolean isJudge(int person, int n, int[][] trust) {
        int trustedBy = 0;                       // how many people trust this person
        for (int[] pair : trust) {
            if (pair[0] == person) {
                return false;                    // the judge trusts nobody
            }
            if (pair[1] == person) {
                trustedBy++;
            }
        }
        return trustedBy == n - 1;               // everybody else must trust the judge
    }
}
```

#### Time complexity

**O(n · t)**, where t is the number of pairs. There are up to n people, and each may need all t pairs. With n = 1000 and t = 10^4 that is at most 10^7 pair reads. For an input that I built to be bad, the code read 9,900,046 pairs. By the rough guide of 10^8 simple operations per second, this is still well under a second.

#### Space complexity

**O(1)**: one counter.

#### The bridge to the next approach

> "It's fast enough for these limits, but the pair [2, 3] is read again for each person, and it only says something about 2 and 3. So why not ask the pair instead of the person? One pair adds one to 'trusts somebody' of person 2 and one to 'is trusted' of person 3. If I have a place to write that down for everybody, one pass is enough. The labels are 1 to n, so an array is the right place."

### Approach 2: Count both directions for everybody

#### What I say out loud

> "I make two arrays. `trusts[p]` is how many people p trusts, `trustedBy[p]` is how many trust p. Each pair adds one to each array. Then I look for the person with 0 in the first and n − 1 in the second."

#### Intuition

Draw a point for each person and an arrow for each pair. Such a drawing is called a **directed graph**. The number of arrows that arrive at a point is its **in-degree**. The number of arrows that leave it is its **out-degree**. (See [[a8-graph-representation|Graph Representation]].)

```mermaid title="The town with n = 4. An arrow means: trusts"
flowchart LR
    P1["1: out 2, in 0"] --> P3["3: out 0, in 3"]
    P1 --> P4["4: out 1, in 1"]
    P4 --> P3
    P2["2: out 1, in 0"] --> P3
```

The judge is the point with out-degree 0 and in-degree n − 1. Here that is point 3: three arrows arrive, none leaves.

Although this is a graph problem, we do not have to walk through the graph. Everything we need stands directly at each point.

#### Algorithm

1. Create `trusts` and `trustedBy` with n + 1 places, all 0. Place 0 stays unused.
2. For each pair `[a, b]`: add 1 to `trusts[a]` and 1 to `trustedBy[b]`.
3. Return the person with `trusts` = 0 and `trustedBy` = n − 1.
4. If there is none, return −1.

#### Why it is correct

After the loop, `trusts[p]` is the number of pairs that start with p, and `trustedBy[p]` is the number that end with p. Those are the two facts that Approach 1 collected for one person. The test at the end is the same.

#### Dry run

The same town. The arrays are shown for the people 1, 2, 3, 4.

| Pair | trusts | trustedBy | What happened |
|---|---|---|---|
| start | 0, 0, 0, 0 | 0, 0, 0, 0 | |
| [1, 3] | 1, 0, 0, 0 | 0, 0, 1, 0 | 1 trusts somebody, 3 is trusted |
| [4, 3] | 1, 0, 0, 1 | 0, 0, 2, 0 | 3 is trusted again |
| [1, 4] | 2, 0, 0, 1 | 0, 0, 2, 1 | |
| [2, 3] | 2, 1, 0, 1 | 0, 0, 3, 1 | 3 is trusted by three people |

In the search, 1 and 2 have `trusts` above 0. Person 3 has 0 and 3 = n − 1, so the answer is 3.

#### Java code

```java title="Approach 2: count both directions for everybody"
class Solution {
    public int findJudge(int n, int[][] trust) {
        int[] trusts = new int[n + 1];           // trusts[p]: how many people p trusts
        int[] trustedBy = new int[n + 1];        // trustedBy[p]: how many people trust p
        for (int[] pair : trust) {
            trusts[pair[0]]++;
            trustedBy[pair[1]]++;
        }
        for (int person = 1; person <= n; person++) {
            if (trusts[person] == 0 && trustedBy[person] == n - 1) {
                return person;
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(n + t)**: one pass over the pairs, one over the people. At most 11,000 steps here.

#### Space complexity

**O(n)**: two arrays with n + 1 numbers.

#### The bridge to the next approach

> "The time is as good as it gets. What remains is that I need two numbers and a double condition. Look at the values: the judge has 0 going out and n − 1 coming in. If I subtract, the judge has n − 1. Can anybody else have n − 1 after the subtraction? At most n − 1 people can trust a person. So to reach n − 1, nothing may be subtracted. One number is enough."

### Approach 3: One score per person (recommended)

#### What I say out loud

> "Every person has a score. Being trusted gives a point, trusting somebody costs a point. The highest possible score is n − 1, and only the judge can have it. So one array, one pass over the pairs, one search for n − 1."

#### Intuition

Think of the score as in-degree minus out-degree. Two numbers become one, and usually that loses information: a score of 1 may be "1 in, 0 out" or "3 in, 2 out". But at the very top nothing is lost, because there is only one way to get there.

```text
            in     out    score
person 1     0      2      -2
person 2     0      1      -1
person 3     3      0       3     the maximum n - 1: judge
person 4     1      1       0
```

#### Algorithm

1. Create `score` with n + 1 places.
2. For each pair `[a, b]`: subtract 1 from `score[a]` and add 1 to `score[b]`.
3. Return the person whose score is n − 1, or −1 if there is none.

#### Why it is correct

- **The judge has n − 1:** n − 1 people trust them, and they trust nobody. (n − 1) − 0 = n − 1.
- **Nobody else has n − 1:** score = in − out. All pairs are different and nobody trusts themselves, so `in` is at most n − 1, and `out` is at least 0. If the difference is n − 1, both must be at their limit: in = n − 1 and out = 0. These are the two rules.

**The 20-second version to say to the interviewer:**

> "The score is the number of people who trust me minus the number of people I trust. The first part is at most n − 1, because pairs are unique. The second is at least 0. So a score of n − 1 means that everybody trusts me and I trust nobody, which is the definition of the judge. One pass over the pairs and one over the people: O(n + t) time, O(n) space."

#### Dry run

The same town. The scores are shown for the people 1, 2, 3, 4.

| Pair | score | What happened |
|---|---|---|
| start | 0, 0, 0, 0 | |
| [1, 3] | −1, 0, 1, 0 | 1 loses a point, 3 gets one |
| [4, 3] | −1, 0, 2, −1 | 4 loses a point, 3 gets one |
| [1, 4] | −2, 0, 2, 0 | 4 gets a point and is back at 0 |
| [2, 3] | −2, −1, 3, 0 | 3 reaches 3 = n − 1 |

The search finds person 3 and returns 3. The scores always add up to 0, because each pair moves one point.

#### Java code

```java title="Approach 3: one score per person (recommended)"
class Solution {
    public int findJudge(int n, int[][] trust) {
        int[] score = new int[n + 1];            // score[p]: people who trust p minus people p trusts
        for (int[] pair : trust) {
            score[pair[0]]--;                    // trusting somebody costs a point
            score[pair[1]]++;                    // being trusted gives a point
        }
        for (int person = 1; person <= n; person++) {
            if (score[person] == n - 1) {
                return person;
            }
        }
        return -1;
    }
}
```

#### Time complexity

**O(n + t)**: t steps for the pairs and at most n for the search. That is at most 11,000 steps for the largest input.

#### Space complexity

**O(n)**: one array.

## 5. Comparison table

n = number of people, t = number of pairs. Nothing depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Test every person against all pairs | O(n · t) | O(n · t) | O(1) |
| 2. Count both directions for everybody | O(n + t) | O(n + t) | O(n) |
| 3. One score per person | O(n + t) | O(n + t) | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Test every person against all pairs | Follows the rules word for word; no extra memory | Reads the same pairs again and again | As the spoken baseline, or if memory must stay constant |
| 2. Count both directions for everybody | Each rule is visible as its own condition | Two arrays, double condition | If the counts are needed for something else, or the rules may change |
| 3. One score per person | Shortest code, one condition | Needs the argument why the maximum is unique | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3, together with the sentence that explains why only the judge can reach n − 1. Without that sentence, the interviewer has to guess whether you know it.

Approach 2 is an equally good answer. It has the same complexity, and nobody needs convincing that it is right. If you are unsure about the score argument, take Approach 2.

**Is it optimal?** In time, yes. In the worst case a correct algorithm has to look at essentially every pair: one unread pair could say that the judge trusts somebody.

**When to stop:** after Approach 3. The O(n) memory is at most 1001 numbers. Saving it is not worth the slower time of Approach 1.

## 7. Interview script: code it and test it

### What I say while coding

> "The labels start at 1, so I make the array one longer and leave place 0 empty. That is easier to read than subtracting 1 everywhere."

> "For each pair: the first one trusts, so they lose a point. The second one is trusted, so they get a point."

> "Then I go from 1 to n and return the one with n − 1 points. The loop starts at 1, not at 0. Place 0 always has the score 0, and for n = 1 that would look like a judge."

> "At the end, return −1."

### Testing out loud

**Normal case:** n = 4 with the pairs [1, 3], [4, 3], [1, 4], [2, 3]. The scores end at −2, −1, 3, 0. Person 3 has n − 1 = 3. Returns 3. Correct.

**One person:** n = 1, no pairs. The score of 1 is 0, and n − 1 = 0. Returns 1. Correct.

**Two people, no pairs:** both scores are 0, but n − 1 = 1. Returns −1. Correct.

**The trusted one trusts somebody:** Example 3, n = 3. Scores after the three pairs: person 1 has −1 + 1 = 0, person 2 has −1, person 3 has 2 − 1 = 1. Nobody has 2. Returns −1. Correct.

**Several people trust nobody:** n = 3 with [1, 2]. Scores −1, 1, 0. Persons 2 and 3 trust nobody, but nobody has 2 points. Returns −1. Correct.

**Two people trust each other:** n = 2 with [1, 2], [2, 1]. Both scores are 0, needed is 1. Returns −1. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 2–3 min | At most one judge, n = 1, unique pairs |
| Example by hand | 2 min | Four people with arrows |
| Slow solution in words | 1 min | One person at a time, O(n · t) |
| Improve | 3 min | Counts for all in one pass, then one score |
| Code | 4 min | About ten lines |
| Trace | 3 min | The example, one person, Example 3 |
| Challenges and follow-ups | the rest, about 25 min | Probably a second problem, or the version with questions |

**Where the time should go:** this problem is a warm-up. Solve it calmly, but do not stretch it. The interviewer will want to move on to a harder variant.

**If you get stuck:**

1. Write down the two rules and ask what number would prove each of them.
2. If the score does not come to you, write the two arrays. That solution is complete.
3. If you started a walk through the graph with a queue or recursion, stop. Ask whether any rule talks about people more than one arrow away. None does.

## 9. Interviewer challenges

### About correctness

#### You mix two counts into one number. How can that be safe?

**What they are testing:** whether the score is a trick you memorized or something you can prove.

**How to reason:** find the possible range of each count, and look at the maximum of the difference.

**What I say:** "In general it isn't safe. A score of 0 can mean many things. But I only ask for the maximum. The incoming count is at most n − 1, and the outgoing count is at least 0. The difference is n − 1 only if both are at their limit, and that is exactly the two rules."

**Nuance:** the argument uses that pairs are unique. If [1, 2] could occur twice, then n = 3 with [1, 2], [1, 2] would give person 2 a score of 2 and make them the judge, although person 3 does not trust them.

#### Is it enough to look for the one person who trusts nobody?

**What they are testing:** whether you check both rules or are misled by examples.

**How to reason:** build a town where a person has no outgoing arrow, but someone else does not trust them.

**What I say:** "No. With n = 3 and the pair [1, 2], persons 2 and 3 trust nobody. Neither is trusted by everybody. A version that returns the first person without outgoing trust says 2, but the answer is −1. If exactly one person trusts nobody, that person is the only candidate, but I'd still have to check the other rule."

**Nuance:** the other half alone is not enough either. In Example 3 everybody trusts person 3. A version that only counts incoming trust returns 3 instead of −1.

### About the approach

#### This is in the graph chapter. Why don't you use BFS or DFS?

**What they are testing:** whether you choose tools by the question that is asked.

**How to reason:** a search answers "what can I reach over several steps?" Do the rules ask that?

**What I say:** "Both rules are about direct trust. Whether 1 trusts 2 and 2 trusts 3 says nothing about 1 and 3. So I only need the arrows directly at each person, and these are the in-degree and the out-degree. I don't even need adjacency lists."

**Nuance:** a point without outgoing arrows is called a sink. A point that is a sink and gets an arrow from every other point is a **universal sink**. The lesson [[a8-connected-components|Connected Components]] looks for one in an adjacency matrix.

#### Can you stop early?

**What they are testing:** whether you see facts that follow from the sizes alone.

**How to reason:** how many pairs does a town with a judge have at least?

**What I say:** "A judge needs n − 1 pairs that end at them. So if there are fewer than n − 1 pairs in total, I can return −1 at once. That's one line. It doesn't change the worst case, so I'd mention it and leave it out unless you want it."

**Nuance:** stopping as soon as somebody reaches n − 1 is wrong. In Example 3, person 3 has 2 points after two pairs and loses one with the third pair.

## 10. Follow-up questions the interviewer might ask

**"There is no list. You can only ask: does a trust b?"**
Each question rules out one person. If a trusts b, then a is not the judge. If a does not trust b, then b is not the judge. Keep one candidate and ask about the next person: n − 1 questions leave one candidate. Then check this candidate against everybody, at most 2(n − 1) more questions. O(n) questions and O(1) memory. This version is known as "Find the Celebrity".

**"The pairs arrive one by one. After each pair, tell me the judge."**
Keep the score array and the current judge. For the pair [a, b], if a is the current judge, there is none any more. Then update the scores. If b now has n − 1 points, b is the judge. Only b's score went up, so nobody else can become the judge. O(1) time per pair, O(n) memory.

**"The list may contain the same pair several times."**
Remove the repetitions first. Put each pair into a hash set as one number, for example a · (n + 1) + b, and count only the new ones. O(n + t) expected time, assuming hash codes spread well, and O(n + t) space.

**"People can stop trusting somebody."**
Removing a pair is the reverse update: `score[a]++` and `score[b]--`. Now a could become the judge by losing their last outgoing pair. So after a change, check a and b. O(1) per change with O(n) memory. If the current judge b loses trust, they are not the judge any more.

**"A judge may be distrusted by up to k people."**
Now use the two arrays: `trusts[p] == 0` and `trustedBy[p] >= n − 1 − k`. The single score no longer works, because it cannot tell "one person less trusts me" from "I trust one person". Also, more than one person can qualify, so ask what to return. O(n + t) time, O(n) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Checking only the incoming trust.** Example 3 then returns 3 instead of −1.
- **Checking only the outgoing trust.** For n = 3 with the pair [1, 2], the result is 2 instead of −1.
- **Returning as soon as a score reaches n − 1.** A later pair may take the point away again.
- **Building adjacency lists and searching.** It is not wrong, but it answers a question that nobody asked.

### Implementation mistakes

> [!MISTAKE] Starting the search at place 0
> The array has an unused place 0 with the score 0. If the loop starts there, n = 1 without pairs returns 0, which is not even a valid label. For larger n the bug stays hidden, because the needed score n − 1 is above 0.

- **An array with n places.** For n = 2 with [1, 2], the access to place 2 ends with "Index 2 out of bounds for length 2".
- **Comparing with n instead of n − 1.** The judge does not trust themselves. The method then returns −1 for every input.
- **Swapping the two sides of a pair.** `[a, b]` means that a trusts b. Say it once out loud before you write the two lines.
- **A special case for n = 1.** It is not needed. n − 1 is 0, and so is the score.

## 12. Pattern recognition

**The pattern:** count something per vertex in one pass over the edges, then search for a vertex with the right counts. This is called degree counting.

**Signals in the problem statement:**

- Pairs like "a trusts b", "a follows b", "a depends on b".
- The condition is about direct relations: "nobody", "everybody", "exactly one".
- Small labels from 1 to n, so that arrays can be used as tables.
- There is no word like "reach", "connected" or "path". Those would ask for a search.

**Related problems in this list:**

- [[nc-course-schedule|Course Schedule]]: counts incoming edges too, and then removes the vertices with 0 one after another.
- [[nc-number-of-connected-components|Number of Connected Components]]: here the pairs matter over several steps, so a search or union-find is needed.
- [[cses-building-teams|Building Teams]]: again pairs of people, but the decision about one person influences the next.
- [[nc-valid-anagram|Valid Anagram]]: the same "plus one, minus one" in one array, without a graph.

**Takeaway:** before you walk through a graph, ask whether the answer already stands at each vertex.

## 13. 60-second revision card

**Key insight:** score = people who trust me − people I trust. The maximum n − 1 can only be reached with everybody in and nobody out.

**Invariant:** after any number of pairs, `score[p]` is the difference of the two counts for the pairs read so far.

**Complexity:** O(n + t) time, O(n) space.

**Code skeleton:**

```java title="Find the Town Judge with one score" fragment="public int findJudge(int n, int[][] trust)"
int[] score = new int[n + 1];
for (int[] pair : trust) {
    score[pair[0]]--;                        // trusts somebody
    score[pair[1]]++;                        // is trusted
}
for (int p = 1; p <= n; p++) {
    if (score[p] == n - 1) return p;
}
return -1;
```

**Main traps:**

- n + 1 places, and the search starts at 1.
- Compare with n − 1, not with n.
- Look for the judge after the last pair, not in between.
- One person and no pairs: the answer is 1.

**What to say in one breath:** "Each pair takes a point from the one who trusts and gives a point to the one who is trusted. Only somebody trusted by all others who trusts nobody can have n − 1 points. One pass to count, one pass to search, O(n + t)."
