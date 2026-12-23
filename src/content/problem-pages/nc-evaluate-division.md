---
problemId: nc-evaluate-division
title: Evaluate Division
source: neetcode
sourceUrl: https://leetcode.com/problems/evaluate-division/
difficulty: medium
patterns: [graphs, bfs, dfs, union-find, hashing]
relatedLessons: [a8-graph-representation, a8-bfs, a8-union-find, a8-floyd-warshall, a1-hashmap]
companies: []
timeToSolve: 30
---

## 1. Problem restatement

You know some quotients between variables. Each equation says `A / B = value`, where A and B are names such as `"a"` or `"bc"`. Then you get queries of the form `C / D = ?`. Return the answer to each query as a decimal number. If the equations do not determine the answer, return `-1.0` for this query.

**Example 1**

- Input: `equations = [["a", "b"], ["b", "c"]]`, `values = [2.0, 3.0]`, `queries = [["a", "c"], ["b", "a"], ["a", "e"], ["a", "a"], ["x", "x"]]`
- Output: `[6.0, 0.5, -1.0, 1.0, -1.0]`
- Why: a is 2 times b, and b is 3 times c. So a is 6 times c, and b is half of a. Nothing is known about e. `a / a` is 1. But x never appears in an equation, so even `x / x` has no answer.

**Example 2**

- Input: `equations = [["a", "b"], ["b", "c"], ["bc", "cd"]]`, `values = [1.5, 2.5, 5.0]`, `queries = [["a", "c"], ["c", "b"], ["bc", "cd"], ["cd", "bc"]]`
- Output: `[3.75, 0.4, 5.0, 0.2]`
- Why: `"bc"` is one variable with a name of two letters. It has nothing to do with b or c.

**Example 3**

- Input: `equations = [["a", "b"]]`, `values = [0.5]`, `queries = [["a", "b"], ["b", "a"], ["a", "c"], ["x", "y"]]`
- Output: `[0.5, 2.0, -1.0, -1.0]`

**What the problem statement guarantees**

- There are 1 to 20 equations and 1 to 20 queries.
- Every value is greater than 0 and at most 20.
- Names have 1 to 5 characters, lower-case letters and digits.
- No query leads to a division by zero, and the equations never contradict each other.
- A variable that is in no equation is undefined, so queries with it have no answer.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. No difficult mathematics is needed. The question is how to organise what you know.

**How to practise**

1. Set a timer for 30 minutes and talk out loud.
2. Solve this by hand: `a / b = 2`, `b / c = 4`, `d / e = 5`. What is `a / c`, `c / a`, `a / d`, `b / b` and `x / x`?
3. Write down which steps you made for `c / a`. In which direction did you use each equation?
4. Say how your program would know that `a / d` has no answer.
5. Write the code, then test it with an equation that is used backwards.

Open a hint only after three minutes without progress.

> [!HINT] Hint 1: a small nudge
> For `a / c`, you went from a to b, and then from b to c. Draw the variables as points. What does an equation look like in your drawing?

> [!HINT] Hint 2: the kind of tool you need
> The variables are the nodes of a graph. An equation is an edge that you can use in both directions, with the value in one direction and 1 divided by the value in the other. A query asks for a path, and the answer is the product along it.

> [!HINT] Hint 3: almost the whole plan
> A search per query is enough here. To be faster, choose one variable in each connected group as the unit, and find out with one search how many units every other variable is worth. Then a query is one division: the amount of C divided by the amount of D, if both are in the same group.

**Check yourself before revealing the walkthrough**

- [ ] `b / a` works although only `a / b` is given
- [ ] `x / x` gives -1.0 for an unknown x, and `a / a` gives 1.0
- [ ] Two variables in separate groups give -1.0
- [ ] I can say why -1.0 can never be a real answer
- [ ] I don't compare computed decimals with `==` in my tests

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get quotients of variables, and I combine them to answer other quotients. If the equations don't determine an answer, I return −1. Are the names single letters?

**Interviewer:** No, up to five characters.

**Me:** So `"bc"` is one name, not b times c. I'll use strings as keys. Can a value be zero or negative?

**Interviewer:** Always greater than 0.

**Me:** Good. Then I can divide by every value, and every real answer is positive. So −1 can't be mistaken for a result. What about a variable that I've never seen, divided by itself?

**Interviewer:** What do you think?

**Me:** In mathematics I'd say 1. But the statement says that such a variable is undefined. So −1. I have to check whether the name is known before I say "equal names give 1". Can the equations contradict each other, like a / b = 2 and b / a = 2?

**Interviewer:** No, they are consistent.

**Me:** Then it doesn't matter which way I take from one variable to another. All ways give the same quotient. Let me do an example.

```text
a / b = 2        b / c = 4        d / e = 5

   a ----2----> b ----4----> c          d ----5----> e
   a <---1/2--- b <---1/4--- c          d <---1/5--- e

a / c = a/b * b/c = 2 * 4 = 8
c / a = c/b * b/a = 1/4 * 1/2 = 1/8
a / d = ?     no way from the left part to the right part: -1
```

**Me:** An arrow from x to y carries x / y. Going along arrows, the names in the middle cancel out. So a query is a path, and the answer is the product of the numbers on it.

**Interviewer:** How exact must the result be?

