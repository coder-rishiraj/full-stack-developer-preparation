---
summary: Amazon RDS runs PostgreSQL, MySQL and other relational engines for you, handling backups, patching, failover and replication. You will learn how to create and connect to an instance safely, how Multi-AZ differs from read replicas, how backups and point-in-time recovery work, and when Aurora's different storage design is worth it.
difficulty: intermediate
minutes: 65
objectives:
  - Create an RDS instance in private subnets and connect to it securely from an application
  - Explain the difference between Multi-AZ standbys and read replicas, and what each protects against
  - Plan backups, point-in-time recovery and snapshots, and describe what a restore really produces
  - Describe Aurora's shared, six-copy storage architecture and its endpoints
  - Choose between RDS and Aurora for a given workload and justify the choice
---

## Introduction

Almost every backend keeps its important data in a relational database: users, orders, payments, permissions. Running that database yourself means much more than installing PostgreSQL on a server. Someone has to take backups and test that they restore, apply security patches, replace the disk when it fails, keep a second copy in another data centre for when the first one goes down, and wake up at 3 a.m. when it does.

**Amazon Relational Database Service (RDS)** is AWS's managed service for relational databases. You pick an engine (for example PostgreSQL 16), an instance size and an amount of storage; AWS provisions the server, installs the engine, and then runs the operational chores on a schedule you control: automated backups with point-in-time recovery, minor-version patching, monitoring, failover to a standby, and replication to read-only copies. You still own the schema, the queries, the indexes and the connection handling. RDS removes the undifferentiated server work, not the database design work.

**Amazon Aurora** is a database engine that AWS built inside the RDS family. It speaks the MySQL or PostgreSQL wire protocol, so your driver and SQL barely change, but it replaces the storage layer with a distributed, self-healing volume shared by all instances in a cluster. That design changes how failover, replication and backups behave, and it is why "RDS or Aurora?" is a real decision.

This lesson covers creating and connecting to RDS, high availability with Multi-AZ, read scaling with replicas, backups and restores, Aurora's architecture, and how to choose between them.

## Before you start

- **Transactions and ACID** — RDS runs a normal relational engine, so commits, isolation and durability work as they do anywhere. See [[c7-transactions]].
- **Replication basics** — what synchronous and asynchronous replication mean. See [[c7-replication]] and [[d4-sync-async-replication]].
- **VPC, subnets and security groups** — RDS instances live inside your network. See [[c15-vpc]] and [[c15-vpc-subnets-routing]].
- **Regions and Availability Zones** — Multi-AZ only makes sense once you know what an AZ is. See [[c15-regions-azs-edge]].
- **IAM and Secrets Manager** — for database credentials. See [[c15-iam]] and [[c15-secrets-manager]].

## The intuition

Think of the difference between owning a car and leasing one with a full service plan. With your own car (PostgreSQL on an EC2 instance) you choose every part, but you book the oil changes, replace the tyres and arrange a spare car when it breaks. With the lease (RDS) the garage handles servicing in a time window you agree, swaps in a replacement automatically when the engine fails, and keeps a log of every journey so they can return the car to exactly how it was at 3:14 p.m. yesterday. You still decide where to drive. You also give up some things: you cannot open the bonnet and replace the engine with a custom one (no operating-system access, no arbitrary extensions).

The analogy stops at the replacement car. An RDS failover is not invisible: open connections drop, in-flight transactions roll back, and your application must reconnect. Managed does not mean "never fails"; it means "recovers automatically and predictably".

## Engines, Create & Connectivity {#c15-rds-engines-create}

Creating an RDS database means making a handful of decisions: which engine, what size of server, how much and what kind of storage, which network it lives in, and how applications will authenticate. Each choice is easy to make in the console, and several are hard to change later, so it helps to know what each one means.

### Engines

RDS offers six engines: **PostgreSQL**, **MySQL**, **MariaDB**, **Oracle**, **Microsoft SQL Server** and **IBM Db2**, plus **Aurora** in MySQL-compatible and PostgreSQL-compatible editions. The open-source engines carry no licence cost. Oracle and SQL Server can be "license included" (AWS bills the licence in the hourly price) or "bring your own licence" depending on edition. For a new Java or Node.js service, PostgreSQL is the most common default: strong SQL support, rich types such as `jsonb`, and many extensions available on RDS (for example `pg_stat_statements`, `postgis`, `pgvector`).

RDS supports specific engine versions, not any build you like. Minor versions (16.3 to 16.4) can be applied automatically in the maintenance window if you enable auto minor version upgrade. Major versions (15 to 16) are never applied silently because they can change behaviour; you trigger them, ideally after testing on a restored copy. Each major version eventually reaches end of standard support, after which AWS charges for extended support or upgrades you, so version upgrades are a recurring chore you plan for.

### Instance class and storage

