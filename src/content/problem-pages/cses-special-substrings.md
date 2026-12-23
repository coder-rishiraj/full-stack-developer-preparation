---
problemId: cses-special-substrings
title: Special Substrings
source: cses
sourceUrl: https://cses.fi/problemset/task/2186
difficulty: hard
patterns: [additional, hashing, prefix-sum, frequency-counting, strings]
relatedLessons: [a2-prefix-suffix, a2-hashing, a2-frequency-counting, a1-custom-classes, a14-deriving-optimization, a1-time-complexity]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

You get a string of n letters. Look at the letters that occur in it. A substring is special if it contains each of these letters equally often. Count the special substrings. Two substrings at different positions count separately, even if they look the same.

**Example 1** (the CSES example)

- Input: `abccabab`
- Output: `5`
- Why: the letters are a, b and c. The special substrings are `abc`, `cab`, `abccab`, `bccaba` and `ccabab`. In the first two, each letter occurs once, in the others twice.

**Example 2** (an extra example)

- Input: `aabb`
- Output: `2`
- Why: only `ab` in the middle and the whole string `aabb` have as many a's as b's.

**What the problem statement guarantees**

- 1 ≤ n ≤ 2 · 10^5.
- Every character is one of the letters a–z.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. Checking one substring is easy. The question is how to count without looking at each substring.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. Write the direct solution. How many substrings does a string of 200,000 letters have?
3. Take `abccabab`. Write down how many a's, b's and c's you have seen after each letter.
4. Take a special substring, for example `cab` at the places 4 to 6. Compare the numbers right before it with the numbers at its end. What has changed?
5. Test with both examples, with one letter, and with `aaaa`.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> If a substring contains every letter t times, then the counts at its end are the counts before it, plus t for every letter. The differences between the letters have not changed.

> [!HINT] Hint 2: the kind of tool you need
> A substring lies between two prefixes. Give each prefix a key that describes only the differences between its letter counts. Then count pairs of prefixes with the same key, with a hash map.

> [!HINT] Hint 3: almost the whole plan
> Keep one counter for each letter that occurs in the string. After each new letter, subtract the smallest counter from all of them. What is left is the key. Look up how many earlier prefixes had the same key, and add this to the answer. Then store the key. The empty prefix has the key 0, 0, …, 0 and must be in the map from the start. Use `long` for the answer.

**Check yourself before revealing the walkthrough**

- [ ] `abccabab` gives 5
- [ ] `aaaa` gives 10, because every substring is special
- [ ] `aaab` gives 1
- [ ] 200,000 equal letters give 20000100000
- [ ] I can say why equal keys always belong to a special substring

## 3. Interview script: understand the problem (≈5 min)

**Me:** A substring is a connected piece. It's special if all letters occur equally often in it. All 26 letters, or only those in the substring?

**Interviewer:** Read the sentence again.

**Me:** "Every character that appears in the string." So the letters of the whole string decide. In `abccabab` these are a, b and c. The piece `ab` has one a and one b, but no c. So it's not special.

**Interviewer:** Right. And letters like `z`, which don't occur at all?

**Me:** They don't matter. If they had to occur equally often, the common number would be 0, and nothing would be special. What if the string has only one kind of letter?

**Interviewer:** What follows from the definition?

**Me:** Then there is one count, and it's equal to itself. Every substring is special. For 200,000 letters, that's 200,000 · 200,001 / 2, about 2 · 10^10. This doesn't fit into an `int`.

**Me:** Now the example. The length of a special substring must be a multiple of 3. So I look at the lengths 3 and 6:

```text
place    1 2 3 4 5 6 7 8
string   a b c c a b a b
1 to 3   a b c                  special
4 to 6         c a b            special
1 to 6   a b c c a b            special
2 to 7     b c c a b a          special
3 to 8       c c a b a b        special
```

