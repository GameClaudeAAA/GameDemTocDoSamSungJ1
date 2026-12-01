package vn.demtocdo.game;

import android.app.Activity;
import android.content.Context;
import android.hardware.Sensor;
import android.hardware.SensorEvent;
import android.hardware.SensorEventListener;
import android.hardware.SensorManager;
import android.os.Bundle;
import android.view.WindowManager;

public class GameActivity extends Activity implements SensorEventListener {
    GameView view;
    SensorManager sm;
    Sensor accel;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        view = new GameView(this);
        setContentView(view);
        sm = (SensorManager) getSystemService(Context.SENSOR_SERVICE);
        if (sm != null) accel = sm.getDefaultSensor(Sensor.TYPE_ACCELEROMETER);
        view.hasTilt = accel != null;
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (accel != null) sm.registerListener(this, accel, SensorManager.SENSOR_DELAY_GAME);
        view.resume();
    }

    @Override
    protected void onPause() {
        super.onPause();
        if (accel != null) sm.unregisterListener(this);
        view.pause();
    }

    @Override
    public void onBackPressed() {
        if (!view.onBack()) super.onBackPressed();
    }

    public void onSensorChanged(SensorEvent e) {
        // Landscape: values[1] tăng khi nghiêng sang phải
        float v = e.values[1];
        int rot = getWindowManager().getDefaultDisplay().getRotation();
        if (rot == android.view.Surface.ROTATION_270) v = -v;
        view.tilt = v;
    }

    public void onAccuracyChanged(Sensor s, int a) { }
}
