import com.jogamp.common.nio.Buffers;
import com.jogamp.opengl.GL;
import com.jogamp.opengl.GL2ES2;
import com.jogamp.opengl.GL2ES3;
import com.jogamp.opengl.GL2GL3;
import com.jogamp.opengl.GL3;
import com.jogamp.opengl.GLException;

import java.nio.IntBuffer;

/**
 * Draws an {@link HdFrame} with OpenGL 3.3, which all but very old graphics cards and systems have (macOS
 * stops at 4.1).
 *
 * <p>The game world is drawn first, at the resolution of the screen rather than of the game, with
 * smoothed edges and textures. There is no depth buffer: like the original engine, triangles are simply
 * drawn from far to near, in the order {@link HdScene} has them. Then the client's 2D picture is laid
 * over it, scaled to the window.
 *
 * <p>Every method must be called with the same OpenGL context current.
 */
final class HdRenderer {

    /**
     * Samples per pixel for smoothing the edges of triangles, if the graphics card can do that many.
     */
    private static final int SAMPLES = 4;
    private static final int TEXTURE_SIZE = 128;
    private static final int TEXTURE_COUNT = 50;

    private static final String SCENE_VERTEX_SHADER = """
        #version 330 core
        layout(location = 0) in vec3 position; // from the camera: east, down, north
        layout(location = 1) in vec3 textured;
        layout(location = 2) in float lightness;
        layout(location = 3) in uint material;
        uniform vec4 turn;     // sine and cosine of the camera's pitch, then of its yaw
        uniform vec4 lens;     // size and middle of the picture
        out vec3 uvq;
        centroid out float light;
        flat out uint kind;

        void main() {
            float right = (position.z * turn.z) + (position.x * turn.w);
            float ahead = (position.z * turn.w) - (position.x * turn.z);
            float down = (position.y * turn.y) - (ahead * turn.x);
            float depth = (position.y * turn.x) + (ahead * turn.y);
            // Anything nearer than 50 is cut off, as in the original engine: -w <= z becomes depth >= 50.
            gl_Position = vec4((right * lens.x) + (depth * lens.z), (depth * lens.w) - (down * lens.y), depth - 100.0, depth);
            uvq = textured;
            light = lightness;
            kind = material;
        }
        """;

    private static final String SCENE_FRAGMENT_SHADER = """
        #version 330 core
        in vec3 uvq;
        centroid in float light;
        flat in uint kind;
        uniform sampler2D palette; // 128 levels of lightness across, hue and saturation down
        uniform sampler2DArray textures;
        out vec4 color; // already multiplied by its opacity

        void main() {
            vec2 uv = uvq.xy / uvq.z;
            vec2 acrossX = dFdx(uv);
            vec2 acrossY = dFdy(uv);

            if ((kind & 0x80000000u) != 0u) {
                // The original has eight shades: full, 7/8, 3/4 and 5/8, then the same halved. This is
                // the smooth line through the middle of those steps.
                float shade = clamp(light - 7.5, 0.0, 127.0);
                float bright = (shade < 64.0) ? (1.0 - (shade / 128.0)) : (0.5 - ((shade - 64.0) / 256.0));
                vec4 texel = textureGrad(textures, vec3(uv, float((kind >> 8u) & 63u)), acrossX, acrossY);
                // Making those shades, the original rounds red and green down further than blue, which
                // gives its textures a slight blue tint. This is how much it takes off on average.
                vec3 tint = vec3(6.0, 6.0, 0.5) / 255.0;
                color = vec4(max((texel.rgb - (tint * texel.a)) * bright, 0.0), texel.a);
            } else {
                float level = clamp(light, 0.0, 127.0);
                int low = int(level);
                int row = int((kind >> 16u) & 511u);
                vec3 darker = texelFetch(palette, ivec2(low, row), 0).rgb;
                vec3 lighter = texelFetch(palette, ivec2(min(low + 1, 127), row), 0).rgb;
                float opacity = 1.0 - (float(kind & 255u) / 256.0);
                color = vec4(mix(darker, lighter, level - float(low)) * opacity, opacity);
            }
        }
        """;

