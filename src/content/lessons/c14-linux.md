---
summary: Every container and almost every server your Java service runs on is Linux. This lesson teaches the Linux model a backend engineer needs — processes, files and permissions, environment variables, signals and graceful shutdown, and a practical debugging toolkit — so you can explain and fix what happens when a deploy hangs, a volume says "Permission denied" or a pod is killed.
difficulty: intermediate
minutes: 70
objectives:
  - Explain what a process is, how fork and exec create one, and why PID 1 is special inside a container
  - Read and change Linux permissions (rwx, octal modes, ownership) and fix a bind-mount "Permission denied" without chmod 777
  - Explain how environment variables are inherited and use them to configure one image for many environments
  - Trace what happens on docker stop or a Kubernetes pod deletion and write a service that shuts down gracefully on SIGTERM
  - Debug a misbehaving host or container with ps, ss, df, journalctl, docker exec and exit codes
---

## Introduction

You build a Spring Boot service on your laptop and it works. Then it runs in a Docker container on a Linux host, or in a Kubernetes pod, and new kinds of failure appear: the deploy takes exactly 30 seconds to stop and drops requests in flight, the app cannot write to a mounted directory, a pod restarts with exit code `137`, the disk is "full" although `df` shows free space. None of these are Java bugs. They are Linux behaviour, and the only way to fix them quickly is to understand the operating system underneath.

**Linux** here means the kernel plus the usual user-space tools (a shell, `ps`, `ls`, a package manager). The kernel is the program that owns the hardware: it schedules CPU time, hands out memory, opens files and sockets, and decides who is allowed to do what. Everything else — your JVM, PostgreSQL, nginx, the shell — is a **process** asking the kernel for those things through system calls.

Two ideas carry most of this lesson. First, **a running program is a process**, with an identity (a process ID), an owner (a user ID), an environment, and open files; the kernel controls its lifecycle with **signals**. Second, **access is decided by users and permission bits**: before a process opens a file, the kernel compares the process's user and groups to the file's owner and mode. Containers do not change either idea. A container is an ordinary Linux process that the kernel shows a restricted view of the system — its own process list, its own filesystem, its own network — using **namespaces**, and limits with **cgroups** (control groups). That is why Linux knowledge transfers directly to Docker and Kubernetes ([[c14-containers]]).

## Before you start

- **Basic command-line use** — typing commands in a terminal and reading their output. No prior Linux administration is assumed.
- **Processes versus threads** — a JVM is one process with many threads. See [[c3-processes-vs-threads]] if the distinction is new.
- **Ports and sockets** — what it means for a server to listen on port 8080. See [[c4-ports-sockets]].
- **Spring configuration** — helpful for the environment-variable section; see [[c6-configuration-properties]].

## The intuition: an office building with a strict receptionist

Picture the kernel as the receptionist of an office building. Every worker (process) wears a badge with a number (PID) and a name of the person they work for (user). Every room (file or directory) has a sign on the door saying who owns it and what the owner, the owner's team (group), and everyone else may do inside: read, write, or enter. A worker who wants a room asks the receptionist, who checks the badge against the sign — nothing else matters, not how important the worker feels.

The receptionist can also pass notes to workers (signals). A polite note says "please finish up and leave" (`SIGTERM`); a worker can read it, tidy their desk and go. Another note is not a note at all: security escorts the worker out immediately (`SIGKILL`), with no chance to tidy anything.

A container is a set of workers given a private floor: they see only each other, their own rooms and their own phone lines. But the same receptionist serves every floor. The analogy stops working in one place: real "rooms" include devices, sockets and pipes, because on Linux **almost everything is exposed as a file**.

## The filesystem layout and the shell basics

Linux has a single directory tree rooted at `/`. A handful of locations matter to backend engineers:

| Path | What lives there | Why you care |
|---|---|---|
| `/etc` | System configuration (`/etc/passwd`, `/etc/hosts`, service configs) | Users, DNS overrides, nginx config |
| `/var/log` | Log files written by services | The first place to look on a VM; a full `/var/log` stops apps writing |
| `/var/lib` | Service state (`/var/lib/docker`, `/var/lib/postgresql`) | Where images and database files fill the disk |
| `/tmp` | Scratch space, often cleared on reboot | Shared by all users; protected by the sticky bit |
| `/proc` | Virtual files describing live processes and the kernel | `/proc/<pid>/environ`, `/proc/<pid>/status` |
| `/home`, `/root` | User home directories | SSH keys, shell history |

A file name is only an entry in a directory that points to an **inode**, the kernel structure holding the file's metadata (owner, mode, size, timestamps, where the data blocks are). This explains a classic puzzle: a filesystem can report "No space left on device" while `df -h` shows free gigabytes, because it has run out of inodes (millions of tiny files). `df -i` shows inode usage. It also explains why deleting a large log file that a process still has open does not free space: the directory entry is gone, but the inode lives until the last open file descriptor is closed.

The shell glues commands together. Three pieces of syntax appear in every runbook:

- **Pipes** `a | b` connect the standard output of `a` to the standard input of `b`: `ps aux | grep java`.
- **Redirection** `> file` overwrites, `>> file` appends, and `2>&1` sends standard error (file descriptor 2) wherever standard output (descriptor 1) currently goes: `java -jar app.jar > app.log 2>&1`.
- **Exit codes**: every process ends with a number. `0` means success; anything else means failure, and `$?` holds the last one. CI pipelines and Docker health checks are built entirely on this convention.

