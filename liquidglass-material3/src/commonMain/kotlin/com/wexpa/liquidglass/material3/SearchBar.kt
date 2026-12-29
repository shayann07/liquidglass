package com.wexpa.liquidglass.material3

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wexpa.liquidglass.CapsuleShape
import com.wexpa.liquidglass.Glass
import com.wexpa.liquidglass.glassEffect

/**
 * A search bar as iOS 26 draws it: a glass capsule field, and below it, while [active], a glass panel
 * with [content] (suggestions, results). Material 3's classic `SearchBar` parameters. As there, back closes an [active]
 * bar with `onActiveChange(false)`; so does Escape.
 */
@Composable
fun SearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = CapsuleShape,
    glass: Glass = GlassMaterialDefaults.regular,
    /** The results panel below the field: frosted, as a sheet is. */
    panelGlass: Glass = GlassMaterialDefaults.panel,
    content: @Composable ColumnScope.() -> Unit = {},
) {
    val ink = MaterialTheme.colorScheme.onSurface
    DismissOnBack(active) { onActiveChange(false) }
    // A text field with the focus keeps Escape from becoming "back" on the web. A menu that is open over the bar is closed first.
    val back = rememberBackRequest()
    val escape = Modifier.onPreviewKeyEvent {
        (active && it.key == Key.Escape).also { mine -> if (mine && it.type == KeyEventType.KeyDown) back?.invoke() ?: onActiveChange(false) }
    }
    // As Material's: a closed bar has no focus, so that the next tap on the field opens it again.
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(active) { if (!active && focused) focus.clearFocus() }
    Column(modifier.then(escape).fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp).glassEffect(if (enabled) glass.interactive() else glass, shape).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingIcon?.let { InkOnGlass(ink.copy(alpha = .7f), icon = true, content = it) }
            if (leadingIcon != null) Spacer(Modifier.width(8.dp))
            Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                if (query.isEmpty() && placeholder != null) {
                    InkOnGlass(ink.copy(alpha = .5f)) {
                        ProvideTextStyle(MaterialTheme.typography.bodyLarge) { placeholder() }
                    }
                }
                InkOnGlass(MaterialTheme.colorScheme.primary, icon = true) {
                    val cursor = LocalContentColor.current
                    InkOnGlass(ink) {
                        BasicTextField(
                            value = query, onValueChange = onQueryChange, enabled = enabled, singleLine = true,
                            textStyle = MaterialTheme.typography.bodyLarge.copy(color = LocalContentColor.current),
                            cursorBrush = SolidColor(cursor),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { onSearch(query) }),
                            modifier = Modifier.fillMaxWidth().onFocusChanged { focused = it.isFocused; if (it.isFocused) onActiveChange(true) },
                        )
                    }
                }
            }
            if (trailingIcon != null) Spacer(Modifier.width(8.dp))
            trailingIcon?.let { InkOnGlass(ink.copy(alpha = .7f), icon = true, content = it) }
        }
        if (active) {
            Spacer(Modifier.height(8.dp))
            Column(Modifier.fillMaxWidth().glassEffect(panelGlass, RoundedCornerShape(26.dp)).padding(vertical = 8.dp)) {
                OnGlassPanel { InkInPlace(ink) { content() } }
            }
        }
    }
}

/** The docked search bar: the same glass field and panel, inline in the layout. */
@Composable
fun DockedSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSearch: (String) -> Unit,
    active: Boolean,
    onActiveChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    shape: Shape = CapsuleShape,
    glass: Glass = GlassMaterialDefaults.regular,
    panelGlass: Glass = GlassMaterialDefaults.panel,
    content: @Composable ColumnScope.() -> Unit = {},
) = SearchBar(query, onQueryChange, onSearch, active, onActiveChange, modifier, enabled, placeholder, leadingIcon,
    trailingIcon, shape, glass, panelGlass, content)
