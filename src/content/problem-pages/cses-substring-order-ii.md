---
problemId: cses-substring-order-ii
title: Substring Order II
source: cses
sourceUrl: https://cses.fi/problemset/task/2109
difficulty: hard
patterns: [strings, suffix-array, binary-search, prefix-sums, suffix-automaton]
relatedLessons: [a12-prefix-matching, a3-binary-search, a2-prefix-suffix, a3-counting-sort, a12-trie, a1-strings-stringbuilder, a1-time-complexity]
companies: []
timeToSolve: 50
---

## 1. Problem restatement

You get a string of n letters and a number k. Imagine a list of all its substrings. A substring that occurs several times is in the list several times, once for each place. The list is sorted in dictionary order. Print the string at place k, counted from 1.

**Example 1** (the CSES example)

```text
Input                 Output
baabaa                ab
10
```

The list starts with `a`, `a`, `a`, `a`, `aa`, `aa`, `aab`, `aaba`, `aabaa`, `ab`. The tenth one is `ab`.

**Example 2** (an extra example)

```text
Input                 Output
abaab                 abaa
9
```

The whole list has 15 entries: `a`, `a`, `a`, `aa`, `aab`, `ab`, `ab`, `aba`, `abaa`, `abaab`, `b`, `b`, `ba`, `baa`, `baab`. The ninth one is `abaa`.

**What the problem statement guarantees**

- 1 ≤ n ≤ 10^5, and the string consists of the letters a–z.
- 1 ≤ k ≤ n(n+1)/2. This is the length of the list, so the answer always exists.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. For a string with 100,000 letters, the list has about five billion entries. You can't write it down, but you can still find one place in it.

**How to practise**

1. Set a timer for 50 minutes and talk out loud.
2. Write the direct solution. For which n does it still work?
3. Write the sorted list for `abaab` on paper. Mark all entries that start with `a`. How could you count them without writing them?
4. Then ask the same question for the second letter.
5. Test with both examples, with `aaaa`, with k = 1, and with the largest k.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look for a word in a paper dictionary. You don't read it from the start. You jump to the first letter, then to the second one. Here you know a number instead of a word. How many entries of the list start with `a`? If k is larger than this number, what does that tell you?

> [!HINT] Hint 2: the kind of tool you need
> Build the answer letter by letter. For each possible next letter you need the number of entries that start with "answer so far + this letter". An entry belongs to a place in the string. So look at the places where the answer so far occurs. In a sorted list of all suffixes, these places are neighbours.

> [!HINT] Hint 3: almost the whole plan
> Build the suffix array and prefix sums of the suffix lengths. Keep the range of suffixes that start with the answer so far, which has L letters. Go through the next letters in alphabetical order. The suffixes with the same next letter are a part of the range; find its end by binary search. This part stands for (sum of its suffix lengths) − (number of its suffixes) · L entries. If k is larger, subtract and go to the next letter. Otherwise take the letter. Now the number of suffixes in the part is the number of copies of the new answer. If k is at most this number, stop. If not, subtract it and go on.

**Check yourself before revealing the walkthrough**

- [ ] Example 1 gives `ab`, and Example 2 gives `abaa`
- [ ] For `aaaa`, k = 4 gives `a`, and k = 5 gives `aa`
- [ ] The largest k works for `abaab`: the answer is `baab`
- [ ] I know which variables need more than an `int`
- [ ] I can say how many steps my solution takes for 100,000 equal letters

## 3. Interview script: understand the problem (≈4 min)

**Me:** Let me check the list first. Every pair of a start and an end gives one entry. So equal substrings are repeated?

**Interviewer:** Yes. That's the important word in the statement: "not necessarily distinct".

**Me:** So for `aaaa`, the list is `a` four times, `aa` three times, `aaa` twice and `aaaa` once. And if one string is the beginning of another, the shorter one comes first?

**Interviewer:** Right, that's dictionary order.

**Me:** Then k can be 5,000,050,000 for 100,000 letters. That doesn't fit into an `int`.

**Me:** Let me write the list for `abaab` in order, and look for groups.

```text
place   1  2  3   4    5     6   7   8     9      10
entry   a  a  a   aa   aab   ab  ab  aba   abaa   abaab

        [------------- start with a: 10 entries --------]
                             [- start with ab: 5 entries]

place   11  12  13   14    15
entry   b   b   ba   baa   baab
        [- start with b: 5 ----]
```

**Me:** Entries with the same beginning are neighbours. For k = 9, I see that the answer starts with `a`, because ten entries do. Before the entries go on with a second letter, there are three copies of `a` alone. So I need place 9 − 3 = 6 among the entries that start with `a` and are longer.

**Interviewer:** And what do you need to go on like this?

**Me:** The number of entries that start with a given string. I should be able to count them without the list.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 10^5 | About 5 · 10^9 entries. I can't create or visit them all. |
| k ≤ n(n+1)/2 | k needs a `long`. All counts of entries too. |
| k is never too large | I don't need an output for "no answer". |
| Only the letters a–z | At most 26 choices for each next letter. |
| Time limit 1 s | O(n log n) is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Equal substrings are repeated | A string that occurs c times fills c places. I must know c. |
| A shorter string comes before its extensions | The copies of the answer so far come before everything longer. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The answer can have n letters | For example with k = 10 and `abaab`. So the output can be as long as the input. |
| I print only the text, not a place in the string | Copies are equal, so the text is unique. |

### Edge cases I will keep in mind

- One letter.
- All letters equal, with k at the last copy and at the first one behind it.
- k = 1.
- The largest k.
- The answer is the whole string.
- k larger than an `int` can hold.

## 4. Think out loud: from first idea to best solution

