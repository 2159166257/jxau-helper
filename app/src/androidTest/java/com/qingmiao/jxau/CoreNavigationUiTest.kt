package com.qingmiao.jxau

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * 核心页面 UI 自动化回归：将原先依赖模拟器人工截图验收的 welcome → demo → Dock 切换固化为可执行门禁。
 * 使用 Compose Test 语义标签，避免对文案/配色调整产生脆弱依赖。
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class CoreNavigationUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun welcomeDemoAndDockTabsRender() {
        composeRule.onNodeWithTag("welcome:demo").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dock:首页").assertIsDisplayed()
        composeRule.onNodeWithTag("dock:课表").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dock:我的").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dock:首页").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dock:服务").assertIsDisplayed().performClick()
    }
}
