---
summary: Infrastructure as Code means describing servers, networks, databases and permissions in version-controlled files that a tool turns into real cloud resources. You will learn why this beats clicking in a console, how Terraform and AWS CloudFormation work, and how state, drift detection and plan review make infrastructure changes as safe and reviewable as code changes.
difficulty: intermediate
minutes: 50
objectives:
  - Explain the problems of manual "click-ops" infrastructure and how IaC solves them
  - Write and read a small Terraform configuration and trace what init, plan and apply do
  - Describe CloudFormation stacks, change sets and rollback, and compare them with Terraform
  - Explain what Terraform state is, why it must be stored remotely with locking, and how drift arises
  - Design a pull-request workflow in which infrastructure changes are planned, reviewed and applied automatically
---

## Introduction

A new service needs a database, a queue, a load balancer, three IAM roles and some security group rules. An engineer opens the AWS console and clicks through twenty screens. It works. Six months later, staging behaves differently from production and nobody knows why; the engineer who built it has left; an auditor asks who opened port 5432 to the internet and when. Recreating the environment in a new region would take a week of guessing.

**Infrastructure as Code (IaC)** removes that guesswork. You write the desired infrastructure in text files — "an RDS PostgreSQL 16 instance of this size, in these subnets, reachable only from this security group" — commit them to Git, and run a tool that creates or changes the real resources to match. The files become the single source of truth: reviewable in pull requests, repeatable across environments, and recorded in history.

This is the same idea [[c14-kubernetes]] applies to containers — declare desired state, let a tool reconcile — applied to the cloud resources underneath. For a backend engineer, IaC is how the database, queues and ECS services your code depends on actually come into existence, and you will often be the one adding a bucket or a queue in a pull request.

## Before you start

- [[c14-version-control]] — IaC lives in Git and is reviewed through pull requests.
- [[c14-cicd]] — infrastructure changes are applied by pipelines.
- [[c15-what-is-aws]], [[c15-iam]] and [[c15-vpc]] — the examples create AWS resources; a rough idea of what a VPC, security group and IAM role are is enough.

## The intuition

Compare giving directions with giving an address. "Turn left, drive two miles, turn right at the bakery" (imperative steps) only works from one starting point and breaks if a road is closed. "Go to 12 High Street" (declarative) lets the navigation system work out the route from wherever you are, and recompute if you take a wrong turn.

Click-ops and hand-written scripts are directions. Declarative IaC is an address: you state the end result and the tool computes the steps — create this, modify that, leave the rest alone — from the current situation. The analogy breaks in one useful way: the IaC tool needs to *know where you are now*, and for Terraform that knowledge is the **state file**, which is why state gets its own section below.

## Why IaC beats click-ops {#c14-why-iac}

**Click-ops** is the habit of creating and changing infrastructure by hand in a web console or with ad-hoc CLI commands. It is the natural starting point and works for experiments. It fails as soon as infrastructure must be reproduced, reviewed or understood by someone else. **Infrastructure as Code** replaces those manual steps with definition files that a tool applies, so infrastructure gets the same disciplines as application code.

The benefits come from specific properties of code:

**Reproducibility.** The same files create the same resources in dev, staging and production, differing only in declared variables (instance size, replica count). "Works in staging, fails in prod" caused by a forgotten checkbox disappears. Rebuilding after a disaster, or in a new region, becomes running the tool rather than rediscovering decisions.

**Review before change.** A change is a pull request. A colleague sees "this opens port 5432 to `0.0.0.0/0`" in the diff *before* it happens, and the tool's plan shows exactly which resources will be created, changed or destroyed. In the console, the first person to notice a mistake is often an attacker.

**History and audit.** Git records who changed what, when and why (the commit message and linked ticket). Reverting is a revert commit followed by apply.

**Speed and consistency at scale.** Modules (reusable building blocks) let a team define "a standard service: ECS service, ALB target group, log group, alarms" once and stamp it out for thirty services, with security defaults baked in.

**Testing and policy.** Because the definitions are files, CI can lint them, scan them for insecure settings (Checkov, tfsec/Trivy, cfn-lint, cfn-guard) and enforce policy before anything is applied.

