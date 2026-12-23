package com.dndmod.dndmod.client;

/**
 * Клиентский флаг доступности редактора способностей (синхронизируется через GameRule dndAbilityEditor).
 */
public final class ClientEditorState {

    private static boolean editorEnabled = false;

    private ClientEditorState() {}

    public static boolean isEditorEnabled() {
        return editorEnabled;
    }

    public static void setEditorEnabled(boolean enabled) {
        editorEnabled = enabled;
    }

    public static void reset() {
        editorEnabled = false;
    }
}
