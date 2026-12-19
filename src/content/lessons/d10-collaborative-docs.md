---
summary: Design a collaborative document editor like Google Docs, where many people type into the same document at once, see each other's cursors, keep working offline, and can browse the full version history. The lesson covers requirements, estimates, API, data model and architecture, then goes deep on operational transformation versus CRDTs, presence and offline synchronisation, and snapshots, history and compaction, with runnable simulations.
difficulty: advanced
minutes: 105
objectives:
  - Gather requirements for a collaborative editor and estimate operation rate, concurrent sessions, connections and storage from stated assumptions
  - Explain why concurrent edits conflict, and compare operational transformation and CRDTs on correctness, server role, metadata cost and offline support
  - Design the real-time path with one session owner per document, revision numbers, acknowledgements, presence and offline catch-up
  - Design storage as an operation log with snapshots, version history and compaction, and calculate load cost with and without snapshots
  - Walk through failures of each component and present the design in a 45-minute interview
---

## Introduction

A **collaborative document editor** lets several people edit the same document at the same time and see each other's changes within a fraction of a second. Google Docs, Microsoft Word for the web, Notion, Dropbox Paper and code editors with live sharing all do this. Each person types into their own copy in the browser, with no waiting for a server, and yet every copy ends up with the same text, including when two people type at the same position at the same moment.

The core difficulty is **concurrency on shared state with zero tolerance for lag**. The obvious approach, locking a paragraph while someone types, feels terrible; the next obvious approach, sending the whole document on every keystroke and keeping the last one, loses other people's work. A real editor applies each keystroke locally at once, sends a small description of the change, and has some algorithm that makes everyone's copies **converge** to the same result while **preserving each person's intention** (if I typed "very" before "good", it stays before "good" even if someone else edited the sentence meanwhile).

An everyday picture: several people annotating copies of the same printed page, phoning each other their changes. "Insert the word *very* as the 12th word." If someone else has meanwhile deleted the 3rd word, "the 12th word" now means a different place, and the listener has to adjust the position before applying it. That adjustment is the first nested concept, **operational transformation versus CRDTs**. Knowing where everyone's pen is right now, and catching up after being away from the phone, is the second, **presence, offline edits and synchronisation**. Keeping a stack of every change so you can see the page as it was last Tuesday, without re-reading years of phone calls every time you open it, is the third, **snapshots, history and compaction**. The analogy stops working for speed: real editors make these adjustments thousands of times per second without anyone noticing.

## Before you start

- [[d6-websockets]] and [[d6-websocket-scaling]] explain long-lived two-way connections, which carry every keystroke here.
- [[d4-logical-clocks]] and [[d4-causal-consistency]] explain ordering events without a shared clock, which both algorithms rely on.
- [[d4-eventual-consistency]] and [[d4-conflict-resolution]] explain what "converge" means and the general ways to resolve conflicting writes.
- [[d5-event-sourcing]] explains storing state as a log of changes plus snapshots, which is the storage model here.
- [[d6-reconnect-resume]] explains resuming a stream after a disconnect without losing or duplicating messages.
- [[d10-drive]] covers file storage and sync for whole files; this lesson is about fine-grained, simultaneous edits inside one file.

## Requirements

### Functional requirements

1. **Create, open and edit** rich-text documents (text plus formatting such as bold, headings, lists).
2. **Real-time collaboration**: several editors at once; each sees others' changes within a few hundred milliseconds.
3. **Presence**: show who is viewing, with coloured cursors and selections.
4. **Offline editing**: keep typing without a connection and merge changes on reconnect.
5. **Version history**: browse and restore earlier versions; see who changed what.
6. **Comments and suggestions** anchored to ranges of text.
7. **Sharing and permissions**: owner, editor, commenter, viewer.

Out of scope unless asked: spreadsheets and slides (same ideas, different data types), full-text search across documents, export to other formats, real-time voice.

### Non-functional requirements

| Requirement | Target | Why |
|---|---|---|
| Local responsiveness | Every keystroke applied locally in under 16 ms (one frame) | Typing must never wait for the network |
| Propagation latency | Others see a change within 100-300 ms on a normal connection | Collaboration feels live |
| Convergence | All replicas that have seen the same set of edits show identical content | Diverged copies silently lose work |
| Intention preservation | An edit lands where its author meant it, despite concurrent edits | Correct text, not just identical text |
| Durability | An acknowledged edit is never lost | Documents are people's work |
| Availability | Editing continues through network loss (offline) and server failover | Writers do not tolerate "try again later" |
| Scale | Tens of millions of daily editors; up to about 100 simultaneous editors per document, many more viewers | Large meetings and classes open one document together |

Convergence and intention preservation are the unusual requirements. Many systems accept "last writer wins"; a text editor cannot, because the "loser" is someone's sentence.

## Scale estimates

Assumptions:

- 20 million daily active editors.
- Each sends 2,000 operations per day. Clients batch keystrokes into one operation every 100-200 ms while typing, so 2,000 operations is roughly an hour of active editing.
- Peak is 3x average (working hours across the largest time zones).
- 5 million documents are open at peak, with 10 million client connections (viewers included).
- An operation, stored with metadata (document id, revision, author, timestamp, payload), is about 100 bytes.
- A typical document is 50 KB of content; there are 5 billion documents in total.

**Operation rate.** 20 × 10⁶ × 2,000 = 4 × 10¹⁰ per day. 4 × 10¹⁰ / 86,400 ≈ **463,000 operations per second** on average, **about 1.4 million per second** at peak.

**Fan-out.** Each operation is broadcast to the other people in the document. Most documents have one or two editors; if the average open document has 2 other participants, outgoing messages are about 2.8 million per second at peak.

**Operation log storage.** 4 × 10¹⁰ × 100 B = **4 TB per day**, about 1.5 PB per year if every operation were kept forever. This number is why the third nested concept exists: raw operation logs are compacted into snapshots, and old fine-grained history is thinned.

**Document storage.** 5 × 10⁹ × 50 KB = **250 TB** of current content, in object storage or a wide-column store, plus snapshots.

**Session servers.** If one server can host 50,000 active documents (each a small in-memory state plus its recent operations), 5 million open documents need about **100 servers**, more with headroom. At 100,000 connections per gateway server, 10 million connections need about 100 gateway servers.

What the numbers say: the operation rate is high but each operation is tiny and touches one document, so the work **partitions perfectly by document**. The hard parts are the per-document ordering, the merge algorithm, and controlling log growth.

## API

