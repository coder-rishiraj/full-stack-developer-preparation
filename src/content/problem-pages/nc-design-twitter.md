---
problemId: nc-design-twitter
title: Design Twitter
source: neetcode
sourceUrl: https://leetcode.com/problems/design-twitter/
difficulty: medium
patterns: [heap, priority-queue, k-way-merge, linked-list, hash-map, design]
relatedLessons: [a7-k-way-merge, a7-priority-queues, a7-min-heap, a4-singly-linked-lists, a2-hashing, a1-custom-classes]
companies: []
timeToSolve: 40
---

## 1. Problem restatement

Build the core of a small social network. Users post messages, called tweets, and follow or unfollow other users. The interesting question is: what does a user see when opening the app?

Write a class `Twitter` with a constructor and four methods:

- `postTweet(userId, tweetId)`: this user posts the tweet with this ID. No ID is used twice.
- `getNewsFeed(userId)`: returns the IDs of the 10 most recent tweets, newest first, among the tweets of this user and of everybody this user follows. If there are fewer than 10, it returns all of them.
- `follow(followerId, followeeId)`: the first user starts to follow the second one.
- `unfollow(followerId, followeeId)`: the first user stops following the second one.

**Example** (the LeetCode example)

| Call | Returns | Why |
|---|---|---|
| `postTweet(1, 5)` | | User 1 posts tweet 5 |
| `getNewsFeed(1)` | `[5]` | Own tweets belong to the feed |
| `follow(1, 2)` | | |
| `postTweet(2, 6)` | | User 2 posts tweet 6 |
| `getNewsFeed(1)` | `[6, 5]` | 6 was posted after 5, so it comes first |
| `unfollow(1, 2)` | | |
| `getNewsFeed(1)` | `[5]` | The tweets of user 2 are gone from this feed |

The last call matters. A feed is not a mailbox that keeps what was once delivered. It depends on who is followed *now*.

**What the problem statement guarantees**

- User IDs lie between 1 and 500.
- 0 ≤ tweetId ≤ 10^4, and all tweet IDs are different.
- At most 3 · 10^4 calls to the four methods together.
- A user cannot follow themself.

## 2. Practice first: try it before reading on

If you have not solved this yourself, stop here. A correct version takes about 15 minutes. The value of the exercise lies in saying what your version wastes and removing it.

**How to practise**

1. Set a timer for 40 minutes and talk out loud.
2. List what the class has to remember. Decide on a structure for each thing before you write a method.
3. Write a correct `getNewsFeed` first, however slow.
4. Then ask: for a user who follows 3 people with 1,000 tweets each, how many tweets did my code touch to return 10?
5. Test the calls that change nothing, such as unfollowing somebody who was never followed.

Open a hint only after a few minutes without progress.

> [!HINT] Hint 1: a small nudge
> The tweets of one person arrive in order of time. So each person's own tweets are already sorted, without any work from you. Which single tweet of each person can be the newest one in the feed?

> [!HINT] Hint 2: the kind of tool you need
> You have several sorted sequences and want the first 10 elements of their combination. Compare only the front of each sequence. After you take one element, only one front changes. A priority queue finds the best front without looking at all of them again.

> [!HINT] Hint 3: almost the whole plan
> Give each tweet a time from a counter and a link to the previous tweet of the same author. A hash map leads from each user to the newest tweet. For a feed, put the newest tweet of the user and of each followed user into a max-heap ordered by time. Up to 10 times: take the top, add its ID to the answer, and push the older tweet it links to.

**Check yourself before revealing the walkthrough**

- [ ] My class returns `[5]`, `[6, 5]`, `[5]` on the example
- [ ] A user who follows nobody sees their own tweets
- [ ] The order comes from the time of posting, not from the tweet ID
- [ ] Unfollowing a stranger, or an unknown user, does not crash
- [ ] Following twice does not show tweets twice
- [ ] I can say how many tweets one feed touches

## 3. Interview script: understand the problem (≈5 min)

**Me:** Before I choose structures, I want to pin down the feed. It contains the tweets of the people I follow plus my own?

**Interviewer:** Yes, your own tweets too.

**Me:** Suppose user 2 posted three tweets yesterday and I follow them today. Do I see yesterday's tweets?

**Interviewer:** Yes. The feed depends on whom you follow at the moment you ask.

**Me:** Then unfollowing also removes their old tweets from my feed. That tells me something: if I stored ready-made feeds, both calls would have to rewrite them. Computing the feed on request looks safer for a start.

**Interviewer:** Go on.

**Me:** Is there a time stamp? `postTweet` gets only two IDs. Can I use the tweet ID as the time?

**Interviewer:** No, the IDs are arbitrary. What counts is the order of the calls.

**Me:** So I need my own counter. What about odd calls: following somebody twice, unfollowing somebody I don't follow, asking for the feed of a user who has done nothing?

**Interviewer:** Following twice is the same as once. Unfollowing a stranger does nothing. An unknown user has an empty feed.

**Me:** Let me run a small case. User 1 posts 9. User 1 follows 2. User 2 posts 4. User 1 posts 7. The feed of user 1 is 7, 4, 9. Sorted by ID it would be 9, 7, 4, so the ID really doesn't help. User 2 follows nobody, so their feed is only 4.

**Interviewer:** Right.

### Given constraints

