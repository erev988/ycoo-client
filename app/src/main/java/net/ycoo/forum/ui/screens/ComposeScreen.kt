@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package net.ycoo.forum.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.ycoo.forum.data.Api
import net.ycoo.forum.core.model.SmileyView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.content.ComposeRepository
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.friendly
import java.io.ByteArrayOutputStream

data class Picked(val uri: Uri, val aid: String? = null, val url: String? = null, val error: String? = null)

class ComposeVm(
    private val compose: ComposeRepository,
    private val forums: ForumRepository,
) : ViewModel() {
    var types by mutableStateOf<Map<String, String>>(emptyMap()); private set
    var typeRequired by mutableStateOf(false); private set
    var typeid by mutableStateOf<String?>(null)
    val images = mutableStateListOf<Picked>()
    var uploading by mutableIntStateOf(0); private set
    var sending by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    var doneTid by mutableStateOf<String?>(null); private set
    var smilies by mutableStateOf<List<List<SmileyView>>>(emptyList()); private set
    private var started = false

    fun start(fid: String) {
        if (started) return; started = true
        if (fid.isNotEmpty()) viewModelScope.launch {
            runCatching { forums.page(fid, 1, net.ycoo.forum.core.model.ForumSort.Default, null) }.onSuccess {
                types = it.types.associate { t -> t.id to stripHtml(t.name) }
                typeRequired = types.isNotEmpty()
            }
        }
        viewModelScope.launch { runCatching { smilies = compose.smilies() } }
    }

    fun addImages(ctx: android.content.Context, uris: List<Uri>, fid: String) {
        for (u in uris) {
            if (images.any { it.uri == u }) continue
            images += Picked(u)
            uploading++
            viewModelScope.launch {
                val r = runCatching {
                    val bytes = withContext(Dispatchers.IO) { compressImage(ctx, u) }
                    compose.uploadImage(fid, "img_${System.currentTimeMillis()}.jpg", "image/jpeg", bytes)
                }
                val i = images.indexOfFirst { it.uri == u }
                if (i >= 0) images[i] = r.fold({ Picked(u, it.aid, it.url) }, { Picked(u, error = it.friendly()) })
                uploading--
            }
        }
    }

    fun remove(p: Picked) { images.remove(p) }

    fun send(tid: String, fid: String, subject: String, message: String, replyPid: String) {
        val aids = images.mapNotNull { it.aid }
        if (message.isBlank() && aids.isEmpty()) { error = "内容不能为空"; return }
        if (tid.isEmpty() && subject.isBlank()) { error = "请填写标题"; return }
        if (tid.isEmpty() && typeRequired && typeid == null) { error = "这个版块要求选择分类"; return }
        // 正文末尾引用已上传图片（API.md §2.12 实测写法）
        val body = buildString {
            append(message.trim())
            for (a in aids) append("\n[attachimg]").append(a).append("[/attachimg]")
        }
        sending = true; error = null
        viewModelScope.launch {
            runCatching {
                if (tid.isNotEmpty()) { compose.reply(tid, body, replyPid.ifEmpty { null }, aids).value.ifEmpty { tid } }
                else compose.newThread(fid, subject.trim(), body, typeid, aids).value
            }.onSuccess { doneTid = it }.onFailure { error = it.friendly() }
            sending = false
        }
    }
}

/** 长边压到 1920 以内、JPEG 85。服务器还会转成 webp（API.md §2.12 实测） */
private fun compressImage(ctx: android.content.Context, uri: Uri): ByteArray {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
        ?: throw IllegalStateException("无法读取这张图片")
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= 1920) sample *= 2
    val bmp = ctx.contentResolver.openInputStream(uri)?.use {
        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
    } ?: throw IllegalStateException("无法读取这张图片")
    val scale = minOf(1f, 1920f / maxOf(bmp.width, bmp.height))
    val out = if (scale < 1f) {
        Bitmap.createScaledBitmap(bmp, (bmp.width * scale).toInt().coerceAtLeast(1), (bmp.height * scale).toInt().coerceAtLeast(1), true)
    } else bmp
    return ByteArrayOutputStream().use { s -> out.compress(Bitmap.CompressFormat.JPEG, 85, s); s.toByteArray() }
}

