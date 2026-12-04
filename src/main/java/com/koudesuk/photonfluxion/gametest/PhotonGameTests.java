package com.koudesuk.photonfluxion.gametest;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.ChamberArcs;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.Mount;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModTags;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.transaction.Transaction;

/**
 * Regression tests, run by the {@code gameTestServer} run configuration (or {@code /test runall} in a dev world).
 * They pin the behaviour existing worlds depend on, so later changes can be checked against it.
 * <p>
 * Every test uses vanilla's 1x1x1 {@code minecraft:empty} structure: maths tests need no world, machine tests use the
 * one block at the test origin and feed it photons, energy and items through its own API.
 */
public final class PhotonGameTests {
    public static final DeferredRegister<Consumer<GameTestHelper>> FUNCTIONS =
            DeferredRegister.create(BuiltInRegistries.TEST_FUNCTION, Photonfluxion.MODID);
    private static final Identifier EMPTY = Identifier.withDefaultNamespace("empty");
    private static final List<Entry> TESTS = new ArrayList<>();

    private record Entry(String name, DeferredHolder<Consumer<GameTestHelper>, Consumer<GameTestHelper>> function, int maxTicks) {}

    static {
        test("chamber_collision_math", 20, PhotonGameTests::chamberCollisionMath);
        test("beam_math", 20, PhotonGameTests::beamMath);
        test("gimbal_limits", 20, PhotonGameTests::gimbalLimits);
        test("activator_default_batch", 200, PhotonGameTests::activatorDefaultBatch);
        test("activator_comparator", 20, PhotonGameTests::activatorComparator);
        test("condenser_has_no_comparator", 20, PhotonGameTests::condenserHasNoComparator);
        test("activator_glass_batch", 200, PhotonGameTests::activatorGlassBatch);
        test("activator_mixed_contents", 200, PhotonGameTests::activatorMixedContents);
        test("optical_glass_rules", 20, PhotonGameTests::opticalGlassRules);
        test("mirror_redstone_steps", 60, PhotonGameTests::mirrorRedstoneSteps);
        test("mirror_redstone_sides", 20, PhotonGameTests::mirrorRedstoneSides);
        test("gimbal_spring", 20, PhotonGameTests::gimbalSpring);
        test("beam_strength", 20, PhotonGameTests::beamStrength);
        test("arc_scale", 20, PhotonGameTests::arcScale);
        test("receiver_surface", 20, PhotonGameTests::receiverSurface);
        test("beam_crossings", 20, PhotonGameTests::beamCrossings);
        test("chamber_one_beam_per_source", 20, PhotonGameTests::chamberOneBeamPerSource);
    }

    private static void test(String name, int maxTicks, Consumer<GameTestHelper> body) {
        TESTS.add(new Entry(name, FUNCTIONS.register(name, () -> body), maxTicks));
    }

    /** Mod bus listener; only fired when game tests are enabled. */
    public static void registerTests(RegisterGameTestsEvent event) {
        Holder<TestEnvironmentDefinition<?>> environment = event.registerEnvironment(Photonfluxion.id("default"));
        for (Entry entry : TESTS) {
            event.registerTest(Photonfluxion.id(entry.name()), new FunctionGameTestInstance(entry.function().getKey(),
                    new TestData<>(environment, EMPTY, entry.maxTicks(), 0, true)));
        }
    }

    // ---- maths -----------------------------------------------------------------------------------------------------

    private static void chamberCollisionMath(GameTestHelper helper) {
        Vec3 east = new Vec3(1, 0, 0);
        Vec3 west = new Vec3(-1, 0, 0);
        Vec3 south = new Vec3(0, 0, 1);
        double min = 0.5;
        expect(helper, "head-on, equal", collided(new long[] {1000, 1000}, new Vec3[] {east, west}, min), 2000);
        expect(helper, "head-on, unequal", collided(new long[] {1000, 400}, new Vec3[] {east, west}, min), 800);
        expect(helper, "perpendicular (alignment 0.5)", collided(new long[] {1000, 1000}, new Vec3[] {east, south}, min), 1000);
        expect(helper, "same direction", collided(new long[] {1000, 1000}, new Vec3[] {east, east}, min), 0);
        expect(helper, "single beam", collided(new long[] {1000}, new Vec3[] {east}, min), 0);
        helper.succeed();
    }

