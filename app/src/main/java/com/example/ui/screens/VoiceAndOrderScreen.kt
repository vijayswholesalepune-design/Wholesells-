package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Send
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.model.CustomerProfile
import com.example.data.model.DraftOrderLine
import com.example.data.model.FavoriteProduct
import com.example.data.model.Product
import com.example.data.model.SupportedUnit
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusBadge
import com.example.ui.components.formatInr
import com.example.ui.theme.DeepNavy
import com.example.ui.theme.EmeraldAccent
import com.example.ui.theme.ErrorRed
import com.example.ui.theme.OutlineSubtle
import com.example.ui.theme.RoyalBlue
import com.example.ui.theme.WarningOrange
import com.example.ui.theme.WarningOrangeSoft

@Composable
fun VoiceAndOrderScreen(
    profile: CustomerProfile?,
    catalog: List<Product>,
    favorites: List<FavoriteProduct>,
    draftLines: List<DraftOrderLine>,
    voiceProcessing: Boolean,
    lastTranscript: String,
    lastSummary: String,
    voiceError: String?,
    isSubmitting: Boolean,
    onProcessVoiceOrText: (String) -> Unit,
    onResolveMatch: (String, Product) -> Unit,
    onUpdateLine: (String, Int, String, String) -> Unit,
    onRemoveLine: (String) -> Unit,
    onClearDraft: () -> Unit,
    onRepeatLastOrder: () -> Unit,
    onAddBarcodeOrSku: (String) -> Boolean,
    onImportCsvText: (String) -> Unit,
    onAddCatalogProduct: (Product) -> Unit,
    onSendMissingProductRequest: (name: String, brand: String, qty: Long, unit: String, notes: String) -> Unit,
    onSubmitOrder: (deliveryAddress: String, deliveryDate: String, notes: String, saveAsDraft: Boolean) -> Unit
) {
    val context = LocalContext.current
    var commandText by remember { mutableStateOf("") }
    var isListening by remember { mutableStateOf(false) }
    var speechLocale by remember { mutableStateOf("en-IN") }
    var micStatusNote by remember { mutableStateOf<String?>(null) }

    var deliveryAddress by remember(profile) { mutableStateOf(profile?.address ?: "") }
    var deliveryDate by remember { mutableStateOf("Tomorrow") }
    var orderNotes by remember { mutableStateOf("") }

    var showBarcodeDialog by remember { mutableStateOf(false) }
    var showFavoritesDialog by remember { mutableStateOf(false) }
    var requestMissingItem by remember { mutableStateOf<DraftOrderLine?>(null) }

    val speechRecognizer = remember {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            SpeechRecognizer.createSpeechRecognizer(context)
        } else null
    }

    DisposableEffect(speechRecognizer) {
        speechRecognizer?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                isListening = true
                micStatusNote = "Listening ($speechLocale)... Speak naturally"
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() { isListening = false }
            override fun onError(error: Int) {
                isListening = false
                micStatusNote = "Mic input unavailable on this device/emulator (code $error). Type or tap a sample command below."
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (spoken.isNotBlank()) {
                    commandText = spoken
                    micStatusNote = null
                    onProcessVoiceOrText(spoken)
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty()
                if (partial.isNotBlank()) commandText = partial
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose { speechRecognizer?.destroy() }
    }

    fun startSpeechCapture() {
        if (speechRecognizer == null) {
            micStatusNote = "On-device SpeechRecognizer unavailable; type your Hindi/English/Hinglish order below."
            return
        }
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, speechLocale)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
        }
        speechRecognizer.startListening(intent)
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startSpeechCapture()
        else micStatusNote = "Microphone permission denied. You can type or paste commands below."
    }

    val csvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val text = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty()
            onImportCsvText(text)
        }
    }

    val pulse = rememberInfiniteTransition(label = "micPulse")
    val pulseScale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = if (isListening) 1.12f else 1f,
        animationSpec = infiniteRepeatable(tween(650), RepeatMode.Reverse),
        label = "scale"
    )

    val estSubtotal = draftLines.sumOf { it.lineSubtotal }
    val estGst = draftLines.sumOf { it.lineGst }
    val estTotal = draftLines.sumOf { it.lineTotal }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Voice Hero Panel
        item {
            Card(
                shape = MaterialTheme.shapes.extraLarge,
                colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Brush.linearGradient(listOf(DeepNavy, RoyalBlue)))
                        .padding(18.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val chipColors = FilterChipDefaults.filterChipColors(
                                containerColor = Color.White.copy(alpha = 0.10f),
                                labelColor = Color.White,
                                selectedContainerColor = Color.White,
                                selectedLabelColor = DeepNavy
                            )
                            val chipBorder = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = speechLocale == "en-IN",
                                borderColor = Color.White.copy(alpha = 0.55f),
                                selectedBorderColor = Color.White
                            )
                            val hindiBorder = FilterChipDefaults.filterChipBorder(
                                enabled = true,
                                selected = speechLocale == "hi-IN",
                                borderColor = Color.White.copy(alpha = 0.55f),
                                selectedBorderColor = Color.White
                            )
                            FilterChip(
                                selected = speechLocale == "en-IN",
                                onClick = { speechLocale = "en-IN" },
                                colors = chipColors,
                                border = chipBorder,
                                label = { Text("Hinglish / English") }
                            )
                            FilterChip(
                                selected = speechLocale == "hi-IN",
                                onClick = { speechLocale = "hi-IN" },
                                colors = chipColors,
                                border = hindiBorder,
                                label = { Text("हिन्दी (Hindi)") }
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = {
                                if (isListening) {
                                    speechRecognizer?.stopListening()
                                    isListening = false
                                } else {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context, Manifest.permission.RECORD_AUDIO
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) startSpeechCapture()
                                    else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                }
                            },
                            shape = CircleShape,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (isListening) ErrorRed else EmeraldAccent,
                                contentColor = if (isListening) Color.White else DeepNavy
                            ),
                            modifier = Modifier
                                .scale(pulseScale)
                                .height(64.dp)
                                .fillMaxWidth(0.85f)
                                .testTag("speak_your_order_mic_button")
                        ) {
                            Icon(
                                imageVector = if (isListening) Icons.Filled.Stop else Icons.Filled.Mic,
                                contentDescription = "Speak Your Order",
                                modifier = Modifier.size(26.dp)
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = if (isListening) "Listening... Tap to Stop" else "Speak Your Order",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }

                        if (!micStatusNote.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = micStatusNote.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = Color.White.copy(alpha = 0.88f)
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))
                        OutlinedTextField(
                            value = commandText,
                            onValueChange = { commandText = it },
                            placeholder = {
                                Text(
                                    "e.g. 10 Parle-G, 5 Marigold, 2 Gold Flake aur 20 kilo sugar add karo",
                                    color = Color.White.copy(alpha = 0.65f)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = { onProcessVoiceOrText(commandText) },
                                    enabled = commandText.isNotBlank() && !voiceProcessing,
                                    modifier = Modifier.testTag("parse_voice_command_button")
                                ) {
                                    if (voiceProcessing) {
                                        CircularProgressIndicator(
                                            color = EmeraldAccent,
                                            strokeWidth = 2.dp,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    } else {
                                        Icon(
                                            Icons.Filled.AutoAwesome,
                                            contentDescription = "Parse with AI",
                                            tint = EmeraldAccent
                                        )
                                    }
                                }
                            },
                            colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                focusedBorderColor = EmeraldAccent,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.45f),
                                cursorColor = EmeraldAccent
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("voice_command_input")
                        )

                        Spacer(modifier = Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            val samples = listOf(
                                "10 Parle-G, 5 Marigold, 2 Gold Flake aur 20 kilo sugar add karo",
                                "Parle-G ke 50 packet add karo",
                                "Is order mein sugar ki quantity 20 kilo se 50 kilo kar do",
                                "Saare products ki quantity double kar do",
                                "Last order repeat kar do"
                            )
                            items(samples) { sample ->
                                AssistChip(
                                    onClick = {
                                        commandText = sample
                                        onProcessVoiceOrText(sample)
                                    },
                                    label = {
                                        Text(
                                            sample.take(36) + if (sample.length > 36) "..." else "",
                                            color = Color.White
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        // AI Feedback / Errors
        if (lastSummary.isNotBlank() || !voiceError.isNullOrBlank()) {
            item {
                Surface(
                    color = if (voiceError != null) MaterialTheme.colorScheme.errorContainer
                    else MaterialTheme.colorScheme.tertiaryContainer,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        if (voiceError != null) {
                            Text("AI Voice Error: $voiceError", color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodySmall)
                        } else {
                            Text("AI Understood: \"$lastTranscript\"", style = MaterialTheme.typography.labelSmall)
                            Text(lastSummary, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                        }
                    }
                }
            }
        }

        // Quick Add Toolbar (CSV Upload, Barcode, Favorites, Repeat)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { csvLauncher.launch(arrayOf("text/csv", "text/plain", "text/comma-separated-values", "*/*")) },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Import CSV", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = { showBarcodeDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.QrCodeScanner, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Barcode / SKU", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showFavoritesDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Favorite, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Favorites (${favorites.size})", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    OutlinedButton(
                        onClick = onRepeatLastOrder,
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Icon(Icons.Filled.Replay, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Repeat Last", maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }

        // Draft Items Header
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Smart Order List (${draftLines.size})", style = MaterialTheme.typography.titleLarge)
                if (draftLines.isNotEmpty()) {
                    TextButton(onClick = onClearDraft) {
                        Text("Clear All", color = ErrorRed)
                    }
                }
            }
        }

        if (draftLines.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Mic,
                    title = "Your smart order cart is empty",
                    message = "Speak or type items in Hinglish, upload a CSV order sheet, or add items from Catalog."
                )
            }
        } else {
            items(draftLines, key = { it.localId }) { line ->
                DraftOrderLineCard(
                    line = line,
                    onResolveMatch = { prod -> onResolveMatch(line.localId, prod) },
                    onUpdateQtyUnit = { q, u -> onUpdateLine(line.localId, q, u, line.notes) },
                    onRemove = { onRemoveLine(line.localId) },
                    onRequestMissing = { requestMissingItem = line }
                )
            }

            // Delivery & Totals Card
            item {
                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, OutlineSubtle),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Delivery & Submission", style = MaterialTheme.typography.titleMedium)
                        OutlinedTextField(
                            value = deliveryAddress,
                            onValueChange = { deliveryAddress = it },
                            label = { Text("Delivery Address") },
                            modifier = Modifier.fillMaxWidth()
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = deliveryDate,
                                onValueChange = { deliveryDate = it },
                                label = { Text("Preferred Delivery Date") },
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = orderNotes,
                                onValueChange = { orderNotes = it },
                                label = { Text("Order Notes") },
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Surface(
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            shape = MaterialTheme.shapes.small,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Estimated Subtotal", style = MaterialTheme.typography.bodySmall)
                                    Text(formatInr(estSubtotal), style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Estimated GST", style = MaterialTheme.typography.bodySmall)
                                    Text(formatInr(estGst), style = MaterialTheme.typography.bodyMedium)
                                }
                                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                    Text("Estimated Total", style = MaterialTheme.typography.titleMedium)
                                    Text(formatInr(estTotal), style = MaterialTheme.typography.titleMedium, color = DeepNavy)
                                }
                                if (draftLines.any { !it.hasVerifiedPrice || it.notFoundInCatalog }) {
                                    Text(
                                        "Note: Items marked 'Price Pending Admin Approval' will be priced by Admin before Final Quotation.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = WarningOrange
                                    )
                                }
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            OutlinedButton(
                                onClick = { onSubmitOrder(deliveryAddress, deliveryDate, orderNotes, true) },
                                enabled = !isSubmitting,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                            ) {
                                Text("Save Draft")
                            }
                            Button(
                                onClick = { onSubmitOrder(deliveryAddress, deliveryDate, orderNotes, false) },
                                enabled = !isSubmitting,
                                colors = ButtonDefaults.buttonColors(containerColor = EmeraldAccent, contentColor = DeepNavy),
                                modifier = Modifier
                                    .weight(1.4f)
                                    .height(50.dp)
                                    .testTag("verify_by_admin_button")
                            ) {
                                if (isSubmitting) {
                                    CircularProgressIndicator(strokeWidth = 2.dp, modifier = Modifier.size(20.dp))
                                } else {
                                    Icon(Icons.Filled.Send, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text("Verify by Admin", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showBarcodeDialog) {
        var code by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showBarcodeDialog = false },
            title = { Text("Enter Barcode or SKU") },
            text = {
                OutlinedTextField(
                    value = code,
                    onValueChange = { code = it },
                    label = { Text("Barcode / SKU (e.g. PG-100G)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(onClick = {
                    if (onAddBarcodeOrSku(code)) showBarcodeDialog = false
                }) { Text("Add to Order") }
            },
            dismissButton = {
                TextButton(onClick = { showBarcodeDialog = false }) { Text("Cancel") }
            }
        )
    }

    if (showFavoritesDialog) {
        AlertDialog(
            onDismissRequest = { showFavoritesDialog = false },
            title = { Text("Favorite Products") },
            text = {
                if (favorites.isEmpty()) {
                    Text("No favorite products yet. Tap the heart icon in the Catalog to bookmark items.")
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        favorites.forEach { fav ->
                            val prod = catalog.firstOrNull { it.id == fav.productId }
                            if (prod != null) {
                                OutlinedButton(
                                    onClick = {
                                        onAddCatalogProduct(prod)
                                        showFavoritesDialog = false
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text("${prod.name} (${prod.unit})")
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showFavoritesDialog = false }) { Text("Close") }
            }
        )
    }

    requestMissingItem?.let { line ->
        var brand by remember { mutableStateOf(line.brand) }
        var notes by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { requestMissingItem = null },
            title = { Text("Send Product Request to Admin") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Product: ${line.productName} (${line.quantity} ${line.unit})")
                    OutlinedTextField(
                        value = brand,
                        onValueChange = { brand = it },
                        label = { Text("Brand (optional)") },
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = notes,
                        onValueChange = { notes = it },
                        label = { Text("Packing size / notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    onSendMissingProductRequest(line.productName, brand, line.quantity.toLong(), line.unit, notes)
                    requestMissingItem = null
                }) { Text("Send Request") }
            },
            dismissButton = {
                TextButton(onClick = { requestMissingItem = null }) { Text("Cancel") }
            }
        )
    }
}

@Composable
private fun DraftOrderLineCard(
    line: DraftOrderLine,
    onResolveMatch: (Product) -> Unit,
    onUpdateQtyUnit: (Int, String) -> Unit,
    onRemove: () -> Unit,
    onRequestMissing: () -> Unit
) {
    var unitMenuExpanded by remember { mutableStateOf(false) }

    Card(
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = if (line.notFoundInCatalog || !line.hasVerifiedPrice) WarningOrangeSoft.copy(alpha = 0.25f)
            else MaterialTheme.colorScheme.surface
        ),
        border = BorderStroke(1.dp, if (!line.hasVerifiedPrice) WarningOrange else OutlineSubtle),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(line.productName, style = MaterialTheme.typography.titleMedium)
                    Text(
                        "${line.brand.ifBlank { "Custom" }} • SKU: ${line.sku}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onRemove) {
                    Icon(Icons.Filled.Delete, contentDescription = "Remove item", tint = ErrorRed)
                }
            }

            if (line.suggestedMatches.isNotEmpty()) {
                Text("Did you mean? Tap to switch variant:", style = MaterialTheme.typography.labelSmall, color = RoyalBlue)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(line.suggestedMatches) { suggestion ->
                        AssistChip(
                            onClick = { onResolveMatch(suggestion) },
                            label = { Text("${suggestion.name} (${suggestion.packingSize})") }
                        )
                    }
                }
            }

            if (line.notFoundInCatalog) {
                Surface(color = WarningOrangeSoft, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(modifier = Modifier.weight(1f), verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Warning, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Product Not Found – Send Request to Admin", style = MaterialTheme.typography.bodySmall)
                        }
                        TextButton(onClick = onRequestMissing) { Text("Request") }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Qty stepper
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { onUpdateQtyUnit((line.quantity - 1).coerceAtLeast(1), line.unit) }
                    ) {
                        Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity")
                    }
                    Text(
                        text = "${line.quantity}",
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(
                        onClick = { onUpdateQtyUnit(line.quantity + 1, line.unit) }
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Increase quantity")
                    }
                    Box {
                        OutlinedButton(onClick = { unitMenuExpanded = true }) {
                            Text(line.unit)
                        }
                        DropdownMenu(expanded = unitMenuExpanded, onDismissRequest = { unitMenuExpanded = false }) {
                            SupportedUnit.entries.forEach { u ->
                                DropdownMenuItem(
                                    text = { Text(u.label) },
                                    onClick = {
                                        onUpdateQtyUnit(line.quantity, u.label)
                                        unitMenuExpanded = false
                                    }
                                )
                            }
                        }
                    }
                }

                Column(horizontalAlignment = Alignment.End) {
                    if (!line.hasVerifiedPrice || line.effectiveUnitPrice <= 0.0) {
                        StatusBadge(text = "Price Pending Admin Approval")
                    } else {
                        Text(
                            text = "${formatInr(line.effectiveUnitPrice)}/${line.unit}",
                            style = MaterialTheme.typography.bodySmall
                        )
                        Text(
                            text = formatInr(line.lineTotal),
                            style = MaterialTheme.typography.titleMedium,
                            color = DeepNavy
                        )
                        Text(
                            text = "GST ${line.gstPercent}%${if (line.discountPercent > 0) " • Disc ${line.discountPercent}%" else ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (line.isStockInsufficient && !line.notFoundInCatalog) {
                Text(
                    "Low stock warning: Available ${line.stockQty} ${line.unit} (Admin can approve partial/backorder)",
                    style = MaterialTheme.typography.bodySmall,
                    color = WarningOrange
                )
            }
        }
    }
}
