# Nexa settings QA

Use two test accounts and a test project for integration checks. Do not test account deletion on a real account.

- Open Settings from Profile. Check Arabic (RTL), English (LTR), system locale, large Android text, light/dark, and back navigation. Select a language and verify the labels and direction immediately and after relaunch.
- Open notification preferences from Settings, Messages and Notifications. All three routes should open the same page. Check that a disabled group category removes the matching unread badge/list entries and that Android system permission remains a separate control. Disconnect before saving: look for the sync failure and retry after reconnecting.
- Open Privacy offline: the page must not allow edits based on fallback defaults. Reconnect and retry. Check that during an update the controls are disabled until the server responds, that a failed update leaves the last confirmed value on screen, and that changing two fields from different devices does not overwrite unrelated columns.
- In Privacy, restrict group invites; try an invitation between the two test accounts. Test search visibility, story audience, reaction limits and follower-list visibility from the second account. Change the default post audience; open a new composer and verify it is preselected. Verify that reopening a saved draft preserves its original audience.
- Open Blocked, muted and hidden from Privacy. Verify unblock, unmute, and unhide. Check that a failed remote unblock shows an error.
- Check that the cache action reports success/failure and leaves the login and account data intact. Export data to a writable folder and verify JSON; cancel or use a failing provider to verify that no success is implied.
- Sign out from one test device. Verify it returns to Welcome after clearing that session and the other device can still refresh its session.
- Privacy settings deliberately do not display controls without an enforcing path in this version (read receipts, push-message previews, story sharing/reply limits, profile suggestions, account-wide mention/comment limits). Their stored values are not reset. Per-post comment controls remain separate. A future implementation should include server- or delivery-level enforcement and test from a second account before exposing the controls again.

The settings change does not require a new database migration. Group invites use the existing server enforcement in migration 20261130235301. Verify the expected migrations are deployed before acceptance.
