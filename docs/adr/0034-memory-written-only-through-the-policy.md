# ADR-0034: Memory written only through the app's policy

| | |
|---|---|
| Status | Accepted |
| Date | 2026-12-13 |
| Deciders | the project's maintainers |
| Related | [spec: memory](../specs/memory.md), [ADR-0003](0003-permissions-enforced-in-code.md), [ADR-0013](0013-memory-in-zeroclaw-with-phone-copy.md) |

## Context and problem

The owner agent had ZeroClaw's native `memory_store` and `memory_forget`, auto-approved like every
allowed tool. They run inside ZeroClaw: no `Policy` decision, no activity log line, and no
`Guard.heardOthers` check. In an owner turn that read an email or a web page, text written by a
stranger could be stored in the owner's memory, or a memory deleted, and nothing in the app would
see it.

## Considered options

1. Keep the native tools and document the gap.
2. Leave them allowed but not auto-approved, so ZeroClaw asks over the WebSocket.
3. Drop `memory_store` and `memory_forget` from the owner agent's tools; conversation threads go
   through the MCP `remember` tool (`conversation=true`); keep `memory_recall`.

## Decision

Option 3. A tool missing from `allowed_tools` is not offered to the model, and every write then
passes `Guard.gated` (`Capability.MEMORY`), is logged, and is stored as inferred after third-party
content. Option 2 would put a second approval flow beside the app's policy. `memory_recall` only
reads, and the recall it serves is what the agent already sees.

## Consequences

- Good: one path for every memory write, under the policy and in the activity log.
- Bad / cost: a conversation thread costs an MCP round trip; the config mark is bumped, so installed
  configs are rewritten and re-paired once.
- Follow-ups: none.
