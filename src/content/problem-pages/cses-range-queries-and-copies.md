---
problemId: cses-range-queries-and-copies
title: Range Queries and Copies
source: cses
sourceUrl: https://cses.fi/problemset/task/1737
difficulty: hard
patterns: [range-queries, segment-tree, persistence, offline-queries]
relatedLessons: [a12-segment-trees, a12-fenwick, a2-prefix-suffix, a1-recursion, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You keep a list of arrays. At the start it contains one array with n integers, which has the number 1. Then q queries come, which must be handled in the given order. There are three kinds:

- `1 k a x`: set the value at position a of array k to x.
- `2 k a b`: print the sum of the values from position a to position b of array k.
- `3 k`: make a copy of array k and put it at the end of the list.

Positions and arrays count from 1. After a copy, the two arrays are independent: a change of one doesn't change the other.

**Example 1** (the CSES example)

```text
Input                 Output
5 6
2 3 1 2 5
3 1
2 1 1 5               13
2 2 1 5               13
1 2 2 5
2 1 1 5               13
2 2 1 5               15
```

The copy gets the number 2. Both arrays have the sum 13. Then position 2 of array 2 changes from 3 to 5. Array 1 still has the sum 13, and array 2 has the sum 15.

**Example 2** (an extra example)

- Input: `4 9`, then the array `4 1 3 2`, then `1 1 2 6`, `3 1`, `1 1 4 9`, `1 2 2 5`, `3 2`, `1 3 1 7`, `2 1 1 4`, `2 2 1 4`, `2 3 1 2`
- Output: `22`, `14`, `12`
- Why: at the end array 1 is 4 6 3 9, array 2 is 4 5 3 2, and array 3 is 7 5 3 2. The questions ask for all of array 1, all of array 2, and the first two values of array 3.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- 1 ≤ t_i, x ≤ 10^9, where t_i are the starting values.
- 1 ≤ a ≤ b ≤ n, so no range is empty.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It helps to know a structure that answers range sums while single values change in *one* array. The new difficulty is the copies.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Write the direct solution. Compute its time and its memory for n = q = 200,000 with only copies.
3. Two arrays differ in one position. How much of their data is the same? How could they share it?
4. Take a structure that you know for sums with changes. Which parts of it does one change touch? What if you must not overwrite them?
5. Test with both examples, and with a copy of a copy.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Right after a copy, both arrays are equal. So you don't need to copy any values. It is enough that both numbers lead to the same data. When does this become a problem, and what is the smallest part that you must make new at that moment?

> [!HINT] Hint 2: the kind of tool you need
> In a segment tree, a change of one value touches only the nodes on the way from the root to one leaf. Don't overwrite them. Make new nodes, and let them use the untouched parts of the old tree. This is called a persistent segment tree.

> [!HINT] Hint 3: almost the whole plan
> Store for each node its sum and the numbers of its left and right child. Keep one root per array. A set creates a new node for each level: it has one new child, and the other child is the old one. The new root becomes the root of this array. A copy stores the same root a second time. A question is the usual range sum, starting from the root of its array. Old nodes are never changed, so no other array notices anything.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives 13, 13, 13, 15, and Example 2 gives 22, 14, 12
- [ ] After a copy, I can change the original or the copy, and the other one stays the same
- [ ] I can say how many new nodes one change creates for n = 200,000
- [ ] I can say how much memory my arrays need
- [ ] Three values of 10^9 give the sum 3000000000

## 3. Interview script: understand the problem (≈4 min)

**Me:** After a copy, may I still change the old array? Or is it frozen?

**Interviewer:** You may change any array in the list, old or new.

**Me:** So the arrays form a kind of family tree. A copy starts with the state of its parent, and then each goes its own way. And a copy of a copy is allowed too?

**Interviewer:** Yes.

**Me:** Let me do Example 2 by hand.

```text
                     array 1      array 2      array 3
start                4 1 3 2
set 1: place 2 = 6   4 6 3 2
copy 1               4 6 3 2      4 6 3 2
set 1: place 4 = 9   4 6 3 9      4 6 3 2
set 2: place 2 = 5   4 6 3 9      4 5 3 2
copy 2               4 6 3 9      4 5 3 2      4 5 3 2
set 3: place 1 = 7   4 6 3 9      4 5 3 2      7 5 3 2
```

**Me:** The last line has twelve numbers. But the start and four sets describe everything. Most numbers are the same as in the line above. If I really copy, how bad is that? 200,000 copies of 200,000 numbers with 4 bytes each are 160 GB.

**Interviewer:** You have 512 MB.

**Me:** Then the arrays must share what they have in common. Do I have to answer right away, or do I know all queries at the start?

**Interviewer:** You get the whole input at once. But I'd be interested in a solution that answers each question immediately.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n, q ≤ 2 · 10^5 | A copy must not cost n steps, and a question must not either. I need about log n steps per query. |
| t_i, x ≤ 10^9 | A sum can reach 2 · 10^5 · 10^9 = 2 · 10^14. That needs `long`. The single values fit in `int`. |
| 1 ≤ a ≤ b ≤ n | No empty range. |
| Memory limit 512 MB | Real copies are impossible: up to 160 GB. I must count what my structure needs. |
| Time limit 1 s | Up to a million numbers to read, so fast input matters. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Every array may be changed, also after it was copied | Shared data must never be overwritten. |
| Copies of copies are allowed | The states form a tree, not a line. |
| The whole input is available at the start | I may answer the questions in another order. But an immediate answer is preferred. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| k is always the number of an array that exists already | The queries make no sense otherwise. I don't check it. |
| There may be no question at all | Then the program prints nothing. |
| The new value may be equal to the old one | Then nothing changes, and no special case is needed. |

### Edge cases I will keep in mind

- One value per array, a copy, and a change of the original.
- A copy of a copy, and then a change of the first array.
- The same position set twice in one array.
- After a copy, both arrays are changed at different places.
- Sums above the limit of `int`.
- Only copies and changes, and no question.

## 4. Think out loud: from first idea to best solution

> "Real copies waste time and memory, because two copies are almost equal. A first idea is to store only the changes: then a copy is free, but a question must go through all changes. A second idea is to sort the questions so that one single array is enough, with changes that are undone. And the third idea is a tree in which a change creates only a few new nodes and shares the rest. That gives me all arrays at the same time."

### Approach 1: Really copy the arrays (too slow, too much memory)

#### What I say out loud

> "I keep a list of arrays. A copy is `clone()`, a set is one write, and a question is a loop."

#### Intuition

This is the statement as a program. All arrays are complete and independent of each other.

#### Algorithm

1. Store the starting array as array 1.
2. `1 k a x`: write x to place a of array k.
3. `2 k a b`: add up the places a to b of array k.
4. `3 k`: clone array k and store it under the next free number.

#### Why it is correct

`clone()` of an `int[]` makes a new array with the same numbers. After that, a write to one of the two has no effect on the other. So each array holds the values which it should have.

#### Dry run

Example 2.

| Query | Array 1 | Array 2 | Array 3 | Output |
|---|---|---|---|---|
| `1 1 2 6` | `4 6 3 2` | | | |
| `3 1` | `4 6 3 2` | `4 6 3 2` | | |
| `1 1 4 9` | `4 6 3 9` | `4 6 3 2` | | |
| `1 2 2 5` | `4 6 3 9` | `4 5 3 2` | | |
| `3 2` | `4 6 3 9` | `4 5 3 2` | `4 5 3 2` | |
| `1 3 1 7` | `4 6 3 9` | `4 5 3 2` | `7 5 3 2` | |
| `2 1 1 4` | 4 + 6 + 3 + 9 | | | 22 |
| `2 2 1 4` | | 4 + 5 + 3 + 2 | | 14 |
| `2 3 1 2` | | | 7 + 5 | 12 |

#### Java code

```java title="Approach 1: really copy the arrays (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[][] arrays = new int[q + 2][];                  // at most q copies; numbers from 1
        arrays[1] = new int[n + 1];                         // places 1..n
        for (int i = 1; i <= n; i++) arrays[1][i] = read(in);
        int count = 1;

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) {
                int a = read(in);
                arrays[k][a] = read(in);
            } else if (type == 2) {
                int a = read(in), b = read(in);
                out.append(sumEach(arrays[k], a, b)).append('\n');
            } else {
                arrays[++count] = arrays[k].clone();        // n + 1 numbers are copied
            }
        }
        System.out.print(out);
    }

    static long sumEach(int[] t, int a, int b) {
        long total = 0;
        for (int i = a; i <= b; i++) total += t[i];
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

`StreamTokenizer` is much faster than `Scanner`. It reads numbers as `double`, and all numbers up to 10^9 are exact there. All answers go into one `StringBuilder`, because printing line by line is slow.

#### Time complexity

**O(n · q)** in the worst case. A copy costs n steps and a question up to n steps. With q = 200,000 that is 4 · 10^10 steps, several minutes at a rough 10^8 simple steps per second.

#### Space complexity

**O(n · c)** for c copies. 200,000 copies of 200,000 `int` values need 160 GB. So this program would run out of memory long before it runs out of time. The text to be printed needs O(q), here and in all other approaches.

#### The bridge to the next approach

> "In Example 2, array 3 differs from array 2 in one value, and I copied four. What is the smallest description of array 3? 'Like array 2 at that moment, but with 7 at place 1.' So I could store only the changes, and let each state point to the state before it."

### Approach 2: Store only the changes (too slow)

#### What I say out loud

> "Every set creates a new state. I store three things about it: which state came before, which place has changed, and by how much. An array is then one number, its current state. A copy copies this one number. For a question I take the sum in the starting array, and add all changes in the range on the way back to the start."

#### Intuition

The states of Example 2 form a tree. State 0 is the starting array.

```mermaid title="The states of Example 2: every set makes a new state"
flowchart TD
    S0["state 0<br/>4 1 3 2"] -->|"place 2: +5"| S1["state 1<br/>4 6 3 2"]
    S1 -->|"place 4: +7"| S2["state 2<br/>4 6 3 9<br/>array 1 is here"]
    S1 -->|"place 2: -1"| S3["state 3<br/>4 5 3 2<br/>array 2 is here"]
    S3 -->|"place 1: +3"| S4["state 4<br/>7 5 3 2<br/>array 3 is here"]
```

Notice that only the arrows are stored, not the numbers in the boxes. State 1 is used by all three arrays, although it was written once. And the two copies left no trace in this picture: a copy doesn't create a state, it only lets another array point to the same box.

A state is never changed after it was made. This is the reason why sharing is safe.

#### Algorithm

1. Compute the prefix sums of the starting array: `prefix[i]` is the sum of the first i values.
2. `now[k]` is the current state of array k. `now[1]` is 0.
3. `1 k a x`: find the current value at place a: the starting value plus all changes at place a on the way back. Store a new state with the change x − old value. Set `now[k]` to it.
4. `2 k a b`: take `prefix[b] - prefix[a - 1]`, and add all changes at places in the range on the way back.
5. `3 k`: the new array gets the state `now[k]`.

#### Why it is correct

**Invariant:** the array in state s is the starting array plus all changes on the way from state 0 to s. For a new state this is true, because the change is x minus the value before, so place a becomes exactly x. The sum of a range is the sum at the start plus all changes that lie in the range.

A set moves only `now[k]`. The other arrays still point to their own states, and these are not touched.

#### Dry run

Example 2.

| Query | What happens | `now` for the arrays |
|---|---|---|
| `1 1 2 6` | old value 1: state 1 = (before 0, place 2, +5) | 1 |
| `3 1` | array 2 gets state 1 | 1, 1 |
| `1 1 4 9` | old value 2: state 2 = (before 1, place 4, +7) | 2, 1 |
| `1 2 2 5` | old value 1 + 5 = 6: state 3 = (before 1, place 2, −1) | 2, 3 |
| `3 2` | array 3 gets state 3 | 2, 3, 3 |
| `1 3 1 7` | old value 4: state 4 = (before 3, place 1, +3) | 2, 3, 4 |
| `2 1 1 4` | 10 at the start, states 2 and 1: + 7 + 5 = **22** | |
| `2 2 1 4` | 10 at the start, states 3 and 1: − 1 + 5 = **14** | |
| `2 3 1 2` | 5 at the start, states 4, 3 and 1: + 3 − 1 + 5 = **12** | |

#### Java code

```java title="Approach 2: store only the changes (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] before, place, change;                     // state s = state before[s], with change[s] more at place[s]

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] t = new int[n + 1];                           // state 0: the starting values
        long[] prefix = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            t[i] = read(in);
            prefix[i] = prefix[i - 1] + t[i];
        }
        before = new int[q + 1];
        place = new int[q + 1];
        change = new int[q + 1];
        int[] now = new int[q + 2];                         // now[k] = the current state of array k
        int arrays = 1, states = 0;                         // array 1 starts in state 0

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) {
                int a = read(in), x = read(in);
                long old = t[a] + chain(now[k], a, a);
                states++;
                before[states] = now[k];
                place[states] = a;
                change[states] = (int) (x - old);
                now[k] = states;
            } else if (type == 2) {
                int a = read(in), b = read(in);
                out.append(prefix[b] - prefix[a - 1] + chain(now[k], a, b)).append('\n');
            } else {
                now[++arrays] = now[k];                     // a copy is one number
            }
        }
        System.out.print(out);
    }

    /** All changes at the places a..b on the way from state s back to state 0. */
    static long chain(int s, int a, int b) {
        long total = 0;
        for (; s != 0; s = before[s]) {
            if (a <= place[s] && place[s] <= b) total += change[s];
        }
        return total;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q²)** in the worst case. A copy is O(1). But a set and a question walk back through all changes of their array. With 200,000 sets of the same array, the walks have 0, 1, 2, … steps, together about 2 · 10^10. That is still minutes at a rough 10^8 steps per second. If every array has only a few changes, this program is fast.

