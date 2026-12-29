# MES Bank Assistant (Spring Boot + Claude API)

A demo FAQ assistant for **MES Bank**, a fictional bank. It answers customer questions **only from the bank's own documents**, can look up a (mock) account balance with a tool, and writes an audit record for every answer.

Built with Java 21, Spring Boot 3.3 and the Claude Messages API (default model: `claude-haiku-4-5`).

> This is a learning and portfolio project. All bank data, balances, phone numbers and e-mail addresses are made up.

## What it demonstrates

- **Calling the Claude API from Java** with `RestClient`: timeouts, retries with exponential backoff (rate limits, server errors, network errors), and logging of latency and token usage for every call
- **RAG (retrieval-augmented generation):** a small keyword search over the documents in `src/main/resources/bank-docs/`. The best passages are added to the prompt, and the answer names its source file
- **Tool use (function calling):** Claude can call `get_balance`. The application runs the tool and returns the result to Claude
- **Guardrails in the system prompt:** answer only from the documents, refuse off-topic questions, never ask for PINs or passwords, give no investment, legal or tax advice
- **Audit log:** every question and answer is written to `logs/audit.jsonl` with sources, tools, tokens and latency. Card-number-like digit sequences are masked as `****`
- **Clickable follow-up options:** bullet lists in answers become buttons that ask the next question
- **Evaluation set** with a runner that prints pass/fail, token use and average latency
- **Unit tests** with a fake Claude, so they run without a network or an API key

## How it works

```
Browser  ->  POST /api/chat  ->  ChatService
                                   |-- DocumentStore: find the best passages (retrieval)
                                   |-- ClaudeClient: send question + passages + tool list to Claude
                                   |-- BankTools: run get_balance if Claude asks for it
                                   '-- AuditLog: write one JSON line per answer
```

Only the plain questions and answers are kept as conversation history (trimmed to the last 12 messages), so the history stays small and cheap.

## Project structure

```
src/main/java/com/saranya/chatbot/
  client/    ClaudeClient (HTTP, retries, logging), ClaudeApi, ClaudeReply, ChatMessage, ToolCall
  bank/      DocumentStore (search), BankTools (get_balance), AuditLog, BankConfig, EvalRunner
  service/   ChatService (retrieval + tool loop + audit), ChatResponse
  web/       ChatController (REST API), ApiExceptionHandler
  config/    AnthropicProperties
src/main/resources/
  bank-docs/ fees.txt, cards.txt, loans.txt, security.txt, contact.txt
  static/    index.html (chat page), favicon.svg
  eval-questions.txt, application.yml
src/test/    unit tests (13 tests)
```

## Requirements

- Java 21
- Maven (or IntelliJ IDEA, which includes it)
- An Anthropic API key with some credit (https://console.anthropic.com). The demo needs very little: well under a dollar for hundreds of questions

## Run

**Never write your API key in a file or commit it.** Set it as an environment variable.

### With IntelliJ IDEA

1. Open the project folder (**File > Open**, choose the folder that contains `pom.xml`).
2. Right-click `ChatbotApplication` > **Modify Run Configuration...**
3. In **Environment variables** enter:
   `ANTHROPIC_API_KEY=your-key`
   If port 8080 is already in use, add `;SERVER_PORT=8081`.
4. Run the application and open http://localhost:8080 (or http://localhost:8081 if you changed the port).

### With Maven (PowerShell)

```
$env:ANTHROPIC_API_KEY="your-key"
mvn spring-boot:run
```

On macOS or Linux use `export ANTHROPIC_API_KEY=your-key`.

### Settings

| Environment variable | Default | Meaning |
|---|---|---|
| `ANTHROPIC_API_KEY` | none (required) | Your API key |
| `ANTHROPIC_MODEL` | `claude-haiku-4-5-20251001` | Claude model |
| `SERVER_PORT` | `8080` | Web server port |
| `BANK_AUDIT_FILE` | `logs/audit.jsonl` | Audit log location |
| `BANK_EVAL` | `false` | `true` runs the evaluation at startup and then exits |

Other limits (answer length, history size, timeout, retries) are in `src/main/resources/application.yml`.

## Try it

- What does it cost to replace a lost card?
- What is the balance of ACC-1001? (demo accounts: ACC-1001, ACC-1002)
- How can I contact customer service?
- What is the weather tomorrow? (it should refuse and offer next steps)
- My card number is 4111 1111 1111 1111 (check `logs/audit.jsonl`: the number is stored as `****`)

## REST API

| Method | Path | Body | Result |
|---|---|---|---|
| POST | `/api/chat` | `{"sessionId": "optional", "message": "..."}` | `reply`, `sessionId`, `sources`, `toolsUsed`, `inputTokens`, `outputTokens`, `latencyMs` |
| DELETE | `/api/chat/{sessionId}` | none | clears that conversation |

Errors are returned as JSON with an `error` message (for example, `502` when the Claude API fails and `503` when the key is missing).

## Tests

```
mvn test
```

13 unit tests cover the document search, the balance tool, the audit log (including card-number masking), and the chat service with a fake Claude (prompt content, tool loop, history trimming, failure handling, audit records).

## Evaluation

The evaluation set (`src/main/resources/eval-questions.txt`) has questions about fees, cards, loans, security, contact details, an account balance (tool call), and one off-topic question (refusal, checked by hand).

To run it, set `BANK_EVAL=true`. The app asks each question, checks that the answer contains the expected facts, and prints a summary.

**Result with claude-haiku-4-5:** 9 of 9 checked questions passed. Average latency about 1.3 s per answer, roughly 990 input and 70 output tokens per question.

## Limitations

- Sample data only. Not for real customers or real money.
- Search is keyword based, not embeddings or a vector database.
- Conversations are kept in memory and are lost when the app restarts.
- No user login. The chat page is open to anyone who can reach it, so do not expose it publicly with a real API key.
- Only digit sequences (card-number-like) are masked in the audit log, not names or other personal data.
- The evaluation set is small (10 questions) and checks keywords, not full answer quality.

## Possible next steps

- Embedding-based retrieval
- Streaming answers
- Docker image and a CI pipeline for the tests
- Prompt-injection test cases in the evaluation set