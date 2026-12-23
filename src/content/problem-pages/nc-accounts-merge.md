---
problemId: nc-accounts-merge
title: Accounts Merge
source: neetcode
sourceUrl: https://leetcode.com/problems/accounts-merge/
difficulty: medium
patterns: [graphs, union-find, dfs, hashing]
relatedLessons: [a8-union-find, a8-connected-components, a2-hashing, a14-clarifying-requirements]
companies: []
timeToSolve: 35
---

## 1. Problem restatement

You get a list of accounts. Each account is a list of strings: first a name, then one or more emails. Two accounts belong to the same person if they have at least one email in common. This also works over other accounts: if A shares an email with B, and B shares another one with C, all three belong to one person. Return one account per person: the name, and then all emails of this person, each one once, in sorted order. The order of the accounts in your answer does not matter.

**Example 1**

- Input:
  - `["John", "johnsmith@mail.com", "john_newyork@mail.com"]`
  - `["John", "johnsmith@mail.com", "john00@mail.com"]`
  - `["Mary", "mary@mail.com"]`
  - `["John", "johnnybravo@mail.com"]`
- Output:
  - `["John", "john00@mail.com", "john_newyork@mail.com", "johnsmith@mail.com"]`
  - `["Mary", "mary@mail.com"]`
  - `["John", "johnnybravo@mail.com"]`
- Why: the first two accounts share `johnsmith@mail.com`. The last John shares nothing with them, so this is another person with the same name.

**Example 2** (an extra example, with short emails)

- Input: `["Ann", "a@x", "b@x"]`, `["Ann", "c@x", "d@x"]`, `["Ann", "e@x"]`, `["Ann", "d@x", "b@x"]`
- Output: `["Ann", "a@x", "b@x", "c@x", "d@x"]`, `["Ann", "e@x"]`
- Why: the first two accounts have nothing in common. The fourth one shares `b@x` with the first and `d@x` with the second, so all three are one person.

**What the problem statement guarantees**

- 1 ≤ `accounts.length` ≤ 1000.
- 2 ≤ `accounts[i].length` ≤ 10. So each account has a name and 1 to 9 emails.
- Every string has 1 to 30 characters. Names consist of English letters, and the emails are valid.
- All accounts of one person have the same name.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. No single step is hard, but there are many small decisions.

**How to practise**

1. Set a timer for 35 minutes and talk out loud.
2. Write the four accounts of Example 2 on paper, and draw a line for each shared email.
3. Read the accounts from top to bottom. At which moment do you learn that the first two belong together? What does your program have to do at this moment?
4. Say a first solution that is certainly correct, and count its comparisons for 1000 accounts.
5. Write the code. Test it with two different people who have the same name.

Open a hint only after two or three minutes without progress.

> [!HINT] Hint 1: a small nudge
> The name tells you nothing about who belongs together. Think only about emails. Which accounts does one single email connect?

> [!HINT] Hint 2: the kind of tool you need
> This is a question about connected groups. Decide what the nodes are: the accounts or the emails. A hash map from an email to an account tells you quickly whether you have seen this email before.

> [!HINT] Hint 3: almost the whole plan
> Use union-find with the account numbers. Go through all emails. If an email is new, note the account as its owner. If not, merge this account with the owner. Afterwards, put each email into the list of its owner's representative. Sort each list, and write the name in front.

**Check yourself before revealing the walkthrough**

- [ ] Example 2 gives two people, not three
- [ ] Two people with the same name stay separate
- [ ] Every email appears once in the result
- [ ] The name is the first entry, even if an email would sort before it
- [ ] I can say what the sorting costs

## 3. Interview script: understand the problem (≈4 min)

**Me:** I get accounts, each with a name and some emails. I merge the accounts that belong to the same person. How do I recognise the same person, by the name?

**Interviewer:** By the emails. One common email means the same person.

**Me:** And the same name without a common email?

**Interviewer:** That can be two people. You don't merge them.

**Me:** So the name decides nothing. Can it happen that two accounts share an email but have different names?

**Interviewer:** No. All accounts of a person have the same name.

**Me:** Good, then I can take the name from any of the merged accounts. What if A shares an email with B, and B another one with C, but A and C share nothing?

**Interviewer:** What do you think?

**Me:** A and B are the same person, and B and C are too. So all three are one person. It works like a chain. Let me draw an example where this matters.

```text
   account 0:  a  b              account 0 --- b --- account 3
   account 1:  c  d                                    |
   account 2:  e                                       d
   account 3:  d  b                                    |
                                 account 2           account 1
```