    private static long collided(long[] fluxes, Vec3[] directions, double minAlignment) {
        return CollisionChamberBlockEntity.collidedPhotons(fluxes, directions, minAlignment);
    }

    private static void beamMath(GameTestHelper helper) {
        Vec3 reflected = BeamMath.reflect(new Vec3(1, 0, 0), new Vec3(-1, 0, 0));
        helper.assertTrue(reflected.distanceTo(new Vec3(-1, 0, 0)) < 1.0E-9, "reflect head-on should reverse, got " + reflected);
        Vec3 bent = BeamMath.reflect(new Vec3(1, 0, 0), new Vec3(-1, 1, 0).normalize());
        helper.assertTrue(bent.distanceTo(new Vec3(0, 1, 0)) < 1.0E-9, "45 deg mirror should send the beam up, got " + bent);
        near(helper, "alignment head-on", BeamMath.alignment(new Vec3(1, 0, 0), new Vec3(-1, 0, 0)), 1.0);
        near(helper, "alignment perpendicular", BeamMath.alignment(new Vec3(1, 0, 0), new Vec3(0, 0, 1)), 0.5);
        near(helper, "alignment parallel", BeamMath.alignment(new Vec3(1, 0, 0), new Vec3(1, 0, 0)), 0.0);
        helper.succeed();
    }

    private static void gimbalLimits(GameTestHelper helper) {
        Gimbal mirror = new Gimbal(MirrorBlockEntity.LIMITS);
        mirror.set(370.0, 120.0);
        near(helper, "mirror yaw wraps", mirror.yaw(), 10.0);
        near(helper, "mirror pitch clamps to +90", mirror.pitch(), 90.0);
        mirror.set(-30.0, -200.0);
        near(helper, "mirror pitch clamps to -90", mirror.pitch(), -90.0);
        near(helper, "mirror default pitch", new Gimbal(MirrorBlockEntity.LIMITS).pitch(), MirrorBlockEntity.DEFAULT_PITCH);
        helper.succeed();
    }

    /**
     * The sides of a mirror in its model frame: model east/west (yaw) stay level on every mount, model north/south
     * (pitch) are world up/down on a wall; and the two mappings undo each other.
     */
    private static void mirrorRedstoneSides(GameTestHelper helper) {
        for (Direction facing : Direction.values()) {
            for (Direction model : Direction.values()) {
                Direction world = Mount.COLUMN.toWorld(facing, model);
                helper.assertTrue(Mount.COLUMN.toModel(facing, world) == model, "round trip " + facing + "/" + model);
            }
            helper.assertTrue(Mount.COLUMN.toWorld(facing, Direction.EAST).getAxis().isHorizontal(), "yaw side level, " + facing);
        }
        helper.assertTrue(Mount.COLUMN.toWorld(Direction.UP, Direction.EAST) == Direction.EAST, "floor mirror: model = world");
        for (Direction wall : Direction.Plane.HORIZONTAL) {
            helper.assertTrue(Mount.COLUMN.toWorld(wall, Direction.NORTH).getAxis() == Direction.Axis.Y, "wall pitch side vertical, " + wall);
        }
        helper.succeed();
    }

    /** The drawn angles glide to the real ones: the short way round, without overshooting, and settle. */
    private static void gimbalSpring(GameTestHelper helper) {
        Gimbal gimbal = new Gimbal(MirrorBlockEntity.LIMITS);
        GimbalSpring spring = new GimbalSpring();
        gimbal.set(170.0, 45.0);
        spring.follow(gimbal, Direction.UP, true, 0L);
        near(helper, "first frame snaps", spring.yaw(), 170.0);
        gimbal.set(-170.0, 90.0);
        long frame = 16_000_000L;
        long now = 0L;
        double maxPitch = 0.0;
        for (int i = 0; i < 120; i++) {
            now += frame;
            spring.follow(gimbal, Direction.UP, true, now);
            if (i == 0) {
                helper.assertTrue(Mth.wrapDegrees(spring.yaw() - 170.0F) > 0.0F, "yaw should cross 180, not go back through 0");
            }
            maxPitch = Math.max(maxPitch, spring.pitch());
        }
        helper.assertTrue(maxPitch <= 90.0 + 1.0E-3, "pitch overshot: " + maxPitch);
        helper.assertTrue(Math.abs(Mth.wrapDegrees(spring.yaw() + 170.0F)) < 0.01F, "yaw settled: " + spring.yaw());
        near(helper, "pitch settled", spring.pitch(), 90.0);
        spring.follow(gimbal, Direction.NORTH, true, now + frame);
        gimbal.set(0.0, 45.0);
        spring.follow(gimbal, Direction.NORTH, false, now + 2 * frame);
        near(helper, "no glide outside a world", spring.pitch(), 45.0);
        helper.succeed();
    }

