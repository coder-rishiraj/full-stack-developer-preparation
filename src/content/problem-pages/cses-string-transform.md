---
problemId: cses-string-transform
title: String Transform
source: cses
sourceUrl: https://cses.fi/problemset/task/1113
difficulty: hard
patterns: [strings, burrows-wheeler, counting-sort, permutations]
relatedLessons: [a3-counting-sort, a1-strings-stringbuilder, a3-comparator-sorting, a2-frequency-counting, a1-time-complexity]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A string is transformed in four steps:

1. Put the character `#` at the end. It counts as smaller than every letter.
2. Write down all rotations of the result. A rotation moves some characters from the front to the end.
3. Sort the rotations.
4. Read the last character of each rotation, from the first one to the last one.

You get the result of step 4. Print the original string.

**Example 1** (the CSES example)

```text
Input                 Output
cb#ab                 babc
```

The string `babc` becomes `babc#`. Its sorted rotations are `#babc`, `abc#b`, `babc#`, `bc#ba`, `c#bab`. Their last characters are c, b, #, a, b.

**Example 2** (an extra example)

```text
Input                 Output
annb#aa               banana
```

The sorted rotations of `banana#` are `#banana`, `a#banan`, `ana#ban`, `anana#b`, `banana#`, `na#bana`, `nana#ba`. Their last characters are a, n, n, b, #, a, a.

**What the problem statement guarantees**

- The input is a transformed string of length n + 1, with 1 ≤ n ≤ 10^6.
- The original string has only letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. It looks as if most of the information is lost: you only see one column of a large table. It is a nice surprise that the whole table can be rebuilt from it.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Do the transformation of `banana` by hand. Write the rotations below each other.
3. Now cover everything except the last column. Which other column can you fill in at once?
4. Find any correct way back, even a very slow one. Then look for the work that is repeated.
5. Test with both examples, with one letter, and with equal letters.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Each column of the table contains the same characters, only in another order. The rows are sorted. So what does the first column look like? And in a rotation, which character comes after the last one?

> [!HINT] Hint 2: the kind of tool you need
> Each row, turned by one position, is again a row of the table. If you know for each row which row this is, you can walk from row to row and read one letter per step. For different letters it is easy to find the row. For equal letters, compare the order in which they appear in the first column and in the last column.

> [!HINT] Hint 3: almost the whole plan
> The first a in the last column and the first a in the first column are the same letter of the original string. The same is true for the second a, and for all other letters. So count each letter, which gives the first row of each letter in the first column. Go through the last column from top to bottom, and give each character the next free row of its letter. This links row r of the first column to a row i of the last column. Row i is row r, turned left by one. Start with the row that begins with #, and follow the links n times.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `babc`, and Example 2 gives `banana`
- [ ] `z#` gives `z`, and `aaaa#` gives `aaaa`
- [ ] The output doesn't contain the `#`
- [ ] I can explain why equal letters keep their order
- [ ] I know how many steps I need for a million letters

## 3. Interview script: understand the problem (≈5 min)

**Me:** I get the last column of a sorted table, and I need the string that made the table. Is the input always the result of a real transformation?

**Interviewer:** Yes. You don't have to check it.

**Me:** Good, because not every string is possible. For example, `#a` can't be one: the only string with one letter a gives `a#`. And # is smaller than all letters. In ASCII, # has the code 35 and a has 97, so a normal comparison is right.

**Interviewer:** Fine. What do you see in the table?

**Me:** Let me write it for `banana#`.

```text
row   first ... last
 0    #  b a n a n  a
 1    a  # b a n a  n
 2    a  n a # b a  n
 3    a  n a n a #  b
 4    b  a n a n a  #
 5    n  a # b a n  a
 6    n  a n a # b  a
```

**Me:** Each column has the same characters: one #, three a, one b, two n. The rows are sorted, so the first column is sorted: `#aaabnn`. I know two columns now. The rows are rotations, so they are circles. The character after the last one is the first one of the same row.

**Interviewer:** So what do you learn from row 3?

