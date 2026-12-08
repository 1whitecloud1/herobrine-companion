package com.whitecloud233.modid.herobrine_companion.client.desktop;

import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;

import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.lwjgl.opengl.GL33C.*;

public final class DesktopShaderChecks {
    private static int checks;
    private static final float[] IDENTITY = {1,0,0,0, 0,1,0,0, 0,0,1,0, 0,0,0,1};

    public static void main(String[] args) throws Exception {
        check(GLFW.glfwInit(), "GLFW initialization");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window = GLFW.glfwCreateWindow(128, 128, "Desktop shader verification", 0, 0);
        check(window != 0, "Hidden verification context");
        try {
            GLFW.glfwMakeContextCurrent(window);
            GL.createCapabilities();
            Path root = Path.of(args[0], "src/main/resources/assets/herobrine_companion/shaders/core");
            glViewport(0, 0, 128, 128);
            glDisable(GL_BLEND);
            glDisable(GL_DEPTH_TEST);
            glDisable(GL_DITHER);

            verifyDesktopHero(root);
            verifyEyeTrail(root);
            verifyComposite(root);
            verifyVfx(root);

            check(glGetError() == GL_NO_ERROR, "No GL errors");
            System.out.println("DesktopShaderChecks: " + checks + " checks passed on " + glGetString(GL_RENDERER));
        } finally {
            GLFW.glfwDestroyWindow(window);
            GLFW.glfwTerminate();
        }
    }

    private static void verifyDesktopHero(Path root) throws Exception {
        int program = linkProgram(root, "desktop_hero");
        int vao = glGenVertexArrays();
        int vbo = glGenBuffers();
        int texture = solidTexture(255, 0, 0, 128);
        try {
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, new float[]{
                    -1,-1,0, 0,0, 1,1,1,1,
                     1,-1,0, 1,0, 1,1,1,1,
                     1, 1,0, 1,1, 1,1,1,1,
                    -1,-1,0, 0,0, 1,1,1,1,
                     1, 1,0, 1,1, 1,1,1,1,
                    -1, 1,0, 0,1, 1,1,1,1
            }, GL_STATIC_DRAW);
            glUseProgram(program);
            bindAttrib(program, "Position", 3, 36, 0);
            bindAttrib(program, "UV0", 2, 36, 12);
            bindAttrib(program, "Color", 4, 36, 20);
            int norm = glGetAttribLocation(program, "Normal");
            if (norm >= 0) glVertexAttrib3f(norm, 0, 1, 0);

            setCommonMatrices(program);
            glUniform1i(glGetUniformLocation(program, "Sampler0"), 0);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, texture);

