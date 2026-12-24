---
problemId: cses-permuted-binary-strings
title: Permuted Binary Strings
source: cses
sourceUrl: https://cses.fi/problemset/task/3228
difficulty: medium
patterns: [interactive, bit-manipulation, binary-search, encoding]
relatedLessons: [a13-powers-of-two, a13-set-bit, a13-and-or-xor, a3-binary-search, a14-deriving-optimization]
companies: []
timeToSolve: 25
---

## 1. Problem restatement

The judge hides a **permutation** a_1, …, a_n: a row in which each of the numbers 1, 2, …, n appears exactly once. Your program has to find it.

A question is a string of n characters, each `0` or `1`. Think of it as a label on every *value*: the value v gets the label b_v. The judge goes through the hidden row and answers with the label of each number it finds there: first the label of a_1, then the label of a_2, and so on.

This is an **interactive** problem: the program first reads n, then prints a question, reads the answer, prints the next question, and so on.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `? b_1b_2…b_n` | "Value 1 has label b_1, value 2 has label b_2, …" | the string of the labels of a_1, a_2, …, a_n |
| `! a_1 a_2 … a_n` | "This is the permutation." | nothing; your program must end |

**Example 1** (the conversation from the CSES statement, a = [1, 3, 2])

```text
program      judge
             3
? 100        100       value 1 is marked: it is at position 1
? 010        001       value 2 is marked: it is at position 3
? 001        010       value 3 is marked: it is at position 2
! 1 3 2
```

**Example 2** (an extra example, a = [3, 1, 5, 2, 4])

- The question `? 11100` marks the values 1, 2 and 3.
- The hidden row is 3, 1, 5, 2, 4. Their labels are 1, 1, 0, 1, 0, so the answer is `11010`.
- It says that positions 1, 2 and 4 hold the values 1, 2 and 3 in some order.

**What the problem statement guarantees and requires**

- 1 ≤ n ≤ 1000.
- At most 10 questions. The report is not a question.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends after its report. Time limit: 1 second.

## 2. Practice first: try it before reading on

Stop here if you have not solved this yet. The final program is one short loop. Finding what to ask is the whole problem.

**How to practise**

1. Set a timer for 25 minutes and talk out loud.
2. Do Example 2 by hand: which string would you send next, after `11010`?
3. Take n = 4 and try to find any hidden row with two questions.
4. For n = 1000 you have ten answers. Write down what you know about *one* position after ten answers. How many different things can that be?
5. Write the program and test n = 1, 2, 512, 513 and 1000.

Open a hint only after four minutes without progress. After each hint, close it and try again.

> [!HINT] Hint 1: a small nudge
> An answer contains one character for every position. So each question tells you something about all n positions at the same time. Which labels make all of these characters useful?

> [!HINT] Hint 2: the kind of tool you need
> Over all questions, every value receives a row of labels, such as 0110. If no two values have the same row of labels, a position reveals its value by the row it answers. Think of numbers written with the digits 0 and 1.

> [!HINT] Hint 3: almost the whole plan
> Write v − 1 in binary. In question number k, label every value v with the k-th binary digit of v − 1. Then position p answers with the k-th binary digit of a_p − 1. Put its digits together and add 1. For n = 1000, ten digits are enough.

**Check yourself before revealing the walkthrough**

- [ ] I can say in one sentence what the i-th character of an answer means
- [ ] My program never asks more than 10 questions
- [ ] It asks no question for n = 1
- [ ] It works when n is a power of two, such as 2, 4 and 512
- [ ] I can say why 9 questions are not enough for n = 1000

## 3. Interview script: understand the problem (≈3 min)

**Me:** I send a string of zeros and ones, one per value, and the judge rearranges it by the hidden permutation. Let me make sure about the direction. Is the i-th character of the answer b at position a_i?

**Interviewer:** Yes, b_{a_i}.

**Me:** So I label values, and I get back the labels by position. For a = [3, 1, 5, 2, 4], if I mark only value 3, the string is 00100. The row holds value 3 at position 1, so the answer is 10000.

**Interviewer:** Right. People often mix these two up.

**Me:** Then marking one value finds its position. That takes n − 1 questions, but I have ten. So a question must be useful for all values at once.

**Interviewer:** How much can ten questions tell you?

