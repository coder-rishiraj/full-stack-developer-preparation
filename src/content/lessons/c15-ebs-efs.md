---
summary: AWS offers three main kinds of storage for applications - block volumes (EBS), shared file systems (EFS) and object storage (S3) - plus archive, backup and data-transfer services around them. You will learn how each works, how snapshots and backups protect data, and how to choose the right storage for a workload.
difficulty: intermediate
minutes: 55
objectives:
  - Explain what an EBS volume is, how it attaches to an instance and how incremental snapshots work
  - Choose an EBS volume type for a workload based on IOPS, throughput and cost
  - Explain how EFS provides a shared file system across instances and Availability Zones
  - Compare EBS, EFS and S3 and pick the right one for a given workload
  - Describe backup and disaster-recovery options using snapshots, AWS Backup and Glacier storage classes
  - Recognise when Storage Gateway or the Snow Family fits a hybrid or offline transfer problem
---

## Introduction

An EC2 instance is a virtual machine, and a virtual machine needs somewhere to keep its operating system, its application and its data. But "storage" in the cloud is not one thing. A PostgreSQL server needs a fast disk that only it writes to. Ten web servers behind a load balancer may need to read and write the same directory of shared files. A photo app needs to keep a hundred million images that any service can fetch over HTTP. Those three needs map to three different AWS services with three different storage models:

- **Block storage** — Amazon Elastic Block Store (**EBS**): a virtual disk attached to one instance.
- **File storage** — Amazon Elastic File System (**EFS**): a network file system many instances mount at once.
- **Object storage** — Amazon S3: whole files addressed by key over an HTTP API, covered in [[c15-s3]].

Picking the wrong one causes real trouble: a database on a network file system is slow and risky, a shared upload directory on an EBS volume breaks as soon as you add a second server, and a log pipeline writing to EFS costs far more than S3 would. This lesson teaches each model, then compares them directly, and finishes with how data is protected (snapshots, AWS Backup, Glacier, disaster recovery) and how it gets into AWS from on-premises systems (Storage Gateway, Snow Family).

## Before you start

- **EC2** — launching instances and what an instance type is. See [[c15-ec2]].
- **Regions and Availability Zones** — EBS is tied to one AZ; EFS and S3 are Regional. See [[c15-regions-azs-edge]].
- **S3 basics** — buckets, objects and storage classes. See [[c15-s3]] and [[c15-s3-storage-classes]].
- **Security groups** — EFS access is controlled partly at the network level. See [[c15-security-groups]].
- A little Linux: mounting a file system and `/etc/fstab`. See [[c14-linux]] if you need a refresher.

## The intuition

Think of three ways to store papers in an office.

A **block volume** is a filing cabinet bolted to one desk. The person at that desk has instant access and can rearrange individual folders freely, but nobody else can use it, and if the desk moves to another building (another AZ) the cabinet does not follow. You can photocopy the whole cabinet (a snapshot) and build an identical one anywhere.

A **shared file system** is a filing room down the corridor. Everyone in the office can walk in, open the same drawer and edit the same document, with a lock on the door so two people do not overwrite each other. Each trip takes longer than reaching into your own cabinet.

**Object storage** is the off-site archive company. You hand over a sealed box with a label and get it back whole on request. It is cheap, effectively infinite and reachable from any office in the world, but you cannot edit one page inside a box; you send a replacement box.

The analogy breaks in one place worth noting: the "bolted" cabinet is not physically inside the server. EBS is network-attached storage too; it only behaves like a local disk.

## EBS Volumes, Attach & Snapshots {#c15-ebs-volumes}

An **Amazon EBS volume** is a block storage device that you attach to an EC2 instance. The operating system sees it as a raw disk (for example `/dev/nvme1n1` on modern Nitro instances), so you can partition it, format it with ext4 or XFS and mount it like any disk. Block storage means the OS reads and writes fixed-size blocks at addresses; it has no notion of files, which is what the file system you put on top provides. That is exactly what databases, boot volumes and most single-server applications want.

### Volumes live in one Availability Zone

