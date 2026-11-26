package com.koudesuk.photonfluxion.compat.cloth;

import java.util.Map;

import org.jspecify.annotations.Nullable;

import com.electronwill.nightconfig.core.UnmodifiableConfig;
import com.koudesuk.photonfluxion.config.PhotonConfig;

import me.shedaniel.clothconfig2.api.AbstractConfigListEntry;
import me.shedaniel.clothconfig2.api.ConfigBuilder;
import me.shedaniel.clothconfig2.api.ConfigCategory;
import me.shedaniel.clothconfig2.api.ConfigEntryBuilder;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Cloth Config screen (optional; without Cloth the NeoForge config screen is used). It is built by walking
 * {@link PhotonConfig#SPEC}, so every option, its default, range and comment appear without being listed here.
 * <p>
 * The options are SERVER config (per world, decided by the server): editable in singleplayer / on the LAN host,
 * read-only text on a remote server, and only a hint in the main menu where no world is loaded.
 */
public final class ClothConfigScreen {
    private static final String KEY = "photonfluxion.configuration.";

    public static Screen create(Screen parent) {
        ConfigBuilder builder = ConfigBuilder.create()
                .setParentScreen(parent)
                .setTitle(Component.translatable(KEY + "title"));
        ConfigEntryBuilder entries = builder.entryBuilder();
        if (!PhotonConfig.SPEC.isLoaded()) {
            builder.getOrCreateCategory(Component.translatable(KEY + "title"))
                    .addEntry(entries.startTextDescription(Component.translatable(KEY + "cloth.no_world")).build());
            return builder.build();
        }
        boolean editable = Minecraft.getInstance().isLocalServer();
        for (Map.Entry<String, Object> section : PhotonConfig.SPEC.getValues().valueMap().entrySet()) {
            if (!(section.getValue() instanceof UnmodifiableConfig values)) {
                continue;
            }
            ConfigCategory category = builder.getOrCreateCategory(Component.translatable(KEY + section.getKey()));
            if (!editable) {
                category.addEntry(entries.startTextDescription(
                        Component.translatable(KEY + "cloth.remote").withStyle(ChatFormatting.YELLOW)).build());
            }
            for (Object value : values.valueMap().values()) {
                if (value instanceof ModConfigSpec.ConfigValue<?> configValue) {
                    category.addEntry(editable ? field(entries, configValue) : readOnly(entries, configValue));
                }
            }
        }
        if (editable) {
            builder.setSavingRunnable(PhotonConfig.SPEC::save);
        }
        return builder.build();
    }

    private static AbstractConfigListEntry<?> field(ConfigEntryBuilder entries, ModConfigSpec.ConfigValue<?> value) {
        Component name = name(value);
        return switch (value) {
            case ModConfigSpec.BooleanValue v -> entries.startBooleanToggle(name, v.get())
                    .setDefaultValue(v.getDefault()).setTooltip(tooltip(v, null)).setSaveConsumer(v::set).build();
            case ModConfigSpec.IntValue v -> {
                ModConfigSpec.Range<Integer> range = v.getSpec().getRange();
                var field = entries.startIntField(name, v.get()).setDefaultValue(v.getDefault())
                        .setTooltip(tooltip(v, range)).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin(range.getMin()).setMax(range.getMax());
                }
                yield field.build();
            }
            case ModConfigSpec.LongValue v -> {
                ModConfigSpec.Range<Long> range = v.getSpec().getRange();
                var field = entries.startLongField(name, v.get()).setDefaultValue(v.getDefault())
                        .setTooltip(tooltip(v, range)).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin(range.getMin()).setMax(range.getMax());
                }
                yield field.build();
            }
            case ModConfigSpec.DoubleValue v -> {
                ModConfigSpec.Range<Double> range = v.getSpec().getRange();
                var field = entries.startDoubleField(name, v.get()).setDefaultValue(v.getDefault())
                        .setTooltip(tooltip(v, range)).setSaveConsumer(v::set);
                if (range != null) {
                    field.setMin(range.getMin()).setMax(range.getMax());
                }
                yield field.build();
            }
            default -> readOnly(entries, value);
        };
    }

    private static AbstractConfigListEntry<?> readOnly(ConfigEntryBuilder entries, ModConfigSpec.ConfigValue<?> value) {
        return entries.startTextDescription(Component.translatable(KEY + "cloth.value",
                        name(value).copy().withStyle(ChatFormatting.GRAY), String.valueOf(value.get())))
                .setTooltip(tooltip(value, null))
                .build();
    }

    private static Component name(ModConfigSpec.ConfigValue<?> value) {
        return Component.translatable(KEY + value.getPath().getLast());
    }

    /**
     * Description from the language file ({@code <key>.tooltip}, the same key the NeoForge screen uses; the spec
     * comment only if a language lacks it), then the allowed range.
     */
    private static Component[] tooltip(ModConfigSpec.ConfigValue<?> value, ModConfigSpec.@Nullable Range<?> range) {
        String comment = value.getSpec().getComment() == null ? "" : value.getSpec().getComment();
        Component description = Component.translatableWithFallback(KEY + value.getPath().getLast() + ".tooltip", comment);
        if (range == null) {
            return new Component[] {description};
        }
        return new Component[] {description,
                Component.translatable(KEY + "cloth.range", range.getMin(), range.getMax()).withStyle(ChatFormatting.GRAY)};
    }

    private ClothConfigScreen() {}
}
