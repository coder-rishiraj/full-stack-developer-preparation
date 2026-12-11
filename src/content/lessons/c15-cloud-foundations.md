---
summary: Cloud computing lets you rent servers, storage and managed services on demand instead of buying hardware. You will learn what makes something "cloud", what AWS is and how its global infrastructure of Regions, Availability Zones and edge locations is organised, who is responsible for which part of security, and how to set up an account and reach it safely through the console and the CLI.
difficulty: beginner
minutes: 50
objectives:
  - Explain the defining characteristics of cloud computing and compare IaaS, PaaS and SaaS
  - Describe what AWS provides and how its services are grouped
  - Choose Regions and Availability Zones for a service based on latency, resilience, data rules and cost
  - Apply the shared responsibility model to EC2, RDS and Lambda
  - Configure secure console and CLI access and verify which identity a command uses
  - Set up a new account safely with MFA, no root access keys and budget alerts
---

## Introduction

Imagine launching a Spring Boot shop in 2005. Before the first customer arrives you buy servers, rent space in a data centre, wait weeks for delivery, install operating systems and guess how much capacity next year's sales will need. Guess too low and the site falls over on launch day; guess too high and expensive machines sit idle. Adding a second data centre for resilience doubles everything.

**Cloud computing** removes that up-front guess. A provider runs enormous data centres and rents their capacity to you through an API: you ask for a server, a database or a storage bucket, it exists within minutes, and you pay for what you use until you delete it. **Amazon Web Services (AWS)** is the largest such provider, and the rest of this track uses it.

This lesson builds the foundation for every AWS topic that follows: what the cloud is, how AWS is laid out physically, which security duties stay with you, and how you actually reach your account.

## Before you start

- [[c14-linux]] — you will run shell commands and edit small files.
- Basic networking: what an IP address, DNS and HTTPS are. [[c14-networking]] covers container networking if you want a refresher on the ideas.
- No prior cloud experience is assumed.

## The intuition

Owning servers is like owning a car: you pay up front, maintain it, and it sits unused most of the day. The cloud is closer to a mix of car rental and taxis. For steady needs you rent a car by the month (a long-running virtual server); for occasional trips you call a taxi and pay per ride (a function that runs per request). Someone else owns the fleet, services the engines and has spare cars when you suddenly need ten.

The analogy stops at responsibility. A taxi company is responsible for the whole trip; a cloud provider is responsible for the infrastructure but not for how you configure it. Leaving your storage bucket public is like leaving a rental car unlocked with your bag inside — the rental company did its part. That split is the shared responsibility model, covered below.

## What Is Cloud Computing {#c15-what-is-cloud}

**Cloud computing** is on-demand access, over a network, to a shared pool of configurable computing resources — servers, storage, databases, networking, software — that can be provisioned and released quickly with minimal effort from the provider. The widely used definition from the US National Institute of Standards and Technology (NIST, Special Publication 800-145) lists five essential characteristics:

| Characteristic | Meaning | Example |
|---|---|---|
| On-demand self-service | You provision resources yourself, without a human at the provider | Launching a server from the console or API |
| Broad network access | Resources are reachable over standard networks | Managing everything over HTTPS |
| Resource pooling | Many customers share the provider's hardware, isolated from each other | Your virtual machine runs on a host shared with others |
| Rapid elasticity | Capacity grows and shrinks quickly, often automatically | Adding servers during a sale, removing them after |
| Measured service | Usage is metered and billed | Paying per second of compute or per GB stored |

A rack of servers you rent by the year with a support ticket for every change is hosting, not cloud: it lacks self-service and elasticity.

### Why teams use it

The economic change is from **capital expenditure** (buying hardware up front) to **operational expenditure** (paying as you use). That lowers the cost of trying an idea and of failing. Elasticity means capacity follows demand instead of a forecast. Global reach means a team can run in Europe and Asia without building data centres there. Managed services mean a team can use a database, queue or load balancer without operating it. The cloud is not automatically cheaper: steady, predictable workloads can cost more than owned hardware, and careless usage produces surprising bills.

