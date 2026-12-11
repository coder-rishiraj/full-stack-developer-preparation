---
summary: DevOps is a way of building and running software in which the people who write code and the people who operate it share one goal, one workflow and fast feedback, supported by heavy automation. You will learn what DevOps is and is not, the stages of its lifecycle, how it differs from a traditional phase-by-phase process, the culture it depends on, how pipelines automate the path to production, and where the practice is heading.
difficulty: beginner
minutes: 45
objectives:
  - Explain what DevOps is, what problem it solves, and why it is not a job title or a single tool
  - Trace a change through the DevOps lifecycle from plan to monitor and name the feedback loops that connect the stages
  - Compare DevOps with a traditional waterfall-style lifecycle in terms of batch size, risk and feedback time
  - Describe the cultural practices — shared ownership, blameless reviews, small batches — that make the automation work
  - Measure delivery performance with the four DORA metrics and interpret the results
  - Identify current trends such as platform engineering, GitOps and DevSecOps and what each changes
---

## Introduction

Imagine a company in 2008. Developers spend three months building features for the next release. When the release is "done", they hand a bundle of code and a page of instructions to a separate operations team, who must install it on production servers over a weekend. The operations team has never seen the code. The install fails because a configuration file differs between the developers' test server and production. Developers say "it works on my machine"; operations say "your code broke the server". Customers wait another two weeks for the fix — which ships in the next big release, along with a new set of surprises.

Nobody in that story is incompetent. The problem is structural. Developers are rewarded for shipping change; operations are rewarded for stability, and change is the main threat to stability. The two groups have opposite incentives, separate tools and a wall between them over which work is "thrown". Every release is large, so every release is risky, so releases become rarer, so they become larger still.

**DevOps** is the response to that structure. It is a set of cultural practices, processes and tools that lets an organisation deliver software changes frequently and reliably by removing the wall: the people who build a service share responsibility for running it, the path from commit to production is automated, and information about how the software behaves in production flows back quickly to the people who can change it.

For a backend engineer this is not abstract. It decides whether you deploy your own code on a Tuesday afternoon in ten minutes or wait for a quarterly release window; whether you are paged when your service fails; whether you can see the metrics and logs of your code in production; and which tools — Git, CI pipelines, containers, infrastructure as code, monitoring — you will use every day. The rest of Track C's DevOps material builds on the foundations in this lesson.

## Before you start

You need very little background:

- **What a backend service is** — a program that runs on a server and answers requests, such as a Spring Boot application. Any lesson in the backend track gives you this.
- **A rough idea of automated tests** — what unit and integration tests are for. See [[c13-testing-strategy]] if this is new.
- **Version control basics** — that Git records changes as commits. This is taught properly in [[c14-version-control]].

## The intuition

Think about two restaurants. In the first, the chefs cook and then pass plates through a hatch to waiters they never speak to. If a customer complains that the soup is cold, the complaint reaches the waiter, who tells the manager, who mentions it at a monthly meeting. Chefs never find out which dishes come back.

In the second, the chefs can see the dining room. A customer's face tells them in seconds whether a dish worked. The ticket printer, the oven timers and the pass are arranged so that orders flow without anyone shouting. When something goes wrong — a burnt dish — the team asks what in the process allowed it, not who to blame, and fixes the process.

The second restaurant is not "faster cooks". It has **shorter feedback loops**, **shared ownership** of the customer's experience, and a **process designed for flow**. That is the essence of DevOps. The analogy stops working in one important way: a restaurant cannot automate tasting, but software can automate most checks — builds, tests, deployments, monitoring — and that automation is what lets DevOps teams release many times a day.

## What is DevOps {#c14-what-is-devops}

**DevOps** — a combination of "development" and "operations" — is an approach to delivering software in which development and operations responsibilities are shared by the same team or closely collaborating teams, the delivery path is automated, and feedback from production drives what happens next. The term was popularised around 2009, notably through Patrick Debois's DevOpsDays conferences and talks such as John Allspaw and Paul Hammond's "10+ Deploys per Day" at Flickr, which showed that frequent deployment and stability could go together.

The core claim is counter-intuitive and worth stating plainly: **deploying more often makes systems more stable, not less**, provided each deployment is small and automated. A release containing three months of changes has hundreds of things that can go wrong, and when it fails, finding which change caused it is hard. A deployment containing one small change has one thing that can go wrong; if it fails, the cause is obvious and the rollback is easy. Frequent small releases reduce both the chance and the cost of failure.

### What DevOps is not

Several misreadings are common enough to address directly.

**DevOps is not a tool.** Jenkins, GitHub Actions, Docker and Kubernetes are tools DevOps teams often use. Installing them does not make an organisation practise DevOps, just as buying running shoes does not make someone a runner. A team with Kubernetes and a separate operations department that receives quarterly hand-offs is not doing DevOps.

