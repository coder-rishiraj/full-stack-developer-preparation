---
summary: Amazon Elastic Container Service (ECS) runs and keeps alive your Docker containers on AWS. You will learn how task definitions, tasks and services fit together, how images get from your build into Amazon ECR, how rolling deployments replace containers safely, and how to choose between Fargate and the EC2 launch type.
difficulty: intermediate
minutes: 60
objectives:
  - Explain the roles of clusters, task definitions, tasks and services, and trace what a service does when a task dies
  - Write a Fargate task definition for a Spring Boot service, including task role, execution role, logs and secrets
  - Push an image to Amazon ECR and configure tag immutability, scanning and lifecycle policies
  - Trace a rolling deployment using minimum healthy and maximum percent settings
  - Choose between Fargate and the EC2 launch type for a given workload and justify the choice
---

## Introduction

You have a Spring Boot service packaged as a Docker image ([[c14-docker-images]]). On your laptop, `docker run` starts it. In production you need much more: three copies spread across data centres so one failure does not take you down, a load balancer sending traffic only to healthy copies, automatic replacement of a copy that crashes, a way to roll out version 2 without downtime, credentials for S3 that are not baked into the image, and logs that survive the container. Doing that by hand with `docker run` on a few servers is how outages happen.

A **container orchestrator** does this work for you. **Amazon Elastic Container Service (ECS)** is AWS's own orchestrator. You describe what to run (an image, CPU, memory, ports, environment) and how many copies you want; ECS places the containers on capacity, watches them, replaces failures, registers them with a load balancer, and performs rolling deployments. ECS is free in itself — you pay for the capacity the containers run on, either EC2 instances you manage or **AWS Fargate**, where AWS supplies the compute per container.

ECS is the simplest mainstream way to run long-lived containers on AWS, and many backend teams' "production" is an ECS service on Fargate behind an Application Load Balancer. This lesson covers the AWS side in depth; the DevOps-oriented companion lesson [[c14-ecs]] focuses on the pipeline that deploys to it, and [[c15-eks]] covers the Kubernetes alternative.

## Before you start

- [[c14-containers]] and [[c14-dockerfile]] — what an image and a container are, and how one is built.
- [[c15-iam]] — roles and policies; ECS uses two different roles per task.
- [[c15-vpc]] and [[c15-security-groups]] — subnets and firewall rules, which each Fargate task gets.
- [[c15-load-balancers]] — target groups and health checks, which services plug into.

## The intuition

Think of a restaurant chain. The **task definition** is the recipe card: ingredients (image), portion size (CPU and memory), how it is served (ports, environment). A **task** is one dish actually cooked from that recipe. A **service** is the standing order "always have three of these dishes on the pass": when one is dropped, the kitchen cooks another, and when the recipe changes, dishes are swapped gradually so the pass is never empty. The **cluster** is the kitchen. **Fargate** is a kitchen where AWS supplies the stoves per dish; the **EC2 launch type** is a kitchen where you own and maintain the stoves.

The analogy stops at one point: a recipe card can be edited in place, but a task definition cannot. Every change creates a new numbered **revision**, and old revisions stay available for rollback.

## Tasks, Services & Task Definitions {#c15-ecs-tasks-services}

ECS has four core objects. A **task definition** is a versioned JSON description of one or more containers that run together. A **task** is a running instance of a task definition. A **service** keeps a chosen number of tasks running and replaces them when they fail or when you deploy. A **cluster** is the named grouping of capacity in which tasks and services run.

### Task definitions

A task definition is identified by a **family** name and a revision number, such as `orders-api:14`. Registering a changed definition creates `orders-api:15`; you never edit 14. Here is a realistic one for a Spring Boot service on Fargate:

