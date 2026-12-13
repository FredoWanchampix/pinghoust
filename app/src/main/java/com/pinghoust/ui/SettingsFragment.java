package com.pinghoust.ui;

import android.content.Context;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.pinghoust.HookCatalog;
import com.pinghoust.R;

import java.util.Locale;

/** Вкладка «Настройки»: состояние модуля, оформление, действия, описание и инструкция. */
public final class SettingsFragment extends Fragment {

    private View root;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_settings, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        root = view;
        refreshStatus();

        view.findViewById(R.id.btn_clear_targets).setOnClickListener(v -> {
            int cleared = 0;
            for (TargetsRepository.TargetState state : TargetsRepository.readTargets(requireContext())) {
                TargetsRepository.removeTarget(requireContext(), state.uid);
                cleared++;
            }
            setText(R.id.status_targets, "0");
            Toast.makeText(requireContext(),
                    cleared == 0
                            ? getString(R.string.clear_targets_none)
                            : getString(R.string.clear_targets_done, cleared),
                    Toast.LENGTH_SHORT).show();
        });

        view.findViewById(R.id.row_theme).setOnClickListener(v -> pickTheme());
        view.findViewById(R.id.row_language).setOnClickListener(v -> pickLanguage());
        view.findViewById(R.id.row_hooks).setOnClickListener(v -> showHookList());

        setText(R.id.theme_value,
                ThemeManager.themeLabel(requireContext(), ThemeManager.themeKey(requireContext())));
        String lang = ThemeManager.language(requireContext());
        setText(R.id.language_value,
                "en".equals(lang) ? getString(R.string.language_en) : getString(R.string.language_ru));
    }

    private void refreshStatus() {
        setText(R.id.status_module,
                isModuleActive() ? getString(R.string.module_active) : getString(R.string.module_inactive));
        setText(R.id.status_scope, getString(R.string.scope_value));
        setText(R.id.status_targets, String.valueOf(TargetsRepository.readTargets(requireContext()).size()));
        setText(R.id.status_hooks, String.valueOf(HookCatalog.all().size()));
    }

    private void pickTheme() {
        String[] keys = ThemeManager.THEME_KEYS;
        String[] labels = new String[keys.length];
        int checked = 0;
        String current = ThemeManager.themeKey(requireContext());
        for (int i = 0; i < keys.length; i++) {
            labels[i] = ThemeManager.themeLabel(requireContext(), keys[i]);
            if (keys[i].equals(current)) {
                checked = i;
            }
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.theme_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    ThemeManager.setThemeKey(requireContext(), keys[which]);
                    dialog.dismiss();
                    // Тема перестраивается сразу, без перезапуска приложения и без сброса вкладки.
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).recreateKeepTab();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void pickLanguage() {
        String[] labels = {getString(R.string.language_ru), getString(R.string.language_en)};
        String[] tags = {"ru", "en"};
        String current = ThemeManager.language(requireContext());
        int checked = "en".equals(current) ? 1 : 0;
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.language_title)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    ThemeManager.setLanguage(requireContext(), tags[which]);
                    dialog.dismiss();
                    // Locale текущего процесса, затем локальная перестройка активити.
                    Locale locale = new Locale(tags[which]);
                    Locale.setDefault(locale);
                    Configuration config = new Configuration(getResources().getConfiguration());
                    config.setLocale(locale);
                    requireContext().getResources().updateConfiguration(config,
                            requireContext().getResources().getDisplayMetrics());
                    if (getActivity() instanceof MainActivity) {
                        ((MainActivity) getActivity()).recreateKeepTab();
                    }
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showHookList() {
        StringBuilder sb = new StringBuilder();
        for (HookCatalog.Hook hook : HookCatalog.all()) {
            sb.append("• ").append(hook.title).append("\n").append(hook.summary).append("\n\n");
        }
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.status_hooks)
                .setMessage(sb.toString().trim())
                .setPositiveButton(R.string.ok, null)
                .show();
    }

    private void setText(int id, String text) {
        TextView view = root.findViewById(id);
        if (view != null) {
            view.setText(text);
        }
    }

    private boolean isModuleActive() {
        return getActivity() != null
                && getActivity().getIntent() != null
                && getActivity().getIntent().getBooleanExtra("module_active", false);
    }
}
