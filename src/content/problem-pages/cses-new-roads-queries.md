---
problemId: cses-new-roads-queries
title: New Roads Queries
source: cses
sourceUrl: https://cses.fi/problemset/task/2101
difficulty: hard
patterns: [advanced, union-find, offline-queries, parallel-binary-search, small-to-large]
relatedLessons: [a8-union-find, a8-connected-components, a3-binary-search-on-answer, a8-mst-kruskal, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

There are n cities, numbered from 1 to n, and at first no roads. Every day, one new road is built between two cities. After m days, all m roads are there. No road is ever removed.

You get q questions. Each one names two cities a and b, and asks: after how many days can you travel from a to b for the first time? You may travel through other cities, and roads can be used in both directions. If it is never possible, the answer is -1.

**Example 1** (the CSES example)

```text
Input            Output
5 4 3            2
1 2              -1
2 3              4
1 3
2 5
1 3
3 4
3 5
```

The roads of the four days are 1–2, 2–3, 1–3 and 2–5. From 1 to 3: after day 2 there is the way 1, 2, 3. The direct road comes on day 3, but the question is about the first time. City 4 never gets a road, so the second answer is -1. From 3 to 5, the road 2–5 of day 4 is needed.

**Example 2** (an extra example)

- Input: `7 6 5`, then the roads `1 2`, `3 4`, `5 6`, `2 1`, `2 4`, `6 3`, then the questions `1 4`, `5 1`, `3 4`, `2 2`, `7 1`
- Output: `5`, `6`, `2`, `0`, `-1`
- Why: the cities 1 and 4 are in two different parts until the road 2–4 of day 5. The road of day 4 is a second road between 1 and 2, and it changes nothing. A traveller from 2 to 2 is there from the beginning, so the answer is 0.

**What the problem statement guarantees**

- 1 ≤ n, m, q ≤ 2 · 10^5.
- 1 ≤ a, b ≤ n, for roads and for questions.
- The roads are given in the order in which they are built, one per day.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It is easy to check whether two cities are connected on one given day. The difficulty is to find the first such day, for 200,000 pairs.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve one single question first, as slowly as you like.
3. Then ask how you can answer all questions while you look at each day only once.
4. Look closely at your data structure after the last day. Does it still remember when things happened?
5. Test with both examples, with a = b, with a road from a city to itself, and with cities that never meet.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Roads are never removed. So once two cities are connected, they stay connected. For one pair of cities, the days look like this: no, no, no, yes, yes, yes. You look for the first yes.

> [!HINT] Hint 2: the kind of tool you need
> Groups of cities that only ever merge are the task of union-find. In union-find, each merge creates one link from a root to another root. How much would it cost to write the day next to this link? And what does the way from a city up to its root tell you then?

> [!HINT] Hint 3: almost the whole plan
> Build the union-find with all roads. Always hang the smaller tree below the larger one, store the day on the link, and do not shorten the ways afterwards. Then no city is deeper than log₂ n, and the days on the way up get larger and larger. For a question, compare the links above a and b, and climb the one with the smaller day. Repeat until both are at the same place. The last day that you climbed is the answer.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 2, -1, 4
- [ ] A question with a = b gives 0
- [ ] A second road between connected cities changes no answer
- [ ] I can say how I find the first day without testing every day
- [ ] I know the number of steps for one question when n = 200,000

## 3. Interview script: understand the problem (≈4 min)

**Me:** One road per day, and nothing is ever removed. So the map only grows. "After how many days" means the number of the day on which a and b become connected?

**Interviewer:** Yes. The road of day d can be used from day d on.

**Me:** And connected means by any way, not only by a direct road. In the example, 1 and 3 are connected on day 2 through city 2.

**Interviewer:** Right.

**Me:** What about a question with the same city twice? I'd say 0 days, since I'm already there.

**Interviewer:** That's right.

**Me:** Let me draw the groups of connected cities for the example, day by day.

```text
day 0    {1} {2} {3} {4} {5}
day 1    {1 2} {3} {4} {5}          road 1-2
day 2    {1 2 3} {4} {5}            road 2-3     1 and 3 meet here
day 3    {1 2 3} {4} {5}            road 1-3     nothing changes
day 4    {1 2 3 5} {4}              road 2-5     3 and 5 meet here
```

**Me:** So the answer for a and b is the day on which their two groups merge. There can be 200,000 roads, but at most n − 1 of them merge something. All other roads lie inside a group.

**Interviewer:** Good observation. May you read all questions before answering?

**Me:** The input is one file, so I can. I'll tell you which of my solutions needs that, and which one doesn't.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, m, q ≤ 2 · 10^5 | q · m = 4 · 10^10 is too much. Each question may cost a few dozen steps, not a walk through all days. |
| 1 ≤ a, b ≤ n | a = b is not excluded, neither for roads nor for questions. |
| Roads come in the order of the days | No sorting is needed. The number of the line is the day. |
| Time limit 1 s | There are up to 800,003 numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Connected by any way counts | I need groups of cities, not direct neighbours. |
| a = b has the answer 0 | The day before the first road is a real answer, different from -1. |
| All questions may be read first | Then the questions can be answered in any order. This is called **offline**. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The same road may be built twice | The statement doesn't exclude it. Such a road merges nothing. |
| A road may lead from a city to itself | Also not excluded. It merges nothing either. |

### Edge cases I will keep in mind

- One city, with a road to itself, and a question about it.
- A question with a = b.
- Roads that change nothing: a road to itself, and a second road.
- Cities in two groups that never meet.
- The same question in both directions.
- The two cities meet only on the last day.

## 4. Think out loud: from first idea to best solution

> "First I test each day for each question. Then I notice two kinds of repeated work. The groups are built again for every question, so I build them once, day by day. After that, each question is still asked on every day. But its answers are first only no, and then only yes. That smells like binary search. At the end I'd like to have a structure that remembers the days by itself."

### Approach 1: Search on every day, for every question (too slow)

#### What I say out loud

> "For one question, I go through the days 0, 1, 2, and so on. On each day, I take only the roads built so far, start in a, and see which cities I can reach. If b is among them, this is the first day."

#### Intuition

It is what you would do with a map and a pencil. Mark city a. Then go through the list of roads: if exactly one end of a road is marked, mark the other end too. Repeat until nothing new is marked.

#### Algorithm

1. Store all roads.
2. For each question, try day = 0, 1, …, m.
3. On each day, mark a. Go through the roads 1 to day and mark the other end of each road that leads out of the marked cities. Repeat this until a round marks nothing new, or until b is marked.
4. If b is marked, print the day. If no day works, print -1.

#### Why it is correct

The marked cities are always connected with a, because each new one hangs on a road from a marked one. When a round marks nothing new, no road leads out of the marked cities, so nothing else can be reached. The days are tried from the smallest to the largest, so the first yes is the first possible day.

#### Dry run

Example 1.

| Question | Day | Cities reached from a | b reached? |
|---|---|---|---|
| 1 → 3 | 0 | 1 | no |
| | 1 | 1, 2 | no |
| | 2 | 1, 2, 3 | yes: answer 2 |
| 3 → 4 | 0 | 3 | no |
| | 1 | 3 | no |
| | 2 | 1, 2, 3 | no |
| | 3 | 1, 2, 3 | no |
| | 4 | 1, 2, 3, 5 | no: answer -1 |
| 3 → 5 | 0 | 3 | no |
| | 1 | 3 | no |
| | 2 | 1, 2, 3 | no |
| | 3 | 1, 2, 3 | no |
| | 4 | 1, 2, 3, 5 | yes: answer 4 |

The second and the third question do the same searches again.

#### Java code

```java title="Approach 1: search on every day, for every question (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] from = new int[m + 1], to = new int[m + 1];   // the road of day d
        for (int d = 1; d <= m; d++) {
            from[d] = read(in);
            to[d] = read(in);
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            out.append(firstDay(n, from, to, read(in), read(in))).append('\n');
        }
        System.out.print(out);
    }

    static int firstDay(int n, int[] from, int[] to, int a, int b) {
        for (int day = 0; day < from.length; day++) {
            if (canTravel(n, from, to, day, a, b)) return day;
        }
        return -1;
    }

    /** Spreads from city a over the roads of the days 1 to day, until nothing new is reached. */
    static boolean canTravel(int n, int[] from, int[] to, int day, int a, int b) {
        boolean[] reached = new boolean[n + 1];
        reached[a] = true;
        boolean grows = true;
        while (grows && !reached[b]) {
            grows = false;
            for (int d = 1; d <= day; d++) {
                if (reached[from[d]] != reached[to[d]]) {   // the road leads out of the reached cities
                    reached[from[d]] = true;
                    reached[to[d]] = true;
                    grows = true;
                }
            }
        }
        return reached[b];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(q · m² · n)** in the worst case. There are q questions with up to m + 1 days each. One search has at most n rounds, because every round except the last one marks a new city, and a round reads up to m roads.

A real breadth-first search with neighbour lists needs only O(n + m) per day. But q · m · (n + m) is still 1.6 · 10^16 for the largest input, so I don't write it.

#### Space complexity

**O(n + m)**: the roads and the marks.

#### The bridge to the next approach

> "The groups of cities on day 5 don't depend on the question. I compute them again for each one. So I turn the loops around: the days are outside, and all questions are asked inside. From one day to the next, at most two groups merge. For that I know a data structure: union-find."

### Approach 2: Build the groups once and ask all open questions each day (too slow)

#### What I say out loud

> "I keep the groups in a union-find. Each day, I merge the two groups of the new road. Then I go through all questions that have no answer yet, and check whether their two cities are now in the same group."

#### Intuition

**Union-find** stores each group as a tree. Every city points to a parent, and the city at the top points to itself. It is called the **root**, and it is the name of the group. `find(city)` climbs to the root. Two cities are in the same group exactly when they have the same root. A merge lets one root point to the other one.

[[cses-road-construction|Road Construction]] builds this step by step, and [[a8-union-find|the lesson about union-find]] explains the details. Two habits keep it fast: the smaller tree goes below the larger one, and `find` shortens the way while it climbs.

#### Algorithm

1. Read all roads and all questions. All answers start with -1.
2. Every city is its own group.
3. For each day from 0 to m: merge the two groups of today's road (not on day 0). Then check all questions without an answer. If the roots of a and b are equal, the answer is today.
4. Print all answers.

#### Why it is correct

**Invariant:** after day d, two cities have the same root exactly when they are connected by the roads 1 to d. It is true on day 0. A new road connects everything in one group with everything in the other one, and that is what the merge does.

Each question is checked on every day until the first yes. So it gets the first day on which its cities are connected. Day 0 takes care of a = b.

#### Dry run

Example 1.

| Day | Road | Roots of the cities 1, 2, 3, 4, 5 | Answers so far |
|---|---|---|---|
| 0 | none | 1, 2, 3, 4, 5 | -1, -1, -1 |
| 1 | 1–2 | 2, 2, 3, 4, 5 | -1, -1, -1 |
| 2 | 2–3 | 2, 2, 2, 4, 5 | 2, -1, -1 |
| 3 | 1–3 | 2, 2, 2, 4, 5 | 2, -1, -1 |
| 4 | 2–5 | 2, 2, 2, 4, 2 | 2, -1, 4 |

#### Java code

```java title="Approach 2: build the groups once and ask all open questions each day (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] from = new int[m + 1], to = new int[m + 1];   // the road of day d
        for (int d = 1; d <= m; d++) {
            from[d] = read(in);
            to[d] = read(in);
        }
        int[] a = new int[q], b = new int[q], answer = new int[q];
        for (int i = 0; i < q; i++) {
            a[i] = read(in);
            b[i] = read(in);
        }
        Arrays.fill(answer, -1);

        int[] parent = new int[n + 1], size = new int[n + 1];
        for (int c = 1; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
        }
        for (int day = 0; day <= m; day++) {
            if (day > 0) union(parent, size, from[day], to[day]);
            askOpen(parent, a, b, answer, day);
        }
        StringBuilder out = new StringBuilder();
        for (int v : answer) out.append(v).append('\n');
        System.out.print(out);
    }

    /** Asks every question that has no answer yet. */
    static void askOpen(int[] parent, int[] a, int[] b, int[] answer, int day) {
        for (int i = 0; i < a.length; i++) {
            if (answer[i] == -1 && find(parent, a[i]) == find(parent, b[i])) answer[i] = day;
        }
    }

    /** The representative of the city's group. */
    static int find(int[] parent, int city) {
        while (parent[city] != city) {
            parent[city] = parent[parent[city]];            // shorten the way for later calls
            city = parent[city];
        }
        return city;
    }

    static void union(int[] parent, int[] size, int a, int b) {
        a = find(parent, a);
        b = find(parent, b);
        if (a == b) return;
        if (size[a] > size[b]) {
            int h = a;
            a = b;
            b = h;
        }
        parent[a] = b;                                      // the smaller tree goes below the larger one
        size[b] += size[a];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + m · q · α(n))** in the worst case. The merging is cheap: with both habits, a sequence of finds costs O(α(n)) per find on average, and α(n) is at most 4 for every n that fits into a computer. But questions that never get an answer are asked on each of the m + 1 days. With 200,000 questions about cities that never meet, that is 4 · 10^10 checks.

