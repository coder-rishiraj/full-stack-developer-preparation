---
summary: Design an online coding judge like LeetCode or Codeforces, where millions of users submit untrusted code in many languages and get a verdict in seconds, even during a contest when tens of thousands submit at once. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on secure sandboxing, the submission queue and language workers, and test storage, scoring and result streaming, with runnable simulations.
difficulty: advanced
minutes: 100
objectives:
  - Gather requirements for an online judge and estimate submission rate, contest peaks, worker cores and storage from stated assumptions
  - Design a sandbox that runs hostile code with limits on CPU, memory, processes, files and network, and explain each isolation layer
  - Design a submission queue with per-language worker pools, leases, retries, idempotent results and a dead-letter queue
  - Design test case storage, output checking, verdict and partial scoring rules, and push results to users in real time
  - Walk through failures of each component and present the design in a 45-minute interview
---

## Introduction

An **online judge** is a service that takes a program someone wrote, runs it against hidden test cases, and says whether it is correct and fast enough. LeetCode, Codeforces, HackerRank, AtCoder, Kattis and the judges used by programming olympiads and hiring platforms all work this way. The user picks a problem, writes a solution in C++, Java, Python or another language, presses Submit, and within seconds sees a **verdict**: Accepted, Wrong Answer, Time Limit Exceeded, Memory Limit Exceeded, Runtime Error or Compilation Error.

Two things make this harder than it looks. First, every submission is **untrusted code written by strangers**, and the judge runs it on its own machines. Some people will try to read the hidden test files, open network connections, fork thousands of processes, fill the disk, or escape to the host. The judge must treat every submission as hostile and still give honest timing measurements. Second, load is extremely **bursty**. On an ordinary day submissions trickle in; when a weekly contest starts, tens of thousands of people submit within minutes of each other, and every one of them is watching a spinner and a scoreboard.

An everyday picture: a driving-test centre. Candidates queue at the front desk (the submission queue). Each one is assigned an examiner who speaks their language (a language worker). The test happens on a closed course with cones, a speed limit and a time limit, so a candidate who goes wild cannot hurt anyone outside (the sandbox). The examiner follows a fixed checklist and writes the result on a form, which the candidate sees as soon as it is ready (tests, scoring and result streaming). The analogy stops working at the sandbox: a driving candidate is not actively trying to break out of the course, while some submissions are.

## Before you start

- [[d5-queues]], [[d5-ack-visibility-dlq]] and [[d5-producer-consumer]] explain work queues, leases, acknowledgements and dead-letter queues, which carry every submission here.
- [[d4-idempotency]] and [[d4-delivery-semantics]] explain why a job processed twice must not produce two results.
- [[d7-backpressure]], [[d7-load-shedding]] and [[d7-priority-fairness]] explain how to stay up and fair when submissions arrive faster than workers can judge them.
- [[d6-sse]], [[d6-websockets]] and [[d6-polling-long-polling]] compare ways to push a verdict back to the browser.
- [[d5-object-storage]] explains where test data and large artefacts live.
- [[d7-threat-modeling]] explains how to list what an attacker could try, which drives the sandbox design.

## Requirements

### Functional requirements

1. **Problems**: browse problems with a statement, examples, limits (time and memory) and supported languages.
2. **Run**: execute code against the visible examples or custom input, for quick feedback.
3. **Submit**: judge code against all hidden tests and return a verdict, runtime and memory used.
4. **Languages**: at least C, C++, Java, Python, JavaScript, Go and Rust, each with a pinned compiler or runtime version.
5. **Contests**: timed events with a live scoreboard, per-problem scores, penalties and partial credit.
6. **History**: users see all their past submissions with code and results.
7. **Problem setters** upload tests, reference solutions and, when needed, a custom checker.

Out of scope unless asked: plagiarism detection, the discussion forum, editorial content, the in-browser editor itself.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Security | Submitted code cannot read tests, reach the network, affect other submissions or touch the host | Leaked tests ruin contests; a host escape is a breach |
| Correctness and fairness | Same code gets the same verdict every time; timing is stable within a few percent | A flaky TLE costs contestants points and trust |
| Latency | Verdict in under 5 s at p50 for a normal submission on an ordinary day; under 30 s at contest peak | Users wait watching the screen |
| Throughput | Absorb a contest burst of several hundred submissions per second | Contests are the reason many users come |
| Availability | Accepting submissions matters more than instant judging; queue rather than reject | A lost submission during a contest is worse than a slow one |
| Durability | No accepted submission or verdict is ever lost | Scores and history are permanent records |

Notice the trade-off already visible in the table: the judge prefers **queueing** to **rejecting**, because a contestant would rather wait 30 seconds than see an error.

## Scale estimates

Assumptions:

- 1 million daily active users, each making 5 run or submit requests on an active day: **5 million executions per day**.
- A weekly contest: 50,000 participants, 4 problems, 3 submissions per problem on average, over 90 minutes. Bursts inside the contest reach 5x the contest average.
- Average judge cost is 4 CPU-seconds per submission (compilation plus running about 50 tests). Interpreted languages and heavy problems cost more; "run on examples" costs less. Treat 4 s as an assumption to revisit with real data.
- Source code averages 5 KB. Test data per problem averages 50 MB; the library has 3,000 problems.

**Daily average.** 5 × 10⁶ / 86,400 ≈ **58 executions per second**. At 4 CPU-seconds each that is about 232 cores busy on average.

**Contest.** 50,000 × 4 × 3 = 600,000 submissions in 5,400 s ≈ **111 per second**; bursts of 5x ≈ **555 per second**. At 4 CPU-seconds each: 555 × 4 ≈ **2,220 cores** busy. With headroom for timing stability (we will see that judges avoid running workers at full utilisation), plan about **3,000 cores** for contest peaks, roughly ten times the daily average. Autoscaling is not optional: keeping 3,000 cores idle all week is expensive, and cloud machines take a minute or two to boot, so capacity is scaled up **before** a contest starts rather than in reaction to it.

**Storage.** Source: 5 × 10⁶ × 5 KB = **25 GB per day**, about 9 TB per year, fine for a database plus object storage. Test data: 3,000 × 50 MB = **150 GB** in total, small enough that every worker can cache the hot problems on local disk.

**Result traffic.** During a contest, 50,000 people watching the scoreboard and their submissions is 50,000 open connections, which needs a dedicated push tier, not 50,000 clients polling every second.

The numbers say: the judging cost is compute, not storage; the peak is ten times the average and predictable; and the hard parts are isolation and timing, not data volume.

## API

