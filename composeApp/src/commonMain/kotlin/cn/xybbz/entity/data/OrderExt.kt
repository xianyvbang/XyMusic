package cn.xybbz.entity.data

import cn.xybbz.api.enums.jellyfin.ItemSortBy
import cn.xybbz.api.enums.jellyfin.SortOrder
import cn.xybbz.api.enums.navidrome.OrderType
import cn.xybbz.api.enums.navidrome.SortType
import cn.xybbz.api.enums.plex.PlexSortOrder
import cn.xybbz.api.enums.plex.PlexSortType
import cn.xybbz.common.enums.SortTypeEnum

/**
 * 将SortTypeEnum转换成SearchAndOrder
 * @param [isAlbumList] 是否为专辑列表查询。专辑列表按专辑名/专辑艺术家排序，歌曲列表按曲目所属专辑/艺术家排序。
 */
fun SortTypeEnum?.toSearchAndOrder(isAlbumList: Boolean = false): SearchAndOrder {
    return when (this) {
        SortTypeEnum.RECENTLY_ADDED_ASC -> {
            SearchAndOrder(ItemSortBy.DATE_CREATED)
        }

        SortTypeEnum.RECENTLY_ADDED_DESC -> {
            SearchAndOrder(ItemSortBy.DATE_CREATED, SortOrder.DESCENDING)
        }

        SortTypeEnum.MUSIC_NAME_ASC -> {
            SearchAndOrder()
        }

        SortTypeEnum.MUSIC_NAME_DESC -> {
            SearchAndOrder(order = SortOrder.DESCENDING)
        }

        SortTypeEnum.ALBUM_NAME_ASC -> {
            SearchAndOrder(if (isAlbumList) ItemSortBy.SORT_NAME else ItemSortBy.ALBUM)
        }

        SortTypeEnum.ALBUM_NAME_DESC -> {
            SearchAndOrder(
                if (isAlbumList) ItemSortBy.SORT_NAME else ItemSortBy.ALBUM,
                SortOrder.DESCENDING
            )
        }

        SortTypeEnum.ARTIST_NAME_ASC -> {
            SearchAndOrder(if (isAlbumList) ItemSortBy.ALBUM_ARTIST else ItemSortBy.ARTIST)
        }

        SortTypeEnum.ARTIST_NAME_DESC -> {
            SearchAndOrder(
                if (isAlbumList) ItemSortBy.ALBUM_ARTIST else ItemSortBy.ARTIST,
                SortOrder.DESCENDING
            )
        }

        null -> {
            SearchAndOrder()
        }

        SortTypeEnum.PREMIERE_DATE_ASC -> SearchAndOrder(ItemSortBy.PREMIERE_DATE)
        SortTypeEnum.PREMIERE_DATE_DESC -> SearchAndOrder(
            ItemSortBy.PREMIERE_DATE,
            SortOrder.DESCENDING
        )
    }
}

/**
 * 将SortTypeEnum转换成NavidromeOrder
 */
fun SortTypeEnum?.toNavidromeOrder(): NavidromeOrder{
    return when (this) {
        SortTypeEnum.RECENTLY_ADDED_ASC -> {
            NavidromeOrder(SortType.RECENTLY_ADDED)
        }

        SortTypeEnum.RECENTLY_ADDED_DESC -> {
            NavidromeOrder(SortType.RECENTLY_ADDED, OrderType.DESC)
        }

        SortTypeEnum.MUSIC_NAME_ASC -> {
            NavidromeOrder()
        }

        SortTypeEnum.MUSIC_NAME_DESC -> {
            NavidromeOrder()
        }

        SortTypeEnum.ALBUM_NAME_ASC -> {
            NavidromeOrder(SortType.NAME)
        }

        SortTypeEnum.ALBUM_NAME_DESC -> {
            NavidromeOrder(SortType.NAME, OrderType.DESC)
        }

        SortTypeEnum.ARTIST_NAME_ASC -> {
            NavidromeOrder(SortType.ALBUM_ARTIST)
        }

        SortTypeEnum.ARTIST_NAME_DESC -> {
            NavidromeOrder(SortType.ALBUM_ARTIST, OrderType.DESC)
        }

        null -> {
            NavidromeOrder()
        }

        SortTypeEnum.PREMIERE_DATE_ASC -> NavidromeOrder(SortType.MAX_YEAR)
        SortTypeEnum.PREMIERE_DATE_DESC -> NavidromeOrder(SortType.MAX_YEAR, OrderType.DESC)
    }
}