Every EBS volume is created in a specific **Availability Zone** and can be attached only to instances in the same AZ. Inside that AZ, EBS replicates the volume across multiple servers so that a single hardware failure does not lose data, but an AZ-wide failure can make the volume unavailable. To move data to another AZ or Region, you take a snapshot and create a new volume from it.

Volumes exist independently of instances. You can stop an instance, detach a data volume, attach it to another instance in the same AZ and mount it there. The **DeleteOnTermination** flag controls whether a volume is deleted when its instance is terminated: it defaults to true for the root volume created at launch and false for volumes you attach later. Forgetting that unattached volumes are still billed is a common source of waste.

Normally a volume is attached to one instance at a time. **Multi-Attach** lets a Provisioned IOPS (`io1`/`io2`) volume attach to up to 16 Nitro instances in the same AZ, but ordinary file systems such as ext4 and XFS are not cluster-aware and will corrupt data if two hosts mount them read-write. It is for applications that coordinate writes themselves, such as clustered databases using a cluster file system. If you want shared files, use EFS.

### Volume types

EBS offers SSD-backed and HDD-backed volume types. The key performance measures are **IOPS** (input/output operations per second, which matters for small random reads and writes such as database pages) and **throughput** (MiB/s, which matters for large sequential reads and writes such as log processing).

| Type | Media | Good for | Performance model |
|---|---|---|---|
| `gp3` | SSD | Default: boot volumes, most applications, small/medium databases | Baseline 3,000 IOPS and 125 MiB/s at any size; more IOPS and throughput provisioned independently of size |
| `gp2` | SSD | Legacy default | IOPS scale with size (3 IOPS per GiB) with burst credits for small volumes |
| `io2` Block Express | SSD | Latency-sensitive, high-IOPS databases | Provisioned IOPS with the highest durability and performance |
| `st1` | HDD | Large sequential workloads: big data, log processing | Throughput-optimised, cannot be a boot volume |
| `sc1` | HDD | Cold, rarely accessed sequential data | Lowest cost per GiB, cannot be a boot volume |

The practical rule: start with **gp3**. It is cheaper per GiB than `gp2` and decouples performance from size, so you no longer create a 1 TB `gp2` volume just to get 3,000 IOPS. Move to `io2` only when measurements show you need more consistent, higher IOPS than `gp3` can provide. Most volume types allow **Elastic Volumes** changes, so you can grow a volume or change its type and performance while it stays attached and in use; after growing, you must extend the partition and file system inside the OS (`growpart`, `resize2fs` or `xfs_growfs`). Volumes cannot be shrunk.

The instance also matters: each instance type has a maximum EBS bandwidth, so a fast volume on a small instance is limited by the instance. And EBS is different from **instance store**, the physically attached NVMe disks that some instance types include. Instance store is very fast but **ephemeral**: data is lost when the instance stops, hibernates or terminates, or the host fails. Use it only for caches, scratch space and data that is replicated elsewhere.

### Snapshots

An **EBS snapshot** is a point-in-time backup of a volume, stored in Regional storage managed by AWS (built on S3, but not visible in your buckets). Snapshots are **incremental**: the first snapshot copies every block that has been written, and each later snapshot stores only blocks that changed since the previous one. Yet each snapshot can restore the complete volume on its own, because snapshots share unchanged blocks. The simulation below models that bookkeeping.

