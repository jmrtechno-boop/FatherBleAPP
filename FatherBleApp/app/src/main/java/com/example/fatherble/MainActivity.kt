package com.example.fatherble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.widget.Button
import android.widget.TextView
import androidx.activity.ComponentActivity
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import java.util.UUID

class MainActivity : ComponentActivity() {
    private lateinit var statusText: TextView
    private lateinit var lastMessageText: TextView
    private lateinit var connectButton: Button
    private lateinit var whatsappButton: Button
    private var scanner: BluetoothLeScanner? = null
    private var gatt: BluetoothGatt? = null
    private var lastAlert = "chiled out of Range"

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            if (device.name == FATHER_NAME) {
                stopScan()
                updateStatus("Connecting to $FATHER_NAME...")
                gatt = device.connectGatt(this@MainActivity, false, gattCallback)
            }
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            runOnUiThread {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    updateStatus("Connected to $FATHER_NAME")
                    if (hasBluetoothConnectPermission()) g.discoverServices()
                } else {
                    updateStatus("Disconnected")
                    g.close()
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(SERVICE_UUID)
            val characteristic = service?.getCharacteristic(CHARACTERISTIC_UUID)
            if (characteristic == null) {
                updateStatus("Notification characteristic not found")
                return
            }
            if (!hasBluetoothConnectPermission()) return
            g.setCharacteristicNotification(characteristic, true)
            val descriptor = characteristic.getDescriptor(CLIENT_CONFIG_UUID)
            descriptor?.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            if (descriptor != null) g.writeDescriptor(descriptor)
        }

        @Deprecated("Used for Android versions below API 33")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            handleMessage(characteristic.value.toString(Charsets.UTF_8))
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleMessage(value.toString(Charsets.UTF_8))
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        statusText = findViewById(R.id.statusText)
        lastMessageText = findViewById(R.id.lastMessageText)
        connectButton = findViewById(R.id.connectButton)
        whatsappButton = findViewById(R.id.whatsappButton)

        createAlertChannel()
        connectButton.setOnClickListener { requestPermissionsAndScan() }
        whatsappButton.setOnClickListener { openWhatsApp() }
    }

    private fun requestPermissionsAndScan() {
        val missing = REQUIRED_PERMISSIONS.filter {
            ActivityCompat.checkSelfPermission(this, it) != PackageManager.PERMISSION_GRANTED
        }
        if (missing.isNotEmpty()) {
            ActivityCompat.requestPermissions(this, missing.toTypedArray(), PERMISSION_REQUEST)
        } else {
            startScan()
        }
    }

    override fun onRequestPermissionsResult(
        requestCode: Int,
        permissions: Array<out String>,
        grantResults: IntArray
    ) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == PERMISSION_REQUEST &&
            grantResults.isNotEmpty() &&
            grantResults.all { it == PackageManager.PERMISSION_GRANTED }
        ) {
            startScan()
        } else if (requestCode == PERMISSION_REQUEST) {
            updateStatus("Bluetooth and notification permissions are required")
        }
    }

    @SuppressLint("MissingPermission")
    private fun startScan() {
        val adapter = BluetoothAdapter.getDefaultAdapter()
        if (adapter == null || !adapter.isEnabled) {
            updateStatus("Turn on Bluetooth and try again")
            return
        }
        scanner = adapter.bluetoothLeScanner
        updateStatus("Scanning for $FATHER_NAME...")
        scanner?.startScan(scanCallback)
    }

    @SuppressLint("MissingPermission")
    private fun stopScan() {
        scanner?.stopScan(scanCallback)
    }

    private fun handleMessage(message: String) {
        runOnUiThread {
            lastAlert = message
            lastMessageText.text = "Last alert: $message"
            whatsappButton.isEnabled = true
            showAlertNotification(message)
        }
    }

    private fun openWhatsApp() {
        val text = Uri.encode(lastAlert)
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("https://wa.me/?text=$text"))
        startActivity(intent)
    }

    private fun updateStatus(message: String) {
        runOnUiThread { statusText.text = message }
    }

    private fun hasBluetoothConnectPermission() =
        ActivityCompat.checkSelfPermission(this, Manifest.permission.BLUETOOTH_CONNECT) ==
            PackageManager.PERMISSION_GRANTED

    private fun createAlertChannel() {
        val channel = android.app.NotificationChannel(
            ALERT_CHANNEL,
            "Child BLE alerts",
            android.app.NotificationManager.IMPORTANCE_HIGH
        )
        getSystemService(android.app.NotificationManager::class.java)
            .createNotificationChannel(channel)
    }

    private fun showAlertNotification(message: String) {
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            ActivityCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL)
            .setSmallIcon(android.R.drawable.ic_dialog_alert)
            .setContentTitle("Child BLE Alert")
            .setContentText(message)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setAutoCancel(true)
            .build()
        NotificationManagerCompat.from(this).notify(1001, notification)
    }

    override fun onDestroy() {
        stopScan()
        gatt?.close()
        super.onDestroy()
    }

    companion object {
        private const val FATHER_NAME = "Father_ESP32"
        private const val PERMISSION_REQUEST = 20
        private const val ALERT_CHANNEL = "child_ble_alerts"
        private val SERVICE_UUID = UUID.fromString("6E400001-B5A3-F393-E0A9-E50E24DCCA9E")
        private val CHARACTERISTIC_UUID = UUID.fromString("6E400003-B5A3-F393-E0A9-E50E24DCCA9E")
        private val CLIENT_CONFIG_UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
        private val REQUIRED_PERMISSIONS = arrayOf(
            Manifest.permission.BLUETOOTH_SCAN,
            Manifest.permission.BLUETOOTH_CONNECT,
            Manifest.permission.POST_NOTIFICATIONS
        )
    }
}
