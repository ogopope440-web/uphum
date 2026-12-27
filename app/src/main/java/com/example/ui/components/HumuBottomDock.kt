package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberNav
import com.example.ui.theme.BorderGlow
import com.example.ui.theme.NavBarBg
import com.example.ui.theme.TextSecondary

enum class DockTab { HOME, CHAT, HISTORY, SETTINGS }

@Composable
fun HumuBottomDock(
    selectedTab: DockTab,
    onSelectTab: (DockTab) -> Unit,
    onOrbClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        contentAlignment = Alignment.BottomCenter,
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp)
            .height(92.dp)
    ) {
        // Dark rounded pill dock bar
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceAround,
            modifier = Modifier
                .fillMaxWidth()
                .height(68.dp)
                .clip(RoundedCornerShape(34.dp))
                .background(NavBarBg.copy(alpha = 0.96f))
                .border(1.dp, BorderGlow.copy(alpha = 0.55f), RoundedCornerShape(34.dp))
                .padding(horizontal = 10.dp)
        ) {
            DockItem(
                label = "Home",
                icon = Icons.Filled.Home,
                selected = selectedTab == DockTab.HOME,
                tag = "nav_home",
                onClick = { onSelectTab(DockTab.HOME) },
                modifier = Modifier.weight(1f)
            )
            DockItem(
                label = "Chat",
                icon = Icons.Filled.Chat,
                selected = selectedTab == DockTab.CHAT,
                tag = "nav_chat",
                onClick = { onSelectTab(DockTab.CHAT) },
                modifier = Modifier.weight(1f)
            )
            // Center spacer for floating planet orb
            Spacer(modifier = Modifier.width(80.dp))
            DockItem(
                label = "History",
                icon = Icons.Filled.History,
                selected = selectedTab == DockTab.HISTORY,
                tag = "nav_history",
                onClick = { onSelectTab(DockTab.HISTORY) },
                modifier = Modifier.weight(1f)
            )
            DockItem(
                label = "Settings",
                icon = Icons.Filled.Settings,
                selected = selectedTab == DockTab.SETTINGS,
                tag = "nav_settings",
                onClick = { onSelectTab(DockTab.SETTINGS) },
                modifier = Modifier.weight(1f)
            )
        }

        // Floating glowing amethyst-sakura 3D planet orb with soft rose-pink ring
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .offset(y = 0.dp)
                .size(76.dp)
                .clip(CircleShape)
                .background(Color(0xFF150B22))
                .border(3.dp, AmberNav, CircleShape)
                .clickable(onClick = onOrbClick)
                .testTag("dock_voice_orb")
        ) {
            Canvas(modifier = Modifier.size(62.dp)) {
                val r = size.minDimension / 2f
                val center = Offset(size.width / 2f, size.height / 2f)
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color(0xFFFFF1F8),
                            Color(0xFFF5B5DC),
                            Color(0xFFB565FF),
                            Color(0xFF5B218A)
                        ),
                        center = Offset(center.x - r * 0.28f, center.y - r * 0.28f),
                        radius = r * 1.45f
                    ),
                    radius = r,
                    center = center
                )
            }
        }
    }
}

@Composable
private fun DockItem(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    tag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (selected) AmberNav else TextSecondary.copy(alpha = 0.78f)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
        modifier = modifier
            .minimumInteractiveComponentSize()
            .height(58.dp)
            .clip(RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick
            )
            .testTag(tag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = tint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall.copy(
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium
            ),
            color = tint,
            maxLines = 1
        )
        Spacer(Modifier.height(3.dp))
        Box(
            modifier = Modifier
                .width(if (selected) 24.dp else 0.dp)
                .height(3.dp)
                .clip(RoundedCornerShape(2.dp))
                .background(if (selected) AmberNav else Color.Transparent)
        )
    }
}
