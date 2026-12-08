package com.whitecloud233.herobrine_companion.entity.projectile;

import com.whitecloud233.herobrine_companion.api.echo.EchoBowEnchantmentEvent;
import com.whitecloud233.herobrine_companion.api.echo.EchoBowEnchantments;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowRules;
import com.whitecloud233.herobrine_companion.combat.echo.EchoBowServer;
import com.whitecloud233.herobrine_companion.combat.echo.EchoEnchantmentProfile;
import com.whitecloud233.herobrine_companion.combat.echo.EchoShot;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.Arrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.common.NeoForge;

/** A vanilla Arrow subclass, retaining Forge projectile hooks and damage/enchantment event pipelines. */
public final class EchoArrowEntity extends Arrow {
    private static final EntityDataAccessor<Integer> GENERATION = SynchedEntityData.defineId(EchoArrowEntity.class, EntityDataSerializers.INT);
    private EchoShot shot;
    private boolean landed;

    public EchoArrowEntity(EntityType<? extends EchoArrowEntity> type, Level level) {
        super(type, level); pickup = Pickup.DISALLOWED;
    }
    @Override protected void defineSynchedData(SynchedEntityData.Builder builder) { super.defineSynchedData(builder); builder.define(GENERATION, 0); }
    public int generation() { return entityData.get(GENERATION); }
    public EchoShot recordedShot() { return shot; }
    public EchoEnchantmentProfile enchantmentProfile() { return shot == null ? null : shot.enchantments(); }
    /** Defensive copy; includes every modded enchantment and all custom NBT. */
    public ItemStack sourceWeapon() { return shot == null ? ItemStack.EMPTY : shot.enchantments().weapon(); }

    public void configure(EchoShot shot, LivingEntity owner) {
        this.shot = shot; setOwner(owner); setPos(shot.origin());
        entityData.set(GENERATION, shot.generation());
        shoot(shot.direction().x, shot.direction().y, shot.direction().z, (float) shot.speed(), 0);
        setCritArrow(false);
        setBaseDamage(shot.damage() / Math.max(.01, shot.speed()));
        if (level() instanceof ServerLevel serverLevel) {
            ItemStack weapon = sourceWeapon();
            ((com.whitecloud233.herobrine_companion.mixin.EchoArrowAccess) (Object) this).echo$setPierceLevel((byte) Math.min(127, EnchantmentHelper.getPiercingCount(serverLevel, weapon, new ItemStack(net.minecraft.world.item.Items.ARROW))));
            EnchantmentHelper.onProjectileSpawned(serverLevel, weapon, this, broken -> { });
        }
        igniteForSeconds(shot.enchantments().fireSeconds(shot.generation()));
        // Standard join-event listeners can inspect this before the entity enters the level.
        getPersistentData().put("EchoBowWeapon", sourceWeapon().save(registryAccess(), new CompoundTag()));
        getPersistentData().putInt("EchoBowGeneration", shot.generation());
    }

    @Override public void tick() {
        super.tick();
        if (!level().isClientSide && (tickCount > EchoBowRules.ARROW_LIFETIME || shot == null)) discard();
    }
    @Override protected boolean canHitEntity(Entity entity) {
        return (shot == null || !entity.getUUID().equals(shot.owner())) && super.canHitEntity(entity);
    }
    @Override protected void onHitEntity(EntityHitResult result) {
        // Keep vanilla rounding, armor, shields, i-frames, modded arrow modifiers and Forge damage events.
        double original = getBaseDamage();
        if (shot != null) setBaseDamage(original * shot.speed() / Math.max(.01, getDeltaMovement().length()));
        try { super.onHitEntity(result); }
        finally { setBaseDamage(original); }
        land(result.getLocation(), false);
        if (getPierceLevel() <= 0) discard();
    }
    @Override protected void doPostHurtEffects(LivingEntity target) {
        super.doPostHurtEffects(target);
        if (shot == null || level().isClientSide) return;
        target.igniteForSeconds(shot.enchantments().fireSeconds(shot.generation()));
        EchoBowEnchantments.hit(this, target);
        NeoForge.EVENT_BUS.post(new EchoBowEnchantmentEvent.Impact(this, target));
    }
    /** Vanilla 1.21 uses this snapshot for damage, hit-block and post-attack enchantment components. */
    @Override public ItemStack getWeaponItem() { return sourceWeapon(); }

