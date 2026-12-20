package com.bethub.app

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

@Composable
private fun ScreenColumn(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = content
    )
}

@Composable
private fun Muted(text: String, size: Int = 12) =
    Text(text, fontSize = size.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

// =============================================================== HOME
@Composable
fun HomeScreen(store: Store) {
    var showHistory by remember { mutableStateOf(false) }
    if (showHistory) {
        HistoryScreen(store) { showHistory = false }
        return
    }
    val d = store.data
    val betting = d.sites.filter { !it.isStream }
    var siteName by remember { mutableStateOf(betting.firstOrNull()?.name ?: "") }
    var amount by remember { mutableStateOf("") }
    var warning by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(store.pendingStake) {
        store.pendingStake?.let { amount = it.roundToInt().toString(); store.pendingStake = null }
    }

    val day = store.todayStart()
    val month = store.monthStart()
    val ts = store.total(Kind.STAKE, day)
    val tw = store.total(Kind.WIN, day)
    val ms = store.total(Kind.STAKE, month)
    val mw = store.total(Kind.WIN, month)
    val net = mw - ms

    ScreenColumn {
        Text("Hello, ${store.user ?: ""}", fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Muted("Here is where your money stands.", 14)

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Staked today", money(ts), Modifier.weight(1f))
            StatTile("Won today", money(tw), Modifier.weight(1f), Emerald)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StatTile("Staked this month", money(ms), Modifier.weight(1f))
            StatTile("Won this month", money(mw), Modifier.weight(1f), Emerald)
        }
        StatTile("Net this month", (if (net >= 0) "+" else "") + money(net), Modifier.fillMaxWidth(),
            if (net >= 0) Emerald else Danger)

        AppCard {
            Text("Limits", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (d.budget > 0) {
                val f = (ms / d.budget).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth(),
                    color = if (f >= 1f) Danger else Emerald)
                Muted("Monthly budget: ${money(ms)} of ${money(d.budget)}")
            }
            if (d.dailyLimit > 0) {
                val f = (ts / d.dailyLimit).toFloat().coerceIn(0f, 1f)
                LinearProgressIndicator(progress = { f }, modifier = Modifier.fillMaxWidth(),
                    color = if (f >= 1f) Danger else Gold)
                Muted("Daily stake limit: ${money(ts)} of ${money(d.dailyLimit)}")
            }
            if (d.budget <= 0 && d.dailyLimit <= 0)
                Muted("Set a monthly budget and a daily stake limit in Settings. BetHub warns you when you pass them.")
        }

        AppCard {
            Text("Quick log", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Dropdown(betting.map { it.name }, siteName, { siteName = it })
            OutlinedTextField(
                value = amount, onValueChange = { amount = it }, label = { Text("Amount") }, singleLine = true,
                keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = androidx.compose.ui.text.input.KeyboardType.Decimal),
                shape = RoundedCornerShape(12.dp), modifier = Modifier.fillMaxWidth()
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Log stake", {
                    val v = amount.replace(",", "").toDoubleOrNull() ?: 0.0
                    if (v > 0 && siteName.isNotEmpty()) { warning = store.log(siteName, Kind.STAKE, v); amount = "" }
                }, Modifier.weight(1f), color = Gold)
                PrimaryButton("Log win", {
                    val v = amount.replace(",", "").toDoubleOrNull() ?: 0.0
                    if (v > 0 && siteName.isNotEmpty()) { warning = store.log(siteName, Kind.WIN, v); amount = "" }
                }, Modifier.weight(1f))
            }
        }

        AppCard {
            Text("This month by site", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            betting.forEach { s ->
                val st = store.total(Kind.STAKE, month, s.name)
                val wn = store.total(Kind.WIN, month, s.name)
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(s.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Net ${if (wn - st >= 0) "+" else ""}${money(wn - st)}",
                            color = if (wn - st >= 0) Emerald else Danger, fontWeight = FontWeight.SemiBold)
                        Muted("Staked ${money(st)} · Won ${money(wn)}", 11)
                    }
                }
                HorizontalDivider()
            }
        }

        SoftButton("Bets history", { showHistory = true }, Modifier.fillMaxWidth())
    }

    warning?.let {
        AlertDialog(
            onDismissRequest = { warning = null },
            confirmButton = { TextButton(onClick = { warning = null }) { Text("OK") } },
            title = { Text("Limit warning") }, text = { Text(it) }
        )
    }
}

