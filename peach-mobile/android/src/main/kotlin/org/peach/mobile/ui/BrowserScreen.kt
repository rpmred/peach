package org.peach.mobile.ui

import android.view.ViewGroup
import android.widget.FrameLayout
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView

/** Standard Material 3 Jetpack Compose browser shell with dominant >=70% WebView and §8b follow bar. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BrowserScreen(
    controller: BrowserController,
    onEnsureNotificationPermission: () -> Unit = {},
    onRequestBiometric: (title: String, subtitle: String, onVerified: () -> Unit, onDenied: (String) -> Unit) -> Unit,
) {
    var showTabsSheet by remember { mutableStateOf(false) }
    var showAgentSheet by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current
    val activeTab = controller.activeTab

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("browser_root"),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Compact Material 3 browser toolbar (omnibox, navigation, tab switcher, agent sheet trigger)
            Surface(tonalElevation = 2.dp, modifier = Modifier.fillMaxWidth().testTag("top_bar")) {
                Row(
                    modifier = Modifier.fillMaxWidth().height(56.dp).padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = controller::goBack, enabled = activeTab?.canGoBack == true, modifier = Modifier.size(40.dp).testTag("btn_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    IconButton(onClick = controller::goForward, enabled = activeTab?.canGoForward == true, modifier = Modifier.size(40.dp).testTag("btn_forward")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Forward")
                    }
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.weight(1f).height(40.dp).padding(horizontal = 4.dp),
                    ) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.fillMaxSize().padding(horizontal = 12.dp)) {
                            BasicTextField(
                                value = controller.omniboxText,
                                onValueChange = { controller.omniboxText = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurfaceVariant),
                                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                keyboardActions = KeyboardActions(onGo = { keyboard?.hide(); controller.navigate(controller.omniboxText) }),
                                modifier = Modifier.fillMaxWidth().testTag("omnibox_input"),
                            )
                        }
                    }
                    IconButton(onClick = controller::reload, modifier = Modifier.size(40.dp).testTag("btn_reload")) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Reload")
                    }
                    OutlinedButton(
                        onClick = { showTabsSheet = true },
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                        modifier = Modifier.height(32.dp).defaultMinSize(minWidth = 34.dp).testTag("btn_tabs"),
                    ) {
                        Text("${controller.tabs.size}", style = MaterialTheme.typography.labelLarge)
                    }
                    IconButton(onClick = { showAgentSheet = true }, modifier = Modifier.size(40.dp).testTag("btn_agent")) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = "Peach Agent")
                    }
                }
            }

            if (activeTab?.loading == true) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth().height(2.dp).testTag("load_progress"))
            }

            // Dominant WebView viewport (>= 70% height and >= 300px in both browser and §8b follow bar modes)
            val fgTick = controller.foregroundTick
            Box(modifier = Modifier.weight(1f).fillMaxWidth().testTag("webview_viewport")) {
                if (activeTab != null) {
                    AndroidView(
                        modifier = Modifier.fillMaxSize(),
                        factory = { ctx -> FrameLayout(ctx) },
                        update = { container ->
                            val view = activeTab.surface.webView
                            if (fgTick >= 0 && view.parent !== container) {
                                (view.parent as? ViewGroup)?.removeView(view)
                                container.removeAllViews()
                                container.addView(view, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
                            }
                        },
                    )
                }
            }

            // Compact passive §8b follow bar (shown only while agent is active or awaiting approval/presence)
            val gate = controller.pendingGate
            if (controller.agentActive || gate != null) {
                Surface(tonalElevation = 4.dp, modifier = Modifier.fillMaxWidth().testTag("follow_bar")) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(controller.agentHeadline, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(controller.agentDetail, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        if (gate != null) {
                            OutlinedButton(onClick = { controller.denyPendingGate() }, modifier = Modifier.testTag("btn_deny")) { Text("Deny") }
                            Button(
                                onClick = {
                                    if (gate.decision == "needs_presence") {
                                        onRequestBiometric(
                                            "Confirm Peach action",
                                            gate.description,
                                            { controller.approvePendingGate(presenceVerified = true) },
                                            { err -> controller.denyPendingGate(err) },
                                        )
                                    } else {
                                        controller.approvePendingGate(presenceVerified = false)
                                    }
                                },
                                modifier = Modifier.testTag("btn_approve"),
                            ) { Text("Approve") }
                        } else if (controller.personHolds) {
                            Button(onClick = controller::giveBack, modifier = Modifier.testTag("btn_resume")) { Text("Resume") }
                            OutlinedButton(onClick = controller::stopAgent, modifier = Modifier.testTag("btn_stop")) { Text("Stop") }
                        } else {
                            OutlinedButton(onClick = controller::takeOver, modifier = Modifier.testTag("btn_take_over")) { Text("Take Over") }
                            Button(onClick = controller::stopAgent, modifier = Modifier.testTag("btn_stop")) { Text("Stop") }
                        }
                    }
                }
            }
        }
    }

    if (showTabsSheet) {
        ModalBottomSheet(onDismissRequest = { showTabsSheet = false }, modifier = Modifier.testTag("tab_switcher_sheet")) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Tabs", style = MaterialTheme.typography.titleLarge)
                    FilledTonalButton(
                        onClick = { controller.createTab(); showTabsSheet = false },
                        modifier = Modifier.testTag("btn_new_tab"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null)
                        Spacer(Modifier.width(4.dp))
                        Text("New tab")
                    }
                }
                Spacer(Modifier.height(8.dp))
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp)) {
                    items(controller.tabs, key = { it.id }) { tab ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clickable { controller.switchTab(tab.id); showTabsSheet = false }
                                    .padding(vertical = 6.dp)
                                    .testTag("tab_item_${tab.id}"),
                            ) {
                                Text(tab.title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(tab.url, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            IconButton(onClick = { controller.closeTab(tab.id) }, modifier = Modifier.testTag("btn_close_${tab.id}")) {
                                Icon(Icons.Filled.Close, contentDescription = "Close tab")
                            }
                        }
                        HorizontalDivider()
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    if (showAgentSheet) {
        AgentBottomSheet(controller = controller, onEnsureNotificationPermission = onEnsureNotificationPermission, onDismiss = { showAgentSheet = false })
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AgentBottomSheet(controller: BrowserController, onEnsureNotificationPermission: () -> Unit, onDismiss: () -> Unit) {
    var taskInput by remember { mutableStateOf("") }
    var askReply by remember { mutableStateOf("") }
    var endpoint by remember { mutableStateOf(controller.remoteEndpoint) }
    var model by remember { mutableStateOf(controller.remoteModel) }
    var apiKey by remember { mutableStateOf(controller.remoteApiKey) }

    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.testTag("agent_sheet")) {
        Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text("Peach Agent", style = MaterialTheme.typography.titleLarge)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = taskInput,
                    onValueChange = { taskInput = it },
                    placeholder = { Text("Describe a task for this page") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("agent_task_input"),
                )
                Button(
                    onClick = { onEnsureNotificationPermission(); controller.startAgent(taskInput); taskInput = ""; onDismiss() },
                    enabled = taskInput.isNotBlank(),
                    modifier = Modifier.testTag("btn_run_agent"),
                ) { Text("Run") }
            }

            controller.pendingAsk?.let { ask ->
                HorizontalDivider()
                Text(ask.text, style = MaterialTheme.typography.bodyMedium)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = askReply, onValueChange = { askReply = it }, singleLine = true, modifier = Modifier.weight(1f).testTag("ask_reply_input"))
                    Button(onClick = { controller.replyToAsk("text", askReply); askReply = "" }, enabled = askReply.isNotBlank(), modifier = Modifier.testTag("btn_reply_send")) { Text("Send") }
                    OutlinedButton(onClick = { controller.replyToAsk("yes") }, modifier = Modifier.testTag("btn_reply_yes")) { Text("Yes") }
                    OutlinedButton(onClick = { controller.replyToAsk("no") }, modifier = Modifier.testTag("btn_reply_no")) { Text("No") }
                }
            }

            HorizontalDivider()
            val localStatus = controller.installedLocalModel?.let { "Installed local model: ${it.name}" } ?: "No local model file installed"
            Text(localStatus, style = MaterialTheme.typography.bodySmall, modifier = Modifier.testTag("local_model_status"))
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text("Allow remote model egress", style = MaterialTheme.typography.bodyMedium)
                Switch(
                    checked = controller.remoteConsentGranted,
                    onCheckedChange = { controller.updateRemoteSettings(endpoint, model, apiKey, it) },
                    modifier = Modifier.testTag("switch_remote_consent"),
                )
            }
            OutlinedTextField(
                value = endpoint,
                onValueChange = { endpoint = it; controller.updateRemoteSettings(it, model, apiKey, controller.remoteConsentGranted) },
                label = { Text("Remote endpoint URL") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("input_remote_endpoint"),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = model,
                    onValueChange = { model = it; controller.updateRemoteSettings(endpoint, it, apiKey, controller.remoteConsentGranted) },
                    label = { Text("Model") },
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("input_remote_model"),
                )
                OutlinedTextField(
                    value = apiKey,
                    onValueChange = { apiKey = it; controller.updateRemoteSettings(endpoint, model, it, controller.remoteConsentGranted) },
                    label = { Text("API key") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.weight(1f).testTag("input_remote_key"),
                )
            }

            if (controller.stepLog.isNotEmpty()) {
                HorizontalDivider()
                LazyColumn(modifier = Modifier.fillMaxWidth().heightIn(max = 120.dp)) {
                    items(controller.stepLog.take(8)) { entry ->
                        Text(entry, style = MaterialTheme.typography.bodySmall, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(vertical = 2.dp))
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}
