---
summary: Version control is the foundation every delivery pipeline stands on — it records every change, lets many people work in parallel, and decides what CI builds and what gets deployed. You will learn how centralised and distributed version control systems work, how Git combines branches with merge commits, fast-forwards, squashes and rebases, why trunk-based development suits continuous integration better than GitFlow, and how to choose a system and workflow for a team.
difficulty: beginner
minutes: 45
objectives:
  - Explain what a version control system stores and compare centralised and distributed models
  - Choose between merge commit, fast-forward, squash and rebase strategies and predict the history each produces
  - Compare trunk-based development with GitFlow and explain why short-lived branches make CI work
  - Recommend a version control system and branching workflow for a given team, codebase and release model
---

## Introduction

Five developers work on the same order service. Without any tool, they would email ZIP files, overwrite each other's changes, and have no answer to "what did the code look like when last Thursday's bug appeared?". A deployment would be "whatever is on Dave's laptop". Every DevOps practice in [[c14-devops-foundations]] — automated builds, CI, rollback, audit trails — depends on something that answers three questions precisely: *what is the current code, how did it get this way, and how do several people change it at once without losing work?*

A **version control system (VCS)** answers those questions. It stores the history of a set of files as a sequence of recorded changes, lets people work on separate lines of development, and combines those lines back together. For delivery, the VCS is more than storage. A push to a branch is what *triggers* the CI pipeline. A commit identifier is what an artifact is *tagged* with. Reverting a commit is often how a bad deployment is *rolled back*. The branching workflow a team chooses directly decides how often code is integrated — and therefore whether "continuous integration" is actually continuous.

This lesson covers version control from a delivery perspective: the kinds of VCS, how Git merges work, which branching model suits CI, and how to choose.

## Before you start

- **Command-line basics** — running commands in a terminal. See [[c14-linux]] for a refresher.
- **What CI is** — automatic build and test on every merge. [[c14-devops-foundations]] introduces it; [[c14-cicd]] goes deeper.

No prior Git knowledge is assumed, but this is not a full Git tutorial: it explains the concepts and the commands that matter for delivery.

## The intuition

Think of a shared document with full edit history, like a wiki page. Every save is recorded with who made it, when, and a short note. You can view any past version, and you can undo a specific edit. That is the history part of version control.

Now imagine each writer can take a private copy of the whole document, edit it for a while, and then propose their edits back. Two writers might change different paragraphs — easy to combine — or the same sentence — a **conflict** someone must resolve by hand. That is branching and merging.

The analogy stops working in one important way: a VCS for code tracks a whole *directory tree* as one unit, so a commit is a snapshot of every file at once. Changing a method in one file and its caller in another is one atomic change, recorded and reverted together.

## Version control systems {#c14-vcs-systems}

A **version control system** is software that records changes to a set of files over time so you can recall specific versions later, see who changed what and why, and let several people change the files concurrently. The core concepts are the same across systems:

- A **repository** is the database holding the files and their full history.
- A **commit** (also called a changeset or revision) is one recorded change: a snapshot of the tree, plus an author, a timestamp, a message, and a link to the previous commit(s).
- A **branch** is an independent line of development. Commits on one branch do not affect another until they are merged.
- A **merge** combines the changes from two branches into one.
- A **tag** is a fixed, human-readable name for a specific commit, typically a release such as `v2.4.0`.

### Three generations

**Local version control.** Early tools such as RCS (1982) tracked the history of individual files on one machine. They solved "undo" but not collaboration.

**Centralised version control (CVCS).** Systems such as CVS (1990) and Subversion (SVN, 2000) keep one authoritative repository on a server. Developers **check out** a working copy of one version, edit it, and **commit** directly back to the server. History lives only on the server; your machine holds just the files you are working on. Perforce (Helix Core) is a commercial centralised system still widely used for very large codebases and binary-heavy projects such as games.

**Distributed version control (DVCS).** Systems such as Git and Mercurial (both 2005) give every developer a **clone** — a complete copy of the repository with its whole history. You commit locally, as often as you like, without a network connection. Sharing happens by **pushing** commits to another repository and **pulling** (fetching and merging) commits from it. In practice teams still choose one shared repository, usually on GitHub, GitLab or Bitbucket, as the agreed source of truth — but this is a convention, not a technical requirement.

