# Claude API Course Notes

> Source: https://academy.claude.com/courses/building-with-the-claude-api/
> Started: 2026-11-20
> Format: key insights per topic, expanded as the course progresses

---

## Few-Shot Examples in Prompts

The core principle: **examples show rather than tell.** Instructions describe what you want; examples demonstrate it. Claude picks up on subtle requirements from examples that are hard to express in words alone.

### Rules
- Always use XML tags to structure examples: `<examples>`, `<example>`, `<input>`, `<ideal_output>`, `<reason>`
- Label examples explicitly — "Here is an example input with an ideal response"
- Include at least one **failure/edge case** example (the trap input that looks right but isn't)
- Add a `<reason>` tag explaining *why* the output is ideal — especially important for subtle verdict boundaries
- Keep examples relevant and specific to your task domain

### When examples matter most
- Binary classifiers where the wrong-but-plausible input is the real failure mode
- Output formats with strict structural rules (active voice, single clause, citation format)
- Verdict systems with a subtle boundary between two adjacent categories (e.g. MARKETING_HYPE vs ALLEGED_UNVERIFIED)

### Applied to this project
Three prompts updated 2026-11-20:

**`claim-classifier.txt`** — Added two examples showing the MARKETING_HYPE vs ALLEGED_UNVERIFIED boundary. Key insight: a specific model name or metric does not rescue vague superlative language. The test: "Could this claim be independently verified?" — if yes, lean ALLEGED_UNVERIFIED.

**`liability-classify.txt`** — Added a qualifying example (lawsuit with docket number → HIGH confidence) and a non-qualifying example (alarming headline that is explicitly predictive commentary). The article's own language "No cases have been filed yet" is the rejection signal.

**`summarize-articles.txt`** — Moved inline good/bad headline contrast into a proper `<example>` block with `<reason>` and `<bad_headline>` / `<reason_bad>` tags. The bad example was already in the prompt as prose — restructuring it as a labeled example makes it a demonstration rather than a rule.

---

## Tool Functions

A tool function is a plain function in your application code that Claude can request be executed when it needs information it cannot reason about from training alone.

### Key facts
- **Not generated on-the-fly** — defined by you, pre-registered before the conversation starts
- **Claude never executes code directly** — it signals "call this function with these parameters" and your application runs it
- Defined in your app as normal functions; registered via a `tools` array in each API request
- Claude sees only the **description** (name, purpose, parameters) — never the actual function code

### The execution loop
1. User sends a message
2. Your app calls the Claude API with the message + tool definitions
3. Claude responds with a `tool_use` block if it wants to call a function
4. **Your app** executes the function and sends the result back
5. Claude incorporates the result and responds to the user

You stay in full control of what actually executes.

### In this project
The `@Tool` annotation on Java methods in the SOC-1 social post agent registers functions Claude can request during a conversation. They live as normal methods in the infrastructure layer — nothing is generated.

---

## Deciding Which Methods Get @Tool

The core question: **Does Claude need to call out to get this, or can it reason from training alone?**

### Good candidates
- **Live/dynamic data** — anything that changes: today's market digest, current DB state, latest articles
- **System actions with side effects** — sending email, saving a record, triggering a pipeline
- **Domain-specific lookups** — data that only exists in your system: a user's watchlist, a company's sentiment score

### Poor candidates
- Pure reasoning or synthesis — Claude does this natively
- Static facts that don't change
- Data you could inject into the prompt as context (though `@Tool` is better when Claude should decide *whether* it needs the data at all, rather than always paying the token cost of including it)

### Practical rule of thumb
If you'd have to hardcode it as a string in the prompt to make it work, it's probably better as a `@Tool` — that way Claude requests it only when needed.

---

## Tool Schemas

Every tool Claude can call requires a JSON schema with three parts:

```json
{
  "name": "get_weather",
  "description": "3-4 sentences: what it does, when to use it, what it returns",
  "input_schema": {
    "type": "object",
    "properties": {
      "location": { "type": "string", "description": "City and state" }
    },
    "required": ["location"]
  }
}
```

### Writing effective descriptions
- 3-4 sentences minimum
- What the tool does
- **When Claude should call it** (this is the most important part)
- What it returns — including edge cases (what comes back when nothing is found?)
- Detailed description per argument

### Spring AI abstracts this entirely
In Java/Spring AI, `@Tool(description = "...")` generates the JSON schema automatically via reflection on the method signature. You never write the JSON by hand. The description attribute *is* the schema description field.

```java
// Spring AI turns this...
@Tool(description = "Get ranked market digest entries for a date (format: yyyy-MM-dd). "
        + "Returns headline, category, rank (1=highest), fact classification, summary, and companies.")
public String getDigestEntries(String date)

// ...into the equivalent JSON schema sent to the Claude API automatically.
```

### Why the course covers raw JSON anyway
- Teaches the underlying contract frameworks abstract away
- Weak `description` = Claude won't know when to call the tool — same problem whether Java or Python
- Direct API calls (no framework) require writing it by hand

### Applied to this project — `SocialPostAgentAdapter.java`
Two `@Tool` methods currently:

| Method | Description quality | Gap |
|---|---|---|
| `getDigestEntries(String date)` | Good — format, fields returned | Doesn't say what returns when no digest exists for that date |
| `getCompanyArticles(String companyName)` | Strong — explicitly says *when* to use it | None obvious |

### Generating schemas with Claude
If writing raw JSON: paste the function into Claude.ai with the Anthropic tool use docs as context and ask it to generate a properly formatted schema. Faster and less error-prone than writing from scratch.

---

## Handling Message Blocks

When Claude uses a tool, it returns a **multi-block message** instead of a plain text response. A single assistant turn contains:

- **Text block** — human-readable explanation of what Claude is doing
- **ToolUse block** — which function to call, with what parameters, and a tracking ID

Your application must handle these blocks correctly to maintain conversation state across the tool call loop.

### The 5-step tool usage flow (raw API / Python)
1. Send user message + tool schemas to Claude
2. Receive multi-block response (text block + tool_use block)
3. Extract tool info, execute the actual function in your code
4. Append the full multi-block assistant message AND the tool result to `messages[]`, re-call API
5. Receive Claude's final response

**Critical:** You must append `response.content` (the full block list), not just the text. Dropping the tool_use block breaks the conversation history and Claude loses context.

### Spring AI handles all of this automatically
In Java, the entire 5-step loop is hidden behind a single call:

```java
chatClient.prompt()
    .system(systemPrompt)
    .user(userMessage)
    .tools(this)       // registers @Tool methods for this call
    .call()
    .content();        // blocks until ALL tool call turns complete; returns final text only
```

Spring AI:
- Parses the multi-block response internally
- Executes `@Tool` methods via reflection when Claude requests them
- Appends tool results to the conversation history automatically
- Re-calls the API until Claude produces a final text-only response

`.content()` only returns when the full agentic loop is finished. You never see intermediate turns.

### Tradeoff: simplicity vs. observability
The Python approach gives full visibility into every turn. Spring AI's approach requires
`DEBUG` logging on `org.springframework.ai` to observe what's happening inside the loop.
In `SocialPostAgentAdapter.java` this is noted in a comment — it's the only way to see
how many tool calls Claude made and in what order before producing the final post.

---

## Sending Tool Results

After Claude requests a tool call, you must execute the function and send the result back
in a `tool_result` block. This is the step that completes one turn of the agent loop.

### The manual process (Python / raw API)
```python
# 1. Find the tool_use block — by type, NOT by index (Claude may skip the text block)
tool_use = next(b for b in response.content if b.type == "tool_use")

# 2. Execute your function using Python unpacking
result = get_current_datetime(**tool_use.input)

# 3. Build a tool_result block — ID must match the tool_use block exactly
messages.append({
    "role": "user",
    "content": [{
        "type": "tool_result",
        "tool_use_id": tool_use.id,   # ← your responsibility to match this
        "content": result,
        "is_error": False
    }]
})

# 4. Re-call the API — must include tool schemas again even for a follow-up call
client.messages.create(model=model, messages=messages, tools=[schema])
```

For multiple tool calls in one response (e.g. Claude asks for `10+10` AND `30+30`),
each gets a unique ID and you must send back a matching result for each.

### Spring AI hides all four steps inside `.tools(this)`
When `.call()` is invoked on `SocialPostAgentAdapter.java` line 86, Spring AI:
1. Parses the multi-block response for `tool_use` blocks (by type, not position)
2. Calls the matching `@Tool` method via reflection with extracted parameters
3. Wraps the return value in a `tool_result` block with the correct `tool_use_id`
4. Re-calls the API with full history + schemas still attached
5. Repeats for every subsequent tool call Claude makes
6. Returns only when Claude produces a final text-only response

`.content()` on line 87 receives the finished post — all intermediate turns are invisible.

### The same fragility exists one layer down
The course warns: find tool_use blocks **by type, not position** — `response.content[1]`
crashes if Claude skips the text block. Spring AI handles this internally. But the
equivalent risk exists in `parseResponse()` (lines 189–194): `String.indexOf()` finding
labeled sections in the final text. If Claude omits or reorders a section, `extractSection()`
returns empty string silently rather than crashing — same tradeoff, different layer.

**Fix applied 2026-11-20:** Added `log.warn()` guards in `parseResponse()` for
`LINKEDIN_BODY` and `FACEBOOK_BODY` — the two deliverable sections. If either is blank
the warning logs the raw response length so you can distinguish a format-drift failure
from a token-limit cutoff. `RATIONALE` and `ENTRIES_SELECTED` left unguarded — metadata,
not deliverables. See `SocialPostAgentAdapter.java` lines ~192-198.

---

## Multi-Turn Conversations with Tools

When Claude needs multiple tools to answer a question, it makes sequential tool calls —
each result informing the next request. Example: "What day is 103 days from today?"
requires `get_current_date` first, then `add_duration_to_date` with the result.

### The manual conversation loop (Python / raw API)
```python
while True:
    response = chat(messages)
    add_assistant_message(messages, response)

    if response isn't asking for a tool:
        break                           # Claude is done — final answer reached

    tool_result_blocks = run_tools(response)
    add_user_message(messages, tool_result_blocks)
```

The loop runs until Claude produces a response with no `tool_use` blocks.
Full conversation history must be maintained and re-sent on every iteration.
Helper functions (`add_user_message`, `chat`) must handle multi-block content, not just strings.

### Spring AI runs this loop automatically
The entire `while True` above lives inside Spring AI's `ToolCallingManager`.
`.call()` does not return until the loop exits — i.e. Claude has stopped requesting tools.

```java
.tools(this)
.call()      // ← blocks through every iteration of the tool call loop
.content()   // ← returns only when Claude produces a final text-only response
```

### This applies directly to SocialPostAgentAdapter
The two tools have an implicit multi-turn dependency:
1. Claude calls `getDigestEntries(date)` — gets ranked headlines
2. Claude picks companies worth elaborating on from those results
3. Claude calls `getCompanyArticles(companyName)` — potentially multiple times, one per company
4. Claude writes the post with full context

That is the "103 days from today" pattern. A multi-turn agent was built without
writing a conversation loop — Spring AI runs it invisibly.

### Where the loop IS visible
Enable `org.springframework.ai: DEBUG` in logging config. The DEBUG output is the
`while True` loop unrolled — each tool call request, the returned data, and Claude's
reasoning chain logged in sequence. That is the only window into the agent loop.

### The helper function refactoring — not applicable here
The course section on updating `add_user_message()` to handle multi-block content is
Python housekeeping. Spring AI's `ChatClient` owns the conversation history internally
for the duration of `.call()` — there are no equivalent helper functions to maintain.

---

## How Much Time Did Spring AI Save?

Per agent, Spring AI eliminated roughly 100-150 lines of precise stateful plumbing:

| What was avoided | Approx. lines |
|---|---|
| Hand-written JSON tool schemas (2 tools × ~25 lines each) | ~50 |
| `while True` conversation loop with stop condition | ~15 |
| Tool dispatch router (name → function mapping) | ~20 |
| Tool result block construction with ID matching | ~20 |
| Conversation history management across turns | ~20 |
| Error handling (`is_error: true` blocks) | ~15 |

**More important than line count:** the manual version has failure modes that are hard
to test — mismatched `tool_use_id`, dropped tool_use blocks in history, missing schemas
on follow-up calls. All produce silent wrong answers, not exceptions. Spring AI has
unit tests for all of these. You don't have to.

**The tradeoff accepted:** observability. The loop is invisible without DEBUG logging.
Right trade for 2 tools and a well-defined output format.

---

## Implementing Multiple Turns

The `stop_reason` field signals whether Claude wants another tool call or is done:
- `stop_reason == "tool_use"` → Claude needs a tool, loop continues
- anything else → final answer, loop exits

### The manual loop (Python / raw API)
```python
def run_conversation(messages):
    while True:
        response = chat(messages, tools=[schema])
        add_assistant_message(messages, response)

        if response.stop_reason != "tool_use":
            break                               # final answer reached

        tool_results = run_tools(response)      # execute ALL tool_use blocks
        add_user_message(messages, tool_results)
    return messages

def run_tools(message):
    tool_requests = [b for b in message.content if b.type == "tool_use"]
    results = []
    for req in tool_requests:
        try:
            output = run_tool(req.name, req.input)
            results.append({"type": "tool_result", "tool_use_id": req.id,
                             "content": json.dumps(output), "is_error": False})
        except Exception as e:
            results.append({"type": "tool_result", "tool_use_id": req.id,
                             "content": f"Error: {e}", "is_error": True})
    return results
```

Key details: filter tool_use blocks by type (not position), match IDs exactly,
handle errors with `is_error: True` so Claude knows the tool failed, re-send
schemas on every follow-up call.

### Where this is used in the app
**Only one place: `SocialPostAgentAdapter`.** All other 20 AI adapters are
single-shot (one prompt → one response → parse → return). The full app inventory:

| Pattern | Count | Where |
|---|---|---|
| Multi-turn agent loop (tool-calling) | 1 | `SocialPostAgentAdapter` |
| Single-shot with one internal retry | 1 | `ExtractionService` |
| Single-shot fire-and-forget | 20 | Everything else |

The 20 single-shot adapters — summarization, classification, extraction, evaluation —
don't need loops because the LLM just processes what it's given. No tool calls needed,
no turns, no history. That's the right design for those tasks.

---

## Fine-Grained Tool Calling / Streaming

**Not used anywhere in this app. Confirmed by grep — zero Spring AI streaming calls.**

### What it is
With streaming, Claude sends partial response chunks as it generates them instead of
waiting until the full response is ready. Two modes:

- **Default streaming** — API buffers and validates complete top-level JSON key-value
  pairs before sending. Causes delays followed by bursts. JSON is always valid.
- **Fine-grained (`eager_input_streaming: True`)** — disables API-side validation,
  sends chunks immediately as Claude generates them. Faster, but your code must handle
  invalid JSON gracefully with try/catch on `json.loads(chunk.snapshot)`.

In Spring AI: replace `.call().content()` with `.stream().content()` → returns
`Flux<String>`. Push to browser via Server-Sent Events.

### Why it's not used here
Every AI call in this app is a background pipeline task — scheduled jobs, batch
classification, wiki compilation. No user is watching the response arrive. Streaming
a partial social post draft or a half-finished wiki page would just be confusing.

### Where it would add real value (future)
- **`/research/ai-search`** (`AnthropicAiSearchAdapter`) — user waits for Claude to
  synthesize a research answer. Streaming would replace the spinner with tokens
  arriving progressively. Single-shot prompt, no tools → straightforward to add.
- **`ResearchSynthesisService`** — same pattern, longer wait.

Fine-grained tool calling would only matter if streaming were added to
`SocialPostAgentAdapter` (the only tool-calling adapter). Distant future concern.

---

## Fine-Grained Tool Calling — Deep Dive

### The mechanism (Python / raw API)
- Streaming tool calls arrive as `InputJsonEvent`s with `partial_json` (the new chunk)
  and `snapshot` (cumulative JSON so far).
- **Default behavior:** the API buffers chunks and only releases them once a complete,
  schema-valid top-level key-value pair is assembled. This is why streaming still shows
  delay-then-burst — validation gates release, not generation speed.
- **`eager_input_streaming: True`** on the tool definition disables that validation.
  Chunks arrive as fast as Claude generates them, but JSON may be transiently invalid
  mid-stream (e.g. `"word_count": undefined`) — your code must `try/except` the
  `json.loads(chunk.snapshot)` call.

### Checked against this app — not just unused, structurally unreachable via Spring AI
Grepped `infrastructure/ai/**`: zero `.stream()` calls on any `ChatClient`. But the more
important finding came from reading `spring-ai-anthropic-1.1.6-sources.jar` directly:

1. **No API surface for it.** `AnthropicApi.Tool` (the record Spring AI serializes and
   sends as the tool schema) has exactly four fields: `name`, `description`,
   `inputSchema`, `cacheControl`. There is no `eagerInputStreaming` field — Spring AI's
   binding never sends `eager_input_streaming` to Anthropic, and there's no way to make
   it do so without hand-rolling the HTTP call.
2. **Even `.stream()` wouldn't expose partial tool JSON.** `StreamHelper.mergeToolUseEvents()`
   explicitly aggregates every `input_json_delta` into a `ToolUseAggregationEvent` and
   only emits one merged `ContentBlock` on `CONTENT_BLOCK_STOP`. The app-facing
   `ChatClient` — whether called via `.call()` or `.stream()` — only ever sees a
   complete, already-validated tool-use block. `partial_json`/`snapshot` never reach
   your code; Spring AI consumes and discards that granularity internally.

### The distinction from earlier sections
Prior topics (message blocks, tool results, multi-turn loops) were Spring AI **hiding**
manual plumbing you could still reach if you wanted to (e.g. via `ChatModel` lower-level
APIs or DEBUG logging). Fine-grained tool calling is different: the capability is
**removed**, not hidden. To get `eager_input_streaming` behavior in this app, you'd have
to bypass `ChatClient`/`ChatModel` and call the Anthropic HTTP API directly for that one
code path — there's no Spring AI config flag that unlocks it.

### Would it matter here anyway?
No current adapter needs it. `SocialPostAgentAdapter` is the one tool-calling adapter,
and it's a background pipeline call (no user watching argument generation stream in).
Fine-grained tool calling only pays off when a user is staring at a spinner while a
*tool call's arguments* are built — not applicable to any adapter in this app today.

### Correction to the `AnthropicApi.Tool` field count above
Re-checked: the record has **five** fields, not four — `type`, `name`, `description`,
`inputSchema`, `cacheControl`. Missed `type` in the first pass. Doesn't change the
fine-grained-streaming conclusion (still no `eagerInputStreaming` field), but `type` is
exactly the field that matters for the next topic below.

---

## Built-in Text Editor Tool

Anthropic ships a built-in tool (`str_replace_editor` / `str_replace_based_edit_tool`
depending on model generation) whose **schema** is known to Claude already — you send a
small stub (`{"type": "text_editor_20250728", "name": "str_replace_based_edit_tool"}`)
and Claude expands it internally. You still write the **implementation**: the function
that actually performs `view` / `str_replace` / `create` / `insert` / `undo_edit` against
a real filesystem. The schema is free; the file-operation code is not.

### Versioning gotcha
Schema stub name depends on model generation — `text_editor_20250124` /
`str_replace_editor` for claude-3-family models, `text_editor_20250728` /
`str_replace_based_edit_tool` for newer ones. Same failure class as other silent-wrong-
answer footguns in this course: send the wrong stub for the model and you get a rejected
request or an ignored tool, not an obvious crash.

### Checked against Spring AI — real gap, not just unused
`AnthropicApi.Tool`'s `type` field (see correction above) is exactly how built-in tools
get sent. Spring AI 1.1.6 already uses it for one built-in: `AnthropicChatModel.java:681`
hardcodes support for the `code_execution` tool —
`new AnthropicApi.Tool(CODE_EXECUTION_TOOL_TYPE, "code_execution", null, null, cacheControl)`,
spliced into the request *outside* the normal `ToolCallback`/`.tools()` path.

Grepped the full sources jar for `text_editor_20250124`, `text_editor_20250728`,
`str_replace_editor`, `str_replace_based_edit_tool` — zero matches anywhere. **Spring AI
has no support for the text editor built-in tool at all**, not in 1.1.6. To use it you'd
have to replicate what Spring AI's maintainers did for `code_execution`: hand-construct
the stub `Tool` record and inject it into `AnthropicChatOptions` yourself, bypassing
`@Tool`/`.tools(this)` entirely.

### Opinion: the "free schema" framing oversells the savings
The lesson's pitch is "you don't need to build this from scratch." In practice the schema
was always the cheap part — in Java, Spring AI generates it for free from any `@Tool`-
annotated method's signature via reflection anyway. The expensive part is the
*implementation*: safe path handling, traversal guards, size limits, atomic writes. That
cost is identical whether you use Anthropic's free stub or hand-roll four `@Tool` methods
(`viewFile`, `createFile`, `replaceText`, `insertAtLine`). Since Spring AI doesn't support
the stub at all, hand-rolling the four methods is strictly *less* work here — no need to
bypass the framework.

### Why this has no place in the app, and shouldn't
Every AI adapter here is single-shot structured output, or (for `SocialPostAgentAdapter`)
two narrow, specific `@Tool` lookups. Nothing lets an LLM write to the filesystem
directly — that mirrors the confined, explicit file I/O design in Enterprise Data PULL
(ED-1): bounded, audited write paths, never "let the model decide what file to touch."
A generic text-editor tool is a prompt-injection-to-arbitrary-file-write vector the
moment any input to the prompt is derived from scraped article content. If a future
slice needs LLM-driven file edits, the right shape is a purpose-built `@Tool` method with
a fixed allowed directory and an explicit operation enum — not the generic editor.

---

## Built-in Web Search Tool

Another Anthropic server-side built-in: send a small stub
(`{"type": "web_search_20250305", "name": "web_search", "max_uses": 5}`, optionally
`allowed_domains`) and Claude searches the live web itself — no implementation to write,
unlike the text editor tool. Response comes back with `ServerToolUseBlock` (the query
Claude ran), `WebSearchToolResultBlock`/`WebSearchResultBlock` (results), and citation
blocks tying claims to specific URLs.

### Checked against this app — not used, and intentionally so
Grepped the full codebase: zero Java usage of `web_search`/`WebSearch`. Confirmed
`AnthropicAiSearchAdapter.java:68-74` — `synthesize(String query, List<NewsArticle>
articles)` builds a prompt from DB articles and calls `.content()` with no `.tools()` at
all. It never searches; it synthesizes over what's already been harvested.

This app already made the architectural call the lesson is implicitly pitching as new —
one provider owns live web retrieval, every other model is a reasoning layer over
already-persisted text:

| Layer | Searches the web | Synthesizes |
|---|---|---|
| `PerplexityHarvester`, `PerplexityResearchAdapter` (STAGED_RESEARCH), `PerplexityMarketNewsAdapter`, `PerplexityCompanyResearchAdapter` | **Perplexity** — native to Sonar/Agent API, citations attached | — |
| `AnthropicAiSearchAdapter`, `OpenAiSearchAdapter`, `GeminiAiSearchAdapter` | nobody — articles already harvested | synthesize an answer from what's passed in |
| `WikiCompilationAdapter`, `ClaimClassifierAdapter`, `AiSummarizationAdapter`, etc. | nobody | classify/summarize stored text |

Giving Claude its own `web_search_20250305` tool on top of this would mean two
independent search subsystems that disagree with each other and don't share the
dedup/provenance machinery `ArticleStorageAdapter` already enforces by URL. Perplexity
was deliberately chosen as the single search-of-record precisely to avoid that.

### Spring AI support — same gap as the text editor tool
`AnthropicApi.java` has no `WEB_SEARCH_TOOL_TYPE` constant and no
`WebSearchToolResultBlock`/`WebSearchResultBlock` records — only a generic
`CitationResponse` for document citations (not web-search citations). Same workaround as
`code_execution`/text editor would apply if ever needed: hand-construct the stub `Tool`
and parse the raw response blocks yourself.

---

## Retrieval Augmented Generation (RAG)

Core lesson idea: documents too large for one prompt get chunked during preprocessing;
at query time, only the chunks relevant to the question are retrieved and included. The
lesson frames this purely from the Claude-API side — it never mentions embeddings or
vector stores, jumping straight from "chunk the document" to "search for relevant
chunks" as if retrieval is free. That's the harder half of RAG in practice, and it's
entirely outside the Claude API's scope.

### What matches this app's implementation
Newsletter RAG retrieval (`VectorStoreArticleSearchAdapter.java:58-76`) and the member
AI Search feature (`AiSearchService.search():83` →
`AnthropicAiSearchAdapter.synthesize()`) share the *same* `findSimilar()` call against
the same pgvector table — one retrieval mechanism, two different prompts consuming it.
That's the lesson's chunk→embed→retrieve→inject model working exactly as described.

### Where the real implementation is messier than the lesson suggests
1. **Embeddings are a separate decision the lesson skips entirely.** This app uses an
   OpenAI embedding model (1536 dims, `application.yml:48`) to populate the vector store
   that *Claude* later reads from at generation time. Embedding provider and generation
   provider are independently chosen — a real RAG decision with no Claude-API analog.
2. **"Chunk the document" is two unreconciled strategies here, not one.** Batch
   directory ingest (`DocumentIngestionService.buildChunks():209`) does fixed-size
   whitespace splitting at 1000 chars, no overlap. Single-file admin upload
   (`buildParagraphChunks():269`, the DI-1 feature) does paragraph-aware chunking at 800
   chars with 150-char overlap. Likely the older batch path predates DI-1's improved
   chunker and was never backported — worth a look, not yet confirmed as a bug.
3. **No similarity threshold anywhere** — `findSimilar` only applies `topK`, no minimum
   score. If nothing in the vector store is actually relevant to a topic, the k nearest
   neighbors are returned and fed to Claude as "context" regardless. The lesson's
   framing implicitly assumes retrieval only returns genuinely relevant chunks; this
   implementation doesn't enforce that.
4. **The lesson assumes a static corpus** (one document, chunked once). This app's real
   corpus grows continuously — `EmbeddingScheduler` runs daily, embeds only
   `embedded=false` articles, marks them done for idempotency. Operationally a
   continuous-ingestion pipeline, not a one-time preprocessing step.
5. **No truncation in the RAG prompt path** —
   `AiSummarizationAdapter.buildRagSummarizePrompt():368-412` includes full `bodyText`
   with no cap, unlike the topic-summary path which caps at 1500 chars / 8 docs
   (`AiSummarizationAdapter.java:85-86, 260-284`). The lesson lists "smaller prompts,
   lower cost" as a RAG benefit; that benefit is only partially realized here since
   retrieved articles aren't capped.

### Verdict
Good 101 framing of the general technique, not an accurate summary of this app's actual
RAG pipeline — it would need the embedding-model step added, the two divergent chunkers
reconciled into one description, and the "relevant chunks only" claim caveated with the
missing similarity threshold.

---

## Text Chunking Strategies

Lesson's taxonomy: size-based (simplest, cuts mid-word unless given overlap),
structure-based (splits on headers/sections — cleanest, but needs guaranteed formatting
like Markdown), semantic-based (NLP-driven sentence relatedness — most sophisticated,
most expensive), and sentence-based as a practical middle ground. Core warning: poor
chunking inserts irrelevant context into the prompt (the "bug" in a medical-research
chunk vs. a software-engineering chunk example) and causes wrong answers — not a
cosmetic problem, a correctness one.

### Mapped against what's actually implemented
| Lesson category | This app | File:line |
|---|---|---|
| Size-based (naive) | `buildChunks()` — batch directory ingest | `DocumentIngestionService.java:209-260` |
| Size-based + overlap | `buildParagraphChunks()` — single-file admin upload | `DocumentIngestionService.java:269-319` |
| Structure-based | **Not implemented**, despite `.md` being an offered upload type | `PlainTextParser` treats `.md`/`.txt` identically |
| Semantic-based | Not implemented | Correctly absent — rightly the most expensive tier, not worth it here |

`buildChunks()` beats the lesson's naive example — it breaks on whitespace
(`lastIndexOf(' ', end)`, line 236), so it never produces a literal mid-word cut like the
lesson's `"signific"/"ant"`. But it has **zero overlap** between chunks, so the lesson's
real concern (context lost at chunk boundaries, headers separated from content) still
applies at the sentence/section level.

**Real inconsistency, independent of PDFs:** which chunker runs depends on *which
upload endpoint is hit*, not on what structural guarantees the source file actually has.
`.md` files get the same generic treatment as a raw `.txt` file, even though the
lesson's own example code (`re.split(r"\n## ", text)`) would be a near-zero-cost,
directly-applicable win for Markdown specifically — the headers are right there in the
source and go unused.

### The PDF distrust is justified by the code, not just prior experience
1. `PdfParser.java:52-56` uses `PDFTextStripper` **without `setSortByPosition(true)`**.
   Default behavior extracts text in content-stream order, not guaranteed visual reading
   order — multi-column layouts, tables, footnotes, and headers/footers can come out
   interleaved. Same fundamental problem as the Adobe libraries: PDF has no native
   text-flow model, only glyph positions: every extractor is heuristically reconstructing
   "reading order," and PDFBox's default heuristic is a weak one.
2. `PdfParser` returns **one block per page**, not per paragraph. A sentence or table
   split across a page boundary gets permanently fragmented — `buildChunks()` never
   merges across blocks and has zero overlap, so a PDF page break can sever content with
   nothing connecting the two halves.
3. `buildParagraphChunks()` (the single-file upload path) splits each block on `\n\n` —
   but whether a PDF page's extracted text contains `\n\n` at all depends entirely on
   whether the source PDF happened to encode visible blank-line gaps between paragraphs,
   which varies by producer. If it doesn't, the whole page becomes one "paragraph," and
   there's **no fallback split for an oversized paragraph** — line 297's bounds check
   only flushes the chunk *before* appending an oversized one; it still appends that
   oversized paragraph whole. Real latent bug: a PDF page with no blank lines can
   produce one chunk far past the documented 800-char cap.
4. Contrast with `.docx`: `DocxParser.java:55-59` iterates `XWPFParagraph` objects
   straight from the OOXML document model — real structural paragraphs, not a
   reconstructed visual layout. That's the one format in this pipeline that gets
   something close to genuine structure-based chunking, because POI exposes true
   paragraph boundaries instead of PDFBox's heuristic text-stream guess.

### Verdict
Not feeding real PDFs through this pipeline is the right call given the current code,
not caution for its own sake — the failure mode is concrete, not hypothetical: two
unreliable layers stacked (position-unaware extraction, then a chunker whose
correctness depends on that extraction having preserved blank lines). One loose end:
`document-library.html:72` and `DocumentLibraryController.ALLOWED_EXTENSIONS` still
advertise `.pdf` as a supported upload type in the UI, so the trap stays live for
whoever uploads one next, even with nobody currently doing so.

---

## Text Embeddings

Lesson's framing: Claude has no embedding model, so the course defaults to VoyageAI —
separate signup, separate API key, `voyageai` Python package, `client.embed([text],
model="voyage-3-large", input_type="query")`. Each number in the resulting vector is an
uninterpretable learned feature, not a human-labeled dimension.

### What this app actually uses — not VoyageAI, and not hand-rolled
Grepped the whole codebase: zero `voyage`/`VoyageAI` references anywhere. The embedding
provider is **OpenAI**, confirmed directly in the javadoc:
`EntryEmbeddingService.java:18` — *"Delegates to the configured `EmbeddingModel` (OpenAI
text-embedding-3-small or equivalent) to produce a 1536-dimensional float vector."*
`application.yml:32` configures `spring.ai.openai.api-key`; `application.yml:48` sets
`spring.ai.vectorstore.pgvector.dimensions: 1536`, matching that model's output size.

