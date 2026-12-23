---
problemId: cses-giant-pizza
title: Giant Pizza
source: cses
sourceUrl: https://cses.fi/problemset/task/1684
difficulty: medium
patterns: [graphs, 2-sat, strongly-connected-components, implication-graph]
relatedLessons: [a8-scc, a8-graph-representation, a8-topological-sorting, a6-dfs, a5-stack]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

A family orders one large pizza. There are m toppings, and each topping is either on the pizza or not. Each of the n family members has two wishes. A wish is `+ x` (topping x should be on the pizza) or `- x` (topping x should not be on it). A member is happy if at least one of the two wishes comes true.

Choose the toppings so that everybody is happy. Print a `+` or a `-` for each topping, or `IMPOSSIBLE` if no pizza makes everybody happy.

**Example 1** (the CSES example)

- Input: `3 5`, then the lines `+ 1 + 2`, `- 1 + 3`, `+ 4 - 2`
- Output: `- + + + -`
- Why: member 1 gets topping 2, member 2 gets a pizza without topping 1 (and topping 3 as well), and member 3 gets topping 4. Other pizzas work too, for example `+ + + + +`.

**Example 2** (an extra example)

- Input: `4 3`, then the lines `- 1 + 2`, `- 1 - 2`, `+ 1 + 3`, `- 3 + 2`
- Output: `- + +`
- Why: with topping 1, member 1 needs topping 2, and member 2 needs a pizza without it. So topping 1 must stay away. Then member 3 needs topping 3, and with it member 4 needs topping 2. This is the only solution.

**Example 3** (an extra example)

- Input: `4 2`, then the lines `+ 1 + 2`, `+ 1 - 2`, `- 1 + 2`, `- 1 - 2`
- Output: `IMPOSSIBLE`
- Why: there are only four pizzas, and each of them makes one member unhappy.

**What the problem statement guarantees**

- 1 ≤ n, m ≤ 10^5, and 1 ≤ x ≤ m for each wish.
- You can print any valid solution.
- Time limit: 1 second (memory limit 512 MB).

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The final program is made of parts that you may know already. The new thing is to see them in a story about wishes.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Solve Example 2 on paper. Suppose that topping 1 is on the pizza. What must be true then, and what follows from that?
3. Write each such step as "if …, then …".
4. Say a first solution. How many pizzas are there for 50 toppings?
5. Write a solution that can handle 100,000 members and 100,000 toppings. Test it with all three examples.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Look at one member with the wishes A and B. If A does not come true, what do you know about B? There are two such sentences for each member.

> [!HINT] Hint 2: the kind of tool you need
> Make a node for each possible wish: "topping x is on" and "topping x is off". Draw an arrow for each sentence "if this, then that". When is it a problem if you can walk from one node to another and back?

> [!HINT] Hint 3: almost the whole plan
> Find the groups of nodes that can all reach each other. If "x is on" and "x is off" are in the same group, the answer is IMPOSSIBLE. Otherwise, sort the groups so that all arrows between groups lead forward. For each topping, choose the one of its two nodes whose group comes later.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives `- + +`, and Example 3 gives `IMPOSSIBLE`
- [ ] The wishes `+ 1 + 1` and `- 1 - 1` together are impossible
- [ ] The wishes `+ 1 - 1` of one member are always fine
- [ ] A topping that nobody mentions still gets a symbol
- [ ] A chain of 100,000 consequences does not crash my program

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every member has two wishes and needs at least one. Both may come true?

**Interviewer:** Yes. At least one.

**Me:** Can both wishes of a member be about the same topping?

**Interviewer:** The statement does not forbid it.

**Me:** Then there are two special cases. `+ 1 + 1` means that topping 1 is a must. And `+ 1 - 1` is always fulfilled, whatever I do. Do I need the pizza with the fewest toppings?

**Interviewer:** No, any pizza that works.

**Me:** Good, that sounds much easier. Let me try Example 2 by hand. I start with a guess: topping 1 is on the pizza.

```text
guess:       +1 is true, so -1 is false

member 1:    -1 or +2      -1 is false, so +2 must be true
member 2:    -1 or -2      -1 is false, so -2 must be true
                           +2 and -2 together: contradiction

guess:       -1 is true, so +1 is false

member 3:    +1 or +3      +1 is false, so +3 must be true
member 4:    -3 or +2      -3 is false, so +2 must be true
members 1 and 2 have -1, so they are happy
                           no contradiction:  - + +
```

**Me:** One thing I notice: after the guess, I never had to guess again. If one wish of a member is false, the other one is forced. It's a chain reaction.

**Interviewer:** And if the chain reaction ends before all toppings are decided?

**Me:** Then the rest is open, and I guess again. I need to find out whether an earlier guess can spoil the rest. I'll come back to that.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ m ≤ 10^5 | There are 2^m pizzas. Trying all of them stops working at about 25 toppings. |
| 1 ≤ n ≤ 10^5 | For each topping I can't look at all members again. That could be 10^10 steps. |
| Exactly two wishes per member | If one is false, only one is left. This makes the consequences unique. With three wishes this would not be so. |
| Any valid solution is accepted | I may prefer the choice that is easiest to prove. |
| Time limit 1 s | Fast input, and a solution that is close to linear. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Both wishes may come true | The rule is "at least one", not "exactly one". |
| Both wishes may be about the same topping | My program must not treat this case wrongly. I test it. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| The sign and the number are separated by a space | The example shows `+ 1 + 2`. I read the sign as a word of its own. |
| A topping that nobody mentions still needs a symbol | The output has m symbols. Either one is right. |