**Documentation that cannot go stale.** The code *is* the description of the infrastructure, and the tool can detect when reality differs from it (drift).

A concrete before-and-after: before, creating a staging copy of production takes a week and comes out subtly different. After, it is a new environment directory (or workspace) with different variable values and one apply, taking minutes; differences are visible in a diff of two variable files.

IaC has costs too. Teams must learn a tool and its language; a careless apply can destroy resources just as fast as it creates them; and state, secrets in configuration, and long-lived manual changes all need discipline. Small one-off experiments are still fine to click — the rule is that anything other people depend on goes in code.

There are two broad styles. **Declarative** tools (Terraform, CloudFormation, Pulumi, AWS CDK — which generates CloudFormation) describe the end state. **Configuration management** tools such as Ansible, Chef and Puppet mostly configure software *inside* servers; they overlap with IaC but are increasingly replaced by immutable images and containers. **Mutable vs immutable** is a related idea: rather than patching servers in place, immutable infrastructure replaces them with new ones built from a fresh image, which IaC makes routine.

## Introduction to Terraform {#c14-terraform}

**Terraform** (by HashiCorp) is a declarative IaC tool that works with almost any cloud or API through **providers** — plug-ins that know how to create, read, update and delete one platform's resources (AWS, Google Cloud, Azure, Kubernetes, GitHub, Datadog and thousands more). You write configuration in **HCL** (HashiCorp Configuration Language) in `.tf` files, and Terraform computes and executes the changes needed to make reality match.

A licensing note: in August 2023 HashiCorp moved Terraform (from version 1.6) from the open-source MPL licence to the Business Source Licence. The Linux Foundation's **OpenTofu** fork continues under MPL and is largely command- and syntax-compatible (`tofu` instead of `terraform`). Everything below applies to both unless stated.

### The building blocks

```hcl title="main.tf"
terraform {
  required_version = ">= 1.10"
  required_providers {
    aws = {
      source  = "hashicorp/aws"
      version = "~> 5.0"
    }
  }
  backend "s3" {
    bucket       = "acme-terraform-state"
    key          = "shop/prod/terraform.tfstate"
    region       = "eu-west-1"
    use_lockfile = true
  }
}

provider "aws" {
  region = var.region
}

variable "region" {
  type    = string
  default = "eu-west-1"
}

variable "environment" {
  type = string
}

resource "aws_sqs_queue" "orders_dlq" {
  name = "orders-${var.environment}-dlq"
}

resource "aws_sqs_queue" "orders" {
  name                       = "orders-${var.environment}"
  visibility_timeout_seconds = 60
  redrive_policy = jsonencode({
    deadLetterTargetArn = aws_sqs_queue.orders_dlq.arn
    maxReceiveCount     = 5
  })
}

data "aws_caller_identity" "current" {}

output "orders_queue_url" {
  value = aws_sqs_queue.orders.url
}
```

Each block has a job:

- **`terraform`** pins Terraform and provider versions (so a new provider release cannot change behaviour unexpectedly) and configures the **backend** — where state is stored.
- **`provider`** configures how to talk to AWS. Credentials come from the environment (an IAM role in CI), never from the file.
- **`variable`** declares inputs; values come from `-var`, `*.tfvars` files or environment variables. Different environments are mostly different variable values.
- **`resource`** declares something Terraform manages. The address `aws_sqs_queue.orders` is type plus local name.
- **`data`** reads something that already exists without managing it.
- **`output`** exposes values for people, pipelines or other configurations.

**References build the dependency graph.** `aws_sqs_queue.orders_dlq.arn` inside the `orders` queue tells Terraform the dead-letter queue must exist first. Terraform builds a graph from all such references and creates independent resources in parallel and dependent ones in order. You rarely need explicit `depends_on`.

**Modules** package resources for reuse: a directory of `.tf` files called with `module "checkout" { source = "./modules/ecs-service" … }`. The public Terraform Registry hosts community modules, such as the widely used AWS VPC module.

### The workflow

