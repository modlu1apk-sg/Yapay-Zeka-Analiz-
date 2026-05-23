package com.example.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.SensorRecord
import com.example.sensor.SensorState
import com.example.ui.theme.*
import kotlinx.coroutines.delay
import kotlin.math.sqrt

enum class DashboardTab(val title: String, val icon: androidx.compose.ui.graphics.vector.ImageVector) {
    SENSORS("Sensörler", Icons.Default.Sensors),
    HISTORY("Kayıt Geçmişi", Icons.Default.History),
    AI_ANALYST("Zeka Asistanı", Icons.Default.Psychology)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    var currentTab by remember { mutableStateOf(DashboardTab.SENSORS) }
    val sensorState by viewModel.sensorState.collectAsStateWithLifecycle()
    val pastRecords by viewModel.pastRecords.collectAsStateWithLifecycle()
    val isAnalyzing by viewModel.isAnalyzing.collectAsStateWithLifecycle()
    val currentAiResult by viewModel.currentAiResult.collectAsStateWithLifecycle()

    val focusManager = LocalFocusManager.current

    // Keep rolling histories for visual curves
    val lightHistory = remember { mutableStateListOf<Float>() }
    val accelHistory = remember { mutableStateListOf<Float>() }

    // Update history for graphs using a reliable periodic sampling coroutine
    LaunchedEffect(Unit) {
        while (true) {
            lightHistory.add(sensorState.lightLevel)
            if (lightHistory.size > 40) lightHistory.removeAt(0)

            accelHistory.add(sensorState.magnitude)
            if (accelHistory.size > 40) accelHistory.removeAt(0)
            
            delay(150)
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            CenterAlignedTopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Duyu Zekası AI",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        )
                    }
                },
                colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                    containerColor = BackgroundObsidian,
                    titleContentColor = StarWhite
                )
            )
        },
        bottomBar = {
            NavigationBar(
                containerColor = SurfaceCard,
                tonalElevation = 8.dp
            ) {
                DashboardTab.values().forEach { tab ->
                    NavigationBarItem(
                        selected = currentTab == tab,
                        onClick = { currentTab = tab },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.title
                            )
                        },
                        label = { Text(tab.title) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BackgroundObsidian,
                            selectedTextColor = PrimaryNeonCyan,
                            unselectedIconColor = NebulaMist,
                            unselectedTextColor = NebulaMist,
                            indicatorColor = PrimaryNeonCyan
                        )
                    )
                }
            }
        },
        containerColor = BackgroundObsidian
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            AnimatedContent(
                targetState = currentTab,
                transitionSpec = {
                    fadeIn(animationSpec = spring(stiffness = Spring.StiffnessLow)) togetherWith
                    fadeOut(animationSpec = spring(stiffness = Spring.StiffnessLow))
                },
                label = "DashboardTabTransition"
            ) { targetTab ->
                when (targetTab) {
                    DashboardTab.SENSORS -> {
                        SensorsTabContent(
                            sensorState = sensorState,
                            lightHistory = lightHistory,
                            accelHistory = accelHistory,
                            isAnalyzing = isAnalyzing,
                            onSimulatedValuesChange = { light, force ->
                                viewModel.setSimulatedValues(light, force)
                            },
                            onSave = { name, note ->
                                focusManager.clearFocus()
                                viewModel.captureAndAnalyze(name, note)
                            },
                            onQuickAnalyze = {
                                viewModel.quickAnalyzeCurrent()
                            }
                        )
                    }
                    DashboardTab.HISTORY -> {
                        HistoryTabContent(
                            pastRecords = pastRecords,
                            onDelete = { id -> viewModel.deleteRecord(id) },
                            onClearAll = { viewModel.clearPastRecords() }
                        )
                    }
                    DashboardTab.AI_ANALYST -> {
                        AiConsultantTabContent(
                            sensorState = sensorState,
                            isAnalyzing = isAnalyzing,
                            currentAiResult = currentAiResult,
                            onDismissResult = { viewModel.dismissAiResult() },
                            onAnalyze = { viewModel.quickAnalyzeCurrent() }
                        )
                    }
                }
            }

            // Global Analysis overlay dialog for instant results
            if (currentAiResult != null) {
                AiResultDialog(
                    resultText = currentAiResult!!,
                    onDismiss = { viewModel.dismissAiResult() }
                )
            }
        }
    }
}

