package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import com.whitecloud233.modid.herobrine_companion.client.desktop.*;
import java.util.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.awareness.DesktopCompanionshipSchedule.*;
import static com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue.DesktopDialogueEvent.Kind.*;

final class DesktopDialogueStoryChecks {
    private static int checks;
    private static final DesktopMotion.Area DISPLAY = new DesktopMotion.Area(0, 0, 1000, 1000);
    private static final DesktopScene.Window SUPPORT = new DesktopScene.Window(new DesktopScene.WindowId(1, 2), 0, 100, 500, 500, true);
    private static final DesktopDialogueLocation PLACE = new DesktopDialogueLocation(1, 1, "right", "bottom", DISPLAY, SUPPORT);

    static int run() { facts(); buildPlans(); stories(); scripts(); returnCues(); preferences(); return checks; }

    private static void buildPlans() {
        var facts = new DesktopDialogueFacts();
        for (String uncertain : List.of("我想建个城堡吗？", "如果我想建个城堡", "我不想建图书馆", "我想建图书馆但不建了", "I might build a bridge", "I want to build a castle or a bridge"))
            check(DesktopBuildPlan.stated(uncertain) == null, "Uncertain wording does not establish a plan: " + uncertain);
        user(facts, "我打算建造一座城堡", 0);
        var castle = fact(facts, PROJECT_PLAN, SECOND);
        check(castle != null && castle.detail().equals("城堡"), "Construction plans are not restricted to the library example");
        check(fact(facts, BUILD_PLAN, SECOND) == null, "Generic projects never enter the library-specific script");
        user(facts, "我刚完成了屋顶", 2 * SECOND);
        check(facts.relevant(castle, PLACE, false, 2 * SECOND), "An unrelated completion does not cancel a construction plan");
        user(facts, "城堡建好了", 3 * SECOND);
        check(!facts.relevant(castle, PLACE, false, 3 * SECOND), "An explicit matching completion withdraws old candidates");
        user(facts, "I plan to build a bridge", 4 * SECOND);
        var bridge = fact(facts, PROJECT_PLAN, 4 * SECOND);
        check(bridge != null && bridge.detail().equals("bridge"), "English construction plans retain their actual subject");
        user(facts, "cancel the bridge plan", 5 * SECOND);
        check(!facts.relevant(bridge, PLACE, false, 5 * SECOND), "English cancellation withdraws the matching project");
        user(facts, "我想建一个图书馆", 6 * SECOND);
        check(fact(facts, BUILD_PLAN, 6 * SECOND) != null, "Library plans retain their dedicated conversation");
        user(facts, "我准备建造一座图书馆，入口还没定", 7 * SECOND);
        check(fact(facts, BUILD_PLAN, 7 * SECOND).detail().equals("图书馆"), "A concrete detail after the stated plan does not hide its subject");
        user(facts, "取消这个建造计划", 8 * SECOND);
        check(fact(facts, BUILD_PLAN, 8 * SECOND) == null, "Explicit cancellation of the current plan works without repeating its name");
    }

    private static void facts() {
        var facts = new DesktopDialogueFacts();
        check(facts.candidates(0, PLACE, false).isEmpty(), "Without user evidence there are no memories, accomplishments or stories");
        user(facts, "我想建一个图书馆？", 0);
        user(facts, "上次我们一起去过那里吗？", 0);
        user(facts, "我刚完成了任务吗？", 0);
        check(facts.candidates(0, PLACE, false).isEmpty(), "Questions cannot establish plans, shared memories or accomplishments");
        facts.user("我刚完成了任务", null, List.of(), Long.MIN_VALUE);
        check(facts.candidates(0, PLACE, false).isEmpty(), "Archived completion statements never become just-finished events");
        user(facts, "我想建一间图书馆", SECOND);
        var build = fact(facts, BUILD_PLAN, SECOND);
        check(build != null && fact(facts, NEXT_TRIP, SECOND) != null, "A stated library plan supports planning and a next-trip question");
        user(facts, "图书馆建好了", 2 * SECOND);
        check(!facts.relevant(build, PLACE, false, 2 * SECOND) && fact(facts, BUILD_PLAN, 2 * SECOND) == null, "Completed plans invalidate queued suggestions");
        user(facts, "我刚完成了屋顶", 3 * SECOND);
        var completed = fact(facts, COMPLETED_TASK, 3 * SECOND);
        check(completed != null && !facts.relevant(completed, PLACE, false, 11 * MINUTE), "Recent completion expires instead of resurfacing hours later");
        user(facts, "上次我们一起去了沙漠", 4 * SECOND);
        check(fact(facts, SHARED_MEMORY, 4 * SECOND).detail().contains("沙漠"), "Shared topic retains the actual user statement");
        user(facts, "我喜欢这个位置", 5 * SECOND);
        user(facts, "这里就叫边境哨站", 6 * SECOND);
        check(fact(facts, PLACE_LIKED, 6 * SECOND) != null && facts.placeName().equals("边境哨站"), "Explicit preference and naming bind to current geometry");
        var named = fact(facts, PLACE_NAMED, 6 * SECOND);
        facts.invalidatePlaces(new DesktopScene(List.of(), List.of(DISPLAY)));
        check(!facts.relevant(named, PLACE, false, 7 * SECOND) && facts.placeName().isEmpty(), "A vanished window retires visit-local place memories");
        var selector = new DesktopDialogueSelector();
        var memory = fact(facts, SHARED_MEMORY, 8 * SECOND);
        var selected = selector.select(memory, 8 * SECOND, new Random(1), false);
        selector.delivered(selected, 8 * SECOND);
        check(selector.select(memory, HOUR, new Random(1), false) == null, "The same memory is raised at most once per visit");
        selector.newVisit();
        check(selector.select(memory, HOUR, new Random(1), false) != null, "A new visit may resume a memory with a different line");
    }

