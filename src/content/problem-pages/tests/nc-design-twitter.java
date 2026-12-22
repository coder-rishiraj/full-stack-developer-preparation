import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Tests for every "class Twitter" on the Design Twitter page (run by `npm run problems:verify`).
 *
 * Every call goes to the class under test and to a reference: a boolean matrix "who follows whom" and an
 * array with the author of each tweet. The reference reads all tweets from the oldest to the newest and
 * keeps the last ten that match, so it shares neither the scan direction nor a data structure with the page.
 *
 * Slow rung: approach 2 sorts all tweets of all followed users for each feed. It is recognised by its helper
 * method collectTweets, and its large cases use all 10,001 tweets but only 300 feeds instead of 19,000,
 * so that every block finishes in a few seconds.
 */
class Tests {
    static final int MAX_USER = 500;
    static final int MAX_TWEET = 10_000;
    static final int MAX_CALLS = 30_000;
    static int cases = 0;

    /** One object under test, driven in lockstep with the reference. */
    static final class Run {
        final String label;
        final Twitter twitter = new Twitter();
        final boolean[][] follows = new boolean[MAX_USER + 1][MAX_USER + 1];
        final int[] author = new int[MAX_TWEET + 1];     // author of the i-th tweet
        final int[] id = new int[MAX_TWEET + 1];
        final boolean[] used = new boolean[MAX_TWEET + 1];
        boolean allowSelfFollow = false;
        int tweets = 0;
        int calls = 0;

        Run(String label) {
            this.label = label;
        }

        void guardUser(int user) {
            if (user < 1 || user > MAX_USER) {
                throw new IllegalStateException(label + ": bad test case, user " + user);
            }
        }

        void countCall() {
            if (++calls > MAX_CALLS) {
                throw new IllegalStateException(label + ": bad test case, more than 3*10^4 calls");
            }
        }

        Run post(int user, int tweet) {
            guardUser(user);
            countCall();
            if (tweet < 0 || tweet > MAX_TWEET || used[tweet]) {
                throw new IllegalStateException(label + ": bad test case, tweet id " + tweet);
            }
            used[tweet] = true;
            author[tweets] = user;
            id[tweets++] = tweet;
            twitter.postTweet(user, tweet);
            return this;
        }

        Run follow(int follower, int followee) {
            guardUser(follower);
            guardUser(followee);
            countCall();
            if (follower == followee && !allowSelfFollow) {
                throw new IllegalStateException(label + ": bad test case, a user cannot follow himself");
            }
            follows[follower][followee] = true;
            twitter.follow(follower, followee);
            return this;
        }

        Run unfollow(int follower, int followee) {
            guardUser(follower);
            guardUser(followee);
            countCall();
            follows[follower][followee] = false;
            twitter.unfollow(follower, followee);
            return this;
        }

        Run feed(int user) {
            guardUser(user);
            countCall();
            int[] lastTen = new int[10];
            int matches = 0;
            for (int i = 0; i < tweets; i++) {
                if (author[i] == user || follows[user][author[i]]) {
                    lastTen[matches++ % 10] = id[i];
                }
            }
            List<Integer> expected = new ArrayList<>();
            for (int i = matches - 1; i >= 0 && i >= matches - 10; i--) {
                expected.add(lastTen[i % 10]);
            }
            List<Integer> got = twitter.getNewsFeed(user);
            if (!expected.equals(got)) {
                throw new AssertionError(label + ": call " + calls + ", getNewsFeed(" + user + ") expected "
                        + expected + " but got " + got);
            }
            return this;
        }

        /** The same, with the answer written by hand. */
        Run feed(int user, Integer... byHand) {
            List<Integer> got = twitter.getNewsFeed(user);
            if (!List.of(byHand).equals(got)) {
                throw new AssertionError(label + ": getNewsFeed(" + user + ") expected " + List.of(byHand) + " but got " + got);
            }
            return feed(user);
        }

        void done() {
            cases++;
        }
    }

    static void mustReject(String label, Runnable badCase) {
        try {
            badCase.run();
        } catch (IllegalStateException expected) {
            cases++;
            return;
        }
        throw new AssertionError("the guard accepted an invalid case: " + label);
    }

