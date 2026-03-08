# GitHub Organization Access Report

A Spring Boot REST API that connects to GitHub and generates a structured report showing **which users have access to which repositories** within a given organization, including their permission level for each repository.

---

## Table of Contents

- [Overview](#overview)
- [Architecture](#architecture)
- [Prerequisites](#prerequisites)
- [Authentication Setup](#authentication-setup)
- [Running the Application](#running-the-application)
- [API Endpoints](#api-endpoints)
- [Example Response](#example-response)
- [Configuration Reference](#configuration-reference)
- [Scale Design](#scale-design)
- [Assumptions & Design Decisions](#assumptions--design-decisions)
- [Running Tests](#running-tests)

---

## Overview

| Feature | Detail |
|---|---|
| Language | Java 17 |
| Framework | Spring Boot 3.2 |
| Build tool | Maven |
| GitHub API | REST v3 (api.github.com) |
| Auth mechanism | Personal Access Token (PAT) |
| Caching | Caffeine (5-minute TTL per org) |
| Concurrency | `CompletableFuture` + bounded thread pool |
| API docs | OpenAPI 3 / Swagger UI |

---

## Architecture

```
┌─────────────────────────────────────────────────┐
│                   HTTP Client                    │
└────────────────────────┬────────────────────────┘
                         │ GET /api/v1/organizations/{org}/access-report
                         ▼
┌─────────────────────────────────────────────────┐
│            AccessReportController                │
└────────────────────────┬────────────────────────┘
                         │
                         ▼
┌─────────────────────────────────────────────────┐
│         AccessReportService  (@Cacheable)        │
│                                                  │
│  1. fetch repositories  (sequential, paginated)  │
│  2. fetch collaborators (parallel, paginated)    │
│  3. aggregate: user → [repo + permission]        │
│  4. sort & return                                │
└────────────────────────┬────────────────────────┘
                         │
           ┌─────────────┴────────────────┐
           ▼                              ▼
┌───────────────────┐          ┌──────────────────────┐
│  GithubApiService │          │    Caffeine Cache     │
│                   │          │  (per-org, 5-min TTL) │
│  CompletableFuture│          └──────────────────────┘
│  per repository   │
└─────────┬─────────┘
          │  (thread pool: up to 20 concurrent)
          ▼
┌─────────────────────────────────────────────────┐
│               GithubClient                       │
│  RestClient → api.github.com                     │
│  Pagination: ?per_page=100&page=N                │
│  Auth: Bearer <GITHUB_TOKEN>                     │
└─────────────────────────────────────────────────┘
```

---

## Prerequisites

| Requirement | Version |
|---|---|
| Java | 17+ |
| Maven | 3.8+ |
| Docker | 20+ (optional) |
| GitHub Personal Access Token | See below |

---

## Authentication Setup

This service authenticates with GitHub using a **Personal Access Token (PAT)**.

### Required token scopes

| Scope | Purpose |
|---|---|
| `repo` | Read private repositories and their collaborators |
| `read:org` | List organization repositories and members |

### Creating a PAT

1. Go to **GitHub → Settings → Developer settings → Personal access tokens → Tokens (classic)**
2. Click **Generate new token (classic)**
3. Select scopes: `repo` and `read:org`
4. Copy the generated token

> **Note:** For organizations with SSO enabled, you must also **authorize** the token for that organization after creation.

### Providing the token

```bash
export GITHUB_TOKEN=ghp_yourTokenHere
```

The application will **refuse to start** if `GITHUB_TOKEN` is not set or is blank.

---

## Running the Application

### Option A – Local with Maven

```bash
# 1. Clone the repository
git clone https://github.com/Anujyadav911/github-org-access-report.git
cd github-org-access-report

# 2. Set your GitHub token
export GITHUB_TOKEN=ghp_yourTokenHere

# 3. Build and run
./mvnw spring-boot:run
```

The server starts on **http://localhost:8080**.

### Option B – Docker

```bash
# Build the image
docker build -t github-org-access-report .

# Run
docker run -p 8080:8080 -e GITHUB_TOKEN=ghp_yourTokenHere github-org-access-report
```

### Option C – Docker Compose

```bash
# Copy the example env file and fill in your token
cp .env.example .env
# Edit .env: set GITHUB_TOKEN=ghp_yourTokenHere

docker compose up
```

---

## API Endpoints

### 1. Get Access Report

Returns the access report for the given organization. Results are **cached for 5 minutes**.

```
GET /api/v1/organizations/{orgName}/access-report
```

**Example:**

```bash
curl http://localhost:8080/api/v1/organizations/octocat/access-report
```

**Response:** `200 OK` — see [Example Response](#example-response) below.

---

### 2. Refresh Access Report

Evicts the cache for the given organization and returns freshly fetched data.

```
POST /api/v1/organizations/{orgName}/access-report/refresh
```

**Example:**

```bash
curl -X POST http://localhost:8080/api/v1/organizations/octocat/access-report/refresh
```

---

### Additional endpoints

| Endpoint | Description |
|---|---|
| `GET /swagger-ui.html` | Interactive API documentation (Swagger UI) |
| `GET /api-docs` | OpenAPI 3 JSON spec |
| `GET /actuator/health` | Application health check |
| `GET /actuator/caches` | Inspect current cache state |
| `GET /actuator/metrics` | Application metrics |

---

## Example Response

```json
{
  "success": true,
  "data": {
    "organization": "my-company",
    "generated_at": "2024-03-08T09:15:00Z",
    "total_repositories": 2,
    "total_users": 2,
    "users": [
      {
        "username": "alice",
        "repository_count": 2,
        "repositories": [
          {
            "name": "api-gateway",
            "full_name": "my-company/api-gateway",
            "private_repo": true,
            "archived": false,
            "visibility": "private",
            "permission": "admin",
            "html_url": "https://github.com/my-company/api-gateway"
          },
          {
            "name": "frontend",
            "full_name": "my-company/frontend",
            "private_repo": false,
            "archived": false,
            "visibility": "public",
            "permission": "admin",
            "html_url": "https://github.com/my-company/frontend"
          }
        ]
      },
      {
        "username": "bob",
        "repository_count": 1,
        "repositories": [
          {
            "name": "frontend",
            "full_name": "my-company/frontend",
            "private_repo": false,
            "archived": false,
            "visibility": "public",
            "permission": "write",
            "html_url": "https://github.com/my-company/frontend"
          }
        ]
      }
    ]
  },
  "timestamp": "2024-03-08T09:15:00.456Z"
}
```

### Permission levels

| Value | Description |
|---|---|
| `admin` | Full access including settings and deletion |
| `maintain` | Manage releases, issues, PRs (no destructive actions) |
| `write` | Push code, manage issues and PRs |
| `triage` | Manage issues and PRs (no write) |
| `read` | Clone and view only |

### Error response format

```json
{
  "status": 404,
  "error": "Not Found",
  "message": "GitHub organization or resource not found: 'unknown-org'",
  "path": "/api/v1/organizations/unknown-org/access-report",
  "timestamp": "2024-03-08T09:15:00Z"
}
```

---

## Configuration Reference

All settings can be overridden via environment variables or in `application.yml`.

| Property | Env variable | Default | Description |
|---|---|---|---|
| `github.token` | `GITHUB_TOKEN` | *(required)* | GitHub Personal Access Token |
| `github.api.base-url` | – | `https://api.github.com` | GitHub API base URL |
| `github.api.timeout-seconds` | – | `30` | HTTP request timeout (seconds) |
| `github.api.max-concurrent-requests` | – | `20` | Parallel collaborator-fetch threads |
| `github.api.per-page` | – | `100` | Items per page (GitHub max is 100) |
| `server.port` | `SERVER_PORT` | `8080` | HTTP listening port |

---

## Scale Design

The application is designed to efficiently handle **100+ repositories** and **1000+ users**.

### Parallel repository collaborator fetching

Fetching collaborators sequentially for 100 repositories (each taking ~300 ms) would take **30+ seconds**. Instead, the application submits one `CompletableFuture` per repository to a **bounded thread pool** (default: 20 concurrent threads):

```
100 repos × 300ms (sequential)         = 30,000 ms  ❌
100 repos ÷ 20 threads × 300ms/batch  =  1,500 ms  ✅
```

### Automatic pagination

Both the repository list and each collaborator list are paginated with `?per_page=100&page=N`. All pages are fetched transparently before returning results.

### In-memory caching

Report results are cached per organization using **Caffeine** with a 5-minute TTL. Repeated calls for the same org within the window cost zero GitHub API requests.

### Partial-failure tolerance

If collaborator fetching fails for a single repository (e.g., insufficient permissions), that repository is skipped and a warning is logged. The overall report still succeeds with partial data.

---

## Assumptions & Design Decisions

| Decision | Rationale |
|---|---|
| **PAT authentication** | Simpler setup; GitHub Apps are preferred for multi-tenant production deployments |
| **Synchronous REST with `CompletableFuture`** | Meets performance goals without the complexity of a reactive stack |
| **`/collaborators?affiliation=all`** | Returns all users with any level of access (direct, team, outside collaborators) – most complete view |
| **`type=all` for org repos** | Includes `public`, `private`, and `internal` repositories |
| **5-minute cache TTL** | Balances data freshness vs. GitHub API rate limit consumption |
| **Alphabetical ordering** | Users and repositories within each user are sorted for deterministic, readable output |
| **Partial results on timeout** | A 10-minute global timeout protects against extremely large orgs |
| **Non-admin repos skipped with warning** | Token may lack admin access to some repos; empty collaborators returned rather than an error |
| **Global `snake_case` JSON** | `spring.jackson.property-naming-strategy=SNAKE_CASE` applied globally – no per-field annotations needed on DTOs |

---

## Running Tests

```bash
./mvnw test
```

| Test class | What it covers |
|---|---|
| `AccessReportServiceTest` | Aggregation logic, sorting, edge cases (mock `GithubApiService`) |
| `PermissionUtilsTest` | Permission resolution from `role_name` and permission flags (parameterized) |