The **DB instance class** sets CPU and memory, named like EC2 types with a `db.` prefix: `db.t4g.micro` (burstable, for dev), `db.m7g.large` (general purpose), `db.r7g.xlarge` (memory optimised, the usual choice for busy databases because the working set should fit in RAM). Changing class later is possible but restarts the instance, which on Multi-AZ means a short failover.

Storage is an **Elastic Block Store (EBS)** volume attached to the instance (see [[c15-ebs-efs]]). The types are **General Purpose SSD** `gp3` (baseline 3,000 IOPS, and IOPS and throughput can be raised independently of size), the older `gp2` (IOPS scale with size), and **Provisioned IOPS SSD** `io1`/`io2` for workloads that need guaranteed, high I/O. **Storage autoscaling** grows the volume when free space runs low, up to a maximum you set; storage can grow but never shrink, so do not over-allocate. The maximum size is 64 TiB for most engines (16 TiB for SQL Server).

### Configuration: parameter groups and option groups

You do not edit `postgresql.conf` on RDS because you have no shell on the host. Engine settings live in a **DB parameter group**, a named set of values such as `max_connections`, `work_mem` or `log_min_duration_statement`. The default group cannot be edited, so create a custom one at the start; swapping groups later needs a reboot. Some parameters are **dynamic** (applied immediately) and others **static** (applied at the next reboot), and the console shows "pending-reboot" until then. Oracle, SQL Server and MySQL also use **option groups** for add-on features such as Oracle Transparent Data Encryption.

### Networking: where the database lives

An RDS instance is placed in a **DB subnet group**, a list of subnets in at least two Availability Zones in your VPC. RDS picks one for the primary and, with Multi-AZ, another for the standby. Use **private subnets**: subnets with no route to an internet gateway, so nothing on the internet can reach the database even if a rule is misconfigured.

Access is controlled by a **security group** attached to the instance. The usual rule is "allow TCP 5432 (PostgreSQL) or 3306 (MySQL) only from the application's security group", referencing the group rather than IP addresses so new application instances are allowed automatically. The **Publicly accessible** setting only controls whether the endpoint DNS name resolves to a public IP; combined with a public subnet and an open security group it exposes the database to the internet, which is the most common RDS security mistake.

### Endpoints and connecting

RDS gives the instance a DNS **endpoint** such as `orders-db.c9akciq32.eu-west-1.rds.amazonaws.com`. Applications connect to that name, never to an IP, because on failover AWS points the same name at the new primary. A Spring Boot service connects like any PostgreSQL client:

```yaml title="application.yml"
spring:
  datasource:
    url: jdbc:postgresql://orders-db.c9akciq32.eu-west-1.rds.amazonaws.com:5432/orders?sslmode=verify-full
    username: app_user
    password: ${DB_PASSWORD}          # injected from Secrets Manager, never committed
    hikari:
      maximum-pool-size: 10
      max-lifetime: 600000            # recycle connections so failover DNS changes are picked up
```

`sslmode=verify-full` encrypts the connection and checks that the server certificate matches the hostname, using the AWS RDS certificate authority bundle (the current CAs are named like `rds-ca-rsa2048-g1`). RDS for PostgreSQL 15 and later sets `rds.force_ssl` on by default, so unencrypted connections are refused.

There are three common ways to authenticate. A **master user** password, which RDS can manage in Secrets Manager for you and rotate (see [[c15-secrets-rotation]]); application users created with ordinary `CREATE ROLE` statements; and **IAM database authentication**, where the application calls AWS to generate a short-lived token (valid for 15 minutes) and uses it as the password, so no long-lived database password exists at all.

The CLI shows the whole picture in one command:

```bash title="create-db.sh"
aws rds create-db-instance \
  --db-instance-identifier orders-db \
  --engine postgres --engine-version 16.4 \
  --db-instance-class db.r7g.large \
  --allocated-storage 100 --max-allocated-storage 500 --storage-type gp3 \
  --master-username postgres --manage-master-user-password \
  --db-subnet-group-name private-db-subnets \
  --vpc-security-group-ids sg-0db123 \
  --no-publicly-accessible \
  --multi-az \
  --backup-retention-period 7 \
  --storage-encrypted \
  --deletion-protection
```

Most flags map to the decisions above. `--storage-encrypted` encrypts the volume, its snapshots and replicas with a KMS key; it must be chosen at creation (an unencrypted instance can only become encrypted by restoring an encrypted copy of a snapshot). `--deletion-protection` makes a `delete-db-instance` call fail until someone turns it off first.

### Connection limits and RDS Proxy

Every database connection costs server memory, and `max_connections` on RDS defaults to a formula based on instance memory. A fleet of 50 application pods with a pool of 20 each asks for 1,000 connections, which a small instance cannot hold. Serverless functions are worse, because each concurrent Lambda invocation may open its own connection. **RDS Proxy** is a managed connection pooler that sits between clients and the database, multiplexes many client connections onto fewer database connections, and keeps client connections alive during a failover so applications see a pause instead of errors. Pooling itself is covered in [[c7-connection-pooling]] and [[c7-hikari-pgbouncer]].