> "Sorting all substrings is hopeless for 100,000 letters. But I can build the answer letter by letter, if I can count how many entries start with a string. Each place where this string occurs gives as many entries as there are letters behind it, plus one. Going through all places again for each letter can be slow for repetitive strings. If the suffixes are sorted, the places form a range, and prefix sums count for a whole range at once."

### Approach 1: Write down and sort all substrings (too slow)

#### What I say out loud

> "I create every substring, sort the list, and take the entry at place k. This follows the statement word by word."

#### Intuition

The list is defined by the statement, so I build it. Repeated substrings need no special care, because each pair of start and end adds its own entry.

#### Algorithm

1. For each start and each end, add the substring to an array of size n(n+1)/2.
2. Sort the array.
3. Print the entry with index k − 1.

#### Why it is correct

Every substring is added once per place. `Arrays.sort` for strings uses `compareTo`, which is dictionary order for the letters a–z, with the shorter string first if it is a beginning of the longer one.

#### Dry run

Example 2, `abaab` with k = 9.

| Step | Content |
|---|---|
| Start 0 | `a`, `ab`, `aba`, `abaa`, `abaab` |
| Start 1 | `b`, `ba`, `baa`, `baab` |
| Start 2 | `a`, `aa`, `aab` |
| Start 3 | `a`, `ab` |
| Start 4 | `b` |
| Sorted | `a a a aa aab ab ab aba abaa abaab b b ba baa baab` |
| Index 8 | `abaa` |

#### Java code

```java title="Approach 1: write down and sort all substrings (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        long k = Long.parseLong(in.readLine().trim());
        String[] all = writeAll(s);
        Arrays.sort(all);
        System.out.println(all[(int) k - 1]);
    }

    /** Every substring, once for each place where it occurs. */
    static String[] writeAll(String s) {
        int n = s.length(), size = 0;
        String[] all = new String[n * (n + 1) / 2];
        for (int from = 0; from < n; from++) {
            for (int to = from + 1; to <= n; to++) all[size++] = s.substring(from, to);
        }
        return all;
    }
}
```

#### Time complexity

**O(n³ log n)** in the worst case. There are about n²/2 entries, so sorting needs O(n² log n) comparisons, and one comparison can read up to n letters. For n = 100,000, there are 5,000,050,000 entries. That is more than a Java array can hold.

#### Space complexity

**O(n³)** letters, since `substring` copies the text. For n = 300, these are already 4,545,100 letters.

#### The bridge to the next approach

> "I build five billion strings to read one of them. In my picture, the first question was only: how many entries start with `a`? An entry that starts with `a` is an occurrence of `a` plus some of the letters behind it. So I can count these entries by looking at the occurrences. Then I know the first letter, and I repeat this for the second one."

### Approach 2: Grow the answer, with a list of its places (too slow in the worst case)

#### What I say out loud

> "I keep the list of all places where the answer so far occurs. At the beginning the answer is empty, and it occurs everywhere. For each next letter, I count the entries that go on with it. I skip letters while k is larger than their count. Then I keep only the places with the chosen letter. If k is now at most the number of places, the entry is a copy of the answer, and I stop."

#### Intuition

Let the answer so far have L letters. Take a place i where it occurs, and let c be the letter behind it. Which entries start at i and contain this c? They end at c or later. So there is one entry for each letter from position i + L to the end: n − (i + L) entries.

For `abaab`, the first two decisions look like this:

```mermaid title="The entries of abaab, grouped by their beginning"
flowchart TD
    R["all 15 entries"] --> A["start with a: 10, copies of a: 3"]
    R --> B["start with b: 5"]
    A --> AA["start with aa: 2"]
    A --> AB["start with ab: 5, copies of ab: 2"]
    AB --> ABA["start with aba: 3, copies of aba: 1"]
    ABA --> ABAA["start with abaa: 2, copies of abaa: 1"]
```

Notice the sums: the box `a` has 10 entries. Three are copies of `a` alone, 2 start with `aa`, and 5 start with `ab`. In the sorted list they stand in this order: copies first, then `aa…`, then `ab…`. The way for k = 9 goes along the right side of `a`: 9 − 3 − 2 = 4, then 4 − 2 = 2, then 2 − 1 = 1.

#### Algorithm

1. The answer is empty, and `start` holds all places 0 to n − 1.
2. For each place in `start`, add the number of letters from the next position to the end to `size[next letter]`.
3. Go through the letters from a to z. While `size[letter] < k`, subtract it from k.
4. Take this letter, and keep only the places where it follows.
5. If k is at most the number of kept places, print the answer. Otherwise subtract this number and go to step 2.

#### Why it is correct

**Invariant:** at the beginning of each round, the entry I look for is longer than the answer so far and starts with it. It is number k among all entries of this kind.

It is true at the start: each entry is longer than the empty string. In a round, the entries of this kind are sorted by their next letter first. So the group of `a` comes first, then the group of `b`, and so on. Skipping a group with fewer than k entries is right, and k then counts in what is left. The first group with at least k entries contains the answer.

In this group, all entries start with the new answer. The entries that are equal to it come first, because a beginning is smaller than every extension. There is one for each kept place. If k is at most their number, the search ends. If not, I subtract them, and the invariant holds again.

#### Dry run

Example 2, `abaab` with k = 9. The columns `a` and `b` are the sizes of the groups.

