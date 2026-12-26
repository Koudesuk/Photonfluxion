package com.koudesuk.photonfluxion.registry;

import com.koudesuk.photonfluxion.Photonfluxion;
import com.koudesuk.photonfluxion.item.CollisionChamberItem;
import com.koudesuk.photonfluxion.item.EntangledCrystalItem;
import com.koudesuk.photonfluxion.item.GuideBookItem;
import com.koudesuk.photonfluxion.item.InactivePhotoniumIngotItem;
import com.koudesuk.photonfluxion.item.PhotonAnalyzerItem;
import com.koudesuk.photonfluxion.item.PhotonDetectorItem;
import com.koudesuk.photonfluxion.item.PhotonRiderItem;
import com.koudesuk.photonfluxion.item.WrenchItem;

import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Photonfluxion.MODID);

    public static final DeferredItem<BlockItem> PHOTON_COLLECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTON_COLLECTOR);
    public static final DeferredItem<BlockItem> PHOTON_CONDENSER = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTON_CONDENSER);
    public static final DeferredItem<BlockItem> MIRROR = ITEMS.registerSimpleBlockItem(ModBlocks.MIRROR);
    public static final DeferredItem<CollisionChamberItem> COLLISION_CHAMBER = ITEMS.registerItem("collision_chamber",
            p -> new CollisionChamberItem(ModBlocks.COLLISION_CHAMBER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> PHOTON_ACTIVATOR = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTON_ACTIVATOR);
    public static final DeferredItem<PhotonAnalyzerItem> PHOTON_ANALYZER = ITEMS.registerItem("photon_analyzer",
            p -> new PhotonAnalyzerItem(ModBlocks.PHOTON_ANALYZER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> PHOTON_LIQUEFIER = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTON_LIQUEFIER);
    public static final DeferredItem<BlockItem> PHOTON_RELEASER = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTON_RELEASER);
    public static final DeferredItem<BlockItem> OPTICAL_SHUTTER = ITEMS.registerSimpleBlockItem(ModBlocks.OPTICAL_SHUTTER);
    public static final DeferredItem<BlockItem> HARD_LIGHT_PROJECTOR = ITEMS.registerSimpleBlockItem(ModBlocks.HARD_LIGHT_PROJECTOR);
    public static final DeferredItem<PhotonRiderItem> PHOTON_RIDER = ITEMS.registerItem("photon_rider",
            p -> new PhotonRiderItem(ModBlocks.PHOTON_RIDER.get(), p), p -> p.useBlockDescriptionPrefix());
    public static final DeferredItem<BlockItem> RIDER_CONTROLLER = ITEMS.registerSimpleBlockItem(ModBlocks.RIDER_CONTROLLER);
    public static final DeferredItem<BlockItem> ENTANGLED_MIRROR = ITEMS.registerSimpleBlockItem(ModBlocks.ENTANGLED_MIRROR);
    public static final DeferredItem<EntangledCrystalItem> ENTANGLED_PHOTON_CRYSTAL = ITEMS.registerItem("entangled_photon_crystal",
            EntangledCrystalItem::new, p -> p.stacksTo(EntangledCrystalItem.PAIR));
    public static final DeferredItem<PhotonDetectorItem> PHOTON_DETECTOR = ITEMS.registerItem("photon_detector",
            PhotonDetectorItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<WrenchItem> WRENCH = ITEMS.registerItem("wrench", WrenchItem::new, p -> p.stacksTo(1));
    public static final DeferredItem<InactivePhotoniumIngotItem> INACTIVE_PHOTONIUM_INGOT =
            ITEMS.registerItem("inactive_photonium_ingot", InactivePhotoniumIngotItem::new);
    public static final DeferredItem<Item> PHOTONIUM_INGOT = ITEMS.registerSimpleItem("photonium_ingot");
    public static final DeferredItem<BlockItem> PHOTONIUM_BLOCK = ITEMS.registerSimpleBlockItem(ModBlocks.PHOTONIUM_BLOCK);
    public static final DeferredItem<BlockItem> OPTICAL_GLASS = ITEMS.registerSimpleBlockItem(ModBlocks.OPTICAL_GLASS);
    /** A plain BucketItem on purpose: NeoForge gives exactly that class its fluid capability. */
    public static final DeferredItem<BucketItem> LIQUID_PHOTON_BUCKET = ITEMS.registerItem("liquid_photon_bucket",
            p -> new BucketItem(ModFluids.LIQUID_PHOTON.get(), p), p -> p.craftRemainder(Items.BUCKET).stacksTo(1));
    public static final DeferredItem<GuideBookItem> GUIDE_BOOK = ITEMS.registerItem("guide_book", GuideBookItem::new, p -> p.stacksTo(1));

    private ModItems() {}
}
