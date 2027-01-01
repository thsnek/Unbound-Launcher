/*
 * Copyright (C) 2025 The Android Open Source Project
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

package com.android.launcher3.widgetpicker.theme

import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import com.android.launcher3.Custom
import com.android.launcher3.R
import com.android.launcher3.util.compose.textStyleFromResource
import com.android.launcher3.widgetpicker.ui.theme.WidgetPickerTextStyles

/**
 * Parses styles from resources (R.style) to prepare [WidgetPickerTextStyles] for use in compose
 * theme for widget picker.
 */
@Composable
fun launcherWidgetPickerTextStyles(): WidgetPickerTextStyles {
    val customFamily = Custom.typeface(LocalContext.current)?.let { FontFamily(it) }
    @Composable
    fun styled(resId: Int): TextStyle {
        val base = textStyleFromResource(resId)
        return if (customFamily != null) base.copy(fontFamily = customFamily) else base
    }

    val searchBarTextStyle = styled(R.style.WidgetSearchBarText)
    val widgetHeaderTitleStyle = styled(R.style.WidgetListHeader_Title)
    val widgetHeaderSubTitleStyle = styled(R.style.WidgetListHeader_SubTitle)

    return WidgetPickerTextStyles(
        sheetTitle = styled(R.style.WidgetsTitle),
        sheetDescription = styled(R.style.WidgetPickerDescription),
        expandableListHeaderTitle = widgetHeaderTitleStyle,
        expandableListHeaderSubTitle = widgetHeaderSubTitleStyle,
        unSelectedListHeaderTitle = widgetHeaderTitleStyle,
        selectedListHeaderTitle = styled(R.style.WidgetListHeader_Title_Selected),
        unSelectedListHeaderSubTitle = widgetHeaderSubTitleStyle,
        selectedListHeaderSubTitle = styled(R.style.WidgetListHeader_SubTitle_Selected),
        widgetLabel = styled(R.style.WidgetLabel),
        widgetDescription = styled(R.style.WidgetDescription),
        widgetSpanText = styled(R.style.WidgetDims),
        addWidgetButtonLabel = styled(R.style.WidgetAddButton),
        toolbarUnSelectedTabLabel = styled(R.style.WidgetToolbarTabLabel),
        toolbarSelectedTabLabel = styled(R.style.WidgetToolbarTabLabel_Selected),
        searchBarText = searchBarTextStyle,
        searchBarPlaceholderText = searchBarTextStyle,
        noWidgetsErrorText = styled(R.style.WidgetErrorText),
    )
}
