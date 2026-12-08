package com.whitecloud233.desktoptest;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.sun.net.httpserver.HttpServer;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetController;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetOptions;
import com.whitecloud233.herobrine_companion.client.desktop.DesktopPetSettings;
import com.whitecloud233.herobrine_companion.client.service.AIService;
import com.whitecloud233.herobrine_companion.client.service.ConversationStore;
import com.whitecloud233.herobrine_companion.client.service.LLMConfig;
import com.whitecloud233.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.herobrine_companion.desktop.DesktopDepartureService;
import com.whitecloud233.herobrine_companion.desktop.DesktopPresence;
import com.whitecloud233.herobrine_companion.init.ModEntities;
import com.whitecloud233.herobrine_companion.init.ModItems;
import com.whitecloud233.herobrine_companion.item.SourceFlowItem;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import org.lwjgl.glfw.GLFW;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

final class DesktopWorldSmoke {
    private static final AtomicReference<Throwable> FAILURE = new AtomicReference<>();
    private static final AtomicInteger HERO = new AtomicInteger(-1);
    private static final AtomicInteger REQUESTS = new AtomicInteger();
    private static HttpServer server;
    private static int stage;
    private static long deadline;
    private static long frameStart;
    private static CompletableFuture<String> first;
    private static CompletableFuture<String> second;
    private static UUID requestId;
    private static UUID originalHero;
    private static final java.util.concurrent.atomic.AtomicBoolean RETURN_CHECKED = new java.util.concurrent.atomic.AtomicBoolean();
    private static boolean exitShot, returnShot;
    private static boolean projectionChecked;
    private static boolean appearanceChecked;
    private static boolean animationsChecked;
    private static boolean accessoriesChecked;
    private static boolean wardrobeChecked;
    private static boolean dialogueStarted;
    private static boolean offscreenDeparture;
    private static CompletableFuture<Void> sourceFlowCheck;
    private static int resizeChecks;
    private static final int[] RESIZE_STEPS = {512, 192, 384};
    private static final java.util.concurrent.atomic.AtomicBoolean PREVIEW_PERMISSION = new java.util.concurrent.atomic.AtomicBoolean(true);

    private DesktopWorldSmoke() { }

    static void start(Minecraft mc) {
        GameRules rules = new GameRules();
        rules.getRule(GameRules.RULE_DOMOBSPAWNING).set(false, null);
        mc.createWorldOpenFlows().createFreshLevel("desktop_smoke_" + System.currentTimeMillis(),
                new LevelSettings("Desktop pet smoke", GameType.CREATIVE, false, Difficulty.PEACEFUL,
                        true, rules, WorldDataConfiguration.DEFAULT),
                new WorldOptions(0, false, false), access -> access.registryOrThrow(Registries.WORLD_PRESET)
                        .getOrThrow(WorldPresets.FLAT).createWorldDimensions(), mc.screen);
        deadline = System.nanoTime() + 120_000_000_000L;
    }

