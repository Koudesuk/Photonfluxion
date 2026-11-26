package com.koudesuk.photonfluxion.energy;

import java.util.function.IntSupplier;

import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.TransferPreconditions;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.SnapshotJournal;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

/**
 * Transactional FE buffer whose limits are read from the server config on use (so config edits apply live and
 * nothing reads the config while block entities are constructed). External insert/extract go through
 * transactions; the owning machine changes the amount directly with {@link #add}/{@link #consume}.
 */
public final class EnergyBuffer implements EnergyHandler {
    private int energy;
    private final IntSupplier capacity;
    private final IntSupplier maxInsert;
    private final IntSupplier maxExtract;
    private final Runnable onChanged;
    private final SnapshotJournal<Integer> journal = new SnapshotJournal<>() {
        @Override
        protected Integer createSnapshot() {
            return energy;
        }

        @Override
        protected void revertToSnapshot(Integer snapshot) {
            energy = snapshot;
        }

        @Override
        protected void onRootCommit(Integer originalState) {
            if (energy != originalState) {
                onChanged.run();
            }
        }
    };

    public EnergyBuffer(IntSupplier capacity, IntSupplier maxInsert, IntSupplier maxExtract, Runnable onChanged) {
        this.capacity = capacity;
        this.maxInsert = maxInsert;
        this.maxExtract = maxExtract;
        this.onChanged = onChanged;
    }

    public int amount() {
        return energy;
    }

    public int capacity() {
        return capacity.getAsInt();
    }

    public int space() {
        return Math.max(0, capacity() - energy);
    }

    /** Internal generation, outside of transactions. Returns what fit. */
    public int add(int amount) {
        int added = Math.min(Math.max(0, amount), space());
        if (added > 0) {
            energy += added;
            onChanged.run();
        }
        return added;
    }

    /** Internal all-or-nothing consumption, outside of transactions. */
    public boolean consume(int amount) {
        if (amount < 0 || energy < amount) {
            return false;
        }
        if (amount > 0) {
            energy -= amount;
            onChanged.run();
        }
        return true;
    }

    @Override
    public long getAmountAsLong() {
        return energy;
    }

    @Override
    public long getCapacityAsLong() {
        return capacity();
    }

    @Override
    public int insert(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int inserted = Math.min(space(), Math.min(amount, maxInsert.getAsInt()));
        if (inserted > 0) {
            journal.updateSnapshots(transaction);
            energy += inserted;
        }
        return inserted;
    }

    @Override
    public int extract(int amount, TransactionContext transaction) {
        TransferPreconditions.checkNonNegative(amount);
        int extracted = Math.min(energy, Math.min(amount, maxExtract.getAsInt()));
        if (extracted > 0) {
            journal.updateSnapshots(transaction);
            energy -= extracted;
        }
        return extracted;
    }

    public void save(ValueOutput output, String key) {
        output.putInt(key, energy);
    }

    public void load(ValueInput input, String key) {
        energy = Math.max(0, input.getIntOr(key, 0));
    }
}
