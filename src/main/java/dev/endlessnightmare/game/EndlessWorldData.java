package dev.endlessnightmare.game;

import dev.endlessnightmare.EndlessNightmare;
import dev.endlessnightmare.config.ENConfig;
import dev.endlessnightmare.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class EndlessWorldData extends SavedData {
    private static final String DATA_NAME = EndlessNightmare.MOD_ID + "_world";
    private static final int TICKS_PER_MINUTE = 1200;

    public enum Phase {
        WAITING_FOR_CORE,
        PREPARATION,
        INVASION,
        FAILED
    }

    private long worldStartTick = -1L;
    private long phaseEndTick;
    private int wave;
    private int phase = Phase.WAITING_FOR_CORE.ordinal();
    private int warningMask;
    private boolean initialized;
    private boolean corePlaced;
    private boolean failed;
    private int coreX;
    private int coreY;
    private int coreZ;
    private final Map<UUID, Double> coins = new HashMap<>();

    private static final Factory<EndlessWorldData> FACTORY = new Factory<>(
            EndlessWorldData::new, EndlessWorldData::load, null);

    public static EndlessWorldData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static EndlessWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        EndlessWorldData data = new EndlessWorldData();
        data.worldStartTick = tag.getLong("WorldStartTick");
        data.phaseEndTick = tag.getLong("PhaseEndTick");
        data.wave = tag.getInt("Wave");
        data.phase = tag.getInt("Phase");
        data.warningMask = tag.getInt("WarningMask");
        data.initialized = tag.getBoolean("Initialized");
        data.corePlaced = tag.getBoolean("CorePlaced");
        data.failed = tag.getBoolean("Failed");
        data.coreX = tag.getInt("CoreX");
        data.coreY = tag.getInt("CoreY");
        data.coreZ = tag.getInt("CoreZ");

        ListTag walletList = tag.getList("Wallets", Tag.TAG_COMPOUND);
        for (int i = 0; i < walletList.size(); i++) {
            CompoundTag wallet = walletList.getCompound(i);
            data.coins.put(wallet.getUUID("Player"), wallet.getDouble("Coins"));
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("WorldStartTick", worldStartTick);
        tag.putLong("PhaseEndTick", phaseEndTick);
        tag.putInt("Wave", wave);
        tag.putInt("Phase", phase);
        tag.putInt("WarningMask", warningMask);
        tag.putBoolean("Initialized", initialized);
        tag.putBoolean("CorePlaced", corePlaced);
        tag.putBoolean("Failed", failed);
        tag.putInt("CoreX", coreX);
        tag.putInt("CoreY", coreY);
        tag.putInt("CoreZ", coreZ);

        ListTag walletList = new ListTag();
        coins.forEach((uuid, amount) -> {
            CompoundTag wallet = new CompoundTag();
            wallet.putUUID("Player", uuid);
            wallet.putDouble("Coins", amount);
            walletList.add(wallet);
        });
        tag.put("Wallets", walletList);
        return tag;
    }

    public void initialize(long gameTime, ServerLevel level) {
        if (initialized) {
            return;
        }
        initialized = true;
        worldStartTick = gameTime;
        setDirty();
        level.players().forEach(player -> player.sendSystemMessage(
                Component.literal("Place your Base Core within 30 minutes. Use /base to receive it.")));
    }

    public void tick(ServerLevel level) {
        if (!initialized || failed) {
            return;
        }
        if (!corePlaced) {
            long elapsed = Math.max(0L, level.getGameTime() - worldStartTick);
            int[] minutes = {25, 20, 15, 10, 8, 6, 4, 2, 1};
            for (int i = 0; i < minutes.length; i++) {
                long threshold = (30L - minutes[i]) * TICKS_PER_MINUTE;
                int bit = 1 << i;
                if (elapsed >= threshold && (warningMask & bit) == 0) {
                    warningMask |= bit;
                    setDirty();
                    broadcast(level, minutes[i] + " minute" + (minutes[i] == 1 ? "" : "s") + " remain to place the Base Core.");
                }
            }
            if (elapsed >= 30L * TICKS_PER_MINUTE) {
                fail(level, "The Base Core deadline expired.");
            }
            return;
        }

        Phase current = getPhase();
        if (current == Phase.PREPARATION && level.getGameTime() >= phaseEndTick) {
            startWave(level);
        } else if (current == Phase.INVASION && level.getGameTime() >= phaseEndTick) {
            finishWave(level);
        }

        if (corePlaced && level.hasChunkAt(getCorePos()) && !level.getBlockState(getCorePos()).is(ModBlocks.BASE_CORE.get())) {
            fail(level, "The Base Core has been destroyed.");
        }
    }

    public void setCore(ServerLevel level, BlockPos pos) {
        corePlaced = true;
        coreX = pos.getX();
        coreY = pos.getY();
        coreZ = pos.getZ();
        wave = 0;
        phase = Phase.PREPARATION.ordinal();
        phaseEndTick = level.getGameTime() + ENConfig.PREPARATION_MINUTES.get() * TICKS_PER_MINUTE;
        setDirty();
    }

    public boolean hasCore() {
        return corePlaced;
    }

    public BlockPos getCorePos() {
        return new BlockPos(coreX, coreY, coreZ);
    }

    public boolean isFailed() {
        return failed;
    }

    public Phase getPhase() {
        return Phase.values()[Math.max(0, Math.min(phase, Phase.values().length - 1))];
    }

    public int getWave() {
        return wave;
    }

    public long getRemainingTicks(long gameTime) {
        return Math.max(0L, phaseEndTick - gameTime);
    }

    public void skipPreparation(ServerLevel level) {
        if (getPhase() == Phase.PREPARATION) {
            startWave(level);
        }
    }

    public double getCoins(UUID player) {
        return coins.getOrDefault(player, 0.0D);
    }

    public void addCoins(UUID player, double amount) {
        if (amount <= 0.0D || !Double.isFinite(amount)) {
            return;
        }
        coins.merge(player, amount, Double::sum);
        setDirty();
    }

    public boolean spendCoins(UUID player, double amount) {
        if (amount <= 0.0D || !Double.isFinite(amount) || getCoins(player) + 1.0E-8D < amount) {
            return false;
        }
        coins.put(player, getCoins(player) - amount);
        setDirty();
        return true;
    }

    private void startWave(ServerLevel level) {
        wave++;
        phase = Phase.INVASION.ordinal();
        phaseEndTick = level.getGameTime() + getWaveDuration(wave);
        setDirty();
        broadcast(level, "Invasion " + wave + " has begun.");
    }

    private void finishWave(ServerLevel level) {
        phase = Phase.PREPARATION.ordinal();
        phaseEndTick = level.getGameTime() + ENConfig.PREPARATION_MINUTES.get() * TICKS_PER_MINUTE;
        setDirty();
        broadcast(level, "Invasion " + wave + " repelled. 15 minutes to prepare. Use /skip to begin early.");
    }

    private long getWaveDuration(int currentWave) {
        int minutes = currentWave <= 25 ? 3 : currentWave <= 50 ? 4 : currentWave <= 100 ? 5 : 6;
        return minutes * TICKS_PER_MINUTE;
    }

    private void fail(ServerLevel level, String reason) {
        if (failed) {
            return;
        }
        failed = true;
        phase = Phase.FAILED.ordinal();
        setDirty();
        broadcast(level, reason + " This world is locked.");
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            player.connection.disconnect(Component.literal(reason + " This world is locked."));
        }
    }

    private void broadcast(ServerLevel level, String message) {
        level.getServer().getPlayerList().broadcastSystemMessage(Component.literal(message), false);
    }
}
