package com.example.data

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothServerSocket
import android.bluetooth.BluetoothSocket
import android.content.Context
import android.util.Log
import java.io.IOException
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val TAG = "BluetoothOfflineMgr"
private const val SERVICE_NAME = "PrimeFamilyOfflineChat"
private val PRIME_BT_UUID: UUID = UUID.fromString("8a9e2b30-7c4a-4e21-9b1c-6e7f5a301234")

data class BluetoothPeer(
  val name: String,
  val address: String,
)

data class OfflineBtMessage(
  val id: String = UUID.randomUUID().toString(),
  val sender: String,
  val text: String,
  val fromMe: Boolean,
)

data class BluetoothChatState(
  val hardwareAvailable: Boolean = true,
  val bluetoothEnabled: Boolean = false,
  val statusText: String = "Ready for offline Bluetooth peer discovery",
  val bondedPeers: List<BluetoothPeer> = emptyList(),
  val connectedPeerName: String? = null,
  val messages: List<OfflineBtMessage> = emptyList(),
)

class BluetoothOfflineManager(
  context: Context,
  private val scope: CoroutineScope,
) {
  private val bluetoothManager =
    context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
  private val adapter: BluetoothAdapter? = bluetoothManager?.adapter

  private val _state =
    MutableStateFlow(
      BluetoothChatState(
        hardwareAvailable = adapter != null,
        bluetoothEnabled = adapter?.isEnabled == true,
      )
    )
  val state: StateFlow<BluetoothChatState> = _state.asStateFlow()

  private var serverSocket: BluetoothServerSocket? = null
  private var activeSocket: BluetoothSocket? = null
  private var acceptJob: Job? = null
  private var readJob: Job? = null

  @SuppressLint("MissingPermission")
  fun refreshBondedDevices() {
    val btAdapter = adapter
    if (btAdapter == null) {
      _state.update {
        it.copy(
          hardwareAvailable = false,
          bluetoothEnabled = false,
          statusText = "No Bluetooth radio detected on this device.",
        )
      }
      return
    }
    if (!btAdapter.isEnabled) {
      _state.update {
        it.copy(
          hardwareAvailable = true,
          bluetoothEnabled = false,
          statusText = "Bluetooth is turned off. Enable Bluetooth to chat without internet.",
        )
      }
      return
    }
    val peers =
      try {
        btAdapter.bondedDevices.orEmpty().map { device ->
          BluetoothPeer(
            name = device.name ?: "Family Device",
            address = device.address,
          )
        }
      } catch (se: SecurityException) {
        Log.w(TAG, "Missing Bluetooth permission", se)
        _state.update {
          it.copy(statusText = "Grant Bluetooth permission to inspect nearby paired devices.")
        }
        return
      }
    _state.update {
      it.copy(
        hardwareAvailable = true,
        bluetoothEnabled = true,
        bondedPeers = peers,
        statusText =
          if (peers.isEmpty()) "Bluetooth active. Pair with a family phone in system settings."
          else "${peers.size} paired family device(s) ready.",
      )
    }
  }

  @SuppressLint("MissingPermission")
  fun startHosting() {
    val btAdapter = adapter ?: return
    if (!btAdapter.isEnabled) return
    acceptJob?.cancel()
    acceptJob =
      scope.launch(Dispatchers.IO) {
        try {
          serverSocket?.close()
          val server = btAdapter.listenUsingRfcommWithServiceRecord(SERVICE_NAME, PRIME_BT_UUID)
          serverSocket = server
          _state.update { it.copy(statusText = "Hosting offline RFCOMM channel — waiting for peer...") }
          val socket = server.accept()
          server.close()
          attachSocket(socket)
        } catch (e: IOException) {
          Log.w(TAG, "Bluetooth accept ended", e)
        } catch (se: SecurityException) {
          Log.w(TAG, "Missing Bluetooth permission for hosting", se)
        }
      }
  }

  @SuppressLint("MissingPermission")
  fun connectToPeer(address: String) {
    val btAdapter = adapter ?: return
    scope.launch(Dispatchers.IO) {
      try {
        val device: BluetoothDevice = btAdapter.getRemoteDevice(address)
        _state.update { it.copy(statusText = "Connecting to ${device.name ?: address}...") }
        val socket = device.createRfcommSocketToServiceRecord(PRIME_BT_UUID)
        btAdapter.cancelDiscovery()
        socket.connect()
        attachSocket(socket)
      } catch (e: Exception) {
        Log.e(TAG, "Bluetooth connect failed", e)
        _state.update {
          it.copy(statusText = "Could not connect to peer (${e.localizedMessage ?: "offline"}).")
        }
      }
    }
  }

  @SuppressLint("MissingPermission")
  private fun attachSocket(socket: BluetoothSocket) {
    activeSocket?.close()
    activeSocket = socket
    val peerName =
      try {
        socket.remoteDevice?.name ?: socket.remoteDevice?.address ?: "Family Peer"
      } catch (_: SecurityException) {
        "Family Peer"
      }
    _state.update {
      it.copy(
        connectedPeerName = peerName,
        statusText = "Connected offline to $peerName via Bluetooth",
      )
    }
    readJob?.cancel()
    readJob =
      scope.launch(Dispatchers.IO) {
        try {
          val reader = socket.inputStream.bufferedReader()
          while (true) {
            val line = reader.readLine() ?: break
            _state.update {
              it.copy(
                messages =
                  it.messages + OfflineBtMessage(sender = peerName, text = line, fromMe = false)
              )
            }
          }
        } catch (e: IOException) {
          Log.w(TAG, "Bluetooth read loop ended", e)
        } finally {
          _state.update {
            it.copy(
              connectedPeerName = null,
              statusText = "Bluetooth peer disconnected.",
            )
          }
        }
      }
  }

  fun sendOfflineMessage(text: String) {
    val clean = text.trim()
    if (clean.isEmpty()) return
    val socket = activeSocket
    if (socket == null || !socket.isConnected) {
      _state.update {
        it.copy(statusText = "Connect to a paired Bluetooth peer first to transmit offline.")
      }
      return
    }
    scope.launch(Dispatchers.IO) {
      try {
        socket.outputStream.write("$clean\n".toByteArray(Charsets.UTF_8))
        socket.outputStream.flush()
        _state.update {
          it.copy(
            messages = it.messages + OfflineBtMessage(sender = "Me", text = clean, fromMe = true)
          )
        }
      } catch (e: IOException) {
        Log.e(TAG, "Bluetooth send failed", e)
        _state.update { it.copy(statusText = "Failed to send over Bluetooth.") }
      }
    }
  }

  fun close() {
    acceptJob?.cancel()
    readJob?.cancel()
    try {
      serverSocket?.close()
      activeSocket?.close()
    } catch (_: IOException) {}
  }
}
