---
problemId: cses-k-th-highest-score
title: K-th Highest Score
source: cses
sourceUrl: https://cses.fi/problemset/task/3305
difficulty: hard
patterns: [interactive, binary-search, two-sorted-arrays, partition]
relatedLessons: [a3-binary-search, a3-lower-upper-bounds, a3-binary-search-on-answer, a4-merge-lists, a14-deriving-optimization, a14-edge-cases]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

n coders from Finland and n coders from Sweden took part in a contest. All 2n scores are different. Each country has a ranking list of its own coders, from the highest score down. You want the k-th highest score of the whole contest.

You cannot see the lists. Your program may ask for one entry at a time: "What is the i-th highest score of Finland?" or the same for Sweden. At most 100 such questions are allowed.

This is an **interactive** problem: the program first reads n and k, then prints a question, reads the answer, prints the next question, and so on.

| Your program prints | Meaning | The judge answers |
|---|---|---|
| `F i`, with 1 ≤ i ≤ n | "The i-th highest score of Finland?" | that score |
| `S i`, with 1 ≤ i ≤ n | "The i-th highest score of Sweden?" | that score |
| `! s` | "The k-th highest score of the contest is s." | nothing; your program must end |

**Example 1** (the conversation from the CSES statement, n = 3 and k = 1)

```text
program      judge
             3 1
F 1          9
S 1          8
! 9
```

The lists are Finland 9, 4, 3 and Sweden 8, 6, 1. The highest score of all must be the highest of its own country, so it is the larger one of 9 and 8.

**Example 2** (an extra example, n = 5 and k = 6)

- Finland: 90, 70, 65, 40, 20. Sweden: 85, 80, 60, 30, 10.
- All together, from the top: 90, 85, 80, 70, 65, **60**, 40, 30, 20, 10.
- The 6th highest score is 60, so the report is `! 60`.

**What the problem statement guarantees and requires**

- 1 ≤ n ≤ 10^5 and 1 ≤ k ≤ 2n.
- Every score is between 1 and 10^9, and all scores are different.
- At most 100 questions of the two kinds together. The report is not a question.
- Every line ends with a line break, and the output must be **flushed** after each line (sent out at once instead of waiting in a buffer).
- The program ends after its report. Time limit: 1 second.

## 2. Practice first: try it before reading on

Stop here if you have not solved this yet. The code is short. The indices at the ends of the lists are where most attempts fail.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the two lists of Example 2 on paper and cover them. Uncover one entry at a time and count how many you need for k = 6.
3. Suppose that you know the 3rd of Finland and the 3rd of Sweden. What does the comparison tell you about the 6 highest scores?
4. Write the program. Test k = 1, k = 2n, and lists where every Finn is better than every Swede.
5. Count the questions for n = 100,000.

Open a hint only after five minutes without progress. After each hint, close it and try again.

> [!HINT] Hint 1: a small nudge
> The k highest scores consist of the first few entries of one list and the first few entries of the other one. How many numbers do you need to describe this group?

> [!HINT] Hint 2: the kind of tool you need
> Suppose that you guess how many of the k best coders are Finnish. Two questions are enough to find out whether the guess is too small. Then the range of possible guesses can be halved again and again.

> [!HINT] Hint 3: almost the whole plan
> Guess `mid` Finns, so k − mid Swedes. Compare the next Finn, `F mid+1`, with the last Swede you took, `S k-mid`. If the Finn has the higher score, more Finns are needed. Otherwise `mid` Finns are enough. The number of Finns lies between max(0, k − n) and min(k, n). At the end, the answer is the lower one of the two last scores taken.

**Check yourself before revealing the walkthrough**

- [ ] My program never asks for entry 0 or entry n + 1, for any k
- [ ] It works when all k best coders come from one country
- [ ] It asks at most 100 questions for n = 100,000 and any k
- [ ] I can say why only two entries have to be compared to test a guess
- [ ] It flushes after every line

## 3. Interview script: understand the problem (≈3 min)

**Me:** Two lists of n scores, each sorted from high to low. I can look up single entries, at most 100, and I need the k-th highest of all 2n.

**Interviewer:** Right.

**Me:** Position 1 is the highest, so larger positions mean lower scores. I have to be careful with that direction. And the scores are all different, also between the countries?

**Interviewer:** Yes, every coder has a distinct score.

**Me:** If I took the best ones one after the other, I'd need about k questions, and k can be 200,000. With 100 questions I can afford a few binary searches: one over 100,000 entries takes 17.

**Interviewer:** What is the relation between the two lists?