```json title="orders-api-taskdef.json"
{
  "family": "orders-api",
  "requiresCompatibilities": ["FARGATE"],
  "networkMode": "awsvpc",
  "cpu": "1024",
  "memory": "2048",
  "runtimePlatform": { "cpuArchitecture": "ARM64", "operatingSystemFamily": "LINUX" },
  "executionRoleArn": "arn:aws:iam::123456789012:role/ecsTaskExecutionRole",
  "taskRoleArn": "arn:aws:iam::123456789012:role/orders-api-task",
  "containerDefinitions": [
    {
      "name": "app",
      "image": "123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-api:1.8.2",
      "essential": true,
      "portMappings": [{ "containerPort": 8080, "protocol": "tcp" }],
      "environment": [
        { "name": "SPRING_PROFILES_ACTIVE", "value": "prod" },
        { "name": "JAVA_TOOL_OPTIONS", "value": "-XX:MaxRAMPercentage=75" }
      ],
      "secrets": [
        {
          "name": "SPRING_DATASOURCE_PASSWORD",
          "valueFrom": "arn:aws:secretsmanager:eu-west-1:123456789012:secret:orders-db-AbCdEf"
        }
      ],
      "healthCheck": {
        "command": ["CMD-SHELL", "curl -f http://localhost:8080/actuator/health || exit 1"],
        "interval": 15, "timeout": 5, "retries": 3, "startPeriod": 60
      },
      "logConfiguration": {
        "logDriver": "awslogs",
        "options": {
          "awslogs-group": "/ecs/orders-api",
          "awslogs-region": "eu-west-1",
          "awslogs-stream-prefix": "app"
        }
      }
    }
  ]
}
```

Each field answers a production question:

- **`cpu` and `memory`** at task level are the size of the task: 1024 CPU units is one vCPU, and `memory` is in MiB. On Fargate they must be one of the supported combinations (next section). `-XX:MaxRAMPercentage=75` lets the JVM use 75% of the container's memory for the heap, leaving room for metaspace, threads and native memory; without a sensible limit, a JVM can grow past the container limit and be killed with exit code 137 (out of memory).
- **`networkMode: awsvpc`** gives every task its own elastic network interface with a private IP in your VPC and its own security group. Fargate requires it.
- **`executionRoleArn`** is the role the *ECS agent* uses to start the task: pull the image from ECR, fetch the secrets listed in `secrets`, and create log streams. The AWS managed policy `AmazonECSTaskExecutionRolePolicy` covers ECR and logs; reading Secrets Manager needs an extra statement.
- **`taskRoleArn`** is the role *your application code* uses. The AWS SDK inside the container picks up its temporary credentials from a credentials endpoint ECS provides. If the service reads an S3 bucket, that permission belongs here, not in the execution role. Mixing up these two roles is the classic ECS `AccessDenied` bug.
- **`secrets`** are injected as environment variables at task start, fetched from Secrets Manager or Systems Manager Parameter Store. The plaintext never appears in the task definition. Note that a secret is read at start; rotating it requires new tasks ([[c15-secrets-runtime-inject]]).
- **`essential: true`** means that if this container stops, the whole task stops. A task can include helper (sidecar) containers, such as a log router or an observability agent, that share its network namespace and talk over `localhost`.
- **`healthCheck`** is a container-level check ECS runs inside the container; the load balancer's health check is separate.
- **`logConfiguration`** with the `awslogs` driver sends stdout and stderr to CloudWatch Logs ([[c15-cloudwatch-logs]]), so logs survive the container.

### Tasks

A task is what actually runs. You can start tasks directly with `RunTask` — useful for one-off jobs such as a database migration or a nightly batch — and they run until their essential container exits. A task moves through states: `PROVISIONING` (for Fargate, attaching the network interface), `PENDING` (pulling the image), `RUNNING`, then `DEPROVISIONING` and `STOPPED`. A stopped task records a **stopped reason** and container exit codes, which is the first thing to read when something fails: "CannotPullContainerError" (wrong image URI or missing ECR permissions on the execution role), "Essential container in task exited" with exit code 137 (out of memory or killed), "Task failed ELB health checks".

### Services

A **service** says "keep N tasks of this task definition running". If a task stops for any reason — crash, failed health check, host failure — the service scheduler starts a replacement. It also:

- spreads tasks across Availability Zones by default ([[c15-regions-azs-edge]]), so one AZ outage leaves the others serving;
- registers each task's IP and port in a load balancer **target group** and deregisters it, with connection draining, before stopping it;
- performs deployments when you point the service at a new task definition revision;
- integrates with **Application Auto Scaling** to change the desired count, for example target tracking to keep average CPU near 60%, or request count per target from the load balancer.

