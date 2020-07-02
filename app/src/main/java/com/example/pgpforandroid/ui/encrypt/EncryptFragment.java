package com.example.pgpforandroid.ui.encrypt;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.Observer;
import androidx.lifecycle.ViewModelProviders;

import com.example.pgpforandroid.R;

public class EncryptFragment extends Fragment {

    private EncryptViewModel encryptViewModel;

    public View onCreateView(@NonNull LayoutInflater inflater,
                             ViewGroup container, Bundle savedInstanceState) {
        encryptViewModel =
                ViewModelProviders.of(this).get(EncryptViewModel.class);
        View root = inflater.inflate(R.layout.fragment_encrypt, container, false);
        final TextView textView = root.findViewById(R.id.text_gallery);
        encryptViewModel.getText().observe(getViewLifecycleOwner(), new Observer<String>() {
            @Override
            public void onChanged(@Nullable String s) {
                textView.setText(s);
            }
        });
        return root;
    }
}