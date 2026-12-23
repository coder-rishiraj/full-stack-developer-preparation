---
problemId: cses-forbidden-cities
title: Forbidden Cities
source: cses
sourceUrl: https://cses.fi/problemset/task/1705
difficulty: hard
patterns: [advanced-graphs, articulation-points, dfs, low-link, binary-search]
relatedLessons: [a8-articulation-points, a8-bridges, a6-dfs, a8-bfs, a3-lower-upper-bounds, a8-graph-representation]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities and m roads. Roads can be used in both directions, and every city can be reached from every other one. Then come q questions. Each question has three cities a, b and c: is there a route from a to b that does not visit c?

Print `YES` or `NO` for each question.

**Example 1** (the CSES example)

- Input: `5 6 3`, then the roads `1 2`, `1 3`, `2 3`, `2 4`, `3 4`, `4 5`, then the questions `1 4 2`, `3 5 4`, `3 5 2`
- Output: `YES`, `NO`, `YES`
- Why: without city 2, the route 1, 3, 4 is still there. City 5 has only one road, and it leads to city 4, so without 4 nobody gets to 5. Without 2, the route 3, 4, 5 works.

**Example 2** (an extra example)

- Input: `8 9 7`, then the roads `1 2`, `2 3`, `3 1`, `3 4`, `4 5`, `5 6`, `6 4`, `4 7`, `7 8`, then the questions `1 8 4`, `5 6 4`, `1 2 3`, `5 7 4`, `1 3 2`, `3 3 4`, `4 1 4`
- Output: `NO`, `YES`, `YES`, `NO`, `YES`, `YES`, `NO`
- Why: without city 4, the other cities fall into three parts: {1, 2, 3}, {5, 6} and {7, 8}. In the last question, the start itself is the forbidden city.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5, 1 ≤ q ≤ 10^5.
- 1 ≤ a, b, c ≤ n.
- There is a route between any two cities.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. One question alone is easy. The difficulty is to answer 100,000 of them.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 2. Cross out city 4 and write down the parts that remain. Do the same with city 3 and city 2.
3. Say a solution for one question. How many steps are that for all questions together?
4. Try to do some work once, before the first question, that helps with every question.
5. Write a fast solution, and test it with both examples and with a long chain of cities.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Two questions with the same c have the same parts. What do you have to know about the parts, so that you can compare a and b quickly?

> [!HINT] Hint 2: the kind of tool you need
> Run one depth-first search from city 1, and number the cities in the order in which you enter them. If you take c out, the search tree falls into one branch for each child of c, and the rest above c. For each branch, find out whether it has a road that leads past c to the rest above.

> [!HINT] Hint 3: almost the whole plan
> For each city, store its enter number, the last enter number in its branch, and the smallest enter number that its branch touches with a road. For a question, find the child of c whose branch contains a, by binary search over the enter numbers of c's children. If this branch touches a number smaller than that of c, it belongs to the rest above c. Do the same for b, and compare.

**Check yourself before revealing the walkthrough**

- [ ] Both examples are right
- [ ] a = c or b = c gives NO, and a = b with another c gives YES
- [ ] Questions that forbid city 1 are right
- [ ] n = 1 with a road from city 1 to itself does not crash
- [ ] A chain of 100,000 cities with 100,000 questions is fast

## 3. Interview script: understand the problem (≈5 min)

**Me:** I get a fixed road network and many questions. The roads never change. Only a, b and c do. Is that right?

**Interviewer:** Yes. All questions are about the same network.

**Me:** What if a or b is the forbidden city itself?

**Interviewer:** What would you say?

**Me:** A route from a visits a. So if a = c, every route visits c, and the answer is NO. The same for b = c. And if a = b, but c is another city, I stay where I am: YES.

**Interviewer:** Good.

**Me:** Can there be two roads between the same cities, or a road from a city to itself?

**Interviewer:** The statement doesn't exclude it.

**Me:** With n = 1 there must even be one, because m is at least 1. Neither of them helps to avoid a city, but they must not confuse my program. Now Example 2, with city 4 taken out:

```text
     1 --- 2
      \   /              without 4:
        3                   {1, 2, 3}     {5, 6}     {7, 8}
        |
        4 --- 7 --- 8    question 1 8 4:  different parts    NO
       / \               question 5 6 4:  same part          YES
      5 - 6              question 5 7 4:  different parts    NO
```

**Me:** So c cuts the network into parts, and the question is whether a and b are in the same part. If I had a name for the part of each city, one comparison would be enough. But the parts are different for each c.

**Interviewer:** How many different c can there be?

**Me:** Up to n, so 100,000. Writing down all parts for all c would be 10^10 numbers. I'll need something smarter.

**Interviewer:** Do I get the answers one by one, or may you read all questions first?

**Me:** The statement only fixes the output, so I could read all of them first. But let me see if I need that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5, 1 ≤ m ≤ 2 · 10^5 | One search through the whole network is about 5 · 10^5 steps. That is fine once, or a few times. |
| 1 ≤ q ≤ 10^5 | One search per question is up to 5 · 10^10 steps. Each question may cost only a handful of steps. |
| 1 ≤ a, b, c ≤ n | They can be equal, so I need rules for a = c, b = c and a = b. |
| Every city can be reached from every other one | One search from city 1 finds all cities. If there's no route, it is because of c. |
| Time limit 1 s | Fast input for up to 700,000 numbers, and one print at the end. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| All questions use the same network | Work that is done once before the questions pays off. |
| a = c or b = c means NO | I test this first. |
| Repeated roads and roads from a city to itself are possible | My search must not depend on their absence. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The network may be one long chain | The statement does not limit the depth. A recursive search could be 100,000 calls deep. |
| Reading all questions before answering would be allowed | Only one of my approaches uses it. The recommended one doesn't. |

