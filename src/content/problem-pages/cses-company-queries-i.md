---
problemId: cses-company-queries-i
title: Company Queries I
source: cses
sourceUrl: https://cses.fi/problemset/task/1687
difficulty: medium
patterns: [trees, binary-lifting, ancestors, offline-queries]
relatedLessons: [a6-lca, a6-nary-trees, a6-height-depth, a13-powers-of-two, a14-deriving-optimization]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

A company has n employees with the numbers 1 to n. Employee 1 is the general director and has no boss. Everybody else has exactly one boss. You get q questions. Each question names an employee x and a number k, and asks: who is the boss k levels above x? One level above x is the boss of x, two levels above is the boss of this boss, and so on. If the hierarchy ends before k levels, print -1.

**Example 1** (the CSES example)

- Input: `5 3`, then the bosses of 2, 3, 4, 5: `1 1 3 3`, then the questions `4 1`, `4 2`, `4 3`
- Output: `3`, `1`, `-1`
- Why: the boss of 4 is 3, and the boss of 3 is 1. Nobody is above 1, so there is no third level.

**Example 2** (an extra example)

- Input: `4 2`, then the bosses `1 2 3`, then the questions `4 3`, `4 4`
- Output: `1`, `-1`
- Why: the company is one long line, 4 → 3 → 2 → 1. Three levels lead exactly to the director, four levels lead to nobody.

**What the problem statement guarantees**

- 1 ≤ n, q ≤ 2 · 10^5.
- The boss e_i of employee i satisfies 1 ≤ e_i ≤ i − 1. So a boss always has a smaller number.
- 1 ≤ x ≤ n and 1 ≤ k ≤ n.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The idea behind the fast solution comes back in many other problems, so it is worth finding a piece of it yourself.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Draw the company with the bosses `1 2 3 3 5 6 7 1 9` for the employees 2 to 10. Answer the questions `8 5`, `4 1` and `10 3` with your finger.
3. Write the solution that you did with your finger. How many steps does it take in the worst case, for all questions together?
4. Suppose you may write down one extra number for each employee. Which number would help most with the question `8 5`?
5. Write a program for n = q = 200,000, and test it with a company that is one long line.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If you know for every employee who is one level above, you can find out for every employee who is two levels above. How many steps does that take for each employee? And how do you get four levels from there?

> [!HINT] Hint 2: the kind of tool you need
> You can't store every level for everybody. But every number k can be put together from the lengths 1, 2, 4, 8, 16, … with each length used at most once. So store only those levels for each employee.

> [!HINT] Hint 3: almost the whole plan
> Make a table with 18 rows, one for each length 2^j, and one column for each employee. Row 0 holds the bosses. Each entry in row j is found by two jumps in row j − 1. Use 0 for "nobody", and let 0 lead to 0. For a question, look at the binary digits of k. For each digit 1 at position j, replace x by its entry in row j. If x is 0 at the end, print -1.

**Check yourself before revealing the walkthrough**

- [ ] The CSES example gives 3, 1, -1
- [ ] A question that ends exactly at the director gives 1, and one level more gives -1
- [ ] n = 1 works, although the line with the bosses is empty
- [ ] One long line of 200,000 employees with 200,000 questions is fast enough
- [ ] In this long line, the question `200000 199999` gives 1

## 3. Interview script: understand the problem (≈4 min)

**Me:** The company is a tree. The director is at the top, and an arrow from each employee leads to the boss. A question is a walk of k arrows upwards. Is that right?

**Interviewer:** Yes.

**Me:** Let me draw an example with ten employees. The bosses of 2 to 10 are `1 2 3 3 5 6 7 1 9`.

```mermaid title="The example company: the boss is above"
flowchart TD
    N1((1)) --> N2((2))
    N1 --> N9((9))
    N2 --> N3((3))
    N9 --> N10((10))
    N3 --> N4((4))
    N3 --> N5((5))
    N5 --> N6((6))
    N6 --> N7((7))
    N7 --> N8((8))
```

**Me:** For x = 8 and k = 5, I walk 7, 6, 5, 3, 2. The answer is 2. For x = 10 and k = 3, I walk 9, 1, and then there is nobody. The answer is -1.

**Interviewer:** Good. What decides how long such a walk is?

**Me:** The level of x, so how far x is from the director. In a flat company the walks are short. In the worst case the company is one line, and a walk has almost n steps. Can that happen here?

**Interviewer:** Nothing in the statement forbids it.

**Me:** Then I have to expect 200,000 questions with walks of up to 200,000 steps. Does the hierarchy change between the questions?

**Interviewer:** No. You get all bosses first, and then the questions.

**Me:** That's important. I can prepare something once and use it for all questions.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n, q ≤ 2 · 10^5 | Up to 4 · 10^10 steps for walking. I need something like log n steps for a question. |
| 1 ≤ e_i ≤ i − 1 | A boss has a smaller number. When I go through the employees in the order 1, 2, 3, …, the boss is always finished before the employee. |
| 1 ≤ k ≤ n | k can be larger than the number of levels above x. Then the answer is -1. It also means that k needs at most 18 binary digits. |
| Time limit 1 s, memory limit 512 MB | A list of all bosses for everybody does not fit. A table with 18 numbers for each employee does. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The company can be one long line | No solution may depend on short walks. |
| The hierarchy does not change | Preparation pays off, since q questions share it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| For n = 1, the line with the bosses is empty or missing | I read number by number, not line by line, so both cases work. |
| All questions can be read before the first answer is printed | Only my offline alternative needs this. The other solutions answer one question at a time. |

