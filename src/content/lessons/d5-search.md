---
summary: Search systems answer "which of millions of documents best match these words?" in milliseconds by building specialised indexes beside the primary database. This lesson teaches how an inverted index and its analyzers work, how candidates are retrieved and ranked with BM25 and later stages and how relevance is measured, how tries power autocomplete, how Bloom filters answer "definitely not here" cheaply, how an indexing pipeline keeps the index fresh within about a second, and how search clusters shard and replicate to scale queries and survive failures.
difficulty: intermediate
minutes: 120
objectives:
  - Explain how analyzers and an inverted index turn text into posting lists, and trace an AND query through posting-list intersection
  - Calculate a BM25 score by hand, design a two-stage retrieve-then-rank pipeline, and evaluate rankings with precision, recall and NDCG
  - Implement prefix autocomplete with a trie and per-node top-k caching, and estimate its memory and query load
  - Size a Bloom filter for a target false-positive rate and choose where a Bloom filter (or a related sketch) saves real work
  - Design an indexing pipeline with near-real-time refresh and zero-downtime reindexing, and shard and replicate a search cluster for a given corpus size and query rate
---

## Introduction

A shopper types "wireless keyboard" into a store with fifty million products. Within a fraction of a second they expect a list that contains keyboards (not wireless mice, not keyboard covers), that treats "keyboards" and "Keyboard" as the same word, that tolerates "wireles", that puts the best-selling, in-stock, well-reviewed models first, and that shows filters such as brand and price with counts beside each. While they type, suggestions appear after each keystroke.

A relational database is not built for any of that. `WHERE title LIKE '%keyboard%'` cannot use an ordinary B-tree index because the wildcard is at the start, so the database reads every row; it has no idea that "keyboards" should match "keyboard"; and it returns matches in no useful order. At fifty million rows and thousands of searches per second, it is too slow, and even when fast it gives poor answers.

A **search system** solves this with data structures built for the questions search asks. An **inverted index** maps each word to the documents that contain it, so finding documents for a word is a lookup rather than a scan. **Ranking** functions such as BM25 score how well each match fits. **Tries** and related structures answer prefix queries for autocomplete. **Bloom filters** answer "is this key definitely absent?" using a few bits per key, which saves disk reads deep inside search engines and databases. An **indexing pipeline** keeps the index in step with the database, and **sharding and replication** spread the index across machines so it can grow and keep serving when machines fail. Elasticsearch, OpenSearch, Apache Solr (all built on the Apache Lucene library), Vespa, Algolia and the search features inside PostgreSQL apply these ideas. This lesson teaches each one, with runnable simulations.

## Before you start

- **Hashing** — Bloom filters and shard routing hash keys to positions. See [[a2-hashing]].
- **Tries** as a data structure, with insert and search code, are taught in [[a12-trie]]; this lesson covers their use at system scale.
- **Partitioning and replication** — a search cluster shards and replicates exactly like a database. See [[d4-partitioning]] and [[d4-replication]].
- **Change data capture** — the index is fed from the database's change stream. See [[d5-cdc-materialized-views]].
- **Latency percentiles** — scatter-gather queries are dominated by tail latency. See [[d4-latency-percentiles]].
- Database full-text search is covered for PostgreSQL in [[c7-full-text-search]] and [[c7-gin-indexes]]; reading it first is optional.

## The intuition: the index at the back of a book

A textbook has an index at the back: an alphabetical list of important words, each followed by the page numbers where it appears. "Replication: 73, 122, 207, 264." To find every page about replication, you do not read the book; you look up one word and get a short list of pages. That is an **inverted index**: instead of each page listing its words (the "forward" direction, which is how the book itself is organised), each word lists its pages.

The book's index makes choices that search engines also make. It does not list "the" or "and", because they appear on every page and help nobody (**stop words**). It lists "replicate", "replicas" and "replication" under one heading (**stemming**). It may say "Sharding: see Partitioning" (**synonyms**). And if you want pages about both replication and quorums, you take the two page lists and keep the pages in both (**intersection**).

The analogy stops at ranking. A book's index lists pages in page order, and every listed page counts equally. A search engine has to decide which of ten thousand matching documents is *best*, which needs statistics about how often each word appears in each document and across the whole collection. It also has to handle a book that is being rewritten thousands of times a second, which a printed index never faces.

## Inverted index {#d5-inverted-index}

An **inverted index** is a mapping from each **term** (a normalised word or token) to a **posting list**: the sorted list of IDs of documents that contain the term, usually with extra information such as how many times it appears (**term frequency**) and at which positions. It is the core data structure of full-text search: to find documents containing a word, you look the word up and read its posting list, instead of scanning every document.

### From text to terms: analyzers

Before anything is indexed, text passes through an **analyzer**, a pipeline that turns raw text into terms. A typical analyzer has three stages:

1. **Character filters** clean the raw text: strip HTML tags, normalise Unicode, replace "&" with "and".
2. A **tokenizer** splits text into tokens: on whitespace and punctuation for English; with dictionary-based segmentation for languages written without spaces, such as Chinese or Japanese.
3. **Token filters** transform tokens: lowercasing, removing stop words, **stemming** ("keyboards" to "keyboard", "running" to "run"), **synonyms** ("tv" also indexed as "television"), ASCII folding ("café" to "cafe"), and n-gram generation for partial matching.

The most important rule about analyzers: **the query must be analyzed the same way as the documents**. If documents are stemmed and lowercased but the query is not, the query "Keyboards" looks up a term that does not exist. Search engines apply the field's analyzer to the query text automatically for full-text queries, which is why choosing the right query type matters.

This leads to a distinction every search design needs. A **text** field is analyzed, used for matching words inside free text: titles, descriptions, reviews. A **keyword** field is stored as one exact value, not analyzed, used for filtering, sorting and grouping: brand, category, status, SKU, tags. In Elasticsearch, `"brand": "Logitech"` mapped as `keyword` matches a filter on exactly `Logitech`; mapped as `text`, it would be lowercased and tokenized, and aggregations on it would group individual words. Many fields are indexed both ways.

### Hands-on: build an index, intersect, rank

The program below analyzes eight product titles, builds an inverted index, and answers two AND queries by intersecting posting lists, then ranks the matches with BM25, which [[d5-search-ranking]] explains.

```js title="inverted-index.js"
// A tiny search engine: analyze text, build an inverted index, intersect posting
// lists for an AND query, and rank the matches with BM25.
const docs = [
  'Wireless keyboard with backlit keys',
  'Mechanical keyboard, wired, RGB backlight',
  'Wireless mouse and keyboard combo for the office',
  'Keyboard cover for laptops',
  'Wireless charging pad',
  'Ergonomic wireless keyboard with wrist rest and wireless receiver',
  'USB-C hub with HDMI',
  'Gaming mouse, wireless, lightweight',
];
const STOP = new Set(['with', 'and', 'for', 'the', 'a', 'of']);
// Analyzer: lowercase, split on non-letters/digits, drop stopwords, then a crude
// stemmer (plural -s) and one synonym rule (backlight -> backlit).
const stem = w => w.replace(/([^s])s$/, '$1').replace(/^backlight$/, 'backlit');
const analyze = text => text.toLowerCase().split(/[^a-z0-9]+/)
  .filter(w => w && !STOP.has(w)).map(stem);

const index = new Map();                  // term -> posting list [[docId, termFreq], ...]
const lengths = [];
docs.forEach((text, id) => {
  const terms = analyze(text);
  lengths[id] = terms.length;
  const tf = {};
  terms.forEach(t => { tf[t] = (tf[t] ?? 0) + 1; });
  for (const [t, f] of Object.entries(tf)) {
    if (!index.has(t)) index.set(t, []);
    index.get(t).push([id, f]);           // ids arrive in order, so lists stay sorted
  }
});
console.log('terms in index:', index.size);
for (const t of ['wireless', 'keyboard', 'backlit', 'mouse'])
  console.log(`  ${t.padEnd(9)} -> ${JSON.stringify(index.get(t))}`);

// AND query: walk two sorted posting lists with two pointers.
function intersect(a, b) {
  const out = []; let i = 0, j = 0;
  while (i < a.length && j < b.length) {
    if (a[i][0] === b[j][0]) { out.push(a[i][0]); i++; j++; }
    else if (a[i][0] < b[j][0]) i++; else j++;
  }
  return out;
}
const N = docs.length, avgLen = lengths.reduce((s, x) => s + x, 0) / N;
function bm25(term, id, k1 = 1.2, b = 0.75) {
  const postings = index.get(term) ?? [];
  const f = postings.find(p => p[0] === id)?.[1] ?? 0;
  const idf = Math.log(1 + (N - postings.length + 0.5) / (postings.length + 0.5));
  return idf * (f * (k1 + 1)) / (f + k1 * (1 - b + b * lengths[id] / avgLen));
}
function search(q) {
  const terms = analyze(q);
  const ids = terms.map(t => index.get(t) ?? []).reduce(
    (acc, list) => (acc === null ? list.map(p => p[0]) : intersect(acc.map(x => [x]), list)), null);
  const ranked = ids.map(id => ({ id, score: terms.reduce((s, t) => s + bm25(t, id), 0) }))
    .sort((x, y) => y.score - x.score);
  console.log(`\nquery "${q}" -> terms [${terms}] -> ${ranked.length} matches`);
  ranked.forEach(r => console.log(`  ${r.score.toFixed(3)}  #${r.id} ${docs[r.id]}`));
}
search('wireless keyboards');
search('backlit keyboard');
```

```output
terms in index: 24
  wireless  -> [[0,1],[2,1],[4,1],[5,2],[7,1]]
  keyboard  -> [[0,1],[1,1],[2,1],[3,1],[5,1]]
  backlit   -> [[0,1],[1,1]]
  mouse     -> [[2,1],[7,1]]

query "wireless keyboards" -> terms [wireless,keyboard] -> 3 matches
  1.021  #0 Wireless keyboard with backlit keys
  0.975  #5 Ergonomic wireless keyboard with wrist rest and wireless receiver
  0.931  #2 Wireless mouse and keyboard combo for the office