**Me:** After reading accounts 0, 1 and 2, I would say "three people". Account 3 then connects 0 and 1. So I must be able to merge two groups that both exist already. Adding an account to one group isn't enough.

**Interviewer:** Right, that's the point where many solutions break.

**Me:** Some details about the output. The emails are sorted. By character codes, so capital letters come before small ones?

**Interviewer:** Yes, the normal order of strings in Java.

**Me:** And the order of the people is free. Could an account contain the same email twice?

**Interviewer:** The statement doesn't exclude it. In the result, it should appear once.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ `accounts.length` ≤ 1000 | About 500,000 pairs of accounts. Even comparing all pairs is possible. |
| 2 ≤ `accounts[i].length` ≤ 10 | Every account has at least one email. So `account.get(1)` always exists. At most 9000 emails in total. |
| Strings have at most 30 characters | Comparing or hashing a string costs up to 30 steps. That is a factor I must name. |
| Names consist of English letters, emails are valid | A name contains no `@`. So a name can never be confused with an email. |
| All accounts of a person have the same name | The name can come from any account of the group. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Only a common email connects accounts, never the name | The name is not used for grouping at all. |
| The connection works over several accounts | I need groups that can merge, not only a comparison of neighbours. |
| The emails are sorted in the order of `String.compareTo` | `Collections.sort` without a comparator is right. |
| An email may be repeated inside an account | I collect the emails from the keys of a map, so each one appears once. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| `a@x` and `A@x` are different emails | The statement says nothing about upper and lower case. I compare exactly. |
| The input lists must not be changed | Nothing allows it. I build new lists for the result. |

### Edge cases I will keep in mind

- One account with one email: `["Bob", "b@x"]`.
- The same name, but nothing in common: `["Bob", "b@x"]`, `["Bob", "c@x"]`.
- A repeated email inside an account: `["Bob", "b@x", "a@x", "b@x"]`.
- The same account three times, with the emails in another order.
- A long chain: each account shares one email with the next one.
- Emails with capital letters, digits, dots and underscores, for the sorting.

## 4. Think out loud: from first idea to best solution

> "I first do it by hand: compare accounts and merge what fits. That is quadratic. Then I notice that an email can lead me directly to the others, so this is a graph. I can search it, or I can merge groups while I read. For merging, there's a structure made for it."

### Approach 1: Compare the accounts in pairs

#### What I say out loud

> "I take the first account as a group and compare it with all others. If one shares an email, I put its emails into my group and delete it. Now my group has grown, so an account that didn't fit before may fit now. So I start comparing again. When nothing fits any more, this person is complete, and I go on with the next group."

#### Intuition

This is how you would do it with paper cards. The point to watch is the restart. In Example 2, account 1 has nothing in common with account 0. But after account 3 has joined, the group contains `d@x`, and then account 1 fits.

I store the emails of each group in a hash set. Then the test "does the group contain this email?" takes O(1) on average.

#### Algorithm

1. Make a set of emails for each account, and remember the names.
2. For each group i, with `j = i + 1`:
   - if group i and account j share an email, add all emails of j to i, delete j, and set j back to `i + 1`;
   - otherwise go on with the next j.
3. Sort the emails of each group and put the name in front.

#### Why it is correct

Accounts are merged only if they share an email with the group. So a group never mixes two people.

When group i is finished, it shares no email with any account behind it. Later merges happen only between those accounts, and they bring no new emails. So group i stays complete. And it can't share an email with an earlier group, because that one was complete, too.

#### Dry run

Example 2. The "@x" is left out.

| i | j | Group i | Account j | Common email? | Groups afterwards |
|---|---|---|---|---|---|
| 0 | 1 | a, b | c, d | no | {a, b}, {c, d}, {e}, {d, b} |
| 0 | 2 | a, b | e | no | unchanged |
| 0 | 3 | a, b | d, b | b: merge, restart | {a, b, d}, {c, d}, {e} |
| 0 | 1 | a, b, d | c, d | d: merge, restart | {a, b, c, d}, {e} |
| 0 | 1 | a, b, c, d | e | no | {a, b, c, d}, {e} |

Group 1, with only e, has nobody left to compare with. The first row says "no" for the same two accounts that belong together in the end. That is why the restart is needed.

#### Java code