**Me:** None that I know. Finland's best could be worse than Sweden's worst. Let me do the example, k = 6. If the six best contain 3 Finns, they are 90, 70, 65, and then there are 3 Swedes: 85, 80, 60. Is that right? The next Finn has 40, which is below 60. The next Swede has 30, below 65. So nobody outside is better than somebody inside. The 6th is the worst inside, 60.

**Interviewer:** You checked two comparisons. Remember that.

**Me:** One more: k can be larger than n?

**Interviewer:** Up to 2n.

**Me:** Then the k best must contain at least k − n Finns, because there are only n Swedes. That will matter for the indices.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ n ≤ 10^5 | Reading a list completely is impossible with 100 questions. |
| 1 ≤ k ≤ 2n | k can be larger than one whole list. The number of Finns among the best k lies between max(0, k − n) and min(k, n). |
| At most 100 questions | The real limit. One binary search over 10^5 entries costs 17 questions. About five such searches fit, but not 17 nested ones. |
| All scores are different | "Higher" is always decided, and the k-th highest score is unique. |
| Scores from 1 to 10^9 | They fit into `int`. The value 0 can stand for "nobody". |
| `F i` and `S i` need 1 ≤ i ≤ n | Asking for entry 0 or n + 1 is an error. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Entry 1 is the highest score of a country | Going to the right in a list means going down. |
| Both kinds of questions count together | One comparison between the countries costs two questions. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The scores do not change during the conversation | I may combine answers from different moments. |

### Edge cases I will keep in mind

- k = 1: the best of all. No Swede or no Finn may be in the group.
- k = 2n: the worst of all. Everybody is in the group.
- n = 1: one coder per country, k = 1 or 2.
- All Finns are better than all Swedes, and the other way round, with k = n: one list contributes nothing.
- k larger than n, with one list used up completely.

## 4. Think out loud: from first idea to best solution

> "Every look into a list costs one question. So I count questions, and the limit is 100."

Every rung uses the same helper `score(country, i)`: it prints the question, flushes, and returns the number. In the Run panel, the hidden data are three lines: `k = 6`, then `finland = [90, 70, 65, 40, 20]` and `sweden = [85, 80, 60, 30, 10]`.

### Approach 1: Merge from the top (too many questions)

#### What I say out loud

> "The best of all is the first entry of one of the lists. I compare the two fronts, take the higher one, and look at the next entry of that country. After k rounds I have the k-th highest."

#### Intuition

Two queues of people, each with the best in front. The next one to be called is always at the front of one of the queues. This is the [[a4-merge-lists|merge]] step of merge sort, stopped after k entries.

#### Algorithm

1. Ask for `F 1` and `S 1`.
2. Repeat k − 1 times: take the higher front, and ask for the next entry of its country. If that list is used up, use the score 0.
3. The higher one of the two fronts is the k-th highest score.

#### Why it is correct

Before each round, everything already taken is higher than everything left, and the highest score that is left is at one of the fronts, because both lists fall. So k − 1 rounds remove exactly the k − 1 highest scores. The best of the rest is the k-th. The score 0 is below every real score, so a used-up list is never chosen as long as the other one still has entries.

#### Dry run

Finland 90, 70, 65, 40, 20; Sweden 85, 80, 60, 30, 10; k = 6:

| Round | Front of F | Front of S | Taken | Next question |
|---|---|---|---|---|
| 1 | 90 | 85 | 90 | `F 2` → 70 |
| 2 | 70 | 85 | 85 | `S 2` → 80 |
| 3 | 70 | 80 | 80 | `S 3` → 60 |
| 4 | 70 | 60 | 70 | `F 3` → 65 |
| 5 | 65 | 60 | 65 | `F 4` → 40 |
| end | 40 | 60 | – | the higher front is 60 |

Seven questions: two at the start and one per round.

#### Java code

