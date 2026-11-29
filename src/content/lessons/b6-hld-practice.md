---
summary: Nineteen worked frontend system design cases, from an infinite social feed to a collaborative spreadsheet. Each one shows which decisions make that product hard on the client, so you can recognise the same patterns in a question you have never seen.
difficulty: advanced
minutes: 120
objectives:
  - Apply one repeatable method (requirements, architecture, data, interface, optimisations) to any product-shaped frontend question
  - Identify the one or two client-side problems that dominate each product category, such as list size, realtime ordering or collaborative conflicts
  - Choose between pagination, virtualization, polling, WebSockets, optimistic updates and offline queues for a given product and justify the choice
  - Design the client data model and state ownership for realtime and collaborative applications
  - Explain the failure states (stale data, reconnects, conflicts, permission denial) a production frontend must handle
---

## Introduction

A **high-level design (HLD) frontend interview** asks you to design the client side of a recognisable product: "Design the Gmail web app", "Design a Kanban board", "Design the Netflix browse page". The interviewer is not asking for pixels. They want to see how you split the screen into components, where data comes from, how it is cached and kept fresh, which parts are expensive for the browser, and what happens when the network misbehaves.

This lesson is a casebook. It does not re-teach the building blocks; it shows how they combine. Each case is short and focused on **what makes this product different**, because that is what an interviewer is probing. A news feed is a pagination and list-performance problem. Google Docs is a conflict-resolution problem. A trading dashboard is a render-rate problem. Once you see that most products are dominated by one or two such problems, an unfamiliar question becomes "which known shape is this?" rather than a blank page.

## Before you start

- [[b6-radio-framework]] — the RADIO structure (Requirements, Architecture, Data model, Interface, Optimisations) used for every case below.
- [[b6-pagination]] and [[b6-cursor-vs-offset]] — why feeds use cursors rather than page numbers.
- [[b6-virtualization-sd]] — rendering only visible rows of a long list.
- [[b6-realtime-ui]], [[b6-reconnect-backoff]] and [[b6-polling-vs-push]] — WebSockets, Server-Sent Events (SSE) and reconnect behaviour.
- [[b6-optimistic-sd]] and [[b6-offline-queue]] — updating the UI before the server confirms.
- [[b6-caching]] and [[b6-state-architecture]] — separating server cache from UI state.
- [[b6-performance]] — Core Web Vitals and main-thread budgets.

## The method used in every case

Every case follows the same five steps, so you can practise the habit as well as the content.

1. **Requirements.** Pick the three or four core user flows and say what you are deferring. State non-functional needs: how fresh data must be, list sizes, devices, offline expectations, accessibility.
2. **Architecture.** Name the main components and the client-side modules that sit behind them: a server-state cache, a realtime connection manager, a router, workers.
3. **Data model.** Decide what is stored on the client and in what shape. Normalised entities keyed by id (see [[b6-derived-normalized]]) appear in almost every case because realtime events and optimistic updates must patch one record that several views show.
4. **Interface.** The API between client and server: REST or GraphQL endpoints, pagination contract, realtime event types.
5. **Optimisations and edge cases.** Performance, failure states, accessibility, security.

```mermaid title="The shape most product frontends share"
flowchart LR
  UI["Components"] --> Store["Client store (normalised entities + UI state)"]
  Store --> Cache["Server-state cache"]
  Cache --> API["HTTP API"]
  RT["Realtime connection"] --> Store
  Store --> Q["Offline / optimistic queue"]
  Q --> API
```

The diagram is deliberately generic. The cases below differ in which box is the hard one.

| Dominant problem | Cases |
|---|---|
| Very long lists and pagination | Social feed, Gmail, Pinterest, Instagram, Amazon search |
| Realtime ordering and reconnects | Slack, live commentary, trading, Uber |
| Collaborative conflicts | Google Docs, Sheets, Figma, Kanban |
| Media delivery | YouTube, Netflix, Spotify, Zoom |
| Dense rendering and computation | Trading, analytics, Sheets, Figma |
| Conversion-critical flows | Amazon checkout, Airbnb booking |

## Practice: News Feed / Infinite Social Feed {#b6-practice-social-feed}

An infinite social feed is a vertically scrolling list of posts (text, images, likes, comments) that loads more content as the user nears the bottom. It is the most common frontend design question because it touches pagination, list rendering, images, optimistic updates and freshness all at once.

**Requirements.** Core flows: view the feed, scroll to load more, like a post, open comments, create a post. Defer search, settings and ads. Non-functional: first posts visible fast (a good Largest Contentful Paint), smooth scrolling on mid-range phones, tolerance of flaky mobile networks.

**Pagination.** Use **cursor pagination**: the server returns `{ items, nextCursor }` and the client asks for "posts after this cursor". Offset pagination (`?page=3`) breaks on a live feed because a new post at the top shifts every later post down one position, so page 3 repeats the last post of page 2 or skips one. Cursors anchor to a position in the data, not a count (see [[b6-cursor-vs-offset]]). Even with cursors, it is cheap insurance to deduplicate by id when merging pages:

```js title="mergePage.js"
// Merge a new page into the feed, dropping posts already shown.
function mergePage(state, page) {
  const seen = new Set(state.items.map((p) => p.id));
  const fresh = page.items.filter((p) => !seen.has(p.id));
  return { items: [...state.items, ...fresh], cursor: page.nextCursor };
}

let feed = { items: [], cursor: null };
feed = mergePage(feed, { items: [{ id: 'p9' }, { id: 'p8' }], nextCursor: 'c2' });
// A new post arrived at the top, so page 2 repeats p8 at its boundary.
feed = mergePage(feed, { items: [{ id: 'p8' }, { id: 'p7' }], nextCursor: 'c3' });
console.log(feed.items.map((p) => p.id).join(','), feed.cursor);
```

