package com.koudesuk.photonfluxion.gametest;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.analyzer.AnalyzerNetwork;
import com.koudesuk.photonfluxion.analyzer.MachineSettings;
import com.koudesuk.photonfluxion.beam.BeamCrossings;
import com.koudesuk.photonfluxion.beam.BeamEnd;
import com.koudesuk.photonfluxion.beam.BeamHit;
import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamNetwork;
import com.koudesuk.photonfluxion.beam.BeamPath;
import com.koudesuk.photonfluxion.beam.BeamRay;
import com.koudesuk.photonfluxion.beam.BeamTracer;
import com.koudesuk.photonfluxion.block.ChamberStructure;
import com.koudesuk.photonfluxion.block.HardLightProjectorBlock;
import com.koudesuk.photonfluxion.block.LiquidPhotonBlock;
import com.koudesuk.photonfluxion.block.MachineBlock;
import com.koudesuk.photonfluxion.block.MirrorBlock;
import com.koudesuk.photonfluxion.block.PhotonCollectorBlock;
import com.koudesuk.photonfluxion.block.PhotonAnalyzerBlock;
import com.koudesuk.photonfluxion.block.PhotonCondenserBlock;
import com.koudesuk.photonfluxion.block.PhotonLiquefierBlock;
import com.koudesuk.photonfluxion.block.PhotonReleaserBlock;
import com.koudesuk.photonfluxion.block.RiderControllerBlock;
import com.koudesuk.photonfluxion.block.RiderStructure;
import com.koudesuk.photonfluxion.block.WrenchActions;
import com.koudesuk.photonfluxion.blockentity.BeamEmitterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.CollisionChamberBlockEntity;
import com.koudesuk.photonfluxion.blockentity.EntangledMirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightBlockEntity;
import com.koudesuk.photonfluxion.blockentity.HardLightProjectorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.MirrorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.OpticalShutterBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonActivatorBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonAnalyzerBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonCondenserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonLiquefierBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonReleaserBlockEntity;
import com.koudesuk.photonfluxion.blockentity.PhotonRiderBlockEntity;
import com.koudesuk.photonfluxion.blockentity.RiderControllerBlockEntity;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.hardlight.HardLightCell;
import com.koudesuk.photonfluxion.hardlight.HardLightQuad;
import com.koudesuk.photonfluxion.hardlight.HardLightRoad;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.light.LightScanner;
import com.koudesuk.photonfluxion.light.LightSourceLedger;
import com.koudesuk.photonfluxion.machine.Angles;
import com.koudesuk.photonfluxion.machine.ChamberArcs;
import com.koudesuk.photonfluxion.machine.FaceMask;
import com.koudesuk.photonfluxion.machine.Gimbal;
import com.koudesuk.photonfluxion.machine.GimbalSpring;
import com.koudesuk.photonfluxion.machine.IrisMotion;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.Mount;
import com.koudesuk.photonfluxion.machine.PortConfig;
import com.koudesuk.photonfluxion.machine.SideConfig;
import com.koudesuk.photonfluxion.menu.PhotonAnalyzerMenu;
import com.koudesuk.photonfluxion.network.AnalyzerSnapshotPayload;
import com.koudesuk.photonfluxion.network.BeamSnapshotPayload;
import com.koudesuk.photonfluxion.network.BeamSync;
import com.koudesuk.photonfluxion.network.RiderStationsPayload;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.registry.ModBlocks;
import com.koudesuk.photonfluxion.registry.ModDataComponents;
import com.koudesuk.photonfluxion.registry.ModEntities;
import com.koudesuk.photonfluxion.registry.ModFluids;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModTags;
import com.koudesuk.photonfluxion.registry.ModTriggers;
import com.koudesuk.photonfluxion.rider.PhotonRideEntity;
import com.koudesuk.photonfluxion.rider.RidePath;
import com.koudesuk.photonfluxion.rider.RiderRoute;

