package com.mursalin.sensorguard;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

public class AppAdapter extends RecyclerView.Adapter<AppAdapter.ViewHolder> {

    public interface OnAppClick {
        void onClick(MainActivity.AppItem item);
    }

    private final List<MainActivity.AppItem> items = new ArrayList<>();
    private final OnAppClick listener;

    public AppAdapter(OnAppClick listener) {
        this.listener = listener;
    }

    public void setItems(List<MainActivity.AppItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_app_card, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        MainActivity.AppItem item = items.get(position);
        AuditEngine.Result r = item.result;

        holder.appIcon.setImageDrawable(item.icon);
        holder.appName.setText(item.appName);
        holder.appMeta.setText("⚠ " + r.dangerousGranted + "/"
                + r.dangerousRequested +   •  ◆ "
                + r.foundTrackers.size() + " tracker");
        holder.packageName.setText(item.packageName);
        holder.riskChip.setText(r.riskScore + " " + r.riskLevel);

        int color;
        if (r.riskScore >= 75) color = Color.rgb(211, 47, 47);
        else if (r.riskScore >= 50) color = Color.rgb(245, 124, 0);
        else if (r.riskScore >= 25) color = Color.rgb(196, 144, 2);
        else color = Color.rgb(46, 125, 50);

        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(40f);
        holder.riskChip.setBackground(bg);

        holder.itemView.setOnClickListener(v -> listener.onClick(item));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView appIcon;
        TextView appName, appMeta, packageName, riskChip;

        ViewHolder(View view) {
            super(view);
            appIcon = view.findViewById(R.id.appIcon);
            appName = view.findViewById(R.id.appName);
            appMeta = view.findViewById(R.id.appMeta);
            packageName = view.findViewById(R.id.packageName);
            riskChip = view.findViewById(R.id.riskChip);
        }
    }
}