query "backlit keyboard" -> terms [backlit,keyboard] -> 2 matches
  1.838  #0 Wireless keyboard with backlit keys
  1.675  #1 Mechanical keyboard, wired, RGB backlight
```

Walk through what happened:

- **Analysis** turned "Wireless keyboard with backlit keys" into the terms `wireless`, `keyboard`, `backlit`, `key`. "with" was dropped as a stop word, "keys" was stemmed to `key`, and the synonym rule mapped "backlight" in document 1 to `backlit`, which is why the query "backlit keyboard" finds both document 0 and document 1.
- **The index** is small (24 distinct terms) and each posting list records `[documentId, termFrequency]`. Document 5 contains "wireless" twice, so its frequency is 2.
- **The query** "wireless keyboards" is analyzed to `wireless`, `keyboard`. Each term's posting list is already sorted by document ID, so the intersection is a two-pointer walk, linear in the lengths of the lists ([[a2-two-pointers]]). Documents 0, 2 and 5 contain both terms. Document 3 ("Keyboard cover") is correctly excluded, and so is document 4 ("Wireless charging pad").
- **Ranking** placed the short, focused title first. Document 5 mentions "wireless" twice, but it is a long title, and BM25 both limits the benefit of repeating a word and favours shorter documents.

### What a production index stores

A real inverted index holds more than posting lists of IDs:

- A **term dictionary**, a sorted structure (Lucene uses a finite state transducer, a compressed automaton) from each term to the location of its postings, which also supports prefix, wildcard and fuzzy lookups.
- **Postings with frequencies and positions.** Positions make **phrase queries** possible: "wireless keyboard" as a phrase requires `keyboard` at the position after `wireless`.
- **Compression.** Posting lists store the *differences* between consecutive document IDs (gaps are small numbers) packed in a few bits each, so a list of a million IDs can take a few hundred kilobytes. Compression matters because posting lists are read from memory or disk for every query.
- **Doc values**, a column-oriented store of field values per document, used for sorting, aggregations (the brand facet counts) and scripting, because the inverted direction is wrong for "what is the price of document 17?".
- **Stored fields** (the original document, often called `_source`) so results can be displayed without going back to the database.

### Matching beyond exact words

Users misspell, abbreviate and type fragments. Three techniques handle that:

- **Fuzzy matching** accepts terms within a small **edit distance** (insertions, deletions, substitutions, and in the Damerau variant transpositions): "wireles" is one edit from "wireless". Engines enumerate matching terms efficiently by intersecting the term dictionary with an automaton for the edit distance, rather than comparing every term. Elasticsearch's `fuzziness: AUTO` allows zero edits for very short terms, one for medium and two for longer ones.
- **N-grams** index overlapping fragments ("key", "eyb", "ybo", ...), so partial words match, at the cost of a much larger index. **Edge n-grams** index only prefixes ("k", "ke", "key", ...) and are a common way to implement search-as-you-type.
- **Synonyms and spelling suggestions** ("did you mean") come from dictionaries and query logs.

```quiz
Q: A product index maps `brand` as an analyzed text field. The brand filter shows facets such as "hewlett", "packard" and "enterprise" instead of "Hewlett Packard Enterprise", and filtering on "HP Inc." misses products. What is the fix?
- [ ] Add more shards so aggregations have more memory
- [ ] Use a fuzzy query for the brand filter
- [x] Map brand as a keyword field (optionally with a text sub-field for searching) and filter and aggregate on the keyword field
- [ ] Remove stop words from the brand field
> Aggregating and filtering on an analyzed field works on its individual terms, so a multi-word brand is split into words and loses its identity. Exact values for filters, facets and sorting belong in keyword fields; if users should also be able to find "packard" inside the brand, add a text sub-field for matching. Fuzzy queries and stop-word changes do not restore whole values, and shard count has nothing to do with it.
```

## Retrieval, ranking and relevance {#d5-search-ranking}

**Retrieval** is finding the set of documents that could answer a query (every product that matches "wireless keyboard"). **Ranking** is ordering that set so the most useful documents come first. **Relevance** is how well the final order matches what the user actually wanted, which is what you measure to know whether a change to retrieval or ranking helped. Production search engines split the work into stages because the best ranking signals are too expensive to compute for millions of candidates: a cheap stage narrows millions of documents to hundreds or thousands, and progressively more expensive stages reorder the survivors.

### Lexical scoring: from TF-IDF to BM25

The classic intuition behind text scoring has three parts:

1. **Term frequency (TF).** A document that mentions "keyboard" several times is probably more about keyboards than one that mentions it once, but the tenth mention adds little.
2. **Inverse document frequency (IDF).** A match on a rare term ("ergonomic") tells you more than a match on a common one ("black"). Terms that appear in few documents get more weight.
3. **Length normalisation.** A match in a 10-word title is stronger evidence than the same match in a 2,000-word page that mentions everything.

**TF-IDF** multiplies a term-frequency factor by an IDF factor. **BM25** ("Best Matching 25"), the default similarity in Lucene-based engines (Elasticsearch since version 5.0), refines both. For a query term t and document d:

- IDF(t) = ln(1 + (N − n + 0.5) ÷ (n + 0.5)), where N is the number of documents and n the number containing t.
- The term's score is IDF(t) × f × (k1 + 1) ÷ (f + k1 × (1 − b + b × |d| ÷ avgdl)), where f is the term frequency in d, |d| the document's length in terms, and avgdl the average length.
- The document's score is the sum over the query terms.

Two parameters control the shape. **k1** (default 1.2) sets how quickly term frequency **saturates**: with k1 = 1.2, going from one occurrence to two raises the TF factor by about 38% (from 1.0 to about 1.38 for an average-length document), and going from ten to eleven barely moves it. **b** (default 0.75) sets how strongly long documents are penalised; b = 0 ignores length entirely.

A worked example from the index above: N = 8 documents; "backlit" appears in 2, so IDF = ln(1 + 6.5 ÷ 2.5) = ln(3.6) ≈ 1.281. Document 0 has 4 terms against an average of 4.375 (35 terms over 8 documents), and contains "backlit" once, so the TF factor is 1 × 2.2 ÷ (1 + 1.2 × (0.25 + 0.75 × 4 ÷ 4.375)) = 2.2 ÷ 2.123 ≈ 1.036, and the term contributes 1.281 × 1.036 ≈ 1.327. "keyboard" appears in 5 of 8 documents, so its IDF is only ln(1 + 3.5 ÷ 5.5) ≈ 0.492, and it contributes 0.492 × 1.036 ≈ 0.510. Their sum, 1.838, is exactly what the program printed. The rarer word did most of the work.

### Beyond text: the signals that make results good

Text similarity alone ranks a $3 keyboard sticker as highly as the best-selling keyboard. Real ranking blends text scores with other signals:

- **Field weighting**: a match in the title counts more than in the description (`title^3`).
- **Business and quality signals**: sales, ratings, click-through rate, in-stock status, margin, freshness (for news, a decay function on publish date), distance (for maps and local search).
- **Personalisation**: the user's past purchases, language, location, device.
- **Filters versus scoring**: constraints such as "in stock" or "category = electronics" should be **filters**, which include or exclude without affecting scores and can be cached; putting them in the scoring part both slows queries and distorts the order.

Hand-tuning weights for dozens of signals does not scale, so mature systems use **learning to rank** (LTR): train a model (often gradient-boosted trees) on features of (query, document) pairs, with labels from human judgements or user behaviour, and apply it to the top few hundred candidates from the first stage.

### Semantic retrieval and hybrid search

Lexical matching fails when the user's words differ from the document's: "laptop for coding on trains" should find a light laptop with long battery life even if no listing contains those words. **Semantic (vector) retrieval** embeds queries and documents into vectors with a neural model and finds the nearest vectors with an approximate nearest-neighbour index ([[e5-semantic-search]], [[e5-vector-indexes]]). It handles meaning and paraphrase but is weaker on exact identifiers, part numbers and rare names, which lexical search handles well. **Hybrid search** runs both and merges the lists, commonly with reciprocal rank fusion, and a **reranker** (often a cross-encoder model that reads the query and each candidate together) reorders the merged top results ([[e5-hybrid-search]], [[e6-reranking]]).

```mermaid title="A typical multi-stage search pipeline"
flowchart LR
  Q[Query] --> A["Analyze, spell-correct, detect intent"]
  A --> L["Lexical retrieval (BM25), top 1,000"]
  A --> V["Vector retrieval (ANN), top 1,000"]
  L --> M[Merge and filter]
  V --> M
  M --> R1["Ranker: features + model, top 200"]
  R1 --> R2["Reranker: expensive model, top 20"]
  R2 --> P["Business rules: dedupe, diversity, ads"]
  P --> U[Results page]
```

What to notice: each stage reduces the candidate count by an order of magnitude so the next, more expensive stage stays affordable; the first stage must have high **recall** (never lose good candidates), while later stages optimise **precision** at the top.

### Measuring relevance

You cannot improve ranking without measuring it. Offline evaluation uses a set of queries with **relevance judgements** (graded labels from human raters, or inferred from clicks and purchases):

- **Precision@k**: of the top k results, what fraction are relevant.
- **Recall@k**: of all relevant documents, what fraction appear in the top k. This matters most for the retrieval stage.
- **MRR** (mean reciprocal rank): one over the position of the first relevant result, averaged over queries; good for "one right answer" searches such as navigation.
- **NDCG@k** (normalised discounted cumulative gain): sums graded relevance with a logarithmic discount by position (gain 2^grade − 1, divided by log2(position + 1)), divided by the best possible ordering's score, so 1.0 is perfect. It rewards putting the *most* relevant items *first*.

```js title="ranking-metrics.js"
// Measuring ranking quality. Judges graded products for the query "trail running shoes"
// (3 = perfect, 2 = good, 1 = marginal, 0 = irrelevant). Two rankers return a top 5.
const grades = { A: 3, B: 3, C: 2, D: 2, E: 1, F: 0, G: 0, H: 1, I: 0, J: 2 };
const relevant = Object.keys(grades).filter(id => grades[id] >= 2);   // 5 relevant items
const rankers = {
  'keyword only (BM25)': ['F', 'C', 'A', 'G', 'E'],    // "running" in title, wrong kind
  'BM25 + reranker': ['A', 'B', 'C', 'F', 'D'],
};
const dcg = list => list.reduce((s, id, i) => s + (2 ** grades[id] - 1) / Math.log2(i + 2), 0);
const ideal = Object.keys(grades).sort((a, b) => grades[b] - grades[a]).slice(0, 5);

