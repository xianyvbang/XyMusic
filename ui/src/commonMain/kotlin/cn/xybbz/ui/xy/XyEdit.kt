/*
 * SaltUI
 * Copyright (C) 2023 Moriafly
 *
 * Modifications Copyright (C) 2026 xianyvbang
 * Modified by xybbz on 2026-02-12.
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package cn.xybbz.ui.xy

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicSecureTextField
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldDecorator
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.TextFieldValue
import cn.xybbz.ui.theme.XyTheme

/**
 * 输入框
 *
 * @param text 文本
 * @param onChange 当文本改变时调用
 * @param modifier modifier
 * @param hint 提示
 * @param hintColor [hint] 文本颜色
 * @param showHintWhenFocused 聚焦时是否继续显示 [hint]
 * @param readOnly 只读模式
 * @param paddingValues 边缘填充, 线条流畅的 IME
 * @param keyboardOptions 键盘选项
 * @param onKeyboardAction 输入法动作回调（替代已废弃的 keyboardActions 参数）
 * @param inputTransformation 输入内容过滤（替代在 onChange 中过滤输入的老写法）
 * @param singleLine 单行模式（密码输入框固定单行）
 * @param textContentAlignment 文本内容对齐方式
 * @param textStyle 文本样式
 * @param outputTransformation 展示内容转换（替代已废弃的 visualTransformation 参数）
 * @param actionContent 行动内容
 * @param leadingContent 前置内容
 * @param textObfuscationMode 密码遮罩模式，非 null 时使用安全输入框 [BasicSecureTextField]
 */
@Composable
fun XyEdit(
    text: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f),
    hint: String? = null,
    hintColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showHintWhenFocused: Boolean = true,
    readOnly: Boolean = false,
    paddingValues: PaddingValues = PaddingValues(
        horizontal = XyTheme.dimens.innerHorizontalPadding,
        vertical = XyTheme.dimens.innerVerticalPadding
    ),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
    singleLine: Boolean = false,
    textContentAlignment: Alignment = Alignment.TopStart,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
    outputTransformation: OutputTransformation? = null,
    actionContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    textObfuscationMode: TextObfuscationMode? = null,
) {
    // 新版输入状态：承载输入法输入、光标、选区与组合态
    val state = rememberTextFieldState(initialText = text)
    // 外部最新文本，供内部输入回调时对比使用，避免闭包捕获过期值
    val latestText by rememberUpdatedState(text)

    // 外部文本变化时（清空按钮、外部赋值等）同步到内部状态
    LaunchedEffect(text) {
        if (state.text.toString() != text) {
            state.setTextAndPlaceCursorAtEnd(text)
        }
    }

    // 内部输入变化时回调外部，跳过与外部值一致的变更，避免重复回调
    LaunchedEffect(state) {
        snapshotFlow { state.text.toString() }.collect { newText ->
            if (newText != latestText) {
                onChange(newText)
            }
        }
    }

    XyEditContent(
        state = state,
        modifier = modifier,
        backgroundColor = backgroundColor,
        hint = hint,
        hintColor = hintColor,
        showHintWhenFocused = showHintWhenFocused,
        readOnly = readOnly,
        paddingValues = paddingValues,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        inputTransformation = inputTransformation,
        singleLine = singleLine,
        textContentAlignment = textContentAlignment,
        textStyle = textStyle,
        outputTransformation = outputTransformation,
        actionContent = actionContent,
        leadingContent = leadingContent,
        textObfuscationMode = textObfuscationMode
    )
}

/**
 * 输入框（携带光标与选区的文本状态版本）
 *
 * @param text 文本状态
 * @param onChange 当文本状态改变时调用
 * @param modifier modifier
 * @param hint 提示
 * @param hintColor [hint] 文本颜色
 * @param showHintWhenFocused 聚焦时是否继续显示 [hint]
 * @param readOnly 只读模式
 * @param paddingValues 边缘填充, 线条流畅的 IME
 * @param keyboardOptions 键盘选项
 * @param onKeyboardAction 输入法动作回调（替代已废弃的 keyboardActions 参数）
 * @param inputTransformation 输入内容过滤（替代在 onChange 中过滤输入的老写法）
 * @param singleLine 单行模式
 * @param textContentAlignment 文本内容对齐方式
 * @param textStyle 文本样式
 * @param outputTransformation 展示内容转换（替代已废弃的 visualTransformation 参数）
 * @param actionContent 行动内容
 * @param leadingContent 前置内容
 * @param textObfuscationMode 密码遮罩模式，非 null 时使用安全输入框 [BasicSecureTextField]
 */