**DevOps is not only a job title.** Many companies hire "DevOps engineers", who usually build pipelines and infrastructure. That is a legitimate role, but if one person becomes the new wall — "throw it to the DevOps guy" — the original problem has been renamed, not solved.

**DevOps does not mean developers do everything alone.** It means the team that builds a service is accountable for running it, supported by platform tools and specialists for databases, security and networking.

**DevOps does not mean no process or no control.** High-performing DevOps organisations often have *more* control than traditional ones — every change is reviewed, tested, versioned and traceable — but the control is automated and built into the pipeline instead of being a manual approval board.

### The principles: CALMS and the Three Ways

Two frameworks summarise the ideas and appear often in interviews.

**CALMS** names five pillars: **Culture** (shared responsibility, trust), **Automation** (builds, tests, deployments, infrastructure), **Lean** (small batches, limiting work in progress, removing waste), **Measurement** (data about flow and reliability) and **Sharing** (knowledge, tools and lessons across teams).

**The Three Ways**, from Gene Kim and co-authors' *The Phoenix Project* and *The DevOps Handbook*, describe the same ideas as flows:

1. **Flow** — optimise the speed of work from development to production, left to right: small batches, automation, no long queues.
2. **Feedback** — amplify information flowing right to left, from production back to development: monitoring, alerts, fast test results.
3. **Continual learning and experimentation** — a culture that takes risks deliberately, learns from failure, and turns improvements into daily habit.

### A concrete picture

A Spring Boot developer on a DevOps team fixes a bug in the order service. She opens a pull request; CI builds the code and runs tests in eight minutes; a colleague reviews it; she merges. The pipeline builds a container image, deploys it to staging, runs smoke tests and then rolls it out to production gradually. Twenty minutes after merging, she checks the service's dashboard and sees the error rate for the bug's endpoint fall to zero. If it had risen instead, the deployment would have rolled back automatically, and she would be the one paged — which is precisely why she cares about the dashboard. That is DevOps from a developer's chair.

## The DevOps lifecycle {#c14-devops-lifecycle}

The **DevOps lifecycle** is the continuous sequence of activities a change passes through, from deciding to make it to observing it in production. It is usually drawn as an infinity loop, to show that it never ends: what you learn while operating the software feeds the next round of planning. The commonly used eight stages are plan, code, build, test, release, deploy, operate and monitor.

```mermaid title="The DevOps lifecycle as a continuous loop"
flowchart LR
    P["Plan"] --> C["Code"] --> B["Build"] --> T["Test"] --> R["Release"]
    R --> D["Deploy"] --> O["Operate"] --> M["Monitor"]
    M -- "feedback: incidents, metrics, user behaviour" --> P
    T -- "fast feedback: failed tests" --> C
```

Each stage has a purpose, typical tools, and an output that the next stage consumes.

**Plan.** The team decides what to build: user stories, bug reports, technical work, and — crucially — items that came from monitoring and incidents in the previous loop. Work is broken into small pieces that can be finished and shipped in days, not months. Tools: issue trackers such as Jira, Linear or GitHub Issues. Output: a small, well-defined unit of work.

**Code.** Developers write code and tests on short-lived branches and integrate into the shared mainline frequently. Code review happens here, usually as pull requests. Tools: Git and a hosting platform (GitHub, GitLab, Bitbucket), IDEs, linters. Output: a reviewed commit on the mainline. See [[c14-version-control]].

**Build.** An automated system compiles the code, resolves dependencies and produces a versioned **artifact** — a JAR file, a container image — that can be deployed. The same artifact is used in every later stage, so what you tested is exactly what you ship ([[c14-immutable-artifacts]]). Tools: Maven or Gradle, Docker, CI servers.

**Test.** Automated tests run against the build: unit, integration, contract and security scans. A failure stops the pipeline and goes straight back to the developer. Strategy for this stage is covered in [[c13-ci-testing-strategy]].

**Release.** The artifact is approved as a release candidate: versioned, tagged, stored in an artifact registry, with release notes. In mature setups this approval is automatic when all checks pass. Releasing (making a version available) is separate from deploying (putting it on servers), and both are separate from exposing a feature to users, which feature flags can control.

**Deploy.** The artifact is installed in an environment — staging, then production — by automation, not by hand. Strategies such as rolling, blue-green and canary deployment reduce risk ([[c14-deployment-automation]], [[c14-k8s-rolling-updates]]). Infrastructure is often created by code as well ([[c14-iac]]).

**Operate.** The software runs and serves users. Operations work includes scaling, applying patches, handling incidents, managing configuration and secrets, and keeping capacity ahead of demand.