    /** What a Photon Detector shows of a beam's flux: 0 only for none, rising with every doubling, full at the top. */
    private static void beamStrength(GameTestHelper helper) {
        long full = 4_000L;
        helper.assertTrue(BeamSnapshotPayload.strength(0L, full) == 0, "no flux must be strength 0");
        helper.assertTrue(BeamSnapshotPayload.strength(1L, 45_000L) >= 1, "a single photon must still show");
        helper.assertTrue(BeamSnapshotPayload.strength(full, full) == BeamSnapshotPayload.FULL_STRENGTH, "the top flux must be full");
        helper.assertTrue(BeamSnapshotPayload.strength(1_000_000L, full) == BeamSnapshotPayload.FULL_STRENGTH,
                "more than the top stays full");
        int previous = 0;
        for (long flux = 1L; flux <= full; flux *= 2L) {
            int strength = BeamSnapshotPayload.strength(flux, full);
            helper.assertTrue(strength > previous, "strength must rise with flux: " + flux + " -> " + strength);
            previous = strength;
        }
        helper.succeed();
    }

    /** Chamber arcs: intensity 1 at the reference power and a quarter more per tenfold, clamped 0..1.5; rate and share. */
    private static void arcScale(GameTestHelper helper) {
        double reference = 180_000.0;
        helper.assertTrue(ChamberArcs.level(0.0, reference) == 0, "no power must mean no arcs");
        helper.assertTrue(ChamberArcs.level(1.0, reference) > 0, "a trickle of power must still arc");
        near(helper, "a trickle is intensity 0", ChamberArcs.intensity(ChamberArcs.level(1.0, reference)), 0.0);
        near(helper, "the reference is intensity 1", ChamberArcs.intensity(ChamberArcs.level(reference, reference)), 1.0);
        near(helper, "ten times the reference is 1.25", ChamberArcs.intensity(ChamberArcs.level(10.0 * reference, reference)), 1.25);
        helper.assertTrue(ChamberArcs.level(1.0E12, reference) == ChamberArcs.MAX_LEVEL, "intensity must stop at 1.5");
        near(helper, "slowest arc rate", ChamberArcs.rate(0.0), 0.5);
        helper.assertTrue(Math.abs(ChamberArcs.rate(1.0) - 1.35) < 0.01, "arc rate at 1: " + ChamberArcs.rate(1.0));
        near(helper, "fastest arc rate", ChamberArcs.rate(ChamberArcs.MAX_INTENSITY), 2.22);
        near(helper, "fewest outward arcs", ChamberArcs.outwardShare(0.0), 0.15);
        near(helper, "most outward arcs", ChamberArcs.outwardShare(ChamberArcs.MAX_INTENSITY), 0.35);
        near(helper, "slow arcs keep their full sound", ChamberArcs.soundGain(0.5), 1.0);
        double fastest = 20.0 * Math.log10(ChamberArcs.soundGain(ChamberArcs.rate(ChamberArcs.MAX_INTENSITY)));
        helper.assertTrue(Math.abs(fastest + 3.8) < 0.05, "the fastest arcs should be 3.8 dB quieter, got " + fastest);
        helper.succeed();
    }

