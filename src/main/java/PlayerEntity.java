import java.util.Arrays;

public class PlayerEntity extends PathingEntity {

    /**
     * Everything that a player's model is made from. The original client squeezed it into one number, and
     * players in different clothes that got the same number were drawn the same.
     *
     * @param values the parts of {@link #appearances}, with what an animation puts in the hands, then
     *               {@link #colors} and {@link #gender}.
     */
    public record Look(int[] values) {

        private static final int RIGHT_HAND = 5;
        private static final int LEFT_HAND = 3;

        Look withHands(int right, int left) {
            int[] changed = values.clone();
            if (right >= 0) {
                changed[RIGHT_HAND] = right;
            }
            if (left >= 0) {
                changed[LEFT_HAND] = left;
            }
            return new Look(changed);
        }

        @Override
        public boolean equals(Object other) {
            return (other instanceof Look look) && Arrays.equals(values, look.values);
        }

        @Override
        public int hashCode() {
            return Arrays.hashCode(values);
        }

    }

    public static LruCache<Look, Model> modelCache = new LruCache<>(260);
    public final int[] colors = new int[5];
    public final int[] appearances = new int[12];
    /**
     * The last one that was drawn, for as long as the models for a new one are missing.
     */
    private Look drawnLook;
    public NPCType transmogrify;
    public boolean lowmem = false;
    public int team;
    public int gender;
    public String name;
    public int combatLevel;
    public int headicons;
    public int locStartCycle;
    public int locStopCycle;
    public int y;
    public boolean visible = false;
    public int locOffsetX;
    public int locOffsetY;
    public int locOffsetZ;
    public Model locModel;
    private Look look;
    public int minSceneTileX;
    public int minSceneTileZ;
    public int maxSceneTileX;
    public int maxSceneTileZ;
    public int skillLevel;

    public PlayerEntity() {
    }

    @Override
    public Model getModel() {
        if (!visible) {
            return null;
        }

        Model model = getSequencedModel();

        if (model == null) {
            return null;
        }

        super.height = model.minY;
        model.pickable = true;

        if (lowmem) {
            return model;
        }

        if ((super.spotanimID != -1) && (super.spotanimFrame != -1)) {
            SpotAnimType spot = SpotAnimType.instances[super.spotanimID];
            Model spotModel1 = spot.getModel();

            if (spotModel1 != null) {
                Model spotModel2 = new Model(true, SeqTransform.isNull(super.spotanimFrame), false, spotModel1);
                spotModel2.translate(0, -super.spotanimOffset, 0);
                spotModel2.createLabelReferences();
                spotModel2.applyTransform(spot.seq.transformIDs[super.spotanimFrame]);
                spotModel2.labelFaces = null;
                spotModel2.labelVertices = null;
                if ((spot.scaleXZ != 128) || (spot.scaleY != 128)) {
                    spotModel2.scale(spot.scaleXZ, spot.scaleXZ, spot.scaleY);
                }
                spotModel2.calculateNormals(64 + spot.lightAmbient, 850 + spot.lightAttenuation, -30, -50, -30, true);
                model = new Model(2, -819, new Model[]{model, spotModel2});
            }
        }

        if (this.locModel != null) {
            if (Game.loopCycle >= locStopCycle) {
                this.locModel = null;
            }

            if ((Game.loopCycle >= locStartCycle) && (Game.loopCycle < locStopCycle)) {
                Model locModel = this.locModel;
                locModel.translate(locOffsetX - super.x, locOffsetY - y, locOffsetZ - super.z);

                if (super.dstYaw == 512) {
                    locModel.rotateY90();
                    locModel.rotateY90();
                    locModel.rotateY90();
                } else if (super.dstYaw == 1024) {
                    locModel.rotateY90();
                    locModel.rotateY90();
                } else if (super.dstYaw == 1536) {
                    locModel.rotateY90();
                }

                model = new Model(2, -819, new Model[]{model, locModel});

                if (super.dstYaw == 512) {
                    locModel.rotateY90();
                } else if (super.dstYaw == 1024) {
                    locModel.rotateY90();
                    locModel.rotateY90();
                } else if (super.dstYaw == 1536) {
                    locModel.rotateY90();
                    locModel.rotateY90();
                    locModel.rotateY90();
                }

                locModel.translate(super.x - locOffsetX, y - locOffsetY, super.z - locOffsetZ);
            }
        }

        model.pickable = true;
        return model;
    }