The lesson's four manual steps (install SDK → create client → call `.embed()` → read
back the float array) collapse to nothing you ever touch directly. `EmbeddingScheduler`
and `WikiEmbeddingScheduler` wrap text in a Spring AI `Document` and call
`vectorStore.add(documents)` (`EmbeddingScheduler.java:8,27,53` — embeds `VectorStore`,
not `EmbeddingModel`, directly); retrieval is `vectorStore.similaritySearch(...)`. The
embedding call, the HTTP request to OpenAI, and the raw float array are all inside that
one line — same abstraction pattern as every other Spring AI topic in this course
(tool calling, RAG retrieval): the framework absorbs the step the raw-API lesson spends
a whole section on.

### Choosing OpenAI over VoyageAI here — a reasonable call, not a gap
The course recommends VoyageAI because it's teaching from zero — no assumption you
already have another provider's key. This app isn't starting from zero: an OpenAI key
was already in play for `OpenAiSearchAdapter` (one of the AI Search synthesis models),
so pointing `spring.ai.openai.*` at the same key for embeddings avoided onboarding a
third account and a third API key for one more capability. Both OpenAI and VoyageAI are
legitimate, separate-from-the-generation-model embedding choices — the lesson's point
that *embeddings are an independent decision from your chat LLM* holds here regardless
of which provider wins.