| Answer so far | Places | k | a | b | Decision | Copies of the new answer |
|---|---|---|---|---|---|---|
| (empty) | 0, 1, 2, 3, 4 | 9 | 10 | 5 | 9 ≤ 10: take `a` | 3 < 9, so k = 6 |
| `a` | 0, 2, 3 | 6 | 2 | 5 | 6 > 2: skip `a`, k = 4; 4 ≤ 5: take `b` | 2 < 4, so k = 2 |
| `ab` | 0, 3 | 2 | 3 | 0 | 2 ≤ 3: take `a` | 1 < 2, so k = 1 |
| `aba` | 0 | 1 | 2 | 0 | 1 ≤ 2: take `a` | 1 ≥ 1: stop with `abaa` |

In the third round, place 3 adds nothing. The answer `ab` ends at the end of the string there.

#### Java code

```java title="Approach 2: grow the answer, with a list of its places"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        long k = Long.parseLong(in.readLine().trim());
        int n = s.length(), count = n, length = 0;
        int[] start = new int[n];                           // where the answer so far occurs
        for (int i = 0; i < n; i++) start[i] = i;

        while (true) {
            long[] size = new long[26];                     // substrings that go on with each letter
            for (int j = 0; j < count; j++) {
                int next = start[j] + length;
                if (next < n) size[s.charAt(next) - 'a'] += n - next;
            }
            int letter = 0;
            while (size[letter] < k) k -= size[letter++];
            count = keep(s, start, count, length, (char) ('a' + letter));
            length++;
            if (k <= count) break;                          // the k-th one is a copy of the answer so far
            k -= count;
        }
        System.out.println(s.substring(start[0], start[0] + length));
    }

    /** Keeps the places where the answer so far is followed by letter. Returns how many there are. */
    static int keep(String s, int[] start, int count, int length, char letter) {
        int kept = 0;
        for (int j = 0; j < count; j++) {
            int next = start[j] + length;
            if (next < s.length() && s.charAt(next) == letter) start[kept++] = start[j];
        }
        return kept;
    }
}
```

The loop over the letters can't run past `z`: k is at most the number of all entries, so some group is large enough.

#### Time complexity

**O(n + min(k, n²))** in the worst case. A round costs as many steps as there are places. Before each further round, k was reduced by this number of places. So all rounds together look at no more than n + k places (and 26 counters per round).

For random letters, the list of places shrinks very fast. With n = 100,000 random letters and the largest k, my laptop needed 0.06 seconds. But with 100,000 letters `a` and the largest k, the places in all rounds are 100,000 + 99,999 + … + 1 = 5,000,050,000, and each one is visited twice. This took about 16 seconds.

#### Space complexity

**O(n)** for the list of places.

#### The bridge to the next approach

> "The rule is right, and only the counting is slow. In each round I touch every place, only to learn how many there are for each next letter, and how many letters are behind them. If the places with the same next letter stood next to each other, two borders would describe them. In dictionary order they do: sort all suffixes once. Then all suffixes with the same beginning are neighbours, and a sum over neighbours is a difference of two prefix sums."

### Approach 3: Suffix array, prefix sums and binary search (recommended)

#### What I say out loud

> "I sort all suffixes. The suffixes that start with my answer so far are a range of rows. Inside of this range, they are sorted by the next letter. So the next letter splits the range into parts, and I find the end of a part by binary search. With prefix sums of the suffix lengths, I count the entries of a part in one step. The rest is the same as before."

#### Intuition

The **suffix array** is the list of the starts of all suffixes, sorted by the suffixes. [[cses-finding-patterns|Finding Patterns]] builds it from the beginning. In short: first sort by one letter. If the suffixes are sorted by their first h letters, each one has a rank. The first 2h letters are two halves with h letters, so a pair of ranks is enough to sort by 2h letters. After about log₂ n rounds, everything is sorted. With counting sort, each round is O(n).

For `abaab` (starts count from 0):

```text
row   start   suffix     length    total before this row
 0      2     a a b         3         0
 1      3     a b           2         3
 2      0     a b a a b     5         5
 3      4     b             1        10
 4      1     b a a b       4        11
                                     15  (all rows)

answer so far ""      rows 0..4
next letter a         rows 0..2      10 - 0 = 10 entries
answer "a"            rows 0..2
next letter a         row  0         (3 - 0) - 1 * 1  = 2 entries
next letter b         rows 1..2      (10 - 3) - 2 * 1 = 5 entries
answer "ab"           rows 1..2
```

Notice that each answer is described by two row numbers. The list of places from Approach 2 is there too: rows 1 and 2 hold the places 3 and 0. But I don't have to go through it.

Row 1 is `ab` itself. This suffix ends together with the answer, so it has no next letter. It is always the first row of the range, because it is the shortest one. I step over it.

#### Algorithm

1. Build the suffix array `order`, and `total[j]` = sum of the lengths of the first j suffixes in this order.
2. Start with the rows `lo = 0` to `hi - 1 = n - 1` and `length = 0`.
3. If the suffix in row `lo` has exactly `length` letters, do `lo++`.
4. Find `end`: the first row behind `lo` with another next letter, or `hi`. The part `lo..end-1` stands for `total[end] - total[lo] - (end - lo) * length` entries.
5. If k is larger, subtract this number, set `lo = end`, and repeat step 4. Otherwise set `hi = end`: the next letter is chosen, and `length` grows by one.
6. The new answer has `hi - lo` copies. If k is at most this number, print it. Otherwise subtract the number and go to step 3.

#### Why it is correct

The decisions are those of Approach 2, and their proof still holds. I only have to show that the numbers are the same.

**The rows are the places.** All suffixes that start with a given string are neighbours in sorted order: a suffix between two of them has the same beginning too. So the rows `lo..hi-1` are exactly the places of the answer so far.

**The binary search is allowed.** All these suffixes agree in the first `length` letters. So they are sorted by the next letter. For the letter of row `lo`, the rows of the range say first "same letter" and then "larger letter", with one change at most.

