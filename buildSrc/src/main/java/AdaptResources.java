import groovy.json.JsonOutput;
import groovy.json.JsonSlurper;
import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.*;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Recipes, tags, loot tables and models in {@code src/main/resources} are written for NeoForge 1.21.1.
 * This rewrites them into what the other versions and loaders expect, so each one exists only once.
 */
@CacheableTask
public abstract class AdaptResources extends DefaultTask {
    private static final String ID = "create_annealed";
    /** Items whose model changes while the glass glows. */
    private static final Set<String> HOT_ITEMS = Set.of("glass_gather", "blown_bottle", "blown_globe", "blown_brick");

    @InputDirectory
    @PathSensitive(PathSensitivity.RELATIVE)
    public abstract DirectoryProperty getSource();

    /** The list of game tests, which are data files on 26.x. */
    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getTests();

    @Input
    public abstract Property<String> getMinecraft();

    @Input
    public abstract Property<String> getLoader();

    @OutputDirectory
    public abstract DirectoryProperty getOutput();

    private boolean old;
    private boolean modern;
    private String loader;

    @TaskAction
    public void run() throws IOException {
        old = getMinecraft().get().startsWith("1.20");
        modern = getMinecraft().get().startsWith("26");
        loader = getLoader().get();
        Path from = getSource().get().getAsFile().toPath();
        Path to = getOutput().get().getAsFile().toPath();
        getProject().delete(to.toFile());

        List<Path> files;
        try (Stream<Path> walk = Files.walk(from)) {
            files = walk.filter(Files::isRegularFile).sorted().toList();
        }
        for (Path file : files) {
            String path = from.relativize(file).toString().replace('\\', '/');
            if (skipped(path))
                continue;
            Path target = to.resolve(path(path));
            Files.createDirectories(target.getParent());
            if (path.endsWith(".json") && (path.startsWith("data/") || path.contains("/models/")))
                write(target, convert(path, new JsonSlurper().parse(file.toFile())));
            else
                Files.copy(file, target, StandardCopyOption.REPLACE_EXISTING);
            if (modern && path.startsWith("assets/" + ID + "/models/item/") && !path.endsWith("_glowing.json"))
                writeItemDefinition(to, path.substring(path.lastIndexOf('/') + 1, path.length() - 5));
        }
        if (modern)
            writeTestInstances(to);
        // Forge ignores a mod's assets and data without this file. The other loaders make one up.
        if (loader.equals("forge"))
            write(to.resolve("pack.mcmeta"), Map.of("pack", Map.of("pack_format", 15, "description", "Create: Annealed")));
    }

    /** Finds the lines like {@code ALL.put("some_test", new Test(100, ...} in the list of tests. */
    private void writeTestInstances(Path root) throws IOException {
        String source = Files.readString(getTests().get().getAsFile().toPath());
        Matcher test = Pattern.compile("ALL\\.put\\(\"(\\w+)\", new Test\\((\\d+)").matcher(source);
        while (test.find())
            write(root.resolve("data/" + ID + "/test_instance/" + test.group(1) + ".json"), Map.of(
                    "type", "minecraft:function", "function", ID + ":" + test.group(1),
                    "environment", "minecraft:default", "structure", ID + ":line",
                    "max_ticks", Integer.parseInt(test.group(2)), "required", true));
    }

    private boolean skipped(String path) {
        return switch (path) {
            case "fabric.mod.json", ID + ".mixins.json" -> !loader.equals("fabric");
            case "META-INF/mods.toml" -> !loader.equals("forge");
            case "META-INF/neoforge.mods.toml" -> !loader.equals("neoforge");
            default -> false;
        };
    }

    /** Minecraft 1.21 made the data folder names singular. */
    private String path(String path) {
        if (!old || !path.startsWith("data/"))
            return path;
        return path.replace("/recipe/", "/recipes/").replace("/loot_table/", "/loot_tables/")
                .replace("/structure/", "/structures/").replace("/tags/item/", "/tags/items/").replace("/tags/block/", "/tags/blocks/");
    }