> [!WARNING] Public and open is the classic breach
> "Publicly accessible: Yes" plus a security group allowing `0.0.0.0/0` on 5432 puts your database on the internet, where scanners find it within minutes. Keep databases in private subnets, reach them from inside the VPC, and use a bastion or Session Manager port forwarding for human access.

## Multi-AZ & Read Replicas {#c15-rds-multi-az-read-replicas}

RDS has two ways to run more than one copy of a database, and they solve different problems. **Multi-AZ** keeps a standby copy in another Availability Zone so the database survives the loss of a server or a whole AZ; it is about **availability**. **Read replicas** keep extra copies that applications can query, so read traffic can be spread out; they are about **read scaling**. Confusing the two is the most common RDS interview mistake.

### Multi-AZ instance deployment

With a **Multi-AZ DB instance deployment**, RDS creates a **standby** instance in a different AZ and replicates to it **synchronously** at the storage level: a commit on the primary is acknowledged only after the write is durable in both AZs. Because the standby always has every committed transaction, a failover loses no committed data.

The standby **cannot serve reads**. It exists only to take over. That surprises people who expect Multi-AZ to double capacity: you pay for two instances and get the throughput of one.

A **failover** happens automatically when the primary's host fails, its storage fails, its AZ has an outage, or during certain maintenance such as an instance class change or OS patching (patches go to the standby first, then RDS fails over and patches the old primary). You can also force one with "Reboot with failover" to test it. RDS promotes the standby and flips the endpoint's DNS record to it. AWS documents failover as typically taking 60 to 120 seconds. During that time, existing connections break and uncommitted transactions are rolled back. Your application must catch the connection errors, reconnect, and retry work that is safe to retry.

```mermaid title="Multi-AZ failover"
sequenceDiagram
    participant App
    participant DNS as Endpoint DNS
    participant P as Primary (AZ a)
    participant S as Standby (AZ b)
    App->>DNS: resolve orders-db endpoint
    DNS-->>App: Primary IP
    App->>P: COMMIT
    P->>S: synchronous write
    S-->>P: ack
    P-->>App: committed
    Note over P: AZ a fails
    S->>S: promoted to primary
    DNS-->>DNS: record now points to AZ b
    App->>DNS: reconnect, resolve again
    App->>S: queries continue
```

Two details make failover faster in practice. DNS caching: the RDS record has a short Time To Live (TTL), but the JVM caches DNS lookups, so set `networkaddress.cache.ttl` to a low value (for example 5 to 30 seconds) and recycle pool connections. Long transactions: a big uncommitted transaction must be rolled back or recovered on the new primary, which lengthens recovery.

### Multi-AZ DB cluster deployment

For MySQL and PostgreSQL, RDS also offers a **Multi-AZ DB cluster**: one writer and **two readable standbys** in three different AZs. Replication is semi-synchronous (a commit waits for at least one standby to acknowledge receiving it), failover is typically under 35 seconds, and the cluster exposes a writer endpoint and a reader endpoint. It sits between a classic Multi-AZ instance and Aurora: faster failover and some read capacity, on local storage per instance.

### Read replicas

A **read replica** is a separate DB instance that receives changes from the source **asynchronously** using the engine's native replication (PostgreSQL streaming replication, MySQL binlog replication). The primary commits without waiting for replicas, so a replica is always slightly behind. That delay is **replica lag**, usually milliseconds to seconds, and much more when the replica is undersized or the primary runs a huge write.

Each replica has its own endpoint. RDS does not route queries for you: the application decides that `SELECT`s for a reporting page go to the replica endpoint and everything else goes to the primary. MySQL, MariaDB and PostgreSQL support up to 15 read replicas per source. Replicas can live in the same AZ, another AZ, or **another Region** (cross-Region replicas, useful for serving distant users and for disaster recovery). A replica can itself be Multi-AZ.

A replica can be **promoted** to a standalone, writable instance. Promotion is one way: replication stops and the new instance never rejoins the old source. That is a manual disaster-recovery tool, not automatic failover.

### Replica lag in action

The danger of asynchronous replicas is **read-your-writes** violations: a user saves a change, the next page reads from a replica that has not applied it yet, and the user sees old data. The program below models a primary and a replica with 300 ms of lag.