**Only one row can lack a next letter.** This would be the suffix with exactly `length` letters. There is only one suffix of each length. It is a beginning of all others in the range, so it is the first row.

**The count is right.** A suffix with m letters stands for the entries that start at its place. The ones with more than `length` letters are m − `length` many. The sum over the part is the sum of the lengths, minus `length` for each of the `end - lo` rows.

**The range never gets empty.** By the invariant, there are at least k ≥ 1 entries that are longer than the answer. So after step 3, there is a row left, and one of the parts is large enough.

**The 30-second version to say to the interviewer:**

> "I sort the suffixes and keep the range of rows that start with my answer. The next letter cuts this range into parts, in alphabetical order. A part with r suffixes stands for the sum of their lengths minus r times the length of the answer. I skip parts while k is larger, take the first one that is large enough, and subtract the copies of the new answer, since they come before all longer entries. Each cut is one binary search, so everything after the sorting is O(n log n)."

#### Dry run

Example 2, `abaab` with k = 9. Here `order` = 2, 3, 0, 4, 1 and `total` = 0, 3, 5, 10, 11, 15.

| Answer so far | Rows | Part | Entries in the part | k before | Decision |
|---|---|---|---|---|---|
| (empty) | 0–4 | `a`: 0–2 | 10 − 0 − 3 · 0 = 10 | 9 | take `a`; 3 copies < 9, k = 6 |
| `a` | 0–2 | `a`: 0–0 | 3 − 0 − 1 · 1 = 2 | 6 | skip, k = 4 |
| `a` | 1–2 | `b`: 1–2 | 10 − 3 − 2 · 1 = 5 | 4 | take `b`; 2 copies < 4, k = 2 |
| `ab` | 1–2 | | | 2 | row 1 has only 2 letters: `lo` = 2 |
| `ab` | 2–2 | `a`: 2–2 | 10 − 5 − 1 · 2 = 3 | 2 | take `a`; 1 copy < 2, k = 1 |
| `aba` | 2–2 | `a`: 2–2 | 10 − 5 − 1 · 3 = 2 | 1 | take `a`; 1 copy ≥ 1: stop |

Row 2 starts at place 0, and the answer has 4 letters: `abaa`.

#### Java code

```java title="Approach 3: suffix array, prefix sums and binary search (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        long k = Long.parseLong(in.readLine().trim());
        int n = s.length();
        int[] order = suffixArray(s);
        long[] total = new long[n + 1];                     // total[j] = lengths of the first j suffixes in order
        for (int j = 0; j < n; j++) total[j + 1] = total[j] + n - order[j];

        int lo = 0, hi = n, length = 0;                     // rows lo..hi-1 start with the answer so far
        while (true) {
            if (order[lo] + length == n) lo++;              // this suffix ends here, no letter follows
            while (true) {
                int end = groupEnd(s, order, lo, hi, length);
                long inside = total[end] - total[lo] - (long) (end - lo) * length;
                if (k <= inside) {
                    hi = end;
                    break;
                }
                k -= inside;                                // skip all substrings of this group
                lo = end;
            }
            length++;
            if (k <= hi - lo) break;                        // the k-th one is a copy of the answer so far
            k -= hi - lo;
        }
        System.out.println(s.substring(order[lo], order[lo] + length));
    }

    /** Rows lo..hi-1 agree in `length` letters. Returns the first row whose next letter differs from that of row lo. */
    static int groupEnd(String s, int[] order, int lo, int hi, int length) {
        char letter = s.charAt(order[lo] + length);
        int yes = lo, no = hi;
        while (no - yes > 1) {
            int mid = (yes + no) / 2;
            if (s.charAt(order[mid] + length) == letter) yes = mid;
            else no = mid;
        }
        return no;
    }

    /** The starts of all suffixes in sorted order, by doubling the number of sorted letters. */
    static int[] suffixArray(String s) {
        int n = s.length();
        int[] order = new int[n], rank = new int[n], fresh = new int[n], bySecond = new int[n];
        for (int i = 0; i < n; i++) {
            rank[i] = s.charAt(i);
            bySecond[i] = i;
        }
        sortByRank(order, bySecond, rank, 128);
        for (int half = 1; half < n; half *= 2) {           // order is right for the first `half` letters
            int size = 0;
            for (int i = n - half; i < n; i++) bySecond[size++] = i;            // their second half is empty
            for (int i : order) if (i >= half) bySecond[size++] = i - half;
            sortByRank(order, bySecond, rank, Math.max(n, 128));
            int names = 0;                                  // equal pairs of ranks get the same new rank
            for (int j = 0; j < n; j++) {
                if (j > 0 && !same(rank, order[j - 1], order[j], half)) names++;
                fresh[order[j]] = names;
            }
            int[] swap = rank;
            rank = fresh;
            fresh = swap;
            if (names == n - 1) break;                      // all suffixes are different already
        }
        return order;
    }

    static boolean same(int[] rank, int a, int b, int half) {
        int secondA = a + half < rank.length ? rank[a + half] : -1;
        int secondB = b + half < rank.length ? rank[b + half] : -1;
        return rank[a] == rank[b] && secondA == secondB;
    }

    /** Counting sort by rank. Equal ranks keep the order that they have in `from`. */
    static void sortByRank(int[] order, int[] from, int[] rank, int ranks) {
        int[] place = new int[ranks + 1];
        for (int r : rank) place[r + 1]++;
        for (int r = 0; r < ranks; r++) place[r + 1] += place[r];
        for (int i : from) order[place[rank[i]]++] = i;
    }
}
```

In `suffixArray`, the list `bySecond` is sorted by the second half without any work: `order` is already sorted by h letters, and moving each start back by h gives the starts whose second half is in this order. `sortByRank` keeps this order for equal first halves.