**Me:** One position gives me ten characters, so 2 to the 10, which is 1024 different rows. There are at most 1000 values. It's enough, but with almost no room.

**Interviewer:** Good. And can you choose the next question after seeing an answer?

**Me:** Yes, the problem is interactive. I'm not sure yet whether I need that. We'll see.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 1000 | 1000 is a little below 2^10 = 1024. |
| At most 10 questions | The real limit. Each question must split all values into halves, not pick out a few. |
| Only the characters 0 and 1 | One question gives one binary digit per position. |
| Each of 1..n appears once | No value is missing, so the values 1..n are all possible, and nothing else is. |
| Flush after each line | Print, flush, then read. |
| 1 second | At most 10 strings of 1000 characters. Time is not the issue. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Character i of the answer is b_{a_i} | I read the answer by position and learn about the value there. |
| Later questions may depend on earlier answers | Allowed, but the recommended solution does not need it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The permutation is fixed before the first question | Then the characters collected for one position all belong to the same value. |

### Edge cases I will keep in mind

- n = 1: the answer is `! 1` without any question.
- n = 2: one question is enough.
- n = 512, a power of two: the digits of 512 itself would need a tenth digit, those of 511 do not.
- n = 513 and n = 1000: all ten questions are needed.
- The order 1, 2, …, n: the answer equals the question.

## 4. Think out loud: from first idea to best solution

> "I'll look at one position and ask what its answers tell me. Then I make sure that every position learns as much as possible from each question."

Every rung uses the same helper `ask(b)`: it prints the string, flushes, and returns the answer. In the Run panel you type the hidden row, for example `a = [3, 1, 5, 2, 4]`, and the panel plays the judge. The first two approaches are stopped there for a large n, because they ask too much.

### Approach 1: Mark one value at a time (too many questions)

#### What I say out loud

> "I mark a single value with a 1. The answer contains one 1, and it stands at the position of that value. After n minus 1 questions, one position is left, and it holds the last value."

#### Intuition

It is like calling out names in a room: "Is Anna here? Raise your hand." Everybody hears the question, but only one person's answer is interesting. All the others say "not me".

#### Algorithm

1. Assume at first that every position holds n.
2. For v = 1, 2, …, n − 1: send a string with a single 1 at place v. If the 1 of the answer is at position p, set a_p = v.
3. Report a.

#### Why it is correct

The answer has a 1 at position p exactly if b_{a_p} = 1, and only b_v is 1. So p is the position with a_p = v. After n − 1 questions, all values except n have been placed, and the position that never answered with a 1 keeps the value n.

#### Dry run

a = [3, 1, 5, 2, 4]. A position that is still unknown is written as 5, as in the program.

| v | Question | Answer | What I learn | a so far |
|---|---|---|---|---|
| 1 | `? 10000` | 01000 | value 1 is at position 2 | 5 1 5 5 5 |
| 2 | `? 01000` | 00010 | value 2 is at position 4 | 5 1 5 2 5 |
| 3 | `? 00100` | 10000 | value 3 is at position 1 | 3 1 5 2 5 |
| 4 | `? 00010` | 00001 | value 4 is at position 5 | 3 1 5 2 4 |

Position 3 never answered with 1, so it holds 5. Four questions.

#### Java code

```java title="Approach 1: mark one value at a time (breaks the limit for n > 11)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = oneByOne(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] oneByOne(int n) throws IOException {
        int[] a = new int[n + 1];
        Arrays.fill(a, n);                       // the position that never answers 1 holds n
        for (int v = 1; v < n; v++) {
            char[] b = new char[n + 1];
            Arrays.fill(b, '0');
            b[v] = '1';                          // only value v is marked
            int p = ask(b).indexOf('1') + 1;
            a[p] = v;
        }
        return a;
    }

    /** Sends b[1..n] to the judge and returns its answer, one character per position. */
    static String ask(char[] b) throws IOException {
        System.out.println("? " + new String(b, 1, b.length - 1));
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim();
    }
}
```

#### Time complexity

**O(n) questions**: exactly n − 1. That is within the limit up to n = 11, and it is 999 for n = 1000. Every question has n characters, so the running time is O(n²), about a million steps.

#### Space complexity

**O(n) auxiliary** for the strings and the result.

#### The bridge to the next approach