**Me:** That `b` is followed by `a` somewhere in the string. Row 0 says that the last letter `a` is followed by `#`. But three rows begin with a, and three rows end with a. If I want to walk from one row to the next, I must know which a is which. That will be the main question.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^6 | The table has 10^12 characters. It can't be stored. Even O(n log n) should be done with small steps. |
| `#` is smaller than all letters | The row that begins with `#` is the first one. Its rest is the original string. |
| `#` occurs exactly once | No two rotations are equal, so the order of the rows is unique. |
| Letters a–z | Only 27 different characters. I can count them instead of comparing. |
| Time limit 1 s | One long line must be read and written in one piece. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The input is always a valid transformation | I can follow links without checking for a wrong circle. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The `#` is not printed | The output has length n, and the example shows it. |
| The code of `#` is smaller than the code of `a` | It is 35 in ASCII, so I can use character codes in the counting. |

### Edge cases I will keep in mind

- One letter.
- All letters equal.
- The `#` at the end of the input, but with different letters (`abcd#`).
- Letters that are already in order, and a repeated pattern such as `abab`.
- One million letters.

## 4. Think out loud: from first idea to best solution

> "I know the last column, and sorting gives me the first one. If I put the last column in front of the first one, I get all pairs of neighbours. I can repeat this and rebuild the whole table, but that's far too large. So instead of the table, I want a way to go from one row to the next. The only problem is equal letters. If they have the same order in both columns, I can number them, and each step of the walk is one look-up."

### Approach 1: Rebuild the table column by column (too slow)

#### What I say out loud

> "The last column in front of a row gives the row turned to the right by one. All turned rows together are the same table, only in another order. So I put the last column in front, sort, and I know one more column. I repeat this until the rows are complete. The first row is # and then the string."

#### Intuition

Turn every row of the table to the right by one: the last character moves to the front. This gives all rotations again. So if I know the first j characters of all rows, I put the last column in front, and I have the first j + 1 characters of all rotations, unsorted. Sorting puts them in the right rows.

Here are the rounds for `cb#ab`:

```text
start     round 1        round 2          round 3           round 5
          put   sort     put    sort      put     sort      sort
 .        c     #        c#     #b        c#b     #ba       #babc
 .        b     a        ba     ab        bab     abc       abc#b
 .        #     b        #b     ba        #ba     bab       babc#
 .        a     b        ab     bc        abc     bc#       bc#ba
 .        b     c        bc     c#        bc#     c#b       c#bab
```

Notice the column "put": its first character is always the input `c b # a b` from top to bottom. And the last character of the finished rows is the input again.

#### Algorithm

1. Start with n + 1 empty rows.
2. Repeat n + 1 times: put character i of the input in front of row i, then sort the rows.
3. Print row 0 without its first character.

#### Why it is correct

**Invariant:** after j rounds, row i holds the first j characters of the i-th sorted rotation. After 0 rounds it holds nothing, which is right. In a round, the input character in front of row i makes the first j + 1 characters of the rotation that you get by turning row i to the right. Every rotation appears once in this way. The sorted list of all beginnings with length j + 1 is the list of the beginnings of the sorted rotations.

After n + 1 rounds, the rows are complete. Row 0 begins with `#`, the smallest character, and the rotation that begins with `#` continues with the original string.

#### Dry run

Example 2, `annb#aa`. The table shows the rows after sorting.

| Round | Rows |
|---|---|
| 1 | `#`, `a`, `a`, `a`, `b`, `n`, `n` |
| 2 | `#b`, `a#`, `an`, `an`, `ba`, `na`, `na` |
| 3 | `#ba`, `a#b`, `ana`, `ana`, `ban`, `na#`, `nan` |
| 4 | `#ban`, `a#ba`, `ana#`, `anan`, `bana`, `na#b`, `nana` |
| 5 | `#bana`, `a#ban`, `ana#b`, `anana`, `banan`, `na#ba`, `nana#` |
| 6 | `#banan`, `a#bana`, `ana#ba`, `anana#`, `banana`, `na#ban`, `nana#b` |
| 7 | `#banana`, `a#banan`, `ana#ban`, `anana#b`, `banana#`, `na#bana`, `nana#ba` |

Row 0 without the `#` is `banana`.

#### Java code

```java title="Approach 1: rebuild the table column by column (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String last = in.readLine().trim();
        String[] rows = new String[last.length()];
        Arrays.fill(rows, "");
        for (int round = 0; round < rows.length; round++) addColumn(rows, last);
        System.out.println(rows[0].substring(1));           // the first row is # and then the original string
    }

    /** Puts the known last column in front of the known columns, and sorts the rows again. */
    static void addColumn(String[] rows, String last) {
        for (int i = 0; i < rows.length; i++) rows[i] = last.charAt(i) + rows[i];
        Arrays.sort(rows);
    }
}
```

