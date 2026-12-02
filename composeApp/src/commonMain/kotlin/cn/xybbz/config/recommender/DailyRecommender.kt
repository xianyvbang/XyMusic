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

import cn.xybbz.api.client.DataSourceManager
import cn.xybbz.localdata.data.music.XyMusic
import cn.xybbz.platform.utils.Log
import kotlin.random.Random
import kotlin.time.Clock
import kotlin.time.Duration.Companion.days
import kotlin.time.DurationUnit

private val DAY_MS = 1.days.toLong(DurationUnit.MILLISECONDS)

/** 推荐候选允许的最长歌曲时长（分钟）。 */
private const val MAX_TRACK_MINUTES = 6

/** 与 runTimeTicks（毫秒）对齐的时长上限。 */
private const val MAX_TRACK_DURATION_MS = MAX_TRACK_MINUTES * 60_000L

/** 用于构建用户画像的最近播放条数上限。 */
private const val RECENT_PLAY_PROFILE_SIZE = 400

/** 按歌手拉取候选时使用的 top 歌手数量。 */
private const val TOP_ARTIST_COUNT = 10

/** 按歌手拉取候选时每页条数。 */
private const val CANDIDATE_ARTIST_PAGE_SIZE = 400

/** 按流派拉取候选时使用的 top 流派数量。 */
private const val TOP_GENRE_COUNT = 6

/** 按流派拉取候选时每页条数。 */
private const val CANDIDATE_GENRE_PAGE_SIZE = 200

data class RecommenderConfig(
    val recentPlayExcludeDays: Long = 3,
    val recommendCount: Int = 50,
    val explorationRate: Double = 0.15, // 探索比例（0..1）
    val maxCandidates: Int = 400 // 为了性能，候选集上限
) {
    init {
        require(recommendCount > 0) { "recommendCount 必须大于 0" }
        require(maxCandidates > 0) { "maxCandidates 必须大于 0" }
        require(recentPlayExcludeDays >= 0) { "recentPlayExcludeDays 不能为负" }
        require(explorationRate in 0.0..1.0) { "explorationRate 必须在 0..1" }
    }
}

/**
 * DailyRecommender: 每次调用 generate() 都会重新生成推荐（基于现有数据）；
 * 但生成过程会先缩小候选集以避免对整个库遍历。
 */
class DailyRecommender(
    private val repo: DataSourceManager,
    private val recentHistory: RecentHistoryCache,
    private val config: RecommenderConfig = RecommenderConfig()
) {

    suspend fun generate() {
        // 统一取一次当前时间，保证画像与过滤使用同一个时间口径。
        val nowMs = Clock.System.now().toEpochMilliseconds()
        // 1) 拉取最近播放用于画像
        val recentPlays = repo.getPlayRecordMusicList(pageSize = RECENT_PLAY_PROFILE_SIZE)
        // 2) 构建用户画像（artist/genre 权重）
        val profile = RecommenderScoring.buildUserProfile(recentPlays, nowMs, DAY_MS)
        // 3) 构建候选集（根据 artist/genre top + 部分随机采样）
        val candidates = buildCandidateSet(profile.artistPrefs, profile.genrePrefs)
        // 4) 先过滤再打分：排除历史、最近播放与超时长歌曲，避免对必然丢弃的候选做无效计算
        // buildCandidateSet 返回的候选已按 itemId 唯一，这里无需再次去重
        val historyIds = recentHistory.snapshot()
        val scored = candidates
            .filter {
                RecommenderScoring.isEligible(
                    music = it,
                    historyIds = historyIds,
                    nowMs = nowMs,
                    excludeDays = config.recentPlayExcludeDays,
                    dayMs = DAY_MS,
                    maxDurationMs = MAX_TRACK_DURATION_MS,
                )
            }
            .map { song ->
                val randomFactor = 1.0 + Random.nextDouble(-0.08, 0.12) // 小扰动
                val finalScore =
                    (RecommenderScoring.SCORE_PREF_WEIGHT * RecommenderScoring.score(song, profile) +
                        RecommenderScoring.SCORE_BASE) * randomFactor
                ScoredMusic(song, finalScore)
            }
        // 5) 排序并应用探索策略
        val result = RecommenderScoring.select(
            scored = scored,
            recommendCount = config.recommendCount,
            explorationRate = config.explorationRate
        )
        Log.i("Recommend", "推荐音乐获取大小:${result.size} ")
        // 更新 recentHistory（异步安全）
        recentHistory.addAll(
            result,
            repo.getConnectionId()
        )
    }

    /**
     * 构建候选集：优先 artist/genre top，再补充随机采样以覆盖全库。
     */
    private suspend fun buildCandidateSet(
        artistPrefs: Map<String, Double>,
        genrePrefs: Map<String, Double>
    ): List<XyMusic> {
        // 取偏好最高的歌手与流派
        val topArtists =
            artistPrefs.entries.sortedByDescending { it.value }.take(TOP_ARTIST_COUNT).map { it.key }
        val topGenres =
            genrePrefs.entries.sortedByDescending { it.value }.take(TOP_GENRE_COUNT).map { it.key }

        val byArtists = repo.getMusicListByArtistIds(
            topArtists,
            pageSize = CANDIDATE_ARTIST_PAGE_SIZE
        ) ?: emptyList()
        val byGenres = repo.selectMusicListByGenreIds(
            topGenres,
            pageSize = CANDIDATE_GENRE_PAGE_SIZE
        ) ?: emptyList()

        // 先拼接再按 itemId 去重，避免 union 额外按全字段相等做一次去重
        val seed = (byArtists + byGenres).distinctBy { it.itemId }.toMutableList()
        // 只在还有剩余额度时随机补充，避免传入负数 pageSize
        val remaining = (config.maxCandidates - seed.size).coerceAtLeast(0)
        if (remaining > 0) {
            repo.getRandomMusicList(pageNum = 0, pageSize = remaining)
                ?.let { randomMusics ->
                    seed.addAll(randomMusics)
                }
        }

        // 限制最大候选数以控制计算量
        return seed.distinctBy { it.itemId }.take(config.maxCandidates)
    }
}