| Constraint | How it shapes the solution |
|---|---|
| Only the 10 newest tweets are returned | Work that sorts or collects everything is mostly wasted. This is the lever for a better solution. |
| At most 3 · 10^4 calls | Even reading all tweets for each feed may be fast enough. I should compute the number and not guess. |
| All tweet IDs differ, 0 ≤ tweetId ≤ 10^4 | There are at most 10,001 tweets in total. |
| User IDs from 1 to 500 | A user follows at most 499 others. Arrays indexed by user would work; hash maps do not depend on the limit. |
| A user cannot follow themself | Own tweets need their own step. I must not wait for a "self-follow" to bring them in. |

### Clarifications confirmed by the interviewer

| Clarification | How it shapes the solution |
|---|---|
| The feed uses the current follow relation, also for old tweets | Computing the feed on request is correct without extra care. |
| The order is the order of the `postTweet` calls | One counter for all users, increased with each tweet. |
| Following twice equals following once | Store the followed users in a set, not in a list. |
| Unfollowing a stranger does nothing, unknown users have empty feeds | Every lookup of a user must handle "nothing stored". |

### My assumptions

| Assumption | Why I state it |
|---|---|
| Users need no registration | A user exists as soon as an ID appears in a call. |
| One thread uses the object | The counter and the maps are not protected. |
| The caller may change the returned list | I return a new list each time, never an internal one. |

### Edge cases I will keep in mind

- Nobody has posted, or the user is unknown: an empty list.
- A user who follows nobody still sees their own tweets.
- Tweet ID 0 is a real tweet.
- Unfollowing somebody who was never followed, also as the very first call.
- Following twice, then unfollowing once.
- Following after the tweets were posted, unfollowing, following again.
- Following is one-way.
- Tweet IDs that do not grow with time.
- Exactly 10 tweets, and 11 tweets.

## 4. Think out loud: from first idea to best solution

Throughout, **t** is the number of all tweets so far (t ≤ 10,001). For one feed, **f** is the number of authors in it, which means the followed users plus the user themself (f ≤ 500), and **m** is the number of tweets those authors have posted (m ≤ t).

All three approaches use the same example. User 1 follows users 2 and 3. User 4 is a stranger. Each tweet ID starts with its author, so 203 is the third tweet of user 2.

```text
time     1    2    3    4    5    6    7    8    9   10   11   12   13
tweet  201  301  202  101  401  203  302  204  102  205  303  402  206
author   2    3    2    1    4*   2    3    2    1    2    3    4*   2

* user 4 is not followed by user 1
```

Eleven of the 13 tweets are relevant for user 1. The feed has room for ten: 206, 303, 205, 102, 204, 302, 203, 101, 202, 301. The oldest one, 201, does not fit.

### Approach 1: One global log, read backwards (slow when strangers post a lot)

#### What I say out loud

> "I'll store every tweet in one list, in the order of the calls. For a feed I walk from the end, which is from newest to oldest, and pick the tweets whose author is me or somebody I follow. After ten hits I stop. Following is a set per user."

#### Intuition

The list is a diary of the whole network. Reading it backwards visits the tweets exactly in the order the feed wants. So nothing has to be sorted and no time stamp is needed: the position in the list is the time.

```text
          oldest                                              newest
log       201 301 202 101 401 203 302 204 102 205 303 402 206
          2   3   2   1   4   2   3   2   1   2   3   4   2
                                                      ^   ^ start here
                                                      |
                                      not followed: read, but skipped
```

Notice the two tweets of user 4. They cost a step each and bring nothing. Two are harmless. Ten thousand of them are not.

#### Algorithm

1. `log`: a list of pairs {author, tweetId}, oldest first.
2. `following`: a map from user to the set of users they follow.
3. `getNewsFeed(userId)`: go through `log` from the end. If the author is `userId` or is in the set, add the tweet ID. Stop at 10 tweets or at the start of the log.
4. `follow` adds to the set, `unfollow` removes from it, if there is a set.

#### Why it is correct

- A tweet is added only if its author is the user or a followed user, so nothing foreign gets in.
- The scan visits tweets from newest to oldest. When it stops at ten, every relevant tweet it has not seen is older than all ten.
- If it reaches the start, it has seen every tweet, so the feed holds all relevant ones.
- Each tweet is stored once and visited at most once, so there are no duplicates.

#### Dry run

`getNewsFeed(1)`. The scan starts at index 12.

| i | Author | Tweet | Decision | Feed size afterwards |
|---|---|---|---|---|
| 12 | 2 | 206 | followed: add | 1 |
| 11 | 4 | 402 | a stranger: skip | 1 |
| 10 | 3 | 303 | followed: add | 2 |
| 9 | 2 | 205 | followed: add | 3 |
| 8 | 1 | 102 | own tweet: add | 4 |
| 7 | 2 | 204 | followed: add | 5 |
| 6 | 3 | 302 | followed: add | 6 |
| 5 | 2 | 203 | followed: add | 7 |
| 4 | 4 | 401 | a stranger: skip | 7 |
| 3 | 1 | 101 | own tweet: add | 8 |
| 2 | 2 | 202 | followed: add | 9 |
| 1 | 3 | 301 | followed: add; ten tweets, so stop | 10 |

Index 0, tweet 201, is never read. The feed is `[206, 303, 205, 102, 204, 302, 203, 101, 202, 301]`.

#### Java code

