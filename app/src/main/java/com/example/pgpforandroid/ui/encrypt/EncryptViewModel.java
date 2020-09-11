package com.example.pgpforandroid.ui.encrypt;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;


/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ViewModelof the Encrypt-Fragment
 */
public class EncryptViewModel extends ViewModel {

    //Variablen
    private final MutableLiveData<String> mText;

    /**
     * Constructor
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