```java title="Approach 1: compare the accounts in pairs"
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

class Solution {
    public List<List<String>> accountsMerge(List<List<String>> accounts) {
        List<String> names = new ArrayList<>();
        List<Set<String>> groups = new ArrayList<>();
        for (List<String> account : accounts) {
            names.add(account.get(0));
            groups.add(new HashSet<>(account.subList(1, account.size())));
        }

        for (int i = 0; i < groups.size(); i++) {
            int j = i + 1;
            while (j < groups.size()) {
                if (shareAnEmail(groups.get(i), groups.get(j))) {
                    groups.get(i).addAll(groups.get(j));
                    groups.remove(j);
                    names.remove(j);
                    j = i + 1;                         // group i has grown: compare again from the start
                } else {
                    j++;
                }
            }
        }

        List<List<String>> merged = new ArrayList<>();
        for (int i = 0; i < groups.size(); i++) {
            List<String> person = new ArrayList<>(groups.get(i));
            Collections.sort(person);
            person.add(0, names.get(i));
            merged.add(person);
        }
        return merged;
    }

    /** Walks over the second group, which is always a single account here. */
    private static boolean shareAnEmail(Set<String> group, Set<String> account) {
        for (String email : account) {
            if (group.contains(email)) return true;
        }
        return false;
    }
}
```

#### Time complexity

Let A be the number of accounts (at most 1000), k the largest number of emails in one account (at most 9), E the number of all emails in the input (at most 9000), and L the largest length of a string (at most 30).

**O(A² · k) expected set lookups, plus the sorting.** Every walk over j ends in one of two ways: with a merge, or with a finished group. Together that happens A times, and one walk looks at fewer than A accounts. Each comparison walks over the emails of account j only, never over the large group. "Expected" assumes that the hash codes of the emails spread well.

With 1000 accounts that have nothing in common, I counted 499,500 comparisons and 4,495,500 lookups. By the rough guide of 10^8 simple steps per second, this is still well below a second.

Sorting costs O(E log E) string comparisons, and each one looks at up to L characters. This part is the same in all approaches.

#### Space complexity

**O(E)** for the sets. They hold references to the strings of the input, not copies.

#### The bridge to the next approach

> "I compare account 0 with account 1 to find out that they share nothing. Most comparisons end like that. But I don't have to search for a partner: the email itself can tell me. If I knew for each email where else it appears, I could follow these links directly. That's a graph. The emails are the nodes, and an account connects its emails. Then a person is a connected component."

### Approach 2: A graph of emails, and a search

#### What I say out loud

> "Every email is a node. The emails of one account belong together, so I connect them. I don't need all pairs: it's enough to connect each email with the first one of the account. Then I search from each unseen email and collect everything that I reach. That's one person."

#### Intuition

An account says: "all these emails belong to one person". As edges of a graph, that could be an edge between any two of them. With 9 emails that would be 36 edges. But for the question "who is connected?", fewer are enough. If each email is connected with the first one, any two are connected over it. This shape is called a **star**, and it has only 8 edges.

An email that appears in two accounts is still only one node. So it connects the two stars without any extra work.

```mermaid title="Example 2 as a graph of emails (the label is the account)"
flowchart LR
    A["a@x"] ---|"0"| B["b@x"]
    C["c@x"] ---|"1"| D["d@x"]
    D ---|"3"| B
    E["e@x"]
```

Notice the edge of account 3. Its emails `d@x` and `b@x` existed before, in two separate parts. The edge joins these parts. Account 2 has only one email, so it gives a node without a real edge.

A connected part of a graph is a **connected component**; see [[a8-connected-components|Connected Components]]. I find each one with a depth-first search that uses its own stack.

#### Algorithm

1. For each account, take the first email as the centre. Connect each email of the account with it, in both directions. Store the name for each email.
2. For each email that was not seen: start a search, mark and collect all emails that can be reached.
3. Sort the collected emails, and put the name of the start email in front.

My loop also connects the first email with itself. This makes sure that it has an entry in the map, even if it is the only one. The search ignores this edge, because the email is marked already.

#### Why it is correct

Two emails belong to the same person exactly when a chain of accounts leads from one to the other, where neighbours in the chain share an email. In the graph, this chain is a path: inside an account over its centre, and from one account to the next at the shared email. The other way round, every edge comes from one account, so a path never leaves the person. So the components are the people.

A search visits exactly one component, and each email is marked once. So each email appears in exactly one list, and only once.

#### Dry run

Example 2. The neighbour lists contain the entries of the program, including the edges of a first email to itself.

| Email | Neighbours |
|---|---|
| a | a, a, b |
| b | a, d |
| c | c, c, d |
| d | c, d, d, b |
| e | e, e |

| Start | Collected, in order | Result |
|---|---|---|
| a | a, b, d, c | Ann: a, b, c, d |
| b, c, d | seen already | none |
| e | e | Ann: e |

