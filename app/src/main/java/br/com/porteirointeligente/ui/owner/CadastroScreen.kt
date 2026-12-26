package br.com.porteirointeligente.ui.owner

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Apartment
import androidx.compose.material.icons.outlined.CameraAlt
import androidx.compose.material.icons.outlined.DoorFront
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.MyLocation
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Phone
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import br.com.porteirointeligente.ui.components.AppSignature
import br.com.porteirointeligente.ui.components.ConciergeAvatar
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.util.PhotoSaver
import br.com.porteirointeligente.util.ViaCepClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CadastroScreen(
    onNavigateBack: () -> Unit,
    onCadastroConcluido: (Long) -> Unit = {},
    ownerId: Long = 0L,
    viewModel: OwnerRegistrationViewModel
) {
    val isEditing = ownerId > 0L
    val uiState by viewModel.uiState.collectAsState()
    val coroutineScope = rememberCoroutineScope()
    val context = LocalContext.current

    var nome by remember { mutableStateOf("") }
    var endereco by remember { mutableStateOf("") }
    var cep by remember { mutableStateOf("") }
    var telefone by remember { mutableStateOf("") }
    var nomeCondominio by remember { mutableStateOf("") }
    var apartamento by remember { mutableStateOf("") }
    var photoUri by remember { mutableStateOf<String?>(null) }

    var nomeError by remember { mutableStateOf(false) }
    var enderecoError by remember { mutableStateOf(false) }
    var telefoneError by remember { mutableStateOf(false) }
    var isCepLoading by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        uri?.let { selectedUri ->
            val previousPhotoUri = photoUri
            coroutineScope.launch {
                val internalPhoto = withContext(Dispatchers.IO) {
                    PhotoSaver.savePhotoToInternalStorage(context, selectedUri)
                }
                if (internalPhoto != null) {
                    photoUri = internalPhoto
                    if (previousPhotoUri != null && previousPhotoUri != internalPhoto) {
                        withContext(Dispatchers.IO) {
                            PhotoSaver.deletePhoto(context, previousPhotoUri)
                        }
                    }
                }
            }
        }
    }

    LaunchedEffect(ownerId) {
        if (ownerId > 0L) {
            viewModel.loadOwner(ownerId)?.let { owner ->
                nome = owner.nome
                endereco = owner.endereco
                cep = owner.cep
                telefone = owner.telefone
                nomeCondominio = owner.nomeCondominio
                apartamento = owner.apartamento
                photoUri = owner.photoUri
            }
        }
    }

    LaunchedEffect(cep) {
        val cleanCep = cep.filter { it.isDigit() }
        if (cleanCep.length == 8 && endereco.isBlank()) {
            isCepLoading = true
            delay(450)
            runCatching {
                val result = ViaCepClient.consultar(cleanCep)
                if (!result.erro && result.enderecoCompleto.isNotBlank()) {
                    endereco = result.enderecoCompleto
                }
            }
            isCepLoading = false
        }
    }

    LaunchedEffect(uiState) {
        if (uiState is OwnerRegistrationUIState.Success) {
            onCadastroConcluido((uiState as OwnerRegistrationUIState.Success).owner.id)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = MaterialTheme.colorScheme.primary,
        unfocusedBorderColor = NeoBrutalTokens.borderColor
    )

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = if (isEditing) "Editar morador" else "Novo morador",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black
                            )
                            Text(
                                text = "QR CODE CRIPTOGRAFADO • WHATSAPP",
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
            ConciergeCard(contentPadding = PaddingValues(18.dp)) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(92.dp)
                            .clickable { photoPickerLauncher.launch("image/*") },
                        contentAlignment = Alignment.Center
                    ) {
                        ConciergeAvatar(
                            name = nome.ifBlank { "Morador" },
                            photoUri = photoUri,
                            size = 88.dp
                        )
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(BrutalYellow)
                                .border(1.5.dp, BrutalInk, RoundedCornerShape(6.dp))
                                .align(Alignment.BottomEnd),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.CameraAlt,
                                contentDescription = "Selecionar foto",
                                tint = BrutalInk,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = if (photoUri == null) "Adicionar foto (cifrada localmente)" else "Toque para alterar a foto",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            ConciergeCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Identificação e contato",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = nome,
                    onValueChange = {
                        nome = it
                        nomeError = false
                    },
                    label = { Text("Nome completo *") },
                    placeholder = { Text("Ex.: João Silva") },
                    leadingIcon = { Icon(Icons.Outlined.Person, contentDescription = null) },
                    isError = nomeError,
                    supportingText = if (nomeError) { { Text("Campo obrigatório") } } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = telefone,
                    onValueChange = { input ->
                        val clean = input.filter { it.isDigit() }
                        if (clean.length <= 11) {
                            telefone = when {
                                clean.length > 7 -> "(${clean.take(2)}) ${clean.substring(2, clean.length - 4)}-${clean.substring(clean.length - 4)}"
                                clean.length > 2 -> "(${clean.take(2)}) ${clean.substring(2)}"
                                else -> clean
                            }
                            telefoneError = false
                        }
                    },
                    label = { Text("Celular / WhatsApp *") },
                    placeholder = { Text("(11) 99999-9999") },
                    leadingIcon = { Icon(Icons.Outlined.Phone, contentDescription = null) },
                    isError = telefoneError,
                    supportingText = if (telefoneError) { { Text("Telefone inválido (mín. 10 dígitos)") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )
            }

            ConciergeCard(contentPadding = PaddingValues(16.dp)) {
                Text(
                    text = "Unidade e endereço",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = nomeCondominio,
                    onValueChange = { nomeCondominio = it },
                    label = { Text("Condomínio / Residencial") },
                    placeholder = { Text("Opcional") },
                    leadingIcon = { Icon(Icons.Outlined.Apartment, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = apartamento,
                    onValueChange = { apartamento = it },
                    label = { Text("Apartamento / Unidade") },
                    placeholder = { Text("Ex.: 101, Bloco A") },
                    leadingIcon = { Icon(Icons.Outlined.DoorFront, contentDescription = null) },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = cep,
                    onValueChange = { input ->
                        val clean = input.filter { it.isDigit() }
                        if (clean.length <= 8) {
                            cep = if (clean.length > 5) "${clean.take(5)}-${clean.substring(5)}" else clean
                        }
                    },
                    label = { Text("CEP") },
                    placeholder = { Text("00000-000") },
                    leadingIcon = {
                        if (isCepLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.MyLocation, contentDescription = null)
                        }
                    },
                    trailingIcon = {
                        val cleanCep = cep.filter { it.isDigit() }
                        if (cleanCep.length == 8 && !isCepLoading) {
                            IconButton(
                                onClick = {
                                    isCepLoading = true
                                    coroutineScope.launch {
                                        runCatching {
                                            val result = ViaCepClient.consultar(cleanCep)
                                            if (!result.erro && result.enderecoCompleto.isNotBlank()) {
                                                endereco = result.enderecoCompleto
                                            }
                                        }
                                        isCepLoading = false
                                    }
                                }
                            ) {
                                Icon(Icons.Outlined.Search, contentDescription = "Consultar CEP")
                            }
                        }
                    },
                    supportingText = if (isCepLoading) { { Text("Consultando ViaCEP...") } } else null,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )

                Spacer(Modifier.height(12.dp))

                OutlinedTextField(
                    value = endereco,
                    onValueChange = {
                        endereco = it
                        enderecoError = false
                    },
                    label = { Text("Endereço completo *") },
                    placeholder = { Text("Rua, número, bairro, cidade - UF") },
                    leadingIcon = { Icon(Icons.Outlined.LocationOn, contentDescription = null) },
                    isError = enderecoError,
                    supportingText = if (enderecoError) { { Text("Campo obrigatório") } } else null,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    shape = MaterialTheme.shapes.medium,
                    colors = fieldColors
                )
            }

            if (uiState is OwnerRegistrationUIState.Error) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MaterialTheme.shapes.small,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(NeoBrutalTokens.ThinBorderWidth, NeoBrutalTokens.borderColor)
                ) {
                    Text(
                        text = (uiState as OwnerRegistrationUIState.Error).message,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            NeoBrutalButton(
                onClick = {
                    val isNomeInvalid = nome.isBlank()
                    val isEnderecoInvalid = endereco.isBlank()
                    val isTelefoneInvalid = telefone.filter { it.isDigit() }.length < 10
                    nomeError = isNomeInvalid
                    enderecoError = isEnderecoInvalid
                    telefoneError = isTelefoneInvalid

                    if (!isNomeInvalid && !isEnderecoInvalid && !isTelefoneInvalid) {
                        viewModel.registerOwner(
                            id = ownerId,
                            nome = nome,
                            nomeCondominio = nomeCondominio,
                            endereco = endereco,
                            cep = cep,
                            apartamento = apartamento,
                            telefone = telefone,
                            photoUri = photoUri
                        )
                    }
                },
                enabled = uiState !is OwnerRegistrationUIState.Loading,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (uiState is OwnerRegistrationUIState.Loading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = BrutalInk,
                        strokeWidth = 2.5.dp
                    )
                } else {
                    Icon(Icons.Outlined.QrCode2, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = if (isEditing) "SALVAR E ATUALIZAR QR" else "SALVAR E GERAR QR",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Black
                    )
                }
            }

            AppSignature()
        }
    }
}
