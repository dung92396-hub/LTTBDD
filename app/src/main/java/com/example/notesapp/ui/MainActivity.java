package com.example.notesapp.ui;

import android.os.Bundle;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;
import androidx.fragment.app.FragmentTransaction;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.data.local.UserStore;
import com.example.notesapp.data.model.User;
import com.example.notesapp.domain.auth.SessionProtocol;
import com.example.notesapp.ui.notes.NoteListFragment;
import com.example.notesapp.ui.settings.SettingsFragment;
import com.google.android.material.bottomnavigation.BottomNavigationView;

/**
 * Activity chính chứa nhiều fragment (Ghi chú / Cài đặt) và chuyển đổi giữa chúng
 * bằng {@link BottomNavigationView}. Các fragment được giữ lại trong FragmentManager
 * và chỉ ẩn/hiện để bảo toàn trạng thái khi đổi tab.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG_NOTES = "fragment_notes";
    private static final String TAG_SETTINGS = "fragment_settings";
    private static final String STATE_SELECTED = "state_selected_item";

    private BottomNavigationView bottomNav;
    private int selectedItem = R.id.nav_notes;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        ensureDefaultSession();

        setContentView(R.layout.activity_main);
        bottomNav = findViewById(R.id.bottom_nav);
        bottomNav.setOnItemSelectedListener(item -> {
            selectedItem = item.getItemId();
            showTab(selectedItem);
            return true;
        });

        if (savedInstanceState == null) {
            showTab(selectedItem);
        } else {
            selectedItem = savedInstanceState.getInt(STATE_SELECTED, R.id.nav_notes);
            bottomNav.setSelectedItemId(selectedItem);
        }
        setupBackNavigation();
    }

    /**
     * Ứng dụng không còn màn hình đăng nhập: luôn mở bằng tài khoản demo cục bộ
     * để danh sách ghi chú có chủ sở hữu ổn định.
     */
    private void ensureDefaultSession() {
        AuthManager auth = AuthManager.get(this);
        SessionProtocol session = auth.session();
        if (session.isLoggedIn()) {
            return;
        }

        User demo = auth.users().findByEmail(UserStore.DEMO_EMAIL);
        if (demo == null) {
            demo = new User(UserStore.DEMO_EMAIL, UserStore.DEMO_NAME, UserStore.DEMO_PASSWORD);
            auth.users().save(demo);
        }
        session.saveSession(demo, true);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(STATE_SELECTED, selectedItem);
    }

    private void showTab(int itemId) {
        FragmentManager manager = getSupportFragmentManager();
        FragmentTransaction transaction = manager.beginTransaction();

        Fragment notes = manager.findFragmentByTag(TAG_NOTES);
        Fragment settings = manager.findFragmentByTag(TAG_SETTINGS);

        if (itemId == R.id.nav_settings) {
            if (settings == null) {
                settings = new SettingsFragment();
                transaction.add(R.id.fragment_container, settings, TAG_SETTINGS);
            }
            if (notes != null) {
                transaction.hide(notes);
            }
            transaction.show(settings);
        } else {
            if (notes == null) {
                notes = new NoteListFragment();
                transaction.add(R.id.fragment_container, notes, TAG_NOTES);
            }
            if (settings != null) {
                transaction.hide(settings);
            }
            transaction.show(notes);
        }
        transaction.commit();
    }

    private void setupBackNavigation() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                if (selectedItem != R.id.nav_notes) {
                    bottomNav.setSelectedItemId(R.id.nav_notes);
                    return;
                }
                setEnabled(false);
                getOnBackPressedDispatcher().onBackPressed();
            }
        });
    }
}
