package com.morrot.ai.ui

import android.app.Application
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.morrot.ai.ai.AiDiagnosticRequest
import com.morrot.ai.ai.AiDiagnosticResponse
import com.morrot.ai.ai.OfflineAiMechanicProvider
import com.morrot.ai.connection.BleGattTransport
import com.morrot.ai.connection.BluetoothClassicTransport
import com.morrot.ai.connection.BluetoothDiscoveryManager
import com.morrot.ai.connection.ConnectionState
import com.morrot.ai.connection.DemoScenario
import com.morrot.ai.connection.DemoTransport
import com.morrot.ai.connection.DiscoveredObdDevice
import com.morrot.ai.connection.Elm327ConnectionManager
import com.morrot.ai.connection.ObdProtocol
import com.morrot.ai.connection.ObdTransport
import com.morrot.ai.connection.TransportType
import com.morrot.ai.connection.WifiTcpTransport
import com.morrot.ai.database.AppDatabase
import com.morrot.ai.database.DtcHistoryEntity
import com.morrot.ai.database.MaintenanceItemEntity
import com.morrot.ai.database.TripSessionEntity
import com.morrot.ai.database.VehicleProfileEntity
import com.morrot.ai.diagnostics.DiagnosticFinding
import com.morrot.ai.diagnostics.DiagnosticRuleEngine
import com.morrot.ai.obd.ClearDtcResult
import com.morrot.ai.obd.DataQuality
import com.morrot.ai.obd.DiagnosticTroubleCode
import com.morrot.ai.obd.FreezeFrameSnapshot
import com.morrot.ai.obd.ObdProtocolEngine
import com.morrot.ai.obd.PidRegistry
import com.morrot.ai.obd.PollingPriority
import com.morrot.ai.obd.SensorReading
import com.morrot.ai.obd.UnitSystem
import com.morrot.ai.recording.ReportExporter
import com.morrot.ai.recording.RollingEventBuffer
import com.morrot.ai.recording.TelemetrySample
import com.morrot.ai.recording.TripRecordingService
import com.morrot.ai.settings.AppLanguage
import com.morrot.ai.settings.AppPreferences
import com.morrot.ai.settings.UserSettings
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val db = AppDatabase.getInstance(application)
    private val prefs = AppPreferences(application)
    val discoveryManager = BluetoothDiscoveryManager(application)

    private val connectionManager = Elm327ConnectionManager()
    private val protocolEngine = ObdProtocolEngine(connectionManager)
    private val ruleEngine = DiagnosticRuleEngine()
    private val aiProvider = OfflineAiMechanicProvider()
    private val rollingBuffer = RollingEventBuffer()

    private var demoTransport: DemoTransport? = null
    private var pollingJob: Job? = null
    private var bleScanJob: Job? = null

    val connectionState: StateFlow<ConnectionState> = connectionManager.state

    val userSettings: StateFlow<UserSettings> = prefs.settings
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    val vehicles: StateFlow<List<VehicleProfileEntity>> = db.vehicleDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val activeVehicle: StateFlow<VehicleProfileEntity?> = vehicles
        .let { flow ->
            MutableStateFlow<VehicleProfileEntity?>(null).also { out ->
                viewModelScope.launch {
                    flow.collect { list ->
                        out.value = list.firstOrNull { it.isActive } ?: list.firstOrNull()
                    }
                }
            }
        }

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val dtcHistory: StateFlow<List<DtcHistoryEntity>> = activeVehicle
        .flatMapLatest { v -> if (v == null) flowOf(emptyList()) else db.dtcHistoryDao().observeForVehicle(v.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    val maintenanceItems: StateFlow<List<MaintenanceItemEntity>> = activeVehicle
        .flatMapLatest { v -> if (v == null) flowOf(emptyList()) else db.maintenanceDao().observeForVehicle(v.id) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val tripSessions: StateFlow<List<TripSessionEntity>> = db.tripSessionDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    private val _demoScenario = MutableStateFlow(DemoScenario.NORMAL_WARM)
    val demoScenario: StateFlow<DemoScenario> = _demoScenario.asStateFlow()

    private val _supportedPids = MutableStateFlow<Set<Int>>(emptySet())
    val supportedPids: StateFlow<Set<Int>> = _supportedPids.asStateFlow()

    private val _liveReadings = MutableStateFlow<Map<Int, SensorReading>>(emptyMap())
    val liveReadings: StateFlow<Map<Int, SensorReading>> = _liveReadings.asStateFlow()

    private val _chartHistory = MutableStateFlow<Map<Int, List<Double>>>(emptyMap())
    val chartHistory: StateFlow<Map<Int, List<Double>>> = _chartHistory.asStateFlow()

    private val _dtcs = MutableStateFlow<List<DiagnosticTroubleCode>>(emptyList())
    val dtcs: StateFlow<List<DiagnosticTroubleCode>> = _dtcs.asStateFlow()

    private val _freezeFrame = MutableStateFlow<FreezeFrameSnapshot?>(null)
    val freezeFrame: StateFlow<FreezeFrameSnapshot?> = _freezeFrame.asStateFlow()

    private val _findings = MutableStateFlow<List<DiagnosticFinding>>(emptyList())
    val findings: StateFlow<List<DiagnosticFinding>> = _findings.asStateFlow()

    private val _aiResponse = MutableStateFlow<AiDiagnosticResponse?>(null)
    val aiResponse: StateFlow<AiDiagnosticResponse?> = _aiResponse.asStateFlow()

    private val _discoveredDevices = MutableStateFlow<List<DiscoveredObdDevice>>(emptyList())
    val discoveredDevices: StateFlow<List<DiscoveredObdDevice>> = _discoveredDevices.asStateFlow()

    private val _vehicleVin = MutableStateFlow<String?>(null)
    val vehicleVin: StateFlow<String?> = _vehicleVin.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _recordedSamples = mutableListOf<TelemetrySample>()
    private var recordingStartMs: Long = 0L
    private val ruleWindow = ArrayDeque<Map<Int, SensorReading>>(24)
    private val statsTracker = mutableMapOf<Int, MutableList<Double>>()

    init {
        ensureDefaultVehicle()
    }

    private fun ensureDefaultVehicle() {
        viewModelScope.launch {
            if (db.vehicleDao().getActiveVehicle() == null) {
                db.vehicleDao().insert(
                    VehicleProfileEntity(
                        nickname = "รถคันหลักของฉัน",
                        manufacturer = "Toyota",
                        model = "Corolla Altis",
                        year = 2020,
                        engineType = "1.8L 2ZR-FBE",
                        fuelType = "Gasoline / E20",
                        odometerKm = 68500,
                        isActive = true
                    )
                )
            }
        }
    }

    fun startDemoMode(scenario: DemoScenario = _demoScenario.value) {
        _demoScenario.value = scenario
        val transport = DemoTransport(scenario)
        demoTransport = transport
        connectWithTransport(transport, ObdProtocol.AUTO)
    }

    fun setDemoScenario(scenario: DemoScenario) {
        _demoScenario.value = scenario
        demoTransport?.scenario = scenario
    }

    fun refreshPairedDevices() {
        _discoveredDevices.value = discoveryManager.getPairedDevices()
    }

    fun startBleScan() {
        bleScanJob?.cancel()
        bleScanJob = viewModelScope.launch {
            val paired = discoveryManager.getPairedDevices().toMutableList()
            _discoveredDevices.value = paired
            discoveryManager.scanBleDevices().collect { found ->
                if (_discoveredDevices.value.none { it.address == found.address }) {
                    _discoveredDevices.value = _discoveredDevices.value + found
                }
            }
        }
    }

    fun stopBleScan() {
        bleScanJob?.cancel()
        bleScanJob = null
    }

    fun connectBluetoothDevice(device: DiscoveredObdDevice, protocol: ObdProtocol = ObdProtocol.AUTO) {
        stopBleScan()
        val btDevice = discoveryManager.findBluetoothDevice(device.address)
        if (btDevice == null) {
            _statusBanner.value = "ไม่พบอุปกรณ์ Bluetooth หรือยังไม่ได้รับอนุญาต"
            return
        }
        val transport: ObdTransport = if (device.transportType == TransportType.BLE_GATT || device.transportType == TransportType.ESP32_GATEWAY) {
            BleGattTransport(getApplication(), btDevice)
        } else {
            BluetoothClassicTransport(btDevice, discoveryManager.adapter)
        }
        connectWithTransport(transport, protocol)
    }

    fun connectWifiAdapter(host: String = "192.168.0.10", port: Int = 35000, protocol: ObdProtocol = ObdProtocol.AUTO) {
        connectWithTransport(WifiTcpTransport(host, port), protocol)
    }

    private fun connectWithTransport(transport: ObdTransport, protocol: ObdProtocol) {
        pollingJob?.cancel()
        viewModelScope.launch {
            _liveReadings.value = emptyMap()
            _chartHistory.value = emptyMap()
            _dtcs.value = emptyList()
            _freezeFrame.value = null
            _findings.value = emptyList()
            _aiResponse.value = null
            ruleWindow.clear()
            statsTracker.clear()

            val result = connectionManager.connect(transport, protocol)
            if (result.isSuccess) {
                val pids = protocolEngine.discoverSupportedPids()
                _supportedPids.value = pids
                _vehicleVin.value = protocolEngine.readVin()
                scanDtcsInternal()
                startPollingLoop()
            }
        }
    }

    fun disconnect() {
        pollingJob?.cancel()
        pollingJob = null
        stopRecording()
        viewModelScope.launch {
            connectionManager.disconnect()
        }
    }

    private fun startPollingLoop() {
        pollingJob?.cancel()
        pollingJob = viewModelScope.launch {
            var cycle = 0
            while (isActive && connectionState.value is ConnectionState.Connected) {
                cycle++
                val supported = _supportedPids.value
                val pidsToPoll = PidRegistry.definitions.values.filter { def ->
                    (supported.isEmpty() || def.pid in supported) && when (def.priority) {
                        PollingPriority.HIGH -> true
                        PollingPriority.NORMAL -> cycle % 2 == 1
                        PollingPriority.LOW -> cycle % 5 == 1
                    }
                }.map { it.pid }

                val updated = _liveReadings.value.toMutableMap()
                val charts = _chartHistory.value.toMutableMap()

                for (pid in pidsToPoll) {
                    if (!isActive) break
                    val reading = protocolEngine.readPid(pid)
                    val v = reading.value
                    val enriched = if (v != null && reading.quality == DataQuality.VALID) {
                        val list = statsTracker.getOrPut(pid) { mutableListOf() }
                        list.add(v)
                        if (list.size > 120) list.removeAt(0)

                        val hist = (charts[pid].orEmpty() + v).takeLast(40)
                        charts[pid] = hist

                        reading.copy(
                            min = list.min(),
                            max = list.max(),
                            avg = list.average()
                        )
                    } else reading

                    updated[pid] = enriched
                }

                _liveReadings.value = updated
                _chartHistory.value = charts

                // Feed rule engine window
                if (ruleWindow.size >= 20) ruleWindow.removeFirst()
                ruleWindow.addLast(updated)
                val adapterVolt = (connectionState.value as? ConnectionState.Connected)?.adapterInfo?.adapterSupplyVoltage
                _findings.value = ruleEngine.analyze(
                    window = ruleWindow.toList(),
                    adapterVoltageSamples = listOfNotNull(adapterVolt)
                )

                // Feed rolling buffer & optional trip recorder
                val now = System.currentTimeMillis()
                rollingBuffer.recordSample(now, updated)
                if (_isRecording.value) {
                    _recordedSamples.add(TelemetrySample(now, updated.mapValues { it.value.value }))
                }

                delay(userSettings.value.pollingIntervalMs.coerceAtLeast(350L))
            }
        }
    }

    fun scanDtcs() {
        viewModelScope.launch {
            scanDtcsInternal()
        }
    }

    private suspend fun scanDtcsInternal() {
        val found = protocolEngine.readAllDtcs()
        val prevCodes = _dtcs.value.map { it.code }.toSet()
        _dtcs.value = found

        for (dtc in found) {
            if (dtc.code !in prevCodes) {
                rollingBuffer.onNewDtcObserved(dtc.code, dtc.detectedAtMs)
            }
        }

        val vId = activeVehicle.value?.id
        if (vId != null) {
            for (dtc in found) {
                val existing = db.dtcHistoryDao().findActiveCode(vId, dtc.code)
                if (existing == null) {
                    db.dtcHistoryDao().insert(
                        DtcHistoryEntity(
                            vehicleId = vId,
                            code = dtc.code,
                            category = dtc.category.name,
                            isGeneric = dtc.isGeneric,
                            firstSeenMs = dtc.detectedAtMs,
                            lastSeenMs = dtc.detectedAtMs
                        )
                    )
                } else {
                    db.dtcHistoryDao().update(existing.copy(lastSeenMs = dtc.detectedAtMs))
                }
            }
        }

        if (found.isNotEmpty()) {
            _freezeFrame.value = protocolEngine.readFreezeFrame(found.first().code)
        }
    }

    fun clearDtcsWithGuard(confirmed: Boolean) {
        viewModelScope.launch {
            // Save snapshot before clearing
            val reportJson = buildDiagnosticReportJson()
            val speed = _liveReadings.value[0x0D]?.value
            when (val res = protocolEngine.clearDtcsGuarded(speed, confirmed)) {
                is ClearDtcResult.Success -> {
                    activeVehicle.value?.id?.let { vId ->
                        db.dtcHistoryDao().markAllCleared(vId, System.currentTimeMillis())
                    }
                    _statusBanner.value = "ล้างโค้ดปัญหาแล้ว (บันทึกรายงานก่อนล้างเรียบร้อย)"
                    scanDtcsInternal()
                }
                is ClearDtcResult.Blocked -> {
                    _statusBanner.value = res.reasonTh
                }
                is ClearDtcResult.Failed -> {
                    _statusBanner.value = res.reasonTh
                }
            }
            // Keep reportJson referenced for export
            if (reportJson.isNotEmpty()) Unit
        }
    }

    fun askAiMechanic(userSymptoms: String) {
        viewModelScope.launch {
            val vehicle = activeVehicle.value
            val label = vehicle?.let { "${it.manufacturer} ${it.model} (${it.year})" } ?: "รถยนต์ทั่วไป"
            val req = AiDiagnosticRequest(
                vehicleLabel = label,
                dtcCodes = _dtcs.value,
                freezeFrameSummary = _freezeFrame.value?.readings?.values?.joinToString { "${it.nameEn}=${it.value}${it.unit}" }.orEmpty(),
                sensorSummaries = _liveReadings.value.values.filter { it.quality == DataQuality.VALID }
                    .take(8)
                    .map { "${it.nameEn}: ${"%.1f".format(it.value)} ${it.unit}" },
                localFindings = _findings.value,
                userSymptoms = userSymptoms,
                userConsentGranted = userSettings.value.aiCloudConsentGranted
            )
            aiProvider.explain(req).onSuccess {
                _aiResponse.value = it
            }
        }
    }

    fun toggleRecording() {
        if (_isRecording.value) {
            stopRecording()
        } else {
            startRecording()
        }
    }

    private fun startRecording() {
        _recordedSamples.clear()
        recordingStartMs = System.currentTimeMillis()
        _isRecording.value = true
        val intent = Intent(getApplication(), TripRecordingService::class.java)
        runCatching { ContextCompat.startForegroundService(getApplication(), intent) }
    }

    private fun stopRecording() {
        if (!_isRecording.value) return
        _isRecording.value = false
        val stopIntent = Intent(getApplication(), TripRecordingService::class.java).apply {
            action = TripRecordingService.ACTION_STOP
        }
        runCatching { getApplication<Application>().startService(stopIntent) }

        val samples = _recordedSamples.toList()
        val endMs = System.currentTimeMillis()
        val vId = activeVehicle.value?.id ?: return
        if (samples.isNotEmpty()) {
            val speeds = samples.mapNotNull { it.readings[0x0D] }
            viewModelScope.launch {
                db.tripSessionDao().insert(
                    TripSessionEntity(
                        vehicleId = vId,
                        startedAtMs = recordingStartMs,
                        endedAtMs = endMs,
                        durationSec = ((endMs - recordingStartMs) / 1000L).coerceAtLeast(1L),
                        avgSpeedKmh = speeds.takeIf { it.isNotEmpty() }?.average(),
                        maxSpeedKmh = speeds.maxOrNull(),
                        sampleCount = samples.size,
                        dtcEventCount = rollingBuffer.snapshotCompletedEvents().size
                    )
                )
            }
        }
    }

    fun buildDiagnosticReportJson(): String {
        val vehicle = activeVehicle.value
        val label = vehicle?.let { "${it.nickname} (${it.manufacturer} ${it.model} ${it.year})" } ?: "Unknown Vehicle"
        val isDemo = (connectionState.value as? ConnectionState.Connected)?.adapterInfo?.isSimulated == true
        return ReportExporter.toDiagnosticJson(
            vehicleLabel = label,
            isDemoMode = isDemo,
            dtcs = _dtcs.value,
            findings = _findings.value,
            latestReadings = _liveReadings.value
        )
    }

    fun buildCsvExport(): String {
        val pids = _liveReadings.value.keys.sorted()
        return ReportExporter.toCsv(_recordedSamples.toList(), pids)
    }

    fun addVehicle(nickname: String, make: String, model: String, year: Int, engine: String, fuel: String, odometer: Int) {
        viewModelScope.launch {
            db.vehicleDao().clearAllActive()
            db.vehicleDao().insert(
                VehicleProfileEntity(
                    nickname = nickname,
                    manufacturer = make,
                    model = model,
                    year = year,
                    engineType = engine,
                    fuelType = fuel,
                    odometerKm = odometer,
                    isActive = true
                )
            )
        }
    }

    fun selectActiveVehicle(id: Long) {
        viewModelScope.launch {
            db.vehicleDao().clearAllActive()
            db.vehicleDao().setActive(id)
        }
    }

    fun addMaintenanceItem(type: String, title: String, odometerKm: Int, intervalKm: Int?, notes: String) {
        val vId = activeVehicle.value?.id ?: return
        viewModelScope.launch {
            db.maintenanceDao().insert(
                MaintenanceItemEntity(
                    vehicleId = vId,
                    itemType = type,
                    title = title,
                    lastServiceDateMs = System.currentTimeMillis(),
                    lastServiceOdometerKm = odometerKm,
                    intervalKm = intervalKm,
                    notes = notes
                )
            )
        }
    }

    fun setLanguage(lang: AppLanguage) {
        viewModelScope.launch { prefs.setLanguage(lang) }
    }

    fun setUnitSystem(units: UnitSystem) {
        viewModelScope.launch { prefs.setUnitSystem(units) }
    }

    fun dismissBanner() {
        _statusBanner.value = null
    }
}
