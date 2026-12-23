import java.util.Arrays;

/**
 * One frame of the game world as a list of triangles, for the graphics card to draw (see
 * {@link HdRenderer}).
 *
 * <p>In HD mode {@link Scene}, {@link Model} and the rest of the original engine still decide what is
 * visible and in which order it is drawn, farthest first. The only difference is that while
 * {@link #recording} is set, the triangles they would have filled in themselves are added here
 * instead. The engine works in whole numbers, which is what makes its picture shake a little up close,
 * so positions are worked out again here with fractions.
 *
 * <p>This class knows nothing about OpenGL.
 */
public class HdScene {

    /**
     * The scene being recorded, or null when the software renderer is drawing. Only the game loop draws
     * the world, so only the game loop uses this.
     */
    public static HdScene recording;

    /**
     * Whole numbers per corner in {@link #data}: position x, y, z; texture position u * q, v * q, q;
     * lightness; and the material. All but the last are floats stored as their bits. The material is the
     * transparency in the lowest byte, and above it the texture (see {@link #TEXTURED}) or the row of
     * {@link Draw3D#palette} with the colour.
     */
    public static final int CORNER_SIZE = 8;
    private static final int TRIANGLE_SIZE = 3 * CORNER_SIZE;

    /**
     * Set in the material when the triangle has a texture.
     */
    public static final int TEXTURED = 1 << 31;

    /**
     * The colour {@link SceneBuilder} gives to parts of the ground that are not drawn.
     */
    private static final int HIDDEN = 12345678;

    private int[] data = new int[8192 * TRIANGLE_SIZE];
    private int size;

    /**
     * The camera angles, in 2048ths of a turn.
     */
    public double pitch;
    public double yaw;

    /**
     * What to add to a position relative to {@link Scene}'s whole-number camera to make it relative to
     * the exact one.
     */
    private double originX;
    private double originY;
    private double originZ;

    /**
     * The same for the entity being drawn: how far it is from its whole-number position and angle.
     */
    private float entityX;
    private float entityY;
    private float entityZ;
    private float entityYaw;

    /**
     * How far each texture has scrolled down, from 0 to 1 of its height.
     */
    private final float[] textureScroll = new float[50];

    /**
     * The corners of the model or tile being added, relative to the camera.
     */
    private final float[] cornerX = new float[4096];
    private final float[] cornerY = new float[4096];
    private final float[] cornerZ = new float[4096];

    /**
     * Starts a new frame. Until {@link #end}, everything {@link Scene} draws is added here.
     *
     * @param fractionX how far the exact camera is from the whole-number one given to {@link Scene#draw}.
     * @param fractionY the same, vertically.
     * @param fractionZ the same, north to south.
     * @param pitch     the camera's exact pitch in 2048ths of a turn.
     * @param yaw       the camera's exact yaw in 2048ths of a turn.
     */
    public void begin(double fractionX, double fractionY, double fractionZ, double pitch, double yaw) {
        originX = -fractionX;
        originY = -fractionY;
        originZ = -fractionZ;
        this.pitch = pitch;
        this.yaw = yaw;
        size = 0;
        moveEntity(0, 0, 0, 0);
        recording = this;
    }

    public void end() {
        recording = null;
    }

    /**
     * Forgets the recorded triangles, leaving an empty world.
     */
    public void clear() {
        size = 0;
    }

    /**
     * The recorded triangles, {@link #CORNER_SIZE} numbers per corner. Only the first
     * {@link #cornerCount} corners are part of the frame.
     */
    public int[] data() {
        return data;
    }

    public int cornerCount() {
        return size / CORNER_SIZE;
    }

    /**
     * Sets how far a texture has scrolled, in texture heights.
     */
    public void scrollTexture(int texture, double distance) {
        textureScroll[texture] = (float) (distance - Math.floor(distance));
    }

