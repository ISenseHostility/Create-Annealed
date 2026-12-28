package dev.createannealed.platform.fabric.modern;

import dev.createannealed.CreateAnnealed;
import dev.createannealed.heat.GlassTuning;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Properties;

/**
 * Reads {@code config/create_annealed.properties}. Create Fly doesn't bring the config library that the other
 * Fabric versions of Create have, and a few numbers aren't worth another dependency.
 */
public final class FabricTuningFile {
    private static final Logger LOG = LoggerFactory.getLogger(CreateAnnealed.ID);

    private FabricTuningFile() {}

    public static void load() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve(CreateAnnealed.ID + ".properties");
        try {
            if (Files.notExists(file))
                Files.write(file, defaults());
            Properties values = new Properties();
            try (Reader reader = Files.newBufferedReader(file)) {
                values.load(reader);
            }
            for (GlassTuning.Option option : GlassTuning.OPTIONS)
                option.apply(parse(option, values.getProperty(option.path())));
        } catch (IOException e) {
            LOG.warn("Cannot read {}, using the default values", file, e);
        }
        GlassTuning.validate();
    }

    private static double parse(GlassTuning.Option option, String text) {
        if (text == null)
            return option.fallback();
        try {
            double value = Double.parseDouble(text.trim());
            if (value >= option.min() && value <= option.max())
                return value;
        } catch (NumberFormatException e) {
            // reported below
        }
        LOG.warn("{} has to be a number from {} to {}, but is '{}'. Using {}", option.path(), option.min(), option.max(), text, option.fallback());
        return option.fallback();
    }

    private static List<String> defaults() {
        List<String> lines = new ArrayList<>();
        for (GlassTuning.Option option : GlassTuning.OPTIONS) {
            lines.add("# " + option.comment() + " (" + option.min() + " to " + option.max() + ")");
            lines.add(option.path() + "=" + option.fallback());
            lines.add("");
        }
        return lines;
    }
}
