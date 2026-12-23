import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Random;
import java.util.Set;
import java.util.TreeSet;

/**
 * Tests for every "class Solution" on the Accounts Merge page (run by `npm run problems:verify`).
 * The expected people come from labels: every account starts with its own number, and two accounts with a common
 * email take the smaller number, until nothing changes. The answer is compared as a set of accounts (their order is
 * free), but inside an account the name must come first and the emails must be in the order of String.compareTo.
 * No email may appear twice. The input must stay unchanged, and the returned lists must be independent: the test
 * writes into them and looks at the input and at the other lists again.
 * Slow approach: comparing accounts pairwise needs at most about a million comparisons of 9 emails for 1,000
 * accounts, so every approach runs every case.
 */
class Tests {
    static int cases = 0;

    static void validate(List<List<String>> accounts) {
        if (accounts.isEmpty() || accounts.size() > 1_000) throw new IllegalStateException("bad size");
        for (List<String> a : accounts) {
            if (a.size() < 2 || a.size() > 10) throw new IllegalStateException("bad account");
            if (!a.get(0).matches("[A-Za-z]{1,30}")) throw new IllegalStateException("bad name");
            for (String email : a.subList(1, a.size())) {
                if (email.length() > 30 || !email.matches("[A-Za-z0-9._+-]+@[A-Za-z0-9.-]+")) throw new IllegalStateException("bad email");
            }
        }
        int[] label = labels(accounts);
        for (int i = 0; i < label.length; i++) {
            if (!accounts.get(i).get(0).equals(accounts.get(label[i]).get(0))) {
                throw new IllegalStateException("one person with two names");
            }
        }
    }

    static int[] labels(List<List<String>> accounts) {
        int n = accounts.size();
        int[] label = new int[n];
        for (int i = 0; i < n; i++) label[i] = i;
        java.util.Map<String, List<Integer>> users = new java.util.TreeMap<>();
        for (int i = 0; i < n; i++) {
            for (String email : accounts.get(i).subList(1, accounts.get(i).size())) {
                users.computeIfAbsent(email, k -> new ArrayList<>()).add(i);
            }
        }
        for (boolean changed = true; changed; ) {
            changed = false;
            for (List<Integer> same : users.values()) {
                int min = n;
                for (int i : same) min = Math.min(min, label[i]);
                for (int i : same) {
                    changed |= label[i] != min;
                    label[i] = min;
                }
            }
        }
        return label;
    }

    static Set<List<String>> expected(List<List<String>> accounts) {
        int[] label = labels(accounts);
        Set<List<String>> people = new HashSet<>();
        for (int i = 0; i < label.length; i++) {
            if (label[i] != i) continue;
            TreeSet<String> emails = new TreeSet<>();
            for (int j = i; j < label.length; j++) {
                if (label[j] == i) emails.addAll(accounts.get(j).subList(1, accounts.get(j).size()));
            }
            List<String> person = new ArrayList<>(emails);
            person.add(0, accounts.get(i).get(0));
            people.add(person);
        }
        return people;
    }

    static List<List<String>> copy(List<List<String>> lists) {
        List<List<String>> c = new ArrayList<>();
        for (List<String> l : lists) c.add(new ArrayList<>(l));
        return c;
    }

    static void check(int people, List<List<String>> accounts) {
        validate(accounts);
        Set<List<String>> want = expected(accounts);
        if (people >= 0 && want.size() != people) throw new IllegalStateException("wrong expectation: " + want.size());
        List<List<String>> before = copy(accounts);
        List<List<String>> got = new Solution().accountsMerge(accounts);
        if (!accounts.equals(before)) throw new AssertionError("the input was changed");
        if (got.size() != want.size() || !new HashSet<>(got).equals(want)) {
            throw new AssertionError(accounts.size() + " accounts: expected " + (want.size() < 20 ? want : "" + want.size())
                    + ", got " + (got.size() < 20 ? got : "" + got.size()));
        }
        List<List<String>> snapshot = copy(got);
        for (int i = 0; i < got.size(); i++) {
            got.get(i).set(0, "?");
            for (int j = i + 1; j < Math.min(got.size(), i + 5); j++) {
                if (!got.get(j).equals(snapshot.get(j))) throw new AssertionError("two returned lists share their storage");
            }
        }
        if (!accounts.equals(before)) throw new AssertionError("a returned list is a view of the input");
        cases++;
    }

