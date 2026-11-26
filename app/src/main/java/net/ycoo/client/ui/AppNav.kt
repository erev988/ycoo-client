package net.ycoo.client.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import net.ycoo.client.data.Repo
import net.ycoo.client.data.Session

private data class Tab(val route: String, val label: String, val icon: ImageVector)
private val tabs = listOf(
    Tab(Routes.HOME, "首页", Icons.Default.Home),
    Tab(Routes.FORUMS, "社区", Icons.Default.Forum),
    Tab(Routes.ME, "我的", Icons.Default.Person),
)

private fun str(name: String, def: String = "") = navArgument(name) { type = NavType.StringType; defaultValue = def }

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val ctx = LocalContext.current
    val uriHandler = remember(nav) { AppUriHandler(nav, ctx) }
    LaunchedEffect(Unit) { Repo.refreshSession() }
    val entry by nav.currentBackStackEntryAsState()
    val current = entry?.destination
    val showBar = tabs.any { t -> current?.hierarchy?.any { it.route == t.route } == true }
    val session by Session.state.collectAsState()

    CompositionLocalProvider(LocalUriHandler provides uriHandler) {
        androidx.compose.material3.Scaffold(
            bottomBar = {
                if (showBar) NavigationBar {
                    for (t in tabs) {
                        val selected = current?.hierarchy?.any { it.route == t.route } == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = {
                                nav.navigate(t.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true; restoreState = true
                                }
                            },
                            icon = {
                                val unread = if (t.route == Routes.ME) session.newPm + session.newPrompt else 0
                                if (unread > 0) BadgedBox(badge = { Badge { Text("$unread") } }) { Icon(t.icon, null) } else Icon(t.icon, null)
                            },
                            label = { Text(t.label) },
                        )
                    }
                }
            },
        ) { pad ->
            // 子页面自带 Scaffold，这里只留出底栏的高度
            Box(Modifier.fillMaxSize().padding(bottom = if (showBar) pad.calculateBottomPadding() else androidx.compose.ui.unit.Dp(0f))) {
                AppNavHost(nav)
            }
        }
    }
}

@Composable
private fun AppNavHost(nav: NavHostController) {
    NavHost(nav, startDestination = Routes.HOME) {
        composable(Routes.HOME) { HomeScreen(nav) }
        composable(Routes.FORUMS) { ForumsScreen(nav) }
        composable(Routes.ME) { MeScreen(nav) }
        composable("forum?fid={fid}", listOf(str("fid"))) { ForumScreen(nav, it.arguments?.getString("fid").orEmpty()) }
        composable("thread?tid={tid}&pid={pid}", listOf(str("tid"), str("pid"))) { ThreadScreen(nav, it.arguments?.getString("tid").orEmpty()) }
        composable("user?uid={uid}", listOf(str("uid"))) { UserScreen(nav, it.arguments?.getString("uid").orEmpty()) }
        composable("search?q={q}&kind={kind}", listOf(str("q"), str("kind"))) {
            SearchScreen(nav, it.arguments?.getString("q").orEmpty(), it.arguments?.getString("kind").orEmpty())
        }
        composable("web?url={url}&title={title}", listOf(str("url"), str("title"))) {
            WebScreen(nav, it.arguments?.getString("url").orEmpty(), it.arguments?.getString("title").orEmpty())
        }
        composable("image?url={url}", listOf(str("url"))) { ImageScreen(nav, it.arguments?.getString("url").orEmpty()) }
        accountRoutes(nav)
    }
}
