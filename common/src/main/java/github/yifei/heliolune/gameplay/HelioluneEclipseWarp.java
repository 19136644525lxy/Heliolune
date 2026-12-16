package github.yifei.heliolune.gameplay;

import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import github.yifei.heliolune.effect.SunMoonHarmonyService;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * Server-side eclipse quick warp (P8): while a global total solar eclipse window
 * or a Blood Moon totality window is active, overworld players receive one
 * clickable chat message with a pre-validated safe point near the world spawn.
 * Eclipses are global events, so no local observation band is needed; the point
 * is simply a safe high-ground spot where the sky is visible. Clicking runs the
 * unprivileged {@code /heliolune_eclipse_tp} command, which re-checks the event
 * window and the player's dimension/game mode on the server before teleporting.
 */
public final class HelioluneEclipseWarp {
    public static final String COMMAND_NAME = "heliolune_eclipse_tp";

    private static final int SAFE_SEARCH_RADIUS = 8;
    private static final double MAX_WORLD_COORDINATE = 30_000_000.0;
    private static final int SAFE_POINT_X = 0;
    private static final int SAFE_POINT_Z = 0;
    private static final float SKY_LOOK_PITCH = -80.0F;

    public record Target(
            boolean solar,
            double eventDay,
            int blockX,
            int blockY,
            int blockZ,
            float yaw,
            float pitch
    ) {
    }

    private record Landing(int x, int y, int z) {
    }

    public enum WarpStatus {
        OK, DISABLED, NO_ACTIVE_ECLIPSE, NOT_OVERWORLD, NOT_ALLOWED, NO_TARGET, FAILED
    }

    public record WarpResult(WarpStatus status, Target target) {
    }

    private static double solarEventDay = Double.NaN;
    private static Target solarTarget;
    private static final Set<UUID> solarNotified = new HashSet<>();
    private static double lunarEventDay = Double.NaN;
    private static Target lunarTarget;
    private static final Set<UUID> lunarNotified = new HashSet<>();
    private static long solarListDayKey = Long.MIN_VALUE;
    private static List<SolarEclipse> solarEclipsesForDay = List.of();
    private static long lunarListDayKey = Long.MIN_VALUE;
    private static List<LunarEclipse> lunarEclipsesForDay = List.of();

    private HelioluneEclipseWarp() {
    }

    /** Called every server tick; independent from notifications_mode/notifications_enabled. */
    public static void tick(MinecraftServer server, ServerLevel overworld, double day) {
        if (!HelioluneServerConfig.get().eclipseWarpEnabled()) {
            return;
        }
        SolarEclipse solar = activeTotalSolar(day);
        if (solar != null) {
            Target target = solarTargetFor(overworld, solar);
            if (target != null) {
                notifyPlayers(server, overworld, target, solarNotified, target.eventDay());
            }
            return;
        }
        LunarEclipse lunar = activeTotalLunar(day);
        if (lunar != null) {
            Target target = lunarTargetFor(overworld, lunar);
            if (target != null) {
                notifyPlayers(server, overworld, target, lunarNotified, target.eventDay());
            }
        }
    }

