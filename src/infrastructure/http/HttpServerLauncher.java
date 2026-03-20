package infrastructure.http;

import com.sun.net.httpserver.Headers;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import core.applicationservice.gameservices.GameService;
import core.domain.tower.Tower;

import java.io.IOException;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * HTTP server using com.sun.net.httpserver to expose:
 * - a small REST API for archers and monsters
 * - an embedded interactive web UI that shows lanes in real time.
 */
public class HttpServerLauncher {

    private final GameService gameService;

    public HttpServerLauncher(GameService gameService) {
        this.gameService = gameService;
    }

    public void start(int port) throws IOException {
        HttpServer server = HttpServer.create(new InetSocketAddress(port), 0);

        // Web UI and JSON API
        server.createContext("/", this::handleIndexPage);

        // Archers (towers)
        server.createContext("/api/tower/build", this::handleBuildArcher);
        server.createContext("/api/tower", this::handleTowerWithId);

        // Board status (lanes with archers and monsters)
        server.createContext("/api/board", this::handleBoardState);

        // Monsters and waves
        server.createContext("/api/monster/spawn", this::handleSpawnMonster);
        server.createContext("/api/wave/simulate", this::handleSimulateWave);

        server.setExecutor(null);
        server.start();
        System.out.println("HTTP server started on port " + port);
    }

    // ========== UI ==========

    private void handleIndexPage(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String html = buildIndexHtml();
        byte[] bytes = html.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/html; charset=utf-8");
        exchange.sendResponseHeaders(200, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    // ========== API: Archers (towers) ==========

    private void handleBuildArcher(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        int lane = 0;
        Map<String, String> query = parseQuery(exchange.getRequestURI());
        if (query.containsKey("lane")) {
            try {
                lane = Integer.parseInt(query.get("lane"));
            } catch (NumberFormatException ignored) {
                lane = 0;
            }
        }

        int id = gameService.buildBaseTowerOnLane(lane);
        String json = "{\"id\":" + id + ",\"lane\":" + lane + "}";
        sendJson(exchange, 200, json);
    }

    private void handleTowerWithId(HttpExchange exchange) throws IOException {
        String path = exchange.getRequestURI().getPath();
        // Expected patterns: /api/tower/{id}/stats or /api/tower/{id}/upgrade
        String[] parts = path.split("/");
        if (parts.length < 4) {
            sendText(exchange, 404, "Not Found");
            return;
        }

        String idPart = parts[3];
        int id;
        try {
            id = Integer.parseInt(idPart);
        } catch (NumberFormatException e) {
            sendText(exchange, 400, "Invalid tower id");
            return;
        }

        String action = (parts.length >= 5) ? parts[4] : "";

        if ("stats".equalsIgnoreCase(action)
                && "GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            handleGetStats(exchange, id);
        } else if ("upgrade".equalsIgnoreCase(action)
                && "POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            handleUpgradeTower(exchange, id);
        } else {
            sendText(exchange, 404, "Not Found");
        }
    }

    private void handleGetStats(HttpExchange exchange, int id) throws IOException {
        Tower tower = gameService.getTower(id);
        if (tower == null) {
            sendText(exchange, 404, "Archer not found");
            return;
        }

        double damage = tower.getDamage();
        double speed = tower.getAttackSpeed();
        String effects = tower.getSpecialEffects();
        if (effects == null) {
            effects = "";
        }

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"id\":").append(id).append(",");
        json.append("\"damage\":").append(damage).append(",");
        json.append("\"attackSpeed\":").append(speed).append(",");
        json.append("\"effects\":\"").append(escapeJson(effects)).append("\"");
        json.append("}");

        sendJson(exchange, 200, json.toString());
    }

    private void handleUpgradeTower(HttpExchange exchange, int id) throws IOException {
        String body = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8).trim();
        if (body.isEmpty()) {
            sendText(exchange, 400, "Upgrade type required in body");
            return;
        }

        boolean ok = gameService.upgradeTower(id, body);
        if (!ok) {
            sendText(exchange, 400, "Invalid archer id or upgrade type");
            return;
        }

        sendText(exchange, 200, "Archer upgraded with: " + body);
    }

    // ========== API: Board, Monsters, Waves ==========

