package eu.stefanbraun612.smartendertomcontrol.mixin;

import eu.stefanbraun612.smartendertomcontrol.SmartEndertomConfig;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.skeleton.Parched;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Optional extra sand drop for Husks and Parched: 0-2 sand, plus a vanilla-style Looting bonus of
 * round(level * random 0..1) (up to 5 with Looting III) - see docs/GUIDE.md. Husk and Parched inherit this method from Mob,
 * so the mixin sits here and filters by type. Runs inside vanilla's shouldDropLoot check, so
 * the doMobLoot gamerule is respected.
 */
@Mixin(Mob.class)
public abstract class MobSandDropMixin {
	@Inject(method = "dropCustomDeathLoot", at = @At("TAIL"))
	private void smartendertomcontrol$sandDrop(ServerLevel level, DamageSource source, boolean killedByPlayer, CallbackInfo ci) {
		Mob self = (Mob) (Object) this;
		SmartEndertomConfig.Data config = SmartEndertomConfig.get();
		boolean enabled = (self instanceof Husk && config.huskDropsSand)
				|| (self instanceof Parched && config.parchedDropsSand);
		if (!enabled) {
			return;
		}
		int looting = 0;
		Entity killer = source.getEntity();
		if (killer instanceof LivingEntity livingKiller) {
			looting = EnchantmentHelper.getEnchantmentLevel(
					level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.LOOTING),
					livingKiller);
		}
		// Same maths as vanilla's loot tables (set_count uniform 0-2, then enchanted_count_increase with
		// a uniform 0-1 float): one random float scaled by the Looting level, then Math.round.
		int bonus = Math.round(looting * self.getRandom().nextFloat());
		int count = self.getRandom().nextInt(3) + bonus;
		if (count > 0) {
			self.spawnAtLocation(level, new ItemStack(Items.SAND, count));
		}
	}
}