```bash title="Terraform workflow"
terraform init                 # download providers, configure backend
terraform fmt -check           # formatting
terraform validate             # syntax and internal consistency
terraform plan -var environment=prod -out=tfplan
terraform apply tfplan         # apply exactly the reviewed plan
```

`init` downloads provider plug-ins and connects to the backend, writing a `.terraform.lock.hcl` file that pins exact provider versions (commit it). `plan` refreshes Terraform's knowledge of the real resources, compares them with the configuration, and prints the actions it would take. For a first run, an abbreviated plan looks like this:

```output
Terraform will perform the following actions:

  # aws_sqs_queue.orders will be created
  + resource "aws_sqs_queue" "orders" {
      + name                       = "orders-prod"
      + visibility_timeout_seconds = 60
      ...
    }

  # aws_sqs_queue.orders_dlq will be created
  + resource "aws_sqs_queue" "orders_dlq" {
      + name = "orders-prod-dlq"
      ...
    }

Plan: 2 to add, 0 to change, 0 to destroy.
```

(Output trimmed; it was not run against a real account here.) The symbols are what reviewers read: `+` create, `~` update in place, `-` destroy, and `-/+` **destroy and then create a replacement**. The last one deserves attention: some attributes cannot be changed in place — renaming an SQS queue, or changing certain database settings — so Terraform must delete the resource and create a new one. For a queue that loses in-flight messages; for a database it can lose data. The plan marks the attribute that forces it with `# forces replacement`.

`apply tfplan` executes exactly the saved plan, so what was reviewed is what happens. `terraform destroy` removes everything the configuration manages — useful for short-lived environments and dangerous elsewhere; protect critical resources with `lifecycle { prevent_destroy = true }` and provider-level deletion protection (for example RDS `deletion_protection`).

## AWS CloudFormation {#c14-cloudformation}

**AWS CloudFormation** is AWS's native IaC service. You write a **template** in YAML or JSON describing AWS resources; CloudFormation creates them as a **stack**, a unit that is created, updated and deleted together. Unlike Terraform, there is no state file for you to manage: AWS keeps track of each stack's resources server-side.

```yaml title="orders-queue.yaml"
AWSTemplateFormatVersion: "2010-09-09"
Description: Orders queue with a dead-letter queue

Parameters:
  Environment:
    Type: String
    AllowedValues: [dev, staging, prod]

Resources:
  OrdersDLQ:
    Type: AWS::SQS::Queue
    Properties:
      QueueName: !Sub "orders-${Environment}-dlq"

  OrdersQueue:
    Type: AWS::SQS::Queue
    Properties:
      QueueName: !Sub "orders-${Environment}"
      VisibilityTimeout: 60
      RedrivePolicy:
        deadLetterTargetArn: !GetAtt OrdersDLQ.Arn
        maxReceiveCount: 5

Outputs:
  OrdersQueueUrl:
    Value: !Ref OrdersQueue
    Export:
      Name: !Sub "${Environment}-OrdersQueueUrl"
```

This is the same infrastructure as the Terraform example. **Parameters** are inputs. **Resources** are the AWS resources, each with a logical ID (`OrdersQueue`) and a type. **Intrinsic functions** connect them: `!Ref` returns a resource's main identifier (for an SQS queue, its URL), `!GetAtt` returns a named attribute such as the ARN, and `!Sub` substitutes values into strings. As in Terraform, these references define the creation order. **Outputs** with **exports** let other stacks import values with `!ImportValue`.

### Stacks, change sets and rollback

```bash title="Deploying the template"
aws cloudformation deploy \
  --template-file orders-queue.yaml \
  --stack-name orders-prod \
  --parameter-overrides Environment=prod
```

`aws cloudformation deploy` creates a **change set** — CloudFormation's equivalent of a plan, listing each resource as Add, Modify or Remove and whether a modification requires **Replacement** — and executes it. With `--no-execute-changeset` it only creates the change set, so a human or pipeline can review it first.