**Monitor.** Metrics, logs and traces show how the system behaves: latency, error rates, saturation, business metrics such as orders per minute. Alerts notify the owning team when user-facing objectives are at risk ([[c14-monitoring-logging]]). What is learned — a slow query, a confusing feature, an incident — becomes a new item in planning, closing the loop.

### Feedback loops inside the lifecycle

The loop in the diagram is the largest, slowest feedback cycle. Inside it are faster ones, and much of DevOps is about making each of them as short as possible:

| Loop | From → to | Target time |
|---|---|---|
| Compiler and IDE | code → code | seconds |
| Local tests | code → code | under a minute |
| CI on a pull request | push → developer | under ~10 minutes |
| Code review | PR → author | hours |
| Deployment monitoring | deploy → team | minutes after release |
| Incident review | production → plan | days |

When a loop is slow, people batch work to avoid waiting for it, and larger batches bring back the risks DevOps exists to remove. A 40-minute CI run is therefore not only an annoyance; it pushes a team back toward big, infrequent changes.

### "Continuous" everything

Several terms describe how automated the lifecycle is, and they are often confused:

- **Continuous Integration (CI)** — every developer merges to the mainline at least daily, and every merge is built and tested automatically.
- **Continuous Delivery (CD)** — every change that passes the pipeline is *releasable*: it could go to production at any time with a button press. Deployment may still be a human decision.
- **Continuous Deployment** — every change that passes the pipeline *is* deployed to production automatically, with no human step.

The difference between the two CDs is whether the final step is a decision or an automatic consequence. [[c14-ci-vs-cd]] covers this in depth.

## DevOps vs traditional SDLC {#c14-devops-vs-traditional-sdlc}

The **Software Development Life Cycle (SDLC)** is the general term for the stages software goes through: requirements, design, implementation, testing, deployment and maintenance. Every way of building software has an SDLC. What differs is how the stages are arranged in time and who performs them. The "traditional" SDLC usually means the **waterfall** model, in which each stage is completed for the whole project before the next starts, and each stage is often owned by a different team.

### How waterfall works and why it existed

In waterfall, a project gathers all requirements first, then produces a full design, then implements everything, then hands it to a testing team, then to operations for deployment. Each phase ends with a document and a sign-off. This model came from engineering disciplines where changes late in a project are extremely expensive — you cannot easily move a bridge's foundations after pouring concrete — and from an era when software shipped on physical media, where releasing once a year was a physical necessity.

Waterfall is not foolish. Its emphasis on upfront thinking and documentation suits projects with fixed, well-understood requirements, heavy regulation, or hardware that cannot be updated. Its problem for most modern web and backend software is that requirements change during the project, customers learn what they want by using early versions, and the software *can* be updated at any time — so the reasons for long phases no longer apply, while their costs remain.

**Agile** methods, popularised by the 2001 Agile Manifesto, shortened the development cycle into iterations of one to four weeks with working software at the end of each. But many agile teams still threw finished iterations over the wall to operations, so code that was "done" every two weeks still reached users quarterly. DevOps extends the agile idea of short cycles through deployment and operations.

### A side-by-side comparison

| Aspect | Traditional (waterfall-style) | DevOps |
|---|---|---|
| Release frequency | Months to years | Daily to many times per day |
| Batch size | Whole project or large release | Single small change |
| Team structure | Separate dev, QA and ops teams with hand-offs | Cross-functional team owns build and run |
| Testing | A phase near the end, mostly manual | Continuous, mostly automated, on every change |
| Deployment | Manual, scheduled, often at weekends | Automated, routine, during working hours |
| Change approval | Change advisory board meetings | Peer review plus automated checks in the pipeline |
| Feedback from users | After release, months later | Minutes to days, through monitoring and experiments |
| Failure handling | Avoid failure through long testing; blame | Expect failure; limit blast radius, recover fast, learn |
| Main risk | Large releases fail in hard-to-diagnose ways | Speed without discipline can ship defects quickly |

### Why small batches reduce risk

The single most important difference is **batch size**. Consider a release of 200 changes. If 2% of changes contain a defect that reaches production, about four defects ship together. When the release misbehaves, the team must work out which of 200 changes are responsible, possibly with interactions between them. Rolling back removes all 200 changes, including the good ones.

Now ship the same 200 changes as 200 separate deployments. The same four defects ship — but each one arrives alone. When the error rate rises right after a deployment, the cause is the one change in it. Rollback removes one change. The developer who wrote it did so yesterday and remembers how it works. The total number of defects did not fall, but the **time to detect and fix each one** fell dramatically, and in practice the defect rate also falls because small changes are easier to review and test.