    private static final String SCREEN_VERTEX_SHADER = """
        #version 330 core
        void main() {
            // One triangle that covers the whole viewport.
            gl_Position = vec4((gl_VertexID == 1) ? 3.0 : -1.0, (gl_VertexID == 2) ? 3.0 : -1.0, 0.0, 1.0);
        }
        """;

    private static final String SCREEN_FRAGMENT_SHADER = """
        #version 330 core
        uniform sampler2D picture; // the 2D picture; its alpha is how much of the world shows through
        uniform sampler2D world;
        uniform vec4 place;        // where the 2D picture is in the window: left, bottom, scale across, scale up
        uniform ivec2 worldCorner; // the bottom left pixel of the world in the window
        out vec4 color;

        void main() {
            vec2 size = vec2(textureSize(picture, 0));
            vec2 scale = place.zw;
            vec2 at = (gl_FragCoord.xy - place.xy) / scale;
            at.y = size.y - at.y;
            // Pixels keep their shape at any window size: only a screen pixel that lies across the
            // border of two game pixels gets a mix of both. At 1x, 2x, 3x... none does.
            vec2 middle = floor(at - 0.5) + 0.5;
            vec2 between = clamp((((at - middle) - 0.5) * scale) + 0.5, 0.0, 1.0);
            vec4 over = texture(picture, (middle + between) / size);
            ivec2 pixel = clamp(ivec2(gl_FragCoord.xy) - worldCorner, ivec2(0), textureSize(world, 0) - 1);
            color = vec4(over.rgb + (texelFetch(world, pixel, 0).rgb * over.a), 1.0);
        }
        """;

    private final int sceneProgram;
    private final int turnUniform;
    private final int lensUniform;
    private final int screenProgram;
    private final int placeUniform;
    private final int worldCornerUniform;

    private final int sceneVertexArray;
    private final int emptyVertexArray;
    private final int vertexBuffer;

    private final int paletteTexture;
    private final int modelTextures;
    private final int pictureTexture;
    /**
     * The size of {@link #pictureTexture}, or 0 before the first frame.
     */
    private int pictureWidth;
    private int pictureHeight;
    private int paletteVersion = -1;

    /**
     * The world is drawn into a buffer with several samples per pixel, which is then averaged into
     * {@link #worldTexture}.
     */
    private final int sampledFramebuffer;
    private final int sampledBuffer;
    private final int worldFramebuffer;
    private final int worldTexture;
    private int worldWidth;
    private int worldHeight;
    private final int samples;

    /**
     * Memory outside the Java heap, where OpenGL can read it.
     */
    private IntBuffer transfer = Buffers.newDirectIntBuffer(1 << 18);