@Composable
fun XyEdit(
    text: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    modifier: Modifier = Modifier,
    backgroundColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.1f),
    hint: String? = null,
    hintColor: Color = MaterialTheme.colorScheme.onSurfaceVariant,
    showHintWhenFocused: Boolean = true,
    readOnly: Boolean = false,
    paddingValues: PaddingValues = PaddingValues(
        horizontal = XyTheme.dimens.innerHorizontalPadding,
        vertical = XyTheme.dimens.innerVerticalPadding
    ),
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
    inputTransformation: InputTransformation? = null,
    singleLine: Boolean = false,
    textContentAlignment: Alignment = Alignment.TopStart,
    textStyle: TextStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
    outputTransformation: OutputTransformation? = null,
    actionContent: (@Composable () -> Unit)? = null,
    leadingContent: (@Composable () -> Unit)? = null,
    textObfuscationMode: TextObfuscationMode? = null,
) {
    // 新版输入状态：初始文本与选区来自外部传入值
    val state = rememberTextFieldState(
        initialText = text.text,
        initialSelection = text.selection
    )
    // 外部最新取值，供内部输入回调时对比使用，避免闭包捕获过期值
    val latestValue by rememberUpdatedState(text)

    // 外部取值变化时（外部赋值、清空等）同步文本与光标到内部状态
    LaunchedEffect(text) {
        if (state.text.toString() != text.text) {
            state.edit {
                replace(0, length, text.text)
                selection = text.selection
            }
        } else if (state.selection != text.selection) {
            state.edit { selection = text.selection }
        }
    }

    // 内部输入变化时回调外部，跳过与外部值一致的变更，避免重复回调
    LaunchedEffect(state) {
        snapshotFlow {
            TextFieldValue(text = state.text.toString(), selection = state.selection)
        }.collect { newValue ->
            if (newValue.text != latestValue.text || newValue.selection != latestValue.selection) {
                onChange(newValue)
            }
        }
    }

    XyEditContent(
        state = state,
        modifier = modifier,
        backgroundColor = backgroundColor,
        hint = hint,
        hintColor = hintColor,
        showHintWhenFocused = showHintWhenFocused,
        readOnly = readOnly,
        paddingValues = paddingValues,
        keyboardOptions = keyboardOptions,
        onKeyboardAction = onKeyboardAction,
        inputTransformation = inputTransformation,
        singleLine = singleLine,
        textContentAlignment = textContentAlignment,
        textStyle = textStyle,
        outputTransformation = outputTransformation,
        actionContent = actionContent,
        leadingContent = leadingContent,
        textObfuscationMode = textObfuscationMode
    )
}

/**
 * 输入框内容实现
 *
 * 统一承载两种重载的布局与装饰逻辑，内部使用新版 [TextFieldState] 输入状态。
 *
 * @param state 输入状态
 * @param modifier modifier
 * @param backgroundColor 背景色
 * @param hint 提示
 * @param hintColor [hint] 文本颜色
 * @param showHintWhenFocused 聚焦时是否继续显示 [hint]
 * @param readOnly 只读模式
 * @param paddingValues 边缘填充
 * @param keyboardOptions 键盘选项
 * @param onKeyboardAction 输入法动作回调
 * @param inputTransformation 输入内容过滤
 * @param singleLine 单行模式
 * @param textContentAlignment 文本内容对齐方式
 * @param textStyle 文本样式
 * @param outputTransformation 展示内容转换
 * @param actionContent 行动内容
 * @param leadingContent 前置内容
 * @param textObfuscationMode 密码遮罩模式，非 null 时切换为安全输入框
 */
@Composable
private fun XyEditContent(
    state: TextFieldState,
    modifier: Modifier,
    backgroundColor: Color,
    hint: String?,
    hintColor: Color,
    showHintWhenFocused: Boolean,
    readOnly: Boolean,
    paddingValues: PaddingValues,
    keyboardOptions: KeyboardOptions,
    onKeyboardAction: KeyboardActionHandler?,
    inputTransformation: InputTransformation?,
    singleLine: Boolean,
    textContentAlignment: Alignment,
    textStyle: TextStyle,
    outputTransformation: OutputTransformation?,
    actionContent: (@Composable () -> Unit)?,
    leadingContent: (@Composable () -> Unit)?,
    textObfuscationMode: TextObfuscationMode?,
) {
    // 聚焦状态：控制提示文案是否继续展示
    var isFocused by remember { mutableStateOf(false) }
    // 外层修饰：聚焦监听 + 内边距，普通输入框与安全输入框共用
    val contentModifier = modifier
        .onFocusChanged { isFocused = it.isFocused }
        .padding(paddingValues)
    // 光标颜色，普通输入框与安全输入框共用
    val cursorBrush = SolidColor(MaterialTheme.colorScheme.primary)
    // 装饰内容：前置内容、提示文案与尾部操作，普通输入框与安全输入框共用
    val contentDecorator = TextFieldDecorator { innerTextField ->
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(XyTheme.dimens.corner))
                .background(color = backgroundColor),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Spacer(modifier = Modifier.width(XyTheme.dimens.contentPadding))
            leadingContent?.invoke()
            Spacer(modifier = Modifier.width(XyTheme.dimens.contentPadding))
            Box(
                modifier = Modifier
                    .weight(1f)
                    .padding(vertical = XyTheme.dimens.contentPadding),
                contentAlignment = textContentAlignment
            ) {
                innerTextField()
                if (hint != null && state.text.isEmpty() && (showHintWhenFocused || !isFocused)) {
                    XyTextSub(
                        text = hint,
                        color = hintColor,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            if (actionContent != null) {
                actionContent()
            }
            Spacer(modifier = Modifier.width(XyTheme.dimens.contentPadding))
        }
    }

    if (textObfuscationMode != null) {
        // 密码场景使用专门的安全输入框，自带遮蔽、单行与安全限制
        BasicSecureTextField(
            state = state,
            modifier = contentModifier,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            cursorBrush = cursorBrush,
            decorator = contentDecorator,
            textObfuscationMode = textObfuscationMode
        )
    } else {
        BasicTextField(
            state = state,
            modifier = contentModifier,
            readOnly = readOnly,
            inputTransformation = inputTransformation,
            textStyle = textStyle,
            keyboardOptions = keyboardOptions,
            onKeyboardAction = onKeyboardAction,
            lineLimits = if (singleLine) {
                TextFieldLineLimits.SingleLine
            } else {
                TextFieldLineLimits.Default
            },
            cursorBrush = cursorBrush,
            outputTransformation = outputTransformation,
            decorator = contentDecorator
        )
    }
}
