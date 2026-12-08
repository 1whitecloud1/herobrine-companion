package com.whitecloud233.modid.herobrine_companion.client.gui.heroscreen;

import com.whitecloud233.modid.herobrine_companion.client.event.ClientHooks;
import com.whitecloud233.modid.herobrine_companion.client.gui.CompanionSettingsScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.ConversationManagerScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.DesktopPetScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroChatScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroPoseScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroRequestScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroRewardScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.HeroScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.TemplateLibraryScreen;
import com.whitecloud233.modid.herobrine_companion.client.gui.crosschat.CrossSessionHubScreen;
import com.whitecloud233.modid.herobrine_companion.client.network.ClientServerConfig;
import com.whitecloud233.modid.herobrine_companion.client.service.ConversationStore;
import com.whitecloud233.modid.herobrine_companion.config.ServerRule;
import com.whitecloud233.modid.herobrine_companion.entity.HeroEntity;
import com.whitecloud233.modid.herobrine_companion.entity.companion.CompanionModePolicy;
import com.whitecloud233.modid.herobrine_companion.entity.logic.data.PeacefulProtection;
import com.whitecloud233.modid.herobrine_companion.network.ClearAreaPacket;
import com.whitecloud233.modid.herobrine_companion.network.DesolateAreaPacket;
import com.whitecloud233.modid.herobrine_companion.network.FlattenAreaPacket;
import com.whitecloud233.modid.herobrine_companion.network.OfferGiftPacket;
import com.whitecloud233.modid.herobrine_companion.network.OpenTradePacket;
import com.whitecloud233.modid.herobrine_companion.network.OpenWardrobePacket;
import com.whitecloud233.modid.herobrine_companion.network.PacketHandler;
import com.whitecloud233.modid.herobrine_companion.network.PeacefulPacket;
import com.whitecloud233.modid.herobrine_companion.network.StartChallengePacket;
import com.whitecloud233.modid.herobrine_companion.network.ToggleBattleModePacket;
import com.whitecloud233.modid.herobrine_companion.network.ToggleCompanionPacket;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.function.BooleanSupplier;
import java.util.function.DoubleSupplier;
import java.util.function.Supplier;

/**
 * Pure data/behavior model for the 4 Constructivist channels in {@link HeroScreen}.
 * Preserves all original unlock gates, packet dispatches, 3-second confirmations,
 * localization keys, and battle-preview synchronization.
 */
public final class HeroChannelModel {
    private static final String DUMMY_BATTLE_SYNC_BUTTON = "HeroScreen.button.toggleBattlePreview";
    public static final long CONFIRM_TIMEOUT_MS = 3000L;

    public enum ChannelId {
        SIGNAL("01", "SIGNAL", "gui.herobrine_companion.channel.signal"),
        COVENANT("02", "COVENANT", "gui.herobrine_companion.channel.covenant"),
        ARCHITECT("03", "ARCHITECT", "gui.herobrine_companion.channel.architect"),
        PROTOCOL("04", "PROTOCOL", "gui.herobrine_companion.channel.protocol");

        public final String index;
        public final String codename;
        public final String titleKey;

        ChannelId(String index, String codename, String titleKey) {
            this.index = index;
            this.codename = codename;
            this.titleKey = titleKey;
        }
    }

    public static final class ActionSpec {
        private final Supplier<Component> label;
        private final BooleanSupplier unlocked;
        private final BooleanSupplier confirming;
        private final DoubleSupplier confirmProgress;
        private final Supplier<Component> tooltip;
        private final Runnable onPress;

        public ActionSpec(Supplier<Component> label,
                          BooleanSupplier unlocked,
                          BooleanSupplier confirming,
                          DoubleSupplier confirmProgress,
                          Supplier<Component> tooltip,
                          Runnable onPress) {
            this.label = label;
            this.unlocked = unlocked;
            this.confirming = confirming;
            this.confirmProgress = confirmProgress;
            this.tooltip = tooltip;
            this.onPress = onPress;
        }

        public static ActionSpec simple(Supplier<Component> label, @Nullable Supplier<Component> tooltip, Runnable onPress) {
            return new ActionSpec(label, () -> true, () -> false, () -> 0.0, tooltip == null ? () -> null : tooltip, onPress);
        }

        public Component label() {
            return label.get();
        }

        public boolean isUnlocked() {
            return unlocked.getAsBoolean();
        }

        public boolean isConfirming() {
            return confirming.getAsBoolean();
        }

        public double confirmRemainingRatio() {
            return confirmProgress.getAsDouble();
        }

        @Nullable
        public Component tooltip() {
            return tooltip.get();
        }

