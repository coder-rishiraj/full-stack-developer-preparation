---
summary: Kubernetes runs many copies of your container images across a cluster of machines and keeps them in the state you declared, restarting, rescheduling and rolling them out for you. You will learn why orchestration exists, the core objects (Pods, Deployments, Services, Ingress), how Kubernetes divides work with Docker, how rolling updates and probes keep a service available, and the practices that make a cluster safe to run in production.
difficulty: intermediate
minutes: 60
objectives:
  - Explain what problems a container orchestrator solves that a single Docker host cannot
  - Describe Pods, Deployments, Services, Ingress, ConfigMaps and Secrets and how they connect
  - Compare the responsibilities of Docker (building and running images) and Kubernetes (scheduling and healing them)
  - Trace a rolling update and explain how readiness, liveness and startup probes affect it
  - Design a production-ready Deployment with resource requests, probes, a pinned image digest and least-privilege access
  - Contrast Kubernetes with Docker Swarm and with managed alternatives such as ECS
---

## Introduction

Suppose your team has packaged a Spring Boot checkout service as a Docker image. On a laptop, `docker run` starts it in a second. Production is different. You need three copies so one crash does not take checkout offline. Those copies must be spread over several machines so one machine dying does not kill all three. When Black Friday traffic arrives you want ten copies, and when it leaves you want three again. When you ship version 2, you want to replace copies one at a time without dropping a single request, and if version 2 is broken you want to go back. Other services need one stable address for "checkout" even though the individual copies come and go with new IP addresses.

You could script all of this yourself around `docker run` and SSH. Teams did, and the scripts grew into fragile, half-finished schedulers. **Kubernetes** (often written **K8s**) is the widely adopted, open-source answer: a **container orchestrator** that runs your containers across a **cluster** of machines and continuously works to keep reality matching the state you declared.

The key idea is **declarative desired state**. You do not tell Kubernetes "start a container on node 3". You submit a description — "I want three replicas of image `checkout@sha256:…`, each with 500 millicores of CPU, reachable as `checkout`" — and Kubernetes' **controllers** compare that description with what is actually running, then act to close the gap. If a node dies at 3 a.m., the gap reappears and the controllers fix it without anyone being paged.

For a backend engineer, Kubernetes is where your service actually lives in many companies. Even if a platform team runs the cluster, you will write or review the YAML that deploys your service, choose its health endpoints, set its resource limits and debug why a rollout is stuck.

## Before you start

- [[c14-containers]] — what a container and an image are; Kubernetes runs images, it does not build them.
- [[c14-dockerfile]] — how an image is built; a bad image stays bad no matter how well it is orchestrated.
- [[c14-cicd]] — the pipeline that builds the image Kubernetes will deploy.
- Basic HTTP and DNS: a service listens on a port and is found by a hostname.

## The intuition

Think of a thermostat. You set 21 °C. The thermostat does not run a fixed script of "heat for 20 minutes". It measures the room, compares it to 21 °C and switches the heating on or off, forever. Open a window and it reacts; close it and it reacts again. The set point is your **desired state**; the thermostat loop is a **controller**; the room is the **actual state**.

Kubernetes is a building full of thermostats. One watches "how many checkout Pods are running" against "how many should be". Another watches "which Pods are ready" against "which addresses the `checkout` Service should send traffic to". Another watches nodes and marks them unhealthy if they stop reporting. Each controller is small and does one job; together they produce self-healing behaviour.

The analogy stops working in one way: a thermostat reacts instantly to a single number, while Kubernetes controllers work on many objects and act through each other. Changing a Deployment's image does not directly replace containers; it causes the Deployment controller to create a new ReplicaSet, which causes the scheduler to place new Pods, which causes the kubelet on a node to start containers. Understanding this chain is what lets you debug a stuck rollout.

## Why container orchestration {#c14-k8s-why-orchestration}

**Container orchestration** is the automated management of many containers across many machines: deciding where each runs, keeping the right number running, connecting them to each other, and replacing them safely. It exists because a container runtime such as Docker answers only the single-machine question "run this image here", and production needs answers to several harder questions.

The first is **placement** (scheduling). A cluster has, say, ten nodes with different amounts of free CPU and memory. Each new container needs a node with enough room, ideally not the same node as its siblings so that one hardware failure does not take out every replica. Doing this by hand for hundreds of containers is impossible to keep correct as things change.

