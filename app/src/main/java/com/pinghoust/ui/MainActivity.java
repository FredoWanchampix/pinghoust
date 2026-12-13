package com.pinghoust.ui;

import android.os.Bundle;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.pinghoust.R;

/**
 * Главный экран: вкладки «Цели» и «Настройки».
 *
 * Навигация НЕ сбрасывается: выбранная вкладка хранится в поле и восстанавливается
 * после любой смены темы или языка (recreate), а не открывает «Цели».
 */
public final class MainActivity extends AppCompatActivity {

    private static final String STATE_TAB = "selected_tab";

    private ExtendedFloatingActionButton fab;
    private BottomNavigationView nav;
    private int selectedTab = R.id.nav_targets;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        nav = findViewById(R.id.nav);
        fab = findViewById(R.id.fab_add);

        if (savedInstanceState != null) {
            int saved = savedInstanceState.getInt(STATE_TAB, R.id.nav_targets);
            if (saved == R.id.nav_settings || saved == R.id.nav_targets) {
                selectedTab = saved;
            }
        }

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_targets) {
                selectedTab = id;
                show(new TargetsFragment());
                fab.show();
                return true;
            }
            if (id == R.id.nav_settings) {
                selectedTab = id;
                show(new SettingsFragment());
                fab.hide();
                return true;
            }
            return false;
        });

        nav.setSelectedItemId(selectedTab);
        show(selectedTab == R.id.nav_settings ? new SettingsFragment() : new TargetsFragment());
        if (selectedTab == R.id.nav_settings) {
            fab.hide();
        }
    }

    @Override
    protected void onSaveInstanceState(@androidx.annotation.NonNull Bundle outState) {
        outState.putInt(STATE_TAB, selectedTab);
        super.onSaveInstanceState(outState);
    }

    /**
     * Перестраивает тему и язык «на лету»: активити пересоздаётся локально,
     * выбранная вкладка сохраняется и восстанавливается, приложение не перезапускается.
     */
    public void recreateKeepTab() {
        recreate();
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }
}
