package com.whitecloud233.modid.herobrine_companion.echo;

import com.google.gson.JsonParser;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoActionClock;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoArcherClips;
import com.whitecloud233.modid.herobrine_companion.combat.echo.EchoBowRules;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.TypeInsnNode;

/** Behavioral regression for timing, all eight clips, sphere geometry, assets and server class boundaries. */
public final class EchoBowChecks {
    private static int checks;
    public static void main(String[] args) throws Exception {
        EchoActionClock<String> clock = new EchoActionClock<>();
        double now = 0;
        for (int clip = 1; clip <= 16; clip++) {
            String shot = "shot-" + clip;
            check(clock.request(shot, now), "click accepted");
            check(clock.clip() == (clip - 1) % 8 + 1, "cycles through every authored attack");
            var timing = EchoArcherClips.get(clock.clip());
            check(clock.take(now + timing.fire() * 20 - .001) == null, "cannot fire before the baked release");
            check(shot.equals(clock.take(now + timing.fire() * 20 + .001)), "release carries its original snapshot");
            check(clock.take(now + 100) == null, "only one arrow per action");
            now += (timing.end() - timing.start()) * 20 + 1;
            check(clock.finished(now), "authored recovery finishes"); clock.cancel();
        }
        clock = new EchoActionClock<>();
        check(clock.request("first", 0), "first buffered chain");
        check(!clock.request("spam", 1), "server input debounce");
        check(clock.request("second", 3), "one follow-up is buffered");
        check(!clock.request("third", 6), "cannot queue unlimited arrows");
        check("first".equals(clock.take(5)), "first snapshot survives buffering");
        check(!clock.advance(5), "cannot chain before the authored window");
        check(clock.advance(14), "buffered click starts at the chain window");
        check("second".equals(clock.take(18)), "next action consumes exactly its queued snapshot");
        clock.cancel(); check(clock.take(100) == null, "switching items cancels queued shots");
        check(EchoBowRules.reaches(0, 0, .5, 5, 1), "sphere reaches an upper floor");
        check(EchoBowRules.reaches(0, 0, .5, -5, 1), "sphere reaches below the landing");
        check(!EchoBowRules.reaches(5, 5, .5, 0, 2), "sphere excludes diagonal points outside radius");
        check(EchoBowRules.reaches(3, 3, .5, 0, 2), "sphere includes a diagonal body inside radius");
        check(EchoBowRules.reaches(0, 0, 8, 0, 3), "distance is measured to full standing height");
        check(!EchoBowRules.reaches(0, 0, 8, 0, 1), "a short body cannot reach the same sphere");
        close(EchoBowRules.burstDamage(6, false), 3, "body hit burst");
        close(EchoBowRules.burstDamage(6, true), 1.5, "terrain burst penalty");
        close(EchoBowRules.damage(6, 3, 3), 5.4, "enchanted third echo stacks before falloff");
        Path assets = Path.of(args[0], "src/main/resources/assets/herobrine_companion/echo_bow");
        var manifest = JsonParser.parseString(Files.readString(assets.resolve("import_manifest.json"))).getAsJsonObject();
        for (var entry : manifest.entrySet()) {
            Path file = assets.getParent().resolve(entry.getKey());
            String hash = java.util.HexFormat.of().formatHex(java.security.MessageDigest.getInstance("SHA-256").digest(Files.readAllBytes(file)));
            check(hash.equals(entry.getValue().getAsString()), "active imported asset matches source " + file.getFileName());
        }
        for (String packageName : List.of("combat/echo", "api/echo", "entity/projectile")) {
            Path javaRoot = Path.of(args[0], "src/main/java/com/whitecloud233/modid/herobrine_companion", packageName);
            try (var files = Files.list(javaRoot)) {
                for (Path file : files.filter(p -> p.getFileName().toString().startsWith("Echo") && p.toString().endsWith(".java")).toList()) {
                    String name = "com/whitecloud233/modid/herobrine_companion/" + packageName + "/" + file.getFileName().toString().replace(".java", ".class");
                    try (var input = EchoBowChecks.class.getClassLoader().getResourceAsStream(name)) {
                        ClassNode type = new ClassNode(); new ClassReader(input).accept(type, 0);
                        for (var method : type.methods) for (var instruction : method.instructions) {
                            String owner = instruction instanceof MethodInsnNode m ? m.owner : instruction instanceof FieldInsnNode f ? f.owner : instruction instanceof TypeInsnNode t ? t.desc : "";
                            check(!owner.startsWith("net/minecraft/client/") && !owner.contains("herobrine_companion/client/"), "server gameplay has no client dependency");
                        }
                    }
                }
            }
        }
        System.out.println("EchoBowChecks: " + checks + " checks passed");
    }
    private static void close(double a, double b, String message) { check(Math.abs(a - b) < 1e-6, message); }
    private static void check(boolean condition, String message) { if (!condition) throw new AssertionError(message); checks++; }
}