The second is **keeping the count right** (self-healing). Containers crash because of bugs, out-of-memory kills or a node losing power. A single host with `docker run --restart=always` can restart a crashed container on *that* host, but if the host itself is gone nothing restarts anywhere. An orchestrator notices that only two of three replicas exist and creates the third on a healthy node.

The third is **finding each other** (service discovery and load balancing). Every replacement container gets a new IP address. Callers need a stable name that always points at the currently healthy replicas and spreads requests over them.

The fourth is **changing versions safely** (rollouts and rollback). Replacing all copies at once causes downtime; replacing them one at a time by hand is slow and error-prone. An orchestrator replaces them gradually, waits until each new copy is healthy, and can reverse the process.

The fifth is **scaling**: adding replicas when load rises and removing them when it falls, possibly automatically from a metric such as CPU or queue length.

Around these sit configuration (giving each environment different settings without rebuilding the image), secrets (passwords and keys delivered at runtime), and storage (volumes that outlive a single container).

A concrete before-and-after makes the value plain. Before: a deploy script SSHes to three servers in turn, runs `docker pull` and `docker run`, and an engineer watches logs. One server is slow; the script times out halfway; two servers run v2 and one runs v1, and nobody notices for a day. After: the engineer changes one image reference and applies it. Kubernetes starts one v2 Pod, waits for its readiness check, shifts traffic, removes one v1 Pod, and repeats. If v2 never becomes ready, the rollout stops with v1 still serving, and `kubectl rollout status` reports the problem.

Orchestration is not free. Kubernetes adds a control plane to run (or pay a cloud provider to run), a large vocabulary, and new failure modes such as mis-set probes. That is why the right answer for one small app on one VM may be Docker Compose or a managed service like [[c14-ecs]], and why the trade-offs section below matters.

## How a cluster is built

A Kubernetes cluster has two halves.

The **control plane** holds the desired state and makes decisions. Its main parts are the **API server** (the only component everyone talks to; `kubectl` sends it HTTP requests), **etcd** (a consistent key-value store holding every object), the **scheduler** (picks a node for each new Pod), and the **controller manager** (runs the reconciliation loops for Deployments, ReplicaSets, nodes and more). Managed offerings such as [[c15-eks]] run the control plane for you.

The **worker nodes** run your workloads. Each runs a **kubelet** (an agent that receives "this Pod belongs on you" and makes the container runtime start it), a **container runtime** such as containerd or CRI-O, and usually **kube-proxy** or an equivalent networking component that implements Services.

```mermaid title="Applying a Deployment: who does what"
sequenceDiagram
    participant U as kubectl
    participant A as API server
    participant E as etcd
    participant C as Deployment and ReplicaSet controllers
    participant S as Scheduler
    participant K as kubelet on node-2
    U->>A: apply Deployment (replicas 3)
    A->>E: store desired state
    C->>A: watch sees new Deployment, create ReplicaSet and 3 Pods
    S->>A: watch sees unscheduled Pods, bind each to a node
    K->>A: watch sees Pod bound to node-2
    K->>K: pull image, start container, run probes
    K->>A: report Pod status Ready
```

Notice that no component calls another directly to say "do this". Every component **watches** the API server for objects it cares about and writes its results back. That is why the system tolerates failures: if the scheduler restarts, it simply re-reads which Pods are still unscheduled.

## Pods, Deployments, Services and Ingress {#c14-k8s-components}

Kubernetes models everything as **objects**: records with a `kind`, metadata such as a name and labels, a `spec` (what you want) and a `status` (what exists). Four kinds carry most web services: Pods run code, Deployments manage Pods, Services give them a stable address, and Ingress routes outside HTTP traffic to Services. ConfigMaps and Secrets supply configuration.

### Pod

A **Pod** is the smallest thing Kubernetes schedules: one or more containers that always run together on the same node, share one network identity (one IP address, so they talk over `localhost`) and can share volumes. Most Pods hold a single application container. Extra containers are used for helpers that must sit right next to the app — a log shipper, a service-mesh proxy (a **sidecar**) — or for an **init container** that runs to completion before the app starts, for example to wait for a database migration.

Pods are **disposable**. When a Pod dies it is not resurrected; a new Pod with a new name and IP replaces it. That is why you almost never create Pods directly: nothing would replace them. You create a controller that creates Pods.

### Deployment and ReplicaSet

