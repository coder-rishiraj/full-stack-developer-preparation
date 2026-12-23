---
problemId: cses-school-dance
title: School Dance
source: cses
sourceUrl: https://cses.fi/problemset/task/1696
difficulty: medium
patterns: [graphs, bipartite-matching, augmenting-path, dfs]
relatedLessons: [a8-bipartite, a8-max-flow, a8-graph-representation, a6-dfs, a8-bfs, a1-recursion]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

There are n boys and m girls in a school. You get a list of k potential pairs. Each one names a boy and a girl who are willing to dance together.

Choose as many of these pairs as possible, but nobody may be in more than one chosen pair. Print the number of chosen pairs, and then the pairs, one per line: first the boy, then the girl. If several choices reach the largest number, any of them is accepted.

**Example 1** (the CSES example)

- Input: `3 2 4`, then the potential pairs `1 1`, `1 2`, `2 1`, `3 1`
- Output: `2`, then `1 2` and `3 1`
- Why: there are only 2 girls, so 2 is the most we can hope for. If boy 1 danced with girl 1, girl 2 would have nobody. The pairs `1 2` and `2 1` are right too.

**Example 2** (an extra example)

- Input: `4 4 6`, then the potential pairs `1 1`, `1 2`, `2 2`, `2 3`, `3 1`, `4 2`
- Output: `3`, then `3 1`, `1 2` and `2 3`
- Why: girl 4 is in no potential pair. The boys 1, 3 and 4 together know only the girls 1 and 2, so one of these three boys must stay alone.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 500 and 1 ≤ k ≤ 1000.
- 1 ≤ a ≤ n and 1 ≤ b ≤ m for each potential pair of boy a and girl b.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. You need no special knowledge. Some names on paper and a few arrows are enough to find the main idea.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Draw Example 2 with the boys on the left and the girls on the right. Go through the boys in order and give each one the first free girl on the list. How many pairs do you get?
3. Look at a boy who is left over. Can you help him by changing pairs that you have already made?
4. Try to describe this repair as a rule that a program can follow.
5. Write a solution that is fast enough for 500 boys, 500 girls and 1000 potential pairs.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> A boy wants a girl who already has a partner. That is not the end. Perhaps the partner can dance with another girl.

> [!HINT] Hint 2: the kind of tool you need
> The partner's other girl may be taken as well, and then you ask *her* partner, and so on. This is a search in a graph. If it reaches a girl without a partner, everyone on the way moves by one, and you have one pair more.

> [!HINT] Hint 3: almost the whole plan
> Go through the boys once. For each boy, start a new search and clear all marks. The search for a boy looks at each girl on his list who has not been asked in this search, and marks her. If the girl is free, or if the same search finds another girl for her partner, the girl now belongs to this boy. If no girl works out, this boy stays alone, and nothing has changed.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives 3 pairs, not 2
- [ ] Every printed line is a pair of the input, with the boy first
- [ ] Three boys who all want the same single girl give 1 pair
- [ ] A potential pair that is listed twice does no harm
- [ ] I can say why it is fine to try each boy only once

## 3. Interview script: understand the problem (≈5 min)

**Me:** I choose pairs from the list, and nobody may dance twice. Do I need the largest number, or is it enough that I can't add another pair?

**Interviewer:** What's the difference?

**Me:** I think there is one. Let me draw Example 2.

```mermaid title="Example 2: who is willing to dance with whom"
flowchart LR
    B1["boy 1"] --- G1["girl 1"]
    B1 --- G2["girl 2"]
    B2["boy 2"] --- G2
    B2 --- G3["girl 3"]
    B3["boy 3"] --- G1
    B4["boy 4"] --- G2
    G4["girl 4"]
```

**Me:** If I give each boy the first free girl, boy 1 gets girl 1 and boy 2 gets girl 2. Boy 3 wants girl 1, and boy 4 wants girl 2. Both are taken, so I'm stuck with 2 pairs. But if boy 2 moves to girl 3 and boy 1 moves to girl 2, then boy 3 can have girl 1. That's 3 pairs.

**Interviewer:** So "I can't add one" is weaker than "largest". I want the largest number.

**Me:** Then the interesting question is how to change pairs that I've already made. Is it allowed that a potential pair is listed twice?

**Interviewer:** The statement doesn't rule it out.

**Me:** That should be harmless. It's one girl twice on a list. And do the pairs have to come in some order?

**Interviewer:** No. Any order, and any largest choice.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, m ≤ 500 | At most 500 pairs. One search per boy means at most 500 searches. |
| 1 ≤ k ≤ 1000 | The lists are short. A search that reads each list once costs about 1000 steps. |
| Boys and girls are both numbered from 1 | Boy 1 and girl 1 are different people. I must not mix the two kinds of numbers. |
| Any valid solution is accepted | I'm free in the order in which I try things. |
| Time limit 1 s | 500 searches with about 1500 steps are fine. Trying all choices is not. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The largest number is wanted, not a choice that can't be extended | Taking the first free girl is not enough. |
| The order of the pairs is free | I can print them girl by girl. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same potential pair may appear more than once | It is not excluded, and my program should not depend on it. |
| A boy or girl may be in no potential pair | Then this person stays alone. |

### Edge cases I will keep in mind

- One boy, one girl, one pair: the answer is 1. It is never 0, since k is at least 1.
- Several boys who all want the same girl: 1 pair.
- One boy with several girls: 1 pair.
- People without any potential pair.
- The same potential pair twice.
- A new boy for whom *everyone* before him has to change.

## 4. Think out loud: from first idea to best solution

> "Trying all choices is right, but there are far too many. Taking the first free girl is fast, but wrong. What helps is a way to repair: a boy asks for a taken girl, and her partner looks for another girl. That can go on like a chain. If the chain ends at a free girl, I've gained one pair. So for each boy I search for such a chain. At the end I can search many chains at the same time, which has a better worst case."

