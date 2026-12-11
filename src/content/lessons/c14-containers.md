---
summary: A container packages an application with everything it needs and runs it as an isolated Linux process. This lesson explains what Docker is, how containers differ from virtual machines, how the Docker client, daemon, images and registries fit together, the commands you use every day, and how containers became the unit of delivery in CI/CD — including the problems teams hit along the way.
difficulty: intermediate
minutes: 65
objectives:
  - Explain what a container is in terms of namespaces, cgroups and an image filesystem, and distinguish an image from a container
  - Compare containers with virtual machines on isolation, start-up time, density and security
  - Trace a docker run command through the CLI, the daemon, containerd and runc
  - Use the essential Docker commands to build, run, inspect, debug and clean up containers
  - Describe how one image moves from a developer laptop through CI to production, and diagnose common team problems with Docker
---

## Introduction

"It works on my machine" is the oldest excuse in software delivery, and it is usually true. Your laptop has Java 21.0.4, the CI server has 21.0.2, production has a different glibc and a missing font library, and a colleague's Mac has an ARM processor. Each difference is small; together they make the same code behave differently in each place. Traditional fixes — long setup documents, configuration-management scripts, "golden" server images — reduce the drift but never remove it.

A **container** solves this by shipping the environment with the application. You package the app, its runtime (the JRE), its libraries and its default configuration into an **image**, a read-only file bundle with some metadata. Running that image starts a **container**: an ordinary Linux process that the kernel isolates so that it sees only the image's files, its own process list and its own network, with limits on the CPU and memory it may use. The same image runs on your laptop, in CI and in production, so "works on my machine" becomes "works in this image", which is something you can test.

**Docker** is the tool that made containers mainstream. It is not the only one — Podman, containerd and Kubernetes' runtimes run the same images — because the image and runtime formats are standardised by the **Open Container Initiative (OCI)**. This lesson builds on the Linux model from [[c14-linux]]: processes, users, signals and environment variables all behave the same inside a container.

## Before you start

- **Linux processes, permissions and signals** — a container is a process; PID 1, `SIGTERM` and uid ownership all matter. See [[c14-linux]], especially [[c14-processes]].
- **Environment variables** — the standard way to configure a container. See [[c14-env-vars]].
- **Ports** — what it means for a service to listen on a port. See [[c4-ports-sockets]].
- **A Java build** — producing a runnable JAR with Maven or Gradle.

## The intuition: shipping containers

Before standard shipping containers, every cargo — barrels, sacks, crates — was loaded by hand in its own way, and every port needed different handling. The steel container changed that: whatever is inside, the outside is the same size with the same corner fittings, so any crane, ship, train or truck can move it. Docker containers do the same for software. A Java service, a Node app and a PostgreSQL database look the same to the tooling: `docker run`, `docker stop`, `docker logs`. CI servers, Kubernetes and cloud services handle the box without knowing what is inside.

The analogy breaks in one important place. A shipping container is a sealed steel box; a software container is **not** a small virtual machine with its own operating system. It is a fenced-off process that shares the host's kernel with every other container. That shared kernel is the source of both its speed and its weaker isolation, as the comparison with virtual machines will show.

## What a container actually is

Three Linux features make a container. **Namespaces** control what a process can see. A process in its own PID namespace sees only processes in that namespace (and itself as PID 1); a network namespace gives it its own interfaces, IP address and port space; a mount namespace gives it its own filesystem tree; UTS gives it its own hostname; IPC isolates shared memory; and a user namespace can map its uids to different host uids. **cgroups** (control groups, version 2 on current distributions) control what a process can use: CPU shares and quotas, a memory limit, a maximum number of processes. When a container exceeds its memory limit, the kernel's OOM killer kills processes in that cgroup, not random processes on the host. And the **root filesystem** comes from an image, stacked in layers by a union filesystem (overlay2 on most hosts), with a thin writable layer on top for the container.

An **image** is the immutable template: layers of files plus configuration such as the command to run, environment defaults and exposed ports. A **container** is a running (or stopped) instance of an image: the image's layers, a writable layer of its own, and a process. One image can back many containers at once, just as one class can back many objects. A **registry** (Docker Hub, Amazon ECR) stores images so that other machines can pull them; images and registries are covered in [[c14-docker-images]].