### Edge cases I will keep in mind

- One employee: n = 1, question `1 1`. The answer is -1.
- The walk ends exactly at the director.
- The walk is one level too long.
- k is much larger than the level of x.
- The longest line: n = 200,000, question `200000 199999`.

## 4. Think out loud: from first idea to best solution

> "Walking up needs no memory besides the bosses, but it can take n steps. The other extreme is to write down all bosses for everybody. Then a question takes one step, but the lists are too big. I look for something in the middle: a few well chosen entries for each employee, from which I can reach every level in a few jumps. Powers of two do that."

A few words first. The company is a **rooted tree**: the director is the root, a boss is the **parent**, and everybody on the way up from x is an **ancestor** of x. The **depth** of x is the number of levels above x. If these words are new to you, [[cses-subordinates|Subordinates]] explains them with a picture. One thing is different there: on that page a boss can have a larger number than the employee. Here the statement promises a smaller one.

### Approach 1: Walk up one boss at a time (too slow)

#### What I say out loud

> "I store the boss of each employee. For a question I replace x by its boss, k times. If I leave the company, I stop. I use the number 0 for nobody."

#### Intuition

This is the problem as it is written. The finger moves up one arrow in each round.

```text
question 8 5

8  ->  7  ->  6  ->  5  ->  3  ->  2          5 arrows, answer 2
```

#### Algorithm

1. Read the bosses into `boss[2..n]`. `boss[1]` stays 0.
2. For each question: while k is larger than 0 and x is not 0, set x to `boss[x]` and k to k − 1.
3. Print x, or -1 if x is 0.

#### Why it is correct

After i rounds, x is the boss i levels above the first x, or 0 if there is none. After k rounds that is the answer. If x becomes 0 earlier, the hierarchy has ended, and more rounds would not change that. So stopping early is safe.

#### Dry run

The example company. Each row is one round.

| Question | Round | x after | k after | What happened |
|---|---|---|---|---|
| `8 5` | 1 | 7 | 4 | one level up |
| | 2 | 6 | 3 | one level up |
| | 3 | 5 | 2 | one level up |
| | 4 | 3 | 1 | one level up |
| | 5 | 2 | 0 | k is used up, print `2` |
| `4 1` | 1 | 3 | 0 | print `3` |
| `10 3` | 1 | 9 | 2 | one level up |
| | 2 | 1 | 1 | the director |
| | 3 | 0 | 0 | above the director is nobody, print `-1` |

#### Java code

```java title="Approach 1: walk up one boss at a time (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1];                        // boss[1] = 0: nobody
        for (int x = 2; x <= n; x++) boss[x] = next(in);

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = walk(boss, next(in), next(in));
            out.append(x == 0 ? -1 : x).append('\n');
        }
        System.out.print(out);
    }

    /** The boss k levels above x, or 0 if there is none. */
    static int walk(int[] boss, int x, int k) {
        while (k > 0 && x != 0) {                           // one level per round
            x = boss[x];
            k--;
        }
        return x;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The input has up to 600,000 numbers. `Scanner` is slow for that many. `StreamTokenizer` with a `BufferedReader` reads them quickly, and it does not care about line ends. The answers are collected in one `StringBuilder` and printed once.

#### Time complexity

**O(n + q · min(k, h))**, where h is the height of the tree, meaning the largest depth. In one long line h is n − 1. Then 200,000 questions with 200,000 rounds each are 4 · 10^10 rounds. At a rough 10^8 simple steps per second that is more than six minutes.

In a flat company this program is fast. If everybody has two direct workers, except the people on the lowest level, then 131,071 employees fit into a tree with h = 16.

#### Space complexity

**O(n)** for the bosses.

#### The bridge to the next approach

> "In the line, the questions for 200000 and for 199999 walk over almost the same people. I throw away everything I learn on the way. What if I keep it? The people above x are the boss of x, and then everybody above this boss. The boss has a smaller number, so that list is ready when I come to x. I copy it and put one name in front."

### Approach 2: Write down all bosses of everybody (too much memory)

#### What I say out loud

> "For each employee I store the whole list of people above, from the direct boss to the director. Then the question x, k is one look at place k − 1 of the list of x. If the list is shorter than k, the answer is -1."

#### Intuition

This is the other extreme: all the work is done before the first question.

```text
chain[1] =  (empty)
chain[2] =  1
chain[3] =  2 1
chain[5] =  3 2 1                  question 8 5
chain[6] =  5 3 2 1
chain[7] =  6 5 3 2 1              place:   0  1  2  3  4  5
chain[8] =  7 6 5 3 2 1                     7  6  5  3 [2] 1
```

Notice that every list is contained in the next one. The same names are stored again and again. That is where the memory goes.

#### Algorithm

1. The list of employee 1 is empty.
2. For x from 2 to n with boss b: the list of x is b, followed by the list of b.
3. For a question: if k is at most the length of the list of x, print the entry at place k − 1. Otherwise print -1.

#### Why it is correct

The person one level above x is b. The person i levels above x, for i ≥ 2, is i − 1 levels above b. So the list of b, moved by one place, gives all other levels. The list of b is complete, because b < x.

#### Dry run

| x | Boss b | List of b | List of x |
|---|---|---|---|
| 1 | | | (empty) |
| 2 | 1 | (empty) | 1 |
| 3 | 2 | 1 | 2 1 |
| 4 | 3 | 2 1 | 3 2 1 |
| 5 | 3 | 2 1 | 3 2 1 |
| 6 | 5 | 3 2 1 | 5 3 2 1 |
| 7 | 6 | 5 3 2 1 | 6 5 3 2 1 |
| 8 | 7 | 6 5 3 2 1 | 7 6 5 3 2 1 |
| 9 | 1 | (empty) | 1 |
| 10 | 9 | 1 | 9 1 |

The lists have 27 entries together. The questions: `8 5` reads place 4 of the list of 8 and prints `2`. `4 1` reads place 0 and prints `3`. For `10 3` the list has only two entries, so it prints `-1`.

#### Java code

```java title="Approach 2: write down all bosses of everybody (only for small depth)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] chain = new int[n + 1][];                   // chain[x][i] = the boss i + 1 levels above x
        chain[1] = new int[0];                              // nobody is above the director
        for (int x = 2; x <= n; x++) {
            int boss = next(in);
            chain[x] = extend(chain[boss], boss);           // the boss has a smaller number: ready
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            out.append(k <= chain[x].length ? chain[x][k - 1] : -1).append('\n');
        }
        System.out.print(out);
    }

    /** A new chain: first the boss, then everybody above the boss. */
    static int[] extend(int[] above, int boss) {
        int[] chain = new int[above.length + 1];
        chain[0] = boss;
        System.arraycopy(above, 0, chain, 1, above.length);
        return chain;
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n · h + q).** Each employee costs one copy of a list with up to h entries. Each question is O(1).