**Me:** That's a good point. Decimals in Java are rounded. I'd accept a small error, like one hundred-thousandth, and never test with `==`.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 to 20 equations | At most 40 variables, and a group has at most 21. Every sensible method is fast. The interview is about the model, not about speed. |
| 1 to 20 queries | A search per query is fine. |
| 0 < value ≤ 20 | I may divide by every value. All real answers are positive, so −1.0 is a safe sign for "no answer". The largest one is 20^20, about 10^26, no problem for `double`. |
| Names of 1 to 5 characters | A `HashMap` with strings as keys. |
| No contradictions | Any path between two variables gives the same result, apart from rounding. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| `"bc"` is one variable | Compare complete names. |
| An unknown variable has no answer, not even divided by itself | Check "is it known?" before "are they equal?". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Small rounding errors are accepted | The statement prints five digits after the point. `double` has about 15 to 16 correct digits. |
| The same equation may appear twice, or as `a / a = 1` | The statement does not exclude it. My code should not break. |

### Edge cases I will keep in mind

- One variable known, the other one unknown: `a / x` and `x / a`.
- Both the same: `b / b` for a known b, `x / x` for an unknown x.
- An equation of a variable with itself: `a / a = 1`.
- The same fact in both directions: `a / b = 4` and `b / a = 0.25`.
- A circle: `a / b = 2`, `b / c = 3`, `a / c = 6`.
- The longest chain: 20 equations in a row, each with the value 20.

## 4. Think out loud: from first idea to best solution

> "A query is a path from C to D. My first version searches this path directly in the list of equations. Then I build neighbour lists once, so that the search doesn't read all equations again and again. Then I notice that many queries walk over the same edges. If I express every variable in one common unit, a query is a single division."

### Approach 1: Search in the list of equations

#### What I say out loud

> "I start with the variable C, and I know that C / C is 1. Then I look through all equations. If one of them contains a variable that I've reached, I can compute the quotient for the other variable. I go on until I reach D. If nothing new comes and D is missing, the answer is −1."

#### Intuition

I keep a small table: "C divided by this variable is …". At the beginning, it has one row, C / C = 1. Each equation that touches the table can add a row:

- I know C / a, and the equation says a / b = v. Then C / b = C / a · v.
- I know C / b, and the equation says a / b = v. Then C / a = C / b ÷ v.

The second rule uses the equation backwards. It is as important as the first one.

#### Algorithm

For each query C / D:

1. If C is in no equation, the answer is −1.
2. Put C into the list with the quotient 1.
3. Take the variables of the list in order. If it is D, its quotient is the answer.
4. Otherwise go through all equations. For each one with this variable on one side, compute the quotient for the other side. Add it to the list if it isn't there yet.
5. If the list ends without D, the answer is −1.

#### Why it is correct

- **Every quotient in the list is right.** It starts with C / C = 1, and both rules are plain fractions: the middle name cancels out.
- **A −1 is right.** If the list ends, no equation leads from a reached variable to a new one. So D is in another group or is unknown. Then the equations say nothing about C / D: multiply all variables in the group of C by 10, and every equation still holds, but C / D would change.
- **Unknown names:** if C is unknown, step 1 catches it, also for x / x. If only D is unknown, it never enters the list.

#### Dry run

`a / b = 2`, `b / c = 4`, `d / e = 5`. All five queries:

| Query | Reached variables with C / variable | Answer |
|---|---|---|
| a / c | a: 1, b: 2, c: 8 | 8.0 |
| c / a | c: 1, b: 0.25, a: 0.125 | 0.125 |
| a / d | a: 1, b: 2, c: 8, then nothing new | −1.0 |
| b / b | b: 1, found at once | 1.0 |
| x / x | x is in no equation | −1.0 |

For `c / a`, both equations are used backwards: 1 ÷ 4 = 0.25, and 0.25 ÷ 2 = 0.125.

#### Java code

```java title="Approach 1: search in the list of equations"
import java.util.ArrayList;
import java.util.List;

class Solution {
    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            answers[q] = search(equations, values, queries.get(q).get(0), queries.get(q).get(1));
        }
        return answers;
    }

    /** The value of from / to, or -1.0. Reads the whole list of equations for every variable it reaches. */
    private static double search(List<List<String>> equations, double[] values, String from, String to) {
        boolean known = false;
        for (List<String> equation : equations) known |= equation.contains(from);
        if (!known) return -1.0;

        List<String> reached = new ArrayList<>();
        List<Double> quotient = new ArrayList<>();                   // quotient.get(i) = from / reached.get(i)
        reached.add(from);
        quotient.add(1.0);
        for (int i = 0; i < reached.size(); i++) {                   // the list grows while we walk over it
            String current = reached.get(i);
            if (current.equals(to)) return quotient.get(i);
            for (int e = 0; e < values.length; e++) {
                String a = equations.get(e).get(0), b = equations.get(e).get(1);
                if (a.equals(current) && !reached.contains(b)) {
                    reached.add(b);
                    quotient.add(quotient.get(i) * values[e]);       // from/a * a/b = from/b
                } else if (b.equals(current) && !reached.contains(a)) {
                    reached.add(a);
                    quotient.add(quotient.get(i) / values[e]);       // from/b / (a/b) = from/a
                }
            }
        }
        return -1.0;
    }
}
```

#### Time complexity

