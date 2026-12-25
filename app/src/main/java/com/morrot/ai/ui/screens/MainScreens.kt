package com.morrot.ai.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.morrot.ai.connection.ConnectionQuality
import com.morrot.ai.connection.ConnectionState
import com.morrot.ai.connection.DemoScenario
import com.morrot.ai.diagnostics.FindingStatus
import com.morrot.ai.diagnostics.OfflineDtcCatalog
import com.morrot.ai.obd.DataQuality
import com.morrot.ai.obd.PidRegistry
import com.morrot.ai.obd.UnitConverter
import com.morrot.ai.obd.UnitSystem
import com.morrot.ai.settings.AppLanguage
import com.morrot.ai.ui.MainViewModel
import com.morrot.ai.ui.components.CircularArcGauge
import com.morrot.ai.ui.components.DemoModeBanner
import com.morrot.ai.ui.components.MiniSparklineChart
import com.morrot.ai.ui.components.StatusBadge
import com.morrot.ai.ui.theme.MorRotColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MorRotRootScreen(vm: MainViewModel = viewModel()) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var showConnectionDialog by remember { mutableStateOf(false) }
    var showAiDialog by remember { mutableStateOf(false) }
    var showClearDtcDialog by remember { mutableStateOf(false) }
    var showAddVehicleDialog by remember { mutableStateOf(false) }

    val connState by vm.connectionState.collectAsState()
    val settings by vm.userSettings.collectAsState()
    val isThai = settings.language == AppLanguage.THAI
    val scenario by vm.demoScenario.collectAsState()
    val banner by vm.statusBanner.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(banner) {
        banner?.let {
            snackbarHostState.showSnackbar(it)
            vm.dismissBanner()
        }
    }

    val btPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { granted ->
        if (granted.values.all { it }) {
            vm.refreshPairedDevices()
            vm.startBleScan()
        }
    }

    val context = LocalContext.current
    val exportJsonLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { os ->
                os.write(vm.buildDiagnosticReportJson().toByteArray(Charsets.UTF_8))
            }
        }
    }

    val exportCsvLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("text/csv")
    ) { uri ->
        uri?.let {
            context.contentResolver.openOutputStream(it)?.use { os ->
                os.write(vm.buildCsvExport().toByteArray(Charsets.UTF_8))
            }
        }
    }

    Scaffold(
        containerColor = MorRotColors.NavyBackground,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = if (isThai) "หมอรถ AI" else "MorRot AI",
                            fontWeight = FontWeight.Bold,
                            color = MorRotColors.TextPrimary
                        )
                        val sub = when (val s = connState) {
                            is ConnectionState.Connected -> "${s.adapterInfo.deviceName} (${s.quality.labelTh})"
                            is ConnectionState.Connecting -> if (isThai) "กำลังเชื่อมต่อ..." else "Connecting..."
                            is ConnectionState.Initializing -> if (isThai) s.stepDescriptionTh else s.stepDescriptionEn
                            is ConnectionState.Error -> if (isThai) s.messageTh else s.messageEn
                            else -> if (isThai) "ยังไม่เชื่อมต่อ" else "Disconnected"
                        }
                        Text(text = sub, style = MaterialTheme.typography.labelSmall, color = MorRotColors.CyanAccent)
                    }
                },
                actions = {
                    TextButton(onClick = { showConnectionDialog = true }) {
                        Text(
                            text = if (connState is ConnectionState.Connected) {
                                if (isThai) "อุปกรณ์" else "Device"
                            } else {
                                if (isThai) "เชื่อมต่อ" else "Connect"
                            },
                            color = MorRotColors.CyanAccent
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = MorRotColors.NavySurface)
            )
        },
        bottomBar = {
            NavigationBar(containerColor = MorRotColors.NavySurface) {
                val tabs = listOf(
                    Triple(if (isThai) "หน้าหลัก" else "Home", Icons.Default.Home, 0),
                    Triple(if (isThai) "ค่าสด" else "Live", Icons.Default.Speed, 1),
                    Triple(if (isThai) "วิเคราะห์" else "Diag", Icons.Default.Build, 2),
                    Triple(if (isThai) "โรงรถ" else "Garage", Icons.Default.DirectionsCar, 3),
                    Triple(if (isThai) "ตั้งค่า" else "Settings", Icons.Default.Settings, 4)
                )
                tabs.forEach { (label, icon, idx) ->
                    NavigationBarItem(
                        selected = selectedTab == idx,
                        onClick = { selectedTab = idx },
                        icon = { Icon(icon, contentDescription = label) },
                        label = { Text(label, maxLines = 1) }
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 12.dp)
        ) {
            val isDemo = (connState as? ConnectionState.Connected)?.adapterInfo?.isSimulated == true
            if (isDemo) {
                Spacer(Modifier.height(8.dp))
                DemoModeBanner(
                    scenarioLabel = if (isThai) scenario.labelTh else scenario.labelEn,
                    isThai = isThai
                )
            }

            when (selectedTab) {
                0 -> HomeTab(
                    vm = vm,
                    isThai = isThai,
                    onOpenConnect = { showConnectionDialog = true },
                    onOpenAi = { showAiDialog = true }
                )
                1 -> LiveDataTab(vm = vm, isThai = isThai, unitSystem = settings.unitSystem)
                2 -> DiagnosticsTab(
                    vm = vm,
                    isThai = isThai,
                    onOpenAi = { showAiDialog = true },
                    onRequestClearDtc = { showClearDtcDialog = true },
                    onExportJson = { exportJsonLauncher.launch("morrot_diagnostic_report.json") }
                )
                3 -> GarageTab(
                    vm = vm,
                    isThai = isThai,
                    onAddVehicle = { showAddVehicleDialog = true },
                    onExportCsv = { exportCsvLauncher.launch("morrot_trip_log.csv") }
                )
                4 -> SettingsTab(
                    vm = vm,
                    isThai = isThai,
                    unitSystem = settings.unitSystem,
                    scenario = scenario,
                    onOpenConnect = { showConnectionDialog = true }
                )
            }
        }
    }

    if (showConnectionDialog) {
        ConnectionDialog(
            vm = vm,
            isThai = isThai,
            onRequestPermissions = {
                btPermissionLauncher.launch(vm.discoveryManager.requiredPermissions())
            },
            onDismiss = { showConnectionDialog = false }
        )
    }

    if (showAiDialog) {
        AiMechanicDialog(vm = vm, isThai = isThai, onDismiss = { showAiDialog = false })
    }

    if (showClearDtcDialog) {
        ClearDtcConfirmDialog(
            isThai = isThai,
            onConfirm = {
                showClearDtcDialog = false
                vm.clearDtcsWithGuard(confirmed = true)
            },
            onDismiss = { showClearDtcDialog = false }
        )
    }

    if (showAddVehicleDialog) {
        AddVehicleDialog(
            isThai = isThai,
            onSave = { nick, make, model, year, eng, fuel, odo ->
                vm.addVehicle(nick, make, model, year, eng, fuel, odo)
                showAddVehicleDialog = false
            },
            onDismiss = { showAddVehicleDialog = false }
        )
    }
}