@Composable
fun ComposeScreen(
    nav: NavController,
    tid: String,
    fid: String,
    replyPid: String,
    vm: ComposeVm = viewModel {
        ComposeVm(AppContainer.composeRepository, AppContainer.forumRepository)
    },
) {
    val isReply = tid.isNotEmpty()
    LaunchedEffect(Unit) { vm.start(fid) }
    val ctx = LocalContext.current
    var subject by rememberSaveable { mutableStateOf("") }
    var message by rememberSaveable { mutableStateOf("") }
    var showSmiley by remember { mutableStateOf(false) }
    // 回帖时没有 fid；上传接口按版块校验，用传入的 fid，空则退回灌水区
    val uploadFid = fid.ifEmpty { "140" }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(9)) { uris ->
        if (uris.isNotEmpty()) vm.addImages(ctx, uris, uploadFid)
    }
    LaunchedEffect(vm.doneTid) {
        val t = vm.doneTid ?: return@LaunchedEffect
        if (isReply) {
            nav.previousBackStackEntry?.savedStateHandle?.set("replied", true)
            nav.popBackStack()
        } else {
            nav.popBackStack(); nav.navigate(Routes.thread(t))
        }
    }
    Scaffold(topBar = {
        BackBar(nav, if (isReply) "回复" else "发帖") {
            TextButton(onClick = { vm.send(tid, fid, subject, message, replyPid) }, enabled = !vm.sending && vm.uploading == 0) {
                if (vm.sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp) else Text("发送")
            }
        }
    }) { pad ->
        Column(
            Modifier.padding(pad).fillMaxSize().imePadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isReply) {
                if (vm.types.isNotEmpty()) Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for ((id, name) in vm.types) FilterChip(
                        selected = vm.typeid == id,
                        onClick = { vm.typeid = if (vm.typeid == id) null else id },
                        label = { Text(name) },
                    )
                }
                OutlinedTextField(subject, { subject = it }, label = { Text("标题") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
            OutlinedTextField(message, { message = it }, label = { Text("内容") }, minLines = 6, modifier = Modifier.fillMaxWidth())
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                AssistChip(onClick = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }, label = { Text("图片") }, leadingIcon = { Icon(Icons.Default.Image, null) })
                AssistChip(onClick = { showSmiley = !showSmiley }, label = { Text("表情") }, leadingIcon = { Icon(Icons.Default.EmojiEmotions, null) })
            }
            if (showSmiley && vm.smilies.isNotEmpty()) SmileyPanel(vm.smilies) { code -> message += code }
            if (vm.images.isNotEmpty()) Row(
                Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                for (img in vm.images) Box(Modifier.size(88.dp)) {
                    AsyncImage(img.uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(6.dp)))
                    when {
                        img.error != null -> Surface(color = MaterialTheme.colorScheme.errorContainer, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth()) {
                            Text("失败", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(2.dp))
                        }
                        img.aid == null -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(24.dp))
                    }
                    IconButton(onClick = { vm.remove(img) }, modifier = Modifier.align(Alignment.TopEnd).size(28.dp)) { Icon(Icons.Default.Cancel, "移除") }
                }
            }
            vm.images.firstOrNull { it.error != null }?.let { Text("图片上传失败：${it.error}", color = MaterialTheme.colorScheme.error) }
            vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            if (vm.uploading > 0) Text("正在上传 ${vm.uploading} 张图片…", style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun SmileyPanel(groups: List<List<SmileyView>>, onPick: (String) -> Unit) {
    var g by remember { mutableIntStateOf(0) }
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (groups.size > 1) Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            groups.indices.forEach { i -> FilterChip(selected = g == i, onClick = { g = i }, label = { Text("${i + 1}") }) }
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            for (s in groups.getOrNull(g).orEmpty()) AsyncImage(
                model = s.imageUrl,
                contentDescription = s.code,
                modifier = Modifier.size(32.dp).clickable { onPick(smileyCode(s.code)) },
            )
        }
    }
}

/** 接口给的是正则写法：/\\:loveliness\\:/ → :loveliness: */
fun smileyCode(raw: String): String = raw.removePrefix("/").removeSuffix("/").replace("\\", "")