CloudFormation's standout behaviour is **automatic rollback**. If any resource in a create or update fails, CloudFormation by default rolls the whole stack back to its last known good state. Terraform, by contrast, stops where it failed and leaves the successfully created resources in place, recorded in state, for the next apply to continue. Rollback has a cost: a failure late in a long update means waiting for everything to be reverted, and a stack can occasionally end in `UPDATE_ROLLBACK_FAILED`, which needs manual help.

Other features worth knowing: **stack policies** and **termination protection** guard critical resources; `DeletionPolicy: Retain` or `Snapshot` keeps a database when its stack is deleted; **StackSets** deploy one template to many accounts and regions; and **drift detection** compares stack resources with their template (see the next section).

### CloudFormation vs Terraform, and the CDK

| Aspect | CloudFormation | Terraform / OpenTofu |
|---|---|---|
| Scope | AWS only | Any provider: AWS, other clouds, SaaS, Kubernetes |
| State | Managed by AWS | State file you store and lock |
| Language | YAML/JSON (or CDK code) | HCL (or CDK for Terraform) |
| Failure behaviour | Automatic rollback of the stack | Stops; partial progress kept in state |
| Preview | Change sets | `terraform plan` |
| New AWS features | Usually supported via AWS, sometimes lagging | Via the AWS provider, often quick |
| Cost | No charge for AWS resource types | Free CLI; paid HCP Terraform features optional |

Teams that want real programming languages use the **AWS CDK** (Cloud Development Kit): you write TypeScript, Java or Python classes, and `cdk synth` generates a CloudFormation template that is then deployed as a stack. Higher-level CDK constructs, such as one that creates a load-balanced Fargate service from a few lines, make it popular for application teams. Pulumi offers a similar code-first approach with its own engine.

The choice usually follows the organisation: AWS-only shops comfortable with AWS tooling often use CloudFormation or CDK; organisations spanning several clouds or managing SaaS (GitHub, Datadog, Cloudflare) alongside AWS usually standardise on Terraform or OpenTofu.

## State, drift and reviewable infra changes {#c14-iac-state-drift}

Declarative IaC needs to know three things: what you want (the code), what exists (the real cloud), and which real resources belong to which piece of code. **State** is the record of that last mapping. **Drift** is when the real resources no longer match the code because something changed them outside the IaC tool. A **reviewable change workflow** is the process that keeps code, state and reality in step and lets humans approve changes before they happen.

### What Terraform state is

After `apply`, Terraform writes a **state file** (`terraform.tfstate`, JSON) recording, for each resource address such as `aws_sqs_queue.orders`, the real-world ID (the queue URL) and its last-known attributes. On the next `plan`, Terraform uses state to know which real queue `aws_sqs_queue.orders` refers to, refreshes its attributes from AWS, and compares them with the configuration.

Without state, Terraform could not tell "this queue already exists and is mine" from "this is someone else's queue with the same name", or know what to delete when you remove a block. Delete the state and the next apply tries to create everything again, typically failing on name conflicts — while the real resources are now unmanaged.

State has three properties that drive best practice:

1. **It must be shared.** If state lives on one engineer's laptop, nobody else can safely apply. Use a **remote backend**: an S3 bucket with versioning (to recover from corruption), HCP Terraform, or another supported store.
2. **It must be locked.** Two simultaneous applies against the same state can corrupt it or create duplicate resources. Backends lock state during operations. For the S3 backend, Terraform 1.10 added native S3 locking (`use_lockfile = true`, shown earlier); before that a DynamoDB table was used for locking, which is now deprecated but still common in existing setups.
3. **It is sensitive.** State contains every attribute Terraform knows, including generated database passwords and other secrets, in plain text. Encrypt the bucket, restrict access tightly, and never commit state to Git.

Split state by environment and by blast radius — separate state for networking, for data stores and for each service — so one plan is small, fast and cannot accidentally touch everything. Refactors use `moved` blocks (or `terraform state mv`) so renaming a resource address does not destroy and recreate it; existing manually built resources can be adopted with `import` blocks (Terraform 1.5+).

CloudFormation keeps equivalent information inside the AWS service for each stack, so these state-handling concerns mostly disappear — one of its real advantages.

### Drift