// -------------------------------------------------------------
// SENSORS TAB CONTENT
// -------------------------------------------------------------
@Composable
fun SensorsTabContent(
    sensorState: SensorState,
    lightHistory: List<Float>,
    accelHistory: List<Float>,
    isAnalyzing: Boolean,
    onSimulatedValuesChange: (Float, Float) -> Unit,
    onSave: (String, String) -> Unit,
    onQuickAnalyze: () -> Unit
) {
    var sessionName by remember { mutableStateOf("") }
    var userNotes by remember { mutableStateOf("") }

    // Simulation sliders values
    var simLightValue by remember { mutableFloatStateOf(120f) }
    var simForceValue by remember { mutableFloatStateOf(0f) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Warning if running in simulator mode
        if (sensorState.isSimulationActive) {
            Card(
                colors = CardDefaults.cardColors(containerColor = SecondaryNebulaPurple.copy(alpha = 0.15f)),
                border = BorderStroke(1.dp, SecondaryNebulaPurple),
                shape = RoundedCornerShape(12.dp)
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Simülasyon Aktif",
                        tint = PrimaryNeonCyan,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Fiziksel donanım sensörü algılanamadı veya kapalı. Simülatör Modu aktiftir. Aşağıdaki kontrol panelinden sensör girdilerini simüle edebilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = StarWhite
                    )
                }
            }
        }

        // Live measurements metrics layout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Light sensor card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(180.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Işık Seviyesi",
                            style = MaterialTheme.typography.titleSmall,
                            color = NebulaMist,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = if (sensorState.lightLevel < 20) Icons.Default.Nightlight else Icons.Default.LightMode,
                            contentDescription = null,
                            tint = if (sensorState.lightLevel < 20) NebulaMist else PrimaryNeonCyan,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    // Numeric reading with glow
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "${sensorState.lightLevel.toInt()}",
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                color = PrimaryNeonCyan,
                                letterSpacing = (-1).sp
                            )
                        )
                        Text(
                            text = "Lüks (lux)",
                            style = MaterialTheme.typography.labelSmall,
                            color = NebulaMist
                        )
                    }

                    // Mini Graph Visualizer on Canvas
                    LiveSensorChart(
                        history = lightHistory,
                        color = PrimaryNeonCyan,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    )
                }
            }

            // Accelerometer card
            Card(
                modifier = Modifier
                    .weight(1f)
                    .height(180.dp),
                colors = CardDefaults.cardColors(containerColor = SurfaceCard),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Hareket Gücü",
                            style = MaterialTheme.typography.titleSmall,
                            color = NebulaMist,
                            fontWeight = FontWeight.Bold
                        )
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = null,
                            tint = ActiveActiveGreen,
                            modifier = Modifier.size(20.dp)
                        )
                    }

                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = String.format("%.2f", sensorState.magnitude),
                            style = MaterialTheme.typography.headlineLarge.copy(
                                fontWeight = FontWeight.Black,
                                color = ActiveActiveGreen,
                                letterSpacing = (-1).sp
                            )
                        )
                        Text(
                            text = "m/s²",
                            style = MaterialTheme.typography.labelSmall,
                            color = NebulaMist
                        )
                    }

                    LiveSensorChart(
                        history = accelHistory,
                        color = ActiveActiveGreen,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(40.dp)
                    )
                }
            }
        }

        // Live Accelerometer XYZ component break down card
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "3-Eksenli İvmeölçer Vektörleri",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = StarWhite
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    XyzComponent(label = "X Aksı", value = sensorState.accelX, color = AlertCoral)
                    XyzComponent(label = "Y Aksı", value = sensorState.accelY, color = PrimaryNeonCyan)
                    XyzComponent(label = "Z Aksı (Yerçekimi)", value = sensorState.accelZ, color = ActiveActiveGreen)
                }
            }
        }

        // Simulation parameters controller (always visible/usable as manual input)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard.copy(alpha = 0.5f)),
            border = BorderStroke(1.dp, NebulaMist.copy(alpha = 0.15f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Sensör Simülasyon Kontrolleri",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = PrimaryNeonCyan
                    )
                    IconButton(
                        onClick = {
                            simLightValue = 120f
                            simForceValue = 0f
                            onSimulatedValuesChange(simLightValue, simForceValue)
                        }
                    ) {
                        Icon(imageVector = Icons.Default.Autorenew, contentDescription = "Sıfırla", tint = NebulaMist)
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Simüle Işık Şiddeti: ${simLightValue.toInt()} lüks",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarWhite
                )
                Slider(
                    value = simLightValue,
                    onValueChange = {
                        simLightValue = it
                        onSimulatedValuesChange(simLightValue, simForceValue)
                    },
                    valueRange = 0f..2000f,
                    colors = SliderDefaults.colors(
                        thumbColor = PrimaryNeonCyan,
                        activeTrackColor = PrimaryNeonCyan
                    )
                )

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "Simüle Çevre Sarsıntısı: ${String.format("%.1f", simForceValue)} m/s²",
                    style = MaterialTheme.typography.bodySmall,
                    color = StarWhite
                )
                Slider(
                    value = simForceValue,
                    onValueChange = {
                        simForceValue = it
                        onSimulatedValuesChange(simLightValue, simForceValue)
                    },
                    valueRange = 0f..15f,
                    colors = SliderDefaults.colors(
                        thumbColor = ActiveActiveGreen,
                        activeTrackColor = ActiveActiveGreen
                    )
                )
            }
        }

        // Snapshot Offline Record creator
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Verileri Kaydet & Gemini Analitiği Yap",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = StarWhite
                )
                Text(
                    text = "Mevcut sensör ölçümlerini kaydedip çevrimdışı arşivinize ekleyin ve Gemini AI analizi talep edin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NebulaMist
                )

                OutlinedTextField(
                    value = sessionName,
                    onValueChange = { sessionName = it },
                    label = { Text("Ölçüm Adı (örn: Gece Yürüyüşü)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("session_name_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = NebulaMist.copy(alpha = 0.3f),
                        focusedBorderColor = PrimaryNeonCyan,
                        focusedLabelColor = PrimaryNeonCyan,
                        unfocusedLabelColor = NebulaMist,
                        focusedTextColor = StarWhite,
                        unfocusedTextColor = StarWhite
                    ),
                    singleLine = true
                )

                OutlinedTextField(
                    value = userNotes,
                    onValueChange = { userNotes = it },
                    label = { Text("Kişisel Not (örn: Telefon masadaydı)") },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("user_notes_input"),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedBorderColor = NebulaMist.copy(alpha = 0.3f),
                        focusedBorderColor = PrimaryNeonCyan,
                        focusedLabelColor = PrimaryNeonCyan,
                        unfocusedLabelColor = NebulaMist,
                        focusedTextColor = StarWhite,
                        unfocusedTextColor = StarWhite
                    ),
                    singleLine = true
                )

                Button(
                    onClick = {
                        onSave(sessionName, userNotes)
                        sessionName = ""
                        userNotes = ""
                    },
                    enabled = !isAnalyzing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("save_and_explore_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrimaryNeonCyan,
                        contentColor = BackgroundObsidian,
                        disabledContainerColor = SurfaceCard
                    )
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            color = BackgroundObsidian,
                            modifier = Modifier.size(24.dp)
                        )
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(imageVector = Icons.Default.Save, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                "Ölçümü Arşive Kaydet & Analiz Et",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp
                            )
                        }
                    }
                }

                // Quick Analyze Button without recording
                OutlinedButton(
                    onClick = { onQuickAnalyze() },
                    enabled = !isAnalyzing,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = PrimaryNeonCyan,
                        disabledContentColor = NebulaMist
                    ),
                    border = BorderStroke(1.dp, PrimaryNeonCyan)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Psychology,
                            contentDescription = null,
                            modifier = Modifier.size(ButtonDefaults.IconSize)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Yapay Zekaya Sadece Anlık Sor", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// HISTORIC RECORDS TAB CONTENT
