package com.example.pgpforandroid.ui.list;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * ListItem Klasse
 */
public class ListItem {

    //Variablen
    private String name;
    private String designation;
    private String location;

    /**
     * Name-Getter
     * @return Gibt Namen zurück
     */
    public String getName() {
        return name;
    }

    /**
     * Name-Setter
     * @param name Gewollter Name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Ortschaft-Getter
     * @return Die Ortschaft
     */
    public String getDesignation() {
        return designation;
    }

    /**
     * Ortschaft-Setter
     * @param designation Die gewollte Ortschaft
     */
    public void setDesignation(String designation) {
        this.designation = designation;
    }

    /**
     * Location-Getter
     * @return die Location
     */
    public String getLocation() {
        return location;
    }

    /**
     * Location-Setter
     * @param location Die gewollte Location
     */
    public void setLocation(String location) {
        this.location = location;
    }
}
