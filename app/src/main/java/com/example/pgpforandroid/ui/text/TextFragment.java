package com.example.pgpforandroid.ui.text;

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
 * @description Fragment zur Verschlüsselung und Entschlüsselung von Nachrichten.
 */

public class TextFragment extends Fragment {

    private TextViewModel mViewModel;

    public static TextFragment newInstance() {
        return new TextFragment();
    }

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle savedInstanceState) {
        return inflater.inflate(R.layout.text_fragment, container, false);
    }

    @Override
    public void onActivityCreated(@Nullable Bundle savedInstanceState) {
        super.onActivityCreated(savedInstanceState);
        mViewModel = ViewModelProviders.of(this).get(TextViewModel.class);
        // TODO: Use the ViewModel
    }

}