```mermaid title="Centralised versus distributed version control"
flowchart TB
    subgraph Centralised
        S["Server: full history"]
        A1["Dev A: working copy only"] <--> S
        B1["Dev B: working copy only"] <--> S
    end
    subgraph Distributed
        H["Shared remote: full history"]
        A2["Dev A: full clone"] <--> H
        B2["Dev B: full clone"] <--> H
    end
```

### What actually changes between the models

| Aspect | Centralised (SVN, Perforce) | Distributed (Git, Mercurial) |
|---|---|---|
| History location | Server only | Every clone |
| Committing | Requires the server; each commit is immediately shared | Local and offline; shared later by push |
| Branching cost | Historically heavy (SVN copies a directory path) | Very cheap: a Git branch is a pointer to a commit |
| Speed of log, diff, blame | Network round trip | Local disk |
| Large binary files | Handled well; file locking available | Weak by default; needs Git LFS or similar |
| Access control | Fine-grained, per path | Per repository; partial checkout needs extra features |
| Server failure | Work stops; history at risk without backups | Any clone can restore the history |

The decisive difference for DevOps is **cheap branching and local commits**. In Git, creating a branch writes one small file pointing at a commit, so developers create branches for every task, commit in small steps, and open pull requests for review. This workflow is the basis of modern code review and CI.

### How Git stores history

Understanding Git's model makes merge strategies much easier to follow. Git stores **objects** identified by a hash of their content: *blobs* (file contents), *trees* (directories) and *commits*. A commit points to one tree (the full snapshot) and to its **parent** commit — or to two parents if it is a merge. A **branch** is a named, movable pointer to a commit; committing on a branch moves the pointer forward. `HEAD` points to the branch you have checked out.

Because commits are identified by content hashes that include their parents, history is tamper-evident: changing an old commit changes its hash and the hash of every commit after it. Git historically used SHA-1 for these identifiers; Git 2.29 added experimental SHA-256 repositories, but SHA-1 remains the default for compatibility with hosting services.

Git is now overwhelmingly the most common VCS: Stack Overflow's developer surveys have reported over 90% of respondents using it for years.

## Git merge strategies {#c14-git-merge-strategies}

A **merge strategy** is the method used to bring commits from one branch into another. In everyday team language, "merge strategy" means *how a pull request lands on the main branch*: as a merge commit, a fast-forward, a squash or a rebase. Each produces a different shape of history, and that shape affects how easy it is to read the log, find which change introduced a bug, and revert a feature. (Git also uses "merge strategy" for the internal algorithm that computes the combined tree; that is covered at the end of this section.)

All examples start from the same situation: `main` is at commit `C`. A developer creates `feature` from `C` and adds commits `D` and `E`. Meanwhile, someone else merges `F` into `main`.

```mermaid title="Starting point: main and feature have diverged"
flowchart LR
    A["A"] --> B["B"] --> C["C"]
    C --> F["F (main)"]
    C --> D["D"] --> E["E (feature)"]
```

### Fast-forward merge

If `main` has *not* moved since the branch was created — no `F` — then `main` is an ancestor of `feature`, and Git can merge by simply moving the `main` pointer forward to `E`. No new commit is created. This is a **fast-forward**.

```bash
git switch main
git merge --ff-only feature   # succeeds only if a fast-forward is possible
```

The history stays perfectly linear, but it loses the information that `D` and `E` were developed together as one feature. `--ff-only` is a useful safety setting: it refuses instead of creating a merge commit you did not expect. With `F` present, a fast-forward is impossible, and `--ff-only` fails.

### Merge commit (three-way merge)

When both branches have new commits, Git performs a **three-way merge**. It finds the **merge base** — the most recent common ancestor, here `C` — and compares both branch tips against it. Changes only on one side are taken from that side; changes on both sides to different parts of a file are combined; changes to the same lines are a **conflict** that a person must resolve. The result is a new **merge commit** `M` with two parents, `F` and `E`.

```bash
git switch main
git merge --no-ff feature     # always create a merge commit, even if fast-forward was possible
```