```java title="Snapshots.java"
import java.util.*;

public class Snapshots {
    // Each snapshot maps block number -> content version; unchanged blocks are shared.
    record Snapshot(String id, Map<Integer, String> blocks, Set<Integer> storedHere) {}

    public static void main(String[] args) {
        Map<Integer, String> volume = new TreeMap<>();
        for (int b = 0; b < 8; b++) volume.put(b, "v1");

        List<Snapshot> chain = new ArrayList<>();
        Map<Integer, String> previous = Map.of();
        String[] ids = {"snap-A", "snap-B", "snap-C"};
        for (int i = 0; i < ids.length; i++) {
            if (i == 1) { volume.put(2, "v2"); volume.put(5, "v2"); }
            if (i == 2) { volume.put(5, "v3"); }
            Set<Integer> changed = new TreeSet<>();
            for (var e : volume.entrySet())
                if (!e.getValue().equals(previous.get(e.getKey()))) changed.add(e.getKey());
            Snapshot s = new Snapshot(ids[i], new TreeMap<>(volume), changed);
            chain.add(s);
            System.out.println(s.id() + " stores new blocks " + changed
                    + " (" + changed.size() + " of " + volume.size() + ")");
            previous = s.blocks();
        }

        // Deleting snap-A: blocks still referenced by a later snapshot are kept.
        Set<Integer> freed = new TreeSet<>();
        for (int b : chain.get(0).storedHere()) {
            String content = chain.get(0).blocks().get(b);
            boolean stillUsed = chain.subList(1, chain.size()).stream()
                    .anyMatch(s -> content.equals(s.blocks().get(b)));
            if (!stillUsed) freed.add(b);
        }
        System.out.println("delete snap-A frees blocks " + freed);
        System.out.println("restore snap-C -> " + chain.get(2).blocks().values());
    }
}
```

```output
snap-A stores new blocks [0, 1, 2, 3, 4, 5, 6, 7] (8 of 8)
snap-B stores new blocks [2, 5] (2 of 8)
snap-C stores new blocks [5] (1 of 8)
delete snap-A frees blocks [2, 5]
restore snap-C -> [v1, v1, v2, v1, v1, v3, v1, v1]
```

The first snapshot stores all eight blocks. Between A and B the application changes blocks 2 and 5, so B stores only those two. C stores only block 5 again. Deleting A does **not** break B or C: the six unchanged `v1` blocks are still referenced by later snapshots and are kept; only the old versions of blocks 2 and 5, which no other snapshot uses, are freed. This is the real behaviour of EBS: you can delete any snapshot without corrupting the others, and you pay only for the unique blocks the remaining snapshots reference.

Practical facts about snapshots:

- **Consistency.** A snapshot captures what is on the volume at that moment. Data still in the OS page cache or in the database's memory is not included. For a crash-consistent backup of a database, use the database's own backup tooling, or freeze I/O briefly; for multiple volumes that must match, use multi-volume snapshots.
- **Restore is lazy.** A volume created from a snapshot is usable immediately, but blocks are fetched from storage on first access, so the first read of each block is slow. For volumes that must perform at full speed straight away, pre-read every block (for example with `fio` or `dd`) or enable **Fast Snapshot Restore** for that snapshot in that AZ, at extra cost.
- **Copy and share.** Snapshots are Regional and can be copied to other Regions (for disaster recovery) and shared with other accounts. Encrypted volumes produce encrypted snapshots; you can encrypt an unencrypted volume by snapshotting it and creating an encrypted copy.
- **Automate.** **Amazon Data Lifecycle Manager** creates and expires snapshots on a schedule using tags; **AWS Backup** (covered below) does the same across many services. Older snapshots can be moved to the cheaper **EBS Snapshots Archive** tier, with a 90-day minimum and a restore delay of hours.
- **AMIs** are built on snapshots: an Amazon Machine Image is mostly a snapshot of a root volume plus launch metadata ([[c15-ec2-ami]]).

Encryption for EBS uses KMS keys and covers the data at rest, data moving between the instance and the volume, and snapshots. You can turn on **encryption by default** per Region, so every new volume is encrypted; there is no noticeable performance cost on current instance types.

## EFS Shared File Storage {#c15-efs-shared}

**Amazon Elastic File System (EFS)** is a managed network file system that many Linux clients can mount at the same time. It speaks **NFS version 4.1** (Network File System), so instances see an ordinary directory tree with POSIX permissions, file locking and in-place writes, and changes made on one instance are visible to the others. You do not provision a size: EFS grows and shrinks as you add and remove files, and you pay for the data stored.

### Why it exists

Imagine an application that stores uploaded files in `/var/app/uploads`. With one server and an EBS volume, it works. Add a second server behind a load balancer, and a file uploaded through server A is missing when the next request lands on server B. You can rewrite the application to use S3, which is usually the better long-term answer, but some software (content management systems, legacy Java apps, machine-learning training jobs reading datasets, build caches, home directories) expects a real shared file system. EFS gives you one without running your own NFS server.