### Edge cases I will keep in mind

- One city with a road to itself, question `1 1 1`: NO.
- a = c or b = c: NO, as in `4 1 4`.
- a = b, and c is another city: YES, as in `3 3 4`.
- The forbidden city is city 1, where my search starts.
- The same road twice, and a road from a city to itself.
- A chain of 100,000 cities.
- A centre with 99,999 cities around it, and questions that forbid the centre.

## 4. Think out loud: from first idea to best solution

> "One question is one search. For many questions, I notice that all questions with the same c share the parts. That helps only if few different c are asked. So I want one search that knows the parts for every c. A depth-first search has this knowledge: if I take c out, its tree falls into the branches below c and the rest. I only have to know which branches have a road past c. Then a question is: in which branch is a, and in which is b?"

### Approach 1: Search for every question (too slow)

#### What I say out loud

> "For each question, I search from a and treat c as if it didn't exist. If I find b, it's YES. If the search ends without b, it's NO."

#### Intuition

This is the question as a program. The search is a [[a8-bfs|breadth-first search]] with a queue. The only change is one condition: never enter c.

The network is stored in arrays. Each road becomes two links, one for each direction. `head[v]` is the first link of v, `to[e]` is the city that link e leads to, and `next[e]` is the next link of the same city. [[cses-flight-routes-check|Flight Routes Check]] shows a picture of such lists.

#### Algorithm

1. Read the roads into `head`, `next` and `to`.
2. For each question: if a = c or b = c, the answer is NO.
3. Otherwise put a into the queue. For each city in the queue, append its neighbours that are new and not c. Stop when b is found.
4. The answer is YES if b was found.

`seenBy[v]` stores the number of the last question that found v. So the marks need not be cleared for each question.

#### Why it is correct

The search finds exactly the cities that can be reached from a over roads and cities other than c. So b is found exactly if there is an allowed route. If a or b is c, every route visits c at its start or its end.

#### Dry run

Example 2. City 3's links lead to 4, 1, 2 in this order, since new links are put in front.

| Question | Queue at the end | b found? | Answer |
|---|---|---|---|
| `1 8 4` | 1, 3, 2 | no | NO |
| `5 6 4` | 5, 6 | yes | YES |
| `1 2 3` | 1, 2 | yes | YES |
| `5 7 4` | 5, 6 | no | NO |
| `1 3 2` | 1, 3 | yes | YES |
| `3 3 4` | 3 | yes, at once | YES |
| `4 1 4` | no search | a = c | NO |

#### Java code

