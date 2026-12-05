@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.data.Api
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.foundation.background
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.theme.LocalYcooExtra

/**
 * 「我的-更多」页面。任务中心 / 道具中心 / 勋章中心 / 兴趣圈已下线，
 * 这里只保留「星币充值」的原生说明页（充值跳站内支付）。
 */
@Composable
fun MoreScreen(nav: NavController, kind: String) {
    val extra = LocalYcooExtra.current
    val title = if (kind == "credit") "星币充值" else "更多"
    Scaffold(containerColor = extra.background, topBar = { BackBar(nav, title) }) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            when (kind) {
                "credit" -> Column(Modifier.fillMaxSize().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                        Text("星币充值", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(6.dp))
                        Text("充值套餐与支付在站点内完成（支持微信 / 支付宝等）。点击下方按钮打开充值页。", style = MaterialTheme.typography.bodyMedium, color = extra.faint)
                        Spacer(Modifier.height(12.dp))
                        Button(onClick = { nav.navigate(Routes.web(Api.BASE + "home.php?mod=spacecp&ac=plugin&op=credit&id=boan_buycredit:buycredit&mobile=2", "星币充值")) }) {
                            Text("去充值")
                        }
                    }
                }
                else -> Box(Modifier.fillMaxSize())
            }
        }
    }
}
