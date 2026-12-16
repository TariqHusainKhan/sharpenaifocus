package com.sharpenfocus.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = Store(this)
        setContent { SFTheme { App(store) } }
    }
}

const val DONATE_URL = "https://razorpay.me/@tariqhusainkhan"

/** Shared UI state: bump [version] after any change so screens re-read the store. */
class Ui(val store: Store) {
    var version by mutableIntStateOf(0)
    var unlock by mutableStateOf<Pair<String, () -> Unit>?>(null)
    fun refresh() { version++ }
}

@Composable
fun App(store: Store) {
    val ui = remember { Ui(store) }
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) { while (true) { delay(1000); now = System.currentTimeMillis() } }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { ui.refresh() }
    ui.version

    Surface(Modifier.fillMaxSize(), color = C.bg) {
        when {
            !store.consentGiven -> Disclosure { store.consentGiven = true; ui.refresh() }
            !store.hasAccount && !store.lockSkipped -> LockSetup(store, allowSkip = true) { ui.refresh() }
            else -> MainTabs(ui, now)
        }
        ui.unlock?.let { (reason, action) ->
            UnlockDialog(store, reason, onDismiss = { ui.unlock = null }) { ui.unlock = null; action(); ui.refresh() }
        }
    }
}


/**
 * Runs [action] if it is allowed. Anything that weakens blocking needs the lock and a typed quote,
 * and is refused outright during a nuclear session.
 */
fun Ui.guarded(ctx: android.content.Context, reason: String, action: () -> Unit) {
    if (store.nuclear()) { Toast.makeText(ctx, "Nuclear mode is on. The only way out is through.", Toast.LENGTH_LONG).show(); return }
    unlock = reason to action
}

// ---------------------------------------------------------------- onboarding

@Composable
fun Disclosure(onAccept: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Spacer(Modifier.height(12.dp))
        Image(painterResource(R.drawable.logo), null, Modifier.size(84.dp))
        Eyebrow("Before you start")
        Heading("SharpenFocus uses the Accessibility Service", 24)
        Card {
            Body("To block the apps, websites and keywords you choose, SharpenFocus uses Android's Accessibility Service API. With it, the app can:")
            Body("• See which app is open, so it can block the apps on your list.")
            Body("• Read the web address in supported browsers, so it can block your sites and keywords.")
            Body("• Detect the YouTube Shorts and Instagram Reels screens, if you switch those blockers on.")
            Body("• Go to your home screen and show the SharpenFocus block page.")
        }
        Card {
            Eyebrow("What it never does")
            Body("It does not read your messages, passwords or anything you type. It does not record your screen. It stores no browsing history and sends nothing off your phone. There are no accounts, servers, ads or trackers.")
        }
        Body("You can turn the service off at any time in Android Settings › Accessibility (except during a nuclear session if you switch on the Settings guard).", C.muted, 13)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            GhostButton("No thanks") { (ctx as? ComponentActivity)?.finish() }
            NeonButton("I agree", Modifier.weight(1f)) { onAccept() }
        }
    }
}

