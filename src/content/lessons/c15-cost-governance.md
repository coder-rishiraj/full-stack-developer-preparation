---
summary: Running on AWS well means more than launching services. You will learn how to see and cap what you spend, describe infrastructure as reviewable CloudFormation templates, judge a design against the Well-Architected pillars, organise many accounts under guardrails, and choose a strategy for moving existing systems to the cloud.
difficulty: intermediate
minutes: 55
objectives:
  - Explain how Cost Explorer, AWS Budgets and CloudWatch billing alarms differ and set up a layered spend alert
  - Read and write a small CloudFormation template and explain stacks, change sets, rollback and drift
  - Evaluate an architecture against the six Well-Architected pillars and name the trade-offs between them
  - Design a multi-account layout with AWS Organizations, OUs and service control policies
  - Choose among the 7 Rs migration strategies for a given workload and justify the choice
---

## Introduction

The earlier C15 lessons taught individual services: [[c15-ec2]] for servers, [[c15-s3]] for objects, [[c15-rds]] for databases, [[c15-vpc]] for networks. Knowing services is necessary, but teams that run real workloads on AWS hit a second set of problems that no single service solves:

- **Money.** The bill arrives after the fact, and a forgotten GPU instance or a runaway Lambda loop can cost more in a weekend than a team's monthly budget.
- **Repeatability.** Resources clicked together in the console cannot be reviewed, rebuilt in another Region, or compared with what was intended.
- **Quality.** "Does this design hold up?" needs a shared checklist, not one engineer's opinion.
- **Scale of organisation.** One account shared by every team and environment means one blast radius, one tangled bill and IAM policies nobody can reason about.
- **Getting there.** Most companies are not starting fresh; they have data centres full of systems that must move without breaking.

This lesson covers the AWS answers to each: **Cost Explorer, Budgets and billing alarms** for spend; **CloudFormation** for infrastructure as code; the **Well-Architected Framework** for design reviews; **AWS Organizations** for account governance; and the **7 Rs** for migration. They are grouped together because they are all about operating AWS responsibly rather than about any one workload.

## Before you start

- [[c15-iam]] — policies, the explicit-deny rule and roles; service control policies build directly on IAM policy logic.
- [[c14-iac]] — why infrastructure belongs in version-controlled code; this lesson shows AWS's native tool for it.
- [[c15-cloudwatch]] — metrics and alarms; billing alarms are ordinary CloudWatch alarms on a special metric.
- [[c15-ec2-pricing-models]] — On-Demand, Reserved Instances, Savings Plans and Spot, which drive most compute cost decisions.

## The intuition

Think of an AWS estate as a household. **Cost Explorer** is the bank statement you study to see where the money went. **Budgets and billing alarms** are the text message your bank sends when spending crosses a limit. **CloudFormation** is the written floor plan the builders follow, so the house can be rebuilt identically and every change is drawn before it is built. The **Well-Architected Framework** is the building inspector's checklist. **AWS Organizations** is the arrangement where each family member gets their own card with their own limits, but one statement pays for all. **Migration strategies** are the choices when moving house: throw something away, bring it as it is, or rebuild it to fit the new place.

The analogy breaks at one point that matters: a bank can decline a card at the limit, but **AWS budgets do not stop spending by default**. They notify. Hard enforcement needs actions you configure yourself, which this lesson covers.

## Cost Explorer, Budgets & Billing Alarms {#c15-cost-explorer-budgets}

AWS charges for what you use, metered per second, per request or per gigabyte. That model is cheap for small, spiky workloads and dangerous when nobody is watching, because nothing stops a resource from running and billing. AWS gives you three complementary tools: **Cost Explorer** to analyse spend after it happens, **AWS Budgets** to compare spend against a plan and alert, and **CloudWatch billing alarms** as a simple account-wide tripwire.

### Cost Explorer: where did the money go?

**Cost Explorer** is the analysis view in the Billing and Cost Management console. It shows cost and usage as charts and tables you can filter and group by service, linked account, Region, usage type, purchase option and **cost allocation tags**. By default it covers the recent months of history (13 months, with an opt-in for longer monthly history) and offers a forecast of future spend based on past usage. Data is refreshed at least once a day, so it is not a real-time meter. It also has a programmatic API (`ce:GetCostAndUsage`), which is charged per request, unlike the console.