```bash title="exit-codes.sh"
bash -c 'false'
echo "false exited with $?"
bash -c 'exit 3'
echo "custom exit with $?"
```

```output
false exited with 1
custom exit with 3
```

Package managers differ by distribution: `apt` on Debian and Ubuntu, `dnf` (formerly `yum`) on RHEL-family systems, `apk` on Alpine. Container base images use the same tools, which is why a Dockerfile for `eclipse-temurin:21-jre` (Ubuntu-based) runs `apt-get` while an Alpine-based one runs `apk add`.

## Processes {#c14-processes}

A **process** is a program in execution. The program is a file on disk (`/usr/bin/java`); the process is a running instance of it with its own **PID** (process ID), its own memory, a set of open **file descriptors** (numbered handles to files, sockets and pipes), an **environment** (key–value strings), a current directory, and the user and group IDs it runs as. Two `java` processes started from the same binary share nothing at runtime except the read-only code pages the kernel chooses to share.

### How processes are created: fork and exec

Linux creates every process (except the very first) from an existing one in two steps. **`fork`** makes a near-identical copy of the calling process: the child gets a new PID, and its **PPID** (parent PID) is the caller. Copying gigabytes of memory would be slow, so the kernel uses **copy-on-write**: parent and child share the same physical pages until one of them writes to a page, and only then is that page copied. **`exec`** then replaces the child's program with a new one — new code, new memory — while keeping the PID, the open file descriptors and the environment.

When you type `java -jar app.jar` in bash, bash forks, and the child execs `java`. That pattern explains a lot of behaviour: why a child inherits environment variables (they survive exec), why a child inherits stdout (file descriptors survive exec), and why the shell's PID differs from the JVM's.

```mermaid title="Starting a JVM from a shell"
sequenceDiagram
    participant B as bash (PID 100)
    participant C as child (PID 101)
    B->>C: fork: copy of bash, copy-on-write memory
    C->>C: exec /usr/bin/java: same PID, new program
    Note over C: JVM runs, inherits env and stdout
    C-->>B: exits with status code
    B->>B: wait() collects the status ($?)
```

### Parents, waiting, zombies and orphans

When a process exits, the kernel keeps a small entry for it — its PID and exit status — until the parent calls `wait` to collect it. A process in that state is a **zombie**, shown as `Z` or `<defunct>` in `ps`. Zombies use no memory or CPU, but they do hold a PID, and PIDs are finite; a parent that never waits can eventually exhaust the PID limit and stop new processes from starting.

If the parent dies first, the child becomes an **orphan** and is re-parented to an init process (PID 1, or a designated "subreaper"), whose job includes waiting for orphans so they do not linger as zombies. On a normal server PID 1 is **systemd**, which does this. Inside a container, PID 1 is whatever you told Docker to run — often your app — and your app was not written to reap other people's children. That is the origin of the "use an init" advice below.

### Process states

`ps` and `top` show each process's state in one letter:

| State | Meaning | Typical cause |
|---|---|---|
| `R` | Running or runnable (waiting for a CPU) | Busy computation |
| `S` | Interruptible sleep | Waiting on a socket, a timer, a lock — most processes, most of the time |
| `D` | Uninterruptible sleep | Blocked in the kernel on disk or network-filesystem I/O; cannot be killed until it returns |
| `T` | Stopped | Paused by `SIGSTOP` or a debugger |
| `Z` | Zombie | Exited, parent has not collected the status |

Many processes in `D` usually means a storage problem, not an application bug. Switching the CPU from one runnable process to another is a **context switch**: the kernel saves one process's registers and restores another's, which costs microseconds and becomes noticeable when thousands of threads compete.

### Threads versus processes

A **thread** is a unit of execution inside a process; all threads of a process share its memory and file descriptors. A JVM is one process with dozens of threads (garbage collector, JIT compiler, your request threads). On Linux each thread is scheduled by the kernel like a lightweight process and has its own thread ID; `top -H -p <pid>` lists them, and limits such as the maximum number of processes per user (`ulimit -u`) count threads too. A design that forks one process per connection pays far more memory and start-up cost than one JVM handling connections on a thread pool or event loop ([[c3-processes-vs-threads]]).

### Daemons and services

A **daemon** is a background process with no terminal, such as `sshd` or `dockerd`. On modern servers **systemd** (PID 1) starts, supervises and restarts them from unit files, and its journal collects their output: `systemctl status myapp` shows whether a service is running, and `journalctl -u myapp -f` follows its logs. Running something in the background from an interactive shell with `&` or `nohup` is fine for experiments; production services belong under a supervisor (systemd on a VM, the container runtime or Kubernetes in a container).

### Limits: file descriptors and memory

Every socket is a file descriptor, and each process has a cap, `ulimit -n` (often 1024 by default for interactive shells). A busy server with thousands of connections that hits the cap fails `accept()` with "Too many open files". Raise it where the service is started — `LimitNOFILE=` in a systemd unit, `--ulimit nofile=...` for `docker run` — and check the effective value in `/proc/<pid>/limits`, because setting it in your shell does not change an already running service.

