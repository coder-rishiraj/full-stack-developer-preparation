---
problemId: nc-reconstruct-itinerary
title: Reconstruct Itinerary
source: neetcode
sourceUrl: https://leetcode.com/problems/reconstruct-itinerary/
difficulty: hard
patterns: [advanced-graphs, euler-path, hierholzer, heap, backtracking]
relatedLessons: [a8-euler-path, a8-graph-representation, a7-priority-queues, a9-constraint-backtracking, a5-stack, a14-deriving-optimization]
companies: []
timeToSolve: 45
---

## 1. Problem restatement

You get a pile of airline tickets. The ticket `[from, to]` is good for one flight from airport `from` to airport `to`. A traveller starts at `"JFK"` and uses every ticket exactly once. Return the airports in the order in which they are visited.

If several orders are possible, return the one that comes first in the alphabet when all its airport names are written as one long string.

**Example 1**

- Input: `tickets = [["MUC","LHR"], ["JFK","MUC"], ["SFO","SJC"], ["LHR","SFO"]]`
- Output: `["JFK","MUC","LHR","SFO","SJC"]`
- Why: there is only one way to use all four tickets.

**Example 2**

- Input: `tickets = [["JFK","SFO"], ["JFK","ATL"], ["SFO","ATL"], ["ATL","JFK"], ["ATL","SFO"]]`
- Output: `["JFK","ATL","JFK","SFO","ATL","SFO"]`
- Why: `JFK, SFO, ATL, JFK, ATL, SFO` uses all tickets too, but ATL comes before SFO in the alphabet.

**Example 3** (an extra example)

- Input: `tickets = [["ATL","BER"], ["JFK","ATL"], ["BOS","JFK"], ["ATL","DEN"], ["JFK","BOS"], ["DEN","ATL"]]`
- Output: `["JFK","BOS","JFK","ATL","DEN","ATL","BER"]`
- Why: ATL comes before BOS, but nobody can get from ATL back to JFK. After flying to ATL first, the two tickets between JFK and BOS could never be used.

**What the problem statement guarantees**

- 1 ≤ tickets.length ≤ 300.
- Each airport name has three uppercase English letters.
- `from` and `to` of a ticket are different.
- At least one order uses all tickets, starting at `"JFK"`.

## 2. Practice first: try it before reading on

If you have not solved this yet, stop here and try. The slow solution is a good start. The short fast solution looks strange at first, so give yourself time to find out why it works.

**How to practise**

1. Set a timer for 45 minutes and talk out loud.
2. Draw Example 3 with arrows. Follow the first ticket in the alphabet each time. Where do you get stuck, and with which tickets left?
3. Write a solution that is right for small inputs. How bad can it get?
4. Find out what all places where you get stuck have in common.
5. Write a fast solution. Test it with a dead end that comes first in the alphabet, and with two equal tickets.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> Draw airports as points and tickets as arrows. In Example 3, always fly to the first airport in the alphabet. You end in BER with tickets left over. Is BER a bad place, or a place that has to come at some particular position in the answer?

> [!HINT] Hint 2: the kind of tool you need
> You need a route that uses every arrow once. The place where you get stuck is always the last airport of the whole journey. So don't take the walk back. Keep its end, and look for unused tickets along the walk, from the end to the start.

> [!HINT] Hint 3: almost the whole plan
> Store for each airport its destinations in a heap. Write a function `visit(airport)`: while the airport has a ticket, take out the smallest destination and visit it. When no ticket is left, append the airport to a list. Call it for JFK. The list is the journey from the end to the start, so reverse it.

**Check yourself before revealing the walkthrough**

- [ ] All three examples are right
- [ ] Example 3 does not end early at BER
- [ ] Two equal tickets are both used
- [ ] A journey that ends at JFK again works
- [ ] I can say why the result is the first one in the alphabet
- [ ] I can say how deep my recursion gets for 300 tickets

## 3. Interview script: understand the problem (≈4 min)

**Me:** Every ticket must be used, and each one only once. Airports may be visited several times, I assume?

**Interviewer:** Yes. In Example 2, all three airports appear twice.

**Me:** Can the same ticket appear twice in the list, two times JFK to ATL?

**Interviewer:** The statement doesn't exclude it. What would you do?

**Me:** Treat them as two tickets. So I need lists that keep duplicates, not sets. Then the order: "smallest when read as a single string". All names have three letters. So comparing the long strings is the same as comparing airport by airport, from the start.

**Interviewer:** Right. What does this mean for your search?

**Me:** The first flight matters most. A smaller second airport beats anything that comes later. My first idea is to always take the smallest ticket. Let me test this with a drawing of Example 3.

```mermaid title="Example 3: each arrow is one ticket"
flowchart LR
    B["BOS"] --> J["JFK"]
    J --> B
    J --> A["ATL"]
    A --> D["DEN"]
    D --> A
    A --> R["BER"]
```

**Me:** From JFK the smallest is ATL, and from ATL it is BER. Nothing leaves BER. I'm stuck after two flights, with four tickets left. So "always the smallest" is not enough.

**Interviewer:** And what if I give you tickets that can't be used up?

**Me:** The statement guarantees at least one valid itinerary, and I'd rely on that. Without it, I would check at the end whether my route has one airport more than there are tickets.

### Given constraints

These are in the original problem statement.

| Constraint | How it shapes the solution |
|---|---|
| 1 ≤ tickets.length ≤ 300 | A solution with E² steps for E tickets is fine: 90,000. Trying all orders is not. |
| Names of three uppercase letters | All names have the same length, so I can compare airport by airport. |
| from ≠ to | There are no arrows from an airport to itself. My solution would handle them anyway. |
| The journey starts at `"JFK"` | I don't have to look for the start. |
| At least one valid itinerary exists | I don't need a check for impossible inputs. The proof uses this too. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| Airports may be visited several times | I mark tickets as used, never airports. |
| Equal tickets are different tickets | I store destinations in a structure that keeps duplicates. |

