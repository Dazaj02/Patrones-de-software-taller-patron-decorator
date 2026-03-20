package core.domain.tower;

/**
 * Decorator that increases attack speed and adjusts damage.
 */
public class RapidFireModule extends TowerModuleDecorator {

    public RapidFireModule(Tower wrappedTower) {
        super(wrappedTower);
    }

    @Override
    public String attack() {
        return wrappedTower.attack() + " Rapid fire mode activated.";
    }

    @Override
    public double getDamage() {
        // Slightly reduced damage per shot
        return wrappedTower.getDamage() * 0.9;
    }

    @Override
    public double getAttackSpeed() {
        // Higher attack speed
        return wrappedTower.getAttackSpeed() * 1.5;
    }

    @Override
    public String getSpecialEffects() {
        String baseEffects = wrappedTower.getSpecialEffects();
        if (baseEffects == null || baseEffects.isBlank()) {
            return "Rapid Fire";
        }
        return baseEffects + ", Rapid Fire";
    }
}
