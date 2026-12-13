package dev.buildpali.core.logic.shape.maze;

import dev.buildpali.api.world.BlockPos3i;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.Set;
import java.util.function.Predicate;
import java.util.HashMap;

/**
 * One maze from the {@code /bp edit maze} options, worked out without touching the world: the command builds with it
 * and so does the GUI's preview, so with the same options, seed, selection and aim the preview is the maze.
 *
 * <p>Options are the command's: {@code a} algorithm, {@code s} shape, {@code e} ways in, {@code l} levels,
 * {@code v} share of rooms with a way up (percent), {@code w} doorway width, {@code r} seed, {@code b} share of dead
 * ends opened into loops (percent), {@code g} a block marking the room farthest from the way in, {@code c} how people
 * climb between levels (scaffolding or ladder), {@code d} a difficulty that fills in what the others leave out,
 * {@code p} a block laid along the shortest way from that room out (the solution: a carpet, say; {@code block,first}
 * lays it to the first way in instead of the nearest). The command also takes {@code m}, each level's wall material
 * (it changes no block's place, so the builder leaves it to the command).</p>
 *
 * <p>A round maze the selection's shape or a mask cuts leaves those rooms out and keeps the largest joined part.</p>
 *
 * <p>Difficulties, measured as the way from the door to the goal times the wrong turns offered on it: {@code easy} -
 * Prim (the shortest ways) with a quarter of the dead ends opened into loops (loops are shortcuts) and 10% ways up;
 * {@code normal} - Kruskal, 3% ways up; {@code hard} - 1% ways up and, of division (where the full grid is), the
 * growing tree and the backtracker, the one that makes this maze hardest, each built with the same seed and measured:
 * which wins depends on the size (on 3-wide rooms division leads up to a 61-block box, the backtracker's long way
 * catches up by 101).</p>
 */
public final class MazeBuilder {

    private MazeBuilder() {}

    /** The hard difficulty's algorithm, chosen once the shape and levels are known. */
    private static final String HARD = "*hard*";

    /** What was built, or why not (a message key and its arguments). */
    public static final class Built {
        public final List<BlockPos3i> walls, floors, climbs;
        /** Ladders (facing east against the wall west of them), when asked for. */
        public List<BlockPos3i> ladders = Collections.emptyList();
        /** Where the goal block goes (the room farthest from the way in), or null when none was asked for. */
        public BlockPos3i goal;
        /** The goal block's name, when one was asked for. */
        public String goalBlock;
        /** Where the solution block goes (from the goal room to the way in), when {@code -p} asked for one. */
        public List<BlockPos3i> path = Collections.emptyList();
        /** The solution block's name, when one was asked for. */
        public String pathBlock;
        /** Whether the path runs to the first way in ({@code -p block,first}) rather than the nearest way out. */
        public boolean pathToFirst;
        /** A floor spot in the first way in, or null for a closed maze. */
        public BlockPos3i firstWayIn;
        /** The algorithm asked for when it could not be used here (division and Eller need a full box), else null. */
        public String fellBackFrom;
        public final String algorithm, shape;
        public final int waysIn, levels;
        /** Rooms on one level, whatever the shape (every level has the same plan). */
        public final int roomCount;
        /** Ways up between levels (one scaffolding column each). */
        public final int waysUp;
        public final long seed;
        /** A box maze made by the box generator: its whole box is cleared first (the others clear only their columns). */
        public final boolean clearsBox;
        /** Fitted to a selection shape or mask (a box maze that is not a plain box). */
        public final boolean fitted;
        public final boolean widened;
        public final String refusal;
        public final Object[] refusalArgs;

        private Built(List<BlockPos3i> walls, List<BlockPos3i> floors, List<BlockPos3i> climbs, String algorithm,
                      String shape, int waysIn, int levels, int roomCount, long seed, boolean clearsBox, boolean fitted,
                      boolean widened, Set<Integer> slabs, List<BlockPos3i> ladders) {
            this.ladders = ladders;
            this.walls = walls;
            this.floors = floors;
            this.climbs = climbs;
            this.algorithm = algorithm;
            this.shape = shape;
            this.waysIn = waysIn;
            this.levels = levels;
            this.roomCount = roomCount;
            this.seed = seed;
            this.clearsBox = clearsBox;
            this.fitted = fitted;
            this.widened = widened;
            int up = 0;
            for (BlockPos3i c : climbs) if (slabs.contains(c.getY())) up++;
            for (BlockPos3i c : ladders) if (slabs.contains(c.getY())) up++;
            this.waysUp = up;
            this.refusal = null;
            this.refusalArgs = new Object[0];
        }