When the machine (or a container's cgroup) runs out of memory, the kernel's **OOM killer** picks a process, usually the one using the most memory, and sends it `SIGKILL`. The process gets no warning and cannot log anything; the evidence is in the kernel log (`dmesg` or `journalctl -k`) and, in containers, an exit code of `137`. For JVMs in containers, sizing the heap relative to the container limit is covered in [[c2-container-memory]].

### PID 1 in a container

A container gets its own **PID namespace**: the first process inside sees itself as PID 1, while the host sees it under an ordinary PID such as 48213. **The container lives exactly as long as that process**: when PID 1 exits, the container stops, whatever other processes were running inside it.

PID 1 also has two special rules. It is expected to reap orphaned children, as described above. And the kernel does **not apply the default action** of a signal to PID 1 of a namespace unless the process installed a handler: a normal process sent `SIGTERM` with no handler dies, while PID 1 with no handler simply ignores it. The JVM installs a `SIGTERM` handler, so `java` as PID 1 stops correctly. A shell script as PID 1 that never set a `trap` does not, and is the subject of the graceful-stop section below.

```bash title="Inspecting processes"
ps -eo pid,ppid,user,stat,rss,cmd --sort=-rss | head -5   # top memory users
ps -o pid,stat,cmd --ppid 1                                # children of PID 1
cat /proc/$(pgrep -f app.jar)/status | grep -E 'State|Threads|VmRSS'
```

These commands print host-specific values, so no output is shown. `rss` is resident memory in KiB; `pgrep -f` matches against the full command line.

## Files & Permissions {#c14-permissions}

**Linux file permissions** decide which processes may read, write or execute a file. Each file has an **owner** (a user ID, or uid), a **group** (a group ID, or gid), and a **mode**: three sets of three switches — read (`r`), write (`w`), execute (`x`) — for three audiences: the owner, members of the group, and everyone else ("others"). When a process calls `open()`, the kernel picks exactly one audience — owner if the process's uid matches, otherwise group if any of the process's groups match, otherwise others — and checks only that set of bits.

### Reading a mode

`ls -l` prints the mode as ten characters:

```text
-rw-r-----  1 app  app   812 Dec  1 10:00 application-prod.yml
drwxr-x---  2 app  app  4096 Dec  1 10:00 uploads
```

The first character is the type (`-` file, `d` directory, `l` symlink). Then come three triplets: `rw-` for the owner (read and write), `r--` for the group (read only), `---` for others (nothing). Users and groups are names here, but the kernel stores numbers; `/etc/passwd` and `/etc/group` map names to uids and gids, and `id` prints your own.

Each triplet is also a 3-bit number: `r` = 4, `w` = 2, `x` = 1. So `rw-r-----` is `640`, `rwxr-xr-x` is `755`, and `rw-------` is `600`. Octal modes are how most people write permissions:

| Mode | Meaning | Typical use |
|---|---|---|
| `755` | Owner everything, others read and execute | Executables, directories that others may traverse |
| `644` | Owner read/write, others read | Ordinary files, public config |
| `640` | Owner read/write, group read, others nothing | Config readable by an app's group |
| `600` | Owner read/write only | Private keys, secret files |
| `777` | Everyone can do everything | Almost never correct |

### What r, w and x mean on a directory

On a directory the bits mean different things, and this trips people up. `r` lets you **list** names in it, `w` lets you **create, delete and rename** entries in it, and `x` lets you **enter** it — use it in a path, `cd` into it, or open a file inside it by name. A directory with `r` but no `x` lets you see names but not open the files; `x` without `r` lets you open a file only if you already know its name. Because deleting a file is a change to the directory, **who can delete a file depends on the directory's `w` bit, not the file's**.

That is why shared directories such as `/tmp` (`drwxrwxrwt`) carry the **sticky bit** (the `t`): everyone may create files there, but only a file's owner (or root) may delete or rename it. The other special bits are **setuid** and **setgid**: on an executable, setuid makes it run as the file's owner rather than the caller (that is how `passwd` can write `/etc/shadow`). Linux ignores setuid on shell scripts, and setuid binaries are a favourite target of privilege escalation, so security-hardened images remove them.

### Changing permissions and ownership

```bash title="permissions.sh"
umask 022                     # mask: remove write for group and others on new files
touch report.txt; mkdir data
chmod 640 report.txt          # octal form
stat -c '%A %n' report.txt data
chmod u=rwx,g=rx,o= data      # symbolic form: who=permissions
stat -c '%A %n' data
```

```output
-rw-r----- report.txt
drwxr-xr-x data
drwxr-x--- data
```

New files start from `666` (files) or `777` (directories) with the **umask** bits removed; `umask 022` therefore gives `644` files and `755` directories. `chmod` changes mode bits and may be run by the owner or root; `chown user:group file` changes ownership and needs root (`sudo`). `stat -c` is the GNU form used on Linux; on macOS the equivalent is `stat -f '%Sp %N'`. (This script was run on macOS with that form, giving the same modes.)

### Root, sudo and capabilities

The user with uid `0`, **root**, bypasses ordinary permission checks. `sudo` runs one command as root after checking `/etc/sudoers`. Modern kernels split root's power into **capabilities**, so a process can be granted one ability without the rest: `CAP_NET_BIND_SERVICE` lets a non-root process bind ports below 1024, `CAP_CHOWN` lets it change ownership. Docker starts containers with a reduced default capability set, and `--cap-drop ALL` plus `--cap-add` only what is needed is a common hardening step. (Since Docker 20.10, containers also allow unprivileged processes to bind low ports by default, via a network-namespace sysctl, so the capability is often not needed inside Docker.)

Beyond mode bits, **ACLs** (access control lists, `setfacl`/`getfacl`) can grant access to additional named users and groups, and **mandatory access control** systems — SELinux on RHEL-family hosts, AppArmor on Ubuntu — apply policy labels on top. If a permission looks right but access is still denied, one of those is the next suspect.

### Permissions in containers

Inside a container the same uid numbers are checked by the same kernel. Two consequences follow.

**Running as root in a container is still root.** Without user-namespace remapping, uid 0 inside the container is uid 0 on the host, restricted by namespaces, dropped capabilities and seccomp — but if any of those has a hole (a kernel bug, `--privileged`, a mounted Docker socket), the attacker is root on the host. So production images should create and switch to an unprivileged user:

```dockerfile title="Dockerfile (excerpt)"
FROM eclipse-temurin:21-jre
RUN groupadd --system --gid 10001 app \
 && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
COPY --chown=app:app target/app.jar app.jar
USER app
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

`USER app` makes every later instruction and the running container use uid 10001; `COPY --chown` sets ownership while copying, which avoids an extra `RUN chown` layer that would duplicate the file. A fixed uid matters because the next problem is about numbers, not names.

**Bind mounts keep the host's numeric ownership.** If a host directory is owned by uid 1000 with mode `755` and the container runs as uid 10001, writes fail with "Permission denied" — the names on each side are irrelevant; only the numbers are compared. The correct fixes, in order of preference: run the container with the uid that owns the data (`docker run --user 1000:1000`), change the host directory's owner to the container's uid, or use a named volume, which Docker initialises from the image's directory ownership. In Kubernetes, `securityContext.fsGroup` makes mounted volumes group-owned by a chosen gid. The wrong fix is `chmod 777`: it makes the directory writable by every process on the host, including a compromised one, and turns an upload directory into a place where anyone can plant files. A further layer of defence is a **read-only root filesystem** (`docker run --read-only`, `readOnlyRootFilesystem: true` in Kubernetes) with explicit writable mounts for the few paths that need them.

## Environment Variables {#c14-env-vars}

An **environment variable** is a named string, such as `SPRING_PROFILES_ACTIVE=prod`, that is part of a process's state. Every process has an environment; it receives a **copy** of its parent's environment when it is created, and exec keeps it. This makes environment variables the standard way to hand configuration to a program at start time without changing the program.

### Inheritance rules, demonstrated

```bash title="env.sh"
export APP_MODE=prod
LOCAL_ONLY=secret
bash -c 'echo "child sees APP_MODE=$APP_MODE LOCAL_ONLY=$LOCAL_ONLY"'
APP_MODE=debug bash -c 'echo "one-off override: $APP_MODE"'
echo "parent still: $APP_MODE"
bash -c 'export APP_MODE=changed'
echo "after child changed it: $APP_MODE"
```

```output
child sees APP_MODE=prod LOCAL_ONLY=
one-off override: debug
parent still: prod
after child changed it: prod
```

Line by line: `export` marks a shell variable for inclusion in children's environments, so the child sees `APP_MODE` but not the unexported `LOCAL_ONLY`. Prefixing a command with `NAME=value` sets the variable for that one child only. And a child **cannot change its parent's environment**: it modified its own copy, which disappeared when it exited. A running JVM therefore never sees a variable you export afterwards in another shell; configuration through the environment is read once, at start-up.

### Why configuration lives in the environment

The **twelve-factor app** methodology states that config — everything that varies between deploys, such as database URLs, credentials and feature flags — should be kept strictly separate from code, and read from the environment. The payoff in a container world is large: you build **one image** and promote the same bytes from development to staging to production, changing only the variables. If the database URL were baked into the image, every environment would need a different image, and "what we tested" would no longer be "what we deployed".

Docker supports this at three levels:

- `ENV` in a Dockerfile sets a **default** baked into the image (good for `JAVA_TOOL_OPTIONS` defaults or `TZ`, never for secrets).
- `docker run -e NAME=value` or `--env-file prod.env` sets values for one container. Compose reads `environment:` and `env_file:` entries, and also loads a `.env` file for variable substitution in the compose file.
- Kubernetes fills env vars from a ConfigMap (plain config) or a Secret.

`ARG` is different: it exists **only during the build**, so it cannot provide a runtime setting, and a value passed as a build argument and used in a `RUN` step can be recovered from the image's history. Neither `ARG` nor `ENV` is a place for secrets.

### How Spring Boot reads them

Spring Boot maps environment variables onto properties through **relaxed binding**: upper-case the property name, replace `.` with `_` and drop dashes. So `SPRING_DATASOURCE_URL` sets `spring.datasource.url`, and `SPRING_PROFILES_ACTIVE=prod` activates the `prod` profile, which loads `application-prod.yml` ([[c5-profiles]]). Environment variables take precedence over values in packaged `application.yml` files. You can also reference a variable with a default explicitly:

```yaml title="application.yml"
app:
  payments-url: ${PAYMENTS_URL:http://localhost:9090}
```

A typo in a variable name is silent: `SPRING_DATASORCE_URL` is simply ignored and the default is used. Guard against it by **failing fast**: declare required settings without defaults and validate them at start-up (`@Validated` on a `@ConfigurationProperties` class, see [[c6-config-validation]]). A service that refuses to start with "payments-url must not be blank" is far easier to fix than one that starts and fails on the first payment.

### Secrets: environment variables are visible

Environment variables are not secret storage. Anyone who can run `docker inspect` on the container sees them in plain text; a process with the same uid can read `/proc/<pid>/environ`; they are copied into every child process; and crash reports and debug endpoints sometimes print them. Prefer, in increasing order of protection: secrets injected at runtime from a secrets manager or Kubernetes Secret, secrets mounted as **files** (`/run/secrets/db_password`, readable by the app user only, mode `400` or `600`), and short-lived credentials fetched by the app itself ([[c15-secrets-runtime-inject]]). Spring Boot can import a directory of secret files as properties with `spring.config.import=configtree:/run/secrets/` ([[c6-configtree-secrets]]). Never commit a `.env` with real values; commit a `.env.example` listing the names with placeholder values instead.

There are also size limits. Linux caps a single environment string at 128 KiB, and all arguments plus environment together are bounded (commonly about 2 MB with the default stack limit). Large configuration — certificates, JSON documents — belongs in mounted files.

## Signals & Graceful Stop (SIGTERM) {#c14-signals-graceful-stop}

A **signal** is a small asynchronous notification the kernel delivers to a process: a number with a name, such as `SIGTERM` (15). A process can install a **handler** to run code when a signal arrives, ignore it, or accept the **default action**, which for most signals is to terminate. **Graceful stop** means using a catchable signal to let a service finish its current work and release resources before it exits, instead of being cut off mid-request.

### The signals that matter

| Signal | Number | Catchable | Typical meaning |
|---|---|---|---|
| `SIGTERM` | 15 | Yes | "Please shut down." Sent by `kill`, `docker stop`, Kubernetes, systemd |
| `SIGINT` | 2 | Yes | Ctrl+C in a terminal |
| `SIGHUP` | 1 | Yes | Terminal hung up; many daemons (nginx) treat it as "reload config" |
| `SIGKILL` | 9 | **No** | Kernel removes the process immediately; no handler, no cleanup |
| `SIGQUIT` | 3 | Yes | For the JVM: print a thread dump to stdout, keep running |

`kill -15 1234` and `kill 1234` both send `SIGTERM`; `kill -9 1234` sends `SIGKILL`. Because `SIGKILL` cannot be handled, it is the last resort: buffered logs are lost, transactions are rolled back by the database only after it notices the dead connection, temporary files stay behind, and in-flight HTTP requests are dropped.

When a process dies from a signal, shells and Docker report the exit code as **128 + signal number**. So `143` means "terminated by `SIGTERM`" and `137` means "killed by `SIGKILL`" — in Kubernetes, usually an OOM kill or a pod that did not stop within its grace period.

### What docker stop and Kubernetes actually do

Both use the same two-phase protocol. `docker stop` sends `SIGTERM` to the container's PID 1, waits a **grace period** (10 seconds by default, `--time` or `-t` to change), then sends `SIGKILL`. Kubernetes does the same when a pod is deleted, after running any `preStop` hook, with `terminationGracePeriodSeconds` defaulting to 30. Kubernetes also removes the pod from Service endpoints in parallel, which is why a short `preStop` sleep is commonly used so that load balancers stop sending new requests before the app begins to refuse them ([[c4-health-readiness-draining]]).

```mermaid title="Two-phase stop"
sequenceDiagram
    participant O as docker / kubelet
    participant P as PID 1 (your app)
    O->>P: SIGTERM
    Note over P: stop accepting work, finish in-flight, close pools
    alt exits within grace period
        P-->>O: exit 0 or 143 (clean)
    else still running at deadline
        O->>P: SIGKILL
        P-->>O: exit 137 (work lost)
    end
```

### A graceful Java worker

The JVM handles `SIGTERM`, `SIGINT` and `SIGHUP` by starting an orderly shutdown and running **shutdown hooks**: threads registered with `Runtime.addShutdownHook` that run before the JVM exits. The program below runs jobs in a loop; on `SIGTERM` its hook tells the worker to stop and waits for the current job to finish.

```java title="GracefulWorker.java"
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.atomic.AtomicBoolean;

public class GracefulWorker {
    public static void main(String[] args) throws InterruptedException {
        AtomicBoolean running = new AtomicBoolean(true);
        CountDownLatch finished = new CountDownLatch(1);

        Thread worker = new Thread(() -> {
            int job = 0;
            while (running.get()) {
                job++;
                try {
                    Thread.sleep(200); // pretend each job takes 200 ms
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                    break;
                }
            }
            System.out.println("worker stopped after finishing job " + job);
            finished.countDown();
        });

        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            System.out.println("shutdown hook: stop accepting work");
            running.set(false);
            try {
                finished.await(); // let the current job finish
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
            System.out.println("shutdown hook: clean exit");
        }));

        worker.start();
        System.out.println("started, pid " + ProcessHandle.current().pid());
        worker.join();
    }
}
```

Run it, and from another terminal send `kill -TERM <pid>` about a second later. On macOS with OpenJDK 21 it printed:

```output
started, pid 19136
shutdown hook: stop accepting work
worker stopped after finishing job 5
shutdown hook: clean exit
```

and the shell reported exit code `143`. The PID and job count depend on your machine and timing. Walk through it: the signal starts JVM shutdown, the hook flips `running` to false, the worker notices at the top of its next loop, finishes, and counts down the latch; the hook's `await()` returns and the JVM exits. Two details matter. A hook must not block forever — if it waits on something that never completes, the JVM hangs until `SIGKILL` arrives. And if you send `kill -9` instead, none of those lines after "started" print: `SIGKILL` never reaches the JVM. (The in-browser Run panel cannot receive Unix signals, so run this one in a terminal.)

In Spring Boot you rarely write hooks yourself. Setting `server.shutdown=graceful` (the default since Spring Boot 3.4) makes the embedded web server stop accepting requests and wait for active ones, up to `spring.lifecycle.timeout-per-shutdown-phase` (30 seconds by default), and then the application context closes connection pools and other beans ([[c6-graceful-shutdown]]). Keep that timeout **shorter than the orchestrator's grace period**, or `SIGKILL` arrives first.

### The PID 1 problem in practice

Graceful shutdown only works if `SIGTERM` reaches the JVM. Compare two Dockerfile forms:

```dockerfile title="Dockerfile: two ways to start"
# Shell form: Docker runs /bin/sh -c "java -jar app.jar"
ENTRYPOINT java -jar /app/app.jar