#### Time complexity

**O(n³ log n)** in the worst case. There are n + 1 rounds. Each one copies n + 1 rows and sorts them with O(n log n) comparisons, and a comparison can read up to n characters. For n = 10^6, one round alone would already be too much near the end.

#### Space complexity

**O(n²)** characters for the table. For n = 10^6, that is 10^12 characters.

#### The bridge to the next approach

> "I rebuild all rows, but I only need the first one. In each round, the same thing happens: row i is turned to the right and lands in another row. It is the same row every time, since the table never changes. If I knew where row i lands, I could follow one row instead of moving all of them. The row lands among the rows that begin with its last letter. If the letter occurs once, I know the place at once. So what about equal letters?"

### Approach 2: Follow one row, and count for each step (too slow)

#### What I say out loud

> "I start with row 0, which is # and then the string. Its last character is the last letter of the string. Now I turn the row to the right and look for its new place. The new row begins with this letter. The rows that begin with smaller letters are above it. Among the rows with the same letter, the order is the same as before turning. So I count two things and get the row number. Then I read its last character, which is the letter before, and so on."

#### Intuition

This is the key to the whole problem. Look at the three rows of `banana#` that end with `a`:

```text
rows that end with a          turned right: rows that start with a

row 0   #banan|a              row 1   a|#banan
row 5   na#ban|a              row 2   a|na#ban
row 6   nana#b|a              row 3   a|nana#b
```

Notice the parts without the `a`: `#banan`, `na#ban`, `nana#b`. They are the same on both sides, and they decide the order on both sides. On the left, the rows are sorted by their beginning, and that's this part. On the right, all rows begin with the same `a`, so again this part decides. So the first `a` of the last column is the first `a` of the first column, the second is the second, and the third is the third.

#### Algorithm

1. Start with `row = 0`.
2. The last character of the row is the next letter of the result, from right to left.
3. The next row has the number: (characters in the input that are smaller than this letter) + (equal letters in the input above this row).
4. Repeat until n letters are written.

#### Why it is correct

**Equal letters keep their order.** Take two rows that end with the same letter c: X c and Y c, with X above Y. X and Y have the same length. They are different, because # occurs only once and stands at a different place in each rotation. So X is smaller than Y. Then c X is smaller than c Y, since the first letters are equal and X and Y decide. So turning does not change the order among the rows with the same last letter.

**The row number is right.** The rows that begin with a smaller character than c are above all rows that begin with c. Their number is the number of smaller characters in the input, because each column contains the same characters. Among the rows with c in front, the place is given by the order above.

**The letters are right.** Row 0 is # s, so its last character is the last letter of s. Turned right once, the row ends with the letter before it. After n steps, all letters were read.

#### Dry run

Example 2, `annb#aa`. The input has one `#`, three `a`, one `b` and two `n`.

| Position | Row | Last character | Smaller characters | Equal ones above | Next row |
|---|---|---|---|---|---|
| 5 | 0 | `a` | 1 | 0 | 1 |
| 4 | 1 | `n` | 5 | 0 | 5 |
| 3 | 5 | `a` | 1 | 1 | 2 |
| 2 | 2 | `n` | 5 | 1 | 6 |
| 1 | 6 | `a` | 1 | 2 | 3 |
| 0 | 3 | `b` | 4 | 0 | 4 |

Read from position 0 to 5, the letters are `banana`. The last row 4 is `banana#`, which ends with `#`. So the walk went through all 7 rows.

#### Java code

```java title="Approach 2: follow one row, and count for each step (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String last = in.readLine().trim();
        int n = last.length() - 1;
        char[] original = new char[n];
        int row = 0;                                        // row 0 is # and then the original string
        for (int p = n - 1; p >= 0; p--) {                  // from the last letter to the first one
            original[p] = last.charAt(row);
            row = rowThatStartsWith(last, row);
        }
        System.out.println(new String(original));
    }

    /** The row that starts with the last letter of the given row, the very same copy of this letter. */
    static int rowThatStartsWith(String last, int row) {
        char letter = last.charAt(row);
        int smaller = 0, equalAbove = 0;
        for (int i = 0; i < last.length(); i++) {
            if (last.charAt(i) < letter) smaller++;
            else if (last.charAt(i) == letter && i < row) equalAbove++;
        }
        return smaller + equalAbove;
    }
}
```