// =============================================================== HISTORY
@Composable
fun HistoryScreen(store: Store, onBack: () -> Unit) {
    BackHandler { onBack() }
    val ctx = LocalContext.current
    var offset by remember { mutableIntStateOf(0) }
    val cal = Calendar.getInstance().apply { add(Calendar.MONTH, offset) }
    val title = SimpleDateFormat("LLLL yyyy", Locale.getDefault()).format(cal.time)
    val entries = store.data.entries.filter {
        val c = Calendar.getInstance().apply { timeInMillis = it.time }
        c.get(Calendar.YEAR) == cal.get(Calendar.YEAR) && c.get(Calendar.MONTH) == cal.get(Calendar.MONTH)
    }.sortedByDescending { it.time }
    val df = SimpleDateFormat("d MMM, HH:mm", Locale.getDefault())

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = onBack) { Text("‹ Back") }
            Spacer(Modifier.weight(1f))
            TextButton(onClick = {
                val csv = StringBuilder("date,site,type,amount\n")
                entries.reversed().forEach {
                    csv.append("${Date(it.time)},${it.site.replace(",", " ")},${it.kind.name.lowercase()},${it.amount}\n")
                }
                val i = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "BetHub $title")
                    putExtra(Intent.EXTRA_TEXT, csv.toString())
                }
                ctx.startActivity(Intent.createChooser(i, "Export CSV"))
            }) { Text("Export CSV") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = { offset-- }) { Icon(Icons.Filled.ArrowBack, "Previous month") }
            Text(title, Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 18.sp,
                textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            IconButton(onClick = { offset++ }) { Icon(Icons.Filled.ArrowForward, "Next month") }
        }
        if (entries.isEmpty()) Muted("Nothing logged this month.", 14)
        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(entries, key = { it.id }) { e ->
                AppCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(e.site, fontWeight = FontWeight.Medium)
                            Muted(df.format(Date(e.time)), 11)
                        }
                        Text((if (e.kind == Kind.WIN) "+" else "-") + money(e.amount),
                            color = if (e.kind == Kind.WIN) Emerald else Danger, fontWeight = FontWeight.SemiBold)
                        IconButton(onClick = {
                            store.update { d -> d.copy(entries = d.entries.filter { it.id != e.id }) }
                        }) { Icon(Icons.Filled.Delete, "Delete") }
                    }
                }
            }
        }
    }
}

// =============================================================== SITES
@Composable
fun SitesScreen(store: Store, onOpen: (Site) -> Unit) {
    var showAdd by remember { mutableStateOf(false) }
    val sites = store.data.sites
    ScreenColumn {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Sites", Modifier.weight(1f), fontSize = 26.sp, fontWeight = FontWeight.Bold)
            FilledTonalButton(onClick = { showAdd = true }) { Icon(Icons.Filled.Add, null); Spacer(Modifier.width(6.dp)); Text("Add") }
        }
        SiteList("Betting sites", sites.filter { !it.isStream }, store, onOpen)
        SiteList("Live TV and scores", sites.filter { it.isStream }, store, onOpen)
        Muted("Sites open inside BetHub and stay open while you switch between them. You log in on the site's own page, so BetHub never sees your betting password.")
    }
    if (showAdd) AddSiteDialog(store, false) { showAdd = false }
}

@Composable
private fun SiteList(title: String, list: List<Site>, store: Store, onOpen: (Site) -> Unit) {
    AppCard {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 17.sp)
        if (list.isEmpty()) Muted("None yet.")
        list.forEach { s ->
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                TextButton(onClick = { onOpen(s) }, modifier = Modifier.weight(1f), contentPadding = PaddingValues(0.dp)) {
                    Column(Modifier.fillMaxWidth()) {
                        Text(s.name, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurface)
                        Muted(s.url, 11)
                    }
                }
                IconButton(onClick = {
                    WebCache.forget(s.id)
                    store.update { d -> d.copy(sites = d.sites.filter { it.id != s.id }) }
                }) { Icon(Icons.Filled.Delete, "Delete") }
            }
            HorizontalDivider()
        }
    }
}