### How it is wired

An EFS file system is Regional. To reach it from a VPC, you create a **mount target** in each Availability Zone you use; a mount target is a network interface with an IP address in one of your subnets. Instances mount the file system through the mount target in their own AZ, using the DNS name `fs-12345678.efs.eu-west-1.amazonaws.com`, which resolves to the local mount target. Traffic is NFS on **TCP port 2049**, so the mount target's security group must allow inbound 2049 from the application instances' security group.

```bash title="Mounting EFS on Amazon Linux (not run here)"
sudo dnf install -y amazon-efs-utils
sudo mkdir -p /mnt/shared
# -o tls encrypts NFS traffic in transit; iam uses the instance role for authorisation
sudo mount -t efs -o tls,iam fs-12345678:/ /mnt/shared
echo "fs-12345678:/ /mnt/shared efs _netdev,tls,iam 0 0" | sudo tee -a /etc/fstab
```

The `amazon-efs-utils` mount helper adds encryption in transit (TLS) and IAM authorisation, so access depends on both the network path and an IAM policy. **EFS access points** go further: an access point forces a given POSIX user and group ID and a root directory, so each application or container sees only its own subtree. ECS tasks, EKS pods and Lambda functions can mount EFS through access points.

### Storage classes and performance

EFS has storage classes similar in spirit to S3: **Standard** (multi-AZ, frequently accessed), **Infrequent Access (IA)** and **Archive**, with lifecycle management that moves files not accessed for a configured number of days to the cheaper classes, and optionally back on access. **One Zone** file systems keep data in a single AZ at lower cost, for data that can be recreated.

Throughput is chosen by mode. **Elastic throughput** (the default for new file systems) scales automatically with demand and bills for what you use, which suits spiky workloads. **Provisioned throughput** fixes a throughput level for steady, heavy workloads. The older **Bursting** mode ties baseline throughput to the amount stored and uses burst credits, so small file systems can run out of credits and slow down sharply. The **General Purpose** performance mode, which nearly everyone should use, gives the lowest per-operation latency.

The trade-off to remember: each file operation is a network round trip, with latency in the low milliseconds rather than the sub-millisecond latency of a local or EBS SSD. EFS handles parallel, large-file workloads well, but software that does many tiny metadata operations (for example `npm install` with tens of thousands of small files, or `git status` on a large repository) feels slow. Databases should not run on EFS.

EFS is for Linux clients. For Windows file shares using the SMB protocol, AWS offers **Amazon FSx for Windows File Server**; for high-performance computing, **FSx for Lustre**; and **FSx for NetApp ONTAP** and **FSx for OpenZFS** cover teams migrating from those systems.

## EBS vs EFS vs S3 {#c15-ebs-vs-efs-vs-s3}

The three services answer one question differently: **who can access the data, through what interface, and with what latency?** EBS is a block device for one instance in one AZ. EFS is a shared POSIX file system for many Linux clients across AZs. S3 is an HTTP object store for any client anywhere. Everything else follows from that.

| Property | EBS | EFS | S3 |
|---|---|---|---|
| Storage model | Block device | File system (NFSv4.1) | Objects with keys |
| Access interface | Mounted disk on one instance | Mounted directory on many Linux clients | HTTPS API (SDK, CLI) |
| Concurrent writers | One instance (Multi-Attach only for special cases) | Many, with file locking | Many, last writer wins per object |
| Scope | One AZ | Region (multi-AZ) or One Zone | Region (multi-AZ) |
| Capacity | Provisioned size; grow manually | Elastic, automatic | Elastic, practically unlimited |
| Latency | Sub-millisecond (SSD) | Low milliseconds | Tens of milliseconds per request |
| Partial update | Yes, any block | Yes, any byte range | No, rewrite whole object |
| Pricing basis | Provisioned GiB, plus IOPS/throughput above baseline | GiB stored, plus throughput for Elastic/Provisioned | GiB stored, requests, retrieval, data transfer out |
| Typical use | Boot volumes, self-managed databases, single-server apps | Shared content, CMS, ML datasets, container shared storage | Uploads, static assets, backups, logs, data lakes |

