---
summary: Amazon ECS is AWS's own container orchestrator — it runs and replaces copies of your image for you, on servers you manage or on serverless Fargate capacity. You will learn its building blocks (task definitions, tasks, services, clusters), how a pipeline takes code to a running ECS service through ECR, and how to choose between ECS/Fargate and EKS.
difficulty: intermediate
minutes: 45
objectives:
  - Explain the roles of clusters, task definitions, tasks and services in ECS
  - Distinguish the task role from the task execution role and choose the right one for a permission
  - Trace a build-to-deploy flow from source code through ECR to a rolling ECS deployment
  - Compare ECS on Fargate, ECS on EC2 and EKS and choose one for a given team and workload
  - Debug common ECS deployment failures such as image pull errors and failing health checks
---

## Introduction

You have a container image for a Spring Boot service and you are on AWS. You need the same things any production container needs: several copies, spread across availability zones, behind a load balancer, replaced when they crash, updated without downtime. [[c14-kubernetes]] can do this, but it brings a large vocabulary and a cluster to operate. **Amazon Elastic Container Service (ECS)** is AWS's own, simpler orchestrator for the same job.

ECS is a fully managed control plane: there is no master node to run, upgrade or pay for. You describe *what* to run in a **task definition**, ask ECS to keep N copies running as a **service**, and choose *where* the containers run — on EC2 instances you manage, or on **AWS Fargate**, where AWS provides right-sized compute per task and you never see a server. ECS integrates directly with other AWS services: IAM for permissions, Application Load Balancers for traffic, CloudWatch for logs and metrics, Secrets Manager for secrets.

For a backend engineer, ECS is a common first production platform: many teams on AWS deploy all their services to ECS on Fargate and never run Kubernetes at all.

## Before you start

- [[c14-containers]] and [[c14-dockerfile]] — ECS runs images; it does not build them.
- [[c15-iam]] — roles and policies; ECS permissions are IAM roles.
- [[c15-vpc]] — subnets and security groups; every Fargate task gets a network interface in your VPC.
- [[c14-k8s-why-orchestration]] — the problems any orchestrator solves.

## The intuition

Think of a staffing agency. The **task definition** is a job description: what skills (image), how much desk space (CPU and memory), what badge access (IAM role), which phone line (port). A **task** is one worker hired from that description and currently on shift. A **service** is a standing contract: "always keep three workers from job description v7 on shift; if one goes home sick, send another; when I give you job description v8, swap them over gradually". The **cluster** is the office building they work in. With **Fargate**, the agency also provides the desks; with **EC2**, you rent and maintain the building yourself.

The analogy stops at versions: a job description is never edited. Each change creates a new numbered **revision**, and a service always points at one exact revision.

## Tasks, services and task definitions {#c14-ecs-tasks-services}

ECS has four core objects. A **task definition** is a versioned JSON blueprint for one or more containers. A **task** is a running instance of a task definition. A **service** keeps a desired number of tasks running and manages deployments. A **cluster** is a logical grouping of tasks and services, plus the capacity they run on.

### Task definition

A task definition is identified as `family:revision`, for example `checkout:42`. Registering a changed definition never edits revision 42; it creates `checkout:43`. That immutability gives you an exact history and a trivial rollback: point the service at the previous revision.

```json title="checkout-taskdef.json"
{
  "family": "checkout",
  "requiresCompatibilities": ["FARGATE"],
  "networkMode": "awsvpc",
  "cpu": "512",
  "memory": "1024",
  "runtimePlatform": { "cpuArchitecture": "ARM64", "operatingSystemFamily": "LINUX" },
  "executionRoleArn": "arn:aws:iam::123456789012:role/checkoutExecutionRole",
  "taskRoleArn": "arn:aws:iam::123456789012:role/checkoutTaskRole",
  "containerDefinitions": [
    {
      "name": "app",
      "image": "123456789012.dkr.ecr.eu-west-1.amazonaws.com/checkout@sha256:4f1c…",
      "essential": true,
      "portMappings": [{ "containerPort": 8080, "protocol": "tcp" }],
      "environment": [{ "name": "SPRING_PROFILES_ACTIVE", "value": "prod" }],
      "secrets": [
        { "name": "DB_PASSWORD",
          "valueFrom": "arn:aws:secretsmanager:eu-west-1:123456789012:secret:checkout/db-AbCdEf" }
      ],
      "logConfiguration": {
        "logDriver": "awslogs",
        "options": {
          "awslogs-group": "/ecs/checkout",
          "awslogs-region": "eu-west-1",
          "awslogs-stream-prefix": "app"
        }
      }
    }
  ]
}
```