### When traditional approaches still fit

Some contexts genuinely need longer cycles or heavier gates: embedded software in medical devices, avionics, firmware that cannot be updated in the field, and systems under regulation that requires formal validation for every release. Even there, teams often adopt DevOps practices *internally* — automated builds, CI, infrastructure as code — while releasing externally on a slower, audited cadence. The comparison is not "old is bad, new is good"; it is "match the cycle to how cheaply you can change the software after release".

## Culture, collaboration and feedback loops {#c14-devops-culture-collaboration}

**DevOps culture** is the set of shared values and habits that make fast, safe delivery possible: shared ownership of outcomes, trust and transparency between roles, learning from failure without blame, and decisions informed by feedback rather than opinion. Culture is listed first in CALMS for a reason. Organisations that buy DevOps tools without changing how teams work usually end up with automated hand-offs between the same silos — faster, but still throwing work over a wall.

### Shared ownership: "you build it, you run it"

The phrase, associated with Amazon's CTO Werner Vogels in a 2006 interview, sums up the central cultural change: the team that builds a service also operates it, including being on call. This aligns incentives. When the developers who write code are the ones woken at 3 a.m. by its failures, they invest in tests, timeouts, graceful degradation and good logging, because they pay the cost of not doing so.

Shared ownership does not mean every developer must become an expert in networking and Linux kernels. It means the team is accountable for its service's behaviour in production, and the organisation provides platforms, tooling and specialist help so that this accountability is realistic.

### Collaboration across roles

Collaboration means the people with different expertise work together from the start instead of passing artefacts between phases. Concretely:

- Operations and security engineers take part in design reviews, so concerns about scaling, observability or data protection shape the design rather than blocking the release.
- Developers can see production dashboards and logs for their services, and operations engineers can read and contribute to application code and pipeline configuration.
- Teams agree on shared goals expressed as **Service Level Objectives (SLOs)** — for example "99.9% of checkout requests succeed within 300 ms over 30 days". An SLO turns the old development-versus-operations argument into a shared budget: while the service is within its objective, the team can ship faster; when the **error budget** is spent, it prioritises reliability work. This idea comes from Google's Site Reliability Engineering (SRE) practice, which is one concrete implementation of DevOps principles.

### Blameless post-incident reviews

When something fails in production, a DevOps team holds a **blameless post-incident review** (often called a postmortem). The group reconstructs what happened as a timeline, identifies the contributing factors, and agrees on actions to prevent recurrence or reduce impact. "Blameless" does not mean nobody is responsible for actions; it means the review assumes people acted reasonably given what they knew, and asks what in the system — missing alerts, confusing dashboards, a deployment process with no rollback — made the failure possible.

The reason is practical. If engineers are punished for mistakes, they hide them, and the organisation loses exactly the information it needs. If they can describe a mistake openly, the organisation learns, fixes the system, and the next engineer cannot make the same mistake. A typical outcome of a good review is not "be more careful" but "add a check to the pipeline so this class of error cannot reach production".

> [!NOTE] Psychological safety and performance
> The DORA research programme has repeatedly reported that a generative organisational culture — high cooperation, messengers not punished, failures treated as learning opportunities — predicts better software delivery performance. The categories come from sociologist Ron Westrum's typology of organisational cultures (pathological, bureaucratic, generative).

### Feedback loops as a cultural habit

Tools produce feedback; culture decides whether anyone acts on it. Healthy habits include treating a broken mainline build as everyone's top priority, reviewing dashboards after every deployment, sharing incident reviews widely, running regular retrospectives, and giving teams time to fix the problems they find. A team that collects excellent metrics but never changes its plans in response has instrumentation, not feedback.

### Small batches and limited work in progress

From Lean manufacturing comes the idea that work waiting in a queue is waste. A feature that is coded but not deployed delivers no value and accumulates risk as the mainline changes around it. DevOps teams therefore limit **work in progress (WIP)**: finish and ship one thing before starting several more, keep branches short-lived, and use feature flags to merge incomplete features safely instead of holding them on long branches.

## Automation, workflow and pipelines {#c14-devops-automation-workflow}

**Automation** in DevOps means replacing manual, repeatable steps in the delivery and operation of software — compiling, testing, packaging, provisioning servers, deploying, rolling back, checking health — with code that runs the same way every time. The central artifact of this automation is the **pipeline**: an automated, ordered sequence of stages that takes a commit and turns it into a tested, deployed change, stopping at the first stage that fails.

### Why automate

Automation is not mainly about saving typing. It provides four properties that manual work cannot:

- **Repeatability.** A script deploys the same way at 3 p.m. on Tuesday and 3 a.m. on Sunday, regardless of who is on call. A twelve-step manual runbook will eventually be run with step seven skipped.
- **Speed.** Builds, tests and deployments that take a person an hour take a pipeline minutes, which shortens every feedback loop in the lifecycle.
- **Traceability.** Every pipeline run records which commit, which tests, which artifact and which environment. When auditors or incident responders ask "what changed?", the answer exists.
- **Safety through consistency.** Because the process is code, it can be reviewed, versioned and improved like application code. A fix to the deployment process applies to every future deployment.

A useful rule of thumb: if you have done something manually three times and expect to do it again, automate it. If it is risky — deployments, database changes, credential rotation — automate it sooner.

### Anatomy of a pipeline

A typical pipeline for a Spring Boot service has these stages:

```mermaid title="A typical CI/CD pipeline for a backend service"
flowchart LR
    A["Commit pushed"] --> B["Build and unit test"]
    B --> C["Integration tests and security scans"]
    C --> D["Build image, push to registry"]
    D --> E["Deploy to staging, smoke tests"]
    E --> F{"Manual approval? (continuous delivery)"}
    F --> G["Deploy to production gradually"]
    G --> H["Watch metrics; roll back on failure"]
```

Each stage is a **quality gate**: the change moves forward only if the stage passes. Early stages are fast and cheap, so most problems are caught within minutes; later stages are slower and closer to production. The stages are covered in detail in [[c14-pipeline-stages]].

Here is a compact pipeline written for GitHub Actions. Pipelines are themselves code, stored in the repository next to the application:

```yaml title=".github/workflows/delivery.yml"
name: delivery
on:
  push:
    branches: [main]
jobs:
  build-test:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with: { distribution: temurin, java-version: '21', cache: gradle }
      - run: ./gradlew build          # compiles and runs all tests; fails the job on error
  image:
    needs: build-test                 # runs only if build-test succeeded
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - run: docker build -t registry.example.com/orders:${{ github.sha }} .
      # pushing and deploying need registry credentials stored as pipeline secrets
```

Two details show DevOps principles at work. The image is tagged with the commit SHA (`github.sha`), so every artifact is traceable to exact source code and never overwritten. And `needs: build-test` makes the image job depend on tests passing — the gate is encoded, not remembered. Credentials are not written in the file; they come from the platform's secret store ([[c14-pipeline-secrets]]).

### Beyond the pipeline: automating everything around it

Pipelines automate the path to production, but DevOps automation reaches further:

- **Infrastructure as Code (IaC).** Servers, networks, load balancers and databases are declared in files (Terraform, CloudFormation) and created by tools, so environments are reproducible and reviewable ([[c14-iac]]).
- **Configuration management.** Application settings are versioned and injected per environment, not edited on servers.
- **Containers.** Packaging the application with its runtime into an image removes "works on my machine" differences between environments ([[c14-containers]]).
- **Automated operations.** Auto-scaling, health checks that replace failed instances, automatic rollback when error rates rise, and alert routing to the on-call engineer.

### Workflow: how work moves through the team

Automation needs a matching **workflow** — the agreed way work moves from idea to production. A common DevOps workflow is: pick a small item from the backlog, create a short-lived branch, open a pull request early, let CI run, get a review, merge to the mainline, and let the pipeline deploy. The branching model behind this — trunk-based development versus long-lived branches — strongly affects how well CI works, and is compared in [[c14-trunk-vs-gitflow]].

### Measuring the workflow: the DORA metrics

How do you know whether your delivery process is improving? The **DORA metrics**, from the DevOps Research and Assessment programme (now part of Google Cloud) and the book *Accelerate* by Nicole Forsgren, Jez Humble and Gene Kim, are the most widely used measures. Two measure speed and two measure stability:

- **Deployment frequency** — how often the team deploys to production.
- **Lead time for changes** — how long from a commit to that commit running in production.
- **Change failure rate** — the share of deployments that cause a failure in production needing remediation.
- **Time to restore service** — how long it takes to recover when a deployment causes a failure. Recent State of DevOps reports call this *failed deployment recovery time*.

The program below computes these four numbers from one week of deployment records. It is a simplified model: real tooling reads them from the CI system and incident tracker.