#### Space complexity

**O(n + q)**: the starting array, its prefix sums, and three numbers per set. From 160 GB to a few megabytes.

#### The bridge to the next approach

> "Copies are solved. What is slow is that every question collects the changes of its chain again. Two questions about state 4 and state 3 share nearly the whole way. For one single array with changes, I know a structure that answers in O(log n): a Fenwick tree. So let me visit the states one after the other with one array. If I walk through the picture along the arrows, going down is one set, and going back up is undoing this set."

### Approach 3: Visit all states with one array and undo

#### What I say out loud

> "I read all queries first. I build the tree of states and hang every question on the state that it asks about. Then I walk through the tree, always with one array and one Fenwick tree. When I enter a state, I do its set. When I leave it, I undo the set. While I'm in a state, I answer its questions."

#### Intuition

This is called an **offline** solution: it needs all queries before the first answer. The walk goes as deep as possible first, and then back (a **depth-first** walk). For Example 2:

```text
move          array now     questions answered here
start in 0    4 1 3 2
enter 1       4 6 3 2
enter 3       4 5 3 2       question 2: 1..4 = 14
enter 4       7 5 3 2       question 3: 1..2 = 12
leave 4       4 5 3 2
leave 3       4 6 3 2
enter 2       4 6 3 9       question 1: 1..4 = 22
leave 2       4 6 3 2
leave 1       4 1 3 2
```