for (const [name, list] of Object.entries(rankers)) {
  const hits = list.filter(id => grades[id] >= 2);
  const precision = hits.length / list.length;
  const recall = hits.length / relevant.length;
  const firstHit = list.findIndex(id => grades[id] >= 2);
  const ndcg = dcg(list) / dcg(ideal);
  console.log(`${name.padEnd(20)} precision@5 ${precision.toFixed(2)} | recall@5 ` +
    `${recall.toFixed(2)} | first relevant at #${firstHit + 1} | NDCG@5 ${ndcg.toFixed(3)}`);
}
```

```output
keyword only (BM25)  precision@5 0.40 | recall@5 0.40 | first relevant at #2 | NDCG@5 0.376
BM25 + reranker      precision@5 0.80 | recall@5 0.80 | first relevant at #1 | NDCG@5 0.916
```

The keyword-only ranker matches the word "running" but puts an irrelevant product first and finds only two of the five relevant items; the reranked list puts the two perfect products first, which NDCG rewards heavily (0.916 against 0.376). Offline metrics then need confirming **online**: an A/B test comparing click-through, add-to-cart or purchase rates, and "zero-result" and "reformulation" rates, because judged datasets never capture every query. [[e9-retrieval-metrics]] covers these metrics for AI retrieval systems.

```quiz
Q: An engineer adds a filter "in_stock = true" to a product search by putting it inside the scored part of the query (as a should clause with a boost) instead of a filter clause. What is the likely effect?
- [ ] No effect: filters and scoring clauses are equivalent
- [x] Out-of-stock products can still appear (only scored lower), scores are distorted, and the clause cannot be cached as a filter
- [ ] Queries become faster, because scoring clauses skip documents
- [ ] All results disappear, because a boosted clause must match
> A scoring (should) clause adds to the score of documents that match it but does not exclude those that do not, so out-of-stock items still appear, and the boost mixes stock status into relevance in an uncontrolled way. Filter clauses include or exclude without scoring, and engines cache their results as bitsets, which makes repeated filters cheap. Constraints the user expects to be absolute belong in filters.
```

## Tries and prefix search {#d5-trie-autocomplete}

A **trie** (prefix tree) is a tree in which each edge is a character and each path from the root spells a prefix; a node marks where a complete word or query ends. Looking up a prefix of length L takes L steps, independent of how many strings are stored, and every completion of the prefix lives in the subtree below the node you reach. That makes tries the classic structure for **autocomplete** (typeahead): as the user types "sy", walk two edges and read the best completions below. At system scale the key improvement is to **precompute and cache the top-k completions at every node**, so a lookup never has to search the subtree.

### Hands-on: scan the subtree or read a cached top-k

```js title="trie-autocomplete.js"
// Autocomplete with a trie. Each node can cache the top-k completions below it, so a
// lookup costs one walk down the prefix instead of a search of the whole subtree.
const queries = {
  'system design': 900, 'system design interview': 1200, 'systemd': 150,
  'syntax error': 400, 'symphony no 9': 80, 'sydney weather': 650,
  'sydney opera house': 300, 'synonym': 220, 'symbol': 120, 'system of a down': 500,
};
const K = 3;
class Node { constructor() { this.children = new Map(); this.count = 0; this.top = []; } }
const root = new Node();
let nodes = 1;

function insert(q, count) {
  let n = root;
  for (const ch of q) {
    if (!n.children.has(ch)) { n.children.set(ch, new Node()); nodes++; }
    n = n.children.get(ch);
  }
  n.count = count;
}
for (const [q, c] of Object.entries(queries)) insert(q, c);

// Without a cache: walk to the prefix node, then visit its whole subtree.
function completeByScan(prefix) {
  let n = root, visited = 0;
  for (const ch of prefix) { n = n.children.get(ch); visited++; if (!n) return { list: [], visited }; }
  const found = [];
  (function dfs(node, word) {
    visited++;
    if (node.count) found.push([word, node.count]);
    for (const [ch, child] of node.children) dfs(child, word + ch);
  })(n, prefix);
  found.sort((a, b) => b[1] - a[1]);
  return { list: found.slice(0, K).map(x => x[0]), visited };
}
// Precompute the top-K list at every node (done offline, e.g. when rebuilding hourly).
(function build(node, word) {
  let cands = node.count ? [[word, node.count]] : [];
  for (const [ch, child] of node.children) cands = cands.concat(build(child, word + ch));
  cands.sort((a, b) => b[1] - a[1]);
  node.top = cands.slice(0, K);
  return node.top;
})(root, '');
function completeCached(prefix) {
  let n = root, visited = 0;
  for (const ch of prefix) { n = n.children.get(ch); visited++; if (!n) return { list: [], visited }; }
  return { list: n.top.map(x => x[0]), visited };
}
console.log(`trie holds ${Object.keys(queries).length} queries in ${nodes} nodes`);
for (const p of ['s', 'sy', 'sys', 'syd', 'syz']) {
  const a = completeByScan(p), b = completeCached(p);
  console.log(`"${p}"`.padEnd(6) + ` scan visits ${String(a.visited).padStart(3)} | ` +
    `cached visits ${b.visited} | ${JSON.stringify(b.list)}`);
}
```

```output
trie holds 10 queries in 85 nodes
"s"    scan visits  85 | cached visits 1 | ["system design interview","system design","sydney weather"]
"sy"   scan visits  85 | cached visits 2 | ["system design interview","system design","sydney weather"]
"sys"  scan visits  34 | cached visits 3 | ["system design interview","system design","system of a down"]
"syd"  scan visits  26 | cached visits 3 | ["sydney weather","sydney opera house"]
"syz"  scan visits   3 | cached visits 3 | []
```

Ten queries share prefixes, so they need only 85 nodes. Without the cache, completing "s" visits all 85 nodes to collect and sort every completion; with real query logs (millions of queries) a short prefix's subtree contains most of the trie, so scanning is far too slow for every keystroke. With top-3 lists precomputed at each node, every lookup costs exactly as many steps as the prefix has characters. The price is paid elsewhere: memory for a list at every node, and work at update time, because a change in one query's count may change the top-k list of every ancestor node. That is why production autocomplete rebuilds the structure periodically (hourly or daily) from aggregated query logs rather than updating it on every search.

### Designing autocomplete at scale

The full case study is in [[d10-autocomplete]] and [[d10-autocomplete-trie]]; the core decisions are:

- **Data collection**: log searches, aggregate counts per query over a time window (with decay so trends surface), filter offensive or private queries, and build a new trie or table from the aggregates offline. Real-time trending can add a small, fast-updating layer on top.
- **Serving**: hold the prebuilt structure in memory on a fleet of servers. Shard by prefix if it does not fit on one machine (for example by first character or first two characters, with care because prefix traffic is very uneven: far more queries start with "s" than with "x").
- **Caching**: results for a prefix change slowly, so cache them in the browser and at the CDN with a short TTL ([[d5-cdn]]); the one-character and two-character prefixes, which are most of the traffic, are tiny in number and nearly always cache hits.
- **Client behaviour**: debounce keystrokes (send a request only after about 100 to 200 ms without typing) and cancel outdated requests ([[b6-search-debounce]]).

### Worked estimate: autocomplete memory and traffic

Assumptions: 100 million searches per day; users type on average 8 characters, but debouncing means about 4 requests per search; the vocabulary of suggestible queries is the top 10 million; the average query is 20 characters; prefix sharing means the trie has about 4 nodes for every query (40 million nodes, an assumption to check against real data); each node needs about 100 bytes (child pointers, count, and a top-10 list of 4-byte query IDs).

- **Memory**: 40 million nodes × 100 B = 4 GB, plus the 10 million query strings at about 20 B each, 0.2 GB. One server with 16 GB of RAM holds the whole structure, so replication for throughput and availability matters more than sharding.
- **Traffic**: 100 million × 4 = 400 million requests per day ≈ 4,600 per second on average; with a peak factor of 3, about 14,000 per second.
- **Effect of caching**: if browser and CDN caches absorb 60% of requests (an assumption; short prefixes are extremely cacheable), servers see about 5,600 per second at peak. At about 20,000 in-memory lookups per second per server, that is one server's work; run at least three per region for redundancy.

### Alternatives to a hand-built trie

- **Sorted array plus binary search**: store queries sorted; the completions of a prefix form a contiguous range found by two binary searches ([[a3-lower-upper-bounds]]). Compact and simple; ranking within the range still needs precomputation.
- **Finite state transducers**: Lucene's completion suggester stores suggestions in an FST, a compressed automaton that shares both prefixes and suffixes, using far less memory than a pointer-based trie.
- **Edge n-grams in the search index**: index every prefix of each term and use a normal search query. Flexible (filters, fuzzy matching, ranking by any field) but a larger index and slower than a dedicated suggester.
- **A key-value store keyed by prefix**: precompute `prefix → top-10` for all prefixes up to a length and store them in Redis or DynamoDB. Simple to operate and to scale; the table is large but straightforward ([[d5-key-value]]).

```quiz
Q: An autocomplete service stores each node's top-10 completions. Product wants trending queries (for example during breaking news) to appear within a minute. Why is updating the trie on every search a poor way to do it, and what is better?
- [ ] It is fine; tries support O(1) updates
- [x] Each count change can alter the top-10 list of every ancestor node and causes contention on hot prefixes; better to keep the periodic rebuild and merge in a small, fast-updating trending layer at query time
- [ ] Tries cannot be updated after construction, so nothing can be done
- [ ] Remove the top-10 cache so updates are cheap, and scan subtrees at query time
> Incrementing a count is cheap, but keeping cached top-k lists correct means revisiting every ancestor (as many as the query has characters) on each search, all of which contend on the same few short-prefix nodes. A separate small structure fed by a stream of recent searches (counts over the last few minutes), merged with the main suggestions when answering, gives freshness without touching the big trie. Dropping the cache makes every keystroke slow.
```

## Bloom filters {#d5-bloom-filter}

A **Bloom filter** is a compact, probabilistic set: it answers "is this item in the set?" with either **"definitely not"** or **"probably yes"**, using only a few bits per item. It can give **false positives** (saying "probably yes" for an item that was never added) but never **false negatives** (it never says "definitely not" for an item that was added). That asymmetry is exactly what is needed to avoid expensive work: if a lookup on disk, across the network or in a database is likely to find nothing, ask the Bloom filter first, and skip the expensive lookup whenever it says "definitely not".

### How it works

A Bloom filter is an array of m bits, all zero, and k independent hash functions, each mapping an item to one of the m positions.

- **Add** an item: compute its k positions and set those bits to 1.
- **Query** an item: compute its k positions. If any of those bits is 0, the item was certainly never added (adding it would have set all of them). If all are 1, the item was probably added, but those bits might all have been set by other items.

As more items are added, more bits become 1 and false positives become more likely. With n items, the probability of a false positive is approximately p ≈ (1 − e^(−kn/m))^k. For a given number of bits per item, m/n, the best number of hash functions is k = (m/n) × ln 2, and the bits needed for a target p are m = −n × ln(p) ÷ (ln 2)². That works out to about **9.6 bits per item for a 1% false-positive rate**, and each further factor-of-ten reduction costs about 4.8 more bits per item. Crucially, the size does not depend on how large the items are: a Bloom filter of 10 million 100-byte URLs takes about 12 MB at 1%, versus about 1 GB to store the URLs themselves.

### Hands-on: measured versus predicted false positives

```js title="bloom-filter.js"
// A Bloom filter: m bits, k hash functions. "No" answers are always right; "maybe"
// answers are sometimes wrong. Measure the false-positive rate against the formula.
function hash32(str, seed) {                  // FNV-1a style, with a seed mixed in
  let h = 2166136261 ^ seed;
  for (let i = 0; i < str.length; i++) { h ^= str.charCodeAt(i); h = Math.imul(h, 16777619); }
  h ^= h >>> 13; h = Math.imul(h, 0x5bd1e995); h ^= h >>> 15;
  return h >>> 0;
}
class BloomFilter {
  constructor(m, k) { this.m = m; this.k = k; this.bits = new Uint8Array(m); }
  // Double hashing: k positions from two base hashes (Kirsch-Mitzenmacher).
  positions(key) {
    const h1 = hash32(key, 1), h2 = hash32(key, 2) | 1;
    return Array.from({ length: this.k }, (_, i) => (h1 + Math.imul(i, h2) >>> 0) % this.m);
  }
  add(key) { for (const p of this.positions(key)) this.bits[p] = 1; }
  mightContain(key) { return this.positions(key).every(p => this.bits[p] === 1); }
}
const n = 10000;
const members = Array.from({ length: n }, (_, i) => `user-${i}@example.com`);
const strangers = Array.from({ length: 100000 }, (_, i) => `visitor-${i}@example.org`);