#### Space complexity

**O(n · h).** The lists have as many entries as all depths added up. For one long line of 200,000 employees that is 0 + 1 + … + 199,999 = 19,999,900,000 entries. With 4 bytes each, this is about 80 GB. The limit is 512 MB.

#### The bridge to the next approach

> "One extreme stores one level and walks far. The other stores all levels and doesn't walk. In the middle: I store only some levels. Which ones? If I store the levels 1 and 2, I need half the steps. If I add 4, a quarter. Each time I double the length, one more entry halves the walk. With the lengths 1, 2, 4, … up to 131,072 I have 18 entries for each employee, and every k is a sum of some of them."

### Approach 3: Store the jumps of length 1, 2, 4, 8, … (recommended)

#### What I say out loud

> "up[j][x] is the boss 2^j levels above x. Row 0 is the input. For row j I use the row before: a jump of length 8 is a jump of length 4, and then another jump of length 4. For a question, I write k in binary. For 5, that's 4 plus 1. So I make a jump of length 1 and a jump of length 4. Each question needs at most 18 jumps."

#### Intuition

This technique is called **binary lifting**. It has two halves: building the table, and using it.

**Building: two equal jumps make one of double length.** Here are the jumps that start at employee 8.

```mermaid title="From 8: one jump of length 4 is two jumps of length 2"
flowchart RL
    N8((8)) --> N7((7)) --> N6((6)) --> N5((5)) --> N3((3)) --> N2((2)) --> N1((1))
    N8 -.->|"length 2"| N6
    N6 -.->|"length 2"| N3
    N8 ==>|"length 4"| N3
```

To know who is 4 levels above 8, I don't walk 4 steps. I ask who is 2 levels above 8. That is 6. Then I ask who is 2 levels above 6. That is 3. Both answers are already in the table.

**Using: the binary digits of k say which jumps to make.** In the decimal system 305 means 3 · 100 + 0 · 10 + 5 · 1. In the **binary system** the places are worth 1, 2, 4, 8, … and each digit is 0 or 1.

```text
k = 5  =  1 0 1  in binary
          | | |
          | | +-- place 0, worth 1:  jump 1    8 -> 7
          | +---- place 1, worth 2:  digit 0, no jump
          +------ place 2, worth 4:  jump 4    7 -> 6 -> 5 -> 3 -> 2
                                               (one look into the table)
answer 2
```

In Java, `1 << j` is the number 2^j: a single 1 at place j. The operator `&` keeps only the ones that both numbers have. So `(k & (1 << j)) != 0` asks: "does k have a 1 at place j?" The lesson [[a13-powers-of-two|Powers of Two]] shows more of these tricks.

**How many rows?** The largest k is 200,000. 2^17 is 131,072, and 2^18 is 262,144, which is already more. So k has at most 18 digits, for the places 0 to 17. That makes 18 rows.

#### Algorithm

