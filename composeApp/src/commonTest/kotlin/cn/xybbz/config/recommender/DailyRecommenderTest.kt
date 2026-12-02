/*
 *   XyMusic
 *   Copyright (C) 2023 xianyvbang
 *
 *   Licensed under the Apache License, Version 2.0 (the "License");
 *   you may not use this file except in compliance with the License.
 *   You may obtain a copy of the License at
 *
 *        http://www.apache.org/licenses/LICENSE-2.0
 *
 *   Unless required by applicable law or agreed to in writing, software
 *   distributed under the License is distributed on an "AS IS" BASIS,
 *   WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 *   See the License for the specific language governing permissions and
 *   limitations under the License.
 *
 */

package cn.xybbz.config.recommender

import cn.xybbz.localdata.data.music.XyMusic
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * 推荐算法纯逻辑单元测试。
 * 只覆盖不依赖网络与数据库的画像、过滤、评分和探索选择。
 */
class DailyRecommenderTest {

    private companion object {
        /** 一天的毫秒数，与实现中的 DAY_MS 口径一致。 */
        const val DAY_MS = 86_400_000L

        /** 6 分钟对应的毫秒数。 */
        const val SIX_MINUTES_MS = 6L * 60_000L
    }

    @Test
    fun durationFilterKeepsSixMinutesAndUnknownLength() {
        val history = emptySet<String>()
        val now = 10 * DAY_MS

        assertTrue(eligible(music("exact", runTimeTicks = SIX_MINUTES_MS), history, now))
        assertFalse(eligible(music("over", runTimeTicks = SIX_MINUTES_MS + 1), history, now))
        assertTrue(eligible(music("unknown", runTimeTicks = 0L), history, now))
    }

    @Test
    fun recentPlayedWithinExcludeDaysIsFiltered() {
        val history = emptySet<String>()
        val now = 10 * DAY_MS

        assertFalse(eligible(music("recent", lastPlayedDate = now - 2 * DAY_MS), history, now))
        assertTrue(eligible(music("older", lastPlayedDate = now - 4 * DAY_MS), history, now))
        assertTrue(eligible(music("never", lastPlayedDate = -1L), history, now))
    }

    @Test
    fun historyIdsAreFiltered() {
        val now = 10 * DAY_MS
        assertFalse(eligible(music("hit"), setOf("hit"), now))
        assertTrue(eligible(music("miss"), setOf("hit"), now))
    }

    @Test
    fun favoriteMusicGetsHigherPreference() {
        val now = 10 * DAY_MS
        val profile = RecommenderScoring.buildUserProfile(
            recentPlays = listOf(
                music("plain", artistIds = listOf("artist-plain"), lastPlayedDate = now),
                music("liked", artistIds = listOf("artist-liked"), lastPlayedDate = now, favorite = true),
            ),
            nowMs = now,
            dayMs = DAY_MS
        )

        val plain = profile.artistPrefs.getValue("artist-plain")
        val liked = profile.artistPrefs.getValue("artist-liked")
        assertTrue(liked > plain, "收藏歌曲的歌手偏好应高于未收藏歌曲")
        assertEquals(1.0, liked, 1e-9, "收藏歌曲对应的歌手权重应为归一化上限")
    }

    @Test
    fun moreRecentPlayGetsHigherPreference() {
        val now = 10 * DAY_MS
        val profile = RecommenderScoring.buildUserProfile(
            recentPlays = listOf(
                music("fresh", artistIds = listOf("artist-fresh"), lastPlayedDate = now),
                music("stale", artistIds = listOf("artist-stale"), lastPlayedDate = now - 100 * DAY_MS),
            ),
            nowMs = now,
            dayMs = DAY_MS
        )

        assertTrue(
            profile.artistPrefs.getValue("artist-fresh") > profile.artistPrefs.getValue("artist-stale"),
            "越近的播放应获得更高权重"
        )
    }

