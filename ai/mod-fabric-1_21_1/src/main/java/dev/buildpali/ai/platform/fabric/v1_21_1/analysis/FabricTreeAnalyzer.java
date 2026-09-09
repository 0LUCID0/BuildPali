package dev.buildpali.ai.platform.fabric.v1_21_1.analysis;
import net.minecraft.registry.Registries;


import dev.buildpali.ai.logic.analysis.TreeAnalyzer;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.math.BlockPos;


/**
 * Fabric 플랫폼용 TreeAnalyzer 구현.
 *
 * @author BuildPali
 * @since 0.2.0
 */
public class FabricTreeAnalyzer {

    /**
     * Minecraft BlockState를 TreeAnalyzer.BlockInfo로 변환.
     */
    private static class FabricBlockInfo implements TreeAnalyzer.BlockInfo {
        private BlockState state;

        public void setState(BlockState state) {
            this.state = state;
        }

        @Override
        public String getBlockType() {
            return Registries.BLOCK.getId(state.getBlock()).toString();
        }

        @Override
        public boolean isLog() {
            return state.isIn(BlockTags.LOGS);
        }

        @Override
        public boolean isLeaves() {
            return state.isIn(BlockTags.LEAVES);
        }

        @Override
        public boolean isAir() {
            return state.isAir();
        }

        @Override
        public boolean isStructuralBlock() {
            Block block = state.getBlock();
            // 건축 블록으로 간주되는 블록들
            return block == Blocks.STONE ||
                   block == Blocks.COBBLESTONE ||
                   block == Blocks.STONE_BRICKS ||
                   block == Blocks.BRICKS ||
                   block == Blocks.WHITE_CONCRETE ||
                   block == Blocks.LIGHT_GRAY_CONCRETE ||
                   block == Blocks.GRAY_CONCRETE ||
                   block == Blocks.BLACK_CONCRETE ||
                   block == Blocks.BROWN_CONCRETE ||
                   block == Blocks.RED_CONCRETE ||
                   block == Blocks.ORANGE_CONCRETE ||
                   block == Blocks.YELLOW_CONCRETE ||
                   block == Blocks.LIME_CONCRETE ||
                   block == Blocks.GREEN_CONCRETE ||
                   block == Blocks.CYAN_CONCRETE ||
                   block == Blocks.LIGHT_BLUE_CONCRETE ||
                   block == Blocks.BLUE_CONCRETE ||
                   block == Blocks.PURPLE_CONCRETE ||
                   block == Blocks.MAGENTA_CONCRETE ||
                   block == Blocks.PINK_CONCRETE ||
                   state.isIn(BlockTags.PLANKS) ||
                   state.isIn(BlockTags.STONE_BRICKS) ||
                   getBlockType().contains("brick") ||
                   getBlockType().contains("concrete") ||
                   getBlockType().contains("planks");
        }
    }

    /**
     * ServerWorld를 사용한 BlockAccessor 구현.
     */
    private static class FabricBlockAccessor implements TreeAnalyzer.BlockAccessor {
        private final ServerWorld world;
        private final BlockPos.Mutable mut = new BlockPos.Mutable();
        private final FabricBlockInfo info = new FabricBlockInfo();

        public FabricBlockAccessor(ServerWorld world) {
            this.world = world;
        }

        @Override
        public TreeAnalyzer.BlockInfo getBlock(TreeAnalyzer.Position pos) {
            mut.set(pos.x, pos.y, pos.z);
            info.setState(world.getBlockState(mut));
            return info;
        }
    }

    /**
     * 주어진 위치의 원목을 분석.
     *
     * @param world 월드
     * @param pos 원목 위치
     * @return 분석 결과
     */
    public static TreeAnalyzer.AnalysisResult analyze(ServerWorld world, BlockPos pos) {
        FabricBlockAccessor accessor = new FabricBlockAccessor(world);
        TreeAnalyzer.Position position = new TreeAnalyzer.Position(pos.getX(), pos.getY(), pos.getZ());
        return TreeAnalyzer.analyzeLog(accessor, position);
    }
}