### Service models

The models differ in how much of the stack the provider manages:

| Model | You manage | Provider manages | AWS examples |
|---|---|---|---|
| **IaaS** (Infrastructure as a Service) | OS, runtime, app, data | Hardware, virtualisation, network | EC2 virtual machines |
| **PaaS** (Platform as a Service) | App and data | Also OS and runtime | Elastic Beanstalk, RDS, Lambda |
| **SaaS** (Software as a Service) | Your data and settings | Everything | Amazon WorkMail; outside AWS, Gmail |

Real services blur these lines — Lambda is often called **FaaS** (Functions as a Service) or "serverless" — but the question to ask stays the same: which layers do I still patch and configure?

### Deployment models

A **public cloud** is shared infrastructure run by a provider such as AWS, Azure or Google Cloud. A **private cloud** offers cloud-style self-service on infrastructure dedicated to one organisation. A **hybrid cloud** connects the two, common when some systems must stay in an existing data centre. **Multi-cloud** means using several public providers; it can reduce dependence on one vendor but multiplies the skills and tooling needed.

## What Is AWS {#c15-what-is-aws}

**Amazon Web Services (AWS)** is Amazon's cloud platform. It started offering public services in 2006 — Amazon S3 for storage and then Amazon EC2 for virtual servers — and now offers well over 200 services, all controlled through APIs. The console, the command-line tool, SDKs and infrastructure-as-code tools are different ways of calling the same APIs.

You do not need most of those services. A typical backend uses a dozen, grouped roughly like this:

| Area | Core services | Covered in |
|---|---|---|
| Compute | EC2 (virtual machines), Lambda (functions), ECS/EKS (containers) | [[c15-ec2]], [[c15-lambda]], [[c15-ecs]] |
| Storage | S3 (objects), EBS (block disks), EFS (shared files) | [[c15-s3]], [[c15-ebs-efs]] |
| Databases | RDS and Aurora (relational), DynamoDB (key-value) | [[c15-rds]], [[c15-dynamodb]] |
| Networking | VPC, Route 53 (DNS), load balancers, CloudFront (CDN) | [[c15-vpc]], [[c15-route53]] |
| Security | IAM, Secrets Manager, KMS | [[c15-iam]], [[c15-secrets-manager]] |
| Operations | CloudWatch, CloudTrail, CloudFormation | [[c15-cloudwatch]], [[c15-cloudtrail]] |

Two properties shape how you work with AWS. First, **everything is an API call**: clicking "Launch instance" in the console sends the same `RunInstances` request a script would send, which is why everything can be automated and why every action can be logged and permission-checked. Second, **you pay per resource while it exists**: a forgotten database keeps billing every hour until you delete it.

Every AWS resource has an **ARN** (Amazon Resource Name), a globally unique identifier such as `arn:aws:s3:::my-bucket` or `arn:aws:iam::123456789012:user/alice`. The twelve-digit number is the **account ID**; an AWS account is the container for resources, billing and security boundaries. Larger organisations use many accounts (production, staging, per team) grouped with AWS Organizations ([[c15-organizations-governance]]).

AWS is not the only choice; Microsoft Azure and Google Cloud offer equivalents for most services, with different names and strengths. The concepts in this track — regions, IAM, managed databases, shared responsibility — transfer between them.

## Regions, Availability Zones & Edge Locations {#c15-regions-azs-edge}

AWS's physical infrastructure has three levels, and choosing among them is one of your first architecture decisions.

### Regions

A **Region** is a separate geographic area, such as `us-east-1` (Northern Virginia), `eu-west-1` (Ireland) or `ap-south-1` (Mumbai). AWS operates more than 30 Regions and adds more regularly. Regions are isolated from each other: most services are **regional**, so a database created in `eu-west-1` lives there and does not appear in `us-east-1`. A few services are **global**, notably IAM, Route 53 and CloudFront.

Four questions decide the Region:

