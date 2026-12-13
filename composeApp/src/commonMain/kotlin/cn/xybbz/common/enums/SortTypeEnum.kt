package cn.xybbz.common.enums

import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import xymusic.composeapp.generated.resources.Res
import xymusic.composeapp.generated.resources.album_24px
import xymusic.composeapp.generated.resources.date_range_24px
import xymusic.composeapp.generated.resources.more_time_24px
import xymusic.composeapp.generated.resources.music_note_24px
import xymusic.composeapp.generated.resources.person_24px
import xymusic.composeapp.generated.resources.sort_by_album_name_asc
import xymusic.composeapp.generated.resources.sort_by_album_name_desc
import xymusic.composeapp.generated.resources.sort_by_artist_name_asc
import xymusic.composeapp.generated.resources.sort_by_artist_name_desc
import xymusic.composeapp.generated.resources.sort_by_recently_added_asc
import xymusic.composeapp.generated.resources.sort_by_recently_added_desc
import xymusic.composeapp.generated.resources.sort_by_music_name_asc
import xymusic.composeapp.generated.resources.sort_by_music_name_desc
import xymusic.composeapp.generated.resources.sort_by_premiere_date_asc
import xymusic.composeapp.generated.resources.sort_by_premiere_date_desc

enum class SortTypeEnum(val title: StringResource, val painter: DrawableResource?) {
    /**
     * 最近添加排序
     */
    RECENTLY_ADDED_ASC(Res.string.sort_by_recently_added_asc, Res.drawable.more_time_24px),

    /**
     * 最近添加倒序
     */
    RECENTLY_ADDED_DESC(Res.string.sort_by_recently_added_desc, null),

    /**
     * 按歌曲名称排序
     */
    MUSIC_NAME_ASC(Res.string.sort_by_music_name_asc, Res.drawable.music_note_24px),

    /**
     * 按歌曲名称倒序
     */
    MUSIC_NAME_DESC(Res.string.sort_by_music_name_desc, null),

    /**
     * 按专辑名称排序
     */
    ALBUM_NAME_ASC(Res.string.sort_by_album_name_asc, Res.drawable.album_24px),

    /**
     * 按专辑名称倒序
     */
    ALBUM_NAME_DESC(Res.string.sort_by_album_name_desc, null),

    /**
     * 按艺术家排序
     */
    ARTIST_NAME_ASC(Res.string.sort_by_artist_name_asc, Res.drawable.person_24px),

    /**
     * 按艺术家倒序
     */
    ARTIST_NAME_DESC(Res.string.sort_by_artist_name_desc, null),

    /**
     * 按发行时间正序
     */
    PREMIERE_DATE_ASC(Res.string.sort_by_premiere_date_asc, Res.drawable.date_range_24px),

    /**
     * 按发行时间倒叙
     */
    PREMIERE_DATE_DESC(Res.string.sort_by_premiere_date_desc, null)
}