console.log('bits/item  k   measured FP   formula FP   memory');
for (const [bitsPerItem, k] of [[5, 3], [10, 3], [10, 7], [15, 10]]) {
  const m = bitsPerItem * n;
  const bf = new BloomFilter(m, k);
  members.forEach(x => bf.add(x));
  const missed = members.filter(x => !bf.mightContain(x)).length;     // must be 0
  const fp = strangers.filter(x => bf.mightContain(x)).length / strangers.length;
  const theory = Math.pow(1 - Math.exp(-k * n / m), k);
  console.log(`${String(bitsPerItem).padStart(9)} ${String(k).padStart(2)}   ` +
    `${(fp * 100).toFixed(2).padStart(9)}%   ${(theory * 100).toFixed(2).padStart(8)}%` +
    `   ${(m / 8 / 1024).toFixed(1)} KiB   (false negatives: ${missed})`);
}
// Sizing for a target: m = -n ln p / (ln 2)^2, k = (m / n) ln 2
const p = 0.01, mOpt = Math.ceil(-n * Math.log(p) / Math.LN2 ** 2);
console.log(`for p = 1%: ${(mOpt / n).toFixed(2)} bits per item, k = ${Math.round(mOpt / n * Math.LN2)}`);
```

```output
bits/item  k   measured FP   formula FP   memory
        5  3        9.28%       9.18%   6.1 KiB   (false negatives: 0)
       10  3        1.76%       1.74%   12.2 KiB   (false negatives: 0)
       10  7        0.82%       0.82%   12.2 KiB   (false negatives: 0)
       15 10        0.07%       0.07%   18.3 KiB   (false negatives: 0)
for p = 1%: 9.59 bits per item, k = 7
```

The measured false-positive rates match the formula to within sampling noise, and false negatives are zero in every configuration, as the structure guarantees. The middle rows show that the number of hash functions matters: with 10 bits per item, three hashes give 1.76% and seven give 0.82%. The sizing formula then says what 1% costs: 9.59 bits per item with 7 hash functions. The implementation uses **double hashing**, deriving all k positions from two base hashes, a standard trick that gives the same accuracy as k independent hashes at a fraction of the cost.

### Where Bloom filters earn their keep

- **Log-structured storage engines.** LSM-tree databases (Cassandra, RocksDB, HBase, ScyllaDB) store data in many immutable sorted files. A read for a key would have to check every file; each file carries a Bloom filter of its keys, so the read opens only files whose filter says "maybe". Since most files do not contain a given key, this removes most disk reads, especially for keys that do not exist at all ([[d10-kv-storage-engine]]).
- **Caches.** Some CDNs admit an object to disk cache only on its second request within a window, tracked with a Bloom filter, because many objects are requested exactly once ("one-hit wonders") and would only pollute the cache.
- **Availability checks.** "Is this username taken?" can be pre-checked against a Bloom filter of existing names: a "definitely not" answer is shown instantly, and only "maybe" answers go to the database.
- **Web crawlers.** "Have we already queued this URL?" for billions of URLs, where an occasional false positive (skipping a page) is acceptable ([[d10-crawler-dedup]]).
- **Distributed joins and recommendations.** Send a Bloom filter of one side's keys to the other machine to filter rows before shipping them; filter out articles a user has already seen.

In a search engine itself, Lucene uses Bloom-filter-like structures in some codecs to speed up lookups of IDs, and the same "skip work that will find nothing" idea appears in segment and shard pruning.

### Limits and variants

- **No deletion.** Clearing an item's bits could clear bits shared by other items, creating false negatives. A **counting Bloom filter** stores small counters instead of bits (several times the memory) to allow removal; a **cuckoo filter** supports deletion with similar space efficiency at low false-positive rates.
- **Fixed capacity.** Add more items than planned and the false-positive rate climbs steeply. Size for growth, rebuild periodically, or use a **scalable Bloom filter** that adds new, larger filters as it fills.
- **No enumeration and no values.** You cannot list the members or store data with them; it is a membership test only.
- **False positives must be harmless.** Use a Bloom filter only where a "maybe" leads to a definitive check (or an acceptable mistake), never to make a final decision on its own where a false positive causes harm.

### Related probabilistic structures

Bloom filters belong to a family of **sketches** that trade a small, bounded error for large memory savings:

- **HyperLogLog** estimates the number of *distinct* items (unique visitors, distinct search queries) with about 1% error in about 12 KB, however many items there are ([[c10-hyperloglog]]).
- **Count-min sketch** estimates how often each item occurs in a stream, overestimating but never underestimating, using a small two-dimensional array of counters; combined with a heap, it finds **heavy hitters** such as trending searches for autocomplete.
- **Top-k with a min-heap** keeps the k largest items exactly when the candidate set is small enough ([[a7-top-k]]).

```quiz
Q: A service has 50 million registered usernames and wants to answer "is this name free?" instantly while the user types, hitting the database only when necessary. A Bloom filter with a 1% false-positive rate is proposed. What does it do, and how big is it?
- [ ] It answers "free" or "taken" definitively, in about 50 MB
- [x] "Definitely free" answers need no database call; "maybe taken" answers (true or false positives) are checked in the database. It needs about 50,000,000 × 9.6 bits ≈ 60 MB
- [ ] It answers "taken" definitively and "free" with 1% error, in about 6 MB
- [ ] It cannot work, because new usernames are added continuously
> A Bloom filter never misses a member, so when it says a name is absent, the name is free: no database needed. When it says "maybe", the name is usually taken but 1% of free names also land here, so the database confirms. Size: about 9.6 bits per item at 1%, so 480 million bits ≈ 60 MB. New names can be added to the filter as they register (additions are fine); only deletions, such as freed usernames, need a counting filter or periodic rebuilds.
```

## Indexing pipeline and near-real-time refresh {#d5-search-indexing-pipeline}

The **indexing pipeline** is everything that turns changes in the source of truth (usually a relational database) into searchable documents in the search index: capturing changes, building denormalised documents, writing them to the search cluster in bulk, and handling failures and full rebuilds. **Near-real-time (NRT) refresh** is how Lucene-based engines make newly written documents searchable within about a second, without paying the cost of a durable commit for every write. Together they decide how fresh search results are, how much indexing load the cluster can take, and how safely the index can be rebuilt when its mapping or analyzers change.

### The search index is derived data

A search index is a **materialized view** of the primary database ([[d5-cdc-materialized-views]]): it is not the source of truth, it may lag, and it must be rebuildable from the source at any time. Writes go to the database; the pipeline carries them to the index.

```mermaid title="Indexing pipeline from the database to the search cluster"
flowchart LR
  App[Application] --> DB[(Primary database)]
  DB -->|"CDC or outbox"| K[(Change topic, keyed by product id)]
  K --> I[Indexer workers]
  I -->|"load related data"| DB2[(Read replica or cache)]
  I -->|"bulk index / delete"| ES[(Search cluster, alias: products)]
  I -.->|"failures"| DLQ[(Dead-letter topic)]
  S[Search API] --> ES