#### Time complexity

**O(n log n)** in the worst case.

- The suffix array takes at most about log₂ n rounds with O(n) steps each. For n = 100,000 these are 17 rounds.
- For the search, count the calls of `groupEnd`. Each call ends with "take" or "skip". There is one "take" per letter of the answer, so at most n. A skipped part contains at least one row, and it is never in the range again. So there are at most n skips in total. Each call is a binary search with at most 17 steps, so all together it is O(n log n). The alphabet size does not appear.

In counted runs with n = 100,000 and the largest k, equal letters needed 100,000 searches with 1,568,929 comparisons of letters in total. Random letters needed 36,899 searches with 836 comparisons, because the range is soon a single row. On my laptop, the whole program took about 0.1 seconds or less for equal letters, random letters, abab…, and Fibonacci strings (three runs each, JDK 17, with the start of the JVM).

#### Space complexity

**O(n)**: a few `int` arrays and one `long` array, together a few megabytes.

#### The bridge to the next approach

> "This is fast enough, and I'd stop here. There is another structure that fits the letter-by-letter walk even more directly. It stores for each string which letters can follow. If I add the number of entries to each of its states, the walk needs no binary search at all."

### Alternative: Suffix automaton with copies

#### What I say out loud

> "A suffix automaton is a small graph. Each way from its start spells a substring, and each substring has exactly one way. For every state, I count how many copies its strings have, and how many entries start with such a string. Then I walk from the start and choose the letters as before."

#### Intuition

[[cses-distinct-substrings|Distinct Substrings]] explains how a **suffix automaton** is built. The short version: strings that end at the same places in the text share one state. The link of a state leads to the longest shorter ending that belongs to another state. There are at most 2n states.

Here is the automaton of `abaab`:

```mermaid title="Suffix automaton of abaab: copies of the strings, and entries that start with them"
flowchart LR
    S0["start"] -- a --> S1["1: a, copies 3, entries 10"]
    S0 -- b --> S2["2: b and ab, copies 2, entries 5"]
    S1 -- b --> S2
    S1 -- a --> S4["4: aa, baa, abaa, copies 1, entries 2"]
    S2 -- a --> S3["3: ba and aba, copies 1, entries 3"]
    S3 -- a --> S4
    S4 -- b --> S5["5: aab, baab, abaab, copies 1, entries 1"]
```

Notice state 2: `b` and `ab` both end at the positions 1 and 4, so they are together. The numbers 10, 5, 3 and 2 on the way a, b, a, a are the same ones as in the dry run of Approach 3.

#### Algorithm

1. Build the automaton letter by letter. A new state gets one copy, a cloned state gets 0.
2. Sort the states by the length of their longest string. From the longest to the shortest: add the copies of a state to the state of its link. Set `below` = copies + sum of `below` over all arrows.
3. Walk from the start. For the letters from a to z, skip an arrow while its `below` is less than k, and subtract it.
4. Take the arrow. If k is at most the copies of the new state, stop. Otherwise subtract the copies and go on.

#### Why it is correct

**Copies:** a string occurs once for each position where it ends. The state created for position i contains the beginning of the text that ends there. All its shorter endings also end at i, and they are in the states that you reach by following the links. So each such state must count position i once. Adding along the links does this. A clone is not created for a new position, so it starts with 0.

**The order of the sums:** a link leads to a shorter longest string, and an arrow leads to a longer one. So from the longest to the shortest, all needed values are ready when they are used.

**Entries:** an entry that starts with the string w is a copy of w, or it starts with w and one more letter. The strings of one state can be followed by the same strings, so one number per state is enough. The walk then makes the same decisions as Approach 2.

#### Dry run

Example 2, `abaab` with k = 9. The states are those of the picture.

| State | k | Arrows | Decision | Copies |
|---|---|---|---|---|
| start | 9 | `a` → 1 with 10 | take `a` | 3 < 9, k = 6 |
| 1 | 6 | `a` → 4 with 2, `b` → 2 with 5 | skip `a`, k = 4, take `b` | 2 < 4, k = 2 |
| 2 | 2 | `a` → 3 with 3 | take `a` | 1 < 2, k = 1 |
| 3 | 1 | `a` → 4 with 2 | take `a` | 1 ≥ 1: stop with `abaa` |

#### Java code

```java title="Alternative: suffix automaton with copies"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        long k = Long.parseLong(in.readLine().trim());
        int n = s.length(), states = 1, last = 0;           // state 0 is the start
        int[] next = new int[2 * n * 26];                   // next[26 * v + c]; 0 means "no arrow"
        int[] link = new int[2 * n], len = new int[2 * n], copies = new int[2 * n];
        link[0] = -1;
        for (int i = 0; i < n; i++) {
            int c = s.charAt(i) - 'a', v = states++, p = last;
            len[v] = len[last] + 1;
            copies[v] = 1;
            for (; p >= 0 && next[26 * p + c] == 0; p = link[p]) next[26 * p + c] = v;
            if (p >= 0) {
                int q = next[26 * p + c];
                if (len[q] == len[p] + 1) {
                    link[v] = q;
                } else {                                    // split q: the short strings get their own state
                    int clone = states++;
                    len[clone] = len[p] + 1;
                    link[clone] = link[q];
                    System.arraycopy(next, 26 * q, next, 26 * clone, 26);
                    for (; p >= 0 && next[26 * p + c] == q; p = link[p]) next[26 * p + c] = clone;
                    link[q] = clone;
                    link[v] = clone;
                }
            }
            last = v;
        }

        int[] place = new int[n + 2], byLength = new int[states];
        for (int v = 0; v < states; v++) place[len[v] + 1]++;
        for (int d = 0; d <= n; d++) place[d + 1] += place[d];
        for (int v = 0; v < states; v++) byLength[place[len[v]]++] = v;
        long[] below = new long[states];                    // substrings that start with a string of this state
        for (int j = states - 1; j > 0; j--) {              // the longest strings first
            int v = byLength[j];
            copies[link[v]] += copies[v];
            below[v] = copies[v];
            for (int c = 0; c < 26; c++) if (next[26 * v + c] != 0) below[v] += below[next[26 * v + c]];
        }

        StringBuilder answer = new StringBuilder();
        int v = 0;
        do {
            k -= v == 0 ? 0 : copies[v];                    // the copies of the answer so far come first
            int c = 0;
            while (next[26 * v + c] == 0 || below[next[26 * v + c]] < k) {
                if (next[26 * v + c] != 0) k -= below[next[26 * v + c]];
                c++;
            }
            answer.append((char) ('a' + c));
            v = next[26 * v + c];
        } while (k > copies[v]);
        System.out.println(answer);
    }
}
```

