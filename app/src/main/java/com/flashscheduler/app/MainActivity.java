
package com.flashscheduler.app;

import android.Manifest;
import android.app.Activity;
import android.app.TimePickerDialog;
import android.app.AlarmManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Calendar;

public class MainActivity extends Activity {

    private LinearLayout root;
    private LinearLayout schedulesContainer;

    private int selectedOnHour;
    private int selectedOnMinute;

    private static final int CAMERA_REQUEST = 200;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        buildInterface();

        if (checkSelfPermission(Manifest.permission.CAMERA)
                != PackageManager.PERMISSION_GRANTED) {

            requestPermissions(
                    new String[]{Manifest.permission.CAMERA},
                    CAMERA_REQUEST
            );
        } else {
            FlashReceiver.applyFlash(this);
        }

        refreshSchedules();
    }

    private int dp(int value) {
        return (int) (value * getResources()
                .getDisplayMetrics().density);
    }

    private TextView createText(String value, int size) {

        TextView text = new TextView(this);
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(0xFF202020);
        text.setGravity(Gravity.CENTER);

        return text;
    }

    private Button createButton(String value) {

        Button button = new Button(this);
        button.setText(value);

        return button;
    }

    private void buildInterface() {

        root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(18), dp(20), dp(18), dp(20));
        root.setBackgroundColor(0xFFF3F5F8);

        TextView title = createText(
                "Flash Scheduler",
                27
        );

        title.setTextColor(0xFF1565C0);
        title.setPadding(0, dp(15), 0, dp(8));

        root.addView(title);

        TextView subtitle = createText(
                "جدولة تشغيل وإطفاء فلاش الهاتف",
                17
        );

        root.addView(subtitle);

        Button addButton = createButton(
                "إضافة جدول جديد +"
        );

        root.addView(addButton);

        addButton.setOnClickListener(v -> addSchedule());

        Button permissionButton = createButton(
                "السماح بالتنبيهات الدقيقة"
        );

        root.addView(permissionButton);

        permissionButton.setOnClickListener(
                v -> requestExactAlarmPermission()
        );

        TextView heading = createText(
                "الجداول اليومية",
                21
        );

        heading.setPadding(0, dp(15), 0, dp(10));

        root.addView(heading);

        schedulesContainer = new LinearLayout(this);
        schedulesContainer.setOrientation(
                LinearLayout.VERTICAL
        );

        root.addView(
                schedulesContainer,
                new LinearLayout.LayoutParams(
                        -1, -2
                )
        );

        setContentView(root);
    }

    private void addSchedule() {

        Calendar now = Calendar.getInstance();

        TimePickerDialog onPicker =
                new TimePickerDialog(
                        this,
                        (view, hour, minute) -> {

                            selectedOnHour = hour;
                            selectedOnMinute = minute;

                            showOffPicker();
                        },
                        now.get(Calendar.HOUR_OF_DAY),
                        now.get(Calendar.MINUTE),
                        false
                );

        onPicker.setTitle("حدد وقت تشغيل الفلاش");
        onPicker.show();
    }

    private void showOffPicker() {

        Calendar now = Calendar.getInstance();

        TimePickerDialog offPicker =
                new TimePickerDialog(
                        this,
                        (view, hour, minute) -> {

                            int onTime =
                                    selectedOnHour * 60
                                            + selectedOnMinute;

                            int offTime =
                                    hour * 60 + minute;

                            if (onTime == offTime) {

                                Toast.makeText(
                                        this,
                                        "يجب أن يختلف وقت التشغيل عن الإطفاء",
                                        Toast.LENGTH_LONG
                                ).show();

                                return;
                            }

                            saveNewSchedule(onTime, offTime);
                        },
                        now.get(Calendar.HOUR_OF_DAY),
                        now.get(Calendar.MINUTE),
                        false
                );

        offPicker.setTitle("حدد وقت إطفاء الفلاش");
        offPicker.show();
    }

    private void saveNewSchedule(int onTime, int offTime) {

        ArrayList<FlashScheduler.Schedule> schedules =
                FlashScheduler.load(this);

        int newId = 1;

        for (FlashScheduler.Schedule s : schedules) {
            newId = Math.max(newId, s.id + 1);
        }

        schedules.add(
                new FlashScheduler.Schedule(
                        newId,
                        onTime,
                        offTime,
                        true
                )
        );

        FlashScheduler.save(this, schedules);

        if (checkSelfPermission(Manifest.permission.CAMERA)
                == PackageManager.PERMISSION_GRANTED) {

            FlashReceiver.applyFlash(this);
        }

        refreshSchedules();

        Toast.makeText(
                this,
                "تم حفظ الجدول بنجاح",
                Toast.LENGTH_SHORT
        ).show();
    }

    private String formatTime(int minutes) {

        int hour = minutes / 60;
        int minute = minutes % 60;

        String period = hour >= 12 ? "م" : "ص";

        int displayHour = hour % 12;

        if (displayHour == 0) displayHour = 12;

        return String.format(
                java.util.Locale.getDefault(),
                "%02d:%02d %s",
                displayHour,
                minute,
                period
        );
    }

    private void refreshSchedules() {

        schedulesContainer.removeAllViews();

        ArrayList<FlashScheduler.Schedule> schedules =
                FlashScheduler.load(this);

        if (schedules.isEmpty()) {

            TextView empty = createText(
                    "لا توجد جداول مضافة حالياً",
                    16
            );

            schedulesContainer.addView(empty);
            return;
        }

        for (FlashScheduler.Schedule s : schedules) {

            LinearLayout card = new LinearLayout(this);
            card.setOrientation(LinearLayout.VERTICAL);
            card.setPadding(dp(12), dp(12), dp(12), dp(12));
            card.setBackgroundColor(0xFFFFFFFF);

            LinearLayout.LayoutParams cardParams =
                    new LinearLayout.LayoutParams(-1, -2);

            cardParams.setMargins(0, dp(5), 0, dp(8));

            TextView number = createText(
                    "الجدول رقم " + s.id,
                    18
            );

            TextView on = createText(
                    "تشغيل الفلاش: " + formatTime(s.onMinute),
                    16
            );

            TextView off = createText(
                    "إطفاء الفلاش: " + formatTime(s.offMinute),
                    16
            );

            Button delete = createButton("حذف الجدول");

            delete.setOnClickListener(v -> {

                ArrayList<FlashScheduler.Schedule> list =
                        FlashScheduler.load(this);

                for (int i = 0; i < list.size(); i++) {

                    if (list.get(i).id == s.id) {
                        list.remove(i);
                        break;
                    }
                }

                FlashScheduler.save(this, list);

                FlashReceiver.applyFlash(this);

                refreshSchedules();

                Toast.makeText(
                        this,
                        "تم حذف الجدول",
                        Toast.LENGTH_SHORT
                ).show();
            });

            card.addView(number);
            card.addView(on);
            card.addView(off);
            card.addView(delete);

            schedulesContainer.addView(card, cardParams);
        }
    }

    private void requestExactAlarmPermission() {

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {

            AlarmManager alarmManager =
                    (AlarmManager) getSystemService(
                            ALARM_SERVICE
                    );

            if (!alarmManager.canScheduleExactAlarms()) {

                Intent intent = new Intent(
                        Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                        Uri.parse("package:" + getPackageName())
                );

                startActivity(intent);

            } else {

                Toast.makeText(
                        this,
                        "التنبيهات الدقيقة مسموحة بالفعل",
                        Toast.LENGTH_SHORT
                ).show();
            }

        } else {

            Toast.makeText(
                    this,
                    "هذه النسخة لا تحتاج إلى هذا الإذن",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();

        if (schedulesContainer != null) {
            refreshSchedules();
            FlashScheduler.scheduleNext(this);
        }
    }

    @Override
    public void onRequestPermissionsResult(
            int requestCode,
            String[] permissions,
            int[] grantResults) {

        super.onRequestPermissionsResult(
                requestCode,
                permissions,
                grantResults
        );

        if (requestCode == CAMERA_REQUEST) {

            if (grantResults.length > 0
                    && grantResults[0]
                    == PackageManager.PERMISSION_GRANTED) {

                FlashReceiver.applyFlash(this);

            } else {

                Toast.makeText(
                        this,
                        "يجب السماح بالكاميرا لتشغيل الفلاش",
                        Toast.LENGTH_LONG
                ).show();
            }
        }
    }
}