A **Deployment** declares "keep N identical Pods built from this template running, and when the template changes, roll from old to new gradually". Under the hood a Deployment owns **ReplicaSets**; each ReplicaSet keeps a fixed number of Pods for one version of the template. An image change creates a new ReplicaSet, which scales up while the old one scales down. The old ReplicaSet is kept at zero replicas so `kubectl rollout undo` can scale it back up.

**Labels** and **selectors** tie these together. Pods carry labels such as `app: checkout`; the Deployment's selector says "the Pods I manage are those with `app: checkout`". Services use the same mechanism, which is why getting labels consistent matters.

Deployments suit **stateless** services, where any replica can serve any request. Databases and other workloads that need a stable identity and their own disk use a **StatefulSet**; per-node agents use a **DaemonSet**; run-to-completion work uses a **Job** or **CronJob**.

### Service

A **Service** gives a changing set of Pods one stable virtual IP and DNS name. A Service named `checkout` in namespace `shop` is reachable inside the cluster as `checkout.shop.svc.cluster.local` (or just `checkout` from the same namespace). Its selector picks the Pods; Kubernetes keeps a list of the *ready* Pod IPs (stored as **EndpointSlices**) and the node networking layer spreads connections across them.

Service types differ in how far they are exposed. **ClusterIP** (the default) is reachable only inside the cluster — right for internal APIs. **NodePort** opens a port on every node. **LoadBalancer** asks the cloud provider to create an external load balancer in front of the Service. A Service balances *connections*, not individual HTTP requests, so long-lived connections (HTTP/2, gRPC) can stick to one Pod.

### Ingress

An **Ingress** describes HTTP routing from outside the cluster: "requests for `shop.example.com/api/checkout` go to Service `checkout` port 80, using this TLS certificate". An Ingress object does nothing on its own; an **ingress controller** (for example ingress-nginx, or the AWS Load Balancer Controller, which creates an Application Load Balancer) reads it and configures a real proxy. The newer **Gateway API** (v1.0 released in 2023) is the official successor that splits routing into `Gateway` and `HTTPRoute` objects with clearer ownership; new clusters increasingly use it, but Ingress remains widely deployed.

### ConfigMap and Secret

A **ConfigMap** holds non-sensitive configuration (feature flags, URLs); a **Secret** holds sensitive values (passwords, tokens). Both can be injected as environment variables or mounted as files, so one image runs in every environment. A Secret is only base64-*encoded* in the API, not encrypted; protection comes from enabling encryption at rest for etcd, restricting who may read Secrets via RBAC, and often syncing values from an external store such as [[c15-secrets-manager]].

### Putting them together

```yaml title="checkout.yaml"
apiVersion: apps/v1
kind: Deployment
metadata:
  name: checkout
  namespace: shop
spec:
  replicas: 3
  selector:
    matchLabels:
      app: checkout
  template:
    metadata:
      labels:
        app: checkout
    spec:
      containers:
        - name: app
          image: registry.example.com/checkout@sha256:4f1c0e…   # digest from CI
          ports:
            - containerPort: 8080
          envFrom:
            - configMapRef:
                name: checkout-config
          env:
            - name: DB_PASSWORD
              valueFrom:
                secretKeyRef:
                  name: checkout-db
                  key: password
---
apiVersion: v1
kind: Service
metadata:
  name: checkout
  namespace: shop
spec:
  selector:
    app: checkout
  ports:
    - port: 80
      targetPort: 8080
---
apiVersion: networking.k8s.io/v1
kind: Ingress
metadata:
  name: shop
  namespace: shop
spec:
  tls:
    - hosts: [shop.example.com]
      secretName: shop-tls
  rules:
    - host: shop.example.com
      http:
        paths:
          - path: /api/checkout
            pathType: Prefix
            backend:
              service:
                name: checkout
                port:
                  number: 80
```

(The digest is shortened here for readability; a real one is 64 hex characters.) Reading it as a request path: a browser calls `https://shop.example.com/api/checkout`; the ingress controller terminates TLS and forwards to Service `checkout` on port 80; the Service picks one ready Pod and forwards to its port 8080; the Spring Boot app answers. The Pods read their settings from `checkout-config` and their database password from `checkout-db`.