**O(Q · V · E)** for Q queries, E equations and V variables. For each reached variable, the program looks at all E equations. A new variable can be compared with up to V names in the list, but that happens only twice per equation. In the largest case, a query reaches 21 variables and looks at 20 equations for each: 420 looks per query, 8,400 in total. That is nothing for a computer. It would be slow with 10^5 equations.

I count the comparison of two names as one step, because they have at most 5 characters.

#### Space complexity

**O(V)** for the two lists of one query. The answers are output.

#### The bridge to the next approach

> "For every variable I read all equations, but only a few of them contain it. If I know for each variable which equations it is in, I can go there directly. So I build a map once: from a variable to its neighbours, with the factor for each. I store each equation in both directions. Then the case 'backwards' disappears from the search."

### Approach 2: Neighbour lists and one search per query

#### What I say out loud

> "I build a graph. Each variable has a list of edges. For a / b = v, a gets an edge to b with the factor v, and b gets an edge to a with 1 / v. For a query I do a depth-first search from C to D. On the way back, I multiply the factors."

#### Intuition

This is the drawing from the beginning as a data structure, an **adjacency list** with weights. (The lesson is [[a8-graph-representation|Graph Representation]].)

```mermaid title="The graph for a/b = 2, b/c = 4, d/e = 5"
flowchart LR
    A["a"] -->|"2"| B["b"]
    B -->|"0.5"| A
    B -->|"4"| C["c"]
    C -->|"0.25"| B
    D["d"] -->|"5"| E["e"]
    E -->|"0.2"| D
```

An arrow from x to y carries x / y. Notice that the two parts have no connection. This is all that "cannot be determined" means.

What does a call promise? `search(from, to)` returns `from / to`, if there is a way over variables that were not visited yet, and −1.0 otherwise. If I trust this for a neighbour, my own answer is easy: `from / to = from / neighbour · neighbour / to`.

#### Algorithm

1. For each equation: add an edge to the list of A (to B, factor v), and one to the list of B (to A, factor 1 / v).
2. For each query: if C is not in the graph, the answer is −1.0. Otherwise call `search(C, D)` with an empty set of visited variables.
3. `search(from, to)`: if both are the same, return 1.0. Mark `from`. For each edge to an unvisited neighbour: search from there. If the result is not −1.0, return factor · result. At the end, return −1.0.

#### Why it is correct

- **A returned product is right.** The factors along the path are quotients, and all names in the middle cancel out.
- **−1.0 is a safe sign.** All values are positive, so every product is positive.
- **The visited set does no harm.** If a variable was visited without success, no way leads from it to the target over unvisited variables. Trying it again would not help. Without the set, the search would go from a to b and back to a forever.
- **The path does not matter.** The equations are consistent. So a different path gives the same quotient.

#### Dry run

| Query | Calls | On the way back | Answer |
|---|---|---|---|
| a / c | search(a, c), search(b, c), search(c, c) | c/c = 1, b/c = 4 · 1 = 4, a/c = 2 · 4 = 8 | 8.0 |
| c / a | search(c, a), search(b, a), search(a, a) | a/a = 1, b/a = 0.5 · 1, c/a = 0.25 · 0.5 | 0.125 |
| a / d | search(a, d), search(b, d), search(c, d) | c has no unvisited neighbour: −1, then −1, then −1 | −1.0 |
| b / b | search(b, b) | 1.0 at once | 1.0 |
| x / x | none, x is not in the graph | | −1.0 |

#### Java code

```java title="Approach 2: neighbour lists and one search per query"
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Solution {
    private record Edge(String to, double factor) {}                 // the variable = factor * to

    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        Map<String, List<Edge>> graph = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            String a = equations.get(i).get(0), b = equations.get(i).get(1);
            graph.computeIfAbsent(a, key -> new ArrayList<>()).add(new Edge(b, values[i]));
            graph.computeIfAbsent(b, key -> new ArrayList<>()).add(new Edge(a, 1.0 / values[i]));
        }

        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            String from = queries.get(q).get(0), to = queries.get(q).get(1);
            answers[q] = graph.containsKey(from) ? search(graph, from, to, new HashSet<>()) : -1.0;
        }
        return answers;
    }

    /** The value of from / to, walking only over variables that are not in seen; -1.0 if there is no way. */
    private static double search(Map<String, List<Edge>> graph, String from, String to, Set<String> seen) {
        if (from.equals(to)) return 1.0;
        seen.add(from);
        for (Edge edge : graph.get(from)) {
            if (!seen.contains(edge.to())) {
                double rest = search(graph, edge.to(), to, seen);
                if (rest != -1.0) return edge.factor() * rest;       // from/next * next/to
            }
        }
        return -1.0;
    }
}
```

#### Time complexity

**O(E + Q · (V + E)) expected**, assuming that hash codes spread well. Building the graph takes E steps. A query visits each variable of a group at most once and reads its list once.

#### Space complexity

**O(V + E)** for the graph, and O(V) for the visited set and the recursion of one query. The recursion is at most 21 calls deep, because a group has at most 21 variables.

#### The bridge to the next approach

> "Look at the queries a / c and a / d. Both walk from a to b to c. Each query starts from nothing, although the equations don't change in between. Could I store something per variable, so that each query is quick? All pairs would be a big table. But think of money. I don't need an exchange rate for every pair of currencies. If I know what each one is worth in dollars, I can compute any pair."

