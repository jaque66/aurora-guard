package pl.aurora.guard

import android.app.AppOpsManager
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Process
import java.util.Calendar

/** Czas spedzony w aplikacjach (dostep do uzycia: Ustawienia -> Dostep do danych o uzyciu). */
object Usage {
    fun hasAccess(ctx: Context): Boolean = try {
        val ao = ctx.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val m = if (Build.VERSION.SDK_INT >= 29) ao.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        else @Suppress("DEPRECATION") ao.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), ctx.packageName)
        m == AppOpsManager.MODE_ALLOWED
    } catch (_: Exception) { false }

    private fun dayStart(back: Int = 0): Long = Calendar.getInstance().apply {
        add(Calendar.DAY_OF_YEAR, -back); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    /** Minuty dzis w aplikacji (liczone ze zdarzen, wraz z trwajaca teraz sesja). */
    fun minutesToday(ctx: Context, pkg: String): Int {
        if (!hasAccess(ctx)) return 0
        return try {
            val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
            ((foreground(usm, dayStart(), System.currentTimeMillis())[pkg] ?: 0L) / 60000).toInt()
        } catch (_: Exception) { 0 }
    }

    /** Czas na pierwszym planie (ms) kazdej aplikacji w oknie [from, to], liczony ze zdarzen.
     *  Nie uzywamy queryAndAggregateUsageStats: Android sumuje w nim cale dzienne „kubelki” nachodzace na okno,
     *  wiec rano „dzis” zawieralo wczorajsze granie (np. 63 min gry o 6:30). Sesja trwajaca przez polnoc jest przycinana do okna. */
    private fun foreground(usm: UsageStatsManager, from: Long, to: Long): Map<String, Long> {
        val ev = usm.queryEvents(from - 6 * 3600_000L, to); val e = UsageEvents.Event()
        val open = HashMap<String, Long>(); val tot = HashMap<String, Long>()
        fun add(p: String, a: Long, b: Long) { val x = maxOf(a, from); val y = minOf(b, to); if (y > x) tot[p] = (tot[p] ?: 0L) + (y - x) }
        while (ev.hasNextEvent()) {
            ev.getNextEvent(e)
            @Suppress("DEPRECATION")
            when (e.eventType) {
                UsageEvents.Event.MOVE_TO_FOREGROUND -> if (!open.containsKey(e.packageName)) open[e.packageName] = e.timeStamp
                UsageEvents.Event.MOVE_TO_BACKGROUND -> open.remove(e.packageName)?.let { add(e.packageName, it, e.timeStamp) }
                // wygaszenie ekranu / wylaczenie telefonu zamyka wszystkie sesje (gdyby system nie wyslal zdarzenia „w tle”)
                UsageEvents.Event.SCREEN_NON_INTERACTIVE, UsageEvents.Event.DEVICE_SHUTDOWN -> { open.forEach { (p, t) -> add(p, t, e.timeStamp) }; open.clear() }
            }
        }
        open.forEach { (p, t) -> add(p, t, to) }
        return tot
    }

    private fun launchable(ctx: Context): Set<String> =
        ctx.packageManager.queryIntentActivities(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER), 0).map { it.activityInfo.packageName }.toSet() - ctx.packageName

    /** Dzis: lista (pakiet, nazwa, minuty) malejaco + suma, oraz suma minut z ostatnich 7 dni (najstarszy pierwszy). */
    fun report(ctx: Context): Triple<List<Triple<String, String, Int>>, Int, List<Int>> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = ctx.packageManager; val ok = launchable(ctx); val now = System.currentTimeMillis()
        val today = foreground(usm, dayStart(), now).filter { it.key in ok && it.value >= 60000 }
            .map { (p, ms) -> Triple(p, try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString().take(40) } catch (_: Exception) { p }, (ms / 60000).toInt()) }
            .sortedByDescending { it.third }
        return Triple(today.take(12), today.sumOf { it.third }, emptyList<Int>())
    }

    /** Historia: ostatnie 14 dni - data, suma minut i top 8 aplikacji danego dnia (system trzyma dane o uzyciu ok. tygodnia, HA gromadzi je dalej). */
    fun days(ctx: Context): List<Triple<String, Int, List<Triple<String, String, Int>>>> {
        val usm = ctx.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val pm = ctx.packageManager; val ok = launchable(ctx); val now = System.currentTimeMillis()
        val fmt = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US)
        return (13 downTo 0).mapNotNull { b ->
            val from = dayStart(b); val to = if (b == 0) now else dayStart(b - 1)
            val m = try { foreground(usm, from, to).filter { it.key in ok && it.value >= 60000 } } catch (_: Exception) { return@mapNotNull null }
            if (m.isEmpty()) return@mapNotNull null
            val apps = m.map { (p, ms) -> Triple(p, try { pm.getApplicationLabel(pm.getApplicationInfo(p, 0)).toString().take(40) } catch (_: Exception) { p }, (ms / 60000).toInt()) }.sortedByDescending { it.third }
            Triple(fmt.format(java.util.Date(from + 3600_000L)), apps.sumOf { it.third }, apps.take(8))
        }
    }
}