    /**
     * @throws GLException if the graphics card cannot run it.
     */
    HdRenderer(GL3 gl) {
        sceneProgram = link(gl, SCENE_VERTEX_SHADER, SCENE_FRAGMENT_SHADER);
        turnUniform = gl.glGetUniformLocation(sceneProgram, "turn");
        lensUniform = gl.glGetUniformLocation(sceneProgram, "lens");
        screenProgram = link(gl, SCREEN_VERTEX_SHADER, SCREEN_FRAGMENT_SHADER);
        placeUniform = gl.glGetUniformLocation(screenProgram, "place");
        worldCornerUniform = gl.glGetUniformLocation(screenProgram, "worldCorner");

        gl.glUseProgram(sceneProgram);
        gl.glUniform1i(gl.glGetUniformLocation(sceneProgram, "palette"), 0);
        gl.glUniform1i(gl.glGetUniformLocation(sceneProgram, "textures"), 1);
        gl.glUseProgram(screenProgram);
        gl.glUniform1i(gl.glGetUniformLocation(screenProgram, "picture"), 0);
        gl.glUniform1i(gl.glGetUniformLocation(screenProgram, "world"), 1);

        int[] names = new int[4];
        gl.glGenVertexArrays(2, names, 0);
        sceneVertexArray = names[0];
        emptyVertexArray = names[1];
        gl.glGenBuffers(1, names, 0);
        vertexBuffer = names[0];

        gl.glBindVertexArray(sceneVertexArray);
        gl.glBindBuffer(GL.GL_ARRAY_BUFFER, vertexBuffer);
        int stride = HdScene.CORNER_SIZE * Integer.BYTES;
        gl.glVertexAttribPointer(0, 3, GL.GL_FLOAT, false, stride, 0L);
        gl.glVertexAttribPointer(1, 3, GL.GL_FLOAT, false, stride, 12L);
        gl.glVertexAttribPointer(2, 1, GL.GL_FLOAT, false, stride, 24L);
        gl.glVertexAttribIPointer(3, 1, GL.GL_UNSIGNED_INT, stride, 28L);
        for (int attribute = 0; attribute < 4; attribute++) {
            gl.glEnableVertexAttribArray(attribute);
        }
        gl.glBindVertexArray(0);

        gl.glGenTextures(4, names, 0);
        paletteTexture = names[0];
        modelTextures = names[1];
        pictureTexture = names[2];
        worldTexture = names[3];

        gl.glBindTexture(GL.GL_TEXTURE_2D, paletteTexture);
        setFilter(gl, GL.GL_TEXTURE_2D, GL.GL_NEAREST, GL.GL_NEAREST, GL.GL_CLAMP_TO_EDGE);
        gl.glBindTexture(GL.GL_TEXTURE_2D, worldTexture);
        setFilter(gl, GL.GL_TEXTURE_2D, GL.GL_NEAREST, GL.GL_NEAREST, GL.GL_CLAMP_TO_EDGE);
        gl.glBindTexture(GL.GL_TEXTURE_2D, pictureTexture);
        setFilter(gl, GL.GL_TEXTURE_2D, GL.GL_LINEAR, GL.GL_LINEAR, GL.GL_CLAMP_TO_EDGE);
        gl.glBindTexture(GL2ES3.GL_TEXTURE_2D_ARRAY, modelTextures);
        // Textures repeat downwards only, as in Draw3D.
        setFilter(gl, GL2ES3.GL_TEXTURE_2D_ARRAY, GL.GL_LINEAR_MIPMAP_LINEAR, GL.GL_LINEAR, GL.GL_CLAMP_TO_EDGE);
        gl.glTexParameteri(GL2ES3.GL_TEXTURE_2D_ARRAY, GL.GL_TEXTURE_WRAP_T, GL.GL_REPEAT);
        if (gl.isExtensionAvailable("GL_EXT_texture_filter_anisotropic")) {
            // Keeps textures sharp when seen from the side, such as roads and floors.
            float[] most = new float[1];
            gl.glGetFloatv(GL.GL_MAX_TEXTURE_MAX_ANISOTROPY_EXT, most, 0);
            gl.glTexParameterf(GL2ES3.GL_TEXTURE_2D_ARRAY, GL.GL_TEXTURE_MAX_ANISOTROPY_EXT, Math.min(16f, most[0]));
        }

        int[] most = new int[1];
        gl.glGetIntegerv(GL.GL_MAX_SAMPLES, most, 0);
        samples = Math.min(SAMPLES, most[0]);
        gl.glGenFramebuffers(2, names, 0);
        sampledFramebuffer = names[0];
        worldFramebuffer = names[1];
        gl.glGenRenderbuffers(1, names, 0);
        sampledBuffer = names[0];
        resizeWorld(gl, 1, 1);
    }

