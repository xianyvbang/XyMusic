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

package cn.xybbz.database.converter

import androidx.room.TypeConverter
import cn.xybbz.platform.constants.PlatformConstants

class IntListTypeConverter {

    @TypeConverter
    fun intListToString(list: List<Int>?): String? {
        return list?.joinToString(PlatformConstants.ARTIST_DELIMITER)
    }

    @TypeConverter
    fun stringToIntList(value: String?): List<Int>? {
        return value?.split(PlatformConstants.ARTIST_DELIMITER)?.map { it.toInt() }
    }
}
