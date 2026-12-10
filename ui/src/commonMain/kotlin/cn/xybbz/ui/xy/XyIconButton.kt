package cn.xybbz.ui.xy

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonColors
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import cn.xybbz.ui.ext.composeClick
import cn.xybbz.ui.ext.platformHoverClickable

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun XyIconButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    colors: IconButtonColors = IconButtonDefaults.iconButtonColors(),
    interactionSource: MutableInteractionSource? = null,
    content: @Composable () -> Unit
) {
    val buttonInteractionSource = interactionSource ?: remember { MutableInteractionSource() }
    // 图标按钮统一做点击防抖，避免连点重复触发收藏、删除、弹层等业务副作用
    val debouncedOnClick = composeClick { onClick() }

    IconButton(
        onClick = debouncedOnClick,
        modifier = Modifier
//            .size(IconButtonDefaults.smallIconSize)
            .then(modifier)
            .platformHoverClickable(
                interactionSource = buttonInteractionSource,
                enabled = enabled,
            ),
        enabled = enabled,
        colors = colors,
        interactionSource = buttonInteractionSource,
        content = content
    )
}
