---
summary: Amazon Elastic Kubernetes Service (EKS) runs a Kubernetes control plane for you on AWS while your workloads run on nodes in your own VPC. You will learn what AWS manages and what you still own, how nodes, networking and IAM fit together, and how to decide between EKS and ECS.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what the EKS managed control plane does and which responsibilities remain with your team
  - Compare managed node groups, self-managed nodes, Fargate, Karpenter and Auto Mode as ways to run pods
  - Calculate how many pods a node can hold under the default VPC CNI and explain why IP planning matters
  - Explain how pods get AWS credentials through IRSA or EKS Pod Identity instead of static keys
  - Choose between EKS and ECS for a given team and workload and justify the decision
---

## Introduction

[[c14-kubernetes|Kubernetes]] has become the common language for running containers: Deployments, Services, ConfigMaps, Helm charts and a huge ecosystem of tools built on them. But a Kubernetes cluster has two halves. The **data plane** is the machines (nodes) where your containers run. The **control plane** is the brain: the API server that `kubectl` talks to, **etcd** (the database that stores every object in the cluster), the scheduler that places pods, and controllers that keep reality matching what you declared ([[c14-k8s-components]]).

Running the control plane yourself is hard. etcd must be replicated across machines and backed up; the API server must be highly available and secured with certificates; and every Kubernetes minor version (roughly three a year) must be upgraded carefully. If the control plane goes down, nothing can be deployed, scaled or healed.

**Amazon Elastic Kubernetes Service (EKS)** runs that control plane for you. You ask for a cluster at a Kubernetes version; AWS gives you a highly available API server endpoint backed by etcd, patched and monitored by AWS. You then attach nodes in your VPC, and use ordinary Kubernetes tools to deploy. EKS is "real", upstream-conformant Kubernetes: manifests and Helm charts that work elsewhere work here, with AWS integrations for networking, load balancing, storage and IAM.

Teams choose EKS when they want Kubernetes specifically — for its ecosystem, its portability across clouds, or skills they already have — while running on AWS. If you only want containers on AWS, [[c15-ecs|ECS]] is often simpler; this lesson ends with how to make that choice.

## Before you start

- [[c14-kubernetes]] — pods, Deployments, Services and `kubectl`. This lesson assumes those basics.
- [[c15-ecs]] — AWS's own orchestrator, the main alternative.
- [[c15-vpc]] and [[c15-vpc-subnets-routing]] — subnets and IP ranges, which matter a lot on EKS.
- [[c15-iam]] — roles and trust policies, used for nodes and pods.

## The intuition

Think of a Kubernetes cluster as an airport. The control tower (control plane) knows every flight, assigns gates and keeps the schedule. The gates and ground crews (nodes) actually handle the planes (pods). With EKS, AWS runs the control tower: staffs it around the clock in three separate buildings in case one burns down, and upgrades its equipment when you ask. You still own the gates — how many, what size, how they are maintained — unless you hand those over too (Fargate, Auto Mode). And you are still the airline deciding which flights run.

## Managed Control Plane Basics {#c15-eks-control-plane}

The **managed control plane** is the part of an EKS cluster AWS operates: the Kubernetes API server, etcd, the scheduler and the core controllers. It runs in an AWS-owned account, not in your VPC, spread across at least three Availability Zones, and AWS replaces unhealthy control-plane instances and scales them as your cluster grows. You never see those machines; you see an API endpoint.

### What you get, and what it costs

Creating a cluster gives you a Kubernetes API endpoint (an HTTPS URL), a certificate authority for it, and an OpenID Connect (OIDC) issuer URL used for pod identity. EKS charges a flat fee per cluster — $0.10 per hour (about $73 a month) for a version in **standard support** at the time of writing — on top of whatever your nodes cost. That fee is small for one production cluster but adds up when every team or every pull request gets its own cluster, which is one reason organisations share clusters across teams using namespaces.