### A resilience pattern the lesson has no equivalent for
`EntryEmbeddingService.java:41-44` takes `ObjectProvider<EmbeddingModel>` instead of a
hard constructor dependency — if no `EmbeddingModel` bean exists (local dev with no
`OPENAI_API_KEY`), `embed()` returns `null` rather than throwing, and the caller
(`MarketDigestService`) falls back to "notify all qualifying entries" instead of
deduping by similarity. A notebook doesn't need this — a `client.embed()` call failing
just stops the notebook. A production scheduler that runs whether or not a key is
configured does.

### A real-world cost concern the lesson skips
`entry_embedding_cache` (table, keyed by SHA-256 of the input text) caches embeddings so
the 7-day rolling digest-dedup window reuses them instead of re-calling the embedding API
for identical headline+summary text. The lesson's one-shot notebook cell has no reason to
think about this — every call is already novel content. A scheduled job embedding
overlapping article batches daily does.

### One nitpick on the lesson itself
"Each number ranges from -1 to +1" is stated as a hard rule. It's closer to an empirical
tendency for L2-normalized embedding spaces (most modern embedding models, including
OpenAI's, normalize output vectors), not a mathematical guarantee of the embedding
process in general — worth not over-trusting as a universal property if ever writing
code that validates or clips embedding values.

---

## The Full RAG Flow

The lesson walks all six steps — chunk, embed, store, embed the query, cosine-similarity
search, build the final prompt — through a toy 2-dimensional example (medical vs.
software-engineering "scores") where the right match (0.983 similarity) is obviously
better than the wrong one (0.398).

### Demystifying "convert text to numbers" (the actual mechanism)
The toy example's 2 hand-labeled numbers are a teaching simplification, not how real
embeddings work. What actually happens: the embedding model (OpenAI
`text-embedding-3-small` here) is a neural network — architecturally related to the
transformer family GPT/Claude use, trained for a different job. Text is split into
tokens; each token starts as a generic vector from pretraining; the model's attention
layers reshape every token's vector based on the other tokens around it (so "bug" near
"XDR-47" encodes differently than "bug" in a crash report); the token vectors are then
pooled into one fixed-length vector — 1536 numbers for this model. The model was trained
so that texts with *similar meaning* land at *similar points* in that 1536-dimensional
space — that's the whole trick. No individual number is nameable (dimension 842 isn't
"medical-ness" — it's some blend of patterns the model found useful during training, and
nobody, including OpenAI, can label it). That's expected, not a flaw.

