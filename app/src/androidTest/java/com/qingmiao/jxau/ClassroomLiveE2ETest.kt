package com.qingmiao.jxau

import android.graphics.Bitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeDown
import androidx.compose.ui.test.swipeUp
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Assume.assumeTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.FileOutputStream

/**
 * 线上真机端到端验证（需要网络与真实教务账号）：
 * 凭据通过 am instrument -e jwcUser ... -e jwcPass ... 传入，绝不硬编码进仓库。
 * 链路：欢迎页 → 学号密码登录教务 → Dock「服务」→「空教室」→ 选「二教」查询 → 校验返回非 0 间教室与真实房间号。
 * 结果 JSON 与截图落盘到 /data/local/tmp 便于外部读取与复核。
 */
@RunWith(AndroidJUnit4::class)
@LargeTest
class ClassroomLiveE2ETest {
    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    private fun visibleTexts(): List<String> {
        return runCatching {
            composeRule.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
                .fetchSemanticsNodes()
                .mapNotNull { node ->
                    runCatching {
                        val list = node.config[SemanticsProperties.Text]
                        list.joinToString("") { it.text }.trim()
                    }.getOrNull()
                }
                .filter { it.isNotBlank() }
        }.getOrDefault(emptyList())
    }

    private fun dumpState(tag: String) {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        val texts = visibleTexts()
        runCatching {
            File(ctx.filesDir, "cls_${tag}_texts.txt").writeText(texts.joinToString("\n"), Charsets.UTF_8)
        }
        runCatching {
            val ui = InstrumentationRegistry.getInstrumentation().uiAutomation
            val bm: Bitmap = ui.takeScreenshot()
            FileOutputStream(File(ctx.filesDir, "cls_${tag}.png")).use { bm.compress(Bitmap.CompressFormat.PNG, 100, it) }
        }
    }