#### Time complexity

**O(26 · n)** in the worst case. Building the automaton moves along links O(n) times in total, and each of the fewer than n clones copies 26 arrows. The sums and the walk look at 26 letters per state. My laptop needed at most 0.09 seconds for the inputs from Approach 3.

#### Space complexity

**O(26 · n)**: the table has room for 2n states with 26 arrows, 5,200,000 `int` values for n = 100,000. That's about 21 MB. For 100,000 random letters, 127,454 states were used in my run.

## 5. Comparison table

n = length of the string, k = the place that is asked. No approach uses random numbers or hashing, so the expected time is the worst case too, unless the table says otherwise.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Sort all substrings | O(n³ log n), less if they differ early | O(n³ log n) | O(n³) letters |
| 2. Grow with a list of places | O(n) for random letters in my runs | O(n + min(k, n²)) | O(n) |
| 3. Suffix array and binary search | O(n log n) | O(n log n) | O(n) |
| Alternative: suffix automaton | O(26 · n) | O(26 · n) | O(26 · n) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Sort all substrings | A few lines, follows the statement | Memory is full after some hundred letters | As a test for the others |
| 2. Grow with a list of places | Short, no special structure, contains the full idea | 10^10 steps for equal letters | As the first step in an interview, or for texts without long repetitions |
| 3. Suffix array and binary search | Safe for every input, little memory | The suffix array is about 45 lines of code | The answer in an interview |
| Alternative: suffix automaton | No sorting, short walk, many questions are cheap | Hard to explain and to remember | If you know the automaton well, or have many k for one text |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. But say Approach 2 first. It contains the whole logic: groups by next letter, then copies, then longer entries. The suffix array only makes the counting fast.

**Is it optimal?** In the worst case, a correct program must read all n letters, so Ω(n) is a lower bound. There are ways to build a suffix array in O(n), and the automaton is linear for a fixed alphabet. For n = 100,000, the factor log n doesn't matter.

**When another one is better in practice:** for normal texts, Approach 2 is short and very fast. Its bad case needs long repetitions. If the input can be chosen by somebody else, don't rely on it.

**Where to stop:** after Approach 3. Mention the automaton in one sentence. Don't start with it unless you have written one many times.

## 7. Interview script: code it and test it

### What I say while coding

> "I write the walk first and use `suffixArray` as if it existed. If time gets short, the sorting can be replaced by a comparator, and the main part still runs."

> "`k`, `total` and `inside` are `long`. In the product `(end - lo) * length`, I convert one factor, because 50,000 times 50,000 is already too much for an `int`."

> "There are two different subtractions. For a skipped letter, I subtract all entries of the part. After taking a letter, I subtract only the copies."

> "Before I read the next letter of row `lo`, I check whether this suffix has one. Only the first row can be the one without."

> "In the binary search, `yes` is a row with the same letter and `no` is a row with another one, or the end of the range. They move together until they are neighbours."

### Testing out loud

**A normal case, Example 1, `baabaa` with k = 10:** the order of the starts is 5, 4, 1, 2, 3, 0. Letter `a` has the rows 0–3 with 12 entries, so I take it. It has 4 copies, so k = 6. Row 0 is `a` alone, and I step over it. The part `aa` has rows 1–2 with 5 entries: skip, k = 1. The part `ab` has row 3 with 3 entries: take it. One copy, so I stop. It prints `ab`. Correct.

**One letter, `z` with k = 1:** one row, one entry, one copy. It prints `z`. Correct.

**All equal, `aaaa` with k = 4:** `a` has 10 entries and 4 copies. 4 ≤ 4, so it prints `a`. **With k = 5:** 5 > 4, so k = 1. Then `aa` has 6 entries in the rows 1–3 and 3 copies. It prints `aa`. Correct. **With k = 10:** k goes 10, 6, 3, 1 behind `a`, `aa`, `aaa`, and each time the first row is left out. It prints `aaaa`. Correct.

**k = 1 for `abaab`:** the part `a` has 10 entries and 3 copies. It prints `a`. Correct.

**The largest k, `abaab` with k = 15:** skip `a` with 10 entries, k = 5. Take `b` with 2 copies, k = 3. Then `a`, `a`, `b` with one copy each: k goes to 2, to 1, and stops. It prints `baab`, the largest suffix. Correct.

**The whole string, `abaab` with k = 10:** k goes 10, 7, then 5 after skipping `aa`, then 3, 2, 1. It prints `abaab`. Correct.