    public void read(Buffer in) {
        in.position = 0;
        gender = in.readU8();
        headicons = in.readU8();
        transmogrify = null;
        team = 0;

        for (int part = 0; part < 12; part++) {
            int msb = in.readU8();

            if (msb == 0) {
                appearances[part] = 0;
                continue;
            }

            int lsb = in.readU8();
            appearances[part] = (msb << 8) + lsb;

            if ((part == 0) && (appearances[0] == 65535)) {
                int npcID = in.readU16();

                if (Game.isKnown("NPC", npcID, NPCType.count)) {
                    transmogrify = NPCType.get(npcID);
                } else {
                    appearances[0] = 0;
                }
                break;
            }

            if ((appearances[part] >= 512) && !Game.isKnown("item to wear", appearances[part] - 512, ObjType.count)) {
                appearances[part] = 0;
            } else if ((appearances[part] >= 256) && (appearances[part] < 512) && !Game.isKnown("part of the body", appearances[part] - 256, IdkType.count)) {
                appearances[part] = 0;
            }

            if (appearances[part] >= 512) {
                int team = ObjType.get(appearances[part] - 512).team;

                if (team != 0) {
                    this.team = team;
                }
            }
        }

        for (int part = 0; part < 5; part++) {
            int color = in.readU8();

            if ((color < 0) || (color >= Game.designPartColor[part].length)) {
                color = 0;
            }

            colors[part] = color;
        }

        super.seqStandID = Game.toSeqID(in.readU16());
        super.seqTurnID = Game.toSeqID(in.readU16());
        super.seqWalkID = Game.toSeqID(in.readU16());
        super.seqTurnAroundID = Game.toSeqID(in.readU16());
        super.seqTurnLeftID = Game.toSeqID(in.readU16());
        super.seqTurnRightID = Game.toSeqID(in.readU16());
        super.seqRunID = Game.toSeqID(in.readU16());
        name = StringUtil.formatName(StringUtil.fromBase37(in.read64()));
        combatLevel = in.readU8();
        skillLevel = in.readU16();
        visible = true;

        int[] values = Arrays.copyOf(appearances, appearances.length + colors.length + 1);
        System.arraycopy(colors, 0, values, appearances.length, colors.length);
        values[values.length - 1] = gender;
        look = new Look(values);
    }

