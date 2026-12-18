package com.shivam.tasknova;

import android.app.AlarmManager;
import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/** Due time par notification bhejta hai. AlarmManager se schedule hota hai. */
public class ReminderReceiver extends BroadcastReceiver {

    private static final String CHANNEL_ID = "task_reminders";

    public static void schedule(Context context, TaskStore.Task task) {
        cancel(context, task.id);
        if (task.done || task.dueAt <= System.currentTimeMillis()) return;

        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        PendingIntent pi = pendingIntent(context, task);
        try {
            if (Build.VERSION.SDK_INT >= 31 && !am.canScheduleExactAlarms()) {
                am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pi);
            } else {
                am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pi);
            }
        } catch (SecurityException e) {
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, task.dueAt, pi);
        }
    }

    public static void cancel(Context context, long taskId) {
        AlarmManager am = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        if (am == null) return;
        TaskStore.Task stub = new TaskStore.Task();
        stub.id = taskId;
        am.cancel(pendingIntent(context, stub));
    }

    private static PendingIntent pendingIntent(Context context, TaskStore.Task task) {
        Intent intent = new Intent(context, ReminderReceiver.class);
        intent.putExtra("task_id", task.id);
        intent.putExtra("title", task.title);
        intent.putExtra("category", task.category);
        return PendingIntent.getBroadcast(context, (int) task.id, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    @Override
    public void onReceive(Context context, Intent intent) {
        String title = intent.getStringExtra("title");
        String category = intent.getStringExtra("category");
        long id = intent.getLongExtra("task_id", 0);
        if (title == null) title = "Task due hai";

        NotificationManager nm =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (nm == null) return;

        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID, "Task Reminders", NotificationManager.IMPORTANCE_HIGH);
        channel.setDescription("Task due hone par reminder");
        channel.enableVibration(true);
        nm.createNotificationChannel(channel);

        Intent open = new Intent(context, MainActivity.class);
        open.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent contentPi = PendingIntent.getActivity(context, (int) id, open,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new Notification.Builder(context, CHANNEL_ID)
                .setSmallIcon(android.R.drawable.ic_popup_reminder)
                .setContentTitle("⏰ " + title)
                .setContentText((category == null ? "TaskNova" : category) + " • Abhi due hai, kar lo!")
                .setStyle(new Notification.BigTextStyle()
                        .bigText(title + "\nCategory: " + (category == null ? "-" : category)))
                .setContentIntent(contentPi)
                .setAutoCancel(true)
                .setPriority(Notification.PRIORITY_HIGH)
                .build();

        try {
            nm.notify((int) id, notification);
        } catch (SecurityException ignored) {
            // Notification permission nahi mili to chup-chaap skip.
        }
    }
}