**Me:** The other pieces with length 3 are `bcc`, `cca`, `aba` and `bab`. They fail. All three pieces with length 6 are special here. So it's 5.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| n ≤ 2 · 10^5 | There are up to 2 · 10^10 substrings. I can't look at each one. |
| Letters a–z | At most 26 counters. A step that touches each counter is affordable: 26 · 200,000 = 5.2 · 10^6. |
| Time limit 1 s | About O(n · 26) is fine. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The letters of the whole string count, not those of the substring | First I find out which letters occur. |
| Letters that never occur are ignored | I use k counters, where k is the number of different letters, not always 26. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Equal substrings at different places count separately | `adadad` is an official test with the answer 9. The different strings are only `ad`, `da`, `adad`, `dada` and `adadad`. |
| The empty substring doesn't count | With it, the example would give more than 5. |

### Edge cases I will keep in mind

- One letter: the answer is 1.
- Only one kind of letter: every substring is special.
- All letters different: only the whole string.
- One rare letter at the end: `aaab`.
- The largest answer, which doesn't fit into an `int`.

## 4. Think out loud: from first idea to best solution

> "There are n² / 2 substrings. First I make the check of one substring cheap. That's not enough, because the number of substrings is the problem. Each substring lies between two prefixes. If I can describe what two prefixes need to have in common, I only count prefixes in groups."

### Approach 1: Count every substring (too slow)

#### What I say out loud

> "For each start I walk to the right and keep one counter per letter. After each step I check whether all counters are equal."

#### Intuition

Two substrings with the same start differ by one letter at the end. So I don't have to count again for each one. The check costs one look at each counter.

#### Algorithm

1. Give the letters that occur the numbers 0 to k − 1.
2. For each start, set all k counters to 0. For each end from there on: add 1 to the counter of the new letter.
3. If all counters are equal, add 1 to the answer.

#### Why it is correct

Every substring has one start and one end, so it is checked once. The counters are those of exactly this substring. The check is the definition.

#### Dry run

Example 1, `abccabab`. The columns show the counters for a, b, c after each letter. A star marks equal counters.

| Start | Counters | Special so far |
|---|---|---|
| 1 | 100 110 111* 112 212 222* 322 332 | 2 |
| 2 | 010 011 012 112 122 222* 232 | 3 |
| 3 | 001 002 102 112 212 222* | 4 |
| 4 | 001 101 111* 211 221 | 5 |
| 5 | 100 110 210 220 | 5 |
| 6 | 010 110 120 | 5 |
| 7 | 100 110 | 5 |
| 8 | 010 | 5 |

#### Java code

```java title="Approach 1: count every substring (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] number = new int[26];                         // letter -> 0..k-1, in order of appearance
        Arrays.fill(number, -1);
        int k = 0;
        int[] x = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            if (number[s[i] - 'a'] < 0) number[s[i] - 'a'] = k++;
            x[i] = number[s[i] - 'a'];
        }
        System.out.println(checkCounters(x, k));
    }

    static long checkCounters(int[] x, int k) {
        long special = 0;
        for (int start = 0; start < x.length; start++) {
            int[] count = new int[k];
            for (int end = start; end < x.length; end++) {
                count[x[end]]++;
                boolean same = true;
                for (int c = 1; c < k; c++) if (count[c] != count[0]) same = false;
                if (same) special++;
            }
        }
        return special;
    }
}
```

#### Time complexity

**O(n² · k)** in every case, where k ≤ 26 is the number of different letters. There are n(n + 1) / 2 substrings. For n = 200,000 that is about 2 · 10^10, times up to 25 comparisons.

#### Space complexity

**O(n + k)**: the letters as numbers, and k counters.

#### The bridge to the next approach

> "The check looks at all k counters, although only one has changed. Can I see in one step whether they are all equal? The sum of the counters is the length of the substring. If I also know the largest counter, that's enough."

### Approach 2: Compare the length with the largest counter (too slow)

#### What I say out loud

> "All k counters are equal exactly if the length is k times the largest counter. The largest counter is easy to keep up to date, since counters only grow."

#### Intuition

Think of k columns with a height each. The largest height is M. The columns fill a box of size k · M. The box is full only if every column has the height M.

```text
abcca:  a 2  b 1  c 2        largest 2, box 3 * 2 = 6, length 5: a gap at b
abccab: a 2  b 2  c 2        largest 2, box 6, length 6: full
```

#### Algorithm

1. For each start, set the counters and `largest` to 0.
2. For each end: add 1 to the counter of the new letter, and set `largest` to it if it is larger.
3. If the length is `k * largest`, add 1 to the answer.

