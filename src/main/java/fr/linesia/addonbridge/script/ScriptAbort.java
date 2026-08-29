package fr.linesia.addonbridge.script;

public final class ScriptAbort extends RuntimeException {

    public ScriptAbort(String message) {
        super(message, null, false, false);
    }
}