```output
p9,p8,p7 c3
```

The `Set` makes the duplicate check O(1) per post, and keeping `cursor` next to the items means a retry after a failed request asks for the same page again rather than skipping one.

**Loading more.** An `IntersectionObserver` on a sentinel element a few screens above the bottom triggers the next fetch (see [[b6-infinite-scrolling]]). Guard against firing twice while a request is in flight. Provide a real "Load more" button as a fallback for keyboard and screen-reader users, because an infinite scroll can make the page footer unreachable.

**Rendering.** After a few hundred posts the DOM gets heavy. **Virtualization** keeps only visible posts plus a buffer mounted ([[b6-virtualization-sd]]). Posts have variable heights, so the list must measure items after render and cache those heights, or scroll position jumps.

**New posts and likes.** Do not insert new posts at the top while the user is reading; that moves content under their thumb. Show a "5 new posts" pill and insert on tap. A like is an **optimistic update**: flip the heart and increment the count immediately, send the request, and roll back with a toast if it fails ([[b6-optimistic-sd]]). Store posts normalised by id so that a like in the feed and the same post open in a detail view stay in sync.

**Images.** Reserve space with known width and height (or `aspect-ratio`) so loading images do not cause layout shift, use `loading="lazy"` below the fold, `srcset` for responsive sizes, and a blurred placeholder. Skeleton cards ([[b6-shimmer-ui]]) cover the first load.

> [!INTERVIEW] What the interviewer listens for
> Cursor versus offset with the concrete failure, virtualization with variable heights, the "new posts" pill instead of auto-insert, and optimistic likes with rollback. Those four points separate a strong answer from a generic one.

## Practice: Google Docs Frontend {#b6-practice-google-docs}

A collaborative document editor lets several people type in the same document at once and see each other's cursors. The hard part is not the text box; it is keeping every client's copy consistent when edits cross on the network.

**Requirements.** Core flows: open a document, type and format, see collaborators' cursors and selections (**presence**), see changes from others in near real time, work briefly offline. Non-functional: typing must never wait for the network, documents can be long.

**Why naive syncing fails.** Suppose the text is `cat`. Alice inserts `s` at position 3 (`cats`) while Bob deletes position 0 (`at`). If each client applies the other's operation as sent, Alice deletes `c` to get `ats`, but Bob inserts `s` at position 3 of `at`, which is past the end, or at the wrong place. The positions were computed against a document that no longer exists. Two families of algorithms solve this:

- **Operational Transformation (OT)** rewrites incoming operations against concurrent ones: Bob's "insert at 3" becomes "insert at 2" because a character before it was deleted. A central server orders operations, which is how Google Docs is widely described as working.
- **Conflict-free Replicated Data Types (CRDTs)** give every character a unique, ordered identity instead of a numeric position, so concurrent operations commute and replicas converge without a central transformer. Libraries such as Yjs and Automerge implement this.

In an interview, name both, pick one with a reason (OT if you already have a central server and want small documents in memory; CRDT for offline-first or peer-to-peer), and do not try to derive the algorithm in full.

**Client architecture.** The editor applies the user's keystroke to the local document immediately, then sends the operation. Incoming remote operations are transformed or merged and applied without moving the local cursor unexpectedly. A **pending buffer** holds local operations not yet acknowledged; on reconnect the client resends them. Presence (cursor positions, names, colours) travels over the same WebSocket but is **ephemeral**: it is never persisted and can be dropped under load ([[b6-presence-typing]]).

**Document model.** A rich-text document is a tree of blocks (paragraphs, headings, lists, tables) rather than one HTML string. Editing frameworks such as ProseMirror keep this model and render it to a `contenteditable` region. Long documents are rendered in chunks so that only nearby pages are fully laid out.

**Edge cases.** Undo must undo *your* changes, not a collaborator's, so the undo stack holds local operations only. Permissions (viewer, commenter, editor) gate the UI but must be enforced by the server. Comments anchor to text ranges that move as text changes, so they are stored as positions inside the collaborative model, not as raw offsets.

## Practice: YouTube Frontend {#b6-practice-youtube}

The YouTube watch page combines a video player, video metadata, a related-videos sidebar and a long comments section. The design question is mostly about **loading priority**: which of these the user needs first, and how to keep the player responsive while the rest loads.

**Requirements.** Core flows: play a video, see title and channel, browse related videos, read and post comments. Non-functional: fast start of playback, smooth playback on varying networks, good Search Engine Optimisation (SEO) for the watch page.

**Rendering strategy.** Server-render the watch page shell, title, description and related list so search engines and social previews see real content ([[b6-ssr-seo]]). The player and comments hydrate on the client.

**The player.** A browser `<video>` element cannot play an adaptive stream directly in most browsers; players use **Media Source Extensions (MSE)** to feed segments of video into the element. The stream is encoded at several bitrates and split into segments of a few seconds, described by a manifest (HLS or MPEG-DASH). **Adaptive bitrate (ABR)** logic measures download throughput and buffer level, and switches to a lower quality before the buffer runs dry. Wrap the player in its own component with a narrow interface (`play`, `pause`, `seek`, events for time updates) so the rest of the page never re-renders on every `timeupdate` event, which fires several times per second.

**Priorities.** The player and title load first. Related videos come next, with thumbnails lazy-loaded. **Comments load only when scrolled near** (an `IntersectionObserver`), because most viewers never read them and they are expensive. Comments use cursor pagination, with replies fetched on demand per thread ([[b6-widget-nested-comments]]).

**Navigation.** Clicking a related video should not reload the page. A client-side route change swaps metadata and starts the new stream; a mini-player can keep playing while the user browses, which requires the player to live above the routed content in the component tree.