```mermaid title="Request path through Kubernetes objects"
flowchart LR
    B["Browser"] --> I["Ingress controller (TLS)"]
    I --> S["Service checkout (ClusterIP)"]
    S --> P1["Pod checkout-a"]
    S --> P2["Pod checkout-b"]
    S --> P3["Pod checkout-c"]
    D["Deployment checkout"] -.manages.-> R["ReplicaSet v1"]
    R -.owns.-> P1
    R -.owns.-> P2
    R -.owns.-> P3
```

## Docker vs Kubernetes responsibilities {#c14-docker-vs-kubernetes}

"Docker or Kubernetes?" is a common question with a misleading premise: they mostly do different jobs. **Docker** is a toolset for *building* container images and *running* containers on one machine. **Kubernetes** *orchestrates* already-built images across many machines. A typical pipeline uses both: Docker (or a compatible builder such as BuildKit, Buildah or Jib) turns your code and Dockerfile into an image in CI, pushes it to a registry, and Kubernetes pulls that image and runs many copies of it.

| Concern | Docker | Kubernetes |
|---|---|---|
| Primary job | Build images; run containers on one host | Schedule, scale, connect and heal containers across a cluster |
| Unit you work with | Image, container, Compose service | Pod, Deployment, Service |
| Scope | One machine (Compose: one machine, several containers) | Many nodes |
| Failure handling | Restart policy on the same host | Reschedule on healthy nodes, replace failed Pods |
| Networking | Bridge networks, published ports | Cluster-wide Pod network, Services, Ingress |
| Updates | Stop old container, start new | Rolling update gated by probes, rollback |
| Typical home | Developer laptop, CI, single-host stacks | Production and shared staging clusters |

A common confusion comes from the 2020 announcement that Kubernetes was deprecating "Docker support". What was removed (in Kubernetes 1.24, 2022) was **dockershim**, an adapter that let the kubelet use Docker Engine as its runtime. Nodes now use runtimes that speak the Container Runtime Interface directly, such as containerd (which Docker itself uses internally). Images built with Docker are standard **OCI images**, so they run unchanged. Nothing about your Dockerfile or `docker build` changed.

The responsibilities also split along *who owns what quality*. The image decides what is inside the container: the base OS, the JDK version, whether it runs as root, how big it is, how fast the app starts. Kubernetes decides where it runs, how many copies, how it is reached, and when it is replaced. Kubernetes cannot fix a 2 GB image that takes 90 seconds to start or a container running as root; it can only schedule it. This is why the notes for this topic warn against treating Kubernetes as a substitute for a good [[c14-dockerfile]].

Docker Compose sits between the two. It describes several containers on one host and is excellent for local development and integration tests. It is not production orchestration: it has no multi-node scheduling and no rescheduling when the host fails.

## Rolling updates, probes and self-healing {#c14-k8s-rolling-updates}

A **rolling update** replaces the Pods of a Deployment a few at a time so the service keeps answering throughout. **Probes** are the health checks that tell Kubernetes when a new Pod is actually able to serve and when a running Pod is broken. **Self-healing** is the combined effect: controllers replace what has failed without human action. These three ideas only work together; a rolling update without probes happily routes traffic to Pods that have not finished starting.

### How a rolling update proceeds

The default Deployment strategy is `RollingUpdate`, controlled by two settings. **`maxSurge`** is how many Pods above the desired count may exist during the update; **`maxUnavailable`** is how many below the desired count are tolerated. Both default to 25% (rounded up for surge, down for unavailable). With `replicas: 4` and the defaults, Kubernetes may run up to 5 Pods and must keep at least 3 available.

Here is a trace with `replicas: 3`, `maxSurge: 1`, `maxUnavailable: 0` — a common "never drop capacity" choice:

| Step | Old ReplicaSet (v1) | New ReplicaSet (v2) | Ready serving traffic |
|---|---|---|---|
| Start | 3 ready | 0 | 3 × v1 |
| 1 | 3 ready | 1 starting | 3 × v1 |
| 2 | 3 ready | 1 ready | 3 × v1 + 1 × v2 |
| 3 | 2 ready | 1 ready, 1 starting | 2 × v1 + 1 × v2 |
| 4 | 2 ready | 2 ready | 2 × v1 + 2 × v2 |
| 5 | 1 ready | 2 ready, 1 starting | 1 × v1 + 2 × v2 |
| 6 | 0 | 3 ready | 3 × v2 |

