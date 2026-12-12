package com.pinghoust.ui;

import android.content.Context;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Диалог настройки хуков для одного приложения: переключатель на каждый хук,
 * кнопка «?» с подробным описанием.
 */
public final class HookEditorDialog {

    private final Context context;
    private final TargetsRepository.TargetState target;
    private final Runnable onChanged;
    private final Set<String> enabled;

    HookEditorDialog(Context context, TargetsRepository.TargetState target, Runnable onChanged) {
        this.context = context;
        this.target = target;
        this.onChanged = onChanged;
        this.enabled = new LinkedHashSet<>(target.enabledHooks);
    }

    void show() {
        LinearLayout root = new LinearLayout(context);
        root.setOrientation(LinearLayout.VERTICAL);

        LinearLayout buttons = new LinearLayout(context);
        buttons.setOrientation(LinearLayout.HORIZONTAL);
        android.widget.Button enableAll = new android.widget.Button(context);
        enableAll.setText(R.string.enable_all);
        enableAll.setOnClickListener(v -> {
            for (String id : HookCatalog.allIds()) {
                enabled.add(id);
            }
            refreshRows(root);
        });
        android.widget.Button disableAll = new android.widget.Button(context);
        disableAll.setText(R.string.disable_all);
        disableAll.setOnClickListener(v -> {
            enabled.clear();
            refreshRows(root);
        });
        buttons.addView(enableAll);
        buttons.addView(disableAll);
        root.addView(buttons);

        RecyclerView list = new RecyclerView(context);
        list.setLayoutManager(new LinearLayoutManager(context));
        list.setAdapter(new HookAdapter());
        root.addView(list);

        new MaterialAlertDialogBuilder(context)
                .setTitle(target.label)
                .setView(root)
                .setPositiveButton(R.string.save, (d, w) -> {
                    TargetsRepository.saveTarget(context, target.uid, enabled);
                    onChanged.run();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void refreshRows(LinearLayout root) {
        // Простая перерисовка: весь список пересоздаётся через адаптер RecyclerView.
        for (int i = 0; i < root.getChildCount(); i++) {
            android.view.View child = root.getChildAt(i);
            if (child instanceof RecyclerView) {
                ((RecyclerView) child).getAdapter().notifyDataSetChanged();
            }
        }
    }

    /** Строка хука: название, краткое описание, «?», переключатель. */
    private final class HookAdapter extends RecyclerView.Adapter<HookAdapter.Holder> {

        private final List<HookCatalog.Hook> hooks = new ArrayList<>(HookCatalog.all());

        final class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView summary;
            final android.widget.Button info;
            final com.google.android.material.materialswitch.MaterialSwitch toggle;

            Holder(android.view.View view) {
                super(view);
                title = view.findViewById(R.id.hook_title);
                summary = view.findViewById(R.id.hook_summary);
                info = view.findViewById(R.id.btn_info);
                toggle = view.findViewById(R.id.hook_switch);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull android.view.ViewGroup parent, int viewType) {
            return new Holder(android.view.LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_hook, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            HookCatalog.Hook hook = hooks.get(position);
            holder.title.setText(hook.title);
            holder.summary.setText(hook.summary);
            holder.toggle.setChecked(enabled.contains(hook.id));
            holder.toggle.setOnCheckedChangeListener((b, checked) -> {
                if (checked) {
                    enabled.add(hook.id);
                } else {
                    enabled.remove(hook.id);
                }
            });
            holder.info.setOnClickListener(v -> new MaterialAlertDialogBuilder(context)
                    .setTitle(hook.title)
                    .setMessage(hook.summary + "\n\n" + hook.detail)
                    .setPositiveButton(R.string.ok, null)
                    .show());
        }

        @Override
        public int getItemCount() {
            return hooks.size();
        }
    }
}
