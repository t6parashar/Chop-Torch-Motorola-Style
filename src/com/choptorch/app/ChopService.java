// SPDX-License-Identifier: Apache-2.0
package com.choptorch.app;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.ServiceInfo;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.hardware.camera2.CameraAccessException;
import android.hardware.camera2.CameraCharacteristics;
import android.hardware.camera2.CameraManager;
import android.media.AudioAttributes;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.util.Log;

public class ChopService extends Service implements SensorEventListener,
        SharedPreferences.OnSharedPreferenceChangeListener {
    private static final String TAG = "ChopTorch", CHANNEL = "service";

    /** The running service, for the diagnostics card. Main thread only. */
    static ChopService running;
    private float maxForce, maxSpeed;
    private long lastSampleMs;
    String torchError = "";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final HandlerThread torchThread = new HandlerThread("torch");
    private Handler torchHandler;
    private static final float PRACTICE_SPEED = 1.5f;
    private final float[] practice = new float[3];
    private int practiceCount = -1; // -1: not setting a chop
    private SharedPreferences prefs;
    private SensorManager sensors;
    private Sensor accel, gyro, proximity;
    private boolean covered;
    private CameraManager camera;
    private String flashId;
    private boolean torchOn;
    private PowerManager.WakeLock lock;
    private ChopDetector detector; // also measures force for the gyro detector
    private GyroDetector turns;

    private final Runnable autoOff = new Runnable() {
        @Override public void run() { if (torchOn) setTorch(false); }
    };

    /** Keeps our state right when the torch is switched from Quick Settings. */
    private final CameraManager.TorchCallback torchCallback = new CameraManager.TorchCallback() {
        @Override public void onTorchModeChanged(String id, boolean on) {
            if (!id.equals(flashId)) return;
            torchOn = on;
            if (!on) handler.removeCallbacks(autoOff);
        }
        @Override public void onTorchModeUnavailable(String id) {
            if (id.equals(flashId)) { torchOn = false; handler.removeCallbacks(autoOff); }
        }
    };

    /** Some phones pause a listener when the display changes state, so register it again. */
    private final BroadcastReceiver screen = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) { listen(); }
    };

    @Override public void onCreate() {
        super.onCreate();
        goForeground();
        prefs = Prefs.get(this);
        prefs.registerOnSharedPreferenceChangeListener(this);
        detector = new ChopDetector(Prefs.threshold(prefs));
        turns = new GyroDetector(Prefs.turnSpeed(prefs));

        torchThread.start();
        torchHandler = new Handler(torchThread.getLooper());
        camera = getSystemService(CameraManager.class);
        flashId = findFlash();
        camera.registerTorchCallback(torchCallback, handler);

        // Without this the CPU sleeps with the screen and no chop is seen.
        lock = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "ChopTorch:sensor");
        lock.acquire();

        sensors = getSystemService(SensorManager.class);
        accel = sensors.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        gyro = sensors.getDefaultSensor(Sensor.TYPE_GYROSCOPE);
        proximity = sensors.getDefaultSensor(Sensor.TYPE_PROXIMITY);
        listen();
        IntentFilter f = new IntentFilter(Intent.ACTION_SCREEN_OFF);
        f.addAction(Intent.ACTION_SCREEN_ON);
        registerReceiver(screen, f);
        running = this;
    }

    private void goForeground() {
        NotificationChannel ch = new NotificationChannel(CHANNEL, "Background service", NotificationManager.IMPORTANCE_MIN);
        ch.setShowBadge(false);
        getSystemService(NotificationManager.class).createNotificationChannel(ch);
        Notification n = new Notification.Builder(this, CHANNEL)
                .setSmallIcon(R.drawable.ic_torch)
                .setContentTitle("Chop Torch")
                .setContentIntent(PendingIntent.getActivity(this, 0,
                        new Intent(this, MainActivity.class), PendingIntent.FLAG_IMMUTABLE))
                .build();
        if (Build.VERSION.SDK_INT >= 34) startForeground(1, n, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE);
        else startForeground(1, n);
    }

    private void listen() {
        sensors.unregisterListener(this);
        covered = false; // the sensor sends its current state again after registering
        if (accel != null) sensors.registerListener(this, accel, gyro == null ? 20000 : 10000, 0, handler);
        if (gyro != null) sensors.registerListener(this, gyro, 10000, 0, handler);
        if (proximity != null && prefs.getBoolean(Prefs.POCKET, true)) {
            sensors.registerListener(this, proximity, SensorManager.SENSOR_DELAY_NORMAL, 0, handler);
        }
    }

    private String findFlash() {
        try {
            String any = null;
            for (String id : camera.getCameraIdList()) {
                CameraCharacteristics c = camera.getCameraCharacteristics(id);
                if (!Boolean.TRUE.equals(c.get(CameraCharacteristics.FLASH_INFO_AVAILABLE))) continue;
                Integer facing = c.get(CameraCharacteristics.LENS_FACING);
                if (facing != null && facing == CameraCharacteristics.LENS_FACING_BACK) return id;
                if (any == null) any = id;
            }
            return any;
        } catch (CameraAccessException e) {
            Log.w(TAG, "No flash", e);
            return null;
        }
    }

    /** The camera call can block, so it runs on its own thread and never holds up chop detection. */
    private void setTorch(final boolean on) {
        if (flashId == null) flashId = findFlash();
        if (flashId == null) return;
        torchOn = on;
        final String id = flashId;
        torchHandler.post(new Runnable() {
            @Override public void run() {
                String error = "";
                try {
                    camera.setTorchMode(id, on);
                } catch (CameraAccessException | IllegalArgumentException e) {
                    Log.w(TAG, "Torch busy", e); // the camera app is using it
                    error = String.valueOf(e.getMessage());
                }
                final String result = error;
                handler.post(new Runnable() {
                    @Override public void run() {
                        torchError = result;
                        if (!result.isEmpty()) { torchOn = !on; handler.removeCallbacks(autoOff); }
                    }
                });
            }
        });
        handler.removeCallbacks(autoOff);
        int min = prefs.getInt(Prefs.AUTO_OFF, 5);
        if (on && min > 0) handler.postDelayed(autoOff, min * 60000L);
    }

    private void buzz() {
        if (!prefs.getBoolean(Prefs.VIBRATE, true)) return;
        Vibrator v = getSystemService(Vibrator.class);
        // Alarm usage, because other kinds are dropped for apps in the background.
        if (v != null) v.vibrate(VibrationEffect.createOneShot(70, VibrationEffect.DEFAULT_AMPLITUDE),
                new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_ALARM).build());
    }

    boolean torchOn() { return torchOn; }
    boolean hasFlash() { return flashId != null; }
    boolean sensorAlive() { return lastSampleMs != 0; }
    boolean hasProximity() { return proximity != null; }
    boolean covered() { return covered; }
    /** Fastest chop so far and the one needed: rad/s, or m/s^2 on phones without a gyroscope. */
    float fastest() { return gyro == null ? maxForce : maxSpeed; }
    float needed() { return gyro == null ? Prefs.threshold(prefs) : Prefs.turnSpeed(prefs); }

    void testTorch() { setTorch(!torchOn); }

    @Override public void onSensorChanged(SensorEvent e) {
        if (e.sensor.getType() == Sensor.TYPE_PROXIMITY) {
            covered = Prefs.covered(e.values[0], proximity.getMaximumRange());
            return;
        }
        long now = e.timestamp / 1000000L;
        if (e.sensor.getType() == Sensor.TYPE_GYROSCOPE) {
            boolean hit = turns.onSample(now, e.values[0], e.values[1], e.values[2]);
            maxSpeed = Math.max(maxSpeed, turns.speed);
            if (hit && practiceCount >= 0) practiceChop();
            else if (hit) toggle();
            return;
        }
        lastSampleMs = now;
        boolean chop = detector.onSample(now, e.values[0], e.values[1], e.values[2]);
        maxForce = Math.max(maxForce, detector.force);
        if (gyro != null) turns.onForce(now, detector.force);
        else if (chop) toggle();
    }

    boolean canPractice() { return gyro != null; }
    /** Practice chops done so far, or -1 when not setting a chop. */
    int practiceCount() { return practiceCount; }

    void startPractice() {
        practiceCount = 0;
        turns.setThreshold(PRACTICE_SPEED);
    }

    void cancelPractice() {
        practiceCount = -1;
        turns.setThreshold(Prefs.turnSpeed(prefs));
    }

    private void practiceChop() {
        practice[practiceCount++] = turns.firstChop;
        buzz();
        if (practiceCount < practice.length) return;
        prefs.edit().putFloat(Prefs.BASE, Prefs.baseFrom(practice)).putInt(Prefs.SENSITIVITY, 5).apply();
        cancelPractice();
    }

    private void toggle() {
        // Turning off always works, so a torch left on in a pocket can still be stopped.
        if (!torchOn && covered) return;
        buzz(); // first, so it is felt at once: the flash itself can take a moment
        setTorch(!torchOn);
    }

    @Override public void onAccuracyChanged(Sensor s, int a) { }

    @Override public void onSharedPreferenceChanged(SharedPreferences p, String key) {
        if (Prefs.POCKET.equals(key)) listen();
        detector.setThreshold(Prefs.threshold(p));
        if (practiceCount < 0) turns.setThreshold(Prefs.turnSpeed(p));
    }

    @Override public int onStartCommand(Intent i, int flags, int id) {
        goForeground();
        return START_STICKY;
    }

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public void onDestroy() {
        running = null;
        if (torchOn) setTorch(false);
        handler.removeCallbacksAndMessages(null);
        sensors.unregisterListener(this);
        unregisterReceiver(screen);
        camera.unregisterTorchCallback(torchCallback);
        prefs.unregisterOnSharedPreferenceChangeListener(this);
        torchThread.quitSafely(); // a queued "off" still runs
        if (lock.isHeld()) lock.release();
        super.onDestroy();
    }
}
