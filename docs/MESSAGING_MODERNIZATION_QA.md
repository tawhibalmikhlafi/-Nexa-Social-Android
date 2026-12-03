# Messaging modernization — scope and validation

## Implemented in this branch
- Compact inbox, pinned/unread/archive filters; pin, mute and read actions; visible request count and starred messages shortcuts; pull-to-refresh, swipe-to-actions and offline indicator.
- Account-scoped encrypted local drafts and local pin IDs and selectable blue/violet/teal palettes; preview in inbox; existing durable offline message caches and outboxes preserved.
- Real same-conversation reply references across device and persistent outbox; quote rendering, swipe/double-tap and long-press reply; cross-conversation links rejected by database.
- Conversation details sheet with loaded media/audio/PDF/link/star categories, pin/mute, activity opt-out, scheduled messages.
- A single audio player per conversation, progress/seek and playback speed, voice preview, PDF/audio pickers, explicit text forwarding and bulk select/copy/delete.
- Durable attachment upload queue before network I/O, 25 MiB size limit, supported MIME check, permanent upload failure state and manual retry; WorkManager sync.
- Peer typing/recording activity restricted to participants, 10-second expiry and opt-out; scheduled text delivery with explicit server-side authorization, cancellation, retry limit, 30-day horizon.
- Database validation completed in rollback transactions: same-conversation reply and cross-conversation denial; peer activity and third-party denial; scheduled creation, delivery, cancellation and recipient/outsider isolation.

## Deliberate boundaries and release gate
- Pin/mute/drafts are local device settings; pinned message requires its page to be loaded. Existing mute preference must be integrated with all push notification paths before claiming full silencing. No fabricated last-seen/read/delivered states. Read receipts already exist; distinct delivery receipts not implemented.
- Forwarding is text-only. Media gallery lists loaded pages, not complete server history. Audio progress uses real playback data, not simulated waveform. Scheduled sends are text-only and require connection to create/cancel. No group chat or voice/video call infrastructure, no E2EE or biometric conversation vault. Do not represent TLS/private storage or encrypted drafts as E2EE. Translation, transcription, disappearing messages, sticker/GIF search, polls, and location sharing remain outside this increment.
- APK only after CI compilation/unit tests and UI emulator results; physical-device smoke test and two-account end-to-end messaging test required before release.