    private static void stories() {
        var facts = new DesktopDialogueFacts();
        user(facts, "我喜欢小故事", 0);
        check(fact(facts, STORY, 0) != null, "Explicit preference opts into stories without application awareness");
        user(facts, "不要讲故事", SECOND);
        check(!facts.stories(true) && facts.candidates(SECOND, PLACE, true).stream().noneMatch(e -> e.kind() == STORY),
                "A spoken stop overrides a previously enabled story setting");
        facts.storySettingChanged();
        check(facts.stories(true) && !facts.stories(false), "A later manual setting choice takes effect");
        var active = new DesktopActiveTopic(new DesktopActiveTopic.Scope("conversation", "hero", 7));
        active.displayed("A fictional door", selection(STORY, 1), 0, 1);
        facts.user("然后呢", PLACE, active.snapshot(SECOND, 1), SECOND);
        check(fact(facts, TOPIC_REJOIN, SECOND) == null, "Story text never becomes a factual shared memory");
        active.clear();
        active.displayed("A thought about borders", selection(MUSING, 0), 2 * SECOND, 1);
        facts.user("继续这个话题", PLACE, active.snapshot(3 * SECOND, 1), 3 * SECOND);
        check(fact(facts, TOPIC_REJOIN, 3 * SECOND) != null, "Explicitly accepted non-app topics may be resumed");
    }