**Edge cases.** Remember playback position per video so a returning user resumes. Keyboard shortcuts (space, arrow keys, `f` for fullscreen) must not fire while typing in the comment box. Captions need a track element or a custom renderer.

## Practice: Chat App (Messenger / Slack) {#b6-practice-slack}

A chat application shows a channel list, a message history per channel, a composer, unread counts and live delivery of new messages. Its core problem is **ordering and completeness of a realtime stream** across disconnects.

**Requirements.** Core flows: list channels with unread badges, open a channel and scroll its history, send a message, receive messages live, see typing indicators. Non-functional: messages appear within a second, no message is silently lost, works across several tabs.

**Transport.** A WebSocket carries new messages, edits, reactions, typing and presence ([[b6-realtime-ui]]). History is fetched over HTTP with cursor pagination going *backwards* in time.

**Ordering and gaps.** Network events can arrive late, twice, or not at all during a reconnect. Give every message a per-channel, server-assigned **sequence number**. The client remembers the last sequence it has seen per channel; a jump means messages were missed and must be fetched over HTTP; a repeat is a duplicate to ignore ([[b6-event-ordering]]).

```js title="sequenceGaps.js"
// Detect missing messages per channel by sequence number.
function receive(state, msg) {
  const last = state.lastSeq[msg.channel] ?? 0;
  if (msg.seq <= last) return { ...state, note: `dup ${msg.seq}` };
  const gap = msg.seq > last + 1 ? { from: last + 1, to: msg.seq - 1 } : null;
  return {
    lastSeq: { ...state.lastSeq, [msg.channel]: msg.seq },
    note: gap ? `fetch ${gap.from}-${gap.to}` : `ok ${msg.seq}`,
  };
}

let s = { lastSeq: {}, note: '' };
for (const seq of [1, 2, 5, 5, 6]) {
  s = receive(s, { channel: 'general', seq });
  console.log(s.note);
}
```

```output
ok 1
ok 2
fetch 3-4
dup 5
ok 6
```

Message 5 arrives after 2, so the client knows 3 and 4 are missing and backfills them. The second 5 is a duplicate redelivery and is dropped. On reconnect the client sends its last sequence per channel so the server can replay what was missed.

**Sending.** The composer creates the message locally with a client-generated id and a "sending" state, shows it immediately, and sends it. The server echoes it with the real id and sequence; the client matches on the client id and replaces the pending copy. A failed send stays in the list with a "retry" action rather than vanishing. The client id also makes retries **idempotent**: the server can ignore a second copy.

**Rendering.** Message lists are virtualized, but chat is a *reverse* list: it opens at the bottom, and loading older messages above must not move what the user is reading. Keep the scroll anchored to a message element when prepending (the CSS `overflow-anchor` property helps in browsers that support it; otherwise adjust `scrollTop` by the added height). If the user is scrolled up, show "New messages" instead of auto-scrolling.

**Unread state and tabs.** Unread counts come from the server's "last read" marker per channel, updated when the channel is visible and focused. With several tabs open, one WebSocket per tab multiplies server load; a `BroadcastChannel` or `SharedWorker` can share one connection ([[b3-shared-workers]]). The emoji picker and file previews are code-split because they are large and rarely needed.

## Practice: Email Client (Gmail / Outlook) {#b6-practice-gmail}

A web email client shows folders and labels, a thread list, a reading pane, a compose window and search. It is a **large-list and offline** problem: inboxes hold tens of thousands of threads, and users expect drafts never to be lost.

**Requirements.** Core flows: browse a label, open a thread, compose and send, search, archive or label in bulk. Non-functional: fast open for large mailboxes, keyboard-driven use, drafts survive crashes and offline periods.

**Data model.** Distinguish **threads** (conversations) from **messages**. The list shows threads with a snippet; opening one fetches its messages. Labels are many-to-many: one thread can be in Inbox and "Work", so store threads normalised by id and keep per-label ordered id lists. Archiving removes the thread from the Inbox list without deleting the entity.

**Thread list.** Cursor-paginated and virtualized. Bulk selection ("select all 2,000 conversations") must be represented as a *query* plus exclusions, not 2,000 ids in memory. Archive and label actions are optimistic with an **Undo** toast that delays or reverses the server call.

**Compose.** The compose window is a separate, lazily loaded module with a rich-text editor. Drafts autosave: debounce saves (for example every few seconds of inactivity), write them to IndexedDB first so a crashed tab keeps them, then sync to the server. If offline, queue the save and the send ([[b6-offline-queue]]); a Service Worker can cache the app shell so the client opens offline ([[b6-offline-pwa]]).

**Search.** Debounce input ([[b6-search-debounce]]), cancel stale requests with `AbortController`, and support operators such as `from:` and `has:attachment` parsed into a structured query. Results are a different list from the label view, so cache them under the query key.

**Security.** Email HTML is untrusted. Render message bodies in a sandboxed `<iframe>` or sanitise them, and block remote images by default because they can track opens ([[b6-untrusted-html]]).

**Keyboard and accessibility.** Shortcuts (`j`/`k` to move, `e` to archive) need a visible focus indicator, must be disabled inside text inputs, and the thread list should expose proper list or grid semantics.

## Practice: Uber Web App {#b6-practice-uber}

The Uber rider web app lets a user set pickup and destination, see nearby cars on a map, request a ride and follow its status. Its distinctive parts are the **map**, a **state machine** for the trip and **location permissions**.

**Requirements.** Core flows: set pickup (from geolocation or search) and destination, see price estimates, request, watch the driver approach, see trip progress. Non-functional: car positions update every few seconds; must work on mobile browsers.

