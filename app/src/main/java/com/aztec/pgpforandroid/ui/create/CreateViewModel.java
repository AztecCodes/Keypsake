package com.aztec.pgpforandroid.ui.create;

import android.text.TextUtils;
import android.widget.EditText;

import androidx.lifecycle.ViewModel;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static java.lang.Integer.parseInt;


/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ViewModel of the CreateFragment
 */
public class CreateViewModel extends ViewModel {
    // TODO: Implement the ViewModel

    //Auswahl der Schlüsselstärke
    private static final String[] arrayKeysize = new String[]{
            "1024-Bit", "2048-Bit", "4096-Bit"
    };

    //Auswahl der Ablaufzeit
    private static final String[] arrayExp = new String[]{
            "90 Days", "180 Days", "1 Year", "2 Years", "5 Years", "Never"
    };

    public String[] getKeySizes(){
        return arrayKeysize;
    }

    public String[] getExpirations(){
        return arrayExp;
    }

    /**
     * Checks if Email is in the right format
     *
     * @param email Die Email
     * @return boolean true for valid false for invalid
     */
    public boolean isEmailValid(String email) {
        String expression = "^[\\w\\.-]+@([\\w\\-]+\\.)+[A-Z]{2,4}$";
        Pattern pattern = Pattern.compile(expression, Pattern.CASE_INSENSITIVE);
        Matcher matcher = pattern.matcher(email);
        return matcher.matches();
    }




    /**
     * Calculates the expiration date of the key
     *
     * @param exp The Expiration Date
     * @return exp The Expiration Date of the Key Pair
     */
    public long getExpiration(String exp) {

        switch (exp) {
            case "90 Days":
                return 90;
            case "180 Days":
                return 180;
            case "1 Year":
                return 365;
            case "2 Years":
                return 730;
            case "5 Years":
                return 1825;
            default:
                return 0;
        }
    }

    /**
     * Converts bits
     *
     * @param bit Ein Bit
     * @return Ergebnis
     */
    public int bitConverter(String bit) {
        return parseInt(bit.substring(0, bit.length() - 4));
    }


}