### Approach 3: One unit for each group (recommended)

#### What I say out loud

> "In each connected group I choose one variable as the unit. One search from it finds out how many units every other variable of the group is worth. Then C / D is the amount of C divided by the amount of D. If they have different units, or one of them is unknown, the answer is −1. So each query is a lookup and one division."

#### Intuition

In the example, let a be the unit of the first group, and d the unit of the second one.

```text
unit a:   a = 1 a        b = 0.5 a       c = 0.125 a
unit d:   d = 1 d        e = 0.2 d

b / c  =  (0.5 a) / (0.125 a)  =  0.5 / 0.125  =  4      the unit cancels
a / d  =  (1 a) / (1 d)        =  ?                      different units
```

How do I get the amounts? The edge from b to c has the factor 4, which means b = 4 · c. I know b = 0.5 units. So c = b / 4 = 0.125 units. In general: `amount(next) = amount(current) / factor`.

This is the same thought as in [[cses-building-teams|Building Teams]]. There is one free choice in each group. Everything else is forced along the edges.

#### Algorithm

1. Build the graph as before.
2. For each variable in an equation that has no unit yet: make it the unit of its group with the amount 1. With a breadth-first search, give each variable of the group its unit and its amount.
3. For each query C / D: if both are known and have the same unit, the answer is `amount(C) / amount(D)`. Otherwise it is −1.0.

#### Why it is correct

- **The amounts are right.** For the unit it is 1. For each new variable, the edge says `current = factor · next`, so `next = amount(current) / factor` units.
- **The quotient is right.** C = p units and D = q units. The unit is the same positive quantity, so it cancels, and C / D = p / q. q is never 0, because it comes from 1 by dividing by positive factors.
- **−1 is right for different units.** The groups have no equation between them. You could multiply all variables of one group by 10 without breaking an equation. So C / D is not determined.
- **Unknown names** have no unit. For x / x, the first test fails, and the answer is −1.0. For a / a, the quotient is 1.0.

**Invariant:** each variable with a unit satisfies `variable = amount · unit`.

**The 30-second version to say to the interviewer:**

> "Variables are nodes, equations are edges with a factor. In each connected component I pick a reference variable and use one BFS to express all others as multiples of it. Then C over D is the quotient of the two multiples, because the reference cancels. If they are in different components, or unknown, there's no answer. That's O(V + E) once, and O(1) for each query."

#### Dry run

`a / b = 2`, `b / c = 4`, `d / e = 5`:

| Step | Computation | Result |
|---|---|---|
| a has no unit | a is a unit | a = 1 a |
| from a, edge to b with the factor 2 | 1 ÷ 2 | b = 0.5 a |
| from b, edge to a | a has a unit | skip |
| from b, edge to c with the factor 4 | 0.5 ÷ 4 | c = 0.125 a |
| second equation starts with b | b has a unit | skip |
| d has no unit | d is a unit | d = 1 d |
| from d, edge to e with the factor 5 | 1 ÷ 5 | e = 0.2 d |

| Query | Units | Computation | Answer |
|---|---|---|---|
| a / c | a, a | 1 ÷ 0.125 | 8.0 |
| c / a | a, a | 0.125 ÷ 1 | 0.125 |
| a / d | a, d | different | −1.0 |
| b / b | a, a | 0.5 ÷ 0.5 | 1.0 |
| x / x | none | unknown | −1.0 |

#### Java code

```java title="Approach 3: one unit for each group (recommended)"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    private record Edge(String to, double factor) {}                 // the variable = factor * to

    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        Map<String, List<Edge>> graph = new HashMap<>();
        for (int i = 0; i < values.length; i++) {
            String a = equations.get(i).get(0), b = equations.get(i).get(1);
            graph.computeIfAbsent(a, key -> new ArrayList<>()).add(new Edge(b, values[i]));
            graph.computeIfAbsent(b, key -> new ArrayList<>()).add(new Edge(a, 1.0 / values[i]));
        }

        Map<String, String> unit = new HashMap<>();                  // the start variable of the group
        Map<String, Double> amount = new HashMap<>();                // variable = amount * unit
        for (List<String> equation : equations) {
            if (!unit.containsKey(equation.get(0))) {
                measureGroup(equation.get(0), graph, unit, amount);
            }
        }

        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            String c = queries.get(q).get(0), d = queries.get(q).get(1);
            boolean sameGroup = unit.containsKey(c) && unit.get(c).equals(unit.get(d));
            answers[q] = sameGroup ? amount.get(c) / amount.get(d) : -1.0;
        }
        return answers;
    }

    /** Expresses every variable connected with start as a multiple of start. */
    private static void measureGroup(String start, Map<String, List<Edge>> graph,
                                     Map<String, String> unit, Map<String, Double> amount) {
        ArrayDeque<String> queue = new ArrayDeque<>();
        unit.put(start, start);
        amount.put(start, 1.0);
        queue.add(start);
        while (!queue.isEmpty()) {
            String current = queue.remove();
            for (Edge edge : graph.get(current)) {
                if (!unit.containsKey(edge.to())) {
                    unit.put(edge.to(), start);
                    amount.put(edge.to(), amount.get(current) / edge.factor());
                    queue.add(edge.to());
                }
            }
        }
    }
}
```