The most useful habit is **grouping by tag**. If every resource carries tags such as `team=payments` and `env=prod`, one chart tells you what each team and environment costs. Two details trip people up. First, a tag must be **activated as a cost allocation tag** in the Billing console before it appears in Cost Explorer. Second, activation is not retroactive: costs incurred before activation are not attributed to the tag. Tag early, and enforce tags with policy (see [[c15-organizations-governance|Organizations]] below) so untagged resources are rare.

Cost Explorer also hosts **rightsizing recommendations** (EC2 instances that are consistently under-used) and **Savings Plans and Reserved Instance recommendations** based on your steady usage. Related services worth knowing: **Cost Anomaly Detection** uses machine learning on your spend history to flag unusual increases per service or tag, and the **Cost and Usage Report** (now delivered through Data Exports) writes line-item billing data to S3 for analysis in Athena or a BI tool.

### AWS Budgets: alert before it is too late

An **AWS Budget** is a target amount plus alert rules. You create one per thing you care about: the whole account's monthly cost, one team's tagged spend, EC2 usage hours, or the utilisation of your Savings Plans. Budget types are **cost**, **usage**, **Savings Plans / Reserved Instance utilisation** and **coverage**. Each alert fires on either:

- **Actual** spend crossing a percentage of the budget (for example 80%), or
- **Forecasted** spend for the period crossing a percentage (for example 100%).

Alerts go to email addresses or an **Amazon SNS** topic, which can fan out to Slack, PagerDuty or a Lambda function. The forecasted alert is the valuable one: it warns early in the month that you are *on course* to overspend, while there is still time to act.

The program below imitates both alerts with a naive linear forecast (month-to-date spend divided by days elapsed, times days in the month). AWS uses its own forecasting model, so its numbers will differ, but the behaviour is the same: someone launches extra instances on day 6, and the forecast alert fires on day 7, long before the actual-80% alert would.

```java title="BudgetCheck.java"
public class BudgetCheck {
    public static void main(String[] args) {
        double budget = 500.00;
        int daysInMonth = 30;
        double[] daily = {12.10, 11.80, 12.40, 13.00, 12.70, 31.50,
                          32.20, 31.90, 33.10, 32.60, 32.40, 33.00};
        double mtd = 0;
        boolean actualSent = false, forecastSent = false;
        for (int day = 1; day <= daily.length; day++) {
            mtd += daily[day - 1];
            double forecast = mtd / day * daysInMonth;   // naive linear forecast
            String note = "";
            if (!forecastSent && forecast > budget) { forecastSent = true; note += " FORECAST>100%"; }
            if (!actualSent && mtd > 0.8 * budget) { actualSent = true; note += " ACTUAL>80%"; }
            System.out.printf("day %2d  mtd %7.2f  forecast %7.2f%s%n", day, mtd, forecast, note);
        }
    }
}
```

```output
day  1  mtd   12.10  forecast  363.00
day  2  mtd   23.90  forecast  358.50
day  3  mtd   36.30  forecast  363.00
day  4  mtd   49.30  forecast  369.75
day  5  mtd   62.00  forecast  372.00
day  6  mtd   93.50  forecast  467.50
day  7  mtd  125.70  forecast  538.71 FORECAST>100%
day  8  mtd  157.60  forecast  591.00
day  9  mtd  190.70  forecast  635.67
day 10  mtd  223.30  forecast  669.90
day 11  mtd  255.70  forecast  697.36
day 12  mtd  288.70  forecast  721.75
```

At day 12 actual spend is only 58% of the budget, so an actual-only alert would stay silent for days more. Each alert also fires once per budget period, which is why the code tracks `forecastSent` and `actualSent`.

