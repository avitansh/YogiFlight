package com.aviamitech.yogiflight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aviamitech.yogiflight.AppModel
import com.aviamitech.yogiflight.LookupResult
import com.aviamitech.yogiflight.logic.FlightMatcher
import com.aviamitech.yogiflight.logic.Stage
import com.aviamitech.yogiflight.logic.StageState
import com.aviamitech.yogiflight.model.AppState
import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.TrackedFlight
import kotlinx.coroutines.launch
import kotlinx.datetime.LocalDate
import kotlinx.datetime.TimeZone
import kotlinx.datetime.atStartOfDayIn
import kotlinx.datetime.format
import kotlinx.datetime.format.DayOfWeekNames
import kotlinx.datetime.format.MonthNames
import kotlinx.datetime.format.Padding
import kotlinx.datetime.format.char
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Clock
import kotlin.time.Instant

private val CARD_DATE = LocalDate.Format {
    dayOfWeek(DayOfWeekNames.ENGLISH_ABBREVIATED); char(' '); day(Padding.NONE); char(' ')
    monthName(MonthNames.ENGLISH_ABBREVIATED); char(' '); year()
}

/** A text the traveller is in the middle of sending. [opened] is true once the messaging app has been shown. */
private data class Sending(val flightId: String, val stage: Stage, val opened: Boolean = false, val failed: Boolean = false)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(model: AppModel, state: AppState, onOpenSettings: () -> Unit) {
    var showAdd by rememberSaveable { mutableStateOf(false) }
    var sending by remember { mutableStateOf<Sending?>(null) }

    // There is no checking in the background: a flight is refreshed each time the app is opened.
    LifecycleResumeEffect(Unit) {
        model.refreshAll()
        onPauseOrDispose { }
    }

    val flights = state.flights.sortedBy { it.snapshot?.plannedDeparture ?: Long.MAX_VALUE }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("YogiFlight") },
                colors = appBarColors(),
                actions = {
                    IconButton(onClick = onOpenSettings) {
                        Icon(Icons.Filled.Settings, contentDescription = "Settings")
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = { showAdd = true },
                // The extended button hides its text from screen readers, so the icon carries the label.
                icon = { Icon(Icons.Filled.Add, contentDescription = "Add flight") },
                text = { Text("Add flight") },
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            )
        },
        bottomBar = {
            Text(
                DEDICATION,
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline,
                textAlign = TextAlign.Center,
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!model.hasKey) {
                item {
                    Notice(
                        "This build has no AirLabs API key, so flights cannot be looked up. " +
                            "Add AIRLABS_API_KEY to local.properties and rebuild.",
                    )
                }
            }
            if (state.activePeople.isEmpty()) {
                item {
                    Notice(
                        if (state.people.isEmpty()) "Add the people who should get the texts." else "Everyone on the list is switched off.",
                        action = "Settings",
                        onAction = onOpenSettings,
                    )
                }
            }
            if (flights.isEmpty()) {
                item {
                    Text(
                        "No flights yet. Add one and YogiFlight will prepare a text for your family at each stage. " +
                            "You tap to send.",
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
            items(flights, key = { it.id }) { flight ->
                FlightCard(
                    flight = flight,
                    stages = model.stages(flight),
                    status = flight.snapshot?.let(model.messages::statusLine),
                    onStage = { sending = Sending(flight.id, it) },
                    onRefresh = { model.refreshAll(force = true) },
                    onRemove = { model.removeFlight(flight.id) },
                )
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAdd) AddFlightDialog(model, onDismiss = { showAdd = false })

    sending?.let { current ->
        SendDialog(
            sending = current,
            peopleCount = state.activePeople.size,
            onOpen = { sending = if (model.compose(current.stage)) current.copy(opened = true) else current.copy(failed = true) },
            onSent = {
                model.markSent(current.flightId, current.stage.kind)
                sending = null
            },
            onDismiss = { sending = null },
        )
    }
}

@Composable
private fun Notice(text: String, action: String? = null, onAction: () -> Unit = {}) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
    ) {
        Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
            action?.let { TextButton(onClick = onAction) { Text(it) } }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FlightCard(
    flight: TrackedFlight,
    stages: List<Stage>,
    status: String?,
    onStage: (Stage) -> Unit,
    onRefresh: () -> Unit,
    onRemove: () -> Unit,
) {
    val s = flight.snapshot
    // Greyed out once every text has gone: nothing more is expected of it.
    val finished = stages.isNotEmpty() && stages.all { it.state == StageState.SENT }
    val date = runCatching { LocalDate.parse(flight.date).format(CARD_DATE) }.getOrDefault(flight.date)
    val scheme = MaterialTheme.colorScheme
    val container =
        if (finished) scheme.surfaceContainerHighest else scheme.primaryContainer.copy(alpha = 0.55f).compositeOver(scheme.surface)

    Card(
        modifier = Modifier.fillMaxWidth().alpha(if (finished) 0.5f else 1f),
        colors = CardDefaults.cardColors(containerColor = container),
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                if (s != null) "${s.ident}  ${s.origin.code} to ${s.destination.code}" else flight.ident,
                style = MaterialTheme.typography.titleMedium,
                color = if (finished) scheme.onSurface else scheme.primary,
            )
            Text(date, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
            Text(
                status ?: "Saved. AirLabs lists flights about 10 hours ahead; open YogiFlight nearer the time.",
                style = MaterialTheme.typography.bodyLarge,
            )
            flight.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.error) }
            if (stages.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    for (stage in stages) StageChip(stage, Modifier.align(Alignment.CenterVertically), onStage)
                }
                if (stages.any { it.state == StageState.READY }) {
                    Text("Tap a filled-in stage to send its text.", style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!finished) TextButton(onClick = onRefresh) { Text("Refresh") }
                TextButton(onClick = onRemove) { Text("Remove") }
            }
        }
    }
}

