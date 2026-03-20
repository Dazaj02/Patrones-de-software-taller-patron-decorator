package core.domain.monster;

/**
 * Simple implementation of a monster.
 */
public class BasicMonster implements Monster {

    private final int id;
    private final int lane;
    private double health;

    public BasicMonster(int id, int lane, double health) {
        this.id = id;
        this.lane = lane;
        this.health = health;
    }

    @Override
    public int getId() {
        return id;
    }

    @Override
    public int getLane() {
        return lane;
    }

    @Override
    public double getHealth() {
        return health;
    }

    @Override
    public void takeDamage(double amount) {
        if (amount < 0) {
            return;
        }
        health -= amount;
        if (health < 0) {
            health = 0;
        }
    }

    @Override
    public boolean isDead() {
        return health <= 0.0;
    }
}
