package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopMotion;
import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScene;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule;
import com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopPresenceContext;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;

import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Companionship.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

public final class DesktopDialogueExperienceChecks {
    private static int checks;
    private static final List<String> report = new ArrayList<>();
    private record Line(long at, DesktopDialogueSelector.Selection selection) { }

    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        sparseDesktop(); longRuns(); categoryBalance(); resources(root);
        checks += DesktopDialogueDiagnosticsChecks.run(root);
        Path output = root.resolve("build/reports/proactive-phase3/experience.txt");
        Files.createDirectories(output.getParent());
        Files.writeString(output, "Deterministic virtual-time scenarios; not a human playtest.\n" + String.join("\n", report)
                + "\nChecks passed: " + checks + "\n");
        System.out.println("DesktopDialogueExperienceChecks: " + checks + " checks passed");
    }

    private static void sparseDesktop() {
        int min = Integer.MAX_VALUE, max = 0;
        for (int seed = 0; seed < 32; seed++) {
            var lines = simulate(NATURAL, 30 * MINUTE, true, seed);
            check(lines.size() >= 3, "Responsive sparse desktop offers three topics in thirty minutes; seed=" + seed + ", lines=" + lines.size());
            check(lines.stream().map(line -> line.selection().event().kind().topic).distinct().count() >= 3,
                    "Sparse desktop content is not the same subject reworded");
            min = Math.min(min, lines.size()); max = Math.max(max, lines.size());
            verifyLimits(lines, NATURAL);
        }
        report.add("32 natural-mode runs, 30 minutes, no app/clock/history data, user responds: " + min + "-" + max + " distinct-topic lines.");
        var unattended = simulate(NATURAL, 30 * MINUTE, false, 0);
        check(unattended.size() == 2, "Two unanswered topics become quiet, rather than filling the hourly quota");
        report.add("Unanswered natural-mode run: " + unattended.size() + " lines, then low disturbance.");
    }

    private static void longRuns() {
        for (var mode : DesktopAwarenessPolicy.Companionship.values()) {
            int min = Integer.MAX_VALUE, max = 0;
            for (int seed = 0; seed < 16; seed++) {
                var lines = simulate(mode, 6 * HOUR, true, seed);
                verifyLimits(lines, mode);
                if (mode == QUIET) check(lines.isEmpty(), "Quiet mode never starts ambient speech");
                else check(lines.size() >= 10, "Local content stays usable without AI across several hours");
                min = Math.min(min, lines.size()); max = Math.max(max, lines.size());
            }
            report.add("16 six-hour " + mode + " runs: " + min + "-" + max + " lines; quotas, question share, topic cooldown and no repeats checked.");
        }
        var unattended = simulate(ACTIVE, 3 * HOUR, false, 20);
        for (int i = 2; i < unattended.size(); i += 2)
            check(unattended.get(i).at() - unattended.get(i - 1).at() >= 32 * MINUTE,
                    "Each pair of unanswered lines leaves the response window and thirty-minute low-disturbance interval");
    }

    private static void verifyLimits(List<Line> lines, DesktopAwarenessPolicy.Companionship mode) {
        var used = new HashSet<String>();
        var lastTopics = new HashMap<String, Long>();
        long previous = Long.MIN_VALUE;
        boolean lastQuestion = false;
        for (var line : lines) {
            var kind = line.selection().event().kind();
            check(used.add(line.selection().key()), "A displayed local variant never repeats within a run");
            check(!kind.application() && kind.category() == DesktopDialoguePreferences.Category.CHARACTER,
                    "Sparse runs do not invent app observations, memories or measured time");
            if (previous != Long.MIN_VALUE) check(line.at() - previous >= mode.minMinutes * MINUTE, "Mode minimum interval is preserved");
            var previousTopic = lastTopics.put(kind.topic, line.at());
            if (previousTopic != null) check(line.at() - previousTopic >= 45 * MINUTE, "Topic cooldown remains forty-five minutes");
            var rolling = lines.stream().filter(value -> value.at() <= line.at() && line.at() - value.at() < HOUR).toList();
            check(rolling.size() <= mode.hourlyLines, "Ordinary lines share the rolling hourly cap");
            if (kind.question()) check(rolling.stream().filter(value -> value.selection().event().kind().question()).count() * 3 <= rolling.size(),
                    "A new question never exceeds a third of the rolling delivery window");
            check(!kind.question() || !lastQuestion, "No consecutive questions");
            lastQuestion = kind.question(); previous = line.at();
        }
    }

    private static List<Line> simulate(DesktopAwarenessPolicy.Companionship mode, long duration, boolean responds, int seed) {
        var schedule = new DesktopCompanionshipSchedule();
        var selector = new DesktopDialogueSelector();
        var candidates = new DesktopDialogueCandidates(schedule, selector, new DesktopDialogueDiagnostics());
        var observations = new DesktopDialogueObservations();
        var scene = new DesktopScene(List.of(), List.of(new DesktopMotion.Area(0, 0, 1000, 1000)));
        var random = new Random(seed);
        var lines = new ArrayList<Line>();
        long respondAt = Long.MAX_VALUE;
        for (long now = 0; now <= duration; now += SECOND) {
            if (now == respondAt) { schedule.userResponded(now); schedule.chatFinished(now); }
            schedule.advance(now);
            var body = new DesktopPresenceContext.Body(DesktopPresenceContext.Pose.STANDING, 1, 1, "center", "bottom", null, now);
            observations.observe(body, scene, now, true, false, false, 12, 0).forEach(candidates::offer);
            var selection = candidates.select(now, mode, random, DesktopDialoguePreferences.DEFAULT::allows, event -> true, (event, key) -> true);
            if (selection == null) continue;
            schedule.delivered(now, mode, selection.event().kind().question(), random);
            selector.delivered(selection, now);
            lines.add(new Line(now, selection));
            if (responds) respondAt = now + SECOND;
        }
        return lines;
    }

    private static void categoryBalance() {
        var representatives = List.of(WINDOWS, MUSING, SHARED_MEMORY, APP_EDITOR, PERIODIC);
        var counts = new EnumMap<DesktopDialogueBalance.Group, Integer>(DesktopDialogueBalance.Group.class);
        var balance = new DesktopDialogueBalance();
        var random = new Random(183);
        for (int i = 0; i < 20_000; i++) {
            double ticket = random.nextDouble() * Arrays.stream(DesktopDialogueBalance.Group.values()).mapToDouble(balance::weight).sum();
            var selected = DesktopDialogueBalance.Group.TIME;
            for (var group : DesktopDialogueBalance.Group.values()) {
                ticket -= balance.weight(group);
                if (ticket <= 0) { selected = group; break; }
            }
            counts.merge(selected, 1, Integer::sum);
            final var group = selected;
            balance.delivered(representatives.stream().filter(kind -> DesktopDialogueBalance.group(kind) == group).findFirst().orElseThrow());
        }
        var expected = new double[] { .30, .25, .20, .15, .10 };
        for (var group : DesktopDialogueBalance.Group.values()) {
            double share = counts.getOrDefault(group, 0) / 20_000.0;
            check(Math.abs(share - expected[group.ordinal()]) < .05, "Long-run weights track the target mix for " + group + ": " + share);
        }
        report.add("20,000 all-category balance draws: " + counts + "; each within five percentage points of its target.");
        check(DesktopDialogueBalance.group(STORY) == DesktopDialogueBalance.group(MUSING), "Stories and musings share one target budget");
        var before = balance.weight(DesktopDialogueBalance.Group.DISCOVERY);
        balance.delivered(PAT);
        check(before == balance.weight(DesktopDialogueBalance.Group.DISCOVERY), "Interaction feedback does not skew ordinary category balance");

        var base = representatives.stream().map(kind -> new DesktopDialogueEvent(kind, 0)).toList();
        var crowded = new ArrayList<>(base);
        for (var kind : List.of(PROJECT_PLAN, PLACE_LIKED, PLACE_NAMED, PREFERENCE, COMPLETED_TASK)) crowded.add(new DesktopDialogueEvent(kind, 0));
        for (int seed = 0; seed < 512; seed++) {
            var selector = new DesktopDialogueSelector();
            var first = selector.rank(base, 0, new Random(seed)).get(0);
            var more = selector.rank(crowded, 0, new Random(seed)).get(0);
            check(DesktopDialogueBalance.group(first.kind()) == DesktopDialogueBalance.group(more.kind()),
                    "More candidate kinds do not buy extra category probability");
            var feedback = new ArrayList<>(crowded); feedback.add(new DesktopDialogueEvent(PAT, 0));
            check(selector.rank(feedback, 0, new Random(seed)).get(0).kind() == PAT, "User feedback outranks ordinary categories");
            check(selector.rank(crowded, 0, new Random(seed), event -> event.kind() == MUSING).get(0).kind() == MUSING,
                    "Unavailable categories are filtered before balance selection");
        }
        check(new DesktopDialogueSelector().rank(List.of(new DesktopDialogueEvent(MUSING, 0)), MINUTE, random).isEmpty(),
                "Ranking never resuscitates expired events");
        var freshDiscovery = new DesktopDialogueEvent(EDGE, 0);
        check(new DesktopDialogueSelector().rank(List.of(new DesktopDialogueEvent(MUSING, 0), freshDiscovery), 0, random).get(0) == freshDiscovery,
                "Completed one-off spatial discoveries retain priority over ambient topics");
    }

    private static void resources(Path root) throws Exception {
        for (String language : List.of("zh_cn", "en_us")) {
            var json = JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/herobrine_companion/lang/" + language + ".json"))).getAsJsonObject();
            var text = new HashSet<String>();
            for (var kind : List.of(MUSING, PERSPECTIVE, POSSIBILITIES, WORDPLAY)) {
                for (int i = 0; i < DesktopDialogueSelector.variants(kind); i++) {
                    var line = json.get("gui.herobrine_companion.desktop.dialogue.line." + kind.key() + "." + i).getAsString();
                    check(text.add(line), "Ambient statement variants are distinct");
                    check(!line.contains("?") && !line.contains("？") && !line.contains("%"), "Ambient statements contain no question or observation placeholder");
                    check(language.equals("zh_cn") ? line.codePointCount(0, line.length()) <= 45 : line.split("\\s+").length <= 28,
                            "New local statements meet the brief-dialogue length budget");
                }
            }
            for (var kind : DesktopDialogueChecks.CLICK_KINDS) {
                String prefix = "gui.herobrine_companion.desktop.dialogue.line." + kind.key() + ".";
                check(json.keySet().stream().filter(k -> k.startsWith(prefix)).count() == 3, "Exactly three published variants: " + prefix);
                for (int i = 0; i < 3; i++) {
                    String line = json.get(prefix + i).getAsString();
                    check(text.add(line) && (language.equals("zh_cn") ? line.codePointCount(0, line.length()) <= 45 : line.split("\\s+").length <= 28),
                            "Interaction wording is short and distinct: " + prefix + i);
                    String lower = line.toLowerCase(Locale.ROOT);
                    check(List.of("次元壁", "世界法则", "存在锚点", "数据尘埃", "这边的规则护不住你", "作为一个ai", "as an ai", "data dust", "existence anchor", "dimensional wall", "%s", "<think>")
                            .stream().noneMatch(lower::contains), "Interaction wording avoids stylized templates: " + prefix + i);
                }
            }
            for (String key : List.of("enabled", "disabled", "cleared", "unavailable", "budget", "counter"))
                check(json.has("gui.herobrine_companion.desktop.dialogue.debug." + key), "Debug controls are localized");
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