// -------------------------------------------------------------
@Composable
fun HistoryTabContent(
    pastRecords: List<SensorRecord>,
    onDelete: (Int) -> Unit,
    onClearAll: () -> Unit
) {
    if (pastRecords.isEmpty()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.FolderOpen,
                contentDescription = null,
                tint = NebulaMist,
                modifier = Modifier.size(72.dp)
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = "Arşiviniz Boş",
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = StarWhite
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Sensörler sekmesinden ölçümlerinizi kaydederek kendi yerel fizik kataloğunuzu oluşturabilirsiniz. Yapay zeka analizleri çevrimdışı saklanır.",
                style = MaterialTheme.typography.bodySmall,
                color = NebulaMist,
                textAlign = TextAlign.Center
            )
        }
    } else {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Kayıtlı Fiziksel Arşiv (${pastRecords.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = StarWhite
                )
                TextButton(
                    onClick = onClearAll,
                    colors = ButtonDefaults.textButtonColors(contentColor = AlertCoral)
                ) {
                    Icon(imageVector = Icons.Default.DeleteForever, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Tümünü Sil")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(pastRecords, key = { it.id }) { record ->
                    HistoryItemCard(record = record, onDelete = { onDelete(record.id) })
                }
            }
        }
    }
}

@Composable
fun HistoryItemCard(
    record: SensorRecord,
    onDelete: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded },
        colors = CardDefaults.cardColors(containerColor = SurfaceCard),
        shape = RoundedCornerShape(12.dp),
        border = if (expanded) BorderStroke(1.dp, PrimaryNeonCyan) else null
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = record.sessionName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = StarWhite
                    )
                    Text(
                        text = java.text.SimpleDateFormat("dd/MM/yyyy - HH:mm", java.util.Locale.getDefault()).format(java.util.Date(record.timestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = NebulaMist
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("delete_item_button_${record.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "${record.sessionName} kaydını sil",
                            tint = AlertCoral.copy(alpha = 0.8f)
                        )
                    }
                    Icon(
                        imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                        contentDescription = if (expanded) "Küçült" else "Detay Göster",
                        tint = NebulaMist
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(modifier = Modifier.padding(top = 12.dp)) {
                    Divider(color = NebulaMist.copy(alpha = 0.15f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text("IŞIK", style = MaterialTheme.typography.labelSmall, color = NebulaMist)
                            Text("${record.lightLevel.toInt()} lux", style = MaterialTheme.typography.bodyMedium, color = PrimaryNeonCyan, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("İVME GÜCÜ", style = MaterialTheme.typography.labelSmall, color = NebulaMist)
                            val mag = sqrt(record.accelX * record.accelX + record.accelY * record.accelY + record.accelZ * record.accelZ)
                            Text(String.format("%.2f m/s²", mag), style = MaterialTheme.typography.bodyMedium, color = ActiveActiveGreen, fontWeight = FontWeight.Bold)
                        }
                        Column {
                            Text("XYZ", style = MaterialTheme.typography.labelSmall, color = NebulaMist)
                            Text(String.format("%.1f/%.1f/%.1f", record.accelX, record.accelY, record.accelZ), style = MaterialTheme.typography.bodySmall, color = StarWhite)
                        }
                    }

                    if (record.notes.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(10.dp))
                        Text("Not:", style = MaterialTheme.typography.labelSmall, color = NebulaMist)
                        Text(
                            text = record.notes,
                            style = MaterialTheme.typography.bodySmall,
                            color = StarWhite,
                            fontStyle = androidx.compose.ui.text.font.FontStyle.Italic
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Card(
                        colors = CardDefaults.cardColors(containerColor = BackgroundObsidian),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Psychology,
                                    contentDescription = null,
                                    tint = PrimaryNeonCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    "ÇEVRİMDIŞI GEMINI DESTEĞİ",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = PrimaryNeonCyan,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = record.aiAnalysis ?: "Analiz bulunmuyor.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StarWhite,
                                lineHeight = 20.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

// -------------------------------------------------------------
// AI CONSULTANT (CHAT / INTELLIGENCE) PANEL
// -------------------------------------------------------------
@Composable
fun AiConsultantTabContent(
    sensorState: SensorState,
    isAnalyzing: Boolean,
    currentAiResult: String?,
    onDismissResult: () -> Unit,
    onAnalyze: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Default.Psychology,
                    contentDescription = null,
                    tint = PrimaryNeonCyan,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Duyu Zekası Akıllı Danışmanı",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = StarWhite,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Gemini AI, arka planda gelişmiş bir fizik dâhisi olarak çalışır. Cihazınızı masaya bırakın, sallayın veya cebinize koyun ve ardından 'Ortamı Analiz Et' tuşuna dokunarak yapay zekanın gizemi çözmesini izleyin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = NebulaMist,
                    textAlign = TextAlign.Center,
                    lineHeight = 18.sp
                )
            }
        }

        // Live statistics box
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard.copy(alpha = 0.5f)),
            shape = RoundedCornerShape(16.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = "Yapay Zekaya Gönderilecek Güncel Veriler",
                    style = MaterialTheme.typography.labelSmall,
                    color = NebulaMist,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text("Fotometrik Veri", style = MaterialTheme.typography.bodySmall, color = NebulaMist)
                        Text("${sensorState.lightLevel.toInt()} lux", style = MaterialTheme.typography.titleMedium, color = PrimaryNeonCyan, fontWeight = FontWeight.Bold)
                    }

                    Column {
                        Text("Kinetik İvme", style = MaterialTheme.typography.bodySmall, color = NebulaMist)
                        Text(String.format("%.2f m/s²", sensorState.magnitude), style = MaterialTheme.typography.titleMedium, color = ActiveActiveGreen, fontWeight = FontWeight.Bold)
                    }

                    Column {
                        Text("Sensör Durumu", style = MaterialTheme.typography.bodySmall, color = NebulaMist)
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(RoundedCornerShape(4.dp))
                                    .background(if (sensorState.isSimulationActive) NebulaMist else ActiveActiveGreen)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                if (sensorState.isSimulationActive) "Simüle" else "Donanımsal",
                                style = MaterialTheme.typography.bodySmall,
                                color = StarWhite
                            )
                        }
                    }
                }
            }
        }

        Button(
            onClick = onAnalyze,
            enabled = !isAnalyzing,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeonCyan)
        ) {
            if (isAnalyzing) {
                CircularProgressIndicator(color = BackgroundObsidian, modifier = Modifier.size(24.dp))
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(imageVector = Icons.Default.Psychology, contentDescription = null, tint = BackgroundObsidian)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Çevreyi Gerçek Zamanlı Analiz Et", fontWeight = FontWeight.Bold, color = BackgroundObsidian, fontSize = 16.sp)
                }
            }
        }
    }
}

