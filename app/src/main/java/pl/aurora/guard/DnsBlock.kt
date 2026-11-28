package pl.aurora.guard

import android.content.Context
import android.content.pm.PackageManager
import android.provider.Settings

/** Blokada reklam przez Prywatny DNS Androida (DNS-over-TLS z filtrem reklam, np. NextDNS/AdGuard DNS; adres serwera podaje rodzic w Ustawieniach, bez wartosci domyslnej).
 *  Wymaga jednorazowo: adb shell pm grant pl.aurora.guard android.permission.WRITE_SECURE_SETTINGS
 *  Gdy dziecko zmieni ustawienie, aplikacja je przywraca i wysyla ostrzezenie do rodzica. */
object DnsBlock {
    const val ADB = "adb shell pm grant pl.aurora.guard android.permission.WRITE_SECURE_SETTINGS"

    fun canWrite(ctx: Context) = ctx.checkSelfPermission("android.permission.WRITE_SECURE_SETTINGS") == PackageManager.PERMISSION_GRANTED

    private fun mode(ctx: Context) = try { Settings.Global.getString(ctx.contentResolver, "private_dns_mode") ?: "" } catch (_: Exception) { "" }
    private fun spec(ctx: Context) = try { Settings.Global.getString(ctx.contentResolver, "private_dns_specifier") ?: "" } catch (_: Exception) { "" }

    fun active(ctx: Context): Boolean { val h = Prefs(ctx).dnsHost; return h.isNotBlank() && mode(ctx) == "hostname" && spec(ctx).equals(h, true) }

    /** Wlacza (on) albo przywraca poprzednie ustawienie (off). */
    fun apply(ctx: Context, on: Boolean) {
        val p = Prefs(ctx)
        if (!canWrite(ctx)) { AppLog.w(ctx, "dns", "brak uprawnienia WRITE_SECURE_SETTINGS - nadaj: $ADB"); return }
        if (on && p.dnsHost.isBlank()) { AppLog.w(ctx, "dns", "blokada reklam wlaczona w HA, ale nie wpisano serwera DNS w Ustawieniach"); return }
        try {
            val cr = ctx.contentResolver
            if (on) {
                if (!active(ctx)) {
                    p.dnsPrevMode = mode(ctx); p.dnsPrevSpec = spec(ctx)
                    Settings.Global.putString(cr, "private_dns_specifier", p.dnsHost)
                    Settings.Global.putString(cr, "private_dns_mode", "hostname")
                    AppLog.i(ctx, "dns", "wlaczono Prywatny DNS: ${p.dnsHost} (poprzednio: ${p.dnsPrevMode.ifBlank { "brak" }})")
                }
                p.dnsApplied = true
            } else {
                p.dnsApplied = false
                if (active(ctx)) {
                    val prev = p.dnsPrevMode.ifBlank { "opportunistic" }
                    if (prev == "hostname" && p.dnsPrevSpec.isNotBlank()) Settings.Global.putString(cr, "private_dns_specifier", p.dnsPrevSpec)
                    Settings.Global.putString(cr, "private_dns_mode", prev)
                    AppLog.i(ctx, "dns", "przywrocono poprzedni Prywatny DNS: $prev")
                }
            }
        } catch (e: Exception) { AppLog.e(ctx, "dns", "nie udalo sie zmienic Prywatnego DNS", e) }
    }

    /** Wywolywane okresowo (heartbeat, straznik): przywraca blokade, jesli ktos ja zmienil, i ostrzega rodzica (nie czesciej niz co 30 min). */
    fun enforce(ctx: Context) {
        val p = Prefs(ctx)
        if (!p.adblockOn || p.dnsHost.isBlank() || !canWrite(ctx) || active(ctx)) return
        AppLog.w(ctx, "dns", "Prywatny DNS zostal zmieniony - przywracam blokade reklam")
        if (p.dnsApplied && System.currentTimeMillis() - p.lastDnsTamper > 30 * 60_000L) { p.lastDnsTamper = System.currentTimeMillis(); Hook.tamper(ctx, "Zmieniono Prywatny DNS (blokada reklam) - przywrócono") }
        apply(ctx, true)
    }
}