### Edge cases I will keep in mind

- One member with `+ 1 + 1`: topping 1 is forced.
- One member with `+ 1 - 1`: everything is fine.
- `+ 1 + 1` and `- 1 - 1`: impossible with a single topping.
- Toppings that nobody mentions.
- Two toppings that must be equal: `- 1 + 2` and `- 2 + 1`.
- A chain through all 100,000 toppings: no deep recursion.

## 4. Think out loud: from first idea to best solution

> "I can try all pizzas, but there are 2^m. A guess forces other wishes, and each step of the chain reaction is an 'if, then'. So I guess one topping, follow the consequences, and take the other value if there's a contradiction. That works, but failed guesses can cost a long walk each time. Then I draw the 'if, then' sentences as arrows. The contradictions become circles in this graph, and one pass over the graph decides all toppings."

I give every wish a number, so that it can be an index: `+ x` is 2x and `- x` is 2x + 1. The opposite of a wish v is then `v ^ 1`. The operation `^ 1` flips the last binary digit: it turns 6 into 7 and 7 into 6.

### Approach 1: Try every pizza (too slow)

#### What I say out loud

> "A pizza is a yes or no for each topping. I count through all 2^m combinations. For each one I check all members, and stop at the first member who isn't happy. If nobody is unhappy, I print the pizza."

#### Intuition

I use the binary digits of a number as the pizza: digit x − 1 tells whether topping x is on it. Counting up from 0 to 2^m − 1 visits every pizza once. `pizza >> (x - 1) & 1` moves digit x − 1 to the end and reads it.

```text
Example 2                 topping 3   topping 2   topping 1
pizza = 5   binary 101        1           0           1       + - +
pizza = 6   binary 110        1           1           0       - + +
```

Notice that the binary number shows topping 1 on the right, but the output shows it on the left.

#### Algorithm

1. Read the wishes into the arrays `a` and `b`, as numbers 2x or 2x + 1.
2. For each pizza from 0 to 2^m − 1: go through the members. If both wishes of a member are false, go to the next pizza.
3. If all members are happy, print the pizza and stop.
4. If no pizza is left, print `IMPOSSIBLE`.

#### Why it is correct

The program checks the definition for every possible pizza. A printed pizza passed the check for all members. If it prints `IMPOSSIBLE`, all pizzas failed.

#### Dry run

Example 2. The members have the wishes (−1, +2), (−1, −2), (+1, +3), (−3, +2).

| `pizza` | Toppings | First unhappy member | Decision |
|---|---|---|---|
| 0 | `- - -` | 3 | next |
| 1 | `+ - -` | 1 | next |
| 2 | `- + -` | 3 | next |
| 3 | `+ + -` | 2 | next |
| 4 | `- - +` | 4 | next |
| 5 | `+ - +` | 1 | next |
| 6 | `- + +` | none | print `- + +` |

#### Java code

```java title="Approach 1: try every pizza (only for small m)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        int[] a = new int[n], b = new int[n];               // the two wishes of family member i
        for (int i = 0; i < n; i++) {
            st = new StringTokenizer(in.readLine());
            a[i] = readWish(st);
            b[i] = readWish(st);
        }
        for (long pizza = 0; pizza < 1L << m; pizza++) {    // bit x - 1 is 1: topping x is included
            if (!allHappy(pizza, a, b)) continue;
            StringBuilder out = new StringBuilder();
            for (int x = 1; x <= m; x++) out.append(isTrue(2 * x, pizza) ? "+ " : "- ");
            System.out.println(out);
            return;
        }
        System.out.println("IMPOSSIBLE");
    }

    static boolean allHappy(long pizza, int[] a, int[] b) {
        for (int i = 0; i < a.length; i++) {
            if (!isTrue(a[i], pizza) && !isTrue(b[i], pizza)) return false;
        }
        return true;
    }

    /** Is the wish v true for this pizza? */
    static boolean isTrue(int v, long pizza) {
        boolean included = (pizza >> (v / 2 - 1) & 1) == 1;
        return included == (v % 2 == 0);
    }

    /** "+ x" becomes the number 2x, and "- x" becomes 2x + 1. */
    static int readWish(StringTokenizer st) {
        boolean good = st.nextToken().equals("+");
        int x = Integer.parseInt(st.nextToken());
        return good ? 2 * x : 2 * x + 1;
    }
}
```

#### Time complexity

**O(2^m · n)** in the worst case: 2^m pizzas, and up to n members for each. If the answer is `IMPOSSIBLE`, all pizzas are tried. For m = 30 there are already about 10^9 pizzas. The largest m is 100,000. (The program uses a `long` for the pizza, so it would not even count correctly from m = 63 on. It would need centuries before that matters.)

#### Space complexity

**O(n)** for the wishes.

#### The bridge to the next approach

> "Look at the pizzas 1, 3, 5 and 7 in the example. They all contain topping 1, and they all must fail, for the same reason: +1 forces +2 and −2. I find that out again for each of them. When I worked by hand, one guess was enough to rule out half of all pizzas. So I should follow the consequences of one guess, instead of filling in everything and checking afterwards."

### Approach 2: Guess one topping and follow the consequences (too slow in the worst case)

#### What I say out loud

