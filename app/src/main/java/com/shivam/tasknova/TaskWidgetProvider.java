package com.shivam.tasknova;

import android.app.PendingIntent;
import android.appwidget.AppWidgetManager;
import android.appwidget.AppWidgetProvider;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.widget.RemoteViews;

import java.util.Calendar;
import java.util.List;

/** Home screen widget — pending count aur agla task dikhata hai. */
public class TaskWidgetProvider extends AppWidgetProvider {

    @Override
    public void onUpdate(Context context, AppWidgetManager manager, int[] appWidgetIds) {
        for (int id : appWidgetIds) {
            manager.updateAppWidget(id, buildViews(context));
        }
    }

    public static void refreshAll(Context context) {
        AppWidgetManager manager = AppWidgetManager.getInstance(context);
        int[] ids = manager.getAppWidgetIds(
                new ComponentName(context, TaskWidgetProvider.class));
        for (int id : ids) {
            manager.updateAppWidget(id, buildViews(context));
        }
    }

    private static RemoteViews buildViews(Context context) {
        RemoteViews views = new RemoteViews(context.getPackageName(), R.layout.widget_task);

        TaskStore store = new TaskStore(context);
        List<TaskStore.Task> tasks = store.getAll();
        int pending = 0;
        int dueToday = 0;
        TaskStore.Task next = null;
        long now = System.currentTimeMillis();
        Calendar end = Calendar.getInstance();
        end.set(Calendar.HOUR_OF_DAY, 23);
        end.set(Calendar.MINUTE, 59);
        end.set(Calendar.SECOND, 59);

        for (TaskStore.Task t : tasks) {
            if (t.done) continue;
            pending++;
            if (t.dueAt > 0 && t.dueAt <= end.getTimeInMillis()) dueToday++;
            if (t.dueAt >= now && (next == null || t.dueAt < next.dueAt)) next = t;
        }
        if (next == null) {
            for (TaskStore.Task t : tasks) {
                if (!t.done) { next = t; break; }
            }
        }

        views.setTextViewText(R.id.widget_count,
                pending + (pending == 1 ? " task pending" : " tasks pending"));
        String sub;
        if (pending == 0) {
            sub = "Sab done! 🎉 Naya task add karo.";
        } else if (next != null) {
            sub = (dueToday > 0 ? "Aaj due: " + dueToday + " • " : "") + "Agla: " + next.title;
        } else {
            sub = "TaskNova kholo aur shuru karo";
        }
        views.setTextViewText(R.id.widget_next, sub);

        Intent open = new Intent(context, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(context, 0, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        views.setOnClickPendingIntent(R.id.widget_root, pi);
        return views;
    }
}
