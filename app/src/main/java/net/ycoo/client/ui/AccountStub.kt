@file:OptIn(ExperimentalMaterial3Api::class)
package net.ycoo.client.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.navigation.NavController
import androidx.navigation.NavGraphBuilder

// 第 4 步替换为真实的登录、我的、回复、发帖等页面
@Composable
fun MeScreen(nav: NavController) {
    Scaffold(topBar = { TopAppBar(title = { Text("我的") }) }) { pad -> EmptyBox("账号功能开发中", Modifier.padding(pad)) }
}

fun NavGraphBuilder.accountRoutes(nav: NavController) {}