- **Latency** — choose a Region close to your users; a round trip from Europe to Virginia adds tens of milliseconds to every request.
- **Data rules** — laws and contracts may require data to stay in a country or the EU. Data does not leave a Region unless you configure it to.
- **Service availability** — new services and instance types do not launch in every Region at once.
- **Price** — the same resource costs different amounts in different Regions.

### Availability Zones

Each Region contains several **Availability Zones (AZs)** — typically three or more — named like `eu-west-1a`, `eu-west-1b`. An AZ is one or more discrete data centres with independent power, cooling and networking, physically separated from the other AZs in the Region (AWS describes them as being within about 100 km of each other) but connected by redundant, low-latency links.

AZs exist so you can survive a data-centre failure. If you run two copies of your service in `eu-west-1a` and `eu-west-1b` behind a load balancer, a fire or power loss in one AZ leaves the other serving traffic. Running everything in one AZ is cheaper and simpler but turns one facility's outage into your outage. That is why managed services offer "Multi-AZ" options ([[c15-rds-multi-az-read-replicas]]) and why load balancers and Auto Scaling groups spread instances across AZs.

One detail surprises people: AZ names are mapped per account. Your `us-east-1a` may be a different physical zone from another account's `us-east-1a`. When coordinating across accounts, use **AZ IDs** such as `use1-az1`, which are consistent.

### Edge locations and other extensions

**Edge locations** are many smaller sites in cities worldwide (hundreds of them, far more than Regions) that serve content close to users. CloudFront caches responses there, Route 53 answers DNS queries from them, and AWS Global Accelerator uses them as entry points. You do not run your application at edge locations; they accelerate delivery of what runs in a Region ([[c15-cloudfront]]).

AWS also offers **Local Zones** (smaller extensions of a Region placed in a large city for very low latency) and **Wavelength Zones** (inside telecom 5G networks). Most applications never need them.

```mermaid title="AWS global infrastructure"
flowchart TD
  U[Users worldwide] --> E["Edge locations (CloudFront, Route 53)"]
  E --> R["Region eu-west-1"]
  R --> A["AZ eu-west-1a"]
  R --> B["AZ eu-west-1b"]
  R --> C["AZ eu-west-1c"]
  A --> I1[App instance + DB primary]
  B --> I2[App instance + DB standby]
```

A beginner design rule follows: **pick one Region near your users, spread across at least two AZs, and put CloudFront in front of static content.** Multi-Region architectures are for strict disaster-recovery or global-latency needs and add real complexity.

## Shared Responsibility Model {#c15-shared-responsibility}

The **shared responsibility model** divides security and compliance duties between AWS and the customer. AWS's short form: AWS is responsible for security **of** the cloud; the customer is responsible for security **in** the cloud.

**Security of the cloud** covers the physical data centres, the hardware, the global network and the virtualisation layer that keeps your virtual machine isolated from your neighbour's. You cannot touch these, and AWS demonstrates its controls through third-party audits and certifications you can download from AWS Artifact.

**Security in the cloud** covers everything you configure: who has access (IAM users, roles, policies), what is reachable from the internet (security groups, bucket policies), whether data is encrypted, whether operating systems and applications are patched, and what your code does.

### The line moves with the service

| Duty | EC2 (IaaS) | RDS (managed DB) | Lambda (serverless) |
|---|---|---|---|
| Physical hardware, hypervisor | AWS | AWS | AWS |
| Guest operating system patches | **You** | AWS | AWS |
| Database engine patches | You (if you install it) | AWS (in maintenance windows you choose) | n/a |
| Runtime (JVM) updates | You | n/a | AWS patches the managed runtime; you move off deprecated versions |
| Network exposure (security groups) | You | You | You (VPC config, function URLs) |
| IAM permissions | You | You | You |
| Encryption settings, data, backups policy | You | You | You |
| Your application code and dependencies | You | You | You |

The more managed the service, the fewer layers you patch — but **identity, network exposure, data and code are always yours.** Most real cloud breaches are on the customer side: public S3 buckets, leaked access keys, overly broad IAM policies, unpatched instances. The provider's data centres are rarely the weak point.

