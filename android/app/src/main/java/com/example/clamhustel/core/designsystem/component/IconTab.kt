package com.example.clamhustel.core.designsystem.component

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.example.clamhustel.ui.theme.Glass

// Same selection animation as the bottom dock (GlassNavDock).
@Composable
fun IconTab(selected: Boolean, title: String, icon: ImageVector, onClick: () -> Unit) {
    val colors = Glass.colors
    val width by animateDpAsState(
        targetValue = if (selected) 68.dp else 52.dp,
        animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessMedium),
        label = "tabWidth"
    )
    val tint by animateColorAsState(if (selected) colors.accentAlt else colors.textSecondary, tween(180), label = "tabTint")
    val fill by animateColorAsState(if (selected) colors.surfaceRaised else Color.Transparent, tween(200), label = "tabFill")
    val edge by animateColorAsState(if (selected) colors.borderFocal else Color.Transparent, tween(200), label = "tabEdge")

    Box(modifier = Modifier.fillMaxWidth().height(60.dp), contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .width(width)
                .height(48.dp)
                .clip(CircleShape)
                .background(fill, CircleShape)
                .border(1.dp, edge, CircleShape)
                .selectable(selected = selected, role = Role.Tab, onClick = onClick),
            contentAlignment = Alignment.Center
        ) {
            // The name is not shown, but screen readers still need it.
            Icon(imageVector = icon, contentDescription = title, tint = tint, modifier = Modifier.size(26.dp))
        }
    }
}
