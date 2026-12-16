package com.aviamitech.yogiflight.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.aviamitech.yogiflight.AppModel
import com.aviamitech.yogiflight.LookupResult
import com.aviamitech.yogiflight.logic.Airline
import com.aviamitech.yogiflight.logic.Airlines
import com.aviamitech.yogiflight.logic.BadgeTone
import com.aviamitech.yogiflight.logic.CalendarFlight
import com.aviamitech.yogiflight.logic.CalendarFlights
import com.aviamitech.yogiflight.logic.FlightBadge
import com.aviamitech.yogiflight.logic.FlightMatcher
import com.aviamitech.yogiflight.logic.FlightSummary
import com.aviamitech.yogiflight.logic.Stage
import com.aviamitech.yogiflight.logic.StageState
import com.aviamitech.yogiflight.logic.TimeFmt
import com.aviamitech.yogiflight.model.AppState
import com.aviamitech.yogiflight.model.FlightSnapshot
import com.aviamitech.yogiflight.model.Progress
import com.aviamitech.yogiflight.model.TrackedFlight
import com.aviamitech.yogiflight.rememberCalendarReader
import com.aviamitech.yogiflight.resources.Res
import com.aviamitech.yogiflight.resources.ic_flight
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
import org.jetbrains.compose.resources.painterResource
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
    // True when Add flight was opened from the "From calendar" button, so it starts on the calendar list.
    var addFromCalendar by rememberSaveable { mutableStateOf(false) }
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
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                ExtendedFloatingActionButton(
                    onClick = {
                        addFromCalendar = true
                        showAdd = true
                    },
                    icon = { Icon(Icons.Filled.DateRange, contentDescription = null) },
                    text = { Text("From calendar") },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
                ExtendedFloatingActionButton(
                    onClick = {
                        addFromCalendar = false
                        showAdd = true
                    },
                    // The extended button hides its text from screen readers, so the icon carries the label.
                    icon = { Icon(Icons.Filled.Add, contentDescription = "Add flight") },
                    text = { Text("Add flight") },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                )
            }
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
                    fmt = model.messages.fmt,
                    onStage = { sending = Sending(flight.id, it) },
                    onRefresh = { model.refreshAll(force = true) },
                    onRemove = { model.removeFlight(flight.id) },
                )
            }
            item { Spacer(Modifier.height(72.dp)) }
        }
    }

    if (showAdd) AddFlightDialog(model, fromCalendar = addFromCalendar, onDismiss = { showAdd = false })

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
    fmt: TimeFmt,
    onStage: (Stage) -> Unit,
    onRefresh: () -> Unit,
    onRemove: () -> Unit,
) {
    val s = flight.snapshot
    // Greyed out once every text has gone: nothing more is expected of it.
    val finished = stages.isNotEmpty() && stages.all { it.state == StageState.SENT }
    val date = runCatching { LocalDate.parse(flight.date).format(CARD_DATE) }.getOrDefault(flight.date)
    val badge = if (s != null) FlightSummary.badge(s) else FlightBadge("Saved", BadgeTone.QUIET)
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    // A flight still in progress is the page colour with a thin outline; once finished it drops back to grey.
    val container = when {
        finished -> scheme.surfaceContainerHighest
        dark -> scheme.primaryContainer.copy(alpha = 0.55f).compositeOver(scheme.surface)
        else -> scheme.background
    }

    Card(
        modifier = Modifier.fillMaxWidth().alpha(if (finished) 0.5f else 1f),
        colors = CardDefaults.cardColors(containerColor = container),
        border = if (!finished && !dark) BorderStroke(1.dp, scheme.outlineVariant) else null,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(
                        s?.ident ?: flight.ident,
                        style = MaterialTheme.typography.titleMedium,
                        color = if (finished) scheme.onSurface else scheme.primary,
                    )
                    Text(date, style = MaterialTheme.typography.bodyMedium, color = scheme.onSurfaceVariant)
                }
                BadgePill(badge)
            }
            if (s != null) {
                RouteRow(s, fmt)
            } else {
                Text(
                    "AirLabs lists flights about 10 hours ahead; open YogiFlight nearer the time.",
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            flight.lastError?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.error) }
            FlightSummary.greeting(flight)?.let {
                Text(it, style = MaterialTheme.typography.titleSmall, color = scheme.primary)
            }
            val journey = stages.filter { it.kind in FlightSummary.JOURNEY }
            if (journey.isNotEmpty()) ProgressLine(journey, container)
            val ready = stages.filter { it.state == StageState.READY }
            if (ready.isNotEmpty()) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        "Tap to send:",
                        modifier = Modifier.align(Alignment.CenterVertically),
                        style = MaterialTheme.typography.bodyMedium,
                        color = scheme.onSurfaceVariant,
                    )
                    for (stage in ready) {
                        Button(onClick = { onStage(stage) }, modifier = Modifier.align(Alignment.CenterVertically)) {
                            Text(stage.label)
                        }
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (!finished) TextButton(onClick = onRefresh) { Text("Refresh") }
                TextButton(onClick = onRemove) { Text("Remove") }
            }
        }
    }
}

