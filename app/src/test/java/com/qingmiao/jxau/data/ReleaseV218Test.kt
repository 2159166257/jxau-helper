package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** v2.18.0 五项升级的纯 JVM 契约回归：会话续期、缓存完整性、订单跃迁去重、更新校验。 */
class ReleaseV218Test {

    private fun course(id: String, name: String) = Course(id = id, name = name, day = 1, start = 1, end = 2)

    // ---------------- ① 登录态持久化与自动续期 ----------------

    @Test
    fun credentialMetadataRoundTripAndRenewalPolicy() {
        val legacy = Credential("20231234", "JSESSIONID=abc", "JSESSIONID")
        assertTrue(SessionRenewalPolicy.shouldProbe(legacy, 1_000_000L))
        assertFalse(SessionRenewalPolicy.mustReauthenticate(legacy, 1_000_000L))

        val now = 1_700_000_000_000L
        val meta = legacy.withMetadata(now)
        assertEquals(now, meta.savedAt)
        assertEquals(meta.fingerprint(), meta.sessionFingerprint)
        assertEquals(32, meta.sessionFingerprint.length)
        assertFalse(SessionRenewalPolicy.shouldProbe(meta, now + 60 * 60 * 1000L))
        assertTrue(SessionRenewalPolicy.shouldProbe(meta, now + SessionRenewalPolicy.PROBE_AFTER_MS))
        assertFalse(SessionRenewalPolicy.mustReauthenticate(meta, now + SessionRenewalPolicy.MAX_AGE_MS))
        assertTrue(SessionRenewalPolicy.mustReauthenticate(meta, now + SessionRenewalPolicy.MAX_AGE_MS + 1))

        val restored = Credential.fromJson(meta.toJson().toString())
        assertEquals(meta, restored)
        assertNotEquals(meta.sessionFingerprint, meta.copy(cookie = "JSESSIONID=changed").fingerprint())
    }

    // ---------------- ② 历史版本迁移与离线缓存校验 ----------------

    @Test
    fun legacySchemaMigrationAndIntegrityDetection() {
        val legacy = """{"schema":0,"courses":[{"id":"1","name":"高等数学","day":1,"start":1,"end":2}]}"""
        val migrated = PersistedState.fromJson(legacy)!!
        assertEquals("高等数学", migrated.courses.first().name)
        assertTrue(migrated.isIntegrityValid())

        val intact = migrated.withIntegrity()
        assertTrue(intact.isIntegrityValid())
        assertEquals(intact.cacheIntegrity, PersistedState.fromJson(intact.toJson().toString())!!.cacheIntegrity)

        val tampered = intact.copy(courses = intact.courses + course("2", "被篡改的课程"))
        assertFalse(tampered.isIntegrityValid())
        // 备注类字段不参与缓存摘要，清理备注不应触发恢复流程。
        assertTrue(intact.copy(ledgerEntries = listOf(LedgerEntry(id = "x", type = LedgerType.EXPENSE, amount = 1.0, note = "备注", timestamp = 1L))).isIntegrityValid())
    }

    // ---------------- ③ U净/快递真实订单轮询与通知去重 ----------------

    @Test
    fun orderEvaluationOnlyNotifiesOnStateTransitions() {
        val now = 1_700_000_000_000L
        val first = OrderWatchRecord("ujing:1001", "ujing", "running", now, "U净订单", "运行中", "ujing")
        val same = listOf(first)

        // 状态未变时保留原记录而不刷新 changedAt，避免通知时间戳不断漂移。
        val unchanged = OrderPollingEvaluator.evaluate(same, same, now + 15 * 60 * 1000L)
        assertEquals(1, unchanged.size)
        assertEquals(first, unchanged.first())

        val finishing = first.copy(state = "finishing", changedAt = now + 15 * 60 * 1000L)
        val transition = OrderPollingEvaluator.evaluate(listOf(finishing), unchanged, finishing.changedAt)
        assertEquals("finishing", transition.first().state)
        assertEquals(finishing.changedAt, transition.first().changedAt)

        // 终态在 24h 内不再回退推送。
        val done = finishing.copy(state = "done", changedAt = finishing.changedAt + 15 * 60 * 1000L)
        val terminal = OrderPollingEvaluator.evaluate(listOf(done), transition, done.changedAt)
        assertEquals("done", terminal.first().state)
        assertEquals("done", OrderPollingEvaluator.evaluate(listOf(finishing), terminal, done.changedAt + 60 * 60 * 1000L).first().state)
        assertTrue(OrderPollingEvaluator.shouldPoll(now, 0L))
        assertFalse(OrderPollingEvaluator.shouldPoll(now, now - 5 * 60 * 1000L))
        assertTrue(OrderPollingEvaluator.shouldPoll(now, now - OrderPollingEvaluator.POLL_INTERVAL_MS))
    }

    @Test
    fun parcelAlertNormalizesStatusAndUjingStateMapping() {
        val a = OrderPollingEvaluator.parcelAlert("  YT123456  ", " 快件已签收 ", "快递更新")!!
        val b = OrderPollingEvaluator.parcelAlert("YT123456", "已签收", "快递更新")!!
        assertEquals(a.key, b.key)
        assertEquals("done", a.state)
        assertEquals("parcel", a.kind)
        assertEquals("快件已签收", a.body)
        assertNull(OrderPollingEvaluator.parcelAlert(" ", "已签收", "快递更新"))
        assertEquals("transit", OrderPollingEvaluator.parcelAlert("SF1", "正在派送", "快递更新")!!.state)
        assertEquals("picked_up", OrderPollingEvaluator.parcelAlert("ZT1", "已发货", "快递更新")!!.state)
        assertEquals("unknown", OrderPollingEvaluator.parcelAlert("JD1", "未知状态", "快递更新")!!.state)

        val order = UJingOrder(id = 1, orderKey = "K1", deviceName = "洗衣机", deviceNo = "A12", storeName = "宿舍区", status = "10", statusText = "运行中", paid = true, createdAt = "2026-12-28", remainSeconds = 300)
        assertEquals("finishing", OrderPollingEvaluator.ujingState(order))
        assertEquals("paused", OrderPollingEvaluator.ujingState(order.copy(paused = true)))
        assertEquals("running", OrderPollingEvaluator.ujingState(order.copy(remainSeconds = 3600)))
        assertEquals("done", OrderPollingEvaluator.ujingState(order.copy(status = "99")))
        assertEquals("U净订单即将结束", OrderPollingEvaluator.ujingAlert(order, "finishing")!!.title)
        assertNull(OrderPollingEvaluator.ujingAlert(order, "running"))
    }

    // ---------------- ⑤ 应用内更新清单与摘要校验 ----------------

    @Test
    fun updateManifestRequiresHttpsAndValidSha256() {
        val hash = "a".repeat(64)
        val ok = parseUpdateManifest("""{"versionCode":28,"versionName":"2.18.0","url":"https://example.com/app.apk","size":1234,"sha256":"$hash"}""")
        assertEquals(28, ok.versionCode)
        assertEquals(hash, ok.sha256)
        assertTrue(isUpdateNewer(ok, 27, "2.17.0"))
        assertFalse(isUpdateNewer(ok, 28, "2.18.0"))
        assertTrue(runCatching { parseUpdateManifest("""{"versionCode":28,"versionName":"2.18.0","url":"http://example.com/app.apk","sha256":"$hash"}""") }.isFailure)
        assertTrue(runCatching { parseUpdateManifest("""{"versionCode":28,"versionName":"2.18.0","url":"https://example.com/app.apk","sha256":"short"}""") }.isFailure)
    }
}