    static boolean tick(Minecraft mc) throws Exception {
        if (FAILURE.get() != null) throw new AssertionError("Desktop world smoke failed", FAILURE.get());
        if (System.nanoTime() > deadline) throw new AssertionError("Desktop world stage timed out: " + stage);
        if (mc.level == null || mc.player == null || mc.getOverlay() != null) return false;
        boolean travelRules = Boolean.getBoolean("desktop.pet.smoke.travelRules");
        DesktopPetController pet = DesktopPetController.get();
        if (stage == 0) {
            stage++;
            UUID owner = mc.player.getUUID();
            mc.getSingleplayerServer().execute(() -> {
                try {
                    var player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                    HeroEntity hero = ModEntities.HERO.get().create(player.serverLevel());
                    hero.setOwnerUUID(owner);
                    hero.setNoAi(true);
                    hero.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND_SWORD));
                    net.minecraft.nbt.CompoundTag itemData = new net.minecraft.nbt.CompoundTag(); itemData.putString("CrossingItem", "original");
                    hero.getMainHandItem().set(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.of(itemData));
                    hero.setPos(player.getX(), player.getY(), player.getZ() + 3);
                    player.serverLevel().setBlockAndUpdate(hero.blockPosition().below(), net.minecraft.world.level.block.Blocks.STONE.defaultBlockState());
                    hero.setOnGround(true);
                    player.serverLevel().addFreshEntity(hero);
                    HERO.set(hero.getId());
                } catch (Throwable error) { FAILURE.set(error); }
            });
            return false;
        }
        if (stage == 1) {
            mc.player.setYRot(offscreenDeparture ? 180 : 0); mc.player.setXRot(0);
            if (!(mc.level.getEntity(HERO.get()) instanceof HeroEntity hero) || !mc.player.getUUID().equals(hero.getOwnerUUID())) return false;
            if (!offscreenDeparture && com.whitecloud233.herobrine_companion.client.desktop.render.HeroScreenAnchors.find(hero.getUUID()) == null) return false;
            if (Boolean.getBoolean("desktop.pet.smoke.dialogue") || travelRules) {
                projectionChecked = appearanceChecked = animationsChecked = accessoriesChecked = wardrobeChecked = true;
            }
            if (!projectionChecked) {
                DesktopProjectionSmoke.verify(mc, hero);
                projectionChecked = true;
                return false;
            }
            if (!appearanceChecked) {
                DesktopAppearanceSmoke.verify(mc, hero);
                appearanceChecked = true;
                return false;
            }
            if (!animationsChecked) {
                DesktopAnimationSmoke.verify(hero);
                animationsChecked = true;
                return false;
            }
            if (!accessoriesChecked && net.neoforged.fml.ModList.get().isLoaded("simplehats")) {
                DesktopAccessoriesSmoke.verify(hero);
                accessoriesChecked = true;
                return false;
            }
            if (!wardrobeChecked && net.neoforged.fml.ModList.get().isLoaded("armourers_workshop")) {
                wardrobeChecked = DesktopWardrobeSmoke.tick(hero);
                return false;
            }
            if (travelRules && !offscreenDeparture) {
                offscreenDeparture = true;
                mc.player.setYRot(180);
                com.whitecloud233.herobrine_companion.client.desktop.render.HeroScreenAnchors.clear();
                return false;
            }
            if (travelRules) require(com.whitecloud233.herobrine_companion.client.desktop.render.HeroScreenAnchors.find(hero.getUUID()) == null,
                    "Herobrine is outside the player's view when departure is requested");
            originalHero = hero.getUUID();
            DesktopPetSettings.save(new DesktopPetOptions(256, 15, false, true));
            com.whitecloud233.herobrine_companion.client.desktop.DesktopAwarenessSettings.save(
                    com.whitecloud233.herobrine_companion.client.desktop.awareness.DesktopAwarenessPolicy.Options.DEFAULT.withEnabled(true));
            pet.start(HERO.get());
            require(pet.active(), "Desktop pet controller did not start: " + pet.statusKey());
            if (travelRules) require(pet.screenAnchor() == null, "Offscreen departure uses the fallback crossing animation");
            stage++;
            return false;
        }
        if (stage == 2) {
            require(pet.active(), "Desktop departure stopped unexpectedly: " + pet.statusKey());
            if (!exitShot && pet.crossingPhase() > .5F && pet.crossingPhase() < .7F) { screenshot(mc, "crossing-exit.png"); exitShot = true; }
            if (!pet.away() || pet.renderedFrames() < 5) return false;
            if (travelRules) {
                if (sourceFlowCheck == null) sourceFlowCheck = checkSourceFlowWhileAway(mc);
                if (!sourceFlowCheck.isDone()) return false;
                sourceFlowCheck.join();
            }
            if (resizeChecks < RESIZE_STEPS.length) {
                int size = RESIZE_STEPS[resizeChecks];
                if (DesktopPetSettings.get().size() != size) DesktopPetSettings.save(DesktopPetSettings.get().withSize(size));
                if (pet.displayedSize() == size) resizeChecks++;
                return false;
            }
            require(mc.level.getEntity(HERO.get()) == null || mc.level.getEntity(HERO.get()).isRemoved(), "Original game body remains after departure");
            frameStart = pet.renderedFrames();
            GLFW.glfwIconifyWindow(mc.getWindow().getWindow());
            stage++;
            return false;
        }
        if (stage == 3) {
            require(pet.active() && pet.away(), "Departure lost while minimized: " + pet.statusKey() + "; frames=" + pet.renderedFrames());
            if (pet.renderedFrames() - frameStart < 5) return false;
            if (travelRules) {
                GLFW.glfwRestoreWindow(mc.getWindow().getWindow());
                pet.requestReturn();
                stage = 8;
                return false;
            }
            if (Boolean.getBoolean("desktop.pet.smoke.dialogue")) {
                if (!dialogueStarted) { GLFW.glfwRestoreWindow(mc.getWindow().getWindow()); dialogueStarted = true; }
                if (DesktopDialogueIntegrationSmoke.tick(mc, pet)) { pet.requestReturn(); stage = 8; }
                return false;
            }
            GLFW.glfwRestoreWindow(mc.getWindow().getWindow());
            startModelFixture();
            LLMConfig.setLocalModel("http://127.0.0.1:" + server.getAddress().getPort() + "/v1/chat/completions", "desktop-test", "");
            requestId = UUID.randomUUID();
            first = AIService.chatDesktop("desktop fixture first", mc.player.getUUID(), requestId, true, null);
            second = AIService.chatDesktop("desktop fixture second", mc.player.getUUID(), UUID.randomUUID(), true, null);
            stage++;
            return false;
        }
        if (stage == 4) {
            if (!first.isDone() || !second.isDone()) return false;
            require(first.join().contains("first") && second.join().contains("second"), "AI service did not return fixture replies");
            require(REQUESTS.get() == 2, "Two queued turns should produce two model requests");
            var store = ConversationStore.getInstance();
            var messages = store.getActiveConversationMessages(mc.player.getUUID());
            require(messages.size() == 4 && messages.get(0).content().equals("desktop fixture first")
                    && messages.get(2).content().equals("desktop fixture second"), "Desktop conversation ordering failed");
            require(messages.stream().noneMatch(message -> message.content().contains("DESKTOP_OBSERVATION") || message.content().contains("policyVersion")),
                    "Raw desktop snapshots cannot enter conversation history");
            require(store.summaryInput(store.captureTarget(mc.player.getUUID())).messages().stream().allMatch(message -> message.content().isEmpty()),
                    "Desktop observations cannot feed automatic summaries");
            var duplicate = AIService.chatDesktop("desktop fixture first", mc.player.getUUID(), requestId, true, null);
            require(duplicate.isDone() && duplicate.join().equals(first.join()) && REQUESTS.get() == 2, "Duplicate request performed another call");
            first = AIService.chatDesktop("desktop fixture stale", mc.player.getUUID(), UUID.randomUUID(), true, null);
            store.createConversation(mc.player.getUUID());
            stage++;
            return false;
        }
        if (stage == 5) {
            if (!first.isDone()) return false;
            require(first.isCompletedExceptionally(), "A stale conversation request should not complete successfully");
            require(ConversationStore.getInstance().getActiveConversationMessages(mc.player.getUUID()).isEmpty(), "Stale reply leaked to new conversation");
            var time = com.whitecloud233.herobrine_companion.client.companion.PlaytimeTracker.get().snapshot();
            require(time.online() && time.sessionMillis() > 0, "World-connected time is tracked");
            String context = com.whitecloud233.herobrine_companion.client.companion.CompanionContext.describe("herobrine_companion");
            require(context.contains("Actual local wall clock") && context.contains("herobrine_companion"), "Real time and client mod list are available");
            first = AIService.inspectExternal("Inspect the approved preview", mc.player.getUUID(), true,
                    new com.whitecloud233.herobrine_companion.client.service.ExternalChatInput("PRIVATE_FIXTURE_SENTINEL", java.util.List.of(), PREVIEW_PERMISSION::get));
            stage++;
            return false;
        }
        if (stage == 6) {
            if (!first.isDone()) return false;
            require(first.join().equals("An approved private observation."), "Private preview uses the shared AI service");
            require(ConversationStore.getInstance().getActiveConversationMessages(mc.player.getUUID()).isEmpty(), "Private text and reply are not persisted");
            int before = REQUESTS.get();
            first = AIService.inspectExternal("Revoked preview", mc.player.getUUID(), true,
                    new com.whitecloud233.herobrine_companion.client.service.ExternalChatInput("REVOKED_FIXTURE", java.util.List.of(), PREVIEW_PERMISSION::get));
            PREVIEW_PERMISSION.set(false);
            stage++;
            return false;
        }
        if (stage == 7) {
            if (!first.isDone()) return false;
            require(first.isCompletedExceptionally(), "Permission revocation invalidates in-flight preview");
            require(ConversationStore.getInstance().getActiveConversationMessages(mc.player.getUUID()).isEmpty(), "Revoked preview never enters history");
            com.whitecloud233.herobrine_companion.client.companion.CompanionNoticeService.get().deliver("periodic");
            require(!com.whitecloud233.herobrine_companion.client.companion.CompanionNoticeService.get().lastLine().isBlank(), "Local companion notice was not produced");
            require(ConversationStore.getInstance().getActiveConversationMessages(mc.player.getUUID()).isEmpty(), "Automatic local notice is not a player chat turn");
            first = AIService.chatDesktop("desktop fixture revoke observation", mc.player.getUUID(), UUID.randomUUID(), true, null);
            stage = 71;
            return false;
        }
        if (stage == 71) {
            if (!first.isDone()) return false;
            require(first.isCompletedExceptionally(), "Pausing awareness invalidates a response before retry or delivery");
            require(pet.awarenessSnapshot().processes().groups().isEmpty(), "Pausing awareness clears app and process caches");
            require(pet.awarenessSnapshot().presence().phase() == com.whitecloud233.herobrine_companion.client.desktop.awareness.DesktopPresenceContext.Phase.AWAY,
                    "Pausing observation does not erase Herobrine's own presence");
            require(ConversationStore.getInstance().getActiveConversationMessages(mc.player.getUUID()).isEmpty(), "Revoked app observations do not commit chat");
            pet.requestReturn();
            stage = 8;
            return false;
        }
        if (stage == 8) {
            if (!returnShot && pet.active() && pet.crossingPhase() > .3F && pet.crossingPhase() < .6F) { screenshot(mc, "crossing-return.png"); returnShot = true; }
            if (pet.active()) return false;
            mc.getSingleplayerServer().execute(() -> {
                try {
                    var level = mc.getSingleplayerServer().overworld();
                    require(level.getEntity(originalHero) instanceof HeroEntity, "Original UUID not returned");
                    var returned = (HeroEntity) level.getEntity(originalHero);
                    require("original".equals(returned.getMainHandItem().getOrDefault(net.minecraft.core.component.DataComponents.CUSTOM_DATA, net.minecraft.world.item.component.CustomData.EMPTY).copyTag().getString("CrossingItem")), "Original inventory changed");
                    var waiting = mc.getSingleplayerServer().getLevel(com.whitecloud233.herobrine_companion.desktop.DesktopPresence.DIMENSION);
                    require(waiting.getEntity(originalHero) == null || waiting.getEntity(originalHero).isRemoved(), "Extra body remained parked");
                    if (travelRules) {
                        var player = mc.getSingleplayerServer().getPlayerList().getPlayer(mc.player.getUUID());
                        player.teleportTo(level, returned.getX() + 4, returned.getY(), returned.getZ(), 0, 0);
                        require(SourceFlowItem.performTeleportToHero(player) && player.serverLevel() == level
                                && player.position().distanceToSqr(returned.position()) < .0001,
                                "Source Flow teleports the real player normally once Herobrine has returned");
                        java.nio.file.Files.writeString(java.nio.file.Path.of(System.getProperty("desktop.pet.smoke.output"), "travel-rules.txt"),
                                "passed: offscreen departure and return, repeated Source Flow use blocked without moving the player or recalling the hero, normal teleport restored after return");
                    }
                    RETURN_CHECKED.set(true);
                } catch (Throwable error) { FAILURE.set(error); }
            });
            stage++;
            return false;
        }
        if (stage == 9) {
            if (!RETURN_CHECKED.get()) return false;
            if (server != null) server.stop(0);
            server = null;
            return true;
        }
        return false;
    }

    private static CompletableFuture<Void> checkSourceFlowWhileAway(Minecraft mc) {
        var result = new CompletableFuture<Void>();
        UUID owner = mc.player.getUUID();
        mc.getSingleplayerServer().execute(() -> {
            try {
                var player = mc.getSingleplayerServer().getPlayerList().getPlayer(owner);
                var level = player.serverLevel();
                var position = player.position();
                require(DesktopDepartureService.active(player.server, owner), "Server confirms the real player's desktop departure");
                var waiting = player.server.getLevel(DesktopPresence.DIMENSION);
                require(waiting.getEntity(originalHero) instanceof HeroEntity, "Original hero is parked outside the playable world");
                var previous = player.getMainHandItem();
                var stack = new net.minecraft.world.item.ItemStack(ModItems.SOURCE_FLOW.get());
                player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, stack);
                try {
                    for (int attempt = 0; attempt < 2; attempt++) require(stack.getItem().use(level, player,
                                    net.minecraft.world.InteractionHand.MAIN_HAND).getResult() == net.minecraft.world.InteractionResult.FAIL,
                            "Repeated item use is rejected while Herobrine is on the desktop");
                    require(!SourceFlowItem.performTeleportToHero(player), "Packet/AI teleport entry also rejects a parked hero");
                    require(player.serverLevel() == level && player.position().distanceToSqr(position) < .0001 && stack.getCount() == 1,
                            "The real player stays in place with the original Source Flow item");
                    require(DesktopDepartureService.active(player.server, owner) && waiting.getEntity(originalHero) instanceof HeroEntity,
                            "Source Flow does not recall the desktop hero");
                } finally { player.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, previous); }
                result.complete(null);
            } catch (Throwable error) { result.completeExceptionally(error); }
        });
        return result;
    }

    private static void startModelFixture() throws Exception {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.setExecutor(Executors.newCachedThreadPool(task -> {
            Thread thread = new Thread(task, "Desktop smoke model fixture"); thread.setDaemon(true); return thread;
        }));
        server.createContext("/v1/chat/completions", exchange -> {
            try {
                JsonObject body = JsonParser.parseString(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
                require(!body.has("tools") || body.getAsJsonArray("tools").isEmpty(), "Desktop model request exposed tools");
                JsonArray messages = body.getAsJsonArray("messages");
                String prompt = messages.get(0).getAsJsonObject().get("content").getAsString();
                boolean privatePreview = prompt.contains("AUTHORIZED PREVIEW");
                require(privatePreview || prompt.contains("DESKTOP CHAT"), "Read-only prompt surface missing");
                int observationStart = prompt.indexOf("[DESKTOP_OBSERVATION");
                require(observationStart >= 0, "Desktop presence snapshot missing from the model request");
                // Later prompt sections may follow the observation. Decode exactly one JSON value.
                var observationJson = new java.io.StringReader(prompt.substring(prompt.indexOf('{', observationStart)));
                JsonObject observation = JsonParser.parseReader(new com.google.gson.stream.JsonReader(observationJson)).getAsJsonObject();
                require(observation.getAsJsonObject("PRESENCE").get("phase").getAsString().equals("AWAY"), "Model must use confirmed body presence");
                require(!prompt.contains("[SURROUNDINGS QUERIES]: The [Omniscient Eye]"), "Desktop questions must not prefer game entities");
                require(!prompt.contains("desktop projection"), "Legacy projection identity must not be injected");
                if (privatePreview) require(observation.getAsJsonObject("processObservation").get("status").getAsString().equals("DISABLED")
                        && observation.getAsJsonObject("processObservation").getAsJsonArray("groups").isEmpty(), "Private preview cannot attach running applications");
                String last = messages.get(messages.size() - 1).getAsJsonObject().get("content").getAsString();
                if (!privatePreview) require(prompt.contains("Actual local wall clock") && prompt.contains("herobrine_companion"), "Time and local mod context missing");
                int number = REQUESTS.incrementAndGet();
                if (number == 2) require(body.toString().contains("A quiet first reply"), "Second queued turn did not see committed first reply");
                if (last.endsWith("stale")) Thread.sleep(200);
                if (privatePreview) Thread.sleep(200);
                if (last.endsWith("revoke observation")) {
                    var policy = com.whitecloud233.herobrine_companion.client.desktop.DesktopAwarenessSettings.policy();
                    policy.update(policy.snapshot().options().withEnabled(false));
                }
                String reply = privatePreview ? "An approved private observation." : last.endsWith("first") ? "A quiet first reply." : last.endsWith("second")
                        ? "This second answer remembers our conversation." : "An obsolete response.";
                JsonObject message = new JsonObject(); message.addProperty("role", "assistant"); message.addProperty("content", reply);
                JsonObject choice = new JsonObject(); choice.add("message", message); choice.addProperty("finish_reason", "stop");
                JsonArray choices = new JsonArray(); choices.add(choice);
                JsonObject response = new JsonObject(); response.add("choices", choices);
                byte[] bytes = response.toString().getBytes(StandardCharsets.UTF_8);
                exchange.getResponseHeaders().set("Content-Type", "application/json");
                exchange.sendResponseHeaders(200, bytes.length);
                exchange.getResponseBody().write(bytes);
            } catch (Throwable error) {
                FAILURE.set(error);
                exchange.sendResponseHeaders(500, -1);
            } finally { exchange.close(); }
        });
        server.start();
    }

    private static void screenshot(Minecraft mc, String name) throws Exception {
        java.nio.file.Path out = java.nio.file.Path.of(System.getProperty("desktop.pet.smoke.output"));
        java.nio.file.Files.createDirectories(out);
        try (var image = net.minecraft.client.Screenshot.takeScreenshot(mc.getMainRenderTarget())) { image.writeToFile(out.resolve(name)); }
    }

    static void close() {
        DesktopDialogueIntegrationSmoke.close();
        if (net.neoforged.fml.ModList.get().isLoaded("armourers_workshop")) DesktopWardrobeSmoke.close();
        if (server != null) server.stop(0);
        server = null;
        DesktopPetController.get().stop();
    }

    private static void require(boolean value, String message) { if (!value) throw new AssertionError(message); }
}
