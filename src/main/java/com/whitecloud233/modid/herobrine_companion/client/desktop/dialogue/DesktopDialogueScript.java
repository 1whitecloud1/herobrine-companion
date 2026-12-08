package com.whitecloud233.modid.herobrine_companion.client.desktop.dialogue;

import java.util.Locale;
import java.util.Set;

/** Branches advance only after a real user message and a successfully committed local reply. */
public final class DesktopDialogueScript {
    public record Reply(long revision, String key, int nextStep, String nameKey, DesktopDialogueLocation location) { }
    private DesktopDialogueEvent.Kind kind;
    private DesktopDialogueLocation location;
    private String variant = "";
    private int step;
    private long expires, revision;
    private String preparedInput;

    public synchronized void displayed(DesktopDialogueSelector.Selection selection, long now) {
        if (!selection.event().kind().scripted()) { clear(); return; }
        kind = selection.event().kind();
        location = selection.event().location();
        variant = selection.key();
        step = 0;
        expires = now + 20 * 60_000_000_000L;
        preparedInput = null;
        revision++;
    }

    public synchronized Reply prepare(String text, long now, DesktopDialogueLocation here) {
        if (kind == null || text == null || now >= expires) { clear(); return null; }
        String input = normalize(text);
        String key = null, name = "";
        int next = step + 1;
        switch (kind) {
            case NAME_PLACE -> {
                if (here == null || !here.equals(location)) { clear(); return null; }
                if (step == 0 && matches(input, "那你起一个", "你来起名", "你起一个", "you name it", "pick a name")) key = "name.propose";
                else if (step == 1 && matches(input, "名字太严肃了", "太严肃了", "too serious", "that is too serious")) key = "name.casual";
                else if (step > 0 && matches(input, "好就叫这个", "好，就叫这个", "就用这个名字", "就叫边境哨站", "就叫椅子旁边", "use that name", "let's use that name")) {
                    key = "name.confirm";
                    name = input.equals("就叫边境哨站") ? "name.outpost" : input.equals("就叫椅子旁边") ? "name.chair"
                            : step == 1 ? "name.outpost" : "name.chair";
                    next = -1;
                }
            }
            case CUBE -> {
                if (step == 0 && matches(input, "你把游戏里的方块带出来了", "这是游戏里的方块吗", "你把方块带出来了", "did you bring that block from the game")) key = "cube.model";
                else if (matches(input, "那有什么用", "有什么用", "what is it for", "what does it do")) { key = "cube.purpose"; next = -1; }
            }
            case STORY -> {
                String story = variant.endsWith(".2") ? "stone" : variant.endsWith(".1") ? "door" : "builder";
                if (step == 0 && matches(input, "后来呢", "然后呢", "继续", "接着说", "go on", "then what", "what happened next", "tell me more")) key = "story." + story + ".next";
                else if (step > 0 && matches(input, "你在说谁", "说的是谁", "who are you talking about", "who is that")) { key = "story.fiction"; next = -1; }
                else if (step > 0 && matches(input, "继续", "后来呢", "然后呢", "go on", "then what")) { key = "story.end"; next = -1; }
            }
            case BUILD_PLAN -> {
                if (step == 0 && matches(input, "哪里", "什么地方", "哪个地方", "where", "what place")) key = "library.seat";
                else if (step > 0 && matches(input, "给你坐", "给你坐的", "for you", "a seat for you")) { key = "library.share"; next = -1; }
            }
            default -> { }
        }
        if (key == null) { clear(); return null; }
        preparedInput = input;
        return new Reply(revision, "gui.herobrine_companion.desktop.dialogue.script." + key, next,
                name.isEmpty() ? "" : "gui.herobrine_companion.desktop.dialogue.script." + name, location);
    }

    public synchronized void userTurn(String text) {
        if (preparedInput == null || !preparedInput.equals(normalize(text))) clear();
    }
    public synchronized boolean valid(Reply reply, long now, DesktopDialogueLocation here) {
        return reply != null && kind != null && reply.revision() == revision && now < expires
                && (kind != DesktopDialogueEvent.Kind.NAME_PLACE || here != null && here.equals(location));
    }
    public synchronized void accepted(Reply reply, long now, DesktopDialogueLocation here, DesktopDialogueFacts facts, String confirmedName) {
        if (!valid(reply, now, here)) return;
        if (!reply.nameKey().isEmpty()) facts.confirmName(here, confirmedName);
        step = reply.nextStep();
        preparedInput = null;
        expires = now + 20 * 60_000_000_000L;
        revision++;
        if (step < 0) clear();
    }
    public synchronized void clear() { kind = null; location = null; preparedInput = null; revision++; }
    public static Set<String> resourceKeys() {
        return Set.of("name.propose", "name.casual", "name.confirm", "name.outpost", "name.chair", "cube.model", "cube.purpose",
                "story.builder.next", "story.door.next", "story.stone.next", "story.fiction", "story.end", "library.seat", "library.share");
    }
    private static String normalize(String text) { return text == null ? "" : text.strip().toLowerCase(Locale.ROOT).replaceAll("[。！？.!?]+$", ""); }
    private static boolean matches(String text, String... values) { return Set.of(values).contains(text); }
}