**Drift** happens when someone changes a managed resource by hand: an engineer widens a security group during an incident, or a console user changes an instance type. The code now describes something that no longer exists.

Terraform detects drift during `plan` (it refreshes real attributes first) and proposes changing reality back to the code. `terraform plan -refresh-only` shows drift without proposing other changes, and `apply -refresh-only` accepts reality into state. CloudFormation offers **drift detection** on a stack, reporting each resource as `IN_SYNC`, `MODIFIED` or `DELETED` with the differing properties; it does not fix drift itself, so you update the template or revert the manual change.

A worked example: the code says the database security group allows port 5432 only from the app's security group. During an incident someone adds `0.0.0.0/0`. The next scheduled plan prints:

```output
  # aws_security_group_rule.db_ingress has changed
  ...
  ~ cidr_blocks = [
      - "0.0.0.0/0",
    ]
```

(Illustrative and trimmed.) The team now has a decision: revert (apply the code) or, if the change was right, put it in code. The worst option is to ignore it, because the next unrelated apply will silently revert it — possibly during another incident. Good teams run drift checks on a schedule, alert on drift, and restrict console write access in production so the IaC pipeline is the only normal path to change.

### Reviewable infrastructure changes

The goal is that infrastructure changes follow the same path as code: small, reviewed, automated and recorded.

```mermaid title="Pull-request workflow for infrastructure"
flowchart LR
    A["Branch: edit .tf"] --> B["Open pull request"]
    B --> C["CI: fmt, validate, lint, policy scan"]
    C --> D["CI: terraform plan, post to PR"]
    D --> E["Review the plan"]
    E --> F["Merge"]
    F --> G["CI: apply the saved plan"]
    G --> H["Scheduled drift check"]
```

In practice:

- **Plan in the pull request.** CI runs `plan` (or creates a CloudFormation change set) and posts the result as a PR comment; tools such as Atlantis or HCP Terraform do this automatically. Reviewers approve the *plan*, not only the code diff — the plan reveals replacements and deletions that a small code change can cause.
- **Apply from the pipeline only.** After merge, CI applies the saved plan using a dedicated IAM role (via OIDC, not stored keys). Humans keep read access in production consoles; write access is break-glass.
- **Gate dangerous actions.** Fail or require extra approval when a plan includes destroys or replacements of stateful resources. Policy-as-code (Open Policy Agent/Conftest, Sentinel, Checkov) can block, for example, public S3 buckets or unencrypted databases.
- **Promote through environments.** Apply to dev, then staging, then production with the same modules and different variables, so production changes have already run somewhere.
- **Keep secrets out of code.** Reference secrets from Secrets Manager or generate them, and remember they may still land in state.

## In real systems

A typical AWS organisation keeps a "platform" Terraform repository for shared foundations — accounts, VPCs, DNS, EKS or ECS clusters — and lets service teams own a small Terraform directory or CDK app next to their service for its queues, tables, IAM roles and ECS service definitions ([[c14-ecs]]). State lives in an encrypted, versioned S3 bucket per account with locking. Every PR gets a plan comment; merges apply automatically to dev and staging, and production applies wait for an approval. Nightly drift detection alerts the owning team.

## Trade-offs and alternatives

IaC trades a learning curve and process discipline for reproducibility, reviewability and speed at scale. Terraform gives breadth across providers but makes you manage state; CloudFormation removes state management and adds automatic rollback but works only on AWS and can be slower and more verbose; CDK and Pulumi offer real programming languages at the cost of more abstraction between the code and what is deployed. For a single throwaway experiment, the console is fine; for anything shared or long-lived, use code.

## Common mistakes

- **Local state or no locking.** Two people apply at once and corrupt state. Use a remote backend with locking.
- **Committing state or secrets to Git.** State contains secrets in plain text; encrypt and restrict it.
- **Approving a code diff without reading the plan.** A one-line rename can force a database replacement. Read `-/+` lines.
- **Fixing things by hand "just this once".** Creates drift that the next apply reverts. Put the fix in code.
- **Unpinned provider versions.** A provider major release changes behaviour unexpectedly. Pin with `~>` and commit the lock file.
- **One giant state for everything.** Slow plans, huge blast radius. Split by environment and layer.