This entire mechanism runs inside OpenAI's infrastructure — the app sends raw text over
HTTPS via Spring AI's `EmbeddingModel` abstraction and gets 1536 floats back. No token,
weight, or attention computation is ever visible in this codebase.

### Mapped onto the real pipeline
| Lesson step | This app |
|---|---|
| 1. Chunk | `buildChunks()`/`buildParagraphChunks()` (or whole articles, unchunked, on the newsletter path) |
| 2. Generate embeddings | OpenAI `text-embedding-3-small`, invisible behind `vectorStore.add()` |
| 3. Store in vector DB | Postgres + pgvector, one shared table discriminated by metadata |
| 4. Embed the query | Same model, embedded internally by Spring AI's `SearchRequest` |
| 5. Find similar via cosine similarity | pgvector's cosine-distance operator — Spring AI's default, unconfigured |
| 6. Build final prompt | `AiSummarizationAdapter.buildRagSummarizePrompt()` (newsletter) or `AiSearchResponseParser` (AI Search) |

Two separate consumer features — newsletter RAG context and member AI Search — both walk
steps 1–5 through the identical `VectorStoreArticleSearchAdapter.findSimilar()` call,
diverging only at step 6 (different prompt template, different consumer).

### The concrete improvement this topic surfaces
The lesson's example only works because there's a real gap to detect between the right
match (0.983) and the wrong one (0.398). Checked Spring AI's actual `SearchRequest`
class (`spring-ai-vector-store-1.1.6-sources.jar`): it has a `similarityThreshold(double)`
builder method, defaulting to `SIMILARITY_THRESHOLD_ACCEPT_ALL` (0.0) unless set.
`VectorStoreArticleSearchAdapter.findSimilar()` only calls `.topK(topK)` — never
`.similarityThreshold(...)` — so both RAG consumers run on Spring AI's "accept
everything" default. If a topic has nothing genuinely relevant in the vector store, the
app still returns the `topK` nearest neighbors and feeds them to Claude as "context,"
indistinguishable in code from the lesson's confident 0.983 match. Logged as item #6 in
`CLAUDE.local.md`'s chunking/RAG ToDo — add a tuned `.similarityThreshold(...)` (start
around 0.7, validate empirically) to both call sites.