### Versions and upgrades

Each EKS cluster runs a specific Kubernetes minor version (such as 1.33). AWS supports each version for about 14 months of **standard support**, followed by about 12 months of **extended support** at a higher hourly price ($0.60 per cluster-hour at the time of writing). When extended support ends, AWS upgrades the control plane automatically. Upgrades go one minor version at a time and cannot be rolled back.

AWS upgrading the control plane does not mean the work is done. You still have to:

1. Check that your manifests do not use APIs removed in the new version (tools such as `pluto` or EKS upgrade insights help).
2. Upgrade the control plane (`aws eks update-cluster-version`).
3. Upgrade **add-ons** — the VPC CNI, CoreDNS and kube-proxy — to versions that match.
4. Roll your nodes onto an AMI for the new version. Nodes may lag the control plane by a few minor versions, but not indefinitely.

This upgrade cadence is a real, recurring cost of running EKS, and planning for it is part of operating Kubernetes well.

### Endpoint access

The API endpoint can be **public**, **private** or both. Public means `kubectl` works from anywhere on the internet (still requiring valid AWS credentials and Kubernetes permissions); you can restrict it to CIDR ranges. Private means the endpoint is reachable only from inside the VPC (or networks connected to it), so administrators use a VPN, a bastion ([[c15-bastion-host]]) or a connected network. Production clusters commonly disable public access or limit it tightly, because an exposed API server is a prime target.

### Who can use the cluster

Kubernetes has its own authorisation (Role-Based Access Control, RBAC), but EKS authenticates callers with **IAM**. When you run:

```bash title="connect.sh"
aws eks update-kubeconfig --region eu-west-1 --name prod
kubectl get nodes
```

the first command writes a kubeconfig entry that tells `kubectl` to obtain a short-lived token from your AWS credentials. The API server verifies the token with IAM, then maps the IAM identity to Kubernetes permissions. That mapping is configured with **access entries** (the current approach, managed through the EKS API, with AWS-defined access policies such as cluster admin or view) or the older `aws-auth` ConfigMap inside the cluster. Access entries are preferred: a typo in `aws-auth` could lock everyone out of the cluster. The IAM identity that creates a cluster can be granted admin automatically, which is convenient and also a trap if that identity is a person who leaves.

### What remains yours

| AWS manages | You manage |
|---|---|
| API server, etcd, scheduler, controller manager | Worker nodes (unless Fargate or Auto Mode), their AMIs and scaling |
| Control-plane availability across AZs, backups of etcd | Kubernetes version upgrades — when to trigger, and testing |
| Control-plane security patches | Add-ons (VPC CNI, CoreDNS, kube-proxy, load balancer controller) |
| | Your workloads, RBAC, network policies, pod security |

### Nodes: where pods run

You have several options for the data plane, and can mix them in one cluster:

- **Managed node groups**: EKS creates and manages an Auto Scaling group of EC2 instances running an EKS-optimised AMI, and drains nodes gracefully during updates. You choose instance types and sizes; you still trigger AMI updates. This is the common default.
- **Self-managed nodes**: your own Auto Scaling groups that join the cluster. Maximum control, maximum work.
- **Fargate profiles**: pods matching a namespace and labels run each in their own Fargate micro-VM, with no nodes to manage. The same restrictions as Fargate on ECS apply — no DaemonSets, no privileged pods, no GPUs — and some ecosystem tools assume nodes exist.
- **Karpenter**: an open-source autoscaler that watches for unschedulable pods and launches right-sized EC2 instances for them directly (choosing instance types and Spot vs On-Demand), then consolidates underused nodes. It is faster and more flexible than the older Cluster Autoscaler, which only grows or shrinks pre-defined node groups.
- **EKS Auto Mode** (since December 2024): AWS manages the nodes too — provisioning (Karpenter-based), patching, and core add-ons such as networking, storage and load balancing — while you keep the Kubernetes API. It moves EKS closer to the "no servers to manage" experience of ECS on Fargate, for an additional management fee per node.