**Budget actions** go one step further: when a threshold is crossed, AWS can apply an IAM policy or a service control policy (for example, one that denies launching new EC2 instances) or stop specific EC2 or RDS instances, either automatically or after someone approves. Use them for sandbox accounts where a hard brake is acceptable; avoid automatic stops in production, where an outage costs more than the bill. AWS charges a small daily fee per budget beyond a free allowance; check the current Budgets pricing page.

### CloudWatch billing alarms

The oldest mechanism is a **CloudWatch alarm on the `EstimatedCharges` metric** in the `AWS/Billing` namespace. It is the account's estimated charges for the month to date, optionally broken down by service. Two rules: you must first turn on **"Receive CloudWatch billing alerts"** in the Billing preferences, and the metric only exists in **US East (N. Virginia), `us-east-1`**, whatever Region your workloads run in. The alarm sends to an SNS topic, as any CloudWatch alarm does.

Billing alarms only look at actual month-to-date charges, so they cannot forecast. They remain useful as a simple, independent backstop.

### Putting it together

| Tool | Answers | Forecasts | Granularity | Typical use |
|---|---|---|---|---|
| Cost Explorer | Where did money go? | Yes (view) | Service, account, tag, Region | Monthly review, finding waste |
| AWS Budgets | Are we on track against plan? | Yes (alerts) | Any filter including tags | Per-team and per-account alerts, actions |
| Billing alarm | Has total spend passed X? | No | Account, per service | Simple backstop in `us-east-1` |
| Cost Anomaly Detection | Is this spend unusual? | Learns baseline | Service, account, tag | Catching surprises you did not set limits for |

A sensible new-account setup is: one monthly cost budget with a forecasted-100% and an actual-80% alert to an SNS topic the team watches, a billing alarm as backstop, Cost Anomaly Detection on, and mandatory `team` and `env` tags activated for cost allocation. The free tier rules that apply to new accounts are covered in [[c15-free-tier-basics]].

## CloudFormation Overview {#c15-cloudformation}

**AWS CloudFormation** is AWS's built-in infrastructure-as-code service. You describe the resources you want in a **template**, a JSON or YAML file, and CloudFormation creates, updates and deletes them for you as one unit called a **stack**. It is the AWS-native counterpart to Terraform, which [[c14-terraform]] covers; the general case for IaC is in [[c14-iac]].

Why bother, when the console works? Because a template is text. It can live in Git, be reviewed in a pull request, be deployed identically to dev, staging and prod, and be re-run to rebuild an environment after a disaster. A console click leaves no record of intent.

### Anatomy of a template

Only the `Resources` section is required. The others make templates reusable.

```yaml title="bucket-stack.yaml"
AWSTemplateFormatVersion: "2010-09-09"
Description: Upload bucket and a queue that receives its events

Parameters:
  Env:
    Type: String
    AllowedValues: [dev, prod]

Conditions:
  IsProd: !Equals [!Ref Env, prod]

Resources:
  UploadQueue:
    Type: AWS::SQS::Queue
    Properties:
      MessageRetentionPeriod: 345600

  UploadBucket:
    Type: AWS::S3::Bucket
    DeletionPolicy: Retain
    Properties:
      BucketName: !Sub "acme-${Env}-uploads-${AWS::AccountId}"
      VersioningConfiguration:
        Status: !If [IsProd, Enabled, Suspended]
      Tags:
        - Key: env
          Value: !Ref Env

Outputs:
  BucketArn:
    Value: !GetAtt UploadBucket.Arn
    Export:
      Name: !Sub "${Env}-upload-bucket-arn"
```

Read it top to bottom. **`Parameters`** are inputs supplied at deploy time (`Env`). **`Conditions`** are booleans computed from parameters. **`Resources`** declares each resource with a **logical ID** (`UploadBucket`), a **type** (`AWS::S3::Bucket`) and properties. **`Outputs`** publish values; an `Export` lets another stack read them with `Fn::ImportValue`. Other optional sections are `Mappings` (lookup tables, for example AMI IDs per Region), `Metadata`, `Rules` and `Transform` (macros such as AWS SAM).

