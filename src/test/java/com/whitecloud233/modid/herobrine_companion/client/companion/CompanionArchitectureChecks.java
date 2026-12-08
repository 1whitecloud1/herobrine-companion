package com.whitecloud233.modid.herobrine_companion.client.companion;

import com.google.gson.JsonParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

public final class CompanionArchitectureChecks {
    public static void main(String[] args) throws Exception {
        Path root = Path.of(args[0]);
        Path java = root.resolve("src/main/java/com/whitecloud233/modid/herobrine_companion");
        for (String name : List.of("PlaySessionClock", "CompanionSchedule", "PlayHistoryStore")) {
            String source = Files.readString(java.resolve("client/companion/time/" + name + ".java"));
            check(!source.contains("net.minecraft") && !source.contains("com.sun.jna") && !source.contains("HttpClient"), "Time core must be platform independent");
        }
        for (String name : List.of("AccessPaths", "ExternalAccessPolicy", "AuthorizedDocumentReader", "CompanionJournalWriter", "DocumentTextExtractor")) {
            String source = Files.readString(java.resolve("client/companion/access/" + name + ".java"));
            check(!source.contains("net.minecraft") && !source.contains("client.service.AI") && !source.contains("HttpClient"), "Access policy must not depend on UI/AI");
        }
        try (var paths = Files.walk(java.resolve("client/companion"))) {
            for (Path path : paths.filter(p -> p.toString().endsWith(".java")).toList()) {
                String source = Files.readString(path);
                check(!source.contains("ProcessBuilder") && !source.contains("Runtime.getRuntime") && !source.contains("java.awt.Robot"), "No process spawning or global input automation");
            }
        }
        String notice = Files.readString(java.resolve("client/companion/CompanionNoticeService.java"));
        check(!notice.contains("AuthorizedDocumentReader") && !notice.contains("DesktopRegionCapture"), "Scheduled notices never read private content");
        String ai = Files.readString(java.resolve("client/service/AIService.java"));
        check(ai.contains("privateInput()) AIDebugLog") && ai.contains("new ResolvedTask(route.primary(), null)"), "Private observations disable response logs and provider fallback");
        check(Files.readString(java.resolve("client/service/ConversationChatPipeline.java")).contains("if (!surface.persistent())"), "Private preview and notices must not persist as player chat");
        String offer = Files.readString(java.resolve("entity/gift/HeroOfferService.java"));
        check(offer.contains("!hero.getOwnerUUID().equals(player.getUUID())") && offer.contains("hero.isChallengeActiveState()"), "Server gift authority checks are required");
        var en = JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/herobrine_companion/lang/en_us.json"))).getAsJsonObject();
        var zh = JsonParser.parseString(Files.readString(root.resolve("src/main/resources/assets/herobrine_companion/lang/zh_cn.json"))).getAsJsonObject();
        for (String key : en.keySet()) if (key.contains(".companion.")) check(zh.has(key), "Missing Chinese localization " + key);
        for (String key : zh.keySet()) if (key.contains(".companion.")) check(en.has(key), "Missing English localization " + key);
        System.out.println("CompanionArchitectureChecks: time, access, AI privacy, gifts and localization boundaries passed");
    }

    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); }
}