### My assumptions

| Assumption | Why I state it |
|---|---|
| I must not change the given list | I build my own lists or heaps. |
| The journey may end anywhere, also at JFK | The statement names only the start. |

### Edge cases I will keep in mind

- A single ticket: `[["JFK","ATL"]]`.
- A dead end that comes first in the alphabet: `[["JFK","KUL"], ["JFK","NRT"], ["NRT","JFK"]]`.
- Equal tickets: `[["JFK","ATL"], ["ATL","JFK"], ["JFK","ATL"]]`.
- A journey that ends at JFK: `[["JFK","BOS"], ["BOS","JFK"], ["JFK","ATL"], ["ATL","JFK"]]`.
- An airport that no ticket leaves, such as SJC in Example 1.
- 300 tickets in one long line: how deep is the recursion?

## 4. Think out loud: from first idea to best solution

> "I can try every order of the tickets and keep the best one. If I try the destinations in alphabetical order, the first complete route is the answer, so I can stop there. But a dead end may show up very late, and then I have wasted a lot. Can I notice a dead end before I fly into it? Yes: a flight is bad if it cuts off tickets. This gives a solution without any going back. And then I look at the dead ends again. There is only one airport where I can get stuck, and it's the end of the journey. So a dead end is no mistake at all, it's the end of the answer. I only have to write it at the right place."

Airports with arrows between them form a **directed graph**: the airports are its **vertices**, the tickets its **edges**. See [[a8-graph-representation|Graph Representation]]. A route that uses every edge exactly once is called an **Euler path**. Section 12 lists other problems about them.

### Approach 1: Try every route (too slow)

#### What I say out loud

> "I start at JFK. At each airport I try every unused ticket that leaves from there. When all tickets are used, I compare the route with the best one so far. Then I take the last flight back and try the next ticket."

#### Intuition

This is **[[a9-constraint-backtracking|backtracking]]**: make a choice, go on, undo the choice, make the next one. It takes the task literally: look at all valid routes and keep the smallest.

#### Algorithm

1. The route is `[JFK]`, and no ticket is used.
2. If the route has one airport more than there are tickets, compare it with `best`, and return.
3. Otherwise, for each unused ticket from the last airport: mark it, append its destination, call the method again, remove the destination, and unmark the ticket.

#### Why it is correct

Each valid itinerary is a sequence of choices of unused tickets, and the program tries all of these sequences. So the smallest itinerary is among the compared ones. A route is compared only when every ticket is used, so nothing invalid can become `best`.

#### Dry run

Example 3. The table shows the calls at which a route ends.

| Call | Route | What happens |
|---|---|---|
| 3 | JFK, ATL, BER | stuck, 4 tickets left |
| 6 | JFK, ATL, DEN, ATL, BER | stuck, 2 tickets left |
| 10 | JFK, BOS, JFK, ATL, BER | stuck, 2 tickets left |
| 13 | JFK, BOS, JFK, ATL, DEN, ATL, BER | complete: `best` |

In Example 2 there is something to compare. With 16 calls, the program finds these complete routes:

| Call | Route | What happens |
|---|---|---|
| 6 | JFK, SFO, ATL, JFK, ATL, SFO | the first one: `best` |
| 12 | JFK, ATL, JFK, SFO, ATL, SFO | smaller: new `best` |
| 16 | JFK, ATL, SFO, ATL, JFK, SFO | larger, because SFO > JFK at the third place |

#### Java code

```java title="Approach 1: try every route (only for small numbers of tickets)"
import java.util.ArrayList;
import java.util.List;

class Solution {
    private List<String> best;

    public List<String> findItinerary(List<List<String>> tickets) {
        best = null;
        List<String> route = new ArrayList<>();
        route.add("JFK");
        tryAll(tickets, new boolean[tickets.size()], route);
        return best;
    }

    /** Extends the route in every possible way and keeps the smallest complete one in best. */
    private void tryAll(List<List<String>> tickets, boolean[] used, List<String> route) {
        if (route.size() == tickets.size() + 1) {                 // every ticket is used
            if (best == null || String.join("", route).compareTo(String.join("", best)) < 0) {
                best = new ArrayList<>(route);
            }
            return;
        }
        String at = route.get(route.size() - 1);
        for (int i = 0; i < used.length; i++) {
            if (used[i] || !tickets.get(i).get(0).equals(at)) continue;
            used[i] = true;
            route.add(tickets.get(i).get(1));
            tryAll(tickets, used, route);
            route.remove(route.size() - 1);                       // take the flight back
            used[i] = false;
        }
    }
}
```

#### Time complexity

Let E be the number of tickets.

**Exponential in E** in the worst case. Take k round trips from JFK: JFK to A and back, JFK to B and back, and so on. They can be flown in any order, so there are k! complete routes. I counted the calls: 651 for k = 5, 27,399 for k = 7, and 219,201 for k = 8. The last input has only 16 tickets. In addition, each call looks through the whole ticket list.

#### Space complexity

**O(E)** for the marks, the route, the best route, and the recursion with up to E + 1 calls inside each other. The returned list is the output and is not counted.

#### The bridge to the next approach

> "I look at all complete routes, only to keep the smallest. But the order is decided from left to right: a smaller first flight beats everything that comes after it. So if I try the destinations in alphabetical order, the first complete route that I find is the smallest. I need sorted lists of destinations, and I can stop at the first success."

### Approach 2: Smallest destination first, stop at the first success (still too slow)

