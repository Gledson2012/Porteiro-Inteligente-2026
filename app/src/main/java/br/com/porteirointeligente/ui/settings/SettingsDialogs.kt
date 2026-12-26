package br.com.porteirointeligente.ui.settings

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.ui.theme.BrutalCoral
import br.com.porteirointeligente.ui.theme.NeoBrutalDialog
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogCancelButton
import br.com.porteirointeligente.ui.theme.NeoBrutalRadioButton
import br.com.porteirointeligente.util.AppTheme
import br.com.porteirointeligente.util.BackupManager
import java.util.Calendar

@Composable
internal fun ThemePickerDialog(
    currentTheme: AppTheme,
    onSelect: (AppTheme) -> Unit,
    onDismiss: () -> Unit
) {
    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aparência") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val options = listOf(
                    AppTheme.SYSTEM to "Seguir o sistema (Neobrutalismo)",
                    AppTheme.LIGHT to "Claro (Papel Neobrutal)",
                    AppTheme.DARK to "Escuro (Carvão Neobrutal)"
                )
                options.forEach { (theme, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(theme) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeoBrutalRadioButton(
                            selected = currentTheme == theme,
                            onClick = { onSelect(theme) }
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodyLarge,
                            modifier = Modifier.padding(start = 8.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(text = "Fechar", onClick = onDismiss)
        }
    )
}

@Composable
internal fun OwnerPickerDialog(
    owners: List<Owner>,
    selectedOwnerId: Long?,
    onSelect: (Long) -> Unit,
    onDismiss: () -> Unit
) {
    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Selecionar morador") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                owners.forEach { owner ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelect(owner.id) }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        NeoBrutalRadioButton(
                            selected = owner.id == selectedOwnerId,
                            onClick = { onSelect(owner.id) }
                        )
                        Column(modifier = Modifier.padding(start = 8.dp)) {
                            Text(owner.nome, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.Medium)
                            if (owner.apartamento.isNotBlank()) {
                                Text(
                                    text = "Apto ${owner.apartamento}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(text = "Fechar", onClick = onDismiss)
        }
    )
}

@Composable
internal fun OfflineMessageDialog(
    initialMessage: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var message by remember(initialMessage) { mutableStateOf(initialMessage) }

    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Mensagem de ausência") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Exibida ao entregador quando escanear seu QR Code enquanto estiver ausente.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = message,
                    onValueChange = { if (it.length <= 300) message = it },
                    label = { Text("Recado") },
                    placeholder = { Text("Deixe a encomenda na portaria ou com o zelador.") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(text = "Salvar", onClick = { onConfirm(message.trim()) })
        },
        dismissButton = {
            NeoBrutalDialogCancelButton(onClick = onDismiss)
        }
    )
}

@Composable
internal fun OfflineDurationDialog(
    onSelectDurationMillis: (Long?) -> Unit,
    onDismiss: () -> Unit
) {
    val untilTomorrowMillis = remember {
        val tomorrow = Calendar.getInstance().apply {
            add(Calendar.DAY_OF_YEAR, 1)
            set(Calendar.HOUR_OF_DAY, 8)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        (tomorrow.timeInMillis - System.currentTimeMillis()).coerceAtLeast(3_600_000L)
    }

    val options: List<Pair<String, Long?>> = listOf(
        "Por 1 hora" to 3_600_000L,
        "Por 4 horas" to 4 * 3_600_000L,
        "Até amanhã (08:00)" to untilTomorrowMillis,
        "Tempo indeterminado" to null
    )

    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Duração da ausência") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                options.forEach { (label, duration) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectDurationMillis(duration) }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(label, style = MaterialTheme.typography.bodyLarge)
                    }
                }
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(text = "Cancelar", onClick = onDismiss)
        }
    )
}

@Composable
internal fun BackupPassphraseDialog(
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    val valid = passphrase.length >= BackupManager.MIN_PASSPHRASE_LENGTH

    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Criptografar backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Escolha uma senha para proteger o arquivo .pib. Ela será solicitada na restauração e não fica salva no aparelho.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Senha do backup") },
                    supportingText = { Text("Mínimo de ${BackupManager.MIN_PASSPHRASE_LENGTH} caracteres") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(
                text = "Gerar backup",
                onClick = { onConfirm(passphrase) },
                enabled = valid
            )
        },
        dismissButton = {
            NeoBrutalDialogCancelButton(onClick = onDismiss)
        }
    )
}

@Composable
internal fun RestorePassphraseDialog(
    onConfirm: (String?) -> Unit,
    onDismiss: () -> Unit
) {
    var passphrase by remember { mutableStateOf("") }

    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Restaurar backup") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Informe a senha usada ao criar o backup .pib. Para arquivos antigos sem senha, deixe em branco.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Senha (opcional para legado)") },
                    visualTransformation = PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.medium
                )
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(
                text = "Escolher arquivo",
                onClick = { onConfirm(passphrase.ifBlank { null }) }
            )
        },
        dismissButton = {
            NeoBrutalDialogCancelButton(onClick = onDismiss)
        }
    )
}

@Composable
internal fun DestructiveConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(message, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            NeoBrutalDialogButton(
                text = confirmLabel,
                onClick = onConfirm,
                containerColor = BrutalCoral
            )
        },
        dismissButton = {
            NeoBrutalDialogCancelButton(onClick = onDismiss)
        }
    )
}

@Composable
internal fun AboutAppDialog(onDismiss: () -> Unit) {
    NeoBrutalDialog(
        onDismissRequest = onDismiss,
        title = { Text("Porteiro Inteligente") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Versão ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "Gestão de portaria local-first com banco cifrado no Android Keystore, QR Code híbrido RSA-OAEP + AES-GCM e backups portáteis criptografados.",
                    style = MaterialTheme.typography.bodyMedium
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Criado por Gledson Cristi Ribeiro dos Santos • Família Venâncio",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            NeoBrutalDialogButton(text = "Fechar", onClick = onDismiss)
        }
    )
}
