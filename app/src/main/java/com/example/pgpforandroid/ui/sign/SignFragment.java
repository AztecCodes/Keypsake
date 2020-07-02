package com.example.pgpforandroid.ui.sign;

import androidx.lifecycle.ViewModelProviders;

import android.os.Bundle;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import com.example.pgpforandroid.R;

/**
 * @author Mattia Trottmann
 * @date 02.07.2020
 * @description Fragment zur Signierung von Nachrichten und Dateien.
 */

public class SignFragment extends Fragment {

    private SignViewModel mViewModel;

    public static SignFragment newInstance() {
        return new SignFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.fragment_sign, container, false);
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(SignViewModel.class);
        // TODO: Use the ViewModel
    }

}