            clearCanvas();
            glUniform1f(glGetUniformLocation(program, "Emissive"), 1);
            glUniform4f(glGetUniformLocation(program, "GlitchParams"), 0, 0, 0, 0);
            glUniform4f(glGetUniformLocation(program, "RiftParams"), 0, 1, 0, 0);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] px = readPixel(64, 64);
            check(Math.abs(px[0] - 128) <= 1 && Math.abs(px[3] - 128) <= 1,
                    "Emissive output uses premultiplied alpha");

            uploadSolid(texture, 0, 0, 0, 0);
            clearCanvas();
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(64, 64)[3] == 0, "Transparent texels preserve the transparent canvas");

            uploadSolid(texture, 255, 255, 255, 255);
            clearCanvas();
            glUniform1f(glGetUniformLocation(program, "Emissive"), 0);
            glUniform4f(glGetUniformLocation(program, "GlitchParams"), 0.8F, 12.0F, 1.0F, 0.0F);
            glUniform4f(glGetUniformLocation(program, "RiftParams"), 0.0F, 1.0F, 0.0F, 0.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            px = readPixel(64, 64);
            check(px[3] == 255 && px[0] >= 235 && px[2] >= 250 && px[0] <= px[3] && px[1] <= px[3] && px[2] <= px[3],
                    "Desktop hero flash preserves opaque premultiplied silhouette");

            clearCanvas();
            glUniform4f(glGetUniformLocation(program, "GlitchParams"), 0, 0, 0, 0);
            glUniform4f(glGetUniformLocation(program, "RiftParams"), 0.95F, 1.0F, 0.0F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(64, 64)[3] == 0, "Desktop hero RiftParams horizontal stride clips past fissure edge");
        } finally {
            glDeleteTextures(texture);
            glDeleteBuffers(vbo);
            glDeleteVertexArrays(vao);
            glDeleteProgram(program);
        }
    }

    private static void verifyEyeTrail(Path root) throws Exception {
        int program = linkProgram(root, "desktop_eye_trail");
        QuadMesh quad = createPosUvQuad(program);
        int prevTex = solidTexture(0, 0, 0, 0);
        int eyeTex = solidTexture(255, 255, 255, 255);
        try {
            glUseProgram(program);
            setCommonMatrices(program);
            bindSamplers(program, prevTex, eyeTex, 0);
            glUniform4f(glGetUniformLocation(program, "TrailParams"), 0.80F, 1.0F, 1.0F / 128F, 0F);
            glUniform4f(glGetUniformLocation(program, "TrailStride"), 0F, 1F, 0F, 0F);

            clearCanvas();
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] center = readPixel(64, 64);
            check(center[3] >= 250 && center[0] <= center[3] && center[2] <= center[3],
                    "Eye trail injects active luminous eyes");
            check(readPixel(0, 0)[3] == 0 && readPixel(127, 127)[3] == 0,
                    "Eye trail clears 1px outer canvas safety margin");

            uploadSolid(prevTex, 200, 220, 240, 255);
            uploadSolid(eyeTex, 0, 0, 0, 0);
            clearCanvas();
            glUniform4f(glGetUniformLocation(program, "TrailParams"), 0.75F, 0.0F, 1.0F / 128F, 0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] decayed = readPixel(64, 64);
            check(decayed[3] > 140 && decayed[3] < 210 && decayed[0] <= decayed[3],
                    "Eye trail decays smoothly via 5-tap phosphor persistence");
        } finally {
            glDeleteTextures(prevTex);
            glDeleteTextures(eyeTex);
            quad.delete();
            glDeleteProgram(program);
        }
    }

    private static void verifyComposite(Path root) throws Exception {
        int program = linkProgram(root, "desktop_composite");
        QuadMesh quad = createPosUvQuad(program);
        int bodyTex = solidTexture(128, 64, 32, 255);
        int eyeTex = solidTexture(0, 0, 0, 0);
        int trailTex = solidTexture(0, 0, 0, 0);
        try {
            glUseProgram(program);
            setCommonMatrices(program);
            bindSamplers(program, bodyTex, eyeTex, trailTex);

            clearCanvas();
            setCompositeUniforms(program, 0, 0, 0, 0,  0, 1, 0, 0,  0, 0, 0);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] px = readPixel(64, 64);
            check(Math.abs(px[0] - 128) <= 2 && Math.abs(px[1] - 64) <= 2 && px[3] == 255,
                    "Composite preserves base avatar color");
            check(readPixel(0, 0)[3] == 0 && readPixel(127, 127)[3] == 0,
                    "Composite enforces transparent outer margin");

            uploadSolid(bodyTex, 0, 0, 0, 0);
            uploadSolid(eyeTex, 255, 255, 255, 255);
            glUniform4f(glGetUniformLocation(program, "BodyFxParams"), 0, .8F, 0, .92F);
            clearCanvas();
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] dim = readPixel(64, 64);
            check(dim[3] > 25 && dim[3] < 65 && dim[0] <= dim[3], "Eye dim attenuates the luminous sample and its halo with premultiplied alpha");
            uploadSolid(eyeTex, 0, 0, 0, 0);
            uploadSolid(bodyTex, 128, 64, 32, 255);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(Math.abs(readPixel(64, 64)[0] - 128) <= 2, "Eye dim never darkens the body texture");

            uploadSolid(bodyTex, 200, 200, 200, 255);
            uploadSolid(eyeTex, 255, 255, 255, 255);
            clearCanvas();
            setCompositeUniforms(program, 0, 0, 0, 0,  0, 1, 0, 0,  0.98F, 0.85F, 0.4F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] eyesOnly = readPixel(64, 64);
            check(eyesOnly[3] == 255 && eyesOnly[0] == 255 && eyesOnly[1] == 255 && eyesOnly[2] == 255,
                    "Gaze Blink keeps luminous white eyes crisp during body dissolve");

            uploadSolid(eyeTex, 0, 0, 0, 0);
            clearCanvas();
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] dissolved = readPixel(64, 64);
            check(dissolved[3] < 80, "Gaze Blink dissolves body into translucent spectral shadow");
            verifyPremultGrid(128, 128, 16);

            uploadSolid(bodyTex, 120, 80, 60, 200);
            clearCanvas();
            setCompositeUniforms(program, 0.9F, 17.5F, 0.8F, 1.5F,  0, 1, 0, 0,  0, 0, 0);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            verifyPremultGrid(128, 128, 16);

            clearCanvas();
            setCompositeUniforms(program, 0, 0, 0, 0,  0.95F, 1.0F, 0.9F, 1.0F,  0, 0, 0);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(104, 64)[3] == 0, "Composite Rift-Step horizon clip hides exited side cleanly");

            clearCanvas();
            setCompositeUniforms(program, 0, 0, 0, 0,  1.0F, 1.0F, 0.0F, 2.0F,  0, 0, 0);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(64, 64)[3] == 0, "Composite Rift-Step gap phase leaves zero silhouette alpha");
        } finally {
            glDeleteTextures(bodyTex);
            glDeleteTextures(eyeTex);
            glDeleteTextures(trailTex);
            quad.delete();
            glDeleteProgram(program);
        }
    }

    private static void verifyVfx(Path root) throws Exception {
        int program = linkProgram(root, "desktop_vfx");
        int vao = glGenVertexArrays();
        int vbo = glGenBuffers();
        int holoTex = solidTexture(200, 235, 255, 255);
        try {
            glBindVertexArray(vao);
            glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glUseProgram(program);
            setCommonMatrices(program);
            glUniform1i(glGetUniformLocation(program, "Sampler0"), 0);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, holoTex);

            int stateLoc = glGetUniformLocation(program, "VfxState");

            // Mode 0: Dimensional Rift Tear
            uploadColorQuad(program, 0.62F, 0.20F, 1.0F, 1.0F);
            clearCanvas();
            glUniform4f(stateLoc, 0F, 1.2F, 0F, 0.85F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] riftCenter = readPixel(64, 64);
            int minVoidRed = 255;
            for (int x = 44; x <= 84; x++) {
                int[] sample = readPixel(x, 64);
                if (sample[3] > 200) minVoidRed = Math.min(minVoidRed, sample[0]);
            }
            check(riftCenter[3] > 180 && minVoidRed < 25 && readPixel(0, 0)[3] == 0,
                    "VFX mode 0 renders opaque void rift core inside safe canvas bounds");
            verifyPremultGrid(128, 128, 16);

            // Mode 1: Hologram Panel + Dismiss Wipe
            uploadColorQuad(program, 1F, 1F, 1F, 0.95F);
            clearCanvas();
            glUniform4f(stateLoc, 1F, 1.0F, 0.0F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] holoCenter = readPixel(64, 64);
            check(holoCenter[3] > 100 && holoCenter[2] >= holoCenter[0] && readPixel(0, 0)[3] == 0,
                    "VFX mode 1 renders Klein Blue / Void Violet hologram panel");
            verifyPremultGrid(128, 128, 16);

            clearCanvas();
            glUniform4f(stateLoc, 1F, 1.0F, 1.0F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(64, 64)[3] == 0, "VFX mode 1 dismiss wipe dissolves panel cleanly");

            // Mode 2: Spiderweb Glass Cracks (bloomed vs healed)
            uploadColorQuad(program, 0.35F, 0.90F, 0.50F, 1.0F);
            clearCanvas();
            glUniform4f(stateLoc, 2F, 1.0F, 0.20F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] crackCore = readPixel(64, 64);
            check(crackCore[3] > 150 && readPixel(0, 0)[3] == 0,
                    "VFX mode 2 draws glowing glass crack segment while alive");
            clearCanvas();
            glUniform4f(stateLoc, 2F, 2.0F, 0.98F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            check(readPixel(64, 64)[3] == 0, "VFX mode 2 heals cracks tip-to-root like a closing circuit");

            // Mode 3: Pale Cyan-White Electric Arcs
            uploadColorQuad(program, 1.0F, 0.2F, 0.3F, 1.0F);
            clearCanvas();
            glUniform4f(stateLoc, 3F, 0.5F, 0.0F, 0.9F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int maxArcAlpha = 0;
            for (int y = 50; y <= 78; y++) maxArcAlpha = Math.max(maxArcAlpha, readPixel(64, y)[3]);
            check(maxArcAlpha > 140 && readPixel(64, 8)[3] < 20 && readPixel(0, 0)[3] == 0,
                    "VFX mode 3 draws concentrated electric arc filament without outer bleed");
            verifyPremultGrid(128, 128, 16);

            // Mode 4: Obsidian/End-Gateway Pocket Cube Face
            uploadColorQuad(program, 1.0F, 1.0F, 1.0F, 1.0F);
            clearCanvas();
            glUniform4f(stateLoc, 4F, 1.0F, 0.5F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] cubeCenter = readPixel(64, 64);
            int[] cubeEdge = readPixel(124, 64);
            check(cubeCenter[3] > 210 && (cubeEdge[0] + cubeEdge[2]) > (cubeCenter[0] + cubeCenter[2])
                            && readPixel(0, 0)[3] == 0,
                    "VFX mode 4 renders obsidian cube face with glowing violet gateway border");

            // Mode 5: Voxel / Mote Sparks (circular mote at progress<0.5, voxel shard at progress>=0.5)
            uploadColorQuad(program, 0.70F, 0.35F, 1.0F, 1.0F);
            clearCanvas();
            glUniform4f(stateLoc, 5F, 0.0F, 0.2F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] sparkCenter = readPixel(64, 64);
            check(sparkCenter[3] > 180 && readPixel(8, 8)[3] == 0 && readPixel(0, 0)[3] == 0,
                    "VFX mode 5 draws bounded premultiplied circular shimmer motes");

            clearCanvas();
            glUniform4f(stateLoc, 5F, 0.0F, 0.8F, 1.0F);
            glDrawArrays(GL_TRIANGLES, 0, 6);
            int[] shardCenter = readPixel(64, 64);
            check(shardCenter[3] > 180 && readPixel(1, 1)[3] < 10 && readPixel(0, 0)[3] == 0,
                    "VFX mode 5 draws bounded premultiplied voxel shards");
            verifyPremultGrid(128, 128, 16);
        } finally {
            glDeleteTextures(holoTex);
            glDeleteBuffers(vbo);
            glDeleteVertexArrays(vao);
            glDeleteProgram(program);
        }
    }

    private static void verifyPremultGrid(int width, int height, int step) {
        for (int y = 0; y < height; y += step) {
            for (int x = 0; x < width; x += step) {
                int[] px = readPixel(x, y);
                if (px[0] > px[3] || px[1] > px[3] || px[2] > px[3]) {
                    throw new AssertionError("Premultiplied invariant violated at (" + x + "," + y + "): "
                            + px[0] + "," + px[1] + "," + px[2] + "," + px[3]);
                }
            }
        }
        checks++;
    }

    private static int linkProgram(Path root, String name) throws Exception {
        int vertex = shader(GL_VERTEX_SHADER, Files.readString(root.resolve(name + ".vsh")));
        int fragment = shader(GL_FRAGMENT_SHADER, Files.readString(root.resolve(name + ".fsh")));
        int program = glCreateProgram();
        glAttachShader(program, vertex);
        glAttachShader(program, fragment);
        glLinkProgram(program);
        check(glGetProgrami(program, GL_LINK_STATUS) == GL_TRUE, name + " links: " + glGetProgramInfoLog(program));
        glDeleteShader(vertex);
        glDeleteShader(fragment);
        return program;
    }

    private static void uploadColorQuad(int program, float r, float g, float b, float a) {
        glBufferData(GL_ARRAY_BUFFER, new float[]{
                -1,-1,0, 0,0, r,g,b,a,
                 1,-1,0, 1,0, r,g,b,a,
                 1, 1,0, 1,1, r,g,b,a,
                -1,-1,0, 0,0, r,g,b,a,
                 1, 1,0, 1,1, r,g,b,a,
                -1, 1,0, 0,1, r,g,b,a
        }, GL_DYNAMIC_DRAW);
        bindAttrib(program, "Position", 3, 36, 0);
        bindAttrib(program, "UV0", 2, 36, 12);
        bindAttrib(program, "Color", 4, 36, 20);
    }

    private record QuadMesh(int vao, int vbo) {
        void delete() { glDeleteBuffers(vbo); glDeleteVertexArrays(vao); }
    }

    private static QuadMesh createPosUvQuad(int program) {
        int vao = glGenVertexArrays();
        int vbo = glGenBuffers();
        glBindVertexArray(vao);
        glBindBuffer(GL_ARRAY_BUFFER, vbo);
        glBufferData(GL_ARRAY_BUFFER, new float[]{
                -1,-1,0, 0,0,
                 1,-1,0, 1,0,
                 1, 1,0, 1,1,
                -1,-1,0, 0,0,
                 1, 1,0, 1,1,
                -1, 1,0, 0,1
        }, GL_STATIC_DRAW);
        bindAttrib(program, "Position", 3, 20, 0);
        bindAttrib(program, "UV0", 2, 20, 12);
        return new QuadMesh(vao, vbo);
    }

    private static void bindAttrib(int program, String name, int size, int stride, long offset) {
        int loc = glGetAttribLocation(program, name);
        if (loc >= 0) {
            glEnableVertexAttribArray(loc);
            glVertexAttribPointer(loc, size, GL_FLOAT, false, stride, offset);
        }
    }

    private static void setCommonMatrices(int program) {
        int mv = glGetUniformLocation(program, "ModelViewMat");
        if (mv >= 0) glUniformMatrix4fv(mv, false, IDENTITY);
        int pm = glGetUniformLocation(program, "ProjMat");
        if (pm >= 0) glUniformMatrix4fv(pm, false, IDENTITY);
    }

    private static void bindSamplers(int program, int t0, int t1, int t2) {
        int s0 = glGetUniformLocation(program, "Sampler0");
        if (s0 >= 0) {
            glUniform1i(s0, 0);
            glActiveTexture(GL_TEXTURE0);
            glBindTexture(GL_TEXTURE_2D, t0);
        }
        int s1 = glGetUniformLocation(program, "Sampler1");
        if (s1 >= 0 && t1 != 0) {
            glUniform1i(s1, 1);
            glActiveTexture(GL_TEXTURE1);
            glBindTexture(GL_TEXTURE_2D, t1);
        }
        int s2 = glGetUniformLocation(program, "Sampler2");
        if (s2 >= 0 && t2 != 0) {
            glUniform1i(s2, 2);
            glActiveTexture(GL_TEXTURE2);
            glBindTexture(GL_TEXTURE_2D, t2);
        }
    }

    private static void setCompositeUniforms(int program, float gx, float gy, float gz, float gw,
                                             float rx, float ry, float rz, float rw,
                                             float bx, float by, float bz) {
        glUniform4f(glGetUniformLocation(program, "GlitchParams"), gx, gy, gz, gw);
        glUniform4f(glGetUniformLocation(program, "RiftParams"), rx, ry, rz, rw);
        glUniform4f(glGetUniformLocation(program, "BodyFxParams"), bx, by, bz, 0F);
    }

    private static int solidTexture(int r, int g, int b, int a) {
        int tex = glGenTextures();
        glActiveTexture(GL_TEXTURE7);
        glBindTexture(GL_TEXTURE_2D, tex);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MIN_FILTER, GL_NEAREST);
        glTexParameteri(GL_TEXTURE_2D, GL_TEXTURE_MAG_FILTER, GL_NEAREST);
        uploadSolid(tex, r, g, b, a);
        return tex;
    }

    private static void uploadSolid(int tex, int r, int g, int b, int a) {
        // Upload on scratch texture unit so Sampler0..Sampler2 bindings remain intact.
        glActiveTexture(GL_TEXTURE7);
        glBindTexture(GL_TEXTURE_2D, tex);
        ByteBuffer px = BufferUtils.createByteBuffer(4);
        px.put(new byte[]{(byte) r, (byte) g, (byte) b, (byte) a}).flip();
        glTexImage2D(GL_TEXTURE_2D, 0, GL_RGBA8, 1, 1, 0, GL_RGBA, GL_UNSIGNED_BYTE, px);
        glBindTexture(GL_TEXTURE_2D, 0);
        glActiveTexture(GL_TEXTURE0);
    }

    private static void clearCanvas() {
        glClearColor(0, 0, 0, 0);
        glClear(GL_COLOR_BUFFER_BIT);
    }

    private static int[] readPixel(int x, int y) {
        ByteBuffer out = BufferUtils.createByteBuffer(4);
        glReadPixels(x, y, 1, 1, GL_RGBA, GL_UNSIGNED_BYTE, out);
        return new int[]{out.get(0) & 255, out.get(1) & 255, out.get(2) & 255, out.get(3) & 255};
    }

    private static int shader(int kind, String source) {
        int shader = glCreateShader(kind);
        glShaderSource(shader, source); glCompileShader(shader);
        check(glGetShaderi(shader, GL_COMPILE_STATUS) == GL_TRUE, "Shader compiles: " + glGetShaderInfoLog(shader));
        return shader;
    }

    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
