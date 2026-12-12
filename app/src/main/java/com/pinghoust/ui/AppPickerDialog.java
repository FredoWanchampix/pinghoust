package com.pinghoust.ui;

import android.app.Dialog;
import android.content.Context;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Switch;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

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
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (12 * context.getResources().getDisplayMetrics().density);
        root.setPadding(pad, pad, pad, pad);

        EditText search = new EditText(context);
        search.setHint(R.string.search_hint);
        search.setSingleLine(true);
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
        root.addView(search);

        LinearLayout row = new LinearLayout(context);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(android.view.Gravity.CENTER_VERTICAL);
        android.widget.TextView label = new android.widget.TextView(context);
        label.setText(R.string.system_apps);
        label.setLayoutParams(new LinearLayout.LayoutParams(0,
                LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        Switch systemSwitch = new Switch(context);
        systemSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            includeSystem = isChecked;
            loadApps();
        });
        row.addView(label);
        row.addView(systemSwitch);
        root.addView(row);

        RecyclerView list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(adapter);
        root.addView(list, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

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
            final android.widget.TextView text;

            Holder(android.view.View view) {
                super(view);
                text = (android.widget.TextView) view;
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            android.widget.TextView tv = new android.widget.TextView(parent.getContext());
            int pad = (int) (8 * context.getResources().getDisplayMetrics().density);
            tv.setPadding(pad, pad, pad, pad);
            tv.setTextAppearance(android.R.style.TextAppearance_Medium);
            tv.setClickable(true);
            return new Holder(tv);
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            TargetsRepository.AppEntry app = filtered.get(position);
            holder.text.setText(app.label + "\n" + app.packageName);
            holder.text.setOnClickListener(v -> onPick.pick(app));
        }

        @Override
        public int getItemCount() {
            return filtered.size();
        }
    }
}
