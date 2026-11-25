package net.ycoo.client

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import net.ycoo.client.data.Repo

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme {
                var text by remember { mutableStateOf("加载中…") }
                LaunchedEffect(Unit) {
                    text = runCatching { Repo.forumIndex() }.fold(
                        { "分区 ${it.categories.size} 个，版块 ${it.forums.size} 个" },
                        { "出错：${it.message}" },
                    )
                }
                Column(Modifier.padding(24.dp)) { Text("源论坛"); Text(text) }
            }
        }
    }
}