**Map.** A map library (for example Mapbox GL or Google Maps JavaScript API) renders tiles; the app adds markers. Moving dozens of marker DOM elements every second is expensive, so render cars as a single symbol layer drawn on the map's canvas or WebGL context, and **interpolate** positions between updates so cars glide rather than jump. Only request cars within the visible bounds.

**Trip state machine.** A ride moves through explicit states: `idle → choosing → requesting → driverAssigned → arriving → inTrip → completed`, plus `cancelled` and `noDrivers`. Model it as a finite state machine with allowed transitions so that a late "driver assigned" event cannot resurrect a cancelled trip. The server is the authority; the client renders whatever state the latest event says and refetches the trip on reconnect.

**Realtime.** While idle, polling nearby cars every few seconds is adequate. During an active trip, a WebSocket or SSE stream pushes driver location and state changes ([[b6-polling-vs-push]]). On reconnect, fetch the current trip snapshot before resuming the stream.

**Geolocation.** `navigator.geolocation` requires a secure context (HTTPS) and a user permission prompt. Ask only when the user taps "use my location", explain why, and handle denial by falling back to address search. Prices and surge multipliers come from the server with an expiry; show a clear banner when surge applies and re-quote if the estimate has expired.

## Practice: Trading Dashboard {#b6-practice-trading}

A trading dashboard shows live prices, an order book, charts, positions and an order form. Prices can change hundreds of times per second, so the problem is **render throughput**: the browser can paint about 60 frames per second, and updating the DOM on every tick wastes work and freezes the page.

**Requirements.** Core flows: watchlist of live prices, order book for one symbol, candlestick chart, place and cancel orders. Non-functional: displayed data never silently stale, order actions are safe under retries.

**Batching ticks.** Do not render each message. Buffer incoming ticks and flush once per animation frame, keeping only the latest value per symbol:

```js title="tickBatching.js"
// Coalesce ticks: keep only the latest price per symbol until the next frame.
const pending = new Map();
let frames = 0;

function onTick(t) { pending.set(t.symbol, t.price); }

function flush() {
  frames++;
  const batch = [...pending].map(([s, p]) => `${s}=${p}`).join(' ');
  pending.clear();
  console.log(`frame ${frames}: ${batch}`);
}

// requestAnimationFrame is a browser API; a 16 ms timer stands in for it here.
const ticks = [['AAPL', 190.1], ['MSFT', 410.2], ['AAPL', 190.3], ['AAPL', 190.2]];
ticks.forEach(([symbol, price]) => onTick({ symbol, price }));
setTimeout(() => {
  flush();
  onTick({ symbol: 'MSFT', price: 410.0 });
  setTimeout(flush, 16);
}, 16);
```

```output
frame 1: AAPL=190.2 MSFT=410.2
frame 2: MSFT=410
```

Four ticks became one render with two updates. Note that `410.0` prints as `410`; a real UI formats prices with a fixed number of decimals per instrument. Parsing high-volume messages can itself move into a Web Worker ([[b3-worker-heavy-computation]]).

**Order book.** The server sends a snapshot followed by incremental updates with sequence numbers. Apply updates in order; on a gap, discard the book and request a fresh snapshot, because a book built from a missed update is wrong in ways the user cannot see. Highlight changed cells briefly, and render deep books in a fixed-row grid or canvas.

**Charts.** Canvas-based charting handles thousands of candles; update only the last candle on each flush.

**Staleness and orders.** Show connection status and the age of the last update. If no data arrives for a few seconds, grey out prices and disable "market" orders rather than letting the user trade on old numbers. Orders carry a client order id for idempotency; the button shows "submitting" and the order appears as pending until the server confirms. Never optimistically show an order as filled.

## Practice: Pinterest Masonry {#b6-practice-pinterest}

Pinterest shows images of different heights in a **masonry** grid: fixed-width columns where each new pin goes into whichever column is currently shortest, so there are no gaps. The design question is how to lay this out efficiently for an endless list.

**Requirements.** Core flows: browse an infinite grid, open a pin, save a pin to a board. Non-functional: no layout shift as images load, smooth scrolling with thousands of pins, responsive column count.

**Layout.** Pure CSS options are limited: CSS columns fill top-to-bottom per column, which breaks reading order and reshuffles when more items load; native CSS masonry layout has been proposed but is not yet supported across browsers. The reliable approach is to compute positions in JavaScript. Because the API returns each image's width and height, the height of each pin at the column width is known **before the image loads**:

```js title="masonry.js"
// Place each pin in the currently shortest column.
function layout(pins, columns, gap) {
  const heights = new Array(columns).fill(0);
  return pins.map((pin) => {
    const col = heights.indexOf(Math.min(...heights));
    const top = heights[col];
    heights[col] += pin.h + gap;
    return { id: pin.id, col, top };
  });
}

const pins = [
  { id: 'a', h: 300 }, { id: 'b', h: 120 }, { id: 'c', h: 200 },
  { id: 'd', h: 150 }, { id: 'e', h: 90 },
];
for (const p of layout(pins, 3, 10)) console.log(p.id, 'col', p.col, 'top', p.top);
```

```output
a col 0 top 0
b col 1 top 0
c col 2 top 0
d col 1 top 130
e col 2 top 210
```

Pin `d` goes to column 1 because its height (130 including the gap) is the smallest; `e` then picks column 2 at 210 rather than column 0 at 310. Each pin is absolutely positioned at `(col * (width + gap), top)`. When new pages arrive, layout continues from the current `heights` instead of recomputing everything.

**Virtualization.** Since every pin's position is known, the grid can mount only pins whose `top` falls within the viewport plus a buffer. A resize changes the column count and requires a full recompute, so debounce it.

**Images.** Serve sizes matching the column width with `srcset`, show the pin's dominant colour as a placeholder, and lazy-load. Saving a pin is optimistic.

