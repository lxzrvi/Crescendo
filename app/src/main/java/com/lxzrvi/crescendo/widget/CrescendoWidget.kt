package com.lxzrvi.crescendo.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.launch

/** What both widgets share: drawing themselves when asked, and passing touches on. */
open class CrescendoWidget : AppWidgetProvider() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action.orEmpty()
        if (!action.startsWith(WidgetHub.PREFIX)) {
            super.onReceive(context, intent)
            return
        }
        /* the receiver is held open while the work runs */
        val held = goAsync()
        MainScope().launch {
            try {
                WidgetHub.act(context.applicationContext, action)
            } finally {
                held.finish()
            }
        }
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        WidgetHub.start(context.applicationContext)
        WidgetHub.refresh()
    }

    override fun onAppWidgetOptionsChanged(context: Context, appWidgetManager: AppWidgetManager, appWidgetId: Int, newOptions: Bundle) {
        WidgetHub.start(context.applicationContext)
        WidgetHub.refresh()
    }
}

class DiscWidget : CrescendoWidget()
class StudioWidget : CrescendoWidget()
