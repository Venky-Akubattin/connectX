package com.venky.connectx

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.journeyapps.barcodescanner.ScanContract
import com.journeyapps.barcodescanner.ScanOptions

@Composable
fun Page(title: String, content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp)
) {
    Text(title, style = MaterialTheme.typography.headlineMedium)
    content()
}

@Composable
fun ProfileCard(p: Profile, actions: @Composable RowScope.() -> Unit = {}) = Card(
    Modifier.fillMaxWidth(), colors = CardDefaults.cardColors(MaterialTheme.colorScheme.surfaceVariant)
) {
    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(p.name.ifBlank { "Your name" }, style = MaterialTheme.typography.titleLarge)
        listOf(p.college, p.course).filter { it.isNotBlank() }.joinToString(" • ")
            .takeIf { it.isNotBlank() }?.let { Text(it, color = MaterialTheme.colorScheme.secondary) }
        FIELDS.drop(3).forEach { k ->
            if (p.get(k).isNotBlank()) Text("${LABELS[k]}: ${p.get(k)}", style = MaterialTheme.typography.bodyMedium)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), content = actions)
    }
}

@Composable
fun HomeScreen(profile: Profile, connections: List<Profile>, onNearby: () -> Unit, onProfile: () -> Unit) =
    Page("ConnectX") {
        Text("Share your identity with people nearby")
        if (profile.name.isBlank()) {
            Button(onClick = onProfile, modifier = Modifier.fillMaxWidth()) { Text("Create My Profile") }
        } else {
            ProfileCard(profile)
            var withPhone by remember { mutableStateOf(false) }
            val qr = remember(profile, withPhone) { qrBitmap(profile.toVCard(withPhone)).asImageBitmap() }
            Text("QR fallback", style = MaterialTheme.typography.titleMedium)
            Image(qr, "My QR code", Modifier.size(220.dp).align(Alignment.CenterHorizontally))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Switch(withPhone, { withPhone = it }); Spacer(Modifier.width(8.dp)); Text("Include phone number in QR")
            }
        }
        Button(onClick = onNearby, modifier = Modifier.fillMaxWidth()) { Text("Connect Nearby") }
        if (connections.isNotEmpty()) {
            Text("Recently connected", style = MaterialTheme.typography.titleMedium)
            connections.take(3).forEach { ProfileCard(it) }
        }
    }

@Composable
fun ProfileScreen(profile: Profile, onSave: (Profile) -> Unit) {
    var draft by remember { mutableStateOf(profile) }
    var saved by remember { mutableStateOf(false) }
    Page("My Profile") {
        FIELDS.forEach { k ->
            OutlinedTextField(draft.get(k), { draft = draft.with(k, it); saved = false },
                label = { Text(LABELS[k]!!) }, singleLine = true, modifier = Modifier.fillMaxWidth())
        }
        Button(onClick = { onSave(draft); saved = true }, enabled = draft.name.isNotBlank(),
            modifier = Modifier.fillMaxWidth()) { Text(if (saved) "Saved ✓" else "Save Profile") }
        Text("Stored only on this phone.", style = MaterialTheme.typography.bodySmall)
    }
}

private fun requiredPermissions(): Array<String> = buildList {
    if (Build.VERSION.SDK_INT >= 31) {
        add(Manifest.permission.BLUETOOTH_SCAN); add(Manifest.permission.BLUETOOTH_ADVERTISE)
        add(Manifest.permission.BLUETOOTH_CONNECT)
    }
    if (Build.VERSION.SDK_INT <= 32) add(Manifest.permission.ACCESS_FINE_LOCATION)
    if (Build.VERSION.SDK_INT >= 33) add(Manifest.permission.NEARBY_WIFI_DEVICES)
}.toTypedArray()