The crucial point is the word *ready*. The controller only removes an old Pod after a new one passes its readiness probe. If v2 crashes on startup, step 2 never happens: the rollout stalls with 3 healthy v1 Pods still serving, and after `progressDeadlineSeconds` (default 600) the Deployment reports `ProgressDeadlineExceeded`. It does *not* roll back by itself; you (or your pipeline) run `kubectl rollout undo deployment/checkout`. During the update both versions serve simultaneously, so v2 must be compatible with v1's API and database schema.

The alternative `Recreate` strategy kills all old Pods before starting new ones — downtime, but useful when two versions must never run together. Blue/green and canary releases are built on top, with tools such as Argo Rollouts or a service mesh.

### The three probes

The kubelet runs probes against each container, as an HTTP GET, a TCP connect, a command, or a gRPC health check.

A **readiness probe** answers "should this Pod receive traffic now?". While it fails, the Pod is removed from its Services' endpoints but *not* restarted. Use it for warming up, and for temporarily shedding load. A Pod that is not ready also does not count as available for a rolling update.

A **liveness probe** answers "is this container stuck beyond recovery?". When it fails `failureThreshold` times in a row, the kubelet **kills and restarts** the container. Use it for deadlocks and hung event loops — conditions a restart actually fixes.

A **startup probe** answers "has the app finished starting?". Until it succeeds, liveness and readiness probes are not run. This protects slow-starting apps (a large Spring context, cache warm-up) from being killed by liveness before they ever come up.

Spring Boot Actuator exposes matching endpoints: `/actuator/health/liveness` and `/actuator/health/readiness`, enabled automatically when the app detects it is running on Kubernetes (Spring Boot 2.3 and later).

```yaml title="Probe and resource section of the checkout container"
          startupProbe:
            httpGet: { path: /actuator/health/liveness, port: 8080 }
            periodSeconds: 5
            failureThreshold: 30      # up to 150 s to start
          readinessProbe:
            httpGet: { path: /actuator/health/readiness, port: 8080 }
            periodSeconds: 5
          livenessProbe:
            httpGet: { path: /actuator/health/liveness, port: 8080 }
            periodSeconds: 10
            failureThreshold: 3
          resources:
            requests: { cpu: "500m", memory: "768Mi" }
            limits:   { memory: "768Mi" }
```

A frequent and serious mistake is to make the liveness probe check a dependency — for example, failing liveness when the database is down. When the database blips, every Pod fails liveness, every Pod restarts, and a short database outage becomes a full service outage plus a slow cold start. Dependency checks belong, if anywhere, in readiness; liveness should check only the process itself.

### Self-healing in practice

Several controllers combine to heal. If a container exits or fails liveness, the kubelet restarts it in place with exponential back-off; a container that keeps failing shows `CrashLoopBackOff`. If a Pod is deleted or its node stops reporting, the ReplicaSet sees fewer Pods than desired and creates replacements, which the scheduler puts on healthy nodes (after the node is marked unreachable — about five minutes by default before Pods on it are evicted). If a Pod fails readiness, it is quietly taken out of load balancing until it recovers.

Planned disruptions such as node upgrades are handled by **PodDisruptionBudgets** (PDBs). A PDB such as `minAvailable: 2` for `app: checkout` makes `kubectl drain` wait rather than evict a Pod that would drop the service below two ready replicas. Without one, a cluster upgrade can drain the nodes holding all your replicas in quick succession.

Self-healing is not magic. It cannot fix a bug that crashes every replica, a missing Secret, or a full database; it can only keep restarting. Its job is to remove the human from the *common* failures — a lost node, a crashed process — so humans can focus on the rare ones.

## Scaling

The **Horizontal Pod Autoscaler (HPA)** changes a Deployment's replica count based on metrics. With `autoscaling/v2`, a target such as "average CPU utilisation 70% of requests" means: if Pods average 140% of their CPU request, roughly double the replicas. CPU utilisation is calculated against **requests**, so an HPA does not work sensibly on Pods without CPU requests. For work driven by queues (Kafka lag, SQS depth), **KEDA** feeds those metrics to an HPA and can also scale to zero. Adding Pods only helps if the cluster has room; a **cluster autoscaler** (or Karpenter on AWS) adds nodes when Pods are pending for lack of capacity.