### Networking: pods with VPC IP addresses

By default EKS uses the **Amazon VPC CNI** plugin, which gives every pod a real IP address from your VPC subnets. That is convenient — pods are directly routable, security groups and VPC flow logs work at pod level — but it means pods consume subnet IPs, and the number of pods a node can hold is limited by how many network interfaces (ENIs) and IP addresses per interface its instance type supports. The default formula is:

```java title="MaxPods.java"
public class MaxPods {
    // Default VPC CNI formula (no prefix delegation): each ENI keeps one IP for
    // itself, and +2 covers host-network pods such as kube-proxy and aws-node.
    static int maxPods(int enis, int ipv4PerEni) {
        return enis * (ipv4PerEni - 1) + 2;
    }

    public static void main(String[] args) {
        String[] types = {"t3.medium", "m5.large", "m5.xlarge"};
        int[][] limits = {{3, 6}, {3, 10}, {4, 15}};
        for (int i = 0; i < types.length; i++) {
            System.out.printf("%-10s ENIs=%d IPs/ENI=%2d -> max pods %d%n",
                    types[i], limits[i][0], limits[i][1], maxPods(limits[i][0], limits[i][1]));
        }
    }
}
```

```output
t3.medium  ENIs=3 IPs/ENI= 6 -> max pods 17
m5.large   ENIs=3 IPs/ENI=10 -> max pods 29
m5.xlarge  ENIs=4 IPs/ENI=15 -> max pods 58
```

So an `m5.large` can run at most 29 pods however little CPU they use, and a cluster of 50 such nodes can consume around 1,500 subnet IPs. Two consequences follow. Size subnets generously (a `/19` per AZ rather than a `/24`), and know the escape hatches: **prefix delegation** assigns /28 prefixes instead of single IPs, raising pod density (AWS then recommends a max of 110 pods on smaller instances and 250 on larger ones); and **custom networking** places pods in a separate, larger CIDR range. Running out of IPs shows up as pods stuck in `ContainerCreating`, which is one of the most common EKS incidents.

### Pods and AWS permissions

Pods that call AWS APIs need credentials, and the node's instance role is the wrong place for them: every pod on the node would share it. EKS offers two per-pod mechanisms:

- **IAM Roles for Service Accounts (IRSA)**: the cluster's OIDC issuer is registered as an identity provider in IAM. A Kubernetes service account is annotated with an IAM role ARN; EKS injects a signed service-account token into the pod, and the AWS SDK exchanges it for that role's temporary credentials with `sts:AssumeRoleWithWebIdentity`. The role's trust policy names the exact namespace and service account allowed to assume it.
- **EKS Pod Identity** (since late 2023): a simpler alternative. You install the Pod Identity Agent add-on and create an association between a service account and a role through the EKS API; the role trusts the service `pods.eks.amazonaws.com`, and no per-cluster OIDC provider setup is needed. It is the recommended choice for new clusters, with IRSA still common and fully supported.

Either way, the outcome matches ECS task roles: no static access keys in pods, and each workload gets only its own permissions.

### Load balancing and storage

The **AWS Load Balancer Controller**, installed as an add-on, watches Kubernetes `Ingress` objects and creates Application Load Balancers, and watches `Service` objects of type `LoadBalancer` to create Network Load Balancers. Persistent volumes come from the **EBS CSI driver** (block storage for one pod at a time, per AZ) or the **EFS CSI driver** (shared file storage across pods) — see [[c15-ebs-vs-efs-vs-s3]].

```mermaid title="EKS: who owns what"
flowchart LR
    subgraph AWS["AWS-managed account"]
        API["API server"] --- ETCD[("etcd")]
        API --- SCH["Scheduler and controllers"]
    end
    subgraph VPC["Your VPC"]
        N1["Node AZ a: pods with VPC IPs"]
        N2["Node AZ b: pods with VPC IPs"]
        ALB["ALB from Load Balancer Controller"]
    end
    DEV["kubectl with IAM credentials"] --> API
    API --> N1
    API --> N2
    ALB --> N1
    ALB --> N2
```