```mermaid title="An ECS service behind an Application Load Balancer"
flowchart TB
    U["Clients"] --> ALB["Application Load Balancer"]
    ALB --> TG["Target group (health check /actuator/health)"]
    TG --> T1["Task 1 - AZ a"]
    TG --> T2["Task 2 - AZ b"]
    TG --> T3["Task 3 - AZ c"]
    SVC["ECS service orders-api desired=3"] -.->|"starts, replaces, registers"| T1
    SVC -.-> T2
    SVC -.-> T3
    ECR["ECR image orders-api:1.8.2"] -.->|"pulled at start"| T1
```

### Rolling deployments, step by step

When you update a service to a new revision, the default **rolling update** deployment replaces tasks gradually, bounded by two settings: **`minimumHealthyPercent`** (how few healthy tasks may remain, as a percentage of desired count, rounded up) and **`maximumPercent`** (how many tasks may run in total, rounded down). For Fargate services behind a load balancer the defaults are 100% and 200%: ECS may double the fleet temporarily, but never drop below the desired count.

This simplified simulation shows how the two settings shape a deployment of four tasks. It assumes each new task passes its health checks at once; in reality ECS waits for that before stopping old tasks.

```java title="RollingDeploy.java"
public class RollingDeploy {
    static void simulate(int desired, int minHealthyPercent, int maxPercent) {
        // ECS rounds the lower bound up and the upper bound down.
        int minHealthy = (int) Math.ceil(desired * minHealthyPercent / 100.0);
        int maxRunning = (int) Math.floor(desired * maxPercent / 100.0);
        System.out.printf("desired=%d min=%d%% (%d tasks) max=%d%% (%d tasks)%n",
                desired, minHealthyPercent, minHealthy, maxPercent, maxRunning);
        int oldTasks = desired, newTasks = 0, step = 0;
        while (oldTasks > 0 || newTasks < desired) {
            step++;
            // Start as many new tasks as the upper bound allows.
            int start = Math.min(maxRunning - (oldTasks + newTasks), desired - newTasks);
            newTasks += start;
            // Assume the new tasks pass health checks; stop old tasks while
            // never dropping below the healthy minimum.
            int stop = Math.max(0, Math.min(oldTasks, oldTasks + newTasks - minHealthy));
            oldTasks -= stop;
            System.out.printf("  step %d: start %d new, stop %d old -> old=%d new=%d%n",
                    step, start, stop, oldTasks, newTasks);
        }
    }

    public static void main(String[] args) {
        simulate(4, 100, 200); // the default: extra capacity, no dip
        simulate(4, 50, 100);  // no extra capacity: replace half at a time
    }
}
```

```output
desired=4 min=100% (4 tasks) max=200% (8 tasks)
  step 1: start 4 new, stop 4 old -> old=0 new=4
desired=4 min=50% (2 tasks) max=100% (4 tasks)
  step 1: start 0 new, stop 2 old -> old=2 new=0
  step 2: start 2 new, stop 2 old -> old=0 new=2
  step 3: start 2 new, stop 0 old -> old=0 new=4
```

With 100/200, ECS starts four new tasks alongside the old four, waits for them to become healthy, then drains and stops the old ones: capacity never dips, at the price of briefly paying for eight tasks. With 50/100 there is no room for extra tasks, so ECS first stops two old tasks (capacity halves), starts two new ones in their place, and repeats. That suits a cluster of EC2 instances with no spare room, but you must be able to serve peak traffic on half the fleet during a deploy.

If new tasks keep failing — a bad image, a missing environment variable — a rolling deployment can loop forever, starting and killing tasks. The **deployment circuit breaker**, when enabled with rollback, counts failed task launches, marks the deployment failed, and rolls the service back to the last working revision. Turn it on for every service. For traffic-shifting deployments (send 10% to the new version, then the rest), ECS also supports **blue/green** deployments, natively since 2025 and historically through AWS CodeDeploy.

> [!TIP] Health check grace period
> Spring Boot can take 30–60 seconds to start. If the load balancer starts health-checking immediately, it marks the new task unhealthy and ECS kills it before it ever finishes starting. Set the service's `healthCheckGracePeriodSeconds` (and the container health check's `startPeriod`) longer than your measured startup time.

### Other service features worth knowing

