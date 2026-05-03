package com.zhiliaoai

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zhiliaoai.data.ApiClient
import com.zhiliaoai.data.ChatConversationVO
import com.zhiliaoai.data.ChatMessageVO
import com.zhiliaoai.data.ChatRequestVO
import com.zhiliaoai.data.DocumentVO
import com.zhiliaoai.data.KnowledgeBaseVO
import com.zhiliaoai.data.Repository
import com.zhiliaoai.data.SessionStore
import com.zhiliaoai.data.SimpleBaseVO
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val session = SessionStore(this)
        val repository = Repository(ApiClient(session))
        setContent {
            MaterialTheme(
                colorScheme = lightColorScheme(
                    primary = Color(0xFF2563EB),
                    secondary = Color(0xFF0F766E),
                    tertiary = Color(0xFF7C3AED),
                    surface = Color(0xFFFAFAFA),
                    surfaceVariant = Color(0xFFF1F5F9),
                    primaryContainer = Color(0xFFDCEBFF),
                    secondaryContainer = Color(0xFFDDF7EF),
                ),
            ) {
                Surface(modifier = Modifier.fillMaxSize()) {
                    ZhiliaoApp(session, repository)
                }
            }
        }
    }
}

@Composable
private fun ZhiliaoApp(session: SessionStore, repository: Repository) {
    var token by remember { mutableStateOf(session.token) }
    if (token.isNullOrBlank()) {
        LoginScreen(repository) {
            session.token = it
            token = it
        }
    } else {
        MainShell(repository) {
            session.clear()
            token = null
        }
    }
}

@Composable
private fun LoginScreen(repository: Repository, onLoggedIn: (String) -> Unit) {
    val scope = rememberCoroutineScope()
    var username by remember { mutableStateOf("root") }
    var password by remember { mutableStateOf("123123") }
    var error by remember { mutableStateOf<String?>(null) }
    var loading by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        ElevatedCard(shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.SmartToy, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("智聊 AI", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                }
                Text("移动端知识库智能助手", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(24.dp))
                OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth(), singleLine = true)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(
                    password,
                    { password = it },
                    label = { Text("密码") },
                    visualTransformation = PasswordVisualTransformation(),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                )
                if (error != null) {
                    Spacer(Modifier.height(10.dp))
                    StatusText(error.orEmpty(), isError = true)
                }
                Spacer(Modifier.height(20.dp))
                Button(
                    enabled = !loading,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                    onClick = {
                        loading = true
                        error = null
                        scope.launch {
                            runCatching { repository.login(username, password) }
                                .onSuccess { res ->
                                    val token = res.data?.token
                                    if (res.code == 0 && !token.isNullOrBlank()) onLoggedIn(token) else error = res.message ?: "登录失败"
                                }
                                .onFailure { error = it.message ?: "网络异常" }
                            loading = false
                        }
                    },
                ) {
                    if (loading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                    }
                    Text(if (loading) "登录中" else "登录")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainShell(repository: Repository, onLogout: () -> Unit) {
    var tab by remember { mutableStateOf(0) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (tab == 0) "AI 对话" else "知识库", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (tab == 0) "流式问答与知识库增强" else "文档向量化与检索管理",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onLogout) {
                        Icon(Icons.Default.Logout, contentDescription = "退出")
                    }
                },
            )
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = tab == 0,
                    onClick = { tab = 0 },
                    icon = { Icon(Icons.Default.Chat, contentDescription = null) },
                    label = { Text("聊天") },
                )
                NavigationBarItem(
                    selected = tab == 1,
                    onClick = { tab = 1 },
                    icon = { Icon(Icons.Default.LibraryBooks, contentDescription = null) },
                    label = { Text("知识库") },
                )
            }
        },
    ) { padding ->
        Column(Modifier.padding(padding)) {
            if (tab == 0) ChatScreen(repository) else KnowledgeScreen(repository)
        }
    }
}