@Composable
fun AddSiteDialog(store: Store, defaultStream: Boolean, onDone: () -> Unit) {
    var name by remember { mutableStateOf(if (defaultStream) "Live TV: " else "") }
    var url by remember { mutableStateOf("https://") }
    var stream by remember { mutableStateOf(defaultStream) }
    AlertDialog(
        onDismissRequest = onDone,
        title = { Text(if (stream) "Add live TV site" else "Add site") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                TextFieldRow("Name (e.g. betPawa)", name) { name = it }
                TextFieldRow("Web address", url) { url = it }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Live TV / score site", Modifier.weight(1f))
                    Switch(checked = stream, onCheckedChange = { stream = it })
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = name.isNotBlank() && url.length > 3,
                onClick = {
                    var n = name.trim()
                    if (stream && !n.startsWith("live", ignoreCase = true)) n = "Live TV: $n"
                    store.update { d -> d.copy(sites = d.sites + Site(name = n, url = url.trim(), isStream = stream)) }
                    onDone()
                }
            ) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDone) { Text("Cancel") } }
    )
}

// =============================================================== LIVE
@Composable
fun LiveScreen(store: Store, onOpen: (Site) -> Unit) {
    val scope = rememberCoroutineScope()
    val d = store.data
    val streams = d.sites.filter { it.isStream }
    var streamName by remember { mutableStateOf(streams.firstOrNull()?.name ?: "") }
    var showAdd by remember { mutableStateOf(false) }
    var home by remember { mutableStateOf("") }
    var away by remember { mutableStateOf("") }
    var pick by remember { mutableIntStateOf(0) }
    var odds by remember { mutableDoubleStateOf(2.0) }
    var stake by remember { mutableDoubleStateOf(0.0) }
    var siteName by remember { mutableStateOf("") }
    var tgStatus by remember { mutableStateOf("") }

    ScreenColumn {
        Text("Live watch", fontSize = 26.sp, fontWeight = FontWeight.Bold)

        AppCard {
            Text("1  Watch live games here", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (streams.isEmpty()) Muted("No live TV site yet. Add one, for example SelectSport, with its web address.", 13)
            else Dropdown(streams.map { it.name }, streamName, { streamName = it })
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                PrimaryButton("Watch here", {
                    streams.firstOrNull { it.name == streamName }?.let(onOpen)
                }, Modifier.weight(1f), enabled = streams.isNotEmpty())
                SoftButton("Add stream site", { showAdd = true }, Modifier.weight(1f))
            }
            Muted("The site opens inside BetHub. Log in with your own account on the site. Use only sites that are legal to stream from where you are.")
        }

        AppCard {
            Text("2  Add the bet you placed", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            TextFieldRow("Home team", home) { home = it }
            TextFieldRow("Away team", away) { away = it }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Home (1)", "Draw (X)", "Away (2)").forEachIndexed { i, t ->
                    FilterChip(selected = pick == i, onClick = { pick = i }, label = { Text(t) })
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumField("Odds I took", odds, Modifier.weight(1f)) { odds = it }
                NumField("Stake (amount)", stake, Modifier.weight(1f)) { stake = it }
            }
            TextFieldRow("Site (optional)", siteName) { siteName = it }
            PrimaryButton("Add bet", {
                store.update { s ->
                    s.copy(watched = s.watched + WatchedBet(home = home.trim(), away = away.trim(), pick = pick,
                        odds = odds, stake = stake, site = siteName.trim()))
                }
                home = ""; away = ""; stake = 0.0; siteName = ""
            }, Modifier.fillMaxWidth(), enabled = home.isNotBlank() && away.isNotBlank() && odds > 1)
        }

        AppCard {
            Text("3  Telegram alerts", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Alert me when my win chance falls below ${d.threshold.toInt()}%")
            Slider(
                value = d.threshold.toFloat(),
                onValueChange = { v -> store.update { it.copy(threshold = v.roundToInt().toDouble()) } },
                valueRange = 5f..60f
            )
            SoftButton("Send test alert", {
                scope.launch { tgStatus = Telegram.send(d.tgToken, d.tgChat, "BetHub test alert. Your Telegram link works.") }
            }, Modifier.fillMaxWidth())
            if (tgStatus.isNotEmpty()) Muted(tgStatus)
            Muted("Set your bot token and chat ID in Settings. While a match is on, update its score and minute below. BetHub re-estimates the chance and messages you when it drops under your line.")
        }

        Text("My watched bets", fontWeight = FontWeight.Bold, fontSize = 17.sp)
        if (d.watched.isEmpty()) Muted("Add a bet, then keep its score and minute up to date.", 14)
        d.watched.forEach { b -> WatchedCard(store, b) }

        Muted("Estimates only: BetHub cannot see red cards, injuries or who is pushing for a goal, and cash-out offers already include the bookmaker's margin. BetHub never places or cashes out a bet. 18+ only.", 11)
    }
    if (showAdd) AddSiteDialog(store, true) { showAdd = false }
}

@Composable
private fun WatchedCard(store: Store, b: WatchedBet) {
    val c = Calc.chance(b.pick, b.homeGoals, b.awayGoals, b.minute) * 100
    val low = c < store.data.threshold
    AppCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("${b.home} vs ${b.away}", Modifier.weight(1f), fontWeight = FontWeight.Bold, fontSize = 17.sp)
            IconButton(onClick = { store.update { d -> d.copy(watched = d.watched.filter { it.id != b.id }) } }) {
                Icon(Icons.Filled.Delete, "Remove")
            }
        }
        Muted("${Calc.pickText(b.pick, b.home, b.away)} @ ${String.format("%.2f", b.odds)} · stake ${money(b.stake)}")
        StepperRow("${b.home}: ${b.homeGoals}",
            { store.updateWatched(b.id) { it.copy(homeGoals = (it.homeGoals - 1).coerceAtLeast(0)) } },
            { store.updateWatched(b.id) { it.copy(homeGoals = (it.homeGoals + 1).coerceAtMost(20)) } })
        StepperRow("${b.away}: ${b.awayGoals}",
            { store.updateWatched(b.id) { it.copy(awayGoals = (it.awayGoals - 1).coerceAtLeast(0)) } },
            { store.updateWatched(b.id) { it.copy(awayGoals = (it.awayGoals + 1).coerceAtMost(20)) } })
        StepperRow("Minute: ${b.minute}'",
            { store.updateWatched(b.id) { it.copy(minute = (it.minute - 5).coerceAtLeast(0)) } },
            { store.updateWatched(b.id) { it.copy(minute = (it.minute + 5).coerceAtMost(90)) } })
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Muted("Chance my bet wins")
                Text("${c.roundToInt()}%", fontSize = 26.sp, fontWeight = FontWeight.Bold, color = if (low) Danger else Emerald)
            }
            Column(horizontalAlignment = Alignment.End) {
                Muted("Rough fair value")
                Text(money(c / 100 * b.odds * b.stake), fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Muted(if (low) "Looks like losing. If your site offers cash-out, compare its offer with the fair value."
        else "Still in a decent position.")
    }
}