```http
POST /v1/submissions
Authorization: Bearer <user token>
Idempotency-Key: 0b8f1c3e-5d1a-4a87-9f0e-2a4c7e9b1d55
{
  "problemId": "two-sum",
  "language": "cpp17",
  "code": "#include <bits/stdc++.h>\nint main(){...}",
  "mode": "submit",                  // "run" for examples or custom input
  "contestId": "weekly-412"          // optional
}

202 Accepted
{ "submissionId": "sub_01J7Y3KQ2M", "status": "queued", "position": 1830 }
```

```http
GET  /v1/submissions/{id}                → status, verdict, per-test summary, time, memory
GET  /v1/submissions/{id}/events         → Server-Sent Events: queued, compiling, running 12/50, final
GET  /v1/users/{id}/submissions?cursor=  → history
GET  /v1/contests/{id}/scoreboard?page=  → ranked rows, cached
POST /v1/problems/{id}/tests             → setter uploads a test archive (setter role only)
```

The submit call returns **202 Accepted** with a submission id immediately; judging is asynchronous. The idempotency key stops a double click or a retry after a timeout from creating two submissions, which matters in contests where each wrong submission costs a penalty. Results arrive by **Server-Sent Events** (SSE, a one-way HTTP stream from server to browser), with the plain `GET` as a fallback that clients can poll. The response never includes hidden test inputs or expected outputs, only which test number failed (and, on practice problems, perhaps the first failing input if the problem allows it).

## Data model

| Table or store | Key | Main fields | Notes |
|---|---|---|---|
| `problems` | problem_id | title, statement, time limit, memory limit, checker type, test set version, allowed languages | Rarely written |
| `test_sets` | (problem_id, version) | object storage path, hash, test count, group definitions | Immutable; a fix creates a new version |
| `submissions` | submission_id | user_id, problem_id, contest_id, language, code path or inline code, status, verdict, score, time_ms, memory_kb, test set version, created_at | Indexed by (user_id, created_at) and (contest_id, created_at) |
| `submission_tests` | (submission_id, test_no) | verdict, time_ms, memory_kb | Optional detail, often stored as one JSON blob |
| `languages` | language_id | compiler image digest, compile command, run command, time multiplier | Pinned versions |
| `contest_scores` | (contest_id, user_id) | per-problem best score, attempts, penalty | Feeds the scoreboard |
| Queue | per language and priority | submission_id, attempt, enqueued_at | Holds ids, not code |

Two choices matter. The submission records the **test set version** it was judged against, so a later fix to tests can trigger a precise **rejudge** of exactly the affected submissions. And the queue holds only ids; workers fetch code and tests by id, which keeps messages small and makes the queue easy to replay.

## High-level design

```mermaid title="Online judge: API, queue, language workers in sandboxes, results and push"
flowchart LR
  U["Browser"] --> API["Submission API"]
  API --> DB[("Submissions DB")]
  API --> OS[("Object storage: code, tests")]
  API --> Q["Queues per language and priority"]
  Q --> WC["C++ workers"]
  Q --> WJ["Java workers"]
  Q --> WP["Python workers"]
  WC --> SB["Sandbox per run"]
  WJ --> SB
  WP --> SB
  OS --> WC
  WC --> RES["Result service"]
  WJ --> RES
  WP --> RES
  RES --> DB
  RES --> PUSH["Push tier: SSE and WebSockets"]
  RES --> SC["Contest scorer and scoreboard cache"]
  PUSH --> U
```

Notice that the API never runs code; it only records and enqueues. Everything that executes user code sits behind the queue, in a separate network zone, inside a sandbox, so a flood of submissions slows verdicts but cannot take down the website.

### Why each component exists

- **Submission API** authenticates, applies per-user rate limits, validates size and language, stores the code, and enqueues an id. It answers in milliseconds regardless of judge load.
- **Queues per language and priority** decouple arrival rate from judging rate. Separate queues let each language's worker pool scale independently, and separate priorities let contest submissions overtake practice ones.
- **Language workers** are machines (or containers) with one language's toolchain preinstalled. Each worker pulls a submission, compiles it once, runs it against every test in a fresh sandbox, and reports.
- **Sandbox** is the isolation boundary around each compile and each run.
- **Object storage and local caches** hold test data; workers cache test sets by version and verify hashes.
- **Result service** writes verdicts idempotently, updates contest scores, and publishes events.
- **Push tier** holds browser connections and forwards progress and verdicts.
- **Scorer and scoreboard cache** turn verdicts into rankings that 50,000 people can refresh without hitting the database.

## Secure Sandboxing & Resource Isolation {#d10-judge-sandbox}

A **sandbox** is an environment that runs a program while restricting what it can see and do: which files it can read, how much CPU and memory it can use, whether it can create processes or open sockets, and which operating system calls it may make. An online judge runs millions of programs written by strangers, so the sandbox is its most important security boundary. It is also a **measurement instrument**: the time and memory it reports decide verdicts, so it must be accurate as well as strict.

### What an attacker tries

Thinking like an attacker ([[d7-threat-modeling]]) gives the list of things to stop:

| Attack | Example | Defence |
|---|---|---|
| Read hidden tests or other users' code | Open `/judge/tests/two-sum/7.out` | Private filesystem view containing only the program and its input |
| Exfiltrate data | Open a socket and send tests to a server | No network: an empty network namespace |
| Exhaust resources | Allocate 64 GB, `while(true) fork()`, write a 100 GB file | Memory, process count, output size and disk limits |
| Burn CPU forever | Infinite loop, or `sleep` to hold a slot | CPU time limit and wall-clock limit, then kill |
| Escape to the host | Exploit a kernel bug through an unusual system call | Restrict system calls; run as an unprivileged user; optionally a stronger boundary (gVisor, microVM) |
| Interfere with timing of others | Spin threads to slow neighbours | Dedicated CPU cores per run, process and thread limits |
| Attack the compiler | Huge templates, `#include </dev/random>` | Sandbox the compile step too, with its own limits |

### Layers of isolation on Linux

Most judges run on Linux and combine several kernel features. Each covers something the others do not, so judges use all of them together (defence in depth).

**Namespaces** give a process its own view of a system resource. A new **mount** namespace with a minimal root filesystem means the program sees only its own working directory, the language runtime and its input, not the host's files. A **PID** namespace means it sees only its own processes and cannot signal anything else. A **network** namespace with no interfaces except loopback means there is nowhere to connect to. **User** namespaces let the sandbox run as root inside while being an unprivileged user outside. **IPC** and **UTS** namespaces isolate shared memory and hostname.

