# Prompt for writing Track D (LLD, System Design & Distributed Systems)

Paste the block below into a new Claude Code session opened in this repository.

---

```text
Write Track D of the Career Duo curriculum in this repository
(/Users/rishi/Desktop/Personal/Full Stack Developer Website): LLD, System Design & Distributed
Systems. The goal is the best free place to learn system design: clear enough for a beginner,
deep enough for a senior interview, and hands-on throughout.

Read these first:
- docs/TRANSFORMATION_PROGRESS.md: what is built and how lessons are written
- docs/LESSON_GUIDE.md: the writing standard
- docs/LESSON_AGENT_BRIEF.md: the brief every lesson-writing agent follows
- src/content/lessons/a3-binary-search.md: the quality bar
- One finished Track D lesson (for example a D2 design-pattern lesson) to see the house style

Scope
- Run `npm run lessons:sync`, then `node scripts/pending-batches.mjs D` for the batches still
  missing lessons. Batch 298 (D3, LLD interview problems) was stopped part-way: finish it first.
- Modules: D3 LLD problems, D4 distributed-systems foundations, D5 data and storage, D6 APIs and
  communication, D7 architecture and resilience, D8 estimation, D9 the interview framework,
  D10 thirty classic design problems.

Reference material (use it to check coverage and facts, never to copy)
- System Design Primer: https://github.com/donnemartin/system-design-primer
- System Design Interview channel: https://www.youtube.com/c/SystemDesignInterview
- Hello Interview, System Design in a Hurry:
  https://www.hellointerview.com/learn/system-design/in-a-hurry/introduction
- LeetCode, System Design for Interviews and Beyond:
  https://leetcode.com/explore/interview/card/system-design-for-interviews-and-beyond/
Rules for these sources:
- Before writing a module, skim the matching sections of these sources and list the ideas,
  trade-offs and common interview follow-ups they cover, so no lesson misses something a learner
  would meet elsewhere.
- Write every explanation, example, diagram, number and question in your own words. Do not copy
  or closely paraphrase text, diagrams, tables or problem write-ups, and do not quote more than
  one short phrase. They are copyrighted; the lessons must stand on their own.
- Do not link to the sources from lessons unless the brief allows external links; credit ideas
  only where a specific, well-known result is named (for example "Little's law").
- Prefer primary sources (papers, official docs) when checking a fact, and say when a figure is
  approximate or changes over time.

What every system-design lesson must contain (on top of the brief's required sections)
1. Plain-language start: the problem in one paragraph and a real-world analogy, before any jargon.
2. A diagram for every architecture, drawn as a Mermaid block (request flow, components, data
   flow), with a sentence saying what to notice in it.
3. Numbers: back-of-the-envelope estimates worked step by step (QPS, storage, bandwidth, cache
   size), with every assumption stated.
4. Trade-off tables: each design choice compared on latency, consistency, cost, complexity and
   failure behaviour, with "choose this when..." guidance.
5. Hands-on practice that runs in the browser: small, deterministic JavaScript or Java
   simulations of the core mechanism, with their real output shown. Examples: a consistent-
   hashing ring that shows how many keys move, a token-bucket rate limiter, a leader election,
   a quorum read/write, a cache with eviction, a sharded counter, an ID generator, a queue with
   retries and a dead-letter queue. Run every one and paste the exact output.
6. Failure walkthroughs: "what happens when X goes down", step by step.
7. Tests: at least three quizzes per lesson, mixing concept checks, "which design would you pick
   and why" scenarios, and estimation questions with worked answers.
8. Interview section: the questions an interviewer asks on this topic, the follow-ups they push
   on, what a strong answer covers, and the common mistakes that cost candidates.
9. Practice exercises graded easy, medium and hard, each with a hint and a full solution.

Extra rules for D10 (design problems): follow one fixed structure for every problem so learners
build a habit: requirements (functional and non-functional), scale estimates, API, data model,
high-level design with a diagram, deep dives on the two or three hardest parts, scaling and
bottlenecks, failure handling, trade-offs, and a 45-minute interview walkthrough showing what to
say in each phase. Add one runnable simulation of the problem's core mechanism.

Extra rules for D3 (LLD problems): requirements, entities and relationships, a class diagram in
Mermaid, a complete runnable Java implementation using the right design patterns, tests that
exercise it with the output shown, extension questions an interviewer asks, and concurrency
concerns where they apply.

How to work
1. Keep four background agents running, one batch each, in batch order. Give each agent the
   agent prompt from docs/CONTINUE_PROMPT.md plus this file's "Reference material" and "What
   every system-design lesson must contain" sections.
2. Agents must use a real JDK under /opt/homebrew/opt/openjdk*/bin (the javac on PATH is a
   stub), write scratch files under /tmp only, and show neutral paths like /app/Example.java.
3. When an agent finishes, tell me in two or three lines what it wrote, any wrong facts it
   corrected, and any claims it could not verify; then commit that batch's lesson files to main
   (check the branch first) and start the next batch. Do not push unless I ask.
4. After every few batches, and at the end, run `npm run lessons:sync`, `npm run lessons:js-runner`
   and `npx vitest run src/test/lessons.test.ts`, and commit the regenerated manifests.
5. Check usage before starting each batch and stop starting new ones at the limit I give you.
   If agents stop on a usage limit, resume them with SendMessage once it resets.

Do not start Track E until Track D is finished unless I say so.
```