### Making the choice

Ask three questions in order.

First, **does more than one machine need the data at once?** If no, and the workload wants a fast local-feeling disk, use EBS. Boot volumes and databases you manage yourself go here. If the database is managed by RDS, AWS manages its EBS storage for you ([[c15-rds]]).

Second, **does the software need a file system interface?** If several machines need the data and the software expects to open, lock and modify files in place, use EFS (or FSx for Windows and specialised workloads). If the application can be written or changed to read and write whole objects, prefer S3.

Third, **how is the data accessed and how long is it kept?** Large amounts of write-once, read-many data, especially anything accessed by browsers, other services or analytics tools, belongs in S3, where storage classes and lifecycle rules make long retention cheap.

A worked example: a document-management web app runs on three EC2 instances in an Auto Scaling group. The OS and application binaries are on each instance's own **EBS** root volume (`gp3`, recreated from the AMI). Uploaded documents go to **S3** via presigned URLs, because any instance and the browser can then reach them and lifecycle rules can archive old ones. A third-party PDF-rendering tool that insists on a shared working directory gets a small **EFS** file system mounted on all three instances. The metadata database runs on RDS. Each storage type does the job it is good at.

Cost intuition, without quoting Region-specific prices: per GiB stored, EFS Standard costs several times more than S3 Standard, and EBS `gp3` sits between them, but EBS bills for the **provisioned** size whether or not it is full, while EFS and S3 bill for what is actually stored. An 80%-empty 500 GiB volume is paid for in full.

## Glacier & Backup / DR Overview {#c15-glacier-backup}

Storing data is not the same as protecting it. Hardware failure is handled by the services' own replication, but deletions, ransomware, a bad deployment that corrupts data, or the loss of a whole Region need **backups** (independent copies you can restore from) and a **disaster recovery (DR)** plan (how the system comes back after a major failure).

### Glacier storage classes

"Glacier" today mostly means the S3 archival **storage classes**: Glacier Instant Retrieval (millisecond reads, 90-day minimum), Glacier Flexible Retrieval (restore in minutes to hours, 90-day minimum) and Glacier Deep Archive (restore within 12 or 48 hours, 180-day minimum, the cheapest storage AWS offers). They are taught in [[c15-s3-storage-classes]]. They suit backups and records that must be kept for years but are rarely read. The original standalone Glacier service, with its own vaults and archive API, still exists for older users, but new designs use S3 buckets with these storage classes and lifecycle rules.

**S3 Object Lock** and **Glacier vault lock** add Write-Once-Read-Many (WORM) protection: once locked in compliance mode, objects cannot be deleted or overwritten until their retention period ends, even by the root user. That is what protects backups from an attacker who has stolen admin credentials.

### AWS Backup

**AWS Backup** is a central service that schedules, stores and audits backups across many services: EBS volumes, EC2 instances, RDS and Aurora, DynamoDB, EFS, FSx, S3 and more. You define a **backup plan** (schedule, retention, lifecycle to cold storage, copy to another Region or account) and assign resources to it by tag, for example every resource tagged `backup=daily`. Backups are stored in **backup vaults**, which have their own access policies and encryption keys. **AWS Backup Vault Lock** makes a vault WORM, so backups cannot be deleted before their retention ends.

Copying backups to a **separate account** (ideally in another Region) is the most important step most teams skip: if the production account is compromised, an attacker with admin rights there cannot delete the copies in a locked vault elsewhere. Backups are only as good as restores, so test restores regularly; AWS Backup has restore testing to automate this.

### RPO, RTO and the four DR strategies

Two numbers define a DR requirement. The **Recovery Point Objective (RPO)** is how much data you can afford to lose, measured in time: an RPO of one hour means losing at most the last hour of writes. The **Recovery Time Objective (RTO)** is how long the system can be down. Lower numbers cost more. AWS describes four standard strategies, from cheapest and slowest to most expensive and fastest:

| Strategy | What runs in the recovery Region | Typical RTO / RPO | Cost |
|---|---|---|---|
| Backup and restore | Nothing; backups are copied there | Hours / hours | Lowest |
| Pilot light | Core data replicated (for example a database replica); compute is off or minimal | Tens of minutes / minutes | Low |
| Warm standby | A scaled-down but fully working copy of the system | Minutes / seconds to minutes | Medium |
| Multi-site active/active | Full capacity in two or more Regions serving traffic | Near zero / near zero | Highest |

The right choice depends on what downtime costs the business. An internal reporting tool can use backup and restore; a payments API probably needs warm standby or active/active. Whichever you pick, infrastructure as code ([[c14-iac]]) is what makes rebuilding in another Region realistic, and DNS failover ([[c15-route53-health-failover]]) is how traffic moves.

## Storage Gateway & Snow Family Overview {#c15-storage-gateway-snow}

Not every workload starts in AWS. Many companies have data centres, file servers and tape-based backup systems, and they need a bridge to the cloud, either permanently (hybrid) or for a one-time migration. Two families of services cover this.

### AWS Storage Gateway

**AWS Storage Gateway** is software (a virtual machine or a hardware appliance) that you run on-premises. It presents standard storage protocols to local servers and stores the data in AWS behind the scenes, caching frequently used data locally for low-latency access.

| Gateway type | Local interface | Where data lands in AWS | Typical use |
|---|---|---|---|
| S3 File Gateway | NFS or SMB file shares | Objects in an S3 bucket, one file per object | Moving file shares and backups into S3 while apps keep using files |
| FSx File Gateway | SMB | Amazon FSx for Windows File Server | Low-latency local access to cloud Windows file shares (no longer offered to new customers since October 2024) |
| Volume Gateway | iSCSI block volumes | EBS snapshots of the volumes, data in AWS | Backing up on-premises servers' disks; cached mode keeps hot data local, stored mode keeps all data local and backs up asynchronously |
| Tape Gateway | Virtual tape library (iSCSI VTL) | Virtual tapes in S3, archived to Glacier classes | Replacing physical tape with existing backup software |

The value of Storage Gateway is that existing applications and backup software do not change; they keep speaking NFS, SMB, iSCSI or tape, and the data quietly ends up in durable, cheap AWS storage.

### Snow Family

Networks have limits. Moving 500 TB over a dedicated 1 Gbps link at full speed takes about 46 days (500 × 8,000 gigabits ÷ 1 gigabit per second ≈ 4,000,000 seconds), and few organisations can spare the whole link. The **AWS Snow Family** ships rugged, encrypted storage devices to you: you copy data onto them locally, ship them back, and AWS loads the data into S3. **Snowball Edge** devices (storage-optimised and compute-optimised) also run EC2 instances and Lambda-style workloads at disconnected or remote sites such as ships, mines and field hospitals, which is called **edge computing**.

The Snow Family has shrunk: Snowmobile (a truck-sized data centre) and Snowcone (the smallest device) have been retired, and AWS has limited Snowball Edge availability to existing customers, recommending online transfer (AWS DataSync, Direct Connect) and partner devices for new migrations. Check current availability before designing around it. The underlying idea still matters in design discussions: **for very large datasets, physically shipping disks can beat the network**, and for ongoing online transfers **AWS DataSync** moves data from NFS, SMB or other storage into S3, EFS or FSx with scheduling, verification and bandwidth limits.

## How it works internally

**EBS** volumes are network-attached. On Nitro-based instances, a dedicated Nitro card presents each volume to the guest as an NVMe device and handles the network protocol to the EBS storage servers, along with encryption, so the CPU of your instance does not pay for it. Writes are replicated within the AZ before they are acknowledged. This network path is why each instance type has an EBS bandwidth limit, and why IOPS and throughput are provisioned rather than simply "the speed of the disk".

**EFS** stores data and metadata redundantly across multiple AZs (for Standard). Every NFS operation, including opening a file or reading its attributes, travels from the client to a mount target and on to the EFS service. Clients cache some data and attributes, and NFS close-to-open consistency means a file written and closed on one client is seen by another client that opens it afterwards.

