# Post feed design checks

The home feed now has a themed create-post banner and clearly separated post list. The shared card also updates saved posts. No server schema or account permissions change.

- Check Arabic and English, dark and light mode, 320dp layout, and increased system font size. Main actions stay accessible by name even if labels are abbreviated or hidden.
- Open a text-only post and posts containing one, two, three, four and five or more photos. The mosaic should have a single outer shape and a truthful photo count. Tapping it opens the existing post detail.
- Tap Like, Comment, Share and Save. Long-press Like to open the existing reaction picker. Check selected states and saved/unsaved accessibility labels.
- Open the card menu as an owner and a non-owner. The owner should get the existing delete confirmation, and non-owners should not see Delete.
- Scroll near the end of a feed with enough posts to verify paging uses the actual list position, including the headers.
- Android test class: com.nexa.social.ui.components.PostCardDesignTest.
