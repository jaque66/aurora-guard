package pl.aurora.guard

import android.content.Context
import android.os.Build

/** Ustawienia aplikacji i ostatnio znane reguly z Home Assistanta (dzialaja tez offline). */
class Prefs(ctx: Context) {
    private val app = ctx.applicationContext
    private val p = app.getSharedPreferences("guard", Context.MODE_PRIVATE)

    /** Adres wewnetrzny HA (w domowej sieci Wi-Fi); puste = zawsze adres zewnetrzny (url). */
    var urlInternal: String
        get() = p.getString("urlInternal", "") ?: ""
        set(v) = p.edit().putString("urlInternal", v.trim().trimEnd('/')).apply()
    /** Nazwa (SSID) domowej sieci Wi-Fi. Puste = wykrywanie przez test dostepnosci adresu wewnetrznego. */
    var homeSsid: String
        get() = p.getString("homeSsid", "") ?: ""
        set(v) = p.edit().putString("homeSsid", v.trim()).apply()
    /** Ostatnio uzyty tryb: "wewnętrzne" / "zewnętrzne". */
    var urlMode: String
        get() = p.getString("urlMode", "") ?: ""
        set(v) = p.edit().putString("urlMode", v).apply()
    @Volatile private var probeAt = 0L
    @Volatile private var probeOk = false

    private fun onWifi(): Boolean = try {
        val cm = app.getSystemService(Context.CONNECTIVITY_SERVICE) as android.net.ConnectivityManager
        cm.getNetworkCapabilities(cm.activeNetwork)?.hasTransport(android.net.NetworkCapabilities.TRANSPORT_WIFI) == true
    } catch (_: Exception) { false }