    /**
     * The receiver surface the arcs crawl over: the square faces 8(1 + sqrt 2) px out, the triangles 8(3 + sqrt 2) /
     * sqrt 3 px, and nowhere beyond its corners (half its 16 px edge times sqrt(5 + 2 sqrt 2)).
     */
    private static void receiverSurface(GameTestHelper helper) {
        double square = 8.0 * (1.0 + Math.sqrt(2.0)) / 16.0;
        double triangle = 8.0 * (3.0 + Math.sqrt(2.0)) / Math.sqrt(3.0) / 16.0;
        double corner = 8.0 * Math.sqrt(5.0 + 2.0 * Math.sqrt(2.0)) / 16.0;
        near(helper, "square face straight up", ChamberStructure.receiverSurface(new Vec3(0.0, 1.0, 0.0)), square);
        near(helper, "square face on an edge diagonal", ChamberStructure.receiverSurface(new Vec3(1.0, 0.0, 1.0).normalize()), square);
        near(helper, "triangle face on a corner diagonal", ChamberStructure.receiverSurface(new Vec3(1.0, 1.0, 1.0).normalize()), triangle);
        RandomSource random = RandomSource.create(7L);
        for (int i = 0; i < 200; i++) {
            Vec3 dir = new Vec3(random.nextGaussian(), random.nextGaussian(), random.nextGaussian()).normalize();
            double surface = ChamberStructure.receiverSurface(dir);
            helper.assertTrue(surface >= square - 1.0E-9 && surface <= corner + 1.0E-9,
                    "surface out of the receiver: " + surface + " along " + dir);
        }
        helper.succeed();
    }

    /**
     * Crossing beams annihilate where they meet, whatever order they come in: two perpendicular beams both end at their
     * crossing; a beam above them and one further along the same line are left alone.
     */
    private static void beamCrossings(GameTestHelper helper) {
        BeamPath along = straight(helper, new Vec3(10, 1.5, 3), new Vec3(20, 1.5, 3));
        BeamPath east = straight(helper, new Vec3(0, 1.5, 3), new Vec3(6, 1.5, 3));
        BeamPath above = straight(helper, new Vec3(0, 3.5, 0), new Vec3(6, 3.5, 0));
        BeamPath south = straight(helper, new Vec3(3, 1.5, 0), new Vec3(3, 1.5, 6));
        double[] cuts = BeamCrossings.cuts(helper.getLevel(), List.of(along, east, above, south), Collections.nCopies(4, null));
        helper.assertTrue(Double.isInfinite(cuts[0]), "a beam further along the line must not be cut, got " + cuts[0]);
        near(helper, "east beam ends at the crossing", cuts[1], 3.0);
        helper.assertTrue(Double.isInfinite(cuts[2]), "a beam above must not be cut, got " + cuts[2]);
        near(helper, "south beam ends at the crossing", cuts[3], 3.0);
        helper.succeed();
    }

    private static BeamPath straight(GameTestHelper helper, Vec3 from, Vec3 to) {
        Vec3 a = helper.absoluteVec(from);
        Vec3 b = helper.absoluteVec(to);
        return new BeamPath(List.of(a, b), BeamEnd.OUT_OF_RANGE, null, b.subtract(a).normalize(), List.of());
    }

    // ---- machines --------------------------------------------------------------------------------------------------

    /**
     * A chamber takes one beam per source and tick. An emitter that keeps firing while the chamber does not tick
     * (loaded but beyond simulation distance) must not pile its beam up: here 100 missed ticks of two head-on beams
     * collide like one tick, not like 100 beams from each side.
     */
    private static void chamberOneBeamPerSource(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        CollisionChamberBlockEntity chamber = new CollisionChamberBlockEntity(pos, ModBlocks.COLLISION_CHAMBER.get().defaultBlockState());
        for (int tick = 0; tick < 100; tick++) {
            chamber.receiveBeam(BeamKind.CONDENSED, 1_000L, new Vec3(-1, 0, 0), pos.east(5));
            chamber.receiveBeam(BeamKind.CONDENSED, 1_000L, new Vec3(1, 0, 0), pos.west(5));
        }
        chamber.serverTick(helper.getLevel());
        expect(helper, "condensed beams", chamber.menuValue(CollisionChamberBlockEntity.CONDENSED_BEAMS), 2);
        expect(helper, "photons collided", chamber.menuValue(CollisionChamberBlockEntity.COLLIDED), 2_000);
        helper.succeed();
    }

