package com.bethub.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Site(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val url: String,
    val isStream: Boolean
)

enum class Kind { STAKE, WIN }

data class Entry(
    val id: String = UUID.randomUUID().toString(),
    val site: String,
    val kind: Kind,
    val amount: Double,
    val time: Long
)

data class WatchedBet(
    val id: String = UUID.randomUUID().toString(),
    val home: String,
    val away: String,
    val pick: Int,          // 0 home wins, 1 draw, 2 away wins
    val odds: Double,
    val stake: Double,
    val site: String,
    val homeGoals: Int = 0,
    val awayGoals: Int = 0,
    val minute: Int = 0,
    val alerted: Boolean = false
)

data class UserData(
    val sites: List<Site>,
    val entries: List<Entry>,
    val watched: List<WatchedBet>,
    val budget: Double = 0.0,
    val dailyLimit: Double = 0.0,
    val bankroll: Double = 0.0,
    val tgToken: String = "",
    val tgChat: String = "",
    val threshold: Double = 25.0
) {
    fun toJson(): String {
        val o = JSONObject()
        o.put("sites", JSONArray().also { a ->
            sites.forEach {
                a.put(JSONObject().put("id", it.id).put("name", it.name).put("url", it.url).put("stream", it.isStream))
            }
        })
        o.put("entries", JSONArray().also { a ->
            entries.forEach {
                a.put(JSONObject().put("id", it.id).put("site", it.site).put("kind", it.kind.name)
                    .put("amount", it.amount).put("time", it.time))
            }
        })
        o.put("watched", JSONArray().also { a ->
            watched.forEach {
                a.put(JSONObject().put("id", it.id).put("home", it.home).put("away", it.away).put("pick", it.pick)
                    .put("odds", it.odds).put("stake", it.stake).put("site", it.site)
                    .put("hg", it.homeGoals).put("ag", it.awayGoals).put("min", it.minute).put("alerted", it.alerted))
            }
        })
        o.put("budget", budget).put("dailyLimit", dailyLimit).put("bankroll", bankroll)
        o.put("tgToken", tgToken).put("tgChat", tgChat).put("threshold", threshold)
        return o.toString()
    }

    companion object {
        fun fresh() = UserData(
            sites = listOf(
                Site(name = "betPawa", url = "https://www.betpawa.ug", isStream = false),
                Site(name = "Fortebet", url = "https://www.fortebet.ug", isStream = false),
                Site(name = "1xBet", url = "https://1xbet.com", isStream = false),
                Site(name = "Live TV: Showmax (football)", url = "https://www.showmax.com/ug", isStream = true),
                Site(name = "Live scores: FotMob", url = "https://www.fotmob.com/", isStream = true)
            ),
            entries = emptyList(),
            watched = emptyList()
        )

        fun parse(s: String): UserData {
            val o = JSONObject(s)
            val sites = mutableListOf<Site>()
            val sa = o.optJSONArray("sites") ?: JSONArray()
            for (i in 0 until sa.length()) {
                val x = sa.getJSONObject(i)
                sites.add(Site(x.getString("id"), x.getString("name"), x.getString("url"), x.optBoolean("stream")))
            }
            val entries = mutableListOf<Entry>()
            val ea = o.optJSONArray("entries") ?: JSONArray()
            for (i in 0 until ea.length()) {
                val x = ea.getJSONObject(i)
                entries.add(Entry(x.getString("id"), x.getString("site"),
                    runCatching { Kind.valueOf(x.getString("kind")) }.getOrDefault(Kind.STAKE),
                    x.optDouble("amount"), x.optLong("time")))
            }
            val watched = mutableListOf<WatchedBet>()
            val wa = o.optJSONArray("watched") ?: JSONArray()
            for (i in 0 until wa.length()) {
                val x = wa.getJSONObject(i)
                watched.add(WatchedBet(x.getString("id"), x.getString("home"), x.getString("away"), x.optInt("pick"),
                    x.optDouble("odds", 2.0), x.optDouble("stake"), x.optString("site"),
                    x.optInt("hg"), x.optInt("ag"), x.optInt("min"), x.optBoolean("alerted")))
            }
            return UserData(sites, entries, watched,
                o.optDouble("budget", 0.0), o.optDouble("dailyLimit", 0.0), o.optDouble("bankroll", 0.0),
                o.optString("tgToken"), o.optString("tgChat"), o.optDouble("threshold", 25.0))
        }
    }
}

data class Account(val username: String, val salt: String, val hash: String)