Notice that the array after "leave 3" is the same as after "enter 1". So state 2, the other child, starts from the right values. At the end the starting array is back.

For the sums I use a **[[a12-fenwick|Fenwick tree]]**: it changes one value and gives a range sum, both in O(log n). [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]] explains it from zero.

To undo a set, I need the old value. When I enter a state, I exchange the value in the array with the value stored at the state. The state then holds the old one. When I leave, I exchange them again.

#### Algorithm

1. Read all queries. Each set makes a new state below the current state of its array, with a place and a value. Each question goes into the list of the current state of its array. A copy takes over the state number.
2. Start in state 0 and answer its questions.
3. If the current state has a child that was not visited, go there, exchange the values, and answer the questions of this state.
4. Otherwise exchange the values back and return to the state before. In state 0 the walk ends.
5. Print the answers in the order of the questions in the input.

#### Why it is correct

**Invariant:** while the walk is in state s, the array holds the values of state s.

- It's true at the start for state 0.
- Entering a child does exactly the set which made this child from the current state.
- Leaving a state restores the one value that was changed on entering. All deeper states were left before, so their changes are already undone. So the array is again the one of the state before.

Every state is entered once. So every question is answered, with the right values. The order of the answers is repaired by storing them under the number of the question.

#### Dry run

Example 2. The states are 1 (place 2, value 6), 2 (place 4, value 9), 3 (place 2, value 5) and 4 (place 1, value 7). State 1 has the children 3 and 2 in this order, because a new child is put at the front of the list.

