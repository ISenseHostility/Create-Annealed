package dev.createannealed.gametest;

import com.google.gson.JsonObject;
import com.simibubi.create.AllBlocks;
import com.simibubi.create.content.equipment.wrench.IWrenchable;
import com.simibubi.create.content.kinetics.belt.BeltBlockEntity;
import com.simibubi.create.content.kinetics.belt.behaviour.DirectBeltInputBehaviour;
import com.simibubi.create.content.kinetics.belt.item.BeltConnectorItem;
import com.simibubi.create.content.kinetics.belt.transport.TransportedItemStack;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmBlockEntity;
import com.simibubi.create.content.kinetics.mechanicalArm.ArmInteractionPoint;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlock;
import com.simibubi.create.content.kinetics.motor.CreativeMotorBlockEntity;
import com.simibubi.create.content.kinetics.simpleRelays.ShaftBlock;
import com.simibubi.create.content.logistics.depot.DepotBlockEntity;
import com.simibubi.create.content.logistics.funnel.BeltFunnelBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlock;
import com.simibubi.create.content.processing.burner.BlazeBurnerBlockEntity;
import com.simibubi.create.foundation.blockEntity.behaviour.BlockEntityBehaviour;
import dev.createannealed.blowing.BlowOutcome;
import dev.createannealed.blowing.BlowingMachineBlock;
import dev.createannealed.blowing.BlowingMachineBlockEntity;
import dev.createannealed.compat.GlassProcesses;
import dev.createannealed.crucible.CrucibleBlockEntity;
import dev.createannealed.heat.GlassHeat;
import dev.createannealed.heat.GlassTuning;
import dev.createannealed.heat.WallThickness;
import dev.createannealed.item.HeatData;
import dev.createannealed.item.HotGlassItem;
import dev.createannealed.registry.ModBlocks;
import dev.createannealed.registry.ModItems;
import dev.createannealed.tunnel.AnnealingTunnelBlock;
import dev.createannealed.tunnel.AnnealingTunnelBlockEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Direction.Axis;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ComparatorBlock;
import net.minecraft.world.level.block.entity.ComparatorBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.stream.Collectors;

/**
 * Builds small glass lines out of real Create parts and checks what falls off the end.
 * Run them for one target with {@code ./gradlew :1.21.1-neoforge:runGameTestServer}. The loader classes
 * next to this one hand them to the game.
 */
public final class GlassGameTests {
    private GlassGameTests() {}

    private static final int Z = 2;
    private static final BlockPos CRUCIBLE = new BlockPos(0, 2, Z);

    /** Name and time limit in ticks of every test. */
    public static final Map<String, Test> ALL = new LinkedHashMap<>();

    public record Test(int ticks, Consumer<GameTestHelper> body) {}

    static {
        ALL.put("cooling_does_not_depend_on_how_often_it_is_read", new Test(100, GlassGameTests::coolingDoesNotDependOnHowOftenItIsRead));
        ALL.put("open_air_locks_in_full_stress", new Test(100, GlassGameTests::openAirLocksInFullStress));
        ALL.put("tunnel_conditions_add_no_stress", new Test(100, GlassGameTests::tunnelConditionsAddNoStress));
        ALL.put("heat_survives_saving", new Test(100, GlassGameTests::heatSurvivesSaving));
        ALL.put("everything_can_be_crafted_and_picked_up_again", new Test(100, GlassGameTests::everythingCanBeCraftedAndPickedUpAgain));
        ALL.put("full_line_makes_bottles", new Test(1500, GlassGameTests::fullLineMakesBottles));
        ALL.put("compact_line_on_slow_belt", new Test(1800, GlassGameTests::compactLineOnSlowBelt));
        ALL.put("blows_on_depots", new Test(200, GlassGameTests::blowsOnDepots));
        ALL.put("thin_walls_give_three_per_gather", new Test(900, GlassGameTests::thinWallsGiveThreePerGather));
        ALL.put("blowing_too_soon_slumps", new Test(300, GlassGameTests::blowingTooSoonSlumps));
        ALL.put("blowing_too_late_cracks", new Test(600, GlassGameTests::blowingTooLateCracks));
        ALL.put("skipping_the_tunnel_shatters", new Test(3000, GlassGameTests::skippingTheTunnelShatters));
        ALL.put("machine_without_mold_lets_gathers_pass", new Test(300, GlassGameTests::machineWithoutMoldLetsGathersPass));
        ALL.put("water_quenches_gathers", new Test(100, GlassGameTests::waterQuenchesGathers));
        ALL.put("crucible_recycles_without_loss", new Test(800, GlassGameTests::crucibleRecyclesWithoutLoss));
        ALL.put("hopper_interface_hands_out_gathers", new Test(400, GlassGameTests::hopperInterfaceHandsOutGathers));
        ALL.put("funnel_works_while_sand_is_waiting", new Test(600, GlassGameTests::funnelWorksWhileSandIsWaiting));
        ALL.put("cold_crucible_gives_nothing", new Test(400, GlassGameTests::coldCrucibleGivesNothing));
        ALL.put("breaking_a_crucible_gives_its_glass_back", new Test(900, GlassGameTests::breakingACrucibleGivesItsGlassBack));
        ALL.put("breaking_a_crucible_just_after_taking_a_gather", new Test(600, GlassGameTests::breakingACrucibleJustAfterTakingAGather));
        ALL.put("goggles_show_no_stress_inside_a_tunnel", new Test(100, GlassGameTests::gogglesShowNoStressInsideATunnel));
        ALL.put("comparator_reads_how_full_a_crucible_is", new Test(1500, GlassGameTests::comparatorReadsHowFullACrucibleIs));
        ALL.put("comparator_reads_how_a_gather_arrived", new Test(400, GlassGameTests::comparatorReadsHowAGatherArrived));
        ALL.put("brick_mold_makes_glass_bricks", new Test(1200, GlassGameTests::brickMoldMakesGlassBricks));
        ALL.put("a_wrench_can_pick_up_every_machine", new Test(100, GlassGameTests::aWrenchCanPickUpEveryMachine));
        ALL.put("an_arm_feeds_a_crucible_and_takes_gathers", new Test(1200, GlassGameTests::anArmFeedsACrucibleAndTakesGathers));
        ALL.put("goggles_show_what_waits_in_a_crucible", new Test(100, GlassGameTests::gogglesShowWhatWaitsInACrucible));
        ALL.put("recipe_viewers_see_every_process", new Test(100, GlassGameTests::recipeViewersSeeEveryProcess));
        ALL.put("every_language_has_every_text", new Test(100, GlassGameTests::everyLanguageHasEveryText));
    }

