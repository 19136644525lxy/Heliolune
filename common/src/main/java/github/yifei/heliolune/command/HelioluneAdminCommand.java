package github.yifei.heliolune.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.CommandDispatcher;
import github.yifei.heliolune.Heliolune;
import github.yifei.heliolune.HelioluneEventPack;
import github.yifei.heliolune.HelioluneServerConfig;
import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.HelioluneVerifier;
import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.MoonPosition;
import github.yifei.heliolune.astronomy.Observer;
import github.yifei.heliolune.astronomy.OrbitalModel;
import github.yifei.heliolune.astronomy.SolarCycle;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import github.yifei.heliolune.astronomy.SolarEclipseVisual;
import github.yifei.heliolune.astronomy.Vec3;
import github.yifei.heliolune.astronomy.WorldProjection;
import github.yifei.heliolune.effect.HarmonySchedule;
import github.yifei.heliolune.effect.SunMoonHarmonyService;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.StringArgument;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.packs.repository.PackRepository;
import net.minecraft.world.clock.WorldClock;
import net.minecraft.world.clock.WorldClocks;
import net.minecraft.world.effect.MobEffectInstance;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Administrator/debug command tree for Heliolune (P6).
 *
 * <p>All subcommands require permission level 2 (gamemasters) via the root
 * requirement. {@code status} only reports the current calendar/moon/solar
 * state and currently active events; it never lists upcoming eclipses. Total
 * eclipse output in {@code debug} is diagnostic and only sent to the command
 * source, never broadcast to ordinary players.</p>
 */
public final class HelioluneAdminCommand {
    /** Canonical event ids accepted by {@code /heliolune trigger}. */
    public static final List<String> SUPPORTED_EVENTS = List.of(
            "supermoon", "micromoon", "blue_moon", "black_moon", "harvest_moon", "hunters_moon",
            "full_moon", "new_moon", "blood_moon", "total_lunar_eclipse", "total_solar_eclipse",
            "sun_moon_harmony");
    private static final double SEARCH_DAYS = 2500.0;
    private static final int ECLIPSE_SEARCH_WINDOWS = 40;
    private static final double ECLIPSE_SEARCH_SPAN = 900.0;
    private static final double SKIP_AFTER_TOTALITY_DAYS = 0.01;
    private static final double SKIP_AFTER_SOLAR_WINDOW_DAYS = 0.02;

    private HelioluneAdminCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("heliolune")
                .requires(Commands.hasPermission(new net.minecraft.server.permissions.PermissionCheck.Require(
                        net.minecraft.server.permissions.Permissions.COMMANDS_GAMEMASTER)))
                .then(Commands.literal("status").executes(context -> status(context.getSource())))
                .then(Commands.literal("trigger")
                        .then(Commands.argument("event", StringArgument.word())
                                .executes(context -> trigger(context.getSource(),
                                        StringArgument.getString(context, "event"), false))
                                .then(Commands.literal("force").executes(context -> trigger(context.getSource(),
                                        StringArgument.getString(context, "event"), true)))))
                .then(Commands.literal("force")
                        .then(Commands.literal("solar_eclipse").executes(context -> trigger(context.getSource(),
                                "total_solar_eclipse", true)))
                        .then(Commands.literal("lunar_eclipse").executes(context -> trigger(context.getSource(),
                                "blood_moon", true))))
                .then(Commands.literal("skip").executes(context -> skip(context.getSource())))
                .then(Commands.literal("harmony")
                        .executes(context -> harmony(context.getSource(), null))
                        .then(Commands.argument("targets", EntityArgument.players())
                                .executes(context -> harmony(context.getSource(),
                                        EntityArgument.getPlayers(context, "targets")))))
                .then(Commands.literal("reload").executes(context -> reload(context.getSource())))
                .then(Commands.literal("verify").executes(context -> {
                    CommandSourceStack source = context.getSource();
                    for (Component line : HelioluneVerifier.run()) {
                        source.sendSuccess(() -> line, false);
                    }
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("help").executes(context -> {
                    context.getSource().sendSuccess(
                            () -> Component.translatable("heliolune.command.help"), false);
                    return Command.SINGLE_SUCCESS;
                }))
                .then(Commands.literal("debug")
                        .then(Commands.literal("sky").executes(context -> debugSky(context.getSource())))
                        .then(Commands.literal("eclipse").executes(context -> debugEclipse(context.getSource())))
                        .then(Commands.literal("band").executes(context -> debugBand(context.getSource())))));
    }