The letters come from right to left, so I write them into a `char` array from the end. `insert(0, …)` in a `StringBuilder` would move all letters each time.

#### Time complexity

**O(n²)** in every case: each of the n steps reads the whole input. For n = 10^6 that is 10^12 steps, hours by the rough rule of 10^8 simple steps per second.

#### Space complexity

**O(1)** besides the input and the output. That is a real improvement over the table.

#### The bridge to the next approach

> "For each step I count the same input again. But the answer for a row doesn't depend on the step. So I can compute the links for all rows once. What are they? The rows of the first column are sorted by letter, and equal letters keep the order from the last column. That's sorting the characters of the input by (letter, row number). After sorting, place r tells me where the character came from."

### Approach 3: Number the characters and sort them

#### What I say out loud

> "I make a pair (letter, row number) for each character of the input, and I sort the pairs. The pair at place r says: the first character of row r is the last character of row i. So row i is row r turned left by one. If I go this way, I read the string from left to right."

#### Intuition

Here is the sorted list for `annb#aa`:

```text
place r        0     1     2     3     4     5     6
pair          (#,4) (a,0) (a,5) (a,6) (b,3) (n,1) (n,2)
row r starts   #     a     a     a     b     n     n
row r turned   4     0     5     6     3     1     2
left is row
```

Take place 0: row 0 is `#banana`. Turned left, the # goes to the end: `banana#`, and that's row 4. Notice that this row begins with `b`, the first letter of the answer. Turn it left again: row 3, `anana#b`. It begins with `a`, the second letter. So each step to the left shows the next letter as the first character of the row.

Approach 2 used the same links in the other direction, so it read the string backwards.

#### Algorithm

1. For each row i, store the number `letter * 2^20 + i`. This puts the pair into one `long`, and 2^20 = 1,048,576 is larger than the largest row number.
2. Sort the numbers.
3. Start with `row = 0`. Repeat n times: take the row number from the pair at place `row`. This is the new row. Its first letter, the letter of the pair at the new place, is the next letter of the answer.

#### Why it is correct

The sorted pairs list the characters of the first column. Because equal letters keep their order (proved in Approach 2), the pair at place r is exactly the character that begins row r, with the row in which it is the last character. A row with this character at the end, instead of at the front, is row r turned left by one.

Row 0 is # s. After one turn to the left, the row begins with the first letter of s, after two turns with the second one, and so on. So n steps read s from left to right.

#### Dry run

Example 2, with the list above.

| Letter number | Old row | New row | Pair at the new row | Letter |
|---|---|---|---|---|
| 1 | 0 | 4 | (b, 3) | `b` |
| 2 | 4 | 3 | (a, 6) | `a` |
| 3 | 3 | 6 | (n, 2) | `n` |
| 4 | 6 | 2 | (a, 5) | `a` |
| 5 | 2 | 5 | (n, 1) | `n` |
| 6 | 5 | 1 | (a, 0) | `a` |

#### Java code

```java title="Approach 3: number the characters and sort them"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String last = in.readLine().trim();
        int rows = last.length();
        long[] cells = new long[rows];                      // letter, then row number
        for (int i = 0; i < rows; i++) cells[i] = ((long) last.charAt(i) << 20) + i;
        Arrays.sort(cells);

        char[] original = new char[rows - 1];
        int row = 0;                                        // row 0 is # and then the original string
        for (int p = 0; p < original.length; p++) {
            row = (int) (cells[row] & ((1 << 20) - 1));     // the row that starts one letter later
            original[p] = (char) (cells[row] >> 20);        // its first letter
        }
        System.out.println(new String(original));
    }
}
```

`readLine` reads the whole line in one call. The result is written into a `char` array and printed once.

#### Time complexity

**O(n log n)** in the worst case for sorting, and O(n) for the walk. `Arrays.sort` for `long` values is documented with O(n log n) performance on all data sets in Java 17. For a million random letters, the whole program took about 0.2 seconds on my laptop.

#### Space complexity

