package br.com.porteirointeligente.ui.settings

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Logout
import androidx.compose.material.icons.automirrored.outlined.Message
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CloudDownload
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.ColorLens
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Fingerprint
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.NotificationsOff
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.ScreenLockPortrait
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.ui.components.AppSignature
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.components.ConciergeListRow
import br.com.porteirointeligente.ui.components.ConciergeSectionHeader
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.NeoBrutalToggle
import br.com.porteirointeligente.util.AppTheme
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    @Suppress("UNUSED_PARAMETER") onNavigateBack: () -> Unit,
    onLogout: () -> Unit = {},
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val themeState by viewModel.themeState.collectAsState()
    val dynamicColorState by viewModel.dynamicColorState.collectAsState()
    val flagSecureState by viewModel.flagSecureState.collectAsState()
    val biometricLoginState by viewModel.biometricLoginState.collectAsState()
    val backupState by viewModel.backupState.collectAsState()
    val restoreState by viewModel.restoreState.collectAsState()
    val ownerState by viewModel.owner.collectAsState()
    val allOwnersState by viewModel.allOwners.collectAsState()

    var showThemeDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showOwnerDialog by remember { mutableStateOf(false) }
    var showMessageDialog by remember { mutableStateOf(false) }
    var showDurationDialog by remember { mutableStateOf(false) }
    var showBackupPassphraseDialog by remember { mutableStateOf(false) }
    var showRestorePassphraseDialog by remember { mutableStateOf(false) }
    var showClearVisitsDialog by remember { mutableStateOf(false) }
    var showDeleteDataDialog by remember { mutableStateOf(false) }
    var showLogoutDialog by remember { mutableStateOf(false) }
    var pendingRestorePassphrase by remember { mutableStateOf<String?>(null) }

    val restoreFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        val passphrase = pendingRestorePassphrase
        pendingRestorePassphrase = null
        if (uri != null) {
            viewModel.restoreBackup(uri, passphrase)
        }
    }

    LaunchedEffect(backupState) {
        when (val state = backupState) {
            is SettingsViewModel.BackupState.Success -> {
                Toast.makeText(context, "Backup criptografado pronto para compartilhar", Toast.LENGTH_SHORT).show()
                viewModel.resetBackupState()
            }
            is SettingsViewModel.BackupState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetBackupState()
            }
            else -> Unit
        }
    }

    LaunchedEffect(restoreState) {
        when (val state = restoreState) {
            is SettingsViewModel.RestoreState.Success -> {
                Toast.makeText(context, "Backup restaurado com sucesso", Toast.LENGTH_SHORT).show()
                viewModel.resetRestoreState()
            }
            is SettingsViewModel.RestoreState.Error -> {
                Toast.makeText(context, state.message, Toast.LENGTH_LONG).show()
                viewModel.resetRestoreState()
            }
            else -> Unit
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Ajustes",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "PRIVACIDADE • MODO AUSENTE • BACKUP",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    )
                )
                HorizontalDivider(
                    thickness = NeoBrutalTokens.BorderWidth,
                    color = NeoBrutalTokens.borderColor
                )
            }
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // ── Aparência ──
            ConciergeSectionHeader(title = "Aparência")
            ConciergeCard(contentPadding = PaddingValues(0.dp)) {
                ConciergeListRow(
                    title = "Tema",
                    subtitle = when (themeState) {
                        AppTheme.SYSTEM -> "Seguir o sistema (Neobrutalismo)"
                        AppTheme.LIGHT -> "Claro (Papel Neobrutal)"
                        AppTheme.DARK -> "Escuro (Carvão Neobrutal)"
                    },
                    leadingIcon = Icons.Outlined.DarkMode,
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { showThemeDialog = true }
                )
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = MaterialTheme.colorScheme.outlineVariant
                    )
                    ConciergeListRow(
                        title = "Cores dinâmicas",
                        subtitle = "Adaptar paleta ao papel de parede (Material You)",
                        leadingIcon = Icons.Outlined.ColorLens,
                        trailing = {
                            NeoBrutalToggle(
                                checked = dynamicColorState,
                                onCheckedChange = viewModel::setDynamicColor
                            )
                        }
                    )
                }
            }

            // ── Segurança ──
            ConciergeSectionHeader(title = "Segurança e privacidade")
            ConciergeCard(contentPadding = PaddingValues(0.dp)) {
                ConciergeListRow(
                    title = "Acesso por biometria",
                    subtitle = "Usar digital ou reconhecimento facial no login",
                    leadingIcon = Icons.Outlined.Fingerprint,
                    leadingTint = MaterialTheme.colorScheme.secondary,
                    leadingContainer = MaterialTheme.colorScheme.secondaryContainer,
                    trailing = {
                        NeoBrutalToggle(
                            checked = biometricLoginState,
                            onCheckedChange = viewModel::setBiometricLogin
                        )
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Bloquear capturas de tela",
                    subtitle = "Impede prints e gravações de tela (FLAG_SECURE)",
                    leadingIcon = Icons.Outlined.ScreenLockPortrait,
                    leadingTint = MaterialTheme.colorScheme.secondary,
                    leadingContainer = MaterialTheme.colorScheme.secondaryContainer,
                    trailing = {
                        NeoBrutalToggle(
                            checked = flagSecureState,
                            onCheckedChange = viewModel::setFlagSecure
                        )
                    }
                )
            }

            // ── Modo Ausente ──
            ownerState?.let { currentOwner ->
                val isOffline = currentOwner.isCurrentlyOffline()
                ConciergeSectionHeader(title = "Modo ausente")
                ConciergeCard(contentPadding = PaddingValues(0.dp)) {
                    if (allOwnersState.size > 1) {
                        ConciergeListRow(
                            title = "Morador configurado",
                            subtitle = "${currentOwner.nome} • Apto ${currentOwner.apartamento}",
                            leadingIcon = Icons.Outlined.Person,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = { showOwnerDialog = true }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                    }

                    ConciergeListRow(
                        title = "Ativar modo ausente",
                        subtitle = if (isOffline) "Entregadores verão seu recado ao ler o QR"
                        else "Leituras do QR abrem seu WhatsApp normalmente",
                        leadingIcon = Icons.Outlined.NotificationsOff,
                        leadingTint = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        leadingContainer = if (isOffline) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.primaryContainer,
                        trailing = {
                            NeoBrutalToggle(
                                checked = isOffline,
                                onCheckedChange = { enabled ->
                                    viewModel.updateOfflineStatus(
                                        isOffline = enabled,
                                        message = currentOwner.offlineMessage.ifBlank {
                                            "Não posso atender no momento. Por favor, deixe a encomenda na portaria."
                                        },
                                        durationMillis = if (enabled) 4 * 3_600_000L else null
                                    )
                                }
                            )
                        }
                    )

                    if (isOffline) {
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        ConciergeListRow(
                            title = "Mensagem de ausência",
                            subtitle = currentOwner.offlineMessage.ifBlank { "Toque para personalizar o recado" },
                            leadingIcon = Icons.AutoMirrored.Outlined.Message,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = { showMessageDialog = true }
                        )
                        HorizontalDivider(
                            modifier = Modifier.padding(horizontal = 16.dp),
                            color = MaterialTheme.colorScheme.outlineVariant
                        )
                        val untilLabel = currentOwner.offlineUntil?.let { ts ->
                            "Ativo até ${SimpleDateFormat("dd/MM 'às' HH:mm", Locale("pt", "BR")).format(Date(ts))}"
                        } ?: "Tempo indeterminado"
                        ConciergeListRow(
                            title = "Duração",
                            subtitle = untilLabel,
                            leadingIcon = Icons.Outlined.Schedule,
                            trailing = {
                                Icon(
                                    imageVector = Icons.Outlined.ChevronRight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            onClick = { showDurationDialog = true }
                        )
                    }
                }
            }

            // ── Backup e Dados ──
            ConciergeSectionHeader(title = "Backup e dados")
            ConciergeCard(contentPadding = PaddingValues(0.dp)) {
                ConciergeListRow(
                    title = "Exportar backup cifrado (.pib)",
                    subtitle = "Salva moradores e visitas protegidos por senha",
                    leadingIcon = Icons.Outlined.CloudUpload,
                    trailing = {
                        if (backupState is SettingsViewModel.BackupState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        if (backupState !is SettingsViewModel.BackupState.Loading) {
                            showBackupPassphraseDialog = true
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Restaurar backup",
                    subtitle = "Importa arquivo .pib para este aparelho",
                    leadingIcon = Icons.Outlined.CloudDownload,
                    trailing = {
                        if (restoreState is SettingsViewModel.RestoreState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(
                                imageVector = Icons.Outlined.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    onClick = {
                        if (restoreState !is SettingsViewModel.RestoreState.Loading) {
                            showRestorePassphraseDialog = true
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Limpar histórico de visitas",
                    subtitle = "Remove todos os registros de entrada e saída",
                    leadingIcon = Icons.Outlined.DeleteSweep,
                    leadingTint = MaterialTheme.colorScheme.error,
                    leadingContainer = MaterialTheme.colorScheme.errorContainer,
                    onClick = { showClearVisitsDialog = true }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Excluir todos os dados",
                    subtitle = "Apaga conta, moradores, visitas, fotos e cache",
                    leadingIcon = Icons.Outlined.DeleteForever,
                    leadingTint = MaterialTheme.colorScheme.error,
                    leadingContainer = MaterialTheme.colorScheme.errorContainer,
                    onClick = { showDeleteDataDialog = true }
                )
            }

            // ── Conta e Sobre ──
            ConciergeSectionHeader(title = "Aplicativo e conta")
            ConciergeCard(contentPadding = PaddingValues(0.dp)) {
                ConciergeListRow(
                    title = "Sobre o Porteiro Inteligente",
                    subtitle = "Versão ${BuildConfig.VERSION_NAME} • LGPD & dados locais",
                    leadingIcon = Icons.Outlined.Info,
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = { showAboutDialog = true }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Site",
                    subtitle = BuildConfig.PUBLIC_ORIGIN.removePrefix("https://").removeSuffix("/"),
                    leadingIcon = Icons.Outlined.Link,
                    leadingTint = MaterialTheme.colorScheme.secondary,
                    leadingContainer = MaterialTheme.colorScheme.secondaryContainer,
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = {
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(BuildConfig.PUBLIC_ORIGIN))
                            context.startActivity(intent)
                        }.onFailure {
                            Toast.makeText(context, "Não foi possível abrir o navegador", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Compartilhar App",
                    subtitle = "Enviar link de download para amigos",
                    leadingIcon = Icons.Outlined.Share,
                    trailing = {
                        Icon(
                            imageVector = Icons.Outlined.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    onClick = {
                        runCatching {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "Porteiro Inteligente")
                                putExtra(
                                    Intent.EXTRA_TEXT,
                                    "Baixe o Porteiro Inteligente — app para gestão de portaria em condomínios: ${BuildConfig.PUBLIC_ORIGIN}"
                                )
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Compartilhar App"))
                        }.onFailure {
                            Toast.makeText(context, "Não foi possível compartilhar o aplicativo", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 16.dp),
                    color = MaterialTheme.colorScheme.outlineVariant
                )
                ConciergeListRow(
                    title = "Sair da conta",
                    subtitle = "Encerra a sessão ativa neste aparelho",
                    leadingIcon = Icons.AutoMirrored.Outlined.Logout,
                    leadingTint = MaterialTheme.colorScheme.error,
                    leadingContainer = MaterialTheme.colorScheme.errorContainer,
                    onClick = { showLogoutDialog = true }
                )
            }

            AppSignature()
            Spacer(Modifier.height(8.dp))
        }
    }

    if (showThemeDialog) {
        ThemePickerDialog(
            currentTheme = themeState,
            onSelect = {
                viewModel.setTheme(it)
                showThemeDialog = false
            },
            onDismiss = { showThemeDialog = false }
        )
    }

    if (showOwnerDialog) {
        OwnerPickerDialog(
            owners = allOwnersState,
            selectedOwnerId = ownerState?.id,
            onSelect = {
                viewModel.selecionarOwnerParaConfig(it)
                showOwnerDialog = false
            },
            onDismiss = { showOwnerDialog = false }
        )
    }

    if (showMessageDialog && ownerState != null) {
        val currentOwner = ownerState!!
        OfflineMessageDialog(
            initialMessage = currentOwner.offlineMessage,
            onConfirm = { newMessage ->
                val remaining = currentOwner.offlineUntil?.let { (it - System.currentTimeMillis()).coerceAtLeast(60_000L) }
                viewModel.updateOfflineStatus(
                    isOffline = true,
                    message = newMessage,
                    durationMillis = remaining
                )
                showMessageDialog = false
            },
            onDismiss = { showMessageDialog = false }
        )
    }

    if (showDurationDialog && ownerState != null) {
        val currentOwner = ownerState!!
        OfflineDurationDialog(
            onSelectDurationMillis = { duration ->
                viewModel.updateOfflineStatus(
                    isOffline = true,
                    message = currentOwner.offlineMessage,
                    durationMillis = duration
                )
                showDurationDialog = false
            },
            onDismiss = { showDurationDialog = false }
        )
    }

    if (showBackupPassphraseDialog) {
        BackupPassphraseDialog(
            onConfirm = { passphrase ->
                showBackupPassphraseDialog = false
                viewModel.performBackup(passphrase)
            },
            onDismiss = { showBackupPassphraseDialog = false }
        )
    }

    if (showRestorePassphraseDialog) {
        RestorePassphraseDialog(
            onConfirm = { passphrase ->
                pendingRestorePassphrase = passphrase
                showRestorePassphraseDialog = false
                restoreFileLauncher.launch(arrayOf("*/*"))
            },
            onDismiss = { showRestorePassphraseDialog = false }
        )
    }

    if (showClearVisitsDialog) {
        DestructiveConfirmDialog(
            title = "Limpar histórico de visitas",
            message = "Todos os registros de visitas serão apagados deste aparelho. Os cadastros de moradores permanecem salvos.",
            confirmLabel = "Limpar histórico",
            onConfirm = {
                showClearVisitsDialog = false
                viewModel.clearVisitsHistory()
                Toast.makeText(context, "Histórico limpo", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showClearVisitsDialog = false }
        )
    }

    if (showDeleteDataDialog) {
        DestructiveConfirmDialog(
            title = "Excluir todos os dados",
            message = "Esta ação apaga permanentemente sua conta local, todos os moradores, visitas, fotos de perfil, backups em cache e preferências.",
            confirmLabel = "Excluir tudo",
            onConfirm = {
                showDeleteDataDialog = false
                viewModel.deleteAllData()
            },
            onDismiss = { showDeleteDataDialog = false }
        )
    }

    if (showLogoutDialog) {
        DestructiveConfirmDialog(
            title = "Sair da conta",
            message = "Deseja encerrar a sessão atual? Seus dados locais continuarão salvos no dispositivo.",
            confirmLabel = "Sair",
            onConfirm = {
                showLogoutDialog = false
                onLogout()
            },
            onDismiss = { showLogoutDialog = false }
        )
    }

    if (showAboutDialog) {
        AboutAppDialog(onDismiss = { showAboutDialog = false })
    }
}
