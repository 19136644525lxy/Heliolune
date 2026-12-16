package github.yifei.heliolune.mixin;

import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FishingHook;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * G08: on a Blue Moon the fishing loot table gets a second rare roll. The
 * second roll is only used when it yields a treasure item, so ordinary fish
 * are never duplicated while the rare chance is doubled.
 */
@Mixin(FishingHook.class)
public abstract class FishingHookMixin {
    @Redirect(method = "retrieve",
            at = @At(value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"))
    private ObjectArrayList<ItemStack> heliolune$blueMoonRareRoll(LootTable table, LootParams params) {
        ObjectArrayList<ItemStack> first = table.getRandomItems(params);
        FishingHook self = (FishingHook) (Object) this;
        if (self.level() instanceof ServerLevel serverLevel
                && HelioluneGameplayService.isBlueMoonFishingEnabled(serverLevel)) {
            ObjectArrayList<ItemStack> extra = table.getRandomItems(params);
            for (ItemStack stack : extra) {
                if (HelioluneGameplayService.isRareFishingLoot(stack)) {
                    ObjectArrayList<ItemStack> result = new ObjectArrayList<>();
                    result.add(stack);
                    return result;
                }
            }
        }
        return first;
    }
}