**Control groups (cgroups)** limit and measure resources. With cgroup v2, `memory.max` caps memory (the kernel's out-of-memory killer kills the process when it exceeds it, which the judge reports as Memory Limit Exceeded), `pids.max` caps the number of processes and threads (stopping fork bombs), and `cpu.max` or CPU pinning (`cpuset`) control which cores and how much CPU time it gets. cgroups also report exact CPU time and peak memory, which become the reported runtime and memory.

**Resource limits** (`setrlimit`) add per-process caps: `RLIMIT_FSIZE` limits the size of files the program can write, which stops output floods; `RLIMIT_STACK` sets stack size (many judges raise it so deep recursion works); `RLIMIT_CORE` set to zero prevents core dumps.

**seccomp-bpf** filters system calls. The sandbox installs a filter allowing the small set a normal program needs (read, write, memory mapping, exit, clock queries) and kills the process on anything else (for example `socket`, `ptrace`, `mount`). The kernel's system-call interface is where most container escapes start, so shrinking it matters.

**An unprivileged user** with no capabilities, `no_new_privs` set, and a read-only root filesystem complete the picture.

Open-source tools package these: **isolate** (used by contest systems such as CMS for olympiads and by the open-source Judge0), **nsjail** (from Google), and container runtimes with seccomp profiles. For a stronger boundary, **gVisor** runs a user-space kernel that intercepts system calls so the host kernel sees far fewer, and **Firecracker** microVMs (used by AWS Lambda) give each run its own lightweight virtual machine, booting in a fraction of a second.

A sandbox policy, as a configuration fragment (not run here, because it needs Linux with root or user namespaces and a sandbox tool installed):

```bash title="sandbox-policy.sh (unrun fragment; tool flags vary by version)"
# One run of a compiled C++ program in an isolate box with cgroup limits.
# Limits: 256 MB memory (cgroup), 2 s CPU, 6 s wall, a single process,
# at most 64 MB of output. meta.txt reports time, peak memory, exit status
# and why the run was killed. The host's test directory is never mounted.
isolate --box-id=17 --cg \
  --cg-mem=262144 \
  --time=2 --wall-time=6 \
  --processes=1 \
  --fsize=65536 \
  --stdin=input.txt --stdout=output.txt --stderr=error.txt \
  --meta=meta.txt \
  --run -- ./solution
```

### Time limits that are fair

A time limit sounds simple, but it hides choices:

- **CPU time versus wall time.** CPU time (time spent executing on a core) is the fair measure of an algorithm, and it is what most judges compare against the limit. A wall-clock limit (real elapsed time), usually two to three times the CPU limit, catches programs that `sleep` or block on input forever without using CPU.
- **Noise.** Two runs of the same program differ because of cache contention, frequency scaling and other workloads on the machine. Judges reduce noise by pinning each run to its own physical core, disabling turbo boost and hyperthread siblings where they can, and not running workers at 100% utilisation. Some rerun a submission that lands within a few percent of the limit and take the minimum.
- **Language fairness.** The same algorithm is slower in Python than in C++. Judges either publish one limit and accept that some problems are harder in some languages, or apply per-language multipliers. Java's startup time (the JVM takes a noticeable fraction of a second) is often excluded or compensated.
- **Multi-threaded programs.** If threads are allowed, CPU time summed across threads can exceed wall time; most judges forbid extra threads to keep measurement simple.

### Fresh sandbox per run

Each test run gets a **fresh** sandbox (or a sandbox reset to a clean state), so a program cannot leave a file behind in test 3 that helps it in test 4, and one submission cannot leave anything for the next. Creating a namespace-and-cgroup sandbox takes milliseconds, so this is affordable. MicroVMs are heavier, so judges using them keep a pool of pre-booted VMs and discard each after one submission.

### Sandbox options compared

| Option | Isolation strength | Start-up cost | Timing accuracy | Complexity | Choose this when |
|---|---|---|---|---|---|
| Plain process with `setrlimit` only | Weak: shares filesystem, network, kernel surface | Lowest | Good | Low | Never for untrusted code |
| Namespaces + cgroups + seccomp (isolate, nsjail) | Strong for most threats; shares host kernel | Milliseconds | Very good | Moderate | Most judges; the standard choice |
| Docker container per run with a seccomp profile | Similar to above if configured carefully; default profiles allow more | Hundreds of milliseconds | Good | Moderate; easy to misconfigure | Teams already running containers, with hardened profiles |
| gVisor | Stronger: host kernel sees few system calls | Low to moderate | System calls slower, timing skewed for I/O-heavy code | Moderate | Higher-risk workloads, multi-tenant clouds |
| Firecracker or other microVMs | Strongest: separate guest kernel | ~100 ms-scale with pools | Good, some virtualisation overhead | High | Arbitrary programs with network or many languages, or strict tenant separation |

## Submission Queue & Language Workers {#d10-judge-queue-workers}

The **submission queue** is the buffer between users pressing Submit and machines able to judge. **Language workers** are the machines that take submissions off the queue and judge them; each pool has one language's compilers and runtimes installed. Together they turn an unpredictable, bursty stream of submissions into a steady flow of work, and they decide who is judged first when there is not enough capacity for everyone at once.

### Why a queue

Without a queue, the API would have to find a free worker for every request at the moment it arrives. During a contest start, 555 submissions per second at 4 CPU-seconds each need over 2,000 busy cores; if only 1,500 are ready, a synchronous design would start rejecting or timing out requests. With a queue, every submission is accepted and stored at once, the queue grows, and workers drain it as fast as they can. Users see "queued, position 1,830" instead of an error. This is load levelling, the main reason queues exist ([[d5-load-buffering]]).

### Why one pool per language

Each language needs a different toolchain: a C++ worker needs a specific GCC or Clang version, a Java worker a specific JDK, a Python worker a specific interpreter plus allowed libraries. Putting all toolchains on every worker would work, but separate pools have advantages. Images are smaller and start faster. Each pool scales to its own demand (C++ dominates competitive programming; Python dominates beginner platforms). A broken toolchain update affects one language, not all. And timing calibration is per language anyway.

Workers are typically containers or virtual machines whose image pins the exact compiler version and flags, for example "GCC 13 with `-O2 -std=c++17`". The problem page shows this, because a contestant's solution may depend on it.

### Pulling, leasing and acknowledging

Workers **pull** work: each asks the queue for the next message when it has a free slot. Pulling naturally balances load (a busy worker does not ask) and needs no central scheduler to know each worker's state.

A pulled message is **leased**, not deleted: it becomes invisible to other workers for a lease period (a visibility timeout). When the worker finishes and the result is stored, it **acknowledges** the message, which deletes it. If the worker crashes, its machine is reclaimed, or it hangs, the lease expires and the message becomes visible again for another worker. This gives **at-least-once** processing: every submission is judged, but some may be judged twice ([[d5-ack-visibility-dlq]]).

Judging twice is harmless only if writing the result is **idempotent**: the result is stored keyed by submission id, and a second write for an already-final submission is ignored (or compared, as a consistency check). Counting a contest penalty twice for one submission would be a real bug, so the scorer also deduplicates by submission id ([[d4-idempotency]]).

Some submissions crash workers repeatedly, for example by triggering a toolchain bug or exhausting the host in a way the sandbox does not catch. Retrying forever would burn a worker every time. After a fixed number of attempts the message goes to a **dead-letter queue** (DLQ), the submission gets a "System Error" verdict, and an engineer investigates.

### Hands-on: leases, retries and a dead-letter queue

This deterministic simulation uses a virtual clock in 10-second ticks, a 30-second lease and at most three attempts. `s3` loses its host once and succeeds on retry; `s4` crashes its worker every time.

```js title="judge-queue.js"
// Submission queue with per-language pools, leases, retries and a dead-letter queue.
// Virtual clock in seconds; deterministic.
const LEASE = 30, MAX_ATTEMPTS = 3;
const queues = { cpp: [], python: [] };
const dlq = [], results = new Map(), log = [];
let t = 0;

function enqueue(sub) { queues[sub.lang].push({ ...sub, attempts: 0, visibleAt: 0 }); }

// A worker takes the first visible message and hides it until the lease expires.
function lease(lang) {
  const q = queues[lang];
  const m = q.find(x => x.visibleAt <= t);
  if (!m) return null;
  m.attempts += 1; m.visibleAt = t + LEASE;
  return m;
}
function ack(m) { queues[m.lang].splice(queues[m.lang].indexOf(m), 1); }

function work(worker, lang) {
  const m = lease(lang);
  if (!m) return;
  if (m.attempts > MAX_ATTEMPTS) {          // poison: give up and park it
    ack(m); dlq.push(m.id);
    log.push(`t=${t} ${m.id} -> DLQ after ${m.attempts - 1} attempts`);
    return;
  }
  if (m.crashesWorker) {                     // worker dies; no ack, lease expires
    log.push(`t=${t} ${worker} crashed on ${m.id} (attempt ${m.attempts})`);
    return;
  }
  if (m.flakyOnce && m.attempts === 1) {
    log.push(`t=${t} ${worker} lost host on ${m.id} (attempt ${m.attempts})`);
    return;
  }
  // Idempotent write: keyed by submission id, so a duplicate run cannot double-count.
  if (!results.has(m.id)) results.set(m.id, `${m.verdict} by ${worker}`);
  ack(m);
  log.push(`t=${t} ${worker} judged ${m.id}: ${m.verdict}`);
}

enqueue({ id: 's1', lang: 'cpp', verdict: 'AC' });
enqueue({ id: 's2', lang: 'python', verdict: 'WA' });
enqueue({ id: 's3', lang: 'cpp', verdict: 'TLE', flakyOnce: true });
enqueue({ id: 's4', lang: 'cpp', verdict: '?', crashesWorker: true });
enqueue({ id: 's5', lang: 'python', verdict: 'AC' });

for (t = 0; t <= 130; t += 10) {
  work('cpp-1', 'cpp'); work('cpp-2', 'cpp'); work('py-1', 'python');
}
log.forEach(l => console.log(l));
console.log('results:', [...results].map(([k, v]) => `${k}=${v}`).join(', '));
console.log('dlq:', dlq.join(', '));
```

```output
t=0 cpp-1 judged s1: AC
t=0 cpp-2 lost host on s3 (attempt 1)
t=0 py-1 judged s2: WA
t=10 cpp-1 crashed on s4 (attempt 1)
t=10 py-1 judged s5: AC
t=30 cpp-1 judged s3: TLE
t=40 cpp-1 crashed on s4 (attempt 2)
t=70 cpp-1 crashed on s4 (attempt 3)
t=100 s4 -> DLQ after 3 attempts
results: s1=AC by cpp-1, s2=WA by py-1, s5=AC by py-1, s3=TLE by cpp-1
dlq: s4
```

Follow `s3`: its first attempt at t=0 loses the host, so no acknowledgement is sent. Its lease runs until t=30, when it becomes visible again and another attempt judges it. Follow `s4`: each attempt crashes, each lease expires 30 seconds later, and the fourth lease finds it has used its three attempts, so it moves to the DLQ. The Python pool is unaffected by the C++ pool's trouble, which is one benefit of separate pools. (In the simulation a "crashed" worker name keeps working; in reality the crashed process is replaced by a fresh one.)

The lease length is a trade-off. Too short and a slow but healthy judging run (a heavy problem with 100 tests) is handed to a second worker while the first is still working, doubling cost. Too long and a crashed submission waits minutes before retry. Workers can **extend the lease** with a heartbeat while they are still making progress, which allows a short default lease without false retries ([[d6-heartbeats-leases]]).

### Priorities and fairness

Not all work is equal. A sensible ordering, highest first:

1. **Contest submissions** during a live contest.
2. **Practice submissions** ("submit" on the problem page).
3. **Run on examples or custom input**, which users expect to be fast, but which matter less.
4. **Rejudges** and background jobs, which can wait for quiet periods.

Implement this with separate queues per priority, and workers that check higher-priority queues first. Strict priority can starve lower classes forever during a long contest, so give each class a guaranteed share (for example, workers take from the practice queue at least one time in five) or reserve a small pool for practice.

Within a class, one user must not crowd out others: a script submitting 1,000 times would push everyone back. **Per-user rate limits** at the API (for example 10 submissions per minute) and per-user caps on queued items keep the queue fair ([[d7-priority-fairness]]).

### Scaling the workers

Queue depth and age of the oldest message are the scaling signals: if the oldest contest submission has waited more than 20 seconds, add workers. Because new cloud machines take a minute or more to boot and warm their caches, a judge **pre-scales** before known contests, using registrations to estimate the peak, and keeps a warm buffer during the contest. After the contest, it scales down gradually so that late submissions and rejudges still have capacity.

Warm-up matters for workers: a new worker downloads the language image and the hot test sets, and for Java may keep a warm JVM for the judge harness (never for the user's program, which always starts fresh).

### Worker designs compared

| Design | Latency | Fairness | Cost | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| One shared pool, all languages | Good when load is even | Simple FIFO | Largest images, slow start | A toolchain bug affects all | Small judges with few languages |
| Pool per language, pull with leases | Good; each pool scales independently | Per-pool priorities | Efficient | Crash isolated to one pool; retries via lease expiry | Most judges |
| Push scheduler assigning jobs to workers | Can optimise placement (cached tests) | Central control | Scheduler is extra component and SPOF | Scheduler must track worker health | Very large fleets needing smart placement |
| Serverless function per submission | Cold starts add latency | Platform-managed | Pay per use, no idle cost | Platform handles retries | Low-volume or spiky platforms without contests, if timing noise is acceptable |

## Test Storage, Scoring & Result Streaming {#d10-judge-tests-results}

This concept covers what happens around the sandboxed run: where the hidden **test cases** live and how workers get them, how a run's output becomes a **verdict** and a **score**, and how that result is **streamed** back to the user and to contest scoreboards in real time. It is the part of the judge that users actually see, and the part where small mistakes (a trailing space, a lost update) cause the most complaints.

### Storing tests

A **test case** is an input file and the expected output (or, for problems with many correct answers, just the input plus a **checker** program). A problem's test set can range from a few kilobytes to hundreds of megabytes.

Test sets are stored in [[d5-object-storage]] as immutable, versioned archives with a content hash. Fixing a wrong test creates version 2; version 1 is never edited. Each submission records the version it was judged against. This gives three guarantees: two workers judging the same submission see identical tests; a test fix can be followed by an exact **rejudge** query ("all accepted or failed submissions on version 1 of this problem"); and a corrupted download is detected by hash.

Workers keep a **local cache** of test sets on fast disk, keyed by (problem, version). The hot set is small (a contest has a handful of problems, and practice traffic concentrates on popular problems), so hit rates are high. Before a contest, workers can prefetch its test sets. On a cache miss, the worker downloads from object storage, checks the hash, and unpacks into a read-only directory.

The sandbox never sees the test directory. The worker copies (or binds read-only) **one** input file into the sandbox as standard input, captures standard output into a file outside the sandbox, and compares it outside the sandbox. The program never has a path to the expected outputs.

### From output to verdict

For each test, the worker gets from the sandbox: exit code, the signal if killed, CPU time, wall time, peak memory and the output file. A verdict follows from a fixed order of checks:

1. Killed for exceeding memory → **Memory Limit Exceeded (MLE)**.
2. CPU time over the limit, or wall time over its larger limit → **Time Limit Exceeded (TLE)**.
3. Non-zero exit code or killed by another signal (segmentation fault, uncaught exception) → **Runtime Error (RE)**.
4. Output does not match → **Wrong Answer (WA)**.
5. Otherwise → **Accepted (AC)**.

Compilation failure is detected before any test runs and reported as **Compilation Error (CE)** with the compiler's messages (trimmed, and scrubbed of host paths). Order matters: a program killed for memory might also have produced partial output, but reporting WA would mislead the user.

**Checking output.** Exact byte comparison is too strict: users print an extra space or a missing final newline. The usual default is **token comparison**: split both outputs on whitespace and compare the tokens. Problems with real numbers need a tolerance (absolute or relative error at most 10⁻⁶, say). Problems where many answers are correct ("print any shortest path") need a **special checker**: a program written by the setter that reads the input, the expected answer and the contestant's output and decides. Checkers are trusted code, but they read untrusted output, so they must handle garbage input robustly and are themselves run with limits. **Interactive problems**, where the contestant's program talks to a judge program over pipes, run both in sandboxes connected by pipes.

### Stop at the first failure, or run everything?

Two styles exist:

- **Stop at first failure** (common in ICPC-style contests and many practice sites): the verdict is the first failing test's verdict. It saves machine time, which matters at contest peaks: a wrong answer on test 2 of 50 costs 2 runs, not 50.
- **Run all tests with partial scoring** (olympiad style, IOI): tests are grouped into **subtasks** (for example "n ≤ 1,000" worth 30 points and "n ≤ 10⁶" worth 70). A subtask scores only if every test in it passes. Within a subtask, the judge can stop at the first failure, but it must still run other subtasks.

### Hands-on: verdicts and subtask scores

This simulation feeds sandbox reports into the verdict rules, compares outputs with a token checker and a floating-point checker, and computes subtask scores.

```js title="score.js"
// Turning raw test runs into a verdict and a score.
// Each run: what the sandbox reported plus the program's output.
const tests = [
  { id: 1, group: 'small', expected: '3\n',     limitMs: 1000 },
  { id: 2, group: 'small', expected: '10 20\n', limitMs: 1000 },
  { id: 3, group: 'large', expected: '0.3333333\n', limitMs: 2000, checker: 'float' },
  { id: 4, group: 'large', expected: '42\n',    limitMs: 2000 },
];
const groupPoints = { small: 30, large: 70 };

// Default checker: compare tokens, so trailing spaces and final newlines don't matter.
const tokens = s => s.trim().split(/\s+/);
const checkers = {
  exact: (exp, out) => tokens(exp).join(' ') === tokens(out).join(' '),
  float: (exp, out) => Math.abs(Number(exp) - Number(out)) <= 1e-6,
};

function verdictFor(test, run) {
  if (run.signal === 'SIGKILL' && run.memKb >= run.memLimitKb) return 'MLE';
  if (run.cpuMs > test.limitMs || run.wallMs > 3 * test.limitMs) return 'TLE';
  if (run.exitCode !== 0) return 'RE';
  const ok = checkers[test.checker || 'exact'](test.expected, run.stdout);
  return ok ? 'AC' : 'WA';
}

function judge(name, runs, mode) {
  const verdicts = [];
  for (const test of tests) {
    const v = verdictFor(test, runs[test.id]);
    verdicts.push({ test, v });
    if (mode === 'stop-at-first' && v !== 'AC') break;   // ICPC style saves machine time
  }
  let score = 0;
  for (const [group, pts] of Object.entries(groupPoints)) {
    const inGroup = verdicts.filter(x => x.test.group === group);
    const all = tests.filter(x => x.group === group).length;
    // A group scores only if every test in it ran and passed.
    if (inGroup.length === all && inGroup.every(x => x.v === 'AC')) score += pts;
  }
  const first = verdicts.find(x => x.v !== 'AC');
  console.log(`${name} [${mode}]: ` + verdicts.map(x => `#${x.test.id}:${x.v}`).join(' ') +
    ` => ${first ? first.v + ' on test ' + first.test.id : 'AC'}, score ${score}`);
}