        private Built(String refusal, Object... args) {
            this.walls = this.floors = this.climbs = Collections.emptyList();
            this.algorithm = this.shape = null;
            this.waysIn = this.levels = this.roomCount = this.waysUp = 0;
            this.seed = 0;
            this.clearsBox = this.fitted = this.widened = false;
            this.refusal = refusal;
            this.refusalArgs = args;
        }

        /** The way from the first way in to the farthest room times the wrong turns on it (0 when not measured). */
        public double difficulty;

        /** Ladders were asked for but a round maze got scaffolding. */
        public boolean scaffoldingForLadders;

        public boolean refused() { return refusal != null; }
    }

    /**
     * The top of the maze: {@code -h} (blocks per level, walls included) times the levels, up from the box's floor, at
     * most the box's top; without {@code -h} the whole box (walls as tall as the selection).
     */
    public static int top(int minY, int maxY, Map<Character, String> options) {
        String h = options.get('h');
        if (h == null) return maxY;
        int perLevel, levels;
        try {
            perLevel = Math.max(1, Integer.parseInt(h.trim()));
            levels = options.containsKey('l') ? Math.max(1, Integer.parseInt(options.get('l').trim())) : 1;
        } catch (NumberFormatException bad) {
            return maxY;
        }
        return (int) Math.min(maxY, (long) minY + (long) perLevel * levels - 1);
    }

    /**
     * Builds the maze in the box.
     *
     * @param options    the option letters and their values as the command takes them
     * @param region     where it may build (the selection's shape and the masks), null for the whole box
     * @param towardX,towardZ where a half or quarter faces (NaN: the default side or corner)
     * @param randomSeed the seed when {@code -r} is not given
     */
    public static Built build(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int room, int wall,
                              Map<Character, String> options, Predicate<BlockPos3i> region,
                              double towardX, double towardZ, long randomSeed) {
        return build(minX, minY, minZ, maxX, maxY, maxZ, room, wall, options, region, towardX, towardZ, randomSeed, false);
    }

