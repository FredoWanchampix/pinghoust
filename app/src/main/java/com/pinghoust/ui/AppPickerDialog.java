package com.pinghoust.ui;

import android.app.Dialog;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.materialswitch.MaterialSwitch;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Диалог выбора приложения из установленных: поиск, системные приложения,
 * список с названием и пакетом.
 */
public final class AppPickerDialog {

    interface OnPick {
        void pick(TargetsRepository.AppEntry app);
    }

    private final Context context;
    private final OnPick onPick;
    private final List<TargetsRepository.AppEntry> all = new ArrayList<>();
    private List<TargetsRepository.AppEntry> filtered = new ArrayList<>();
    private boolean includeSystem = false;
    private String query = "";

    private final AppListAdapter adapter = new AppListAdapter();

    AppPickerDialog(Context context, OnPick onPick) {
        this.context = context;
        this.onPick = onPick;
    }

    void show() {
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_app_picker, null);
        EditText search = root.findViewById(R.id.search);
        MaterialSwitch systemSwitch = root.findViewById(R.id.system_switch);
        RecyclerView list = root.findViewById(R.id.apps_list);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter);

        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
                query = s.toString();
                filter();
            }
        });
        systemSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            includeSystem = isChecked;
            loadApps();
        });

        Dialog dialog = new MaterialAlertDialogBuilder(context)
                .setTitle(R.string.choose_app)
                .setView(root)
                .setNegativeButton(R.string.close, null)
                .create();
        dialog.show();
        loadApps();
    }

    private void loadApps() {
        new Thread(() -> {
            List<TargetsRepository.AppEntry> apps = TargetsRepository.listInstalledApps(context, includeSystem);
            all.clear();
            all.addAll(apps);
            if (context instanceof android.app.Activity) {
                ((android.app.Activity) context).runOnUiThread(this::filter);
            } else {
                filter();
            }
        }).start();
    }

    private void filter() {
        filtered = new ArrayList<>();
        String q = query.toLowerCase(Locale.US);
        for (TargetsRepository.AppEntry app : all) {
            if (q.isEmpty() || app.label.toLowerCase(Locale.US).contains(q)
                    || app.packageName.toLowerCase(Locale.US).contains(q)) {
                filtered.add(app);
            }
        }
        adapter.notifyDataSetChanged();
    }

    /** Список приложений в диалоге. */
    private final class AppListAdapter extends RecyclerView.Adapter<AppListAdapter.Holder> {

        final class Holder extends RecyclerView.ViewHolder {
            final TextView label;
            final TextView packageName;

            Holder(View view) {
                super(view);
                label = view.findViewById(R.id.app_label);
                packageName = view.findViewById(R.id.app_package);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_app, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            TargetsRepository.AppEntry app = filtered.get(position);
            holder.label.setText(app.label);
            holder.packageName.setText(app.packageName);
            holder.itemView.setOnClickListener(v -> onPick.pick(app));
        }

        @Override
        public int getItemCount() {
            return filtered.size();
        }
    }
}
