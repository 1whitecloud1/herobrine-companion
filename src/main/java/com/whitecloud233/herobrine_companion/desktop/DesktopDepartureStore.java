package com.whitecloud233.herobrine_companion.desktop;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class DesktopDepartureStore extends SavedData {
    public record Departure(UUID owner, UUID hero, UUID token, CompoundTag snapshot, String dimension,
                            double x, double y, double z, float yaw, float pitch, int phase) {
        public Departure { snapshot = snapshot.copy(); }
        @Override public CompoundTag snapshot() { return snapshot.copy(); }
        public Departure phase(int value) { return new Departure(owner, hero, token, snapshot, dimension, x, y, z, yaw, pitch, value); }
    }

    private static final String FILE_NAME = "herobrine_desktop_departures";
    private final Map<UUID, Departure> departures = new HashMap<>();

    public static DesktopDepartureStore get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(new SavedData.Factory<>(DesktopDepartureStore::new, (root, registries) -> load(root), null), FILE_NAME);
    }

    public Departure find(UUID owner) { return departures.get(owner); }
    public Collection<Departure> all() { return new ArrayList<>(departures.values()); }
    public void put(Departure departure) { departures.put(departure.owner(), departure); setDirty(); }
    public void remove(UUID owner) { if (departures.remove(owner) != null) setDirty(); }
    public void flush(MinecraftServer server) {
        save(server.getWorldPath(net.minecraft.world.level.storage.LevelResource.ROOT).resolve("data").resolve(FILE_NAME + ".dat").toFile(), server.registryAccess());
    }

    @Override public void save(java.io.File destination, net.minecraft.core.HolderLookup.Provider registries) {
        if (!isDirty()) return;
        try {
            DesktopDepartureJournal.write(destination.toPath(), save(new CompoundTag(), registries));
            setDirty(false);
        } catch (java.io.IOException error) { throw new java.io.UncheckedIOException("Original departure record could not be saved", error); }
    }

    @Override public CompoundTag save(CompoundTag root, net.minecraft.core.HolderLookup.Provider registries) {
        ListTag entries = new ListTag();
        for (Departure departure : departures.values()) {
            CompoundTag tag = new CompoundTag();
            tag.putUUID("Owner", departure.owner()); tag.putUUID("Hero", departure.hero()); tag.putUUID("Token", departure.token());
            tag.put("Entity", departure.snapshot()); tag.putString("Dimension", departure.dimension());
            tag.putDouble("X", departure.x()); tag.putDouble("Y", departure.y()); tag.putDouble("Z", departure.z());
            tag.putFloat("Yaw", departure.yaw()); tag.putFloat("Pitch", departure.pitch()); tag.putInt("Phase", departure.phase());
            entries.add(tag);
        }
        root.put("Departures", entries);
        return root;
    }

    public static DesktopDepartureStore load(CompoundTag root) {
        DesktopDepartureStore store = new DesktopDepartureStore();
        ListTag entries = root.getList("Departures", Tag.TAG_COMPOUND);
        for (int i = 0; i < entries.size(); i++) {
            CompoundTag tag = entries.getCompound(i);
            if (!tag.hasUUID("Owner") || !tag.hasUUID("Hero") || !tag.hasUUID("Token")) continue;
            Departure entry = new Departure(tag.getUUID("Owner"), tag.getUUID("Hero"), tag.getUUID("Token"), tag.getCompound("Entity"),
                    tag.getString("Dimension"), tag.getDouble("X"), tag.getDouble("Y"), tag.getDouble("Z"), tag.getFloat("Yaw"), tag.getFloat("Pitch"), tag.getInt("Phase"));
            store.departures.put(entry.owner(), entry);
        }
        return store;
    }
}