@Composable
private fun HomeTab(
    vm: MainViewModel,
    isThai: Boolean,
    onOpenConnect: () -> Unit,
    onOpenAi: () -> Unit
) {
    val connState by vm.connectionState.collectAsState()
    val readings by vm.liveReadings.collectAsState()
    val vehicle by vm.activeVehicle.collectAsState()
    val dtcs by vm.dtcs.collectAsState()
    val findings by vm.findings.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(
                        text = vehicle?.let { "${it.nickname} • ${it.manufacturer} ${it.model} (${it.year})" }
                            ?: if (isThai) "ยังไม่ได้เลือกรถ" else "No active vehicle",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MorRotColors.TextPrimary
                    )
                    Spacer(Modifier.height(8.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (connState !is ConnectionState.Connected) {
                            Button(onClick = { vm.startDemoMode() }) {
                                Text(if (isThai) "ทดลองโหมดจำลอง (Demo)" else "Start Demo Mode")
                            }
                            OutlinedButton(onClick = onOpenConnect) {
                                Text(if (isThai) "เชื่อมต่อ OBD" else "Connect OBD")
                            }
                        } else {
                            Button(onClick = { vm.scanDtcs() }) {
                                Text(if (isThai) "สแกนด่วน" else "Quick Scan")
                            }
                            OutlinedButton(onClick = onOpenAi) {
                                Text(if (isThai) "ถามหมอรถ AI" else "Ask AI Mechanic")
                            }
                            TextButton(onClick = { vm.disconnect() }) {
                                Text(if (isThai) "ตัดการเชื่อมต่อ" else "Disconnect", color = MorRotColors.RedCritical)
                            }
                        }
                    }
                }
            }
        }

        item {
            val rpm = readings[0x0C]
            val speed = readings[0x0D]
            val coolant = readings[0x05]
            val ecuVolt = readings[0x42]
            val adapterVolt = (connState as? ConnectionState.Connected)?.adapterInfo?.adapterSupplyVoltage

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularArcGauge(
                        title = if (isThai) "รอบเครื่อง (RPM)" else "Engine RPM",
                        value = rpm?.value,
                        unit = "rpm",
                        minValue = 0.0,
                        maxValue = 7000.0,
                        quality = rpm?.quality ?: DataQuality.UNAVAILABLE,
                        modifier = Modifier.weight(1f)
                    )
                    CircularArcGauge(
                        title = if (isThai) "ความเร็วรถ" else "Vehicle Speed",
                        value = speed?.value,
                        unit = "km/h",
                        minValue = 0.0,
                        maxValue = 220.0,
                        quality = speed?.quality ?: DataQuality.UNAVAILABLE,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    CircularArcGauge(
                        title = if (isThai) "น้ำหล่อเย็น" else "Coolant Temp",
                        value = coolant?.value,
                        unit = "°C",
                        minValue = 0.0,
                        maxValue = 130.0,
                        quality = coolant?.quality ?: DataQuality.UNAVAILABLE,
                        accentColor = MorRotColors.GreenNormal,
                        modifier = Modifier.weight(1f)
                    )
                    CircularArcGauge(
                        title = if (isThai) "ไฟกล่อง ECU" else "ECU Voltage",
                        value = ecuVolt?.value ?: adapterVolt,
                        unit = if (ecuVolt?.value != null) "V (ECU)" else "V (Adapter)",
                        minValue = 10.0,
                        maxValue = 16.0,
                        quality = if (ecuVolt?.value != null || adapterVolt != null) DataQuality.VALID else DataQuality.UNAVAILABLE,
                        accentColor = MorRotColors.CyanAccent,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isThai) "สรุปการตรวจเช็ค" else "Diagnostic Summary",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isThai) "โค้ดปัญหาที่พบ: ${dtcs.size} รายการ" else "Active DTCs: ${dtcs.size}",
                        color = if (dtcs.isEmpty()) MorRotColors.GreenNormal else MorRotColors.RedCritical,
                        fontWeight = FontWeight.SemiBold
                    )
                    val topFinding = findings.firstOrNull { it.status != FindingStatus.NORMAL } ?: findings.firstOrNull()
                    if (topFinding != null) {
                        Text(
                            text = if (isThai) topFinding.titleTh else topFinding.titleEn,
                            color = MorRotColors.TextSecondary,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LiveDataTab(vm: MainViewModel, isThai: Boolean, unitSystem: UnitSystem) {
    val readings by vm.liveReadings.collectAsState()
    val charts by vm.chartHistory.collectAsState()
    val supported by vm.supportedPids.collectAsState()

    val displayPids = remember(supported) {
        if (supported.isEmpty()) PidRegistry.definitions.keys.toList()
        else PidRegistry.definitions.keys.filter { it in supported }
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(165.dp),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        items(displayPids) { pid ->
            val def = PidRegistry.get(pid) ?: return@items
            val reading = readings[pid]
            val rawVal = reading?.value
            val converted = if (rawVal != null) UnitConverter.convert(rawVal, def.metricUnit, unitSystem) else (null to def.metricUnit)

            Card(
                colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface),
                shape = RoundedCornerShape(14.dp)
            ) {
                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = if (isThai) def.nameTh else def.nameEn,
                        style = MaterialTheme.typography.labelLarge,
                        color = MorRotColors.TextPrimary,
                        maxLines = 1
                    )
                    val valText = when (reading?.quality) {
                        DataQuality.VALID -> "${"%.1f".format(converted.first)} ${converted.second}"
                        DataQuality.UNSUPPORTED -> if (isThai) "ไม่รองรับ" else "Unsupported"
                        DataQuality.INVALID -> if (isThai) "ข้อมูลผิดพลาด" else "Invalid"
                        else -> "--"
                    }
                    Text(
                        text = valText,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MorRotColors.CyanAccent
                    )
                    MiniSparklineChart(points = charts[pid].orEmpty())
                    if (reading?.min != null && reading.max != null) {
                        Text(
                            text = "Min ${"%.1f".format(reading.min)} | Max ${"%.1f".format(reading.max)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MorRotColors.TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DiagnosticsTab(
    vm: MainViewModel,
    isThai: Boolean,
    onOpenAi: () -> Unit,
    onRequestClearDtc: () -> Unit,
    onExportJson: () -> Unit
) {
    val dtcs by vm.dtcs.collectAsState()
    val findings by vm.findings.collectAsState()
    val freeze by vm.freezeFrame.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = { vm.scanDtcs() }, modifier = Modifier.weight(1f)) {
                    Text(if (isThai) "สแกนโค้ด" else "Scan DTCs")
                }
                OutlinedButton(onClick = onOpenAi, modifier = Modifier.weight(1f)) {
                    Text(if (isThai) "คำอธิบาย AI" else "AI Explain")
                }
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onExportJson, modifier = Modifier.weight(1f)) {
                    Text(if (isThai) "ส่งออก JSON" else "Export JSON")
                }
                Button(
                    onClick = onRequestClearDtc,
                    colors = ButtonDefaults.buttonColors(containerColor = MorRotColors.RedCritical),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(if (isThai) "ล้างโค้ด (Mode 04)" else "Clear DTCs")
                }
            }
        }

        if (dtcs.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                    Text(
                        text = if (isThai) "ไม่พบโค้ดปัญหา (Stored / Pending / Permanent)" else "No DTCs found",
                        modifier = Modifier.padding(16.dp),
                        color = MorRotColors.GreenNormal
                    )
                }
            }
        } else {
            items(dtcs) { dtc ->
                val info = OfflineDtcCatalog.describeOrUnknown(dtc.code)
                Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(dtc.code, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = MorRotColors.RedCritical)
                            StatusBadge(
                                label = if (isThai) dtc.category.labelTh else dtc.category.labelEn,
                                color = MorRotColors.AmberCaution
                            )
                        }
                        Text(if (isThai) info.titleTh else info.titleEn, fontWeight = FontWeight.SemiBold)
                        Text(
                            text = (if (isThai) info.recommendedChecksTh else info.recommendedChecksEn).joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall,
                            color = MorRotColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (freeze != null && freeze!!.readings.isNotEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                    Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(if (isThai) "ข้อมูล Freeze Frame" else "Freeze Frame Snapshot", fontWeight = FontWeight.Bold, color = MorRotColors.CyanAccent)
                        freeze!!.readings.values.forEach { r ->
                            Text("${if (isThai) r.nameTh else r.nameEn}: ${r.value?.let { "%.1f".format(it) } ?: "--"} ${r.unit}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = if (isThai) "การวิเคราะห์ด้วยกฎอัจฉริยะ (ออฟไลน์)" else "Offline Smart Rule Diagnostics",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
        }

        items(findings) { f ->
            val color = when (f.status) {
                FindingStatus.NORMAL -> MorRotColors.GreenNormal
                FindingStatus.CAUTION -> MorRotColors.AmberCaution
                FindingStatus.WARNING, FindingStatus.CRITICAL -> MorRotColors.RedCritical
                FindingStatus.INSUFFICIENT_DATA -> MorRotColors.TextSecondary
            }
            Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(if (isThai) f.titleTh else f.titleEn, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                        StatusBadge(label = if (isThai) f.status.labelTh else f.status.labelEn, color = color)
                    }
                    Text((if (isThai) f.supportingEvidenceTh else f.supportingEvidenceEn).joinToString("\n"), style = MaterialTheme.typography.bodySmall)
                    Text(
                        text = if (isThai) "ข้อจำกัด: ${f.limitationsTh}" else "Limitation: ${f.limitationsEn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MorRotColors.TextSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun GarageTab(
    vm: MainViewModel,
    isThai: Boolean,
    onAddVehicle: () -> Unit,
    onExportCsv: () -> Unit
) {
    val vehicles by vm.vehicles.collectAsState()
    val trips by vm.tripSessions.collectAsState()
    val isRecording by vm.isRecording.collectAsState()

    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = onAddVehicle, modifier = Modifier.weight(1f)) {
                    Text(if (isThai) "+ เพิ่มรถ" else "+ Add Vehicle")
                }
                Button(
                    onClick = { vm.toggleRecording() },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isRecording) MorRotColors.RedCritical else MorRotColors.CyanDim
                    ),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        if (isRecording) (if (isThai) "หยุดบันทึกทริป" else "Stop Trip")
                        else (if (isThai) "บันทึก Black Box" else "Record Trip")
                    )
                }
            }
        }

        items(vehicles) { v ->
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = if (v.isActive) MorRotColors.NavyElevated else MorRotColors.NavySurface
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { vm.selectActiveVehicle(v.id) }
            ) {
                Column(Modifier.padding(14.dp)) {
                    Text("${v.nickname} (${v.manufacturer} ${v.model} ${v.year})", fontWeight = FontWeight.Bold)
                    Text("${v.engineType} • ${v.fuelType} • ${v.odometerKm} km", style = MaterialTheme.typography.bodySmall, color = MorRotColors.TextSecondary)
                }
            }
        }

        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(if (isThai) "ประวัติทริป (${trips.size})" else "Trip History (${trips.size})", fontWeight = FontWeight.Bold)
                TextButton(onClick = onExportCsv) {
                    Text(if (isThai) "ส่งออก CSV" else "Export CSV")
                }
            }
        }

        items(trips) { t ->
            Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                Column(Modifier.padding(12.dp)) {
                    Text("Trip #${t.id} • ${t.durationSec}s • ${t.sampleCount} samples", fontWeight = FontWeight.SemiBold)
                    Text("Max Speed: ${t.maxSpeedKmh?.let { "%.0f km/h".format(it) } ?: "--"} • DTC Events: ${t.dtcEventCount}", style = MaterialTheme.typography.bodySmall, color = MorRotColors.TextSecondary)
                }
            }
        }
    }
}

