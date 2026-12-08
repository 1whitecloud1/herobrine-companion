package com.whitecloud233.modid.herobrine_companion.client.desktop.render;

import com.whitecloud233.modid.herobrine_companion.client.desktop.DesktopScreenAnchor;
import org.joml.Matrix4f;
import org.joml.Vector4f;

public final class DesktopProjectionChecks {
    private static int checks;

    public static void main(String[] args) {
        validProjections();
        invalidClipCoordinates();
        cameraPlane();
        screenBounds();
        invalidWorldCoordinates();
        invalidMatrices();
        overflow();
        strictAnchorContract();
        System.out.println("DesktopProjectionChecks: " + checks + " checks passed");
    }

    private static void validProjections() {
        anchor(DesktopScreenProjection.fromClip(feet(), head()), .5F, .75F, .5F, "Clip coordinates map to GUI coordinates");
        anchor(project(0, -.5, 0, 1, new Matrix4f(), new Matrix4f()), .5F, .75F, .5F, "Identity projection");
        Matrix4f view = new Matrix4f().translation(-1, 0, 0);
        Matrix4f projection = new Matrix4f().setPerspective((float) Math.toRadians(90), 1, .05F, 128);
        Matrix4f beforeView = new Matrix4f(view), beforeProjection = new Matrix4f(projection);
        anchor(project(1, -1, -4, 2, view, projection), .5F, .625F, .25F, "View transform precedes perspective projection");
        anchor(project(1, -1, -4, 2, new Matrix4f(), projection), .625F, .625F, .25F, "Perspective keeps the screen position and body height");
        check(view.equals(beforeView) && projection.equals(beforeProjection), "Projection does not mutate render matrices");
        anchor(project(1, -1, -4, 2, new Matrix4f(), new Matrix4f().setOrtho(-2, 2, -2, 2, .05F, 128)),
                .75F, .75F, .5F, "Orthographic projection remains supported");
        check(project(0, -1, 4, 2, new Matrix4f(), projection) == null, "A hero behind the camera has no anchor");
        check(project(Double.NaN, -.5, 0, 1, view, projection) == null, "Invalid projection is rejected");
        anchor(project(1, -1, -4, 2, view, projection), .5F, .625F, .25F, "The next valid projection recovers immediately");
        for (float distance : new float[]{9, 32, 128, 512}) {
            anchor(project(0, -1, -distance, 2, new Matrix4f(), projection), .5F, .5F + .5F / distance, 1 / distance,
                    "Visible hero remains projectable at " + distance + " blocks");
        }
    }