**Snapshots** record which blocks changed since the previous snapshot (EBS tracks changed blocks itself, so it does not have to scan the whole volume) and store those blocks in Regional storage. Each snapshot keeps a block map pointing at stored blocks, shared with other snapshots exactly as the earlier simulation showed.

## In real systems

- **Stateless app servers** keep only the OS and application on EBS root volumes built from AMIs, and push all persistent data to RDS, S3 or EFS. That is what makes Auto Scaling replacement safe ([[c15-auto-scaling]]).
- **Self-managed databases** (Kafka brokers, Elasticsearch, PostgreSQL on EC2) use `gp3` or `io2` volumes, with replication handled by the software across AZs because EBS itself is single-AZ.
- **Containers** on ECS or EKS use EFS when tasks need shared persistent files, and EBS volumes for single-task persistent storage.
- **Backups** run through AWS Backup with tag-based plans, cross-account copies to a locked vault, and periodic restore tests.
- **Migrations** use DataSync for online transfer, Storage Gateway during a hybrid period, and (where available) Snowball for bulk offline transfer.

## Trade-offs and alternatives

EBS gives the lowest latency and full disk semantics but ties data to one AZ and one instance, and you pay for provisioned capacity. EFS gives shared access and multi-AZ durability without capacity planning, at higher per-GiB cost and higher per-operation latency. S3 is cheapest and most scalable and reachable from anywhere, but it is not a file system. Instance store is the fastest of all and free with the instance, but data disappears when the instance stops.

Managed services often remove the choice: RDS, Aurora and DynamoDB manage their own storage, and using them is usually better than running a database on EBS yourself. For Windows shares choose FSx for Windows; for HPC scratch choose FSx for Lustre.

## Common mistakes

- **Sharing an EBS volume between instances with Multi-Attach and ext4.** The file systems corrupt each other. Fix: use EFS for shared files, or S3.
- **Assuming a snapshot is a database backup.** A snapshot of a running database volume is crash-consistent at best. Fix: use the database's backup mechanism or managed backups (RDS automated backups), and test restores.
- **Restoring a production database from a snapshot and expecting full speed.** First reads are slow due to lazy loading. Fix: pre-warm the volume or use Fast Snapshot Restore.
- **Forgetting the security group rule for port 2049.** EFS mounts hang. Fix: allow NFS from the application security group on the mount target's security group.
- **Leaving unattached volumes and old snapshots around.** Both keep billing. Fix: Data Lifecycle Manager or AWS Backup retention, and regular cost reviews.
- **Keeping backups in the same account with no lock.** A compromised admin account can delete production and backups together. Fix: cross-account copies to a Vault Lock-protected vault.
- **Putting a database on EFS.** Network latency on every I/O and NFS locking semantics hurt performance and reliability. Fix: EBS or a managed database.

## Interview perspective

**"EBS vs EFS vs S3?"** A strong answer leads with the model (block, file, object), then scope (one AZ and one instance, multi-AZ shared, Regional HTTP), then latency and pricing, and ends with one example workload for each. Mentioning that EBS bills provisioned size while EFS and S3 bill stored bytes shows practical experience.

**"How do EBS snapshots work, and what happens if you delete the first one?"** Incremental, stored Regionally, each restores the full volume because unchanged blocks are shared; deleting any snapshot removes only blocks no other snapshot needs.

**"Ten web servers need the same uploaded files. What do you do?"** Prefer S3 with presigned URLs; fall back to EFS if the software requires a file system. Explain why EBS cannot do it.

**"Explain RPO and RTO and pick a DR strategy for an e-commerce site."** Define both, walk through the four strategies, and justify the choice with the cost of downtime. Follow-ups often ask how data is replicated (Aurora Global Database, S3 Cross-Region Replication, AWS Backup copies) and how traffic fails over (Route 53).

## Practice

1. Launch an instance with a `gp3` data volume, write a file, take a snapshot, create a new volume from it in another AZ and attach it to a second instance. Confirm the file is there.
2. Grow the volume from 20 GiB to 40 GiB with Elastic Volumes and extend the file system without stopping the instance.
3. Create an EFS file system with mount targets in two AZs, mount it on instances in both AZs, and show that a file written on one appears on the other. Then remove the 2049 rule and observe what fails.
4. Extend `Snapshots.java` with a fourth snapshot that changes block 0, then compute the total stored blocks before and after deleting `snap-B`.
5. Write an AWS Backup plan (in prose or JSON) for a service with RDS and EFS: daily backups kept 35 days, monthly kept one year, copies to a second account in another Region.