| Step | Exchange | Array | Questions |
|---|---|---|---|
| enter 1 | place 2: 6 in, 1 kept | `4 6 3 2` | |
| enter 3 | place 2: 5 in, 6 kept | `4 5 3 2` | question 2 = **14** |
| enter 4 | place 1: 7 in, 4 kept | `7 5 3 2` | question 3 = **12** |
| leave 4 | place 1: 4 back | `4 5 3 2` | |
| leave 3 | place 2: 6 back | `4 6 3 2` | |
| enter 2 | place 4: 9 in, 2 kept | `4 6 3 9` | question 1 = **22** |
| leave 2 | place 4: 2 back | `4 6 3 2` | |
| leave 1 | place 2: 1 back | `4 1 3 2` | |

Sorted by question number, the program prints `22 14 12`.

#### Java code

```java title="Approach 3: visit all states with one array and undo"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static long[] tree;                                     // Fenwick tree over the values of the current state

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int[] t = new int[n + 1];
        tree = new long[n + 1];
        for (int i = 1; i <= n; i++) {
            t[i] = read(in);
            add(i, t[i]);
        }

        // Read everything. Each set makes a new state; each question is hung on the state it asks about.
        int[] before = new int[q + 1], place = new int[q + 1], value = new int[q + 1];
        int[] child = new int[q + 1], sibling = new int[q + 1];     // lists of the states made from a state
        int[] ask = new int[q + 1], next = new int[q + 1];          // lists of the questions of a state
        int[] from = new int[q + 1], to = new int[q + 1];
        int[] now = new int[q + 2];                         // now[k] = the current state of array k
        int arrays = 1, states = 0, questions = 0;
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) {
                int s = ++states;
                place[s] = read(in);
                value[s] = read(in);
                before[s] = now[k];
                sibling[s] = child[now[k]];
                child[now[k]] = s;
                now[k] = s;
            } else if (type == 2) {
                int i = ++questions;
                from[i] = read(in);
                to[i] = read(in);
                next[i] = ask[now[k]];
                ask[now[k]] = i;
            } else {
                now[++arrays] = now[k];
            }
        }

        // Walk over the tree of states. value[s] holds the old value while we are inside s.
        long[] answer = new long[questions + 1];
        int s = 0;
        answerAll(ask, next, from, to, answer, s);
        while (true) {
            int c = child[s];
            if (c != 0) {                                   // go down into the next unvisited state
                child[s] = sibling[c];
                s = c;
                swap(t, place, value, s);
                answerAll(ask, next, from, to, answer, s);
            } else if (s != 0) {                            // all done here: undo the set and go back
                swap(t, place, value, s);
                s = before[s];
            } else {
                break;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= questions; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    static void answerAll(int[] ask, int[] next, int[] from, int[] to, long[] answer, int s) {
        for (int i = ask[s]; i != 0; i = next[i]) {
            answer[i] = prefix(to[i]) - prefix(from[i] - 1);
        }
    }

    /** Exchanges t[place[s]] and value[s]: done once it sets, done twice it undoes. */
    static void swap(int[] t, int[] place, int[] value, int s) {
        int p = place[s], old = t[p];
        add(p, value[s] - old);
        t[p] = value[s];
        value[s] = old;
    }

    static void add(int i, long change) {
        for (; i < tree.length; i += i & -i) tree[i] += change;
    }

    static long prefix(int i) {
        long sum = 0;
        for (; i > 0; i -= i & -i) sum += tree[i];
        return sum;
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The walk is a loop, not a recursion. With 200,000 sets of one array the tree is a chain of 200,000 states, and a recursion of this depth can overflow the call stack.

#### Time complexity

**O((n + q) log n).** The start needs n insertions into the Fenwick tree. Every set is done once and undone once, and every question reads two prefix sums. Each of these operations takes at most 18 steps for n = 200,000. So it's roughly 2 · 10^5 · 18 for the start and 2 · 10^5 · 36 for the queries, together about 1.1 · 10^7 steps. That is well within the limit at a rough 10^8 steps per second.

On my laptop the program took between 0.10 and 0.14 seconds for two inputs with n = q = 200,000 (random queries, and nearly only sets on one array). These times are from one laptop that was busy with other work, four runs each with JDK 17, including the start of the JVM.

#### Space complexity

**O(n + q)**: ten `int` arrays with about q places, the values, the Fenwick tree and the answers. That is about 12 MB. No other fast solution on this page needs so little.

#### The bridge to the next approach

> "This is fast and small. But it needs all queries at the start. If the next query depends on my last answer, it doesn't work. For an immediate answer, all arrays must exist at the same time, and still share their data. So I look at a structure for sums and ask: what does one set really change in it? In a segment tree it's one node per level, and everything else stays. So I make only these nodes new."

### Approach 4: Persistent segment tree (recommended)

#### What I say out loud

> "I use a segment tree with sums, in which each node stores the numbers of its two children. A set doesn't overwrite anything. It creates a new node for every level on the way to the leaf. Each new node points to one new child and to one old child. The result is a new root, and through it I see the changed array. Through the old root I still see the old one. So an array is a root, and a copy is one more reference to the same root."

#### Intuition

In a [[a12-segment-trees|segment tree]], each node stands for a block of neighbours, and its two children stand for the two halves of it. The page [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]] builds it up from zero. If one value changes, only the blocks that contain it get another sum. That is one node on each level.

A structure is called **persistent** if its old states can still be used after a change. The method here has the name **path copying**: the nodes on the path are made new, all others are shared.

This is the tree of Example 2 after the first set, `1 1 2 6`. The nodes 1 to 7 are the starting tree. The nodes 8, 9 and 10 are new.

```mermaid title="After setting place 2 to 6: the new nodes 8, 9, 10 use the old nodes 3 and 5"
flowchart TD
    R1["node 1, old root<br/>places 1..4, sum 10"] --> A2["node 2<br/>places 1..2, sum 5"]
    R1 --> A5["node 5<br/>places 3..4, sum 5"]
    A2 --> A3["node 3<br/>place 1: 4"]
    A2 --> A4["node 4<br/>place 2: 1"]
    A5 --> A6["node 6<br/>place 3: 3"]
    A5 --> A7["node 7<br/>place 4: 2"]
    R8["node 8, new root<br/>places 1..4, sum 15"] --> N9["node 9<br/>places 1..2, sum 10"]
    R8 --> A5
    N9 --> A3
    N9 --> N10["node 10<br/>place 2: 6"]
