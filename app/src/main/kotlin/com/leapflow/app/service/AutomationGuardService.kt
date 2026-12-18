package com.leapflow.app.service

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.bluetooth.BluetoothDevice
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.leapflow.app.MainAppActivity
import com.leapflow.app.R
import com.leapflow.app.core.data.LeapFlowStore
import com.leapflow.app.core.engine.ConstraintEvaluator
import com.leapflow.app.core.model.AppMode
import com.leapflow.app.core.model.TriggerConfig
import com.leapflow.app.core.model.Workflow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * 全自动守护形态前台服务（M4）：
 * 仅在 AppMode.AUTO_GUARD 下存活，实时监听蓝牙、Wi-Fi、充电与定时规则；
 * 切回 MANUAL_ONLY 时立即注销全部监听器并销毁服务，做到真正零后台。
 */
class AutomationGuardService : Service() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val lastTriggeredMap = ConcurrentHashMap<String, Long>()
    private val firedScheduleKeys = ConcurrentHashMap.newKeySet<String>()
    private val activeWifiSsids = ConcurrentHashMap<Network, String>()

    private var connectivityManager: ConnectivityManager? = null
    private var wifiCallback: ConnectivityManager.NetworkCallback? = null
    private var receiverRegistered = false

    private val eventReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val action = intent.action ?: return
            serviceScope.launch {
                LeapFlowStore.awaitInitialized(applicationContext)
                if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) return@launch
                when (action) {
                    BluetoothDevice.ACTION_ACL_CONNECTED -> handleBluetoothEvent(intent, connected = true)
                    BluetoothDevice.ACTION_ACL_DISCONNECTED -> handleBluetoothEvent(intent, connected = false)
                    Intent.ACTION_POWER_CONNECTED -> handleBatteryEvent(charging = true)
                    Intent.ACTION_POWER_DISCONNECTED -> handleBatteryEvent(charging = false)
                }
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        _isRunning.value = true
        LeapFlowStore.initialize(applicationContext)
        ensureChannel()
        startForegroundSafe()
        registerSystemReceivers()
        registerWifiMonitor()
        startScheduleLoop()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        serviceScope.launch(Dispatchers.Main.immediate) {
            LeapFlowStore.awaitInitialized(applicationContext)
            if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) {
                stopSelf()
            } else {
                updateNotification()
            }
        }
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        _isRunning.value = false
        if (receiverRegistered) {
            runCatching { unregisterReceiver(eventReceiver) }
            receiverRegistered = false
        }
        wifiCallback?.let { cb ->
            runCatching { connectivityManager?.unregisterNetworkCallback(cb) }
        }
        wifiCallback = null
        activeWifiSsids.clear()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundSafe() {
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun updateNotification() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        nm.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val activeRules = LeapFlowStore.workflows.value.count { it.isAutomation && it.enabled }
        val openIntent = Intent(this, MainAppActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }
        val pi = PendingIntent.getActivity(
            this,
            0,
            openIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_leapflow)
            .setContentTitle("LeapFlow 全自动守护运行中")
            .setContentText("正在监听 $activeRules 条启用规则 · 切回轻量手动即零后台")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(pi)
            .build()
    }

    private fun ensureChannel() {
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            "全自动守护服务",
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "仅在开启全自动守护形态时显示，保障蓝牙/Wi-Fi/定时规则稳定触发"
            setShowBadge(false)
        }
        nm.createNotificationChannel(channel)
    }

    private fun registerSystemReceivers() {
        val filter = IntentFilter().apply {
            addAction(BluetoothDevice.ACTION_ACL_CONNECTED)
            addAction(BluetoothDevice.ACTION_ACL_DISCONNECTED)
            addAction(Intent.ACTION_POWER_CONNECTED)
            addAction(Intent.ACTION_POWER_DISCONNECTED)
        }
        // 使用 RECEIVER_NOT_EXPORTED：仍可正常接收系统广播，同时阻止第三方应用伪造广播触发自动化
        ContextCompat.registerReceiver(this, eventReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        receiverRegistered = true
    }

    private fun registerWifiMonitor() {
        val cm = getSystemService(CONNECTIVITY_SERVICE) as ConnectivityManager
        connectivityManager = cm
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        val cb = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            object : ConnectivityManager.NetworkCallback(FLAG_INCLUDE_LOCATION_INFO) {
                override fun onAvailable(network: Network) = onWifiConnected(network, null)
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    onWifiCapabilities(network, caps)
                override fun onLost(network: Network) = onWifiLost(network)
            }
        } else {
            object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) = onWifiConnected(network, null)
                override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) =
                    onWifiCapabilities(network, caps)
                override fun onLost(network: Network) = onWifiLost(network)
            }
        }
        wifiCallback = cb
        runCatching { cm.registerNetworkCallback(request, cb) }
    }

    private fun onWifiConnected(network: Network, caps: NetworkCapabilities?) {
        val ssid = extractSsid(caps).ifBlank { currentWifiSsid() }
        if (ssid.isNotBlank()) activeWifiSsids[network] = ssid
        serviceScope.launch {
            LeapFlowStore.awaitInitialized(applicationContext)
            if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) return@launch
            handleWifiEvent(connected = true, knownSsid = ssid)
        }
    }

    private fun onWifiCapabilities(network: Network, caps: NetworkCapabilities) {
        val ssid = extractSsid(caps).ifBlank { currentWifiSsid() }
        if (ssid.isNotBlank()) {
            val prev = activeWifiSsids.put(network, ssid)
            // 若首次 onAvailable 时 SSID 尚未就绪，在 capabilities 就绪后补做一次指定 SSID 匹配
            if (prev.isNullOrBlank()) {
                serviceScope.launch {
                    LeapFlowStore.awaitInitialized(applicationContext)
                    if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) return@launch
                    handleWifiEvent(connected = true, knownSsid = ssid)
                }
            }
        }
    }

    private fun onWifiLost(network: Network) {
        val lastSsid = activeWifiSsids.remove(network).orEmpty()
        serviceScope.launch {
            LeapFlowStore.awaitInitialized(applicationContext)
            if (LeapFlowStore.appMode.value != AppMode.AUTO_GUARD) return@launch
            handleWifiEvent(connected = false, knownSsid = lastSsid)
        }
    }

    private fun extractSsid(caps: NetworkCapabilities?): String {
        val wifiInfo = caps?.transportInfo as? WifiInfo ?: return ""
        val raw = runCatching { wifiInfo.ssid?.trim('"').orEmpty() }.getOrDefault("")
        return if (raw.equals("<unknown ssid>", ignoreCase = true)) "" else raw
    }

    private fun startScheduleLoop() {
        serviceScope.launch {
            LeapFlowStore.awaitInitialized(applicationContext)
            while (isActive) {
                if (LeapFlowStore.appMode.value == AppMode.AUTO_GUARD) {
                    checkScheduleTriggers()
                }
                delay(20_000L)
            }
        }
    }

    private fun handleBluetoothEvent(intent: Intent, connected: Boolean) {
        val device: BluetoothDevice? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
        val deviceName = resolveBluetoothName(device)
        val candidates = enabledAutomations()
        for (wf in candidates) {
            val matched = wf.triggers.filterIsInstance<TriggerConfig.Bluetooth>().any { trig ->
                trig.onConnect == connected && (
                    trig.deviceName.isBlank() ||
                        trig.deviceName == "*" ||
                        trig.deviceName == "任意" ||
                        (deviceName.isNotBlank() && deviceName.contains(trig.deviceName, ignoreCase = true))
                    )
            }
            if (matched) {
                val verb = if (connected) "连上蓝牙" else "断开蓝牙"
                fireIfAllowed(wf, "自动触发 · $verb $deviceName".trim())
            }
        }
    }

    private fun resolveBluetoothName(device: BluetoothDevice?): String {
        if (device == null) return ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val granted = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.BLUETOOTH_CONNECT
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return ""
        }
        return runCatching { device.name.orEmpty() }.getOrDefault("")
    }

    private fun handleWifiEvent(connected: Boolean, knownSsid: String) {
        val ssid = knownSsid.ifBlank { if (connected) currentWifiSsid() else "" }
        val candidates = enabledAutomations()
        for (wf in candidates) {
            val matched = wf.triggers.filterIsInstance<TriggerConfig.Wifi>().any { trig ->
                trig.onConnect == connected && (
                    trig.ssid.isBlank() ||
                        trig.ssid == "*" ||
                        trig.ssid == "任意" ||
                        (ssid.isNotBlank() && ssid.contains(trig.ssid, ignoreCase = true))
                    )
            }
            if (matched) {
                val verb = if (connected) "连上 Wi-Fi" else "断开 Wi-Fi"
                fireIfAllowed(wf, "自动触发 · $verb $ssid".trim())
            }
        }
    }

    @Suppress("DEPRECATION")
    private fun currentWifiSsid(): String = runCatching {
        val wm = applicationContext.getSystemService(WIFI_SERVICE) as? WifiManager
        val raw = wm?.connectionInfo?.ssid?.trim('"').orEmpty()
        if (raw.equals("<unknown ssid>", ignoreCase = true)) "" else raw
    }.getOrDefault("")

    private fun handleBatteryEvent(charging: Boolean) {
        val candidates = enabledAutomations()
        for (wf in candidates) {
            val matched = wf.triggers.filterIsInstance<TriggerConfig.Battery>().any { trig ->
                val desc = trig.description
                val wantsDisconnect = desc.contains("断开") || desc.contains("拔出") || desc.contains("停止")
                if (charging) !wantsDisconnect else wantsDisconnect
            }
            if (matched) {
                val label = if (charging) "开始充电" else "断开充电"
                fireIfAllowed(wf, "自动触发 · $label")
            }
        }
    }

    private fun checkScheduleTriggers() {
        val cal = Calendar.getInstance()
        val hhmm = SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date())
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date())
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val isWeekend = dayOfWeek == Calendar.SATURDAY || dayOfWeek == Calendar.SUNDAY

        // 清理非当日的去重记录，防止长周期驻留内存持续增长
        firedScheduleKeys.removeIf { !it.contains("_${dayKey}_") }

        for (wf in enabledAutomations()) {
            val matched = wf.triggers.filterIsInstance<TriggerConfig.Schedule>().any { trig ->
                val timeHit = trig.timeText.trim() == hhmm
                val dayHit = when {
                    trig.repeatLabel.contains("工作日") -> !isWeekend
                    trig.repeatLabel.contains("周末") -> isWeekend
                    else -> true
                }
                timeHit && dayHit
            }
            if (matched) {
                val dedupKey = "${wf.id}_${dayKey}_$hhmm"
                if (firedScheduleKeys.add(dedupKey)) {
                    fireIfAllowed(wf, "自动触发 · 定时 $hhmm")
                }
            }
        }
    }

    private fun enabledAutomations(): List<Workflow> =
        LeapFlowStore.workflows.value.filter { it.isAutomation && it.enabled }

    private fun fireIfAllowed(workflow: Workflow, source: String) {
        val now = System.currentTimeMillis()
        val prev = lastTriggeredMap[workflow.id] ?: 0L
        if (now - prev < 5_000L) return
        if (!ConstraintEvaluator.matchesAll(this, workflow.constraints)) return
        lastTriggeredMap[workflow.id] = now
        LeapFlowStore.launchWorkflow(
            context = applicationContext,
            workflow = workflow,
            source = source,
            showToastOnResult = true
        )
    }

    companion object {
        private const val CHANNEL_ID = "leapflow_auto_guard"
        private const val NOTIFICATION_ID = 10042

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()
    }
}