    /**
     * Shifts the entities drawn from now on by a fraction of a unit, so that they move smoothly.
     *
     * @param x   how far the entity is from its whole-number position.
     * @param y   the same, vertically.
     * @param z   the same, north to south.
     * @param yaw the same for its angle, in 2048ths of a turn.
     */
    public void moveEntity(float x, float y, float z, float yaw) {
        entityX = x;
        entityY = y;
        entityZ = z;
        entityYaw = yaw;
    }

    /**
     * Places the corners of a model. Call before {@link #isFrontFacing} and {@link #addFace}.
     *
     * @param x the model's position relative to the whole-number camera, as given to {@link Model#draw}.
     */
    public void beginModel(Model model, int yaw, int x, int y, int z) {
        float originX = (float) (x + this.originX + entityX);
        float originY = (float) (y + this.originY + entityY);
        float originZ = (float) (z + this.originZ + entityZ);
        int[] vertexX = model.vertexX;
        int[] vertexY = model.vertexY;
        int[] vertexZ = model.vertexZ;
        float[] cornerX = this.cornerX;
        float[] cornerY = this.cornerY;
        float[] cornerZ = this.cornerZ;
        int count = model.vertexCount;

        if ((yaw == 0) && (entityYaw == 0f)) {
            for (int v = 0; v < count; v++) {
                cornerX[v] = vertexX[v] + originX;
                cornerY[v] = vertexY[v] + originY;
                cornerZ[v] = vertexZ[v] + originZ;
            }
            return;
        }

        double angle = (yaw + entityYaw) * (Math.PI / 1024);
        float sin = (float) Math.sin(angle);
        float cos = (float) Math.cos(angle);

        for (int v = 0; v < count; v++) {
            float localX = vertexX[v];
            float localZ = vertexZ[v];
            cornerX[v] = (localZ * sin) + (localX * cos) + originX;
            cornerY[v] = vertexY[v] + originY;
            cornerZ[v] = ((localZ * cos) - (localX * sin)) + originZ;
        }
    }

    /**
     * Whether the camera is on the side of a triangle that it is drawn from.
     */
    public boolean isFrontFacing(int a, int b, int c) {
        float x = cornerX[a];
        float y = cornerY[a];
        float z = cornerZ[a];
        float x1 = cornerX[b] - x;
        float y1 = cornerY[b] - y;
        float z1 = cornerZ[b] - z;
        float x2 = cornerX[c] - x;
        float y2 = cornerY[c] - y;
        float z2 = cornerZ[c] - z;
        return ((x * ((y1 * z2) - (z1 * y2))) + (y * ((z1 * x2) - (x1 * z2))) + (z * ((x1 * y2) - (y1 * x2)))) < 0f;
    }

    /**
     * Adds a face of the model given to {@link #beginModel}. The counterpart of {@link Model#drawFace}.
     */
    public void addFace(Model model, int face) {
        int a = model.faceVertexA[face];
        int b = model.faceVertexB[face];
        int c = model.faceVertexC[face];
        int info = (model.faceInfo == null) ? 0 : model.faceInfo[face];
        int type = info & 3;
        int colorA = model.faceColorA[face];

        if (type >= 2) {
            int axis = info >> 2;
            boolean flat = type == 3;
            addTextured(a, b, c,
                colorA, flat ? colorA : model.faceColorB[face], flat ? colorA : model.faceColorC[face],
                model.texturedVertexA[axis], model.texturedVertexB[axis], model.texturedVertexC[axis], model.faceColor[face]);
        } else {
            int alpha = (model.faceAlpha == null) ? 0 : model.faceAlpha[face];
            boolean flat = type == 1;
            addColored(a, b, c, colorA, flat ? colorA : model.faceColorB[face], flat ? colorA : model.faceColorC[face], alpha);
        }
    }