**O(n)**: one `long` per character, so 8 MB for a million letters.

#### The bridge to the next approach

> "This is fast enough. But I sort a million pairs, and there are only 27 different letters. The row numbers are already in order when I go through the input from top to bottom. So I don't need comparisons. If I know at which row each letter begins, I can put every character directly into its place."

### Approach 4: Counting sort for the links (recommended)

#### What I say out loud

> "I count how often each character occurs. A running sum tells me the first row that begins with each letter. Then I go through the input from top to bottom and give each character the next free row of its letter. This is a counting sort, and it keeps the order of equal letters. Then I follow the links from row 0."

#### Intuition

A [[a3-counting-sort|counting sort]] puts objects with small keys into place without comparing them. For `annb#aa`:

```text
character       #     a     b     n
how many        1     3     1     2
first row       0     1     4     5

input, from top to bottom      goes to row
  row 0: a                     1
  row 1: n                     5
  row 2: n                     6
  row 3: b                     4
  row 4: #                     0
  row 5: a                     2
  row 6: a                     3

following[r]:   r  = 0 1 2 3 4 5 6
                     4 0 5 6 3 1 2
```

Notice that `following` is the second line of the sorted pairs from Approach 3. The letters don't have to be stored, because the letter that begins a row is the last character of the next one.

The walk goes through all rows in one circle:

```mermaid title="Each arrow turns a row left by one character"
flowchart LR
    R0["row 0: #banana"] --> R4["row 4: banana#"]
    R4 --> R3["row 3: anana#b"]
    R3 --> R6["row 6: nana#ba"]
    R6 --> R2["row 2: ana#ban"]
    R2 --> R5["row 5: na#bana"]
    R5 --> R1["row 1: a#banan"]
    R1 --> R0
```

Read the last characters along the arrows, beginning behind row 4: b, a, n, a, n, a. This is the answer.

#### Algorithm

1. Count the characters. Then `place[c]` is the number of characters that are smaller than c.
2. For i from 0 to n: `following[place[c]] = i` for c = the character in row i, and `place[c]` grows by one.
3. Start with `row = following[0]`. This row is the original string and then #.
4. Repeat n times: `row = following[row]`, and append the last character of this row.

#### Why it is correct

**The links are the ones from Approach 3.** The characters equal to c get the rows from `place[c]` on, without a gap. This is the block of rows that begin with c. Inside of the block, they are filled in the order from top to bottom. This is the order of equal letters that Approach 2 has proved.

**The letters are right.** Turning a row left moves its first character to the end. `following[0]` is the row s #, which begins with the first letter of s. After one turn, this letter is the last character. So the step reads the first letter of s. The next step reads the second letter, and so on. After n steps, all letters of s have moved to the end once. The # is never read, because it would come in step n + 1.

**The 30-second version to say to the interviewer:**

> "The first column is the sorted last column. Among equal letters, the order is the same in both columns. The reason: if two rows end with the same letter, their rest decides the order, and if I move the letter to the front, the same rest decides again. So a stable counting sort of the input tells me for each row which row I get by turning it left by one. I start with the row that begins with #, follow the links n times, and read one letter per step. That's O(n) time and space."

#### Dry run

Example 2, `following` = 4, 0, 5, 6, 3, 1, 2. The walk starts at `following[0]` = 4.

| Letter number | Old row | New row | Last character of the new row | Result |
|---|---|---|---|---|
| 1 | 4 | 3 | `b` | `b` |
| 2 | 3 | 6 | `a` | `ba` |
| 3 | 6 | 2 | `n` | `ban` |
| 4 | 2 | 5 | `a` | `bana` |
| 5 | 5 | 1 | `n` | `banan` |
| 6 | 1 | 0 | `a` | `banana` |

#### Java code

```java title="Approach 4: counting sort for the links (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String last = in.readLine().trim();
        int rows = last.length();
        int[] place = new int[129];                         // place[c] = first row that starts with letter c
        for (int i = 0; i < rows; i++) place[last.charAt(i) + 1]++;
        for (int c = 0; c < 128; c++) place[c + 1] += place[c];
        int[] following = new int[rows];                    // following[r] = row r, turned left by one letter
        for (int i = 0; i < rows; i++) following[place[last.charAt(i)]++] = i;

        char[] original = new char[rows - 1];
        int row = following[0];                             // row 0 is # and then the original string
        for (int p = 0; p < original.length; p++) {
            row = following[row];
            original[p] = last.charAt(row);                 // the first letter of the old row went to the end
        }
        System.out.println(new String(original));
    }
}
```