import com.mojang.authlib.GameProfile;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import io.netty.channel.embedded.EmbeddedChannel;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.Connection;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.chicken.Chicken;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathComputationType;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.fluids.FluidStack;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.network.connection.ConnectionType;
import net.neoforged.neoforge.network.registration.NetworkRegistry;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.fluid.FluidResource;
import net.neoforged.neoforge.transfer.fluid.FluidUtil;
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
        test("activator_auto_pull", 100, PhotonGameTests::activatorAutoPull);
        test("optical_glass_rules", 20, PhotonGameTests::opticalGlassRules);
        test("mirror_redstone_steps", 60, PhotonGameTests::mirrorRedstoneSteps);
        test("mirror_redstone_sides", 20, PhotonGameTests::mirrorRedstoneSides);
        test("gimbal_spring", 20, PhotonGameTests::gimbalSpring);
        test("iris_motion", 20, PhotonGameTests::irisMotion);
        test("beam_strength", 20, PhotonGameTests::beamStrength);
        test("arc_scale", 20, PhotonGameTests::arcScale);
        test("receiver_surface", 20, PhotonGameTests::receiverSurface);
        test("beam_crossings", 20, PhotonGameTests::beamCrossings);
        test("chamber_one_beam_per_source", 20, PhotonGameTests::chamberOneBeamPerSource);
        test("collector_shape", 20, PhotonGameTests::collectorShape);
        test("collector_light", 20, PhotonGameTests::collectorLight);
        test("collector_shares", 20, PhotonGameTests::collectorShares);
        test("condenser_shape", 20, PhotonGameTests::condenserShape);
        test("mirror_shape", 20, PhotonGameTests::mirrorShape);
        test("machine_shapes", 20, PhotonGameTests::machineShapes);
        test("liquid_photon_dissipates", 200, PhotonGameTests::liquidPhotonDissipates);
        test("liquid_photon_movement", 40, PhotonGameTests::liquidPhotonMovement);
        test("liquid_photon_effects", 40, PhotonGameTests::liquidPhotonEffects);
        test("activator_clear_faces", 20, PhotonGameTests::activatorClearFaces);
        test("liquefier_round_trip", 20, PhotonGameTests::liquefierRoundTrip);
        test("liquefier_full_tank", 20, PhotonGameTests::liquefierFullTank);
        test("liquefier_shares", 20, PhotonGameTests::liquefierShares);
        test("liquefier_ports", 20, PhotonGameTests::liquefierPorts);
        test("liquefier_pipe", 20, PhotonGameTests::liquefierPipe);
        test("liquefier_auto_output", 100, PhotonGameTests::liquefierAutoOutput);
        test("liquefier_bucket", 20, PhotonGameTests::liquefierBucket);
        test("releaser_input", 20, PhotonGameTests::releaserInput);
        test("releaser_beam", 200, PhotonGameTests::releaserBeam);
        test("releaser_redstone", 100, PhotonGameTests::releaserRedstone);
        test("shutter_opening", 20, PhotonGameTests::shutterOpening);
        test("shutter_alignment", 60, PhotonGameTests::shutterAlignment);
        test("shutter_redstone", 100, PhotonGameTests::shutterRedstone);
        test("hard_light_road", 300, PhotonGameTests::hardLightRoad);
        test("hard_light_redstone", 350, PhotonGameTests::hardLightRedstone);
        test("hard_light_upkeep", 250, PhotonGameTests::hardLightUpkeep);
        test("hard_light_ports", 20, PhotonGameTests::hardLightPorts);
        test("hard_light_preview", 100, PhotonGameTests::hardLightPreview);
        test("hard_light_width", 20, PhotonGameTests::hardLightWidth);
        test("hard_light_slope", 20, PhotonGameTests::hardLightSlope);
        test("hard_light_faces", 20, PhotonGameTests::hardLightFaces);
        test("rider_path", 20, PhotonGameTests::riderPath);
        test("rider_structure", 20, PhotonGameTests::riderStructure);
        test("rider_route", 150, PhotonGameTests::riderRoute);
        test("rider_launch", 250, PhotonGameTests::riderLaunch);
        test("rider_controller", 300, PhotonGameTests::riderController);
        test("beam_unloaded", 20, PhotonGameTests::beamUnloaded);
        test("rider_far_network", 20, PhotonGameTests::riderFarNetwork);
        test("rider_far", 500, PhotonGameTests::riderFar);
        test("rider_hub", 20, PhotonGameTests::riderHub);
        test("rider_shared_machine", 20, PhotonGameTests::riderSharedMachine);
        test("rider_relay", 300, PhotonGameTests::riderRelay);
        test("rider_one_way", 20, PhotonGameTests::riderOneWay);
        test("rider_shortest_way", 20, PhotonGameTests::riderShortestWay);
        test("rider_city", 20, PhotonGameTests::riderCity);
        test("rider_two_controllers", 250, PhotonGameTests::riderTwoControllers);
        test("rider_station_order", 150, PhotonGameTests::riderStationOrder);
        test("condenser_upstream_asleep", 150, PhotonGameTests::condenserUpstreamAsleep);
        test("entangled_pair", 200, PhotonGameTests::entangledPair);
        test("entangled_links", 200, PhotonGameTests::entangledLinks);
        test("entangled_crystal", 20, PhotonGameTests::entangledCrystal);
        test("entangled_crystal_birth", 300, PhotonGameTests::entangledCrystalBirth);
        test("entangled_dimensions", 1000, PhotonGameTests::entangledDimensions);
        test("entangled_rider", 20, PhotonGameTests::entangledRider);
        test("detector_aiming", 60, PhotonGameTests::detectorAiming);
        test("detector_pointing", 100, PhotonGameTests::detectorPointing);
        test("analyzer_system", 80, PhotonGameTests::analyzerSystem);
        test("analyzer_tabs", 300, PhotonGameTests::analyzerTabs);
        test("analyzer_dimensions", 1000, PhotonGameTests::analyzerDimensions);
        test("machine_recipes", 20, PhotonGameTests::machineRecipes);
        test("advancement_tab", 100, PhotonGameTests::advancementTab);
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
        // right angles collide in full whatever noise the directions carry: every pair of condenser facings, every 0.1°
        for (Direction a : Direction.values()) {
            for (Direction b : Direction.values()) {
                if (a.getAxis() != b.getAxis()) {
                    expect(helper, "condensers facing " + a + " and " + b,
                            collided(new long[] {1000, 1000}, new Vec3[] {emitted(a), emitted(b)}, min), 1000);
                }
            }
        }
        for (int tenths = 1; tenths < 900; tenths++) {
            Vec3 left = BeamMath.direction((float) (tenths / 10.0), 0.0);
            Vec3 right = BeamMath.direction((float) (tenths / 10.0 - 90.0), 0.0);
            expect(helper, "right angle at " + tenths / 10.0, collided(new long[] {1000, 1000}, new Vec3[] {left, right}, min), 1000);
        }
        expect(helper, "0.1° closer than a right angle",
                collided(new long[] {1000, 1000}, new Vec3[] {BeamMath.direction(0.0, 0.0), BeamMath.direction(89.9, 0.0)}, min), 0);
        helper.succeed();
    }

    /** The beam direction of a Photon Condenser facing this way with its nozzle straight. */
    private static Vec3 emitted(Direction facing) {
        return Mount.FRONT.toWorld(facing, BeamMath.direction(0.0, 0.0));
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

    /** An iris takes half a second either way, turns round where it is, and is just open or shut when it is first drawn. */
    private static void irisMotion(GameTestHelper helper) {
        long tenth = 100_000_000L;
        IrisMotion iris = new IrisMotion();
        iris.follow(true, true, 0L);
        near(helper, "first frame of an open iris", iris.openness(), 1.0);
        float last = 1.0F;
        for (int frame = 1; frame <= 3; frame++) {
            iris.follow(false, true, frame * tenth);
            helper.assertTrue(iris.openness() < last && iris.openness() > 0.0F, "it must be closing: " + last + " -> " + iris.openness());
            last = iris.openness();
        }
        iris.follow(true, true, 4 * tenth);
        helper.assertTrue(iris.openness() > last && iris.openness() < 1.0F, "it must turn round: " + last + " -> " + iris.openness());
        for (int frame = 5; frame <= 10; frame++) {
            iris.follow(false, true, frame * tenth);
        }
        near(helper, "shut", iris.openness(), 0.0);
        iris.follow(true, false, 11 * tenth);
        near(helper, "no motion outside a world", iris.openness(), 1.0);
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

    /** Auto-pull fills the last room there is, past what does not fit into it, and then leaves the barrel alone until a slot is free. */
    private static void activatorAutoPull(GameTestHelper helper) {
        BlockPos above = BlockPos.ZERO.above();
        Item ingot = ModItems.INACTIVE_PHOTONIUM_INGOT.get();
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_ACTIVATOR.get());
        PhotonActivatorBlockEntity activator = helper.getBlockEntity(BlockPos.ZERO, PhotonActivatorBlockEntity.class);
        insert(activator.ingredients(), ingot, 9 * 64 - 4);
        helper.setBlock(above, Blocks.BARREL);
        BarrelBlockEntity barrel = helper.getBlockEntity(above, BarrelBlockEntity.class);
        barrel.setItem(0, new ItemStack(Items.GLASS, 64));
        barrel.setItem(1, new ItemStack(ingot, 64));
        activator.handleMenuButton(SideConfig.BUTTON_AUTO_PULL);
        helper.startSequence()
                .thenIdle(25)
                .thenExecute(() -> {
                    expect(helper, "ingots in the full slots", count(activator.ingredients(), ingot), 9 * 64);
                    expect(helper, "ingots left in the barrel", barrel.getItem(1).getCount(), 60);
                    expect(helper, "glass left in the barrel", barrel.getItem(0).getCount(), 64);
                    try (Transaction transaction = Transaction.openRoot()) {
                        expect(helper, "ingots taken out", activator.ingredients().extract(0, ItemResource.of(ingot), 64, transaction), 64);
                        transaction.commit();
                    }
                })
                .thenIdle(25)
                .thenExecute(() -> {
                    expect(helper, "glass in the free slot", count(activator.ingredients(), Items.GLASS), 64);
                    expect(helper, "ingots left in the barrel after that", barrel.getItem(1).getCount(), 60);
                    clear(helper, above);
                })
                .thenSucceed();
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

    /**
     * What a Collector finds: every bright block up to its radius and none beyond, whichever chunk section it is in, through
     * glass but not through stone. All in one tick, so no other test gets to see these lights.
     */
    private static void collectorLight(GameTestHelper helper) {
        BlockPos center = BlockPos.ZERO.above(100);
        int radius = PhotonConfig.COLLECTOR_RADIUS.getAsInt();
        double falloff = (radius + 1.0) * (radius + 1.0);
        for (Direction side : Direction.values()) {
            BlockPos edge = center.relative(side, radius);
            BlockPos beyond = edge.relative(side);
            BlockPos between = center.relative(side);
            helper.setBlock(edge, Blocks.GLOWSTONE);
            near(helper, "weight of a light at the edge, " + side, weight(helper, center, edge), 1.0 - radius * radius / falloff);
            helper.setBlock(between, Blocks.GLASS);
            helper.assertTrue(weight(helper, center, edge) > 0.0, "glass must not hide a light, " + side);
            helper.setBlock(between, Blocks.STONE);
            near(helper, "weight of a light behind stone, " + side, weight(helper, center, edge), 0.0);
            helper.setBlock(between, Blocks.AIR);
            helper.setBlock(edge, Blocks.BROWN_MUSHROOM.defaultBlockState());
            near(helper, "weight of a dim light, " + side, weight(helper, center, edge), 0.0);
            helper.setBlock(edge, Blocks.AIR);
            helper.setBlock(beyond, Blocks.GLOWSTONE);
            near(helper, "weight of a light too far away, " + side, weight(helper, center, beyond), 0.0);
            helper.setBlock(beyond, Blocks.AIR);
        }
        helper.succeed();
    }

    /** The weight of the light at {@code light} for a Collector at {@code collector}, 0 when it does not find it. */
    private static double weight(GameTestHelper helper, BlockPos collector, BlockPos light) {
        BlockPos pos = helper.absolutePos(light);
        return LightScanner.scan(helper.getLevel(), helper.absolutePos(collector)).stream()
                .filter(candidate -> candidate.pos().equals(pos)).mapToDouble(LightScanner.Candidate::weight).sum();
    }

    /** Collectors at the same light share it, never get more than it gives, and notice at once when one comes, goes or finds it changed. */
    private static void collectorShares(GameTestHelper helper) {
        LightSourceLedger ledger = new LightSourceLedger();
        BlockPos light = new BlockPos(0, 0, 0);
        BlockPos first = new BlockPos(2, 0, 0);
        BlockPos second = new BlockPos(-3, 0, 0);
        ledger.update(first, List.of(new LightScanner.Candidate(light, 10.0, 0.8)));
        expectShare(helper, "alone", ledger.share(first), 1, false, 8.0);
        ledger.update(second, List.of(new LightScanner.Candidate(light, 10.0, 0.6)));
        expectShare(helper, "the first of two", ledger.share(first), 1, true, 10.0 * 0.8 / 1.4);
        expectShare(helper, "the second of two", ledger.share(second), 1, true, 10.0 * 0.6 / 1.4);
        ledger.update(second, List.of(new LightScanner.Candidate(light, 20.0, 0.6)));
        expectShare(helper, "the first, with a brighter light", ledger.share(first), 1, true, 20.0 * 0.8 / 1.4);
        ledger.update(first, List.of(new LightScanner.Candidate(light, 20.0, 0.8), new LightScanner.Candidate(light.above(), 5.0, 0.5)));
        expectShare(helper, "the first, with a light of its own", ledger.share(first), 2, true, 20.0 * 0.8 / 1.4 + 2.5);
        ledger.update(first, List.of(new LightScanner.Candidate(light, 20.0, 0.8)));
        ledger.update(second, List.of());
        expectShare(helper, "alone again", ledger.share(first), 1, false, 16.0);
        expectShare(helper, "the one without light", ledger.share(second), 0, false, 0.0);
        ledger.remove(first);
        expectShare(helper, "gone", ledger.share(first), 0, false, 0.0);
        helper.succeed();
    }

    private static void expectShare(GameTestHelper helper, String who, LightSourceLedger.Share share, int sources, boolean shared, double rate) {
        expect(helper, "lights of " + who, share.sources(), sources);
        helper.assertTrue(share.isShared() == shared, who + ": shared must be " + shared);
        near(helper, "photons of " + who, share.rate(), rate);
    }

    /**
     * The Collector is as solid as its model: a beam through the middle of the cell always stops, first at the output
     * port on the side it faces, while one down a corner flies on. Blocks still hang below it, and it still counts as
     * solid, so water does not wash it away.
     */
    private static void collectorShape(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState state = ModBlocks.PHOTON_COLLECTOR.get().defaultBlockState().setValue(PhotonCollectorBlock.FACING, facing);
            VoxelShape shape = state.getCollisionShape(helper.getLevel(), pos);
            for (Direction side : Direction.values()) {
                double expected = side == facing || side == Direction.DOWN ? 8.0 : side == Direction.UP ? 6.5 : 3.0;
                near(helper, "reach to " + side + " facing " + facing, reach(helper, shape, pos, side), expected);
            }
            Vec3 corner = Vec3.atLowerCornerOf(pos).add(0.125, 0.0, 0.125);
            helper.assertTrue(shape.clip(corner.add(0.0, 2.0, 0.0), corner.add(0.0, -1.0, 0.0), pos) == null,
                    "a beam down the corner must pass a collector facing " + facing);
            helper.assertTrue(state.isFaceSturdy(helper.getLevel(), pos, Direction.DOWN), "lanterns must hang below, facing " + facing);
            helper.assertTrue(state.isSolid(), "the collector must stay solid, facing " + facing);
        }
        helper.succeed();
    }

    /**
     * The Condenser is a sphere with its nozzle on the side it faces, for players only. A beam into the empty corner of
     * its cell is still taken, and it stays a full block to redstone, attached blocks, pathfinding and water.
     */
    private static void condenserShape(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        PhotonCondenserBlock condenser = ModBlocks.PHOTON_CONDENSER.get();
        Vec3 corner = Vec3.atLowerCornerOf(pos).add(0.0625, 0.0625, 0.0625);
        for (Direction facing : Direction.values()) {
            BlockState state = condenser.defaultBlockState().setValue(PhotonCondenserBlock.FACING, facing);
            VoxelShape shape = state.getCollisionShape(helper.getLevel(), pos);
            for (Direction side : Direction.values()) {
                String which = side + " side, facing " + facing;
                near(helper, "reach to " + which, reach(helper, shape, pos, side), side == facing ? 7.0 : 8.0);
                Vec3 from = corner.relative(side, 2.0);
                Vec3 to = corner.relative(side, -2.0);
                helper.assertTrue(shape.clip(from, to, pos) == null, "the corner must be open, " + which);
                BeamHit hit = condenser.interact(helper.getLevel(), pos, state, new BeamRay(from, to, to.subtract(from).normalize()));
                helper.assertTrue(hit != null && hit.type() == (side == facing ? BeamHit.Type.BLOCK : BeamHit.Type.RECEIVE),
                        "a beam into the corner must be handled as before, " + which);
                helper.assertTrue(state.isFaceSturdy(helper.getLevel(), pos, side), "blocks must attach to the " + which);
            }
            helper.assertTrue(state.isRedstoneConductor(helper.getLevel(), pos), "the condenser must conduct redstone");
            helper.assertTrue(!state.isPathfindable(PathComputationType.LAND), "mobs must not path through the condenser");
            helper.assertTrue(state.isSolid(), "the condenser must stay solid");
        }
        helper.succeed();
    }

    /**
     * The Mirror's base sits on the side opposite to where it faces and the corners above it are open. The arms stand
     * left and right of the mirror, never before or behind it: they turn with the yaw, on every mount.
     */
    private static void mirrorShape(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        for (Direction facing : Direction.values()) {
            BlockState state = ModBlocks.MIRROR.get().defaultBlockState().setValue(MirrorBlock.FACING, facing);
            helper.setBlock(BlockPos.ZERO, state);
            MirrorBlockEntity mirror = helper.getBlockEntity(BlockPos.ZERO, MirrorBlockEntity.class);
            for (int yaw = -180; yaw <= 180; yaw += 45) {
                mirror.setAngles(new Angles(yaw, MirrorBlockEntity.DEFAULT_PITCH));
                VoxelShape turned = state.getCollisionShape(helper.getLevel(), pos);
                for (Direction model : Direction.values()) {
                    // the arms are the model's east and west at yaw 0, its north and south at 90, in the corners between
                    double expected = switch (model.getAxis()) {
                        case X -> yaw % 180 == 0 ? 7.0 : 5.5;
                        case Y -> 8.0;
                        case Z -> yaw % 180 == 90 || yaw % 180 == -90 ? 7.0 : 5.5;
                    };
                    near(helper, "reach to model " + model + " at yaw " + yaw + ", facing " + facing,
                            reach(helper, turned, pos, Mount.COLUMN.toWorld(facing, model)), expected);
                }
            }
            VoxelShape shape = state.getCollisionShape(helper.getLevel(), pos);
            // 6 px off the middle on both axes across the facing: beside the mirror, over the base
            Vec3 edge = Vec3.atCenterOf(pos).add(new Vec3(0.375, 0.375, 0.375).with(facing.getAxis(), 0.0));
            BlockHitResult hit = shape.clip(edge.relative(facing, 2.0), edge.relative(facing, -2.0), pos);
            helper.assertTrue(hit != null, "the base must be on the side opposite to " + facing);
            near(helper, "base top below the middle, facing " + facing, hit.getLocation().distanceTo(edge.relative(facing, -0.3125)), 0.0);
            helper.assertTrue(state.isSolid(), "the mirror must stay solid");
        }
        helper.succeed();
    }

    /**
     * Releaser, Analyzer, Liquefier, Projector and Rider Controller are as solid as their models, turned the way they face,
     * and the Shutter's box turns with its angles. Whatever attaches to the last five still finds a whole block.
     */
    private static void machineShapes(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        for (Direction facing : Direction.values()) {
            BlockState releaser = ModBlocks.PHOTON_RELEASER.get().defaultBlockState().setValue(PhotonReleaserBlock.FACING, facing);
            for (Direction model : Direction.values()) {
                expectReach(helper, releaser, facing, model, switch (model.getAxis()) {
                    case X, Y -> 6.0;
                    case Z -> 8.0;
                });
            }
        }
        for (Direction facing : Direction.Plane.HORIZONTAL) {
            BlockState analyzer = ModBlocks.PHOTON_ANALYZER.get().defaultBlockState().setValue(PhotonAnalyzerBlock.FACING, facing);
            for (Direction model : Direction.values()) {
                expectReach(helper, analyzer, facing, model, switch (model) {
                    case NORTH -> 3.0; // the screen
                    case EAST, WEST, DOWN -> 7.0;
                    case SOUTH, UP -> 8.0;
                });
            }
            expectWholeSides(helper, analyzer);
            BlockState liquefier = ModBlocks.PHOTON_LIQUEFIER.get().defaultBlockState().setValue(PhotonLiquefierBlock.FACING, facing);
            for (Direction model : Direction.values()) {
                // the panes of the tank lie behind the frame around them
                expectReach(helper, liquefier, facing, model, model.getAxis() == Direction.Axis.X ? 7.0 : 8.0);
            }
            expectWholeSides(helper, liquefier);
            BlockState projector = ModBlocks.HARD_LIGHT_PROJECTOR.get().defaultBlockState().setValue(HardLightProjectorBlock.FACING, facing);
            expectReach(helper, projector, facing, Direction.NORTH, 7.0);
            expectReach(helper, projector, facing, Direction.SOUTH, 8.0);
            expectReach(helper, projector, facing, Direction.EAST, 8.0);
            expectReach(helper, projector, facing, Direction.UP, 8.0);
            expectWholeSides(helper, projector);
            BlockState controller = ModBlocks.RIDER_CONTROLLER.get().defaultBlockState().setValue(RiderControllerBlock.FACING, facing);
            expectReach(helper, controller, facing, Direction.SOUTH, 6.0);
            expectReach(helper, controller, facing, Direction.EAST, 7.0);
            expectReach(helper, controller, facing, Direction.DOWN, 8.0);
            expectWholeSides(helper, controller);
            for (BlockState state : List.of(analyzer, liquefier, projector, controller)) {
                helper.assertTrue(state.isRedstoneConductor(helper.getLevel(), pos), state.getBlock() + " must conduct redstone, facing " + facing);
            }
        }

        BlockState shutterState = ModBlocks.OPTICAL_SHUTTER.get().defaultBlockState();
        helper.setBlock(BlockPos.ZERO, shutterState);
        OpticalShutterBlockEntity shutter = helper.getBlockEntity(BlockPos.ZERO, OpticalShutterBlockEntity.class);
        for (Direction.Axis thin : Direction.Axis.values()) {
            shutter.setAngles(new Angles(thin == Direction.Axis.X ? 90.0 : 0.0, thin == Direction.Axis.Y ? 90.0 : 0.0));
            VoxelShape shape = shutterState.getCollisionShape(helper.getLevel(), pos);
            for (Direction side : Direction.values()) {
                near(helper, "reach of a Shutter thin along " + thin + " to " + side, reach(helper, shape, pos, side), side.getAxis() == thin ? 2.5 : 8.0);
            }
        }
        expectWholeSides(helper, shutterState);
        helper.assertTrue(shutterState.isSolid(), "the Shutter must stay solid");
        helper.succeed();
    }

    /** {@link #reach} to the side of the world that the side {@code model} of a machine with its front to the north ends up on. */
    private static void expectReach(GameTestHelper helper, BlockState state, Direction facing, Direction model, double expected) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        near(helper, state.getBlock() + ": reach to model " + model + ", facing " + facing,
                reach(helper, state.getCollisionShape(helper.getLevel(), pos), pos, Mount.FRONT.toWorld(facing, model)), expected);
    }

    private static void expectWholeSides(GameTestHelper helper, BlockState state) {
        for (Direction side : Direction.values()) {
            helper.assertTrue(state.isFaceSturdy(helper.getLevel(), helper.absolutePos(BlockPos.ZERO), side),
                    "blocks must attach to the " + side + " side of " + state.getBlock());
        }
    }

    /** Pixels from the middle of the cell to the first solid point met coming in from {@code side}. */
    private static double reach(GameTestHelper helper, VoxelShape shape, BlockPos pos, Direction side) {
        Vec3 middle = Vec3.atCenterOf(pos);
        BlockHitResult hit = shape.clip(middle.relative(side, 2.0), middle, pos);
        helper.assertTrue(hit != null, "nothing solid between the middle and " + side);
        return hit.getLocation().distanceTo(middle) * 16.0;
    }

    /** The Condenser deliberately has no comparator output (comparators keep treating it as a plain block). */
    private static void condenserHasNoComparator(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_CONDENSER.get());
        BlockState state = helper.getLevel().getBlockState(helper.absolutePos(BlockPos.ZERO));
        helper.assertTrue(!state.hasAnalogOutputSignal(), "the condenser must not report a comparator signal");
        helper.succeed();
    }

    /**
     * Poured out, Liquid Photon sinks and dims where it is until nothing is left. It never spreads, cannot be taken back
     * with a bucket and is no light source for collectors, so nothing gains photons from it.
     */
    private static void liquidPhotonDissipates(GameTestHelper helper) {
        FluidStack inBucket = FluidUtil.getFirstStackContained(new ItemStack(ModItems.LIQUID_PHOTON_BUCKET.get()));
        helper.assertTrue(inBucket.getFluid() == ModFluids.LIQUID_PHOTON.get(), "the bucket must hold Liquid Photon, got " + inBucket);
        expect(helper, "one bucket", inBucket.getAmount(), FluidType.BUCKET_VOLUME);

        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        BlockState poured = ModBlocks.LIQUID_PHOTON.get().defaultBlockState();
        helper.assertTrue(poured.is(ModTags.LIGHT_SOURCE_BLACKLIST), "collectors must not gather from Liquid Photon");
        expect(helper, "light when full", poured.getLightEmission(helper.getLevel(), pos), 15);
        helper.setBlock(BlockPos.ZERO, poured);
        helper.assertTrue(ModBlocks.LIQUID_PHOTON.get().pickupBlock(null, helper.getLevel(), pos, poured).isEmpty(),
                "a bucket must not take it back");
        helper.assertTrue(helper.getBlockState(BlockPos.ZERO).is(ModBlocks.LIQUID_PHOTON), "trying to must not remove it");

        BlockState[] last = {poured};
        helper.onEachTick(() -> {
            BlockState now = helper.getBlockState(BlockPos.ZERO);
            helper.assertTrue(now.getFluidState().getAmount() <= last[0].getFluidState().getAmount(), "it must only sink");
            helper.assertTrue(now.getLightEmission(helper.getLevel(), pos) <= last[0].getLightEmission(helper.getLevel(), pos), "it must only dim");
            for (Direction side : Direction.values()) {
                helper.assertTrue(!helper.getLevel().getBlockState(pos.relative(side)).is(ModBlocks.LIQUID_PHOTON), "it must not spread " + side);
            }
            last[0] = now;
        });
        helper.runAfterDelay(PhotonConfig.LIQUID_PHOTON_DISSIPATE_TICKS.getAsInt() / 2, () -> {
            int amount = helper.getBlockState(BlockPos.ZERO).getFluidState().getAmount();
            helper.assertTrue(amount > 0 && amount < 8, "halfway through it must be partly gone, got " + amount);
        });
        helper.succeedWhen(() -> helper.assertTrue(helper.getBlockState(BlockPos.ZERO).isAir(), "it must be gone in the end"));
    }

    /** Whoever is inside Liquid Photon keeps falling and can be moved; NeoForge's default would hold them in the air. */
    private static void liquidPhotonMovement(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.LIQUID_PHOTON.get());
        Chicken chicken = helper.spawnWithNoFreeWill(EntityType.CHICKEN, new Vec3(0.5, 0.25, 0.5));
        chicken.setDeltaMovement(0.1, 0.0, 0.0);
        Vec3 start = chicken.position();
        helper.runAfterDelay(20, () -> {
            Vec3 moved = chicken.position().subtract(start);
            chicken.discard();
            near(helper, "fallen to the ground", moved.y, -0.25);
            helper.assertTrue(moved.x > 0.1, "a push must move it, got " + moved.x);
            helper.succeed();
        });
    }

    /** Touching the liquid gives Glowing and Night Vision; hovering in the same block above what is left of it does not. */
    private static void liquidPhotonEffects(GameTestHelper helper) {
        BlockState full = ModBlocks.LIQUID_PHOTON.get().defaultBlockState();
        helper.setBlock(BlockPos.ZERO, full.setValue(LiquidBlock.LEVEL, LiquidPhotonBlock.HEIGHTS - 1));
        Chicken chicken = helper.spawnWithNoFreeWill(EntityType.CHICKEN, new Vec3(0.5, 0.25, 0.5));
        chicken.setNoGravity(true);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(chicken.getActiveEffects().isEmpty(), "no effect above the liquid, got " + chicken.getActiveEffects());
                    helper.setBlock(BlockPos.ZERO, full);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    expectFreshEffect(helper, chicken.getEffect(MobEffects.GLOWING));
                    expectFreshEffect(helper, chicken.getEffect(MobEffects.NIGHT_VISION));
                    chicken.discard();
                })
                .thenSucceed();
    }

    private static void expectFreshEffect(GameTestHelper helper, @Nullable MobEffectInstance effect) {
        int ticks = PhotonConfig.LIQUID_PHOTON_EFFECT_SECONDS.getAsInt() * 20;
        helper.assertTrue(effect != null && effect.getDuration() > ticks - 5 && effect.getDuration() <= ticks,
                "an effect of about " + ticks + " ticks, got " + effect);
    }

    /** One button sets the items of every face to none, another one the FE, each leaving the other alone. */
    private static void activatorClearFaces(GameTestHelper helper) {
        SideConfig sides = new SideConfig(PhotonActivatorBlockEntity.BEAM_FACE);
        int energy = sides.energyMask();
        helper.assertTrue(sides.press(SideConfig.BUTTON_CLEAR_ITEMS), "the default items must be cleared");
        expect(helper, "item faces", sides.packedItems(), 0);
        expect(helper, "FE faces after clearing the items", sides.energyMask(), energy);
        helper.assertTrue(sides.press(SideConfig.BUTTON_CLEAR_ENERGY), "the default FE must be cleared");
        expect(helper, "FE faces", sides.energyMask(), 0);
        helper.assertTrue(!sides.press(SideConfig.BUTTON_CLEAR_ITEMS) && !sides.press(SideConfig.BUTTON_CLEAR_ENERGY), "nothing is left to clear");
        helper.succeed();
    }

    /**
     * Photons into Liquid Photon and back: 95 % each way, never more than went in, whether they come as strong beams or
     * one at a time. Switching the mode moves nothing: the liquid stays here, the photons stay in the Releaser.
     */
    private static void liquefierRoundTrip(GameTestHelper helper) {
        PhotonLiquefierBlockEntity liquefier = looseLiquefier(helper);
        liquefy(helper, liquefier, 1_000L, 20);
        expect(helper, "mB from 20 000 photons", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 190);
        expect(helper, "energy left after a tick", liquefier.menuValue(PhotonLiquefierBlockEntity.ENERGY),
                PhotonConfig.LIQUEFIER_ENERGY_CAPACITY.getAsInt() - PhotonConfig.LIQUEFIER_ENERGY_PER_TICK.getAsInt());
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        liquefier.serverTick(helper.getLevel());
        helper.assertTrue(liquefier.status() == MachineStatus.NO_RELEASER, "status without a Releaser: " + liquefier.status());
        expect(helper, "mB without a Releaser", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 190);

        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO.above(), Direction.UP);
        liquefier.serverTick(helper.getLevel());
        expect(helper, "photons restored", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 18_050);
        expect(helper, "mB left", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 0);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);
        liquefier.serverTick(helper.getLevel());
        releaser.serverTick(helper.getLevel());
        expect(helper, "photons after switching back", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 18_050);

        PhotonLiquefierBlockEntity trickle = looseLiquefier(helper);
        liquefy(helper, trickle, 1L, 1_000);
        expect(helper, "mB from 1 000 single photons", trickle.menuValue(PhotonLiquefierBlockEntity.LIQUID), 9);
        clear(helper, BlockPos.ZERO.above());
        helper.succeed();
    }

    /** A full tank stops the machine and its energy use; a full Releaser stops restoring, with the liquid kept. */
    private static void liquefierFullTank(GameTestHelper helper) {
        PhotonLiquefierBlockEntity liquefier = looseLiquefier(helper);
        liquefy(helper, liquefier, 1_000_000L, 1);
        expect(helper, "mB from one tick at the top rate", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 475);
        liquefy(helper, liquefier, 1_000_000L, 40);
        int capacity = PhotonConfig.LIQUEFIER_TANK_CAPACITY.getAsInt();
        expect(helper, "mB when full", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), capacity);
        helper.assertTrue(liquefier.status() == MachineStatus.TANK_FULL, "status when full: " + liquefier.status());
        expect(helper, "comparator when full", liquefier.comparatorSignal(), 15);
        expect(helper, "energy while full", liquefier.menuValue(PhotonLiquefierBlockEntity.ENERGY), PhotonConfig.LIQUEFIER_ENERGY_CAPACITY.getAsInt());

        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO.above(), Direction.UP);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        for (int i = 0; i < 40; i++) {
            liquefier.serverTick(helper.getLevel());
        }
        long photons = releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS);
        int buffer = PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt();
        helper.assertTrue(photons <= buffer, "photon buffer overfilled: " + photons);
        helper.assertTrue(photons > buffer - 95, "photon buffer not filled: " + photons);
        helper.assertTrue(liquefier.status() == MachineStatus.RELEASERS_FULL, "status with a full Releaser: " + liquefier.status());
        expect(helper, "photons for the mB used", photons, 95L * (capacity - liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID)));
        clear(helper, BlockPos.ZERO.above());
        helper.succeed();
    }

    /** Releasers at the same Liquefier get equal shares; what one of them has no room for goes to the others. */
    private static void liquefierShares(GameTestHelper helper) {
        PhotonLiquefierBlockEntity liquefier = looseLiquefier(helper);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        List<Direction> sides = List.of(Direction.UP, Direction.WEST, Direction.EAST);
        List<PhotonReleaserBlockEntity> releasers = sides.stream().map(side -> releaserAt(helper, BlockPos.ZERO.relative(side), side)).toList();
        for (int i = 0; i < releasers.size(); i++) {
            restore(helper, liquefier, 1);
        }
        expectPhotons(helper, "after three single mB", releasers, 95, 95, 95);
        restore(helper, liquefier, 300);
        expectPhotons(helper, "after 300 mB more", releasers, 9_595, 9_595, 9_595);

        int room = PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt() / 95 - 101;
        pipe(releasers.getFirst().input(), ModFluids.LIQUID_PHOTON.get(), room - 10, true);
        long nearlyFull = releasers.getFirst().menuValue(PhotonReleaserBlockEntity.PHOTONS);
        restore(helper, liquefier, 300);
        expectPhotons(helper, "with room for 10 mB in the first", releasers, nearlyFull + 950, 23_370, 23_370);
        restore(helper, liquefier, 300);
        expectPhotons(helper, "with the first one full", releasers, nearlyFull + 950, 37_620, 37_620);
        expect(helper, "mB left", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 0);
        sides.forEach(side -> clear(helper, BlockPos.ZERO.relative(side)));
        helper.succeed();
    }

    /** Fills in this much and restores for one tick. */
    private static void restore(GameTestHelper helper, PhotonLiquefierBlockEntity liquefier, int millibuckets) {
        pipe(liquefier.pipesFor(null), ModFluids.LIQUID_PHOTON.get(), millibuckets, true);
        liquefier.serverTick(helper.getLevel());
    }

    private static void expectPhotons(GameTestHelper helper, String when, List<PhotonReleaserBlockEntity> releasers, long... expected) {
        for (int i = 0; i < expected.length; i++) {
            expect(helper, "photons in Releaser " + (i + 1) + " " + when, releasers.get(i).menuValue(PhotonReleaserBlockEntity.PHOTONS), expected[i]);
        }
    }

    /**
     * Beams and piped liquid only go in through the four sides and pipes take liquid from any face, each way in its own
     * mode, until the player closes the face. Cables connect everywhere, and only Liquid Photon fits.
     */
    private static void liquefierPorts(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_LIQUEFIER.get());
        PhotonLiquefierBlockEntity liquefier = helper.getBlockEntity(BlockPos.ZERO, PhotonLiquefierBlockEntity.class);
        Fluid liquid = ModFluids.LIQUID_PHOTON.get();
        expect(helper, "auto-output on a new machine", liquefier.menuValue(PhotonLiquefierBlockEntity.AUTO_OUTPUT), 0);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        for (Direction side : Direction.values()) {
            boolean horizontal = side.getAxis().isHorizontal();
            helper.assertTrue(helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(BlockPos.ZERO), side) != null,
                    "cables must connect " + side);
            expect(helper, "water piped into " + side, pipe(liquidPort(helper, side), Fluids.WATER, 500, true), 0);
            expect(helper, "mB piped into " + side, pipe(liquidPort(helper, side), liquid, 500, true), horizontal ? 500 : 0);
            expect(helper, "mB piped out of " + side + " while restoring", pipe(liquidPort(helper, side), liquid, 500, false), 0);
            expectBeam(helper, side, BeamHit.Type.BLOCK);
        }
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);
        for (Direction side : Direction.values()) {
            expect(helper, "mB piped into " + side + " while liquefying", pipe(liquidPort(helper, side), liquid, 100, true), 0);
            expect(helper, "mB piped out of " + side, pipe(liquidPort(helper, side), liquid, 100, false), 100);
            expectBeam(helper, side, side.getAxis().isHorizontal() ? BeamHit.Type.RECEIVE : BeamHit.Type.BLOCK);
        }

        Direction back = helper.getBlockState(BlockPos.ZERO).getValue(PhotonLiquefierBlock.FACING).getOpposite();
        helper.assertTrue(!liquefier.handleMenuButton(PortConfig.BUTTON_INPUT + SideConfig.Face.TOP.ordinal()), "the top must not become an input");
        expectBeam(helper, Direction.UP, BeamHit.Type.BLOCK);
        liquefier.handleMenuButton(PortConfig.BUTTON_INPUT + SideConfig.Face.BACK.ordinal());
        expectBeam(helper, back, BeamHit.Type.BLOCK);
        expectBeam(helper, back.getOpposite(), BeamHit.Type.RECEIVE);
        expect(helper, "mB from a back that only gives", pipe(liquidPort(helper, back), liquid, 100, false), 100);
        liquefier.handleMenuButton(PortConfig.BUTTON_OUTPUT + SideConfig.Face.BACK.ordinal());
        helper.assertTrue(liquidPort(helper, back) == null, "pipes must not connect to a closed back");
        expect(helper, "mB left", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 2_000 - 700);
        liquefier.handleMenuButton(PortConfig.BUTTON_CLEAR_INPUT);
        expect(helper, "inputs after closing all", liquefier.menuValue(PhotonLiquefierBlockEntity.INPUT_PORTS), 0);
        helper.assertTrue(liquefier.menuValue(PhotonLiquefierBlockEntity.OUTPUT_PORTS) != 0, "closing the inputs must leave the outputs");
        liquefier.handleMenuButton(PortConfig.BUTTON_CLEAR_OUTPUT);
        for (Direction side : Direction.values()) {
            expectBeam(helper, side, BeamHit.Type.BLOCK);
            helper.assertTrue(liquidPort(helper, side) == null, "pipes must not connect to a closed " + side);
        }
        helper.succeed();
    }

    /**
     * What a pipe set to extract does every tick, from the front of a Liquefier into a Hard Light Projector. It connects only
     * where liquid can pass, and notices when the player opens or closes the face.
     */
    private static void liquefierPipe(GameTestHelper helper) {
        BlockPos far = BlockPos.ZERO.above(2);
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_LIQUEFIER.get());
        helper.setBlock(far, ModBlocks.HARD_LIGHT_PROJECTOR.get());
        PhotonLiquefierBlockEntity liquefier = helper.getBlockEntity(BlockPos.ZERO, PhotonLiquefierBlockEntity.class);
        HardLightProjectorBlockEntity projector = helper.getBlockEntity(far, HardLightProjectorBlockEntity.class);
        Direction front = helper.getBlockState(BlockPos.ZERO).getValue(PhotonLiquefierBlock.FACING);
        Direction back = helper.getBlockState(far).getValue(HardLightProjectorBlock.FACING).getOpposite();
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> from =
                BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, helper.getLevel(), helper.absolutePos(BlockPos.ZERO), front);
        BlockCapabilityCache<ResourceHandler<FluidResource>, @Nullable Direction> to =
                BlockCapabilityCache.create(Capabilities.Fluid.BLOCK, helper.getLevel(), helper.absolutePos(far), back);
        int output = PortConfig.BUTTON_OUTPUT + SideConfig.Face.FRONT.ordinal();
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        pipe(from.getCapability(), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);

        expect(helper, "mB moved from an open front", ResourceHandlerUtil.move(from.getCapability(), to.getCapability(), resource -> true, 50, null), 50);
        liquefier.handleMenuButton(output);
        helper.assertTrue(from.getCapability() == null, "no pipe may connect to a front that only takes beams");
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        helper.assertTrue(from.getCapability() != null, "while restoring the same front takes liquid from a pipe");
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);
        liquefier.handleMenuButton(output);
        expect(helper, "mB moved once the front is open again", ResourceHandlerUtil.move(from.getCapability(), to.getCapability(), resource -> true, 50, null), 50);
        expect(helper, "mB left in the Liquefier", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), FluidType.BUCKET_VOLUME - 100);
        expect(helper, "mB in the Projector", projector.menuValue(HardLightProjectorBlockEntity.LIQUID), 100);
        clear(helper, far);
        helper.succeed();
    }

    /** What a pipe on this side of the machine in the test cell finds. */
    private static @Nullable ResourceHandler<FluidResource> liquidPort(GameTestHelper helper, Direction side) {
        return helper.getLevel().getCapability(Capabilities.Fluid.BLOCK, helper.absolutePos(BlockPos.ZERO), side);
    }

    /** Whether the Liquefier in the test cell takes a beam arriving at this side. */
    private static void expectBeam(GameTestHelper helper, Direction side, BeamHit.Type expected) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        Vec3 to = Vec3.atCenterOf(pos);
        Vec3 from = to.relative(side, 2.0);
        BeamHit hit = ModBlocks.PHOTON_LIQUEFIER.get().interact(helper.getLevel(), pos, helper.getLevel().getBlockState(pos),
                new BeamRay(from, to, to.subtract(from).normalize()));
        helper.assertTrue(hit != null && hit.type() == expected, "a beam from " + side + " should be " + expected);
    }

    /** Off by default, so the liquid stays; switched on, it goes out through the output faces, here into a Releaser. */
    private static void liquefierAutoOutput(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.PHOTON_LIQUEFIER.get());
        PhotonLiquefierBlockEntity liquefier = helper.getBlockEntity(BlockPos.ZERO, PhotonLiquefierBlockEntity.class);
        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO.above(), Direction.UP);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        pipe(liquefier.pipesFor(null), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);
        int top = PortConfig.BUTTON_OUTPUT + SideConfig.Face.TOP.ordinal();
        helper.startSequence()
                .thenIdle(15)
                .thenExecute(() -> {
                    expect(helper, "mB without auto-output", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), FluidType.BUCKET_VOLUME);
                    liquefier.handleMenuButton(top);
                    liquefier.handleMenuButton(PortConfig.BUTTON_AUTO_OUTPUT);
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    expect(helper, "mB behind a closed output", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), FluidType.BUCKET_VOLUME);
                    liquefier.handleMenuButton(top);
                })
                .thenWaitUntil(() -> expect(helper, "mB left", liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 0))
                .thenExecute(() -> {
                    expect(helper, "photons in the Releaser", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 95_000);
                    clear(helper, BlockPos.ZERO.above());
                })
                .thenSucceed();
    }

    /** A bucket empties into the machine and fills up from it, in either mode, and the player gets the right bucket back. */
    private static void liquefierBucket(GameTestHelper helper) {
        PhotonLiquefierBlockEntity liquefier = looseLiquefier(helper);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        for (int button : List.of(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY, PhotonLiquefierBlockEntity.BUTTON_RESTORE)) {
            liquefier.handleMenuButton(button);
            String mode = button == PhotonLiquefierBlockEntity.BUTTON_LIQUEFY ? "liquefying" : "restoring";
            player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.LIQUID_PHOTON_BUCKET.get()));
            helper.assertTrue(liquefier.useContainer(player, InteractionHand.MAIN_HAND), "a full bucket must empty while " + mode);
            expect(helper, "mB poured in while " + mode, liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), FluidType.BUCKET_VOLUME);
            helper.assertTrue(player.getMainHandItem().is(Items.BUCKET), "left in hand: " + player.getMainHandItem());
            helper.assertTrue(liquefier.useContainer(player, InteractionHand.MAIN_HAND), "an empty bucket must fill while " + mode);
            expect(helper, "mB left while " + mode, liquefier.menuValue(PhotonLiquefierBlockEntity.LIQUID), 0);
            helper.assertTrue(player.getMainHandItem().is(ModItems.LIQUID_PHOTON_BUCKET.get()), "then in hand: " + player.getMainHandItem());
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(Items.WATER_BUCKET));
        helper.assertTrue(!liquefier.useContainer(player, InteractionHand.MAIN_HAND), "water must not go in");
        helper.succeed();
    }

    /** Only the back takes Liquid Photon, from pipes and from a restoring Liquefier alike, and it never comes out again. */
    private static void releaserInput(GameTestHelper helper) {
        Fluid liquid = ModFluids.LIQUID_PHOTON.get();
        for (Direction facing : Direction.values()) {
            releaserAt(helper, BlockPos.ZERO, facing);
            for (Direction side : Direction.values()) {
                helper.assertTrue(liquidPort(helper, side) != null == (side == facing.getOpposite()), "input of a Releaser facing " + facing + " at " + side);
            }
        }
        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO, Direction.UP);
        ResourceHandler<FluidResource> input = liquidPort(helper, Direction.DOWN);
        expect(helper, "water piped in", pipe(input, Fluids.WATER, 500, true), 0);
        expect(helper, "mB piped in", pipe(input, liquid, 500, true), 500);
        expect(helper, "photons from 500 mB", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 47_500);
        expect(helper, "mB piped out", pipe(input, liquid, 500, false), 0);
        try (Transaction transaction = Transaction.openRoot()) {
            input.insert(FluidResource.of(liquid), 100, transaction);
        }
        expect(helper, "photons after a pipe only asked", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 47_500);
        expect(helper, "mB that still fit", pipe(input, liquid, 10_000, true), PhotonConfig.RELEASER_PHOTON_BUFFER.getAsInt() / 95 - 500);

        // beside a restoring Liquefier, but with its flank to it instead of its back
        PhotonLiquefierBlockEntity liquefier = looseLiquefier(helper);
        liquefy(helper, liquefier, 1_000L, 20);
        liquefier.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        PhotonReleaserBlockEntity turned = releaserAt(helper, BlockPos.ZERO.east(), Direction.NORTH);
        liquefier.serverTick(helper.getLevel());
        helper.assertTrue(liquefier.status() == MachineStatus.NO_RELEASER, "status beside a turned Releaser: " + liquefier.status());
        expect(helper, "photons in a turned Releaser", turned.menuValue(PhotonReleaserBlockEntity.PHOTONS), 0);
        clear(helper, BlockPos.ZERO.east());
        helper.succeed();
    }

    /**
     * A bucket of Liquid Photon through a Releaser into a second Liquefier. As long as nothing takes the beam the photons
     * stay in the Releaser, also when the Liquefier behind it goes back to liquefying; then they all arrive, less 5 % for
     * each of the two conversions.
     */
    private static void releaserBeam(GameTestHelper helper) {
        BlockPos west = BlockPos.ZERO.west();
        BlockPos east = BlockPos.ZERO.east();
        helper.setBlock(west, ModBlocks.PHOTON_LIQUEFIER.get());
        PhotonLiquefierBlockEntity from = helper.getBlockEntity(west, PhotonLiquefierBlockEntity.class);
        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO, Direction.EAST);
        from.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_RESTORE);
        pipe(from.pipesFor(null), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.NO_RECEIVER, "status without a receiver: " + releaser.status());
                    expect(helper, "mB left behind", from.menuValue(PhotonLiquefierBlockEntity.LIQUID), 0);
                    expect(helper, "photons without a receiver", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 95_000);
                    from.handleMenuButton(PhotonLiquefierBlockEntity.BUTTON_LIQUEFY);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    expect(helper, "photons after switching back", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 95_000);
                    helper.setBlock(east, ModBlocks.PHOTON_LIQUEFIER.get());
                    charge(helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class).energy());
                })
                .thenWaitUntil(() -> {
                    // more than one filling of its energy buffer
                    charge(helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class).energy());
                    expect(helper, "photons left", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 0);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.NO_PHOTONS, "status once empty: " + releaser.status());
                    expect(helper, "mB arrived", helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class).menuValue(PhotonLiquefierBlockEntity.LIQUID), 902);
                    clear(helper, west);
                    clear(helper, east);
                })
                .thenSucceed();
    }

    /** Redstone switches the beam, whichever way round it is set; the photons stay and more can come in while it is off. */
    private static void releaserRedstone(GameTestHelper helper) {
        BlockPos east = BlockPos.ZERO.east();
        BlockPos signal = BlockPos.ZERO.above();
        PhotonReleaserBlockEntity releaser = releaserAt(helper, BlockPos.ZERO, Direction.EAST);
        releaser.limitOutput(100L);
        pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), 500, true);
        helper.setBlock(east, ModBlocks.PHOTON_LIQUEFIER.get());
        charge(helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class).energy());
        int[] kept = new int[1];
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.RELEASING, "status without redstone control: " + releaser.status());
                    // run with a signal, which there is none
                    releaser.handleMenuButton(PhotonReleaserBlockEntity.BUTTON_REDSTONE);
                    kept[0] = releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    expectOff(helper, releaser, "waiting for a signal", kept[0]);
                    expect(helper, "mB piped in while it is off", pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), 100, true), 100);
                    // it takes no beam without FE
                    charge(helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class).energy());
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.RELEASING, "status with a signal: " + releaser.status());
                    // run without a signal, which there is
                    releaser.handleMenuButton(PhotonReleaserBlockEntity.BUTTON_REDSTONE);
                    kept[0] = releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    expectOff(helper, releaser, "stopped by a signal", kept[0]);
                    clear(helper, signal);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.RELEASING, "status once the signal is gone: " + releaser.status());
                    clear(helper, east);
                })
                .thenSucceed();
    }

    private static void expectOff(GameTestHelper helper, PhotonReleaserBlockEntity releaser, String what, int photons) {
        helper.assertTrue(releaser.status() == MachineStatus.REDSTONE_DISABLED, "status " + what + ": " + releaser.status());
        expect(helper, "output " + what, releaser.emittedFlux(), 0);
        expect(helper, "photons " + what, releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), photons);
    }

    /** Only a beam that is inside the opening at both ends of the frame gets through; any other stops in this block. */
    private static void shutterOpening(GameTestHelper helper) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        BlockState open = ModBlocks.OPTICAL_SHUTTER.get().defaultBlockState().setValue(MachineBlock.ACTIVE, true);
        helper.setBlock(BlockPos.ZERO, open);
        OpticalShutterBlockEntity shutter = helper.getBlockEntity(BlockPos.ZERO, OpticalShutterBlockEntity.class);
        for (double[] angles : new double[][] {{0.0, 0.0}, {90.0, 0.0}, {0.0, 90.0}, {33.0, -52.0}, {-140.0, 71.0}}) {
            shutter.setAngles(new Angles(angles[0], angles[1]));
            Vec3 axis = BeamMath.direction(angles[0], angles[1]);
            Vec3 across = BeamMath.direction(angles[0], angles[1] + 90.0);
            String at = " at yaw " + angles[0] + ", pitch " + angles[1];
            for (Vec3 along : new Vec3[] {axis, axis.reverse()}) {
                expectThrough(helper, open, along, Vec3.ZERO, true, "a straight beam" + at);
                expectThrough(helper, open, along, across.scale(0.2), true, "a beam beside the middle" + at);
                expectThrough(helper, open, along, across.scale(0.3), false, "a beam beside the opening" + at);
                expectThrough(helper, open, tilted(along, across, 60.0), Vec3.ZERO, true, "a beam tilted by 60" + at);
                expectThrough(helper, open, tilted(along, across, 75.0), Vec3.ZERO, false, "a beam tilted by 75" + at);
            }
            expectThrough(helper, open, across, Vec3.ZERO, false, "a beam across the axis" + at);
            expectThrough(helper, open.setValue(MachineBlock.ACTIVE, false), axis, Vec3.ZERO, false, "a straight beam while closed" + at);
        }
        BeamRay straight = new BeamRay(Vec3.atCenterOf(pos).add(0.0, 0.0, 3.0), Vec3.atCenterOf(pos).add(0.0, 0.0, -3.0), new Vec3(0.0, 0.0, -1.0));
        shutter.setAngles(new Angles(0.0, 0.0));
        near(helper, "a closed shutter stops the beam at its iris", shutter.stopPoint(straight).distanceTo(Vec3.atCenterOf(pos)), 0.0);
        helper.succeed();
    }

    private static Vec3 tilted(Vec3 along, Vec3 across, double degrees) {
        return along.scale(Math.cos(Math.toRadians(degrees))).add(across.scale(Math.sin(Math.toRadians(degrees))));
    }

    /** Sends a beam past the middle of the test block, {@code offset} away from it. */
    private static void expectThrough(GameTestHelper helper, BlockState shutter, Vec3 dir, Vec3 offset, boolean through, String what) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        Vec3 middle = Vec3.atCenterOf(pos).add(offset);
        BeamRay ray = new BeamRay(middle.subtract(dir.scale(3.0)), middle.add(dir.scale(3.0)), dir);
        BeamHit hit = ModBlocks.OPTICAL_SHUTTER.get().interact(helper.getLevel(), pos, shutter, ray);
        helper.assertTrue(through ? hit == null : hit != null && hit.type() == BeamHit.Type.BLOCK, what + (through ? " must pass" : " must stop"));
    }

    /** Placed in a beam it turns square to it, and the button does so again; without a beam it faces where the player looks. */
    private static void shutterAlignment(GameTestHelper helper) {
        BlockPos west = BlockPos.ZERO.west();
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setYRot(Direction.NORTH.toYRot());
        PhotonReleaserBlockEntity releaser = releaserAt(helper, west, Direction.EAST);
        pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    OpticalShutterBlockEntity shutter = placeShutter(helper, player);
                    expectAxis(helper, shutter, Direction.Axis.X, "placed in a beam to the east, looking north");
                    shutter.handleMenuButton(Gimbal.STEPS.length - 1);
                    shutter.handleMenuButton(2 * Gimbal.STEPS.length - 1);
                    near(helper, "pitch after the +15 button", shutter.gimbal().pitch(), 15.0);
                    helper.assertTrue(shutter.handleMenuButton(OpticalShutterBlockEntity.BUTTON_ALIGN), "the button must find the beam");
                    expectAxis(helper, shutter, Direction.Axis.X, "after the align button");
                    clear(helper, west);
                    clear(helper, BlockPos.ZERO);
                })
                .thenIdle(2)
                .thenExecute(() -> {
                    player.setYRot(Direction.EAST.toYRot());
                    OpticalShutterBlockEntity shutter = placeShutter(helper, player);
                    expectAxis(helper, shutter, Direction.Axis.X, "placed without a beam, looking east");
                    helper.assertTrue(!shutter.handleMenuButton(OpticalShutterBlockEntity.BUTTON_ALIGN), "there is no beam to align to");
                    expectAxis(helper, shutter, Direction.Axis.X, "after the button without a beam");
                })
                .thenSucceed();
    }

    /** Puts a new Shutter into the test block as if {@code player} had placed it. */
    private static OpticalShutterBlockEntity placeShutter(GameTestHelper helper, Player player) {
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        helper.setBlock(BlockPos.ZERO, ModBlocks.OPTICAL_SHUTTER.get());
        ModBlocks.OPTICAL_SHUTTER.get().setPlacedBy(helper.getLevel(), pos, helper.getLevel().getBlockState(pos), player,
                new ItemStack(ModItems.OPTICAL_SHUTTER.get()));
        return helper.getBlockEntity(BlockPos.ZERO, OpticalShutterBlockEntity.class);
    }

    private static void expectAxis(GameTestHelper helper, OpticalShutterBlockEntity shutter, Direction.Axis axis, String when) {
        Vec3 dir = BeamMath.direction(shutter.gimbal().yaw(), shutter.gimbal().pitch());
        near(helper, "frame along " + axis + " " + when, Math.abs(dir.get(axis)), 1.0);
    }

    /** A beam reaches the machine behind the Shutter only while there is a redstone signal, and loses nothing on the way. */
    private static void shutterRedstone(GameTestHelper helper) {
        BlockPos west = BlockPos.ZERO.west();
        BlockPos east = BlockPos.ZERO.east();
        BlockPos above = BlockPos.ZERO.above();
        PhotonReleaserBlockEntity releaser = releaserAt(helper, west, Direction.EAST);
        pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        helper.setBlock(BlockPos.ZERO, ModBlocks.OPTICAL_SHUTTER.get());
        OpticalShutterBlockEntity shutter = helper.getBlockEntity(BlockPos.ZERO, OpticalShutterBlockEntity.class);
        shutter.setAngles(new Angles(90.0, 0.0));
        helper.setBlock(east, ModBlocks.PHOTON_LIQUEFIER.get());
        PhotonLiquefierBlockEntity receiver = helper.getBlockEntity(east, PhotonLiquefierBlockEntity.class);
        charge(receiver.energy());
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    expect(helper, "photons kept behind a closed Shutter", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), 95_000);
                    helper.assertTrue(shutter.status() == MachineStatus.SHUTTER_CLOSED, "status without a signal: " + shutter.status());
                    expect(helper, "beams seen while closed", shutter.menuValue(OpticalShutterBlockEntity.BEAMS), 1);
                    helper.setBlock(above, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.RELEASING, "Releaser behind an open Shutter: " + releaser.status());
                    helper.assertTrue(shutter.status() == MachineStatus.BEAM_PASSING, "status with a signal: " + shutter.status());
                    expect(helper, "photons arriving", receiver.menuValue(PhotonLiquefierBlockEntity.INPUT), releaser.emittedFlux());
                    clear(helper, above);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(releaser.status() == MachineStatus.NO_RECEIVER, "Releaser once the signal is gone: " + releaser.status());
                    clear(helper, west);
                    clear(helper, east);
                })
                .thenSucceed();
    }

    /**
     * The road comes from the projector on, and goes from its end on when the projector stops or is gone. It leaves alone
     * what is already there and whoever stands in the way, and fills in once they are gone.
     */
    private static void hardLightRoad(GameTestHelper helper) {
        BlockPos glass = PROJECTOR.east(2).north();
        BlockPos taken = PROJECTOR.east(ROAD_LENGTH).south();
        HardLightProjectorBlockEntity projector = suppliedProjector(helper);
        helper.setBlock(glass, Blocks.GLASS);
        Chicken chicken = helper.spawnWithNoFreeWill(EntityType.CHICKEN, Vec3.atBottomCenterOf(taken));
        chicken.setNoGravity(true);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.PROJECTING, "status with everything it needs: " + projector.status());
                    expectRow(helper, 1, true, "soon after it started");
                    expectRow(helper, ROAD_LENGTH, false, "soon after it started");
                })
                .thenIdle(ROAD_TICKS - 10)
                .thenExecute(() -> {
                    expectRoad(helper, true, "once it is laid", glass, taken);
                    near(helper, "light at the end of a finished road", roadLight(helper, ROAD_LENGTH), 1.0);
                    helper.assertTrue(helper.getBlockState(taken).isAir(), "it must not go into a chicken");
                    BlockPos middle = helper.absolutePos(PROJECTOR.east(2));
                    VoxelShape brick = helper.getLevel().getBlockState(middle).getCollisionShape(helper.getLevel(), middle);
                    near(helper, "height of the road", brick.max(Direction.Axis.Y), 7.0 / 16.0);
                    near(helper, "underside of the road", brick.min(Direction.Axis.Y), 0.0);
                    chicken.discard();
                })
                .thenIdle(12)
                .thenExecute(() -> {
                    expectRoad(helper, true, "without the chicken", glass);
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.REDSTONE_DISABLED, "status switched off: " + projector.status());
                    float end = roadLight(helper, ROAD_LENGTH);
                    helper.assertTrue(end > 0.0F && end < 1.0F, "the end must be fading right after it stopped, light " + end);
                    near(helper, "light at the start of a road that goes", roadLight(helper, 1), 1.0);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    expectRow(helper, ROAD_LENGTH, false, "soon after it stopped");
                    expectRow(helper, 1, true, "soon after it stopped");
                })
                .thenIdle(ROAD_TICKS - 15)
                .thenExecute(() -> {
                    expectRoad(helper, false, "switched off", glass);
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    expectRoad(helper, true, "switched on again", glass);
                    clear(helper, PROJECTOR);
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    expectRow(helper, ROAD_LENGTH, false, "soon after its projector went");
                    expectRow(helper, 1, true, "soon after its projector went");
                })
                .thenIdle(ROAD_TICKS - 15)
                .thenExecute(() -> {
                    expectRoad(helper, false, "without its projector", glass);
                    helper.assertTrue(helper.getBlockState(glass).is(Blocks.GLASS), "it must not replace a block");
                    clear(helper, PROJECTOR.east(ROAD_LENGTH + 1));
                    clear(helper, glass);
                })
                .thenSucceed();
    }

    /** A Photon Detector shows where the road would go before the projector has anything to run on, and where it goes. */
    private static void hardLightPreview(GameTestHelper helper) {
        HardLightProjectorBlockEntity projector = projectorAbove(helper);
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    BeamSnapshotPayload.Beam way = roadShown(helper);
                    helper.assertTrue(!way.active(), "the way of a road that is not there must be dim");
                    Vec3 lens = helper.absoluteVec(Vec3.atCenterOf(PROJECTOR)).add(0.5, 0.0, 0.0);
                    near(helper, "where the way starts", way.points().getFirst().distanceTo(lens), 0.0);
                    near(helper, "how far it goes", way.points().getLast().distanceTo(lens), ROAD_LENGTH);
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.REDSTONE_DISABLED, "status waiting for a signal: " + projector.status());
                    helper.assertTrue(!roadShown(helper).active(), "the way of a road that is switched off must be dim");
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                    pipe(projector.liquidFor(null), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
                    charge(projector.energyFor(null));
                })
                // right in the tick in which the block starts to look switched on
                .thenWaitUntil(() -> helper.assertTrue(helper.getBlockState(PROJECTOR).getValue(MachineBlock.ACTIVE), "the projector must run"))
                .thenExecute(() -> {
                    helper.assertTrue(roadShown(helper).active(), "the way of a road must light up with it");
                    clear(helper, PROJECTOR);
                    helper.assertTrue(HardLightProjectorBlockEntity.in(helper.getLevel()).stream().noneMatch(p -> p == projector),
                            "a projector that is gone must not show any more");
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> clear(helper, PROJECTOR.east(ROAD_LENGTH + 1)))
                .thenSucceed();
    }

    /** What a Photon Detector shows of the only projector near {@link #PROJECTOR}. */
    private static BeamSnapshotPayload.Beam roadShown(GameTestHelper helper) {
        List<BeamSnapshotPayload.Beam> roads = BeamSync.near(helper.getLevel(), helper.absoluteVec(Vec3.atCenterOf(PROJECTOR)), 1.0).stream()
                .filter(beam -> beam.kind() == BeamSnapshotPayload.Kind.ROAD).toList();
        expect(helper, "roads shown", roads.size(), 1);
        return roads.getFirst();
    }

    /** All three redstone modes. Switched on again half gone, the road comes back. */
    private static void hardLightRedstone(GameTestHelper helper) {
        HardLightProjectorBlockEntity projector = suppliedProjector(helper);
        helper.startSequence()
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    expectRoad(helper, true, "ignoring redstone");
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.REDSTONE_DISABLED, "status waiting for a signal: " + projector.status());
                    expectRoad(helper, false, "waiting for a signal");
                    helper.setBlock(PROJECTOR.above(), Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    expectRoad(helper, true, "given a signal");
                    projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_REDSTONE);
                })
                .thenIdle(15)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.REDSTONE_DISABLED, "status switched off by a signal: " + projector.status());
                    expectRow(helper, ROAD_LENGTH, false, "switched off by a signal");
                    expectRow(helper, 1, true, "switched off by a signal");
                    clear(helper, PROJECTOR.above());
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    expectRoad(helper, true, "once that signal is gone");
                    clear(helper, PROJECTOR);
                    clear(helper, PROJECTOR.east(ROAD_LENGTH + 1));
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> expectRoad(helper, false, "without its projector"))
                .thenSucceed();
    }

    /**
     * A road costs 80 FE per tick and 1 mB per second and block, however wide it is. It takes both, and uses neither while
     * the other is missing.
     */
    private static void hardLightUpkeep(GameTestHelper helper) {
        HardLightProjectorBlockEntity projector = projectorAbove(helper);
        int[] liquid = {0};
        int[] energy = {0};
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.NO_ENERGY, "status with nothing: " + projector.status());
                    charge(projector.energyFor(null));
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.NO_LIQUID, "status with FE alone: " + projector.status());
                    expectRoad(helper, false, "with FE alone");
                    expect(helper, "FE left without Liquid Photon", projector.menuValue(HardLightProjectorBlockEntity.ENERGY), 10_000);
                    pipe(projector.liquidFor(null), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(projector.status() == MachineStatus.PROJECTING, "status with both: " + projector.status());
                    expect(helper, "length of the road x10", projector.menuValue(HardLightProjectorBlockEntity.ROAD_X10), ROAD_LENGTH * 10);
                    liquid[0] = projector.menuValue(HardLightProjectorBlockEntity.LIQUID);
                    energy[0] = projector.menuValue(HardLightProjectorBlockEntity.ENERGY);
                })
                .thenIdle(40)
                .thenExecute(() -> {
                    int millibuckets = liquid[0] - projector.menuValue(HardLightProjectorBlockEntity.LIQUID);
                    int used = energy[0] - projector.menuValue(HardLightProjectorBlockEntity.ENERGY);
                    helper.assertTrue(Math.abs(millibuckets - ROAD_LENGTH * 2) <= 1, "mB used in 2 seconds: " + millibuckets);
                    helper.assertTrue(Math.abs(used - 40 * 80) <= 80, "FE used in 2 seconds: " + used);
                    expectRoad(helper, true, "with both");
                })
                .thenWaitUntil(() -> helper.assertTrue(projector.status() == MachineStatus.NO_ENERGY, "waiting for the FE to run out"))
                .thenExecute(() -> liquid[0] = projector.menuValue(HardLightProjectorBlockEntity.LIQUID))
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> {
                    expectRoad(helper, false, "once the FE has run out");
                    expect(helper, "mB left without FE", projector.menuValue(HardLightProjectorBlockEntity.LIQUID), liquid[0]);
                    clear(helper, PROJECTOR);
                    clear(helper, PROJECTOR.east(ROAD_LENGTH + 1));
                })
                .thenSucceed();
    }

    /**
     * Liquid Photon and FE go in through every face but the front, each on its own until the player closes the face for it.
     * Pipes take nothing out.
     */
    private static void hardLightPorts(GameTestHelper helper) {
        helper.setBlock(BlockPos.ZERO, ModBlocks.HARD_LIGHT_PROJECTOR.get());
        HardLightProjectorBlockEntity projector = helper.getBlockEntity(BlockPos.ZERO, HardLightProjectorBlockEntity.class);
        Direction front = helper.getBlockState(BlockPos.ZERO).getValue(HardLightProjectorBlock.FACING);
        Fluid liquid = ModFluids.LIQUID_PHOTON.get();
        for (Direction side : Direction.values()) {
            expectInputs(helper, side, side != front, side != front, "on a new projector");
            if (side != front) {
                expect(helper, "water piped into " + side, pipe(liquidPort(helper, side), Fluids.WATER, 500, true), 0);
                expect(helper, "mB piped into " + side, pipe(liquidPort(helper, side), liquid, 500, true), 500);
                expect(helper, "mB piped out of " + side, pipe(liquidPort(helper, side), liquid, 500, false), 0);
            }
        }
        for (int first : new int[] {HardLightProjectorBlockEntity.BUTTON_LIQUID, HardLightProjectorBlockEntity.BUTTON_ENERGY}) {
            helper.assertTrue(!projector.handleMenuButton(first + SideConfig.Face.FRONT.ordinal()), "the front must not become an input");
        }
        projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_LIQUID + SideConfig.Face.BACK.ordinal());
        expectInputs(helper, front.getOpposite(), false, true, "with the back closed to liquid");
        projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_ENERGY + SideConfig.Face.TOP.ordinal());
        expectInputs(helper, Direction.UP, true, false, "with the top closed to FE");
        projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_LIQUID + FaceMask.CLEAR);
        for (Direction side : Direction.values()) {
            expectInputs(helper, side, false, side != front && side != Direction.UP, "with every face closed to liquid");
        }
        projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_ENERGY + FaceMask.CLEAR);
        projector.handleMenuButton(HardLightProjectorBlockEntity.BUTTON_LIQUID + SideConfig.Face.BACK.ordinal());
        for (Direction side : Direction.values()) {
            expectInputs(helper, side, side == front.getOpposite(), false, "with only the back open to liquid");
        }
        helper.succeed();
    }

    /** Whether pipes and cables connect to this side of the machine in the test cell. */
    private static void expectInputs(GameTestHelper helper, Direction side, boolean liquid, boolean energy, String when) {
        helper.assertTrue(liquidPort(helper, side) != null == liquid, "pipes at " + side + " " + when);
        helper.assertTrue(helper.getLevel().getCapability(Capabilities.Energy.BLOCK, helper.absolutePos(BlockPos.ZERO), side) != null == energy,
                "cables at " + side + " " + when);
    }

    /** Whichever way the beam goes the road is 3 blocks wide without a hole, and so is the platform around a mirror. */
    private static void hardLightWidth(GameTestHelper helper) {
        Vec3 from = new Vec3(0.5, 64.5, 0.5);
        for (int yaw = 0; yaw < 360; yaw += 15) {
            Vec3 dir = BeamMath.direction(yaw, 0.0);
            Vec3 side = new Vec3(-dir.z, 0.0, dir.x);
            Map<BlockPos, Integer> road = treads(List.of(), from, from.add(dir.scale(10.0)));
            for (double along = 0.05; along < 10.0; along += 0.1) {
                for (double beside = -1.45; beside < 1.5; beside += 0.1) {
                    Vec3 spot = from.add(dir.scale(along)).add(side.scale(beside));
                    helper.assertTrue(road.containsKey(BlockPos.containing(spot.x * HardLightCell.SIDE, 0.0, spot.z * HardLightCell.SIDE)),
                            "hole in the road at yaw " + yaw + ", " + along + " along and " + beside + " beside the beam");
                }
            }
        }
        BlockPos mirror = new BlockPos(10, 64, 0);
        Vec3 turn = Vec3.atCenterOf(mirror);
        for (int yaw = 0; yaw < 360; yaw += 15) {
            Map<BlockPos, Integer> road = treads(List.of(mirror), from, turn, turn.add(BeamMath.direction(yaw, 45.0).scale(10.0)));
            for (int x = -HardLightCell.SIDE; x < 2 * HardLightCell.SIDE; x++) {
                for (int z = -HardLightCell.SIDE; z < 2 * HardLightCell.SIDE; z++) {
                    BlockPos column = new BlockPos(mirror.getX() * HardLightCell.SIDE + x, 0, mirror.getZ() * HardLightCell.SIDE + z);
                    helper.assertTrue(road.containsKey(column), "hole in the platform around a mirror, beam leaving at yaw " + yaw);
                }
            }
        }
        helper.succeed();
    }

    /**
     * Up to 60 degrees no brick is more than the 0.6 blocks above the next that a player walks up without jumping, and up to 45
     * every step is a straight row across the road, whatever the angle of the beam to the grid.
     */
    private static void hardLightSlope(GameTestHelper helper) {
        Vec3 from = new Vec3(0.5, 64.5, 0.5);
        for (double pitch : new double[] {-60.0, -45.0, -30.0, 30.0, 45.0, 60.0}) {
            for (int yaw = 0; yaw < 360; yaw += 15) {
                Vec3 dir = BeamMath.direction(yaw, pitch);
                Map<BlockPos, Integer> road = treads(List.of(), from, from.add(dir.scale(10.0)));
                String at = " at yaw " + yaw + ", pitch " + pitch;
                road.forEach((column, top) -> {
                    for (BlockPos next : List.of(column.east(), column.south())) {
                        double step = Math.abs(road.getOrDefault(next, top) - top) / 16.0;
                        helper.assertTrue(step <= 0.6, "step of " + step + at);
                    }
                });
                if (Math.abs(pitch) <= 45.0 && yaw % 90 != 45) {
                    Map<Integer, Integer> rows = new HashMap<>();
                    road.forEach((column, top) -> {
                        int row = Math.abs(dir.x) > Math.abs(dir.z) ? column.getX() : column.getZ();
                        helper.assertTrue(rows.computeIfAbsent(row, first -> top).equals(top), "a crooked step" + at);
                    });
                }
                double height = (Collections.max(road.values()) - Collections.min(road.values())) / 16.0;
                helper.assertTrue(Math.abs(height - 10.0 * Math.abs(dir.y)) < 1.0, "the road rises by " + height + at);
            }
        }
        helper.succeed();
    }

    /**
     * Treads of a row are drawn together, but whichever way the beam goes every side to be seen is drawn once, and the wave of
     * light gets no further than a tread from one end of what is drawn as one to the other.
     */
    private static void hardLightFaces(GameTestHelper helper) {
        Vec3 from = new Vec3(0.5, 64.5, 0.5);
        BlockPos mirror = new BlockPos(10, 64, 0);
        Vec3 turn = Vec3.atCenterOf(mirror);
        for (double pitch : new double[] {-70.0, -30.0, 0.0, 45.0}) {
            for (int yaw = 0; yaw < 360; yaw += 10) {
                Vec3 end = turn.add(BeamMath.direction(yaw, pitch).scale(10.0));
                Map<BlockPos, HardLightRoad.Part> road = road(List.of(mirror), from, turn, end).parts();
                String at = " at yaw " + yaw + ", pitch " + pitch;
                road.forEach((pos, part) -> drawnOnce(helper, part.cell(), cellsAround(road, pos), pos, at));
            }
        }
        // along the grid a row across a block is one
        road(List.of(), from, turn).parts().forEach((pos, part) -> {
            List<HardLightQuad> quads = HardLightQuad.of(part.cell(), new HardLightCell[4], pos);
            expect(helper, "tops drawn in a block", quads.stream().filter(quad -> quad.side() == Direction.UP).count(), HardLightCell.SIDE);
        });
        helper.succeed();
    }

    private static HardLightCell[] cellsAround(Map<BlockPos, HardLightRoad.Part> road, BlockPos pos) {
        HardLightCell[] around = new HardLightCell[4];
        for (Direction side : Direction.Plane.HORIZONTAL) {
            HardLightRoad.Part next = road.get(pos.relative(side));
            around[side.get2DDataValue()] = next == null ? null : next.cell();
        }
        return around;
    }

    /** Compares how often each side of each tread is drawn with what the heights say. */
    private static void drawnOnce(GameTestHelper helper, HardLightCell cell, HardLightCell[] around, BlockPos pos, String at) {
        int[][] drawn = new int[Direction.values().length][HardLightCell.SIDE * HardLightCell.SIDE];
        for (HardLightQuad quad : HardLightQuad.of(cell, around, pos)) {
            helper.assertTrue(isSmooth(quad), "the wave jumps in " + pos + at);
            helper.assertTrue(cover(cell, quad, drawn[quad.side().ordinal()]), "treads of different heights drawn as one in " + pos + at);
        }
        int[][] seen = new int[drawn.length][HardLightCell.SIDE * HardLightCell.SIDE];
        for (Direction side : Direction.values()) {
            for (int tread = 0; tread < seen[side.ordinal()].length; tread++) {
                boolean outside = isOutside(cell, around, side, tread % HardLightCell.SIDE, tread / HardLightCell.SIDE);
                seen[side.ordinal()][tread] = outside ? 1 : 0;
            }
        }
        helper.assertTrue(Arrays.deepEquals(drawn, seen), "a side is missing, hidden or drawn twice in " + pos + at);
    }

    private static boolean isOutside(HardLightCell cell, HardLightCell[] around, Direction side, int x, int z) {
        int height = cell.height(x, z);
        if (height == 0 || side.getAxis().isVertical()) {
            return height > 0;
        }
        int nextX = x + side.getStepX();
        int nextZ = z + side.getStepZ();
        int insideX = Math.floorMod(nextX, HardLightCell.SIDE);
        int insideZ = Math.floorMod(nextZ, HardLightCell.SIDE);
        HardLightCell there = insideX == nextX && insideZ == nextZ ? cell : around[side.get2DDataValue()];
        return there == null || there.height(insideX, insideZ) != height;
    }

    /** Whether the wave gets no further than a tread along every edge that is longer than one. */
    private static boolean isSmooth(HardLightQuad quad) {
        float[] corners = quad.corners();
        for (int corner = 0; corner < corners.length; corner += HardLightQuad.STRIDE) {
            int next = (corner + HardLightQuad.STRIDE) % corners.length;
            double wide = Math.hypot(corners[next] - corners[corner], corners[next + 2] - corners[corner + 2]);
            if (wide > 0.3 && Math.abs(corners[next + 5] - corners[corner + 5]) > 0.251) {
                return false;
            }
        }
        return true;
    }

    /** Adds one for every tread of the cell that the quad covers; false if one of them has another height than the quad. */
    private static boolean cover(HardLightCell cell, HardLightQuad quad, int[] times) {
        float[] low = Arrays.copyOf(quad.corners(), 3);
        float[] high = Arrays.copyOf(quad.corners(), 3);
        for (int at = 0; at < quad.corners().length; at++) {
            int axis = at % HardLightQuad.STRIDE;
            if (axis < 3) {
                low[axis] = Math.min(low[axis], quad.corners()[at]);
                high[axis] = Math.max(high[axis], quad.corners()[at]);
            }
        }
        // seen from the side its treads lie behind it
        Direction side = quad.side();
        int firstX = Math.round(low[0] * HardLightCell.SIDE) - (side == Direction.EAST ? 1 : 0);
        int firstZ = Math.round(low[2] * HardLightCell.SIDE) - (side == Direction.SOUTH ? 1 : 0);
        int endX = Math.round(high[0] * HardLightCell.SIDE) + (side == Direction.WEST ? 1 : 0);
        int endZ = Math.round(high[2] * HardLightCell.SIDE) + (side == Direction.NORTH ? 1 : 0);
        int height = Math.round(high[1] * 16.0F) + (side == Direction.DOWN ? 8 : 0);
        boolean level = true;
        for (int x = firstX; x < endX; x++) {
            for (int z = firstZ; z < endZ; z++) {
                times[z * HardLightCell.SIDE + x]++;
                level &= cell.height(x, z) == height;
            }
        }
        return level;
    }

    // ---- helpers ---------------------------------------------------------------------------------------------------

    /**
     * A rider turns into light where they stand, glides onto the beam, speeds up, follows it round the mirrors at top speed,
     * glides off it, turns back, and then stays there. On the beam the light is where their eyes are.
     */
    private static void riderPath(GameTestHelper helper) {
        // 4 ticks to 25 blocks per tick: 50 blocks to speed up, 100 more at top speed, 10 ticks before and after the beam
        RidePath ride = new RidePath(Vec3.ZERO, List.of(new Vec3(0, 10, 0), new Vec3(100, 10, 0), new Vec3(100, 10, 50)), new Vec3(100, 0, 50),
                2.0, 1.5, 10, 4, 25.0);
        near(helper, "ticks to the end of the beam", ride.offBeam(), 18.0);
        expect(helper, "ticks of a ride over 150 blocks", ride.ticks(), 28);
        nearPoint(helper, "feet at the start", ride.feet(0), Vec3.ZERO);
        nearPoint(helper, "light at the start", ride.light(0), new Vec3(0, 1, 0));
        near(helper, "body at the start", ride.body(0), 1.0);
        near(helper, "body when the light sets off", ride.body(5), 0.0);
        nearPoint(helper, "feet when the light sets off", ride.feet(5), Vec3.ZERO);
        nearPoint(helper, "light half way onto the beam", ride.light(7.5), new Vec3(0, 5.5, 0));
        nearPoint(helper, "light on the beam", ride.light(10), new Vec3(0, 10, 0));
        nearPoint(helper, "feet on the beam", ride.feet(10), new Vec3(0, 8.5, 0));
        nearPoint(helper, "speeding up", ride.light(12), new Vec3(12.5, 10, 0));
        nearPoint(helper, "at top speed", ride.light(14), new Vec3(50, 10, 0));
        nearPoint(helper, "a tick later", ride.light(15), new Vec3(75, 10, 0));
        nearPoint(helper, "behind the mirror", ride.light(17), new Vec3(100, 10, 25));
        nearPoint(helper, "end of the beam", ride.light(18), new Vec3(100, 10, 50));
        near(helper, "body at the end of the beam", ride.body(18), 0.0);
        nearPoint(helper, "light back at the platform", ride.light(23), new Vec3(100, 1, 50));
        near(helper, "body before it comes back", ride.body(23), 0.0);
        near(helper, "body after landing", ride.body(28), 1.0);
        nearPoint(helper, "landed", ride.feet(28), new Vec3(100, 0, 50));
        nearPoint(helper, "long after", ride.feet(99), new Vec3(100, 0, 50));
        // too short to reach top speed: 32 blocks at 0.01 blocks per tick more in every tick
        RidePath hop = new RidePath(Vec3.ZERO, List.of(Vec3.ZERO, new Vec3(32, 0, 0)), new Vec3(32, 0, 0), 2.0, 1.5, 10, 100, 1.0);
        near(helper, "ticks to the end of a short beam", hop.offBeam(), 90.0);
        nearPoint(helper, "half the time, a quarter of the way", hop.light(50), new Vec3(8, 0, 0));
        nearPoint(helper, "end of a short beam", hop.light(90), new Vec3(32, 0, 0));
        helper.assertTrue(RidePath.CODEC.parse(NbtOps.INSTANCE, RidePath.CODEC.encodeStart(NbtOps.INSTANCE, ride).getOrThrow()).getOrThrow().equals(ride),
                "a ride must survive being saved");

        // riders get on the first leg and off the last one where these are closest to the middle of the platform
        BeamPath beam = new BeamPath(List.of(Vec3.ZERO, new Vec3(10, 0, 0), new Vec3(10, 0, 10)), BeamEnd.RECEIVED, null,
                new Vec3(0, 0, 1), List.of(new BlockPos(10, 0, 0)));
        RiderRoute route = RiderRoute.along(BlockPos.ZERO, new BlockPos(8, 0, 7), beam.legs());
        List<Vec3> way = route.ride(new Vec3(2, -1, 1), new Vec3(9, -1, 8), 2.0, 1.5).beam();
        expect(helper, "points of a ride over one mirror", way.size(), 3);
        nearPoint(helper, "getting on", way.get(0), new Vec3(0.5, 0, 0));
        nearPoint(helper, "at the mirror", way.get(1), new Vec3(10, 0, 0));
        nearPoint(helper, "getting off", way.get(2), new Vec3(10, 0, 7.5));
        near(helper, "blocks over one mirror", route.length(), 17.0);
        // a Condenser takes one beam at its edge and sends the next one from its other side
        List<BeamRay> legs = List.of(new BeamRay(Vec3.ZERO, new Vec3(10, 0, 0), new Vec3(1, 0, 0)),
                new BeamRay(new Vec3(11, 0, 0), new Vec3(20, 0, 0), new Vec3(1, 0, 0)));
        near(helper, "blocks through a condenser", RiderRoute.along(BlockPos.ZERO, new BlockPos(20, 0, 0), legs).length(), 19.5);
        helper.succeed();
    }

    /** One item, nine cells: breaking an outer one takes the whole platform down and drops one platform. */
    private static void riderStructure(GameTestHelper helper) {
        helper.setBlock(RIDER_START, ModBlocks.PHOTON_RIDER.get());
        BlockPos center = helper.absolutePos(RIDER_START);
        int cells = 0;
        for (BlockPos cell : RiderStructure.cells(center)) {
            helper.assertTrue(center.equals(RiderStructure.platformAt(helper.getLevel(), cell)), "no platform at " + cell.toShortString());
            cells++;
        }
        expect(helper, "cells of the platform", cells, 9);
        helper.assertTrue(RiderStructure.touches(center, center.east(2).north()), "a block at its side touches it");
        helper.assertTrue(RiderStructure.touches(center, center.offset(-1, 1, 1)), "a block on it touches it");
        helper.assertFalse(RiderStructure.touches(center, center.east(2).north(2)), "a block at its corner does not touch it");
        helper.assertFalse(RiderStructure.touches(center, center.east(3)), "a block further away does not touch it");

        helper.getLevel().destroyBlock(center.offset(1, 0, -1), true);
        for (BlockPos cell : RiderStructure.cells(center)) {
            helper.assertTrue(helper.getLevel().getBlockState(cell).isAir(), "still something at " + cell.toShortString());
        }
        List<ItemEntity> drops = helper.getLevel().getEntitiesOfClass(ItemEntity.class, RiderStructure.room(center).inflate(1.0));
        int items = drops.stream().mapToInt(drop -> drop.getItem().is(ModItems.PHOTON_RIDER.get()) ? drop.getItem().getCount() : 0).sum();
        drops.forEach(Entity::discard);
        expect(helper, "platforms dropped", items, 1);
        helper.succeed();
    }

    /**
     * A platform on the way ends the beam at its edge; the one beside the Condenser lets it through. Both together make a
     * route, for as long as the beam shines, and nobody is burned on a platform.
     */
    private static void riderRoute(GameTestHelper helper) {
        AtomicBoolean shining = new AtomicBoolean(true);
        PhotonCondenserBlockEntity condenser = riderBeam(helper, shining::get);
        PhotonRiderBlockEntity end = riderAt(helper, RIDER_END);
        List<Chicken> chickens = new ArrayList<>();
        helper.startSequence()
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    expectRiderBeam(helper, condenser, "one platform");
                    expectRider(helper, end, MachineStatus.NO_OTHER_RIDER, "alone");
                    riderAt(helper, RIDER_START);
                    chickens.add(toughChicken(helper, Vec3.atBottomCenterOf(RIDER_START).add(0.0, RiderStructure.FLOOR, 0.0)));
                    chickens.add(toughChicken(helper, Vec3.atBottomCenterOf(RIDER_START.above(2))));
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    PhotonRiderBlockEntity start = helper.getBlockEntity(RIDER_START, PhotonRiderBlockEntity.class);
                    expectRiderBeam(helper, condenser, "two platforms");
                    expectRider(helper, start, MachineStatus.RIDER_READY, "with another one");
                    expectRider(helper, end, MachineStatus.RIDER_ARRIVAL, "with another one");
                    helper.assertTrue(start.isDeparture() && !end.isDeparture(), "the ride goes the way the beam goes");
                    expect(helper, "height of the linked platform", start.menuValue(PhotonRiderBlockEntity.LINK_Y), end.getBlockPos().getY());
                    // from the middle of the first platform to the underside of the second one
                    expect(helper, "length of the ride (tenths)", start.menuValue(PhotonRiderBlockEntity.LENGTH_X10), 35);
                    near(helper, "health of a chicken on the platform", chickens.get(0).getHealth(), chickens.get(0).getMaxHealth());
                    helper.assertTrue(chickens.get(1).getHealth() < chickens.get(1).getMaxHealth(), "the beam must burn a chicken between the platforms");
                    chickens.forEach(Entity::discard);
                    shining.set(false);
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    expectRider(helper, helper.getBlockEntity(RIDER_START, PhotonRiderBlockEntity.class), MachineStatus.NO_BEAMS, "without the beam");
                    expectRider(helper, end, MachineStatus.NOT_ON_BEAM, "without the beam");
                    clearRiders(helper);
                })
                .thenSucceed();
    }

    /**
     * Each pulse sends the player on the platform once, to the same spot on the other one; a signal that stays on does
     * nothing more. Sneaking does not stop a ride; whatever else ends it early puts the player down where it goes.
     */
    private static void riderLaunch(GameTestHelper helper) {
        BlockPos signal = RIDER_START.east(2);
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(RIDER_START).add(1.0, RiderStructure.FLOOR, -0.5));
        Vec3 arrival = spot.add(Vec3.atLowerCornerOf(RIDER_END.subtract(RIDER_START)));
        riderBeam(helper, () -> true);
        riderAt(helper, RIDER_START);
        riderAt(helper, RIDER_END);
        ServerPlayer player = joinPlayer(helper);
        player.setPos(spot);
        helper.getLevel().getChunkSource().move(player);

        // nothing harms whoever is on a ride
        Chicken chicken = toughChicken(helper, Vec3.atBottomCenterOf(RIDER_END.above(2)));
        PhotonRideEntity ride = new PhotonRideEntity(ModEntities.PHOTON_RIDE.get(), helper.getLevel());
        ride.setPos(chicken.position());
        helper.getLevel().addFreshEntity(ride);
        helper.assertTrue(chicken.startRiding(ride, true, true), "a chicken can ride too");
        helper.assertFalse(chicken.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1.0F), "a rider must not be harmed");
        chicken.stopRiding();
        helper.assertTrue(chicken.hurtServer(helper.getLevel(), helper.getLevel().damageSources().magic(), 1.0F), "after the ride it can be harmed again");
        chicken.discard();
        ride.discard();

        List<Entity> left = new ArrayList<>();
        helper.startSequence()
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "nobody leaves without a pulse");
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "a pulse sends the player");
                    player.setShiftKeyDown(true);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "sneaking must not stop the ride");
                    expectAdvancement(helper, player, "beam_me_up", false, "on the way");
                })
                .thenIdle(RIDE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "the ride must be over");
                    expectAdvancement(helper, player, "beam_me_up", true, "after a ride");
                    expectAdvancement(helper, player, "to_infinity", false, "after a short ride");
                    nearPoint(helper, "where the player lands", player.position(), arrival);
                    player.setPos(spot);
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "a signal that stays on sends nobody again");
                    clear(helper, signal);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.setBlock(signal, Blocks.REDSTONE_BLOCK))
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "the next pulse sends the player again");
                    left.add(player.getVehicle());
                    player.stopRiding();
                    nearPoint(helper, "where the player lands after getting off on the way", player.position(), arrival);
                    player.setPos(spot);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(left.getFirst().isRemoved(), "a ride without its rider must go away");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    clear(helper, signal);
                    clearRiders(helper);
                })
                .thenSucceed();
    }

    /**
     * Two Condensers in a row and three platforms. The first platform leads to the next one, even past a Condenser without a
     * platform, and its Controller may pick the last one instead, by a pulse of its own. A destination no beam leads to keeps
     * everybody here.
     */
    private static void riderController(GameTestHelper helper) {
        BlockPos relay = RIDER_START.above(5);
        BlockPos second = relay.above();
        BlockPos third = second.above(4);
        BlockPos desk = RIDER_START.east(2);
        BlockPos signal = desk.above();
        riderBeam(helper, () -> true);
        PhotonRiderBlockEntity start = riderAt(helper, RIDER_START);
        helper.setBlock(relay, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.UP));
        PhotonRiderBlockEntity end = riderAt(helper, third);
        end.rename("Top");
        helper.setBlock(desk, ModBlocks.RIDER_CONTROLLER.get());
        RiderControllerBlockEntity controller = helper.getBlockEntity(desk, RiderControllerBlockEntity.class);
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(RIDER_START).add(-0.9, RiderStructure.FLOOR, 0.6));
        ServerPlayer player = joinPlayer(helper);
        player.setPos(spot);
        helper.getLevel().getChunkSource().move(player);

        helper.startSequence()
                .thenIdle(3 * RIDER_TICKS)
                .thenExecute(() -> {
                    expectRider(helper, start, MachineStatus.RIDER_READY, "with a Condenser on the way");
                    expectRider(helper, end, MachineStatus.RIDER_ARRIVAL, "with a Condenser on the way");
                    expect(helper, "height of the platform behind the Condenser", start.menuValue(PhotonRiderBlockEntity.LINK_Y), end.getBlockPos().getY());
                    expect(helper, "height of the platform riders come from", end.menuValue(PhotonRiderBlockEntity.LINK_Y), start.getBlockPos().getY());
                    riderAt(helper, second);
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    BeamNetwork network = BeamNetwork.of(helper.getLevel());
                    List<BlockPos> ahead = RiderRoute.ahead(network, start.getBlockPos()).stream().map(RiderRoute::to).toList();
                    helper.assertTrue(ahead.equals(List.of(helper.absolutePos(second), helper.absolutePos(third))), "platforms ahead: " + ahead);
                    helper.assertTrue(RiderRoute.ahead(network, helper.absolutePos(third)).isEmpty(), "nothing lies ahead of the last platform");
                    helper.assertTrue(controller.status() == MachineStatus.RIDER_READY, "controller: " + controller.status());
                    expect(helper, "height of the next platform", start.menuValue(PhotonRiderBlockEntity.LINK_Y), helper.absolutePos(second).getY());

                    RiderStationsPayload stations = controller.stations(helper.getLevel(), 0);
                    expect(helper, "stations to choose from", stations.stations().size(), 2);
                    expect(helper, "players on the platform", stations.riders(), 1);
                    helper.assertTrue(stations.stations().get(1).name().equals("Top"), "the last station must keep its name");
                    controller.set("  Bottom ", helper.absolutePos(RIDER_CONDENSER));
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(start.name().equals("Bottom"), "the platform's name: '" + start.name() + "'");
                    expectRider(helper, start, MachineStatus.RIDER_NO_WAY, "with a destination that is no platform");
                    expect(helper, "players leaving without a way to the destination", controller.depart(helper.getLevel()), 0);
                    helper.assertFalse(player.isPassenger(), "nobody leaves without a way to the destination");
                    controller.set("x".repeat(PhotonRiderBlockEntity.NAME_LENGTH + 5), helper.absolutePos(third));
                    expect(helper, "characters left of a name that is too long", start.name().length(), PhotonRiderBlockEntity.NAME_LENGTH);
                    controller.set("Bottom", helper.absolutePos(third));
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    expectRider(helper, start, MachineStatus.RIDER_READY, "with the last platform as its destination");
                    expect(helper, "height of the destination", start.menuValue(PhotonRiderBlockEntity.LINK_Y), helper.absolutePos(third).getY());
                    helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "a pulse to the controller sends the player"))
                .thenIdle(RIDE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "the ride must be over");
                    nearPoint(helper, "where the player lands, past the second platform", player.position(),
                            spot.add(Vec3.atLowerCornerOf(third.subtract(RIDER_START))));
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    for (BlockPos pos : List.of(signal, desk, third, second, relay, RIDER_START, RIDER_CONDENSER)) {
                        clear(helper, pos);
                    }
                })
                .thenSucceed();
    }

    /** Where a beam cannot be looked at it goes the way it went before, and nowhere else. */
    private static void beamUnloaded(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos source = helper.absolutePos(BlockPos.ZERO).offset(20_000, 0, 0);
        BlockPos mirror = source.east(20);
        BlockPos target = mirror.south(10);
        Vec3 origin = Vec3.atCenterOf(source);
        Vec3 east = new Vec3(1, 0, 0);
        BeamPath known = new BeamPath(List.of(origin, Vec3.atCenterOf(mirror), Vec3.atCenterOf(target).subtract(0, 0, 0.5)),
                BeamEnd.RECEIVED, target, new Vec3(0, 0, 1), List.of(mirror));
        helper.assertFalse(level.isLoaded(source), "nobody must have loaded that chunk");
        helper.assertTrue(BeamTracer.trace(level, source, origin, east, 100.0).end() == BeamEnd.UNLOADED, "a new beam ends where nothing is loaded");

        BeamPath again = BeamTracer.trace(level, source, origin, east, 100.0, known);
        helper.assertTrue(again.end() == BeamEnd.RECEIVED && target.equals(again.target()), "the beam must still get there: " + again);
        helper.assertTrue(again.mirrors().equals(known.mirrors()), "the beam must still take the mirror: " + again);
        for (int i = 0; i < 3; i++) {
            nearPoint(helper, "point " + i + " of the beam", again.points().get(i), known.points().get(i));
        }
        helper.assertTrue(BeamTracer.trace(level, source, origin, east, 25.0, known).end() == BeamEnd.OUT_OF_RANGE, "it gets no further than its range");
        helper.assertTrue(BeamTracer.trace(level, source, origin, new Vec3(0, 0, 1), 100.0, known).end() == BeamEnd.UNLOADED,
                "nobody knows where a beam in another direction goes");
        helper.assertFalse(level.isLoaded(source), "looking for the way must load nothing");
        helper.succeed();
    }

    /** Blocks from one Condenser of the far line to the next, and how many of these beams there are: 12,000 blocks. */
    private static final int FAR_HOP = 48;
    private static final int FAR_HOPS = 250;

    /**
     * A line of Condensers of which none is loaded. Every tenth gets {@code flux} from a machine of its own; {@code closed} is
     * switched off. There are platforms beside the first, the hundredth and the last one.
     */
    private static BeamNetwork farLine(long flux, int closed) {
        BeamNetwork network = new BeamNetwork();
        for (int i = 0; i <= FAR_HOPS; i++) {
            network.see(new BeamNetwork.Beam(farPost(i), farBeam(farPost(i), farPost(i + 1)), 0L, i != closed));
            if (i % 10 == 0) {
                network.see(new BeamNetwork.Beam(farPost(i).west(5), farBeam(farPost(i).west(5), farPost(i)), flux, false));
            }
        }
        network.see(farPost(0).south(2), "Start");
        network.see(farPost(100).south(2), "");
        network.see(farPost(FAR_HOPS).south(2), "End");
        return network;
    }

    private static BlockPos farPost(int index) {
        return new BlockPos(FAR_HOP * index, 64, 0);
    }

    private static BeamPath farBeam(BlockPos from, BlockPos to) {
        return new BeamPath(List.of(Vec3.atCenterOf(from).add(0.5, 0, 0), Vec3.atCenterOf(to).subtract(0.5, 0, 0)), BeamEnd.RECEIVED, to,
                new Vec3(1, 0, 0), List.of());
    }

    /** One finds the way along a line that is not loaded, also after a restart, but only as far as there would be light. */
    private static void riderFarNetwork(GameTestHelper helper) {
        BlockPos start = farPost(0).south(2);
        BlockPos middle = farPost(100).south(2);
        BlockPos end = farPost(FAR_HOPS).south(2);
        BeamNetwork network = farLine(4_000L, -1);
        BeamNetwork restarted = BeamNetwork.CODEC.parse(NbtOps.INSTANCE, BeamNetwork.CODEC.encodeStart(NbtOps.INSTANCE, network).getOrThrow()).getOrThrow();
        for (BeamNetwork line : List.of(network, restarted)) {
            List<RiderRoute> ahead = RiderRoute.ahead(line, start);
            helper.assertTrue(ahead.stream().map(RiderRoute::to).toList().equals(List.of(middle, end)), "platforms ahead: " + ahead.size());
            near(helper, "blocks to the end", ahead.getLast().length(), FAR_HOP * FAR_HOPS - 1.0);
            helper.assertTrue(RiderRoute.ahead(line, middle).stream().map(RiderRoute::to).toList().equals(List.of(end)), "one can go on from the middle");
            helper.assertTrue(line.nameOf(end).equals("End"), "the last platform's name: '" + line.nameOf(end) + "'");
        }
        expect(helper, "light from afar while every machine runs", network.remote(farPost(FAR_HOPS)), 0L);
        expect(helper, "light from afar while none runs", restarted.remote(farPost(FAR_HOPS)), 3_600L);
        helper.assertTrue(RiderRoute.ahead(farLine(0L, -1), start).isEmpty(), "without light there is no way");
        // 0.9 of it from one to the next: nothing is left of 10 photons long before the next machine that makes some
        helper.assertTrue(RiderRoute.ahead(farLine(10L, -1), start).isEmpty(), "too little light must not get far");
        helper.assertTrue(RiderRoute.ahead(farLine(4_000L, 150), start).stream().map(RiderRoute::to).toList().equals(List.of(middle)),
                "nobody gets past a Condenser that is switched off");
        BeamNetwork gone = farLine(4_000L, -1);
        gone.forget(end);
        gone.forget(farPost(50));
        helper.assertTrue(RiderRoute.ahead(gone, start).isEmpty(), "nobody gets past a Condenser that is gone");
        helper.assertTrue(RiderRoute.ahead(gone, middle).isEmpty(), "nobody gets to a platform that is gone");
        helper.succeed();
    }

    /** A beam from the first of these blocks, over Mirrors at the ones between, to the last one, which takes it. */
    private static BeamPath beamOver(List<BlockPos> stops) {
        int last = stops.size() - 1;
        List<Vec3> points = new ArrayList<>(stops.stream().map(Vec3::atCenterOf).toList());
        Vec3 out = points.get(1).subtract(points.get(0)).normalize();
        Vec3 in = points.get(last).subtract(points.get(last - 1)).normalize();
        points.set(0, points.get(0).add(out.scale(0.5)));
        points.set(last, points.get(last).subtract(in.scale(0.5)));
        return new BeamPath(points, BeamEnd.RECEIVED, stops.get(last), in, stops.subList(1, last));
    }

    /** Beams and platforms of a base drawn on a map: x to the east, z to the south, all of it turned by {@code rotation}. */
    private record BaseMap(BeamNetwork network, Rotation rotation) {
        BlockPos at(int x, int z) {
            return new BlockPos(x, 64, z).rotate(rotation);
        }

        BlockPos platform(int x, int z, String name) {
            network.see(at(x, z), name);
            return at(x, z);
        }

        /** The weak beam of a Collector at the first of these places. */
        void collector(BlockPos... stops) {
            network.see(new BeamNetwork.Beam(stops[0], beamOver(List.of(stops)), 4_000L, false));
        }

        /** The beam of a Condenser at the first of these places, which has light of its own when it is {@code on}. */
        void condenser(boolean on, BlockPos... stops) {
            network.see(new BeamNetwork.Beam(stops[0], beamOver(List.of(stops)), 0L, on));
            collector(stops[0].above(20), stops[0]);
        }

        /** Where a platform leads by itself. */
        @Nullable BlockPos next(BlockPos platform) {
            RiderRoute route = RiderRoute.next(network, platform);
            return route == null ? null : route.to();
        }

        List<BlockPos> ahead(BlockPos platform) {
            return RiderRoute.ahead(network, platform).stream().map(RiderRoute::to).toList();
        }

        /** The way to a platform that is {@link #ahead}. */
        RiderRoute route(BlockPos from, BlockPos to) {
            return RiderRoute.ahead(network, from).stream().filter(route -> route.to().equals(to)).findFirst().orElseThrow();
        }
    }

    /**
     * A hub like players build one. Around its platform stand: the Condensers of a line to the east and of one to the south,
     * which goes on past its first station; a Condenser that feeds a machine; a Mirror that sends the light of a Collector
     * on to the first of these Condensers; and a Mirror that sends some to a workshop, which happens to have a platform too.
     * A line from the east comes back to it. The hub must tell them apart, whichever way the base faces.
     */
    private static void riderHub(GameTestHelper helper) {
        for (Rotation rotation : Rotation.values()) {
            for (int broken = 0; broken < 3; broken++) {
                BaseMap base = new BaseMap(new BeamNetwork(), rotation);
                String when = " (base turned by " + rotation + ", lines switched off: " + broken + ")";
                BlockPos hub = base.platform(0, 0, "Hub");
                BlockPos south = base.platform(2, 40, "South");
                BlockPos harbour = base.platform(0, 80, "Harbour");
                BlockPos east = base.platform(60, -40, "East");
                BlockPos workshop = base.platform(-4, -9, "Workshop");
                BlockPos eastLine = base.at(2, 0);
                base.condenser(broken < 1, base.at(0, 2), base.at(0, 40));
                base.condenser(broken < 1, base.at(0, 40), harbour);
                base.condenser(broken < 2, eastLine, base.at(60, 0), east);
                base.collector(base.at(30, -1), base.at(2, -1), eastLine);
                base.collector(base.at(-30, -1), base.at(-2, -1), base.at(-2, -9));
                base.condenser(true, base.at(-2, -9), base.at(-2, -30));
                base.condenser(true, base.at(0, -2), base.at(0, -20));
                base.condenser(true, base.at(58, -40), hub);

                BlockPos next = List.of(south, east, workshop).get(broken);
                helper.assertTrue(next.equals(base.next(hub)), "the hub must lead to " + next + " by itself, not to " + base.next(hub) + when);
                List<BlockPos> ahead = List.of(List.of(workshop, south, harbour, east), List.of(workshop, east), List.of(workshop)).get(broken);
                helper.assertTrue(ahead.equals(base.ahead(hub)), "platforms ahead of the hub: " + base.ahead(hub) + when);
                // the line from the east ends at the hub, where riders can change to all the others, but not to where they came from
                helper.assertTrue(hub.equals(base.next(east)), "the line from the east ends at the hub" + when);
                List<BlockPos> beyond = broken == 0 ? List.of(hub, workshop, south, harbour) : List.of(hub, workshop);
                helper.assertTrue(beyond.equals(base.ahead(east)), "platforms ahead of the east: " + base.ahead(east) + when);
                helper.assertTrue(base.next(workshop) == null, "nothing leaves the workshop" + when);
                helper.assertTrue(base.next(harbour) == null, "nothing leaves the harbour" + when);
                if (broken == 0) {
                    helper.assertTrue(harbour.equals(base.next(south)), "the line to the south goes on" + when);
                }
                if (broken < 2) {
                    // over the Mirror that feeds the Condenser one would get there too, in a detour
                    near(helper, "blocks to the east" + when, RiderRoute.ahead(base.network(), hub).getLast().length(), 97.0);
                }
            }
        }
        helper.succeed();
    }

    /**
     * The order that is set at one Photon Rider Controller holds for the others as well. A station nobody sorted comes last,
     * and one that is not listed at a controller keeps its place when the order changes there.
     */
    private static void riderStationOrder(GameTestHelper helper) {
        BlockPos relay = RIDER_START.above(5);
        BlockPos upper = relay.above();
        BlockPos top = upper.above(4);
        BlockPos low = RIDER_START.east(2);
        BlockPos high = upper.east(2);
        BlockPos first = helper.absolutePos(RIDER_START);
        BlockPos second = helper.absolutePos(upper);
        BlockPos third = helper.absolutePos(top);
        riderBeam(helper, () -> true);
        riderAt(helper, RIDER_START);
        helper.setBlock(relay, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.UP));
        riderAt(helper, upper);
        riderAt(helper, top);
        helper.setBlock(low, ModBlocks.RIDER_CONTROLLER.get());
        helper.setBlock(high, ModBlocks.RIDER_CONTROLLER.get());
        RiderControllerBlockEntity atFirst = helper.getBlockEntity(low, RiderControllerBlockEntity.class);
        RiderControllerBlockEntity atSecond = helper.getBlockEntity(high, RiderControllerBlockEntity.class);
        ServerLevel level = helper.getLevel();
        helper.startSequence()
                .thenIdle(3 * RIDER_TICKS)
                .thenExecute(() -> {
                    expectStations(helper, "before anybody sorts them", atFirst, first, second, third);
                    expectStations(helper, "at the second platform", atSecond, second, third);
                    atFirst.arrange(level, List.of(second, first));
                    expectStations(helper, "with one that was not sorted", atFirst, second, first, third);
                    atFirst.arrange(level, List.of(third, helper.absolutePos(relay), first, second));
                    expectStations(helper, "once sorted", atFirst, third, first, second);
                    expectStations(helper, "at the other controller", atSecond, third, second);

                    atSecond.arrange(level, List.of(second, first, third));
                    expectStations(helper, "sorted at the other controller", atSecond, second, third);
                    expectStations(helper, "with the first platform where it was", atFirst, second, first, third);
                    BeamNetwork network = BeamNetwork.of(level);
                    helper.assertFalse(network.places().containsKey(helper.absolutePos(relay)), "only platforms can be sorted");
                    BeamNetwork restarted = BeamNetwork.CODEC.parse(NbtOps.INSTANCE, BeamNetwork.CODEC.encodeStart(NbtOps.INSTANCE, network).getOrThrow()).getOrThrow();
                    helper.assertTrue(restarted.places().equals(network.places()), "places after a restart: " + restarted.places());

                    RiderStationsPayload sent = atFirst.stations(level, 0);
                    ByteBuf buf = Unpooled.buffer();
                    RiderStationsPayload.STREAM_CODEC.encode(buf, sent);
                    helper.assertTrue(RiderStationsPayload.STREAM_CODEC.decode(buf).equals(sent), "stations received");
                    expect(helper, "bytes left over", buf.readableBytes(), 0);

                    atFirst.arrange(level, List.of());
                    expectStations(helper, "with the nearest first again", atFirst, first, second, third);
                    atFirst.arrange(level, List.of(third, second, first));
                    for (BlockPos pos : List.of(high, low, top, upper, relay, RIDER_START, RIDER_CONDENSER)) {
                        clear(helper, pos);
                    }
                })
                .thenIdle(2)
                .thenExecute(() -> helper.assertTrue(Collections.disjoint(BeamNetwork.of(level).places().keySet(), List.of(first, second, third)),
                        "platforms that are gone lose their places"))
                .thenSucceed();
    }

    /** The stations as the sorting screen shows them: with the controller's own. */
    private static void expectStations(GameTestHelper helper, String when, RiderControllerBlockEntity controller, BlockPos... expected) {
        RiderStationsPayload payload = controller.stations(helper.getLevel(), 0);
        List<BlockPos> shown = new ArrayList<>(payload.stations().stream().map(RiderStationsPayload.Station::pos).toList());
        payload.here().ifPresent(here -> shown.add(here.place(), here.pos()));
        helper.assertTrue(shown.equals(List.of(expected)), "stations " + when + ": " + shown);
    }

    /** Where several platforms stand around one machine, nobody rides to where they are, and the first one on the way comes first. */
    private static void riderSharedMachine(GameTestHelper helper) {
        for (Rotation rotation : Rotation.values()) {
            BaseMap base = new BaseMap(new BeamNetwork(), rotation);
            String when = " (base turned by " + rotation + ")";
            // two beams right across the first platform to a machine that the second one touches as well
            BlockPos first = base.platform(0, 0, "First");
            BlockPos second = base.platform(4, -1, "Second");
            BlockPos far = base.platform(-42, 11, "Far");
            BlockPos shared = base.at(2, -1);
            base.condenser(true, base.at(-2, -1), shared);
            base.condenser(true, base.at(-40, 10), shared);
            base.condenser(true, shared, base.at(2, -20));
            helper.assertTrue(second.equals(base.next(first)), "the first platform must lead to the second, not to " + base.next(first) + when);
            helper.assertTrue(base.next(second) == null, "nothing leaves the second platform" + when);
            helper.assertTrue(first.equals(base.next(far)), "a beam from afar comes by the first platform first, not by " + base.next(far) + when);
            helper.assertTrue(base.ahead(far).equals(List.of(first, second)), "platforms ahead from afar: " + base.ahead(far) + when);
        }
        helper.succeed();
    }

    /**
     * A road with two beams side by side, one each way, and nothing but a platform between its two halves: every beam ends on
     * a platform, and every Condenser has light of its own. Riders cross the platform in the middle, there and back. Without
     * the beams back they only get there.
     */
    private static void riderRelay(GameTestHelper helper) {
        BlockPos middle = RIDER_START.above(6);
        BlockPos top = middle.above(6);
        BlockPos desk = RIDER_START.east(2);
        BlockPos topDesk = top.east(2);
        AtomicBoolean back = new AtomicBoolean(true);
        PhotonRiderBlockEntity start = riderAt(helper, RIDER_START);
        PhotonRiderBlockEntity relay = riderAt(helper, middle);
        PhotonRiderBlockEntity end = riderAt(helper, top);
        // in four columns of their own, so that no beam goes on across a platform
        Map<BlockPos, PhotonRiderBlockEntity> beams = Map.of(
                RIDER_START.offset(-1, 1, -1), relay, middle.offset(1, 1, -1), end,
                top.offset(-1, -1, 1), relay, middle.offset(1, -1, 1), start);
        Map<BlockPos, PhotonCondenserBlockEntity> condensers = new HashMap<>();
        for (BlockPos pos : beams.keySet()) {
            boolean up = pos.getZ() < 0;
            condensers.put(pos, litCondenser(helper, pos, up ? Direction.UP : Direction.DOWN, () -> up || back.get()));
        }
        helper.setBlock(desk, ModBlocks.RIDER_CONTROLLER.get());
        helper.setBlock(topDesk, ModBlocks.RIDER_CONTROLLER.get());
        RiderControllerBlockEntity there = helper.getBlockEntity(desk, RiderControllerBlockEntity.class);
        RiderControllerBlockEntity home = helper.getBlockEntity(topDesk, RiderControllerBlockEntity.class);
        there.set("", end.getBlockPos());
        home.set("", start.getBlockPos());
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(RIDER_START).add(0.0, RiderStructure.FLOOR, 0.0));
        ServerPlayer player = joinPlayer(helper);
        player.setPos(spot);
        helper.getLevel().getChunkSource().move(player);

        helper.startSequence()
                .thenIdle(3 * RIDER_TICKS)
                .thenExecute(() -> {
                    beams.forEach((pos, platform) -> {
                        BeamPath path = condensers.get(pos).path();
                        helper.assertTrue(path != null && path.end() == BeamEnd.RECEIVED && platform.getBlockPos().equals(path.target()),
                                "the beam from " + pos + " must end on a platform: " + path);
                    });
                    BeamNetwork network = BeamNetwork.of(helper.getLevel());
                    List<RiderRoute> up = RiderRoute.ahead(network, start.getBlockPos());
                    List<RiderRoute> down = RiderRoute.ahead(network, end.getBlockPos());
                    helper.assertTrue(up.stream().map(RiderRoute::to).toList().equals(List.of(relay.getBlockPos(), end.getBlockPos())),
                            "ahead of the first: " + up);
                    helper.assertTrue(down.stream().map(RiderRoute::to).toList().equals(List.of(relay.getBlockPos(), start.getBlockPos())),
                            "ahead of the last: " + down);
                    for (RiderRoute whole : List.of(up.getLast(), down.getLast())) {
                        helper.assertTrue(whole.way().contains(Vec3.atCenterOf(relay.getBlockPos())), "riders must cross the middle platform: " + whole);
                    }
                    helper.assertTrue(there.status() == MachineStatus.RIDER_READY, "controller for the way there: " + there.status());
                    helper.assertTrue(home.status() == MachineStatus.RIDER_READY, "controller for the way back: " + home.status());
                    helper.setBlock(desk.above(), Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "the first controller sends the player"))
                .thenIdle(RIDE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "the ride there must be over");
                    nearPoint(helper, "where the player lands", player.position(), spot.add(0.0, top.getY() - RIDER_START.getY(), 0.0));
                    clear(helper, desk.above());
                    helper.setBlock(topDesk.above(), Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "the other controller sends the player back"))
                .thenIdle(RIDE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "the ride back must be over");
                    nearPoint(helper, "where the player lands after the way back", player.position(), spot);
                    back.set(false);
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(there.status() == MachineStatus.RIDER_READY, "the way there does not need the beams back: " + there.status());
                    helper.assertTrue(RiderRoute.ahead(BeamNetwork.of(helper.getLevel()), end.getBlockPos()).isEmpty(), "nobody gets back against the light");
                    helper.assertTrue(home.status() != MachineStatus.RIDER_READY, "controller without a way back: " + home.status());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    for (BlockPos pos : List.of(topDesk.above(), topDesk, desk, top, middle, RIDER_START)) {
                        clear(helper, pos);
                    }
                    beams.keySet().forEach(pos -> clear(helper, pos));
                })
                .thenSucceed();
    }

    /** Beams are one-way streets: on a ring one gets back only by going all the way round, and where it is cut not at all. */
    private static void riderOneWay(GameTestHelper helper) {
        for (Rotation rotation : Rotation.values()) {
            String when = " (base turned by " + rotation + ")";
            for (boolean closed : new boolean[] { true, false }) {
                BaseMap base = new BaseMap(new BeamNetwork(), rotation);
                BlockPos a = base.platform(0, 0, "A");
                BlockPos b = base.platform(60, 0, "B");
                BlockPos c = base.platform(60, 60, "C");
                base.condenser(true, base.at(2, 0), b);
                base.condenser(true, base.at(60, 2), c);
                base.condenser(closed, base.at(58, 60), base.at(0, 60), a);
                helper.assertTrue(b.equals(base.next(a)) && c.equals(base.next(b)), "every platform must lead the way the light goes" + when);
                if (closed) {
                    helper.assertTrue(base.ahead(a).equals(List.of(b, c)), "ahead of A: " + base.ahead(a) + when);
                    helper.assertTrue(base.ahead(b).equals(List.of(c, a)), "ahead of B: " + base.ahead(b) + when);
                    helper.assertTrue(base.ahead(c).equals(List.of(a, b)), "ahead of C: " + base.ahead(c) + when);
                    near(helper, "blocks from A to B" + when, base.route(a, b).length(), 57.0);
                    // to C, across its middle, and round the mirror
                    near(helper, "blocks from B back to A" + when, base.route(b, a).length(), 57.0 + 0.5 + 2.5 + 117.0);
                } else {
                    helper.assertTrue(base.ahead(b).equals(List.of(c)), "nobody gets back from B: " + base.ahead(b) + when);
                    helper.assertTrue(base.next(c) == null && base.ahead(c).isEmpty(), "nobody gets back from C: " + base.ahead(c) + when);
                }
            }
        }
        helper.succeed();
    }

    /** The shortest way wins, also where riders have to change for it; without it they take the long one. */
    private static void riderShortestWay(GameTestHelper helper) {
        for (Rotation rotation : Rotation.values()) {
            for (boolean open : new boolean[] { true, false }) {
                String when = " (base turned by " + rotation + (open ? ")" : ", without the short way)");
                BaseMap base = new BaseMap(new BeamNetwork(), rotation);
                BlockPos start = base.platform(0, 0, "Start");
                BlockPos change = base.platform(0, 60, "Change");
                BlockPos goal = base.platform(60, 60, "Goal");
                base.condenser(true, base.at(2, 0), base.at(150, 0), base.at(150, 60), goal);
                base.condenser(true, base.at(0, 2), change);
                base.condenser(open, base.at(2, 60), goal);
                helper.assertTrue(base.ahead(start).equals(List.of(change, goal)), "platforms ahead: " + base.ahead(start) + when);
                RiderRoute route = base.route(start, goal);
                near(helper, "blocks to the goal" + when, route.length(), open ? 57.0 + 0.5 + 2.5 + 57.0 : 297.0);
                helper.assertTrue(route.way().contains(Vec3.atCenterOf(change)) == open, "changing on the way must be " + open + when);
            }
        }
        helper.succeed();
    }

    /**
     * A city of 400 platforms, every one with a line to the next one in the east and one in the south: more than 35 billion
     * ways from corner to corner, of which a search must not try one after the other.
     */
    private static void riderCity(GameTestHelper helper) {
        int side = 20;
        int block = 48;
        BaseMap city = new BaseMap(new BeamNetwork(), Rotation.NONE);
        for (int x = 0; x < side; x++) {
            for (int z = 0; z < side; z++) {
                city.platform(block * x, block * z, "");
                if (x + 1 < side) {
                    city.condenser(true, city.at(block * x + 2, block * z), city.at(block * (x + 1), block * z));
                }
                if (z + 1 < side) {
                    city.condenser(true, city.at(block * x, block * z + 2), city.at(block * x, block * (z + 1)));
                }
            }
        }
        BlockPos corner = city.at(block * (side - 1), block * (side - 1));
        List<RiderRoute> ahead = RiderRoute.ahead(city.network(), city.at(0, 0));
        expect(helper, "platforms ahead", ahead.size(), side * side - 1);
        helper.assertTrue(ahead.getLast().to().equals(corner), "the opposite corner is the furthest, not " + ahead.getLast().to());
        // from edge to edge, not from middle to middle
        near(helper, "blocks to the opposite corner", ahead.getLast().length(), 2 * block * (side - 1) - 3.0);
        helper.assertTrue(city.ahead(corner).isEmpty(), "no light leads back from there");
        helper.succeed();
    }

    /** Two Controllers at one platform: each sends riders where it says itself, and tells whether they can get there. */
    private static void riderTwoControllers(GameTestHelper helper) {
        BlockPos relay = RIDER_START.above(5);
        BlockPos second = relay.above();
        BlockPos third = second.above(4);
        BlockPos west = RIDER_START.west(2);
        BlockPos east = RIDER_START.east(2);
        riderBeam(helper, () -> true);
        riderAt(helper, RIDER_START);
        helper.setBlock(relay, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.UP));
        riderAt(helper, second);
        riderAt(helper, third);
        helper.setBlock(west, ModBlocks.RIDER_CONTROLLER.get());
        helper.setBlock(east, ModBlocks.RIDER_CONTROLLER.get());
        RiderControllerBlockEntity toSecond = helper.getBlockEntity(west, RiderControllerBlockEntity.class);
        RiderControllerBlockEntity toThird = helper.getBlockEntity(east, RiderControllerBlockEntity.class);
        toSecond.set("", helper.absolutePos(second));
        toThird.set("", helper.absolutePos(third));
        Vec3 spot = helper.absoluteVec(Vec3.atBottomCenterOf(RIDER_START).add(0.0, RiderStructure.FLOOR, 0.6));
        ServerPlayer player = joinPlayer(helper);
        player.setPos(spot);
        helper.getLevel().getChunkSource().move(player);

        helper.startSequence()
                .thenIdle(3 * RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(toSecond.status() == MachineStatus.RIDER_READY, "controller to the second platform: " + toSecond.status());
                    helper.assertTrue(toThird.status() == MachineStatus.RIDER_READY, "controller to the third platform: " + toThird.status());
                    helper.setBlock(east.above(), Blocks.REDSTONE_BLOCK);
                })
                .thenIdle(3)
                .thenExecute(() -> helper.assertTrue(player.getVehicle() instanceof PhotonRideEntity, "a pulse to one controller sends the player"))
                .thenIdle(RIDE_TICKS)
                .thenExecute(() -> {
                    helper.assertFalse(player.isPassenger(), "the ride must be over");
                    nearPoint(helper, "where the controller to the third platform sends the player", player.position(),
                            spot.add(Vec3.atLowerCornerOf(third.subtract(RIDER_START))));
                    player.setPos(spot);
                    toSecond.set("", helper.absolutePos(RIDER_CONDENSER));
                })
                .thenIdle(RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(toSecond.status() == MachineStatus.RIDER_NO_WAY, "controller to where no platform is: " + toSecond.status());
                    helper.assertTrue(toThird.status() == MachineStatus.RIDER_READY, "the other controller: " + toThird.status());
                    expect(helper, "players leaving without a way", toSecond.depart(helper.getLevel()), 0);
                    helper.assertFalse(player.isPassenger(), "nobody leaves without a way");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    for (BlockPos pos : List.of(east.above(), east, west, third, second, relay, RIDER_START, RIDER_CONDENSER)) {
                        clear(helper, pos);
                    }
                })
                .thenSucceed();
    }

    /** A Condenser behind machines that are not loaded reaches as far as it has FE for and looks lit, but sends no photons. */
    private static void condenserUpstreamAsleep(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        AtomicBoolean shining = new AtomicBoolean();
        PhotonCondenserBlockEntity condenser = riderBeam(helper, shining::get);
        BlockPos pos = condenser.getBlockPos();
        BlockPos source = pos.east(20_000);
        BlockPos platform = helper.absolutePos(RIDER_START);
        riderAt(helper, RIDER_START);
        helper.startSequence()
                .thenIdle(2 * RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(condenser.status() == MachineStatus.NO_INPUT, "without a beam: " + condenser.status());
                    expect(helper, "range without FE", condenser.menuValue(PhotonCondenserBlockEntity.RANGE), PhotonConfig.CONDENSER_UNPOWERED_RANGE.getAsInt());
                    charge(condenser.energyFor(null));
                    BeamNetwork.of(level).see(new BeamNetwork.Beam(source, farBeam(source, pos), 4_000L, false));
                })
                .thenIdle(2 * RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(condenser.status() == MachineStatus.UPSTREAM_ASLEEP, "with a source that is not loaded: " + condenser.status());
                    expect(helper, "range with FE", condenser.menuValue(PhotonCondenserBlockEntity.RANGE), PhotonConfig.CONDENSER_POWERED_RANGE.getAsInt());
                    expect(helper, "how bright it looks", condenser.glow(), 3_600L);
                    expect(helper, "photons it sends", condenser.emittedFlux(), 0L);
                    expect(helper, "FE left", condenser.menuValue(PhotonCondenserBlockEntity.ENERGY), condenser.menuValue(PhotonCondenserBlockEntity.ENERGY_CAPACITY));
                    helper.assertTrue(level.getBlockState(pos).getValue(PhotonCondenserBlock.ACTIVE), "it must look switched on");
                    helper.assertFalse(level.isLoaded(source), "looking for the light must load nothing");
                    helper.assertTrue(BeamNetwork.of(level).at(platform.below()).size() == 2, "the beam that comes and the one that goes on");
                    shining.set(true);
                })
                .thenIdle(3)
                .thenExecute(() -> {
                    helper.assertTrue(condenser.status() == MachineStatus.FIRING_POWERED, "with real light: " + condenser.status());
                    expect(helper, "photons it sends with real light", condenser.emittedFlux(), 9_000L);
                    shining.set(false);
                    BeamNetwork.of(level).forget(source);
                })
                .thenIdle(2 * RIDER_TICKS)
                .thenExecute(() -> {
                    helper.assertTrue(condenser.status() == MachineStatus.NO_INPUT, "after the source is gone: " + condenser.status());
                    expect(helper, "how bright it looks after the source is gone", condenser.glow(), 0L);
                    clear(helper, RIDER_START);
                    clear(helper, RIDER_CONDENSER);
                })
                .thenSucceed();
    }

    /** A ride over 2,400 blocks nobody has loaded: it never waits for the terrain, and puts the player down where it goes. */
    private static void riderFar(GameTestHelper helper) {
        Vec3 start = helper.absoluteVec(Vec3.atBottomCenterOf(RIDER_START));
        Vec3 corner = start.add(1_200, 0, 0);
        Vec3 end = corner.add(0, 0, 1_200);
        Vec3 eyes = new Vec3(0, 1.62, 0);
        RidePath path = new RidePath(start, List.of(start.add(eyes), corner.add(eyes), end.add(eyes)), end, 1.8, eyes.y, 24, 20, 15.0);
        helper.assertFalse(helper.getLevel().isLoaded(BlockPos.containing(corner)), "nobody must have loaded the way");
        ServerPlayer player = joinPlayer(helper);
        player.setPos(start);
        helper.getLevel().getChunkSource().move(player);
        List<PhotonRideEntity> rides = new ArrayList<>();
        helper.startSequence()
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(PhotonRideEntity.carry(player, path, 1), "the player must get on");
                    rides.add((PhotonRideEntity) player.getVehicle());
                })
                .thenIdle(120)
                .thenExecute(() -> {
                    helper.assertTrue(player.getVehicle() == rides.getFirst(), "the player must still be on the way");
                    double ticks = rides.getFirst().time(1.0);
                    helper.assertTrue(Math.abs(ticks - 120.0) <= 1.0, "the ride must go on all the time: at tick " + ticks + " after 120 ticks");
                })
                .thenWaitUntil(() -> helper.assertFalse(player.isPassenger(), "still on the way"))
                .thenExecute(() -> {
                    helper.assertTrue(rides.getFirst().landed(), "the ride must have gone to its end");
                    nearPoint(helper, "where the player lands", player.position(), end);
                    helper.getLevel().getServer().getPlayerList().remove(player);
                })
                .thenSucceed();
    }

    /**
     * What hits the front of one mirror leaves the other, 5% weaker and as the same kind of beam, both ways at once. Of two
     * beams none passes.
     */
    private static void entangledPair(GameTestHelper helper) {
        BlockPos above = ENTANGLED_LOW.above(4);
        AtomicBoolean back = new AtomicBoolean();
        AtomicBoolean second = new AtomicBoolean();
        ItemStack pair = newPair();
        EntangledMirrorBlockEntity low = entangledAt(helper, ENTANGLED_LOW, new Vec3(1, 1, 0).normalize(), pair);
        EntangledMirrorBlockEntity high = entangledAt(helper, ENTANGLED_HIGH, new Vec3(0, 1, 0), pair);
        helper.setBlock(above, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.DOWN));
        PhotonCondenserBlockEntity condenser = helper.getBlockEntity(above, PhotonCondenserBlockEntity.class);
        Vec3 down = new Vec3(0, -1, 0);
        ServerPlayer owner = joinPlayer(helper);
        low.setOwner(owner.getUUID());
        helper.onEachTick(() -> {
            condenser.receiveBeam(BeamKind.WEAK, 10_000L, down, condenser.getBlockPos().above(5));
            if (back.get()) {
                high.receiveBeam(BeamKind.WEAK, 1_000L, down, high.getBlockPos().above(5));
            }
            if (second.get()) {
                low.receiveBeam(BeamKind.CONDENSED, 9_000L, down, low.getBlockPos().north(5));
            }
        });
        helper.startSequence()
                .thenIdle(20)
                .thenExecute(() -> {
                    BeamPath path = condenser.path();
                    helper.assertTrue(path != null && path.end() == BeamEnd.RECEIVED && low.getBlockPos().equals(path.target()),
                            "the mirror must take the beam: " + path);
                    helper.assertTrue(low.status() == MachineStatus.BEAM_PASSING && high.status() == MachineStatus.BEAM_PASSING,
                            "status: " + low.status() + " and " + high.status());
                    helper.assertTrue(low.getBlockState().getValue(MachineBlock.ACTIVE), "the mirror must look switched on");
                    expect(helper, "photons taken in", low.menuValue(EntangledMirrorBlockEntity.INPUT), 9_000L);
                    expect(helper, "photons sent out", high.emittedFlux(), 8_550L);
                    expect(helper, "photons sent back", low.emittedFlux(), 0L);
                    helper.assertTrue(high.beamKind() == BeamKind.CONDENSED, "a condensed beam must stay one");
                    near(helper, "range of the beam", high.emissionRange(), condenser.emissionRange());
                    nearPoint(helper, "direction of the beam", high.emissionDirection(), new Vec3(0, 1, 0));
                    nearPoint(helper, "start of the beam", high.path().points().getFirst(), high.planePoint());
                    expect(helper, "where the other mirror is", low.menuValue(EntangledMirrorBlockEntity.LINK), EntangledMirrorBlockEntity.LINK_HERE);
                    expect(helper, "height of the other mirror", low.menuValue(EntangledMirrorBlockEntity.LINK_Y), high.getBlockPos().getY());
                    expectAdvancement(helper, owner, "spooky_action", false, "with light going one way only");
                    back.set(true);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    expect(helper, "photons sent out, both ways", high.emittedFlux(), 8_550L);
                    expect(helper, "photons sent back, both ways", low.emittedFlux(), 950L);
                    helper.assertTrue(low.beamKind() == BeamKind.WEAK, "a weak beam must stay one");
                    expectAdvancement(helper, owner, "spooky_action", true, "with light going both ways");
                    helper.getLevel().getServer().getPlayerList().remove(owner);
                    back.set(false);
                    second.set(true);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(low.status() == MachineStatus.TOO_MANY_BEAMS, "status with two beams: " + low.status());
                    expect(helper, "photons sent out of two beams", high.emittedFlux(), 0L);
                    clear(helper, above);
                    clearEntangled(helper, ENTANGLED_LOW, ENTANGLED_HIGH);
                })
                .thenSucceed();
    }

    /**
     * Only two mirrors with the two crystals of a pair are connected. Any other mirror is a wall, for which nobody pays:
     * a Releaser keeps its photons. A mirror that is broken drops its crystal and is forgotten.
     */
    private static void entangledLinks(GameTestHelper helper) {
        BlockPos above = ENTANGLED_LOW.above(4);
        BlockPos third = ENTANGLED_HIGH.above(4);
        Vec3 up = new Vec3(0, 1, 0);
        ItemStack pair = newPair();
        EntangledMirrorBlockEntity low = entangledAt(helper, ENTANGLED_LOW, up, ItemStack.EMPTY);
        PhotonReleaserBlockEntity releaser = releaserAt(helper, above, Direction.DOWN);
        pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        long full = releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS);
        helper.assertTrue(full > 0, "the Releaser needs photons");
        Runnable keeps = () -> {
            helper.assertTrue(releaser.status() == MachineStatus.NO_RECEIVER, "status of the Releaser: " + releaser.status());
            expect(helper, "photons in the Releaser", releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS), full);
        };
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(low.status() == MachineStatus.NO_CRYSTAL, "without a crystal: " + low.status());
                    keeps.run();
                    low.setCrystal(pair.copyWithCount(1));
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(low.status() == MachineStatus.NO_TWIN, "with one crystal: " + low.status());
                    keeps.run();
                    entangledAt(helper, ENTANGLED_HIGH, up, newPair());
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(low.status() == MachineStatus.NO_TWIN, "with crystals of two pairs: " + low.status());
                    keeps.run();
                    helper.getBlockEntity(ENTANGLED_HIGH, EntangledMirrorBlockEntity.class).setCrystal(pair.copyWithCount(1));
                })
                .thenWaitUntil(() -> {
                    helper.assertTrue(helper.getBlockEntity(ENTANGLED_HIGH, EntangledMirrorBlockEntity.class).emittedFlux() > 0L, "the light must pass");
                    helper.assertTrue(releaser.menuValue(PhotonReleaserBlockEntity.PHOTONS) < full, "the light must be paid for");
                })
                .thenExecute(() -> entangledAt(helper, third, up, pair))
                .thenIdle(5)
                .thenExecute(() -> {
                    for (BlockPos pos : List.of(ENTANGLED_LOW, ENTANGLED_HIGH, third)) {
                        EntangledMirrorBlockEntity mirror = helper.getBlockEntity(pos, EntangledMirrorBlockEntity.class);
                        helper.assertTrue(mirror.status() == MachineStatus.TOO_MANY_TWINS, "one of three: " + mirror.status());
                        expect(helper, "photons sent out by one of three", mirror.emittedFlux(), 0L);
                    }
                    clear(helper, third);
                })
                .thenIdle(5)
                .thenExecute(() -> {
                    helper.assertTrue(low.isLinked(), "after the third one was broken: " + low.status());
                    List<ItemEntity> dropped = crystalsAround(helper, third);
                    expect(helper, "crystals dropped", dropped.size(), 1);
                    helper.assertTrue(ItemStack.isSameItemSameComponents(dropped.getFirst().getItem(), pair), "the crystal must still belong to its pair");
                    dropped.forEach(Entity::discard);
                    clear(helper, above);
                    clearEntangled(helper, ENTANGLED_LOW, ENTANGLED_HIGH);
                })
                .thenSucceed();
    }

    /** Crystals from nowhere become a pair in the inventory; they go into a mirror and out again, or along with it. */
    private static void entangledCrystal(GameTestHelper helper) {
        ServerLevel level = helper.getLevel();
        BlockPos pos = helper.absolutePos(BlockPos.ZERO);
        BlockHitResult hit = new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false);
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        ItemStack crystals = new ItemStack(ModItems.ENTANGLED_PHOTON_CRYSTAL.get(), EntangledCrystalItem.PAIR);
        crystals.getItem().inventoryTick(crystals, level, player, null);
        UUID pair = EntangledCrystalItem.pairOf(crystals);
        helper.assertTrue(pair != null, "crystals in an inventory must belong to a pair");
        crystals.getItem().inventoryTick(crystals, level, player, null);
        helper.assertTrue(pair.equals(EntangledCrystalItem.pairOf(crystals)), "they must stay with their pair");
        helper.assertFalse(ItemStack.isSameItemSameComponents(crystals, newPair()), "crystals of different pairs must not stack");

        helper.setBlock(BlockPos.ZERO, ModBlocks.ENTANGLED_MIRROR.get());
        EntangledMirrorBlockEntity mirror = helper.getBlockEntity(BlockPos.ZERO, EntangledMirrorBlockEntity.class);
        player.setItemInHand(InteractionHand.MAIN_HAND, crystals);
        level.getBlockState(pos).useItemOn(crystals, level, player, InteractionHand.MAIN_HAND, hit);
        expect(helper, "crystals left in the hand", player.getMainHandItem().getCount(), 1);
        helper.assertTrue(pair.equals(EntangledCrystalItem.pairOf(mirror.crystal())), "the crystal must be in the mirror");
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        player.setShiftKeyDown(true);
        level.getBlockState(pos).useWithoutItem(level, player, hit);
        helper.assertTrue(mirror.crystal().isEmpty(), "the crystal must be out again");
        expect(helper, "crystals in the inventory", player.getInventory().countItem(ModItems.ENTANGLED_PHOTON_CRYSTAL.get()), 1);

        mirror.setCrystal(crystals.copyWithCount(1));
        WrenchActions.use(level, pos, player);
        helper.assertTrue(level.getBlockState(pos).isAir(), "the wrench must pick the mirror up");
        helper.assertTrue(crystalsAround(helper, BlockPos.ZERO).isEmpty(), "the crystal must not fall out");
        ItemStack packed = player.getInventory().getNonEquipmentItems().stream()
                .filter(stack -> stack.is(ModItems.ENTANGLED_MIRROR.get())).findFirst().orElse(ItemStack.EMPTY);
        helper.setBlock(BlockPos.ZERO, ModBlocks.ENTANGLED_MIRROR.get());
        BlockItem.updateCustomBlockEntityTag(level, player, pos, packed);
        EntangledMirrorBlockEntity again = helper.getBlockEntity(BlockPos.ZERO, EntangledMirrorBlockEntity.class);
        helper.assertTrue(pair.equals(EntangledCrystalItem.pairOf(again.crystal())), "the crystal must come back with the mirror");
        again.clearContent();
        helper.succeed();
    }

    /** An ingot alone just lies where two condensed beams annihilate; with an Ender Pearl, one of each becomes a pair. */
    private static void entangledCrystalBirth(GameTestHelper helper) {
        BlockPos crossing = new BlockPos(0, 40, 0);
        BlockPos west = crossing.west(3);
        BlockPos north = crossing.north(3);
        PhotonCondenserBlockEntity east = crossingBeam(helper, west, Direction.EAST);
        crossingBeam(helper, north, Direction.SOUTH);
        ItemEntity ingots = floating(helper, crossing, new ItemStack(ModItems.PHOTONIUM_INGOT.get(), 3));
        List<ItemEntity> pearls = new ArrayList<>();
        helper.startSequence()
                .thenIdle(2 * PhotonConfig.BEAM_CROSSING_INTERVAL.getAsInt() + 10)
                .thenExecute(() -> {
                    helper.assertTrue(east.path() != null && east.path().end() == BeamEnd.CROSSED, "the beams must annihilate: " + east.path());
                    expect(helper, "ingots without a pearl", ingots.getItem().getCount(), 3);
                    helper.assertTrue(crystalsAround(helper, crossing).isEmpty(), "there must be no crystals without a pearl");
                    pearls.add(floating(helper, crossing, new ItemStack(Items.ENDER_PEARL)));
                })
                .thenWaitUntil(() -> helper.assertFalse(crystalsAround(helper, crossing).isEmpty(), "no crystals yet"))
                .thenExecute(() -> {
                    List<ItemEntity> crystals = crystalsAround(helper, crossing);
                    expect(helper, "stacks of crystals", crystals.size(), 1);
                    expect(helper, "crystals", crystals.getFirst().getItem().getCount(), 2);
                    helper.assertTrue(EntangledCrystalItem.pairOf(crystals.getFirst().getItem()) != null, "the crystals must be a pair");
                    expect(helper, "ingots left", ingots.getItem().getCount(), 2);
                    helper.assertFalse(pearls.getFirst().isAlive(), "the pearl must be used up");
                    crystals.forEach(Entity::discard);
                    ingots.discard();
                    clear(helper, west);
                    clear(helper, north);
                })
                .thenSucceed();
    }

    /** A Condenser that always has light, for a beam that way. */
    private static PhotonCondenserBlockEntity crossingBeam(GameTestHelper helper, BlockPos pos, Direction way) {
        helper.setBlock(pos, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, way));
        PhotonCondenserBlockEntity condenser = helper.getBlockEntity(pos, PhotonCondenserBlockEntity.class);
        BlockPos source = condenser.getBlockPos().relative(way.getOpposite(), 5);
        helper.onEachTick(() -> condenser.receiveBeam(BeamKind.WEAK, 10_000L, Vec3.atLowerCornerOf(way.getUnitVec3i()), source));
        return condenser;
    }

    private static ItemEntity floating(GameTestHelper helper, BlockPos pos, ItemStack stack) {
        Vec3 at = helper.absoluteVec(Vec3.atCenterOf(pos));
        ItemEntity item = new ItemEntity(helper.getLevel(), at.x, at.y, at.z, stack);
        item.setNoGravity(true);
        item.setDeltaMovement(Vec3.ZERO);
        helper.getLevel().addFreshEntity(item);
        return item;
    }

    /** A beam goes to another dimension for as long as the mirror there is loaded, and the mirror here does not keep it loaded. */
    private static void entangledDimensions(GameTestHelper helper) {
        ServerLevel nether = helper.getLevel().getServer().getLevel(Level.NETHER);
        helper.assertTrue(nether != null, "this test needs a Nether");
        ItemStack pair = newPair();
        EntangledMirrorBlockEntity here = entangledAt(helper, BlockPos.ZERO, new Vec3(0, 1, 0), pair);
        BlockPos there = here.getBlockPos().atY(100);
        keepRunning(nether, there, true);
        nether.setBlock(there, ModBlocks.ENTANGLED_MIRROR.get().defaultBlockState(), Block.UPDATE_ALL);
        EntangledMirrorBlockEntity twin = (EntangledMirrorBlockEntity) nether.getBlockEntity(there);
        twin.setCrystal(pair.copyWithCount(1));
        helper.onEachTick(() -> here.receiveBeam(BeamKind.CONDENSED, 1_000L, new Vec3(0, -1, 0), here.getBlockPos().above(5)));
        helper.startSequence()
                .thenWaitUntil(() -> expect(helper, "photons sent out in the Nether", twin.emittedFlux(), 950L))
                .thenExecute(() -> {
                    helper.assertTrue(here.status() == MachineStatus.BEAM_PASSING, "status here: " + here.status());
                    expect(helper, "where the other mirror is", here.menuValue(EntangledMirrorBlockEntity.LINK), EntangledMirrorBlockEntity.LINK_OTHER_DIMENSION);
                    keepRunning(nether, there, false);
                })
                .thenWaitUntil(() -> helper.assertTrue(here.status() == MachineStatus.TWIN_ASLEEP, "with nothing loaded there: " + here.status()))
                .thenWaitUntil(() -> helper.assertFalse(nether.isLoaded(there), "nobody needs the chunk in the Nether any more"))
                .thenExecute(() -> {
                    helper.assertFalse(here.isLinked(), "no light may go where nothing runs");
                    ((EntangledMirrorBlockEntity) nether.getBlockEntity(there)).clearContent();
                    nether.setBlock(there, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                })
                .thenWaitUntil(() -> helper.assertTrue(here.status() == MachineStatus.NO_TWIN, "with no mirror there: " + here.status()))
                .thenExecute(here::clearContent)
                .thenSucceed();
    }

    /**
     * Riders get off at a mirror that takes the beam, and on at one that sends it out, but nobody goes through a pair. The
     * mirror here does both; so riders may change there, but only on a platform.
     */
    private static void entangledRider(GameTestHelper helper) {
        BeamNetwork network = new BeamNetwork();
        network.see(new BeamNetwork.Beam(farPost(0).west(5), farBeam(farPost(0).west(5), farPost(0)), 4_000L, false));
        network.see(new BeamNetwork.Beam(farPost(0), farBeam(farPost(0), farPost(1)), 3_600L, true));
        network.see(new BeamNetwork.Beam(farPost(1), farBeam(farPost(1), farPost(2)), 3_420L, false, true));
        network.see(new BeamNetwork.Beam(farPost(2), farBeam(farPost(2), farPost(3)), 3_078L, true));
        BlockPos start = farPost(0).south(2);
        BlockPos mirror = farPost(1).south(2);
        BlockPos end = farPost(2).south(2);
        List.of(start, mirror, end).forEach(platform -> network.see(platform, ""));
        BeamNetwork restarted = BeamNetwork.CODEC.parse(NbtOps.INSTANCE, BeamNetwork.CODEC.encodeStart(NbtOps.INSTANCE, network).getOrThrow()).getOrThrow();
        for (BeamNetwork line : List.of(network, restarted)) {
            helper.assertTrue(RiderRoute.ahead(line, start).stream().map(RiderRoute::to).toList().equals(List.of(mirror, end)), "riders can change at the mirror");
            helper.assertTrue(RiderRoute.ahead(line, mirror).stream().map(RiderRoute::to).toList().equals(List.of(end)), "a line starts at the mirror");
            line.forget(mirror);
            helper.assertTrue(RiderRoute.ahead(line, start).isEmpty(), "without a platform there the mirror is the end of the line");
        }
        helper.succeed();
    }

    // ---- tools and integrations ---------------------------------------------------------------------------------------------

    /** The Mirror that the Detector test aims, above everything the other tests build. */
    private static final BlockPos AIMED_MIRROR = new BlockPos(0, 60, 0);

    /**
     * The Photon Detector turns a Mirror so that the beam of any machine that sends one gets to any machine that takes
     * one. Where that cannot work nothing turns.
     */
    private static void detectorAiming(GameTestHelper helper) {
        BlockPos source = AIMED_MIRROR.west(3);
        BlockPos target = AIMED_MIRROR.south(5);
        BlockPos above = AIMED_MIRROR.above(4);
        BlockPos beside = AIMED_MIRROR.south(2);
        ItemStack pair = newPair();
        Vec3 north = new Vec3(0, 0, -1);
        Vec3 up = new Vec3(0, 1, 0);
        helper.setBlock(AIMED_MIRROR, ModBlocks.MIRROR.get());
        helper.setBlock(target, ModBlocks.PHOTON_LIQUEFIER.get());
        helper.setBlock(above, ModBlocks.PHOTON_LIQUEFIER.get());
        releaserAt(helper, source, Direction.EAST);
        expectAimed(helper, source, target, "Releaser to Liquefier");
        expectNotAimed(helper, source, above, "to the bottom of a Liquefier");
        releaserAt(helper, source, Direction.UP);
        expectNotAimed(helper, source, target, "from a Releaser that shoots past the Mirror");
        projectorAt(helper, source, Direction.EAST);
        helper.assertTrue(aim(helper, AIMED_MIRROR, source, target), "a Projector can be the source");
        expectRoadTo(helper, source, target, 1, "picked as the source");
        projectorAt(helper, source, Direction.NORTH);
        expectNotAimed(helper, source, target, "from a Projector that points past the Mirror");
        clear(helper, above);

        EntangledMirrorBlockEntity exit = entangledAt(helper, source, up, pair);
        EntangledMirrorBlockEntity entrance = entangledAt(helper, target, north, pair);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(entrance.isLinked(), "the two mirrors must be connected: " + entrance.status());
                    expectAimed(helper, source, target, "Entangled Mirror to Entangled Mirror");
                    nearPoint(helper, "front of the Entangled Mirror the beam comes from", exit.normal(), new Vec3(1, 0, 0));
                    entrance.setAngles(entrance.anglesFor(north.reverse()));
                    exit.setAngles(exit.anglesFor(up));
                    expectNotAimed(helper, source, target, "to the back of an Entangled Mirror");
                    nearPoint(helper, "front of the Entangled Mirror after that", exit.normal(), up);
                    clearEntangled(helper, source, target);

                    releaserAt(helper, source, Direction.EAST);
                    riderAt(helper, target);
                    expectAimed(helper, source, target, "Releaser to Photon Rider");
                    clear(helper, target);
                    riderAt(helper, beside);
                    expectNotAimed(helper, source, beside, "to a Photon Rider right beside the Mirror");
                    clear(helper, beside);
                    clear(helper, source);
                    clear(helper, AIMED_MIRROR);
                })
                .thenSucceed();
    }

    /**
     * A sneak-use of the Photon Detector binds a machine that turns, and a use on another block then points it there. A
     * Mirror sends the beam there that hits it; when several do, the player first says which one.
     */
    private static void detectorPointing(GameTestHelper helper) {
        BlockPos machine = AIMED_MIRROR.below(10);
        BlockPos west = machine.west(4);
        BlockPos above = machine.above(4);
        BlockPos target = machine.south(5);
        BlockPos ahead = machine.east(5).above();
        BlockPos floor = target.below(2);
        ItemStack pair = newPair();
        helper.setBlock(target, ModBlocks.PHOTON_LIQUEFIER.get());
        helper.setBlock(ahead, ModBlocks.PHOTON_LIQUEFIER.get());

        helper.setBlock(machine, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.EAST));
        PhotonCondenserBlockEntity condenser = helper.getBlockEntity(machine, PhotonCondenserBlockEntity.class);
        helper.assertFalse(point(helper, machine, target), "a Condenser that cannot turn that far must stay bound");
        near(helper, "yaw of the Condenser after that", condenser.gimbal().yaw(), 0.0);
        helper.assertTrue(point(helper, machine, ahead), "the binding must be gone once the Condenser is aimed");
        expectBeamTo(helper, machine, ahead, 0, "from the Condenser");
        clear(helper, ahead);

        releaserAt(helper, west, Direction.EAST);
        helper.setBlock(machine, ModBlocks.OPTICAL_SHUTTER.get());
        OpticalShutterBlockEntity shutter = helper.getBlockEntity(machine, OpticalShutterBlockEntity.class);
        helper.assertTrue(point(helper, machine, target), "the binding must be gone once the Shutter is aimed");
        expectAxis(helper, shutter, Direction.Axis.Z, "pointed at a Liquefier");
        helper.assertTrue(point(helper, machine, west), "a Shutter can look at the machine its beam comes from");
        expectAxis(helper, shutter, Direction.Axis.X, "pointed at a Releaser");

        EntangledMirrorBlockEntity entangled = entangledAt(helper, machine, new Vec3(0, 1, 0), pair);
        helper.assertTrue(point(helper, machine, target), "the binding must be gone once the Entangled Mirror is aimed");
        helper.assertTrue(entangled.normal().z > 0.99, "front of the Entangled Mirror, to the Liquefier: " + entangled.normal());
        helper.assertTrue(point(helper, machine, west), "an Entangled Mirror can look at the machine its beam comes from");
        helper.assertTrue(entangled.normal().x < -0.99, "front of the Entangled Mirror, to the Releaser: " + entangled.normal());
        clearEntangled(helper, machine);

        helper.setBlock(machine, ModBlocks.MIRROR.get());
        expectMirrorStays(helper, machine, "without a beam", target);
        litCondenser(helper, west, Direction.EAST, () -> true);
        helper.startSequence()
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(point(helper, machine, target), "the binding must be gone once the Mirror is aimed");
                    expectBeamTo(helper, west, target, 1, "with one beam on the Mirror");
                    litCondenser(helper, above, Direction.DOWN, () -> true);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    expectMirrorStays(helper, machine, "with two beams and no source", target);
                    helper.assertTrue(point(helper, machine, above, target), "the binding must be gone once one of two beams is aimed");
                    expectBeamTo(helper, above, target, 1, "from above, with two beams on the Mirror");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(point(helper, machine, west, above, west, target), "the source can be changed before the target is picked");
                    expectBeamTo(helper, west, target, 1, "from the west, with two beams on the Mirror");
                    clear(helper, above);
                    helper.getBlockEntity(machine, MirrorBlockEntity.class).setAngles(new Angles(0.0, 0.0));
                    projectorAt(helper, west, Direction.EAST);
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    helper.assertTrue(point(helper, machine, target), "a road without anything to run on counts as a beam");
                    expectRoadTo(helper, west, target, 1, "that already goes to the Mirror");
                    clear(helper, target);
                    helper.setBlock(floor, Blocks.STONE);
                    helper.assertTrue(point(helper, machine, floor), "any block can be the target");
                    BeamPath road = expectRoadTo(helper, west, floor, 1, "to a plain block");
                    nearPoint(helper, "where the road ends", road.points().getLast(), topOf(helper.absolutePos(floor)));
                    helper.assertFalse(point(helper, machine, west), "the only source must not become the target");
                    expectRoadTo(helper, west, floor, 1, "after a use on its source");
                    helper.setBlock(target, ModBlocks.MIRROR.get());
                    helper.assertTrue(point(helper, machine, target), "the next Mirror can be the target");
                })
                .thenIdle(10)
                .thenExecute(() -> {
                    BlockPos end = floor.east(4);
                    helper.setBlock(end, Blocks.STONE);
                    helper.assertTrue(aim(helper, target, machine, end), "from Mirror to Mirror to a plain block");
                    BeamPath road = expectRoadTo(helper, west, end, 2, "over two Mirrors");
                    nearPoint(helper, "where the road over two Mirrors ends", road.points().getLast(), topOf(helper.absolutePos(end)));
                    for (BlockPos pos : List.of(west, floor, end, target, machine)) {
                        clear(helper, pos);
                    }
                })
                .thenSucceed();
    }

    /** Binds the machine with a sneak-use of a new Detector and then uses it on the others; whether it is unbound again. */
    private static boolean point(GameTestHelper helper, BlockPos machine, BlockPos... clicked) {
        Player player = detectorHolder(helper);
        player.setShiftKeyDown(true);
        detect(helper, player, machine);
        helper.assertFalse(unbound(player), "a sneak-use must bind the machine");
        player.setShiftKeyDown(false);
        for (BlockPos pos : clicked) {
            detect(helper, player, pos);
        }
        return unbound(player);
    }

    private static void expectMirrorStays(GameTestHelper helper, BlockPos pos, String when, BlockPos target) {
        MirrorBlockEntity mirror = helper.getBlockEntity(pos, MirrorBlockEntity.class);
        double yaw = mirror.gimbal().yaw();
        double pitch = mirror.gimbal().pitch();
        helper.assertFalse(point(helper, pos, target), "the Mirror must stay bound " + when);
        near(helper, "yaw of the Mirror " + when, mirror.gimbal().yaw(), yaw);
        near(helper, "pitch of the Mirror " + when, mirror.gimbal().pitch(), pitch);
    }

    private static Player detectorHolder(GameTestHelper helper) {
        Player player = helper.makeMockPlayer(GameType.SURVIVAL);
        player.setItemInHand(InteractionHand.MAIN_HAND, new ItemStack(ModItems.PHOTON_DETECTOR.get()));
        return player;
    }

    private static boolean unbound(Player player) {
        return !player.getMainHandItem().has(ModDataComponents.DETECTOR_LINK);
    }

    /** Binds the Mirror, picks the source and then the target with a new Detector; whether it is unbound again. */
    private static boolean aim(GameTestHelper helper, BlockPos mirror, BlockPos source, BlockPos target) {
        helper.getBlockEntity(mirror, MirrorBlockEntity.class).setAngles(new Angles(0.0, 0.0));
        Player player = detectorHolder(helper);
        detect(helper, player, mirror);
        detect(helper, player, source);
        player.setShiftKeyDown(true);
        detect(helper, player, target);
        return unbound(player);
    }

    /** Uses the Detector on the top of that block. */
    private static void detect(GameTestHelper helper, Player player, BlockPos pos) {
        BlockPos at = helper.absolutePos(pos);
        BlockHitResult hit = new BlockHitResult(topOf(at), Direction.UP, at, false);
        player.getMainHandItem().useOn(new UseOnContext(player, InteractionHand.MAIN_HAND, hit));
    }

    private static Vec3 topOf(BlockPos pos) {
        return Vec3.atCenterOf(pos).relative(Direction.UP, 0.5);
    }

    private static void expectAimed(GameTestHelper helper, BlockPos source, BlockPos target, String what) {
        helper.assertTrue(aim(helper, AIMED_MIRROR, source, target), "the binding must be gone after aiming " + what);
        expectBeamTo(helper, source, target, 1, what);
    }

    /** Checked with the beam itself: it must end in the target. */
    private static void expectBeamTo(GameTestHelper helper, BlockPos source, BlockPos target, int reflections, String what) {
        BeamEmitterBlockEntity sender = helper.getBlockEntity(source, BeamEmitterBlockEntity.class);
        BeamPath path = BeamTracer.trace(helper.getLevel(), sender.getBlockPos(), sender.emissionOrigin(), sender.emissionDirection(), 16.0);
        helper.assertTrue(path.end() == BeamEnd.RECEIVED && helper.absolutePos(target).equals(path.target()), what + ": " + path);
        expect(helper, "reflections, " + what, path.mirrors().size(), reflections);
    }

    /** The same for the way of a road. */
    private static BeamPath expectRoadTo(GameTestHelper helper, BlockPos source, BlockPos target, int reflections, String what) {
        HardLightProjectorBlockEntity projector = helper.getBlockEntity(source, HardLightProjectorBlockEntity.class);
        BeamPath path = BeamTracer.trace(helper.getLevel(), projector.getBlockPos(), projector.roadOrigin(), projector.roadDirection(), 16.0);
        helper.assertTrue(helper.absolutePos(target).equals(path.target()) && path.mirrors().size() == reflections, "road from a Projector " + what + ": " + path);
        return path;
    }

    private static void projectorAt(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.HARD_LIGHT_PROJECTOR.get().defaultBlockState().setValue(HardLightProjectorBlock.FACING, facing));
    }

    private static void expectNotAimed(GameTestHelper helper, BlockPos source, BlockPos target, String what) {
        helper.assertFalse(aim(helper, AIMED_MIRROR, source, target), "the Mirror must stay bound after aiming " + what);
        MirrorBlockEntity mirror = helper.getBlockEntity(AIMED_MIRROR, MirrorBlockEntity.class);
        near(helper, "yaw after aiming " + what, mirror.gimbal().yaw(), 0.0);
        near(helper, "pitch after aiming " + what, mirror.gimbal().pitch(), 0.0);
    }

    /**
     * The Photon Analyzer follows the light all the way up: from the chamber through a Condenser and a pair of Entangled
     * Mirrors to a Releaser and the Liquefier behind it, with the Optical Shutter on the way.
     */
    private static void analyzerSystem(GameTestHelper helper) {
        BlockPos chamber = new BlockPos(0, 71, 0);
        BlockPos analyzerPos = chamber.east(3);
        BlockPos condenser = chamber.above(5);
        BlockPos exit = condenser.above(3);
        BlockPos entrance = exit.above(4);
        BlockPos shutterPos = entrance.above(3);
        BlockPos releaserPos = shutterPos.above(3);
        BlockPos liquefier = releaserPos.above();
        BlockPos signal = shutterPos.east();
        Vec3 up = new Vec3(0, 1, 0);
        ItemStack pair = newPair();
        helper.setBlock(chamber, ModBlocks.COLLISION_CHAMBER.get());
        helper.setBlock(condenser, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.DOWN));
        entangledAt(helper, exit, up.reverse(), pair);
        entangledAt(helper, entrance, up, pair);
        helper.setBlock(shutterPos, ModBlocks.OPTICAL_SHUTTER.get());
        helper.getBlockEntity(shutterPos, OpticalShutterBlockEntity.class).aimAlong(up);
        helper.setBlock(signal, Blocks.REDSTONE_BLOCK);
        PhotonReleaserBlockEntity releaser = releaserAt(helper, releaserPos, Direction.DOWN);
        releaser.limitOutput(1_000L);
        pipe(releaser.input(), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        helper.setBlock(liquefier, ModBlocks.PHOTON_LIQUEFIER.get());
        helper.setBlock(analyzerPos, ModBlocks.PHOTON_ANALYZER.get());
        PhotonAnalyzerBlockEntity analyzer = helper.getBlockEntity(analyzerPos, PhotonAnalyzerBlockEntity.class);
        analyzer.setLink(GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(chamber)));
        ServerPlayer player = joinPlayer(helper);
        helper.startSequence()
                .thenIdle(40)
                .thenExecute(() -> {
                    Set<BlockPos> machines = machinesIn(helper.getLevel(), snapshot(helper, player, analyzer, null));
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    Map<String, BlockPos> parts = Map.of("chamber", chamber, "Condenser", condenser, "Entangled Mirror at the exit", exit,
                            "Entangled Mirror at the entrance", entrance, "Shutter", shutterPos, "Releaser", releaserPos, "Liquefier", liquefier);
                    parts.forEach((name, pos) -> helper.assertTrue(machines.contains(helper.absolutePos(pos)), "missing in the view: " + name));
                    expect(helper, "machines in the view", machines.size(), parts.size());
                    clearEntangled(helper, exit, entrance);
                    for (BlockPos pos : List.of(analyzerPos, signal, liquefier, releaserPos, shutterPos, condenser, chamber)) {
                        clear(helper, pos);
                    }
                })
                .thenSucceed();
    }

    /**
     * The other half of a pair moves one block further away: up to 150 blocks both halves share a view, beyond that the part
     * behind the other one has a tab of its own. What stood behind the old half leaves the view with it, still standing or not.
     */
    private static void analyzerTabs(GameTestHelper helper) {
        BlockPos chamber = new BlockPos(0, 71, 0);
        BlockPos exit = chamber.above(5);
        BlockPos near = exit.above(150);
        BlockPos far = near.above();
        BlockPos source = far.above(4);
        Vec3 up = new Vec3(0, 1, 0);
        ItemStack pair = newPair();
        PhotonAnalyzerBlockEntity analyzer = analyzedChamber(helper, chamber);
        entangledAt(helper, exit, up.reverse(), pair);
        EntangledMirrorBlockEntity old = entangledAt(helper, near, up, pair);
        litCondenser(helper, source, Direction.DOWN, () -> true);
        ServerPlayer player = joinPlayer(helper);
        ResourceKey<Level> here = helper.getLevel().dimension();
        GlobalPos farRoot = GlobalPos.of(here, helper.absolutePos(far));
        helper.startSequence()
                .thenWaitUntil(() -> {
                    AnalyzerNetwork.Result all = snapshot(helper, player, analyzer, null);
                    expect(helper, "tabs with both halves near", all.payload().tabs().size(), 1);
                    expectMachines(helper, "with both halves near", all, chamber, exit, near, source);
                })
                .thenExecute(() -> {
                    old.clearContent();
                    entangledAt(helper, far, up, pair);
                })
                .thenWaitUntil(() -> {
                    AnalyzerNetwork.Result own = snapshot(helper, player, analyzer, null);
                    expect(helper, "tabs with the other half far away", own.payload().tabs().size(), 2);
                    expectMachines(helper, "in the chamber's tab", own, chamber, exit);
                    AnalyzerSnapshotPayload.Tab tab = own.payload().tabs().getLast();
                    helper.assertTrue(tab.equals(new AnalyzerSnapshotPayload.Tab(farRoot, GlobalPos.of(here, helper.absolutePos(exit)), 0,
                            MachineStatus.BEAM_PASSING.ordinal())), "the second tab: " + tab);
                    AnalyzerNetwork.Result part = snapshot(helper, player, analyzer, farRoot);
                    expect(helper, "number of the open tab", part.payload().open(), 1);
                    expectMachines(helper, "in the far tab", part, far, source);
                })
                .thenExecute(() -> {
                    HolderLookup.Provider registries = helper.getLevel().registryAccess();
                    PhotonAnalyzerBlockEntity copy = new PhotonAnalyzerBlockEntity(analyzer.getBlockPos(), analyzer.getBlockState());
                    copy.loadCustomOnly(TagValueInput.create(ProblemReporter.DISCARDING, registries, analyzer.saveCustomOnly(registries)));
                    expect(helper, "remembered sections", analyzer.sections().size(), 2);
                    helper.assertTrue(copy.sections().equals(analyzer.sections()), "after loading it remembers " + copy.sections());
                    helper.getBlockEntity(far, EntangledMirrorBlockEntity.class).clearContent();
                    AnalyzerNetwork.Result parted = snapshot(helper, player, analyzer, farRoot);
                    expect(helper, "tabs with the pair parted", parted.payload().tabs().size(), 1);
                    expectMachines(helper, "with the pair parted", parted, chamber, exit);
                    expect(helper, "remembered sections with the pair parted", analyzer.sections().size(), 1);

                    helper.getLevel().getServer().getPlayerList().remove(player);
                    clearEntangled(helper, exit, near, far);
                    for (BlockPos pos : List.of(chamber.east(3), source, chamber)) {
                        clear(helper, pos);
                    }
                })
                .thenSucceed();
    }

    /**
     * The other half of a pair is in the End: its part of the system has a tab of its own, whose machines can be adjusted from
     * here. While nothing runs there the tab stays, and the analyzer still knows what belongs in it.
     */
    private static void analyzerDimensions(GameTestHelper helper) {
        ServerLevel end = helper.getLevel().getServer().getLevel(Level.END);
        helper.assertTrue(end != null, "this test needs an End");
        BlockPos chamber = new BlockPos(0, 71, 0);
        BlockPos exit = chamber.above(5);
        Vec3 up = new Vec3(0, 1, 0);
        ItemStack pair = newPair();
        PhotonAnalyzerBlockEntity analyzer = analyzedChamber(helper, chamber);
        entangledAt(helper, exit, up.reverse(), pair);
        BlockPos there = helper.absolutePos(exit).atY(200);
        BlockPos source = there.above(5);
        keepRunning(end, there, true);
        end.setBlock(there, ModBlocks.ENTANGLED_MIRROR.get().defaultBlockState(), Block.UPDATE_ALL);
        EntangledMirrorBlockEntity twin = (EntangledMirrorBlockEntity) end.getBlockEntity(there);
        twin.setAngles(twin.anglesFor(up));
        twin.setCrystal(pair.copyWithCount(1));
        end.setBlock(source, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, Direction.DOWN), Block.UPDATE_ALL);
        PhotonCondenserBlockEntity condenser = (PhotonCondenserBlockEntity) end.getBlockEntity(source);
        helper.onEachTick(() -> condenser.receiveBeam(BeamKind.WEAK, 10_000L, up.reverse(), source.above(5)));
        ServerPlayer player = joinPlayer(helper);
        GlobalPos root = GlobalPos.of(Level.END, there);
        helper.startSequence()
                .thenWaitUntil(() -> {
                    AnalyzerNetwork.Result part = snapshot(helper, player, analyzer, root);
                    expect(helper, "tabs", part.payload().tabs().size(), 2);
                    helper.assertTrue(part.payload().tab().root().equals(root), "the open tab: " + part.payload().tab());
                    helper.assertTrue(part.machines().equals(Set.of(root, GlobalPos.of(Level.END, source))), "in the End: " + part.machines());
                    helper.assertFalse(part.payload().beams().isEmpty(), "the beam in the End must be there");
                })
                .thenExecute(() -> {
                    AnalyzerSnapshotPayload sent = snapshot(helper, player, analyzer, root).payload();
                    RegistryFriendlyByteBuf buf = new RegistryFriendlyByteBuf(Unpooled.buffer(), helper.getLevel().registryAccess(), ConnectionType.NEOFORGE);
                    AnalyzerSnapshotPayload.STREAM_CODEC.encode(buf, sent);
                    AnalyzerSnapshotPayload received = AnalyzerSnapshotPayload.STREAM_CODEC.decode(buf);
                    expect(helper, "bytes left over", buf.readableBytes(), 0);
                    helper.assertTrue(received.tabs().equals(sent.tabs()) && received.open() == sent.open(), "tabs received: " + received.tabs());
                    helper.assertTrue(received.beams().equals(sent.beams()), "beams received: " + received.beams());

                    PhotonAnalyzerMenu menu = new PhotonAnalyzerMenu(0, player.getInventory(), analyzer);
                    menu.open(root);
                    menu.broadcastChanges();
                    double yaw = twin.gimbal().yaw();
                    double pitch = twin.gimbal().pitch();
                    Angles wanted = twin.anglesFor(new Vec3(1, 1, 0).normalize());
                    MachineSettings settings = new MachineSettings(twin.getBlockState(), wanted, -1);
                    menu.act(player, root, PhotonAnalyzerMenu.PREVIEW, settings);
                    near(helper, "yaw while it is only a preview", twin.gimbal().yaw(), yaw);
                    near(helper, "pitch while it is only a preview", twin.gimbal().pitch(), pitch);
                    menu.act(player, root, PhotonAnalyzerMenu.SAVE, settings);
                    nearPoint(helper, "front of the mirror in the End once saved", twin.normal(), new Vec3(1, 1, 0).normalize());
                    twin.setAngles(twin.anglesFor(up));
                    keepRunning(end, there, false);
                })
                .thenWaitUntil(() -> {
                    AnalyzerNetwork.Result part = snapshot(helper, player, analyzer, root);
                    expect(helper, "tabs with nothing loaded there", part.payload().tabs().size(), 2);
                    expect(helper, "status of that tab", part.payload().tab().status(), MachineStatus.TWIN_ASLEEP.ordinal());
                    helper.assertTrue(part.machines().isEmpty(), "nothing is to be seen there: " + part.machines());
                })
                .thenExecute(() -> {
                    helper.assertTrue(analyzer.sections().getLast().machines().equals(List.of(source)), "still known: " + analyzer.sections());
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    ((EntangledMirrorBlockEntity) end.getBlockEntity(there)).clearContent();
                    end.setBlock(there, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    end.setBlock(source, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
                    clearEntangled(helper, exit);
                    clear(helper, chamber.east(3));
                    clear(helper, chamber);
                })
                .thenSucceed();
    }

    /** A Collision Chamber with a Photon Analyzer linked to it three blocks to the east. */
    private static PhotonAnalyzerBlockEntity analyzedChamber(GameTestHelper helper, BlockPos chamber) {
        helper.setBlock(chamber, ModBlocks.COLLISION_CHAMBER.get());
        helper.setBlock(chamber.east(3), ModBlocks.PHOTON_ANALYZER.get());
        PhotonAnalyzerBlockEntity analyzer = helper.getBlockEntity(chamber.east(3), PhotonAnalyzerBlockEntity.class);
        analyzer.setLink(GlobalPos.of(helper.getLevel().dimension(), helper.absolutePos(chamber)));
        return analyzer;
    }

    /** What the player would see with the tab of that root open; null for the chamber's. */
    private static AnalyzerNetwork.Result snapshot(GameTestHelper helper, ServerPlayer player, PhotonAnalyzerBlockEntity analyzer, @Nullable GlobalPos root) {
        return AnalyzerNetwork.collect(helper.getLevel(), player, 0, analyzer, root, null);
    }

    private static Set<BlockPos> machinesIn(ServerLevel level, AnalyzerNetwork.Result snapshot) {
        return snapshot.machines().stream().filter(machine -> machine.dimension().equals(level.dimension())).map(GlobalPos::pos)
                .collect(Collectors.toSet());
    }

    /** Exactly these machines are to be seen in the open tab. */
    private static void expectMachines(GameTestHelper helper, String when, AnalyzerNetwork.Result snapshot, BlockPos... machines) {
        Set<BlockPos> expected = Arrays.stream(machines).map(helper::absolutePos).collect(Collectors.toSet());
        Set<BlockPos> seen = machinesIn(helper.getLevel(), snapshot);
        helper.assertTrue(seen.equals(expected), "machines " + when + ": expected " + expected + ", got " + seen);
    }

    /** Keeps the chunk there running, or lets go of it. A test server does not wait for terrain, so the chunks around it are made first. */
    private static void keepRunning(ServerLevel level, BlockPos pos, boolean running) {
        int chunkX = SectionPos.blockToSectionCoord(pos.getX());
        int chunkZ = SectionPos.blockToSectionCoord(pos.getZ());
        for (int x = -2; running && x <= 2; x++) {
            for (int z = -2; z <= 2; z++) {
                level.getChunk(chunkX + x, chunkZ + z);
            }
        }
        level.setChunkForced(chunkX, chunkZ, running);
    }

    /** Every machine and tool can be made. Fails when {@code runData} was not run after a recipe changed. */
    private static void machineRecipes(GameTestHelper helper) {
        for (String item : List.of("photon_collector", "photon_condenser", "mirror", "collision_chamber", "photon_activator", "photon_analyzer",
                "photon_liquefier", "photon_releaser", "optical_shutter", "hard_light_projector", "photon_rider", "photon_rider_controller",
                "entangled_mirror", "photon_detector", "wrench")) {
            helper.assertTrue(helper.getLevel().getServer().getRecipeManager()
                    .byKey(ResourceKey.create(Registries.RECIPE, Photonfluxion.id(item))).isPresent(), "no recipe for " + item);
        }
        helper.succeed();
    }

    /**
     * The advancement tab starts with the first Photonium Ingot and has nothing in it that is no longer wanted, and the
     * advancements that no other test looks at come with what they ask for. Fails when {@code runData} was not run after a
     * change of them.
     */
    private static void advancementTab(GameTestHelper helper) {
        Set<String> names = helper.getLevel().getServer().getAdvancements().getAllAdvancements().stream()
                .map(advancement -> advancement.id().toString()).filter(id -> id.startsWith(ADVANCEMENTS))
                .map(id -> id.substring(ADVANCEMENTS.length())).collect(Collectors.toSet());
        Set<String> expected = Set.of("glow_up", "see_clearly", "catch_em_all", "mirror_mirror", "spooky_action", "under_pressure", "its_alive",
                "over_9000", "unlimited_power", "light_refreshment", "yellow_brick_road", "radiant_skin", "beam_me_up", "to_infinity",
                "remaining_eye", "dont_cross_the_streams", "gotta_go_fast");
        helper.assertTrue(names.equals(expected), "advancements in the tab: " + names);
        for (String name : names) {
            helper.assertTrue(advancement(helper, name).value().parent().isEmpty() == name.equals("glow_up"), "only the first one has no parent: " + name);
        }

        ServerPlayer player = joinPlayer(helper);
        HardLightProjectorBlockEntity projector = suppliedProjector(helper);
        projector.setOwner(player.getUUID());
        expectAdvancement(helper, player, "yellow_brick_road", false, "before the projector runs");

        expectAdvancement(helper, player, "radiant_skin", false, "before the bath");
        helper.setBlock(BlockPos.ZERO, ModBlocks.LIQUID_PHOTON.get());
        Vec3 bath = helper.absoluteVec(Vec3.atBottomCenterOf(BlockPos.ZERO));
        player.applyEffectsFromBlocks(bath, bath);
        expectAdvancement(helper, player, "radiant_skin", true, "in Liquid Photon");
        clear(helper, BlockPos.ZERO);

        ItemStack bucket = new ItemStack(ModItems.LIQUID_PHOTON_BUCKET.get());
        player.getInventory().add(bucket.copy());
        CriteriaTriggers.INVENTORY_CHANGED.trigger(player, player.getInventory(), bucket);
        expectAdvancement(helper, player, "light_refreshment", true, "with a bucket of it");

        ModTriggers.PHOTON_RIDE.get().trigger(player, 10_000.0);
        expectAdvancement(helper, player, "to_infinity", false, "after exactly 10,000 blocks");
        ModTriggers.PHOTON_RIDE.get().trigger(player, 10_000.5);
        expectAdvancement(helper, player, "to_infinity", true, "after more than 10,000 blocks");
        helper.startSequence()
                .thenIdle(15)
                .thenExecute(() -> {
                    expectAdvancement(helper, player, "yellow_brick_road", true, "while the projector runs");
                    helper.getLevel().getServer().getPlayerList().remove(player);
                    clear(helper, PROJECTOR);
                })
                .thenIdle(ROAD_TICKS)
                .thenExecute(() -> clear(helper, PROJECTOR.east(ROAD_LENGTH + 1)))
                .thenSucceed();
    }

    private static final String ADVANCEMENTS = Photonfluxion.MODID + ":main/";

    private static AdvancementHolder advancement(GameTestHelper helper, String name) {
        AdvancementHolder advancement = helper.getLevel().getServer().getAdvancements().get(Identifier.parse(ADVANCEMENTS + name));
        helper.assertTrue(advancement != null, "no advancement " + name + ", was runData run?");
        return advancement;
    }

    private static void expectAdvancement(GameTestHelper helper, ServerPlayer player, String name, boolean done, String when) {
        boolean is = player.getAdvancements().getOrStartProgress(advancement(helper, name)).isDone();
        helper.assertTrue(is == done, "advancement " + name + " " + when + ": expected " + done + ", got " + is);
    }

    /** Where the Entangled Mirror tests build: above what the tests beside them do. */
    private static final BlockPos ENTANGLED_LOW = new BlockPos(0, 20, 0);
    private static final BlockPos ENTANGLED_HIGH = new BlockPos(0, 30, 0);

    private static ItemStack newPair() {
        ItemStack pair = new ItemStack(ModItems.ENTANGLED_PHOTON_CRYSTAL.get(), EntangledCrystalItem.PAIR);
        pair.set(ModDataComponents.ENTANGLED_PAIR, UUID.randomUUID());
        return pair;
    }

    /** Places an Entangled Mirror that looks along {@code front}, with one of these crystals. */
    private static EntangledMirrorBlockEntity entangledAt(GameTestHelper helper, BlockPos pos, Vec3 front, ItemStack crystals) {
        helper.setBlock(pos, ModBlocks.ENTANGLED_MIRROR.get());
        EntangledMirrorBlockEntity mirror = helper.getBlockEntity(pos, EntangledMirrorBlockEntity.class);
        mirror.setAngles(mirror.anglesFor(front));
        mirror.setCrystal(crystals.copyWithCount(1));
        return mirror;
    }

    /** Takes these Entangled Mirrors away without their crystals falling out. */
    private static void clearEntangled(GameTestHelper helper, BlockPos... mirrors) {
        for (BlockPos pos : mirrors) {
            helper.getBlockEntity(pos, EntangledMirrorBlockEntity.class).clearContent();
            clear(helper, pos);
        }
    }

    /** The crystals lying there or falling down from there. */
    private static List<ItemEntity> crystalsAround(GameTestHelper helper, BlockPos pos) {
        return helper.getLevel().getEntitiesOfClass(ItemEntity.class, new AABB(helper.absolutePos(pos)).inflate(2.0, 60.0, 2.0),
                item -> item.getItem().is(ModItems.ENTANGLED_PHOTON_CRYSTAL.get()));
    }

    /** Where the Photon Rider tests build, high above everything else: a Condenser shining up through two platforms. */
    private static final BlockPos RIDER_CONDENSER = new BlockPos(0, 10, 0);
    private static final BlockPos RIDER_START = RIDER_CONDENSER.above();
    private static final BlockPos RIDER_END = RIDER_START.above(4);
    /** Enough ticks for a platform to notice what changed. */
    private static final int RIDER_TICKS = 15;
    /** Enough ticks for a ride between the two. */
    private static final int RIDE_TICKS = 60;

    /** That Condenser, shining for as long as {@code shining} says so. */
    private static PhotonCondenserBlockEntity riderBeam(GameTestHelper helper, BooleanSupplier shining) {
        return litCondenser(helper, RIDER_CONDENSER, Direction.UP, shining);
    }

    /** A Condenser with light from behind, for as long as {@code shining} says so. */
    private static PhotonCondenserBlockEntity litCondenser(GameTestHelper helper, BlockPos pos, Direction facing, BooleanSupplier shining) {
        helper.setBlock(pos, ModBlocks.PHOTON_CONDENSER.get().defaultBlockState().setValue(PhotonCondenserBlock.FACING, facing));
        PhotonCondenserBlockEntity condenser = helper.getBlockEntity(pos, PhotonCondenserBlockEntity.class);
        helper.onEachTick(() -> {
            if (shining.getAsBoolean()) {
                condenser.receiveBeam(BeamKind.WEAK, 10_000L, facing.getUnitVec3(), condenser.getBlockPos().relative(facing, -5));
            }
        });
        return condenser;
    }

    private static PhotonRiderBlockEntity riderAt(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, ModBlocks.PHOTON_RIDER.get());
        return helper.getBlockEntity(pos, PhotonRiderBlockEntity.class);
    }

    private static void clearRiders(GameTestHelper helper) {
        clear(helper, RIDER_CONDENSER);
        clear(helper, RIDER_START);
        clear(helper, RIDER_END);
    }

    /** The beam must end where it meets the upper platform. */
    private static void expectRiderBeam(GameTestHelper helper, PhotonCondenserBlockEntity condenser, String when) {
        BeamPath path = condenser.path();
        BlockPos end = helper.absolutePos(RIDER_END);
        helper.assertTrue(path != null && path.end() == BeamEnd.RECEIVED && end.equals(path.target()), "the upper platform must take the beam, " + when);
        near(helper, "height where the beam ends, " + when, path.points().getLast().y, end.getY());
    }

    /** Its status; it must be running exactly when it is part of a route. */
    private static void expectRider(GameTestHelper helper, PhotonRiderBlockEntity rider, MachineStatus status, String when) {
        helper.assertTrue(rider.status() == status, "platform " + when + ": " + rider.status() + " instead of " + status);
        boolean linked = status == MachineStatus.RIDER_READY || status == MachineStatus.RIDER_ARRIVAL;
        helper.assertTrue(rider.getBlockState().getValue(MachineBlock.ACTIVE) == linked, "platform " + when + ": running must be " + linked);
    }

    /** A chicken that stays where it is and does not die of a beam. */
    private static Chicken toughChicken(GameTestHelper helper, Vec3 pos) {
        Chicken chicken = helper.spawnWithNoFreeWill(EntityType.CHICKEN, pos);
        chicken.setNoGravity(true);
        chicken.getAttribute(Attributes.MAX_HEALTH).setBaseValue(1000.0);
        chicken.setHealth(1000.0F);
        return chicken;
    }

    /** A player on the server without a client behind it. Must leave again before the test ends. */
    private static ServerPlayer joinPlayer(GameTestHelper helper) {
        MinecraftServer server = helper.getLevel().getServer();
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(new GameProfile(UUID.randomUUID(), "rider-test"), false);
        // a class of its own: NeoForge insists that a plain ServerPlayer went through the config sync of a real login
        ServerPlayer player = new ServerPlayer(server, helper.getLevel(), cookie.gameProfile(), cookie.clientInformation()) {};
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        NetworkRegistry.configureMockConnection(connection);
        server.getPlayerList().placeNewPlayer(connection, player, cookie);
        // a client would say that it got the chunks: only then does the server send more of them
        helper.onEachTick(() -> player.connection.chunkSender.onChunkBatchReceivedByClient(64.0F));
        return player;
    }

    /** A Liquefier that is not in the world, so it only ticks when the test says so. */
    private static PhotonLiquefierBlockEntity looseLiquefier(GameTestHelper helper) {
        return new PhotonLiquefierBlockEntity(helper.absolutePos(BlockPos.ZERO), ModBlocks.PHOTON_LIQUEFIER.get().defaultBlockState());
    }

    /** Where the Projector tests build: above the cells of the tests next door. */
    private static final BlockPos PROJECTOR = new BlockPos(0, 4, 0);
    /** Blocks between the Projector and the wall that ends its road. */
    private static final int ROAD_LENGTH = 3;
    /** Enough ticks for a road to be laid, or to be gone again, all fades included. */
    private static final int ROAD_TICKS = 45;

    /** A Projector to the east with a wall in front of it, still empty. */
    private static HardLightProjectorBlockEntity projectorAbove(GameTestHelper helper) {
        helper.setBlock(PROJECTOR.east(ROAD_LENGTH + 1), Blocks.STONE);
        helper.setBlock(PROJECTOR, ModBlocks.HARD_LIGHT_PROJECTOR.get().defaultBlockState().setValue(HardLightProjectorBlock.FACING, Direction.EAST));
        return helper.getBlockEntity(PROJECTOR, HardLightProjectorBlockEntity.class);
    }

    /** The same with a bucket of Liquid Photon, and with FE for as long as the test runs. */
    private static HardLightProjectorBlockEntity suppliedProjector(GameTestHelper helper) {
        HardLightProjectorBlockEntity projector = projectorAbove(helper);
        pipe(projector.liquidFor(null), ModFluids.LIQUID_PHOTON.get(), FluidType.BUCKET_VOLUME, true);
        charge(projector.energyFor(null));
        helper.onEachTick(() -> fillEnergy(projector.energyFor(null)));
        return projector;
    }

    /** Whether all of the road between that Projector and the wall is there, or none of it. */
    private static void expectRoad(GameTestHelper helper, boolean there, String when, BlockPos... except) {
        for (int x = 1; x <= ROAD_LENGTH; x++) {
            expectRow(helper, x, there, when, except);
        }
    }

    /** The same for the three blocks of the road that are {@code x} blocks from the Projector. */
    private static void expectRow(GameTestHelper helper, int x, boolean there, String when, BlockPos... except) {
        for (int z = -1; z <= 1; z++) {
            BlockPos pos = PROJECTOR.offset(x, 0, z);
            if (!List.of(except).contains(pos)) {
                helper.assertTrue(helper.getBlockState(pos).is(ModBlocks.HARD_LIGHT) == there,
                        (there ? "no hard light at " : "hard light at ") + pos.toShortString() + " " + when);
            }
        }
    }

    /** How far the middle of the road has faded in, {@code x} blocks from the Projector. */
    private static float roadLight(GameTestHelper helper, int x) {
        return helper.getBlockEntity(PROJECTOR.east(x), HardLightBlockEntity.class).light(helper.getLevel().getGameTime());
    }

    /** A road 3 blocks wide along these points. */
    private static HardLightRoad road(List<BlockPos> mirrors, Vec3... points) {
        return HardLightRoad.along(new BeamPath(List.of(points), BeamEnd.OUT_OF_RANGE, null, Vec3.ZERO, mirrors), 3);
    }

    /** Height (sixteenths of a block) of each tread of a road along these points, by its column (quarters of a block). */
    private static Map<BlockPos, Integer> treads(List<BlockPos> mirrors, Vec3... points) {
        Map<BlockPos, Integer> treads = new HashMap<>();
        road(mirrors, points).parts().forEach((pos, part) -> {
            HardLightCell cell = part.cell();
            for (int x = 0; x < HardLightCell.SIDE; x++) {
                for (int z = 0; z < HardLightCell.SIDE; z++) {
                    if (cell.height(x, z) > 0) {
                        treads.put(new BlockPos(pos.getX() * HardLightCell.SIDE + x, 0, pos.getZ() * HardLightCell.SIDE + z),
                                pos.getY() * 16 + cell.height(x, z));
                    }
                }
            }
        });
        return treads;
    }

    /** Fills an energy buffer, which only takes so much at a time. */
    private static void charge(EnergyHandler energy) {
        while (energy.getAmountAsLong() < energy.getCapacityAsLong()) {
            fillEnergy(energy);
        }
    }

    /** Places a Releaser whose beam goes {@code facing}. */
    private static PhotonReleaserBlockEntity releaserAt(GameTestHelper helper, BlockPos pos, Direction facing) {
        helper.setBlock(pos, ModBlocks.PHOTON_RELEASER.get().defaultBlockState().setValue(PhotonReleaserBlock.FACING, facing));
        return helper.getBlockEntity(pos, PhotonReleaserBlockEntity.class);
    }

    /** Removes a block outside the test's own cell, which nothing else would clear. */
    private static void clear(GameTestHelper helper, BlockPos pos) {
        helper.setBlock(pos, Blocks.AIR);
    }

    /** Ticks the Liquefier this often with full energy, each time with one beam of {@code flux}. */
    private static void liquefy(GameTestHelper helper, PhotonLiquefierBlockEntity liquefier, long flux, int ticks) {
        for (int i = 0; i < ticks; i++) {
            charge(liquefier.energy());
            liquefier.receiveBeam(BeamKind.WEAK, flux, new Vec3(1, 0, 0), helper.absolutePos(BlockPos.ZERO).west(5));
            liquefier.serverTick(helper.getLevel());
        }
    }

    /** Moves fluid in or out as a pipe would; returns the mB that went through. */
    private static int pipe(ResourceHandler<FluidResource> handler, Fluid fluid, int amount, boolean in) {
        try (Transaction transaction = Transaction.openRoot()) {
            FluidResource resource = FluidResource.of(fluid);
            int moved = in ? handler.insert(resource, amount, transaction) : handler.extract(resource, amount, transaction);
            transaction.commit();
            return moved;
        }
    }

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

    private static void nearPoint(GameTestHelper helper, String what, Vec3 actual, Vec3 expected) {
        helper.assertTrue(actual.distanceTo(expected) < 1.0E-4, what + ": expected " + expected + ", got " + actual);
    }

    private PhotonGameTests() {}
}
