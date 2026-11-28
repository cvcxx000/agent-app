package com.cvcxx.agent

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

private val Blue = Color(0xFF0052D9)
private val BlueSoft = Color(0xFFE8F1FF)
private val Bg = Color(0xFFF3F5F8)
private val Card = Color(0xFFFFFFFF)
private val Ink = Color(0xFF1D2129)
private val Ink2 = Color(0xFF4E5969)
private val Ink3 = Color(0xFF86909C)
private val Line = Color(0xFFE5E6EB)
private val Green = Color(0xFF00A870)
private val Warn = Color(0xFFD54941)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 33) {
            if (ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
                registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        setContent { AgentTheme { Root(this) } }
    }
}

@Composable
private fun AgentTheme(content: @Composable () -> Unit) {
    val scheme = lightColorScheme(
        primary = Blue,
        onPrimary = Color.White,
        secondary = Green,
        background = Bg,
        onBackground = Ink,
        surface = Card,
        onSurface = Ink,
        surfaceVariant = Color(0xFFF7F8FA),
        onSurfaceVariant = Ink2,
        outline = Line,
    )
    MaterialTheme(colorScheme = scheme, typography = Typography(
        bodyLarge = TextStyle(fontSize = 16.sp, color = Ink, lineHeight = 23.sp),
        bodyMedium = TextStyle(fontSize = 14.sp, color = Ink2, lineHeight = 21.sp),
        titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink),
        labelSmall = TextStyle(fontSize = 11.sp, color = Ink3),
    )) { content() }
}

data class UiMsg(val role: String, val text: String, val meta: String = "")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Root(context: Context) {
    val prefs = remember { Prefs(context) }
    var tab by remember { mutableStateOf(0) }
    var showSettings by remember { mutableStateOf(false) }
    val pages = listOf("对话", "文件", "语音", "我的")
    val icons = listOf(Icons.Outlined.ChatBubbleOutline, Icons.Outlined.FolderOpen, Icons.Outlined.GraphicEq, Icons.Outlined.PersonOutline)

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopBar(
                title = if (tab == 0) "Agent" else pages[tab],
                subtitle = when (tab) {
                    0 -> if (prefs.configured()) prefs.model else "先配置模型"
                    1 -> "本机工作区"
                    2 -> "系统语音 · 后台播放"
                    else -> "本地账号"
                },
                onSettings = { showSettings = true },
            )
        },
        bottomBar = {
            NavigationBar(containerColor = Card, tonalElevation = 0.dp) {
                pages.forEachIndexed { index, label ->
                    NavigationBarItem(
                        selected = tab == index,
                        onClick = { tab = index },
                        icon = { Icon(icons[index], contentDescription = label) },
                        label = { Text(label, fontSize = 12.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = Blue,
                            selectedTextColor = Blue,
                            indicatorColor = BlueSoft,
                            unselectedIconColor = Ink3,
                            unselectedTextColor = Ink3,
                        ),
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize()) {
            when (tab) {
                0 -> ChatPage(context, prefs, onSettings = { showSettings = true })
                1 -> FilesPage(context, prefs)
                2 -> VoicePage(context, prefs)
                else -> MePage(prefs, onSettings = { showSettings = true })
            }
        }
    }

    if (showSettings) {
        SettingsDialog(prefs, onClose = { showSettings = false })
    }
}

@Composable
private fun TopBar(title: String, subtitle: String, onSettings: () -> Unit) {
    Surface(color = Card, shadowElevation = 0.dp) {
        Row(
            Modifier.fillMaxWidth().statusBarsPadding().height(62.dp).padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Text(subtitle, fontSize = 12.sp, color = Ink3, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onSettings) {
                Icon(Icons.Outlined.Settings, contentDescription = "设置", tint = Ink2)
            }
        }
    }
}

@Composable
private fun ChatPage(context: Context, prefs: Prefs, onSettings: () -> Unit) {
    val msgs = remember { mutableStateListOf<UiMsg>() }
    var input by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val engine = remember { ModelApi(context, prefs) }

    LaunchedEffect(msgs.size) {
        if (msgs.isNotEmpty()) listState.animateScrollToItem(msgs.size - 1)
    }

    Column(Modifier.fillMaxSize()) {
        if (msgs.isEmpty()) {
            Column(
                Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Card(colors = CardDefaults.cardColors(containerColor = Card), shape = RoundedCornerShape(16.dp)) {
                    Column(Modifier.padding(20.dp)) {
                        Text("今天想做什么？", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                        Spacer(Modifier.height(6.dp))
                        Text("读写文件、抓网页、直接朗读。所有操作都在本机完成。", fontSize = 13.sp, color = Ink3, lineHeight = 20.sp)
                        Spacer(Modifier.height(18.dp))
                        listOf(
                            "读一下工作区里有什么文件",
                            "帮我写一个 hello.txt，内容是今天的日期",
                            "把这句话朗读出来：晚上好，今天辛苦了。"
                        ).forEach { text ->
                            Row(
                                Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FA))
                                    .clickable { input = text }.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Outlined.NorthEast, null, tint = Blue, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(8.dp))
                                Text(text, fontSize = 13.sp, color = Ink2)
                            }
                            Spacer(Modifier.height(8.dp))
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(16.dp, 12.dp, 16.dp, 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                items(msgs) { msg -> MessageRow(msg) }
            }
        }

        if (status.isNotBlank()) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = Blue)
                Spacer(Modifier.width(8.dp))
                Text(status, fontSize = 12.sp, color = Ink3)
            }
        }

        Surface(color = Card) {
            Row(
                Modifier.fillMaxWidth().navigationBarsPadding().padding(12.dp, 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.weight(1f),
                    placeholder = { Text("输入消息…", color = Ink3, fontSize = 14.sp) },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue,
                        unfocusedBorderColor = Line,
                        focusedContainerColor = Color(0xFFF7F8FA),
                        unfocusedContainerColor = Color(0xFFF7F8FA),
                    ),
                    maxLines = 4,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = {
                        if (!busy && input.isNotBlank()) {
                            val text = input.trim()
                            input = ""
                            send(prefs, msgs, text, onSettings, engine, scope) { b, s -> busy = b; status = s }
                        }
                    }),
                )
                Spacer(Modifier.width(8.dp))
                FilledIconButton(
                    onClick = {
                        if (!busy && input.isNotBlank()) {
                            val text = input.trim()
                            input = ""
                            send(prefs, msgs, text, onSettings, engine, scope) { b, s -> busy = b; status = s }
                        }
                    },
                    enabled = !busy,
                    colors = IconButtonDefaults.filledIconButtonColors(containerColor = Blue, disabledContainerColor = Line),
                    modifier = Modifier.size(46.dp),
                ) {
                    Icon(Icons.Outlined.ArrowUpward, "发送", tint = Color.White)
                }
            }
        }
    }
}

