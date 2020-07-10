package com.example.pgpforandroid.ui.list;

import android.annotation.SuppressLint;
import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.BaseAdapter;
import android.widget.TextView;

import com.example.pgpforandroid.R;

import java.util.ArrayList;

/**
 * @author Mattia Trottmann
 * @version 1.0
 * @date 10.07.2020
 * Fragment zur Erstellung von ListAdapter
 */
public class CustomListAdapter extends BaseAdapter {

    //Variablen
    private final ArrayList<ListItem> listData;
    private final LayoutInflater layoutInflater;

    /**
     * Konstruktor
     * @param aContext Kontext
     * @param listData Liste
     */
    public CustomListAdapter(Context aContext, ArrayList<ListItem> listData) {
        this.listData = listData;
        layoutInflater = LayoutInflater.from(aContext);
    }

    /**
     * Bekommt Anzahl
     * @return Die Grösse der Liste
     */
    @Override
    public int getCount() {
        return listData.size();
    }

    /**
     * Bekommt Position
     * @param position Position
     * @return Die Position des gesuchten Objekts
     */
    @Override
    public Object getItem(int position) {
        return listData.get(position);
    }

    /**
     * Bekommt ID der Position
     * @param position Position
     * @return Die ID des Eintrags
     */
    @Override
    public long getItemId(int position) {
        return position;
    }

    /**
     * Bekommt View
     * @param position Position
     * @param v View
     * @param vg ViewGroup
     * @return Die View
     */
    @SuppressLint("InflateParams")
    public View getView(int position, View v, ViewGroup vg) {
        ViewHolder holder;
        if (v == null) {
            v = layoutInflater.inflate(R.layout.list_row, null);
            holder = new ViewHolder();
            holder.uName = v.findViewById(R.id.name);
            holder.uDesignation = v.findViewById(R.id.designation);
            holder.uLocation = v.findViewById(R.id.location);
            v.setTag(holder);
        } else {
            holder = (ViewHolder) v.getTag();
        }
        holder.uName.setText(listData.get(position).getName());
        holder.uDesignation.setText(listData.get(position).getDesignation());
        holder.uLocation.setText(listData.get(position).getLocation());
        return v;
    }

    static class ViewHolder {
        TextView uName;
        TextView uDesignation;
        TextView uLocation;
    }
}