    // --- the heat model ---------------------------------------------------------------------

    static void coolingDoesNotDependOnHowOftenItIsRead(GameTestHelper helper) {
        GlassHeat start = GlassHeat.fresh(1100, WallThickness.NORMAL, 0);
        GlassHeat once = start.at(400);
        GlassHeat often = start;
        for (int t = 1; t <= 400; t++)
            often = often.at(t);
        near(helper, once.temperature(), often.temperature(), 0.5f, "temperature");
        near(helper, once.stress(), often.stress(), 0.01f, "stress");
        check(helper, start.at(-5) == start, "A clock that is slightly behind must not heat glass up");
        helper.succeed();
    }

    static void openAirLocksInFullStress(GameTestHelper helper) {
        GlassHeat hot = GlassHeat.fresh(1100, WallThickness.NORMAL, 0);
        near(helper, 0, hot.at(100).stress(), 0, "stress while soft");
        GlassHeat cold = hot.at(4000);
        near(helper, 1, cold.stress(), 0.001f, "stress once cold");
        check(helper, cold.isCold() && !cold.isSound(), "Should be cold and flawed");
        near(helper, 1, hot.quenched(20).stress(), 0.001f, "stress after quenching");
        helper.succeed();
    }

    static void tunnelConditionsAddNoStress(GameTestHelper helper) {
        for (WallThickness wall : WallThickness.values()) {
            GlassHeat heat = GlassHeat.fresh(600, wall, 0);
            long t = 0;
            while (!heat.isSet() && t < 2000)
                heat = heat.shielded(t += 4, 5);
            check(helper, heat.isSet(), wall + " glass never set");
            near(helper, 0, heat.stress(), 0.001f, wall + " stress");
        }
        // Leaving halfway through the strain range has to cost about half the stress.
        float middle = (GlassTuning.strainTop + GlassTuning.strainBottom) / 2;
        GlassHeat early = new GlassHeat(middle, 0, WallThickness.NORMAL, 0, 0).at(4000);
        near(helper, 0.5f, early.stress(), 0.01f, "stress after leaving halfway");
        helper.succeed();
    }

    static void heatSurvivesSaving(GameTestHelper helper) {
        ItemStack stack = HotGlassItem.create(ModItems.BLOWN_BOTTLE.get(), new GlassHeat(612.5f, 0.25f, WallThickness.THIN, 1234, 1240));
        ItemStack loaded = TestSupport.saveAndLoad(helper.getLevel(), stack);
        check(helper, ItemStack.matches(stack, loaded), "Heat changed while saving: " + HeatData.get(loaded));
        equal(helper, HeatData.get(loaded), HeatData.get(stack), "saved heat");
        helper.succeed();
    }

    static void everythingCanBeCraftedAndPickedUpAgain(GameTestHelper helper) {
        var level = helper.getLevel();
        for (var item : List.of(ModItems.CRUCIBLE, ModItems.BLOWING_MACHINE, ModItems.ANNEALING_TUNNEL,
                ModItems.GLOBE_LANTERN, ModItems.BOTTLE_MOLD, ModItems.GLOBE_MOLD, ModItems.BRICK_MOLD))
            check(helper, TestSupport.isCraftable(level, item.id(), item.get()), "Cannot craft " + item.id());
        for (var block : List.of(ModBlocks.CRUCIBLE, ModBlocks.BLOWING_MACHINE, ModBlocks.ANNEALING_TUNNEL,
                ModBlocks.GLOBE_LANTERN, ModBlocks.GLASS_BRICKS)) {
            var drops = Block.getDrops(block.get().defaultBlockState(), level, helper.absolutePos(BlockPos.ZERO), null);
            check(helper, drops.size() == 1 && drops.get(0).is(block.get().asItem()), block.id() + " drops " + drops);
        }
        helper.succeed();
    }

