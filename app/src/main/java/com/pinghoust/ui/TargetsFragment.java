package com.pinghoust.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.ArrayList;
import java.util.List;

/**
 * Вкладка «Цели»: список приложений, к которым применяются хуки.
 */
public final class TargetsFragment extends Fragment {

    private final List<TargetsRepository.TargetState> targets = new ArrayList<>();
    private TargetAdapter adapter;
    private View empty;
    private RecyclerView list;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_targets, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        empty = view.findViewById(R.id.empty);
        list = view.findViewById(R.id.targets_list);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        adapter = new TargetAdapter(targets,
                state -> new HookEditorDialog(requireContext(), state, this::reload).show(),
                uid -> {
                    TargetsRepository.removeTarget(requireContext(), uid);
                    reload();
                },
                packageName -> TargetsRepository.restartApp(packageName));
        list.setAdapter(adapter);
        reload();

        View fab = requireActivity().findViewById(R.id.fab_add);
        fab.setOnClickListener(v -> openPicker());
    }

    @Override
    public void onResume() {
        super.onResume();
        reload();
    }

    private void reload() {
        if (!isAdded()) {
            return;
        }
        targets.clear();
        targets.addAll(TargetsRepository.readTargets(requireContext()));
        adapter.notifyDataSetChanged();
        empty.setVisibility(targets.isEmpty() ? View.VISIBLE : View.GONE);
        list.setVisibility(targets.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void openPicker() {
        new AppPickerDialog(requireContext(), app -> {
            TargetsRepository.TargetState existing = null;
            for (TargetsRepository.TargetState state : targets) {
                if (state.uid == app.uid) {
                    existing = state;
                }
            }
            TargetsRepository.TargetState state = existing != null
                    ? existing
                    : new TargetsRepository.TargetState(app.uid, app.packageName, app.label, new java.util.LinkedHashSet<>());
            new HookEditorDialog(requireContext(), state, this::reload).show();
        }).show();
    }

    /** Адаптер списка целей. */
    private static final class TargetAdapter extends RecyclerView.Adapter<TargetAdapter.Holder> {

        interface OnOpen {
            void open(TargetsRepository.TargetState state);
        }

        interface OnRemove {
            void remove(int uid);
        }

        interface OnRestart {
            void restart(String packageName);
        }

        private final List<TargetsRepository.TargetState> items;
        private final OnOpen open;
        private final OnRemove remove;
        private final OnRestart restart;

        TargetAdapter(List<TargetsRepository.TargetState> items, OnOpen open, OnRemove remove, OnRestart restart) {
            this.items = items;
            this.open = open;
            this.remove = remove;
            this.restart = restart;
        }

        static final class Holder extends RecyclerView.ViewHolder {
            final ImageView icon;
            final TextView label;
            final TextView packageName;
            final TextView hooks;
            final View restart;
            final View removeBtn;

            Holder(View view) {
                super(view);
                icon = view.findViewById(R.id.app_icon);
                label = view.findViewById(R.id.app_label);
                packageName = view.findViewById(R.id.app_package);
                hooks = view.findViewById(R.id.app_hooks);
                restart = view.findViewById(R.id.btn_restart);
                removeBtn = view.findViewById(R.id.btn_remove);
            }
        }

        @NonNull
        @Override
        public Holder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            return new Holder(LayoutInflater.from(parent.getContext()).inflate(R.layout.item_target, parent, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Holder holder, int position) {
            TargetsRepository.TargetState state = items.get(position);
            holder.label.setText(state.label);
            holder.packageName.setText(state.packageName);
            holder.hooks.setText(holder.itemView.getContext().getString(
                    R.string.hooks_count, state.enabledHooks.size(), HookCatalog.all().size()));
            holder.icon.setImageDrawable(TargetsRepository.loadIcon(holder.itemView.getContext(), state.packageName));
            holder.itemView.setOnClickListener(v -> open.open(state));
            holder.restart.setOnClickListener(v -> restart.restart(state.packageName));
            holder.removeBtn.setOnClickListener(v -> remove.remove(state.uid));
        }

        @Override
        public int getItemCount() {
            return items.size();
        }
    }
}
