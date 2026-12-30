package com.privnote.app.feature.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.privnote.app.core.settings.AppSettings
import com.privnote.app.core.settings.ThemeMode
import kotlin.math.roundToInt

@Composable
fun SettingsRoute(
    onBack: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val rebuilding by viewModel.rebuilding.collectAsStateWithLifecycle()
    val message by viewModel.message.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(message) {
        val current = message
        if (current != null) {
            snackbarHostState.showSnackbar(current)
            viewModel.consumeMessage()
        }
    }
    SettingsScreen(
        settings = settings,
        semanticAvailable = viewModel.semanticAvailable,
        rebuilding = rebuilding,
        snackbarHostState = snackbarHostState,
        onBack = onBack,
        onThemeMode = viewModel::setThemeMode,
        onDynamicColor = viewModel::setDynamicColor,
        onFontSize = viewModel::setFontSize,
        onLineHeight = viewModel::setLineHeight,
        onScreenshotBlocked = viewModel::setScreenshotBlocked,
        onSetPin = viewModel::setPin,
        onDisablePin = viewModel::disableAppLock,
        onRebuildIndex = viewModel::rebuildSemanticIndex,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: AppSettings,
    semanticAvailable: Boolean,
    rebuilding: Boolean,
    snackbarHostState: SnackbarHostState,
    onBack: () -> Unit,
    onThemeMode: (ThemeMode) -> Unit,
    onDynamicColor: (Boolean) -> Unit,
    onFontSize: (Int) -> Unit,
    onLineHeight: (Int) -> Unit,
    onScreenshotBlocked: (Boolean) -> Unit,
    onSetPin: (String) -> Unit,
    onDisablePin: (String, (Boolean) -> Unit) -> Unit,
    onRebuildIndex: () -> Unit,
) {
    var fontSize by remember(settings.fontSizeSp) { mutableIntStateOf(settings.fontSizeSp) }
    var lineHeight by remember(settings.lineHeightSp) { mutableIntStateOf(settings.lineHeightSp) }
    var pinDialog by remember { mutableStateOf<PinDialogMode?>(null) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("设置") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "返回")
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
        ) {
            SectionTitle("外观")
            Text(text = "主题", style = MaterialTheme.typography.titleSmall)
            ThemeMode.entries.forEach { mode ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onThemeMode(mode) }
                        .padding(vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    RadioButton(
                        selected = settings.themeMode == mode,
                        onClick = { onThemeMode(mode) },
                    )
                    Text(
                        text = themeLabel(mode),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(start = 4.dp),
                    )
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "动态取色", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "Android 12+ 跟随壁纸配色（纯黑主题除外）",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.dynamicColor && settings.themeMode != ThemeMode.Black,
                    onCheckedChange = onDynamicColor,
                    enabled = settings.themeMode != ThemeMode.Black,
                )
            }
            Text(
                text = "正文字号：$fontSize sp",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            Slider(
                value = fontSize.toFloat(),
                onValueChange = { fontSize = it.roundToInt() },
                valueRange = 13f..22f,
                steps = 8,
                onValueChangeFinished = { onFontSize(fontSize) },
            )
            Text(
                text = "行距：$lineHeight sp",
                style = MaterialTheme.typography.titleSmall,
                modifier = Modifier.padding(top = 8.dp),
            )
            Slider(
                value = lineHeight.toFloat(),
                onValueChange = { lineHeight = it.roundToInt() },
                valueRange = 20f..34f,
                steps = 13,
                onValueChangeFinished = { onLineHeight(lineHeight) },
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            SectionTitle("隐私与安全")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "应用锁", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "启动或离开超过 30 秒后需要输入 PIN 解锁",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.appLockEnabled,
                    onCheckedChange = { checked ->
                        pinDialog = if (checked) PinDialogMode.Set else PinDialogMode.Disable
                    },
                )
            }
            if (settings.appLockEnabled) {
                TextButton(onClick = { pinDialog = PinDialogMode.Change }) {
                    Text("修改 PIN")
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(text = "防止截屏", style = MaterialTheme.typography.bodyLarge)
                    Text(
                        text = "禁止系统截图，并在最近任务中隐藏内容",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(
                    checked = settings.screenshotBlocked,
                    onCheckedChange = onScreenshotBlocked,
                )
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            SectionTitle("AI 与索引")
            Text(
                text = if (semanticAvailable) "本地语义索引可用" else "本地语义索引不可用（模型未加载）",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Button(
                onClick = onRebuildIndex,
                enabled = semanticAvailable && !rebuilding,
                modifier = Modifier.padding(top = 12.dp),
            ) {
                if (rebuilding) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                    )
                    Spacer(Modifier.width(8.dp))
                    Text("正在重建…")
                } else {
                    Text("重建语义索引")
                }
            }
            HorizontalDivider(modifier = Modifier.padding(vertical = 16.dp))
            SectionTitle("数据")
            Text(
                text = "回收站中的笔记保留 30 天后自动清理；所有笔记、索引与设置仅保存在本机。",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.padding(bottom = 24.dp))
        }
    }

    pinDialog?.let { mode ->
        PinDialog(
            mode = mode,
            onDismiss = { pinDialog = null },
            onSetPin = { pin ->
                onSetPin(pin)
                pinDialog = null
            },
            onDisable = { pin, onResult ->
                onDisablePin(pin) { success ->
                    onResult(success)
                    if (success) pinDialog = null
                }
            },
        )
    }
}

private enum class PinDialogMode { Set, Change, Disable }

@Composable
private fun PinDialog(
    mode: PinDialogMode,
    onDismiss: () -> Unit,
    onSetPin: (String) -> Unit,
    onDisable: (String, (Boolean) -> Unit) -> Unit,
) {
    var pin by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf<String?>(null) }
    val setting = mode != PinDialogMode.Disable
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                when (mode) {
                    PinDialogMode.Set -> "启用应用锁"
                    PinDialogMode.Change -> "修改 PIN"
                    PinDialogMode.Disable -> "关闭应用锁"
                },
            )
        },
        text = {
            Column {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { value ->
                        if (value.length <= 8 && value.all { it.isDigit() }) {
                            pin = value
                            error = null
                        }
                    },
                    label = { Text(if (mode == PinDialogMode.Disable) "当前 PIN" else "PIN（4-8 位数字）") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                )
                if (setting) {
                    Spacer(Modifier.width(8.dp))
                    OutlinedTextField(
                        value = confirm,
                        onValueChange = { value ->
                            if (value.length <= 8 && value.all { it.isDigit() }) {
                                confirm = value
                                error = null
                            }
                        },
                        label = { Text("确认 PIN") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                    )
                }
                error?.let { message ->
                    Text(
                        text = message,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        modifier = Modifier.padding(top = 8.dp),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (setting) {
                        when {
                            pin.length < 4 -> error = "PIN 至少 4 位数字"
                            pin != confirm -> error = "两次输入的 PIN 不一致"
                            else -> onSetPin(pin)
                        }
                    } else {
                        if (pin.isEmpty()) {
                            error = "请输入 PIN"
                        } else {
                            onDisable(pin) { success ->
                                if (!success) {
                                    error = "PIN 错误"
                                    pin = ""
                                }
                            }
                        }
                    }
                },
            ) { Text(if (setting) "确定" else "关闭应用锁") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("取消") }
        },
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier.padding(top = 4.dp, bottom = 8.dp),
    )
}

private fun themeLabel(mode: ThemeMode): String = when (mode) {
    ThemeMode.System -> "跟随系统"
    ThemeMode.Light -> "浅色"
    ThemeMode.Dark -> "深色"
    ThemeMode.Black -> "纯黑"
}