**Service Connect** and AWS Cloud Map give services DNS names such as `inventory.internal` so they can call each other without a load balancer in between. **ECS Exec** opens a shell or runs a command inside a running container through Systems Manager, for debugging without SSH. **Container Insights** publishes per-task CPU, memory and network metrics to CloudWatch.

## ECR Image Registry {#c15-ecr-registry}

**Amazon Elastic Container Registry (ECR)** is AWS's managed, private Docker image registry: the place your pipeline pushes images to and ECS, EKS or Lambda pull them from. It speaks the standard Open Container Initiative (OCI) registry protocol, so `docker push` and `docker pull` work unchanged; what ECR adds is IAM-based access control, scanning, lifecycle cleanup and replication, inside your AWS account. The general idea of private registries is in [[c14-private-registries]]; this section covers what is specific to ECR.

### Repositories and image names

Each account has one private registry per region, at `<account-id>.dkr.ecr.<region>.amazonaws.com`. Inside it you create **repositories**, usually one per application. An image's full name joins the two plus a tag:

```text
123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-api:1.8.2
└────────── registry ──────────────────────┘ └ repo ──┘ └ tag ┘
```

Every image also has an immutable **digest** (`sha256:…`) computed from its content ([[c14-image-digests]]). A tag is a movable label pointing at a digest.

### Pushing an image

Docker needs credentials for the registry. ECR issues them from your IAM identity: `get-login-password` returns a token valid for 12 hours, which you pipe into `docker login` with the fixed username `AWS`.

```bash title="push-to-ecr.sh"
REGISTRY=123456789012.dkr.ecr.eu-west-1.amazonaws.com

# One-time: create the repository with immutable tags and scan-on-push.
aws ecr create-repository --repository-name orders-api \
  --image-tag-mutability IMMUTABLE \
  --image-scanning-configuration scanOnPush=true

# Authenticate Docker to the registry (token valid for 12 hours).
aws ecr get-login-password --region eu-west-1 \
  | docker login --username AWS --password-stdin "$REGISTRY"

# Build, tag with the full registry path, push.
docker build -t orders-api:1.8.2 .
docker tag orders-api:1.8.2 "$REGISTRY/orders-api:1.8.2"
docker push "$REGISTRY/orders-api:1.8.2"
```

In a pipeline ([[c14-docker-in-pipeline]]), the same steps run with a CI role instead of a person's credentials — for GitHub Actions, through OIDC federation and the `aws-actions/amazon-ecr-login` action, so no long-lived access key is stored in the CI system ([[c14-pipeline-secrets]]). The pushing identity needs `ecr:GetAuthorizationToken` plus the layer-upload actions on that repository; the ECS task execution role needs the pull actions.

### Features that matter in production

- **Tag immutability.** With `IMMUTABLE`, pushing `orders-api:1.8.2` a second time fails. This guarantees that a task definition referring to `1.8.2` always runs the same bits, so rollbacks are trustworthy. With mutable tags, `latest` or even `1.8.2` can be silently replaced, and two tasks from the "same" revision can run different code. Use immutable version tags (a semantic version or Git commit SHA), or reference images by digest.
- **Image scanning.** **Basic scanning** checks operating-system packages for known vulnerabilities (CVEs) on push or on demand. **Enhanced scanning**, powered by Amazon Inspector, scans continuously and also covers language packages such as Java libraries, re-scanning when new CVEs are published. Pipelines often fail a build on critical findings ([[c14-image-scanning]]).
- **Lifecycle policies.** Every build pushes an image; without cleanup a repository grows forever, and ECR charges per GB stored. A lifecycle policy expires images by rule:

```json title="lifecycle-policy.json"
{
  "rules": [
    {
      "rulePriority": 1,
      "description": "Remove untagged images after 7 days",
      "selection": {
        "tagStatus": "untagged",
        "countType": "sinceImagePushed",
        "countUnit": "days",
        "countNumber": 7
      },
      "action": { "type": "expire" }
    },
    {
      "rulePriority": 2,
      "description": "Keep only the newest 50 images",
      "selection": { "tagStatus": "any", "countType": "imageCountMoreThan", "countNumber": 50 },
      "action": { "type": "expire" }
    }
  ]
}
```

