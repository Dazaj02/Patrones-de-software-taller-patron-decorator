package core.domain.tower;

/**
 * Base class for all tower decorators. It delegates to the wrapped tower.
 */
public abstract class TowerModuleDecorator implements Tower {

    protected final Tower wrappedTower;

    protected TowerModuleDecorator(Tower wrappedTower) {
        this.wrappedTower = wrappedTower;
    }

    @Override
    public String attack() {
        return wrappedTower.attack();
    }

    @Override
    public double getDamage() {
        return wrappedTower.getDamage();
    }

    @Override
    public double getAttackSpeed() {
        return wrappedTower.getAttackSpeed();
    }

    @Override
    public String getSpecialEffects() {
        return wrappedTower.getSpecialEffects();
    }
}