The search goes from a to b, from b to d (account 3), and from d to c (account 1).

#### Java code

```java title="Approach 2: a graph of emails, and a search"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Solution {
    public List<List<String>> accountsMerge(List<List<String>> accounts) {
        Map<String, List<String>> neighbours = new LinkedHashMap<>();
        Map<String, String> nameOf = new LinkedHashMap<>();
        for (List<String> account : accounts) {
            String first = account.get(1);             // the centre of the star
            for (int i = 1; i < account.size(); i++) {
                String email = account.get(i);
                neighbours.computeIfAbsent(email, key -> new ArrayList<>()).add(first);
                neighbours.get(first).add(email);
                nameOf.put(email, account.get(0));
            }
        }

        List<List<String>> merged = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> stack = new ArrayDeque<>();
        for (String start : neighbours.keySet()) {
            if (!seen.add(start)) continue;            // belongs to a person we already know
            List<String> person = new ArrayList<>();
            stack.push(start);
            while (!stack.isEmpty()) {
                String email = stack.pop();
                person.add(email);
                for (String next : neighbours.get(email)) {
                    if (seen.add(next)) stack.push(next);
                }
            }
            Collections.sort(person);
            person.add(0, nameOf.get(start));
            merged.add(person);
        }
        return merged;
    }
}
```

#### Time complexity

With E emails in the input, U different ones, and strings of length at most L:

- **Building and searching: O(E · L) expected.** Each email of the input gives two list entries and a few map operations. A map operation is O(1) on average, but it has to compute the hash code of the string and compare it once, and that takes up to L steps.
- **Sorting: O(U log U · L).** In the worst case all emails belong to one person, and one list with U entries is sorted. A comparison looks at up to L characters.

Together: **O(E · L + U log U · L)** expected. For the largest input, E is 9000. Sorting 9000 strings takes about 9000 · 13 = 117,000 comparisons. That is far below a second.

#### Space complexity

**O(E)**: two list entries per email of the input, and the maps, the set and the stack with up to U entries.

#### The bridge to the next approach

> "This is a good solution. But I build a list for every email, and I read everything twice: once to build, and once to search. In fact, I learn the important thing already while I read: this email was in an earlier account, so these two belong together. If I had groups that I can merge at this moment, I'd need no lists of neighbours. And there are at most 1000 accounts, but up to 9000 emails. So I use the accounts as the nodes."

### Approach 3: Union-find over the accounts (recommended)

#### What I say out loud

> "The nodes are the account numbers. I have a map from each email to the first account that contained it, its owner. For each email I ask the map. If it's new, this account becomes the owner. If it's known, I merge this account with the owner. After one pass, the groups are the people. Then I go through the map, put each email into the list of its group, sort, and add the name."

#### Intuition

**Union-find** keeps groups that can merge. Each group is a tree of parent pointers, and the **root** at the top represents the group. `find` walks up to the root. `union` hangs the root of the smaller tree below the other root. [[cses-road-construction|Road Construction]] explains the structure from the start, and the lesson is [[a8-union-find|Union-Find]].

In other problems, the edges are given. Here I have to find them. The map does this. Look at one email that appears in the accounts 1, 5 and 8. The owner is 1. Account 5 finds the owner 1 and merges with it. Account 8 finds the owner 1 as well. So all accounts with this email end up in one group. I don't need a list of all accounts per email. The first one is enough.

Account 3 of Example 2 merges twice: once because of `d@x`, and once because of `b@x`. The second merge joins two groups that existed before. That is the case where a simple "put it into a group" fails. Here it needs no special treatment.

```text
   owner:  a -> 0   b -> 0   c -> 1   d -> 1   e -> 2

   accounts 0, 1, 2 read        account 3: "d" -> 1     account 3: "b" -> 0

      0     1     2     3          0     1     2             1       2
                                         |                  / \
                                         3                 0   3
```

Notice the last step. Group {0} meets group {1, 3}. The larger one keeps its root, so 0 goes below 1. The emails a and b still have the owner 0. That's fine: I ask for the root of the owner only at the end.

#### Algorithm

1. Every account is its own group.
2. For each account i and each of its emails:
   - if the email has no owner, i becomes its owner;
   - otherwise merge i with the owner.
3. For each email in the map: add it to the list of the root of its owner.
4. For each root: sort its list, and put the name of the root's account in front.

#### Why it is correct

