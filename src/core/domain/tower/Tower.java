package core.domain.tower;

/**
 * Represents a basic tower in the game.
 */
public interface Tower {

    String attack();

    double getDamage();

    double getAttackSpeed();

    String getSpecialEffects();
}