> "For each topping that is still open, I try +. If one wish of a member becomes false, the other one must be true, and I follow that until nothing new happens. If I meet a contradiction, I take everything back that this guess has set, and try − instead. If both fail, it's impossible. If a guess goes through, I keep it for good."

#### Intuition

A member with the wishes A and B gives two sentences:

- if A is false, then B must be true,
- if B is false, then A must be true.

I store each sentence as an arrow between wishes. "A is false" is the same as "the opposite of A is true". So the arrows are `not A → B` and `not B → A`. The chain reaction of a guess is then a search along the arrows, the same as in any other graph.

Here are all arrows of Example 2.

```text
member     wishes        arrows
1          -1  or  +2    +1 -> +2      -2 -> -1
2          -1  or  -2    +1 -> -2      +2 -> -1
3          +1  or  +3    -1 -> +3      -3 -> +1
4          -3  or  +2    +3 -> +2      -2 -> -3
```

Notice that the two arrows of a member are the same sentence, read from both sides. "If it rains, the street is wet" and "if the street is not wet, it doesn't rain" say the same.

#### Algorithm

1. For each member with the wishes a and b, store the arrows `a ^ 1` → `b` and `b ^ 1` → `a`. The lists use the arrays `head`, `next` and `to`: `head[v]` is the first arrow of v, `next[e]` the arrow after e, and 0 ends the list.
2. Go through the toppings. Skip a topping that is already decided.
3. `decide(v)`: set `yes[v]`, and put v into a queue. For each wish in the queue, follow its arrows to w.
   - If `yes[w ^ 1]` is set, there is a contradiction. Take back all wishes in the queue and return false.
   - If `yes[w]` is not set yet, set it and append w to the queue.
4. Try `decide(+x)`, and if it fails, `decide(-x)`. If both fail, print `IMPOSSIBLE`.

#### Why it is correct

**A failed guess is a real contradiction.** Every wish in the queue is a consequence of the guess and of nothing else. If two opposite wishes follow, no solution contains the guess. The wishes from earlier guesses can't be the reason for a failure. If an earlier wish u is true and w follows from a new wish v, could w be the opposite of u? Then there is an arrow v → not u, and so also the mirrored arrow u → not v. But then not v would have been set together with u, and v would not be open.

**A successful guess never has to be taken back.** This is the answer to the question from section 3. When a guess goes through, look at a member who has a false wish now. The other wish is true, because the arrow was followed. So each member is in one of two situations:

- at least one wish is true: this member is happy, whatever comes later;
- both wishes are still open: this member hasn't noticed anything.

The members of the second kind have the same wishes as at the beginning. If the whole problem has a solution, this solution also makes them happy, and I can use its values for the open toppings. So a solution still exists after the guess.

**Both guesses fail:** then neither + nor − is possible for this topping, and there is no solution.

#### Dry run

Example 2. The arrows of a wish are read in the reverse order of the input, because each new arrow is put at the front of its list.

| Call | Arrow | What happens | `queue` after |
|---|---|---|---|
| `decide(+1)` | | set +1 | `+1` |
| | +1 → −2 | new, set −2 | `+1 -2` |
| | +1 → +2 | −2 is set: contradiction | empty, +1 and −2 taken back |
| `decide(-1)` | | set −1 | `-1` |
| | −1 → +3 | new, set +3 | `-1 +3` |
| | +3 → +2 | new, set +2 | `-1 +3 +2` |
| | +2 → −1 | already set | `-1 +3 +2` |

The toppings 2 and 3 are already decided, so there are no more calls. The program looked at 5 arrows, and prints `- + +`.

#### Java code

```java title="Approach 2: guess one topping and follow the consequences"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] head, next, to, queue;
    static boolean[] yes;                                   // yes[v] = we decided that wish v is true

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        head = new int[2 * m + 2];                          // head[v] = first arrow that leaves v, 0 = none
        next = new int[2 * n + 1];                          // next[e] = the arrow after e in the same list
        to = new int[2 * n + 1];                            // to[e] = the wish that must follow
        for (int i = 0, e = 1; i < n; i++) {
            st = new StringTokenizer(in.readLine());
            int a = readWish(st), b = readWish(st);
            to[e] = b; next[e] = head[a ^ 1]; head[a ^ 1] = e++;    // not a -> b
            to[e] = a; next[e] = head[b ^ 1]; head[b ^ 1] = e++;    // not b -> a
        }
        queue = new int[m];
        yes = new boolean[2 * m + 2];

        for (int x = 1; x <= m; x++) {
            if (yes[2 * x] || yes[2 * x + 1]) continue;     // decided by an earlier topping
            if (!decide(2 * x) && !decide(2 * x + 1)) {
                System.out.println("IMPOSSIBLE");
                return;
            }
        }
        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= m; x++) out.append(yes[2 * x] ? "+ " : "- ");
        System.out.println(out);
    }

    /** Makes v true, and everything that must follow. Takes it all back and returns false if that fails. */
    static boolean decide(int v) {
        int size = 0;
        yes[v] = true;
        queue[size++] = v;
        for (int i = 0; i < size; i++) {
            for (int e = head[queue[i]]; e != 0; e = next[e]) {
                int w = to[e];
                if (yes[w ^ 1]) {                           // w must be true, but its opposite is
                    while (size > 0) yes[queue[--size]] = false;
                    return false;
                }
                if (yes[w]) continue;
                yes[w] = true;
                queue[size++] = w;
            }
        }
        return true;
    }

    /** "+ x" becomes the number 2x, and "- x" becomes 2x + 1. So v ^ 1 is the opposite of v. */
    static int readWish(StringTokenizer st) {
        boolean good = st.nextToken().equals("+");
        int x = Integer.parseInt(st.nextToken());
        return good ? 2 * x : 2 * x + 1;
    }
}
```

