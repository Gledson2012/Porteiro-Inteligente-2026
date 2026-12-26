package br.com.porteirointeligente.ui.visit

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialog
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogButton
import br.com.porteirointeligente.ui.theme.NeoBrutalDialogCancelButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val QUICK_MOTIVES = listOf("Entrega", "Visita familiar", "Prestador de serviço", "Aplicativo")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VisitRegistrationScreen(
    onNavigateBack: () -> Unit,
    viewModel: VisitRegistrationViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by viewModel.uiState.collectAsState()
    val focusManager = LocalFocusManager.current

    var nome by remember { mutableStateOf("") }
    var documento by remember { mutableStateOf("") }
    var apartamento by remember { mutableStateOf("") }
    var telefone by remember { mutableStateOf("") }
    var placa by remember { mutableStateOf("") }
    var motivo by remember { mutableStateOf("") }

    var nomeError by remember { mutableStateOf<String?>(null) }
    var apartamentoError by remember { mutableStateOf<String?>(null) }

    var showSuccessDialog by remember { mutableStateOf(false) }
    var successOwnerPhone by remember { mutableStateOf<String?>(null) }
    var successOwnerName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(uiState) {
        when (val state = uiState) {
            is VisitRegistrationUIState.Success -> {
                if (!state.ownerPhone.isNullOrBlank()) {
                    successOwnerPhone = state.ownerPhone
                    successOwnerName = state.ownerName
                    showSuccessDialog = true
                } else {
                    onNavigateBack()
                }
            }
            is VisitRegistrationUIState.Error -> {
                if (nome.isBlank()) nomeError = "Campo obrigatório"
                if (apartamento.isBlank()) apartamentoError = "Campo obrigatório"
            }
            else -> Unit
        }
    }

    if (showSuccessDialog) {
        NeoBrutalDialog(
            onDismissRequest = {
                showSuccessDialog = false
                onNavigateBack()
            },
            icon = {
                Icon(
                    imageVector = Icons.Outlined.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(36.dp)
                )
            },
            title = { Text("Entrada registrada") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "A visita de $nome para o Apto $apartamento foi salva.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                    successOwnerName?.let {
                        Text(
                            text = "Deseja avisar $it no WhatsApp agora?",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            confirmButton = {
                NeoBrutalDialogButton(
                    text = "Avisar no WhatsApp",
                    onClick = {
                        showSuccessDialog = false
                        val digits = (successOwnerPhone ?: "").filter { it.isDigit() }
                        val formattedPhone = if (digits.length <= 11) "55$digits" else digits
                        val hora = SimpleDateFormat("HH:mm", Locale("pt", "BR")).format(Date())
                        val msg = "Olá! Informamos que seu visitante $nome acabou de se apresentar na portaria (Apto $apartamento) às $hora."
                        val encodedMsg = URLEncoder.encode(msg, "UTF-8")
                        val whatsappUrl = "https://wa.me/$formattedPhone?text=$encodedMsg"
                        runCatching {
                            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(whatsappUrl)).apply {
                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            }
                            context.startActivity(intent)
                        }
                        onNavigateBack()
                    }
                )
            },
            dismissButton = {
                NeoBrutalDialogCancelButton(
                    text = "Concluir",
                    onClick = {
                        showSuccessDialog = false
                        onNavigateBack()
                    }
                )
            }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "Nova visita",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "IDENTIFICAÇÃO DE ENTRADA NA PORTARIA",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Voltar")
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
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = NeoBrutalTokens.borderColor
            )

            ConciergeCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Dados do visitante",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = nome,
                    onValueChange = {
                        nome = it
                        nomeError = null
                    },
                    label = { Text("Nome completo *") },
                    placeholder = { Text("Ex.: Carlos Silva") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    isError = nomeError != null,
                    supportingText = nomeError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Words,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = apartamento,
                    onValueChange = {
                        apartamento = it
                        apartamentoError = null
                    },
                    label = { Text("Apartamento / Unidade *") },
                    placeholder = { Text("Ex.: 102 Bloco B") },
                    leadingIcon = { Icon(Icons.Outlined.Home, contentDescription = null) },
                    isError = apartamentoError != null,
                    supportingText = apartamentoError?.let { { Text(it) } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = documento,
                    onValueChange = { documento = it },
                    label = { Text("Documento (RG / CPF)") },
                    placeholder = { Text("Opcional") },
                    leadingIcon = { Icon(Icons.Outlined.Badge, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    colors = fieldColors
                )
            }

            ConciergeCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Veículo e motivo",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = placa,
                    onValueChange = { input ->
                        val clean = input.filter { it.isLetterOrDigit() }.uppercase().take(7)
                        placa = if (clean.length > 3) {
                            "${clean.substring(0, 3)}-${clean.substring(3)}"
                        } else {
                            clean
                        }
                    },
                    label = { Text("Placa do veículo (Mercosul)") },
                    placeholder = { Text("ABC-1D23") },
                    leadingIcon = { Icon(Icons.Outlined.DirectionsCar, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(
                        capitalization = KeyboardCapitalization.Characters,
                        imeAction = ImeAction.Next
                    ),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = telefone,
                    onValueChange = { input ->
                        val clean = input.filter { it.isDigit() }
                        if (clean.length <= 11) {
                            telefone = when {
                                clean.length > 7 -> {
                                    val ddd = clean.take(2)
                                    val firstPart = clean.substring(2, clean.length - 4)
                                    val secondPart = clean.substring(clean.length - 4)
                                    "($ddd) $firstPart-$secondPart"
                                }
                                clean.length > 2 -> "(${clean.take(2)}) ${clean.substring(2)}"
                                else -> clean
                            }
                        }
                    },
                    label = { Text("Telefone / WhatsApp") },
                    placeholder = { Text("(11) 99999-8888") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone, imeAction = ImeAction.Next),
                    keyboardActions = KeyboardActions(onNext = { focusManager.moveFocus(FocusDirection.Down) }),
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    QUICK_MOTIVES.forEach { preset ->
                        val isSelected = motivo.equals(preset, ignoreCase = true)
                        FilterChip(
                            selected = isSelected,
                            onClick = { motivo = preset },
                            label = {
                                Text(
                                    text = preset.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Black
                                )
                            },
                            shape = MaterialTheme.shapes.small,
                            border = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = isSelected,
                                borderColor = NeoBrutalTokens.borderColor,
                                selectedBorderColor = BrutalInk,
                                borderWidth = NeoBrutalTokens.ThinBorderWidth,
                                selectedBorderWidth = NeoBrutalTokens.BorderWidth
                            ),
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = MaterialTheme.colorScheme.surface,
                                labelColor = MaterialTheme.colorScheme.onSurface,
                                selectedContainerColor = BrutalYellow,
                                selectedLabelColor = BrutalInk
                            )
                        )
                    }
                }

                Spacer(Modifier.height(8.dp))

                OutlinedTextField(
                    value = motivo,
                    onValueChange = { motivo = it },
                    label = { Text("Motivo da visita") },
                    placeholder = { Text("Entrega, visita, manutenção...") },
                    leadingIcon = { Icon(Icons.Outlined.Description, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    minLines = 2,
                    maxLines = 3,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    keyboardActions = KeyboardActions(onDone = { focusManager.clearFocus() }),
                    colors = fieldColors
                )
            }

            if (uiState is VisitRegistrationUIState.Error) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(NeoBrutalTokens.ThinBorderWidth, NeoBrutalTokens.borderColor)
                ) {
                    Text(
                        text = (uiState as VisitRegistrationUIState.Error).message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            NeoBrutalButton(
                onClick = {
                    focusManager.clearFocus()
                    viewModel.registrarVisita(nome, documento, apartamento, telefone, motivo, placa)
                },
                enabled = uiState !is VisitRegistrationUIState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (uiState is VisitRegistrationUIState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = BrutalInk,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(Icons.Outlined.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = "REGISTRAR ENTRADA",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}