Keep enough images to roll back to; deleting an image that a running service's task definition references breaks the next task start.
- **Repository policies and replication.** A repository policy can let other accounts pull (for a central "build" account serving dev, staging and prod accounts), and replication copies images to other regions so tasks pull locally.
- **Pull-through cache.** ECR can cache images from upstream registries such as Docker Hub or the ECR Public Gallery, avoiding upstream rate limits and outages.
- **Networking.** Tasks in private subnets pull from ECR either through a NAT gateway or, more cheaply and privately, through VPC interface endpoints for `ecr.api` and `ecr.dkr` plus an S3 gateway endpoint, because image layers are served from S3 ([[c15-vpc-peering-endpoints]]).

## Fargate vs EC2 Launch Type {#c15-fargate-vs-ec2-launch}

ECS decides *what* runs; the **launch type** (or, more flexibly, the **capacity provider**) decides *on what*. With **Fargate**, AWS provides an isolated slice of compute for each task, and you never see a server. With the **EC2 launch type**, tasks run on EC2 instances in your account that you register with the cluster and maintain. The same task definition can often run on either, but cost, operations and capabilities differ.

### Fargate

You pick the task size and AWS does the rest. Each task runs in its own isolated micro-VM, so tasks never share a kernel with other customers' or other tasks' workloads. Supported size combinations for Linux tasks include:

| vCPU (`cpu` units) | Memory options |
|---|---|
| 0.25 (256) | 0.5, 1 or 2 GB |
| 0.5 (512) | 1 to 4 GB in 1 GB steps |
| 1 (1024) | 2 to 8 GB in 1 GB steps |
| 2 (2048) | 4 to 16 GB in 1 GB steps |
| 4 (4096) | 8 to 30 GB in 1 GB steps |
| 8 (8192) | 16 to 60 GB in 4 GB steps |
| 16 (16384) | 32 to 120 GB in 8 GB steps |

You pay for the vCPU and memory requested, per second, with a one-minute minimum for Linux tasks, plus ephemeral storage above the included 20 GB (configurable up to 200 GB). **Graviton (ARM64)** tasks are cheaper than x86, and **Fargate Spot** runs interruptible tasks at a large discount, with a two-minute warning before AWS reclaims them — good for workers and batch jobs that can be retried, not for your only copy of an API.

What you give up: no access to the host, no **daemon** scheduling (one task per host, as for a log agent), no privileged containers, no GPUs, and only the `awsvpc` network mode. Each task also takes a VPC IP address, so subnets must be sized for the number of tasks.

### EC2 launch type

You run an **Auto Scaling group** ([[c15-auto-scaling]]) of instances, usually from the **ECS-optimised AMI**, which includes Docker and the **ECS container agent**. The agent registers each instance with the cluster, reports its free CPU and memory, and starts and stops containers when the scheduler asks. The scheduler bin-packs tasks onto instances using **placement strategies** (`spread` across AZs, `binpack` on memory to use fewer instances) and **constraints** (only on a certain instance type).

A **capacity provider** with **managed scaling** connects the cluster to the Auto Scaling group: when tasks cannot be placed for lack of room, ECS grows the group; when instances are empty, it shrinks it (managed termination protection stops it from removing an instance that still runs tasks).

What you gain: any EC2 instance type, including GPUs and very large memory; daemon services; host-level access; `bridge` and `host` network modes; and the ability to use Reserved Instances or Savings Plans plus dense packing to cut cost. What you take on: patching and replacing the AMI regularly, sizing the fleet, keeping spare room for deployments, and debugging an agent or host when things go wrong. You are responsible for the instance operating system under the [[c15-shared-responsibility|shared responsibility model]]; with Fargate, AWS is.

### Choosing

| Question | Points to Fargate | Points to EC2 |
|---|---|---|
| Who will patch hosts? | Nobody on the team wants to | You have platform engineers and tooling |
| Traffic shape | Variable, or a few services | Large, steady fleet you can pack densely |
| Hardware needs | Standard CPU and memory | GPUs, specific instance families, huge memory |
| Per-host agents | Sidecars per task are acceptable | Need daemon tasks on every host |
| Cost focus | Pay only for what tasks request | Squeeze utilisation with Reserved/Spot instances |