The real-time path uses a WebSocket per open document (or one per client, multiplexing documents). Messages, shown as JSON for readability:

```http
GET /v1/docs/{docId}                      → { snapshot, revision, permissions }
WS  /v1/docs/{docId}/session?rev=1842     → joins the session from revision 1842

client → server
{ "type": "op", "clientId": "c-7f3", "seq": 57, "baseRev": 1842,
  "ops": [ { "retain": 120 }, { "insert": "very " } ] }
{ "type": "presence", "cursor": 125, "selection": [125, 125] }

server → client
{ "type": "ack", "seq": 57, "rev": 1843 }
{ "type": "op", "rev": 1844, "author": "u-ana", "ops": [ { "retain": 40 }, { "delete": 3 } ] }
{ "type": "presence", "user": "u-ana", "cursor": 41, "color": "#c2410c" }
```

```http
GET  /v1/docs/{docId}/revisions?before=...    → named and automatic versions
GET  /v1/docs/{docId}/revisions/{rev}         → document content at that revision
POST /v1/docs/{docId}/restore { rev }         → creates a new revision equal to an old one
POST /v1/docs/{docId}/comments { anchor, text }
```

Three details matter. Each client operation carries **`baseRev`**, the last server revision the client had seen when it made the edit, so the server knows which concurrent operations it must account for. The pair **(`clientId`, `seq`)** identifies each client operation uniquely, so a resend after a dropped connection is recognised and not applied twice. And operations are **deltas**, not documents: "keep the first 120 characters, insert `very `", a few dozen bytes however large the document.

## Data model

| Store | Key | Main fields | Notes |
|---|---|---|---|
| `documents` | doc_id | owner, title, created_at, latest_rev, latest_snapshot_rev, permissions | Metadata in a relational or wide-column store |
| `operations` | (doc_id, rev) | author, client_id, client_seq, timestamp, ops payload | Append-only; partitioned by doc_id |
| `snapshots` | (doc_id, rev) | full document state at rev (compressed), format version | Object storage or blob column |
| `versions` | (doc_id, rev) | name (optional), authors since previous version, created_at | The rows shown in "Version history" |
| `comments` | comment_id | doc_id, anchor (a position that survives edits), thread, status | Anchors stored as positions in the document model |
| `session_registry` | doc_id | session server id, lease expiry, epoch | Which server owns each open document |
| Presence | (doc_id, user) | cursor, selection, colour, last seen | In memory only, expires in seconds |

The model is [[d5-event-sourcing]]: the operation log is the record of truth, the snapshot is a cached fold of the log, and the current document is the latest snapshot plus the operations after it.

## High-level design

```mermaid title="Collaborative editor: gateways, one session owner per document, log, snapshots"
flowchart LR
  C1["Browser A"] --> GW["WebSocket gateways"]
  C2["Browser B"] --> GW
  GW --> REG["Session registry: doc to owner"]
  GW --> S1["Session server owning doc 42"]
  S1 --> LOG[("Operation log by doc_id, rev")]
  S1 --> SN["Snapshotter"]
  SN --> OBJ[("Snapshot store")]
  S1 --> PUB["Fan-out to the doc's connections"]
  PUB --> GW
  LOG --> CDC["Change stream"]
  CDC --> IDX["Search indexing, notifications, activity"]
  API["Doc API: open, history, permissions"] --> OBJ
  API --> LOG
```

Notice that every document has **exactly one session server** at a time. All operations for document 42 pass through that one server, which assigns revision numbers in order, so there is a single, simple order of events per document even though the whole system has hundreds of servers.

### Why each component exists

- **WebSocket gateways** hold the long-lived client connections, authenticate them, check permissions on join, and route each message to the document's session server. Separating connection handling from document logic lets each scale on its own and lets a session move without dropping clients.
- **Session registry** records which session server owns which open document, using a lease so ownership expires if the server dies ([[d6-heartbeats-leases]]). A consistent-hashing ring ([[d4-consistent-hashing]]) can pick the default owner.
- **Session server** keeps the live state of each document it owns in memory: current content, current revision, recent operations. It validates each incoming operation, transforms or merges it, assigns the next revision, appends it to the log, acknowledges the author and broadcasts it to everyone else.
- **Operation log** stores every accepted operation durably, partitioned by document, in a store that handles high append rates (a wide-column store, or a sharded relational table).
- **Snapshotter** periodically folds operations into a snapshot so loading a document does not replay its entire life.
- **Change stream** feeds systems that do not need to be in the typing path: search indexing, email notifications for comments, activity feeds.

The path of one keystroke, step by step:

```mermaid title="One edit: local apply, server ordering, acknowledgement and broadcast"
sequenceDiagram
  participant A as Browser A
  participant S as Session server (doc 42)
  participant L as Operation log
  participant B as Browser B
  A->>A: apply "insert very" locally at once
  A->>S: op seq 57, baseRev 1842
  S->>S: transform against revs 1843 onward if any, assign rev 1843
  S->>L: append (doc 42, rev 1843)
  L-->>S: durable
  S-->>A: ack seq 57 = rev 1843
  S-->>B: op rev 1843
  B->>B: transform against its own pending ops, apply
```

The author never waits for the server to show their own keystroke; the acknowledgement only tells the client that its operation is now part of the official history.

## Operational Transform vs CRDT {#d10-docs-ot-crdt}

When two people edit the same text concurrently, each edit was made against a version of the document that did not include the other edit. Applying both naively, by position, gives different results depending on the order in which each replica receives them. **Operational transformation (OT)** fixes this by rewriting (transforming) an incoming operation to account for operations already applied. **Conflict-free replicated data types (CRDTs)** avoid rewriting by giving every character a permanent unique identity, so operations refer to identities instead of positions and can be applied in any order. Both reach **convergence**; they differ in where the complexity lives and what infrastructure they need.

### The problem in one example

The document is `cat`. Ana inserts `a` at position 0 (wanting `acat`). At the same time Bo appends `s` at position 3 (wanting `cats`). Ana's browser applies her edit, then receives Bo's "insert `s` at 3": applying that to `acat` gives `acast`, which is wrong, because position 3 now means something else. Bo's browser applies his edit, then Ana's "insert `a` at 0", giving `acats`. The two copies now differ, forever.

### Operational transformation

OT's idea is that when an operation arrives that was made concurrently with operations you have already applied, you **transform** it against them first. For two inserts: if the other insert was at an earlier position, shift yours right by its length. For an insert and a delete: if the delete was earlier, shift left. If two deletes removed the same character, the second becomes a no-op. When two inserts land at the same position, a deterministic **tie-breaker** (for example comparing client ids) decides which goes first, and both sides must use the same rule.