    /**
     * Mirror redstone: angle = manual + signal x step. Dust connects only to an axis with a step; an edit sets the
     * actual angle and works the manual one back; a new step turns the mirror at once.
     */
    private static void mirrorRedstoneSteps(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.MIRROR.get());
        MirrorBlockEntity mirror = helper.getBlockEntity(BlockPos.ZERO, MirrorBlockEntity.class);
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        BlockPos east = BlockPos.ZERO.east();
        // dust east of the mirror comes in going west; dust north of it going south
        helper.assertTrue(!helper.getLevel().getBlockState(pos).canRedstoneConnectTo(helper.getLevel(), pos, Direction.WEST),
                "no dust connection without a step");
        mirror.setRedstoneSteps(2.0, 0.0);
        BlockState state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(state.canRedstoneConnectTo(helper.getLevel(), pos, Direction.WEST), "yaw side connects with a yaw step");
        helper.assertTrue(!state.canRedstoneConnectTo(helper.getLevel(), pos, Direction.SOUTH), "pitch side stays unconnected");
        helper.setBlock(east, Blocks.REDSTONE_BLOCK);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    near(helper, "yaw at signal 15", mirror.yaw(), 30.0);
                    near(helper, "pitch untouched", mirror.pitch(), MirrorBlockEntity.DEFAULT_PITCH);
                })
                .thenExecute(() -> {
                    mirror.setAngles(new Angles(50.0, MirrorBlockEntity.DEFAULT_PITCH));
                    near(helper, "edit sets the actual yaw", mirror.yaw(), 50.0);
                    mirror.setRedstoneSteps(1.0, 0.0);
                    near(helper, "new step turns at once (manual 20 + 15 x 1)", mirror.yaw(), 35.0);
                    helper.setBlock(east, Blocks.AIR);
                })
                .thenWaitUntil(() -> near(helper, "back to the manual yaw", mirror.yaw(), 20.0))
                .thenSucceed();
    }

    /** 27 Inactive Photonium Ingots become 27 Photonium Ingots in one operation (the pre data-driven behaviour). */
    private static void activatorDefaultBatch(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_ACTIVATOR.get());
        PhotonActivatorBlockEntity activator = helper.getBlockEntity(BlockPos.ZERO, PhotonActivatorBlockEntity.class);
        insert(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get(), 27);
        BlockPos source = helper.absolutePos(new BlockPos(0, 0, 5));
        helper.onEachTick(() -> {
            fillEnergy(activator.energyFor(null));
            activator.receiveBeam(BeamKind.CONDENSED, 2_000L, new Vec3(0, 0, -1), source);
        });
        helper.succeedWhen(() -> {
            helper.assertTrue(count(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get()) == 0,
                    "ingredients left: " + count(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get()));
            helper.assertTrue(count(activator.results(), ModItems.PHOTONIUM_INGOT.get()) == 27,
                    "photonium made: " + count(activator.results(), ModItems.PHOTONIUM_INGOT.get()));
        });
    }

    /** The Activator reads like a vanilla container: empty 0, one full stack of nine 2 (as a chest would), all full 15. */
    private static void activatorComparator(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_ACTIVATOR.get());
        PhotonActivatorBlockEntity activator = helper.getBlockEntity(BlockPos.ZERO, PhotonActivatorBlockEntity.class);
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        BlockState state = helper.getLevel().getBlockState(pos);
        helper.assertTrue(state.hasAnalogOutputSignal(), "the activator should report a comparator signal");
        expect(helper, "empty", state.getAnalogOutputSignal(helper.getLevel(), pos, Direction.NORTH), 0);
        insert(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get(), 64);
        expect(helper, "one full stack of nine", state.getAnalogOutputSignal(helper.getLevel(), pos, Direction.NORTH), 2);
        insert(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get(), 64 * 8);
        expect(helper, "all slots full", state.getAnalogOutputSignal(helper.getLevel(), pos, Direction.NORTH), 15);
        helper.succeed();
    }

    /** Plain and stained glass share one batch (same recipe) and become Optical Glass. */
    private static void activatorGlassBatch(GameTestHelper helper) {
        PhotonActivatorBlockEntity activator = poweredActivator(helper);
        insert(activator.ingredients(), Items.GLASS, 16);
        insert(activator.ingredients(), Items.RED_STAINED_GLASS, 8);
        helper.succeedWhen(() -> {
            expect(helper, "glass left", count(activator.ingredients(), Items.GLASS) + count(activator.ingredients(), Items.RED_STAINED_GLASS), 0);
            expect(helper, "optical glass made", count(activator.results(), ModItems.OPTICAL_GLASS.get()), 24);
        });
    }

    /**
     * Two recipes in the ingredient slots run one after the other, the first slot's first; an operation never takes
     * the other recipe's items.
     */
    private static void activatorMixedContents(GameTestHelper helper) {
        PhotonActivatorBlockEntity activator = poweredActivator(helper);
        insert(activator.ingredients(), Items.GLASS, 10);
        insert(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get(), 10);
        helper.onEachTick(() -> {
            // the glass goes first: no ingot may be activated while glass is waiting
            if (count(activator.ingredients(), Items.GLASS) > 0) {
                expect(helper, "photonium made before the glass", count(activator.results(), ModItems.PHOTONIUM_INGOT.get()), 0);
                expect(helper, "ingots taken before the glass", count(activator.ingredients(), ModItems.INACTIVE_PHOTONIUM_INGOT.get()), 10);
            }
        });
        helper.succeedWhen(() -> {
            expect(helper, "optical glass made", count(activator.results(), ModItems.OPTICAL_GLASS.get()), 10);
            expect(helper, "photonium made", count(activator.results(), ModItems.PHOTONIUM_INGOT.get()), 10);
        });
    }

    /**
     * Optical Glass lets beams through, is no convention glass, and is no activation ingredient (so "any glass"
     * recipes and the Activator never eat it); tinted glass is not activated either. Needs the runData output.
     */
    private static void opticalGlassRules(GameTestHelper helper) {
        BlockState glass = ModBlocks.OPTICAL_GLASS.get().defaultBlockState();
        helper.assertTrue(glass.is(ModTags.BEAM_TRANSPARENT), "optical glass must be in photonfluxion:beam_transparent");
        helper.assertTrue(!glass.is(Tags.Blocks.GLASS_BLOCKS), "optical glass must not be in c:glass_blocks");
        helper.assertTrue(!ActivationRecipes.isIngredient(helper.getLevel(), new ItemStack(ModItems.OPTICAL_GLASS.get())),
                "optical glass must not be an activation ingredient");
        helper.assertTrue(!ActivationRecipes.isIngredient(helper.getLevel(), new ItemStack(Items.TINTED_GLASS)),
                "tinted glass must not be an activation ingredient");
        helper.assertTrue(ActivationRecipes.isIngredient(helper.getLevel(), new ItemStack(Items.GLASS)),
                "glass must be an activation ingredient");
        helper.succeed();
    }

    /** The Condenser deliberately has no comparator output (comparators keep treating it as a plain block). */
    private static void condenserHasNoComparator(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_CONDENSER.get());
        BlockState state = helper.getLevel().getBlockState(helper.absolutePos(BlockPos.ZERO));
        helper.assertTrue(!state.hasAnalogOutputSignal(), "the condenser must not report a comparator signal");
        helper.succeed();
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    /** An Activator at the test origin, given full energy and a strong beam on its back every tick. */
    private static PhotonActivatorBlockEntity poweredActivator(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_ACTIVATOR.get());
        PhotonActivatorBlockEntity activator = helper.getBlockEntity(BlockPos.ZERO, PhotonActivatorBlockEntity.class);
        BlockPos source = helper.absolutePos(new BlockPos(0, 0, 5));
        helper.onEachTick(() -> {
            fillEnergy(activator.energyFor(null));
            activator.receiveBeam(BeamKind.CONDENSED, 2_000L, new Vec3(0, 0, -1), source);
        });
        return activator;
    }

    private static void insert(ResourceHandler<ItemResource> handler, Item item, int amount) {
        try (Transaction transaction = Transaction.openRoot()) {
            ResourceHandlerUtil.insertStacking(handler, ItemResource.of(item), amount, transaction);
            transaction.commit();
        }
    }

    private static void fillEnergy(EnergyHandler handler) {
        try (Transaction transaction = Transaction.openRoot()) {
            handler.insert(Integer.MAX_VALUE, transaction);
            transaction.commit();
        }
    }

    private static int count(ResourceHandler<ItemResource> handler, Item item) {
        int total = 0;
        for (int i = 0; i < handler.size(); i++) {
            if (handler.getResource(i).is(item)) {
                total += handler.getAmountAsInt(i);
            }
        }
        return total;
    }

    private static void expect(GameTestHelper helper, String what, long actual, long expected) {
        helper.assertTrue(actual == expected, what + ": expected " + expected + ", got " + actual);
    }

    private static void near(GameTestHelper helper, String what, double actual, double expected) {
        helper.assertTrue(Math.abs(actual - expected) < 1.0E-4, what + ": expected " + expected + ", got " + actual);
    }

    private PhotonGameTests() {}
}
