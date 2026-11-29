---
summary: RADIO (Requirements, Architecture, Data model, Interface, Optimizations) is a five-step structure for answering frontend system design questions. You will learn what each step produces, why the order matters, and how to move through it out loud so an interviewer can follow and steer your design.
difficulty: intermediate
minutes: 50
objectives:
  - Explain what each RADIO step produces and why the steps come in that order
  - Turn a vague prompt into functional requirements, non-functional requirements and explicit assumptions
  - Draw a component architecture and decide which part owns each piece of state
  - Design the client-server and component interfaces, including pagination and error shapes
  - Choose optimizations for performance, accessibility and internationalization that follow from the requirements
---

## Introduction

A frontend system design question usually arrives as one sentence: "Design a news feed", "Design an autocomplete", "Design Google Docs". There is no single correct answer, and the interviewer is not checking whether you reach one. They are watching how you get from a vague sentence to a design that someone could build, and whether you can explain each decision.

The difficulty is that a blank whiteboard invites rambling. Candidates often start with whatever they know best — a caching trick, a favourite state library — and forty minutes later have covered three details deeply and never said what the product does. **RADIO** is a structure that prevents this. It is an acronym for five steps, taken roughly in order:

| Step | Question it answers | What you produce |
|---|---|---|
| **R**equirements | What are we building, for whom, under what constraints? | A short list of features, quality targets and assumptions |
| **A**rchitecture | What are the main pieces and how do they talk? | A diagram of components, client stores and server |
| **D**ata model | What data exists, its shape, and who owns it? | Entities, fields, and where each piece of state lives |
| **I**nterface | How do the pieces communicate? | API endpoints or messages, and component props |
| **O**ptimizations | What makes it fast, accessible and global? | Targeted improvements tied back to requirements |

RADIO is not a law of nature; it is a checklist with a sensible order, popularised by frontend interview guides. Its value is that each step uses the output of the previous one. You cannot design a data model before you know the features, and you cannot sensibly optimize before you know what the hot paths are. Interviewers in frontend rounds commonly score candidates along roughly these same dimensions, so following the structure also makes your strengths easy to see.

## Before you start

- [[b6-sd-question-types]] — whether the question is a whole product or a single widget changes how much time each RADIO step deserves.
- [[b4-state-ownership]] and [[b4-server-vs-client-state]] — the data step depends on knowing the difference between server cache, client state and URL state.
- [[b3-core-web-vitals]] — the optimizations step talks in terms of Largest Contentful Paint, Interaction to Next Paint and Cumulative Layout Shift.
- [[b5-accessibility]] — accessibility is part of every frontend design, not an extra.

## The intuition

Think of an architect asked to design "a house". A good one does not start by choosing tiles. They ask how many people will live there, the budget, the plot, the climate (requirements). They sketch rooms and how they connect (architecture). They decide what goes in each room and who uses it (data and ownership). They specify doors, plumbing and wiring between rooms (interfaces). Only then do they talk insulation and lighting (optimizations).

The analogy has one limit worth noting: an interview is a conversation, not a handover. You are allowed — expected — to loop back. If the interviewer adds "it must work offline" during the optimizations step, you revisit the data model. RADIO gives you a default path, not a one-way street.

## Running example

The sections below use one prompt throughout so the steps connect: **"Design a news feed like Facebook's or LinkedIn's home feed."** Each section first explains the step in general and then applies it to the feed.

## Requirements & Constraints {#b6-radio-requirements}

The requirements step turns a one-line prompt into an agreed scope. It is the step candidates most often rush, and it is the one that decides whether the rest of the interview goes well, because every later decision should trace back to something written here.

You are trying to produce three short lists. **Functional requirements** describe what the user can do: see posts, like them, comment, create a post. **Non-functional requirements** describe how well the system must do it: how fast the first screen appears, which devices and networks it must support, whether it must be accessible to screen-reader users, which languages it supports. **Assumptions and constraints** are facts you choose or are given so you can make progress: "we have a backend team that will build whatever API we ask for", "the user is logged in", "we target modern evergreen browsers".

A practical way to gather these is to ask questions in a fixed order: users and devices first, then core features, then scale and quality, then out-of-scope items. Questions should be ones whose answers change the design. "Should the feed support video?" matters, because autoplay, bandwidth and layout stability all change. "What colour is the like button?" does not.

For the news feed, a reasonable result after three or four minutes is:

| Kind | Agreed item |
|---|---|
| Functional | Infinite scrolling list of posts (text, image) from people the user follows |
| Functional | Like and comment on a post; create a text or image post |
| Non-functional | First posts visible quickly on a mid-range phone over 4G |
| Non-functional | Smooth scrolling through hundreds of posts; usable by keyboard and screen reader |
| Non-functional | Supports several languages, including right-to-left scripts |
| Assumption | Feed ranking happens on the server; client just renders the order it receives |
| Out of scope | Messaging, notifications, ads, stories |

Two habits make this step stronger. First, **write the list where the interviewer can see it** and refer back to it later: "we said smooth scrolling through hundreds of posts, so here is where virtualization comes in". Second, **state assumptions instead of waiting for permission**. If the interviewer stays silent, say "I'll assume the server returns posts already ranked; tell me if you'd like me to design ranking." That keeps you moving while giving them an obvious place to redirect you.

A common failure is the opposite of rushing: spending fifteen minutes on questions. Requirements should take about five to eight minutes in a 45-minute round (see [[b6-sd-time-split]]). If you find yourself asking about edge cases of edge cases, pick a sensible default, write it down, and move on.

> [!INTERVIEW] What interviewers listen for
> They want to hear you separate must-haves from nice-to-haves and name at least one non-functional requirement without being prompted. A candidate who says "the feed must render something useful within about two seconds on a slow phone" has already shown more frontend maturity than one who lists ten features.

## Architecture Sketch {#b6-radio-architecture}

The architecture step draws the main moving parts of the frontend and how data flows between them. In a frontend design, "architecture" means the client side in detail and the server as a box: you name the major UI components, the client-side layers that hold and fetch data, and the boundary where the client talks to the network.

A useful default shape for a data-driven app has four layers. The **view** layer is the component tree the user sees. A **client store** (sometimes split into a server-cache store and a UI-state store) holds data the views read. A **data-access layer** or API client knows how to call the server, handle retries and normalise responses. The **server** is an external box with one or more endpoints. Keeping these layers distinct is what lets you later say "the composer writes to the store optimistically while the API client sends the request" without everything collapsing into one blob.

For the news feed:

```mermaid title="News feed: client architecture"
flowchart LR
  subgraph Client
    FeedPage["Feed page"] --> FeedList["Feed list (virtualized)"]
    FeedList --> PostCard["Post card"]
    FeedPage --> Composer["Post composer"]
    FeedList --> Store["Client store: posts, users, cursor"]
    Composer --> Store
    Store --> API["API client: fetch, retry, normalise"]
  end
  API --> Server["Feed API server"]
```

Walk through the diagram out loud, following one user action. "When the page loads, the feed list asks the store for posts. The store is empty, so it asks the API client for the first page. The response is normalised into posts and users, and the list renders cards. When the user scrolls near the end, the list asks for the next page using the cursor in the store." Tracing a flow proves the boxes actually connect, which a static diagram does not.

This is also where you mention rendering strategy, because it shapes the whole page: is the feed **client-side rendered**, **server-side rendered**, or a mix? A logged-in feed is personal and changes constantly, so full static generation is out. Server rendering the first page of posts can improve Largest Contentful Paint on slow devices; client rendering is simpler and the feed is not indexed by search engines anyway. Either is defensible — what matters is giving the reason. [[b6-rendering-strategy]] covers the options in depth.

Keep the diagram to around ten boxes. If you need more, you are probably drawing implementation detail that belongs in the interface or optimization steps. Spend roughly eight to ten minutes here for a product question.

> [!MISTAKE] Drawing the backend instead of the frontend
> Load balancers, databases and message queues belong in a backend design round. In a frontend round, one "API server" box is usually enough; the interviewer wants detail on the client. Add backend boxes only if they change a client decision, such as a separate real-time service the client must connect to over WebSocket.

## Data Model & Ownership {#b6-radio-data}

The data model step decides what data the client holds, what shape it has, and — the part that separates strong answers — which layer **owns** each piece. Ownership means: which place is the source of truth, who is allowed to change it, and how other parts find out it changed.

Frontend state falls into a few kinds, and naming them keeps the design clean:

| Kind | Example in the feed | Source of truth | Typical home |
|---|---|---|---|
| Server data | Posts, users, comments | The server | Server-cache store (normalised) |
| Client UI state | Is the comment box open, draft text | The browser tab | Component state |
| URL state | Selected tab ("Following" vs "For you") | The URL | Router |
| Derived state | "3 friends liked this" label | Computed | Not stored; computed on render |