        public void trigger() {
            if (isUnlocked()) {
                onPress.run();
            }
        }
    }

    public record ChannelSpec(ChannelId id, Supplier<String> statusSummary, List<ActionSpec> actions) {
    }

    public interface Host {
        Minecraft minecraft();
        HeroScreen screen();
        int entityId();
        @Nullable HeroEntity dummyHero();
        void closeScreen();
        boolean isConfirmingVoid();
        void setConfirmingVoid(boolean value, long timeMs);
        long confirmVoidTime();
        boolean isConfirmingDesolate();
        void setConfirmingDesolate(boolean value, long timeMs);
        long confirmDesolateTime();
        boolean isConfirmingFlatten();
        void setConfirmingFlatten(boolean value, long timeMs);
        long confirmFlattenTime();
        int challengeMode();
        void cycleChallengeMode();
    }

    public static List<ChannelSpec> buildChannels(Host host) {
        List<ChannelSpec> channels = new ArrayList<>(4);
        channels.add(buildSignalChannel(host));
        channels.add(buildCovenantChannel(host));
        channels.add(buildArchitectChannel(host));
        channels.add(buildProtocolChannel(host));
        return channels;
    }

    /**
     * Flattened full action list matching the original HeroScreen vertical order.
     */
    public static List<ActionSpec> buildAllActions(Host host) {
        List<ActionSpec> all = new ArrayList<>(24);
        List<ActionSpec> sig = buildSignalChannel(host).actions();
        List<ActionSpec> cov = buildCovenantChannel(host).actions();
        List<ActionSpec> pro = buildProtocolChannel(host).actions();
        List<ActionSpec> arc = buildArchitectChannel(host).actions();
        // Original order: Chat/Signal actions -> Covenant/World actions -> Companion & Battle -> Terrain ops -> Pose & Challenge
        all.addAll(sig);
        all.addAll(cov);
        if (pro.size() >= 2) {
            all.add(pro.get(0));
            all.add(pro.get(1));
        }
        all.addAll(arc);
        for (int i = 2; i < pro.size(); i++) {
            all.add(pro.get(i));
        }
        return all;
    }