```java title="ReplicaLag.java"
import java.util.*;

public class ReplicaLag {
    // Primary commits immediately; the replica applies each change lagMs later.
    record Change(long appliedAtMs, String key, String value) {}

    static final Map<String, String> primary = new HashMap<>();
    static final Map<String, String> replica = new HashMap<>();
    static final Deque<Change> inFlight = new ArrayDeque<>();
    static final long LAG_MS = 300;

    static void write(long now, String key, String value) {
        primary.put(key, value);
        inFlight.add(new Change(now + LAG_MS, key, value));
    }

    static void advanceTo(long now) {
        while (!inFlight.isEmpty() && inFlight.peek().appliedAtMs() <= now) {
            Change c = inFlight.poll();
            replica.put(c.key(), c.value());
        }
    }

    static String read(long now, String key, boolean fromReplica) {
        advanceTo(now);
        return fromReplica ? replica.get(key) : primary.get(key);
    }

    public static void main(String[] args) {
        write(0, "user:42:name", "Asha");
        advanceTo(1000);
        write(1000, "user:42:name", "Asha Rao"); // user edits their profile

        System.out.println("t=1050 replica: " + read(1050, "user:42:name", true));
        System.out.println("t=1050 primary: " + read(1050, "user:42:name", false));
        System.out.println("t=1400 replica: " + read(1400, "user:42:name", true));
    }
}
```

```output
t=1050 replica: Asha
t=1050 primary: Asha Rao
t=1400 replica: Asha Rao
```

At t=1050 the write is committed on the primary but still "in flight" to the replica, so the replica returns the old name. Once 300 ms have passed, the replica catches up. The usual fixes are to read from the primary for a short time after a user writes (or for anything that user just changed), to keep correctness-critical reads such as balances on the primary always, and to monitor the `ReplicaLag` CloudWatch metric with an alarm. Read replicas are excellent for dashboards, reports, search indexing and analytics, where seconds of staleness are fine. Lag is covered in depth in [[c7-read-replicas-lag]] and [[d4-replication-lag]].

| | Multi-AZ instance | Multi-AZ DB cluster | Read replica |
|---|---|---|---|
| Purpose | High availability | HA plus some read scaling | Read scaling, DR |
| Replication | Synchronous | Semi-synchronous | Asynchronous |
| Can serve reads | No | Yes (2 standbys) | Yes |
| Failover | Automatic, ~60–120 s | Automatic, typically < 35 s | Manual promotion |
| Cross-Region | No | No | Yes |

> [!INTERVIEW] "We enabled Multi-AZ, so we can handle twice the reads."
> Wrong for the classic deployment: the standby is not readable. Multi-AZ protects against instance and AZ failure. To scale reads, add read replicas (asynchronous, so plan for lag) or use Aurora replicas or a Multi-AZ DB cluster.

## Automated Backups & Snapshots {#c15-rds-backups}

A backup is only useful if you can restore from it to the moment you need. RDS has two backup mechanisms. **Automated backups** run every day and let you restore the database to any second inside a retention window, which is called **point-in-time recovery (PITR)**. **Manual snapshots** are full copies you take on demand and keep until you delete them. Together they protect against the failure Multi-AZ cannot fix: bad data. If a migration drops a column or a bug deletes rows, the standby faithfully deletes them too.

### Automated backups and PITR

When automated backups are on, RDS takes a daily storage-volume snapshot during your **backup window** (a 30-minute or longer slot you choose, or one RDS picks) and continuously uploads the engine's transaction logs (PostgreSQL WAL, MySQL binlogs) to S3, roughly every five minutes. To restore to a point in time, RDS starts from the latest daily snapshot before that time and replays the logs up to the chosen second. This is the same idea as PostgreSQL's own base backup plus WAL archiving, described in [[c7-pitr]] and [[c7-wal]].

The **retention period** is 1 to 35 days; setting it to 0 turns automated backups off (and also prevents read replicas, which need them). The console defaults to 7 days. The latest time you can restore to is shown as **LatestRestorableTime** and is usually within the last five minutes, because that is how recently logs were shipped.

Snapshots are **incremental**: the first one copies the whole volume, later ones store only blocks that changed. Backup storage up to the size of your provisioned database storage in a Region is included at no extra charge; beyond that you pay per GB-month. On a Single-AZ instance, the start of a snapshot can briefly suspend I/O; with Multi-AZ, RDS takes backups from the standby for most engines so the primary is not affected.

### What a restore really does

A restore **never overwrites the existing instance**. It always creates a **new DB instance** with a new identifier and therefore a new endpoint. That is a safety feature (the damaged database is still there for comparison) and an operational task (applications must be pointed at the new endpoint, or you rename instances so the restored one takes the old name).

Suppose a migration at 14:02 runs `DELETE FROM orders` without a `WHERE` clause. The recovery runbook looks like this:

```bash title="pitr-restore.sh"
# 1. Restore to just before the bad statement, as a new instance
aws rds restore-db-instance-to-point-in-time \
  --source-db-instance-identifier orders-db \
  --target-db-instance-identifier orders-db-restored \
  --restore-time 2025-03-14T14:01:00Z \
  --db-subnet-group-name private-db-subnets \
  --vpc-security-group-ids sg-0db123

# 2. Wait until it is available, then verify the data
aws rds wait db-instance-available --db-instance-identifier orders-db-restored
```

Then you choose: copy the missing rows back into the live database (when other good writes have happened since 14:02), or swap the restored instance in by renaming. Note that the restore uses the default parameter group and settings unless you pass them, so specify the subnet group, security groups and parameter group explicitly. A restore of a large database can take a long time, which is one reason to practise it in a **restore drill** before you need it.