```java title="Approach 1: one global log, read backwards"
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Twitter {
    private static final int FEED_SIZE = 10;

    private final List<int[]> log = new ArrayList<>();               // {author, tweetId}, oldest first
    private final Map<Integer, Set<Integer>> following = new HashMap<>();

    public Twitter() {
    }

    public void postTweet(int userId, int tweetId) {
        log.add(new int[] {userId, tweetId});
    }

    public List<Integer> getNewsFeed(int userId) {
        Set<Integer> followees = following.getOrDefault(userId, Set.of());
        List<Integer> feed = new ArrayList<>();
        for (int i = log.size() - 1; i >= 0 && feed.size() < FEED_SIZE; i--) {
            int author = log.get(i)[0];
            if (author == userId || followees.contains(author)) {
                feed.add(log.get(i)[1]);
            }
        }
        return feed;
    }

    public void follow(int followerId, int followeeId) {
        following.computeIfAbsent(followerId, id -> new HashSet<>()).add(followeeId);
    }

    public void unfollow(int followerId, int followeeId) {
        Set<Integer> followees = following.get(followerId);
        if (followees != null) {
            followees.remove(followeeId);
        }
    }
}
```

`Set.of()` is an empty set that cannot be changed. It serves as the answer for a user who has no set yet, and `getNewsFeed` only reads it.

#### Time complexity

- `postTweet`, `follow`, `unfollow`: **O(1) expected**, assuming hash codes spread well. Appending to an `ArrayList` is O(1) amortized: a rare resize is paid for by the many cheap appends.
- `getNewsFeed`: **O(t) expected**. The loop runs over at most t tweets, with one set lookup each.

The worst case is a user whose authors have posted fewer than 10 tweets, while strangers fill the log. With 10,001 tweets by strangers and the remaining 19,999 calls as feeds, the loop body runs 200,009,999 times. I counted that with a counter in the code. By the rough guide of 10^8 simple steps per second, that is about two seconds.

If the followed users are active, the scan stops early. In the best case it reads 10 tweets.

#### Space complexity

**O(t + e)**, where e is the number of stored follow pairs. A feed needs only its result list of at most 10 numbers.

#### The bridge to the next approach

> "The scan has a good property: it stops early. Its weakness is that it reads the tweets of people I don't follow. The cost depends on the activity of the whole network, and that is what grows. Which information would avoid that? I need to reach the tweets of one author directly. So I group the tweets by author, in a map from user to their list. The price is that I lose the common order, so each tweet needs a time stamp."

### Approach 2: Tweets per author, collect and sort (too much sorting)

#### What I say out loud

> "Now each user has a list of tweets with time stamps. For a feed I collect the lists of all authors I care about, sort by time, newest first, and take the first ten. Strangers cost nothing any more. But I sort everything to use ten."

#### Intuition

Picture one pile of letters per author. For a feed, take the right piles, throw them together, put everything in order, and read the first ten.

```text
tweetsOf   1 -> (4:101) (9:102)
           2 -> (1:201) (3:202) (6:203) (8:204) (10:205) (13:206)
           3 -> (2:301) (7:302) (11:303)
           4 -> (5:401) (12:402)              not touched for user 1

(time:tweet), and in each list the times go up
```

Notice that each list is already in order of time. Throwing them together destroys that order, and the sort then rebuilds it.

#### Algorithm

1. `clock` counts the tweets of all users. Each `postTweet` increases it and appends {time, tweetId} to the author's list.
2. `getNewsFeed(userId)`:
   - build a set of authors: the followed users plus `userId`;
   - collect all their tweets;
   - sort by time, largest first;
   - return the IDs of the first 10, or of all if there are fewer.

#### Why it is correct

- The set of authors contains exactly the user and the users they follow, each once. So every relevant tweet is collected once, and no other.
- The clock grows with every tweet, so different tweets have different times, and "larger time" means "posted later".
- After the sort, the first 10 are the 10 newest.

The clock must be shared by all users. With one counter per author, the third tweet of one user and the third tweet of another would have the same time.

#### Dry run

`getNewsFeed(1)`. The authors are 1, 2 and 3.

| Step | Candidates (time:tweet) |
|---|---|
| Add the list of user 1 | 4:101, 9:102 |
| Add the list of user 2 | 4:101, 9:102, 1:201, 3:202, 6:203, 8:204, 10:205, 13:206 |
| Add the list of user 3 | the eight above, then 2:301, 7:302, 11:303 |
| Sort by time, largest first | 13:206, 11:303, 10:205, 9:102, 8:204, 7:302, 6:203, 4:101, 3:202, 2:301, 1:201 |
| Take the first 10 | everything except 1:201 |

The feed is `[206, 303, 205, 102, 204, 302, 203, 101, 202, 301]`, the same as before. Eleven tweets were collected and sorted.

#### Java code

