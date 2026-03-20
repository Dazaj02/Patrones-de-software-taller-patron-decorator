package core.domain.tower;

/**
 * Decorator that adds a frost effect and slightly reduces attack speed.
 */
public class FrostModule extends TowerModuleDecorator {

    public FrostModule(Tower wrappedTower) {
        super(wrappedTower);
    }

    @Override
    public String attack() {
        return wrappedTower.attack() + " Targets are slowed by frost.";
    }

    @Override
    public double getDamage() {
        return wrappedTower.getDamage();
    }

    @Override
    public double getAttackSpeed() {
        // Slightly slower attacks due to frost effect
        return wrappedTower.getAttackSpeed() * 0.9;
    }

    @Override
    public String getSpecialEffects() {
        String baseEffects = wrappedTower.getSpecialEffects();
        if (baseEffects == null || baseEffects.isBlank()) {
            return "Frost";
        }
        return baseEffects + ", Frost";
    }
}