    // ---- Command implementations ----

    private static int harmony(CommandSourceStack source, Collection<ServerPlayer> targets) {
        MinecraftServer server = source.getServer();
        if (server == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        if (targets == null) {
            ServerPlayer self = source.getPlayer();
            targets = self != null ? List.of(self) : server.getPlayerList().getPlayers();
        }
        HelioluneServerConfig.Settings settings = HelioluneServerConfig.get();
        int durationTicks = harmonyDurationTicks(settings.durationSeconds());
        int granted = 0;
        for (ServerPlayer player : targets) {
            if (!player.isAlive()) {
                continue;
            }
            // A manual grant is independent of the automatic event; remove the
            // event marker so the event's end cleanup does not take it away.
            player.removeTag(SunMoonHarmonyService.EVENT_TAG);
            player.addEffect(new MobEffectInstance(Heliolune.SUN_MOON_HARMONY.asHolder(),
                    durationTicks, 0, false, true, true));
            granted++;
        }
        if (granted == 0) {
            source.sendFailure(Component.translatable("heliolune.command.harmony.none"));
            return 0;
        }
        int count = granted;
        int seconds = settings.durationSeconds();
        source.sendSuccess(() -> Component.translatable(
                "heliolune.command.harmony.success", count, seconds), false);
        return Command.SINGLE_SUCCESS;
    }

    public static int harmonyDurationTicks(int durationSeconds) {
        return Math.max(1, Math.min(1200, durationSeconds)) * 20;
    }

    private static int status(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        FictionalCalendar.LeapRule rule = config.calendarLeapRule();
        MoonPosition moon = OrbitalModel.moonAt(day);
        MoonEventModel.State state = MoonEventModel.evaluate(day, rule);
        source.sendSuccess(() -> Component.translatable("heliolune.command.status.header",
                FictionalCalendar.format(FictionalCalendar.fromDayNumber((long) Math.floor(day), rule)),
                fmt("%.4f", day), formatClockTime(day)), false);
        source.sendSuccess(() -> Component.translatable("heliolune.command.status.moon",
                Component.translatable(moon.phase().translationKey()),
                percent(moon.illumination()),
                fmt("%.2f", moon.distanceEr())), false);
        source.sendSuccess(() -> Component.translatable("heliolune.command.status.solar",
                Component.translatable(SolarCycle.phaseAt(day).translationKey()),
                fmt("%.3f", SolarCycle.activityIndex(day))), false);
        List<Component> active = activeEventNames(state);
        if (config.enabled()
                && HarmonySchedule.isActive(overworld.getSeed(), overworld.getOverworldClockTime())) {
            active.add(eventDisplayName("sun_moon_harmony"));
        }
        Component events = active.isEmpty()
                ? Component.translatable("heliolune.command.status.none")
                : joinComponents(active);
        source.sendSuccess(() -> Component.translatable("heliolune.command.status.events", events), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int trigger(CommandSourceStack source, String rawEvent, boolean force) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        String eventId = canonicalEvent(rawEvent);
        if (eventId == null) {
            source.sendFailure(Component.translatable("heliolune.command.trigger.unknown",
                    rawEvent, String.join(", ", SUPPORTED_EVENTS)));
            return 0;
        }
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        double target = findEventCenter(eventId, day, force, config.calendarLeapRule(),
                overworld.getSeed());
        if (Double.isNaN(target)) {
            source.sendFailure(Component.translatable("heliolune.command.trigger.not_found",
                    eventDisplayName(eventId)));
            return 0;
        }
        // Start a triggered solar eclipse at the first visual contact so the
        // player can watch the whole ingress -> totality -> egress sequence.
        // The gameplay window (buff, prompts) still uses its noon-centred
        // +/- TOTAL_SOLAR_WINDOW_DAYS window and therefore starts later.
        double triggerDay = "total_solar_eclipse".equals(eventId)
                ? SolarEclipseVisual.visualStart(target) : target;
        setClock(server, overworld, triggerDay);
        double finalTargetDay = triggerDay;
        source.sendSuccess(() -> Component.translatable("heliolune.command.trigger.success",
                eventDisplayName(eventId),
                FictionalCalendar.format(FictionalCalendar.fromDayNumber((long) Math.floor(finalTargetDay),
                        config.calendarLeapRule())),
                fmt("%.4f", finalTargetDay)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int skip(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        double target = skipTargetDay(day, config.calendarLeapRule(), overworld.getSeed());
        if (Double.isNaN(target)) {
            source.sendFailure(Component.translatable("heliolune.command.skip.none"));
            return 0;
        }
        setClock(server, overworld, target);
        source.sendSuccess(() -> Component.translatable("heliolune.command.skip.success",
                FictionalCalendar.format(FictionalCalendar.fromDayNumber((long) Math.floor(target),
                        config.calendarLeapRule())),
                fmt("%.4f", target)), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int reload(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        if (server == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        HelioluneServerConfig.reload();
        HelioluneEventPack.reload(server);
        PackRepository repository = server.getPackRepository();
        List<String> selected = new ArrayList<>(repository.getSelectedIds());
        repository.reload();
        Set<String> disabled = new HashSet<>(
                server.getWorldData().getDataConfiguration().dataPacks().getDisabled());
        for (String id : repository.getAvailableIds()) {
            if (!disabled.contains(id) && !selected.contains(id)) {
                selected.add(id);
            }
        }
        server.reloadResources(selected).whenComplete((ignored, throwable) -> {
            if (throwable != null) {
                Heliolune.LOGGER.warn("Heliolune reload of data packs failed", throwable);
            } else {
                HelioluneEventPack.reload(server);
            }
        });
        source.sendSuccess(() -> Component.translatable("heliolune.command.reload.success"), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int debugSky(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        HelioluneServerConfig.Settings config = HelioluneServerConfig.get();
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        FictionalCalendar.LeapRule rule = config.calendarLeapRule();
        net.minecraft.world.phys.Vec3 position = source.getPosition();
        Observer observer = WorldProjection.DEFAULT.observerAt(position.x, position.z);
        Vec3 sunDir = OrbitalModel.sunSkyDirection(day, observer.latitudeDeg(), observer.longitudeDeg());
        Vec3 moonDir = OrbitalModel.moonSkyDirection(day, observer.latitudeDeg(), observer.longitudeDeg());
        MoonPosition moon = OrbitalModel.moonAt(day);
        source.sendSuccess(() -> Component.translatable("heliolune.command.debug.sky",
                FictionalCalendar.format(FictionalCalendar.fromDayNumber((long) Math.floor(day), rule)),
                fmt("%.4f", day), formatClockTime(day),
                fmt("%.2f", altitudeDeg(sunDir)), fmt("%.2f", altitudeDeg(moonDir)),
                Component.translatable(moon.phase().translationKey()),
                percent(moon.illumination()),
                fmt("%.2f", moon.distanceEr())), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int debugEclipse(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        SolarEclipse solar = activeTotalSolar(day);
        LunarEclipse lunar = activeTotalLunar(day);
        source.sendSuccess(() -> Component.translatable("heliolune.command.debug.eclipse",
                yesNo(solar != null),
                solar == null ? "-" : fmt("%.4f", solar.greatestDay()),
                yesNo(lunar != null),
                lunar == null ? "-" : fmt("%.4f", MoonEventModel.lunarEclipseU2Day(lunar)),
                lunar == null ? "-" : fmt("%.4f", MoonEventModel.lunarEclipseU3Day(lunar))), false);
        return Command.SINGLE_SUCCESS;
    }

    private static int debugBand(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        ServerLevel overworld = server == null ? null : server.overworld();
        if (overworld == null) {
            source.sendFailure(Component.translatable("heliolune.command.no_server"));
            return 0;
        }
        double day = SunMoonHarmonyService.dayOf(overworld.getOverworldClockTime());
        SolarEclipse solar = activeTotalSolar(day);
        source.sendSuccess(() -> Component.translatable("heliolune.command.debug.band",
                yesNo(solar != null),
                solar == null ? "-" : fmt("%.4f", solar.greatestDay()),
                solar == null ? "-" : fmt("%.1f", solar.pathWidthKm()),
                solar == null ? "-" : fmt("%.1f", solar.maxDurationGameSeconds()),
                solar == null ? "-" : Integer.toString(solar.centerline().size())), false);
        return Command.SINGLE_SUCCESS;
    }

    // ---- Pure query helpers (package-visible for unit tests) ----

    public static String canonicalEvent(String raw) {
        if (raw == null) {
            return null;
        }
        String normalized = raw.trim().toLowerCase(Locale.ROOT).replace('-', '_');
        if ("super_moon".equals(normalized)) {
            normalized = "supermoon";
        } else if ("micro_moon".equals(normalized)) {
            normalized = "micromoon";
        }
        if ("solar_eclipse".equals(normalized)) {
            return "total_solar_eclipse";
        }
        if ("lunar_eclipse".equals(normalized) || "total_lunar_eclipse".equals(normalized)) {
            return "blood_moon";
        }
        if ("harmony".equals(normalized)) {
            return "sun_moon_harmony";
        }
        return SUPPORTED_EVENTS.contains(normalized) ? normalized : null;
    }

    private static boolean isDateEvent(String eventId) {
        return !"blood_moon".equals(eventId)
                && !"total_solar_eclipse".equals(eventId)
                && !"sun_moon_harmony".equals(eventId);
    }

    /** Center day (with fraction) of the date-based event on the given calendar day. */
    private static double dateEventInstant(String eventId, long calendarDay) {
        double middle = calendarDay + 0.5;
        if ("new_moon".equals(eventId) || "black_moon".equals(eventId)) {
            return MoonEventModel.newMoonInstant(middle);
        }
        return MoonEventModel.fullMoonInstant(middle);
    }

    private static boolean isDateEventActive(String eventId, double day, FictionalCalendar.LeapRule rule) {
        MoonEventModel.State state = MoonEventModel.evaluate(day, rule);
        return switch (eventId) {
            case "supermoon" -> state.supermoon();
            case "micromoon" -> state.micromoon();
            case "blue_moon" -> state.blueMoon();
            case "black_moon" -> state.blackMoon();
            case "harvest_moon" -> state.harvestMoon();
            case "hunters_moon" -> state.huntersMoon();
            case "full_moon" -> state.fullMoon();
            case "new_moon" -> state.newMoon();
            default -> false;
        };
    }

    private static boolean hasAnyDateEvent(MoonEventModel.State state) {
        return state.supermoon() || state.micromoon() || state.blueMoon() || state.blackMoon()
                || state.harvestMoon() || state.huntersMoon();
    }

    /**
     * Returns the display/trigger day of the next (or, with {@code force}, current)
     * occurrence of the given canonical event, or {@code NaN} when none is found in
     * the search range. Date-based events use the full/new moon instant; total lunar
     * eclipses use the shifted night window and start at its u2 (the beginning of
     * totality); total solar eclipses use the
     * global noon window center of the next eclipse whose visual window has not
     * started yet, so a trigger always plays a fresh ingress-to-egress animation.
     */
    public static double findEventCenter(String rawEventId, double fromDay, boolean force,
                                         FictionalCalendar.LeapRule rule) {
        return findEventCenter(rawEventId, fromDay, force, rule, 0L);
    }

    public static double findEventCenter(String rawEventId, double fromDay, boolean force,
                                         FictionalCalendar.LeapRule rule, long worldSeed) {
        String eventId = canonicalEvent(rawEventId);
        if (eventId == null) {
            return Double.NaN;
        }
        if ("sun_moon_harmony".equals(eventId)) {
            long clockTicks = HarmonySchedule.clockTicksOfDay(fromDay);
            HarmonySchedule.Window window = HarmonySchedule.nextWindow(worldSeed, clockTicks, force);
            return SunMoonHarmonyService.dayOf(window.startTick());
        }
        long calendarDay = (long) Math.floor(fromDay);
        if (isDateEvent(eventId)) {
            boolean active = isDateEventActive(eventId, fromDay, rule);
            if (active && force) {
                return dateEventInstant(eventId, calendarDay);
            }
            long start = (active && !force) ? calendarDay + 1 : calendarDay;
            long last = (long) Math.floor(fromDay + SEARCH_DAYS);
            for (long candidate = start; candidate <= last; candidate++) {
                if (isDateEventActive(eventId, candidate + 0.5, rule)) {
                    return dateEventInstant(eventId, candidate);
                }
            }
            return Double.NaN;
        }
        if ("blood_moon".equals(eventId)) {
            LunarEclipse active = activeTotalLunar(fromDay);
            if (active != null && force) {
                return MoonEventModel.lunarEclipseU2Day(active);
            }
            double searchStart = Math.max(0.0, fromDay - 1.0);
            for (int window = 0; window < ECLIPSE_SEARCH_WINDOWS; window++) {
                double end = searchStart + ECLIPSE_SEARCH_SPAN;
                for (LunarEclipse eclipse : LunarEclipseCalculator.findLunarEclipses(searchStart, end)) {
                    if (eclipse.total() && MoonEventModel.lunarEclipseU2Day(eclipse) > fromDay) {
                        return MoonEventModel.lunarEclipseU2Day(eclipse);
                    }
                }
                searchStart = end;
            }
            return Double.NaN;
        }
        SolarEclipse active = activeTotalSolar(fromDay);
        SolarEclipse next = SunMoonHarmonyService.nextTotalSolarEclipse(
                active != null ? active.greatestDay() + 0.5 : fromDay);
        if (next == null) {
            return Double.NaN;
        }
        double center = MoonEventModel.solarEclipseWindowCenter(next.greatestDay());
        if (fromDay >= SolarEclipseVisual.visualStart(center)) {
            // That eclipse has already started (or finished): its visual is
            // latched on the client, so trigger the following eclipse instead
            // of rewinding the same one.
            SolarEclipse following = SunMoonHarmonyService.nextTotalSolarEclipse(next.greatestDay() + 0.5);
            return following == null
                    ? Double.NaN
                    : MoonEventModel.solarEclipseWindowCenter(following.greatestDay());
        }
        return center;
    }

    /**
     * Returns the day after the currently active Heliolune event(s) have ended, or
     * {@code NaN} when no event is active. Blood moon ends after u3; a total solar
     * eclipse ends after its trigger window; date-based events end at the next midnight.
     */
    public static double skipTargetDay(double day, FictionalCalendar.LeapRule rule) {
        return skipTargetDay(day, rule, 0L);
    }

    public static double skipTargetDay(double day, FictionalCalendar.LeapRule rule, long worldSeed) {
        double target = Double.NaN;
        LunarEclipse lunar = activeTotalLunar(day);
        if (lunar != null) {
            target = Math.max(targetOr(target, day),
                    MoonEventModel.lunarEclipseU3Day(lunar) + SKIP_AFTER_TOTALITY_DAYS);
        }
        SolarEclipse solar = activeTotalSolar(day);
        if (solar != null) {
            double center = MoonEventModel.solarEclipseWindowCenter(solar.greatestDay());
            target = Math.max(targetOr(target, day),
                    SolarEclipseVisual.visualEnd(center) + SKIP_AFTER_SOLAR_WINDOW_DAYS);
        }
        if (hasAnyDateEvent(MoonEventModel.evaluate(day, rule))) {
            target = Math.max(targetOr(target, day),
                    Math.floor(day) + 1.0 + 1.0 / FictionalCalendar.TICKS_PER_DAY);
        }
        HarmonySchedule.Window harmony = HarmonySchedule.activeWindow(
                worldSeed, HarmonySchedule.clockTicksOfDay(day));
        if (harmony != null) {
            target = Math.max(targetOr(target, day),
                    SunMoonHarmonyService.dayOf(harmony.endTick()));
        }
        return target;
    }

    private static double targetOr(double target, double fallback) {
        return Double.isNaN(target) ? fallback : target;
    }

    private static LunarEclipse activeTotalLunar(double day) {
        for (LunarEclipse eclipse : LunarEclipseCalculator.findLunarEclipses(day - 1.5, day + 1.5)) {
            if (MoonEventModel.isLunarTotalWindow(eclipse, day)) {
                return eclipse;
            }
        }
        return null;
    }

    private static SolarEclipse activeTotalSolar(double day) {
        long calendarDay = (long) Math.floor(day);
        for (SolarEclipse eclipse : EclipseCalculator.findSolarEclipses(calendarDay - 1.0, calendarDay + 2.0)) {
            if (eclipse.type() == SolarEclipseType.TOTAL
                    && (long) Math.floor(eclipse.greatestDay()) == calendarDay
                    && Math.abs(day - MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay()))
                    <= MoonEventModel.TOTAL_SOLAR_WINDOW_DAYS) {
                return eclipse;
            }
        }
        return null;
    }

    private static List<Component> activeEventNames(MoonEventModel.State state) {
        List<Component> names = new ArrayList<>();
        if (state.supermoon()) {
            names.add(eventDisplayName("supermoon"));
        }
        if (state.micromoon()) {
            names.add(eventDisplayName("micromoon"));
        }
        if (state.blueMoon()) {
            names.add(eventDisplayName("blue_moon"));
        }
        if (state.blackMoon()) {
            names.add(eventDisplayName("black_moon"));
        }
        if (state.harvestMoon()) {
            names.add(eventDisplayName("harvest_moon"));
        }
        if (state.huntersMoon()) {
            names.add(eventDisplayName("hunters_moon"));
        }
        if (state.bloodMoon()) {
            names.add(eventDisplayName("blood_moon"));
        }
        if (state.totalSolarEclipse()) {
            names.add(eventDisplayName("total_solar_eclipse"));
        }
        return names;
    }

    private static Component eventDisplayName(String eventId) {
        return switch (eventId) {
            case "full_moon" -> Component.translatable("heliolune.moon_phase.full_moon");
            case "new_moon" -> Component.translatable("heliolune.moon_phase.new_moon");
            case "blood_moon" -> Component.translatable("heliolune.event.blood_moon");
            case "total_solar_eclipse" -> Component.translatable("heliolune.solar_eclipse.total");
            case "sun_moon_harmony" -> Component.translatable("heliolune.event.sun_moon_harmony");
            default -> HelioluneEventPack.displayName(eventId, "heliolune.event." + eventId);
        };
    }

    private static Component yesNo(boolean value) {
        return Component.translatable(value ? "heliolune.value.yes" : "heliolune.value.no");
    }

    private static Component joinComponents(List<Component> parts) {
        MutableComponent result = Component.empty();
        for (int i = 0; i < parts.size(); i++) {
            if (i > 0) {
                result.append(", ");
            }
            result.append(parts.get(i));
        }
        return result;
    }

    private static void setClock(MinecraftServer server, ServerLevel overworld, double targetDay) {
        long ticks = Math.max(0L, Math.round(targetDay * FictionalCalendar.TICKS_PER_DAY
                - FictionalCalendar.MIDNIGHT_OFFSET_TICKS));
        Holder<WorldClock> clock = server.registryAccess()
                .lookupOrThrow(Registries.WORLD_CLOCK)
                .getOrThrow(WorldClocks.OVERWORLD);
        server.clockManager().setTotalTicks(clock, ticks);
    }

    private static double altitudeDeg(Vec3 direction) {
        double y = Math.max(-1.0, Math.min(1.0, direction.y()));
        return Math.toDegrees(Math.asin(y));
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String percent(double fraction) {
        return Math.round(fraction * 100.0) + "%";
    }

    private static String formatClockTime(double day) {
        double fraction = day - Math.floor(day);
        int minutes = (int) Math.floor(fraction * 1440.0 + 1.0e-6) % 1440;
        return String.format(Locale.ROOT, "%02d:%02d", minutes / 60, minutes % 60);
    }

    private static String fmt(String format, Object... args) {
        return String.format(Locale.ROOT, format, args);
    }
}
