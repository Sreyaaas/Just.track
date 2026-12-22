package com.justtrack.app.ui.trips

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothGattServer
import android.bluetooth.BluetoothGattServerCallback
import android.bluetooth.BluetoothGattService
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.AdvertiseCallback
import android.bluetooth.le.AdvertiseData
import android.bluetooth.le.AdvertiseSettings
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat
import java.io.ByteArrayOutputStream
import java.util.UUID

/**
 * Phone to phone over Bluetooth, for when either phone has no NFC: the sender shows up nearby, the receiver watches
 * how strong it is and joins only when the two phones are held together, so it feels like a tap. Nothing goes through
 * the internet or any account; the two phones talk directly and forget each other when it's done.
 *
 * The sender keeps a tiny Bluetooth service with two parts: one the receiver writes to (start, done) and one the sender
 * streams the trip through, a piece at a time, each with its number.
 *
 * Nothing leaves the sender until they say yes. The receiver makes up a code, both phones show it, and the sender
 * checks it's the same one, so a stranger's phone in the same room can't quietly take the trip.
 */
@SuppressLint("MissingPermission") // every entry point checks [hasPermissions] first
object NearbyTap {
    private val SERVICE: UUID = UUID.fromString("6a2f9c3e-7d41-4f0b-9b52-1c7e5a3d8f10")
    private val STREAM: UUID = UUID.fromString("6a2f9c3e-7d41-4f0b-9b52-1c7e5a3d8f11")
    private val CONTROL: UUID = UUID.fromString("6a2f9c3e-7d41-4f0b-9b52-1c7e5a3d8f12")
    private val CCCD: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")
    private const val START: Byte = 1
    private const val DONE: Byte = 2

    /** How strong the sender has to be before joining: about phones touching, or within a few centimetres. */
    const val TOUCHING_RSSI = -52
    private const val FAR_RSSI = -90

    sealed interface Event {
        /** The receiver sees a sender; [closeness] goes from 0 (just found) to 1 (touching). */
        data class Near(val closeness: Float) : Event
        /** The receiver has joined and is waiting for the sender to say yes to [code]. */
        data class Waiting(val code: String) : Event
        /** On the sender: a phone showing [code] wants it. [Session.answer] says yes or no. */
        data class Asking(val code: String) : Event
        /** On the sender: the phone that asked has gone, so there's nothing left to answer. */
        data object Gone : Event
        /** The sender said yes: time for the moment. */
        data object Joined : Event
        data class Progress(val done: Int, val total: Int) : Event
        data class Received(val bytes: ByteArray, val gzipped: Boolean) : Event
        data object Sent : Event
        data class Failed(val message: String) : Event
    }