For most teams starting out, **Fargate is the default**: the per-vCPU price is higher than a fully used EC2 instance, but you are rarely fully using EC2 instances, and engineer time spent patching hosts costs more than the difference. EC2 becomes attractive at scale, when utilisation is high and predictable or special hardware is needed. "Fargate is always cheaper" and "EC2 is always cheaper" are both wrong; it depends on utilisation and on what your time costs. A cluster can also mix both, using a capacity provider strategy such as "base 2 tasks on Fargate, the rest weighted to Fargate Spot".

## In real systems

A common production setup looks like this: a GitHub Actions pipeline builds the Spring Boot JAR, builds a multi-stage image ([[c14-multi-stage]]), scans it and pushes it to ECR with the commit SHA as an immutable tag. It then registers a new task definition revision pointing at that tag and updates the ECS service. The service, running on Fargate in private subnets across three AZs, performs a rolling update with the circuit breaker on, behind an internet-facing ALB that terminates TLS ([[c15-lb-tls-listeners]]). Tasks read secrets from Secrets Manager at start, use a task role scoped to their own S3 prefix and SQS queue, log to CloudWatch, and scale between 3 and 12 tasks on CPU and request count. All of it is described in Terraform or CloudFormation.

Typical incidents map to the concepts in this lesson: a task stuck restarting because the health check grace period is shorter than startup; `CannotPullContainerError` because the execution role lacks ECR permission or private subnets have no route to ECR; `AccessDenied` at runtime because a permission was put on the execution role instead of the task role; tasks pending because the subnet ran out of IP addresses or Fargate capacity in one AZ was short; OOM kills because the JVM heap was not limited relative to task memory.

## Trade-offs and alternatives

ECS's strengths are simplicity and AWS integration: fewer concepts than Kubernetes, no control plane fee, first-class IAM per task, and direct ALB, CloudWatch and Secrets Manager wiring. Its weaknesses are portability — ECS task definitions do not run anywhere but AWS — and a smaller ecosystem than Kubernetes for things like operators and service meshes.

The alternatives: [[c15-eks|EKS]] when you need Kubernetes (portability, ecosystem, existing expertise); [[c15-lambda|Lambda]] for event-driven or spiky work under 15 minutes; [[c15-elastic-beanstalk|Elastic Beanstalk]] or AWS App Runner for even simpler "give me a URL for this container" hosting with less control; plain EC2 when you do not want containers at all.

## Common mistakes

- **Permissions on the wrong role.** The execution role pulls images and fetches secrets; the task role is what your code uses. Put S3, SQS and DynamoDB permissions on the task role.
- **No JVM memory limit relative to task memory.** The container is killed with exit code 137. Use `-XX:MaxRAMPercentage` and leave headroom for non-heap memory.
- **Health check grace period shorter than startup.** New tasks are killed while booting and the deployment never completes. Measure startup and add a margin.
- **Mutable `latest` tags.** Tasks from the same revision can run different images and rollback means nothing. Use immutable tags or digests.
- **Running tasks in public subnets with public IPs to reach ECR.** It works but exposes tasks. Use private subnets with a NAT gateway or VPC endpoints.
- **Lifecycle policy deleting images still in use.** The next scale-out fails to pull. Keep enough recent images and avoid aggressive "keep last 5" rules.
- **Undersized subnets for `awsvpc`.** Every task needs an IP; a `/26` subnet runs out quickly during a 200% deployment.

## Interview perspective

**"What is the difference between a task definition, a task and a service?"** Recipe, one running instance of it, and the controller that keeps N instances running, replaces failures and performs deployments. Mention that task definitions are immutable and versioned.

**"How do containers on ECS get AWS credentials?"** Through the task role: ECS exposes temporary credentials to the containers and the SDK picks them up. Contrast it with the execution role used by the agent. Static keys in environment variables are a red flag.

**"How does ECS deploy without downtime?"** Rolling update bounded by minimum healthy and maximum percent, ALB health checks and connection draining, and a circuit breaker for automatic rollback. A strong answer also mentions startup grace periods and blue/green as the option for traffic-shifted releases.

**"Fargate or EC2?"** A reasoned answer weighs operational burden against utilisation and hardware needs, rather than claiming one is always cheaper.