#### Time complexity

**O(m · (n + m))** in the worst case. One guess looks at each of the 2n arrows at most once, and there are at most 2m guesses.

A successful guess is no problem: its wishes stay set, and no later guess looks at their arrows again. The trouble comes from guesses that fail late. Suppose that each of the toppings 1 to m/2 forces the same long chain through the other m/2 toppings, and the last one is forbidden.

```text
+1 ---.
+2 ----+--> +5 --> +6 --> +7 --> +8 --> -8    contradiction
+3 ---'
+4 --'       m = 8: the chain is walked four times, and always fails
```

I counted the arrows that such an input makes the program look at: 1,503,499 for m = 2,000, and 6,006,999 for m = 4,000. Twice the size means four times the work. For m = 100,000 that would be about 3.75 · 10^9, far too many for one second at a rough 10^8 simple steps per second.

#### Space complexity

**O(n + m)** for the arrows, the queue and `yes`.

#### The bridge to the next approach

> "The chain is walked again and again, and what I learn is thrown away each time. The arrows never change, only my starting point does. So the real question is one about the whole graph: from which wishes can I walk to their own opposite? If +5 leads to −5, then +5 is out, and with it everything that leads to +5. I want to know this for all wishes at once. Questions of the type 'who can reach whom, and back' are what strongly connected components answer in linear time."

### Approach 3: Components of the implication graph (recommended)

#### What I say out loud

> "I draw a graph with a node for each wish and the two arrows per member. If +x and −x can reach each other, each forces the other, and it's impossible. Otherwise I number the strongly connected components in such a way that arrows never lead to a smaller number. For each topping I take the wish whose component has the larger number. Then I have to show that this never breaks an arrow."

#### Intuition

The graph with the "if, then" arrows is called the **implication graph**, and a task of the form "at least one of two, for many pairs" is called **2-satisfiability**, or **2-SAT**.

A **strongly connected component** is a largest group of nodes that can all reach each other. In our graph, all wishes of a component are true together or false together: if one is true, the arrows force all others. [[cses-planets-and-kingdoms|Planets and Kingdoms]] teaches how to find these groups with two passes, and why it works.

```mermaid title="The implication graph of Example 2, with its two components"
flowchart LR
    subgraph G1["component 1"]
        P1["+1"] --> N2["-2"]
        N2 --> N3["-3"]
        N3 --> P1
    end
    subgraph G2["component 2"]
        N1["-1"] --> P3["+3"]
        P3 --> P2["+2"]
        P2 --> N1
    end
    P1 --> P2
    N2 --> N1
```

Notice three things.

- **The graph is its own mirror image.** Component 2 contains the opposites of component 1. Every arrow v → w has a partner `not w → not v`.
- **Arrows lead from component 1 to component 2, and never back.** If they led back as well, the two would be one component.
- **The later component is the safe one.** If I make component 1 true, the arrows force component 2 as well, and that is its opposite. If I make component 2 true, nothing outside is forced.

So the rule is: of `+x` and `-x`, take the one that comes later.

**The two passes, in short.** Pass 1 follows the arrows as deep as possible. It writes down each node when nothing is left to try from it. Pass 2 takes the nodes in the opposite order, the last finished node first, and searches against the arrows. Each search finds one component. The components are found in an order in which arrows lead only from earlier to later ones. This method has the name **Kosaraju's algorithm**.

**No second graph is needed.** Pass 2 asks: which arrows u → v end in v? Because of the mirror, u → v exists exactly if `not v → not u` exists. So I take the arrows that leave `not v`, and flip their ends.

```text
wanted:      ?  -> +2         which arrows end in +2 ?
stored:      -2 -> -3         the list of the opposite, -2
             -2 -> -1
mirrored:    +3 -> +2         flip both ends
             +1 -> +2
```

#### Algorithm

1. Read the wishes and store the arrows, as in Approach 2.
2. `finishOrder`: walk from every node that is not seen yet. The array `path` is the way from the start to the current node, and `unused[v]` is the next arrow of v to try. If there is none, v is finished: append it to `order` and go back one step.
3. `findGroups`: take the nodes from the end of `order`. Each node without a group starts a new one. Search from it against the arrows, and give all new nodes the same number.
4. If `+x` and `-x` have the same number, print `IMPOSSIBLE`.
5. Otherwise print `+` if the number of `+x` is larger, and `-` if not.

#### Why it is correct

**The same component means impossible.** If `+x` leads to `-x`, then `+x` can't be true. If `-x` leads to `+x`, then `-x` can't be true. If both hold, there is no value for x.

**Otherwise the rule gives a valid pizza.** I have to show: if v is chosen and there is an arrow v → w, then w is chosen as well. I write g(v) for the number of the component of v. An arrow never leads to a smaller number.

- v is chosen, so g(v) is larger than g(not v).
- v → w gives g(w) ≥ g(v).
- The mirrored arrow not w → not v gives g(not w) ≤ g(not v).

Put in one line:

```text
g(not w)  <=  g(not v)  <  g(v)  <=  g(w)
          mirrored     v is     v -> w
          arrow        chosen
```

So g(w) is larger than g(not w), and w is chosen.

Now take any member with the wishes A and B. If A is false, then `not A` is chosen. The arrow `not A → B` leads to B, so B is chosen too. No member has two false wishes.

This also proves that there is a solution whenever no topping has both wishes in one component. So the program prints `IMPOSSIBLE` exactly when it should.

**The 30-second version to say to the interviewer:**

> "Each member says: if one wish is false, the other is true. These are two arrows, and they're mirror images. If +x and −x are in one component, each forces the other, so it's impossible. Otherwise I number the components along the arrows, and choose for each topping the wish with the larger number. If v is chosen and v leads to w, then w comes even later, and by the mirrored arrow, the opposite of w comes even earlier than the opposite of v. So w is chosen too. No arrow is broken, so nobody has two false wishes."

#### Dry run

Example 2. Pass 1 starts at node 2, which is +1.

| Step | What happens | `path` |
|---|---|---|
| start +1 | | `+1` |
| +1 → −2 | new | `+1 -2` |
| −2 → −3 | new | `+1 -2 -3` |
| −3 → +1 | already seen, nothing left: **finish −3** | `+1 -2` |
| −2 → −1 | new | `+1 -2 -1` |
| −1 → +3 | new | `+1 -2 -1 +3` |
| +3 → +2 | new | `+1 -2 -1 +3 +2` |
| +2 → −1 | already seen, nothing left: **finish +2** | `+1 -2 -1 +3` |
| | **finish +3**, **finish −1**, **finish −2** | `+1` |
| +1 → +2 | already seen, nothing left: **finish +1** | empty |

So `order` is −3, +2, +3, −1, −2, +1. Pass 2 reads it from the end.

| Node | Decision | Found against the arrows | Group |
|---|---|---|---|
| +1 | no group: start group 1 | −3 → +1, then −2 → −3 | 1: +1, −3, −2 |
| −2 | has a group | | |
| −1 | no group: start group 2 | +2 → −1, then +3 → +2 | 2: −1, +2, +3 |
| +3, +2, −3 | have a group | | |

| Topping x | Group of +x | Group of −x | Symbol |
|---|---|---|---|
| 1 | 1 | 2 | `-` |
| 2 | 2 | 1 | `+` |
| 3 | 2 | 1 | `+` |

The program prints `- + +`.

#### Java code

```java title="Approach 3: components of the implication graph (recommended)"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken());
        head = new int[2 * m + 2];                          // head[v] = first arrow that leaves v, 0 = none
        next = new int[2 * n + 1];                          // next[e] = the arrow after e in the same list
        to = new int[2 * n + 1];                            // to[e] = the wish that must follow
        for (int i = 0, e = 1; i < n; i++) {
            st = new StringTokenizer(in.readLine());
            int a = readWish(st), b = readWish(st);
            to[e] = b; next[e] = head[a ^ 1]; head[a ^ 1] = e++;    // not a -> b
            to[e] = a; next[e] = head[b ^ 1]; head[b ^ 1] = e++;    // not b -> a
        }
        int[] group = findGroups(2 * m);

        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= m; x++) {
            if (group[2 * x] == group[2 * x + 1]) {         // each of the two forces the other
                System.out.println("IMPOSSIBLE");
                return;
            }
            out.append(group[2 * x] > group[2 * x + 1] ? "+ " : "- ");
        }
        System.out.println(out);
    }

    /** Numbers the strongly connected components 1, 2, ... so that no arrow leads to a smaller number. */
    static int[] findGroups(int nodes) {
        int[] order = finishOrder(nodes);
        int[] group = new int[nodes + 2], queue = new int[nodes];
        int groups = 0, size = 0;
        for (int k = nodes - 1; k >= 0; k--) {              // the node that finished last comes first
            if (group[order[k]] != 0) continue;
            int i = size;
            group[order[k]] = ++groups;
            queue[size++] = order[k];
            for (; i < size; i++) {
                for (int e = head[queue[i] ^ 1]; e != 0; e = next[e]) {
                    int u = to[e] ^ 1;                      // the arrow u -> queue[i] exists
                    if (group[u] != 0) continue;
                    group[u] = groups;
                    queue[size++] = u;
                }
            }
        }
        return group;
    }

    /** Follows the arrows as deep as possible. Lists the nodes 2, 3, ... in the order they are finished. */
    static int[] finishOrder(int nodes) {
        int[] unused = head.clone();                        // unused[v] = the next arrow of v to try
        boolean[] seen = new boolean[nodes + 2];
        int[] path = new int[nodes], order = new int[nodes];
        int finished = 0;
        for (int s = 2; s <= nodes + 1; s++) {
            if (seen[s]) continue;
            int size = 0;
            seen[s] = true;
            path[size++] = s;
            while (size > 0) {
                int v = path[size - 1], e = unused[v];
                if (e == 0) {                               // nothing left to try: v is finished
                    order[finished++] = v;
                    size--;
                    continue;
                }
                unused[v] = next[e];
                if (!seen[to[e]]) {
                    seen[to[e]] = true;
                    path[size++] = to[e];
                }
            }
        }
        return order;
    }

    /** "+ x" becomes the number 2x, and "- x" becomes 2x + 1. So v ^ 1 is the opposite of v. */
    static int readWish(StringTokenizer st) {
        boolean good = st.nextToken().equals("+");
        int x = Integer.parseInt(st.nextToken());
        return good ? 2 * x : 2 * x + 1;
    }
}
```