#### Time complexity

**O(V + E + Q) expected**, assuming that hash codes spread well. Each variable enters the queue once, and each edge is read from both sides once. Each query needs a few lookups. With 20 equations and 20 queries, that is about a hundred steps.

#### Space complexity

**O(V + E)** for the graph, and O(V) for the two maps and the queue.

#### The bridge to the next approach

> "Now each query costs O(1), and I'm at the size of the input. What if new equations come between the queries? Then two groups can become one, and I'd have to measure one of them again. For groups that merge there's union-find. And it can carry the amounts along."

### Alternative: union-find with a ratio on each arrow

Use this version if equations and queries come mixed.

#### What I say out loud

> "Each variable points to a parent in its group, and it stores its ratio to this parent. If I follow the arrows to the root and multiply the ratios, I get the value in units of the root. A new equation connects two roots, and I compute the ratio between them. Then a query compares the roots and divides."

#### Intuition

**Union-find** keeps groups as trees of parent arrows; see [[a8-union-find|Union-Find]] and the page [[nc-number-of-connected-components|Number of Connected Components]]. Here, each arrow carries a number: `x = ratio(x) · parent(x)`.

When a / b = v joins two trees, the roots have to be connected. I know three things:

```text
a = ratio(a) * rootA        b = ratio(b) * rootB        a = v * b

ratio(a) * rootA  =  v * ratio(b) * rootB

rootA  =  ( v * ratio(b) / ratio(a) )  *  rootB
          `--- the ratio of the new arrow from rootA to rootB
