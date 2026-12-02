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
import kotlin.math.log10

/**
 * 用户画像：歌手与流派的偏好权重，取值归一化到 [0,1]。
 */
internal data class UserProfile(
    val artistPrefs: Map<String, Double>,
    val genrePrefs: Map<String, Double>,
)

/**
 * 带分数的候选歌曲。
 */
internal data class ScoredMusic(
    val music: XyMusic,
    val score: Double,
)

/**
 * 推荐算法的纯计算部分。
 * 不依赖网络、数据库与协程，便于单元测试。
 */
internal object RecommenderScoring {

    /** 评分中用户偏好分的权重。 */
    const val SCORE_PREF_WEIGHT = 0.85

    /** 评分基础分，保证没有偏好标签的歌曲仍有被选中的机会。 */
    const val SCORE_BASE = 0.15

    /**
     * 构建用户画像。
     * 权重设计：越近的播放、越多的播放次数、收藏状态都会提升权重。
     */
    fun buildUserProfile(recentPlays: List<XyMusic>, nowMs: Long, dayMs: Long): UserProfile {
        val artistScore = mutableMapOf<String, Double>()
        val genreScore = mutableMapOf<String, Double>()

        recentPlays.forEach { s ->
            val recencyWeight =
                if (s.lastPlayedDate <= 0L) 0.0 else 1.0 / (1.0 + (nowMs - s.lastPlayedDate).toDouble() / dayMs)
            val base = 1.0 + log10((s.playedCount + 1).toDouble()) // playcount 的次级增长
            val likedBoost = if (s.ifFavoriteStatus) 1.0 else 0.0
            val add = base * (0.6 * recencyWeight + 0.4) + likedBoost

            s.artistIds?.forEach {
                artistScore[it] = (artistScore[it] ?: 0.0) + add
            }
            s.genreIds?.forEach {
                genreScore[it] = (genreScore[it] ?: 0.0) + add * 0.8
            }
        }

        normalizeMap(artistScore)
        normalizeMap(genreScore)
        return UserProfile(artistScore, genreScore)
    }

    /**
     * 判断候选歌曲是否参与打分。
     * 依次排除：已在推荐历史中、最近 N 天内播放过、时长超过上限。
     */
    fun isEligible(
        music: XyMusic,
        historyIds: Set<String>,
        nowMs: Long,
        excludeDays: Long,
        dayMs: Long,
        maxDurationMs: Long,
    ): Boolean {
        if (music.itemId in historyIds) return false
        // lastPlayedDate <= 0 表示从未播放，不参与最近播放排除
        if (music.lastPlayedDate > 0L) {
            val daysSince = (nowMs - music.lastPlayedDate) / dayMs
            if (daysSince < excludeDays) return false
        }
        return music.runTimeTicks <= maxDurationMs
    }

    /**
     * 计算单曲偏好分：歌手占 0.7、流派占 0.3。
     * 多标签取平均，避免标签多的歌曲被自然放大。
     */
    fun score(music: XyMusic, profile: UserProfile): Double {
        val artistScore = averagePreference(music.artistIds, profile.artistPrefs)
        val genreScore = averagePreference(music.genreIds, profile.genrePrefs)
        return 0.7 * artistScore + 0.3 * genreScore
    }

    /**
     * 计算标签的平均偏好，空标签返回 0。
     */
    fun averagePreference(ids: List<String>?, prefs: Map<String, Double>): Double {
        if (ids.isNullOrEmpty()) return 0.0
        return ids.sumOf { prefs[it] ?: 0.0 } / ids.size
    }

    /**
     * 从已打分的候选里挑选结果：优先高分，再按探索比例从剩余候选中随机抽取。
     */
    fun select(
        scored: List<ScoredMusic>,
        recommendCount: Int,
        explorationRate: Double
    ): List<XyMusic> {
        if (recommendCount <= 0 || scored.isEmpty()) return emptyList()

        val n = recommendCount
        val exploreCount = (n * explorationRate).toInt().coerceIn(0, n)
        val exploitCount = (n - exploreCount).coerceAtLeast(0)

        // 先按分数排序并按 itemId 去重，保证 exploit 与 exploration 不会混入重复歌曲
        val ranked = scored.sortedByDescending { it.score }.map { it.music }.distinctBy { it.itemId }
        val exploit = ranked.take(exploitCount)
        // 探索只从「未被 exploit 选中」的剩余候选里取，避免去重后数量不足
        val exploration = ranked.drop(exploitCount).shuffled().take(n - exploit.size)
        return (exploit + exploration).take(n)
    }

    /**
     * 将权重表归一化到 [0,1]。
     */
    private fun normalizeMap(map: MutableMap<String, Double>) {
        val max = map.values.maxOrNull() ?: return
        if (max <= 0.0) return
        map.keys.forEach { key ->
            map[key] = (map[key] ?: 0.0) / max
        }
    }
}
