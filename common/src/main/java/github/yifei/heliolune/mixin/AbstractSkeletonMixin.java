package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.SpawnGroupData;
import net.minecraft.world.entity.monster.skeleton.AbstractSkeleton;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ServerLevelAccessor;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * M05/G03: skeletons receive extra armor rolls on a full moon (5%) and an
 * even higher chance during a blood moon (20%). Existing vanilla equipment is
 * never replaced.
 */
@Mixin(AbstractSkeleton.class)
public abstract class AbstractSkeletonMixin {
    @Inject(method = "finalizeSpawn", at = @At("RETURN"))
    private void heliolune$eventEquipment(ServerLevelAccessor level, DifficultyInstance difficulty,
                                           EntitySpawnReason spawnReason, SpawnGroupData groupData,
                                           CallbackInfoReturnable<SpawnGroupData> cir) {
        ServerLevel serverLevel = level.getLevel();
        boolean bloodMoon = HelioluneGameplayService.isBloodMoonMonsterEffects(serverLevel);
        if (!bloodMoon && !HelioluneGameplayService.isFullMoonEquipmentEnabled(serverLevel)) {
            return;
        }
        float chance = bloodMoon ? 0.20F : 0.05F;
        AbstractSkeleton self = (AbstractSkeleton) (Object) this;
        RandomSource random = self.getRandom();
        for (EquipmentSlot slot : new EquipmentSlot[] {
                EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            if (!self.getItemBySlot(slot).isEmpty() || random.nextFloat() >= chance) {
                continue;
            }
            self.setItemSlot(slot, new ItemStack(randomArmor(slot, random)));
        }
    }

    private static Item randomArmor(EquipmentSlot slot, RandomSource random) {
        int tier = random.nextInt(4);
        return switch (slot) {
            case HEAD -> switch (tier) {
                case 0 -> Items.LEATHER_HELMET;
                case 1 -> Items.GOLDEN_HELMET;
                case 2 -> Items.CHAINMAIL_HELMET;
                default -> Items.IRON_HELMET;
            };
            case CHEST -> switch (tier) {
                case 0 -> Items.LEATHER_CHESTPLATE;
                case 1 -> Items.GOLDEN_CHESTPLATE;
                case 2 -> Items.CHAINMAIL_CHESTPLATE;
                default -> Items.IRON_CHESTPLATE;
            };
            case LEGS -> switch (tier) {
                case 0 -> Items.LEATHER_LEGGINGS;
                case 1 -> Items.GOLDEN_LEGGINGS;
                case 2 -> Items.CHAINMAIL_LEGGINGS;
                default -> Items.IRON_LEGGINGS;
            };
            case FEET -> switch (tier) {
                case 0 -> Items.LEATHER_BOOTS;
                case 1 -> Items.GOLDEN_BOOTS;
                case 2 -> Items.CHAINMAIL_BOOTS;
                default -> Items.IRON_BOOTS;
            };
            default -> Items.IRON_HELMET;
        };
    }
}
