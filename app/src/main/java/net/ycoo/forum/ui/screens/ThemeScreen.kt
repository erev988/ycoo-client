@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.theme.Palette
import net.ycoo.forum.ui.theme.PaletteColors_
import net.ycoo.forum.ui.theme.ThemeController
import net.ycoo.forum.ui.theme.ThemeMode

@Composable
fun ThemeScreen(nav: NavController) {
    val prefs by ThemeController.state.collectAsState()
    val extra = LocalYcooExtra.current
    Scaffold(
        containerColor = extra.background,
        topBar = { BackBar(nav, "外观") },
    ) { pad ->
        Column(
            Modifier.padding(pad).fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp),
        ) {
            SectionHeader("配色", subtitle = "默认 浅灰冷", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 4.dp))
            AppCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentPadding = PaddingValues(vertical = 4.dp)) {
                Palette.entries.forEach { p ->
                    PaletteRow(
                        palette = p,
                        selected = prefs.palette == p,
                        isDark = viewIsDarkForSwatch(prefs.mode),
                        onClick = { ThemeController.setPalette(p) },
                    )
                }
            }

            SectionHeader("深色模式", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 18.dp, bottom = 4.dp))
            AppCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentPadding = PaddingValues(14.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemeMode.entries.forEach { m ->
                        val sel = prefs.mode == m
                        Text(
                            m.label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (sel) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .weight(1f)
                                .background(if (sel) MaterialTheme.colorScheme.primary else extra.sunken, RoundedCornerShape(50))
                                .clickable { ThemeController.setMode(m) }
                                .padding(vertical = 10.dp),
                            textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        )
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            Text(
                "配色与深色模式会立即生效，并记住你的选择。",
                style = MaterialTheme.typography.labelSmall,
                color = extra.faint,
                modifier = Modifier.padding(horizontal = 20.dp),
            )
        }
    }
}

@Composable
private fun viewIsDarkForSwatch(mode: ThemeMode): Boolean = when (mode) {
    ThemeMode.DARK -> true
    ThemeMode.LIGHT -> false
    ThemeMode.SYSTEM -> androidx.compose.foundation.isSystemInDarkTheme()
}

@Composable
private fun PaletteRow(palette: Palette, selected: Boolean, isDark: Boolean, onClick: () -> Unit) {
    val cols = PaletteColors_.of(palette, isDark)
    val extra = LocalYcooExtra.current
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 双色样片：底色 + 点缀
        Box(Modifier.size(30.dp).clip(CircleShape).background(cols.background).border(1.dp, cols.outline, CircleShape)) {
            Box(Modifier.size(13.dp).clip(CircleShape).background(cols.accent).align(Alignment.Center))
        }
        Spacer(Modifier.width(14.dp))
        Text(palette.label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        if (selected) {
            Icon(Icons.Default.Check, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
        } else {
            Spacer(Modifier.size(20.dp))
        }
    }
}
