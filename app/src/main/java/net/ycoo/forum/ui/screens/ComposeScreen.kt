@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)

package net.ycoo.forum.ui.screens

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Cancel
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EmojiEmotions
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import net.ycoo.forum.core.model.BbCode
import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.QuoteTarget
import net.ycoo.forum.core.model.SmileyView
import net.ycoo.forum.core.model.ThreadOptions
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.content.AttachmentKind
import net.ycoo.forum.domain.content.ComposeRepository
import net.ycoo.forum.domain.content.DraftStore
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.domain.content.draftKey
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.theme.LocalYcooExtra
import java.io.ByteArrayOutputStream

/** 编辑器里已上传的附件。 */
data class Picked(
    val uri: Uri,
    val aid: String? = null,
    val url: String? = null,
    val name: String = "",
    val error: String? = null,
    val kind: AttachmentKind = AttachmentKind.Image,
)

class ComposeVm(
    private val compose: ComposeRepository,
    private val forums: ForumRepository,
    private val drafts: DraftStore,
) : ViewModel() {
    var types by mutableStateOf<Map<String, String>>(emptyMap()); private set
    var typeRequired by mutableStateOf(false); private set
    var typeid by mutableStateOf<String?>(null)
    var options by mutableStateOf(ThreadOptions()); private set
    val images = mutableStateListOf<Picked>()
    var uploading by mutableIntStateOf(0); private set
    var sending by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null)
    var doneTid by mutableStateOf<String?>(null); private set
    var smilies by mutableStateOf<List<List<SmileyView>>>(emptyList()); private set
    /** 当前草稿键，用于自动存稿 */
    var key by mutableStateOf(""); private set
    /** 编辑模式：非空表示在改已有楼层 */
    var editPid by mutableStateOf("")
    val isEdit: Boolean get() = editPid.isNotEmpty()
    private var started = false
    private var saveJob: kotlinx.coroutines.Job? = null

    fun start(fid: String, tid: String) {
        if (started) return; started = true
        key = if (tid.isNotEmpty()) "reply:$tid" else "thread:$fid"
        if (fid.isNotEmpty()) viewModelScope.launch {
            runCatching { forums.page(fid, 1, net.ycoo.forum.core.model.ForumSort.Default, null) }.onSuccess {
                types = it.types.associate { t -> t.id to stripHtml(t.name) }
                typeRequired = types.isNotEmpty()
            }
        }
        viewModelScope.launch { runCatching { smilies = compose.smilies() } }
    }

    /** 恢复上次未发出的草稿。 */
    fun restore(): ComposeDraft? = drafts.load(key)?.takeIf { it.isDirty }

    fun updateOptions(o: ThreadOptions) { options = o }

    /** 内容变化后防抖存稿（600ms），避免每次按键都写盘。 */
    fun autoSave(draft: ComposeDraft) {
        if (key.isEmpty()) return
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(600)
            if (draft.isDirty) drafts.save(key, draft) else drafts.clear(key)
        }
    }

    fun discardDraft() { if (key.isNotEmpty()) drafts.clear(key) }

    /**
     * 从楼层「回复」进来时，取服务端下发的引用表单。
     *
     * 拿不到也不报错——退回普通回复，用户不会因为引用失败而发不出去。
     */
    suspend fun loadQuote(tid: String, pid: String, fid: String): QuoteTarget? =
        withContext(Dispatchers.IO) {
            runCatching {
                val fields = compose.quoteForm(fid, tid, pid) ?: return@runCatching null
                // 作者名和摘要用于 UI 展示，从引用块里取
                val author = Regex("""\[color=#999999\]([^\s]+) 发表于""")
                    .find(fields.noticeTrimStr)?.groupValues?.get(1).orEmpty()
                val body = fields.noticeAuthorMsg
                QuoteTarget(
                    pid = Pid(pid),
                    author = author,
                    excerpt = if (body.length > 200) body.take(200) + "…" else body,
                    fields = fields,
                )
            }.getOrNull()
        }

    fun addImages(ctx: android.content.Context, uris: List<Uri>, fid: String) {
        for (u in uris) addOne(ctx, u, fid, AttachmentKind.Image)
    }

    fun addFiles(ctx: android.content.Context, uris: List<Uri>, fid: String) {
        for (u in uris) addOne(ctx, u, fid, AttachmentKind.File)
    }

    private fun addOne(ctx: android.content.Context, u: Uri, fid: String, kind: AttachmentKind) {
        if (images.any { it.uri == u }) return
        val name = displayName(ctx, u)
        images += Picked(u, name = name, kind = kind)
        uploading++
        viewModelScope.launch {
            val r = runCatching {
                withContext(Dispatchers.IO) {
                    if (kind == AttachmentKind.Image) {
                        val bytes = compressImage(ctx, u)
                        compose.uploadImage(fid, "img_${System.currentTimeMillis()}.jpg", "image/jpeg", bytes)
                    } else {
                        val bytes = ctx.contentResolver.openInputStream(u)?.use { it.readBytes() }
                            ?: throw IllegalStateException("无法读取这个文件")
                        val mime = ctx.contentResolver.getType(u) ?: "application/octet-stream"
                        compose.uploadAttachment(fid, name.ifBlank { "file" }, mime, bytes)
                    }
                }
            }
            val i = images.indexOfFirst { it.uri == u }
            if (i >= 0) images[i] = r.fold(
                { images[i].copy(aid = it.aid, url = it.url) },
                { images[i].copy(error = it.friendly()) },
            )
            uploading--
        }
    }

    fun remove(p: Picked) { images.remove(p) }

    /** 重试失败的附件。 */
    fun retry(ctx: android.content.Context, p: Picked, fid: String) {
        val i = images.indexOfFirst { it.uri == p.uri }
        if (i < 0) return
        images[i] = images[i].copy(error = null)
        addOne(ctx, p.uri, fid, p.kind)
    }

    fun send(draft: ComposeDraft, onError: (String) -> Unit = {}) {
        val aids = images.mapNotNull { it.aid }
        if (draft.message.isBlank() && aids.isEmpty()) { error = "内容不能为空"; return }
        if (!draft.isReply && !isEdit && draft.subject.isBlank()) { error = "请填写标题"; return }
        if (!draft.isReply && !isEdit && typeRequired && draft.typeId == null) { error = "这个版块要求选择分类"; return }

        // 正文末尾引用已上传附件：图片用 attachimg，其他文件用 attach
        val body = buildString {
            append(draft.message.trim())
            for (p in images) {
                val aid = p.aid ?: continue
                // 用户已在正文手动引用过就不要再追加
                if (draft.message.contains(aid)) continue
                if (p.kind == AttachmentKind.Image) {
                    append("\n[attachimg]").append(aid).append("[/attachimg]")
                } else {
                    append("\n[attach]").append(aid).append("[/attach]")
                }
            }
        }
        sending = true; error = null
        viewModelScope.launch {
            runCatching {
                val d = draft.copy(message = body, options = options)
                when {
                    isEdit -> { compose.edit(d, editPid, aids); d.tid }
                    d.isReply -> compose.reply(d, aids).value.ifEmpty { d.tid }
                    else -> compose.newThread(d, aids).value
                }
            }.onSuccess {
                discardDraft()
                doneTid = it
            }.onFailure {
                error = it.friendly()
                onError(it.friendly())
            }
            sending = false
        }
    }
}

