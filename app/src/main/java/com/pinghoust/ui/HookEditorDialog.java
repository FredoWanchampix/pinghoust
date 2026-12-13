package com.pinghoust.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.ArrayList;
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
        View root = LayoutInflater.from(context).inflate(R.layout.dialog_hook_editor, null);
        Button enableAll = root.findViewById(R.id.btn_enable_all);
        Button disableAll = root.findViewById(R.id.btn_disable_all);
        TextView subtitle = root.findViewById(R.id.editor_subtitle);
        RecyclerView list = root.findViewById(R.id.hooks_list);

        subtitle.setText(context.getString(R.string.editor_subtitle, target.label));
        list.setLayoutManager(new LinearLayoutManager(context));
        HookAdapter adapter = new HookAdapter();
        list.setAdapter(adapter);

        enableAll.setOnClickListener(v -> {
            for (String id : HookCatalog.allIds()) {
                enabled.add(id);
            }
            adapter.notifyDataSetChanged();
        });
        disableAll.setOnClickListener(v -> {
            enabled.clear();
            adapter.notifyDataSetChanged();
        });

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

    /** Строка хука: название, краткое описание, «?», переключатель. */
    private final class HookAdapter extends RecyclerView.Adapter<HookAdapter.Holder> {

        private final List<HookCatalog.Hook> hooks = new ArrayList<>(HookCatalog.all());

        final class Holder extends RecyclerView.ViewHolder {
            final TextView title;
            final TextView summary;
            final ImageButton info;
            final MaterialSwitch toggle;

            Holder(View view) {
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
            return new Holder(LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_hook, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            HookCatalog.Hook hook = hooks.get(position);
            holder.title.setText(hook.title);
            holder.summary.setText(hook.summary);
            holder.toggle.setOnCheckedChangeListener(null);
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
