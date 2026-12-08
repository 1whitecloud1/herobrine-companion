package com.whitecloud233.modid.herobrine_companion.echo;

import java.awt.image.BufferedImage;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import javax.imageio.ImageIO;
import org.lwjgl.BufferUtils;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.opengl.GL;
import static org.lwjgl.opengl.GL33C.*;

/** Compile and render both production shaders on a hidden OpenGL context. No game window is opened. */
public final class EchoBowShaderChecks {
    private static int vao, vbo, checks;
    private static final int SIZE = 256;
    public static void main(String[] args) throws Exception {
        if (!GLFW.glfwInit()) throw new AssertionError("GLFW initialization failed");
        GLFW.glfwWindowHint(GLFW.GLFW_VISIBLE, GLFW.GLFW_FALSE);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MAJOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_CONTEXT_VERSION_MINOR, 3);
        GLFW.glfwWindowHint(GLFW.GLFW_OPENGL_PROFILE, GLFW.GLFW_OPENGL_CORE_PROFILE);
        long window = GLFW.glfwCreateWindow(SIZE, SIZE, "Echo bow shader verification", 0, 0);
        if (window == 0) throw new AssertionError("Cannot create hidden GL context");
        try {
            GLFW.glfwMakeContextCurrent(window); GL.createCapabilities();
            vao = glGenVertexArrays(); vbo = glGenBuffers(); glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, vbo);
            glBufferData(GL_ARRAY_BUFFER, new float[]{-1,-1,0,0,0, -1,1,0,0,1, 1,1,0,1,1, -1,-1,0,0,0, 1,1,0,1,1, 1,-1,0,1,0}, GL_STATIC_DRAW);
            Path root = Path.of(args[0], "src/main/resources/assets/herobrine_companion/shaders/core");
            int wave = program(root, "echo_bow_wave"), trail = program(root, "echo_bow_trail");
            BufferedImage sheet = new BufferedImage(SIZE * 3, SIZE * 4, BufferedImage.TYPE_INT_ARGB);
            for (int kind = 0; kind < 3; kind++) for (int frame = 0; frame < 3; frame++) {
                float life = kind == 0 ? .45f : kind == 1 ? .6f : .95f;
                BufferedImage image = render(wave, life * new float[]{.15f, .4f, .72f}[frame], life, 0, kind, 2, false);
                check(pixels(image) > 50, "wave " + kind + " frame " + frame + " is visible");
                sheet.getGraphics().drawImage(image, frame * SIZE, kind * SIZE, null);
                check(pixels(render(wave, life, life, 0, kind, 2, false)) == 0, "expired wave is invisible");
                check(pixels(render(wave, 0, life, 0, kind, 1, false)) == 0, "unconfigured wave is invisible");
                check(pixels(render(wave, life * .4f, life, 0, kind, 2, true)) == 0, "wave respects foreground depth");
            }
            for (int generation = 0; generation < 3; generation++) {
                BufferedImage image = render(trail, .08f, .5f, generation, 6, 2, false);
                check(pixels(image) > 100, "continuous ribbon generation " + generation + " is visible");
                sheet.getGraphics().drawImage(image, generation * SIZE, 3 * SIZE, null);
            }
            check(pixels(render(trail, .5f, .5f, 0, 6, 2, false)) == 0, "expired ribbon is invisible");
            check(pixels(render(trail, .1f, .5f, 0, 6, 2, true)) == 0, "ribbon respects foreground depth");
            Path report = Path.of(args[0], "build/reports/echo-bow"); Files.createDirectories(report);
            ImageIO.write(sheet, "png", report.resolve("shader-sheet.png").toFile());
            glDeleteProgram(wave); glDeleteProgram(trail);
            System.out.println("EchoBowShaderChecks: " + checks + " checks passed on " + glGetString(GL_RENDERER));
        } finally {
            if (vbo != 0) glDeleteBuffers(vbo); if (vao != 0) glDeleteVertexArrays(vao);
            GLFW.glfwDestroyWindow(window); GLFW.glfwTerminate();
        }
    }
    private static int program(Path root, String name) throws Exception {
        int vertex = compile(GL_VERTEX_SHADER, Files.readString(root.resolve(name + ".vsh")));
        int fragment = compile(GL_FRAGMENT_SHADER, Files.readString(root.resolve(name + ".fsh")));
        int program = glCreateProgram(); glAttachShader(program, vertex); glAttachShader(program, fragment); glLinkProgram(program);
        check(glGetProgrami(program, GL_LINK_STATUS) == GL_TRUE, name + " links: " + glGetProgramInfoLog(program));
        glDeleteShader(vertex); glDeleteShader(fragment); return program;
    }
    private static int compile(int type, String source) {
        int shader = glCreateShader(type); glShaderSource(shader, source); glCompileShader(shader);
        check(glGetShaderi(shader, GL_COMPILE_STATUS) == GL_TRUE, "GLSL compiles: " + glGetShaderInfoLog(shader)); return shader;
    }
    private static BufferedImage render(int program, float age, float life, int generation, float kind, float configured, boolean occluded) {
        glViewport(0, 0, SIZE, SIZE); glClearColor(0, 0, 0, 0); glClearDepth(occluded ? .25 : 1);
        glEnable(GL_DEPTH_TEST); glDepthFunc(GL_LESS); glDepthMask(true); glDisable(GL_CULL_FACE); glDisable(GL_BLEND);
        glClear(GL_COLOR_BUFFER_BIT | GL_DEPTH_BUFFER_BIT); glUseProgram(program);
        float[] identity = {1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1};
        glUniformMatrix4fv(glGetUniformLocation(program, "ModelViewMat"), false, identity);
        glUniformMatrix4fv(glGetUniformLocation(program, "ProjMat"), false, identity);
        glUniform4f(glGetUniformLocation(program, "EchoParams"), age, life, generation, configured);
        glUniform4f(glGetUniformLocation(program, "EchoShape"), kind, 0, .1f, configured);
        glUniform1f(glGetUniformLocation(program, "EchoExtent"), .8f);
        glBindVertexArray(vao); glBindBuffer(GL_ARRAY_BUFFER, vbo);
        int position = glGetAttribLocation(program, "Position"), uv = glGetAttribLocation(program, "UV0");
        glEnableVertexAttribArray(position); glVertexAttribPointer(position, 3, GL_FLOAT, false, 20, 0);
        glEnableVertexAttribArray(uv); glVertexAttribPointer(uv, 2, GL_FLOAT, false, 20, 12);
        glDrawArrays(GL_TRIANGLES, 0, 6);
        ByteBuffer pixels = BufferUtils.createByteBuffer(SIZE * SIZE * 4); glReadPixels(0, 0, SIZE, SIZE, GL_RGBA, GL_UNSIGNED_BYTE, pixels);
        BufferedImage image = new BufferedImage(SIZE, SIZE, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) {
            int at = (y * SIZE + x) * 4;
            image.setRGB(x, SIZE - 1 - y, (pixels.get(at + 3) & 255) << 24 | (pixels.get(at) & 255) << 16 | (pixels.get(at + 1) & 255) << 8 | pixels.get(at + 2) & 255);
        }
        check(glGetError() == GL_NO_ERROR, "render has no OpenGL error"); return image;
    }
    private static int pixels(BufferedImage image) {
        int count = 0; for (int y = 0; y < SIZE; y++) for (int x = 0; x < SIZE; x++) if ((image.getRGB(x,y) >>> 24) != 0) count++; return count;
    }
    private static void check(boolean value, String message) { if (!value) throw new AssertionError(message); checks++; }
}