    /**
     * The counterpart of {@link Scene#drawTileUnderlay}.
     *
     * @param heightmap the heights of the level the tile is on.
     */
    public void addUnderlay(SceneTileUnderlay underlay, int[][] heightmap, int tileX, int tileZ, boolean lowmem) {
        int x = (tileX << 7) - Scene.eyeX;
        int z = (tileZ << 7) - Scene.eyeZ;
        setCorner(0, x, heightmap[tileX][tileZ] - Scene.eyeY, z);
        setCorner(1, x + 128, heightmap[tileX + 1][tileZ] - Scene.eyeY, z);
        setCorner(2, x + 128, heightmap[tileX + 1][tileZ + 1] - Scene.eyeY, z + 128);
        setCorner(3, x, heightmap[tileX][tileZ + 1] - Scene.eyeY, z + 128);

        if (isFrontFacing(2, 3, 1)) {
            addGround(2, 3, 1, underlay.northeastColor, underlay.northwestColor, underlay.southeastColor, underlay.textureID, underlay.flat, lowmem);
        }
        if (isFrontFacing(0, 1, 3)) {
            addGround(0, 1, 3, underlay.southwestColor, underlay.southeastColor, underlay.northwestColor, underlay.textureID, true, lowmem);
        }
    }

    /**
     * The counterpart of {@link Scene#drawTileOverlay}.
     */
    public void addOverlay(SceneTileOverlay overlay, boolean lowmem) {
        int count = overlay.vertexX.length;
        for (int v = 0; v < count; v++) {
            setCorner(v, overlay.vertexX[v] - Scene.eyeX, overlay.vertexY[v] - Scene.eyeY, overlay.vertexZ[v] - Scene.eyeZ);
        }
        for (int v = 4; v < count; v++) {
            alignToEdge(overlay, v);
        }
        for (int i = 0; i < overlay.triangleVertexA.length; i++) {
            int a = overlay.triangleVertexA[i];
            int b = overlay.triangleVertexB[i];
            int c = overlay.triangleVertexC[i];
            if (isFrontFacing(a, b, c)) {
                int texture = (overlay.triangleTextureIDs == null) ? -1 : overlay.triangleTextureIDs[i];
                addGround(a, b, c, overlay.triangleColorA[i], overlay.triangleColorB[i], overlay.triangleColorC[i], texture, overlay.flat, lowmem);
            }
        }
    }

    /**
     * Corners halfway along a side of the tile have their height rounded down to a whole number, which
     * leaves a gap between them and the straight side of the next tile. Closes it.
     */
    private void alignToEdge(SceneTileOverlay overlay, int v) {
        // Corners 0 to 3 are the corners of the tile: south-west, south-east, north-east, north-west.
        int x = overlay.vertexX[v] - overlay.vertexX[0];
        int z = overlay.vertexZ[v] - overlay.vertexZ[0];
        if (z == 0) {
            cornerY[v] = (cornerY[0] + cornerY[1]) / 2;
        } else if (x == 128) {
            cornerY[v] = (cornerY[1] + cornerY[2]) / 2;
        } else if (z == 128) {
            cornerY[v] = (cornerY[2] + cornerY[3]) / 2;
        } else if (x == 0) {
            cornerY[v] = (cornerY[3] + cornerY[0]) / 2;
        }
    }

    private void setCorner(int v, int x, int y, int z) {
        cornerX[v] = (float) (x + originX);
        cornerY[v] = (float) (y + originY);
        cornerZ[v] = (float) (z + originZ);
    }

    /**
     * @param flat whether to place the texture by the corners of the tile and not of the triangle.
     */
    private void addGround(int a, int b, int c, int colorA, int colorB, int colorC, int texture, boolean flat, boolean lowmem) {
        if (texture == -1) {
            if (colorA != HIDDEN) {
                addColored(a, b, c, colorA, colorB, colorC, 0);
            }
        } else if (lowmem) {
            // As in the software renderer, low memory mode has no textures on the ground.
            int hsl = Scene.TEXTURE_HSL[texture];
            addColored(a, b, c, Scene.mulLightness(hsl, colorA), Scene.mulLightness(hsl, colorB), Scene.mulLightness(hsl, colorC), 0);
        } else if (flat) {
            addTextured(a, b, c, colorA, colorB, colorC, 0, 1, 3, texture);
        } else {
            addTextured(a, b, c, colorA, colorB, colorC, a, b, c, texture);
        }
    }