```

`find(x)` also shortens the way. Afterwards x points directly to the root, and its ratio is the product of all ratios on the old way.

#### Algorithm

1. For each equation a / b = v: add unknown names as roots with the ratio 1. Find both roots. If they differ, let `rootA` point to `rootB` with the ratio `v · ratio(b) / ratio(a)`.
2. For each query C / D: if both names are known and `find` gives the same root, the answer is `ratio(C) / ratio(D)`. Otherwise it is −1.0.

#### Why it is correct

After `find(x)`, `ratio(x)` is x divided by its root. So the root plays the role of the unit from Approach 3. The formula for the new arrow follows from the three equations above, so all old and new values stay right. If the roots are equal already, the equation says nothing new, because there are no contradictions.

#### Dry run

| Equation | Roots | New arrow | Parent and ratio afterwards |
|---|---|---|---|
| a / b = 2 | a, b | a → b, 2 · 1 / 1 = 2 | a: b, 2 |
| b / c = 4 | b, c | b → c, 4 · 1 / 1 = 4 | a: b, 2; b: c, 4 |
| d / e = 5 | d, e | d → e, 5 | a: b, 2; b: c, 4; d: e, 5 |

The query a / c calls `find(a)`. It walks a → b → c, and lets a point to c with the ratio 2 · 4 = 8. `find(c)` is c with the ratio 1. The answer is 8 / 1 = 8.0. The query a / d finds the roots c and e: −1.0.

#### Java code

```java title="Alternative: union-find with a ratio on each arrow"
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    private final Map<String, String> parent = new HashMap<>();
    private final Map<String, Double> ratio = new HashMap<>();       // variable = ratio * parent

    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        parent.clear();
        ratio.clear();
        for (int i = 0; i < values.length; i++) {
            union(equations.get(i).get(0), equations.get(i).get(1), values[i]);
        }
        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            String c = queries.get(q).get(0), d = queries.get(q).get(1);
            boolean known = parent.containsKey(c) && parent.containsKey(d);
            answers[q] = known && find(c).equals(find(d)) ? ratio.get(c) / ratio.get(d) : -1.0;
        }
        return answers;
    }

    /** Joins the groups of a and b, where a = value * b. */
    private void union(String a, String b, double value) {
        for (String variable : List.of(a, b)) {
            if (parent.putIfAbsent(variable, variable) == null) ratio.put(variable, 1.0);
        }
        String rootA = find(a), rootB = find(b);
        if (!rootA.equals(rootB)) {
            // a = ratio(a) * rootA and a = value * b = value * ratio(b) * rootB
            parent.put(rootA, rootB);
            ratio.put(rootA, value * ratio.get(b) / ratio.get(a));
        }
    }

    /** The root of x. Afterwards x points directly to the root, and ratio(x) = x / root. */
    private String find(String x) {
        String up = parent.get(x);
        if (up.equals(x)) return x;
        String root = find(up);                                      // now ratio(up) = up / root
        parent.put(x, root);
        ratio.put(x, ratio.get(x) * ratio.get(up));
        return root;
    }
}
```

#### Time complexity

**O((E + Q) · log V) expected on average over all operations**. This version shortens the ways, but it does not hang the smaller tree below the larger one. That gives a logarithm. With this second rule, it would be O((E + Q) · α(V)), where α is at most 4 in practice. For 40 variables there is no difference.

#### Space complexity

**O(V)** for the two maps. There is no graph. The recursion of `find` is as deep as the longest way to a root.

### Alternative: a table for all pairs

Use this version if there are few variables and very many queries, or if you want no search at all.

#### What I say out loud

> "I number the variables and make a table with i / j for all pairs. First I enter the equations in both directions, and 1 on the diagonal. Then I allow one variable after the other as a stop in between: if i / k and k / j are known, then i / j is their product."

#### Intuition

This is the scheme of **Floyd–Warshall**, an algorithm for shortest paths between all pairs. (See [[a8-floyd-warshall|Floyd–Warshall]].) Here nothing is minimised. We only ask whether there is a way, and carry the product along.

#### Algorithm

1. Give each variable a number.
2. Fill the table: −1.0 everywhere, 1.0 on the diagonal, v and 1 / v for each equation.
3. For each k, for each i, for each j: if `table[i][j]` is unknown, and `table[i][k]` and `table[k][j]` are known, set `table[i][j]` to their product.
4. A query is one look into the table, if both names have a number.

#### Why it is correct

After the round for k, the table knows every pair that has a path whose stops in between are among the first k variables. Take such a path for k. It either does not use k, then the pair was known before. Or it goes from i to k and from k to j, and both parts use only earlier stops. After the last round, all stops are allowed, so all pairs in a common group are known.

#### Dry run

The numbers are a = 0, b = 1, c = 2, d = 3, e = 4.

| k | New entries | Computation |
|---|---|---|
| 0 (a) | none | a has only one neighbour |
| 1 (b) | a / c = 8, c / a = 0.125 | 2 · 4 and 0.25 · 0.5 |
| 2, 3, 4 | none | nothing new |

The answers are read directly: 8.0, 0.125, −1.0, 1.0. The name x has no number: −1.0.

#### Java code

```java title="Alternative: a table for all pairs"
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        Map<String, Integer> id = new HashMap<>();
        for (List<String> equation : equations) {
            for (String variable : equation) id.putIfAbsent(variable, id.size());
        }
        int n = id.size();
        double[][] table = new double[n][n];                         // table[i][j] = i / j, or -1.0
        for (double[] row : table) Arrays.fill(row, -1.0);
        for (int i = 0; i < n; i++) table[i][i] = 1.0;
        for (int e = 0; e < values.length; e++) {
            int a = id.get(equations.get(e).get(0)), b = id.get(equations.get(e).get(1));
            table[a][b] = values[e];
            table[b][a] = 1.0 / values[e];
        }
        for (int k = 0; k < n; k++) {                                // allow k as a stop in between
            for (int i = 0; i < n; i++) {
                for (int j = 0; j < n; j++) {
                    if (table[i][j] == -1.0 && table[i][k] != -1.0 && table[k][j] != -1.0) {
                        table[i][j] = table[i][k] * table[k][j];     // i/k * k/j
                    }
                }
            }
        }

        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            Integer c = id.get(queries.get(q).get(0)), d = id.get(queries.get(q).get(1));
            answers[q] = c == null || d == null ? -1.0 : table[c][d];
        }
        return answers;
    }
}
```

#### Time complexity

**O(V³ + Q) expected.** The three loops run V times each. With at most 40 variables, that is 64,000 steps, far below a millisecond by the rough guide of 10^8 simple steps per second.

#### Space complexity

**O(V²)** for the table, at most 1600 numbers.

## 5. Comparison table

E = number of equations (at most 20), Q = number of queries (at most 20), V = number of variables (at most 40). "Expected" assumes that hash codes spread well. If all names collided in the hash maps, each lookup could take up to O(V) steps.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Search in the list of equations | O(Q · V · E) | O(Q · V · E) | O(V) |
| 2. Neighbour lists, one search per query | O(E + Q · (V + E)) | O(V · (E + Q · (V + E))) | O(V + E) |
| 3. One unit for each group | O(V + E + Q) | O(V · (V + E + Q)) | O(V + E) |
| Alt. Union-find with ratios | O((E + Q) · log V) | O(V · (E + Q) · log V) | O(V) |
| Alt. Table for all pairs | O(V³ + Q) | O(V³ + V · (E + Q)) | O(V²) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Search in the list of equations | No graph to build, no hashing | Reads all equations for each variable | A handful of equations |
| 2. Neighbour lists, one search per query | The usual answer; easy to explain | Repeats the same walk for many queries | Few queries |
| 3. One unit for each group | Each query is one division | Needs the thought about the unit | The answer |
| Alt. Union-find with ratios | Equations may arrive between queries | The formula for the new arrow is easy to get wrong | A stream of equations and queries |
| Alt. Table for all pairs | Three short loops; O(1) per query | Cubic in the number of variables | Few variables, very many queries |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. If you find Approach 2 first, write that one. With 20 queries it is a full solution. Then explain the unit as an improvement.

**Is it optimal?** Yes, up to constant factors. Every equation and every query must be read in the worst case, so Ω(E + Q) is a lower bound, and V is at most 2E.

**When another one is better in practice:** union-find with ratios, if the equations arrive over time.

**When to stop:** when each query costs one division. The rest of the time belongs to the details: unknown names, both directions, rounding.

## 7. Interview script: code it and test it

### What I say while coding

> "An edge has a target and a factor. I write a comment that says what the factor means: the variable is factor times the target. If I don't fix this now, I'll mix up multiplying and dividing later."

> "Each equation gives two edges, v and 1 / v. The values are positive, so I may divide."

> "I use a map from name to list. `computeIfAbsent` makes the list when a name appears for the first time."

> "Two results for each variable: its unit, and the amount. The unit also tells me whether I've been there."

> "For a query, I first check that C is known. Then `unit.get(c).equals(unit.get(d))`. If D is unknown, `unit.get(d)` is `null`, and `equals(null)` is false. So I don't need a second check."

### Testing out loud

**Normal case:** Example 1. The unit is a. b = 0.5, and c = 0.5 ÷ 3, about 0.1667. a / c = 1 ÷ 0.1667 = 6. b / a = 0.5. a / e: e has no unit, −1. a / a = 1. x / x: x is unknown, −1. Correct.

**One name unknown:** `a / b = 3`, queries a / x and x / a. Both −1.0. And b / b = 1.0. Correct.

**A variable with itself:** `a / a = 1` and `a / b = 2`. The edges from a to a are skipped, because a has a unit already. a / a = 1.0, a / b = 2.0. Correct.

**Both directions given:** `a / b = 4`, `a / b = 4`, `b / a = 0.25`. There are several edges between a and b. Only the first one is used. a / b = 4.0, b / a = 0.25. Correct.

**A circle:** `a / b = 2`, `b / c = 3`, `a / c = 6`. From a, both b (0.5) and c (1 ÷ 6) are reached directly. b / c = 0.5 ÷ 0.1667 = 3, within rounding. Correct.

**The longest chain:** 20 equations with the value 20. The first variable divided by the last one is 20^20, about 1.05 · 10^26. The other way it is about 9.5 · 10^−27. Both fit into a `double`, which goes up to about 10^308.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Unknown names, x / x, values above 0, no contradictions |
| Model | 5 min | Variables as nodes, two arrows per equation, cancelling |
| First solution | 4 min | A search per query, with its cost |
| The unit | 4 min | Amounts, one division, different units |
| Code | 10 min | Graph, search, queries |
| Trace | 5 min | An equation used backwards, two groups, unknown names |
| Challenges and follow-ups | the rest, about 13 min | Rounding, contradictions, new equations |

**Where the time should go:** into the model. When the drawing with the two arrows is on the board, every solution is a standard search.

**If you get stuck:**

1. Solve one query by hand, and write down each step as a multiplication or a division. Your program must do the same.
2. If you are unsure whether to multiply or to divide, put in numbers: a = 8, b = 4, c = 1.
3. If the unit is confusing, give the version with one search per query. It is correct and fast enough.

## 9. Interviewer challenges

### About correctness

#### Why is the answer -1 for different groups? Maybe there is a clever way to find it.

**What they are testing:** whether you can prove that something is not determined.

**How to reason:** show two situations that fit all equations, but give different answers to the query.

**What I say:** "Take any numbers that fulfil the equations. Now multiply every variable in the group of C by 10. Inside the group, all quotients stay the same. No equation connects this group with another one. So all equations still hold, but C / D is 10 times as large. Both are possible, so the answer isn't determined."

**Nuance:** the same argument shows why one unit per group is enough: the group as a whole has exactly one free scale.

#### What if the equations did contradict each other?

**What they are testing:** whether you know where your solution uses the guarantee.

**How to reason:** a contradiction needs a circle: two ways between the same variables with different products. Where does the code see the second way?

**What I say:** "My search ignores an edge to a variable that has an amount already. That's the place for a check. If `amount(current) / factor` differs from the stored amount by more than a small tolerance, the equations are inconsistent. The tolerance must be relative to the size of the numbers."

**Nuance:** without the guarantee, the current code would not crash. It would return a result that depends on the order of the equations. That is worse than an error.

### About decimals

#### Your colleague's version returns 0.30000000000000004, and yours returns 0.3. Who is right?

**What they are testing:** whether you know what `double` can and cannot do.

**How to reason:** both compute the same quotient in a different order. Each multiplication and division is rounded.

**What I say:** "Both. For a / b = 0.1 and b / c = 3, the version with one search per query multiplies 0.1 · 3, and that gives 0.30000000000000004. Mine divides 1 by the amount of c, and gets 0.3. The number 0.1 has no exact form as a binary fraction. So I compare with a tolerance, for example 10^−5, or better a relative one, because the results can be as small as 10^−26."

**Nuance:** an absolute tolerance of 10^−5 accepts every answer that is close to zero, also a wrong one. My tests use a relative tolerance of 10^−9.

#### Is it safe to use -1.0 as the sign for "not found"?

**What they are testing:** whether special values are chosen with a reason.

**How to reason:** could a real answer have the same value? And is `==` allowed here, after what was said about decimals?

**What I say:** "All values are greater than 0, so all real quotients are positive. −1.0 can't appear. And comparing with `==` is fine in this case, because −1.0 is never computed. It's assigned as a constant and passed on unchanged."

**Nuance:** in a library, I would return an `OptionalDouble`, so that the caller can't forget the check. The statement asks for −1.0 in the output.

## 10. Follow-up questions the interviewer might ask

**"New equations arrive between the queries."**
Use union-find with ratios. An equation costs one merge, a query two calls of `find`. O(α(V)) per operation on average, if you also hang the smaller tree below the larger one. O(V) space.

**"Report the first equation that contradicts the earlier ones."**
Also union-find. If both roots are equal, then `ratio(a) / ratio(b)` must be the given value, within a tolerance. If it isn't, report this equation. The same cost.

**"The equations are differences: a − b = 5."**
The same structure, with addition instead of multiplication. The edge backwards has −5 instead of 1 / 5. A query is `amount(C) − amount(D)`. With whole numbers there is no rounding at all.

**"Rates have a cost, and a different path gives a different result."**
That is real currency exchange. Then the path matters, and you look for the best product. Take logarithms, and it becomes a shortest-path problem with possibly negative edges. [[a8-bellman-ford|Bellman–Ford]] solves it in O(V · E) time, and a negative cycle means that you can earn money by going in a circle.

**"Values can be zero."**
a / b = 0 means that a is 0. Then b / a is not allowed, so the edge has only one direction. The unit must not be a variable that is zero. The statement avoids all this with values greater than 0.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Returning 1 for x / x without checking x.** The statement says that unknown variables are undefined.
- **Reading `"bc"` as b times c.** A name is one unit.
- **Using the equations in one direction only.** a / b = 2 also says b / a = 0.5.
- **Expecting the same last digits from every method.** The order of the operations changes the rounding.

### Implementation mistakes

Each wrong result below comes from running the mistake on Example 1, unless it says something else.

> [!MISTAKE] No edge for the way back
> The answers are then `[6.0, -1.0, -1.0, 1.0, -1.0]`. b / a is not found, although it is 0.5.

> [!MISTAKE] Multiplying instead of dividing when the amounts are spread
> With `amount(current) * factor`, the first two answers become 0.1666… and 2.0. Every quotient is turned upside down. The equation says `current = factor · next`, so `next` is smaller by this factor.

> [!MISTAKE] In union-find: reading the ratio of the parent before `find`
> `find(up)` changes `ratio(up)`. If you read it before the call, then for a / b = 2, b / c = 4, c / d = 5, the query a / d gives 8.0 instead of 40.0. The last step of the way is missing.

- **No check for unknown names.** Then x / x gives 1.0.
- **No visited set.** The search runs from a to b and back to a, until a `StackOverflowError`.
- **Integer division.** `1 / values[i]` is fine, because `values[i]` is a `double`. With whole numbers as `int`, 1 / 2 would be 0.

## 12. Pattern recognition

**The pattern:** relations between pairs form a weighted graph. Choose one reference per connected component, and express everything else relative to it.

**Signals in the problem statement:**

- Facts about pairs that can be chained: a to b, b to c, so a to c.
- Every fact also works backwards, with an inverse value.
- "If the answer cannot be determined": two components.
- No contradictions, so any path is good enough.

**Related problems in this list:**

- [[cses-building-teams|Building Teams]]: also one free choice per group, and the rest is forced. The values are only "same" and "different".
- [[nc-number-of-connected-components|Number of Connected Components]]: union-find without the ratios.
- [[nc-clone-graph|Clone Graph]]: a search that stores a result for each node in a map.
- [[nc-cheapest-flights-within-k-stops|Cheapest Flights Within K Stops]]: weighted edges where the choice of the path matters.
- [[nc-accounts-merge|Accounts Merge]]: groups of names that belong together.

**Takeaway:** you don't need a rate for each pair. One reference per group is enough, and the reference cancels.

## 13. 60-second revision card

**Key insight:** an equation is an edge in both directions, with v and 1 / v. Give every variable of a group its amount in one common unit. Then C / D is a single division.

**Invariant:** `variable = amount · unit` for every variable that was reached.

**Complexity:** O(V + E + Q) expected time, O(V + E) space.

**Code skeleton:**

```java title="Evaluate Division: the core"
import java.util.*;