#### What I say out loud

> "I sort the destinations of each airport. The search tries them in this order. As soon as all tickets are used, I return the route, without looking at any other."

#### Intuition

Picture all routes as a tree in which the branches at each airport are sorted. Then the routes appear from left to right in alphabetical order. The answer is the leftmost branch that uses up all tickets.

```mermaid title="Example 3: the sorted search, with its three dead ends"
flowchart TD
    J["JFK"] --> A["ATL"]
    J --> B["BOS"]
    A --> A1["BER: stuck, 4 left"]
    A --> A2["DEN, ATL"]
    A2 --> A3["BER: stuck, 2 left"]
    B --> B1["JFK, ATL"]
    B1 --> B2["BER: stuck, 2 left"]
    B1 --> B3["DEN, ATL, BER: complete"]
```

Notice two things. The whole left half of the tree is wasted, because the flight from JFK to ATL was wrong. And all dead ends are at BER.

#### Algorithm

1. For each airport, store the destinations of its tickets in a sorted list.
2. `extend`: if the route is complete, return `true`.
3. Otherwise, go through the destinations of the last airport in order. Take the destination out of the list, append it to the route, and call `extend`. If this returns `true`, return `true`.
4. If not, remove it from the route and put it back into the list at the same place.
5. If no destination works, return `false`.

#### Why it is correct

The program tries the same choices as Approach 1, so it finds a complete route if there is one. Why is the first one the smallest? Take any other complete route and look at the first place where the two differ. Up to there the routes are equal, and the program tried the smaller destination first. So the found route has the smaller name at this place, or the program would have found the other one first.

#### Dry run

Example 3. "Left" shows the unused tickets of the last airport.

| Call | Route | Left at the last airport | Decision |
|---|---|---|---|
| 1 | JFK | ATL, BOS | try ATL |
| 2 | JFK, ATL | BER, DEN | try BER |
| 3 | JFK, ATL, BER | none | stuck: BER goes back into the list, try DEN |
| 4 | JFK, ATL, DEN | ATL | try ATL |
| 5 | JFK, ATL, DEN, ATL | BER | try BER |
| 6 | JFK, ATL, DEN, ATL, BER | none | stuck: go back all the way to JFK, try BOS |
| 7 | JFK, BOS | JFK | try JFK |
| 8 | JFK, BOS, JFK | ATL | try ATL |
| 9 | JFK, BOS, JFK, ATL | BER, DEN | try BER |
| 10 | JFK, BOS, JFK, ATL, BER | none | stuck: try DEN |
| 11 | JFK, BOS, JFK, ATL, DEN | ATL | try ATL |
| 12 | JFK, BOS, JFK, ATL, DEN, ATL | BER | try BER |
| 13 | JFK, BOS, JFK, ATL, DEN, ATL, BER | none | complete: stop |

These are 13 calls, as in Approach 1, because the answer happens to be the last route. In Example 2, the first try succeeds, and 6 calls are enough instead of 16.

#### Java code

```java title="Approach 2: smallest destination first (only for small numbers of tickets)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    public List<String> findItinerary(List<List<String>> tickets) {
        Map<String, List<String>> open = new HashMap<>();         // airport -> destinations of its unused tickets
        for (List<String> t : tickets) open.computeIfAbsent(t.get(0), k -> new ArrayList<>()).add(t.get(1));
        for (List<String> destinations : open.values()) Collections.sort(destinations);

        List<String> route = new ArrayList<>();
        route.add("JFK");
        extend(open, route, tickets.size());
        return route;
    }

    /** Tries to complete the route. Returns true as soon as every ticket is used. */
    private boolean extend(Map<String, List<String>> open, List<String> route, int total) {
        if (route.size() == total + 1) return true;
        List<String> choices = open.get(route.get(route.size() - 1));
        if (choices == null) return false;                        // no ticket ever leaves this airport
        for (int i = 0; i < choices.size(); i++) {
            String to = choices.remove(i);
            route.add(to);
            if (extend(open, route, total)) return true;
            route.remove(route.size() - 1);                       // dead end: put the ticket back
            choices.add(i, to);
        }
        return false;
    }
}
```

#### Time complexity

**Still exponential in the worst case.** For the k round trips from Approach 1, the first try succeeds now, and there are only 2k + 1 calls. But a trap can be built. JFK has a ticket to ATL and a round trip over ZRH. ATL has k round trips. Nothing leads from ATL back to JFK.

The program flies to ATL first. Then it tries the k round trips there in all k! orders, and each time it is stuck with the two ZRH tickets left. I counted 665 calls for k = 5, 27,417 for k = 7, and 219,221 for k = 8. That is 19 tickets. With 300 tickets, k can be 148.

Without a dead end, the search itself needs only E + 1 calls. Taking the first element out of an `ArrayList` moves all others, so the bound is O(E²) simple moves then.

#### Space complexity

**O(E)** for the lists, the route and the recursion, which is up to E + 1 calls deep.

#### The bridge to the next approach

> "In the trap, the mistake is made at the first flight, and I only notice it at the very end. And then I blame the last choice, not the first one. What was wrong with the flight to ATL? After it, the ZRH tickets could never be reached again. I can see that right away: one search from ATL over the unused tickets shows which tickets are still within reach. If one is missing, I don't fly there. Then I never have to go back."

### Approach 3: Look ahead before each flight

#### What I say out loud

> "At each airport, I take the smallest destination and test it before I fly. I search from there and count the unused tickets that I can still reach. If it's all of them, I fly. If not, this ticket has to wait, and I test the next one."

#### Intuition

A ticket that cuts something off has to wait until nothing else is left at this airport. In Example 3, the ticket from JFK to ATL has to wait until the trip to Boston is done.