```

What to notice: the application never writes to the search cluster directly (no dual writes); the indexer builds a complete, denormalised document for each changed product, possibly reading related tables; and failed documents go to a dead-letter topic rather than blocking the stream.

The pipeline's stages and their concerns:

1. **Capture**: change data capture from the database log, or an outbox of explicit events, keyed by document ID so changes to one document stay in order.
2. **Build documents**: search documents are **denormalised**; a product document includes its brand name, category path, price, stock, rating and review count, gathered from several tables. A change to a brand's name means re-indexing every product of that brand, which the pipeline must handle (by emitting changes for affected products, or by periodic reconciliation).
3. **Write in bulk**: send documents in batches (the `_bulk` API in Elasticsearch and OpenSearch), a few megabytes per request, because one request per document wastes network round trips and indexing overhead.
4. **Make writes safe to repeat**: use the source's version (an LSN or `updated_at` sequence) as an **external version**, so an older change arriving late is rejected and redeliveries are harmless; deletes become delete requests, and the version check prevents an old update from resurrecting a deleted document.
5. **Handle failures**: retry transient errors with backoff; send malformed documents (mapping conflicts) to a dead-letter topic with the error; alert on indexing lag.

### How NRT refresh works inside a shard

Inside each shard, Lucene stores the index as a set of immutable **segments**, each a small, complete inverted index. Immutability makes segments fast to search and cache, but it means new documents cannot be inserted into an existing segment. Instead:

1. A new document is written to an **in-memory buffer**, and the operation is appended to a **transaction log** (translog) on disk so it survives a crash.
2. Every **refresh interval** (1 second by default in Elasticsearch and OpenSearch), the buffer is written out as a new segment and opened for search. Only now is the document visible to queries. This does not fsync the segment to disk; it is cheap.
3. Periodically, a **flush** performs a Lucene commit (fsyncs the segments) and trims the translog.
4. In the background, **merges** combine small segments into larger ones, physically removing deleted documents. An update is a delete of the old version plus an add of the new one, and deleted documents are only marked until their segment is merged.

```js title="nrt-refresh.js"
// Near-real-time indexing, Lucene-style. New documents go to an in-memory buffer
// (and a transaction log for durability). A refresh turns the buffer into a new
// immutable segment that searches can see. Small segments are merged in the background.
const REFRESH_MS = 1000, MERGE_AT = 4;
let buffer = [], segments = [], translog = 0, merges = 0;
const visible = () => segments.reduce((s, seg) => s + seg.docs, 0);
const report = t => console.log(`t=${String(t).padStart(4)} ms  buffer ${String(buffer.length)
  .padStart(2)} | searchable ${String(visible()).padStart(3)} | segments ` +
  `[${segments.map(s => s.docs).join(',')}] | translog ${translog}`);

for (let t = 0; t <= 6000; t += 100) {
  if (t < 4500) { buffer.push(`doc-${t}`); translog++; }   // 10 docs per second, then quiet
  if (t > 0 && t % REFRESH_MS === 0 && buffer.length) {
    segments.push({ docs: buffer.length });                // refresh: new searchable segment
    buffer = [];
    if (segments.length >= MERGE_AT) {                     // merge small segments into one
      segments = [{ docs: visible() }]; merges++;
    }
  }
  if (t === 5000) translog = 0;                            // flush: commit segments, trim log
  if ([300, 1000, 1500, 3000, 4000, 4600, 5000, 6000].includes(t)) report(t);
}
console.log(`merges: ${merges}`);
```

```output
t= 300 ms  buffer  4 | searchable   0 | segments [] | translog 4
t=1000 ms  buffer  0 | searchable  11 | segments [11] | translog 11
t=1500 ms  buffer  5 | searchable  11 | segments [11] | translog 16
t=3000 ms  buffer  0 | searchable  31 | segments [11,10,10] | translog 31
t=4000 ms  buffer  0 | searchable  41 | segments [41] | translog 41
t=4600 ms  buffer  4 | searchable  41 | segments [41] | translog 45
t=5000 ms  buffer  0 | searchable  45 | segments [41,4] | translog 0
t=6000 ms  buffer  0 | searchable  45 | segments [41,4] | translog 0
merges: 1
```

At t = 300 ms four documents are in the buffer but none is searchable. At t = 1,000 ms the refresh creates a segment of 11 and they all become visible. Between refreshes, new documents wait in the buffer (t = 1,500). Each refresh adds a small segment, and once four accumulate they are merged into one (t = 4,000) so searches do not have to consult many tiny segments. The translog keeps growing until the flush at t = 5,000 commits the segments and trims it. (Real merge policies are more selective, merging segments of similar size in tiers, but the shape is the same.)

The refresh interval is a trade-off between freshness and indexing cost. Each refresh creates a segment, and more segments mean more merging and slower searches. For a heavy bulk load, set the refresh interval to 30 seconds or disable it (`-1`) during the load, and restore it afterwards. For a user who just edited a listing and expects to see the change in search, write with `refresh=wait_for`, which returns only after the next refresh has made the change visible, instead of forcing an immediate refresh on every write. Note also that since Elasticsearch 7.0, when the refresh interval has not been set explicitly, a shard that has not received a search for 30 seconds skips its scheduled refreshes until it is searched again (the first search then triggers a refresh and waits for it), which saves work on idle indexes but surprises people measuring freshness.

### Durability settings

By default the translog is fsynced on every indexing request before the request is acknowledged, so an acknowledged document survives a node crash (and replicas hold copies, see [[d5-search-sharding]]). Setting translog durability to asynchronous trades a few seconds of possible loss for indexing throughput. Because the index is derived data that can be replayed from the change topic, some teams accept that trade.

### Rebuilding without downtime: aliases

Changing an analyzer, a field type or the number of primary shards requires building a new index; existing documents cannot be re-analyzed in place. The standard technique uses an **alias**, a name that points to an index:

1. Readers and writers use the alias `products`, which points to `products_v1`.
2. Create `products_v2` with the new mapping and a relaxed refresh interval.
3. Backfill it: bulk-load from a database snapshot, a compacted topic, or the reindex API. Meanwhile, the live pipeline writes new changes to both indexes, or records the change-stream offset at which the backfill started and replays from it afterwards.
4. When v2 has caught up, check it (document counts, sample queries, relevance metrics), restore its refresh interval and replicas, and atomically switch the alias to `products_v2`.
5. Keep v1 for a while to allow rollback, then delete it.

This is the same build-alongside-and-switch idea as the Kappa architecture's reprocessing ([[d5-lambda-kappa]]).

### Worked estimate: can the pipeline keep up?

Assumptions: 50 million products; 500 changes per second normally, 5,000 per second during a nightly price update; each search document is 4 KB; one indexer worker can build and send 2,000 documents per second; the search cluster can absorb about 20,000 documents per second of bulk indexing with the current hardware (measure this; it depends heavily on mappings and replicas).

- **Normal load**: 500 per second needs one worker; run three for redundancy.
- **Price update**: 5,000 per second needs 3 workers' worth of throughput and uses a quarter of the cluster's indexing capacity, leaving room for searches. Indexing bandwidth: 5,000 × 4 KB = 20 MB per second to primaries, and the same again for each replica.
- **Full rebuild**: 50 million documents at 20,000 per second = 2,500 s, about 42 minutes, if the source can be read that fast and the new index is built with replicas off and refresh disabled; then adding one replica copies about 200 GB (50 million × 4 KB), which takes several more minutes depending on network and disk.

```quiz
Q: Users edit a listing and immediately search for it, but often do not see their change for about a second. The team proposes setting refresh_interval to 0 or forcing a refresh after every write. What is the better approach?
- [ ] Force a refresh after every write; it has no cost
- [x] Keep the default interval and, for this edit path only, index with refresh=wait_for (or show the edited listing from the database on the confirmation page)
- [ ] Disable the translog so writes are visible immediately
- [ ] Add more replicas so the change is visible sooner
> Forcing a refresh on every write creates a tiny segment per write, multiplying merge work and slowing indexing and search for everyone. `wait_for` makes the editing request wait until the next scheduled refresh, so that user sees their change without creating extra segments; alternatively, show the user's own change from the source of truth (read-your-writes). The translog is about durability, not visibility, and replicas do not change when a refresh happens.
```

## Search sharding and replication {#d5-search-sharding}

**Search sharding** splits one logical index into several **shards**, each a complete, independent index (in Elasticsearch and OpenSearch, each shard is a Lucene index) holding a subset of the documents, so the index can be larger than one machine and the work of indexing and searching is spread across machines. **Replication** keeps copies of each shard (**replica shards**) on other machines, so the cluster keeps serving when a node fails and so more copies can answer searches in parallel. The defining property of search sharding is that a query normally cannot know which shard holds the best matches, so it must ask **every shard** and merge their answers, which makes latency and the number of shards tightly linked.

### Partition by document, not by term

There are two ways to split an inverted index across machines:

- **Document-partitioned (local) index**: each shard holds all the terms for its own subset of documents. Writes touch one shard (the one owning the document). Every query goes to all shards (**scatter-gather**). This is what Elasticsearch, OpenSearch and Solr do.
- **Term-partitioned (global) index**: each shard holds the complete posting lists for a subset of terms ("a" to "f" on shard 1). A query touches only the shards owning its terms, but a single document's write touches many shards (one per distinct term), and multi-term queries must ship posting lists between machines to intersect them. This appears in some web-scale engines and in global secondary indexes of databases ([[d5-secondary-indexes]]).

Document partitioning wins for most systems because writes stay local, shards are independent, and failures affect a subset of documents rather than a subset of words.

### Routing and the query lifecycle

A document goes to the shard chosen by hashing its **routing** value (the document ID by default) modulo the number of primary shards. Because that modulo depends on the primary count, **the number of primary shards cannot be changed later in place**: Elasticsearch offers split and shrink operations by fixed factors, but in general changing it means building a new index and switching an alias ([[d5-search-indexing-pipeline]]). Plan the primary count from expected growth.

A search runs in two phases, often called **query then fetch**:

```mermaid title="Scatter-gather search across three shards"
sequenceDiagram
  participant C as Client
  participant N as Coordinating node
  participant S1 as Shard 1 (copy)
  participant S2 as Shard 2 (copy)
  participant S3 as Shard 3 (copy)
  C->>N: search "wireless keyboard", top 10
  par query phase
    N->>S1: query, return top 10 ids + scores
    N->>S2: query, return top 10 ids + scores
    N->>S3: query, return top 10 ids + scores
  end
  S1-->>N: 10 ids, scores
  S2-->>N: 10 ids, scores
  S3-->>N: 10 ids, scores
  N->>N: merge 30 candidates, keep global top 10
  N->>S1: fetch documents for the winners it holds
  N->>S3: fetch documents for the winners it holds
  N-->>C: 10 results
