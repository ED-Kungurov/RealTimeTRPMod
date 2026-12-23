package com.dndmod.dndmod.client;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public class ClientCombatLog {
    private static final int MAX_LOGS = 100;
    private static final List<String> LOGS = new ArrayList<>();
    private static int version = 0;

    public static synchronized void addLog(String entry) {
        LOGS.add(entry);
        if (LOGS.size() > MAX_LOGS) {
            LOGS.remove(0);
        }
        version++;
    }

    public static synchronized List<String> getLogs() {
        List<String> copy = new ArrayList<>(LOGS);
        Collections.reverse(copy);
        return copy;
    }

    public static synchronized int getVersion() {
        return version;
    }

    public static synchronized void clear() {
        LOGS.clear();
        version++;
    }
}