```js title="ot.js"
// Operational transformation for plain-text insert and delete (one character each).
// An op is { type: 'ins', pos, ch, site } or { type: 'del', pos }.
const apply = (s, op) => op.type === 'ins'
  ? s.slice(0, op.pos) + op.ch + s.slice(op.pos)
  : s.slice(0, op.pos) + s.slice(op.pos + 1);

// Transform a so it can run after b has already been applied.
function transform(a, b) {
  if (a.type === 'ins' && b.type === 'ins') {
    // Same position: break the tie by site id so both sides agree.
    if (a.pos < b.pos || (a.pos === b.pos && a.site < b.site)) return a;
    return { ...a, pos: a.pos + 1 };
  }
  if (a.type === 'ins' && b.type === 'del') return a.pos <= b.pos ? a : { ...a, pos: a.pos - 1 };
  if (a.type === 'del' && b.type === 'ins') return a.pos < b.pos ? a : { ...a, pos: a.pos + 1 };
  // del vs del: if both deleted the same character, a becomes a no-op.
  if (a.pos === b.pos) return { type: 'noop' };
  return a.pos < b.pos ? a : { ...a, pos: a.pos - 1 };
}
const run = (s, op) => op.type === 'noop' ? s : apply(s, op);

function both(label, start, a, b) {
  const naiveA = apply(apply(start, a), b), naiveB = apply(apply(start, b), a);
  const otA = run(apply(start, a), transform(b, a));
  const otB = run(apply(start, b), transform(a, b));
  console.log(`${label}: naive ${JSON.stringify(naiveA)} vs ${JSON.stringify(naiveB)}` +
    ` | OT ${JSON.stringify(otA)} vs ${JSON.stringify(otB)}`);
}

both('ins/ins ', 'cat', { type: 'ins', pos: 0, ch: 'a', site: 1 },
                        { type: 'ins', pos: 3, ch: 's', site: 2 });
both('same pos', 'cat', { type: 'ins', pos: 1, ch: 'X', site: 1 },
                        { type: 'ins', pos: 1, ch: 'Y', site: 2 });
both('ins/del ', 'cart', { type: 'ins', pos: 3, ch: 'x', site: 1 },
                         { type: 'del', pos: 1 });
both('del/del ', 'cart', { type: 'del', pos: 2 }, { type: 'del', pos: 2 });
```

```output
ins/ins : naive "acast" vs "acats" | OT "acats" vs "acats"
same pos: naive "cYXat" vs "cXYat" | OT "cXYat" vs "cXYat"
ins/del : naive "crxt" vs "crtx" | OT "crxt" vs "crxt"
del/del : naive "ca" vs "ca" | OT "cat" vs "cat"
```

Each line applies the same two concurrent operations in both orders. Naively, the first three cases diverge. The last case is subtler: both naive copies agree on `ca`, but they are **wrong**, because two people deleted the same `r` and the naive approach removed two characters. OT turns the second delete into a no-op and both copies read `cat`. The "same pos" line shows the tie-breaker: site 1's `X` goes before site 2's `Y` on both replicas.

**Why OT usually has a central server.** Transformation functions for two operations are easy. Making them correct when three or more replicas exchange operations in arbitrary orders requires the functions to satisfy extra properties (known in the literature as TP1 and TP2), and many published OT algorithms were later found to violate TP2. The practical escape, used since the Jupiter system of the mid-1990s and by Google Docs, is a **central server that defines one order**. Each client only ever transforms against the server's sequence; the server transforms each incoming operation against the operations committed since that operation's `baseRev`. With a single order, only the simple two-way property is needed. That is exactly the one-session-owner-per-document design above.

The client side has a small state machine: at most one operation **in flight** (sent, not yet acknowledged) and a **buffer** of local operations typed since. When a remote operation arrives, the client transforms it against the in-flight and buffered operations before applying it, and transforms its own pending operations against the remote one. When the acknowledgement arrives, the buffer is sent as the next in-flight operation.

### CRDTs

A **CRDT** is a data structure designed so that replicas can apply operations in any order, any number of times, and still converge, without a central coordinator. For text, a sequence CRDT gives every inserted character a **unique, permanent id**, typically a (counter, site) pair, like a Lamport timestamp ([[d4-logical-clocks]]). An insert says "put character `x` with id (5, B) **after the character with id (2, A)**", not "at position 3". Because ids never change, the instruction means the same thing on every replica regardless of what else has happened. Concurrent inserts after the same character are ordered by comparing ids, which every replica does identically. Deletes mark a character as deleted (a **tombstone**) instead of removing it, because a later insert may still refer to it as its anchor.

```js title="crdt.js"
// A minimal sequence CRDT (in the style of RGA): every character has a unique id
// (counter, site) and is inserted after a known id. Deletes leave tombstones.
class Replica {
  constructor(site) { this.site = site; this.clock = 0; this.items = []; }
  // Ids compare by counter, then site; larger ids sort first among siblings.
  static newer(a, b) { return a[0] !== b[0] ? a[0] > b[0] : a[1] > b[1]; }
  idx(id) { return this.items.findIndex(x => x.id[0] === id[0] && x.id[1] === id[1]); }
  localInsert(afterIndex, ch) {         // afterIndex counts visible chars, -1 = start
    const visible = this.items.filter(x => !x.deleted);
    const after = afterIndex < 0 ? null : visible[afterIndex].id;
    const op = { type: 'ins', id: [++this.clock, this.site], after, ch };
    this.apply(op); return op;
  }
  localDelete(index) {
    const op = { type: 'del', id: this.items.filter(x => !x.deleted)[index].id };
    this.apply(op); return op;
  }
  apply(op) {
    if (op.type === 'del') { this.items[this.idx(op.id)].deleted = true; return; }
    this.clock = Math.max(this.clock, op.id[0]);
    let i = op.after === null ? 0 : this.idx(op.after) + 1;
    // Skip over concurrent inserts at the same spot that have larger ids.
    while (i < this.items.length && Replica.newer(this.items[i].id, op.id)) i++;
    this.items.splice(i, 0, { id: op.id, ch: op.ch, deleted: false });
  }
  text() { return this.items.filter(x => !x.deleted).map(x => x.ch).join(''); }
}

const a = new Replica('A'), b = new Replica('B');
// Both start from "hi", created on A and delivered to B.
const base = [a.localInsert(-1, 'h'), a.localInsert(0, 'i')];
base.forEach(op => b.apply(op));

// Offline, concurrently: A types "!" at the end, B types " there" then deletes "i".
const opsA = [a.localInsert(1, '!')];
const opsB = [];
' there'.split('').forEach((ch, k) => opsB.push(b.localInsert(1 + k, ch)));
opsB.push(b.localDelete(1));
console.log('A alone:', JSON.stringify(a.text()), '| B alone:', JSON.stringify(b.text()));

// Exchange in opposite orders; each replica applies the other's ops.
opsB.forEach(op => a.apply(op));
opsA.forEach(op => b.apply(op));
console.log('after sync A:', JSON.stringify(a.text()), 'B:', JSON.stringify(b.text()));
console.log('stored items incl. tombstones:', a.items.length, 'visible:', a.text().length);
```