```mermaid title="After a merge commit"
flowchart LR
    C["C"] --> F["F"] --> M["M: merge (main)"]
    C --> D["D"] --> E["E"] --> M
```

This preserves exactly what happened: which commits made up the feature and when it was integrated. Reverting the whole feature is one command, `git revert -m 1 M`, where `-m 1` tells Git to keep the first parent's (main's) side. The cost is a **non-linear history**: on a busy repository, `git log --graph` becomes a dense braid, and every intermediate commit — including "fix typo" and "wip" — stays in `main`'s history.

### Squash merge

A **squash merge** takes all the changes from the feature branch and records them as **one new ordinary commit** on `main`, with a single parent.

```bash
git switch main
git merge --squash feature    # stages the combined changes, does not commit
git commit -m "Add discount codes to checkout (#482)"
```

```mermaid title="After a squash merge"
flowchart LR
    C["C"] --> F["F"] --> S["S: D+E squashed (main)"]
    C --> D["D"] --> E["E (feature, now unreferenced by main)"]
```

`main` gets one clean commit per pull request, which makes the history easy to read, makes `git revert S` remove a whole feature, and keeps messy intermediate commits out of `main`. The cost: the individual commits `D` and `E` are not in `main`'s history, so fine-grained history (useful for `git bisect` inside a large feature) is lost. And because `S` is a new commit unrelated to `D` and `E`, Git does not know the feature branch was merged. If someone keeps working on the same branch and merges it again, Git may try to re-apply `D` and `E` and produce conflicts. The rule after a squash merge: delete the branch and start a new one.

### Rebase and merge

**Rebasing** replays the feature's commits on top of the current `main`, creating *new* commits `D'` and `E'` with the same changes but different parents (and so different hashes). After that, `main` can be fast-forwarded.

```bash
git switch feature
git rebase main               # replay D and E on top of F, producing D' and E'
git switch main
git merge --ff-only feature
```

```mermaid title="After rebase and fast-forward"
flowchart LR
    C["C"] --> F["F"] --> D2["D'"] --> E2["E' (main, feature)"]
```

The result is a linear history that keeps every individual commit — the readability of squash with the granularity of a merge commit. The costs: each replayed commit may hit its own conflicts; replayed commits were never tested in their new position, so an intermediate commit like `D'` may not even compile; and rebasing **rewrites history**. If others have already pulled `D` and `E`, they now hold commits that no longer exist on the branch, and their next pull becomes confusing. The golden rule: **do not rebase commits that others have based work on.** Rebasing your own unpublished, or personal, feature branch is fine — and `git push --force-with-lease` (rather than `--force`) refuses to overwrite remote commits you have not seen.

### Choosing for pull requests

GitHub, GitLab and Bitbucket let repository administrators allow or disallow each method for pull requests.

| Strategy | History on main | Revert a feature | Keeps individual commits | Typical choice when |
|---|---|---|---|---|
| Merge commit | Non-linear, complete | One revert of the merge commit | Yes | You value an exact record and features are long |
| Fast-forward only | Linear | Revert each commit | Yes | Branches are always up to date with main |
| Squash | Linear, one commit per PR | One revert | No | Small PRs, messy branch histories, trunk-based teams |
| Rebase and merge | Linear | Revert each commit | Yes, rewritten | Authors curate clean commit series |

Many trunk-based teams choose **squash merging** because each pull request is small, the one-commit-per-PR history maps neatly to deployments and changelogs, and reverting a change is trivial. Teams that curate meaningful commit series (common in open-source projects such as the Linux kernel) prefer rebases or merge commits that keep them.

### Merge algorithms inside Git

Separately from how a PR lands, Git has internal **merge strategies** selected with `-s`. Since Git 2.34 (November 2021) the default two-branch strategy is `ort` ("Ostensibly Recursive's Twin"), a faster rewrite of the older `recursive` strategy, which handles rename detection and the case of multiple merge bases. Others exist for special cases: `octopus` merges more than two branches at once if there are no conflicts, and `ours` records a merge while keeping the current branch's tree unchanged — useful to mark a branch as merged without taking its changes. Do not confuse `-s ours` with the option `-X ours`, which still merges but resolves *conflicting hunks only* in favour of the current branch.

### Conflicts

