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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Article
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.LibraryBooks
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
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
            MaterialTheme {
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
        Text("智聊 AI", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("移动端知识库智能助手", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(28.dp))
        OutlinedTextField(username, { username = it }, label = { Text("用户名") }, modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            password,
            { password = it },
            label = { Text("密码") },
            visualTransformation = PasswordVisualTransformation(),
            modifier = Modifier.fillMaxWidth(),
        )
        if (error != null) {
            Spacer(Modifier.height(8.dp))
            Text(error.orEmpty(), color = MaterialTheme.colorScheme.error)
        }
        Spacer(Modifier.height(20.dp))
        Button(
            enabled = !loading,
            modifier = Modifier.fillMaxWidth(),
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
            Text(if (loading) "登录中" else "登录")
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
                title = { Text(if (tab == 0) "AI 对话" else "知识库") },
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
                val res = repository.uploadChatFile(context, uri)
                res.data?.let { resourceIds.add(it) }
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = {
                currentId = null
                messages = emptyList()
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

        if (chatType.contains("RAG")) {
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
        }

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            item {
                if (conversations.isNotEmpty()) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        conversations.take(6).forEach { c ->
                            AssistChip(
                                onClick = {
                                    currentId = c.id
                                    scope.launch {
                                        messages = c.id?.let { repository.conversationDetail(it).data?.messages }.orEmpty()
                                    }
                                },
                                label = { Text(c.title ?: "未命名") },
                            )
                        }
                    }
                }
            }
            if (messages.isEmpty()) {
                item {
                    EmptyCard("直接提问，或选择知识库后开启 RAG 对话。")
                }
            }
            items(messages) { msg -> MessageBubble(msg) }
        }

        if (resourceIds.isNotEmpty()) {
            Text("已选择 ${resourceIds.size} 个附件", style = MaterialTheme.typography.bodySmall)
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                enabled = input.isNotBlank(),
                onClick = {
                    val text = input.trim()
                    input = ""
                    scope.launch {
                        var conversationId = currentId
                        if (conversationId.isNullOrBlank()) {
                            conversationId = repository.createConversation(text).data?.id
                            currentId = conversationId
                        }
                        val cid = conversationId
                        if (cid.isNullOrBlank()) return@launch
                        val userMessage = ChatMessageVO(role = "USER", content = text)
                        val assistant = ChatMessageVO(role = "ASSISTANT", content = "")
                        messages = messages + userMessage + assistant
                        var answer = ""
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
                        resourceIds.clear()
                        reload()
                    }
                },
            ) {
                Icon(Icons.Default.Send, contentDescription = "发送")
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
                repository.uploadKnowledgeFile(context, baseId, uri)
                reloadDocs(baseId)
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ElevatedCard(shape = RoundedCornerShape(8.dp)) {
            Column(Modifier.padding(12.dp)) {
                Text("新增知识库", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(name, { name = it }, label = { Text("名称") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(desc, { desc = it }, label = { Text("描述") }, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                Button(
                    enabled = name.isNotBlank(),
                    onClick = {
                        scope.launch {
                            repository.createKnowledge(name.trim(), desc.trim())
                            name = ""
                            desc = ""
                            reloadBases()
                        }
                    },
                ) {
                    Text("创建")
                }
            }
        }

        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                        OutlinedButton(onClick = { filePicker.launch(arrayOf("*/*")) }) {
                            Icon(Icons.Default.Article, null)
                            Spacer(Modifier.width(4.dp))
                            Text("上传")
                        }
                    }
                }
            }
            items(documents) { doc ->
                ElevatedCard {
                    Column(Modifier.padding(14.dp)) {
                        Text(doc.fileName ?: "未命名文档", fontWeight = FontWeight.Medium)
                        Text(doc.fileType ?: "", style = MaterialTheme.typography.bodySmall)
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

private fun chatTypeLabel(type: String): String = when (type) {
    "simpleRAG" -> "知识库对话"
    "multimodal" -> "多模态对话"
    "multimodalRAG" -> "多模态知识库"
    else -> "普通对话"
}