@Composable
private fun SettingsTab(
    vm: MainViewModel,
    isThai: Boolean,
    unitSystem: UnitSystem,
    scenario: DemoScenario,
    onOpenConnect: () -> Unit
) {
    LazyColumn(
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(if (isThai) "ภาษา (Language)" else "Language", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.setLanguage(AppLanguage.THAI) }) { Text("ไทย") }
                        OutlinedButton(onClick = { vm.setLanguage(AppLanguage.ENGLISH) }) { Text("English") }
                    }
                    Text(if (isThai) "หน่วยวัด (Units)" else "Unit System", fontWeight = FontWeight.Bold)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(onClick = { vm.setUnitSystem(UnitSystem.METRIC) }) { Text("Metric (°C, km/h)") }
                        OutlinedButton(onClick = { vm.setUnitSystem(UnitSystem.IMPERIAL) }) { Text("Imperial (°F, mph)") }
                    }
                }
            }
        }

        item {
            Card(colors = CardDefaults.cardColors(containerColor = MorRotColors.NavySurface)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (isThai) "เลือกสถานการณ์จำลอง (Demo Scenarios)" else "Demo Scenarios", fontWeight = FontWeight.Bold)
                    DemoScenario.entries.forEach { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    if (item == scenario) MorRotColors.CyanAccent.copy(alpha = 0.16f) else Color.Transparent,
                                    RoundedCornerShape(8.dp)
                                )
                                .clickable {
                                    vm.setDemoScenario(item)
                                    vm.startDemoMode(item)
                                }
                                .padding(8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(if (isThai) item.labelTh else item.labelEn)
                            if (item == scenario) Text("Active", color = MorRotColors.CyanAccent)
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(onClick = onOpenConnect, modifier = Modifier.fillMaxWidth()) {
                Text(if (isThai) "ตั้งค่าการเชื่อมต่อ Bluetooth / Wi-Fi / ESP32" else "Connection Settings (BT / Wi-Fi / ESP32)")
            }
        }
    }
}

