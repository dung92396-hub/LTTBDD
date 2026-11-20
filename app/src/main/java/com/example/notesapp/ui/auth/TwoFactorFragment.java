package com.example.notesapp.ui.auth;

import android.os.Bundle;
import android.text.TextUtils;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.example.notesapp.R;
import com.example.notesapp.data.auth.AuthManager;
import com.example.notesapp.domain.auth.AuthProtocol;
import com.example.notesapp.domain.auth.AuthResult;
import com.example.notesapp.ui.common.Navigation;
import com.example.notesapp.ui.theme.ThemeManager;
import com.google.android.material.appbar.MaterialToolbar;

/**
 * Fragment xác thực 2 bước, được host trong {@link AuthActivity}.
 */
public class TwoFactorFragment extends Fragment {

    private AuthProtocol auth;
    private EditText etCode;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_two_factor, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        auth = AuthManager.get(requireContext());

        MaterialToolbar toolbar = view.findViewById(R.id.toolbar);
        toolbar.setBackgroundColor(ThemeManager.getAccent(requireContext()));
        toolbar.setNavigationOnClickListener(v -> cancel());

        etCode = view.findViewById(R.id.et_code);
        Button btnVerify = view.findViewById(R.id.btn_verify);
        ThemeManager.tintPrimaryButton(btnVerify);
        btnVerify.setOnClickListener(v -> verify());

        requireActivity().getOnBackPressedDispatcher().addCallback(
                getViewLifecycleOwner(), new OnBackPressedCallback(true) {
                    @Override
                    public void handleOnBackPressed() {
                        cancel();
                    }
                });
    }

    private void verify() {
        String code = etCode.getText().toString().trim();
        if (TextUtils.isEmpty(code)) {
            Toast.makeText(requireContext(), R.string.toast_fill_all, Toast.LENGTH_SHORT).show();
            return;
        }

        AuthResult result = auth.verifyTwoFactor(code);
        if (!result.success) {
            Toast.makeText(requireContext(), result.messageRes, Toast.LENGTH_SHORT).show();
            return;
        }

        Navigation.openNotes(requireActivity());
    }

    private void cancel() {
        auth.clearPending();
        getParentFragmentManager().popBackStack();
    }
}