    public static void main(String[] args) {
        boolean slow = false;
        for (Method m : Twitter.class.getDeclaredMethods()) {
            slow |= m.getName().startsWith("collectTweets");
        }
        int feeds = slow ? 300 : 19_000;

        // Section 1: the official example
        new Run("official example").post(1, 5).feed(1, 5).follow(1, 2).post(2, 6).feed(1, 6, 5).unfollow(1, 2)
                .feed(1, 5).done();

        // Section 4: every dry run
        dryRun().feed(1, 206, 303, 205, 102, 204, 302, 203, 101, 202, 301).done();

        // Edge cases from sections 3 and 7
        new Run("nobody has posted").feed(7, new Integer[0]).follow(7, 8).feed(7, new Integer[0]).done();
        new Run("own tweets without following anybody").post(1, 0).post(1, 10_000).post(2, 3).feed(1, 10_000, 0).done();
        new Run("unfollow somebody who was not followed").post(1, 1).post(2, 2).unfollow(1, 2).feed(1, 1)
                .follow(1, 3).unfollow(1, 2).feed(1, 1).done();
        new Run("follow twice, unfollow once").post(2, 9).follow(1, 2).follow(1, 2).feed(1, 9).unfollow(1, 2)
                .feed(1, new Integer[0]).done();
        new Run("follow after the tweets, unfollow, follow again").post(2, 1).post(1, 2).post(2, 3).feed(1, 2)
                .follow(1, 2).feed(1, 3, 2, 1).unfollow(1, 2).feed(1, 2).follow(1, 2).feed(1, 3, 2, 1).done();
        new Run("following is one-way").post(1, 1).post(2, 2).follow(1, 2).feed(1, 2, 1).feed(2, 2).done();
        new Run("tweet ids say nothing about time").post(1, 9).follow(1, 2).post(2, 4).post(1, 7).feed(1, 7, 4, 9).done();
        Run eleven = new Run("eleven tweets, one author");
        for (int i = 1; i <= 11; i++) {
            eleven.post(1, i);
        }
        eleven.feed(1, 11, 10, 9, 8, 7, 6, 5, 4, 3, 2).done();
        Run ten = new Run("exactly ten tweets, two authors").follow(1, 2);
        for (int i = 1; i <= 10; i++) {
            ten.post(1 + i % 2, i);
        }
        ten.feed(1, 10, 9, 8, 7, 6, 5, 4, 3, 2, 1).done();
        Run self = new Run("beyond the statement: a user follows himself, then stops");
        self.allowSelfFollow = true;
        self.post(1, 5).post(1, 6).follow(1, 1).feed(1, 6, 5).unfollow(1, 1).feed(1, 6, 5).done();

        // The returned list belongs to the caller
        Run copy = new Run("changing a returned feed").post(1, 1).post(1, 2);
        copy.twitter.getNewsFeed(1).clear();
        copy.feed(1, 2, 1).done();

        // The guard
        mustReject("user 0", () -> new Run("guard").post(0, 1));
        mustReject("user 501", () -> new Run("guard").feed(501));
        mustReject("tweet id too large", () -> new Run("guard").post(1, 10_001));
        mustReject("the same tweet id twice", () -> new Run("guard").post(1, 1).post(2, 1));
        mustReject("self-follow", () -> new Run("guard").follow(3, 3));
        mustReject("too many calls", () -> {
            Run r = new Run("guard");
            for (int i = 0; i <= MAX_CALLS; i++) {
                r.unfollow(1, 2);
            }
        });

        // Constraint extremes
        Run strangers = new Run("10,001 tweets, all by strangers");
        for (int i = 0; i <= MAX_TWEET; i++) {
            strangers.post(2 + i % 499, i);
        }
        repeatFeed(strangers, 1, feeds);
        Run everybody = new Run("one user follows all 499 others");
        for (int u = 2; u <= MAX_USER; u++) {
            everybody.follow(1, u);
        }
        for (int i = 0; i <= MAX_TWEET; i++) {
            everybody.post(1 + (i * 7) % 500, MAX_TWEET - i);
        }
        repeatFeed(everybody, 1, feeds);
        Run single = new Run("one author with 10,001 tweets");
        single.follow(1, 500);
        for (int i = 0; i <= MAX_TWEET; i++) {
            single.post(500, i);
        }
        repeatFeed(single, 1, feeds);

        Random random = new Random(20261222L);
        for (int t = 0; t < 2_500; t++) {
            randomRun(random, "random run " + t, 1 + random.nextInt(6), 1 + random.nextInt(120));
        }
        randomRun(random, "large random run", 60, slow ? 3_000 : 20_000);

        System.out.println("PASS " + cases + " cases");
    }

    static Run dryRun() {
        return new Run("dry run").follow(1, 2).follow(1, 3)
                .post(2, 201).post(3, 301).post(2, 202).post(1, 101).post(4, 401).post(2, 203).post(3, 302)
                .post(2, 204).post(1, 102).post(2, 205).post(3, 303).post(4, 402).post(2, 206);
    }

    /** Checks the feed once, then only that it stays the same, so the time goes to the class under test. */
    static void repeatFeed(Run run, int user, int times) {
        run.feed(user);
        List<Integer> first = run.twitter.getNewsFeed(user);
        for (int i = 0; i < times; i++) {
            run.countCall();
            if (!first.equals(run.twitter.getNewsFeed(user))) {
                throw new AssertionError(run.label + ": the feed changed although nothing happened");
            }
        }
        run.done();
    }

    static void randomRun(Random random, String label, int users, int calls) {
        Run run = new Run(label);
        int nextTweet = random.nextInt(MAX_TWEET + 1);
        for (int i = 0; i < calls; i++) {
            int a = 1 + random.nextInt(users);
            int b = 1 + random.nextInt(users);
            int kind = random.nextInt(10);
            if (kind < 4 && run.tweets <= MAX_TWEET) {
                run.post(a, nextTweet);
                nextTweet = (nextTweet + 6_007) % (MAX_TWEET + 1);   // a permutation of 0..10^4
            } else if (kind < 6) {
                if (a != b) {
                    run.follow(a, b);
                }
            } else if (kind < 7) {
                if (a != b) {
                    run.unfollow(a, b);
                }
            } else {
                run.feed(a);
            }
        }
        run.done();
    }
}
