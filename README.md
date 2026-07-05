# Iosis Oracle

A small Java CLI that answers questions about [Iosis](https://github.com/Phaazoid/Godoiosis)
(my in-development tactical RPG) by calling the **Anthropic Messages API with tool use
(function calling)**. Claude decides which game-data tools to call, the app executes them
against local JSON files, feeds the results back, and loops until Claude produces a
grounded answer.

```
> Who hits hardest in melee?

[Claude calls list_units, then compare_units("bram", "celest") behind the scenes]

Bram, by a wide margin — 8 STR vs Celest's 2, plus the Rushdown innate ability.
Celest leans the other way: high WIL and PER with a Fire/Earth/Aether aura...
```

## Why

Built to get hands-on with LLM API integration as a software-engineering problem:
request construction, the agentic tool-use loop, and the guardrails that make model
output trustworthy — not model training.

## Architecture

```
Main (REPL)
 └── Agent            conversation history + tool-use loop (bounded rounds)
      ├── AnthropicClient   Messages API request building
      │    └── Transport    seam: HttpTransport (live) / MockTransport (tests)
      └── Tools             tool JSON-Schema definitions + guarded execution
           └── GameData     loads/queries data/units.json
```

Guardrails baked in:

- Tool execution **never throws** — failures return `is_error` tool_results the model can
  recover from, and unknown-unit errors include the valid unit index so it can self-correct
  in one round.
- Tool output is **truncated at a hard cap** so a large data file can't flood the context.
- The tool loop is **bounded** (`MAX_TOOL_ROUNDS`) to prevent runaway agent behavior.

## Build & run

Requires JDK 17+ and an Anthropic API key. Zero external dependencies (JSON handling is
the vendored, MIT-licensed [minimal-json](https://github.com/ralfstx/minimal-json) source).

```bash
# Maven
mvn package
export ANTHROPIC_API_KEY=sk-ant-...
java -jar target/iosis-oracle-0.1.0.jar          # optional arg: path to units.json

# or plain javac
javac -d target/classes $(find src -name '*.java')
java -cp target/classes dev.manzella.iosis.Main
```

Model defaults to `claude-sonnet-4-6`; override with `IOSIS_ORACLE_MODEL`.

## Tests

The agent loop is verified offline against a mocked transport (no network, no key):

```bash
java -cp target/classes dev.manzella.iosis.LoopTest
```

Covers the happy path (tool_use → tool_result → final answer, correct message-history
shape, `tool_use_id` echoing) and the error path (bad input surfaces as `is_error`
rather than a crash).

## Credits

JSON parsing/serialization: [minimal-json](https://github.com/ralfstx/minimal-json)
by EclipseSource, MIT license, vendored as source under `com.eclipsesource.json`.
