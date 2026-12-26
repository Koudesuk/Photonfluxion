package com.koudesuk.photonfluxion.config;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server-side balance values. Everything here is a first balancing seed (see design spec §3.4, §5.2, §7),
 * meant to be tuned by playtesting and modpack authors.
 */
public final class PhotonConfig {
    private static final ModConfigSpec.Builder B = new ModConfigSpec.Builder();

    static {
        B.comment("Photon Collector: gathers photons from nearby light-emitting blocks").push("collector");
    }

    public static final ModConfigSpec.IntValue COLLECTOR_RADIUS = B
            .comment("Radius (blocks) in which light sources are found")
            .defineInRange("scanRadius", 4, 1, 8);
    public static final ModConfigSpec.IntValue COLLECTOR_MIN_EMISSION = B
            .comment("Minimum block light emission (0-15) for a block to count as a source")
            .defineInRange("minEmission", 8, 1, 15);
    public static final ModConfigSpec.DoubleValue COLLECTOR_COEFFICIENT = B
            .comment("Photon/t budget of one source = coefficient * emission^2 (shared by every collector that sees it)")
            .defineInRange("photonCoefficient", 0.1, 0.0, 100.0);
    public static final ModConfigSpec.DoubleValue COLLECTOR_EFFICIENCY = B
            .comment("Fraction of the allocated budget that ends up in the buffer")
            .defineInRange("efficiency", 0.7, 0.0, 1.0);
    public static final ModConfigSpec.IntValue COLLECTOR_MAX_RATE = B
            .comment("Maximum Photon/t one collector can gather")
            .defineInRange("maxCollectionRate", 2_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue COLLECTOR_BUFFER = B
            .comment("Internal photon buffer capacity")
            .defineInRange("bufferCapacity", 5_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue COLLECTOR_MAX_OUTPUT = B
            .comment("Maximum Photon/t sent through the weak output beam")
            .defineInRange("maxBeamOutput", 4_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue COLLECTOR_BEAM_RANGE = B
            .comment("Range (blocks) of the weak output beam")
            .defineInRange("beamRange", 16, 1, 128);
    public static final ModConfigSpec.IntValue COLLECTOR_SCAN_INTERVAL = B
            .comment("Ticks between light source rescans")
            .defineInRange("scanInterval", 20, 1, 1200);

    static {
        B.pop().comment("Photon Condenser: merges beams into one condensed beam; FE is optional and extends its range").push("condenser");
    }

    public static final ModConfigSpec.DoubleValue CONDENSER_EFFICIENCY = B
            .comment("Fraction of the input photons that leave through the condensed beam")
            .defineInRange("efficiency", 0.9, 0.0, 1.0);
    public static final ModConfigSpec.IntValue CONDENSER_MAX_INPUT = B
            .comment("Maximum Photon/t accepted from all inputs combined")
            .defineInRange("maxInput", 50_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue CONDENSER_ENERGY_PER_TICK = B
            .comment("FE/t consumed while firing in powered (long range) mode")
            .defineInRange("energyPerTick", 20, 0, 1_000_000);
    public static final ModConfigSpec.IntValue CONDENSER_ENERGY_CAPACITY = B
            .comment("Internal FE buffer")
            .defineInRange("energyCapacity", 20_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CONDENSER_MAX_ENERGY_INPUT = B
            .comment("Maximum FE/t accepted from cables")
            .defineInRange("maxEnergyInput", 1_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CONDENSER_UNPOWERED_RANGE = B
            .comment("Beam range (blocks) without FE")
            .defineInRange("unpoweredRange", 12, 1, 256);
    public static final ModConfigSpec.IntValue CONDENSER_POWERED_RANGE = B
            .comment("Beam range (blocks) while powered with FE")
            .defineInRange("poweredRange", 48, 1, 256);

    static {
        B.pop().comment("Mirror").push("mirror");
    }

    public static final ModConfigSpec.DoubleValue MIRROR_LOSS = B
            .comment("Fraction of the flux lost on every reflection")
            .defineInRange("reflectionLoss", 0.05, 0.0, 1.0);

    static {
        B.pop().comment("Collision Chamber: collides condensed beams and generates FE").push("chamber");
    }

    public static final ModConfigSpec.DoubleValue CHAMBER_FE_PER_PHOTON = B
            .comment("FE generated per collided photon")
            .defineInRange("fePerPhoton", 2.0, 0.0, 1_000.0);
    public static final ModConfigSpec.IntValue CHAMBER_MAX_GENERATION = B
            .comment("Maximum FE/t one chamber can generate (2147483647 = no limit)")
            .defineInRange("maxGenerationPerTick", Integer.MAX_VALUE, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CHAMBER_ENERGY_CAPACITY = B
            .comment("Internal FE buffer")
            .defineInRange("energyCapacity", 10_000_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue CHAMBER_MAX_ENERGY_OUTPUT = B
            .comment("Maximum FE/t pushed out through the bottom connector (2147483647 = no limit)")
            .defineInRange("maxEnergyOutput", Integer.MAX_VALUE, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.DoubleValue CHAMBER_MIN_ALIGNMENT = B
            .comment("Minimum alignment (0 = parallel, 0.5 = perpendicular, 1 = head-on) for two beams to collide",
                    "Collided photons are also scaled by the alignment")
            .defineInRange("minAlignment", 0.5, 0.0, 1.0);
    public static final ModConfigSpec.IntValue CHAMBER_MAX_BEAMS = B
            .comment("Maximum number of condensed beams one chamber considers (0 = no limit)")
            .defineInRange("maxBeams", 0, 0, Integer.MAX_VALUE);

    static {
        B.pop().comment("Photon Activator: activates Inactive Photonium Ingots with one beam entering its back face square on, plus FE",
                "Names carry an activator prefix where another section uses the same word, since translations go by name").push("activator");
    }

    public static final ModConfigSpec.IntValue ACTIVATOR_MIN_BEAM = B
            .comment("Minimum Photon/t of the beam; weaker beams are ignored",
                    "Also the rate the photon buffer is drawn at while the beam is too weak or gone")
            .defineInRange("minBeamInput", 100, 1, 1_000_000);
    public static final ModConfigSpec.IntValue ACTIVATOR_PHOTONS_PER_OPERATION = B
            .comment("Photons one operation uses, times its recipe's cost (Photonium 1, Optical Glass 0.25);",
                    "it takes that / (beam Photon/t) ticks")
            .defineInRange("photonsPerOperation", 8_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ACTIVATOR_MIN_TICKS = B
            .comment("Shortest time (ticks) of one operation, however strong the beam; photons beyond that rate go to the buffer")
            .defineInRange("minOperationTicks", 4, 1, 1_200);
    public static final ModConfigSpec.IntValue ACTIVATOR_BATCH = B
            .comment("Most items one operation activates (fewer are turned as they are)")
            .defineInRange("ingotsPerOperation", 27, 1, 576);
    public static final ModConfigSpec.IntValue ACTIVATOR_PHOTON_BUFFER = B
            .comment("Internal photon buffer: fills with the photons the activator does not use, and keeps it running when the beam fails")
            .defineInRange("photonBuffer", 20_000, 0, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ACTIVATOR_ENERGY_PER_TICK = B
            .comment("FE/t used while processing")
            .defineInRange("activatorEnergyPerTick", 40, 0, 1_000_000);
    public static final ModConfigSpec.IntValue ACTIVATOR_ENERGY_CAPACITY = B
            .comment("Internal FE buffer")
            .defineInRange("activatorEnergyCapacity", 20_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue ACTIVATOR_MAX_ENERGY_INPUT = B
            .comment("Maximum FE/t accepted from cables")
            .defineInRange("activatorMaxEnergyInput", 1_000, 1, Integer.MAX_VALUE);

    static {
        B.pop().comment("Beams").push("beam");
    }

    public static final ModConfigSpec.IntValue BEAM_MAX_REFLECTIONS = B
            .comment("Maximum mirror reflections of one beam")
            .defineInRange("maxReflections", 8, 0, 64);
    public static final ModConfigSpec.IntValue BEAM_RETRACE_INTERVAL = B
            .comment("Ticks between beam path recalculations (obstacles are detected within this delay)")
            .defineInRange("retraceInterval", 2, 1, 40);
    public static final ModConfigSpec.BooleanValue BEAM_DAMAGE_ENABLED = B
            .comment("Whether condensed beams burn living entities")
            .define("damageEnabled", true);
    public static final ModConfigSpec.BooleanValue BEAM_DAMAGE_PLAYERS = B
            .comment("Whether beams can hurt players")
            .define("playerDamage", true);
    public static final ModConfigSpec.BooleanValue BEAM_DAMAGE_MOBS = B
            .comment("Whether beams can hurt non-player living entities")
            .define("mobDamage", true);
    public static final ModConfigSpec.BooleanValue BEAM_WEAK_DAMAGE = B
            .comment("Whether the weak collector beam also hurts")
            .define("weakBeamDamage", false);
    public static final ModConfigSpec.DoubleValue BEAM_DAMAGE = B
            .comment("Damage per hit")
            .defineInRange("damage", 4.0, 0.0, 1_000.0);
    public static final ModConfigSpec.IntValue BEAM_IGNITE_SECONDS = B
            .comment("Seconds a hit entity burns (0 = no fire)")
            .defineInRange("igniteSeconds", 4, 0, 60);
    public static final ModConfigSpec.IntValue BEAM_DAMAGE_INTERVAL = B
            .comment("Ticks between damage applications")
            .defineInRange("damageInterval", 10, 1, 200);
    public static final ModConfigSpec.BooleanValue BEAM_CROSSING_ENABLED = B
            .comment("Whether condensed beams that touch outside a Collision Chamber annihilate each other where they meet",
                    "The meeting point throws sparks that burn nearby living entities (with damageEnabled)")
            .define("crossingAnnihilation", true);
    public static final ModConfigSpec.DoubleValue BEAM_CROSSING_RADIUS = B
            .comment("Radius (blocks) in which the sparks of two annihilating beams burn living entities")
            .defineInRange("crossingBurstRadius", 1.5, 0.0, 8.0);
    public static final ModConfigSpec.IntValue BEAM_CROSSING_INTERVAL = B
            .comment("Ticks between the burns and the crackle of two annihilating beams (the sparks themselves keep flying)")
            .defineInRange("crossingBurstInterval", 40, 1, 1_200);

    static {
        B.pop().comment("Photon Detector").push("detector");
    }

    public static final ModConfigSpec.IntValue DETECTOR_RANGE = B
            .comment("Beams starting within this distance of a detector holder are shown")
            .defineInRange("range", 64, 8, 256);
    public static final ModConfigSpec.IntValue DETECTOR_SYNC_INTERVAL = B
            .comment("Ticks between beam snapshots sent to detector holders")
            .defineInRange("syncInterval", 10, 1, 100);

    static {
        B.pop().comment("Wrench").push("wrench");
    }

    public static final ModConfigSpec.IntValue WRENCH_SOURCE_RANGE = B
            .comment("Light sources within this distance of a wrench holder are outlined and linked to their collectors (updated every detector syncInterval)")
            .defineInRange("sourceRange", 32, 4, 128);

    static {
        B.pop().comment("Photonium Block").push("photonium");
    }

    public static final ModConfigSpec.BooleanValue PHOTONIUM_PULSE = B
            .comment("Whether Photonium Blocks emit a short redstone pulse at a fixed interval")
            .define("redstonePulse", true);
    public static final ModConfigSpec.IntValue PHOTONIUM_PULSE_INTERVAL = B
            .comment("Ticks from the start of one redstone pulse to the next (each pulse lasts 2 ticks)")
            .defineInRange("pulseInterval", 50, 4, 72_000);
    public static final ModConfigSpec.DoubleValue PHOTONIUM_LIGHT_MULTIPLIER = B
            .comment("Photon/t budget of a Photonium Block, as a multiple of an ordinary light source of the same emission (15)")
            .defineInRange("lightBudgetMultiplier", 5.0, 0.0, 100.0);

    static {
        B.pop().comment("Photon Analyzer: full-screen view of one Collision Chamber and every machine feeding it",
                "Names carry an analyzer prefix where another section uses the same word, since translations go by name").push("analyzer");
    }

    public static final ModConfigSpec.IntValue ANALYZER_SYNC_INTERVAL = B
            .comment("Ticks between the updates an open analyzer screen receives (right after a change it updates at once)")
            .defineInRange("analyzerSyncInterval", 5, 1, 40);
    public static final ModConfigSpec.IntValue ANALYZER_STABILITY_WINDOW = B
            .comment("Seconds of FE/t history the generation stability is measured over")
            .defineInRange("stabilityWindow", 10, 1, 60);
    public static final ModConfigSpec.IntValue ANALYZER_MAX_MACHINES = B
            .comment("Most machines one tab of an analyzer shows; the rest of a very large system is left out")
            .defineInRange("analyzerMaxMachines", 256, 16, 1_024);

    static {
        B.pop().comment("Liquid Photon").push("liquidPhoton");
    }

    public static final ModConfigSpec.IntValue LIQUID_PHOTON_DISSIPATE_TICKS = B
            .comment("Ticks Liquid Photon poured into the world takes to fade away (in 8 steps)")
            .defineInRange("dissipateTicks", 100, 8, 72_000);
    public static final ModConfigSpec.IntValue LIQUID_PHOTON_EFFECT_SECONDS = B
            .comment("Seconds of Glowing and Night Vision for whoever touches Liquid Photon in the world")
            .defineInRange("liquidPhotonEffectSeconds", 60, 1, 3_600);
    public static final ModConfigSpec.IntValue PHOTONS_PER_MILLIBUCKET = B
            .comment("Photons in 1 mB of Liquid Photon (a bucket holds 1000 mB). Changing it changes what all stored Liquid Photon is worth")
            .defineInRange("photonsPerMillibucket", 100, 1, 1_000);

    static {
        B.pop().comment("Photon Liquefier: photons into Liquid Photon (uses FE) or back into photons (does not)",
                "Names carry a liquefier prefix, since translations go by name").push("liquefier");
    }

    public static final ModConfigSpec.DoubleValue LIQUEFIER_EFFICIENCY = B
            .comment("Fraction of the photons kept by each conversion, liquefying and restoring alike")
            .defineInRange("liquefierEfficiency", 0.95, 0.01, 1.0);
    public static final ModConfigSpec.IntValue LIQUEFIER_MAX_RATE = B
            .comment("Maximum Photon/t converted, liquefying and restoring alike")
            .defineInRange("liquefierMaxRate", 50_000, 1_000, 1_000_000);
    public static final ModConfigSpec.IntValue LIQUEFIER_TANK_CAPACITY = B
            .comment("Tank size in mB")
            .defineInRange("liquefierTankCapacity", 16_000, 1_000, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue LIQUEFIER_ENERGY_PER_TICK = B
            .comment("FE/t used while liquefying")
            .defineInRange("liquefierEnergyPerTick", 2_000, 0, 1_000_000);
    public static final ModConfigSpec.IntValue LIQUEFIER_ENERGY_CAPACITY = B
            .comment("Internal FE buffer (one second of liquefying by default)")
            .defineInRange("liquefierEnergyCapacity", 40_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue LIQUEFIER_MAX_ENERGY_INPUT = B
            .comment("Maximum FE/t accepted from cables")
            .defineInRange("liquefierMaxEnergyInput", 4_000, 1, Integer.MAX_VALUE);

    static {
        B.pop().comment("Photon Releaser: sends photons restored from Liquid Photon off as a weak beam").push("releaser");
    }

    public static final ModConfigSpec.IntValue RELEASER_MAX_OUTPUT = B
            .comment("Highest output (Photon/t) one releaser can be set to")
            .defineInRange("releaserMaxOutput", 4_000, 1, 1_000_000);
    public static final ModConfigSpec.IntValue RELEASER_PHOTON_BUFFER = B
            .comment("Photons one releaser holds; it takes no more Liquid Photon while they would not fit")
            .defineInRange("releaserPhotonBuffer", 100_000, 1_000, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue RELEASER_BEAM_RANGE = B
            .comment("Range (blocks) of the weak output beam")
            .defineInRange("releaserBeamRange", 16, 1, 128);

    static {
        B.pop().comment("Hard Light Projector: lays a road of hard light ahead of it, round mirrors as well, using Liquid Photon and FE").push("projector");
    }

    public static final ModConfigSpec.IntValue PROJECTOR_RANGE = B
            .comment("Longest road (blocks), mirrors included")
            .defineInRange("projectorRange", 32, 1, 128);
    public static final ModConfigSpec.IntValue PROJECTOR_ROAD_WIDTH = B
            .comment("Width (blocks) of the road and of the platforms around mirrors; a wider road costs no more")
            .defineInRange("projectorRoadWidth", 3, 1, 9);
    public static final ModConfigSpec.IntValue PROJECTOR_LAY_TICKS = B
            .comment("Ticks until a road is laid from the projector to its end, and until it has faded away again from its end")
            .defineInRange("projectorLayTicks", 40, 10, 1_200);
    public static final ModConfigSpec.DoubleValue PROJECTOR_LIQUID_USE = B
            .comment("mB of Liquid Photon used every second per block of road")
            .defineInRange("projectorLiquidUse", 1.0, 0.0, 1_000.0);
    public static final ModConfigSpec.IntValue PROJECTOR_TANK_CAPACITY = B
            .comment("Tank size in mB")
            .defineInRange("projectorTankCapacity", 16_000, 1_000, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue PROJECTOR_ENERGY_PER_TICK = B
            .comment("FE/t used while projecting, however long the road is")
            .defineInRange("projectorEnergyPerTick", 80, 0, 1_000_000);
    public static final ModConfigSpec.IntValue PROJECTOR_ENERGY_CAPACITY = B
            .comment("Internal FE buffer")
            .defineInRange("projectorEnergyCapacity", 10_000, 1, Integer.MAX_VALUE);
    public static final ModConfigSpec.IntValue PROJECTOR_MAX_ENERGY_INPUT = B
            .comment("Maximum FE/t accepted from cables")
            .defineInRange("projectorMaxEnergyInput", 1_000, 1, Integer.MAX_VALUE);

    static {
        B.pop().comment("Photon Rider: platforms joined by beams; a redstone pulse or a Photon Rider Controller sends everybody on one down the beam").push("rider");
    }

    public static final ModConfigSpec.IntValue RIDER_SPEED = B
            .comment("Top speed of riders on the beam (blocks per second)")
            .defineInRange("riderSpeed", 300, 10, 10_000);
    public static final ModConfigSpec.IntValue RIDER_ACCELERATION_TICKS = B
            .comment("Ticks riders take to reach that speed from a standstill (0 = at once)")
            .defineInRange("riderAccelerationTicks", 20, 0, 200);
    public static final ModConfigSpec.IntValue RIDER_MORPH_TICKS = B
            .comment("Ticks riders take to turn into a ball of light before the beam, and again to turn back after it")
            .defineInRange("riderMorphTicks", 24, 2, 200);

    static {
        B.pop().comment("Entangled Mirror: a beam that hits one mirror of a pair leaves the other, in any dimension").push("entangledMirror");
    }

    public static final ModConfigSpec.DoubleValue ENTANGLED_MIRROR_LOSS = B
            .comment("Fraction of the flux lost on the way from one mirror to the other")
            .defineInRange("entangledMirrorLoss", 0.05, 0.0, 1.0);

    static {
        B.pop();
    }

    public static final ModConfigSpec SPEC = B.build();

    private PhotonConfig() {}
}