## Practice: Video Streaming (Netflix) {#b6-practice-netflix}

The Netflix web app is a browse page of horizontally scrolling rows of titles, a detail view and a full-screen player. Compared with YouTube, it emphasises **personalised browse performance** and **protected content**.

**Requirements.** Core flows: browse rows, preview a title on hover or focus, play, resume where you left off, switch profiles. Non-functional: browse must feel instant, works on TVs and low-power devices as well as laptops.

**Browse page.** The page has dozens of rows, each with dozens of titles. Load the first few rows with the page, then load rows as they approach the viewport. Each row is horizontally virtualized. Box art is the main payload, so images are sized precisely and lazy-loaded, with the next row's images prefetched when the network is idle. Hover previews start a muted trailer after a short delay so that sweeping the mouse across a row does not start twenty videos.

**Focus navigation.** On TVs and with keyboards, users move with arrow keys, so the app needs a **spatial navigation** model: a focus manager that knows which element is above, below, left and right. Focus state is part of the app state, and rows scroll to keep the focused title visible.

**Player.** Like YouTube, adaptive streaming via MSE. Paid content additionally uses **Encrypted Media Extensions (EME)**, the browser API that hands encrypted segments to a Digital Rights Management (DRM) module (Widevine, PlayReady or FairPlay depending on browser). The license request goes to a license server; failures need specific messages ("This browser does not support HD playback") rather than a generic error. Playback position is saved periodically and on pause so that "Continue watching" works across devices.

**Personalisation and profiles.** Row composition comes from the server per profile. Switching profiles clears the client cache, because cached rows from one profile must never show in another.

## Practice: E-commerce Marketplace {#b6-practice-amazon}

An e-commerce marketplace has a home page, search with filters, product detail pages, a cart and checkout. Its priorities are **SEO and load speed** for discovery pages and **correctness** for cart and checkout, because slow pages and lost carts cost revenue directly.

**Requirements.** Core flows: search and filter, view a product, add to cart, checkout. Non-functional: product and search pages indexable and fast on mobile; cart consistent across devices; checkout robust.

**Rendering.** Product and category pages are server-rendered or statically generated with periodic revalidation, then served from a Content Delivery Network (CDN) ([[b6-rendering-strategy]], [[d5-cdn]]). Price and stock change often, so they are fetched separately or revalidated more frequently than the description.

**Search and filters.** Filters live in the URL (`?q=shoes&size=42&brand=acme`) so results are shareable, back-button friendly and crawlable ([[b6-client-server-url-state]]). Facet counts come from the search response. Updating a filter cancels the in-flight request.

**Cart.** The server owns the cart for signed-in users; guests get a cart id in a cookie, merged on sign-in. "Add to cart" can be optimistic for the badge count, but the server's response (stock, price) wins and any change is shown clearly.

**Checkout.** Not optimistic. Validate each step, show precise field errors, and protect the final "Place order" with an **idempotency key** so a double click or retry cannot create two orders ([[b6-forms-checkout-ux]]). Payment fields are embedded from the payment provider in an iframe so card data never touches the site's own JavaScript. Third-party scripts (analytics, ads, reviews) are loaded after the main content and kept off checkout where possible ([[b6-third-party-scripts]]).

## Practice: Travel Booking {#b6-practice-airbnb}

A travel booking site such as Airbnb combines search by location and dates, a results list synchronised with a map, a listing page with photos and a calendar, and a booking flow. Its characteristic problem is **keeping list, map and filters in sync** while availability and prices change.

**Requirements.** Core flows: search by place, dates and guests; browse results on a list and map; open a listing; book. Non-functional: map panning feels responsive, prices shown match what is charged.

**List and map.** The search state (location bounds, dates, guests, filters) is the single source of truth and lives in the URL. Panning the map updates the bounds, which triggers a debounced search; the list and the map markers both render from the same result set. Hovering a card highlights its marker and vice versa, which means both read a shared `hoveredId` from UI state rather than talking to each other directly. Many markers are clustered at low zoom levels.

**Listing page.** Photos are the heaviest payload: lazy-load the gallery, preload the first image. The availability calendar fetches months on demand, and dates that cannot be booked are disabled with an accessible explanation. Date pickers must be keyboard operable and announce selected ranges.

**Pricing and booking.** The total depends on dates, guests, fees and taxes, so the client always asks the server for a **quote** and displays it, never computing the final price itself. Quotes expire; the booking request includes the quote id so the server can reject a stale one and the UI can re-quote. As with checkout, booking uses an idempotency key. Time zones matter: show dates in the listing's local time, because check-in is a local event.

## Practice: Photo Sharing {#b6-practice-instagram}

A photo sharing app such as Instagram has a feed, stories, profiles and an upload flow. The feed is close to the social feed case earlier in this lesson; the distinctive parts are **uploading media from the browser** and **stories**.

**Requirements.** Core flows: view feed, view stories, upload a photo with caption and filters, view a profile grid. Non-functional: upload works on mobile networks, images load quickly.

**Upload pipeline.** Read the file from `<input type="file" accept="image/*">`, show an immediate preview with `URL.createObjectURL`, then resize and compress on the client using a canvas or `createImageBitmap` (ideally in a Worker) so a 12-megapixel photo does not upload at full size. Filters can be applied with canvas or WebGL. Upload directly to object storage using a pre-signed URL from the API, which keeps large bodies off the application servers, then create the post with the returned media key. Show progress, allow cancel, and retry failed uploads. Strip location metadata (EXIF) unless the user opts in, for privacy.

**Stories.** A horizontal tray of avatars opens a full-screen viewer that auto-advances. Preload the next story's media while the current one plays, pause on press-and-hold or when the tab is hidden (`visibilitychange`), and track which stories were seen so rings update.