    public Model getSequencedModel() {
        if (transmogrify != null) {
            int transformID = -1;
            if ((super.primarySeqID >= 0) && (super.primarySeqDelay == 0)) {
                transformID = SeqType.instances[super.primarySeqID].transformIDs[super.primarySeqFrame];
            } else if (super.secondarySeqID >= 0) {
                transformID = SeqType.instances[super.secondarySeqID].transformIDs[super.secondarySeqFrame];
            }
            return transmogrify.getSequencedModel(-1, transformID, null);
        }

        Look look = this.look;
        int primaryTransformID = -1;
        int secondaryTransformID = -1;
        int rightHandValue = -1;
        int leftHandValue = -1;

        if ((super.primarySeqID >= 0) && (super.primarySeqDelay == 0)) {
            SeqType type = SeqType.instances[super.primarySeqID];
            primaryTransformID = type.transformIDs[super.primarySeqFrame];

            if ((super.secondarySeqID >= 0) && (super.secondarySeqID != super.seqStandID)) {
                secondaryTransformID = SeqType.instances[super.secondarySeqID].transformIDs[super.secondarySeqFrame];
            }

            if (type.rightHandOverride >= 0) {
                rightHandValue = type.rightHandOverride;
            }

            if (type.leftHandOverride >= 0) {
                leftHandValue = type.leftHandOverride;
            }

            if ((rightHandValue >= 0) || (leftHandValue >= 0)) {
                look = look.withHands(rightHandValue, leftHandValue);
            }
        } else if (super.secondarySeqID >= 0) {
            primaryTransformID = SeqType.instances[super.secondarySeqID].transformIDs[super.secondarySeqFrame];
        }

        Model model = modelCache.get(look);

        if (model == null) {
            boolean invalid = false;

            for (int part = 0; part < 12; part++) {
                int value = appearances[part];

                if ((leftHandValue >= 0) && (part == 3)) {
                    value = leftHandValue;
                }

                if ((rightHandValue >= 0) && (part == 5)) {
                    value = rightHandValue;
                }

                if ((value >= 256) && (value < 512) && !IdkType.instances[value - 256].validateModel()) {
                    invalid = true;
                }

                if ((value >= 512) && !ObjType.get(value - 512).validateWornModel(gender)) {
                    invalid = true;
                }
            }

            if (invalid) {
                if (drawnLook != null) {
                    model = modelCache.get(drawnLook);
                }
                if (model == null) {
                    return null;
                }
            }
        }

        if (model == null) {
            Model[] models = new Model[12];
            int modelCount = 0;

            for (int part = 0; part < 12; part++) {
                int value = appearances[part];

                if ((leftHandValue >= 0) && (part == 3)) {
                    value = leftHandValue;
                }

                if ((rightHandValue >= 0) && (part == 5)) {
                    value = rightHandValue;
                }

                if ((value >= 256) && (value < 512)) {
                    Model kitModel = IdkType.instances[value - 256].getModel();
                    if (kitModel != null) {
                        models[modelCount++] = kitModel;
                    }
                }

                if (value >= 512) {
                    Model objModel = ObjType.get(value - 512).getWornModel(gender);

                    if (objModel != null) {
                        models[modelCount++] = objModel;
                    }
                }
            }

            model = new Model(modelCount, models);
            for (int part = 0; part < 5; part++) {
                if (colors[part] != 0) {
                    model.recolor(Game.designPartColor[part][0], Game.designPartColor[part][colors[part]]);
                    if (part == 1) {
                        model.recolor(Game.designHairColor[0], Game.designHairColor[colors[part]]);
                    }
                }
            }
            model.createLabelReferences();
            model.calculateNormals(64, 850, -30, -50, -30, true);
            modelCache.put(look, model);
            drawnLook = look;
        }

        if (lowmem) {
            return model;
        }

        Model tmp = Model.EMPTY;
        tmp.set(model, SeqTransform.isNull(primaryTransformID) & SeqTransform.isNull(secondaryTransformID));

        if ((primaryTransformID != -1) && (secondaryTransformID != -1)) {
            tmp.applyTransforms(primaryTransformID, secondaryTransformID, SeqType.instances[super.primarySeqID].mask);
        } else if (primaryTransformID != -1) {
            tmp.applyTransform(primaryTransformID);
        }

        tmp.calculateBoundsCylinder();
        tmp.labelFaces = null;
        tmp.labelVertices = null;
        return tmp;
    }

    @Override
    public boolean isVisible() {
        return visible;
    }

    public Model getHeadModel() {
        if (!visible) {
            return null;
        }

        if (transmogrify != null) {
            return transmogrify.getHeadModel();
        }

        boolean invalid = false;

        for (int part = 0; part < 12; part++) {
            int value = appearances[part];

            if ((value >= 256) && (value < 512) && !IdkType.instances[value - 256].validateHeadModel()) {
                invalid = true;
            }

            if ((value >= 512) && !ObjType.get(value - 512).validateHeadModel(gender)) {
                invalid = true;
            }
        }

        if (invalid) {
            return null;
        }

        Model[] models = new Model[12];
        int modelCount = 0;
        for (int part = 0; part < 12; part++) {
            int value = appearances[part];

            if ((value >= 256) && (value < 512)) {
                Model model = IdkType.instances[value - 256].getHeadModel();
                if (model != null) {
                    models[modelCount++] = model;
                }
            }
            if (value >= 512) {
                Model model = ObjType.get(value - 512).getHeadModel(gender);
                if (model != null) {
                    models[modelCount++] = model;
                }
            }
        }

        Model model = new Model(modelCount, models);

        for (int part = 0; part < 5; part++) {
            if (colors[part] != 0) {
                model.recolor(Game.designPartColor[part][0], Game.designPartColor[part][colors[part]]);
                if (part == 1) {
                    model.recolor(Game.designHairColor[0], Game.designHairColor[colors[part]]);
                }
            }
        }

        return model;
    }

}