**Resource requests and limits** underlie both scheduling and scaling. The scheduler places Pods using *requests* (reserved capacity). *Limits* cap usage: a container over its CPU limit is throttled; one over its memory limit is killed (`OOMKilled`). For JVM services, set the memory limit with room above the heap — the JVM since 10 sizes its default heap from the container's memory limit (25% by default, tunable with `-XX:MaxRAMPercentage`), and metaspace, thread stacks and direct buffers live outside the heap.

## DevOps best practices on Kubernetes {#c14-k8s-devops-practices}

Running a service on Kubernetes well is less about knowing every object and more about a handful of habits that make deployments predictable, reversible and safe. These practices connect Kubernetes to the rest of the delivery pipeline described in [[c14-cicd]].

**Build once, promote the same digest.** CI builds the image once and records its content digest (`sha256:…`). Staging and production deploy *that digest*, not a rebuilt image and not a mutable tag such as `:latest` or `:v2`. A tag can be moved to point at different bytes; a digest cannot. Pinning the digest means what you tested is exactly what runs, and rollback means pointing at the previous digest.

**Keep manifests in Git and apply them from automation.** Hand-run `kubectl edit` in production creates changes nobody can review or reproduce. Store manifests (plain YAML, Kustomize overlays or Helm charts) in a repository; the pipeline applies them, or a **GitOps** controller such as Argo CD or Flux continuously syncs the cluster to the repository. Then the cluster's state is reviewable in pull requests, and drift is detected automatically.

**Gate traffic with probes, and wire the pipeline to rollout status.** A deploy step should run `kubectl rollout status --timeout=…` and fail (and roll back) if the rollout does not complete, so a broken release blocks the pipeline instead of passing silently.

**Set resource requests and limits on every container.** Without requests the scheduler packs Pods blindly and the HPA cannot compute utilisation; without memory limits one leaking Pod can starve its neighbours on the node (the "noisy neighbour" problem). Namespaces with `ResourceQuota` and `LimitRange` stop one team from consuming the cluster.

**Apply least privilege.** **RBAC** (Role-Based Access Control) grants users and service accounts only the verbs they need on the resources they need; a CI service account that deploys to `shop` should not be able to read Secrets in `payments`. **NetworkPolicy** restricts which Pods may talk to which (it requires a network plugin that enforces it, such as Calico or Cilium). Run containers as non-root with a read-only root filesystem where possible, and enforce baseline rules with Pod Security Admission (`restricted` or `baseline` profiles).

**Treat secrets carefully.** Enable encryption at rest, restrict `get`/`list` on Secrets, mount them with tight file permissions rather than world-readable, and prefer syncing from a managed secret store over committing them to Git.

**Scan and sign images.** Fail the pipeline on critical vulnerabilities, and optionally admit only signed images.

**Observe everything.** Export application metrics (Micrometer to Prometheus), cluster state metrics (kube-state-metrics: desired vs available replicas, restarts) and logs to a central store, and alert on symptoms such as rising error rate and Pods in `CrashLoopBackOff`. See [[c14-monitoring-logging]].

**Use PodDisruptionBudgets and spread replicas** across nodes and availability zones with topology spread constraints, so routine maintenance and a single zone failure do not take the service down.

A short "definition of production-ready" for a Deployment therefore reads: pinned digest, startup/readiness/liveness probes that check the right things, requests and memory limits, non-root security context, Secrets from a protected source, a PDB, at least two replicas spread across zones, and a pipeline that waits for rollout status.

## Docker Swarm (legacy contrast) {#c14-docker-swarm}

**Docker Swarm** (properly, **swarm mode**) is the orchestrator built into Docker Engine. Running `docker swarm init` turns a Docker host into a manager; other hosts join as workers; and you declare **services** with a replica count that Swarm keeps running across the nodes. It is worth knowing mainly as a contrast that shows which design choices made Kubernetes win.

```bash title="A Swarm service in three commands"
docker swarm init
docker service create --name checkout --replicas 3 -p 80:8080 registry.example.com/checkout:1.4.2
docker service update --image registry.example.com/checkout:1.5.0 --update-parallelism 1 checkout
```

Swarm covers the core orchestration needs: scheduling replicas across nodes, restarting failed tasks, rolling updates with configurable parallelism and delay, an overlay network across hosts, built-in DNS-based service discovery, a **routing mesh** that accepts traffic on a published port on any node and forwards it to a replica, and encrypted secrets. It also reuses the Compose file format via `docker stack deploy`, so a team already using Compose can move to a multi-host setup quickly.

