package br.com.aurora;

import java.util.*;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayConnectionEvents;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.Vec3;

public class AuroraMod implements ModInitializer {
    public static final int TOGGLE = 0, PULSE = 1, BEAM = 2, MISSILES = 3, SCAN = 4;
    /** Jogadores transformados -> ticks desde a ativação. */
    private final Map<UUID, Integer> active = new HashMap<>();
    private final Map<String, Integer> cooldowns = new HashMap<>();

    @Override
    public void onInitialize() {
        PayloadTypeRegistry.serverboundPlay().register(ActionPayload.TYPE, ActionPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ActionPayload.TYPE,
                (payload, context) -> handle(context.player(), payload.action()));
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer p : server.getPlayerList().getPlayers()) tick(p);
        });
        ServerLivingEntityEvents.ALLOW_DEATH.register((entity, source, amount) -> {
            if (entity instanceof ServerPlayer p && active.containsKey(p.getUUID())) deactivate(p);
            return true;
        });
        ServerPlayConnectionEvents.DISCONNECT.register((handler, server) -> {
            if (active.containsKey(handler.getPlayer().getUUID())) deactivate(handler.getPlayer());
        });
    }

    private void handle(ServerPlayer p, int action) {
        if (p.isSpectator() || !p.isAlive()) return;
        if (action == TOGGLE) {
            if (active.containsKey(p.getUUID())) deactivate(p); else activate(p);
            return;
        }
        if (!active.containsKey(p.getUUID()) || active.get(p.getUUID()) < 30) return;
        switch (action) {
            case PULSE -> { if (ready(p, action, 10)) shoot(p, 40, 8f, ParticleTypes.END_ROD); }
            case BEAM -> { if (ready(p, action, 200)) shoot(p, 60, 30f, ParticleTypes.SOUL_FIRE_FLAME); }
            case MISSILES -> { if (ready(p, action, 100)) missiles(p); }
            case SCAN -> { if (ready(p, action, 100)) scan(p); }
            default -> { }
        }
    }

    private boolean ready(ServerPlayer p, int action, int ticks) {
        int now = p.level().getServer().getTickCount();
        String key = p.getUUID() + ":" + action;
        Integer until = cooldowns.get(key);
        if (until != null && until > now && until - now <= ticks) {
            p.sendOverlayMessage(Component.literal("ÍRIS: sistema recarregando..."));
            return false;
        }
        cooldowns.put(key, now + ticks);
        return true;
    }

    private void activate(ServerPlayer p) {
        for (var slot : Suit.SLOTS) {
            if (!p.getItemBySlot(slot).isEmpty()) {
                p.sendOverlayMessage(Component.literal("ÍRIS: tire sua armadura antes de ativar o traje."));
                return;
            }
        }
        active.put(p.getUUID(), 0);
        sound(p, SoundEvents.BEACON_ACTIVATE, 1.6f);
    }

    private void deactivate(ServerPlayer p) {
        active.remove(p.getUUID());
        Suit.purge(p, false);
        resetFlight(p);
        p.removeEffect(MobEffects.RESISTANCE);
        p.removeEffect(MobEffects.FIRE_RESISTANCE);
        p.removeEffect(MobEffects.WATER_BREATHING);
        p.removeEffect(MobEffects.NIGHT_VISION);
        sound(p, SoundEvents.BEACON_DEACTIVATE, 1.4f);
    }

    private void resetFlight(ServerPlayer p) {
        var a = p.getAbilities();
        a.setFlyingSpeed(0.05f);
        if (!p.isCreative() && !p.isSpectator()) {
            a.mayfly = false;
            a.flying = false;
        }
        p.onUpdateAbilities();
    }

    private void tick(ServerPlayer p) {
        Integer age = active.get(p.getUUID());
        if (age == null) {
            // sobras de uma queda do jogo
            if (Suit.purge(p, false)) resetFlight(p);
            return;
        }
        active.put(p.getUUID(), age + 1);
        ServerLevel level = p.level();
        if (age <= 24) {
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.getX(), p.getY() + age / 12.0, p.getZ(),
                    20, 0.35, 0.1, 0.35, 0.05);
            if (age % 8 == 0) Suit.equip(p, age / 8);
            if (age == 24) {
                p.getAbilities().mayfly = true;
                p.getAbilities().setFlyingSpeed(0.12f);
                p.onUpdateAbilities();
                p.sendOverlayMessage(Component.literal("ÍRIS: todos os sistemas online."));
            }
            return;
        }
        for (var slot : Suit.SLOTS) {
            if (!Suit.isSuit(p.getItemBySlot(slot))) { deactivate(p); return; }
        }
        Suit.purge(p, true);
        p.resetFallDistance();
        if (!p.getAbilities().mayfly) { p.getAbilities().mayfly = true; p.onUpdateAbilities(); }
        if (age % 20 == 0) {
            effect(p, new MobEffectInstance(MobEffects.RESISTANCE, 260, 1, false, false));
            effect(p, new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 260, 0, false, false));
            effect(p, new MobEffectInstance(MobEffects.WATER_BREATHING, 260, 0, false, false));
            effect(p, new MobEffectInstance(MobEffects.NIGHT_VISION, 260, 0, false, false));
        }
        if (p.getAbilities().flying) {
            level.sendParticles(ParticleTypes.SOUL_FIRE_FLAME, p.getX(), p.getY(), p.getZ(),
                    4, 0.15, 0.05, 0.15, 0.01);
        }
    }

    private void effect(ServerPlayer p, MobEffectInstance e) { p.addEffect(e); }

    private void sound(ServerPlayer p, SoundEvent s, float pitch) {
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), s, SoundSource.PLAYERS, 1f, pitch);
    }

    private void trail(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions particle) {
        Vec3 d = to.subtract(from);
        int steps = (int) (d.length() * 2) + 1;
        for (int i = 2; i <= steps; i++) {
            Vec3 v = from.add(d.scale((double) i / steps));
            level.sendParticles(particle, v.x, v.y, v.z, 1, 0, 0, 0, 0);
        }
    }

    private void shoot(ServerPlayer p, double range, float damage, ParticleOptions particle) {
        ServerLevel level = p.level();
        Vec3 from = p.getEyePosition();
        Vec3 to = from.add(p.getLookAngle().scale(range));
        Vec3 end = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, p))
                .getLocation();
        LivingEntity target = null;
        Vec3 hit = end;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class,
                p.getBoundingBox().inflate(range), e -> e != p && e.isAlive())) {
            var point = e.getBoundingBox().inflate(0.3).clip(from, end);
            if (point.isPresent() && from.distanceToSqr(point.get()) < from.distanceToSqr(hit)) {
                hit = point.get();
                target = e;
            }
        }
        trail(level, from.subtract(0, 0.3, 0), hit, particle);
        if (target != null) {
            target.hurtServer(level, level.damageSources().playerAttack(p), damage);
            Vec3 push = p.getLookAngle().scale(0.8);
            target.push(push.x, 0.3, push.z);
        }
        sound(p, SoundEvents.FIREWORK_ROCKET_BLAST, damage > 10 ? 0.6f : 1.5f);
    }

    private void missiles(ServerPlayer p) {
        ServerLevel level = p.level();
        var targets = level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(24),
                e -> e instanceof Enemy && e.isAlive() && p.hasLineOfSight(e));
        targets.stream().limit(6).forEach(e -> {
            Vec3 c = e.getBoundingBox().getCenter();
            trail(level, p.getEyePosition(), c, ParticleTypes.FLAME);
            level.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0, 0, 0, 0);
            e.hurtServer(level, level.damageSources().playerAttack(p), 14f);
        });
        sound(p, SoundEvents.FIREWORK_ROCKET_LAUNCH, 1f);
        p.sendOverlayMessage(Component.literal("ÍRIS: " + Math.min(6, targets.size()) + " alvo(s) atingido(s)."));
    }

    private void scan(ServerPlayer p) {
        var found = p.level().getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(48),
                e -> e != p && e.isAlive());
        found.forEach(e -> e.addEffect(new MobEffectInstance(MobEffects.GLOWING, 100, 0, false, false)));
        sound(p, SoundEvents.BEACON_POWER_SELECT, 2f);
        p.sendOverlayMessage(Component.literal("ÍRIS: " + found.size() + " seres detectados."));
    }
}