#### Why it is correct

The sum of the counters is the length. Each counter is at most `largest`, so the sum is at most `k * largest`. It is equal to that only if no counter is smaller, so if all are equal.

#### Dry run

Example 1, for the starts 1 and 4. Each entry is length / (3 · largest).

| Start | Entries | Special |
|---|---|---|
| 1 | 1/3, 2/3, **3/3**, 4/6, 5/6, **6/6**, 7/9, 8/9 | 2 |
| 4 | 1/3, 2/3, **3/3**, 4/6, 5/6 | 1 |

The starts 2 and 3 give one special substring each, with 6/6. The others give none. The sum is 5.

#### Java code

```java title="Approach 2: compare the length with the largest counter (only for small inputs)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] number = new int[26];                         // letter -> 0..k-1, in order of appearance
        Arrays.fill(number, -1);
        int k = 0;
        int[] x = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            if (number[s[i] - 'a'] < 0) number[s[i] - 'a'] = k++;
            x[i] = number[s[i] - 'a'];
        }
        System.out.println(checkLargest(x, k));
    }

    static long checkLargest(int[] x, int k) {
        long special = 0;
        for (int start = 0; start < x.length; start++) {
            int[] count = new int[k];
            int largest = 0;                                // the largest counter
            for (int end = start; end < x.length; end++) {
                largest = Math.max(largest, ++count[x[end]]);
                if (end - start + 1 == k * largest) special++;
            }
        }
        return special;
    }
}
```

#### Time complexity

**O(n²)** in every case, without the factor k. For n = 200,000 that is still 2 · 10^10 steps. I ran it with that size: it took between 20 and 53 seconds on my laptop, for 200,000 equal letters and for random letters.

#### Space complexity

**O(n + k)**, as before.

#### The bridge to the next approach

> "The check is as cheap as possible now, and it's still too slow. So I must not look at each substring. What does a special substring change? Before it, I have some counts. Behind it, every count is larger by the same number t. So if I only look at the *differences* between the letters, nothing has changed. That means: a special substring lies between two prefixes with the same differences. I can count those with a hash map in one pass."

### Approach 3: Take complete sets away and count equal prefixes (recommended)

#### What I say out loud

> "I go through the string and collect letters. Whenever I have one of each kind, I take this complete set away. What is left is my key. Two moments with the same leftovers have only complete sets between them. So the piece between them is special. For each position, I add the number of earlier positions with the same leftovers."

#### Intuition

A **prefix** is a beginning of the string. The first i letters minus the first j letters leave the letters j + 1 to i. This idea is known from [[a2-prefix-suffix|prefix sums]].

Collect the letters of `abccabab`, and remove each complete set {a, b, c}:

```text
letters read      counts a b c    sets removed    left a b c
0                 0 0 0           0               0 0 0
1  a              1 0 0           0               1 0 0
2  ab             1 1 0           0               1 1 0
3  abc            1 1 1           1               0 0 0
4  abcc           1 1 2           1               0 0 1
5  abcca          2 1 2           1               1 0 1
6  abccab         2 2 2           2               0 0 0
7  abccaba        3 2 2           2               1 0 0
8  abccabab       3 3 2           2               1 1 0
```

Now put the prefixes with equal leftovers together:

```mermaid title="Prefixes of abccabab, grouped by what is left"
flowchart LR
    K0["0 0 0"] --- P0["0 letters"]
    K0 --- P3["3 letters"]
    K0 --- P6["6 letters"]
    K1["1 0 0"] --- P1["1 letter"]
    K1 --- P7["7 letters"]
    K2["1 1 0"] --- P2["2 letters"]
    K2 --- P8["8 letters"]
    K3["0 0 1"] --- P4["4 letters"]
    K4["1 0 1"] --- P5["5 letters"]
```

Each pair inside a group is one special substring. The first group has three prefixes, so three pairs: 0–3 is `abc`, 3–6 is `cab`, and 0–6 is `abccab`. The next two groups have one pair each: 1–7 is `bccaba`, and 2–8 is `ccabab`. Together that's 5.

The pairs don't have to be listed. When a prefix arrives, it forms one pair with each earlier prefix in its group. So I only need the size of each group. A **hash map** stores it: the key is what is left, the value is the number of prefixes. (See [[a2-hashing|Hashing]].)