```java title="DoraMetrics.java"
import java.time.*;
import java.util.*;

public class DoraMetrics {
    // One production deployment: when its oldest commit was made, when it went live,
    // whether it caused a failure, and when service was restored if it did.
    record Deploy(LocalDateTime committed, LocalDateTime deployed,
                  boolean failed, LocalDateTime restored) {}

    public static void main(String[] args) {
        LocalDateTime d = LocalDateTime.of(2026, 3, 2, 9, 0); // a Monday
        List<Deploy> week = List.of(
            new Deploy(d.minusHours(20), d.plusHours(1), false, null),
            new Deploy(d.plusHours(2), d.plusHours(6), true, d.plusHours(6).plusMinutes(35)),
            new Deploy(d.plusDays(1), d.plusDays(1).plusHours(3), false, null),
            new Deploy(d.plusDays(2), d.plusDays(3), false, null),
            new Deploy(d.plusDays(3).plusHours(1), d.plusDays(3).plusHours(5), true,
                       d.plusDays(3).plusHours(7)),
            new Deploy(d.plusDays(4), d.plusDays(4).plusHours(2), false, null));

        double perDay = week.size() / 5.0; // five working days
        List<Long> leadMinutes = week.stream()
            .map(x -> Duration.between(x.committed(), x.deployed()).toMinutes())
            .sorted().toList();
        long medianLead = (leadMinutes.get(2) + leadMinutes.get(3)) / 2; // even count
        long failures = week.stream().filter(Deploy::failed).count();
        double restoreAvg = week.stream().filter(Deploy::failed)
            .mapToLong(x -> Duration.between(x.deployed(), x.restored()).toMinutes())
            .average().orElse(0);

        System.out.printf("deployment frequency : %.1f per working day%n", perDay);
        System.out.println("lead time (minutes)  : " + leadMinutes);
        System.out.printf("median lead time     : %d h %d min%n", medianLead / 60, medianLead % 60);
        System.out.printf("change failure rate  : %d of %d = %.0f%%%n",
            failures, week.size(), 100.0 * failures / week.size());
        System.out.printf("mean time to restore : %.1f min%n", restoreAvg);
    }
}
```

```output
deployment frequency : 1.2 per working day
lead time (minutes)  : [120, 180, 240, 240, 1260, 1440]
median lead time     : 4 h 0 min
change failure rate  : 2 of 6 = 33%
mean time to restore : 77.5 min
```

Reading the output: six deployments in five working days is a little over one per day. Lead times are mostly a few hours, but two changes waited 21 and 24 hours — the median (4 hours) hides those, which is why teams look at the distribution as well as the middle value. The median is used rather than the mean because one very slow change would otherwise dominate. A 33% change failure rate is high: one deployment in three causes a problem. The two failures took 35 and 120 minutes to fix, averaging 77.5. A team looking at these numbers would ask why two changes waited a day (a slow review? a manual approval?) and what the two failures had in common.

> [!WARNING] Metrics are for learning, not for ranking
> The DORA metrics describe a delivery system. Turning them into individual targets invites gaming — splitting one change into five deployments to raise frequency, or not labelling incidents to lower the failure rate. Use them to spot bottlenecks and track whether changes to the process help.

## In real systems

At a company practising DevOps, a backend engineer's ordinary week includes: merging several small changes that deploy automatically within the hour; reviewing the team's service dashboard after each deployment; one week in six on call for the team's services; taking part in a blameless review after an incident; and adjusting a Terraform file or pipeline step when the service needs a new queue or environment variable. Large organisations formalise much of this through an internal developer platform, while small startups may have each team assemble its own pipeline from GitHub Actions and a cloud provider's managed services. The principles are the same at both scales.

## Evolution and future trends {#c14-devops-evolution-trends}

DevOps is not a fixed standard; it is a movement that keeps absorbing new practices. Understanding how it evolved explains why today's tools look the way they do, and the current trends indicate what a backend engineer will likely meet in the next few years.

### How DevOps evolved

The roots go back to the 2000s. **Agile** (2001) shortened development cycles. **Continuous Integration**, described by Martin Fowler and others and practised in Extreme Programming, made frequent merging safe. Around 2008–2009, practitioners such as Andrew Shafer and Patrick Debois discussed "agile infrastructure", and the first DevOpsDays (Ghent, 2009) named the movement. **Continuous Delivery**, Jez Humble and David Farley's 2010 book, described the deployment pipeline in detail.

The early 2010s brought the tools that made the ideas cheap: configuration management (Puppet, Chef, Ansible), public cloud with APIs for everything, and, from 2013, **Docker** containers that packaged an application with its runtime. **Kubernetes** (open-sourced by Google in 2014) became the dominant way to run containers at scale. Hosted CI services such as GitHub Actions (generally available 2019) put pipelines next to the code. Meanwhile **Site Reliability Engineering**, described in Google's 2016 SRE book, gave operations a software-engineering discipline with SLOs and error budgets. And *Accelerate* (2018) gave the movement research-backed metrics.

### Current trends

