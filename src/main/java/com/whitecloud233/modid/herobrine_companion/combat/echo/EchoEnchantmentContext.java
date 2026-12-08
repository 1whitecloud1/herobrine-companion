package com.whitecloud233.modid.herobrine_companion.combat.echo;

import com.whitecloud233.modid.herobrine_companion.entity.projectile.EchoArrowEntity;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/** Supplies the recorded bow to Java's native post-attack enchantment iteration without changing inventory. */
public final class EchoEnchantmentContext {
    private static final ThreadLocal<Deque<EchoArrowEntity>> ARROWS = new ThreadLocal<>();
    private EchoEnchantmentContext() { }
    public static void push(EchoArrowEntity arrow) {
        Deque<EchoArrowEntity> stack = ARROWS.get();
        if (stack == null) { stack = new ArrayDeque<>(); ARROWS.set(stack); }
        stack.push(arrow);
    }
    public static void pop() {
        Deque<EchoArrowEntity> stack = ARROWS.get();
        if (stack == null) return;
        stack.pop(); if (stack.isEmpty()) ARROWS.remove();
    }
    public static Iterable<ItemStack> equipment(LivingEntity owner, Iterable<ItemStack> original) {
        Deque<EchoArrowEntity> stack = ARROWS.get();
        if (stack == null || stack.isEmpty() || stack.peek().getOwner() != owner || stack.peek().enchantmentProfile() == null) return original;
        ArrayList<ItemStack> items = new ArrayList<>();
        ItemStack current = owner.getMainHandItem();
        boolean replaced = false;
        for (ItemStack item : original) {
            if (!replaced && item == current) { items.add(stack.peek().sourceWeapon()); replaced = true; }
            else items.add(item);
        }
        if (!replaced) items.add(stack.peek().sourceWeapon());
        return items;
    }
}