A **merge conflict** happens when both sides changed the same lines (or one side changed a file the other deleted). Git stops, marks the file with `<<<<<<<`, `=======` and `>>>>>>>` sections, and waits for a person to edit the result and commit. Conflicts are not a failure of Git; they are Git refusing to guess. Their size grows with the time branches stay apart — which is the main argument for the branching model in the next section.

> [!MISTAKE] Resolving a conflict and not re-running the tests
> A merge can be textually clean and still semantically broken: one branch renames a method, the other adds a new call to the old name in a different file. Git sees no conflict; the compiler does. This is why CI must test the *merged* result — via a merge queue, or by testing the PR rebased on the latest main — not only each branch alone.

## Trunk-based vs GitFlow for CI {#c14-trunk-vs-gitflow}

A **branching model** (or branching strategy) is a team's agreement about which branches exist, how long they live, and how changes move between them. The two most discussed models are **GitFlow**, which uses several long-lived branches to manage releases, and **trunk-based development**, in which everyone integrates into one main branch at least daily. The choice matters for delivery because continuous integration is defined by *how often code is merged into a shared mainline*, and the branching model controls exactly that.

### GitFlow

GitFlow was described by Vincent Driessen in 2010 in the article "A successful Git branching model". It uses:

- `main` (originally `master`) — contains only released code; each release is tagged.
- `develop` — the integration branch where finished features accumulate for the next release.
- `feature/*` — branched from `develop`, merged back when the feature is complete. These can live for days or weeks.
- `release/*` — branched from `develop` to stabilise a release: only bug fixes, then merged into both `main` and `develop`.
- `hotfix/*` — branched from `main` for urgent production fixes, merged into both `main` and `develop`.

```mermaid title="GitFlow branches and the direction changes flow"
flowchart LR
    FE["feature/*"] --> DV["develop"]
    DV --> RL["release/*"]
    RL --> MN["main (tagged releases)"]
    RL --> DV
    HF["hotfix/*"] --> MN
    HF --> DV
```

GitFlow suits software with **explicit, versioned releases** — installed desktop applications, mobile apps going through store review, libraries, products where customers run several supported versions at once. It gives a clear place to stabilise a release while new work continues.

For a web service that deploys continuously, its costs are significant. Features live on branches for a long time, so they are integrated late: merge conflicts grow, and two features that each pass their own tests can break when they meet in `develop` days later. Every fix must be merged into several branches, and forgetting one is a common source of regressions. And the existence of `develop` means code is not actually integrated with what runs in production until a release happens. Driessen himself added a note to the article in 2020 recommending a simpler workflow, such as GitHub flow, for continuously delivered web software.

### Trunk-based development

In **trunk-based development**, there is one shared branch — the **trunk**, usually `main` — and every developer integrates into it at least once a day. Work happens either directly on trunk (in small teams with pair programming) or, more commonly, on **short-lived feature branches** that last hours to a day or two and land via a pull request with CI. Releases are cut from trunk, either by deploying trunk continuously or by creating a release branch or tag from it.

```mermaid title="Trunk-based development with short-lived branches"
flowchart LR
    T1["main"] --> T2["main"] --> T3["main"] --> T4["main"]
    T1 --> B1["branch: hours"] --> T2
    T2 --> B2["branch: 1 day"] --> T3
    T3 --> B3["branch: hours"] --> T4
    T4 --> R["deploy or tag release"]
```

Trunk-based development needs supporting practices, because merging daily means merging *incomplete* work:

- **Feature flags** — unfinished features are merged but switched off, so code is integrated long before it is visible to users.
- **Branch by abstraction** — a large change (replacing a library, a data access layer) is made gradually behind an interface, with old and new implementations coexisting until the switch.
- **Fast, reliable CI** — every merge to trunk must be verified quickly, because trunk must stay releasable ([[c13-ci-testing-strategy]]).
- **Small pull requests and quick reviews** — a branch cannot be short-lived if its review takes three days.

**GitHub flow** is a lightweight variant: branch from `main`, open a pull request, review and test, merge to `main`, deploy. It is effectively trunk-based development with short-lived branches.

### Why trunk-based suits CI