```java title="Approach 1: merge from the top (breaks the limit for k > 99)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        System.out.println("! " + mergeFromTheTop(n, k));
        System.out.flush();
    }

    static int mergeFromTheTop(int n, int k) throws IOException {
        int f = 1;                               // the best Finnish score not taken yet
        int s = 1;                               // the best Swedish score not taken yet
        int scoreF = score('F', 1);
        int scoreS = score('S', 1);
        for (int place = 1; place < k; place++) {
            if (scoreF > scoreS) {
                f++;
                scoreF = f <= n ? score('F', f) : 0;   // 0 is below every real score
            } else {
                s++;
                scoreS = s <= n ? score('S', s) : 0;
            }
        }
        return Math.max(scoreF, scoreS);
    }

    /** Asks the judge for the i-th highest score of country 'F' or 'S'. */
    static int score(char country, int i) throws IOException {
        System.out.println(country + " " + i);
        System.out.flush();                      // without this the judge may never see the question
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(k) questions**: k + 1 as long as no list is used up. For k = 100 that is already 101. For n = 100,000 and k = 200,000 it is 200,000.

#### Space complexity

**O(1) auxiliary**: two positions and two scores.

#### The bridge to the next approach

> "The merge finds all of the k best in order, but I need only the last one. Take one score, for example Finland's 3rd. What is its place in the whole contest? In Finland it is 3rd, so I need the number of Swedes who are better. Sweden's list is sorted, so a binary search finds that number with 17 questions. And if I can compute the place of any score, I can search for the one with place k."

### Approach 2: Search for the score with place k (too many questions)

#### What I say out loud

> "I do a binary search in Finland's list. For the score in the middle I compute its place: its position in Finland plus the number of better Swedes, found with a second binary search. If the place is k, I'm done. If it is smaller than k, I go further down the list, otherwise up. If no Finnish score has place k, the answer is Swedish, and I do the same with the countries exchanged."

#### Intuition

The places in one country's list only grow: the next Finn is behind the previous one in Finland, and at least as many Swedes are better.

```text
 position in F     1    2    3    4    5
 score            90   70   65   40   20
 better Swedes     0    2    2    3    4
 place             1    4    5    7    9
