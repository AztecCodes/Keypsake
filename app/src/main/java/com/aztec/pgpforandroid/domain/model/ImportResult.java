package com.aztec.pgpforandroid.domain.model;

import java.util.ArrayList;
import java.util.List;

/** Summary of a key import. */
public final class ImportResult {

    /** Fingerprints of keys that were new. */
    public final List<String> imported = new ArrayList<>();
    /** Fingerprints of keys that already existed and were merged. */
    public final List<String> updated = new ArrayList<>();
    /** Number of private keys contained in the import. */
    public int secretKeys;

    /** Creates a new ImportResult. */
    public ImportResult() {
    }

    /**
     * Returns the number of distinct keys imported or updated.
     *
     * @return number of keys
     */
    public int total() {
        return imported.size() + updated.size();
    }

    /**
     * Returns all affected fingerprints, new ones first.
     *
     * @return fingerprints
     */
    public List<String> all() {
        List<String> all = new ArrayList<>(imported);
        all.addAll(updated);
        return all;
    }
}