```java title="Approach 2: tweets per author, collect and sort"
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

class Twitter {
    private static final int FEED_SIZE = 10;

    private final Map<Integer, List<int[]>> tweetsOf = new HashMap<>(); // author -> {time, tweetId}, oldest first
    private final Map<Integer, Set<Integer>> following = new HashMap<>();
    private int clock = 0;

    public Twitter() {
    }

    public void postTweet(int userId, int tweetId) {
        tweetsOf.computeIfAbsent(userId, id -> new ArrayList<>()).add(new int[] {++clock, tweetId});
    }

    public List<Integer> getNewsFeed(int userId) {
        List<int[]> candidates = collectTweets(userId);
        candidates.sort((a, b) -> Integer.compare(b[0], a[0])); // newest first

        List<Integer> feed = new ArrayList<>();
        for (int i = 0; i < candidates.size() && i < FEED_SIZE; i++) {
            feed.add(candidates.get(i)[1]);
        }
        return feed;
    }

    public void follow(int followerId, int followeeId) {
        following.computeIfAbsent(followerId, id -> new HashSet<>()).add(followeeId);
    }

    public void unfollow(int followerId, int followeeId) {
        Set<Integer> followees = following.get(followerId);
        if (followees != null) {
            followees.remove(followeeId);
        }
    }

    /** Every tweet of the user and of everybody the user follows, in no particular order. */
    private List<int[]> collectTweets(int userId) {
        Set<Integer> authors = new HashSet<>(following.getOrDefault(userId, Set.of()));
        authors.add(userId);               // a set, so nobody is counted twice
        List<int[]> tweets = new ArrayList<>();
        for (int author : authors) {
            tweets.addAll(tweetsOf.getOrDefault(author, List.of()));
        }
        return tweets;
    }
}
```

`authors` is a copy. If I added `userId` to the stored set itself, the user would follow themself from then on.

#### Time complexity

- `postTweet`, `follow`, `unfollow`: **O(1) expected**.
- `getNewsFeed`: **O(f + m log m) expected**. Collecting visits f lists with m tweets in total. Sorting m tweets takes O(m log m) comparisons.

If one user follows all 499 others, then m is the number of all tweets. With 10,001 tweets spread over 500 authors in turn, one feed took 86,811 comparisons in an instrumented run. The calls that are left, about 19,500, would need 1.7 · 10^9. That is more than ten seconds by the rough guide.

So this is not better than Approach 1 in every case. It wins when the user follows few people in a busy network. It loses when they follow many.

#### Space complexity

**O(m)** for the collected candidates of one feed, on top of the O(t + e) that the class stores.

#### The bridge to the next approach

> "I sort m tweets and use ten. A first cut: no author can have more than ten tweets in the feed, so the last ten of each list are enough. That gives at most 10 · f candidates, 5,000 here, whatever the history looks like. Already much better."

> "But I'm still throwing sorted lists together. The newest tweet of the feed must be the newest tweet of *some* author. So I only have to compare f tweets, the last one of each list. After I take one, only that author's candidate changes: the next one is their previous tweet. So the question is always 'which of these f candidates is the newest?', about a set in which one element is replaced at a time. That is what a heap is for."

### Approach 3: Merge the authors' tweets with a heap, stop at ten (recommended)

#### What I say out loud

> "Each author's tweets form a list from newest to oldest. The feed is the beginning of the merged order of f sorted lists. I keep one candidate per author in a max-heap ordered by time. Ten times I take the top, and push the next older tweet of the same author. The history behind those candidates is never touched."

> "I store the tweets as linked nodes. Each tweet points to the previous tweet of its author. Then 'the next older one' is one reference, and the map needs to know only the newest tweet of each user."

#### Intuition

A **heap** keeps a changing set and always gives you its best element at the top. Reading the top is O(1), adding and removing are O(log s) for s elements. The [[a7-min-heap|heap lesson]] shows how. In Java it is the class `PriorityQueue`.

Combining several sorted sequences by comparing only their fronts is called a **k-way merge**. The [[a7-k-way-merge|lesson on it]] merges everything. Here we stop after ten elements.

```mermaid title="One candidate per author; the arrows lead to older tweets"
flowchart LR
    U2["user 2"] --> A["206 @13"] --> B["205 @10"] --> C["204 @8"] --> D["..."]
    U3["user 3"] --> E["303 @11"] --> F["302 @7"] --> G["301 @2"]
    U1["user 1"] --> H["102 @9"] --> I["101 @4"]
```

`206 @13` means tweet 206, posted at time 13. The heap starts with the three tweets next to the users: 206, 303 and 102. Notice that nothing further right can be newer than the tweet in front of it. So the newest tweet of all is among those three.

Here are the first steps. The heap is written from newest to oldest.

```text
heap                         take        its author's next tweet
206@13  303@11  102@9        206@13      205@10 goes in
303@11  205@10  102@9        303@11      302@7  goes in
205@10  102@9   302@7        205@10      204@8  goes in
102@9   204@8   302@7        ...
```

Notice that the heap never has more than three elements here, one per author, however long the lists are.

#### Algorithm

1. A `Tweet` has an ID, a time, and a reference `older` to the previous tweet of the same author.
2. `newestOf`: a map from user to their newest tweet. `postTweet` creates a tweet whose `older` is the current entry, and replaces the entry.
3. `getNewsFeed(userId)`:
   - push the newest tweet of the user, if there is one;
   - push the newest tweet of each followed user, if there is one;
   - while the heap is not empty and the feed has fewer than 10 tweets: take the newest tweet, append its ID, and push its `older` if there is one.

#### Why it is correct

**Invariant (before each step of the loop):** for each author in the feed, the heap holds that author's newest tweet that is not in the feed yet, if there is one.

- At the start the feed is empty, and the heap holds the newest tweet of each author.
- Along `older`, times go down. So each tweet that is not taken is at most as new as its author's candidate. The top of the heap is the newest candidate, so it is the newest tweet that is not taken.
- After it is taken, its `older` becomes the candidate of that author. The other authors are not affected.

So the loop appends the relevant tweets in order from newest to oldest. If it stops at 10, those are the 10 newest. If the heap runs empty, every relevant tweet has been taken.

There are no duplicates: each author enters the heap once at the start, and each tweet is the `older` of at most one other tweet.