    /**
     * Draws a frame.
     *
     * @param target the framebuffer to draw to.
     * @param width  its width in pixels.
     * @param height its height in pixels.
     */
    void draw(GL3 gl, HdFrame frame, int target, int width, int height) {
        ScreenFit fit = ScreenFit.of(frame.width, frame.height, width, height);
        float scaleX = (float) fit.width() / frame.width;
        float scaleY = (float) fit.height() / frame.height;
        int fitBottom = height - fit.y() - fit.height();
        HdScene scene;
        int left = 0;
        int bottom = 0;
        float exactLeft;
        float exactBottom;
        float exactWidth;
        float exactHeight;

        // Other threads can go on drawing the next frame as soon as this one is copied.
        synchronized (frame) {
            loadPicture(gl, frame);
            scene = frame.scene();
            exactLeft = fit.x() + (frame.sceneX() * scaleX);
            exactBottom = fitBottom + ((frame.height - frame.sceneY() - frame.sceneHeight()) * scaleY);
            exactWidth = frame.sceneWidth() * scaleX;
            exactHeight = frame.sceneHeight() * scaleY;
        }

        gl.glDisable(GL.GL_DEPTH_TEST);
        gl.glDisable(GL.GL_CULL_FACE);
        gl.glDisable(GL.GL_SCISSOR_TEST);

        if (scene != null) {
            // The part of the window the world covers, in window pixels from the bottom left. At most
            // window sizes it does not start or end exactly between two pixels, so take the whole ones
            // around it.
            left = (int) Math.floor(exactLeft);
            bottom = (int) Math.floor(exactBottom);
            int across = Math.max(1, (int) Math.ceil(exactLeft + exactWidth) - left);
            int up = Math.max(1, (int) Math.ceil(exactBottom + exactHeight) - bottom);
            resizeWorld(gl, across, up);
            loadPalette(gl);
            // The software renderer gives a pixel the colour of the world at its top right corner, and
            // OpenGL at its middle. Moving everything by half a pixel of the game puts it in the same place.
            float middleX = (exactLeft - left) + ((exactWidth - scaleX) / 2f);
            float middleY = (exactBottom - bottom) + ((exactHeight - scaleY) / 2f);
            // At a distance of 512 one unit of the world is one pixel of the game.
            drawScene(gl, scene,
                (512f * scaleX * 2f) / across,
                (512f * scaleY * 2f) / up,
                ((middleX * 2f) / across) - 1f,
                ((middleY * 2f) / up) - 1f);
        }

        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, target);
        gl.glViewport(0, 0, width, height);
        gl.glClearColor(0f, 0f, 0f, 1f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT);