**Profile grid.** A fixed-ratio grid of thumbnails, paginated and virtualized for large accounts. Square thumbnails are generated by the server; the client never downloads originals for the grid.

## Practice: Music Streaming {#b6-practice-spotify}

A music streaming web app such as Spotify has library and playlist views, search, and a **persistent player** that keeps playing while the user navigates. That persistence is the main architectural constraint.

**Requirements.** Core flows: search, browse playlists, play, queue, control playback from anywhere in the app. Non-functional: playback never stops on navigation; gapless transitions between tracks where possible; control from other devices.

**Persistent player.** The app is a single-page application in which the audio element and player state sit in a layout component **above the router**. Routes swap the main content; the player bar never unmounts. Player state (current track, queue, position, shuffle, repeat) is a global store; position updates are frequent, so only the progress bar subscribes to them.

**Audio.** An `<audio>` element or Web Audio API plays streamed tracks; DRM-protected streams use EME as described in the Netflix case. To reduce the gap between tracks, start buffering the next track shortly before the current one ends. The **Media Session API** puts track info and play/pause/next controls on lock screens and hardware media keys.

**Playlists.** Large playlists (thousands of tracks) are virtualized tables with sortable columns. Reordering by drag is optimistic and sends a move operation (`move track X to index 12`) rather than the whole list.

**Multi-device control.** "Play on another device" means the server holds playback state per account and pushes updates to all active clients over a realtime connection; the web client may be a controller rather than the player.

## Practice: Video Conferencing {#b6-practice-zoom}

A browser video conferencing app such as Zoom or Google Meet shows a grid of participant videos, audio, chat, screen sharing and controls. Unlike streaming, media flows **in both directions with sub-second latency**, which is the job of **WebRTC (Web Real-Time Communication)**.

**Requirements.** Core flows: join a meeting, see and hear others, mute and turn off camera, share screen, chat. Non-functional: latency low enough for conversation, works with dozens of participants, degrades gracefully on poor networks.

**Media pipeline.** `getUserMedia` asks permission for camera and microphone and returns a `MediaStream`; `getDisplayMedia` does the same for screen sharing. Each client connects via `RTCPeerConnection`. A **signalling** server (often over WebSocket) exchanges session descriptions and network candidates; WebRTC defines no signalling protocol itself. Direct peer-to-peer connections between every pair scale badly (each client uploads its video to every other client), so meetings of more than a few people use a **Selective Forwarding Unit (SFU)**: each client sends one stream (often in several qualities, called simulcast) to the server, which forwards the appropriate quality to each receiver.

**Grid rendering.** Rendering 49 live videos is expensive. Show only the active speaker and a page of tiles at full rate, request low resolution for small tiles, and pause video for tiles off-screen. Active speaker detection uses audio levels from the connection's statistics.

**Device and permission UX.** A pre-join screen lets the user pick devices and preview themselves. Handle denied permissions, devices unplugged mid-call (`devicechange` event), and browser differences. Muting stops sending audio; it should also update the UI for others via signalling. Reconnect when the network changes, and show per-participant connection quality.

## Practice: Collaborative Spreadsheet {#b6-practice-sheets}

A collaborative spreadsheet such as Google Sheets combines the conflict problems of Google Docs (covered earlier in this lesson) with a grid that can have millions of cells and a **formula engine** whose results depend on each other.

**Requirements.** Core flows: edit cells, enter formulas, select ranges, scroll a large sheet, see collaborators' selections. Non-functional: scrolling and typing stay smooth with 100,000 rows.

**Grid rendering.** Creating a DOM element per cell is impossible at this scale. Virtualize in both directions, or draw the grid on a `<canvas>` and overlay a real input element only for the cell being edited. Canvas rendering is fast but loses native accessibility and text selection, so an accessible layer (an ARIA grid for the visible region) must be maintained alongside it.

**Data model.** Store cells sparsely, as a map from `"row:col"` to `{ value, formula, format }`, because most cells are empty. Row heights and column widths are separate arrays so the renderer can compute offsets.

**Formula engine.** Formulas form a **dependency graph**: `C1 = A1 + B1` means C1 depends on A1 and B1. When A1 changes, recalculate only its dependents, in topological order, and detect cycles (`A1 = B1`, `B1 = A1`) as errors. Heavy recalculation runs in a Web Worker so typing never blocks. The server also evaluates formulas, because other clients and exports need the same results.

**Collaboration.** Edits are cell-level operations (`set A1 = 5`), which conflict less often than text edits; last-writer-wins per cell is often acceptable, with structural operations (insert row, delete column) transformed against concurrent cell edits so references shift correctly.

## Practice: Design / Drawing Tool {#b6-practice-figma}

A design tool such as Figma or a whiteboard such as Excalidraw lets users draw and arrange shapes on an infinite canvas, together. It is a **rendering engine** problem combined with collaboration.

**Requirements.** Core flows: pan and zoom, create and move shapes, select and group, undo, see others' cursors and edits. Non-functional: 60 frames per second interaction with thousands of objects.

**Rendering.** Draw on `<canvas>` with 2D or WebGL, not DOM elements. A **scene graph** (tree of frames, groups, shapes) is the source of truth; each frame the renderer draws only objects intersecting the viewport, found with a spatial index such as a quadtree. Pan and zoom are a transform matrix applied to everything. Hit-testing (what is under the cursor) uses the same spatial index. Figma itself compiles a C++ renderer to WebAssembly; a JavaScript Canvas renderer is a reasonable interview answer.

**Interaction.** Dragging updates a transient state at pointer speed and commits one operation on release, so undo history and the network see one move, not hundreds. Use pointer events with `setPointerCapture` so drags continue outside the canvas.