## Interview perspective

Expect "why IaC?" (reproducibility, review, audit, speed), "what is Terraform state and how do you manage it in a team?" (remote, locked, encrypted, split by blast radius), "Terraform vs CloudFormation?" (multi-provider and state file vs AWS-native, managed state and rollback), and "how do you handle drift?" (detect with plan or drift detection, then either revert or codify; restrict manual changes). A strong answer mentions reviewing plans in pull requests and watching for forced replacements.

## Practice

1. Write a Terraform configuration that creates an S3 bucket with versioning and blocks public access, with the bucket name built from a variable.
2. Write the equivalent CloudFormation template.
3. A plan shows `-/+ aws_db_instance.main` with `# forces replacement` on `identifier`. Explain the risk and two ways to avoid it (keep the old name; use a `moved` block if only the address changed, not the real identifier).
4. Design a CI workflow for an infrastructure repository that prevents anyone applying an unreviewed change.

```quiz
Q: Why must Terraform state be stored remotely with locking in a team?
- [ ] Terraform cannot read local files in CI
- [x] Everyone must see the same mapping of code to real resources, and concurrent applies could corrupt it
- [ ] Locking makes plans run faster
- [ ] Remote state removes the need for a plan step
> State maps each resource address to a real resource. On one laptop, others apply blind and create duplicates; without locking, two applies can write conflicting state. Speed and the plan step are unrelated.
```

```quiz
Q: A plan line shows `-/+` for a database resource. What does that mean?
- [ ] The database will be updated in place with no downtime
- [ ] Terraform found drift and will ignore it
- [x] Terraform will destroy the database and create a new one, because a changed attribute cannot be updated in place
- [ ] The resource will be removed from state but kept in AWS
> `-/+` means replacement. For stateful resources that can lose data, so reviewers must catch it. Removing from state without deleting is `terraform state rm` or a `removed` block, not a plan action.
```

```quiz
Q: Which is a real difference between CloudFormation and Terraform?
- [ ] Only Terraform can preview changes
- [ ] Only CloudFormation is declarative
- [x] CloudFormation rolls a failed stack update back automatically; Terraform stops and keeps partial progress in state
- [ ] Terraform cannot manage AWS resources
> Both are declarative and both preview changes (change sets and plans). Their failure behaviour differs: CloudFormation reverts the stack, Terraform records what succeeded and continues on the next apply.
```

## Quick revision {#quick-revision}

- IaC = infrastructure defined in versioned files and applied by a tool; replaces click-ops.
- Benefits: reproducible environments, review before change, Git history/audit, reusable modules, policy scanning, drift detection.
- Terraform: providers, resources, data sources, variables, outputs, modules; references form a dependency graph. Workflow: `init` → `plan -out` → `apply plan`. Plan symbols `+`, `~`, `-`, `-/+` (replacement).
- Terraform licence changed to BSL in 1.6 (2023); OpenTofu is the MPL fork.
- CloudFormation: templates (YAML/JSON) → stacks; `!Ref`, `!GetAtt`, `!Sub`; change sets; automatic rollback; drift detection; CDK synthesises templates.
- State: maps code to real resources; remote, locked (S3 native lockfile since 1.10, DynamoDB before), encrypted, split by blast radius; contains secrets.
- Drift: out-of-band changes; detect via plan/`-refresh-only` or CFN drift detection; revert or codify; restrict console writes.
- Workflow: PR → lint/scan → plan posted → review plan → merge → pipeline applies saved plan → scheduled drift checks.

## Key takeaways {#key-takeaways}

- Treat infrastructure like code: everything shared or long-lived is defined in files, reviewed in pull requests and applied by automation.
- Terraform works across many providers using a state file you must store remotely, lock and protect.
- CloudFormation is AWS-native, manages state for you and rolls back failed updates automatically.
- Always review the plan or change set, especially replacements of stateful resources.
- Drift is a sign that change happened outside the process; detect it regularly and either revert it or put it into code.