        gl.glViewport(fit.x(), fitBottom, fit.width(), fit.height());
        gl.glDisable(GL.GL_BLEND);
        gl.glUseProgram(screenProgram);
        gl.glUniform4f(placeUniform, fit.x(), fitBottom, scaleX, scaleY);
        gl.glUniform2i(worldCornerUniform, left, bottom);
        bindTexture(gl, 0, GL.GL_TEXTURE_2D, pictureTexture);
        bindTexture(gl, 1, GL.GL_TEXTURE_2D, worldTexture);
        gl.glBindVertexArray(emptyVertexArray);
        gl.glDrawArrays(GL.GL_TRIANGLES, 0, 3);
        gl.glBindVertexArray(0);
    }

    private void drawScene(GL3 gl, HdScene scene, float zoomX, float zoomY, float middleX, float middleY) {
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, sampledFramebuffer);
        gl.glViewport(0, 0, worldWidth, worldHeight);
        gl.glClearColor(0f, 0f, 0f, 1f);
        gl.glClear(GL.GL_COLOR_BUFFER_BIT);

        int corners = scene.cornerCount();
        if (corners > 0) {
            int size = corners * HdScene.CORNER_SIZE;
            IntBuffer transfer = transfer(size);
            transfer.put(scene.data(), 0, size).flip();
            gl.glBindBuffer(GL.GL_ARRAY_BUFFER, vertexBuffer);
            gl.glBufferData(GL.GL_ARRAY_BUFFER, (long) size * Integer.BYTES, transfer, GL2ES2.GL_STREAM_DRAW);

            double pitch = scene.pitch * (Math.PI / 1024);
            double yaw = scene.yaw * (Math.PI / 1024);
            gl.glUseProgram(sceneProgram);
            gl.glUniform4f(turnUniform, (float) Math.sin(pitch), (float) Math.cos(pitch), (float) Math.sin(yaw), (float) Math.cos(yaw));
            gl.glUniform4f(lensUniform, zoomX, zoomY, middleX, middleY);
            bindTexture(gl, 0, GL.GL_TEXTURE_2D, paletteTexture);
            bindTexture(gl, 1, GL2ES3.GL_TEXTURE_2D_ARRAY, modelTextures);
            gl.glEnable(GL.GL_BLEND);
            gl.glBlendFunc(GL.GL_ONE, GL.GL_ONE_MINUS_SRC_ALPHA);
            gl.glBindVertexArray(sceneVertexArray);
            gl.glDrawArrays(GL.GL_TRIANGLES, 0, corners);
        }

        gl.glBindFramebuffer(GL2ES3.GL_READ_FRAMEBUFFER, sampledFramebuffer);
        gl.glBindFramebuffer(GL2ES3.GL_DRAW_FRAMEBUFFER, worldFramebuffer);
        gl.glBlitFramebuffer(0, 0, worldWidth, worldHeight, 0, 0, worldWidth, worldHeight, GL.GL_COLOR_BUFFER_BIT, GL.GL_NEAREST);
    }

    private void resizeWorld(GL3 gl, int width, int height) {
        if ((width == worldWidth) && (height == worldHeight)) {
            return;
        }
        worldWidth = width;
        worldHeight = height;

        gl.glBindRenderbuffer(GL.GL_RENDERBUFFER, sampledBuffer);
        gl.glRenderbufferStorageMultisample(GL.GL_RENDERBUFFER, samples, GL.GL_RGBA8, width, height);
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, sampledFramebuffer);
        gl.glFramebufferRenderbuffer(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_RENDERBUFFER, sampledBuffer);
        checkFramebuffer(gl);

        bindTexture(gl, 0, GL.GL_TEXTURE_2D, worldTexture);
        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA8, width, height, 0, GL.GL_RGBA, GL.GL_UNSIGNED_BYTE, null);
        gl.glBindFramebuffer(GL.GL_FRAMEBUFFER, worldFramebuffer);
        gl.glFramebufferTexture2D(GL.GL_FRAMEBUFFER, GL.GL_COLOR_ATTACHMENT0, GL.GL_TEXTURE_2D, worldTexture, 0);
        checkFramebuffer(gl);
    }

    private static void checkFramebuffer(GL3 gl) {
        int status = gl.glCheckFramebufferStatus(GL.GL_FRAMEBUFFER);
        if (status != GL.GL_FRAMEBUFFER_COMPLETE) {
            throw new GLException("Framebuffer not usable: 0x" + Integer.toHexString(status));
        }
    }

    /**
     * Uploads the colours and textures if the brightness changed since the last time.
     */
    private void loadPalette(GL3 gl) {
        if (paletteVersion == Draw3D.paletteVersion) {
            return;
        }
        paletteVersion = Draw3D.paletteVersion;

        IntBuffer transfer = transfer(Draw3D.palette.length);
        transfer.put(Draw3D.palette).flip();
        bindTexture(gl, 0, GL.GL_TEXTURE_2D, paletteTexture);
        gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA8, 128, 512, 0, GL.GL_BGRA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8_REV, transfer);

        bindTexture(gl, 1, GL2ES3.GL_TEXTURE_2D_ARRAY, modelTextures);
        gl.glTexImage3D(GL2ES3.GL_TEXTURE_2D_ARRAY, 0, GL.GL_RGBA8, TEXTURE_SIZE, TEXTURE_SIZE, TEXTURE_COUNT, 0, GL.GL_BGRA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8_REV, null);
        for (int texture = 0; texture < TEXTURE_COUNT; texture++) {
            transfer = transfer(TEXTURE_SIZE * TEXTURE_SIZE);
            transfer.put(Draw3D.getOpaqueTexels(texture)).flip();
            gl.glTexSubImage3D(GL2ES3.GL_TEXTURE_2D_ARRAY, 0, 0, 0, texture, TEXTURE_SIZE, TEXTURE_SIZE, 1, GL.GL_BGRA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8_REV, transfer);
        }
        gl.glGenerateMipmap(GL2ES3.GL_TEXTURE_2D_ARRAY);
    }

    /**
     * Uploads the parts of the 2D picture that changed.
     */
    private void loadPicture(GL3 gl, HdFrame frame) {
        bindTexture(gl, 0, GL.GL_TEXTURE_2D, pictureTexture);

        if ((pictureWidth != frame.width) || (pictureHeight != frame.height)) {
            pictureWidth = frame.width;
            pictureHeight = frame.height;
            gl.glTexImage2D(GL.GL_TEXTURE_2D, 0, GL.GL_RGBA8, frame.width, frame.height, 0, GL.GL_BGRA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8_REV, null);
            frame.changeAll();
        }

        int[] changes = frame.takeChanges();
        for (int i = 0; i < changes.length; i += 4) {
            int left = changes[i];
            int top = changes[i + 1];
            int across = changes[i + 2] - left;
            int down = changes[i + 3] - top;
            IntBuffer transfer = transfer(across * down);
            for (int row = 0; row < down; row++) {
                transfer.put(frame.pixels, ((top + row) * frame.width) + left, across);
            }
            transfer.flip();
            gl.glTexSubImage2D(GL.GL_TEXTURE_2D, 0, left, top, across, down, GL.GL_BGRA, GL2GL3.GL_UNSIGNED_INT_8_8_8_8_REV, transfer);
        }
    }

    /**
     * An empty buffer with room for at least {@code size} numbers.
     */
    private IntBuffer transfer(int size) {
        if (transfer.capacity() < size) {
            transfer = Buffers.newDirectIntBuffer(Math.max(size, transfer.capacity() * 2));
        }
        return transfer.clear();
    }

    private static void bindTexture(GL3 gl, int unit, int target, int texture) {
        gl.glActiveTexture(GL.GL_TEXTURE0 + unit);
        gl.glBindTexture(target, texture);
    }

    private static void setFilter(GL3 gl, int target, int smaller, int larger, int wrap) {
        gl.glTexParameteri(target, GL.GL_TEXTURE_MIN_FILTER, smaller);
        gl.glTexParameteri(target, GL.GL_TEXTURE_MAG_FILTER, larger);
        gl.glTexParameteri(target, GL.GL_TEXTURE_WRAP_S, wrap);
        gl.glTexParameteri(target, GL.GL_TEXTURE_WRAP_T, wrap);
    }

    private static int link(GL3 gl, String vertexSource, String fragmentSource) {
        int program = gl.glCreateProgram();
        int vertexShader = compile(gl, GL2ES2.GL_VERTEX_SHADER, vertexSource);
        int fragmentShader = compile(gl, GL2ES2.GL_FRAGMENT_SHADER, fragmentSource);
        gl.glAttachShader(program, vertexShader);
        gl.glAttachShader(program, fragmentShader);
        gl.glLinkProgram(program);

        int[] status = new int[1];
        gl.glGetProgramiv(program, GL2ES2.GL_LINK_STATUS, status, 0);
        if (status[0] == GL.GL_FALSE) {
            int[] length = new int[1];
            byte[] log = new byte[4096];
            gl.glGetProgramInfoLog(program, log.length, length, 0, log, 0);
            throw new GLException("Shaders do not link: " + new String(log, 0, length[0]));
        }
        // The program keeps what it needs of them.
        gl.glDeleteShader(vertexShader);
        gl.glDeleteShader(fragmentShader);
        return program;
    }

    private static int compile(GL3 gl, int type, String source) {
        int shader = gl.glCreateShader(type);
        gl.glShaderSource(shader, 1, new String[]{source}, null);
        gl.glCompileShader(shader);

        int[] status = new int[1];
        gl.glGetShaderiv(shader, GL2ES2.GL_COMPILE_STATUS, status, 0);
        if (status[0] == GL.GL_FALSE) {
            int[] length = new int[1];
            byte[] log = new byte[4096];
            gl.glGetShaderInfoLog(shader, log.length, length, 0, log, 0);
            throw new GLException("Shader does not compile: " + new String(log, 0, length[0]));
        }
        return shader;
    }

}
