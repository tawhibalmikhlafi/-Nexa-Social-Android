# Nexa Owner Control Center — release scope and validation

## Implemented
- 19 administration entries: legacy owner operations, content, communities, Pulse, support, scheduled publishing, enforcement and appeals, delegated roles, security, health, metrics and world reports.
- Section-specific requests, owner access errors, user pagination, content paging with ViewModel, audit search, confirmation for sensitive operations.
- Private tables and checked RPCs for staff, ticket threads, appeals, write restrictions, community holds, scheduled publications, daily metrics and cleanup. Staff access is limited to support or appeals and requires AAL2. Owner sensitive operations require AAL2 after a verified factor is enrolled; TOTP enrollment/verification UI is included.
- Content moderation across eleven types: search, hide/restore, permanent single/bulk deletion; private bodies redacted in the new directory. RLS restricts hidden items and selected child rows.
- Server-side cleanup queue for eligible owned media, safe skips, retry leases, one-time worker permits, Edge Function and cron. No direct Storage deletes by new Android owner client. Existing older data is not backfilled.
- Scheduled posts/announcements and daily snapshots via cron. Trend chart displays actual historical values only. Encrypted 30-minute offline snapshot of aggregate counts only; no administrative mutations offline.

## Verification completed on database
- Initial owner directory/statistics and anonymous/nonowner denial.
- Transaction-rollback test of support tickets/thread, appeal decision, group/world hold/release, limits/unlimit, schedule/cancel, delegated support access, AAL1 and unauthorized AAL2 denial.
- Transaction-rollback scheduled publication worker, post restriction and world freeze insert guards.
- Transaction-rollback eleven content type queries, content hiding and actual authenticated-role RLS check, restore and deletion (post and world post).
- Cleanup queue/worker privileges and cron registration; no actual production media deletion test.
- Database security advisor review. Some managed pg_net privileges cannot be revoked by project role; worker now uses expiring one-time permits, not a permanent key. The cleanup Edge Function enforces permits through service-role-only RPCs.

## Release gates and boundaries
- Android CI must pass at the final commit; test Android UI, TOTP enroll/verify with test account, offline cache, Arabic layout, back navigation and all existing owner functions on staging before release.
- Community holds enforce selected new writes, not a full lockdown of every possible edit. Feature restrictions enforce new content/attachments, not upload-only storage operations or every existing edit. Appeals acceptance records the decision; reversing a punishment is a separate explicit action.
- No blanket access to private messages. Historical data starts when snapshots are captured. Diagnostics cover database/queue/storage, not full device crash telemetry. Support attachments, fully automated media references for every legacy type and complete per-screen ViewModel refactor are not included. No APK release until verified.

## Completion increment
- Private ticket attachments (JPG, PNG, PDF; 1 MiB per file, max 10 per ticket), header validation, owner/ticket-owner/scoped staff access and document picker/save. Attachment bytes remain in a private RLS table; no public URL.
- Consent-based crash summaries; aggregate 30-day reporting and retention, without raw exception text, stack traces, or message contents.
- Edit guards for restricted features and frozen communities, and restrictive Storage upload policies. Delete and internal counters are intentionally preserved.
- Attachment ViewModel and header regression tests. Physical-device and release verification remain required.

- Dashboard request/state controller plus separate lifecycle ViewModels for community directory, owner operations, support reads and attachments; cancellation and private data clearing on exit. Existing dialog-specific state remains in Compose.
- Added isolated Android Compose UI smoke tests for dashboard navigation and attachment offline/error state. These tests do not sign into or mutate production accounts.

- Android CI now runs the targeted Compose owner-console instrumentation tests in a headless API 35 emulator before publishing an APK. Results and emulator logs are retained as artifacts. Private support attachment access by an owner with an enrolled MFA factor requires step-up verification.