## What Is Docker {#c14-what-is-docker}

**Docker** is a platform for building, sharing and running containers. In practice the name covers several things: the `docker` command-line tool, the Docker Engine (a background service that does the work), the Dockerfile format for describing how to build an image, Docker Compose for running several containers together, Docker Desktop (an application for Windows and macOS that runs the engine inside a small Linux virtual machine), and Docker Hub, a public image registry.

Containers existed before Docker — Linux namespaces and cgroups date from the late 2000s, and LXC used them — but they were hard to use. Docker, released in 2013, made three things easy: describing an environment in a short text file (the **Dockerfile**), packaging the result as a portable layered **image**, and pushing and pulling images to a **registry** with one command. That workflow, more than any kernel feature, is what Docker contributed.

A minimal example shows the whole cycle for a Spring Boot service:

```dockerfile title="Dockerfile"
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/orders-service.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
```

```bash title="build and run"
docker build -t orders-service:1.0 .
docker run -d --name orders -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod orders-service:1.0
curl http://localhost:8080/actuator/health
```

`FROM` starts from a public image that already contains a Java 21 runtime on Ubuntu. `COPY` adds your JAR. `ENTRYPOINT` in the exec (JSON) form makes the JVM the container's PID 1 so it receives `SIGTERM` on stop ([[c14-signals-graceful-stop]]). `docker build` turns this into an image tagged `orders-service:1.0`; `docker run -d` starts a container in the background, `-p 8080:8080` forwards the host's port 8080 to the container's port 8080, and `-e` sets an environment variable. The same image can now run in CI, on ECS, on Kubernetes or on a colleague's laptop. Writing good Dockerfiles is covered in [[c14-dockerfile]].

Docker is a good fit for stateless services, build environments, local dependencies (a throwaway PostgreSQL for tests) and anything you deploy repeatedly. It is a poor fit for desktop GUI applications, workloads that need a different kernel or kernel modules per application, and, on its own, for running many containers across many machines — that is the job of an orchestrator such as Kubernetes ([[c14-kubernetes]]).

## Containers vs Virtual Machines {#c14-containers-vs-vms}

A **virtual machine (VM)** emulates a whole computer: a **hypervisor** (KVM, VMware ESXi, Hyper-V, the Nitro system under EC2) gives each VM virtual CPUs, memory and disks, and each VM boots its **own operating system kernel**. A container, by contrast, is a process on the host's kernel with namespaces and cgroups around it. That single difference — a kernel per workload versus a shared kernel — explains every row of the comparison.

```mermaid title="Where the kernel lives"
flowchart TB
    subgraph VMs["Virtual machines"]
        H1["Hardware"] --> HV["Hypervisor"]
        HV --> K1["Guest kernel + OS"] --> A1["App A"]
        HV --> K2["Guest kernel + OS"] --> A2["App B"]
    end
    subgraph CT["Containers"]
        H2["Hardware"] --> K3["Host kernel"]
        K3 --> C1["App A + its libraries"]
        K3 --> C2["App B + its libraries"]
    end
```

| | Virtual machine | Container |
|---|---|---|
| Isolation boundary | Hardware virtualisation; separate kernels | Kernel namespaces and cgroups; shared kernel |
| Start-up | Boots an OS: tens of seconds to minutes | Starts a process: typically under a second, plus your app's own start-up |
| Size | Gigabytes (full OS image) | Megabytes to a few hundred MB |
| Density | Tens per host | Hundreds per host, limited by app resources |
| OS flexibility | Any OS, any kernel version | Same kernel as the host; Linux containers need a Linux kernel |
| Security | Strong; a guest escape needs a hypervisor bug | Weaker; a kernel bug can expose the host |