**The 25-second version to say to the interviewer:**

> "Every author's tweets are linked from newest to oldest. The heap holds the newest unused tweet of each author. Everything behind a candidate is older than it, so the top of the heap is the newest unused tweet overall. I take it, and its predecessor takes its place. After ten steps I have the ten newest, in order."

#### Dry run

`getNewsFeed(1)`. The heap is written from newest to oldest. The `PriorityQueue` only promises where the top is; the rest has no visible order.

| Step | Taken | Its `older` | Heap afterwards | What happened |
|---|---|---|---|---|
| start | | | 206@13, 303@11, 102@9 | newest tweet of users 2, 3 and 1 |
| 1 | 206@13 | 205@10 | 303@11, 205@10, 102@9 | user 2 offers their next tweet |
| 2 | 303@11 | 302@7 | 205@10, 102@9, 302@7 | user 3 offers their next tweet |
| 3 | 205@10 | 204@8 | 102@9, 204@8, 302@7 | |
| 4 | 102@9 | 101@4 | 204@8, 302@7, 101@4 | an own tweet |
| 5 | 204@8 | 203@6 | 302@7, 203@6, 101@4 | |
| 6 | 302@7 | 301@2 | 203@6, 101@4, 301@2 | |
| 7 | 203@6 | 202@3 | 101@4, 202@3, 301@2 | |
| 8 | 101@4 | none | 202@3, 301@2 | user 1 has no more tweets, the heap shrinks |
| 9 | 202@3 | 201@1 | 301@2, 201@1 | |
| 10 | 301@2 | none | 201@1 | ten tweets: stop, although the heap is not empty |

The feed is `[206, 303, 205, 102, 204, 302, 203, 101, 202, 301]`. The tweets of user 4 were never touched.

#### Java code

```java title="Approach 3: merge with a heap, stop at ten (recommended)"
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;

class Twitter {
    private static final int FEED_SIZE = 10;

    /** One tweet, linked to the previous tweet of the same author. */
    private static class Tweet {
        final int id;
        final int time;
        final Tweet older;

        Tweet(int id, int time, Tweet older) {
            this.id = id;
            this.time = time;
            this.older = older;
        }
    }

    private final Map<Integer, Tweet> newestOf = new HashMap<>();   // author -> newest tweet
    private final Map<Integer, Set<Integer>> following = new HashMap<>();
    private int clock = 0;

    public Twitter() {
    }

    public void postTweet(int userId, int tweetId) {
        newestOf.put(userId, new Tweet(tweetId, ++clock, newestOf.get(userId)));
    }

    public List<Integer> getNewsFeed(int userId) {
        PriorityQueue<Tweet> heads = new PriorityQueue<>((a, b) -> Integer.compare(b.time, a.time));
        addNewest(heads, userId);
        for (int followee : following.getOrDefault(userId, Set.of())) {
            if (followee != userId) {      // own tweets are in already
                addNewest(heads, followee);
            }
        }

        List<Integer> feed = new ArrayList<>();
        while (!heads.isEmpty() && feed.size() < FEED_SIZE) {
            Tweet tweet = heads.poll();    // the newest tweet that is not in the feed yet
            feed.add(tweet.id);
            if (tweet.older != null) {
                heads.add(tweet.older);    // its author's next candidate
            }
        }
        return feed;
    }

    public void follow(int followerId, int followeeId) {
        following.computeIfAbsent(followerId, id -> new HashSet<>()).add(followeeId);
    }

    public void unfollow(int followerId, int followeeId) {
        Set<Integer> followees = following.get(followerId);
        if (followees != null) {
            followees.remove(followeeId);
        }
    }

    private void addNewest(PriorityQueue<Tweet> heads, int author) {
        Tweet newest = newestOf.get(author);
        if (newest != null) {              // this author may never have posted
            heads.add(newest);
        }
    }
}
```

`Integer.compare(b.time, a.time)` puts the larger time first. A `PriorityQueue` hands out the smallest element by its comparator, so the reversed comparison turns it into a max-heap.

The check `followee != userId` cannot fail under the stated rules. It costs one comparison and protects the invariant "each author once" if somebody drops the rule later.

#### Time complexity

- `postTweet`, `follow`, `unfollow`: **O(1) expected**.
- `getNewsFeed`: **O(f log f) expected**. The first part pushes up to f tweets, O(log f) each. The loop runs at most 10 times, with one removal and one insertion of O(log f) each. With the feed length as a variable L, the total is O((f + L) log f).

Neither t nor m appears. A user with a million old tweets costs as much as a user with ten.

For f = 500 authors I counted the comparisons of one feed. It took 3,666 when each pushed tweet was newer than all before it, so that it had to rise to the top. In 200 runs with random authors, the largest count was 1,379. With 19,500 such feeds, the bad case adds up to about 7 · 10^7 comparisons. That is under a second by the rough guide, and Approach 2 needed 1.7 · 10^9 in the same situation.

#### Space complexity

**O(f)** for the heap of one feed, and O(t + e) for everything the class stores: one node per tweet, one map entry per user, one set entry per follow pair. The class has to remember the tweets and the follow pairs, so that part cannot be avoided.

## 5. Comparison table

t = all tweets, f = authors in this feed including the user, m = tweets of these authors, e = stored follow pairs. The table is about `getNewsFeed`. The other three methods are O(1) expected in all approaches.

