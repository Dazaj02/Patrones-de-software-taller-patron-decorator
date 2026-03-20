package core.domain.monster;

/**
 * Represents a monster that walks along a lane and can be damaged by towers.
 */
public interface Monster {

    int getId();

    int getLane();

    double getHealth();

    void takeDamage(double amount);

    boolean isDead();
}