```text
at JFK, 6 tickets unused

test ATL:  within reach from ATL:  ATL-BER  ATL-DEN  DEN-ATL       3 of 5
           cut off:                JFK-BOS  BOS-JFK                wait!

test BOS:  within reach from BOS:  BOS-JFK  JFK-ATL  ATL-BER
                                   ATL-DEN  DEN-ATL                5 of 5
           fly to BOS
```

Notice that the test costs one search, however many routes there are behind it.

In a two-way graph, this idea is known as **Fleury's algorithm**. The lesson [[a8-euler-path|Euler paths]] shows that version.

#### Algorithm

1. Store the destinations in sorted lists.
2. Repeat until all tickets are used. `left` is the number of tickets that remain after the next flight.
   - Take the smallest destination `to` of the current airport out of its list.
   - Count the unused tickets within reach of `to`, with a [[a8-bfs|breadth-first search]].
   - If the count is `left`, fly to `to`. Otherwise put it back and test the next destination.

#### Why it is correct

**Invariant:** the unused tickets can be used up by a route that starts at the current airport. At the start, the statement guarantees this.

**A ticket that cuts something off can't be next.** A ticket that is out of reach now stays out of reach, because the unused tickets only become fewer.

**A ticket that cuts nothing off can be next.** Count for each airport the unused tickets that leave it, minus those that arrive. For a route to exist, this number must be 1 at the first airport, −1 at the last one, and 0 everywhere else, or 0 everywhere if the route ends where it starts. Flying from a to `to` moves the start of the rest to `to`, and the numbers fit again. If the numbers fit and all tickets are within reach, a route exists. [[cses-teleporters-path|Teleporters Path]] proves this rule. So the invariant holds after the flight.

**The result is the smallest.** At each step the program takes the smallest destination that can still be completed. No valid itinerary can have a smaller name at the first place where it differs.

#### Dry run

Example 3.

| At | Tested | Within reach | Needed | Decision |
|---|---|---|---|---|
| JFK | ATL | 3 | 5 | wait |
| JFK | BOS | 5 | 5 | fly |
| BOS | JFK | 4 | 4 | fly |
| JFK | ATL | 3 | 3 | fly |
| ATL | BER | 0 | 2 | wait |
| ATL | DEN | 2 | 2 | fly |
| DEN | ATL | 1 | 1 | fly |
| ATL | BER | 0 | 0 | fly |

The result is `[JFK, BOS, JFK, ATL, DEN, ATL, BER]`, with 8 searches and without going back.

#### Java code

```java title="Approach 3: look ahead before each flight"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Solution {
    public List<String> findItinerary(List<List<String>> tickets) {
        Map<String, List<String>> open = new HashMap<>();         // airport -> destinations of its unused tickets
        for (List<String> t : tickets) open.computeIfAbsent(t.get(0), k -> new ArrayList<>()).add(t.get(1));
        for (List<String> destinations : open.values()) Collections.sort(destinations);

        List<String> route = new ArrayList<>();
        String at = "JFK";
        route.add(at);
        for (int left = tickets.size() - 1; left >= 0; left--) {  // tickets left after this flight
            List<String> choices = open.get(at);
            for (int i = 0; i < choices.size(); i++) {
                String to = choices.remove(i);
                if (withinReach(to, open) == left) {              // nothing is cut off: fly
                    route.add(to);
                    at = to;
                    break;
                }
                choices.add(i, to);                               // this ticket must wait
            }
        }
        return route;
    }

    /** Counts the unused tickets that leave from airports which can be reached from start. */
    private int withinReach(String start, Map<String, List<String>> open) {
        Set<String> seen = new HashSet<>();
        ArrayDeque<String> queue = new ArrayDeque<>();
        seen.add(start);
        queue.add(start);
        int count = 0;
        while (!queue.isEmpty()) {
            List<String> destinations = open.get(queue.remove());
            if (destinations == null) continue;
            count += destinations.size();
            for (String to : destinations) if (seen.add(to)) queue.add(to);
        }
        return count;
    }
}
```

#### Time complexity

**O(E²) expected**, assuming hash codes spread well.

Each search looks at up to E tickets. How many searches are there per flight? At most two. Suppose the ticket from a to x cuts something off. Then there is no way back from x to a, because from a everything was within reach. So after this ticket, no other ticket from a can ever be used, and it must be the **last** ticket used at a. Only one ticket can be the last. So at most one test fails, and the next one succeeds.

For 300 tickets, that is at most 600 searches with 300 looks each, so 180,000. In one line of 300 tickets, I counted 300 searches and 44,850 looks. In a trap with 299 tickets, it was 373 searches and 55,651 looks. This is far below the rough 10^8 simple steps per second.

#### Space complexity

**O(E)** for the lists, the queue and the set of seen airports. There is no recursion.

#### The bridge to the next approach

> "This is fast enough for 300 tickets. But I found something in the argument: a ticket that has to wait is always the last one used at its airport. In Example 3, I got stuck in BER every time, and BER is the end of the answer. So why do I test at all? I could fly to ATL and BER right away, and remember: this piece belongs to the end. Whatever I find later at ATL or JFK goes in front of it. If I write the journey from the end to the start, then 'goes in front' is only 'append to the list'."

### Approach 4: Write an airport down when its tickets are used up (recommended)

#### What I say out loud

> "I always fly to the smallest destination, without testing. When I'm at an airport with no ticket left, I write it down, and go back to the airport before it. If that one still has a ticket, I use it now. At the end, I have written the journey backwards, so I reverse the list."

#### Intuition

Where can a walk get stuck? Look at any airport. The guaranteed itinerary arrives there as often as it leaves, except at its start and its end. If I arrive at an airport in the middle, there's always a ticket to leave again. So the first time, I can only get stuck at the end of the journey.