Some words first. A graph whose nodes fall into two groups, with edges only between the groups, is **bipartite** (see [[a8-bipartite|bipartite graphs]]). Here the groups are the boys and the girls. A set of edges in which no node appears twice is a **matching**. We want a **maximum matching**, one with the most edges.

### Approach 1: Try every choice (too slow)

#### What I say out loud

> "I go through the boys in order. Each boy either takes one of the free girls on his list, or stays alone. When all boys are decided, I count the pairs and remember the best result."

#### Intuition

This is **backtracking**: decide, go on, undo the decision, and try the next one. Here are the decisions for Example 1.

```mermaid title="Example 1: the decisions of the three boys"
flowchart TD
    S["start"] -->|"boy 1 takes girl 1"| A["boys 2 and 3 stay alone: 1 pair"]
    S -->|"boy 1 takes girl 2"| B["girl 1 is free"]
    S -->|"boy 1 stays alone"| C["3 more results with at most 1 pair"]
    B -->|"boy 2 takes girl 1"| D["boy 3 stays alone: 2 pairs"]
    B -->|"boy 2 stays alone"| E["boy 3 decides"]
    E -->|"takes girl 1"| F["2 pairs"]
    E -->|"stays alone"| G["1 pair"]
```

Notice the first branch. The early choice "boy 1 takes girl 1" spoils the result, and we find this out only by comparing it with the other branches.

#### Algorithm

1. Store for each boy the list of girls from his potential pairs.
2. `choose(boy, pairs)`: the boys before `boy` are decided and form `pairs` pairs.
3. If all boys are decided, compare `pairs` with the best number so far. If it is larger, copy the choice.
4. Otherwise try each free girl on the list: mark her as taken, call `choose` for the next boy, and remove the mark.
5. Also try "this boy stays alone".

#### Why it is correct

Every allowed choice of pairs gives each boy one girl from his list or none, and no girl twice. The program goes through all these combinations. So it also sees the best one. It never builds a wrong one, because it skips girls who are taken.

#### Dry run

Example 2. The program calls `choose` 44 times and reaches 19 complete results.

| Complete result | Boy 1 | Boy 2 | Boy 3 | Boy 4 | Pairs | What happens |
|---|---|---|---|---|---|---|
| number 1, at call 5 | girl 1 | girl 2 | – | – | 2 | the first result, so it is stored |
| number 2, at call 8 | girl 1 | girl 3 | – | girl 2 | 3 | better, stored |
| numbers 3 to 19 | | | | | at most 3 | not better, nothing stored |

It prints `3`, then `1 1`, `2 3` and `4 2`.

#### Java code

```java title="Approach 1: try every choice (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static final List<List<Integer>> likes = new ArrayList<>();
    static boolean[] taken;                                 // taken[g] = girl g has a partner at the moment
    static int[] current, best;                             // the girl of each boy, 0 = none
    static int bestPairs;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        likes.clear();
        for (int b = 0; b <= n; b++) likes.add(new ArrayList<>());
        for (int i = 0; i < k; i++) {
            int boy = read(in);
            likes.get(boy).add(read(in));
        }
        taken = new boolean[m + 1];
        current = new int[n + 1];
        best = new int[n + 1];
        bestPairs = 0;
        choose(1, 0);

        StringBuilder out = new StringBuilder().append(bestPairs).append('\n');
        for (int b = 1; b <= n; b++) {
            if (best[b] != 0) out.append(b).append(' ').append(best[b]).append('\n');
        }
        System.out.print(out);
    }

    /** The boys before `boy` are decided and form `pairs` pairs. Tries everything for the others. */
    static void choose(int boy, int pairs) {
        if (boy == current.length) {
            if (pairs > bestPairs) {
                bestPairs = pairs;
                best = current.clone();
            }
            return;
        }
        for (int girl : likes.get(boy)) {
            if (taken[girl]) continue;
            taken[girl] = true;
            current[boy] = girl;
            choose(boy + 1, pairs + 1);
            taken[girl] = false;                            // undo, then try the next girl
        }
        current[boy] = 0;                                   // or this boy does not dance
        choose(boy + 1, pairs);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**Exponential.** The number of complete results is the number of all matchings of any size. If each of n boys knows each of n girls, I counted these numbers with the program:

| n | Calls of `choose` | Complete results |
|---|---|---|
| 6 | 18,703 | 13,327 |
| 7 | 180,216 | 130,922 |
| 8 | 1,952,457 | 1,441,729 |
| 9 | 23,466,223 | 17,572,114 |

One more boy and girl make it about ten times slower. The limit k ≤ 1000 allows n = 31 with all pairs.

#### Space complexity

**O(n + m + k)** for the lists and the marks. The recursion is n + 1 calls deep.

#### The bridge to the next approach

> "Most of the work goes into undoing choices completely and starting again. Could I keep what I have? The fast idea is: give each boy the first free girl. For Example 2 this stops at 2 pairs."

```text
first free girl for each boy          after a repair

boy 1 === girl 1                      boy 1 === girl 2
boy 2 === girl 2                      boy 2 === girl 3
boy 3     girl 3                      boy 3 === girl 1
boy 4     girl 4                      boy 4     girl 4
```

> "But look at the repair. Boy 3 wants girl 1. Her partner, boy 1, also knows girl 2. Her partner, boy 2, also knows girl 3, and girl 3 is free. So three boys take one new girl each, and only one more girl is used. Nobody has lost a partner. I don't need to try all choices. I need to find such a chain."

### Approach 2: One search for each boy (recommended)

#### What I say out loud

> "I go through the boys once. For each boy I search for a girl. If a girl on his list is free, he gets her. If she has a partner, I ask the partner to look for another girl, with the same method. If he finds one, she's free for the new boy. In one search I ask each girl at most once. If the search fails, nothing has changed, and this boy stays alone."

#### Intuition

A chain goes back and forth between boys and girls. Here is the one for boy 3 in Example 2.

```text
before     boy 3 --- girl 1 === boy 1 --- girl 2 === boy 2 --- girl 3
           alone                                               free

