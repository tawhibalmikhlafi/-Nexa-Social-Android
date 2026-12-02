# Nexa Pulse QA checklist

Run the automated suite before manual verification:

```bash
./gradlew :app:testDebugUnitTest :app:assembleDebug --no-daemon --max-workers=1 --console=plain
```

## Automated coverage
- Empty entry without media is rejected.
- Image-only and video-only entries are accepted; text length is capped at 1,000 characters.
- Image and video cannot be attached to the same entry.
- Blank comments are rejected unless they include one image or one video; comments are capped at 500 characters.
- A refused local HTTP connection is returned as a network failure rather than escaping as an uncaught exception.
- HTTP 401, 413, 429, and 5xx responses map to the expected error categories.

## Device / Supabase integration checks
- [ ] Sign in with account A; publish a text entry and verify it appears after refresh.
- [ ] Sign in with account B; verify the entry is visible and B can add a comment and reaction.
- [ ] Verify account B cannot delete account A's entry/comment by direct REST request.
- [ ] Verify an account can publish only one entry per challenge.
- [ ] Publish an image-only entry; verify upload, public image rendering, and delete cleanup.
- [ ] Publish a video entry (MP4/MOV/WebM/3GP, at most 50 MB); verify upload, playback in the feed and detail dialog, and delete cleanup.
- [ ] Add an image-only and a video-only comment; verify media renders and invalid dual-media comments are rejected.
- [ ] With two mutual-follow accounts, send a challenge from A to B; verify B sees it and can accept or decline.
- [ ] Verify a non-mutual account cannot be challenged through direct REST and cannot read another user's challenge rows.
- [ ] Verify a challenge recipient cannot alter the sender, recipient, prompt, message, or creation time when responding.
- [ ] Verify Pulse tag, creator, and world statistics change only when Pulse entries/reactions change, not when general posts or local community post counts change.
- [ ] Publish entries with and without a selected world; verify world_id/world_name persist and world counts match Pulse entries only.
- [ ] Disable network before opening Pulse; verify an actionable error appears and the app stays responsive.
- [ ] Disable network while publishing/commenting; verify no false success is shown, then reconnect and retry.
- [ ] Attempt a 501-character comment and 1,001-character entry; verify client-side rejection.
- [ ] Earn the first-entry and first-comment badges; verify they appear after refresh and survive sign-out/sign-in.
- [ ] Verify five-entry, ten-comment, and ten-received-reaction badges only appear after the server-side thresholds are met.
- [ ] Verify the scheduled challenge advances at its cron time and does not create duplicate active prompts.

Manual integration items require two real authenticated accounts and a device; they are not represented as passed by unit tests.


## Pulse 2050 regression checks

### Automated
- `PulseCommentThreadsTest` verifies newest roots, popular roots, chronological nested replies, orphan comments and cycle safety.
- `PulseInputRulesTest` verifies permitted media combinations and text limits.
- Android CI compiles the new `PulseDiscussionSheet`, media upload callback implementation, and Pulse repository/viewmodel contracts.

### Device and integration (not yet manually executed)
- [ ] Rotate the phone with an unfinished entry draft or reply, close/reopen the discussion sheet, and confirm drafts remain.
- [ ] Publish a text-only entry, then an image-only or video-only entry on separate active prompts; clear the draft **only** after confirmed success.
- [ ] Attach an image, switch to video, remove it, and publish; confirm media exclusivity on client and server.
- [ ] On two authenticated accounts, reply to a comment, switch between newest/popular, react with two different emoji, toggle off the selected reaction, and verify counts after reload.
- [ ] Verify same-entry parent checks reject a reply pointing at a comment of a different entry, and that deleted parent replies remain visible.
- [ ] Delete one's own comment, confirm its media removal, and ensure another account cannot delete it.
- [ ] Create more than 40 comments and entries to verify pagination, stable identities, complete navigation, and retry on network failure.
- [ ] Open an older entry's comments and refresh the feed; the discussion must stay visible.
- [ ] Upload video and image using throttled mobile internet; check **byte-based** percentage and failure behavior without spurious success.
- [ ] Scroll a feed with five videos; no simultaneous videos should auto-play or allocate an ExoPlayer until requested.
- [ ] Send, accept, and decline friend challenges; confirm their history remains visible, buttons disable while responding, and failed sends preserve the draft.
- [ ] Test narrow 320dp displays, large Android font scaling, keyboard resize, RTL layouts, talkback labels, and screen reader navigation.
- [ ] Confirm a signed-out client cannot read the reaction table or call the reaction summary RPC.