@Composable
private fun ConnectionDialog(
    vm: MainViewModel,
    isThai: Boolean,
    onRequestPermissions: () -> Unit,
    onDismiss: () -> Unit
) {
    val devices by vm.discoveredDevices.collectAsState()
    var wifiHost by remember { mutableStateOf("192.168.0.10") }

    LaunchedEffect(Unit) {
        if (vm.discoveryManager.hasAllPermissions()) {
            vm.refreshPairedDevices()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isThai) "เลือกอุปกรณ์ OBD-II" else "Select OBD-II Device") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(onClick = {
                    vm.startDemoMode()
                    onDismiss()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isThai) "ใช้โหมดจำลอง (Demo Mode)" else "Use Demo Simulator")
                }

                if (!vm.discoveryManager.hasAllPermissions()) {
                    OutlinedButton(onClick = onRequestPermissions, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isThai) "อนุญาตสิทธิ์ Bluetooth" else "Grant Bluetooth Permissions")
                    }
                } else {
                    OutlinedButton(onClick = { vm.startBleScan() }, modifier = Modifier.fillMaxWidth()) {
                        Text(if (isThai) "สแกน BLE / ESP32" else "Scan BLE / ESP32")
                    }
                }

                devices.take(6).forEach { dev ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .border(1.dp, MorRotColors.Divider, RoundedCornerShape(8.dp))
                            .clickable {
                                vm.connectBluetoothDevice(dev)
                                onDismiss()
                            }
                            .padding(8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column {
                            Text(dev.name, fontWeight = FontWeight.SemiBold)
                            Text("${dev.transportType.name} • ${dev.address}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                OutlinedTextField(
                    value = wifiHost,
                    onValueChange = { wifiHost = it },
                    label = { Text("Wi-Fi IP (35000)") },
                    singleLine = true
                )
                OutlinedButton(onClick = {
                    vm.connectWifiAdapter(wifiHost, 35000)
                    onDismiss()
                }, modifier = Modifier.fillMaxWidth()) {
                    Text("Connect Wi-Fi TCP")
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isThai) "ปิด" else "Close") }
        }
    )
}