Recall the goal of continuous integration: find integration problems while they are small. With long-lived branches, each developer's work diverges from everyone else's for days. The longer the divergence, the larger and riskier the eventual merge — sometimes called "merge hell". Trunk-based development caps divergence at about a day, so conflicts are small and semantic breakages are caught by CI within hours of being written.

The *Accelerate* research and subsequent State of DevOps reports found that teams with fewer than three active branches, branch lifetimes of under a day, and no code-freeze periods tended to have higher delivery performance. Strictly, these are correlations, but the mechanism — smaller batches, earlier integration — is the same one explained in [[c14-devops-vs-traditional-sdlc]].

### Side by side

| Aspect | GitFlow | Trunk-based |
|---|---|---|
| Long-lived branches | `main`, `develop`, plus release branches | Only `main` (release branches optional, short) |
| Feature branch lifetime | Days to weeks | Hours to about two days |
| Integration frequency | When a feature finishes | At least daily |
| Incomplete features | Kept on branches | Merged behind feature flags |
| Release model | Planned, versioned releases | Continuous deployment or frequent tags from trunk |
| Hotfixes | Dedicated hotfix branch merged to two places | Fix on trunk, deploy (cherry-pick to a release branch if one exists) |
| Best fit | Multiple supported versions, store-reviewed apps, libraries | Web services and APIs deployed continuously |

### A note on release branches

Trunk-based development does not forbid release branches. A team shipping a mobile app weekly may cut `release/2026.12` from trunk, allow only cherry-picked fixes on it while it goes through store review, and delete it after. The difference from GitFlow is direction and lifetime: fixes are made on trunk first and copied to the release branch, and the branch is short-lived and never merged back.

> [!WARNING] Feature flags are code that must be removed
> Flags let incomplete work be merged safely, but each flag doubles the paths through the code it guards. Give every release flag an owner and a removal date; a codebase with hundreds of stale flags is hard to test and reason about.

## Choosing a VCS {#c14-choosing-vcs}

**Choosing a VCS** means deciding which version control system, hosting platform and repository layout a team or organisation will use. For most new software projects, the answer to "which system?" is Git, and the more interesting decisions are about hosting, repository structure, workflow and specialised needs. Still, the choice is worth making deliberately, because migrating later is expensive.

### The default: Git

Choose Git unless you have a specific reason not to. Its advantages are mostly ecosystem effects: nearly every CI system, code review tool, IDE, deployment tool and GitOps agent integrates with it first; nearly every developer you hire already knows it; and hosting platforms built on it provide pull requests, CI, package registries and security scanning in one place.

### When something else fits

**Very large binary assets.** Games, film and hardware design projects store large binary files (textures, models, video) that change often and cannot be merged. Git keeps every version of every file in every clone, which becomes impractical. Options are **Git LFS** (Large File Storage), which stores large files on a server and keeps small pointers in Git, or a centralised system such as **Perforce Helix Core**, which handles huge binaries and supports **exclusive file locking** so two artists do not edit the same unmergeable file. Unity's Plastic SCM (now Unity Version Control) targets the same niche.

**Extremely large monorepos.** Companies with one repository containing tens of millions of files have historically built or adapted their own systems: Google's Piper, and Meta's Sapling (which grew out of its Mercurial work). For most organisations, Git features such as **partial clone**, **sparse checkout** and Microsoft's **Scalar** (contributed to Git) are enough.

**Legacy systems.** A team with a long-established SVN repository and no pain may reasonably stay. Migration to Git (`git svn` or dedicated migration tools) is well supported when the time comes, but it requires retraining and pipeline changes.

### Questions that drive the decision

| Question | Why it matters |
|---|---|
| What kind of files dominate — text source code or large binaries? | Git excels at text; large binaries need LFS or a centralised system |
| How large will the repository grow? | Very large repositories need partial clone, sparse checkout or special tooling |
| Do you need per-directory access control? | Git controls access per repository; centralised systems can restrict paths |
| Which CI/CD, review and deployment tools must integrate? | Almost all support Git first; others may need plugins |
| What do the team already know? | Training and hiring costs are real |
| Is offline work needed? | Distributed systems allow full local history and commits |
| Are there compliance needs — signed commits, audit trails, data residency? | Affects hosting choice (cloud versus self-hosted) and configuration |

