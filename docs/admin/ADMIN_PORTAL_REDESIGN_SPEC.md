# Tusome CBE Admin Portal Redesign Specification

**Status:** Specification and backend coverage audit  
**Baseline:** `main` at `3749df2c36a070fca24ee10ea9a68338e5d806e1`  
**Work branch:** `admin/portal-redesign-spec-2026-12`  
**Scope:** Android/Kotlin Multiplatform administration experience and the backend capabilities it requires.

## 1. Goals

Replace the current single, vertically-scrolling diagnostic dashboard with a professional, task-oriented administration console. The redesign must be useful on phones and tablets, support accessible layouts, and remain grounded in authenticated production data.

The portal is an operational interface, not a source of truth. PostgreSQL and the authenticated backend remain authoritative. No fabricated/sample records, inferred success states, or optimistic claims of completed server actions are permitted.

## 2. Navigation and information architecture

Use a persistent navigation rail on wider layouts and a compact navigation drawer/bottom navigation pattern on narrow layouts. Keep the top app bar consistent, with page title, refresh where relevant, current administrator identity, and sign-out.

1. **Overview** — platform KPIs, service/health status, actionable alerts, recent audit activity.
2. **Curriculum** — approved sources, rights evidence, corpus coverage, publication state, versions and provenance.
3. **Content review** — authored lesson staging queue, lesson preview, canonical hash, review notes, reviewer decision and publication eligibility.
4. **Users** — searchable/filterable account directory, account detail, role and account state.
5. **Guardians & learner links** — consent/link requests and status, with learner privacy controls.
6. **Community** — pending/reported/approved/removed discussion content and moderation history.
7. **Payments & subscriptions** — transaction history, subscription status, reconciliation and provider health.
8. **Security & audit** — administrator access, active sessions, security events, audit search and privileged-action review.
9. **Reports** — account growth, curriculum coverage, usage, payments and exports.
10. **Platform settings** — configurable platform settings and subscription plans, only where backed by explicit APIs and authorization.

Do not show a navigation item as operational until its read endpoints are implemented and authorization-tested. Mark planned capabilities as unavailable, not as empty.

## 3. Current backend capability audit

This is a source-code audit of the baseline commit, not a claim that every route has been exercised in production.

### Present in backend and currently consumed by the Android admin client

| Capability | Backend route | Current client coverage | Notes |
|---|---|---|---|
| Overview totals | `GET /v1/admin/overview` | Yes | Aggregate counts and totals; no time-series trends. |\n| Operational metrics | `GET /v1/admin/metrics` | Not in original dashboard | Database readiness/pool snapshot and aggregate payment states; does not prove gateway connectivity or settlement. |
| User directory | `GET /v1/admin/users` | Yes | Full list; no server-side search/pagination/filter API. |
| Change user role | `POST /v1/admin/users/{userId}/role` | Client method exists | Backend permits LEARNER, TEACHER, GUARDIAN, MODERATOR and ADMIN. Requires stronger privilege boundaries and safeguards. |
| Published curriculum corpus | `GET /v1/admin/corpus` | Yes | Read-only published corpus list. |
| Payment history | `GET /v1/admin/payments` | Yes | Stored transactions, not provider connectivity or reconciliation. |
| Audit history | `GET /v1/admin/audit-logs` | Yes | Current UI shows only ten entries; backend result is recent history. |
| Discussion moderation queue | `GET /v1/admin/moderation/messages?status=pending` | Yes | Backend supports pending, approved, removed and all statuses. |
| Discussion approve/remove | Existing admin moderation action routes | Yes | Must retain server-confirmed refresh and audit trail behaviour. |

### Present in backend but missing from the original admin client/UI

