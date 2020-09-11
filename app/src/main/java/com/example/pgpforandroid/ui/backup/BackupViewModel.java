package com.example.pgpforandroid.ui.backup;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;
import androidx.lifecycle.ViewModel;


/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ViewModel of the BackupClass
 */
public class BackupViewModel extends ViewModel {

    //Variablem
    private final MutableLiveData<String> mText;

    /**
     * Constructor
     */
    public BackupViewModel() {
        mText = new MutableLiveData<>();
        mText.setValue("This is slideshow fragment");
    }

    /**
     *  Text-Getter
     * @return mText
     */
    public LiveData<String> getText() {
        return mText;
    }
}