### Manual snapshots

A **manual snapshot** (`aws rds create-db-snapshot`) is kept until you delete it, independent of the retention period, and survives deleting the instance. Use them before risky changes (a major version upgrade, a large migration), for long-term retention, and for copying data elsewhere: snapshots can be **copied to another Region** (disaster recovery) and **shared with another AWS account** (for example a separate backup account that the production account cannot delete from). Snapshots of encrypted databases stay encrypted; to share them across accounts you must use a customer-managed KMS key and grant the other account access to it.

When you delete an instance, RDS asks whether to take a **final snapshot** and whether to **retain automated backups**. Answering no to both deletes the data permanently. Deletion protection and a final snapshot are cheap insurance.

For organisation-wide policies (for example "every production database keeps daily backups for 35 days and monthly backups for a year, copied to a vault in another Region"), **AWS Backup** can manage RDS backups centrally alongside other services.

| | Automated backups | Manual snapshots |
|---|---|---|
| Created | Daily, plus continuous log upload | On demand |
| Retention | 1–35 days, then deleted | Until you delete them |
| PITR | Yes, to any second in the window | No, only the snapshot moment |
| Survive instance deletion | Only if you choose to retain them | Yes |
| Cross-Region / cross-account | Cross-Region replication available | Copy and share |

> [!IMPORTANT] Multi-AZ is not a backup
> Synchronous replication copies mistakes instantly. Only PITR and snapshots can bring back data that was deleted or corrupted by your own application.

## Aurora Overview {#c15-aurora-overview}

**Amazon Aurora** is a relational database engine built by AWS that is compatible with MySQL or PostgreSQL. Applications use the normal MySQL or PostgreSQL drivers, SQL and tools, but underneath, Aurora separates **compute** (the database instances that parse and execute queries) from **storage** (a distributed volume that AWS manages). That separation is what gives Aurora faster failover, cheap replicas and storage that grows on its own.

### The storage layer

An Aurora **cluster** has one shared **cluster volume**. The volume is divided into 10 GB segments, and each segment is stored **six times across three Availability Zones** (two copies per AZ). A write is durable once **four of the six** copies acknowledge it; a read needs three. With that quorum, Aurora keeps accepting writes if an entire AZ is lost, and keeps serving reads if an AZ plus one more copy is lost. Storage nodes continuously repair damaged segments from their peers.

The second key idea is that the database instance **sends only log records** to storage, not full data pages. In standard PostgreSQL or MySQL, a change is written to the log and later the modified 8 KB or 16 KB pages are flushed to disk; with replication, those writes are repeated on every copy. In Aurora the storage nodes apply log records to build pages themselves, so the network carries far less data per transaction. The volume grows automatically as data grows (up to 128 TiB for most engine versions) and you pay for what you use; you never set a storage size.

```mermaid title="Aurora cluster architecture"
flowchart TB
    W["Writer instance"]
    R1["Aurora Replica 1"]
    R2["Aurora Replica 2"]
    subgraph Vol["Shared cluster volume: 6 copies across 3 AZs"]
        A["AZ a: 2 copies"]
        B["AZ b: 2 copies"]
        C["AZ c: 2 copies"]
    end
    W -->|"log records, 4 of 6 ack"| Vol
    R1 -->|"reads pages"| Vol
    R2 -->|"reads pages"| Vol
```

### Replicas and failover

Because all instances read the same volume, an **Aurora Replica** does not need its own copy of the data. It reads pages from shared storage and receives a stream of changes from the writer only to keep its memory cache current. Replica lag is therefore typically under 100 milliseconds, and adding a replica takes minutes, not the hours a large RDS replica needs to copy data. A cluster can have up to **15 Aurora Replicas**.

Replicas are also the failover targets. If the writer fails, Aurora promotes a replica (you can set **failover priority tiers**) and, because no data needs to be copied, failover typically completes in around 30 seconds or less. With no replica, Aurora recreates the writer, which takes longer. This means Aurora does not have a separate "Multi-AZ standby": placing a replica in a different AZ gives you both read capacity and high availability.

### Endpoints

Aurora gives each cluster several DNS endpoints, and choosing the right one replaces much of the routing logic you write for RDS:

| Endpoint | Points to | Use for |
|---|---|---|
| Cluster (writer) endpoint | The current writer | All writes and read-your-writes reads |
| Reader endpoint | Load-balanced across replicas | Read-only traffic |
| Instance endpoint | One specific instance | Diagnostics, rarely in apps |
| Custom endpoint | A group of instances you choose | e.g. larger replicas for analytics |

After a failover, the cluster endpoint follows the new writer automatically. The reader endpoint balances **connections**, not individual queries, so a long-lived connection pool may stick to one replica.

### Features beyond RDS

