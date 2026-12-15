package com.mursalin.sensorguard;

import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.content.pm.ProviderInfo;
import android.content.pm.ServiceInfo;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

public class AuditEngine {

    public static class Result {
        public int totalPermissions = 0;
        public int grantedCount = 0;
        public int dangerousRequested = 0;
        public int dangerousGranted = 0;
        public int sensorRequested = 0;
        public int riskScore = 0;
        public String riskLevel = "Low";
        public ArrayList<String> permissionLines = new ArrayList<>();
        public ArrayList<String> foundTrackers = new ArrayList<>();
    }

    private static final Map<String, Integer> RISK_WEIGHTS = new HashMap<>();
    private static final Map<String, String> TRACKER_SIGNATURES = new HashMap<>();

    static {
        RISK_WEIGHTS.put("android.permission.ACCESS_BACKGROUND_LOCATION", 12);
        RISK_WEIGHTS.put("android.permission.RECORD_AUDIO", 10);
        RISK_WEIGHTS.put("android.permission.CAMERA", 8);
        RISK_WEIGHTS.put("android.permission.ACCESS_FINE_LOCATION", 8);
        RISK_WEIGHTS.put("android.permission.READ_SMS", 8);
        RISK_WEIGHTS.put("android.permission.SEND_SMS", 8);
        RISK_WEIGHTS.put("android.permission.RECEIVE_SMS", 8);
        RISK_WEIGHTS.put("android.permission.BODY_SENSORS", 8);
        RISK_WEIGHTS.put("android.permission.READ_CONTACTS", 6);
        RISK_WEIGHTS.put("android.permission.READ_CALL_LOG", 6);

        TRACKER_SIGNATURES.put("Firebase Analytics", "com.google.firebase.analytics");
        TRACKER_SIGNATURES.put("Google Measurement", "com.google.android.gms.measurement");
        TRACKER_SIGNATURES.put("Google Ads / AdMob", "com.google.android.gms.ads");
        TRACKER_SIGNATURES.put("Firebase Crashlytics", "com.google.firebase.crashlytics");
        TRACKER_SIGNATURES.put("Facebook SDK", "com.facebook");
        TRACKER_SIGNATURES.put("Adjust", "com.adjust.sdk");
        TRACKER_SIGNATURES.put("AppsFlyer", "com.appsflyer");
        TRACKER_SIGNATURES.put("Branch", "io.branch");
        TRACKER_SIGNATURES.put("OneSignal", "com.onesignal");
        TRACKER_SIGNATURES.put("Amplitude", "com.amplitude");
        TRACKER_SIGNATURES.put("Mixpanel", "com.mixpanel");
        TRACKER_SIGNATURES.put("Segment", "com.segment");
        TRACKER_SIGNATURES.put("Sentry", "io.sentry");
        TRACKER_SIGNATURES.put("AppLovin", "com.applovin");
        TRACKER_SIGNATURES.put("Unity Ads", "com.unity3d.ads");
        TRACKER_SIGNATURES.put("ironSource", "com.ironsource");
        TRACKER_SIGNATURES.put("InMobi", "com.inmobi");
        TRACKER_SIGNATURES.put("Vungle / Liftoff", "com.vungle");
        TRACKER_SIGNATURES.put("Pangle", "com.bytedance.sdk");
        TRACKER_SIGNATURES.put("Mintegral", "com.mbridge");
    }

    private static final Set<String> DANGEROUS_PERMISSIONS = new HashSet<>(Arrays.asList(
            "android.permission.CAMERA",
            "android.permission.RECORD_AUDIO",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.READ_CONTACTS",
            "android.permission.WRITE_CONTACTS",
            "android.permission.READ_SMS",
            "android.permission.SEND_SMS",
            "android.permission.RECEIVE_SMS",
            "android.permission.READ_CALL_LOG",
            "android.permission.READ_PHONE_STATE",
            "android.permission.READ_EXTERNAL_STORAGE",
            "android.permission.WRITE_EXTERNAL_STORAGE",
            "android.permission.READ_MEDIA_IMAGES",
            "android.permission.READ_MEDIA_VIDEO",
            "android.permission.READ_MEDIA_AUDIO",
            "android.permission.BODY_SENSORS",
            "android.permission.ACTIVITY_RECOGNITION",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.NEARBY_WIFI_DEVICES",
            "android.permission.POST_NOTIFICATIONS"
    ));

