package com.memorycard.overlay;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.provider.Settings;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;
import androidx.appcompat.app.AppCompatActivity;

public class MainActivity extends AppCompatActivity {
    private static final int OVERLAY_PERMISSION_CODE = 1001;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        EditText editRows = findViewById(R.id.editRows);
        EditText editCols = findViewById(R.id.editCols);
        Button btnStart = findViewById(R.id.btnStart);
        Button btnStop = findViewById(R.id.btnStop);

        btnStart.setOnClickListener(v -> {
            if (!Settings.canDrawOverlays(this)) {
                Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        Uri.parse("package:" + getPackageName()));
                startActivityForResult(intent, OVERLAY_PERMISSION_CODE);
                return;
            }
            startOverlay(
                Integer.parseInt(editRows.getText().toString()),
                Integer.parseInt(editCols.getText().toString())
            );
        });

        btnStop.setOnClickListener(v -> {
            stopService(new Intent(this, OverlayService.class));
        });
    }

    private void startOverlay(int rows, int cols) {
        Intent intent = new Intent(this, OverlayService.class);
        intent.putExtra("rows", rows);
        intent.putExtra("cols", cols);
        startForegroundService(intent);
        Toast.makeText(this, "Overlay started", Toast.LENGTH_SHORT).show();
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == OVERLAY_PERMISSION_CODE && Settings.canDrawOverlays(this)) {
            Toast.makeText(this, "Permission granted, tap Start again", Toast.LENGTH_SHORT).show();
        }
    }
}
