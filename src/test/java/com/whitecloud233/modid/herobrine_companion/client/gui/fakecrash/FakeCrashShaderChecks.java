package com.whitecloud233.modid.herobrine_companion.client.gui.fakecrash;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWErrorCallback;
import org.lwjgl.opengl.GL;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL12;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GL30;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.FloatBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/**
 * Offscreen OpenGL 3.3 Core verification for FakeCrashScreen GLSL shaders:
 * {@code fake_crash_backdrop.{vsh,fsh}} and {@code fake_crash_shard.{vsh,fsh}}.
 */
public final class FakeCrashShaderChecks {

    private static final int WIDTH = 128;
    private static final int HEIGHT = 128;

    private FakeCrashShaderChecks() {
    }

    public static void main(String[] args) throws IOException {
        Path projectDir = args.length > 0 ? Path.of(args[0]) : Path.of(".");
        Path shaderDir = projectDir.resolve(
                "src/main/resources/assets/herobrine_companion/shaders/core");
        check(Files.isDirectory(shaderDir), "Shader directory not found: " + shaderDir);

        GLFWErrorCallback errorCallback = GLFWErrorCallback.createPrint(System.err);
        errorCallback.set();
        check(GLFW.glfwInit(), "Failed to initialize GLFW");

        long window = 0L;
        try {
            GLFW.glfwDefaultWindowHints();
            GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
            GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
            GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_FORWARD_COMPAT, GLFW.GLFW_TRUE);

            window = GLFW.glfwCreateWindow(WIDTH, HEIGHT, "FakeCrashShaderChecks", 0L, 0L);
            check(window != 0L, "Failed to create hidden GLFW window");

            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();

            runGlChecks(projectDir, shaderDir);
            System.out.println("FakeCrashShaderChecks passed.");
        } finally {
            if (window != 0L) {
                GLFW.glfwDestroyWindow(window);
            }
            GLFW.glfwTerminate();
            errorCallback.free();
        }
    }

    private static void runGlChecks(Path projectDir, Path shaderDir) throws IOException {
        int backdropProgram = linkProgram(
                shaderDir.resolve("fake_crash_backdrop.vsh"),
                shaderDir.resolve("fake_crash_backdrop.fsh"),
                new String[]{"Position", "UV0"});
        int shardProgram = linkProgram(
                shaderDir.resolve("fake_crash_shard.vsh"),
                shaderDir.resolve("fake_crash_shard.fsh"),
                new String[]{"Position", "Color", "UV0"});

        int fbo = GL30.glGenFramebuffers();
        int colorTex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, colorTex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, WIDTH, HEIGHT, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, (ByteBuffer) null);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_NEAREST);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_NEAREST);

        GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferTexture2D(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL11.GL_TEXTURE_2D, colorTex, 0);
        check(GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER) == GL30.GL_FRAMEBUFFER_COMPLETE,
                "Offscreen FBO incomplete");

        int crashTex = createSyntheticCrashTexture();
        int quadVao = createBackdropQuadVao();
        int shardVao = GL30.glGenVertexArrays();
        int shardVbo = GL15.glGenBuffers();

        try {
            GL11.glViewport(0, 0, WIDTH, HEIGHT);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_CULL_FACE);

            validateProgramWithVao(backdropProgram, quadVao);

            FakeCrashShatterMesh mesh = FakeCrashShatterMesh.create(0x4845524F4252494EL);
            float[] orthoMat = createOrthoGuiMatrix(WIDTH, HEIGHT);
            float[] perspMat = createPerspectiveMatrix(
                    FakeCrashShatterMesh.FOV_Y_RADIANS, (float) WIDTH / HEIGHT, 0.05F, 20.0F);
            float[] identityMat = createIdentityMatrix();

            // 1. Pre-crack terminal intact (tick 100)
            byte[] intactPixels = renderCombinedFrame(
                    backdropProgram, shardProgram, quadVao, shardVao, shardVbo, crashTex,
                    mesh, orthoMat, perspMat, identityMat, 100.0F, 0.0F);
            checkGlError("tick 100");
            verifyIntactFrame(intactPixels);

            // 2. Pre-shatter Voronoi fracture network (tick 470)
            byte[] crackedPixels = renderCombinedFrame(
                    backdropProgram, shardProgram, quadVao, shardVao, shardVbo, crashTex,
                    mesh, orthoMat, perspMat, identityMat, 470.0F, 0.0F);
            checkGlError("tick 470");
            verifyCrackedFrame(intactPixels, crackedPixels);

            // 3a. Backdrop at tick 504 (after initial shockwave ring passes corners): glowing eyes + dark abyss corners
            byte[] backdropOnlyPixels = renderBackdropPass(
                    backdropProgram, quadVao, orthoMat, identityMat, 504.0F, 0.0F);
            checkGlError("backdrop tick 504");
            verifyBackdropHerobrineEyes(backdropOnlyPixels);

            // 3b. Combined shatter at tick 496: 3D flying shards over shockwave + backdrop
            byte[] shatteredPixels = renderCombinedFrame(
                    backdropProgram, shardProgram, quadVao, shardVao, shardVbo, crashTex,
                    mesh, orthoMat, perspMat, identityMat, 496.0F, 0.0F);
            checkGlError("combined tick 496");
            verifyShatteredFrame(crackedPixels, shatteredPixels);

            // 4. Final fade out (tick 555)
            byte[] fadedPixels = renderCombinedFrame(
                    backdropProgram, shardProgram, quadVao, shardVao, shardVbo, crashTex,
                    mesh, orthoMat, perspMat, identityMat, 555.0F, 1.0F);
            checkGlError("tick 555");
            verifyFadedToBlack(fadedPixels);

            writeContactSheet(
                    projectDir.resolve("build/reports/fake-crash/shader-sheet.png"),
                    intactPixels, crackedPixels, backdropOnlyPixels, shatteredPixels);
        } finally {
            GL15.glDeleteBuffers(shardVbo);
            GL30.glDeleteVertexArrays(shardVao);
            GL30.glDeleteVertexArrays(quadVao);
            GL11.glDeleteTextures(crashTex);
            GL30.glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
            GL11.glDeleteTextures(colorTex);
            GL30.glDeleteFramebuffers(fbo);
            GL20.glDeleteProgram(backdropProgram);
            GL20.glDeleteProgram(shardProgram);
        }
    }

    private static byte[] renderBackdropPass(
            int backdropProgram, int quadVao, float[] orthoMat, float[] identityMat,
            float timeTicks, float finalFadeOut) {
        GL11.glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

        GL11.glDisable(GL11.GL_BLEND);
        drawBackdrop(backdropProgram, quadVao, orthoMat, identityMat, timeTicks, finalFadeOut);
        return readPixelsRgba();
    }

    private static byte[] renderCombinedFrame(
            int backdropProgram, int shardProgram,
            int quadVao, int shardVao, int shardVbo, int crashTex,
            FakeCrashShatterMesh mesh,
            float[] orthoMat, float[] perspMat, float[] identityMat,
            float timeTicks, float finalFadeOut) {
        GL11.glClearColor(0.0F, 0.0F, 0.0F, 1.0F);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);

        GL11.glDisable(GL11.GL_BLEND);
        drawBackdrop(backdropProgram, quadVao, orthoMat, identityMat, timeTicks, finalFadeOut);

        GL11.glEnable(GL11.GL_BLEND);
        GL11.glBlendFunc(GL11.GL_SRC_ALPHA, GL11.GL_ONE_MINUS_SRC_ALPHA);
        drawShards(shardProgram, shardVao, shardVbo, crashTex, mesh,
                perspMat, identityMat, timeTicks, finalFadeOut);
        GL11.glDisable(GL11.GL_BLEND);

        return readPixelsRgba();
    }

    private static void drawBackdrop(
            int program, int quadVao, float[] orthoMat, float[] identityMat,
            float timeTicks, float finalFadeOut) {
        float impact1 = clamp01((timeTicks - FakeCrashShatterMesh.IMPACT_1_TICK) / 14.0F);
        float impact2 = clamp01((timeTicks - FakeCrashShatterMesh.IMPACT_2_TICK) / 12.0F);
        float impact3 = clamp01((timeTicks - FakeCrashShatterMesh.IMPACT_3_TICK) / 12.0F);
        float shatterSec = Math.max(0.0F, (timeTicks - FakeCrashShatterMesh.SHATTER_TICK) / 20.0F);

        GL20.glUseProgram(program);
        setMat4(program, "ModelViewMat", identityMat);
        setMat4(program, "ProjMat", orthoMat);
        setVec4(program, "CrashMetrics", WIDTH, HEIGHT, timeTicks, finalFadeOut);
        setVec4(program, "CrashImpacts", impact1, impact2, impact3, shatterSec);

        GL30.glBindVertexArray(quadVao);
        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, 6);
        GL30.glBindVertexArray(0);
        GL20.glUseProgram(0);
    }

    private static void drawShards(
            int program, int vao, int vbo, int crashTex, FakeCrashShatterMesh mesh,
            float[] perspMat, float[] identityMat, float timeTicks, float finalFadeOut) {
        List<Float> floats = new ArrayList<>(mesh.shardCount() * 36);
        mesh.emitTriangles(timeTicks, (float) WIDTH / HEIGHT, (x, y, z, r, g, b, a, u, v) -> {
            floats.add(x);
            floats.add(y);
            floats.add(z);
            floats.add(r);
            floats.add(g);
            floats.add(b);
            floats.add(a);
            floats.add(u);
            floats.add(v);
        });

        FloatBuffer buf = BufferUtils.createFloatBuffer(floats.size());
        for (Float f : floats) {
            buf.put(f);
        }
        buf.flip();

        int stride = 9 * Float.BYTES;
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, buf, GL15.GL_DYNAMIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, stride, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 4, GL11.GL_FLOAT, false, stride, 3L * Float.BYTES);
        GL20.glEnableVertexAttribArray(2);
        GL20.glVertexAttribPointer(2, 2, GL11.GL_FLOAT, false, stride, 7L * Float.BYTES);

        float shatterSec = Math.max(0.0F, (timeTicks - FakeCrashShatterMesh.SHATTER_TICK) / 20.0F);
        float flashStrength = shatterSec > 0.0F ? Math.max(0.0F, 1.0F - shatterSec / 0.45F) : 0.0F;
        float stressIntensity = clamp01((timeTicks - FakeCrashShatterMesh.IMPACT_1_TICK) / 60.0F);

        GL20.glUseProgram(program);
        GL30.glActiveTexture(GL30.GL_TEXTURE0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, crashTex);
        int samplerLoc = GL20.glGetUniformLocation(program, "Sampler0");
        if (samplerLoc >= 0) {
            GL20.glUniform1i(samplerLoc, 0);
        }
        setMat4(program, "ModelViewMat", identityMat);
        setMat4(program, "ProjMat", perspMat);
        setVec4(program, "CrashMetrics", WIDTH, HEIGHT, timeTicks, finalFadeOut);
        setVec4(program, "CrashShatter", shatterSec, flashStrength, stressIntensity, (float) WIDTH / HEIGHT);

        GL11.glDrawArrays(GL11.GL_TRIANGLES, 0, floats.size() / 9);

        GL20.glUseProgram(0);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
    }

    private static void verifyIntactFrame(byte[] pixels) {
        // Synthetic crash header sits in FBO row y in [94..102] (near top of screen)
        int redHeaderHits = 0;
        for (int y = 94; y <= 102; y++) {
            for (int x = 24; x < 104; x++) {
                int r = channel(pixels, x, y, 0);
                int g = channel(pixels, x, y, 1);
                if (r > 170 && g < 90) {
                    redHeaderHits++;
                }
            }
        }
        check(redHeaderHits > 200, "Expected red crash header bar intact at t=100, hits=" + redHeaderHits);

        int cornerLuma = luma(pixels, 4, 4);
        check(cornerLuma < 25, "Expected dark corner background at t=100, got luma=" + cornerLuma);
    }

    private static void verifyCrackedFrame(byte[] intactPixels, byte[] crackedPixels) {
        int cyanCrackPixels = 0;
        for (int y = 4; y < HEIGHT - 4; y++) {
            for (int x = 4; x < WIDTH - 4; x++) {
                int intactB = channel(intactPixels, x, y, 2);
                int crackedB = channel(crackedPixels, x, y, 2);
                int crackedG = channel(crackedPixels, x, y, 1);
                if (crackedB - intactB > 45 && crackedG > 60) {
                    cyanCrackPixels++;
                }
            }
        }
        check(cyanCrackPixels > 80,
                "Expected visible ice-cyan Voronoi fracture seams at t=470, count=" + cyanCrackPixels);
    }

    private static void verifyBackdropHerobrineEyes(byte[] pixels) {
        // Backdrop quad maps y in [0..HEIGHT] -> uv.y in [0..1] via ortho GUI proj -> p.y in [-0.5..+0.5].
        // eyeOrigin = (0, -0.025) in p space -> uv.y = 0.475 -> FBO row y ~ (1 - 0.475) * 128 = 67; eyes at x ~ 55 & 73.
        int maxEyeLuma = 0;
        for (int y = 56; y <= 74; y++) {
            for (int x = 48; x <= 80; x++) {
                maxEyeLuma = Math.max(maxEyeLuma, luma(pixels, x, y));
            }
        }
        int outerCornerLuma = luma(pixels, 4, 4);
        check(maxEyeLuma > 180,
                "Expected bright Herobrine white eyes in shatter backdrop at t=504, maxEyeLuma=" + maxEyeLuma);
        check(outerCornerLuma < 85,
                "Expected dark void backdrop near outer corners at t=504, outerCornerLuma=" + outerCornerLuma);
    }

    private static void verifyShatteredFrame(byte[] crackedPixels, byte[] shatteredPixels) {
        int changedPixels = 0;
        long totalLuma = 0;
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            int off = i * 4;
            int r = pixelsByte(shatteredPixels[off]);
            int g = pixelsByte(shatteredPixels[off + 1]);
            int b = pixelsByte(shatteredPixels[off + 2]);
            totalLuma += (r + g + b);

            int diff = Math.abs(r - pixelsByte(crackedPixels[off]))
                    + Math.abs(g - pixelsByte(crackedPixels[off + 1]))
                    + Math.abs(b - pixelsByte(crackedPixels[off + 2]));
            if (diff > 35) {
                changedPixels++;
            }
        }
        check(changedPixels > (WIDTH * HEIGHT) / 4,
                "Expected shattered 3D frame to differ strongly from pre-shatter frame, changed=" + changedPixels);
        check(totalLuma > 0, "Expected non-black shattered frame at t=496");
    }

    private static void verifyFadedToBlack(byte[] pixels) {
        int maxChannel = 0;
        for (int i = 0; i < WIDTH * HEIGHT; i++) {
            int off = i * 4;
            maxChannel = Math.max(maxChannel, pixelsByte(pixels[off]));
            maxChannel = Math.max(maxChannel, pixelsByte(pixels[off + 1]));
            maxChannel = Math.max(maxChannel, pixelsByte(pixels[off + 2]));
        }
        check(maxChannel <= 4, "Expected fade-out frame at t=555 to be black, maxChannel=" + maxChannel);
    }

    private static int createSyntheticCrashTexture() {
        ByteBuffer buf = BufferUtils.createByteBuffer(WIDTH * HEIGHT * 4);
        for (int y = 0; y < HEIGHT; y++) {
            for (int x = 0; x < WIDTH; x++) {
                int r = 6;
                int g = 6;
                int b = 10;
                // Red header box near top (FBO bottom=0, top=127)
                if (y >= 92 && y <= 104 && x >= 18 && x < 110) {
                    r = 235;
                    g = 52;
                    b = 52;
                } else if (y >= 54 && y <= 74 && x >= 22 && x < 106 && ((x / 4 + y / 4) % 2 == 0)) {
                    // Terminal crash lines across center
                    r = 225;
                    g = 230;
                    b = 240;
                }
                buf.put((byte) r).put((byte) g).put((byte) b).put((byte) 255);
            }
        }
        buf.flip();

        int tex = GL11.glGenTextures();
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, tex);
        GL11.glTexImage2D(GL11.GL_TEXTURE_2D, 0, GL11.GL_RGBA8, WIDTH, HEIGHT, 0,
                GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MIN_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_MAG_FILTER, GL11.GL_LINEAR);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_S, GL12.GL_CLAMP_TO_EDGE);
        GL11.glTexParameteri(GL11.GL_TEXTURE_2D, GL11.GL_TEXTURE_WRAP_T, GL12.GL_CLAMP_TO_EDGE);
        GL11.glBindTexture(GL11.GL_TEXTURE_2D, 0);
        return tex;
    }

    private static int createBackdropQuadVao() {
        // Matches FakeCrashGlslRenderer: (0, HEIGHT)->(0,1) ... ortho GUI Y-down maps (0..HEIGHT)->(+1..-1)
        float[] verts = {
                0.0F, (float) HEIGHT, 0.0F, 0.0F, 1.0F,
                (float) WIDTH, (float) HEIGHT, 0.0F, 1.0F, 1.0F,
                (float) WIDTH, 0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, (float) HEIGHT, 0.0F, 0.0F, 1.0F,
                (float) WIDTH, 0.0F, 0.0F, 1.0F, 0.0F,
                0.0F, 0.0F, 0.0F, 0.0F, 0.0F
        };
        int vao = GL30.glGenVertexArrays();
        int vbo = GL15.glGenBuffers();
        GL30.glBindVertexArray(vao);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, vbo);
        GL15.glBufferData(GL15.GL_ARRAY_BUFFER, verts, GL15.GL_STATIC_DRAW);
        GL20.glEnableVertexAttribArray(0);
        GL20.glVertexAttribPointer(0, 3, GL11.GL_FLOAT, false, 5 * Float.BYTES, 0L);
        GL20.glEnableVertexAttribArray(1);
        GL20.glVertexAttribPointer(1, 2, GL11.GL_FLOAT, false, 5 * Float.BYTES, 3L * Float.BYTES);
        GL15.glBindBuffer(GL15.GL_ARRAY_BUFFER, 0);
        GL30.glBindVertexArray(0);
        return vao;
    }

    private static int linkProgram(Path vshPath, Path fshPath, String[] attribs) throws IOException {
        int vs = compileShader(GL20.GL_VERTEX_SHADER, vshPath);
        int fs = compileShader(GL20.GL_FRAGMENT_SHADER, fshPath);
        int program = GL20.glCreateProgram();
        GL20.glAttachShader(program, vs);
        GL20.glAttachShader(program, fs);
        for (int i = 0; i < attribs.length; i++) {
            GL20.glBindAttribLocation(program, i, attribs[i]);
        }
        GL20.glLinkProgram(program);
        int linked = GL20.glGetProgrami(program, GL20.GL_LINK_STATUS);
        String log = GL20.glGetProgramInfoLog(program);
        GL20.glDeleteShader(vs);
        GL20.glDeleteShader(fs);
        check(linked == GL11.GL_TRUE, "Program link failed (" + vshPath.getFileName() + "): " + log);
        return program;
    }

    private static int compileShader(int type, Path path) throws IOException {
        String source = Files.readString(path);
        int shader = GL20.glCreateShader(type);
        GL20.glShaderSource(shader, source);
        GL20.glCompileShader(shader);
        int compiled = GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS);
        String log = GL20.glGetShaderInfoLog(shader);
        check(compiled == GL11.GL_TRUE, "Shader compile failed (" + path.getFileName() + "): " + log);
        return shader;
    }

    private static void validateProgramWithVao(int program, int vao) {
        GL30.glBindVertexArray(vao);
        GL20.glValidateProgram(program);
        int valid = GL20.glGetProgrami(program, GL20.GL_VALIDATE_STATUS);
        String log = GL20.glGetProgramInfoLog(program);
        GL30.glBindVertexArray(0);
        check(valid == GL11.GL_TRUE, "Program validation failed: " + log);
    }

    private static byte[] readPixelsRgba() {
        ByteBuffer buf = BufferUtils.createByteBuffer(WIDTH * HEIGHT * 4);
        GL11.glReadPixels(0, 0, WIDTH, HEIGHT, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, buf);
        byte[] arr = new byte[WIDTH * HEIGHT * 4];
        buf.get(arr);
        return arr;
    }

    private static void writeContactSheet(Path outFile, byte[]... panels) throws IOException {
        Files.createDirectories(outFile.getParent());
        BufferedImage img = new BufferedImage(WIDTH * panels.length, HEIGHT, BufferedImage.TYPE_INT_ARGB);
        for (int p = 0; p < panels.length; p++) {
            byte[] px = panels[p];
            for (int y = 0; y < HEIGHT; y++) {
                int imgY = HEIGHT - 1 - y;
                for (int x = 0; x < WIDTH; x++) {
                    int off = (y * WIDTH + x) * 4;
                    int r = pixelsByte(px[off]);
                    int g = pixelsByte(px[off + 1]);
                    int b = pixelsByte(px[off + 2]);
                    int argb = (0xFF << 24) | (r << 16) | (g << 8) | b;
                    img.setRGB(p * WIDTH + x, imgY, argb);
                }
            }
        }
        ImageIO.write(img, "png", outFile.toFile());
    }

    private static void setVec4(int program, String name, float x, float y, float z, float w) {
        int loc = GL20.glGetUniformLocation(program, name);
        if (loc >= 0) {
            GL20.glUniform4f(loc, x, y, z, w);
        }
    }

    private static void setMat4(int program, String name, float[] columnMajor16) {
        int loc = GL20.glGetUniformLocation(program, name);
        if (loc >= 0) {
            GL20.glUniformMatrix4fv(loc, false, columnMajor16);
        }
    }

    private static float[] createIdentityMatrix() {
        return new float[]{
                1, 0, 0, 0,
                0, 1, 0, 0,
                0, 0, 1, 0,
                0, 0, 0, 1
        };
    }

    private static float[] createOrthoGuiMatrix(float width, float height) {
        // Maps x in [0,width] -> [-1,+1], y in [0,height] -> [+1,-1]
        return new float[]{
                2.0F / width, 0.0F, 0.0F, 0.0F,
                0.0F, -2.0F / height, 0.0F, 0.0F,
                0.0F, 0.0F, -1.0F, 0.0F,
                -1.0F, 1.0F, 0.0F, 1.0F
        };
    }

    private static float[] createPerspectiveMatrix(float fovY, float aspect, float near, float far) {
        float f = 1.0F / (float) Math.tan(fovY * 0.5);
        return new float[]{
                f / aspect, 0.0F, 0.0F, 0.0F,
                0.0F, f, 0.0F, 0.0F,
                0.0F, 0.0F, (far + near) / (near - far), -1.0F,
                0.0F, 0.0F, (2.0F * far * near) / (near - far), 0.0F
        };
    }

    private static int channel(byte[] pixels, int x, int y, int ch) {
        return pixelsByte(pixels[(y * WIDTH + x) * 4 + ch]);
    }

    private static int luma(byte[] pixels, int x, int y) {
        int off = (y * WIDTH + x) * 4;
        return (pixelsByte(pixels[off]) + pixelsByte(pixels[off + 1]) + pixelsByte(pixels[off + 2])) / 3;
    }

    private static int pixelsByte(byte b) {
        return b & 0xFF;
    }

    private static float clamp01(float v) {
        return Math.max(0.0F, Math.min(1.0F, v));
    }

    private static void checkGlError(String label) {
        int err = GL11.glGetError();
        check(err == GL11.GL_NO_ERROR, "OpenGL error at " + label + ": 0x" + Integer.toHexString(err));
    }

    private static void check(boolean condition, String message) {
        if (!condition) {
            throw new AssertionError(message);
        }
    }
}
