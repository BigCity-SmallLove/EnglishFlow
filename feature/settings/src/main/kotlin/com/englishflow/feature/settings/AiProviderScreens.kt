package com.englishflow.feature.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Key
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.englishflow.core.model.AiCapability
import com.englishflow.core.model.AiFeatureSlot
import com.englishflow.core.model.ContentProviderConfig
import com.englishflow.core.model.UiState
import com.englishflow.core.ui.R as UiR
import com.englishflow.core.ui.components.EmptyStateView
import com.englishflow.core.ui.components.EnglishFlowTopBar
import com.englishflow.core.ui.components.ErrorStateView
import com.englishflow.core.ui.components.LoadingStateView
import com.englishflow.core.ui.components.SectionHeader
import com.englishflow.core.ui.components.StatusPill

@Composable
fun AiProviderListRoute(
    onNavigateBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiProviderSettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.listUiState.collectAsStateWithLifecycle()
    val statusMessage by viewModel.listStatusMessage.collectAsStateWithLifecycle()
    AiProviderListScreen(
        uiState = uiState,
        statusMessage = statusMessage,
        onClearStatus = viewModel::clearListStatus,
        onNavigateBack = onNavigateBack,
        onAddProvider = onAddProvider,
        onEditProvider = onEditProvider,
        onToggleEnabled = viewModel::toggleEnabled,
        onSetDefault = viewModel::setDefault,
        onDeleteProvider = viewModel::deleteProvider,
        onTestConnection = viewModel::testConnectionFromList,
        onAssignSlot = viewModel::updateSlotAssignment,
        onRetry = viewModel::retry,
        modifier = modifier,
    )
}