| Approach | Expected time | Worst-case time | Auxiliary space |
|---|---|---|---|
| 1. Global log | O(t), stops after ten hits | O(t) lookups, each slower if hashes collide | O(1) per feed |
| 2. Collect and sort | O(f + m log m) | the same plus slower lookups if hashes collide | O(m) per feed |
| 3. Heap merge | O(f log f) | the same plus slower lookups if hashes collide | O(f) per feed |

All three store O(t + e) between the calls. Lookups in a `HashMap` are O(1) on average, assuming hash codes spread well. Here the keys are small integers, which spread well in practice.

| Approach | Pros | Cons | When to pick it |
|---|---|---|---|
| 1. Global log | Shortest code, no time stamps, no sorting | Reads the tweets of strangers | A small network, or most users follow very active people |
| 2. Collect and sort | Ignores strangers; easy to explain | Sorts the complete history of each author | As a step on the way, or when each author has few tweets |
| 3. Heap merge | Independent of the length of any history | A comparator and a linked node to get right | The interview answer |

## 6. Which solution to give, and when to stop optimizing

Give **Approach 3**. Describe Approach 1 in two sentences first, because it is a real solution: under these limits its worst case is about 2 · 10^8 small steps. Say that its cost grows with the whole network, and then move to the grouped version.

**Is it optimal?** For a structure that computes the feed on request, nearly. Each of the f authors may have the newest tweet, so in the worst case all f must be looked at. That gives a lower bound of Ω(f) for a feed without prepared data. The factor log f comes from pushing one by one. Building the heap in one go would take O(f), and the total would be O(f + 10 log f). Java's `PriorityQueue` has no constructor that takes a collection *and* a comparator. With `Comparable` tweets, `new PriorityQueue<>(collection)` does it. For f ≤ 500 I would mention this and not write it.

**When Approach 1 is better in practice:** if a user follows nearly everybody, the global log finds ten hits after a few steps, while the heap first loads up to 500 candidates. The heap wins on the guarantee, not in every single case.

**Where to stop:** after Approach 3 works and you have named the other design, writing each tweet into the feeds of all followers. That is a follow-up question, not a better answer here.

## 7. Interview script: code it and test it

### What I say while coding

> "State first. A map from user to their newest tweet. A map from user to the set of people they follow. And one clock for everybody."

> "`Tweet` has the ID, the time and `older`. In `postTweet` I read the old newest tweet, link to it, and store the new one. If there is none, `get` returns `null`, and that marks the end of the chain."

> "`follow` creates the set if needed. `unfollow` must cope with a user who has no set. A set also makes following twice harmless."

> "Now the feed. The comparator is b before a, so the largest time is on top. I push my own newest tweet first. I do that here, and not by letting users follow themselves, because then an `unfollow` could remove it."

> "`PriorityQueue` throws an exception for `null`, so the helper checks whether the author has posted at all. The same check is needed for `older`."

> "The loop has two reasons to stop: the heap is empty, or I have ten."

### Testing out loud

I write a heap entry as tweet@time.

**The official example:** `postTweet(1, 5)`, feed of 1: the heap starts with 5@1, the answer is `[5]`. `follow(1, 2)`, `postTweet(2, 6)`: the heap starts with 6@2 and 5@1, the answer is `[6, 5]`. `unfollow(1, 2)`: the heap starts with 5@1 only, `[5]`.

**Nobody has posted, unknown user:** `getNewsFeed(7)` on a new object: no newest tweet, no set. The heap stays empty, the answer is `[]`. After `follow(7, 8)` the helper finds no tweet of user 8. Still `[]`.

**Follows nobody, tweet ID 0:** user 1 posts 0 and 10000, user 2 posts 3. The feed of 1 starts with 10000@2, then 0@1: `[10000, 0]`. ID 0 is an ordinary value, because I test references for `null`, never IDs.

**Unfollowing a stranger:** user 1 posts 1, user 2 posts 2, `unfollow(1, 2)` as the first call about following: there is no set, so nothing happens, and the feed is `[1]`. After `follow(1, 3)` there is a set, and `unfollow(1, 2)` removes nothing from it: `[1]`.

**Following twice, unfollowing once:** user 2 posts 9. `follow(1, 2)` twice: the feed is `[9]`, not `[9, 9]`. After one `unfollow(1, 2)` it is `[]`.

**Following later, unfollowing, following again:** user 2 posts 1, user 1 posts 2, user 2 posts 3. The feed of 1 is `[2]`. After `follow(1, 2)` it is `[3, 2, 1]`, including the older tweets. After `unfollow` it is `[2]`, and after another `follow` it is `[3, 2, 1]` again.

**One-way, and IDs that don't grow:** user 1 posts 9, follows 2, user 2 posts 4, user 1 posts 7. The heap for user 1 starts with 7@3 and 4@2. The feed is `[7, 4, 9]`. The feed of user 2 is `[4]`, because they follow nobody.

**Eleven tweets by one author:** tweets 1 to 11. The heap always has one element. The feed is `[11, 10, 9, 8, 7, 6, 5, 4, 3, 2]`, and tweet 1 is still in the heap when the loop stops.

**Exactly ten tweets by two authors:** user 1 has 2, 4, 6, 8, 10 and user 2 has 1, 3, 5, 7, 9. The heap starts with 10@10 and 9@9, and the authors alternate: `[10, 9, 8, 7, 6, 5, 4, 3, 2, 1]`. Both stop conditions become true in the same step.

## 8. Time plan for the interview

For a 45-minute interview with this as the main question:

| Phase | Time | What to get done |
|---|---|---|
| Clarify | 5 min | Own tweets, old tweets after a follow, order by time, odd calls |
| State and first version | 5 min | Name the maps; describe the global log and its cost |
| Better design | 6 min | Group by author, fronts of sorted lists, heap; draw three chains |
| Code | 12 min | Four methods and the `Tweet` class |
| Test | 6 min | The example, unknown user, unfollowing a stranger, eleven tweets |
| Follow-ups | 9 min | Prepared feeds, very popular authors, paging |
| Buffer | 2 min | Fix what the tests found |

Put the time into the list of things to store. If the state is right, three of the four methods are one or two lines each.

**If you are stuck on the feed:** write the collect-and-sort version and finish the class. Then look at your sort and ask which of its inputs were in order already. That question leads to the merge.

**If you can't recall how to merge many lists:** do it by hand with three rows of numbers. Your finger will stand on the first number of each row. The fingers are the heap.

**If time is short:** write `getNewsFeed` with the ten newest tweets of each author, collected and sorted. It is about six lines, touches at most 10 · f tweets, and you can say that a heap would replace the sort.

## 9. Interviewer challenges

### About the design

#### Why compute the feed on each request? Reads are far more frequent than posts.

**What they are testing:** whether you see the choice between work at reading and work at writing.

**How to reason:** say what a prepared feed costs, method by method. Look at `unfollow` last.

**What I say:** "I could keep a ready list of ten tweets per user and push each new tweet to all followers. Then reading is O(1), and posting costs one step per follower. The trouble is `unfollow`: I have to remove that author's tweets, and then the list has gaps. To fill them I need older tweets of the others, so I need the merge anyway. Here the feed changes with every follow and unfollow, so I compute it on request."

**Nuance:** the first way is called fan-out on read, the second one fan-out on write. Large systems often mix them: prepared feeds for most authors, and a merge at reading time for authors with very many followers.

#### Why linked nodes and not an `ArrayList` per author?

**What they are testing:** whether the choice was deliberate.

**How to reason:** ask what a heap entry must know in order to find its successor.

**What I say:** "With array lists, a heap entry needs the author and an index, so that I can find the next older tweet. With links, the tweet itself knows its predecessor. New tweets are added only at the front, and I read only from the front. That is what a linked list is good at."

**Nuance:** array lists keep the data closer together in memory and allow deleting a tweet by position. If the interviewer wants `deleteTweet`, the linked version needs more thought.

#### Can the clock overflow?

**What they are testing:** whether you check the size of your counters.

**How to reason:** compare the number of tweets with the range of the type.

**What I say:** "Here there are at most 10,001 tweets, so an `int` is far from its limit. A real service would use a `long`. And several servers don't share one counter, so they need IDs that are ordered by time in another way."

**Nuance:** comparing with `b.time - a.time` is safe for these small positive numbers, but it breaks once a difference leaves the `int` range. `Integer.compare` never has that problem.

### About complexity

#### You push up to 500 tweets to return ten. Can you avoid that?

**What they are testing:** whether you understand which part of the cost dominates.

**How to reason:** separate the loading of the heap from the ten steps.

**What I say:** "The loop is only ten steps. Loading the heap is the larger part. I can build it in O(f) in one go, but I can't skip authors, because each one might have the newest tweet. To do less, I need information from before: for example, keep the followed users ordered by their last tweet. Then `postTweet` has to update that order for every follower."

**Nuance:** a cheaper trick is a heap of at most ten elements during the loading: an author whose newest tweet is older than ten other candidates can't appear at all. That makes the heap smaller, O(f log 10), but it still visits all f authors.

## 10. Follow-up questions the interviewer might ask

**"Make reading as fast as possible."**
Keep a prepared feed per user and add each new tweet to the feeds of all followers. Reading is O(10). Posting is O(number of followers). After `follow` or `unfollow`, throw that user's prepared feed away and rebuild it with the merge at the next request: O(f log f). You also need the reverse map, from a user to their followers. Space is O(10 · users) more.

**"One author has ten million followers."**
Writing each of their tweets ten million times is too slow. Treat such authors differently: do not push their tweets, and merge them in at reading time. A feed is then the merge of one prepared list and a few popular authors: O(p log p) for p popular authors.

**"Give me the next ten tweets, a second page."**
Let the caller send the time of the last tweet they have seen, and return only older ones. With array lists per author, a [[a3-binary-search|binary search]] finds the starting point in each list: O(f log m) to load the heap, then ten steps. A page number would be a bad choice, because new tweets shift the pages.

**"Add `deleteTweet(tweetId)`."**
Keep a map from tweet ID to its node and mark the node as deleted. The merge skips marked tweets: when it takes one, it pushes its `older` and does not count it. Deleting is O(1) expected. A feed gets slower by the number of deleted tweets it meets. This is called lazy deletion.

**"The feed length is a parameter L."**
Nothing changes in the code except the limit: O((f + L) log f) time and O(f) memory besides the result. If L is close to m, it is a full merge, and collecting and sorting has the same bound up to the logarithm: log m in place of log f.

## 11. Common mistakes: reasoning and implementation

### Reasoning mistakes

- **Treating the tweet ID as the time.** On the official example it works by luck, since 6 was posted after 5. The feed must follow the order of the calls.
- **Keeping one clock per author.** Times of different authors then cannot be compared.
- **Assuming that unfollowing keeps the old tweets in the feed.** The feed asks who is followed now.
- **Calling Approach 2 faster than Approach 1 in general.** It reads fewer tweets, but it sorts them, and it cannot stop early.