private fun displayName(ctx: android.content.Context, uri: Uri): String {
    val fromQuery = runCatching {
        ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            if (i >= 0 && c.moveToFirst()) c.getString(i) else null
        }
    }.getOrNull()
    return fromQuery ?: uri.lastPathSegment?.substringAfterLast('/') ?: "文件"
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
    /** 非空 = 编辑已有楼层（此时 tid/fid/pid 都必填） */
    editPid: String = "",
    /** 编辑时的初始内容（从帖子页传入，避免再拉一次详情） */
    initialSubject: String = "",
    initialMessage: String = "",
    vm: ComposeVm = viewModel {
        ComposeVm(
            AppContainer.composeRepository,
            AppContainer.forumRepository,
            AppContainer.draftStore,
        )
    },
) {
    val isReply = tid.isNotEmpty()
    val isEdit = editPid.isNotEmpty()
    LaunchedEffect(Unit) { vm.start(fid, tid); if (isEdit) vm.editPid = editPid }
    val ctx = LocalContext.current
    val extra = LocalYcooExtra.current

    var subject by rememberSaveable { mutableStateOf(initialSubject) }
    var value by remember {
        mutableStateOf(TextFieldValue(initialMessage, TextRange(initialMessage.length)))
    }
    var quote by remember { mutableStateOf<QuoteTarget?>(null) }
    var showSmiley by remember { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    var showColor by remember { mutableStateOf(false) }
    var showExitConfirm by remember { mutableStateOf(false) }
    var draftRestored by remember { mutableStateOf(false) }
    var restoredNotice by remember { mutableStateOf(false) }

    // 回帖时没有 fid；上传接口按版块校验，用传入的 fid，空则退回灌水区
    val uploadFid = fid.ifEmpty { "140" }

    // 恢复草稿（只做一次）；编辑模式不恢复草稿，直接用以页面带入的原文
    LaunchedEffect(vm.key) {
        if (vm.key.isEmpty() || draftRestored || isEdit) return@LaunchedEffect
        draftRestored = true
        val saved = vm.restore()
        if (saved != null) {
            subject = saved.subject
            value = TextFieldValue(saved.message, TextRange(saved.message.length))
            quote = saved.quote
            vm.updateOptions(saved.options)
            restoredNotice = true
        } else if (replyPid.isNotEmpty()) {
            // 从楼层「回复」进来：自动取该楼内容作为引用
            vm.loadQuote(tid, replyPid, fid)?.let { quote = it }
        }
    }

    val draft = ComposeDraft(
        fid = fid,
        tid = tid,
        subject = subject,
        message = value.text,
        typeId = vm.typeid,
        quote = quote,
        options = vm.options,
    )

    // 自动存稿
    LaunchedEffect(subject, value.text, quote, vm.options) {
        if (draftRestored) vm.autoSave(draft)
    }

    fun apply(r: BbCode.Result) {
        value = TextFieldValue(r.text, TextRange(r.selectionStart, r.selectionEnd))
    }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(9)) { uris ->
        if (uris.isNotEmpty()) vm.addImages(ctx, uris, uploadFid)
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.addFiles(ctx, uris, uploadFid)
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

    val dirty = draft.isDirty && !vm.sending
    BackHandler(enabled = dirty) { showExitConfirm = true }

    Scaffold(topBar = {
        BackBar(
            nav,
            title = when {
                isEdit -> "编辑"
                isReply -> "回复"
                else -> "发帖"
            },
            onBack = { if (dirty) showExitConfirm = true else nav.popBackStack() },
        ) {
            TextButton(
                onClick = { vm.send(draft) },
                enabled = !vm.sending && vm.uploading == 0,
            ) {
                if (vm.sending) CircularProgressIndicator(Modifier.size(18.dp), strokeWidth = 2.dp)
                else Text(
                    when {
                        isEdit -> "保存"
                        isReply -> "回复"
                        else -> "发布"
                    },
                )
            }
        }
    }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().imePadding()) {
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (restoredNotice) {
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(extra.sunken)
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text("已恢复上次未发送的草稿", style = MaterialTheme.typography.labelSmall, color = extra.faint, modifier = Modifier.weight(1f))
                        TextButton(onClick = {
                            vm.discardDraft()
                            subject = ""; value = TextFieldValue(""); quote = null
                            vm.updateOptions(ThreadOptions())
                            restoredNotice = false
                        }) { Text("清空", style = MaterialTheme.typography.labelSmall) }
                    }
                }

                // 分类（仅发帖；编辑不改分类，站点编辑页也不提供）
                if (!isReply && !isEdit && vm.types.isNotEmpty()) {
                    Row(
                        Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for ((id, name) in vm.types) FilterChip(
                            selected = vm.typeid == id,
                            onClick = { vm.typeid = if (vm.typeid == id) null else id },
                            label = { Text(name) },
                        )
                    }
                }

                if (!isReply) {
                    OutlinedTextField(
                        value = subject,
                        onValueChange = { if (it.length <= 80) subject = it },
                        label = { Text(if (vm.typeRequired && !isEdit) "标题（必填）" else "标题") },
                        singleLine = true,
                        supportingText = { Text("${subject.length}/80", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                // 引用块
                quote?.let { q ->
                    Row(
                        Modifier.fillMaxWidth()
                            .clip(RoundedCornerShape(8.dp))
                            .background(extra.sunken)
                            .padding(start = 10.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
                        verticalAlignment = Alignment.Top,
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text("引用 ${q.author}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(
                                q.excerpt,
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.faint,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { quote = null }, modifier = Modifier.size(28.dp)) {
                            Icon(Icons.Default.Close, "取消引用", Modifier.size(16.dp))
                        }
                    }
                }

                OutlinedTextField(
                    value = value,
                    onValueChange = { value = it },
                    label = { Text("内容") },
                    minLines = 8,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    "${BbCode.visibleLength(value.text)} 字",
                    style = MaterialTheme.typography.labelSmall,
                    color = extra.faint,
                    modifier = Modifier.align(Alignment.End),
                )

                // 已选附件
                if (vm.images.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        for (p in vm.images) AttachmentTile(p, onRemove = { vm.remove(p) }, onRetry = { vm.retry(ctx, p, uploadFid) })
                    }
                }
                vm.images.firstOrNull { it.error != null }?.let {
                    Text("上传失败：${it.error}", color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.labelSmall)
                }
                if (vm.uploading > 0) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Text("正在上传 ${vm.uploading} 个文件…", style = MaterialTheme.typography.labelSmall)
                }

                vm.error?.let { Text(it, color = MaterialTheme.colorScheme.error) }

                // 选项摘要
                if (!isReply) {
                    val summary = buildList {
                        if (vm.options.hideUntilReply) add("回复可见")
                        if (vm.options.repliesAuthorOnly) add("回帖仅作者可见")
                        if (vm.options.readPerm > 0) add("权限 ${vm.options.readPerm}")
                        if (vm.options.price > 0) add("售价 ${vm.options.price}")
                        if (vm.options.tags.isNotBlank()) add("标签")
                        if (vm.options.useSignature) add("签名")
                    }
                    if (summary.isNotEmpty()) {
                        Text("已启用：" + summary.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // 底部工具栏
            ComposeToolbar(
                isReply = isReply,
                onBold = { apply(BbCode.bold(value.text, value.selection.start, value.selection.end)) },
                onItalic = { apply(BbCode.italic(value.text, value.selection.start, value.selection.end)) },
                onUnderline = { apply(BbCode.underline(value.text, value.selection.start, value.selection.end)) },
                onStrike = { apply(BbCode.strike(value.text, value.selection.start, value.selection.end)) },
                onColor = { showColor = true },
                onSize = { apply(BbCode.size(value.text, value.selection.start, value.selection.end, 4)) },
                onLink = {
                    val href = "https://"
                    apply(BbCode.url(value.text, value.selection.start, value.selection.end, href))
                },
                onCode = { apply(BbCode.code(value.text, value.selection.start, value.selection.end)) },
                onList = { apply(BbCode.list(value.text, value.selection.start, value.selection.end)) },
                onHide = { apply(BbCode.hide(value.text, value.selection.start, value.selection.end)) },
                onSmiley = { showSmiley = !showSmiley },
                onImage = { picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onFile = { filePicker.launch(arrayOf("*/*")) },
                onOptions = { showOptions = true },
            )

            if (showSmiley && vm.smilies.isNotEmpty()) {
                Box(Modifier.fillMaxWidth().background(extra.card).padding(12.dp)) {
                    SmileyPanel(vm.smilies) { code ->
                        apply(BbCode.insert(value.text, value.selection.start, value.selection.end, code))
                    }
                }
            }
        }
    }

    // 颜色选择
    if (showColor) {
        AlertDialog(
            onDismissRequest = { showColor = false },
            title = { Text("文字颜色") },
            text = {
                val colors = listOf(
                    "#FF0000" to "红", "#FF8800" to "橙", "#00AA00" to "绿",
                    "#0066CC" to "蓝", "#8800CC" to "紫", "#888888" to "灰",
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    for ((hex, name) in colors) {
                        Row(
                            Modifier.clip(RoundedCornerShape(6.dp)).clickable {
                                showColor = false
                                apply(BbCode.color(value.text, value.selection.start, value.selection.end, hex))
                            }.padding(6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                Modifier.size(18.dp).clip(CircleShape)
                                    .background(androidx.compose.ui.graphics.Color(android.graphics.Color.parseColor(hex))),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(name, style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showColor = false }) { Text("取消") } },
        )
    }

    // 帖子选项
    if (showOptions) {
        ModalBottomSheet(
            onDismissRequest = { showOptions = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        ) {
            ThreadOptionsSheet(
                options = vm.options,
                onChange = { vm.updateOptions(it) },
                onDismiss = { showOptions = false },
            )
        }
    }

    // 未保存退出确认
    if (showExitConfirm) {
        AlertDialog(
            onDismissRequest = { showExitConfirm = false },
            title = { Text("放弃这次编辑？") },
            text = { Text("已经保留了草稿，下次进来可以继续。") },
            confirmButton = {
                TextButton(onClick = {
                    showExitConfirm = false
                    nav.popBackStack()
                }) { Text("保留草稿并退出") }
            },
            dismissButton = {
                TextButton(onClick = {
                    vm.discardDraft()
                    showExitConfirm = false
                    nav.popBackStack()
                }) { Text("丢弃草稿") }
            },
        )
    }
}

@Composable
private fun AttachmentTile(p: Picked, onRemove: () -> Unit, onRetry: () -> Unit) {
    val extra = LocalYcooExtra.current
    Box(
        Modifier.size(88.dp).clip(RoundedCornerShape(8.dp)).background(extra.sunken),
    ) {
        when {
            p.kind == AttachmentKind.Image && p.error == null ->
                AsyncImage(p.uri, null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            else -> Column(
                Modifier.fillMaxSize().padding(6.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Icon(Icons.Default.AttachFile, null, Modifier.size(18.dp), tint = extra.faint)
                Spacer(Modifier.height(4.dp))
                Text(p.name, style = MaterialTheme.typography.labelSmall, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        when {
            p.error != null -> Surface(
                color = MaterialTheme.colorScheme.errorContainer,
                modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().clickable(onClick = onRetry),
            ) { Text("重试", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(2.dp)) }
            p.aid == null -> CircularProgressIndicator(Modifier.align(Alignment.Center).size(22.dp))
        }
        IconButton(onClick = onRemove, modifier = Modifier.align(Alignment.TopEnd).size(26.dp)) {
            Icon(Icons.Default.Cancel, "移除", Modifier.size(16.dp))
        }
    }
}

@Composable
private fun ComposeToolbar(
    isReply: Boolean,
    onBold: () -> Unit,
    onItalic: () -> Unit,
    onUnderline: () -> Unit,
    onStrike: () -> Unit,
    onColor: () -> Unit,
    onSize: () -> Unit,
    onLink: () -> Unit,
    onCode: () -> Unit,
    onList: () -> Unit,
    onHide: () -> Unit,
    onSmiley: () -> Unit,
    onImage: () -> Unit,
    onFile: () -> Unit,
    onOptions: () -> Unit,
) {
    val extra = LocalYcooExtra.current
    Column(Modifier.fillMaxWidth().background(extra.card)) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            ToolButton("B", onBold, bold = true)
            ToolButton("I", onItalic, italic = true)
            ToolButton("U", onUnderline, underline = true)
            ToolButton("S", onStrike, strike = true)
            ToolButton("A", onColor, color = MaterialTheme.colorScheme.primary)
            ToolButton("大", onSize)
            ToolButton("链接", onLink)
            ToolButton("代码", onCode)
            ToolButton("列表", onList)
            if (!isReply) ToolButton("隐藏", onHide)
            Spacer(Modifier.width(4.dp))
            IconButton(onClick = onSmiley) { Icon(Icons.Default.EmojiEmotions, "表情") }
            IconButton(onClick = onImage) { Icon(Icons.Default.Image, "图片") }
            IconButton(onClick = onFile) { Icon(Icons.Default.AttachFile, "附件") }
            if (!isReply) IconButton(onClick = onOptions) { Icon(Icons.Default.MoreVert, "选项") }
        }
    }
}

@Composable
private fun ToolButton(
    label: String,
    onClick: () -> Unit,
    bold: Boolean = false,
    italic: Boolean = false,
    underline: Boolean = false,
    strike: Boolean = false,
    color: androidx.compose.ui.graphics.Color = androidx.compose.ui.graphics.Color.Unspecified,
) {
    Box(
        Modifier.height(36.dp).width(38.dp).clip(RoundedCornerShape(6.dp)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            label,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (italic) androidx.compose.ui.text.font.FontStyle.Italic else androidx.compose.ui.text.font.FontStyle.Normal,
                textDecoration = when {
                    underline -> androidx.compose.ui.text.style.TextDecoration.Underline
                    strike -> androidx.compose.ui.text.style.TextDecoration.LineThrough
                    else -> null
                },
            ),
            color = if (color == androidx.compose.ui.graphics.Color.Unspecified) MaterialTheme.colorScheme.onSurface else color,
        )
    }
}

@Composable
private fun ThreadOptionsSheet(
    options: ThreadOptions,
    onChange: (ThreadOptions) -> Unit,
    onDismiss: () -> Unit,
) {
    val extra = LocalYcooExtra.current
    var price by remember { mutableStateOf(options.price.toString()) }
    var tags by remember { mutableStateOf(options.tags) }

    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 28.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("帖子选项", style = MaterialTheme.typography.titleMedium)
        Text("以下选项会直接影响其他用户能否看到内容，请谨慎设置。", style = MaterialTheme.typography.labelSmall, color = extra.faint)

        // 回复后可见正文（走裸 [hide] 标签）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("回复后可见", style = MaterialTheme.typography.bodyMedium)
                Text("正文包进 [hide]，未回复者看不到", style = MaterialTheme.typography.labelSmall, color = extra.faint)
            }
            Switch(checked = options.hideUntilReply, onCheckedChange = { onChange(options.copy(hideUntilReply = it)) })
        }

        // 回帖仅作者可见（hiddenreplies，与上面不是一回事）
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Default.Lock, null, Modifier.size(18.dp), tint = extra.faint)
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("回帖仅作者可见", style = MaterialTheme.typography.bodyMedium)
                Text("别人的回复只有你能看到", style = MaterialTheme.typography.labelSmall, color = extra.faint)
            }
            Switch(checked = options.repliesAuthorOnly, onCheckedChange = { onChange(options.copy(repliesAuthorOnly = it)) })
        }

        // 阅读权限：站点是固定档位（不限 / 童生 10 / 秀才 20 …），不是任意数字
        Column {
            Text("阅读权限", style = MaterialTheme.typography.bodyMedium)
            Spacer(Modifier.height(6.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                for ((perm, name) in READ_PERM_TIERS) {
                    FilterChip(
                        selected = options.readPerm == perm,
                        onClick = { onChange(options.copy(readPerm = perm)) },
                        label = { Text(name) },
                    )
                }
            }
            Text(
                "需要达到该等级才能查看，不限制时选「不限」",
                style = MaterialTheme.typography.labelSmall,
                color = extra.faint,
            )
        }

        OutlinedTextField(
            value = price, onValueChange = { v ->
                price = v.filter { it.isDigit() }.take(5)
                onChange(options.copy(price = price.toIntOrNull() ?: 0))
            },
            label = { Text("主题售价（星币）") },
            placeholder = { Text("0 = 免费") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        OutlinedTextField(
            value = tags, onValueChange = { v ->
                tags = v.take(60)
                onChange(options.copy(tags = tags))
            },
            label = { Text("标签") },
            placeholder = { Text("多个用逗号分隔") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )

        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("附加个人签名", style = MaterialTheme.typography.bodyMedium)
            }
            Switch(checked = options.useSignature, onCheckedChange = { onChange(options.copy(useSignature = it)) })
        }

        TextButton(onClick = onDismiss, modifier = Modifier.align(Alignment.End)) { Text("完成") }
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
                modifier = Modifier.size(30.dp).clickable { onPick(smileyCode(s.code)) },
            )
        }
    }
}

/** 接口给的是正则写法：/\\:loveliness\\:/ → :loveliness: */
fun smileyCode(raw: String): String = raw.removePrefix("/").removeSuffix("/").replace("\\", "")

/**
 * 阅读权限档位。
 *
 * 站点发帖页的 readperm 是 `<select>`（不限 / QQ游客 / 童生 10 / 秀才 20 /
 * 举人 30 / 进士 40 / 探花 50 / 榜眼 60），不是任意数字输入，
 * 所以客户端也照档位给，避免用户填一个站点不认的值。
 */
private val READ_PERM_TIERS = listOf(
    0 to "不限",
    10 to "童生",
    20 to "秀才",
    30 to "举人",
    40 to "进士",
    50 to "探花",
    60 to "榜眼",
)