Its appeal is simplicity: one binary you already have, a few concepts, minutes to a working cluster. Its limits appear at scale and in ecosystem. Kubernetes has a richer object model (separate Deployments, StatefulSets, Jobs, DaemonSets), extensibility through custom resources and operators, finer-grained probes and autoscaling, RBAC, network policies, and — most decisively — every major cloud offers managed Kubernetes and most infrastructure tooling (ingress controllers, service meshes, GitOps tools, monitoring) targets Kubernetes first. After Mirantis acquired Docker's enterprise business in 2019, investment and community momentum moved overwhelmingly to Kubernetes.

Swarm mode is still part of Docker Engine and still works, so you may meet it in existing small deployments. For new production platforms it is rarely chosen; the realistic options are managed Kubernetes or a simpler managed container service such as [[c14-ecs]]. In interviews, Swarm is a useful foil: being able to say *why* the industry standardised on Kubernetes (extensibility, ecosystem, managed offerings) shows you understand orchestration rather than just one tool.

## In real systems

A typical company runs one or more managed clusters per environment (for example EKS in AWS), with namespaces per team or service. Developers own a Helm chart or Kustomize directory beside their service code; a CI pipeline builds and scans the image, pushes it to a registry such as [[c15-ecr-registry]], and updates the image digest in a GitOps repository, which Argo CD applies. Ingress is handled by a cloud load balancer controller, TLS certificates by cert-manager, secrets by an operator syncing from a cloud secret store, and scaling by HPA plus a node autoscaler. LLM inference gateways and background workers are deployed the same way, often with KEDA scaling workers on queue depth and GPU nodes in a separate node pool.

## Trade-offs and alternatives

Kubernetes gives you a single, declarative, vendor-neutral way to deploy, scale and heal services, plus an enormous ecosystem. The costs are real: a steep learning curve, many moving parts to upgrade and secure, and an operations burden that small teams may not be able to carry even with a managed control plane.

| Option | Choose when | Avoid when |
|---|---|---|
| Kubernetes (EKS, GKE, AKS) | Many services, need portability, custom controllers, a platform team | One small app; no one to own cluster upgrades |
| ECS / Fargate | AWS-only, want orchestration with less to operate | Need Kubernetes ecosystem tools or multi-cloud |
| Docker Compose | Local dev, CI integration tests, single-host tools | Production high availability |
| Docker Swarm | Existing small Swarm setups | Greenfield production platforms |
| Serverless (Lambda, Cloud Run) | Spiky, request-driven workloads | Long-running, stateful or latency-critical services |

## Common mistakes

- **No readiness probe on a slow-starting app.** Traffic reaches Pods before Spring has started, producing errors during every deploy. Add a readiness probe (and a startup probe for slow starts).
- **Liveness probe checks dependencies or is too aggressive.** Pods restart in a loop during a database blip or under load. Liveness should check only the process, with generous thresholds.
- **No resource requests or limits.** Pods are packed badly, HPA cannot work, and one leak starves neighbours. Set requests on every container and a memory limit.
- **Deploying `:latest`.** Different nodes may pull different images, and rollback is ambiguous. Deploy immutable digests.
- **Believing Kubernetes replaces Docker.** Kubernetes runs images; you still need a well-built image.
- **Assuming Secrets are encrypted.** They are base64 encoded; protect them with encryption at rest and RBAC.
- **Single replica plus no PDB.** Any node drain causes downtime. Run at least two replicas and a PDB.

## Interview perspective

**"Pod vs Deployment?"** A Pod is the unit that runs containers and is disposable; a Deployment declares how many Pods of a template should exist and manages rolling updates and rollback through ReplicaSets.

**"Readiness vs liveness?"** Readiness failing removes the Pod from Service endpoints without restarting it; liveness failing restarts the container. Strong answers add the startup probe and the warning about dependency checks in liveness.

**"Docker vs Kubernetes?"** Docker builds and runs images on a host; Kubernetes schedules and heals them across a cluster. Mention dockershim's removal does not affect Docker-built images.

**"How would you scale workers that consume a queue?"** HPA on an external metric via KEDA (Kafka lag, SQS depth), with node autoscaling for capacity; a strong answer notes scale-to-zero and graceful shutdown so in-flight messages are not lost.

**"When would you choose ECS over EKS?"** AWS-only, small team, simpler operations — see [[c14-ecs-vs-eks]].

