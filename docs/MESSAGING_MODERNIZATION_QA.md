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

## Extended messaging increment
- Separate text group rooms with owner invitations, acceptance/decline, member list and leave; private member checks; latest 100 text messages over the network, not full offline group synchronization.
- Polls (2–6 choices, one changeable vote per participant) and temporary text (1 minute, 1 hour, 1 day or 7 days) in a separate shared online-only panel; expiration enforced on reads and a minute cleanup cron. No promise against screenshots/copies. No temporary media.
- Actual system biometric/device credential gate for direct conversation UI and masked inbox previews; not an encrypted vault, does not guarantee hiding other surfaces or external notifications. Android 30+ supports biometric and device credential; older devices use device credential.
- On-device ML Kit text translation (first model download over Wi-Fi), local GIF picker and animated image decoder, emoji picker, manually entered map link/contact sharing. No live GPS collection, contact harvesting or external GIF catalog.
- Experimental on-device audio transcription using ML Kit GenAI alpha2; supported hardware/languages only, Arabic requires advanced mode, no external speech service; dependency and device compatibility still require build/device tests.
- Verified rollback SQL tests for room creation, invited member denial, acceptance, reading, outsider denial, poll vote and expired temporary message removal from reads.
- Calls and E2EE expressly excluded. Full sticker packs, group media/push/offline synchronization, global lock coverage, full forwarding of attachments, separate delivery receipt and actual device validation remain incomplete.

## Build repair
Build 1505 failed because GenAI speech alpha2 requires Kotlin metadata 2.4 and newer coroutines. Build 1506 failed resolving the upgraded compiler (Maven HTTP 429). Restore previously working AGP/Gradle/Kotlin/Compose settings and replace the incompatible audio SDK with Java/JNI Vosk 0.3.75 and JNA 5.18.1 from the upstream demo. On explicit action, download a fixed model from alphacephei.com and transcribe locally (Arabic ~318 MB, English ~40 MB; ten-minute recording limit). No disabling metadata checks or skipping tests. Device performance and dialect accuracy require device QA. Supersedes previous GenAI engine description.
