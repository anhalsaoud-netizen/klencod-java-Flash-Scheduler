
package com.flashscheduler.app;

import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Build;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.ArrayList;
import java.util.Calendar;

public class FlashScheduler {

    private static final String PREFS = "flash_settings";
    private static final String KEY = "schedules";
    private static final int REQUEST_CODE = 1001;

    public static class Schedule {
        public int id;
        public int onMinute;
        public int offMinute;
        public boolean enabled;

        public Schedule(int id, int onMinute,
                        int offMinute, boolean enabled) {
            this.id = id;
            this.onMinute = onMinute;
            this.offMinute = offMinute;
            this.enabled = enabled;
        }
    }

    public static ArrayList<Schedule> load(Context context) {
        ArrayList<Schedule> result = new ArrayList<>();

        SharedPreferences prefs =
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);

        String data = prefs.getString(KEY, "[]");

        try {
            JSONArray array = new JSONArray(data);

            for (int i = 0; i < array.length(); i++) {
                JSONObject obj = array.getJSONObject(i);

                result.add(new Schedule(
                        obj.getInt("id"),
                        obj.getInt("on"),
                        obj.getInt("off"),
                        obj.optBoolean("enabled", true)
                ));
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        return result;
    }

    public static void save(Context context,
                            ArrayList<Schedule> schedules) {

        JSONArray array = new JSONArray();

        try {
            for (Schedule s : schedules) {
                JSONObject obj = new JSONObject();

                obj.put("id", s.id);
                obj.put("on", s.onMinute);
                obj.put("off", s.offMinute);
                obj.put("enabled", s.enabled);

                array.put(obj);
            }
        } catch (Exception e) {
            e.printStackTrace();
        }

        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY, array.toString())
                .apply();

        scheduleNext(context);
    }

    public static boolean isFlashRequired(Context context) {

        Calendar now = Calendar.getInstance();

        int minute = now.get(Calendar.HOUR_OF_DAY) * 60
                + now.get(Calendar.MINUTE);

        for (Schedule s : load(context)) {

            if (!s.enabled || s.onMinute == s.offMinute) {
                continue;
            }

            boolean active;

            if (s.onMinute < s.offMinute) {
                active = minute >= s.onMinute
                        && minute < s.offMinute;
            } else {
                active = minute >= s.onMinute
                        || minute < s.offMinute;
            }

            if (active) return true;
        }

        return false;
    }

    public static void scheduleNext(Context context) {

        ArrayList<Schedule> schedules = load(context);

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(
                        Context.ALARM_SERVICE);

        Intent intent = new Intent(context, FlashReceiver.class);

        PendingIntent pendingIntent = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        alarmManager.cancel(pendingIntent);

        long now = System.currentTimeMillis();
        long nextTime = Long.MAX_VALUE;

        for (Schedule s : schedules) {

            if (!s.enabled || s.onMinute == s.offMinute) {
                continue;
            }

            int[] times = {s.onMinute, s.offMinute};

            for (int time : times) {

                Calendar candidate = Calendar.getInstance();

                candidate.set(Calendar.HOUR_OF_DAY, time / 60);
                candidate.set(Calendar.MINUTE, time % 60);
                candidate.set(Calendar.SECOND, 0);
                candidate.set(Calendar.MILLISECOND, 0);

                if (candidate.getTimeInMillis() <= now) {
                    candidate.add(Calendar.DAY_OF_YEAR, 1);
                }

                if (candidate.getTimeInMillis() < nextTime) {
                    nextTime = candidate.getTimeInMillis();
                }
            }
        }

        if (nextTime == Long.MAX_VALUE) return;

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    && !alarmManager.canScheduleExactAlarms()) {

                alarmManager.setAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        nextTime,
                        pendingIntent
                );

            } else {

                alarmManager.setExactAndAllowWhileIdle(
                        AlarmManager.RTC_WAKEUP,
                        nextTime,
                        pendingIntent
                );
            }

        } else {

            alarmManager.setExact(
                    AlarmManager.RTC_WAKEUP,
                    nextTime,
                    pendingIntent
            );
        }
    }

    public static void cancel(Context context) {

        AlarmManager alarmManager =
                (AlarmManager) context.getSystemService(
                        Context.ALARM_SERVICE);

        Intent intent = new Intent(context, FlashReceiver.class);

        PendingIntent pi = PendingIntent.getBroadcast(
                context,
                REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT
                        | PendingIntent.FLAG_IMMUTABLE
        );

        alarmManager.cancel(pi);
    }
}
