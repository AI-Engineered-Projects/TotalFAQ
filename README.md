# TotalFAQ

A **Retrieval-Augmented Generation (RAG)** service built with **Spring Boot 4** and **Spring AI** that answers trading and investment FAQs by grounding LLM responses in your own documents. Upload PDFs, ingest them into a PostgreSQL + pgvector vector store, and query the service to get accurate, context-aware answers powered by OpenAI GPT-4.

---

## Table of Contents

- [Architecture Overview](#architecture-overview)
- [Tech Stack](#tech-stack)
- [Prerequisites](#prerequisites)
- [Setup](#setup)
  - [1. PostgreSQL with pgvector](#1-postgresql-with-pgvector)
  - [2. OpenAI API Key](#2-openai-api-key)
  - [3. Build & Run](#3-build--run)
- [Configuration](#configuration)
- [API Reference](#api-reference)
  - [1. Ingest Documents](#1-ingest-documents)
  - [2. Query — Vector Store RAG](#2-query--vector-store-rag)
- [Prompt Template](#prompt-template)
- [Project Structure](#project-structure)
- [How It Works](#how-it-works)
- [Customization](#customization)
- [License](#license)

---

## Architecture Overview

```
┌──────────┐  PDF file   ┌───────────────────┐  embeddings  ┌─────────────────┐
│  Client  │ ──────────► │  Ingestion API    │ ───────────► │  PgVector Store │
└──────────┘             │  /api/v1/files/   │              │  (PostgreSQL)   │
                         │  ingest           │              └────────┬────────┘
                         └───────────────────┘                       │
                                                                     │ similarity search
┌──────────┐  question   ┌───────────────────┐                      │
│  Client  │ ──────────► │  TotalFaq API     │ ◄────────────────────┘
└──────────┘             │  /api/v1/totalFaq │
                         └────────┬──────────┘
                                  │ prompt + retrieved context
                                  ▼
                         ┌───────────────────┐
                         │   OpenAI GPT-4    │
                         └───────────────────┘
```

1. **Ingest** — Upload a PDF. It is parsed into chunks and stored as vector embeddings in PostgreSQL with pgvector.
2. **Query** — Send a natural-language question. The service performs a similarity search against stored embeddings, retrieves the most relevant chunks, and feeds them to the LLM to generate a grounded answer.

---

## Tech Stack

| Component | Technology |
|---|---|
| Framework | Spring Boot 4.0.3 |
| AI Framework | Spring AI 2.0.0-M2 |
| LLM Provider | OpenAI (GPT-4) |
| Embeddings | OpenAI Embeddings |
| Vector Store | PostgreSQL + pgvector |
| PDF Parsing | Spring AI PDF Document Reader, Apache Tika |
| Build Tool | Gradle (Groovy DSL) |
| Java Version | 21 |

---

## Prerequisites

- **Java 21** (or later)
- **PostgreSQL 15+** with the [pgvector](https://github.com/pgvector/pgvector) extension installed
- **OpenAI API key** with access to the GPT-4 model

---

## Setup

### 1. PostgreSQL with pgvector

Create a database named `docs` and enable the pgvector extension:

```sql
CREATE DATABASE docs;
\c docs
CREATE EXTENSION IF NOT EXISTS vector;
```

> The default connection expects PostgreSQL at `localhost:5432` with username `admin` and password `password`. Adjust in `application.yml` if needed.

### 2. OpenAI API Key

Export your API key as an environment variable:

```bash
export OPENAI_API_KEY=sk-your-api-key-here
```

### 3. Build & Run

```bash
# Clone the repository
git clone <repository-url>
cd totalfaq

# Build the project
./gradlew build

# Run the application
./gradlew bootRun
```

The service starts on **port 8081** with context path `/totalfaq`:

```
http://localhost:8081/totalfaq
```

---

## Configuration

All configuration lives in `src/main/resources/application.yml`:

| Property | Default | Description |
|---|---|---|
| `server.port` | `8081` | HTTP server port |
| `server.servlet.context-path` | `/totalfaq` | Base URL path for all endpoints |
| `spring.ai.openai.api-key` | `${OPENAI_API_KEY}` | OpenAI API key (from env var) |
| `spring.ai.openai.chat.options.model` | `gpt-4` | OpenAI chat model |
| `spring.ai.openai.chat.options.temperature` | `0.7` | LLM sampling temperature |
| `spring.ai.openai.chat.options.max_completion_tokens` | `2000` | Max tokens in LLM response |
| `spring.datasource.url` | `jdbc:postgresql://localhost:5432/docs` | PostgreSQL JDBC URL |
| `spring.datasource.username` | `admin` | Database username |
| `spring.datasource.password` | `password` | Database password |
| `spring.servlet.multipart.max-file-size` | `10MB` | Maximum upload file size |
| `ingestion.enabled` | `false` | Enable/disable auto-ingestion on startup |

---

## API Reference

### 1. Ingest Documents

Upload a PDF to parse and store its contents as vector embeddings in the database.

**Endpoint:** `POST /totalfaq/api/v1/files/ingest`

**Content-Type:** `multipart/form-data`

| Parameter | Type | Required | Description |
|---|---|---|---|
| `file` | file | Yes | The PDF document to ingest |
| `ingestType` | string | Yes | Parsing strategy: `page` or `paragraph` |

**Ingest Types:**

- `page` — Splits the PDF by page. Recommended for web-saved or browser-printed PDFs (e.g. Fidelity FAQ pages).
- `paragraph` — Splits the PDF by paragraph. Requires the PDF to have embedded outline/bookmark structure.

**Example (cURL):**

```bash
curl -X POST http://localhost:8081/totalfaq/api/v1/files/ingest \
  -F "file=@/path/to/Trading_FAQ.pdf" \
  -F "ingestType=page"
```

**Responses:**

| Status | Body |
|---|---|
| `200 OK` | `File ingested successfully` |
| `500 Internal Server Error` | `Failed to process the file.` |

---

### 2. Query — Vector Store RAG

Answer a natural-language question using context retrieved from ingested documents.

**Endpoint:** `POST /totalfaq/api/v1/totalFaq`

**Content-Type:** `application/json`

**Request Body:**

```json
{
  "prompt": "How can a customer residing outside of United States trade in Fidelity?"
}
```

| Field | Type | Required | Description |
|---|---|---|---|
| `prompt` | string | Yes | The question to ask (must not be blank) |

**Response (context found):**

```json
{
  "response": "Fidelity does not open accounts for new customers residing outside the United States..."
}
```

**Response (no relevant context):**

```json
{
  "response": "Sorry, I couldn't find relevant information to answer your question."
}
```

**How it works:**

1. Runs a similarity search on the vector store using the question as the query.
2. Filters results with similarity score > **0.8** and takes the top **2** matches.
3. Passes the matched context into the `RAG-QA-Prompt.st` template.
4. Sends the assembled prompt to GPT-4 and returns the answer.
5. If no documents score above the threshold, returns a fallback message instead of calling the LLM.

---

## Prompt Template

Located at `src/main/resources/prompt-templates/RAG-QA-Prompt.st`:

```
You are a helpful assistant who is aware of Trading rules and brokerage account
details. Use only the information provided in the context below to answer the
user's question. If the answer is not contained in the context, respond with
"I don't know."

Context:
​```
{context}
​```
Question: {input}
Answer:
```

The template enforces **grounded responses** — the LLM only uses the provided retrieved context. The `Answer:` suffix at the end is critical: it signals to the model to begin completing an answer rather than re-evaluating instructions, which prevents it from falling back to "I don't know" even when context is present.

---

## Project Structure

```
totalfaq/
├── build.gradle                               # Gradle build config
├── settings.gradle                            # Project name
├── gradlew / gradlew.bat                      # Gradle wrapper scripts
├── LICENSE                                    # Proprietary license
├── src/
│   ├── main/
│   │   ├── java/com/ai/engineered/totalfaq/
│   │   │   ├── TotalFaqApplication.java       # Spring Boot entry point
│   │   │   ├── config/
│   │   │   │   └── VectorStoreConfig.java     # PgVector store bean (table: ragdocs)
│   │   │   ├── controller/
│   │   │   │   ├── TotalFaqController.java    # POST /api/v1/totalFaq — RAG query
│   │   │   │   └── IngestionController.java   # POST /api/v1/files/ingest — file upload
│   │   │   ├── dtos/
│   │   │   │   ├── TotalFaqRequest.java       # Request record: { prompt }
│   │   │   │   └── TotalFaqResponse.java      # Response record: { response }
│   │   │   ├── service/
│   │   │   │   ├── TotalFaqService.java       # RAG logic: vector search + prompt + LLM
│   │   │   │   └── IngestionService.java      # PDF parsing and vector storage
│   │   │   └── utils/
│   │   │       └── RagUtiils.java             # File extension helper
│   │   └── resources/
│   │       ├── application.yml                # App configuration
│   │       └── prompt-templates/
│   │           └── RAG-QA-Prompt.st           # RAG prompt template
│   └── test/
│       └── java/.../TotalFaqApplicationTests.java
```

---

## How It Works

### Document Ingestion Flow

1. A PDF is uploaded via `POST /api/v1/files/ingest` with an `ingestType` parameter.
2. `IngestionController` reads the file bytes and delegates to `IngestionService`.
3. `IngestionService` routes to the appropriate PDF reader based on `ingestType`:
   - `page` → `PagePdfDocumentReader` — one chunk per page
   - `paragraph` → `ParagraphPdfDocumentReader` — one chunk per paragraph
4. Parsed chunks are sent to `qaVectorStore` (PgVector), which calls the **OpenAI Embedding model** to produce vectors and stores them in the `ragdocs` PostgreSQL table.

### Query Flow

1. A question is posted to `POST /api/v1/totalFaq`.
2. `TotalFaqService.retrieveAnswer()` calls `vectorStore.similaritySearch()` with the question.
3. Results are filtered by score (`> 0.8`) and limited to the top 2 matching chunks.
4. Matched text is injected into `RAG-QA-Prompt.st` as `{context}`, with the question as `{input}`.
5. The assembled prompt is sent to **GPT-4** via Spring AI's `ChatClient`.
6. The LLM response is wrapped in a `TotalFaqResponse` and returned to the caller.

---

## Customization

### Adjusting Similarity Threshold

In `TotalFaqService.java`, tune the score filter and result limit to match your documents:

```java
.filter(result -> result.getScore() > 0.8)  // lower (e.g. 0.5) for FAQ-style PDFs
.limit(2)                                    // increase for more retrieved context
```

> **Note:** Browser-saved or web-scraped PDFs typically produce scores in the `0.5–0.75` range. Lower the threshold if you are getting "no relevant context found" despite having the data ingested.

### Changing the LLM Model

Update the `model` property in `application.yml` to any supported OpenAI model:

```yaml
spring:
  ai:
    openai:
      chat:
        options:
          model: gpt-4  # or gpt-4o, gpt-4o-mini, etc.
```

### Temperature Guide for RAG

Temperature controls how strictly the LLM follows the retrieved context. For RAG applications, **lower is better**:

| Temperature | Behavior | Suitable for |
|---|---|---|
| `0.0` | Fully deterministic — strictly extracts only what is in the context | Exact Q&A, compliance, high-precision extraction |
| `0.3 – 0.5` | Mostly grounded — minor fluency improvement, still context-faithful | FAQ answering, support bots |
| `0.7` | Balanced — handles paraphrased questions well, stays grounded | General RAG Q&A ✅ |
| `1.0` | Too creative — may disregard context and return "I don't know" for valid questions | Not recommended for RAG |

Update in `application.yml`:

```yaml
spring:
  ai:
    openai:
      chat:
        options:
          temperature: 0.7  # adjust between 0.0–0.7 based on your use case
```

### Custom Vector Store Table

Change the table name in `VectorStoreConfig.java`:

```java
.vectorTableName("ragdocs")  // rename as needed
```

---

## License

This project is **proprietary software**. You may view the source code for personal, educational, and non-commercial reference purposes only. Commercial use, redistribution, and derivative works are prohibited without prior written permission.

See the [LICENSE](LICENSE) file for full terms.
