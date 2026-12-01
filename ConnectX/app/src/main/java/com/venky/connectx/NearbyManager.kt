package com.venky.connectx

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.google.android.gms.nearby.Nearby
import com.google.android.gms.nearby.connection.*
import org.json.JSONObject

data class Pending(val id: String, val name: String, val code: String)

/**
 * Wraps Google Nearby Connections.
 * Privacy rules enforced here:
 *  - every connection must be accepted by the user (both phones show the same code)
 *  - nothing is sent until the user explicitly taps Send with chosen fields
 *  - received cards are only previewed until the user chooses to save them
 */
class NearbyManager(ctx: Context, private val myProfile: () -> Profile) {
    private val client = Nearby.getConnectionsClient(ctx)
    private val names = mutableMapOf<String, String>()

    var status by mutableStateOf("Not started")
    var running by mutableStateOf(false)
    var pending by mutableStateOf<Pending?>(null)
    var connectedId by mutableStateOf<String?>(null)
    var connectedName by mutableStateOf("")
    var received by mutableStateOf<Profile?>(null)
    var sent by mutableStateOf(false)
    val found = mutableStateListOf<Pair<String, String>>()

    private val payloadCb = object : PayloadCallback() {
        override fun onPayloadReceived(id: String, payload: Payload) {
            val bytes = payload.asBytes() ?: return
            received = runCatching { Profile.fromJson(JSONObject(String(bytes))) }.getOrNull()
                ?.takeIf { it.name.isNotBlank() }
        }
        override fun onPayloadTransferUpdate(id: String, u: PayloadTransferUpdate) {}
    }

    private val connCb = object : ConnectionLifecycleCallback() {
        override fun onConnectionInitiated(id: String, info: ConnectionInfo) {
            names[id] = info.endpointName
            pending = Pending(id, info.endpointName, info.authenticationDigits)
        }
        override fun onConnectionResult(id: String, r: ConnectionResolution) {
            pending = null
            if (r.status.isSuccess) {
                connectedId = id; connectedName = names[id] ?: "Device"; sent = false
                status = "Connected to $connectedName"
            } else status = "Connection declined or failed"
        }
        override fun onDisconnected(id: String) {
            if (connectedId == id) connectedId = null
            status = "Disconnected"
        }
    }

    private val discCb = object : EndpointDiscoveryCallback() {
        override fun onEndpointFound(id: String, info: DiscoveredEndpointInfo) {
            if (found.none { it.first == id }) found.add(id to info.endpointName)
        }
        override fun onEndpointLost(id: String) { found.removeAll { it.first == id } }
    }

    fun start() {
        val myName = myProfile().name.ifBlank { "ConnectX user" }
        val strategy = Strategy.P2P_CLUSTER
        client.startAdvertising(myName, SERVICE_ID, connCb, AdvertisingOptions.Builder().setStrategy(strategy).build())
            .addOnFailureListener { status = "Advertising failed: ${it.message}" }
        client.startDiscovery(SERVICE_ID, discCb, DiscoveryOptions.Builder().setStrategy(strategy).build())
            .addOnSuccessListener { running = true; status = "Looking for nearby ConnectX users…" }
            .addOnFailureListener { status = "Discovery failed: ${it.message}" }
    }

    fun connect(id: String) {
        status = "Requesting connection…"
        client.requestConnection(myProfile().name.ifBlank { "ConnectX user" }, id, connCb)
            .addOnFailureListener { status = "Request failed: ${it.message}" }
    }

    fun accept() { pending?.let { client.acceptConnection(it.id, payloadCb) } }
    fun reject() { pending?.let { client.rejectConnection(it.id) }; pending = null }

    fun send(fields: Set<String>) {
        val id = connectedId ?: return
        val bytes = myProfile().toJson(fields + "name").toString().toByteArray()
        client.sendPayload(id, Payload.fromBytes(bytes)).addOnSuccessListener { sent = true }
    }

    fun stop() {
        client.stopAdvertising(); client.stopDiscovery(); client.stopAllEndpoints()
        found.clear(); pending = null; connectedId = null; running = false; status = "Stopped"
    }

    companion object { const val SERVICE_ID = "com.venky.connectx" }
}
