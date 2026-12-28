package dev.createannealed.client.legacy;

import dev.createannealed.CreateAnnealed;
import dev.engine_room.flywheel.lib.model.baked.PartialModel;

/** Models that are drawn by block entity renderers rather than being part of a block. */
public final class ModPartials {
    public static final PartialModel MOLTEN_SURFACE = partial("molten_surface");
    public static final PartialModel BLOWPIPE = partial("blowpipe");
    public static final PartialModel BUBBLE = partial("bubble");
    public static final PartialModel MOLD_LEFT = partial("mold_left");
    public static final PartialModel MOLD_RIGHT = partial("mold_right");

    private static PartialModel partial(String name) {
        return PartialModel.of(CreateAnnealed.id("block/partial/" + name));
    }

    /** Partial models have to exist before models are baked. */
    public static void init() {}

    private ModPartials() {}
}