---

## Implementing the RAG Flow (Lesson 36)

The hands-on counterpart to "The Full RAG Flow" above — same five steps, now as runnable
code against a sample `report.md`: `chunk_by_section()` → `generate_embedding()` (batch) →
`store.add_vector(embedding, {"content": chunk})` → embed the query → `store.search(query,
k)` → cosine distance, lower = more similar.

### The one new detail not already covered: chunking strategy used
`chunk_by_section()` splits the sample document by its section headers — structure-based
chunking, the category this app's own notes (see "Text Chunking Strategies" above) already
flagged as **not implemented** despite `.md` being an offered Document Library upload type
(`PlainTextParser` treats `.md` identically to raw `.txt`). The lesson's own example data
is a Markdown report with clean `##` section headers — literally the shape the earlier
notes said would be "a near-zero-cost, directly-applicable win for Markdown specifically."
Nothing new to conclude here beyond what was already logged in `CLAUDE.local.md` item #5 —
just confirms the course itself treats structure-based chunking as the default for
well-formatted Markdown, not an advanced technique.

### Everything else in this lesson was already mapped
Batch embedding generation, storing original text alongside the vector, and cosine-distance
scoring are all already covered 1:1 by the "The Full RAG Flow" section above
(`vectorStore.add(documents)` batches; Spring AI's `Document` stores text + metadata next to
the embedding; pgvector's cosine-distance operator is Spring AI's unconfigured default). No
gap found that wasn't already on record.