    private static void invalidClipCoordinates() {
        for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            for (int component = 0; component < 4; component++) {
                check(DesktopScreenProjection.fromClip(feet().setComponent(component, value), head()) == null,
                        "Reject non-finite feet component " + component + ": " + value);
                check(DesktopScreenProjection.fromClip(feet(), head().setComponent(component, value)) == null,
                        "Reject non-finite head component " + component + ": " + value);
            }
        }
    }

    private static void cameraPlane() {
        for (float w : new float[]{0, -0.0F, -1, Float.MIN_VALUE, Float.MIN_NORMAL, 5.0E-7F, 1.0E-6F}) {
            check(DesktopScreenProjection.fromClip(feet().setComponent(3, w), head()) == null,
                    "Reject degenerate feet w: " + w);
            check(DesktopScreenProjection.fromClip(feet(), head().setComponent(3, w)) == null,
                    "Reject degenerate head w: " + w);
        }
        float w = Math.nextUp(1.0E-6F);
        anchor(DesktopScreenProjection.fromClip(feet().mul(w), head().mul(w)), .5F, .75F, .5F,
                "A stable positive w above the camera-plane tolerance is accepted");
    }

    private static void screenBounds() {
        anchor(DesktopScreenProjection.fromClip(new Vector4f(-1, -1, 0, 1), new Vector4f(-1, 1, 0, 1)),
                0, 1, 1, "Exact left, top and bottom boundaries remain valid");
        anchor(DesktopScreenProjection.fromClip(new Vector4f(1, -1, 0, 1), new Vector4f(1, 1, 0, 1)),
                1, 1, 1, "Exact right boundary remains valid");
        check(DesktopScreenProjection.fromClip(feet().setComponent(0, -1.01F), head()) == null, "Reject feet left of the screen");
        check(DesktopScreenProjection.fromClip(feet().setComponent(0, 1.01F), head()) == null, "Reject feet right of the screen");
        check(DesktopScreenProjection.fromClip(feet().setComponent(1, -1.01F), head()) == null, "Reject feet below the screen");
        check(DesktopScreenProjection.fromClip(feet().setComponent(1, 1.01F), head()) == null, "Reject feet above the screen");
        check(DesktopScreenProjection.fromClip(feet(), head().setComponent(1, 1.01F)) == null, "Reject head above the screen");
        check(DesktopScreenProjection.fromClip(feet(), feet()) == null, "Reject zero projected height");
        check(DesktopScreenProjection.fromClip(head(), feet()) == null, "Reject reversed projected height");
        check(DesktopScreenProjection.fromClip(new Vector4f(0, 0, 0, Float.MAX_VALUE),
                new Vector4f(0, Float.MIN_VALUE, 0, Float.MAX_VALUE)) == null, "Reject height lost to floating-point rounding");
    }

    private static void invalidWorldCoordinates() {
        for (double value : new double[]{Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY,
                Double.MAX_VALUE, -Double.MAX_VALUE}) {
            check(project(value, -.5, 0, 1, new Matrix4f(), new Matrix4f()) == null, "Reject invalid world x: " + value);
            check(project(0, value, 0, 1, new Matrix4f(), new Matrix4f()) == null, "Reject invalid world y: " + value);
            check(project(0, -.5, value, 1, new Matrix4f(), new Matrix4f()) == null, "Reject invalid world z: " + value);
        }
        for (float height : new float[]{0, -1, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            check(project(0, -.5, 0, height, new Matrix4f(), new Matrix4f()) == null, "Reject invalid body height: " + height);
        }
    }

    private static void invalidMatrices() {
        for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            for (int column = 0; column < 4; column++) for (int row = 0; row < 4; row++) {
                Matrix4f invalid = new Matrix4f().set(column, row, value);
                check(project(0, -.5, 0, 1, invalid, new Matrix4f()) == null,
                        "Reject non-finite view matrix element " + column + "," + row + ": " + value);
                check(project(0, -.5, 0, 1, new Matrix4f(), invalid) == null,
                        "Reject non-finite projection matrix element " + column + "," + row + ": " + value);
            }
        }
        check(project(0, -.5, 0, 1, new Matrix4f(), new Matrix4f().zero()) == null, "Reject zero homogeneous projection");
    }

    private static void overflow() {
        check(project(0, Float.MAX_VALUE, 0, Float.MAX_VALUE, new Matrix4f(), new Matrix4f()) == null,
                "Reject overflow while constructing the head position");
        check(project(2, -.5, 0, 1, new Matrix4f().m00(Float.MAX_VALUE), new Matrix4f()) == null,
                "Reject overflow in the view transform");
        check(project(2, -.5, 0, 1, new Matrix4f(), new Matrix4f().m00(Float.MAX_VALUE)) == null,
                "Reject overflow in the projection transform");
        check(project(2, -.5, 0, 1, new Matrix4f().m00(Float.MAX_VALUE), new Matrix4f().scaling(0, 1, 1)) == null,
                "An invalid intermediate transform cannot be hidden by a later matrix");
        check(DesktopScreenProjection.fromClip(new Vector4f(Float.MAX_VALUE, -.25F, 0, .5F), head()) == null,
                "Reject screen-center division overflow");
        check(DesktopScreenProjection.fromClip(new Vector4f(0, -Float.MAX_VALUE, 0, .5F), head()) == null,
                "Reject feet division overflow");
        check(DesktopScreenProjection.fromClip(feet(), new Vector4f(0, Float.MAX_VALUE, 0, .5F)) == null,
                "Reject head division overflow");
    }

    private static void strictAnchorContract() {
        for (float value : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            expectInvalid(() -> new DesktopScreenAnchor(value, .75F, .5F));
            expectInvalid(() -> new DesktopScreenAnchor(.5F, value, .5F));
            expectInvalid(() -> new DesktopScreenAnchor(.5F, .75F, value));
        }
        expectInvalid(() -> new DesktopScreenAnchor(-.1F, .75F, .5F));
        expectInvalid(() -> new DesktopScreenAnchor(1.1F, .75F, .5F));
        expectInvalid(() -> new DesktopScreenAnchor(.5F, -.1F, .5F));
        expectInvalid(() -> new DesktopScreenAnchor(.5F, 1.1F, .5F));
        expectInvalid(() -> new DesktopScreenAnchor(.5F, .75F, 0));
        expectInvalid(() -> new DesktopScreenAnchor(.5F, .75F, -1));
    }

    private static DesktopScreenAnchor project(double x, double y, double z, float height, Matrix4f view, Matrix4f projection) {
        return DesktopScreenProjection.project(x, y, z, height, view, projection);
    }

    private static Vector4f feet() { return new Vector4f(0, -.5F, 0, 1); }
    private static Vector4f head() { return new Vector4f(0, .5F, 0, 1); }

    private static void anchor(DesktopScreenAnchor value, float center, float feet, float height, String message) {
        check(value != null && Math.abs(value.centerX() - center) < 1.0E-5F
                && Math.abs(value.feetY() - feet) < 1.0E-5F && Math.abs(value.bodyHeight() - height) < 1.0E-5F, message);
    }

    private static void expectInvalid(Runnable action) {
        try { action.run(); } catch (IllegalArgumentException expected) { check(true, "Strict anchor rejects invalid input"); return; }
        throw new AssertionError("DesktopScreenAnchor accepted invalid input");
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
        checks++;
    }
}