@Composable
private fun AiMechanicDialog(vm: MainViewModel, isThai: Boolean, onDismiss: () -> Unit) {
    val aiResp by vm.aiResponse.collectAsState()
    var symptoms by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isThai) "หมอรถ AI (ผู้ช่วยวิเคราะห์)" else "MorRot AI Mechanic") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = symptoms,
                    onValueChange = { symptoms = it },
                    label = { Text(if (isThai) "อาการที่พบ (เช่น สั่นตอนเดินเบา)" else "Describe symptoms") }
                )
                Button(onClick = { vm.askAiMechanic(symptoms) }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (isThai) "วิเคราะห์อาการ (ออฟไลน์)" else "Analyze (Offline)")
                }
                aiResp?.let { r ->
                    Text(r.providerLabel, style = MaterialTheme.typography.labelSmall, color = MorRotColors.CyanAccent)
                    Text(if (isThai) r.summaryTh else r.summaryEn, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        text = r.safeInspectionStepsTh.joinToString("\n• ", prefix = "• "),
                        style = MaterialTheme.typography.bodySmall
                    )
                    Text(r.limitationsTh, style = MaterialTheme.typography.labelSmall, color = MorRotColors.TextSecondary)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(if (isThai) "ปิด" else "Close") }
        }
    )
}