The start-up row deserves care. A container starts fast because nothing boots — the kernel is already running — but a Spring Boot app inside still takes its usual few seconds to initialise. The isolation row is the one that matters for security decisions: all containers on a host share one kernel, so a kernel vulnerability or a misconfiguration (`--privileged`, a mounted Docker socket, running as root) can let a process escape to the host. For **untrusted multi-tenant** code, such as customers' code on a shared platform, providers add a VM boundary: AWS Fargate and Lambda use Firecracker microVMs, and gVisor and Kata Containers put an extra kernel layer under each container.

In practice the two are combined, not chosen between. Production containers almost always run **inside** VMs: an EC2 instance or a Kubernetes node is a VM, and the containers on it share that VM's kernel. And on macOS and Windows, Docker Desktop runs a hidden Linux VM because Linux containers need a Linux kernel. This is why an image built on an Apple Silicon Mac is `arm64` by default and may fail with "exec format error" on an `amd64` server — the architecture belongs to the image, not to Docker.

Choose a VM when you need a different operating system or kernel, strong isolation between distrustful tenants, or software that expects a whole machine. Choose containers for packaging and running your own services densely and reproducibly — usually on top of VMs.

## Docker Architecture (Client, Daemon, Images) {#c14-docker-architecture}

Docker is a **client–server** system. The `docker` command you type is only a **client**: it turns your command into a call to a REST API and sends it to the **Docker daemon**, `dockerd`, a long-running background service that owns images, containers, networks and volumes. By default the client talks to the daemon over a Unix socket, `/var/run/docker.sock`; it can also talk to a remote daemon over TCP or SSH (`DOCKER_HOST=ssh://user@host`). The daemon does not run containers itself any more. It delegates to **containerd**, a container supervisor, which uses a small low-level runtime, **runc**, to create the namespaces and cgroups and start the process. A `containerd-shim` process stays behind as the container's parent, so containers keep running even if `dockerd` is restarted.

```mermaid title="What docker run does"
sequenceDiagram
    participant U as docker CLI
    participant D as dockerd
    participant R as Registry
    participant C as containerd + runc
    U->>D: POST /containers/create (image, ports, env)
    D->>R: pull image layers if missing
    R-->>D: manifest + layers
    D->>D: unpack layers, add writable layer, set up network
    U->>D: POST /containers/{id}/start
    D->>C: create task from OCI bundle
    C->>C: runc: namespaces, cgroups, exec PID 1
    Note over C: shim stays as parent of PID 1
```

Walking through `docker run -p 8080:8080 orders-service:1.0`: the client asks the daemon to create a container. If the image is not in the local store, the daemon pulls it from a **registry**: it fetches the image's manifest, then only the layers it does not already have. It unpacks the layers into the storage driver (overlay2), adds a writable layer, creates a network namespace connected to the default bridge network with an IP address, and sets up port forwarding from host port 8080. On start, containerd hands runc an OCI bundle — a root filesystem plus a JSON spec — and runc creates the namespaces and cgroups and execs the image's entrypoint as PID 1. Output from that process goes to the daemon's logging driver, which is what `docker logs` reads.

The **objects** the daemon manages are worth naming precisely:

- **Images** — read-only layered templates, identified by a content digest and labelled by tags ([[c14-docker-images]]).
- **Containers** — an image plus a writable layer, configuration and (when running) a process. Deleting a container deletes its writable layer.
- **Volumes** — storage managed by Docker that outlives containers; the right place for database files ([[c14-volumes]]).
- **Networks** — virtual networks; containers on the same user-defined network reach each other by name ([[c14-networking]]).

Two security consequences follow from this architecture. The daemon traditionally runs as root, and anyone who can talk to `/var/run/docker.sock` can start a privileged container that mounts the host's root filesystem — so **access to the Docker socket is equivalent to root on the host**. Never mount the socket into an application container, and treat membership of the `docker` group as root access. Rootless mode and Podman (which has no daemon) reduce that exposure. Kubernetes, for its part, does not use `dockerd` at all since version 1.24; the kubelet talks directly to containerd or CRI-O through the Container Runtime Interface, and runs the same OCI images.

## Essential Docker Commands {#c14-docker-commands}

The **Docker CLI** has dozens of commands, but daily work uses about fifteen. They fall naturally into a lifecycle: build or pull an image, run a container, observe it, get inside it, stop and remove it, and clean up.