(The digest is shortened for readability.) The important fields:

- `cpu` and `memory` at task level size the Fargate task. Fargate accepts only specific combinations (for example 512 CPU units — half a vCPU — with 1–4 GB of memory).
- `networkMode: "awsvpc"` gives each task its own elastic network interface, private IP and security group. Fargate requires it.
- `essential: true` means that if this container stops, the whole task stops.
- `secrets` injects a Secrets Manager or SSM Parameter Store value as an environment variable at start, so the secret never appears in the task definition. See [[c15-secrets-manager]].
- `logConfiguration` with `awslogs` sends stdout/stderr to CloudWatch Logs.

### Two IAM roles, two different jobs

Beginners often confuse these, and the result is either a task that cannot start or a task with too much power.

The **task execution role** (`executionRoleArn`) is used by the *ECS agent* to start the task: pull the image from ECR, write logs to CloudWatch, and fetch the values listed in `secrets`. If this role is wrong, the task fails before your code runs, with errors such as `CannotPullContainerError` or `ResourceInitializationError`.

The **task role** (`taskRoleArn`) is assumed by *your application code* at runtime through the AWS SDK — for example to read from S3 or publish to SQS. Grant it only what the application calls. Never put application permissions on the execution role or vice versa.

### Task

A **task** is one running copy: its containers, on one piece of capacity, with one network interface. Tasks are disposable like Kubernetes Pods. You can run a one-off task directly (`aws ecs run-task`), which suits batch jobs and database migrations, but long-running services are always managed by a service.

### Service

A **service** keeps `desiredCount` tasks of a given task definition revision running. If a task stops — crash, failed health check, lost host — the **service scheduler** starts a replacement. A service can register tasks in an Elastic Load Balancing target group, so the Application Load Balancer only sends traffic to tasks that pass its health check, and it can spread tasks across availability zones by placing them in subnets in different zones.

When you update a service to a new revision, the default **rolling update** deployment controller replaces tasks according to two percentages. **`minimumHealthyPercent`** is the floor of running healthy tasks during a deployment (default 100% for services); **`maximumPercent`** is the ceiling (default 200%). With `desiredCount: 3` and the defaults, ECS may start up to 3 new tasks before stopping old ones, and must keep 3 healthy throughout.

The **deployment circuit breaker**, when enabled with rollback, watches a deployment; if new tasks repeatedly fail to reach a steady state, ECS marks the deployment failed and rolls back to the last completed deployment. Without it, a broken image can leave a service churning, starting and killing tasks for a long time. Blue/green deployments are also possible, traditionally through AWS CodeDeploy and, since 2025, natively in ECS.

### Cluster and capacity