So the stuck end isn't a mistake. It's the last airport of the answer, and I can write it down for good. The tickets that are left over form round trips, which start and end at airports of my walk. Each one has to be put in **before** the piece that is already written.

```text
fly the smallest:     JFK --> ATL --> BER     stuck: BER is the end

written, from the end:                                         BER
back at ATL, a ticket is left: ATL --> DEN --> ATL
written:                                 ATL <-- DEN <-- ATL <-- BER
back at JFK, a ticket is left: JFK --> BOS --> JFK
written:      JFK <-- BOS <-- JFK <-- ATL <-- DEN <-- ATL <-- BER

read backwards:  JFK  BOS  JFK  ATL  DEN  ATL  BER
```

Notice that JFK is visited first, but written last. An airport is written only when all of its tickets are used.

This is **Hierholzer's algorithm**. [[cses-mail-delivery|Mail Delivery]] builds it up from putting round trips together by hand. New here are the directions, and the question of the alphabet.

To get the smallest destination, each airport has its own **heap**, in Java a [[a7-priority-queues|PriorityQueue]]: a structure that hands out its smallest element. It also keeps equal tickets.

#### Algorithm

1. For each ticket, add its destination to the heap of its start airport.
2. `visit(airport)`: while the heap of this airport isn't empty, take out the smallest destination and call `visit` for it. After the loop, append the airport to `route`.
3. Call `visit("JFK")`, and reverse `route`.

#### Why it is correct

**Every ticket is used once.** A destination is taken out of its heap when it's used. All tickets can be reached from JFK. A ticket could only stay unused if its airport was never visited, or if the loop there ended early. Neither can happen: the loop ends only with an empty heap, and so every airport within reach gets visited.

**The result is the smallest.** I show that `visit(a)` writes the smallest route for the tickets that are within reach of a, whenever one route from a can use all of them. Let a → b be the smallest ticket of a. There are two cases.

- **The ticket cuts nothing off.** Then the best route starts with it, by the argument of Approach 3. `visit(b)` uses all other tickets and writes the smallest route from b (the same claim, with one ticket less). Then a is appended behind it. After the reversal, a is in front. That is the smallest route.
- **The ticket cuts something off.** Then there is no way from b back to a. So every valid route consists of three pieces: first a round trip from a with the tickets that would be cut off, then the flight a → b, then a tail with the tickets within reach of b.

```text
           round trip from a             a --> b     tail from b
      |------------------------------|-----------|------------------|
                written later                       written first
```

In the second case, `visit(b)` uses exactly the tickets of the tail and writes its smallest route. Then the loop at a goes on with the tickets of the round trip. In a round trip, any ticket of a can be first, since you can enter a circle anywhere. So taking the smallest is right, and from now on nothing is cut off. This piece is written after the tail, so in the reversed list it's before the tail. That is where it belongs. The length of the round trip is fixed, so the smallest round trip together with the smallest tail is the smallest route.

**The 30-second version to say to the interviewer:**

> "I greedily fly to the smallest destination. If a flight turns out to be a one-way street, then it must be the last flight from that airport in every valid itinerary. Because I write airports when I'm done with them, this tail is written first. All round trips that I find later get written after it, so after the reversal they come before it. If the flight isn't a one-way street, taking the smallest first was right anyway."

#### Dry run

Example 3. The stack shows the airports whose calls are still open.

| Step | Open calls | Tickets left at the current airport | Action | `route` |
|---|---|---|---|---|
| 1 | JFK | ATL, BOS | fly to ATL | |
| 2 | JFK, ATL | BER, DEN | fly to BER | |
| 3 | JFK, ATL, BER | none | write BER | BER |
| 4 | JFK, ATL | DEN | fly to DEN | BER |
| 5 | JFK, ATL, DEN | ATL | fly to ATL | BER |
| 6 | JFK, ATL, DEN, ATL | none | write ATL | BER, ATL |
| 7 | JFK, ATL, DEN | none | write DEN | BER, ATL, DEN |
| 8 | JFK, ATL | none | write ATL | BER, ATL, DEN, ATL |
| 9 | JFK | BOS | fly to BOS | BER, ATL, DEN, ATL |
| 10 | JFK, BOS | JFK | fly to JFK | BER, ATL, DEN, ATL |
| 11 | JFK, BOS, JFK | none | write JFK | BER, ATL, DEN, ATL, JFK |
| 12 | JFK, BOS | none | write BOS | BER, ATL, DEN, ATL, JFK, BOS |
| 13 | JFK | none | write JFK | BER, ATL, DEN, ATL, JFK, BOS, JFK |

Reversed: `[JFK, BOS, JFK, ATL, DEN, ATL, BER]`. The wrong flights to ATL and BER were never taken back. They ended up in the right place.

#### Java code

```java title="Approach 4: write airports down when they are finished (recommended)"
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;

class Solution {
    public List<String> findItinerary(List<List<String>> tickets) {
        Map<String, PriorityQueue<String>> open = new HashMap<>(); // airport -> destinations, smallest first
        for (List<String> t : tickets) open.computeIfAbsent(t.get(0), k -> new PriorityQueue<>()).add(t.get(1));

        List<String> route = new ArrayList<>();
        visit("JFK", open, route);
        Collections.reverse(route);                               // it was written from the end to the start
        return route;
    }

    /** Uses up all tickets that leave this airport, and only then writes the airport down. */
    private void visit(String airport, Map<String, PriorityQueue<String>> open, List<String> route) {
        PriorityQueue<String> destinations = open.get(airport);
        while (destinations != null && !destinations.isEmpty()) visit(destinations.remove(), open, route);
        route.add(airport);
    }
}
```

