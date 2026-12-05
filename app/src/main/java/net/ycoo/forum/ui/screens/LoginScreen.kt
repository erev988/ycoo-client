@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Session
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.ui.friendly

/** Discuz 默认安全提问（登录表单 questionid 0~7） */
private val questions = listOf(
    "无安全提问", "母亲的名字", "爷爷的名字", "父亲出生的城市", "您其中一位老师的名字",
    "您个人计算机的型号", "您最喜欢的餐馆名称", "驾驶执照最后四位数字",
)

class LoginVm(private val account: AccountRepository) : ViewModel() {
    var busy by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set

    fun refreshSession() {
        viewModelScope.launch { runCatching { account.refreshSession() } }
    }

    fun login(u: String, p: String, q: Int, a: String) {
        if (u.isBlank() || p.isEmpty()) { error = "请输入用户名和密码"; return }
        busy = true; error = null
        viewModelScope.launch {
            runCatching { account.login(u.trim(), p, q.toString(), a) }.onFailure { error = it.friendly() }
            busy = false
        }
    }
}

@Composable
fun LoginScreen(nav: NavController, vm: LoginVm = viewModel { LoginVm(AppContainer.accountRepository) }) {
    var user by rememberSaveable { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var show by remember { mutableStateOf(false) }
    var q by rememberSaveable { mutableIntStateOf(0) }
    var answer by remember { mutableStateOf("") }
    var qMenu by remember { mutableStateOf(false) }
    var advanced by rememberSaveable { mutableStateOf(false) }
    val session by Session.state.collectAsState()

    LaunchedEffect(Unit) { vm.refreshSession() }
    // 原生登录成功、或从网页登录页返回后 Session 变为已登录，都会自动返回
    LaunchedEffect(session.loggedIn) { if (session.loggedIn) nav.popBackStack() }

    Scaffold(topBar = { BackBar(nav, "登录") }) { pad ->
        Column(
            Modifier.padding(pad).padding(24.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text("登录源论坛", style = MaterialTheme.typography.headlineSmall)
            OutlinedTextField(user, { user = it }, label = { Text("用户名") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(
                pass, { pass = it }, label = { Text("密码") }, singleLine = true, modifier = Modifier.fillMaxWidth(),
                visualTransformation = if (show) VisualTransformation.None else PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    IconButton(onClick = { show = !show }) {
                        Icon(if (show) Icons.Default.VisibilityOff else Icons.Default.Visibility, "显示密码")
                    }
                },
            )
            TextButton(onClick = { advanced = !advanced }) { Text(if (advanced) "收起安全提问" else "设置过安全提问？") }
            if (advanced) {
                ExposedDropdownMenuBox(expanded = qMenu, onExpandedChange = { qMenu = it }) {
                    OutlinedTextField(
                        questions[q], {}, readOnly = true, label = { Text("安全提问") },
                        trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(qMenu) },
                        modifier = Modifier.fillMaxWidth().menuAnchor(),
                    )
                    ExposedDropdownMenu(expanded = qMenu, onDismissRequest = { qMenu = false }) {
                        questions.forEachIndexed { i, s ->
                            DropdownMenuItem(text = { Text(s) }, onClick = { q = i; qMenu = false })
                        }
                    }
                }
                if (q > 0) {
                    OutlinedTextField(answer, { answer = it }, label = { Text("答案") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                }
            }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            Button(
                onClick = { vm.login(user, pass, q, answer) },
                enabled = !vm.busy,
                modifier = Modifier.fillMaxWidth().height(48.dp),
            ) {
                if (vm.busy) CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp) else Text("登录")
            }
            HorizontalDivider()
            OutlinedButton(
                onClick = { nav.navigate(Routes.web(AppContainer.siteLinks.loginWeb(), "网页登录")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("用网页登录（遇到验证码时使用）") }
            OutlinedButton(
                onClick = { nav.navigate(Routes.web(AppContainer.siteLinks.registerWeb(), "注册")) },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("注册账号") }
            Text(
                "密码只用于本次登录请求，App 不会保存密码；登录凭证以 Cookie 形式保存在本机。",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