## EKS vs ECS Trade-offs {#c15-eks-vs-ecs}

EKS and ECS both run containers on AWS, on the same underlying capacity (EC2 or Fargate), with the same load balancers and IAM. The difference is the **orchestrator and its API**: ECS uses AWS's own, simpler model of task definitions and services; EKS gives you Kubernetes, with its larger vocabulary, ecosystem and portability. Choosing between them is mostly a choice about people and operations rather than raw capability. The DevOps lesson [[c14-ecs-vs-eks]] approaches the same decision from the deployment pipeline's angle.

### The same service, two ways

On ECS, a Spring Boot API is one task definition (image, CPU, memory, ports, roles, secrets, logs) plus one service (desired count, load balancer, deployment settings), configured through the AWS API, console, CloudFormation or Terraform.

On EKS, the same API is a Kubernetes `Deployment` (pod template, replicas, resource requests, probes), a `Service`, an `Ingress` for the ALB, a `ServiceAccount` linked to an IAM role, a `HorizontalPodAutoscaler`, and probably a Helm chart or Kustomize overlay to manage them per environment:

```yaml title="orders-api.yaml"
apiVersion: apps/v1
kind: Deployment
metadata:
  name: orders-api
spec:
  replicas: 3
  selector:
    matchLabels: { app: orders-api }
  template:
    metadata:
      labels: { app: orders-api }
    spec:
      serviceAccountName: orders-api   # linked to an IAM role via Pod Identity or IRSA
      containers:
        - name: app
          image: 123456789012.dkr.ecr.eu-west-1.amazonaws.com/orders-api:1.8.2
          ports: [{ containerPort: 8080 }]
          resources:
            requests: { cpu: "500m", memory: "1Gi" }
            limits: { memory: "1Gi" }
          readinessProbe:
            httpGet: { path: /actuator/health/readiness, port: 8080 }
---
apiVersion: v1
kind: Service
metadata:
  name: orders-api
spec:
  selector: { app: orders-api }
  ports: [{ port: 80, targetPort: 8080 }]
```

Neither is better in the abstract. The Kubernetes version has more moving parts, but those parts are standard: the same YAML deploys to EKS, Google Kubernetes Engine (GKE), Azure Kubernetes Service (AKS) or a laptop cluster, and thousands of tools understand it.

### Comparing them

| Dimension | ECS | EKS |
|---|---|---|
| Learning curve | Small: a handful of AWS concepts | Large: Kubernetes plus AWS integration |
| Control plane cost | None | Per-cluster hourly fee |
| Upgrades | AWS evolves ECS continuously; no version upgrades | Kubernetes minor version upgrade a few times a year, plus add-ons and nodes |
| Portability | AWS only | Kubernetes API runs on any cloud or on-premises |
| Ecosystem | AWS services and integrations | Helm, operators, service meshes, GitOps (Argo CD, Flux), policy engines |
| Pod/task AWS credentials | Task role, built in | Pod Identity or IRSA, a little more setup |
| Networking | `awsvpc`: IP per task | VPC CNI: IP per pod, with per-node pod limits |
| Extensibility | Limited to what ECS offers | Custom resources and controllers for almost anything |
| Serverless capacity | Fargate, first-class | Fargate profiles (with limits), Auto Mode |

### How to decide

**Choose ECS** when the team is small or new to containers, the workloads are typical web services and workers, everything runs on AWS, and you would rather spend time on the product than on the platform. ECS with Fargate has the fewest moving parts of any container option on AWS, and no version upgrades to schedule.

