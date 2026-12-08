package com.mokidown.novelaiv5.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mokidown.novelaiv5.data.GoogleTranslationException
import com.mokidown.novelaiv5.data.GoogleTranslationClient
import com.mokidown.novelaiv5.data.GoogleModelState
import com.mokidown.novelaiv5.data.TranslationLengthException
import com.mokidown.novelaiv5.data.TranslationNetworkException
import com.mokidown.novelaiv5.data.TranslationProvider
import com.mokidown.novelaiv5.data.TranslationSettings
import com.mokidown.novelaiv5.data.PromptTranslationService
import com.mokidown.novelaiv5.model.Naiv5Prompt
import com.mokidown.novelaiv5.parser.PromptBilingual
import com.mokidown.novelaiv5.parser.PromptLanguage
import com.mokidown.novelaiv5.parser.TranslationQuery
import com.mokidown.novelaiv5.ui.theme.PromptMonoFont
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URI
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import javax.net.ssl.SSLException

internal val LocalPromptTranslations = staticCompositionLocalOf<PromptTranslationService> {
    error("PromptTranslationService is not available")
}

@Composable
internal fun rememberPromptTranslations(queries: Set<TranslationQuery>): PromptTranslations {
    val service = LocalPromptTranslations.current
    val configuration by service.configuration.collectAsStateWithLifecycle()
    val network by service.network.collectAsStateWithLifecycle()
    val googleModel by service.googleModel.collectAsStateWithLifecycle()
    val google = configuration.provider == TranslationProvider.GOOGLE_FREE
    val offlineReady = google && googleModel == GoogleModelState.Ready
    var translated by remember(queries, configuration) { mutableStateOf(service.cached(queries)) }
    var loading by remember(queries, configuration, network, offlineReady) { mutableStateOf(false) }
    var failure by remember(queries, configuration, network, offlineReady) { mutableStateOf<String?>(null) }
    var retry by remember { mutableStateOf(0) }

    LaunchedEffect(queries, configuration, network, offlineReady, retry) {
        translated = service.cached(queries)
        if (queries.all(translated::containsKey)) return@LaunchedEffect
        failure = null
        loading = true
        try {
            delay(500)
            service.fill(queries)
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            failure = translationError(error, google, network == null)
        } finally {
            translated = service.cached(queries)
            loading = false
        }
    }
    val pending = queries.any { it !in translated }
    val downloading = pending && google && googleModel == GoogleModelState.Downloading
    val shownFailure = failure.takeUnless { downloading }
    val message = when {
        downloading -> "正在下载 Google 中英离线模型…"
        loading -> "正在翻译…"
        google && queries.any { it in translated && PromptBilingual.lookup(it) == null } -> "Google Translate"
        else -> null
    }
    return PromptTranslations(
        translated, message, shownFailure,
        needsModel = shownFailure != null && google && !offlineReady,
    ) { retry++ }
}

internal data class PromptTranslations(
    val values: Map<TranslationQuery, String>,
    val message: String?,
    val failure: String?,
    val needsModel: Boolean,
    val retry: () -> Unit,
)

private fun translationError(error: Exception, google: Boolean, disconnected: Boolean): String {
    val provider = if (google) "Google 网页翻译" else "翻译接口"
    return when (error) {
        is GoogleTranslationException -> when (error.status) {
            429 -> "${provider}限流（HTTP 429）。"
            in 300..399 -> "${provider}返回了跳转（HTTP ${error.status}）。"
            else -> "${provider}返回 HTTP ${error.status}。"
        }
        is TranslationLengthException -> "单行内容超过${provider}的长度限制。"
        is TranslationNetworkException -> "当前没有可用网络。"
        is UnknownHostException -> "无法解析${provider}的域名。"
        is SocketTimeoutException -> "连接${provider}超时。"
        is ConnectException -> "无法连接到${provider}。"
        is SSLException -> "${provider}的安全连接失败。"
        else -> if (disconnected && google) "设备端翻译暂未完成。" else "${provider}暂时无法返回有效译文。"
    }
}