/** Grey with a tick once sent; filled in when its text is ready to send; outlined when it is still to come. */
@Composable
private fun StageChip(stage: Stage, modifier: Modifier, onTap: (Stage) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val shape = RoundedCornerShape(50)
    val sent = stage.state == StageState.SENT
    val ready = stage.state == StageState.READY
    val textColor = when {
        sent -> scheme.onSurface.copy(alpha = 0.45f)
        ready -> scheme.onPrimary
        else -> scheme.primary
    }
    val fill = when {
        sent -> scheme.onSurface.copy(alpha = 0.10f)
        ready -> scheme.primary
        else -> Color.Transparent
    }
    val border = if (sent || ready) null else BorderStroke(1.5.dp, scheme.primary)
    val label: @Composable () -> Unit = {
        Text(
            if (sent) "\u2713 ${stage.label}" else stage.label,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
        )
    }
    if (ready) {
        Surface(onClick = { onTap(stage) }, modifier = modifier, shape = shape, color = fill, border = border, content = label)
    } else {
        Surface(modifier = modifier, shape = shape, color = fill, border = border, content = label)
    }
}

/** Shows the text, opens the messaging app, then asks whether it was sent: the app cannot see that for itself. */
@Composable
private fun SendDialog(sending: Sending, peopleCount: Int, onOpen: () -> Unit, onSent: () -> Unit, onDismiss: () -> Unit) {
    val text = sending.stage.text.orEmpty()
    when {
        peopleCount == 0 -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(sending.stage.label) },
            text = { Text("Nobody is set to get texts yet. Add people in Settings first.") },
            confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
        )
        sending.opened -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("Did you send it?") },
            text = { Text(text) },
            confirmButton = { TextButton(onClick = onSent) { Text("Yes, mark as sent") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Not yet") } },
        )
        else -> AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(sending.stage.label) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(text)
                    Text(
                        if (peopleCount == 1) "Goes to 1 person. You tap Send in your messaging app." else "Goes to $peopleCount people. You tap Send in your messaging app.",
                        style = MaterialTheme.typography.bodySmall,
                    )
                    if (sending.failed) {
                        Text("No messaging app could be opened on this phone.", color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = { TextButton(onClick = onOpen) { Text("Open Messages") } },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        )
    }
}

