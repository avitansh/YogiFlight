package com.aviamitech.yogiflight.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.aviamitech.yogiflight.AppConfig
import com.aviamitech.yogiflight.AppModel
import com.aviamitech.yogiflight.model.AppState
import com.aviamitech.yogiflight.model.TextKind
import com.aviamitech.yogiflight.rememberContactPicker
import com.aviamitech.yogiflight.resources.Res
import com.aviamitech.yogiflight.resources.aviamitech_logo
import org.jetbrains.compose.resources.painterResource

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(model: AppModel, state: AppState, onBack: () -> Unit) {
    var newName by rememberSaveable { mutableStateOf("") }
    var newPhone by rememberSaveable { mutableStateOf("") }
    var contactNote by rememberSaveable { mutableStateOf<String?>(null) }
    val pickContact = rememberContactPicker { contactNote = model.addContact(it) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Settings") },
                colors = appBarColors(),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            SectionTitle("Who gets the texts")
            if (state.people.isEmpty()) {
                Text("Nobody yet.", style = MaterialTheme.typography.bodyMedium)
            }
            for (person in state.people) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Greyed while switched off, so it is plain who will not get texts.
                    Column(Modifier.weight(1f).alpha(if (person.enabled) 1f else 0.45f)) {
                        Text(person.name, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            if (person.enabled) person.phone else "${person.phone}  (off)",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                    }
                    Switch(checked = person.enabled, onCheckedChange = { model.setPersonEnabled(person.id, it) })
                    IconButton(onClick = { model.removePerson(person.id) }) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove ${person.name}")
                    }
                }
            }
            OutlinedButton(
                onClick = {
                    contactNote = if (pickContact()) null else "No contacts app was found on this phone. Type the number below instead."
                },
            ) { Text("Choose from contacts") }
            contactNote?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
            Text("Or type the details:", style = MaterialTheme.typography.bodyMedium)
            OutlinedTextField(
                value = newName,
                onValueChange = { newName = it },
                label = { Text("Name") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                modifier = Modifier.fillMaxWidth(),
            )
            OutlinedTextField(
                value = newPhone,
                onValueChange = { newPhone = it },
                label = { Text("Mobile number") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                modifier = Modifier.fillMaxWidth(),
            )
            val phone = AppModel.normalisePhone(newPhone)
            val duplicate = state.people.any { it.phone == phone }
            Button(
                enabled = phone.count { it.isDigit() } >= 5 && !duplicate,
                onClick = {
                    model.addPerson(newName, newPhone)
                    newName = ""
                    newPhone = ""
                },
            ) { Text("Add person") }
            if (duplicate) Text("That number is already on the list.", style = MaterialTheme.typography.bodySmall)
            Text(
                "YogiFlight never sends a text by itself. It opens your messaging app with the text and these " +
                    "people filled in, and you tap Send.",
                style = MaterialTheme.typography.bodySmall,
            )

            HorizontalDivider()
            SectionTitle("What to text")
            Text(
                "Each kind of text can be switched off, and it is then no longer offered under a flight. " +
                    "They are listed in the order they happen.",
                style = MaterialTheme.typography.bodyMedium,
            )
            for ((kind, label) in TEXT_KINDS) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                    Switch(checked = kind !in state.off, onCheckedChange = { model.setKindEnabled(kind, it) })
                }
            }

            HorizontalDivider()
            SectionTitle("About")
            Text("YogiFlight version ${AppConfig.VERSION}", style = MaterialTheme.typography.bodyLarge)
            Text(
                "Prepares text updates for your family as your flight progresses. Flight data comes from AirLabs.",
                style = MaterialTheme.typography.bodyMedium,
            )
            Image(
                painter = painterResource(Res.drawable.aviamitech_logo),
                contentDescription = "Aviamitech logo",
                modifier = Modifier.size(112.dp).clip(RoundedCornerShape(16.dp)),
            )
            Text(DEDICATION, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** The switches under "What to text", in the order the texts happen. */
private val TEXT_KINDS = listOf(
    TextKind.FLIGHT to "Flight details, 2 hours before departure",
    TextKind.DELAY to "Delays of 15 minutes or more",
    TextKind.GATE to "Gate assignments and changes",
    TextKind.CANCELLED to "Cancellations",
    TextKind.AT_GATE to "At the gate",
    TextKind.BOARDED to "Boarded",
    TextKind.DEPARTED to "Departed",
    TextKind.LANDED to "Landed",
    TextKind.LEFT_AIRPORT to "Left the airport",
)

@Composable
private fun SectionTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
}