    fun permissions(): Array<String> = if (Build.VERSION.SDK_INT >= 31) {
        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_ADVERTISE, Manifest.permission.BLUETOOTH_CONNECT)
    } else {
        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
    }

    fun hasPermissions(context: Context) = permissions().all { ContextCompat.checkSelfPermission(context, it) == PackageManager.PERMISSION_GRANTED }

    fun isSupported(context: Context) = context.packageManager.hasSystemFeature(PackageManager.FEATURE_BLUETOOTH_LE)

    fun isOn(context: Context) = runCatching { manager(context)?.adapter?.isEnabled == true }.getOrDefault(false)

    private fun manager(context: Context) = context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val main = Handler(Looper.getMainLooper())

    /** One send or receive at a time; [stop] ends it and frees the radio. */
    interface Session {
        fun stop()

        /** The sender's answer to [Event.Asking]. */
        fun answer(yes: Boolean) {}
    }

    /** Four digits both phones show, from the two bytes the receiver made up. */
    internal fun codeOf(start: ByteArray): String? {
        if (start.size < 3 || start[0] != START) return null
        val n = ((start[1].toInt() and 0xFF) shl 8) or (start[2].toInt() and 0xFF)
        return (n % 10_000).toString().padStart(4, '0')
    }

    private fun newStart(): ByteArray = ByteArray(3).also { java.security.SecureRandom().nextBytes(it); it[0] = START }

    // ---------- sending ----------

    fun send(context: Context, payload: ByteArray, gzipped: Boolean, onEvent: (Event) -> Unit): Session? {
        val app = context.applicationContext
        if (!hasPermissions(app)) return null
        val bm = manager(app) ?: return null
        val advertiser = bm.adapter?.bluetoothLeAdvertiser ?: return null
        var server: BluetoothGattServer? = null
        var stopped = false
        fun emit(e: Event) { main.post { if (!stopped) onEvent(e) } }

        val stream = BluetoothGattCharacteristic(STREAM, BluetoothGattCharacteristic.PROPERTY_NOTIFY, BluetoothGattCharacteristic.PERMISSION_READ).apply {
            addDescriptor(BluetoothGattDescriptor(CCCD, BluetoothGattDescriptor.PERMISSION_READ or BluetoothGattDescriptor.PERMISSION_WRITE))
        }
        val control = BluetoothGattCharacteristic(CONTROL, BluetoothGattCharacteristic.PROPERTY_WRITE, BluetoothGattCharacteristic.PERMISSION_WRITE)
        val service = BluetoothGattService(SERVICE, BluetoothGattService.SERVICE_TYPE_PRIMARY).apply {
            addCharacteristic(stream); addCharacteristic(control)
        }

        // The packets for whoever joined: a header (gzipped, total size) then the pieces, each led by its number.
        var packets: List<ByteArray> = emptyList()
        var next = 0
        // Every phone, watch or headset connected to this one shows up here, so sizes are kept for each,
        // and nobody is the peer until they ask for the trip.
        val mtus = java.util.concurrent.ConcurrentHashMap<String, Int>()
        var mtu = 23
        var peer: BluetoothDevice? = null
        var allowed = false

        fun build(): List<ByteArray> {
            val room = (mtu - 3 - 2).coerceAtLeast(18)
            val header = byteArrayOf(if (gzipped) 1 else 0) + intBytes(payload.size)
            val pieces = (payload.indices step room).map { payload.copyOfRange(it, minOf(it + room, payload.size)) }
            return (listOf(header) + pieces).mapIndexed { i, p -> byteArrayOf((i shr 8).toByte(), i.toByte()) + p }
        }

        fun pump(device: BluetoothDevice) {
            val s = server ?: return
            if (next >= packets.size) return
            val p = packets[next]
            val ok = if (Build.VERSION.SDK_INT >= 33) {
                s.notifyCharacteristicChanged(device, stream, false, p) == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                stream.value = p
                @Suppress("DEPRECATION")
                s.notifyCharacteristicChanged(device, stream, false)
            }
            if (!ok) emit(Event.Failed("The other phone moved away. Hold them together and try again."))
        }

        val callback = object : BluetoothGattServerCallback() {
            override fun onConnectionStateChange(device: BluetoothDevice, status: Int, newState: Int) {
                if (newState != BluetoothProfile.STATE_DISCONNECTED) return
                mtus.remove(device.address)
                if (device != peer) return
                if (!allowed) emit(Event.Gone)
                else if (next < packets.size) emit(Event.Failed("The phones came apart too soon. Hold them together a second longer."))
                peer = null; allowed = false; packets = emptyList(); next = 0
            }

            override fun onMtuChanged(device: BluetoothDevice, newMtu: Int) { mtus[device.address] = newMtu }

            override fun onDescriptorWriteRequest(device: BluetoothDevice, requestId: Int, descriptor: BluetoothGattDescriptor, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray?) {
                if (responseNeeded) server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
            }

            override fun onCharacteristicWriteRequest(device: BluetoothDevice, requestId: Int, characteristic: BluetoothGattCharacteristic, preparedWrite: Boolean, responseNeeded: Boolean, offset: Int, value: ByteArray?) {
                if (responseNeeded) server?.sendResponse(device, requestId, BluetoothGatt.GATT_SUCCESS, 0, null)
                when (value?.firstOrNull()) {
                    START -> {
                        val code = codeOf(value)
                        // One phone at a time; a second one is turned away, not queued.
                        if (code == null || (peer != null && peer != device)) { runCatching { server?.cancelConnection(device) }; return }
                        if (peer == device) return
                        peer = device
                        allowed = false
                        emit(Event.Asking(code))
                    }
                    DONE -> if (device == peer && allowed) emit(Event.Sent)
                }
            }

            override fun onNotificationSent(device: BluetoothDevice, status: Int) {
                if (device != peer || !allowed) return
                if (status != BluetoothGatt.GATT_SUCCESS) { emit(Event.Failed("The send stopped halfway. Try again.")); return }
                next++
                emit(Event.Progress((next - 1).coerceAtLeast(0) * ((mtu - 5).coerceAtLeast(18)), payload.size))
                pump(device)
            }
        }
        server = runCatching { bm.openGattServer(app, callback) }.getOrNull() ?: return null
        server.addService(service)

        val advertising = object : AdvertiseCallback() {
            override fun onStartFailure(errorCode: Int) { emit(Event.Failed("Couldn't start Bluetooth here (error $errorCode). Turn it off and on, then try again.")) }
        }
        // Bluetooth can be switched off between the check and here, and then this throws.
        val on = runCatching { advertiser.startAdvertising(
            AdvertiseSettings.Builder().setAdvertiseMode(AdvertiseSettings.ADVERTISE_MODE_LOW_LATENCY)
                .setTxPowerLevel(AdvertiseSettings.ADVERTISE_TX_POWER_MEDIUM).setConnectable(true).build(),
            AdvertiseData.Builder().addServiceUuid(ParcelUuid(SERVICE)).setIncludeDeviceName(false).build(),
            advertising,
        ) }.isSuccess
        if (!on) { runCatching { server.close() }; return null }
        return object : Session {
            override fun stop() {
                if (stopped) return
                stopped = true
                runCatching { advertiser.stopAdvertising(advertising) }
                runCatching { peer?.let { server?.cancelConnection(it) } }
                runCatching { server?.close() }
            }

            override fun answer(yes: Boolean) {
                val device = peer ?: return
                if (stopped || allowed) return
                if (!yes) {
                    peer = null
                    runCatching { server?.cancelConnection(device) }
                    return
                }
                mtu = mtus[device.address] ?: 23
                packets = build()
                next = 0
                allowed = true
                emit(Event.Joined)
                runCatching { pump(device) }.onFailure { emit(Event.Failed("The other phone moved away. Hold them together and try again.")) }
            }
        }
    }

    // ---------- receiving ----------

    fun receive(context: Context, onEvent: (Event) -> Unit): Session? {
        val app = context.applicationContext
        if (!hasPermissions(app)) return null
        val adapter = manager(app)?.adapter ?: return null
        val scanner = adapter.bluetoothLeScanner ?: return null
        var stopped = false
        var gatt: BluetoothGatt? = null
        var joining = false
        val recent = ArrayDeque<Int>()
        fun emit(e: Event) { main.post { if (!stopped) onEvent(e) } }

        val buffer = ByteArrayOutputStream()
        var total = -1
        var gzipped = false
        var expect = 0
        val start = newStart()

        val gattCallback = object : BluetoothGattCallback() {
            override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
                if (newState == BluetoothProfile.STATE_CONNECTED) {
                    g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH)
                    if (!g.requestMtu(517)) g.discoverServices()
                } else if (newState == BluetoothProfile.STATE_DISCONNECTED) {
                    if (total < 0) emit(Event.Failed("It wasn't sent. They said no, or the phones moved apart. Bring them together to try again."))
                    else if (buffer.size() < total) emit(Event.Failed("The phones came apart too soon. Hold them together a second longer."))
                    g.close()
                    if (gatt == g) gatt = null
                    // Fresh for another go, but not straight away: a no shouldn't be asked again a second later.
                    buffer.reset(); total = -1; expect = 0
                    synchronized(recent) { recent.clear() }
                    main.postDelayed({ joining = false }, 3_000)
                }
            }

            override fun onMtuChanged(g: BluetoothGatt, mtu: Int, status: Int) { g.discoverServices() }

            override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
                val stream = g.getService(SERVICE)?.getCharacteristic(STREAM)
                    ?: run { emit(Event.Failed("That phone isn't sending a trip. Ask them to open Tap to sync.")); return }
                g.setCharacteristicNotification(stream, true)
                val cccd = stream.getDescriptor(CCCD)
                if (Build.VERSION.SDK_INT >= 33) {
                    g.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE)
                } else {
                    @Suppress("DEPRECATION")
                    cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                    @Suppress("DEPRECATION")
                    g.writeDescriptor(cccd)
                }
            }

            override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
                write(g, start)
                codeOf(start)?.let { emit(Event.Waiting(it)) }
            }

            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic, value: ByteArray) { take(g, value) }

            @Deprecated("Before Android 13")
            override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
                @Suppress("DEPRECATION")
                if (Build.VERSION.SDK_INT < 33) take(g, characteristic.value ?: return)
            }

            private fun take(g: BluetoothGatt, packet: ByteArray) {
                if (packet.size < 2) return
                val seq = ((packet[0].toInt() and 0xFF) shl 8) or (packet[1].toInt() and 0xFF)
                if (seq != expect) { emit(Event.Failed("Some of it went missing. Hold them together and try again.")); return }
                expect++
                val body = packet.copyOfRange(2, packet.size)
                if (seq == 0) {
                    emit(Event.Joined)
                    gzipped = body.firstOrNull() == 1.toByte()
                    total = readInt(body, 1)
                } else {
                    buffer.write(body)
                }
                emit(Event.Progress(buffer.size(), total.coerceAtLeast(1)))
                if (total >= 0 && buffer.size() >= total) {
                    write(g, byteArrayOf(DONE))
                    emit(Event.Received(buffer.toByteArray().copyOf(total), gzipped))
                    main.postDelayed({ runCatching { g.disconnect() } }, 400)
                }
            }
        }

        val scan = object : ScanCallback() {
            override fun onScanResult(callbackType: Int, result: ScanResult) {
                if (joining || stopped) return
                val rssi = synchronized(recent) {
                    recent.addLast(result.rssi)
                    while (recent.size > 3) recent.removeFirst()
                    recent.average().toInt()
                }
                emit(Event.Near(((rssi - FAR_RSSI).toFloat() / (TOUCHING_RSSI - FAR_RSSI)).coerceIn(0f, 1f)))
                if (recent.size == 3 && rssi >= TOUCHING_RSSI) {
                    joining = true
                    gatt = result.device.connectGatt(app, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
                }
            }

            override fun onScanFailed(errorCode: Int) { emit(Event.Failed("Couldn't look for phones nearby (error $errorCode). Turn Bluetooth off and on, then try again.")) }
        }
        val on = runCatching { scanner.startScan(
            listOf(ScanFilter.Builder().setServiceUuid(ParcelUuid(SERVICE)).build()),
            ScanSettings.Builder().setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY).build(),
            scan,
        ) }.isSuccess
        if (!on) return null
        return object : Session {
            override fun stop() {
                if (stopped) return
                stopped = true
                runCatching { scanner.stopScan(scan) }
                runCatching { gatt?.disconnect(); gatt?.close() }
            }
        }
    }

    private fun write(g: BluetoothGatt, what: ByteArray) {
        val c = g.getService(SERVICE)?.getCharacteristic(CONTROL) ?: return
        if (Build.VERSION.SDK_INT >= 33) {
            g.writeCharacteristic(c, what, BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT)
        } else {
            @Suppress("DEPRECATION")
            c.value = what
            @Suppress("DEPRECATION")
            g.writeCharacteristic(c)
        }
    }

    private fun intBytes(v: Int) = byteArrayOf((v shr 24).toByte(), (v shr 16).toByte(), (v shr 8).toByte(), v.toByte())
    private fun readInt(b: ByteArray, at: Int) =
        ((b[at].toInt() and 0xFF) shl 24) or ((b[at + 1].toInt() and 0xFF) shl 16) or ((b[at + 2].toInt() and 0xFF) shl 8) or (b[at + 3].toInt() and 0xFF)
}