// =============================================================== STAKES
@Composable
fun StakesScreen(store: Store) {
    val d = store.data
    var bankroll by remember { mutableDoubleStateOf(d.bankroll) }
    var odds by remember { mutableDoubleStateOf(2.0) }
    var chancePct by remember { mutableDoubleStateOf(50.0) }
    var results by remember { mutableStateOf<List<SimResult>>(emptyList()) }

    val p = (chancePct / 100).coerceIn(0.0, 1.0)
    var (edge, stake) = Calc.suggest(bankroll, odds, p)
    var note = ""
    if (stake > 0) {
        if (d.dailyLimit > 0) {
            val left = (d.dailyLimit - store.total(Kind.STAKE, store.todayStart())).coerceAtLeast(0.0)
            if (stake > left) { stake = left; note += " Capped by your daily limit." }
        }
        if (d.budget > 0) {
            val left = (d.budget - store.total(Kind.STAKE, store.monthStart())).coerceAtLeast(0.0)
            if (stake > left) { stake = left; note += " Capped by your monthly budget." }
        }
    }

    ScreenColumn {
        Text("AI stakes", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        AppCard {
            Text("Your numbers", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            NumField("Bankroll", bankroll) { bankroll = it }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                NumField("Odds", odds, Modifier.weight(1f)) { odds = it }
                NumField("My win chance %", chancePct, Modifier.weight(1f)) { chancePct = it }
            }
        }
        AppCard {
            Text("Suggested stake", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            if (stake > 0) {
                Text(money(stake), fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Emerald)
                Muted("Edge: ${String.format("%.1f", edge)}%. Quarter Kelly, capped at 3% of bankroll.$note", 13)
                val s = stake
                PrimaryButton("Use stake in Quick log", { store.pendingStake = s; store.tab = 0 }, Modifier.fillMaxWidth())
            } else {
                Text("0", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, color = Danger)
                Muted(if (bankroll <= 0 || odds <= 1) "Enter your bankroll and odds."
                else "No edge: odds times your chance is not above 1, so the safest stake is 0.$note", 13)
            }
        }
        AppCard {
            Text("Staking systems compared", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Muted("100 bets, 400 simulated runs each, using your odds and chance.")
            SoftButton("Run simulation", {
                if (bankroll > 0 && odds > 1) {
                    val pp = p.coerceIn(0.001, 0.999)
                    results = Strategy.values().map { Calc.simulate(it, bankroll, odds, pp) }
                }
            }, Modifier.fillMaxWidth())
            results.forEach { r ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(r.name, Modifier.weight(1f), fontWeight = FontWeight.Medium)
                    Column(horizontalAlignment = Alignment.End) {
                        Text("Avg end: ${money(r.avgFinal)}", fontWeight = FontWeight.SemiBold)
                        Muted("Ruined ${r.ruinPct.roundToInt()}% · In profit ${r.profitPct.roundToInt()}%", 11)
                    }
                }
                HorizontalDivider()
            }
        }
        Muted("No staking system can beat the bookmaker's margin; it only manages risk. The win chance is YOUR estimate, so the suggestion is only as good as that number.", 11)
    }
}

// =============================================================== SETTINGS
@Composable
fun SettingsScreen(store: Store) {
    val scope = rememberCoroutineScope()
    val d = store.data
    var status by remember { mutableStateOf("") }
    ScreenColumn {
        Text("Settings", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        AppCard {
            Text("Account", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Text("Signed in as ${store.user ?: ""}")
            OutlinedButton(onClick = { store.logout() }, shape = RoundedCornerShape(12.dp)) {
                Text("Sign out", color = Danger)
            }
        }
        AppCard {
            Text("Limits", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            NumField("Monthly betting budget", d.budget) { v -> store.update { it.copy(budget = v) } }
            NumField("Daily stake limit", d.dailyLimit) { v -> store.update { it.copy(dailyLimit = v) } }
            NumField("Bankroll (for stakes)", d.bankroll) { v -> store.update { it.copy(bankroll = v) } }
            Muted("Use 0 for no limit. BetHub warns you when you pass a limit.")
        }
        AppCard {
            Text("Telegram alerts", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            TextFieldRow("Bot token (from @BotFather)", d.tgToken) { v -> store.update { it.copy(tgToken = v.trim()) } }
            TextFieldRow("Chat ID", d.tgChat) { v -> store.update { it.copy(tgChat = v.trim()) } }
            SoftButton("Find my chat ID", {
                scope.launch {
                    val id = Telegram.findChat(store.data.tgToken)
                    if (id != null) { store.update { it.copy(tgChat = id) }; status = "Chat ID found." }
                    else status = "Not found. Open your bot in Telegram, press Start, send it any message, then try again."
                }
            }, Modifier.fillMaxWidth())
            SoftButton("Send test message", {
                scope.launch { status = Telegram.send(store.data.tgToken, store.data.tgChat, "BetHub test message.") }
            }, Modifier.fillMaxWidth())
            if (status.isNotEmpty()) Muted(status)
            Muted("Create a bot with @BotFather, paste its token, press Start on your bot, then tap Find my chat ID.")
        }
        AppCard {
            Text("About", fontWeight = FontWeight.Bold, fontSize = 17.sp)
            Muted("BetHub keeps your records on this phone. It does not place bets for you. 18+ only. Bet only what you can afford to lose.", 13)
        }
    }
}