/** The flight's state in a small coloured pill: green when all is well, amber for a change, red for bad news. */
@Composable
private fun BadgePill(badge: FlightBadge) {
    val scheme = MaterialTheme.colorScheme
    val dark = isSystemInDarkTheme()
    val (fill, text) = when (badge.tone) {
        BadgeTone.GOOD -> if (dark) Color(0xFF1F4D2E) to Color(0xFFB7E4C1) else Color(0xFFD3EEDA) to Color(0xFF14532D)
        BadgeTone.WARN -> if (dark) Color(0xFF5C3D00) to Color(0xFFFFDDA8) else Color(0xFFFFE0A8) to Color(0xFF6B3F00)
        BadgeTone.BAD -> scheme.errorContainer to scheme.onErrorContainer
        BadgeTone.QUIET -> scheme.surfaceVariant to scheme.onSurfaceVariant
    }
    Surface(shape = RoundedCornerShape(50), color = fill) {
        Text(
            badge.label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            style = MaterialTheme.typography.labelLarge,
            color = text,
        )
    }
}

/** The two airports side by side, like a boarding pass: code, time, then gate. */
@Composable
private fun RouteRow(s: FlightSnapshot, fmt: TimeFmt) {
    val scheme = MaterialTheme.colorScheme
    val departed = s.progress != Progress.NONE
    val line = scheme.outline.copy(alpha = 0.6f)
    Row(verticalAlignment = Alignment.Top) {
        RouteEnd(
            code = s.origin.code,
            time = FlightSummary.departureTime(s)?.let { fmt.time(it, s.origin.timezone) },
            note = listOfNotNull(if (departed) "Departed" else "Departs", s.gateOrigin?.let { "gate $it" }).joinToString(", "),
            extra = s.scheduledDeparture?.takeIf { FlightSummary.departureMoved(s) }?.let { "was ${fmt.time(it, s.origin.timezone)}" },
            alignment = Alignment.Start,
        )
        Row(
            modifier = Modifier.weight(1f).padding(start = 12.dp, end = 12.dp, top = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            HorizontalDivider(Modifier.weight(1f), color = line)
            Icon(
                painterResource(Res.drawable.ic_flight),
                contentDescription = "to",
                // The drawing points up; turned a quarter it flies towards the arrival airport.
                modifier = Modifier.padding(horizontal = 6.dp).size(22.dp).rotate(90f),
                tint = scheme.primary,
            )
            HorizontalDivider(Modifier.weight(1f), color = line)
        }
        RouteEnd(
            code = s.destination.code,
            time = FlightSummary.arrivalTime(s)?.let { fmt.time(it, s.destination.timezone) },
            note = listOfNotNull(
                when {
                    s.progress == Progress.ARRIVED -> "Arrived"
                    s.progress == Progress.LANDED -> "Landed"
                    else -> "Arrives"
                },
                s.gateDestination?.let { "gate $it" },
            ).joinToString(", "),
            extra = s.baggageClaim?.takeIf { s.progress >= Progress.LANDED }?.let { "Baggage claim $it" },
            alignment = Alignment.End,
        )
    }
}

@Composable
private fun RouteEnd(code: String, time: String?, note: String, extra: String?, alignment: Alignment.Horizontal) {
    val scheme = MaterialTheme.colorScheme
    Column(horizontalAlignment = alignment) {
        Text(code, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text(time ?: "Time not published", style = MaterialTheme.typography.titleMedium)
        Text(note, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
        extra?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant) }
    }
}

/**
 * The journey as a line of dots. A dot is solid with a tick once its text has been sent, ringed when its
 * text is ready to send, and plain while it is still to come. [behind] is the card's colour, so an
 * empty dot hides the line under it.
 */
@Composable
private fun ProgressLine(stages: List<Stage>, behind: Color) {
    val scheme = MaterialTheme.colorScheme
    val on = scheme.primary
    val off = scheme.outline.copy(alpha = 0.55f)
    val reached = stages.indexOfLast { it.state == StageState.SENT }
    Row(Modifier.fillMaxWidth()) {
        stages.forEachIndexed { i, stage ->
            val sent = stage.state == StageState.SENT
            val ring = if (stage.state == StageState.READY) on else off
            Column(
                modifier = Modifier.weight(1f),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(24.dp).drawBehind {
                        val y = size.height / 2
                        val width = 2.dp.toPx()
                        if (i > 0) drawLine(if (i <= reached) on else off, Offset(0f, y), Offset(size.width / 2, y), width)
                        if (i < stages.lastIndex) {
                            drawLine(if (i < reached) on else off, Offset(size.width / 2, y), Offset(size.width, y), width)
                        }
                    },
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(22.dp)
                            .clip(CircleShape)
                            .background(if (sent) on else behind)
                            .border(2.dp, if (sent) on else ring, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (sent) {
                            Icon(Icons.Filled.Check, contentDescription = "sent", modifier = Modifier.size(14.dp), tint = scheme.onPrimary)
                        }
                    }
                }
                Text(
                    stage.label,
                    // Small enough that "Departed" stays on one line across six stages on a narrow phone.
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = if (sent) scheme.onSurface else scheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                )
            }
        }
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

/**
 * A drop-down of airlines in two steps: "Other airline" and the country headings come first, and choosing a
 * heading opens that country's airlines, with a Back item. "Other airline" is for any airline not listed,
 * where the full number is typed.
 */
@Composable
private fun AirlineField(airline: Airline?, onPick: (Airline?) -> Unit) {
    var open by remember { mutableStateOf(false) }
    // The country whose airlines are showing, or null for the first step.
    var group by remember { mutableStateOf<String?>(null) }
    fun close() {
        open = false
        group = null
    }
    Box(Modifier.fillMaxWidth()) {
        OutlinedButton(onClick = { open = true }, modifier = Modifier.fillMaxWidth()) {
            Text(
                airline?.label ?: "Other airline (type the full number)",
                modifier = Modifier.weight(1f),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(Icons.Filled.KeyboardArrowDown, contentDescription = "Choose airline")
        }
        DropdownMenu(expanded = open, onDismissRequest = { close() }) {
            val airlines = Airlines.GROUPS.firstOrNull { it.first == group }?.second
            if (airlines == null) {
                DropdownMenuItem(
                    text = { Text("Other airline (type the full number)") },
                    onClick = {
                        onPick(null)
                        close()
                    },
                )
                for (option in Airlines.POPULAR) {
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onPick(option)
                            close()
                        },
                    )
                }
                HorizontalDivider()
                for ((name, list) in Airlines.GROUPS) {
                    DropdownMenuItem(
                        text = { Text(name) },
                        trailingIcon = { Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "${list.size} airlines") },
                        onClick = { group = name },
                    )
                }
            } else {
                DropdownMenuItem(
                    text = { Text(group.orEmpty(), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.primary) },
                    leadingIcon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back") },
                    onClick = { group = null },
                )
                for (option in airlines) {
                    DropdownMenuItem(
                        text = { Text(option.label) },
                        onClick = {
                            onPick(option)
                            close()
                        },
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AddFlightDialog(model: AppModel, fromCalendar: Boolean, onDismiss: () -> Unit) {
    val scope = rememberCoroutineScope()
    var ident by rememberSaveable { mutableStateOf("") }
    // The airline starts as the one used last time; null is "Other airline", where the full number is typed.
    var airlineCode by rememberSaveable { mutableStateOf(model.state.value.lastAirline) }
    var origin by rememberSaveable { mutableStateOf("") }
    var dateText by rememberSaveable {
        mutableStateOf(Clock.System.now().toLocalDateTime(TimeZone.currentSystemDefault()).date.toString())
    }
    var lookup by remember { mutableStateOf<Lookup>(Lookup.Idle) }
    var showPicker by remember { mutableStateOf(false) }
    var calendarFlights by remember { mutableStateOf<List<CalendarFlight>?>(null) }
    var calendarNote by remember { mutableStateOf<String?>(null) }

    val date = LocalDate.parse(dateText)
    val airline = Airlines.byCode(airlineCode)
    val cleanIdent = FlightMatcher.normaliseIdent(Airlines.flightNumber(airline, ident))
    val cleanOrigin = origin.trim().uppercase().ifEmpty { null }

    fun startLookup(flightNumber: String, on: LocalDate, from: String?) {
        lookup = Lookup.Loading
        scope.launch {
            lookup = try {
                Lookup.Done(model.find(flightNumber, on, from))
            } catch (e: Exception) {
                Lookup.Failed(e.message?.takeIf { it.isNotBlank() } ?: "Could not reach AirLabs.")
            }
        }
    }

    val readCalendar = rememberCalendarReader { found ->
        if (found == null) {
            calendarNote = "Calendar access was not allowed."
        } else {
            calendarNote = null
            calendarFlights = CalendarFlights.untracked(found, model.state.value.flights)
        }
    }

    fun openCalendar() {
        if (!readCalendar()) calendarNote = "The calendar is not available on this phone."
    }

    LaunchedEffect(Unit) { if (fromCalendar) openCalendar() }

    // Fills the form from a calendar flight and looks it up straight away.
    fun useCalendarFlight(flight: CalendarFlight) {
        val known = Airlines.byCode(flight.airline)
        airlineCode = known?.code
        ident = if (known != null) flight.number else flight.airline + flight.number
        origin = flight.origin.orEmpty()
        dateText = flight.date().toString()
        calendarFlights = null
        startLookup(flight.ident, flight.date(), flight.origin)
    }

    fun save(snapshot: FlightSnapshot?, from: String? = cleanOrigin) {
        model.addFlight(cleanIdent, date, from, snapshot)
        model.setLastAirline(airlineCode)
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
                OutlinedButton(onClick = ::openCalendar, modifier = Modifier.fillMaxWidth()) { Text("Find in my calendar") }
                calendarNote?.let { Text(it, color = MaterialTheme.colorScheme.error) }
                AirlineField(
                    airline = airline,
                    onPick = {
                        airlineCode = it?.code
                        lookup = Lookup.Idle
                    },
                )
                OutlinedTextField(
                    value = ident,
                    onValueChange = {
                        ident = it
                        lookup = Lookup.Idle
                    },
                    label = { Text(if (airline != null) "Flight number" else "Full flight number") },
                    placeholder = { Text(if (airline != null) "1006" else "UA123") },
                    supportingText = airline?.let { { Text(if (cleanIdent.length > it.code.length) "Looks up $cleanIdent" else "Just the number, such as 1006") } },
                    singleLine = true,
                    keyboardOptions = if (airline != null) {
                        KeyboardOptions(keyboardType = KeyboardType.Number)
                    } else {
                        KeyboardOptions(capitalization = KeyboardCapitalization.Characters)
                    },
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
                onClick = { startLookup(cleanIdent, date, cleanOrigin) },
            ) { Text("Find flight") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )

    calendarFlights?.let { list ->
        AlertDialog(
            onDismissRequest = { calendarFlights = null },
            title = { Text("Flights in your calendar") },
            text = {
                if (list.isEmpty()) {
                    Text("No flights that are not already added were found in the next four months. Gmail adds flights to the calendar from booking emails.")
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        for (flight in list) {
                            OutlinedCard(onClick = { useCalendarFlight(flight) }, modifier = Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    Text("${flight.airline} ${flight.number}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "${flight.originCity ?: flight.origin ?: "From ?"} to ${flight.destination}",
                                        style = MaterialTheme.typography.bodyMedium,
                                    )
                                    Text(
                                        flight.date().format(CARD_DATE),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { calendarFlights = null }) { Text("Close") } },
        )
    }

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
