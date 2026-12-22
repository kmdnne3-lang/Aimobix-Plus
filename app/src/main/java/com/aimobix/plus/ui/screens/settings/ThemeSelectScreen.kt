package com.aimobix.plus.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aimobix.plus.R
import com.aimobix.plus.data.AccentColor
import com.aimobix.plus.ui.components.GradientButton
import com.aimobix.plus.ui.screens.home.stringResourceCompat
import com.aimobix.plus.ui.theme.accentBrush

@Composable
fun ThemeSelectScreen(vm: SettingsViewModel) {
    val settings = vm.settings
    val currentAccent by settings.accent.collectAsState()
    var selected by androidx.compose.runtime.remember {
        androidx.compose.runtime.mutableStateOf(currentAccent)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text(
            text = stringResourceCompat(R.string.theme_select_title),
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(vertical = 12.dp)
        )
        Spacer(Modifier.height(8.dp))

        val items = listOf(
            AccentColor.PURPLE to R.string.theme_purple,
            AccentColor.BLUE to R.string.theme_blue,
            AccentColor.GREEN to R.string.theme_green,
            AccentColor.RED to R.string.theme_red,
            AccentColor.YELLOW to R.string.theme_yellow,
            AccentColor.PINK to R.string.theme_pink
        )

        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
            items.chunked(2).forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    rowItems.forEach { (accent, labelRes) ->
                        ThemeCard(
                            accent = accent,
                            label = stringResourceCompat(labelRes),
                            selected = selected == accent,
                            modifier = Modifier.weight(1f),
                            onClick = { selected = accent }
                        )
                    }
                    if (rowItems.size == 1) {
                        Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))
        GradientButton(
            text = stringResourceCompat(R.string.btn_apply_theme),
            icon = Icons.Rounded.Shield,
            brush = accentBrush(selected, dark = true),
            onClick = {
                settings.setAccent(selected)
            }
        )
    }
}

@Composable
private fun ThemeCard(
    accent: AccentColor,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(96.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(accentBrush(accent, dark = true))
                .then(
                    if (selected) Modifier.border(
                        2.dp,
                        Color.White.copy(alpha = 0.9f),
                        RoundedCornerShape(18.dp)
                    ) else Modifier
                )
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Shield,
                contentDescription = null,
                tint = Color.White.copy(alpha = 0.9f),
                modifier = Modifier.size(38.dp)
            )
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(20.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .size(10.dp)
                .clip(CircleShape)
                .background(com.aimobix.plus.ui.theme.accentBaseColor(accent))
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