```output
A alone: "hi!" | B alone: "h there"
after sync A: "h there!" B: "h there!"
stored items incl. tombstones: 9 visible: 8
```

Both replicas start with `hi`. While disconnected, A appends `!` after `i`, and B types ` there` after `i` and then deletes the `i` itself. B's deletion does not break A's `!`, even though `!` was anchored to the now-deleted `i`: the `i` survives as a tombstone, so the anchor still exists. A's `!` and B's space were both inserted right after `i` with the same counter (3); comparing site ids puts B's space first on both replicas, and both end with `h there!`. No server transformed anything. The last line shows the cost: 9 stored items for 8 visible characters, and in a real document tombstones and per-character ids can make the CRDT state several times larger than the text, which is why production CRDT libraries spend most of their engineering on compact encodings.

The example uses an approach close to RGA (replicated growable array). Other sequence CRDTs (Logoot, LSEQ, Fugue, YATA as used in Yjs) differ in how they generate ids and order siblings. Research has shown that some of them can **interleave** characters when two people type words at the same spot concurrently (producing `wHoerlldo` from `Hello` and `world`); newer algorithms are designed to avoid this, so check a library's behaviour if that matters.

### OT and CRDT compared

| Aspect | OT with a central server | CRDT |
|---|---|---|
| Latency | Local apply instant; remote edits via server, one hop | Local apply instant; can sync peer to peer or via any relay |
| Consistency | Converges by server order; intention preserved by transform rules | Converges by construction in any delivery order |
| Server role | Required: orders and transforms every operation | Optional: relays and stores; can be "dumb" |
| Metadata cost | Small: positions, revision numbers | Larger: id per character, tombstones; mitigated by run-length encoding |
| Offline | Possible, but long offline branches mean transforming long histories on reconnect | Natural: merge any two states at any time |
| Complexity | Transform functions for every pair of operation types; subtle for rich text | Data structure design and compaction are subtle; ops are simple |
| Failure behaviour | Session server is a per-document bottleneck and single orderer; needs failover | No single orderer; any replica can continue |
| Choose this when | A central service exists anyway, documents are online-first, metadata must stay small | Offline-first, peer-to-peer, local-first apps, or several servers must accept writes |

Google Docs is the classic OT design. Yjs and Automerge are widely used CRDT libraries. Figma has described its multiplayer system as inspired by CRDTs but run with a central authoritative server, which shows that the two ideas mix: a CRDT's data model with a server that still orders and validates everything.

## Presence, Offline Edits & Synchronization {#d10-docs-presence-sync}

**Presence** is the live awareness of other people in the document: who is there, where their cursor is, what they have selected. **Synchronisation** is the protocol that keeps each client's copy of the document in step with the server: sending local edits, receiving remote ones, and recovering after a disconnect, including long periods of offline editing. Both ride on the same connection, but they have opposite durability needs: edits must never be lost, and presence must never be stored.

### The session protocol

Each client tracks three things for its open document:

- **`rev`**: the last server revision it has applied.
- **In-flight operation**: at most one sent and not yet acknowledged, tagged with (`clientId`, `seq`).
- **Buffer**: local operations made since the in-flight one was sent, combined into one.

The server, owning the document, keeps the current revision and a window of recent operations. On receiving an operation with `baseRev = 1842` when the server is at 1845, it transforms the operation against revisions 1843-1845 (OT) or simply integrates it (CRDT), assigns revision 1846, appends it to the log, acknowledges the author and broadcasts it to others. The one-in-flight rule means the server never has to reason about a client's operations being reordered among themselves, and the batching it forces (everything typed while waiting is merged into one buffer) naturally reduces message rates on slow connections.

**Ordering and duplicates.** The server holds the last `seq` acknowledged per `clientId` for the session. If a client resends `seq 57` after a reconnect and the server already committed it, the server re-sends the acknowledgement instead of applying it again ([[d4-ordering-duplicates]]).

### Reconnecting

A short disconnect (a tunnel, a laptop lid) is routine:

1. The client keeps editing locally; its buffer grows.
2. On reconnect, it rejoins with `rev = 1842` and resends its in-flight operation with the same (`clientId`, `seq`).
3. The server sends every operation after 1842 (from memory or the log). The client transforms its pending operations against them, applies them, and continues.
4. If the gap is too large to replay cheaply (the server no longer has that range in memory, or thousands of operations happened), the server sends a fresh snapshot plus the tail, and the client rebases its pending local operations on top.

### Offline editing

Long offline periods (a flight) are the same mechanism stretched: the client persists its pending operations in local storage (IndexedDB in a browser) so that closing the tab does not lose them, and syncs on reconnect. Three practical problems appear:

- **Large rebases.** With OT, an offline branch of 5,000 operations must be transformed against perhaps 20,000 server operations. That works but is slow and makes the "intention" of edits harder to preserve (an offline user's edit to a paragraph someone else deleted will vanish). CRDTs merge such branches more naturally, which is why offline-first products often choose them.
- **Permissions changed meanwhile.** The user may have lost edit access while offline. The server must check permissions at sync time and reject the operations, telling the user clearly and offering to save their text as a copy.
- **Surprising merges.** Two people rewriting the same paragraph offline will both have their characters kept, interleaved by the algorithm's rules; the result is converged but may read badly. Products show "edited while you were offline" markers or open the version history so people can review.

### Presence

Presence messages (cursor position, selection, "Ana is typing") are frequent and disposable. They are:

- **Sent at a limited rate**, for example at most 10 per second per client, and coalesced: only the latest cursor matters.
- **Never written to the operation log** or a database. If a presence message is lost, the next one corrects it.
- **Expired** if not refreshed: a user whose client stops sending heartbeats disappears from the presence list after a few seconds.
- **Relative to the document**, not absolute: a cursor at "character 125" is wrong as soon as someone inserts text before it. Clients transform remote cursors through incoming operations exactly like any other position, or (with CRDTs) express cursors as "just after the character with id (17, B)", which stays correct automatically.

For very popular documents (a company-wide announcement opened by 5,000 people), presence fan-out becomes the dominant cost: 5,000 cursors each updating several times per second would be millions of messages. The fix is to cap it: show individual cursors only for editors or the first N viewers, aggregate the rest as "and 4,950 others", and put viewers on a read-only broadcast tier that receives operations but no presence.

### Hands-on: presence cost

A quick calculation shows why presence needs limits. With `n` participants each sending `r` cursor updates per second, and every update delivered to everyone else, the server sends `n × (n − 1) × r` messages per second.

```js title="presence.js"
// Messages per second the server must send for cursor presence in one document.
const fanout = (n, r) => n * (n - 1) * r;
for (const n of [2, 10, 100, 1000]) {
  const raw = fanout(n, 10);
  // Mitigation: 4 updates/s, and only the first 20 participants broadcast cursors.
  const capped = Math.min(n, 20) * (n - 1) * 4;
  console.log(`${String(n).padStart(4)} users: raw ${raw.toLocaleString('en-US')}/s,` +
    ` capped ${capped.toLocaleString('en-US')}/s`);
}
```

```output
   2 users: raw 20/s, capped 8/s
  10 users: raw 900/s, capped 360/s
 100 users: raw 99,000/s, capped 7,920/s
1000 users: raw 9,990,000/s, capped 79,920/s
```

Raw presence grows with the square of the number of participants: ten users are trivial, a thousand would need about ten million messages per second for one document. Capping the rate and the number of broadcasting participants changes the growth from quadratic to roughly linear, which is what makes large documents usable.

### Sync strategies compared

| Strategy | Latency | Consistency | Cost | Failure behaviour | Choose this when |
|---|---|---|---|---|---|
| WebSocket session with one owner per document | Lowest | Single order per document | Long-lived connections, session failover | Reconnect and resume from `rev` | Real-time editing; the default |
| HTTP long polling or SSE plus POST for edits | Slightly higher | Same, ordering by server | Cheaper on some proxies | Resume by `rev` | WebSockets blocked by networks |
| Periodic full-document save, last writer wins | Seconds | Loses concurrent edits | Cheapest | Silent data loss | Single-user editors only |
| Peer-to-peer CRDT sync (WebRTC) | Low between peers | Converges without server | No server work for edits | Peers must meet or relay | Local-first apps, small groups |
| CRDT with a relay server | Low | Converges; server stores and forwards | Moderate | Relay is stateless-ish and easy to fail over | Offline-first products at scale |

## Snapshots, History & Compaction {#d10-docs-snapshots-history}

A collaborative document is stored as an **operation log**: every change ever accepted, in order. A **snapshot** is the full document content at a particular revision, computed by applying all operations up to that point. **Version history** lets users view and restore past states of the document. **Compaction** is the process of shrinking what is stored and replayed, by folding old operations into snapshots and thinning fine-grained history. These ideas keep the operation log, which is perfect for correctness, from becoming a performance and cost problem.

### Why snapshots are needed

The estimate gave 4 TB of operations per day across the system. For a single long-lived document, a few years of daily editing can be hundreds of thousands of operations. Opening it by replaying every operation from revision 0 would take seconds and cost CPU on every open. A snapshot every few hundred operations means that opening the document costs one snapshot read plus a short tail of operations.

```js title="snapshots.js"
// Op log plus periodic snapshots: loading cost and point-in-time history.
const apply = (s, op) => op.type === 'ins'
  ? s.slice(0, op.pos) + op.text + s.slice(op.pos)
  : s.slice(0, op.pos) + s.slice(op.pos + op.len);

// Build a deterministic log of 1,000 ops: mostly appends, some deletes.
const log = [];
let doc = '';
for (let rev = 1; rev <= 1000; rev++) {
  const op = rev % 10 === 0 && doc.length > 3
    ? { type: 'del', pos: doc.length - 3, len: 2 }
    : { type: 'ins', pos: doc.length, text: String.fromCharCode(97 + (rev % 26)) };
  doc = apply(doc, op);
  log.push({ rev, op });
}

function load(targetRev, snapshots) {
  // Start from the newest snapshot at or before targetRev, then replay the tail.
  const snap = [...snapshots].reverse().find(s => s.rev <= targetRev) || { rev: 0, text: '' };
  let text = snap.text, replayed = 0;
  for (const { rev, op } of log) {
    if (rev <= snap.rev || rev > targetRev) continue;
    text = apply(text, op); replayed++;
  }
  return { text, replayed, from: snap.rev };
}

for (const every of [Infinity, 100]) {
  const snapshots = [];
  if (every !== Infinity) {
    let t = '';
    for (const { rev, op } of log) {
      t = apply(t, op);
      if (rev % every === 0) snapshots.push({ rev, text: t });
    }
  }
  const latest = load(1000, snapshots), old = load(437, snapshots);
  console.log(`snapshot every ${every}: latest from rev ${latest.from} replays ` +
    `${latest.replayed} ops (length ${latest.text.length}); ` +
    `rev 437 from rev ${old.from} replays ${old.replayed}`);
}
console.log('latest matches live doc:', load(1000, []).text === doc);
```

```output
snapshot every Infinity: latest from rev 0 replays 1000 ops (length 700); rev 437 from rev 0 replays 437
snapshot every 100: latest from rev 1000 replays 0 ops (length 700); rev 437 from rev 400 replays 37
latest matches live doc: true
```

Without snapshots, opening the latest version replays all 1,000 operations, and viewing revision 437 replays 437. With a snapshot every 100 operations, the latest version needs no replay at all, and revision 437 needs only 37 operations on top of the snapshot at 400. The last line is the correctness check: rebuilding from the log alone gives the same text as the live document, which is the invariant that lets snapshots be thrown away and recomputed at any time.

### When to snapshot

Common triggers, often combined:

- **Every N operations** (for example 500), so load time is bounded.
- **When the session closes** (the last editor leaves), so the next open is a single read.
- **On a timer** for long-running sessions (every few minutes of activity).

Snapshots are written by the session owner or a background snapshotter reading the log; either way they are idempotent (the snapshot at revision R is always the same content) and can be written to object storage with the revision in the key. The document's metadata records the latest snapshot revision.

For CRDT documents, the snapshot is the CRDT state itself (ids and tombstones included), encoded compactly; libraries such as Yjs and Automerge provide binary encodings that compress runs of characters typed in sequence by one user into a single entry.

### Version history

Users do not want to scroll through 200,000 single-keystroke revisions. Version history groups operations into **versions**: a new automatic version when there is a pause in editing (say 5 minutes), when the set of active authors changes, or when someone names a version ("Sent to legal"). Each version row stores the revision it ends at and the authors who contributed. Showing a version is `load(rev)`: nearest snapshot plus replay, exactly as above. Showing **who changed what** is computed by diffing two versions or by attributing each operation's characters to its author.

**Restore** never rewrites history. Restoring revision 1,200 when the document is at 5,000 creates revision 5,001 whose content equals revision 1,200, implemented as one large operation (or a diff) from the current content to the old content. Other collaborators receive it like any other operation, and the restore itself can be undone by restoring 5,000.

### Compaction

Storing every operation forever is correct but costly: at 4 TB per day, raw logs grow by petabytes per year. Compaction policies thin the log while keeping what users actually use:

1. **Merge adjacent operations** by the same author within a short window (typing "hello" as five inserts becomes one insert of "hello"). This alone shrinks the log several times.
2. **Keep fine-grained operations for a recent window** (for example 30 days) so that detailed history and sync for long-offline clients work.
3. **Beyond the window, keep only snapshots at version boundaries.** Older history can still be browsed version by version, just not keystroke by keystroke.
4. **CRDT tombstone collection.** Tombstones can be removed only when every replica that might still refer to them has seen the deletion. A central server can track the minimum revision acknowledged by every client (or simply force clients that have been offline longer than the window to reload from a snapshot), and then garbage-collect.

Compaction interacts with offline clients: a client offline for longer than the fine-grained window cannot be rebased operation by operation. The system must either keep enough history for the longest supported offline period, or fall back to a three-way merge of text (the old base snapshot, the server's current content, and the client's content) with the risk of conflicts that need human review.

### Storage choices compared

| Choice | Load latency | History fidelity | Storage cost | Complexity | Choose this when |
|---|---|---|---|---|---|
| Operation log only | Grows with age | Complete | High, unbounded | Low | Prototypes |
| Log plus periodic snapshots | Bounded | Complete | High; snapshots add a little | Moderate | Default for online editors |
| Log window plus version snapshots (compacted) | Bounded | Fine-grained recent, coarse older | Low | Higher: policies, offline cut-off | Large-scale products |
| Snapshots only (save whole document) | Lowest | Only saved versions | Moderate | Low | Non-collaborative editors |

## Scaling and bottlenecks

- **Per-document hot spot.** One session server orders all operations for a document. Even 100 editors typing produce a few hundred operations per second, which one server handles easily. The real per-document limit is fan-out to thousands of viewers: put viewers on a broadcast tier fed by the session server, and cap presence.
- **Many documents.** Partition by document id across session servers with a registry or consistent hashing; rebalance by moving idle documents (closing the session) rather than live ones.
- **Connections.** Gateways scale horizontally; a client reconnecting to a different gateway is routed to the same session owner via the registry.
- **Operation log writes.** 1.4 million appends per second at peak spread across a partitioned store keyed by (doc_id, rev); batching a session's operations into small group commits reduces write amplification.
- **Storage growth.** Merge operations, snapshot, compact old history, tier cold documents to cheaper storage.
- **Cold opens.** Most documents are rarely opened; a cold open reads a snapshot from object storage. Caching recently opened snapshots near session servers cuts tail latency.

## Failure walkthroughs

### A session server dies

1. Its registry leases stop being renewed and expire after a few seconds.
2. Clients see their WebSocket messages fail and reconnect through a gateway, which finds no live owner and assigns a new one.
3. The new owner loads the latest snapshot and replays the log tail to the last durable revision. Because operations are acknowledged only after being appended to the log, every acknowledged edit is there.
4. Clients rejoin with their `rev`, resend in-flight operations with the same (`clientId`, `seq`), and the server deduplicates any that were committed before the crash but not acknowledged.

Users see a brief "reconnecting" banner; nobody loses text, because unacknowledged edits remain in each client's buffer.

### Two servers both think they own a document

A network partition can make the registry give the document to a new server while the old one, cut off but alive, keeps accepting operations from some clients. Two orderers mean two conflicting revision sequences. The defence is **fencing** ([[d4-split-brain-fencing]]): each ownership grant carries an increasing epoch, and the operation log rejects appends from a stale epoch (a conditional write on "expected next revision and epoch"). The old owner's next append fails, it drops its sessions, and its clients reconnect to the new owner and rebase.

### The operation log store is slow or unavailable

The session server cannot make operations durable, so it stops acknowledging them. Clients keep typing locally (their buffers grow) and see a "saving..." indicator. The server should not broadcast unacknowledged operations to others as committed; some designs still forward them as tentative to keep the session lively, at the cost of having to retract them if the write fails. When the store recovers, buffered operations flow through normally.

### A client sends a malformed or malicious operation

The server validates every operation against the document (a delete beyond the end, an operation on a document the user can only view) and rejects it, closing that client's session if needed. Because clients apply their own operations locally first, a buggy client may now diverge; the server sends it a fresh snapshot to resynchronise.

### A client was offline for a month

Its pending operations are based on a revision older than the fine-grained history window. The server cannot transform operation by operation. It falls back to a three-way text merge using the client's base snapshot (which the client stored), the current server content and the client's content, applies the result as a new operation, and marks the document for the user to review. With a CRDT, the merge is automatic as long as tombstones for that period were not collected; this is a concrete reason CRDT systems keep tombstones longer.

### A bug corrupts a snapshot

Snapshots are derived data. Detect corruption by checksums and by periodically rebuilding snapshots from the log and comparing; repair by deleting the bad snapshot and recomputing it from the previous good snapshot plus the log. This works only while the log segment still exists, which is one reason compaction keeps snapshots at version boundaries rather than deleting everything.

## Trade-offs and alternatives

| Decision | Option A | Option B | Choose A when | Choose B when |
|---|---|---|---|---|
| Merge algorithm | OT with central server | CRDT | Online-first product, small metadata, server already in the path | Offline-first, peer-to-peer, or multi-server writes |
| Ordering | One owner per document | Any server accepts writes | OT, or simple reasoning about history | CRDT with multi-region active-active editing |
| Durability before ack | Append to log, then ack | Ack from memory, flush later | Always for user content | Presence and other disposable data only |
| History | Fine-grained window plus coarse versions | Everything forever | Cost-sensitive at scale | Regulated content that must keep every change |
| Large audiences | Viewer broadcast tier, capped presence | Everyone in one session | Documents with thousands of readers | Small teams |

## In real systems

Google Docs is built on OT with a central server ordering each document's operations, a lineage that goes back to the Jupiter collaboration system and Google Wave. Microsoft's Fluid Framework uses a central ordering service that stamps sequence numbers on operations while clients merge them deterministically. Yjs and Automerge are CRDT libraries used by many editors and local-first applications, with compact binary formats to control metadata. Figma's multiplayer design, as described by its engineers, keeps a central authoritative server per document and uses CRDT-inspired, last-writer-wins rules per object property rather than for text. Across products, the shared ingredients are the same: per-document ordering or deterministic merging, operation logs plus snapshots, ephemeral presence, and version history built from snapshots.

## Common mistakes

- **Sending whole documents and keeping the last write.** Concurrent edits are lost. Send operations and merge them.
- **Applying remote operations by raw position.** Positions shift under concurrent edits. Transform them (OT) or use stable ids (CRDT).
- **Waiting for the server before showing a keystroke.** Typing feels laggy. Apply locally, send asynchronously.
- **Storing presence in the database.** It is high-volume and disposable. Keep it in memory with expiry.
- **Peer-to-peer OT without a proven algorithm.** Multi-party OT without a central order is a known source of subtle divergence bugs. Use a central server or a CRDT.
- **Never snapshotting.** Load time grows with document age. Snapshot periodically and on session close.
- **Collecting CRDT tombstones too early.** A late operation that refers to a removed tombstone cannot be placed. Collect only when every replica has passed it, or force stale replicas to reload.
- **Implementing restore by deleting history.** Collaborators' clients and version history break. Restore by appending a new revision.

## Interview perspective

### A 45-minute walkthrough

| Time | Phase | What to say and draw |
|---|---|---|
| 0-5 min | Clarify | Text only or rich text, number of simultaneous editors, offline support, history depth, comments, scale |
| 5-10 min | Requirements and estimates | Local responsiveness, convergence, intention; 4 × 10¹⁰ ops/day ≈ 463k/s, 1.4M/s peak; 4 TB/day raw log; 5 M open docs → about 100 session servers |
| 10-15 min | API and data model | WebSocket ops with `baseRev` and (`clientId`, `seq`); operation log by (doc_id, rev); snapshots; versions; presence in memory |
| 15-22 min | High-level design | Gateways → registry → one session owner per document → log, snapshotter, fan-out; change stream for side systems |
| 22-35 min | Deep dives | The conflict example; OT transforms and why a central server; CRDT ids and tombstones; comparison. Client in-flight and buffer; reconnect; offline; presence limits. Snapshots, versions, restore, compaction |
| 35-42 min | Failures and scale | Session server crash, split ownership with fencing, log outage, long-offline clients, huge audiences |
| 42-45 min | Wrap up | Metrics: op round-trip latency, reconnect rate, divergence checks (client checksum versus server), snapshot lag, log growth |

### Questions and follow-ups

- **"Two users type at the same position at the same time. What happens?"** Both edits survive; a deterministic tie-breaker (site id, or CRDT id ordering) decides which comes first, identically on all replicas.
- **"Why does Google Docs need a server for OT?"** A single order per document means only the two-way transform property is needed; peer-to-peer OT needs stronger properties that many algorithms failed.
- **"Why not use a CRDT everywhere?"** Metadata and tombstone growth, harder rich-text semantics, and less need when a server is always present; but they shine offline.
- **"How do you scale one document to 10,000 viewers?"** Separate viewers from editors, broadcast tier, cap presence, aggregate counts.
- **"How do you show the document as of last Tuesday?"** Nearest snapshot before that revision plus a replay of the tail.
- **"How do you know replicas have not diverged?"** Clients periodically send a checksum of their content at a revision; mismatch triggers a resync from a snapshot and an alert.

**Strong signals:** showing the conflict with a concrete example, explaining one transform rule, knowing why OT is server-centric, separating presence from edits, and having a log-plus-snapshot storage story with compaction. **Mistakes that cost candidates:** last-writer-wins on whole documents, locks on paragraphs as the main mechanism, and treating every keystroke as a database transaction from the browser.

## Tests

```quiz
Q: The document is "abc". Ana deletes "b" (position 1) while Bo concurrently inserts "X" at position 2 (between "b" and "c"). With OT, what must Ana's client do to Bo's insert before applying it?
- [ ] Apply it unchanged at position 2
- [x] Shift it to position 1, because a character before it was deleted
- [ ] Shift it to position 3
- [ ] Drop it, because it conflicts with the delete
> After Ana's delete the text is "ac", and Bo meant "between b and c", which is now position 1. An insert after a deleted position shifts left by one. Applying it at 2 would give "acX", putting X after "c"; shifting right is the rule for a concurrent insert, not a delete; and OT never drops a non-conflicting edit.
```

```quiz
Q: Why does a sequence CRDT keep deleted characters as tombstones instead of removing them?
- [ ] To support undo for the deleting user only
- [x] Other replicas may still send inserts anchored after that character's id, and the anchor must still be found
- [ ] Because deleting from an array is slow
- [ ] To keep the document's visible length unchanged
> CRDT inserts say "after the character with id X". If X were physically removed, a concurrent insert anchored to it could not be placed consistently. Tombstones are hidden from the visible text, so the length does change; undo and array performance are not the reason, and tombstones are collected only once every replica has seen the deletion.
```

```quiz
Q: A session server acknowledges operations from memory and writes them to the log every 5 seconds. It crashes. What is the consequence?
- [ ] None; clients will resend everything
- [x] Edits acknowledged in the last few seconds can be lost, because clients drop acknowledged operations from their buffers
- [ ] The log will contain duplicates
- [ ] Only presence information is lost
> Clients treat an acknowledgement as "committed" and stop retaining that operation, so the only copy was in the crashed server's memory. Append to the log first, then acknowledge. Clients resend only unacknowledged operations, duplicates are not the problem, and presence loss would be harmless.
```

```quiz
Q: Estimate raw operation log growth. 5 million daily editors each produce 3,000 operations per day, stored at 120 bytes each. How much log data is written per day, before compaction?
- [ ] About 180 GB
- [x] About 1.8 TB
- [ ] About 18 TB
- [ ] About 15 GB
> 5 × 10⁶ × 3,000 = 1.5 × 10¹⁰ operations; × 120 B = 1.8 × 10¹² B ≈ 1.8 TB per day. 180 GB and 18 TB are off by a factor of 10; 15 GB is the operation count in billions confused with gigabytes.
```

```quiz
Q: A company-wide memo is opened by 3,000 people at once, and cursor updates make the session server fall over. What is the best fix?
- [ ] Shard the document across several session servers by paragraph
- [ ] Store presence in a database to persist it
- [x] Put viewers on a read-only broadcast tier, rate-limit presence, and show individual cursors only for editors or a capped number of participants
- [ ] Switch from OT to a CRDT
> Presence fan-out grows with the square of participants, so the fix is to cap who broadcasts and how often, and to separate viewers from editors. Sharding by paragraph breaks the single order per document; a database makes presence slower, not cheaper; a CRDT changes the merge algorithm but not presence volume.
```

## Practice

### Easy: transform by hand

The document is `"hello"`. Concurrently: Ana inserts `"!"` at position 5; Bo deletes position 0 (`"h"`). Write each side's state after applying its own operation, the transformed remote operation, and the final text.

> [!HINT] Hint
> A delete before an insert position shifts the insert left by one; an insert after a delete does not move the delete.

**Solution.** Ana: `"hello!"`; she receives "delete 0", which is before her insert, so it stays "delete 0", giving `"ello!"`. Bo: `"ello"`; he receives "insert `!` at 5", and since a character before position 5 was deleted, it becomes "insert `!` at 4", giving `"ello!"`. Both converge on `"ello!"`.

### Medium: choose snapshot frequency

A popular document receives 50,000 operations per day. Replaying one operation costs 20 microseconds; reading a snapshot from storage costs 30 ms; writing one costs 40 ms of background work. Opens average 2,000 per day. Compare snapshotting every 100, 1,000 and 10,000 operations by average open cost and daily snapshot work.

> [!HINT] Hint
> On average an open replays half the snapshot interval.

**Solution.** Every 100: replay ≈ 50 × 20 µs = 1 ms, open ≈ 31 ms; 500 snapshots/day × 40 ms = 20 s of background work. Every 1,000: replay ≈ 500 × 20 µs = 10 ms, open ≈ 40 ms; 50 snapshots × 40 ms = 2 s. Every 10,000: replay ≈ 5,000 × 20 µs = 100 ms, open ≈ 130 ms; 5 snapshots = 0.2 s. Every 1,000 is the sweet spot here: opens stay near the snapshot read time, and background work is negligible. Also snapshot when the last editor leaves, so most opens replay nothing.

### Hard: multi-region editing

Your users are in Europe and the US, and a document's editors are often on both continents. With one session owner per document, the far side pays about 80-100 ms extra round-trip on each acknowledgement. Design options to reduce this, and state what each gives up.

> [!HINT] Hint
> Local typing is already instant. Think about what the extra latency actually affects, and whether you need one orderer at all.

**Solution.**

1. **Keep one owner, place it well.** Put the owner in the region of the document's most active editor, and move it (between sessions) when the pattern changes. Local typing stays instant everywhere; the far side only sees remote edits and acknowledgements about 100 ms later, which is acceptable for most collaboration. This keeps OT's simple single order. It gives up nothing in correctness and is the usual answer.
2. **Edge relays.** Terminate WebSockets at the nearest region and forward over a fast backbone to the owner. This removes connection set-up and TLS costs from the long path but not the speed-of-light round trip.
3. **Multi-region CRDT.** Let each region host a replica that accepts operations and merges with the other region asynchronously. Each user's acknowledgements become local, and the regions converge by construction. It gives up the single revision order (version history must be built from merged state, with vector clocks or per-region counters), increases metadata, and makes permission checks and validation happen in each region.
4. **Decision.** Start with option 1 plus 2; choose option 3 only if measurements show that cross-region latency hurts real workflows (for example frequent simultaneous editing of the same paragraph across continents) or if regional data residency requires that edits never leave a region.

## Quick revision {#quick-revision}

- Collaborative editing applies keystrokes locally at once and sends small operations; the system must converge and preserve intention.
- Estimates: 20 M editors × 2,000 ops = 4 × 10¹⁰ ops/day ≈ 463k/s, 1.4 M/s peak; raw log 4 TB/day; 5 M open documents ≈ 100 session servers; partitions perfectly by document.
- API: WebSocket ops with `baseRev` and (`clientId`, `seq`), server acks with `rev`, broadcasts to others; presence messages separate.
- Architecture: gateways, registry with leases and epochs, one session owner per document, operation log by (doc_id, rev), snapshotter, change stream.
- OT: transform incoming operations against concurrent ones (shift positions, no-op duplicate deletes, deterministic tie-breaks); practical OT uses a central server to define one order.
- CRDT: unique (counter, site) id per character, insert-after-id, deterministic sibling order, tombstones; converges in any order; costs metadata; natural for offline and peer-to-peer.
- Client protocol: one in-flight op, a buffer, transform remote ops against pending ones; reconnect from `rev`; large gaps get a snapshot plus tail.
- Offline: persist pending ops locally; rebase on reconnect; recheck permissions; long offline beyond the history window needs a three-way merge.
- Presence: rate-limited, coalesced, in memory, expiring, positions transformed or anchored to ids; fan-out is quadratic, so cap it and separate viewers.
- Storage: append then acknowledge; snapshots every N ops and on session close; versions group revisions; restore appends a new revision; compaction merges ops, keeps a fine-grained window and version snapshots, collects tombstones only when safe.
- Failures: owner crash → lease expiry, reload snapshot plus log, clients resend; split ownership → epochs and conditional appends; log outage → stop acknowledging.

## Key takeaways {#key-takeaways}

- Concurrent edits made by position diverge; OT fixes positions by transformation, CRDTs avoid positions by giving every character a permanent id.
- A single session owner per document gives OT the one order it needs and makes revision numbers, acknowledgements and history simple.
- Durability comes from appending to the operation log before acknowledging; clients keep unacknowledged operations and resend them with stable ids.
- Presence is high-volume and disposable: keep it in memory, rate-limit it, and cap it for large audiences.
- The operation log is the truth and snapshots are a cache of it, which bounds load time, powers version history, and lets compaction control storage.
- Offline support is where CRDTs shine and where every design must decide how long history is kept.