The most common data-model mistake is copying server data into many component states, which then drift apart. If the same author appears in five posts and changes their avatar, five copies must update. **Normalisation** fixes this: store each entity once by id and have posts refer to authors by id, the same idea as foreign keys in a database. [[b6-derived-normalized]] goes deeper.

For the feed, a compact model in TypeScript:

```ts title="feed-model.ts"
type User = { id: string; name: string; avatarUrl: string };
type Post = {
  id: string;
  authorId: string;      // reference, not a copy of the user
  createdAt: string;     // ISO 8601, formatted per locale on render
  text: string;
  imageUrl?: string;
  likeCount: number;
  likedByMe: boolean;
};
type FeedState = {
  users: Record<string, User>;
  posts: Record<string, Post>;
  order: string[];        // post ids in server-ranked order
  nextCursor: string | null;
};

const state: FeedState = {
  users: { u1: { id: "u1", name: "Ana", avatarUrl: "/a.png" } },
  posts: {
    p1: { id: "p1", authorId: "u1", createdAt: "2026-01-05T10:00:00Z",
          text: "Hello", likeCount: 2, likedByMe: false },
    p2: { id: "p2", authorId: "u1", createdAt: "2026-01-04T09:00:00Z",
          text: "Second", likeCount: 0, likedByMe: true },
  },
  order: ["p1", "p2"],
  nextCursor: "c_abc",
};

// Changing the user once updates every post that refers to them.
state.users.u1.name = "Ana P.";
for (const id of state.order) {
  const post = state.posts[id];
  console.log(`${state.users[post.authorId].name}: ${post.text}`);
}
```

```output
Ana P.: Hello
Ana P.: Second
```

Notice three decisions in that model, each worth saying out loud. Posts store `authorId`, not a user object, so the user lives in one place. `order` is separate from `posts`, because ranking is the server's job and the client must preserve its order exactly. `nextCursor` lives with the feed because it is the only thing the client needs to ask for more. Also notice what is missing: draft text and "is the menu open" stay in components, because no other part of the app needs them.

Ownership also covers **mutations**. When the user likes a post, the store is the owner, so the like button does not flip a local boolean; it dispatches an action that updates `likedByMe` and `likeCount` in the store, which re-renders every place showing that post. If the request fails, the store rolls back. That is an **optimistic update**, and the data model is the right place to decide which fields can be updated optimistically and what the rollback looks like ([[b6-optimistic-sd]]).

## Interface & API Contracts {#b6-radio-interface}

The interface step defines how the pieces talk: the **client-server API** (endpoints or messages, request and response shapes, errors, pagination) and, for component-heavy questions, the **component API** (props, events, and what a parent can control). An interface is a contract — once both sides agree, each can be built and tested on its own.

For the client-server side, write the few calls your requirements need, not a full REST catalogue. For the feed:

| Call | Request | Response |
|---|---|---|
| Fetch feed page | `GET /feed?cursor=<c>&limit=20` | `{ posts: Post[], users: User[], nextCursor: string \| null }` |
| Like / unlike | `PUT /posts/:id/like` / `DELETE /posts/:id/like` | `{ likeCount: number, likedByMe: boolean }` |
| Create post | `POST /posts` with `{ text, imageUploadId? }` | `{ post: Post }` |

Each choice needs a reason. **Cursor-based pagination** suits a feed better than page numbers: new posts arriving at the top would shift every offset and cause duplicates or gaps, whereas a cursor marks "after this item" ([[b6-cursor-vs-offset]]). Returning `users` alongside `posts` lets the client normalise without a second round trip. Using `PUT` and `DELETE` for likes makes them **idempotent** — repeating the request after a network retry leaves the same result — which matters on flaky mobile connections.

Also define the error shape once, for example `{ error: { code: "RATE_LIMITED", message: string, retryAfterMs?: number } }`, and say how the client reacts to each class: retry with backoff for network and 5xx errors, show a message for validation errors, redirect to login for 401. [[b6-error-envelopes]] covers this.

If the question involves real-time updates — "new posts should appear without refresh" — the interface step is where you choose between polling, Server-Sent Events and WebSocket, and define the message format ([[b6-polling-vs-push]]). For a feed, a common answer is: do not insert new posts automatically (it moves content under the reader), but show a "New posts" pill that loads them on click.

For the component side, describe the public props of the main components. A widget question leans heavily on this part ([[b6-sd-widget-lld]]):