#### Time complexity

**O(n + m).** There are 2m nodes and 2n arrows. Pass 1 puts each node on the path once and uses each arrow once. Pass 2 puts each node into the queue once and looks at each arrow once. For the largest input, that is 200,000 nodes and 200,000 arrows in each pass, so about a million simple operations. At a rough 10^8 per second, this is far below one second.

#### Space complexity

**O(n + m).** The arrows take 4n `int` values. `head`, `unused`, `path`, `order`, `group` and `queue` take 2m each. Together that is about 1.6 million values, or 6.4 MB, for the largest input. There is no recursion, so a chain through all toppings is harmless.

## 5. Comparison table

n = number of family members, m = number of toppings. No approach depends on chance.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every pizza | O(2^m · n) | O(2^m · n) | O(n) |
| 2. Guess and follow | between O(n + m) and O(m · (n + m)), depends on the input | O(m · (n + m)) | O(n + m) |
| 3. Components | O(n + m) | O(n + m) | O(n + m) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every pizza | The definition as a program | Stops working at about 25 toppings | As a reference for tests |
| 2. Guess and follow | Short; no knowledge of components needed; chooses the smallest answer if asked for one | Quadratic if many guesses fail late | If you can't remember an algorithm for components, or if a certain solution is preferred |
| 3. Components | Linear for every input; short proof | Needs an algorithm for components and care with the direction | The answer in an interview |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Tell Approach 2 first, in two sentences. The arrows come from there, and the interviewer sees where the graph comes from.

**Is it optimal?** Yes, in time. In the worst case a correct program must read essentially all wishes, because a single member can make a solvable input impossible. So Ω(n) is a lower bound for the input, and m symbols must be printed.

**When another one is better in practice:** Approach 2, if you want a solution that prefers certain values, such as "as early as possible a `-`". Approach 3 gives you some solution, and you have no influence on which one.

**Where to stop:** after Approach 3. [[cses-planets-and-kingdoms|Planets and Kingdoms]] also shows Tarjan's algorithm, which finds the components in one pass. It has the same order of growth. Choose the one that you can write without a mistake.

## 7. Interview script: code it and test it

### What I say while coding

> "`+ x` is 2x and `- x` is 2x + 1. Then the opposite is `v ^ 1`. The nodes 0 and 1 aren't used."

> "I read the sign as a text token and compare it with `"+"`. The sign and the number are two tokens."

> "For the wishes a and b, the arrows start at the opposites: from `a ^ 1` to b, and from `b ^ 1` to a. This is the line I check twice."

> "`unused` is a copy of `head`, because pass 1 moves it forward, and pass 2 needs the lists from the beginning."

> "Pass 1 needs an explicit path, since a chain can be 200,000 nodes long. The full explanation is on the page about kingdoms: look at the last node of the path, take its next arrow, and go back if there is none."

> "In pass 2, the arrows into v are the mirrored arrows out of `v ^ 1`. Two flips: one for the list, one for the end."

> "Pass 2 numbers the components along the arrows. So I choose the larger number."

### Testing out loud

**A normal case, Example 1:** the groups of +1 and −1 are 9 and 6, of +2 and −2 they are 7 and 5, of +3 and −3 they are 10 and 4, of +4 and −4 they are 8 and 3, and of +5 and −5 they are 2 and 1. The program prints `+ + + + +`. All three members are happy. The CSES output is `- + + + -`, and both are valid.

**`+ 1 + 1` alone:** both arrows are −1 → +1. Pass 1 finishes +1, then −1. Pass 2 gives −1 the group 1 and +1 the group 2. It prints `+`. Correct.

**`+ 1 - 1` alone:** the arrows are −1 → −1 and +1 → +1, two arrows from a node to itself. They change nothing. The groups are 2 for +1 and 1 for −1, and it prints `+`. Either symbol is fine.

**`+ 1 + 1` and `- 1 - 1`:** now −1 → +1 and +1 → −1. Both are in group 1. It prints `IMPOSSIBLE`. Correct.

**Toppings that nobody mentions, m = 4 and one member with `+ 3 + 3`:** there are only arrows −3 → +3. All eight nodes are components of their own. The numbers for +3 and −3 are 4 and 3. It prints `+ + + +`. Topping 3 is there, and the others don't matter. Correct.

**Two equal toppings, `- 1 + 2` and `- 2 + 1`:** the arrows +1 → +2 and +2 → +1 make one component, and −1 and −2 make the other. It prints `+ +`. Correct.

**A chain of 100,000 toppings:** `+ 1 + 1`, then x forces x + 1 for each x. Pass 1 starts at +1 and gets a path of 100,000 nodes. If the chain is numbered the other way round, from topping 100,000 down to 1, the longest path has 199,999 nodes (counted). All nodes fit into the array `path`, and the program prints a `+` for each topping. If `- 100000 - 100000` were wished as well, it would print `IMPOSSIBLE`; my tests do this with 99,999 toppings, because n is limited to 100,000.