**A large k, 100,000 letters `a` with k = 5,000,050,000:** it prints all 100,000 letters. And 99,999 letters `a` with a `b` behind them and k = 5,000,000,000 gives 50,000 letters `a` and the `b`. Here the numbers don't fit into an `int`.

**Official tests:** all programs on this page pass the 2 CSES tests stored with this site. They have only 12 and 32 letters. So I also compared every k for all strings over ab up to 7 letters and over abc up to 5 letters with the sorted list. For 100,000 letters, a separate counter checked that the answer really covers place k.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Repeated entries, shorter first, k is a `long` |
| Slow way and picture | 5 min | Sorted list of `abaab` with its groups |
| Letter by letter | 7 min | Count of a group, copies, Approach 2 with an example |
| Ranges of suffixes | 6 min | Neighbours, prefix sums, binary search |
| Code | 14 min | Walk first, then `groupEnd`, then the suffix array |
| Test | 5 min | `aaaa` with k = 4 and 5, largest k |
| Follow-ups | 4 min | Distinct substrings, many questions |

**Where the time should go:** into the two subtractions. If they are right on paper, the code is short.

**If you get stuck:**

1. Write the sorted list for a string with 4 or 5 letters, and mark the groups with the same first letter.
2. If the counting confuses you, count for one place only: how many entries start here and are longer than L letters?
3. If you can't remember the suffix array, code Approach 2 completely. Then say what the sorted suffixes would change.

## 9. Interviewer challenges

### About the counting

#### Why do you subtract the copies only after taking a letter, and not for a skipped letter?

**What they are testing:** whether you know what each number counts.

**How to reason:** say in words which entries are in the part, and which of them come before the answer.

**What I say:** "The count of a part contains everything that starts with the new string, also the copies of the string itself. If I skip the part, all of that is gone with one subtraction. If I take it, the copies are the first entries inside. So if k is larger than their number, I subtract them before I look at the next letter."

**Nuance:** in [[cses-substring-order-i|Substring Order I]], every different substring is listed once. There the number to subtract is always 1, and the count of a part is different too.

#### Could you find the part by looking at the number of suffixes only?

**What they are testing:** whether you mix up occurrences and entries.

**How to reason:** one suffix stands for several entries. Long suffixes stand for more.

**What I say:** "No. In `abaab`, three suffixes start with `a`, but they stand for 10 entries. The number of suffixes is the number of copies. For a part I need the letters behind the answer, and this is the sum of the lengths minus the common beginning."

**Nuance:** both numbers come from the same two rows. The prefix sums are built once and never change.

### About the speed

#### There are 26 letters. Why isn't your search 26 times slower?

**What they are testing:** whether you can count work over the whole run instead of per round.

**How to reason:** what does a search leave behind?

**What I say:** "I don't try all 26 letters. I jump from one existing part to the next. Each search either takes a letter or skips a part. A skipped part has at least one row, and this row never comes back. There are n rows, so there are at most n skips in the whole run, plus one take per letter of the answer."

**Nuance:** if I tried all 26 letters with two binary searches each, it would be 100,000 · 26 · 2 · 17, about 9 · 10^7 steps for equal letters. That may still pass, but it's wasted.

#### Your Approach 2 was fast on random strings. Would you ship it?

**What they are testing:** judgement about average and worst case.

**How to reason:** find the input that is worst, and ask how likely it is.

**What I say:** "The number of visited places is at most n + k. For random letters the list of places shrinks at once. For long repetitions it doesn't, and with 100,000 equal letters I measured about 16 seconds. In a tool for normal texts I might use it. In an online judge or a public service, I expect this input."

**Nuance:** a small k is always cheap in Approach 2, whatever the string is.

#### How do you know that the sorted suffixes are right for equal parts?

**What they are testing:** whether the doubling is understood.

**How to reason:** which information does a rank carry after a round?

**What I say:** "After a round with half h, two suffixes have the same rank exactly if their first 2h letters are equal, where a missing half counts as smaller than all others. Two different suffixes have different lengths, so once the compared length covers n letters, no two are equal."

**Nuance:** this is why the loop may stop early if all ranks are different.

## 10. Follow-up questions the interviewer might ask

**"What if equal substrings are listed only once?"**
That is [[cses-substring-order-i|Substring Order I]]. Go through the suffix array and count the new substrings of each suffix with the common beginnings of neighbours. O(n log n) time, O(n) space.

**"The other direction: given a string w, at which place does it start in the list?"**
Find the rows that start with w by binary search. All rows before them stand for smaller entries, that is `total[lo]`. In addition, in the rows of w the entries shorter than w are smaller, |w| − 1 for each row, and rows behind them can share a shorter beginning with w. For those, walk letter by letter as in this solution. O(|w| log n) time after the preparation, O(n) space.

**"There are 100,000 different k for the same string."**
The preparation is done once. A walk costs O((length of the answer + skips) · log n), which can be too much for long answers. If the range is one row, all further letters have one copy each, so I can jump: k more entries mean k more letters. For equal letters this doesn't help. Then I'd take the common beginnings of a whole range (the smallest LCP value, see [[cses-repeating-substring|Repeating Substring]]) and jump over many letters at once. Printing the answers can still be the largest part.

**"Print the k-th largest entry instead."**
There are n(n+1)/2 entries. The k-th largest is number n(n+1)/2 + 1 − k from the start. The time and space stay the same.

**"The alphabet is large, for example all Unicode characters."**
Approach 3 doesn't change much: sort the characters first to get small ranks. O(n log n) time. The automaton would need a map per state instead of a table with 26 columns.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Subtracting 1 instead of the number of copies.** This solves a mixture of both problems. For Example 2, the program then runs out of the range and crashes, and for Example 1 it never ends (verified).
- **Counting suffixes instead of entries for a part.** Both examples end with an index outside the array (verified).
- **Counting the entries of a part with the beginning included.** If you forget `- (end - lo) * length`, Example 2 gives `aba` instead of `abaa` (verified). With k = 13, the answer `ba` is still right by luck.
- **Trusting a test with random letters.** Approach 2 looks perfect there.