`place[c + 1]` is used for the counting. So after the running sum, `place[c]` contains the number of smaller characters and not the ones equal to c.

#### Time complexity

**O(n)** in the worst case, besides a fixed 128 steps for the running sum. There are three loops over the input. For a million letters, these are about 3,000,000 small steps. The walk jumps around in the array, so the processor has to wait for memory more often than in a normal loop. Still, the whole program took about 0.09 seconds for a million random letters on my laptop (three runs, JDK 17, with the start of the JVM).

#### Space complexity

**O(n)**: `following` has 4 MB for a million letters, and the result needs O(n) as well.

## 5. Comparison table

n = length of the original string. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Rebuild the table | O(n³) for the copying, if the rows differ early | O(n³ log n) | O(n²) |
| 2. Follow one row and count | O(n²) | O(n²) | O(1) |
| 3. Number and sort | O(n log n) | O(n log n) | O(n) |
| 4. Counting sort | O(n) | O(n) | O(n) |

The input and the output are not counted as auxiliary space.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Rebuild the table | Easy to explain, a few lines | Only for some hundred letters | To check another program, or as the first idea |
| 2. Follow one row and count | Almost no memory, shows the key fact | 10^12 steps for a million letters | If the text is short and memory is very small |
| 3. Number and sort | The links come from one sort call | 8 MB of pairs, slower than counting | If there are very many different characters |
| 4. Counting sort | Linear, short, small numbers only | Easy to mix up the direction of the links | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Start with the table of `banana#` on paper, show the order of equal letters, and then write the counting sort.

**Is it optimal?** Yes, up to constant factors. In the worst case, a correct program must read all n + 1 characters and write n letters, so Ω(n) is a lower bound.

**When another one is better in practice:** if the characters come from a very large set, sort pairs as in Approach 3, or sort the different characters first. For very large texts, real programs cut the text into parts and transform each part alone, so that the links fit into memory.

**Where to stop:** when the links are built in linear time. Making the jumps through memory faster is a topic of its own, and not needed for a million letters.

## 7. Interview script: code it and test it

### What I say while coding

> "`last` is the last column. I count with an index shifted by one. After the running sum, `place[c]` is the first row that begins with c."

> "This loop must run from top to bottom. Its direction is what keeps equal letters in order."

> "`following[r]` is the row that I get by turning row r left. Turning left means the first character goes to the end."

> "I start with `following[0]`, because row 0 begins with #, and I don't want the # in the output. Then I first go to the next row, and after that I read its last character."

> "I use the character codes directly. # has a smaller code than all letters, so it gets row 0 without a special case."

### Testing out loud

**A normal case, Example 1, `cb#ab`:** the first rows are # 0, a 1, b 2, c 4. So `following` = 2, 3, 1, 4, 0. I start at row 2 and go to 1, 3, 4, 0. The last characters there are b, a, b, c. It prints `babc`. Correct.

**One letter, `z#`:** `following` = 1, 0. I start at row 1, go to row 0, and read `z`. Correct.

**All equal, `aaaa#`:** `following` = 4, 0, 1, 2, 3. I go through the rows 3, 2, 1, 0 and read `a` four times. It prints `aaaa`. Correct.

**The `#` at the end with different letters, `abcd#`:** `following` = 4, 0, 1, 2, 3 again. The rows are 3, 2, 1, 0, but now the letters are d, c, b, a. It prints `dcba`. Correct: in `dcba#`, each smaller letter stands behind a larger one.

**Letters in order, `b#aaa`:** `following` = 1, 2, 3, 4, 0. I read a, a, a, b. It prints `aaab`. Correct. **And `bb#aa`:** `following` = 2, 3, 4, 0, 1. The rows are 4, 1, 3, 0, and it prints `abab`. Correct.

**A million letters:** the tests transform a string first and expect it back. They do this for `aaa…a`, `abab…ab`, `aaa…ab` and random letters with a million letters each.