**Platform engineering.** As tooling grew more complex, "you build it, you run it" began to overload product teams with Kubernetes manifests, Terraform modules and pipeline YAML. Platform engineering responds by having a dedicated team build an **Internal Developer Platform (IDP)**: a self-service layer that offers "golden paths" — templates and automated workflows for creating a service, a database or a pipeline with good defaults already built in. Tools such as Backstage (open-sourced by Spotify) provide portals for this. The goal is to reduce cognitive load on product teams without bringing back the old wall: the platform is a product, and the product teams are its customers.

**GitOps.** In GitOps, the desired state of the system — which image versions run, with which configuration — is stored declaratively in a Git repository, and an agent in the cluster (such as Argo CD or Flux) continuously makes reality match Git. Deploying becomes a pull request; rolling back becomes reverting a commit; the Git history is the audit log.

**DevSecOps and supply-chain security.** Security is moving into the pipeline: dependency and image scanning, secret detection, signed artifacts and **Software Bills of Materials (SBOMs)** listing every component in a build. High-profile supply-chain attacks pushed this forward, along with frameworks such as SLSA (Supply-chain Levels for Software Artifacts). See [[c14-devsecops]].

**Observability.** Monitoring predefined metrics is being complemented by observability: rich, correlated telemetry (metrics, logs, traces) that lets engineers ask new questions about unfamiliar failures. OpenTelemetry has become the common vendor-neutral standard for producing it.

**Infrastructure abstraction.** Serverless functions and managed container platforms (AWS Lambda, Fargate, Cloud Run) remove server management for many workloads, shifting operations effort to configuration, cost and observability ([[c15-lambda]]).

**AI-assisted delivery.** AI coding assistants and agents are increasingly used to write code, tests, pipeline configuration and incident summaries. This raises the volume of changes, which makes the DevOps fundamentals more important, not less: fast reliable tests, small reviewable changes, and strong production feedback are what make a high rate of change safe. Treat specific claims about AI's impact on delivery metrics with caution; the research is still early.

**FinOps and sustainability.** Cloud cost is now an engineering concern alongside reliability; teams are expected to see and manage what their services cost, and increasingly their energy use.

The common thread is that each trend takes something DevOps already valued — automation, feedback, shared ownership — and extends it to a new area or packages it so more teams can use it.

## Trade-offs and alternatives

DevOps has real costs. Building pipelines, test suites and monitoring takes significant upfront investment before delivery gets faster. On-call duty for developers can harm well-being if incidents are frequent and the team lacks authority to fix their causes. Very small teams may not need elaborate pipelines; a simple build-and-deploy script and good tests may be enough. And in regulated environments, automated controls must be designed carefully to satisfy auditors.

The main alternatives are the traditional separated model — suitable where software changes rarely and stability through infrequent change is acceptable — and outsourced operations through fully managed platforms, where much of "Ops" becomes a vendor's responsibility. Most organisations end up with a hybrid: DevOps practices in product teams, a platform team providing shared tooling, and SRE practices for the most critical services.

## Common mistakes

**Renaming the ops team "DevOps".** If the same separate team receives hand-offs, nothing has changed except titles. The test is whether the people who write a service see and respond to its production behaviour.

**Buying tools before changing practice.** A Kubernetes cluster fed by quarterly releases delivers none of the benefits. Start with small batches, automated tests and a simple pipeline; adopt heavier tools when a real need appears.

**Automating a bad process.** Automating a 30-step manual release with five approvals produces a slow automated release. Simplify the process first, then automate what remains.

**Ignoring the feedback half.** Teams often invest in deploying fast and neglect monitoring, so they ship faster into the dark. A deployment without observable success criteria is a guess.

**Blame after incidents.** Punishing the engineer who ran the failing command teaches everyone to hide information. Ask what allowed the failure and change the system.

**Using metrics as targets for individuals.** DORA metrics measure the delivery system. Ranking people by deployment counts produces gaming and damages the culture the metrics depend on.

## Interview perspective

**"What is DevOps?"** Avoid answering with a tool list. A strong answer: a culture and set of practices in which development and operations share responsibility for delivering and running software, supported by automation of build, test, deployment and infrastructure, and by fast feedback from production. Mention that the aim is frequent, small, low-risk changes.

**"Why is deploying more often safer?"** Smaller batches mean fewer changes per deployment, so failures are rarer, easier to diagnose and quicker to roll back, and the author still remembers the change.

**"How would you measure a team's DevOps maturity?"** Use the four DORA metrics, explain each, and say they should be used to find bottlenecks, not rank people. Mention cultural indicators too — blameless reviews, shared on-call, time to fix a broken build.

**"Continuous delivery versus continuous deployment?"** Delivery keeps every change releasable with a human deciding when; deployment ships every passing change automatically.

