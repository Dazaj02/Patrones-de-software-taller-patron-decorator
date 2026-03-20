package core.applicationservice.gameservices;

import core.domain.monster.BasicMonster;
import core.domain.monster.Monster;
import core.domain.tower.BaseTower;
import core.domain.tower.FrostModule;
import core.domain.tower.RapidFireModule;
import core.domain.tower.Tower;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * Application service that manages the in-memory game state for towers and monsters.
 *
 * It also exposes a very simple Plants-vs-Zombies style lane simulation.
 */
public class GameService {

    private final Map<Integer, Tower> towers = new ConcurrentHashMap<>();
    private final Map<Integer, Integer> towerLanes = new ConcurrentHashMap<>();

    private final Map<Integer, Monster> monsters = new ConcurrentHashMap<>();

    private final AtomicInteger towerIdGenerator = new AtomicInteger(1);
    private final AtomicInteger monsterIdGenerator = new AtomicInteger(1);

    // ----- Tower API (used by HTTP endpoints) -----

    public int buildBaseTower() {
        // Default lane 0 when created via HTTP
        return buildBaseTowerOnLane(0);
    }

    public int buildBaseTowerOnLane(int lane) {
        int id = towerIdGenerator.getAndIncrement();
        towers.put(id, new BaseTower());
        towerLanes.put(id, lane);
        return id;
    }

    public Tower getTower(int id) {
        return towers.get(id);
    }

    public Integer getTowerLane(int id) {
        return towerLanes.get(id);
    }

    public boolean upgradeTower(int id, String upgradeType) {
        Tower current = towers.get(id);
        if (current == null) {
            return false;
        }

        Tower upgraded;
        String normalized = upgradeType == null ? "" : upgradeType.trim().toUpperCase();

        switch (normalized) {
            case "FROST":
                upgraded = new FrostModule(current);
                break;
            case "RAPID_FIRE":
                upgraded = new RapidFireModule(current);
                break;
            default:
                return false;
        }

        towers.put(id, upgraded);
        return true;
    }

    // ----- Monster and simulation API (used by console interface) -----

    public int spawnMonsterOnLane(int lane, double health) {
        int id = monsterIdGenerator.getAndIncrement();
        Monster monster = new BasicMonster(id, lane, health);
        monsters.put(id, monster);
        return id;
    }

    public Map<Integer, Tower> getTowers() {
        return towers;
    }

    public Map<Integer, Integer> getTowerLanes() {
        return towerLanes;
    }

    public Map<Integer, Monster> getMonsters() {
        return monsters;
    }

    /**
     * Simulates one round: each lane's towers deal their total damage to all monsters in that lane.
     * Dead monsters are removed. Returns a simple combat log.
     */
    public String simulateRound() {
        StringBuilder log = new StringBuilder();

        // Compute lanes in use (0..4 is enough for a simple PvZ-like layout)
        int minLane = 0;
        int maxLane = 4;

        for (int lane = minLane; lane <= maxLane; lane++) {
            double totalDamage = totalDamageForLane(lane);
            if (totalDamage <= 0.0) {
                continue;
            }

            List<Monster> monstersInLane = monstersInLane(lane);
            if (monstersInLane.isEmpty()) {
                continue;
            }

            log.append("Lane ").append(lane)
               .append(": towers deal ").append(totalDamage)
               .append(" damage to ").append(monstersInLane.size()).append(" monsters.\n");

            for (Monster m : monstersInLane) {
                double before = m.getHealth();
                m.takeDamage(totalDamage);
                log.append("  Monster ").append(m.getId())
                   .append(" HP ").append(before)
                   .append(" -> ").append(m.getHealth()).append("\n");
            }
        }

        // Remove dead monsters
        monsters.entrySet().removeIf(e -> e.getValue().isDead());

        if (log.length() == 0) {
            log.append("No combat this round.\n");
        }
        return log.toString();
    }

    private double totalDamageForLane(int lane) {
        double damage = 0.0;
        for (Map.Entry<Integer, Tower> entry : towers.entrySet()) {
            Integer towerLane = towerLanes.get(entry.getKey());
            if (towerLane != null && towerLane == lane) {
                damage += entry.getValue().getDamage();
            }
        }
        return damage;
    }

    private List<Monster> monstersInLane(int lane) {
        List<Monster> result = new ArrayList<>();
        for (Monster monster : monsters.values()) {
            if (monster.getLane() == lane) {
                result.add(monster);
            }
        }
        return result;
    }

    /**
     * Returns a small text summary of towers and monsters per lane,
     * to mimic a Plants-vs-Zombies style board.
     */
    public String getBoardStatus() {
        StringBuilder sb = new StringBuilder();
        sb.append("=== Board Status ===\n");

        for (int lane = 0; lane <= 4; lane++) {
            sb.append("Lane ").append(lane).append("\n");

            // Towers
            sb.append("  Towers: ");
            boolean anyTower = false;
            for (Map.Entry<Integer, Tower> e : towers.entrySet()) {
                Integer laneOfTower = towerLanes.get(e.getKey());
                if (laneOfTower != null && laneOfTower == lane) {
                    anyTower = true;
                    sb.append("[T").append(e.getKey())
                      .append(" dmg=").append(e.getValue().getDamage())
                      .append(" spd=").append(e.getValue().getAttackSpeed())
                      .append("] ");
                }
            }
            if (!anyTower) {
                sb.append("none");
            }
            sb.append("\n");

            // Monsters
            sb.append("  Monsters: ");
            List<Monster> monstersInLane = monstersInLane(lane);
            if (monstersInLane.isEmpty()) {
                sb.append("none");
            } else {
                for (Monster m : monstersInLane) {
                    sb.append("[M").append(m.getId())
                      .append(" hp=").append(m.getHealth())
                      .append("] ");
                }
            }
            sb.append("\n");
        }

        return sb.toString();
    }
}