@Composable
fun NearbyScreen(nearby: NearbyManager, profile: Profile, onSaveReceived: (Profile) -> Unit) {
    val ctx = LocalContext.current
    var selected by remember { mutableStateOf(setOf("email", "linkedin", "github")) }
    val permLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r.values.all { it }) nearby.start() else nearby.status = "Permissions are required for nearby sharing"
    }

    nearby.pending?.let { p ->
        AlertDialog(
            onDismissRequest = { nearby.reject() },
            title = { Text("Connect with ${p.name}?") },
            text = { Text("Check that both phones show this code:\n\n${p.code}\n\nNothing is shared until you choose what to send.") },
            confirmButton = { Button(onClick = { nearby.accept() }) { Text("Accept") } },
            dismissButton = { TextButton(onClick = { nearby.reject() }) { Text("Decline") } }
        )
    }

    Page("Nearby") {
        Text(nearby.status)
        if (!nearby.running) {
            Button(onClick = { permLauncher.launch(requiredPermissions()) }, modifier = Modifier.fillMaxWidth()) {
                Text("Start Looking for People")
            }
            Text("Ask the other person to open this screen too.", style = MaterialTheme.typography.bodySmall)
        } else {
            OutlinedButton(onClick = { nearby.stop() }, modifier = Modifier.fillMaxWidth()) { Text("Stop") }
            if (nearby.connectedId == null) {
                if (nearby.found.isEmpty()) LinearProgressIndicator(Modifier.fillMaxWidth())
                nearby.found.forEach { (id, name) ->
                    Card(Modifier.fillMaxWidth()) {
                        Row(Modifier.padding(16.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(name, style = MaterialTheme.typography.titleMedium)
                            Button(onClick = { nearby.connect(id) }) { Text("Connect") }
                        }
                    }
                }
            } else {
                Text("Share with ${nearby.connectedName}", style = MaterialTheme.typography.titleMedium)
                FIELDS.drop(1).filter { profile.get(it).isNotBlank() }.forEach { k ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(k in selected, { on -> selected = if (on) selected + k else selected - k })
                        Text("${LABELS[k]}: ${profile.get(k)}")
                    }
                }
                Button(onClick = { nearby.send(selected) }, enabled = !nearby.sent && profile.name.isNotBlank(),
                    modifier = Modifier.fillMaxWidth()) { Text(if (nearby.sent) "Sent ✓" else "Share Contact") }
            }
        }
        nearby.received?.let { r ->
            Text("${r.name} shared their card 🎉", style = MaterialTheme.typography.titleMedium)
            ProfileCard(r) {
                Button(onClick = { onSaveReceived(r); nearby.received = null }) { Text("Save") }
                OutlinedButton(onClick = { saveToPhoneContacts(ctx, r) }) { Text("To Contacts") }
                TextButton(onClick = { nearby.received = null }) { Text("Dismiss") }
            }
        }
    }
}

@Composable
fun ConnectionsScreen(connections: List<Profile>, onAdd: (Profile) -> Unit, onDelete: (Long) -> Unit) {
    val ctx = LocalContext.current
    var msg by remember { mutableStateOf("") }
    val scanner = rememberLauncherForActivityResult(ScanContract()) { res ->
        res.contents?.let { text ->
            val p = Profile.fromVCard(text)
            if (p != null) { onAdd(p); msg = "Added ${p.name}" } else msg = "That QR isn't a contact card"
        }
    }
    var query by remember { mutableStateOf("") }
    Page("My Cards") {
        Button(onClick = { scanner.launch(ScanOptions().setBeepEnabled(false).setPrompt("Scan a contact QR code")) },
            modifier = Modifier.fillMaxWidth()) { Text("Scan QR Code") }
        if (msg.isNotBlank()) Text(msg)
        OutlinedTextField(query, { query = it }, label = { Text("Search") }, singleLine = true,
            modifier = Modifier.fillMaxWidth())
        val list = connections.filter { c -> FIELDS.any { c.get(it).contains(query, ignoreCase = true) } }
        if (list.isEmpty()) Text("No saved cards yet.")
        list.forEach { c ->
            ProfileCard(c) {
                OutlinedButton(onClick = { saveToPhoneContacts(ctx, c) }) { Text("To Contacts") }
                TextButton(onClick = { onDelete(c.savedAt) }) { Text("Delete") }
            }
        }
    }
}
