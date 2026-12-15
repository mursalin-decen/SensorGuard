package com.mursalin.sensorguard;

import android.content.pm.PackageManager;
import android.os.Bundle;
import android.widget.ArrayAdapter;
import android.widget.ListView;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import java.util.ArrayList;

public class AppDetailActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_detail);

        TextView summaryText = findViewById(R.id.summaryText);
        TextView appNameText = findViewById(R.id.appNameText);
        TextView packageText = findViewById(R.id.packageText);
        ListView permissionList = findViewById(R.id.permissionList);

        String appName = getIntent().getStringExtra("appName");
        String packageName = getIntent().getStringExtra("packageName");

        appNameText.setText(appName);
        packageText.setText(packageName);

        ArrayList<String> permissions = new ArrayList<>();

        try {
            AuditEngine.Result result =
                    AuditEngine.audit(getPackageManager(), packageName);

            permissions.addAll(result.permissionLines);

            summaryText.setText("Total: " + result.totalPermissions
                    + " | Granted: " + result.grantedCount
                    + "\n⚠ Dangerous: " + result.dangerousRequested
                    + " requested, " + result.dangerousGranted + " granted"
                    + "\n◉ Sensor-related: " + result.sensorRequested
                    + "\nRisk score: " + result.riskScore
                    + "/100 (" + result.riskLevel + ")"
                    + "\n◆ Tracker signatures: " + result.foundTrackers.size());

        } catch (PackageManager.NameNotFoundException e) {
            permissions.add("App not found");
            summaryText.setText("App not found");
        }

        ArrayAdapter<String> adapter = new ArrayAdapter<>(
                this,
                android.R.layout.simple_list_item_1,
                permissions
        );
        permissionList.setAdapter(adapter);
    }
}