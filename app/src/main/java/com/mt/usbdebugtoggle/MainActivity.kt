package com.mt.usbdebugtoggle

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import androidx.compose.foundation.isSystemInDarkTheme
import android.os.Build
import kotlinx.coroutines.launch

/**
 * 権限付与の手順を案内する画面。
 *
 * 状態はどれも「今この瞬間の端末設定を読んだ値」でしかなく、保持する意味がないため、
 * ViewModel は置かずに画面内で読み直す方式にしている。
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            AppTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    SetupScreen()
                }
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // 画面で切り替えた結果をホーム画面側にも反映する。
        UsbDebugWidget.updateAll(this)
    }
}

@Composable
private fun AppTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val dark = isSystemInDarkTheme()
    val colors = when {
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> darkColorScheme()
        else -> lightColorScheme()
    }
    MaterialTheme(colorScheme = colors, content = content)
}

@Composable
private fun SetupScreen() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current

    var granted by remember { mutableStateOf(AdbSettings.hasPermission(context)) }
    var debugEnabled by remember { mutableStateOf(AdbSettings.isEnabled(context)) }
    var rootAvailable by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    // 画面が見えている間だけ、戻ってきたタイミングで最新の状態を読み直す。
    LaunchedEffect(Unit) {
        lifecycleOwner.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            granted = AdbSettings.hasPermission(context)
            debugEnabled = AdbSettings.isEnabled(context)
        }
    }

    // root が使えるかの判定は時間がかかるので、権限が無い時だけ一度だけ調べる。
    LaunchedEffect(granted) {
        rootAvailable = if (granted) false else RootGrant.isAvailable()
    }

    Scaffold { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Text(
                text = stringRes(R.string.app_name),
                style = MaterialTheme.typography.headlineSmall,
            )

            if (granted) {
                ToggleCard(
                    enabled = debugEnabled,
                    onChange = { next ->
                        if (AdbSettings.setEnabled(context, next)) {
                            debugEnabled = next
                            UsbDebugWidget.updateAll(context)
                            message = null
                        } else {
                            message = stringRes(context, R.string.toggle_failed)
                        }
                    },
                )
                InfoCard(
                    title = stringRes(R.string.usage_title),
                    body = stringRes(R.string.usage_body),
                )
            } else {
                InfoCard(
                    title = stringRes(R.string.permission_needed_title),
                    body = stringRes(R.string.permission_needed_body),
                )

                Card(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = stringRes(R.string.root_grant_title),
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Text(
                            text = stringRes(
                                if (rootAvailable) R.string.root_grant_body
                                else R.string.root_unavailable_body,
                            ),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Button(
                            enabled = rootAvailable && !working,
                            onClick = {
                                working = true
                                scope.launch {
                                    val ok = RootGrant.grantPermission(context)
                                    granted = AdbSettings.hasPermission(context)
                                    message = stringRes(
                                        context,
                                        if (ok && granted) R.string.root_grant_success
                                        else R.string.root_grant_failed,
                                    )
                                    working = false
                                }
                            },
                        ) {
                            Text(text = stringRes(R.string.root_grant_button))
                        }
                    }
                }

                CommandCard(command = "adb shell ${AdbSettings.grantCommand(context)}")
            }

            InfoCard(
                title = stringRes(R.string.warning_title),
                body = stringRes(R.string.warning_body),
            )

            message?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
private fun ToggleCard(enabled: Boolean, onChange: (Boolean) -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(
                    text = stringRes(R.string.tile_label),
                    style = MaterialTheme.typography.titleMedium,
                )
                Text(
                    text = stringRes(if (enabled) R.string.state_on else R.string.state_off),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Switch(checked = enabled, onCheckedChange = onChange)
        }
    }
}

@Composable
private fun InfoCard(title: String, body: String) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(text = title, style = MaterialTheme.typography.titleMedium)
            Text(text = body, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

@Composable
private fun CommandCard(command: String) {
    val context = LocalContext.current
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = stringRes(R.string.adb_command_title),
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                text = command,
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
            )
            Button(onClick = { copyToClipboard(context, command) }) {
                Text(text = stringRes(R.string.copy_button))
            }
        }
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
    if (clipboard == null) {
        return
    }
    clipboard.setPrimaryClip(ClipData.newPlainText(context.getString(R.string.app_name), text))
}

@Composable
private fun stringRes(id: Int): String = LocalContext.current.getString(id)

private fun stringRes(context: Context, id: Int): String = context.getString(id)
