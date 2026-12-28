package io.github.gcjojo.questslib.editor;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

import java.util.Map;

/**
 * Describes one JSON field of a task or a reward, so the quest editor can draw the right input for it.
 * <p>
 * The labels are translation keys, such as "mymod.editor.ring", or plain text if they are in no lang file.
 */
public final class EditorField {
    private final JsonObject json = new JsonObject();

    private EditorField(String key, String label, String type) {
        json.addProperty("key", key);
        json.addProperty("label", label);
        json.addProperty("type", type);
    }

    public static EditorField text(String key, String label) {
        return new EditorField(key, label, "text");
    }

    /** A text which is used as a translation key by the mod. */
    public static EditorField translatable(String key, String label) {
        EditorField field = text(key, label);
        field.json.addProperty("translatable", true);
        return field;
    }

    public static EditorField number(String key, String label) {
        return new EditorField(key, label, "number");
    }

    public static EditorField bool(String key, String label) {
        return new EditorField(key, label, "boolean");
    }

    /** @param options value written in the JSON -> label shown in the editor */
    public static EditorField select(String key, String label, Map<String, String> options) {
        EditorField field = new EditorField(key, label, "select");
        JsonArray array = new JsonArray();
        options.forEach((value, optionLabel) -> {
            JsonObject option = new JsonObject();
            option.addProperty("value", value);
            option.addProperty("label", optionLabel);
            array.add(option);
        });
        field.json.add("options", array);
        return field;
    }

    /** @param registry one of the registry names of {@link GameDataset} */
    public static EditorField registry(String key, String label, String registry) {
        EditorField field = new EditorField(key, label, "registrySelector");
        field.json.addProperty("registryType", registry);
        return field;
    }

    /**
     * A registry selector whose registry depends on the value of another field.
     *
     * @param registries value of the other field -> registry name
     */
    public static EditorField registryBy(String key, String label, String otherField, Map<String, String> registries, String defaultRegistry) {
        EditorField field = registry(key, label, defaultRegistry);
        JsonObject by = new JsonObject();
        by.addProperty("field", otherField);
        JsonObject map = new JsonObject();
        registries.forEach(map::addProperty);
        by.add("map", map);
        field.json.add("registryTypeBy", by);
        return field;
    }

    public static EditorField taskList(String key, String label) {
        return new EditorField(key, label, "taskList");
    }

    public static EditorField rewardList(String key, String label) {
        return new EditorField(key, label, "rewardList");
    }

    public EditorField required() {
        json.addProperty("required", true);
        return this;
    }

    public EditorField multiline() {
        json.addProperty("multiline", true);
        return this;
    }

    /** Only show this field when the task is inside another one. */
    public EditorField subtaskOnly() {
        json.addProperty("subtaskOnly", true);
        return this;
    }

    /** For a registry selector: also accept a tag, written "#namespace:path" in the JSON. */
    public EditorField allowTags() {
        json.addProperty("allowTags", true);
        return this;
    }

    public EditorField range(Integer min, Integer max) {
        if (min != null) json.addProperty("min", min);
        if (max != null) json.addProperty("max", max);
        return this;
    }

    public EditorField defaultValue(String value) {
        return defaultValue(new JsonPrimitive(value));
    }

    public EditorField defaultValue(Number value) {
        return defaultValue(new JsonPrimitive(value));
    }

    public EditorField defaultValue(boolean value) {
        return defaultValue(new JsonPrimitive(value));
    }

    private EditorField defaultValue(JsonElement value) {
        json.add("defaultValue", value);
        return this;
    }

    JsonObject toJson() {
        return json.deepCopy();
    }
}