    // --- the machines -----------------------------------------------------------------------

    /** Sand in at one end, finished vanilla bottles out at the other. Several in a row, so the line may not fall behind. */
    static void fullLineMakesBottles(GameTestHelper helper) {
        crucible(helper);
        belt(helper, 1, 32, 32);
        funnel(helper);
        blower(helper, 7, 32, ModItems.BOTTLE_MOLD.get());
        tunnel(helper, 15, 31);
        feedCrucible(helper, new ItemStack(Items.SAND, 5));
        helper.succeedWhen(() -> assertDropped(helper, Items.GLASS_BOTTLE, 10));
    }

    /** The smallest comfortable layout: half the belt speed, half the length. */
    static void compactLineOnSlowBelt(GameTestHelper helper) {
        crucible(helper);
        belt(helper, 1, 17, 16);
        funnel(helper);
        blower(helper, 4, 32, ModItems.BOTTLE_MOLD.get());
        tunnel(helper, 8, 16);
        feedCrucible(helper, new ItemStack(Items.SAND, 5));
        helper.succeedWhen(() -> assertDropped(helper, Items.GLASS_BOTTLE, 10));
    }

    static void blowsOnDepots(GameTestHelper helper) {
        BlockPos pos = new BlockPos(3, 1, Z);
        depot(helper, 3);
        blower(helper, 3, 64, ModItems.BOTTLE_MOLD.get());
        helper.runAfterDelay(6, () -> gatherOnDepot(helper, 3, 900));
        helper.succeedWhen(() -> {
            assertOutcome(helper, 3, BlowOutcome.BLOWN);
            ItemStack held = at(helper, pos, DepotBlockEntity.class).getHeldItem()/*? if fly {*//*.stack*//*?}*/;
            check(helper, held.is(ModItems.BLOWN_BOTTLE.get()) && held.getCount() == 2, "The depot holds " + held);
        });
    }

    static void thinWallsGiveThreePerGather(GameTestHelper helper) {
        belt(helper, 1, 30, 32);
        blower(helper, 7, 128, ModItems.GLOBE_MOLD.get());
        tunnel(helper, 10, 29);
        send(helper);
        helper.succeedWhen(() -> assertDropped(helper, ModItems.GLASS_GLOBE.get(), 3));
    }

    static void blowingTooSoonSlumps(GameTestHelper helper) {
        belt(helper, 1, 8, 32);
        blower(helper, 3, 32, ModItems.BOTTLE_MOLD.get());
        send(helper);
        helper.succeedWhen(() -> {
            assertDropped(helper, ModItems.SLUMPED_GLASS.get(), 1);
            assertOutcome(helper, 3, BlowOutcome.TOO_HOT);
        });
    }

    static void blowingTooLateCracks(GameTestHelper helper) {
        belt(helper, 1, 20, 32);
        blower(helper, 16, 32, ModItems.BOTTLE_MOLD.get());
        send(helper);
        helper.succeedWhen(() -> {
            assertDropped(helper, ModItems.CULLET.get(), 3);
            assertOutcome(helper, 16, BlowOutcome.TOO_COLD);
        });
    }

    /** The same line as the working one, just without the tunnel. */
    static void skippingTheTunnelShatters(GameTestHelper helper) {
        belt(helper, 1, 12, 32);
        blower(helper, 7, 32, ModItems.BOTTLE_MOLD.get());
        send(helper);
        helper.succeedWhen(() -> {
            assertDropped(helper, Items.GLASS_BOTTLE, 0);
            assertDropped(helper, ModItems.CULLET.get(), 2);
        });
    }

    static void machineWithoutMoldLetsGathersPass(GameTestHelper helper) {
        belt(helper, 1, 10, 32);
        blower(helper, 6, 32, null);
        send(helper);
        helper.succeedWhen(() -> assertDropped(helper, ModItems.GLASS_GATHER.get(), 1));
    }

    static void waterQuenchesGathers(GameTestHelper helper) {
        helper.setBlock(new BlockPos(3, 1, Z), Blocks.STONE);
        for (Direction d : Direction.Plane.HORIZONTAL)
            helper.setBlock(new BlockPos(3, 2, Z).relative(d), Blocks.STONE);
        helper.setBlock(new BlockPos(3, 2, Z), Blocks.WATER);
        BlockPos pos = helper.absolutePos(new BlockPos(3, 2, Z));
        ItemStack gather = HotGlassItem.create(ModItems.GLASS_GATHER.get(),
                GlassHeat.fresh(1100, WallThickness.SOLID, helper.getLevel().getGameTime()));
        helper.getLevel().addFreshEntity(new ItemEntity(helper.getLevel(), pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, gather, 0, 0, 0));
        helper.succeedWhen(() -> assertDropped(helper, ModItems.CULLET.get(), 3));
    }

