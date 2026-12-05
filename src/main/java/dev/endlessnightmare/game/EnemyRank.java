package dev.endlessnightmare.game;

public enum EnemyRank {
    REGULAR_1(0.25D),
    REGULAR_2(0.50D),
    REGULAR_3(0.75D),
    REGULAR_4(1.00D),
    REGULAR_5(1.50D),
    REGULAR_6(2.00D),
    ELITE_1(2.50D),
    ELITE_2(3.00D),
    ELITE_3(4.00D),
    ELITE_4(5.00D),
    MINI_BOSS_1(10.00D),
    MINI_BOSS_2(12.50D),
    MINI_BOSS_3(15.00D),
    MINI_BOSS_4(17.50D),
    MINI_BOSS_5(20.00D),
    BOSS_1(20.00D),
    BOSS_2(25.00D),
    BOSS_3(30.00D),
    BOSS_4(40.00D),
    BOSS_5(50.00D);

    private final double reward;

    EnemyRank(double reward) {
        this.reward = reward;
    }

    public double reward() {
        return reward;
    }

    public static EnemyRank fromId(String id) {
        try {
            return valueOf(id);
        } catch (IllegalArgumentException exception) {
            return REGULAR_1;
        }
    }
}