```ts title="post-card-props.ts"
type PostCardProps = {
  postId: string;                          // card reads the rest from the store
  onOpenComments: (postId: string) => void;
  density?: "comfortable" | "compact";
};

const props: PostCardProps = { postId: "p1", onOpenComments: (id) => console.log("open", id) };
props.onOpenComments(props.postId);
```

```output
open p1
```

Passing `postId` instead of a whole post object keeps the card subscribed to the store, so a like elsewhere updates it automatically. That is the data-ownership decision from the previous step showing up in the interface — the steps reinforce each other.

## Optimizations (Perf, A11y, i18n) {#b6-radio-optimizations}

The optimizations step improves the design along the non-functional requirements: **performance** (perf), **accessibility** (a11y — eleven letters between "a" and "y"), and **internationalization** (i18n — eighteen letters between "i" and "n"). It comes last because an optimization is only good if it serves a requirement, and you cannot know which requirements are under pressure until the design exists.

The strongest way to run this step is to **go back to the requirements list and address each non-functional item**, rather than reciting every technique you know. Pick the two or three that matter most for this product and go deep; mention the rest briefly.

**Performance** splits into loading and runtime. For loading the feed: server-render or stream the first page so posts appear early; split the composer and comment drawer into lazily loaded chunks since most visits only read; serve responsive images with `srcset` and explicit `width`/`height` so they do not shift layout (protecting Cumulative Layout Shift); lazy-load images below the fold. For runtime: **virtualize** the list so only the posts near the viewport are in the DOM, keeping memory and style recalculation bounded after hundreds of posts ([[b6-virtualization-sd]]); start fetching the next page before the user reaches the end, triggered by an `IntersectionObserver` sentinel; keep event handlers light so Interaction to Next Paint stays low. Tie each to a number when you can: "a mid-range phone starts to struggle with thousands of complex DOM nodes, so we keep roughly the visible posts plus a buffer mounted."

**Accessibility** for a feed has specific concerns. Each post should be an `<article>` with a heading or accessible name so screen-reader users can jump between posts; the WAI-ARIA `feed` role exists for exactly this pattern and lets assistive technology know more content loads as you move. Like buttons need `aria-pressed` to announce their toggled state. Infinite scroll traps keyboard users who want to reach the footer, so provide a way past it. Virtualization interacts with accessibility too: posts removed from the DOM are invisible to screen readers and to the browser's find-in-page, a real trade-off to state ([[b6-a11y-sd]]).

**Internationalization** means text from translation files rather than hard-coded strings, plurals handled with ICU message syntax ("1 like" vs "2 likes" differs by language — [[b6-icu-plurals]]), dates and numbers formatted with `Intl.DateTimeFormat` and `Intl.NumberFormat`, and layout built with logical CSS properties (`margin-inline-start` instead of `margin-left`) so right-to-left languages mirror correctly ([[b6-rtl-sd]]).

Other categories can appear here when the requirements call for them: offline support, security (sanitising user-generated HTML to prevent cross-site scripting), observability. Do not list them all by default; it reads as a memorised checklist.

> [!TIP] Name the trade-off with every optimization
> "Virtualization keeps scrolling smooth but breaks find-in-page and complicates screen-reader navigation, so I'd keep a generous overscan buffer and test with VoiceOver." One sentence like that is worth more than five techniques without costs.

## How the steps fit together

The steps are not five separate essays. Each feeds the next, and good candidates make those links audible. The requirement "smooth scrolling through hundreds of posts" shapes the architecture (a virtualized list component), the data model (posts by id plus an `order` array, so the virtualizer can index by position), the interface (cursor pagination with a sensible page size), and finally the optimization discussion (overscan, image sizing, prefetching). When you say "because of requirement X, I chose Y", the interviewer sees a design rather than a list.

```mermaid title="Requirements flow through every later step"
flowchart TD
  R["R: smooth scrolling, hundreds of posts"] --> A["A: virtualized feed list"]
  A --> D["D: posts by id + ordered id list"]
  D --> I["I: cursor pagination, 20 per page"]
  I --> O["O: overscan, prefetch next page, fixed image sizes"]
```

Two further points matter in practice. First, RADIO's weighting changes with question type: a product question spends longer on architecture and data, while a widget question spends longer on interface and optimizations ([[b6-sd-question-types]]). Second, the interviewer may pull you out of order — "how would the like button work?" during architecture. Answer briefly, note where it fits ("that's part of the data model; I'll come back to rollback there"), and continue. The structure helps you return; it should never make you refuse a question.

## Common mistakes