```

Notice the gaps. Place 6 does not appear, so the 6th highest score belongs to Sweden. The outer search ends without a hit, and the second one, in Sweden's list, finds it.

#### Algorithm

1. `findIn(own, other)`: binary search over the positions 1 to min(k, n) of `own`.
   1. Ask for the score x in the middle.
   2. Count the scores of `other` that are higher than x, with a [[a3-lower-upper-bounds|binary search]] for the border between "higher than x" and "lower than x".
   3. Place = position + count. Equal to k: return x. Smaller: continue to the right. Larger: continue to the left.
2. Try Finland first, then Sweden.

#### Why it is correct

The place of x is 1 plus the number of better scores: position − 1 in its own country, plus the count in the other one. So the formula is right. The places in a list are strictly increasing, therefore the binary search finds place k if it is there. Exactly one of all 2n scores has place k, so one of the two searches succeeds. A coder at a position above k has at least k better ones in the own country, so the search may stop at min(k, n).

#### Dry run

The same lists, k = 6:

| List | lo | hi | mid | Score | Better in the other list | Place | Decision |
|---|---|---|---|---|---|---|---|
| F | 1 | 5 | 3 | 65 | 2 (`S 3` = 60, `S 2` = 80) | 5 | too good: lo = 4 |
| F | 4 | 5 | 4 | 40 | 3 (`S 3`, `S 5`, `S 4`) | 7 | too low: hi = 3, empty |
| S | 1 | 5 | 3 | 60 | 3 (`F 3`, `F 5`, `F 4`) | 6 | found: 60 |

Eleven questions for ten scores. The method is not made for tiny lists.

#### Java code

```java title="Approach 2: search for the score with place k (breaks the limit)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        System.out.println("! " + searchByRank(n, k));
        System.out.flush();
    }

    static int searchByRank(int n, int k) throws IOException {
        int answer = findIn('F', 'S', n, k);
        return answer > 0 ? answer : findIn('S', 'F', n, k);
    }

    /** The k-th highest score if it belongs to country own, otherwise 0. */
    static int findIn(char own, char other, int n, int k) throws IOException {
        int lo = 1;
        int hi = Math.min(k, n);
        while (lo <= hi) {
            int mid = lo + (hi - lo) / 2;
            int x = score(own, mid);
            int place = mid + countHigher(other, n, x);   // the place of x in the contest
            if (place == k) return x;
            if (place < k) lo = mid + 1;
            else hi = mid - 1;
        }
        return 0;
    }

    /** How many scores of the country are higher than x. */
    static int countHigher(char country, int n, int x) throws IOException {
        int lo = 0;
        int hi = n;
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;
            if (score(country, mid + 1) > x) lo = mid + 1;
            else hi = mid;
        }
        return lo;
    }

    /** Asks the judge for the i-th highest score of country 'F' or 'S'. */
    static int score(char country, int i) throws IOException {
        System.out.println(country + " " + i);
        System.out.flush();                      // without this the judge may never see the question
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(log² n) questions.** An outer search over 100,000 positions takes at most 17 steps. Each step asks one question for the score and at most 17 for the count. Two outer searches give at most 2 · 17 · 18 = 612. The largest number I saw with n = 100,000 was 606.

#### Space complexity

**O(1) auxiliary**.

#### The bridge to the next approach

> "Six hundred is a lot better than 200,000, but still six times too many. The inner search is the expensive part: it finds out *exactly* how many Swedes are better. Do I need the exact number? For a score to have place k, the number of better Swedes must be one particular number: k minus its position. So I can go to that place in Sweden's list directly and check with one look. No inner search."

### Approach 3: Guess how many of the best k are Finnish (recommended)

#### What I say out loud

> "The k best are the first i Finns and the first k minus i Swedes, for some i. I search for i. For a guess, I compare the first Finn who is left out with the last Swede who is in. If that Finn is better, the group is wrong and needs more Finns. If not, the guess has enough Finns. That is two questions per step."

#### Intuition

Cut both lists so that k scores are above the cuts:

```text
 guess: 2 Finns and 4 Swedes           guess: 3 Finns and 3 Swedes

 F  90 70 | 65 40 20                   F  90 70 65 | 40 20
 S  85 80 60 30 | 10                   S  85 80 60 | 30 10

 65 is outside, 30 is inside:          40 is outside, 60 is inside: fine
 65 > 30, so take more Finns           30 is outside, 65 is inside: fine
```

The right cut is the one where nobody outside is better than somebody inside. Because the lists are sorted, only the four scores next to the cuts matter.

With more Finns in the group, two things happen: the next Finn gets worse, and the last Swede in the group gets better. So "the next Finn beats the last Swede" is true for small guesses and becomes false at some point, for good. That is a border, and a border can be found by [[a3-binary-search-on-answer|binary search on the answer]].

#### Algorithm

1. `lo = max(0, k − n)`, `hi = min(k, n)`: the possible numbers of Finns.
2. While `lo < hi`:
   1. `mid` = the middle, rounded down.
   2. If the score of `F mid+1` is higher than the score of `S k-mid`, set `lo = mid + 1`. Otherwise set `hi = mid`.
3. Now `lo` Finns and k − `lo` Swedes are the k best. The answer is the lower one of `F lo` and `S k-lo`. If one of the two numbers is 0, that country has nobody in the group, and only the other score counts.

#### Why it is correct

Let i* be the true number of Finns among the k best.

- **If `mid < i*`:** the group with `mid` Finns has too few of them, so Finn number `mid + 1` belongs to the k best. It has too many Swedes, so Swede number k − `mid` does not belong to them. Hence the Finn is better, and the program sets `lo = mid + 1 ≤ i*`.
- **If `mid ≥ i*`:** Finn number `mid + 1` does not belong to the k best, and Swede number k − `mid` does. Hence the Swede is better, and the program sets `hi = mid ≥ i*`.

So `lo ≤ i* ≤ hi` always holds, the range shrinks in each step, and at the end `lo = i*`.

**The answer:** the k-th highest score is the lowest one inside the group. That is the last Finn or the last Swede of the group, whichever is lower.

**All questions are legal.** Inside the loop, `lo ≤ mid < hi`. So `mid + 1 ≤ hi ≤ n`, and `k − mid ≥ k − hi + 1 ≥ 1`. Also `mid ≥ lo ≥ k − n`, so `k − mid ≤ n`. No special case is needed.

**The 25-second version to say to the interviewer:**

> "The top k is a prefix of each list. I binary search the length of the Finnish prefix. If the first Finn outside beats the last Swede inside, I need more Finns, otherwise I have enough. Each step costs two questions, and there are at most 17 steps. The answer is the lower one of the two last scores inside. That makes at most 36 questions."

#### Dry run

The same lists, k = 6, n = 5. The start is `lo = max(0, 1) = 1` and `hi = min(6, 5) = 5`.

| lo | hi | mid | Group | Next Finn | Last Swede inside | Decision |
|---|---|---|---|---|---|---|
| 1 | 5 | 3 | 3 F + 3 S | `F 4` = 40 | `S 3` = 60 | 40 < 60: enough Finns, hi = 3 |
| 1 | 3 | 2 | 2 F + 4 S | `F 3` = 65 | `S 4` = 30 | 65 > 30: more Finns, lo = 3 |
| 3 | 3 | – | 3 F + 3 S | – | – | the last ones inside: `F 3` = 65, `S 3` = 60 |

The lower one of 65 and 60 is 60. Six questions.

#### Java code

```java title="Approach 3: guess how many of the best k are Finnish (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        System.out.println("! " + findSplit(n, k));
        System.out.flush();
    }

    static int findSplit(int n, int k) throws IOException {
        int lo = Math.max(0, k - n);             // Sweden has only n coders for the other places
        int hi = Math.min(k, n);                 // lo <= number of Finns in the top k <= hi
        while (lo < hi) {
            int mid = lo + (hi - lo) / 2;        // try mid Finns and k - mid Swedes
            if (score('F', mid + 1) > score('S', k - mid)) {
                lo = mid + 1;                    // the next Finn beats a Swede we took
            } else {
                hi = mid;                        // mid Finns are enough
            }
        }
        int answer = Integer.MAX_VALUE;          // the lower of the two last scores taken
        if (lo > 0) answer = score('F', lo);
        if (lo < k) answer = Math.min(answer, score('S', k - lo));
        return answer;
    }

    /** Asks the judge for the i-th highest score of country 'F' or 'S'. */
    static int score(char country, int i) throws IOException {
        System.out.println(country + " " + i);
        System.out.flush();                      // without this the judge may never see the question
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(log(min(k, 2n − k))) questions.** The range has at most min(k, 2n − k) + 1 ≤ 100,001 candidates, so there are at most 17 steps with two questions each, plus at most two for the answer: **36 questions**. The limit of 100 is far away. The largest number I measured was 36.

#### Space complexity

**O(1) auxiliary**: a few integers.

#### The bridge to the next approach

> "This is the answer I would give. There is a second well-known way that looks at the problem from the other side: instead of guessing the group, I throw away scores that are certainly among the best k but not the k-th."

### Alternative: Drop half of k in each round

#### What I say out loud

> "I compare the entries at position k/2 of both lists. Take the country with the higher one: its first k/2 coders are all better than the k-th place. So I drop them, reduce k by that number, and repeat with the shorter list. When k is 1, the answer is the higher front."

#### Intuition

With k = 6, look at the third entries: 65 for Finland and 60 for Sweden. Finland's is higher. Could 65 be the 6th highest of all? Better than 65 are the two Finns before it and at most two Swedes, since the third Swede is worse. So 65 has at most place 5. The first three Finns are safely above the place we look for, and they can go.

```mermaid title="The rounds for k = 6"
flowchart TD
    A["k = 6: F 3 = 65 beats S 3 = 60"] -->|"drop 3 Finns"| B["k = 3: S 1 = 85 beats F 4 = 40"]
    B -->|"drop 1 Swede"| C["k = 2: S 2 = 80 beats F 4 = 40"]
    C -->|"drop 1 Swede"| D["k = 1: fronts F 4 = 40 and S 3 = 60"]
    D --> E["answer 60"]
```

Notice that k always says which place we look for *among the scores that are left*.

#### Algorithm

1. f = s = 0: the numbers of dropped scores.
2. If one list is used up, the answer is entry k of the rest of the other one.
3. If k = 1, the answer is the higher one of the two fronts.
4. Otherwise look at the entry k/2 steps further in both lists, or at the last entry if a list is shorter. Drop these entries from the list whose score is higher, reduce k by their number, and go back to step 2.

#### Why it is correct

Let the steps be p for Finland and q for Sweden, both at most k/2, so p + q ≤ k. Suppose that Finland's entry at step p is higher than Sweden's at step q. Then better than this Finnish entry are the p − 1 Finns before it and at most q − 1 Swedes. That is at most p + q − 2 ≤ k − 2 scores, so its place is at most k − 1. The dropped scores are all above the k-th highest. After dropping p of them, the wanted score has place k − p among the rest. With Sweden higher, the argument is the same with the roles exchanged.

#### Dry run

The same lists, k = 6:

| k | Dropped F | Dropped S | Questions | Decision |
|---|---|---|---|---|
| 6 | 0 | 0 | `F 3` = 65, `S 3` = 60 | drop 3 Finns |
| 3 | 3 | 0 | `F 4` = 40, `S 1` = 85 | drop 1 Swede |
| 2 | 3 | 1 | `F 4` = 40, `S 2` = 80 | drop 1 Swede |
| 1 | 3 | 2 | `F 4` = 40, `S 3` = 60 | k = 1: the higher front is 60 |

Eight questions.

#### Java code

```java title="Alternative: drop half of k in each round"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static BufferedReader in;

    public static void main(String[] args) throws IOException {
        in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken());
        int k = Integer.parseInt(st.nextToken());
        System.out.println("! " + dropHalves(n, k));
        System.out.flush();
    }

    static int dropHalves(int n, int k) throws IOException {
        int f = 0;                               // Finnish scores dropped from the top
        int s = 0;                               // Swedish scores dropped from the top
        while (true) {                           // looking for the k-th highest of the rest
            if (f == n) return score('S', s + k);
            if (s == n) return score('F', f + k);
            if (k == 1) return Math.max(score('F', f + 1), score('S', s + 1));
            int stepF = Math.min(k / 2, n - f);
            int stepS = Math.min(k / 2, n - s);
            if (score('F', f + stepF) > score('S', s + stepS)) {
                f += stepF;                      // these are all above the k-th
                k -= stepF;
            } else {
                s += stepS;
                k -= stepS;
            }
        }
    }

    /** Asks the judge for the i-th highest score of country 'F' or 'S'. */
    static int score(char country, int i) throws IOException {
        System.out.println(country + " " + i);
        System.out.flush();                      // without this the judge may never see the question
        return Integer.parseInt(in.readLine().trim());
    }
}
```

#### Time complexity

**O(log k) questions.** Each round changes k into k − k/2, that is half of k, rounded up, as long as both lists are long enough. If one list has fewer than k/2 entries left, either k is halved as usual by dropping from the other list, or the short list is dropped completely and one more question gives the answer. For k = 200,000 there are at most 18 rounds with two questions and two more at the end: at most **38**, which I also measured.

#### Space complexity

**O(1) auxiliary**.

## 5. Comparison table

The cost that counts is the number of questions. Nothing is random, so "expected" means a typical input; the bounds are the same.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Merge from the top | O(k): k + 1 questions | O(k): 200,000 questions | O(1) |
| 2. Search by place | O(log² n) | O(log² n): at most 612 questions | O(1) |
| 3. Guess the number of Finns | O(log n) | O(log n): at most 36 questions | O(1) |
| Alternative: drop half of k | O(log k) | O(log k): at most 38 questions | O(1) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Merge from the top | Easy; gives all k best in order | Breaks the limit for k > 99 | When k is small, or the whole order is wanted |
| 2. Search by place | Built from two standard searches | Six times too many questions | When the place of a *given* score is asked |
| 3. Guess the number of Finns | One loop, no special cases, a short proof | The bounds of the search need care | The answer to give |
| Alternative: drop half of k | Works without the idea of a cut; also for lists of different lengths | Special cases for used-up lists | When this view is easier for you to explain |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** the search for the number of Finns (Approach 3). With the right start values for `lo` and `hi`, no index can leave the lists, and that removes the usual source of errors.

**Is it optimal?** I can show that the growth is right. Take k = n and suppose that the program only learned, for each comparison between the two lists, who is better. The number of Finns among the best n can be 0, 1, …, n, and the program must find out which one, because the answer depends on it. That needs at least log₂(n + 1) comparisons. The answers here are whole scores and not only comparisons, so this is an argument for comparison-based programs, not for all of them.

**When to stop:** at 36 of 100 questions. Remembering old answers could save the last one or two questions, since `F lo` has often been asked already. It is not worth more code.

## 7. Interview script: code it and test it

### What I say while coding

> "First the helper: print the country and the position, flush, read a number."

> "lo is the smallest possible number of Finns. If k is larger than n, Sweden can't fill the group alone, so at least k − n Finns are in it. hi is the smaller one of k and n."

> "In the loop I compare the first Finn outside with the last Swede inside. Higher score means better, and the lists fall, so I write this comparison down slowly."

> "After the loop I take the minimum of the two last scores inside. If one country has nobody inside, I must not ask for its entry 0. That's what the two ifs are for."

### Testing out loud

**Normal case, k = 6:** the table in Approach 3: `F 4`, `S 3`, `F 3`, `S 4`, then `F 3` and `S 3`. The report is 60.

**k = 1 with the CSES example:** `lo = 0`, `hi = 1`, `mid = 0`. `F 1` = 9 is higher than `S 1` = 8, so `lo = 1`. One Finn and no Swede: `F 1` = 9. The report is 9 after three questions.

**k = 2n with the same lists, k = 6 and n = 3:** `lo = 3`, `hi = 3`: no loop. `F 3` = 3 and `S 3` = 1, so the report is 1.

**n = 1, Finland 5, Sweden 7:** for k = 1, `F 1` = 5 is lower than `S 1` = 7, so `hi = 0`: no Finn, one Swede. The report is 7. For k = 2, `lo = hi = 1`, and the lower one of 5 and 7 is 5.

**All Finns better, 9, 8, 7 against 3, 2, 1, k = 3:** `F 2` = 8 beats `S 2` = 2, `lo = 2`. `F 3` = 7 beats `S 1` = 3, `lo = 3`. No Swede inside, the report is 7.

**All Swedes better, 3, 2, 1 against 9, 8, 7, k = 3:** `F 2` = 2 against `S 2` = 8: `hi = 1`. `F 1` = 3 against `S 3` = 7: `hi = 0`. No Finn inside, the report is `S 3` = 7.

**k larger than n, 9, 8, 7 against 3, 2, 1, k = 4:** `lo = 1`, `hi = 3`, `mid = 2`. `F 3` = 7 beats `S 2` = 2, so `lo = 3`. The lower one of `F 3` = 7 and `S 1` = 3 is 3.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Understand the protocol | 4 min | Falling lists, k up to 2n, 100 questions together |
| Merge, and why it fails | 3 min | About k questions |
| Place of a score, nested searches | 5 min | 612 questions; the inner search is too exact |
| The cut and its test | 8 min | Draw both lists with a cut; which scores matter |
| Bounds of the search | 4 min | max(0, k − n) and min(k, n) |
| Code | 7 min | The loop and the final minimum |
| Test | 7 min | k = 1, k = 2n, one country empty |
| Discussion | 7 min | Different lengths, the median, the other method |

**Where the time should go:** the drawing with the cut. Mark the score outside and the score inside that you compare. The indices `mid + 1` and `k − mid` can be read off the picture.

**If you are stuck:** solve the case k = 2 completely by thinking: which entries can be the second highest? `F 2`, `S 2`, or the lower one of `F 1` and `S 1`. These are the three possible groups 2 + 0, 0 + 2 and 1 + 1, and the general solution chooses among such groups.

## 9. Interviewer challenges

### About the search

#### You compare only the next Finn with the last Swede. Why not also the next Swede with the last Finn?

**What they are testing:** whether you understand what the search looks for.

**How to reason:** say what each of the two comparisons can detect.

**What I say:** "The second one would detect a group with too many Finns. I don't need it, because the search looks for the smallest number of Finns that is enough. If the first comparison says 'enough' for mid and 'not enough' for mid minus 1, then mid is exactly right."

**Nuance:** using both comparisons allows stopping early when the guess is exactly right. That costs four questions per step instead of two and does not improve the worst case.

#### Your index k − mid: can it be 0 or larger than n?

**What they are testing:** the edge cases that break most solutions.

**How to reason:** put the bounds of `mid` into the formula.

**What I say:** "No. In the loop mid is less than hi, and hi is at most k, so k − mid is at least 1. And mid is at least lo, which is at least k − n, so k − mid is at most n. The same goes for mid + 1, which is at most hi and so at most n."

**Nuance:** this depends on rounding `mid` down and on the start value of `lo`. With `lo = 0`, n = 3 and k = 5, the program asks for `S 4`, which does not exist.

### About other ideas and inputs

#### Would a binary search over the score itself work?

**What they are testing:** whether you can estimate a tempting alternative.

**How to reason:** count the steps and the cost of each step.

**What I say:** "Yes, but it is too expensive. For a score x, I'd count how many coders are above x: two binary searches with 17 questions each. The score can be up to 10^9, so there would be 30 steps. That is about 1,000 questions."

**Nuance:** this is a good method when counting is cheap, for example in a sorted matrix. Here counting is the expensive part.

#### What changes if equal scores are allowed?

**What they are testing:** whether the proof uses that all scores are different.

**How to reason:** find the place where "better" had to be strict, and check the case of equality.

**What I say:** "The program still works. If the next Finn and the last Swede have the same score, it doesn't matter which one is in the group: the lowest score inside is the same. So treating equality as 'enough Finns' gives the right score."

**Nuance:** then "the k-th highest score" must be defined with repetitions: 9, 9, 8 has 9 as its second highest.

## 10. Follow-up questions the interviewer might ask

**"The countries have different numbers of coders, n and m."**
Use `lo = max(0, k − m)` and `hi = min(k, n)`. Everything else stays. O(log(min(n, m))) questions if the search runs over the shorter list, O(1) space.

**"Find the median of all scores."**
That is k = n and k = n + 1. Both searches together need at most 72 questions here. But one search is enough: after the cut for k = n, the (n + 1)-th score is the higher one of the two first scores *outside* the group, so it costs two more questions. This is [[nc-median-of-two-sorted-arrays|Median of Two Sorted Arrays]].

**"There are c countries."**
Guess for each country how many are in the group. A simple method is to drop scores as in the alternative: compare the entries at position k/c in all lists and drop from the best one. That takes about c · log k rounds with c questions each. Once k is smaller than c, finish with a merge. For small k, a heap with the c fronts needs k + c questions and O(c) space.

**"Report all k best scores, not only the k-th."**
Then k numbers must be read anyway, and every correct method needs at least k questions. The merge does it with k + 1.

**"The lists are in memory, and no question limit exists."**
The same code runs in O(log n) time instead of O(k). For k up to a few hundred, the merge is as good in practice.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Taking the k/2-th entry of each list and calling it done.** For k = 6 in the example, the entries are 65 and 60, and here one of them is the answer. For 9, 8, 7 against 3, 2, 1 and k = 2, they are 9 and 3, and the answer is 8.
- **Forgetting that the lists fall.** "Next entry" means a *lower* score. With the comparison turned around, the search runs away from the border.
- **Assuming that a binary search is always cheap.** 17 questions are cheap once, but not inside another search.

### Implementation mistakes

I ran each mistake against a judge that enforces the rules.

> [!MISTAKE] Starting with `lo = 0`
> For k > n the search tries groups with more than n Swedes. With n = 3 and k = 5 it asks for `S 4`, which is not allowed. For k = 6 and n = 5 the wrong start goes unnoticed: the program still reports 60.

> [!MISTAKE] Starting with `hi = k`
> For n = 3 and k = 6 the program asks for `F 5`. The upper bound must be min(k, n).

> [!MISTAKE] Taking the higher one of the last two scores
> The k-th highest is the *lowest* score inside the group. With `max` the program reports 65 instead of 60 for the example with k = 6. For k = 1 there is only one score, so that test does not show the mistake.

> [!MISTAKE] Comparing `F mid` instead of `F mid+1`
> The last Finn inside is not the one who could be missing. For k = 6 the program reports 40, and for k = 1 it asks for `F 0`.

- **Rounding k/2 up in the alternative.** Then p + q can be k + 1, and the dropped group can contain the k-th score. For the CSES lists and k = 3 the program reports 9 instead of 6.
- **Asking for entry 0 at the end.** If all of the best k come from one country, the other one has no last score inside.
- **Not flushing.** The program and the judge wait for each other.

## 12. Pattern recognition

**The pattern:** find a cut through two sorted lists. The first k elements of the merged order are a prefix of each list, so one number describes the whole group, and that number can be found by binary search.

**Signals in the problem statement:**

- Two sorted lists, and only one element of the merged order is wanted.
- A limit that allows a few searches of 17 steps, but neither reading a list nor nested searches.
- A test for a guess that looks only at the elements next to the cut.

**Related problems in this list:**

- [[nc-median-of-two-sorted-arrays|Median of Two Sorted Arrays]]: the same cut, with the arrays in memory and k in the middle.
- [[nc-kth-largest-element-in-array|Kth Largest Element in an Array]]: the same question for unsorted data.
- [[nc-merge-sorted-array|Merge Sorted Array]]: the merge from Approach 1.
- [[cses-hidden-integer|Hidden Integer]]: binary search with questions, in its smallest form.
- [[cses-colored-chairs|Colored Chairs]]: another limit of about log₂ n questions, where the search keeps a different promise.

**Takeaway:** don't search for the element, search for the shape of the group in front of it. Then check only at the edge of the group.

## 13. 60-second revision card

**Key insight:** the k best are the first i Finns and the first k − i Swedes. If Finn i + 1 beats Swede k − i, the group needs more Finns, otherwise it has enough.

**Invariant:** `lo` ≤ true number of Finns among the best k ≤ `hi`.

**Complexity:** at most 17 steps with 2 questions each plus 2 for the answer: 36 questions for n = 100,000. O(1) space.

**Code skeleton:**

```java title="K-th Highest Score, compact version"
import java.util.Scanner;