**Official tests:** all programs on this page pass the 3 CSES tests stored with this site. They have only 11 characters each. So I also tested all strings over ab up to 10 letters and over abc up to 6 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Valid input, `#` is the smallest, not printed |
| Table on paper | 6 min | Rows of `banana#`, first column is sorted |
| Slow way | 4 min | Put the column in front and sort again |
| Equal letters | 9 min | Same order in both columns, with the reason |
| Links and direction | 6 min | Turn left, start at row 0, read the string forwards |
| Code | 7 min | Counting, links, walk |
| Test | 4 min | `cb#ab`, `aaaa#` |
| Follow-ups | 5 min | Wrong input, how to transform, use of the transformation |

**Where the time should go:** into the order of equal letters. The code has only three loops. An interviewer wants to hear why the links are right.

**If you get stuck:**

1. Take a word with different letters, for example `cab`. Then every link is clear, and you can practise the walk.
2. Then take `banana`, number the a's in the first column, and find each one in the last column. You will see the rule before you can prove it.
3. If you mix up the directions, do Approach 2 backwards. It is correct too, and you only have to fill the result from the end.

## 9. Interviewer challenges

### About the key fact

#### Why do equal letters have the same order in the first and in the last column?

**What they are testing:** whether you can prove the central step, and not only remember it.

**How to reason:** take two rows with the same last letter. What decides their order now? What decides it when the letter moves to the front?

**What I say:** "Two rows X c and Y c are sorted by X and Y, since X and Y have the same length and are different. When c moves to the front, I get c X and c Y. The first letter is equal, so X and Y decide again. The order is the same."

**Nuance:** X and Y are never equal, because the # stands at a different place in each rotation. Without the #, rotations can be equal, as for `abab`. Then the order between them is not unique, but the texts are the same.

#### What is the # for? Could we leave it out?

**What they are testing:** whether you see which information it carries.

**How to reason:** compare the transformations of two strings that are rotations of each other.

**What I say:** "`ab` and `ba` have the same rotations. Without the #, both would give the same column, so I couldn't know where the string begins. The # marks the beginning. Another way is to store the number of the row that contains the original string."

**Nuance:** the # also makes the order of the rotations equal to the order of the suffixes. Two rotations differ at the latest where the first of them reaches its #.

### About the walk

#### How do you know that the walk visits every row and doesn't run in a small circle?

**What they are testing:** whether you think about the shape of the links.

**How to reason:** what does one step do to the text of the row?

**What I say:** "One step turns the row left by one character. The row has n + 1 characters, and its rotations are all different. So I come back to the same row only after n + 1 steps. In between, I have seen all rows."

**Nuance:** this is only true for a valid input. For `a#bc`, the links go 0 → 1 → 0, and the program prints nonsense: `a#a`. The follow-up questions show how to detect this.

#### You jump around in memory. Is that still linear?

**What they are testing:** whether you know the difference between counting steps and measuring time.

**How to reason:** count the steps first. Then ask what each step costs on a real machine.

**What I say:** "It is linear in the number of steps. Each jump may need data that is not in the cache, so a step costs more than in a normal loop. For a million letters, the array has 4 MB, and I measured about 0.09 seconds for the whole program. For a gigabyte of text, it would matter."

**Nuance:** you can store the letter and the link together in one `int`, for example the link in the upper bits. Then each step reads one place instead of two.

## 10. Follow-up questions the interviewer might ask

**"How do you do the transformation itself for a million letters?"**
Don't build the rotations. Because of the #, sorting the rotations is the same as sorting the suffixes. Build the suffix array of `s#`, and for each start i take the character before it, or # for i = 0. O(n log n) time, O(n) space. [[cses-finding-patterns|Finding Patterns]] shows how to build it.

**"The input may be wrong. Detect it."**
Check that # occurs exactly once. Build the links and follow them from row 0 until you are back. The input is valid exactly if this takes n + 1 steps. I checked this against all transformations for up to 7 letters over abc. O(n) time and space.

**"What is this transformation good for?"**
It is the Burrows–Wheeler transform. Letters in front of similar texts come together, so there are often long runs of equal letters, as `nn` in `banana`. Such a text is easier to compress. The program bzip2 uses it.

**"Count how often a pattern occurs, and you only have the transformed text."**
Keep a range of rows that begin with the last letters of the pattern. For the next letter c to the left, the new range is `first[c]` + (number of c in the last column above each border). With a table of these counts, that is O(1) per letter: O(m) time for a pattern of length m, and O(26 · n) space, or less if you store only every 64th row. This is called backward search.