#### Space complexity

**O(n + m + q)**: the union-find, the roads and the questions.

#### The bridge to the next approach

> "Each question hears 'no, no, no' and then once 'yes'. I check every single day, although the answers are sorted: first all no, then all yes. For sorted answers, binary search needs only about 18 checks instead of 200,000. The problem is that a check at day 1,000 needs the groups of day 1,000, and I can't jump between days. But I can walk through the days once, and serve all questions on the way that want to look at this day."

### Approach 3: Binary search for all questions at the same time

#### What I say out loud

> "Every question has its own range of possible days and wants to test the middle of it. I write each question on the list of its middle day. Then I build all roads once from the beginning, and on each day I answer the questions on its list. After this walk, each range is only half as long. I repeat the walk about 18 times."

#### Intuition

This is called **parallel binary search**. An ordinary binary search for a question would have to build the groups for each tested day. Here, one walk through the days is shared by all questions.

These are the ranges for the three questions of Example 1. Day 5 stands for "never", because there are only four days:

```text
days            0    1    2    3    4    5 = never

start           [------------------------]    all three questions, middle 2
after walk 1    [---------]                   question 1 -> 3: yes on day 2
                               [---------]    3 -> 4 and 3 -> 5: no on day 2
after walk 2              []                  1 -> 3: no on day 1, so 2
                                        []    3 -> 4: no on day 4, so never
                               [----]         3 -> 5: yes on day 4
after walk 3                        []        3 -> 5: no on day 3, so 4
```