```

What to notice: each shard returns its own top 10, because any of them might be in the global top 10; the coordinator merges and only then fetches the full documents, from just the shards that hold winners. For each shard, the coordinator picks one copy (primary or replica), so replicas multiply the query capacity.

This has two consequences worth knowing. **Deep pagination is expensive**: page 1,000 of 10 results asks every shard for its top 10,010, so engines cap `from + size` (10,000 by default in Elasticsearch) and offer cursor-style paging (`search_after` with a point-in-time) instead ([[d6-pagination]]). And **scores are computed with shard-local statistics**: IDF on each shard uses that shard's document counts, so with few documents per shard or uneven distributions, the same document can score differently depending on its shard. With many documents per shard, the differences are negligible; for small indexes, a mode that gathers global statistics first (`dfs_query_then_fetch`) fixes it at the cost of an extra round trip.

### Hands-on: why more shards hurt tail latency

Every query waits for its **slowest** shard. If one shard copy is occasionally slow (a garbage-collection pause, a cold cache, a busy disk), then the more shards a query touches, the more likely it is that at least one of them is slow.

```js title="scatter-gather-tail.js"
// Scatter-gather: a query goes to every shard and waits for the slowest one.
// Each shard usually answers in 8-15 ms but 1% of the time takes 150-250 ms
// (a garbage-collection pause, a cold cache, a busy disk).
function mulberry32(a) {
  return () => { a |= 0; a = (a + 0x6d2b79f5) | 0; let t = Math.imul(a ^ (a >>> 15), 1 | a);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t; return ((t ^ (t >>> 14)) >>> 0) / 4294967296; };
}
const rand = mulberry32(42);
const shardLatency = () => (rand() < 0.01 ? 150 + rand() * 100 : 8 + rand() * 7);
const pct = (xs, q) => [...xs].sort((a, b) => a - b)[Math.floor(q * (xs.length - 1))];

function simulate(shards, hedgeAfter = Infinity) {
  const totals = [];
  for (let q = 0; q < 20000; q++) {
    let slowest = 0;
    for (let s = 0; s < shards; s++) {
      let t = shardLatency();
      // Hedged request: if a shard is slow, ask its replica too and take the first answer.
      if (t > hedgeAfter) t = Math.min(t, hedgeAfter + shardLatency());
      slowest = Math.max(slowest, t);
    }
    totals.push(slowest + 2);              // + 2 ms to merge the shards' top results
  }
  const label = `${shards} shard${shards > 1 ? 's' : ''}${hedgeAfter < Infinity ? ', hedge at 20 ms' : ''}`;
  console.log(`${label.padEnd(26)} p50 ${pct(totals, 0.5).toFixed(0).padStart(3)} ms | ` +
    `p99 ${pct(totals, 0.99).toFixed(0).padStart(3)} ms | ` +
    `slow queries ${(totals.filter(t => t > 100).length / totals.length * 100).toFixed(1).padStart(4)}%`);
}
for (const n of [1, 10, 50]) simulate(n);
simulate(50, 20);
```

```output
1 shard                    p50  14 ms | p99  17 ms | slow queries  1.0%
10 shards                  p50  17 ms | p99 241 ms | slow queries  9.6%
50 shards                  p50  17 ms | p99 250 ms | slow queries 39.6%
50 shards, hedge at 20 ms  p50  17 ms | p99  37 ms | slow queries  0.5%
```

Each shard is slow only 1% of the time, so with one shard 1% of queries are slow. With 10 shards, the chance that at least one is slow is 1 − 0.99¹⁰ ≈ 9.6%, and with 50 shards it is 1 − 0.99⁵⁰ ≈ 39.5%: the median barely moves but the 99th percentile jumps from 17 ms to 250 ms. This is the **tail at scale** effect. The last line shows one remedy: a **hedged request**, which asks a replica as well when a shard has not answered within 20 ms and takes whichever answer comes first; the cost is roughly 1% extra shard requests, and the slow share drops to 0.5%. Other remedies are to use **fewer, larger shards**, to **route** queries to a subset of shards when possible, and to remove the causes of slowness (heap sizing, warm caches).

### Choosing shard count and size

Shard sizing guidance for Elasticsearch has settled on shards of roughly **10 to 50 GB**, with no more than about 200 million documents per shard (check the current documentation; guidance changes with versions). The reasoning:

- **Too few, too large shards**: recovery after a node failure copies a whole shard over the network, so a 300 GB shard takes a long time to re-replicate; a single shard's search runs mostly on one thread, so very large shards make individual queries slow; and one hot shard cannot be split across machines.
- **Too many, too small shards** (**oversharding**): every shard has fixed memory and file-handle overhead and its own segments to merge; every query fans out to more shards (more tail latency, as above); and cluster metadata grows. A cluster of thousands of 100 MB shards is a common and painful mistake, especially with one index per day per customer.

Since Elasticsearch 7.0 a new index defaults to **one primary shard and one replica**; earlier versions defaulted to five primaries, which encouraged oversharding small indexes.

### Custom routing for multi-tenant search

If every query is scoped to one tenant (a store, a workspace, a customer), route documents by tenant ID instead of document ID. All of a tenant's documents land on one shard, so a tenant's query touches **one shard instead of all of them**, which removes most of the scatter-gather cost. The risk is skew: one very large tenant makes one huge, hot shard. Remedies include routing large tenants to dedicated indexes, or routing to a small group of shards per tenant (Elasticsearch's routing partition size). The general principle is the same as database partitioning: choose a key that matches the queries and spreads the load ([[d4-shard-key-selection]]).

### Replication in search clusters

Each primary shard has zero or more **replica shards** on other nodes. They serve two purposes:

- **Availability and durability**: if a node holding a primary fails, a replica is promoted to primary, and new replicas are rebuilt elsewhere. With one replica, the cluster survives the loss of any single node without losing data.
- **Read throughput**: searches can be served by any copy, so adding replicas adds query capacity, up to the point where each node's CPU or memory is the bottleneck.

Indexing in Elasticsearch uses **document replication**: a write goes to the primary shard, which indexes it and forwards the operation to its in-sync replicas, each of which indexes it again; the write is acknowledged once the in-sync copies have it. Every copy therefore pays the indexing CPU cost. OpenSearch also offers **segment replication**, in which only the primary indexes and replicas copy its finished segments, trading some replica freshness for less CPU. Either way, replicas are refreshed independently, so two consecutive searches served by different copies can briefly see slightly different results; routing a user's searches to the same copies (a `preference` value such as the session ID) keeps their results stable while paging.

Cluster health is summarised by colour: **green** (all primaries and replicas assigned), **yellow** (all primaries assigned, some replicas not, so data is complete but with less redundancy; normal for a one-node cluster), and **red** (at least one primary unassigned: some data is unavailable).

### Tiers and time-based indexes

For logs and other time-series data, indexes are usually created per day or per size (**rollover**), with recent indexes on fast "hot" nodes and older ones moved to cheaper "warm" and "cold" tiers, and deleted after the retention period by a lifecycle policy. Queries on "the last 15 minutes" then touch only the newest index.

```quiz
Q: A logging cluster creates one index per day per microservice, each with 5 primary shards and 1 replica. There are 200 services and 30 days of retention. Searches are slow and the cluster's master nodes are struggling. What is the main problem and a fix?
- [ ] Too few replicas; raise to 2
- [x] Oversharding: 200 × 30 × 5 × 2 = 60,000 mostly tiny shards; use fewer indexes (shared indexes with a service field, or rollover by size) with one or a few primaries each
- [ ] Shards are too large; split each into 20
- [ ] The refresh interval is too long
> Sixty thousand shards means huge per-shard overhead in memory, file handles and cluster state, and every search across many days touches thousands of shards, each adding tail latency. Most daily indexes for small services are far below 10 GB. Putting all services in shared indexes (filtering by a `service` keyword field) and rolling over by size, so each shard is in the 10 to 50 GB range, cuts the shard count by orders of magnitude. More replicas or smaller shards make it worse.
```

## Putting it together: product search for an online store

Design search for a marketplace with 60 million products. Requirements: keyword search with typo tolerance, filters (category, brand, price, rating, in stock) with facet counts, sorting by relevance, price or newest; results within 200 ms at the 99th percentile; changes visible in search within 5 seconds; autocomplete; zero-downtime mapping changes; survive the loss of a node or an availability zone.

### Estimates

Assumptions: 30 million daily active users, 8 searches each per day; a peak factor of 3; each product document is 3 KB of source, and the index (inverted index, doc values and stored source) is about 1.5 times the source size; one shard copy can serve about 250 searches per second of this kind of query at acceptable latency (an assumption to load-test); 1,000 product changes per second at peak.

1. **Search rate**: 30,000,000 × 8 = 240 million per day ≈ 2,800 per second average, about 8,300 per second at peak.
2. **Index size**: 60,000,000 × 3 KB = 180 GB of source; × 1.5 ≈ 270 GB per full copy of the index.
3. **Primary shards**: aiming for about 30 GB per shard gives 270 ÷ 30 = 9; choose 10 (about 27 GB each), with room to grow to roughly 50 GB per shard before resharding.
4. **Copies needed for query load**: every search hits all 10 shards, so peak shard-level load is 8,300 × 10 = 83,000 shard-searches per second. At 250 per copy, that needs 332 shard copies, about 33 copies of each shard. That is a lot, and it is a signal to reduce per-query fan-out: route category-scoped searches, cache popular queries, or cut the cost per shard-search.
5. **Cache effect**: if a result cache in front of search absorbs 40% of queries (popular searches and facet-only page loads repeat a lot; an assumption), peak drops to about 5,000 per second, 50,000 shard-searches, 200 copies, 20 copies of each shard. With 16 shard copies per data node (each node holding about 430 GB), that is about 13 data nodes; with headroom and three availability zones, 15 data nodes, plus 3 dedicated master nodes.
6. **Indexing**: 1,000 changes per second × 3 KB × 20 copies is the honest cost of that many replicas: every change is indexed by every copy under document replication. That is 20,000 document indexing operations per second across the cluster, manageable, but it shows why read-heavy clusters consider segment replication or separate read-only replicas.

### Architecture

```mermaid title="Marketplace search: one pipeline in, one search API out"
flowchart LR
  DB[(Products DB)] -->|CDC| K[(Change topic)]
  K --> IX[Indexer] --> ES[(Search cluster, alias products)]
  Logs[(Search logs)] --> AG[Hourly aggregation] --> AC[(Autocomplete store)]
  U[Users] --> API[Search API]
  API --> RC[(Result cache)]
  API --> ES
  API --> AC
  API --> RR[Reranking service]