- **It merges only what belongs together.** A merge happens only for a common email.
- **It misses nothing.** Take two accounts with a common email. Both were merged with the owner of this email, or one of them is the owner. So they are in the same group. Chains of accounts follow from this, because groups are merged as a whole.
- **Each email appears once.** The map has one entry per different email, and each entry goes into exactly one list. A repeated email inside an account merges the account with its own group, which does nothing.
- **The name is right.** All accounts of a group have the same name, so the root's name is the name of the person.
- **The owner may be out of date, but its root is not.** I look up the root after all merges are done.

**Invariant:** after each email, two accounts are in the same group exactly when the emails read so far connect them.

**The 30-second version to say to the interviewer:**

> "People are connected components, and accounts are connected by common emails. I use union-find over the account numbers. A map remembers the first account for each email. When I see an email again, I merge the current account with this first one. That's enough, because all accounts with the same email meet at the same owner. At the end, I group the emails by the root of their owner and sort each group. The merging is almost linear, and the sorting dominates."

#### Dry run

Example 2.

| Account | Email | Owner in the map | What happens | parent of 0 … 3 |
|---|---|---|---|---|
| 0 | a | none | 0 becomes the owner | 0 1 2 3 |
| 0 | b | none | 0 becomes the owner | 0 1 2 3 |
| 1 | c | none | 1 becomes the owner | 0 1 2 3 |
| 1 | d | none | 1 becomes the owner | 0 1 2 3 |
| 2 | e | none | 2 becomes the owner | 0 1 2 3 |
| 3 | d | 1 | sizes 1 and 1: 3 goes below 1 | 0 1 2 1 |
| 3 | b | 0 | roots 0 and 1, sizes 1 and 2: 0 goes below 1 | 1 1 2 1 |

Now the emails are grouped. The owner of a and b is 0, and its root is 1. The owner of c and d is 1. So all four go into the list of 1. The email e goes into the list of 2.

| Account | Root? | List, sorted | Result |
|---|---|---|---|
| 0 | no | | |
| 1 | yes | a, b, c, d | Ann: a, b, c, d |
| 2 | yes | e | Ann: e |
| 3 | no | | |

#### Java code

```java title="Approach 3: union-find over the accounts (recommended)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    public List<List<String>> accountsMerge(List<List<String>> accounts) {
        int n = accounts.size();
        int[] parent = new int[n];                     // the nodes are account numbers
        int[] size = new int[n];
        for (int i = 0; i < n; i++) {
            parent[i] = i;
            size[i] = 1;
        }

        Map<String, Integer> owner = new HashMap<>();  // email -> first account that has it
        for (int i = 0; i < n; i++) {
            List<String> account = accounts.get(i);
            for (int k = 1; k < account.size(); k++) {
                Integer first = owner.putIfAbsent(account.get(k), i);
                if (first != null) union(parent, size, first, i);
            }
        }

        List<List<String>> emails = new ArrayList<>(); // emails.get(root): all emails of that person
        for (int i = 0; i < n; i++) emails.add(new ArrayList<>());
        for (Map.Entry<String, Integer> entry : owner.entrySet()) {
            emails.get(find(parent, entry.getValue())).add(entry.getKey());
        }

        List<List<String>> merged = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            if (parent[i] != i) continue;              // only roots stand for a person
            List<String> person = emails.get(i);
            Collections.sort(person);
            person.add(0, accounts.get(i).get(0));
            merged.add(person);
        }
        return merged;
    }

    private static int find(int[] parent, int x) {
        while (parent[x] != x) {
            parent[x] = parent[parent[x]];
            x = parent[x];
        }
        return x;
    }

    private static void union(int[] parent, int[] size, int x, int y) {
        int a = find(parent, x), b = find(parent, y);
        if (a == b) return;
        if (size[a] < size[b]) {
            int t = a;
            a = b;
            b = t;
        }
        parent[b] = a;
        size[a] += size[b];
    }
}
```

#### Time complexity

With A accounts, E emails in the input, U different ones, and strings of length at most L:

- **Reading: O(E · L) expected**, for one map operation per email. Computing a hash code reads the whole string. (Java's `String` stores its hash code after the first call. That is a detail of the implementation. Two equal emails in the input can still be two objects, so each one is hashed on its own.)
- **Merging: O(E · α(A))**, where α is the inverse Ackermann function, at most 4 in practice. There are at most E merges with two `find` calls each.
- **Grouping: O(U · α(A)) and one pass over the A accounts.**
- **Sorting: O(U log U · L)** in the worst case, if one person has all emails. With many people, the lists are shorter, and the sum is smaller.

Together: **O(E · L + U log U · L)** expected. The sorting has the largest share. The `person.add(0, …)` shifts the list by one place, O(U) for all lists together.

If the hash codes collide badly, a map operation can take longer than O(1). Modern Java turns a crowded bucket into a balanced tree. That is again a detail of the implementation and not a promise of `HashMap`.

#### Space complexity

**O(A + U)** in addition to the output: two arrays with A numbers, A lists and the map with U entries. The emails are not copied, only referenced. The lists that I fill are the output itself.

## 5. Comparison table

A = number of accounts (at most 1000), k = emails per account (at most 9), E = emails in the input (at most 9000), U = different emails, L = length of a string (at most 30). "Expected" assumes that hash codes spread well. In the worst case, all emails fall into one bucket. The worst-case column then assumes a linear search in this bucket.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Compare the accounts in pairs | O(A² · k · L + U log U · L) | O(A² · k · U · L) | O(E) |
| 2. A graph of emails, and a search | O(E · L + U log U · L) | O(E · U · L) | O(E) |
| 3. Union-find over the accounts | O(E · L + U log U · L) | O(E · U · L) | O(A + U) |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Compare the accounts in pairs | No graph needed; easy to explain | Compares accounts that have nothing in common | Few accounts; to test the others |
| 2. A graph of emails, and a search | Uses only a standard search | Lists for every email; all input must be there first | You are more at ease with a search than with union-find |
| 3. Union-find over the accounts | One pass; small arrays; new accounts can be added later | You have to know the structure | The answer |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 3. Approach 2 has the same cost and is an equally good answer. Choose the one that you can write without mistakes.

**Is it optimal?** For the merging, essentially yes: in the worst case, a correct algorithm must read essentially every email, since any of them can connect two people. The sorting is demanded by the output. If all emails belong to one person, the task contains sorting U strings. With comparisons alone, that takes Ω(U log U) of them in the worst case.

**When another one is better in practice:** in a real system, new accounts arrive all the time. Union-find can take them one by one. If the data is in a database and you need one person only, a search from this person is better, because it touches only their accounts.

**When to stop:** after union-find with a map. You could sort faster with a radix sort for strings, but for 9000 emails nobody will ask for it.

## 7. Interview script: code it and test it

### What I say while coding

> "The nodes are account numbers, from 0 to n − 1. That gives me two small `int` arrays."

> "The emails start at index 1 of each account. Index 0 is the name, and I must not put it into the map. Otherwise all Johns would become one person."

> "`putIfAbsent` does two things at once. If the email is new, it stores the account and returns null. If not, it returns the owner and changes nothing."

> "For the result I walk over the map, not over the accounts. The map has each email once, so I need no set to remove duplicates."

> "Here I need the root of the owner, not the owner itself. The owner may have been merged into another group later."

> "I sort first and then insert the name at the front. If I sorted with the name inside, an email that starts with a capital letter could end up before it."

### Testing out loud

**Normal case:** Example 1. Account 1 finds `johnsmith@mail.com` with the owner 0 and goes below 0. The accounts 2 and 3 stay alone. Three roots. The list of root 0 is sorted: `john00`, `john_newyork`, `johnsmith`. The digit 0 comes before the underscore, and the underscore before small letters. Correct.

**Two groups are joined:** Example 2, as in the dry run. Two people. Correct.

**One account:** `["Bob", "b@x"]`. One root, one email. Returns the same content in a new list. Correct.

**Same name, nothing in common:** `["Bob", "b@x"]`, `["Bob", "c@x"]`. No email is seen twice, so no merge. Two people named Bob. Correct.

**Repeated email inside an account:** `["Bob", "b@x", "a@x", "b@x"]`. The second `b@x` finds the owner 0, which is the same account. Both roots are equal, nothing happens. Returns `["Bob", "a@x", "b@x"]`. Correct.

**The same account three times:** the accounts 1 and 2 find the owner 0 for both of their emails. The first merge works, the second one does nothing. One person with two emails. Correct.

**A chain:** `["Zoe", a, b]`, `["Zoe", b, c]`, `["Zoe", c, d]`, `["Zoe", d, e]`. Account 2 finds the owner 1 for c, and the root of 1 is 0. Account 3 finds the owner 2 for d, and its root is 0 as well. One person with five emails. Correct.

**Sorting:** the emails `b_1@x`, `B1@x`, `b1@x`, `b.1@x` give `B1@x`, `b.1@x`, `b1@x`, `b_1@x`. Capital letters have smaller codes than small ones, and the dot is before the digits. Correct for the order of `String`.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Name or email, chains, sorting, repeated emails |
| Drawing | 3 min | Example 2 with the account that joins two groups |
| First solution | 3 min | Pairs and restart; its cost |
| Choose the model | 5 min | Emails or accounts as nodes; the map |
| Code | 11 min | Merge, group, sort, name |
| Trace | 5 min | Example 2, and two people with one name |
| Challenges and follow-ups | the rest, about 14 min | Cost of sorting, new accounts over time, wrong merges |

**Where the time should go:** into the model. Say in one sentence what the nodes are and what the edges are. After that, the code is mostly careful work with lists.

**If you get stuck:**

1. Write Approach 1 with the restart. For 1000 accounts it is fast enough, and it is a complete answer.
2. If union-find doesn't come to your mind, build the graph of emails and search it. Every step is standard.
3. If too many people come out, look at the place where you group the emails. A missing `find` is the usual reason.

## 9. Interviewer challenges

### About the model

#### Why are the accounts your nodes, and not the emails?

**What they are testing:** whether the model was a decision.

**How to reason:** both are right. Compare the number of nodes and what has to be stored.

**What I say:** "Both work. With emails as nodes, I need a number for each email, up to 9000, and I connect each email with the first one of its account. With accounts as nodes, the numbers are there already, there are at most 1000, and the name is at `accounts.get(root)`. I need the map from emails in both cases. So accounts save one step."

**Nuance:** if one account could have a million emails and there were only a few accounts, it would be even better. If emails could be removed from accounts later, neither version of union-find would help.

#### You store only the first account for each email. Is no connection lost?

**What they are testing:** whether you trust the star shape for a reason.

**How to reason:** take three accounts with the same email and follow the merges.

**What I say:** "Say the email is in the accounts 1, 5 and 8. The owner is 1. Account 5 merges with 1, and account 8 merges with 1. So 5 and 8 are in the same group, although I never compared them. To connect c accounts, c − 1 merges are enough. All pairs would be c · (c − 1) / 2."

**Nuance:** it is important that the merge uses the roots. If 5 already belonged to a group with 2 and 3, these two come along.

### About the cost

#### What dominates the running time?

**What they are testing:** whether you count the cost of strings and of sorting.

**How to reason:** list the steps with their number and with the cost per step.

**What I say:** "The merging is almost linear in the number of emails: one map operation each. The sorting takes U log U comparisons in the worst case, and each comparison looks at up to 30 characters. For 9000 emails, that's about 117,000 comparisons, against 9000 map operations. So the sorting dominates."

**Nuance:** if every person has only a few emails, the lists are short, and the sorting is almost free. Then hashing the strings is the largest part.

#### Why don't you use a `TreeSet` for each group instead of sorting?

**What they are testing:** knowledge of the library and its costs.

**How to reason:** compare what both do, and what I get in addition.

**What I say:** "It works, and the code gets shorter. Inserting U strings into a `TreeSet` costs U log U comparisons as well. It creates a node object for each email. I collect into an `ArrayList` and sort once, which needs less memory. Duplicates are no reason for a set here, because the map has each email only once."

**Nuance:** a `TreeSet` is a good choice if the groups must stay sorted while accounts arrive.

## 10. Follow-up questions the interviewer might ask

**"Accounts arrive one by one. After each one, tell me how many people there are."**
Keep the map and the union-find. A new account adds 1 to the counter, and each successful merge subtracts 1. O(k · L) expected per account, with k emails, and almost constant time per merge. Space O(A + U). [[cses-road-construction|Road Construction]] counts groups in the same way.

**"Accounts can also share a phone number or an address."**
Use the same union-find with more keys. Put a prefix in front of each key, such as `mail:` or `phone:`, so that they can't be mixed up. The time grows with the number of keys. The more kinds of keys there are, the greater the danger that a shared office phone merges a whole company.

**"Explain to a user why two accounts were merged."**
Union-find can only say that they belong together. Store each successful merge as an edge between two accounts, together with the email. These edges form a tree per person. A search from one account to the other gives the chain of emails. O(A) in addition per question.

**"A user removes an email. Split the person if needed."**
Union-find can't undo a merge in the middle. The simple way is to take all accounts of this person and compute their groups again. That costs O(E of this person). If removals are frequent, you need a structure for dynamic connectivity, which is much harder.

**"There are billions of accounts, on many machines."**
Give each account a label, its own number. In rounds, group by email, and let all accounts with the same email take the smallest label among them. Repeat until nothing changes. Each round is a distributed grouping of all emails. The number of rounds can be as large as the longest chain. Known improvements shorten the chains between the rounds.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Merging by name.** `["John", "a@x"]` and `["John", "b@x"]` are two people. If you merge equal names, you get one John with both emails.
- **Adding an account to the first group that fits, and stopping.** In Example 2, account 3 fits to two groups. Approach 1 without the restart returns three people, and `d@x` appears twice.
- **Counting only the graph part.** "It's linear" is wrong for the whole task, because the output must be sorted.
- **Connecting all pairs of emails of an account.** It is correct, but it stores 36 edges for 9 emails instead of 8.

### Implementation mistakes

Each wrong result below comes from running the mistake with Example 2.

> [!MISTAKE] Grouping by the owner instead of the owner's root
> With `emails.get(entry.getValue())`, the emails a and b land in the list of account 0. But 0 is no root any more, so its list is never returned. The result is `[Ann, c@x, d@x]` and `[Ann, e@x]`. Two emails are lost without any error.

> [!MISTAKE] Collecting the emails from the accounts instead of the map
> If you add all emails of each account to the list of its root, shared emails appear twice: `[Ann, a@x, b@x, b@x, c@x, d@x, d@x]`.

- **Sorting after the name was added.** For `["Bob", "b@x", "B1@x"]` this gives `[B1@x, Bob, b@x]`. The name is not in front any more.
- **Sorting without case.** With `String.CASE_INSENSITIVE_ORDER`, the emails `B1@x` and `b.1@x` change places. The judge expects the normal order.
- **Putting the name into the map.** The loop over the emails must start at index 1.
- **Calling `accounts.get(i).remove(0)` to get rid of the name.** This changes the caller's list.

## 12. Pattern recognition

**The pattern:** records that share a value belong together. Use the records as nodes of a union-find, and a hash map from each value to the first record that has it.

**Signals in the problem statement:**

- "Two of them belong together if they have something in common."
- The relation is passed on: A with B and B with C means A with C.
- The connections are hidden in shared values, and not given as a list of edges.
- The answer is a list of groups.

**Related problems in this list:**

- [[nc-gcd-traversal|GCD Traversal]]: numbers belong together when they share a prime factor. The primes play the role of the emails.
- [[nc-number-of-connected-components|Number of Connected Components]]: the same groups with given edges.
- [[cses-road-construction|Road Construction]]: the structure from the start, with the size of each group.
- [[nc-group-anagrams|Group Anagrams]]: groups with one common key. There, the relation needs no chains, so a map alone is enough.
- [[nc-redundant-connection|Redundant Connection]]: the interesting merge is the one that does nothing.

**Takeaway:** a shared value is a hidden edge. A map from the value to its first owner finds all these edges in one pass.

## 13. 60-second revision card

**Key insight:** people are connected components. The accounts are the nodes, and an email that was seen before connects the current account with the first owner of this email.

**Invariant:** after each email, two accounts have the same root exactly when the emails read so far connect them.

**Complexity:** O(E · L + U log U · L) expected time with E emails, U different ones and length L. O(A + U) extra space.

**Code skeleton:** this short version leaves out the union by size and lets a `TreeSet` do the sorting.

```java title="Accounts Merge: the core"
import java.util.*;

class Solution {
    private int[] parent;

    public List<List<String>> accountsMerge(List<List<String>> accounts) {
        int n = accounts.size();
        parent = new int[n];
        for (int i = 0; i < n; i++) parent[i] = i;
        Map<String, Integer> owner = new HashMap<>();
        for (int i = 0; i < n; i++) {
            for (String email : accounts.get(i).subList(1, accounts.get(i).size())) {
                Integer first = owner.putIfAbsent(email, i);
                if (first != null) parent[find(i)] = find(first);  // shared email: same person
            }
        }
        Map<Integer, TreeSet<String>> people = new HashMap<>();
        owner.forEach((email, i) -> people.computeIfAbsent(find(i), key -> new TreeSet<>()).add(email));
        List<List<String>> merged = new ArrayList<>();
        people.forEach((root, emails) -> {
            List<String> person = new ArrayList<>(List.of(accounts.get(root).get(0)));
            person.addAll(emails);
            merged.add(person);
        });
        return merged;
    }

    private int find(int x) {
        while (parent[x] != x) x = parent[x] = parent[parent[x]];
        return x;
    }
}
```

**Main traps:**

- Never group by name.
- Ask for the root of the owner after all merges.
- Collect each email once: walk over the map.
- Sort before the name is added.

**What to say in one breath:** "Accounts are nodes, and shared emails are edges. A map stores the first account for each email. When an email comes again, I merge the two accounts with union-find. Then I put each email into the group of its owner's root, sort each group, and add the name. Almost linear, plus the sorting."