const ok = (stdout, cpuMs = 50) =>
  ({ exitCode: 0, stdout, cpuMs, wallMs: cpuMs + 5, memKb: 9000, memLimitKb: 262144 });
const runsA = { 1: ok('3'), 2: ok('10  20 \n'), 3: ok('0.33333334\n'), 4: ok('42\n') };
const runsB = { 1: ok('3\n'), 2: ok('10 20\n'), 3: ok('0.3333333\n', 2500), 4: ok('41\n') };
const runsC = { ...runsA, 4: { exitCode: 137, signal: 'SIGKILL', stdout: '', cpuMs: 300,
  wallMs: 310, memKb: 262144, memLimitKb: 262144 } };

judge('A', runsA, 'run-all');
judge('B', runsB, 'run-all');
judge('B', runsB, 'stop-at-first');
judge('C', runsC, 'run-all');
```

```output
A [run-all]: #1:AC #2:AC #3:AC #4:AC => AC, score 100
B [run-all]: #1:AC #2:AC #3:TLE #4:WA => TLE on test 3, score 30
B [stop-at-first]: #1:AC #2:AC #3:TLE => TLE on test 3, score 30
C [run-all]: #1:AC #2:AC #3:AC #4:MLE => MLE on test 4, score 30
```

Submission A printed `3` with no newline and `10  20 ` with extra spaces, and still passes because the checker compares tokens; its `0.33333334` is within 10⁻⁶ of the expected value. Submission B is correct on test 3 but takes 2,500 ms against a 2,000 ms limit, so it gets TLE, and it also gets test 4 wrong. In "run-all" mode both failures are known; in "stop-at-first" mode the judge never runs test 4, saving time, and the verdict and score are the same. Submission C was killed at its memory limit (exit code 137 is 128 + 9, the SIGKILL signal number), so its verdict is MLE rather than RE. Both B and C keep the 30 points of the small subtask.

### Contest scoring

Contest rules turn per-submission verdicts into rankings. In ICPC style, each solved problem counts once, ranked by number solved, then by total **penalty time**: minutes from contest start to each accepted submission, plus a fixed penalty (often 20 minutes) for each rejected attempt before acceptance. Compilation errors usually do not count as attempts. In olympiad style, the score is the sum over problems of the best (or, under some rules, the sum of best per subtask) score.

The scorer consumes verdict events, updates `contest_scores` per (contest, user) idempotently by submission id, and recomputes the user's rank. With 50,000 contestants, the scoreboard is a sorted set keyed by (solved, penalty) in an in-memory store ([[d10-leaderboard]] covers sorted sets in depth), and the rendered pages are cached for a few seconds. Many contests **freeze** the public scoreboard in the final hour: verdicts are still shown to their authors, but the public ranking stops updating until the end, which also cuts load at the busiest moment.

### Streaming results

A user who presses Submit wants to see "Queued → Compiling → Running test 7 of 50 → Accepted". The options:

| Option | Latency | Server cost | Complexity | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| Short polling every 1-2 s | Up to the poll interval | High request rate: 50,000 users × 1/s = 50,000 req/s | Lowest | Stateless, trivially resilient | Small sites, or as a fallback |
| Long polling ([[d6-polling-long-polling]]) | Near real time | One held request per user | Low | Reconnect on timeout | When SSE is blocked by proxies |
| Server-Sent Events ([[d6-sse]]) | Real time | One open connection per user, one-way | Moderate | Browser reconnects automatically with `Last-Event-ID` | Status updates and scoreboard pushes; the natural fit |
| WebSockets ([[d6-websockets]]) | Real time | One open connection per user, two-way | Higher | Application handles reconnect and resume | When the page also needs two-way messages (collaborative editing, chat) |

Result events flow from workers to the result service, which writes the database first and then publishes to a pub/sub channel keyed by submission id (and by contest id for scoreboards). Push servers subscribe and forward to connected browsers. Writing the database first means that if the push is lost, the client's fallback `GET` still finds the true final state: **the push is a hint, the database is the truth**. Progress messages ("running test 7") can be dropped freely; the final verdict cannot, so the client always confirms it with a `GET` if the stream drops.

## Scaling and bottlenecks

- **Compute** dominates. Pre-scale workers for contests; scale on queue age, not CPU, because CPU is always high on a busy judge.
- **Hot problems.** The first minutes of a contest send everyone to problem A. Test caches make this a non-issue for storage; compute is shared across problems anyway.
- **Expensive submissions.** One submission with 100 tests at 2 s each costs 200 CPU-seconds. Stop-at-first-failure for practice, early exit on the first TLE in a subtask, and running tests of one submission in parallel on several cores (when timing isolation allows) keep latency acceptable.
- **The submissions table** gets 5 million rows per day; partition by time and keep old code in object storage.
- **Scoreboard reads**: cache rendered pages for a few seconds, push deltas over SSE, freeze near the end.
- **Push connections**: 50,000 connections is modest for a few push servers; scale horizontally behind a load balancer that supports long-lived connections ([[d6-websocket-scaling]]).

## Failure walkthroughs

### A worker dies mid-judging

The worker stops sending lease heartbeats. After the lease expires, the submission becomes visible again and another worker judges it from scratch. If the first worker had already written a final result (and died before acknowledging), the second write is ignored because results are keyed by submission id. The user sees a delay, not an error.

### The queue service is unavailable

The API cannot enqueue. Because the submission row was written first with status `received`, nothing is lost: an outbox relay ([[d4-outbox-cdc]]) or a sweeper re-enqueues submissions that have stayed `received` for too long once the queue recovers. Users see "queued" longer than usual.

### A bad toolchain image is deployed

Every C++ submission suddenly gets Compilation Error. Monitoring of verdict distribution per language (CE rate jumping from 5% to 100%) catches it within minutes; the deployment is rolled back, and affected submissions are rejudged by querying submissions with that language and image digest in the time window. Rolling out new images to a small slice of workers first (a canary) and comparing verdict rates catches this before full rollout.

### A test case is wrong

Contestants report that a correct solution gets WA. The setter fixes the test, creating test set version 2. A rejudge job enqueues every submission for that problem judged on version 1 at low priority (or high priority during a live contest), and the scorer recomputes standings. Because verdicts are keyed and versioned, the rejudge is exact and repeatable.

### Someone escapes the sandbox

Defence in depth limits the damage: the worker runs in its own network zone with no route to the database or other internal services, holds no credentials except a narrow token for fetching tests and posting results, and is a disposable machine. Response: take the pool out of service, replace hosts from clean images, patch the kernel or sandbox, review which test sets were on that host's cache (they may have leaked; regenerate tests for future contests), and audit results posted by that host.

### Contest start overwhelms capacity

Queue age grows past the target. The system keeps accepting submissions (queueing is preferred to rejecting), shifts workers from practice to contest priority, sheds the lowest class ("run on examples" for non-contestants) with a clear message, and adds capacity. Contest organisers can extend the contest if judging delay exceeded a threshold; the judge's metrics make that decision evidence-based.

## Trade-offs and alternatives

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Isolation | Namespaces + cgroups + seccomp | MicroVM per submission | Standard compiled and interpreted languages, timing accuracy matters | Arbitrary programs, networked tasks, stricter tenant separation |
| Test execution | Stop at first failure | Run all with partial score | ICPC style, saving compute | Olympiad style, learning feedback |
| Worker model | Pull with leases | Central push scheduler | Simple, robust, auto-balancing | Placement matters (cache locality, GPUs) |
| Result delivery | SSE with GET fallback | Polling only | Real-time UI, contests | Tiny site, simplicity first |
| Overload | Queue and delay | Reject with 429 | Submissions are valuable (contests) | Free "run" requests from abusive clients |
| Time measure | CPU time with wall-time backstop | Wall time only | Fairness under noisy neighbours | Never alone; sleeping programs would pass |

## In real systems

Open-source judges show the standard shape. Judge0 runs code through the isolate sandbox, with a queue and workers behind an HTTP API. Olympiad contest systems such as CMS also use isolate and score subtasks. Codeforces and AtCoder run large fleets of judging machines and publish exact compiler versions and flags per language, and Codeforces has, at times, extended or made a round unrated after a judging queue fell far behind, which shows why queue age is the key metric. Cloud platforms that run untrusted code at scale use stronger boundaries: AWS Lambda uses Firecracker microVMs, and Google uses gVisor for some sandboxed services. Plagiarism detection (comparing token streams or syntax trees across submissions) usually runs offline after contests, out of the judging path.

## Common mistakes

- **Running user code in the API process or in a plain container with default settings.** Default container profiles do not set memory, process or network limits for you. Use a dedicated sandbox with explicit limits and no network.
- **Mounting the test directory into the sandbox.** Even read-only, it lets a program read expected outputs. Pass one input at a time; compare outside.
- **Wall time only.** A sleeping program passes a CPU check but blocks a worker; a CPU-only check misses `sleep`. Use CPU time for the verdict and a wall-time backstop.
- **Byte-exact output comparison.** Trailing whitespace causes false WA verdicts. Compare tokens by default; use tolerances and checkers where needed.
- **Non-idempotent results.** At-least-once delivery means duplicates; keying results and penalties by submission id prevents double counting.
- **Editing tests in place.** Without versions, rejudges and disputes become guesswork. Make test sets immutable and versioned.
- **Scaling on CPU utilisation.** A judge is always CPU-busy; scale on queue age and depth, and pre-scale for contests.
- **Running workers at full utilisation.** Noisy neighbours make timing unstable and cause flaky TLEs. Pin cores and keep headroom.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Practice and contests or only practice; languages; limits; partial scoring; scale and contest size; result latency |
| 5-10 min | Requirements and estimates | 5 M executions/day ≈ 58/s; contest 600 k in 90 min ≈ 111/s, 555/s bursts; 4 CPU-s each → about 2,200 busy cores at peak; tests 150 GB total, cacheable |
| 10-15 min | API and data model | Async submit with 202 and idempotency key; SSE events; submissions with test set version; immutable test sets |
| 15-22 min | High-level design | API → DB and object storage → priority queues per language → workers → sandbox per run → result service → push and scoreboard |
| 22-35 min | Deep dives | Sandbox layers and time measurement; leases, retries, DLQ, idempotent results, priority and fairness, pre-scaling; verdict order, checkers, subtasks, streaming with DB as truth |
| 35-42 min | Failures and scale | Worker crash, queue outage, bad image, wrong tests and rejudge, sandbox escape, contest overload |
| 42-45 min | Wrap up | Metrics: queue age by priority, verdict distribution by language, timing variance on reference solutions, sandbox kill reasons |

### Questions and follow-ups

- **"How do you stop code from reading the tests?"** Mount namespace with a minimal root; tests never mounted; one input piped in; comparison outside.
- **"How do you stop a fork bomb or a memory hog?"** cgroup `pids.max` and `memory.max`, `RLIMIT_FSIZE` for output, CPU and wall limits, then kill.
- **"Why not just use Docker?"** You can, if you add explicit limits, no network, a tight seccomp profile and an unprivileged user; plain defaults are not enough, and start-up is slower than a purpose-built sandbox.
- **"What if the same submission is judged twice?"** At-least-once queues allow it; results and penalties keyed by submission id make it harmless.
- **"How do you keep timing fair?"** CPU time, pinned cores, headroom, reruns near the limit, published per-language versions and multipliers.
- **"A contest starts in 10 minutes. What do you do?"** Pre-scale from registrations, prefetch test sets, raise contest priority, prepare to shed "run" traffic, watch queue age.

**Strong signals:** treating code as hostile and naming specific isolation layers, async submission with a queue, idempotent results, versioned tests, the CPU versus wall-time distinction. **Mistakes that cost candidates:** running code synchronously in the web tier, ignoring network isolation, and scaling plans that react only after the contest has started.

## Tests

```quiz
Q: A submission calls `sleep(100)` and never uses CPU. The judge enforces only a 2-second CPU-time limit. What happens?
- [ ] It gets Time Limit Exceeded after 2 seconds
- [x] It is never stopped by the CPU limit and holds a worker slot until something else kills it; a wall-clock limit is needed too
- [ ] The kernel kills it for being idle
- [ ] It gets Runtime Error
> Sleeping uses almost no CPU time, so a CPU-time limit never triggers. A wall-clock limit (often two or three times the CPU limit) catches it and reports TLE. The kernel does not kill idle processes, and the program has not crashed, so Runtime Error would be wrong.
```

```quiz
Q: Workers pull submissions with a 30-second lease. A heavy submission legitimately takes 50 seconds to judge. What goes wrong, and what is the best fix?
- [ ] Nothing; leases only matter when workers crash
- [ ] The submission is lost after 30 seconds
- [x] The lease expires mid-run and a second worker starts judging the same submission; the worker should extend its lease with heartbeats while it makes progress
- [ ] The queue deletes it and sends it to the dead-letter queue
> When the lease expires the message becomes visible and another worker takes it, doubling the cost (and, without idempotent writes, risking duplicate results). Heartbeat extensions keep a short default lease for fast crash recovery while protecting long runs. Nothing is lost or deleted on expiry; the dead-letter queue is reached only after repeated failed attempts.
```

```quiz
Q: Estimate contest compute. 30,000 contestants, 5 problems, 2 submissions per problem on average, over 2 hours; bursts are 4x the average; each submission costs 3 CPU-seconds. How many cores are busy at the burst peak?
- [ ] About 150
- [x] About 500
- [ ] About 2,000
- [ ] About 42
> 30,000 × 5 × 2 = 300,000 submissions in 7,200 s ≈ 41.7 per second. Bursts of 4x ≈ 167 per second. × 3 CPU-seconds ≈ 500 cores busy. 42 is the average submission rate, 150 forgets the burst factor (or the CPU cost), and 2,000 multiplies the burst in twice.
```

```quiz
Q: A setter finds that test 14 of a problem had a wrong expected output during a live contest. Which design makes the fix safe and exact?
- [ ] Edit test 14 in place on all workers; future submissions will be correct
- [x] Publish a new immutable test set version, then rejudge every submission recorded against the old version and recompute scores idempotently
- [ ] Delete all submissions for the problem and ask contestants to resubmit
- [ ] Mark the problem as accepted for everyone
> Versioned, immutable test sets let the judge find exactly which submissions used the bad data and rejudge only them, and idempotent scoring means the rejudge can run more than once safely. Editing in place leaves earlier verdicts wrong and untraceable; deleting submissions destroys contest history and penalties; accepting everyone rewards wrong solutions.
```

```quiz
Q: Why does the result service write the verdict to the database before publishing it to the push channel?
- [ ] Because push channels cannot carry verdicts
- [ ] To make the push faster
- [x] So the database is the source of truth: if the push message is lost, the client's fallback GET still returns the final verdict
- [ ] Because SSE requires a database
> Push delivery is best effort; connections drop and pub/sub messages can be missed. Writing first means any client can recover the true state with a normal read. Publishing first could tell a user a verdict that then fails to persist. Push channels carry verdicts fine, ordering does not speed them up, and SSE has no database requirement.
```

## Practice

### Easy: pick the verdict

For each sandbox report, give the verdict (time limit 1 s, memory 256 MB): (a) exit 0, CPU 0.4 s, output correct except a missing final newline; (b) killed by SIGKILL at 256 MB; (c) exit code 1 after 0.1 s, stack trace on stderr; (d) exit 0, CPU 0.9 s, wall 5 s; (e) exit 0, CPU 1.3 s, output correct.

> [!HINT] Hint
> Apply the checks in order: memory, time (CPU, then wall backstop), exit status, output.

**Solution.** (a) **AC**: token comparison ignores the missing newline. (b) **MLE**: killed at the memory limit. (c) **RE**: non-zero exit (an uncaught exception). (d) Depends on the wall-time backstop: with a backstop of 3 s, **TLE**, because the program was likely blocked or sleeping; with a looser backstop it would be AC. Say which rule your judge uses. (e) **TLE**: CPU time is over 1 s, even though the output is right.

### Medium: design priorities without starvation

During a 2-hour contest, contest submissions arrive at 200 per second and practice submissions at 50 per second. Workers can judge 220 per second in total. With strict priority, what happens to practice submissions? Propose a scheme and compute what each class gets.

> [!HINT] Hint
> Strict priority gives the lower class only leftover capacity. Reserve a share instead, and see what that does to the contest queue.

**Solution.** With strict priority, contest work takes 200 per second and practice gets the remaining 20 per second, so the practice queue grows by 30 per second: after 2 hours it holds about 216,000 submissions and practice users wait hours. A reserved share, for example 85% contest and 15% practice, gives contest 187 per second and practice 33 per second. Now both queues grow (contest by 13 per second, practice by 17 per second), which shows that sharing alone cannot fix under-capacity: the real fix is to add capacity (another 30-40 per second, about 15-20% more workers) before the contest. The shares then become a fairness guarantee for bursts rather than a substitute for capacity. Also shed or rate-limit "run on examples" for non-contestants during the contest, and tell users the expected wait.

### Hard: interactive problems

Some problems are interactive: the contestant's program asks questions ("is the number greater than 500?") and a judge program answers, up to 30 questions. Design how to run these safely and fairly.

> [!HINT] Hint
> Two programs, one trusted and one not, must talk without either being able to cheat or hang the other. Think about pipes, limits on both sides, and who decides the verdict.

**Solution.**

1. **Processes.** Run the contestant program in the usual sandbox. Run the interactor (the setter's judge program) in its own sandbox with generous limits; it is trusted but should not be able to touch the host either.
2. **Wiring.** Connect them with two pipes: contestant stdout → interactor stdin, interactor stdout → contestant stdin. The worker creates the pipes before starting both, so neither has any other channel. The interactor also gets the hidden test input (the secret number) through a file only it can see.
3. **Time.** The contestant's CPU time is measured as usual. Wall time must have a backstop because each side can block waiting for the other; if the contestant forgets to flush its output, both wait forever. A deadlock ends at the wall limit, and the verdict is "Idleness Limit Exceeded" or TLE, depending on the judge's naming.
4. **Verdict.** The interactor decides correctness (too many questions, wrong final answer) and reports through its exit code or a result file. If the contestant crashes, RE takes precedence; if the interactor reports WA after the contestant exited normally, WA.
5. **Ordering of shutdown.** When one side exits, close the pipes so the other gets end-of-file rather than hanging; collect both exit statuses before deciding.
6. **Fairness.** Pipe overhead is included in time, so limits are set with the reference solution measured on the same setup, and the problem statement reminds contestants to flush output after each question.

## Quick revision {#quick-revision}

- An online judge runs untrusted code against hidden tests and returns a verdict; isolation and fair timing are the hard parts, and contests make load bursty.
- Estimates: 5 M executions/day ≈ 58/s; contest 600 k submissions in 90 min ≈ 111/s, about 555/s bursts; 4 CPU-s each → about 2,200 busy cores; pre-scale before contests.
- API: async submit returns 202 and an id; idempotency key; results via SSE with GET fallback.
- Sandbox: mount, PID, network, user namespaces; cgroups for memory, processes and CPU; rlimits for output size; seccomp allowlist; unprivileged user; fresh sandbox per run; stronger options gVisor and Firecracker.
- Timing: CPU time for the verdict, wall-time backstop, pinned cores, headroom, reruns near the limit, pinned toolchain versions.
- Queue: per-language pools, pull with leases, heartbeat extensions, at-least-once with idempotent results by submission id, DLQ after N attempts; priorities with guaranteed shares; per-user rate limits; scale on queue age.
- Tests: immutable versioned archives in object storage, hash-checked, cached on workers, never mounted in the sandbox; submissions record the version for exact rejudges.
- Verdict order: CE before tests; then MLE, TLE, RE, WA, AC. Token comparison, float tolerance, special checkers, interactive judges.
- Scoring: stop at first failure (ICPC) or subtasks (olympiad); penalties; scoreboard in a sorted set, cached, frozen near the end.
- Results: write the database first, then publish; push is a hint, the database is truth.

## Key takeaways {#key-takeaways}

- Treat every submission as an attack: combine namespaces, cgroups, resource limits, a system-call filter and an unprivileged user, and keep tests outside the sandbox.
- The sandbox is also a measuring instrument; CPU time with a wall-time backstop on quiet, pinned cores is what makes verdicts fair and repeatable.
- A queue in front of per-language worker pools turns contest bursts into waiting rather than errors; leases and idempotent results make crashes and duplicates harmless.
- Versioned, immutable test sets make rejudges exact, and a fixed verdict order with tolerant checkers avoids disputes.
- Stream progress over SSE but store the verdict first; the database, not the push channel, is the source of truth.
- Contest load is predictable, so capacity is planned ahead of time and judged by queue age.
