package br.com.porteirointeligente.ui.owner

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.hilt.navigation.compose.hiltViewModel
import br.com.porteirointeligente.BuildConfig
import br.com.porteirointeligente.domain.model.Owner
import br.com.porteirointeligente.ui.components.AppSignature
import br.com.porteirointeligente.ui.components.ConciergeAvatar
import br.com.porteirointeligente.ui.components.ConciergeCard
import br.com.porteirointeligente.ui.components.ConciergeEmptyState
import br.com.porteirointeligente.ui.components.ConciergeStatusPill
import br.com.porteirointeligente.ui.components.ShimmerProfileCard
import br.com.porteirointeligente.ui.theme.BrutalInk
import br.com.porteirointeligente.ui.theme.BrutalMintLight
import br.com.porteirointeligente.ui.theme.BrutalYellow
import br.com.porteirointeligente.ui.theme.NeoBrutalButton
import br.com.porteirointeligente.ui.theme.NeoBrutalTokens
import br.com.porteirointeligente.ui.theme.neoBrutalShadow
import java.io.File
import java.io.FileOutputStream

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QrCodeScreen(
    @Suppress("UNUSED_PARAMETER") onNavigateBack: () -> Unit,
    viewModel: OwnerDetailsViewModel = hiltViewModel()
) {
    val uiState by viewModel.uiState.collectAsState()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                text = "QR Code",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                            Text(
                                text = "ENVELOPE CRIPTOGRAFADO • WHATSAPP",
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
        when (val state = uiState) {
            is OwnerDetailsViewModel.OwnerDetailsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ShimmerProfileCard()
                }
            }
            is OwnerDetailsViewModel.OwnerDetailsUiState.Empty -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .padding(16.dp),
                    contentAlignment = Alignment.TopCenter
                ) {
                    ConciergeEmptyState(
                        icon = Icons.Outlined.QrCode2,
                        title = "Nenhum morador cadastrado",
                        description = "Cadastre um morador na tela Início para gerar automaticamente o QR Code criptografado."
                    )
                }
            }
            is OwnerDetailsViewModel.OwnerDetailsUiState.Success -> {
                val context = LocalContext.current
                var showZoomDialog by remember { mutableStateOf(false) }
                val isOffline = state.owner.isCurrentlyOffline()

                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(padding)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (state.allOwners.size > 1) {
                        QrOwnerSelector(
                            selectedOwner = state.owner,
                            owners = state.allOwners,
                            onSelect = viewModel::selecionarOwner
                        )
                    }

                    ConciergeCard(contentPadding = PaddingValues(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            ConciergeAvatar(
                                name = state.owner.nome,
                                photoUri = state.owner.photoUri,
                                size = 44.dp
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = state.owner.nome,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = buildString {
                                    if (state.owner.apartamento.isNotBlank()) append("Apto ${state.owner.apartamento}")
                                    if (state.owner.nomeCondominio.isNotBlank()) {
                                        if (isNotEmpty()) append(" • ")
                                        append(state.owner.nomeCondominio)
                                    }
                                }.ifBlank { "Morador" }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            ConciergeStatusPill(
                                label = if (isOffline) "Ausente" else "Ativo",
                                accentColor = if (isOffline) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary,
                                containerColor = if (isOffline) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.secondaryContainer
                            )
                        }

                        Spacer(Modifier.height(16.dp))
                        HorizontalDivider(
                            thickness = NeoBrutalTokens.ThinBorderWidth,
                            color = NeoBrutalTokens.borderColor
                        )
                        Spacer(Modifier.height(20.dp))

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            if (state.qrCode != null) {
                                Surface(
                                    modifier = Modifier
                                        .padding(end = 6.dp, bottom = 6.dp)
                                        .size(240.dp)
                                        .neoBrutalShadow(
                                            shadowColor = NeoBrutalTokens.shadowColor,
                                            offsetX = 6.dp,
                                            offsetY = 6.dp,
                                            cornerRadius = 10.dp
                                        )
                                        .clip(RoundedCornerShape(10.dp))
                                        .clickable { showZoomDialog = true },
                                    shape = RoundedCornerShape(10.dp),
                                    color = Color.White,
                                    border = BorderStroke(2.5.dp, BrutalInk)
                                ) {
                                    Box(
                                        modifier = Modifier.padding(14.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Image(
                                            bitmap = state.qrCode.asImageBitmap(),
                                            contentDescription = "QR Code do morador — toque para ampliar",
                                            modifier = Modifier.fillMaxSize(),
                                            contentScale = ContentScale.Fit
                                        )
                                    }
                                }

                                Spacer(Modifier.height(12.dp))

                                Row(
                                    modifier = Modifier
                                        .clip(MaterialTheme.shapes.small)
                                        .clickable { showZoomDialog = true }
                                        .padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ZoomIn,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp),
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = "TOQUE NO CÓDIGO PARA AMPLIAR",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Black,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }

                            Spacer(Modifier.height(10.dp))

                            Surface(
                                shape = MaterialTheme.shapes.small,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(NeoBrutalTokens.ThinBorderWidth, NeoBrutalTokens.borderColor)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Link,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = BuildConfig.PUBLIC_ORIGIN.removePrefix("https://") + "/scan",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        NeoBrutalButton(
                            onClick = {
                                state.qrCode?.let { bitmap ->
                                    shareQrCode(context, bitmap, state.owner)
                                }
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("ENVIAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                        }

                        NeoBrutalButton(
                            onClick = {
                                state.qrCode?.let { bitmap ->
                                    saveQrCodeToGallery(context, bitmap, state.owner)
                                }
                            },
                            containerColor = BrutalMintLight,
                            contentColor = BrutalInk,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("SALVAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                        }

                        NeoBrutalButton(
                            onClick = {
                                val clipboard = context.getSystemService(ClipboardManager::class.java)
                                clipboard?.setPrimaryClip(
                                    ClipData.newPlainText("Link do QR Code", state.owner.qrCodePayload)
                                )
                                Toast.makeText(context, "Link copiado", Toast.LENGTH_SHORT).show()
                            },
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            contentPadding = PaddingValues(horizontal = 8.dp)
                        ) {
                            Icon(Icons.Outlined.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("COPIAR", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Black, maxLines = 1)
                        }
                    }

                    ConciergeCard(contentPadding = PaddingValues(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .padding(end = 2.dp, bottom = 2.dp)
                                    .size(40.dp)
                                    .neoBrutalShadow(
                                        shadowColor = NeoBrutalTokens.shadowColor,
                                        offsetX = 2.dp,
                                        offsetY = 2.dp,
                                        cornerRadius = 6.dp
                                    )
                                    .clip(MaterialTheme.shapes.small)
                                    .background(BrutalYellow)
                                    .border(NeoBrutalTokens.ThinBorderWidth, BrutalInk, MaterialTheme.shapes.small),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Shield,
                                    contentDescription = null,
                                    tint = BrutalInk,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "PRIVACIDADE LGPD",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Seu telefone fica protegido em envelope criptográfico RSA-OAEP + AES-GCM, nunca exposto em texto puro.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    AppSignature()
                }

                if (showZoomDialog && state.qrCode != null) {
                    Dialog(onDismissRequest = { showZoomDialog = false }) {
                        Surface(
                            shape = MaterialTheme.shapes.large,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(NeoBrutalTokens.BorderWidth, NeoBrutalTokens.borderColor),
                            tonalElevation = 0.dp,
                            shadowElevation = 0.dp,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(end = 4.dp, bottom = 4.dp)
                                .neoBrutalShadow(
                                    shadowColor = NeoBrutalTokens.shadowColor,
                                    offsetX = 5.dp,
                                    offsetY = 5.dp,
                                    cornerRadius = 10.dp
                                )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = state.owner.nome,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "Apto ${state.owner.apartamento}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    IconButton(
                                        onClick = { showZoomDialog = false },
                                        modifier = Modifier
                                            .clip(MaterialTheme.shapes.small)
                                            .background(BrutalYellow)
                                            .border(NeoBrutalTokens.BorderWidth, BrutalInk, MaterialTheme.shapes.small)
                                    ) {
                                        Icon(Icons.Outlined.Close, contentDescription = "Fechar", tint = BrutalInk)
                                    }
                                }

                                Box(
                                    modifier = Modifier
                                        .size(260.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Color.White)
                                        .padding(14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Image(
                                        bitmap = state.qrCode.asImageBitmap(),
                                        contentDescription = "QR Code ampliado",
                                        modifier = Modifier.fillMaxSize(),
                                        contentScale = ContentScale.Fit
                                    )
                                }

                                Text(
                                    text = "Aponte a câmera do smartphone para escanear",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )

                                NeoBrutalButton(
                                    onClick = { showZoomDialog = false },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("Fechar", fontWeight = FontWeight.Black)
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
private fun QrOwnerSelector(
    selectedOwner: Owner,
    owners: List<Owner>,
    onSelect: (Long) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxWidth()) {
        ConciergeCard(
            onClick = { expanded = true },
            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Person,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Column {
                        Text(
                            text = "Exibindo QR Code de",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = selectedOwner.nome,
                            style = MaterialTheme.typography.titleSmall,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Icon(
                    imageVector = Icons.Outlined.KeyboardArrowDown,
                    contentDescription = "Trocar morador",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            owners.forEach { owner ->
                DropdownMenuItem(
                    text = {
                        Column {
                            Text(owner.nome, fontWeight = FontWeight.Medium)
                            Text(
                                text = "Apto ${owner.apartamento}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    },
                    leadingIcon = {
                        if (owner.id == selectedOwner.id) {
                            Icon(Icons.Outlined.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    onClick = {
                        onSelect(owner.id)
                        expanded = false
                    }
                )
            }
        }
    }
}

private fun shareQrCode(context: Context, bitmap: Bitmap, owner: Owner) {
    try {
        val cacheDir = File(context.cacheDir, "shared_images").apply { mkdirs() }
        val file = File(cacheDir, "qrcode_${owner.id}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(
                Intent.EXTRA_TEXT,
                "Porteiro Inteligente\nMorador: ${owner.nome}\nApto ${owner.apartamento}\n\nEscaneie o QR Code para contato direto no WhatsApp:\n${owner.qrCodePayload}"
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(shareIntent, "Compartilhar QR Code"))
    } catch (e: Exception) {
        Log.e("QRCODE_SHARE", "Erro ao compartilhar QR Code", e)
        Toast.makeText(context, "Não foi possível compartilhar o QR Code", Toast.LENGTH_SHORT).show()
    }
}

private fun sanitizeFileNamePart(value: String, fallback: String): String {
    return value
        .replace(Regex("[^A-Za-z0-9_-]+"), "_")
        .trim('_')
        .take(48)
        .ifBlank { fallback }
}

private fun saveQrCodeToGallery(context: Context, bitmap: Bitmap, owner: Owner) {
    try {
        val safeApt = sanitizeFileNamePart(owner.apartamento, "apto")
        val safeName = sanitizeFileNamePart(owner.nome, "morador")
        val fileName = "qrcode_${safeApt}_${safeName}.png"
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val contentValues = ContentValues().apply {
                put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
                put(MediaStore.MediaColumns.MIME_TYPE, "image/png")
                put(MediaStore.MediaColumns.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/PorteiroInteligente")
            }
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, contentValues)
            if (uri != null) {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                Toast.makeText(context, "QR Code salvo em Imagens/PorteiroInteligente", Toast.LENGTH_LONG).show()
                return
            }
        }
        val canWritePublic = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.WRITE_EXTERNAL_STORAGE
        ) == PackageManager.PERMISSION_GRANTED
        val picturesDir = if (canWritePublic) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        } else {
            context.getExternalFilesDir(Environment.DIRECTORY_PICTURES) ?: context.filesDir
        }
        val targetDir = File(picturesDir, "PorteiroInteligente").apply { mkdirs() }
        val file = File(targetDir, fileName)
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        MediaScannerConnection.scanFile(context, arrayOf(file.absolutePath), arrayOf("image/png"), null)
        val message = if (canWritePublic) {
            "QR Code salvo em Imagens/PorteiroInteligente"
        } else {
            "QR Code salvo em ${file.absolutePath}"
        }
        Toast.makeText(context, message, Toast.LENGTH_LONG).show()
    } catch (e: Exception) {
        Log.e("QRCODE_SAVE", "Erro ao salvar QR Code", e)
        Toast.makeText(context, "Não foi possível salvar o QR Code", Toast.LENGTH_SHORT).show()
    }
}