1. Make a table `up` with 18 rows and n + 1 columns. Column 0 means "nobody" and holds zeros.
2. Read the bosses into row 0. `up[0][1]` stays 0.
3. For j from 1 to 17 and each x: `up[j][x] = up[j - 1][up[j - 1][x]]`.
4. For each question, go through the places j from 0 to 17. If k has a 1 at place j, set x to `up[j][x]`.
5. Print x, or -1 if x is 0.

#### Why it is correct

**The table:** row 0 is right, because it is the input. Suppose row j − 1 is right. Walking 2^j levels is the same as walking 2^(j−1) levels and then 2^(j−1) levels again. The first half ends at `up[j - 1][x]`, and the second half starts there. So row j is right as well.

**Nobody stays nobody:** if the first half already leaves the company, it ends at 0. Column 0 holds only zeros, so the second half stays at 0. No special case is needed.

**The question:** k is the sum of the powers 2^j for its digits 1. **Invariant:** after place j, x is the person that is reached by as many levels as the last j + 1 digits of k are worth. After all 18 places this is k.

**The order of the jumps does not matter.** 1 level and then 4 levels is the same as 4 and then 1. Both are 5 arrows on the only way up.

**The 20-second version to say to the interviewer:**

> "For each person I store who is 1, 2, 4, 8 and so on levels above. Each row comes from the one before by jumping twice. Any k is a sum of different powers of two, so I make one jump for each binary digit 1. That's at most 18 jumps for a question. Nobody is number 0, and 0 always leads to 0, so I test for -1 only at the end."

#### Dry run

First the table. Row 3 and all rows after it are 0, because nobody has 8 levels above.

| x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| j = 0, length 1 | 0 | 1 | 2 | 3 | 3 | 5 | 6 | 7 | 1 | 9 |
| j = 1, length 2 | 0 | 0 | 1 | 2 | 2 | 3 | 5 | 6 | 0 | 1 |
| j = 2, length 4 | 0 | 0 | 0 | 0 | 0 | 1 | 2 | 3 | 0 | 0 |
| j = 3, length 8 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 | 0 |

One entry in detail: `up[2][7]`. Two levels above 7 is 5, and two levels above 5 is 2. So the entry is 2.

Then the questions.

| Question | k in binary | Jump | x after | Comment |
|---|---|---|---|---|
| `8 5` | 101 | j = 0 | 7 | one level |
| | | j = 2 | 2 | four levels, print `2` |
| `4 1` | 1 | j = 0 | 3 | print `3` |
| `10 3` | 11 | j = 0 | 9 | one level |
| | | j = 1 | 0 | two levels above 9 is nobody, print `-1` |

#### Java code

```java title="Approach 3: store the jumps of length 1, 2, 4, 8, ... (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    static final int LEVELS = 18;                           // 2^18 = 262,144 is more than any k

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] up = new int[LEVELS][n + 1];                // up[j][x] = the boss 2^j levels above x, 0 = nobody
        for (int x = 2; x <= n; x++) up[0][x] = next(in);
        for (int j = 1; j < LEVELS; j++) {
            for (int x = 1; x <= n; x++) up[j][x] = up[j - 1][up[j - 1][x]];
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            for (int j = 0; j < LEVELS; j++) {
                if ((k & (1 << j)) != 0) x = up[j][x];      // k contains 2^j: jump that far
            }
            out.append(x == 0 ? -1 : x).append('\n');
        }
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O((n + q) · log n).** The table has 18 · 200,000 = 3.6 million entries, and each one takes two reads. A question looks at 18 places and makes at most 18 jumps. That is again 3.6 million steps for all questions. At a rough 10^8 simple steps per second, everything stays well below one second.

The table can be read with bad luck: a jump goes to a far place in memory each time, and such reads are slower than reading in order. With 18 jumps per question this is not a problem here.

#### Space complexity

**O(n · log n)**: 18 · 200,001 numbers with 4 bytes each, about 14.4 MB. That is far below 512 MB.

#### The bridge to the next approach

> "This is the solution I'd give. If the interviewer wants less memory, there are two directions. I can keep the jumps, but store only one long jump for each person. Or, if I may read all questions first, I can go back to the full lists of Approach 2, and keep only one of them at a time."

### Alternative: One long jump for each person

#### What I say out loud

> "Each person gets the boss and one more pointer that jumps further up. The lengths are arranged so that some people have short jumps and others have long ones. To reach a level, I take the long jump if it doesn't go too far. Otherwise I take one step to the boss, who has a different jump."

#### Intuition

The rule for the jump of x is short. Look at the boss b, at the jump that starts at b, and at the next jump after that one. If both jumps have the same length, x jumps over both of them. Otherwise x jumps only to b.

```text
depth         0     1     2     3     4     5     6
person        1 <-- 2 <-- 3 <-- 5 <-- 6 <-- 7 <-- 8
length of
its jump      0     1     1     3     1     1     3

jump of 5:    boss 3 jumps 1 level, to 2.  2 jumps 1 level, to 1.
              equal lengths: 5 jumps 1 + 1 + 1 = 3 levels, to 1
jump of 6:    boss 5 jumps 3 levels, to 1.  1 has no jump, length 0.
              different lengths: 6 jumps only to its boss 5
