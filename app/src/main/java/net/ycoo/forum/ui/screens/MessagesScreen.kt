@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import net.ycoo.forum.data.Session
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.PillTabs
import net.ycoo.forum.ui.theme.LocalYcooExtra

@Composable
fun MessagesScreen(nav: NavController) {
    val session by Session.state.collectAsState()
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val kinds = listOf("pms", "notes", "public")
    val titles = listOf("私信", "提醒", "公共消息")
    val extra = LocalYcooExtra.current

    Scaffold(
        containerColor = extra.background,
        topBar = { TopAppBar(title = { Text("消息", fontWeight = FontWeight.Bold) }) },
    ) { pad ->
        if (!session.loggedIn) {
            Column(
                Modifier.padding(pad).fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.AccountCircle, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("登录后查看私信、提醒和公共消息")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { nav.navigate(Routes.LOGIN) }) { Text("登录 / 注册") }
            }
            return@Scaffold
        }
        Column(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            PillTabs(
                items = titles,
                selectedIndex = tab,
                onSelect = { tab = it },
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            )
            val kind = kinds[tab]
            val vm: MyListVm = viewModel(key = "msg_$kind") {
                MyListVm(AppContainer.myContentRepository, AppContainer.interactionRepository)
            }
            LaunchedEffect(kind) { vm.start(kind) }
            MyListBody(nav, vm, Modifier.fillMaxSize())
        }
    }
}
