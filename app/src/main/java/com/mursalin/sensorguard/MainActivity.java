package com.mursalin.sensorguard;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.FileProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class MainActivity extends AppCompatActivity {

    public static class AppItem {
        String appName;
        String packageName;
        Drawable icon;
        AuditEngine.Result result;
    }

    private final ArrayList<AppItem> items = new ArrayList<>();
    private AppAdapter adapter;
    private String currentFilter = "ALL";
    private String currentQuery = "";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView titleText = findViewById(R.id.titleText);
        ProgressBar scanProgress = findViewById(R.id.scanProgress);
        TextView scanStatus = findViewById(R.id.scanStatus);
        Button exportButton = findViewById(R.id.exportButton);
        EditText searchBox = findViewById(R.id.searchBox);
        RecyclerView appList = findViewById(R.id.appList);
        View topSection = findViewById(R.id.topSection);

        titleText.setText("Scanning installed apps…");
        exportButton.setEnabled(false);

        adapter = new AppAdapter(item -> {
            Intent intent = new Intent(MainActivity.this, AppDetailActivity.class);
            intent.putExtra("appName", item.appName);
            intent.putExtra("packageName", item.packageName);
            startActivity(intent);
        });
        appList.setLayoutManager(new LinearLayoutManager(this));
        appList.setAdapter(adapter);
        appList.setItemAnimator(null);

        appList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrolled(@NonNull RecyclerView rv, int dx, int dy) {
                if (dy > 20) setTopVisible(topSection, false);
                else if (dy < -20) setTopVisible(topSection, true);
            }
        });

        findViewById(R.id.filterAll).setOnClickListener(v -> {
            currentFilter = "ALL"; applyFilter();
        });
        findViewById(R.id.filterCritical).setOnClickListener(v -> {
            currentFilter = "CRITICAL"; applyFilter();
        });
        findViewById(R.id.filterHigh).setOnClickListener(v -> {
            currentFilter = "HIGH"; applyFilter();
        });
        findViewById(R.id.filterTrackers).setOnClickListener(v -> {
            currentFilter = "TRACKERS"; applyFilter();
        });

        searchBox.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            @Override public void onTextChanged(CharSequence s, int a, int b, int c) {
                currentQuery = s.toString().trim().toLowerCase();
                applyFilter();
            }
            @Override public void afterTextChanged(Editable s) {}
        });

        exportButton.setOnClickListener(v -> exportCsv());

        ExecutorService executor = Executors.newSingleThreadExecutor();
        Handler handler = new Handler(Looper.getMainLooper());

        executor.execute(() -> {
            ArrayList<AppItem> scanned = scanApps();
            handler.post(() -> {
                items.clear();
                items.addAll(scanned);
                updateSummary(titleText);
                applyFilter();
                scanProgress.setVisibility(View.GONE);
                scanStatus.setVisibility(View.GONE);
                exportButton.setEnabled(true);
            });
        });
    }

    private boolean topAnimating = false;
    private int topHeight = 0;

    private void setTopVisible(View top, boolean show) {
        if (topAnimating) return;
        if (show && top.getVisibility() == View.VISIBLE) return;
        if (!show && top.getVisibility() != View.VISIBLE) return;
        if (topHeight == 0) topHeight = top.getHeight();
        topAnimating = true;
        if (show) {
            top.setVisibility(View.VISIBLE);
            top.getLayoutParams().height = 0;
            top.requestLayout();
        }
        android.animation.ValueAnimator animator = android.animation.ValueAnimator.ofInt(
                show ? 0 : topHeight, show ? topHeight : 0);
        animator.setDuration(220);
        animator.addUpdateListener(a -> {
            top.getLayoutParams().height = (int) a.getAnimatedValue();
            top.requestLayout();
        });
        animator.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animation) {
                if (!show) top.setVisibility(View.GONE);
                top.getLayoutParams().height =
                        android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
                top.requestLayout();
                topAnimating = false;
            }
        });
        animator.start();
    }

    private ArrayList<AppItem> scanApps() {
        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps =
                pm.getInstalledApplications(PackageManager.GET_META_DATA);
        ArrayList<AppItem> scanned = new ArrayList<>();

        for (ApplicationInfo app : apps) {
            boolean isSystem = (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isSelf = app.packageName.equals(getPackageName());
            if (isSystem || isSelf) continue;
            try {
                AppItem item = new AppItem();
                item.appName = app.loadLabel(pm).toString();
                item.packageName = app.packageName;
                item.icon = app.loadIcon(pm);
                item.result = AuditEngine.audit(pm, app.packageName);
                scanned.add(item);
            } catch (PackageManager.NameNotFoundException ignored) {
            }
        }

        Collections.sort(scanned, (a, b) -> {
            int byScore = Integer.compare(b.result.riskScore, a.result.riskScore);
            if (byScore != 0) return byScore;
            return a.appName.compareToIgnoreCase(b.appName);
        });
        return scanned;
    }

    private void updateSummary(TextView titleText) {
        int totalScore = 0, totalTrackers = 0;
        int critical = 0, high = 0, medium = 0, low = 0;
        for (AppItem item : items) {
            AuditEngine.Result r = item.result;
            totalScore += r.riskScore;
            totalTrackers += r.foundTrackers.size();
            if (r.riskScore >= 75) critical++;
            else if (r.riskScore >= 50) high++;
            else if (r.riskScore >= 25) medium++;
            else low++;
        }
        int average = items.isEmpty() ? 0 : totalScore / items.size();
        titleText.setText(items.size() + " apps scanned"
                + "\nAverage risk: " + average + "/100"
                + "  •  ◆ " + totalTrackers + " tracker signatures"
                + "\nCritical " + critical + "  •  High " + high
                + "  •  Medium " + medium + "  •  Low " + low);
    }

    private void applyFilter() {
        ArrayList<AppItem> filtered = new ArrayList<>();
        for (AppItem item : items) {
            if (!currentQuery.isEmpty()
                    && !item.appName.toLowerCase().contains(currentQuery)
                    && !item.packageName.toLowerCase().contains(currentQuery)) {
                continue;
            }
            if (currentFilter.equals("CRITICAL") && item.result.riskScore < 75) continue;
            if (currentFilter.equals("HIGH") && item.result.riskScore < 50) continue;
            if (currentFilter.equals("TRACKERS") && item.result.foundTrackers.isEmpty()) continue;
            filtered.add(item);
        }
        adapter.setItems(filtered);
    }

    private void exportCsv() {
        StringBuilder csv = new StringBuilder();
        csv.append("app_name,package_name,total_permissions,granted,"
                + "dangerous_requested,dangerous_granted,sensor_requested,"
                + "tracker_count,trackers,risk_score,risk_level\n");
        for (AppItem item : items) {
            AuditEngine.Result r = item.result;
            csv.append("\"").append(item.appName.replace("\"", "\"\"")).append("\",");
            csv.append(item.packageName).append(",");
            csv.append(r.totalPermissions).append(",");
            csv.append(r.grantedCount).append(",");
            csv.append(r.dangerousRequested).append(",");
            csv.append(r.dangerousGranted).append(",");
            csv.append(r.sensorRequested).append(",");
            csv.append(r.foundTrackers.size()).append(",");
            csv.append("\"").append(String.join("; ", r.foundTrackers)).append("\",");
            csv.append(r.riskScore).append(",");
            csv.append(r.riskLevel).append("\n");
        }

        try {
            File dir = new File(getCacheDir(), "exports");
            if (!dir.exists()) dir.mkdirs();
            File file = new File(dir, "sensorguard_audit.csv");
            FileWriter writer = new FileWriter(file);
            writer.write(csv.toString());
            writer.close();

            Uri uri = FileProvider.getUriForFile(
                    this, getPackageName() + ".fileprovider", file);

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/csv");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT, "SensorGuard audit dataset");
            shareIntent.putExtra(Intent.EXTRA_STREAM, uri);
            shareIntent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivity(Intent.createChooser(shareIntent, "Export SensorGuard CSV"));
        } catch (IOException e) {
            Toast.makeText(this, "Export failed", Toast.LENGTH_SHORT).show();
        }
    }
}