#### Time complexity

**O(E log E)** heap work, and O(E) expected for the hash map. Each ticket goes into a heap once and comes out once, with O(log E) comparisons of three letters each. There is one call of `visit` per ticket, plus the first one. For 300 tickets, that is 301 calls and a few thousand comparisons.

#### Space complexity

**O(E)** for the heaps, and O(E) for the recursion. In one line of 300 tickets, the calls are 301 deep (counted). That is no problem for Java. For a million tickets it would be one, and this leads to the alternative.

#### The bridge to the next approach

> "The recursion is as deep as the longest walk. For 300 tickets I leave it. If the number of tickets had no small limit, I would keep the open calls in my own stack. And since no tickets are added later, I don't need heaps. Sorting once is enough."

### Alternative: The same with an explicit stack

#### What I say out loud

> "The open calls are a stack of airports. I look at the top. If it has a ticket left, I push the destination. If not, I pop it and write it down."

#### Intuition

A recursive call remembers two things: the airport, and where its loop stands. The loop's position is stored in the list of destinations already, since used tickets are removed. So a [[a5-stack|stack]] of airport names is enough.

The destinations are sorted from large to small. Then the smallest is at the end of the list, and removing the last element of an `ArrayList` doesn't move any others.

```text
stack (top on the right)      route
JFK ATL BER                   BER            BER had no ticket: pop, write
JFK ATL DEN ATL               BER            ATL still had one: push
JFK ATL                       BER ATL DEN    two pops
```

Notice that the stack is always one connected walk from JFK.

#### Algorithm

1. Copy the ticket list and sort it by destination, largest first. Add each destination to the list of its airport.
2. Push JFK.
3. While the stack isn't empty: if the top airport has destinations left, remove the last one and push it. Otherwise, pop the airport and append it to `route`.
4. Reverse `route`.

#### Why it is correct

It does the same steps as Approach 4: a push is the start of a call, and a pop is its end. The end of the list is the smallest unused destination, as in the heap.

#### Dry run

Example 3. The 13 steps are the ones in the table of Approach 4. The column "open calls" is the stack, a flight is a push, and "write" is a pop. The result is `[JFK, BOS, JFK, ATL, DEN, ATL, BER]`.

#### Java code

```java title="Alternative: Hierholzer with an explicit stack"
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

class Solution {
    public List<String> findItinerary(List<List<String>> tickets) {
        List<List<String>> sorted = new ArrayList<>(tickets);
        sorted.sort((a, b) -> b.get(1).compareTo(a.get(1)));      // largest destination first
        Map<String, List<String>> open = new HashMap<>();         // the smallest destination is at the end
        for (List<String> t : sorted) open.computeIfAbsent(t.get(0), k -> new ArrayList<>()).add(t.get(1));

        List<String> route = new ArrayList<>();
        ArrayDeque<String> stack = new ArrayDeque<>();            // the airports that are not finished yet
        stack.push("JFK");
        while (!stack.isEmpty()) {
            List<String> destinations = open.get(stack.peek());
            if (destinations != null && !destinations.isEmpty()) {
                stack.push(destinations.remove(destinations.size() - 1));
            } else {
                route.add(stack.pop());                           // no ticket left here: write it down
            }
        }
        Collections.reverse(route);
        return route;
    }
}
```

#### Time complexity

**O(E log E)** for the sort, and O(E) expected for everything else: each ticket is pushed once and popped once.

#### Space complexity

**O(E)** for the lists and the stack. The recursion depth is constant.

## 5. Comparison table

E = number of tickets. "Expected" assumes that hash codes spread well.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Try every route | exponential, k! routes for k round trips | exponential | O(E) |
| 2. Smallest first, first success | O(E²) without dead ends (moves in the lists) | exponential, k! for a trap with k round trips | O(E) |
| 3. Look ahead before each flight | O(E²) | O(E²) hash operations | O(E) |
| 4. Write finished airports | O(E log E) | O(E log E) with O(E) hash operations | O(E), recursion up to E + 1 deep |
| Alternative: explicit stack | O(E log E) | O(E log E) with O(E) hash operations | O(E), no recursion |

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Try every route | The definition as a program | Hopeless from about 20 tickets on | As a reference for tests |
| 2. Smallest first, first success | Short; easy to explain; right | A late dead end costs exponential time | As a first version, if you say its weakness |
| 3. Look ahead before each flight | The proof is direct: each step is the smallest possible one | More code; one or two searches per flight | If you can't justify Approach 4 in the interview |
| 4. Write finished airports | Very short; nearly linear | Needs a good explanation of why it works | The answer in an interview |
| Alternative: explicit stack | Any number of tickets; no heap | A few more lines | If there can be tens of thousands of tickets |

## 6. Which solution to give, and when to stop optimizing

**The solution to give:** Approach 4. Its code takes three minutes. Use the time you save to explain why the dead end is the end of the journey, and why the result is the smallest one.

**Is it optimal?** Nearly. In the worst case, a correct program must read essentially all tickets, so Ω(E) is a lower bound. The factor log E comes from sorting. Names with three letters could be sorted in linear time with [[a3-counting-sort|counting sort]], letter by letter. For 300 tickets, that isn't worth a single line.

**When another one is better in practice:** the explicit stack, if the input can be large. If someone waits for the next flight and can't wait for the whole plan, Approach 3 fits better: it knows each flight right away, while Approach 4 knows the first flight only at the end.

**Where to stop:** after Approach 4. Mention the stack in one sentence.

## 7. Interview script: code it and test it

### What I say while coding

> "`computeIfAbsent` creates the heap when the first ticket from an airport appears. An airport that no ticket leaves has no heap. So `visit` has to handle `null`."