```

All lengths are 1, 3, 7, 15, …: twice the old length, plus one. Long jumps are rare, but you are never far away from one.

#### Algorithm

1. The director points to itself, both as boss and as jump, and has depth 0.
2. For x from 2 to n with boss b: compute the depth of x, and the jump by the rule above.
3. For a question: the wanted depth is depth of x minus k. If it is negative, print -1.
4. While x is deeper than wanted: take the jump if it does not lead above the wanted depth, otherwise go to the boss.

#### Why it is correct

Every person on the way up from x has a different depth. So the person I look for is the only one on this way with the wanted depth. Each move goes to somebody above, and never higher than the wanted depth. Since the depth gets smaller in each round, the loop ends exactly there.

This argument does not depend on the lengths of the jumps. They only decide how fast it is.

#### Dry run

| x | 1 | 2 | 3 | 4 | 5 | 6 | 7 | 8 | 9 | 10 |
|---|---|---|---|---|---|---|---|---|---|---|
| Boss | 1 | 1 | 2 | 3 | 3 | 5 | 6 | 7 | 1 | 9 |
| Depth | 0 | 1 | 2 | 3 | 3 | 4 | 5 | 6 | 1 | 2 |
| Jump to | 1 | 1 | 2 | 1 | 1 | 5 | 6 | 5 | 1 | 9 |

| Question | Wanted depth | Move | Why |
|---|---|---|---|
| `8 5` | 1 | 8 → 5 | the jump leads to depth 3, not too far |
| | | 5 → 3 | the jump leads to depth 0, too far, so take the boss |
| | | 3 → 2 | the jump leads to depth 1, print `2` |
| `4 1` | 2 | 4 → 3 | the jump leads to depth 0, too far; the boss is the answer, print `3` |
| `10 3` | −1 | | print `-1` without a walk |

#### Java code

```java title="Alternative: one long jump for each person"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] boss = new int[n + 1], depth = new int[n + 1], jump = new int[n + 1];
        boss[1] = jump[1] = 1;                              // the director points to itself
        for (int x = 2; x <= n; x++) {
            int b = next(in);
            boss[x] = b;
            depth[x] = depth[b] + 1;
            int first = depth[b] - depth[jump[b]];          // length of the jump from b
            int second = depth[jump[b]] - depth[jump[jump[b]]];     // and of the one after it
            jump[x] = first == second ? jump[jump[b]] : b;
        }

        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            int wanted = depth[x] - k;                      // the level on which the answer is
            if (wanted < 0) {
                out.append("-1\n");
                continue;
            }
            while (depth[x] > wanted) {
                x = depth[jump[x]] >= wanted ? jump[x] : boss[x];
            }
            out.append(x).append('\n');
        }
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

#### Time complexity

**O(n + q · log n).** The table is built in one pass. A question needs O(log n) moves: on the way up, the jumps get longer until the longest useful one, and then shorter again, and each length is used only a few times. I counted the moves for one long line of 200,000 people and 200,000 random questions with x in the lower half. The largest number was 42, and the average was about 29. Binary lifting needs at most 18.

#### Space complexity

**O(n)**: three arrays, about 2.4 MB, instead of 14.4 MB.

### Alternative: Read all questions first and keep one list

#### What I say out loud

> "Approach 2 failed because it kept the lists of all people at the same time. But if I walk through the tree with a depth-first search, I always know the way from the director to the person where I stand. That's one list. If all questions about this person are answered at this moment, I never need the list again."

#### Intuition

Answering the questions in an order that suits the program is called an **offline** solution. The array `path` holds one person per depth.

```text
standing at     path (depth 0, 1, 2, ...)          questions answered here
4               1  2  3  4                         4 1:  path[3 - 1] = 3
5               1  2  3  5                         (4 was overwritten)
8               1  2  3  5  6  7  8                8 5:  path[6 - 5] = 2
9               1  9 |3  5  6  7  8               (old names: |)
10              1  9  10 |5  6  7  8               10 3: 3 > 2, so -1
```

Notice that the old names behind the bar are never deleted. They are deeper than the current person, so no question reads them.

#### Algorithm

1. Build a list of direct workers for each person, and a list of questions for each person. Both are linked lists in arrays: `first…` holds the first entry, `next…` the one after it.
2. Start with a stack that holds the director.
3. Take a person x from the stack. Write x to `path[depth[x]]`.
4. For each question of x: if k is at most the depth of x, the answer is `path[depth[x] - k]`, otherwise -1.
5. Put all direct workers of x on the stack. Repeat until the stack is empty.
6. Print the answers in the order of the input.

#### Why it is correct

**Invariant:** when x is taken from the stack, `path[0]` to `path[depth[x]]` holds the way from the director to x.

A stack finishes everybody below a person before it goes on with somebody next to this person. So between taking a boss b and taking a worker x of b, only people below b are taken. They are all deeper than b, and they write only to places behind `depth[b]`. So the way to b is untouched, and x is written to the next place.

#### Dry run

