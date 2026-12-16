package com.sharpenfocus.app

import android.content.Context
import android.content.SharedPreferences
import java.security.SecureRandom
import java.time.LocalDate
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** All app state lives on the device in one SharedPreferences file. Nothing is sent anywhere. */
class Store(context: Context) {
    private val p: SharedPreferences =
        context.applicationContext.getSharedPreferences("sharpenfocus", Context.MODE_PRIVATE)

    // ---- block lists ----
    var apps: Set<String>
        get() = p.getStringSet("apps", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("apps", v).apply()
    var sites: Set<String>
        get() = p.getStringSet("sites", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("sites", v).apply()
    var keywords: Set<String>
        get() = p.getStringSet("keywords", emptySet())!!.toSet()
        set(v) = p.edit().putStringSet("keywords", v).apply()

    // ---- switches ----
    var alwaysOn by bool("alwaysOn")
    var adultFilter by bool("adultFilter")
    var blockShorts by bool("blockShorts")
    var blockReels by bool("blockReels")
    var blockOtherBrowsers by bool("blockOtherBrowsers")
    var settingsGuard by bool("settingsGuard")
    var consentGiven by bool("consentGiven")
    var lockSkipped by bool("lockSkipped")

    // ---- schedule: block every day between two times (minutes after midnight) ----
    var scheduleOn by bool("scheduleOn")
    var scheduleStart: Int
        get() = p.getInt("scheduleStart", 9 * 60)
        set(v) = p.edit().putInt("scheduleStart", v).apply()
    var scheduleEnd: Int
        get() = p.getInt("scheduleEnd", 17 * 60)
        set(v) = p.edit().putInt("scheduleEnd", v).apply()

    // ---- deep work session ----
    var sessionEndsAt: Long
        get() = p.getLong("sessionEndsAt", 0)
        set(v) = p.edit().putLong("sessionEndsAt", v).apply()
    var sessionStartedAt: Long
        get() = p.getLong("sessionStartedAt", 0)
        set(v) = p.edit().putLong("sessionStartedAt", v).apply()
    var sessionNuclear by bool("sessionNuclear")

    fun startSession(minutes: Int, nuclear: Boolean) {
        val now = System.currentTimeMillis()
        p.edit().putLong("sessionStartedAt", now)
            .putLong("sessionEndsAt", now + minutes * 60_000L)
            .putBoolean("sessionNuclear", nuclear)
            .putBoolean("sessionCredited", false).apply()
        touchStreak()
    }

    /** Ends a session early. Focus time up to now still counts. */
    fun endSession() {
        creditSession(System.currentTimeMillis())
        p.edit().putLong("sessionEndsAt", 0).putBoolean("sessionNuclear", false).apply()
    }

    fun sessionActive(now: Long = System.currentTimeMillis()): Boolean {
        val end = sessionEndsAt
        if (end == 0L) return false
        if (now >= end) { creditSession(end); p.edit().putLong("sessionEndsAt", 0).putBoolean("sessionNuclear", false).apply(); return false }
        return true
    }

    private fun creditSession(until: Long) {
        if (p.getBoolean("sessionCredited", true)) return
        val mins = ((until - sessionStartedAt) / 60_000L).coerceAtLeast(0)
        p.edit().putBoolean("sessionCredited", true)
            .putLong("focusMinutes", focusMinutes + mins)
            .putInt("sessionsDone", sessionsDone + if (until >= sessionEndsAt) 1 else 0).apply()
    }

    fun nuclear() = sessionActive() && sessionNuclear

    fun scheduleActive(): Boolean {
        if (!scheduleOn) return false
        val t = java.time.LocalTime.now().let { it.hour * 60 + it.minute }
        val s = scheduleStart; val e = scheduleEnd
        return if (s <= e) t in s until e else t >= s || t < e
    }

    /** True when the app and website block lists are enforced. */
    fun blocking() = alwaysOn || sessionActive() || scheduleActive()

    // ---- stats ----
    val focusMinutes get() = p.getLong("focusMinutes", 0)
    val sessionsDone get() = p.getInt("sessionsDone", 0)
    val resistedTotal get() = p.getInt("resistedTotal", 0)
    val resistedToday get() = if (p.getString("resistedDay", "") == today()) p.getInt("resistedToday", 0) else 0
    val blocksToday get() = if (p.getString("blocksDay", "") == today()) p.getInt("blocksToday", 0) else 0
    val streak: Int get() {
        val last = p.getString("streakDay", "") ?: ""
        return if (last == today() || last == LocalDate.now().minusDays(1).toString()) p.getInt("streak", 0) else 0
    }

    fun recordResisted() {
        p.edit().putString("resistedDay", today()).putInt("resistedToday", resistedToday + 1)
            .putInt("resistedTotal", resistedTotal + 1).apply()
        touchStreak()
    }

    fun recordBlock() { p.edit().putString("blocksDay", today()).putInt("blocksToday", blocksToday + 1).apply() }

    private fun touchStreak() {
        val last = p.getString("streakDay", "")
        if (last == today()) return
        val next = if (last == LocalDate.now().minusDays(1).toString()) p.getInt("streak", 0) + 1 else 1
        p.edit().putString("streakDay", today()).putInt("streak", next).apply()
    }

    // ---- local lock: password kept only as a salted PBKDF2 hash ----
    val hasAccount get() = p.contains("acctHash")
    val username get() = p.getString("acctUser", "") ?: ""

    fun createAccount(user: String, password: String) {
        val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
        p.edit().putString("acctUser", user.trim()).putString("acctSalt", salt.hex())
            .putString("acctHash", derive(password, salt)).apply()
    }

    fun checkLogin(user: String, password: String): Boolean {
        if (!hasAccount || user.trim() != username) return false
        val salt = p.getString("acctSalt", "")!!.chunked(2).map { it.toInt(16).toByte() }.toByteArray()
        return derive(password, salt) == p.getString("acctHash", "")
    }

    private fun derive(password: String, salt: ByteArray): String {
        val spec = PBEKeySpec(password.toCharArray(), salt, 120_000, 256)
        return SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded.hex()
    }

    private fun ByteArray.hex() = joinToString("") { "%02x".format(it) }

    private fun bool(key: String) = object : kotlin.properties.ReadWriteProperty<Any?, Boolean> {
        override fun getValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>) = p.getBoolean(key, false)
        override fun setValue(thisRef: Any?, property: kotlin.reflect.KProperty<*>, value: Boolean) {
            p.edit().putBoolean(key, value).apply()
        }
    }

    companion object {
        fun today(): String = LocalDate.now().toString()
    }
}
