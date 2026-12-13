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
 */
public final class MainActivity extends AppCompatActivity {

    private ExtendedFloatingActionButton fab;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        ThemeManager.applyTheme(this);
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        BottomNavigationView nav = findViewById(R.id.nav);
        fab = findViewById(R.id.fab_add);

        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_targets) {
                show(new TargetsFragment());
                fab.show();
                return true;
            }
            if (id == R.id.nav_settings) {
                show(new SettingsFragment());
                fab.hide();
                return true;
            }
            return false;
        });

        nav.setSelectedItemId(R.id.nav_targets);
    }

    private void show(Fragment fragment) {
        getSupportFragmentManager()
                .beginTransaction()
                .replace(R.id.container, fragment)
                .commit();
    }
}
