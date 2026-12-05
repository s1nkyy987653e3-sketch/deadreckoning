package com.deadreckoning.sonar;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.UUID;

public class SignalFlareSavedData extends SavedData {
    public static final String DATA_NAME = "deadreckoning_signal_flares";
    public static final long DEFAULT_DURATION_TICKS = 6000L; // 5 minutes
    public static final int MAX_ACTIVE_FLARES = 16;

    private static final String TAG_FLARES = "Flares";
    private static final String TAG_ID = "Id";
    private static final String TAG_X = "X";
    private static final String TAG_Y = "Y";
    private static final String TAG_Z = "Z";
    private static final String TAG_LABEL = "Label";
    private static final String TAG_PLACER = "Placer";
    private static final String TAG_EXPIRES = "ExpiresAt";

    private final List<FlareEntry> flares = new ArrayList<>();

    public SignalFlareSavedData() {
    }

    public static SignalFlareSavedData get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(
                SignalFlareSavedData::load,
                SignalFlareSavedData::new,
                DATA_NAME
        );
    }

    public static SignalFlareSavedData load(CompoundTag tag) {
        SignalFlareSavedData data = new SignalFlareSavedData();
        ListTag list = tag.getList(TAG_FLARES, Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entryTag = list.getCompound(i);
            UUID id = entryTag.hasUUID(TAG_ID) ? entryTag.getUUID(TAG_ID) : UUID.randomUUID();
            BlockPos pos = new BlockPos(
                    entryTag.getInt(TAG_X),
                    entryTag.getInt(TAG_Y),
                    entryTag.getInt(TAG_Z)
            );
            String label = entryTag.getString(TAG_LABEL);
            String placer = entryTag.getString(TAG_PLACER);
            long expiresAt = entryTag.getLong(TAG_EXPIRES);
            data.flares.add(new FlareEntry(id, pos, label.isEmpty() ? "Маяк" : label, placer, expiresAt));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (FlareEntry entry : flares) {
            CompoundTag entryTag = new CompoundTag();
            entryTag.putUUID(TAG_ID, entry.id());
            entryTag.putInt(TAG_X, entry.pos().getX());
            entryTag.putInt(TAG_Y, entry.pos().getY());
            entryTag.putInt(TAG_Z, entry.pos().getZ());
            entryTag.putString(TAG_LABEL, entry.label());
            entryTag.putString(TAG_PLACER, entry.placerName());
            entryTag.putLong(TAG_EXPIRES, entry.expiresAtGameTime());
            list.add(entryTag);
        }
        tag.put(TAG_FLARES, list);
        return tag;
    }

    public FlareEntry addOrRefreshFlare(BlockPos pos, String label, String placerName, long currentGameTime) {
        BlockPos immutablePos = pos.immutable();
        flares.removeIf(existing -> existing.pos().equals(immutablePos));

        while (flares.size() >= MAX_ACTIVE_FLARES) {
            flares.remove(0);
        }

        FlareEntry entry = new FlareEntry(
                UUID.randomUUID(),
                immutablePos,
                label,
                placerName,
                currentGameTime + DEFAULT_DURATION_TICKS
        );
        flares.add(entry);
        setDirty();
        return entry;
    }

    public boolean removeAt(BlockPos pos) {
        boolean removed = flares.removeIf(entry -> entry.pos().equals(pos));
        if (removed) {
            setDirty();
        }
        return removed;
    }

    public int clearAll() {
        int count = flares.size();
        if (count > 0) {
            flares.clear();
            setDirty();
        }
        return count;
    }

    public boolean pruneExpired(long currentGameTime) {
        boolean changed = false;
        Iterator<FlareEntry> iterator = flares.iterator();
        while (iterator.hasNext()) {
            FlareEntry entry = iterator.next();
            if (currentGameTime >= entry.expiresAtGameTime()) {
                iterator.remove();
                changed = true;
            }
        }
        if (changed) {
            setDirty();
        }
        return changed;
    }

    public List<FlareEntry> getFlares() {
        return Collections.unmodifiableList(flares);
    }

    public record FlareEntry(
            UUID id,
            BlockPos pos,
            String label,
            String placerName,
            long expiresAtGameTime
    ) {
        public int remainingSeconds(long currentGameTime) {
            long ticksLeft = Math.max(0L, expiresAtGameTime - currentGameTime);
            return (int) Math.ceil(ticksLeft / 20.0D);
        }
    }
}