### Forward pointer — next lesson is BM25 lexical search
The lesson closes with its own admission: *"the basic implementation works for simple cases
but can fall short in others"* — and the next lesson is BM25 (keyword/lexical search), i.e.
the course is about to teach hybrid search. That lines up directly with two things already
on record: (1) `findSimilar()` has no `.similarityThreshold(...)` (pure "accept everything"
vector search, logged in CLAUDE.local.md item #6), and (2) the CCAR-P cert guide's own RAG
table names hybrid search as the correct strategy for "exact codes, names, error strings" —
a case this app's pure-embedding search handles worse than it should. Worth treating the
next lesson as directly actionable rather than 101 review, once reached.

---

## A Multi-Index RAG Pipeline (Lesson 38) — implemented in this app, same session

Course content: a `Retriever` class wraps an arbitrary number of `SearchIndex`-shaped
backends (`*indexes: SearchIndex`, N-ary), forwards each query to all of them, and merges
their rankings via Reciprocal Rank Fusion — `RRF_score(d) = Σ(1/(k + rank_i(d)))`, k=60
default (k=1 only in their worked example, to keep the arithmetic legible on the page).
Their worked example searches for an exact incident ID, `"INC-2023-Q4-011"`: vector-only
search ranks a topically-similar-but-wrong section above the section actually containing
the code; the BM25/lexical leg's exact-token match pulls the right section back up once
merged.

### Built the real fix the same day, before reading this lesson
The gap this lesson teaches — pure embedding search has no exact-match guarantee and can
rank a semantically-similar wrong answer above the lexically-correct one — is the exact
concern raised about this app's own RAG path (`VectorStoreArticleSearchAdapter`, pure
pgvector, no lexical leg). Fixed directly in production code this session, not as a course
exercise:

- `NewsArticleRepository.searchArticleIdsByFullText()` — new native query, Postgres
  `to_tsvector`/`ts_rank` over title + body (computed on the fly, no stored column or GIN
  index yet — fine at current article volume).
- `VectorStoreArticleSearchAdapter.findSimilar()` — now runs the pgvector leg and the new
  full-text leg in parallel, merges with RRF (`RRF_K = 60`, matching the course's real
  default, not its simplified k=1 example), returns the fused top-K. Zero interface or
  caller changes — `AiSearchService` and `NewsletterService` both call the same
  `ArticleSearchPort.findSimilar()` signature, unaware the implementation is now hybrid.
- Candidate pool widened to `max(topK * 3, 20)` per leg before fusion, since RRF needs a
  wider pool than the final result size to have enough signal to re-rank from.

### Where the real implementation deliberately diverges from the lesson
The course's `Retriever` is a generic N-ary wrapper (`*indexes: SearchIndex`) designed for
an open set of pluggable search backends. This app only ever has two legs — pgvector and
Postgres full-text — so the fusion logic lives directly inside
`VectorStoreArticleSearchAdapter` rather than behind a new generic `Retriever` abstraction.
Matched the algorithm (RRF, same constant), not the class shape — a third search backend
has never been a requirement here, and building for one would be exactly the kind of
premature abstraction this project's conventions warn against.

### Tests
Added 5 new cases to `VectorStoreArticleSearchAdapterTest` (full-text-only match, full-text
leg throwing without failing the whole search, an ID present in both legs not duplicating,
both legs empty, result truncated to the caller's `topK`) and updated 2 existing ones for
the new widened-candidate-pool request shape. One real bug caught by the first test run:
an `UnnecessaryStubbingException` on the truncation test — RRF truncates to `topK` *before*
resolving IDs against the DB, so the lowest-ranked of three candidates was never looked up,
and its `findById` stub was dead code. Fixed by removing that stub rather than loosening
Mockito's strictness. 15/15 passing after the fix.