// -------------------------------------------------------------
// REUSABLE SUB-COMPOSABLES
// -------------------------------------------------------------

@Composable
fun XyzComponent(
    label: String,
    value: Float,
    color: Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier.padding(6.dp)
    ) {
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = NebulaMist)
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = String.format("%.2f", value),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun LiveSensorChart(
    history: List<Float>,
    color: Color,
    modifier: Modifier = Modifier
) {
    // Create a stable local snapshot copy of the list at composition time to prevent ConcurrentModificationException in draw pass
    val points = remember(history, history.size) { history.toList() }

    Canvas(modifier = modifier) {
        if (points.size < 2) return@Canvas
        val width = size.width
        val height = size.height
        val maxVal = (points.maxOrNull() ?: 10f).coerceAtLeast(1f)
        val minVal = (points.minOrNull() ?: 0f).coerceAtMost(0f)
        val range = (maxVal - minVal).coerceAtLeast(1f)

        val path = Path()
        val stepX = width / (points.size - 1).coerceAtLeast(1)

        points.forEachIndexed { index, value ->
            val x = index * stepX
            val normY = (value - minVal) / range
            val y = height - (normY * height * 0.8f) - (height * 0.1f) // leaves elegant padding
            if (index == 0) {
                path.moveTo(x, y)
            } else {
                path.lineTo(x, y)
            }
        }

        drawPath(
            path = path,
            color = color.copy(alpha = 0.8f),
            style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

// Full screen popup design showing Gemini AI response in Turkish
@Composable
fun AiResultDialog(
    resultText: String,
    onDismiss: () -> Unit
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = Modifier
                .fillMaxWidth()
                .wrapContentHeight()
                .padding(8.dp),
            colors = CardDefaults.cardColors(containerColor = SurfaceCard),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, PrimaryNeonCyan.copy(alpha = 0.5f))
        ) {
            Column(
                modifier = Modifier
                    .padding(20.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.Psychology,
                        contentDescription = null,
                        tint = PrimaryNeonCyan,
                        modifier = Modifier.size(32.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Gemini AI Raporu",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = StarWhite
                    )
                }

                Divider(color = NebulaMist.copy(alpha = 0.15f))

                Text(
                    text = resultText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = StarWhite,
                    lineHeight = 22.sp,
                    textAlign = TextAlign.Start,
                    modifier = Modifier.fillMaxWidth()
                )

                Button(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryNeonCyan)
                ) {
                    Text("Anladım", color = BackgroundObsidian, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}