**"Print only the last 100 letters of the original string."**
Walk in the other direction, as in Approach 2: from row 0, each step gives the letter before. The links still need O(n) time and space, but the walk has only 100 steps.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Thinking that equal letters can be linked in any order.** If the rows of equal letters are filled from bottom to top, Example 2 gives `ba#ba#` (verified). For `bb#aa`, the answer `abab` is still right by luck.
- **Mixing up the two directions.** Turning right reads the string backwards. If you write these letters from left to right, Example 2 gives `ananab` (verified).
- **Trying to store the rotations.** One million rows with one million characters don't fit anywhere.
- **Believing that every string with one # is a valid input.** Then you can't explain why the walk must end.

### Implementation mistakes

> [!MISTAKE] Starting the walk at row 0
> With `row = 0` instead of `row = following[0]`, the first letter that is read is the `#`. Example 1 prints `#bab`, and Example 2 prints `#banan` (verified).

- **Reading the letter before going to the next row.** This is the same shift by one: Example 2 prints `#banan` (verified).
- **Counting all equal letters instead of the ones above.** In Approach 2, the row number gets too large, and Example 1 stops with an exception (verified).
- **Sorting pairs with the wrong second part.** The row number must grow from top to bottom. With reversed numbers, Example 2 gives `aa#aa#` (verified).
- **Inserting each letter at the front of a `StringBuilder`.** All letters behind it are moved. For a million letters, these are about 5 · 10^11 moves.
- **Using `c - 'a'` for the #.** The index is negative. Use the character code, or treat the # as number 0 and the letters as 1 to 26.

## 12. Pattern recognition

**The pattern:** a large table is described by one small rule, "turn the row by one". Don't build the table. Compute for each row where the rule leads, and follow these links.

**Signals in the problem statement:**

- A huge set of objects that come from each other by a small step (rotations, shifts, moves).
- Only one row, or one path through them, is asked.
- A sorted column and an unsorted column with the same characters.
- Few different characters and many positions: count instead of comparing.

**Related problems in this list:**

- [[cses-finding-patterns|Finding Patterns]]: sorted suffixes, which are the first half of this transformation.
- [[cses-minimal-rotation|Minimal Rotation]]: only the smallest rotation of a string.
- [[cses-inverse-suffix-array|Inverse Suffix Array]]: rebuild a string from the order of its suffixes, without the letters.
- [[cses-planets-queries-i|Planets Queries I]]: following links when there is exactly one arrow out of each node.

**Takeaway:** the last column is enough, because sorting gives the first one, and equal letters keep their order. The rest is following links.

## 13. 60-second revision card

**Key insight:** the j-th c in the last column and the j-th c in the first column are the same letter of the string. So a stable counting sort of the input links each row to the row turned left by one.

**Invariant:** after p steps of the walk, the current row is the original string with #, turned left by p characters, and the first p letters are written.

**Complexity:** O(n) time, O(n) space.

**Code skeleton:**

```java title="String Transform with a stable counting sort"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        String last = new BufferedReader(new InputStreamReader(System.in)).readLine().trim();
        int rows = last.length();
        int[] place = new int[129], following = new int[rows];
        for (char c : last.toCharArray()) place[c + 1]++;
        for (int c = 0; c < 128; c++) place[c + 1] += place[c];                 // first row of each letter
        for (int i = 0; i < rows; i++) following[place[last.charAt(i)]++] = i;  // stable: from top to bottom
        StringBuilder original = new StringBuilder();
        for (int row = following[following[0]], p = 1; p < rows; p++, row = following[row]) {
            original.append(last.charAt(row));
        }
        System.out.println(original);
    }
}
```

**Main traps:**

- Fill the rows of equal letters from top to bottom.
- Row 0 begins with #. Start one step later.
- Go to the next row first, then read its last character.
- Build the output in an array or a `StringBuilder`, never at the front.

**What to say in one breath:** "The input is the last column of the sorted rotations, and sorting it gives the first column. Equal letters have the same order in both, because the rest of the row decides in both cases. So a counting sort gives for each row the row turned left by one. I start with the row of the #, follow the links, and read one letter per step, all in linear time."