- **Aurora Serverless v2** scales the instance capacity up and down in fine steps, measured in Aurora Capacity Units (ACUs, each about 2 GiB of memory with matching CPU), within a minimum and maximum you set. It suits spiky or unpredictable load and dev environments.
- **Aurora Global Database** replicates a cluster to up to several secondary Regions at the storage layer with typical lag under a second, and a secondary can be promoted for regional disaster recovery.
- **Fast database cloning** creates a new cluster that shares storage pages with the original using copy-on-write, so a clone of a terabyte database for testing is ready in minutes and costs only for pages that change.
- **Backtrack** (Aurora MySQL only) rewinds the existing cluster to an earlier time without a restore.
- **Storage configurations**: Aurora Standard charges for I/O requests separately; **Aurora I/O-Optimized** charges more for instances and storage but nothing per I/O, which is cheaper when I/O is a large share of the bill (AWS suggests around a quarter or more).

Backups work as in RDS (continuous, with PITR within 1 to 35 days, and manual cluster snapshots), but they are taken from the storage layer with no performance impact on the instances.

## RDS vs Aurora {#c15-rds-vs-aurora}

RDS and Aurora both give you a managed relational database with the same console, the same backup ideas and the same networking. The real difference is the storage architecture: standard RDS runs an ordinary engine on EBS volumes attached to each instance, while Aurora shares one distributed volume among all instances. Choosing between them is a trade of cost and flexibility against availability and scaling behaviour.

### Where they differ

| Concern | RDS (PostgreSQL/MySQL) | Aurora |
|---|---|---|
| Engines | Six, including Oracle, SQL Server, Db2 | MySQL- and PostgreSQL-compatible only |
| Storage | EBS per instance, you size it | Shared volume, grows automatically |
| Durability copies | 1 volume (2 with Multi-AZ) | 6 copies across 3 AZs |
| Read replicas | Up to 15, async, own storage, seconds of lag possible | Up to 15, shared storage, typically < 100 ms |
| Failover | ~60–120 s (instance), < 35 s (DB cluster) | Typically ~30 s or less |
| Creating a replica | Copies all data (slow for large DBs) | Minutes, no data copy |
| Serverless option | No | Serverless v2 |
| Cross-Region | Read replicas, snapshot copy | Global Database (storage-level) |
| Cost | Lower per instance; predictable storage | Higher per instance; I/O-based pricing unless I/O-Optimized |
| Engine versions | Follows community releases quickly | Lags community releases somewhat |

### How to choose

Pick **RDS** when you need an engine Aurora does not offer (Oracle, SQL Server, MariaDB, Db2), when the database is small or the budget is tight (a `db.t4g.micro` dev database), when you need the newest community version or an extension Aurora does not yet support, or when a single instance with Multi-AZ already meets your recovery-time objective. Many production systems run happily on RDS PostgreSQL with Multi-AZ and a replica.

Pick **Aurora** when availability targets need failover in tens of seconds, when you need several read replicas with low lag, when storage is large or growing fast and you do not want to manage size, when load is spiky enough for Serverless v2, or when you need cross-Region disaster recovery with sub-second replication. Large, read-heavy, business-critical OLTP is Aurora's home ground.

Cost needs a real calculation rather than a rule of thumb. Aurora instances cost more per hour, Aurora Standard adds a charge per million I/O requests, and a write-heavy workload can make I/O the biggest line item; I/O-Optimized removes that charge for a higher base price. On the other side, Aurora replicas need no duplicate storage, and Multi-AZ RDS pays for a standby that serves no traffic.

Neither choice locks you in completely. You can migrate RDS PostgreSQL or MySQL to Aurora by creating an Aurora read replica of the RDS instance and promoting it, or by restoring a snapshot, with a short cut-over window.

> [!TIP] Interview framing
> Do not answer "Aurora is faster". Say what is different (shared six-copy storage, log-only writes), what that buys (fast failover, cheap low-lag replicas, auto-growing storage), and what it costs (higher price, I/O billing, fewer engines, slower version adoption).

## How it works internally

Under the console, an RDS instance is an EC2 instance in an AWS-owned account running the engine, with EBS volumes attached and a network interface placed in your subnet. That is why it appears in your VPC with a private IP but you cannot SSH to it. An RDS agent on the host runs the managed operations: it takes EBS snapshots, ships transaction logs to S3, applies patches in the maintenance window, and reports metrics.

A write on a Multi-AZ RDS PostgreSQL instance flows like this: the client sends `COMMIT`; PostgreSQL writes the WAL record to its local EBS volume; block-level replication copies the write to the standby's volume in the other AZ; once both are durable, PostgreSQL acknowledges the commit. Read replicas, separately, receive the WAL stream over the network and replay it later, which is where lag comes from.

Aurora replaces the "write pages to EBS, replicate blocks" path. The writer sends redo log records to six storage nodes in parallel and acknowledges the commit when four have persisted them. Storage nodes coalesce log records into pages in the background, garbage-collect old versions and back up continuously to S3. Replicas receive the same log stream only to invalidate or update pages in their caches.