    static List<List<String>> of(String... rows) {
        List<List<String>> accounts = new ArrayList<>();
        for (String row : rows) accounts.add(new ArrayList<>(Arrays.asList(row.split(" "))));
        return accounts;
    }

    static void refuse(List<List<String>> accounts) {
        try {
            validate(accounts);
        } catch (IllegalStateException e) {
            return;
        }
        throw new AssertionError("an invalid case was accepted");
    }

    /** People with several accounts; all accounts of one person are named alike, many people share a name. */
    static List<List<String>> random(Random rnd, int n, int persons, int pool) {
        List<List<String>> accounts = new ArrayList<>();
        for (int i = 0; i < n; i++) {
            int p = rnd.nextInt(persons);
            List<String> a = new ArrayList<>(List.of(p % 2 == 0 ? "John" : "Mary"));
            int emails = 1 + rnd.nextInt(Math.min(9, pool + 2));
            for (int k = 0; k < emails; k++) {
                int e = rnd.nextInt(pool);
                a.add((e % 3 == 0 ? "U" : "u") + (e % 2 == 0 ? "_" : ".") + p + "x" + e + "@m.co");
            }
            accounts.add(a);
        }
        return accounts;
    }

    public static void main(String[] args) {
        check(3, of("John johnsmith@mail.com john_newyork@mail.com", "John johnsmith@mail.com john00@mail.com",
                "Mary mary@mail.com", "John johnnybravo@mail.com"));
        check(5, of("Gabe Gabe0@m.co Gabe3@m.co Gabe1@m.co", "Kevin Kevin3@m.co Kevin5@m.co Kevin0@m.co",
                "Ethan Ethan5@m.co Ethan4@m.co Ethan0@m.co", "Hanzo Hanzo3@m.co Hanzo1@m.co Hanzo0@m.co",
                "Fern Fern5@m.co Fern1@m.co Fern0@m.co"));
        check(2, of("Ann a@x b@x", "Ann c@x d@x", "Ann e@x", "Ann d@x b@x"));                      // the dry run
        // Edge cases of sections 3 and 7
        check(1, of("Bob b@x"));
        check(2, of("Bob b@x", "Bob c@x"));
        check(1, of("Bob b@x a@x b@x"));
        check(1, of("Bob b@x a@x", "Bob a@x b@x", "Bob b@x a@x"));
        check(1, of("Zoe a@x b@x", "Zoe b@x c@x", "Zoe c@x d@x", "Zoe d@x e@x"));
        check(1, of("Lea b_1@x B1@x b1@x b.1@x"));

        refuse(new ArrayList<>());
        refuse(of("Bob"));
        refuse(of("Bob a@x", "Ann a@x"));
        refuse(of("Bob notanemail"));
        refuse(of("Bob a@x b@x c@x d@x e@x f@x g@x h@x i@x j@x"));

        Random rnd = new Random(31);
        for (int t = 0; t < 2_000; t++) {
            check(-1, random(rnd, 1 + rnd.nextInt(t < 1_500 ? 7 : 40), 1 + rnd.nextInt(4), 2 + rnd.nextInt(30)));
        }
        for (int t = 0; t < 5; t++) check(-1, random(rnd, 1_000, 200, 5 + 10 * t));

        // 1,000 accounts: a chain in order, backwards and shuffled; all alone; all the same; long emails
        List<List<String>> chain = new ArrayList<>(), alone = new ArrayList<>(), same = new ArrayList<>();
        for (int i = 0; i < 1_000; i++) {
            List<String> c = new ArrayList<>(List.of("Kim")), a = new ArrayList<>(List.of("Kim")), s = new ArrayList<>(List.of("Kim"));
            for (int k = 0; k < 9; k++) {
                c.add("mail" + String.format("%08d", 8 * i + k) + "@some-host.example");
                a.add("mail" + String.format("%08d", 9 * i + k) + "@some-host.example");
                s.add("mail" + String.format("%08d", 8 - k) + "@some-host.example");
            }
            chain.add(c);
            alone.add(a);
            same.add(s);
        }
        check(1, chain);
        Collections.reverse(chain);
        check(1, chain);
        for (int t = 0; t < 3; t++) {
            Collections.shuffle(chain, rnd);
            check(1, chain);
        }
        check(1_000, alone);
        check(1, same);
        System.out.println("PASS " + cases + " cases");
    }
}