### Implementation mistakes

> [!MISTAKE] Forgetting the suffix that ends together with the answer
> Without `if (order[lo] + length == n) lo++`, the program asks for a letter behind the end of the string. Both examples stop with a `StringIndexOutOfBoundsException` (verified).

- **Writing `k < inside` instead of `k <= inside`.** The last entry of a part is then searched in the next part. For `abaab` with k = 10, it prints `b` instead of `abaab` (verified). Both examples are still right.
- **Reading k as an `int`.** For 5000050000, `Integer.parseInt` throws a `NumberFormatException` (verified).
- **Computing `(end - lo) * length` as an `int`.** For 99,999 letters `a`, then a `b`, and k = 5,000,000,000, the product overflows, and the program crashes (verified). With equal letters only, the answer is right by luck, because there is no other part to choose.
- **In the automaton: one copy for a clone.** Then Example 1 gives `aabaa` instead of `ab` (verified). For `abaab`, all 15 answers are still right, since no state is cloned there.
- **Building the answer with `String +=`.** The answer can have 100,000 letters. Each step copies everything, which is about 5 · 10^9 copied letters. Keep the length, and cut the answer out once at the end.

## 12. Pattern recognition

**The pattern:** find the k-th object in a sorted order without building the list. Decide one letter (or digit, or side) at a time. For each choice, count how many objects it leads to, and skip whole groups.

**Signals in the problem statement:**

- "The k-th smallest", and the list is far too long to build.
- The objects are built from small choices with an order.
- You can count the objects behind each choice quickly.
- Substrings are counted by place, so the lengths of the suffixes matter.

**Related problems in this list:**

- [[cses-substring-order-i|Substring Order I]]: the same question for different substrings only.
- [[cses-finding-patterns|Finding Patterns]]: the suffix array from the beginning, and binary search for a range.
- [[cses-distinct-substrings|Distinct Substrings]]: how to count substrings with sorted suffixes or an automaton.
- [[cses-substring-distribution|Substring Distribution]]: counts different substrings for each length.
- [[nc-kth-smallest-element-in-a-bst|Kth Smallest Element in a BST]]: skip a whole subtree if it has fewer than k nodes.

**Takeaway:** you don't need the list, only the sizes of its groups. Skip groups while k is larger, then go into one.

## 13. 60-second revision card

**Key insight:** entries with the same beginning are neighbours in the list. First come the copies, then the longer entries, ordered by the next letter. A range of sorted suffixes and prefix sums give both counts at once.

**Invariant:** the answer is number k among all entries that start with the answer so far and are longer.

**Complexity:** O(n log n) time, O(n) space. The skeleton uses a shorter sort with O(n log² n).

**Code skeleton:**

```java title="Substring Order II with a suffix array"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        String s = in.readLine().trim();
        long k = Long.parseLong(in.readLine().trim());
        int n = s.length(), lo = 0, hi = n, length = 0;
        int[] order = suffixArray(s);
        long[] total = new long[n + 1];
        for (int j = 0; j < n; j++) total[j + 1] = total[j] + n - order[j];
        do {
            k -= length == 0 ? 0 : hi - lo;                 // skip the copies of the answer so far
            if (order[lo] + length == n) lo++;              // nothing follows this one
            int end = groupEnd(s, order, lo, hi, length);
            long inside;
            while (k > (inside = total[end] - total[lo] - (long) (end - lo) * length)) {
                k -= inside;                                // skip this letter
                lo = end;
                end = groupEnd(s, order, lo, hi, length);
            }
            hi = end;
            length++;
        } while (k > hi - lo);
        System.out.println(s.substring(order[lo], order[lo] + length));
    }

    static int groupEnd(String s, int[] order, int lo, int hi, int length) {
        char letter = s.charAt(order[lo] + length);
        while (hi - lo > 1) {
            int mid = (lo + hi) / 2;
            if (s.charAt(order[mid] + length) == letter) lo = mid;
            else hi = mid;
        }
        return hi;
    }

    static int[] suffixArray(String s) {                    // short version, O(n log² n)
        int n = s.length();
        long[] rank = new long[n], key = new long[n];
        for (int i = 0; i < n; i++) rank[i] = s.charAt(i);
        for (int half = 1; ; half *= 2) {                   // key = rank, rank `half` places later, start
            for (int i = 0; i < n; i++) key[i] = rank[i] << 40 | (i + half < n ? rank[i + half] + 1 : 0) << 20 | i;
            Arrays.sort(key);
            for (int j = 0, r = 0; j < n; j++) {
                if (j > 0 && key[j] >> 20 != key[j - 1] >> 20) r++;
                rank[(int) (key[j] & 0xFFFFF)] = r;
            }
            if (half >= n) break;
        }
        int[] order = new int[n];
        for (int i = 0; i < n; i++) order[(int) rank[i]] = i;
        return order;
    }
}
```

**Main traps:**

- Skipped letter: subtract the entries. Taken letter: subtract the copies.
- The first row of the range may have no next letter.
- `k`, the prefix sums and the product need `long`.
- Use `k <= …`, because the last entry of a group belongs to it.

**What to say in one breath:** "I sort the suffixes and build the answer letter by letter. The suffixes that start with it are a range. Each next letter is a part of this range, and it stands for the sum of the suffix lengths minus the common beginning. I skip parts while k is larger, take the next one, subtract the copies, and go on until k falls on a copy."