> "In each answer, n minus 1 characters say 'not me'. That's little information. Better: mark many values at once. I can't tell the marked values apart then, but a second round can. Think of a cinema seat: a row number and a seat number. With about 32 rows of 32 seats, I find the row of each value first and then its seat, and every question helps many positions."

### Approach 2: Find the block, then the place in the block (too many questions)

#### What I say out loud

> "I cut the values into blocks of about the square root of n. First I mark one block after the other: now every position knows its block. Then I mark the first value of all blocks, then the second value of all blocks, and so on: now every position knows its place inside the block."

#### Intuition

A value is described by two small numbers instead of one large one. With blocks of size 3:

```text
 value v        1  2  3  4  5
 block          0  0  0  1  1      (v - 1) / 3, rounded down
 place inside   0  1  2  0  1      (v - 1) % 3, the remainder
```

Notice that no two columns are equal. So block and place together determine the value. And one question about "place 0" is answered by the positions of *all* blocks at the same time. That is why the number of questions falls from n to about 2√n.

#### Algorithm

1. `size` = the square root of n, rounded up.
2. For every block except the last: mark all its values. Positions that answer 1 are in this block. The others are in the last one.
3. For every place inside a block except the last: mark all values with this place. Positions that answer 1 have this place.
4. a_p = block · size + place + 1.

#### Why it is correct

Each value lies in exactly one block, so a position answers 1 for at most one block question. If it never does, only the last block is left. The same is true for the places. The value follows from both numbers, because dividing v − 1 by `size` gives exactly one quotient and one remainder.

#### Dry run

a = [3, 1, 5, 2, 4], n = 5, so `size` = 3 and there are two blocks:

| Question | Marked values | Answer | What the positions learn |
|---|---|---|---|
| `? 11100` | block 0: 1, 2, 3 | 11010 | positions 1, 2, 4: block 0; positions 3, 5: block 1 |
| `? 10010` | place 0: 1, 4 | 01001 | positions 2 and 5: place 0 |
| `? 01001` | place 1: 2, 5 | 00110 | positions 3 and 4: place 1; position 1: place 2 |

| Position | 1 | 2 | 3 | 4 | 5 |
|---|---|---|---|---|---|
| Block | 0 | 0 | 1 | 0 | 1 |
| Place | 2 | 0 | 1 | 1 | 0 |
| Value = block · 3 + place + 1 | 3 | 1 | 5 | 2 | 4 |

Three questions instead of four.

#### Java code

```java title="Approach 2: block, then place in the block (breaks the limit for n > 36)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = blockAndOffset(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] blockAndOffset(int n) throws IOException {
        int size = 1;
        while (size * size < n) size++;          // the square root of n, rounded up
        int blocks = (n + size - 1) / size;
        int[] block = new int[n + 1];
        int[] offset = new int[n + 1];
        Arrays.fill(block, blocks - 1);          // no 1 in any answer: the last block
        Arrays.fill(offset, size - 1);           // no 1 in any answer: the last offset
        for (int t = 0; t < blocks - 1; t++) {
            char[] b = new char[n + 1];
            for (int v = 1; v <= n; v++) b[v] = (v - 1) / size == t ? '1' : '0';
            String answer = ask(b);
            for (int p = 1; p <= n; p++) if (answer.charAt(p - 1) == '1') block[p] = t;
        }
        for (int t = 0; t < size - 1; t++) {
            char[] b = new char[n + 1];
            for (int v = 1; v <= n; v++) b[v] = (v - 1) % size == t ? '1' : '0';
            String answer = ask(b);
            for (int p = 1; p <= n; p++) if (answer.charAt(p - 1) == '1') offset[p] = t;
        }
        int[] a = new int[n + 1];
        for (int p = 1; p <= n; p++) a[p] = block[p] * size + offset[p] + 1;
        return a;
    }

    /** Sends b[1..n] to the judge and returns its answer, one character per position. */
    static String ask(char[] b) throws IOException {
        System.out.println("? " + new String(b, 1, b.length - 1));
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim();
    }
}
```

#### Time complexity

**O(√n) questions**: the number of blocks minus 1, plus the block size minus 1. For n = 1000 that is 31 + 31 = 62. The limit of 10 is kept up to n = 36 (6 blocks of 6). Building the strings costs O(n√n) steps.

#### Space complexity

**O(n) auxiliary** for the two arrays and the strings.

#### The bridge to the next approach