### Images

```bash title="image commands"
docker build -t orders-service:1.0 .      # build from ./Dockerfile, tag the result
docker images                             # list local images (also: docker image ls)
docker pull postgres:16                   # download an image from a registry
docker tag orders-service:1.0 registry.example.com/orders-service:1.0
docker push registry.example.com/orders-service:1.0
docker rmi orders-service:1.0             # remove a local image tag
docker history orders-service:1.0         # layers and the instructions that made them
```

The `.` at the end of `docker build` is the **build context**: the directory whose files are sent to the daemon and are available to `COPY`. A missing `.dockerignore` sends `target/`, `.git` and `node_modules` with every build ([[c14-dockerignore]]).

### Running containers

```bash title="run"
docker run -d --name orders \
  -p 8080:8080 \
  -e SPRING_PROFILES_ACTIVE=prod \
  -v orders-data:/var/lib/orders \
  --memory 512m --cpus 1 \
  --restart unless-stopped \
  orders-service:1.0

docker run --rm -it eclipse-temurin:21-jre java -version   # one-off, removed on exit
```

Each flag maps to a concept: `-d` detaches (runs in the background); `--name` gives a stable name instead of a random one; `-p host:container` publishes a port ([[c14-port-publishing]]); `-e` sets environment variables; `-v` mounts a volume; `--memory` and `--cpus` set cgroup limits; `--restart` tells the daemon to restart the container after crashes or reboots. `--rm -it` is the pattern for throwaway interactive containers: `-i` keeps standard input open, `-t` allocates a terminal, and `--rm` deletes the container when it exits.

### Observing and debugging

```bash title="observe"
docker ps                         # running containers
docker ps -a                      # include stopped ones, with exit codes
docker logs -f --tail 100 orders  # follow stdout/stderr
docker exec -it orders sh         # start a shell inside the running container
docker inspect orders             # full JSON: config, mounts, IP, state, exit code
docker stats                      # live CPU, memory, network per container
docker top orders                 # processes inside, with host PIDs
```

`docker ps -a` is the first command after a failure, because a crashed container disappears from `docker ps` but its exit code stays visible in `-a`. `docker exec` starts an extra process in the container's namespaces; it does not attach to PID 1, so leaving the shell leaves the app running. Shell debugging is covered in [[c14-shell-debugging]].

### Stopping and cleaning up

```bash title="stop and clean"
docker stop orders        # SIGTERM, wait 10 s, then SIGKILL
docker kill orders        # SIGKILL immediately
docker rm orders          # delete a stopped container and its writable layer
docker system df          # disk used by images, containers, volumes, build cache
docker system prune       # remove stopped containers, unused networks, dangling images
```

`docker stop` is the graceful path; `docker kill` skips it. `docker system prune` does **not** remove volumes unless you add `--volumes`, which is deliberate: volumes hold data. On CI runners and developer machines, images and build cache grow without bound, and `docker system df` usually explains a full disk.

### Compose for multi-container setups

When a service needs a database and a cache locally, typing three `docker run` commands becomes error-prone. **Docker Compose** describes them in one `compose.yaml` and starts them with `docker compose up -d`; it is the standard way to run a service with its dependencies on a laptop or in integration tests ([[c14-compose]]).

## How Docker Fits DevOps & CI/CD {#c14-docker-for-devops}

**DevOps** aims to let teams change software frequently and safely, and **CI/CD** (Continuous Integration and Continuous Delivery or Deployment) is the automation that does it: every change is built, tested and made deployable by a pipeline ([[c14-cicd]]). Docker fits this by making the **image the unit of delivery** — the single artifact that every stage of the pipeline builds once, tests, and promotes.

```mermaid title="One image, many environments"
flowchart LR
    Dev["Developer: docker compose up"] --> Git["Push to Git"]
    Git --> CI["CI: build JAR, run tests, docker build"]
    CI --> Scan["Scan image, push orders:1.4.0 + git SHA"]
    Scan --> Reg[("Registry")]
    Reg --> Stg["Staging: same digest, staging env vars"]
    Stg --> Prod["Production: same digest, prod env vars"]
```