    /**
     * @param colorA hue and saturation in the upper bits and lightness in the lower 7 (see
     *               {@link Draw3D#palette}). Only the lightness differs between corners.
     * @param alpha  from 0 (solid) to 255 (almost invisible).
     */
    private void addColored(int a, int b, int c, int colorA, int colorB, int colorC, int alpha) {
        int row = colorA & 0xff80;
        int material = (row << 9) | (alpha & 0xff);
        int at = reserveTriangle();
        addCorner(at, a, 0f, 0f, 0f, colorA - row, material);
        addCorner(at + CORNER_SIZE, b, 0f, 0f, 0f, colorB - row, material);
        addCorner(at + (2 * CORNER_SIZE), c, 0f, 0f, 0f, colorC - row, material);
        size = at + TRIANGLE_SIZE;
    }

    /**
     * Textures are laid on a plane through three corners: {@code p} at the texture's origin, {@code m}
     * at the far end of u and {@code n} at the far end of v. As in
     * {@link Draw3D#fillTexturedTriangle}, a point shows the part of the texture that the line from the
     * camera through it hits, so the triangle itself may lie outside the plane.
     *
     * <p>That makes u and v each a ratio of two sums that only depend on the direction of the line:
     * {@code u = X . (N x P) / X . (M x N)} and {@code v = X . (P x M) / X . (M x N)}, where M and N are
     * the sides of the texture. Both halves of a ratio can be interpolated between the corners.
     *
     * @param shadeA how dark the corner is, from 0 to 127.
     */
    private void addTextured(int a, int b, int c, int shadeA, int shadeB, int shadeC, int p, int m, int n, int texture) {
        double px = cornerX[p];
        double py = cornerY[p];
        double pz = cornerZ[p];
        double mx = cornerX[m] - px;
        double my = cornerY[m] - py;
        double mz = cornerZ[m] - pz;
        double nx = cornerX[n] - px;
        double ny = cornerY[n] - py;
        double nz = cornerZ[n] - pz;

        double qx = (my * nz) - (mz * ny);
        double qy = (mz * nx) - (mx * nz);
        double qz = (mx * ny) - (my * nx);
        double ux = (ny * pz) - (nz * py);
        double uy = (nz * px) - (nx * pz);
        double uz = (nx * py) - (ny * px);
        double scroll = textureScroll[texture];
        double vx = ((py * mz) - (pz * my)) - (scroll * qx);
        double vy = ((pz * mx) - (px * mz)) - (scroll * qy);
        double vz = ((px * my) - (py * mx)) - (scroll * qz);

        int material = TEXTURED | (texture << 8);
        int at = reserveTriangle();
        int next = at;
        for (int i = 0; i < 3; i++) {
            int corner = (i == 0) ? a : ((i == 1) ? b : c);
            int shade = (i == 0) ? shadeA : ((i == 1) ? shadeB : shadeC);
            double x = cornerX[corner];
            double y = cornerY[corner];
            double z = cornerZ[corner];
            addCorner(next, corner,
                (float) ((x * ux) + (y * uy) + (z * uz)),
                (float) ((x * vx) + (y * vy) + (z * vz)),
                (float) ((x * qx) + (y * qy) + (z * qz)),
                shade, material);
            next += CORNER_SIZE;
        }
        size = at + TRIANGLE_SIZE;
    }

    private int reserveTriangle() {
        if ((size + TRIANGLE_SIZE) > data.length) {
            data = Arrays.copyOf(data, data.length * 2);
        }
        return size;
    }

    private void addCorner(int at, int corner, float u, float v, float q, int lightness, int material) {
        int[] data = this.data;
        data[at] = Float.floatToRawIntBits(cornerX[corner]);
        data[at + 1] = Float.floatToRawIntBits(cornerY[corner]);
        data[at + 2] = Float.floatToRawIntBits(cornerZ[corner]);
        data[at + 3] = Float.floatToRawIntBits(u);
        data[at + 4] = Float.floatToRawIntBits(v);
        data[at + 5] = Float.floatToRawIntBits(q);
        data[at + 6] = Float.floatToRawIntBits((float) lightness);
        data[at + 7] = material;
    }

}