    private void handleBoardState(HttpExchange exchange) throws IOException {
        if (!"GET".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        int minLane = 0;
        int maxLane = 4;

        StringBuilder json = new StringBuilder();
        json.append("{");
        json.append("\"lanes\":[");

        for (int lane = minLane; lane <= maxLane; lane++) {
            if (lane > minLane) {
                json.append(",");
            }
            json.append("{");
            json.append("\"index\":").append(lane).append(",");

            // Archers on this lane
            json.append("\"archers\":[");
            boolean first = true;
            for (Map.Entry<Integer, Tower> e : gameService.getTowers().entrySet()) {
                Integer laneOfTower = gameService.getTowerLanes().get(e.getKey());
                if (laneOfTower != null && laneOfTower == lane) {
                    if (!first) {
                        json.append(",");
                    }
                    first = false;
                    json.append("{");
                    json.append("\"id\":").append(e.getKey()).append(",");
                    json.append("\"damage\":").append(e.getValue().getDamage()).append(",");
                    json.append("\"attackSpeed\":").append(e.getValue().getAttackSpeed()).append(",");
                    json.append("\"effects\":\"").append(escapeJson(e.getValue().getSpecialEffects())).append("\"");
                    json.append("}");
                }
            }
            json.append("],");

            // Monsters on this lane
            json.append("\"monsters\":[");
            first = true;
            for (Map.Entry<Integer, core.domain.monster.Monster> e : gameService.getMonsters().entrySet()) {
                if (e.getValue().getLane() == lane) {
                    if (!first) {
                        json.append(",");
                    }
                    first = false;
                    json.append("{");
                    json.append("\"id\":").append(e.getKey()).append(",");
                    json.append("\"health\":").append(e.getValue().getHealth());
                    json.append("}");
                }
            }
            json.append("]");

            json.append("}");
        }

        json.append("]}");

        sendJson(exchange, 200, json.toString());
    }

    private void handleSpawnMonster(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        Map<String, String> query = parseQuery(exchange.getRequestURI());
        int lane = 0;
        double health = 30.0;
        try {
            if (query.containsKey("lane")) {
                lane = Integer.parseInt(query.get("lane"));
            }
        } catch (NumberFormatException ignored) {
            lane = 0;
        }
        try {
            if (query.containsKey("health")) {
                health = Double.parseDouble(query.get("health"));
            }
        } catch (NumberFormatException ignored) {
            health = 30.0;
        }

        int id = gameService.spawnMonsterOnLane(lane, health);
        String json = "{\"id\":" + id + ",\"lane\":" + lane + ",\"health\":" + health + "}";
        sendJson(exchange, 200, json);
    }

    private void handleSimulateWave(HttpExchange exchange) throws IOException {
        if (!"POST".equalsIgnoreCase(exchange.getRequestMethod())) {
            sendText(exchange, 405, "Method Not Allowed");
            return;
        }

        String log = gameService.simulateRound();
        sendText(exchange, 200, log);
    }

    // ========== Helpers ==========

    private void sendText(HttpExchange exchange, int statusCode, String response) throws IOException {
        byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "text/plain; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private void sendJson(HttpExchange exchange, int statusCode, String json) throws IOException {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        Headers headers = exchange.getResponseHeaders();
        headers.set("Content-Type", "application/json; charset=utf-8");
        exchange.sendResponseHeaders(statusCode, bytes.length);
        try (OutputStream os = exchange.getResponseBody()) {
            os.write(bytes);
        }
    }

    private String escapeJson(String value) {
        return value.replace("\"", "\\\"");
    }

    private Map<String, String> parseQuery(URI uri) {
        Map<String, String> result = new HashMap<>();
        String query = uri.getQuery();
        if (query == null || query.isEmpty()) {
            return result;
        }
        String[] pairs = query.split("&");
        for (String pair : pairs) {
            String[] kv = pair.split("=", 2);
            if (kv.length == 2) {
                result.put(kv[0], kv[1]);
            }
        }
        return result;
    }

    private String buildIndexHtml() {
        // Embedded web UI using plain HTML + JS fetch
        return "" +
                "<!DOCTYPE html>" +
                "<html lang='en'>" +
                "<head>" +
                "  <meta charset='UTF-8'>" +
                "  <title>Tower Defense - Web UI</title>" +
                "  <style>" +
                "    body { font-family: Arial, sans-serif; margin: 0; padding: 0; background: linear-gradient(180deg, #8bd1ff, #f0f8ff); }" +
                "    h1 { color: #1b3b5f; margin: 16px; }" +
                "    #layout { display: flex; }" +
                "    #board { flex: 2; padding: 16px; }" +
                "    #controls { flex: 1; padding: 16px; background: rgba(255,255,255,0.9); }" +
                "    .panel { border: 1px solid #ccc; padding: 10px; margin-bottom: 10px; background: #ffffff; border-radius: 4px; }" +
                "    label { display: inline-block; width: 80px; }" +
                "    input, select, button { margin: 4px 0; }" +
                "    #log { white-space: pre-line; background:#222; color:#eee; padding:10px; height:160px; overflow-y:auto; font-size: 12px; }" +
                "    #laneContainer { display: flex; flex-direction: column; gap: 8px; }" +
                "    .lane { position: relative; height: 80px; background: rgba(255,255,255,0.8); border-radius: 4px; border: 1px solid #bcd; overflow: hidden; }" +
                "    .laneLabel { position: absolute; left: 4px; top: 4px; font-size: 12px; color: #555; }" +
                "    .archerIcon { position: absolute; width: 40px; height: 40px; background: #4caf50; border-radius: 50%; border: 2px solid #2e7d32; display:flex; align-items:center; justify-content:center; color:#fff; font-size: 14px; box-shadow: 0 0 4px rgba(0,0,0,0.4); }" +
                "    .archerIcon.rapid { background:#ff9800; border-color:#e65100; }" +
                "    .archerIcon.frost { background:#03a9f4; border-color:#01579b; }" +
                "    .monsterIcon { position: absolute; width: 40px; height: 40px; background: #e91e63; border-radius: 8px; border: 2px solid #880e4f; display:flex; align-items:center; justify-content:center; color:#fff; font-size: 14px; box-shadow: 0 0 4px rgba(0,0,0,0.4); }" +
                "  </style>" +
                "</head>" +
                "<body>" +
                "  <h1>Lane Defense Simulator (Archers vs Monsters)</h1>" +
                "  <div id='layout'>" +
                "    <div id='board'>" +
                "      <div id='laneContainer'></div>" +
                "    </div>" +
                "    <div id='controls'>" +
                "      <div class='panel'>" +
                "        <h2>Place Archer</h2>" +
                "        <label for='buildLane'>Lane</label>" +
                "        <input id='buildLane' type='number' min='0' max='4' value='0'><br>" +
                "        <button onclick='buildArcherOnLane()'>Place Base Archer</button>" +
                "        <div id='buildResult'></div>" +
                "      </div>" +
                "      <div class='panel'>" +
                "        <h2>Upgrade Archer</h2>" +
                "        <label for='upTowerId'>Archer ID</label>" +
                "        <input id='upTowerId' type='number' min='1' value='1'><br>" +
                "        <label for='upType'>Upgrade</label>" +
                "        <select id='upType'>" +
                "          <option value='FROST'>Frost</option>" +
                "          <option value='RAPID_FIRE'>Rapid Fire</option>" +
                "        </select><br>" +
                "        <button onclick='upgradeArcher()'>Apply Upgrade</button>" +
                "        <div id='upgradeResult'></div>" +
                "      </div>" +
                "      <div class='panel'>" +
                "        <h2>Spawn Monster</h2>" +
                "        <label for='monsterLane'>Lane</label>" +
                "        <input id='monsterLane' type='number' min='0' max='4' value='0'><br>" +
                "        <label for='monsterHp'>HP</label>" +
                "        <input id='monsterHp' type='number' min='1' value='30'><br>" +
                "        <button onclick='spawnMonster()'>Spawn</button>" +
                "      </div>" +
                "      <div class='panel'>" +
                "        <h2>Waves</h2>" +
                "        <button onclick='simulateWave()'>Simulate Wave</button>" +
                "      </div>" +
                "      <div class='panel'>" +
                "        <h2>Archer Stats</h2>" +
                "        <label for='statsTowerId'>Archer ID</label>" +
                "        <input id='statsTowerId' type='number' min='1' value='1'><br>" +
                "        <button onclick='viewStats()'>Get Stats</button>" +
                "        <pre id='statsResult'></pre>" +
                "      </div>" +
                "      <div class='panel'>" +
                "        <h2>Log</h2>" +
                "        <div id='log'></div>" +
                "      </div>" +
                "    </div>" +
                "  </div>" +
                "  <script>" +
                "    function log(msg) {" +
                "      const el = document.getElementById('log');" +
                "      el.textContent += msg + '\n';" +
                "      el.scrollTop = el.scrollHeight;" +
                "    }" +
                "    async function buildArcherOnLane() {" +
                "      const lane = document.getElementById('buildLane').value || 0;" +
                "      try {" +
                "        const res = await fetch('/api/tower/build?lane=' + lane, { method: 'POST' });" +
                "        const txt = await res.text();" +
                "        document.getElementById('buildResult').textContent = txt;" +
                "        log('Build response: ' + txt);" +
                "        await refreshBoard();" +
                "      } catch (e) { log('Error placing archer: ' + e); }" +
                "    }" +
                "    async function upgradeArcher() {" +
                "      const id = document.getElementById('upTowerId').value;" +
                "      const type = document.getElementById('upType').value;" +
                "      try {" +
                "        const res = await fetch('/api/tower/' + id + '/upgrade', {" +
                "          method: 'POST'," +
                "          headers: { 'Content-Type': 'text/plain' }," +
                "          body: type" +
                "        });" +
                "        const txt = await res.text();" +
                "        document.getElementById('upgradeResult').textContent = txt;" +
                "        log('Upgrade response: ' + txt);" +
                "        await refreshBoard();" +
                "      } catch (e) { log('Error upgrading archer: ' + e); }" +
                "    }" +
                "    async function spawnMonster() {" +
                "      const lane = document.getElementById('monsterLane').value || 0;" +
                "      const hp = document.getElementById('monsterHp').value || 30;" +
                "      try {" +
                "        const res = await fetch('/api/monster/spawn?lane=' + lane + '&health=' + hp, { method: 'POST' });" +
                "        const txt = await res.text();" +
                "        log('Spawn response: ' + txt);" +
                "        await refreshBoard();" +
                "      } catch (e) { log('Error spawning monster: ' + e); }" +
                "    }" +
                "    async function simulateWave() {" +
                "      try {" +
                "        const res = await fetch('/api/wave/simulate', { method: 'POST' });" +
                "        const txt = await res.text();" +
                "        log('Wave result:\n' + txt);" +
                "        await refreshBoard();" +
                "      } catch (e) { log('Error simulating wave: ' + e); }" +
                "    }" +
                "    async function viewStats() {" +
                "      const id = document.getElementById('statsTowerId').value;" +
                "      try {" +
                "        const res = await fetch('/api/tower/' + id + '/stats');" +
                "        const txt = await res.text();" +
                "        document.getElementById('statsResult').textContent = txt;" +
                "        log('Stats response: ' + txt);" +
                "      } catch (e) { log('Error getting stats: ' + e); }" +
                "    }" +
                "    async function refreshBoard() {" +
                "      try {" +
                "        const res = await fetch('/api/board');" +
                "        const data = await res.json();" +
                "        drawBoard(data);" +
                "      } catch (e) { log('Error refreshing board: ' + e); }" +
                "    }" +
                "    function drawBoard(data) {" +
                "      const container = document.getElementById('laneContainer');" +
                "      container.innerHTML = '';" +
                "      const laneWidth = container.clientWidth || 600;" +
                "      const archerZoneStart = 60;" +
                "      const monsterZoneStart = laneWidth * 0.6;" +
                "      data.lanes.forEach(lane => {" +
                "        const laneEl = document.createElement('div');" +
                "        laneEl.className = 'lane';" +
                "        const label = document.createElement('div');" +
                "        label.className = 'laneLabel';" +
                "        label.textContent = 'Lane ' + lane.index;" +
                "        laneEl.appendChild(label);" +
                "        // Archers" +
                "        lane.archers.forEach((a, idx) => {" +
                "          const icon = document.createElement('div');" +
                "          icon.className = 'archerIcon';" +
                "          const eff = (a.effects || '').toLowerCase();" +
                "          if (eff.includes('rapid')) icon.classList.add('rapid');" +
                "          if (eff.includes('frost')) icon.classList.add('frost');" +
                "          icon.textContent = 'A' + a.id;" +
                "          const x = archerZoneStart + idx * 50;" +
                "          const y = 30;" +
                "          icon.style.left = x + 'px';" +
                "          icon.style.top = y + 'px';" +
                "          laneEl.appendChild(icon);" +
                "        });" +
                "        // Monsters" +
                "        lane.monsters.forEach((m, idx) => {" +
                "          const icon = document.createElement('div');" +
                "          icon.className = 'monsterIcon';" +
                "          icon.textContent = 'M' + m.id;" +
                "          const x = monsterZoneStart + idx * 50 - 40;" +
                "          const y = 30;" +
                "          icon.style.left = x + 'px';" +
                "          icon.style.top = y + 'px';" +
                "          laneEl.appendChild(icon);" +
                "        });" +
                "        container.appendChild(laneEl);" +
                "      });" +
                "    }" +
                "    window.addEventListener('load', refreshBoard);" +
                "  </script>" +
                "</body>" +
                "</html>";
    }
}