## Practice

1. Write a Deployment, Service and Ingress for a service `catalog` on port 8080 with 2 replicas, readiness and liveness probes, and CPU/memory requests.
2. With `replicas: 4`, `maxSurge: 25%`, `maxUnavailable: 25%`, how many Pods may exist and how many must be available during a rollout? (Answer: at most 5 total, at least 3 available.)
3. A rollout is stuck with one new Pod in `CrashLoopBackOff`. List the commands you would use to diagnose it (`kubectl rollout status`, `kubectl describe pod`, `kubectl logs --previous`) and how you would roll back.
4. Explain why failing liveness when Redis is unreachable could turn a 30-second Redis restart into a long outage.

```quiz
Q: A new Pod's readiness probe never passes during a rolling update with maxUnavailable 0. What happens?
- [ ] Kubernetes automatically rolls back to the previous ReplicaSet
- [x] The rollout stalls with the old Pods still serving, and eventually reports a progress-deadline failure
- [ ] The old Pods are deleted anyway and the service goes down
- [ ] The liveness probe is skipped and the Pod is marked ready
> Old Pods are removed only as new Pods become ready, so with maxUnavailable 0 capacity is preserved and the rollout simply stops. Kubernetes reports `ProgressDeadlineExceeded` but does not roll back on its own; you or the pipeline run `kubectl rollout undo`.
```

```quiz
Q: Which statement about Docker and Kubernetes is correct?
- [ ] Kubernetes 1.24 stopped running images built with Docker
- [ ] Kubernetes builds images from Dockerfiles on each node
- [x] Docker-built images are OCI images that Kubernetes runs through runtimes like containerd
- [ ] Docker Compose provides the same multi-node failover as Kubernetes
> Kubernetes 1.24 removed dockershim, the adapter for using Docker Engine as the node runtime, not support for Docker-built images. Kubernetes never builds images, and Compose runs on a single host.
```

```quiz
Q: What happens when a container's liveness probe fails repeatedly?
- [ ] The Pod is removed from the Service but left running
- [x] The kubelet kills and restarts the container
- [ ] The node is drained
- [ ] The Deployment scales up by one replica
> Removal from Service endpoints without a restart is what readiness does. Liveness failure means "stuck", so the kubelet restarts the container, with back-off if it keeps failing.
```

## Quick revision {#quick-revision}

- Kubernetes = declarative desired state + controllers that reconcile actual state.
- Control plane: API server, etcd, scheduler, controller manager. Nodes: kubelet, container runtime, kube-proxy.
- Pod = co-scheduled containers sharing IP and volumes; disposable. Deployment → ReplicaSets → Pods.
- Service = stable virtual IP/DNS over ready Pods (ClusterIP, NodePort, LoadBalancer). Ingress = HTTP routing/TLS via an ingress controller; Gateway API is the successor.
- ConfigMap = plain config; Secret = sensitive, only base64 unless encryption at rest is enabled.
- Docker builds and runs images on one host; Kubernetes orchestrates them across nodes. Dockershim removal (1.24) did not affect Docker-built images.
- RollingUpdate: `maxSurge` / `maxUnavailable` (default 25% each); old Pods removed only as new ones become ready; `kubectl rollout undo` to revert.
- Readiness → traffic on/off; liveness → restart; startup → delays the other two. Never check dependencies in liveness.
- HPA scales on metrics relative to requests; KEDA for queue metrics; cluster autoscaler adds nodes.
- Production baseline: digest pinning, probes, requests/limits, RBAC, NetworkPolicy, non-root, PDB, GitOps.
- Swarm: simpler built-in orchestrator; rarely chosen for greenfield.

## Key takeaways {#key-takeaways}

- Kubernetes keeps a cluster matching the state you declare, which gives scheduling, self-healing, discovery, scaling and rollouts from one model.
- Pods run containers, Deployments manage replicas and rollouts, Services give stable addresses, and Ingress brings HTTP traffic in.
- Docker packages the application; Kubernetes runs and heals many copies of it. A bad image stays bad when orchestrated.
- Correct probes are what make rolling updates zero-downtime; a wrong liveness probe can cause outages.
- Requests, limits, least-privilege access, protected secrets and pinned digests are the production baseline.
- Kubernetes is powerful but costly to operate; ECS/Fargate or Compose are better fits for smaller needs.