| Taken from the stack | `path` up to this person | Question | Answer |
|---|---|---|---|
| 1 | 1 | | |
| 2 | 1 2 | | |
| 3 | 1 2 3 | | |
| 4 | 1 2 3 4 | `4 1` | `path[2]` = 3 |
| 5 | 1 2 3 5 | | |
| 6 | 1 2 3 5 6 | | |
| 7 | 1 2 3 5 6 7 | | |
| 8 | 1 2 3 5 6 7 8 | `8 5` | `path[1]` = 2 |
| 9 | 1 9 | | |
| 10 | 1 9 10 | `10 3` | -1, since 3 > 2 |

The answers are stored at their question numbers, so the output is `2`, `3`, `-1`.

#### Java code

```java title="Alternative: read all questions first and keep one list"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.StreamTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[] firstWorker = new int[n + 1], nextWorker = new int[n + 1], depth = new int[n + 1];
        for (int x = 2; x <= n; x++) {
            int boss = next(in);
            depth[x] = depth[boss] + 1;
            nextWorker[x] = firstWorker[boss];              // put x in front of the boss's list
            firstWorker[boss] = x;
        }
        int[] firstQuery = new int[n + 1], nextQuery = new int[q + 1], k = new int[q + 1];
        for (int i = 1; i <= q; i++) {
            int x = next(in);
            k[i] = next(in);
            nextQuery[i] = firstQuery[x];                   // the same kind of list, one per employee
            firstQuery[x] = i;
        }

        int[] answer = new int[q + 1], path = new int[n], stack = new int[n];
        int size = 0;
        stack[size++] = 1;
        while (size > 0) {
            int x = stack[--size];
            path[depth[x]] = x;                             // path[0..depth[x]] = director, ..., x
            for (int i = firstQuery[x]; i != 0; i = nextQuery[i]) {
                answer[i] = k[i] <= depth[x] ? path[depth[x] - k[i]] : -1;
            }
            for (int w = firstWorker[x]; w != 0; w = nextWorker[w]) stack[size++] = w;
        }

        StringBuilder out = new StringBuilder();
        for (int i = 1; i <= q; i++) out.append(answer[i]).append('\n');
        System.out.print(out);
    }

    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }
}
```

The search uses its own stack and not recursion. In one long line, a recursive version would be 200,000 calls deep, and that can overflow the call stack of Java.

#### Time complexity

**O(n + q).** Each person is put on the stack and taken from it once. Each question is answered in O(1).

#### Space complexity

**O(n + q)** for a few arrays. All questions have to be in memory.

## 5. Comparison table

n = number of employees, q = number of questions, h = height of the tree, at most n − 1. No approach depends on chance. The time columns differ where flat companies are easier than deep ones.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Walk up | O(n + q · h), fast in flat companies | O(n · q) | O(n) |
| 2. All bosses of everybody | O(n · h + q) | O(n² + q) | O(n · h), up to about 80 GB |
| 3. Jumps of length 1, 2, 4, … | O((n + q) · log n) | O((n + q) · log n) | O(n · log n), about 14.4 MB |
| Alternative: one long jump | O(n + q · log n) | O(n + q · log n) | O(n) |
| Alternative: questions first | O(n + q) | O(n + q) | O(n + q) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Walk up | Five lines, no preparation | Up to n steps for one question | Few questions, or a hierarchy that is known to be flat |
| 2. All bosses of everybody | A question is one look | Memory grows with n² in a long line | Small or flat companies with very many questions |
| 3. Jumps of length 1, 2, 4, … | Short, fast in every tree, and the table answers other questions too | 18 numbers for each person | The answer in an interview |
| Alternative: one long jump | Very little memory; new employees can be added at the bottom | The rule for the jump is hard to explain | When memory is tight |
| Alternative: questions first | Linear time, one simple array | Must know all questions in advance | Batch jobs with a fixed list of questions |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. It is short, it does not depend on the shape of the tree, and it answers each question at once.

**Is it optimal?** Not in theory. The offline version takes O(n + q), and any program must read the n + q lines, so linear time can't be improved by more than a constant factor. For these limits the factor of 18 does not matter: 3.6 million steps for the table and as many for the questions.

**When another one is better in practice:** if the company has a few levels only, as real companies do, Approach 1 is the best program. If employees are added while questions are asked, the alternative with one long jump works well, because a new person needs only the entries of the boss.

**Where to stop:** after Approach 3. Mention in one sentence that the memory could be reduced to O(n).

## 7. Interview script: code it and test it

### What I say while coding

> "`up[j][x]` is the boss 2^j levels above x. I write that down first."

> "18 rows, because 2^18 is larger than the largest k. With 17 rows I would lose the digit that is worth 131,072."

> "I number the employees from 1, so 0 is free for nobody. The array has zeros at the start, so column 0 and the director are right without any code."

> "The outer loop goes over the rows. Row j reads only row j − 1, so this row must be complete."

> "In the question loop I compare with `!= 0`, not with `== 1`. The result of the `&` is 2^j, not 1."

### Testing out loud

**Example 1:** row 0 is 0, 1, 1, 3, 3 for the employees 1 to 5, and row 1 is 0, 0, 0, 1, 1. `4 1` jumps to 3. `4 2` jumps with length 2 to 1. `4 3` jumps to 3 and then two levels above 3, that is 0. It prints `3`, `1`, `-1`. Correct.

**A normal case, `8 5` in the big example:** 5 is 101 in binary. 8 → 7 → 2. It prints `2`. Correct.