private fun send(
    prefs: Prefs,
    msgs: MutableList<UiMsg>,
    text: String,
    onSettings: () -> Unit,
    engine: ModelApi,
    scope: kotlinx.coroutines.CoroutineScope,
    setBusy: (Boolean, String) -> Unit,
) {
    if (!prefs.configured()) {
        onSettings()
        return
    }
    if (prefs.credits <= 0) {
        msgs.add(UiMsg("warn", "积分不足。本地账号额度用完，先在「我的」里查看。")); return
    }
    msgs.add(UiMsg("user", text, time()))
    setBusy(true, "正在处理…")
    scope.launch {
        try {
            val history = msgs.filter { it.role == "user" || it.role == "assistant" }
                .dropLast(1)
                .takeLast(12)
                .map { ChatMsg(if (it.role == "user") "user" else "assistant", it.text) }
            val result = withContext(Dispatchers.IO) {
                engine.run(history, text) { ev ->
                    if (ev.kind == "tool") scope.launch { msgs.add(UiMsg("tool", ev.text)) }
                }
            }
            msgs.add(UiMsg("assistant", result.text, "本轮 ${result.tokens} tokens · 扣 ${result.cost} 分"))
            result.toolLog.forEach { msgs.add(UiMsg("tool", it)) }
        } catch (e: Exception) {
            msgs.add(UiMsg("warn", "请求失败：${e.message ?: e.javaClass.simpleName}"))
        } finally {
            setBusy(false, "")
        }
    }
}

private fun time(): String = SimpleDateFormat("HH:mm", Locale.CHINA).format(Date())

@Composable
private fun MessageRow(msg: UiMsg) {
    when (msg.role) {
        "user" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Surface(color = Blue, shape = RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp), modifier = Modifier.widthIn(max = 300.dp)) {
                Text(msg.text, Modifier.padding(12.dp, 10.dp), color = Color.White, fontSize = 15.sp, lineHeight = 22.sp)
            }
        }
        "assistant" -> Column(Modifier.fillMaxWidth()) {
            Surface(color = Card, shape = RoundedCornerShape(14.dp, 14.dp, 14.dp, 4.dp), modifier = Modifier.widthIn(max = 330.dp)) {
                Text(msg.text, Modifier.padding(13.dp, 11.dp), color = Ink, fontSize = 15.sp, lineHeight = 23.sp)
            }
            if (msg.meta.isNotBlank()) {
                Text(msg.meta, Modifier.padding(start = 4.dp, top = 4.dp), fontSize = 10.sp, color = Ink3)
            }
        }
        "tool" -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
            Row(
                Modifier.clip(RoundedCornerShape(8.dp)).background(Color(0xFFF2F3F5)).padding(8.dp, 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Outlined.Build, null, tint = Ink3, modifier = Modifier.size(13.dp))
                Spacer(Modifier.width(5.dp))
                Text(msg.text.take(120), fontSize = 11.sp, color = Ink3, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        else -> Surface(color = Color(0xFFFFF1F0), shape = RoundedCornerShape(10.dp)) {
            Text(msg.text, Modifier.padding(12.dp), color = Warn, fontSize = 13.sp)
        }
    }
}

