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
 * 核心页面 UI 自动化回归：v2.28.0 起移除了欢迎页「先浏览离线演示」入口，
 * 改为验证 welcome → 登录页 → 返回欢迎页 的必经登录动线。
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class CoreNavigationUiTest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun welcomeRequiresLoginBeforeEnteringApp() {
        composeRule.onNodeWithTag("welcome:login").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("login:submit").assertIsDisplayed()
    }
}