@Composable
private fun ClearDtcConfirmDialog(isThai: Boolean, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isThai) "ยืนยันการล้างโค้ดปัญหา (Mode 04)" else "Confirm Clear DTCs (Mode 04)") },
        text = {
            Text(
                if (isThai) {
                    "คำเตือน:\n1. รถต้องจอดสนิท (0 กม./ชม.) และเปิดสวิตช์ ON (ดับเครื่องยนต์)\n2. การล้างโค้ดจะรีเซ็ตสถานะความพร้อมมลพิษ (Emissions Readiness Monitors)\n3. ระบบจะบันทึกรายงานก่อนล้างให้อัตโนมัติ\n4. โค้ดถาวร (Permanent 0A) จะไม่ถูกลบจนกว่าปัญหาจะหายจริง"
                } else {
                    "Warning: Vehicle must be stationary (0 km/h). Clearing DTCs resets emissions readiness monitors and does not bypass Mode 0A permanent codes."
                }
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MorRotColors.RedCritical)
            ) {
                Text(if (isThai) "ยืนยันล้างโค้ด" else "Confirm Clear")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isThai) "ยกเลิก" else "Cancel") }
        }
    )
}

@Composable
private fun AddVehicleDialog(
    isThai: Boolean,
    onSave: (String, String, String, Int, String, String, Int) -> Unit,
    onDismiss: () -> Unit
) {
    var nick by remember { mutableStateOf("") }
    var make by remember { mutableStateOf("Honda") }
    var model by remember { mutableStateOf("Civic") }
    var year by remember { mutableStateOf("2021") }
    var odo by remember { mutableStateOf("45000") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isThai) "เพิ่มโปรไฟล์รถ" else "Add Vehicle Profile") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedTextField(value = nick, onValueChange = { nick = it }, label = { Text(if (isThai) "ชื่อเรียก" else "Nickname") })
                OutlinedTextField(value = make, onValueChange = { make = it }, label = { Text(if (isThai) "ยี่ห้อ" else "Make") })
                OutlinedTextField(value = model, onValueChange = { model = it }, label = { Text(if (isThai) "รุ่น" else "Model") })
                OutlinedTextField(value = year, onValueChange = { year = it }, label = { Text(if (isThai) "ปี" else "Year") })
                OutlinedTextField(value = odo, onValueChange = { odo = it }, label = { Text(if (isThai) "เลขไมล์ (กม.)" else "Odometer (km)") })
            }
        },
        confirmButton = {
            Button(onClick = {
                onSave(
                    nick.ifBlank { "$make $model" },
                    make,
                    model,
                    year.toIntOrNull() ?: 2020,
                    "Standard",
                    "Gasoline",
                    odo.toIntOrNull() ?: 0
                )
            }) {
                Text(if (isThai) "บันทึก" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(if (isThai) "ยกเลิก" else "Cancel") }
        }
    )
}