# Exec form: Docker runs java directly; java is PID 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

With the **shell form**, the container's PID 1 may be `sh`, with `java` as its child. Whether `sh` stays around depends on the shell (some shells replace themselves with the last command, others do not), so you cannot rely on it. When `sh` is PID 1 it has no `SIGTERM` handler, so — by the PID 1 rule — it ignores the signal and does not forward it. The JVM never hears about the shutdown, Docker waits the full grace period, and `SIGKILL` ends everything: every `docker stop` takes 10 seconds and every deploy drops requests. The **exec form** makes `java` PID 1 and avoids the problem.

If you need a wrapper script (to compute JVM flags, say), end it with `exec`, which replaces the shell with the JVM so the JVM takes over PID 1:

```bash title="entrypoint.sh"
#!/bin/sh
set -e
JAVA_OPTS="-XX:MaxRAMPercentage=75"
exec java $JAVA_OPTS -jar /app/app.jar "$@"
```

And if PID 1 might start children that it does not wait for, run a tiny init process as PID 1: `docker run --init` inserts **tini**, which forwards signals to your process and reaps zombies; `tini` or `dumb-init` can also be set as the `ENTRYPOINT`.

A script that does need to clean up itself can `trap` the signal:

```bash title="trap.sh"
#!/bin/bash
cleanup() { echo "got SIGTERM, flushing and exiting"; exit 0; }
trap cleanup TERM
echo "running as $$"
while true; do sleep 1; done
```