**Intrinsic functions** connect the pieces. `!Ref` returns a parameter's value or a resource's primary identifier (for a bucket, its name). `!GetAtt` returns another attribute (`UploadBucket.Arn`). `!Sub` substitutes variables into a string, including **pseudo parameters** such as `AWS::AccountId` and `AWS::Region`. `!If` picks a value by condition. When one resource references another, CloudFormation infers the dependency and creates them in the right order; `DependsOn` forces an order when no reference exists.

The template above was not deployed while writing this lesson. To check one yourself, `aws cloudformation validate-template --template-body file://bucket-stack.yaml` checks syntax, and the open-source `cfn-lint` catches far more (invalid property names, wrong types).

### Stacks, updates and rollback

You deploy with the console or the CLI:

```bash
aws cloudformation deploy \
  --stack-name uploads-dev \
  --template-file bucket-stack.yaml \
  --parameter-overrides Env=dev
```

CloudFormation compares the template with the stack's current state and works out which resources to create, update or delete. Some property changes update a resource in place; others (such as changing `BucketName`) require **replacement**, meaning a new resource is created and the old one deleted. That is why you should preview updates with a **change set**: CloudFormation lists every planned action, including `Replacement: True`, and executes only when you approve. (`aws cloudformation deploy` creates and executes a change set for you; add `--no-execute-changeset` to only create it.)

If any resource fails during create or update, CloudFormation by default **rolls back** the whole stack to its last good state. This all-or-nothing behaviour is a major reason to prefer it over scripts that half-finish.

Deleting a stack deletes its resources, which is dangerous for data. **`DeletionPolicy: Retain`** keeps the resource (as on the bucket above); `Snapshot` takes a final snapshot of supported resources such as RDS instances and EBS volumes. **Termination protection** on the stack blocks accidental deletion entirely.

### Drift

If someone edits a stack's resource in the console, reality no longer matches the template. **Drift detection** reports which resources and properties differ. CloudFormation does not automatically fix drift; the cure is a process rule that production changes go through templates only, backed by IAM so humans cannot edit managed resources directly. Drift in general is discussed in [[c14-iac-state-drift]].

### Scaling up

**Nested stacks** split a large template into reusable pieces. **StackSets** deploy one template to many accounts and Regions, which is how organisations roll out baseline resources (a logging bucket, a security role) to every account. The **AWS CDK** lets you write infrastructure in TypeScript, Python or Java and *synthesises* CloudFormation templates, and **AWS SAM** is a CloudFormation transform with shorthand for serverless apps. Both still deploy through CloudFormation, so stacks, change sets and rollback all still apply.

## Well-Architected Framework Pillars {#c15-well-architected}

The **AWS Well-Architected Framework** is AWS's published set of best practices for designing and running workloads in the cloud, organised into **six pillars**. Each pillar has design principles and a list of questions a team answers about its workload. The free **AWS Well-Architected Tool** in the console walks you through the questions, records answers and produces a list of high- and medium-risk issues. **Lenses** add domain-specific questions (for example serverless, SaaS or machine learning).

Its value is that it turns "is this a good design?" into specific questions that can be answered with evidence, and it reminds you of areas you forgot.

| Pillar | Core question | Example practices |
|---|---|---|
| **Operational excellence** | Can we run, observe and improve it? | Infrastructure as code, small reversible changes, runbooks, learning from incidents |
| **Security** | Are data and systems protected? | Least-privilege IAM, encryption at rest and in transit, traceability with CloudTrail, automated security checks |
| **Reliability** | Does it recover from failure and meet demand? | Multi-AZ deployments, health checks with automatic replacement, backups that are tested, quotas planned |
| **Performance efficiency** | Does it use resources well as demand changes? | Right instance or service types, managed and serverless services, caching, measuring before tuning |
| **Cost optimisation** | Does it deliver value at the lowest price? | Tagging and cost attribution, rightsizing, Savings Plans for steady load, turning off idle resources |
| **Sustainability** | Does it minimise environmental impact? | Maximising utilisation, efficient Regions and hardware, deleting unused data |

Sustainability was added as the sixth pillar in December 2021; older material lists five.

### Pillars trade off against each other

