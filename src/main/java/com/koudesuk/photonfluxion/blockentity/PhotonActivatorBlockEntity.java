package com.koudesuk.photonfluxion.blockentity;

import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;

import org.jspecify.annotations.Nullable;

import com.koudesuk.photonfluxion.beam.BeamKind;
import com.koudesuk.photonfluxion.beam.BeamMath;
import com.koudesuk.photonfluxion.beam.BeamReceiver;
import com.koudesuk.photonfluxion.block.PhotonActivatorBlock;
import com.koudesuk.photonfluxion.config.PhotonConfig;
import com.koudesuk.photonfluxion.energy.EnergyBuffer;
import com.koudesuk.photonfluxion.machine.MachineKind;
import com.koudesuk.photonfluxion.machine.MachineStatus;
import com.koudesuk.photonfluxion.machine.SideConfig;
import com.koudesuk.photonfluxion.menu.PhotonActivatorMenu;
import com.koudesuk.photonfluxion.recipe.ActivationRecipes;
import com.koudesuk.photonfluxion.recipe.PhotonActivationRecipe;
import com.koudesuk.photonfluxion.registry.ModBlockEntities;
import com.koudesuk.photonfluxion.registry.ModItems;
import com.koudesuk.photonfluxion.registry.ModSounds;
import com.koudesuk.photonfluxion.registry.ModTriggers;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.ProblemReporter;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Clearable;
import net.minecraft.world.Containers;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemStackTemplate;
import net.minecraft.world.item.crafting.RecipeHolder;
import net.minecraft.world.item.crafting.RecipeMap;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.capabilities.BlockCapabilityCache;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.CombinedResourceHandler;
import net.neoforged.neoforge.transfer.DelegatingResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandler;
import net.neoforged.neoforge.transfer.ResourceHandlerUtil;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.item.ItemResource;
import net.neoforged.neoforge.transfer.item.ItemStacksResourceHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Activates items by its {@code photonfluxion:photon_activation} recipes (Inactive Photonium Ingots into Photonium
 * Ingots, glass into Optical Glass, ...), a batch at a time, with photons and FE.
 * <p>
 * Photons come from one beam entering the back face square on ({@link PhotonActivatorBlock#interact} stops every
 * other beam). An operation needs {@code photonsPerOperation} photons and the beam pays for it as fast as it
 * delivers them, so the time is linear in the beam: {@code photonsPerOperation / flux} ticks, never under
 * {@code minOperationTicks}. Photons the operation does not use fill the buffer; while the beam is too weak, gone or
 * doubled, the buffer pays at the minimum beam rate, and once it is empty the operation pauses where it is.
 * <p>
 * Items go through {@link #itemsFor} per face ({@link SideConfig}), so pipes and hoppers of any mod using the
 * NeoForge item capability work. The client only gets what the renderer needs ({@link #getUpdateTag}).
 */
public class PhotonActivatorBlockEntity extends MachineBlockEntity implements BeamReceiver, Clearable {
    public static final int STATUS = 0, PROGRESS = 1, COST = 2, RATE = 3, BEAM = 4, BEAM_STATE = 5, PHOTONS = 6,
            PHOTON_CAPACITY = 7, ENERGY = 8, ENERGY_CAPACITY = 9, ENERGY_USE = 10, ITEM_SIDES = 11, ENERGY_SIDES = 12,
            AUTO_EJECT = 13, BATCH = 14, MIN_BEAM = 15, AUTO_PULL = 16;
    /** The back face's beam: none, used, weaker than the minimum, or several (none of them counts). */
    public static final int BEAM_NONE = 0, BEAM_OK = 1, BEAM_WEAK = 2, BEAM_TOO_MANY = 3;
    public static final int SLOTS = 9;
    /** The face beams enter through; {@link PhotonActivatorBlock#interact} uses the same one (opposite the window). */
    public static final SideConfig.Face BEAM_FACE = SideConfig.Face.BACK;

    /** Gotta Go Fast: a whole stack activated at full speed without a break (27 + 27 + 10 with the default batch). */
    private static final int FULL_SPEED_STREAK = 64;
    /** Ticks between auto-pull and auto-eject moves. */
    private static final int TRANSFER_INTERVAL = 10;
    private static final float CHIME_VOLUME = 0.8F;
    private static final int SYNC_INTERVAL = 20;
    private static final int SPARK_INTERVAL = 4;
    /** Turntable speed in degrees per tick while working: one turn every six seconds, like a microwave. */
    public static final float SPIN_PER_TICK = 3.0F;

    /** Anything a {@code photonfluxion:photon_activation} recipe takes (plain items only). */
    private final Slots ingredients = new Slots(true);
    /** Only the machine puts results here; pipes and the menu can only take them out. */
    private final Slots results = new Slots(false);
    private final ResourceHandler<ItemResource> insertIngredients = new Access(ingredients, true, false);
    private final ResourceHandler<ItemResource> extractResults = new Access(results, false, true);
    private final ResourceHandler<ItemResource> both = new CombinedResourceHandler<>(insertIngredients, extractResults);
    private final EnergyBuffer energy = new EnergyBuffer(
            PhotonConfig.ACTIVATOR_ENERGY_CAPACITY::getAsInt, PhotonConfig.ACTIVATOR_MAX_ENERGY_INPUT::getAsInt, () -> 0, this::touch);
    /** The back is the beam input: never items or FE, so no pipe or cable can block the beam. */
    private final SideConfig sides = new SideConfig(BEAM_FACE);
    @SuppressWarnings("unchecked")
    private final @Nullable BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction>[] neighbours = new BlockCapabilityCache[6];

    /**
     * What the slots allow. Looking that up is most of the work of a tick, so it is only done again when the slots change
     * ({@link #slotsChanged}) or there are other recipes: these are the ones it was done with.
     */
    private @Nullable RecipeMap lookedUpIn;
    /** The recipe whose turn it is, and how many of the ingredients it takes. */
    private @Nullable RecipeHolder<PhotonActivationRecipe> recipe;
    private int matching;
    /** The latest number of results asked for, and whether there is room for them; -1 when nobody asked yet. */
    private int askedRoomFor = -1;
    private boolean hasRoom;
    /** {@link #comparatorSignal}, -1 when it has to be worked out again. */
    private int ingredientSignal = -1;

    private long photons;
    /** Photons already spent on the current operation; kept while it pauses and across saves. */
    private long progress;
    /** Photons of the current operation paid by a beam at the top rate, in a row (not saved: a reload starts over). */
    private long fullSpeedPhotons;
    /** Ingots activated by whole operations at full speed in a row, for the challenge (not saved either). */
    private int fullSpeedIngots;
    private long pendingFlux;
    private int pendingBeams;
    private long beamFlux;
    private int beamState = BEAM_NONE;
    /** Photons spent in the last tick: the working speed. */
    private long rate;
    private long syncedRate = -1;
    private boolean syncedLoaded;
    /**
     * Photons the current operation needs: its recipe's share of the configured cost. Worked out every tick from the
     * ingredients (no recipe is saved), so a progress saved before recipes existed simply carries on.
     */
    private long cost = 1L;
    /** The item on the turntable: what the current (or last) recipe activates. Server side, synced for the renderer. */
    private Item shown = ModItems.INACTIVE_PHOTONIUM_INGOT.get();
    private @Nullable Item syncedShown;
    private long syncedCost = -1;

    // client side: what the renderer animates between two syncs
    private long shownCost = 1;
    private boolean loaded;
    private double shownProgress;
    private float spin;
    private float previousSpin;

    public PhotonActivatorBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.PHOTON_ACTIVATOR.get(), pos, state);
    }

    @Override
    public MachineKind kind() {
        return MachineKind.ACTIVATOR;
    }

    public Direction facing() {
        return getBlockState().getValue(PhotonActivatorBlock.FACING);
    }

    public ItemStacksResourceHandler ingredients() {
        return ingredients;
    }

    public ItemStacksResourceHandler results() {
        return results;
    }

    /** Item access of the world side {@code side} (null: every face at once, ingredients in and results out). */
    public @Nullable ResourceHandler<ItemResource> itemsFor(@Nullable Direction side) {
        if (side == null) {
            return both;
        }
        return switch (sides.items(SideConfig.Face.of(facing(), side))) {
            case NONE -> null;
            case INPUT -> insertIngredients;
            case OUTPUT -> extractResults;
            case BOTH -> both;
        };
    }

    public @Nullable EnergyHandler energyFor(@Nullable Direction side) {
        return side == null || sides.energy(SideConfig.Face.of(facing(), side)) ? energy : null;
    }

    @Override
    public void receiveBeam(BeamKind kind, long flux, Vec3 direction, BlockPos source) {
        pendingFlux = BeamMath.saturatedAdd(pendingFlux, flux);
        pendingBeams++;
    }

    @Override
    public void serverTick(ServerLevel level) {
        takeBeam();
        refresh(level);
        long beam = beamState == BEAM_OK ? beamFlux : 0L;
        MachineStatus blocked = blocked();
        rate = 0L;
        boolean fullSpeed = false;
        if (blocked != null) {
            status = blocked;
        } else {
            // the beam pays at its own speed, the buffer at the minimum one; the last tick only pays what is left
            long max = Math.ceilDiv(cost, PhotonConfig.ACTIVATOR_MIN_TICKS.getAsInt());
            long want = Math.min(Math.min(Math.max(beam, PhotonConfig.ACTIVATOR_MIN_BEAM.getAsInt()), max), Math.max(1L, cost - progress));
            long fromBeam = Math.min(beam, want);
            boolean paid = want - fromBeam <= photons;
            if (paid) {
                fullSpeed = beam >= max;
                photons -= want - fromBeam;
                beam -= fromBeam;
                progress += want;
                rate = want;
                energy.consume(PhotonConfig.ACTIVATOR_ENERGY_PER_TICK.getAsInt());
            }
            status = paid ? MachineStatus.PROCESSING : MachineStatus.NO_PHOTONS;
        }
        // full speed = the beam alone pays the top rate; one slower, idle or blocked tick ends the streak
        if (fullSpeed) {
            fullSpeedPhotons += rate;
        } else {
            fullSpeedPhotons = 0L;
            fullSpeedIngots = 0;
        }
        // whatever the operation did not use charges the buffer
        long before = photons;
        photons = Math.min(PhotonConfig.ACTIVATOR_PHOTON_BUFFER.getAsInt(), photons + beam);
        if (rate > 0 || photons != before) {
            touch();
        }
        boolean finished = progress >= cost && finish(level);

        long time = level.getGameTime();
        if (time % TRANSFER_INTERVAL == 0) {
            if (sides.autoPull()) {
                transfer(level, SideConfig.ItemMode::inputs, true);
            }
            if (sides.autoEject()) {
                transfer(level, SideConfig.ItemMode::outputs, false);
            }
        }
        if (time % 10 == 0) {
            updateActive(rate > 0);
        }
        sync(time, finished);
    }

    /**
     * The client extrapolates the animation from the last sync, so it only needs one when the work starts, stops,
     * finishes a batch or changes speed noticeably (a collector's beam wobbles by a photon from tick to tick).
     */
    private void sync(long time, boolean finished) {
        boolean nowLoaded = isLoaded();
        boolean speedChanged = Math.abs(rate - syncedRate) * 8 > syncedRate;
        boolean contentsChanged = shown != syncedShown || cost != syncedCost;
        if (finished || speedChanged || contentsChanged || nowLoaded != syncedLoaded || rate > 0 && time % SYNC_INTERVAL == 0) {
            syncedRate = rate;
            syncedLoaded = nowLoaded;
            syncedShown = shown;
            syncedCost = cost;
            syncToClient();
        }
    }

    /** One beam of at least the minimum counts; several count as none, so the player condenses them first. */
    private void takeBeam() {
        beamFlux = pendingFlux;
        beamState = pendingBeams == 0 ? BEAM_NONE
                : pendingBeams > 1 ? BEAM_TOO_MANY
                : beamFlux < PhotonConfig.ACTIVATOR_MIN_BEAM.getAsInt() ? BEAM_WEAK
                : BEAM_OK;
        pendingFlux = 0L;
        pendingBeams = 0;
    }

    /** Works out the current recipe, the photons it needs and the item on the turntable from the ingredients. */
    private void refresh(ServerLevel level) {
        RecipeMap recipes = level.recipeAccess().recipeMap();
        if (recipes != lookedUpIn) {
            lookedUpIn = recipes;
            recipe = recipe(level);
            matching = recipe != null ? matching(recipe) : 0;
            shown = recipe != null ? firstMatching(recipe) : shown;
            askedRoomFor = -1;
        }
        int configured = PhotonConfig.ACTIVATOR_PHOTONS_PER_OPERATION.getAsInt();
        cost = recipe != null ? recipe.value().photons(configured) : configured;
    }

    /** Whatever was looked up in the slots is out of date. */
    private void slotsChanged() {
        lookedUpIn = null;
        ingredientSignal = -1;
    }

    /**
     * The recipe of the first ingredient slot whose item has one. Mixed contents are fine: the other recipes wait for
     * their turn, and items of the same recipe (white and red stained glass) share a batch.
     */
    private @Nullable RecipeHolder<PhotonActivationRecipe> recipe(ServerLevel level) {
        for (int i = 0; i < ingredients.size(); i++) {
            ItemResource resource = ingredients.getResource(i);
            if (!resource.isEmpty()) {
                RecipeHolder<PhotonActivationRecipe> recipe = ActivationRecipes.find(level, resource.toStack());
                if (recipe != null) {
                    return recipe;
                }
            }
        }
        return null;
    }

    private static boolean matches(RecipeHolder<PhotonActivationRecipe> recipe, ItemResource resource) {
        return !resource.isEmpty() && resource.isComponentsPatchEmpty() && recipe.value().input().test(resource.toStack());
    }

    /** The item of the first slot the recipe takes: what stands on the turntable. */
    private Item firstMatching(RecipeHolder<PhotonActivationRecipe> recipe) {
        for (int i = 0; i < ingredients.size(); i++) {
            if (matches(recipe, ingredients.getResource(i))) {
                return ingredients.getResource(i).getItem();
            }
        }
        return shown;
    }

    /** Items the current operation turns: every ingredient of its recipe, up to {@code ingotsPerOperation}. */
    private int batch() {
        return Math.min(matching, PhotonConfig.ACTIVATOR_BATCH.getAsInt());
    }

    private int matching(RecipeHolder<PhotonActivationRecipe> recipe) {
        int matching = 0;
        for (int i = 0; i < ingredients.size(); i++) {
            if (matches(recipe, ingredients.getResource(i))) {
                matching += ingredients.getAmountAsInt(i);
            }
        }
        return matching;
    }

    /** Whether {@code made} results of the current recipe fit in. */
    private boolean hasRoom(ItemStackTemplate result, int made) {
        if (made != askedRoomFor) {
            askedRoomFor = made;
            try (Transaction simulation = Transaction.openRoot()) {
                hasRoom = ResourceHandlerUtil.insertStacking(results, ItemResource.of(result), made, simulation) == made;
            }
        }
        return hasRoom;
    }

    /** Why no operation can run this tick, or null when one can (photons are checked when paying). */
    private @Nullable MachineStatus blocked() {
        int batch = batch();
        if (recipe == null || batch == 0) {
            return MachineStatus.NO_INGREDIENTS;
        }
        ItemStackTemplate result = recipe.value().resultTemplate();
        if (!hasRoom(result, batch * result.count())) {
            return MachineStatus.RESULTS_FULL;
        }
        return energy.amount() < PhotonConfig.ACTIVATOR_ENERGY_PER_TICK.getAsInt() ? MachineStatus.NO_ENERGY : null;
    }

    /**
     * Swaps the ingredients there are now (up to a full batch, so items piped in meanwhile join it) for results,
     * all or nothing.
     */
    private boolean finish(ServerLevel level) {
        RecipeHolder<PhotonActivationRecipe> recipe = this.recipe;
        int batch = batch();
        if (recipe == null || batch == 0) {
            return false;
        }
        ItemStackTemplate result = recipe.value().resultTemplate();
        int made = batch * result.count();
        try (Transaction transaction = Transaction.openRoot()) {
            int left = batch;
            for (int i = 0; i < ingredients.size() && left > 0; i++) {
                ItemResource resource = ingredients.getResource(i);
                if (matches(recipe, resource)) {
                    left -= ingredients.extract(i, resource, Math.min(left, ingredients.getAmountAsInt(i)), transaction);
                }
            }
            if (left > 0 || ResourceHandlerUtil.insertStacking(results, ItemResource.of(result), made, transaction) < made) {
                return false;
            }
            transaction.commit();
        }
        // an operation joins the streak when every photon of it came at full speed; a whole stack in a row wins.
        // Only Photonium counts: any other recipe ends the streak
        boolean photonium = result.typeHolder().value() == ModItems.PHOTONIUM_INGOT.get();
        fullSpeedIngots = photonium && fullSpeedPhotons >= progress ? fullSpeedIngots + batch : 0;
        if (fullSpeedIngots >= FULL_SPEED_STREAK) {
            reportFullSpeed(level);
            fullSpeedIngots = 0;
        }
        progress = 0L;
        fullSpeedPhotons = 0L;
        setChanged();
        Vec3 ingot = ingotPosition();
        level.sendParticles(ParticleTypes.END_ROD, ingot.x, ingot.y, ingot.z, 6, 0.12, 0.08, 0.12, 0.02);
        // the chime says the work is done: only after the last batch, when nothing is left to activate
        if (recipe(level) == null) {
            level.playSound(null, worldPosition, ModSounds.ACTIVATOR_DONE.get(), SoundSource.BLOCKS, CHIME_VOLUME, 1.2F);
        }
        return true;
    }

    /** Feeds the hidden challenge photonfluxion:main/gotta_go_fast; the owner must be online. */
    private void reportFullSpeed(ServerLevel level) {
        credit(level, ModTriggers.ACTIVATOR_FULL_SPEED.get()::trigger);
    }

    /**
     * Auto-pull and auto-eject: on every face whose mode {@code uses}, moves activatable items in from the
     * neighbouring inventory ({@code pull}) or results out into it. The neighbour's own rules apply (a machine only
     * gives what its face outputs), and the ingredient slots only take plain items some recipe takes.
     */
    private void transfer(ServerLevel level, Predicate<SideConfig.ItemMode> uses, boolean pull) {
        for (Direction side : Direction.values()) {
            if (!uses.test(sides.items(SideConfig.Face.of(facing(), side)))) {
                continue;
            }
            BlockCapabilityCache<ResourceHandler<ItemResource>, @Nullable Direction> cache = neighbours[side.ordinal()];
            if (cache == null) {
                cache = BlockCapabilityCache.create(Capabilities.Item.BLOCK, level, worldPosition.relative(side), side.getOpposite());
                neighbours[side.ordinal()] = cache;
            }
            ResourceHandler<ItemResource> neighbour = cache.getCapability();
            if (pull) {
                ResourceHandlerUtil.moveStacking(neighbour, ingredients, resource -> ingredients.isValid(0, resource),
                        Math.min(ingredients.room(), Item.ABSOLUTE_MAX_STACK_SIZE), null);
            } else {
                ResourceHandlerUtil.moveStacking(results, neighbour, resource -> true, Item.ABSOLUTE_MAX_STACK_SIZE, null);
            }
        }
    }

    /** Center of the ingot standing on the turntable (where the renderer puts it and the lasers meet), in world space. */
    private Vec3 ingotPosition() {
        return Vec3.atLowerCornerOf(worldPosition).add(0.5, 7.0 / 16.0, 0.5);
    }

    /** Whether an ingot stands on the turntable: there is something to activate, or an operation is under way. */
    private boolean isLoaded() {
        return progress > 0L || count(ingredients) > 0;
    }

    private static int count(ResourceHandler<ItemResource> handler) {
        int total = 0;
        for (int i = 0; i < handler.size(); i++) {
            total += handler.getAmountAsInt(i);
        }
        return total;
    }

    // ---- client animation ---------------------------------------------------------------------------------------

    /**
     * Client ticker: the turntable turns, the progress runs on at the synced rate until the next sync, and the
     * lasers throw small sparks off the ingot.
     */
    public void clientTick() {
        previousSpin = spin;
        if (rate <= 0L) {
            return;
        }
        spin = (spin + SPIN_PER_TICK) % 360.0F;
        shownProgress = Math.min(shownCost, shownProgress + rate);
        if (level != null && level.getGameTime() % SPARK_INTERVAL == 0) {
            Vec3 ingot = ingotPosition();
            double dx = (level.getRandom().nextDouble() - 0.5) * 0.12;
            double dz = (level.getRandom().nextDouble() - 0.5) * 0.12;
            level.addParticle(ParticleTypes.ELECTRIC_SPARK, ingot.x + dx, ingot.y, ingot.z + dz, dx * 0.2, 0.01, dz * 0.2);
        }
    }

    public boolean working() {
        return rate > 0L;
    }

    public boolean loaded() {
        return loaded;
    }

    /** The item standing on the turntable (client: as last synced). */
    public Item shown() {
        return shown;
    }

    public float spin(float partialTick) {
        float delta = spin - previousSpin;
        return previousSpin + (delta < 0.0F ? delta + 360.0F : delta) * partialTick;
    }

    /** How far the ingot on the turntable is activated, 0 to 1. */
    public float activation(float partialTick) {
        double shown = shownProgress + (rate > 0L ? rate * partialTick : 0.0);
        return (float) Math.clamp(shown / shownCost, 0.0, 1.0);
    }

    // ---- menu, diagnostics -------------------------------------------------------------------------------------

    @Override
    public AbstractContainerMenu createMenu(int containerId, Inventory inventory, Player player) {
        return new PhotonActivatorMenu(containerId, inventory, this);
    }

    @Override
    public boolean handleMenuButton(int id) {
        if (!sides.press(id)) {
            return false;
        }
        facesChanged();
        return true;
    }

    @Override
    public int menuValue(int index) {
        return switch (index) {
            case STATUS -> status.ordinal();
            case PROGRESS -> BeamMath.clampToInt(progress);
            case COST -> BeamMath.clampToInt(cost);
            case RATE -> BeamMath.clampToInt(rate);
            case BEAM -> BeamMath.clampToInt(beamFlux);
            case BEAM_STATE -> beamState;
            case PHOTONS -> BeamMath.clampToInt(photons);
            case PHOTON_CAPACITY -> PhotonConfig.ACTIVATOR_PHOTON_BUFFER.getAsInt();
            case ENERGY -> energy.amount();
            case ENERGY_CAPACITY -> energy.capacity();
            case ENERGY_USE -> PhotonConfig.ACTIVATOR_ENERGY_PER_TICK.getAsInt();
            case ITEM_SIDES -> sides.packedItems();
            case ENERGY_SIDES -> sides.energyMask();
            case AUTO_EJECT -> sides.autoEject() ? 1 : 0;
            case BATCH -> PhotonConfig.ACTIVATOR_BATCH.getAsInt();
            case MIN_BEAM -> PhotonConfig.ACTIVATOR_MIN_BEAM.getAsInt();
            case AUTO_PULL -> sides.autoPull() ? 1 : 0;
            default -> 0;
        };
    }

    /** Ticks one operation takes at {@code rate} photons per tick, as seconds with two decimals. */
    public static String operationSeconds(int cost, int rate) {
        return String.format(Locale.ROOT, "%.2f", Math.ceilDiv(cost, Math.max(1, rate)) / 20.0);
    }

    /** The beam line shared by the Detector and the GUI. */
    public static Component beamComponent(int state, int flux, int minimum) {
        return switch (state) {
            case BEAM_OK -> Component.translatable("photonfluxion.gui.value.activator_beam", flux);
            case BEAM_WEAK -> Component.translatable("photonfluxion.gui.value.activator_beam_weak", flux, minimum);
            case BEAM_TOO_MANY -> Component.translatable("photonfluxion.gui.value.activator_beam_too_many");
            default -> Component.translatable("photonfluxion.gui.value.activator_beam_none");
        };
    }

    /**
     * Ingredient fill, like a vanilla container ({@code AbstractContainerMenu#getRedstoneSignalFromContainer}): every
     * slot counts, so one full stack of nine reads 2. NeoForge's {@code ResourceHandlerUtil} helper averages only the
     * occupied slots instead, which would read 15 for that single stack.
     */
    @Override
    public int comparatorSignal() {
        if (ingredientSignal < 0) {
            ingredientSignal = readIngredients();
        }
        return ingredientSignal;
    }

    private int readIngredients() {
        float fill = 0.0F;
        for (int i = 0; i < ingredients.size(); i++) {
            int amount = ingredients.getAmountAsInt(i);
            if (amount > 0) {
                fill += (float) amount / ingredients.getResource(i).getMaxStackSize();
            }
        }
        return Mth.lerpDiscrete(fill / ingredients.size(), 0, 15);
    }

    @Override
    public List<Component> diagnostics() {
        int cost = BeamMath.clampToInt(Math.max(1L, this.cost));
        return List.of(
                line("status", status.component()),
                line("activator_beam", beamComponent(beamState, BeamMath.clampToInt(beamFlux), PhotonConfig.ACTIVATOR_MIN_BEAM.getAsInt())),
                line("activator_progress", progress * 100 / cost,
                        rate > 0 ? operationSeconds(cost, BeamMath.clampToInt(rate)) : "-"),
                line("buffer", photons, PhotonConfig.ACTIVATOR_PHOTON_BUFFER.getAsInt()),
                line("energy", energy.amount(), energy.capacity()),
                line("activator_ingots", count(ingredients), count(results)));
    }

    @Override
    public List<Component> storedContents() {
        return List.of(
                line("activator_ingots", count(ingredients), count(results)),
                line("buffer", photons, PhotonConfig.ACTIVATOR_PHOTON_BUFFER.getAsInt()),
                line("energy", energy.amount(), energy.capacity()));
    }

    // ---- removal, saving, sync ----------------------------------------------------------------------------------

    /** Broken: the ingots fall out. A wrench pick-up empties it first ({@link #clearContent}), as they go with the item. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            Containers.dropContents(level, pos, ingredients.copyToList());
            Containers.dropContents(level, pos, results.copyToList());
        }
    }

    @Override
    public void clearContent() {
        for (int i = 0; i < SLOTS; i++) {
            ingredients.set(i, ItemResource.EMPTY, 0);
            results.set(i, ItemResource.EMPTY, 0);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        energy.load(input, "energy");
        ingredients.deserialize(input.childOrEmpty("ingredients"));
        results.deserialize(input.childOrEmpty("results"));
        slotsChanged();
        sides.load(input);
        photons = Math.max(0L, input.getLongOr("photons", 0L));
        progress = Math.max(0L, input.getLongOr("progress", 0L));
        // only in the update tag (client)
        rate = Math.max(0L, input.getLongOr("rate", 0L));
        shownCost = Math.max(1L, input.getLongOr("cost", 1L));
        loaded = input.getBooleanOr("loaded", false);
        input.read("shown", BuiltInRegistries.ITEM.byNameCodec()).ifPresent(item -> shown = item);
        shownProgress = progress;
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        energy.save(output, "energy");
        ingredients.serialize(output.child("ingredients"));
        results.serialize(output.child("results"));
        sides.save(output);
        output.putLong("photons", photons);
        output.putLong("progress", progress);
    }

    /**
     * What the renderer animates, and the face configuration: capability queries are answered on the client too
     * (a cable or Powah's Ender Gate checks the FE face when it is placed), and they must agree with the server.
     * Slots reach the client through the menu.
     */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        // a chunk can be sent before the first tick after loading: work the cost out now, not from the field's default
        if (level instanceof ServerLevel server) {
            refresh(server);
        }
        TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, registries);
        output.putLong("progress", progress);
        output.putLong("rate", rate);
        output.putLong("cost", cost);
        output.putBoolean("loaded", isLoaded());
        output.store("shown", BuiltInRegistries.ITEM.byNameCodec(), shown);
        sides.save(output);
        return output.buildResult();
    }

    /**
     * Nine slots. Ingredients take plain items some activation recipe takes, so a batch always matches what
     * {@link #finish} extracts; results take anything, as only the machine fills them (pipes and the menu only take).
     */
    private final class Slots extends ItemStacksResourceHandler {
        private final boolean ingredient;

        Slots(boolean ingredient) {
            super(SLOTS);
            this.ingredient = ingredient;
        }

        @Override
        public boolean isValid(int index, ItemResource resource) {
            return !ingredient || resource.isComponentsPatchEmpty() && ActivationRecipes.isIngredient(level, resource.toStack());
        }

        /**
         * How many more items may fit at most, an empty slot being good for a whole stack. Asked for no more than that, a
         * transfer into full slots ends before it tries every slot of the inventory it takes from.
         */
        int room() {
            int room = 0;
            for (int i = 0; i < size(); i++) {
                room += Math.max(0, getCapacity(i, getResource(i)) - getAmountAsInt(i));
            }
            return room;
        }

        @Override
        protected void onContentsChanged(int index, ItemStack previousContents) {
            slotsChanged();
            setChanged();
        }
    }

    /**
     * What a face lets pipes do: insert, extract, or (combined) both. Like NeoForge's own sided container wrapper,
     * only the transfers are refused; contents, capacity and validity stay the real ones.
     */
    private static final class Access extends DelegatingResourceHandler<ItemResource> {
        private final boolean insert;
        private final boolean extract;

        Access(ResourceHandler<ItemResource> delegate, boolean insert, boolean extract) {
            super(delegate);
            this.insert = insert;
            this.extract = extract;
        }

        @Override
        public int insert(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return insert ? super.insert(index, resource, amount, transaction) : 0;
        }

        @Override
        public int insert(ItemResource resource, int amount, TransactionContext transaction) {
            return insert ? super.insert(resource, amount, transaction) : 0;
        }

        @Override
        public int extract(int index, ItemResource resource, int amount, TransactionContext transaction) {
            return extract ? super.extract(index, resource, amount, transaction) : 0;
        }

        @Override
        public int extract(ItemResource resource, int amount, TransactionContext transaction) {
            return extract ? super.extract(resource, amount, transaction) : 0;
        }
    }
}