    private static void scripts() {
        var script = new DesktopDialogueScript();
        var facts = new DesktopDialogueFacts();
        check(script.prepare("然后呢", 0, PLACE) == null, "No displayed opener means no invented continuation");
        for (int variant = 0; variant < 3; variant++) {
            script.displayed(selection(STORY, variant), 0);
            var reply = script.prepare("然后呢？", SECOND, PLACE);
            String expected = List.of("builder", "door", "stone").get(variant);
            check(reply != null && reply.key().contains("story." + expected + ".next"), "Each story continues its actual opener");
            script.userTurn("然后呢？");
            check(script.valid(reply, SECOND, PLACE), "Submitting the matching real input preserves the prepared branch");
            script.accepted(reply, SECOND, PLACE, facts, "");
            check(!script.valid(reply, SECOND, PLACE), "A committed branch cannot advance twice");
            var who = script.prepare("你在说谁", 2 * SECOND, PLACE);
            check(who != null && who.key().endsWith("story.fiction"), "Story follow-up states fiction instead of inventing a real person");
            script.accepted(who, 2 * SECOND, PLACE, facts, "");
            check(script.prepare("然后呢", 3 * SECOND, PLACE) == null, "Ended story does not keep talking on its own");
        }
        script.displayed(selection(CUBE, 0), 0);
        var cube = script.prepare("你把游戏里的方块带出来了？", SECOND, PLACE);
        check(cube != null && cube.key().endsWith("cube.model"), "Cube continuation distinguishes visual shape from inventory item");
        script.accepted(cube, SECOND, PLACE, facts, "");
        check(script.prepare("那有什么用", 2 * SECOND, PLACE).key().endsWith("cube.purpose"), "Cube has a bounded second reply");
        script.displayed(selection(BUILD_PLAN, 0), 0);
        var where = script.prepare("哪里", SECOND, PLACE);
        check(where != null && where.key().endsWith("library.seat"), "Short where question resumes the library proposal");
        script.accepted(where, SECOND, PLACE, facts, "");
        check(script.prepare("给你坐", 2 * SECOND, PLACE).key().endsWith("library.share"), "Library invitation has a local reply");
        script.displayed(selection(NAME_PLACE, 0), 0);
        var name = script.prepare("那你起一个", SECOND, PLACE);
        check(name != null && facts.placeName().isEmpty(), "A naming proposal does not silently name a place");
        script.accepted(name, SECOND, PLACE, facts, "");
        var casual = script.prepare("名字太严肃了", 2 * SECOND, PLACE);
        script.accepted(casual, 2 * SECOND, PLACE, facts, "");
        var accepted = script.prepare("就叫边境哨站", 3 * SECOND, PLACE);
        check(accepted.nameKey().endsWith("name.outpost"), "The user can explicitly choose the earlier name after hearing an alternative");
        check(!script.valid(accepted, 3 * SECOND, null), "Moving away invalidates a pending naming confirmation");
        script.accepted(accepted, 3 * SECOND, PLACE, facts, "边境哨站");
        check(facts.placeName().equals("边境哨站"), "Only an accepted name is stored for this visit");
        script.displayed(selection(STORY, 0), 0);
        var pending = script.prepare("后来呢", SECOND, PLACE);
        script.userTurn("换个问题吧");
        check(!script.valid(pending, 2 * SECOND, PLACE), "A new unrelated user message revokes the prepared script");
        script.displayed(selection(STORY, 0), 0);
        check(script.prepare("后来呢", 20 * MINUTE, PLACE) == null, "Scripts expire with their active topic");
    }

    private static void returnCues() {
        var cues = new DesktopConversationCues();
        check(!cues.returning("我回来了", HOUR), "Idle time alone never implies departure");
        check(!cues.userTurn("我去倒杯水", 0) && cues.simpleReturn("我回来了！", SECOND), "Explicit departure plus active return supports a local greeting");
        check(cues.userTurn("图书馆该放哪里？", 2 * SECOND), "A real question also confirms return without being replaced by a greeting");
        check(!cues.userTurn("继续", 3 * SECOND), "A departure is consumed only once");
        cues.userTurn("我离开一下", 4 * SECOND); cues.clear();
        check(!cues.returning("我回来了", 5 * SECOND), "Suspend or visit end removes return cues");
        cues.userTurn("I'll be right back", 0);
        check(!cues.returning("I'm back", 20 * MINUTE), "A long-expired departure is not presented as just happened");
        cues.userTurn("你刚说我去倒杯水是什么意思", 0);
        check(!cues.returning("我回来了", SECOND), "Discussing departure wording is not an actual departure");
    }

    private static void preferences() {
        var defaults = DesktopDialoguePreferences.DEFAULT;
        check(!defaults.speech() && !defaults.topics().contains(DesktopDialoguePreferences.Category.STORIES), "Proactive voice and unsolicited stories start off");
        var quietTopics = new DesktopDialoguePreferences(Set.of(), false);
        check(!quietTopics.allows(MUSING) && quietTopics.allows(PAT), "Disabling ordinary topics preserves direct gesture feedback");
        check(defaults.toggle(DesktopDialoguePreferences.Category.STORIES).topics().contains(DesktopDialoguePreferences.Category.STORIES)
                && !defaults.topics().contains(DesktopDialoguePreferences.Category.STORIES), "Preferences are immutable snapshots");
    }
    private static DesktopDialogueSelector.Selection selection(DesktopDialogueEvent.Kind kind, int variant) {
        var event = new DesktopDialogueEvent(kind, 0);
        if (kind == NAME_PLACE) event = event.withLocation(PLACE);
        return new DesktopDialogueSelector.Selection(event, "gui.herobrine_companion.desktop.dialogue.line." + kind.key() + "." + variant);
    }
    private static void user(DesktopDialogueFacts facts, String text, long now) { facts.user(text, PLACE, List.of(), now); }
    private static DesktopDialogueEvent fact(DesktopDialogueFacts facts, DesktopDialogueEvent.Kind kind, long now) {
        return facts.candidates(now, PLACE, false).stream().filter(e -> e.kind() == kind).findFirst().orElse(null);
    }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