    /** {@link #build}; {@code measured}: a box maze goes through the graph builder, so its difficulty can be measured. */
    private static Built build(int minX, int minY, int minZ, int maxX, int maxY, int maxZ, int room, int wall,
                               Map<Character, String> options, Predicate<BlockPos3i> region,
                               double towardX, double towardZ, long randomSeed, boolean measured) {
        // a difficulty fills in what the options leave out
        options = new HashMap<>(options);
        String preset = options.containsKey('d') ? options.get('d').toLowerCase(Locale.ROOT) : null;
        if (preset != null) {
            String[] fill;
            switch (preset) {
                case "easy": fill = new String[]{MazeAlgorithmKind.PRIM.word(), "25", "10"}; break;
                case "normal": fill = new String[]{MazeAlgorithmKind.KRUSKAL.word(), "0", "3"}; break;
                case "hard": fill = new String[]{HARD, "0", "1"}; break;
                default: return new Built("msg.engine.maze_difficulty", "difficulty", preset);
            }
            options.putIfAbsent('a', fill[0]);
            options.putIfAbsent('b', fill[1]);
            options.putIfAbsent('v', fill[2]);
        }
        String algo = options.containsKey('a') ? options.get('a') : MazeAlgorithmKind.DFS.word();
        if (!HARD.equals(algo) && MazeAlgorithmKind.of(algo) == null)
            return new Built("msg.engine.maze_algorithm", "algorithm", algo, "allowed", String.join(", ", MazeAlgorithmKind.words()));
        String climbName = options.containsKey('c') ? options.get('c').toLowerCase(Locale.ROOT) : "scaffolding";
        MazeStyle.Climb climb;
        if (climbName.equals("scaffolding") || climbName.equals("scaffold")) climb = MazeStyle.Climb.SCAFFOLDING;
        else if (climbName.equals("ladder") || climbName.equals("ladders")) climb = MazeStyle.Climb.LADDER;
        else return new Built("msg.engine.maze_climb", "climb", climbName);
        String shapeName = (options.containsKey('s') ? options.get('s') : "rect").toLowerCase(Locale.ROOT);
        boolean box = shapeName.equals("rect") || shapeName.equals("box") || shapeName.equals("square");
        PolarMaze.Shape shape = box ? null : PolarMaze.Shape.parse(shapeName);
        if (!box && shape == null) return new Built("msg.engine.maze_shape", "shape", shapeName);
        MazeEntrances ways;
        try {
            ways = MazeEntrances.parse(options.get('e'));
        } catch (IllegalArgumentException bad) {
            return new Built("msg.engine.maze_entrance", "item", bad.getMessage());
        }
        if (ways.inner() && (box || shape == PolarMaze.Shape.CIRCLE)) return new Built("msg.engine.maze_entrance_in", "shape", shapeName);
        String levelText = options.containsKey('l') ? options.get('l') : "1";
        int levelCount = levelText.matches("\\d{1,3}") ? Integer.parseInt(levelText) : -1;
        if (levelCount < 1 || levelCount > MazeLevels.MAX_LEVELS) {
            return new Built("msg.engine.maze_levels", "levels", levelText, "max", MazeLevels.MAX_LEVELS);
        }
        int door = MazeStyle.DEFAULT_DOOR;
        double upShare = MazeStyle.DEFAULT_UP_SHARE, braid = 0;
        long seed;
        try {
            if (options.containsKey('w')) {
                door = Integer.parseInt(options.get('w'));
                if (door < 1 || door > 50) throw new NumberFormatException();
            }
            if (options.containsKey('v')) {
                double pct = Double.parseDouble(options.get('v'));
                if (pct < 0 || pct > 100) throw new NumberFormatException();
                upShare = pct / 100;
            }
            if (options.containsKey('b')) {
                double pct = Double.parseDouble(options.get('b'));
                if (pct < 0 || pct > 100) throw new NumberFormatException();
                braid = pct / 100;
            }
            seed = options.containsKey('r') ? Long.parseLong(options.get('r')) : randomSeed;
        } catch (NumberFormatException bad) {
            return new Built("msg.engine.maze_number", "w", dash(options.get('w')), "v", dash(options.get('v')),
                "r", dash(options.get('r')), "b", dash(options.get('b')));
        }
        MazeLevels levels = MazeLevels.of(levelCount, minY, maxY);
        if (levels == null) {
            return new Built("msg.engine.maze_levels_height", "levels", levelCount,
                "height", levelCount * MazeLevels.MIN_LEVEL_HEIGHT, "have", maxY - minY + 1);
        }
        if (HARD.equals(algo)) {
            // build each candidate with the same seed, keep the hardest (division needs the full grid: a plain box)
            boolean plainBox = box && RegionMaze.fillsBox(region, minX, minY, minZ, maxX, maxY, maxZ);
            String[] candidates = plainBox
                ? new String[]{MazeAlgorithmKind.DIVISION.word(), MazeAlgorithmKind.GROW.word(), MazeAlgorithmKind.DFS.word()}
                : new String[]{MazeAlgorithmKind.GROW.word(), MazeAlgorithmKind.DFS.word()};
            Built hardest = null;
            for (String cand : candidates) {
                Map<Character, String> o = new HashMap<>(options);
                o.remove('d');
                o.put('a', cand);
                o.put('r', String.valueOf(seed));
                Built b = build(minX, minY, minZ, maxX, maxY, maxZ, room, wall, o, region, towardX, towardZ, randomSeed, true);
                if (b.refused()) return b;
                if (hardest == null || b.difficulty > hardest.difficulty) hardest = b;
            }
            return hardest;
        }
        MazeStyle style = new MazeStyle(door, upShare, braid, climb);
        if (ways.highestLevel(levelCount) >= levelCount) return new Built("msg.engine.maze_entrance_level", "levels", levelCount);
        String goalBlock = options.get('g');
        String pathBlock = options.get('p');
        Random random = new Random(seed);

        if (box) {
            boolean fitted = !RegionMaze.fillsBox(region, minX, minY, minZ, maxX, maxY, maxZ);
            // the box generator makes one plain floor: levels, loops, a goal or ways in above the ground need the graph
            if (fitted || levelCount > 1 || braid > 0 || goalBlock != null || pathBlock != null || measured) {
                RegionMaze.Result cut;
                try {
                    cut = RegionMaze.generate(minX, minY, minZ, maxX, maxY, maxZ, region, room, wall, algo, ways, levels,
                        style, random);
                } catch (IllegalArgumentException level) {
                    return new Built("msg.engine.maze_entrance_level", "levels", levelCount);
                }
                if (cut == null) return new Built("msg.engine.maze_too_small", "shape", "selection", "size", 2 * (room + wall) + wall);
                Built built = new Built(cut.blocks().getWallPositions(), cut.blocks().getFloorPositions(), cut.climbs(),
                    cut.algorithm(), fitted ? "selection" : "rect", cut.doors().size(), levelCount, cut.cells().size(),
                    seed, false, fitted, false, slabs(levels), cut.ladders());
                if (goalBlock != null) { built.goal = cut.goal(); built.goalBlock = goalBlock; }
                built.difficulty = MazePaths.difficulty(cut.graph(), cut.passages(), cut.firstDoorCell());
                built.firstWayIn = cut.doors().isEmpty() ? null : cut.doors().get(0);
                solve(built, pathBlock, levels, cut.goal());
                built.fellBackFrom = fellBack(algo, cut.algorithm());
                return built;
            }
            MazeAlgorithm.MazeResult result = new UltimateMazeGenerator().generate(minX, minY, minZ, maxX, maxY, maxZ,
                String.valueOf(room), wall, algo, seed == 0 ? 1L : seed, door);
            List<BlockPos3i> doors = new ArrayList<>();
            List<BlockPos3i> walls = ways.openBox(result.getWallPositions() != null ? result.getWallPositions()
                : new ArrayList<BlockPos3i>(), result.getRooms(), minX, minZ, maxX, maxZ, random, doors, door);
            return new Built(walls, result.getFloorPositions() != null ? result.getFloorPositions() : new ArrayList<BlockPos3i>(),
                new ArrayList<BlockPos3i>(), algo, "rect", doors.size(), 1, result.getRoomCount(), seed, true, false, false,
                slabs(levels), Collections.<BlockPos3i>emptyList());
        }

        PolarMaze.Result polar = null;
        try {
            // cells the selection's shape or a mask cuts are left out; when pulling the outline in by a block or two
            // (a round maze in a cylinder selection as wide) leaves nothing cut, that one is made instead
            PolarMaze.CutAway cutAway = null;
            for (int in = 0; in <= (region == null ? 0 : 2); in++) {
                if (maxX - minX < 2 * in || maxZ - minZ < 2 * in) break;
                PolarMaze.Result r;
                try {
                    r = PolarMaze.generate(minX + in, minY, minZ + in, maxX - in, maxY, maxZ - in, shape, room, wall, algo,
                        towardX, towardZ, ways, levels, style, region, new Random(seed));
                } catch (PolarMaze.CutAway cut) {
                    if (in == 0) cutAway = cut;
                    continue;
                }
                if (r == null) break;
                if (polar == null) polar = r;
                if (!r.cut()) { polar = r; break; }
                // a cut inside (a pillar, a mask's hole) stays when the outline is pulled in: only a cut rim is worth it
                if (in == 0 && !r.cutRimOnly()) break;
            }
            if (polar == null && cutAway != null) return new Built("msg.engine.maze_mask", "shape", shape.id());
        } catch (MazeEntrances.Outside outside) {
            return new Built("msg.engine.maze_entrance_outside", "place", outside.place.label(), "shape", shape.id());
        } catch (IllegalArgumentException level) {
            return new Built("msg.engine.maze_entrance_level", "levels", levelCount);
        }
        if (polar == null) return new Built("msg.engine.maze_too_small", "shape", shape.id(), "size", minimumSide(shape, room, wall));
        // ladders need a flat wall to stand against; a round maze's walls curve, so it keeps scaffolding
        Built built = new Built(polar.blocks().getWallPositions(), polar.blocks().getFloorPositions(), polar.climbs(),
            polar.algorithm(), shape.id(), polar.doors().size() + (polar.inner() ? 1 : 0), levelCount,
            polar.roomCount(), seed, false, polar.cut(), room < PolarMaze.MIN_ROOM, slabs(levels), Collections.<BlockPos3i>emptyList());
        built.scaffoldingForLadders = climb == MazeStyle.Climb.LADDER && levelCount > 1;
        if (goalBlock != null) { built.goal = polar.goal(); built.goalBlock = goalBlock; }
        built.difficulty = MazePaths.difficulty(polar.graph(), polar.passages(), polar.startCell());
        built.firstWayIn = polar.entranceAt();
        solve(built, pathBlock, levels, polar.goal());
        built.fellBackFrom = fellBack(algo, polar.algorithm());
        return built;
    }