> "I use a `PriorityQueue`, not a `TreeSet`. A set would drop the second of two equal tickets."

> "I take the destination out of the heap *before* the recursive call. The deeper calls may come back to this airport, and they must not see this ticket."

> "It's a `while` loop that asks the heap again each time, not a loop over a fixed list. When a call returns, the deeper calls may have used other tickets of this airport."

> "The line `route.add(airport)` stands after the loop. That one position is the whole algorithm."

> "At the end I reverse. I could also insert at the front of an `ArrayList`, but each insertion there moves all other elements."

### Testing out loud

**A normal case, Example 1:** the walk is JFK, MUC, LHR, SFO, SJC. SJC has no heap, so it is written first. Then the others are written on the way back. Reversed: `[JFK, MUC, LHR, SFO, SJC]`. Correct.

**Example 2:** the walk is JFK, ATL, JFK, SFO, ATL, SFO. It uses all five tickets without a dead end. Result: `[JFK, ATL, JFK, SFO, ATL, SFO]`. Correct.

**A single ticket:** JFK, then ATL. ATL is written, then JFK. Result: `[JFK, ATL]`. Correct.

**A dead end that comes first:** JFK flies to KUL and KUL is written. JFK still has NRT, and the walk goes to NRT and back to JFK. The list is KUL, JFK, NRT, JFK. Reversed: `[JFK, NRT, JFK, KUL]`. Correct.

**Equal tickets:** the heap of JFK holds ATL twice. The walk is JFK, ATL, JFK, ATL. Result: `[JFK, ATL, JFK, ATL]`. Correct.

**A journey that ends at JFK:** the walk is JFK, ATL, JFK, BOS, JFK. Nothing is left. Result: `[JFK, ATL, JFK, BOS, JFK]`. Correct.

**300 tickets in one line:** the recursion is 301 calls deep, and the result has 301 airports. My tests include this input. Correct.

## 8. Time plan for the interview

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 4 min | Tickets once, airports several times, equal tickets, the order |
| Backtracking | 6 min | Sorted order, stop at the first success, a trap that makes it slow |
| From dead end to insight | 10 min | Example 3: where do I get stuck, and what does it mean? |
| Code | 6 min | Heaps, `visit`, reverse |
| Test | 5 min | Example 3 step by step, equal tickets |
| Why the smallest? | 6 min | One-way ticket or not |
| Follow-ups | 6 min | No guarantee, many tickets, two-way tickets |
| Reserve | 2 min | |

**Where the time should go:** into Example 3 on the whiteboard. Draw the walk to BER, and then add the round trips in front of it.

**If you get stuck:**

1. Write Approach 2. It's a correct solution, and it's better to have it than to have nothing.
2. Ask where the search gets stuck. Write down the dead ends of Example 3: BER, BER, BER.
3. If the reversed order confuses you, use Approach 3. It builds the route from the start and is fast enough for 300 tickets.

## 9. Interviewer challenges

### About the idea

#### Your walk flies into the dead end first. Why isn't the answer wrong then?

**What they are testing:** whether you understand the order in which airports are written.

**How to reason:** separate two orders: the order of visiting and the order of writing.

**What I say:** "Because visiting isn't writing. I fly to BER early, but BER is written first, and the list is read backwards. So BER becomes the last airport. Everything that I find later is written later, so it stands before BER in the answer."

**Nuance:** if I wrote the airports on arrival, Example 3 would give `[JFK, ATL, BER, DEN, ATL, BOS, JFK]`. There is no ticket from BER to DEN.

#### Can you get stuck at two different airports?

**What they are testing:** the counting argument behind Euler paths.

**How to reason:** count arrivals and departures at each airport.

**What I say:** "The first walk can only get stuck at the end of the journey. At any other airport, arrivals and departures are equal in number, so after each arrival there's a ticket to leave. For JFK as well: at the start it has one more departure, or the same number if the journey ends there. After the first walk, all airports are balanced. Each later walk is a round trip, and it gets stuck at the airport where it started."

**Nuance:** in Example 3, the walk from DEN gets stuck at ATL, not at BER. That is no contradiction: at that moment ATL was the start of the round trip.

#### Why does the greedy choice give the smallest route, and not only a valid one?

**What they are testing:** a proof, not a feeling.

**How to reason:** ask when the smallest ticket is *not* the next flight in the answer.

**What I say:** "Only if it cuts off other tickets. Then there's no way back, so it is the last flight from this airport in every valid itinerary. No choice exists there. My algorithm puts it last automatically, because its tail is written first. In all other cases, the smallest ticket really comes next."

**Nuance:** this needs that all names have the same length. With names of different lengths, comparing the single string and comparing airport by airport can give different answers.

### About the implementation

#### What if there are a million tickets?

**What they are testing:** whether you know the cost of recursion.

**How to reason:** find the longest chain of open calls.

**What I say:** "The recursion can be as deep as the number of tickets. With a million it would overflow the call stack. I'd use my own stack: push a destination, or pop and write. And I'd sort once instead of using heaps."

**Nuance:** how deep Java's recursion can go depends on the stack size and the frame size, so I wouldn't promise a number. For 300 tickets, 301 calls are harmless.

## 10. Follow-up questions the interviewer might ask

**"There may be no valid itinerary. How do you notice it?"**
Run the same algorithm. Then check that the route has E + 1 airports, and that each neighbouring pair really is a ticket. Or count before: JFK has one departure more than arrivals and one other airport has one arrival more, or all are balanced. And all tickets must be within reach of JFK. O(E) expected extra time, O(E) space.

**"The start is not given."**
Look for the airport with one departure more than arrivals. If there is none, the journey is a round trip, and the smallest start is the smallest airport that has a ticket. O(E log E) time, O(E) space.