The pipeline above changes how teams work in several concrete ways.

**Build once, promote the same bytes.** CI builds the image once, tags it with a version and the Git commit, and pushes it. Staging and production pull that exact image — ideally by digest ([[c14-image-digests]]) — and differ only in configuration supplied through environment variables and secrets ([[c14-env-vars]]). If staging tests pass, the thing you deploy is the thing that passed. Rebuilding per environment would reintroduce exactly the drift containers removed.

**Environments become disposable.** A test stage can start the service with a real PostgreSQL and Kafka in containers, run integration tests and throw everything away. Testcontainers does this from inside JUnit tests. Developers onboard with `docker compose up` instead of a day of installation.

**Deployment becomes replacement.** You never patch a running container. To deploy, start containers from the new image and stop the old ones; to roll back, run the previous image again. This **immutable deployment** model is what orchestrators automate with rolling updates ([[c14-k8s-rolling-updates]]), and it is what makes rollback quick and predictable.

**Development and operations share one artifact.** The Dockerfile sits in the application repository, so developers own the runtime environment, and operations work with a standard interface — ports, environment variables, health checks, logs on stdout — instead of a different install procedure per app. Security scanning of images in the pipeline ([[c14-image-scanning]]) extends the same idea to DevSecOps.

A typical CI job for a Java service, in GitHub Actions syntax:

```yaml title=".github/workflows/build.yml (excerpt)"
- run: ./mvnw -B verify
- run: docker build -t registry.example.com/orders:${{ github.sha }} .
- run: docker push registry.example.com/orders:${{ github.sha }}
```

Tests run before the image is built, the image is tagged with the commit SHA so every build is traceable, and the push makes it available to deploy stages ([[c14-docker-in-pipeline]]).

## Common Docker Challenges in Teams {#c14-docker-challenges}

Adopting Docker removes one class of problems and introduces another. These are the **common challenges** teams meet, each with its cause and the usual fix.

**Lost state.** A container's writable layer is deleted with the container. Teams that write uploads, logs or an embedded database to the container filesystem lose them on the next deploy. Containers should be treated as **ephemeral**: state goes to volumes, a managed database or object storage, and logs go to stdout for the platform to collect.

**Slow, heavy images.** A 1.5 GB image built from a full JDK, with build tools and caches left inside, is slow to push, slow to pull on every node and carries hundreds of packages that scanners flag. Multi-stage builds that copy only the JAR into a JRE base ([[c14-multi-stage]]), a `.dockerignore`, and ordering Dockerfile steps for the layer cache ([[c14-image-layers-cache]]) typically cut size and build time sharply.

**Builds that are not reproducible.** `FROM eclipse-temurin:21-jre` and `:latest` tags move over time, so the same Dockerfile builds a different image next month. Pin base images to specific versions (or digests) and deploy by digest.

**Architecture mismatch.** Developers on Apple Silicon build `arm64` images; servers are often `amd64`. The image fails with "exec format error" or runs slowly under emulation. Build in CI on the target architecture, or build multi-platform images with `docker buildx build --platform linux/amd64,linux/arm64`.

**Slow or unsafe shutdown.** Shell-form entrypoints leave a shell as PID 1 that ignores `SIGTERM`, so every stop waits the grace period and drops requests. Use the exec form and graceful shutdown ([[c14-signals-graceful-stop]]).

**Running as root.** Most base images default to root. Combined with a kernel bug or a mounted Docker socket, that is root on the host. Add a non-root `USER` ([[c14-non-root-user]]) and expect bind-mount permission issues that must be solved by aligning uids, not with `chmod 777` ([[c14-permissions]]).

**Secrets in images.** An `ENV DB_PASSWORD=...` line or a copied `.env` file stays in the image's layers and history forever, readable by anyone who can pull it. Inject secrets at runtime.

**Resource limits and the JVM.** Without limits, one container can starve the host; with limits, an old or misconfigured JVM can size its heap from the host's memory and be OOM-killed (exit code `137`). Modern JVMs (Java 10 and later) read cgroup limits; set `-XX:MaxRAMPercentage` deliberately ([[c2-container-memory]]).