public class Main {
    static Scanner in;

    public static void main(String[] args) {
        in = new Scanner(System.in);
        int n = in.nextInt(), k = in.nextInt();
        int lo = Math.max(0, k - n), hi = Math.min(k, n);   // Finns in the top k
        while (lo < hi) {
            int mid = (lo + hi) / 2;
            if (ask("F", mid + 1) > ask("S", k - mid)) lo = mid + 1;
            else hi = mid;
        }
        int answer = Integer.MAX_VALUE;
        if (lo > 0) answer = ask("F", lo);
        if (lo < k) answer = Math.min(answer, ask("S", k - lo));
        System.out.println("! " + answer);
        System.out.flush();
    }

    static int ask(String country, int i) {
        System.out.println(country + " " + i);
        System.out.flush();
        return in.nextInt();
    }
}
```

**Main traps:**

- Start with `lo = max(0, k − n)` and `hi = min(k, n)`.
- Compare `F mid+1` (outside) with `S k-mid` (inside).
- The answer is the *lower* one of the two last scores inside.
- Never ask for entry 0.

**What to say in one breath:** "The top k is a prefix of each list, so I binary search how many of them are Finnish. If the first Finn outside beats the last Swede inside, I need more Finns. Two questions per step and 17 steps make at most 36, and the lower one of the two last scores inside is the answer."