**One employee, `1 1`:** `up[0][1]` is 0. It prints `-1`. The empty line in the input does not matter, since I read number by number. Correct.

**Exactly at the director, and one level too long, Example 2:** 4 has three levels above. `4 3` jumps 4 → 3 → 1 and prints `1`. `4 4` uses the jump of length 4, which is 0 for 4. It prints `-1`. Correct.

**k much larger than the level:** `8 7` jumps with the lengths 1, 2 and 4: 8 → 7 → 5 → 0. It prints `-1`. Two of the jumps were still inside the company, and the last one left it. Correct.

**The longest line:** n = 200,000, question `200000 199999`. The program prints `1`. The question `200000 131072` uses only the last row and prints `68928`, which is 200,000 − 131,072. Correct.

**Official tests:** the site stores 6 of the CSES tests, with n up to 10. All five programs pass them. The large cases come from my own tests: lines, stars, two long branches and random companies with 200,000 employees and 200,000 questions.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Tree, -1, long line, no changes |
| Two extremes | 6 min | Walk up, all lists, the 80 GB |
| The idea | 8 min | Doubling, binary digits of k, 18 rows |
| Code | 7 min | Table, then the questions |
| Test | 6 min | `4 3` of the example, director, longest line |
| Challenges and follow-ups | 12 min | Memory, order of the jumps, other questions for the table |
| Reserve | 2 min | |

**Where the time should go:** into one entry of the table, worked out by hand, such as `up[2][7]`. If you can explain this entry, you can write the loop.

**If you get stuck:**

1. Say the two extremes and what each one costs. Then ask what lies between them.
2. If you don't come to powers of two, start with "I store the boss 100 levels above". Then a walk has up to 2,000 long steps and 99 short ones. Say that this is an improvement, and ask yourself why only one length.
3. If a result is wrong, print the first three rows of the table for a line of five people. You can check them at a glance.

## 9. Interviewer challenges

### About the table

#### Why powers of two? Would powers of three also work?

**What they are testing:** whether you understand what the lengths have to do.

**How to reason:** which lengths are needed so that every k is a short sum, and how are they computed?

**What I say:** "Powers of three work too. Then a digit can be 0, 1 or 2, so I may need the same jump twice. For k up to 200,000 there are 12 digits in base three, so 12 rows instead of 18, but up to 24 jumps instead of 18. Building a row takes three jumps for each entry. I take two, because then each digit is a yes or no, and Java gives me the digits directly."

**Nuance:** a larger base saves memory and costs jumps. In the extreme case of a base of about √n there are two rows and up to 2 · √n jumps.

#### Why do you fill the table row by row? Could you fill it person by person?

**What they are testing:** whether you know which entries must be ready.

**How to reason:** which entries does `up[j][x]` read? Are they ready in the other order?

**What I say:** "It reads row j − 1 for x and for a person above x. Row by row this is always ready, whatever the numbers are. Person by person also works here, because the statement promises that a boss has a smaller number. Then all rows of the boss are finished. In [[cses-subordinates|Subordinates]] this isn't promised, and there I'd get wrong entries."

**Nuance:** person by person has an advantage if people join later. A new person at the bottom gets 18 entries, and nothing else changes.

### About the questions

#### You make up to 18 jumps even if x has already left the company. Is that a problem?

**What they are testing:** whether you can defend the number 0 as "nobody".

**How to reason:** what does `up[j][0]` contain, and what would a wrong value there do?

**What I say:** "No. Column 0 is never written with anything other than 0, so 0 leads to 0. The extra jumps cost a few reads. I could stop early, but it would be one more condition in the inner loop. What I must not do is let the director point to itself. Then `4 3` in the example would print 1 instead of -1. I tried it."

**Nuance:** a director who points to itself is useful in other tasks, such as the search for a common boss. There, "too high" should end at the top. Here I'd need the depth to detect -1.

#### Can you find the depth of x with this table, without a depth array?

**What they are testing:** whether you can use the table in another way.

**How to reason:** try the long jumps first, and make only those that stay inside the company.

**What I say:** "Yes. I go from the longest jump to the shortest. If `up[j][x]` is not 0, I jump and add 2^j to a counter. At the end x is the director, and the counter is the depth. For 8 in the example: 8 is too long, 4 leads to 3, 2 leads to 1, 1 is too long. 4 + 2 = 6."

**Nuance:** here the order matters, unlike in the question loop. This pattern, "jump if it is still allowed, longest jump first", is a binary search on the way up. [[cses-company-queries-ii|Company Queries II]] is built on it.

## 10. Follow-up questions the interviewer might ask

**"Who is the lowest common boss of two employees?"**
Bring both to the same depth with this table. Then jump together with the longest jumps first, as long as the two are still different. O(log n) for a question, with the same O(n · log n) space. That is [[cses-company-queries-ii|Company Queries II]].

**"Each person has a salary. Find the first boss above x who earns at least s."**
Store a second table: the largest salary among the 2^j people above x. Go from long to short jumps, and jump if the largest salary in this stretch is still below s. The next boss is the answer. O(log n) for a question, O(n · log n) space.

