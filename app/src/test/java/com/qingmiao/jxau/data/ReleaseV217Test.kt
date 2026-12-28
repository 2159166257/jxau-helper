package com.qingmiao.jxau.data

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** v2.17.0 个人主页自定义与隐私保护回归测试。 */
class ReleaseV217Test {
    private val real = StudentProfile(
        studentId = "20231234",
        name = "张三",
        className = "软件2301",
        major = "软件工程",
        college = "计算机与信息工程学院",
    )

    @Test
    fun legacyJsonWithoutNewFieldsKeepsDefaults() {
        val legacy = JSONObject(
            """{"studentId":"20231234","name":"张三","className":"软件2301","major":"软件工程","college":"计算机"}""",
        )
        val p = StudentProfile.fromJson(legacy)
        assertEquals("张三", p.preferredName)
        assertEquals("", p.nickname)
        assertEquals("", p.bio)
        assertEquals("", p.avatarBase64)
        assertFalse(p.hideName)
        assertFalse(p.hideStudentId)
        assertFalse(p.hasPrivacyHide)
        assertEquals("20231234", p.shownStudentId)
        assertEquals("张", p.avatarInitial)
    }

    @Test
    fun nicknameBioAvatarRoundTrip() {
        val avatar = "A".repeat(120)
        val p = real.copy(nickname = "  小江  ", bio = "每天进步一点", avatarBase64 = avatar).sanitized()
        val restored = StudentProfile.fromJson(JSONObject(p.toJson().toString()))!!
        assertEquals(p, restored)
        assertEquals("小江", restored.nickname)
        assertEquals("每天进步一点", restored.bio)
        assertEquals("小江", restored.preferredName)
        assertEquals("小", restored.avatarInitial)
        assertEquals(avatar, restored.avatarBase64)
        assertTrue(restored.hasCustomization)
    }

    @Test
    fun sanitizeClampsLengthsAndDropsOversizedAvatar() {
        val p = real.copy(
            nickname = "  " + "名".repeat(30) + "  ",
            bio = "签".repeat(100),
            avatarBase64 = "x".repeat(StudentProfile.MAX_AVATAR_BASE64_CHARS + 1),
        ).sanitized()
        assertEquals(StudentProfile.MAX_NICKNAME_LENGTH, p.nickname.length)
        assertEquals(StudentProfile.MAX_BIO_LENGTH, p.bio.length)
        assertEquals("", p.avatarBase64)
    }

    @Test
    fun privacySwitchesHideRealIdentityButKeepRawDataForSync() {
        val hidden = real.copy(hideName = true, hideStudentId = true, hideClassName = true, hideCollege = true)
        assertEquals("江农同学", hidden.preferredName)
        assertEquals("", hidden.shownStudentId)
        assertEquals("", hidden.shownClassName)
        assertEquals("", hidden.shownCollege)
        assertEquals("", hidden.shownMajor)
        assertEquals("农", hidden.avatarInitial)
        assertTrue(hidden.hasPrivacyHide)
        assertTrue(hidden.hasCustomization)
        // 隐藏只影响展示，原始字段仍保留给教务同步与内部查询使用
        assertEquals("20231234", hidden.studentId)
        assertEquals("张三", hidden.name)
        assertEquals("软件2301", hidden.className)

        val nicknameHidden = hidden.copy(nickname = "江农小农")
        assertEquals("江农小农", nicknameHidden.preferredName)
        assertEquals("江", nicknameHidden.avatarInitial)
        assertEquals("", nicknameHidden.shownStudentId)
    }

    @Test
    fun emptyNameFallsBackSafely() {
        val empty = StudentProfile(studentId = "20231234")
        assertEquals("江农同学", empty.preferredName)
        assertEquals("农", empty.avatarInitial)
        assertEquals("20231234", empty.shownStudentId)
        assertFalse(empty.hasCustomization)
    }

    @Test
    fun profileSurvivesPersistedStateJsonRoundTrip() {
        val state = PersistedState(profile = real.copy(nickname = "小江", bio = "hi", avatarBase64 = "QUJD", hideName = true, hideStudentId = true))
        val restored = PersistedState.fromJson(state.toJson().toString())!!
        assertEquals(state.profile, restored.profile)
        assertEquals(8, restored.toJson().getInt("schema"))
    }

    @Test
    fun syncRefreshKeepsLocalCustomizationAndUsesFreshSchoolFields() {
        val local = PersistedState(profile = real.copy(nickname = "小江", bio = "hi", avatarBase64 = "QUJD", hideName = true, hideStudentId = true))
        val fresh = StudentProfile(
            studentId = "20231234",
            name = "张三丰",
            className = "软件2302",
            major = "软件工程",
            college = "新学院",
        )
        val hidden = fresh.withCustomizationFrom(local.profile)
        assertEquals("小江", hidden.preferredName)
        assertEquals("hi", hidden.bio)
        assertEquals("QUJD", hidden.avatarBase64)
        assertTrue(hidden.hideName)
        assertTrue(hidden.hideName)
        assertEquals("张三丰", hidden.name)
        assertEquals("软件2302", hidden.className)
        assertEquals("新学院", hidden.college)
    }

    @Test
    fun mergeIntoStateKeepsLocalCustomizationAndAllowsBackupRestore() {
        val local = PersistedState(profile = real.copy(nickname = "本机昵称", avatarBase64 = "QUJD", hideStudentId = true))
        val incoming = PersistedState(profile = real.copy(name = "张三丰", nickname = "备份昵称", hideName = true))
        val merged = ThreeWayMerge.mergeIntoState(local, local, incoming).first
        assertEquals("本机昵称", merged.profile.nickname)
        assertEquals("QUJD", merged.profile.avatarBase64)
        assertTrue(merged.profile.hideStudentId)
        assertFalse(merged.profile.hideName)
        assertEquals("张三丰", merged.profile.name)

        // 本机没有任何自定义时允许从备份恢复个性化
        val plain = PersistedState(profile = real)
        val restored = ThreeWayMerge.mergeIntoState(local = plain, base = plain, incoming = incoming).first
        assertEquals("备份昵称", restored.profile.nickname)
        assertTrue(restored.profile.hideName)

        // 无 local（首次导入）时直接采用 incoming
        val fresh = ThreeWayMerge.mergeIntoState(null, plain, incoming).first
        assertEquals("备份昵称", fresh.profile.nickname)
    }

}