**Choose EKS** when you need Kubernetes specifically: the organisation already runs Kubernetes elsewhere or plans to be multi-cloud; you depend on Kubernetes-native software (operators for databases or Kafka, Argo CD, Istio, Kubeflow, Spark on Kubernetes); you have or will build a platform team to own clusters, upgrades and add-ons; or you want one standard deployment model across many teams. Hiring is a factor too: Kubernetes skills transfer between companies, and ECS skills are AWS-specific.

Some misconceptions to avoid. "EKS is more scalable" — both scale to thousands of tasks; scale rarely decides it. "ECS is not production-grade" — large companies run critical systems on ECS. "EKS means multi-cloud for free" — the Kubernetes API is portable, but IAM roles, load balancer annotations, storage classes and managed services such as RDS and SQS are not. And "EKS control plane is free" — it is not, and extended-support versions cost six times more.

> [!INTERVIEW] "ECS or EKS for a new product?"
> Interviewers look for a decision driven by context: team size and Kubernetes experience, portability requirements, ecosystem needs and operational budget. A strong answer picks one for the stated situation, names what you give up, and mentions that both share capacity (EC2/Fargate), ECR, ALB and IAM, so the AWS skills carry over.

## In real systems

A typical production EKS setup: a cluster per environment (or per account), private API endpoint, managed node groups or Karpenter across three AZs using Graviton and Spot instances for stateless workloads, the VPC CNI with large subnets or prefix delegation, Pod Identity for workload permissions, the AWS Load Balancer Controller creating an internet-facing ALB, ExternalDNS for Route 53 records ([[c15-route53]]), the EBS CSI driver for the few stateful pods, Prometheus and Grafana for metrics ([[c14-prometheus-grafana-helm]]), and Argo CD deploying Helm charts from Git. The cluster itself is built with Terraform or `eksctl`. A platform team owns upgrades on a schedule and tests them in a non-production cluster first.

Common incidents follow the ownership lines: pods pending because nodes or subnet IPs ran out; `AccessDenied` from a pod whose service account is not linked to a role, so the SDK fell back to the node role; nodes stuck on an old AMI after a control-plane upgrade; a deleted `aws-auth` entry locking engineers out; and add-on versions incompatible with a newly upgraded control plane.

## Common mistakes

- **Treating EKS as fully managed.** Only the control plane is (unless you use Auto Mode or Fargate). Nodes, add-ons and version upgrades are yours; budget time for them.
- **Using the node role for application permissions.** Every pod on the node gets them. Use Pod Identity or IRSA per service account.
- **Small subnets.** The VPC CNI gives each pod a VPC IP; a `/24` per AZ runs out fast. Plan large ranges or prefix delegation from the start, because re-addressing later is painful.
- **Leaving the API endpoint public and open.** Restrict it to known CIDRs or make it private.
- **Skipping upgrades until extended support.** The cost rises and the eventual jump spans several versions with removed APIs. Upgrade regularly.
- **Choosing EKS for a two-person team "because Kubernetes is standard".** The operational overhead can outweigh the benefits; ECS may serve them better.

## Interview perspective

**"What does AWS manage in EKS?"** The control plane — API server, etcd, scheduler, controllers — highly available across AZs. You manage nodes (unless Fargate or Auto Mode), add-ons, upgrades, workloads and RBAC.

**"How does a pod on EKS get permission to read S3?"** Through a service account mapped to an IAM role via Pod Identity or IRSA (explain the OIDC token exchange for IRSA). Static keys in Secrets or the node role are the wrong answers.

**"Why are my pods stuck in ContainerCreating with IP errors?"** The VPC CNI ran out of IPs on the node or subnet: check max pods per instance type, subnet free IPs, and consider prefix delegation or custom networking.

```quiz
Q: Which of these is the customer's responsibility on an EKS cluster using managed node groups?
- [ ] Replicating etcd across Availability Zones
- [ ] Keeping the API server highly available
- [x] Updating nodes to an AMI that matches the upgraded Kubernetes version
- [ ] Patching the scheduler
> AWS runs and patches the control plane (API server, etcd, scheduler) across AZs. Managed node groups make node updates easier, but you still decide when to roll nodes onto a new AMI after a control-plane upgrade.
```

