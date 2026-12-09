package eu.stefanbraun612.smartendertomcontrol.mixin;

import eu.stefanbraun612.smartendertomcontrol.SmartEndertomConfig;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.monster.Enderman;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Replaces the vanilla per-tick "want to place the carried block" roll with a configurable one - see docs/GUIDE.md. */
@Mixin(targets = "net.minecraft.world.entity.monster.Enderman$EndermanLeaveBlockGoal")
public abstract class EndermanLeaveBlockGoalMixin {
	@Shadow
	@Final
	private Enderman enderman;

	@Inject(method = "canUse", at = @At("HEAD"), cancellable = true)
	private void smartendertomcontrol$canUse(CallbackInfoReturnable<Boolean> cir) {
		SmartEndertomConfig.Data config = SmartEndertomConfig.get();
		if (!config.endermanBlockChange) {
			return;
		}
		if (enderman.getCarriedBlock() == null) {
			cir.setReturnValue(false);
			return;
		}
		ServerLevel level = (ServerLevel) enderman.level();
		if (!level.getGameRules().get(GameRules.MOB_GRIEFING)) {
			cir.setReturnValue(false);
			return;
		}
		cir.setReturnValue(enderman.getRandom().nextDouble() < config.endermanPlaceChance);
	}

	/**
	 * Vanilla runs the carried block through Block.updateFromNeighbourShapes before the placement check.
	 * A plant without valid ground turns into air there, air always "survives", so vanilla places air and
	 * empties the Enderman's hands - the block is deleted. Handing the original state to the check instead
	 * makes it fail properly, so the Enderman keeps the block and tries another spot later.
	 */
	@Redirect(method = "tick", at = @At(value = "INVOKE",
			target = "Lnet/minecraft/world/level/block/Block;updateFromNeighbourShapes(Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/world/level/LevelAccessor;Lnet/minecraft/core/BlockPos;)Lnet/minecraft/world/level/block/state/BlockState;"))
	private BlockState smartendertomcontrol$keepUnplaceable(BlockState state, LevelAccessor level, BlockPos pos) {
		BlockState updated = Block.updateFromNeighbourShapes(state, level, pos);
		SmartEndertomConfig.Data config = SmartEndertomConfig.get();
		if (config.endermanBlockChange && config.endermanKeepUnplaceableBlocks && updated.isAir() && !state.isAir()) {
			return state;
		}
		return updated;
	}
}