    /** The solution: {@code block} from the goal room out, when asked for. */
    private static void solve(Built built, String block, MazeLevels levels, BlockPos3i goal) {
        if (block == null) return;
        // "red_carpet,first": to the first way in
        boolean first = block.endsWith(",first");
        if (first) block = block.substring(0, block.length() - ",first".length());
        if (block.endsWith(",nearest")) block = block.substring(0, block.length() - ",nearest".length());
        built.pathToFirst = first && built.firstWayIn != null;
        List<BlockPos3i> climbs = new ArrayList<>(built.climbs);
        climbs.addAll(built.ladders);
        Set<BlockPos3i> skip = new HashSet<>(climbs);
        if (built.goal != null) skip.add(built.goal);
        List<BlockPos3i> path = new ArrayList<>();
        // not over the scaffolding or ladders, nor the goal block
        for (BlockPos3i p : MazePaths.solution(built.floors, built.walls, climbs, levels, goal,
                built.pathToFirst ? built.firstWayIn : null)) {
            if (!skip.contains(p)) path.add(p);
        }
        built.path = path;
        built.pathBlock = block;
    }

    /** {@code asked} when {@code used} is another algorithm (a row one on a cut shape or rings), else null. */
    static String fellBack(String asked, String used) {
        if (asked == null || used == null) return null;
        MazeAlgorithmKind kind = MazeAlgorithmKind.of(asked);
        String a = kind != null ? kind.word() : asked.trim().toLowerCase(Locale.ROOT);
        return a.equals(used) ? null : a;
    }