| Capability | Backend route(s) | Required work |
|---|---|---|
| Authored lesson review queue | `GET /v1/admin/authored-lessons/review-queue` | Add typed DTO/client method, queue filters, lesson detail/preview and review workflow. |
| Authored lesson approval | `POST /v1/admin/authored-lessons/{lessonId}/approve` | Add typed request/response and hash-bound approval UI. Approval must use the exact current canonical content hash and reviewer notes. |
| Published authored lessons | `GET /v1/admin/authored-lessons/published` | Add published-content view and provenance details. |
| Curriculum source registry | `GET /v1/admin/curriculum/sources` | Add source registry and rights-evidence status. |
| Register curriculum source | `POST /v1/admin/curriculum/sources` | Add validation and source-registration flow. |
| Approve/deactivate source | `POST /v1/admin/curriculum/sources/{sourceId}/approve`, `POST /v1/admin/curriculum/sources/{sourceId}/deactivate` | Add guarded actions, required reason/evidence and audit visibility. |
| Publish/revoke curriculum | `POST /v1/admin/curriculum/publish`, `POST /v1/admin/curriculum/revoke` | Add only after the UI can display source authorization, review status, content hash and publication consequences. |

### Gaps requiring backend design before the UI can offer the feature

- **Account lifecycle:** no verified admin endpoints for suspend/reactivate, delete, account verification, account detail, account search or pagination were identified. Do not imply these controls exist.
- **Role governance:** role mutation currently allows assigning ADMIN through the same endpoint. Define a separate super-admin-only policy for granting/revoking privileged roles, prevent self-escalation and last-super-admin lockout, and audit before exposing role changes.
- **Guardian oversight:** existing guardian-link endpoints are learner/guardian scoped. There is no confirmed global admin consent-management endpoint. Do not expose private learner/guardian details in a broad admin listing without a documented lawful purpose and strict access controls.
- **Payments:** history is available, but gateway health, webhook delivery/retries, settlement reconciliation, refunds, chargebacks and subscription lifecycle management are not established by the history endpoint. Add provider-specific, authenticated and audited APIs before presenting these as operational tools.
- **Security:** self-service `/v1/auth/sessions` and session revocation are not equivalent to administrator-wide session visibility/revocation. Add a narrowly privileged endpoint only if required, with token secrets never returned.
- **Reports:** no verified aggregate/report export endpoints were identified for growth trends, learning activity or financial reconciliation.
- **Platform settings:** no general settings/feature-flag/plan-management API was identified.
- **System health:** health/readiness endpoints exist, but the overview's `systemHealth` is currently `UNKNOWN`. Do not convert database readiness into a claim that every provider or subsystem is healthy.

## 4. Content review workflow — priority one

The current dashboard omits the authored lesson queue, despite the backend route existing. This is the highest-priority functional gap.

Required flow:

1. Load only server-returned review queue items; show explicit loading, empty, error and retry states.
2. Filter by grade, learning area, review status and source where the API supports it. Until server filtering exists, clearly label any client-side filtering.
3. Open a lesson detail view showing grade, learning area, strand/sub-strand, learning outcomes, lesson sequence, assessment, source/provenance, rights evidence and canonical content hash.
4. Require reviewer identity/role and meaningful review notes where policy requires them.
5. Before approval, verify the displayed content hash still matches the server's current staged record. Submit that exact hash with the approval request.
6. A successful decision is shown only after the server confirms it. Then refresh queue, published list and audit history from the server.
7. On conflict/hash mismatch, do not retry approval automatically. Reload the lesson and require a fresh review.
8. Rejection/return-for-revision must not be simulated. If no backend rejection/return endpoint exists, show the capability as unavailable and record the gap for backend implementation.
9. Approval is not permission to bypass rights-holder authorization, specialist review or KICD provenance rules.

**Curriculum safety rules:** pending lessons remain unavailable to learners. No content may be represented as KICD-approved/aligned without evidence. Grade 8 IRE and Grades 8–9 Pre-Technical Studies remain metadata-only pending written rights-holder authorization. Specialist review requirements for Grade 10 CRE/HRE/IRE remain separate. Preserve the established canonical hash algorithm and verify the exact server hash; never rewrite or normalize lesson content in the UI.

## 5. Roles and authorization model

The visual navigation is not a security boundary. Every privileged backend operation must enforce authorization server-side.

