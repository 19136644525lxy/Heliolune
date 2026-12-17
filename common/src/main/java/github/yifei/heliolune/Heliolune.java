package github.yifei.heliolune;

import com.mojang.brigadier.CommandDispatcher;
import dev.architectury.event.events.common.CommandRegistrationEvent;
import dev.architectury.event.events.common.TickEvent;
import dev.architectury.registry.registries.DeferredRegister;
import dev.architectury.registry.registries.RegistrySupplier;
import github.yifei.heliolune.command.HelioluneAdminCommand;
import github.yifei.heliolune.command.HelioluneEclipseWarpCommand;
import github.yifei.heliolune.effect.HarmonyParticleType;
import github.yifei.heliolune.effect.SunMoonHarmonyEffect;
import github.yifei.heliolune.effect.SunMoonHarmonyService;
import github.yifei.heliolune.gameplay.HelioluneGameplayService;
import net.minecraft.core.particles.ParticleType;
import net.minecraft.core.registries.Registries;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.resources.Identifier;
import net.minecraft.world.effect.MobEffect;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

public final class Heliolune {
    public static final String MOD_ID = "heliolune";
    public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
    public static final DeferredRegister<MobEffect> EFFECTS =
            DeferredRegister.create(MOD_ID, Registries.MOB_EFFECT);
    public static final DeferredRegister<ParticleType<?>> PARTICLE_TYPES =
            DeferredRegister.create(MOD_ID, Registries.PARTICLE_TYPE);
    public static final HarmonyParticleType HARMONY_PARTICLE = new HarmonyParticleType(false);
    public static final RegistrySupplier<HarmonyParticleType> HARMONY_PARTICLE_TYPE =
            PARTICLE_TYPES.register("sun_moon_harmony", () -> HARMONY_PARTICLE);
    public static final RegistrySupplier<MobEffect> SUN_MOON_HARMONY =
            EFFECTS.register("sun_moon_harmony", SunMoonHarmonyEffect::new);

    private Heliolune() {
    }

    public static void init() {
        LOGGER.info("Heliolune common initialized");
        EFFECTS.register();
        PARTICLE_TYPES.register();
        TickEvent.SERVER_POST.register(SunMoonHarmonyService::tick);
        TickEvent.SERVER_POST.register(HelioluneGameplayService::tick);
        CommandRegistrationEvent.EVENT.register((dispatcher, registryAccess, environment) ->
                registerCommandTree(dispatcher));
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MOD_ID, path);
    }

    static void registerCommandTree(CommandDispatcher<CommandSourceStack> dispatcher) {
        HelioluneAdminCommand.register(dispatcher);
        HelioluneEclipseWarpCommand.register(dispatcher);
    }
}