    private static ChannelSpec buildSignalChannel(Host host) {
        List<ActionSpec> actions = new ArrayList<>();

        actions.add(ActionSpec.simple(
                () -> Component.translatable(ClientHooks.isApiEnabled()
                        ? "gui.herobrine_companion.chat_cloud"
                        : "gui.herobrine_companion.chat_local"),
                null,
                () -> {
                    Minecraft mc = host.minecraft();
                    String activeConversationTitle = null;
                    if (mc.player != null) {
                        ConversationStore.getInstance().ensureActiveConversation(mc.player.getUUID());
                        activeConversationTitle = ConversationStore.getInstance().getActiveConversationTitle(mc.player.getUUID());
                    }
                    host.closeScreen();
                    ClientHooks.enableChat();
                    mc.setScreen(new HeroChatScreen(""));
                    String msgKey = ClientHooks.isApiEnabled()
                            ? "message.herobrine_companion.system_cloud_connected"
                            : "message.herobrine_companion.system_local_mode";
                    mc.gui.getChat().addMessage(Component.translatable(msgKey));
                    if (ClientHooks.isApiEnabled() && activeConversationTitle != null) {
                        mc.gui.getChat().addMessage(Component.translatable("message.herobrine_companion.chat_active_conversation", activeConversationTitle));
                    }
                }
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.companion.title"),
                () -> Component.translatable("gui.herobrine_companion.companion.tooltip"),
                () -> host.minecraft().setScreen(new CompanionSettingsScreen(host.screen()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.chat_conversations"),
                () -> Component.translatable("gui.herobrine_companion.chat_conversations_tooltip"),
                () -> host.minecraft().setScreen(new ConversationManagerScreen(host.entityId()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.templates.title"),
                () -> Component.translatable("gui.herobrine_companion.templates.tooltip"),
                () -> host.minecraft().setScreen(new TemplateLibraryScreen(host.screen()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.cross_chat.manage"),
                () -> Component.translatable("gui.herobrine_companion.cross_chat.manage_tooltip"),
                () -> host.minecraft().setScreen(new CrossSessionHubScreen(host.entityId()))
        ));

        return new ChannelSpec(
                ChannelId.SIGNAL,
                () -> (ClientHooks.isApiEnabled() ? "CLOUD" : "LOCAL") + " // " + actions.size() + " NODES",
                actions
        );
    }

    private static ChannelSpec buildCovenantChannel(Host host) {
        List<ActionSpec> actions = new ArrayList<>();

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.desktop.title"),
                () -> Component.translatable("gui.herobrine_companion.desktop.tooltip"),
                () -> host.minecraft().setScreen(new DesktopPetScreen(host.screen(), host.entityId()))
        ));

        actions.add(new ActionSpec(
                () -> {
                    boolean visited = hasVisitedEndRing(host.minecraft());
                    boolean isProtected = PeacefulProtection.isEnabled(host.minecraft().player);
                    if (!visited) {
                        return Component.translatable(isProtected
                                ? "gui.herobrine_companion.disable_protection_locked"
                                : "gui.herobrine_companion.enable_protection_locked")
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    return Component.translatable(isProtected
                            ? "gui.herobrine_companion.disable_protection"
                            : "gui.herobrine_companion.enable_protection");
                },
                () -> hasVisitedEndRing(host.minecraft()),
                () -> false,
                () -> 0.0,
                () -> Component.translatable(hasVisitedEndRing(host.minecraft())
                        ? "gui.herobrine_companion.protection_tooltip"
                        : "gui.herobrine_companion.protection_locked_tooltip"),
                () -> {
                    boolean isProtected = PeacefulProtection.isEnabled(host.minecraft().player);
                    PacketHandler.sendToServer(new PeacefulPacket(!isProtected));
                    host.closeScreen();
                }
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.trade"),
                () -> Component.translatable("gui.herobrine_companion.trade_tooltip"),
                () -> PacketHandler.sendToServer(new OpenTradePacket(host.entityId()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.offer"),
                () -> Component.translatable("gui.herobrine_companion.offer_tooltip"),
                () -> {
                    PacketHandler.sendToServer(new OfferGiftPacket(host.entityId(), "offer_carried_item_to_hero"));
                    host.closeScreen();
                }
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.wardrobe"),
                () -> Component.translatable("gui.herobrine_companion.wardrobe_tooltip"),
                () -> PacketHandler.sendToServer(new OpenWardrobePacket(host.entityId()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.requests"),
                () -> Component.translatable("gui.herobrine_companion.requests_tooltip"),
                () -> host.minecraft().setScreen(new HeroRequestScreen(host.entityId()))
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.rewards"),
                () -> Component.translatable("gui.herobrine_companion.rewards_tooltip"),
                () -> host.minecraft().setScreen(new HeroRewardScreen(host.entityId()))
        ));

        return new ChannelSpec(
                ChannelId.COVENANT,
                () -> {
                    boolean isProtected = PeacefulProtection.isEnabled(host.minecraft().player);
                    return (isProtected ? "SHIELD ON" : "SHIELD OFF") + " // " + actions.size() + " NODES";
                },
                actions
        );
    }

    private static ChannelSpec buildArchitectChannel(Host host) {
        List<ActionSpec> actions = new ArrayList<>();

        actions.add(new ActionSpec(
                () -> {
                    if (!hasVisitedEndRing(host.minecraft())) {
                        return Component.translatable("gui.herobrine_companion.create_void_domain_locked")
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    return host.isConfirmingVoid()
                            ? Component.translatable("gui.herobrine_companion.confirm_void").withStyle(ChatFormatting.WHITE)
                            : Component.translatable("gui.herobrine_companion.create_void_domain");
                },
                () -> hasVisitedEndRing(host.minecraft()),
                host::isConfirmingVoid,
                () -> confirmRemaining(host.isConfirmingVoid(), host.confirmVoidTime()),
                () -> Component.translatable(hasVisitedEndRing(host.minecraft())
                        ? "gui.herobrine_companion.void_warning"
                        : "gui.herobrine_companion.void_locked_tooltip"),
                () -> {
                    if (host.isConfirmingVoid()) {
                        PacketHandler.sendToServer(new ClearAreaPacket());
                        host.closeScreen();
                    } else {
                        host.setConfirmingVoid(true, System.currentTimeMillis());
                    }
                }
        ));

        actions.add(new ActionSpec(
                () -> {
                    int trust = currentTrust(host.minecraft(), host.entityId());
                    if (trust < 70) {
                        return Component.translatable("gui.herobrine_companion.desolate_area_locked", 70, trust)
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    return host.isConfirmingDesolate()
                            ? Component.translatable("gui.herobrine_companion.confirm_desolate").withStyle(ChatFormatting.WHITE)
                            : Component.translatable("gui.herobrine_companion.desolate_area");
                },
                () -> currentTrust(host.minecraft(), host.entityId()) >= 70,
                host::isConfirmingDesolate,
                () -> confirmRemaining(host.isConfirmingDesolate(), host.confirmDesolateTime()),
                () -> {
                    int trust = currentTrust(host.minecraft(), host.entityId());
                    return Component.translatable(trust >= 70
                            ? "gui.herobrine_companion.desolate_warning"
                            : "gui.herobrine_companion.desolate_locked_trust_tooltip", trust);
                },
                () -> {
                    if (host.isConfirmingDesolate()) {
                        PacketHandler.sendToServer(new DesolateAreaPacket(host.entityId()));
                        host.closeScreen();
                    } else {
                        host.setConfirmingDesolate(true, System.currentTimeMillis());
                    }
                }
        ));

        actions.add(new ActionSpec(
                () -> {
                    int trust = currentTrust(host.minecraft(), host.entityId());
                    if (trust < 50) {
                        return Component.translatable("gui.herobrine_companion.flatten_area_locked", 50, trust)
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    return host.isConfirmingFlatten()
                            ? Component.translatable("gui.herobrine_companion.confirm_flatten").withStyle(ChatFormatting.WHITE)
                            : Component.translatable("gui.herobrine_companion.flatten_area");
                },
                () -> currentTrust(host.minecraft(), host.entityId()) >= 50,
                host::isConfirmingFlatten,
                () -> confirmRemaining(host.isConfirmingFlatten(), host.confirmFlattenTime()),
                () -> {
                    int trust = currentTrust(host.minecraft(), host.entityId());
                    return Component.translatable(trust >= 50
                            ? "gui.herobrine_companion.flatten_warning"
                            : "gui.herobrine_companion.flatten_locked_trust_tooltip", trust);
                },
                () -> {
                    if (host.isConfirmingFlatten()) {
                        PacketHandler.sendToServer(new FlattenAreaPacket(host.entityId()));
                        host.closeScreen();
                    } else {
                        host.setConfirmingFlatten(true, System.currentTimeMillis());
                    }
                }
        ));

        return new ChannelSpec(
                ChannelId.ARCHITECT,
                () -> {
                    if (host.isConfirmingVoid() || host.isConfirmingDesolate() || host.isConfirmingFlatten()) {
                        return "ARMED // CONFIRM";
                    }
                    if (!hasVisitedEndRing(host.minecraft())) {
                        return "END RING SEALED";
                    }
                    return "TRUST " + currentTrust(host.minecraft(), host.entityId()) + " // 3 OPS";
                },
                actions
        );
    }

    private static ChannelSpec buildProtocolChannel(Host host) {
        List<ActionSpec> actions = new ArrayList<>();

        actions.add(new ActionSpec(
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean following = hero != null && hero.isCompanionMode();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = CompanionModePolicy.FOLLOW_TRUST_THRESHOLD;
                    if (!following && trust < threshold) {
                        return Component.translatable("gui.herobrine_companion.companion_locked", threshold, trust)
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    String key = following ? "gui.herobrine_companion.companion_disable" : "gui.herobrine_companion.companion_enable";
                    return Component.translatable(key).withStyle(s -> s.withColor(0xFFFFC66D));
                },
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean following = hero != null && hero.isCompanionMode();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    return following || trust >= CompanionModePolicy.FOLLOW_TRUST_THRESHOLD;
                },
                () -> false,
                () -> 0.0,
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean following = hero != null && hero.isCompanionMode();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = CompanionModePolicy.FOLLOW_TRUST_THRESHOLD;
                    boolean unlocked = following || trust >= threshold;
                    return Component.translatable(unlocked
                            ? "gui.herobrine_companion.companion_tooltip_unlocked"
                            : "gui.herobrine_companion.companion_tooltip_locked", threshold, trust);
                },
                () -> {
                    PacketHandler.sendToServer(new ToggleCompanionPacket(host.entityId()));
                    host.closeScreen();
                }
        ));

        actions.add(new ActionSpec(
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean active = hero != null && hero.isBattleModeActive();
                    boolean challengeActive = hero != null && hero.getEntityData().get(HeroEntity.IS_CHALLENGE_ACTIVE);
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = ClientServerConfig.snapshot().value(ServerRule.BATTLE_MODE_TRUST_THRESHOLD);
                    boolean unlocked = active || threshold <= 0 || trust >= threshold;

                    if (challengeActive) {
                        return Component.translatable("gui.herobrine_companion.battle_mode_blocked")
                                .withStyle(s -> s.withColor(0xFF4FC3F7));
                    }
                    if (!active && !unlocked) {
                        return Component.translatable("gui.herobrine_companion.battle_mode_locked")
                                .withStyle(s -> s.withColor(0xFF808080));
                    }
                    String key = active ? "gui.herobrine_companion.battle_mode_disable" : "gui.herobrine_companion.battle_mode_enable";
                    return Component.translatable(key).withStyle(s -> s.withColor(0xFF4FC3F7));
                },
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean active = hero != null && hero.isBattleModeActive();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = ClientServerConfig.snapshot().value(ServerRule.BATTLE_MODE_TRUST_THRESHOLD);
                    return active || threshold <= 0 || trust >= threshold;
                },
                () -> false,
                () -> 0.0,
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean active = hero != null && hero.isBattleModeActive();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = ClientServerConfig.snapshot().value(ServerRule.BATTLE_MODE_TRUST_THRESHOLD);
                    boolean unlocked = active || threshold <= 0 || trust >= threshold;
                    return unlocked
                            ? Component.translatable("gui.herobrine_companion.battle_mode_tooltip")
                            : Component.translatable("gui.herobrine_companion.battle_mode_tooltip_locked", threshold, trust);
                },
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean challengeActive = hero != null && hero.getEntityData().get(HeroEntity.IS_CHALLENGE_ACTIVE);
                    boolean active = hero != null && hero.isBattleModeActive();
                    int trust = hero != null ? hero.getTrustLevel() : 0;
                    int threshold = ClientServerConfig.snapshot().value(ServerRule.BATTLE_MODE_TRUST_THRESHOLD);
                    boolean unlocked = active || threshold <= 0 || trust >= threshold;
                    if (unlocked && !challengeActive) {
                        PacketHandler.sendToServer(new ToggleBattleModePacket(host.entityId()));
                        if (host.dummyHero() != null) {
                            host.dummyHero().setBattleModeActiveFrom(DUMMY_BATTLE_SYNC_BUTTON, !host.dummyHero().isBattleModeActive());
                        }
                    }
                }
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.pose_editor"),
                () -> Component.translatable("gui.herobrine_companion.pose_editor_tooltip"),
                () -> host.minecraft().setScreen(new HeroPoseScreen(host.entityId()))
        ));

        actions.add(ActionSpec.simple(
                () -> {
                    String modeKey = switch (host.challengeMode()) {
                        case 0 -> "gui.herobrine_companion.challenge_easy";
                        case 1 -> "gui.herobrine_companion.challenge_normal";
                        default -> "gui.herobrine_companion.challenge_hard";
                    };
                    return Component.translatable("gui.herobrine_companion.challenge_mode")
                            .append(": ")
                            .append(Component.translatable(modeKey))
                            .withStyle(s -> s.withColor(0xFF55FF55));
                },
                () -> Component.translatable("gui.herobrine_companion.challenge_mode_tooltip"),
                host::cycleChallengeMode
        ));

        actions.add(ActionSpec.simple(
                () -> Component.translatable("gui.herobrine_companion.challenge_start")
                        .withStyle(s -> s.withColor(0xFFFF5555)),
                () -> Component.translatable("gui.herobrine_companion.challenge_start_tooltip"),
                () -> {
                    PacketHandler.sendToServer(new StartChallengePacket(host.entityId(), host.challengeMode()));
                    host.closeScreen();
                }
        ));

        return new ChannelSpec(
                ChannelId.PROTOCOL,
                () -> {
                    HeroEntity hero = realHero(host.minecraft(), host.entityId());
                    boolean battle = hero != null && hero.isBattleModeActive();
                    String diff = switch (host.challengeMode()) {
                        case 0 -> "EASY";
                        case 1 -> "NORM";
                        default -> "HARD";
                    };
                    return (battle ? "COMBAT" : "STANDBY") + " // " + diff;
                },
                actions
        );
    }

    private static double confirmRemaining(boolean active, long startMs) {
        if (!active) return 0.0;
        long elapsed = Math.max(0L, System.currentTimeMillis() - startMs);
        return Math.max(0.0, 1.0 - (double) elapsed / CONFIRM_TIMEOUT_MS);
    }

    public static boolean hasVisitedEndRing(@Nullable Minecraft mc) {
        return mc != null && mc.player != null && mc.player.getPersistentData().getBoolean("HasVisitedHeroDimension");
    }

    public static int currentTrust(@Nullable Minecraft mc, int entityId) {
        HeroEntity hero = realHero(mc, entityId);
        return hero != null ? hero.getTrustLevel() : 0;
    }

    @Nullable
    public static HeroEntity realHero(@Nullable Minecraft mc, int entityId) {
        if (mc == null || mc.level == null) return null;
        Entity e = mc.level.getEntity(entityId);
        return e instanceof HeroEntity hero ? hero : null;
    }
}