    @Test
    fun multiArtistPreferenceUsesAverageInsteadOfSum() {
        val prefs = mapOf("a" to 1.0, "b" to 0.0)
        assertEquals(
            0.5,
            RecommenderScoring.averagePreference(listOf("a", "b"), prefs),
            1e-9,
            "多标签应取平均，避免标签多被放大"
        )
        assertEquals(0.0, RecommenderScoring.averagePreference(null, prefs), 1e-9)
        assertEquals(0.0, RecommenderScoring.averagePreference(emptyList(), prefs), 1e-9)
    }

    @Test
    fun scoreWeightsArtistAndGenre() {
        val profile = UserProfile(
            artistPrefs = mapOf("a" to 1.0),
            genrePrefs = mapOf("g" to 1.0),
        )
        assertEquals(
            1.0,
            RecommenderScoring.score(music("both", artistIds = listOf("a"), genreIds = listOf("g")), profile),
            1e-9
        )
        assertEquals(
            0.7,
            RecommenderScoring.score(music("artist-only", artistIds = listOf("a")), profile),
            1e-9
        )
        assertEquals(
            0.0,
            RecommenderScoring.score(music("none"), profile),
            1e-9
        )
    }

    @Test
    fun selectReservesExplorationSlotsAndKeepsOrderForExploit() {
        val scored = (0 until 100).map {
            ScoredMusic(music("id$it"), score = (100 - it).toDouble())
        }

        val result = RecommenderScoring.select(scored, recommendCount = 50, explorationRate = 0.15)

        assertEquals(50, result.size)
        assertEquals(
            (0 until 43).map { "id$it" },
            result.take(43).map { it.itemId },
            "exploit 部分应按分数从高到低取前 43 首"
        )
        assertEquals(result.size, result.map { it.itemId }.toSet().size, "结果不应有重复歌曲")
    }

    @Test
    fun selectWithoutExplorationTakesTopByScore() {
        val scored = (0 until 100).map {
            ScoredMusic(music("id$it"), score = (100 - it).toDouble())
        }

        val result = RecommenderScoring.select(scored, recommendCount = 50, explorationRate = 0.0)

        assertEquals((0 until 50).map { "id$it" }, result.map { it.itemId })
    }

    @Test
    fun selectDeduplicatesByItemId() {
        val scored = listOf(
            ScoredMusic(music("dup"), score = 1.0),
            ScoredMusic(music("dup"), score = 0.9),
            ScoredMusic(music("other"), score = 0.8),
        )

        val result = RecommenderScoring.select(scored, recommendCount = 10, explorationRate = 0.0)

        assertEquals(2, result.size)
        assertEquals(setOf("dup", "other"), result.map { it.itemId }.toSet())
    }

    @Test
    fun selectReturnsAllWhenCandidatesFewerThanRequested() {
        val scored = (0 until 10).map {
            ScoredMusic(music("id$it"), score = (10 - it).toDouble())
        }

        val result = RecommenderScoring.select(scored, recommendCount = 50, explorationRate = 0.15)

        assertEquals(10, result.size)
    }

    /**
     * 统一构造候选过滤参数，默认排除 3 天内的最近播放。
     */
    private fun eligible(music: XyMusic, historyIds: Set<String>, nowMs: Long): Boolean {
        return RecommenderScoring.isEligible(
            music = music,
            historyIds = historyIds,
            nowMs = nowMs,
            excludeDays = 3,
            dayMs = DAY_MS,
            maxDurationMs = SIX_MINUTES_MS,
        )
    }

    /**
     * 构造测试用歌曲，未显式指定时默认从未播放。
     */
    private fun music(
        itemId: String,
        artistIds: List<String>? = null,
        genreIds: List<String>? = null,
        runTimeTicks: Long = 0L,
        lastPlayedDate: Long = -1L,
        playedCount: Int = 0,
        favorite: Boolean = false,
    ): XyMusic {
        return XyMusic(
            itemId = itemId,
            downloadUrl = "",
            connectionId = 1L,
            artistIds = artistIds,
            genreIds = genreIds,
            runTimeTicks = runTimeTicks,
            lastPlayedDate = lastPlayedDate,
            playedCount = playedCount,
            ifFavoriteStatus = favorite,
        )
    }
}