```quiz
Q: An ECS task starts, but the application fails with `AccessDenied` when calling `s3:GetObject`. The task definition has both roles set. What is the most likely fix?
- [ ] Add `s3:GetObject` to the task execution role
- [x] Add `s3:GetObject` to the task role
- [ ] Add the ECS service to the S3 bucket's CORS configuration
- [ ] Give the task a public IP address
> The application's AWS SDK uses the task role's credentials. The execution role is used only by ECS itself to pull the image, fetch secrets and write logs, so permissions placed there are invisible to the code. CORS concerns browsers, and a public IP has nothing to do with IAM.
```

```quiz
Q: A service has desired count 4, `minimumHealthyPercent` 50 and `maximumPercent` 100. What happens first during a deployment?
- [ ] ECS starts 4 new tasks alongside the old ones
- [x] ECS stops 2 old tasks, then starts 2 new ones in their place
- [ ] ECS stops all 4 old tasks, then starts 4 new ones
- [ ] The deployment cannot proceed because there is no room above 100%
> With a 100% ceiling ECS cannot add tasks first, so it uses the 50% floor: it may drop to 2 healthy tasks, stopping 2 old ones to make room. Stopping all 4 would violate the floor, and starting 4 extra would violate the ceiling.
```

```quiz
Q: Why enable tag immutability on an ECR repository?
- [ ] It makes image pulls faster
- [ ] It is required for Fargate to pull images
- [x] It guarantees that a tag referenced by a task definition always points at the same image, so deployments and rollbacks are reproducible
- [ ] It encrypts images at rest
> With immutable tags, pushing a different image under an existing tag fails, so `orders-api:1.8.2` means one specific image forever. It has no effect on pull speed, Fargate works with mutable tags too, and ECR encrypts images at rest regardless.
```

## Practice

1. Write a task definition for a worker that reads from an SQS queue, needs 0.5 vCPU and 1 GB, and has no ports. Which role gets the SQS permissions?
2. Run `RollingDeploy` with desired 6, minimum 50% and maximum 150%. Predict the steps before running it.
3. A deployment has been "in progress" for 40 minutes. List the places you would look, in order, and what each could tell you.
4. Write a lifecycle policy that keeps the 30 newest images tagged with a `release-` prefix and deletes untagged images after one day.
5. Your company runs 40 services with steady, high traffic on Fargate and the bill is growing. Outline the analysis you would do before moving some to EC2 capacity providers.

## Quick revision {#quick-revision}

- Cluster = grouping of capacity; task definition = immutable, versioned JSON recipe (`family:revision`); task = running instance; service = keeps N tasks running, replaces failures, deploys, registers with load balancer.
- Task-level `cpu` (1024 = 1 vCPU) and `memory` (MiB); Fargate needs valid combinations and `awsvpc` networking (one ENI, IP and security group per task).
- Execution role: ECS agent pulls image, fetches secrets, writes logs. Task role: your code's AWS permissions.
- `secrets` inject Secrets Manager / Parameter Store values as env vars at task start; `awslogs` driver sends logs to CloudWatch.
- Rolling update: `minimumHealthyPercent` (rounded up) and `maximumPercent` (rounded down); defaults 100/200; circuit breaker with rollback stops failing deploys; set a health check grace period.
- RunTask for one-off jobs; Service Connect / Cloud Map for service discovery; ECS Exec for debugging.
- ECR: private registry per account and region; `get-login-password` token valid 12 hours; immutable tags; basic or enhanced (Inspector) scanning; lifecycle policies; cross-account policies, replication, pull-through cache; VPC endpoints for private pulls.
- Fargate: per-task micro-VM, pay per vCPU/GB-second (1-minute minimum), no host access, daemons, privileged mode or GPUs; Fargate Spot for interruptible work.
- EC2 launch type: you run and patch an ASG with the ECS agent; capacity providers with managed scaling; placement strategies; GPUs, daemons, dense packing.

## Key takeaways {#key-takeaways}

- ECS turns "run this container" into "keep N healthy copies running behind a load balancer and replace them safely".
- Task definitions are immutable revisions; deployments and rollbacks are just pointing the service at a different revision.
- Two roles per task: the execution role starts the task, the task role is what your code uses.
- Rolling deployments are governed by minimum healthy and maximum percent; enable the circuit breaker and size the startup grace period.
- ECR is the private image store; immutable tags, scanning and lifecycle policies keep it trustworthy and affordable.
- Fargate removes host management at a higher unit price; EC2 capacity gives control and cheaper dense packing at the cost of operations work.