Notice that the questions test different days in the second walk, day 1 and day 4. Still, one walk is enough for both.

#### Algorithm

1. For each question, set `low = 0` and `high = m + 1`. The value m + 1 means never.
2. As long as a question has `low < high`: put each such question on the list of the day `mid = (low + high) / 2`.
3. Start with an empty union-find. For each day from 0 to m, merge today's road, then check the questions on today's list.
4. If a and b are connected on day `mid`, set `high = mid`. Otherwise set `low = mid + 1`. Go back to step 2.
5. The answer is `low`, or -1 if it is m + 1.

#### Why it is correct

**Invariant:** the first day on which a and b are connected lies between `low` and `high`, where m + 1 stands for never. It is true at the start.

If they are connected on day `mid`, the first day is `mid` or earlier. If they are not, it is later, because roads are never removed: a no on day `mid` means a no on all days before. So the invariant stays true in both cases.

The range gets shorter in each walk, because `mid` is at least `low` and less than `high`. When `low` and `high` are equal, only one possibility is left. The middle day is never m + 1, so each tested day really exists.

[[a3-binary-search-on-answer|Binary search on the answer]] is the same idea for one single question.

#### Dry run

Example 1. The questions are 1 → 3, 3 → 4 and 3 → 5.

| Walk | Day | Question | Connected? | New range |
|---|---|---|---|---|
| 1 | 2 | 3 → 5 | no | 3 to 5 |
| 1 | 2 | 3 → 4 | no | 3 to 5 |
| 1 | 2 | 1 → 3 | yes | 0 to 2 |
| 2 | 1 | 1 → 3 | no | 2 to 2, done |
| 2 | 4 | 3 → 5 | yes | 3 to 4 |
| 2 | 4 | 3 → 4 | no | 5 to 5, done |
| 3 | 3 | 3 → 5 | no | 4 to 4, done |

The answers are 2, never (-1) and 4. The lists are filled at the front, so the last question comes first in walk 1.

#### Java code