Monitoring follows from these layers: **CloudWatch** metrics such as `CPUUtilization`, `DatabaseConnections`, `FreeStorageSpace`, `FreeableMemory`, `ReadIOPS`, `ReplicaLag`; **Enhanced Monitoring** for operating-system metrics at down to 1-second granularity; and **Performance Insights** (being folded into CloudWatch Database Insights) for which SQL statements and wait events consume database time. See [[c15-cloudwatch]].

## In real systems

A typical production setup for a Spring Boot or Node.js service: RDS PostgreSQL or Aurora PostgreSQL in private subnets across three AZs; a security group allowing only the application tier; encryption at rest with KMS and TLS enforced; credentials in Secrets Manager with rotation; Multi-AZ (or an Aurora replica in another AZ); one replica or reader endpoint for reporting; 7 to 35 days of automated backups plus a weekly snapshot copied to a backup account; deletion protection on; CloudWatch alarms on CPU, free storage, connection count and replica lag; and a quarterly restore drill that proves the backups work.

Lambda-based backends add RDS Proxy to avoid connection storms. Schema changes run through a migration tool (Flyway or Liquibase) in the deployment pipeline, with a manual snapshot before risky ones. Development databases are stopped outside working hours (a stopped RDS instance restarts automatically after seven days) or run on Aurora Serverless v2 with a low minimum.

## Trade-offs and alternatives

RDS buys you automated backups, PITR, patching, failover and replicas with a few settings, on familiar engines. You give up OS access, some extensions and superuser privileges (`rds_superuser` is close but not equal), and control over exact patch timing beyond the maintenance window. Failover is automatic but not seamless. Vertical scaling (a bigger instance) has a ceiling, and writes still go to a single primary, so very high write throughput needs sharding or a different data store.

Alternatives: **PostgreSQL on EC2** when you need full control or unsupported extensions, at the cost of doing everything RDS does yourself; **DynamoDB** for key-value access at very large scale with predictable latency, giving up joins and ad hoc SQL (see [[c15-dynamodb]]); **Aurora DSQL** and other distributed SQL databases when you need multi-writer, multi-Region SQL. For analytics on large datasets, a warehouse such as Redshift is a better fit than an OLTP database.

## Common mistakes

- **Publicly accessible database.** Public subnet, `Publicly accessible: Yes` and an open security group expose the database. Fix: private subnets, security group referencing the app's group, human access through a bastion or Session Manager.
- **Treating Multi-AZ as read capacity or as a backup.** The classic standby serves no reads and copies deletes instantly. Use replicas for reads and PITR for bad data.
- **Reading your own writes from a replica.** Users see stale data. Route reads that follow a write, and all correctness-critical reads, to the primary.
- **No reconnect logic.** After failover the application keeps dead connections or cached DNS. Configure pool validation, a bounded `max-lifetime`, a short JVM DNS TTL, and retries for idempotent operations.
- **Connection storms.** Many pods or Lambdas exhaust `max_connections`. Size pools from the database's limit downward, and use RDS Proxy for serverless.
- **Never testing restores.** Teams discover during an incident that restores take hours or that the parameter group was not restored. Run drills and time them.
- **Creating unencrypted instances.** Encryption cannot be turned on in place later. Enable it at creation.
- **Editing the default parameter group.** You cannot; and attaching a custom group later needs a reboot. Create a custom group up front.

## Interview perspective

**"How do you make a PostgreSQL database on AWS highly available?"** A strong answer: RDS or Aurora in private subnets across multiple AZs; Multi-AZ (synchronous standby, automatic DNS failover around a minute or two) or Aurora with a replica in another AZ (failover around 30 seconds); application-side reconnect and retry; RDS Proxy to smooth failover and pool connections; backups with PITR for data errors; cross-Region replicas or Aurora Global Database for Region failure.

**"Multi-AZ vs read replica?"** Synchronous vs asynchronous; availability vs read scale; standby not readable vs replica readable; automatic failover vs manual promotion; no lag vs lag. Mention the Multi-AZ DB cluster as the middle option.

**"Someone ran a bad migration an hour ago. What do you do?"** PITR to a new instance just before the migration, verify, then either copy data back or cut over. Explain that restores create a new instance with a new endpoint.

**Follow-ups:** how Aurora's quorum works (4 of 6 for writes, 3 of 6 for reads, survives an AZ loss); why Aurora replicas have low lag (shared storage); how to handle read-your-writes; why you would choose RDS over Aurora (engine, cost, versions). Weak answers say "Multi-AZ doubles capacity" or "replicas are synchronous".

## Practice