- **Skipping requirements to look decisive.** Starting to draw immediately feels confident but means designing the wrong thing. Spend the five minutes; it is what makes later decisions defensible.
- **Treating RADIO as a script.** Reciting "now I will do the D step" sounds mechanical. Use the structure internally and speak in terms of the product.
- **Optimizations unrelated to requirements.** Mentioning Web Workers for a page with no heavy computation signals memorisation. Each optimization should answer a stated need.
- **No ownership in the data model.** Listing fields without saying where they live and who updates them misses the hardest frontend problem — keeping state consistent.
- **Running out of time before optimizations.** Performance and accessibility are where frontend depth shows. Keep an eye on the clock ([[b6-sd-time-split]]).

## Interview perspective

**"Why did you choose cursor pagination?"** A good answer names the failure of the alternative: with offsets, new posts inserted at the top shift every page, so the user sees duplicates or misses posts. A cursor encodes a position in the ranked list and is stable.

**"Where does the like state live?"** In the normalised server-cache store, keyed by post id, updated optimistically and rolled back on failure. Mentioning idempotent `PUT`/`DELETE` shows you thought about retries.

**"What would you change if the feed had to work offline?"** This tests whether you can revisit earlier steps: persist the store (for example in IndexedDB), queue mutations made offline, and reconcile on reconnect ([[b6-offline-queue]]). The data model gains a "pending" status per mutation.

```quiz
Q: Why does RADIO place optimizations last rather than first?
- [ ] Optimizations are less important than the other steps
- [x] An optimization is only justified by a requirement and a design it improves, which do not exist until the earlier steps are done
- [ ] Interviewers never ask about performance until the final minute
> Optimizations are often where frontend depth shows, so they are not unimportant. They come last because you need to know which requirements are under pressure and which parts of the design are hot before choosing techniques; otherwise you list tricks that may not apply.
```

```quiz
Q: In the feed data model, why does a post store `authorId` instead of a copy of the author?
- [ ] It makes the API response smaller in every case
- [ ] TypeScript cannot nest object types
- [x] The user is stored once, so a change to the user is seen by every post that refers to them
> This is normalisation. Copies would drift apart when an author changes their name or avatar. Response size is a side effect and not always smaller; the main reason is a single source of truth.
```

```quiz
Q: The interviewer asks a data-model question while you are still drawing the architecture. What is the best response?
- [ ] Ask them to wait until you reach the data step
- [x] Answer briefly, say where it fits in your plan, and continue
- [ ] Abandon the architecture and redesign around their question
> RADIO is a default order, not a script. Refusing the question hurts the conversation; abandoning your plan loses structure. A brief answer plus a bookmark keeps both.
```

## Practice

1. Run RADIO on "Design an image-sharing app like Instagram" in 35 minutes, timing each step. Write down where you ran over.
2. For the news feed, list two requirements that would change if the target were a desktop-only internal tool. Trace how each change affects the other four steps.
3. Write the API contract for comments on a post, including pagination and an error case. Justify cursor or offset.
4. Pick one optimization for each of perf, a11y and i18n for [[b6-practice-youtube]], and state the cost of each.

## Quick revision {#quick-revision}

- RADIO = Requirements, Architecture, Data model, Interface, Optimizations; each step uses the previous one's output.
- Requirements: functional, non-functional (speed, devices, a11y, i18n), assumptions, out of scope; about 5–8 minutes; write them visibly.
- Architecture: view, client store, API client, server box; trace one user flow through the diagram; mention rendering strategy with a reason.
- Data: kinds of state (server, UI, URL, derived); normalise entities by id; name the owner and how mutations (including optimistic ones) flow.
- Interface: only the calls you need; cursor pagination for feeds; idempotent mutations; one error shape; component props for widgets.
- Optimizations: revisit each non-functional requirement; perf (loading and runtime), a11y, i18n; state the trade-off of every technique.
- Loop back when new requirements appear; answer out-of-order questions briefly and return.

## Key takeaways {#key-takeaways}

- RADIO is a default path through a frontend design so you cover scope, structure, state, contracts and quality in a sensible order.
- Requirements are the foundation: every later decision should be traceable to something agreed there.
- The data step is where frontend designs succeed or fail — decide who owns each piece of state and keep a single source of truth.
- Interfaces are contracts; justify pagination, idempotency and error handling rather than listing endpoints.
- Optimizations must answer requirements and come with their costs.
- The structure serves the conversation; adapt its weighting to the question type and the interviewer's interests.