A **cluster** groups services and tasks. Capacity comes from **capacity providers**: `FARGATE`, `FARGATE_SPOT` (spare capacity at a discount, interruptible with two minutes' notice), or an Auto Scaling group of EC2 instances running the ECS agent. A service can mix them, for example a base of on-demand Fargate plus extra Spot tasks.

**Service Auto Scaling** changes `desiredCount` from CloudWatch metrics — target tracking on average CPU, memory, or ALB requests per target, or step scaling on a queue depth alarm.

```mermaid title="ECS objects and their relationships"
flowchart LR
    TD["Task definition checkout:43"] --> SVC["Service checkout (desired 3)"]
    SVC --> T1["Task (AZ a)"]
    SVC --> T2["Task (AZ b)"]
    SVC --> T3["Task (AZ c)"]
    ALB["ALB target group"] --> T1
    ALB --> T2
    ALB --> T3
    CL["Cluster prod"] -.contains.-> SVC
```

## Build → ECR → ECS deploy flow {#c14-ecs-deploy-flow}

The deploy flow is the path from a merged commit to new tasks serving traffic. On AWS it usually has four stages: build and test the code, build an image and push it to **Amazon ECR** (Elastic Container Registry, AWS's private image registry), register a new task definition revision that references the image, and update the service so it rolls to that revision. Each stage hands an immutable artefact to the next: a commit SHA, an image digest, a task definition revision.

```mermaid title="From commit to running tasks"
flowchart LR
    A["git push / merge"] --> B["CI: build and test"]
    B --> C["docker build"]
    C --> D["push to ECR (digest)"]
    D --> E["register task def revision"]
    E --> F["update service"]
    F --> G["rolling deployment + ALB health checks"]
    G --> H{"steady state?"}
    H -->|yes| I["done"]
    H -->|no| J["circuit breaker rollback"]
```

### The steps by hand

Running the flow manually once makes the automation easy to understand. The commands below use the AWS CLI v2.

```bash title="deploy.sh"
ACCOUNT=123456789012
REGION=eu-west-1
REPO=$ACCOUNT.dkr.ecr.$REGION.amazonaws.com/checkout
TAG=$(git rev-parse --short HEAD)

# 1. Authenticate Docker to ECR (the token is valid for 12 hours)
aws ecr get-login-password --region $REGION \
  | docker login --username AWS --password-stdin $ACCOUNT.dkr.ecr.$REGION.amazonaws.com

# 2. Build for the task's CPU architecture and push
docker buildx build --platform linux/arm64 -t $REPO:$TAG --push .

# 3. Register a new task definition revision (taskdef JSON updated with the new image)
aws ecs register-task-definition --cli-input-json file://checkout-taskdef.json

# 4. Point the service at the newest revision of the family and wait
aws ecs update-service --cluster prod --service checkout --task-definition checkout
aws ecs wait services-stable --cluster prod --services checkout
```

Passing just the family name `checkout` to `update-service` selects its latest `ACTIVE` revision. `aws ecs wait services-stable` polls until the deployment reaches steady state, and exits non-zero if it does not within its polling limit (about 10 minutes by default), which lets a script fail loudly. The `--platform` matters: an image built on an x86 laptop for an ARM64 task fails to start with an `exec format error`.

### In a CI pipeline

In [[c14-github-actions]], AWS publishes actions that do the same steps. A typical job uses OIDC to assume an IAM role (no long-lived access keys stored as secrets), logs in to ECR, builds and pushes, then:

```yaml title=".github/workflows/deploy.yml (deploy steps)"
      - name: Render task definition with new image
        id: render
        uses: aws-actions/amazon-ecs-render-task-definition@v1
        with:
          task-definition: checkout-taskdef.json
          container-name: app
          image: ${{ steps.build.outputs.image }}

      - name: Deploy to ECS
        uses: aws-actions/amazon-ecs-deploy-task-definition@v2
        with:
          task-definition: ${{ steps.render.outputs.task-definition }}
          service: checkout
          cluster: prod
          wait-for-service-stability: true
```

The render step writes the freshly built image reference into a copy of the task definition; the deploy step registers it and updates the service, waiting until it is stable. (Pin action versions to the current major versions documented by AWS.)

### Making the flow safe

**Deploy digests, not mutable tags.** If the task definition says `checkout:latest`, tasks started later — for example by autoscaling — may pull a different image than tasks started earlier. Use the digest output by the push, or turn on **tag immutability** in the ECR repository so a tag can never be reused.

**Promote the same image.** Staging and production should deploy the *same* digest. Rebuilding for production means production runs something that was never tested.

**Scan images.** ECR can scan on push (basic scanning, or enhanced scanning via Amazon Inspector); fail the pipeline on critical findings.

**Health checks decide success.** The ALB target group health check (for example `/actuator/health/readiness`) is what makes a new task "healthy". Give slow-starting JVM apps a **health check grace period** on the service so the ALB check does not fail tasks while Spring is starting.

**Clean up.** ECR lifecycle policies expire old untagged images; otherwise storage grows forever.

### When deployments fail

`CannotPullContainerError` usually means the execution role lacks ECR permissions, the image reference is wrong, or tasks in private subnets have no route to ECR (add a NAT gateway or VPC endpoints for ECR, S3 and CloudWatch Logs). Tasks that start and stop repeatedly with failing target health usually mean the health check path or port is wrong, the security group blocks the ALB, or the grace period is too short. The service's **Events** tab and the stopped task's **stopped reason** are the first places to look.

## ECS/Fargate vs EKS trade-offs {#c14-ecs-vs-eks}

ECS and **Amazon EKS** (Elastic Kubernetes Service, managed Kubernetes — see [[c15-eks]]) solve the same problem: running containers reliably on AWS. Both can run on Fargate or on EC2. The decision is mostly about how much orchestration surface your team wants to own and whether you need the Kubernetes ecosystem or portability.

**Fargate vs EC2 is a separate question from ECS vs EKS.** Fargate removes servers: no AMI patching, no instance sizing, billing per task for requested vCPU and memory per second. You give up GPUs (not supported on Fargate), daemon-style agents on hosts, privileged containers, and some cost efficiency for steady, dense workloads where well-packed EC2 instances (especially with Reserved Instances or Savings Plans) are cheaper. EC2 capacity gives full control at the price of managing instances.

| Aspect | ECS (Fargate or EC2) | EKS |
|---|---|---|
| Control plane | Fully managed, no charge | Managed, billed per cluster (US$0.10/hour under standard support at time of writing) plus upgrades you schedule |
| Concepts to learn | Few: task definitions, services, clusters | Many: Pods, Deployments, Services, Ingress, RBAC, CRDs… |
| AWS integration | Native (IAM per task, ALB, CloudWatch, Secrets) | Good, via add-ons and controllers you install and upgrade |
| Portability | AWS only | Kubernetes API runs on any cloud or on-premises |
| Ecosystem | AWS tooling | Helm, Argo CD, operators, service meshes, KEDA |
| Upgrades | AWS handles the control plane; Fargate platform versions | Kubernetes minor versions roughly every four months; you must upgrade clusters and add-ons |
| Best fit | AWS-centric teams wanting low ops overhead | Platform teams, many services, multi-cloud or Kubernetes-native tooling |

A worked decision: a team of six engineers runs eight Spring Boot services, all on AWS, with no dedicated platform engineer. ECS on Fargate gives them rolling deploys, autoscaling and ALB integration with almost nothing to maintain; EKS would add cluster upgrades, add-on management and Kubernetes RBAC for no benefit they need. Choose ECS/Fargate.

A contrasting case: a company with forty services, a platform team, some workloads in another cloud, and a desire for GitOps with Argo CD and custom operators. The Kubernetes API is the common layer across environments, and the ecosystem pays for its complexity. Choose EKS (or another managed Kubernetes).

Two hedges keep the decision honest. First, ECS is not a "toy": very large production systems run on it. Second, moving later is possible because both run the same OCI images; what changes is deployment configuration and operational tooling, not the application.

## In real systems

A common AWS setup uses one ECS cluster per environment, services on Fargate in private subnets across three availability zones, an internet-facing ALB in public subnets, ECR with scan-on-push and lifecycle rules, secrets injected from Secrets Manager, logs in CloudWatch (or shipped with a FireLens sidecar), and Service Auto Scaling on CPU or request count. The whole setup — cluster, services, roles, load balancer — is defined in Terraform or CloudFormation ([[c14-iac]]), while the pipeline only registers new task definition revisions.

## Common mistakes

- **Mixing up the two roles.** Image pulls and secret fetches use the execution role; application AWS calls use the task role.
- **Mutable tags in the task definition.** Scaled-out tasks may run a different image. Use digests or immutable tags.
- **Building x86 images for ARM64 tasks.** Fails with `exec format error`; build with `--platform`.
- **Private subnets with no route to ECR.** Pull fails; add NAT or VPC endpoints.
- **No circuit breaker.** A bad release churns tasks instead of rolling back.
- **Too-short health check grace period** for JVM services, so tasks are killed while still starting.

## Interview perspective

Expect "what is the difference between a task and a service?" (a task is one running copy; a service maintains a count and handles deploys), "task role vs execution role?", "how do you deploy a new version?" (new task definition revision, update service, rolling deployment gated by health checks, circuit breaker rollback), and "ECS or EKS?" A strong answer separates the Fargate-vs-EC2 choice from the ECS-vs-EKS choice and grounds the decision in team size, need for portability and the ecosystem.

## Practice

1. Write a task definition for a `catalog` service on Fargate (0.25 vCPU, 512 MB) that reads a Parameter Store value `CATALOG_API_KEY` and logs to CloudWatch.
2. A deploy fails with `ResourceInitializationError: unable to pull secrets`. Which role do you check, and for which permission?
3. With `desiredCount: 4`, `minimumHealthyPercent: 50`, `maximumPercent: 100`, describe how ECS replaces tasks. (It may stop 2 old tasks first, then start 2 new ones, never exceeding 4.)
4. Argue for ECS or EKS for a startup with three engineers and one monolith on AWS.

```quiz
Q: Your Spring Boot code calls S3 at runtime and gets AccessDenied. Which IAM role needs the S3 permission?
- [ ] The task execution role
- [x] The task role
- [ ] The EC2 instance role of the ALB
- [ ] The ECR repository policy
> The task role is the identity the application assumes through the AWS SDK. The execution role is used only by ECS to pull images, write logs and fetch injected secrets before your code starts.
```

```quiz
Q: Why should the task definition reference an image digest rather than `checkout:latest`?
- [ ] Digests make images smaller
- [ ] ECS cannot pull images by tag
- [x] A tag can be moved to different bytes, so tasks started at different times could run different images
- [ ] Digests skip the ECR authentication step
> A digest identifies exact image content. With a mutable tag, autoscaled or replaced tasks may pull whatever the tag points to now, so the service silently runs mixed versions and rollback is ambiguous.
```

```quiz
Q: A team picks Fargate. Which question is still open?
- [ ] Whether they will patch EC2 AMIs
- [x] Whether to orchestrate with ECS or EKS
- [ ] Whether tasks need CPU and memory settings
- [ ] Whether to use a container image
> Fargate is a capacity choice that works under both ECS and EKS. Choosing it removes server management, but the orchestrator decision remains, and tasks still declare CPU and memory.
```

## Quick revision {#quick-revision}

- ECS = AWS-managed container orchestrator; no control plane to run or pay for.
- Task definition = versioned JSON blueprint (`family:revision`, immutable). Task = running copy. Service = keeps desired count, deploys, registers with ALB. Cluster = grouping + capacity providers.
- Capacity: Fargate (serverless, per-task billing, `awsvpc` required, no GPUs), Fargate Spot, or EC2 Auto Scaling groups.
- Execution role: pull image, write logs, fetch secrets. Task role: app's AWS calls.
- Rolling update governed by `minimumHealthyPercent` / `maximumPercent`; circuit breaker with rollback; health check grace period for slow starts.
- Flow: build/test → docker build (right `--platform`) → push to ECR → register task definition with digest → update service → wait for stable.
- ECR: scan on push, immutable tags, lifecycle policies; private subnets need NAT or VPC endpoints.
- ECS vs EKS: simplicity and AWS integration vs Kubernetes ecosystem and portability; Fargate vs EC2 is a separate choice.

## Key takeaways {#key-takeaways}

- ECS runs containers on AWS with a small set of concepts: task definitions, tasks, services and clusters.
- Task definition revisions are immutable, which makes deployments traceable and rollback a matter of pointing at an older revision.
- Keep the two IAM roles straight: execution role for ECS's own setup, task role for your code.
- A safe pipeline pushes one image digest to ECR, promotes it through environments, and relies on health checks and the circuit breaker.
- Choose ECS/Fargate for low operational overhead on AWS; choose EKS when you need Kubernetes' ecosystem, portability or a platform team's custom tooling.
