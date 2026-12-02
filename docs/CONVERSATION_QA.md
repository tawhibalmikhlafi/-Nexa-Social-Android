# Conversation UX checks

This change affects the one-to-one conversation screen, not the inbox. It does not change message access, send or upload endpoints, or database schema.

- Open a conversation in Arabic and English. Check long profile names, large font, keyboard resize, and the search, microphone and attachment controls with TalkBack.
- Search visible message text. Test Arabic with and without diacritics, mixed case in English, a blank query, and no result. Check result count, highlight, previous/next wrap, and system Back. Loading an older page should make messages in that page searchable without changing the selected match if it remains present. Search never queries unloaded history or deleted messages.
- On a long conversation, scroll up and check that the jump button reaches the last message. While searching, receive a message on another test account; search should retain control of scroll position.
- Type an unsent message, add a photo, remove it, and check that the text remains. Pick a video and check the attachment label. Edit an older message, then cancel or save; verify the previous unsent text is restored. Check existing send/queue behavior with a test account.
- Confirm the empty state in a new conversation and voice recording with permission allowed/denied.