**Inconsistent local setups and disk usage.** Docker Desktop on macOS and Windows runs a VM with its own CPU, memory and file-sharing performance limits, so bind-mounted source code can be slow, and images and build cache fill the VM's disk. Teams document resource settings and run `docker system prune` periodically.

**Logs and debugging.** Minimal and distroless images have no shell or tools. Teams need agreed debugging paths — `kubectl debug`, ephemeral containers, or a debug image variant — before an incident, not during one.

## In real systems

A payments team runs about forty Spring Boot services. Each repository has a multi-stage Dockerfile ending in `eclipse-temurin:21-jre`, a non-root user and an exec-form entrypoint. GitHub Actions runs tests, builds the image once, tags it with the semantic version and Git SHA, scans it, and pushes it to Amazon ECR. Argo CD or a deploy job updates the Kubernetes Deployment to the new digest, and Kubernetes replaces pods one at a time, waiting for readiness probes. Locally, engineers run `docker compose up` to get PostgreSQL, Redis and Kafka; integration tests use Testcontainers. Production nodes are EC2 VMs running containerd, not `dockerd` — the images are the same OCI images Docker built.

## Trade-offs and alternatives

Containers give reproducibility, fast start-up, high density and a standard deployment interface. Their costs are weaker isolation than VMs, extra operational concepts (registries, image security, orchestrators), the need to externalise state, and a learning curve around Linux. Alternatives fit particular cases: **plain VMs** with configuration management for software that needs a full OS; **bare metal** for maximum performance or special hardware; **serverless functions** when you want no servers at all; and **serverless containers** (AWS Fargate, Google Cloud Run), which run your image without you managing hosts. Podman offers a daemonless, rootless Docker-compatible CLI; Jib and Cloud Native Buildpacks build images for Java apps without a Dockerfile ([[c14-jib-buildpacks]]).

## Common mistakes

> [!MISTAKE] Treating a container like a small server
> SSH-ing in, installing packages with `apt` and editing config in a running container produces a snowflake that disappears on the next restart. Change the Dockerfile or the configuration and deploy a new container instead.

- **Confusing image and container.** An image is the template; `docker rmi` removes images, `docker rm` removes containers. Changes inside a container never change its image.
- **Binding the app to `127.0.0.1` inside the container.** The published port forwards to the container's network interface, not its loopback; listen on `0.0.0.0`.
- **Assuming containers are as isolated as VMs.** They share a kernel; do not run untrusted code with only container isolation.
- **Mounting `/var/run/docker.sock` into an app container.** That grants root on the host to the app.
- **Building per environment.** Use one image and vary configuration.

## Interview perspective

> [!INTERVIEW] "Is a container a lightweight VM?"
> No. A VM virtualises hardware and runs its own kernel; a container is a process on the host kernel, isolated by namespaces and limited by cgroups, with a root filesystem from an image. A strong answer then gives the consequences: fast start-up and high density, but a shared kernel means weaker isolation, which is why untrusted workloads use microVMs such as Firecracker.

Other questions that come up:

- **"What happens when you run `docker run nginx`?"** CLI calls the daemon's API; the daemon pulls missing layers, creates a writable layer and network namespace, and containerd/runc start the entrypoint as PID 1.
- **"Difference between `docker stop` and `docker kill`?"** `SIGTERM` with a grace period versus immediate `SIGKILL`.
- **"How does Docker help CI/CD?"** One immutable artifact built once, tested, and promoted with environment-specific config; rollbacks by redeploying an older image.
- **"Why is Docker socket access dangerous?"** The daemon runs as root and will start any container you ask for, including one that mounts the host filesystem.

## Practice