A concrete case: you run PostgreSQL on RDS. AWS applies engine patches and replaces failed hardware. If you set the database to "publicly accessible", attach a security group allowing `0.0.0.0/0` on port 5432 and use a weak password, a breach is your responsibility, and AWS's certifications do not help.

## Management Console & AWS CLI {#c15-console-cli-access}

AWS offers several ways to call its APIs. The **AWS Management Console** is the web interface: good for learning, exploring and one-off inspection. The **AWS Command Line Interface (CLI)** is a command-line tool that maps commands to API calls: good for scripting and repeatable work. SDKs (for example the AWS SDK for Java 2.x) call the same APIs from code, and infrastructure-as-code tools such as CloudFormation and Terraform describe resources declaratively ([[c14-iac]]). Production changes should come from code and pipelines; the console is for looking.

### Signing in to the console

There are three kinds of console identity. The **root user** is the email address that created the account; it has unrestricted power, including closing the account. **IAM users** are long-lived identities inside one account. **IAM Identity Center** (formerly AWS SSO) gives people single sign-on to one or many accounts with temporary credentials, and is AWS's recommended way for humans to sign in. The console always shows the current Region in the top bar; a classic beginner confusion is "my instance disappeared", when the console was simply switched to another Region.

### Installing and configuring the CLI

Install AWS CLI version 2 from AWS's official installer, then give it credentials. With IAM Identity Center:

```bash title="configure-sso.sh"
aws configure sso          # prompts for the SSO start URL, Region, account and role
aws sso login --profile dev
```

For learning with an IAM user's access key (less safe, because the key is long-lived):

```bash title="configure-keys.sh"
aws configure --profile learn
# AWS Access Key ID, Secret Access Key, default region (e.g. eu-west-1), output (json)
```

The CLI stores settings in `~/.aws/config` and keys in `~/.aws/credentials`. A **profile** is a named set of credentials and settings; choose one with `--profile` or the `AWS_PROFILE` environment variable.

### Verifying who you are

Before any command that changes something, check which identity and account you are using:

```bash title="whoami.sh"
aws sts get-caller-identity --profile learn
```

```output
{
    "UserId": "AIDAEXAMPLEUSERID1234",
    "Account": "123456789012",
    "Arn": "arn:aws:iam::123456789012:user/alice"
}
```

(The values above are illustrative.) This call works without any special permission and is the fastest way to catch "I am pointed at production" mistakes.

### How the CLI finds credentials

The CLI and SDKs search a **credential provider chain** in order: command-line options, environment variables (`AWS_ACCESS_KEY_ID`, `AWS_SECRET_ACCESS_KEY`, `AWS_SESSION_TOKEN`, `AWS_PROFILE`), the shared config and credentials files, and finally credentials from the environment the code runs in, such as an EC2 instance profile or an ECS task role. That last step is why code on AWS should use **roles** and no stored keys at all ([[c15-iam-instance-profiles]]). An unexpected identity is usually an environment variable overriding the profile you meant.

A few everyday commands:

```bash title="everyday.sh"
aws s3 ls                                   # list buckets
aws ec2 describe-instances --region eu-west-1 \
  --query "Reservations[].Instances[].[InstanceId,State.Name]" --output table
```

`--query` filters the JSON response with JMESPath, and `--region` overrides the default for one command.

## Free Tier & Account Setup Basics {#c15-free-tier-basics}

Creating an AWS account needs an email address, a payment method and phone verification. Two things deserve attention from minute one: the account's security, and the bill.

### The Free Tier

The **AWS Free Tier** lets you try services without charge within limits. Its structure changed on **15 July 2025**. Accounts created from that date choose between a **free plan** and a **paid plan** and receive up to **USD 200 in credits** (USD 100 at sign-up and up to USD 100 more for completing introductory activities). On the free plan, the account is not charged until the credits are used up or six months pass, whichever comes first, after which it must be upgraded or it closes; some services are unavailable on the free plan. Accounts created before that date keep the older model of 12-month free allowances for specific services, such as a limited number of hours of small EC2 instances per month. Some services also have **always-free** allowances regardless of account age, such as one million Lambda requests per month. Because these terms change, check the AWS Free Tier page before relying on any figure.

