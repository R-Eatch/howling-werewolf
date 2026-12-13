package com.howlingwerewolf.config;
import com.howlingwerewolf.HowlingWerewolf;
import net.fabricmc.loader.api.FabricLoader;
import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.Predicate;

/** Validated, server-authoritative configuration, stored as UTF-8 JSON. */
public final class ConfigSpec {
    private final Map<String, ConfigValue<?>> values;
    private ConfigSpec(Map<String, ConfigValue<?>> values) { this.values = Map.copyOf(values); }
    private volatile boolean loaded;
    public boolean isLoaded() { return loaded; }
    public void load() {
        load(FabricLoader.getInstance().getConfigDir().resolve("howlingwerewolf-common.json"));
    }
    public void reset() { values.values().forEach(ConfigValue::reset); }
    public Set<String> keys() { return values.keySet(); }
    public void load(Path path) {
        Gson gson = new GsonBuilder().setPrettyPrinting().create();
        try {
            JsonObject input = Files.exists(path) ? JsonParser.parseString(Files.readString(path)).getAsJsonObject() : new JsonObject();
            JsonObject output = new JsonObject();
            boolean valid = true;
            for (var entry : values.entrySet()) {
                String key = entry.getKey();
                ConfigValue<?> value = entry.getValue();
                JsonElement raw = input.get(key);
                if (raw != null && !value.read(raw)) {
                    HowlingWerewolf.LOGGER.warn("Invalid configuration value for {}. Keeping its last valid value.", key);
                    valid = false;
                }
                output.add(key, gson.toJsonTree(value.get()));
            }
            if (valid) {
                Files.createDirectories(path.getParent());
                Files.writeString(path, gson.toJson(output) + "\n");
            }
            loaded = true;
        } catch (Exception error) {
            HowlingWerewolf.LOGGER.error("Unable to load {}. Using validated defaults.", path, error);
        }
    }
    public static class ConfigValue<T> {
        private volatile T value;
        private final T initial;
        private void reset() { value = initial; }
        public T getDefault() { return initial; }
        private final Predicate<Object> validator;
        ConfigValue(T value, Predicate<Object> validator) { this.initial=value; this.value=value; this.validator=validator; }
        public T get() { return value; }
        @SuppressWarnings("unchecked") boolean read(JsonElement input) {
            try {
                if (value instanceof Boolean && (!input.isJsonPrimitive() || !input.getAsJsonPrimitive().isBoolean())) {
                    return false;
                }
                Object parsed = value instanceof List<?> ? readStringList(input) : value instanceof Integer ? (Object) input.getAsInt()
                        : value instanceof Double ? (Object) input.getAsDouble() : value instanceof Boolean ? (Object) input.getAsBoolean()
                        : input.getAsString();
                if (!validator.test(parsed)) return false;
                value = (T) parsed;
                return true;
            } catch (RuntimeException ignored) {
                return false;
            }
        }
    }
    private static List<String> readStringList(JsonElement input) {
        List<String> entries = new ArrayList<>();
        for (JsonElement element : input.getAsJsonArray()) {
            if (!element.isJsonPrimitive() || !element.getAsJsonPrimitive().isString()) {
                throw new IllegalArgumentException("Expected a string");
            }
            entries.add(element.getAsString());
        }
        return List.copyOf(entries);
    }
    public static final class DoubleValue extends ConfigValue<Double> {
        DoubleValue(double value,double min,double max) { super(value,v -> v instanceof Double n && Double.isFinite(n) && n>=min && n<=max); }
    }
    public static final class IntValue extends ConfigValue<Integer> {
        IntValue(int value,int min,int max) { super(value,v -> v instanceof Integer n && n>=min && n<=max); }
    }
    public static final class BooleanValue extends ConfigValue<Boolean> { BooleanValue(boolean value) { super(value,v -> v instanceof Boolean); } }
    public static final class Builder {
        private final Map<String,ConfigValue<?>> values=new LinkedHashMap<>();
        private String section="";
        public Builder push(String section) { this.section=section+"."; return this; }
        public Builder pop() { section=""; return this; }
        public Builder comment(String... comments) { return this; }
        public Builder worldRestart() { return this; }
        private <T extends ConfigValue<?>> T add(String name,T value) { values.put(section+name,value); return value; }
        public DoubleValue defineInRange(String name,double value,double min,double max) { return add(name,new DoubleValue(value,min,max)); }
        public IntValue defineInRange(String name,int value,int min,int max) { return add(name,new IntValue(value,min,max)); }
        public BooleanValue define(String name,boolean value) { return add(name,new BooleanValue(value)); }
        public ConfigValue<String> define(String name,String value,Predicate<Object> validator) { return add(name,new ConfigValue<>(value,validator)); }
        public ConfigValue<List<? extends String>> defineListAllowEmpty(
                String name, List<? extends String> defaults, Predicate<Object> validator) {
            return add(name, new ConfigValue<>(List.copyOf(defaults),
                    value -> value instanceof List<?> entries && entries.stream().allMatch(validator)));
        }
        public ConfigSpec build() { return new ConfigSpec(values); }
    }
}
