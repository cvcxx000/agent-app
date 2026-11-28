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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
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
    val pages = listOf("对话", "文件", "语音", "部署", "我的")
    val icons = listOf(
        Icons.Outlined.ChatBubbleOutline,
        Icons.Outlined.FolderOpen,
        Icons.Outlined.GraphicEq,
        Icons.Outlined.CloudUpload,
        Icons.Outlined.PersonOutline,
    )

    Scaffold(
        containerColor = Bg,
        topBar = {
            TopBar(
                title = if (tab == 0) "Agent" else pages[tab],
                subtitle = when (tab) {
                    0 -> if (prefs.configured()) prefs.model else "先配置模型"
                    1 -> "本机工作区"
                    2 -> "系统语音 · 后台播放"
                    3 -> if (prefs.useServerAccount) "已连 ${prefs.serverUrl}" else "部署后端与管理员"
                    else -> if (prefs.useServerAccount) "${prefs.serverEmail} · ${prefs.serverRole}" else "本地账号"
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
                3 -> DeployPage(prefs)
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
    if (prefs.availableCredits <= 0) {
        msgs.add(UiMsg("warn", "积分不足。先在「部署」或「我的」里查看账号额度。")); return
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
            var charged = result.cost
            if (result.tokens > 0) {
                if (prefs.useServerAccount) {
                    val (left, cost) = withContext(Dispatchers.IO) { ServerApi(prefs).spend(result.tokens) }
                    prefs.serverCredits = left
                    charged = cost
                } else {
                    charged = prefs.spend(result.tokens)
                }
            }
            msgs.add(UiMsg("assistant", result.text, "本轮 ${result.tokens} tokens · 扣 $charged 分"))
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
private fun DeployPage(prefs: Prefs) {
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    val installCommand = "curl -fsSL https://raw.githubusercontent.com/cvcxx000/agent-app/main/server/install.sh | sudo bash -s -- --port 8787 --credits 400"

    var serverUrl by remember { mutableStateOf(prefs.serverUrl) }
    var health by remember { mutableStateOf<ServerHealth?>(null) }
    var busy by remember { mutableStateOf(false) }
    var note by remember { mutableStateOf("") }
    var noteBad by remember { mutableStateOf(false) }

    var adminPass by remember { mutableStateOf("") }
    var initCredits by remember { mutableStateOf(prefs.defaultCredits.toString()) }
    var email by remember { mutableStateOf(prefs.serverEmail) }
    var password by remember { mutableStateOf("") }
    var account by remember {
        mutableStateOf(
            if (prefs.useServerAccount) ServerAccount(prefs.serverEmail, prefs.serverCredits, prefs.serverRole) else null
        )
    }

    var adminDefault by remember { mutableStateOf(prefs.defaultCredits.toString()) }
    var targetEmail by remember { mutableStateOf("") }
    var targetCredits by remember { mutableStateOf("") }

    var localUnlocked by remember { mutableStateOf(false) }
    var pin by remember { mutableStateOf("") }
    var localDefault by remember { mutableStateOf(prefs.defaultCredits.toString()) }
    var localCredits by remember { mutableStateOf(prefs.credits.toString()) }

    fun ok(text: String) { note = text; noteBad = false }
    fun bad(text: String) { note = text; noteBad = true }

    fun testConnection() {
        if (serverUrl.isBlank()) { bad("先填服务器地址"); return }
        busy = true
        scope.launch {
            try {
                val h = withContext(Dispatchers.IO) { ServerApi(prefs).health(serverUrl) }
                prefs.serverUrl = serverUrl
                health = h
                adminDefault = h.defaultCredits.toString()
                initCredits = h.defaultCredits.toString()
                ok("连接成功 · v${h.version} · ${h.users} 个账号 · 默认 ${h.defaultCredits} 分")
            } catch (e: Exception) {
                health = null
                bad("连接失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun applyAuth(auth: ServerAuth, message: String) {
        prefs.serverUrl = serverUrl
        prefs.applyServerAuth(auth)
        account = auth.account
        adminDefault = health?.defaultCredits?.toString() ?: prefs.defaultCredits.toString()
        ok("$message · ${auth.account.email} · ${auth.account.credits} 分 · ${auth.account.role}")
    }

    fun doSetup() {
        if (adminPass.length < 6) { bad("管理员密码至少 6 位"); return }
        busy = true
        scope.launch {
            try {
                val auth = withContext(Dispatchers.IO) {
                    ServerApi(prefs).setup(serverUrl, adminPass, initCredits.toIntOrNull() ?: 400)
                }
                applyAuth(auth, "管理员初始化成功")
                health = withContext(Dispatchers.IO) { ServerApi(prefs).health(serverUrl) }
            } catch (e: Exception) {
                bad("初始化失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun doLogin() {
        busy = true
        scope.launch {
            try {
                val auth = withContext(Dispatchers.IO) { ServerApi(prefs).login(serverUrl, email, password) }
                applyAuth(auth, "登录成功")
            } catch (e: Exception) {
                bad("登录失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun doRegister() {
        busy = true
        scope.launch {
            try {
                val auth = withContext(Dispatchers.IO) { ServerApi(prefs).register(serverUrl, email, password) }
                applyAuth(auth, "注册成功")
            } catch (e: Exception) {
                bad("注册失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun saveServerDefault() {
        val value = adminDefault.toIntOrNull() ?: return bad("默认积分要填数字")
        busy = true
        scope.launch {
            try {
                withContext(Dispatchers.IO) { ServerApi(prefs).adminSetDefaultCredits(value) }
                prefs.defaultCredits = value
                health = withContext(Dispatchers.IO) { ServerApi(prefs).health(serverUrl) }
                ok("默认积分已改为 $value，只影响新注册账号")
            } catch (e: Exception) {
                bad("修改失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun saveUserCredits() {
        val value = targetCredits.toIntOrNull() ?: return bad("积分要填数字")
        if (targetEmail.isBlank()) return bad("填账号邮箱")
        busy = true
        scope.launch {
            try {
                val u = withContext(Dispatchers.IO) { ServerApi(prefs).adminSetUserCredits(targetEmail, value) }
                if (u.email == prefs.serverEmail) {
                    prefs.serverCredits = u.credits
                    account = ServerAccount(u.email, u.credits, u.role)
                }
                ok("已把 ${u.email} 设为 ${u.credits} 分")
            } catch (e: Exception) {
                bad("修改失败：${e.message ?: e.javaClass.simpleName}")
            } finally { busy = false }
        }
    }

    fun unlockLocal() {
        if (pin.length < 4) { bad("管理员 PIN 至少 4 位"); return }
        if (!prefs.hasLocalAdmin) {
            prefs.setLocalAdmin(pin)
            localUnlocked = true
            ok("本机管理员已设置")
        } else if (prefs.verifyLocalAdmin(pin)) {
            localUnlocked = true
            ok("管理员已解锁")
        } else {
            bad("PIN 不对")
        }
        pin = ""
    }

    fun saveLocal() {
        val d = localDefault.toIntOrNull() ?: return bad("默认积分要填数字")
        val c = localCredits.toIntOrNull() ?: return bad("当前积分要填数字")
        prefs.defaultCredits = d
        prefs.credits = c
        ok("本机默认 $d 分，当前 $c 分")
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF0F1B2D)), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(18.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("后端部署", fontSize = 19.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        when {
                            health != null -> "已连接"
                            prefs.useServerAccount -> "已登录"
                            else -> "未连接"
                        },
                        if (health != null) Green else Color(0xFFF7BA1E),
                    )
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    "账号和积分放到你的服务器。默认 400 分，管理员能改，普通账号只读。",
                    fontSize = 12.sp, color = Color(0xFFB8C2D1), lineHeight = 18.sp,
                )
                Spacer(Modifier.height(12.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${if (prefs.useServerAccount) prefs.serverCredits else prefs.credits}", fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(" 积分", fontSize = 12.sp, color = Color(0xFFB8C2D1), modifier = Modifier.padding(top = 8.dp))
                    Spacer(Modifier.weight(1f))
                    Text(if (prefs.serverRole == "admin") "管理员" else "普通账号", fontSize = 12.sp, color = Color(0xFFB8C2D1))
                }
            }
        }

        SectionCard {
            StepHead("01", "在服务器执行命令", "需要 Linux、Node.js 18+；脚本会装成 systemd 服务")
            Spacer(Modifier.height(10.dp))
            Surface(color = Color(0xFF1D2129), shape = RoundedCornerShape(10.dp)) {
                Column(Modifier.padding(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("bash", fontSize = 10.sp, color = Color(0xFF86909C), fontFamily = FontFamily.Monospace)
                        Spacer(Modifier.weight(1f))
                        Text(
                            "复制",
                            Modifier.clickable {
                                clipboard.setText(AnnotatedString(installCommand))
                                ok("命令已复制")
                            }.padding(4.dp),
                            fontSize = 11.sp, color = Color(0xFF8FB4FF),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        installCommand,
                        fontSize = 11.sp, lineHeight = 17.sp,
                        color = Color(0xFFE5E6EB), fontFamily = FontFamily.Monospace,
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                "没装 Node 先执行：curl -fsSL https://deb.nodesource.com/setup_20.x | sudo bash - && sudo apt-get install -y nodejs",
                fontSize = 11.sp, color = Ink3, lineHeight = 16.sp,
            )
        }

        SectionCard {
            StepHead("02", "连接服务器", "公网地址形如 http://1.2.3.4:8787")
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = serverUrl, onValueChange = { serverUrl = it },
                label = { Text("服务器地址") }, singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                colors = fieldColors(),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = { testConnection() }, enabled = !busy,
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue),
                ) { Text(if (busy) "请稍等…" else "测试连接") }
                OutlinedButton(
                    onClick = { prefs.serverUrl = serverUrl; ok("地址已保存") },
                    modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                ) { Text("只保存", color = Ink2) }
            }
            if (note.isNotBlank()) {
                Spacer(Modifier.height(8.dp))
                Text(note, fontSize = 12.sp, color = if (noteBad) Warn else Green, lineHeight = 18.sp)
            }
        }

        SectionCard {
            StepHead("03", if (health?.initialized == false) "初始化管理员" else "登录 / 注册", "第一个管理员拥有改积分权限")
            Spacer(Modifier.height(10.dp))
            if (health?.initialized == false) {
                OutlinedTextField(
                    value = initCredits, onValueChange = { initCredits = it.filter { c -> c.isDigit() } },
                    label = { Text("新账号默认积分") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = adminPass, onValueChange = { adminPass = it },
                    label = { Text("管理员密码（至少 6 位）") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = { doSetup() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Blue),
                ) { Text("初始化并登录 admin@local") }
            } else {
                OutlinedTextField(
                    value = email, onValueChange = { email = it },
                    label = { Text("邮箱") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = password, onValueChange = { password = it },
                    label = { Text("密码") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), visualTransformation = PasswordVisualTransformation(),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { doLogin() }, enabled = !busy,
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    ) { Text("登录") }
                    OutlinedButton(
                        onClick = { doRegister() }, enabled = !busy,
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                    ) { Text("注册普通账号", color = Ink2) }
                }
            }
            account?.let { a ->
                Spacer(Modifier.height(12.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(Color(0xFFF7F8FA)).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Outlined.VerifiedUser, null, tint = if (a.role == "admin") Blue else Ink3, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(a.email, fontSize = 13.sp, color = Ink, fontWeight = FontWeight.Medium)
                        Text("${a.role} · ${a.credits} 分", fontSize = 11.sp, color = Ink3)
                    }
                    Text(
                        "退出", Modifier.clickable {
                            prefs.clearServerAuth(); account = null; ok("已退出云端账号")
                        }.padding(4.dp),
                        fontSize = 12.sp, color = Warn,
                    )
                }
            }
        }

        SectionCard {
            StepHead("04", "管理员权限", "只有 admin 能改默认积分和账号积分")
            Spacer(Modifier.height(10.dp))
            if (account?.role == "admin") {
                OutlinedTextField(
                    value = adminDefault, onValueChange = { adminDefault = it.filter { c -> c.isDigit() } },
                    label = { Text("新账号默认积分") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { saveServerDefault() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Green),
                ) { Text("保存默认积分") }
                Spacer(Modifier.height(14.dp))
                Text("改指定账号", fontSize = 13.sp, fontWeight = FontWeight.Medium, color = Ink)
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = targetEmail, onValueChange = { targetEmail = it },
                        label = { Text("账号邮箱") }, singleLine = true,
                        modifier = Modifier.weight(1.4f), colors = fieldColors(),
                    )
                    OutlinedTextField(
                        value = targetCredits, onValueChange = { targetCredits = it.filter { c -> c.isDigit() } },
                        label = { Text("积分") }, singleLine = true,
                        modifier = Modifier.weight(0.6f), colors = fieldColors(),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedButton(
                    onClick = { saveUserCredits() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                ) { Text("设置这个账号的积分", color = Ink2) }
            } else {
                Text(
                    "当前账号不是管理员。默认积分和其他账号的积分只读；服务端会拒绝普通账号的修改请求。",
                    fontSize = 12.sp, color = Ink3, lineHeight = 18.sp,
                )
            }
        }

        SectionCard {
            StepHead("05", "本机管理员", "不接服务器也能锁住 400 分设置")
            Spacer(Modifier.height(8.dp))
            Text("默认 400 分，只有本机管理员能改；普通使用不显示修改入口。", fontSize = 12.sp, color = Ink3, lineHeight = 18.sp)
            Spacer(Modifier.height(10.dp))
            if (!localUnlocked) {
                OutlinedTextField(
                    value = pin, onValueChange = { pin = it.filter { c -> c.isDigit() } },
                    label = { Text(if (prefs.hasLocalAdmin) "管理员 PIN" else "设置管理员 PIN（至少 4 位）") },
                    singleLine = true, modifier = Modifier.fillMaxWidth(),
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                Button(
                    onClick = { unlockLocal() }, enabled = !busy,
                    modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Ink),
                ) { Text(if (prefs.hasLocalAdmin) "解锁管理员" else "设置本机管理员") }
            } else {
                OutlinedTextField(
                    value = localDefault, onValueChange = { localDefault = it.filter { c -> c.isDigit() } },
                    label = { Text("默认积分") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = localCredits, onValueChange = { localCredits = it.filter { c -> c.isDigit() } },
                    label = { Text("当前账号积分") }, singleLine = true,
                    modifier = Modifier.fillMaxWidth(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = fieldColors(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = { saveLocal() }, enabled = !busy,
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Blue),
                    ) { Text("保存本机配置") }
                    OutlinedButton(
                        onClick = { localUnlocked = false; ok("已锁定管理员") },
                        modifier = Modifier.weight(1f), shape = RoundedCornerShape(8.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Line),
                    ) { Text("锁定", color = Ink2) }
                }
            }
        }

        Text(
            "开源仓库：github.com/cvcxx000/agent-app · 默认 400 分，管理员可改",
            Modifier.fillMaxWidth().padding(4.dp),
            fontSize = 11.sp, color = Ink3,
        )
    }
}

@Composable
private fun StepHead(no: String, title: String, sub: String) {
    Row(verticalAlignment = Alignment.Top) {
        Box(
            Modifier.size(26.dp).clip(RoundedCornerShape(7.dp)).background(BlueSoft),
            contentAlignment = Alignment.Center,
        ) { Text(no, fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Blue) }
        Spacer(Modifier.width(9.dp))
        Column {
            Text(title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = Ink)
            Text(sub, fontSize = 11.sp, color = Ink3, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun SectionCard(content: @Composable ColumnScope.() -> Unit) {
    Card(colors = CardDefaults.cardColors(containerColor = Card), shape = RoundedCornerShape(14.dp)) {
        Column(Modifier.padding(16.dp), content = content)
    }
}

@Composable
private fun StatusPill(text: String, dot: Color) {
    Row(
        Modifier.clip(RoundedCornerShape(20.dp)).background(Color(0x33FFFFFF)).padding(horizontal = 9.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(6.dp).clip(RoundedCornerShape(3.dp)).background(dot))
        Spacer(Modifier.width(5.dp))
        Text(text, fontSize = 11.sp, color = Color.White)
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = Blue,
    unfocusedBorderColor = Line,
    focusedContainerColor = Color(0xFFF7F8FA),
    unfocusedContainerColor = Color(0xFFF7F8FA),
)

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
                        Text(
                            if (prefs.useServerAccount) prefs.serverEmail else prefs.email.ifBlank { "本地账号" },
                            fontSize = 16.sp, fontWeight = FontWeight.SemiBold, color = Ink,
                        )
                        Text(
                            if (prefs.useServerAccount) {
                                if (prefs.serverRole == "admin") "云端账号 · 管理员" else "云端账号 · 普通账号"
                            } else "本地账号 · 未接服务器",
                            fontSize = 11.sp, color = Ink3,
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))
                Row(verticalAlignment = Alignment.Bottom) {
                    Text("${prefs.availableCredits}", fontSize = 30.sp, fontWeight = FontWeight.Bold, color = Ink)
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
                HLine()
                InfoRow("服务端", if (prefs.serverUrl.isBlank()) "未部署" else prefs.serverUrl, onClick = onSettings)
                HLine()
                InfoRow("默认积分", "${prefs.defaultCredits} 分", onClick = onSettings)
            }
        }
        Card(colors = CardDefaults.cardColors(containerColor = Color(0xFFF7F8FA)), shape = RoundedCornerShape(14.dp)) {
            Text(
                if (prefs.useServerAccount) {
                    "账号和积分在服务器记账。默认积分由管理员改；普通账号只能看自己的积分，服务端会拒绝越权修改。"
                } else {
                    "还没接服务器，当前是本机账本。默认 ${prefs.defaultCredits} 分，本机管理员可改；普通使用不显示修改入口。"
                },
                Modifier.padding(14.dp), fontSize = 12.sp, color = Ink3, lineHeight = 18.sp,
            )
        }
        Spacer(Modifier.weight(1f))
        Text("Agent for Android · 1.1.0", Modifier.fillMaxWidth(), fontSize = 11.sp, color = Ink3)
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