The pillars are not independent scores to maximise. Running a database **Multi-AZ** ([[c15-rds-multi-az-read-replicas]]) improves reliability and roughly doubles the instance cost. Encrypting everything with customer-managed KMS keys strengthens security and adds per-request cost and operational work. Caching improves performance and adds a consistency risk. A good review names these trade-offs explicitly and decides them per workload: an internal reporting tool might accept single-AZ to save money; a payments API should not.

### Using it well

Run a review before launch and repeat it after major changes or periodically. Treat the output as a backlog: each high-risk issue becomes a ticket with an owner. Avoid the failure mode of treating the review as an audit to pass; its purpose is to surface risks you accept knowingly rather than by accident.

## Organizations & Account Governance Basics {#c15-organizations-governance}

An **AWS account** is the strongest isolation boundary AWS offers: IAM, quotas, billing and most resources are scoped to it. **AWS Organizations** lets you create and manage many accounts centrally, so you can give each team and environment its own account instead of sharing one.

### Why many accounts?

In a single shared account, a developer's experiment and the production database live side by side. One over-broad IAM policy, one exhausted service quota or one compromised key affects everything, and the bill is one number. Separate accounts give each workload its own **blast radius**, its own quotas, clean cost attribution and simple IAM ("everyone in the sandbox account is admin; nobody is in prod"). The common pattern is separate accounts per environment (dev, staging, prod) and per team or product, plus shared accounts for logging, security tooling and networking.

### The structure

- The **management account** creates the organisation and pays the bill. Keep workloads out of it; it is special and cannot be restricted by SCPs.
- **Member accounts** hold workloads.
- **Organizational units (OUs)** group accounts in a tree under the **root**, for example `Security`, `Infrastructure`, `Workloads/Prod`, `Workloads/NonProd`, `Sandbox`. Policies attached to an OU apply to every account beneath it.

```mermaid title="A typical multi-account layout"
flowchart TD
  R["Root"] --> M["Management account (billing only)"]
  R --> S["OU: Security"]
  R --> W["OU: Workloads"]
  R --> X["OU: Sandbox"]
  S --> L["Log archive account"]
  S --> A["Security tooling account"]
  W --> P["OU: Prod"]
  W --> N["OU: NonProd"]
  P --> P1["payments-prod"]
  N --> N1["payments-dev"]
  X --> D1["dev-alice"]
```

### Consolidated billing

Every member account's charges roll up to the management account's single bill. Usage is aggregated for **volume pricing tiers** (for example S3 storage tiers), and Reserved Instance and Savings Plans discounts can be **shared** across accounts by default. Cost Explorer then breaks the bill down per linked account, which is often clearer than tags.

### Service control policies

A **service control policy (SCP)** is a JSON policy attached to the root, an OU or an account that sets the **maximum permissions** available in the affected member accounts. The key rule: **SCPs never grant anything**. An action is allowed only if the SCPs permit it *and* an IAM policy in the account grants it. SCPs affect every IAM user and role in member accounts, including the account's **root user**, but they do not affect the management account and do not apply to service-linked roles.

By default, the AWS-managed `FullAWSAccess` SCP is attached everywhere, so nothing is restricted until you add deny statements. A common guardrail denies use of unapproved Regions while exempting global services:

```json title="deny-unapproved-regions.json"
{
  "Version": "2012-10-17",
  "Statement": [
    {
      "Sid": "DenyOutsideApprovedRegions",
      "Effect": "Deny",
      "NotAction": ["iam:*", "organizations:*", "sts:*", "support:*", "cloudfront:*", "route53:*", "budgets:*"],
      "Resource": "*",
      "Condition": {
        "StringNotEquals": { "aws:RequestedRegion": ["eu-west-1", "eu-central-1"] }
      }
    }
  ]
}
```

Other typical SCPs deny leaving the organisation, disabling CloudTrail ([[c15-cloudtrail]]) or GuardDuty, and creating IAM users with access keys. Test SCPs on a sandbox OU first: an over-broad deny can lock out every team at once. The exact list of global services to exempt depends on what you use; this one is an illustration, not a complete list.