**Follow-up: "What is platform engineering, and does it contradict 'you build it, you run it'?"** It provides self-service golden paths so product teams can own their services without becoming infrastructure experts; it supports ownership by reducing cognitive load, as long as the platform is treated as a product rather than a new hand-off point.

## Practice

1. Draw the DevOps lifecycle for a feature you have built (or an imaginary "add a discount code to checkout" feature). For each stage, write what tool or activity would be used and what output it produces.
2. Modify the `DoraMetrics` program so that one deployment has a lead time of five days. How much do the median and the mean lead time change? Which is the better summary, and why?
3. Write a one-page blameless review for this incident: a configuration change raised a database connection-pool size, the database hit its connection limit, and checkout failed for 25 minutes. Focus on contributing factors and system fixes.
4. Your company releases quarterly with a two-day manual deployment. List the first three changes you would propose, in order, and justify the order.

```quiz
Q: Which statement best describes DevOps?
- [ ] A job title for engineers who manage Kubernetes clusters
- [ ] A tool suite consisting of Jenkins, Docker and Terraform
- [x] A culture and set of practices where building and running software are shared responsibilities, supported by automation and fast feedback
- [ ] A methodology that removes code review to deploy faster
> DevOps is primarily about how teams work: shared ownership, automation and feedback. Tools support it, and the job title exists, but neither defines it. Code review is kept, usually in pull requests, with automated checks alongside it.
```

```quiz
Q: A team moves from monthly releases of about 100 changes to deploying each change separately. Assuming the same number of defective changes, what is the main improvement?
- [ ] No defects reach production any more
- [x] Each defect arrives alone, so it is detected, diagnosed and rolled back faster
- [ ] Testing is no longer needed because rollback is easy
- [ ] The operations team can stop monitoring
> Small batches do not magically remove defects, but when one deployment contains one change, the cause of a problem is obvious and rollback affects only that change. Testing and monitoring remain essential; they are what detect the defect quickly.
```

```quiz
Q: Which pair are the two stability metrics among the four DORA metrics?
- [ ] Deployment frequency and lead time for changes
- [ ] Code coverage and test count
- [x] Change failure rate and time to restore service
- [ ] CPU utilisation and memory usage
> Deployment frequency and lead time measure speed. Change failure rate and time to restore (failed deployment recovery time) measure stability. Coverage and resource usage are useful engineering numbers but not DORA delivery metrics.
```

```quiz
Q: What is the purpose of a blameless post-incident review?
- [ ] To avoid holding anyone responsible for follow-up actions
- [ ] To find the engineer who caused the incident
- [x] To learn which system conditions allowed the failure and change them, while keeping people willing to share information
- [ ] To decide whether to stop deploying for a month
> Blameless reviews assume people acted reasonably with what they knew and look for system fixes such as alerts, safeguards and pipeline checks. Follow-up actions still have owners. Blame makes people hide information, which leaves the system unchanged.
```

## Quick revision {#quick-revision}

- DevOps: shared responsibility for building and running software, automated delivery, fast feedback from production. Not a tool, not just a job title.
- Core claim: frequent small deployments are safer than rare large ones — fewer changes per deploy, easier diagnosis, smaller rollback.
- CALMS: Culture, Automation, Lean, Measurement, Sharing. Three Ways: flow, feedback, continual learning.
- Lifecycle: plan → code → build → test → release → deploy → operate → monitor → back to plan. Shorten every feedback loop inside it.
- CI: merge daily, build and test every merge. Continuous delivery: every passing change is releasable. Continuous deployment: every passing change is deployed automatically.
- Traditional SDLC (waterfall): sequential phases, separate teams, large releases, late testing. Fits rarely changing, heavily regulated or non-updatable software.
- Culture: "you build it, you run it", SLOs and error budgets, blameless reviews, limited work in progress, psychological safety.
- Automation gives repeatability, speed, traceability and consistency. Pipelines are code with quality gates; artifacts are built once and promoted.
- DORA metrics: deployment frequency, lead time for changes (speed); change failure rate, time to restore (stability). Use for learning, not ranking.
- Trends: platform engineering and IDPs, GitOps, DevSecOps and SBOMs, observability with OpenTelemetry, serverless, AI-assisted delivery, FinOps.

## Key takeaways {#key-takeaways}

- DevOps fixes a structural problem — opposed incentives and hand-offs between building and running software — by sharing ownership and shortening feedback.
- Small, frequent, automated changes reduce both the likelihood and the cost of failure.
- The lifecycle is a loop: production feedback must flow back into planning, or the team is only deploying faster into the dark.
- Culture comes first; tools automate whatever process exists, good or bad.
- Measure delivery with the DORA metrics to find bottlenecks, not to rank people.
- New trends such as platform engineering, GitOps and DevSecOps extend the same principles to more teams and more areas.
