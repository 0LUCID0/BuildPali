package dev.buildpali.gui.integration;

import dev.buildpali.gui.platform.fabric.v1_21_1.client.MacroManager;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.network.ClientPlayNetworkHandler;
import net.minecraft.util.hit.BlockHitResult;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.EditorState;
import dev.buildpali.gui.platform.fabric.v1_21_1.client.SculptModeHandler;

/**
 * Bridge between GUI and Core command system.
 *
 * AXIOM 스타일: 모든 위치 지정 명령은 플레이어의 크로스헤어 레이트레이스 타겟(바라보는 블록)을
 * 기준으로 동작한다. 플레이어 발 위치도, 선택 영역 중심도 아님.
 */
public class CommandBuilder {

    private static final String COMMAND_PREFIX = "/bp ";

    /**
     * 플레이어가 현재 바라보는 블록의 좌표를 반환한다 (AXIOM 스타일).
     * 바라보는 블록이 없으면 null.
     */
    public static BlockPos getCrosshairTarget() {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client == null) return null;
        HitResult hit = client.crosshairTarget;
        if (hit instanceof BlockHitResult bhr && bhr.getType() != HitResult.Type.MISS) {
            return bhr.getBlockPos();
        }
        return null;
    }

    /**
     * 크로스헤어 타겟 좌표를 "x y z" 문자열로 반환.
     * 타겟이 없으면 빈 문자열 → 서버가 플레이어 위치 사용.
     */
    private static String crosshairCoords() {
        BlockPos pos = getCrosshairTarget();
        if (pos != null) return pos.getX() + " " + pos.getY() + " " + pos.getZ();
        return "";
    }

    /**
     * AXIOM 스타일 도형 생성 명령.
     * 크로스헤어가 블록을 향하면 그 위치에 생성, 없으면 서버 기본(플레이어 위치).
     *
     * 서버 형식:
     * - sphere:    /bp shape sphere <block> <radius> [x y z]
     * - cylinder:  /bp shape cylinder <block> <radius> <height> [x y z]
     * - cone:      /bp shape cone <block> <radius> <height> [x y z]
     * - pyramid:   /bp shape pyramid <block> <size> [x y z]
     * - torus:     /bp shape torus <block> <majorRadius> <minorRadius> [x y z]
     * - dome:      /bp shape dome <block> <radius> [x y z]
     * - ellipsoid: /bp shape ellipsoid <block> <rx> <ry> <rz> [x y z]
     */
    public static void sendShapeCommand(String shapeType, String material, double radius, double height) {
        String type = shapeType.toLowerCase();
        String coords = crosshairCoords();   // 바라보는 블록 위치

        String cmd;
        switch (type) {
            case "sphere":
                cmd = String.format("shape sphere %s %.1f", material, radius);
                break;
            case "cylinder": case "cyl":
                cmd = String.format("shape cylinder %s %.1f %d", material, radius, Math.max(1, (int) height));
                break;
            case "cone":
                cmd = String.format("shape cone %s %.1f %d", material, radius, Math.max(1, (int) height));
                break;
            case "pyramid":
                cmd = String.format("shape pyramid %s %d", material, Math.max(1, (int) radius));
                break;
            case "torus": {
                double minor = height > 0 ? height : Math.max(1.0, radius / 3.0);
                cmd = String.format("shape torus %s %.1f %.1f", material, radius, minor);
                break;
            }
            case "dome":
                cmd = String.format("shape dome %s %.1f", material, radius);
                break;
            case "ellipsoid": {
                double ry = height > 0 ? height : radius;
                cmd = String.format("shape ellipsoid %s %.1f %.1f %.1f", material, radius, ry, radius);
                break;
            }
            default:
                cmd = String.format("shape %s %s %.1f", type, material, radius);
                break;
        }

        if (!coords.isEmpty()) cmd += " " + coords;

        sendCommand(cmd);
        EditorState.get().pushJob("도형 생성: " + shapeType + " r=" + (int) radius);
        EditorState.get().showToast("§f도형 생성: " + shapeType + (coords.isEmpty() ? "" : " (크로스헤어)"), false);
    }

    /**
     * AXIOM 스타일 — 월드에서 클릭된 정확한 블록 위치에 도형 배치.
     * GuiInputDispatcher의 handleActiveToolClick에서 호출된다.
     */
    public static void placeShapeAtPos(String shapeType, String material,
                                       double radius, double height,
                                       int x, int y, int z) {
        String type = shapeType.toLowerCase();
        String cmd;
        switch (type) {
            case "sphere":
                cmd = String.format("shape sphere %s %.1f %d %d %d", material, radius, x, y, z);
                break;
            case "cylinder": case "cyl":
                cmd = String.format("shape cylinder %s %.1f %d %d %d %d", material, radius, Math.max(1, (int) height), x, y, z);
                break;
            case "cone":
                cmd = String.format("shape cone %s %.1f %d %d %d %d", material, radius, Math.max(1, (int) height), x, y, z);
                break;
            case "pyramid":
                cmd = String.format("shape pyramid %s %d %d %d %d", material, Math.max(1, (int) radius), x, y, z);
                break;
            case "torus": {
                double minor = height > 0 ? height : Math.max(1.0, radius / 3.0);
                cmd = String.format("shape torus %s %.1f %.1f %d %d %d", material, radius, minor, x, y, z);
                break;
            }
            case "dome":
                cmd = String.format("shape dome %s %.1f %d %d %d", material, radius, x, y, z);
                break;
            case "ellipsoid": {
                double ry = height > 0 ? height : radius;
                cmd = String.format("shape ellipsoid %s %.1f %.1f %.1f %d %d %d", material, radius, ry, radius, x, y, z);
                break;
            }
            default:
                cmd = String.format("shape %s %s %.1f %d %d %d", type, material, radius, x, y, z);
                break;
        }
        sendCommand(cmd);
        EditorState.get().pushJob("배치: " + shapeType + " @ " + x + "," + y + "," + z);
        EditorState.get().showToast("§f" + shapeType + " 배치 §7(" + x + ", " + y + ", " + z + ")", false);
    }

    /** Send the wand command to activate wand tool. */
    public static void sendWandCommand() {
        sendCommand("sel wand");
        EditorState.get().showToast("§f마법 지팡이 활성화", false);
        EditorState.get().activeTool = "wand";
    }

    /**
     * Send a selection expand command.
     */
    public static void sendExpandCommand(int amount) {
        sendCommand(String.format("sel expand %d", amount));
        EditorState.get().showToast("§f선택 영역 +§b" + amount + "§f 확대", false);
    }

    /**
     * Send a selection contract command.
     */
    public static void sendContractCommand(int amount) {
        sendCommand(String.format("sel contract %d", amount));
        EditorState.get().showToast("§f선택 영역 -§b" + amount + "§f 축소", false);
    }

    /**
     * Send a selection clear command.
     */
    public static void sendClearSelectionCommand() {
        sendCommand("sel clear");
        EditorState.get().clearSelection();
        EditorState.get().showToast("§f선택 영역 초기화", false);
    }

    /**
     * Send a copy command.
     */
    public static void sendCopyCommand() {
        sendCommand("clip copy");
    }

    /**
     * Send a paste command.
     */
    public static void sendPasteCommand() {
        sendCommand("clip paste");
        EditorState.get().showToast("§f클립보드 붙여넣기", false);
    }

    /**
     * Send a rotate command.
     */
    public static void sendRotateCommand(int degrees) {
        sendCommand(String.format("clip rotate %d", degrees));
        EditorState.get().showToast("§f회전: §b" + degrees + "°", false);
    }

    /**
     * Send a flip command.
     */
    public static void sendFlipCommand(String axis) {
        sendCommand(String.format("clip flip %s", axis));
        EditorState.get().showToast("§f뒤집기: §b" + axis.toUpperCase() + "축", false);
    }

    /**
     * Send an undo command.
     */
    public static void sendUndoCommand() {
        sendCommand("history undo");
    }

    /**
     * Send a redo command.
     */
    public static void sendRedoCommand() {
        sendCommand("history redo");
    }

    /**
     * Send an AI agent command.
     * 실제 서버 형식: /bp ai agent <greedyString>
     * 스타일은 프롬프트에 자연어로 포함시킨다.
     */
    public static void sendAiCommand(String style, String prompt) {
        // 형식: "style: prompt" 자연어로 결합
        String fullPrompt = (style != null && !style.isBlank())
            ? "[" + style + "] " + prompt
            : prompt;
        sendCommand("ai agent " + fullPrompt);
    }

    /**
     * Send a terrain brush command.
     * 서버에는 /bp terrain 이 없으므로 /bp brush 명령어를 사용한다.
     * smooth, erode → brush 명령어로 매핑
     */
    public static void sendTerrainBrushCommand(String type, int radius, double intensity) {
        switch (type.toLowerCase()) {
            case "smooth":
                sendCommand(String.format("brush smooth %d", radius));
                break;
            case "erode":
                sendCommand(String.format("brush erosion %d", radius));
                break;
            case "raise":
                sendCommand(String.format("brush raise %d", radius));
                break;
            case "lower":
                sendCommand(String.format("brush lower %d", radius));
                break;
            default:
                sendCommand(String.format("brush smooth %d", radius));
                break;
        }
    }

    /**
     * Send a terrain apply command.
     * 브러시를 현재 바라보는 블록에 적용한다.
     */
    public static void sendTerrainApplyCommand() {
        sendCommand("brush apply");
    }

    /**
     * Send a terrain generate command.
     * flat → brush lower로 대체한다.
     */
    public static void sendTerrainGenerateCommand(String type, int radius) {
        // /bp terrain generate 는 존재하지 않음 — brush 명령으로 대체
        switch (type.toLowerCase()) {
            case "flat":
            case "flatten":
                sendCommand(String.format("brush lower %d", radius));
                break;
            default:
                sendCommand(String.format("brush smooth %d", radius));
                break;
        }
    }

    /**
     * Send a schematic save command.
     */
    public static void sendSchematicSaveCommand(String name) {
        sendCommand(String.format("schem save %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a schematic load command.
     */
    public static void sendSchematicLoadCommand(String name) {
        sendCommand(String.format("schem load %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a schematic list command.
     */
    public static void sendSchematicListCommand() {
        sendCommand("schem list");
    }

    /**
     * Send a schematic delete command.
     */
    public static void sendSchematicDeleteCommand(String name) {
        sendCommand(String.format("schem delete %s", sanitizeCommandToken(name)));
    }

    /**
     * Send a raw BuildPali command.
     */
    public static void sendCommand(String command) {
        MinecraftClient client = MinecraftClient.getInstance();
        if (client.player == null) {
            System.err.println("Cannot send command: no player connected");
            return;
        }

        ClientPlayNetworkHandler networkHandler = client.getNetworkHandler();
        if (networkHandler == null) {
            System.err.println("Cannot send command: not connected to server");
            return;
        }

        String fullCommand = COMMAND_PREFIX + command;
        networkHandler.sendChatMessage(fullCommand);

        // 매크로 녹화 중이면 기록
        MacroManager.onCommandSent(command);
    }

    /**
     * Get the full command string that would be sent.
     * Useful for debugging and UI feedback.
     */
    public static String buildShapeCommandString(String shapeType, String material, double radius, double height) {
        if (height == 0) {
            return String.format("%sshape %s %s %.1f",
                    COMMAND_PREFIX, shapeType.toLowerCase(), material, radius);
        } else {
            return String.format("%sshape %s %s %.1f %.1f",
                    COMMAND_PREFIX, shapeType.toLowerCase(), material, radius, height);
        }
    }

    private static String sanitizeCommandToken(String input) {
        return input == null ? "" : input.trim().replaceAll("[^a-zA-Z0-9_\\-.:/%]", "_");
    }

    // ═══════════════ OPERATIONS 패널 ═══════════════

    /** /bp edit set <block> */
    public static void sendFillCommand(String block) {
        sendCommand(String.format("edit set %s", sanitizeCommandToken(block)));
        EditorState.get().pushJob("Fill: " + block);
        EditorState.get().showToast("§fFill: §b" + block, false);
    }

    /** /bp clip copy — 클립보드 복사 시 크기 추적 */
    public static void sendCopyCommandWithTracking() {
        sendCommand("clip copy");
        // 선택 영역 크기를 클립보드 크기로 추정
        EditorState f = EditorState.get();
        if (f.selectionPos1 != null && f.selectionPos2 != null) {
            int w = Math.abs(f.selectionPos2.getX() - f.selectionPos1.getX()) + 1;
            int h = Math.abs(f.selectionPos2.getY() - f.selectionPos1.getY()) + 1;
            int d = Math.abs(f.selectionPos2.getZ() - f.selectionPos1.getZ()) + 1;
            f.setClipboard(w, h, d);
            f.showToast("§f클립보드 복사: §b" + w + "×" + h + "×" + d, false);
        } else {
            f.showToast("§f클립보드 복사", false);
        }
    }

    /** /bp edit replace <from> <to> */
    public static void sendReplaceCommand(String from, String to) {
        sendCommand(String.format("edit replace %s %s",
            sanitizeCommandToken(from), sanitizeCommandToken(to)));
    }

    /** /bp edit overlay <block> */
    public static void sendOverlayCommand(String block) {
        sendCommand(String.format("edit overlay %s", sanitizeCommandToken(block)));
    }

    /** /bp edit naturalize */
    public static void sendNaturalizeCommand() {
        sendCommand("edit naturalize");
    }

    /** /bp edit hollow [thickness] */
    public static void sendHollowCommand(int thickness) {
        sendCommand(String.format("edit hollow %d", thickness));
    }

    /** /bp edit walls <block> */
    public static void sendWallsCommand(String block) {
        sendCommand(String.format("edit walls %s", sanitizeCommandToken(block)));
    }

    /** /bp edit faces <block> */
    public static void sendFacesCommand(String block) {
        sendCommand(String.format("edit faces %s", sanitizeCommandToken(block)));
    }

    /** /bp edit stack <count> <direction> */
    public static void sendStackCommand(int count, String direction) {
        sendCommand(String.format("edit stack %d %s", count, direction));
    }

    /** /bp edit move <amount> <direction> */
    public static void sendMoveCommand(int amount, String direction) {
        sendCommand(String.format("edit move %d %s", amount, direction));
    }

    /** /bp edit smooth [iterations] */
    public static void sendSmoothCommand(int iterations) {
        sendCommand(String.format("edit smooth %d", iterations));
    }

    /** /bp edit deform <expression> */
    public static void sendDeformCommand(String expr) {
        sendCommand(String.format("edit deform %s", expr));
    }

    /** /bp edit set <pattern> */
    public static void sendSetCommand(String pattern) {
        sendCommand(String.format("edit set %s", pattern));
    }

    // ═══════════════ BRUSH 패널 ═══════════════
    // 서버: /bp brush sphere <block> <radius>  (block이 먼저!)
    // 서버: /bp brush cyl <block> <radius> <height>
    // 서버: /bp brush smooth <radius>

    /** /bp brush <type> <block> <radius> */
    public static void sendBrushCommand(String type, int radius, String block) {
        switch (type) {
            case "sphere":
                sendCommand(String.format("brush sphere %s %d",
                    sanitizeCommandToken(block), radius));
                break;
            case "cyl":
            case "cylinder":
                sendCommand(String.format("brush cyl %s %d %d",
                    sanitizeCommandToken(block), radius, radius));
                break;
            case "smooth":
                sendCommand(String.format("brush smooth %d", radius));
                break;
            case "erode":
                sendCommand(String.format("brush erosion %d", radius));
                break;
            case "gravity":
                sendCommand(String.format("brush gravity %d", radius));
                break;
            case "raise":
                sendCommand(String.format("brush raise %d", radius));
                break;
            case "flatten":
                sendCommand(String.format("brush lower %d", radius));
                break;
            case "heightmap":
                // 높이맵 브러시: smooth로 대체
                sendCommand(String.format("brush smooth %d", radius));
                break;
            case "snow":
                sendCommand(String.format("brush snow %d", radius));
                break;
            default:
                sendCommand(String.format("brush sphere %s %d",
                    sanitizeCommandToken(block), radius));
                break;
        }
    }

    /** /bp brush gravity <radius> */
    public static void sendGravityBrushCommand(int radius) {
        sendCommand(String.format("brush gravity %d", radius));
    }

    /** /bp brush flatten <radius> */
    public static void sendFlattenBrushCommand(int radius, double height) {
        sendCommand(String.format("brush flatten %d", radius));
    }

    /** /bp brush apply — 현재 위치에 브러시 적용 */
    public static void sendBrushApplyCommand() {
        sendCommand("brush apply");
    }

    /** /bp brush none — 브러시 해제 */
    public static void sendBrushClearCommand() {
        sendCommand("brush none");
    }

    // ═══════════════ GENERATE 패널 ═══════════════
    // 선택 영역 중심 좌표를 활용하여 플레이어 위치가 아닌 선택 위치에 생성

    /** /bp gen tree <type> [x y z] */
    // ═══════════════ GENERATE 패널 — AXIOM 스타일 (크로스헤어 타겟 기준) ═══════════════

    /** /bp gen tree <type> [x y z] — 바라보는 위치에 나무 생성 (salt 없음, 결정적). */
    public static void sendGenTreeCommand(String type) {
        sendGenTreeCommand(type, 0L);
    }

    /**
     * /bp gen tree <type> [x y z] [salt] — 바라보는 위치에 나무 생성.
     * salt≠0 이면 명령에 포함되어 서버·클라 프리뷰가 동일 salt 로 결과 일치.
     */
    public static void sendGenTreeCommand(String type, long salt) {
        String coords = crosshairCoords();
        String cmd = "gen tree " + type;
        if (!coords.isEmpty()) {
            cmd += " " + coords;
            if (salt != 0L) cmd += " " + salt;
        }
        sendCommand(cmd);
    }

    /** /bp gen ore <block> <size> <count> [x y z] — 바라보는 위치에 광석 생성 */
    public static void sendGenOreCommand(String block, int size, int count) {
        String coords = crosshairCoords();
        String cmd = String.format("gen ore %s %d %d", sanitizeCommandToken(block), size, count);
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    /** /bp gen noise <type> <scale> [x y z] — 바라보는 위치에 노이즈 적용 */
    public static void sendGenNoiseCommand(String type, double scale) {
        String coords = crosshairCoords();
        String cmd = String.format("gen noise %s %.2f", type, scale);
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    /** /bp gen generate <pattern> <expression> — 선택 영역에 높이맵 식 적용 */
    public static void sendGenHeightmapCommand(String expr) {
        sendCommand(String.format("gen generate stone \"%s\"", expr));
    }

    /** /bp gen voronoi <scale> */
    public static void sendGenVoronoiCommand(double scale) {
        sendCommand(String.format("gen noise voronoi %.2f", scale));
    }

    /** /bp gen caves <density> [x y z] — 바라보는 위치에 동굴 생성 */
    public static void sendGenCavesCommand(double density) {
        String coords = crosshairCoords();
        String cmd = String.format("gen caves %.2f", density);
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    // ═══════════════ MASK 패널 ═══════════════

    /** /bp edit mask <expression> */
    public static void sendMaskCommand(String expr) {
        sendCommand(String.format("edit mask %s", expr.isEmpty() ? "none" : expr));
    }

    /** /bp edit unmask */
    public static void sendMaskClearCommand() {
        sendCommand("edit unmask");
    }

    /** /bp edit gmask <expression> */
    public static void sendGlobalMaskCommand(String expr) {
        sendCommand(String.format("edit gmask %s", expr.isEmpty() ? "none" : expr));
    }

    // ═══════════════ PATTERN 패널 ═══════════════

    /** /bp edit set <pattern> */
    public static void sendPatternSetCommand(String pattern) {
        sendCommand(String.format("edit set %s", pattern));
    }

    // ═══════════════ BIOME 패널 ═══════════════

    /** /bp gen generatebiome <biome> [x y z] — 바라보는 위치에 바이옴 설정 */
    public static void sendBiomeSetCommand(String biome) {
        String coords = crosshairCoords();
        String cmd = String.format("gen generatebiome %s", sanitizeCommandToken(biome));
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    /** alias */
    public static void sendBiomeFillCommand(String biome) {
        sendBiomeSetCommand(biome);
    }

    /** /bp gen generatebiome list */
    public static void sendBiomeListCommand() {
        sendCommand("gen generatebiome list");
    }

    // ═══════════════ MAZE 생성 ═══════════════

    /** /bp gen maze <wallBlock> <roomSize> <wallThickness> -a <algorithm> [x y z] */
    public static void sendGenMazeCommand(String wallBlock, int roomSize, int wallThickness, String algorithm) {
        String coords = crosshairCoords();
        String cmd = String.format("gen maze %s %d %d -a %s",
            sanitizeCommandToken(wallBlock), roomSize, wallThickness, algorithm);
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    // ═══════════════ HEIGHTMAP 파일 기반 ═══════════════

    /** /bp gen heightmap <file> <pattern> <maxHeight> [x y z] */
    public static void sendGenHeightmapFileCommand(String file, String pattern, int maxHeight) {
        String coords = crosshairCoords();
        String cmd = String.format("gen heightmap %s %s %d",
            sanitizeCommandToken(file), sanitizeCommandToken(pattern), maxHeight);
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
    }

    // ═══════════════ LAYERS 생성 ═══════════════

    /** /bp gen layers <layers> */
    public static void sendGenLayersCommand(String layers) {
        sendCommand("gen layers " + layers);
    }

    // ═══════════════ SELECTION hpos ═══════════════

    /** /bp sel hpos1 — 레이트레이스 위치를 Pos1로 설정 */
    public static void sendSelHPos1Command() {
        sendCommand("sel hpos1");
        EditorState.get().showToast("§fHPos1 설정 (바라보는 블록)", false);
    }

    /** /bp sel hpos2 — 레이트레이스 위치를 Pos2로 설정 */
    public static void sendSelHPos2Command() {
        sendCommand("sel hpos2");
        EditorState.get().showToast("§fHPos2 설정 (바라보는 블록)", false);
    }

    // ═══════════════ REGION INFO 패널 ═══════════════

    /** /bp edit count <block> */
    public static void sendRegionCountCommand(String block) {
        sendCommand(String.format("edit count %s", sanitizeCommandToken(block)));
    }

    /** /bp edit distr — 선택 영역 블록 분포 통계 */
    public static void sendRegionDistrCommand() {
        sendCommand("edit distr");
    }


    /** /bp sel info (영역 크기 정보) */
    public static void sendRegionSizeCommand() {
        sendCommand("sel info");
    }

    /** /bp sel info (중심 좌표 포함) */
    public static void sendRegionCenterCommand() {
        sendCommand("sel info");
    }

    /** /bp sel pos1 (현재 위치를 Pos1으로) */
    public static void sendRegionPos1Command() {
        sendCommand("sel pos1");
        // 플레이어 현재 위치를 Pos1으로 즉시 업데이트
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            BlockPos pos = client.player.getBlockPos();
            EditorState.get().updatePos1(pos);
            EditorState.get().showToast("§fPos1 → " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), false);
        }
    }

    /** /bp sel pos2 (현재 위치를 Pos2로) */
    public static void sendRegionPos2Command() {
        sendCommand("sel pos2");
        MinecraftClient client = MinecraftClient.getInstance();
        if (client != null && client.player != null) {
            BlockPos pos = client.player.getBlockPos();
            EditorState.get().updatePos2(pos);
            EditorState.get().showToast("§fPos2 → " + pos.getX() + ", " + pos.getY() + ", " + pos.getZ(), false);
        }
    }

    // ═══════════════ FAST MODE ═══════════════

    /** /bp util fast on|off */
    public static void sendFastModeCommand(boolean on) {
        sendCommand("util fast " + (on ? "on" : "off"));
        EditorState.get().fastMode = on;
        EditorState.get().showToast(on ? "§aFast 모드 ON" : "§cFast 모드 OFF", false);
    }

    /** Fast 모드 토글 */
    public static void sendFastModeToggle() {
        sendFastModeCommand(!EditorState.get().fastMode);
    }

    // ═══════════════ LIMIT ═══════════════

    /** /bp util limit <n> or unlimited */
    public static void sendLimitCommand(int limit) {
        if (limit <= 0) {
            sendCommand("util limit unlimited");
            EditorState.get().showToast("§b블록 제한 해제", false);
        } else {
            sendCommand("util limit " + limit);
            EditorState.get().showToast("§b블록 제한: " + limit, false);
        }
    }

    // ═══════════════ SCHEMATIC VERIFY ═══════════════

    /** /bp schem verify start <file> */
    public static void sendVerifyStartCommand(String fileName) {
        if (fileName == null || fileName.isBlank()) return;
        sendCommand("schem verify start " + sanitizeCommandToken(fileName));
        EditorState.get().verifyActive = true;
        EditorState.get().verifyFileName = fileName;
        EditorState.get().showToast("§a검증 시작: " + fileName, false);
    }

    /** /bp schem verify stop */
    public static void sendVerifyStopCommand() {
        sendCommand("schem verify stop");
        EditorState.get().verifyActive = false;
        EditorState.get().verifyFileName = "";
        EditorState.get().showToast("§7검증 종료", false);
    }

    // ═══════════════ SNAPSHOT ═══════════════

    /** /bp history snapshot [name] */
    public static void sendSnapshotCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history snapshot" : "history snapshot " + sanitizeCommandToken(name);
        sendCommand(cmd);
        EditorState.get().showToast("§a스냅샷 저장: " + (name == null ? "default" : name), false);
    }

    /** /bp history restore [name] */
    public static void sendRestoreCommand(String name) {
        String cmd = name == null || name.isBlank()
            ? "history restore" : "history restore " + sanitizeCommandToken(name);
        sendCommand(cmd);
        EditorState.get().showToast("§a스냅샷 복원: " + (name == null ? "latest" : name), false);
    }

    // ═══════════════ SEL MODE ═══════════════

    /** /bp sel mode <type> */
    public static void sendSelModeCommand(String mode) {
        sendCommand("sel mode " + mode);
        EditorState.get().selectionMode = mode;
        EditorState.get().showToast("§b선택 모드: " + mode, false);
    }

    // ═══════════════ SEL BOOLEAN OPS ═══════════════

    /** /bp sel union */
    public static void sendSelUnionCommand() {
        sendCommand("sel union");
        EditorState.get().showToast("§b선택 합집합 완료", false);
    }

    /** /bp sel intersect */
    public static void sendSelIntersectCommand() {
        sendCommand("sel intersect");
        EditorState.get().showToast("§b선택 교집합 완료", false);
    }

    /** /bp sel subtract */
    public static void sendSelSubtractCommand() {
        sendCommand("sel subtract");
        EditorState.get().showToast("§b선택 차집합 완료", false);
    }

    /** /bp sel chunk -s */
    public static void sendSelChunkExpandCommand() {
        sendCommand("sel chunk -s");
        EditorState.get().showToast("§b청크 경계로 선택 확장", false);
    }

    // ═══════════════ DISTR -D ═══════════════

    /** /bp edit distr -d (세부 분포) */
    public static void sendRegionDistrDetailedCommand() {
        sendCommand("edit distr -d");
    }

    /** /bp edit nbt (NBT 뷰어) */
    public static void sendNbtViewerCommand() {
        sendCommand("edit nbt");
    }

    // ═══════════════ SCULPT MODE ═══════════════

    /**
     * Toggles sculpt mode — continuous block painting at crosshair position.
     * Left mouse = add, right mouse = remove.
     */
    public static void sendSculptToggle() {
        SculptModeHandler.toggle();
    }

    // ═══════════════ MICRO FEATURES (세부 마이크로 기능) ═══════════════



    /** /bp brush overlay <block> <radius> */
    public static void sendOverlayBrushCommand(String material, int radius) {
        sendCommand(String.format("brush overlay %s %d", material, radius));
        EditorState.get().showToast(String.format("§a표면 덮기 브러시 장착: %s (반경 %d)", material, radius), false);
    }

    /** /bp brush gravity <block> <radius> */
    public static void sendGravityBrushCommand(String material, int radius) {
        sendCommand(String.format("brush gravity %s %d", material, radius));
        EditorState.get().showToast(String.format("§a중력 낙하 브러시 장착: %s (반경 %d)", material, radius), false);
    }

    /** /bp shape hollow <type> <block> <radius> <thickness> */
    public static void sendHollowShapeCommand(String shapeType, String material, double radius, int thickness) {
        String coords = crosshairCoords();
        String cmd = String.format("shape %s %s %.1f -h %d", shapeType, material, radius, Math.max(1, thickness));
        if (!coords.isEmpty()) cmd += " " + coords;
        sendCommand(cmd);
        EditorState.get().showToast(String.format("§a속 빈 도형 생성 (%s, 두께 %d)", shapeType, thickness), false);
    }

    /** /bp edit flip_state <property> */
    public static void sendQuickStateFlipCommand(String property) {
        BlockPos target = getCrosshairTarget();
        if (target != null) {
            sendCommand(String.format("edit flip_state %s %d %d %d", property, target.getX(), target.getY(), target.getZ()));
            EditorState.get().showToast("§a블록 속성 반전: " + property, false);
        } else {
            EditorState.get().showToast("§c바라보는 블록이 없습니다.", true);
        }
    }

    /** /bp edit sign <line1> | <line2> | <line3> | <line4> */
    public static void sendSignTextUpdateCommand(String l1, String l2, String l3, String l4) {
        BlockPos target = getCrosshairTarget();
        if (target != null) {
            String fullText = String.format("%s|%s|%s|%s", l1, l2, l3, l4);
            sendCommand(String.format("edit sign \"%s\" %d %d %d", fullText, target.getX(), target.getY(), target.getZ()));
            EditorState.get().showToast("§a표지판 텍스트 동기화 완료", false);
        } else {
            EditorState.get().showToast("§c바라보는 표지판 블록이 없습니다.", true);
        }
    }
}