@Composable
private fun FilesPage(context: Context, prefs: Prefs) {
    var refresh by remember { mutableStateOf(0) }
    var preview by remember { mutableStateOf<Pair<String, String>?>(null) }
    var importing by remember { mutableStateOf(false) }
    val files = remember(refresh) { prefs.workspace.listFiles()?.sortedBy { it.name } ?: emptyList() }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        importing = true
        val name = displayName(context, uri) ?: "import_${System.currentTimeMillis()}.txt"
        try {
            context.contentResolver.openInputStream(uri)?.use { input ->
                File(prefs.workspace, name).outputStream().use { output -> input.copyTo(output) }
            }
            refresh++
            Toast.makeText(context, "已导入 $name", Toast.LENGTH_SHORT).show()
        } catch (e: Exception) {
            Toast.makeText(context, "导入失败：${e.message}", Toast.LENGTH_LONG).show()
        } finally {
            importing = false
        }
    }

    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("工作区", fontSize = 17.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Text("App 私有目录 · 可从手机导入文件", fontSize = 12.sp, color = Ink3)
            }
            Button(
                onClick = { launcher.launch(arrayOf("*/*")) },
                colors = ButtonDefaults.buttonColors(containerColor = Blue),
                shape = RoundedCornerShape(8.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
            ) {
                Icon(Icons.Outlined.Add, null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("导入", fontSize = 13.sp)
            }
        }
        Spacer(Modifier.height(14.dp))
        if (files.isEmpty()) {
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                Text("还没有文件。导入一个，或让 Agent 写一个。", color = Ink3, fontSize = 13.sp)
            }
        } else {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.weight(1f)) {
                items(files) { file ->
                    Row(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(Card)
                            .clickable {
                                preview = if (file.length() <= 200_000 && !file.isDirectory) {
                                    file.relativeTo(prefs.workspace).path to file.readText()
                                } else {
                                    file.name to "（目录或文件太大，暂不预览）"
                                }
                            }
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(if (file.isDirectory) Icons.Outlined.Folder else Icons.Outlined.Description, null, tint = Blue, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(file.name, fontSize = 14.sp, color = Ink, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(if (file.isDirectory) "目录" else "${file.length()} B · ${stamp(file)}", fontSize = 11.sp, color = Ink3)
                        }
                        Icon(Icons.Outlined.ChevronRight, null, tint = Ink3, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
        if (importing) Text("正在导入…", fontSize = 12.sp, color = Ink3)
    }

    preview?.let { (name, text) ->
        AlertDialog(
            onDismissRequest = { preview = null },
            title = { Text(name, fontSize = 16.sp, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                LazyColumn(Modifier.heightIn(max = 420.dp)) {
                    item { Text(text.take(5000), fontSize = 12.sp, lineHeight = 18.sp) }
                }
            },
            confirmButton = { TextButton(onClick = { preview = null }) { Text("关闭") } },
        )
    }
}

private fun stamp(file: File): String = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA).format(Date(file.lastModified()))

private fun displayName(context: Context, uri: Uri): String? {
    context.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
        if (index >= 0 && cursor.moveToFirst()) return cursor.getString(index)
    }
    return uri.lastPathSegment
}

@Composable
private fun VoicePage(context: Context, prefs: Prefs) {
    var text by remember { mutableStateOf("晚上好，今天辛苦了。") }
    var speed by remember { mutableStateOf(prefs.ttsSpeed) }
    Column(Modifier.fillMaxSize().padding(16.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Card), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(18.dp)) {
                Text("系统语音", fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                Spacer(Modifier.height(4.dp))
                Text("用手机自带 TTS 朗读；退出页面也会在后台播放，通知栏可停止。", fontSize = 12.sp, color = Ink3, lineHeight = 18.sp)
                Spacer(Modifier.height(16.dp))
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 2000) text = it },
                    modifier = Modifier.fillMaxWidth().height(150.dp),
                    placeholder = { Text("输入要朗读的文字…", color = Ink3) },
                    shape = RoundedCornerShape(10.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Blue, unfocusedBorderColor = Line,
                        focusedContainerColor = Color(0xFFF7F8FA), unfocusedContainerColor = Color(0xFFF7F8FA),
                    ),
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("语速", fontSize = 13.sp, color = Ink2)
                    Slider(
                        value = speed, onValueChange = { speed = it; prefs.ttsSpeed = it },
                        valueRange = 0.5f..2.0f, modifier = Modifier.weight(1f).padding(horizontal = 10.dp),
                        colors = SliderDefaults.colors(thumbColor = Blue, activeTrackColor = Blue),
                    )
                    Text(String.format("%.1fx", speed), fontSize = 12.sp, color = Ink3)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            if (text.isNotBlank()) TtsService.speak(context, text.trim(), speed)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    ) {
                        Icon(Icons.Outlined.PlayArrow, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("朗读")
                    }
                    OutlinedButton(
                        onClick = { TtsService.stop(context) },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                    ) { Text("停止", color = Ink2) }
                }
                Spacer(Modifier.height(8.dp))
                Text("${text.length} / 2000 字", fontSize = 11.sp, color = Ink3)
            }
        }
    }
}