> "Two rounds with 32 options each are better than one round with 1000 options. What about more rounds with fewer options? In the first question I mark only one block of 32, so most positions still answer 0. The most useful question is one where half of the values are marked. Then each position halves its possible values, whatever it answers. And one string can do that for all positions, because each string has room for a label on every value."

### Approach 3: Halve the ranges of all positions at once

#### What I say out loud

> "Every position keeps a range of possible values, at first 1 to n. I mark the upper half of the range. A 1 means upper half, a 0 means lower half. After one question there are two different ranges. In the next question I mark the upper half of both. The ranges don't overlap, so one string serves all of them."

#### Intuition

For one position, this is [[a3-binary-search|binary search]]: "is your value in the upper half?". The surprise is that all n searches share their questions.

```mermaid title="The ranges for n = 5; the marked part answers 1"
flowchart TD
    A["1–5"] -->|"0"| B["1–3"]
    A -->|"1"| C["4–5"]
    B -->|"0"| D["1–2"]
    B -->|"1"| E["3"]
    C -->|"0"| F["4"]
    C -->|"1"| G["5"]
    D -->|"0"| H["1"]
    D -->|"1"| I["2"]
```

Each level of the tree is one question. The second question marks 3 and 5: the upper halves of 1–3 and of 4–5. Follow one position: it answers 0, then 1, and it knows that its value is 3.

#### Algorithm

1. Every position p has a range `lo[p]..hi[p]`, and every value v has the range `from[v]..to[v]` in which it lies. All start as 1..n.
2. While the longest range has more than one value:
   1. For every value v, compute the middle of its range. Mark v if it is above the middle, and shorten its range to the half that contains it.
   2. Send the string. For every position, keep the upper half after a 1 and the lower half after a 0.
3. Report `lo`.

#### Why it is correct

**Invariant:** the range of position p always contains a_p, and it is equal to the range of the value a_p.

At the start all ranges are 1..n. Take a position p with the value v = a_p. Both have the same range, so both compute the same middle. The value is marked exactly if it is above the middle, and the position reads exactly this mark. So both choose the same half, and it contains v. When a range has one value left, it must be a_p.

The longest range has n values at first, and after each question at most half of them, rounded up. So the number of questions is ⌈log₂ n⌉.

#### Dry run

a = [3, 1, 5, 2, 4]:

| Question | Marked | Answer | Ranges of positions 1 to 5 afterwards |
|---|---|---|---|
| `? 00011` | above 3 in 1–5 | 00101 | 1–3, 1–3, 4–5, 1–3, 4–5 |
| `? 00101` | above 2 in 1–3, above 4 in 4–5 | 10100 | 3, 1–2, 5, 1–2, 4 |
| `? 01000` | above 1 in 1–2 | 00010 | 3, 1, 5, 2, 4 |

Three questions again, but for n = 1000 this method needs only 10.

#### Java code

```java title="Approach 3: halve the ranges of all positions at once"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = halveAllRanges(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] halveAllRanges(int n) throws IOException {
        int[] lo = new int[n + 1];               // the value at position p is in lo[p]..hi[p]
        int[] hi = new int[n + 1];
        int[] from = new int[n + 1];             // value v belongs to the range from[v]..to[v]
        int[] to = new int[n + 1];
        Arrays.fill(lo, 1);
        Arrays.fill(hi, n);
        Arrays.fill(from, 1);
        Arrays.fill(to, n);
        for (int longest = n; longest > 1; longest = (longest + 1) / 2) {
            char[] b = new char[n + 1];
            for (int v = 1; v <= n; v++) {       // mark the upper half of every range
                int mid = (from[v] + to[v]) / 2;
                b[v] = v > mid ? '1' : '0';
                if (v > mid) from[v] = mid + 1;
                else to[v] = mid;
            }
            String answer = ask(b);
            for (int p = 1; p <= n; p++) {       // each position keeps the half it reported
                int mid = (lo[p] + hi[p]) / 2;
                if (answer.charAt(p - 1) == '1') lo[p] = mid + 1;
                else hi[p] = mid;
            }
        }
        return lo;                               // every range has one value left
    }

    /** Sends b[1..n] to the judge and returns its answer, one character per position. */
    static String ask(char[] b) throws IOException {
        System.out.println("? " + new String(b, 1, b.length - 1));
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim();
    }
}
```