**"The arrows can form circles, as in a game where each planet has a teleporter."**
The table doesn't need a tree, only one arrow per place. Now k can be up to 10^9, so 30 rows are needed, and nobody ever leaves. O((n + q) · log k) time, O(n · log k) space. That is [[cses-planets-queries-i|Planets Queries I]].

**"New employees join at the bottom while questions are asked."**
A new person x with boss b gets `up[0][x] = b` and then the other 17 entries from people above, who are complete. O(log n) for each new person and for each question. If a person in the middle changes the boss, everybody below is affected, and this table is the wrong tool.

**"What if a question asks for everybody who is k levels below x?"**
That is the opposite direction, and there can be many people. Number the tree in the order of a depth-first search. Then the people below x form one block of numbers. Store a sorted list of these numbers for each depth, and find the block in the list for depth of x plus k with two binary searches. O(n) preparation and O(log n) for a question that asks only how many.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Counting on short walks.** Random companies are flat, and walking up passes such tests. One long line makes it take up to 4 · 10^10 steps.
- **Making rows for the lengths 1, 2, 3, 4, …** If row j is computed as `up[0][up[j - 1][x]]`, it is only j + 1 levels up. For `8 5` in the big example the program prints `3` instead of `2` (verified).
- **Asking whether k is larger than the number of x.** The level of x and the number of x are different things. Employee 9 has the depth 1.

### Implementation mistakes

> [!MISTAKE] One row too few
> With 17 rows, the digit worth 131,072 is ignored. In a line of 200,000 people, the question `200000 131072` prints `200000` instead of `68928`, and `200000 199999` prints `131073` instead of `1` (verified). All tests with fewer than 131,072 levels still pass.

- **`(k & (1 << j)) == 1`.** The result is 2^j, so this is true only for j = 0. The CSES example then prints `3`, `4`, `3` (verified).
- **The director as the own boss.** The CSES example prints `1` in the last line instead of `-1` (verified).
- **Forgetting to turn 0 into -1.** The last line of the CSES example is then `0` (verified).
- **Reading the bosses with `readLine` for n = 1.** The line can be empty, and a tokenizer without tokens throws an exception. Reading number by number avoids the question.
- **`Scanner` and `println` for each answer.** 600,000 numbers and 200,000 lines are a lot for one second.

## 12. Pattern recognition

**The pattern:** binary lifting. Store the result of 1, 2, 4, 8, … equal steps, and put any number of steps together from them.

**Signals in the problem statement:**

- "k levels up", "after k moves", "the k-th …": the same step is repeated many times.
- Each place has exactly one next place: a boss, a parent, a teleporter.
- There are many questions, and the structure doesn't change.
- A walk can have up to n steps, or k can be as large as 10^9.

**Related problems in this list:**

- [[cses-company-queries-ii|Company Queries II]]: the same table finds the lowest common boss.
- [[cses-distance-queries|Distance Queries]]: from the common boss to the length of the way between two nodes.
- [[cses-planets-queries-i|Planets Queries I]]: the same jumps in a graph with circles, and k up to 10^9.
- [[cses-subordinates|Subordinates]]: the same kind of company, asked from top to bottom.
- [[cses-static-range-minimum-queries|Static Range Minimum Queries]]: doubling on an array instead of a tree.

**Takeaway:** if one step is too slow and all steps are too many, store the steps 1, 2, 4, 8, ….

## 13. 60-second revision card

**Key insight:** 2^j levels up is twice 2^(j−1) levels up. The binary digits of k say which jumps to make.

**Invariant:** after the places 0 to j, x has moved up by the value of the last j + 1 binary digits of k.

**Complexity:** O((n + q) · log n) time and O(n · log n) space: 18 rows, about 14.4 MB.

**Code skeleton:**

```java title="Company Queries I, compact"
import java.io.*;

public class Main {
    static int next(StreamTokenizer in) throws IOException {
        in.nextToken();
        return (int) in.nval;
    }

    public static void main(String[] args) throws IOException {
        StreamTokenizer in = new StreamTokenizer(new BufferedReader(new InputStreamReader(System.in)));
        int n = next(in), q = next(in);
        int[][] up = new int[18][n + 1];                    // 0 = nobody
        for (int x = 2; x <= n; x++) up[0][x] = next(in);
        for (int j = 1; j < 18; j++) {
            for (int x = 1; x <= n; x++) up[j][x] = up[j - 1][up[j - 1][x]];
        }
        StringBuilder out = new StringBuilder();
        while (q-- > 0) {
            int x = next(in), k = next(in);
            for (int j = 0; j < 18; j++) if ((k & (1 << j)) != 0) x = up[j][x];
            out.append(x == 0 ? -1 : x).append('\n');
        }
        System.out.print(out);
    }
}
```

**Main traps:**

- 18 rows, not 17.
- 0 means nobody and leads to 0.
- `!= 0` after the `&`, not `== 1`.
- Print -1 instead of 0.

**What to say in one breath:** "For each employee I store the boss 1, 2, 4, 8 and so on levels above. Each row is the row before, applied twice. For a question I make one jump for each 1 in the binary form of k. That is at most 18 jumps, in any tree. If I end at number 0, there's no such boss, and I print -1."