Organizations also offers **tag policies** (standardise tag keys and values), **backup policies**, and **resource control policies (RCPs)**, introduced in November 2024, which cap the permissions on resources such as S3 buckets regardless of who calls them.

### Control Tower and Identity Center

Setting all this up by hand is work. **AWS Control Tower** builds a **landing zone** on top of Organizations: a recommended OU structure, a log archive and audit account, centralised CloudTrail, an **Account Factory** for creating new accounts with baselines, and **controls** (formerly "guardrails") implemented as SCPs, AWS Config rules and CloudFormation hooks. **IAM Identity Center** gives people a single sign-on into the accounts with permission sets, instead of IAM users in each account (see [[c15-iam-federation-saml]]).

## Migration Strategies Overview {#c15-migration-overview}

A **migration strategy** is the decision about *how* each existing application moves to the cloud, or whether it moves at all. AWS describes seven options, the **7 Rs**. They are decided per application, not once for the company, after an inventory of what runs, what it depends on and what it costs.

| Strategy | What happens | Effort | When it fits |
|---|---|---|---|
| **Retire** | Switch it off | Lowest | Nobody uses it; the inventory often finds 10% or more of apps like this |
| **Retain** | Keep it where it is for now | None now | Recently upgraded, compliance-bound, or not worth moving yet |
| **Rehost** ("lift and shift") | Move servers as they are to EC2 | Low | Deadline-driven exits from a data centre; modernise later |
| **Relocate** | Move a whole platform without changes, e.g. VMware to VMware Cloud on AWS | Low | Large virtualised estates |
| **Replatform** ("lift, tinker and shift") | Small changes to use managed services, e.g. self-run MySQL to Amazon RDS | Medium | Cut operational work without rewriting |
| **Repurchase** ("drop and shop") | Replace with a SaaS product | Medium | Commodity functions such as CRM or email |
| **Refactor / re-architect** | Redesign cloud-natively, e.g. monolith to containers or serverless | Highest | The app's limits block the business and the benefit justifies the cost |

The trade-off runs along one line: the less you change, the faster and safer the move, and the fewer cloud benefits you get. Rehosting a server that sits idle 90% of the time just moves the waste to AWS. Refactoring captures elasticity and managed services but is a software project with all the risks of one. Many organisations rehost first to meet a deadline, then replatform or refactor the most valuable applications afterwards.

### The process and the tools

AWS frames large migrations in three phases: **assess** (inventory, total cost of ownership, business case), **mobilize** (landing zone, skills, detailed plan, a pilot migration) and **migrate and modernise** (move applications in waves). Grouping applications into **waves** by their dependencies matters: moving an app without the database it calls fifty times per request turns a local call into a cross-network one and can make it dramatically slower.

The tools map to the strategies. **AWS Application Migration Service (MGN)** continuously replicates source servers into AWS and launches them as EC2 instances for rehosting. **AWS Database Migration Service (DMS)** copies databases with ongoing change replication so the cut-over window is short, and the **Schema Conversion Tool** helps when the engine changes (for example Oracle to PostgreSQL). **DataSync** moves file data over the network, and the **Snow family** ships physical devices when the network is too slow for the volume (see [[c15-storage-gateway-snow]]). **Migration Hub** tracks progress across tools.

## Worked example: governing a new product team

A company is launching a new product team. Bringing the five ideas together:

1. **Accounts.** Control Tower's Account Factory creates `checkout-dev` and `checkout-prod` in the `NonProd` and `Prod` OUs. The OU-level SCPs already deny unapproved Regions and disabling CloudTrail, so the team cannot opt out of either.
2. **Infrastructure.** The team writes CloudFormation (or CDK) for its VPC, ECS service and database. The pipeline creates a change set on every pull request, a reviewer reads it, and merge executes it in dev and then prod. Console access in prod is read-only, which prevents drift.
3. **Spend.** Each account gets a monthly cost budget with forecasted-100% and actual-80% alerts to the team's SNS topic. The dev account also has a budget action that applies a deny-`ec2:RunInstances` SCP at 120%. Required tags `team` and `env` are enforced by tag policy and activated for cost allocation.
4. **Review.** Before launch, the team runs a Well-Architected review. It flags a single-AZ database as a high reliability risk; the team switches prod to Multi-AZ and accepts the cost, and leaves dev single-AZ.
5. **Migration.** The legacy order-history service is replatformed: its self-managed MySQL moves to RDS with DMS replication, and the application code is unchanged.