    private static Set<Integer> slabs(MazeLevels levels) {
        Set<Integer> out = new HashSet<>();
        for (int l = 0; l + 1 < levels.count(); l++) out.add(levels.slab(l));
        return out;
    }

    private static String dash(String v) {
        return v == null ? "-" : v;
    }

    /**
     * Columns of a maze that {@code allows} leaves out somewhere people rely on: the two walking layers of each level,
     * and the slab between levels.
     */
    public static int cutColumns(MazeAlgorithm.MazeResult result, MazeLevels levels, Predicate<BlockPos3i> allows) {
        Set<Long> columns = new HashSet<>();
        for (BlockPos3i p : result.getWallPositions()) columns.add(PolarMaze.col(p.getX(), p.getZ()));
        for (BlockPos3i p : result.getFloorPositions()) columns.add(PolarMaze.col(p.getX(), p.getZ()));
        int out = 0;
        for (long c : columns) {
            int x = (int) (c >> 32), z = (int) c;
            boolean ok = true;
            for (int l = 0; ok && l < levels.count(); l++) {
                for (int y = levels.floor(l); ok && y <= Math.min(levels.top(l), levels.floor(l) + 1); y++) ok = allows.test(BlockPos3i.of(x, y, z));
                if (ok && l + 1 < levels.count()) ok = allows.test(BlockPos3i.of(x, levels.slab(l), z));
            }
            if (!ok) out++;
        }
        return out;
    }

    /** The smallest selection side (blocks) that holds two rings of {@code shape}. */
    public static int minimumSide(PolarMaze.Shape shape, int room, int wall) {
        int cell = Math.max(PolarMaze.MIN_ROOM, room) + wall;
        double radius = PolarMaze.core(shape, cell, wall) + cell + wall;
        return (int) Math.ceil(shape == PolarMaze.Shape.QUARTER ? radius : 2 * radius);
    }
}
