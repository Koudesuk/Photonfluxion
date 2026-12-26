package com.koudesuk.photonfluxion.light;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.BiConsumer;

import org.jspecify.annotations.Nullable;

import it.unimi.dsi.fastutil.longs.Long2DoubleOpenHashMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectMap;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;

/**
 * Shared light budget (design spec §3.3). One ledger per level, so equal positions in different dimensions
 * never mix. Each light source owns a fixed Photon/t budget; every collector that sees it holds a weight
 * (distance attenuation) and receives {@code budget * weight / max(1, totalWeight)}.
 * Hence the sum handed out for a source never exceeds its budget, no matter how many collectors watch it,
 * and the result does not depend on tick or iteration order. Transient: rebuilt by collector rescans.
 * <p>
 * Collectors ask for their share every tick, but it only changes along with one of their sources, so it is kept until then.
 */
public final class LightSourceLedger {
    private static final Map<Level, LightSourceLedger> LEDGERS = new WeakHashMap<>();

    private final Long2ObjectOpenHashMap<Source> sources = new Long2ObjectOpenHashMap<>();
    private final Long2ObjectOpenHashMap<Collector> collectors = new Long2ObjectOpenHashMap<>();

    /**
     * What a collector gets out of all its {@code sources}, in Photon/t before its own efficiency. It {@code isShared} when at
     * least one of them is also watched by another collector.
     */
    public record Share(int sources, boolean isShared, double rate) {
        private static final Share NONE = new Share(0, false, 0.0);
    }

    private static final class Source {
        double budget;
        double totalWeight;
        final Long2DoubleOpenHashMap weights = new Long2DoubleOpenHashMap();
    }

    private static final class Collector {
        final List<LightScanner.Candidate> found;
        /** Null when one of its sources has changed since. */
        @Nullable Share share;

        Collector(List<LightScanner.Candidate> found) {
            this.found = found;
        }
    }

    public static LightSourceLedger of(Level level) {
        return LEDGERS.computeIfAbsent(level, l -> new LightSourceLedger());
    }

    public void update(BlockPos collector, List<LightScanner.Candidate> candidates) {
        long c = collector.asLong();
        if (isKnown(collectors.get(c), candidates)) {
            return;
        }
        remove(collector);
        if (candidates.isEmpty()) {
            return;
        }
        collectors.put(c, new Collector(candidates));
        for (LightScanner.Candidate candidate : candidates) {
            long s = candidate.pos().asLong();
            Source source = sources.get(s);
            if (source == null) {
                source = new Source();
                sources.put(s, source);
            }
            source.budget = candidate.budget();
            source.weights.put(c, candidate.weight());
            changed(source);
        }
    }

    /** Whether that is what the collector found the last time, and nobody else has found any of it to be different meanwhile. */
    private boolean isKnown(@Nullable Collector known, List<LightScanner.Candidate> candidates) {
        if (known == null || !known.found.equals(candidates)) {
            return false;
        }
        for (LightScanner.Candidate candidate : candidates) {
            if (sources.get(candidate.pos().asLong()).budget != candidate.budget()) {
                return false;
            }
        }
        return true;
    }

    public void remove(BlockPos collector) {
        long c = collector.asLong();
        Collector gone = collectors.remove(c);
        if (gone == null) {
            return;
        }
        for (LightScanner.Candidate candidate : gone.found) {
            long s = candidate.pos().asLong();
            Source source = sources.get(s);
            source.weights.remove(c);
            if (source.weights.isEmpty()) {
                sources.remove(s);
            } else {
                changed(source);
            }
        }
    }

    /** Everybody who draws from it gets another share now. */
    private void changed(Source source) {
        double total = 0.0;
        for (double weight : source.weights.values()) {
            total += weight;
        }
        source.totalWeight = total;
        for (long c : source.weights.keySet()) {
            collectors.get(c).share = null;
        }
    }

    public Share share(BlockPos collector) {
        Collector mine = collectors.get(collector.asLong());
        if (mine == null) {
            return Share.NONE;
        }
        if (mine.share == null) {
            mine.share = shareOf(mine);
        }
        return mine.share;
    }

    private Share shareOf(Collector collector) {
        double rate = 0.0;
        boolean shared = false;
        for (LightScanner.Candidate candidate : collector.found) {
            Source source = sources.get(candidate.pos().asLong());
            rate += source.budget * candidate.weight() / Math.max(1.0, source.totalWeight);
            shared |= source.weights.size() > 1;
        }
        return new Share(collector.found.size(), shared, rate);
    }

    /** Calls {@code visitor} with every source within {@code range} of {@code center} and the collectors drawing from it. */
    public void forEachSourceNear(BlockPos center, double range, BiConsumer<BlockPos, List<BlockPos>> visitor) {
        double rangeSqr = range * range;
        for (Long2ObjectMap.Entry<Source> entry : sources.long2ObjectEntrySet()) {
            BlockPos pos = BlockPos.of(entry.getLongKey());
            if (pos.distSqr(center) > rangeSqr) {
                continue;
            }
            List<BlockPos> drawing = new ArrayList<>();
            for (long c : entry.getValue().weights.keySet()) {
                drawing.add(BlockPos.of(c));
            }
            visitor.accept(pos, drawing);
        }
    }
}