@Composable
fun LockSetup(store: Store, allowSkip: Boolean, onDone: () -> Unit) {
    var user by remember { mutableStateOf("") }
    var p1 by remember { mutableStateOf("") }
    var p2 by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).imePadding().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Spacer(Modifier.height(12.dp))
        Eyebrow("Set up your lock")
        Heading("Make it hard to quit on yourself.", 24)
        Body("You'll need this username and password, plus a quote you type out by hand, to end a session early or unblock anything. It stays on this phone. There's no reset, so choose something you'll remember.", C.muted)
        OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text("Username") }, singleLine = true, colors = sfFieldColors())
        OutlinedTextField(p1, { p1 = it }, Modifier.fillMaxWidth(), label = { Text("Password (8+ characters)") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = sfFieldColors())
        OutlinedTextField(p2, { p2 = it }, Modifier.fillMaxWidth(), label = { Text("Repeat password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), colors = sfFieldColors())
        err?.let { Body(it, C.danger) }
        NeonButton("Create lock", Modifier.fillMaxWidth()) {
            err = when {
                user.isBlank() -> "Choose a username."
                p1.length < 8 -> "Use at least 8 characters."
                p1 != p2 -> "The passwords don't match."
                else -> null
            }
            // Hashing takes a moment, so it runs off the main thread.
            if (err == null && !busy) { busy = true; scope.launch { withContext(Dispatchers.Default) { store.createAccount(user, p1) }; onDone() } }
        }
        if (allowSkip) TextButton({ store.lockSkipped = true; onDone() }) { Text("Skip for now (a typed quote will still be needed)", color = C.muted) }
    }
}

// ---------------------------------------------------------------- unlock challenge

@Composable
fun UnlockDialog(store: Store, reason: String, onDismiss: () -> Unit, onUnlocked: () -> Unit) {
    val quote = remember { randomQuote(70) }
    var user by remember { mutableStateOf("") }
    var pass by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    AlertDialog(
        onDismissRequest = onDismiss, containerColor = C.panel,
        title = { Column { Eyebrow("Unlock"); Spacer(Modifier.height(6.dp)); Heading(reason, 19) } },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Body("Take a breath. If this is really needed, prove it.", C.muted)
                if (store.hasAccount) {
                    OutlinedTextField(user, { user = it }, Modifier.fillMaxWidth(), label = { Text("Username") }, singleLine = true, colors = sfFieldColors())
                    OutlinedTextField(pass, { pass = it }, Modifier.fillMaxWidth(), label = { Text("Password") }, singleLine = true, visualTransformation = PasswordVisualTransformation(), colors = sfFieldColors())
                }
                Body("Then type this out exactly. No pasting.", C.muted, 13)
                Text("“${quote.text}”", color = C.peach, fontSize = 15.sp, lineHeight = 21.sp)
                OutlinedTextField(typed, { if (it.length - typed.length <= MAX_TYPED_JUMP) typed = it }, Modifier.fillMaxWidth().heightIn(min = 100.dp), placeholder = { Text("Type the quote here") }, colors = sfFieldColors())
                err?.let { Body(it, C.danger) }
            }
        },
        confirmButton = {
            GhostButton("Unlock", enabled = !busy) {
                if (!sameText(typed, quote.text)) { err = "The quote doesn't match yet."; return@GhostButton }
                busy = true
                scope.launch {
                    val ok = !store.hasAccount || withContext(Dispatchers.Default) { store.checkLogin(user, pass) }
                    busy = false
                    if (ok) onUnlocked() else err = "Wrong username or password."
                }
            }
        },
        dismissButton = { NeonButton("Stay focused", onClick = onDismiss) },
    )
}

// ---------------------------------------------------------------- tabs

@Composable
fun MainTabs(ui: Ui, now: Long) {
    var tab by rememberSaveable { mutableIntStateOf(0) }
    val tabs = listOf("Focus", "Block", "Stats", "More")
    Scaffold(
        containerColor = C.bg,
        topBar = {
            Row(Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.logo), null, Modifier.size(30.dp))
                Spacer(Modifier.width(10.dp))
                Text("SHARPENFOCUS", color = C.neon, fontFamily = Mono, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, modifier = Modifier.weight(1f))
                val on = ui.store.blocking()
                Text(if (on) "ON" else "OFF", color = if (on) C.ink else C.muted, fontFamily = Mono, fontWeight = FontWeight.Bold, fontSize = 11.sp,
                    modifier = Modifier.background(if (on) C.neon else C.panel2, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 3.dp))
            }
        },
        bottomBar = {
            NavigationBar(containerColor = C.panel) {
                tabs.forEachIndexed { i, t ->
                    NavigationBarItem(
                        selected = tab == i, onClick = { tab = i },
                        icon = { Text(listOf("◎", "⛨", "▲", "≡")[i], fontSize = 18.sp) },
                        label = { Text(t.uppercase(), fontFamily = Mono, fontSize = 10.sp, letterSpacing = 1.sp) },
                        colors = NavigationBarItemDefaults.colors(selectedIconColor = C.ink, indicatorColor = C.neon, selectedTextColor = C.neon, unselectedIconColor = C.muted, unselectedTextColor = C.muted)
                    )
                }
            }
        }
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (tab) {
                0 -> FocusTab(ui, now)
                1 -> BlockTab(ui)
                2 -> StatsTab(ui)
                else -> MoreTab(ui)
            }
        }
    }
}