**Collaboration.** Objects have stable ids and properties; edits are property-level (`shape 42: x = 100`). Concurrent changes to different properties merge naturally; the same property uses last-writer-wins by server order. Figma has described using a server-authoritative approach of this kind rather than full OT. Cursors and selections are ephemeral presence, throttled to a few updates per second per user and interpolated on receivers.

**Undo.** Per-user, operation-based: undo emits the inverse operation, so it composes with others' edits.

## Practice: Analytics Dashboard {#b6-practice-analytics}

An analytics dashboard shows many charts and tables over a chosen time range and filters. Its challenges are **many parallel data requests**, **large data sets** in the browser and keeping all widgets consistent with the same filters.

**Requirements.** Core flows: pick a date range and filters, view charts and KPI tiles, drill down, export. Non-functional: first useful content quickly even if some queries are slow; a slow or failed widget does not break the page.

**Architecture.** A dashboard is a configuration (list of widgets, each with a query and a chart type), often rendered from JSON ([[b6-config-driven-ui]]). Global filters live in the URL. Each widget fetches independently, with its own loading, empty and error states and an error boundary, so one slow query does not block the rest. When filters change, cancel in-flight requests so an old range cannot overwrite a new one.

**Data volume.** Ask the server for aggregated data at the resolution the chart can display (a 600-pixel-wide chart cannot show more than about 600 points per series). Use canvas-based charts for large series. Cache results by query key with a time-to-live so switching tabs is instant ([[b6-api-swr]]).

**Freshness.** Show the time the data was computed. Auto-refresh only visible widgets, and pause when the tab is hidden.

**Accessibility.** Charts need text alternatives: a summary, and a data table view of the same numbers.

## Practice: Kanban Board {#b6-practice-kanban}

A Kanban board (Trello, Jira boards) shows columns of cards that users drag between columns. The core problems are **accessible drag and drop**, **ordering** that survives concurrent moves, and optimistic updates.

**Requirements.** Core flows: view the board, create and edit cards, drag cards within and between columns, see others' changes. Non-functional: moves feel instant, boards with hundreds of cards stay smooth.

**Ordering.** Storing each card's integer index means moving one card renumbers all cards below it, and two users moving cards at once produce conflicting renumbers. Instead give each card a sortable **rank** between its neighbours: moving a card between ranks `a` and `c` gives it a rank between them, touching only that card. Fractional numbers work until precision runs out; string-based schemes (often called fractional indexing, or "LexoRank" in Jira) allow unlimited insertions with occasional rebalancing.

**Drag and drop.** The native HTML Drag and Drop API does not work well on touch devices and is hard to make accessible, so libraries implement dragging with pointer events and provide a **keyboard alternative**: focus a card, press space to pick it up, arrow keys to move, space to drop, with live-region announcements ("Card moved to Done, position 2"). Columns with many cards are virtualized, which complicates drag-over detection; libraries that support virtualization handle it.

**Sync.** A move is an optimistic local update plus a `move(cardId, columnId, rank)` request. Realtime events from others update the normalised card store; if a server response rejects a move (for example a workflow rule), the card animates back with a message.

## Practice: Live Commentary {#b6-practice-live-commentary}

A live commentary page (a cricket or football live blog, an election results page) shows a stream of updates published by editors, with a scoreboard, to a very large audience at the same moment. Its defining property is **massive fan-out with one-way updates**.

**Requirements.** Core flows: read the latest updates, see the live score, scroll back through earlier updates. Non-functional: millions of concurrent readers during a big moment; updates within a few seconds; works when the tab sleeps and wakes.

**Transport.** Readers never send data, so **SSE** fits: it is one-directional, runs over ordinary HTTP, and reconnects automatically, sending the `Last-Event-ID` header so the server can resume ([[b3-sse-vs-websockets]]). At very large scale, many sites instead **poll** a small JSON file served from a CDN every few seconds: the CDN absorbs the load, and a delay of a few seconds is acceptable for commentary. Saying this trade-off out loud is a strong interview point.

**Rendering.** The page is server-rendered for SEO and fast first paint, then new updates are prepended. As in chat, do not shift content while the user reads lower down; show a "3 new updates" button. Score changes update a small sticky component. Older updates load via cursor pagination as the reader scrolls.

**Edits and ordering.** Editors correct and delete posts, so events include `create`, `update` and `delete` with ids and timestamps or versions; the client applies them to a normalised list and ignores older versions.

**Resilience.** When the tab becomes visible after sleeping, fetch the latest snapshot instead of replaying hundreds of events. If the live connection fails, fall back to polling, and show "Live updates paused" with a retry.

## Common mistakes

**Starting with components instead of requirements.** Drawing a component tree before agreeing on scope leads to designing features nobody asked about. Spend the first few minutes on flows and constraints.

**Treating every list the same.** A feed, a chat history and a Kanban column all need different pagination direction, scroll anchoring and ordering rules. Name the difference.

**Optimism everywhere.** Optimistic updates suit likes, moves and labels, which are cheap to undo. They do not suit orders, payments or bookings, where showing success before the server confirms misleads users.

**Ignoring reconnects.** "We use WebSockets" is half an answer. Say how the client detects missed events (sequence numbers or versions), resynchronises (snapshot then stream) and backs off ([[b6-reconnect-backoff]]).

**Forgetting failure and accessibility states.** Every widget needs loading, empty, error and permission-denied states, and drag, canvas and infinite-scroll interactions need keyboard and screen-reader alternatives.

## Interview perspective

**"Design X" with an unfamiliar X.** Classify it using the table in the method section: is it list-heavy, realtime, collaborative, media or dense rendering? Then reuse the matching case's decisions and spend your time on what is unique.

**"How would you scale this to 10x users?"** On the frontend, scaling usually means bundle size, CDN caching, fewer realtime connections (shared connections across tabs, polling a CDN for fan-out), and graceful degradation, not more servers.

