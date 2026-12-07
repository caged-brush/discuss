package com.example.myapplication;

import android.Manifest;
import android.app.Activity;
import android.app.AlarmManager;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;

/**
 * Game notifications: "you have arrived" when a trip ends and "energy is full" when the bar refills. Both are set as
 * inexact alarms so they arrive even while the app is closed, and each can be switched off in Settings.
 */
final class Notifier {
    static final String KEY_ARRIVE = "notifyArrive";
    static final String KEY_FULL = "notifyFull";
    private static final String CHANNEL = "game";
    private static final String ARRIVE = "arrive";
    private static final String FULL = "full";
    private static final int ASKED_CODE = 77;

    private Notifier() {}

    private static SharedPreferences prefs(Context context) {
        return context.getApplicationContext().getSharedPreferences(SignedInActivity.PREFS_NOTICES, Context.MODE_PRIVATE);
    }

    static boolean arriveOn(Context context) {
        return prefs(context).getBoolean(KEY_ARRIVE, true);
    }

    static boolean fullOn(Context context) {
        return prefs(context).getBoolean(KEY_FULL, true);
    }

    static void setArrive(Context context, boolean on) {
        prefs(context).edit().putBoolean(KEY_ARRIVE, on).apply();
    }

    static void setFull(Context context, boolean on, String uid) {
        prefs(context).edit().putBoolean(KEY_FULL, on).apply();
        if (uid != null) rescheduleFull(context, uid);
    }

    static boolean allowed(Context context) {
        return Build.VERSION.SDK_INT < 33
                || context.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    /** Asks for the notification permission on Android 13 and up; does nothing if it is already granted. */
    static void askPermission(Activity activity) {
        if (!allowed(activity)) activity.requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, ASKED_CODE);
    }

    private static PendingIntent intent(Context context, String kind, String uid, String place) {
        Intent intent = new Intent(context, Receiver.class).putExtra("kind", kind).putExtra("uid", uid).putExtra("place", place);
        return PendingIntent.getBroadcast(context, kind.equals(ARRIVE) ? 1 : 2, intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
    }

    private static void set(Context context, PendingIntent pending, long at) {
        AlarmManager alarms = (AlarmManager) context.getSystemService(Context.ALARM_SERVICE);
        alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, at, pending);
    }

    /** Called when a trip starts: pings at the trip's end. */
    static void scheduleArrival(Context context, String uid, String place, long atMillis) {
        Context app = context.getApplicationContext();
        if (arriveOn(app)) set(app, intent(app, ARRIVE, uid, place), atMillis);
    }

    /** Sets, moves or cancels the "energy is full" ping to match the energy right now. Call after the energy changes. */
    static void rescheduleFull(Context context, String uid) {
        Context app = context.getApplicationContext();
        PendingIntent pending = intent(app, FULL, uid, "");
        AlarmManager alarms = (AlarmManager) app.getSystemService(Context.ALARM_SERVICE);
        alarms.cancel(pending);
        int missing = Expedition.MAX_ENERGY - Expedition.energy(app, uid);
        if (!fullOn(app) || missing <= 0) return;
        set(app, pending, System.currentTimeMillis() + (long) (missing / Expedition.PER_HOUR * 3_600_000L));
    }

    static void post(Context context, int id, String title, String text) {
        if (!allowed(context)) return;
        NotificationManager manager = (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(new NotificationChannel(CHANNEL, context.getString(R.string.notify_channel),
                    NotificationManager.IMPORTANCE_DEFAULT));
        }
        Intent open = context.getPackageManager().getLaunchIntentForPackage(context.getPackageName());
        PendingIntent tap = open == null ? null : PendingIntent.getActivity(context, 0, open, PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL)
                .setSmallIcon(R.drawable.ic_puzzle).setContentTitle(title).setContentText(text)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(text)).setAutoCancel(true).setContentIntent(tap);
        NotificationManagerCompat.from(context).notify(id, builder.build());
    }

    /** Receives the alarms and posts the matching notification if the game state still agrees. */
    public static final class Receiver extends BroadcastReceiver {
        @Override
        public void onReceive(Context context, Intent intent) {
            String kind = intent.getStringExtra("kind");
            String uid = intent.getStringExtra("uid");
            if (kind == null || uid == null) return;
            if (ARRIVE.equals(kind)) {
                if (!arriveOn(context) || !Expedition.journeyActive(context, uid)) return;
                post(context, 1, context.getString(R.string.notify_arrive_title),
                        context.getString(R.string.notify_arrive_text, intent.getStringExtra("place")));
            } else if (FULL.equals(kind)) {
                if (!fullOn(context) || Expedition.energy(context, uid) < Expedition.MAX_ENERGY) return;
                post(context, 2, context.getString(R.string.notify_full_title), context.getString(R.string.notify_full_text));
            }
        }
    }
}
