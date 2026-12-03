package com.nexa.social.feature.admin

import androidx.compose.material3.MaterialTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class OwnerConsoleUiTest {
    @get:Rule val compose=createComposeRule()
    @Test fun overviewOpensUserSection() {
        var opened=-1
        compose.setContent { MaterialTheme { OwnerControlHome(JsonObject().apply{addProperty("users_total",7)}, {opened=it}, Modifier.fillMaxSize()) } }
        compose.onNodeWithText("NEXA CONTROL CENTER").assertIsDisplayed()
        compose.onNodeWithTag("owner_home").performScrollToNode(hasTestTag("owner_section_0"))
        compose.onNodeWithTag("owner_section_0").performClick()
        compose.runOnIdle { assertEquals(0,opened) }
    }
    @Test fun unconfiguredAttachmentPanelFailsClosed() {
        compose.setContent { MaterialTheme { SupportAttachmentPanel(null,"test-ticket",vm=SupportAttachmentViewModel()) } }
        compose.onNodeWithText("المرفقات الخاصة بالتذكرة").assertIsDisplayed()
        compose.waitUntil(5000){compose.onAllNodesWithText("تعذر تحميل المرفقات").fetchSemanticsNodes().isNotEmpty()}
        compose.onNodeWithText("إرفاق ملف").assertIsNotEnabled()
    }
}
