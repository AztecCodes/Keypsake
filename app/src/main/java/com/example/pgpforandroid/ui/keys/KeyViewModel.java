package com.example.pgpforandroid.ui.keys;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ViewModel für Schlüsselverwaltung
 */
public class KeyViewModel extends ViewModel {

    //Variablen
    private final MutableLiveData<String> mText;

    /**
     * Konstruktor
     */
    public KeyViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is home fragment");
    }

    /**
     * Text-Getter
     * @return Text
     */
    public LiveData<String> getText() {
        return mText;
    }
}