#### Algorithm

1. Number the letters that occur from 0 to k − 1. Set all k entries of `left` to 0.
2. Put the key 0, …, 0 into the map with the value 1, for the empty prefix.
3. For each letter: add 1 to its entry. Subtract the smallest entry from all entries.
4. Add the map's value for this key to the answer, then increase that value by 1.

The array `left` changes all the time. So a copy of it must go into the map, and the copy must be compared by its contents. The class `Key` does that.

#### Why it is correct

Let c₁, …, c_k be the counts of a prefix. The key is each count minus the smallest count.

**A special substring gives equal keys.** If it contains each letter t times, the counts at its end are c₁ + t, …, c_k + t. The smallest one has also grown by t. So all differences to the smallest are the same as before.

**Equal keys give a special substring.** Let the counts of a shorter prefix be c, with the minimum m, and those of a longer one d, with the minimum M. Equal keys mean cᵢ − m = dᵢ − M for every letter i. So dᵢ − cᵢ = M − m, and this number is the same for all letters. It is how often letter i occurs between the two prefixes. So the piece between them is special. It isn't empty, because the prefixes have different lengths.

**The program computes this key.** Before each letter, the smallest entry of `left` is 0. Adding one letter makes the smallest at most 1. Subtracting it makes it 0 again. All entries change by the same amount, so the differences stay right.

**Each pair is counted once,** at the moment when its longer prefix is read.

**The 30-second version to say to the interviewer:**

> "I describe each prefix by its letter counts minus the smallest count. If a substring has every letter t times, then all counts grow by t, and this description stays the same. In the other direction, if two prefixes have the same description, all counts differ by the same number, so the substring between them is special. So I count pairs of prefixes with equal descriptions, with a hash map, in one pass. Each step costs one look at at most 26 counters."

#### Dry run

Example 1. The map starts with the key 0 0 0 and the value 1.

| Letter | Smallest | Left a b c | Earlier prefixes with this key | Answer |
|---|---|---|---|---|
| a | 0 | 1 0 0 | 0 | 0 |
| b | 0 | 1 1 0 | 0 | 0 |
| c | 1 | 0 0 0 | 1 | 1 |
| c | 0 | 0 0 1 | 0 | 1 |
| a | 0 | 1 0 1 | 0 | 1 |
| b | 1 | 0 0 0 | 2 | 3 |
| a | 0 | 1 0 0 | 1 | 4 |
| b | 0 | 1 1 0 | 1 | 5 |

At the end the map has 5 keys for 9 prefixes.

#### Java code

```java title="Approach 3: take complete sets away and count equal prefixes (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] number = new int[26];                         // letter -> 0..k-1, in order of appearance
        Arrays.fill(number, -1);
        int k = 0;
        int[] x = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            if (number[s[i] - 'a'] < 0) number[s[i] - 'a'] = k++;
            x[i] = number[s[i] - 'a'];
        }

        int[] left = new int[k];                            // letters that are not in a complete set yet
        Map<Key, Integer> seen = new HashMap<>();           // leftover -> number of prefixes with it
        seen.put(new Key(left.clone()), 1);                 // the empty prefix
        long special = 0;
        for (int c : x) {
            left[c]++;
            int least = left[0];
            for (int v : left) least = Math.min(least, v);
            for (int i = 0; i < k; i++) left[i] -= least;   // least is 0 or 1: take one complete set away
            Key key = new Key(left.clone());
            int before = seen.getOrDefault(key, 0);
            special += before;                              // each earlier equal prefix is a starting point
            seen.put(key, before + 1);
        }
        System.out.println(special);
    }

    /** An array that is compared by its contents. */
    static final class Key {
        final int[] left;

        Key(int[] left) {
            this.left = left;
        }

        @Override
        public boolean equals(Object other) {
            return other instanceof Key && Arrays.equals(left, ((Key) other).left);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(left);
        }
    }
}
```

#### Time complexity

**O(n · k) expected**, assuming that the hash codes spread well. k ≤ 26 is the number of different letters. For each letter, the program finds the minimum, subtracts it, copies the array, computes its hash code and compares it with a found key. Each of these takes k steps. For n = 200,000 and k = 26 that is about 26 million simple steps.

