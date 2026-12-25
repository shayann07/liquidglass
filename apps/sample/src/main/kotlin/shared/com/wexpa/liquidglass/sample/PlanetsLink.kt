package com.wexpa.liquidglass.sample

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The way from Atlas Studio to the planets app on the desktop and the web, where there is no system back. Not glass: it is not part of the scene. */
@Composable
fun PlanetsLink(modifier: Modifier = Modifier, onClick: () -> Unit) =
    Box(modifier.padding(16.dp).clip(RoundedCornerShape(24.dp)).background(Color(0xB3000000)).clickable(role = Role.Button, onClick = onClick)
        .defaultMinSize(minHeight = 48.dp).padding(horizontal = 20.dp), Alignment.Center) {
        BasicText("Planets", style = TextStyle(Color.White, 14.sp))
    }
