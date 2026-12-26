package com.cronch.wpkeyboard

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Build
import android.widget.RemoteViews

/**
 * Original live-tile style home-screen widget: keyboard mode,
 * language, and accent tile. Tap opens settings. No Microsoft
 * assets or branding; flat accent tile in the WP spirit.
 */
class TileWidgetProvider : AppWidgetProvider() {
    override fun onUpdate(ctx: Context, mgr: AppWidgetManager,
                          ids: IntArray) {
        val p = Prefs.get(ctx)
        val mode = Prefs.uiMode(p).displayName
        val lang = Prefs.activeLanguage(p).displayName
        val accent = Prefs.accent(p)
        val res = ctx.resources
        fun rid(name: String, type: String) =
            res.getIdentifier(name, type, ctx.packageName)
        for (id in ids) {
            val views = RemoteViews(ctx.packageName,
                rid("widget_tile", "layout"))
            views.setTextViewText(rid("tile_title", "id"),
                "Lumia Keyboard Reborn")
            views.setTextViewText(rid("tile_sub", "id"),
                "$mode · $lang")
            views.setInt(rid("tile_root", "id"),
                "setBackgroundColor", accent)
            val intent = Intent(ctx, SettingsActivity::class.java)
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                if (Build.VERSION.SDK_INT >= 23)
                    PendingIntent.FLAG_IMMUTABLE else 0
            views.setOnClickPendingIntent(rid("tile_root", "id"),
                PendingIntent.getActivity(ctx, 0, intent, flags))
            mgr.updateAppWidget(id, views)
        }
    }
}