In the worst case, many different keys have the same hash code. Then a lookup compares many keys, and the time can grow to O(n² · k). Strings that do this would have to be built on purpose for `Arrays.hashCode`.

On my laptop the program took about 0.1 seconds or less for 200,000 letters, including the start of the JVM (JDK 17, three runs per input).

#### Space complexity

**O(n · k)** in the worst case: up to n + 1 different keys with k numbers each. With 200,000 random letters over a–z I counted 200,001 keys. The numbers alone take 200,001 · 26 · 4 bytes, about 21 MB, and the objects of the map come on top.

#### The bridge to the next approach

> "This is exact and fast enough. The only heavy part is the key with 26 numbers. If the alphabet were very large, for example words instead of letters, this would hurt. Can a key be a single number that changes in constant time per letter?"

### Alternative: One random weight per letter

#### What I say out loud

> "Each letter gets a random weight, but I choose the last weight so that all weights together give 0. Then a complete set changes nothing. The running sum of the weights is my key. It costs one addition per letter. Two different leftovers could have the same sum by bad luck, but that's very unlikely."

#### Intuition

In Approach 3, I took complete sets away by hand. Here they vanish by themselves. With the weights a = 1, b = 100 and c = −101:

```text
letter          a    b    c     c     a     b    a    b
weight         +1 +100 -101  -101    +1  +100   +1 +100
sum         0   1  101    0  -101  -100     0    1  101
            ^             ^                 ^
            three times 0: three pairs
```

Compare this with the table of leftovers. Equal leftovers have equal sums. The sum 101 means "one a and one b".

#### Algorithm

1. Give the first k − 1 letters random weights. The last weight is the negative of their sum. Calculate modulo the prime P = 2^61 − 1, so that all numbers stay small.
2. Put the sum 0 into the map with the value 1.
3. For each letter: add its weight to the sum. Add the map's value for this sum to the answer, and increase it by 1.

#### Why it is correct

**No special substring is missed.** If each letter occurs t times, the sum changes by t times the sum of all weights, and that is 0.

**A wrong pair is very unlikely.** Let a substring contain letter i exactly eᵢ times, and not all eᵢ equal. The last weight is the negative of the others. So the sum changes by (e₁ − e_k) · w₁ + … + (e_(k−1) − e_k) · w_(k−1). At least one factor is not 0. It is smaller than P, and P is a prime. So, if all other weights are fixed, at most one value of this weight makes the change 0.