@Composable
internal fun PromptWorkbench(
    prompts: List<Naiv5Prompt>,
    onCopied: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val groups = remember(prompts) { prompts.map(PromptBilingual::groups) }
    val queries = remember(groups) {
        groups.flatten().flatMap { group -> group.lines.flatMap(PromptBilingual::queries) }.toSet()
    }
    val translation = rememberPromptTranslations(queries)
    val translated = translation.values
    val colors = MaterialTheme.colorScheme
    val commands = remember(prompts, translated) { prompts.map { PromptBilingual.englishCommand(it, translated) } }
    val currentCommand = commands.singleOrNull()
    val clipboard = LocalClipboardManager.current
    var copied by remember(currentCommand) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1500)
            copied = false
        }
    }
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
            ) {
                Text("逐行英汉对照", style = MaterialTheme.typography.titleSmall, color = colors.onSurface, modifier = Modifier.weight(1f))
                if (currentCommand != null) {
                    IconButton(onClick = {
                        clipboard.setText(AnnotatedString(currentCommand))
                        copied = true
                        onCopied("Bot 指令")
                    }) {
                        PromptCopyIcon(copied, "复制 Bot 指令")
                    }
                }
                TranslationSettingsButton(compact = true)
            }
            translation.message?.takeIf { translation.failure == null }?.let { status ->
                Text(status, style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            }
            if (translation.failure != null) {
                Text(translation.failure, color = colors.error, style = MaterialTheme.typography.bodySmall)
                TextButton(onClick = translation.retry) { Text("重试翻译") }
            }
            groups.forEachIndexed { index, promptGroups ->
                if (promptGroups.isEmpty()) return@forEachIndexed
                if (prompts.size > 1) Text("指令 " + (index + 1), style = MaterialTheme.typography.titleSmall)
                for (group in promptGroups) {
                    Text(group.label, color = colors.primary, style = MaterialTheme.typography.labelLarge)
                    group.lines.forEachIndexed { lineIndex, line ->
                        if (lineIndex > 0) HorizontalDivider(color = colors.outlineVariant)
                        val lineQueries = remember(line) { PromptBilingual.queries(line) }
                        val counterpart = remember(line, translated) { PromptBilingual.counterpart(line, translated) }
                        val missing = lineQueries.any { it !in translated }
                        PromptComparisonRow(
                            line = line,
                            counterpart = counterpart.orEmpty(),
                            english = lineQueries.any { it.target == PromptLanguage.ENGLISH },
                            missing = missing,
                        )
                    }
                }
                val command = commands[index]
                if (command == null) {
                    Text("英文提示词齐全后即可复制 Bot 指令。", style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
                } else if (prompts.size > 1) {
                    CopyablePromptBlock(title = "Bot 绘图指令", text = command, onCopied = onCopied)
                } else {
                    Text("Bot 绘图指令", style = MaterialTheme.typography.labelLarge, color = colors.primary)
                    Surface(shape = RoundedCornerShape(8.dp), color = colors.surfaceContainerLow, modifier = Modifier.fillMaxWidth()) {
                        SelectionContainer {
                            Text(
                                command,
                                modifier = Modifier.padding(8.dp),
                                fontFamily = PromptMonoFont,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PromptComparisonRow(
    line: String,
    counterpart: String,
    english: Boolean,
    missing: Boolean,
) {
    val colors = MaterialTheme.colorScheme
    BoxWithConstraints(
        modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
    ) {
        val source: @Composable (Modifier) -> Unit = { block ->
            Text(
                text = line,
                modifier = block,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.onSurface,
            )
        }
        val translation: @Composable (Modifier) -> Unit = { block ->
            Box(block) {
                SelectionContainer {
                    val label = when {
                        missing -> if (english) "英文待补全" else "中文待补全"
                        counterpart == line -> "保留原文"
                        english -> "英文"
                        else -> "中文"
                    }
                    Column {
                        Text(label, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold, color = colors.primary)
                        if (counterpart != line && counterpart.isNotBlank()) {
                            Text(counterpart, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                        }
                    }
                }
            }
        }
        if (maxWidth >= 500.dp) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                source(Modifier.weight(1f))
                translation(Modifier.weight(1f))
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                source(Modifier.fillMaxWidth())
                translation(Modifier.fillMaxWidth())
            }
        }
    }
}

@Composable
internal fun TranslationSettingsButton(compact: Boolean = false) {
    val service = LocalPromptTranslations.current
    val current by service.configuration.collectAsStateWithLifecycle()
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(onClick = { open = true }) {
        Text(if (compact) "翻译设置" else "提示词翻译设置")
    }
    if (open) TranslationSettingsDialog(current, service, onDismiss = { open = false })
}

@Composable
private fun TranslationSettingsDialog(
    current: TranslationSettings,
    service: PromptTranslationService,
    onDismiss: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    var provider by remember(current) { mutableStateOf(current.provider) }
    var endpoint by remember(current) { mutableStateOf(current.endpoint) }
    var model by remember(current) { mutableStateOf(current.model) }
    var secret by remember { mutableStateOf("") }
    var showProviders by remember { mutableStateOf(false) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val googleModel by service.googleModel.collectAsStateWithLifecycle()

    fun save() {
        val value = endpoint.trim().trimEnd('/')
        if (provider != TranslationProvider.GOOGLE_FREE) {
            val url = runCatching { URI(value) }.getOrNull()
            if (url?.scheme !in listOf("https", "http") || url?.host == null || url.userInfo != null || url.fragment != null) {
                error = "请输入有效的 HTTP 或 HTTPS 接口地址。"
                return
            }
            if (provider == TranslationProvider.CHAT_COMPATIBLE && model.isBlank()) {
                error = "请填写模型名称。"
                return
            }
        }
        val settings = if (provider == TranslationProvider.GOOGLE_FREE) {
            TranslationSettings()
        } else {
            val key = secret.trim().ifEmpty {
                if (provider == current.provider && value == current.endpoint) current.apiKey else ""
            }
            TranslationSettings(provider, value, model.trim(), key)
        }

        saving = true
        error = null
        scope.launch {
            try {
                service.save(settings)
                onDismiss()
            } catch (failure: CancellationException) {
                throw failure
            } catch (_: Exception) {
                error = "无法保存翻译设置。"
            } finally {
                saving = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = { if (!saving) onDismiss() },
        title = { Text("提示词翻译") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Box {
                    TextButton(onClick = { showProviders = true }, enabled = !saving) {
                        Text(provider.label + " ▾")
                    }
                    DropdownMenu(expanded = showProviders, onDismissRequest = { showProviders = false }) {
                        TranslationProvider.entries.forEach { option ->
                            DropdownMenuItem(text = { Text(option.label) }, onClick = {
                                if (provider != option) {
                                    provider = option
                                    endpoint = when (option) {
                                        current.provider -> current.endpoint
                                        TranslationProvider.GOOGLE_COMPATIBLE -> GoogleTranslationClient.CLOUD_ENDPOINT
                                        else -> ""
                                    }
                                    model = if (option == current.provider) current.model else ""
                                    secret = ""
                                }
                                showProviders = false
                            })
                        }
                    }
                }
                if (provider == TranslationProvider.GOOGLE_FREE) {
                    Text("Google Translate 免费中英翻译。模型下载完成后，译文在本机生成。", style = MaterialTheme.typography.bodySmall)
                    when (val state = googleModel) {
                        GoogleModelState.Ready -> Text("中英离线模型已就绪。", style = MaterialTheme.typography.bodySmall)
                        GoogleModelState.Downloading -> Text("正在下载中英离线模型…", style = MaterialTheme.typography.bodySmall)
                        else -> {
                            if (state is GoogleModelState.Failed) {
                                val code = state.code?.let { "（代码 $it）" }.orEmpty()
                                Text("离线模型下载失败$code。", color = MaterialTheme.colorScheme.error)
                            }
                            TextButton(onClick = service::downloadGoogleModel, enabled = !saving) {
                                Text("下载中英离线模型（约 30 MB）")
                            }
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = endpoint,
                        onValueChange = { endpoint = it },
                        label = { Text(if (provider == TranslationProvider.CHAT_COMPATIBLE) "API 地址（例如 https://服务地址/v1）" else "翻译接口地址") },
                        enabled = !saving,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Uri),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    if (provider == TranslationProvider.CHAT_COMPATIBLE) {
                        OutlinedTextField(
                            value = model,
                            onValueChange = { model = it },
                            label = { Text("模型") },
                            enabled = !saving,
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    OutlinedTextField(
                        value = secret,
                        onValueChange = { secret = it },
                        label = { Text(if (current.provider == provider && current.apiKey.isNotEmpty()) "API 密钥（留空保留）" else "API 密钥（可选）") },
                        enabled = !saving,
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Text("在线翻译只发送需要翻译的提示词。", style = MaterialTheme.typography.bodySmall)
                error?.let { Text(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !saving) { Text("取消") } },
        confirmButton = { TextButton(onClick = ::save, enabled = !saving) { Text("保存") } },
    )
}
