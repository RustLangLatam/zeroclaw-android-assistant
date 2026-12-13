# ADR-0035: Memory of linked facts with history and source

| | |
|---|---|
| Status | Accepted |
| Date | 2026-12-13 |
| Deciders | the project's maintainers |
| Related | [spec: memory](../specs/memory.md), [ADR-0013](0013-memory-in-zeroclaw-with-phone-copy.md), [ADR-0034](0034-memory-written-only-through-the-policy.md) |

## Context and problem

Memory keeps what the assistant learns about the owner as separate facts, each with its area, told or
inferred, and an optional date. Three things were missing. When a fact replaced another the old one
was deleted, so the agent could not tell "lives in Bogotá" was a change, nor since when. Nothing tied
a fact to the words it came from, so an inference could not be checked. And facts were not related
to each other: recalling a person did not bring what is known about them.

Published work on agent memory points the same way: facts indexed one by one retrieve better than
passages or session summaries (Dense X Retrieval, 2024; LoCoMo, 2024), but replacing the source text
with extracted facts loses information (LongMemEval, 2025); updates are handled by invalidating a fact
in time rather than deleting it (a temporal knowledge graph for agent memory, Rasmussen et al., 2025); and linking notes to each other helps recall (A-MEM, 2025;
HippoRAG, 2024).

## Considered options

1. Keep the facts as they are.
2. A graph store beside ZeroClaw's memory (nodes, edges, validity windows).
3. Keep one ZeroClaw entry per fact and add three lines to its content: earlier versions (`was:`), the
   owner's words (`from:`) and related keys (`see:`); a recall by topic that follows the links one step.

## Decision

Option 3. It needs no new store or sync: ZeroClaw's own recall returns the extra lines with the fact,
and a sync restores them. The source is taken by the app from the owner's message in the turn, never
from the model. Earlier versions are capped at three per fact and the source at 200 characters, so
an entry stays small.

## Consequences

- Good: a change keeps its history; an inference can be checked against the owner's words; a recall
  by topic returns a fact and what is linked to it instead of the whole profile.
- Bad / cost: links are only as good as the agent's `related` argument, and they are one-way keys
  followed in both directions at recall time; a link to a forgotten fact is ignored, not removed.
- Follow-ups: the profile in `USER.md` is still whole; moving it to recall by topic would cut tokens
  once the profile grows.