The program chooses each weight from 2^60 ≈ 1.15 · 10^18 values. There are about 2 · 10^10 substrings. If all values were equally likely, the chance of any wrong pair would be below 2 · 10^-8. (`java.util.Random` has only 48 bits of inner state, so this is an estimate and not a proof. The input can't be prepared for unknown weights.)

#### Dry run

Example 1, run with the fixed weights 1, 100, −101. In the program, −101 is stored as P − 101.

| Letter | Sum | Earlier prefixes with this sum | Answer |
|---|---|---|---|
| a | 1 | 0 | 0 |
| b | 101 | 0 | 0 |
| c | 0 | 1 | 1 |
| c | −101 | 0 | 1 |
| a | −100 | 0 | 1 |
| b | 0 | 2 | 3 |
| a | 1 | 1 | 4 |
| b | 101 | 1 | 5 |

#### Java code

```java title="Alternative: one random weight per letter"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.Random;

public class Main {
    static final long P = (1L << 61) - 1;                   // a prime number

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] number = new int[26];                         // letter -> 0..k-1, in order of appearance
        Arrays.fill(number, -1);
        int k = 0;
        int[] x = new int[s.length];
        for (int i = 0; i < s.length; i++) {
            if (number[s[i] - 'a'] < 0) number[s[i] - 'a'] = k++;
            x[i] = number[s[i] - 'a'];
        }

        Random random = new Random();
        long[] weight = new long[k];
        long rest = 0;                                      // sum of the weights before the last one
        for (int c = 0; c < k - 1; c++) {
            weight[c] = random.nextLong() >>> 4;            // different in every run, always below P
            rest = (rest + weight[c]) % P;
        }
        weight[k - 1] = (P - rest) % P;                     // one letter of each kind has the sum 0

        Map<Long, Integer> seen = new HashMap<>();          // sum of weights -> number of prefixes with it
        seen.put(0L, 1);                                    // the empty prefix
        long special = 0, sum = 0;
        for (int c : x) {
            sum = (sum + weight[c]) % P;
            int before = seen.getOrDefault(sum, 0);
            special += before;
            seen.put(sum, before + 1);
        }
        System.out.println(special);
    }
}
```

#### Time complexity

**O(n + k) expected**: one addition and two map operations per letter. In the worst case for the hash map, a lookup is slower. In modern Java, a bucket with many `Long` keys is turned into a balanced tree, so a lookup then costs about O(log n). That is how the implementation behaves, not a promise of the interface.

#### Space complexity

**O(n + k)**: up to n + 1 `Long` keys.

## 5. Comparison table

n = length of the string, k = number of different letters in it (at most 26).

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Count every substring | O(n² · k) | O(n² · k) | O(n + k) |
| 2. Length and largest counter | O(n²) | O(n²) | O(n + k) |
| 3. Leftovers in a hash map | O(n · k), if hash codes spread well | O(n² · k) | O(n · k) |
| Alternative: random weights | O(n + k), if hash codes spread well | O(n log n) with tree buckets; wrong with a tiny probability | O(n + k) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Count every substring | The definition as a program | 2 · 10^10 substrings, times k | As a reference for tests |
| 2. Length and largest counter | A nice check in one step | Still every substring | For strings of a few thousand letters |
| 3. Leftovers in a hash map | Always right; the key can be explained with a picture | 26 numbers per key | The answer in an interview |
| Alternative: random weights | One number per key, any alphabet size | Not certain | If k is large |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell it as the story of complete sets that are taken away. Show the table for a small string, then write the code.

**Is it optimal?** In the worst case, every correct program must look at essentially every letter, so Ω(n) is a lower bound. Approach 3 needs at most 26 times that, and this factor doesn't grow with n. For a fixed alphabet it is linear.

**When another one is better in practice:** with thousands of different symbols, a key with k numbers is too expensive. Then the random weights win.

**Where to stop:** after Approach 3. Mention the weights in two sentences if the interviewer asks about the factor k.

## 7. Interview script: code it and test it

### What I say while coding

> "First I number the letters that occur. k is their number. Letters that don't occur get no counter. That's important, because their counter would always be 0 and would never let me take a set away."

> "The map starts with the empty prefix. Without it, I'd lose all special substrings that begin at the first letter."

> "Java compares arrays by identity, not by content. So I wrap the array in a small class with `equals` and `hashCode`."

> "I put a copy into the map, because I go on changing `left`."

> "First look up, then store. Otherwise a prefix would form a pair with itself."

> "The answer is a `long`. The number of prefixes per key is at most 200,001, so the values can be `Integer`."

### Testing out loud

**A normal case, Example 1:** the keys are 100, 110, 000, 001, 101, 000, 100, 110. The pairs add up to 0, 0, 1, 1, 1, 3, 4, 5. It prints `5`. Correct.

**One letter, `a`:** k is 1. The entry becomes 1, the smallest is 1, and it goes back to 0. That key is in the map once. It prints `1`. Correct.

**Only one kind of letter, `aaaa`:** the key is always 0. I add 1, 2, 3 and 4. It prints `10`. Correct.

**All letters different, `abc`:** the keys are 100, 110, 000. Only the last one was there before. It prints `1`. Correct.

**A rare letter at the end, `aaab`:** the keys are 10, 20, 30 and then 20. Prefix 2 and prefix 4 agree. The piece between them is `ab`. It prints `1`. Correct.

**The largest answer, 200,000 times `a`:** the sum 1 + 2 + … + 200,000 is 20,000,100,000. It prints `20000100000`. Correct, and larger than the limit of `int`.

**Official tests:** the site stores 2 small CSES tests for this problem, `a` and `adadad`. All programs on this page pass them. As that is little, I compared all programs with a count over all substrings: for every string over `a` and `b` with up to 9 letters, over `a`, `b` and `c` with up to 7, and for random ones. Long strings, up to 200,000 letters, were compared with a second reference that sorts the prefixes and uses no hashing. Approaches 1 and 2 got only strings of up to 3,000 letters.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Which letters count, one kind of letter, size of the answer |
| Direct solution | 4 min | Counters per start, cost |
| Faster check | 3 min | Length and largest counter; still n² |
| From substrings to prefixes | 10 min | What a special substring changes, the leftovers |
| Code | 9 min | Numbering, `Key`, the map |
| Test | 5 min | Example, `aaaa`, `aaab` |
| Challenges and follow-ups | 7 min | Both directions of the proof, random weights |
| Reserve | 2 min | |

**Where the time should go:** into the step from "all counts grew by t" to "the differences are the same". After that, it is a known counting pattern.

**If you get stuck:**

1. Solve the case with two letters first. There, one number is enough: the count of a minus the count of b. Count prefixes with equal numbers.
2. Then ask what replaces this one number for three letters. It is the pair of differences.
3. If the class `Key` causes trouble, build a text such as `1,0,3,` and use it as the key. It's slower, but short and right.

## 9. Interviewer challenges

### About the idea

#### Why is the minimum the right thing to subtract? Could you subtract something else?

**What they are testing:** whether you see what the key must do.

**How to reason:** the key must stay the same if all counts grow by t, and it must show every other change.

**What I say:** "Anything that grows by t when all counts grow by t would work. For example the count of the first letter. Then the key is the list of differences to this letter, and some entries can be negative. I take the minimum because it has a meaning: it's the number of complete sets."

**Nuance:** subtracting the average would work as well, but it leads to fractions. The sum of all counts, for example, would not work, because it grows by k · t.

#### Can you do it with a sliding window?

**What they are testing:** whether you know when a sliding window is allowed.

**How to reason:** a window needs a rule such as "if it's too much now, a longer one is also too much".

**What I say:** "I don't see how. A substring can be not special, then special, and then not special again while I extend it. For the start 1 in the example that happens at the lengths 3 and 6. So there is no moment at which I know that I can move the left end for good."

**Nuance:** if the length were fixed, a sliding window would work well: update two counters per step.

### About the code

#### What happens if two keys have the same hash code?

**What they are testing:** the difference between a hash code and equality.

**How to reason:** look at what `HashMap` does after it has found the bucket.

**What I say:** "In Approach 3 nothing goes wrong. The map compares the found key with `equals`, and this looks at all entries. It only costs time. In the version with random weights it's different: there the sum itself is the key. If two different leftovers have the same sum, the answer is wrong. That's why I need large random weights there."

**Nuance:** so one version is always right but may be slow on bad luck. The other one is fast but may be wrong on bad luck.

## 10. Follow-up questions the interviewer might ask

**"Find the length of the longest special substring."**
Store for each key the position where it was seen first. For each position, the candidate is the distance to it. O(n · k) expected time, O(n · k) space.

**"Only some letters must occur equally often, and the others may occur as they like."**
Keep counters for those letters only. A substring without any of them then has the count 0 for each. Ask whether it should count. O(n · k) expected time, with k the number of chosen letters.

**"The letter a must occur twice as often as each other letter."**
A complete set now contains two a's and one of each other letter. Take such a set away as soon as it is complete. In the counts, compare half the number of a's with the others: to stay with whole numbers, use the count of a minus twice the count of another letter, and the usual differences for the rest. O(n · k) expected time.

**"The symbols are not letters but up to 200,000 different words."**
Use the random weights. O(n + k) expected time, besides reading the words, and O(n + k) space.

**"I add letters at the end and want the current answer after each one."**
If it's known from the start which letters belong to the alphabet, the program already does this. If a new letter can appear, all earlier keys change their meaning: every substring without this letter stops being special. Then the count must start again from the prefixes of the new alphabet. With at most 26 letters this happens at most 26 times, so O(26 · n · k) expected time in total, and O(n · k) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Looking only at the letters of the substring.** If two letters are compared only when both occur, Example 1 gives 22 instead of 5 (verified). The letters of the whole string decide.
- **Checking only the length.** A length that is a multiple of k isn't enough. Example 1 gives 9 instead of 5 (verified).
- **Using all 26 letters.** Then the smallest count is always 0, no set is ever taken away, and Example 1 gives 0 (verified).
- **Staying with substrings.** Each trick for a faster check leaves 2 · 10^10 substrings. The step to prefixes is needed.

### Implementation mistakes

> [!MISTAKE] Forgetting the empty prefix
> Without the first entry in the map, Example 1 gives `3` instead of `5` (verified). The substrings `abc` and `abccab`, which begin at the first letter, are missing.

- **Using `int[]` as the key.** With `Map<int[], Integer>`, no two arrays are equal, and Example 1 gives 0 (verified).
- **Storing `left` itself instead of a copy.** All keys in the map then share one array that keeps changing. Example 1 still prints 5 (verified), by luck: the map remembers the old hash codes, and equal contents are always found. It would fail as soon as two different keys had the same hash code. Never change a key that is in a map.
- **An `int` answer.** 200,000 equal letters give `-1474736480` (verified).
- **A text key without separators.** 1, 21, 0 and 12, 1, 0 both become `1210`. For 12 times `a`, 32 times `b` and 11 times `c`, the program from the revision card then prints 1 instead of 0 (verified).
- **Small weights such as 1, 2, 3 in the alternative.** With the weights 1, 2 and −3, `abaaac` gives 1 instead of 0 (verified): in `aaac`, three a's and one c cancel out.

## 12. Pattern recognition

**The pattern:** count substrings with a property by counting pairs of prefixes with the same normal form. The normal form keeps what matters and drops what is allowed to change.

**Signals in the problem statement:**

- "Count the substrings (or subarrays) such that …", with n around 10^5.
- The property is about counts or sums, so it can be written as a difference of two prefixes.
- "Equally often" or "the same number of".
- Making a substring longer can destroy the property and restore it later.

**Related problems in this list:**

- [[cses-subarray-sums-ii|Subarray Sums II]]: the prefix sum itself is the key.
- [[cses-subarray-divisibility|Subarray Divisibility]]: the key is the remainder of the prefix sum.
- [[nc-subarray-sum-equals-k|Subarray Sum Equals K]]: the same counting with a map.
- [[nc-group-anagrams|Group Anagrams]]: letter counts as a key, for whole words.
- [[cses-string-matching|String Matching]]: random numbers as a short name for a long object.

**Takeaway:** ask what a good substring leaves unchanged. That is your key.

## 13. 60-second revision card

**Key insight:** a special substring adds the same number to every letter count. So the counts minus their minimum are equal before and after it.

**Invariant:** after each letter, `left` holds the counts without complete sets, and the map holds how many prefixes so far had each key.

**Complexity:** O(n · k) expected time, O(n · k) space, with k ≤ 26 different letters.

**Code skeleton** (with a text as key, which is shorter to write):

```java title="Special Substrings with leftovers as keys"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        char[] s = in.readLine().toCharArray();
        int[] number = new int[26], x = new int[s.length];
        int k = 0;
        for (int i = 0; i < s.length; i++) {
            if (number[s[i] - 'a'] == 0) number[s[i] - 'a'] = ++k;
            x[i] = number[s[i] - 'a'] - 1;
        }
        int[] left = new int[k];
        Map<String, Integer> seen = new HashMap<>();
        seen.put(key(left), 1);
        long special = 0;
        for (int c : x) {
            left[c]++;
            int least = left[0];
            for (int v : left) least = Math.min(least, v);
            for (int i = 0; i < k; i++) left[i] -= least;
            int before = seen.getOrDefault(key(left), 0);
            special += before;
            seen.put(key(left), before + 1);
        }
        System.out.println(special);
    }

    static String key(int[] left) {
        StringBuilder text = new StringBuilder();
        for (int v : left) text.append(v).append(',');      // the comma keeps 1,12 and 11,2 apart
        return text.toString();
    }
}
```

**Main traps:**

- Only letters that occur in the string get a counter.
- The empty prefix belongs into the map.
- Copy the array, and compare keys by content.
- The answer needs `long`.

**What to say in one breath:** "I collect letters and take away every complete set. What is left describes the prefix. If two prefixes have the same leftovers, there are only complete sets between them, so that substring is special, and the other way round. So I count, for each prefix, the earlier prefixes with the same leftovers, using a hash map that starts with the empty prefix."
