package it.g4l1le07.farmersexchange.mixin.sliceanddice;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import it.g4l1le07.farmersexchange.season.OutOfSeasonGrowth;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/**
 * The Sprinkler of Slice & Dice with liquid fertilizer grows the crops below it (a lambda inside
 * FertilizerAction.Type.consume): out of season that growth is skipped. Applied only when Slice &
 * Dice is installed and the method still has exactly one such call, see
 * FarmersExchangeMixinPlugin.
 */
@Pseudo
@Mixin(targets = "com.possible_triangle.sliceanddice.block.sprinkler.actions.FertilizerAction$Type", remap = false)
public abstract class FertilizerActionMixin {
    @WrapOperation(
            method = "consume$lambda$0",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/block/BonemealableBlock;performBonemeal(Lnet/minecraft/server/level/ServerLevel;Lnet/minecraft/util/RandomSource;Lnet/minecraft/core/BlockPos;Lnet/minecraft/world/level/block/state/BlockState;)V"),
            require = 0)
    private static void farmersexchange$guardGrowth(BonemealableBlock crop, ServerLevel level, RandomSource random, BlockPos pos,
                                                   BlockState state, Operation<Void> original) {
        if (OutOfSeasonGrowth.mayGrow(level, pos, state)) {
            original.call(crop, level, random, pos, state);
        }
    }
}
