package dev.createannealed.platform.fabric.modern;

import dev.createannealed.CreateAnnealed;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Uses the settings of the server while we play there, and our own ones again afterwards. */
final class FabricTuningReceiver {
    private static final Logger LOG = LoggerFactory.getLogger(CreateAnnealed.ID);

    private static boolean borrowed;

    private FabricTuningReceiver() {}

    static void init() {
        ClientPlayNetworking.registerGlobalReceiver(FabricTuningSync.Settings.TYPE, (settings, context) -> {
            FabricTuningFile.apply(settings.values());
            borrowed = !settings.values().equals(FabricTuningFile.own());
            if (borrowed)
                LOG.info("Using the settings of this server, which differ from our own");
        });
        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            if (!borrowed)
                return;
            borrowed = false;
            FabricTuningFile.apply(FabricTuningFile.own());
            LOG.info("Back to our own settings");
        });
    }
}
