package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.VaultCryptoManager
import com.example.data.VaultItemEntity
import com.example.data.VaultLockType
import com.example.ui.components.formatBytes
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.LocalCustomizationConfig
import kotlin.math.hypot

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VaultScreen(
    hasVaultLock: Boolean,
    vaultLockType: VaultLockType,
    vaultUnlocked: Boolean,
    vaultItems: List<VaultItemEntity>,
    isBusy: Boolean,
    onSetupLock: (VaultLockType, String, (Boolean) -> Unit) -> Unit,
    onUnlock: (String, (Boolean) -> Unit) -> Unit,
    onLock: () -> Unit,
    onPlayItem: (VaultItemEntity) -> Unit,
    onRestoreItem: (VaultItemEntity) -> Unit,
    onDeleteItem: (VaultItemEntity) -> Unit,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    var confirmDelete by remember { mutableStateOf<VaultItemEntity?>(null) }
    val customConfig = LocalCustomizationConfig.current

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        containerColor = customConfig.solidBackground,
        modifier = Modifier
            .fillMaxSize()
            .background(customConfig.solidBackground)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {}
            ),
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = customConfig.solidSurfaceLow
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier.testTag("vault_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.vault_title),
                            style = MaterialTheme.typography.titleLarge
                        )
                        Text(
                            text = when {
                                !hasVaultLock -> "AES-256 encrypted • Set up lock"
                                !vaultUnlocked -> "Locked • ${vaultLockType.label}"
                                else -> "Unlocked • ${vaultItems.size} hidden file${if (vaultItems.size == 1) "" else "s"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                actions = {
                    if (vaultUnlocked) {
                        IconButton(
                            onClick = onLock,
                            modifier = Modifier.testTag("vault_lock_now_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = stringResource(R.string.vault_lock_now),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when {
                !hasVaultLock -> {
                    VaultSetupContent(
                        onSetupLock = onSetupLock,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                !vaultUnlocked -> {
                    VaultUnlockContent(
                        lockType = vaultLockType,
                        onUnlock = onUnlock,
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
                else -> {
                    VaultUnlockedContent(
                        items = vaultItems,
                        isBusy = isBusy,
                        onPlay = onPlayItem,
                        onRestore = onRestoreItem,
                        onDeleteRequest = { confirmDelete = it },
                        modifier = Modifier.align(Alignment.TopCenter)
                    )
                }
            }
        }
    }

    confirmDelete?.let { target ->
        AlertDialog(
            onDismissRequest = { confirmDelete = null },
            title = { Text("Permanently delete?") },
            text = { Text("\"${target.fileName}\" will be wiped from SortHide Vault immediately and cannot be recovered.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = null
                        onDeleteItem(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("confirm_delete_vault_item_button")
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VaultSetupContent(
    onSetupLock: (VaultLockType, String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedType by remember { mutableStateOf(VaultLockType.PIN) }
    var firstSecret by remember { mutableStateOf<String?>(null) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val customConfig = LocalCustomizationConfig.current

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Surface(
            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f),
            shape = CircleShape,
            modifier = Modifier
                .size(64.dp)
                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), CircleShape)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Filled.Shield,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(34.dp)
                )
            }
        }
        Text(
            text = if (firstSecret == null) "Create your SortHide lock" else "Confirm your lock",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )

        Surface(
            color = customConfig.solidSurface,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmberWarning.copy(alpha = 0.72f), RoundedCornerShape(14.dp))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Filled.WarningAmber,
                    contentDescription = null,
                    tint = AmberWarning,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = "No Forgot Password recovery exists. If you forget your ${selectedType.label}, encrypted files cannot be recovered — only Clear All Vault Data in Settings resets the Vault.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        if (firstSecret == null) {
            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedType == VaultLockType.PIN,
                    onClick = {
                        selectedType = VaultLockType.PIN
                        errorMsg = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(0, 2),
                    colors = SegmentedButtonDefaults.colors(
                        inactiveContainerColor = customConfig.solidSurface,
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
                    ),
                    modifier = Modifier.testTag("vault_setup_type_pin")
                ) {
                    Text("PIN (4–6 digits)")
                }
                SegmentedButton(
                    selected = selectedType == VaultLockType.PATTERN,
                    onClick = {
                        selectedType = VaultLockType.PATTERN
                        errorMsg = null
                    },
                    shape = SegmentedButtonDefaults.itemShape(1, 2),
                    colors = SegmentedButtonDefaults.colors(
                        inactiveContainerColor = customConfig.solidSurface,
                        activeContainerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 1f)
                    ),
                    modifier = Modifier.testTag("vault_setup_type_pattern")
                ) {
                    Text("3×3 Pattern")
                }
            }
        }

        errorMsg?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        if (selectedType == VaultLockType.PIN) {
            PinPadInput(
                maxLength = 6,
                minLength = 4,
                submitLabel = if (firstSecret == null) "Next" else "Set PIN",
                onSubmit = { pin ->
                    if (firstSecret == null) {
                        firstSecret = pin
                        errorMsg = null
                    } else if (firstSecret != pin) {
                        errorMsg = "PINs did not match. Try again."
                        firstSecret = null
                    } else {
                        onSetupLock(VaultLockType.PIN, pin) { ok ->
                            if (!ok) errorMsg = "Could not save PIN. Try a 4–6 digit code."
                        }
                    }
                }
            )
        } else {
            Text(
                text = if (firstSecret == null) "Connect at least 4 dots" else "Draw the same pattern again",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            PatternLockGrid(
                onPatternComplete = { nodes ->
                    if (nodes.size < 4) {
                        errorMsg = "Connect at least 4 dots."
                        return@PatternLockGrid
                    }
                    val secret = VaultCryptoManager.formatPatternSecret(nodes)
                    if (firstSecret == null) {
                        firstSecret = secret
                        errorMsg = null
                    } else if (firstSecret != secret) {
                        errorMsg = "Patterns did not match. Draw again."
                        firstSecret = null
                    } else {
                        onSetupLock(VaultLockType.PATTERN, secret) { ok ->
                            if (!ok) errorMsg = "Could not save pattern."
                        }
                    }
                }
            )
        }

        if (firstSecret != null) {
            TextButton(
                onClick = {
                    firstSecret = null
                    errorMsg = null
                },
                modifier = Modifier.height(48.dp)
            ) {
                Text("Start Over")
            }
        }
    }
}

@Composable
private fun VaultUnlockContent(
    lockType: VaultLockType,
    onUnlock: (String, (Boolean) -> Unit) -> Unit,
    modifier: Modifier = Modifier
) {
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp)
            .verticalScroll(rememberScrollState())
            .padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.LockOpen,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(44.dp)
        )
        Text(
            text = "Unlock SortHide Vault",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Enter your ${lockType.label}. There is no Forgot Password recovery — reset only via Clear All in Settings.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        errorMsg?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.error,
                textAlign = TextAlign.Center
            )
        }

        if (lockType == VaultLockType.PATTERN) {
            PatternLockGrid(
                onPatternComplete = { nodes ->
                    val secret = VaultCryptoManager.formatPatternSecret(nodes)
                    onUnlock(secret) { ok ->
                        errorMsg = if (ok) null else "Incorrect pattern. Try again."
                    }
                }
            )
        } else {
            PinPadInput(
                maxLength = 6,
                minLength = 4,
                submitLabel = "Unlock",
                onSubmit = { pin ->
                    onUnlock(pin) { ok ->
                        errorMsg = if (ok) null else "Incorrect PIN. Try again."
                    }
                }
            )
        }
    }
}

@Composable
private fun VaultUnlockedContent(
    items: List<VaultItemEntity>,
    isBusy: Boolean,
    onPlay: (VaultItemEntity) -> Unit,
    onRestore: (VaultItemEntity) -> Unit,
    onDeleteRequest: (VaultItemEntity) -> Unit,
    modifier: Modifier = Modifier
) {
    if (items.isEmpty() && !isBusy) {
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Shield,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(12.dp))
            Text(
                text = "Vault is empty",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Hide episodes or folders from the Library tab to encrypt them with AES-256-GCM.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
        return
    }

    val customConfig = LocalCustomizationConfig.current
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 760.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (isBusy) {
            item(key = "vault_busy") {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(
                            text = "Encrypting or decrypting vault file…",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        items(items, key = { it.id }) { item ->
            Surface(
                color = customConfig.solidSurface,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.outlineVariant,
                        MaterialTheme.shapes.medium
                    )
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = item.seriesName,
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatBytes(item.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    Text(
                        text = item.fileName,
                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        modifier = Modifier
                            .fillMaxWidth()
                            .basicMarquee()
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPlay(item) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vault_play_${item.id}")
                        ) {
                            Icon(Icons.Filled.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play")
                        }
                        OutlinedButton(
                            onClick = { onRestore(item) },
                            enabled = !isBusy,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("vault_restore_${item.id}")
                        ) {
                            Icon(Icons.Filled.Restore, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Unhide")
                        }
                        IconButton(
                            onClick = { onDeleteRequest(item) },
                            enabled = !isBusy,
                            modifier = Modifier.testTag("vault_delete_${item.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DeleteForever,
                                contentDescription = "Delete from Vault",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PinPadInput(
    maxLength: Int,
    minLength: Int,
    submitLabel: String,
    onSubmit: (String) -> Unit
) {
    var digits by remember { mutableStateOf("") }
    val customConfig = LocalCustomizationConfig.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Surface(
            color = customConfig.solidSurface,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(16.dp))
                .padding(horizontal = 24.dp, vertical = 14.dp)
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(maxLength) { idx ->
                    val filled = idx < digits.length
                    Surface(
                        color = if (filled) MaterialTheme.colorScheme.primary else customConfig.solidSurfaceHigh,
                        shape = CircleShape,
                        modifier = Modifier
                            .size(16.dp)
                            .border(
                                1.5.dp,
                                if (filled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                    ) {}
                }
            }
        }

        val rows = listOf(
            listOf("1", "2", "3"),
            listOf("4", "5", "6"),
            listOf("7", "8", "9"),
            listOf("CLEAR", "0", "BACK")
        )
        rows.forEach { row ->
            Row(
                horizontalArrangement = Arrangement.spacedBy(18.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                row.forEach { key ->
                    when (key) {
                        "CLEAR" -> {
                            Surface(
                                color = customConfig.solidSurface,
                                shape = CircleShape,
                                onClick = { digits = "" },
                                modifier = Modifier
                                    .size(68.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .testTag("pin_key_clear")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "Clr",
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                        "BACK" -> {
                            Surface(
                                color = customConfig.solidSurface,
                                shape = CircleShape,
                                onClick = { if (digits.isNotEmpty()) digits = digits.dropLast(1) },
                                modifier = Modifier
                                    .size(68.dp)
                                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
                                    .testTag("pin_key_back")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Backspace,
                                        contentDescription = "Backspace",
                                        tint = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                        else -> {
                            Surface(
                                color = customConfig.solidSurfaceHigh,
                                shape = CircleShape,
                                onClick = {
                                    if (digits.length < maxLength) digits += key
                                },
                                modifier = Modifier
                                    .size(68.dp)
                                    .border(1.2.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape)
                                    .testTag("pin_key_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                val entered = digits
                digits = ""
                onSubmit(entered)
            },
            enabled = digits.length >= minLength,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pin_submit_button")
        ) {
            Text(submitLabel)
        }
    }
}

@Composable
private fun PatternLockGrid(
    onPatternComplete: (List<Int>) -> Unit
) {
    val customConfig = LocalCustomizationConfig.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val idleDotColor = MaterialTheme.colorScheme.outline
    val surfaceColor = customConfig.solidSurface

    var selectedNodes by remember { mutableStateOf<List<Int>>(emptyList()) }
    var dragPos by remember { mutableStateOf<Offset?>(null) }
    var gridSize by remember { mutableStateOf(IntSize.Zero) }

    fun nodeCenter(index: Int, width: Float, height: Float): Offset {
        val row = index / 3
        val col = index % 3
        val cellW = width / 3f
        val cellH = height / 3f
        return Offset(cellW * col + cellW / 2f, cellH * row + cellH / 2f)
    }

    fun hitNode(pos: Offset, width: Float, height: Float): Int? {
        val radius = (minOf(width, height) / 6f) * 0.85f
        for (i in 0..8) {
            val c = nodeCenter(i, width, height)
            if (hypot((pos.x - c.x).toDouble(), (pos.y - c.y).toDouble()) <= radius) {
                return i
            }
        }
        return null
    }

    Surface(
        color = surfaceColor,
        shape = RoundedCornerShape(24.dp),
        modifier = Modifier
            .fillMaxWidth(0.86f)
            .aspectRatio(1f)
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(24.dp))
            .testTag("pattern_lock_grid")
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
                .onSizeChanged { gridSize = it }
                .pointerInput(gridSize) {
                    detectDragGestures(
                        onDragStart = { start ->
                            val hit = hitNode(start, gridSize.width.toFloat(), gridSize.height.toFloat())
                            selectedNodes = if (hit != null) listOf(hit) else emptyList()
                            dragPos = start
                        },
                        onDrag = { change, _ ->
                            val pos = change.position
                            dragPos = pos
                            val hit = hitNode(pos, gridSize.width.toFloat(), gridSize.height.toFloat())
                            if (hit != null && hit !in selectedNodes) {
                                selectedNodes = selectedNodes + hit
                            }
                        },
                        onDragEnd = {
                            val result = selectedNodes
                            selectedNodes = emptyList()
                            dragPos = null
                            if (result.isNotEmpty()) {
                                onPatternComplete(result)
                            }
                        },
                        onDragCancel = {
                            selectedNodes = emptyList()
                            dragPos = null
                        }
                    )
                }
        ) {
            val w = size.width
            val h = size.height

            // Draw connecting lines
            for (i in 0 until selectedNodes.size - 1) {
                val a = nodeCenter(selectedNodes[i], w, h)
                val b = nodeCenter(selectedNodes[i + 1], w, h)
                drawLine(
                    color = primaryColor,
                    start = a,
                    end = b,
                    strokeWidth = 10f,
                    cap = StrokeCap.Round
                )
            }
            val last = selectedNodes.lastOrNull()
            val curDrag = dragPos
            if (last != null && curDrag != null) {
                drawLine(
                    color = primaryColor.copy(alpha = 0.55f),
                    start = nodeCenter(last, w, h),
                    end = curDrag,
                    strokeWidth = 8f,
                    cap = StrokeCap.Round
                )
            }

            // Draw 9 dots
            for (i in 0..8) {
                val center = nodeCenter(i, w, h)
                val active = i in selectedNodes
                if (active) {
                    drawCircle(
                        color = primaryColor.copy(alpha = 0.22f),
                        radius = minOf(w, h) * 0.085f,
                        center = center
                    )
                }
                drawCircle(
                    color = if (active) primaryColor else idleDotColor,
                    radius = minOf(w, h) * if (active) 0.036f else 0.024f,
                    center = center
                )
            }
        }
    }
}