    static void crucibleRecyclesWithoutLoss(GameTestHelper helper) {
        crucible(helper);
        feedCrucible(helper, new ItemStack(ModItems.CULLET.get(), 5));
        CrucibleBlockEntity crucible = at(helper, new BlockPos(0, 2, Z), CrucibleBlockEntity.class);
        helper.runAfterDelay(500, () -> {
            check(helper, crucible.getItem(CrucibleBlockEntity.INPUT).isEmpty(), "Cullet left over");
            equal(helper, crucible.gathers(), 1, "gathers from 5 cullet");
            check(helper, !crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1).isEmpty(), "No gather came out");
        });
        helper.runAfterDelay(502, () -> {
            equal(helper, crucible.gathers(), 0, "gathers after taking one");
            near(helper, 2 / 24f, crucible.fill(), 0.001f, "fill left from the other 2 cullet");
            helper.succeed();
        });
    }

    /** Taking gathers one by one has to respect the pause between them, and they have to be hot. */
    static void hopperInterfaceHandsOutGathers(GameTestHelper helper) {
        crucible(helper);
        feedCrucible(helper, new ItemStack(Items.SAND, 3));
        CrucibleBlockEntity crucible = at(helper, new BlockPos(0, 2, Z), CrucibleBlockEntity.class);
        check(helper, !crucible.canTakeItemThroughFace(CrucibleBlockEntity.INPUT, new ItemStack(Items.SAND), Direction.DOWN),
                "Sand can be pulled back out");
        helper.runAfterDelay(350, () -> {
            ItemStack gather = crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1);
            GlassHeat heat = HotGlassItem.heatOf(gather, helper.getLevel().getGameTime());
            check(helper, heat != null, "No gather came out");
            near(helper, crucible.temperature(), heat.temperature(), 5, "gather temperature");
            check(helper, crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1).isEmpty(), "Two gathers at once");
        });
        helper.runAfterDelay(370, () -> {
            check(helper, crucible.getItem(CrucibleBlockEntity.OUTPUT).isEmpty(), "The next gather came too early");
            helper.succeed();
        });
    }

    /** Create's Fabric ports give up on an inventory when the first thing they see in it can't be taken out. */
    static void funnelWorksWhileSandIsWaiting(GameTestHelper helper) {
        crucible(helper);
        feedCrucible(helper, new ItemStack(Items.SAND, 64));
        funnel(helper);
        belt(helper, 1, 3, 32);
        CrucibleBlockEntity crucible = at(helper, new BlockPos(0, 2, Z), CrucibleBlockEntity.class);
        helper.succeedWhen(() -> {
            assertDropped(helper, ModItems.GLASS_GATHER.get(), 1);
            check(helper, !crucible.getItem(CrucibleBlockEntity.INPUT).isEmpty(), "No sand left, so this proves nothing");
        });
    }

    static void coldCrucibleGivesNothing(GameTestHelper helper) {
        helper.setBlock(new BlockPos(0, 2, Z), ModBlocks.CRUCIBLE.get());
        feedCrucible(helper, new ItemStack(Items.SAND, 4));
        helper.runAfterDelay(300, () -> {
            CrucibleBlockEntity crucible = at(helper, new BlockPos(0, 2, Z), CrucibleBlockEntity.class);
            equal(helper, crucible.gathers(), 0, "gathers without heat");
            helper.succeed();
        });
    }

    /** One of 4 sand hasn't melted yet, one is a gather that is ready to be taken, and the other two are 6 cullet. */
    static void breakingACrucibleGivesItsGlassBack(GameTestHelper helper) {
        crucible(helper);
        feedCrucible(helper, new ItemStack(Items.SAND, 4));
        CrucibleBlockEntity crucible = at(helper, CRUCIBLE, CrucibleBlockEntity.class);
        boolean[] broken = {false};
        helper.succeedWhen(() -> {
            if (!broken[0]) {
                check(helper, crucible.gathers() == 3 && !crucible.getItem(CrucibleBlockEntity.OUTPUT).isEmpty(), "Still melting");
                helper.getLevel().destroyBlock(helper.absolutePos(CRUCIBLE), false);
                broken[0] = true;
            }
            assertDropped(helper, ModItems.CULLET.get(), 6);
            assertDropped(helper, Items.SAND, 1);
            assertDropped(helper, ModItems.GLASS_GATHER.get(), 1);
        });
    }

    /** The gather in somebody's hand may not come out a second time. */
    static void breakingACrucibleJustAfterTakingAGather(GameTestHelper helper) {
        crucible(helper);
        feedCrucible(helper, new ItemStack(Items.SAND, 1));
        CrucibleBlockEntity crucible = at(helper, CRUCIBLE, CrucibleBlockEntity.class);
        boolean[] broken = {false};
        helper.succeedWhen(() -> {
            if (!broken[0]) {
                check(helper, !crucible.getItem(CrucibleBlockEntity.OUTPUT).isEmpty(), "Still melting");
                crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1);
                helper.getLevel().destroyBlock(helper.absolutePos(CRUCIBLE), false);
                broken[0] = true;
            }
            assertDropped(helper, ModItems.CULLET.get(), 0);
            assertDropped(helper, ModItems.GLASS_GATHER.get(), 0);
        });
    }

    /** Clients hear about glass in a tunnel once a second. What they know may be 20 ticks old. */
    static void gogglesShowNoStressInsideATunnel(GameTestHelper helper) {
        depot(helper, 3);
        tunnel(helper, 3, 3);
        helper.runAfterDelay(6, () -> {
            long now = helper.getLevel().getGameTime();
            onDepot(helper, 3, HotGlassItem.create(ModItems.BLOWN_BOTTLE.get(),
                    new GlassHeat(520, 0, WallThickness.NORMAL, now - 20, now - 15)));
            String text = goggles(at(helper, new BlockPos(3, 2, Z), AnnealingTunnelBlockEntity.class)::addToGoggleTooltip);
            // 12.5° per second inside, and 25° in open air
            check(helper, text.contains(" 508°C") && text.contains(" 0%"), "The goggles show " + text);
            helper.succeed();
        });
    }

    static void comparatorReadsHowFullACrucibleIs(GameTestHelper helper) {
        crucible(helper);
        comparator(helper, CRUCIBLE);
        CrucibleBlockEntity crucible = at(helper, CRUCIBLE, CrucibleBlockEntity.class);
        int[] highest = {0};
        helper.runAfterDelay(10, () -> {
            equal(helper, comparatorSignal(helper, CRUCIBLE), 0, "signal of an empty crucible");
            feedCrucible(helper, new ItemStack(Items.SAND, 8));
        });
        helper.succeedWhen(() -> {
            int signal = comparatorSignal(helper, CRUCIBLE);
            // First up to 15 while it fills, then down again as somebody takes a gather
            if (highest[0] < 15) {
                check(helper, signal >= highest[0], "The signal fell from " + highest[0] + " to " + signal);
                highest[0] = signal;
                check(helper, signal == 15, "The signal is " + signal + " with " + crucible.gathers() + " gathers");
                crucible.removeItem(CrucibleBlockEntity.OUTPUT, 1);
            }
            equal(helper, signal, 13, "signal with 7 of 8 gathers");
        });
    }

    static void comparatorReadsHowAGatherArrived(GameTestHelper helper) {
        // Too cold, just right and too hot, each on its own machine
        Map<Integer, Float> temperatures = Map.of(3, 600f, 6, 900f, 9, 1100f);
        Map<Integer, Integer> signals = Map.of(3, 5, 6, 10, 9, 15);
        temperatures.forEach((x, temperature) -> {
            depot(helper, x);
            blower(helper, x, 128, ModItems.BOTTLE_MOLD.get());
            comparator(helper, new BlockPos(x, 3, Z));
            helper.runAfterDelay(6, () -> {
                equal(helper, comparatorSignal(helper, new BlockPos(x, 3, Z)), 0, "signal before the first gather");
                gatherOnDepot(helper, x, temperature);
            });
        });
        helper.succeedWhen(() -> signals.forEach((x, signal) -> equal(helper, comparatorSignal(helper, new BlockPos(x, 3, Z)), signal,
                "signal for " + temperatures.get(x) + "°C")));
    }

    static void brickMoldMakesGlassBricks(GameTestHelper helper) {
        belt(helper, 1, 30, 32);
        blower(helper, 7, 32, ModItems.BRICK_MOLD.get());
        tunnel(helper, 15, 29);
        send(helper);
        helper.succeedWhen(() -> {
            assertDropped(helper, ModItems.GLASS_BRICKS.get(), 2);
            assertDropped(helper, ModItems.CULLET.get(), 0);
        });
    }

    /** Create's own wrench code takes care of kinetic blocks, and of everything in this tag. */
    static void aWrenchCanPickUpEveryMachine(GameTestHelper helper) {
        TagKey<Block> tag = TagKey.create(Registries.BLOCK, TestSupport.id("create", "wrench_pickup"));
        for (var block : List.of(ModBlocks.CRUCIBLE, ModBlocks.BLOWING_MACHINE, ModBlocks.ANNEALING_TUNNEL))
            check(helper, block.get() instanceof IWrenchable || block.get().defaultBlockState().is(tag), "A wrench can't pick up " + block.id());
        helper.succeed();
    }

    /** One arm does both: sand from a depot into the crucible, and the gather onto a belt with a Blowing Machine. */
    static void anArmFeedsACrucibleAndTakesGathers(GameTestHelper helper) {
        crucible(helper);
        depot(helper, 2);
        belt(helper, 4, 12, 32);
        blower(helper, 9, 32, ModItems.BOTTLE_MOLD.get());
        BlockPos pos = new BlockPos(2, 2, Z + 2);
        helper.setBlock(pos.below(), Blocks.STONE);
        helper.setBlock(pos, AllBlocks.MECHANICAL_ARM/*? if !fly {*/.get()/*?}*/.defaultBlockState());
        helper.setBlock(pos.east(), AllBlocks.COGWHEEL/*? if !fly {*/.get()/*?}*/.defaultBlockState().setValue(ShaftBlock.AXIS, Axis.Y));
        motor(helper, pos.east().below(), Direction.UP, 128);
        helper.runAfterDelay(6, () -> {
            ArmBlockEntity arm = at(helper, pos, ArmBlockEntity.class);
            List<ArmInteractionPoint> from = new ArrayList<>(), to = new ArrayList<>();
            to.add(armPoint(helper, CRUCIBLE, false));
            to.add(armPoint(helper, new BlockPos(4, 1, Z), false));
            from.add(armPoint(helper, new BlockPos(2, 1, Z), true));
            from.add(armPoint(helper, CRUCIBLE, true));
            TestSupport.set(ArmBlockEntity.class, arm, "inputs", from);
            TestSupport.set(ArmBlockEntity.class, arm, "outputs", to);
            TestSupport.set(ArmBlockEntity.class, arm, "updateInteractionPoints", false);
            onDepot(helper, 2, new ItemStack(Items.SAND, 2));
        });
        helper.succeedWhen(() -> {
            assertDropped(helper, ModItems.BLOWN_BOTTLE.get(), 4);
            assertDropped(helper, Items.SAND, 0);
        });
    }

    private static ArmInteractionPoint armPoint(GameTestHelper helper, BlockPos pos, boolean take) {
        BlockPos at = helper.absolutePos(pos);
        ArmInteractionPoint point = ArmInteractionPoint.create(helper.getLevel(), at, helper.getLevel().getBlockState(at));
        check(helper, point != null, "An arm can't use the block at " + pos);
        if (take)
            point.cycleMode();
        return point;
    }

    static void gogglesShowWhatWaitsInACrucible(GameTestHelper helper) {
        helper.setBlock(CRUCIBLE, ModBlocks.CRUCIBLE.get());
        CrucibleBlockEntity crucible = at(helper, CRUCIBLE, CrucibleBlockEntity.class);
        check(helper, !goggles(crucible::addToGoggleTooltip).contains("x "), "Nothing is waiting yet");
        feedCrucible(helper, new ItemStack(Items.SAND, 5));
        String text = goggles(crucible::addToGoggleTooltip);
        check(helper, text.contains("5x "), "The goggles show " + text);
        helper.succeed();
    }

    static void recipeViewersSeeEveryProcess(GameTestHelper helper) {
        // What one gather takes, for everything that melts
        Map<Item, Integer> melting = new LinkedHashMap<>();
        for (var page : GlassProcesses.melting()) {
            page.inputs().forEach(stack -> melting.put(stack.getItem(), stack.getCount()));
            equal(helper, Set.copyOf(page.usualItems()), page.inputs().stream().map(ItemStack::getItem).collect(Collectors.toSet()),
                    "what is shown before the tags are there");
        }
        equal(helper, melting, Map.of(Items.SAND, 1, Items.RED_SAND, 1, ModItems.SLUMPED_GLASS.get(), 1, ModItems.CULLET.get(), 3), "what melts");

        List<String> blowing = GlassProcesses.blowing().stream().map(b -> b.mold() + " " + b.output()).toList();
        List<String> wanted = new ArrayList<>();
        Map.of(ModItems.BOTTLE_MOLD, ModItems.BLOWN_BOTTLE, ModItems.GLOBE_MOLD, ModItems.BLOWN_GLOBE, ModItems.BRICK_MOLD, ModItems.BLOWN_BRICK)
                .forEach((mold, glass) -> {
                    for (int count = 1; count <= 3; count++)
                        wanted.add(mold.get() + " " + new ItemStack(glass.get(), count));
                });
        check(helper, blowing.size() == wanted.size() && blowing.containsAll(wanted), "Shown for the Blowing Machine: " + blowing);

        Map<Item, Item> annealing = new LinkedHashMap<>();
        GlassProcesses.annealing().forEach(a -> annealing.put(a.glass(), a.glass().finished(1).getItem()));
        equal(helper, annealing, Map.of(ModItems.BLOWN_BOTTLE.get(), Items.GLASS_BOTTLE, ModItems.BLOWN_GLOBE.get(), ModItems.GLASS_GLOBE.get(),
                ModItems.BLOWN_BRICK.get(), ModItems.GLASS_BRICKS.get()), "what is annealed");
        helper.succeed();
    }

    /** With the same number of values to fill in, and with the _marks_ in pairs that Create colors. */
    static void everyLanguageHasEveryText(GameTestHelper helper) {
        JsonObject english = TestSupport.language("en_us");
        for (String code : List.of("de_de", "es_es", "fr_fr", "ja_jp", "pt_br", "ru_ru", "zh_cn")) {
            JsonObject other = TestSupport.language(code);
            equal(helper, other.keySet(), english.keySet(), "the texts in " + code);
            for (String key : english.keySet()) {
                String text = other.get(key).getAsString(), original = english.get(key).getAsString();
                check(helper, !text.isBlank(), code + " has nothing for " + key);
                equal(helper, text.split("%s", -1).length, original.split("%s", -1).length, "parts of " + key + " in " + code);
                check(helper, text.chars().filter(c -> c == '_').count() % 2 == 0, "Loose _ in " + key + " in " + code);
            }
        }
        helper.succeed();
    }

    /** What the goggles say. A server has no translations, so these are the keys. */
    private static String goggles(BiConsumer<List<Component>, Boolean> block) {
        List<Component> tooltip = new ArrayList<>();
        block.accept(tooltip, false);
        return tooltip.stream().map(Component::getString).collect(Collectors.joining("\n"));
    }

    // --- building blocks ----------------------------------------------------------------------

    private static void crucible(GameTestHelper helper) {
        BlockPos burner = new BlockPos(0, 1, Z);
        helper.setBlock(burner, AllBlocks.BLAZE_BURNER/*? if !fly {*/.get()/*?}*/.defaultBlockState()
                .setValue(BlazeBurnerBlock.HEAT_LEVEL, BlazeBurnerBlock.HeatLevel.KINDLED));
        // Fed with a creative blaze cake, so that it keeps this heat
        at(helper, burner, BlazeBurnerBlockEntity.class).isCreative = true;
        helper.setBlock(new BlockPos(0, 2, Z), ModBlocks.CRUCIBLE.get());
    }

    private static void feedCrucible(GameTestHelper helper, ItemStack stack) {
        CrucibleBlockEntity crucible = at(helper, new BlockPos(0, 2, Z), CrucibleBlockEntity.class);
        ItemStack left = crucible.addMaterial(stack);
        check(helper, left.isEmpty(), "The crucible refused " + left);
    }

    /** A belt running east at y = 1. */
    private static void belt(GameTestHelper helper, int from, int to, int rpm) {
        BlockState shaft = AllBlocks.SHAFT/*? if !fly {*/.get()/*?}*/.defaultBlockState().setValue(ShaftBlock.AXIS, Axis.Z);
        helper.setBlock(new BlockPos(from, 1, Z), shaft);
        helper.setBlock(new BlockPos(to, 1, Z), shaft);
        BeltConnectorItem.createBelts(helper.getLevel(), helper.absolutePos(new BlockPos(from, 1, Z)),
                helper.absolutePos(new BlockPos(to, 1, Z)));
        motor(helper, new BlockPos(from, 1, Z - 1), -rpm);
        helper.runAfterDelay(4, () -> {
            BeltBlockEntity belt = at(helper, new BlockPos(from, 1, Z), BeltBlockEntity.class);
            equal(helper, belt.getMovementFacing(), Direction.EAST, "belt direction");
        });
    }

    /** Pulls gathers out of the crucible onto the first belt segment. */
    private static void funnel(GameTestHelper helper) {
        helper.setBlock(new BlockPos(1, 2, Z), AllBlocks.ANDESITE_BELT_FUNNEL/*? if !fly {*/.get()/*?}*/.defaultBlockState()
                .setValue(BeltFunnelBlock.HORIZONTAL_FACING, Direction.EAST)
                .setValue(BeltFunnelBlock.SHAPE, BeltFunnelBlock.Shape.PUSHING));
    }

    private static void blower(GameTestHelper helper, int x, int rpm, Item mold) {
        BlockPos pos = new BlockPos(x, 3, Z);
        helper.setBlock(pos, ModBlocks.BLOWING_MACHINE.get().defaultBlockState()
                .setValue(BlowingMachineBlock.HORIZONTAL_FACING, Direction.NORTH));
        if (mold != null)
            at(helper, pos, BlowingMachineBlockEntity.class).swapMold(new ItemStack(mold));
        motor(helper, pos.north(), rpm);
    }

    private static void depot(GameTestHelper helper, int x) {
        helper.setBlock(new BlockPos(x, 1, Z), AllBlocks.DEPOT/*? if !fly {*/.get()/*?}*/.defaultBlockState());
    }

    private static void gatherOnDepot(GameTestHelper helper, int x, float temperature) {
        onDepot(helper, x, HotGlassItem.create(ModItems.GLASS_GATHER.get(),
                GlassHeat.fresh(temperature, WallThickness.SOLID, helper.getLevel().getGameTime())));
    }

    private static void onDepot(GameTestHelper helper, int x, ItemStack stack) {
        ItemStack left = BlockEntityBehaviour.get(helper.getLevel(), helper.absolutePos(new BlockPos(x, 1, Z)), DirectBeltInputBehaviour.TYPE)
                .handleInsertion(stack, Direction.UP, false);
        check(helper, left.isEmpty(), "The depot refused " + left + ". " + describe(helper));
    }

    /** South of a machine. */
    private static void comparator(GameTestHelper helper, BlockPos machine) {
        helper.setBlock(machine.south().below(), Blocks.STONE);
        helper.setBlock(machine.south(), Blocks.COMPARATOR.defaultBlockState().setValue(ComparatorBlock.FACING, Direction.NORTH));
    }

    private static int comparatorSignal(GameTestHelper helper, BlockPos machine) {
        return at(helper, machine.south(), ComparatorBlockEntity.class).getOutputSignal();
    }

    private static void motor(GameTestHelper helper, BlockPos pos, int rpm) {
        motor(helper, pos, Direction.SOUTH, rpm);
    }

    private static void motor(GameTestHelper helper, BlockPos pos, Direction facing, int rpm) {
        helper.setBlock(pos, AllBlocks.CREATIVE_MOTOR/*? if !fly {*/.get()/*?}*/.defaultBlockState().setValue(CreativeMotorBlock.FACING, facing));
        CreativeMotorBlockEntity motor = at(helper, pos, CreativeMotorBlockEntity.class);
        //? if fly {
        /*motor.generatedSpeed.setValue(rpm);
        *///?} else
        motor.getBehaviour(com.simibubi.create.foundation.blockEntity.behaviour.scrollValue.ScrollValueBehaviour.TYPE).setValue(rpm);
    }

    private static void tunnel(GameTestHelper helper, int from, int to) {
        for (int x = from; x <= to; x++)
            helper.setBlock(new BlockPos(x, 2, Z), ModBlocks.ANNEALING_TUNNEL.get().defaultBlockState()
                    .setValue(AnnealingTunnelBlock.AXIS, Axis.X));
    }

    /** Puts one fresh gather on the start of the belt. */
    private static void send(GameTestHelper helper) {
        helper.runAfterDelay(6, () -> {
            DirectBeltInputBehaviour input = BlockEntityBehaviour.get(helper.getLevel(),
                    helper.absolutePos(new BlockPos(1, 1, Z)), DirectBeltInputBehaviour.TYPE);
            ItemStack gather = HotGlassItem.create(ModItems.GLASS_GATHER.get(),
                    GlassHeat.fresh(GlassTuning.furnaceKindled, WallThickness.SOLID, helper.getLevel().getGameTime()));
            check(helper, input.handleInsertion(gather, Direction.UP, false).isEmpty(), "The belt refused the gather");
        });
    }

    private static void assertDropped(GameTestHelper helper, Item item, int count) {
        int found = helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper, 1), e -> e.getItem().is(item))
                .stream().mapToInt(e -> e.getItem().getCount()).sum();
        check(helper, found == count, "Expected " + count + " " + item + " but found " + found + ". " + describe(helper));
    }

    /** What the line is doing right now, for failure messages. */
    private static String describe(GameTestHelper helper) {
        StringBuilder text = new StringBuilder();
        if (helper.getLevel().getBlockEntity(helper.absolutePos(new BlockPos(1, 1, Z))) instanceof BeltBlockEntity belt
                && belt.getInventory() != null) {
            text.append("Belt speed ").append(belt.getSpeed()).append(", on it: ");
            for (TransportedItemStack on : belt.getInventory().getTransportedItems())
                text.append(on.stack).append(" at ").append(on.beltPosition).append("; ");
        }
        text.append("Lying around: ");
        helper.getLevel().getEntitiesOfClass(ItemEntity.class, area(helper, 3))
                .forEach(e -> text.append(e.getItem()).append(" at ").append(helper.relativePos(e.blockPosition()).toShortString()).append("; "));
        return text.toString();
    }

    private static void assertOutcome(GameTestHelper helper, int x, BlowOutcome outcome) {
        BlowingMachineBlockEntity machine = at(helper, new BlockPos(x, 3, Z), BlowingMachineBlockEntity.class);
        check(helper, machine.lastOutcome() == outcome,
                "Expected " + outcome + " but was " + machine.lastOutcome() + " at " + machine.lastTemperature() + "°C");
    }

    /** The test structure, which is 36 x 5 x 5 blocks, and some space around it. */
    private static AABB area(GameTestHelper helper, int margin) {
        BlockPos from = helper.absolutePos(BlockPos.ZERO);
        return new AABB(from.getX(), from.getY(), from.getZ(), from.getX() + 36, from.getY() + 5, from.getZ() + 5).inflate(margin);
    }

    private static <T> T at(GameTestHelper helper, BlockPos pos, Class<T> type) {
        Object found = helper.getLevel().getBlockEntity(helper.absolutePos(pos));
        check(helper, type.isInstance(found), "Expected " + type.getSimpleName() + " at " + pos + " but found " + found);
        return type.cast(found);
    }

    private static void check(GameTestHelper helper, boolean condition, String message) {
        TestSupport.check(helper, condition, message);
    }

    private static void equal(GameTestHelper helper, Object actual, Object expected, String what) {
        check(helper, java.util.Objects.equals(actual, expected), what + " should be " + expected + " but was " + actual);
    }

    private static void near(GameTestHelper helper, float expected, float actual, float tolerance, String what) {
        check(helper, Math.abs(expected - actual) <= tolerance, what + " should be " + expected + " but was " + actual);
    }
}
