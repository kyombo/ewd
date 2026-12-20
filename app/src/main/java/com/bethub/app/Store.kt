package com.bethub.app

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Calendar
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

private fun ByteArray.hex(): String = joinToString("") { "%02x".format(it) }
private fun String.unhex(): ByteArray = chunked(2).map { it.toInt(16).toByte() }.toByteArray()

fun money(v: Double): String = String.format("%,.0f", v)

class Store(private val ctx: Context) {
    var user by mutableStateOf<String?>(null)
    var data by mutableStateOf(UserData.fresh())
        private set
    var tab by mutableIntStateOf(0)
    var pendingStake by mutableStateOf<Double?>(null)

    private val accounts = mutableListOf<Account>()
    private val accFile get() = File(ctx.filesDir, "accounts.json")
    private fun dataFile(u: String) = File(ctx.filesDir, "data_${u.lowercase()}.json")

    init {
        try {
            if (accFile.exists()) {
                val a = JSONArray(accFile.readText())
                for (i in 0 until a.length()) {
                    val x = a.getJSONObject(i)
                    accounts.add(Account(x.getString("u"), x.getString("s"), x.getString("h")))
                }
            }
        } catch (_: Exception) {
        }
    }

    val lastUser: String
        get() = ctx.getSharedPreferences("bethub", Context.MODE_PRIVATE).getString("lastUser", "") ?: ""

    private fun hash(pw: String, salt: ByteArray): ByteArray {
        val spec = PBEKeySpec(pw.toCharArray(), salt, 100_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    }

    fun register(username: String, password: String): String? {
        val u = username.trim()
        if (u.length !in 3..20 || !u.all { it.isLetterOrDigit() || it == '_' })
            return "Username must be 3 to 20 letters, numbers or _."
        if (password.length < 6) return "Password must be at least 6 characters."
        if (accounts.any { it.username.equals(u, ignoreCase = true) }) return "That username is taken."
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        accounts.add(Account(u, salt.hex(), hash(password, salt).hex()))
        val arr = JSONArray()
        accounts.forEach { arr.put(JSONObject().put("u", it.username).put("s", it.salt).put("h", it.hash)) }
        accFile.writeText(arr.toString())
        open(u, true)
        return null
    }

    fun login(username: String, password: String): String? {
        val u = username.trim()
        val acc = accounts.firstOrNull { it.username.equals(u, ignoreCase = true) } ?: return "No account with that username."
        val ok = MessageDigest.isEqual(hash(password, acc.salt.unhex()), acc.hash.unhex())
        if (!ok) return "Wrong password."
        open(acc.username, false)
        return null
    }

    private fun open(u: String, fresh: Boolean) {
        ctx.getSharedPreferences("bethub", Context.MODE_PRIVATE).edit().putString("lastUser", u).apply()
        val f = dataFile(u)
        data = if (!fresh && f.exists()) {
            try { UserData.parse(f.readText()) } catch (_: Exception) { UserData.fresh() }
        } else UserData.fresh()
        user = u
        tab = 0
        if (fresh) save()
    }

    fun logout() {
        user = null
        data = UserData.fresh()
    }

    private fun save() {
        val u = user ?: return
        try { dataFile(u).writeText(data.toJson()) } catch (_: Exception) {}
    }

    fun update(f: (UserData) -> UserData) {
        data = f(data)
        save()
    }

    // ---- money helpers
    fun todayStart(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun monthStart(): Long {
        val c = Calendar.getInstance()
        c.set(Calendar.DAY_OF_MONTH, 1)
        c.set(Calendar.HOUR_OF_DAY, 0); c.set(Calendar.MINUTE, 0); c.set(Calendar.SECOND, 0); c.set(Calendar.MILLISECOND, 0)
        return c.timeInMillis
    }

    fun total(kind: Kind, since: Long, site: String? = null): Double =
        data.entries.filter { it.kind == kind && it.time >= since && (site == null || it.site == site) }.sumOf { it.amount }

    /** Adds an entry; returns a warning text when a limit is passed. */
    fun log(site: String, kind: Kind, amount: Double): String? {
        update { it.copy(entries = it.entries + Entry(site = site, kind = kind, amount = amount, time = System.currentTimeMillis())) }
        if (kind != Kind.STAKE) return null
        val w = mutableListOf<String>()
        if (data.dailyLimit > 0 && total(Kind.STAKE, todayStart()) > data.dailyLimit)
            w.add("You passed your daily stake limit of ${money(data.dailyLimit)}.")
        if (data.budget > 0 && total(Kind.STAKE, monthStart()) > data.budget)
            w.add("You passed your monthly betting budget of ${money(data.budget)}.")
        return if (w.isEmpty()) null else w.joinToString("\n")
    }

    // ---- live watch
    fun updateWatched(id: String, f: (WatchedBet) -> WatchedBet) {
        update { d -> d.copy(watched = d.watched.map { if (it.id == id) f(it) else it }) }
        evaluate(id)
    }

    private fun evaluate(id: String) {
        val b = data.watched.firstOrNull { it.id == id } ?: return
        val c = Calc.chance(b.pick, b.homeGoals, b.awayGoals, b.minute) * 100
        if (c < data.threshold && !b.alerted) {
            update { d -> d.copy(watched = d.watched.map { if (it.id == id) it.copy(alerted = true) else it }) }
            val where = if (b.site.isBlank()) "your betting site" else b.site
            val text = "BetHub alert: your bet on ${b.home} vs ${b.away} (${Calc.pickText(b.pick, b.home, b.away)}) looks risky. " +
                "Score ${b.homeGoals}-${b.awayGoals} at ${b.minute}'. Estimated win chance ${c.toInt()}%. " +
                "Check cash-out on $where. Estimate only."
            val t = data.tgToken
            val ch = data.tgChat
            CoroutineScope(Dispatchers.IO).launch { Telegram.send(t, ch, text) }
        } else if (c > data.threshold + 5 && b.alerted) {
            update { d -> d.copy(watched = d.watched.map { if (it.id == id) it.copy(alerted = false) else it }) }
        }
    }
}
