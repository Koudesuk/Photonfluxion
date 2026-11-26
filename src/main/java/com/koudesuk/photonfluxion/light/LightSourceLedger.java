package com.koudesuk.photonfluxion.light;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Shared light budget (design spec §3.3). One ledger per level, so equal positions in different dimensions
 * never mix. Each light source owns a fixed Photon/t budget; every collector that sees it holds a weight
 * (distance attenuation) and receives {@code budget * weight / max(1, totalWeight)}.
 * Hence the sum handed out for a source never exceeds its budget, no matter how many collectors watch it,
 * and the result does not depend on tick or iteration order. Transient: rebuilt by collector rescans.
 */
public final class LightSourceLedger {
    private static final Map<Level, LightSourceLedger> LEDGERS = new WeakHashMap<>();

    private final Long2ObjectOpenHashMap<Source> sources = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<LongSet> collectorSources = new Long2ObjectOpenHashMap<>();

    private static final class Source {
        double budget;
        final Long2DoubleOpenHashMap weights = new Long2DoubleOpenHashMap();

        double totalWeight() {
            double sum = 0.0;
            for (double w : weights.values()) {
                sum += w;
            }
            return sum;
        }
    }

    public static LightSourceLedger of(Level level) {
        return LEDGERS.computeIfAbsent(level, l -> new LightSourceLedger());
    }

    public void update(BlockPos collector, List<LightScanner.Candidate> candidates) {
        remove(collector);
        long c = collector.asLong();
        LongSet mine = new LongOpenHashSet();
        for (LightScanner.Candidate candidate : candidates) {
            long s = candidate.pos().asLong();
            Source source = sources.get(s);
            if (source == null) {
                source = new Source();
                sources.put(s, source);
            }
            source.budget = candidate.budget();
            source.weights.put(c, candidate.weight());
            mine.add(s);
        }
        if (!mine.isEmpty()) {
            collectorSources.put(c, mine);
        }
    }

    public void remove(BlockPos collector) {
        long c = collector.asLong();
        LongSet mine = collectorSources.remove(c);
        if (mine == null) {
            return;
        }
        for (long s : mine) {
            Source source = sources.get(s);
            if (source != null) {
                source.weights.remove(c);
                if (source.weights.isEmpty()) {
                    sources.remove(s);
                }
            }
        }
    }

    /** Photon/t allocated to this collector, before its own efficiency. */
    public double rate(BlockPos collector) {
        long c = collector.asLong();
        LongSet mine = collectorSources.get(c);
        if (mine == null) {
            return 0.0;
        }
        double rate = 0.0;
        for (long s : mine) {
            Source source = sources.get(s);
            rate += source.budget * source.weights.get(c) / Math.max(1.0, source.totalWeight());
        }
        return rate;
    }

    public int sourceCount(BlockPos collector) {
        LongSet mine = collectorSources.get(collector.asLong());
        return mine == null ? 0 : mine.size();
    }

    /** Calls {@code visitor} with every source within {@code range} of {@code center} and the collectors drawing from it. */
    public void forEachSourceNear(BlockPos center, double range, BiConsumer<BlockPos, List<BlockPos>> visitor) {
        double rangeSqr = range * range;
        for (Long2ObjectMap.Entry<Source> entry : sources.long2ObjectEntrySet()) {
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (pos.distSqr(center) > rangeSqr) {
                continue;
            }
            List<BlockPos> collectors = new ArrayList<>();
            for (long c : entry.getValue().weights.keySet()) {
                collectors.add(BlockPos.of(c));
            }
            visitor.accept(pos, collectors);
        }
    }

    /** True when at least one of this collector's sources is also watched by another collector. */
    public boolean isShared(BlockPos collector) {
        LongSet mine = collectorSources.get(collector.asLong());
        if (mine == null) {
            return false;
        }
        for (long s : mine) {
            if (sources.get(s).weights.size() > 1) {
                return true;
            }
        }
        return false;
    }
}