after      boy 3 === girl 1 --- boy 1 === girl 2 --- boy 2 === girl 3

---  a potential pair that is not chosen        ===  a chosen pair
```

Notice that the kinds of lines alternate, and that the first and the last line are not chosen. So there is one `---` more than there are `===`. If I swap the two kinds, I gain exactly one pair. Everybody inside the chain still has one partner.

Such a chain is called an **augmenting path**: a way from a person without a partner to another person without a partner, on which chosen and not chosen pairs alternate. The method that searches one from each boy is often called **Kuhn's algorithm**.

The search is a [[a6-dfs|depth-first search]]. From a boy we can go to any girl on his list. From a girl we can only go to her partner.

#### Algorithm

1. `partner[g]` is the boy of girl g, and 0 means that she is free. At the start, all are free.
2. For each boy: clear the marks `asked`, and call `findPartner(boy)`. If it returns true, there is one pair more.
3. `findPartner(boy)` goes through his list. A girl who was asked before in this search is skipped. Otherwise she is marked.
4. If she is free, or if `findPartner(partner[girl])` returns true, set `partner[girl] = boy` and return true.
5. If the list ends, return false.
6. Print the number of pairs, and `partner[g]` with g for each girl who has a partner.

#### Why it is correct

**The pairs are always valid.** `partner[girl] = boy` is set only if the girl is on his list. A girl has one entry, so she has one partner. A boy who gives up a girl has found another one in the same moment, so he is never in two pairs.

**Asking each girl once per search is enough.** Look at a search that fails. Every boy who was entered has gone through his whole list, so every girl on it was asked. Every asked girl has a partner, and he was entered too. So the search has seen everybody who can be reached from the start, and no free girl was among them. A second question would add nothing.

**One search per boy is enough, and the result is the largest.** I show by going through the boys: after the search for boy i, the number of pairs is the largest possible for the boys 1 to i.

- If the search succeeds, there is one pair more. A new boy can raise the largest number by at most one, so this is again the largest.
- If it fails, suppose that a larger matching N for the boys 1 to i exists. Our matching is M. Draw all lines of M and all lines of N in one picture, and leave out lines that are in both. Each person has at most one line of each kind. So the picture consists of separate ways and circles on which the lines of M and N alternate.
- N has more lines than M. So one of the ways has more lines of N than of M. It begins and ends with a line of N, and both of its ends have no partner in M. That is a chain as in the picture above.
- One end is a boy without a partner. If it were an earlier boy, the chain would not touch boy i, because boy i has no partner in M and can only be an end. Then M would not have been the largest for the boys 1 to i − 1. That is a contradiction. So the chain starts at boy i. But the search follows all chains from boy i and would have found it.

The core of this proof is worth remembering: **a matching is a maximum exactly if it has no augmenting path** (Berge's theorem).

**The 20-second version to say to the interviewer:**

> "Compare my pairs with a larger set of pairs. Put both on top of each other: you get ways on which the two kinds alternate. The larger set must win on at least one of them, and this way starts and ends with people who are alone in my set. That's exactly a chain that my search looks for. So if there's no chain, my set is the largest."

#### Dry run

Example 2. The lists are 1: girls 1, 2. 2: girls 2, 3. 3: girl 1. 4: girl 2. The last column shows `partner` for the girls 1 to 4 after the step.

| Search for | Question | Answer | What happens | `partner[1..4]` |
|---|---|---|---|---|
| boy 1 | girl 1 | free | she gets boy 1 | `1 0 0 0` |
| boy 2 | girl 2 | free | she gets boy 2 | `1 2 0 0` |
| boy 3 | girl 1 | has boy 1 | ask boy 1 to change | `1 2 0 0` |
| | boy 1: girl 1 | asked before | skip | |
| | boy 1: girl 2 | has boy 2 | ask boy 2 to change | |
| | boy 2: girl 2 | asked before | skip | |
| | boy 2: girl 3 | free | she gets boy 2 | `1 2 2 0` |
| | back to boy 1 | true | girl 2 gets boy 1 | `1 1 2 0` |
| | back to boy 3 | true | girl 1 gets boy 3 | `3 1 2 0` |
| boy 4 | girl 2 | has boy 1 | ask boy 1 to change | |
| | boy 1: girl 1 | has boy 3 | ask boy 3 to change | |
| | boy 3: girl 1 | asked before | his list ends: false | |
| | boy 1: girl 2 | asked before | his list ends: false | |
| | back to boy 4 | false | his list ends: he stays alone | `3 1 2 0` |

Notice that `partner` is changed only on the way back, from the free girl to the start. When a search fails, nothing has to be repaired. It prints `3`, then `3 1`, `1 2` and `2 3`.

#### Java code

```java title="Approach 2: one search for each boy (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static final List<List<Integer>> likes = new ArrayList<>();
    static int[] partner;                                   // partner[g] = the boy of girl g, 0 = none
    static boolean[] asked;                                 // asked[g] = girl g was asked in this search

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        likes.clear();
        for (int b = 0; b <= n; b++) likes.add(new ArrayList<>());
        for (int i = 0; i < k; i++) {
            int boy = read(in);
            likes.get(boy).add(read(in));
        }
        partner = new int[m + 1];
        int pairs = 0;
        for (int boy = 1; boy <= n; boy++) {
            asked = new boolean[m + 1];                     // a new search: every girl may be asked again
            if (findPartner(boy)) pairs++;
        }

        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int g = 1; g <= m; g++) {
            if (partner[g] != 0) out.append(partner[g]).append(' ').append(g).append('\n');
        }
        System.out.print(out);
    }

    /** Finds a girl for this boy. Boys who already have a girl may change, but nobody loses a partner. */
    static boolean findPartner(int boy) {
        for (int girl : likes.get(boy)) {
            if (asked[girl]) continue;
            asked[girl] = true;
            if (partner[girl] == 0 || findPartner(partner[girl])) {
                partner[girl] = boy;                        // free, or the old partner found another girl
                return true;
            }
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · (m + k))** in the worst case. There are n searches. In each one, clearing the marks costs m steps. Each girl is asked at most once, so each boy is entered at most once, and his list is read at most once. That is at most k looks at a list entry.

With n = m = 500 and k = 1000 this is at most 750,000 steps. At a rough 10^8 simple steps per second, that is a small part of the limit of one second.

The real number is usually much smaller. For four random inputs of the largest size, I counted between 1,972 and 2,709 looks in all searches together. A bad input is this one: 250 boys form a long chain in which nobody can move, and the other 250 boys all want the first girl. It needs 125,250 looks.

#### Space complexity

**O(n + m + k)** for the lists, `partner` and `asked`. The recursion is at most as deep as the longest chain: one call for each boy on it, so at most min(n, m) + 1. In a test in which all 500 boys have to change, I counted 500 open calls. Java's default stack has no problem with that.

#### The bridge to the next approach

> "This is fast enough for the limits. But what if there were 100,000 people? The bad input shows the weakness: 250 boys fail, one after the other, and every one of them walks through the same long chain. All these searches start with the same pairs. So they could share one search: start from *all* boys without a girl at the same time. And if this search finds several chains that don't touch each other, I can use all of them at once."

### Approach 3: Many chains in one phase (Hopcroft–Karp)

#### What I say out loud

> "I work in phases. In each phase, I first run one breadth-first search from all boys who are alone. It gives each boy a layer: the number of changes needed to reach him. I stop at the first layer that has a free girl. Then I go through the boys who are alone, and look for chains that go one layer further with each change. All chains found in one phase have the same, shortest length. If no free girl can be reached, I'm done."

#### Intuition

This is the **Hopcroft–Karp algorithm** (see [[a8-hopcroft-karp|the lesson section]]). In the first phase, everyone is alone. So the shortest chains are single free girls, and the phase does what the simple greedy method does. The second phase of Example 2 starts from the two boys who are left:

```text
chosen so far:  boy 1 === girl 1,  boy 2 === girl 2

layer 0           layer 1                       free girl
boy 3 -- girl 1 == boy 1 -- girl 2 (her partner is in layer 1: dead end)
boy 4 -- girl 2 == boy 2 -- girl 3              reached in layer 1
```

Notice that boy 1 may not go on to girl 2 here. Her partner is boy 2, who is in the same layer. So the chain of length 3 from Approach 2 isn't used. The shorter chain 4, 2 is, and it leads to 3 pairs as well.

#### Algorithm

1. `buildLayers`: put all boys without a girl into a queue with layer 0. For each boy from the queue, look at the girls on his list. If a girl is free, remember his layer in `last`. Otherwise, her partner gets the next layer, if he has none yet. After that, no further boys are read.
2. If no free girl was reached, stop.
3. For each boy without a girl, call `follow(boy)`. It works like `findPartner`, but it goes from a boy only to a partner in the next layer, and never behind the layer `last`.
4. If `follow` fails for a boy, set his layer to `FAR`. Then he is not tried again in this phase.
5. Start the next phase with step 1.

#### Why it is correct

**The pairs stay valid,** because each chain is used in the same way as before.

**It stops only at a maximum.** The search in step 1 follows all possible chains from all boys who are alone, until it sees a free girl. If it sees none, there is no augmenting path, and by Berge's theorem the matching is a maximum.

**Each phase makes progress.** If a free girl was reached, the first call of `follow` that can reach a free girl through the layers succeeds. So each phase finds at least one chain.

**Why few phases are enough.** After a phase, no chain of the old shortest length is left. The reason is this. A step along a chain goes at most one layer further. The chains that were used add only new steps that go back by one layer. So a chain with the old length can't use a new step. It would have existed before, without touching the chains that were used, and `follow` would have found it. So the shortest length grows with each phase.

After √n phases, each chain that is still possible has at least √n boys on it. Compare the pairs with a maximum matching: the missing pairs belong to chains that don't touch each other. With n boys, there is room for at most √n of them. So at most √n pairs are missing, and at most √n phases follow.

#### Dry run

Example 2. "–" means that a boy was not reached.

| Phase | Layers of boys 1 to 4 | `last` | Chains | Pairs afterwards |
|---|---|---|---|---|
| 1 | 0, 0, 0, 0 | 0 | boy 1 – girl 1, then boy 2 – girl 2; boys 3 and 4 find no free girl | `1 1`, `2 2` |
| 2 | 1, 1, 0, 0 | 1 | from boy 3: girl 1, boy 1, girl 2 has boy 2 in the same layer: dead end | |
| | | | from boy 4: girl 2, boy 2, girl 3 is free | `1 1`, `2 3`, `4 2` |
| 3 | 1, –, 0, 2 | none | no free girl reached: stop | |

It prints `3`, then `1 1`, `2 3` and `4 2`.

#### Java code

```java title="Approach 3: many chains in one phase (Hopcroft-Karp)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    static final int FAR = Integer.MAX_VALUE;
    static final List<List<Integer>> likes = new ArrayList<>();
    static int[] girlOf, boyOf;                             // the partner of a boy, the partner of a girl, 0 = none
    static int[] layer;                                     // layer[b] = changes needed to reach boy b, FAR = not reached
    static int last;                                        // the first layer with a boy who likes a free girl

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        likes.clear();
        for (int b = 0; b <= n; b++) likes.add(new ArrayList<>());
        for (int i = 0; i < k; i++) {
            int boy = read(in);
            likes.get(boy).add(read(in));
        }
        girlOf = new int[n + 1];
        boyOf = new int[m + 1];
        layer = new int[n + 1];
        int pairs = 0;
        while (buildLayers(n)) {
            for (int boy = 1; boy <= n; boy++) {
                if (girlOf[boy] == 0 && follow(boy)) pairs++;
            }
        }

        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int b = 1; b <= n; b++) {
            if (girlOf[b] != 0) out.append(b).append(' ').append(girlOf[b]).append('\n');
        }
        System.out.print(out);
    }

    /** One breadth-first search from all boys without a girl. Returns false if no free girl can be reached. */
    static boolean buildLayers(int n) {
        int[] queue = new int[n];
        int size = 0;
        last = FAR;
        for (int b = 1; b <= n; b++) {
            layer[b] = girlOf[b] == 0 ? 0 : FAR;
            if (girlOf[b] == 0) queue[size++] = b;
        }
        for (int i = 0; i < size && layer[queue[i]] < last; i++) {
            int boy = queue[i];
            for (int girl : likes.get(boy)) {
                int other = boyOf[girl];
                if (other == 0) {
                    last = layer[boy];                      // a shortest chain ends in this layer
                } else if (layer[other] == FAR) {
                    layer[other] = layer[boy] + 1;
                    queue[size++] = other;
                }
            }
        }
        return last != FAR;
    }

    /** Finds a chain from this boy to a free girl that goes one layer further with each change. */
    static boolean follow(int boy) {
        for (int girl : likes.get(boy)) {
            int other = boyOf[girl];
            boolean next = other != 0 && layer[boy] < last && layer[other] == layer[boy] + 1;
            if (other == 0 || next && follow(other)) {
                girlOf[boy] = girl;
                boyOf[girl] = boy;
                return true;
            }
        }
        layer[boy] = FAR;                                   // a dead end for the rest of this phase
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + k) · √n)** in the worst case. One phase reads each list at most twice, once in `buildLayers` and once in `follow`: a boy whose `follow` fails is not entered again, and one whose `follow` succeeds has passed his old girl to a boy one layer earlier, so nobody can step to him any more. So a phase costs O(n + k), and there are at most about 2√n phases.

For n = 500 the bound says about 45 phases. In my random tests there were 7 or 8. The bad input of Approach 2 needs 1,251 looks instead of 125,250. But on the four random inputs, Approach 3 looked at between 3,796 and 5,241 list entries, *more* than Approach 2. For these limits, the better bound brings nothing.

#### Space complexity

**O(n + m + k)** for the lists, the partners, the layers and the queue. The recursion is at most `last` + 1 calls deep, so at most n.

#### The bridge to the next approach

> "That's the end of the ladder for this problem. There's one more view that I want to show: the pairs as something that flows from the boys to the girls. It isn't faster, but it can answer questions that the chains above can't, for example if a girl may dance several times."

### Alternative: As a maximum flow

#### What I say out loud

> "I build a network. A source sends one unit to each boy, each potential pair is an arrow from the boy to the girl with room for one unit, and each girl sends one unit to a sink. Each unit that arrives is one pair. So I need the maximum flow."

#### Intuition

A **maximum flow** is the largest amount that can be sent from one node to another, if each arrow has a limit. The page [[cses-download-speed|Download Speed]] explains it from the beginning. The limits do the work here: only one unit can enter a boy, and only one can leave a girl.

```mermaid title="Example 2 as a network, each arrow has room for 1"
flowchart LR
    S["source"] --> B1["boy 1"]
    S --> B2["boy 2"]
    S --> B3["boy 3"]
    S --> B4["boy 4"]
    B1 --> G1["girl 1"]
    B1 --> G2["girl 2"]
    B2 --> G2
    B2 --> G3["girl 3"]
    B3 --> G1
    B4 --> G2
    G1 --> T["sink"]
    G2 --> T
    G3 --> T
    G4["girl 4"] --> T
```

Notice that no arrow leads *to* girl 4, so nothing can pass through her.

In a flow, units can be taken back: each arrow has a partner in the other direction, which gets room when the arrow is used. "Go back from girl 1 to boy 1" is the same as "boy 1 gives up girl 1". So an augmenting path of the flow is the chain from Approach 2.

#### Algorithm

1. Number the nodes: the source is 0, boy a is a, girl b is n + b, the sink is n + m + 1.
2. Add the arrows. Arrow e and its way back, `e ^ 1`, are neighbours in the arrays.
3. Search a way from the source to the sink with a [[a8-bfs|breadth-first search]], and use only arrows with room. If there is one, move one unit along it. Repeat this until there is none.
4. Print the pairs whose arrow has no room left.

#### Why it is correct

A set of pairs without repeated people gives a flow of the same size: send one unit through each pair. The other way round, a flow of whole units uses at most one arrow out of each boy and at most one into each girl. So the used arrows between boys and girls are valid pairs. Hence the largest flow and the largest number of pairs are equal. The search finds a maximum flow, as shown on [[cses-download-speed|Download Speed]].

#### Dry run

Example 2. The program reads the newest arrow of a node first, so it starts with boy 4.

| Search | Way found | Pairs with a full arrow |
|---|---|---|
| 1 | source, boy 4, girl 2, sink | `4 2` |
| 2 | source, boy 3, girl 1, sink | `4 2`, `3 1` |
| 3 | source, boy 2, girl 3, sink | `4 2`, `3 1`, `2 3` |
| 4 | none: boy 1 can only reach girls 1 and 2, and from there boys 3 and 4 | |

It prints `3`, then `2 3`, `3 1` and `4 2`. Here no unit had to be taken back. For the input `2 2 3` / `1 1` / `2 2` / `2 1` it happens: the first way is boy 2, girl 1. The second way is boy 1, girl 1, *back* to boy 2, girl 2.

#### Java code

```java title="Alternative: as a maximum flow"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static int[] head, next, to, room;                      // the arrows out of each node, and what each can still carry
    static int arrows;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in);
        int source = 0, sink = n + m + 1;                   // boy a is node a, girl b is node n + b
        head = new int[n + m + 2];
        Arrays.fill(head, -1);
        next = new int[2 * (n + m + k)];
        to = new int[2 * (n + m + k)];
        room = new int[2 * (n + m + k)];
        arrows = 0;
        for (int i = 0; i < k; i++) {                       // the potential pairs are the arrows 0, 2, 4, ...
            int boy = read(in);
            add(boy, n + read(in));
        }
        for (int a = 1; a <= n; a++) add(source, a);
        for (int b = 1; b <= m; b++) add(n + b, sink);

        int pairs = 0;
        while (sendOne(source, sink)) pairs++;

        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int e = 0; e < 2 * k; e += 2) {
            if (room[e] == 0) out.append(to[e + 1]).append(' ').append(to[e] - n).append('\n');
        }
        System.out.print(out);
    }

    /** Sends one unit from source to sink along a way with the fewest arrows. */
    static boolean sendOne(int source, int sink) {
        int[] via = new int[head.length], queue = new int[head.length];
        Arrays.fill(via, -1);                               // via[v] = the arrow that reached v
        int size = 1;
        queue[0] = source;
        for (int i = 0; i < size && via[sink] == -1; i++) {
            for (int e = head[queue[i]]; e != -1; e = next[e]) {
                if (room[e] == 0 || via[to[e]] != -1 || to[e] == source) continue;
                via[to[e]] = e;
                queue[size++] = to[e];
            }
        }
        if (via[sink] == -1) return false;
        for (int v = sink; v != source; v = to[via[v] ^ 1]) {
            room[via[v]]--;
            room[via[v] ^ 1]++;                             // this unit can be taken back later
        }
        return true;
    }

    /** Arrow e from -> target with room for one unit, and its way back, arrow e ^ 1, with no room yet. */
    static void add(int from, int target) {
        addHalf(from, target, 1);
        addHalf(target, from, 0);
    }

    static void addHalf(int from, int target, int units) {
        to[arrows] = target;
        room[arrows] = units;
        next[arrows] = head[from];
        head[from] = arrows++;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(min(n, m) · (n + m + k))**. Each search except the last adds one pair, and one search looks at each arrow at most once. With the largest limits that is about 500 · 4,000 = 2 · 10^6 steps, since there are up to 2,000 arrows and as many ways back.

#### Space complexity

**O(n + m + k)** for the arrows and the queue. There is no recursion.

## 5. Comparison table

n = number of boys, m = number of girls, k = number of potential pairs. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every choice | the same as the worst case | exponential | O(n + m + k) |
| 2. One search for each boy | far below the bound on random inputs | O(n · (m + k)) | O(n + m + k), calls up to min(n, m) + 1 deep |
| 3. Hopcroft–Karp | few phases on random inputs | O((n + k) · √n) | O(n + m + k), calls up to n deep |
| Alternative: maximum flow | far below the bound on random inputs | O(min(n, m) · (n + m + k)) | O(n + m + k), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every choice | The definition as a program | Hopeless from about 10 boys with many options | As a reference for tests |
| 2. One search for each boy | One short method; easy to explain | Quadratic in bad cases | The answer in an interview, and for a few thousand people |
| 3. Hopcroft–Karp | The best guarantee of the four | Two searches that must fit together | For 10^5 people and more |
| Alternative: maximum flow | Works for "a girl may dance three times" too | The most code | If the limits per person differ, or if you have a flow library |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 2. Show first that the greedy choice fails, draw the chain, and write `findPartner`. The method has about ten lines, and each of them belongs to a sentence of the explanation.

**Is it optimal?** Not in theory: Approach 3 has a better bound, and there are newer methods with even better ones for some graphs. For n = 500 and k = 1000 it makes no difference you could see. Any method has to read the input, so O(n + m + k) is a lower bound for the worst case.

**When another one is better in practice:** with 100,000 people on each side, one search per boy can become too slow, and Hopcroft–Karp is the usual choice. If a person may be in several pairs, use a flow.

**Where to stop:** after Approach 2. Say in one sentence what Hopcroft–Karp changes: many shortest chains per search. Write it only if the interviewer asks.

## 7. Interview script: code it and test it

### What I say while coding

> "I store a list of girls for each boy. I don't need the other direction, because from a girl I only go to her partner."

> "`partner` belongs to the girls. With 0 for 'free', that works because boys are numbered from 1."

> "The marks are per search. A girl who couldn't help boy 3 may be able to help boy 4, after the pairs have changed. So I make a new array for each boy."

> "In `findPartner`, I mark the girl *before* I ask her partner. He has her on his list too, and without the mark he would ask her again, for ever."

> "And I write the new partner only after the call has returned true. So a failed search leaves no trace."

> "At the end I go through the girls and print the partner first, since the output wants boy, then girl."

### Testing out loud

**A normal case, Example 2:** boys 1 and 2 get girls 1 and 2. Boy 3 starts a chain: boy 2 moves to girl 3, boy 1 to girl 2, boy 3 gets girl 1. Boy 4 fails. It prints `3`, `3 1`, `1 2`, `2 3`. Three pairs of the input, nobody twice. Correct.

**Example 1:** boy 1 gets girl 1. Boy 2 wants her, and boy 1 moves to girl 2. Boy 3 wants girl 1, but her partner, boy 2, knows nobody else. It prints `2`, `2 1`, `1 2`. Correct, although it differs from the CSES page.

**One boy, one girl, `1 1 1` / `1 1`:** she is free. It prints `1`, `1 1`. Correct.

**All want the same girl, `3 1 3` / `1 1` / `2 1` / `3 1`:** boy 1 gets her. For boys 2 and 3, boy 1 is asked, but the only girl on his list is marked. It prints `1`, `1 1`. Correct.

**One boy with three girls, `1 3 3` / `1 1` / `1 2` / `1 3`:** the first girl is free, and the search ends. It prints `1`, `1 1`. Correct.

**People without a potential pair, `3 3 2` / `2 2` / `3 3`:** the list of boy 1 is empty, so his search fails at once. It prints `2`, `2 2`, `3 3`. Correct.

**The same pair twice, `2 2 2` / `1 1` / `1 1`:** boy 1 has girl 1 twice on his list. The first entry works. It prints `1`, `1 1`. Correct.

**Everyone has to change, `4 4 7` / `1 1` / `1 2` / `2 2` / `2 3` / `3 3` / `3 4` / `4 1`:** boys 1 to 3 get girls 1 to 3. Boy 4 wants girl 1, and all three move by one. It prints `4`, `4 1`, `1 2`, `2 3`, `3 4`. Correct.

**The largest inputs:** 500 boys and girls with 1000 potential pairs, among them the chain in which all 500 boys change. All these cases ran in my tests without a problem.

**Official tests:** the programs of Approach 2, Approach 3 and the alternative pass all 12 CSES tests stored with this site. Approach 1 passes 10 of them. I stopped it after 6 seconds on the two others, with 471 and 313 potential pairs. Since many answers are right, my test checks the pairs instead of comparing the text.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Largest, not "can't be extended"; Example 2 as a drawing |
| First ideas | 4 min | Try everything; first free girl, and why it fails |
| The chain | 8 min | Draw it, swap the lines, count one pair more |
| Proof | 6 min | Two sets of pairs on top of each other |
| Code | 8 min | Lists, `findPartner`, the loop over the boys |
| Test | 5 min | Example 2, one girl for all, a failed search |
| Challenges and follow-ups | 9 min | Marks, faster methods, several dances |

**Where the time should go:** into the drawing of the chain. If the picture is right, the code follows from it, and so does the proof.

**If you get stuck:**

1. Take a small case in which the greedy choice fails, and repair it by hand. Write down who asks whom. This order is the recursion.
2. If you can't find the recursion, explain the flow network and use a flow algorithm that you know. That is a complete solution.
3. If you can't prove that it is the largest, compare with the slow program on small random inputs, and say that this is a test and not a proof.

## 9. Interviewer challenges

### About the idea

#### Boy 4 failed. Could he succeed later, when the pairs have changed again?

**What they are testing:** whether you know why one pass over the boys is enough.

**How to reason:** a later success of boy 4 would raise the number without a new boy. Use the statement "largest for the boys so far".

**What I say:** "No. After each boy, my number is the largest possible for the boys up to him. Suppose that a chain from boy 4 appeared later, say after boy 9. Then I could raise the number for the boys 1 to 9 without a new boy. But the number after boy 9 is already the largest one for them. So the chain can't exist, and I don't need to try boy 4 again."

**Nuance:** boy 4 can still end up in *some* best solution. It is only that this doesn't raise the number. Approach 3 gives him girl 2 and leaves boy 3 alone.

#### Convince me that 3 is the largest number for Example 2, without your algorithm.

**What they are testing:** whether you can give a short certificate instead of trusting a program.

**How to reason:** find a few people such that every potential pair contains one of them. Each of them can be in only one chosen pair.

**What I say:** "Look at boy 2, girl 1 and girl 2. Each of the six potential pairs contains at least one of these three people. Nobody can be in two chosen pairs. So there can't be more than three."

**Nuance:** such a small group always exists, with exactly as many people as the largest number of pairs. This is Kőnig's theorem, and [[cses-coin-grid|Coin Grid]] asks for this group.

### About the program

#### Why do you clear the marks for each boy? And why not in the middle of a search?

**What they are testing:** the exact meaning of `asked`.

**How to reason:** within one failed part of a search, the pairs don't change, so the answer for a girl stays the same. Between two searches, the pairs can change.

**What I say:** "A mark means: with the pairs as they are now, this girl was already tried. During a search the pairs change only when it has succeeded, and then it ends. So the marks stay true until the end of the search. For the next boy, the pairs may be different, so I start with fresh marks."

**Nuance:** after a *failed* search nothing has changed, so I could keep the marks until the next success. That is a real saving: the 250 boys who fail in my bad input would share one walk.

#### Your recursion: how deep does it get?

**What they are testing:** whether you check the call stack instead of hoping.

**How to reason:** each open call belongs to another boy, because each girl is asked once and leads to one partner.

**What I say:** "At most one call for each girl who has a partner, plus the first one. That's at most 501 here, so it's harmless. With a million people I would write the search with a queue. I store for each girl which boy asked her, and at a free girl I go back along these notes and change the partners."

**Nuance:** this version with a queue finds the shortest chain. The result can differ, the number of pairs can't.

## 10. Follow-up questions the interviewer might ask

**"A girl may dance with up to three boys."**
Give each girl three places instead of one. A girl is free while a place is empty. If all are taken, ask each of her partners in turn. In the flow network, only the room of the arrow from the girl to the sink changes to 3. O(n · (m + k)) time with the marks per girl, O(n + m + k) space.

**"Each pair has a rating. Find the best total rating."**
Then the number of pairs is not enough, and a chain can gain or lose rating. [[cses-task-assignment|Task Assignment]] solves this for a full table in O(n³) time and O(n²) space.

**"The boys arrive one after the other, and I want the largest number after each arrival."**
That is what the loop does already. Each new boy costs one search, O(m + k) time. If a *girl* arrives, search a chain from her side in the same way.

**"A pair breaks up because one of them goes home."**
Remove the person and the pair. The number can drop by one, or a single chain can repair it. One search that starts at the partner who was left is enough. O(n + m + k) time.

**"Everyone may dance with everyone, there are no two groups."**
Then the graph is not bipartite, and there can be circles with an odd number of people. A chain could meet itself in such a circle, and the marks would give wrong answers. Edmonds' blossom algorithm handles this. A usual version takes O(V³) time for V people.

**"Which people are the reason that it isn't more?"**
Search once more from all boys who are alone, and mark who can be reached. The boys who are *not* reached and the girls who *are* reached form the smallest group that touches all potential pairs. [[cses-coin-grid|Coin Grid]] proves it. O(n + m + k) time after the matching is known.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the first free girl and stopping there.** For Example 2 this gives `2` with `1 1` and `2 2` (verified).
- **"Sort the boys by the length of their lists, then greedy works."** It repairs Example 2, but not every case. With the lists 1: girls 1, 2, then 2: girls 2, 3, and 3: girls 1, 2, all are equally long. The first free girl gives 2 pairs, but `1 1`, `2 3`, `3 2` are 3.
- **Confusing "no pair can be added" with "largest".** The first one is about single lines, the second one about all chains.

### Implementation mistakes

> [!MISTAKE] Clearing the marks only once
> If `asked` is created once before the loop, a girl who was asked for boy 1 is never asked again. Example 1 then gives `1` instead of 2, and Example 2 gives `2` instead of 3 (verified).

- **Forgetting the mark.** With `2 1 2` / `1 1` / `2 1`, boy 2 asks girl 1, her partner boy 1 asks girl 1 again, and so on. It ends with a `StackOverflowError` (verified).
- **Writing the new partner before the old one has found another girl.** For `2 2 3` / `1 1` / `2 1` / `2 2`, the program then prints `2 1` and `2 2`, so boy 2 dances twice and boy 1 has lost his partner (verified).
- **Printing the girl first.** The output wants the boy first. With n ≠ m, a swapped pair can even contain a number that doesn't exist.
- **Using the same node for boy 1 and girl 1** in the flow version. The girls need their own numbers, n + b.

## 12. Pattern recognition

**The pattern:** two groups, and each member can be used once. Find the most pairs with augmenting paths: one search for each member of one group.

**Signals in the problem statement:**

- Two kinds of things are paired: boys and girls, people and jobs, rows and columns.
- "At most one partner", or "each may be used once".
- The question is "how many at most", and a greedy choice can be repaired by moving others.
- The limits are a few hundred to a few thousand.

**Related problems in this list:**

- [[cses-coin-grid|Coin Grid]]: the same matching between rows and columns, but the question is its counterpart, the smallest cover.
- [[cses-task-assignment|Task Assignment]]: everyone gets a partner, and the total cost must be as small as possible.
- [[cses-download-speed|Download Speed]]: maximum flow, which contains this problem as a special case.
- [[cses-distinct-routes|Distinct Routes]]: again as many units as possible with arrows that can be used once.
- [[cses-building-teams|Building Teams]]: find the two groups if they are not given.
- [[cses-tree-matching|Tree Matching]]: a matching in a tree, where a simple greedy method works.

**Takeaway:** if your choice blocks someone, don't start again. Ask the person in the way whether they can move.

## 13. 60-second revision card

**Key insight:** a chain from a lonely boy to a free girl, on which chosen and not chosen pairs alternate, can be swapped and gives one pair more. If there is no such chain, the number is the largest.

**Invariant:** after boy i, the number of pairs is the largest possible for the boys 1 to i, and everyone who had a partner still has one.

**Complexity:** O(n · (m + k)) time, O(n + m + k) space. Hopcroft–Karp: O((n + k) · √n) time.

**Code skeleton:**

```java title="School Dance with one search for each boy"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.ArrayList;
import java.util.List;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), k = read(in), pairs = 0;
        List<List<Integer>> likes = new ArrayList<>();
        for (int b = 0; b <= n; b++) likes.add(new ArrayList<>());
        for (int i = 0; i < k; i++) {
            int boy = read(in);
            likes.get(boy).add(read(in));
        }
        int[] partner = new int[m + 1];
        for (int boy = 1; boy <= n; boy++) {
            if (findPartner(boy, likes, partner, new boolean[m + 1])) pairs++;
        }
        StringBuilder out = new StringBuilder().append(pairs).append('\n');
        for (int g = 1; g <= m; g++) {
            if (partner[g] != 0) out.append(partner[g]).append(' ').append(g).append('\n');
        }
        System.out.print(out);
    }

    static boolean findPartner(int boy, List<List<Integer>> likes, int[] partner, boolean[] asked) {
        for (int girl : likes.get(boy)) {
            if (asked[girl]) continue;
            asked[girl] = true;
            if (partner[girl] == 0 || findPartner(partner[girl], likes, partner, asked)) {
                partner[girl] = boy;
                return true;
            }
        }
        return false;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- New marks for each boy.
- Mark the girl before asking her partner.
- Write the new partner only after success.
- Print the boy first, then the girl.

**What to say in one breath:** "For each boy I search for a girl. If she's taken, her partner looks for another one, and so on, and each girl is asked once per search. If the chain ends at a free girl, everyone moves by one, and I have one pair more. No chain means that it's the largest. That's n searches with at most m + k steps each."
