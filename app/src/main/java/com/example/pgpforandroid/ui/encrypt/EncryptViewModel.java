package com.example.pgpforandroid.ui.encrypt;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;


/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ViewModel des Encrypt-Fragments
 */
public class EncryptViewModel extends ViewModel {

    //Variablen
    private final MutableLiveData<String> mText;

    /**
     * Konstruktor
     */
    public EncryptViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is gallery fragment");
    }

    /**
     * Text-Getter
     * @return Text
     */
    public LiveData<String> getText() {
        return mText;
    }
}