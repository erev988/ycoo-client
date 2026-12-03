package net.ycoo.forum.ui

import android.net.Uri
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import net.ycoo.forum.ui.screens.ForumScreen
import net.ycoo.forum.ui.screens.ForumsScreen
import net.ycoo.forum.ui.screens.ComposeScreen
import net.ycoo.forum.ui.screens.HomeScreen
import net.ycoo.forum.ui.screens.ImageViewerScreen
import net.ycoo.forum.ui.screens.LoginScreen
import net.ycoo.forum.ui.screens.MessagesScreen
import net.ycoo.forum.ui.screens.MineScreen
import net.ycoo.forum.ui.screens.PmScreen
import net.ycoo.forum.ui.screens.SearchScreen
import net.ycoo.forum.ui.screens.SignScreen
import net.ycoo.forum.ui.screens.MyListScreen
import net.ycoo.forum.ui.screens.ProfileScreen
import net.ycoo.forum.ui.screens.RankScreen
import net.ycoo.forum.ui.screens.ThreadScreen
import net.ycoo.forum.ui.screens.WebScreen

/** 底部四个主标签 */
enum class Tab(val route: String, val label: String, val icon: ImageVector) {
    Home("home", "首页", Icons.Outlined.Home),
    Forums("forums", "社区", Icons.Outlined.Forum),
    Messages("messages", "消息", Icons.Outlined.ChatBubbleOutline),
    Mine("mine", "我的", Icons.Outlined.Person),
}

/** 路由。参数用 query 传，避免标题里的特殊字符破坏路径。 */
object Routes {
    const val LOGIN = "login"
    const val SEARCH = "search"
    fun thread(tid: String, pid: String = "") = "thread?tid=$tid&pid=$pid"
    fun forum(fid: String, name: String = "") = "forum?fid=$fid&name=${Uri.encode(name)}"
    fun user(uid: String) = "user?uid=$uid"
    fun search(q: String = "", kind: String = "") = "search?q=${Uri.encode(q)}&kind=$kind"
    fun web(url: String, title: String = "") = "web?url=${Uri.encode(url)}&title=${Uri.encode(title)}"
    fun image(url: String) = "image?url=${Uri.encode(url)}"
    fun reply(tid: String, pid: String = "", fid: String = "") = "reply?tid=$tid&pid=$pid&fid=$fid"
    fun post(fid: String) = "post?fid=$fid"
    fun myList(kind: String) = "my?kind=$kind"
    fun pm(uid: String, name: String = "") = "pm?uid=$uid&name=${Uri.encode(name)}"
}

private fun qarg(name: String) = navArgument(name) { type = NavType.StringType; defaultValue = "" }

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == route }

    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar {
                    Tab.entries.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = {
                                nav.navigate(tab.route) {
                                    popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = { Icon(tab.icon, contentDescription = tab.label) },
                            label = { Text(tab.label) },
                        )
                    }
                }
            }
        },
    ) { padding ->
        val ctx = androidx.compose.ui.platform.LocalContext.current
        androidx.compose.runtime.CompositionLocalProvider(
            androidx.compose.ui.platform.LocalUriHandler provides AppUriHandler(nav, ctx),
        ) {
            NavHost(
                navController = nav,
                startDestination = Tab.Home.route,
                modifier = Modifier.padding(padding),
            ) {
            composable(Tab.Home.route) { HomeScreen(nav) }
            composable(Tab.Forums.route) { ForumsScreen(nav) }
            composable(Tab.Messages.route) { MessagesScreen(nav) }
            composable(Tab.Mine.route) { MineScreen(nav) }

            composable(Routes.LOGIN) { LoginScreen(nav) }
            composable("web?url={url}&title={title}", listOf(qarg("url"), qarg("title"))) {
                WebScreen(nav, it.arguments?.getString("url").orEmpty(), it.arguments?.getString("title").orEmpty())
            }
            composable("user?uid={uid}", listOf(qarg("uid"))) {
                ProfileScreen(nav, it.arguments?.getString("uid").orEmpty())
            }
            composable("thread?tid={tid}&pid={pid}", listOf(qarg("tid"), qarg("pid"))) {
                ThreadScreen(nav, it.arguments?.getString("tid").orEmpty())
            }
            composable("forum?fid={fid}&name={name}", listOf(qarg("fid"), qarg("name"))) {
                ForumScreen(nav, it.arguments?.getString("fid").orEmpty())
            }
            composable("image?url={url}", listOf(qarg("url"))) {
                ImageViewerScreen(nav, it.arguments?.getString("url").orEmpty())
            }
            composable("reply?tid={tid}&pid={pid}&fid={fid}", listOf(qarg("tid"), qarg("pid"), qarg("fid"))) {
                ComposeScreen(
                    nav,
                    tid = it.arguments?.getString("tid").orEmpty(),
                    fid = it.arguments?.getString("fid").orEmpty(),
                    replyPid = it.arguments?.getString("pid").orEmpty(),
                )
            }
            composable("post?fid={fid}", listOf(qarg("fid"))) {
                ComposeScreen(
                    nav,
                    tid = "",
                    fid = it.arguments?.getString("fid").orEmpty(),
                    replyPid = "",
                )
            }
            composable("my?kind={kind}", listOf(qarg("kind"))) {
                MyListScreen(nav, it.arguments?.getString("kind").orEmpty())
            }
            composable("pm?uid={uid}&name={name}", listOf(qarg("uid"), qarg("name"))) {
                PmScreen(nav, it.arguments?.getString("uid").orEmpty(), it.arguments?.getString("name").orEmpty())
            }
            composable(Routes.SEARCH) { SearchScreen(nav) }
            composable("sign") { SignScreen(nav) }
            composable("rank") { RankScreen(nav) }
            }
        }
    }
}
