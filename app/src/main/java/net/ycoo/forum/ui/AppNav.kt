package net.ycoo.forum.ui

import android.net.Uri
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.unit.dp
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import net.ycoo.forum.ui.components.CapsuleNavItem
import net.ycoo.forum.ui.components.CapsuleNavigationBar
import net.ycoo.forum.ui.screens.ComposeScreen
import net.ycoo.forum.ui.screens.FeedSourceScreen
import net.ycoo.forum.ui.screens.ForumScreen
import net.ycoo.forum.ui.screens.ForumsScreen
import net.ycoo.forum.ui.screens.HomeScreen
import net.ycoo.forum.ui.screens.ImageViewerScreen
import net.ycoo.forum.ui.screens.LoginScreen
import net.ycoo.forum.ui.screens.MessagesScreen
import net.ycoo.forum.ui.screens.MineScreen
import net.ycoo.forum.ui.screens.MoreScreen
import net.ycoo.forum.ui.screens.MyListScreen
import net.ycoo.forum.ui.screens.PmScreen
import net.ycoo.forum.ui.screens.ProfileScreen
import net.ycoo.forum.ui.screens.RankScreen
import net.ycoo.forum.ui.screens.SearchScreen
import net.ycoo.forum.ui.screens.SignScreen
import net.ycoo.forum.ui.screens.ThreadScreen
import net.ycoo.forum.ui.screens.ThemeScreen
import net.ycoo.forum.ui.screens.ToolScreen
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

    /** 编辑已有楼层。已编码内容通过 nav 的 savedStateHandle 传，避免 URL 过长。 */
    fun edit(tid: String, pid: String, fid: String) = "edit?tid=$tid&pid=$pid&fid=$fid"
    fun post(fid: String) = "post?fid=$fid"
    fun myList(kind: String) = "my?kind=$kind"
    fun more(kind: String) = "more?kind=$kind"
    fun tool(kind: String) = "tool?kind=$kind"
    fun pm(uid: String, name: String = "") = "pm?uid=$uid&name=${Uri.encode(name)}"
}

private val TAB_ROUTES = Tab.entries.map { it.route }.toSet()

/** 底部 tab 之间切换：不做左右滑动，只淡入淡出，避免「从右往左点」方向错位。 */
private fun androidx.navigation.NavBackStackEntry?.isTab(): Boolean =
    this?.destination?.route in TAB_ROUTES

private fun qarg(name: String) = navArgument(name) { type = NavType.StringType; defaultValue = "" }

@Composable
fun AppRoot() {
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val route = backStack?.destination?.route
    val showBar = Tab.entries.any { it.route == route }
    val navItems = Tab.entries.map { CapsuleNavItem(it.label, it.icon) }

    Scaffold { _ ->
        val ctx = LocalContext.current
        CompositionLocalProvider(LocalUriHandler provides AppUriHandler(nav, ctx)) {
            Box(Modifier.fillMaxSize()) {
                NavHost(
                    navController = nav,
                    startDestination = Tab.Home.route,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = if (showBar) 84.dp else 0.dp),
                    // 页面转场：进场轻微右滑 + 淡入，退场淡出+微缩；返回反向
                    enterTransition = {
                        if (initialState.isTab() && targetState.isTab()) {
                            fadeIn(animationSpec = tween(180))
                        } else {
                            slideInHorizontally(initialOffsetX = { it / 7 }, animationSpec = tween(230)) +
                                fadeIn(animationSpec = tween(190))
                        }
                    },
                    exitTransition = {
                        if (initialState.isTab() && targetState.isTab()) {
                            fadeOut(animationSpec = tween(150))
                        } else {
                            fadeOut(animationSpec = tween(150)) +
                                scaleOut(targetScale = 0.99f, animationSpec = tween(190))
                        }
                    },
                    popEnterTransition = {
                        if (initialState.isTab() && targetState.isTab()) {
                            fadeIn(animationSpec = tween(180))
                        } else {
                            fadeIn(animationSpec = tween(190)) +
                                scaleIn(initialScale = 0.99f, animationSpec = tween(190))
                        }
                    },
                    popExitTransition = {
                        if (initialState.isTab() && targetState.isTab()) {
                            fadeOut(animationSpec = tween(150))
                        } else {
                            slideOutHorizontally(targetOffsetX = { it / 7 }, animationSpec = tween(210)) +
                                fadeOut(animationSpec = tween(170))
                        }
                    },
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
                    composable("edit?tid={tid}&pid={pid}&fid={fid}", listOf(qarg("tid"), qarg("pid"), qarg("fid"))) {
                        val seed = EditSeed.take()
                        ComposeScreen(
                            nav,
                            tid = it.arguments?.getString("tid").orEmpty(),
                            fid = it.arguments?.getString("fid").orEmpty(),
                            replyPid = "",
                            editPid = it.arguments?.getString("pid").orEmpty(),
                            initialSubject = seed?.subject.orEmpty(),
                            initialMessage = seed?.message.orEmpty(),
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
                    composable("theme") { ThemeScreen(nav) }
                    composable("feed") { FeedSourceScreen(nav) }
                    composable("more?kind={kind}", listOf(qarg("kind"))) { MoreScreen(nav, it.arguments?.getString("kind").orEmpty()) }
                    composable("tool?kind={kind}", listOf(qarg("kind"))) { ToolScreen(nav, it.arguments?.getString("kind").orEmpty()) }
                }

                if (showBar) {
                    CapsuleNavigationBar(
                        items = navItems,
                        selectedIndex = Tab.entries.indexOfFirst { it.route == route }.coerceAtLeast(0),
                        onSelect = { i ->
                            nav.navigate(Tab.entries[i].route) {
                                popUpTo(nav.graph.findStartDestination().id) { saveState = true }
                                launchSingleTop = true
                                restoreState = true
                            }
                        },
                        onDoubleSelect = { i ->
                            if (Tab.entries[i] == Tab.Home) HomeScrollBus.requestTop()
                        },
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
                            .padding(horizontal = 22.dp)
                            .padding(bottom = 12.dp),
                    )
                }
            }
        }
    }
}
