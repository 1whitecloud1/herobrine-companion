package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class DesktopArchitectureChecks {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path java = root.resolve("src/main/java/com/whitecloud233/modid/herobrine_companion");
        int count = 0;
        try (var files = Files.walk(java.resolve("client/desktop"))) {
            for (Path file : files.filter(path -> path.toString().endsWith(".java")).toList()) {
                String source = Files.readString(file);
                for (String forbidden : List.of("ProcessBuilder", "Runtime.getRuntime", "ServerSocket", "glfwCreateWindow",
                        "glfwMakeContextCurrent", "glfwTerminate", "java.awt.", "javafx.", "System.exit")) {
                    require(!source.contains(forbidden), file + " contains forbidden desktop dependency " + forbidden);
                }
                if (file.getParent().getFileName().toString().equals("window")) {
                    for (String forbidden : List.of("net.minecraft.", "org.lwjgl.", "client.service.", "entity.HeroEntity"))
                        require(!source.contains(forbidden), file + " crosses window/platform boundary: " + forbidden);
                }
                if (file.getParent().getFileName().toString().equals("animation")) {
                    for (String forbidden : List.of("net.minecraft.", "com.sun.jna", "org.lwjgl.", "entity.visual.", "HeroLocomotion", "FLYING_POSE"))
                        require(!source.contains(forbidden), file + " must use independent desktop animation data: " + forbidden);
                }
                if (file.getParent().getFileName().toString().equals("render"))
                    require(!source.contains("com.sun.jna"), file + " crosses GPU/window boundary");
                count++;
            }
        }
        String sceneSource = Files.readString(java.resolve("client/desktop/window/DesktopSceneSource.java"));
        for (String forbidden : List.of("GetWindowText", "GetClassName", "BitBlt", "GetDC", "HttpClient", "Files."))
            require(!sceneSource.contains(forbidden), "Window geometry sampling must not read or persist window contents: " + forbidden);
        for (String name : List.of("DesktopMotion", "DesktopPlatforms", "DesktopRoaming", "DesktopSupport", "DesktopScene", "DesktopSceneActivity",
                "DesktopCursorNudge", "DesktopCrackWipe", "DesktopCrackHealing", "DesktopPointerGesture", "DesktopTaskbarClock", "DesktopOcclusionRecovery", "DesktopWindowEdges", "DesktopWindowTraversal", "DesktopPointerBoundary", "DesktopPointerTarget",
                "DesktopClickRecognizer", "DesktopHitZone", "DesktopClickInteractions", "DesktopDragMood", "DesktopPetOptions", "DesktopPropClick", "DesktopPropLayout", "DesktopKnockEcho", "DesktopPokeCadence",
                "DesktopDisplayOccupancy", "DesktopFocusPolicy", "DesktopWorldAlertPolicy")) {
            String source = Files.readString(java.resolve("client/desktop/" + name + ".java"));
            require(!source.contains("net.minecraft.") && !source.contains("com.sun.jna"), name + " must remain independent of game/native APIs");
        }
        String avatar = Files.readString(java.resolve("client/desktop/render/DesktopAvatar.java"));
        require(avatar.contains("saveWithoutId") && avatar.contains("preview.load("), "Desktop appearance must preserve serialized cosmetic capabilities");
        for (String forbidden : List.of("addFreshEntity", "addEntity(", ".tick()", "sendToServer"))
            require(!avatar.contains(forbidden), "Appearance previews must never join, tick or control the world: " + forbidden);
        String desktopRenderer = Files.readString(java.resolve("client/desktop/render/DesktopHeroRenderer.java"));
        require(desktopRenderer.contains("getRenderer(avatar.entity())") && desktopRenderer.contains("renderer.render(avatar.entity()"),
                "Desktop rendering must reuse the registered Hero renderer and its cosmetic layers");
        require(!desktopRenderer.contains("new HumanoidArmorLayer") && !desktopRenderer.contains("attachRenderLayer"),
                "Desktop rendering must not duplicate cosmetic layer registration");
        String modelPose = Files.readString(java.resolve("client/desktop/render/DesktopModelPose.java"));
        require(!modelPose.contains("HeroLocomotion") && modelPose.contains("sampler.sample(pose, channels)"),
                "Desktop model adapter must use the independent desktop animation sampler");
        String director = Files.readString(java.resolve("client/desktop/animation/DesktopActionDirector.java"));
        require(!director.contains("ModelPart") && !director.contains("RenderSystem"), "Action scheduling must not mutate render state");
        for (String name : List.of("DesktopPetWindow", "DesktopPetController", "DesktopPetCommands", "window/Win32DesktopWindow")) {
            String source = Files.readString(java.resolve("client/desktop/" + name + ".java"));
            for (String forbidden : List.of("perform(", "sitOnWindow(", "standOnWindow(", "DesktopActionMenu", "requestedAction"))
                require(!source.contains(forbidden), "Player-facing desktop entry points cannot command an action: " + forbidden);
        }
        String commands = Files.readString(java.resolve("client/desktop/DesktopPetCommands.java"));
        require(!commands.contains("literal(\"action\")") && !commands.contains("literal(\"stand\")"), "Action and perch commands must not be registered");
        String controls = Files.readString(java.resolve("client/gui/DesktopPetScreen.java"));
        require(!controls.contains("stand_on_window") && !controls.contains("actionLabels"), "Settings must not command a pose or gesture");
        String modelContext = Files.readString(java.resolve("client/desktop/render/DesktopAvatarRenderContext.java"));
        require(modelContext.contains("part.restore()") && modelContext.contains("current = previous"),
                "Desktop rendering must restore shared model state and its scoped context");
        for (String name : List.of("DesktopPresenceContext", "DesktopAwarenessPolicy", "DesktopAwarenessSource", "DesktopAppResolver", "DesktopAwarenessTracker",
                "DesktopContextSelector", "DesktopContextFormatter", "DesktopAwarenessSnapshot", "DesktopCompanionshipSchedule")) {
            String source = Files.readString(java.resolve("client/desktop/awareness/" + name + ".java"));
            for (String forbidden : List.of("net.minecraft.", "com.sun.jna", "HttpClient", "Files.", "client.service."))
                require(!source.contains(forbidden), name + " must remain a pure awareness component: " + forbidden);
        }
        String awarenessSource = Files.readString(java.resolve("client/desktop/window/Win32DesktopAwarenessSource.java"));
        for (String forbidden : List.of("GetWindowText", "QueryFullProcessImageName", "commandLine", "ProcessBuilder", "ReadProcessMemory", "Files.", "HttpClient"))
            require(!awarenessSource.contains(forbidden), "App awareness must collect metadata only: " + forbidden);
        String formatter = Files.readString(java.resolve("client/desktop/awareness/DesktopContextFormatter.java"));
        require(formatter.contains("selection.maxBytes()") && formatter.contains("StandardCharsets.UTF_8"), "Desktop context has a real serialized byte budget");
        String pipeline = Files.readString(java.resolve("client/service/ConversationChatPipeline.java"));
        require(pipeline.indexOf("captureAwareness") > pipeline.indexOf("TURNS.submit"), "Capture observations only when a queued turn starts");
        require(pipeline.contains("!surface.privateInput()"), "Private previews cannot inherit running applications");
        String request = Files.readString(java.resolve("client/service/AIRequestHttpClient.java"));
        require(request.contains("context.dispatch(() ->") && request.contains("return delegate.sendAsync"), "Every chat network dispatch rechecks observation authorization");
        String prompt = Files.readString(java.resolve("client/service/AIPromptAssembler.java"));
        require(!prompt.contains("desktop projection") && !prompt.contains("clipboard or other applications"), "Old desktop capability denials must not contradict real observations");
        require(prompt.contains("!crossSessionMode && !desktopBody"), "Desktop presence takes precedence over Minecraft surroundings");
        String coordinator = Files.readString(java.resolve("client/service/ChatTurnCoordinator.java"));
        require(!coordinator.contains("net.minecraft.") && !coordinator.contains("com.sun.jna"), "Coordinator must be framework independent");
        String policy = Files.readString(java.resolve("client/service/AIChatAttempt.java"));
        require(policy.contains("context.surface().readOnly()") && policy.contains("tools = ToolPolicy.NONE"), "Read-only chat policy gate missing");
        String mixins = Files.readString(root.resolve("src/main/resources/herobrine_companion.mixins.json"));
        var config = JsonParser.parseString(mixins).getAsJsonObject();
        require(config.getAsJsonArray("client").toString().contains("client.DesktopPetLifecycleMixin"), "Lifecycle mixin must be client only");
        require(!config.getAsJsonArray("mixins").toString().contains("Desktop"), "No desktop class on common mixin list");
        Path lang = root.resolve("src/main/resources/assets/herobrine_companion/lang");
        var english = JsonParser.parseString(Files.readString(lang.resolve("en_us.json"))).getAsJsonObject();
        var chinese = JsonParser.parseString(Files.readString(lang.resolve("zh_cn.json"))).getAsJsonObject();
        for (String key : english.keySet()) if (key.contains(".desktop.")) require(chinese.has(key), "Missing Chinese key " + key);
        for (String key : chinese.keySet()) if (key.contains(".desktop.")) require(english.has(key), "Missing English key " + key);
        System.out.println("DesktopArchitectureChecks: " + count + " desktop source files passed isolation, packaging and localization checks");
    }

    private static void require(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