```

What to notice: writes reach the cluster only through the CDC pipeline; reads go through a search API that owns caching, query building, reranking and fallbacks; autocomplete is a separate store built offline from logs.

Key decisions: `title` and `description` are text fields with an English analyzer and a synonyms list, and `title` has an edge-n-gram sub-field for search-as-you-type; brand, category, colour and size are keyword fields; price and rating are numeric with doc values for range filters and sorting. Filters go in filter clauses so they are cached. The first stage retrieves with BM25 plus field boosts and a popularity factor; a learning-to-rank model reranks the top 200. Shards have two replicas spread across three zones (allocation awareness), so losing a zone keeps one copy of every shard. Deep pagination uses `search_after`. The indexer uses the source LSN as an external version. Mapping changes follow the alias procedure.

## Failure walkthroughs

### A data node dies

1. The master notices the node has left (missed fault-detection pings).
2. For every primary shard on that node, an in-sync replica elsewhere is promoted to primary. Indexing continues after a short pause. The cluster turns yellow because some replicas are missing.
3. Searches route to the remaining copies; capacity is reduced by the lost node's share, so latency may rise at peak.
4. After a short delay (to avoid unnecessary copying if the node returns quickly), the cluster rebuilds the missing replicas on other nodes by copying shard data over the network. With 27 GB shards this takes minutes per shard; once complete, the cluster is green again.

If the node held the only copy of a shard (no replicas), that shard's documents are unavailable (red) until the node returns or the index is rebuilt from the source, which is one reason the index must always be rebuildable.

### The indexing pipeline falls behind

1. A slow consumer or a burst of changes increases the change-topic lag; search results become stale (prices out of date), but search stays available.
2. The lag alarm fires at the freshness target (5 seconds).
3. Operators scale indexer workers (up to the topic's partition count) and check whether the cluster is rejecting bulk requests (thread-pool rejections mean the cluster, not the indexer, is the bottleneck).
4. If stale data is dangerous for some fields (a recalled product that must disappear), the search API can apply a small "overrides" filter from the database for those cases while the pipeline catches up.

### A query of death

A user, or a bug, sends a query with a leading wildcard over a huge field, or an aggregation over millions of unique values. It consumes memory and CPU on every shard; other queries slow down; a node may run out of heap. Defences: validate and limit queries in the search API (no leading wildcards, caps on aggregation size and result windows), use the engine's circuit breakers and timeouts, and isolate heavy analytics on a separate cluster from customer-facing search.

### The search cluster is down

The search API should **degrade**, not fail completely: serve cached results for popular queries, fall back to a simple database query for exact lookups (by SKU or ID), or show category browsing pages built from cached data, with a message that search is temporarily limited. Because the index is derived, recovery is a rebuild from the database or the change topic if snapshots are lost; regular snapshots to object storage make that much faster.

## In real systems

- **Elasticsearch** and **OpenSearch** (an open-source fork maintained under the Linux Foundation) are the most widely used search engines, built on **Apache Lucene**: inverted indexes, BM25, analyzers, aggregations, near-real-time refresh, shards and replicas, aliases, snapshots, and vector search. **Apache Solr** is the other long-standing Lucene-based engine.
- **Managed search services** such as Algolia, and engines such as Typesense and Meilisearch, focus on fast typo-tolerant search for product catalogues and sites, trading flexibility for simplicity.
- **Vespa** combines lexical and vector retrieval with multi-stage ranking and is used for large recommendation and search workloads.
- **PostgreSQL full-text search** (`tsvector`, `tsquery`, GIN indexes) is often enough for small and medium datasets and avoids a second system ([[c7-full-text-search]]).
- **Log search** (the ELK or OpenSearch stacks) uses the same engines with time-based indexes and lifecycle tiers.
- **Bloom filters** live inside Cassandra, RocksDB, HBase and many caches; **HyperLogLog** and other sketches are built into Redis ([[c10-hyperloglog]]).

Related case studies: [[d10-autocomplete]], [[d10-commerce-catalog-search]], and frontend search architecture in [[b6-search-architecture]].

## Trade-offs and alternatives

| Option | Latency | Consistency with source | Cost | Complexity | Failure behaviour | Choose this when... |
|---|---|---|---|---|---|---|
| **SQL `LIKE` or `ILIKE`** | Fine for thousands of rows, scans at scale | Exact (same database) | None extra | Lowest | Shares fate with the database | Tiny datasets or admin tools |
| **Database full-text search (PostgreSQL GIN)** | Good up to millions of rows | Transactional | Low | Low | Shares fate with the database | Moderate data, simple ranking, no second system wanted |
| **Search engine (Elasticsearch, OpenSearch, Solr)** | Tens of ms at large scale | Eventual (about 1 s plus pipeline lag) | Moderate to high (memory, nodes) | High: pipeline, mappings, cluster ops | Degrades to stale results; rebuildable | Full-text relevance, facets, typo tolerance, large corpora |
| **Managed search service (Algolia and similar)** | Very low | Eventual | Per-record and per-search pricing | Low to operate | Vendor-managed | Product or site search without a search team |
| **Vector database or ANN index** | Tens of ms | Eventual | Memory-heavy | Moderate | Rebuildable | Semantic similarity; usually combined with lexical search |
| **Trie or prefix table in memory** | Sub-millisecond | Rebuilt periodically | Low | Low to moderate | Serve the previous build | Autocomplete on a fixed vocabulary of popular queries |
| **Bloom filter in front of a store** | Nanoseconds to microseconds | Never misses a member; a few false positives | Bits per key | Low | Rebuild from the source | Skipping lookups that usually find nothing |

## Common mistakes

**Treating the search engine as the database.** Writing only to the search index, or reading back from it as the truth, loses data on mapping errors and gives no transactional guarantees. Keep the database as the source of truth and the index as a rebuildable view.

**Dual writes from the application.** Writing to the database and then to the index drifts on crashes and races. Use CDC or an outbox, with versioned writes.

**Wrong field types.** Analyzed text for brand or status breaks filters and facets; keyword for descriptions makes them unsearchable. Decide per field, and disable dynamic mapping for fields with unpredictable keys (it causes **mapping explosion**, thousands of fields).

**Mismatched analyzers.** Indexing with stemming and querying without it (or with a different synonyms list) makes good documents unfindable.

**Putting filters in the scoring part of the query.** It slows queries, cannot be cached and distorts ranking.

**Oversharding, or one shard for a huge index.** Size shards in the tens of gigabytes; remember the primary count is fixed per index.

**Deep pagination with `from` and `size`.** It asks every shard for `from + size` results. Use `search_after` with a point-in-time.

**Refreshing on every write.** It creates tiny segments and slows the cluster. Use the default interval, `wait_for` where a user must see their own change, and longer intervals for bulk loads.

**Using a Bloom filter where a false positive causes harm, or deleting from one.** A Bloom filter's "yes" must always be confirmed or harmless, and plain Bloom filters do not support removal.

**No relevance measurement.** Changing boosts based on a handful of manual searches regresses other queries. Keep a judged query set and run A/B tests.

## Interview perspective

Search appears as its own design question ("design product search", "design autocomplete", "design Twitter search") and as a component of others (search inside a chat app, a document store, a marketplace).

> [!INTERVIEW] What a strong answer sounds like
> "Products stay in PostgreSQL; search is a derived index fed by CDC through Kafka, with the source LSN as the document version so redeliveries can't regress it. The index has text fields with an English analyzer and synonyms, keyword fields for facets, and an edge-n-gram sub-field for search-as-you-type. With 60 million products at about 270 GB, I'd use 10 primary shards of about 27 GB and enough replicas for 8,000 searches a second at peak, spread across three zones. Retrieval is BM25 with title boosts and filters in filter context; the top 200 are reranked by a learning-to-rank model using sales and rating features, and we track NDCG offline and conversion online. Mapping changes go through a new index and an alias swap. Autocomplete is separate: hourly aggregated query counts in a prefix-to-top-10 store, cached at the CDN."

Questions you should expect, and what a strong answer covers:

- **"How does full-text search work?"** Analyzer, inverted index, posting lists, intersection, scoring.
- **"Why not use the database?"** `LIKE` scans, no relevance, no stemming or typo tolerance; database full-text search as a valid middle ground for smaller scale.
- **"How do you keep the index in sync?"** CDC or outbox, versioned upserts and deletes, lag monitoring, rebuild by alias swap.
- **"How do you rank results?"** BM25 (TF saturation, IDF, length normalisation), field boosts, business signals, multi-stage ranking, learning to rank, evaluation metrics.
- **"Design autocomplete."** Trie or prefix table with cached top-k, offline aggregation from logs, sharding by prefix, CDN and browser caching, debouncing, trending layer.
- **"How do you scale search?"** Document-partitioned shards, scatter-gather, replicas for throughput, shard sizing, routing, tail latency.
- **"What is a Bloom filter and where would you use it?"** No false negatives, false-positive formula, sizing in bits per item, LSM trees and caches.

Follow-ups interviewers push on: "How would you support typos?", "How do you paginate to page 500?", "What happens when you need to change the analyzer?", "How fresh are results, and how would a user see their own edit immediately?", "How do you handle a tenant with 100 times more documents than the rest?", "How big is the Bloom filter for a billion keys at 0.1%?" (about 14.4 bits per key, so roughly 1.8 GB), and "How would you add semantic search?".

Mistakes that cost candidates: making the search engine the system of record; dual writes; one giant shard or thousands of tiny ones; forgetting that every query fans out to every shard; describing autocomplete as a database `LIKE 'prefix%'` query on each keystroke; claiming a Bloom filter can say an item is definitely present; and talking about ranking without any way to measure it.

## Practice

### Easy: index and query by hand

Three documents: (1) "Fast trains in Europe", (2) "European night trains", (3) "Fast cars and fast bikes". The analyzer lowercases, removes "in" and "and", and stems "European" to "europe" and plurals to singular. Write the inverted index with term frequencies, then answer the AND query "fast train" and say which document BM25 would rank first.

> [!HINT] Hint
> Analyze each document first. For the AND query, intersect the posting lists of `fast` and `train`.

> [!HINT] Solution
> Terms: (1) fast, train, europe; (2) europe, night, train; (3) fast, car, fast, bike. Index: `fast` → [(1,1), (3,2)]; `train` → [(1,1), (2,1)]; `europe` → [(1,1), (2,1)]; `night` → [(2,1)]; `car` → [(3,1)]; `bike` → [(3,1)]. "fast train" → `fast` ∩ `train` = [1]. Only document 1 matches both terms, so it is the only result of the AND query and ranks first. Document 3 has "fast" twice but no "train"; it would appear only in an OR query, where BM25 would still rank document 1 first because it matches both terms, and repeated "fast" saturates.

### Medium: size a Bloom filter for an LSM store

A key-value store keeps data in sorted files on disk; at any time there are about 40 files, and a read for a missing key must otherwise check all 40. The store holds 2 billion keys spread across the files, and 70% of reads are for keys that do not exist. (1) Size Bloom filters for a 1% false-positive rate: total memory and hash functions. (2) How many file reads does an average missing-key lookup do with and without the filters? (3) Would 0.1% be worth it?

> [!HINT] Hint
> Bits per key depends only on the false-positive rate. A missing key reads a file only when that file's filter gives a false positive.

> [!HINT] Solution
> (1) 9.6 bits per key × 2 billion ≈ 19.2 billion bits ≈ 2.4 GB of filters, with 7 hash functions. (2) Without filters, a missing key checks all 40 files (each check at least an index lookup, often a disk read). With filters, each file is read only on a false positive: 40 × 0.01 = 0.4 file reads on average. (3) At 0.1%, filters need about 14.4 bits per key, 3.6 GB (1.2 GB more), and missing-key reads drop to 0.04 files. With 70% of reads missing, that removes about 0.36 × 0.7 ≈ 0.25 disk reads per read on average, which is worth it if the store is disk-bound and the extra 1.2 GB of memory is available; otherwise 1% captures most of the benefit. Real engines let you tune this per table for that reason.

### Hard: search for a multi-tenant document platform

A SaaS document platform has 20,000 customer workspaces and 2 billion documents in total. Workspace sizes are very uneven: the largest has 150 million documents, most have under 50,000. Every search is scoped to one workspace, must enforce document-level permissions, and must reflect edits within 2 seconds. Peak load is 6,000 searches per second. Design the index layout, routing, permission filtering, indexing pipeline and capacity plan, and explain how you would handle the largest tenant.

> [!HINT] Hint
> Searches never cross workspaces, so routing by workspace lets each query touch one shard. Then deal with the skew. For permissions, think about what can be indexed with each document.

> [!HINT] Solution
> **Layout and routing**: a shared index for small and medium workspaces, routed by workspace ID, so each search touches one shard instead of all of them; every query also includes a `workspace_id` filter, which is essential for isolation because a shard holds many workspaces. Assuming documents average 5 KB indexed, the shared indexes hold roughly 1.85 billion documents and about 9 TB; at about 40 GB per shard that is about 230 primary shards, split across several indexes (for example 8 indexes of 30 primaries) to keep each manageable. Large workspaces (above, say, 20 million documents) get **dedicated indexes**; the 150-million-document tenant gets its own index with about 20 primaries (750 GB ÷ 40 GB), and its searches fan out across only those 20.
>
> **Permissions**: index each document with the IDs of the groups and users allowed to read it (an access-control list field). The search API expands the user's group memberships and adds a filter `acl IN (user, groups)`, cached per user. Permission changes on a folder must re-index affected documents, which the pipeline handles as a fan-out job; for very large permission changes, an additional post-filter against the permission service for the top results guards against brief staleness ([[e11-access-controlled-retrieval]]).
>
> **Pipeline**: CDC from the document store and the permission tables into a change topic keyed by document ID; indexers build documents with content and ACLs, write in bulk with the source version as external version, and send failures to a dead-letter topic. Edits visible within 2 seconds: the default 1-second refresh plus a pipeline lag target under 1 second, and `wait_for` on the editor's own save if they must see it immediately.
>
> **Capacity**: 6,000 searches per second, each touching one shard (or about 20 for the big tenant). Assuming 300 shard-searches per second per shard copy and that the big tenant is 10% of traffic: 5,400 single-shard searches plus 600 × 20 = 12,000 shard-searches, about 17,400 per second in total, needs about 58 busy shard copies; one replica per shard (for availability, across zones) already provides roughly 500 copies, so CPU is unlikely to be the limit, while storage and memory for about 20 TB of index copies (10 TB per copy) are. Plan data nodes by storage and heap (for example 50 nodes holding about 400 GB each, leaving headroom), keeping the big tenant's index on its own nodes so its load cannot hurt small tenants. **Growth**: when a shared-index workspace grows past the threshold, move it to its own index by reindexing in the background and switching that tenant's routing in the search API.

## Quick revision {#quick-revision}

- Search index = derived, rebuildable view of the source of truth; eventually consistent with it.
- Analyzer: character filters → tokenizer → token filters (lowercase, stop words, stemming, synonyms). Analyze queries the same way. Text fields for matching; keyword fields for filters, facets and sorting.
- Inverted index: term dictionary → posting lists (sorted doc IDs, frequencies, positions), delta-compressed. AND = intersect sorted lists; phrases need positions. Doc values for sorting and aggregations.
- Fuzzy matching by edit distance; n-grams and edge n-grams for partial and prefix matches.
- BM25: IDF (rare terms count more) × saturating TF (k1 = 1.2) with length normalisation (b = 0.75), summed over query terms. Add field boosts, business signals; filters do not score and are cached.
- Multi-stage ranking: high-recall retrieval (lexical, vector, hybrid) → ranker (learning to rank) → reranker → business rules. Measure precision@k, recall@k, MRR, NDCG; confirm online with A/B tests.
- Trie: prefix lookup in O(prefix length); cache top-k per node; rebuild offline from aggregated logs; shard by prefix; cache short prefixes at CDN and browser; debounce. Alternatives: sorted array, FST, edge n-grams, prefix table in a key-value store.
- Bloom filter: m bits, k hashes; no false negatives; p ≈ (1 − e^(−kn/m))^k; k = (m/n) ln 2; about 9.6 bits per item for 1%, +4.8 per extra factor of ten. No deletes (counting Bloom or cuckoo filters), fixed capacity. Uses: LSM trees, caches, crawlers, pre-checks. Related: HyperLogLog (distinct counts), count-min sketch (frequencies, heavy hitters).
- Pipeline: CDC or outbox → denormalised documents → bulk writes with external versions → DLQ. NRT: buffer + translog → refresh (1 s default) creates a searchable segment → flush commits → merges remove deletes. `wait_for` for read-your-writes. Reindex into a new index and swap the alias.
- Sharding: document-partitioned; route by hash of ID (or tenant) modulo primary count, which is fixed per index; query then fetch; every query waits for the slowest shard (1 − 0.99ⁿ slow); hedging, fewer shards, routing. Shards of about 10 to 50 GB. Replicas give availability and read throughput; green, yellow, red. Deep paging with `search_after`.

## Key takeaways {#key-takeaways}

- Search is a read-optimised, derived copy of your data: keep the database as the truth, feed the index from its change stream, and make the index rebuildable.
- The inverted index turns "find documents containing words" into lookups and list intersections; analyzers decide what counts as the same word, and must match at index and query time.
- Ranking is layered: BM25 for text relevance, then signals and models on a shrinking candidate set, and none of it improves without measurement.
- Tries and precomputed prefix tables make autocomplete a constant-time lookup per keystroke; caching and offline rebuilding carry the load.
- Bloom filters trade a small, tunable false-positive rate for huge memory savings and are worth using wherever most lookups find nothing.
- Freshness is a pipeline lag plus a refresh interval; both are tunable, and both have costs.
- Sharded search fans out to every shard, so shard count drives tail latency as well as capacity; size shards deliberately and route by tenant when queries allow it.