**Official tests:** all three approaches pass the 12 CSES tests stored with this site. They have at most 11 members and 10 toppings. Many outputs are allowed, so my test checks the pizza against the wishes.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | At least one wish, same topping twice, any solution |
| First ideas | 4 min | 2^m pizzas, then one guess with its consequences |
| The graph | 6 min | Two arrows per member, mirrored arrows |
| The rule | 8 min | Same component is impossible, choose the later one, proof |
| Code | 12 min | Arrows, two passes, output |
| Test | 4 min | Example 2 and one topping |
| Challenges and follow-ups | 5 min | Three wishes, forced toppings |
| Reserve | 2 min | |

**Where the time should go:** into the arrows and into the direction of the rule. A wrong direction gives a program that looks right and prints wrong pizzas.

**If you get stuck:**

1. Take one member and say the sentence "if this wish is false, then …" out loud. Write the arrow down.
2. If you can't remember whether to take the earlier or the later component, use one member with `+ 1 + 1`. The arrow is −1 → +1, and +1 must win. So it is the end of the arrow, the later one.
3. If you can't remember an algorithm for components, write Approach 2. It is correct and fast for most inputs. Say what its worst case is.

## 9. Interviewer challenges

### About the graph

#### There is a walk from +5 to −5. Is the answer IMPOSSIBLE?

**What they are testing:** whether you know what exactly the contradiction is.

**How to reason:** read the walk as a sentence. "If topping 5 is on the pizza, then it isn't." Which value of topping 5 is still allowed?

**What I say:** "Not yet. The walk says that topping 5 can't be on the pizza. So −5 is forced, and that may be fine. It's impossible only if there's also a walk from −5 back to +5. Then neither value is left. That's why I need both directions, and that's what a strongly connected component means."

**Nuance:** the rule of Approach 3 handles this case without extra code. If +5 leads to −5 and not back, then −5 has the larger number, and it's chosen.

#### Why do you need two arrows for each member? One of them contains the whole information.

**What they are testing:** whether you see where the mirrored arrow is used.

**How to reason:** as logic, the two sentences say the same. But a graph search doesn't know that. What does the program lose without the second arrow?

**What I say:** "The search only follows arrows that exist. With the wishes A and B, I must be able to go from 'not A' to B and from 'not B' to A. If I store only the first one, some consequences are missing. I tried it with Example 2: the program then prints `+ + +`, and member 2 with the wishes −1 and −2 is unhappy. The proof also uses both: v → w for w, and the mirrored arrow for the opposite of w."

**Nuance:** in this program, pass 2 reads the reversed arrows from the mirror. That is a second reason why both must be there. If you build a separate reversed graph, only the first reason remains.

### About the choice

#### Two groups may have no connection at all. Then their order is an accident. Is your choice still right?

**What they are testing:** whether the proof depends on more than you said.

**How to reason:** go through the proof line and look where an accident could do harm. What did we assume about the numbers?

**What I say:** "Yes. The proof needs only two things. No arrow leads to a smaller number, and +x and −x have different numbers. If +x and −x aren't connected, either value can be right, and the numbers decide which one I take. The important part is that all toppings are decided with the same numbering. Then the choices fit together."

**Nuance:** it would be wrong to choose freely for each such topping. For the wishes `- 1 + 2` and `- 2 + 1`, nothing connects +1 with −1, or +2 with −2. But + for one topping and − for the other makes one member unhappy.

## 10. Follow-up questions the interviewer might ask

**"What if each member has three wishes, and one of them must come true?"**
Then one false wish does not force another one, because two are left. The arrows disappear, and with them the whole method. This problem is called 3-SAT. It is NP-complete: no algorithm with polynomial time is known. For small m you can still use Approach 1, or guess and follow with real backtracking, in exponential time.

**"Some members want exactly one of their two wishes."**
Add a second pair for such a member: with the wishes A and B, also "not A or not B". That gives four arrows instead of two. Also "A must be true" fits: write it as "A or A". The time stays O(n + m), and so does the space.

**"Print the smallest solution: prefer − for topping 1, then for topping 2, and so on."**
Use Approach 2 and try − first, in the order of the toppings. A guess that goes through never destroys the solvability, so the first possible value is the right one. O(m · (n + m)) time in the worst case, O(n + m) space.

**"The members arrive one after the other. After which member does it become impossible?"**
More members can only make it harder. So use binary search over the number of members, and run Approach 3 for each test. O((n + m) log n) time, O(n + m) space.

**"Which toppings have the same symbol in every solution?"**
If there is a solution, +x is forced exactly if −x can reach +x. Approach 2 can answer this from an empty start: `decide(-x)` fails if and only if +x is forced. O(m · (n + m)) time for all toppings, O(n + m) space.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Deciding topping by topping without consequences.** "Most members like topping 1, so I take it" is not a valid argument. The members `+ 1 + 1`, `- 1 + 2` and `- 1 + 2` contain two wishes against topping 1 and only one member who needs it. Still, the first member forces it. How many members want something says nothing.
- **Backtracking over all earlier guesses.** It is not needed. A guess that went through is safe, and only the current topping gets a second try. With full backtracking the time can get exponential again.
- **Printing IMPOSSIBLE for a one-way walk from +x to −x.** Such a walk only forces −x.
- **Reading "at least one" as "exactly one".** Then `+ + + + +` for Example 1 looks wrong, although it is valid.

### Implementation mistakes

> [!MISTAKE] Choosing the earlier component
> With `<` instead of `>`, Example 2 gives `+ - -`. Member 1 with the wishes −1 and +2 gets neither (verified). The same mistake happens if you copy the rule from a text that uses Tarjan's algorithm: there, the components are numbered against the arrows.

