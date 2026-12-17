package github.yifei.heliolune;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import github.yifei.heliolune.astronomy.EclipseCalculator;
import github.yifei.heliolune.astronomy.FictionalCalendar;
import github.yifei.heliolune.astronomy.LunarEclipse;
import github.yifei.heliolune.astronomy.LunarEclipseCalculator;
import github.yifei.heliolune.astronomy.MoonEventModel;
import github.yifei.heliolune.astronomy.SolarEclipse;
import github.yifei.heliolune.astronomy.SolarEclipseType;
import github.yifei.heliolune.astronomy.SolarEclipseVisual;
import github.yifei.heliolune.command.HelioluneAdminCommand;
import github.yifei.heliolune.effect.HarmonySchedule;
import github.yifei.heliolune.effect.SunMoonHarmonyService;
import github.yifei.heliolune.gameplay.HelioluneEclipseWarp;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.commands.CommandSource;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.SharedConstants;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.PermissionSet;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HelioluneCommandTest {
    @BeforeAll
    static void bootstrapRegistries() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void registersAdminCommandTree() {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        Heliolune.registerCommandTree(dispatcher);

        var heliolune = dispatcher.getRoot().getChild("heliolune");
        assertNotNull(heliolune);
        assertEquals(9, heliolune.getChildren().size());
        assertNotNull(heliolune.getChild("status"));
        assertNotNull(heliolune.getChild("trigger"));
        assertNotNull(heliolune.getChild("trigger").getChild("event").getChild("force"));
        var force = heliolune.getChild("force");
        assertNotNull(force);
        assertNotNull(force.getChild("solar_eclipse"));
        assertNotNull(force.getChild("lunar_eclipse"));
        assertNotNull(heliolune.getChild("skip"));
        var harmony = heliolune.getChild("harmony");
        assertNotNull(harmony);
        assertNotNull(harmony.getChild("targets"));
        assertNotNull(heliolune.getChild("reload"));
        assertNotNull(heliolune.getChild("verify"));
        assertNotNull(heliolune.getChild("help"));
        var debug = heliolune.getChild("debug");
        assertNotNull(debug);
        assertNotNull(debug.getChild("sky"));
        assertNotNull(debug.getChild("eclipse"));
        assertNotNull(debug.getChild("band"));
        assertNotNull(dispatcher.getRoot().getChild("heliolune_eclipse_tp"));
    }

    @Test
    void adminCommandsRequirePermissionLevelTwo() throws Exception {
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        Heliolune.registerCommandTree(dispatcher);
        CommandSourceStack noPermissions = stack(PermissionSet.NO_PERMISSIONS, null);
        CommandSourceStack allPermissions = stack(PermissionSet.ALL_PERMISSIONS, null);
        assertFalse(dispatcher.getRoot().getChild("heliolune").getRequirement().test(noPermissions));
        assertTrue(dispatcher.getRoot().getChild("heliolune").getRequirement().test(allPermissions));
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("heliolune status", noPermissions));
        var warp = dispatcher.getRoot().getChild("heliolune_eclipse_tp");
        assertNotNull(warp);
        assertTrue(warp.getRequirement().test(noPermissions),
                "the warp command must be usable without GM permissions");
    }

    @Test
    void statusWithoutServerFailsGracefully() throws Exception {
        Language original = Language.getInstance();
        try {
            Language.inject(TestLanguageSupport.load("en_us"));
            List<String> messages = new ArrayList<>();
            int result = execute("heliolune status", messages);
            assertEquals(0, result);
            assertTrue(messages.stream().anyMatch(line -> line.contains("requires a running server world")),
                    messages.toString());
        } finally {
            Language.inject(original);
        }
    }

    @Test
    void harmonyWithoutServerFailsGracefully() throws Exception {
        Language original = Language.getInstance();
        try {
            Language.inject(TestLanguageSupport.load("en_us"));
            List<String> messages = new ArrayList<>();
            int result = execute("heliolune harmony", messages);
            assertEquals(0, result);
            assertTrue(messages.stream().anyMatch(line -> line.contains("requires a running server world")),
                    messages.toString());
            assertEquals(1200, HelioluneAdminCommand.harmonyDurationTicks(60));
            assertEquals(20, HelioluneAdminCommand.harmonyDurationTicks(0));
            assertEquals(24000, HelioluneAdminCommand.harmonyDurationTicks(1200));
            assertEquals(24000, HelioluneAdminCommand.harmonyDurationTicks(9999));
        } finally {
            Language.inject(original);
        }
    }

    @Test
    void triggerAndSkipQueryHelpersUseAstronomicalModel() {
        FictionalCalendar.LeapRule rule = FictionalCalendar.LeapRule.EVERY_4_YEARS;
        assertEquals("supermoon", HelioluneAdminCommand.canonicalEvent(" Super-Moon "));
        assertEquals("total_solar_eclipse", HelioluneAdminCommand.canonicalEvent("solar_eclipse"));
        assertEquals("blood_moon", HelioluneAdminCommand.canonicalEvent("lunar_eclipse"));
        assertEquals("blood_moon", HelioluneAdminCommand.canonicalEvent("total_lunar_eclipse"));
        assertEquals("sun_moon_harmony", HelioluneAdminCommand.canonicalEvent("harmony"));
        assertEquals("sun_moon_harmony", HelioluneAdminCommand.canonicalEvent("sun_moon_harmony"));
        assertTrue(HelioluneAdminCommand.SUPPORTED_EVENTS.contains("sun_moon_harmony"));
        assertEquals(null, HelioluneAdminCommand.canonicalEvent("rainbow"));

        double supermoonDay = HelioluneAdminCommand.findEventCenter("supermoon", 0.0, false, rule);
        assertEquals(14.0, Math.floor(supermoonDay), 0.0);
        assertEquals(MoonEventModel.fullMoonInstant(14.5), supermoonDay, 1.0e-6);
        double nextSupermoon = HelioluneAdminCommand.findEventCenter("supermoon", 14.5, false, rule);
        assertTrue(nextSupermoon > 14.5);
        assertEquals(supermoonDay, HelioluneAdminCommand.findEventCenter("supermoon", 14.5, true, rule), 1.0e-6);

        SolarEclipse totalSolar = EclipseCalculator.findSolarEclipses(0.0, 1200.0).stream()
                .filter(eclipse -> eclipse.type() == SolarEclipseType.TOTAL)
                .findFirst().orElseThrow();
        double solarCenter = MoonEventModel.solarEclipseWindowCenter(totalSolar.greatestDay());
        assertEquals(solarCenter,
                HelioluneAdminCommand.findEventCenter("total_solar_eclipse", 0.0, false, rule), 1.0e-9);
        LunarEclipse totalLunar = LunarEclipseCalculator.findLunarEclipses(0.0, 1200.0).stream()
                .filter(LunarEclipse::total)
                .findFirst().orElseThrow();
        assertEquals(MoonEventModel.lunarEclipseU2Day(totalLunar),
                HelioluneAdminCommand.findEventCenter("blood_moon", 0.0, false, rule), 1.0e-9);

        assertEquals(15.0 + 1.0 / FictionalCalendar.TICKS_PER_DAY,
                HelioluneAdminCommand.skipTargetDay(14.5, rule), 1.0e-9);
        assertTrue(Double.isNaN(HelioluneAdminCommand.skipTargetDay(100.5, rule)));
        assertEquals(SolarEclipseVisual.visualEnd(solarCenter) + 0.02,
                HelioluneAdminCommand.skipTargetDay(solarCenter, rule), 1.0e-9);
        double lunarU2 = MoonEventModel.lunarEclipseU2Day(totalLunar);
        double lunarU3 = MoonEventModel.lunarEclipseU3Day(totalLunar);
        assertEquals(lunarU3 + 0.01,
                HelioluneAdminCommand.skipTargetDay((lunarU2 + lunarU3) * 0.5, rule),
                1.0e-9);

        // A daytime-only eclipse (real greatest 280.654) is moved to midnight
        // 281.0; forcing from afternoon 280.66 must still select that night.
        LunarEclipse afternoon = LunarEclipseCalculator.findLunarEclipses(0.0, 1200.0).stream()
                .filter(e -> e.total() && Math.floor(e.greatestDay()) == 280)
                .findFirst().orElseThrow();
        double shiftedU2 = MoonEventModel.lunarEclipseU2Day(afternoon);
        assertEquals(shiftedU2,
                HelioluneAdminCommand.findEventCenter("blood_moon", 280.66, false, rule), 1.0e-9);
        assertTrue(shiftedU2 > 280.66);
    }

    @Test
    void harmonyEventHelpersFollowDeterministicSchedule() {
        FictionalCalendar.LeapRule rule = FictionalCalendar.LeapRule.EVERY_4_YEARS;
        long seed = 0L;
        HarmonySchedule.Window window = HarmonySchedule.windowForCycle(seed, 5);
        double startDay = SunMoonHarmonyService.dayOf(window.startTick());
        double endDay = SunMoonHarmonyService.dayOf(window.endTick());
        HarmonySchedule.Window following = HarmonySchedule.windowForCycle(seed, 6);
        double followingStart = SunMoonHarmonyService.dayOf(following.startTick());

        assertEquals(startDay, HelioluneAdminCommand.findEventCenter(
                "sun_moon_harmony", startDay - 0.25, false, rule, seed), 1.0E-9);
        assertEquals(startDay, HelioluneAdminCommand.findEventCenter(
                "sun_moon_harmony", startDay - 0.25, true, rule, seed), 1.0E-9);
        assertEquals(followingStart, HelioluneAdminCommand.findEventCenter(
                "sun_moon_harmony", startDay + 0.1, false, rule, seed), 1.0E-9);
        assertEquals(startDay, HelioluneAdminCommand.findEventCenter(
                "sun_moon_harmony", startDay + 0.1, true, rule, seed), 1.0E-9);
        double skipped = HelioluneAdminCommand.skipTargetDay(startDay + 0.1, rule, seed);
        assertTrue(skipped >= endDay - 1.0E-9,
                "skip must move past the active harmony window");
    }

    @Test
    void forceSolarEclipseUsesGlobalNoonWindow() {
        SolarEclipse totalSolar = EclipseCalculator.findSolarEclipses(0.0, 1200.0).stream()
                .filter(eclipse -> eclipse.type() == SolarEclipseType.TOTAL)
                .findFirst().orElseThrow();
        double center = MoonEventModel.solarEclipseWindowCenter(totalSolar.greatestDay());
        assertEquals(Math.floor(totalSolar.greatestDay()) + 0.5, center, 1.0e-9);
        assertEquals(center, HelioluneAdminCommand.findEventCenter(
                "total_solar_eclipse", 0.0, false, FictionalCalendar.LeapRule.EVERY_4_YEARS), 1.0e-9);
        SolarEclipse following = EclipseCalculator.findSolarEclipses(
                        totalSolar.greatestDay() + 0.5, 1200.0).stream()
                .filter(eclipse -> eclipse.type() == SolarEclipseType.TOTAL)
                .findFirst().orElseThrow();
        double followingCenter = MoonEventModel.solarEclipseWindowCenter(following.greatestDay());
        assertEquals(center, HelioluneAdminCommand.findEventCenter(
                "total_solar_eclipse", center - 0.05, true,
                FictionalCalendar.LeapRule.EVERY_4_YEARS), 1.0e-9);
        // Once this eclipse's visual window has started, trigger/force picks
        // the following eclipse so the client's per-eclipse latch starts fresh.
        assertEquals(followingCenter, HelioluneAdminCommand.findEventCenter(
                "total_solar_eclipse", center, true, FictionalCalendar.LeapRule.EVERY_4_YEARS), 1.0e-9);
        assertEquals(followingCenter, HelioluneAdminCommand.findEventCenter(
                "total_solar_eclipse", center - 0.02, false,
                FictionalCalendar.LeapRule.EVERY_4_YEARS), 1.0e-9);
        assertTrue(MoonEventModel.isTotalSolarEclipseWindow(center));
        assertFalse(MoonEventModel.isTotalSolarEclipseWindow(center + 0.05));
        assertEquals(center - SolarEclipseVisual.VISUAL_WINDOW_DAYS
                        + SolarEclipseVisual.TRIGGER_LEAD_DAYS,
                SolarEclipseVisual.visualStart(center), 1.0e-12);
        assertEquals(center + SolarEclipseVisual.VISUAL_WINDOW_DAYS,
                SolarEclipseVisual.visualEnd(center), 1.0e-12);
    }

    @Test
    void configParsingUsesDocumentedDefaults() {
        assertEquals(HelioluneServerConfig.NotificationMode.TITLE,
                HelioluneServerConfig.parseNotificationMode(null));
        assertEquals(HelioluneServerConfig.NotificationMode.TITLE,
                HelioluneServerConfig.parseNotificationMode("unsupported"));
        assertEquals(HelioluneServerConfig.NotificationMode.TITLE,
                HelioluneServerConfig.parseNotificationMode("title"));
        assertEquals(HelioluneServerConfig.NotificationMode.BOTH,
                HelioluneServerConfig.parseNotificationMode("both"));
        assertEquals(HelioluneServerConfig.NotificationMode.OFF,
                HelioluneServerConfig.parseNotificationMode("off"));
        assertEquals(HelioluneServerConfig.NotificationMode.CHAT,
                HelioluneServerConfig.parseNotificationMode("Chat"));
        assertEquals(FictionalCalendar.LeapRule.EVERY_4_YEARS,
                HelioluneServerConfig.parseLeapRule(null));
        assertEquals(FictionalCalendar.LeapRule.NONE,
                HelioluneServerConfig.parseLeapRule("none"));
        assertEquals(FictionalCalendar.LeapRule.EVERY_4_YEARS,
                HelioluneServerConfig.parseLeapRule("bogus"));
        assertTrue(HelioluneEventPack.PROTECTED_SOLAR_EVENTS.contains("total_solar_eclipse"));
        assertTrue(HelioluneEventPack.PROTECTED_SOLAR_EVENTS.contains("solar_eclipse"));
        assertFalse(HelioluneEventPack.PROTECTED_SOLAR_EVENTS.contains("blood_moon"));
        assertFalse(HelioluneEventPack.PROTECTED_SOLAR_EVENTS.contains("supermoon"));
        assertTrue(HelioluneEventPack.NOTIFIABLE_EVENTS.contains("blood_moon"));
        assertTrue(HelioluneEventPack.NOTIFIABLE_EVENTS.contains("supermoon"));
        assertTrue(HelioluneServerConfig.parseBoolean(null, true));
        assertTrue(HelioluneServerConfig.parseBoolean("true", false));
        assertFalse(HelioluneServerConfig.parseBoolean("false", true));
        assertTrue(HelioluneServerConfig.parseBoolean("bogus", true));
    }

    @Test
    void eclipseWarpChatMessageHasClickableCommandAndHover() {
        Language original = Language.getInstance();
        try {
            Language.inject(TestLanguageSupport.load("zh_cn"));
            HelioluneEclipseWarp.Target solar =
                    new HelioluneEclipseWarp.Target(true, 118.4911, -100, 70, 200, 10.0F, -20.0F);
            Component solarMessage = HelioluneEclipseWarp.chatMessage(solar);
            assertEquals(0xFFD76A, solarMessage.getStyle().getColor().getValue());
            assertTrue(solarMessage.getStyle().isUnderlined());
            assertTrue(solarMessage.getStyle().getClickEvent() instanceof ClickEvent.RunCommand);
            ClickEvent.RunCommand click = (ClickEvent.RunCommand) solarMessage.getStyle().getClickEvent();
            assertEquals("heliolune_eclipse_tp", click.command());
            assertTrue(solarMessage.getStyle().getHoverEvent() instanceof HoverEvent.ShowText);
            String text = solarMessage.getString();
            assertTrue(text.contains("-100") && text.contains("70") && text.contains("200"), text);
            assertTrue(text.contains("日全食") && text.contains("传送"), text);

            HelioluneEclipseWarp.Target lunar =
                    new HelioluneEclipseWarp.Target(false, 102.9774, 12, 64, -34, 0.0F, 0.0F);
            Component lunarMessage = HelioluneEclipseWarp.chatMessage(lunar);
            assertEquals(0xD0342C, lunarMessage.getStyle().getColor().getValue());
            assertEquals("heliolune_eclipse_tp",
                    ((ClickEvent.RunCommand) lunarMessage.getStyle().getClickEvent()).command());
            assertTrue(lunarMessage.getString().contains("血月"), lunarMessage.getString());
        } finally {
            Language.inject(original);
        }
    }

    @Test
    void globalTotalSolarEclipseWindowsAreAnchoredAtNoon() {
        List<SolarEclipse> totals = EclipseCalculator.findSolarEclipses(0.0, 1200.0).stream()
                .filter(eclipse -> eclipse.type() == SolarEclipseType.TOTAL)
                .toList();
        assertFalse(totals.isEmpty());
        for (SolarEclipse eclipse : totals) {
            long calendarDay = (long) Math.floor(eclipse.greatestDay());
            double center = calendarDay + 0.5;
            assertEquals(center, MoonEventModel.solarEclipseWindowCenter(eclipse.greatestDay()), 1.0e-9);
            assertEquals(center, MoonEventModel.totalSolarEclipseWindowCenter(calendarDay), 1.0e-9);
            assertTrue(MoonEventModel.isTotalSolarEclipseWindow(center));
            assertTrue(MoonEventModel.evaluate(center).totalSolarEclipse());
            assertFalse(MoonEventModel.isTotalSolarEclipseWindow(center + 0.05));
            assertFalse(MoonEventModel.evaluate(center + 0.05).totalSolarEclipse());
        }
        assertTrue(Double.isNaN(MoonEventModel.totalSolarEclipseWindowCenter(0L)));
    }

    @Test
    void eventNotificationsHavePerEventColorsAndSubtitles() {
        assertEquals(0xFFD76A, HelioluneEventPack.defaultColor("supermoon"));
        assertEquals(0xD0342C, HelioluneEventPack.defaultColor("blood_moon"));
        assertTrue(HelioluneEventPack.defaultColor("supermoon")
                != HelioluneEventPack.defaultColor("blood_moon"));
        assertEquals(0xFFA94D, HelioluneEventPack.parseColor("#FFA94D"));
        assertEquals(0xFFA94D, HelioluneEventPack.parseColor("0xffa94d"));
        assertEquals(0x112233, HelioluneEventPack.parseColor("112233"));
        assertNull(HelioluneEventPack.parseColor("not-a-color"));

        Component title = HelioluneEventPack.announcement("blood_moon", "heliolune.event.blood_moon");
        Component subtitle = HelioluneEventPack.subtitle("blood_moon", "heliolune.event.blood_moon");
        assertNotNull(title.getStyle().getColor());
        assertEquals(0xD0342C, title.getStyle().getColor().getValue());
        assertNotNull(subtitle.getStyle().getColor());
        assertEquals(0xD0342C, subtitle.getStyle().getColor().getValue());
    }

    @Test
    void executesVerifyInEnglishAndChinese() throws Exception {
        Language original = Language.getInstance();
        try {
            for (String locale : List.of("en_us", "zh_cn")) {
                Language.inject(TestLanguageSupport.load(locale));
                List<String> messages = new ArrayList<>();
                int result = execute("heliolune verify", messages);

                assertEquals(1, result);
                String expectedHeader = locale.equals("en_us")
                        ? "Heliolune P1 astronomy verification"
                        : "Heliolune P1 天文验证";
                assertTrue(messages.stream().anyMatch(line -> line.startsWith(expectedHeader)),
                        locale + ": " + messages);
                assertTrue(messages.stream().anyMatch(line -> line.contains("CenterCheck=OK")), locale);
                assertTrue(messages.stream().noneMatch(line -> line.contains("heliolune.")),
                        locale + " leaked a translation key: " + messages);
                if (locale.equals("en_us")) {
                    assertTrue(messages.stream().anyMatch(line -> line.contains("Total Solar Eclipse")),
                            "en_us eclipse type name missing: " + messages);
                } else {
                    assertTrue(messages.stream().anyMatch(line -> line.contains("日全食")),
                            "zh_cn eclipse type name missing: " + messages);
                }
            }
        } finally {
            Language.inject(original);
        }
    }

    @Test
    void helpMessageIsLocalized() throws Exception {
        Language original = Language.getInstance();
        try {
            for (String locale : List.of("en_us", "zh_cn")) {
                Language.inject(TestLanguageSupport.load(locale));
                List<String> messages = new ArrayList<>();
                int result = execute("heliolune help", messages);

                assertEquals(1, result);
                assertEquals(1, messages.size());
                assertTrue(messages.get(0).contains("verify"), locale);
                assertTrue(messages.get(0).contains("/heliolune status"), locale);
                assertTrue(messages.get(0).contains("trigger <event>"), locale);
                assertTrue(messages.get(0).contains("harmony [targets]"), locale);
                assertTrue(messages.get(0).contains("debug sky|eclipse|band"), locale);
                assertTrue(messages.get(0).contains("heliolune_eclipse_tp"), locale);
                assertFalse(messages.get(0).contains("heliolune.command.help"), locale);
            }
        } finally {
            Language.inject(original);
        }
    }

    private static int execute(String command, List<String> messages) throws Exception {
        CommandSourceStack stack = stack(PermissionSet.ALL_PERMISSIONS, messages);
        CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
        Heliolune.registerCommandTree(dispatcher);
        return dispatcher.execute(command, stack);
    }

    private static CommandSourceStack stack(PermissionSet permissions, List<String> messages) {
        CommandSource output = new CommandSource() {
            @Override
            public void sendSystemMessage(Component message) {
                if (messages != null) {
                    messages.add(message.getString());
                }
            }

            @Override
            public boolean acceptsSuccess() {
                return true;
            }

            @Override
            public boolean acceptsFailure() {
                return true;
            }

            @Override
            public boolean shouldInformAdmins() {
                return false;
            }
        };
        return new CommandSourceStack(
                output, Vec3.ZERO, Vec2.ZERO, null, permissions,
                Component.literal("heliolune-test"), null);
    }
}