### Implementation mistakes

Each wrong result below comes from making that change in Approach 3 and running it.

> [!MISTAKE] Ordering by tweet ID
> User 1 posts 9, follows 2, user 2 posts 4, user 1 posts 7. The feed of user 1 comes out as `[7, 9, 4]` instead of `[7, 4, 9]`. The official example still passes.

> [!MISTAKE] One counter per author
> The dry-run example gives `[206, 205, 204, 303, 203, 302, 202, 102, 201, 101]`. The very active user 2 moves to the front, and 301 drops out.

> [!MISTAKE] A min-heap in place of a max-heap
> With `Integer.compare(a.time, b.time)`, the official example gives `[5, 6]` instead of `[6, 5]`.

> [!MISTAKE] Forgetting to push `older`
> The dry-run example gives `[206, 303, 102]`: one tweet per author. The official example hides this mistake, because each user posts once.

> [!MISTAKE] Forgetting the user's own tweets
> `postTweet(1, 5)`, `getNewsFeed(1)` gives `[]` instead of `[5]`.

> [!MISTAKE] Pushing the same author twice
> If a user could follow themself and the check were missing, the tweets 5 and 6 would come out as `[6, 6, 5, 5]`. The same happens to any author who is stored twice.

- **A list for the followed users.** `follow(1, 2)` twice, then one tweet 9 by user 2: the feed is `[9, 9]`. After one `unfollow`, it is still `[9]`.
- **`unfollow` without a check for a missing set.** `unfollow(1, 2)` as the first call throws a `NullPointerException`.
- **Pushing `older` without a check.** `PriorityQueue.add(null)` throws a `NullPointerException`, already for a single tweet.

## 12. Pattern recognition

**The pattern:** k-way merge with early stopping. Several sequences are sorted by themselves, and you want the first few elements of the combined order. Keep one candidate per sequence in a heap, take the best, replace it by its successor.

**Signals in the problem statement:**

- "The 10 most recent", "the k smallest": a small part of a large combined order.
- The data comes from several sources, and each source is in order already. Here the time of posting does that for free.
- The set of sources changes from query to query, so one prepared order does not fit all.

**Related problems in this list:**

- [[nc-merge-k-sorted-lists|Merge K Sorted Lists]]: the same merge without a limit, on linked lists that somebody gives you.
- [[nc-kth-largest-element-in-stream|Kth Largest Element in a Stream]]: a small heap that ignores everything outside the top k.
- [[nc-k-closest-points-to-origin|K Closest Points to Origin]]: top k from one unsorted source.
- [[nc-lru-cache|LRU Cache]]: another design problem in which a map leads to linked nodes.
- [[nc-single-threaded-cpu|Single-Threaded CPU]]: a heap of current candidates that changes while you work.

**Takeaway:** if your inputs are sorted already, do not mix them and sort again. Compare the fronts, and stop as soon as you have enough.

## 13. 60-second revision card

**Key insight:** each author's tweets are in order of time. The newest tweet of the feed is the newest tweet of some author, so compare one tweet per author.

**Invariant:** the heap holds, for each author in the feed, the newest tweet that is not in the feed yet.

**Complexity:** feed O(f log f) time and O(f) memory for f authors; the other methods O(1) expected. The length of the histories does not matter.

**Code skeleton:**

```java title="Design Twitter, core"
import java.util.*;

class Twitter {
    private record Tweet(int id, int time, Tweet older) {}

    private final Map<Integer, Tweet> newestOf = new HashMap<>();
    private final Map<Integer, Set<Integer>> following = new HashMap<>();
    private int clock = 0;

    public Twitter() {}

    public void postTweet(int userId, int tweetId) {
        newestOf.put(userId, new Tweet(tweetId, ++clock, newestOf.get(userId)));
    }

    public List<Integer> getNewsFeed(int userId) {
        Set<Integer> authors = new HashSet<>(following.getOrDefault(userId, Set.of()));
        authors.add(userId);
        PriorityQueue<Tweet> heads = new PriorityQueue<>((a, b) -> Integer.compare(b.time, a.time));
        for (int author : authors) {
            if (newestOf.containsKey(author)) heads.add(newestOf.get(author));
        }
        List<Integer> feed = new ArrayList<>();
        while (!heads.isEmpty() && feed.size() < 10) {
            Tweet tweet = heads.poll();
            feed.add(tweet.id);
            if (tweet.older != null) heads.add(tweet.older);
        }
        return feed;
    }

    public void follow(int followerId, int followeeId) {
        following.computeIfAbsent(followerId, id -> new HashSet<>()).add(followeeId);
    }

    public void unfollow(int followerId, int followeeId) {
        if (following.containsKey(followerId)) following.get(followerId).remove(followeeId);
    }
}
```

This compact version puts the user into a copied set of authors, so nobody can be pushed twice.

**Main traps:**

- Order by a common clock, not by tweet ID.
- Own tweets belong to the feed.
- Followed users go into a set, and `unfollow` must survive a missing one.
- Never push `null` into a `PriorityQueue`.
- After taking a tweet, push the older one of the same author.

**What to say in one breath:** "Every tweet gets a time from one counter and a link to its author's previous tweet. For a feed I put the newest tweet of each followed user and of myself into a max-heap by time. Up to ten times I take the top and push its predecessor. That is O(f log f) for f authors, no matter how much they have posted."