/**
 * 将SortTypeEnum转换成歌曲使用的NavidromeOrder
 * @param [useRecentlyAdded] 服务端是否支持 media_file 的 recently_added 排序（Navidrome 0.57 起支持）
 */
fun SortTypeEnum?.toNavidromeOrder2(useRecentlyAdded: Boolean = true): NavidromeOrder{
    return when (this) {
        SortTypeEnum.RECENTLY_ADDED_ASC -> {
            NavidromeOrder(
                if (useRecentlyAdded) SortType.RECENTLY_ADDED else SortType.CREATED_AT
            )
        }

        SortTypeEnum.RECENTLY_ADDED_DESC -> {
            NavidromeOrder(
                if (useRecentlyAdded) SortType.RECENTLY_ADDED else SortType.CREATED_AT,
                OrderType.DESC
            )
        }

        SortTypeEnum.MUSIC_NAME_ASC -> {
            NavidromeOrder(sortType = SortType.TITLE)
        }

        SortTypeEnum.MUSIC_NAME_DESC -> {
            NavidromeOrder(sortType = SortType.TITLE, order = OrderType.DESC)
        }

        SortTypeEnum.ALBUM_NAME_ASC -> {
            NavidromeOrder(SortType.ALBUM)
        }

        SortTypeEnum.ALBUM_NAME_DESC -> {
            NavidromeOrder(SortType.ALBUM, OrderType.DESC)
        }

        SortTypeEnum.ARTIST_NAME_ASC -> {
            NavidromeOrder(SortType.ARTIST)
        }

        SortTypeEnum.ARTIST_NAME_DESC -> {
            NavidromeOrder(SortType.ARTIST, OrderType.DESC)
        }

        null -> {
            NavidromeOrder(sortType = SortType.TITLE)
        }

        SortTypeEnum.PREMIERE_DATE_ASC -> NavidromeOrder(SortType.YEAR)
        SortTypeEnum.PREMIERE_DATE_DESC -> NavidromeOrder(SortType.YEAR, OrderType.DESC)
    }
}

/**
 * 将SortTypeEnum转换成PlexOrder
 * @param [isAlbumList] 是否为专辑列表查询。专辑自身名称使用 titleSort，歌曲的所属专辑使用 album.titleSort；
 * 专辑发行时间使用 originallyAvailableAt，歌曲沿用 year。
 */
fun SortTypeEnum?.toPlexOrder(isAlbumList: Boolean = false): PlexOrder{
    return when (this) {
        SortTypeEnum.RECENTLY_ADDED_ASC -> {
            PlexOrder(PlexSortType.ADDED_AT)
        }

        SortTypeEnum.RECENTLY_ADDED_DESC -> {
            PlexOrder(PlexSortType.ADDED_AT, PlexSortOrder.DESCENDING)
        }

        SortTypeEnum.MUSIC_NAME_ASC -> {
            PlexOrder()
        }

        SortTypeEnum.MUSIC_NAME_DESC -> {
            PlexOrder(order = PlexSortOrder.DESCENDING)
        }

        SortTypeEnum.ALBUM_NAME_ASC -> {
            PlexOrder(if (isAlbumList) PlexSortType.TITLE_SORT else PlexSortType.ALBUM_TITLE_SORT)
        }

        SortTypeEnum.ALBUM_NAME_DESC -> {
            PlexOrder(
                if (isAlbumList) PlexSortType.TITLE_SORT else PlexSortType.ALBUM_TITLE_SORT,
                PlexSortOrder.DESCENDING
            )
        }

        SortTypeEnum.ARTIST_NAME_ASC -> {
            PlexOrder(PlexSortType.ARTIST_TITLE_SORT)
        }

        SortTypeEnum.ARTIST_NAME_DESC -> {
            PlexOrder(PlexSortType.ARTIST_TITLE_SORT, PlexSortOrder.DESCENDING)
        }

        null -> {
            PlexOrder()
        }

        SortTypeEnum.PREMIERE_DATE_ASC -> PlexOrder(
            if (isAlbumList) PlexSortType.ORIGINALLY_AVAILABLE_AT else PlexSortType.YEAR
        )
        SortTypeEnum.PREMIERE_DATE_DESC -> PlexOrder(
            if (isAlbumList) PlexSortType.ORIGINALLY_AVAILABLE_AT else PlexSortType.YEAR,
            PlexSortOrder.DESCENDING
        )
    }
}