    @SuppressWarnings("unchecked")
    private Object convert(String path, Object json) {
        if (path.contains("/recipe/"))
            recipe((Map<String, Object>) json);
        if (path.contains("/models/"))
            model((Map<String, Object>) json);
        return json;
    }

    @SuppressWarnings("unchecked")
    private void recipe(Map<String, Object> json) {
        Map<String, Object> result = (Map<String, Object>) json.get("result");
        if (old && result.containsKey("id"))
            result.put("item", result.remove("id"));
        Map<String, Object> key = (Map<String, Object>) json.get("key");
        for (Map.Entry<String, Object> entry : key.entrySet()) {
            Map<String, Object> ingredient = (Map<String, Object>) entry.getValue();
            if (!modern && ingredient.get("tag") instanceof String tag)
                ingredient.put("tag", oldTag(tag));
            if (modern)
                entry.setValue(ingredient.containsKey("tag") ? "#" + ingredient.get("tag") : ingredient.get("item"));
        }
    }

    /**
     * {@code c:plates/copper} was {@code forge:plates/copper} on Forge. On Fabric it was {@code c:copper_plates}, and
     * Create's Fabric port still calls it that on 1.21.1.
     */
    private String oldTag(String tag) {
        if (!tag.startsWith("c:") || loader.equals("neoforge"))
            return tag;
        if (loader.equals("forge"))
            return "forge:" + tag.substring(2);
        int slash = tag.indexOf('/');
        return slash < 0 ? tag : "c:" + tag.substring(slash + 1) + "_" + tag.substring(2, slash);
    }

    @SuppressWarnings("unchecked")
    private void model(Map<String, Object> json) {
        if (modern) {
            // Glowing items are picked by the item definition now, and brightness is a vanilla model property.
            json.keySet().removeAll(List.of("overrides", "loader", "render_types", "neoforge_data", "render_type"));
            if (json.get("textures") instanceof Map<?, ?> textures && "minecraft:block/chain".equals(textures.get("chain")))
                ((Map<String, Object>) textures).put("chain", "minecraft:block/iron_chain");
        } else if (loader.equals("fabric")) {
            json.keySet().removeAll(List.of("loader", "render_types", "neoforge_data", "render_type"));
        } else if (loader.equals("forge")) {
            rename(json, "neoforge_data", "forge_data");
            if (json.get("loader") instanceof String custom)
                json.put("loader", custom.replace("neoforge:", "forge:"));
        }
        if (!(json.get("elements") instanceof List<?> elements))
            return;
        for (Object each : elements) {
            Map<String, Object> element = (Map<String, Object>) each;
            if (!element.containsKey("neoforge_data"))
                continue;
            if (loader.equals("forge"))
                rename(element, "neoforge_data", "forge_data");
            else if (modern || loader.equals("fabric"))
                element.remove("neoforge_data");
            if (modern)
                element.put("light_emission", 15);
        }
    }

    private static void rename(Map<String, Object> json, String from, String to) {
        if (json.containsKey(from))
            json.put(to, json.remove(from));
    }

    /** Since 1.21.4 every item needs a definition that says which model to use and how to tint it. */
    private void writeItemDefinition(Path root, String item) throws IOException {
        Object model = model(item, HOT_ITEMS.contains(item));
        write(root.resolve("assets/" + ID + "/items/" + item + ".json"), Map.of("model", model));
    }

    private static Map<String, Object> model(String item, boolean hot) {
        Map<String, Object> model = new LinkedHashMap<>();
        model.put("type", "minecraft:model");
        model.put("model", ID + ":item/" + item);
        if (hot)
            model.put("tints", List.of(Map.of("type", ID + ":glass_heat")));
        return model;
    }

    private static void write(Path target, Object json) throws IOException {
        Files.createDirectories(target.getParent());
        Files.writeString(target, JsonOutput.prettyPrint(JsonOutput.toJson(json)) + "\n", StandardCharsets.UTF_8);
    }
}
