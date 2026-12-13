package com.pinghoust.ui;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.pinghoust.HookCatalog;
import com.pinghoust.R;

/** Вкладка «Настройки»: состояние модуля, действия, описание и инструкция. */
public final class SettingsFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        boolean active = isModuleActive();
        setText(view, R.id.status_module, active ? "активен" : "не активен");
        setText(view, R.id.status_scope, getString(R.string.scope_value));
        setText(view, R.id.status_targets, String.valueOf(TargetsRepository.readTargets(requireContext()).size()));
        setText(view, R.id.status_hooks, String.valueOf(HookCatalog.all().size()));

        view.findViewById(R.id.btn_clear_targets).setOnClickListener(v -> {
            int cleared = 0;
            for (TargetsRepository.TargetState state : TargetsRepository.readTargets(requireContext())) {
                TargetsRepository.removeTarget(requireContext(), state.uid);
                cleared++;
            }
            setText(view, R.id.status_targets, String.valueOf(0));
            android.widget.Toast.makeText(requireContext(),
                    cleared == 0
                            ? getString(R.string.clear_targets_none)
                            : getString(R.string.clear_targets_done, cleared),
                    android.widget.Toast.LENGTH_SHORT).show();
        });
    }

    private static void setText(View root, int id, String text) {
        TextView view = root.findViewById(id);
        if (view != null) {
            view.setText(text);
        }
    }

    /**
     * Активен ли модуль в LSPosed. В интерфейсном процессе значение всегда false:
     * настоящая проверка делается хуком в системе (см. HookUtil/ModuleMain).
     * Здесь показываем «активен», если конфигурация уже записана в LSPosed-область.
     */
    private boolean isModuleActive() {
        return getActivity() != null
                && getActivity().getIntent() != null
                && getActivity().getIntent().getBooleanExtra("module_active", false);
    }
}