```quiz
Q: An EBS volume in eu-west-1a must be used by an instance in eu-west-1b. What is the correct approach?
- [ ] Detach it and attach it directly to the instance in eu-west-1b
- [ ] Enable Multi-Attach so both AZs can use it
- [x] Snapshot the volume and create a new volume from the snapshot in eu-west-1b
- [ ] Mount it over NFS from the other AZ
> EBS volumes are bound to the AZ they were created in and can attach only to instances there. Snapshots are Regional, so you create a new volume from a snapshot in the target AZ. Multi-Attach works only within one AZ, and EBS does not expose NFS.
```

```quiz
Q: You take daily incremental snapshots A, B and C of a volume, then delete snapshot A. What can you still restore?
- [ ] Nothing, because B and C depended on A
- [ ] Only C, because B is now incomplete
- [x] Full volumes from both B and C
- [ ] Only the blocks that changed after A
> Each snapshot keeps references to every block it needs. When A is deleted, blocks still referenced by B or C are retained and only blocks unique to A are removed, so both remaining snapshots restore complete volumes.
```

```quiz
Q: Which workload is the best fit for Amazon EFS?
- [ ] The data directory of a single PostgreSQL server
- [x] A shared content directory that several Linux web servers read and write as ordinary files
- [ ] Billions of user photos served to browsers worldwide
- [ ] Seven-year compliance archives read once a year
> EFS is a multi-client POSIX file system. A single database wants low-latency block storage (EBS or a managed database), photos for browsers belong in S3 behind CloudFront, and rarely read archives belong in Glacier storage classes.
```

## Quick revision {#quick-revision}

- EBS = block device for one instance in one AZ; replicated within the AZ; DeleteOnTermination true for root, false for added volumes by default.
- Volume types: `gp3` default (3,000 IOPS / 125 MiB/s baseline, scale independently of size), `gp2` legacy, `io2` Block Express for high IOPS, `st1`/`sc1` HDD (not bootable).
- Elastic Volumes: grow or change type online, then extend the file system; no shrinking. Instance store is fast but ephemeral.
- Snapshots: incremental, Regional, each restores the full volume; deleting one frees only unshared blocks; restore is lazy (Fast Snapshot Restore or pre-warm); copy cross-Region; Data Lifecycle Manager or AWS Backup to automate.
- EFS = managed NFSv4.1 for many Linux clients, multi-AZ, elastic; mount target per AZ; port 2049; TLS and IAM via efs-utils; access points; Standard/IA/Archive classes; Elastic throughput default; ms latency; not for databases.
- FSx for Windows (SMB), Lustre (HPC), ONTAP, OpenZFS.
- Choose: one machine and a disk → EBS; many machines and file semantics → EFS; whole files via API, any scale → S3.
- Backup/DR: Glacier storage classes for archives; AWS Backup plans, vaults, Vault Lock, cross-account copies; RPO = data loss, RTO = downtime; backup-restore, pilot light, warm standby, active/active.
- Hybrid: Storage Gateway (S3 File, FSx File, Volume, Tape); DataSync for online transfer; Snowball Edge for offline transfer and edge compute (Snowmobile and Snowcone retired).

## Key takeaways {#key-takeaways}

- Block, file and object storage are different models; EBS, EFS and S3 each implement one of them.
- EBS is a fast, single-AZ disk for one instance, protected by incremental, Regional snapshots that can each restore a full volume.
- EFS provides shared, elastic, multi-AZ files for Linux clients at the cost of higher latency per operation.
- S3 is the default for files shared across services and users and for long-term retention.
- Backups must be independent, locked and tested; RPO and RTO decide how much DR you pay for.
- Storage Gateway and DataSync bridge on-premises systems to AWS; shipping devices can beat the network for very large one-time transfers.