class Solution {
    private record Edge(String to, double factor) {}                     // variable = factor * to

    private final Map<String, List<Edge>> graph = new HashMap<>();
    private final Map<String, String> unit = new HashMap<>();
    private final Map<String, Double> amount = new HashMap<>();

    public double[] calcEquation(List<List<String>> equations, double[] values, List<List<String>> queries) {
        for (int i = 0; i < values.length; i++) {
            String a = equations.get(i).get(0), b = equations.get(i).get(1);
            graph.computeIfAbsent(a, k -> new ArrayList<>()).add(new Edge(b, values[i]));
            graph.computeIfAbsent(b, k -> new ArrayList<>()).add(new Edge(a, 1 / values[i]));
        }
        for (List<String> e : equations) measure(e.get(0), e.get(0), 1.0);
        double[] answers = new double[queries.size()];
        for (int q = 0; q < answers.length; q++) {
            String c = queries.get(q).get(0), d = queries.get(q).get(1);
            answers[q] = unit.containsKey(c) && unit.get(c).equals(unit.get(d))
                    ? amount.get(c) / amount.get(d) : -1.0;
        }
        return answers;
    }

    private void measure(String v, String start, double value) {         // v = value * start
        if (unit.putIfAbsent(v, start) != null) return;
        amount.put(v, value);
        for (Edge e : graph.get(v)) measure(e.to(), start, value / e.factor());
    }
}
```

**Main traps:**

- An unknown x gives −1.0, also for x / x.
- Two edges per equation.
- `next = current / factor`, not times.
- Different units mean "not determined".
- Compare decimals with a tolerance.

**What to say in one breath:** "Variables are nodes, and a / b = v is an edge with v one way and 1 / v the other way. In each component I pick one variable as the unit and find the amount of all others with a search. C over D is amount C divided by amount D, if both have the same unit, and −1 otherwise. Linear once, then constant time per query."