**"What would you monitor?"** Core Web Vitals per route, error rates per widget, realtime connection drop rate and reconnect time, and for collaborative apps the time from edit to remote visibility ([[b6-observability]]).

```quiz
Q: A live feed uses `?page=N` and users report seeing the same post twice when scrolling. What is the best fix?
- [ ] Increase the page size so boundaries happen less often
- [x] Switch to cursor pagination and deduplicate by id when merging pages
- [ ] Cache each page for longer on the client
- [ ] Reload the whole feed every time a page is requested
> New posts at the top shift every offset, so the next page repeats the previous page's last item. A cursor anchors to a position in the data. A larger page only makes the bug rarer, and caching longer does not change what the server returns for an offset.
```

```quiz
Q: A trading client receives 500 price updates per second. What should the UI do?
- [ ] Re-render the watchlist on every message so no price is missed
- [ ] Throttle the WebSocket on the server to one message per second
- [x] Buffer updates and render once per animation frame using the latest value per symbol
- [ ] Switch from WebSocket to HTTP polling
> The display can only change about 60 times per second, so intermediate values within a frame are never seen. Coalescing per frame keeps all latest prices while doing a fraction of the rendering work. Server throttling to one per second makes data visibly stale, and polling adds latency.
```

```quiz
Q: In a chat client, the last sequence seen in a channel is 41 and the next event has sequence 44. What should happen?
- [ ] Render message 44 and ignore the difference
- [x] Render 44 and fetch messages 42 and 43 over HTTP
- [ ] Drop message 44 until 42 and 43 arrive over the socket
- [ ] Reload the page
> A jump in sequence numbers means messages were missed, typically during a reconnect. Backfilling over HTTP restores completeness. Waiting for the socket may wait forever, because those events were already sent while the client was disconnected.
```

```quiz
Q: Why do Kanban boards often store a sortable rank per card instead of an integer position?
- [ ] Ranks take less storage
- [ ] Integer positions cannot be sorted in a database
- [x] A move changes only the moved card's rank, so concurrent moves do not rewrite each other's positions
- [ ] Ranks make drag and drop accessible
> With integer positions, moving one card renumbers every card after it, and two concurrent moves conflict. A rank between the two neighbours touches only one record. Accessibility is a separate concern handled by keyboard drag support.
```

## Practice

1. Pick three cases above and, for each, write the single sentence that names its dominant problem. Then pick a product not in this lesson (for example a ride-sharing driver app, a code editor or a food-delivery tracker) and classify it.
2. Extend `mergePage` so a page that arrives out of order (page 3 before page 2) is held until the earlier page arrives.
3. Modify the masonry `layout` function so it can continue from a previous call's column heights, and explain why that matters for infinite scroll.
4. Design the client data model for the email case: which entities, which keys, and which per-label lists. Show how archiving a thread changes it.
5. For the Zoom case, explain to a colleague why a mesh of peer-to-peer connections fails for 20 participants, using the number of uploaded streams per client.

## Quick revision {#quick-revision}

- Method: requirements, architecture, data model, interface, optimisations; classify the product by its dominant problem.
- Feed: cursor pagination plus id dedupe; sentinel with `IntersectionObserver`; variable-height virtualization; "new posts" pill; optimistic likes; reserved image space.
- Docs: OT (server transforms positions) or CRDT (unique ids, commute); local-first typing, pending buffer, ephemeral presence, local-only undo.
- YouTube and Netflix: SSR shell for SEO; MSE plus HLS/DASH with adaptive bitrate; EME for DRM; lazy comments; spatial focus for TV; clear cache on profile switch.
- Chat: per-channel sequence numbers to detect gaps and duplicates; client ids for idempotent sends; reverse list with scroll anchoring; one shared connection across tabs.
- Gmail: threads versus messages, many-to-many labels; drafts to IndexedDB then server; sandbox untrusted HTML; bulk selection as a query.
- Uber: canvas marker layer with interpolation; trip finite state machine; geolocation permission only on user action; server quotes with expiry.
- Trading: coalesce ticks per frame; snapshot plus sequenced deltas, resnapshot on gap; staleness indicators; never optimistic fills.
- Pinterest: shortest-column masonry from known aspect ratios; virtualize by computed `top`.
- Amazon and Airbnb: SSR or static with CDN; filters in URL; server-computed quotes; idempotency keys on order and booking.
- Instagram: client resize and compress, pre-signed direct upload, strip EXIF; preload next story.
- Spotify: player above the router; Media Session API; prebuffer next track.
- Zoom: WebRTC, signalling server, SFU with simulcast; render only visible tiles.
- Sheets and Figma: canvas rendering with accessible overlay; sparse cells and dependency graph in a Worker; scene graph with spatial index; property-level last-writer-wins.
- Analytics: independent widgets with own states; aggregate to pixel resolution; cancel on filter change.
- Kanban: fractional ranks; keyboard drag alternative; optimistic move with rollback.
- Live commentary: SSE or CDN polling for fan-out; snapshot on wake; versioned edits.

## Key takeaways {#key-takeaways}

- Most product questions are dominated by one or two client-side problems; naming them early focuses the whole answer.
- Normalised entities plus a server-state cache are the common foundation, because realtime events and optimistic updates must patch one record shown in many places.
- Realtime is never complete without a plan for missed events: sequence numbers or versions, snapshot-then-stream on reconnect, and backoff.
- Optimistic updates suit reversible, low-stakes actions; money and bookings wait for the server and use idempotency keys.
- Very large or dense views (feeds, grids, canvases, order books) require virtualization, canvas rendering or per-frame batching, each with an accessibility plan.
- Every widget needs deliberate loading, empty, error, stale and permission states.