1. Containerise any Spring Boot app with the Dockerfile above. Run two containers from the same image on host ports 8081 and 8082 with different `SPRING_PROFILES_ACTIVE` values and confirm both respond.
2. Write a file inside a running container with `docker exec`, then `docker rm -f` and recreate it. Where did the file go? Repeat with a named volume.
3. Run `docker run --rm --memory 64m eclipse-temurin:21-jre java -XX:+PrintFlagsFinal -version | grep MaxHeapSize` and explain the value.
4. Use `docker top` and `ps` on the host to find the host PID of a container's PID 1.
5. List three challenges from this lesson your team (or a project you know) has hit and the fix for each.

```quiz
Q: Why does a container usually start much faster than a virtual machine?
- [ ] Container images are compressed more efficiently
- [x] Starting a container starts a process on an already running kernel; a VM must boot its own operating system
- [ ] Containers skip loading the application's libraries
- [ ] Docker keeps every container pre-started in memory
> A container is a host process with namespaces and cgroups, so there is no kernel or OS to boot. Image compression affects pulls, not start-up, and the application inside still loads its libraries and initialises normally — a Spring Boot app still needs its few seconds.
```

```quiz
Q: A developer adds `-v /var/run/docker.sock:/var/run/docker.sock` to an application container "to let it check other containers". What is the main risk?
- [ ] The container will use more memory
- [ ] Docker will stop accepting commands from the host
- [x] Anyone who controls the app can ask the root daemon to start a container that mounts the host filesystem, which amounts to root on the host
- [ ] Nothing, because the socket is read-only inside a container
> The socket is the daemon's full API, and the daemon runs as root. A compromised app can create a privileged container with `/` mounted and take over the host. A bind mount is read-write unless you add `:ro`, and even read-only socket files still allow API calls.
```

```quiz
Q: What is the role of containerd and runc in Docker's architecture?
- [ ] They are the command-line tools users type to build images
- [ ] They store images in Docker Hub
- [x] dockerd delegates container lifecycle to containerd, which uses runc to create namespaces and cgroups and start the process
- [ ] They replace the Linux kernel inside each container
> The `docker` CLI is only a client; `dockerd` handles the API and images; containerd supervises containers; runc is the low-level OCI runtime that actually sets up isolation and execs PID 1. No component brings its own kernel — all containers share the host's.
```

## Quick revision {#quick-revision}

- Container = Linux process + namespaces (pid, net, mount, uts, ipc, user) + cgroups (CPU, memory, pids) + root filesystem from image layers (overlay2) with a writable top layer.
- Image = immutable template (layers + config); container = running instance; registry = image store. OCI standardises images and runtimes.
- Docker = CLI, Engine (`dockerd`), Dockerfile, Compose, Desktop (Linux VM on Mac/Windows), Hub.
- VM: own kernel, hypervisor isolation, slow boot, GBs. Container: shared kernel, fast start, MBs, weaker isolation. Production containers usually run inside VMs; untrusted code uses microVMs.
- Architecture: CLI → REST over `/var/run/docker.sock` → `dockerd` → containerd → shim + runc. Socket access = root. Kubernetes uses containerd/CRI-O directly.
- Commands: `build -t`, `images`, `pull`, `tag`, `push`, `run -d --name -p -e -v --rm -it`, `ps -a`, `logs -f`, `exec -it`, `inspect`, `stats`, `stop` (TERM then KILL), `kill`, `rm`, `rmi`, `system df/prune`.
- DevOps: build once, promote the same image by digest, vary config by env; disposable test environments; deploy by replacing containers; rollback by running the old image.
- Team challenges: lost state, fat images, unpinned tags, arm64 vs amd64, PID 1 signals, root user, secrets in layers, JVM memory limits, Docker Desktop performance, shell-less images.

## Key takeaways {#key-takeaways}

- A container is not a small VM: it is an isolated, resource-limited process sharing the host kernel, which makes it fast and dense but less isolated.
- Images are the immutable template and the unit of delivery; containers are disposable instances of them.
- The Docker CLI is a thin client; the root-owned daemon, containerd and runc do the work, so access to the daemon's socket is access to the host.
- The DevOps value of Docker is one artifact built once and promoted unchanged, configured per environment and replaced rather than patched.
- Most Docker trouble in teams comes from treating containers like servers: storing state inside them, running as root, ignoring signals, baking in secrets, and letting images grow.
