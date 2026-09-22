package com.mt.usbdebugtoggle

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import android.widget.Toast

/**
 * ホーム画面に置くトグル。
 *
 * 常駐はしない。タップされた瞬間だけこの処理が動いて、表示を描き替えたら終わる。
 * 定期更新も無効にしてあるため、置いてあるだけでは一切動かない。
 */
class UsbDebugWidget : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        appWidgetIds.forEach { render(context, appWidgetManager, it) }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        if (intent.action != ACTION_TOGGLE) return

        if (!AdbSettings.hasPermission(context)) {
            openSetupScreen(context)
            return
        }
        if (AdbSettings.toggle(context) == null) {
            Toast.makeText(context, R.string.toggle_failed, Toast.LENGTH_SHORT).show()
        }
        updateAll(context)
    }

    private fun openSetupScreen(context: Context) {
        val intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }

    private fun render(context: Context, manager: AppWidgetManager, widgetId: Int) {
        val enabled = AdbSettings.isEnabled(context)
        val views = RemoteViews(context.packageName, R.layout.widget_toggle).apply {
            setImageViewResource(
                R.id.widget_icon,
                if (enabled) R.drawable.ic_usb_on else R.drawable.ic_usb_off,
            )
            setTextViewText(
                R.id.widget_label,
                context.getString(if (enabled) R.string.state_on else R.string.state_off),
            )
            setInt(
                R.id.widget_root,
                "setBackgroundResource",
                if (enabled) R.drawable.widget_bg_on else R.drawable.widget_bg_off,
            )
            setOnClickPendingIntent(R.id.widget_root, togglePendingIntent(context))
        }
        manager.updateAppWidget(widgetId, views)
    }

    private fun togglePendingIntent(context: Context): PendingIntent {
        val intent = Intent(context, UsbDebugWidget::class.java).setAction(ACTION_TOGGLE)
        return PendingIntent.getBroadcast(
            context,
            REQUEST_CODE_TOGGLE,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    companion object {
        private const val ACTION_TOGGLE = "com.mt.usbdebugtoggle.action.TOGGLE_WIDGET"
        private const val REQUEST_CODE_TOGGLE = 1

        /**
         * 配置されている全ウィジェットの表示を今の状態に合わせる。
         * タイル側で切り替えた時や、アプリ画面に戻った時にも呼ぶ。
         */
        fun updateAll(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, UsbDebugWidget::class.java))
            if (ids.isEmpty()) return
            val provider = UsbDebugWidget()
            provider.onUpdate(context, manager, ids)
        }
    }
}
