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
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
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
    private long nextWaveSpawnTick;
    private int wave;
    private int waveEnemiesToSpawn;
    private int waveEnemiesAlive;
    private boolean bossSpawnPending;
    private boolean miniBossSpawnPending;
    private int phase = Phase.WAITING_FOR_CORE.ordinal();
    private int warningMask;
    private int lastWarningMinute = -1;
    private boolean initialized;
    private boolean corePlaced;
    private boolean nightmareMode;
    private String nightmareEvent = "";
    private boolean failed;
    private int coreX;
    private int coreY;
    private int coreZ;
    private int coreHealth = 100;
    private final Map<UUID, Double> coins = new HashMap<>();
    private final Map<UUID, Double> researchPoints = new HashMap<>();
    private final Map<UUID, Set<String>> researchedTechnologies = new HashMap<>();
    private final Set<UUID> skipVotes = new HashSet<>();
    private final Map<String, Integer> turretUpgrades = new HashMap<>();

    private static final Factory<EndlessWorldData> FACTORY = new Factory<>(
            EndlessWorldData::new, EndlessWorldData::load, null);

    public static EndlessWorldData get(ServerLevel level) {
        return level.getServer().overworld().getDataStorage().computeIfAbsent(FACTORY, DATA_NAME);
    }

    private static EndlessWorldData load(CompoundTag tag, HolderLookup.Provider registries) {
        EndlessWorldData data = new EndlessWorldData();
        data.worldStartTick = tag.getLong("WorldStartTick");
        data.phaseEndTick = Math.max(0L, tag.getLong("PhaseEndTick"));
        data.nextWaveSpawnTick = Math.max(0L, tag.getLong("NextWaveSpawnTick"));
        data.wave = Math.max(0, tag.getInt("Wave"));
        data.waveEnemiesToSpawn = Math.max(0, Math.min(1_000_000, tag.getInt("WaveEnemiesToSpawn")));
        data.waveEnemiesAlive = Math.max(0, Math.min(1_000_000, tag.getInt("WaveEnemiesAlive")));
        data.bossSpawnPending = tag.getBoolean("BossSpawnPending");
        data.miniBossSpawnPending = tag.getBoolean("MiniBossSpawnPending");
        data.phase = Math.max(0, Math.min(Phase.values().length - 1, tag.getInt("Phase")));
        data.warningMask = tag.getInt("WarningMask");
        data.lastWarningMinute = tag.contains("LastWarningMinute") ? tag.getInt("LastWarningMinute") : -1;
        data.initialized = tag.getBoolean("Initialized");
        data.corePlaced = tag.getBoolean("CorePlaced");
        data.nightmareMode = tag.getBoolean("NightmareMode");
        data.nightmareEvent = tag.getString("NightmareEvent");
        data.failed = tag.getBoolean("Failed");
        data.coreX = tag.getInt("CoreX");
        data.coreY = tag.getInt("CoreY");
        data.coreZ = tag.getInt("CoreZ");
        data.coreHealth = Math.max(0, Math.min(100, tag.contains("CoreHealth") ? tag.getInt("CoreHealth") : (data.corePlaced ? 100 : 0)));
        if (data.initialized && data.worldStartTick < 0L) data.worldStartTick = 0L;
        if (data.failed || data.phase == Phase.FAILED.ordinal() || data.corePlaced && data.coreHealth == 0) {
            data.failed = true;
            data.phase = Phase.FAILED.ordinal();
        }
        if (data.bossSpawnPending) data.miniBossSpawnPending = false;
        if (data.phase != Phase.INVASION.ordinal()) {
            data.waveEnemiesToSpawn = 0;
            data.waveEnemiesAlive = 0;
            data.bossSpawnPending = false;
            data.miniBossSpawnPending = false;
        } else if ((data.bossSpawnPending || data.miniBossSpawnPending) && data.waveEnemiesToSpawn == 0) {
            data.waveEnemiesToSpawn = 1;
        }

        ListTag walletList = tag.getList("Wallets", Tag.TAG_COMPOUND);
        for (int i = 0; i < walletList.size(); i++) {
            CompoundTag wallet = walletList.getCompound(i);
            double balance = wallet.getDouble("Coins");
            if (wallet.hasUUID("Player") && Double.isFinite(balance) && balance >= 0.0D) data.coins.put(wallet.getUUID("Player"), balance);
        }
        ListTag researchList = tag.getList("ResearchWallets", Tag.TAG_COMPOUND);
        for (int i = 0; i < researchList.size(); i++) {
            CompoundTag wallet = researchList.getCompound(i);
            double points = wallet.getDouble("Points");
            if (wallet.hasUUID("Player") && Double.isFinite(points) && points >= 0.0D)
                data.researchPoints.put(wallet.getUUID("Player"), points);
            if (wallet.hasUUID("Player")) {
                Set<String> unlocked = new HashSet<>();
                ListTag entries = wallet.getList("Unlocked", Tag.TAG_STRING);
                for (int j = 0; j < entries.size(); j++) unlocked.add(entries.getString(j));
                if (!unlocked.isEmpty()) data.researchedTechnologies.put(wallet.getUUID("Player"), unlocked);
            }
        }
        ListTag upgradeList = tag.getList("TurretUpgrades", Tag.TAG_COMPOUND);
        for (int i = 0; i < upgradeList.size(); i++) {
            CompoundTag upgrade = upgradeList.getCompound(i);
            int level = Math.max(0, Math.min(3, upgrade.getInt("Level")));
            String dimension = upgrade.contains("Dimension", Tag.TAG_STRING)
                    ? upgrade.getString("Dimension") : "minecraft:overworld";
            if (level > 0) data.turretUpgrades.put(dimension + "|" + upgrade.getLong("Position"), level);
        }
        return data;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.putLong("WorldStartTick", worldStartTick);
        tag.putLong("PhaseEndTick", phaseEndTick);
        tag.putLong("NextWaveSpawnTick", nextWaveSpawnTick);
        tag.putInt("Wave", wave);
        tag.putInt("WaveEnemiesToSpawn", waveEnemiesToSpawn);
        tag.putInt("WaveEnemiesAlive", waveEnemiesAlive);
        tag.putBoolean("BossSpawnPending", bossSpawnPending);
        tag.putBoolean("MiniBossSpawnPending", miniBossSpawnPending);
        tag.putInt("Phase", phase);
        tag.putInt("WarningMask", warningMask);
        tag.putInt("LastWarningMinute", lastWarningMinute);
        tag.putBoolean("Initialized", initialized);
        tag.putBoolean("CorePlaced", corePlaced);
        tag.putBoolean("NightmareMode", nightmareMode);
        tag.putString("NightmareEvent", nightmareEvent);
        tag.putBoolean("Failed", failed);
        tag.putInt("CoreX", coreX);
        tag.putInt("CoreY", coreY);
        tag.putInt("CoreZ", coreZ);
        tag.putInt("CoreHealth", coreHealth);

        ListTag walletList = new ListTag();
        coins.forEach((uuid, amount) -> {
            CompoundTag wallet = new CompoundTag();
            wallet.putUUID("Player", uuid);
            wallet.putDouble("Coins", amount);
            walletList.add(wallet);
        });
        tag.put("Wallets", walletList);

        ListTag researchList = new ListTag();
        Set<UUID> researchPlayers = new HashSet<>(researchPoints.keySet());
        researchPlayers.addAll(researchedTechnologies.keySet());
        for (UUID player : researchPlayers) {
            CompoundTag wallet = new CompoundTag();
            wallet.putUUID("Player", player);
            wallet.putDouble("Points", getResearchPoints(player));
            ListTag unlocked = new ListTag();
            for (String key : researchedTechnologies.getOrDefault(player, Set.of())) unlocked.add(net.minecraft.nbt.StringTag.valueOf(key));
            wallet.put("Unlocked", unlocked);
            researchList.add(wallet);
        }
        tag.put("ResearchWallets", researchList);

        ListTag upgradeList = new ListTag();
        turretUpgrades.forEach((key, level) -> {
            int separator = key.lastIndexOf('|');
            if (separator <= 0) return;
            try {
                CompoundTag upgrade = new CompoundTag();
                upgrade.putString("Dimension", key.substring(0, separator));
                upgrade.putLong("Position", Long.parseLong(key.substring(separator + 1)));
                upgrade.putInt("Level", level);
                upgradeList.add(upgrade);
            } catch (NumberFormatException ignored) {
            }
        });
        tag.put("TurretUpgrades", upgradeList);
        return tag;
    }

    public void initialize(long gameTime, ServerLevel level) {
        if (initialized) {
            return;
        }
        nightmareMode = NightmareWorldSelection.consumeSelection();
        initialized = true;
        worldStartTick = gameTime;
        setDirty();
        level.players().forEach(player -> player.sendSystemMessage(
                Component.literal("Place your Base Core within " + ENConfig.BASE_PLACEMENT_MINUTES.get() + " minutes. Use /base to receive it.")));
    }

    public void tick(ServerLevel level) {
        if (!initialized || failed) {
            return;
        }
        if (!corePlaced) {
            long deadline = worldStartTick + (long) ENConfig.BASE_PLACEMENT_MINUTES.get() * TICKS_PER_MINUTE;
            long remainingTicks = Math.max(0L, deadline - level.getGameTime());
            int remainingMinutes = (int) ((remainingTicks + TICKS_PER_MINUTE - 1L) / TICKS_PER_MINUTE);
            boolean regularWarning = remainingMinutes > 10 && remainingMinutes % 5 == 0;
            boolean finalWarning = remainingMinutes > 0 && remainingMinutes <= 10
                    && (remainingMinutes % 2 == 0 || remainingMinutes == 1);
            if ((regularWarning || finalWarning) && lastWarningMinute != remainingMinutes) {
                lastWarningMinute = remainingMinutes;
                setDirty();
                broadcast(level, remainingMinutes + " minute" + (remainingMinutes == 1 ? "" : "s")
                        + " remain to place the Base Core.");
            }
            long elapsed = Math.max(0L, level.getGameTime() - worldStartTick);
            if (elapsed >= (long) ENConfig.BASE_PLACEMENT_MINUTES.get() * TICKS_PER_MINUTE) {
                fail(level, "The Base Core deadline expired.");
            }
            return;
        }

        if (getPhase() == Phase.PREPARATION && level.getGameTime() >= phaseEndTick) {
            startWave(level);
        } else if (getPhase() == Phase.INVASION && waveEnemiesToSpawn == 0 && waveEnemiesAlive == 0) {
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
        coreHealth = 100;
        wave = 0;
        phase = Phase.PREPARATION.ordinal();
        phaseEndTick = level.getGameTime() + ENConfig.PREPARATION_MINUTES.get() * TICKS_PER_MINUTE;
        setDirty();
    }

    public void moveCore(BlockPos pos) {
        if (!corePlaced || failed || getPhase() != Phase.PREPARATION) {
            return;
        }
        coreX = pos.getX();
        coreY = pos.getY();
        coreZ = pos.getZ();
        setDirty();
    }

    public boolean isNightmareMode() { return nightmareMode; }

    public boolean setNightmareMode(boolean enabled) {
        if (corePlaced || failed) return false;
        nightmareMode = enabled;
        setDirty();
        return true;
    }

    public String getNightmareEvent() { return nightmareEvent; }

    public boolean hasCore() {
        return corePlaced;
    }

    public BlockPos getCorePos() {
        return new BlockPos(coreX, coreY, coreZ);
    }

    private static String turretKey(ServerLevel level, BlockPos pos) {
        return level.dimension().location() + "|" + pos.asLong();
    }

    public int getTurretUpgrade(ServerLevel level, BlockPos pos) {
        return turretUpgrades.getOrDefault(turretKey(level, pos), 0);
    }

    public void setTurretUpgrade(ServerLevel level, BlockPos pos, int upgradeLevel) {
        String key = turretKey(level, pos);
        if (upgradeLevel <= 0) {
            if (turretUpgrades.remove(key) != null) setDirty();
        } else {
            int value = Math.min(3, upgradeLevel);
            if (!Integer.valueOf(value).equals(turretUpgrades.put(key, value))) setDirty();
        }
    }

    public void clearTurretUpgrade(ServerLevel level, BlockPos pos) {
        if (turretUpgrades.remove(turretKey(level, pos)) != null) setDirty();
    }

    public int getCoreHealth() {
        return coreHealth;
    }

    public int repairCore(int amount) {
        if (!corePlaced || failed || amount <= 0) {
            return 0;
        }
        int repaired = Math.min(amount, 100 - coreHealth);
        if (repaired > 0) {
            coreHealth += repaired;
            setDirty();
        }
        return repaired;
    }

    public void damageCore(ServerLevel level, int amount) {
        if (!corePlaced || failed || amount <= 0) {
            return;
        }
        coreHealth = Math.max(0, coreHealth - amount);
        setDirty();
        if (coreHealth == 0) {
            if (level.hasChunkAt(getCorePos())) {
                level.setBlock(getCorePos(), net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 3);
            }
            fail(level, "The Base Core has been destroyed.");
        } else if (coreHealth % 20 == 0) {
            broadcast(level, "Base Core integrity: " + coreHealth + "%");
        }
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

    public int getWaveEnemiesToSpawn() {
        return waveEnemiesToSpawn;
    }

    public int getWaveEnemiesAlive() {
        return waveEnemiesAlive;
    }

    public boolean hasBossPending() {
        return bossSpawnPending;
    }

    public void bossSpawned() {
        bossSpawnPending = false;
        setDirty();
    }

    public boolean hasMiniBossPending() {
        return miniBossSpawnPending;
    }

    public void miniBossSpawned() {
        miniBossSpawnPending = false;
        setDirty();
    }

    public int getWaveEnemiesRemaining() {
        return waveEnemiesToSpawn + waveEnemiesAlive;
    }

    public long getNextWaveSpawnTick() {
        return nextWaveSpawnTick;
    }

    public void waveEnemySpawned(long gameTime) {
        if (waveEnemiesToSpawn > 0) {
            waveEnemiesToSpawn--;
            waveEnemiesAlive++;
            nextWaveSpawnTick = gameTime + (nightmareMode ? 60L : 100L);
            setDirty();
        }
    }

    public void deferWaveSpawn(long gameTime) {
        deferWaveSpawn(gameTime, 20L);
    }

    public void deferWaveSpawn(long gameTime, long delay) {
        nextWaveSpawnTick = gameTime + Math.max(20L, delay);
        setDirty();
    }

    public void waveEnemyDied() {
        if (getPhase() == Phase.INVASION && waveEnemiesAlive > 0) {
            waveEnemiesAlive--;
            setDirty();
        }
    }

    public boolean isCorePlacementExpired(long gameTime) {
        return initialized && !corePlaced
                && gameTime >= worldStartTick + (long) ENConfig.BASE_PLACEMENT_MINUTES.get() * TICKS_PER_MINUTE;
    }

    public long getCoreDeadlineRemainingTicks(long gameTime) {
        if (!initialized || corePlaced) {
            return 0L;
        }
        return Math.max(0L, worldStartTick + (long) ENConfig.BASE_PLACEMENT_MINUTES.get() * TICKS_PER_MINUTE - gameTime);
    }

    public long getRemainingTicks(long gameTime) {
        return Math.max(0L, phaseEndTick - gameTime);
    }

    public int voteSkipPreparation(ServerLevel level, ServerPlayer voter) {
        if (getPhase() != Phase.PREPARATION || (voter.isSpectator() || voter.isCreative())) return -1;
        Set<UUID> eligible = new HashSet<>();
        for (ServerPlayer player : level.getServer().getPlayerList().getPlayers()) {
            if (player.isAlive() && !player.isSpectator() && !player.isCreative()) eligible.add(player.getUUID());
        }
        if (eligible.isEmpty()) return -1;
        skipVotes.retainAll(eligible);
        skipVotes.add(voter.getUUID());
        int required = eligible.size() / 2 + 1;
        if (skipVotes.size() >= required) {
            skipVotes.clear();
            startWave(level);
            return 0;
        }
        return required - skipVotes.size();
    }

    public double getCoins(UUID player) {
        return coins.getOrDefault(player, 0.0D);
    }

    public double getResearchPoints(UUID player) { return researchPoints.getOrDefault(player, 0.0D); }

    public void addResearchPoints(UUID player, double amount) {
        if (!Double.isFinite(amount) || amount <= 0.0D) return;
        double current = getResearchPoints(player);
        double updated = current + amount;
        if (!Double.isFinite(updated)) updated = Double.MAX_VALUE;
        researchPoints.put(player, updated);
        setDirty();
    }

    public boolean spendResearchPoints(UUID player, double amount) {
        double balance = getResearchPoints(player);
        if (!Double.isFinite(amount) || amount <= 0.0D || balance < amount) return false;
        researchPoints.put(player, balance - amount);
        setDirty();
        return true;
    }

    public boolean hasResearch(UUID player, String key) {
        return researchedTechnologies.getOrDefault(player, Set.of()).contains(key);
    }

    public boolean hasAnyResearch(String key) {
        for (Set<String> unlocked : researchedTechnologies.values()) {
            if (unlocked.contains(key)) return true;
        }
        return false;
    }

    public boolean unlockResearch(UUID player, String key) {
        if (hasResearch(player, key)) return false;
        researchedTechnologies.computeIfAbsent(player, ignored -> new HashSet<>()).add(key);
        setDirty();
        return true;
    }

    public void addCoins(UUID player, double amount) {
        if (amount <= 0.0D || !Double.isFinite(amount)) {
            return;
        }
        double current = getCoins(player);
        if (!Double.isFinite(current) || current < 0.0D) current = 0.0D;
        double updated = current + amount;
        if (!Double.isFinite(updated)) return;
        coins.put(player, updated);
        setDirty();
    }

    public boolean spendCoins(UUID player, double amount) {
        double balance = getCoins(player);
        if (amount <= 0.0D || !Double.isFinite(amount) || !Double.isFinite(balance)
                || balance < 0.0D || balance + 1.0E-8D < amount) {
            return false;
        }
        coins.put(player, Math.max(0.0D, balance - amount));
        setDirty();
        return true;
    }

    public void failWorld(ServerLevel level, String reason) {
        fail(level, reason);
    }

    private void startWave(ServerLevel level) {
        skipVotes.clear();
        wave++;
        phase = Phase.INVASION.ordinal();
        waveEnemiesToSpawn = getWaveEnemyCount(wave);
        nightmareEvent = "";
        if (nightmareMode) {
            waveEnemiesToSpawn = Math.min(1_000_000, (int) Math.ceil(waveEnemiesToSpawn * (1.25D + Math.min(0.25D, wave / 400.0D))));
            if (wave % 8 == 0 || level.random.nextFloat() < 0.08F) {
                nightmareEvent = wave % 3 == 0 ? "BLACKOUT_ASSAULT" : "BREACHING_SURGE";
                waveEnemiesToSpawn = Math.min(1_000_000, waveEnemiesToSpawn + Math.max(2, wave / 12));
            }
        }
        bossSpawnPending = isBossMilestone(wave) || (wave >= 10 && level.random.nextFloat() < 0.02F);
        miniBossSpawnPending = !bossSpawnPending
                && (nightmareMode && wave % 8 == 0 || wave >= 10 && wave % 10 == 0 || wave >= 15 && level.random.nextFloat() < (nightmareMode ? 0.07F : 0.04F));
        if (bossSpawnPending || miniBossSpawnPending) {
            waveEnemiesToSpawn++;
        }
        waveEnemiesAlive = 0;
        nextWaveSpawnTick = level.getGameTime();
        phaseEndTick = 0L;
        setDirty();
        broadcast(level, "Invasion " + wave + " has begun." + (nightmareMode && !nightmareEvent.isEmpty()
                ? " Nightmare event: " + (nightmareEvent.equals("BLACKOUT_ASSAULT") ? "Blackout Assault." : "Breaching Surge.") : ""));
    }

    private boolean isBossMilestone(int currentWave) {
        return currentWave == 25 || currentWave == 50 || currentWave >= 100 && currentWave % 50 == 0;
    }

    private int getWaveEnemyCount(int currentWave) {
        if (currentWave <= 25) return 2 + currentWave / 5;
        if (currentWave <= 50) return 7 + (currentWave - 25) / 3;
        if (currentWave <= 100) return 15 + (currentWave - 50) / 2;
        if (currentWave <= 200) return 40 + (currentWave - 100) / 4;
        if (currentWave <= 500) return 65 + (currentWave - 200) / 5;
        return 125 + (currentWave - 500) / 8;
    }

    private void finishWave(ServerLevel level) {
        skipVotes.clear();
        phase = Phase.PREPARATION.ordinal();
        phaseEndTick = level.getGameTime() + ENConfig.PREPARATION_MINUTES.get() * TICKS_PER_MINUTE;
        setDirty();
        broadcast(level, "Invasion " + wave + " repelled. " + ENConfig.PREPARATION_MINUTES.get() + " minutes to prepare. Use /skip to begin early.");
    }

    private void fail(ServerLevel level, String reason) {
        if (failed) {
            return;
        }
        skipVotes.clear();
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