@Composable
fun ServiceBanner() {
    val ctx = LocalContext.current
    if (BlockerService.isEnabled(ctx)) return
    Card(Modifier.border(1.dp, C.danger, RoundedCornerShape(8.dp))) {
        Eyebrow("Blocking is not switched on", C.danger)
        Body("Turn on SharpenFocus in Accessibility settings. Look under Installed apps or Downloaded apps, open SharpenFocus blocker and switch it on.")
        Body("On Android 13 and newer, if the switch is greyed out: open App info for SharpenFocus, tap ⋮ in the top corner, choose Allow restricted settings, then try again.", C.muted, 13)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NeonButton("Open settings") { ctx.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
            GhostButton("App info") { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName))) }
        }
    }
}

@Composable
fun FocusTab(ui: Ui, now: Long) {
    val s = ui.store
    val ctx = LocalContext.current
    var nuclear by remember { mutableStateOf(false) }
    var custom by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf<Int?>(null) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        ServiceBanner()
        if (s.sessionActive()) {
            Card {
                Eyebrow(if (s.sessionNuclear) "Nuclear deep work" else "In deep work", if (s.sessionNuclear) C.danger else C.neon)
                Text(fmtDuration(s.sessionEndsAt - now), color = C.peach, fontFamily = Mono, fontWeight = FontWeight.ExtraBold, fontSize = 46.sp)
                val total = (s.sessionEndsAt - s.sessionStartedAt).coerceAtLeast(1)
                LinearProgressIndicator(progress = { ((now - s.sessionStartedAt).toFloat() / total).coerceIn(0f, 1f) }, Modifier.fillMaxWidth().height(6.dp), color = C.neon, trackColor = C.panel2)
                if (s.sessionNuclear) Body("Nuclear mode is on. The only way out is through.", C.muted)
                else GhostButton("End session early") { ui.guarded(ctx, "End your deep work session?") { s.endSession() } }
            }
        } else {
            Card {
                Eyebrow("Deep work session")
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    listOf(1, 2, 3).forEach { h ->
                        Column(
                            Modifier.weight(1f).border(1.dp, C.line, RoundedCornerShape(6.dp)).background(C.panel2, RoundedCornerShape(6.dp))
                                .clickable { if (nuclear) confirm = h * 60 else { s.startSession(h * 60, false); ui.refresh() } }.padding(vertical = 14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("$h", color = C.peach, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp)
                            Text(if (h == 1) "HOUR" else "HOURS", style = monoLabel)
                        }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(custom, { custom = it.filter(Char::isDigit).take(3) }, Modifier.weight(1f), placeholder = { Text("Custom minutes") }, singleLine = true, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), colors = sfFieldColors())
                    GhostButton("Start", enabled = (custom.toIntOrNull() ?: 0) in 1..720) {
                        val m = custom.toInt(); if (nuclear) confirm = m else { s.startSession(m, false); ui.refresh() }
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Nuclear mode", color = C.peach, fontWeight = FontWeight.Bold)
                        Body("No way to stop early or unblock anything, not even with your password.", C.muted, 13)
                    }
                    Switch(nuclear, { nuclear = it }, colors = sfSwitchColors())
                }
            }
        }

        Card {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Always on", color = C.peach, fontWeight = FontWeight.Bold)
                    Body("Block your apps and sites all the time, not only in sessions.", C.muted, 13)
                }
                Switch(s.alwaysOn, { on -> if (on) { s.alwaysOn = true; ui.refresh() } else ui.guarded(ctx, "Turn off always-on blocking?") { s.alwaysOn = false } }, colors = sfSwitchColors())
            }
        }
        ScheduleCard(ui)

        Card {
            Eyebrow("Today")
            Body("Blocked ${s.blocksToday} time${if (s.blocksToday == 1) "" else "s"} · pulled yourself back ${s.resistedToday} time${if (s.resistedToday == 1) "" else "s"} · ${s.streak}-day streak", C.text)
        }
    }

    confirm?.let { m ->
        AlertDialog(
            onDismissRequest = { confirm = null }, containerColor = C.panel,
            title = { Column { Eyebrow("Nuclear mode", C.danger); Spacer(Modifier.height(6.dp)); Heading("Lock yourself in for ${fmtDuration(m * 60_000L)}?", 19) } },
            text = { Body("For this whole session you can't end it, remove anything from your block lists or turn protections off. Your password won't help.") },
            confirmButton = { NeonButton("Lock me in", danger = true) { s.startSession(m, true); confirm = null; ui.refresh() } },
            dismissButton = { GhostButton("Cancel") { confirm = null } },
        )
    }
}

