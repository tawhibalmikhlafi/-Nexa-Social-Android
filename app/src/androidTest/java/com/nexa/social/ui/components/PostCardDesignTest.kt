package com.nexa.social.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.nexa.social.R
import com.nexa.social.domain.model.AccountOrigin
import com.nexa.social.domain.model.Audience
import com.nexa.social.domain.model.Post
import com.nexa.social.domain.model.UserSummary
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PostCardDesignTest {
    @get:Rule val compose = createComposeRule()

    private fun label(id: Int): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(id)

    private val post = Post(
        id = "preview-post",
        author = UserSummary("a", "nexa", "Nexa", null, AccountOrigin.REMOTE_ACCOUNT),
        text = "Feed test",
        imageUri = null,
        audience = Audience.PUBLIC_LOCAL,
        createdAt = 1L,
        likeCount = 1,
        commentCount = 0,
        likedByMe = false,
        savedByMe = false,
        communityId = null,
        isLocal = false,
    )

    @Test fun actionRailKeepsExistingCallbacks() {
        val actions = mutableListOf<String>()
        compose.setContent {
            MaterialTheme {
                PostCard(
                    post = post,
                    onLike = { actions += "like" },
                    onComment = { actions += "comment" },
                    onShare = { actions += "share" },
                    onSave = { actions += "save" },
                )
            }
        }

        for (id in listOf(R.string.post_like, R.string.post_comment, R.string.post_share, R.string.post_save)) {
            compose.onNodeWithContentDescription(label(id)).performClick()
        }
        compose.runOnIdle { assertEquals(listOf("like", "comment", "share", "save"), actions) }
    }

    @Test fun nonOwnerMenuOpensPostWithoutDeleteControl() {
        var opened = 0
        compose.setContent {
            MaterialTheme {
                PostCard(
                    post = post,
                    onLike = {},
                    onComment = {},
                    onShare = {},
                    onSave = {},
                    onOpenPost = { opened++ },
                )
            }
        }

        compose.onNodeWithContentDescription(label(R.string.post_menu)).performClick()
        compose.onNodeWithText(label(R.string.post_delete)).assertDoesNotExist()
        compose.onNodeWithText(label(R.string.feed_open_post)).performClick()
        compose.runOnIdle { assertEquals(1, opened) }
    }
}