Free allowances are narrow. An instance type outside the free list, a NAT gateway, an extra public IPv4 address, a running load balancer or data transfer out to the internet can all cost money. Free does not mean unlimited.

### First-hour security checklist

1. **Protect the root user.** Enable multi-factor authentication (MFA) on it ([[c15-iam-mfa]]), use a strong unique password, and never create access keys for it. Use root only for the few tasks that require it.
2. **Create an everyday identity.** Enable IAM Identity Center and create a user with administrator access for yourself, or, for a simple learning account, an IAM user with MFA. Sign in with that from now on.
3. **Set a budget.** In AWS Budgets, create a monthly cost budget (for example USD 10) with email alerts at 80% and 100% of actual and forecasted spend ([[c15-cost-explorer-budgets]]). Budgets alert; they do not stop spending by default.
4. **Choose a home Region** and use it consistently, so resources do not scatter across Regions where you forget them.
5. **Keep CloudTrail** event history in mind: it records API calls in your account for 90 days by default, which helps answer "who created this?" ([[c15-cloudtrail]]).

### Cleaning up

Delete what you create after each exercise: terminate instances, delete load balancers and NAT gateways, empty and delete test buckets, delete RDS databases (decide about the final snapshot, which is also billed). Stopping an EC2 instance stops compute charges but its EBS volumes still cost money. The Billing console and Cost Explorer show which services are charging you.

## In real systems

A company typically runs dozens of AWS accounts under AWS Organizations, with people signing in through IAM Identity Center connected to the corporate identity provider. Workloads run in one or two Regions chosen for user location and data rules, spread over three AZs. Infrastructure is defined in Terraform or CloudFormation and applied by pipelines using OIDC roles; humans use the console mostly to read. Security teams map controls to the shared responsibility model for audits, and budgets plus cost allocation tags keep spending visible per team.

## Trade-offs and alternatives

The cloud trades capital cost and hardware work for usage-based bills, vendor dependence and a large surface of configuration you must get right. Managed services save operational effort but limit control (you cannot tune every PostgreSQL setting on RDS) and can cost more than self-managed equivalents at scale. Multi-AZ improves availability at the cost of more resources and cross-AZ data transfer charges; multi-Region improves it further at much greater complexity. Steady, large workloads sometimes return to owned hardware; spiky or new ones benefit most from the cloud.

## Common mistakes

- **Using the root user daily or creating root access keys.** Fix: MFA on root, separate admin identity, no root keys.
- **Committing access keys to Git.** Bots scan public repositories within minutes. Fix: use SSO or roles; if a key leaks, deactivate it immediately.
- **Wrong Region in the console.** Resources seem to vanish. Fix: check the Region selector; pick a home Region.
- **One AZ for production.** Fix: at least two AZs behind a load balancer.
- **Assuming AWS secures everything.** Fix: apply the shared responsibility table; your IAM, network and data settings are yours.
- **No budget alert.** A forgotten resource runs for months. Fix: budgets on day one and cleanup after every exercise.

## Interview perspective

**"What is the difference between a Region and an AZ?"** A Region is a geographic area containing several isolated AZs; an AZ is one or more data centres with independent power and networking. Use multiple AZs for high availability, multiple Regions for disaster recovery or global latency.

**"Explain shared responsibility for RDS."** AWS: hardware, OS and engine patching, automated backups machinery. You: network exposure, IAM and database users, encryption choices, backup retention settings, and your data and queries.

**"How would you give a CI pipeline access to AWS?"** Not with stored keys: use an IAM role assumed through OIDC with least-privilege permissions.

**"Why use the CLI if the console exists?"** Repeatability, scripting and auditability; production changes should come from code.

