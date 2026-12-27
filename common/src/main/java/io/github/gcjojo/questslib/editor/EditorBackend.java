package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonObject;

/** Where the editor reads and saves the quests: this game, or the server this game is connected to. */
public interface EditorBackend {
    JsonObject state() throws Exception;

    /** @return the state after the save */
    JsonObject save(JsonObject body) throws Exception;
}