@Composable
fun ScheduleCard(ui: Ui) {
    val s = ui.store
    val ctx = LocalContext.current
    fun label(m: Int) = "%02d:%02d".format(m / 60, m % 60)
    fun pick(initial: Int, set: (Int) -> Unit) =
        android.app.TimePickerDialog(ctx, { _, h, min -> set(h * 60 + min); ui.refresh() }, initial / 60, initial % 60, true).show()
    Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Daily focus schedule", color = C.peach, fontWeight = FontWeight.Bold)
                Body("Block automatically every day from ${label(s.scheduleStart)} to ${label(s.scheduleEnd)}.", C.muted, 13)
            }
            Switch(s.scheduleOn, { on -> if (on) { s.scheduleOn = true; ui.refresh() } else ui.guarded(ctx, "Turn off your focus schedule?") { s.scheduleOn = false } }, colors = sfSwitchColors())
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            // Changing times while the schedule is running counts as weakening it.
            val edit: (() -> Unit) -> Unit = { a -> if (s.scheduleActive()) ui.guarded(ctx, "Change your running schedule?", a) else a() }
            GhostButton("From ${label(s.scheduleStart)}") { edit { pick(s.scheduleStart) { s.scheduleStart = it } } }
            GhostButton("To ${label(s.scheduleEnd)}") { edit { pick(s.scheduleEnd) { s.scheduleEnd = it } } }
        }
    }
}

// ---------------------------------------------------------------- block lists

data class AppEntry(val pkg: String, val label: String, val icon: ImageBitmap?)

@Composable
fun BlockTab(ui: Ui) {
    var sub by rememberSaveable { mutableIntStateOf(0) }
    Column(Modifier.fillMaxSize()) {
        TabRow(sub, containerColor = C.bg, contentColor = C.neon) {
            listOf("Apps", "Websites", "Keywords", "Protect").forEachIndexed { i, t ->
                Tab(sub == i, { sub = i }, text = { Text(t.uppercase(), fontFamily = Mono, fontSize = 11.sp) }, selectedContentColor = C.neon, unselectedContentColor = C.muted)
            }
        }
        when (sub) {
            0 -> AppsList(ui)
            1 -> TextList(ui, "site", "e.g. youtube.com", SUGGESTED_SITES, { ui.store.sites }, { ui.store.sites = it }, ::normalizeDomain,
                "Blocked in Chrome, Firefox, Edge, Brave, Samsung Internet, Opera, DuckDuckGo, Kiwi and Vivaldi during sessions, schedules or always-on.")
            2 -> TextList(ui, "keyword", "e.g. gameplay", emptyList(), { ui.store.keywords }, { ui.store.keywords = it }, { it.trim().lowercase().takeIf { k -> k.length >= 3 } },
                "Any web address or search containing a keyword is blocked, at all times.")
            else -> ProtectList(ui)
        }
    }
}