    @Suppress("DEPRECATION")
    private fun currentSsid(): String? = try {
        if (app.checkSelfPermission(android.Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) null
        else {
            val s = ((app.getSystemService(Context.WIFI_SERVICE) as android.net.wifi.WifiManager).connectionInfo?.ssid ?: "").trim('"')
            if (s.isBlank() || s == "<unknown ssid>") null else s
        }
    } catch (_: Exception) { null }

    /** Test dostepnosci adresu wewnetrznego (dowolna odpowiedz HTTP = osiagalny; publiczny /manifest.json, zeby HA nie logowal "invalid authentication" z /api/ bez tokenu). Tylko w watku roboczym; wynik na 60 s. */
    fun probeInternal(force: Boolean = false): Boolean {
        if (urlInternal.isBlank()) return false
        if (!force && System.currentTimeMillis() - probeAt < 60_000L) return probeOk
        if (android.os.Looper.myLooper() == android.os.Looper.getMainLooper()) return probeOk
        probeOk = try {
            val c = java.net.URL(urlInternal + "/manifest.json").openConnection() as java.net.HttpURLConnection
            c.connectTimeout = 1500; c.readTimeout = 1500; c.requestMethod = "GET"
            c.responseCode; c.disconnect(); true
        } catch (_: Exception) { false }
        probeAt = System.currentTimeMillis()
        return probeOk
    }

    /** Adres, ktorego aplikacja uzywa teraz: wewnetrzny w domowym Wi-Fi, w przeciwnym razie zewnetrzny. */
    fun activeUrl(): String {
        if (urlInternal.isBlank()) { urlMode = ""; return url }
        val internal = if (!onWifi()) false else {
            val ssid = currentSsid()
            if (homeSsid.isNotBlank() && ssid != null) ssid.equals(homeSsid, ignoreCase = true) else probeInternal()
        }
        urlMode = if (internal) "wewnętrzne" else "zewnętrzne"
        return if (internal) urlInternal else url
    }

    var url: String
        get() = p.getString("url", "") ?: ""
        set(v) = p.edit().putString("url", v.trim().trimEnd('/')).apply()
    var token: String
        get() = p.getString("token", "") ?: ""
        set(v) = p.edit().putString("token", v.trim()).apply()
    var deviceId: String
        get() = p.getString("device", "")?.ifBlank { null } ?: slug(Build.MODEL ?: "telefon")
        set(v) = p.edit().putString("device", slug(v)).apply()
    var lockEntity: String
        get() = p.getString("lockEntity", "")?.ifBlank { null } ?: "input_boolean.blokada_telefon_$deviceId"
        set(v) = p.edit().putString("lockEntity", v.trim()).apply()
    var todoEntity: String
        get() = p.getString("todoEntity", "")?.ifBlank { null } ?: "todo.guard_$deviceId"
        set(v) = p.edit().putString("todoEntity", v.trim()).apply()
    var fullEntity: String
        get() = p.getString("fullEntity", "")?.ifBlank { null } ?: "input_boolean.blokada_telefon_${deviceId}_caly"
        set(v) = p.edit().putString("fullEntity", v.trim()).apply()
    var allowTodo: String
        get() = p.getString("allowTodo", "")?.ifBlank { null } ?: "todo.guard_${deviceId}_dozwolone"
        set(v) = p.edit().putString("allowTodo", v.trim()).apply()
    var fullMessage: String
        get() = p.getString("fullMessage", null) ?: "Pora na przerwę od telefonu. Połączenia, wiadomości i kontakty nadal działają."
        set(v) = p.edit().putString("fullMessage", v).apply()
    /** Blokada calego telefonu (input_boolean ..._caly = on). */
    var fullLocked: Boolean
        get() = p.getBoolean("fullLocked", false)
        set(v) = p.edit().putBoolean("fullLocked", v).apply()
    /** Dodatkowe aplikacje dozwolone przy blokadzie calego telefonu (lista todo ..._dozwolone). */
    var allowed: Set<String>
        get() = p.getStringSet("allowed", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("allowed", v).apply()
    /** Identyfikator webhooka w HA (raporty aplikacji/statusu bez tokenu administratora). Puste = stary tryb przez REST (wymaga admina). */
    var webhook: String
        get() = p.getString("webhook", "") ?: ""
        set(v) = p.edit().putString("webhook", v.trim()).apply()
    /** Czujnik z regulami (atrybuty blocked/allowed) - czytelny takze dla zwyklego uzytkownika. */
    /** Wysylanie polozenia do HA (wlaczane w aplikacji, widoczne w powiadomieniu). */
    var locEnabled: Boolean
        get() = p.getBoolean("locEnabled", false)
        set(v) = p.edit().putBoolean("locEnabled", v).apply()
    var lastLocReport: Long
        get() = p.getLong("lastLocReport", 0L)
        set(v) = p.edit().putLong("lastLocReport", v).apply()
    /** Ustawienia sterowane z HA (jesli odpowiednie encje istnieja): czestotliwosc lokalizacji poza domem / w domu [min]. */
    var locAwayMin: Int
        get() = p.getInt("locAwayMin", 15)
        set(v) = p.edit().putInt("locAwayMin", v.coerceIn(5, 720)).apply()
    var locHomeMin: Int
        get() = p.getInt("locHomeMin", 60)
        set(v) = p.edit().putInt("locHomeMin", v.coerceIn(5, 1440)).apply()
    val setLocEntity: String get() = "input_boolean.guard_lokalizacja_$deviceId"
    val setAwayEntity: String get() = "input_number.guard_lok_poza_$deviceId"
    val setHomeEntity: String get() = "input_number.guard_lok_dom_$deviceId"
    val setMsgEntity: String get() = "input_text.guard_komunikat_$deviceId"
    val setFullMsgEntity: String get() = "input_text.guard_komunikat_caly_$deviceId"
    /** Tryb nocny: godziny usypiania i budzenia (minuty od polnocy); sterowane takze z HA. */
    var sleepOn: Boolean
        get() = p.getBoolean("sleepOn", false)
        set(v) = p.edit().putBoolean("sleepOn", v).apply()
    var sleepFrom: Int
        get() = p.getInt("sleepFrom", 22 * 60)
        set(v) = p.edit().putInt("sleepFrom", v.coerceIn(0, 1439)).apply()
    var sleepTo: Int
        get() = p.getInt("sleepTo", 6 * 60)
        set(v) = p.edit().putInt("sleepTo", v.coerceIn(0, 1439)).apply()
    val setSleepEntity: String get() = "input_boolean.guard_sen_$deviceId"
    val setSleepFromEntity: String get() = "input_datetime.guard_sen_od_$deviceId"
    val setSleepToEntity: String get() = "input_datetime.guard_sen_do_$deviceId"
    /** Limity czasu dziennie: "pakiet|minuty" (z listy regul w HA), bonusowe minuty na dzis i znaczniki. */
    var limits: Set<String>
        get() = p.getStringSet("limits", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("limits", v).apply()
    /** Harmonogram tygodnia: "pakiet|pn,wt,sr,cz,pt,so,nd" - minuty na dany dzien, 0 = niedostepna, "-" = bez limitu. */
    var week: Set<String>
        get() = p.getStringSet("week", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("week", v).apply()
    private fun plan(pkg: String): List<String>? = week.firstOrNull { it.substringBefore("|") == pkg }?.substringAfter("|")?.split(",")?.map { it.trim() }?.takeIf { it.size == 7 }
    private fun today(): Int = (java.util.Calendar.getInstance().get(java.util.Calendar.DAY_OF_WEEK) + 5) % 7   // 0 = poniedzialek
    fun hasPlan(pkg: String): Boolean = plan(pkg) != null
    /** Harmonogram: dzis aplikacja jest niedostepna. */
    fun dayOff(pkg: String): Boolean = plan(pkg)?.get(today()) == "0"
    /** Kiedy aplikacja bedzie znow dostepna wg harmonogramu ("jutro", "w sobote") albo null. */
    fun nextDay(pkg: String): String? {
        val w = plan(pkg) ?: return null; val t = today()
        val n = (1..6).firstOrNull { w[(t + it) % 7] != "0" } ?: return null
        return if (n == 1) "jutro" else listOf("w poniedziałek", "we wtorek", "w środę", "w czwartek", "w piątek", "w sobotę", "w niedzielę")[(t + n) % 7]
    }
    /** Limit na dzis: z harmonogramu tygodnia (gdy jest), w przeciwnym razie staly. */
    fun limitFor(pkg: String): Int? { val w = plan(pkg); return if (w != null) w[today()].toIntOrNull() else fixedLimit(pkg) }
    private fun fixedLimit(pkg: String): Int? = limits.firstOrNull { it.substringBefore("|") == pkg }?.substringAfter("|")?.toIntOrNull()
    var bonusMin: Int
        get() = p.getInt("bonusMin", 0)
        set(v) = p.edit().putInt("bonusMin", v.coerceIn(0, 600)).apply()
    var lastReq: Long
        get() = p.getLong("lastReq", 0L)
        set(v) = p.edit().putLong("lastReq", v).apply()
    var lastMsgStamp: String
        get() = p.getString("lastMsgStamp", "") ?: ""
        set(v) = p.edit().putString("lastMsgStamp", v).apply()
    var lastUsageReport: Long
        get() = p.getLong("lastUsageReport", 0L)
        set(v) = p.edit().putLong("lastUsageReport", v).apply()
    var permLocOk: Boolean
        get() = p.getBoolean("permLocOk", true)
        set(v) = p.edit().putBoolean("permLocOk", v).apply()
    var permUsageOk: Boolean
        get() = p.getBoolean("permUsageOk", true)
        set(v) = p.edit().putBoolean("permUsageOk", v).apply()
    val bonusEntity: String get() = "input_number.guard_bonus_$deviceId"
    val kidMsgEntity: String get() = "input_text.guard_wiadomosc_$deviceId"
    val unlockEntity: String get() = "input_text.guard_odblokuj_$deviceId"   /* czasowe odblokowania aplikacji: "pakiet|koniec_epoch;..." */
    var unlocks: Set<String>
        get() = p.getStringSet("unlocks", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("unlocks", v).apply()
    fun unlockedNow(pkg: String): Boolean { val t = System.currentTimeMillis() / 1000; return unlocks.any { val q = it.split("|"); q.size == 2 && q[0] == pkg && (q[1].toLongOrNull() ?: 0L) > t } }
    /** Najblizszy koniec czasowego odblokowania (ms) albo 0. */
    fun nextUnlockEnd(): Long { val t = System.currentTimeMillis() / 1000; return unlocks.mapNotNull { it.split("|").getOrNull(1)?.toLongOrNull() }.filter { it > t }.minOrNull()?.times(1000) ?: 0L }
    val reqEntity: String get() = "input_text.guard_prosba_$deviceId"   /* prosba o czas: HA czysci ja po odpowiedzi rodzica */
    val ringEntity: String get() = "input_button.guard_dzwon_$deviceId"
    /** Przycisk w HA (input_button) - jego nacisniecie w Pulse prosi telefon o aktualna pozycje. */
    val locateEntity: String get() = "input_button.lokalizacja_telefon_$deviceId"

    var rulesEntity: String
        get() = p.getString("rulesEntity", "")?.ifBlank { null } ?: "sensor.aurora_guard_${deviceId}_rules"
        set(v) = p.edit().putString("rulesEntity", v.trim()).apply()
    /** Repozytorium z wydaniami (aktualizacje) i opcjonalny token GitHub (dla repozytorium prywatnego). */
    var repo: String
        get() = p.getString("repo", "")?.ifBlank { null } ?: "jaque66/aurora-guard"
        set(v) = p.edit().putString("repo", v.trim()).apply()
    var ghToken: String
        get() = p.getString("ghToken", "") ?: ""
        set(v) = p.edit().putString("ghToken", v.trim()).apply()
    var autoUpdate: Boolean
        get() = p.getBoolean("autoUpdate", true)
        set(v) = p.edit().putBoolean("autoUpdate", v).apply()
    /** Styl Material You (kolory z systemu Android 12+, jasny/ciemny wg systemu) zamiast domyslnego stylu Aurora. */
    var materialYou: Boolean
        get() = p.getBoolean("materialYou", false)
        set(v) = p.edit().putBoolean("materialYou", v).apply()
    var lastUpdateCheck: Long
        get() = p.getLong("lastUpdateCheck", 0L)
        set(v) = p.edit().putLong("lastUpdateCheck", v).apply()
    var pin: String
        get() = p.getString("pin", "") ?: ""
        set(v) = p.edit().putString("pin", v.trim()).apply()
    var message: String
        get() = p.getString("message", "") ?: "Ta aplikacja jest teraz zablokowana. Wykonaj zadania w domu, a rodzic ją odblokuje."
        set(v) = p.edit().putString("message", v).apply()

    /** Czy blokada jest teraz wlaczona (input_boolean w HA = on). */
    var locked: Boolean
        get() = p.getBoolean("locked", false)
        set(v) = p.edit().putBoolean("locked", v).apply()
    /** Pakiety z listy "do blokowania" (pozycje todo o statusie needs_action). */
    var blocked: Set<String>
        get() = p.getStringSet("blocked", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("blocked", v).apply()
    var suspended: Set<String>
        get() = p.getStringSet("suspended", emptySet()) ?: emptySet()
        set(v) = p.edit().putStringSet("suspended", v).apply()
    var connected: Boolean
        get() = p.getBoolean("connected", false)
        set(v) = p.edit().putBoolean("connected", v).apply()
    /** HA odpowiedzial auth_invalid: token jest zly albo odwolany (pokazywane w statusie zamiast ogolnego "brak polaczenia"). */
    var authRejected: Boolean
        get() = p.getBoolean("authRejected", false)
        set(v) = p.edit().putBoolean("authRejected", v).apply()
    var lastHealNote: Long
        get() = p.getLong("lastHealNote", 0L)
        set(v) = p.edit().putLong("lastHealNote", v).apply()
    var lastSync: Long
        get() = p.getLong("lastSync", 0L)
        set(v) = p.edit().putLong("lastSync", v).apply()

    val configured: Boolean get() = url.isNotBlank() && token.isNotBlank()

    companion object {
        fun slug(s: String): String = s.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "telefon" }
    }
}