    /** Power is already balanced and stacked by the imported echo rules; other modifiers stay native. */
    public ItemStack nativeDamageWeapon(ItemStack weapon) { return without(weapon, Enchantments.POWER); }

    private static ItemStack without(ItemStack weapon, net.minecraft.resources.ResourceKey<net.minecraft.world.item.enchantment.Enchantment> excluded) {
        ItemStack copy = weapon.copy();
        EnchantmentHelper.updateEnchantments(copy, enchantments -> enchantments.removeIf(holder -> holder.is(excluded)));
        return copy;
    }
    @Override protected void doKnockback(LivingEntity target, DamageSource source) {
        if (shot == null || !(level() instanceof ServerLevel serverLevel)) return;
        double nativeForce = EnchantmentHelper.modifyKnockback(serverLevel, without(sourceWeapon(), Enchantments.PUNCH), target, source, 0);
        double force = (shot.enchantments().knockback(shot.generation()) + nativeForce * .6)
                * Math.max(0, 1 - target.getAttributeValue(net.minecraft.world.entity.ai.attributes.Attributes.KNOCKBACK_RESISTANCE));
        Vec3 knock = getDeltaMovement().multiply(1, 0, 1).normalize().scale(force);
        if (knock.lengthSqr() > 0) target.push(knock.x, .1, knock.z);
    }

    @Override protected void onHitBlock(BlockHitResult result) {
        super.onHitBlock(result); land(result.getLocation(), true); discard();
    }
    private void land(Vec3 point, boolean block) {
        if (landed || shot == null || level().isClientSide) return;
        landed = true; EchoBowServer.impact(this, shot, point, block);
    }
    @Override protected ItemStack getPickupItem() { return ItemStack.EMPTY; }
    @Override protected boolean tryPickup(net.minecraft.world.entity.player.Player player) { return false; }

    @Override public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag); tag.putBoolean("EchoLanded", landed);
        if (shot == null) return;
        tag.putUUID("EchoOwner", shot.owner()); tag.putString("EchoDimension", shot.dimension().location().toString());
        tag.putInt("EchoGeneration", shot.generation()); tag.putDouble("EchoSpeed", shot.speed());
        putVector(tag, "EchoOrigin", shot.origin()); putVector(tag, "EchoDirection", shot.direction());
        tag.put("EchoEnchantments", shot.enchantments().save(registryAccess()));
    }
    @Override public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag); landed = tag.getBoolean("EchoLanded"); pickup = Pickup.DISALLOWED;
        ResourceLocation dimension = ResourceLocation.tryParse(tag.getString("EchoDimension"));
        if (dimension == null || !tag.hasUUID("EchoOwner")) return;
        int generation = Math.max(0, Math.min(3, tag.getInt("EchoGeneration")));
        shot = new EchoShot(tag.getUUID("EchoOwner"), ResourceKey.create(Registries.DIMENSION, dimension),
                vector(tag, "EchoOrigin"), vector(tag, "EchoDirection"), tag.getDouble("EchoSpeed"), generation,
                EchoEnchantmentProfile.load(registryAccess(), tag.getCompound("EchoEnchantments")));
        entityData.set(GENERATION, generation);
    }
    private static void putVector(CompoundTag tag, String key, Vec3 value) {
        CompoundTag v = new CompoundTag(); v.putDouble("x", value.x); v.putDouble("y", value.y); v.putDouble("z", value.z); tag.put(key, v);
    }
    private static Vec3 vector(CompoundTag tag, String key) {
        CompoundTag v = tag.getCompound(key); return new Vec3(v.getDouble("x"), v.getDouble("y"), v.getDouble("z"));
    }
}