```java title="Approach 3: binary search for all questions at the same time"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] from = new int[m + 1], to = new int[m + 1];   // the road of day d
        for (int d = 1; d <= m; d++) {
            from[d] = read(in);
            to[d] = read(in);
        }
        int[] a = new int[q], b = new int[q];
        int[] low = new int[q], high = new int[q];          // the answer lies in low..high
        for (int i = 0; i < q; i++) {
            a[i] = read(in);
            b[i] = read(in);
            high[i] = m + 1;                                // m + 1 stands for "never"
        }

        int[] parent = new int[n + 1], size = new int[n + 1];
        int[] first = new int[m + 1], next = new int[q];    // first[d] -> next -> ... : questions for day d
        boolean open = true;
        while (open) {
            open = false;
            Arrays.fill(first, -1);
            for (int i = 0; i < q; i++) {
                if (low[i] < high[i]) {
                    int mid = (low[i] + high[i]) / 2;
                    next[i] = first[mid];
                    first[mid] = i;
                    open = true;
                }
            }
            for (int c = 1; c <= n; c++) {
                parent[c] = c;
                size[c] = 1;
            }
            for (int day = 0; open && day <= m; day++) {    // build all roads again, one per day
                if (day > 0) union(parent, size, from[day], to[day]);
                for (int i = first[day]; i != -1; i = next[i]) {
                    if (find(parent, a[i]) == find(parent, b[i])) high[i] = day;
                    else low[i] = day + 1;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int v : low) out.append(v > m ? -1 : v).append('\n');
        System.out.print(out);
    }

    /** The representative of the city's group. */
    static int find(int[] parent, int city) {
        while (parent[city] != city) {
            parent[city] = parent[parent[city]];            // shorten the way for later calls
            city = parent[city];
        }
        return city;
    }

    static void union(int[] parent, int[] size, int a, int b) {
        a = find(parent, a);
        b = find(parent, b);
        if (a == b) return;
        if (size[a] > size[b]) {
            int h = a;
            a = b;
            b = h;
        }
        parent[a] = b;                                      // the smaller tree goes below the larger one
        size[b] += size[a];
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The list of a day is stored in two arrays: `first[day]` is the first question, and `next[i]` is the question after question i. This needs no objects.

#### Time complexity

**O((n + (m + q) · α(n)) · log m)** in the worst case. A range has at most m + 2 = 200,002 possible values, so 18 walks are enough. Each walk resets the union-find in O(n), merges m roads and checks each open question once.

I counted the calls of `find` for the largest inputs that I tried: between 11 and 15 million. On my laptop, the program needed 0.15 to 0.22 seconds for these files.

#### Space complexity

**O(n + m + q)**.

#### The bridge to the next approach

> "This is fast enough. But I build the same groups 18 times and forget them each time. The union-find of the last day contains every merge that ever happened: each merge made exactly one link. If I write the day on the link, the finished tree knows the whole history. The only thing that destroys it is the shortening of the ways, because it removes links. So can I live without the shortening?"

### Approach 4: Write the day on each link (recommended)

#### What I say out loud

> "I build one union-find, and each link gets the number of the day on which it was made. I hang the smaller tree below the larger one, but I don't shorten any way. Then a city is at most log₂ n links below its root. For a question, I climb from both cities. I always take the older one of the two next links, until both sides meet. The last link I took tells me the day."

#### Intuition

This is the finished tree for Example 2. City 7 stays alone:

```mermaid title="Example 2 after day 6: every link knows its day"
flowchart BT
    C1["city 1"] -->|"day 1"| C2["city 2"]
    C2 -->|"day 5"| C4["city 4 (root)"]
    C3["city 3"] -->|"day 2"| C4
    C5["city 5"] -->|"day 3"| C6["city 6"]
    C6 -->|"day 6"| C4
    C7["city 7 (root)"]
