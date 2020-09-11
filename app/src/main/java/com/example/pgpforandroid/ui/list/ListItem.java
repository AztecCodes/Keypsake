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
     * @return Returns name
     */
    public String getName() {
        return name;
    }

    /**
     * Name-Setter
     * @param name Sets name
     */
    public void setName(String name) {
        this.name = name;
    }

    /**
     * Location-Getter
     * @return location
     */
    public String getDesignation() {
        return designation;
    }

    /**
     * location-Setter
     * @param designation the wanted location
     */
    public void setDesignation(String designation) {
        this.designation = designation;
    }

    /**
     * Location-Getter
     * @return the location
     */
    public String getLocation() {
        return location;
    }

    /**
     * Location-Setter
     * @param location The wanted location
     */
    public void setLocation(String location) {
        this.location = location;
    }
}
