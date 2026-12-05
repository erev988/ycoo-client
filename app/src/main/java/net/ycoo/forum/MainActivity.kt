package net.ycoo.forum

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import net.ycoo.forum.ui.AppRoot
import net.ycoo.forum.ui.theme.YcooTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            YcooTheme {
                AppRoot()
            }
        }
    }
}