@Composable
private fun MePage(prefs: Prefs, onSettings: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Card(colors = CardDefaults.cardColors(containerColor = Card), shape = RoundedCornerShape(14.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(BlueSoft),
                        contentAlignment = Alignment.Center,
                    ) { Text("A", color = Blue, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
                    Spacer(Modifier.width(12.dp))
                    Column {
                        Text(prefs.email.ifBlank { "本地账号" }, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink)
                        Text("数据只存在这台手机", fontSize = 11.sp, color = Ink3)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${prefs.credits}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
                    Text(" 积分", fontSize = 13.sp, color = Ink3, modifier = Modifier.padding(bottom = 5.dp))
                    Spacer(Modifier.weight(1f))
                    Text("1 分 = 1000 tokens", fontSize = 11.sp, color = Ink3)
                }
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Card), shape = RoundedCornerShape(14.dp)) {
            Column {
                InfoRow("模型", prefs.model, onClick = onSettings)
                HLine()
                InfoRow("接口", prefs.baseUrl, onClick = onSettings)
                HLine()
                InfoRow("密钥", if (prefs.apiKey.isBlank()) "未配置" else "已配置", onClick = onSettings)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F8FA)), shape = RoundedCornerShape(14.dp)) {
            Text(
                "第一版是本地账本：不上传账号，不联网记账。换手机或清数据后额度会重置；要做真订阅，后面接服务端。",
                Modifier.padding(14.dp), fontSize = 12.sp, color = Ink3, lineHeight = 18.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text("Agent for Android · 1.0.0", Modifier.fillMaxWidth(), fontSize = 11.sp, color = Ink3)
    }
}

@Composable
private fun HLine() = Divider(color = Line, thickness = 0.5.dp)

@Composable
private fun InfoRow(label: String, value: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, fontSize = 13.sp, color = Ink2, modifier = Modifier.width(64.dp))
        Text(value, fontSize = 13.sp, color = Ink, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis)
        Icon(Icons.Outlined.ChevronRight, null, tint = Ink3, modifier = Modifier.size(16.dp))
    }
}

@Composable
private fun SettingsDialog(prefs: Prefs, onClose: () -> Unit) {
    var baseUrl by remember { mutableStateOf(prefs.baseUrl) }
    var apiKey by remember { mutableStateOf(prefs.apiKey) }
    var model by remember { mutableStateOf(prefs.model) }
    var email by remember { mutableStateOf(prefs.email) }
    AlertDialog(
        onDismissRequest = onClose,
        title = { Text("模型与账号", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = baseUrl, onValueChange = { baseUrl = it },
                    label = { Text("Base URL") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                )
                OutlinedTextField(
                    value = apiKey, onValueChange = { apiKey = it },
                    label = { Text("API Key") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                )
                OutlinedTextField(
                    value = model, onValueChange = { model = it },
                    label = { Text("模型") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = email, onValueChange = { email = it },
                    label = { Text("账号标识（可选）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Base URL 写到 /v1 为止，App 会自己拼 /chat/completions。", fontSize = 11.sp, color = Ink3)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                prefs.baseUrl = baseUrl
                prefs.apiKey = apiKey
                prefs.model = model
                prefs.email = email
                onClose()
            }) { Text("保存") }
        },
        dismissButton = { TextButton(onClick = onClose) { Text("取消") } },
        containerColor = Card,
        shape = RoundedCornerShape(16.dp),
    )
}
