package com.shivam.tasknova;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Phone restart ke baad saare future reminders dobara schedule karta hai. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        if (!Intent.ACTION_BOOT_COMPLETED.equals(intent.getAction())) return;
        TaskStore store = new TaskStore(context);
        for (TaskStore.Task t : store.getAll()) {
            ReminderReceiver.schedule(context, t);
        }
        TaskWidgetProvider.refreshAll(context);
    }
}