- **Starting the arrows at the wish itself.** With arrows from a to b instead of from `a ^ 1` to b, Example 2 gives `IMPOSSIBLE` (verified).
- **Forgetting to flip in pass 2.** With the list of v instead of the list of `v ^ 1`, Example 2 gives `IMPOSSIBLE` as well (verified).
- **Not taking back a failed guess in Approach 2.** Then +1 and −2 remain set, the second try fails too, and Example 2 gives `IMPOSSIBLE` (verified).
- **Recursion in pass 1.** A chain through all toppings makes the recursion almost 200,000 calls deep. That is too deep for the default stack of a typical JVM.
- **Reading `+ 1` as one number.** The sign and the number are separate tokens.

## 12. Pattern recognition

**The pattern:** 2-SAT. There are many yes-or-no decisions, and each condition is about two of them. Write each condition as "at least one of two", turn it into two arrows, and look at the components.

**Signals in the problem statement:**

- Each thing has exactly two states: on or off, left or right, first day or second day.
- Each condition connects two things: "at least one", "not both", "the same", "different".
- Any valid solution is accepted, or only the question whether one exists.
- The limits ask for an almost linear solution, although there are 2^m combinations.

**Related problems in this list:**

- [[cses-planets-and-kingdoms|Planets and Kingdoms]]: the algorithm for strongly connected components that is used here.
- [[cses-flight-routes-check|Flight Routes Check]]: asks whether there is only one component.
- [[cses-coin-collector|Coin Collector]]: also uses the order of the components, for a longest path.
- [[cses-building-teams|Building Teams]]: the easier relative. Every condition says "different", so a coloring with two colors is enough.
- [[cses-course-schedule|Course Schedule]]: an order in which all arrows lead forward, for a graph without circles.

**Takeaway:** "A or B" is two arrows: from "not A" to B, and from "not B" to A. When you see many conditions about pairs of yes-or-no decisions, draw them.

## 13. 60-second revision card

**Key insight:** if one wish of a member is false, the other must be true. Two wishes that force each other are in one component. Choosing the later component never breaks an arrow.

**Invariant:** no arrow leads to a component with a smaller number. Together with the mirrored arrows, all chosen wishes lead only to chosen wishes.

**Complexity:** O(n + m) time and space, no recursion.

**Code skeleton:**

```java title="Giant Pizza with the components of the implication graph"
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.util.StringTokenizer;

public class Main {
    static int[] head, next, to;

    public static void main(String[] args) throws IOException {
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in));
        StringTokenizer st = new StringTokenizer(in.readLine());
        int n = Integer.parseInt(st.nextToken()), m = Integer.parseInt(st.nextToken()), nodes = 2 * m;
        head = new int[nodes + 2]; next = new int[2 * n + 1]; to = new int[2 * n + 1];
        for (int i = 0, e = 1; i < n; i++) {
            st = new StringTokenizer(in.readLine());
            int a = readWish(st), b = readWish(st);
            to[e] = b; next[e] = head[a ^ 1]; head[a ^ 1] = e++;
            to[e] = a; next[e] = head[b ^ 1]; head[b ^ 1] = e++;
        }
        int[] unused = head.clone(), stack = new int[nodes], order = new int[nodes], group = new int[nodes + 2];
        boolean[] seen = new boolean[nodes + 2];
        int finished = 0, groups = 0;
        for (int s = 2; s <= nodes + 1; s++) {              // pass 1: finishing order
            if (seen[s]) continue;
            int size = 0;
            seen[stack[size++] = s] = true;
            while (size > 0) {
                int v = stack[size - 1], e = unused[v];
                if (e == 0) { order[finished++] = v; size--; continue; }
                unused[v] = next[e];
                if (!seen[to[e]]) seen[stack[size++] = to[e]] = true;
            }
        }
        for (int k = nodes - 1; k >= 0; k--) {              // pass 2: against the arrows
            if (group[order[k]] != 0) continue;
            int size = 0;
            group[stack[size++] = order[k]] = ++groups;
            while (size > 0) {
                for (int e = head[stack[--size] ^ 1]; e != 0; e = next[e]) {
                    int u = to[e] ^ 1;
                    if (group[u] == 0) group[stack[size++] = u] = groups;
                }
            }
        }
        StringBuilder out = new StringBuilder();
        for (int x = 1; x <= m; x++) {
            if (group[2 * x] == group[2 * x + 1]) { System.out.println("IMPOSSIBLE"); return; }
            out.append(group[2 * x] > group[2 * x + 1] ? "+ " : "- ");
        }
        System.out.println(out);
    }

    static int readWish(StringTokenizer st) {
        return (st.nextToken().equals("+") ? 0 : 1) + 2 * Integer.parseInt(st.nextToken());
    }
}
```

**Main traps:**

- The arrows start at the opposite of a wish.
- IMPOSSIBLE needs both directions, so the same component.
- Kosaraju numbers along the arrows: take the larger number. Tarjan numbers against them: take the smaller one.
- Use an explicit path instead of recursion.

**What to say in one breath:** "Every member gives two arrows: not A to B, and not B to A. If a topping has both of its wishes in one strongly connected component, it's impossible. If not, I take for each topping the wish whose component comes later along the arrows. The mirrored arrows prove that this never breaks a condition. Linear time."
