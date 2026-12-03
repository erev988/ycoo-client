package net.ycoo.forum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ycoo.forum.data.Repo
import net.ycoo.forum.data.Space
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.friendly

@Composable
fun ProfileScreen(nav: NavController, uid: String) {
    var space by remember(uid) { mutableStateOf<Space?>(null) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var loading by remember(uid) { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }

    LaunchedEffect(uid, reload) {
        loading = true; error = null
        runCatching { Repo.profile(uid.ifBlank { null }) }
            .onSuccess { space = it }
            .onFailure { error = it.friendly() }
        loading = false
    }

    Scaffold(topBar = { BackBar(nav, "用户资料") }) { pad ->
        when {
            loading -> LoadingBox(Modifier.padding(pad))
            error != null -> ErrorBox(error!!, onRetry = { reload++ }, modifier = Modifier.padding(pad))
            space != null -> {
                val s = space!!
                Column(
                    Modifier.padding(pad).fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Avatar(s.uid, 64.dp)
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(s.username.ifBlank { "用户 ${s.uid}" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                            val group = stripHtml(s.group?.grouptitle.orEmpty())
                            if (group.isNotEmpty()) Text(group, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                            Text("UID: ${s.uid}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (s.bio.isNotBlank()) {
                        Text(stripHtml(s.bio), style = MaterialTheme.typography.bodyMedium)
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatRow("总积分", s.credits)
                            HorizontalDivider()
                            StatRow("经验", s.extcredits2)
                            StatRow("贡献", s.extcredits3)
                            StatRow("星币", s.extcredits4)
                        }
                    }
                    Card(Modifier.fillMaxWidth()) {
                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StatRow("发帖数", s.posts)
                            StatRow("主题数", s.threads)
                            StatRow("精华帖", s.digestposts)
                            StatRow("在线时长", "${s.oltime} 小时")
                            if (s.regdate.isNotBlank()) StatRow("注册时间", s.regdate)
                            StatRow("粉丝", s.follower)
                            StatRow("关注", s.following)
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
        }
    }
}

@Composable
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}