    private static void notifyPlayers(MinecraftServer server, ServerLevel overworld, Target target,
                                      Set<UUID> notified, double eventDay) {
        int delivered = 0;
        Component message = null;
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            if (player.level() == overworld && !notified.contains(player.getUUID())) {
                if (message == null) {
                    message = chatMessage(target);
                }
                notified.add(player.getUUID());
                player.sendSystemMessage(message);
                delivered++;
            }
        }
        if (delivered > 0) {
            Heliolune.LOGGER.info(
                    "Heliolune eclipse warp prompt sent (type={}, day={}, x={}, y={}, z={}, players={})",
                    target.solar() ? "solar" : "lunar", eventDay,
                    target.blockX(), target.blockY(), target.blockZ(), delivered);
        }
    }

    private static Target solarTargetFor(ServerLevel level, SolarEclipse eclipse) {
        double eventDay = MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay());
        if (Double.compare(eventDay, solarEventDay) != 0) {
            solarEventDay = eventDay;
            solarNotified.clear();
            solarTarget = resolveSafeTarget(level, true, eventDay);
            if (solarTarget == null) {
                Heliolune.LOGGER.warn(
                        "Heliolune eclipse warp target unavailable (type=solar, day={})", eventDay);
            } else {
                Heliolune.LOGGER.info(
                        "Heliolune eclipse warp target resolved (type=solar, day={}, x={}, y={}, z={})",
                        eventDay, solarTarget.blockX(), solarTarget.blockY(), solarTarget.blockZ());
            }
        }
        return solarTarget;
    }

    private static Target lunarTargetFor(ServerLevel level, LunarEclipse eclipse) {
        double eventDay = MoonEventModel.lunarEclipseNightCenter(eclipse.greatestDay());
        if (Double.compare(eventDay, lunarEventDay) != 0) {
            lunarEventDay = eventDay;
            lunarNotified.clear();
            lunarTarget = resolveSafeTarget(level, false, eventDay);
            if (lunarTarget == null) {
                Heliolune.LOGGER.warn(
                        "Heliolune eclipse warp target unavailable (type=lunar, day={})", eventDay);
            } else {
                Heliolune.LOGGER.info(
                        "Heliolune eclipse warp target resolved (type=lunar, day={}, x={}, y={}, z={})",
                        eventDay, lunarTarget.blockX(), lunarTarget.blockY(), lunarTarget.blockZ());
            }
        }
        return lunarTarget;
    }

    /**
     * Handles a click on the chat prompt. Everything is validated server-side:
     * config switch, live totality window, dimension, game mode and a safe landing.
     */
    public static WarpResult warp(ServerPlayer player, MinecraftServer server) {
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        if (!config.eclipseWarpEnabled()) {
            return new WarpResult(WarpStatus.DISABLED, null);
        }
        ServerLevel overworld = server.overworld();
        if (player.level() != overworld) {
            return new WarpResult(WarpStatus.NOT_OVERWORLD, null);
        }
        if (!SunMoonHarmonyService.isSurvivalOrAdventure(player)) {
            return new WarpResult(WarpStatus.NOT_ALLOWED, null);
        }
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        SolarEclipse solar = activeTotalSolar(day);
        LunarEclipse lunar = solar == null ? activeTotalLunar(day) : null;
        if (solar == null && lunar == null) {
            return new WarpResult(WarpStatus.NO_ACTIVE_ECLIPSE, null);
        }
        Target requested = solar != null
                ? solarTargetFor(overworld, solar)
                : lunarTargetFor(overworld, lunar);
        if (requested == null) {
            return new WarpResult(WarpStatus.NO_TARGET, null);
        }
        Landing landing = landingAt(overworld, requested.blockX(), requested.blockZ());
        if (landing == null || landing.y() != requested.blockY()) {
            landing = findSafeLandingNear(overworld, requested.blockX(), requested.blockZ(), SAFE_SEARCH_RADIUS);
        }
        if (landing == null) {
            return new WarpResult(WarpStatus.NO_TARGET, null);
        }
        Target actual = new Target(requested.solar(), requested.eventDay(),
                landing.x(), landing.y(), landing.z(), requested.yaw(), requested.pitch());
        if (!teleportTo(player, overworld, actual)) {
            return new WarpResult(WarpStatus.FAILED, null);
        }
        Heliolune.LOGGER.info(
                "Heliolune eclipse warp used (player={}, type={}, day={}, x={}, y={}, z={})",
                player.getName().getString(), actual.solar() ? "solar" : "lunar", actual.eventDay(),
                actual.blockX(), actual.blockY(), actual.blockZ());
        return new WarpResult(WarpStatus.OK, actual);
    }

    /** Chat line sent once per player per eclipse; clicking runs {@code heliolune_eclipse_tp}. */
    public static Component chatMessage(Target target) {
        String key = target.solar() ? "heliolune.eclipse.warp.solar" : "heliolune.eclipse.warp.lunar";
        int color = target.solar() ? 0xFFD76A : 0xD0342C;
        return Component.translatable(key, target.blockX(), target.blockY(), target.blockZ())
                .withStyle(style -> style
                        .withColor(color)
                        .withUnderlined(true)
                        .withClickEvent(new ClickEvent.RunCommand(COMMAND_NAME))
                        .withHoverEvent(new HoverEvent.ShowText(
                                Component.translatable("heliolune.eclipse.warp.hover"))));
    }

    private static Target resolveSafeTarget(ServerLevel level, boolean solar, double eventDay) {
        Landing landing = findSafeLandingNear(level, SAFE_POINT_X, SAFE_POINT_Z, SAFE_SEARCH_RADIUS);
        if (landing == null) {
            return null;
        }
        return new Target(solar, eventDay,
                landing.x(), landing.y(), landing.z(), 0.0F, SKY_LOOK_PITCH);
    }

    /**
     * Teleports to the nearest safe landing column around the requested block
     * column. Never drops a player into fluids or dangerous blocks.
     */
    public static boolean teleportToSafePoint(ServerPlayer player, ServerLevel level,
                                              int blockX, int blockZ, float yaw, float pitch) {
        Landing landing = findSafeLandingNear(level, blockX, blockZ, SAFE_SEARCH_RADIUS);
        if (landing == null) {
            return false;
        }
        return teleportTo(player, level, new Target(true, Double.NaN,
                landing.x(), landing.y(), landing.z(), yaw, pitch));
    }

    private static boolean teleportTo(ServerPlayer player, ServerLevel level, Target target) {
        if (player.isPassenger()) {
            player.stopRiding();
        }
        boolean moved = player.teleportTo(level,
                target.blockX() + 0.5, target.blockY() + 0.05, target.blockZ() + 0.5,
                Set.of(), target.yaw(), target.pitch(), true);
        if (moved) {
            player.resetFallDistance();
        }
        return moved;
    }

    private static Landing findSafeLandingNear(ServerLevel level, int centerX, int centerZ, int radius) {
        for (int r = 0; r <= radius; r++) {
            for (int dx = -r; dx <= r; dx++) {
                for (int dz = -r; dz <= r; dz++) {
                    if (Math.max(Math.abs(dx), Math.abs(dz)) != r) {
                        continue;
                    }
                    Landing landing = landingAt(level, centerX + dx, centerZ + dz);
                    if (landing != null) {
                        return landing;
                    }
                }
            }
        }
        return null;
    }

    private static Landing landingAt(ServerLevel level, int x, int z) {
        if (x < -MAX_WORLD_COORDINATE || x >= MAX_WORLD_COORDINATE
                || z < -MAX_WORLD_COORDINATE || z >= MAX_WORLD_COORDINATE) {
            return null;
        }
        if (!level.getWorldBorder().isWithinBounds(x, z)
                || !level.getWorldBorder().isWithinBounds(x + 0.5, z + 0.5)) {
            return null;
        }
        level.getChunk(x >> 4, z >> 4);
        int feetY = level.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z);
        if (feetY <= level.getMinY() || feetY >= level.getMaxY() - 1) {
            return null;
        }
        BlockPos feet = new BlockPos(x, feetY, z);
        if (!isStandableGround(level, feet.below())
                || !isPassable(level, feet)
                || !isPassable(level, feet.above())) {
            return null;
        }
        return new Landing(x, feetY, z);
    }

    private static boolean isStandableGround(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (state.isAir() || !state.getFluidState().isEmpty()) {
            return false;
        }
        if (state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        Block block = state.getBlock();
        return block != Blocks.MAGMA_BLOCK
                && block != Blocks.CACTUS
                && block != Blocks.POWDER_SNOW
                && block != Blocks.CAMPFIRE
                && block != Blocks.SOUL_CAMPFIRE
                && block != Blocks.FIRE
                && block != Blocks.SOUL_FIRE
                && block != Blocks.SWEET_BERRY_BUSH
                && block != Blocks.WITHER_ROSE
                && block != Blocks.POINTED_DRIPSTONE
                && block != Blocks.SPORE_BLOSSOM
                && block != Blocks.COBWEB;
    }

    private static boolean isPassable(ServerLevel level, BlockPos pos) {
        BlockState state = level.getBlockState(pos);
        if (!state.getFluidState().isEmpty()) {
            return false;
        }
        if (!state.getCollisionShape(level, pos).isEmpty()) {
            return false;
        }
        Block block = state.getBlock();
        return block != Blocks.FIRE
                && block != Blocks.SOUL_FIRE
                && block != Blocks.COBWEB
                && block != Blocks.POWDER_SNOW
                && block != Blocks.SWEET_BERRY_BUSH
                && block != Blocks.WITHER_ROSE
                && block != Blocks.POINTED_DRIPSTONE
                && block != Blocks.SPORE_BLOSSOM;
    }

    static SolarEclipse activeTotalSolar(double day) {
        long calendarDay = (long) Math.floor(day);
        if (calendarDay != solarListDayKey) {
            solarListDayKey = calendarDay;
            solarEclipsesForDay = EclipseCalculator.findSolarEclipses(calendarDay - 1.0, calendarDay + 2.0);
        }
        for (SolarEclipse eclipse : solarEclipsesForDay) {
            if (eclipse.type() == SolarEclipseType.TOTAL
                    && (long) Math.floor(eclipse.greatestDay()) == calendarDay
                    && Math.abs(day - MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay()))
                    <= MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS) {
                return eclipse;
            }
        }
        return null;
    }

    static LunarEclipse activeTotalLunar(double day) {
        long dayKey = (long) Math.floor(day);
        if (dayKey != lunarListDayKey) {
            lunarListDayKey = dayKey;
            lunarEclipsesForDay = LunarEclipseCalculator.findLunarEclipses(dayKey - 2.0, dayKey + 3.0);
        }
        for (LunarEclipse eclipse : lunarEclipsesForDay) {
            if (MoonEventModel.isLunarTotalWindow(eclipse, day)) {
                return eclipse;
            }
        }
        return null;
    }
}
