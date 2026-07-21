package com.memorycard.overlay;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.os.IBinder;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.widget.FrameLayout;
import android.widget.GridLayout;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.Nullable;

public class OverlayService extends Service {
    private WindowManager windowManager;
    private View overlayView;
    private int nextLabel = 1;
    private int rows, cols;
    private int[] cellLabels; // 0 = empty, >0 = assigned label

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        rows = intent.getIntExtra("rows", 4);
        cols = intent.getIntExtra("cols", 5);
        cellLabels = new int[rows * cols];

        Notification notification = new Notification.Builder(this, "overlay_channel")
                .setContentTitle("Memory Card Overlay")
                .setContentText("Overlay is active")
                .setSmallIcon(android.R.drawable.ic_dialog_info)
                .build();
        startForeground(1, notification);

        showOverlay();
        return START_NOT_STICKY;
    }

    private void showOverlay() {
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);

        FrameLayout container = new FrameLayout(this);

        // Grid
        GridLayout grid = new GridLayout(this);
        grid.setRowCount(rows);
        grid.setColumnCount(cols);

        int cellSize = 120; // dp-ish, will use pixels for simplicity
        float density = getResources().getDisplayMetrics().density;
        int cellPx = (int) (cellSize * density / 3); // reasonable size

        for (int i = 0; i < rows * cols; i++) {
            final int idx = i;
            TextView cell = new TextView(this);
            cell.setWidth(cellPx);
            cell.setHeight(cellPx);
            cell.setGravity(Gravity.CENTER);
            cell.setTextSize(16);
            cell.setTypeface(Typeface.DEFAULT_BOLD);
            cell.setTextColor(Color.WHITE);
            cell.setBackgroundColor(Color.argb(50, 255, 255, 255));
            cell.setTag(idx);

            GridLayout.LayoutParams params = new GridLayout.LayoutParams();
            params.width = cellPx;
            params.height = cellPx;
            params.setMargins(1, 1, 1, 1);
            cell.setLayoutParams(params);

            cell.setOnClickListener(v -> onCellClick((TextView) v, idx));
            grid.addView(cell);
        }

        // Control bar: minimize + label picker
        LinearLayout controls = new LinearLayout(this);
        controls.setOrientation(LinearLayout.HORIZONTAL);
        controls.setGravity(Gravity.CENTER_VERTICAL);
        controls.setBackgroundColor(Color.argb(200, 30, 30, 30));
        controls.setPadding(8, 4, 8, 4);

        TextView btnNew = new TextView(this);
        btnNew.setText("[NEW]");
        btnNew.setTextColor(Color.GREEN);
        btnNew.setTextSize(14);
        btnNew.setPadding(16, 8, 16, 8);
        btnNew.setOnClickListener(v -> {
            // no-op, new label is auto-assigned on empty cell tap
        });

        TextView btnToggle = new TextView(this);
        btnToggle.setText("[HIDE]");
        btnToggle.setTextColor(Color.YELLOW);
        btnToggle.setTextSize(14);
        btnToggle.setPadding(16, 8, 16, 8);
        btnToggle.setOnClickListener(v -> {
            if (grid.getVisibility() == View.VISIBLE) {
                grid.setVisibility(View.GONE);
                btnToggle.setText("[SHOW]");
            } else {
                grid.setVisibility(View.VISIBLE);
                btnToggle.setText("[HIDE]");
            }
        });

        TextView btnReset = new TextView(this);
        btnReset.setText("[RESET]");
        btnReset.setTextColor(Color.RED);
        btnReset.setTextSize(14);
        btnReset.setPadding(16, 8, 16, 8);
        btnReset.setOnClickListener(v -> {
            nextLabel = 1;
            cellLabels = new int[rows * cols];
            for (int i = 0; i < grid.getChildCount(); i++) {
                TextView cell = (TextView) grid.getChildAt(i);
                cell.setText("");
                cell.setBackgroundColor(Color.argb(50, 255, 255, 255));
            }
        });

        controls.addView(btnToggle);
        controls.addView(btnReset);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.addView(controls);
        root.addView(grid);

        container.addView(root);

        // Make overlay draggable by control bar
        WindowManager.LayoutParams params = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        params.gravity = Gravity.TOP | Gravity.START;
        params.x = 50;
        params.y = 200;

        controls.setOnTouchListener(new View.OnTouchListener() {
            int initX, initY;
            float touchX, touchY;
            @Override
            public boolean onTouch(View v, MotionEvent event) {
                switch (event.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        initX = params.x;
                        initY = params.y;
                        touchX = event.getRawX();
                        touchY = event.getRawY();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        params.x = initX + (int) (event.getRawX() - touchX);
                        params.y = initY + (int) (event.getRawY() - touchY);
                        windowManager.updateViewLayout(container, params);
                        return true;
                }
                return false;
            }
        });

        windowManager.addView(container, params);
        overlayView = container;
    }

    private void onCellClick(TextView cell, int idx) {
        if (cellLabels[idx] == 0) {
            // Show label picker dialog-like: cycle through existing labels or assign new
            showLabelPicker(cell, idx);
        } else {
            // Clear this cell
            cellLabels[idx] = 0;
            cell.setText("");
            cell.setBackgroundColor(Color.argb(50, 255, 255, 255));
        }
    }

    private void showLabelPicker(TextView cell, int idx) {
        // Simple: tap once = new label, long press could cycle
        // For speed: assign next new label, user taps again to clear if wrong
        // But we need to let user pick existing label too.
        // Solution: show a small popup with existing labels + "NEW"

        LinearLayout picker = new LinearLayout(this);
        picker.setOrientation(LinearLayout.HORIZONTAL);
        picker.setBackgroundColor(Color.argb(230, 20, 20, 20));
        picker.setPadding(8, 8, 8, 8);

        WindowManager.LayoutParams pickerParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        pickerParams.gravity = Gravity.CENTER;

        // Add existing labels
        for (int l = 1; l < nextLabel; l++) {
            final int label = l;
            TextView btn = new TextView(this);
            btn.setText(String.valueOf(label));
            btn.setTextSize(20);
            btn.setTextColor(Color.WHITE);
            btn.setBackgroundColor(getLabelColor(label));
            btn.setPadding(24, 12, 24, 12);
            btn.setOnClickListener(v -> {
                assignLabel(cell, idx, label);
                windowManager.removeView(picker);
            });
            picker.addView(btn);
        }

        // NEW button
        TextView btnNew = new TextView(this);
        btnNew.setText("NEW");
        btnNew.setTextSize(20);
        btnNew.setTextColor(Color.BLACK);
        btnNew.setBackgroundColor(Color.GREEN);
        btnNew.setPadding(24, 12, 24, 12);
        btnNew.setOnClickListener(v -> {
            assignLabel(cell, idx, nextLabel++);
            windowManager.removeView(picker);
        });
        picker.addView(btnNew);

        // CANCEL
        TextView btnCancel = new TextView(this);
        btnCancel.setText("✕");
        btnCancel.setTextSize(20);
        btnCancel.setTextColor(Color.WHITE);
        btnCancel.setPadding(24, 12, 24, 12);
        btnCancel.setOnClickListener(v -> windowManager.removeView(picker));
        picker.addView(btnCancel);

        windowManager.addView(picker, pickerParams);
    }

    private void assignLabel(TextView cell, int idx, int label) {
        cellLabels[idx] = label;
        cell.setText(String.valueOf(label));
        cell.setBackgroundColor(getLabelColor(label));
    }

    private int getLabelColor(int label) {
        // Semi-transparent distinct colors
        int[] colors = {
            Color.argb(150, 255, 80, 80),   // red
            Color.argb(150, 80, 150, 255),   // blue
            Color.argb(150, 80, 220, 80),    // green
            Color.argb(150, 255, 200, 50),   // yellow
            Color.argb(150, 200, 80, 255),   // purple
            Color.argb(150, 255, 140, 50),   // orange
            Color.argb(150, 50, 220, 200),   // teal
            Color.argb(150, 255, 100, 180),  // pink
            Color.argb(150, 150, 150, 150),  // gray
            Color.argb(150, 100, 200, 100),  // light green
        };
        return colors[(label - 1) % colors.length];
    }

    private void createNotificationChannel() {
        NotificationChannel channel = new NotificationChannel(
                "overlay_channel", "Overlay", NotificationManager.IMPORTANCE_LOW);
        getSystemService(NotificationManager.class).createNotificationChannel(channel);
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        if (overlayView != null) windowManager.removeView(overlayView);
    }

    @Nullable
    @Override
    public IBinder onBind(Intent intent) { return null; }
}
