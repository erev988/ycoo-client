package net.ycoo.forum.data.remote.mapper

import kotlinx.serialization.decodeFromString
import kotlinx.serialization.json.Json
import net.ycoo.forum.data.remote.dto.GroupPermDto
import net.ycoo.forum.data.remote.dto.SpaceDto
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** 账号映射：数字字符串、积分细分、用户组权限（0/1 → 布尔）。 */
class AccountMapperTest {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
        coerceInputValues = true
        explicitNulls = false
    }
    private val mapper = AccountMapper()

    @Test
    fun profile_maps_credits_and_group() {
        val d = json.decodeFromString<SpaceDto>(
            """{"uid":"7","username":"张三","credits":"1200","extcredits2":33,"extcredits3":"4",
               "extcredits4":"88","posts":"12","threads":"3","digestposts":"1","follower":"9",
               "following":"5","friends":"2","bio":"简介","regdate":"2020-01-01",
               "lastvisit":"2026-12-01","oltime":"321","group":{"grouptitle":"注册会员"}}"""
        )
        val p = mapper.profile(d)
        assertEquals("7", p.uid.value)
        assertEquals("张三", p.username)
        assertEquals(1200, p.credits)
        assertEquals(33, p.exp)
        assertEquals(4, p.contribution)
        assertEquals(88, p.coins)
        assertEquals(9, p.followers)
        assertEquals("注册会员", p.groupTitle)
        assertEquals(321, p.onlineTime)
    }

    @Test
    fun perm_maps_zero_to_false() {
        val d = json.decodeFromString<GroupPermDto>(
            """{"allowpost":"0","allowreply":"1","allowsendpm":"0"}"""
        )
        val p = mapper.perm(d)
        assertFalse(p.canPost)
        assertTrue(p.canReply)
        assertFalse(p.canSendPm)
    }

    @Test
    fun perm_defaults_to_allowed_when_fields_missing() {
        val p = mapper.perm(json.decodeFromString<GroupPermDto>("{}"))
        assertTrue(p.canPost)
        assertTrue(p.canSendPm)
    }
}