@Composable
private fun ChatScreen(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var conversations by remember { mutableStateOf<List<ChatConversationVO>>(emptyList()) }
    var currentId by remember { mutableStateOf<String?>(null) }
    var messages by remember { mutableStateOf<List<ChatMessageVO>>(emptyList()) }
    var input by remember { mutableStateOf("") }
    var chatType by remember { mutableStateOf("simple") }
    var knowledge by remember { mutableStateOf<List<SimpleBaseVO>>(emptyList()) }
    val selectedKnowledge = remember { mutableStateListOf<String>() }
    val resourceIds = remember { mutableStateListOf<String>() }
    var typeMenu by remember { mutableStateOf(false) }
    var sending by remember { mutableStateOf(false) }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }

    fun reload() {
        scope.launch {
            conversations = repository.conversations().data.orEmpty()
            knowledge = repository.simpleKnowledge().data.orEmpty()
        }
    }

    LaunchedEffect(Unit) { reload() }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                notice = "附件上传中..."
                noticeIsError = false
                runCatching { repository.uploadChatFile(context, uri) }
                    .onSuccess { res ->
                        if (res.code == 0 && !res.data.isNullOrBlank()) {
                            resourceIds.add(res.data)
                            notice = "附件已添加到本轮对话"
                        } else {
                            notice = res.message ?: "附件上传失败"
                            noticeIsError = true
                        }
                    }
                    .onFailure {
                        notice = it.message ?: "附件上传失败"
                        noticeIsError = true
                    }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedButton(onClick = {
                currentId = null
                messages = emptyList()
                resourceIds.clear()
                notice = "已开启新对话"
                noticeIsError = false
            }) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(4.dp))
                Text("新建")
            }
            OutlinedButton(onClick = { typeMenu = true }) {
                Text(chatTypeLabel(chatType))
            }
            DropdownMenu(expanded = typeMenu, onDismissRequest = { typeMenu = false }) {
                listOf("simple", "simpleRAG", "multimodal", "multimodalRAG").forEach {
                    DropdownMenuItem(text = { Text(chatTypeLabel(it)) }, onClick = {
                        chatType = it
                        typeMenu = false
                    })
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        if (conversations.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                items(conversations.take(12)) { c ->
                    FilterChip(
                        selected = currentId == c.id,
                        onClick = {
                            currentId = c.id
                            scope.launch {
                                messages = c.id?.let { repository.conversationDetail(it).data?.messages }.orEmpty()
                            }
                        },
                        label = {
                            Text(
                                c.title ?: "未命名",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        },
                    )
                }
            }
        }

        if (chatType.contains("RAG")) {
            Spacer(Modifier.height(8.dp))
            SectionTitle("选择知识库")
            LazyRow(modifier = Modifier.height(54.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(knowledge) { item ->
                    FilterChip(
                        selected = selectedKnowledge.contains(item.id),
                        onClick = {
                            if (selectedKnowledge.contains(item.id)) selectedKnowledge.remove(item.id) else selectedKnowledge.add(item.id)
                        },
                        label = { Text(item.name) },
                    )
                }
            }
            if (selectedKnowledge.isEmpty()) {
                StatusText("知识库对话需要先选择至少一个知识库", isError = true)
            }
        }

        if (notice != null) {
            Spacer(Modifier.height(8.dp))
            StatusText(notice.orEmpty(), isError = noticeIsError)
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (messages.isEmpty()) {
                item {
                    EmptyCard("直接提问，或选择知识库后开启 RAG 对话。支持上传文档作为本轮附件。")
                }
            }
            items(messages) { msg -> MessageBubble(msg) }
        }

        if (resourceIds.isNotEmpty()) {
            AssistChip(
                onClick = { resourceIds.clear() },
                label = { Text("已选择 ${resourceIds.size} 个附件，点击清空") },
                leadingIcon = { Icon(Icons.Default.CheckCircle, contentDescription = null) },
            )
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                Icon(Icons.Default.AttachFile, contentDescription = "上传附件")
            }
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text("询问任何问题") },
                modifier = Modifier.weight(1f),
                minLines = 1,
                maxLines = 4,
            )
            IconButton(
                enabled = input.isNotBlank() && !sending && (!chatType.contains("RAG") || selectedKnowledge.isNotEmpty()),
                onClick = {
                    val text = input.trim()
                    input = ""
                    sending = true
                    notice = null
                    scope.launch {
                        var conversationId = currentId
                        if (conversationId.isNullOrBlank()) {
                            conversationId = repository.createConversation(text).data?.id
                            currentId = conversationId
                        }
                        val cid = conversationId
                        if (cid.isNullOrBlank()) {
                            notice = "创建对话失败"
                            noticeIsError = true
                            sending = false
                            return@launch
                        }
                        val userMessage = ChatMessageVO(role = "USER", content = text)
                        val assistant = ChatMessageVO(role = "ASSISTANT", content = "")
                        messages = messages + userMessage + assistant
                        var answer = ""
                        runCatching {
                            repository.streamChat(
                                ChatRequestVO(
                                    conversationId = cid,
                                    content = text,
                                    resourceIds = resourceIds.toList(),
                                    knowledgeIds = selectedKnowledge.toList(),
                                    chatType = chatType,
                                ),
                            ) { delta ->
                                answer += delta
                                scope.launch {
                                    messages = messages.dropLast(1) + assistant.copy(content = answer)
                                }
                            }
                        }.onFailure {
                            notice = it.message ?: "对话失败"
                            noticeIsError = true
                            messages = messages.dropLast(1) + assistant.copy(content = "对话失败，请稍后重试。")
                        }
                        resourceIds.clear()
                        sending = false
                        reload()
                    }
                },
            ) {
                if (sending) {
                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                } else {
                    Icon(Icons.Default.Send, contentDescription = "发送")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun KnowledgeScreen(repository: Repository) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var bases by remember { mutableStateOf<List<KnowledgeBaseVO>>(emptyList()) }
    var selected by remember { mutableStateOf<KnowledgeBaseVO?>(null) }
    var documents by remember { mutableStateOf<List<DocumentVO>>(emptyList()) }
    var name by remember { mutableStateOf("") }
    var desc by remember { mutableStateOf("") }
    var notice by remember { mutableStateOf<String?>(null) }
    var noticeIsError by remember { mutableStateOf(false) }
    var uploading by remember { mutableStateOf(false) }

    fun reloadBases() {
        scope.launch { bases = repository.knowledgeList().data.orEmpty() }
    }

    fun reloadDocs(baseId: String) {
        scope.launch { documents = repository.documents(baseId).data?.records.orEmpty() }
    }

    LaunchedEffect(Unit) { reloadBases() }

    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val baseId = selected?.id
        if (uri != null && !baseId.isNullOrBlank()) {
            scope.launch {
                uploading = true
                notice = "文档上传并向量化中..."
                noticeIsError = false
                val res = runCatching { repository.uploadKnowledgeFile(context, baseId, uri) }
                res.onSuccess {
                    if (it.code == 0) {
                        notice = "文档已完成向量化入库"
                    } else {
                        notice = it.message ?: "文档上传失败"
                        noticeIsError = true
                    }
                }.onFailure {
                    notice = it.message ?: "文档上传失败"
                    noticeIsError = true
                }
                uploading = false
                reloadDocs(baseId)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedCard(shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.padding(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LibraryBooks, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    Spacer(Modifier.width(8.dp))
                    Text("新增知识库", fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it }, label = { Text("名称") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(desc, { desc = it }, label = { Text("描述") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            val res = runCatching { repository.createKnowledge(name.trim(), desc.trim()) }
                            res.onSuccess {
                                if (it.code == 0) {
                                    notice = "知识库创建成功"
                                    noticeIsError = false
                                    name = ""
                                    desc = ""
                                    reloadBases()
                                } else {
                                    notice = it.message ?: "创建失败"
                                    noticeIsError = true
                                }
                            }.onFailure {
                                notice = it.message ?: "创建失败"
                                noticeIsError = true
                            }
                        }
                    },
                ) {
                    Text("创建")
                }
            }
        }

        if (notice != null) {
            StatusText(notice.orEmpty(), isError = noticeIsError)
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (bases.isEmpty()) {
                item {
                    EmptyCard("暂无知识库。先创建一个知识库，再上传文档进行向量化。")
                }
            }
            items(bases) { base ->
                Card(
                    onClick = {
                        selected = base
                        base.id?.let { reloadDocs(it) }
                    },
                    colors = CardDefaults.cardColors(
                        containerColor = if (selected?.id == base.id) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                    ),
                ) {
                    Column(Modifier.padding(14.dp)) {
                        Row {
                            Icon(Icons.Default.LibraryBooks, null)
                            Spacer(Modifier.width(8.dp))
                            Text(base.name, fontWeight = FontWeight.SemiBold)
                        }
                        if (!base.description.isNullOrBlank()) Text(base.description)
                    }
                }
            }
            item {
                selected?.let { base ->
                    Spacer(Modifier.height(8.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("文档：${base.name}", fontWeight = FontWeight.SemiBold)
                        OutlinedButton(enabled = !uploading, onClick = { filePicker.launch(arrayOf("*/*")) }) {
                            Icon(if (uploading) Icons.Default.CloudUpload else Icons.Default.Article, null)
                            Spacer(Modifier.width(4.dp))
                            Text(if (uploading) "处理中" else "上传")
                        }
                    }
                }
            }
            if (selected != null && documents.isEmpty()) {
                item {
                    EmptyCard("当前知识库还没有文档。上传 PDF、Word、Excel、PPT 或文本文件后即可用于 RAG 问答。")
                }
            }
            items(documents) { doc ->
                ElevatedCard {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Description, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text(doc.fileName ?: "未命名文档", fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(doc.fileType ?: "", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (doc.isEmbedding == true) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MessageBubble(message: ChatMessageVO) {
    val isUser = message.role.lowercase() == "user"
    Row(Modifier.fillMaxWidth(), horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start) {
        Card(
            modifier = Modifier.fillMaxWidth(0.86f),
            colors = CardDefaults.cardColors(
                containerColor = if (isUser) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
            ),
            shape = RoundedCornerShape(8.dp),
        ) {
            Text(
                text = if (message.content.isBlank() && !isUser) "思考中..." else message.content,
                modifier = Modifier.padding(12.dp),
            )
        }
    }
}

@Composable
private fun EmptyCard(text: String) {
    ElevatedCard(shape = RoundedCornerShape(8.dp)) {
        Text(text, modifier = Modifier.padding(16.dp), style = MaterialTheme.typography.bodyMedium)
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        fontWeight = FontWeight.SemiBold,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun StatusText(text: String, isError: Boolean) {
    Card(
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isError) Color(0xFFFFE5E5) else Color(0xFFE8F7EF),
        ),
    ) {
        Row(Modifier.fillMaxWidth().padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(
                if (isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                contentDescription = null,
                tint = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
            )
            Spacer(Modifier.width(8.dp))
            Text(
                text = text,
                color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodySmall,
            )
        }
    }
}

private fun chatTypeLabel(type: String): String = when (type) {
    "simpleRAG" -> "知识库对话"
    "multimodal" -> "多模态对话"
    "multimodalRAG" -> "多模态知识库"
    else -> "普通对话"
}