1. Design the network for an RDS PostgreSQL instance used by an ECS service: list the subnets, the subnet group, and the exact security group rules, and explain why "Publicly accessible" stays off.
2. Your reporting dashboard runs heavy queries that slow down checkout. Propose two different fixes using RDS features and state the consistency each one gives the dashboard.
3. Modify `ReplicaLag.java` so that a read made within 500 ms of the same user's write goes to the primary. Print which source served each read.
4. A database with 7-day retention had rows deleted at 09:12 today. Write the CLI command to restore it, and list everything that is different about the restored instance.
5. A team runs RDS MySQL with Multi-AZ and four read replicas whose lag reaches 20 seconds at peak. Argue for or against moving to Aurora MySQL, covering failover, lag, storage and cost.

```quiz
Q: A Multi-AZ DB instance deployment (one primary, one standby) is running at 90% CPU from read traffic. What does enabling Multi-AZ already give you for this problem?
- [ ] The standby takes half the reads, so CPU is already halved
- [x] Nothing for reads; the standby is not readable and exists only for failover
- [ ] Reads automatically fail over to the standby when CPU is high
- [ ] The standby serves reads but with replication lag
> In a Multi-AZ instance deployment, the standby receives synchronous writes and only takes over during failover; it serves no queries. To offload reads, add read replicas, use a Multi-AZ DB cluster (readable standbys) or Aurora replicas. The last option describes a read replica, not the Multi-AZ standby.
```

```quiz
Q: You restore an RDS instance to a point in time 20 minutes ago. What happens to the original instance?
- [ ] It is overwritten with the restored data
- [ ] It is stopped until you confirm the restore
- [x] It keeps running unchanged; the restore creates a new instance with a new endpoint
- [ ] It becomes a read replica of the restored instance
> RDS restores always create a new DB instance. The original is untouched, which lets you compare data, but applications must be pointed at the new endpoint (or the instances renamed) to use the restored data.
```

```quiz
Q: Why does an Aurora Replica usually lag the writer by less than 100 ms while an RDS read replica can lag by seconds?
- [ ] Aurora uses synchronous replication to its replicas
- [x] Aurora replicas read the same shared storage volume and only need cache updates, not a full replay of changes onto their own copy
- [ ] Aurora replicas run on larger instance classes
- [ ] RDS read replicas are only updated once per minute
> Aurora's writer persists log records to a shared six-copy volume that every replica reads from, so a replica only applies changes to pages already in its cache. An RDS replica must receive and replay every change into its own separate storage, which takes longer under load. Aurora replication is still asynchronous, so the first option is wrong.
```

## Quick revision {#quick-revision}

- RDS = managed relational DB: you choose engine, instance class, storage; AWS runs backups, patching, failover, replicas. No OS access.
- Engines: PostgreSQL, MySQL, MariaDB, Oracle, SQL Server, Db2, plus Aurora (MySQL/PostgreSQL-compatible).
- Storage: gp3 / io1 / io2 EBS, autoscaling grows only; encryption must be chosen at creation.
- Config in parameter groups (custom group up front; static params need reboot); option groups for engine add-ons.
- Network: DB subnet group in private subnets across AZs; SG allows DB port only from app SG; keep "Publicly accessible" off.
- Connect via DNS endpoint; TLS (`sslmode=verify-full`); credentials in Secrets Manager or IAM auth tokens (15 min). RDS Proxy pools connections, eases failover.
- Multi-AZ instance: synchronous standby in another AZ, not readable, automatic failover ~60–120 s via DNS flip.
- Multi-AZ DB cluster (MySQL/PostgreSQL): writer + 2 readable standbys, semi-sync, failover typically < 35 s.
- Read replicas: async, up to 15 (MySQL/MariaDB/PostgreSQL), own endpoints, cross-Region possible, lag, manual one-way promotion.
- Automated backups: daily snapshot + logs every ~5 min, retention 1–35 days (0 = off), PITR to any second; restore = new instance.
- Manual snapshots: kept until deleted, copy across Regions, share across accounts (customer-managed KMS key if encrypted).
- Aurora: compute/storage split; 6 copies in 3 AZs; write quorum 4/6, read 3/6; log-only writes; auto-growing volume.
- Aurora: up to 15 replicas on shared storage, lag typically < 100 ms, failover ~30 s; cluster, reader, instance, custom endpoints.
- Aurora extras: Serverless v2 (ACUs), Global Database (< 1 s cross-Region), fast cloning, Backtrack (MySQL), I/O-Optimized.
- RDS for other engines, small/cheap, newest versions; Aurora for fast failover, many low-lag replicas, large/growing storage, spiky load.

## Key takeaways {#key-takeaways}

- RDS removes server chores, not database design: you still own schema, queries, indexes, pooling and reconnect logic.
- Multi-AZ is for availability, read replicas are for read scaling; the classic standby serves no reads and replicas are asynchronous.
- Only point-in-time recovery and snapshots protect against bad data, and every restore creates a new instance you must cut over to.
- Keep databases private, encrypted from creation, with credentials outside the code and deletion protection on.
- Aurora's shared six-copy storage is the source of its fast failover, low-lag replicas and auto-growing storage.
- Choose between RDS and Aurora from engine needs, availability targets, read scale and a real cost estimate, not from "Aurora is faster".
