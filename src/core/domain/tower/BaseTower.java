package core.domain.tower;

/**
 * Concrete base implementation of a tower with default stats.
 */
public class BaseTower implements Tower {

    private final double damage;
    private final double attackSpeed;

    public BaseTower() {
        this.damage = 10.0;
        this.attackSpeed = 1.0;
    }

    @Override
    public String attack() {
        return "Base tower attacks for " + damage + " damage.";
    }

    @Override
    public double getDamage() {
        return damage;
    }

    @Override
    public double getAttackSpeed() {
        return attackSpeed;
    }

    @Override
    public String getSpecialEffects() {
        return "";
    }
}