#### Time complexity

**O(log n) questions**, exactly ⌈log₂ n⌉: 10 for n = 1000. Each question takes O(n) steps, so the running time is O(n log n).

#### Space complexity

**O(n) auxiliary** for the four arrays.

#### The bridge to the next approach

> "This meets the limit. But look at which strings I send: 00011, 00101, 01000. The answers never changed them. The array for the values only computes its own path through the tree, without any answer. So the questions can be written down in advance: each value needs its own row of zeros and ones, and no two rows may be equal. The most familiar such row is the number itself in binary."

### Approach 4: Ask for the binary digits (recommended)

#### What I say out loud

> "I number the values from 0 and write them in binary. In question k, I label each value with its k-th binary digit. A position then answers with the k-th digit of its own value. After all questions I have every digit of every value. For n = 1000 the largest number is 999, which has ten digits."

#### Intuition

In binary, a number is a sum of different powers of two ([[a13-powers-of-two|Powers of Two]]). For example, 4 = 100 and 3 = 011, which means 0·4 + 1·2 + 1·1. One such 0 or 1 is called a **bit**.

Write v − 1 for n = 5 in columns, one row per bit:

```text
 value v          1  2  3  4  5
 v - 1            0  1  2  3  4
 --------------------------------
 bit 1            0  1  0  1  0     <- question 1 is this row: 01010
 bit 2            0  0  1  1  0     <- question 2: 00110
 bit 4            0  0  0  0  1     <- question 3: 00001
```

Read the table in two directions. A **row** is a question. A **column** is the name tag of a value. The judge shuffles the columns, but it shuffles all rows in the same way. So the tags stay whole, and position p collects exactly the column of a_p.

#### Algorithm

1. Start with a_p = 1 for every position.
2. For `bit` = 1, 2, 4, … as long as `bit < n`:
   1. Label every value v with 1 if the number v − 1 contains this bit, otherwise with 0.
   2. Send the string. For every position that answers 1, add `bit` to a_p.
3. Report a.

In the code, `(v - 1) & bit` keeps only this one bit of v − 1, and it is not 0 exactly if the bit is set ([[a13-set-bit|Set/Unset/Check Bit]]).

#### Why it is correct

- **Each answer is one digit.** Position p answers b_{a_p}, and that is the current bit of a_p − 1.
- **All digits are asked.** The largest number is n − 1. The loop goes through all powers of two that are at most n − 1. So no number has a bit that was not asked.
- **The sum is the value.** A number is the sum of its powers of two. So the sum of the bits that answered 1 is a_p − 1, and the 1 from the start makes it a_p.
- **At most 10 questions.** For n ≤ 1000, the powers below n are at most 1, 2, 4, …, 512. These are ten.

**The 25-second version to say to the interviewer:**

> "Every question gives each position one bit. So I let that bit be a binary digit of its value: in round k, value v is labelled with the k-th digit of v minus 1. The position answers with the digit of its own value. The numbers go up to 999, which is below 2 to the 10, so ten rounds give all digits."

#### Dry run

a = [3, 1, 5, 2, 4], a starts as 1 1 1 1 1:

| bit | Question | Answer | Positions that add it | a afterwards |
|---|---|---|---|---|
| 1 | `? 01010` | 00011 | 4 and 5 | 1 1 1 2 2 |
| 2 | `? 00110` | 10001 | 1 and 5 | 3 1 1 2 4 |
| 4 | `? 00001` | 00100 | 3 | 3 1 5 2 4 |

The next bit is 8, which is not below 5, so the program reports `! 3 1 5 2 4`. Position 5 answered 1, 1, 0: that is 1 + 2 = 3, and the value is 4.

#### Java code

```java title="Approach 4: ask for the binary digits (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        int n = Integer.parseInt(in.readLine().trim());
        int[] a = readBits(n);
        StringBuilder report = new StringBuilder("!");
        for (int i = 1; i <= n; i++) report.append(' ').append(a[i]);
        System.out.println(report);
        System.out.flush();
    }

    static int[] readBits(int n) throws IOException {
        int[] a = new int[n + 1];
        Arrays.fill(a, 1);                       // a[p] - 1 is built from its binary digits
        for (int bit = 1; bit < n; bit <<= 1) {
            char[] b = new char[n + 1];
            for (int v = 1; v <= n; v++) {
                b[v] = ((v - 1) & bit) != 0 ? '1' : '0';
            }
            String answer = ask(b);
            for (int p = 1; p <= n; p++) {
                if (answer.charAt(p - 1) == '1') a[p] += bit;
            }
        }
        return a;
    }

    /** Sends b[1..n] to the judge and returns its answer, one character per position. */
    static String ask(char[] b) throws IOException {
        System.out.println("? " + new String(b, 1, b.length - 1));
        System.out.flush();                      // without this the judge may never see the question
        return in.readLine().trim();
    }
}
```

