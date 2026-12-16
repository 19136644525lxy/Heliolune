package github.yifei.heliolune.mixin;

import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.EnchantmentMenu;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * G09: a Blue Moon lowers the enchanting level requirement by one (minimum one).
 */
@Mixin(EnchantmentMenu.class)
public abstract class EnchantmentMenuMixin {
    @Shadow
    @Final
    private Container enchantSlots;

    @Shadow
    @Final
    private ContainerLevelAccess access;

    @Shadow
    @Final
    public final int[] costs = null;

    @Inject(method = "slotsChanged", at = @At("TAIL"))
    private void heliolune$blueMoonDiscount(Container container, CallbackInfo ci) {
        if (container != this.enchantSlots) {
            return;
        }
        this.access.execute((level, pos) -> {
            if (!(level instanceof ServerLevel serverLevel)) {
                return;
            }
            HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
            if (!config.gameplayEnabled() || !config.blueMoonEnchantDiscountEnabled()
                    || !HelioluneGameplayService.isBlueMoon(serverLevel)) {
                return;
            }
            boolean changed = false;
            for (int i = 0; i < this.costs.length; i++) {
                if (this.costs[i] > 1) {
                    this.costs[i]--;
                    changed = true;
                }
            }
            if (changed) {
                ((EnchantmentMenu) (Object) this).broadcastChanges();
            }
        });
    }
}