```java title="Approach 1: search for every question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to, queue, seenBy;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * m + 1];                          // next[e] = the link after e in the same list
        to = new int[2 * m + 1];                            // to[e] = the city that link e leads to
        for (int i = 0, e = 1; i < m; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }
        queue = new int[n];
        seenBy = new int[n + 1];                            // seenBy[v] = the last query that found v
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) {
            int a = read(in), b = read(in), c = read(in);
            out.append(hasRoute(a, b, c, i) ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** Searches from a, never enters c, and stops when b is found. */
    static boolean hasRoute(int a, int b, int c, int query) {
        if (a == c || b == c) return false;
        int size = 0;
        queue[size++] = a;
        seenBy[a] = query;
        for (int i = 0; i < size && seenBy[b] != query; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                if (to[e] == c || seenBy[to[e]] == query) continue;
                seenBy[to[e]] = query;
                queue[size++] = to[e];
            }
        }
        return seenBy[b] == query;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · (n + m))** in the worst case. One search looks at each city and each of the 2m links at most once.

I counted the links for a chain of n cities and n questions "from one end to the other, without city i": 996,004 for n = 1,000 and 3,992,004 for n = 2,000. That is about n². For the largest input, it can be 10^5 · 4 · 10^5 = 4 · 10^10 links. At a rough 10^8 simple steps per second, that takes minutes.

#### Space complexity

**O(n + m)** for the links, the queue and the marks.

#### The bridge to the next approach

> "Look at the questions 1 8 4 and 5 7 4. Both take out city 4, and both searches walk around in the same parts. If I name the parts once for c = 4, I can answer every question about 4 by comparing two names. So I should group the questions by c."

### Approach 2: Answer all questions with the same c together (still too slow)

#### What I say out loud

> "I read all questions first and sort them into lists, one list for each c. For each c with a non-empty list, I take c out and name the parts: every city gets the smallest city of its part as a name. Then each question in the list is one comparison."

#### Intuition

Answering questions in a different order than they were asked is called working **offline**. It is allowed here, because I print everything at the end.

```text
part[v]        v =  1  2  3  4  5  6  7  8
c = 2               1  -  1  1  1  1  1  1      one part
c = 3               1  1  -  4  4  4  4  4      two parts
c = 4               1  1  1  -  5  5  7  7      three parts
```

Notice how a whole row is made for a few questions. The row for c = 4 answers four questions here, the other two rows answer only one each.

#### Algorithm

1. Read the roads and all questions. Put question i into the list of its city c: `firstQuery[c]` and `nextQuery[i]`.
2. For each c with questions, `findParts(c)`: go through all cities s. If s is not c and has no part yet, search from s without entering c, and give all cities found the name s.
3. For each question of c: YES if a ≠ c, b ≠ c, and `part[a]` = `part[b]`.
4. Print the answers in the original order.

#### Why it is correct

Without c, "can reach each other" divides the other cities into parts. One search from s finds the complete part of s. So two cities have the same name exactly if there is a route between them that avoids c.

#### Dry run

Example 2.

| c | Parts | Questions | Comparison | Answer |
|---|---|---|---|---|
| 2 | 1 1 1 1 1 1 1 without city 2 | `1 3 2` | 1 = 1 | YES |
| 3 | {1, 2} is 1, {4, 5, 6, 7, 8} is 4 | `1 2 3` | 1 = 1 | YES |
| 4 | {1, 2, 3} is 1, {5, 6} is 5, {7, 8} is 7 | `4 1 4` | a = c | NO |
| 4 | | `3 3 4` | 1 = 1 | YES |
| 4 | | `5 7 4` | 5 ≠ 7 | NO |
| 4 | | `5 6 4` | 5 = 5 | YES |
| 4 | | `1 8 4` | 1 ≠ 7 | NO |

The questions in one list come in reversed order. That doesn't matter, because the answers are stored and printed later: `NO YES YES NO YES YES NO`.

#### Java code

```java title="Approach 2: answer all questions with the same c together (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] head, next, to, queue, part;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        head = new int[n + 1];                              // head[v] = first link of v, 0 = none
        next = new int[2 * m + 1];                          // next[e] = the link after e in the same list
        to = new int[2 * m + 1];                            // to[e] = the city that link e leads to
        for (int i = 0, e = 1; i < m; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }
        int[] a = new int[q + 1], b = new int[q + 1];
        int[] firstQuery = new int[n + 1];                  // firstQuery[c] = a query that forbids c, 0 = none
        int[] nextQuery = new int[q + 1];                   // the next query that forbids the same city
        for (int i = 1; i <= q; i++) {
            a[i] = read(in);
            b[i] = read(in);
            int c = read(in);
            nextQuery[i] = firstQuery[c];
            firstQuery[c] = i;
        }

        queue = new int[n];
        boolean[] yes = new boolean[q + 1];
        for (int c = 1; c <= n; c++) {
            if (firstQuery[c] == 0) continue;               // nobody asks about c
            findParts(c, n);
            for (int i = firstQuery[c]; i != 0; i = nextQuery[i]) {
                yes[i] = a[i] != c && b[i] != c && part[a[i]] == part[b[i]];
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(yes[i] ? "YES\n" : "NO\n");
        System.out.print(out);
    }

    /** Takes city c out. Afterwards part[v] is the smallest city that v can still reach. */
    static void findParts(int c, int n) {
        part = new int[n + 1];
        for (int s = 1; s <= n; s++) {
            if (s == c || part[s] != 0) continue;
            int size = 0;
            queue[size++] = s;
            part[s] = s;
            for (int i = 0; i < size; i++) {
                for (int e = head[queue[i]]; e != 0; e = next[e]) {
                    if (to[e] == c || part[to[e]] != 0) continue;
                    part[to[e]] = s;
                    queue[size++] = to[e];
                }
            }
        }
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(d · (n + m) + q)**, where d is the number of different forbidden cities. If all questions forbid the same city, this is one search and very fast. But d can be 100,000. For the chain with n different forbidden cities, I counted 1,996,002 looks at links for n = 1,000 and 7,992,002 for n = 2,000: twice as many as in Approach 1, because now every part is searched completely. For the largest input, that is again up to 4 · 10^10.

#### Space complexity

**O(n + m + q)**, because the questions are stored.

#### The bridge to the next approach

> "The rows of the table for c = 3 and c = 4 look very similar. Most parts don't change when I go from one c to the next. So a complete search for each c is a waste. I need one structure for all c. Let me think about a tree first: if the network were a tree with a root, taking out c would leave one part for each child and one part above. That's easy to look up. My network has more roads than a tree. But a depth-first search gives me a tree inside the network, and the extra roads are of a very special kind."

### Approach 3: One depth-first search, then climb (too slow for deep trees)

#### What I say out loud

> "I run one depth-first search from city 1. It gives a tree. Each road that isn't in the tree connects a city with one of its ancestors, never two different branches. So if I take c out, the branch below a child of c is either cut off, or it has a road to a city above c. I compute this once for each branch: the smallest enter number that it touches. For a question, I climb from a up to the child of c, and from b as well, and compare."

#### Intuition

In a **depth-first search**, I always go on from the newest city, and I go one step back when all links of a city are used. Here is the result for Example 2. The number behind the # is the **enter number**: the position in which the city was entered.

```mermaid title="The search tree of Example 2, with the two extra roads dotted"
flowchart TD
    A["1  #1"] --> C["3  #2"]
    C --> D["4  #3"]
    C --> B["2  #8"]
    D --> G["7  #4"]
    D --> F["6  #6"]
    G --> H["8  #5"]
    F --> E["5  #7"]
    B -.-> A
    E -.-> D
```

The **branch** of v is v together with everything below it. Its cities were entered one after another, so they have consecutive numbers: from `enter[v]` to `last[v]`. For city 4 these are the numbers 3 to 7.

**The special property of the extra roads.** Notice that both dotted roads go upwards to an ancestor. That is always so. Take a road between u and w, and say u was entered first. Before u is finished, all its links are used, also the one to w. So w is entered at the latest then, which is before u is finished. So w is in the branch of u. A road between two different branches cannot exist.

**What remains without c.** Take out city c:

- All cities outside of the branch of c stay connected. Each of them has its tree path up to city 1, and c is not on it. I call this **the part above c**.
- Each child v of c has a branch that stays connected in itself.
- A branch of a child has no road to the branch of another child. So its only chance is a road to a city above c. Cities above c have a smaller enter number than c.

So for each branch I need one number: **`low[v]`, the smallest enter number that the branch of v touches**, either as one of its own cities or as the other end of a road.

```text
take out 4  (enter number 3)

  child 7:  branch {7, 8}   low[7] = 3    not below 3    cut off, own part
  child 6:  branch {6, 5}   low[6] = 3    not below 3    cut off, own part
  outside:  {1, 2, 3}                                    the part above

take out 3  (enter number 2)

  child 4:  branch {4..8}   low[4] = 2    not below 2    cut off, own part
  child 2:  branch {2}      low[2] = 1    1 < 2    joined with above
```

Notice that `low[7]` is 3 because of the road from 7 to its parent 4. The road back to the parent counts too. It does no harm: it gives at most the number of c itself, and I ask for a number *smaller* than that.

#### Algorithm

1. Read the roads.
2. Search from city 1 without recursion. `at` is the current city, and `head[at]` is its first unused link:
   - The link leads to a new city w: set `parent[w]`, give it the next enter number, `low[w] = enter[w]`, and go to w.
   - The link leads to a city w with a number: `low[at]` becomes the smaller one of `low[at]` and `enter[w]`.
   - No link is left: set `last[at]`, pass `low[at]` on to the parent, and go back to the parent.
3. `part(v, c)`: if v is not in the branch of c, return 0, the name of the part above c. Otherwise climb from v until the parent is c. Let v be this child now. If `low[v] < enter[c]`, return 0. Otherwise return v.
4. The answer is YES if a ≠ c, b ≠ c and `part(a, c)` = `part(b, c)`.

The array `parent` replaces the call stack: it tells me where to go back to. So a deep network can't overflow anything.

#### Why it is correct

**`low` is right:** the branch of v consists of v and the branches of its children. Every link of v is looked at once, and every child passes its value on when it is finished. So `low[v]` is the minimum over all roads of the branch.

**`part` gives equal names exactly for cities that are connected without c.**

1. A city outside of the branch of c is in the part above c. Its name is 0.
2. A city in the branch of a child v with `low[v] < enter[c]`: the branch has a road to a city x with a smaller enter number than c. This x is not in the branch of c, so it is in the part above c. The whole branch is connected to it. The name is 0, too.
3. A city in the branch of a child v with `low[v]` not smaller than `enter[c]`: all roads of the branch end in the branch itself or at c. There can't be a road to a city outside of c's branch, because it would have to lead to an ancestor, and all ancestors of c have smaller numbers. So this branch is a part of its own. Its name is v, and no other branch has this name.

**The start needs no special rule.** If c is city 1, no city is outside of its branch, and no number is smaller than 1. So every child of city 1 is a part of its own, as it should be. If you know the rules for cut cities, you may remember that the root of the search is a special case there. Here it isn't, because I compare two cities instead of asking whether c is critical.

#### Dry run

Example 2, first the search. Links to a city with a number are shown if they are not the way back to the parent.

| What happens | `enter` | `low` after |
|---|---|---|
| enter 1, 3, 4, 7, 8 | 1, 2, 3, 4, 5 | |
| 8 is finished | | `low[8]` = 4 from its parent 7, passed on: `low[7]` = 4 |
| 7 is finished | | `low[7]` = 3 from its parent 4, passed on: `low[4]` = 3 |
| enter 6, 5 | 6, 7 | |
| road 5–4 | | `low[5]` = 3 |
| 5 and 6 are finished | | `low[6]` = 3 |
| 4 is finished | | `low[4]` = 2 from its parent 3 |
| enter 2 | 8 | |
| road 2–1 | | `low[2]` = 1 |
| 2, 3 and 1 are finished | | `low[3]` = 1, `low[1]` = 1 |

The result:

| City | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 |
|---|---|---|---|---|---|---|---|---|
| `enter` | 1 | 8 | 2 | 3 | 7 | 6 | 4 | 5 |
| `last` | 8 | 8 | 8 | 7 | 7 | 7 | 5 | 5 |
| `low` | 1 | 1 | 1 | 2 | 3 | 3 | 3 | 4 |
| `parent` | 0 | 3 | 1 | 3 | 6 | 4 | 4 | 7 |

Then the questions:

| Question | `part(a, c)` | `part(b, c)` | Answer |
|---|---|---|---|
| `1 8 4` | 0: 1 is outside of 3..7 | climb 8 → 7, `low` 3 is not < 3: 7 | NO |
| `5 6 4` | climb 5 → 6: 6 | 6 is a child: 6 | YES |
| `1 2 3` | 0: outside | child 2, `low` 1 < 2: 0 | YES |
| `5 7 4` | 6 | 7 | NO |
| `1 3 2` | 0: outside of 8..8 | 0: outside | YES |
| `3 3 4` | 0: outside | 0: outside | YES |
| `4 1 4` | a = c | | NO |

#### Java code

```java title="Approach 3: one depth-first search, then climb (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] parent, enter, last, low;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * m + 1];                    // next[e] = the link after e in the same list
        int[] to = new int[2 * m + 1];                      // to[e] = the city that link e leads to
        for (int i = 0, e = 1; i < m; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }

        parent = new int[n + 1];                            // parent[1] stays 0
        enter = new int[n + 1];                             // 1 for the first city entered, 0 = not entered
        last = new int[n + 1];                              // the largest enter number in the branch of v
        low = new int[n + 1];                               // the smallest number that the branch touches
        int time = 0, at = 1;
        enter[1] = low[1] = ++time;
        while (at != 0) {
            int e = head[at];
            if (e != 0) {
                head[at] = next[e];                         // link e is used now
                int w = to[e];
                if (enter[w] == 0) {                        // new: go there
                    parent[w] = at;
                    enter[w] = low[w] = ++time;
                    at = w;
                } else {
                    low[at] = Math.min(low[at], enter[w]);
                }
            } else {                                        // at is finished: go back
                last[at] = time;
                int p = parent[at];
                if (p != 0) low[p] = Math.min(low[p], low[at]);
                at = p;
            }
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = read(in), b = read(in), c = read(in);
            boolean yes = a != c && b != c && part(a, c) == part(b, c);
            out.append(yes ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The part of v when c is taken out: 0 for the part above c, or the child of c on top of its own part. */
    static int part(int v, int c) {
        if (enter[v] < enter[c] || enter[v] > last[c]) return 0;    // v is not in the branch of c
        while (parent[v] != c) v = parent[v];               // climb to the child of c
        return low[v] < enter[c] ? 0 : v;                   // can this branch get past c?
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m)** for the search: each of the 2m links is used once. Then **O(h) per question**, where h is the depth of the search tree. So **O(n + m + q · h)** in total.

The depth can be n. For a chain of n cities and n times the question "from n to n − 1, without 1", I counted 1,995,000 climbing steps for n = 1,000 and 7,990,000 for n = 2,000. For the largest input, that is about 2 · 10^10. In a network with short branches, this program is fine.

#### Space complexity

**O(n + m)**: two arrays with 2m places, and five with n places. No recursion.

#### The bridge to the next approach

> "The search is what I wanted: one run for all c. What's left is the climb. I climb from v to the child of c, although I don't care about the cities in between. I only want to know which child of c has v in its branch. Every child owns a range of consecutive enter numbers, and the ranges stand next to each other. So I have sorted numbers and look for the range that contains `enter[v]`. That's a binary search."

### Approach 4: Find the branch by binary search (recommended)

#### What I say out loud

> "Same search, same `low`. In addition, I store the children of each city in the order in which they were entered. For a question, I look for the last child of c that was entered not later than v. That's the child whose branch contains v. So a question costs two binary searches."

#### Intuition

City 4 in Example 2 has two children. Their branches divide the numbers of city 4's branch without gaps:

```text
enter number     3      4    5      6    7
city             4      7    8      6    5
                        |         |
                        child 7   child 6
                        4..5      6..7

where is city 5?   enter[5] = 7
children start at 4 and 6:   the last start that is <= 7 is 6   ->  child 6
```

Notice that only the starts of the ranges are needed. The next child starts where the branch before it ends.

All children are stored in one array, city after city. `start[c]` is the first place of c's children, and `start[c + 1]` is the first place after them.

#### Algorithm

1. Read the roads, and search from city 1 as in Approach 3.
2. Count the children of each city and turn the counts into `start`. Then go through the cities in the order of their enter numbers, and put each one into the list of its parent. So every list is sorted by enter number.
3. `part(v, c)`: if v is outside of the branch of c, return 0. Otherwise search between `start[c]` and `start[c + 1] - 1` for the last child with an enter number of at most `enter[v]`. Return 0 if its `low` is smaller than `enter[c]`, and the child otherwise.
4. The answer is YES if a ≠ c, b ≠ c and both parts are equal.

#### Why it is correct

The meaning of `part` is the same as in Approach 3. Only the way to the child is new.

**The binary search finds the right child.** v is in the branch of c and is not c, so exactly one child w has v in its branch. So `enter[w]` ≤ `enter[v]` ≤ `last[w]`. Every child that comes later in the list has a number larger than `last[w]`, because the branch of w is finished before the next child is entered. So w is the last child whose number is at most `enter[v]`.

**The search range is never empty:** c has at least one child, since v is in its branch and is different from c. That is why a = c and b = c are tested before.

**Invariant of the binary search:** the child we look for is always between the places `lo` and `hi`. When both are equal, it is found.

**The 30-second version to say to the interviewer:**

> "In a depth-first search tree of an undirected network, extra roads only go up to ancestors. So without c, the rest is the part above c, plus one branch for each child of c. A branch is joined with the part above exactly if one of its roads leads to a city that was entered before c. I store this as the smallest number that each branch touches. For a question, I find the branches of a and b by binary search in the children of c, and compare the names of their parts."

#### Dry run

Example 2. The tables from Approach 3 stay the same. The sorted lists of children are: 1: [3], 3: [4, 2], 4: [7, 6], 6: [5], 7: [8].

| Call | In the branch of c? | Children of c with their numbers | Found | Result |
|---|---|---|---|---|
| `part(1, 4)` | 1 < 3: no | | | 0 |
| `part(8, 4)` | 5 is in 3..7 | 7 (4), 6 (6) | 6 > 5, so child 7 | `low` 3, not < 3: 7 |
| `part(5, 4)` | 7 is in 3..7 | 7 (4), 6 (6) | 6 ≤ 7, so child 6 | `low` 3, not < 3: 6 |
| `part(6, 4)` | 6 is in 3..7 | 7 (4), 6 (6) | 6 ≤ 6, so child 6 | 6 |
| `part(2, 3)` | 8 is in 2..8 | 4 (3), 2 (8) | 8 ≤ 8, so child 2 | `low` 1 < 2: 0 |
| `part(1, 3)` | 1 < 2: no | | | 0 |

So `1 8 4` compares 0 with 7: NO. `5 6 4` compares 6 with 6: YES. `1 2 3` compares 0 with 0: YES. The whole output is `NO YES YES NO YES YES NO`.

#### Java code

```java title="Approach 4: find the branch by binary search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] parent, enter, last, low, start, child;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] head = new int[n + 1];                        // head[v] = first link of v, 0 = none
        int[] next = new int[2 * m + 1];                    // next[e] = the link after e in the same list
        int[] to = new int[2 * m + 1];                      // to[e] = the city that link e leads to
        for (int i = 0, e = 1; i < m; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;    // a -> b
            to[e] = a; next[e] = head[b]; head[b] = e++;    // b -> a
        }

        parent = new int[n + 1];                            // parent[1] stays 0
        enter = new int[n + 1];                             // 1 for the first city entered, 0 = not entered
        last = new int[n + 1];                              // the largest enter number in the branch of v
        low = new int[n + 1];                               // the smallest number that the branch touches
        int time = 0, at = 1;
        enter[1] = low[1] = ++time;
        while (at != 0) {
            int e = head[at];
            if (e != 0) {
                head[at] = next[e];                         // link e is used now
                int w = to[e];
                if (enter[w] == 0) {                        // new: go there
                    parent[w] = at;
                    enter[w] = low[w] = ++time;
                    at = w;
                } else {
                    low[at] = Math.min(low[at], enter[w]);
                }
            } else {                                        // at is finished: go back
                last[at] = time;
                int p = parent[at];
                if (p != 0) low[p] = Math.min(low[p], low[at]);
                at = p;
            }
        }

        int[] cityAt = new int[n + 1];                      // cityAt[enter[v]] = v
        start = new int[n + 2];                             // the children of c: child[start[c] .. start[c+1]-1]
        child = new int[n];
        for (int v = 1; v <= n; v++) {
            cityAt[enter[v]] = v;
            start[parent[v] + 1]++;
        }
        for (int v = 1; v <= n + 1; v++) start[v] += start[v - 1];
        int[] free = start.clone();
        for (int t = 1; t <= n; t++) {                      // in the order of enter
            int v = cityAt[t];
            child[free[parent[v]]++] = v;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = read(in), b = read(in), c = read(in);
            boolean yes = a != c && b != c && part(a, c) == part(b, c);
            out.append(yes ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    /** The part of v when c is taken out: 0 for the part above c, or the child of c on top of its own part. */
    static int part(int v, int c) {
        if (enter[v] < enter[c] || enter[v] > last[c]) return 0;    // v is not in the branch of c
        int lo = start[c], hi = start[c + 1] - 1;           // the last child entered not after v
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (enter[child[mid]] <= enter[v]) lo = mid; else hi = mid - 1;
        }
        return low[child[lo]] < enter[c] ? 0 : child[lo];   // can this branch get past c?
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m + q log n).** The search uses each of the 2m links once. Sorting the children is two passes over n cities, without any comparison. A question makes at most two binary searches with about log₂ n ≈ 17 steps each.

For the largest input, that is 400,000 links, a few passes over 100,000 cities, and at most about 3.4 million steps for the questions. That is far below one second at a rough 10^8 per second.

#### Space complexity

**O(n + m)**: `next` and `to` with 2m places, and nine arrays with about n places. For the largest input, that is about 1.7 million `int` values, or 6.8 MB. The questions are not stored, and there is no recursion.

## 5. Comparison table

n = number of cities, m = number of roads, q = number of questions, d = number of different forbidden cities, h = depth of the search tree (at most n). No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search for every question | O(q · (n + m)), less if b is near | O(q · (n + m)) | O(n + m) |
| 2. Same c together | O(d · (n + m) + q) | O(n · (n + m) + q) | O(n + m + q) |
| 3. One search, then climb | O(n + m + q · h) | O(n + m + q · n) | O(n + m) |
| 4. Binary search | O(n + m + q log n) | O(n + m + q log n) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search for every question | Nothing to explain | Up to 4 · 10^10 steps | For a few questions, and as a reference for tests |
| 2. Same c together | Still only plain searches | Needs all questions first; slow for many different c | If the forbidden cities come from a small set |
| 3. One search, then climb | One search for all c; short | Slow in deep trees | As a step on the way, or if branches are short |
| 4. Binary search | Fast for every shape, answers at once | Needs sorted children | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Explain the parts with Approach 2, and the tree with a picture. Then the binary search is a small last step.

**Is it optimal?** The preparation is linear, and in the worst case a correct program must read essentially all roads. The factor log n per question could be removed: if all questions are known, one more walk through the tree can find the right child for each question. That is more code for almost no gain here.

**When another one is better in practice:** Approach 2 is attractive if only a few different cities are ever forbidden. It needs no special knowledge, and it is easy to trust.

**Another way to the same goal** is the **block-cut tree**: a tree with one node for each city and one for each group of cities that no single city can cut apart. The answer is NO exactly if c lies on the way from a to b in this tree. It is elegant, but the construction is longer, and each question then needs a method for ancestors, as in [[cses-distance-queries|Distance Queries]].

**Where to stop:** after Approach 4.

## 7. Interview script: code it and test it

### What I say while coding

> "Each road becomes two links. The arrays need 2m + 1 places, because link 0 means the end of a list."

> "I write the search without recursion. `parent` tells me where to go back to, and `head[at]` moves forward, so each link is used once."

> "For a visited neighbour, I take `enter[w]`, not `low[w]`. I'll come back to that if you ask."

> "I don't skip the link to the parent. It can only bring the number of the parent, and my test asks for something smaller."

> "`last[at]` is the current time when I leave the city. So the branch is the range from enter to last."

> "To sort the children, I go through the cities in the order of their numbers. Then every list is sorted without calling a sort."

> "In the question, `a != c && b != c` comes first. After that, I know that the list of children is not empty whenever I search in it."

### Testing out loud

**A normal case, Example 1:** the search enters 1, 3, 4, 5, 2. `low[5]` = 3 and `low[2]` = 1. The question `1 4 2`: neither city is in the branch of 2, so 0 = 0: YES. `3 5 4`: 3 is above, 5 is in the branch of child 5 with `low` 3, not below `enter[4]` = 3: NO. `3 5 2`: 0 = 0: YES. Correct.

**One city:** the input is `1 1 1`, the road `1 1`, and the question `1 1 1`. The road from 1 to 1 gives two links, and both find a city with a number. Then a = c: NO. Correct.

**a = c, `4 1 4`:** NO, without looking at the tree. Correct.

**a = b, `3 3 4`:** both calls are the same, so the results are equal: YES. Correct.

**City 1 is forbidden:** the roads are `1 2` and `1 3`, and the question is `2 3 1`. Both cities are children of 1. Their `low` is 1, which is not smaller than `enter[1]` = 1. So the parts are 2 and 3: NO. Correct. In the same network, `2 1 3` gives YES.

**A road twice and a road to itself:** n = 2 with the roads `1 2`, `2 1`, `2 2`. The question `1 2 2` gives NO, `2 2 1` gives YES, and `1 1 1` gives NO. Correct.

**A chain of 100,000 cities:** the search goes 100,000 cities deep, with an array instead of calls. Each city has at most one child, so the binary search has nothing to do. Correct and fast.

**A centre with 99,999 cities around it:** if the centre is forbidden, the binary search works on 99,999 children and needs 17 steps. Two different outer cities give NO. Correct.

**Official tests:** all four approaches pass the 10 CSES tests stored with this site. These have at most 10 cities. My own tests compare larger random networks with a separate slow program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Parts, a = c, a = b, repeated roads |
| Slow solutions | 5 min | One search per question, then one per forbidden city |
| The search tree | 9 min | Branches, extra roads only go up, `low` |
| Finding the branch | 4 min | Ranges of numbers, binary search |
| Code | 11 min | Search, sorted children, `part` |
| Test | 4 min | Example 2, city 1 forbidden |
| Challenges and follow-ups | 5 min | `low` or `enter`, the root |
| Reserve | 2 min | |

**Where the time should go:** into the picture with c in the middle, the part above, and the branches below. Once it is on the board, the code follows from it.

**If you get stuck:**

1. Solve it for a tree first. There, taking out c leaves the branches of its children and the part above.
2. Then add one extra road to your tree and ask which parts it joins.
3. If the binary search doesn't work out, write the version that climbs. It is correct, and you can say what is slow about it.

## 9. Interviewer challenges

### About the search

#### Why can't an extra road connect two different branches below c?

**What they are testing:** whether you can prove the property that everything rests on.

**How to reason:** take the road u–w, and look at the moment when the first of the two cities is entered.

**What I say:** "Say u is entered first. The search doesn't leave u for good before all links of u are used. One of them leads to w. So w is entered while u is still open. It may be entered directly from u or on a detour, but in both cases w is in the branch of u. So one end of every road is an ancestor of the other. Two cities in different branches aren't ancestors of each other."

**Nuance:** this is true for undirected networks and depth-first search only. A breadth-first tree has roads between branches. With one-way roads, there are roads from a later branch to an earlier one.

#### Why `enter[w]` and not `low[w]` for a visited neighbour?

**What they are testing:** the exact meaning of `low`.

**How to reason:** `low[w]` may lead further up, but over which city? What if this city is c?

**What I say:** "`low[v]` has to say what the branch touches directly. If the branch has a road to c, and c itself has a way further up, `low[c]` is that smaller number. If I took it, the branch would look as if it could get past c, although it goes through c. I tried it with the roads 1–3, 3–4, 2–3, 1–2 and the question 1 4 3. City 4 has only the road to 3, so the answer is NO. With `low[w]`, the program says YES."

**Nuance:** for bridges, where a road is lost and not a city, both versions work, if the road to the parent is skipped. That's why the wrong version is seen so often. See [[cses-necessary-roads|Necessary Roads]].

#### Is it enough to know whether c is a cut city?

**What they are testing:** whether you see the difference to the standard algorithm.

**How to reason:** a cut city is one whose loss splits the network. Does it separate *these* two cities?

**What I say:** "No. City 4 in Example 2 is a cut city. The question 1 8 4 gives NO, but 5 6 4 gives YES, because 5 and 6 are in the same part. If c is not a cut city, the answer is YES for all a and b other than c. If it is one, I need to know the parts."

**Nuance:** finding all cut cities is the task of [[cses-necessary-cities|Necessary Cities]]. The same search and the same `low` values are used, but the start needs an extra rule there.

### About the questions

#### Why does a binary search over the children work without storing where the branches end?

**What they are testing:** whether you know what your search relies on.

**How to reason:** could `enter[v]` be in a gap between two branches?

**What I say:** "There are no gaps. When one child of c is finished, the next number goes to the next child. And before the search, I check that v is in the branch of c. So `enter[v]` is in exactly one of the ranges, and the last start that isn't larger tells me which one."

**Nuance:** the check against `last[c]` is necessary. In Example 2, city 2 has the number 8, and city 4's branch ends at 7. Without the check, `2 1 4` gives NO instead of YES.

## 10. Follow-up questions the interviewer might ask

**"A road is forbidden instead of a city."**
Search again, but skip the link over which you came to a city (only this link, not a second road to the same city). A tree road from p to its child v is a bridge if `low[v]` is larger than `enter[p]`. Then the answer is NO exactly if one of a and b is in the branch of v, and the other is not. That needs only `enter` and `last`. O(n + m) preparation, O(1) per question, if the number of the road is given.

**"Two cities are forbidden at the same time."**
This is much harder. One set of `low` values doesn't describe what is left after two losses. For few questions, search each time: O(n + m) per question. There is a structure for such questions, the SPQR tree, but nobody expects it in an interview.

**"How many pairs of cities does c separate?"**
Compute the sizes of the branches, `last[v] - enter[v] + 1`. For each c, the parts are the branches that are cut off, and the part above with everything that is joined to it. If the parts have the sizes s₁, s₂, …, add up sᵢ times the number of cities in the earlier parts. O(n + m) for all c together. The result can be about 5 · 10^9, so use `long`.

**"The network may be disconnected."**
Start a new search from each city without a number, and keep counting the time. Give every city the number of its component. If a and b are in different components, the answer is NO. If c is in another component than both, it is YES. O(n + m + q log n).

**"New roads are built between the questions."**
Then the tree and the `low` values become outdated. If all roads and questions are known in advance, there are offline methods, but they are advanced. For few changes, do the search again after each change: O(n + m) per change.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Answering NO whenever c is a cut city.** Then `5 6 4` in Example 2 would be NO. What counts is whether a and b are in different parts.
- **Using only the tree.** If you ignore `low` and give every branch its own name, `1 2 3` in Example 2 gives NO instead of YES (verified). The road 1–2 goes past city 3.
- **Finding one shortest route from a to b and looking for c on it.** If c is on it, there may still be another route. In Example 1, the route 1, 2, 4 visits 2, and 1, 3, 4 doesn't.
- **Copying the root rule from the cut-city algorithm.** Here no special rule is needed.

### Implementation mistakes

> [!MISTAKE] Taking `low[w]` instead of `enter[w]`
> Both examples on this page still give the right output. But for the roads 1–3, 3–4, 2–3, 1–2 (in this order), the question `1 4 3` gives YES instead of NO (verified).

- **Comparing with `<=`.** With `low[v] <= enter[c]`, every branch looks connected, because of the road to c itself. Example 1 then gives `YES YES YES` (verified).
- **Forgetting the test for a = c.** Then the question `4 4 4` in Example 2 gives YES instead of NO, and `8 8 8` stops with an `ArrayIndexOutOfBoundsException`, because city 8 has no children (both verified).
- **Children that aren't sorted by enter number.** If the lists are filled in the order of the city numbers, `1 2 3` and `5 7 4` in Example 2 are wrong (verified).
- **A recursive search.** On a chain, it is 100,000 calls deep, and the default call stack of Java is too small for that.

## 12. Pattern recognition

**The pattern:** one depth-first search with enter numbers and low values, followed by many questions about what is left without one city. Enter numbers turn "is in the branch of" into "is in a range".

**Signals in the problem statement:**

- "A route from a to b that does not visit c", with many different c.
- The network never changes between the questions.
- Roads can be used in both directions.
- One search per question would be right, but there are 100,000 questions.

**Related problems in this list:**

- [[cses-necessary-cities|Necessary Cities]]: finds all cities whose loss splits the network.
- [[cses-necessary-roads|Necessary Roads]]: the same for roads.
- [[cses-critical-cities|Critical Cities]]: which cities are on every route between two fixed cities, with one-way flights.
- [[cses-company-queries-ii|Company Queries II]]: also asks for ancestors in a tree, many times.
- [[cses-subtree-queries|Subtree Queries]]: also uses that a branch is a range of enter numbers.

**Takeaway:** if you take one node out of a depth-first tree, there is one part above and one branch for each child. Ask each branch once whether it can get past the node.

## 13. 60-second revision card

**Key insight:** without c, a city is either in the part above c, or in the branch of a child of c. A branch belongs to the part above exactly if it touches a smaller enter number than that of c.

**Invariant:** when a city is finished, `low` is the smallest enter number that its whole branch touches, and the branch is the range from `enter` to `last`.

**Complexity:** O(n + m) preparation, O(log n) per question, O(n + m) space, no recursion.

**Code skeleton:**

```java title="Forbidden Cities with low values and sorted children"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] parent, enter, last, low, start, child;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] head = new int[n + 1];
        int[] next = new int[2 * m + 1];
        int[] to = new int[2 * m + 1];
        for (int i = 0, e = 1; i < m; i++) {
            int a = read(in), b = read(in);
            to[e] = b; next[e] = head[a]; head[a] = e++;
            to[e] = a; next[e] = head[b]; head[b] = e++;
        }

        parent = new int[n + 1];
        enter = new int[n + 1];
        last = new int[n + 1];
        low = new int[n + 1];
        int time = 0, at = 1;
        enter[1] = low[1] = ++time;
        while (at != 0) {
            int e = head[at];
            if (e != 0) {
                head[at] = next[e];
                int w = to[e];
                if (enter[w] == 0) {
                    parent[w] = at;
                    enter[w] = low[w] = ++time;
                    at = w;
                } else {
                    low[at] = Math.min(low[at], enter[w]);
                }
            } else {
                last[at] = time;
                int p = parent[at];
                if (p != 0) low[p] = Math.min(low[p], low[at]);
                at = p;
            }
        }

        int[] cityAt = new int[n + 1];
        start = new int[n + 2];
        child = new int[n];
        for (int v = 1; v <= n; v++) {
            cityAt[enter[v]] = v;
            start[parent[v] + 1]++;
        }
        for (int v = 1; v <= n + 1; v++) start[v] += start[v - 1];
        int[] free = start.clone();
        for (int t = 1; t <= n; t++) {
            int v = cityAt[t];
            child[free[parent[v]]++] = v;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = read(in), b = read(in), c = read(in);
            boolean yes = a != c && b != c && part(a, c) == part(b, c);
            out.append(yes ? "YES\n" : "NO\n");
        }
        System.out.print(out);
    }

    static int part(int v, int c) {
        if (enter[v] < enter[c] || enter[v] > last[c]) return 0;
        int lo = start[c], hi = start[c + 1] - 1;
        while (lo < hi) {
            int mid = (lo + hi + 1) >>> 1;
            if (enter[child[mid]] <= enter[v]) lo = mid; else hi = mid - 1;
        }
        return low[child[lo]] < enter[c] ? 0 : child[lo];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- a = c or b = c is NO, and must be tested first.
- `enter[w]` for visited neighbours, not `low[w]`.
- `low < enter[c]`, not `<=`.
- A city outside of the branch of c: check both ends of the range.

**What to say in one breath:** "One depth-first search gives a tree in which extra roads only go up. Without c, there is the part above and one branch for each child of c, and a branch is joined with the part above if it touches a city entered before c. For each question, I find the branches of a and b by binary search in c's children, and compare the two parts. Linear preparation, log n per question."