@Composable
fun AppsList(ui: Ui) {
    val ctx = LocalContext.current
    var apps by remember { mutableStateOf<List<AppEntry>?>(null) }
    var q by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        apps = withContext(Dispatchers.IO) {
            val pm = ctx.packageManager
            pm.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0)
                .map { it.activityInfo.packageName to it }.distinctBy { it.first }
                .filter { it.first != ctx.packageName }
                .map { (pkg, ri) -> AppEntry(pkg, ri.loadLabel(pm).toString(), runCatching { ri.loadIcon(pm).toBitmap(96, 96).asImageBitmap() }.getOrNull()) }
                .sortedBy { it.label.lowercase() }
        }
    }
    val blocked = ui.store.apps.also { ui.version }
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(q, { q = it }, Modifier.fillMaxWidth(), placeholder = { Text("Search apps") }, singleLine = true, colors = sfFieldColors())
        Spacer(Modifier.height(6.dp))
        Text("${blocked.size} BLOCKED", style = monoLabel.copy(color = C.neon))
        val list = apps
        if (list == null) Box(Modifier.fillMaxSize(), Alignment.Center) { CircularProgressIndicator(color = C.neon) }
        else LazyColumn(Modifier.fillMaxSize()) {
            val shown = list.filter { q.isBlank() || it.label.contains(q, true) }.sortedByDescending { it.pkg in blocked }
            items(shown, key = { it.pkg }) { a ->
                val on = a.pkg in blocked
                Row(Modifier.fillMaxWidth().clickable {
                    if (!on) { ui.store.apps = blocked + a.pkg; ui.refresh() }
                    else ui.guarded(ctx, "Unblock ${a.label}?") { ui.store.apps = ui.store.apps - a.pkg }
                }.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                    a.icon?.let { Image(it, null, Modifier.size(36.dp)) } ?: Spacer(Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(a.label, color = if (on) C.peach else C.text, fontWeight = if (on) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.weight(1f))
                    Checkbox(on, null, colors = CheckboxDefaults.colors(checkedColor = C.neon, checkmarkColor = C.ink, uncheckedColor = C.line))
                }
            }
        }
    }
}

@Composable
fun TextList(ui: Ui, noun: String, hint: String, suggestions: List<String>, get: () -> Set<String>, set: (Set<String>) -> Unit, clean: (String) -> String?, note: String) {
    val ctx = LocalContext.current
    var input by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    val items = get().also { ui.version }.sorted()
    fun add(v: String) { val c = clean(v); if (c == null) err = "That doesn't look like a valid $noun." else { set(get() + c); input = ""; err = null; ui.refresh() } }
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        item {
            Spacer(Modifier.height(12.dp))
            Body(note, C.muted, 13)
            Spacer(Modifier.height(8.dp))
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(input, { input = it }, Modifier.weight(1f), placeholder = { Text(hint) }, singleLine = true, colors = sfFieldColors())
                NeonButton("Add") { add(input) }
            }
            err?.let { Body(it, C.danger) }
            val left = suggestions.filter { it !in items }
            if (left.isNotEmpty()) {
                Spacer(Modifier.height(6.dp))
                Text("QUICK ADD", style = monoLabel)
                FlowRowCompat(left) { sgg -> AssistChip({ add(sgg) }, { Text("+ $sgg", color = C.text) }, border = AssistChipDefaults.assistChipBorder(true, borderColor = C.line)) }
            }
            Spacer(Modifier.height(6.dp))
            Text("${items.size} BLOCKED", style = monoLabel.copy(color = C.neon))
        }
        items(items, key = { it }) { v ->
            Row(Modifier.fillMaxWidth().background(C.panel, RoundedCornerShape(6.dp)).border(1.dp, C.line, RoundedCornerShape(6.dp)).padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(v, color = C.peach, modifier = Modifier.weight(1f))
                TextButton({ ui.guarded(ctx, "Unblock $v?") { set(get() - v) } }) { Text("REMOVE", color = C.muted, fontFamily = Mono, fontSize = 11.sp) }
            }
        }
        item { Spacer(Modifier.height(20.dp)) }
    }
}

@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
fun <T> FlowRowCompat(items: List<T>, content: @Composable (T) -> Unit) =
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) { items.forEach { content(it) } }