Sent `SIGTERM` from another terminal, it prints the cleanup message and exits with `0`. Note that bash runs the trap only after the current foreground command (here `sleep 1`) returns, so a script blocked in a long foreground command responds late; `sleep 1 & wait $!` lets the trap run immediately.

## Shell Debugging on Hosts & Containers {#c14-shell-debugging}

**Shell debugging** is the practice of finding out what is wrong with a running system from a terminal: which process is misbehaving, what it is listening on, what it is logging, and whether it is short of disk, memory or file descriptors. On a virtual machine you SSH in; for a container you open a shell inside it or inspect it from the host. The commands are the same Linux tools in both cases, and a fixed order of questions saves time.

### A first-five-minutes checklist

| Question | Command | What to look for |
|---|---|---|
| Is it running, and as whom? | `ps aux \| grep java`, `systemctl status myapp` | Missing process, wrong user, `Z` or `D` state |
| Is it listening? | `ss -tlnp` | `0.0.0.0:8080` vs `127.0.0.1:8080`, owning process |
| Does it answer? | `curl -v http://localhost:8080/actuator/health` | Connection refused vs timeout vs 500 |
| What did it say? | `journalctl -u myapp --since "10 min ago"`, `tail -f /var/log/...` | The first error, not the last |
| Is the machine healthy? | `df -h`, `df -i`, `free -m`, `top` | Full disk or inodes, swap, CPU steal |
| Did the kernel kill it? | `dmesg -T \| grep -i oom`, `journalctl -k` | "Out of memory: Killed process" |
| Can it resolve and reach dependencies? | `nslookup db.internal`, `curl`, `nc -zv db 5432` | DNS failure vs firewall vs refused |