private sealed interface Lookup {
    data object Idle : Lookup
    data object Loading : Lookup
    data class Done(val result: LookupResult) : Lookup
    data class Failed(val message: String) : Lookup
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFlightDialog(model: AppModel, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var ident by rememberSaveable { mutableStateOf("") }
    var origin by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable {
        mutableStateOf(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString())
    }
    var lookup by remember { mutableStateOf<Lookup>(Lookup.Idle) }
    var showPicker by remember { mutableStateOf(false) }

    val date = LocalDate.parse(dateText)
    val cleanIdent = FlightMatcher.normaliseIdent(ident)
    val cleanOrigin = origin.trim().uppercase().ifEmpty { null }

    fun save(snapshot: FlightSnapshot?, from: String? = cleanOrigin) {
        model.addFlight(cleanIdent, date, from, snapshot)
        onDismiss()
    }

    @Composable
    fun Candidates(flights: List<FlightSnapshot>, onPick: (FlightSnapshot) -> Unit) {
        for (candidate in flights) {
            OutlinedCard(onClick = { onPick(candidate) }, modifier = Modifier.fillMaxWidth()) {
                Column(Modifier.padding(12.dp)) {
                    Text(
                        "${candidate.ident}  ${candidate.origin.code} to ${candidate.destination.code}",
                        style = MaterialTheme.typography.titleSmall,
                    )
                    Text(model.messages.statusLine(candidate), style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
        Text("Adding it sends nothing. You choose what to send.", style = MaterialTheme.typography.bodySmall)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add flight") },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = ident,
                    onValueChange = {
                        ident = it
                        lookup = Lookup.Idle
                    },
                    label = { Text("Flight number") },
                    placeholder = { Text("UA123") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedButton(onClick = { showPicker = true }, modifier = Modifier.fillMaxWidth()) {
                    Text("Departs ${date.format(CARD_DATE)}")
                }
                OutlinedTextField(
                    value = origin,
                    onValueChange = {
                        origin = it
                        lookup = Lookup.Idle
                    },
                    label = { Text("From airport code (optional)") },
                    placeholder = { Text("EWR") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Characters),
                    modifier = Modifier.fillMaxWidth(),
                )

                when (val current = lookup) {
                    Lookup.Idle -> if (!model.hasKey) {
                        Text("This build has no AirLabs API key.", color = MaterialTheme.colorScheme.error)
                    }
                    Lookup.Loading -> CircularProgressIndicator()
                    is Lookup.Failed -> Text(current.message, color = MaterialTheme.colorScheme.error)
                    is Lookup.Done -> when (val result = current.result) {
                        LookupResult.TooOld -> Text("That date is too far back to look up.")
                        LookupResult.TooEarly -> {
                            Text(
                                "AirLabs lists flights about 10 hours ahead. Save it now and open YogiFlight nearer " +
                                    "the time." +
                                    if (cleanOrigin == null) " Adding the departure airport helps it pick the right flight." else "",
                            )
                            OutlinedButton(onClick = { save(null) }) { Text("Save for later") }
                        }
                        is LookupResult.Found -> if (result.flights.isNotEmpty()) {
                            Text("Tap your flight:")
                            Candidates(result.flights) { save(it) }
                        } else if (result.elsewhere.isNotEmpty()) {
                            val codes = result.elsewhere.map { it.origin.code }.distinct()
                            Text(
                                "$cleanIdent does not leave from $cleanOrigin on that date; it leaves from " +
                                    "${codes.joinToString(" and ")}. Tap it if it is yours. " +
                                    "The airport box takes a code such as ${codes.first()}, not a city name.",
                            )
                            Candidates(result.elsewhere) { save(it, from = it.origin.code) }
                        } else {
                            Text("No flight with that number was found for that date.")
                            OutlinedButton(onClick = { save(null) }) { Text("Save for later") }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = cleanIdent.length >= 3 && model.hasKey && lookup != Lookup.Loading,
                onClick = {
                    lookup = Lookup.Loading
                    scope.launch {
                        lookup = try {
                            Lookup.Done(model.find(cleanIdent, date, cleanOrigin))
                        } catch (e: Exception) {
                            Lookup.Failed(e.message?.takeIf { it.isNotBlank() } ?: "Could not reach AirLabs.")
                        }
                    }
                },
            ) { Text("Find flight") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    if (showPicker) {
        val pickerState = rememberDatePickerState(
            initialSelectedDateMillis = date.atStartOfDayIn(TimeZone.UTC).toEpochMilliseconds(),
        )
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        pickerState.selectedDateMillis?.let {
                            dateText = Instant.fromEpochMilliseconds(it).toLocalDateTime(TimeZone.UTC).date.toString()
                            lookup = Lookup.Idle
                        }
                        showPicker = false
                    },
                ) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showPicker = false }) { Text("Cancel") } },
        ) { DatePicker(state = pickerState) }
    }
}