```

Notice two things. First, there is no link with day 4, because the road of day 4 merged nothing. Second, on each way up, the days get larger: 1 then 5, and 3 then 6. A link from 2 to 4 can only be made while 2 is a root, and city 1 was hung below it before that.

Now the tree can answer questions about the past. "Who was the root of city 5 on day 4?" Climb only over links with days up to 4: from 5 to 6, and stop. So on day 4, city 5 belonged to the group of 6.

Two cities are connected on day d if both have the same root on that day. So I could let the day grow slowly and move both cities up whenever a link becomes valid. The next interesting day is always the smaller one of the two next links. That is the whole climb.

#### Algorithm

1. Every city is a root with size 1 and the link day NEVER.
2. For each day: find the roots of the two ends. If they are equal, do nothing. Otherwise hang the root of the smaller tree below the other one, add the sizes, and store the day at the root that was moved.
3. For a question, start with day = 0. While a and b are different:
   - Look at the link above a and the link above b. Take the one with the smaller day.
   - If this day is NEVER, both are roots. Return -1.
   - Otherwise remember this day and move that city to its parent.
4. When both are at the same city, return the remembered day.

#### Why it is correct

**The days grow on the way up.** When city c is hung below p, p is a root. The link above p is made later, if ever. And there is at most one link per day, so the days are strictly larger from link to link.

**The root on day d.** Without shortening, a link never changes after it was made. So the root of c on day d is found by climbing over all links with a day up to d. Because of the growing days, they are exactly the first links of the way.

**The climb finds the first day.** Look at a moment when the two current places are different, and let d be the smaller one of the two next days. All links that were climbed so far have a day smaller than d. The reason is that each step took the smaller next day, and the link after it is even later. So the current places are the roots of a and b on day d − 1. They are different, so a and b were not connected on day d − 1.

Then the program climbs the link of day d. If both places are now equal, a and b have the same root on day d. They are connected on day d and not on day d − 1, so d is the first day. If the places are still different, the argument continues with the next day.

If both next days are NEVER, the two places are the final roots. They are different, so the cities never meet. And if a = b, there is no step, and the answer is 0.

**No way is longer than log₂ n.** Follow one city. Its way to the root gets one link longer only when its tree is hung below another tree that is at least as large. So the size of its tree at least doubles. Starting with 1, this can happen at most log₂ n times. For n = 200,000 that is 17.

**The 30-second version to say to the interviewer:**

> "Union-find with union by size and without path compression. Each link stores its day. On every way to the root, the days increase, so the root at time d is found by climbing the links up to d. For a question, I climb from both cities, always over the older link. While the places differ, the cities are not connected yet. The link that brings them together is the first day. Union by size keeps every way at most log n long, so a question costs at most two times 17 steps."

#### Dry run

First the building for Example 2.

| Day | Road | Roots | What happens | Parents of 1 to 7 |
|---|---|---|---|---|
| 1 | 1–2 | 1 and 2 | 1 goes below 2 | 2, 2, 3, 4, 5, 6, 7 |
| 2 | 3–4 | 3 and 4 | 3 goes below 4 | 2, 2, 4, 4, 5, 6, 7 |
| 3 | 5–6 | 5 and 6 | 5 goes below 6 | 2, 2, 4, 4, 6, 6, 7 |
| 4 | 2–1 | 2 and 2 | nothing | 2, 2, 4, 4, 6, 6, 7 |
| 5 | 2–4 | 2 and 4 | both have size 2; 2 goes below 4 | 2, 4, 4, 4, 6, 6, 7 |
| 6 | 6–3 | 6 and 4 | size 2 and size 4; 6 goes below 4 | 2, 4, 4, 4, 6, 4, 7 |

Then the questions. "Next day" is the day on the link above a place, and N means NEVER.

| Question | Place 1 (next day) | Place 2 (next day) | Step |
|---|---|---|---|
| 1, 4 | 1 (1) | 4 (N) | climb from 1 to 2, day 1 |
| | 2 (5) | 4 (N) | climb from 2 to 4, day 5; both at 4: answer 5 |
| 5, 1 | 5 (3) | 1 (1) | climb from 1 to 2, day 1 |
| | 5 (3) | 2 (5) | climb from 5 to 6, day 3 |
| | 6 (6) | 2 (5) | climb from 2 to 4, day 5 |
| | 6 (6) | 4 (N) | climb from 6 to 4, day 6; both at 4: answer 6 |
| 3, 4 | 3 (2) | 4 (N) | climb from 3 to 4, day 2; both at 4: answer 2 |
| 2, 2 | 2 (5) | 2 (5) | the same city: answer 0 |
| 7, 1 | 7 (N) | 1 (1) | climb from 1 to 2, day 1 |
| | 7 (N) | 2 (5) | climb from 2 to 4, day 5 |
| | 7 (N) | 4 (N) | two roots: answer -1 |

Look at the question 5, 1. The program changes sides several times, and the days that it climbs are 1, 3, 5, 6. They are sorted, as if time were passing.

#### Java code

```java title="Approach 4: write the day on each link (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    static final int NEVER = Integer.MAX_VALUE;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] parent = new int[n + 1], size = new int[n + 1];
        int[] linked = new int[n + 1];                      // the day on which the city got its parent
        for (int c = 1; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
        }
        Arrays.fill(linked, NEVER);                         // a root has no link yet

        for (int day = 1; day <= m; day++) {
            int a = root(parent, read(in)), b = root(parent, read(in));
            if (a == b) continue;                           // already connected: this road changes nothing
            if (size[a] > size[b]) {
                int h = a;
                a = b;
                b = h;
            }
            parent[a] = b;                                  // the smaller tree goes below the larger one
            size[b] += size[a];
            linked[a] = day;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            out.append(firstDay(parent, linked, read(in), read(in))).append('\n');
        }
        System.out.print(out);
    }

    /** Climbs without shortening the way: the tree must keep its shape. */
    static int root(int[] parent, int city) {
        while (parent[city] != city) city = parent[city];
        return city;
    }

    /** The day on which a and b got the same root, or -1. */
    static int firstDay(int[] parent, int[] linked, int a, int b) {
        int day = 0;
        while (a != b) {
            if (linked[a] > linked[b]) {                    // a is the one whose link is older
                int h = a;
                a = b;
                b = h;
            }
            if (linked[a] == NEVER) return -1;              // two different roots
            day = linked[a];
            a = parent[a];
        }
        return day;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

In `firstDay`, the program exchanges a and b so that a always has the older link. This is allowed, because the question is the same in both directions.

#### Time complexity

**O(n + (m + q) · log n)** in the worst case. Each day climbs from two cities, and each question climbs at most log₂ n links on each side. No way is longer than 17 links for n = 200,000.

I counted the climbed links in the questions, with 200,000 questions in each run:

| Input | Longest climb to a root while building | Links climbed by all questions |
|---|---|---|
| random roads | 7 | 742,118 |
| a line of cities, built from left to right | 1 | 399,995 |
| the same line, days in random order | 8 | 2,375,487 |
| groups that double each time (n = 131,072) | 16 | 3,198,068 |

My laptop needed between 0.08 and 0.13 seconds for these files, including the start of Java. This is one laptop, so take it as a rough size.

#### Space complexity

**O(n)**: three arrays of n + 1 numbers. The roads and the questions don't have to be stored.

#### The bridge to the next approach

> "I'm done with the main solution. But there is another way to think about it that I'd like to mention. Here, the questions go to the tree and look for the day. I can also give the questions to the groups, and let the merge of the two groups answer them."

### Alternative: Give the questions to the groups

#### What I say out loud

> "Each question leaves a slip of paper at both of its cities. A group owns all slips of its cities. When two groups merge, I read the slips of the smaller group. If the other slip of the question lies in the larger group, then today is the first day. Then the smaller pile is added to the larger one."

#### Intuition

A question gets its answer at exactly one moment: when the group with one slip merges with the group with the other slip. So at a merge, I only have to look at the slips of one of the two groups. If I always read the smaller pile, no slip is read too often. This idea is called **small to large**.

```text
before day 5 of Example 2 (qk = slip of question k):

group {3, 4}    slips q3 q3 q1            <- smaller, read this one
group {1, 2}    slips q1 q2 q4 q4 q5

q3: already answered on day 2
q1: the other slip lies in {1, 2}         -> answer 5
```

Notice that q2 and q5 are not touched. Their other slips are in groups that don't take part in this merge.

#### Algorithm

1. Read everything. Put a slip for each question at city a and at city b. If a = b, the answer is 0.
2. The weight of a group is the number of its cities plus the number of its slips.
3. On each day, find the two groups. If they are different, let A be the one with the smaller weight.
4. For each slip of A: if its question has no answer and the other slip belongs to the larger group, the answer is today.
5. Append the slips of A to the other group, add the weights, and merge the groups in the union-find.
6. Questions without an answer get -1.

#### Why it is correct

**Invariant:** each slip lies in the pile of the group that contains its city. A merge moves the whole pile, so this stays true.

A question is answered on the day when its two cities come into the same group. On this day, one of its slips is in the smaller group, and the other one is in the larger group. The program reads all slips of the smaller group, so it finds the question. And it gives an answer only if the other slip is in the other group of this merge. So no answer comes on a wrong day.

#### Dry run

Example 2. The groups are named by their roots.

| Day | Road | Merge | Slips that are read | New answers |
|---|---|---|---|---|
| 1 | 1–2 | 2 goes into 1 | q4, q4 | none, q4 has the answer 0 already |
| 2 | 3–4 | 3 goes into 4 | q3 | q3: day 2 |
| 3 | 5–6 | 6 goes into 5 | none | |
| 4 | 2–1 | same group | | |
| 5 | 2–4 | 4 goes into 1 | q3, q3, q1 | q1: day 5 |
| 6 | 6–3 | 5 goes into 1 | q2 | q2: day 6 |

Question 5 is about city 7, which never gets a road. It keeps the answer -1.

#### Java code

```java title="Alternative: give the questions to the groups"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] from = new int[m + 1], to = new int[m + 1];   // the road of day d
        for (int d = 1; d <= m; d++) {
            from[d] = read(in);
            to[d] = read(in);
        }
        int[] answer = new int[q];
        // Slip e belongs to question e / 2. It lies in the group of city[e]; city[e ^ 1] is the other end.
        int[] city = new int[2 * q], next = new int[2 * q];
        int[] first = new int[n + 1], last = new int[n + 1];
        int[] weight = new int[n + 1];                      // cities plus slips of the group
        Arrays.fill(weight, 1);
        Arrays.fill(first, -1);
        Arrays.fill(answer, -1);
        for (int e = 0; e < 2 * q; e++) {
            city[e] = read(in);
            if (e % 2 == 1 && city[e] == city[e - 1]) answer[e / 2] = 0;
            next[e] = first[city[e]];
            if (first[city[e]] == -1) last[city[e]] = e;
            first[city[e]] = e;
            weight[city[e]]++;
        }

        int[] parent = new int[n + 1];
        for (int c = 1; c <= n; c++) parent[c] = c;
        for (int day = 1; day <= m; day++) {
            int a = find(parent, from[day]), b = find(parent, to[day]);
            if (a == b) continue;
            if (weight[a] > weight[b]) {
                int h = a;
                a = b;
                b = h;
            }
            for (int e = first[a]; e != -1; e = next[e]) {  // read all slips of the smaller group
                if (answer[e / 2] == -1 && find(parent, city[e ^ 1]) == b) answer[e / 2] = day;
            }
            if (first[a] != -1) {                           // hang its slips in front of the others
                next[last[a]] = first[b];
                if (first[b] == -1) last[b] = last[a];
                first[b] = first[a];
            }
            weight[b] += weight[a];
            parent[a] = b;
        }
        StringBuilder out = new StringBuilder();
        for (int v : answer) out.append(v).append('\n');
        System.out.print(out);
    }

    /** The representative of the city's group. */
    static int find(int[] parent, int city) {
        while (parent[city] != city) {
            parent[city] = parent[parent[city]];            // shorten the way for later calls
            city = parent[city];
        }
        return city;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The slips have the numbers 0 to 2q − 1. The two slips of question i are 2i and 2i + 1, so `e ^ 1` is the other slip of the same question. The piles are linked lists in arrays. Because each pile knows its last slip, two piles are joined in O(1).

#### Time complexity

**O(n + (m + q · log(n + q)) · log(n + q))** in the worst case. A slip is read only when its group is the lighter one. After the merge, the weight of its group is at least twice as large. The total weight is n + 2q, so each slip is read at most log₂(n + 2q) times. For the largest input that is 19.

Each slip that is read may call `find`. For the same reason, no way in the union-find is longer than log₂(n + 2q) links. That is the second logarithm. Since `find` also shortens the ways, most calls need far fewer steps.

In my runs, the programs read between 199,999 and 3,182,467 slips. The largest number came from the groups that double.

#### Space complexity

**O(n + m + q)**: here, all roads and questions are stored.

## 5. Comparison table

n = number of cities, m = number of roads (days), q = number of questions. α(n) is a number that grows extremely slowly, at most 4 in practice. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search on every day | O(q · m² · n) | O(q · m² · n) | O(n + m) |
| 2. Ask all open questions each day | O(n + m · q · α(n)) | O(n + m · q · α(n)) | O(n + m + q) |
| 3. Parallel binary search | O((n + (m + q) · α(n)) · log m) | O((n + (m + q) · α(n)) · log m) | O(n + m + q) |
| 4. Day on each link | O(n + (m + q) · log n) | O(n + (m + q) · log n) | O(n) |
| Alternative: questions in the groups | O(n + (m + q · log(n + q)) · log(n + q)) | O(n + (m + q · log(n + q)) · log(n + q)) | O(n + m + q) |

The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search on every day | No data structure needed | Hopeless for large inputs | To explain the problem, or to test other programs |
| 2. Ask all open questions each day | Short, one walk through the days | Up to 4 · 10^10 checks | If there are only some hundred questions |
| 3. Parallel binary search | Works for many other "first day" questions | Builds everything 18 times; offline | If the check on a day is more than "same group?" |
| 4. Day on each link | Shortest fast code, answers questions one by one | Works only for connections | The answer in an interview |
| Alternative: questions in the groups | One walk; also works for other things that groups collect | Offline, needs care with the lists | If groups must carry more information anyway |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. The code is a union-find with one extra array and a loop of a few lines. It uses the least memory, and it doesn't need to know the questions in advance.

**Is it optimal?** For this input, log n is at most 17, and most of the time goes into reading the input. In the worst case, any correct program must read essentially all roads and questions, so Ω(m + q) is a lower bound. I don't claim that the log n is necessary.

**When another one is better in practice:** if the question changes from "are they connected?" to something like "does the group of a have at least 1,000 cities?", parallel binary search is easier to adapt. If groups have to carry lists or counts, small to large is the natural way.

**Where to stop:** after Approach 4. Say in one sentence that parallel binary search would work too. Many interviewers wait for that word, and it shows that you know the general tool.

## 7. Interview script: code it and test it

### What I say while coding

> "I start with a normal union-find: parent and size. The third array is `linked`, the day on which a city got its parent. For a root this is NEVER, a very large number. That saves a special case, because a root always loses the comparison."

> "`root` climbs without changing anything. I leave out path compression on purpose. It would remove the links that I need later. The union by size keeps the ways short."

> "If both ends have the same root, I skip the road. It must not overwrite any day."

> "In a question, I exchange a and b so that a has the older link. If even this one is NEVER, both are roots, and I return -1. Otherwise I climb one link."

> "The variable `day` doesn't need a maximum. The days come in growing order, so the last one is the largest."

### Testing out loud

**A normal case, Example 1:** the links are 1 → 2 (day 1), 3 → 2 (day 2) and 5 → 2 (day 4). Question 1, 3: climb 1 → 2 on day 1, then 3 → 2 on day 2. They meet, the answer is 2. Question 3, 4: climb 3 → 2, then both 2 and 4 are roots, so -1. Question 3, 5: climb 3 → 2 on day 2, then 5 → 2 on day 4, so 4. Correct.

**One city, `1 1 1` with the road `1 1` and the question `1 1`:** both ends of the road have the same root, so there is no link. The question has a = b, and the loop doesn't start. It prints `0`. Correct.

**Roads that change nothing, `2 3 3` with the roads `1 1`, `1 2`, `2 1` and the questions `1 2`, `2 1`, `2 2`:** only day 2 makes a link. The third road is skipped. It prints `2`, `2`, `0`. The second question is the first one in the other direction, and the third one has a = b. Correct.

**Two groups that never meet, `4 2 2` with the roads `1 2`, `3 4` and the questions `1 3`, `2 4`:** the first question climbs 1 → 2 and 3 → 4 and then finds two roots. The second one starts with two roots. It prints `-1` and `-1`. Correct.

**The last day, `4 3 4` with the roads `1 2`, `2 3`, `3 4` and the questions `4 1`, `1 4`, `2 3`, `1 2`:** the cities 1 and 4 meet on day 3, the last one. Both directions give the same. It prints `3`, `3`, `2`, `1`. Correct.

**Official tests:** this site stores one CSES test, with 100 cities, 100 roads and 100 questions. All programs on this page pass it. One test is not much. So I also compared the programs with a slow method on 1,500 random maps, and Approaches 3 and 4 and the alternative on inputs with 200,000 cities whose answers I know.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | First day, any way counts, a = b, never |
| Slow ways | 6 min | Search per day; one union-find with all questions |
| Parallel binary search | 6 min | No, no, yes, yes; one walk for all questions |
| Day on each link | 9 min | Draw the tree, growing days, no path compression |
| Code | 9 min | Union by size, the climb |
| Test | 4 min | Example 1, never, a = b |
| Challenges and follow-ups | 6 min | Why the depth is small, removals |
| Reserve | 1 min | |

**Where the time should go:** into the drawing of the tree with the days. Once you see that the days grow on the way up, the climb is easy to write.

**If you get stuck:**

1. Forget the questions and say what you know about the groups: they only merge, at most n − 1 times.
2. If you don't find the tree idea, write parallel binary search. It is a complete and fast solution.
3. If you are unsure about the climb, use a simpler method for one question: collect all places with their days on the way of a, then climb from b until you find one of them. The answer is the larger one of the two last days.

## 9. Interviewer challenges

### About the tree

#### You always learn to use path compression. Why do you leave it out?

**What they are testing:** whether you know what the two optimizations do, or only use them together out of habit.

**How to reason:** path compression keeps the groups right, but it changes the links. Are the links needed later?

**What I say:** "Path compression makes a city point directly to a higher place. The groups stay the same, but the day on the link then belongs to an older link. My answers depend on the history, so I need the links as they were made. I can afford it: union by size alone already limits every way to 17 links."

**Nuance:** Examples 1 and 2 don't show the mistake. With the roads `1 4`, `3 2`, `3 1`, `3 1`, the question `1 3` should give 3. With path compression it gives 2 (verified). You could also compress and store the largest day of the skipped links, but then you can no longer look at the time in between.

#### What happens without union by size?

**What they are testing:** whether you know where the log n comes from.

**How to reason:** find the input that makes the tree as deep as possible.

**What I say:** "The answers stay right, but the tree can become a chain. If the roads are 1–2, 2–3, 3–4 and so on, and I always hang the first root below the second one, then city 1 is n − 1 links below the root. I counted it for n = 200,000 and random questions: 13,332,967,941 climbed links, instead of 399,995 with union by size."

**Nuance:** union by rank, where the smaller height goes below the larger one, gives the same log₂ n limit. Random priorities for the roots give it on average.

### About the answer

#### Why is it wrong to climb both cities to the root and take the largest day?

**What they are testing:** whether you understand when the two ways meet.

**How to reason:** the ways can meet below the root. What about the links above this point?

**What I say:** "The links above the meeting point are not needed. For example, the roads are 3–2, 1–4, 3–1. Cities 2 and 3 are connected on day 1. But their group is later hung below city 4, on day 3. Climbing to the root gives 3 instead of 1. So I must stop at the first common place."

**Nuance:** I ran this wrong version. Both examples of this page still come out right, and this small input gives 3 (verified).

#### How is this connected to minimum spanning trees?

**What they are testing:** whether you see the well-known problem behind the story.

**How to reason:** give each road its day as a weight. What is the cost of a way if you have to wait for its last road?

**What I say:** "A way can be used from the day on which its latest road is built. So I look for the way whose largest weight is as small as possible. The roads that merge two groups are exactly the ones that Kruskal's algorithm takes, because they come sorted by weight. In this spanning tree, the largest weight between a and b is the answer."

**Nuance:** you could also build this spanning tree and use binary lifting for the largest weight on a way. That's O(log n) per question too, but with n log n memory and more code. [[cses-mst-edge-cost|MST Edge Cost]] compares the two ways.

## 10. Follow-up questions the interviewer might ask

**"The questions arrive while the roads are being built: 'are a and b connected now, and since when?'"**
Approach 4 does this already. A new road is one merge, and a question climbs. Both cost O(log n), and the memory is O(n).

**"How large was the group of city a on day d?"**
At each merge, append the pair (day, new size) to a list of the new root. For a question, climb from a over all links with a day up to d, and then use binary search in the list of this place. O(log n) per question, O(n) extra memory, since there are at most n − 1 merges.

**"Roads can also be removed."**
Then "no, no, yes, yes" is no longer true, and the tree of links doesn't work. If all events are known in advance, each road exists in some intervals of time, and you can use a union-find that takes back merges. [[cses-dynamic-connectivity|Dynamic Connectivity]] explains this. It takes O((m + e) log e · log n) time for e events.

**"Each road has a length limit, and I ask for the smallest limit with which a and b are connected."**
Sort the roads by their limit and use the place in the sorted order as the day. O(m log m) for sorting, and then O(log n) per question.

**"Return one real way from a to b that exists on that day."**
Store the road that caused each link too, and add these roads to neighbour lists. They form a forest. Walk through this forest from a to b. All roads on this way are built by the answer day, because it's the largest day on it. O(n) time per question for the search, and the way itself can have n − 1 roads.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking for the day of a direct road.** Cities 1 and 3 in Example 1 get a direct road on day 3, but they are connected on day 2.
- **Using path compression together with the days.** See the challenge above. The mistake doesn't show in small examples.
- **Climbing to the root and taking the maximum.** This gives a day that can be too late.
- **Doing one binary search after the other.** Each check of a single question needs the groups of that day. Building them again for each check costs O(n + m) per check, or about 200,000 · 18 · 400,000 = 1.4 · 10^12 steps. The searches must share the walk.

### Implementation mistakes

> [!MISTAKE] Comparing only whether a link exists, not which one is older
> If you always climb from a until it is a root and only then from b, the two places pass each other in time. In Example 2, the question `5 1` then gives 5 instead of 6 (verified).

- **Linking the cities instead of their roots.** With `parent[a] = b` for the cities of the road, a city that already has a parent loses its old link. Example 2 gives 5, -1, -1, 0, -1 (verified). Example 1 is still right.
- **Forgetting to skip a road inside a group.** Then a root is linked to itself and gets a day. For Example 1, the program never ends (verified).
- **In parallel binary search: `high = m` at the start.** Then there is no value for "never". Example 1 prints 4 instead of -1 (verified).
- **In parallel binary search: `low = mid` after a no.** A range with two days never gets shorter, and the program doesn't end (verified).
- **In the alternative: forgetting a = b.** Both slips lie in the same pile from the start, so no merge answers the question. In Example 2, the question `2 2` gives -1 instead of 0 (verified).

## 12. Pattern recognition

**The pattern:** things only merge, and you are asked when. A union-find that keeps its links and writes a time on them is a complete record of all merges.

**Signals in the problem statement:**

- Roads, friendships or cells are added one after the other and never removed.
- "For the first time", "after how many days", "the smallest limit so that a and b are connected".
- For a fixed question, the answers over time are first all no and then all yes.
- Many questions about pairs.

**Related problems in this list:**

- [[cses-road-construction|Road Construction]]: the same roads day by day, but the question is about the number and size of the groups.
- [[cses-mst-edge-cost|MST Edge Cost]]: the same climb with weights instead of days.
- [[cses-dynamic-connectivity|Dynamic Connectivity]]: roads are removed too.
- [[nc-swim-in-rising-water|Swim in Rising Water]]: one single question of the same kind, on a grid.
- [[nc-path-with-minimum-effort|Path With Minimum Effort]]: the largest step on a way should be as small as possible.

**Takeaway:** before you throw away the state of a data structure, ask whether it could remember its own history. Here it takes one extra number per link.

## 13. 60-second revision card

**Key insight:** each merge makes one link. With the day on it, the finished union-find tree knows the groups of every day.

**Invariant:** on every way to the root, the days grow. While climbing, the two places are the roots of a and b on the day before the next link.

**Complexity:** O(n + (m + q) log n) time, O(n) space.

**Code skeleton:**

```java title="New Roads Queries with a day on each link"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), m = read(in), q = read(in);
        int[] parent = new int[n + 1], size = new int[n + 1], linked = new int[n + 1];
        for (int c = 1; c <= n; c++) {
            parent[c] = c;
            size[c] = 1;
            linked[c] = m + 1;                              // later than every real day
        }
        for (int day = 1; day <= m; day++) {
            int a = read(in), b = read(in);
            while (parent[a] != a) a = parent[a];
            while (parent[b] != b) b = parent[b];
            if (a == b) continue;
            int small = size[a] <= size[b] ? a : b, large = small == a ? b : a;
            parent[small] = large;
            size[large] += size[small];
            linked[small] = day;
        }
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < q; i++) {
            int a = read(in), b = read(in), day = 0;
            while (a != b && day <= m) {
                if (linked[a] <= linked[b]) {               // always climb the older link
                    day = linked[a];
                    a = parent[a];
                } else {
                    day = linked[b];
                    b = parent[b];
                }
            }
            out.append(day > m ? -1 : day).append('\n');
        }
        System.out.print(out);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The skeleton uses m + 1 instead of NEVER. When both places are roots, the loop climbs a link that doesn't exist, the day becomes m + 1, and the loop ends.

**Main traps:**

- No path compression, but union by size.
- Skip roads whose ends have the same root.
- Climb the older link first, and stop at the first common place.
- a = b gives 0, and never gives -1.

**What to say in one breath:** "The groups only merge, so I use union-find, and I write the day on each link. I hang the smaller tree below the larger one and don't compress, so every way has at most 17 links and the days on it grow. For a question, I climb from both cities, always over the older link. While the two places differ, the cities weren't connected before that link. The link that brings them together is the answer. If both are roots and still different, it's -1."
