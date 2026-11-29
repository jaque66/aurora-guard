package pl.aurora.guard

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper

/** Wiadomosc od rodzica: powiadomienie + (gdy usluga dostepnosci dziala) okno na ekranie. */
object Notifier {
    /** Rodzic zablokowal aplikacje: powiadomienie dla dziecka (bez okna na ekranie, zeby nie przeszkadzac). */
    fun appsBlocked(ctx: Context, labels: List<String>) {
        if (labels.isEmpty()) return
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("blocked", "Blokady aplikacji", NotificationManager.IMPORTANCE_DEFAULT))
        val text = (if (labels.size == 1) "Rodzic zablokował aplikację: " else "Rodzic zablokował aplikacje: ") + labels.joinToString(", ")
        nm.notify(42, Notification.Builder(ctx, "blocked").setSmallIcon(R.drawable.ic_stat_guard).setContentTitle("Aplikacja zablokowana").setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build())
        AppLog.i(ctx, "msg", "powiadomienie o blokadzie aplikacji: $text")
    }

    fun parentMessage(ctx: Context, text: String) {
        val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("msg", "Wiadomości od rodzica", NotificationManager.IMPORTANCE_HIGH))
        nm.notify(41, Notification.Builder(ctx, "msg").setSmallIcon(R.drawable.ic_stat_guard).setContentTitle("Wiadomość od rodzica").setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text)).setAutoCancel(true).build())
        Handler(Looper.getMainLooper()).post {
            val s = GuardAccessibilityService.instance
            val inLock = s?.requestAnswered(text) == true
            AppLog.i(ctx, "msg", "wiadomosc od rodzica: w oknie blokady=$inLock, usluga dostepnosci=${s != null}")
            if (s != null && !inLock) s.showNote("💬", "Wiadomość od rodzica", text)   // przy oknie blokady odpowiedz trafia do niego, nie do osobnej nakladki
        }
    }
}