```quiz
Q: Using the default VPC CNI without prefix delegation, an instance type supports 3 ENIs with 10 IPv4 addresses each. How many pods can it run?
- [ ] 30
- [x] 29
- [ ] 27
- [ ] 110
> The formula is ENIs × (IPs per ENI − 1) + 2 = 3 × 9 + 2 = 29. Each ENI keeps one primary IP for itself, and the +2 accounts for host-network pods. 110 is the upstream Kubernetes default, which does not apply without prefix delegation.
```

```quiz
Q: A team of four engineers with no Kubernetes experience is launching two Spring Boot services on AWS only. What is the best default choice?
- [x] ECS on Fargate, because it has the fewest moving parts and no version upgrades to manage
- [ ] EKS, because it scales further than ECS
- [ ] EKS, because Kubernetes manifests make the services multi-cloud automatically
- [ ] Self-managed Kubernetes on EC2, to avoid the EKS fee
> Nothing in the situation needs Kubernetes, and ECS on Fargate minimises operational work. Both platforms scale to large fleets, Kubernetes portability does not cover AWS-specific dependencies, and self-managing a control plane costs far more in effort than the EKS fee.
```

## Practice

1. Run `MaxPods` for a `c5.large` (3 ENIs, 10 IPs each) and a `t3.small` (3 ENIs, 4 IPs each). How many `t3.small` nodes would 100 small pods need?
2. List every step of upgrading an EKS cluster from 1.32 to 1.33, including add-ons and nodes, and what you would test between steps.
3. Write the trust policy for an IRSA role that only the `orders-api` service account in the `prod` namespace may assume (look up the `sub` condition format).
4. Your company runs 30 services on ECS and a new team wants EKS for a Kafka operator. Argue both sides, then make a recommendation.

## Quick revision {#quick-revision}

- EKS = AWS-managed Kubernetes control plane (API server, etcd, scheduler, controllers) across at least 3 AZs in an AWS account; nodes run in your VPC.
- Cost: per-cluster hourly fee ($0.10/h standard support, $0.60/h extended at the time of writing) plus nodes.
- Versions: ~14 months standard + ~12 months extended support; upgrade one minor version at a time; then add-ons (VPC CNI, CoreDNS, kube-proxy) and nodes.
- Endpoint public, private or both; restrict or make private in production.
- Auth: IAM authenticates (`aws eks update-kubeconfig`), access entries (preferred) or `aws-auth` map to Kubernetes permissions.
- Data plane: managed node groups, self-managed nodes, Fargate profiles, Karpenter, EKS Auto Mode.
- VPC CNI: one VPC IP per pod; max pods = ENIs × (IPs per ENI − 1) + 2; prefix delegation or custom networking for density; plan large subnets.
- Pod AWS access: EKS Pod Identity (newer, simpler) or IRSA (OIDC + `AssumeRoleWithWebIdentity`); never node role or static keys.
- AWS Load Balancer Controller for ALB/NLB; EBS and EFS CSI drivers for storage.
- ECS: simpler, AWS-only, no control plane fee or version upgrades. EKS: Kubernetes API, ecosystem, portability, more operations.

## Key takeaways {#key-takeaways}

- EKS removes the hardest part of Kubernetes — running the control plane — but not upgrades, nodes, add-ons or workload security.
- Pods get VPC IP addresses, so subnet and instance sizing directly limit how many pods you can run.
- Give each workload its own IAM role through Pod Identity or IRSA, never the node role.
- Upgrades are a recurring cost: plan them on a schedule before extended support makes them expensive.
- Pick ECS for simplicity on AWS; pick EKS when you genuinely need Kubernetes and have people to operate it.
