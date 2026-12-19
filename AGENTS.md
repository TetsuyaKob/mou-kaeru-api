# Repository Agent Instructions

## 1. Repository Scope

This repository is the backend repository for the home-return notification application.

- Language and framework: Kotlin and Spring Boot
- Database: Neon PostgreSQL
- Temporary data: Redis
- Async processing: Google Cloud Pub/Sub
- Runtime: Google Cloud Run
- Authentication: LINE Login and JWT
- Notification: LINE Messaging API
- Route search: Google Routes API
- Secret and key management: Google Cloud Secret Manager and Google Cloud KMS

Do not manage DB-only formal design or Flutter-only UI design in this repository.

- Database repository: table definitions, ER diagrams, DDL, migrations
- Flutter repository: screens, navigation, local data, UI
- This repository: backend API, server processing, external service integration, API contracts, DB access responsibilities

## 2. Source of Truth

Read the relevant documents before making changes.

- `docs/README.md`
- `docs/requirements/backend-requirements.md`
- `docs/architecture/basic-design.md`
- `docs/architecture/detailed-design.md`
- `docs/api/api-overview.md`
- `docs/database-integration/`
- `docs/external-services/`
- `docs/security/`
- `docs/decisions/architecture-decision-records.md`

Do not treat text labeled `未決`, `未確定`, `ドラフト`, or `未作成` as an approved decision.

When implementation details conflict with design documents, stop and report the conflict. Do not silently choose an incompatible implementation.

DB schema changes must be coordinated with the DB repository. Do not create formal table definitions, ER diagrams, or migrations here unless the user explicitly requests them.

## 3. Documentation Rules

- Write design and specification documents in Markdown.
- Keep documents in `docs/`.
- Use plain Markdown and tables as the default.
- Mermaid diagrams are optional, not required.
- Do not add diagrams when simple text or tables communicate the design clearly.
- Do not create test policy or test strategy documents unless explicitly requested.
- Do not create `docs/operations/` documents unless explicitly requested.
- Keep unspecified items in a clearly labeled unresolved section.
- Update related documents when API contracts, external integrations, data retention, security, or architecture decisions change.
- Use Japanese for design documents unless the user explicitly requests another language.

## 4. Implementation Rules

- Prefer small, complete, surgical changes.
- Follow existing package, naming, configuration, and logging patterns.
- Add or update validation only for the requested behavior.
- Do not introduce a framework or library when the existing code is sufficient.
- Do not add database, Redis, Pub/Sub, LINE, or Google API calls without corresponding interfaces or ports.
- Do not create distributed transactions across PostgreSQL, Redis, and Pub/Sub.
- Preserve idempotency and ownership checks for invitations, refresh tokens, webhooks, send jobs, retries, and account deletion.
- Do not store home-return message text, coordinates, home location, arrival plans, or send history in PostgreSQL.
- Redis is temporary storage. Do not add Redis persistence or backup.
- Redis loss or outage must not be presented as recoverable by the backend.
- Do not silently infer Redis ACK, NACK, DLQ, retry, or fallback behavior; unresolved behavior must be documented.

## 5. Security Rules

- Never commit credentials, API keys, tokens, passwords, private keys, or Secret Manager values.
- Use environment variables or Google Cloud Secret Manager for secrets.
- Do not log authorization codes, ID tokens, access tokens, refresh tokens, PKCE values, invitation tokens, message text, coordinates, or LINE user IDs.
- Use HTTPS/TLS and verify certificates.
- Apply authentication and authorization by resource ownership and recipient relationships.
- Do not expose internal SQL, external API responses, exception details, or secret values in API error responses.
- Use RFC 9457 Problem Details for API errors.
- Critical and High vulnerabilities are release blockers unless an explicit exception is recorded.
- Run targeted secret or vulnerability checks when dependencies or security-sensitive files change.

## 6. Testing and Verification

When code exists:

- Run the smallest relevant test or build command.
- Run the repository's documented test command for broader changes.
- Report exact commands and results when validation is requested.
- Do not claim tests passed unless they were actually run.
- Do not add test documents until explicitly requested.

For documentation-only changes:

- Run `git diff --check`.
- Verify local Markdown links.
- Do not use or invent Mermaid rendering unless explicitly requested.

## 7. Git and Branch Rules

- Base normal feature work on `develop`.
- Never commit directly to `main` or `develop`.
- Use `feature/*` for normal work.
- Use `release/*` for releases and `hotfix/*` for production fixes.
- Merge protected branches through Pull Requests.
- Commit messages must be in English and must not contain Gitmoji.
- PR titles may be in Japanese and may use Gitmoji when explicitly requested.
- Include the required Co-authored-by trailer in commits created by GitHub Copilot.

The repository Pull Request template is `.github/PULL_REQUEST_TEMPLATE.md`.

## 8. Change Workflow

Before editing:

1. Inspect the branch and worktree.
2. Read relevant existing design documents and code.
3. Identify explicit requirements and unresolved items.
4. Use the smallest coherent set of changes.

Before finishing:

1. Check `git diff --check`.
2. Verify local Markdown links for documentation changes.
3. Run the smallest relevant build or test command for code changes.
4. Summarize changed files and unresolved assumptions.
5. Do not commit or create a PR unless the user explicitly requests it, except for a workflow that has already been approved.