```

Notice three things.

- From node 8, I reach the places 1, 2, 3, 4 with the values 4, 6, 3, 2. That's a complete tree.
- From node 1, I still reach 4, 1, 3, 2. No old node was changed.
- The nodes 3 and 5 have two parents. This is harmless, because nobody ever writes to them again.

In the usual segment tree, node v has the children 2v and 2v + 1. That can't work here, since a node may belong to several trees. So each node stores its two children.

#### Algorithm

1. **Build** the starting tree. Each new node gets the next free number. `root[1]` is its root.
2. **`set(v, …, a, x)`** returns a new node that is like v, but with x at place a. For a leaf, the sum is x. Otherwise one child is made new by the same method, and the other child is taken from v. The sum is the sum of both children.
3. `1 k a x`: `root[k] = set(root[k], …)`.
4. `2 k a b`: the usual range sum from `root[k]`: a node outside gives 0, a node completely inside gives its sum, otherwise ask both children.
5. `3 k`: the next array gets the root `root[k]`.

#### Why it is correct

**Invariant:** a node is never changed after `set` or `build` has returned it. So the values that can be reached from a root stay the same for ever.

**`set` returns the right tree.** For a leaf it is right: one place with the value x. For a larger block, place a lies in one half. The new child for this half is right, because the same argument holds for the smaller block. The other half doesn't contain a, so its values stay, and the old child is right for it. The sum of the new node is the sum of its children.

**Arrays don't disturb each other.** `1 k a x` changes only the entry `root[k]`. Every other array keeps its root, and by the invariant it keeps its values. This is also true for an array that had the same root a moment ago.

**A question** goes down in one tree as in every segment tree. The nodes that are read lie completely in the range, don't overlap, and cover it.

**The 30-second version to say to the interviewer:**

> "An array is a root. Nodes are written once and never changed. To set a value, I make new nodes for the blocks that contain this place, one per level, and they point to the old nodes for everything else. The new root shows the new array, the old root still shows the old one. So a copy only has to store the same root again. If one of the two arrays changes later, it gets a new root, and the other one doesn't notice."

#### Dry run

Example 2. A node is written as number:sum(left child, right child). A leaf has no children.

The start: `1:10(2,5)`, `2:5(3,4)`, `3:4`, `4:1`, `5:5(6,7)`, `6:3`, `7:2`.

| Query | New nodes | Roots of the arrays |
|---|---|---|
| `1 1 2 6` | `8:15(9,5)`, `9:10(3,10)`, `10:6` | 8 |
| `3 1` | none | 8, 8 |
| `1 1 4 9` | `11:22(9,12)`, `12:12(6,13)`, `13:9` | 11, 8 |
| `1 2 2 5` | `14:14(15,5)`, `15:9(3,16)`, `16:5` | 11, 14 |
| `3 2` | none | 11, 14, 14 |
| `1 3 1 7` | `17:17(18,5)`, `18:12(19,16)`, `19:7` | 11, 14, 17 |
| `2 1 1 4` | read node 11: **22** | |
| `2 2 1 4` | read node 14: **14** | |
| `2 3 1 2` | from node 17 to node 18, which covers 1 to 2: **12** | |

Look at the third line. Root 11 takes node 9 as its left child, which was made by the first set. New trees share nodes with older ones, whatever their age is. Altogether 19 nodes describe all five states with 20 values and their sums. Five separate trees would have 35 nodes.

#### Java code

```java title="Approach 4: persistent segment tree (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] left, right;                               // the children of a node; leaves have 0
    static long[] sum;                                      // written once, then never changed
    static int used;                                        // nodes 1..used exist

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int levels = 1;                                     // nodes on a way from the root to a leaf, at most
        for (int width = 1; width < n; width *= 2) levels++;
        int most = 2 * n + q * levels;
        left = new int[most];
        right = new int[most];
        sum = new long[most];
        used = 0;

        int[] root = new int[q + 2];                        // root[k] = the root of array k
        root[1] = build(in, 1, n);
        int arrays = 1;

        StringBuilder out = new StringBuilder();
        for (int j = 0; j < q; j++) {
            int type = read(in), k = read(in);
            if (type == 1) root[k] = set(root[k], 1, n, read(in), read(in));
            else if (type == 2) out.append(query(root[k], 1, n, read(in), read(in))).append('\n');
            else root[++arrays] = root[k];                  // same root, same content
        }
        System.out.print(out);
    }

    static int build(StreamTokenizer in, int from, int to) throws IOException {
        int v = ++used;
        if (from == to) {
            sum[v] = read(in);
            return v;
        }
        int mid = (from + to) / 2;
        left[v] = build(in, from, mid);
        right[v] = build(in, mid + 1, to);
        sum[v] = sum[left[v]] + sum[right[v]];
        return v;
    }

    /** Returns a new node for from..to: like node v, but with the value x at place a. */
    static int set(int v, int from, int to, int a, int x) {
        int copy = ++used;
        if (from == to) {
            sum[copy] = x;
            return copy;
        }
        int mid = (from + to) / 2;
        left[copy] = a <= mid ? set(left[v], from, mid, a, x) : left[v];
        right[copy] = a <= mid ? right[v] : set(right[v], mid + 1, to, a, x);
        sum[copy] = sum[left[copy]] + sum[right[copy]];
        return copy;
    }

    static long query(int v, int from, int to, int a, int b) {
        if (b < from || to < a) return 0;
        if (a <= from && to <= b) return sum[v];
        int mid = (from + to) / 2;
        return query(left[v], from, mid, a, b) + query(right[v], mid + 1, to, a, b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The nodes live in three arrays, and a node is an index. With objects, each node would need a header and references, and the program would create millions of objects.

#### Time complexity

**O(n + q log n).** Building makes 2n − 1 nodes. A set makes one node per level. For n = 200,000, a way from the root to a leaf has 18 or 19 nodes. A question makes at most four calls per level, and at most 71 in total. A copy is O(1).

So 200,000 queries need at most about 1.4 · 10^7 calls. By the rough rule of 10^8 simple steps per second that fits well. On my laptop the program took between 0.15 and 0.16 seconds for the same two inputs as in Approach 3.

#### Space complexity

**O(n + q log n).** I count the nodes before I create the arrays: at most 2n for the start and 19 for each set. For n = q = 200,000 that is 400,000 + 3,800,000 = 4,200,000 nodes. Each one needs two `int` and one `long`, so 16 bytes. Together that is about 67 MB of the 512 MB. The recursion is at most 19 calls deep.

## 5. Comparison table

n = length of an array, q = number of queries, c = number of copies. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Really copy the arrays | O(n · c + sum of the range lengths + q) | O(n · q) | O(n · c + n) |
| 2. Store only the changes | O(n + q · length of the chains) | O(n + q²) | O(n + q) |
| 3. One array, visit and undo | O((n + q) log n) | O((n + q) log n) | O(n + q) |
| 4. Persistent segment tree | O(n + q log n) | O(n + q log n) | O(n + q log n) |

The auxiliary space includes the stored arrays. The output is not counted.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Really copy the arrays | Four lines of logic | Up to 160 GB | If there are few copies or short arrays |
| 2. Store only the changes | Copy in one step, tiny memory | Long chains are slow | If each array has few changes |
| 3. One array, visit and undo | Fast, about 12 MB | Needs all queries at the start; more bookkeeping | If memory is scarce and the input is known |
| 4. Persistent segment tree | Answers at once; all states stay available; short code | About 67 MB | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Lead to it with two sentences: "Copies share nearly everything. So I never overwrite, and I make only the changed nodes new." Then draw the picture with four values.

**Is it optimal?** In the worst case a correct program has to read essentially the whole input, so O(n + q) is a lower bound. A factor of log n above it is fine for this size. In memory it isn't the best: Approach 3 needs O(n + q).

**When another one is better in practice:** Approach 3, if all queries are known and memory is small. It also works with any structure that can undo its last change, not only with trees that can be copied along a path.

**Where to stop:** after Approach 4 and a clean count of the nodes. Name the offline version as the way to save memory.

## 7. Interview script: code it and test it

### What I say while coding

> "Nodes are numbers. `left`, `right` and `sum` are parallel arrays. I write a comment: written once, then never changed. The whole solution depends on that."

> "How many nodes do I need? Building makes 2n − 1. Each set makes one per level. The number of levels is 1 plus the number of times I must double 1 to reach n. For 200,000 that's 19."

> "`set` returns the number of the new node. It takes the number before the recursive call, and fills in the children afterwards."

> "Exactly one child is new, the other one is `left[v]` or `right[v]` of the old node. No old node is on the left side of an assignment."

> "In `main` the line for a set is `root[k] = set(root[k], ...)`. If I forget the assignment, the new tree exists, but nobody can reach it."

> "The copy is `root[++arrays] = root[k]`. That's all."

### Testing out loud

**A normal case, Example 2:** I go through the nodes 8 to 19 as in the table. The roots at the end are 11, 14 and 17. It prints `22 14 12`. Correct.

**Example 1:** both arrays have root 1 at first, so both sums are 13. The set makes the nodes 10 to 13, and array 2 gets root 10 with the sum 15. Array 1 still has root 1. It prints `13 13 13 15`. Correct.

**One value, `7`, a copy, then set the original to 4:** the tree is one leaf. The set makes leaf 2 with 4, and the roots are 2 and 1. It prints `4` and `7`. Correct.

**A copy of a copy, `1 2` with `3 1`, `3 2`, then set array 1:** all three arrays have root 1. After `1 1 1 5` the roots are 4, 1, 1. Array 3 gives 3, array 1 gives 7. Correct.

**The same place twice, `1 2 3` with place 2 set to 9 and then to 4:** the roots are 1, then 6, then 9. The second set starts from root 6 and makes new nodes again, although nobody uses root 6 any more. It prints `8` for the whole array and `4` for place 2. Correct.

**Both arrays change after a copy, `1 2 3`: place 3 of array 1 becomes 8, place 1 of array 2 becomes 8:** the roots are 6 and 8. The sums are 1 + 2 + 8 = 11 and 8 + 2 + 3 = 13. Correct.

**Sums above `int`: three values of 10^9, a copy, and place 1 of the copy becomes 1:** it prints `3000000000` and `2000000001`. Correct.

**No question, `1 2` with a copy and a set:** the nodes 4 and 5 are made, and nothing is printed. Correct.

**Official tests:** the site stores three small CSES tests for this problem; the largest has n = 100 and 100 queries. All programs on this page pass them. That is little. So I also compared the programs with real copies on small random inputs, with every range of every array. Approaches 3 and 4 also ran with n = q = 200,000 against a separate reference program.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Which arrays may change, online or offline, memory |
| Real copies | 3 min | The cost: 160 GB |
| Sharing | 5 min | Only changes, tree of states |
| Persistent tree | 10 min | Picture with four values and three new nodes |
| Code | 10 min | Counting nodes, build, set, query |
| Test | 5 min | Example 1, change the original after a copy |
| Challenges and follow-ups | 6 min | Memory, offline version, range changes |
| Reserve | 2 min | |

**Where the time should go:** into the picture of old and new nodes. The code follows from it, and the code is short.

**If you get stuck:**

1. Solve it for one array first, with a usual segment tree. Then ask which nodes a set overwrites.
2. If you don't see how to share, write down the starting tree and the tree after one set, side by side. Mark the nodes that are equal.
3. If the persistent tree doesn't come together, use the offline walk. It needs only a Fenwick tree and a list of children.

## 9. Interviewer challenges

### About the idea

#### Two arrays share nodes. Why can't a change of one array damage the other?

**What they are testing:** whether you know the reason why sharing is safe.

**How to reason:** look for writes to nodes that already belong to a tree.

**What I say:** "There are no such writes. `set` writes only to nodes which it has created itself. They get their values before anyone else can see them. After that they're only read. The only thing that changes over time is the entry `root[k]`, and it belongs to one array."

**Nuance:** this is the general advantage of data that can't be changed. It can be shared freely, also between threads.

#### Why doesn't a Fenwick tree work in the same way?

**What they are testing:** whether you see what path copying needs from a structure.

**How to reason:** a change creates new versions of the places it touches. Who has to know about the new versions?

**What I say:** "A Fenwick tree is one flat array, and a place is found by its index. There is no node that points to another one. If I make new versions of 18 places, there's no root from which I can find them, and the other places too. In a tree with stored children, a new root is enough."

**Nuance:** you can store a list of old values with time stamps at each Fenwick place and search in it. That works for questions about the past of *one* array. Here the states branch, and that is harder.

### About memory

#### How do you know that 4.2 million nodes are enough?

**What they are testing:** whether you count instead of guessing a large number.

**How to reason:** nodes come from two places in the program: `build` and `set`.

**What I say:** "A tree with n leaves in which every other node has two children has 2n − 1 nodes. `set` makes one node per call and calls itself once per level. The halves are never larger than half the block, rounded up, so for 200,000 values there are at most 18 halvings, and 19 levels. That gives 2n + 19q. Copies and questions make no nodes."

**Nuance:** it isn't far from the real number. With 199,999 random sets, a limit of 18 nodes per set was too small in my test: the program stopped with an `ArrayIndexOutOfBoundsException` at index 4,000,000.

#### Can you save nodes if an array is set many times and never copied in between?

**What they are testing:** whether you can find waste in your own solution.

**How to reason:** a new node is needed only if somebody else can still see the old one.

**What I say:** "Yes. If a node was created after the last copy that involves this array, no other array can reach it. Then I may overwrite it. I'd store at each node which array created it, and give an array a new mark at each copy, for the original and for the copy. If the mark of the node fits, overwrite, otherwise make a new one. If there are no copies, that is a usual segment tree with nearly no new nodes."

**Nuance:** the worst case stays the same: a copy before every set. So I'd do it only if memory is a real problem.

## 10. Follow-up questions the interviewer might ask

**"What if a query adds x to a whole range of array k?"**
Path copying works with notes for whole nodes too. Pushing a note down would create new children, so it's easier to leave the notes where they are and add them up on the way down. O(log n) per query, and O(log n) new nodes per change. The notes are explained on [[cses-range-updates-and-sums|Range Updates and Sums]].

**"What is the sum of the range in array k as it was before the last m queries?"**
Keep for each array a list of its roots, each with the number of the query that made it. An old root still shows the old array. Find the right entry by binary search: O(log q + log n) per question, and O(q) more space for the lists.

**"Find the k-th smallest value in a range of one fixed array."**
Build one persistent tree over the values, not over the places: version i counts the first i elements. The difference of two versions counts the elements of a range. O(log n) per question after O(n log n) time and space.

**"All queries are known, and memory is 20 MB."**
Take Approach 3. O((n + q) log n) time and O(n + q) space, about 12 MB for the arrays.

**"Compare two arrays: what is the first place where they differ?"**
Store a hash of the block at each node. If two nodes have the same number, their blocks are equal and I can skip them. Otherwise compare the hashes of the left children and go into the first half that differs. O(log n) per question, with a tiny risk of a hash collision.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting only the time and not the memory.** 200,000 real copies need 160 GB. `clone()` is fast, but not that small.
- **Thinking that copies are expensive and sets are cheap.** In the persistent tree it's the other way round: a copy makes no node, a set makes up to 19.
- **Copying the whole tree at a set.** Only the blocks that contain the place get another sum. All others can be shared.
- **Thinking that only the copy may change.** The original may change as well. So neither of them owns the shared nodes.

### Implementation mistakes

> [!MISTAKE] Overwriting a shared node
> If `set` writes to node v instead of a new one, Example 1 gives `13 13 15 15` instead of `13 13 13 15` (verified). The change of array 2 is visible in array 1.

- **Copying the reference in Approach 1.** `arrays[++count] = arrays[k]` without `clone()` also gives `13 13 15 15` (verified). In Java this copies the address of the array, not its content.
- **Not storing the new root.** Calling `set(...)` without `root[k] =` gives `13 13 13 13` (verified).
- **Too few nodes.** With 18 nodes per set, 199,999 random sets for n = 200,000 end with an exception (verified). Small tests don't show it.
- **`int` for the sums.** Three values of 10^9 give `-1294967296` instead of 3000000000 (verified).
- **Approach 2: storing x instead of the change.** Example 1 gives `13 13 13 18` instead of `13 13 13 15` (verified).
- **Approach 2: computing the change from the starting value.** For `1 2 3` with place 2 set to 9 and then to 4, the answers are `15 11` instead of `8 4` (verified). The first set must be counted in the old value.
- **Approach 3: forgetting to undo.** Example 2 gives `24` instead of `22` for the first question (verified). Example 1 is still right.

## 12. Pattern recognition

**The pattern:** persistence by path copying. Never overwrite a node. Make the changed path new and share the rest. Each version is one root.

**Signals in the problem statement:**

- Many versions or copies of a large structure exist, and each differs a little from another one.
- Old versions are still asked, or even changed.
- One change touches only a few nodes of a tree.
- Full copies would need far too much memory.

If all queries are known at the start, the second pattern fits as well: walk over the tree of versions with one structure and undo.

**Related problems in this list:**

- [[cses-dynamic-range-sum-queries|Dynamic Range Sum Queries]]: the same questions and changes for one array, without copies.
- [[cses-dynamic-range-minimum-queries|Dynamic Range Minimum Queries]]: teaches the segment tree.
- [[cses-range-updates-and-sums|Range Updates and Sums]]: a segment tree whose changes hit whole ranges.
- [[cses-missing-coin-sum-queries|Missing Coin Sum Queries]]: can use versions of a tree over the values.
- [[cses-subtree-queries|Subtree Queries]]: also uses a depth-first walk to turn a tree into something simpler.

**Takeaway:** if a copy is nearly equal to its original, share the data and never write to the shared part.

## 13. 60-second revision card

**Key insight:** a set touches one node per level. Make these nodes new, share all others. A copy is a second reference to the same root.

**Invariant:** a finished node never changes. So whatever a root shows, it shows for ever.

**Complexity:** O(n) to build, O(log n) per set and question, O(1) per copy. O(n + q log n) space, here about 4.2 million nodes.

**Code skeleton:**

```java title="Range Queries and Copies with a persistent segment tree"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static int[] left, right;
    static long[] sum;
    static int used;

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = read(in), q = read(in);
        int most = 2 * n + 19 * q;                          // 19 levels are enough up to n = 262,144
        left = new int[most];
        right = new int[most];
        sum = new long[most];
        used = 0;
        int[] root = new int[q + 2];
        root[1] = build(in, 1, n);
        int arrays = 1;
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int type = read(in), k = read(in);
            if (type == 1) root[k] = set(root[k], 1, n, read(in), read(in));
            else if (type == 2) out.append(query(root[k], 1, n, read(in), read(in))).append('\n');
            else root[++arrays] = root[k];
        }
        System.out.print(out);
    }

    static int node(int l, int r, long total) {
        left[++used] = l;
        right[used] = r;
        sum[used] = total;
        return used;
    }

    static int build(StreamTokenizer in, int from, int to) throws IOException {
        if (from == to) return node(0, 0, read(in));
        int mid = (from + to) / 2;
        int l = build(in, from, mid), r = build(in, mid + 1, to);
        return node(l, r, sum[l] + sum[r]);
    }

    static int set(int v, int from, int to, int a, int x) {
        if (from == to) return node(0, 0, x);
        int mid = (from + to) / 2, l = left[v], r = right[v];
        if (a <= mid) l = set(l, from, mid, a, x);
        else r = set(r, mid + 1, to, a, x);
        return node(l, r, sum[l] + sum[r]);
    }

    static long query(int v, int from, int to, int a, int b) {
        if (b < from || to < a) return 0;
        if (a <= from && to <= b) return sum[v];
        int mid = (from + to) / 2;
        return query(left[v], from, mid, a, b) + query(right[v], mid + 1, to, a, b);
    }

    static int read(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

**Main traps:**

- Never write to an old node.
- Store the returned root.
- Count the nodes: 2n + 19q.
- Sums in `long`.

**What to say in one breath:** "Each array is the root of a segment tree, and nodes are never changed after they were made. A set makes one new node per level and shares all the others, so it costs at most 19 nodes here. A copy stores the same root again. A question is a usual range sum from the root of its array. That's O(log n) per query and about 67 MB. If all queries are known, I can also walk over the versions with one Fenwick tree and undo, which needs only about 12 MB."