```quiz
Q: Your service runs two EC2 instances in eu-west-1a behind a load balancer. What does this protect against?
- [x] One instance failing, but not the loss of the eu-west-1a Availability Zone
- [ ] Both instance failure and AZ failure
- [ ] The loss of the whole eu-west-1 Region
- [ ] Nothing, because load balancers need two Regions
> Two instances in the same AZ survive one instance dying, but a power or network failure of that AZ takes both down. Spreading across AZs protects against that; surviving a Region outage needs a multi-Region design. Load balancers work within one Region across AZs.
```

```quiz
Q: Under the shared responsibility model, who patches the guest operating system of an EC2 instance?
- [ ] AWS, because it owns the hardware
- [x] The customer, because EC2 is infrastructure as a service
- [ ] Nobody; EC2 images never need patches
- [ ] AWS, but only for Amazon Linux
> With EC2 you manage everything from the guest OS upward. AWS secures the physical host and hypervisor. Managed services such as RDS and Lambda move OS patching to AWS, which is a key reason teams choose them.
```

```quiz
Q: A teammate sets `AWS_PROFILE=dev`, yet `aws sts get-caller-identity` shows a different user. What is the likely cause?
- [ ] The dev profile is in the wrong Region
- [x] `AWS_ACCESS_KEY_ID` and `AWS_SECRET_ACCESS_KEY` are set in the environment and take precedence over the profile
- [ ] STS always shows the root user
- [ ] The CLI caches identities for 24 hours
> The credential chain checks explicit environment key variables before the shared config profile, so leftover exported keys silently win. Region does not change identity, STS reports whichever identity signed the call, and there is no 24-hour identity cache.
```

## Practice

1. Create a new account (or use an existing learning account) and complete the first-hour checklist: root MFA, everyday admin identity, a USD 10 budget with alerts.
2. Install AWS CLI v2, configure a profile, and run `aws sts get-caller-identity`. Then export a bogus `AWS_ACCESS_KEY_ID` and observe the error to see the credential chain in action.
3. For an app with users in Germany and a requirement that personal data stay in the EU, choose a Region and justify it on latency, data rules and price.
4. Fill in the shared responsibility table for a service not listed, such as S3 or ECS on Fargate.

## Quick revision {#quick-revision}

- Cloud (NIST): on-demand self-service, broad network access, resource pooling, rapid elasticity, measured service.
- IaaS (EC2) → PaaS (RDS, Beanstalk) → SaaS; FaaS/serverless (Lambda). Public, private, hybrid, multi-cloud.
- AWS: public since 2006, 200+ services, everything is an API call, pay while resources exist; ARN and 12-digit account ID.
- Region = geographic area (30+); AZ = isolated data centre(s) in a Region (usually 3+); edge locations = CDN/DNS points of presence. Most services regional; IAM, Route 53, CloudFront global.
- Choose Region by latency, data rules, service availability, price. Production across ≥2 AZs. AZ names differ per account; AZ IDs do not.
- Shared responsibility: AWS = of the cloud; you = in the cloud. Line moves with service; IAM, network exposure, data, code always yours.
- Access: console, CLI v2, SDKs, IaC. Prefer IAM Identity Center; `aws sts get-caller-identity`; credential chain: options → env vars → config files → instance/task role.
- Free Tier changed 15 July 2025: credits up to USD 200, free plan up to 6 months; older accounts keep 12-month offers; some always-free allowances.
- Day one: root MFA, no root keys, everyday identity, budget alerts, home Region, clean up.

## Key takeaways {#key-takeaways}

- The cloud replaces buying capacity ahead of time with renting it on demand through APIs, which changes both cost and speed of experimentation.
- Regions are chosen for users and rules; Availability Zones are how a single-Region system survives a data-centre failure.
- AWS secures the infrastructure; your configuration, identities and data remain your responsibility on every service.
- Every console click is an API call, so the same work can and should be automated and audited.
- Know which identity you are using before you change anything.
- Secure the root user and set a budget before building anything.