### Choosing hosting and layout

Once the system is chosen, two more decisions affect delivery:

**Hosting.** GitHub, GitLab and Bitbucket all offer hosted Git with pull requests, built-in CI (GitHub Actions, GitLab CI/CD, Bitbucket Pipelines), branch protection rules and security scanning. Self-hosted options (GitLab self-managed, GitHub Enterprise Server, Gitea) suit organisations with data-residency or network-isolation requirements. Choose largely by which CI, integrations and access-control model fit the organisation.

**Monorepo or polyrepo.** A **monorepo** holds many services and libraries in one repository: atomic changes across services, one set of tooling, easy code sharing — but CI must be selective so one change does not rebuild everything, and access control is coarser. A **polyrepo** layout gives each service its own repository: simple, independent pipelines and clear ownership — but cross-service changes need coordinated pull requests and shared library versions can drift. Neither is universally better; the build tooling and team structure usually decide.

### Settings that matter for delivery

Whatever you choose, configure the repository to support the delivery workflow:

- **Branch protection on `main`**: require pull requests, required CI checks and at least one review; block force-pushes.
- **Allowed merge methods**: pick one or two (for example squash only) for a consistent history.
- **A merge queue** on busy repositories, so the combined result of concurrent PRs is tested before landing.
- **Signed commits or tags** where provenance matters, and secret scanning on push.
- **A `CODEOWNERS` file** so changes to each area request review from the owning team automatically.

## In real systems

A typical modern backend team uses Git hosted on GitHub or GitLab, one repository per service (or a monorepo with selective builds), trunk-based development with pull requests lasting under a day, squash merges, a required CI check of about ten minutes, and automatic deployment of every commit on `main` through a canary rollout. A mobile team in the same company might use the same Git platform but cut weekly release branches from trunk because app-store review imposes a release cadence. A game studio in the same industry might use Perforce for art assets alongside Git for engine code. The concepts in this lesson let you see why each made its choice.

## Common mistakes

**Long-lived feature branches in a "CI" setup.** Running CI on a branch that has not merged with `main` for two weeks is building, not integrating. Keep branches under a day or two, and use feature flags for larger work.

**Rebasing shared branches.** Rewriting commits that colleagues have pulled breaks their history. Rebase only your own branch, and push with `--force-with-lease`.

**Reusing a branch after a squash merge.** Git does not know the squashed commits were merged, so the next merge from that branch replays old changes. Delete it and branch again from `main`.

**Trusting a clean merge.** No textual conflict does not mean the code works. Test the merged result, ideally through a merge queue.

**Committing secrets or large binaries.** Once pushed, a secret is in every clone's history; rotating the secret is the only real fix. Large binaries bloat every clone forever. Use secret scanning and Git LFS from the start.

**Copying GitFlow by default.** GitFlow is designed for versioned releases. For a continuously deployed service, it adds branches, merges and delay without benefit.

## Interview perspective

**"Merge versus rebase?"** Merge preserves exactly what happened with a merge commit and is safe on shared branches; rebase creates a linear history by rewriting commits and must not be used on commits others depend on. Mention squash as the common PR compromise.

**"Why do CI advocates prefer trunk-based development?"** Because CI is about integrating frequently; trunk-based development caps divergence at about a day, so conflicts and semantic breakages are small and caught quickly. Mention feature flags and branch by abstraction as the enablers.

**"When would you still use GitFlow or release branches?"** When you support multiple versions in the field or release through an external review process, such as mobile apps or libraries.

**"What is a three-way merge?"** Git compares both branch tips with their merge base; one-sided changes are taken automatically, overlapping changes conflict.

**Follow-up: "How do you roll back a bad squash-merged change?"** `git revert` the single squash commit, which creates a new commit undoing it, then let the pipeline deploy that. History is not rewritten, so everyone's clones stay consistent.

## Practice

1. Draw the history of `main` after landing the same three-commit feature by merge commit, squash and rebase. For each, write the command that would undo the whole feature.
2. Your team has a `develop` branch, feature branches lasting two weeks, and a monthly release. Propose a migration to trunk-based development in three steps, naming the practices you would introduce first.
3. A game studio with 200 GB of art assets and 30 engineers asks which VCS to use. Write a short recommendation with reasons.
4. Explain to a teammate why `git merge -s ours other` and `git merge -X ours other` produce different results.