## Common mistakes

- **Assuming a budget stops spending.** Budgets alert; only budget actions or your own automation take action. Production accounts usually should not auto-stop.
- **Creating the billing alarm in the wrong Region.** `EstimatedCharges` exists only in `us-east-1`, and only after billing alerts are enabled.
- **Tagging after the fact.** Cost allocation tags only attribute costs from activation onward. Define and enforce tags before the first resource.
- **Editing CloudFormation-managed resources by hand.** The next stack update may silently revert the change or fail. Change the template instead.
- **Updating a stack without a change set.** A renamed property can trigger replacement of a database. Read the change set and protect data with `DeletionPolicy`.
- **Expecting an SCP to grant access.** SCPs only limit. The IAM policy in the account must still allow the action.
- **Running workloads in the management account.** SCPs do not apply there, so guardrails do not protect it.
- **Rehosting everything and expecting savings.** Lift-and-shift of oversized, always-on servers often costs more than the data centre did. Rightsize during or soon after the move.

## Interview perspective

**"How would you stop a surprise AWS bill?"** A strong answer layers controls: forecast-based budget alerts per account and team, a billing alarm backstop, Cost Anomaly Detection, enforced cost allocation tags, SCPs that block expensive or unapproved services in sandbox accounts, and budget actions where a hard stop is acceptable. Mention that alerts are delayed by billing data latency of hours, so they are not instant.

**"CloudFormation versus Terraform?"** CloudFormation is AWS-native, keeps state for you inside the service, rolls back failed deployments automatically and supports new AWS features through its registry; Terraform is multi-cloud, has a large provider ecosystem and a plan/apply workflow, and requires you to manage its state file. Both are valid; consistency within a team matters more than the choice.

**"What is an SCP and how does it interact with IAM?"** An organisation-level permission boundary. The effective permission is the intersection of SCPs and IAM policies, and an explicit deny anywhere wins. Follow-up: SCPs do not affect the management account or service-linked roles.

**"Name the Well-Architected pillars."** All six, including sustainability, and ideally one trade-off between two of them.

**"How would you migrate a monolith with an Oracle database?"** Probably replatform first: rehost the app tier with MGN or containers, move the database with DMS (plus Schema Conversion Tool if changing to PostgreSQL), cut over with ongoing replication, then refactor pieces later where the value justifies it.

## Practice

1. Write the CloudFormation template for a single SQS queue with a dead-letter queue, where the main queue's `RedrivePolicy` references the DLQ's ARN with `!GetAtt`. Explain how CloudFormation knows to create the DLQ first.
2. Modify `BudgetCheck.java` so that it also prints the first day on which actual spend passes 100%, assuming the day-12 rate continues. On which day does it happen?
3. Write an SCP that denies `ec2:RunInstances` unless the instance type is in a short allowed list (hint: the `ec2:InstanceType` condition key). Where in the OU tree would you attach it?
4. For each of these, pick one of the 7 Rs and justify it: a ten-year-old intranet wiki used by twelve people; a payroll system already sold as SaaS by its vendor; a busy Java service on self-managed PostgreSQL.

```quiz
Q: A team's monthly AWS Budget alert is set to "actual spend above 100%". On day 20 the bill is at 70% and climbing fast. What should they have configured to hear about this earlier?
- [ ] A CloudWatch billing alarm in their workload's Region
- [x] A forecasted-spend alert, which fires when spend is on course to exceed the budget
- [ ] A Cost Explorer report filtered by tag
- [ ] A larger budget amount
> A forecasted alert compares projected end-of-period spend with the budget, so it fires early in the month when the trend changes. A billing alarm only watches actual charges and must live in us-east-1, and Cost Explorer is a report you have to look at, not an alert.
```