@Composable
fun ProtectList(ui: Ui) {
    val s = ui.store
    val ctx = LocalContext.current
    ui.version
    @Composable
    fun row(title: String, desc: String, value: Boolean, set: (Boolean) -> Unit) = Card {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Text(title, color = C.peach, fontWeight = FontWeight.Bold); Body(desc, C.muted, 13) }
            Switch(value, { on -> if (on) { set(true); ui.refresh() } else ui.guarded(ctx, "Turn off $title?") { set(false) } }, colors = sfSwitchColors())
        }
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        row("Adult content filter", "Blocks common adult sites and searches in supported browsers, all the time.", s.adultFilter) { s.adultFilter = it }
        row("Block YouTube Shorts", "Sends you out of the Shorts player but keeps normal YouTube videos usable.", s.blockShorts) { s.blockShorts = it }
        row("Block Instagram Reels", "Sends you out of the Reels feed but keeps messages and posts usable.", s.blockReels) { s.blockReels = it }
        row("Block other browsers", "During focus time, blocks browsers SharpenFocus can't read, so your site list can't be dodged.", s.blockOtherBrowsers) { s.blockOtherBrowsers = it }
        row("Settings guard in nuclear mode", "During a nuclear session, keeps you out of the Settings pages where SharpenFocus could be switched off or uninstalled. Off by default.", s.settingsGuard) { s.settingsGuard = it }
        Body("Shorts and Reels detection depends on how those apps are built, and may stop working after one of them updates.", C.muted, 12)
    }
}

// ---------------------------------------------------------------- stats & more

@Composable
fun StatsTab(ui: Ui) {
    val s = ui.store
    ui.version
    @Composable
    fun stat(value: String, label: String, m: Modifier) = Column(m.background(C.panel, RoundedCornerShape(8.dp)).border(1.dp, C.line, RoundedCornerShape(8.dp)).padding(16.dp)) {
        Text(value, color = C.peach, fontWeight = FontWeight.ExtraBold, fontSize = 32.sp)
        Text(label.uppercase(), style = monoLabel)
    }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Heading("Your focus")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            stat("${s.streak}", "Day streak", Modifier.weight(1f))
            stat("%.1f".format(s.focusMinutes / 60.0), "Focus hours", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            stat("${s.sessionsDone}", "Sessions done", Modifier.weight(1f))
            stat("${s.resistedTotal}", "Times pulled back", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            stat("${s.blocksToday}", "Blocks today", Modifier.weight(1f))
            stat("${s.resistedToday}", "Recommits today", Modifier.weight(1f))
        }
        Body("Every number is counted on this phone only.", C.muted, 13)
    }
}

@Composable
fun MoreTab(ui: Ui) {
    val s = ui.store
    val ctx = LocalContext.current
    var setup by remember { mutableStateOf(false) }
    ui.version
    if (setup) { LockSetup(s, allowSkip = false) { setup = false; ui.refresh() }; return }
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Card {
            Eyebrow("Your lock")
            Body(if (s.hasAccount) "Locked by ${s.username}. Unlocking needs your password and a typed quote." else "No lock yet. Unblocking only asks for a typed quote.")
            GhostButton(if (s.hasAccount) "Change lock" else "Create lock") { if (s.hasAccount) ui.guarded(ctx, "Change your lock?") { setup = true } else setup = true }
        }
        Card {
            Eyebrow("SharpenFocus Pro", C.peach)
            Heading("Coming with the Play Store launch", 18)
            Body("Everything you see now stays free. Pro will add the extras: multiple schedules, per-app daily time limits, VPN-based blocking for every browser, an accountability partner and phone + Chrome sync. It will be priced for students.", C.muted)
        }
        if (BuildConfig.EXTERNAL_DONATE) Card {
            Eyebrow("Support the developer")
            Body("SharpenFocus is built by one person, for students and deep learners. If it helps you, you can chip in any amount.")
            NeonButton("♥ Support on Razorpay") { ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(DONATE_URL))) }
        }
        Card {
            Eyebrow("Privacy")
            Body("Everything stays on this phone: your lists, your lock and your stats. No accounts, servers, ads or trackers. The Accessibility Service is only used to detect the apps, sites and screens you chose to block.", C.muted)
        }
        Text("SharpenFocus ${BuildConfig.VERSION_NAME}", style = monoLabel)
    }
}