@Composable
fun AiProviderListScreen(
    uiState: UiState<AiProvidersListModel>,
    statusMessage: String?,
    onClearStatus: () -> Unit,
    onNavigateBack: () -> Unit,
    onAddProvider: () -> Unit,
    onEditProvider: (String) -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    onSetDefault: (String) -> Unit,
    onDeleteProvider: (String) -> Unit,
    onTestConnection: (String) -> Unit,
    onAssignSlot: (AiFeatureSlot, String?, String?) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        if (!statusMessage.isNullOrBlank()) {
            snackbarHostState.showSnackbar(statusMessage)
            onClearStatus()
        }
    }

    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.ai_providers_title),
                onNavigateBack = onNavigateBack,
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddProvider) {
                Icon(Icons.Outlined.Add, contentDescription = stringResource(UiR.string.action_add))
            }
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            is UiState.Error -> ErrorStateView(
                message = uiState.message,
                onRetry = onRetry,
                modifier = Modifier.padding(innerPadding),
            )
            is UiState.Empty -> Unit
            is UiState.Success -> {
                val model = uiState.data
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Card(
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            ),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Security,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = stringResource(UiR.string.ai_providers_security_title),
                                        style = MaterialTheme.typography.titleMedium,
                                    )
                                    Text(
                                        text = stringResource(UiR.string.ai_providers_security_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                }
                            }
                        }
                    }

                    if (model.providers.isEmpty()) {
                        item {
                            EmptyStateView(
                                icon = Icons.Outlined.Key,
                                title = stringResource(UiR.string.ai_providers_empty_title),
                                description = stringResource(UiR.string.ai_providers_empty_body),
                                actionLabel = stringResource(UiR.string.action_add),
                                onAction = onAddProvider,
                                modifier = Modifier.padding(vertical = 24.dp),
                            )
                        }
                    } else {
                        items(model.providers, key = { it.id }) { provider ->
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(text = provider.providerName, style = MaterialTheme.typography.titleMedium)
                                            Text(
                                                text = "${provider.capability.name} • ${provider.defaultModelId}",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                        Switch(
                                            checked = provider.isEnabled,
                                            onCheckedChange = { onToggleEnabled(provider.id, it) },
                                        )
                                    }
                                    Text(
                                        text = provider.baseUrl,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Text(
                                        text = if (provider.hasApiKey) {
                                            "Keystore: ${provider.apiKeyMaskedPreview ?: "****"}"
                                        } else {
                                            "Keystore: 未设置密钥"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        OutlinedButton(onClick = { onTestConnection(provider.id) }) {
                                            Text(stringResource(UiR.string.ai_provider_action_test_connection))
                                        }
                                        if (!provider.isDefault) {
                                            OutlinedButton(onClick = { onSetDefault(provider.id) }) {
                                                Text("设为默认")
                                            }
                                        } else {
                                            StatusPill(
                                                text = "默认",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                            )
                                        }
                                        IconButton(onClick = { onEditProvider(provider.id) }) {
                                            Icon(Icons.Outlined.Edit, contentDescription = stringResource(UiR.string.action_edit))
                                        }
                                        IconButton(onClick = { onDeleteProvider(provider.id) }) {
                                            Icon(Icons.Outlined.Delete, contentDescription = stringResource(UiR.string.action_delete))
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            SectionHeader(title = stringResource(UiR.string.ai_provider_slots_title))
                        }
                        items(model.slotAssignments, key = { it.slot.name }) { assignment ->
                            var expanded by remember { mutableStateOf(false) }
                            val assignedProvider = model.providers.firstOrNull { it.id == assignment.providerId }
                            OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = assignment.slot.name, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = assignedProvider?.let {
                                                "${it.providerName} (${assignment.modelIdOverride ?: it.defaultModelId})"
                                            } ?: "使用系统默认服务商",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    OutlinedButton(onClick = { expanded = true }) {
                                        Icon(Icons.Outlined.Star, contentDescription = null)
                                        Text("选择")
                                    }
                                    DropdownMenu(
                                        expanded = expanded,
                                        onDismissRequest = { expanded = false },
                                    ) {
                                        DropdownMenuItem(
                                            text = { Text("跟随默认服务商") },
                                            onClick = {
                                                expanded = false
                                                onAssignSlot(assignment.slot, null, null)
                                            },
                                        )
                                        model.providers.filter { it.isEnabled }.forEach { candidate ->
                                            DropdownMenuItem(
                                                text = { Text("${candidate.providerName} (${candidate.defaultModelId})") },
                                                onClick = {
                                                    expanded = false
                                                    onAssignSlot(assignment.slot, candidate.id, null)
                                                },
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AiProviderEditorRoute(
    providerId: String?,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: AiProviderSettingsViewModel = hiltViewModel(),
) {
    LaunchedEffect(providerId) {
        viewModel.loadEditor(providerId)
    }
    val state by viewModel.editorState.collectAsStateWithLifecycle()
    AiProviderEditorScreen(
        state = state,
        onNavigateBack = onNavigateBack,
        onUpdateState = viewModel::updateEditor,
        onSave = { viewModel.saveEditor { onNavigateBack() } },
        onTestConnection = viewModel::testEditorConnection,
        onFetchModels = viewModel::fetchEditorModels,
        modifier = modifier,
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AiProviderEditorScreen(
    state: AiProviderEditorState,
    onNavigateBack: () -> Unit,
    onUpdateState: ((AiProviderEditorState) -> AiProviderEditorState) -> Unit,
    onSave: () -> Unit,
    onTestConnection: () -> Unit,
    onFetchModels: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showApiKey by remember { mutableStateOf(false) }

    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = if (state.editingId == null) {
                    stringResource(UiR.string.ai_provider_editor_add_title)
                } else {
                    stringResource(UiR.string.ai_provider_editor_edit_title)
                },
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    ),
                ) {
                    Text(
                        text = stringResource(UiR.string.ai_providers_security_body),
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(12.dp),
                    )
                }
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                        ),
                    ) {
                        Text(
                            text = state.errorMessage,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            if (!state.statusMessage.isNullOrBlank()) {
                item {
                    Card(
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        ),
                    ) {
                        Text(
                            text = state.statusMessage,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AiCapability.entries.forEach { capability ->
                        FilterChip(
                            selected = state.capability == capability,
                            onClick = { onUpdateState { it.copy(capability = capability) } },
                            label = { Text(capability.name) },
                        )
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.providerName,
                    onValueChange = { v -> onUpdateState { it.copy(providerName = v) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.baseUrl,
                    onValueChange = { v -> onUpdateState { it.copy(baseUrl = v) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_url)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.apiKeyInput,
                    onValueChange = { v -> onUpdateState { it.copy(apiKeyInput = v, clearApiKey = false) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_key)) },
                    supportingText = if (state.hasExistingApiKey) {
                        { Text("已加密保存：${state.existingMaskedPreview ?: "****"}") }
                    } else null,
                    singleLine = true,
                    visualTransformation = if (showApiKey) VisualTransformation.None else PasswordVisualTransformation(),
                    trailingIcon = {
                        IconButton(onClick = { showApiKey = !showApiKey }) {
                            Icon(
                                imageVector = if (showApiKey) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility,
                                contentDescription = null,
                            )
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.defaultModelId,
                    onValueChange = { v -> onUpdateState { it.copy(defaultModelId = v) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_model)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            if (state.discoveredModels.isNotEmpty()) {
                item {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        state.discoveredModels.take(15).forEach { modelInfo ->
                            AssistChip(
                                onClick = { onUpdateState { it.copy(defaultModelId = modelInfo.id) } },
                                label = { Text(modelInfo.id) },
                            )
                        }
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = state.timeoutSecondsText,
                        onValueChange = { v -> onUpdateState { it.copy(timeoutSecondsText = v.filter(Char::isDigit)) } },
                        label = { Text(stringResource(UiR.string.ai_provider_field_timeout)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                    OutlinedTextField(
                        value = state.maxTokensText,
                        onValueChange = { v -> onUpdateState { it.copy(maxTokensText = v.filter(Char::isDigit)) } },
                        label = { Text(stringResource(UiR.string.ai_provider_field_max_tokens)) },
                        singleLine = true,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = state.temperatureText,
                    onValueChange = { v -> onUpdateState { it.copy(temperatureText = v) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_temperature)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                OutlinedTextField(
                    value = state.customParamsJson,
                    onValueChange = { v -> onUpdateState { it.copy(customParamsJson = v) } },
                    label = { Text(stringResource(UiR.string.ai_provider_field_custom_params)) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("支持 /models 模型列表拉取")
                    Switch(
                        checked = state.supportsModelListing,
                        onCheckedChange = { v -> onUpdateState { it.copy(supportsModelListing = v) } },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("启用此服务商")
                    Switch(
                        checked = state.isEnabled,
                        onCheckedChange = { v -> onUpdateState { it.copy(isEnabled = v) } },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("设为该类型默认服务商")
                    Switch(
                        checked = state.isDefault,
                        onCheckedChange = { v -> onUpdateState { it.copy(isDefault = v) } },
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedButton(
                        onClick = onFetchModels,
                        enabled = !state.isFetchingModels && state.supportsModelListing,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(UiR.string.ai_provider_action_fetch_models))
                    }
                    OutlinedButton(
                        onClick = onTestConnection,
                        enabled = !state.isTesting,
                        modifier = Modifier.weight(1f),
                    ) {
                        Text(stringResource(UiR.string.ai_provider_action_test_connection))
                    }
                }
            }

            item {
                Button(
                    onClick = onSave,
                    enabled = !state.isSaving,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(UiR.string.action_save))
                }
            }
        }
    }
}

@Composable
fun ContentSourcesRoute(
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ContentSourcesViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    ContentSourcesScreen(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onToggleEnabled = viewModel::toggleEnabled,
        modifier = modifier,
    )
}

@Composable
fun ContentSourcesScreen(
    uiState: UiState<List<ContentProviderConfig>>,
    onNavigateBack: () -> Unit,
    onToggleEnabled: (String, Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            EnglishFlowTopBar(
                title = stringResource(UiR.string.content_sources_title),
                onNavigateBack = onNavigateBack,
            )
        },
    ) { innerPadding ->
        when (uiState) {
            is UiState.Loading -> LoadingStateView(modifier = Modifier.padding(innerPadding))
            is UiState.Error -> ErrorStateView(message = uiState.message, modifier = Modifier.padding(innerPadding))
            is UiState.Empty -> EmptyStateView(
                icon = Icons.Outlined.Key,
                title = "暂无已同步内容源",
                description = "内容源元数据将在应用初始化后自动注册。",
                modifier = Modifier.padding(innerPadding),
            )
            is UiState.Success -> {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    items(uiState.data, key = { it.providerId }) { provider ->
                        OutlinedCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(text = provider.displayName, style = MaterialTheme.typography.titleMedium)
                                        Text(
                                            text = "${provider.providerType.name} • ${provider.licenseNote}",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Switch(
                                        checked = provider.isEnabled,
                                        onCheckedChange = { onToggleEnabled(provider.providerId, it) },
                                    )
                                }
                                Text(
                                    text = provider.accessPolicy,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = provider.statusNote,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