#### Time complexity

**O(log n) questions**, exactly ⌈log₂ n⌉: 0 for n = 1, 9 for n = 512, and 10 for n = 513 to 1000. Every question has n characters, so the running time is O(n log n). For n = 1000 that is about 10,000 characters in each direction.

#### Space complexity

**O(n) auxiliary** for one string and one answer at a time. The array a is the output.

## 5. Comparison table

The cost that counts is the number of questions. Nothing depends on chance or on the hidden row, so the expected and the worst case are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. One value at a time | O(n) questions, O(n²) steps | the same: 999 questions for n = 1000 | O(n) |
| 2. Block and place | O(√n) questions, O(n√n) steps | the same: 62 questions | O(n) |
| 3. Halve all ranges | O(log n) questions, O(n log n) steps | the same: 10 questions | O(n) |
| 4. Binary digits | O(log n) questions, O(n log n) steps | the same: 10 questions | O(n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. One value at a time | Each answer can be read directly | Breaks the limit for n > 11 | When only a single value is wanted: one question |
| 2. Block and place | Shows the idea of describing a value by parts | Breaks the limit for n > 36 | When only few values may be marked per question |
| 3. Halve all ranges | Derived from binary search, step by step | Four arrays to keep in step | When you see binary search first and want a safe path |
| 4. Binary digits | One short loop; questions known in advance | Needs the step from "search" to "digits" | The answer to give |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the binary digits (Approach 4). It has the fewest questions, the shortest code, and an argument of two sentences.

**Is it optimal?** Yes, for every n. Suppose that a program asks q questions. Look at the labels that a value receives in these questions: a row of q characters. There are only 2^q different rows. If 2^q < n, two values u and w receive the same row. Now exchange u and w in the hidden permutation. Every answer stays the same, because the judge returns only labels. So the program gets the same conversation for both permutations, prints the same report, and is wrong for one of them. Therefore 2^q ≥ n, and q ≥ ⌈log₂ n⌉. For n = 1000 this gives 10.

The argument also covers programs that choose later questions from earlier answers: the answers do not change, so neither do the questions.

**When to stop:** here. The limit is met with the smallest possible number, and all other work is tiny.

## 7. Interview script: code it and test it

### What I say while coding

> "The helper sends the characters 1 to n and returns the answer. My arrays start at index 1 and the answer string at index 0, so position p is `charAt(p - 1)`."

> "The loop over the bits runs while bit is less than n. The largest number I label is n − 1, so a power of two that equals n is not needed."

> "For each value I test one bit of v − 1. The parentheses matter: in Java, `&` binds more weakly than `!=`, so I write `((v - 1) & bit) != 0`."

> "Every position that answers 1 adds this power of two. I start with 1 instead of 0, and that brings the numbers 0 to n − 1 back to 1 to n."

### Testing out loud

**Normal case, a = [3, 1, 5, 2, 4]:** the table in Approach 4: `01010`, `00110`, `00001`, and the report is `! 3 1 5 2 4`.

**The CSES example, a = [1, 3, 2]:** `? 010` is answered `001`, so position 3 becomes 2. `? 001` is answered `010`, so position 2 becomes 3. The report is `! 1 3 2` after two questions, one fewer than in the statement's conversation.

**n = 1:** `bit = 1` is not below 1, so there is no question, and the report is `! 1`.

**n = 2:** for [2, 1], `? 01` is answered `10`, so position 1 becomes 2. For [1, 2] the answer is `01`, and position 2 becomes 2. One question each.

**The order 1, 2, …, n:** the answers equal the questions, and position p collects the digits of p − 1.

**n = 512, 513 and 1000:** I'd run them with a counter. 512 needs 9 questions, because 511 = 111111111 has nine digits. 513 and 1000 need 10.

## 8. Time plan for the interview

This problem is short once the idea is there. Plan 20 to 25 minutes of a 45-minute interview for it.

| Phase | Time | What to get done |
|---|---|---|
| Understand question and answer | 4 min | One example with b_{a_i}; labels on values, answers by position |
| One value at a time | 2 min | 999 questions; what is wasted |
| Count the information | 3 min | Ten characters per position, 1024 rows, 1000 values |
| Find the labels | 5 min | Halving, then binary digits |
| Code | 5 min | The loop over the bits |
| Test | 4 min | n = 1, n = 2, the example, counts for 512 and 1000 |
| Discussion | the rest | Why 9 is impossible, more characters, wrong answers |

**Where the time should go:** the direction of the rearrangement. Work out one answer by hand before coding. Most wrong programs for this problem confuse the position of a value with the value at a position.

**If you are stuck:** forget the n positions and think about one of them. It gives you ten characters. What should they spell so that you can read off the value? That question nearly answers itself.

## 9. Interviewer challenges

### About the labels

#### Why do you label v − 1 and not v?

**What they are testing:** whether you checked the largest number against the number of digits.

**How to reason:** look for an n where the two differ.

**What I say:** "The numbers 0 to n − 1 fit into ⌈log₂ n⌉ digits for every n. The numbers 1 to n do not, if n is a power of two. For n = 4, the value 4 is 100 in binary and would need a third question."

**Nuance:** under this problem's limits both versions can work. With v itself the loop must run while `bit <= n`, and 1000 still has ten digits. What fails is mixing them: labels from v with the loop `bit < n` report 0 for the value 4 when n = 4.

### About the limit

#### Can you do it with 9 questions if you choose them cleverly, depending on the answers?

**What they are testing:** a lower bound that also covers adaptive programs.

**How to reason:** look for two permutations that the program cannot tell apart.

**What I say:** "No. In 9 questions a value gets one of 512 rows of labels. With more than 512 values, two values have the same row. If I exchange those two in the hidden permutation, every answer is the same, so the program prints the same report for two different permutations."

**Nuance:** counting whole answers does not show this. One answer has n characters, so nine answers can carry 9,000 bits, more than log₂(1000!) ≈ 8,530. The argument must look at a single position, or at two values with equal labels.

#### All your questions are fixed in advance. Is the interaction needed at all?

**What they are testing:** whether you notice the difference between adaptive and fixed questions.

**How to reason:** check whether any question uses an earlier answer.

**What I say:** "No question depends on an answer. I could send all ten strings at once and read the ten answers afterwards. The protocol still wants me to flush, and reading after each question is the safe order."

**Nuance:** compare with [[cses-hidden-permutation|Hidden Permutation]]. There the next comparison depends on the last answer. If all comparisons had to be fixed in advance, every pair would be needed: any two positions could hold neighbouring values such as 4 and 5, and only their direct comparison tells which one is larger.

#### Would any other set of labels work?

**What they are testing:** whether you understand what the binary digits are used for.

**How to reason:** state the one property that the proof needs.

**What I say:** "Yes. All that matters is that no two values get the same row of labels. Then I can store a table from row to value and look it up. Binary numbers are convenient, because the row *is* the number, and I need no table."

**Nuance:** the ranges of Approach 3 are also such a set of labels, which is why it needs the same number of questions.

## 10. Follow-up questions the interviewer might ask

**"The string may contain the digits 0 to 9."**
Write v − 1 in the decimal system and ask for one decimal digit per question. For n = 1000 that is 3 questions, in general ⌈log₁₀ n⌉. O(n) steps per question, O(n) space.

**"a does not have to be a permutation: values may repeat or be missing."**
Nothing changes. Each position still answers with the digits of its own value. The proof never used that all values are different. ⌈log₂ n⌉ questions, O(n) space.

**"One of the characters in the answers may be wrong."**
Ask three times and take the majority for every position: 30 questions, O(n log n) steps. Fewer are possible with an error-correcting code: label the values with rows that differ from each other in at least three places. Four additional digits are enough for ten digits (a Hamming code), so 14 questions.

**"Each question may contain at most 100 ones."**
For 1000 values, a question that marks only 100 of them is weaker, so more than ten are needed. Digits in base 10 are a simple solution: for each of the three decimal digits and each of its values 0 to 8, mark the values with this digit. That is 27 questions with exactly 100 ones each for n = 1000, and O(n) steps per question.

**"Find only the position of the value 1."**
One question: `100…0`. The position of the 1 in the answer is the result, O(n) steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Reading the answer by value.** The i-th character belongs to *position* i, and it is the label of the value there.
- **Looking for one position after the other.** Binary search for a single position takes 10 questions. Doing that for each of 1000 positions separately would take 10,000. The strings have room for all searches at once.
- **Estimating the limit with log₂(n!).** An answer has n characters, so counting whole answers suggests that about 9 questions could be enough. Only the view of a single position gives the right bound.

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Labels from v, but the loop runs while `bit < n`
> For n = 4 and a = [4, 2, 1, 3], the bit 4 is never asked, and the program reports `0 2 1 3`. For n = 3 and n = 5 it gives the right answer, so the mistake shows only when n is a power of two.

> [!MISTAKE] Storing the inverse permutation
> With `a[v] = p` in Approach 1, the program stores the position of each value. For [3, 1, 5, 2, 4] it reports `2 4 1 5 5`, which is not even a permutation, because the last value is never placed. The CSES example gives `1 3 3`.

- **`bit <= n` in the loop.** It costs one useless question whenever n is a power of two: for n = 2 it sends `? 01` and then `? 00`. The report is still right, and the limit of 10 is not broken for any n ≤ 1000.
- **Forgetting to add 1 at the end.** The numbers 0 to n − 1 are reported instead of 1 to n.
- **Sending index 0 of the array.** The string would have n + 1 characters. The helper sends the characters 1 to n only.
- **Not flushing.** The program and the judge wait for each other.

## 12. Pattern recognition

**The pattern:** one digit per question for everybody at once. Give each candidate a name tag of zeros and ones, and let question k ask for the k-th character of all tags.

**Signals in the problem statement:**

- One question is answered by all positions at the same time.
- The limit is the logarithm of n: 10 questions for 1000 values, since 2^10 = 1024.
- The answers have two possible values per position.

**Related problems in this list:**

- [[cses-hidden-permutation|Hidden Permutation]]: also a hidden permutation, but each question compares only two positions, so about n · log₂ n questions are needed.
- [[cses-hidden-integer|Hidden Integer]]: a single hidden number. Its last approach builds the number bit by bit, too.
- [[nc-number-of-1-bits|Number of 1 Bits]]: practice in testing single bits.
- [[cses-gray-code|Gray Code]]: another list in which every number has its own row of bits.

**Takeaway:** if one question reaches everybody, don't search for one person at a time. Ask everybody for the next digit of their own number.

## 13. 60-second revision card

**Key insight:** in question k, label each value with the k-th binary digit of v − 1. Every position answers with a digit of its own value.

**Invariant:** after the bits 1, 2, …, 2^k, the array holds 1 plus the lowest k + 1 bits of a_p − 1.

**Complexity:** ⌈log₂ n⌉ questions, at most 10, which is the minimum for every n. O(n log n) steps, O(n) space.

**Code skeleton:**

```java title="Permuted Binary Strings, compact version"
import java.util.Scanner;

public class Main {
    public static void main(String[] args) {
        Scanner in = new Scanner(System.in);
        int n = in.nextInt();
        int[] a = new int[n];                        // values minus 1
        for (int bit = 1; bit < n; bit <<= 1) {
            StringBuilder b = new StringBuilder("? ");
            for (int v = 0; v < n; v++) b.append((v & bit) != 0 ? '1' : '0');
            System.out.println(b);
            System.out.flush();
            String answer = in.next();
            for (int p = 0; p < n; p++) if (answer.charAt(p) == '1') a[p] += bit;
        }
        StringBuilder report = new StringBuilder("!");
        for (int v : a) report.append(' ').append(v + 1);
        System.out.println(report);
        System.out.flush();
    }
}
```

**Main traps:**

- Number the values from 0, and add 1 at the end.
- The i-th character of the answer belongs to position i.
- The loop runs while `bit < n`; n = 1 needs no question.
- Flush after every line.

**What to say in one breath:** "I label each value with one binary digit per question. The judge returns the digits by position, so after ten questions every position has spelled out its value. Nine are not enough, because two of the 1000 values would have the same labels and could be exchanged unnoticed."
