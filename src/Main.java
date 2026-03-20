import core.applicationservice.gameservices.GameService;
import infrastructure.http.HttpServerLauncher;

import java.net.BindException;
import java.util.Scanner;

/**
 * Entry point.
 *
 * Starts an HTTP server if possible and also provides a simple
 * Plants-vs-Zombies style console interface to create towers and monsters
 * and simulate attack rounds.
 */
public class Main {

    public static void main(String[] args) throws Exception {
        GameService gameService = new GameService();

        // Try to start the HTTP server, but do not fail if the port is busy.
        try {
            HttpServerLauncher serverLauncher = new HttpServerLauncher(gameService);
            new Thread(() -> {
                try {
                    serverLauncher.start(8080);
                } catch (Exception e) {
                    System.out.println("HTTP server not started: " + e.getMessage());
                }
            }).start();
        } catch (Exception e) {
            if (e.getCause() instanceof BindException) {
                System.out.println("Port 8080 is already in use. Skipping HTTP server.");
            } else {
                System.out.println("Could not start HTTP server: " + e.getMessage());
            }
        }
        // If there is no interactive console (for example when launched from an
        // IDE task), skip the console game and rely only on the web UI.
        if (System.console() == null) {
            System.out.println("No interactive console detected. Skipping console game.");
            System.out.println("Open http://localhost:8080/ in your browser to play.");
        } else {
            runConsoleGame(gameService);
        }
    }

    private static void runConsoleGame(GameService gameService) {
        Scanner scanner = new Scanner(System.in);

        System.out.println("Welcome to the Tower Defense simulator (PvZ-style lanes).\n");

        boolean running = true;
        while (running) {
            System.out.println("Choose an option:");
            System.out.println("1) Place base tower on a lane");
            System.out.println("2) Upgrade a tower (FROST / RAPID_FIRE)");
            System.out.println("3) Spawn a monster on a lane");
            System.out.println("4) Simulate one round");
            System.out.println("5) Show board status");
            System.out.println("0) Exit");
            System.out.print("> ");

            String choice = scanner.nextLine().trim();

            switch (choice) {
                case "1":
                    System.out.print("Enter lane (0-4): ");
                    int lane = parseInt(scanner.nextLine(), 0);
                    int towerId = gameService.buildBaseTowerOnLane(lane);
                    System.out.println("Placed base tower T" + towerId + " on lane " + lane + ".\n");
                    break;
                case "2":
                    System.out.print("Enter tower id to upgrade: ");
                    int upId = parseInt(scanner.nextLine(), -1);
                    System.out.print("Enter upgrade type (FROST / RAPID_FIRE): ");
                    String upType = scanner.nextLine().trim();
                    boolean upgraded = gameService.upgradeTower(upId, upType);
                    if (upgraded) {
                        System.out.println("Tower T" + upId + " upgraded with " + upType + ".\n");
                    } else {
                        System.out.println("Could not upgrade tower. Check id and type.\n");
                    }
                    break;
                case "3":
                    System.out.print("Enter lane (0-4): ");
                    int mLane = parseInt(scanner.nextLine(), 0);
                    System.out.print("Enter monster health (e.g. 30): ");
                    double hp = parseDouble(scanner.nextLine(), 30.0);
                    int mId = gameService.spawnMonsterOnLane(mLane, hp);
                    System.out.println("Spawned monster M" + mId + " on lane " + mLane + " with HP " + hp + ".\n");
                    break;
                case "4":
                    String log = gameService.simulateRound();
                    System.out.println(log);
                    break;
                case "5":
                    String status = gameService.getBoardStatus();
                    System.out.println(status);
                    break;
                case "0":
                    running = false;
                    System.out.println("Exiting game. Bye!");
                    break;
                default:
                    System.out.println("Unknown option. Try again.\n");
            }
        }

        scanner.close();
    }

    private static int parseInt(String value, int defaultValue) {
        try {
            return Integer.parseInt(value.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }

    private static double parseDouble(String value, double defaultValue) {
        try {
            return Double.parseDouble(value.trim());
        } catch (Exception e) {
            return defaultValue;
        }
    }
}