**"Return the largest route in the alphabet."**
Use heaps that give the largest destination first. The proof only uses that the destinations have some order, so it works for the reversed order too. O(E log E) time, O(E) space.

**"Each ticket can be used in either direction, but only once."**
Then the graph is two-way. Each ticket is stored at both airports, with a mark for "used", as in [[cses-mail-delivery|Mail Delivery]]. O(E log E) time with sorted lists, O(E) space.

**"Return all valid itineraries."**
There can be k! of them for k round trips, so exponential time can't be avoided: the output itself is that large. Use Approach 1, and test each flight as in Approach 3. Then no branch ends in a dead end, and the time is O(number of routes · E²) as an upper bound. O(E) space beyond the output.

**"Visit every airport exactly once, instead of using every ticket."**
This looks similar, but it's a different kind of problem, a Hamiltonian path. No algorithm with polynomial time is known. For up to about 20 airports, use sets as bits, as in [[cses-hamiltonian-flights|Hamiltonian Flights]]: O(2^n · n²) time.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Always flying to the smallest and stopping when stuck.** Example 3 gives `[JFK, ATL, BER]`, with four tickets left. Both LeetCode examples pass with this mistake, so they don't reveal it.
- **Treating a dead end as an error.** This leads to backtracking. The dead end is the last airport of the answer.
- **Marking airports as visited.** Airports can be visited many times. Only tickets are used up.
- **Calling the sorted backtracking fast.** It is, as long as no dead end shows up late. The trap in Approach 2 needs 219,221 calls for 19 tickets.

### Implementation mistakes

> [!MISTAKE] Writing the airport before the loop
> If `route.add(airport)` stands before the loop and the reversal is left out, Example 3 gives `[JFK, ATL, BER, DEN, ATL, BOS, JFK]` (verified). This contains flights without a ticket. Examples 1 and 2 are still right, because their walks have no dead end.

- **Forgetting to reverse.** Example 3 gives `[BER, ATL, DEN, ATL, JFK, BOS, JFK]` (verified).
- **Using a set for the destinations.** For the equal tickets JFK–ATL, ATL–JFK, JFK–ATL, a `TreeSet` gives `[JFK, ATL, JFK]`: one ticket is lost (verified).
- **Leaving out the sorting.** With plain lists in the order of the input, Example 2 gives `[JFK, SFO, ATL, JFK, ATL, SFO]` (verified). It is valid, but not the smallest.
- **Missing the `null` check.** In Example 1, no ticket leaves SJC, so `open.get("SJC")` is `null`, and the program ends with a `NullPointerException` (verified).
- **Looping over the heap with `for (String to : destinations)` without removing.** The walk JFK, ATL, JFK, ATL, … never ends, and Example 2 ends with a `StackOverflowError` (verified). In addition, the iterator of a `PriorityQueue` doesn't promise any order.

## 12. Pattern recognition

**The pattern:** use every edge of a graph exactly once, an Euler path. Walk until you are stuck, write down what is finished, and let later round trips slip in before it.

**Signals in the problem statement:**

- "Use all the tickets once and only once": the *connections* must be used up, not the places.
- Places may be visited again.
- The pieces have a start and an end, and neighbouring pieces must fit together: tickets, dominoes, overlapping words.
- A solution is guaranteed, or can be checked by counting arrivals and departures.

**Related problems in this list:**

- [[cses-mail-delivery|Mail Delivery]]: the same algorithm on two-way streets, built from the beginning.
- [[cses-teleporters-path|Teleporters Path]]: one-way connections, with the test whether a route exists.
- [[cses-de-bruijn-sequence|De Bruijn Sequence]]: the graph is hidden. All bit strings of one length are its edges.
- [[cses-hamiltonian-flights|Hamiltonian Flights]]: every *place* once, which is much harder.
- [[nc-course-schedule-ii|Course Schedule II]]: there, too, writing a vertex when it is finished and reversing gives an order.

**Takeaway:** a dead end can be information. If you can only get stuck in one place, you have found the end of the answer.

## 13. 60-second revision card

**Key insight:** the walk can only get stuck at the end of the journey. So write airports down when they have no tickets left, and read the list backwards.

**Invariant:** the written list is a finished tail of the answer. Whatever is found later belongs in front of it.

**Complexity:** O(E log E) time, O(E) space, recursion up to E + 1 deep.

**Code skeleton:**

```java title="Reconstruct Itinerary with Hierholzer"
import java.util.*;

class Solution {
    public List<String> findItinerary(List<List<String>> tickets) {
        Map<String, PriorityQueue<String>> open = new HashMap<>();
        for (List<String> t : tickets) open.computeIfAbsent(t.get(0), k -> new PriorityQueue<>()).add(t.get(1));
        List<String> route = new ArrayList<>();
        visit("JFK", open, route);
        Collections.reverse(route);
        return route;
    }

    private void visit(String airport, Map<String, PriorityQueue<String>> open, List<String> route) {
        PriorityQueue<String> destinations = open.get(airport);
        while (destinations != null && !destinations.isEmpty()) visit(destinations.remove(), open, route);
        route.add(airport);
    }
}
```

**Main traps:**

- Write the airport after the loop, not before it.
- Reverse at the end.
- Heap or sorted list, not a set: equal tickets count.
- Airports without a departing ticket have no heap.
- Take the ticket out before the recursive call.

**What to say in one breath:** "Tickets are edges, and I need a route that uses every edge once. I always fly to the smallest destination. When an airport has no tickets left, I write it down. The first one that I write is the end of the journey, and later round trips land in front of it. Reversed, that's the answer. It's the smallest one, because a ticket that comes too early is a one-way ticket, and that is always the last one used at its airport."
