# Iosis Oracle — project brief

## What this is

A Java CLI that answers questions about Iosis game data via the Anthropic Messages API
with tool use. Purpose: hands-on LLM API integration experience in Java — request
construction, the agentic tool-use loop, and the guardrails that make tool-calling
systems trustworthy in production.

## Current state (verified)

- Compiles clean with `javac` (JDK 17+ source level, no external dependencies).
- `LoopTest` passes: 8 offline checks of the agent loop against a mocked transport
  (message-history shape, tool_result construction, tool_use_id echoing, is_error path).
- **The live API call has NOT been run yet** — `HttpTransport` is written but untested
  against the real endpoint. That is the first job below.

## Session checklist (in order)

1. Build: `javac -d target/classes $(find src -name '*.java')`
   then re-run `java -cp target/classes dev.manzella.iosis.LoopTest` to confirm green.
2. `export ANTHROPIC_API_KEY=...` and run `java -cp target/classes dev.manzella.iosis.Main`.
   Smoke-test live: "list the units", "who has the highest move?", "compare Bram and
   Celest for front-line duty", and one off-topic question (should decline). Fix whatever
   breaks — most likely candidates are HTTP error handling and response-shape edge cases.
3. Replace `data/units.json` sample data with real Iosis unit data (export from the Godot
   project or hand-write current units). Keep the same schema or update GameData to match.
4. `mvn package` and confirm `java -jar target/iosis-oracle-0.1.0.jar` works (first Maven
   run downloads plugins; the project itself has zero dependencies).
5. Push to a new public GitHub repo (Phaazoid/iosis-oracle). README is written.
6. Read every class top to bottom until you can whiteboard the tool-use loop cold —
   this project only counts if you can defend it in an interview.

## Acceptance criteria ("done" = resume can honestly say built)

- [x] Live conversation works end-to-end with at least one multi-tool exchange
- [x] Error path demonstrated live (ask about a nonexistent unit; model self-corrects)
- [x] Real Iosis data wired in (real `.tres` unit data — MHP/STR/LDR/WIL/DEX/PER stats,
      innate abilities, elemental aura — replacing the invented ATK/DEF/MAG/class/skills
      schema; see `data/units.json`, `GameData.unitIndex()`, `Tools.java` tool descriptions)
- [x] LoopTest still green
- [ ] Public repo with README

## Stretch goals (only after acceptance criteria)

- Migrate LoopTest to JUnit 5 under src/test/java with Surefire (JD lists testing).
- `/reset` REPL command that clears conversation history.
- Streaming responses (`"stream": true`, SSE parsing).
- Prompt-injection guardrail: treat unit JSON as untrusted; add a system-prompt rule and
  a test where a unit's description contains adversarial instructions.
- Expose the same three tools as an MCP stdio server.

## Conventions

- Zero-dependency rule: keep it javac-buildable. minimal-json is vendored source
  (MIT, credited in README) — don't modify files under com.eclipsesource.json.
- Guardrails are the point, not an afterthought: tool execution never throws, tool
  output is capped, the tool loop is bounded. Preserve these properties in any refactor.
- No API keys in code, logs, or commits — env var only.