```quiz
Q: main and feature have both gained new commits since feature was created. What does `git merge --ff-only feature` do on main?
- [ ] Creates a merge commit with two parents
- [ ] Rebases feature onto main automatically
- [x] Refuses to merge, because main cannot simply be moved forward to feature
- [ ] Squashes the feature commits into one
> A fast-forward is only possible when main is an ancestor of feature. Once both have diverged, a real merge (or a rebase first) is needed, and `--ff-only` deliberately refuses rather than creating a merge commit.
```

```quiz
Q: Which statement about squash merging is true?
- [ ] It keeps every feature-branch commit in main's history
- [x] It lands the whole branch as one new commit, so Git does not record the branch as merged
- [ ] It rewrites the commits already on main
- [ ] It requires the branch to be rebased first
> A squash creates a single new commit with one parent. The original branch commits are not ancestors of main, which is why reusing the branch later can replay old changes. Main's existing commits are untouched.
```

```quiz
Q: Why does trunk-based development support continuous integration better than GitFlow for a web service?
- [ ] It removes the need for code review
- [ ] It uses fewer CI minutes per commit
- [x] Everyone integrates into one branch at least daily, so conflicts and semantic breakages are found while small
- [ ] It forbids feature flags, so code is simpler
> CI means frequent integration into a shared mainline. Short-lived branches keep divergence small. Code review still happens through pull requests, and feature flags are one of the main enablers of trunk-based work, not something it forbids.
```

```quiz
Q: A team stores large, frequently changing 3D models that cannot be merged. What is the most appropriate approach?
- [ ] Commit them directly to Git like source code
- [x] Use Git LFS or a centralised system with file locking such as Perforce
- [ ] Store them only in developers' local folders
- [ ] Rebase more often to keep the repository small
> Plain Git keeps every version of every file in every clone, which becomes huge for binaries. Git LFS moves the content to a server, and centralised systems add exclusive locks so two people do not edit an unmergeable file at once.
```

## Quick revision {#quick-revision}

- A VCS records history, enables parallel work and combines it. Core terms: repository, commit, branch, merge, tag.
- Centralised (SVN, Perforce): history on server, commit needs server, good binaries and path permissions. Distributed (Git, Mercurial): full clone everywhere, local commits, cheap branches.
- Git: content-addressed objects; a commit points to a tree and its parent(s); a branch is a movable pointer.
- Fast-forward: move the pointer, no new commit; only if main has not diverged. `--ff-only` refuses otherwise.
- Merge commit: three-way merge against the merge base; two parents; complete history; revert with `git revert -m 1`.
- Squash: one new commit per PR; clean history; loses granular commits; delete the branch afterwards.
- Rebase: replays commits as new ones on top of main; linear; rewrites history — never on shared commits; use `--force-with-lease`.
- Git's default merge algorithm since 2.34 is `ort`. `-s ours` keeps our tree entirely; `-X ours` only prefers our side in conflicts.
- Test the merged result: clean textual merges can still break the build.
- GitFlow: `main`, `develop`, feature, release, hotfix branches; suits versioned releases; integrates late.
- Trunk-based: one main branch, short-lived branches, daily integration, feature flags, branch by abstraction, fast CI; suits continuous delivery.
- Choose Git by default; Git LFS or Perforce for large binaries; consider hosting, monorepo versus polyrepo, branch protection, merge methods, merge queue, CODEOWNERS.

## Key takeaways {#key-takeaways}

- Version control is the backbone of delivery: pushes trigger pipelines, commits identify artifacts, and reverts roll back changes.
- Distributed systems such as Git make branching cheap, which enables pull-request review and CI on every change.
- Merge commits, squashes and rebases trade a complete record against a readable linear history; pick one consistently and know how to revert with it.
- The branching model decides how often code is integrated; trunk-based development with short-lived branches is what makes CI continuous.
- GitFlow still fits software with versioned releases, but adds delay for continuously deployed services.
- Choose Git unless large binaries, extreme scale or locking needs point elsewhere, and configure the repository to protect the delivery workflow.