    private static final Set<String> SENSOR_PERMISSIONS = new HashSet<>(Arrays.asList(
            "android.permission.BODY_SENSORS",
            "android.permission.ACTIVITY_RECOGNITION",
            "android.permission.ACCESS_FINE_LOCATION",
            "android.permission.ACCESS_COARSE_LOCATION",
            "android.permission.ACCESS_BACKGROUND_LOCATION",
            "android.permission.RECORD_AUDIO",
            "android.permission.CAMERA",
            "android.permission.BLUETOOTH_CONNECT",
            "android.permission.NEARBY_WIFI_DEVICES"
    ));

    public static Result audit(PackageManager pm, String packageName)
            throws PackageManager.NameNotFoundException {

        Result result = new Result();

        PackageInfo packageInfo = pm.getPackageInfo(
                packageName,
                PackageManager.GET_PERMISSIONS
                        | PackageManager.GET_SERVICES
                        | PackageManager.GET_RECEIVERS
                        | PackageManager.GET_PROVIDERS
                        | PackageManager.GET_META_DATA);

        String[] requested = packageInfo.requestedPermissions;
        int[] flags = packageInfo.requestedPermissionsFlags;

        if (requested == null || requested.length == 0) {
            result.permissionLines.add("No permissions requested");
        } else {
            result.totalPermissions = requested.length;

            for (int i = 0; i < requested.length; i++) {
                boolean granted = flags != null
                        && (flags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0;
                boolean dangerous = DANGEROUS_PERMISSIONS.contains(requested[i]);
                boolean sensor = SENSOR_PERMISSIONS.contains(requested[i]);

                if (granted) result.grantedCount++;
                if (dangerous) {
                    result.dangerousRequested++;
                    if (granted) {
                        result.dangerousGranted++;
                        result.riskScore += RISK_WEIGHTS.getOrDefault(requested[i], 4);
                    } else {
                        result.riskScore += 1;
                    }
                }
                if (sensor) {
                    result.sensorRequested++;
                    if (granted) result.riskScore += 2;
                }

                String shortName = requested[i]
                        .substring(requested[i].lastIndexOf('.') + 1);

                result.permissionLines.add((dangerous ? "⚠ " : "")
                        + (sensor ? "◉ " : "")
                        + (granted ? "✓ Granted: " : "✗ Not granted: ")
                        + shortName);
            }
        }

        ArrayList<String> componentNames = new ArrayList<>();
        if (packageInfo.services != null)
            for (ServiceInfo s : packageInfo.services) componentNames.add(s.name);
        if (packageInfo.receivers != null)
            for (ActivityInfo r : packageInfo.receivers) componentNames.add(r.name);
        if (packageInfo.providers != null)
            for (ProviderInfo p : packageInfo.providers) componentNames.add(p.name);
        if (packageInfo.applicationInfo.metaData != null)
            componentNames.addAll(packageInfo.applicationInfo.metaData.keySet());

        for (Map.Entry<String, String> entry : TRACKER_SIGNATURES.entrySet()) {
            for (String name : componentNames) {
                if (name.toLowerCase().contains(entry.getValue())) {
                    result.foundTrackers.add(entry.getKey());
                    break;
                }
            }
        }
        for (String tracker : result.foundTrackers) {
            result.permissionLines.add("◆ Tracker signature: " + tracker);
        }
        if (result.foundTrackers.isEmpty()) {
            result.permissionLines.add("◆ No known tracker signature found");
        }

        result.riskScore += Math.min(result.foundTrackers.size() * 3, 15);
        if (result.riskScore > 100) result.riskScore = 100;

        if (result.riskScore >= 75) result.riskLevel = "Critical";
        else if (result.riskScore >= 50) result.riskLevel = "High";
        else if (result.riskScore >= 25) result.riskLevel = "Medium";
        else result.riskLevel = "Low";

        return result;
    }
}