- **ADMIN:** day-to-day operational functions explicitly granted by policy.
- **SUPER_ADMIN:** high-impact account/role governance, platform-wide security and configuration, subject to additional safeguards.
- **MODERATOR:** community moderation only, within assigned scope.
- Other roles must never access admin data through UI navigation or direct API calls.

Before implementing a SUPER_ADMIN role, inspect the existing role model and migration history. Do not invent a new role string in the client alone. Define migration, bootstrap, authorization helper, tests and recovery/last-super-admin protections together.

Every privileged mutation must:
- validate actor and target permissions on the server;
- validate request fields and state transitions;
- use an explicit confirmation for destructive/high-impact actions;
- require a reason where appropriate;
- write an append-only audit event with actor, action, target, timestamp and safe metadata;
- avoid logging passwords, session tokens, OTPs, personal learner data or payment secrets;
- return a server-confirmed result and refresh affected data.

## 6. UI/UX and accessibility requirements

- Use a clear design system: restrained Tusome blue brand accents, neutral surfaces, consistent spacing, typography, iconography and status colours.
- Replace long mixed-content scrolling with dedicated screens and contextual detail views.
- Overview cards should be compact, scannable and actionable; show trends only when backed by time-series data.
- Use tables/list rows with search, filters, sorting and pagination for large datasets; support narrow-screen card layouts.
- Every data view must distinguish loading, empty, stale, partial failure, permission denied and server error states.
- Never turn a failed request into a zero count or an empty-state message.
- Keep timestamps localized for display but preserve UTC/epoch values in data.
- Support TalkBack semantics, minimum touch targets, adequate contrast, scalable text and keyboard navigation where available.
- Confirm sign-out and high-impact actions. Avoid confirmation dialogs for routine navigation.
- Use responsive layouts that work on the user's Android phone and larger tablet/desktop targets supported by Compose Multiplatform.

## 7. Implementation sequence

**Phase 0 — this specification:** establish scope, source-backed route inventory and security constraints. No production behaviour changed.

**Phase 1 — admin foundation:** separate navigation, design tokens/components, screen state models, typed API errors, loading/empty/error states, responsive shell and logout/session handling. Preserve existing working endpoints.

**Phase 2 — curriculum review:** add missing typed API methods/DTOs, authored lesson queue/detail, hash-bound approval, source registry and audit refresh. Add backend return-for-revision/rejection only after defining its state machine and audit semantics.

**Phase 3 — users and community:** account search/pagination/detail APIs, hardened role governance, moderation history/reports and server-side permission tests.

**Phase 4 — payments and security:** payment provider/webhook/reconciliation APIs, subscription operations, scoped security/session controls and comprehensive audit search.

**Phase 5 — reports and settings:** only after data contracts, access rules and operational ownership are approved.

Each phase must be delivered as a separate reviewable PR, tested locally and in CI. Do not deploy a partially implemented administrative action to production.

## 8. Acceptance criteria

- Admin login and `/v1/auth/me` return the authenticated account and expected role.
- Non-admin users receive 401/403 for every admin route, including direct requests.
- ADMIN and SUPER_ADMIN privileges are independently tested; no client-only enforcement.
- No sample or hardcoded operational data appears anywhere.
- All data screens show explicit loading, empty, error and retry states.
- Content review displays the pending queue and never approves a changed/stale hash.
- Published curriculum remains gated by provenance, rights and review requirements.
- Every successful privileged mutation appears in the audit trail.
- Failed mutations do not update the UI as though they succeeded.
- Account, payment and learner data access is minimized and permission-scoped.
- Android debug/release builds, unit tests, backend tests and migration tests pass.
- Production rollout occurs only after staging verification and an explicit deployment decision.

## 9. Immediate next engineering tasks

1. Build a precise DTO/API contract for authored lesson review and curriculum sources from the existing backend response types.
2. Add contract tests for those endpoints, including non-admin rejection and stale-hash approval failure.
3. Implement the responsive admin shell and overview using the existing live endpoints without changing their semantics.
4. Implement the curriculum review workspace as a separate screen.
5. Keep the work on this branch and open a draft PR; do not merge or deploy automatically.
