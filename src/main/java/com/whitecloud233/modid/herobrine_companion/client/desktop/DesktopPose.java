package com.whitecloud233.modid.herobrine_companion.client.desktop;

import com.whitecloud233.modid.herobrine_companion.client.desktop.animation.DesktopActionState;

public record DesktopPose(double seconds, float walkPhase, boolean walking, float facing,
                          float lookYaw, float lookPitch, boolean dragging, boolean eating, DesktopCrossing crossing,
                          boolean floating, DesktopActionState action, float sitting, DesktopVisualFx fx, DesktopPointerTarget pointer) {
    public DesktopPose {
        action = action == null ? DesktopActionState.NONE : action;
        sitting = Float.isFinite(sitting) ? Math.max(0, Math.min(1, sitting)) : 0;
        fx = fx == null ? DesktopVisualFx.NONE : fx;
        pointer = pointer == null ? DesktopPointerTarget.DEFAULT : pointer;
    }

    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch,
                       boolean dragging, boolean eating, DesktopCrossing crossing, boolean floating,
                       DesktopActionState action, float sitting, DesktopVisualFx fx) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, sitting, fx, DesktopPointerTarget.DEFAULT);
    }

    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch,
                       boolean dragging, boolean eating, DesktopCrossing crossing, boolean floating,
                       DesktopActionState action, float sitting) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, sitting, DesktopVisualFx.NONE);
    }

    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch,
                       boolean dragging, boolean eating, DesktopCrossing crossing, boolean floating, DesktopActionState action) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, 0, DesktopVisualFx.NONE);
    }

    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch,
                       boolean dragging, boolean eating, DesktopCrossing crossing, boolean floating) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, DesktopActionState.NONE);
    }
    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch, boolean dragging, boolean eating, DesktopCrossing crossing) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, false);
    }
    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch, boolean dragging, boolean eating) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, null);
    }
    public DesktopPose(double seconds, float walkPhase, boolean walking, float facing, float lookYaw, float lookPitch, boolean dragging) {
        this(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, false);
    }
    public DesktopPose floating(boolean value) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, value, action, sitting, fx, pointer);
    }
    public DesktopPose crossing(DesktopCrossing value) {
        return new DesktopPose(seconds, (value.phase() * 2) % 1F, true, value.facing(), 0, 0, false, false, value);
    }
    public DesktopPose eating(boolean value) {
        return new DesktopPose(seconds, walkPhase, value ? false : walking, facing, lookYaw, lookPitch, dragging, value,
                crossing, floating, value ? DesktopActionState.NONE : action, sitting, fx, pointer);
    }
    public DesktopPose action(DesktopActionState value) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, value, sitting, fx, pointer);
    }
    public DesktopPose withLook(float yaw, float pitch) {
        return new DesktopPose(seconds, walkPhase, walking, facing, yaw, pitch, dragging, eating, crossing, floating, action, sitting, fx, pointer);
    }
    public DesktopPose sitting(float amount) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, amount, fx, pointer);
    }
    public DesktopPose fx(DesktopVisualFx value) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, sitting, value, pointer);
    }
    public DesktopPose pointingAt(float x, float y) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, sitting, fx, new DesktopPointerTarget(x, y));
    }
    public DesktopPose pointingAt(float x, float y, int handSide) {
        return new DesktopPose(seconds, walkPhase, walking, facing, lookYaw, lookPitch, dragging, eating, crossing, floating, action, sitting, fx, new DesktopPointerTarget(x, y, handSide));
    }
    public static final DesktopPose IDLE = new DesktopPose(0, 0, false, 0, 0, 0, false);
}
