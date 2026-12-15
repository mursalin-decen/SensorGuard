package com.mursalin.sensorguard;

import android.widget.Button;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class MainActivity extends AppCompatActivity {

    private static class AppItem {
        String appName;
        String packageName;
        AuditEngine.Result result;
    }
    private ArrayList<AppItem> items = new ArrayList<>();
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        TextView titleText = findViewById(R.id.titleText);
        ListView applist = findViewById(R.id.appList);

        PackageManager pm = getPackageManager();
        List<ApplicationInfo> apps =
                pm.getInstalledApplications(PackageManager.GET_META_DATA);



        for (ApplicationInfo app : apps) {
            boolean isSystem =
                    (app.flags & ApplicationInfo.FLAG_SYSTEM) != 0;
            boolean isSelf =
                    app.packageName.equals(getPackageName());

            if (isSystem || isSelf) continue;

            try {
                AppItem item = new AppItem();
                item.appName = app.loadLabel(pm).toString();
                item.packageName = app.packageName;
                item.result = AuditEngine.audit(pm, app.packageName);
                items.add(item);
            } catch (PackageManager.NameNotFoundException e) {
                // App scan er majhe uninstall hole skip
            }
        }

        // Risk score boro theke chhoto
        Collections.sort(items, (a, b) -> {
            int byScore = Integer.compare(
                    b.result.riskScore, a.result.riskScore);
            if (byScore != 0) return byScore;
            return a.appName.compareToIgnoreCase(b.appName);
        });

        int totalScore = 0;
        int critical = 0, high = 0, medium = 0, low = 0;
        int totalTrackers = 0;

        ArrayList<String> displayList = new ArrayList<>();
        for (AppItem item : items) {
            AuditEngine.Result r = item.result;
            totalScore += r.riskScore;
            totalTrackers += r.foundTrackers.size();

            if (r.riskScore >= 75) critical++;
            else if (r.riskScore >= 50) high++;
            else if (r.riskScore >= 25) medium++;
            else low++;

            displayList.add("[" + r.riskScore + " " + r.riskLevel + "] "
                    + item.appName
                    + "\n⚠ " + r.dangerousGranted + "/"
                    + r.dangerousRequested + " dangerous granted"
                    + "  •  ◆ " + r.foundTrackers.size() + " tracker"
                    + "\n" + item.packageName);
        }

        int average = items.isEmpty() ? 0 : totalScore / items.size();

        titleText.setText("SensorGuard — " + items.size() + " apps scanned"
                + "\nAverage risk: " + average + "/100"
                + "  •  ◆ " + totalTrackers + " tracker signatures"
                + "\nCritical " + critical + "  •  High " + high
                + "  •  Medium " + medium + "  •  Low " + low);

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                displayList);
        applist.setAdapter(adapter);

        applist.setOnItemClickListener((parent, view, position, id) -> {
            AppItem selected = items.get(position);
            Intent intent = new Intent(
                    MainActivity.this, AppDetailActivity.class);
            intent.putExtra("appName", selected.appName);
            intent.putExtra("packageName", selected.packageName);
            startActivity(intent);
        });
        Button exportButton = findViewById(R.id.exportButton);
        exportButton.setOnClickListener(v -> {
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

            Intent shareIntent = new Intent(Intent.ACTION_SEND);
            shareIntent.setType("text/csv");
            shareIntent.putExtra(Intent.EXTRA_SUBJECT,
                    "SensorGuard audit dataset");
            shareIntent.putExtra(Intent.EXTRA_TEXT, csv.toString());
            startActivity(Intent.createChooser(
                    shareIntent, "Export SensorGuard CSV"));
        });
    }
}