`ss -tlnp` lists **t**CP sockets in the **l**istening state, with **n**umeric ports and the owning **p**rocess (the process column needs root for other users' sockets). The most common finding is an app bound to `127.0.0.1` inside a container, which is unreachable from outside the container even with a published port; it must listen on `0.0.0.0`. `du -sh /var/log/* | sort -h` finds what filled a disk.

### Inside a container

```bash title="Debugging a container"
docker ps -a                                  # is it running? what exit code?
docker logs --tail 100 -f orders              # the app's stdout and stderr
docker inspect orders --format '{{.State.ExitCode}} {{.State.OOMKilled}}'
docker exec -it orders sh                     # a shell inside the container
docker stats orders                           # live CPU and memory versus limits
```

Containers should log to standard output, so `docker logs` (or `kubectl logs`, adding `--previous` for the crashed instance) is the first stop. `docker inspect` shows the exit code and whether the OOM killer was involved; `137` with `OOMKilled: true` means the memory limit was hit. `docker exec` starts a **new** process inside the running container's namespaces — it is not attached to PID 1 — so exiting that shell does not stop the container.

Small production images complicate this. **Distroless** and scratch-based images contain no shell at all, so `docker exec ... sh` fails. Options are to attach a debugging container that shares the target's namespaces (`kubectl debug -it pod/orders --image=busybox --target=app` uses an ephemeral container in Kubernetes), or from the host, enter the container's namespaces with `nsenter -t <host-pid> -n` and use the host's tools inside its network namespace. For JVM-specific diagnosis, `jcmd <pid> Thread.print` or `kill -3` gives a thread dump ([[c2-thread-dumps]]), provided the image has a JDK or you attach one.

### Shell scripts that fail loudly

Debugging is easier when scripts stop at the first error. `set -e` exits on any failing command, `set -u` treats unset variables as errors (catching typos such as `$DB_URLL`), `set -o pipefail` makes a pipeline fail if any stage fails, and `set -x` prints each command before running it. A CI step or entrypoint that starts with `set -euo pipefail` turns silent misbehaviour into a clear failure with a non-zero exit code.

## In real systems

A typical production incident touches several sections at once. A rolling deploy of an order service in Kubernetes starts dropping requests. `kubectl describe pod` shows the old pods ending with exit code `137` after 30 seconds. The Dockerfile uses the shell form `ENTRYPOINT java -jar app.jar`, so `SIGTERM` never reached the JVM; switching to the exec form makes pods stop in two seconds with exit code `143`, and Spring's graceful shutdown finishes in-flight requests. The same team then adds `USER 10001` to the image, and the next deploy fails because a mounted `/data` directory is owned by root — fixed with `fsGroup: 10001` rather than `chmod 777`. Finally they move the database password from an `ENV` line (visible in `docker history`) to a mounted secret file.

On virtual machines the patterns look different but rest on the same ideas: a systemd unit with `User=app`, `LimitNOFILE=65536`, `EnvironmentFile=/etc/myapp/env` (mode `600`), and `TimeoutStopSec=30`; logs in the journal shipped to a central store ([[c16-log-aggregation]]); disk and inode alerts on `/var`.

## Trade-offs and alternatives

Learning Linux at this depth is a cost for developers coming from Windows, and distribution differences (`apt` versus `apk`, glibc versus musl in Alpine) add friction. Managed platforms — serverless functions, Fargate, platform-as-a-service — hide much of it, but not all: they still send `SIGTERM` with a deadline, still enforce memory limits by killing processes, and still read configuration from environment variables. Windows Server remains common for .NET-heavy organisations, yet for Java backends Linux is the default deploy target, and containers make it the default even on Windows and macOS laptops, where Docker Desktop runs a Linux virtual machine.

Within Linux there are real choices: running as root is simpler but enlarges the blast radius of any compromise; environment variables are convenient but visible, where mounted secret files are safer but need app support; a long grace period protects in-flight work but slows deploys and scale-down.

## Common mistakes

> [!MISTAKE] Shell-form ENTRYPOINT in production
> `ENTRYPOINT java -jar app.jar` can leave `sh` as PID 1, which ignores `SIGTERM`. Every stop then waits for the grace period and ends in `SIGKILL`. Use the exec (JSON array) form, or `exec` at the end of a wrapper script.

- **Using `kill -9` first.** It skips every cleanup step. Send `SIGTERM`, wait, and escalate only if the process ignores it.
- **`chmod 777` as a fix.** It hides a uid mismatch by giving every process on the host write access. Find the uid the process runs as (`id`, `ps -o user`) and align ownership.
- **Assuming root in a container is harmless.** It is the host's uid 0 behind a few fences; run as a non-root `USER`.
- **Secrets in `ENV` or `ARG`.** They are stored in image metadata or history and readable by anyone who can pull the image.
- **Exporting a variable and expecting a running service to see it.** Environments are copied at process start; restart the service.
- **Grace period shorter than shutdown work.** If Spring's shutdown phase is 30 seconds and Kubernetes waits 30 seconds including a `preStop` sleep, the JVM is killed mid-drain.
- **Writing logs to files inside the container.** They fill the writable layer and vanish with the container; log to stdout.
- **Ignoring `ulimit -n`.** A load test passes, production fails with "Too many open files" because the service started with a lower limit than your shell.

## Interview perspective

> [!INTERVIEW] "What happens when you run docker stop?"
> Docker sends `SIGTERM` to the container's PID 1, waits 10 seconds by default, then sends `SIGKILL`. A good answer adds that the app must handle `SIGTERM` (the JVM runs shutdown hooks; Spring Boot drains requests), that the exec-form `ENTRYPOINT` is needed so the JVM is PID 1, and that exit code `143` means a clean signal stop while `137` means it was killed.

Other questions and the reasoning behind strong answers:

- **"A container gets Permission denied writing to a bind mount. Why?"** The kernel compares numeric uids. The container user's uid does not own the host directory and the mode does not grant others write. Fix ownership or run with the matching uid; explain why `777` is unsafe.
- **"What is a zombie process, and why do containers sometimes accumulate them?"** An exited child whose parent has not called `wait`. In a container the app is PID 1 and does not reap orphans; use `--init` or tini.
- **"How would you configure the same image for staging and production?"** Environment variables or mounted config, never rebuilt images; secrets from a manager or files; fail fast on missing values.
- **"The disk is full but `du` does not add up."** Deleted files still held open by a process (`lsof +L1`), or inode exhaustion (`df -i`).

## Practice

1. Start `GracefulWorker` in a terminal. Stop it once with `kill -TERM` and once with `kill -9`. Record the output and exit code each time and explain the difference.
2. Write a two-line Dockerfile with a shell-form `ENTRYPOINT` running `sleep 1000`, and time `docker stop` on it. Change to the exec form and time it again. Then try `docker run --init` with the original. Explain each result.
3. Create a directory owned by your user with mode `750`, then try to list and enter it as another user. Remove `x` but keep `r` and repeat.
4. Write a Spring Boot `@ConfigurationProperties` class with a required `paymentsUrl`, start the app without the variable, and confirm it refuses to start; then set `APP_PAYMENTSURL` and start it again.
5. On any Linux machine, find the process listening on port 22 using only `ss`, then read its open-file limit from `/proc`.

```quiz
Q: A container's Dockerfile ends with `ENTRYPOINT java -jar app.jar`, and every `docker stop` takes exactly 10 seconds and exits with 137. What is the most likely cause?
- [ ] The JVM does not support SIGTERM
- [x] A shell is PID 1, ignores SIGTERM and does not forward it, so Docker sends SIGKILL after the grace period
- [ ] Docker always waits the full grace period before stopping any container
- [ ] The container ran out of memory during shutdown
> The shell form runs the command through `/bin/sh -c`. A shell as PID 1 with no handler ignores SIGTERM (PID 1 gets no default action), and it does not pass the signal on to java. The JVM does handle SIGTERM, so the exec form fixes it. Docker does not always wait: a container that exits promptly stops at once. 137 is 128 + 9, SIGKILL.
```

```quiz
Q: A directory has mode `drwxr-xr-x` and is owned by root. A process running as uid 1000 tries to delete a file in it that uid 1000 owns. What happens?
- [ ] It succeeds, because the process owns the file
- [x] It fails, because deleting needs write permission on the directory, which uid 1000 does not have
- [ ] It succeeds, because the directory has `x` for others
- [ ] It fails, because the file needs mode 777 to be deleted
> Deleting a file removes an entry from the directory, so the directory's `w` bit for the process's audience decides it. Others have `r-x`, no `w`. Owning the file controls its contents and mode, not whether its name can be removed from someone else's directory.
```

```quiz
Q: In a running shell you `export FEATURE_X=on`. A Java service started an hour ago from another shell on the same machine reads `System.getenv("FEATURE_X")`. What does it get?
- [x] `null`, because each process gets a copy of its parent's environment only when it starts
- [ ] `"on"`, because environment variables are global to the machine
- [ ] `"on"`, but only after the next garbage collection
- [ ] An exception, because the variable changed after start-up
> Environments are per process and copied at fork/exec time. Nothing propagates to processes that already exist, and there is no machine-wide environment that processes read live. To change configuration delivered by environment, restart the process.
```

## Quick revision {#quick-revision}

- Process = running program with PID, PPID, uid/gid, memory, file descriptors, environment. Created by `fork` (copy-on-write copy) + `exec` (replace program, keep PID, fds, env).
- States: `R` running, `S` sleeping, `D` uninterruptible I/O, `T` stopped, `Z` zombie (exited, not reaped). Parents must `wait`; orphans go to PID 1.
- Container lifetime = PID 1's lifetime. PID 1 gets no default signal action and must reap orphans; use exec-form `ENTRYPOINT`, `exec` in scripts, or `--init`/tini.
- Permissions: owner/group/others × r(4) w(2) x(1). `640`, `600` for secrets, `755` for directories. Directory `x` = enter, `r` = list, `w` = create/delete entries. Sticky bit on `/tmp`. `umask 022` → `644`/`755`.
- Containers compare numeric uids. Run as non-root `USER` with a fixed uid; fix bind mounts by aligning uid or `fsGroup`, never `777`.
- Env vars are copied to children at start, never back to parents. Same image + different env per environment. `ARG` is build-only; secrets go in mounted files or a secrets manager. Spring maps `SPRING_DATASOURCE_URL` → `spring.datasource.url`.
- `SIGTERM` (15) catchable → graceful; `SIGKILL` (9) not catchable. Exit `143` = SIGTERM, `137` = SIGKILL (often OOM). `docker stop`: SIGTERM, 10 s, SIGKILL; Kubernetes: 30 s default.
- Debug order: `ps`/`systemctl status` → `ss -tlnp` → `curl` → `journalctl`/`docker logs` → `df -h`/`df -i`/`free` → `dmesg` for OOM. `docker exec` starts a new process; distroless needs `kubectl debug` or `nsenter`.

## Key takeaways {#key-takeaways}

- Containers are Linux processes with a restricted view; every Linux rule about processes, users and signals applies inside them.
- A container stops when its PID 1 stops, and only a PID 1 that handles `SIGTERM` can shut down gracefully — make the JVM PID 1 with the exec form.
- Permission problems are numeric uid problems: find who the process runs as and who owns the file, then align them instead of opening everything up.
- Configuration belongs in the environment so one image can serve every environment, but secrets need stronger handling than plain variables.
- Exit codes tell the story: `0` success, `143` stopped by `SIGTERM`, `137` killed — usually by the OOM killer or an expired grace period.
- Debug from the outside in: is it running, listening, answering, logging, and does the machine have disk, inodes and memory.