    private fun waitUntil(timeoutMs: Long, cond: () -> Boolean): Boolean {
        val end = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < end) {
            composeRule.waitForIdle()
            if (runCatching { cond() }.getOrDefault(false)) return true
            Thread.sleep(600)
        }
        composeRule.waitForIdle()
        return runCatching { cond() }.getOrDefault(false)
    }

    @Test
    fun liveLoginAndQueryClassroomsReturnsRealEmptyRooms() {
        val args = InstrumentationRegistry.getArguments()
        val user = args.getString("jwcUser").orEmpty().ifBlank { System.getProperty("jwcUser").orEmpty() }
        val pass = args.getString("jwcPass").orEmpty().ifBlank { System.getProperty("jwcPass").orEmpty() }
        if (user.isBlank() || pass.isBlank()) {
            assumeTrue("未传入 jwcUser / jwcPass 参数，跳过线上教务端到端测试", false)
        }

        composeRule.waitForIdle()
        Thread.sleep(1500)
        // 1. 进入登录页（首屏可能仍在欢迎页，需滚动后点击）
        waitUntil(15_000) {
            composeRule.onAllNodesWithText("登录教务，同步课表").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onAllNodesWithText("登录教务，同步课表").onFirst().performScrollTo().performClick()
        val reachedLogin = waitUntil(15_000) {
            composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().size >= 2
        }
        Thread.sleep(800)
        dumpState("01_login_screen")
        assertTrue("点击欢迎页登录按钮后未进入登录页，文本：${visibleTexts().take(40)}", reachedLogin)

        composeRule.onAllNodes(hasSetTextAction())[0].performScrollTo().performTextInput(user)
        composeRule.onAllNodes(hasSetTextAction())[1].performScrollTo().performTextInput(pass)
        composeRule.onAllNodesWithText("登录并同步").onFirst().performScrollTo().performClick()

        val loggedIn = waitUntil(75_000) {
            composeRule.onAllNodesWithTag("dock:首页").fetchSemanticsNodes().isNotEmpty()
        }
        if (!loggedIn) {
            dumpState("02_login_failed")
            val texts = visibleTexts()
            fail("教务登录 75 秒内未完成，页面文本：${texts.take(40)}")
        }
        dumpState("03_after_login")

        // 2. 打开服务广场 → 空教室
        composeRule.onNodeWithTag("dock:服务").performClick()
        Thread.sleep(800)
        assertTrue(
            "服务页未找到空教室入口",
            waitUntil(10_000) { composeRule.onAllNodesWithText("空教室").fetchSemanticsNodes().isNotEmpty() },
        )
        composeRule.onAllNodesWithText("空教室").onFirst().performScrollTo().performClick()
        waitUntil(10_000) { composeRule.onAllNodesWithText("一键查询空教室").fetchSemanticsNodes().isNotEmpty() }

        // 3. 等待楼栋列表自动加载（1 次请求即可拿到 34 个楼栋）
        val buildingsLoaded = waitUntil(25_000) {
            visibleTexts().any { it.contains("楼栋筛选（共 ") && !it.contains("共 0 栋") }
        }
        dumpState("04_classroom_screen_loaded")
        val textsAtLoad = visibleTexts()
        assertTrue("楼栋列表未加载，当前文本：${textsAtLoad.take(50)}", buildingsLoaded)

        // 4. 先单选「二教」查询，验证快速精准拉取
        composeRule.onNodeWithText("二教").performScrollTo().performClick()
        composeRule.waitForIdle()
        val selectedOk1 = waitUntil(3_000) { composeRule.onAllNodesWithText("清空").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("点击「二教」后未出现清空按钮，楼栋未选中", selectedOk1)
        composeRule.onNodeWithText("一键查询空教室").performScrollTo().performClick()

        val doneFirst = waitUntil(120_000) {
            composeRule.onAllNodesWithText("正在查询教务教室课表…").fetchSemanticsNodes().isEmpty()
        }

        // 精确滚到「空闲 X 间 / 已检查 X 间教室」统计项，让统计与首批教室卡片同时组合出来
        composeRule.onNodeWithTag("classroom_lazy_list")
            .performScrollToNode(hasText("空闲 ", substring = true))
        composeRule.waitForIdle()
        Thread.sleep(300)
        dumpState("05_classroom_first_result")
        val summary1Texts = visibleTexts()
        assertTrue("二教查询超时未完成，文本：${summary1Texts.take(40)}", doneFirst)

        val roomRe = Regex("""2-\d{3}.*""")
        val roomNames = LinkedHashSet(summary1Texts.filter { it.matches(roomRe) })
        repeat(4) {
            runCatching { composeRule.onNodeWithTag("classroom_lazy_list").performTouchInput { swipeUp() } }
            Thread.sleep(150)
            roomNames.addAll(visibleTexts().filter { it.matches(roomRe) })
        }
        val firstTexts = summary1Texts + roomNames
        val checkedRegex = Regex("""已检查 (\d+) 间教室""")
        val freeRegex = Regex("""空闲 (\d+) 间""")
        val checked1 = summary1Texts.firstNotNullOfOrNull { checkedRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1
        val free1 = summary1Texts.firstNotNullOfOrNull { freeRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1

        // 滚回顶部以操作楼栋筛选
        repeat(10) {
            runCatching { composeRule.onNodeWithTag("classroom_lazy_list").performTouchInput { swipeDown() } }
            Thread.sleep(80)
        }
        composeRule.waitForIdle()

        // 5. 再追加「五教」测多楼栋与缓存复用
        composeRule.onNodeWithText("五教").performScrollTo().performClick()
        composeRule.waitForIdle()
        val selectedOk2 = waitUntil(3_000) { composeRule.onAllNodesWithText("清空").fetchSemanticsNodes().isNotEmpty() }
        assertTrue("点击「五教」后未出现清空按钮，楼栋未选中", selectedOk2)
        composeRule.onNodeWithText("一键查询空教室").performScrollTo().performClick()
        val doneSecond = waitUntil(120_000) {
            composeRule.onAllNodesWithText("正在查询教务教室课表…").fetchSemanticsNodes().isEmpty()
        }
        composeRule.onNodeWithTag("classroom_lazy_list")
            .performScrollToNode(hasText("空闲 ", substring = true))
        composeRule.waitForIdle()
        Thread.sleep(400)
        dumpState("06_classroom_second_result")
        val secondTexts = visibleTexts()
        val checked2 = secondTexts.firstNotNullOfOrNull { checkedRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1
        val free2 = secondTexts.firstNotNullOfOrNull { freeRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1

        // 6. 指定第 10 周（教学周，五教有约 120+ 间课），验证占用教室确实被排除（free < checked）
        composeRule.onNode(hasText("周次（留空=当前", substring = true) and hasSetTextAction())
            .performScrollTo().performTextReplacement("10")
        composeRule.onNodeWithText("一键查询空教室").performScrollTo().performClick()
        composeRule.waitUntil(5_000) {
            composeRule.onAllNodesWithText("正在查询教务教室课表…").fetchSemanticsNodes().isNotEmpty()
        }
        val doneThird = waitUntil(120_000) {
            composeRule.onAllNodesWithText("正在查询教务教室课表…").fetchSemanticsNodes().isEmpty()
        }
        assertTrue("第 10 周查询超时未完成", doneThird)
        composeRule.onNodeWithTag("classroom_lazy_list")
            .performScrollToNode(hasText("空闲 ", substring = true))
        composeRule.waitForIdle()
        Thread.sleep(300)
        dumpState("07_classroom_week10_result")
        val thirdTexts = visibleTexts()
        val checked3 = thirdTexts.firstNotNullOfOrNull { checkedRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1
        val free3 = thirdTexts.firstNotNullOfOrNull { freeRegex.find(it)?.groupValues?.get(1)?.toIntOrNull() } ?: -1
        // 清除周次输入，确保后续默认查询不受测试数据影响
        composeRule.onNode(hasText("周次（留空=当前", substring = true) and hasSetTextAction())
            .performTextReplacement("")

        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        File(ctx.filesDir, "cls_summary.txt").writeText(
            buildString {
                appendLine("term_text=${firstTexts.filter { it.contains("教务学期") }}")
                appendLine("buildings_header=${textsAtLoad.filter { it.contains("楼栋筛选") }}")
                appendLine("first_checked=$checked1 first_free=$free1 sample_rooms=${roomNames.take(12).toList()}")
                appendLine("second_checked=$checked2 second_free=$free2")
                appendLine("week10_checked=$checked3 week10_free=$free3")
                appendLine("first_top_texts=${firstTexts.take(45)}")
            },
            Charsets.UTF_8,
        )

        assertTrue("二教已检查教室数应大于 0，实际 checked=$checked1，文本=$firstTexts", checked1 > 0)
        assertTrue("二教查询报错：${firstTexts.filter { it.contains("失败") || it.contains("过期") || it.contains("0 间") }}", free1 >= 0)
        assertTrue("二教已检查数应远小于全校 853 间（楼栋筛选应生效），实际 checked=$checked1", checked1 in 1 until 400)
        assertTrue("二教与五教合并检查数应大于单查二教：c1=$checked1 c2=$checked2", checked2 > checked1)
        assertTrue("应读取到真实教室号样本，实际=${roomNames.toList()}", roomNames.isNotEmpty())
        assertTrue("第 10 周应排除上课教室（空闲数小于已检查数），实际 week10_checked=$checked3 week10_free=$free3", checked3 > free3 && free3 >= 0)
    }
}