```quiz
Q: An SCP attached to the Prod OU allows only `s3:*` and `ec2:*`. A role in a prod account has an IAM policy allowing `dynamodb:PutItem`. What happens when the role calls `PutItem`?
- [ ] It succeeds because IAM policies take precedence over SCPs
- [x] It is denied because the action is outside the SCP's maximum permissions
- [ ] It succeeds only if the caller is the account's root user
- [ ] It succeeds because SCPs only apply to the management account
> The effective permission is the intersection of SCPs and IAM policies. The SCP does not permit DynamoDB, so no IAM policy in the account can grant it, and SCPs apply to member accounts' root users too. They do not apply to the management account.
```

```quiz
Q: You change a property in a CloudFormation template that requires replacing an RDS instance. What is the safest way to deploy?
- [ ] Edit the instance in the console first, then update the stack
- [ ] Delete the stack and recreate it
- [x] Create a change set, review the Replacement flag, and protect data with a snapshot or DeletionPolicy before executing
- [ ] Run drift detection
> A change set shows exactly which resources will be replaced before anything happens. Console edits cause drift, deleting the stack deletes the data, and drift detection only reports differences between template and reality.
```

## Quick revision {#quick-revision}

- **Cost Explorer**: analyse cost and usage by service, account, Region, tag; forecasts; daily-refresh, not real time; rightsizing and Savings Plans recommendations.
- **Cost allocation tags** must be activated in Billing and are not retroactive.
- **AWS Budgets**: cost, usage, RI/SP utilisation and coverage; alerts on actual or forecasted thresholds to email or SNS; **budget actions** can apply IAM/SCP policies or stop EC2/RDS. Budgets alert, they do not cap by default.
- **Billing alarm**: CloudWatch alarm on `AWS/Billing` `EstimatedCharges`; enable billing alerts first; **only `us-east-1`**.
- **Cost Anomaly Detection** flags unusual spend; **CUR / Data Exports** gives line items in S3.
- **CloudFormation**: template (JSON/YAML) → stack. Only `Resources` required; `Parameters`, `Mappings`, `Conditions`, `Outputs` (exports), `Transform`.
- Intrinsics: `Ref`, `GetAtt`, `Sub`, `If`, `ImportValue`; pseudo parameters `AWS::AccountId`, `AWS::Region`.
- **Change sets** preview updates (watch `Replacement`); automatic **rollback** on failure; `DeletionPolicy` Retain/Snapshot; termination protection; **drift detection** reports, does not fix; nested stacks, StackSets; CDK and SAM compile to CloudFormation.
- **Well-Architected**: six pillars, operational excellence, security, reliability, performance efficiency, cost optimisation, sustainability (added 2021); WA Tool and lenses; pillars trade off.
- **Organizations**: management account, member accounts, OUs under root; consolidated billing with shared volume tiers and RI/SP discounts.
- **SCPs** set maximum permissions, never grant; affect member root users; not the management account or service-linked roles; default `FullAWSAccess`.
- Tag policies, backup policies, RCPs; **Control Tower** landing zone, Account Factory, controls; **IAM Identity Center** for SSO.
- **7 Rs**: retire, retain, rehost, relocate, replatform, repurchase, refactor. Less change = faster move, fewer cloud benefits.
- Tools: MGN (rehost), DMS + SCT (databases), DataSync, Snow family, Migration Hub; phases assess → mobilize → migrate and modernise, in dependency-aware waves.

## Key takeaways {#key-takeaways}

- Spend control is layered: analyse with Cost Explorer, alert early with forecasted budgets, backstop with a billing alarm, and attribute cost with activated tags.
- AWS budgets notify; stopping spend needs budget actions or SCPs you configure deliberately.
- CloudFormation turns infrastructure into reviewable text; change sets, rollback and deletion policies make updates safe, and drift is prevented by process rather than tooling.
- The Well-Architected pillars are a checklist for finding risks, and good designs state which trade-offs between pillars they accept.
- Many accounts under Organizations give isolation and clear billing; SCPs are guardrails that cap, never grant, what member accounts can do.
- Migration is decided per application among the 7 Rs, trading speed of the move against how much cloud value you capture.
