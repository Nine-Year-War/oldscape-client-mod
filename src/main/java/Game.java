import java.awt.*;
import java.awt.event.KeyEvent;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.math.BigInteger;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.net.URI;
import java.net.URISyntaxException;
import java.net.URLConnection;
import java.net.UnknownHostException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.StringJoiner;
import java.util.zip.CRC32;

public class Game extends GameShell {

    public static final int[][] designPartColor = {{6798, 107, 10283, 16, 4797, 7744, 5799, 4634, 33697, 22433, 2983, 54193}, {8741, 12, 64030, 43162, 7735, 8404, 1701, 38430, 24094, 10153, 56621, 4783, 1341, 16578, 35003, 25239}, {25238, 8742, 12, 64030, 43162, 7735, 8404, 1701, 38430, 24094, 10153, 56621, 4783, 1341, 16578, 35003}, {4626, 11146, 6439, 12, 4758, 10270}, {4550, 4537, 5681, 5673, 5790, 6806, 8076, 4574}};
    public static final int[] designHairColor = {9104, 10275, 7595, 3610, 7975, 8526, 918, 38802, 24466, 10145, 58654, 5027, 1457, 16565, 34991, 25486};
    public static final BigInteger RSA_MODULUS = new BigInteger("155289416226645911569321156355015440315335385911346442319562661851788921872772609811330857093521742595832571073297273231884530976157112413361976766700769393835874524897478737335818439266877425806158192016627368745505551394822647535560343890363117245373099611804091561804400370227086509680392236901916581983877");
    public static final int[] levelExperience;
    public static final BigInteger RSA_EXPONENT = new BigInteger("65537");
    public static final String VALID_CHAT_CHARACTERS = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789!\"\243$%^&*()-_=+[{]};:'@#~,<.>/?\\| ";
    public static final int[] BITMASK;
    public static final int MAX_PLAYER_COUNT = 2048;
    public static final int LOCAL_PLAYER_INDEX = 2047;
    public static int nodeID = 10;
    public static int portOffset;
    public static boolean members = true;
    public static boolean lowmem;
    public static boolean started;
    public static int drawCycle;
    public static PlayerEntity localPlayer;
    public static boolean showPerformance;
    public static boolean showTraffic;
    public static boolean showOccluders;
    public static int loopCycle;
    public static boolean flagged;
    public static final int[] INV_OP_ACTION = {632, 78, 867, 431, 53};
    public static final int[] OBJ_OP_ACTION = {652, 567, 234, 244, 214};
    public static final int[] OBJ_IOP_ACTION = {74, 454, 539, 493, 847};
    public static final int[] LOC_OP_ACTION = {502, 900, 113, 872, 1062};
    public static final int[] NPC_OP_ACTION = {20, 412, 225, 965, 478};

    static {
        levelExperience = new int[99];
        int acc = 0;
        for (int i = 0; i < 99; i++) {
            int level = i + 1;
            int delta = (int) ((double) level + (300D * Math.pow(2D, (double) level / 7D)));
            acc += delta;
            levelExperience[i] = acc / 4;
        }

        BITMASK = new int[32];
        acc = 2;
        for (int k = 0; k < 32; k++) {
            BITMASK[k] = acc - 1;
            acc += acc;
        }
    }

    public static String formatObjCountTagged(int amount) {
        String s = String.valueOf(amount);
        for (int k = s.length() - 3; k > 0; k -= 3) {
            s = s.substring(0, k) + "," + s.substring(k);
        }
        if (s.length() > 8) {
            s = "@gre@" + s.substring(0, s.length() - 8) + " million @whi@(" + s + ")";
        } else if (s.length() > 4) {
            s = "@cya@" + s.substring(0, s.length() - 4) + "K @whi@(" + s + ")";
        }
        return " " + s;
    }

    public static String formatObjCount(int amount) {
        if (amount < 100000) {
            return String.valueOf(amount);
        }
        if (amount < 10000000) {
            return (amount / 1000) + "K";
        } else {
            return (amount / 1000000) + "M";
        }
    }

    public static void setHighmem() {
        Scene.lowmem = false;
        Draw3D.lowmem = false;
        lowmem = false;
        SceneBuilder.lowmem = false;
        LocType.lowmem = false;
    }

    public static void setDefaults() {
        nodeID = 0;
        portOffset = 0;
        setHighmem();
        members = true;
        Signlink.storeid = 32;
    }

    public static void main(String[] args) throws UnknownHostException {
        Relaunch.ifNeeded(Game.class, args);
        System.setProperty("java.net.preferIPv6Addresses", "true");
        if (args.length > 0) {
            if (args.length != 5) {
                System.out.println("Usage: node-id, port-offset, [lowmem/highmem], [free/members], storeid");
                return;
            }

            nodeID = Integer.parseInt(args[0]);
            portOffset = Integer.parseInt(args[1]);

            if (args[2].equals("lowmem")) {
                setLowmem();
            } else if (args[2].equals("highmem")) {
                setHighmem();
            } else {
                System.out.println("Usage: node-id, port-offset, [lowmem/highmem], [free/members], storeid");
                return;
            }

            if (args[3].equals("free")) {
                members = false;
            } else if (args[3].equals("members")) {
                members = true;
            } else {
                System.out.println("Usage: node-id, port-offset, [lowmem/highmem], [free/members], storeid");
                return;
            }

            Signlink.storeid = Integer.parseInt(args[4]);
        } else {
            setDefaults();
        }
        
        Signlink.start();
        Log.keepIn(Signlink.cacheFolder);
        Thread.setDefaultUncaughtExceptionHandler((thread, e) -> Log.error("Thread " + thread.getName() + " failed", e));

        Game game = new Game();
        game.init(765, 503);
    }

    public static String getCombatLevelColorTag(int viewerLevel, int otherLevel) {
        int diff = viewerLevel - otherLevel;
        if (diff < -9) {
            return "@red@";
        } else if (diff < -6) {
            return "@or3@";
        } else if (diff < -3) {
            return "@or2@";
        } else if (diff < 0) {
            return "@or1@";
        } else if (diff > 9) {
            return "@gre@";
        } else if (diff > 6) {
            return "@gr3@";
        } else if (diff > 3) {
            return "@gr2@";
        } else if (diff > 0) {
            return "@gr1@";
        } else {
            return "@yel@";
        }
    }

    public static void setLowmem() {
        Scene.lowmem = true;
        Draw3D.lowmem = true;
        lowmem = true;
        SceneBuilder.lowmem = true;
        LocType.lowmem = true;
    }

    public final int[] LOC_KIND_TO_CLASS_ID = {0, 0, 0, 0, 1, 1, 1, 1, 1, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 2, 3};
    /**
     * A skill's base level is determined by the skill experience and is not [de]buffable.
     */
    public final int[] skillBaseLevel = new int[Skill.COUNT];
    /**
     * A skill level is [de]buffable.
     */
    public final int[] skillLevel = new int[Skill.COUNT];
    public final int[] skillExperience = new int[Skill.COUNT];
    public final int[] cameraModifierJitter = new int[5];
    public final boolean[] cameraModifierEnabled = new boolean[5];
    public final long[] ignoreName37 = new long[100];
    public final int[] cameraModifierWobbleSpeed = new int[5];
    public final CRC32 crc32 = new CRC32();
    public final int[] messageType = new int[100];
    public final String[] messageSender = new String[100];
    public final String[] messageText = new String[100];
    public static final int[] CHAT_COLORS = {0xffff00, 0xff0000, 65280, 65535, 0xff00ff, 0xffffff};
    public final int[] compassMaskLineOffsets = new int[33];
    public final int[] flameLineOffset = new int[256];
    public final FileStore[] filestores = new FileStore[5];
    public static final int MAX_CHATS = 50;
    public final int[] chatX = new int[MAX_CHATS];
    public final int[] chatY = new int[MAX_CHATS];
    public final int[] chatHeight = new int[MAX_CHATS];
    public final int[] chatWidth = new int[MAX_CHATS];
    public final int[] chatColors = new int[MAX_CHATS];
    public final int[] chatStyles = new int[MAX_CHATS];
    public final int[] chatTimers = new int[MAX_CHATS];
    public final String[] chats = new String[MAX_CHATS];
    public final int[] designColors = new int[5];
    public final int[] cameraModifierCycle = new int[5];
    public final int[] varCache = new int[2000];
    public final int[] minimapMaskLineOffsets = new int[151];
    public final int[] compassMaskLineLengths = new int[33];
    /**
     * Not an actual component, just a hacky fix (by Andy Grower) to use the same method to handle scrolling.
     *
     * @see #handleScrollInput(int, int, int, int, IfType, int, boolean, int)
     */
    public final IfType chatInterface = new IfType();
    public final int[] designIdentikits = new int[7];
    public final int[] archiveChecksum = new int[9];
    public final String[] playerOptions = new String[5];
    public final boolean[] playerOptionPushDown = new boolean[5];
    public final int[][][] levelChunkBitset = new int[4][13][13];
    public final int[] tabInterfaceID = {-1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1, -1};
    public final int[] cameraModifierWobbleScale = new int[5];
    public final int[] waveIDs = new int[50];
    public final Image8[] imageModIcons = new Image8[2];
    public final int[] minimapMaskLineLengths = new int[151];
    public final int[] messageIDs = new int[100];
    public final int[] waveLoops = new int[50];
    public final int[] waveDelay = new int[50];
    public int ignoreCount;
    public long sceneLoadStartTime;
    public int[][] bfsCost = new int[104][104];
    public int[] friendWorld = new int[200];
    public DoublyLinkedList[][][] levelObjStacks = new DoublyLinkedList[4][104][104];
    public int[] flameBuffer3;
    public int[] flameBuffer2;
    public volatile boolean flameActive = false;
    public Socket jaggrabSocket;
    public int titleScreenState;
    public Buffer chatBuffer = new Buffer(new byte[5000]);
    public NPCEntity[] npcs = new NPCEntity[16384];
    public int npcCount;
    public int[] npcIDs = new int[16384];
    public int entityRemovalCount;
    public int[] entityRemovalIDs = new int[1000];
    public int lastPacketType0;
    public int lastPacketType1;
    public int lastPacketType2;
    /**
     * This message is set when {@link #stickyChatInterfaceID} is not <code>-1</code> and a type <code>0</code> (system) message is received.
     *
     * @see #addMessage(int, String, String)
     */
    public String modalMessage;
    public int privateChatSetting;
    public final AudioPlayer audio = new AudioPlayer();
    public boolean waveEnabled = true;
    public int[] flameGradient;
    public int[] flameGradient0;
    public int[] flameGradient1;
    public int[] flameGradient2;
    public int hintType;
    /**
     * The active viewport interface id which is affected by input.
     */
    public int viewportInterfaceID = -1;
    public int cameraX;

    /**
     * Textures that {@link #updateTextures} scrolls: water and the like.
     */
    private static final int[] SCROLLING_TEXTURES = {17, 24, 34};
    /**
     * The frame of the game world being shown in HD mode, and the one being recorded.
     */
    private final HdScene[] hdScenes = {new HdScene(), new HdScene()};
    /**
     * Set while drawing between two ticks. The picture is all that may change then.
     */
    private boolean betweenTicks;
    /**
     * The camera in HD mode, which does not move in whole units.
     */
    private double exactCameraX;
    private double exactCameraY;
    private double exactCameraZ;
    private double exactCameraPitch;
    private double exactCameraYaw;
    /**
     * The camera as it was before the last tick, and the cycle of that tick, so that HD mode can show it
     * on its way.
     */
    private int previousOrbitX;
    private int previousOrbitZ;
    private int previousOrbitPitch;
    private int previousOrbitYaw;
    private int previousPitchClamp;
    private double previousZoom;
    private int previousCameraX;
    private int previousCameraY;
    private int previousCameraZ;
    private int previousCameraPitch;
    private int previousCameraYaw;
    private int previousCameraCycle = -1;
    /**
     * How far the camera is shaken from its place in HD mode, for each type of {@link #cameraModifierEnabled}.
     */
    private final int[] cameraShake = new int[5];
    private final int[] previousCameraShake = new int[5];
    public int cameraY;
    public int cameraZ;
    public int cameraPitch;
    public int cameraYaw;
    public int rights;
    public Image8 imageRedstone1v;
    public Image8 imageRedstone2v;
    public Image8 imageRedstone3v;
    public Image8 imageRedstone1hv;
    public Image8 imageRedstone2hv;
    public Image24 imageMapmarker0;
    public Image24 imageMapmarker1;
    public boolean jaggrabEnabled = true; // original value: false
    public int lastWaveID = -1;
    public int weightCarried;
    public MouseRecorder mouseRecorder;
    public volatile boolean flamesThread = false;
    public String reportAbuseInput = "";
    public int localPID = -1;
    public boolean menuVisible = false;
    public int lastHoveredInterfaceID;
    public String chatTyped = "";
    /**
     * Whether keys type into public chat. Off until Enter is pressed (the chatbox says "Press Enter
     * to Chat..."), so that keys can be hotkeys; sending a message, Enter on an empty line, or Esc
     * turns it off again.
     */
    public boolean chatInputActive;
    public PlayerEntity[] players = new PlayerEntity[MAX_PLAYER_COUNT];
    public int playerCount;
    public int[] playerIDs = new int[MAX_PLAYER_COUNT];
    public int entityUpdateCount;
    public int[] entityUpdateIDs = new int[MAX_PLAYER_COUNT];
    public Buffer[] playerAppearanceBuffer = new Buffer[MAX_PLAYER_COUNT];
    public int cameraAnticheatAngle;
    public int friendCount;
    public int friendlistStatus;
    public int[][] bfsDirection = new int[104][104];
    public DrawArea areaBackleft1;
    public DrawArea areaBackleft2;
    public DrawArea areaBackright1;
    public DrawArea areaBackright2;
    public DrawArea areaBacktop1;
    public DrawArea areaBackvmid1;
    public DrawArea areaBackvmid2;
    public DrawArea areaBackvmid3;
    public DrawArea areaBackhmid2;
    /**
     * @see #updateTextures(int)
     */
    public byte[] textureBuffer = new byte[16384];
    public int bankArrangeMode;
    public int crossX;
    public int crossY;
    public int crossCycle;
    public int crossMode;
    public int currentLevel;
    public boolean errorLoading = false;
    public int[][] tileLastOccupiedCycle = new int[104][104];
    /**
     * Goes up each time the entities are put in the scene; what {@link #tileLastOccupiedCycle} counts in.
     */
    private int occupiedCycle;
    public Image24 genderButtonImage0;
    public Image24 genderButtonImage1;
    public int hintPlayer;
    public int hintTileX;
    public int hintTileZ;
    public int hintHeight;
    public int hintOffsetX;
    public int hintOffsetZ;
    public int delta;
    public Scene scene;
    public Image8[] imageSideicons = new Image8[13];
    public int menuArea;
    public int menuX;
    public int menuY;
    public int menuWidth;
    public int menuHeight;
    public long inputFriendName37;
    public boolean _focused = true;
    public long[] friendName37 = new long[200];
    public int nextSong = -1;
    public volatile boolean flameThread = false;
    public int projectX = -1;
    public int projectY = -1;
    public Image8 imageTitlebox;
    public Image8 imageTitlebutton;
    public int[] varps = new int[2000];
    public boolean scrollGrabbed = false;
    public int chatCount;
    /**
     * Used to keep the camera from falling below the terrain.
     */
    public int cameraPitchClamp;
    public int minimapLevel = -1;
    public Image24[] imageHitmarks = new Image24[20];
    public int objDragCycles;
    /**
     * The max allowable distance away from the sides of a currently grabbed scrollbar grip before stopping input.
     */
    public int scrollInputPadding;
    public IsaacRandom randomIn;
    public Image24 imageMapedge;
    public String chatbackInput = "";
    public int daysSinceLastLogin;
    public int packetSize;
    public int packetType;
    public int idleNetCycles;
    public int heartbeatTimer;
    /**
     * Tells the client to disconnect instead of attempting to reestablish connection during a {@link #tryReconnect()}.
     * This is typically set to 250 (5 seconds) after {@link #idleCycles} has reached 4500 (90 seconds).
     *
     * @see #updateIdleCycles()
     * @see #tryReconnect()
     */
    public int idleTimeout;
    public DoublyLinkedList projectiles = new DoublyLinkedList();
    public int orbitCameraX;
    public int orbitCameraZ;
    public int sendCameraDelay;
    public boolean sendCamera = false;
    /**
     * A sticky interface which does not leave on input.
     */
    public int viewportOverlayInterfaceID = -1;
    public int minimapState;
    public int lastWriteDuplicates;
    public int sceneState;
    public Image8 imageScrollbar0;
    public Image8 imageScrollbar1;
    public int viewportHoveredInterfaceID;
    public Image8 imageBackbase1;
    public Image8 imageBackbase2;
    public Image8 imageBackhmid1;
    public boolean updateDesignModel = false;
    public Image24[] imageMapfunction = new Image24[100];
    public int sceneBaseTileX;
    public int sceneBaseTileZ;
    public int scenePrevBaseTileX;
    public int scenePrevBaseTileZ;
    /**
     * The login that is going on, or null.
     */
    private LoginAttempt loginAttempt;
    public int chatHoveredInterfaceID;
    public int flameGradientCycle0;
    public int flameGradientCycle1;
    /**
     * The sticky chatback interface, which can only be opened/closed by the server via packet 218.
     */
    public int stickyChatInterfaceID = -1;
    public int isMember;
    public boolean designGenderMale = true;
    public int sidebarHoveredInterfaceID;
    public String lastProgressMessage;
    public FileArchive archiveTitle;
    public int flashingTab = -1;
    public int multizone;
    public DoublyLinkedList spotanims = new DoublyLinkedList();
    public Image8[] imageMapscene = new Image8[100];
    public int waveCount;
    /**
     * Used for adding/removing friends/ignores and sending private messages.
     */
    public int socialAction;
    /**
     * The current container slot id the mouse is hovered over that belongs to {@link #hoveredSlotParentID}.
     */
    public int hoveredSlot;
    /**
     * The current component id the mouse is hovered over that the {@link #hoveredSlot} belongs to.
     */
    public int hoveredSlotParentID;
    public OnDemand ondemand;
    public int sceneCenterZoneX;
    public int sceneCenterZoneZ;
    public int activeMapFunctionCount;
    public int[] activeMapFunctionX = new int[1000];
    public int[] activeMapFunctionZ = new int[1000];
    public Image24 imageMapdot0;
    public Image24 imageMapdot1;
    public Image24 imageMapdot2;
    public Image24 imageMapdot3;
    public Image24 imageMapdot4;
    public int lastProgressPercent;
    /**
     * Set to <code>true</code> when the change region packet is received, and set to <code>false</code> when the player
     * sync packet is received. Used by {@link #checkScene()}.
     */
    public boolean awaitingSync = false;
    public String[] friendName = new String[200];
    public Buffer in = new Buffer(5000);
    /**
     * The interface id of the container that the obj being dragged belongs to.
     */
    public int objDragInterfaceID;
    /**
     * The slot the obj being dragged resides.
     */
    public int objDragSlot;
    /**
     * The area the object being dragged resides.
     * 1 = Viewport
     * 2 = Sidebar
     * 3 = Chatback
     */
    public int objDragArea;
    /**
     * The mouse x when an obj was pressed in a container.
     */
    public int objGrabX;
    /**
     * The mouse y when an obj was pressed in a container.
     */
    public int objGrabY;
    public int chatScrollOffset;
    public int[] menuParamA = new int[500];
    public int[] menuParamB = new int[500];
    public int[] menuAction = new int[500];
    public int[] menuParamC = new int[500];
    /**
     * Indexed by 317 slot: player head icon bits, hint arrows (2 and 7) and the multi-combat icon (1).
     * Entries can be null; see {@link HeadIcons}.
     */
    public Image24[] imageHeadicons = new Image24[HeadIcons.SLOTS];
    /**
     * Indexed by a player's head icon bit: the 317 slots, plus Retribution, Smite and Redemption on
     * bits 6, 1 and 2 (see {@link HeadIcons#loadPlayerSlots}). Entries can be null.
     */
    public Image24[] imagePlayerHeadicons = new Image24[HeadIcons.SLOTS];
    /**
     * Indexed by an NPC definition's head icon number. Entries can be null.
     */
    public Image24[] imageNpcHeadicons = new Image24[HeadIcons.SLOTS];

    public boolean redrawSideicons = false;
    public int systemUpdateTimer;
    public DrawArea imageTitle2;
    public DrawArea imageTitle3;
    public DrawArea imageTitle4;
    public DrawArea imageTitle0;
    public DrawArea imageTitle1;
    public DrawArea imageTitle5;
    public DrawArea imageTitle6;
    public DrawArea imageTitle7;
    public DrawArea imageTitle8;
    public int warnMembersInNonMembers;
    public String socialMessage = "";
    public Image24 imageCompass;
    public DrawArea areaBackbase1;
    public DrawArea areaBackbase2;
    public DrawArea areaBackhmid1;
    public int cameraAnticheatOffsetZ;
    public int menuSize;
    public int spellSelected;
    public int activeSpellID;
    public int activeSpellFlags;
    public String spellCaption;
    public Image24[] activeMapFunctions = new Image24[1000];
    public boolean withinTutorialIsland = false;
    public Image8 imageRedstone1;
    public Image8 imageRedstone2;
    public Image8 imageRedstone3;
    public Image8 imageRedstone1h;
    public Image8 imageRedstone2h;
    public int energy;
    public boolean pressedContinueOption = false;
    public Image24[] imageCrosses = new Image24[8];
    public boolean midiEnabled = true;
    public Image8[] imageRunes;
    public boolean redrawSidebar = false;
    public int unreadMessages;
    public boolean ingame = false;
    public boolean reportAbuseMuteOption = false;
    public boolean sceneInstanced = false;
    /**
     * When <code>true</code> will cause the camera to be overridden by the following cutscene fields.
     *
     * @see #applyCutscene()
     * @see #cutsceneSrcLocalTileX
     * @see #cutsceneSrcLocalTileZ
     * @see #cutsceneSrcHeight
     * @see #cutsceneMoveSpeed
     * @see #cutsceneMoveAcceleration
     * @see #cutsceneDstLocalTileX
     * @see #cutsceneDstLocalTileZ
     * @see #cutsceneDstHeight
     * @see #cutsceneRotateSpeed
     * @see #cutsceneRotateAcceleration
     */
    public boolean cutscene = false;
    /**
     * @see #cutscene
     */
    public int cutsceneSrcLocalTileX;
    /**
     * @see #cutscene
     */
    public int cutsceneSrcLocalTileZ;
    /**
     * @see #cutscene
     */
    public int cutsceneSrcHeight;
    /**
     * @see #cutscene
     */
    public int cutsceneMoveSpeed;
    /**
     * @see #cutscene
     */
    public int cutsceneMoveAcceleration;
    /**
     * @see #cutscene
     */
    public int cutsceneDstLocalTileX;
    /**
     * @see #cutscene
     */
    public int cutsceneDstLocalTileZ;
    /**
     * @see #cutscene
     */
    public int cutsceneDstHeight;
    /**
     * @see #cutscene
     */
    public int cutsceneRotateSpeed;
    /**
     * @see #cutscene
     */
    public int cutsceneRotateAcceleration;
    public DrawArea areaSidebar;
    public DrawArea areaMapback;
    public DrawArea areaViewport;
    public DrawArea areaChatback;
    public int daysSinceRecoveriesChanged;
    public Connection connection;
    public int messageCounter;
    public int minimapZoom;
    public long lastWaveStartTime;
    public String username = "";
    public String password = "";
    public int reportAbuseInterfaceID = -1;
    public DoublyLinkedList temporaryLocs = new DoublyLinkedList();
    public int[] areaChatbackOffsets;
    public int[] areaSidebarOffsets;
    public int[] areaViewportOffsets;
    public byte[][] sceneMapLandData;
    public int orbitCameraPitch = 128;
    /**
     * The closest and furthest the camera zooms, in clicks of the mouse wheel. Each click changes the
     * distance by a tenth, so these are 0.42 and 1.61 times the original distance. Being whole numbers,
     * they leave a wheel able to come back to exactly 0.
     */
    static final int MIN_CAMERA_ZOOM = -9;
    static final int MAX_CAMERA_ZOOM = 5;
    /**
     * Where the player has turned the zoom to; 0 is the original distance.
     */
    double cameraZoomTarget;
    /**
     * The zoom now, on its way to {@link #cameraZoomTarget}.
     */
    double cameraZoom;
    public int orbitCameraYaw;
    public int orbitCameraYawVelocity;
    public int orbitCameraPitchVelocity;
    public int sidebarInterfaceID = -1;
    public int[] flameBuffer0;
    public int[] flameBuffer1;
    public Buffer out = new Buffer(5000);
    public int lastAddress;
    public int splitPrivateChat;
    public Image8 imageInvback;
    public Image8 imageMapback;
    public Image8 imageChatback;
    public String[] menuOption = new String[500];
    public Image24 imageFlamesLeft;
    public Image24 imageFlamesRight;
    public int flameCycle;
    public int minimapAnticheatAngle;
    public int chatScrollHeight = 78;
    public String socialInput = "";
    public int dragCycles;
    public int[][][] levelHeightmap;
    public int titleLoginField;
    public long prevMousePressTime;
    public int selectedTab = 3;
    public int hintNPC;
    public boolean redrawChatback = false;
    public int chatbackInputType;
    public int song;
    public boolean songFading = true;
    public CollisionMap[] levelCollisionMap = new CollisionMap[4];
    public boolean redrawPrivacySettings = false;
    public int[] sceneMapIndex;
    public int[] sceneMapLandFile;
    public int[] sceneMapLocFile;
    public int lastWriteX;
    public int lastWriteY;
    public boolean objGrabThreshold = false;
    public int actionCycles;
    public int actionInterfaceID;
    public int actionSlot;
    public int actionArea;
    public byte[][] sceneMapLocData;
    public int tradeChatSetting;
    public int chatEffects;
    /**
     * No effect when set to <code>0</code>, otherwise block chats.
     */
    public int overrideChat;
    public boolean errorStarted = false;
    /**
     * Game mouse buttons option.
     * 0 = TWO
     * 1 = ONE
     */
    public int mouseButtonsOption;
    public boolean redrawTitleBackground = false;
    public boolean showSocialInput = false;
    public int lastWaveLength;
    public byte[][][] levelTileFlags;
    public int nextSongDelay;
    public int flagSceneTileX;
    public int flagSceneTileZ;
    public Image24 imageMinimap;
    public int tryMoveNearest;
    public int sceneCycle;
    public String loginMessage0 = "";
    public String loginMessage1 = "";
    public int baseX;
    public int baseZ;
    public int bytesIn;
    public int bytesOut;
    public BitmapFont fontPlain11;
    public BitmapFont fontPlain12;
    public BitmapFont fontBold12;
    public BitmapFont fontQuill8;
    public int flameCycle0;
    public int chatInterfaceID = -1;
    public int cameraAnticheatOffsetX;
    public int[] bfsStepX = new int[4000];
    public int[] bfsStepZ = new int[4000];
    public int objSelected;
    public int selectedObjSlot;
    public int selectedObjInterfaceID;
    public int selectedObjID;
    public String selectedObjName;
    public int publicChatSetting;
    public int lastWaveLoops = -1;

    public Game() {
    }

    @Override
    public void run() {
        if (flamesThread) {
            runFlames();
        } else {
            super.run();
        }
    }

    /**
     * The web address of the server.
     */
    public URI getCodeBase() {
        try {
            return new URI("http", null, server.isEmpty() ? "localhost" : server, 80 + portOffset, null, null, null);
        } catch (URISyntaxException e) {
            throw new IllegalStateException("Invalid server address: " + server, e);
        }
    }

    @Override
    public void load() throws IOException {
        drawProgress(20, "Starting up");

        if (started) {
            errorStarted = true;
            return;
        }

        started = true;

        if (Signlink.cache_dat != null) {
            for (int i = 0; i < 5; i++) {
                filestores[i] = new FileStore(MAX_CACHE_FILE_SIZE, Signlink.cache_dat, Signlink.cache_idx[i], i + 1);
            }
        }

        try {
            loadArchiveChecksums();

            archiveTitle = loadArchive(1, "title screen", "title", archiveChecksum[1], 25);
            fontPlain11 = new BitmapFont(archiveTitle, "p11_full", false);
            fontPlain12 = new BitmapFont(archiveTitle, "p12_full", false);
            fontBold12 = new BitmapFont(archiveTitle, "b12_full", false);
            fontQuill8 = new BitmapFont(archiveTitle, "q8_full", true);

            loadTitleBackground();
            loadTitleImages();

            FileArchive archiveConfig = loadArchive(2, "config", "config", archiveChecksum[2], 30);
            FileArchive archiveInterface = loadArchive(3, "interface", "interface", archiveChecksum[3], 35);
            FileArchive archiveMedia = loadArchive(4, "2d graphics", "media", archiveChecksum[4], 40);
            FileArchive archiveTextures = loadArchive(6, "textures", "textures", archiveChecksum[6], 45);
            FileArchive archiveWordenc = loadArchive(7, "chat system", "wordenc", archiveChecksum[7], 50);
            FileArchive archiveSounds = loadArchive(8, "sound effects", "sounds", archiveChecksum[8], 55);

            levelTileFlags = new byte[4][104][104];
            levelHeightmap = new int[4][105][105];
            scene = new Scene(104, 104, levelHeightmap, 4);

            for (int level = 0; level < 4; level++) {
                levelCollisionMap[level] = new CollisionMap(104, 104);
            }

            imageMinimap = new Image24(512, 512);

            FileArchive archiveVersionlist = loadArchive(5, "update list", "versionlist", archiveChecksum[5], 60);

            drawProgress(60, "Connecting to update server");

            ondemand = new OnDemand();
            ondemand.load(archiveVersionlist, this);

            SeqTransform.init(ondemand.getSeqFrameCount());
            Model.init(ondemand.getFileCount(0), ondemand);

            if (!lowmem) {
                song = 7;

                songFading = true;
                ondemand.request(2, song);
                awaitOnDemandRequests(60, "music");
            }

            drawProgress(65, "Requesting animations");

            int total = ondemand.getFileCount(1);

            for (int i = 0; i < total; i++) {
                if (ondemand.animIndex[i] != 0) {
                    ondemand.request(1, i);
                }
            }

            awaitOnDemandRequests(65, "animations");

            drawProgress(70, "Requesting models");

            total = ondemand.getFileCount(0);

            for (int i = 0; i < total; i++) {
                if ((ondemand.getModelFlags(i) & 1) != 0) {
                    ondemand.request(0, i);
                }
            }

            awaitOnDemandRequests(70, "models");

            if (filestores[0] != null) {
                drawProgress(75, "Requesting maps");

                ondemand.request(3, ondemand.getMapFile(0, 47, 48));
                ondemand.request(3, ondemand.getMapFile(1, 47, 48));
                ondemand.request(3, ondemand.getMapFile(0, 48, 48));
                ondemand.request(3, ondemand.getMapFile(1, 48, 48));
                ondemand.request(3, ondemand.getMapFile(0, 49, 48));
                ondemand.request(3, ondemand.getMapFile(1, 49, 48));
                ondemand.request(3, ondemand.getMapFile(0, 47, 47));
                ondemand.request(3, ondemand.getMapFile(1, 47, 47));
                ondemand.request(3, ondemand.getMapFile(0, 48, 47));
                ondemand.request(3, ondemand.getMapFile(1, 48, 47));
                ondemand.request(3, ondemand.getMapFile(0, 48, 148));
                ondemand.request(3, ondemand.getMapFile(1, 48, 148));

                awaitOnDemandRequests(75, "maps");
            }

            total = ondemand.getFileCount(0);

            for (int modelID = 0; modelID < total; modelID++) {
                int flags = ondemand.getModelFlags(modelID);
                byte priority = 0;
                if ((flags & 8) != 0) {
                    priority = 10;
                } else if ((flags & 0x20) != 0) {
                    priority = 9;
                } else if ((flags & 0x10) != 0) {
                    priority = 8;
                } else if ((flags & 0x40) != 0) {
                    priority = 7;
                } else if ((flags & 0x80) != 0) {
                    priority = 6;
                } else if ((flags & 2) != 0) {
                    priority = 5;
                } else if ((flags & 4) != 0) {
                    priority = 4;
                }

                if ((flags & 1) != 0) {
                    priority = 3;
                }

                if (priority != 0) {
                    ondemand.prefetch(priority, 0, modelID);
                }
            }
            ondemand.prefetchMaps(members);

            if (!lowmem) {
                int midiCount = ondemand.getFileCount(2);
                for (int midi = 1; midi < midiCount; midi++) {
                    if (ondemand.hasMidi(midi)) {
                        ondemand.prefetch((byte) 1, 2, midi);
                    }
                }
            }

            drawProgress(80, "Unpacking media");
            imageInvback = new Image8(archiveMedia, "invback", 0);
            imageChatback = new Image8(archiveMedia, "chatback", 0);
            imageMapback = new Image8(archiveMedia, "mapback", 0);
            imageBackbase1 = new Image8(archiveMedia, "backbase1", 0);
            imageBackbase2 = new Image8(archiveMedia, "backbase2", 0);
            imageBackhmid1 = new Image8(archiveMedia, "backhmid1", 0);
            for (int i = 0; i < 13; i++) {
                imageSideicons[i] = new Image8(archiveMedia, "sideicons", i);
            }
            imageCompass = new Image24(archiveMedia, "compass", 0);
            imageMapedge = new Image24(archiveMedia, "mapedge", 0);
            imageMapedge.crop();
            try {
                for (int i = 0; i < 100; i++) {
                    imageMapscene[i] = new Image8(archiveMedia, "mapscene", i);
                }
            } catch (Exception ignored) {
                // Expected: the loop stops at the first sprite the archive does not have.
            }
            try {
                for (int i = 0; i < 100; i++) {
                    imageMapfunction[i] = new Image24(archiveMedia, "mapfunction", i);
                }
            } catch (Exception ignored) {
                // Expected: the loop stops at the first sprite the archive does not have.
            }
            try {
                for (int i = 0; i < 20; i++) {
                    imageHitmarks[i] = new Image24(archiveMedia, "hitmarks", i);
                }
            } catch (Exception ignored) {
                // Expected: the loop stops at the first sprite the archive does not have.
            }
            imageHeadicons = HeadIcons.loadSlots(archiveMedia);
            imagePlayerHeadicons = HeadIcons.loadPlayerSlots(archiveMedia, imageHeadicons);
            imageNpcHeadicons = HeadIcons.loadNpcIcons(archiveMedia, imageHeadicons);
            imageMapmarker0 = new Image24(archiveMedia, "mapmarker", 0);
            imageMapmarker1 = new Image24(archiveMedia, "mapmarker", 1);
            for (int i = 0; i < 8; i++) {
                imageCrosses[i] = new Image24(archiveMedia, "cross", i);
            }
            imageMapdot0 = new Image24(archiveMedia, "mapdots", 0);
            imageMapdot1 = new Image24(archiveMedia, "mapdots", 1);
            imageMapdot2 = new Image24(archiveMedia, "mapdots", 2);
            imageMapdot3 = new Image24(archiveMedia, "mapdots", 3);
            imageMapdot4 = new Image24(archiveMedia, "mapdots", 4);
            imageScrollbar0 = new Image8(archiveMedia, "scrollbar", 0);
            imageScrollbar1 = new Image8(archiveMedia, "scrollbar", 1);
            imageRedstone1 = new Image8(archiveMedia, "redstone1", 0);
            imageRedstone2 = new Image8(archiveMedia, "redstone2", 0);
            imageRedstone3 = new Image8(archiveMedia, "redstone3", 0);
            imageRedstone1h = new Image8(archiveMedia, "redstone1", 0);
            imageRedstone1h.flipHorizontally();
            imageRedstone2h = new Image8(archiveMedia, "redstone2", 0);
            imageRedstone2h.flipHorizontally();
            imageRedstone1v = new Image8(archiveMedia, "redstone1", 0);
            imageRedstone1v.flipVertically();
            imageRedstone2v = new Image8(archiveMedia, "redstone2", 0);
            imageRedstone2v.flipVertically();
            imageRedstone3v = new Image8(archiveMedia, "redstone3", 0);
            imageRedstone3v.flipVertically();
            imageRedstone1hv = new Image8(archiveMedia, "redstone1", 0);
            imageRedstone1hv.flipHorizontally();
            imageRedstone1hv.flipVertically();
            imageRedstone2hv = new Image8(archiveMedia, "redstone2", 0);
            imageRedstone2hv.flipHorizontally();
            imageRedstone2hv.flipVertically();
            for (int i = 0; i < 2; i++) {
                imageModIcons[i] = new Image8(archiveMedia, "mod_icons", i);
            }
            areaBackleft1 = new DrawArea(new Image24(archiveMedia, "backleft1", 0));
            areaBackleft2 = new DrawArea(new Image24(archiveMedia, "backleft2", 0));
            areaBackright1 = new DrawArea(new Image24(archiveMedia, "backright1", 0));
            areaBackright2 = new DrawArea(new Image24(archiveMedia, "backright2", 0));
            areaBacktop1 = new DrawArea(new Image24(archiveMedia, "backtop1", 0));
            areaBackvmid1 = new DrawArea(new Image24(archiveMedia, "backvmid1", 0));
            areaBackvmid2 = new DrawArea(new Image24(archiveMedia, "backvmid2", 0));
            areaBackvmid3 = new DrawArea(new Image24(archiveMedia, "backvmid3", 0));
            areaBackhmid2 = new DrawArea(new Image24(archiveMedia, "backhmid2", 0));

            int red = (int) (Math.random() * 21D) - 10;
            int green = (int) (Math.random() * 21D) - 10;
            int blue = (int) (Math.random() * 21D) - 10;
            int value = (int) (Math.random() * 41D) - 20;

            for (int i = 0; i < 100; i++) {
                if (imageMapfunction[i] != null) {
                    imageMapfunction[i].translate(red + value, green + value, blue + value);
                }
                if (imageMapscene[i] != null) {
                    imageMapscene[i].translate(red + value, green + value, blue + value);
                }
            }

            drawProgress(83, "Unpacking textures");
            Draw3D.unpackTextures(archiveTextures);
            Draw3D.setBrightness(0.80000000000000004D);
            Draw3D.initPool(20);

            drawProgress(86, "Unpacking config");
            SeqType.unpack(archiveConfig);
            LocType.unpack(archiveConfig);
            FloType.unpack(archiveConfig);
            ObjType.unpack(archiveConfig);
            NPCType.unpack(archiveConfig);
            IdkType.unpack(archiveConfig);
            SpotAnimType.unpack(archiveConfig);
            VarpType.unpack(archiveConfig);
            VarbitType.unpack(archiveConfig);

            if (!lowmem) {
                drawProgress(90, "Unpacking sounds");
                SoundTrack.unpack(new Buffer(archiveSounds.read("sounds.dat")));
            }

            drawProgress(95, "Unpacking interfaces");
            IfType.unpack(archiveInterface, new BitmapFont[]{fontPlain11, fontPlain12, fontBold12, fontQuill8}, archiveMedia);

            drawProgress(100, "Preparing game engine");

            for (int y = 0; y < 33; y++) {
                int left = 999;
                int right = 0;
                for (int x = 0; x < 34; x++) {
                    if (imageMapback.pixels[x + (y * imageMapback.width)] == 0) {
                        if (left == 999) {
                            left = x;
                        }
                        continue;
                    }
                    if (left == 999) {
                        continue;
                    }
                    right = x;
                    break;
                }
                compassMaskLineOffsets[y] = left;
                compassMaskLineLengths[y] = right - left;
            }

            for (int y = 5; y < 156; y++) {
                int left = 999;
                int right = 0;
                for (int x = 25; x < 172; x++) {
                    if ((imageMapback.pixels[x + (y * imageMapback.width)] == 0) && ((x > 34) || (y > 34))) {
                        if (left == 999) {
                            left = x;
                        }
                        continue;
                    }
                    if (left == 999) {
                        continue;
                    }
                    right = x;
                    break;
                }
                minimapMaskLineOffsets[y - 5] = left - 25;
                minimapMaskLineLengths[y - 5] = right - left;
            }

            Draw3D.init3D(479, 96);
            areaChatbackOffsets = Draw3D.lineOffset;

            Draw3D.init3D(190, 261);
            areaSidebarOffsets = Draw3D.lineOffset;

            Draw3D.init3D(512, 334);
            areaViewportOffsets = Draw3D.lineOffset;

            Scene.init(512, 334);
            Censor.unpack(archiveWordenc);

            startThread(mouseRecorder = new MouseRecorder(this), "mouse-recorder", 10);

            LocEntity.game = this;
            LocType.game = this;
            NPCType.game = this;
            return;
        } catch (Exception exception) {
            if (state < 0) {
                return; // the window was closed
            }
            Signlink.reporterror("Loading failed at " + lastProgressPercent + "% (" + lastProgressMessage + ")", exception);
        }
        errorLoading = true;
    }

    /**
     * Waits until the update thread has brought everything that was requested. If it cannot reach the
     * server, it goes on trying, and so does this.
     */
    private void awaitOnDemandRequests(int progress, String what) throws IOException {
        int total = ondemand.remaining();

        while (ondemand.remaining() > 0) {
            int done = total - ondemand.remaining();

            if (ondemand.failCount > 0) {
                drawProgress(progress, "Connection error - Retrying");
            } else if (done > 0) {
                drawProgress(progress, "Loading " + what + " - " + done * 100 / total + "%");
            }

            handleOnDemandRequests();
            pause(100L);
        }
    }

    @Override
    public void update() throws IOException {
        if (errorStarted || errorLoading) {
            return;
        }
        loopCycle++;
        if (loginAttempt != null) {
            updateLogin();
        } else if (!ingame) {
            updateTitle();
        } else {
            play(this::updateGame);
        }
        handleOnDemandRequests();
    }

    /**
     * Runs a part of the game. If it fails, the player is logged out but can go on using the client.
     */
    private void play(Runnable part) {
        try {
            part.run();
        } catch (RuntimeException e) {
            Log.error("The game failed; logging out", e);
            // It may have been in the middle of drawing something.
            Draw3D.init3D(512, 334);
            Draw3D.jagged = true;
            Draw3D.alpha = 0;
            Scene.takingInput = false;
            logout();
            titleScreenState = 2;
            loginMessage0 = "The game has stopped because of an error.";
            loginMessage1 = "You can log in again.";
        }
    }

    @Override
    public void unload() {
        Signlink.reporterror = false;
        cancelLogin();
        if (connection != null) {
            connection.close(); // handles its own IOExceptions
        }
        connection = null;
        stopMidi();
        audio.close();
        if (mouseRecorder != null) {
            mouseRecorder.active = false;
            mouseRecorder = null;
        }
        if (ondemand != null) {
            ondemand.stop();
            ondemand = null;
        }
        chatBuffer = null;
        out = null;
        in = null;
        sceneMapIndex = null;
        sceneMapLandData = null;
        sceneMapLocData = null;
        sceneMapLandFile = null;
        sceneMapLocFile = null;
        levelHeightmap = null;
        levelTileFlags = null;
        scene = null;
        levelCollisionMap = null;
        bfsDirection = null;
        bfsCost = null;
        bfsStepX = null;
        bfsStepZ = null;
        textureBuffer = null;
        areaSidebar = null;
        areaMapback = null;
        areaViewport = null;
        areaChatback = null;
        areaBackbase1 = null;
        areaBackbase2 = null;
        areaBackhmid1 = null;
        areaBackleft1 = null;
        areaBackleft2 = null;
        areaBackright1 = null;
        areaBackright2 = null;
        areaBacktop1 = null;
        areaBackvmid1 = null;
        areaBackvmid2 = null;
        areaBackvmid3 = null;
        areaBackhmid2 = null;
        imageInvback = null;
        imageMapback = null;
        imageChatback = null;
        imageBackbase1 = null;
        imageBackbase2 = null;
        imageBackhmid1 = null;
        imageSideicons = null;
        imageRedstone1 = null;
        imageRedstone2 = null;
        imageRedstone3 = null;
        imageRedstone1h = null;
        imageRedstone2h = null;
        imageRedstone1v = null;
        imageRedstone2v = null;
        imageRedstone3v = null;
        imageRedstone1hv = null;
        imageRedstone2hv = null;
        imageCompass = null;
        imageHitmarks = null;
        imageHeadicons = null;
        imagePlayerHeadicons = null;
        imageNpcHeadicons = null;
        imageCrosses = null;
        imageMapdot0 = null;
        imageMapdot1 = null;
        imageMapdot2 = null;
        imageMapdot3 = null;
        imageMapdot4 = null;
        imageMapscene = null;
        imageMapfunction = null;
        tileLastOccupiedCycle = null;
        players = null;
        playerIDs = null;
        entityUpdateIDs = null;
        playerAppearanceBuffer = null;
        entityRemovalIDs = null;
        npcs = null;
        npcIDs = null;
        levelObjStacks = null;
        temporaryLocs = null;
        projectiles = null;
        spotanims = null;
        menuParamA = null;
        menuParamB = null;
        menuAction = null;
        menuParamC = null;
        menuOption = null;
        varps = null;
        activeMapFunctionX = null;
        activeMapFunctionZ = null;
        activeMapFunctions = null;
        imageMinimap = null;
        friendName = null;
        friendName37 = null;
        friendWorld = null;
        imageTitle0 = null;
        imageTitle1 = null;
        imageTitle2 = null;
        imageTitle3 = null;
        imageTitle4 = null;
        imageTitle5 = null;
        imageTitle6 = null;
        imageTitle7 = null;
        imageTitle8 = null;
        unloadTitle();
        LocType.unload();
        NPCType.unload();
        ObjType.unload();
        FloType.instances = null;
        IdkType.instances = null;
        IfType.instances = null;
        SeqType.instances = null;
        SpotAnimType.instances = null;
        SpotAnimType.modelCache = null;
        VarpType.instances = null;
        PlayerEntity.modelCache = null;
        Draw3D.unload();
        Scene.unload();
        Model.unload();
        SeqTransform.unload();
    }

    @Override
    public void draw() throws IOException {
        if (errorStarted || errorLoading) {
            drawError();
            return;
        }

        drawCycle++;

        if ((loginAttempt != null) && loginAttempt.reconnect) {
            return; // "Connection lost" stays on screen
        }

        if (!ingame) {
            drawTitleScreen(loginAttempt != null);
        } else {
            play(this::drawGame);
        }

        dragCycles = 0;
    }

    @Override
    public void refresh() {
        redrawTitleBackground = true;
    }

    @Override
    public void drawProgress(int percent, String message) throws IOException {
        lastProgressPercent = percent;
        lastProgressMessage = message;

        loadTitle();

        if (archiveTitle == null) {
            super.drawProgress(percent, message);
            return;
        }

        imageTitle4.bind();

        int x = 360;
        int y = 200;

        byte offsetY = 20;
        fontBold12.drawStringCenter("RuneScape is loading - please wait...", x / 2, (y / 2) - 26 - offsetY, 0xffffff);
        int midY = (y / 2) - 18 - offsetY;

        Draw2D.drawRect((x / 2) - 152, midY, 304, 34, 0x8c1111);
        Draw2D.drawRect((x / 2) - 151, midY + 1, 302, 32, 0);
        Draw2D.fillRect((x / 2) - 150, midY + 2, percent * 3, 30, 0x8c1111);
        Draw2D.fillRect(((x / 2) - 150) + (percent * 3), midY + 2, 300 - (percent * 3), 30, 0);

        fontBold12.drawStringCenter(message, x / 2, ((y / 2) + 5) - offsetY, 0xffffff);
        blit(imageTitle4, 202, 171);

        if (redrawTitleBackground) {
            redrawTitleBackground = false;

            if (!flameActive) {
                blit(imageTitle0, 0, 0);
                blit(imageTitle1, 637, 0);
            }

            blit(imageTitle2, 128, 0);
            blit(imageTitle3, 202, 371);
            blit(imageTitle5, 0, 265);
            blit(imageTitle6, 562, 265);
            blit(imageTitle7, 128, 171);
            blit(imageTitle8, 562, 171);
        }

        present();
    }

    public void stopMidi() {
        audio.stopSong();
    }

    public void loadArchiveChecksums() throws IOException {
        int wait = 5;

        archiveChecksum[8] = 0;

        while (archiveChecksum[8] == 0) {
            String s = "Unknown problem";
            drawProgress(20, "Connecting to web server");

            try {
                Buffer buffer = new Buffer(new byte[40]);
                try (DataInputStream in = openURL("crc" + (int) (Math.random() * 99999999D) + "-" + 317)) {
                    in.readFully(buffer.data, 0, 40);
                }

                for (int i = 0; i < 9; i++) {
                    archiveChecksum[i] = buffer.read32();
                }

                int expectedChecksum = buffer.read32();
                int calculatedChecksum = 1234;

                for (int i = 0; i < 9; i++) {
                    calculatedChecksum = (calculatedChecksum << 1) + archiveChecksum[i];
                }

                if (expectedChecksum != calculatedChecksum) {
                    s = "checksum problem";
                    archiveChecksum[8] = 0;
                }
            } catch (EOFException e) {
                s = "EOF problem";
                archiveChecksum[8] = 0;
            } catch (IOException e) {
                s = "connection problem";
                archiveChecksum[8] = 0;
            } catch (Exception e) {
                s = "logic problem";
                archiveChecksum[8] = 0;
                Signlink.reporterror("Fetching archive checksums failed", e);

                if (!Signlink.reporterror) {
                    return;
                }
            }

            if (archiveChecksum[8] == 0) {
                for (int remaining = wait; remaining > 0; remaining--) {
                    drawProgress(10, s + " - Will retry in " + remaining + " secs.");
                    pause(1000L);
                }

                wait *= 2;

                if (wait > 60) {
                    wait = 60;
                }

                jaggrabEnabled = !jaggrabEnabled;
            }
        }
    }

    public boolean isAddFriendOption(int option) {
        if (option < 0) {
            return false;
        }
        int action = menuAction[option];
        if (action >= 2000) {
            action -= 2000;
        }
        return action == 337;
    }

    public void drawChatback() {
        areaChatback.bind();
        Draw3D.lineOffset = areaChatbackOffsets;
        imageChatback.blit(0, 0);

        if (showSocialInput) {
            fontBold12.drawStringCenter(socialMessage, 239, 40, 0);
            fontBold12.drawStringCenter(socialInput + "*", 239, 60, 128);
        } else if (chatbackInputType == 1) {
            fontBold12.drawStringCenter("Enter amount:", 239, 40, 0);
            fontBold12.drawStringCenter(chatbackInput + "*", 239, 60, 128);
        } else if (chatbackInputType == 2) {
            fontBold12.drawStringCenter("Enter name:", 239, 40, 0);
            fontBold12.drawStringCenter(chatbackInput + "*", 239, 60, 128);
        } else if (modalMessage != null) {
            fontBold12.drawStringCenter(modalMessage, 239, 40, 0);
            fontBold12.drawStringCenter("Click to continue", 239, 60, 128);
        } else if (chatInterfaceID != -1) {
            drawParentInterface(IfType.instances[chatInterfaceID], 0, 0, 0);
        } else if (stickyChatInterfaceID != -1) {
            drawParentInterface(IfType.instances[stickyChatInterfaceID], 0, 0, 0);
        } else {
            drawChat();
        }

        if (menuVisible && (menuArea == 2)) {
            drawMenu();
        }

        blit(areaChatback, 17, 357);

        areaViewport.bind();
        Draw3D.lineOffset = areaViewportOffsets;
    }

    private void drawChat() {
        BitmapFont font = fontPlain12;
        int line = 0;
        Draw2D.setBounds(0, 0, 463, 77);

        for (int i = 0; i < 100; i++) {
            if (messageText[i] == null) {
                continue;
            }

            int type = messageType[i];
            int y = (70 - (line * 14)) + chatScrollOffset;
            String sender = messageSender[i];
            byte icon = 0;

            if ((sender != null) && sender.startsWith("@cr1@")) {
                sender = sender.substring(5);
                icon = 1;
            }

            if ((sender != null) && sender.startsWith("@cr2@")) {
                sender = sender.substring(5);
                icon = 2;
            }

            if (type == 0) {
                if ((y > 0) && (y < 110)) {
                    font.drawString(messageText[i], 4, y, 0);
                }
                line++;
            }

            if (((type == 1) || (type == 2)) && ((type == 1) || (publicChatSetting == 0) || ((publicChatSetting == 1) && isFriend(sender)))) {
                if ((y > 0) && (y < 110)) {
                    int x = 4;

                    if (icon == 1) {
                        imageModIcons[0].blit(x, y - 12);
                        x += 14;
                    }

                    if (icon == 2) {
                        imageModIcons[1].blit(x, y - 12);
                        x += 14;
                    }

                    font.drawString(sender + ":", x, y, 0);
                    x += font.stringWidthTaggable(sender) + 8;

                    font.drawString(messageText[i], x, y, 255);
                }
                line++;
            }

            if (((type == 3) || (type == 7)) && (splitPrivateChat == 0) && ((type == 7) || (privateChatSetting == 0) || ((privateChatSetting == 1) && isFriend(sender)))) {
                if ((y > 0) && (y < 110)) {
                    int x = 4;

                    font.drawString("From", x, y, 0);
                    x += font.stringWidthTaggable("From ");

                    if (icon == 1) {
                        imageModIcons[0].blit(x, y - 12);
                        x += 14;
                    }

                    if (icon == 2) {
                        imageModIcons[1].blit(x, y - 12);
                        x += 14;
                    }

                    font.drawString(sender + ":", x, y, 0);
                    x += font.stringWidthTaggable(sender) + 8;

                    font.drawString(messageText[i], x, y, 0x800000);
                }
                line++;
            }

            if ((type == 4) && ((tradeChatSetting == 0) || ((tradeChatSetting == 1) && isFriend(sender)))) {
                if ((y > 0) && (y < 110)) {
                    font.drawString(sender + " " + messageText[i], 4, y, 0x800080);
                }
                line++;
            }

            if ((type == 5) && (splitPrivateChat == 0) && (privateChatSetting < 2)) {
                if ((y > 0) && (y < 110)) {
                    font.drawString(messageText[i], 4, y, 0x800000);
                }
                line++;
            }

            if ((type == 6) && (splitPrivateChat == 0) && (privateChatSetting < 2)) {
                if ((y > 0) && (y < 110)) {
                    font.drawString("To " + sender + ":", 4, y, 0);
                    font.drawString(messageText[i], 12 + font.stringWidthTaggable("To " + sender), y, 0x800000);
                }
                line++;
            }

            if ((type == 8) && ((tradeChatSetting == 0) || ((tradeChatSetting == 1) && isFriend(sender)))) {
                if ((y > 0) && (y < 110)) {
                    font.drawString(sender + " " + messageText[i], 4, y, 0x7e3200);
                }
                line++;
            }
        }

        Draw2D.resetBounds();

        chatScrollHeight = (line * 14) + 7;

        if (chatScrollHeight < 78) {
            chatScrollHeight = 78;
        }

        drawScrollbar(463, 0, 77, chatScrollHeight, chatScrollHeight - chatScrollOffset - 77);

        String name;

        if ((localPlayer != null) && (localPlayer.name != null)) {
            name = localPlayer.name;
        } else {
            name = StringUtil.formatName(username);
        }

        font.drawString(name + ":", 4, 90, 0);
        if (chatInputActive) {
            font.drawString(chatTyped + "*", 6 + font.stringWidthTaggable(name + ": "), 90, 255);
        } else {
            font.drawString("Press Enter to Chat...", 6 + font.stringWidthTaggable(name + ": "), 90, 255);
        }
        Draw2D.drawLineX(0, 77, 479, 0);
    }

    private static final int DOWNLOAD_TIMEOUT_MS = 10_000;

    /**
     * The name or address of the server, from the start option {@code -Dclient.server}. Empty means this
     * computer.
     */
    static String server = System.getProperty("client.server", "").strip();

    /**
     * How long to wait for a server to accept a connection. Without it, connecting to an
     * unreachable host blocks for the operating system's default (over a minute on some systems).
     */
    public static final int CONNECT_TIMEOUT_MS = 10_000;

    /**
     * The largest cache file read from disk; bigger entries are treated as corrupt and downloaded
     * again. The 317 client used 500,000, but the 377 cache's config archive is 534,000 bytes, so
     * with that limit it was re-downloaded on every launch. Everything else in both caches is under
     * 300,000 bytes.
     */
    public static final int MAX_CACHE_FILE_SIZE = 2_000_000;

    public Socket openSocket(int port) throws IOException {
        IOException failure = null;
        for (InetAddress address : InetAddress.getAllByName(server)) {
            Socket socket = new Socket();
            try {
                socket.connect(new InetSocketAddress(address, port), CONNECT_TIMEOUT_MS);
                return socket;
            } catch (IOException e) {
                socket.close();
                failure = e;
            }
        }
        throw failure;
    }

    public void handleMouseInput() {
        if (objDragArea != 0) {
            return;
        }

        int button = super.mouseClickButton;

        if ((spellSelected == 1) && (super.mouseClickX >= 516) && (super.mouseClickY >= 160) && (super.mouseClickX <= 765) && (super.mouseClickY <= 205)) {
            button = 0;
        }

        if (menuVisible) {
            handleMenuInput(button);
        } else {
            if ((button == 1) && (menuSize > 0)) {
                int action = menuAction[menuSize - 1];
                switch (action) {
                    case 632, 78, 867, 431, 53, 74, 454, 539, 493, 847, 447, 1125 -> {
                        int objSlot = menuParamA[menuSize - 1];
                        int interfaceID = menuParamB[menuSize - 1];
                        IfType iface = IfType.instances[interfaceID];

                        if (iface.inventoryDraggable || iface.inventoryMoveReplaces) {
                            objGrabThreshold = false;
                            objDragCycles = 0;
                            objDragInterfaceID = interfaceID;
                            objDragSlot = objSlot;
                            objDragArea = 2;
                            objGrabX = super.mouseClickX;
                            objGrabY = super.mouseClickY;
                            if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
                                objDragArea = 1;
                            }
                            if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
                                objDragArea = 3;
                            }
                            return;
                        }
                    }
                }
            }

            if ((button == 1) && ((mouseButtonsOption == 1) || isAddFriendOption(menuSize - 1)) && (menuSize > 2)) {
                button = 2;
            }

            if ((button == 1) && (menuSize > 0)) {
                useMenuOption(menuSize - 1);
            }

            if ((button == 2) && (menuSize > 0)) {
                showContextMenu();
            }
        }
    }

    private void handleMenuInput(int button) {
        if (button != 1) {
            int mouseX = super.mouseX;
            int mouseY = super.mouseY;

            if (menuArea == 0) {
                mouseX -= 4;
                mouseY -= 4;
            } else if (menuArea == 1) {
                mouseX -= 553;
                mouseY -= 205;
            } else if (menuArea == 2) {
                mouseX -= 17;
                mouseY -= 357;
            }

            if ((mouseX < (menuX - 10)) || (mouseX > (menuX + menuWidth + 10)) || (mouseY < (menuY - 10)) || (mouseY > (menuY + menuHeight + 10))) {
                menuVisible = false;
                if (menuArea == 1) {
                    redrawSidebar = true;
                }
                if (menuArea == 2) {
                    redrawChatback = true;
                }
            }
        }

        if (button == 1) {
            int menuX = this.menuX;
            int menuY = this.menuY;
            int menuWidth = this.menuWidth;
            int mouseX = super.mouseClickX;
            int mouseY = super.mouseClickY;

            if (menuArea == 0) {
                mouseX -= 4;
                mouseY -= 4;
            } else if (menuArea == 1) {
                mouseX -= 553;
                mouseY -= 205;
            } else if (menuArea == 2) {
                mouseX -= 17;
                mouseY -= 357;
            }

            int option = -1;
            for (int i = 0; i < menuSize; i++) {
                int optionY = menuY + 31 + ((menuSize - 1 - i) * 15);

                if ((mouseX > menuX) && (mouseX < (menuX + menuWidth)) && (mouseY > (optionY - 13)) && (mouseY < (optionY + 3))) {
                    option = i;
                }
            }

            if (option != -1) {
                useMenuOption(option);
            }

            menuVisible = false;

            if (menuArea == 1) {
                redrawSidebar = true;
            } else if (menuArea == 2) {
                redrawChatback = true;
            }
        }
    }

    /**
     * @param fade true for area music (fades out the current song, then loops); false for a jingle.
     */
    public void playSong(boolean fade, byte[] data) {
        audio.playSong(data, fade);
    }

    public void buildScene() {
        try {
            minimapLevel = -1;

            spotanims.clear();
            projectiles.clear();

            Draw3D.clearTexels();

            clearCaches();
            scene.reset();

            for (int i = 0; i < 4; i++) {
                levelCollisionMap[i].reset();
            }

            clearTileFlags();

            SceneBuilder builder = new SceneBuilder(levelTileFlags, 104, 104, levelHeightmap);

            out.writeOp(0);

            if (sceneInstanced) {
                buildSceneInstanced(builder);
            } else {
                buildSceneStandard(builder);
            }

            out.writeOp(0);

            builder.build(levelCollisionMap, scene);
            areaViewport.bind();

            out.writeOp(0);

            if (lowmem) {
                scene.setMinLevel(SceneBuilder.minLevel);
            } else {
                scene.setMinLevel(0);
            }

            for (int x = 0; x < 104; x++) {
                for (int z = 0; z < 104; z++) {
                    sortObjStacks(x, z);
                }
            }

            clearTemporaryLocs();
        } catch (Exception e) {
            Log.error("Building the scene failed", e);
        }

        if (super.frame != null) {
            out.writeOp(210);
            out.write32(0x3F008EDD);
        }

        if (lowmem && (Signlink.cache_dat != null)) {
            int count = ondemand.getFileCount(0);
            for (int i = 0; i < count; i++) {
                if ((ondemand.getModelFlags(i) & 0x79) == 0) {
                    Model.unload(i);
                }
            }
        }

        Draw3D.initPool(20);
        ondemand.clearPrefetches();

        int minMapX = ((sceneCenterZoneX - 6) / 8) - 1;
        int maxMapX = ((sceneCenterZoneX + 6) / 8) + 1;
        int minMapZ = ((sceneCenterZoneZ - 6) / 8) - 1;
        int maxMapZ = ((sceneCenterZoneZ + 6) / 8) + 1;

        if (withinTutorialIsland) {
            minMapX = 49;
            maxMapX = 50;
            minMapZ = 49;
            maxMapZ = 50;
        }

        for (int mapX = minMapX; mapX <= maxMapX; mapX++) {
            for (int mapZ = minMapZ; mapZ <= maxMapZ; mapZ++) {
                if ((mapX == minMapX) || (mapX == maxMapX) || (mapZ == minMapZ) || (mapZ == maxMapZ)) {
                    int mapFile = ondemand.getMapFile(0, mapX, mapZ);
                    if (mapFile != -1) {
                        ondemand.prefetchSoon(3, mapFile);
                    }
                    int locFile = ondemand.getMapFile(1, mapX, mapZ);
                    if (locFile != -1) {
                        ondemand.prefetchSoon(3, locFile);
                    }
                }
            }
        }
    }

    private void buildSceneInstanced(SceneBuilder builder) {
        for (int level = 0; level < 4; level++) {
            for (int x = 0; x < 13; x++) {
                for (int z = 0; z < 13; z++) {
                    int chunk = levelChunkBitset[level][x][z];
                    if (chunk == -1) {
                        continue;
                    }
                    int mapLevel = (chunk >> 24) & 3;
                    int chunkRotation = (chunk >> 1) & 3;
                    int mapX = (chunk >> 14) & 0x3ff;
                    int mapZ = (chunk >> 3) & 0x7ff;
                    int mapID = ((mapX / 8) << 8) + (mapZ / 8);
                    for (int i = 0; i < sceneMapIndex.length; i++) {
                        if ((sceneMapIndex[i] != mapID) || (sceneMapLandData[i] == null)) {
                            continue;
                        }
                        builder.readChunkTiles(levelCollisionMap, sceneMapLandData[i], (mapX & 7) * 8, (mapZ & 7) * 8, mapLevel, chunkRotation, x * 8, z * 8, level);
                        break;
                    }
                }
            }
        }

        for (int chunkX = 0; chunkX < 13; chunkX++) {
            for (int chunkZ = 0; chunkZ < 13; chunkZ++) {
                int bitset = levelChunkBitset[0][chunkX][chunkZ];
                if (bitset == -1) {
                    builder.stitchHeightmap(chunkX * 8, chunkZ * 8, 8, 8);
                }
            }
        }

        out.writeOp(0);

        for (int level = 0; level < 4; level++) {
            for (int chunkX = 0; chunkX < 13; chunkX++) {
                for (int chunkZ = 0; chunkZ < 13; chunkZ++) {
                    int chunkBitset = levelChunkBitset[level][chunkX][chunkZ];
                    if (chunkBitset == -1) {
                        continue;
                    }
                    int mapLevel = (chunkBitset >> 24) & 3;
                    int mapRotation = (chunkBitset >> 1) & 3;
                    int mapX = (chunkBitset >> 14) & 0x3ff;
                    int mapZ = (chunkBitset >> 3) & 0x7ff;
                    int mapID = ((mapX / 8) << 8) + (mapZ / 8);
                    for (int i = 0; i < sceneMapIndex.length; i++) {
                        if ((sceneMapIndex[i] != mapID) || (sceneMapLocData[i] == null)) {
                            continue;
                        }
                        builder.readChunkLocs(levelCollisionMap, scene, mapLevel, mapRotation, (mapX & 7) * 8, (mapZ & 7) * 8, chunkX * 8, chunkZ * 8, sceneMapLocData[i], level);
                        break;
                    }
                }
            }
        }
    }

    private void buildSceneStandard(SceneBuilder builder) {
        int mapCount = sceneMapLandData.length;

        for (int i = 0; i < mapCount; i++) {
            byte[] data = sceneMapLandData[i];

            if (data != null) {
                int originX = ((sceneMapIndex[i] >> 8) * 64) - sceneBaseTileX;
                int originZ = ((sceneMapIndex[i] & 0xff) * 64) - sceneBaseTileZ;
                builder.readTiles(data, originZ, originX, (sceneCenterZoneX - 6) * 8, (sceneCenterZoneZ - 6) * 8, levelCollisionMap);
            }
        }

        for (int i = 0; i < mapCount; i++) {
            byte[] data = sceneMapLandData[i];
            if ((data == null) && (sceneCenterZoneZ < 800)) {
                int originX = ((sceneMapIndex[i] >> 8) * 64) - sceneBaseTileX;
                int originZ = ((sceneMapIndex[i] & 0xff) * 64) - sceneBaseTileZ;
                builder.stitchHeightmap(originX, originZ, 64, 64);
            }
        }

        out.writeOp(0);

        for (int i = 0; i < mapCount; i++) {
            byte[] data = sceneMapLocData[i];
            if (data != null) {
                int originX = ((sceneMapIndex[i] >> 8) * 64) - sceneBaseTileX;
                int originZ = ((sceneMapIndex[i] & 0xff) * 64) - sceneBaseTileZ;
                builder.readLocs(levelCollisionMap, scene, originX, originZ, data);
            }
        }
    }

    private void clearTileFlags() {
        for (int level = 0; level < 4; level++) {
            for (int x = 0; x < 104; x++) {
                for (int z = 0; z < 104; z++) {
                    levelTileFlags[level][x][z] = 0;
                }
            }
        }
    }

    public void clearCaches() {
        LocType.modelCacheStatic.clear();
        LocType.modelCacheDynamic.clear();
        NPCType.modelCache.clear();
        ObjType.modelCache.clear();
        ObjType.iconCache.clear();
        PlayerEntity.modelCache.clear();
        SpotAnimType.modelCache.clear();
    }

    public void createMinimap(int level) {
        int[] pixels = imageMinimap.pixels;

        Arrays.fill(pixels, 0);

        for (int z = 1; z < 103; z++) {
            int offset = 52 + (48 * 512) + ((103 - z) * 512 * 4);

            for (int x = 1; x < 103; x++) {
                if ((levelTileFlags[level][x][z] & 0x18) == 0) {
                    scene.drawMinimapTile(pixels, offset, 512, level, x, z);
                }

                if ((level < 3) && ((levelTileFlags[level + 1][x][z] & 8) != 0)) {
                    scene.drawMinimapTile(pixels, offset, 512, level + 1, x, z);
                }

                offset += 4;
            }
        }

        int wallRGB = 0xEEEEEE;
        int doorRGB = 0xEE0000;

        imageMinimap.bind();

        for (int z = 1; z < 103; z++) {
            for (int x = 1; x < 103; x++) {
                if ((levelTileFlags[level][x][z] & 0x18) == 0) {
                    drawMinimapLoc(z, wallRGB, x, doorRGB, level);
                }

                if ((level < 3) && ((levelTileFlags[level + 1][x][z] & 8) != 0)) {
                    drawMinimapLoc(z, wallRGB, x, doorRGB, level + 1);
                }
            }
        }

        areaViewport.bind();
        activeMapFunctionCount = 0;

        for (int tileX = 0; tileX < 104; tileX++) {
            for (int tileZ = 0; tileZ < 104; tileZ++) {
                int bitset = scene.getGroundDecorationBitset(currentLevel, tileX, tileZ);

                if (bitset == 0) {
                    continue;
                }

                bitset = (bitset >> 14) & 0x7fff;

                int func = LocType.get(bitset).mapfunctionIcon;

                if (func < 0) {
                    continue;
                }

                int stx = tileX;
                int stz = tileZ;

                if ((func != 22) && (func != 29) && (func != 34) && (func != 36) && (func != 46) && (func != 47) && (func != 48)) {
                    byte byte0 = 104;
                    byte byte1 = 104;
                    int[][] flags = levelCollisionMap[currentLevel].flags;
                    for (int i4 = 0; i4 < 10; i4++) {
                        int j4 = (int) (Math.random() * 4D);
                        if ((j4 == 0) && (stx > 0) && (stx > (tileX - 3)) && ((flags[stx - 1][stz] & 0x1280108) == 0)) {
                            stx--;
                        }
                        if ((j4 == 1) && (stx < (byte0 - 1)) && (stx < (tileX + 3)) && ((flags[stx + 1][stz] & 0x1280180) == 0)) {
                            stx++;
                        }
                        if ((j4 == 2) && (stz > 0) && (stz > (tileZ - 3)) && ((flags[stx][stz - 1] & 0x1280102) == 0)) {
                            stz--;
                        }
                        if ((j4 == 3) && (stz < (byte1 - 1)) && (stz < (tileZ + 3)) && ((flags[stx][stz + 1] & 0x1280120) == 0)) {
                            stz++;
                        }
                    }
                }
                activeMapFunctions[activeMapFunctionCount] = imageMapfunction[func];
                activeMapFunctionX[activeMapFunctionCount] = stx;
                activeMapFunctionZ[activeMapFunctionCount] = stz;
                activeMapFunctionCount++;
            }
        }
    }

    public void sortObjStacks(int x, int z) {
        DoublyLinkedList list = levelObjStacks[currentLevel][x][z];

        if (list == null) {
            scene.removeObjStack(currentLevel, x, z);
            return;
        }

        long topCost = Long.MIN_VALUE;

        ObjEntity topObj = null;
        ObjEntity bottomObj = null;
        ObjEntity middleObj = null;

        for (ObjEntity obj = (ObjEntity) list.peekFront(); obj != null; obj = (ObjEntity) list.prev()) {
            ObjType type = ObjType.get(obj.id);

            long cost = type.cost;

            if (type.stackable) {
                cost *= obj.count + 1L;
            }

            if (cost > topCost) {
                topCost = cost;
                topObj = obj;
            }
        }

        list.pushFront(topObj);

        for (ObjEntity obj = (ObjEntity) list.peekFront(); obj != null; obj = (ObjEntity) list.prev()) {
            if ((obj.id != topObj.id) && (bottomObj == null)) {
                bottomObj = obj;
            }
            if ((obj.id != topObj.id) && (obj.id != bottomObj.id) && (middleObj == null)) {
                middleObj = obj;
            }
        }

        int bitset = x + (z << 7) + 0x60000000;
        scene.addObjStack(topObj, bottomObj, middleObj, currentLevel, x, z, getHeightmapY(currentLevel, (x * 128) + 64, (z * 128) + 64), bitset);
    }

    public void pushNPCs(boolean important) {
        for (int i = 0; i < npcCount; i++) {
            NPCEntity npc = npcs[npcIDs[i]];
            int bitset = 0x20000000 + (npcIDs[i] << 14);

            if ((npc == null) || !npc.isVisible() || (npc.type.important != important)) {
                continue;
            }

            int x = npc.x >> 7;
            int z = npc.z >> 7;

            if ((x < 0) || (x >= 104) || (z < 0) || (z >= 104)) {
                continue;
            }

            if ((npc.size == 1) && ((npc.x & 0x7f) == 64) && ((npc.z & 0x7f) == 64)) {
                if (tileLastOccupiedCycle[x][z] == occupiedCycle) {
                    continue;
                }
                tileLastOccupiedCycle[x][z] = occupiedCycle;
            }

            if (!npc.type.interactable) {
                bitset += 0x80000000;
            }

            int padding = ((npc.size - 1) * 64) + 60;

            if (isHd()) {
                addMoving(npc, bitset, padding);
            } else {
                scene.addTemporary(npc, currentLevel, npc.x, npc.z, getHeightmapY(currentLevel, npc.x, npc.z), npc.yaw, bitset, npc.needsForwardDrawPadding, padding);
            }
        }
    }

    public boolean wavereplay() {
        return audio.replaySound();
    }

    public void handleInterfaceInput(IfType parent, int x, int y, int scrollPosition) {
        int mx = super.mouseX;
        int my = super.mouseY;

        if ((parent.type != IfType.TYPE_PARENT) || (parent.childID == null) || parent.hide) {
            return;
        }

        if ((mx < x) || (my < y) || (mx > (x + parent.width)) || (my > (y + parent.height))) {
            return;
        }

        int childCount = parent.childID.length;

        for (int i = 0; i < childCount; i++) {
            int childX = parent.childX[i] + x;
            int childZ = (parent.childY[i] + y) - scrollPosition;
            IfType child = IfType.instances[parent.childID[i]];

            childX += child.x;
            childZ += child.y;

            if (((child.delegateHover >= 0) || (child.hoverColor != 0)) && (mx >= childX) && (my >= childZ) && (mx < (childX + child.width)) && (my < (childZ + child.height))) {
                if (child.delegateHover >= 0) {
                    lastHoveredInterfaceID = child.delegateHover;
                } else {
                    lastHoveredInterfaceID = child.id;
                }
            }

            if (child.type == IfType.TYPE_PARENT) {
                handleInterfaceInput(child, childX, childZ, child.scrollPosition);

                if (child.scrollableHeight > child.height) {
                    handleScrollInput(childX + child.width, child.height, mx, my, child, childZ, true, child.scrollableHeight);
                }
            } else if (child.type == IfType.TYPE_INVENTORY) {
                handleInterfaceInventoryInput(childX, childZ, child);
            } else if ((mx >= childX) && (my >= childZ) && (mx < (childX + child.width)) && (my < (childZ + child.height))) {
                handleInterfaceOptionInput(child);
            }
        }
    }

    private void handleInterfaceOptionInput(IfType child) {
        if (child.optionType == IfType.OPTION_TYPE_STANDARD) {
            boolean override = false;

            if (child.contentType != 0) {
                override = handleSocialMenuOption(child);
            }

            if (!override) {
                addMenuOption(child.option, 315, 0, child.id, 0);
            }
        } else if (child.optionType == IfType.OPTION_TYPE_SPELL) {
            if (spellSelected == 0) {
                String prefix = child.spellAction;
                if (prefix.contains(" ")) {
                    prefix = prefix.substring(0, prefix.indexOf(" "));
                }
                addMenuOption(prefix + " @gre@" + child.spellName, 626, 0, child.id, 0);
            }
        } else if (child.optionType == IfType.OPTION_TYPE_CLOSE) {
            addMenuOption("Close", 200, 0, child.id, 0);
        } else if (child.optionType == IfType.OPTION_TYPE_TOGGLE) {
            addMenuOption(child.option, 169, 0, child.id, 0);
        } else if (child.optionType == IfType.OPTION_TYPE_SELECT) {
            addMenuOption(child.option, 646, 0, child.id, 0);
        } else if (child.optionType == IfType.OPTION_TYPE_CONTINUE) {
            if (!pressedContinueOption) {
                addMenuOption(child.option, 679, 0, child.id, 0);
            }
        }
    }

    private void handleInterfaceInventoryInput(int x, int y, IfType iface) {
        int slot = 0;

        for (int row = 0; row < iface.height; row++) {
            for (int col = 0; col < iface.width; col++) {
                int slotX = x + (col * (32 + iface.inventoryMarginX));
                int slotY = y + (row * (32 + iface.inventoryMarginY));

                if (slot < 20) {
                    slotX += iface.inventorySlotOffsetX[slot];
                    slotY += iface.inventorySlotOffsetY[slot];
                }

                if ((super.mouseX < slotX) || (super.mouseY < slotY) || (super.mouseX >= (slotX + 32)) || (super.mouseY >= (slotY + 32))) {
                    slot++;
                    continue;
                }

                hoveredSlot = slot;
                hoveredSlotParentID = iface.id;

                if (iface.inventorySlotObjID[slot] <= 0) {
                    slot++;
                    continue;
                }

                ObjType obj = ObjType.get(iface.inventorySlotObjID[slot] - 1);

                if ((objSelected == 1) && iface.inventoryInteractable) {
                    if ((iface.id != selectedObjInterfaceID) || (slot != selectedObjSlot)) {
                        addMenuOption("Use " + selectedObjName + " with @lre@" + obj.name, 870, slot, iface.id, obj.id);
                    }
                } else if ((spellSelected == 1) && iface.inventoryInteractable) {
                    if ((activeSpellFlags & 0x10) == 0x10) {
                        addMenuOption(spellCaption + " @lre@" + obj.name, 543, slot, iface.id, obj.id);
                    }
                } else {
                    if (iface.inventoryInteractable) {
                        for (int op = 4; op >= 3; op--) {
                            if ((obj.inventoryOptions != null) && (obj.inventoryOptions[op] != null)) {
                                addMenuOption(obj.inventoryOptions[op] + " @lre@" + obj.name, OBJ_IOP_ACTION[op], slot, iface.id, obj.id);
                            } else if (op == 4) {
                                addMenuOption("Drop @lre@" + obj.name, 847, slot, iface.id, obj.id);
                            }
                        }
                    }

                    if (iface.inventoryUsable) {
                        addMenuOption("Use @lre@" + obj.name, 447, slot, iface.id, obj.id);
                    }

                    if (iface.inventoryInteractable && (obj.inventoryOptions != null)) {
                        for (int op = 2; op >= 0; op--) {
                            if (obj.inventoryOptions[op] != null) {
                                addMenuOption(obj.inventoryOptions[op] + " @lre@" + obj.name, OBJ_IOP_ACTION[op], slot, iface.id, obj.id);
                            }
                        }
                    }

                    if (iface.inventoryOptions != null) {
                        for (int op = 4; op >= 0; op--) {
                            if (iface.inventoryOptions[op] != null) {
                                addMenuOption(iface.inventoryOptions[op] + " @lre@" + obj.name, INV_OP_ACTION[op], slot, iface.id, obj.id);
                            }
                        }
                    }

                    addMenuOption("Examine @lre@" + obj.name, 1125, slot, iface.id, obj.id);
                }
                slot++;
            }
        }
    }

    public void addMenuOption(String option, int action) {
        addMenuOption(option, action, 0, 0, 0);
    }

    /**
     * Adds a line to the menu, unless it is full. Many items in one place can do that.
     */
    public void addMenuOption(String option, int action, int a, int b, int c) {
        if (menuSize == menuOption.length) {
            return;
        }

        menuOption[menuSize] = option;
        menuAction[menuSize] = action;
        menuParamA[menuSize] = a;
        menuParamB[menuSize] = b;
        menuParamC[menuSize] = c;
        menuSize++;
    }

    public void drawScrollbar(int x, int y, int height, int scrollHeight, int scrollY) {
        imageScrollbar0.blit(x, y);
        imageScrollbar1.blit(x, (y + height) - 16);
        Draw2D.fillRect(x, y + 16, 16, height - 32, 0x23201b);
        int gripSize = ((height - 32) * height) / scrollHeight;
        if (gripSize < 8) {
            gripSize = 8;
        }
        int gripY = ((height - 32 - gripSize) * scrollY) / (scrollHeight - height);
        Draw2D.fillRect(x, y + 16 + gripY, 16, gripSize, 0x4d4233);
        Draw2D.drawLineY(x, y + 16 + gripY, gripSize, 0x766654);
        Draw2D.drawLineY(x + 1, y + 16 + gripY, gripSize, 0x766654);
        Draw2D.drawLineX(x, y + 16 + gripY, 16, 0x766654);
        Draw2D.drawLineX(x, y + 17 + gripY, 16, 0x766654);
        Draw2D.drawLineY(x + 15, y + 16 + gripY, gripSize, 0x332d25);
        Draw2D.drawLineY(x + 14, y + 17 + gripY, gripSize - 1, 0x332d25);
        Draw2D.drawLineX(x, y + 15 + gripY + gripSize, 16, 0x332d25);
        Draw2D.drawLineX(x + 1, y + 14 + gripY + gripSize, 15, 0x332d25);
    }

    public void readSyncNPCs() {
        entityRemovalCount = 0;
        entityUpdateCount = 0;

        readNPCs();
        readNewNPCs();
        readNPCUpdates();

        for (int k = 0; k < entityRemovalCount; k++) {
            int id = entityRemovalIDs[k];

            if (npcs[id].cycle != loopCycle) {
                npcs[id].type = null;
                npcs[id] = null;
            }
        }

        if (in.position != this.packetSize) {
            Signlink.reporterror(username + " size mismatch in getnpcpos - pos:" + in.position + " psize:" + this.packetSize);
            throw new RuntimeException("eek");
        }

        for (int i1 = 0; i1 < npcCount; i1++) {
            if (npcs[npcIDs[i1]] == null) {
                Signlink.reporterror(username + " null entry in npc list - pos:" + i1 + " size:" + npcCount);
                throw new RuntimeException("eek");
            }
        }
    }

    public void handleChatSettingsInput() {
        if (super.mouseClickButton == 1) {
            if ((super.mouseClickX >= 6) && (super.mouseClickX <= 106) && (super.mouseClickY >= 467) && (super.mouseClickY <= 499)) {
                publicChatSetting = (publicChatSetting + 1) % 4;
                redrawPrivacySettings = true;
                redrawChatback = true;
                out.writeOp(95);
                out.write8(publicChatSetting);
                out.write8(privateChatSetting);
                out.write8(tradeChatSetting);
            }
            if ((super.mouseClickX >= 135) && (super.mouseClickX <= 235) && (super.mouseClickY >= 467) && (super.mouseClickY <= 499)) {
                privateChatSetting = (privateChatSetting + 1) % 3;
                redrawPrivacySettings = true;
                redrawChatback = true;
                out.writeOp(95);
                out.write8(publicChatSetting);
                out.write8(privateChatSetting);
                out.write8(tradeChatSetting);
            }
            if ((super.mouseClickX >= 273) && (super.mouseClickX <= 373) && (super.mouseClickY >= 467) && (super.mouseClickY <= 499)) {
                tradeChatSetting = (tradeChatSetting + 1) % 3;
                redrawPrivacySettings = true;
                redrawChatback = true;
                out.writeOp(95);
                out.write8(publicChatSetting);
                out.write8(privateChatSetting);
                out.write8(tradeChatSetting);
            }
            if ((super.mouseClickX >= 412) && (super.mouseClickX <= 512) && (super.mouseClickY >= 467) && (super.mouseClickY <= 499)) {
                useReportAbuseOption("");
            }
        }
    }

    public void updateVarp(int varpID) {
        int type = VarpType.instances[varpID].type;

        if (type == 0) {
            return;
        }

        int varp = varps[varpID];

        if (type == 1) {
            if (varp == 1) {
                Draw3D.setBrightness(0.90000000000000002D);
            }
            if (varp == 2) {
                Draw3D.setBrightness(0.80000000000000004D);
            }
            if (varp == 3) {
                Draw3D.setBrightness(0.69999999999999996D);
            }
            if (varp == 4) {
                Draw3D.setBrightness(0.59999999999999998D);
            }
            ObjType.iconCache.clear();
            redrawTitleBackground = true;
        }

        if (type == 3) {
            boolean active = midiEnabled;

            if (varp == 0) {
                setMusicVolume(0);
                midiEnabled = true;
            }

            if (varp == 1) {
                setMusicVolume(-400);
                midiEnabled = true;
            }

            if (varp == 2) {
                setMusicVolume(-800);
                midiEnabled = true;
            }

            if (varp == 3) {
                setMusicVolume(-1200);
                midiEnabled = true;
            }

            if (varp == 4) {
                midiEnabled = false;
            }

            if ((midiEnabled != active) && !lowmem) {
                if (midiEnabled) {
                    song = nextSong;
                    songFading = true;
                    ondemand.request(2, song);
                } else {
                    stopMidi();
                }
                nextSongDelay = 0;
            }
        }

        if (type == 4) {
            if (varp == 0) {
                waveEnabled = true;
                setWaveVolume(0);
            }
            if (varp == 1) {
                waveEnabled = true;
                setWaveVolume(-400);
            }
            if (varp == 2) {
                waveEnabled = true;
                setWaveVolume(-800);
            }
            if (varp == 3) {
                waveEnabled = true;
                setWaveVolume(-1200);
            }
            if (varp == 4) {
                waveEnabled = false;
            }
        }

        if (type == 5) {
            mouseButtonsOption = varp;
        }

        if (type == 6) {
            chatEffects = varp;
        }

        if (type == 8) {
            splitPrivateChat = varp;
            redrawChatback = true;
        }

        if (type == 9) {
            bankArrangeMode = varp;
        }
    }

    public void draw2DEntityElements() {
        chatCount = 0;
        for (int index = -1; index < (playerCount + npcCount); index++) {
            PathingEntity entity;

            if (index == -1) {
                entity = localPlayer;
            } else if (index < playerCount) {
                entity = players[playerIDs[index]];
            } else {
                entity = npcs[npcIDs[index - playerCount]];
            }

            if ((entity == null) || !entity.isVisible()) {
                continue;
            }

            if (entity instanceof NPCEntity npc) {
                NPCType type = npc.type;
                if (type.overrides != null) {
                    type = type.getOverrideType();
                }
                if (type == null) {
                    continue;
                }
            }

            // The top screen row of the head icons and hint arrows drawn above this entity, so that
            // chat can be kept clear of them (see OverheadLayout).
            int iconsTop = OverheadLayout.NONE;

            if (index < playerCount) {
                PlayerEntity player = (PlayerEntity) entity;

                int y = 30;

                if (player.headicons != 0) {
                    projectFromGround(player, player.height + 15);

                    if (projectX > -1) {
                        for (int icon = 0; icon < 8; icon++) {
                            if ((player.headicons & (1 << icon)) != 0) {
                                if (drawHeadicon(imagePlayerHeadicons[icon], projectX - 12, projectY - y)) {
                                    iconsTop = Math.min(iconsTop, projectY - y);
                                }
                                // Each further icon goes above the last. This was y -= 25, which drew
                                // a second icon (skull and prayer) down over the health bar and head.
                                y += 25;
                            }
                        }
                    }
                }

                if ((index >= 0) && (hintType == 10) && (hintPlayer == playerIDs[index])) {
                    projectFromGround(player, player.height + 15);

                    if ((projectX > -1) && drawHeadicon(imageHeadicons[7], projectX - 12, projectY - y)) {
                        iconsTop = Math.min(iconsTop, projectY - y);
                    }
                }
            } else {
                NPCType type = ((NPCEntity) entity).type;

                if ((type.headicon >= 0) && (type.headicon < imageNpcHeadicons.length)) {
                    projectFromGround(entity, entity.height + 15);

                    if ((projectX > -1) && drawHeadicon(imageNpcHeadicons[type.headicon], projectX - 12, projectY - 30)) {
                        iconsTop = Math.min(iconsTop, projectY - 30);
                    }
                }
                if ((hintType == 1) && (hintNPC == npcIDs[index - playerCount])) {
                    projectFromGround(entity, entity.height + 15);
                    if ((projectX > -1) && (imageHeadicons[2] != null)) {
                        // The arrow blinks; count it in both phases so chat does not jump with it.
                        iconsTop = Math.min(iconsTop, projectY - 28);
                        if ((loopCycle % 20) < 10) {
                            imageHeadicons[2].draw(projectX - 12, projectY - 28);
                        }
                    }
                }
            }

            if ((entity.chat != null) && ((index >= playerCount) || (publicChatSetting == 0) || (publicChatSetting == 3) || ((publicChatSetting == 1) && isFriend(((PlayerEntity) entity).name)))) {
                projectFromGround(entity, entity.height);

                if ((projectX > -1) && (entity.combatCycle > loopCycle)) {
                    // The health bar is showing (drawHealth uses the same test): move chat above it
                    // and any head icons, instead of drawing the text over them.
                    int chatScreenX = projectX;
                    int chatScreenY = projectY;
                    projectFromGround(entity, entity.height + 15); // the bar's anchor
                    if (projectX > -1) {
                        int effectBelow = (chatEffects == 0) ? OverheadLayout.effectExtentBelow(entity.chatStyle) : 0;
                        chatScreenY = OverheadLayout.chatYWithHealthBar(chatScreenY, projectY, iconsTop, effectBelow);
                    }
                    projectX = chatScreenX;
                    projectY = chatScreenY;
                }

                if ((projectX > -1) && (chatCount < MAX_CHATS)) {
                    int slot = chatCount++;
                    chatWidth[slot] = fontBold12.stringWidth(entity.chat) / 2;
                    chatHeight[slot] = fontBold12.height;
                    chatX[slot] = projectX;
                    chatY[slot] = projectY;
                    chatColors[slot] = entity.chatColor;
                    chatStyles[slot] = entity.chatStyle;
                    chatTimers[slot] = entity.chatTimer;
                    chats[slot] = entity.chat;

                    // Effect adjustments for the message just stored. These used to index
                    // chatCount after the increment, i.e. the next (unused) slot, so they never
                    // applied, and with MAX_CHATS messages they indexed past the end of the arrays.
                    if ((chatEffects == 0) && (entity.chatStyle >= 1) && (entity.chatStyle <= 3)) {
                        // wave, wave2, shake: the text moves up and down, so stack it with room
                        chatHeight[slot] += 10;
                        chatY[slot] += OverheadLayout.EFFECT_BASELINE_SHIFT;
                    }

                    if ((chatEffects == 0) && (entity.chatStyle == 4)) {
                        chatWidth[slot] = 60; // scroll: drawn clipped to 100 pixels wide
                    }

                    if ((chatEffects == 0) && (entity.chatStyle == 5)) {
                        chatHeight[slot] += 5; // slide
                    }
                }
            }

            drawHealth(entity);
            drawHitmarks(entity);
        }
    }

    /**
     * Draws a head icon if the cache has it (a 377 cache lacks some 317 icons).
     *
     * @return whether it was drawn.
     */
    private static boolean drawHeadicon(Image24 icon, int x, int y) {
        if (icon == null) {
            return false;
        }
        icon.draw(x, y);
        return true;
    }

    private void drawHealth(PathingEntity entity) {
        if (entity.combatCycle > loopCycle) {
            projectFromGround(entity, entity.height + 15);

            if (projectX > -1) {
                int w = (entity.totalHealth == 0) ? 0 : ((entity.health * 30) / entity.totalHealth);

                if (w > 30) {
                    w = 30;
                }

                Draw2D.fillRect(projectX - 15, projectY - 3, w, 5, 65280);
                Draw2D.fillRect((projectX - 15) + w, projectY - 3, 30 - w, 5, 0xff0000);
            }
        }
    }

    private void drawHitmarks(PathingEntity entity) {
        for (int j = 0; j < 4; j++) {
            if (entity.damageCycle[j] <= loopCycle) {
                continue;
            }

            projectFromGround(entity, entity.height / 2);

            if (projectX > -1) {
                if (j == 1) {
                    projectY -= 20;
                }
                if (j == 2) {
                    projectX -= 15;
                    projectY -= 10;
                }
                if (j == 3) {
                    projectX += 15;
                    projectY -= 10;
                }
                imageHitmarks[entity.damageType[j]].draw(projectX - 12, projectY - 12);
                fontPlain11.drawStringCenter(String.valueOf(entity.damage[j]), projectX, projectY + 4, 0);
                fontPlain11.drawStringCenter(String.valueOf(entity.damage[j]), projectX - 1, projectY + 3, 0xffffff);
            }
        }
    }

    private void drawChats() {
        for (int i = 0; i < chatCount; i++) {
            int x = chatX[i];
            int y = chatY[i];
            int padding = chatWidth[i];
            int height = chatHeight[i];

            boolean sorting = true;

            while (sorting) {
                sorting = false;
                for (int j = 0; j < i; j++) {
                    if (((y + 2) > (chatY[j] - chatHeight[j])) && ((y - height) < (chatY[j] + 2)) && ((x - padding) < (chatX[j] + chatWidth[j])) && ((x + padding) > (chatX[j] - chatWidth[j])) && ((chatY[j] - chatHeight[j]) < y)) {
                        y = chatY[j] - chatHeight[j];
                        sorting = true;
                    }
                }
            }

            projectX = chatX[i];
            projectY = chatY[i] = y;

            String message = chats[i];

            if (chatEffects == 0) {
                int color = 0xffff00;

                if (chatColors[i] < 6) {
                    color = CHAT_COLORS[chatColors[i]];
                }

                if (chatColors[i] == 6) {
                    color = ((sceneCycle % 20) >= 10) ? 0xffff00 : 0xff0000;
                }

                if (chatColors[i] == 7) {
                    color = ((sceneCycle % 20) >= 10) ? 65535 : 255;
                }

                if (chatColors[i] == 8) {
                    color = ((sceneCycle % 20) >= 10) ? 0x80ff80 : 45056;
                }

                if (chatColors[i] == 9) {
                    int delta = 150 - chatTimers[i];

                    if (delta < 50) {
                        color = 0xff0000 + (1280 * delta);
                    } else if (delta < 100) {
                        color = 0xffff00 - (0x50000 * (delta - 50));
                    } else if (delta < 150) {
                        color = 65280 + (5 * (delta - 100));
                    }
                }

                if (chatColors[i] == 10) {
                    int delta = 150 - chatTimers[i];

                    if (delta < 50) {
                        color = 0xff0000 + (5 * delta);
                    } else if (delta < 100) {
                        color = 0xff00ff - (0x50000 * (delta - 50));
                    } else if (delta < 150) {
                        color = (255 + (0x50000 * (delta - 100))) - (5 * (delta - 100));
                    }
                }
                if (chatColors[i] == 11) {
                    int delta = 150 - chatTimers[i];

                    if (delta < 50) {
                        color = 0xffffff - (0x50005 * delta);
                    } else if (delta < 100) {
                        color = 65280 + (0x50005 * (delta - 50));
                    } else if (delta < 150) {
                        color = 0xffffff - (0x50000 * (delta - 100));
                    }
                }

                if (chatStyles[i] == 0) {
                    fontBold12.drawStringCenter(message, projectX, projectY + 1, 0);
                    fontBold12.drawStringCenter(message, projectX, projectY, color);
                }

                if (chatStyles[i] == 1) {
                    fontBold12.drawStringWave(message, projectX, projectY + 1, 0, sceneCycle);
                    fontBold12.drawStringWave(message, projectX, projectY, color, sceneCycle);
                }

                if (chatStyles[i] == 2) {
                    fontBold12.drawStringWave2(message, projectX, projectY + 1, 0, sceneCycle);
                    fontBold12.drawStringWave2(message, projectX, projectY, color, sceneCycle);
                }

                if (chatStyles[i] == 3) {
                    fontBold12.drawStringShake(message, projectX, projectY + 1, 0, sceneCycle, 150 - chatTimers[i]);
                    fontBold12.drawStringShake(message, projectX, projectY, color, sceneCycle, 150 - chatTimers[i]);
                }

                if (chatStyles[i] == 4) {
                    int w = fontBold12.stringWidth(message);
                    int offsetX = ((150 - chatTimers[i]) * (w + 100)) / 150;
                    Draw2D.setBounds(projectX - 50, 0, projectX + 50, 334);
                    fontBold12.drawString(message, (projectX + 50) - offsetX, projectY + 1, 0);
                    fontBold12.drawString(message, (projectX + 50) - offsetX, projectY, color);
                    Draw2D.resetBounds();
                }

                if (chatStyles[i] == 5) {
                    int delta = 150 - chatTimers[i];
                    int slide = 0;
                    if (delta < 25) {
                        slide = delta - 25;
                    } else if (delta > 125) {
                        slide = delta - 125;
                    }
                    Draw2D.setBounds(0, projectY - fontBold12.height - 1, 512, projectY + 5);
                    fontBold12.drawStringCenter(message, projectX, projectY + 1 + slide, 0);
                    fontBold12.drawStringCenter(message, projectX, projectY + slide, color);
                    Draw2D.resetBounds();
                }
            } else {
                fontBold12.drawStringCenter(message, projectX, projectY + 1, 0);
                fontBold12.drawStringCenter(message, projectX, projectY, 0xffff00);
            }
        }
    }

    public void removeFriend(long name37) {
        if (name37 == 0L) {
            return;
        }
        for (int i = 0; i < friendCount; i++) {
            if (friendName37[i] != name37) {
                continue;
            }
            friendCount--;
            redrawSidebar = true;
            for (int j = i; j < friendCount; j++) {
                friendName[j] = friendName[j + 1];
                friendWorld[j] = friendWorld[j + 1];
                friendName37[j] = friendName37[j + 1];
            }
            out.writeOp(215);
            out.write64(name37);
            break;
        }
    }

    public void drawSidebar() {
        areaSidebar.bind();
        Draw3D.lineOffset = areaSidebarOffsets;
        imageInvback.blit(0, 0);

        if (sidebarInterfaceID != -1) {
            drawParentInterface(IfType.instances[sidebarInterfaceID], 0, 0, 0);
        } else if (tabInterfaceID[selectedTab] != -1) {
            drawParentInterface(IfType.instances[tabInterfaceID[selectedTab]], 0, 0, 0);
        }

        if (menuVisible && (menuArea == 1)) {
            drawMenu();
        }

        blit(areaSidebar, 553, 205);
        areaViewport.bind();
        Draw3D.lineOffset = areaViewportOffsets;
    }

    public void updateTextures(int cycle) {
        if (lowmem) {
            return;
        }

        updateTexture(17, cycle);
        updateTexture(24, cycle);
        updateTexture(34, cycle);
    }

    private void updateTexture(int textureID, int cycle) {
        if (Draw3D.textureCycle[textureID] < cycle) {
            return;
        }

        Image8 texture = Draw3D.textures[textureID];

        int bottom = (texture.width * texture.height) - 1;
        int adjustment = texture.width * delta * 2; // moves texels down by 2 pixels

        byte[] buffer0 = texture.pixels;
        byte[] buffer1 = textureBuffer;

        for (int i = 0; i <= bottom; i++) {
            buffer1[i] = buffer0[(i - adjustment) & bottom];
        }

        texture.pixels = buffer1;
        textureBuffer = buffer0;

        // causes the texture to rebuild
        Draw3D.pushTexture(textureID);
    }

    public void updateEntityChats() {
        for (int i = -1; i < playerCount; i++) {
            int playerID;

            if (i == -1) {
                playerID = LOCAL_PLAYER_INDEX;
            } else {
                playerID = playerIDs[i];
            }

            PlayerEntity player = players[playerID];

            if ((player != null) && (player.chatTimer > 0)) {
                player.chatTimer--;
                if (player.chatTimer == 0) {
                    player.chat = null;
                }
            }
        }

        for (int i = 0; i < npcCount; i++) {
            int id = npcIDs[i];
            NPCEntity npc = npcs[id];

            if ((npc != null) && (npc.chatTimer > 0)) {
                npc.chatTimer--;
                if (npc.chatTimer == 0) {
                    npc.chat = null;
                }
            }
        }
    }

    /**
     * Applies the cutscene camera properties to the main camera.
     *
     * @see #cutscene
     */
    public void applyCutscene() {
        // the following code updates the position of the camera
        int x = (cutsceneSrcLocalTileX * 128) + 64;
        int z = (cutsceneSrcLocalTileZ * 128) + 64;
        int y = getHeightmapY(currentLevel, x, z) - cutsceneSrcHeight;

        if (cameraX < x) {
            cameraX += cutsceneMoveSpeed + (((x - cameraX) * cutsceneMoveAcceleration) / 1000);
            if (cameraX > x) {
                cameraX = x;
            }
        }
        if (cameraX > x) {
            cameraX -= cutsceneMoveSpeed + (((cameraX - x) * cutsceneMoveAcceleration) / 1000);
            if (cameraX < x) {
                cameraX = x;
            }
        }
        if (cameraY < y) {
            cameraY += cutsceneMoveSpeed + (((y - cameraY) * cutsceneMoveAcceleration) / 1000);
            if (cameraY > y) {
                cameraY = y;
            }
        }
        if (cameraY > y) {
            cameraY -= cutsceneMoveSpeed + (((cameraY - y) * cutsceneMoveAcceleration) / 1000);
            if (cameraY < y) {
                cameraY = y;
            }
        }
        if (cameraZ < z) {
            cameraZ += cutsceneMoveSpeed + (((z - cameraZ) * cutsceneMoveAcceleration) / 1000);
            if (cameraZ > z) {
                cameraZ = z;
            }
        }
        if (cameraZ > z) {
            cameraZ -= cutsceneMoveSpeed + (((cameraZ - z) * cutsceneMoveAcceleration) / 1000);
            if (cameraZ < z) {
                cameraZ = z;
            }
        }

        // the following code updates the angle of the camera

        x = (cutsceneDstLocalTileX * 128) + 64;
        z = (cutsceneDstLocalTileZ * 128) + 64;
        y = getHeightmapY(currentLevel, x, z) - cutsceneDstHeight;

        int deltaX = x - cameraX;
        int deltaY = y - cameraY;
        int deltaZ = z - cameraZ;

        int distance = (int) Math.sqrt((deltaX * deltaX) + (deltaZ * deltaZ));
        int pitch = (int) (Math.atan2(deltaY, distance) * 325.94900000000001D) & 0x7ff;
        int yaw = (int) (Math.atan2(deltaX, deltaZ) * -325.94900000000001D) & 0x7ff;

        if (pitch < 128) {
            pitch = 128;
        }

        if (pitch > 383) {
            pitch = 383;
        }

        if (cameraPitch < pitch) {
            cameraPitch += cutsceneRotateSpeed + (((pitch - cameraPitch) * cutsceneRotateAcceleration) / 1000);
            if (cameraPitch > pitch) {
                cameraPitch = pitch;
            }
        }

        if (cameraPitch > pitch) {
            cameraPitch -= cutsceneRotateSpeed + (((cameraPitch - pitch) * cutsceneRotateAcceleration) / 1000);
            if (cameraPitch < pitch) {
                cameraPitch = pitch;
            }
        }

        int deltaYaw = yaw - cameraYaw;

        if (deltaYaw > 1024) {
            deltaYaw -= 2048;
        }

        if (deltaYaw < -1024) {
            deltaYaw += 2048;
        }

        if (deltaYaw > 0) {
            cameraYaw += cutsceneRotateSpeed + ((deltaYaw * cutsceneRotateAcceleration) / 1000);
            cameraYaw &= 0x7ff;
        }

        if (deltaYaw < 0) {
            cameraYaw -= cutsceneRotateSpeed + ((-deltaYaw * cutsceneRotateAcceleration) / 1000);
            cameraYaw &= 0x7ff;
        }

        int tmp = yaw - cameraYaw;

        if (tmp > 1024) {
            tmp -= 2048;
        }

        if (tmp < -1024) {
            tmp += 2048;
        }

        if (((tmp < 0) && (deltaYaw > 0)) || ((tmp > 0) && (deltaYaw < 0))) {
            cameraYaw = yaw;
        }
    }

    public void drawMenu() {
        int x = menuX;
        int y = menuY;
        int w = menuWidth;
        int h = menuHeight;
        int background = 0x5d5447;

        Draw2D.fillRect(x, y, w, h, background);
        Draw2D.fillRect(x + 1, y + 1, w - 2, 16, 0);
        Draw2D.drawRect(x + 1, y + 18, w - 2, h - 19, 0);
        fontBold12.drawString("Choose Option", x + 3, y + 14, background);

        int mouseX = super.mouseX;
        int mouseY = super.mouseY;

        if (menuArea == 0) {
            mouseX -= 4;
            mouseY -= 4;
        }

        if (menuArea == 1) {
            mouseX -= 553;
            mouseY -= 205;
        }

        if (menuArea == 2) {
            mouseX -= 17;
            mouseY -= 357;
        }

        for (int i = 0; i < menuSize; i++) {
            int optionY = y + 31 + ((menuSize - 1 - i) * 15);
            int rgb = 0xffffff;

            if ((mouseX > x) && (mouseX < (x + w)) && (mouseY > (optionY - 13)) && (mouseY < (optionY + 3))) {
                rgb = 0xffff00;
            }

            fontBold12.drawStringTaggable(menuOption[i], x + 3, optionY, rgb, true);
        }
    }

    public void addFriend(long name37) {
        if (name37 == 0L) {
            return;
        }
        if ((friendCount >= 100) && (isMember != 1)) {
            addMessage(0, "", "Your friendlist is full. Max of 100 for free users, and 200 for members");
            return;
        }
        if (friendCount >= 200) {
            addMessage(0, "", "Your friendlist is full. Max of 100 for free users, and 200 for members");
            return;
        }
        String s = StringUtil.formatName(StringUtil.fromBase37(name37));
        for (int i = 0; i < friendCount; i++) {
            if (friendName37[i] == name37) {
                addMessage(0, "", s + " is already on your friend list");
                return;
            }
        }
        for (int j = 0; j < ignoreCount; j++) {
            if (ignoreName37[j] == name37) {
                addMessage(0, "", "Please remove " + s + " from your ignore list first");
                return;
            }
        }
        if (!s.equals(localPlayer.name)) {
            friendName[friendCount] = s;
            friendName37[friendCount] = name37;
            friendWorld[friendCount] = 0;
            friendCount++;
            redrawSidebar = true;
            out.writeOp(188);
            out.write64(name37);
        }
    }

    /**
     * {@link #getHeightmapY} without rounding.
     */
    double getExactHeight(int level, double sceneX, double sceneZ) {
        int tileX = (int) Math.floor(sceneX / 128);
        int tileZ = (int) Math.floor(sceneZ / 128);

        if ((tileX < 0) || (tileZ < 0) || (tileX > 103) || (tileZ > 103)) {
            return 0;
        }

        if ((level < 3) && ((levelTileFlags[1][tileX][tileZ] & 2) == 2)) {
            level++;
        }

        int[][] heights = levelHeightmap[level];
        double east = (sceneX / 128) - tileX;
        double north = (sceneZ / 128) - tileZ;
        double south = Between.value(heights[tileX][tileZ], heights[tileX + 1][tileZ], east);
        return Between.value(south, Between.value(heights[tileX][tileZ + 1], heights[tileX + 1][tileZ + 1], east), north);
    }

    public int getHeightmapY(int level, int sceneX, int sceneZ) {
        int tileX = sceneX >> 7;
        int tileZ = sceneZ >> 7;

        if ((tileX < 0) || (tileZ < 0) || (tileX > 103) || (tileZ > 103)) {
            return 0;
        }

        int realLevel = level;

        if ((realLevel < 3) && ((levelTileFlags[1][tileX][tileZ] & 2) == 2)) {
            realLevel++;
        }

        int tileLocalX = sceneX & 0x7f; // the coordinate within the tile 0..127
        int tileLocalZ = sceneZ & 0x7f;
        int y00 = ((levelHeightmap[realLevel][tileX][tileZ] * (128 - tileLocalX)) + (levelHeightmap[realLevel][tileX + 1][tileZ] * tileLocalX)) >> 7;
        int y11 = ((levelHeightmap[realLevel][tileX][tileZ + 1] * (128 - tileLocalX)) + (levelHeightmap[realLevel][tileX + 1][tileZ + 1] * tileLocalX)) >> 7;
        return ((y00 * (128 - tileLocalZ)) + (y11 * tileLocalZ)) >> 7;
    }

    public void logout() {
        cancelLogin();
        if (connection != null) {
            connection.close(); // handles its own IOExceptions
        }
        connection = null;
        chatInputActive = false;
        ingame = false;
        titleScreenState = 0;
        username = "";
        password = "";
        clearCaches();
        scene.reset();
        for (int i = 0; i < 4; i++) {
            levelCollisionMap[i].reset();
        }
        stopMidi();
        nextSong = -1;
        song = -1;
        nextSongDelay = 0;
    }

    public void validateCharacterDesign() {
        updateDesignModel = true;
        for (int part = 0; part < 7; part++) {
            designIdentikits[part] = -1;
            for (int kit = 0; kit < IdkType.count; kit++) {
                if (IdkType.instances[kit].selectable || (IdkType.instances[kit].type != (part + (designGenderMale ? 0 : 7)))) {
                    continue;
                }
                designIdentikits[part] = kit;
                break;
            }
        }
    }

    public void readNewNPCs() {
        while ((in.bitPosition + 21) < (this.packetSize * 8)) {
            int id = in.readN(14);

            if (id == 16383) {
                break;
            }

            if (npcs[id] == null) {
                npcs[id] = new NPCEntity();
            }

            NPCEntity npc = npcs[id];
            npcIDs[npcCount++] = id;
            npc.cycle = loopCycle;

            int z = in.readN(5);
            int x = in.readN(5);

            if (z > 15) {
                z -= 32;
            }

            if (x > 15) {
                x -= 32;
            }

            int teleport = in.readN(1);
            int typeID = in.readN(12);

            if (in.readN(1) == 1) {
                entityUpdateIDs[entityUpdateCount++] = id;
            }

            if (isKnown("NPC", typeID, NPCType.count)) {
                setType(npc, NPCType.get(typeID));
            } else {
                npc.type = null; // there, but not visible
            }

            npc.move(localPlayer.pathTileX[0] + x, localPlayer.pathTileZ[0] + z, teleport == 1);
        }
    }

    public void pushPlayers(boolean local) {
        if (((localPlayer.x >> 7) == flagSceneTileX) && ((localPlayer.z >> 7) == flagSceneTileZ)) {
            flagSceneTileX = 0;
        }

        int count = this.playerCount;

        if (local) {
            count = 1;
        }

        for (int i = 0; i < count; i++) {
            PlayerEntity player;
            int index;

            if (local) {
                player = localPlayer;
                index = LOCAL_PLAYER_INDEX << 14;
            } else {
                player = players[playerIDs[i]];
                index = playerIDs[i] << 14;
            }

            if ((player == null) || !player.isVisible()) {
                continue;
            }

            player.lowmem = ((lowmem && (this.playerCount > 50)) || (this.playerCount > 200)) && !local && (player.secondarySeqID == player.seqStandID);

            int stx = player.x >> 7;
            int stz = player.z >> 7;

            if ((stx < 0) || (stx >= 104) || (stz < 0) || (stz >= 104)) {
                continue;
            }

            if ((player.locModel != null) && (loopCycle >= player.locStartCycle) && (loopCycle < player.locStopCycle)) {
                player.lowmem = false;
                player.y = getHeightmapY(currentLevel, player.x, player.z);
                scene.addTemporary(player, currentLevel, player.minSceneTileX, player.minSceneTileZ, player.maxSceneTileX, player.maxSceneTileZ, player.x, player.z, player.y, player.yaw, index);
                continue;
            }

            if (((player.x & 0x7f) == 64) && ((player.z & 0x7f) == 64)) {
                if (tileLastOccupiedCycle[stx][stz] == occupiedCycle) {
                    continue;
                }
                tileLastOccupiedCycle[stx][stz] = occupiedCycle;
            }

            player.y = getHeightmapY(currentLevel, player.x, player.z);

            if (isHd()) {
                addMoving(player, index, 60);
            } else {
                scene.addTemporary(player, currentLevel, player.x, player.z, player.y, player.yaw, index, player.needsForwardDrawPadding, 60);
            }
        }
    }

    /**
     * Puts a player or NPC in the scene for HD mode, on its way from the last tick to this one.
     */
    private void addMoving(PathingEntity entity, int bitset, int padding) {
        double x = entity.drawX(tickFraction);
        double z = entity.drawZ(tickFraction);
        // Not the exact height rounded, but the whole one that LD mode uses, so that the mouse finds the
        // same things.
        int wholeY = getHeightmapY(currentLevel, (int) Math.round(x), (int) Math.round(z));
        scene.addMoving(entity, currentLevel, x, z, getExactHeight(currentLevel, x, z), wholeY, entity.drawYaw(tickFraction), bitset, entity.needsForwardDrawPadding, padding);
    }

    /**
     * Handles an interface action.
     *
     * @param iface the interface.
     * @return <code>false</code> to suppress packet 185.
     */
    public boolean handleInterfaceAction(IfType iface) {
        int type = iface.contentType;

        if (friendlistStatus == 2) {
            if (type == 201) {
                redrawChatback = true;
                chatbackInputType = 0;
                showSocialInput = true;
                socialInput = "";
                socialAction = 1;
                socialMessage = "Enter name of friend to add to list";
            }
            if (type == 202) {
                redrawChatback = true;
                chatbackInputType = 0;
                showSocialInput = true;
                socialInput = "";
                socialAction = 2;
                socialMessage = "Enter name of friend to delete from list";
            }
        }
        if (type == 205) {
            idleTimeout = 250;
            return true;
        }
        if (type == 501) {
            redrawChatback = true;
            chatbackInputType = 0;
            showSocialInput = true;
            socialInput = "";
            socialAction = 4;
            socialMessage = "Enter name of player to add to list";
        }
        if (type == 502) {
            redrawChatback = true;
            chatbackInputType = 0;
            showSocialInput = true;
            socialInput = "";
            socialAction = 5;
            socialMessage = "Enter name of player to delete from list";
        }
        if ((type >= 300) && (type <= 313)) {
            int part = (type - 300) / 2;
            int direction = type & 1;
            int kit = designIdentikits[part];

            if (kit != -1) {
                do {
                    if ((direction == 0) && (--kit < 0)) {
                        kit = IdkType.count - 1;
                    }
                    if ((direction == 1) && (++kit >= IdkType.count)) {
                        kit = 0;
                    }
                } while (IdkType.instances[kit].selectable || (IdkType.instances[kit].type != (part + (designGenderMale ? 0 : 7))));

                designIdentikits[part] = kit;
                updateDesignModel = true;
            }
        }
        if ((type >= 314) && (type <= 323)) {
            int part = (type - 314) / 2;
            int direction = type & 1;
            int color = designColors[part];

            if ((direction == 0) && (--color < 0)) {
                color = designPartColor[part].length - 1;
            }

            if ((direction == 1) && (++color >= designPartColor[part].length)) {
                color = 0;
            }

            designColors[part] = color;
            updateDesignModel = true;
        }
        if ((type == 324) && !designGenderMale) {
            designGenderMale = true;
            validateCharacterDesign();
        }
        if ((type == 325) && designGenderMale) {
            designGenderMale = false;
            validateCharacterDesign();
        }
        if (type == 326) {
            out.writeOp(101);
            out.write8(designGenderMale ? 0 : 1);
            for (int i = 0; i < 7; i++) {
                out.write8(designIdentikits[i]);
            }
            for (int i = 0; i < 5; i++) {
                out.write8(designColors[i]);
            }
            return true;
        }
        if ((type >= 601) && (type <= 612)) {
            closeInterfaces();
            if (reportAbuseInput.length() > 0) {
                out.writeOp(218);
                out.write64(StringUtil.toBase37(reportAbuseInput));
                out.write8(type - 601);
                out.write8(reportAbuseMuteOption ? 1 : 0);
            }
        }
        return false;
    }

    public void readPlayerUpdates() {
        for (int i = 0; i < entityUpdateCount; i++) {
            int playerID = entityUpdateIDs[i];
            PlayerEntity player = players[playerID];
            int updates = in.readU8();

            if ((updates & 0x40) != 0) {
                updates += in.readU8() << 8;
            }

            if ((updates & 0x400) != 0) {
                readPlayerForceMovement(player);
            }

            if ((updates & 0x100) != 0) {
                readPlayerGraphic(player);
            }

            if ((updates & 8) != 0) {
                readPlayerAnimation(player);
            }

            if ((updates & 4) != 0) {
                readPlayerChatForced(player);
            }

            if ((updates & 0x80) != 0) {
                readPlayerChat(player);
            }

            if ((updates & 1) != 0) {
                readPlayerTargetEntity(player);
            }

            if ((updates & 0x10) != 0) {
                readPlayerAppearance(playerID, player);
            }

            if ((updates & 2) != 0) {
                readPlayerTargetTile(player);
            }

            if ((updates & 0x20) != 0) {
                readPlayerDamage0(player);
            }

            if ((updates & 0x200) != 0) {
                readPlayerDamage1(player);
            }
        }
    }

    private void readPlayerForceMovement(PlayerEntity player) {
        player.forceMoveStartSceneTileX = in.readU8S();
        player.forceMoveStartSceneTileZ = in.readU8S();
        player.forceMoveEndSceneTileX = in.readU8S();
        player.forceMoveEndSceneTileZ = in.readU8S();
        player.forceMoveStartCycle = in.readU16LEA() + loopCycle;
        player.forceMoveEndCycle = in.readU16A() + loopCycle;
        player.forceMoveFaceDirection = in.readU8S();
        player.resetPath();
    }

    private void readPlayerGraphic(PlayerEntity player) {
        player.spotanimID = toSpotanimID(in.readU16LE());
        player.spotanimOffset = in.readU16();
        player.spotanimLastCycle = loopCycle + in.readU16();
        player.spotanimFrame = 0;
        player.spotanimCycle = 0;

        if (player.spotanimLastCycle > loopCycle) {
            player.spotanimFrame = -1;
        }
    }

    private void readPlayerAnimation(PlayerEntity player) {
        int seqID = toSeqID(in.readU16LE());
        int delay = in.readU8C();

        if ((seqID == player.primarySeqID) && (seqID != -1)) {
            int style = SeqType.instances[seqID].replayStyle;

            if (style == 1) {
                player.primarySeqFrame = 0;
                player.primarySeqCycle = 0;
                player.primarySeqDelay = delay;
                player.primarySeqLoop = 0;
            }

            if (style == 2) {
                player.primarySeqLoop = 0;
            }
        } else if ((seqID == -1) || (player.primarySeqID == -1) || (SeqType.instances[seqID].priority >= SeqType.instances[player.primarySeqID].priority)) {
            player.primarySeqID = seqID;
            player.primarySeqFrame = 0;
            player.primarySeqCycle = 0;
            player.primarySeqDelay = delay;
            player.primarySeqLoop = 0;
            player.seqPathLength = player.pathLength;
        }
    }

    private void readPlayerChatForced(PlayerEntity player) {
        player.chat = in.readString();

        if (player.chat.startsWith("~")) {
            player.chat = player.chat.substring(1);
            addMessage(2, player.name, player.chat);
        } else if (player == localPlayer) {
            addMessage(2, player.name, player.chat);
        }

        player.chatColor = 0;
        player.chatStyle = 0;
        player.chatTimer = 150;
    }

    private void readPlayerChat(PlayerEntity player) {
        int colorStyle = in.readU16LE();
        int role = in.readU8();
        int length = in.readU8C();
        int start = in.position;

        if ((player.name != null) && player.visible) {
            long name37 = StringUtil.toBase37(player.name);
            boolean ignore = false;

            if (role <= 1) {
                for (int i = 0; i < ignoreCount; i++) {
                    if (ignoreName37[i] != name37) {
                        continue;
                    }
                    ignore = true;
                    break;
                }
            }

            if (!ignore && (overrideChat == 0)) {
                try {
                    chatBuffer.position = 0;
                    in.readReversed(chatBuffer.data, 0, length);
                    chatBuffer.position = 0;

                    String chat = ChatCompression.unpack(length, chatBuffer);
                    chat = Censor.filter(chat);

                    player.chat = chat;
                    player.chatColor = colorStyle >> 8;
                    player.chatStyle = colorStyle & 0xff;
                    player.chatTimer = 150;

                    if ((role == 2) || (role == 3)) {
                        addMessage(1, "@cr2@" + player.name, chat);
                    } else if (role == 1) {
                        addMessage(1, "@cr1@" + player.name, chat);
                    } else {
                        addMessage(2, player.name, chat);
                    }
                } catch (Exception exception) {
                    Signlink.reporterror("Could not decode a public chat message", exception);
                }
            }
        }

        in.position = start + length;
    }

    private void readPlayerTargetEntity(PlayerEntity player) {
        player.targetID = toTargetID(in.readU16LE());
    }

    private void readPlayerAppearance(int playerID, PlayerEntity player) {
        Buffer buffer = new Buffer(new byte[in.readU8C()]);
        in.read(buffer.data);
        playerAppearanceBuffer[playerID] = buffer;
        player.read(buffer);
    }

    private void readPlayerTargetTile(PlayerEntity player) {
        player.targetTileX = in.readU16LEA();
        player.targetTileZ = in.readU16LE();
    }

    /**
     * Shows a hit, unless there is no picture for it.
     */
    private void hit(PathingEntity entity, int type, int damage) {
        if (isKnown("type of hit", type, imageHitmarks.length) && (imageHitmarks[type] != null)) {
            entity.hit(type, damage);
        }
    }

    private void readPlayerDamage0(PlayerEntity player) {
        int damage = in.readU8();
        int type = in.readU8A();
        hit(player, type, damage);
        player.combatCycle = loopCycle + 300;
        player.health = in.readU8C();
        player.totalHealth = in.readU8();
    }

    private void readPlayerDamage1(PlayerEntity player) {
        int damage = in.readU8();
        int type = in.readU8S();
        hit(player, type, damage);
        player.combatCycle = loopCycle + 300;
        player.health = in.readU8();
        player.totalHealth = in.readU8C();
    }

    public void drawMinimapLoc(int tileZ, int wallRGB, int tileX, int doorRGB, int level) {
        int bitset = scene.getWallBitset(level, tileX, tileZ);

        if (bitset != 0) {
            int info = scene.getInfo(level, tileX, tileZ, bitset);
            int rotation = (info >> 6) & 3;
            int kind = info & 0x1f;
            int rgb = wallRGB;

            if (bitset > 0) {
                rgb = doorRGB;
            }

            int[] dst = imageMinimap.pixels;
            int offset = 24624 + (tileX * 4) + ((103 - tileZ) * 512 * 4);

            int locID = (bitset >> 14) & 0x7fff;
            LocType type = LocType.get(locID);

            if (type.mapsceneIcon != -1) {
                Image8 icon = imageMapscene[type.mapsceneIcon];
                if (icon != null) {
                    int offsetX = ((type.sizeX * 4) - icon.width) / 2;
                    int offsetY = ((type.sizeZ * 4) - icon.height) / 2;
                    icon.blit(48 + (tileX * 4) + offsetX, 48 + ((104 - tileZ - type.sizeZ) * 4) + offsetY);
                }
            } else {
                if ((kind == 0) || (kind == 2)) {
                    if (rotation == 0) {
                        dst[offset] = rgb;
                        dst[offset + 512] = rgb;
                        dst[offset + 1024] = rgb;
                        dst[offset + 1536] = rgb;
                    } else if (rotation == 1) {
                        dst[offset] = rgb;
                        dst[offset + 1] = rgb;
                        dst[offset + 2] = rgb;
                        dst[offset + 3] = rgb;
                    } else if (rotation == 2) {
                        dst[offset + 3] = rgb;
                        dst[offset + 3 + 512] = rgb;
                        dst[offset + 3 + 1024] = rgb;
                        dst[offset + 3 + 1536] = rgb;
                    } else if (rotation == 3) {
                        dst[offset + 1536] = rgb;
                        dst[offset + 1536 + 1] = rgb;
                        dst[offset + 1536 + 2] = rgb;
                        dst[offset + 1536 + 3] = rgb;
                    }
                }
                if (kind == 3) {
                    if (rotation == 0) {
                        dst[offset] = rgb;
                    } else if (rotation == 1) {
                        dst[offset + 3] = rgb;
                    } else if (rotation == 2) {
                        dst[offset + 3 + 1536] = rgb;
                    } else if (rotation == 3) {
                        dst[offset + 1536] = rgb;
                    }
                }
                if (kind == 2) {
                    if (rotation == 3) {
                        dst[offset] = rgb;
                        dst[offset + 512] = rgb;
                        dst[offset + 1024] = rgb;
                        dst[offset + 1536] = rgb;
                    } else if (rotation == 0) {
                        dst[offset] = rgb;
                        dst[offset + 1] = rgb;
                        dst[offset + 2] = rgb;
                        dst[offset + 3] = rgb;
                    } else if (rotation == 1) {
                        dst[offset + 3] = rgb;
                        dst[offset + 3 + 512] = rgb;
                        dst[offset + 3 + 1024] = rgb;
                        dst[offset + 3 + 1536] = rgb;
                    } else if (rotation == 2) {
                        dst[offset + 1536] = rgb;
                        dst[offset + 1536 + 1] = rgb;
                        dst[offset + 1536 + 2] = rgb;
                        dst[offset + 1536 + 3] = rgb;
                    }
                }
            }
        }

        bitset = scene.getLocBitset(level, tileX, tileZ);

        if (bitset != 0) {
            int info = scene.getInfo(level, tileX, tileZ, bitset);
            int rotation = (info >> 6) & 3;
            int kind = info & 0x1f;
            int locID = (bitset >> 14) & 0x7fff;
            LocType type = LocType.get(locID);

            if (type.mapsceneIcon != -1) {
                Image8 icon = imageMapscene[type.mapsceneIcon];

                if (icon != null) {
                    int offsetX = ((type.sizeX * 4) - icon.width) / 2;
                    int offsetY = ((type.sizeZ * 4) - icon.height) / 2;
                    icon.blit(48 + (tileX * 4) + offsetX, 48 + ((104 - tileZ - type.sizeZ) * 4) + offsetY);
                }
            } else if (kind == 9) {
                int rgb = 0xEEEEEE;

                if (bitset > 0) {
                    rgb = 0xEE0000;
                }

                int[] dst = imageMinimap.pixels;
                int offset = 24624 + (tileX * 4) + ((103 - tileZ) * 512 * 4);

                if ((rotation == 0) || (rotation == 2)) {
                    dst[offset + 1536] = rgb;
                    dst[offset + 1024 + 1] = rgb;
                    dst[offset + 512 + 2] = rgb;
                    dst[offset + 3] = rgb;
                } else {
                    dst[offset] = rgb;
                    dst[offset + 512 + 1] = rgb;
                    dst[offset + 1024 + 2] = rgb;
                    dst[offset + 1536 + 3] = rgb;
                }
            }
        }

        bitset = scene.getGroundDecorationBitset(level, tileX, tileZ);

        if (bitset != 0) {
            int locID = (bitset >> 14) & 0x7fff;
            LocType type = LocType.get(locID);

            if (type.mapsceneIcon != -1) {
                Image8 icon = imageMapscene[type.mapsceneIcon];

                if (icon != null) {
                    int offsetX = ((type.sizeX * 4) - icon.width) / 2;
                    int offsetY = ((type.sizeZ * 4) - icon.height) / 2;
                    icon.blit(48 + (tileX * 4) + offsetX, 48 + ((104 - tileZ - type.sizeZ) * 4) + offsetY);
                }
            }
        }
    }

    public void loadTitleImages() throws IOException {
        imageTitlebox = new Image8(archiveTitle, "titlebox", 0);
        imageTitlebutton = new Image8(archiveTitle, "titlebutton", 0);
        imageRunes = new Image8[12];
        for (int i = 0; i < 12; i++) {
            imageRunes[i] = new Image8(archiveTitle, "runes", i);
        }

        imageFlamesLeft = new Image24(128, 265);
        imageFlamesRight = new Image24(128, 265);

        System.arraycopy(imageTitle0.pixels, 0, imageFlamesLeft.pixels, 0, 33920);
        System.arraycopy(imageTitle1.pixels, 0, imageFlamesRight.pixels, 0, 33920);

        flameGradient0 = new int[256];

        for (int i = 0; i < 64; i++) {
            flameGradient0[i] = i * 0x40000;
        }
        for (int i = 0; i < 64; i++) {
            flameGradient0[i + 64] = 0xff0000 + (0x400 * i);
        }
        for (int i = 0; i < 64; i++) {
            flameGradient0[i + 128] = 0xffff00 + (0x4 * i);
        }
        for (int i = 0; i < 64; i++) {
            flameGradient0[i + 192] = 0xffffff;
        }

        flameGradient1 = new int[256];

        for (int i = 0; i < 64; i++) {
            flameGradient1[i] = i * 1024;
        }
        for (int i = 0; i < 64; i++) {
            flameGradient1[i + 64] = 65280 + (4 * i);
        }
        for (int i = 0; i < 64; i++) {
            flameGradient1[i + 128] = 65535 + (0x40000 * i);
        }
        for (int i = 0; i < 64; i++) {
            flameGradient1[i + 192] = 0xffffff;
        }

        flameGradient2 = new int[256];

        for (int k3 = 0; k3 < 64; k3++) {
            flameGradient2[k3] = k3 * 4;
        }
        for (int l3 = 0; l3 < 64; l3++) {
            flameGradient2[l3 + 64] = 255 + (0x40000 * l3);
        }
        for (int i4 = 0; i4 < 64; i4++) {
            flameGradient2[i4 + 128] = 0xff00ff + (1024 * i4);
        }
        for (int j4 = 0; j4 < 64; j4++) {
            flameGradient2[j4 + 192] = 0xffffff;
        }

        flameGradient = new int[256];
        flameBuffer0 = new int[32768];
        flameBuffer1 = new int[32768];
        updateFlameBuffer(null);
        flameBuffer3 = new int[32768];
        flameBuffer2 = new int[32768];
        drawProgress(10, "Connecting to fileserver");

        if (!flameActive) {
            flamesThread = true;
            flameActive = true;
            startThread(this, "title-flames", 2);
        }
    }

    public void updateSceneState() {
        if (lowmem && (sceneState == 2) && (SceneBuilder.level != currentLevel)) {
            areaViewport.bind();
            fontPlain12.drawStringCenter("Loading - please wait.", 257, 151, 0);
            fontPlain12.drawStringCenter("Loading - please wait.", 256, 150, 0xffffff);
            blitViewport();
            present(); // the scene build below blocks
            sceneState = 1;
            sceneLoadStartTime = System.currentTimeMillis();
        }

        if (sceneState == 1) {
            int state = checkScene();

            if ((state != 0) && ((System.currentTimeMillis() - sceneLoadStartTime) > 360000L)) {
                Signlink.reporterror("The scene does not load: " + state + "," + lowmem + "," + filestores[0] + "," + ondemand.remaining() + "," + currentLevel + "," + sceneCenterZoneX + "," + sceneCenterZoneZ);
                sceneLoadStartTime = System.currentTimeMillis();
            }
        }

        if ((sceneState == 2) && (currentLevel != minimapLevel)) {
            minimapLevel = currentLevel;
            createMinimap(currentLevel);
        }
    }

    public int checkScene() {
        for (int i = 0; i < sceneMapLandData.length; i++) {
            if ((sceneMapLandData[i] == null) && (sceneMapLandFile[i] != -1)) {
                return -1;
            }
            if ((sceneMapLocData[i] == null) && (sceneMapLocFile[i] != -1)) {
                return -2;
            }
        }

        if (!isSceneLocsLoaded()) {
            return -3;
        }

        if (awaitingSync) {
            return -4;
        }

        sceneState = 2;
        SceneBuilder.level = currentLevel;
        buildScene();
        out.writeOp(121);
        return 0;
    }

    private boolean isSceneLocsLoaded() {
        boolean ok = true;
        for (int i = 0; i < sceneMapLocData.length; i++) {
            byte[] data = sceneMapLocData[i];

            if (data == null) {
                continue;
            }

            int originX = ((sceneMapIndex[i] >> 8) * 64) - sceneBaseTileX;
            int originZ = ((sceneMapIndex[i] & 0xff) * 64) - sceneBaseTileZ;

            if (sceneInstanced) {
                originX = 10;
                originZ = 10;
            }

            ok &= SceneBuilder.validateLocs(data, originX, originZ);
        }
        return ok;
    }

    public void pushProjectiles() {
        for (ProjectileEntity proj = (ProjectileEntity) projectiles.peekFront(); proj != null; proj = (ProjectileEntity) projectiles.prev()) {
            if ((proj.level != currentLevel) || (loopCycle > proj.lastCycle)) {
                proj.unlink();
            } else if ((loopCycle >= proj.startCycle) && betweenTicks) {
                addMoving(proj);
            } else if (loopCycle >= proj.startCycle) {
                if (proj.target > 0) {
                    NPCEntity npc = npcs[proj.target - 1];
                    if ((npc != null) && (npc.x >= 0) && (npc.x < 13312) && (npc.z >= 0) && (npc.z < 13312)) {
                        proj.updateVelocity(loopCycle, npc.z, getHeightmapY(proj.level, npc.x, npc.z) - proj.offsetY, npc.x);
                    }
                }
                if (proj.target < 0) {
                    int pid = -proj.target - 1;
                    PlayerEntity player;
                    if (pid == localPID) {
                        player = localPlayer;
                    } else {
                        player = players[pid];
                    }
                    if ((player != null) && (player.x >= 0) && (player.x < 13312) && (player.z >= 0) && (player.z < 13312)) {
                        proj.updateVelocity(loopCycle, player.z, getHeightmapY(proj.level, player.x, player.z) - proj.offsetY, player.x);
                    }
                }
                proj.update(delta);

                if (isHd()) {
                    addMoving(proj);
                } else {
                    scene.addTemporary(proj, currentLevel, (int) proj.x, (int) proj.z, (int) proj.y, proj.yaw, -1, false, 60);
                }
            }
        }
    }

    private void addMoving(ProjectileEntity proj) {
        double y = proj.drawY(tickFraction);
        scene.addMoving(proj, currentLevel, proj.drawX(tickFraction), proj.drawZ(tickFraction), y, (int) y, proj.yaw, -1, false, 60);
    }

    public void loadTitleBackground() throws IOException {
        Image24 image = new Image24(archiveTitle.read("title.dat"), this);

        imageTitle0.bind();
        image.blitOpaque(0, 0);

        imageTitle1.bind();
        image.blitOpaque(-637, 0);

        imageTitle2.bind();
        image.blitOpaque(-128, 0);

        imageTitle3.bind();
        image.blitOpaque(-202, -371);

        imageTitle4.bind();
        image.blitOpaque(-202, -171);

        imageTitle5.bind();
        image.blitOpaque(0, -265);

        imageTitle6.bind();
        image.blitOpaque(-562, -265);

        imageTitle7.bind();
        image.blitOpaque(-128, -171);

        imageTitle8.bind();
        image.blitOpaque(-562, -171);

        // Flips the title background horizontally
        int[] tmp = new int[image.width];
        for (int y = 0; y < image.height; y++) {
            for (int x = 0; x < image.width; x++) {
                tmp[x] = image.pixels[(image.width - x - 1) + (image.width * y)];
            }
            System.arraycopy(tmp, 0, image.pixels, image.width * y, image.width);
        }

        imageTitle0.bind();
        image.blitOpaque(382, 0);

        imageTitle1.bind();
        image.blitOpaque(-255, 0);

        imageTitle2.bind();
        image.blitOpaque(254, 0);

        imageTitle3.bind();
        image.blitOpaque(180, -371);

        imageTitle4.bind();
        image.blitOpaque(180, -171);

        imageTitle5.bind();
        image.blitOpaque(382, -265);

        imageTitle6.bind();
        image.blitOpaque(-180, -265);

        imageTitle7.bind();
        image.blitOpaque(254, -171);

        imageTitle8.bind();
        image.blitOpaque(-180, -171);

        image = new Image24(archiveTitle, "logo", 0);
        imageTitle2.bind();
        image.draw(382 - (image.width / 2) - 128, 18);
    }

    public void handleOnDemandRequests() throws IOException {
        do {
            OnDemandRequest request = ondemand.poll();

            if (request == null) {
                return;
            }

            if (request.store == 0) {
                Model.unpack(request.data, request.file);

                if ((ondemand.getModelFlags(request.file) & 0x62) != 0) {
                    redrawSidebar = true;
                    if (chatInterfaceID != -1) {
                        redrawChatback = true;
                    }
                }
            } else if (request.store == 1) {
                if (request.data != null) {
                    SeqTransform.unpack(request.data);
                }
            } else if (request.store == 2) {
                if ((request.file == song) && (request.data != null)) {
                    playSong(songFading, request.data);
                }
            } else if (request.store == 3) {
                if (sceneState == 1) {
                    for (int i = 0; i < sceneMapLandData.length; i++) {
                        if (sceneMapLandFile[i] == request.file) {
                            sceneMapLandData[i] = request.data;

                            if (request.data == null) {
                                sceneMapLandFile[i] = -1;
                            }
                            break;
                        }

                        if (sceneMapLocFile[i] == request.file) {
                            sceneMapLocData[i] = request.data;

                            if (request.data == null) {
                                sceneMapLocFile[i] = -1;
                            }
                            break;
                        }
                    }
                }
            } else if (request.store == 93) {
                if (ondemand.hasMapLocFile(request.file)) {
                    SceneBuilder.prefetchLocs(new Buffer(request.data), ondemand);
                }
            }
        } while (true);
    }

    public void updateFlames() {
        int height = 256;

        // add fuel to the bottom
        for (int x = 10; x < 117; x++) {
            if ((int) (Math.random() * 100.0) < 50) {
                flameBuffer3[x + ((height - 2) << 7)] = 255;
            }
        }

        // add sparkles of fuel everywhere
        for (int l = 0; l < 100; l++) {
            int x = (int) (Math.random() * 124D) + 2;
            int y = (int) (Math.random() * 128D) + 128;
            flameBuffer3[x + (y << 7)] = 192;
        }

        // blur that fuel
        for (int y = 1; y < (height - 1); y++) {
            for (int x = 1; x < 127; x++) {
                int pos = x + (y << 7);
                flameBuffer2[pos] = (flameBuffer3[pos - 1] + flameBuffer3[pos + 1] + flameBuffer3[pos - 128] + flameBuffer3[pos + 128]) / 4;
            }
        }

        flameCycle0 += 128;

        if (flameCycle0 > flameBuffer0.length) {
            flameCycle0 -= flameBuffer0.length;
            updateFlameBuffer(imageRunes[(int) (Math.random() * 12D)]);
        }

        // flamebuffer0 is being used to dilute the fuel
        for (int y = 1; y < (height - 1); y++) {
            for (int x = 1; x < 127; x++) {
                int pos = x + (y << 7);
                int intensity = flameBuffer2[pos + 128] - (flameBuffer0[(pos + flameCycle0) & (flameBuffer0.length - 1)] / 5);

                if (intensity < 0) {
                    intensity = 0;
                }

                flameBuffer3[pos] = intensity;
            }
        }

        for (int y = 0; y < (height - 1); y++) {
            flameLineOffset[y] = flameLineOffset[y + 1];
        }

        flameLineOffset[height - 1] = (int) ((Math.sin((double) loopCycle / 14D) * 16D) + (Math.sin((double) loopCycle / 15D) * 14D) + (Math.sin((double) loopCycle / 16D) * 12D));

        if (flameGradientCycle0 > 0) {
            flameGradientCycle0 -= 4;
        }

        if (flameGradientCycle1 > 0) {
            flameGradientCycle1 -= 4;
        }

        if ((flameGradientCycle0 == 0) && (flameGradientCycle1 == 0)) {
            int rng = (int) (Math.random() * 2000D);
            if (rng == 0) {
                flameGradientCycle0 = 1024;
            } else if (rng == 1) {
                flameGradientCycle1 = 1024;
            }
        }
    }

    public boolean wavesave(byte[] src, int len) {
        if (src == null) {
            return true;
        }
        return audio.playSound(src, len);
    }

    public void resetInterfaceAnimation(int interfaceID) {
        IfType iface = IfType.instances[interfaceID];

        if (iface.childID == null) {
            return; // a single button or text, say
        }

        for (int i = 0; i < iface.childID.length; i++) {
            if (iface.childID[i] == -1) {
                break;
            }

            IfType child = IfType.instances[iface.childID[i]];

            if (child.type == IfType.TYPE_UNUSED) {
                resetInterfaceAnimation(child.id);
            }

            child.seqFrame = 0;
            child.seqCycle = 0;
        }
    }

    public void drawTileHint() {
        if (hintType != 2) {
            return;
        }

        projectFromGround(((hintTileX - sceneBaseTileX) << 7) + hintOffsetX, hintHeight * 2, ((hintTileZ - sceneBaseTileZ) << 7) + hintOffsetZ);

        if ((projectX > -1) && ((loopCycle % 20) < 10)) {
            drawHeadicon(imageHeadicons[2], projectX - 12, projectY - 28);
        }
    }

    public void updateGame() {
        if (systemUpdateTimer > 1) {
            systemUpdateTimer--;
        }

        if (idleTimeout > 0) {
            idleTimeout--;
        }

        for (int j = 0; j < 5; j++) {
            if (!read()) {
                break;
            }
        }

        if (!ingame) {
            return;
        }

        updateAnticheats();
        updateSceneState();
        updateTemporaryLocs();
        updateAudio();

        idleNetCycles++;

        if (idleNetCycles > 750) {
            tryReconnect();
            return;
        }

        updatePlayers();
        updateNPCs();
        updateEntityChats();
        delta++;

        if (crossMode != 0) {
            crossCycle += 20;
            if (crossCycle >= 400) {
                crossMode = 0;
            }
        }

        if (actionArea != 0) {
            actionCycles++;
            if (actionCycles >= 15) {
                if (actionArea == 2) {
                    redrawSidebar = true;
                }
                if (actionArea == 3) {
                    redrawChatback = true;
                }
                actionArea = 0;
            }
        }

        handleObjDragging();

        if (Scene.clickTileX != -1) {
            int x = Scene.clickTileX;
            int z = Scene.clickTileZ;
            boolean success = tryMove(0, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], x, z, 0, 0, 0, 0, 0, true);
            Scene.clickTileX = -1;

            if (success) {
                crossX = super.mouseClickX;
                crossY = super.mouseClickY;
                crossMode = 1;
                crossCycle = 0;
            }
        }

        if ((super.mouseClickButton == 1) && (modalMessage != null)) {
            modalMessage = null;
            redrawChatback = true;
            super.mouseClickButton = 0;
        }

        handleMouseInput();
        handleMinimapInput();
        handleTabInput();
        handleChatSettingsInput();

        if ((super.mouseButton == 1) || (super.mouseClickButton == 1)) {
            dragCycles++;
        }

        updateCamera();
        handleInputKey();
        updateIdleCycles();
        updateNetwork();
    }

    private void updateCamera() {
        previousOrbitX = orbitCameraX;
        previousOrbitZ = orbitCameraZ;
        previousOrbitPitch = orbitCameraPitch;
        previousOrbitYaw = orbitCameraYaw;
        previousPitchClamp = cameraPitchClamp;
        previousZoom = cameraZoom;
        previousCameraX = cameraX;
        previousCameraY = cameraY;
        previousCameraZ = cameraZ;
        previousCameraPitch = cameraPitch;
        previousCameraYaw = cameraYaw;
        previousCameraCycle = loopCycle;

        updateZoom();

        if (sceneState == 2) {
            updateOrbitCamera();
        }

        if ((sceneState == 2) && cutscene) {
            applyCutscene();
        }

        for (int type = 0; type < 5; type++) {
            cameraModifierCycle[type]++;
        }
    }

    /**
     * Turning the mouse wheel over the 3D view moves the camera closer or further away. It glides
     * there instead of jumping.
     */
    void updateZoom() {
        boolean overScene = (super.mouseX > 4) && (super.mouseY > 4) && (super.mouseX < 516) && (super.mouseY < 338);

        if (overScene && (viewportInterfaceID == -1) && !menuVisible && !cutscene) {
            cameraZoomTarget = Math.clamp(cameraZoomTarget + super.mouseWheel, MIN_CAMERA_ZOOM, MAX_CAMERA_ZOOM);
        }

        cameraZoom += (cameraZoomTarget - cameraZoom) / 4;

        if (Math.abs(cameraZoomTarget - cameraZoom) < 0.01) {
            cameraZoom = cameraZoomTarget;
        }
    }

    /**
     * How far the camera is from the player: the original distance, which grows as the camera looks
     * down more steeply, times the zoom.
     */
    static int cameraDistance(int pitch, double zoom) {
        return (int) Math.round(exactCameraDistance(pitch, zoom));
    }

    private static double exactCameraDistance(double pitch, double zoom) {
        return (600 + (pitch * 3)) * Math.pow(1.1, zoom);
    }

    private void updateNetwork() {
        heartbeatTimer++;

        if (heartbeatTimer > 50) {
            out.writeOp(0);
        }

        try {
            bytesOut += out.position;

            if ((connection != null) && (out.position > 0)) {
                connection.write(out.data, 0, out.position);
                out.position = 0;
                heartbeatTimer = 0;
            }
        } catch (IOException _ex) {
            tryReconnect();
        } catch (Exception exception) {
            Log.error("Sending packets failed; logging out", exception);
            logout();
        }
    }

    private void handleObjDragging() {
        if (objDragArea == 0) {
            return;
        }

        objDragCycles++;

        // mouse is greater than 5px from grab point in any direction, trigger treshold
        if ((super.mouseX > (objGrabX + 5)) || (super.mouseX < (objGrabX - 5)) || (super.mouseY > (objGrabY + 5)) || (super.mouseY < (objGrabY - 5))) {
            objGrabThreshold = true;
        }

        if (super.mouseButton != 0) {
            return;
        }

        if (objDragArea == 2) {
            redrawSidebar = true;
        }

        if (objDragArea == 3) {
            redrawChatback = true;
        }

        objDragArea = 0;

        // mouse moved at least 5px and have been holding obj for 100ms or longer
        if (objGrabThreshold && (objDragCycles >= 5)) {
            hoveredSlotParentID = -1;
            handleInput();

            if ((hoveredSlotParentID == objDragInterfaceID) && (hoveredSlot != objDragSlot)) {
                IfType iface = IfType.instances[objDragInterfaceID];

                // mode 0 = swap
                // mode 1 = insert
                int mode = 0;

                if ((bankArrangeMode == 1) && (iface.contentType == 206)) {
                    mode = 1;
                }

                if (iface.inventorySlotObjID[hoveredSlot] <= 0) {
                    mode = 0;
                }

                if (iface.inventoryMoveReplaces) {
                    int src = objDragSlot;
                    int dst = hoveredSlot;
                    iface.inventorySlotObjID[dst] = iface.inventorySlotObjID[src];
                    iface.inventorySlotObjCount[dst] = iface.inventorySlotObjCount[src];
                    iface.inventorySlotObjID[src] = -1;
                    iface.inventorySlotObjCount[src] = 0;
                } else if (mode == 1) {
                    int src = objDragSlot;
                    for (int dst = hoveredSlot; src != dst; ) {
                        if (src > dst) {
                            iface.inventorySwap(src, src - 1);
                            src--;
                        } else {
                            iface.inventorySwap(src, src + 1);
                            src++;
                        }
                    }
                } else {
                    iface.inventorySwap(objDragSlot, hoveredSlot);
                }
                out.writeOp(214);
                out.write16LEA(objDragInterfaceID);
                out.write8C(mode);
                out.write16LEA(objDragSlot);
                out.write16LE(hoveredSlot);
            }
        } else if (((mouseButtonsOption == 1) || isAddFriendOption(menuSize - 1)) && (menuSize > 2)) {
            showContextMenu();
        } else if (menuSize > 0) {
            useMenuOption(menuSize - 1);
        }
        actionCycles = 10;
        super.mouseClickButton = 0;
    }

    private void updateAnticheats() {
        updateMouseRecorder();

        if (super.mouseClickButton != 0) {
            sendMouseInput();
        }

        if (sendCameraDelay > 0) {
            sendCameraDelay--;
        }

        if ((super.actionKey[1] == 1) || (super.actionKey[2] == 1) || (super.actionKey[3] == 1) || (super.actionKey[4] == 1)) {
            sendCamera = true;
        }

        if (sendCamera && (sendCameraDelay <= 0)) {
            sendCameraDelay = 20;
            sendCamera = false;
            out.writeOp(86);
            out.write16(orbitCameraPitch);
            out.write16A(orbitCameraYaw);
        }

        if (super.focused && !_focused) {
            _focused = true;
            out.writeOp(3);
            out.write8(1);
        }

        if (!super.focused && _focused) {
            _focused = false;
            out.writeOp(3);
            out.write8(0);
        }
    }

    private void sendMouseInput() {
        long delta = (super.mouseClickTime - prevMousePressTime) / 50L;
        if (delta > 4095L) {
            delta = 4095L;
        }
        prevMousePressTime = super.mouseClickTime;
        int y = super.mouseClickY;
        if (y < 0) {
            y = 0;
        } else if (y > 502) {
            y = 502;
        }
        int x = super.mouseClickX;
        if (x < 0) {
            x = 0;
        } else if (x > 764) {
            x = 764;
        }
        int pos = (y * 765) + x;
        int button = 0;
        if (super.mouseClickButton == 2) {
            button = 1;
        }
        int deltaInt = (int) delta;
        out.writeOp(241);
        out.write32((deltaInt << 20) + (button << 19) + pos);
    }

    private void updateMouseRecorder() {
        synchronized (mouseRecorder.lock) {
            if (flagged) {
                if ((super.mouseClickButton != 0) || (mouseRecorder.length >= 40)) {
                    out.writeOp(45);
                    out.write8(0);
                    int startPosition = out.position;
                    int written = 0;
                    for (int i = 0; i < mouseRecorder.length; i++) {
                        if ((startPosition - out.position) >= 240) {
                            break;
                        }
                        written++;
                        int y = mouseRecorder.y[i];
                        if (y < 0) {
                            y = 0;
                        } else if (y > 502) {
                            y = 502;
                        }
                        int x = mouseRecorder.x[i];
                        if (x < 0) {
                            x = 0;
                        } else if (x > 764) {
                            x = 764;
                        }
                        int pos = (y * 765) + x;
                        if ((mouseRecorder.y[i] == -1) && (mouseRecorder.x[i] == -1)) {
                            x = -1;
                            y = -1;
                            pos = 0x7ffff;
                        }
                        if ((x == lastWriteX) && (y == lastWriteY)) {
                            if (lastWriteDuplicates < 2047) {
                                lastWriteDuplicates++;
                            }
                        } else {
                            int dx = x - lastWriteX;
                            lastWriteX = x;
                            int dy = y - lastWriteY;
                            lastWriteY = y;

                            if ((lastWriteDuplicates < 8) && (dx >= -32) && (dx <= 31) && (dy >= -32) && (dy <= 31)) {
                                dx += 32;
                                dy += 32;
                                out.write16((lastWriteDuplicates << 12) + (dx << 6) + dy);
                                lastWriteDuplicates = 0;
                            } else if (lastWriteDuplicates < 8) {
                                out.write24(0x800000 + (lastWriteDuplicates << 19) + pos);
                                lastWriteDuplicates = 0;
                            } else {
                                out.write32(0xc0000000 + (lastWriteDuplicates << 19) + pos);
                                lastWriteDuplicates = 0;
                            }
                        }
                    }
                    out.writeSize(out.position - startPosition);
                    if (written >= mouseRecorder.length) {
                        mouseRecorder.length = 0;
                    } else {
                        mouseRecorder.length -= written;
                        for (int i = 0; i < mouseRecorder.length; i++) {
                            mouseRecorder.x[i] = mouseRecorder.x[i + written];
                            mouseRecorder.y[i] = mouseRecorder.y[i + written];
                        }
                    }
                }
            } else {
                mouseRecorder.length = 0;
            }
        }
    }

    private void updateIdleCycles() {
        super.idleCycles++;

        if (super.idleCycles > 4500) {
            idleTimeout = 250;
            super.idleCycles -= 500;
            out.writeOp(202);
        }
    }

    public void clearTemporaryLocs() {
        SceneLocTemporary loc = (SceneLocTemporary) temporaryLocs.peekFront();
        for (; loc != null; loc = (SceneLocTemporary) temporaryLocs.prev()) {
            if (loc.duration == -1) {
                loc.delay = 0;
                storeLoc(loc);
            } else {
                loc.unlink();
            }
        }
    }

    /**
     * Prepares all the title screen (flames, background, buttons, etc.) and unloads the game screen
     * components if the title screen hasn't been prepared already.
     *
     * @throws IOException
     */
    public void loadTitle() throws IOException {
        if (imageTitle2 != null) {
            return;
        }
        areaChatback = null;
        areaMapback = null;
        areaSidebar = null;
        areaViewport = null;
        areaBackbase1 = null;
        areaBackbase2 = null;
        areaBackhmid1 = null;
        imageTitle0 = new DrawArea(128, 265);
        Draw2D.clear();
        imageTitle1 = new DrawArea(128, 265);
        Draw2D.clear();
        imageTitle2 = new DrawArea(509, 171);
        Draw2D.clear();
        imageTitle3 = new DrawArea(360, 132);
        Draw2D.clear();
        imageTitle4 = new DrawArea(360, 200);
        Draw2D.clear();
        imageTitle5 = new DrawArea(202, 238);
        Draw2D.clear();
        imageTitle6 = new DrawArea(203, 238);
        Draw2D.clear();
        imageTitle7 = new DrawArea(74, 94);
        Draw2D.clear();
        imageTitle8 = new DrawArea(75, 94);
        Draw2D.clear();
        if (archiveTitle != null) {
            loadTitleBackground();
            loadTitleImages();
        }
        redrawTitleBackground = true;
    }

    public void handleScrollInput(int left, int height, int mouseX, int mouseY, IfType iface, int top, boolean redraw, int scrollableHeight) {
        if (scrollGrabbed) {
            scrollInputPadding = 32;
        } else {
            scrollInputPadding = 0;
        }

        scrollGrabbed = false;

        if ((mouseX >= left) && (mouseX < (left + 16)) && (mouseY >= top) && (mouseY < (top + 16))) {
            iface.scrollPosition -= dragCycles * 4;
            if (redraw) {
                redrawSidebar = true;
            }
        } else if ((mouseX >= left) && (mouseX < (left + 16)) && (mouseY >= ((top + height) - 16)) && (mouseY < (top + height))) {
            iface.scrollPosition += dragCycles * 4;
            if (redraw) {
                redrawSidebar = true;
            }
        } else if ((mouseX >= (left - scrollInputPadding)) && (mouseX < (left + 16 + scrollInputPadding)) && (mouseY >= (top + 16)) && (mouseY < ((top + height) - 16)) && (dragCycles > 0)) {
            int gripSize = ((height - 32) * height) / scrollableHeight;
            if (gripSize < 8) {
                gripSize = 8;
            }
            int gripY = mouseY - top - 16 - (gripSize / 2);
            int maxY = height - 32 - gripSize;
            iface.scrollPosition = ((scrollableHeight - height) * gripY) / maxY;
            if (redraw) {
                redrawSidebar = true;
            }
            scrollGrabbed = true;
        }
    }

    public boolean interactWithLoc(int bitset, int x, int z) {
        int locID = (bitset >> 14) & 0x7fff;
        int info = scene.getInfo(currentLevel, x, z, bitset);
        if (info == -1) {
            return false;
        }
        int type = info & 0x1f;
        int angle = (info >> 6) & 3;
        if ((type == 10) || (type == 11) || (type == 22)) {
            LocType loc = LocType.get(locID);
            int width;
            int length;
            if ((angle == 0) || (angle == 2)) {
                width = loc.sizeX;
                length = loc.sizeZ;
            } else {
                width = loc.sizeZ;
                length = loc.sizeX;
            }
            int interactionFlags = loc.interactionSideFlags;
            if (angle != 0) {
                interactionFlags = ((interactionFlags << angle) & 0xf) + (interactionFlags >> (4 - angle));
            }
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], x, z, 0, width, length, 0, interactionFlags, false);
        } else {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], x, z, type + 1, 0, 0, angle, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        return true;
    }

    public FileArchive loadArchive(int fileId, String caption, String fileName, int expectedChecksum, int progress) throws IOException {
        byte[] data = null;
        int wait = 5;

        try {
            if (filestores[0] != null) {
                data = filestores[0].read(fileId);
            }
        } catch (RuntimeException e) {
            Log.warn("Could not read archive " + fileId + " from the cache; downloading it", e);
        }

        if (data != null) {
            crc32.reset();
            crc32.update(data);
            if ((int) crc32.getValue() != expectedChecksum) {
                data = null;
            }
        }

        if (data != null) {
            return new FileArchive(data);
        }

        int checksumErrors = 0;
        while (data == null) {
            String error = "Unknown error";
            drawProgress(progress, "Requesting " + caption);

            try {
                int lastPercent = 0;

                try (DataInputStream in = openURL(fileName + expectedChecksum)) {
                    Buffer buffer = new Buffer(new byte[6]);
                    in.readFully(buffer.data, 0, 6);
                    buffer.position = 3;

                    int fileSize = buffer.read24() + 6;
                    int totalRead = 6;

                    data = new byte[fileSize];

                    System.arraycopy(buffer.data, 0, data, 0, 6);

                    while (totalRead < fileSize) {
                        int remaining = fileSize - totalRead;

                        if (remaining > 1000) {
                            remaining = 1000;
                        }

                        int read = in.read(data, totalRead, remaining);

                        if (read < 0) {
                            error = "Length error: " + totalRead + "/" + fileSize;
                            throw new IOException("EOF");
                        }

                        totalRead += read;

                        int percent = (totalRead * 100) / fileSize;

                        if (percent != lastPercent) {
                            drawProgress(progress, "Loading " + caption + " - " + percent + "%");
                        }

                        lastPercent = percent;
                    }
                }

                try {
                    if (filestores[0] != null) {
                        filestores[0].write(data, fileId, data.length);
                    }
                } catch (Exception e) {
                    Log.warn("Could not write archive " + fileId + " to the cache; caching disabled", e);
                    filestores[0] = null;
                }

                if (data != null) {
                    crc32.reset();
                    crc32.update(data);
                    int calculatedChecksum = (int) crc32.getValue();

                    if (calculatedChecksum != expectedChecksum) {
                        data = null;
                        checksumErrors++;
                        error = "Checksum error: " + calculatedChecksum;
                    }
                }
            } catch (IOException ioexception) {
                if (error.equals("Unknown error")) {
                    error = "Connection error";
                }
                data = null;
            } catch (NullPointerException _ex) {
                error = "Null error";
                data = null;
                if (!Signlink.reporterror) {
                    return null;
                }
            } catch (ArrayIndexOutOfBoundsException _ex) {
                error = "Bounds error";
                data = null;
                if (!Signlink.reporterror) {
                    return null;
                }
            } catch (Exception e) {
                error = "Unexpected error";
                data = null;
                Signlink.reporterror("Downloading " + caption + " failed", e);
                if (!Signlink.reporterror) {
                    return null;
                }
            }

            if (data == null) {
                for (int remaining = wait; remaining > 0; remaining--) {
                    if (checksumErrors >= 3) {
                        // It is not the file from the list that was read when loading began.
                        drawProgress(progress, "Game updated - please restart the client");
                        remaining = 10;
                    } else {
                        drawProgress(progress, error + " - Retrying in " + remaining);
                    }
                    pause(1000L);
                }
                wait *= 2;
                if (wait > 60) {
                    wait = 60;
                }
                jaggrabEnabled = !jaggrabEnabled;
            }
        }
        return new FileArchive(data);
    }

    /**
     * Logs in again after the connection was lost. Until that has ended, the game stays on screen as it
     * was, and {@link #ingame} is false.
     */
    public void tryReconnect() {
        if (loginAttempt != null) {
            return;
        }
        if (idleTimeout > 0) {
            logout();
            return;
        }
        areaViewport.bind();
        fontPlain12.drawStringCenter("Connection lost", 257, 144, 0);
        fontPlain12.drawStringCenter("Connection lost", 256, 143, 0xffffff);
        fontPlain12.drawStringCenter("Please wait - attempting to reestablish", 257, 159, 0);
        fontPlain12.drawStringCenter("Please wait - attempting to reestablish", 256, 158, 0xffffff);
        blitViewport();
        minimapState = 0;
        flagSceneTileX = 0;
        ingame = false;
        login(username, password, true);
    }

    public void useMenuOption(int optionID) {
        if (optionID < 0) {
            return;
        }

        if (chatbackInputType != 0) {
            chatbackInputType = 0;
            redrawChatback = true;
        }

        int action = menuAction[optionID];
        int a = menuParamA[optionID];
        int b = menuParamB[optionID];
        int c = menuParamC[optionID];

        if (action >= 2000) {
            action -= 2000;
        }

        switch (action) {
            case 582 -> sendUseObjOnNPC(c);
            case 234 -> useGroundObjOption2(a, b, c);
            case 62 -> {
                if (interactWithLoc(c, a, b)) {
                    useObjOnLoc(a, b, c);
                }
            }
            case 511 -> useObjOnGroundObj(a, b, c);
            case 74 -> useObjOption0(a, b, c);
            case 315 -> useButton(b);
            case 561 -> usePlayerOption0(c);
            case 20 -> useNPCOption0(c);
            case 779 -> usePlayerOption1(c);
            case 516 -> useWalkHereOption(a, b);
            case 1062 -> useLocOption4(a, b, c);
            case 679 -> {
                if (!pressedContinueOption) {
                    out.writeOp(40);
                    out.write16(b);
                    pressedContinueOption = true;
                }
            }
            case 431 -> useInventoryOption3(a, b, c);
            case 337, 42, 792, 322 -> {
                String ption = menuOption[optionID];
                int tag = ption.indexOf("@whi@");
                if (tag != -1) {
                    long name = StringUtil.toBase37(ption.substring(tag + 5).trim());

                    if (action == 337) {
                        addFriend(name);
                    }
                    if (action == 42) {
                        addIgnore(name);
                    }
                    if (action == 792) {
                        removeFriend(name);
                    }
                    if (action == 322) {
                        removeIgnore(name);
                    }
                }
            }
            case 53 -> useInventoryOption4(a, b, c);
            case 539 -> useObjOption2(a, b, c);
            case 484, 6 -> {
                String option = menuOption[optionID];
                int tag = option.indexOf("@whi@");

                if (tag != -1) {
                    option = option.substring(tag + 5).trim();
                    acceptPlayerRequest(action, StringUtil.formatName(StringUtil.fromBase37(StringUtil.toBase37(option))));
                }
            }
            case 870 -> useObjOnObj(a, b, c);
            case 847 -> useObjOption4(a, b, c);
            case 626 -> {
                selectSpell(b);
                return;
            }
            case 78 -> useInventoryOption1(a, b, c);
            case 27 -> usePlayerOption2(c);
            case 213 -> useGroundObjOption4(a, b, c);
            case 632 -> useInventoryOption0(a, b, c);
            case 493 -> useObjOption3(a, b, c);
            case 652 -> useGroundObjOption0(a, b, c);
            case 94 -> castSpellOnGroundObj(a, b, c);
            case 646 -> useSelectOption(b);
            case 225 -> useNPCOption2(c);
            case 965 -> useNPCOption3(c);
            case 413 -> castSpellOnNPC(c);
            case 200 -> closeInterfaces();
            case 1025 -> examineNPC(c);
            case 900 -> useLocOption1(a, b, c);
            case 412 -> useNPCOption1(c);
            case 365 -> castSpellOnPlayer(c);
            case 729 -> usePlayerOption4(c);
            case 577 -> usePlayerOption3(c);
            case 956 -> {
                if (interactWithLoc(c, a, b)) {
                    castSpellOnLoc(a, b, c);
                }
            }
            case 567 -> useGroundObjOption1(a, b, c);
            case 867 -> useInventoryOption2(a, b, c);
            case 543 -> castSpellOnObj(a, b, c);
            case 606 -> {
                String option = menuOption[optionID];
                int tag = option.indexOf("@whi@");
                if (tag != -1) {
                    useReportAbuseOption(option.substring(tag + 5).trim());
                }
            }
            case 491 -> useObjOnPlayer(c);
            case 639 -> {
                String option = menuOption[optionID];
                int tag = option.indexOf("@whi@");
                if (tag != -1) {
                    promptMessageFriend(StringUtil.toBase37(option.substring(tag + 5).trim()));
                }
            }
            case 454 -> useObjOption1(a, b, c);
            case 478 -> useNPCOption4(c);
            case 113 -> useLocOption2(a, b, c);
            case 872 -> useLocOption3(a, b, c);
            case 502 -> useLocOption0(a, b, c);
            case 1125 -> examineInventoryObj(a, b, c);
            case 169 -> useToggleOption(b);
            case 447 -> {
                selectObj(a, b, c);
                return;
            }
            case 1226 -> examineLoc(c);
            case 244 -> useGroundObjOption3(a, b, c);
            case 1448 -> examineObj(c);
        }

        objSelected = 0;
        spellSelected = 0;
        redrawSidebar = true;
    }

    private void useGroundObjOption2(int tileX, int tileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(236);
        out.write16LE(tileZ + sceneBaseTileZ);
        out.write16(objID);
        out.write16LE(tileX + sceneBaseTileX);
    }

    private void useObjOnLoc(int tileX, int tileZ, int locBitset) {
        out.writeOp(192);
        out.write16(selectedObjInterfaceID);
        out.write16LE((locBitset >> 14) & 0x7fff);
        out.write16LEA(tileZ + sceneBaseTileZ);
        out.write16LE(selectedObjSlot);
        out.write16LEA(tileX + sceneBaseTileX);
        out.write16(selectedObjID);
    }

    private void useObjOnGroundObj(int tileX, int tileZ, int groundObjID) {
        boolean k = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!k) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(25);
        out.write16LE(selectedObjInterfaceID);
        out.write16A(selectedObjID);
        out.write16(groundObjID);
        out.write16A(tileZ + sceneBaseTileZ);
        out.write16LEA(selectedObjSlot);
        out.write16(tileX + sceneBaseTileX);
    }

    private void useObjOption0(int slot, int interfaceID, int objID) {
        out.writeOp(122);
        out.write16LEA(interfaceID);
        out.write16A(slot);
        out.write16LE(objID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useButton(int b) {
        IfType iface = IfType.instances[b];
        boolean notify = true;
        if (iface.contentType > 0) {
            notify = handleInterfaceAction(iface);
        }
        if (notify) {
            out.writeOp(185);
            out.write16(b);
        }
    }

    private void usePlayerOption0(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(128);
        out.write16(playerID);
    }

    private void useNPCOption0(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(155);
        out.write16LE(npcID);
    }

    private void usePlayerOption1(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(153);
        out.write16LE(playerID);
    }

    private void useWalkHereOption(int mouseX, int mouseY) {
        if (!menuVisible) {
            scene.click(super.mouseClickY - 4, super.mouseClickX - 4);
        } else {
            scene.click(mouseY - 4, mouseX - 4);
        }
    }

    private void useLocOption4(int tileX, int tileZ, int locBitset) {
        interactWithLoc(locBitset, tileX, tileZ);
        out.writeOp(228);
        out.write16A((locBitset >> 14) & 0x7fff);
        out.write16A(tileZ + sceneBaseTileZ);
        out.write16(tileX + sceneBaseTileX);
    }

    private void useInventoryOption3(int slot, int interfaceID, int objID) {
        out.writeOp(129);
        out.write16A(slot);
        out.write16(interfaceID);
        out.write16A(objID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useInventoryOption4(int a, int interfaceID, int c) {
        out.writeOp(135);
        out.write16LE(a);
        out.write16A(interfaceID);
        out.write16LE(c);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = a;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useObjOption2(int slot, int interfaceID, int c) {
        out.writeOp(16);
        out.write16A(c);
        out.write16LEA(slot);
        out.write16LEA(interfaceID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void acceptPlayerRequest(int action, String playerName) {
        boolean found = false;
        for (int i = 0; i < playerCount; i++) {
            PlayerEntity player = players[playerIDs[i]];

            if ((player == null) || (player.name == null) || !player.name.equalsIgnoreCase(playerName)) {
                continue;
            }

            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);

            // trade
            if (action == 484) {
                out.writeOp(139);
                out.write16LE(playerIDs[i]);
            }

            // challenge
            if (action == 6) {
                out.writeOp(128);
                out.write16(playerIDs[i]);
            }

            found = true;
            break;
        }

        if (!found) {
            addMessage(0, "", "Unable to find " + playerName);
        }
    }

    private void useObjOnObj(int slot, int interfaceID, int objID) {
        out.writeOp(53);
        out.write16(slot);
        out.write16A(selectedObjSlot);
        out.write16LEA(objID);
        out.write16(selectedObjInterfaceID);
        out.write16LE(selectedObjID);
        out.write16(interfaceID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useObjOption4(int slot, int interfaceID, int objID) {
        out.writeOp(87);
        out.write16A(objID);
        out.write16(interfaceID);
        out.write16A(slot);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void selectSpell(int interfaceID) {
        IfType iface = IfType.instances[interfaceID];
        spellSelected = 1;
        activeSpellID = interfaceID;
        activeSpellFlags = iface.spellFlags;
        objSelected = 0;
        redrawSidebar = true;

        String prefix = iface.spellAction;

        if (prefix.contains(" ")) {
            prefix = prefix.substring(0, prefix.indexOf(" "));
        }

        String suffix = iface.spellAction;

        if (suffix.contains(" ")) {
            suffix = suffix.substring(suffix.indexOf(" ") + 1);
        }

        spellCaption = prefix + " " + iface.spellName + " " + suffix;

        if (activeSpellFlags == 0x10) {
            redrawSidebar = true;
            selectedTab = 3;
            redrawSideicons = true;
        }
    }

    private void useInventoryOption1(int slot, int interfaceID, int objID) {
        out.writeOp(117);
        out.write16LEA(interfaceID);
        out.write16LEA(objID);
        out.write16LE(slot);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void usePlayerOption2(int c) {
        PlayerEntity player = players[c];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(73);
        out.write16LE(c);
    }

    private void useGroundObjOption4(int tileX, int tileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(79);
        out.write16LE(tileZ + sceneBaseTileZ);
        out.write16(objID);
        out.write16A(tileX + sceneBaseTileX);
    }

    private void useInventoryOption0(int slot, int interfaceID, int objID) {
        out.writeOp(145);
        out.write16A(interfaceID);
        out.write16A(slot);
        out.write16A(objID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useObjOption3(int slot, int interfaceID, int objID) {
        out.writeOp(75);
        out.write16LEA(interfaceID);
        out.write16LE(slot);
        out.write16A(objID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useGroundObjOption0(int tileX, int tileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(156);
        out.write16A(tileX + sceneBaseTileX);
        out.write16LE(tileZ + sceneBaseTileZ);
        out.write16LEA(objID);
    }

    private void castSpellOnGroundObj(int tileX, int tileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(181);
        out.write16LE(tileZ + sceneBaseTileZ);
        out.write16(objID);
        out.write16LE(tileX + sceneBaseTileX);
        out.write16A(activeSpellID);
    }

    private void useSelectOption(int interfaceID) {
        out.writeOp(185);
        out.write16(interfaceID);
        IfType iface = IfType.instances[interfaceID];
        if ((iface.scripts != null) && (iface.scripts[0][0] == 5)) {
            int varpID = iface.scripts[0][1];
            if (varps[varpID] != iface.scriptOperand[0]) {
                varps[varpID] = iface.scriptOperand[0];
                updateVarp(varpID);
                redrawSidebar = true;
            }
        }
    }

    private void useNPCOption2(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(17);
        out.write16LEA(npcID);
    }

    private void useNPCOption3(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(21);
        out.write16(npcID);
    }

    private void castSpellOnNPC(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(131);
        out.write16LEA(npcID);
        out.write16A(activeSpellID);
    }

    private void examineNPC(int npcID) {
        NPCEntity npc = npcs[npcID];

        if (npc == null) {
            return;
        }

        NPCType type = npc.type;

        if (type.overrides != null) {
            type = type.getOverrideType();
        }

        if (type == null) {
            return;
        }

        String message;
        if (type.examine != null) {
            message = type.examine;
        } else {
            message = "It's a " + type.name + ".";
        }
        addMessage(0, "", message);
    }

    private void useLocOption1(int a, int b, int c) {
        interactWithLoc(c, a, b);
        out.writeOp(252);
        out.write16LEA((c >> 14) & 0x7fff);
        out.write16LE(b + sceneBaseTileZ);
        out.write16A(a + sceneBaseTileX);
    }

    private void useNPCOption1(int c) {
        NPCEntity npc = npcs[c];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(72);
        out.write16A(c);
    }

    private void castSpellOnPlayer(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(249);
        out.write16A(playerID);
        out.write16LE(activeSpellID);
    }

    private void usePlayerOption4(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(39);
        out.write16LE(playerID);
    }

    private void usePlayerOption3(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(139);
        out.write16LE(playerID);
    }

    private void castSpellOnLoc(int tileX, int tileZ, int locBitset) {
        out.writeOp(35);
        out.write16LE(tileX + sceneBaseTileX);
        out.write16A(activeSpellID);
        out.write16A(tileZ + sceneBaseTileZ);
        out.write16LE((locBitset >> 14) & 0x7fff);
    }

    private void useGroundObjOption1(int tileX, int tileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(23);
        out.write16LE(tileZ + sceneBaseTileZ);
        out.write16LE(objID);
        out.write16LE(tileX + sceneBaseTileX);
    }

    private void useInventoryOption2(int slot, int interfaceID, int objID) {
        out.writeOp(43);
        out.write16LE(interfaceID);
        out.write16A(objID);
        out.write16A(slot);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void castSpellOnObj(int slot, int interfaceID, int objID) {
        out.writeOp(237);
        out.write16(slot);
        out.write16A(objID);
        out.write16(interfaceID);
        out.write16A(activeSpellID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useReportAbuseOption(String input) {
        if (viewportInterfaceID == -1) {
            closeInterfaces();
            reportAbuseInput = input;
            reportAbuseMuteOption = false;
            for (int i = 0; i < IfType.instances.length; i++) {
                if ((IfType.instances[i] == null) || (IfType.instances[i].contentType != 600)) {
                    continue;
                }
                reportAbuseInterfaceID = viewportInterfaceID = IfType.instances[i].parentID;
                break;
            }
        } else {
            addMessage(0, "", "Please close the interface you have open before using 'report abuse'");
        }
    }

    private void useObjOnPlayer(int playerID) {
        PlayerEntity player = players[playerID];
        if (player == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], player.pathTileX[0], player.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(14);
        out.write16A(selectedObjInterfaceID);
        out.write16(playerID);
        out.write16(selectedObjID);
        out.write16LE(selectedObjSlot);
    }

    private void promptMessageFriend(long name37) {
        int friendSlot = -1;

        for (int i = 0; i < friendCount; i++) {
            if (friendName37[i] == name37) {
                friendSlot = i;
                break;
            }
        }

        if ((friendSlot != -1) && (friendWorld[friendSlot] > 0)) {
            redrawChatback = true;
            chatbackInputType = 0;
            showSocialInput = true;
            socialInput = "";
            socialAction = 3;
            inputFriendName37 = friendName37[friendSlot];
            socialMessage = "Enter message to send to " + friendName[friendSlot];
        }
    }

    private void useObjOption1(int slot, int interfaceID, int objID) {
        out.writeOp(41);
        out.write16(objID);
        out.write16A(slot);
        out.write16A(interfaceID);
        actionCycles = 0;
        actionInterfaceID = interfaceID;
        actionSlot = slot;
        actionArea = 2;
        if (IfType.instances[interfaceID].parentID == viewportInterfaceID) {
            actionArea = 1;
        }
        if (IfType.instances[interfaceID].parentID == chatInterfaceID) {
            actionArea = 3;
        }
    }

    private void useNPCOption4(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(18);
        out.write16LE(npcID);
    }

    private void useLocOption2(int a, int b, int c) {
        interactWithLoc(c, a, b);
        out.writeOp(70);
        out.write16LE(a + sceneBaseTileX);
        out.write16(b + sceneBaseTileZ);
        out.write16LEA((c >> 14) & 0x7fff);
    }

    private void useLocOption3(int a, int b, int c) {
        interactWithLoc(c, a, b);
        out.writeOp(234);
        out.write16LEA(a + sceneBaseTileX);
        out.write16A((c >> 14) & 0x7fff);
        out.write16LEA(b + sceneBaseTileZ);
    }

    private void useLocOption0(int a, int b, int c) {
        interactWithLoc(c, a, b);
        out.writeOp(132);
        out.write16LEA(a + sceneBaseTileX);
        out.write16((c >> 14) & 0x7fff);
        out.write16A(b + sceneBaseTileZ);
    }

    private void examineInventoryObj(int slot, int interfaceID, int objID) {
        ObjType type = ObjType.get(objID);
        IfType iface = IfType.instances[interfaceID];
        String message;
        if ((iface != null) && (iface.inventorySlotObjCount[slot] >= 0x186a0)) {
            message = iface.inventorySlotObjCount[slot] + " x " + type.name;
        } else if (type.examine != null) {
            message = type.examine;
        } else {
            message = "It's a " + type.name + ".";
        }
        addMessage(0, "", message);
    }

    private void useToggleOption(int interfaceID) {
        out.writeOp(185);
        out.write16(interfaceID);
        IfType iface = IfType.instances[interfaceID];

        if ((iface.scripts != null) && (iface.scripts[0][0] == 5)) {
            int varpID = iface.scripts[0][1];
            varps[varpID] = 1 - varps[varpID];
            updateVarp(varpID);
            redrawSidebar = true;
        }
    }

    private void selectObj(int slot, int interfaceID, int objID) {
        objSelected = 1;
        selectedObjSlot = slot;
        selectedObjInterfaceID = interfaceID;
        selectedObjID = objID;
        selectedObjName = ObjType.get(objID).name;
        spellSelected = 0;
        redrawSidebar = true;
    }

    private void examineLoc(int bitset) {
        int locID = (bitset >> 14) & 0x7fff;
        LocType type = LocType.get(locID);
        String message;
        if (type.examine != null) {
            message = type.examine;
        } else {
            message = "It's a " + type.name + ".";
        }
        addMessage(0, "", message);
    }

    private void useGroundObjOption3(int localTileX, int localTileZ, int objID) {
        boolean ok = tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], localTileX, localTileZ, 0, 0, 0, 0, 0, false);
        if (!ok) {
            tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], localTileX, localTileZ, 0, 1, 1, 0, 0, false);
        }
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(253);
        out.write16LE(localTileX + sceneBaseTileX);
        out.write16LEA(localTileZ + sceneBaseTileZ);
        out.write16A(objID);
    }

    private void examineObj(int objID) {
        ObjType obj = ObjType.get(objID);
        String message;
        if (obj.examine != null) {
            message = obj.examine;
        } else {
            message = "It's a " + obj.name + ".";
        }
        addMessage(0, "", message);
    }

    private void sendUseObjOnNPC(int npcID) {
        NPCEntity npc = npcs[npcID];
        if (npc == null) {
            return;
        }
        tryMove(2, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], npc.pathTileX[0], npc.pathTileZ[0], 0, 1, 1, 0, 0, false);
        crossX = super.mouseClickX;
        crossY = super.mouseClickY;
        crossMode = 2;
        crossCycle = 0;
        out.writeOp(57);
        out.write16A(selectedObjID);
        out.write16A(npcID);
        out.write16LE(selectedObjSlot);
        out.write16A(selectedObjInterfaceID);
    }

    public void updateChatOverride() {
        overrideChat = 0;
        int worldTileX = (localPlayer.x >> 7) + sceneBaseTileX;
        int worldTileZ = (localPlayer.z >> 7) + sceneBaseTileZ;

        if ((worldTileX >= 3053) && (worldTileX <= 3156) && (worldTileZ >= 3056) && (worldTileZ <= 3136)) {
            overrideChat = 1;
        }

        if ((worldTileX >= 3072) && (worldTileX <= 3118) && (worldTileZ >= 9492) && (worldTileZ <= 9535)) {
            overrideChat = 1;
        }

        if ((overrideChat == 1) && (worldTileX >= 3139) && (worldTileX <= 3199) && (worldTileZ >= 3008) && (worldTileZ <= 3062)) {
            overrideChat = 0;
        }
    }

    public void handleViewportOptions() {
        if ((objSelected == 0) && (spellSelected == 0)) {
            addMenuOption("Walk here", 516, super.mouseX, super.mouseY, 0);
        }

        int lastBitset = -1;
        for (int i = 0; i < Model.pickedCount; i++) {
            int bitset = Model.pickedBitsets[i];
            int x = bitset & 0x7f;
            int z = (bitset >> 7) & 0x7f;
            int type = (bitset >> 29) & 3;
            int id = (bitset >> 14) & 0x7fff;

            if (bitset == lastBitset) {
                continue;
            }

            lastBitset = bitset;

            if (type == 2) {
                handleLocOptions(bitset, x, z, id);
            } else if (type == 1) {
                handleNPCOptions(x, z, id);
            } else if (type == 0) {
                handlePlayerOptions(x, z, id);
            } else if (type == 3) {
                handleObjStackOptions(x, z);
            }
        }
    }

    private void handleLocOptions(int bitset, int x, int z, int id) {
        if (scene.getInfo(currentLevel, x, z, bitset) < 0) {
            return;
        }

        LocType loc = LocType.get(id);

        if (loc.overrideTypeIDs != null) {
            loc = loc.getOverrideType();
        }

        if (loc == null) {
            return;
        }

        if (objSelected == 1) {
            addMenuOption("Use " + selectedObjName + " with @cya@" + loc.name, 62, x, z, bitset);
        } else if (spellSelected == 1) {
            if ((activeSpellFlags & 4) == 4) {
                addMenuOption(spellCaption + " @cya@" + loc.name, 956, x, z, bitset);
            }
        } else {
            if (loc.options != null) {
                for (int op = 4; op >= 0; op--) {
                    if (loc.options[op] != null) {
                        addMenuOption(loc.options[op] + " @cya@" + loc.name, LOC_OP_ACTION[op], x, z, bitset);
                    }
                }
            }
            addMenuOption("Examine @cya@" + loc.name, 1226, x, z, loc.index << 14);
        }
    }

    private void handleNPCOptions(int x, int z, int d) {
        NPCEntity npc = npcs[d];

        if ((npc.type.size == 1) && ((npc.x & 0x7f) == 64) && ((npc.z & 0x7f) == 64)) {
            for (int i = 0; i < npcCount; i++) {
                NPCEntity other = npcs[npcIDs[i]];
                if ((other != null) && (other != npc) && (other.type.size == 1) && (other.x == npc.x) && (other.z == npc.z)) {
                    addNPCOptions(other.type, npcIDs[i], z, x);
                }
            }

            for (int i = 0; i < playerCount; i++) {
                PlayerEntity other = players[playerIDs[i]];
                if ((other != null) && (other.x == npc.x) && (other.z == npc.z)) {
                    addPlayerOptions(x, playerIDs[i], other, z);
                }
            }
        }

        addNPCOptions(npc.type, d, z, x);
    }

    private void handlePlayerOptions(int x, int z, int id) {
        PlayerEntity player = players[id];

        if (((player.x & 0x7f) == 64) && ((player.z & 0x7f) == 64)) {
            for (int i = 0; i < npcCount; i++) {
                NPCEntity other = npcs[npcIDs[i]];
                if ((other != null) && (other.type.size == 1) && (other.x == player.x) && (other.z == player.z)) {
                    addNPCOptions(other.type, npcIDs[i], z, x);
                }
            }

            for (int i = 0; i < playerCount; i++) {
                PlayerEntity other = players[playerIDs[i]];
                if ((other != null) && (other != player) && (other.x == player.x) && (other.z == player.z)) {
                    addPlayerOptions(x, playerIDs[i], other, z);
                }
            }
        }

        addPlayerOptions(x, id, player, z);
    }

    private void handleObjStackOptions(int x, int z) {
        DoublyLinkedList list = levelObjStacks[currentLevel][x][z];
        if (list == null) {
            return;
        }

        for (ObjEntity obj = (ObjEntity) list.peekBack(); obj != null; obj = (ObjEntity) list.next()) {
            ObjType type = ObjType.get(obj.id);

            if (objSelected == 1) {
                addMenuOption("Use " + selectedObjName + " with @lre@" + type.name, 511, x, z, obj.id);
            } else if (spellSelected == 1) {
                if ((activeSpellFlags & 1) == 1) {
                    addMenuOption(spellCaption + " @lre@" + type.name, 94, x, z, obj.id);
                }
            } else {
                for (int op = 4; op >= 0; op--) {
                    if ((type.options != null) && (type.options[op] != null)) {
                        addMenuOption(type.options[op] + " @lre@" + type.name, OBJ_OP_ACTION[op], x, z, obj.id);
                    } else if (op == 2) {
                        addMenuOption("Take @lre@" + type.name, 234, x, z, obj.id);
                    }
                }

                addMenuOption("Examine @lre@" + type.name, 1448, x, z, obj.id);
            }
        }
    }

    public void debug() {
        StringJoiner text = new StringJoiner("\n");
        text.add("flame-cycle:" + flameCycle);
        if (ondemand != null) {
            text.add("Od-cycle:" + ondemand.cycle);
            text.add("Od-remaining:" + ondemand.remaining());
            for (OnDemandRequest request : ondemand.requests) {
                text.add(request.toString());
            }
        }
        text.add("loop-cycle:" + loopCycle);
        text.add("draw-cycle:" + drawCycle);
        text.add("ptype:" + packetType);
        text.add("psize:" + packetSize);
        text.add("scene-state:" + sceneState);
        text.add("draw-state:" + checkScene());
        text.add("connection:" + connection);
        Log.info(text.toString());
        super.debug = true;
    }

    /**
     * The sidebar tab each number key opens: 1 combat, 2 inventory, 3 prayer, 4 spellbook,
     * 5 worn equipment, 6 game options, 7 player controls.
     */
    private static final int[] NUMBER_KEY_TABS = {0, 3, 5, 6, 4, 11, 12};
    /**
     * The tab Esc opens.
     */
    private static final int LOGOUT_TAB = 10;

    private static boolean isEnterKey(int key) {
        return (key == 13) || (key == KeyEvent.VK_ENTER);
    }

    /**
     * Opens the tab for a hotkey (number keys 1-7, Esc), as clicking it would.
     */
    private void handleTabHotkey(int key) {
        int tab;
        if ((key >= '1') && (key <= '7')) {
            tab = NUMBER_KEY_TABS[key - '1'];
        } else if (key == KEY_ESCAPE) {
            tab = LOGOUT_TAB;
        } else {
            return;
        }
        if (tabInterfaceID[tab] != -1) {
            redrawSidebar = true;
            selectedTab = tab;
            redrawSideicons = true;
        }
    }

    public void handleInputKey() {
        do {
            int key = pollKey();

            if (key == -1) {
                break;
            }

            if ((viewportInterfaceID != -1) && (viewportInterfaceID == reportAbuseInterfaceID)) {
                handleInputReportAbuseKey(key);
            } else if (showSocialInput) {
                handleInputSocialKey(key);
            } else if (chatbackInputType == 1) {
                handleInputAmountKey(key);
            } else if (chatbackInputType == 2) {
                handleInputNameKey(key);
            } else if ((chatInterfaceID == -1) && chatInputActive) {
                handleInputChatKey(key);
            } else if ((chatInterfaceID == -1) && isEnterKey(key)) {
                chatInputActive = true;
                redrawChatback = true;
            } else {
                handleTabHotkey(key);
            }
        } while (true);
    }

    private void handleHdCommand(boolean hd) {
        if (hd == isHd()) {
            addMessage(0, "", hd ? "HD mode is already on. Type ::ld to turn it off." : "HD mode is already off. Type ::hd to turn it on.");
        } else if (hd) {
            addMessage(0, "", "Starting HD mode...");
        }
        setHd(hd);
    }

    @Override
    public void hdChanged(Throwable problem) {
        if (!ingame) {
            return;
        }
        if (problem != null) {
            addMessage(0, "", "HD mode does not work on this computer, so it is off.");
        } else {
            addMessage(0, "", isHd() ? "HD mode is on. Type ::ld to turn it off." : "HD mode is off. Type ::hd to turn it on.");
        }
    }

    private void handleInputChatKey(int key) {
        // https://www.asciitable.com/
        // 32 to 122 is all numbers and symbols excluding: {}|~
        if ((key >= 32) && (key <= 122) && (chatTyped.length() < 80)) {
            chatTyped += (char) key;
            redrawChatback = true;
        }

        if ((key == KeyEvent.VK_BACK_SPACE) && (chatTyped.length() > 0)) {
            chatTyped = chatTyped.substring(0, chatTyped.length() - 1);
            redrawChatback = true;
        }

        /*Carriage Return*/
        if (((key == 13) || (key == KeyEvent.VK_ENTER)) && (chatTyped.length() > 0)) {
            if (rights == 2) {
                if (chatTyped.equals("::clientdrop")) {
                    tryReconnect();
                }
                if (chatTyped.equals("::lag")) {
                    debug();
                }
                if (chatTyped.equals("::prefetchmusic")) {
                    for (int i = 0; i < ondemand.getFileCount(2); i++) {
                        ondemand.prefetch((byte) 1, 2, i);
                    }
                }
                if (chatTyped.equals("::perf")) {
                    showPerformance = !showPerformance;
                }
                if (chatTyped.equals("::occluders")) {
                    showOccluders = !showOccluders;
                }
                if (chatTyped.equals("::traffic")) {
                    showTraffic = !showTraffic;
                }
                if (chatTyped.equals("::noclip")) {
                    for (int level = 0; level < 4; level++) {
                        for (int x = 1; x < 103; x++) {
                            for (int z = 1; z < 103; z++) {
                                levelCollisionMap[level].flags[x][z] = 0;
                            }
                        }
                    }
                }
            }

            String command = chatTyped.trim();
            if (command.equalsIgnoreCase("::hd") || command.equalsIgnoreCase("::ld")) {
                // How the game is drawn is up to this client, so the server is not told.
                handleHdCommand(command.equalsIgnoreCase("::hd"));
            } else if (chatTyped.startsWith("::")) {
                out.writeOp(103);
                out.write8(chatTyped.length() - 1);
                out.writeString(chatTyped.substring(2));
            } else {
                String s = chatTyped.toLowerCase(Locale.ROOT);

                int color = 0;
                if (s.startsWith("yellow:")) {
                    color = 0;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("red:")) {
                    color = 1;
                    chatTyped = chatTyped.substring(4);
                } else if (s.startsWith("green:")) {
                    color = 2;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("cyan:")) {
                    color = 3;
                    chatTyped = chatTyped.substring(5);
                } else if (s.startsWith("purple:")) {
                    color = 4;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("white:")) {
                    color = 5;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("flash1:")) {
                    color = 6;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("flash2:")) {
                    color = 7;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("flash3:")) {
                    color = 8;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("glow1:")) {
                    color = 9;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("glow2:")) {
                    color = 10;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("glow3:")) {
                    color = 11;
                    chatTyped = chatTyped.substring(6);
                }

                s = chatTyped.toLowerCase(Locale.ROOT);
                int style = 0;

                if (s.startsWith("wave:")) {
                    style = 1;
                    chatTyped = chatTyped.substring(5);
                } else if (s.startsWith("wave2:")) {
                    style = 2;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("shake:")) {
                    style = 3;
                    chatTyped = chatTyped.substring(6);
                } else if (s.startsWith("scroll:")) {
                    style = 4;
                    chatTyped = chatTyped.substring(7);
                } else if (s.startsWith("slide:")) {
                    style = 5;
                    chatTyped = chatTyped.substring(6);
                }

                out.writeOp(4);
                out.write8(0);
                int startPosition = out.position;
                out.write8S(style);
                out.write8S(color);
                chatBuffer.position = 0;
                ChatCompression.pack(chatTyped, chatBuffer);
                out.writeA(chatBuffer.data, 0, chatBuffer.position);
                out.writeSize(out.position - startPosition);
                chatTyped = ChatCompression.format(chatTyped);
                chatTyped = Censor.filter(chatTyped);
                localPlayer.chat = chatTyped;
                localPlayer.chatColor = color;
                localPlayer.chatStyle = style;
                localPlayer.chatTimer = 150;
                if (rights == 2) {
                    addMessage(2, "@cr2@" + localPlayer.name, localPlayer.chat);
                } else if (rights == 1) {
                    addMessage(2, "@cr1@" + localPlayer.name, localPlayer.chat);
                } else {
                    addMessage(2, localPlayer.name, localPlayer.chat);
                }
                if (publicChatSetting == 2) {
                    publicChatSetting = 3;
                    redrawPrivacySettings = true;
                    out.writeOp(95);
                    out.write8(publicChatSetting);
                    out.write8(privateChatSetting);
                    out.write8(tradeChatSetting);
                }
            }
            chatTyped = "";
            redrawChatback = true;
        }

        if (isEnterKey(key) || (key == KEY_ESCAPE)) {
            // Sent, an empty line, or Esc: stop typing. Esc keeps the unsent text for next time.
            chatInputActive = false;
            redrawChatback = true;
        }
    }

    private void handleInputNameKey(int key) {
        // https://www.asciitable.com/
        // 32 to 122 is all alpha, numbers and symbols excluding: {}|~
        if ((key >= 32) && (key <= 122) && (chatbackInput.length() < 12)) {
            chatbackInput += (char) key;
            redrawChatback = true;
        }
        if ((key == KeyEvent.VK_BACK_SPACE) && (chatbackInput.length() > 0)) {
            chatbackInput = chatbackInput.substring(0, chatbackInput.length() - 1);
            redrawChatback = true;
        }
        if ((key == 13) || (key == KeyEvent.VK_ENTER)) {
            if (chatbackInput.length() > 0) {
                out.writeOp(60);
                out.write64(StringUtil.toBase37(chatbackInput));
            }
            chatbackInputType = 0;
            redrawChatback = true;
        }
    }

    private void handleInputAmountKey(int key) {
        // https://www.asciitable.com/
        if ((key >= '0') && (key <= '9') && (chatbackInput.length() < 10)) {
            chatbackInput += (char) key;
            redrawChatback = true;
        }
        if ((key == KeyEvent.VK_BACK_SPACE) && (chatbackInput.length() > 0)) {
            chatbackInput = chatbackInput.substring(0, chatbackInput.length() - 1);
            redrawChatback = true;
        }
        if ((key == 13) || (key == KeyEvent.VK_ENTER)) {
            if (chatbackInput.length() > 0) {
                // Ten digits can be more than fits: that means as many as possible.
                out.writeOp(208);
                out.write32((int) Math.min(Long.parseLong(chatbackInput), Integer.MAX_VALUE));
            }
            chatbackInputType = 0;
            redrawChatback = true;
        }
    }

    private void handleInputSocialKey(int key) {
        // https://www.asciitable.com/
        // 32 to 122 is all alpha, numbers and symbols excluding: {}|~
        if ((key >= 32) && (key <= 122) && (socialInput.length() < 80)) {
            socialInput += (char) key;
            redrawChatback = true;
        }
        if ((key == KeyEvent.VK_BACK_SPACE) && (socialInput.length() > 0)) {
            socialInput = socialInput.substring(0, socialInput.length() - 1);
            redrawChatback = true;
        }
        if ((key == 13) || (key == KeyEvent.VK_ENTER)) {
            showSocialInput = false;
            redrawChatback = true;

            if (socialAction == 1) {
                addFriend(StringUtil.toBase37(socialInput));
            }

            if ((socialAction == 2) && (friendCount > 0)) {
                removeFriend(StringUtil.toBase37(socialInput));
            }

            if ((socialAction == 3) && (socialInput.length() > 0)) {
                out.writeOp(126);
                out.write8(0);
                int start = out.position;
                out.write64(inputFriendName37);
                ChatCompression.pack(socialInput, out);
                out.writeSize(out.position - start);
                socialInput = ChatCompression.format(socialInput);
                socialInput = Censor.filter(socialInput);
                addMessage(6, StringUtil.formatName(StringUtil.fromBase37(inputFriendName37)), socialInput);
                if (privateChatSetting == 2) {
                    privateChatSetting = 1;
                    redrawPrivacySettings = true;
                    out.writeOp(95);
                    out.write8(publicChatSetting);
                    out.write8(privateChatSetting);
                    out.write8(tradeChatSetting);
                }
            }

            if ((socialAction == 4) && (ignoreCount < 100)) {
                addIgnore(StringUtil.toBase37(socialInput));
            }

            if ((socialAction == 5) && (ignoreCount > 0)) {
                removeIgnore(StringUtil.toBase37(socialInput));
            }
        }
    }

    private void handleInputReportAbuseKey(int key) {
        if ((key == KeyEvent.VK_BACK_SPACE) && (reportAbuseInput.length() > 0)) {
            reportAbuseInput = reportAbuseInput.substring(0, reportAbuseInput.length() - 1);
        }
        // https://www.asciitable.com/
        if ((((key >= 'a') && (key <= 'z')) || ((key >= 'A') && (key <= 'Z')) || ((key >= '0') && (key <= '9')) || (key == ' ')) && (reportAbuseInput.length() < 12)) {
            reportAbuseInput += (char) key;
        }
    }

    public void handleChatMouseInput(int mouseY) {
        int line = 0;
        for (int i = 0; i < 100; i++) {
            if (messageText[i] == null) {
                continue;
            }

            int type = messageType[i];
            int y = (70 - (line * 14)) + chatScrollOffset + 4;

            if (y < -20) {
                break;
            }

            String s = messageSender[i];

            if ((s != null) && s.startsWith("@cr1@")) {
                s = s.substring(5);
            }

            if ((s != null) && s.startsWith("@cr2@")) {
                s = s.substring(5);
            }

            if (type == 0) {
                line++;
            }

            if (((type == 1) || (type == 2)) && ((type == 1) || (publicChatSetting == 0) || ((publicChatSetting == 1) && isFriend(s)))) {
                if ((mouseY > (y - 14)) && (mouseY <= y) && !s.equals(localPlayer.name)) {
                    if (rights >= 1) {
                        addMenuOption("Report abuse @whi@" + s, 606);
                    }
                    addMenuOption("Add ignore @whi@" + s, 42);
                    addMenuOption("Add friend @whi@" + s, 337);
                }
                line++;
            }

            if (((type == 3) || (type == 7)) && (splitPrivateChat == 0) && ((type == 7) || (privateChatSetting == 0) || ((privateChatSetting == 1) && isFriend(s)))) {
                if ((mouseY > (y - 14)) && (mouseY <= y)) {
                    if (rights >= 1) {
                        addMenuOption("Report abuse @whi@" + s, 606);
                    }
                    addMenuOption("Add ignore @whi@" + s, 42);
                    addMenuOption("Add friend @whi@" + s, 337);
                }
                line++;
            }

            if ((type == 4) && ((tradeChatSetting == 0) || ((tradeChatSetting == 1) && isFriend(s)))) {
                if ((mouseY > (y - 14)) && (mouseY <= y)) {
                    addMenuOption("Accept trade @whi@" + s, 484);
                }
                line++;
            }

            if (((type == 5) || (type == 6)) && (splitPrivateChat == 0) && (privateChatSetting < 2)) {
                line++;
            }

            if ((type == 8) && ((tradeChatSetting == 0) || ((tradeChatSetting == 1) && isFriend(s)))) {
                if ((mouseY > (y - 14)) && (mouseY <= y)) {
                    addMenuOption("Accept challenge @whi@" + s, 6);
                }
                line++;
            }
        }
    }

    public void updateInterfaceContent(IfType iface) {
        int type = iface.contentType;

        if (((type >= 1) && (type <= 100)) || ((type >= 701) && (type <= 800))) {
            if ((type == 1) && (friendlistStatus == 0)) {
                iface.text = "Loading friend list";
                iface.optionType = 0;
                return;
            }

            if ((type == 1) && (friendlistStatus == 1)) {
                iface.text = "Connecting to friendserver";
                iface.optionType = 0;
                return;
            }

            if ((type == 2) && (friendlistStatus != 2)) {
                iface.text = "Please wait...";
                iface.optionType = 0;
                return;
            }

            int count = friendCount;

            if (friendlistStatus != 2) {
                count = 0;
            }

            if (type > 700) {
                type -= 601;
            } else {
                type--;
            }

            if (type >= count) {
                iface.text = "";
                iface.optionType = 0;
            } else {
                iface.text = friendName[type];
                iface.optionType = 1;
            }
            return;
        }

        if (((type >= 101) && (type <= 200)) || ((type >= 801) && (type <= 900))) {
            int count = friendCount;

            if (friendlistStatus != 2) {
                count = 0;
            }

            if (type > 800) {
                type -= 701;
            } else {
                type -= 101;
            }

            if (type >= count) {
                iface.text = "";
                iface.optionType = 0;
                return;
            }

            if (friendWorld[type] == 0) {
                iface.text = "@red@Offline";
            } else if (friendWorld[type] == nodeID) {
                iface.text = "@gre@World-" + (friendWorld[type] - 9);
            } else {
                iface.text = "@yel@World-" + (friendWorld[type] - 9);
            }

            iface.optionType = 1;
            return;
        }

        if (type == 203) {
            int count = friendCount;

            if (friendlistStatus != 2) {
                count = 0;
            }

            iface.scrollableHeight = (count * 15) + 20;

            if (iface.scrollableHeight <= iface.height) {
                iface.scrollableHeight = iface.height + 1;
            }
            return;
        }

        if ((type >= 401) && (type <= 500)) {
            if ((((type -= 401)) == 0) && (friendlistStatus == 0)) {
                iface.text = "Loading ignore list";
                iface.optionType = 0;
                return;
            }

            if ((type == 1) && (friendlistStatus == 0)) {
                iface.text = "Please wait...";
                iface.optionType = 0;
                return;
            }

            int count = ignoreCount;

            if (friendlistStatus == 0) {
                count = 0;
            }

            if (type >= count) {
                iface.text = "";
                iface.optionType = 0;
            } else {
                iface.text = StringUtil.formatName(StringUtil.fromBase37(ignoreName37[type]));
                iface.optionType = IfType.OPTION_TYPE_STANDARD;
            }
            return;
        }

        if (type == 503) {
            iface.scrollableHeight = (ignoreCount * 15) + 20;

            if (iface.scrollableHeight <= iface.height) {
                iface.scrollableHeight = iface.height + 1;
            }
            return;
        }

        if (type == 327) {
            iface.modelPitch = 150;
            iface.modelYaw = (int) (Math.sin((double) loopCycle / 40D) * 256D) & 0x7ff;

            if (updateDesignModel) {
                for (int part = 0; part < 7; part++) {
                    int kit = designIdentikits[part];
                    if ((kit >= 0) && !IdkType.instances[kit].validateModel()) {
                        return;
                    }
                }

                updateDesignModel = false;

                Model[] models = new Model[7];
                int modelCount = 0;
                for (int part = 0; part < 7; part++) {
                    int kit = designIdentikits[part];
                    if (kit >= 0) {
                        models[modelCount++] = IdkType.instances[kit].getModel();
                    }
                }

                Model model = new Model(modelCount, models);
                for (int part = 0; part < 5; part++) {
                    if (designColors[part] != 0) {
                        model.recolor(designPartColor[part][0], designPartColor[part][designColors[part]]);
                        if (part == 1) {
                            model.recolor(designHairColor[0], designHairColor[designColors[part]]);
                        }
                    }
                }

                model.createLabelReferences();
                model.applyTransform(SeqType.instances[localPlayer.seqStandID].transformIDs[0]);
                model.calculateNormals(64, 850, -30, -50, -30, true);

                iface.modelType = IfType.MODEL_TYPE_PLAYER_DESIGN;
                iface.modelID = 0;

                IfType.cacheModel(0, IfType.MODEL_TYPE_PLAYER_DESIGN, model);
            }
            return;
        }

        if (type == 324) {
            if (genderButtonImage0 == null) {
                genderButtonImage0 = iface.image;
                genderButtonImage1 = iface.activeImage;
            }
            if (designGenderMale) {
                iface.image = genderButtonImage1;
            } else {
                iface.image = genderButtonImage0;
            }
            return;
        }

        if (type == 325) {
            if (genderButtonImage0 == null) {
                genderButtonImage0 = iface.image;
                genderButtonImage1 = iface.activeImage;
            }
            if (designGenderMale) {
                iface.image = genderButtonImage0;
            } else {
                iface.image = genderButtonImage1;
            }
            return;
        }

        if (type == 600) {
            iface.text = reportAbuseInput;

            if ((loopCycle % 20) < 10) {
                iface.text += "|";
            } else {
                iface.text += " ";
            }
            return;
        }

        if (type == 613) {
            if (rights >= 1) {
                if (reportAbuseMuteOption) {
                    iface.color = 0xff0000;
                    iface.text = "Moderator option: Mute player for 48 hours: <ON>";
                } else {
                    iface.color = 0xffffff;
                    iface.text = "Moderator option: Mute player for 48 hours: <OFF>";
                }
            } else {
                iface.text = "";
            }
        }

        if ((type == 650) || (type == 655)) {
            if (lastAddress != 0) {
                String text;
                if (daysSinceLastLogin == 0) {
                    text = "earlier today";
                } else if (daysSinceLastLogin == 1) {
                    text = "yesterday";
                } else {
                    text = daysSinceLastLogin + " days ago";
                }
                iface.text = "You last logged in " + text + " from: " + Signlink.dns;
            } else {
                iface.text = "";
            }
        }

        if (type == 651) {
            if (unreadMessages == 0) {
                iface.text = "0 unread messages";
                iface.color = 0xffff00;
            }

            if (unreadMessages == 1) {
                iface.text = "1 unread message";
                iface.color = 65280;
            }

            if (unreadMessages > 1) {
                iface.text = unreadMessages + " unread messages";
                iface.color = 65280;
            }
        }

        if (type == 652) {
            if (daysSinceRecoveriesChanged == 201) {
                if (warnMembersInNonMembers == 1) {
                    iface.text = "@yel@This is a non-members world: @whi@Since you are a member we";
                } else {
                    iface.text = "";
                }
            } else if (daysSinceRecoveriesChanged == 200) {
                iface.text = "You have not yet set any password recovery questions.";
            } else {
                String text;

                if (daysSinceRecoveriesChanged == 0) {
                    text = "Earlier today";
                } else if (daysSinceRecoveriesChanged == 1) {
                    text = "Yesterday";
                } else {
                    text = daysSinceRecoveriesChanged + " days ago";
                }
                iface.text = text + " you changed your recovery questions";
            }
        }

        if (type == 653) {
            if (daysSinceRecoveriesChanged == 201) {
                if (warnMembersInNonMembers == 1) {
                    iface.text = "@whi@recommend you use a members world instead. You may use";
                } else {
                    iface.text = "";
                }
            } else if (daysSinceRecoveriesChanged == 200) {
                iface.text = "We strongly recommend you do so now to secure your account.";
            } else {
                iface.text = "If you do not remember making this change then cancel it immediately";
            }
        }

        if (type == 654) {
            if (daysSinceRecoveriesChanged == 201) {
                if (warnMembersInNonMembers == 1) {
                    iface.text = "@whi@this world but member benefits are unavailable whilst here.";
                } else {
                    iface.text = "";
                }
                return;
            }
            if (daysSinceRecoveriesChanged == 200) {
                iface.text = "Do this from the 'account management' area on our front webpage";
                return;
            }
            iface.text = "Do this from the 'account management' area on our front webpage";
        }
    }

    public void drawPrivateMessages() {
        if (splitPrivateChat == 0) {
            return;
        }

        BitmapFont font = fontPlain12;
        int i = 0;
        if (systemUpdateTimer != 0) {
            i = 1;
        }
        for (int j = 0; j < 100; j++) {
            if (messageText[j] != null) {
                int k = messageType[j];
                String s = messageSender[j];
                byte byte1 = 0;
                if ((s != null) && s.startsWith("@cr1@")) {
                    s = s.substring(5);
                    byte1 = 1;
                }
                if ((s != null) && s.startsWith("@cr2@")) {
                    s = s.substring(5);
                    byte1 = 2;
                }
                if (((k == 3) || (k == 7)) && ((k == 7) || (privateChatSetting == 0) || ((privateChatSetting == 1) && isFriend(s)))) {
                    int l = 329 - (i * 13);
                    int k1 = 4;
                    font.drawString("From", k1, l, 0);
                    font.drawString("From", k1, l - 1, 65535);
                    k1 += font.stringWidthTaggable("From ");
                    if (byte1 == 1) {
                        imageModIcons[0].blit(k1, l - 12);
                        k1 += 14;
                    }
                    if (byte1 == 2) {
                        imageModIcons[1].blit(k1, l - 12);
                        k1 += 14;
                    }
                    font.drawString(s + ": " + messageText[j], k1, l, 0);
                    font.drawString(s + ": " + messageText[j], k1, l - 1, 65535);
                    if (++i >= 5) {
                        return;
                    }
                }
                if ((k == 5) && (privateChatSetting < 2)) {
                    int i1 = 329 - (i * 13);
                    font.drawString(messageText[j], 4, i1, 0);
                    font.drawString(messageText[j], 4, i1 - 1, 65535);
                    if (++i >= 5) {
                        return;
                    }
                }
                if ((k == 6) && (privateChatSetting < 2)) {
                    int y = 329 - (i * 13);
                    font.drawString("To " + s + ": " + messageText[j], 4, y, 0);
                    font.drawString("To " + s + ": " + messageText[j], 4, y - 1, 65535);
                    if (++i >= 5) {
                        return;
                    }
                }
            }
        }
    }

    public void addMessage(int type, String prefix, String message) {
        if ((type == 0) && (stickyChatInterfaceID != -1)) {
            modalMessage = message;
            super.mouseClickButton = 0;
        }

        if (chatInterfaceID == -1) {
            redrawChatback = true;
        }

        for (int j = 99; j > 0; j--) {
            messageType[j] = messageType[j - 1];
            messageSender[j] = messageSender[j - 1];
            messageText[j] = messageText[j - 1];
        }

        messageType[0] = type;
        messageSender[0] = prefix;
        messageText[0] = message;
    }

    public void handleTabInput() {
        if (super.mouseClickButton == 1) {
            if ((super.mouseClickX >= 539) && (super.mouseClickX <= 573) && (super.mouseClickY >= 169) && (super.mouseClickY < 205) && (tabInterfaceID[0] != -1)) {
                redrawSidebar = true;
                selectedTab = 0;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 569) && (super.mouseClickX <= 599) && (super.mouseClickY >= 168) && (super.mouseClickY < 205) && (tabInterfaceID[1] != -1)) {
                redrawSidebar = true;
                selectedTab = 1;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 597) && (super.mouseClickX <= 627) && (super.mouseClickY >= 168) && (super.mouseClickY < 205) && (tabInterfaceID[2] != -1)) {
                redrawSidebar = true;
                selectedTab = 2;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 625) && (super.mouseClickX <= 669) && (super.mouseClickY >= 168) && (super.mouseClickY < 203) && (tabInterfaceID[3] != -1)) {
                redrawSidebar = true;
                selectedTab = 3;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 666) && (super.mouseClickX <= 696) && (super.mouseClickY >= 168) && (super.mouseClickY < 205) && (tabInterfaceID[4] != -1)) {
                redrawSidebar = true;
                selectedTab = 4;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 694) && (super.mouseClickX <= 724) && (super.mouseClickY >= 168) && (super.mouseClickY < 205) && (tabInterfaceID[5] != -1)) {
                redrawSidebar = true;
                selectedTab = 5;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 722) && (super.mouseClickX <= 756) && (super.mouseClickY >= 169) && (super.mouseClickY < 205) && (tabInterfaceID[6] != -1)) {
                redrawSidebar = true;
                selectedTab = 6;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 540) && (super.mouseClickX <= 574) && (super.mouseClickY >= 466) && (super.mouseClickY < 502) && (tabInterfaceID[7] != -1)) {
                redrawSidebar = true;
                selectedTab = 7;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 572) && (super.mouseClickX <= 602) && (super.mouseClickY >= 466) && (super.mouseClickY < 503) && (tabInterfaceID[8] != -1)) {
                redrawSidebar = true;
                selectedTab = 8;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 599) && (super.mouseClickX <= 629) && (super.mouseClickY >= 466) && (super.mouseClickY < 503) && (tabInterfaceID[9] != -1)) {
                redrawSidebar = true;
                selectedTab = 9;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 627) && (super.mouseClickX <= 671) && (super.mouseClickY >= 467) && (super.mouseClickY < 502) && (tabInterfaceID[10] != -1)) {
                redrawSidebar = true;
                selectedTab = 10;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 669) && (super.mouseClickX <= 699) && (super.mouseClickY >= 466) && (super.mouseClickY < 503) && (tabInterfaceID[11] != -1)) {
                redrawSidebar = true;
                selectedTab = 11;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 696) && (super.mouseClickX <= 726) && (super.mouseClickY >= 466) && (super.mouseClickY < 503) && (tabInterfaceID[12] != -1)) {
                redrawSidebar = true;
                selectedTab = 12;
                redrawSideicons = true;
            }
            if ((super.mouseClickX >= 724) && (super.mouseClickX <= 758) && (super.mouseClickY >= 466) && (super.mouseClickY < 502) && (tabInterfaceID[13] != -1)) {
                redrawSidebar = true;
                selectedTab = 13;
                redrawSideicons = true;
            }
        }
    }

    public void prepareGameScreen() {
        if (areaChatback != null) {
            return;
        }
        unloadTitle();
        imageTitle2 = null;
        imageTitle3 = null;
        imageTitle4 = null;
        imageTitle0 = null;
        imageTitle1 = null;
        imageTitle5 = null;
        imageTitle6 = null;
        imageTitle7 = null;
        imageTitle8 = null;
        areaChatback = new DrawArea(479, 96);
        areaMapback = new DrawArea(172, 156);
        Draw2D.clear();
        imageMapback.blit(0, 0);
        areaSidebar = new DrawArea(190, 261);
        areaViewport = new DrawArea(512, 334);
        Draw2D.clear();
        areaBackbase1 = new DrawArea(496, 50);
        areaBackbase2 = new DrawArea(269, 37);
        areaBackhmid1 = new DrawArea(249, 45);
        redrawTitleBackground = true;
    }

    public void drawMinimapHint(Image24 image, int x, int y) {
        int distance2 = (x * x) + (y * y);

        if ((distance2 > 4225) && (distance2 < 90000)) {
            int angle = (orbitCameraYaw + minimapAnticheatAngle) & 0x7ff;
            int sinAngle = Model.sin[angle];
            int cosAngle = Model.cos[angle];
            sinAngle = (sinAngle * 256) / (minimapZoom + 256);
            cosAngle = (cosAngle * 256) / (minimapZoom + 256);
            int directionX = ((y * sinAngle) + (x * cosAngle)) >> 16;
            int directionY = ((y * cosAngle) - (x * sinAngle)) >> 16;
            double directionAngle = Math.atan2(directionX, directionY);
            int hintX = (int) (Math.sin(directionAngle) * 63D);
            int hintY = (int) (Math.cos(directionAngle) * 57D);
            imageMapedge.drawRotated((94 + hintX + 4) - 10, 83 - hintY - 20, 20, 20, 15, 15, directionAngle, 256);
        } else {
            drawOnMinimap(image, x, y);
        }
    }

    public void handleInput() {
        if (objDragArea != 0) {
            return;
        }

        menuOption[0] = "Cancel";
        menuAction[0] = 1107;
        menuSize = 1;

        handlePrivateChatInput();
        handleViewportInput();
        handleSidebarInput();
        handleChatInput();

        sortMenuOptions();
    }

    private void handleChatInput() {
        lastHoveredInterfaceID = 0;

        if ((super.mouseX > 17) && (super.mouseY > 357) && (super.mouseX < 496) && (super.mouseY < 453)) {
            if (chatInterfaceID != -1) {
                handleInterfaceInput(IfType.instances[chatInterfaceID], 17, 357, 0);
            } else if ((super.mouseY < 434) && (super.mouseX < 426)) {
                handleChatMouseInput(super.mouseY - 357);
            }
        }

        if ((chatInterfaceID != -1) && (lastHoveredInterfaceID != chatHoveredInterfaceID)) {
            redrawChatback = true;
            chatHoveredInterfaceID = lastHoveredInterfaceID;
        }
    }

    private void handleViewportInput() {
        lastHoveredInterfaceID = 0;

        if ((super.mouseX > 4) && (super.mouseY > 4) && (super.mouseX < 516) && (super.mouseY < 338)) {
            if (viewportInterfaceID != -1) {
                handleInterfaceInput(IfType.instances[viewportInterfaceID], 4, 4, 0);
            } else {
                handleViewportOptions();
            }
        }

        if (lastHoveredInterfaceID != viewportHoveredInterfaceID) {
            viewportHoveredInterfaceID = lastHoveredInterfaceID;
        }
    }

    private void handleSidebarInput() {
        lastHoveredInterfaceID = 0;

        if ((super.mouseX > 553) && (super.mouseY > 205) && (super.mouseX < 743) && (super.mouseY < 466)) {
            if (sidebarInterfaceID != -1) {
                handleInterfaceInput(IfType.instances[sidebarInterfaceID], 553, 205, 0);
            } else if (tabInterfaceID[selectedTab] != -1) {
                handleInterfaceInput(IfType.instances[tabInterfaceID[selectedTab]], 553, 205, 0);
            }
        }

        if (lastHoveredInterfaceID != sidebarHoveredInterfaceID) {
            redrawSidebar = true;
            sidebarHoveredInterfaceID = lastHoveredInterfaceID;
        }
    }

    private void sortMenuOptions() {
        // The code below pushes menu options with an action greater than 1000 to the bottom, reducing its priority.
        boolean done = false;
        while (!done) {
            done = true;
            for (int i = 0; i < (menuSize - 1); i++) {
                if ((menuAction[i] >= 1000) || (menuAction[i + 1] <= 1000)) {
                    continue;
                }

                String tmp0 = menuOption[i];
                menuOption[i] = menuOption[i + 1];
                menuOption[i + 1] = tmp0;

                int tmp1 = menuAction[i];
                menuAction[i] = menuAction[i + 1];
                menuAction[i + 1] = tmp1;

                tmp1 = menuParamA[i];
                menuParamA[i] = menuParamA[i + 1];
                menuParamA[i + 1] = tmp1;

                tmp1 = menuParamB[i];
                menuParamB[i] = menuParamB[i + 1];
                menuParamB[i + 1] = tmp1;

                tmp1 = menuParamC[i];
                menuParamC[i] = menuParamC[i + 1];
                menuParamC[i + 1] = tmp1;

                done = false;
            }
        }
    }

    public int mix(int src, int dst, int alpha) {
        int invAlpha = 256 - alpha;

        //                 0xAARRGGBB
        int srcRB = (src & 0x00FF00FF) * invAlpha; // mul R and B (invAlpha of 256 is the same as << 8)
        //                 0xRRR0BBB0
        // This multiplication causes the channels to shift. Since it most likely shifts on the magnitude of bits and
        // not bytes, this will cause the channels to be contained within 2 bytes. You can imagine the first byte being
        // its whole value, and the second byte being its 'fractional' value. Like a fixed-integer.

        //                 0xAARRGGBB
        int srcG = (src & 0x0000FF00) * invAlpha; // mul G
        //                 0x00GGG000
        // same as above but with only a single channel

        // same as above, just with alpha instead of invAlpha
        int dstRB = (dst & 0x00FF00FF) * alpha;
        int dstG = (dst & 0x0000FF00) * alpha;

        // Then we add the products together and trim off the fractional bits. Now it's just the Red and Blue channels
        // left shifted by 8.           0xRRR0BBB0
        //                      becomes 0xRR00BB00
        int finalRB = (srcRB + dstRB) & 0xFF00FF00;

        //                           0x00GGG000
        //                   becomes 0x00GG0000
        int finalG = (srcG + dstG) & 0x00FF0000;

        // Now we just add the channels back to each other
        //                      0xRR00BB00
        //                    + 0x00GG0000
        //                    = 0xRRGGBB00
        // And the result is our RGB channels left shifted by 8.
        return (finalRB + finalG) >> 8;
    }

    /**
     * Starts to log in. The rest happens in {@link #updateLogin()}, while the game loop goes on.
     *
     * @param reconnect to go on with the game that lost its connection.
     */
    public void login(String username, String password, boolean reconnect) {
        cancelLogin();
        if (!reconnect) {
            loginMessage0 = "";
            loginMessage1 = "Connecting to server...";
        }
        loginAttempt = new LoginAttempt(this, username, password, reconnect);
        startThread(loginAttempt, "login", 5);
    }

    private void cancelLogin() {
        if (loginAttempt != null) {
            loginAttempt.cancel();
            loginAttempt = null;
        }
    }

    /**
     * Shows how the login is getting on, and starts the game when it has worked.
     */
    private void updateLogin() {
        LoginAttempt attempt = loginAttempt;
        LoginAttempt.Result result = attempt.result();
        LoginAttempt.Message message = attempt.message();

        if (!attempt.reconnect) {
            loginMessage0 = message.line0();
            loginMessage1 = message.line1();
        }

        if (result == null) {
            if (!attempt.reconnect) {
                updateTitle();
            }
            return;
        }

        loginAttempt = null;
        if (connection != null) {
            // The one that was lost. A server that still had the player in the game takes them over from
            // it, so it stays open until then.
            connection.close();
        }
        connection = result.connection();

        if (connection != null) {
            randomIn = result.randomIn();
            out.random = result.randomOut();
            if (result.answer() == LoginAttempt.SAME_SESSION) {
                resumeSession();
            } else {
                startSession(result.rights(), result.flagged());
            }
        } else if (attempt.reconnect) {
            logout();
        }
    }

    private void startSession(int rights, boolean flagged) {
        this.rights = rights;
        this.flagged = flagged;
        prevMousePressTime = 0L;
        lastWriteDuplicates = 0;
        mouseRecorder.length = 0;
        super.focused = true;
        _focused = true;
        ingame = true;
        out.position = 0;
        in.position = 0;
        packetType = -1;
        lastPacketType0 = -1;
        lastPacketType1 = -1;
        lastPacketType2 = -1;
        packetSize = 0;
        idleNetCycles = 0;
        systemUpdateTimer = 0;
        idleTimeout = 0;
        hintType = 0;
        menuSize = 0;
        menuVisible = false;
        super.idleCycles = 0;
        Arrays.fill(messageText, null);
        objSelected = 0;
        spellSelected = 0;
        sceneState = 0;
        waveCount = 0;
        cameraAnticheatOffsetX = (int) (Math.random() * 100D) - 50;
        cameraAnticheatOffsetZ = (int) (Math.random() * 110D) - 55;
        cameraAnticheatAngle = (int) (Math.random() * 80D) - 40;
        minimapAnticheatAngle = (int) (Math.random() * 120D) - 60;
        minimapZoom = (int) (Math.random() * 30D) - 20;
        orbitCameraYaw = ((int) (Math.random() * 20D) - 10) & 0x7ff;
        minimapState = 0;
        minimapLevel = -1;
        flagSceneTileX = 0;
        flagSceneTileZ = 0;
        playerCount = 0;
        npcCount = 0;
        for (int i = 0; i < MAX_PLAYER_COUNT; i++) {
            players[i] = null;
            playerAppearanceBuffer[i] = null;
        }
        for (int i = 0; i < 16384; i++) {
            npcs[i] = null;
        }
        localPlayer = players[LOCAL_PLAYER_INDEX] = new PlayerEntity();
        projectiles.clear();
        spotanims.clear();
        for (int level = 0; level < 4; level++) {
            for (int x = 0; x < 104; x++) {
                for (int z = 0; z < 104; z++) {
                    levelObjStacks[level][x][z] = null;
                }
            }
        }
        temporaryLocs = new DoublyLinkedList();
        friendlistStatus = 0;
        friendCount = 0;
        ignoreCount = 0;
        stickyChatInterfaceID = -1;
        chatInterfaceID = -1;
        viewportInterfaceID = -1;
        sidebarInterfaceID = -1;
        viewportOverlayInterfaceID = -1;
        pressedContinueOption = false;
        selectedTab = 3;
        chatbackInputType = 0;
        menuVisible = false;
        showSocialInput = false;
        modalMessage = null;
        multizone = 0;
        flashingTab = -1;
        designGenderMale = true;
        validateCharacterDesign();
        for (int i = 0; i < 5; i++) {
            designColors[i] = 0;
        }
        for (int i = 0; i < 5; i++) {
            playerOptions[i] = null;
            playerOptionPushDown[i] = false;
        }
        hdScenes[0].clear(); // the last player's world
        prepareGameScreen();
    }

    private void resumeSession() {
        ingame = true;
        out.position = 0;
        in.position = 0;
        packetType = -1;
        lastPacketType0 = -1;
        lastPacketType1 = -1;
        lastPacketType2 = -1;
        packetSize = 0;
        idleNetCycles = 0;
        systemUpdateTimer = 0;
        menuSize = 0;
        menuVisible = false;
        sceneLoadStartTime = System.currentTimeMillis();
    }

    public boolean tryMove(int type, int srcX, int srcZ, int dx, int dz, int locType, int locWidth, int locLength, int locAngle, int locInteractionFlags, boolean tryNearest) {
        byte sceneWidth = 104;
        byte sceneLength = 104;
        for (int x = 0; x < sceneWidth; x++) {
            for (int z = 0; z < sceneLength; z++) {
                bfsDirection[x][z] = 0;
                bfsCost[x][z] = 99999999;
            }
        }

        int x = srcX;
        int z = srcZ;

        bfsDirection[srcX][srcZ] = 99;
        bfsCost[srcX][srcZ] = 0;

        int steps = 0;
        int length = 0;

        bfsStepX[steps] = srcX;
        bfsStepZ[steps++] = srcZ;

        boolean arrived = false;
        int bufferSize = bfsStepX.length;
        int[][] flags = levelCollisionMap[currentLevel].flags;

        while (length != steps) {
            x = bfsStepX[length];
            z = bfsStepZ[length];
            length = (length + 1) % bufferSize;

            if ((x == dx) && (z == dz)) {
                arrived = true;
                break;
            }

            if (locType != 0) {
                if (((locType < 5) || (locType == 10)) && levelCollisionMap[currentLevel].reachedWall(x, z, dx, dz, locType - 1, locAngle)) {
                    arrived = true;
                    break;
                }
                if ((locType < 10) && levelCollisionMap[currentLevel].reachedWallDecoration(x, z, dx, dz, locType - 1, locAngle)) {
                    arrived = true;
                    break;
                }
            }

            if ((locWidth != 0) && (locLength != 0) && levelCollisionMap[currentLevel].reachedLoc(x, z, dx, dz, locWidth, locLength, locInteractionFlags)) {
                arrived = true;
                break;
            }

            int nextCost = bfsCost[x][z] + 1;

            if ((x > 0) && (bfsDirection[x - 1][z] == 0) && ((flags[x - 1][z] & 0x1280108) == 0)) {
                bfsStepX[steps] = x - 1;
                bfsStepZ[steps] = z;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x - 1][z] = 2;
                bfsCost[x - 1][z] = nextCost;
            }

            if ((x < (sceneWidth - 1)) && (bfsDirection[x + 1][z] == 0) && ((flags[x + 1][z] & 0x1280180) == 0)) {
                bfsStepX[steps] = x + 1;
                bfsStepZ[steps] = z;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x + 1][z] = 8;
                bfsCost[x + 1][z] = nextCost;
            }

            if ((z > 0) && (bfsDirection[x][z - 1] == 0) && ((flags[x][z - 1] & 0x1280102) == 0)) {
                bfsStepX[steps] = x;
                bfsStepZ[steps] = z - 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x][z - 1] = 1;
                bfsCost[x][z - 1] = nextCost;
            }

            if ((z < (sceneLength - 1)) && (bfsDirection[x][z + 1] == 0) && ((flags[x][z + 1] & 0x1280120) == 0)) {
                bfsStepX[steps] = x;
                bfsStepZ[steps] = z + 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x][z + 1] = 4;
                bfsCost[x][z + 1] = nextCost;
            }

            if ((x > 0) && (z > 0) && (bfsDirection[x - 1][z - 1] == 0) && ((flags[x - 1][z - 1] & 0x128010e) == 0) && ((flags[x - 1][z] & 0x1280108) == 0) && ((flags[x][z - 1] & 0x1280102) == 0)) {
                bfsStepX[steps] = x - 1;
                bfsStepZ[steps] = z - 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x - 1][z - 1] = 3;
                bfsCost[x - 1][z - 1] = nextCost;
            }

            if ((x < (sceneWidth - 1)) && (z > 0) && (bfsDirection[x + 1][z - 1] == 0) && ((flags[x + 1][z - 1] & 0x1280183) == 0) && ((flags[x + 1][z] & 0x1280180) == 0) && ((flags[x][z - 1] & 0x1280102) == 0)) {
                bfsStepX[steps] = x + 1;
                bfsStepZ[steps] = z - 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x + 1][z - 1] = 9;
                bfsCost[x + 1][z - 1] = nextCost;
            }

            if ((x > 0) && (z < (sceneLength - 1)) && (bfsDirection[x - 1][z + 1] == 0) && ((flags[x - 1][z + 1] & 0x1280138) == 0) && ((flags[x - 1][z] & 0x1280108) == 0) && ((flags[x][z + 1] & 0x1280120) == 0)) {
                bfsStepX[steps] = x - 1;
                bfsStepZ[steps] = z + 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x - 1][z + 1] = 6;
                bfsCost[x - 1][z + 1] = nextCost;
            }

            if ((x < (sceneWidth - 1)) && (z < (sceneLength - 1)) && (bfsDirection[x + 1][z + 1] == 0) && ((flags[x + 1][z + 1] & 0x12801e0) == 0) && ((flags[x + 1][z] & 0x1280180) == 0) && ((flags[x][z + 1] & 0x1280120) == 0)) {
                bfsStepX[steps] = x + 1;
                bfsStepZ[steps] = z + 1;
                steps = (steps + 1) % bufferSize;
                bfsDirection[x + 1][z + 1] = 12;
                bfsCost[x + 1][z + 1] = nextCost;
            }
        }

        tryMoveNearest = 0;

        if (!arrived) {
            if (tryNearest) {
                int min = 100;
                for (int padding = 1; padding < 2; padding++) {
                    for (int px = dx - padding; px <= (dx + padding); px++) {
                        for (int pz = dz - padding; pz <= (dz + padding); pz++) {
                            if ((px >= 0) && (pz >= 0) && (px < 104) && (pz < 104) && (bfsCost[px][pz] < min)) {
                                min = bfsCost[px][pz];
                                x = px;
                                z = pz;
                                tryMoveNearest = 1;
                                arrived = true;
                            }
                        }
                    }
                    if (arrived) {
                        break;
                    }
                }
            }
            if (!arrived) {
                return false;
            }
        }

        length = 0;
        bfsStepX[length] = x;
        bfsStepZ[length++] = z;

        int dir = bfsDirection[x][z];
        int next = dir;

        // build our path into bfsStepX/Z starting from our destination.
        // bfsStep[0->n] (dst->src)
        while ((x != srcX) || (z != srcZ)) {
            if (next != dir) {
                dir = next;
                bfsStepX[length] = x;
                bfsStepZ[length++] = z;
            }

            if ((next & 2) != 0) {
                x++;
            } else if ((next & 8) != 0) {
                x--;
            }

            if ((next & 1) != 0) {
                z++;
            } else if ((next & 4) != 0) {
                z--;
            }

            next = bfsDirection[x][z];
        }

        if (length > 0) {
            int count = length;

            // a move packet is limited to 25 steps
            if (count > 25) {
                count = 25;
            }

            length--;

            int startX = bfsStepX[length];
            int startZ = bfsStepZ[length];

            if (type == 0) {
                out.writeOp(164);
                out.write8(count + count + 3);
            } else if (type == 1) {
                out.writeOp(248);
                out.write8(count + count + 3 + 14);
            } else if (type == 2) {
                out.writeOp(98);
                out.write8(count + count + 3);
            }

            out.write16LEA(startX + sceneBaseTileX);

            flagSceneTileX = bfsStepX[0];
            flagSceneTileZ = bfsStepZ[0];

            for (int i = 1; i < count; i++) {
                length--;
                out.write8(bfsStepX[length] - startX);
                out.write8(bfsStepZ[length] - startZ);
            }

            out.write16LE(startZ + sceneBaseTileZ);
            out.write8C((super.actionKey[5] != 1) ? 0 : 1);
            return true;
        }

        return type != 1;
    }

    public void readNPCUpdates() {
        in.accessBytes();

        for (int i = 0; i < entityUpdateCount; i++) {
            NPCEntity npc = npcs[entityUpdateIDs[i]];
            int updates = in.readU8();

            if ((updates & 0x10) != 0) {
                readNPCAnimation(npc);
            }

            if ((updates & 0x8) != 0) {
                readNPCDamage0(npc);
            }

            if ((updates & 0x80) != 0) {
                readNPCGraphic(npc);
            }

            if ((updates & 0x20) != 0) {
                readNPCTargetEntity(npc);
            }

            if ((updates & 0x1) != 0) {
                readNPCChat(npc);
            }

            if ((updates & 0x40) != 0) {
                readNPCDamage1(npc);
            }

            if ((updates & 0x2) != 0) {
                readNPCTransform(npc);
            }

            if ((updates & 0x4) != 0) {
                readNPCTargetTile(npc);
            }
        }
    }

    private void readNPCGraphic(NPCEntity npc) {
        npc.spotanimID = toSpotanimID(in.readU16());
        npc.spotanimOffset = in.readU16();
        npc.spotanimLastCycle = loopCycle + in.readU16();
        npc.spotanimFrame = 0;
        npc.spotanimCycle = 0;
        if (npc.spotanimLastCycle > loopCycle) {
            npc.spotanimFrame = -1;
        }
    }

    private void readNPCTargetEntity(NPCEntity npc) {
        npc.targetID = toTargetID(in.readU16());
    }

    private void readNPCTargetTile(NPCEntity npc) {
        npc.targetTileX = in.readU16LE();
        npc.targetTileZ = in.readU16LE();
    }

    private void readNPCChat(NPCEntity npc) {
        npc.chat = in.readString();
        npc.chatTimer = 100;
    }

    private void readNPCDamage1(NPCEntity npc) {
        int damage = in.readU8C();
        int type = in.readU8S();
        hit(npc, type, damage);
        npc.combatCycle = loopCycle + 300;
        npc.health = in.readU8S();
        npc.totalHealth = in.readU8C();
    }

    private void readNPCTransform(NPCEntity npc) {
        int id = in.readU16LEA();
        if (!isKnown("NPC", id, NPCType.count)) {
            return;
        }
        setType(npc, NPCType.get(id));
    }

    private static void setType(NPCEntity npc, NPCType type) {
        npc.type = type;
        npc.size = type.size;
        npc.turnSpeed = type.turnSpeed;
        npc.seqWalkID = type.seqWalkID;
        npc.seqTurnAroundID = type.seqTurnAroundID;
        npc.seqTurnLeftID = type.seqTurnLeftID;
        npc.seqTurnRightID = type.seqTurnRightID;
        npc.seqStandID = type.seqStandID;
    }

    private void readNPCAnimation(NPCEntity npc) {
        int seqID = toSeqID(in.readU16LE());
        int delay = in.readU8();
        if ((seqID == npc.primarySeqID) && (seqID != -1)) {
            int style = SeqType.instances[seqID].replayStyle;

            if (style == 1) {
                npc.primarySeqFrame = 0;
                npc.primarySeqCycle = 0;
                npc.primarySeqDelay = delay;
                npc.primarySeqLoop = 0;
            }

            if (style == 2) {
                npc.primarySeqLoop = 0;
            }
        } else if ((seqID == -1) || (npc.primarySeqID == -1) || (SeqType.instances[seqID].priority >= SeqType.instances[npc.primarySeqID].priority)) {
            npc.primarySeqID = seqID;
            npc.primarySeqFrame = 0;
            npc.primarySeqCycle = 0;
            npc.primarySeqDelay = delay;
            npc.primarySeqLoop = 0;
            npc.seqPathLength = npc.pathLength;
        }
    }

    private void readNPCDamage0(NPCEntity npc) {
        int damage = in.readU8A();
        int type = in.readU8C();
        hit(npc, type, damage);
        npc.combatCycle = loopCycle + 300;
        npc.health = in.readU8A();
        npc.totalHealth = in.readU8();
    }

    public void addNPCOptions(NPCType type, int npcID, int tileZ, int tileX) {
        if (menuSize >= 400) {
            return;
        }

        if (type.overrides != null) {
            type = type.getOverrideType();
        }

        if (type == null) {
            return;
        }

        if (!type.interactable) {
            return;
        }

        String text = type.name;

        if (type.level != 0) {
            text = text + getCombatLevelColorTag(localPlayer.combatLevel, type.level) + " (level-" + type.level + ")";
        }

        if (objSelected == 1) {
            addMenuOption("Use " + selectedObjName + " with @yel@" + text, 582, tileX, tileZ, npcID);
            return;
        }

        if (spellSelected == 1) {
            if ((activeSpellFlags & 2) == 2) {
                addMenuOption(spellCaption + " @yel@" + text, 413, tileX, tileZ, npcID);
            }
        } else {
            if (type.options != null) {
                for (int option = 4; option >= 0; option--) {
                    if ((type.options[option] != null) && !type.options[option].equalsIgnoreCase("attack")) {
                        addMenuOption(type.options[option] + " @yel@" + text, NPC_OP_ACTION[option], tileX, tileZ, npcID);
                    }
                }
            }

            if (type.options != null) {
                for (int option = 4; option >= 0; option--) {
                    if ((type.options[option] != null) && type.options[option].equalsIgnoreCase("attack")) {
                        int offset = 0;
                        if (type.level > localPlayer.combatLevel) {
                            offset = 2000;
                        }
                        addMenuOption(type.options[option] + " @yel@" + text, NPC_OP_ACTION[option] + offset, tileX, tileZ, npcID);
                    }
                }
            }

            addMenuOption("Examine @yel@" + text, 1025, tileX, tileZ, npcID);
        }
    }

    public void addPlayerOptions(int tileX, int playerID, PlayerEntity player, int tileZ) {
        if (player == localPlayer) {
            return;
        }

        if (menuSize >= 400) {
            return;
        }

        String caption;

        if (player.skillLevel == 0) {
            caption = player.name + getCombatLevelColorTag(localPlayer.combatLevel, player.combatLevel) + " (level-" + player.combatLevel + ")";
        } else {
            caption = player.name + " (skill-" + player.skillLevel + ")";
        }

        if (objSelected == 1) {
            addMenuOption("Use " + selectedObjName + " with @whi@" + caption, 491, tileX, tileZ, playerID);
        } else if (spellSelected == 1) {
            if ((activeSpellFlags & 8) == 8) {
                addMenuOption(spellCaption + " @whi@" + caption, 365, tileX, tileZ, playerID);
            }
        } else {
            for (int option = 4; option >= 0; option--) {
                if (playerOptions[option] == null) {
                    continue;
                }
                int offset = 0;

                if (playerOptions[option].equalsIgnoreCase("attack")) {
                    if (player.combatLevel > localPlayer.combatLevel) {
                        offset = 2000;
                    }

                    if ((localPlayer.team != 0) && (player.team != 0)) {
                        if (localPlayer.team == player.team) {
                            offset = 2000;
                        } else {
                            offset = 0;
                        }
                    }
                } else if (playerOptionPushDown[option]) {
                    offset = 2000;
                }

                int action = 0;

                if (option == 0) {
                    action = 561;
                } else if (option == 1) {
                    action = 779;
                } else if (option == 2) {
                    action = 27;
                } else if (option == 3) {
                    action = 577;
                } else if (option == 4) {
                    action = 729;
                }

                action += offset;

                addMenuOption(playerOptions[option] + " @whi@" + caption, action, tileX, tileZ, playerID);
            }
        }
        for (int i = 0; i < menuSize; i++) {
            if (menuAction[i] == 516) {
                menuOption[i] = "Walk here @whi@" + caption;
                return;
            }
        }
    }

    public void storeLoc(SceneLocTemporary loc) {
        int bitset = 0;
        int locID = -1;
        int kind = 0;
        int rotation = 0;
        if (loc.classID == 0) {
            bitset = scene.getWallBitset(loc.level, loc.localX, loc.localZ);
        }
        if (loc.classID == 1) {
            bitset = scene.getWallDecorationBitset(loc.level, loc.localX, loc.localZ);
        }
        if (loc.classID == 2) {
            bitset = scene.getLocBitset(loc.level, loc.localX, loc.localZ);
        }
        if (loc.classID == 3) {
            bitset = scene.getGroundDecorationBitset(loc.level, loc.localX, loc.localZ);
        }
        if (bitset != 0) {
            int info = scene.getInfo(loc.level, loc.localX, loc.localZ, bitset);
            locID = (bitset >> 14) & 0x7fff;
            kind = info & 0x1f;
            rotation = info >> 6;
        }
        loc.previousLocID = locID;
        loc.previousKind = kind;
        loc.previousRotation = rotation;
    }

    public void updateAudio() {
        for (int wave = 0; wave < waveCount; wave++) {
            if (waveDelay[wave] > 0) {
                waveDelay[wave]--;
                continue;
            }

            boolean failed = false;

            try {
                if ((waveIDs[wave] == lastWaveID) && (waveLoops[wave] == lastWaveLoops)) {
                    if (!wavereplay()) {
                        failed = true;
                    }
                } else {
                    Buffer buffer = SoundTrack.generate(waveLoops[wave], waveIDs[wave]);

                    if (buffer == null) {
                        failed = true;
                    } else {
                        // the sample rate is 22050Hz and sample size is 1 byte which means dividing the bytes by 22 is
                        // roughly converting the bytes to time in milliseconds
                        if ((System.currentTimeMillis() + (long) (buffer.position / 22)) > (lastWaveStartTime + (long) (lastWaveLength / 22))) {
                            lastWaveLength = buffer.position;
                            lastWaveStartTime = System.currentTimeMillis();

                            if (wavesave(buffer.data, buffer.position)) {
                                lastWaveID = waveIDs[wave];
                                lastWaveLoops = waveLoops[wave];
                            } else {
                                failed = true;
                            }
                        }
                    }
                }
            } catch (Exception e) {
                Log.warnOnce("Could not play sound " + waveIDs[wave], e);
            }

            if (!failed || (waveDelay[wave] == -5)) {
                waveCount--;

                for (int i = wave; i < waveCount; i++) {
                    waveIDs[i] = waveIDs[i + 1];
                    waveLoops[i] = waveLoops[i + 1];
                    waveDelay[i] = waveDelay[i + 1];
                }
                wave--;
            } else {
                waveDelay[wave] = -5;
            }
        }

        if (nextSongDelay > 0) {
            nextSongDelay -= 20;

            if (nextSongDelay < 0) {
                nextSongDelay = 0;
            }

            if ((nextSongDelay == 0) && midiEnabled && !lowmem) {
                song = nextSong;
                songFading = true;
                ondemand.request(2, song);
            }
        }
    }

    public void readNewPlayers() {
        while ((in.bitPosition + 10) < (packetSize * 8)) {
            int id = in.readN(11);

            if (id == 2047) {
                break;
            }

            if (players[id] == null) {
                players[id] = new PlayerEntity();
                if (playerAppearanceBuffer[id] != null) {
                    players[id].read(playerAppearanceBuffer[id]);
                }
            }

            playerIDs[playerCount++] = id;
            PlayerEntity player = players[id];
            player.cycle = loopCycle;

            if (in.readN(1) == 1) {
                entityUpdateIDs[entityUpdateCount++] = id;
            }

            int teleport = in.readN(1);
            int z = in.readN(5);
            int x = in.readN(5);

            if (z > 15) {
                z -= 32;
            }

            if (x > 15) {
                x -= 32;
            }

            player.move(localPlayer.pathTileX[0] + x, localPlayer.pathTileZ[0] + z, teleport == 1);
        }
        in.accessBytes();
    }

    public void handleMinimapInput() {
        if (minimapState != 0) {
            return;
        }

        if (super.mouseClickButton != 1) {
            return;
        }

        int x = super.mouseClickX - 25 - 550;
        int y = super.mouseClickY - 5 - 4;

        if ((x < 0) || (y < 0) || (x >= 146) || (y >= 151)) {
            return;
        }

        x -= 73;
        y -= 75;

        int yaw = (orbitCameraYaw + minimapAnticheatAngle) & 0x7ff;
        int sinYaw = Draw3D.sin[yaw];
        int cosYaw = Draw3D.cos[yaw];

        sinYaw = (sinYaw * (minimapZoom + 256)) >> 8;
        cosYaw = (cosYaw * (minimapZoom + 256)) >> 8;

        int relativeX = ((y * sinYaw) + (x * cosYaw)) >> 11;
        int relativeZ = ((y * cosYaw) - (x * sinYaw)) >> 11;

        int tileX = (localPlayer.x + relativeX) >> 7;
        int tileZ = (localPlayer.z - relativeZ) >> 7;

        boolean ok = tryMove(1, localPlayer.pathTileX[0], localPlayer.pathTileZ[0], tileX, tileZ, 0, 0, 0, 0, 0, true);

        if (ok) {
            out.write8(x);
            out.write8(y);
            out.write16(orbitCameraYaw);
            out.write8(57);
            out.write8(minimapAnticheatAngle);
            out.write8(minimapZoom);
            out.write8(89);
            out.write16(localPlayer.x);
            out.write16(localPlayer.z);
            out.write8(tryMoveNearest);
            out.write8(63);
        }
    }

    public String getIntString(int i) {
        if (i < 999999999) {
            return String.valueOf(i);
        }
        return "*";
    }

    public void drawError() {
        setFramerate(1);

        flameActive = false; // tell flame threads to end

        drawToFrame(this::drawErrorMessage);
    }

    void drawErrorMessage(Graphics2D g) {
        g.setColor(Color.black);
        g.fillRect(0, 0, 765, 503);

        List<String> lines = new ArrayList<>();

        if (errorStarted) {
            lines.add("Error: a copy of the game already appears to be running");
            lines.add("1: Close all windows of the client, and start it again");
            lines.add("2: Restart your computer");
        } else {
            lines.add("Sorry, an error has occurred while loading the game");
            lines.add("1: Close the client, and start it again");
            lines.add("2: Check that the server is running, and that the client is made for it");
            if (Signlink.cacheFolder != null) {
                lines.add("3: Rename this folder, so that everything is downloaded again: " + Signlink.cacheFolder);
            }
            if (Log.file() != null) {
                lines.add("What went wrong is in this file: " + Log.file());
            }
        }

        g.setFont(new java.awt.Font("Helvetica", java.awt.Font.BOLD, 16));
        g.setColor(Color.yellow);
        g.drawString(lines.removeFirst(), 30, 35);
        g.setColor(Color.white);
        g.drawString("To fix this try the following (in order):", 30, 85);
        g.setFont(new java.awt.Font("Helvetica", java.awt.Font.BOLD, 12));
        int y = 135;
        for (String line : lines) {
            g.drawString(line, 30, y);
            y += 30;
        }
    }

    public void updateNPCs() {
        for (int i = 0; i < npcCount; i++) {
            NPCEntity npc = npcs[npcIDs[i]];
            if (npc != null) {
                updateEntity(npc);
            }
        }
    }

    public void updateEntity(PathingEntity entity) {
        entity.beginMovement();

        if ((entity.x < 128) || (entity.z < 128) || (entity.x >= 13184) || (entity.z >= 13184)) {
            entity.primarySeqID = -1;
            entity.spotanimID = -1;
            entity.forceMoveStartCycle = 0;
            entity.forceMoveEndCycle = 0;
            entity.x = (entity.pathTileX[0] * 128) + (entity.size * 64);
            entity.z = (entity.pathTileZ[0] * 128) + (entity.size * 64);
            entity.resetPath();
        }
        if ((entity == localPlayer) && ((entity.x < 1536) || (entity.z < 1536) || (entity.x >= 11776) || (entity.z >= 11776))) {
            entity.primarySeqID = -1;
            entity.spotanimID = -1;
            entity.forceMoveStartCycle = 0;
            entity.forceMoveEndCycle = 0;
            entity.x = (entity.pathTileX[0] * 128) + (entity.size * 64);
            entity.z = (entity.pathTileZ[0] * 128) + (entity.size * 64);
            entity.resetPath();
        }
        if (entity.forceMoveStartCycle > loopCycle) {
            updateForceMovement(entity);
        } else if (entity.forceMoveEndCycle >= loopCycle) {
            startForceMovement(entity);
        } else {
            updateMovement(entity);
        }
        updateFacingDirection(entity);
        updateSequences(entity);
    }

    public void updateForceMovement(PathingEntity entity) {
        int delta = entity.forceMoveStartCycle - loopCycle;
        int dstX = (entity.forceMoveStartSceneTileX * 128) + (entity.size * 64);
        int dstZ = (entity.forceMoveStartSceneTileZ * 128) + (entity.size * 64);

        entity.x += (dstX - entity.x) / delta;
        entity.z += (dstZ - entity.z) / delta;

        entity.seqTrigger = 0;

        if (entity.forceMoveFaceDirection == 0) {
            entity.dstYaw = 1024;
        }
        if (entity.forceMoveFaceDirection == 1) {
            entity.dstYaw = 1536;
        }
        if (entity.forceMoveFaceDirection == 2) {
            entity.dstYaw = 0;
        }
        if (entity.forceMoveFaceDirection == 3) {
            entity.dstYaw = 512;
        }
    }

    public void startForceMovement(PathingEntity entity) {
        if ((entity.forceMoveEndCycle == loopCycle) || (entity.primarySeqID == -1) || (entity.primarySeqDelay != 0) || ((entity.primarySeqCycle + 1) > SeqType.instances[entity.primarySeqID].getFrameDuration(entity.primarySeqFrame))) {
            int duration = entity.forceMoveEndCycle - entity.forceMoveStartCycle;
            int delta = loopCycle - entity.forceMoveStartCycle;

            if (duration <= 0) {
                duration = delta = 1; // over as soon as it starts
            }

            int dx0 = (entity.forceMoveStartSceneTileX * 128) + (entity.size * 64);
            int dz0 = (entity.forceMoveStartSceneTileZ * 128) + (entity.size * 64);
            int dx1 = (entity.forceMoveEndSceneTileX * 128) + (entity.size * 64);
            int dz1 = (entity.forceMoveEndSceneTileZ * 128) + (entity.size * 64);
            entity.x = ((dx0 * (duration - delta)) + (dx1 * delta)) / duration;
            entity.z = ((dz0 * (duration - delta)) + (dz1 * delta)) / duration;
        }

        entity.seqTrigger = 0;

        if (entity.forceMoveFaceDirection == 0) {
            entity.dstYaw = 1024;
        }
        if (entity.forceMoveFaceDirection == 1) {
            entity.dstYaw = 1536;
        }
        if (entity.forceMoveFaceDirection == 2) {
            entity.dstYaw = 0;
        }
        if (entity.forceMoveFaceDirection == 3) {
            entity.dstYaw = 512;
        }
        entity.yaw = entity.dstYaw;
    }

    public void updateMovement(PathingEntity entity) {
        entity.secondarySeqID = entity.seqStandID;

        if (entity.pathLength == 0) {
            entity.seqTrigger = 0;
            return;
        }

        if ((entity.primarySeqID != -1) && (entity.primarySeqDelay == 0)) {
            SeqType seq = SeqType.instances[entity.primarySeqID];

            // if we're moving, and our move style is 0:
            //      Move faster[, and look a tile/entity if applicable.] (Side effects of seqTrigger)
            if ((entity.seqPathLength > 0) && (seq.moveStyle == 0)) {
                entity.seqTrigger++;
                return;
            }

            // if we're stationary, and our idle style is 0:
            //      Look at a tile/entity if applicable. (Side effect of seqTrigger)
            if ((entity.seqPathLength <= 0) && (seq.idleStyle == 0)) {
                entity.seqTrigger++;
                return;
            }
        }

        int x = entity.x;
        int z = entity.z;
        int dstX = (entity.pathTileX[entity.pathLength - 1] * 128) + (entity.size * 64);
        int dstZ = (entity.pathTileZ[entity.pathLength - 1] * 128) + (entity.size * 64);

        if (((dstX - x) > 256) || ((dstX - x) < -256) || ((dstZ - z) > 256) || ((dstZ - z) < -256)) {
            entity.x = dstX;
            entity.z = dstZ;
            return;
        }

        if (x < dstX) {
            if (z < dstZ) {
                entity.dstYaw = 1280;
            } else if (z > dstZ) {
                entity.dstYaw = 1792;
            } else {
                entity.dstYaw = 1536;
            }
        } else if (x > dstX) {
            if (z < dstZ) {
                entity.dstYaw = 768;
            } else if (z > dstZ) {
                entity.dstYaw = 256;
            } else {
                entity.dstYaw = 512;
            }
        } else if (z < dstZ) {
            entity.dstYaw = 1024;
        } else {
            entity.dstYaw = 0;
        }

        int remainingYaw = (entity.dstYaw - entity.yaw) & 0x7ff;

        if (remainingYaw > 1024) {
            remainingYaw -= 2048;
        }

        int seqID = entity.seqTurnAroundID;

        // Since the game uses a left-handed coordinate system, an increasing angle goes clockwise.
        // See PreviewSinCos2D

        // yaw >= -45 deg && yaw <= 45 deg
        if ((remainingYaw >= -256) && (remainingYaw <= 256)) {
            seqID = entity.seqWalkID;
        }
        // yaw >= 45 deg && yaw <= 135 deg
        else if ((remainingYaw >= 256) && (remainingYaw < 768)) {
            seqID = entity.seqTurnRightID;
        }
        // yaw >= -135 deg && yaw <= -45 deg
        else if ((remainingYaw >= -768) && (remainingYaw <= -256)) {
            seqID = entity.seqTurnLeftID;
        }

        if (seqID == -1) {
            seqID = entity.seqWalkID;
        }

        entity.secondarySeqID = seqID;

        int moveSpeed = 4;

        if ((entity.yaw != entity.dstYaw) && (entity.targetID == -1) && (entity.turnSpeed != 0)) {
            moveSpeed = 2;
        }

        if (entity.pathLength > 2) {
            moveSpeed = 6;
        }

        if (entity.pathLength > 3) {
            moveSpeed = 8;
        }

        if ((entity.seqTrigger > 0) && (entity.pathLength > 1)) {
            moveSpeed = 8;
            entity.seqTrigger--;
        }

        if (entity.pathRunning[entity.pathLength - 1]) {
            moveSpeed <<= 1;
        }

        if ((moveSpeed >= 8) && (entity.secondarySeqID == entity.seqWalkID) && (entity.seqRunID != -1)) {
            entity.secondarySeqID = entity.seqRunID;
        }

        if (x < dstX) {
            entity.x += moveSpeed;
            if (entity.x > dstX) {
                entity.x = dstX;
            }
        } else if (x > dstX) {
            entity.x -= moveSpeed;
            if (entity.x < dstX) {
                entity.x = dstX;
            }
        }
        if (z < dstZ) {
            entity.z += moveSpeed;
            if (entity.z > dstZ) {
                entity.z = dstZ;
            }
        } else if (z > dstZ) {
            entity.z -= moveSpeed;
            if (entity.z < dstZ) {
                entity.z = dstZ;
            }
        }
        if ((entity.x == dstX) && (entity.z == dstZ)) {
            entity.pathLength--;
            if (entity.seqPathLength > 0) {
                entity.seqPathLength--;
            }
        }
    }

    public void updateFacingDirection(PathingEntity e) {
        if (e.turnSpeed == 0) {
            return;
        }

        if ((e.targetID != -1) && (e.targetID < 32768)) {
            NPCEntity npc = npcs[e.targetID];

            if (npc != null) {
                int dstX = e.x - npc.x;
                int dstZ = e.z - npc.z;

                if ((dstX != 0) || (dstZ != 0)) {
                    e.dstYaw = (int) (Math.atan2(dstX, dstZ) * 325.94900000000001D) & 0x7ff;
                }
            }
        }
        if (e.targetID >= 32768) {
            int id = e.targetID - 32768;

            if (id == localPID) {
                id = LOCAL_PLAYER_INDEX;
            }

            PlayerEntity player = players[id];

            if (player != null) {
                int dstX = e.x - player.x;
                int dstZ = e.z - player.z;

                if ((dstX != 0) || (dstZ != 0)) {
                    e.dstYaw = (int) (Math.atan2(dstX, dstZ) * 325.94900000000001D) & 0x7ff;
                }
            }
        }

        if (((e.targetTileX != 0) || (e.targetTileZ != 0)) && ((e.pathLength == 0) || (e.seqTrigger > 0))) {
            int dstX = e.x - ((e.targetTileX - sceneBaseTileX - sceneBaseTileX) * 64);
            int dstZ = e.z - ((e.targetTileZ - sceneBaseTileZ - sceneBaseTileZ) * 64);

            if ((dstX != 0) || (dstZ != 0)) {
                e.dstYaw = (int) (Math.atan2(dstX, dstZ) * 325.94900000000001D) & 0x7ff;
            }

            e.targetTileX = 0;
            e.targetTileZ = 0;
        }

        int remainingYaw = (e.dstYaw - e.yaw) & 0x7ff;

        if (remainingYaw != 0) {
            if ((remainingYaw < e.turnSpeed) || (remainingYaw > (2048 - e.turnSpeed))) {
                e.yaw = e.dstYaw;
            } else if (remainingYaw > 1024) {
                e.yaw -= e.turnSpeed;
            } else {
                e.yaw += e.turnSpeed;
            }

            e.yaw &= 0x7ff;

            if ((e.secondarySeqID == e.seqStandID) && (e.yaw != e.dstYaw)) {
                if (e.seqTurnID != -1) {
                    e.secondarySeqID = e.seqTurnID;
                    return;
                }

                e.secondarySeqID = e.seqWalkID;
            }
        }
    }

    public void updateSequences(PathingEntity e) {
        e.needsForwardDrawPadding = false;

        if (e.secondarySeqID != -1) {
            SeqType seq = SeqType.instances[e.secondarySeqID];
            e.secondarySeqCycle++;

            if ((e.secondarySeqFrame < seq.frameCount) && (e.secondarySeqCycle > seq.getFrameDuration(e.secondarySeqFrame))) {
                e.secondarySeqCycle = 0;
                e.secondarySeqFrame++;
            }

            if (e.secondarySeqFrame >= seq.frameCount) {
                e.secondarySeqCycle = 0;
                e.secondarySeqFrame = 0;
            }
        }

        if ((e.spotanimID != -1) && (loopCycle >= e.spotanimLastCycle)) {
            if (e.spotanimFrame < 0) {
                e.spotanimFrame = 0;
            }

            SeqType seq = SpotAnimType.instances[e.spotanimID].seq;

            for (e.spotanimCycle++; (e.spotanimFrame < seq.frameCount) && (e.spotanimCycle > seq.getFrameDuration(e.spotanimFrame)); e.spotanimFrame++) {
                e.spotanimCycle -= seq.getFrameDuration(e.spotanimFrame);
            }

            if ((e.spotanimFrame >= seq.frameCount) && ((e.spotanimFrame < 0) || (e.spotanimFrame >= seq.frameCount))) {
                e.spotanimID = -1;
            }
        }

        if ((e.primarySeqID != -1) && (e.primarySeqDelay <= 1)) {
            SeqType seq = SeqType.instances[e.primarySeqID];

            // we're moving, and it's not due to a force move:
            //  pause primary sequence
            if ((seq.moveStyle == 1) && (e.seqPathLength > 0) && (e.forceMoveStartCycle <= loopCycle) && (e.forceMoveEndCycle < loopCycle)) {
                e.primarySeqDelay = 1;
                return;
            }
        }

        if ((e.primarySeqID != -1) && (e.primarySeqDelay == 0)) {
            SeqType seq = SeqType.instances[e.primarySeqID];

            for (e.primarySeqCycle++; (e.primarySeqFrame < seq.frameCount) && (e.primarySeqCycle > seq.getFrameDuration(e.primarySeqFrame)); e.primarySeqFrame++) {
                e.primarySeqCycle -= seq.getFrameDuration(e.primarySeqFrame);
            }

            if (e.primarySeqFrame >= seq.frameCount) {
                e.primarySeqFrame -= seq.loopFrameCount;
                e.primarySeqLoop++;

                if (e.primarySeqLoop >= seq.loopCount) {
                    e.primarySeqID = -1;
                }
                if ((e.primarySeqFrame < 0) || (e.primarySeqFrame >= seq.frameCount)) {
                    e.primarySeqID = -1;
                }
            }
            e.needsForwardDrawPadding = seq.forwardRenderPadding;
        }

        if (e.primarySeqDelay > 0) {
            e.primarySeqDelay--;
        }
    }

    public void drawGame() {
        if (redrawTitleBackground) {
            redrawTitleBackground = false;
            blit(areaBackleft1, 0, 4);
            blit(areaBackleft2, 0, 357);
            blit(areaBackright1, 722, 4);
            blit(areaBackright2, 743, 205);
            blit(areaBacktop1, 0, 0);
            blit(areaBackvmid1, 516, 4);
            blit(areaBackvmid2, 516, 205);
            blit(areaBackvmid3, 496, 357);
            blit(areaBackhmid2, 0, 338);
            redrawSidebar = true;
            redrawChatback = true;
            redrawSideicons = true;
            redrawPrivacySettings = true;
            if (sceneState != 2) {
                blitViewport();
                blit(areaMapback, 550, 4);
            }
        }

        if (sceneState == 2) {
            drawScene();
        }

        if (menuVisible && (menuArea == 1)) {
            redrawSidebar = true;
        }

        if (sidebarInterfaceID != -1) {
            if (updateInterfaceAnimation(delta, sidebarInterfaceID)) {
                redrawSidebar = true;
            }
        }

        if (actionArea == 2) {
            redrawSidebar = true;
        }

        if (objDragArea == 2) {
            redrawSidebar = true;
        }

        if (redrawSidebar) {
            drawSidebar();
            redrawSidebar = false;
        }

        if (chatInterfaceID == -1) {
            chatInterface.scrollPosition = chatScrollHeight - chatScrollOffset - 77;

            if ((super.mouseX > 448) && (super.mouseX < 560) && (super.mouseY > 332)) {
                handleScrollInput(463, 77, super.mouseX - 17, super.mouseY - 357, chatInterface, 0, false, chatScrollHeight);
            }

            int offset = chatScrollHeight - 77 - chatInterface.scrollPosition;

            if (offset < 0) {
                offset = 0;
            }

            if (offset > (chatScrollHeight - 77)) {
                offset = chatScrollHeight - 77;
            }
            if (chatScrollOffset != offset) {
                chatScrollOffset = offset;
                redrawChatback = true;
            }
        }

        if (chatInterfaceID != -1) {
            if (updateInterfaceAnimation(delta, chatInterfaceID)) {
                redrawChatback = true;
            }
        }

        if (actionArea == 3) {
            redrawChatback = true;
        }

        if (objDragArea == 3) {
            redrawChatback = true;
        }

        if (modalMessage != null) {
            redrawChatback = true;
        }

        if (menuVisible && (menuArea == 2)) {
            redrawChatback = true;
        }

        if (redrawChatback) {
            drawChatback();
            redrawChatback = false;
        }

        if (sceneState == 2) {
            drawMinimap();
            blit(areaMapback, 550, 4);
        }

        if (flashingTab != -1) {
            redrawSideicons = true;
        }

        drawSideicons();
        drawPrivacySettings();

        delta = 0;
    }

    private void drawSideicons() {
        if (!redrawSideicons) {
            return;
        }
        if ((flashingTab != -1) && (flashingTab == selectedTab)) {
            flashingTab = -1;
            out.writeOp(120);
            out.write8(selectedTab);
        }
        redrawSideicons = false;
        areaBackhmid1.bind();
        imageBackhmid1.blit(0, 0);
        if (sidebarInterfaceID == -1) {
            if (tabInterfaceID[selectedTab] != -1) {
                if (selectedTab == 0) {
                    imageRedstone1.blit(22, 10);
                }
                if (selectedTab == 1) {
                    imageRedstone2.blit(54, 8);
                }
                if (selectedTab == 2) {
                    imageRedstone2.blit(82, 8);
                }
                if (selectedTab == 3) {
                    imageRedstone3.blit(110, 8);
                }
                if (selectedTab == 4) {
                    imageRedstone2h.blit(153, 8);
                }
                if (selectedTab == 5) {
                    imageRedstone2h.blit(181, 8);
                }
                if (selectedTab == 6) {
                    imageRedstone1h.blit(209, 9);
                }
            }
            if ((tabInterfaceID[0] != -1) && ((flashingTab != 0) || ((loopCycle % 20) < 10))) {
                imageSideicons[0].blit(29, 13);
            }
            if ((tabInterfaceID[1] != -1) && ((flashingTab != 1) || ((loopCycle % 20) < 10))) {
                imageSideicons[1].blit(53, 11);
            }
            if ((tabInterfaceID[2] != -1) && ((flashingTab != 2) || ((loopCycle % 20) < 10))) {
                imageSideicons[2].blit(82, 11);
            }
            if ((tabInterfaceID[3] != -1) && ((flashingTab != 3) || ((loopCycle % 20) < 10))) {
                imageSideicons[3].blit(115, 12);
            }
            if ((tabInterfaceID[4] != -1) && ((flashingTab != 4) || ((loopCycle % 20) < 10))) {
                imageSideicons[4].blit(153, 13);
            }
            if ((tabInterfaceID[5] != -1) && ((flashingTab != 5) || ((loopCycle % 20) < 10))) {
                imageSideicons[5].blit(180, 11);
            }
            if ((tabInterfaceID[6] != -1) && ((flashingTab != 6) || ((loopCycle % 20) < 10))) {
                imageSideicons[6].blit(208, 13);
            }
        }
        blit(areaBackhmid1, 516, 160);
        areaBackbase2.bind();
        imageBackbase2.blit(0, 0);
        if (sidebarInterfaceID == -1) {
            if (tabInterfaceID[selectedTab] != -1) {
                if (selectedTab == 7) {
                    imageRedstone1v.blit(42, 0);
                }
                if (selectedTab == 8) {
                    imageRedstone2v.blit(74, 0);
                }
                if (selectedTab == 9) {
                    imageRedstone2v.blit(102, 0);
                }
                if (selectedTab == 10) {
                    imageRedstone3v.blit(130, 1);
                }
                if (selectedTab == 11) {
                    imageRedstone2hv.blit(173, 0);
                }
                if (selectedTab == 12) {
                    imageRedstone2hv.blit(201, 0);
                }
                if (selectedTab == 13) {
                    imageRedstone1hv.blit(229, 0);
                }
            }
            if ((tabInterfaceID[8] != -1) && ((flashingTab != 8) || ((loopCycle % 20) < 10))) {
                imageSideicons[7].blit(74, 2);
            }
            if ((tabInterfaceID[9] != -1) && ((flashingTab != 9) || ((loopCycle % 20) < 10))) {
                imageSideicons[8].blit(102, 3);
            }
            if ((tabInterfaceID[10] != -1) && ((flashingTab != 10) || ((loopCycle % 20) < 10))) {
                imageSideicons[9].blit(137, 4);
            }
            if ((tabInterfaceID[11] != -1) && ((flashingTab != 11) || ((loopCycle % 20) < 10))) {
                imageSideicons[10].blit(174, 2);
            }
            if ((tabInterfaceID[12] != -1) && ((flashingTab != 12) || ((loopCycle % 20) < 10))) {
                imageSideicons[11].blit(201, 2);
            }
            if ((tabInterfaceID[13] != -1) && ((flashingTab != 13) || ((loopCycle % 20) < 10))) {
                imageSideicons[12].blit(226, 2);
            }
        }
        blit(areaBackbase2, 496, 466);
        areaViewport.bind();
    }

    private void drawPrivacySettings() {
        if (!redrawPrivacySettings) {
            return;
        }
        redrawPrivacySettings = false;
        areaBackbase1.bind();
        imageBackbase1.blit(0, 0);
        fontPlain12.drawStringTaggableCenter("Public chat", 55, 28, 0xffffff, true);
        if (publicChatSetting == 0) {
            fontPlain12.drawStringTaggableCenter("On", 55, 41, 65280, true);
        }
        if (publicChatSetting == 1) {
            fontPlain12.drawStringTaggableCenter("Friends", 55, 41, 0xffff00, true);
        }
        if (publicChatSetting == 2) {
            fontPlain12.drawStringTaggableCenter("Off", 55, 41, 0xff0000, true);
        }
        if (publicChatSetting == 3) {
            fontPlain12.drawStringTaggableCenter("Hide", 55, 41, 65535, true);
        }
        fontPlain12.drawStringTaggableCenter("Private chat", 184, 28, 0xffffff, true);
        if (privateChatSetting == 0) {
            fontPlain12.drawStringTaggableCenter("On", 184, 41, 65280, true);
        }
        if (privateChatSetting == 1) {
            fontPlain12.drawStringTaggableCenter("Friends", 184, 41, 0xffff00, true);
        }
        if (privateChatSetting == 2) {
            fontPlain12.drawStringTaggableCenter("Off", 184, 41, 0xff0000, true);
        }
        fontPlain12.drawStringTaggableCenter("Trade/compete", 324, 28, 0xffffff, true);
        if (tradeChatSetting == 0) {
            fontPlain12.drawStringTaggableCenter("On", 324, 41, 65280, true);
        }
        if (tradeChatSetting == 1) {
            fontPlain12.drawStringTaggableCenter("Friends", 324, 41, 0xffff00, true);
        }
        if (tradeChatSetting == 2) {
            fontPlain12.drawStringTaggableCenter("Off", 324, 41, 0xff0000, true);
        }
        fontPlain12.drawStringTaggableCenter("Report abuse", 458, 33, 0xffffff, true);
        blit(areaBackbase1, 0, 453);
        areaViewport.bind();
    }

    public boolean handleSocialMenuOption(IfType iface) {
        int type = iface.contentType;
        if (((type >= 1) && (type <= 200)) || ((type >= 701) && (type <= 900))) {
            if (type >= 801) {
                type -= 701;
            } else if (type >= 701) {
                type -= 601;
            } else if (type >= 101) {
                type -= 101;
            } else {
                type--;
            }
            addMenuOption("Remove @whi@" + friendName[type], 792);
            addMenuOption("Message @whi@" + friendName[type], 639);
            return true;
        }
        if ((type >= 401) && (type <= 500)) {
            addMenuOption("Remove @whi@" + iface.text, 322);
            return true;
        } else {
            return false;
        }
    }

    public void pushSpotanims() {
        SpotAnimEntity anim = (SpotAnimEntity) spotanims.peekFront();

        for (; anim != null; anim = (SpotAnimEntity) spotanims.prev()) {
            if ((anim.level != currentLevel) || anim.seqComplete) {
                anim.unlink();
            } else if (loopCycle >= anim.startCycle) {
                if (!betweenTicks) {
                    anim.update(delta);
                }
                if (anim.seqComplete) {
                    anim.unlink();
                } else {
                    scene.addTemporary(anim, anim.level, anim.x, anim.z, anim.y, 0, -1, false, 60);
                }
            }
        }
    }

    public void drawParentInterface(IfType parent, int px, int py, int scrollY) {
        if ((parent.type != IfType.TYPE_PARENT) || (parent.childID == null)) {
            return;
        }

        if (parent.hide && (viewportHoveredInterfaceID != parent.id) && (sidebarHoveredInterfaceID != parent.id) && (chatHoveredInterfaceID != parent.id)) {
            return;
        }

        int left = Draw2D.left;
        int top = Draw2D.top;
        int right = Draw2D.right;
        int bottom = Draw2D.bottom;

        Draw2D.setBounds(px, py, px + parent.width, py + parent.height);

        for (int i = 0; i < parent.childID.length; i++) {
            int x = parent.childX[i] + px;
            int y = (parent.childY[i] + py) - scrollY;

            IfType child = IfType.instances[parent.childID[i]];

            x += child.x;
            y += child.y;

            if (child.contentType > 0) {
                updateInterfaceContent(child);
            }

            if (child.type == IfType.TYPE_PARENT) {
                if (child.scrollPosition > (child.scrollableHeight - child.height)) {
                    child.scrollPosition = child.scrollableHeight - child.height;
                }

                if (child.scrollPosition < 0) {
                    child.scrollPosition = 0;
                }

                drawParentInterface(child, x, y, child.scrollPosition);

                if (child.scrollableHeight > child.height) {
                    drawScrollbar(x + child.width, y, child.height, child.scrollableHeight, child.scrollPosition);
                }
            } else if (child.type == IfType.TYPE_INVENTORY) {
                drawInterfaceInventory(parent, x, y, child);
            } else if (child.type == IfType.TYPE_RECT) {
                drawInterfaceRect(x, y, child);
            } else if (child.type == IfType.TYPE_TEXT) {
                drawInterfaceText(x, y, child);
            } else if (child.type == IfType.TYPE_IMAGE) {
                drawInterfaceImage(x, y, child);
            } else if (child.type == IfType.TYPE_MODEL) {
                drawInterfaceModel(x, y, child);
            } else if (child.type == IfType.TYPE_INVENTORY_TEXT) {
                drawInterfaceInventoryText(x, y, child);
            }
        }
        Draw2D.setBounds(left, top, right, bottom);
    }

    private void drawInterfaceInventory(IfType parent, int x, int y, IfType iface) {
        int slot = 0;
        for (int row = 0; row < iface.height; row++) {
            for (int column = 0; column < iface.width; column++) {
                int slotX = x + (column * (32 + iface.inventoryMarginX));
                int slotY = y + (row * (32 + iface.inventoryMarginY));

                if (slot < 20) {
                    slotX += iface.inventorySlotOffsetX[slot];
                    slotY += iface.inventorySlotOffsetY[slot];
                }

                if (iface.inventorySlotObjID[slot] > 0) {
                    int dx = 0;
                    int dy = 0;
                    int objID = iface.inventorySlotObjID[slot] - 1;

                    if (((slotX > (Draw2D.left - 32)) && (slotX < Draw2D.right) && (slotY > (Draw2D.top - 32)) && (slotY < Draw2D.bottom)) || ((objDragArea != 0) && (objDragSlot == slot))) {
                        int outlineColor = 0;

                        if ((objSelected == 1) && (selectedObjSlot == slot) && (selectedObjInterfaceID == iface.id)) {
                            outlineColor = 0xffffff;
                        }

                        Image24 icon = ObjType.getIcon(objID, iface.inventorySlotObjCount[slot], outlineColor);

                        if (icon != null) {
                            if ((objDragArea != 0) && (objDragSlot == slot) && (objDragInterfaceID == iface.id)) {
                                dx = super.mouseX - objGrabX;
                                dy = super.mouseY - objGrabY;

                                if ((dx < 5) && (dx > -5)) {
                                    dx = 0;
                                }

                                if ((dy < 5) && (dy > -5)) {
                                    dy = 0;
                                }

                                if (objDragCycles < 5) {
                                    dx = 0;
                                    dy = 0;
                                }

                                icon.draw(slotX + dx, slotY + dy, 128);

                                // scroll component up if dragging obj near the top
                                if (((slotY + dy) < Draw2D.top) && (parent.scrollPosition > 0)) {
                                    int scroll = (delta * (Draw2D.top - slotY - dy)) / 3;

                                    if (scroll > (delta * 10)) {
                                        scroll = delta * 10;
                                    }

                                    if (scroll > parent.scrollPosition) {
                                        scroll = parent.scrollPosition;
                                    }
                                    parent.scrollPosition -= scroll;
                                    objGrabY += scroll;
                                }

                                // scroll component down if dragging obj near the bottom
                                if (((slotY + dy + 32) > Draw2D.bottom) && (parent.scrollPosition < (parent.scrollableHeight - parent.height))) {
                                    int scroll = (delta * ((slotY + dy + 32) - Draw2D.bottom)) / 3;

                                    if (scroll > (delta * 10)) {
                                        scroll = delta * 10;
                                    }

                                    if (scroll > (parent.scrollableHeight - parent.height - parent.scrollPosition)) {
                                        scroll = parent.scrollableHeight - parent.height - parent.scrollPosition;
                                    }
                                    parent.scrollPosition += scroll;
                                    objGrabY -= scroll;
                                }
                            } else if ((actionArea != 0) && (actionSlot == slot) && (actionInterfaceID == iface.id)) {
                                icon.draw(slotX, slotY, 128);
                            } else {
                                icon.draw(slotX, slotY);
                            }

                            if ((icon.cropW == 33) || (iface.inventorySlotObjCount[slot] != 1)) {
                                int count = iface.inventorySlotObjCount[slot];
                                fontPlain11.drawString(formatObjCount(count), slotX + 1 + dx, slotY + 10 + dy, 0);
                                fontPlain11.drawString(formatObjCount(count), slotX + dx, slotY + 9 + dy, 0xffff00);
                            }
                        }
                    }
                } else if ((iface.inventorySlotImage != null) && (slot < 20)) {
                    Image24 image = iface.inventorySlotImage[slot];

                    if (image != null) {
                        image.draw(slotX, slotY);
                    }
                }
                slot++;
            }
        }
    }

    private void drawInterfaceRect(int x, int y, IfType child) {
        boolean hovered = (chatHoveredInterfaceID == child.id) || (sidebarHoveredInterfaceID == child.id) || (viewportHoveredInterfaceID == child.id);
        int rgb;

        if (executeInterfaceScript(child)) {
            rgb = child.activeColor;
            if (hovered && (child.activeHoverColor != 0)) {
                rgb = child.activeHoverColor;
            }
        } else {
            rgb = child.color;
            if (hovered && (child.hoverColor != 0)) {
                rgb = child.hoverColor;
            }
        }

        if (child.fill && (child.gradientColor != -1)) {
            int alpha = 256 - (child.transparency & 0xff);
            Draw2D.fillGradientY(x, y, child.width, child.height, rgb, alpha, child.gradientColor, alpha);
        } else if (child.transparency == 0) {
            if (child.fill) {
                Draw2D.fillRect(x, y, child.width, child.height, rgb);
            } else {
                Draw2D.drawRect(x, y, child.width, child.height, rgb);
            }
        } else if (child.fill) {
            Draw2D.fillRect(x, y, child.width, child.height, rgb, 256 - (child.transparency & 0xff));
        } else {
            Draw2D.drawRect(x, y, child.width, child.height, rgb, 256 - (child.transparency & 0xff));
        }
    }

    private void drawInterfaceText(int x, int y, IfType iface) {
        BitmapFont font = iface.font;
        String text = iface.text;
        boolean hovered = (chatHoveredInterfaceID == iface.id) || (sidebarHoveredInterfaceID == iface.id) || (viewportHoveredInterfaceID == iface.id);

        int rgb;
        if (executeInterfaceScript(iface)) {
            rgb = iface.activeColor;

            if (hovered && (iface.activeHoverColor != 0)) {
                rgb = iface.activeHoverColor;
            }

            if (iface.activeText.length() > 0) {
                text = iface.activeText;
            }
        } else {
            rgb = iface.color;

            if (hovered && (iface.hoverColor != 0)) {
                rgb = iface.hoverColor;
            }
        }

        if ((iface.optionType == IfType.OPTION_TYPE_CONTINUE) && pressedContinueOption) {
            text = "Please wait...";
            rgb = iface.color;
        }

        if (Draw2D.width == 479) {
            if (rgb == 0xffff00) {
                rgb = 0xFF;
            }
            if (rgb == 0xC000) {
                rgb = 0xffffff;
            }
        }

        for (int lineY = y + font.height; text.length() > 0; lineY += font.height) {
            if (text.contains("%")) {
                do {
                    int j = text.indexOf("%1");
                    if (j == -1) {
                        break;
                    }
                    text = text.substring(0, j) + getIntString(executeClientscript1(iface, 0)) + text.substring(j + 2);
                } while (true);
                do {
                    int j = text.indexOf("%2");
                    if (j == -1) {
                        break;
                    }
                    text = text.substring(0, j) + getIntString(executeClientscript1(iface, 1)) + text.substring(j + 2);
                } while (true);
                do {
                    int j = text.indexOf("%3");
                    if (j == -1) {
                        break;
                    }
                    text = text.substring(0, j) + getIntString(executeClientscript1(iface, 2)) + text.substring(j + 2);
                } while (true);
                do {
                    int j = text.indexOf("%4");
                    if (j == -1) {
                        break;
                    }
                    text = text.substring(0, j) + getIntString(executeClientscript1(iface, 3)) + text.substring(j + 2);
                } while (true);
                do {
                    int j = text.indexOf("%5");
                    if (j == -1) {
                        break;
                    }
                    text = text.substring(0, j) + getIntString(executeClientscript1(iface, 4)) + text.substring(j + 2);
                } while (true);
            }

            int newline = text.indexOf("\\n");
            String split;
            if (newline != -1) {
                split = text.substring(0, newline);
                text = text.substring(newline + 2);
            } else {
                split = text;
                text = "";
            }

            if (iface.center) {
                font.drawStringTaggableCenter(split, x + (iface.width / 2), lineY, rgb, iface.shadow);
            } else {
                font.drawStringTaggable(split, x, lineY, rgb, iface.shadow);
            }
        }
    }

    private void drawInterfaceImage(int x, int y, IfType iface) {
        Image24 image;
        if (executeInterfaceScript(iface)) {
            image = iface.activeImage;
        } else {
            image = iface.image;
        }
        if (image != null) {
            image.draw(x, y);
        }
    }

    private void drawInterfaceModel(int x, int y, IfType iface) {
        int tmpX = Draw3D.centerX;
        int tmpY = Draw3D.centerY;

        Draw3D.centerX = x + (iface.width / 2);
        Draw3D.centerY = y + (iface.height / 2);

        int eyeY = (Draw3D.sin[iface.modelPitch] * iface.modelZoom) >> 16;
        int eyeZ = (Draw3D.cos[iface.modelPitch] * iface.modelZoom) >> 16;

        boolean active = executeInterfaceScript(iface);
        int seqID;

        if (active) {
            seqID = iface.activeSeqID;
        } else {
            seqID = iface.seqID;
        }

        Model model;

        if (seqID == -1) {
            model = iface.getModel(-1, -1, active);
        } else {
            SeqType type = SeqType.instances[seqID];
            model = iface.getModel(type.transformIDs[iface.seqFrame], type.auxiliaryTransformIDs[iface.seqFrame], active);
        }

        if (model != null) {
            model.drawSimple(0, iface.modelYaw, 0, iface.modelPitch, 0, eyeY, eyeZ);
        }

        Draw3D.centerX = tmpX;
        Draw3D.centerY = tmpY;
    }

    private static void drawInterfaceInventoryText(int x, int y, IfType iface) {
        BitmapFont font = iface.font;
        int slot = 0;
        for (int row = 0; row < iface.height; row++) {
            for (int column = 0; column < iface.width; column++) {
                if (iface.inventorySlotObjID[slot] > 0) {
                    ObjType type = ObjType.get(iface.inventorySlotObjID[slot] - 1);
                    String text = type.name;

                    if (type.stackable || (iface.inventorySlotObjCount[slot] != 1)) {
                        text = text + " x" + formatObjCountTagged(iface.inventorySlotObjCount[slot]);
                    }

                    int textX = x + (column * (115 + iface.inventoryMarginX));
                    int textY = y + (row * (12 + iface.inventoryMarginY));

                    if (iface.center) {
                        font.drawStringTaggableCenter(text, textX + (iface.width / 2), textY, iface.color, iface.shadow);
                    } else {
                        font.drawStringTaggable(text, textX, textY, iface.color, iface.shadow);
                    }
                }
                slot++;
            }
        }
    }

    public void updateFlameBuffer(Image8 image) {
        Arrays.fill(flameBuffer0, 0);

        for (int l = 0; l < 5000; l++) {
            flameBuffer0[(int) (Math.random() * 128.0 * 256.0)] = (int) (Math.random() * 256D);
        }

        for (int i = 0; i < 20; i++) {
            for (int y = 1; y < 255; y++) {
                for (int x = 1; x < 127; x++) {
                    int pos = x + (y << 7);
                    flameBuffer1[pos] = (flameBuffer0[pos - 1] + flameBuffer0[pos + 1] + flameBuffer0[pos - 128] + flameBuffer0[pos + 128]) / 4;
                }
            }

            int[] tmp = flameBuffer0;
            flameBuffer0 = flameBuffer1;
            flameBuffer1 = tmp;
        }

        if (image != null) {
            int offset = 0;
            for (int y = 0; y < image.height; y++) {
                for (int x = 0; x < image.width; x++) {
                    if (image.pixels[offset++] != 0) {
                        int dstX = x + 16 + image.cropX;
                        int dstY = y + 16 + image.cropY;
                        flameBuffer0[dstX + (dstY << 7)] = 0;
                    }
                }
            }
        }
    }

    public void updateOrbitCamera() {
        int orbitX = localPlayer.x + cameraAnticheatOffsetX;
        int orbitZ = localPlayer.z + cameraAnticheatOffsetZ;

        if (((orbitCameraX - orbitX) < -500) || ((orbitCameraX - orbitX) > 500) || ((orbitCameraZ - orbitZ) < -500) || ((orbitCameraZ - orbitZ) > 500)) {
            orbitCameraX = orbitX;
            orbitCameraZ = orbitZ;
        }

        if (orbitCameraX != orbitX) {
            orbitCameraX += (orbitX - orbitCameraX) / 16;
        }

        if (orbitCameraZ != orbitZ) {
            orbitCameraZ += (orbitZ - orbitCameraZ) / 16;
        }

        if (super.actionKey[1] == 1) {
            orbitCameraYawVelocity += (-24 - orbitCameraYawVelocity) / 2;
        } else if (super.actionKey[2] == 1) {
            orbitCameraYawVelocity += (24 - orbitCameraYawVelocity) / 2;
        } else {
            orbitCameraYawVelocity /= 2;
        }

        if (super.actionKey[3] == 1) {
            orbitCameraPitchVelocity += (12 - orbitCameraPitchVelocity) / 2;
        } else if (super.actionKey[4] == 1) {
            orbitCameraPitchVelocity += (-12 - orbitCameraPitchVelocity) / 2;
        } else {
            orbitCameraPitchVelocity /= 2;
        }

        orbitCameraYaw = (orbitCameraYaw + (orbitCameraYawVelocity / 2)) & 0x7ff;
        orbitCameraPitch += orbitCameraPitchVelocity / 2;

        if (orbitCameraPitch < 128) {
            orbitCameraPitch = 128;
        }
        if (orbitCameraPitch > 383) {
            orbitCameraPitch = 383;
        }

        int orbitTileX = orbitCameraX >> 7;
        int orbitTileZ = orbitCameraZ >> 7;
        int orbitY = getHeightmapY(currentLevel, orbitCameraX, orbitCameraZ);
        int maxY = 0;

        if ((orbitTileX > 3) && (orbitTileZ > 3) && (orbitTileX < 100) && (orbitTileZ < 100)) {
            for (int x = orbitTileX - 4; x <= (orbitTileX + 4); x++) {
                for (int z = orbitTileZ - 4; z <= (orbitTileZ + 4); z++) {
                    int level = currentLevel;
                    if ((level < 3) && ((levelTileFlags[1][x][z] & 2) == 2)) {
                        level++;
                    }
                    int y = orbitY - levelHeightmap[level][x][z];

                    if (y > maxY) {
                        maxY = y;
                    }
                }
            }
        }

        int clamp = maxY * 192;

        if (clamp > 98048) {
            clamp = 98048;
        }

        if (clamp < 32768) {
            clamp = 32768;
        }

        if (clamp > cameraPitchClamp) {
            cameraPitchClamp += (clamp - cameraPitchClamp) / 24;
            return;
        }
        if (clamp < cameraPitchClamp) {
            cameraPitchClamp += (clamp - cameraPitchClamp) / 80;
        }
    }

    public boolean isFriend(String name) {
        if (name == null) {
            return false;
        }
        for (int i = 0; i < friendCount; i++) {
            if (name.equalsIgnoreCase(friendName[i])) {
                return true;
            }
        }
        return name.equalsIgnoreCase(localPlayer.name);
    }

    public void setWaveVolume(int volume) {
        audio.setSoundVolume(volume);
    }

    private void drawMultizone() {
        if (multizone == 1) {
            drawHeadicon(imageHeadicons[1], 472, 296);
        }
    }

    private void drawViewportInterfaces() {
        if (viewportOverlayInterfaceID != -1) {
            updateInterfaceAnimation(delta, viewportOverlayInterfaceID);
            drawParentInterface(IfType.instances[viewportOverlayInterfaceID], 0, 0, 0);
        }

        if (viewportInterfaceID != -1) {
            updateInterfaceAnimation(delta, viewportInterfaceID);
            drawParentInterface(IfType.instances[viewportInterfaceID], 0, 0, 0);
        }
    }

    private void drawMouseCrosses() {
        if (crossMode == 1) {
            imageCrosses[crossCycle / 100].draw(crossX - 8 - 4, crossY - 8 - 4);
        }

        if (crossMode == 2) {
            imageCrosses[4 + (crossCycle / 100)].draw(crossX - 8 - 4, crossY - 8 - 4);
        }
    }

    private void drawDebug() {
        if (showOccluders) {
            for (int i = 0; i < Scene.levelOccluderCount[Scene.topLevel]; i++) {
                SceneOccluder occluder = Scene.levelOccluders[Scene.topLevel][i];

                boolean active = false;
                for (int j = 0; j < Scene.activeOccluderCount; j++) {
                    if (occluder == Scene.activeOccluders[j]) {
                        active = true;
                        break;
                    }
                }

                if (!active) {
                    continue;
                }

                int color = 0xFF0000;
                int x0 = -1, y0 = -1;
                int x1 = -1, y1 = -1;
                int x2 = -1, y2 = -1;
                int x3 = -1, y3 = -1;

                switch (occluder.type) {
                    case 1 -> {
                        color = 0x00FF00;
                        project(occluder.minX, occluder.minY, occluder.minZ);
                        x0 = projectX;
                        y0 = projectY;
                        project(occluder.minX, occluder.maxY, occluder.minZ);
                        x1 = projectX;
                        y1 = projectY;
                        project(occluder.minX, occluder.minY, occluder.maxZ);
                        x2 = projectX;
                        y2 = projectY;
                        project(occluder.minX, occluder.maxY, occluder.maxZ);
                        x3 = projectX;
                        y3 = projectY;
                    }
                    case 2 -> {
                        color = 0x00FF00;
                        project(occluder.minX, occluder.minY, occluder.minZ);
                        x0 = projectX;
                        y0 = projectY;
                        project(occluder.maxX, occluder.minY, occluder.minZ);
                        x1 = projectX;
                        y1 = projectY;
                        project(occluder.minX, occluder.maxY, occluder.minZ);
                        x2 = projectX;
                        y2 = projectY;
                        project(occluder.maxX, occluder.maxY, occluder.minZ);
                        x3 = projectX;
                        y3 = projectY;
                    }
                    case 4 -> {
                        // Ground on XZ plane
                        color = 0xFFFF00;
                        project(occluder.minX, occluder.minY, occluder.minZ);
                        x0 = projectX;
                        y0 = projectY;
                        project(occluder.maxX, occluder.minY, occluder.minZ);
                        x1 = projectX;
                        y1 = projectY;
                        project(occluder.minX, occluder.minY, occluder.maxZ);
                        x2 = projectX;
                        y2 = projectY;
                        project(occluder.maxX, occluder.minY, occluder.maxZ);
                        x3 = projectX;
                        y3 = projectY;
                    }
                }

                // one of our points failed to project
                if ((x0 == -1) || (x1 == -1) || (x2 == -1) || (x3 == -1)) {
                    continue;
                }

                Draw2D.drawLine(x0, y0, x1, y1, color);
                Draw2D.drawLine(x0, y0, x2, y2, color);
                Draw2D.drawLine(x0, y0, x3, y3, (color & 0xFEFEFE) >> 1);
                Draw2D.drawLine(x1, y1, x2, y2, (color & 0xFEFEFE) >> 1);
                Draw2D.drawLine(x1, y1, x3, y3, color);
                Draw2D.drawLine(x2, y2, x3, y3, color);
            }
        }

        int x = 507;
        int y = 20;

        if (showPerformance) {
            int color = 0xffff00;

            if (super.fps < 15) {
                color = 0xff0000;
            }

            fontPlain11.drawStringRight(String.format("%d fps", super.fps), x, y, color);
            y += 13;

            double ft = 0;
            for (double delta : super.frameTime) {
                ft += delta;
            }
            ft /= super.frameTime.length;

            fontPlain11.drawStringRight(String.format("%04.4f ms", ft), x, y, color);
            y += 13;

            Runtime runtime = Runtime.getRuntime();
            int mem = (int) ((runtime.totalMemory() - runtime.freeMemory()) / 1024L);
            fontPlain11.drawStringRight(mem + " kB", x, y, 0xffff00);
            y += 13;
        }

        if (showTraffic) {
            fontPlain11.drawStringRight(bytesIn + " bytes in", x, y, 0xffff00);
            y += 13;

            fontPlain11.drawStringRight(bytesOut + " bytes out", x, y, 0xffff00);
            y += 13;

            if ((loopCycle % 50) == 0) {
                bytesIn = 0;
                bytesOut = 0;
            }
        }

        if (showOccluders) {
            fontPlain11.drawStringRight(String.format("%d/%d occluders", Scene.activeOccluderCount, Scene.levelOccluderCount[Scene.topLevel]), x, y, 0xFFFF00);
        }
    }

    private void drawSystemUpdateTimer() {
        if (systemUpdateTimer != 0) {
            int seconds = systemUpdateTimer / 50;
            int minutes = seconds / 60;
            seconds %= 60;
            if (seconds < 10) {
                fontPlain12.drawString("System update in: " + minutes + ":0" + seconds, 4, 329, 0xffff00);
            } else {
                fontPlain12.drawString("System update in: " + minutes + ":" + seconds, 4, 329, 0xffff00);
            }
        }
    }

    public void addIgnore(long name37) {
        if (name37 == 0L) {
            return;
        }
        if (ignoreCount >= 100) {
            addMessage(0, "", "Your ignore list is full. Max of 100 hit");
            return;
        }
        String s = StringUtil.formatName(StringUtil.fromBase37(name37));
        for (int j = 0; j < ignoreCount; j++) {
            if (ignoreName37[j] == name37) {
                addMessage(0, "", s + " is already on your ignore list");
                return;
            }
        }
        for (int k = 0; k < friendCount; k++) {
            if (friendName37[k] == name37) {
                addMessage(0, "", "Please remove " + s + " from your friend list first");
                return;
            }
        }
        ignoreName37[ignoreCount++] = name37;
        redrawSidebar = true;
        out.writeOp(133);
        out.write64(name37);
    }

    public void updatePlayers() {
        for (int i = -1; i < playerCount; i++) {
            int playerID;
            if (i == -1) {
                playerID = LOCAL_PLAYER_INDEX;
            } else {
                playerID = playerIDs[i];
            }
            PlayerEntity player = players[playerID];
            if (player != null) {
                updateEntity(player);
            }
        }
    }

    public void updateTemporaryLocs() {
        if (sceneState == 2) {
            for (SceneLocTemporary loc = (SceneLocTemporary) temporaryLocs.peekFront(); loc != null; loc = (SceneLocTemporary) temporaryLocs.prev()) {
                if (loc.duration > 0) {
                    loc.duration--;
                }
                if (loc.duration == 0) {
                    if ((loc.previousLocID < 0) || SceneBuilder.isLocReady(loc.previousLocID, loc.previousKind)) {
                        addLoc(loc.localZ, loc.level, loc.previousRotation, loc.previousKind, loc.localX, loc.classID, loc.previousLocID);
                        loc.unlink();
                    }
                } else {
                    if (loc.delay > 0) {
                        loc.delay--;
                    }
                    if ((loc.delay == 0) && (loc.localX >= 1) && (loc.localZ >= 1) && (loc.localX <= 102) && (loc.localZ <= 102) && ((loc.id < 0) || SceneBuilder.isLocReady(loc.id, loc.kind))) {
                        addLoc(loc.localZ, loc.level, loc.rotation, loc.kind, loc.localX, loc.classID, loc.id);
                        loc.delay = -1;
                        if ((loc.id == loc.previousLocID) && (loc.previousLocID == -1)) {
                            loc.unlink();
                        } else if ((loc.id == loc.previousLocID) && (loc.rotation == loc.previousRotation) && (loc.kind == loc.previousKind)) {
                            loc.unlink();
                        }
                    }
                }
            }
        }
    }

    public void showContextMenu() {
        int i = fontBold12.stringWidthTaggable("Choose Option");
        for (int j = 0; j < menuSize; j++) {
            int k = fontBold12.stringWidthTaggable(menuOption[j]);
            if (k > i) {
                i = k;
            }
        }
        i += 8;
        int l = (15 * menuSize) + 21;
        if ((super.mouseClickX > 4) && (super.mouseClickY > 4) && (super.mouseClickX < 516) && (super.mouseClickY < 338)) {
            int i1 = super.mouseClickX - 4 - (i / 2);
            if ((i1 + i) > 512) {
                i1 = 512 - i;
            }
            if (i1 < 0) {
                i1 = 0;
            }
            int l1 = super.mouseClickY - 4;
            if ((l1 + l) > 334) {
                l1 = 334 - l;
            }
            if (l1 < 0) {
                l1 = 0;
            }
            menuVisible = true;
            menuArea = 0;
            menuX = i1;
            menuY = l1;
            menuWidth = i;
            menuHeight = (15 * menuSize) + 22;
        }
        if ((super.mouseClickX > 553) && (super.mouseClickY > 205) && (super.mouseClickX < 743) && (super.mouseClickY < 466)) {
            int j1 = super.mouseClickX - 553 - (i / 2);
            if (j1 < 0) {
                j1 = 0;
            } else if ((j1 + i) > 190) {
                j1 = 190 - i;
            }
            int i2 = super.mouseClickY - 205;
            if (i2 < 0) {
                i2 = 0;
            } else if ((i2 + l) > 261) {
                i2 = 261 - l;
            }
            menuVisible = true;
            menuArea = 1;
            menuX = j1;
            menuY = i2;
            menuWidth = i;
            menuHeight = (15 * menuSize) + 22;
        }
        if ((super.mouseClickX > 17) && (super.mouseClickY > 357) && (super.mouseClickX < 496) && (super.mouseClickY < 453)) {
            int k1 = super.mouseClickX - 17 - (i / 2);
            if (k1 < 0) {
                k1 = 0;
            } else if ((k1 + i) > 479) {
                k1 = 479 - i;
            }
            int j2 = super.mouseClickY - 357;
            if (j2 < 0) {
                j2 = 0;
            } else if ((j2 + l) > 96) {
                j2 = 96 - l;
            }
            menuVisible = true;
            menuArea = 2;
            menuX = k1;
            menuY = j2;
            menuWidth = i;
            menuHeight = (15 * menuSize) + 22;
        }
    }

    public void readLocalPlayer() {
        in.accessBits();

        if (in.readN(1) == 0) {
            return;
        }

        int type = in.readN(2);

        if (type == 0) {
            entityUpdateIDs[entityUpdateCount++] = LOCAL_PLAYER_INDEX;
        } else if (type == 1) {
            localPlayer.step(false, in.readN(3));

            if (in.readN(1) == 1) {
                entityUpdateIDs[entityUpdateCount++] = LOCAL_PLAYER_INDEX;
            }
        } else if (type == 2) {
            localPlayer.step(true, in.readN(3));
            localPlayer.step(true, in.readN(3));

            if (in.readN(1) == 1) {
                entityUpdateIDs[entityUpdateCount++] = LOCAL_PLAYER_INDEX;
            }
        } else if (type == 3) {
            currentLevel = in.readN(2);
            int teleport = in.readN(1);

            if (in.readN(1) == 1) {
                entityUpdateIDs[entityUpdateCount++] = LOCAL_PLAYER_INDEX;
            }

            int z = in.readN(7);
            int x = in.readN(7);
            localPlayer.move(x, z, teleport == 1);
        }
    }

    public void unloadTitle() {
        flameActive = false;
        while (flameThread) {
            flameActive = false;
            try {
                Thread.sleep(50L);
            } catch (InterruptedException ignored) {
            }
        }
        imageTitlebox = null;
        imageTitlebutton = null;
        imageRunes = null;
        flameGradient = null;
        flameGradient0 = null;
        flameGradient1 = null;
        flameGradient2 = null;
        flameBuffer0 = null;
        flameBuffer1 = null;
        flameBuffer3 = null;
        flameBuffer2 = null;
        imageFlamesLeft = null;
        imageFlamesRight = null;
    }

    /**
     * Updates the components sequences if there are any. This method requires that the initial <code>id</code> belong
     * to a component of type <code>1</code> (PARENT).
     *
     * @param delta the delta.
     * @param id    the parent interface id.
     * @return <code>true</code> if there was a sequence which updated.
     */
    public boolean updateInterfaceAnimation(int delta, int id) {
        boolean updated = false;
        IfType parent = IfType.instances[id];

        if (parent.childID == null) {
            return false;
        }

        for (int k = 0; k < parent.childID.length; k++) {
            if (parent.childID[k] == -1) {
                break;
            }

            IfType child = IfType.instances[parent.childID[k]];

            if (child.type == IfType.TYPE_UNUSED) {
                updated |= updateInterfaceAnimation(delta, child.id);
            }

            if ((child.type == IfType.TYPE_MODEL) && ((child.seqID != -1) || (child.activeSeqID != -1))) {
                boolean active = executeInterfaceScript(child);
                int seqID;

                if (active) {
                    seqID = child.activeSeqID;
                } else {
                    seqID = child.seqID;
                }

                if (seqID != -1) {
                    SeqType type = SeqType.instances[seqID];
                    for (child.seqCycle += delta; child.seqCycle > type.getFrameDuration(child.seqFrame); ) {
                        child.seqCycle -= type.getFrameDuration(child.seqFrame) + 1;
                        child.seqFrame++;
                        if (child.seqFrame >= type.frameCount) {
                            child.seqFrame -= type.loopFrameCount;
                            if ((child.seqFrame < 0) || (child.seqFrame >= type.frameCount)) {
                                child.seqFrame = 0;
                            }
                        }
                        updated = true;
                    }
                }
            }
        }
        return updated;
    }

    public int getTopLevel() {
        int top = 3;

        if (cameraPitch < 310) {
            // Zoomed out near the edge of the map, the camera can be outside it.
            int cameraLocalTileX = Math.clamp(cameraX >> 7, 0, 103);
            int cameraLocalTileZ = Math.clamp(cameraZ >> 7, 0, 103);
            int playerLocalTileX = localPlayer.x >> 7;
            int playerLocalTileZ = localPlayer.z >> 7;

            if ((levelTileFlags[currentLevel][cameraLocalTileX][cameraLocalTileZ] & 4) != 0) {
                top = currentLevel;
            }

            int tileDeltaX;

            if (playerLocalTileX > cameraLocalTileX) {
                tileDeltaX = playerLocalTileX - cameraLocalTileX;
            } else {
                tileDeltaX = cameraLocalTileX - playerLocalTileX;
            }

            int tileDeltaZ;

            if (playerLocalTileZ > cameraLocalTileZ) {
                tileDeltaZ = playerLocalTileZ - cameraLocalTileZ;
            } else {
                tileDeltaZ = cameraLocalTileZ - playerLocalTileZ;
            }

            if (tileDeltaX > tileDeltaZ) {
                int delta = (tileDeltaZ * 0x10000) / tileDeltaX;
                int accumulator = 32768;

                while (cameraLocalTileX != playerLocalTileX) {
                    if (cameraLocalTileX < playerLocalTileX) {
                        cameraLocalTileX++;
                    } else if (cameraLocalTileX > playerLocalTileX) {
                        cameraLocalTileX--;
                    }

                    if ((levelTileFlags[currentLevel][cameraLocalTileX][cameraLocalTileZ] & 4) != 0) {
                        top = currentLevel;
                    }

                    accumulator += delta;

                    if (accumulator >= 0x10000) {
                        accumulator -= 0x10000;

                        if (cameraLocalTileZ < playerLocalTileZ) {
                            cameraLocalTileZ++;
                        } else if (cameraLocalTileZ > playerLocalTileZ) {
                            cameraLocalTileZ--;
                        }

                        if ((levelTileFlags[currentLevel][cameraLocalTileX][cameraLocalTileZ] & 4) != 0) {
                            top = currentLevel;
                        }
                    }
                }
            } else if (tileDeltaZ > 0) { // 0: zoomed in, with the camera above the player's own tile
                int delta = (tileDeltaX * 0x10000) / tileDeltaZ;
                int accumulator = 32768;

                while (cameraLocalTileZ != playerLocalTileZ) {
                    if (cameraLocalTileZ < playerLocalTileZ) {
                        cameraLocalTileZ++;
                    } else if (cameraLocalTileZ > playerLocalTileZ) {
                        cameraLocalTileZ--;
                    }

                    if ((levelTileFlags[currentLevel][cameraLocalTileX][cameraLocalTileZ] & 4) != 0) {
                        top = currentLevel;
                    }

                    accumulator += delta;

                    if (accumulator >= 0x10000) {
                        accumulator -= 0x10000;

                        if (cameraLocalTileX < playerLocalTileX) {
                            cameraLocalTileX++;
                        } else if (cameraLocalTileX > playerLocalTileX) {
                            cameraLocalTileX--;
                        }

                        if ((levelTileFlags[currentLevel][cameraLocalTileX][cameraLocalTileZ] & 4) != 0) {
                            top = currentLevel;
                        }
                    }
                }
            }
        }

        if ((levelTileFlags[currentLevel][localPlayer.x >> 7][localPlayer.z >> 7] & 4) != 0) {
            top = currentLevel;
        }

        return top;
    }

    public int getTopLevelCutscene() {
        int y = getHeightmapY(currentLevel, cameraX, cameraZ);

        if (((y - cameraY) < 800) && ((levelTileFlags[currentLevel][Math.clamp(cameraX >> 7, 0, 103)][Math.clamp(cameraZ >> 7, 0, 103)] & 4) != 0)) {
            return currentLevel;
        } else {
            return 3;
        }
    }

    public void removeIgnore(long name37) {
        if (name37 == 0L) {
            return;
        }
        for (int j = 0; j < ignoreCount; j++) {
            if (ignoreName37[j] == name37) {
                ignoreCount--;
                redrawSidebar = true;
                for (int k = j; k < ignoreCount; k++) {
                    ignoreName37[k] = ignoreName37[k + 1];
                }
                out.writeOp(74);
                out.write64(name37);
                return;
            }
        }
    }

    public void setMusicVolume(int vol) {
        audio.setMusicVolume(vol);
    }

    public int executeClientscript1(IfType iface, int scriptId) {
        if ((iface.scripts == null) || (scriptId >= iface.scripts.length)) {
            return -2;
        }
        try {
            int[] script = iface.scripts[scriptId];
            int acc = 0;
            int pos = 0;
            int arith = 0;

            do {
                int code = script[pos++];
                int register = 0;
                byte nextArithmetic = 0;

                if (code == 0) {
                    return acc;
                } else if (code == 1) { // load_skill_level {skill}
                    register = skillLevel[script[pos++]];
                } else if (code == 2) { // load_skill_base_level {skill}
                    register = skillBaseLevel[script[pos++]];
                } else if (code == 3) { // load_skill_exp {skill}
                    register = skillExperience[script[pos++]];
                } else if (code == 4) {// load_inv_count {interface id} {obj id}
                    IfType inventory = IfType.instances[script[pos++]];
                    int objID = script[pos++];
                    if ((objID >= 0) && (objID < ObjType.count) && (!ObjType.get(objID).members || members)) {
                        for (int slot = 0; slot < inventory.inventorySlotObjID.length; slot++) {
                            if (inventory.inventorySlotObjID[slot] == (objID + 1)) {
                                register += inventory.inventorySlotObjCount[slot];
                            }
                        }
                    }
                } else if (code == 5) { // load_var {id}
                    register = varps[script[pos++]];
                } else if (code == 6) { // load_next_level_xp {skill}
                    register = levelExperience[skillBaseLevel[script[pos++]] - 1];
                } else if (code == 7) {
                    register = (varps[script[pos++]] * 100) / 46875;
                } else if (code == 8) { // load_combat_level
                    register = localPlayer.combatLevel;
                } else if (code == 9) { // load_total_level
                    for (int skill = 0; skill < Skill.COUNT; skill++) {
                        if (Skill.ENABLED[skill]) {
                            register += skillBaseLevel[skill];
                        }
                    }
                } else if (code == 10) {// load_inv_contains {interface id} {obj id}
                    IfType c = IfType.instances[script[pos++]];
                    int objID = script[pos++] + 1;
                    if ((objID >= 0) && (objID < ObjType.count) && (!ObjType.get(objID).members || members)) {
                        for (int slot = 0; slot < c.inventorySlotObjID.length; slot++) {
                            if (c.inventorySlotObjID[slot] != objID) {
                                continue;
                            }
                            register = 999999999;
                            break;
                        }
                    }
                } else if (code == 11) { // load_energy
                    register = energy;
                } else if (code == 12) { // load_weight
                    register = weightCarried;
                } else if (code == 13) {// load_bool {varp} {bit: 0..31}
                    int varp = varps[script[pos++]];
                    int bit = script[pos++];
                    register = ((varp & (1 << bit)) == 0) ? 0 : 1;
                } else if (code == 14) {// load_varbit {varbit}
                    VarbitType varbit = VarbitType.instances[script[pos++]];
                    int lsb = varbit.lsb;
                    register = (varps[varbit.varp] >> lsb) & BITMASK[varbit.msb - lsb];
                } else if (code == 15) { // sub
                    nextArithmetic = 1;
                } else if (code == 16) { // div
                    nextArithmetic = 2;
                } else if (code == 17) { // mul
                    nextArithmetic = 3;
                } else if (code == 18) { // load_world_x
                    register = (localPlayer.x >> 7) + sceneBaseTileX;
                } else if (code == 19) { // load_world_z
                    register = (localPlayer.z >> 7) + sceneBaseTileZ;
                } else if (code == 20) { // load {value}
                    register = script[pos++];
                }

                if (nextArithmetic == 0) {
                    if (arith == 0) {
                        acc += register;
                    }
                    if (arith == 1) {
                        acc -= register;
                    }
                    if ((arith == 2) && (register != 0)) {
                        acc /= register;
                    }
                    if (arith == 3) {
                        acc *= register;
                    }
                    arith = 0;
                } else {
                    arith = nextArithmetic;
                }
            } while (true);
        } catch (Exception e) {
            Log.warnOnce("Interface script " + scriptId + " failed", e);
            return -1;
        }
    }

    public void drawTooltip() {
        if ((menuSize < 2) && (objSelected == 0) && (spellSelected == 0)) {
            return;
        }
        String tooltip;

        if ((objSelected == 1) && (menuSize < 2)) {
            tooltip = "Use " + selectedObjName + " with...";
        } else if ((spellSelected == 1) && (menuSize < 2)) {
            tooltip = spellCaption + "...";
        } else {
            tooltip = menuOption[menuSize - 1];
        }

        if (menuSize > 2) {
            tooltip = tooltip + "@whi@ / " + (menuSize - 2) + " more options";
        }
        fontBold12.drawStringTooltip(tooltip, 4, 15, 0xffffff, true, loopCycle / 1000);
    }

    public void drawMinimap() {
        areaMapback.bind();

        if (minimapState == 2) {
            byte[] mapback = imageMapback.pixels;
            int[] pixels = Draw2D.pixels;
            for (int i = 0; i < mapback.length; i++) {
                if (mapback[i] == 0) {
                    pixels[i] = 0;
                }
            }
            imageCompass.drawRotatedMasked(0, 0, 33, 33, 25, 25, 256, orbitCameraYaw, compassMaskLineLengths, compassMaskLineOffsets);
            areaViewport.bind();
            return;
        }

        int angle = (orbitCameraYaw + minimapAnticheatAngle) & 0x7ff;
        int anchorX = 48 + (localPlayer.x / 32);
        int anchorY = 464 - (localPlayer.z / 32);

        imageMinimap.drawRotatedMasked(25, 5, 146, 151, anchorX, anchorY, 256 + minimapZoom, angle, minimapMaskLineLengths, minimapMaskLineOffsets);
        imageCompass.drawRotatedMasked(0, 0, 33, 33, 25, 25, 256, orbitCameraYaw, compassMaskLineLengths, compassMaskLineOffsets);

        drawMinimapFunctions();
        drawMinimapObjs();
        drawMinimapNPCs();
        drawMinimapPlayers();
        drawMinimapHint();
        drawMinimapFlag();

        // center dot
        Draw2D.fillRect(97, 78, 3, 3, 0xffffff);

        areaViewport.bind();
    }

    private void drawMinimapFunctions() {
        for (int i = 0; i < activeMapFunctionCount; i++) {
            int x = ((activeMapFunctionX[i] * 4) + 2) - (localPlayer.x / 32);
            int y = ((activeMapFunctionZ[i] * 4) + 2) - (localPlayer.z / 32);
            drawOnMinimap(activeMapFunctions[i], x, y);
        }
    }

    private void drawMinimapObjs() {
        for (int ltx = 0; ltx < 104; ltx++) {
            for (int ltz = 0; ltz < 104; ltz++) {
                DoublyLinkedList stack = levelObjStacks[currentLevel][ltx][ltz];

                if (stack != null) {
                    int x = ((ltx * 4) + 2) - (localPlayer.x / 32);
                    int y = ((ltz * 4) + 2) - (localPlayer.z / 32);
                    drawOnMinimap(imageMapdot0, x, y);
                }
            }
        }
    }

    private void drawMinimapNPCs() {
        for (int i = 0; i < npcCount; i++) {
            NPCEntity npc = npcs[npcIDs[i]];
            if ((npc == null) || !npc.isVisible()) {
                continue;
            }
            NPCType type = npc.type;
            if (type.overrides != null) {
                type = type.getOverrideType();
            }
            if ((type != null) && type.showOnMinimap && type.interactable) {
                int x = (npc.x / 32) - (localPlayer.x / 32);
                int y = (npc.z / 32) - (localPlayer.z / 32);
                drawOnMinimap(imageMapdot1, x, y);
            }
        }
    }

    private void drawMinimapPlayers() {
        for (int i = 0; i < playerCount; i++) {
            PlayerEntity player = players[playerIDs[i]];

            if ((player == null) || !player.isVisible()) {
                continue;
            }

            int x = (player.x / 32) - (localPlayer.x / 32);
            int y = (player.z / 32) - (localPlayer.z / 32);
            boolean friend = false;
            long name37 = StringUtil.toBase37(player.name);

            for (int j = 0; j < friendCount; j++) {
                if ((name37 != friendName37[j]) || (friendWorld[j] == 0)) {
                    continue;
                }
                friend = true;
                break;
            }

            boolean team = (player.team != 0) && (localPlayer.team == player.team);

            if (friend) {
                drawOnMinimap(imageMapdot3, x, y);
            } else if (team) {
                drawOnMinimap(imageMapdot4, x, y);
            } else {
                drawOnMinimap(imageMapdot2, x, y);
            }
        }
    }

    private void drawMinimapHint() {
        if ((hintType != 0) && ((loopCycle % 20) < 10)) {
            if ((hintType == 1) && (hintNPC >= 0) && (hintNPC < npcs.length)) {
                NPCEntity npc = npcs[hintNPC];

                if (npc != null) {
                    int x = (npc.x / 32) - (localPlayer.x / 32);
                    int y = (npc.z / 32) - (localPlayer.z / 32);
                    drawMinimapHint(imageMapmarker1, x, y);
                }
            }

            if (hintType == 2) {
                int x = (((hintTileX - sceneBaseTileX) * 4) + 2) - (localPlayer.x / 32);
                int y = (((hintTileZ - sceneBaseTileZ) * 4) + 2) - (localPlayer.z / 32);
                drawMinimapHint(imageMapmarker1, x, y);
            }

            if ((hintType == 10) && (hintPlayer >= 0) && (hintPlayer < players.length)) {
                PlayerEntity player = players[hintPlayer];
                if (player != null) {
                    int x = (player.x / 32) - (localPlayer.x / 32);
                    int z = (player.z / 32) - (localPlayer.z / 32);
                    drawMinimapHint(imageMapmarker1, x, z);
                }
            }
        }
    }

    private void drawMinimapFlag() {
        if (flagSceneTileX != 0) {
            int flagX = ((flagSceneTileX * 4) + 2) - (localPlayer.x / 32);
            int flagY = ((flagSceneTileZ * 4) + 2) - (localPlayer.z / 32);
            drawOnMinimap(imageMapmarker0, flagX, flagY);
        }
    }

    /**
     * @param entity the entity.
     * @param height the height off the ground.
     * @see #projectX
     * @see #projectY
     */
    public void projectFromGround(PathingEntity entity, int height) {
        if (isHd()) {
            projectExact(entity.drawX(tickFraction), height, entity.drawZ(tickFraction));
        } else {
            projectFromGround(entity.x, height, entity.z);
        }
    }

    /**
     * {@link #projectFromGround} for HD mode, where neither the point nor the camera has to be at a whole
     * position.
     */
    private void projectExact(double x, int height, double z) {
        projectX = -1;
        projectY = -1;

        if ((x < 128) || (z < 128) || (x > 13056) || (z > 13056)) {
            return;
        }

        double pitch = exactCameraPitch * (Math.PI / 1024);
        double yaw = exactCameraYaw * (Math.PI / 1024);
        double right = x - exactCameraX;
        double down = getExactHeight(currentLevel, x, z) - height - exactCameraY;
        double ahead = z - exactCameraZ;

        double tmp = (ahead * Math.sin(yaw)) + (right * Math.cos(yaw));
        ahead = (ahead * Math.cos(yaw)) - (right * Math.sin(yaw));
        right = tmp;

        tmp = (down * Math.cos(pitch)) - (ahead * Math.sin(pitch));
        ahead = (down * Math.sin(pitch)) + (ahead * Math.cos(pitch));
        down = tmp;

        if (ahead >= 50) {
            projectX = (int) Math.round(Draw3D.centerX + ((right * 512) / ahead));
            projectY = (int) Math.round(Draw3D.centerY + ((down * 512) / ahead));
        }
    }

    /**
     * Projects a point in the scene onto the screen and stores it in <code>projectX/Y</code> The reason the second
     * parameter is called <code>height</code> as opposed to <code>y</code> is due to the y coordinate originating from
     * ground level.
     *
     * @param x      the x coordinate in scene space.
     * @param height the height off the ground.
     * @param z      the z coordinate in scene space.
     * @see #projectX
     * @see #projectY
     */
    public void projectFromGround(int x, int height, int z) {
        if (isHd()) {
            projectExact(x, height, z);
            return;
        }
        if ((x < 128) || (z < 128) || (x > 13056) || (z > 13056)) {
            projectX = -1;
            projectY = -1;
            return;
        }
        project(x, getHeightmapY(currentLevel, x, z) - height, z);
    }

    private void project(int x, int y, int z) {
        x -= cameraX;
        y -= cameraY;
        z -= cameraZ;

        int sinPitch = Model.sin[cameraPitch];
        int cosPitch = Model.cos[cameraPitch];
        int sinYaw = Model.sin[cameraYaw];
        int cosYaw = Model.cos[cameraYaw];

        int tmp = ((z * sinYaw) + (x * cosYaw)) >> 16;
        z = ((z * cosYaw) - (x * sinYaw)) >> 16;
        x = tmp;

        tmp = ((y * cosPitch) - (z * sinPitch)) >> 16;
        z = ((y * sinPitch) + (z * cosPitch)) >> 16;
        y = tmp;

        if (z >= 50) {
            projectX = Draw3D.centerX + ((x << 9) / z);
            projectY = Draw3D.centerY + ((y << 9) / z);
        } else {
            projectX = -1;
            projectY = -1;
        }
    }

    public void handlePrivateChatInput() {
        if (splitPrivateChat == 0) {
            return;
        }

        int count = 0;

        if (systemUpdateTimer != 0) {
            count = 1;
        }

        for (int j = 0; j < 100; j++) {
            if (messageText[j] == null) {
                continue;
            }

            int type = messageType[j];
            String sender = messageSender[j];

            if ((sender != null) && sender.startsWith("@cr1@")) {
                sender = sender.substring(5);
            }

            if ((sender != null) && sender.startsWith("@cr2@")) {
                sender = sender.substring(5);
            }

            if (((type == 3) || (type == 7)) && ((type == 7) || (privateChatSetting == 0) || ((privateChatSetting == 1) && isFriend(sender)))) {
                int y = 329 - (count * 13);

                if ((super.mouseX > 4) && ((super.mouseY - 4) > (y - 10)) && ((super.mouseY - 4) <= (y + 3))) {
                    int w = fontPlain12.stringWidthTaggable("From:  " + sender + messageText[j]) + 25;

                    if (w > 450) {
                        w = 450;
                    }

                    if (super.mouseX < (4 + w)) {
                        if (rights >= 1) {
                            addMenuOption("Report abuse @whi@" + sender, 2606);
                        }
                        addMenuOption("Add ignore @whi@" + sender, 2042);
                        addMenuOption("Add friend @whi@" + sender, 2337);
                    }
                }
                if (++count >= 5) {
                    return;
                }
            }

            if (((type == 5) || (type == 6)) && (privateChatSetting < 2) && (++count >= 5)) {
                return;
            }
        }
    }

    public void appendLoc(int duration, int id, int rotation, int classID, int z, int kind, int level, int x, int delay) {
        SceneLocTemporary loc = null;
        for (SceneLocTemporary other = (SceneLocTemporary) temporaryLocs.peekFront(); other != null; other = (SceneLocTemporary) temporaryLocs.prev()) {
            if ((other.level != level) || (other.localX != x) || (other.localZ != z) || (other.classID != classID)) {
                continue;
            }
            loc = other;
            break;
        }
        if (loc == null) {
            loc = new SceneLocTemporary();
            loc.level = level;
            loc.classID = classID;
            loc.localX = x;
            loc.localZ = z;
            storeLoc(loc);
            temporaryLocs.pushBack(loc);
        }
        loc.id = id;
        loc.kind = kind;
        loc.rotation = rotation;
        loc.delay = delay;
        loc.duration = duration;
    }

    /**
     * Executes ClientScript 1 and returns a state value.
     *
     * @param iface the interface.
     * @return the state.
     */
    public boolean executeInterfaceScript(IfType iface) {
        if (iface.scriptComparator == null) {
            return false;
        }
        for (int i = 0; i < iface.scriptComparator.length; i++) {
            int value = executeClientscript1(iface, i);
            int operand = iface.scriptOperand[i];

            if (iface.scriptComparator[i] == 2) {
                if (value >= operand) {
                    return false;
                }
            } else if (iface.scriptComparator[i] == 3) {
                if (value <= operand) {
                    return false;
                }
            } else if (iface.scriptComparator[i] == 4) {
                if (value == operand) {
                    return false;
                }
            } else if (value != operand) {
                return false;
            }
        }
        return true;
    }

    private void closeJaggrabSocket() {
        if (jaggrabSocket != null) {
            try {
                jaggrabSocket.close();
            } catch (IOException ignored) {
                // Nothing to do: we are discarding it.
            }
            jaggrabSocket = null;
        }
    }

    /**
     * Prepares to download a file from the server's web address.
     */
    URLConnection openWeb(String s) throws IOException {
        URLConnection connection = getCodeBase().resolve("/" + s).toURL().openConnection();
        connection.setConnectTimeout(CONNECT_TIMEOUT_MS);
        connection.setReadTimeout(DOWNLOAD_TIMEOUT_MS);
        return connection;
    }

    public DataInputStream openURL(String s) throws IOException {
        if (!jaggrabEnabled) {
            return new DataInputStream(openWeb(s).getInputStream());
        }

        closeJaggrabSocket();
        jaggrabSocket = openSocket(43595 + portOffset);
        jaggrabSocket.setSoTimeout(DOWNLOAD_TIMEOUT_MS);
        InputStream in = jaggrabSocket.getInputStream();
        OutputStream out = jaggrabSocket.getOutputStream();
        out.write(("JAGGRAB /" + s + "\n\n").getBytes(StandardCharsets.US_ASCII));
        return new DataInputStream(in);
    }

    public void drawFlames() {
        int height = 256;

        if (flameGradientCycle0 > 0) {
            for (int i = 0; i < 256; i++) {
                if (flameGradientCycle0 > 768) {
                    flameGradient[i] = mix(flameGradient0[i], flameGradient1[i], 1024 - flameGradientCycle0);
                } else if (flameGradientCycle0 > 256) {
                    flameGradient[i] = flameGradient1[i];
                } else {
                    flameGradient[i] = mix(flameGradient1[i], flameGradient0[i], 256 - flameGradientCycle0);
                }
            }
        } else if (flameGradientCycle1 > 0) {
            for (int j = 0; j < 256; j++) {
                if (flameGradientCycle1 > 768) {
                    flameGradient[j] = mix(flameGradient0[j], flameGradient2[j], 1024 - flameGradientCycle1);
                } else if (flameGradientCycle1 > 256) {
                    flameGradient[j] = flameGradient2[j];
                } else {
                    flameGradient[j] = mix(flameGradient2[j], flameGradient0[j], 256 - flameGradientCycle1);
                }
            }
        } else {
            System.arraycopy(flameGradient0, 0, flameGradient, 0, 256);
        }

        System.arraycopy(imageFlamesLeft.pixels, 0, imageTitle0.pixels, 0, 33920);

        int srcOffset = 0;
        int dstOffset = 1152;

        for (int y = 1; y < (height - 1); y++) {
            int offset = (flameLineOffset[y] * (height - y)) / height;
            int step = 22 + offset;

            if (step < 0) {
                step = 0;
            }

            srcOffset += step;

            for (int x = step; x < 128; x++) {
                int value = flameBuffer3[srcOffset++];

                if (value != 0) {
                    int alpha = value;
                    int invAlpha = 256 - value;

                    value = flameGradient[value];

                    int background = imageTitle0.pixels[dstOffset];

                    imageTitle0.pixels[dstOffset++] = (((((value & 0xff00ff) * alpha) + ((background & 0xff00ff) * invAlpha)) & 0xff00ff00) + ((((value & 0xff00) * alpha) + ((background & 0xff00) * invAlpha)) & 0xff0000)) >> 8;
                } else {
                    dstOffset++;
                }
            }

            dstOffset += step;
        }

        blit(imageTitle0, 0, 0);
        System.arraycopy(imageFlamesRight.pixels, 0, imageTitle1.pixels, 0, 33920);

        srcOffset = 0;
        dstOffset = 1176;

        for (int y = 1; y < (height - 1); y++) {
            int offset = (flameLineOffset[y] * (height - y)) / height;
            int step = 103 - offset;

            dstOffset += offset;

            for (int i4 = 0; i4 < step; i4++) {
                int value = flameBuffer3[srcOffset++];

                if (value != 0) {
                    int alpha = value;
                    int invAlpha = 256 - value;
                    value = flameGradient[value];

                    int background = imageTitle1.pixels[dstOffset];

                    imageTitle1.pixels[dstOffset++] = (((((value & 0xff00ff) * alpha) + ((background & 0xff00ff) * invAlpha)) & 0xff00ff00) + ((((value & 0xff00) * alpha) + ((background & 0xff00) * invAlpha)) & 0xff0000)) >> 8;
                } else {
                    dstOffset++;
                }
            }
            srcOffset += 128 - step;
            dstOffset += 128 - step - offset;
        }

        blit(imageTitle1, 637, 0);
    }

    public void readPlayers() {
        int count = in.readN(8);

        if (count < playerCount) {
            for (int i = count; i < playerCount; i++) {
                entityRemovalIDs[entityRemovalCount++] = playerIDs[i];
            }
        }

        if (count > playerCount) {
            Signlink.reporterror(username + " Too many players");
            throw new RuntimeException("eek");
        }

        playerCount = 0;

        for (int i = 0; i < count; i++) {
            int id = playerIDs[i];
            PlayerEntity player = players[id];

            if (in.readN(1) == 0) {
                playerIDs[playerCount++] = id;
                player.cycle = loopCycle;
            } else {
                int type = in.readN(2);

                if (type == 0) {
                    playerIDs[playerCount++] = id;
                    player.cycle = loopCycle;

                    entityUpdateIDs[entityUpdateCount++] = id;
                } else if (type == 1) {
                    playerIDs[playerCount++] = id;
                    player.cycle = loopCycle;

                    player.step(false, in.readN(3));

                    if (in.readN(1) == 1) {
                        entityUpdateIDs[entityUpdateCount++] = id;
                    }
                } else if (type == 2) {
                    playerIDs[playerCount++] = id;
                    player.cycle = loopCycle;

                    player.step(true, in.readN(3));
                    player.step(true, in.readN(3));

                    if (in.readN(1) == 1) {
                        entityUpdateIDs[entityUpdateCount++] = id;
                    }
                } else if (type == 3) {
                    entityRemovalIDs[entityRemovalCount++] = id;
                }
            }
        }
    }

    public void drawTitleScreen(boolean loggingIn) throws IOException {
        loadTitle();
        imageTitle4.bind();
        imageTitlebox.blit(0, 0);

        int w = 360;
        int h = 200;

        if (titleScreenState == 0) {
            int y = (h / 2) + 80;
            fontPlain11.drawStringTaggableCenter(ondemand.message, w / 2, y, 0x75a9a9, true);

            y = (h / 2) - 20;
            fontBold12.drawStringTaggableCenter("Welcome to RuneScape", w / 2, y, 0xffff00, true);

            int x = (w / 2) - 80;
            y = (h / 2) + 20;
            imageTitlebutton.blit(x - 73, y - 20);
            fontBold12.drawStringTaggableCenter("New User", x, y + 5, 0xffffff, true);

            x = (w / 2) + 80;
            imageTitlebutton.blit(x - 73, y - 20);
            fontBold12.drawStringTaggableCenter("Existing User", x, y + 5, 0xffffff, true);
        }

        if (titleScreenState == 2) {
            int y = (h / 2) - 40;

            if (loginMessage0.length() > 0) {
                fontBold12.drawStringTaggableCenter(loginMessage0, w / 2, y - 15, 0xffff00, true);
                fontBold12.drawStringTaggableCenter(loginMessage1, w / 2, y, 0xffff00, true);
            } else {
                fontBold12.drawStringTaggableCenter(loginMessage1, w / 2, y - 7, 0xffff00, true);
            }
            y += 30;

            fontBold12.drawStringTaggable("Username: " + username + (titleLoginField == 0 & loopCycle % 40 < 20 ? "@yel@|" : ""), (w / 2) - 90, y, 0xffffff, true);
            y += 15;

            fontBold12.drawStringTaggable("Password: " + StringUtil.toAsterisks(password) + (titleLoginField == 1 & loopCycle % 40 < 20 ? "@yel@|" : ""), (w / 2) - 88, y, 0xffffff, true);

            int x = (w / 2) - 80;
            y = (h / 2) + 50;
            if (!loggingIn) {
                imageTitlebutton.blit(x - 73, y - 20);
                fontBold12.drawStringTaggableCenter("Login", x, y + 5, 0xffffff, true);
            }

            x = (w / 2) + 80;
            imageTitlebutton.blit(x - 73, y - 20);
            fontBold12.drawStringTaggableCenter("Cancel", x, y + 5, 0xffffff, true);
        }

        if (titleScreenState == 3) {
            fontBold12.drawStringTaggableCenter("Create a free account", w / 2, (h / 2) - 60, 0xffff00, true);

            int y = (h / 2) - 35;
            fontBold12.drawStringTaggableCenter("To create a new account you need to", w / 2, y, 0xffffff, true);
            y += 15;

            fontBold12.drawStringTaggableCenter("go back to the main RuneScape webpage", w / 2, y, 0xffffff, true);
            y += 15;

            fontBold12.drawStringTaggableCenter("and choose the red 'create account'", w / 2, y, 0xffffff, true);
            y += 15;

            fontBold12.drawStringTaggableCenter("button at the top right of that page.", w / 2, y, 0xffffff, true);

            int x = w / 2;
            y = (h / 2) + 50;
            imageTitlebutton.blit(x - 73, y - 20);
            fontBold12.drawStringTaggableCenter("Cancel", x, y + 5, 0xffffff, true);
        }

        blit(imageTitle4, 202, 171);

        if (redrawTitleBackground) {
            redrawTitleBackground = false;
            blit(imageTitle2, 128, 0);
            blit(imageTitle3, 202, 371);
            blit(imageTitle5, 0, 265);
            blit(imageTitle6, 562, 265);
            blit(imageTitle7, 128, 171);
            blit(imageTitle8, 562, 171);
        }
    }

    public void runFlames() {
        flameThread = true;

        while (flameActive) {
            flameCycle++;

            updateFlames();
            drawFlames();
            present();

            // the code here originally was some sort of lag detection code. It's not very useful anymore, and
            // made the flames look choppier.

            try {
                Thread.sleep(20); // 50fps seems fine
            } catch (InterruptedException ignored) {
            }
        }

        flameThread = false;
    }

    public void readZonePacket(int code) {
        switch (code) {
            case PacketIn.OBJ_ADD -> readObjAdd();
            case PacketIn.OBJ_REVEAL -> readObjReveal();
            case PacketIn.OBJ_COUNT -> readObjCount();
            case PacketIn.OBJ_DEL -> readObjDelete();
            case PacketIn.LOC_ADD -> readLocAdd();
            case PacketIn.LOC_CHANGE -> readLocChange();
            case PacketIn.LOC_DEL -> readLocDelete();
            case PacketIn.LOC_PLAYER -> readLocPlayer();
            case PacketIn.MAP_ANIM -> readMapAnim();
            case PacketIn.MAP_SOUND -> readMapSound();
            case PacketIn.MAP_PROJECTILE -> readMapProjectile();
        }
    }

    private void readObjAdd() {
        int objID = in.readU16LEA();
        int objCount = in.readU16();
        int pos = in.readU8();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104) && isKnown("item", objID, ObjType.count)) {
            ObjEntity stack = new ObjEntity();
            stack.id = objID;
            stack.count = objCount;
            if (levelObjStacks[currentLevel][x][z] == null) {
                levelObjStacks[currentLevel][x][z] = new DoublyLinkedList();
            }
            levelObjStacks[currentLevel][x][z].pushBack(stack);
            sortObjStacks(x, z);
        }
    }

    private void readObjReveal() {
        int objID = in.readU16A();
        int pos = in.readU8S();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int ownerPID = in.readU16A();
        int objCount = in.readU16();
        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104) && (ownerPID != localPID) && isKnown("item", objID, ObjType.count)) {
            ObjEntity obj = new ObjEntity();
            obj.id = objID;
            obj.count = objCount;
            if (levelObjStacks[currentLevel][x][z] == null) {
                levelObjStacks[currentLevel][x][z] = new DoublyLinkedList();
            }
            levelObjStacks[currentLevel][x][z].pushBack(obj);
            sortObjStacks(x, z);
        }
    }

    private void readObjCount() {
        int pos = in.readU8();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int objID = in.readU16();
        int oldCount = in.readU16();
        int newCount = in.readU16();

        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104)) {
            DoublyLinkedList stacks = levelObjStacks[currentLevel][x][z];
            if (stacks != null) {
                for (ObjEntity stack = (ObjEntity) stacks.peekFront(); stack != null; stack = (ObjEntity) stacks.prev()) {
                    if ((stack.id != (objID & 0x7fff)) || (stack.count != oldCount)) {
                        continue;
                    }
                    stack.count = newCount;
                    break;
                }
                sortObjStacks(x, z);
            }
        }
    }

    private void readObjDelete() {
        int pos = in.readU8A();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int objID = in.readU16();
        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104)) {
            DoublyLinkedList list = levelObjStacks[currentLevel][x][z];
            if (list != null) {
                for (ObjEntity obj = (ObjEntity) list.peekFront(); obj != null; obj = (ObjEntity) list.prev()) {
                    if (obj.id != (objID & 0x7fff)) {
                        continue;
                    }
                    obj.unlink();
                    break;
                }
                if (list.peekFront() == null) {
                    levelObjStacks[currentLevel][x][z] = null;
                }
                sortObjStacks(x, z);
            }
        }
    }

    private void readLocAdd() {
        int pos = in.readU8A();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int id = in.readU16LE();
        int info = in.readU8S();
        int kind = info >> 2;
        int rotation = info & 3;
        if (!isKnown("kind of object", kind, LOC_KIND_TO_CLASS_ID.length)) {
            return;
        }
        int classID = LOC_KIND_TO_CLASS_ID[kind];
        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104)) {
            appendLoc(-1, id, rotation, classID, z, kind, currentLevel, x, 0);
        }
    }

    private void readLocChange() {
        int pos = in.readU8S();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int info = in.readU8S();
        int kind = info >> 2;
        int rotation = info & 3;
        int seqID = in.readU16A();

        if ((x < 0) || (z < 0) || (x >= 103) || (z >= 103)) {
            return;
        }

        if (!isKnown("kind of object", kind, LOC_KIND_TO_CLASS_ID.length) || !isKnown("animation", seqID, SeqType.count)) {
            return;
        }

        int classID = LOC_KIND_TO_CLASS_ID[kind];

        int heightmapSW = levelHeightmap[currentLevel][x][z];
        int heightmapSE = levelHeightmap[currentLevel][x + 1][z];
        int heightmapNE = levelHeightmap[currentLevel][x + 1][z + 1];
        int heightmapNW = levelHeightmap[currentLevel][x][z + 1];

        if (classID == 0) {
            SceneWall wall = scene.getWall(currentLevel, x, z);

            if (wall != null) {
                int locID = (wall.bitset >> 14) & 0x7fff;

                if (kind == 2) {
                    wall.entityA = new LocEntity(locID, 4 + rotation, 2, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
                    wall.entityB = new LocEntity(locID, (rotation + 1) & 3, 2, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
                } else {
                    wall.entityA = new LocEntity(locID, rotation, kind, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
                }
            }
        }

        if (classID == 1) {
            SceneWallDecoration deco = scene.getWallDecoration(currentLevel, x, z);

            if (deco != null) {
                deco.entity = new LocEntity((deco.bitset >> 14) & 0x7fff, 0, 4, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
            }
        }

        if (classID == 2) {
            SceneLoc loc = scene.getLoc(currentLevel, x, z);

            if (kind == 11) {
                kind = 10;
            }

            if (loc != null) {
                loc.entity = new LocEntity((loc.bitset >> 14) & 0x7fff, rotation, kind, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
            }
        }

        if (classID == 3) {
            SceneGroundDecoration deco = scene.getGroundDecoration(z, x, currentLevel);

            if (deco != null) {
                deco.entity = new LocEntity((deco.bitset >> 14) & 0x7fff, rotation, 22, heightmapSE, heightmapNE, heightmapSW, heightmapNW, seqID, false);
            }
        }
    }

    private void readLocDelete() {
        int info = in.readU8C();
        int kind = info >> 2;
        int rotation = info & 3;
        int pos = in.readU8();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        if (!isKnown("kind of object", kind, LOC_KIND_TO_CLASS_ID.length)) {
            return;
        }
        int classID = LOC_KIND_TO_CLASS_ID[kind];
        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104)) {
            appendLoc(-1, -1, rotation, classID, z, kind, currentLevel, x, 0);
        }
    }

    private void readLocPlayer() {
        int pos = in.readU8S();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int pid = in.readU16();
        byte maxX = in.read8S();
        int delay = in.readU16LE();
        byte maxZ = in.read8C();
        int duration = in.readU16();
        int info = in.readU8S();
        int kind = info >> 2;
        int rotation = info & 3;
        byte minX = in.read8();
        int locID = in.readU16();
        byte minZ = in.read8C();

        if ((x < 0) || (z < 0) || (x >= 104) || (z >= 104)) {
            return;
        }

        if (!isKnown("kind of object", kind, LOC_KIND_TO_CLASS_ID.length) || !isPlayerIndex(pid)) {
            return;
        }

        int classID = LOC_KIND_TO_CLASS_ID[kind];
        PlayerEntity player;

        if (pid == localPID) {
            player = localPlayer;
        } else {
            player = players[pid];
        }

        if (player != null) {
            LocType type = LocType.get(locID);
            int heightmapSW = levelHeightmap[currentLevel][x][z];
            int heightmapSE = levelHeightmap[currentLevel][x + 1][z];
            int heightmapNE = levelHeightmap[currentLevel][x + 1][z + 1];
            int heightmapNW = levelHeightmap[currentLevel][x][z + 1];

            Model model = type.getModel(kind, rotation, heightmapSW, heightmapSE, heightmapNE, heightmapNW, -1);

            if (model != null) {
                appendLoc(duration + 1, -1, 0, classID, z, 0, currentLevel, x, delay + 1);

                player.locStartCycle = delay + loopCycle;
                player.locStopCycle = duration + loopCycle;
                player.locModel = model;
                int sizeX = type.sizeX;
                int sizeZ = type.sizeZ;

                if ((rotation == 1) || (rotation == 3)) {
                    sizeX = type.sizeZ;
                    sizeZ = type.sizeX;
                }

                player.locOffsetX = (x * 128) + (sizeX * 64);
                player.locOffsetZ = (z * 128) + (sizeZ * 64);
                player.locOffsetY = getHeightmapY(currentLevel, player.locOffsetX, player.locOffsetZ);

                if (minX > maxX) {
                    byte tmp = minX;
                    minX = maxX;
                    maxX = tmp;
                }

                if (minZ > maxZ) {
                    byte tmp = minZ;
                    minZ = maxZ;
                    maxZ = tmp;
                }

                player.minSceneTileX = x + minX;
                player.maxSceneTileX = x + maxX;
                player.minSceneTileZ = z + minZ;
                player.maxSceneTileZ = z + maxZ;
            }
        }
    }

    private void readMapAnim() {
        int pos = in.readU8();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int id = toSpotanimID(in.readU16());
        int y = in.readU8();
        int delay = in.readU16();

        if ((x >= 0) && (z >= 0) && (x < 104) && (z < 104) && (id != -1)) {
            x = (x * 128) + 64;
            z = (z * 128) + 64;
            SpotAnimEntity anim = new SpotAnimEntity(currentLevel, loopCycle, delay, id, getHeightmapY(currentLevel, x, z) - y, z, x);
            spotanims.pushBack(anim);
        }
    }

    private void readMapSound() {
        int pos = in.readU8();
        int x = baseX + ((pos >> 4) & 7);
        int z = baseZ + (pos & 7);
        int waveID = in.readU16();
        int info = in.readU8();
        int maxDist = (info >> 4) & 0xf;
        int loopCount = info & 0b111;
        if ((localPlayer.pathTileX[0] >= (x - maxDist)) && (localPlayer.pathTileX[0] <= (x + maxDist)) && (localPlayer.pathTileZ[0] >= (z - maxDist)) && (localPlayer.pathTileZ[0] <= (z + maxDist)) && waveEnabled && !lowmem && (waveCount < 50) && isKnown("sound", waveID, SoundTrack.delays.length)) {
            waveIDs[waveCount] = waveID;
            waveLoops[waveCount] = loopCount;
            waveDelay[waveCount] = SoundTrack.delays[waveID];
            waveCount++;
        }
    }

    private void readMapProjectile() {
        int pos = in.readU8();
        int srcX = baseX + ((pos >> 4) & 7);
        int srcZ = baseZ + (pos & 7);
        int dstX = srcX + in.read8();
        int dstZ = srcZ + in.read8();
        int targetID = in.read16();
        int spotanimID = in.readU16();
        int srcY = in.readU8() * 4;
        int dstY = in.readU8() * 4;
        int delay = in.readU16();
        int duration = in.readU16();
        int peakPitch = in.readU8();
        int arcSize = in.readU8();

        // An NPC plus 1, or a player as a negative number. Without a target it flies to its tile.
        if ((targetID > 0) && !isKnown("NPC to hit", targetID - 1, npcs.length)) {
            targetID = 0;
        } else if ((targetID < 0) && !isPlayerIndex(-targetID - 1)) {
            targetID = 0;
        }

        if ((srcX >= 0) && (srcZ >= 0) && (srcX < 104) && (srcZ < 104) && (dstX >= 0) && (dstZ >= 0) && (dstX < 104) && (dstZ < 104) && (spotanimID != 65535) && isKnown("graphic", spotanimID, SpotAnimType.count)) {
            srcX = (srcX * 128) + 64;
            srcZ = (srcZ * 128) + 64;
            dstX = (dstX * 128) + 64;
            dstZ = (dstZ * 128) + 64;
            ProjectileEntity projectile = new ProjectileEntity(peakPitch, dstY, delay + loopCycle, duration + loopCycle, arcSize, currentLevel, getHeightmapY(currentLevel, srcX, srcZ) - srcY, srcZ, srcX, targetID, spotanimID);
            projectile.updateVelocity(delay + loopCycle, dstZ, getHeightmapY(currentLevel, dstX, dstZ) - dstY, dstX);
            projectiles.pushBack(projectile);
        }
    }

    public void readNPCs() {
        in.accessBits();
        int count = in.readN(8);

        if (count < npcCount) {
            for (int l = count; l < npcCount; l++) {
                entityRemovalIDs[entityRemovalCount++] = npcIDs[l];
            }
        }

        if (count > npcCount) {
            Signlink.reporterror(username + " Too many npcs");
            throw new RuntimeException("eek");
        }

        npcCount = 0;
        for (int i = 0; i < count; i++) {
            int id = npcIDs[i];
            NPCEntity npc = npcs[id];

            if (in.readN(1) == 0) {
                npcIDs[npcCount++] = id;
                npc.cycle = loopCycle;
            } else {
                int type = in.readN(2);

                if (type == 0) {
                    npcIDs[npcCount++] = id;
                    npc.cycle = loopCycle;
                    entityUpdateIDs[entityUpdateCount++] = id;
                } else if (type == 1) {
                    npcIDs[npcCount++] = id;
                    npc.cycle = loopCycle;

                    npc.step(false, in.readN(3));

                    if (in.readN(1) == 1) {
                        entityUpdateIDs[entityUpdateCount++] = id;
                    }
                } else if (type == 2) {
                    npcIDs[npcCount++] = id;
                    npc.cycle = loopCycle;

                    npc.step(true, in.readN(3));
                    npc.step(true, in.readN(3));

                    if (in.readN(1) == 1) {
                        entityUpdateIDs[entityUpdateCount++] = id;
                    }
                } else if (type == 3) {
                    entityRemovalIDs[entityRemovalCount++] = id;
                }
            }
        }
    }

    public void updateTitle() {
        if (titleScreenState == 0) {
            int x = (super.screenWidth / 2) - 80;
            int y = (super.screenHeight / 2) + 20;
            y += 20;

            if ((super.mouseClickButton == 1) && (super.mouseClickX >= (x - 75)) && (super.mouseClickX <= (x + 75)) && (super.mouseClickY >= (y - 20)) && (super.mouseClickY <= (y + 20))) {
                titleScreenState = 3;
                titleLoginField = 0;
            }

            x = (super.screenWidth / 2) + 80;

            if ((super.mouseClickButton == 1) && (super.mouseClickX >= (x - 75)) && (super.mouseClickX <= (x + 75)) && (super.mouseClickY >= (y - 20)) && (super.mouseClickY <= (y + 20))) {
                loginMessage0 = "";
                loginMessage1 = "Enter your username & password.";
                titleScreenState = 2;
                titleLoginField = 0;
            }
        } else {
            if (titleScreenState == 2) {
                boolean loggingIn = loginAttempt != null; // then there is only the cancel button
                int fieldY = (super.screenHeight / 2) - 40;
                fieldY += 30;
                fieldY += 25;
                if ((super.mouseClickButton == 1) && (super.mouseClickY >= (fieldY - 15)) && (super.mouseClickY < fieldY)) {
                    titleLoginField = 0;
                }
                fieldY += 15;
                if ((super.mouseClickButton == 1) && (super.mouseClickY >= (fieldY - 15)) && (super.mouseClickY < fieldY)) {
                    titleLoginField = 1;
                }

                int buttonX = (super.screenWidth / 2) - 80;
                int buttonY = (super.screenHeight / 2) + 50;
                buttonY += 20;

                if (!loggingIn && (super.mouseClickButton == 1) && (super.mouseClickX >= (buttonX - 75)) && (super.mouseClickX <= (buttonX + 75)) && (super.mouseClickY >= (buttonY - 20)) && (super.mouseClickY <= (buttonY + 20))) {
                    login(username, password, false);
                    return;
                }

                buttonX = (super.screenWidth / 2) + 80;

                if ((super.mouseClickButton == 1) && (super.mouseClickX >= (buttonX - 75)) && (super.mouseClickX <= (buttonX + 75)) && (super.mouseClickY >= (buttonY - 20)) && (super.mouseClickY <= (buttonY + 20))) {
                    cancelLogin();
                    titleScreenState = 0;
                    username = "";
                    password = "";
                }

                if (loggingIn) {
                    return;
                }

                do {
                    int key = pollKey();

                    if (key == -1) {
                        break;
                    }

                    boolean valid = false;
                    for (int i = 0; i < VALID_CHAT_CHARACTERS.length(); i++) {
                        if (key != VALID_CHAT_CHARACTERS.charAt(i)) {
                            continue;
                        }
                        valid = true;
                        break;
                    }

                    if (titleLoginField == 0) {
                        if ((key == 8) && (username.length() > 0)) {
                            username = username.substring(0, username.length() - 1);
                        }
                        if ((key == 9) || (key == 10) || (key == 13)) {
                            titleLoginField = 1;
                        }
                        if (valid) {
                            username += (char) key;
                        }
                        if (username.length() > 12) {
                            username = username.substring(0, 12);
                        }
                    } else if (titleLoginField == 1) {
                        if ((key == 8) && (password.length() > 0)) {
                            password = password.substring(0, password.length() - 1);
                        }
                        if (isEnterKey(key)) {
                            login(username, password, false); // like the button
                            return;
                        }
                        if (key == 9) {
                            titleLoginField = 0;
                        }
                        if (valid) {
                            password += (char) key;
                        }
                        if (password.length() > 20) {
                            password = password.substring(0, 20);
                        }
                    }
                } while (true);
                return;
            }

            if (titleScreenState == 3) {
                int x = super.screenWidth / 2;
                int y = (super.screenHeight / 2) + 50;
                y += 20;
                if ((super.mouseClickButton == 1) && (super.mouseClickX >= (x - 75)) && (super.mouseClickX <= (x + 75)) && (super.mouseClickY >= (y - 20)) && (super.mouseClickY <= (y + 20))) {
                    titleScreenState = 0;
                }
            }
        }
    }

    public void drawOnMinimap(Image24 image, int dx, int dy) {
        int angle = (orbitCameraYaw + minimapAnticheatAngle) & 0x7ff;
        int distance = (dx * dx) + (dy * dy);

        if (distance > 6400) {
            return;
        }

        int sinAngle = Model.sin[angle];
        int cosAngle = Model.cos[angle];

        sinAngle = (sinAngle * 256) / (minimapZoom + 256);
        cosAngle = (cosAngle * 256) / (minimapZoom + 256);

        int x = ((dy * sinAngle) + (dx * cosAngle)) >> 16;
        int y = ((dy * cosAngle) - (dx * sinAngle)) >> 16;

        if (distance > 2500) {
            image.drawMasked(imageMapback, ((94 + x) - (image.cropW / 2)) + 4, 83 - y - (image.cropH / 2) - 4);
        } else {
            image.draw(((94 + x) - (image.cropW / 2)) + 4, 83 - y - (image.cropH / 2) - 4);
        }
    }

    public void addLoc(int z, int level, int angle, int kind, int x, int classID, int id) {
        if ((x < 1) || (z < 1) || (x > 102) || (z > 102)) {
            return;
        }

        if (lowmem && (level != currentLevel)) {
            return;
        }

        int bitset = 0;

        if (classID == 0) {
            bitset = scene.getWallBitset(level, x, z);
        }

        if (classID == 1) {
            bitset = scene.getWallDecorationBitset(level, x, z);
        }

        if (classID == 2) {
            bitset = scene.getLocBitset(level, x, z);
        }

        if (classID == 3) {
            bitset = scene.getGroundDecorationBitset(level, x, z);
        }

        if (bitset != 0) {
            int otherInfo = scene.getInfo(level, x, z, bitset);
            int otherID = (bitset >> 14) & 0x7fff;
            int otherKind = otherInfo & 0x1f;
            int otherRotation = otherInfo >> 6;

            if (classID == 0) {
                scene.removeWall(x, level, z);
                LocType type = LocType.get(otherID);
                if (type.solid) {
                    levelCollisionMap[level].remove(x, z, otherRotation, otherKind, type.blocksProjectiles);
                }
            }

            if (classID == 1) {
                scene.removeWallDecoration(level, x, z);
            }

            if (classID == 2) {
                scene.removeLoc(level, x, z);
                LocType type = LocType.get(otherID);

                if (((x + type.sizeX) > 103) || ((z + type.sizeX) > 103) || ((x + type.sizeZ) > 103) || ((z + type.sizeZ) > 103)) {
                    return;
                }

                if (type.solid) {
                    levelCollisionMap[level].remove(otherRotation, type.sizeX, x, z, type.sizeZ, type.blocksProjectiles);
                }
            }

            if (classID == 3) {
                scene.removeGroundDecoration(level, x, z);
                LocType type = LocType.get(otherID);

                if (type.solid && type.interactable) {
                    levelCollisionMap[level].removeSolid(x, z);
                }
            }
        }

        if (id >= 0) {
            int tileLevel = level;

            // check for bridged tile
            if ((tileLevel < 3) && ((levelTileFlags[1][x][z] & 2) == 2)) {
                tileLevel++;
            }

            SceneBuilder.addLoc(scene, angle, z, kind, tileLevel, levelCollisionMap[level], levelHeightmap, x, id, level);
        }
    }

    public void readSyncPlayers() {
        entityRemovalCount = 0;
        entityUpdateCount = 0;

        readLocalPlayer();
        readPlayers();
        readNewPlayers();
        readPlayerUpdates();

        for (int i = 0; i < entityRemovalCount; i++) {
            int id = entityRemovalIDs[i];
            if (players[id].cycle != loopCycle) {
                players[id] = null;
            }
        }

        if (in.position != packetSize) {
            Signlink.reporterror("Error packet size mismatch in getplayer pos:" + in.position + " psize:" + packetSize);
            throw new RuntimeException("eek");
        }

        for (int i = 0; i < playerCount; i++) {
            if (players[playerIDs[i]] == null) {
                Signlink.reporterror(username + " null entry in pl list - pos:" + i + " size:" + playerCount);
                throw new RuntimeException("eek");
            }
        }

        awaitingSync = false;
    }

    public void orbitCamera(int distance, int pitch, int targetX, int targetY, int yaw, int targetZ) {
        int invPitch = (2048 - pitch) & 0x7ff;
        int invYaw = (2048 - yaw) & 0x7ff;
        int x = 0;
        int z = 0;
        int y = distance;
        if (invPitch != 0) {
            int sin = Model.sin[invPitch];
            int cos = Model.cos[invPitch];
            int tmp = ((z * cos) - (y * sin)) >> 16;
            y = ((z * sin) + (y * cos)) >> 16;
            z = tmp;
        }
        if (invYaw != 0) {
            int sin = Model.sin[invYaw];
            int cos = Model.cos[invYaw];
            int tmp = ((y * sin) + (x * cos)) >> 16;
            y = ((y * cos) - (x * sin)) >> 16;
            x = tmp;
        }
        cameraX = targetX - x;
        cameraY = targetY - z;
        cameraZ = targetZ - y;
        cameraPitch = pitch;
        cameraYaw = yaw;
    }

    /**
     * Whether the client has something that the server named. The two need not have the same cache, and
     * using an id that is not there would fail later, while updating or drawing.
     *
     * @param what what the id is of, for the log.
     */
    static boolean isKnown(String what, int id, int count) {
        if ((id >= 0) && (id < count)) {
            return true;
        }
        Log.warnOnce("The server sent an unknown " + what + ": " + id);
        return false;
    }

    /**
     * An interface or a part of one that the server named, or <code>null</code> if the client does not have
     * it.
     */
    private static IfType getInterface(int id) {
        if (!isKnown("interface", id, IfType.instances.length)) {
            return null;
        }
        if (IfType.instances[id] == null) {
            Log.warnOnce("The server sent an unused interface: " + id);
        }
        return IfType.instances[id];
    }

    /**
     * An interface that shows items, or <code>null</code>.
     */
    private static IfType getInventory(int id) {
        IfType iface = getInterface(id);
        if ((iface != null) && (iface.inventorySlotObjID == null)) {
            Log.warnOnce("The server sent items for interface " + id + ", which cannot show any");
            return null;
        }
        return iface;
    }

    /**
     * What an inventory packet puts in a slot: the id of the item plus 1, or 0 for nothing.
     */
    private static int toSlotObjID(int id) {
        return ((id == 0) || isKnown("item", id - 1, ObjType.count)) ? id : 0;
    }

    /**
     * An animation that the server sent, or -1 for none and for one that the client does not have.
     */
    static int toSeqID(int id) {
        return ((id != 65535) && isKnown("animation", id, SeqType.count)) ? id : -1;
    }

    /**
     * A graphic for a player, an NPC or the ground, or -1 for none. It ends with its animation, so one
     * without an animation (they are meant for projectiles) could not be shown.
     */
    private static int toSpotanimID(int id) {
        if ((id == 65535) || !isKnown("graphic", id, SpotAnimType.count)) {
            return -1;
        }
        if (SpotAnimType.instances[id].seq == null) {
            Log.warnOnce("The server sent a graphic without an animation: " + id);
            return -1;
        }
        return id;
    }

    /**
     * Who a player or an NPC faces, or -1 for nobody: the index of an NPC, or that of a player plus 32768.
     */
    private int toTargetID(int id) {
        if (id == 65535) {
            return -1;
        } else if (id >= 32768) {
            return isPlayerIndex(id - 32768) ? id : -1;
        } else {
            return isKnown("NPC to face", id, npcs.length) ? id : -1;
        }
    }

    /**
     * Whether there can be a player with this index. The one of this player is not a place in the list.
     */
    private boolean isPlayerIndex(int index) {
        return (index == localPID) || isKnown("player", index, players.length);
    }

    public boolean read() {
        if (connection == null) {
            return false;
        }
        try {
            int available = connection.available();

            if (available == 0) {
                return false;
            }

            if (packetType == -1) {
                connection.read(in.data, 0, 1);
                packetType = in.data[0] & 0xff;
                if (randomIn != null) {
                    packetType = (packetType - randomIn.nextInt()) & 0xff;
                }
                packetSize = PacketIn.SIZE[packetType];
                bytesIn++;
                available--;
            }

            if (packetSize == -1) {
                if (available > 0) {
                    connection.read(in.data, 0, 1);
                    packetSize = in.data[0] & 0xff;
                    available--;
                } else {
                    return false;
                }
            }

            if (packetSize == -2) {
                if (available > 1) {
                    connection.read(in.data, 0, 2);
                    in.position = 0;
                    packetSize = in.readU16();
                    bytesIn += 2;
                    available -= 2;
                } else {
                    return false;
                }
            }

            if (available < packetSize) {
                return false;
            }

            if (packetSize > in.data.length) {
                // Variable-size packets can declare up to 65535 bytes; the 317 buffer holds 5000.
                in.data = new byte[packetSize];
            }

            in.position = 0;
            connection.read(in.data, 0, packetSize);

            idleNetCycles = 0;
            lastPacketType2 = lastPacketType1;
            lastPacketType1 = lastPacketType0;
            lastPacketType0 = packetType;
            bytesIn += packetSize;

            switch (packetType) {
                case PacketIn.SYNC_PLAYERS -> readSyncPlayers();
                case PacketIn.LAST_LOGIN_INFO -> readLastLoginInfo();
                case PacketIn.ZONE_CLEAR -> readZoneClear();
                case PacketIn.IF_SETPLAYERHEAD -> readIfSetPlayerHead();
                case PacketIn.CAM_RESET -> readCameraReset();
                case PacketIn.INV_CLEAR -> readInventoryClear();
                case PacketIn.IGNORE_LIST -> readIgnoreList();
                case PacketIn.CAM_SETPOS -> readCameraSetPos();
                case PacketIn.CAM_LOOKAT -> readCameraLookAt();
                case PacketIn.UPDATE_STAT -> readUpdateStat();
                case PacketIn.IF_TAB -> readIfTab();
                case PacketIn.MIDI_SONG -> readMidiSong();
                case PacketIn.MIDI_JINGLE -> readMidiJingle();
                case PacketIn.LOGOUT -> logout();
                case PacketIn.IF_SETPOSITION -> readIfSetPosition();
                case PacketIn.REBUILD_REGION, PacketIn.REBUILD_REGION_INSTANCE -> readRebuildRegion();
                case PacketIn.IF_VIEWPORT_OVERLAY -> readIfViewportOverlay();
                case PacketIn.MINIMAP_TOGGLE -> minimapState = in.readU8();
                case PacketIn.IF_SETNPCHEAD -> readIfSetNPCHead();
                case PacketIn.UPDATE_REBOOT_TIMER -> systemUpdateTimer = in.readU16LE() * 30;
                case PacketIn.ZONE_UPDATE -> readZoneUpdate();
                case PacketIn.CAM_SHAKE -> readCameraShake();
                case PacketIn.SYNTH_SOUND -> readSynthSound();
                case PacketIn.SET_PLAYER_OP -> readSetPlayerOp();
                case PacketIn.CLEAR_MAP_FLAG -> flagSceneTileX = 0;
                case PacketIn.MESSAGE_GAME -> readMessageGame();
                case PacketIn.RESET_ANIMS -> resetAnimations();
                case PacketIn.FRIEND_STATUS -> readFriendStatus();
                case PacketIn.UPDATE_RUNENERGY -> readUpdateRunEnergy();
                case PacketIn.HINT_ARROW -> readHintArrow();
                case PacketIn.IF_VIEWPORT_AND_SIDEBAR -> readIfViewportAndSidebar();
                case PacketIn.IF_SETSCROLLPOS -> readIfSetScrollPos();
                case PacketIn.RESET_CLIENT_VARCACHE -> restoreVarCache();
                case PacketIn.MESSAGE_PRIVATE -> readMessagePrivate();
                case PacketIn.ZONE_BASE -> {
                    baseZ = in.readU8C();
                    baseX = in.readU8C();
                }
                case PacketIn.TAB_HINT -> readTabHint();
                case PacketIn.IF_SETOBJECT -> readIfSetObject();
                case PacketIn.IF_SETHIDE -> readIfSetHide();
                case PacketIn.IF_STOPANIM -> readIfStopAnim();
                case PacketIn.IF_SETTEXT -> readIfSetText();
                case PacketIn.CHAT_FILTER_SETTINGS -> readChatFilterSettings();
                case PacketIn.UPDATE_RUNWEIGHT -> readUpdateRunWeight();
                case PacketIn.IF_SETMODEL -> readIfSetModel();
                case PacketIn.IF_SETCOLOR -> readIfSetColor();
                case PacketIn.UPDATE_INV_FULL -> readUpdateInvFull();
                case PacketIn.IF_SETANGLE -> readIfSetAngle();
                case PacketIn.FRIENDLIST_LOADED -> {
                    friendlistStatus = in.readU8();
                    redrawSidebar = true;
                }
                case PacketIn.LOCAL_PLAYER -> {
                    isMember = in.readU8A();
                    localPID = in.readU16LEA();
                }
                case PacketIn.SYNC_NPCS -> readSyncNPCs();
                case PacketIn.INPUT_AMOUNT -> openChatInput(1);
                case PacketIn.INPUT_NAME -> openChatInput(2);
                case PacketIn.IF_VIEWPORT -> readViewportInterface();
                case PacketIn.IF_CHAT_STICKY -> {
                    int interfaceID = in.read16LEA();
                    if ((interfaceID < 0) || (getInterface(interfaceID) != null)) {
                        stickyChatInterfaceID = Math.max(interfaceID, -1);
                        redrawChatback = true;
                    }
                }
                case PacketIn.VARP_LARGE -> readVarpLarge();
                case PacketIn.VARP_SMALL -> readVarpSmall();
                case PacketIn.MULTIZONE -> multizone = in.readU8();
                case PacketIn.IF_SETANIM -> readIfSetAnim();
                case PacketIn.IF_CLOSE -> openViewportInterface(-1);
                case PacketIn.UPDATE_INV_PARTIAL -> readUpdateInvPartial();
                case PacketIn.TAB_SELECTED -> readTabSelected();
                case PacketIn.IF_CHAT -> readIfChat();
                case PacketIn.OBJ_ADD, PacketIn.OBJ_REVEAL, PacketIn.OBJ_COUNT, PacketIn.OBJ_DEL, PacketIn.LOC_ADD, PacketIn.LOC_CHANGE, PacketIn.LOC_DEL, PacketIn.MAP_SOUND, PacketIn.LOC_PLAYER, PacketIn.MAP_ANIM, PacketIn.MAP_PROJECTILE -> readZonePacket(packetType);
                default -> {
                    Signlink.reporterror("T1 (Unhandled Packet Type) - " + packetType + "," + packetSize + " - " + lastPacketType1 + "," + lastPacketType2);
                    logout();
                }
            }

            packetType = -1;
        } catch (IOException e) {
            tryReconnect();
            return false;
        } catch (Exception e) {
            StringBuilder s2 = new StringBuilder("T2 (Packet Error) - " + packetType + "," + lastPacketType1 + "," + lastPacketType2 + " - " + packetSize + "," + (sceneBaseTileX + localPlayer.pathTileX[0]) + "," + (sceneBaseTileZ + localPlayer.pathTileZ[0]) + " - ");
            for (int j15 = 0; (j15 < packetSize) && (j15 < 50); j15++) {
                s2.append(in.data[j15]).append(",");
            }
            Signlink.reporterror(s2.toString(), e);
            logout();
        }

        return true;
    }

    private void readLastLoginInfo() {
        daysSinceRecoveriesChanged = in.readU8C();
        unreadMessages = in.readU16A();
        warnMembersInNonMembers = in.readU8();
        lastAddress = in.read32ME();
        daysSinceLastLogin = in.readU16();

        if ((lastAddress != 0) && (viewportInterfaceID == -1)) {
            Signlink.dnslookup(StringUtil.formatIPv4(lastAddress));
            closeInterfaces();

            int reportAbuseContentType = 650;

            if ((daysSinceRecoveriesChanged != 201) || (warnMembersInNonMembers == 1)) {
                reportAbuseContentType = 655;
            }

            reportAbuseInput = "";
            reportAbuseMuteOption = false;

            for (int i = 0; i < IfType.instances.length; i++) {
                if ((IfType.instances[i] == null) || (IfType.instances[i].contentType != reportAbuseContentType)) {
                    continue;
                }
                viewportInterfaceID = IfType.instances[i].parentID;
                break;
            }
        }
    }

    private void readZoneClear() {
        baseX = in.readU8C();
        baseZ = in.readU8S();
        for (int x = baseX; x < (baseX + 8); x++) {
            for (int z = baseZ; z < (baseZ + 8); z++) {
                if (levelObjStacks[currentLevel][x][z] != null) {
                    levelObjStacks[currentLevel][x][z] = null;
                    sortObjStacks(x, z);
                }
            }
        }
        for (SceneLocTemporary loc = (SceneLocTemporary) temporaryLocs.peekFront(); loc != null; loc = (SceneLocTemporary) temporaryLocs.prev()) {
            if ((loc.localX >= baseX) && (loc.localX < (baseX + 8)) && (loc.localZ >= baseZ) && (loc.localZ < (baseZ + 8)) && (loc.level == currentLevel)) {
                loc.duration = 0;
            }
        }
    }

    private void readIfSetPlayerHead() {
        int interfaceID = in.readU16LEA();
        IfType iface = getInterface(interfaceID);

        if (iface == null) {
            return;
        }

        iface.modelType = IfType.MODEL_TYPE_PLAYER;

        if (localPlayer.transmogrify == null) {
            iface.modelID = (localPlayer.colors[0] << 25) + (localPlayer.colors[4] << 20) + (localPlayer.appearances[0] << 15) + (localPlayer.appearances[8] << 10) + (localPlayer.appearances[11] << 5) + localPlayer.appearances[1];
        } else {
            iface.modelID = (int) (0x12345678L + localPlayer.transmogrify.uid);
        }
    }

    private void readCameraReset() {
        cutscene = false;
        for (int l = 0; l < 5; l++) {
            cameraModifierEnabled[l] = false;
        }
    }

    private void readInventoryClear() {
        int interfaceID = in.readU16LE();
        IfType iface = getInventory(interfaceID);

        if (iface == null) {
            return;
        }

        for (int slot = 0; slot < iface.inventorySlotObjID.length; slot++) {
            iface.inventorySlotObjID[slot] = 0;
        }
    }

    private void readIgnoreList() {
        ignoreCount = Math.min(packetSize / 8, ignoreName37.length);
        for (int j1 = 0; j1 < ignoreCount; j1++) {
            ignoreName37[j1] = in.read64();
        }
    }

    private void readCameraSetPos() {
        cutscene = true;
        cutsceneSrcLocalTileX = in.readU8();
        cutsceneSrcLocalTileZ = in.readU8();
        cutsceneSrcHeight = in.readU16();
        cutsceneMoveSpeed = in.readU8();
        cutsceneMoveAcceleration = in.readU8();

        if (cutsceneMoveAcceleration >= 100) {
            cameraX = (cutsceneSrcLocalTileX * 128) + 64;
            cameraZ = (cutsceneSrcLocalTileZ * 128) + 64;
            cameraY = getHeightmapY(currentLevel, cameraX, cameraZ) - cutsceneSrcHeight;
        }
    }

    private void readCameraLookAt() {
        cutscene = true;
        cutsceneDstLocalTileX = in.readU8();
        cutsceneDstLocalTileZ = in.readU8();
        cutsceneDstHeight = in.readU16();
        cutsceneRotateSpeed = in.readU8();
        cutsceneRotateAcceleration = in.readU8();

        if (cutsceneRotateAcceleration >= 100) {
            int sceneX = (cutsceneDstLocalTileX * 128) + 64;
            int sceneZ = (cutsceneDstLocalTileZ * 128) + 64;
            int sceneY = getHeightmapY(currentLevel, sceneX, sceneZ) - cutsceneDstHeight;
            int deltaX = sceneX - cameraX;
            int deltaY = sceneY - cameraY;
            int deltaZ = sceneZ - cameraZ;
            int distance = (int) Math.sqrt((deltaX * deltaX) + (deltaZ * deltaZ));
            cameraPitch = (int) (Math.atan2(deltaY, distance) * 325.94900000000001D) & 0x7ff;
            cameraYaw = (int) (Math.atan2(deltaX, deltaZ) * -325.94900000000001D) & 0x7ff;
            if (cameraPitch < 128) {
                cameraPitch = 128;
            }
            if (cameraPitch > 383) {
                cameraPitch = 383;
            }
        }
    }

    private void readUpdateStat() {
        redrawSidebar = true;
        int skill = in.readU8();
        int experience = in.read32RME();
        int level = in.readU8();

        if (!isKnown("skill", skill, skillLevel.length)) {
            return;
        }

        skillExperience[skill] = experience;
        skillLevel[skill] = level;
        skillBaseLevel[skill] = 1;
        for (int i = 0; i < 98; i++) {
            if (experience >= levelExperience[i]) {
                skillBaseLevel[skill] = i + 2;
            }
        }
    }

    private void readIfTab() {
        int interfaceID = in.readU16();
        int tab = in.readU8A();
        if (interfaceID == 65535) {
            interfaceID = -1;
        } else if (getInterface(interfaceID) == null) {
            return;
        }
        if (!isKnown("tab", tab, tabInterfaceID.length)) {
            return;
        }
        tabInterfaceID[tab] = interfaceID;
        redrawSidebar = true;
        redrawSideicons = true;
    }

    private void readMidiSong() {
        int next = in.readU16LE();
        if (next == 65535) {
            next = -1;
        }
        if ((next != nextSong) && midiEnabled && !lowmem && (nextSongDelay == 0)) {
            song = next;
            songFading = true;
            ondemand.request(2, song);
        }
        nextSong = next;
    }

    private void readMidiJingle() {
        int next = in.readU16LEA();
        int delay = in.readU16A();
        if (midiEnabled && !lowmem) {
            song = next;
            songFading = false;
            ondemand.request(2, song);
            nextSongDelay = delay;
        }
    }

    private void readIfSetPosition() {
        int x = in.read16();
        int y = in.read16LE();
        int interfaceID = in.readU16LE();
        IfType iface = getInterface(interfaceID);
        if (iface != null) {
            iface.x = x;
            iface.y = y;
        }
    }

    private void readRebuildRegion() {
        int zoneX = sceneCenterZoneX;
        int zoneZ = sceneCenterZoneZ;

        if (packetType == PacketIn.REBUILD_REGION) {
            zoneX = in.readU16A();
            zoneZ = in.readU16();
            sceneInstanced = false;
        }

        if (packetType == PacketIn.REBUILD_REGION_INSTANCE) {
            zoneZ = in.readU16A();
            in.accessBits();

            for (int level = 0; level < 4; level++) {
                for (int cx = 0; cx < 13; cx++) {
                    for (int cz = 0; cz < 13; cz++) {
                        if (in.readN(1) == 1) {
                            levelChunkBitset[level][cx][cz] = in.readN(26);
                        } else {
                            levelChunkBitset[level][cx][cz] = -1;
                        }
                    }
                }
            }

            in.accessBytes();
            zoneX = in.readU16();
            sceneInstanced = true;
        }

        if ((sceneCenterZoneX == zoneX) && (sceneCenterZoneZ == zoneZ) && (sceneState == 2)) {
            packetType = -1;
            return;
        }

        sceneCenterZoneX = zoneX;
        sceneCenterZoneZ = zoneZ;
        sceneBaseTileX = (sceneCenterZoneX - 6) * 8;
        sceneBaseTileZ = (sceneCenterZoneZ - 6) * 8;
        withinTutorialIsland = (((sceneCenterZoneX / 8) == 48) || ((sceneCenterZoneX / 8) == 49)) && ((sceneCenterZoneZ / 8) == 48);

        if (((sceneCenterZoneX / 8) == 48) && ((sceneCenterZoneZ / 8) == 148)) {
            withinTutorialIsland = true;
        }

        sceneState = 1;
        sceneLoadStartTime = System.currentTimeMillis();

        areaViewport.bind();
        fontPlain12.drawStringCenter("Loading - please wait.", 257, 151, 0);
        fontPlain12.drawStringCenter("Loading - please wait.", 256, 150, 0xffffff);
        blitViewport();
        present(); // fetching and building the region blocks

        if (packetType == PacketIn.REBUILD_REGION) {
            fetchMaps();
        }

        if (packetType == PacketIn.REBUILD_REGION_INSTANCE) {
            fetchMapsInstanced();
        }

        shiftScene();

        cutscene = false;
    }

    private void fetchMaps() {
        int mapCount = 0;

        for (int x = (sceneCenterZoneX - 6) / 8; x <= ((sceneCenterZoneX + 6) / 8); x++) {
            for (int z = (sceneCenterZoneZ - 6) / 8; z <= ((sceneCenterZoneZ + 6) / 8); z++) {
                mapCount++;
            }
        }

        sceneMapLandData = new byte[mapCount][];
        sceneMapLocData = new byte[mapCount][];
        sceneMapIndex = new int[mapCount];
        sceneMapLandFile = new int[mapCount];
        sceneMapLocFile = new int[mapCount];

        mapCount = 0;

        for (int mx = (sceneCenterZoneX - 6) / 8; mx <= ((sceneCenterZoneX + 6) / 8); mx++) {
            for (int mz = (sceneCenterZoneZ - 6) / 8; mz <= ((sceneCenterZoneZ + 6) / 8); mz++) {
                sceneMapIndex[mapCount] = (mx << 8) + mz;

                if (withinTutorialIsland && ((mz == 49) || (mz == 149) || (mz == 147) || (mx == 50) || ((mx == 49) && (mz == 47)))) {
                    sceneMapLandFile[mapCount] = -1;
                    sceneMapLocFile[mapCount] = -1;
                } else {
                    int landFile = sceneMapLandFile[mapCount] = ondemand.getMapFile(0, mx, mz);

                    if (landFile != -1) {
                        ondemand.request(3, landFile);
                    }

                    int locFile = sceneMapLocFile[mapCount] = ondemand.getMapFile(1, mx, mz);

                    if (locFile != -1) {
                        ondemand.request(3, locFile);
                    }
                }
                mapCount++;
            }
        }
    }

    private void fetchMapsInstanced() {
        int mapCount = 0;
        int[] mapIDs = new int[676];

        for (int level = 0; level < 4; level++) {
            for (int x = 0; x < 13; x++) {
                for (int z = 0; z < 13; z++) {
                    int bitset = levelChunkBitset[level][x][z];

                    if (bitset != -1) {
                        int mapX = (bitset >> 14) & 0x3ff;
                        int mapZ = (bitset >> 3) & 0x7ff;
                        int mapID = ((mapX / 8) << 8) + (mapZ / 8);

                        for (int i = 0; i < mapCount; i++) {
                            if (mapIDs[i] != mapID) {
                                continue;
                            }
                            mapID = -1;
                            break;
                        }

                        if (mapID != -1) {
                            mapIDs[mapCount++] = mapID;
                        }
                    }
                }
            }
        }

        sceneMapLandData = new byte[mapCount][];
        sceneMapLocData = new byte[mapCount][];
        sceneMapIndex = new int[mapCount];
        sceneMapLandFile = new int[mapCount];
        sceneMapLocFile = new int[mapCount];

        for (int i = 0; i < mapCount; i++) {
            int mapIndex = sceneMapIndex[i] = mapIDs[i];
            int mapX = (mapIndex >> 8) & 0xff;
            int mapZ = mapIndex & 0xff;

            int mapLandFile = sceneMapLandFile[i] = ondemand.getMapFile(0, mapX, mapZ);

            if (mapLandFile != -1) {
                ondemand.request(3, mapLandFile);
            }

            int mapLocFile = sceneMapLocFile[i] = ondemand.getMapFile(1, mapX, mapZ);

            if (mapLocFile != -1) {
                ondemand.request(3, mapLocFile);
            }
        }
    }

    private void shiftScene() {
        int dtx = sceneBaseTileX - scenePrevBaseTileX;
        int dtz = sceneBaseTileZ - scenePrevBaseTileZ;
        scenePrevBaseTileX = sceneBaseTileX;
        scenePrevBaseTileZ = sceneBaseTileZ;

        for (int i = 0; i < 16384; i++) {
            NPCEntity npc = npcs[i];

            if (npc != null) {
                for (int j = 0; j < 10; j++) {
                    npc.pathTileX[j] -= dtx;
                    npc.pathTileZ[j] -= dtz;
                }
                npc.x -= dtx * 128;
                npc.z -= dtz * 128;
            }
        }

        for (int i = 0; i < MAX_PLAYER_COUNT; i++) {
            PlayerEntity player = players[i];

            if (player != null) {
                for (int i31 = 0; i31 < 10; i31++) {
                    player.pathTileX[i31] -= dtx;
                    player.pathTileZ[i31] -= dtz;
                }
                player.x -= dtx * 128;
                player.z -= dtz * 128;
            }
        }

        awaitingSync = true;

        byte x0 = 0;
        byte x1 = 104;
        byte dirX = 1;

        if (dtx < 0) {
            x0 = 103;
            x1 = -1;
            dirX = -1;
        }

        byte z0 = 0;
        byte z1 = 104;
        byte dirZ = 1;

        if (dtz < 0) {
            z0 = 103;
            z1 = -1;
            dirZ = -1;
        }

        for (int x = x0; x != x1; x += dirX) {
            for (int z = z0; z != z1; z += dirZ) {
                int dstX = x + dtx;
                int dstZ = z + dtz;

                for (int level = 0; level < 4; level++) {
                    if ((dstX >= 0) && (dstZ >= 0) && (dstX < 104) && (dstZ < 104)) {
                        levelObjStacks[level][x][z] = levelObjStacks[level][dstX][dstZ];
                    } else {
                        levelObjStacks[level][x][z] = null;
                    }
                }
            }
        }

        for (SceneLocTemporary loc = (SceneLocTemporary) temporaryLocs.peekFront(); loc != null; loc = (SceneLocTemporary) temporaryLocs.prev()) {
            loc.localX -= dtx;
            loc.localZ -= dtz;
            if ((loc.localX < 0) || (loc.localZ < 0) || (loc.localX >= 104) || (loc.localZ >= 104)) {
                loc.unlink();
            }
        }

        if (flagSceneTileX != 0) {
            flagSceneTileX -= dtx;
            flagSceneTileZ -= dtz;
        }
    }

    private void readIfViewportOverlay() {
        int interfaceID = in.read16LE();
        if (interfaceID < 0) {
            viewportOverlayInterfaceID = -1;
        } else if (getInterface(interfaceID) != null) {
            resetInterfaceAnimation(interfaceID);
            viewportOverlayInterfaceID = interfaceID;
        }
    }

    private void readIfSetNPCHead() {
        int npcID = in.readU16LEA();
        int interfaceID = in.readU16LEA();
        IfType iface = getInterface(interfaceID);
        if ((iface != null) && isKnown("NPC", npcID, NPCType.count)) {
            iface.modelType = IfType.MODEL_TYPE_NPC;
            iface.modelID = npcID;
        }
    }

    private void readZoneUpdate() {
        baseZ = in.readU8();
        baseX = in.readU8C();
        while (in.position < packetSize) {
            readZonePacket(in.readU8());
        }
    }

    private void readCameraShake() {
        int type = in.readU8();
        int jitterScale = in.readU8();
        int wobbleScale = in.readU8();
        int wobbleSpeed = in.readU8();
        if (!isKnown("way to shake", type, cameraModifierEnabled.length)) {
            return;
        }
        cameraModifierEnabled[type] = true;
        cameraModifierJitter[type] = jitterScale;
        cameraModifierWobbleScale[type] = wobbleScale;
        cameraModifierWobbleSpeed[type] = wobbleSpeed;
        cameraModifierCycle[type] = 0;
    }

    private void readSynthSound() {
        int waveID = in.readU16();
        int loopCount = in.readU8();
        int delay = in.readU16();
        if (waveEnabled && !lowmem && (waveCount < 50) && isKnown("sound", waveID, SoundTrack.delays.length)) {
            waveIDs[waveCount] = waveID;
            waveLoops[waveCount] = loopCount;
            waveDelay[waveCount] = delay + SoundTrack.delays[waveID];
            waveCount++;
        }
    }

    private void readSetPlayerOp() {
        int option = in.readU8C();
        int priority = in.readU8A();
        String text = in.readString();
        if ((option >= 1) && (option <= 5)) {
            if (text.equalsIgnoreCase("null")) {
                text = null;
            }
            playerOptions[option - 1] = text;
            playerOptionPushDown[option - 1] = priority == 0;
        }
    }

    private void readMessageGame() {
        String s = in.readString();

        if (s.endsWith(":tradereq:")) {
            String name = s.substring(0, s.indexOf(":"));
            long name37 = StringUtil.toBase37(name);

            boolean ignore = false;
            for (int i = 0; i < ignoreCount; i++) {
                if (ignoreName37[i] == name37) {
                    ignore = true;
                    break;
                }
            }

            if (!ignore && (overrideChat == 0)) {
                addMessage(4, name, "wishes to trade with you.");
            }
        } else if (s.endsWith(":duelreq:")) {
            String name = s.substring(0, s.indexOf(":"));
            long name37 = StringUtil.toBase37(name);

            boolean ignore = false;
            for (int i = 0; i < ignoreCount; i++) {
                if (ignoreName37[i] == name37) {
                    ignore = true;
                    break;
                }
            }

            if (!ignore && (overrideChat == 0)) {
                addMessage(8, name, "wishes to duel with you.");
            }
        } else if (s.endsWith(":chalreq:")) {
            String name = s.substring(0, s.indexOf(":"));
            long name37 = StringUtil.toBase37(name);

            boolean ignore = false;
            for (int i = 0; i < ignoreCount; i++) {
                if (ignoreName37[i] != name37) {
                    continue;
                }
                ignore = true;
                break;
            }

            if (!ignore && (overrideChat == 0)) {
                String message = s.substring(s.indexOf(":") + 1, s.length() - 9);
                addMessage(8, name, message);
            }
        } else {
            addMessage(0, "", s);
        }
    }

    private void resetAnimations() {
        for (PlayerEntity player : players) {
            if (player != null) {
                player.primarySeqID = -1;
            }
        }
        for (NPCEntity npc : npcs) {
            if (npc != null) {
                npc.primarySeqID = -1;
            }
        }
    }

    private void readFriendStatus() {
        long name37 = in.read64();
        int world = in.readU8();
        String name = StringUtil.formatName(StringUtil.fromBase37(name37));

        for (int i = 0; i < friendCount; i++) {
            if (name37 != friendName37[i]) {
                continue;
            }
            if (friendWorld[i] != world) {
                friendWorld[i] = world;
                redrawSidebar = true;
                if (world > 0) {
                    addMessage(5, "", name + " has logged in.");
                }
                if (world == 0) {
                    addMessage(5, "", name + " has logged out.");
                }
            }
            name = null;
            break;
        }

        if ((name != null) && (friendCount < 200)) {
            friendName37[friendCount] = name37;
            friendName[friendCount] = name;
            friendWorld[friendCount] = world;
            friendCount++;
            redrawSidebar = true;
        }

        for (boolean sorted = false; !sorted; ) {
            sorted = true;
            for (int i = 0; i < (friendCount - 1); i++) {
                if (((friendWorld[i] != nodeID) && (friendWorld[i + 1] == nodeID)) || ((friendWorld[i] == 0) && (friendWorld[i + 1] != 0))) {
                    int tmp0 = friendWorld[i];
                    friendWorld[i] = friendWorld[i + 1];
                    friendWorld[i + 1] = tmp0;

                    String tmp1 = friendName[i];
                    friendName[i] = friendName[i + 1];
                    friendName[i + 1] = tmp1;

                    long tmp2 = friendName37[i];
                    friendName37[i] = friendName37[i + 1];
                    friendName37[i + 1] = tmp2;
                    redrawSidebar = true;
                    sorted = false;
                }
            }
        }
    }

    private void readUpdateRunEnergy() {
        if (selectedTab == 12) {
            redrawSidebar = true;
        }
        energy = in.readU8();
    }

    private void readHintArrow() {
        hintType = in.readU8();

        if (hintType == 1) {
            hintNPC = in.readU16();
        }

        if ((hintType >= 2) && (hintType <= 6)) {
            if (hintType == 2) {
                hintOffsetX = 64;
                hintOffsetZ = 64;
            }
            if (hintType == 3) {
                hintOffsetX = 0;
                hintOffsetZ = 64;
            }
            if (hintType == 4) {
                hintOffsetX = 128;
                hintOffsetZ = 64;
            }
            if (hintType == 5) {
                hintOffsetX = 64;
                hintOffsetZ = 0;
            }
            if (hintType == 6) {
                hintOffsetX = 64;
                hintOffsetZ = 128;
            }
            hintType = 2;
            hintTileX = in.readU16();
            hintTileZ = in.readU16();
            hintHeight = in.readU8();
        }

        if (hintType == 10) {
            hintPlayer = in.readU16();
        }
    }

    private void readIfViewportAndSidebar() {
        int viewportInterfaceID = in.readU16A();
        int sidebarInterfaceID = in.readU16();

        if ((getInterface(viewportInterfaceID) == null) || (getInterface(sidebarInterfaceID) == null)) {
            return;
        }

        if (chatInterfaceID != -1) {
            chatInterfaceID = -1;
            redrawChatback = true;
        }

        if (chatbackInputType != 0) {
            chatbackInputType = 0;
            redrawChatback = true;
        }

        this.viewportInterfaceID = viewportInterfaceID;
        this.sidebarInterfaceID = sidebarInterfaceID;
        redrawSidebar = true;
        redrawSideicons = true;
        pressedContinueOption = false;
    }

    private void readIfSetScrollPos() {
        int interfaceID = in.readU16LE();
        int scrollPos = in.readU16A();
        IfType iface = getInterface(interfaceID);
        if ((iface != null) && (iface.type == IfType.TYPE_PARENT)) {
            if (scrollPos < 0) {
                scrollPos = 0;
            }
            if (scrollPos > (iface.scrollableHeight - iface.height)) {
                scrollPos = iface.scrollableHeight - iface.height;
            }
            iface.scrollPosition = scrollPos;
        }
    }

    private void restoreVarCache() {
        for (int id = 0; id < varps.length; id++) {
            if (varps[id] != varCache[id]) {
                varps[id] = varCache[id];
                updateVarp(id);
                redrawSidebar = true;
            }
        }
    }

    private void readMessagePrivate() {
        long name37 = in.read64();
        int messageID = in.read32();
        int role = in.readU8();
        boolean ignore = false;
        for (int i = 0; i < 100; i++) {
            if (messageIDs[i] == messageID) {
                ignore = true;
                break;
            }
        }

        if (role <= 1) {
            for (int i = 0; i < ignoreCount; i++) {
                if (ignoreName37[i] == name37) {
                    ignore = true;
                    break;
                }
            }
        }

        if (!ignore && (overrideChat == 0)) {
            try {
                messageIDs[messageCounter] = messageID;
                messageCounter = (messageCounter + 1) % 100;
                String message = ChatCompression.unpack(packetSize - 13, in);

                if (role != 3) {
                    message = Censor.filter(message);
                }

                if ((role == 2) || (role == 3)) {
                    addMessage(7, "@cr2@" + StringUtil.formatName(name37), message);
                } else if (role == 1) {
                    addMessage(7, "@cr1@" + StringUtil.formatName(name37), message);
                } else {
                    addMessage(3, StringUtil.formatName(name37), message);
                }
            } catch (Exception exception1) {
                Signlink.reporterror("Could not decode a private message", exception1);
            }
        }
    }

    private void readTabHint() {
        int tab = in.readU8S();
        if (!isKnown("tab", tab, tabInterfaceID.length)) {
            return;
        }
        flashingTab = tab;
        if (flashingTab == selectedTab) {
            if (flashingTab == 3) {
                selectedTab = 1;
            } else {
                selectedTab = 3;
            }
            redrawSidebar = true;
        }
    }

    private void readIfSetObject() {
        int interfaceID = in.readU16LE();
        int zoom = in.readU16();
        int objID = in.readU16();
        IfType iface = getInterface(interfaceID);

        if (iface == null) {
            return;
        }

        if (objID == 65535) {
            iface.modelType = IfType.MODEL_TYPE_NONE;
        } else if (isKnown("item", objID, ObjType.count)) {
            ObjType type = ObjType.get(objID);
            iface.modelType = IfType.MODEL_TYPE_OBJ;
            iface.modelID = objID;
            iface.modelPitch = type.iconPitch;
            iface.modelYaw = type.iconYaw;
            iface.modelZoom = (type.iconZoom * 100) / Math.max(zoom, 1);
        }
    }

    private void readIfSetHide() {
        boolean hide = in.readU8() == 1;
        int interfaceID = in.readU16();
        IfType iface = getInterface(interfaceID);
        if (iface != null) {
            iface.hide = hide;
        }
    }

    private void readIfStopAnim() {
        int interfaceID = in.readU16LE();
        if (getInterface(interfaceID) == null) {
            return;
        }
        resetInterfaceAnimation(interfaceID);
        if (chatInterfaceID != -1) {
            chatInterfaceID = -1;
            redrawChatback = true;
        }
        if (chatbackInputType != 0) {
            chatbackInputType = 0;
            redrawChatback = true;
        }
        sidebarInterfaceID = interfaceID;
        redrawSidebar = true;
        redrawSideicons = true;
        viewportInterfaceID = -1;
        pressedContinueOption = false;
    }

    private void readIfSetText() {
        String text = in.readString();
        int interfaceID = in.readU16A();
        IfType iface = getInterface(interfaceID);
        if (iface != null) {
            iface.text = text;
            if (iface.parentID == tabInterfaceID[selectedTab]) {
                redrawSidebar = true;
            }
        }
    }

    private void readChatFilterSettings() {
        publicChatSetting = in.readU8();
        privateChatSetting = in.readU8();
        tradeChatSetting = in.readU8();
        redrawPrivacySettings = true;
        redrawChatback = true;
    }

    private void readUpdateRunWeight() {
        if (selectedTab == 12) {
            redrawSidebar = true;
        }
        weightCarried = in.read16();
    }

    private void readIfSetModel() {
        int interfaceID = in.readU16LEA();
        int modelID = in.readU16();
        IfType iface = getInterface(interfaceID);
        if ((iface != null) && isKnown("model", modelID, Model.headers.length)) {
            iface.modelType = IfType.MODEL_TYPE_NORMAL;
            iface.modelID = modelID;
        }
    }

    private void readIfSetColor() {
        int interfaceID = in.readU16LEA();
        int rgb555 = in.readU16LEA();
        int r = (rgb555 >> 10) & 0x1f;
        int g = (rgb555 >> 5) & 0x1f;
        int b = rgb555 & 0x1f;
        IfType iface = getInterface(interfaceID);
        if (iface != null) {
            iface.color = (r << 19) + (g << 11) + (b << 3);
        }
    }

    private void readUpdateInvFull() {
        redrawSidebar = true;
        int interfaceID = in.readU16();
        IfType iface = getInventory(interfaceID);

        if (iface == null) {
            return;
        }

        int lastSlot = in.readU16();

        for (int slot = 0; slot < lastSlot; slot++) {
            int objCount = in.readU8();

            if (objCount == 255) {
                objCount = in.read32ME();
            }

            if (slot >= iface.inventorySlotObjID.length) {
                in.readU16LEA();
            } else {
                iface.inventorySlotObjID[slot] = toSlotObjID(in.readU16LEA());
                iface.inventorySlotObjCount[slot] = objCount;
            }
        }

        // clear remaining slots
        for (int slot = lastSlot; slot < iface.inventorySlotObjID.length; slot++) {
            iface.inventorySlotObjID[slot] = 0;
            iface.inventorySlotObjCount[slot] = 0;
        }
    }

    private void readIfSetAngle() {
        int zoom = in.readU16A();
        int interfaceID = in.readU16();
        int pitch = in.readU16();
        int yaw = in.readU16LEA();
        IfType iface = getInterface(interfaceID);
        if (iface != null) {
            iface.modelPitch = pitch & 0x7ff; // a full turn is 2048
            iface.modelYaw = yaw & 0x7ff;
            iface.modelZoom = zoom;
        }
    }

    private void openChatInput(int type) {
        showSocialInput = false;
        chatbackInputType = type;
        chatbackInput = "";
        redrawChatback = true;
    }

    private void openViewportInterface(int interfaceID) {
        if (sidebarInterfaceID != -1) {
            sidebarInterfaceID = -1;
            redrawSidebar = true;
            redrawSideicons = true;
        }
        if (chatInterfaceID != -1) {
            chatInterfaceID = -1;
            redrawChatback = true;
        }
        if (chatbackInputType != 0) {
            chatbackInputType = 0;
            redrawChatback = true;
        }
        viewportInterfaceID = interfaceID;
        pressedContinueOption = false;
    }

    private void readViewportInterface() {
        int interfaceID = in.readU16();
        if (getInterface(interfaceID) == null) {
            return;
        }
        resetInterfaceAnimation(interfaceID);
        openViewportInterface(interfaceID);
    }

    private void readVarpLarge() {
        int varpID = in.readU16LE();
        int value = in.read32RME();

        if (!isKnown("setting", varpID, varps.length)) {
            return;
        }

        varCache[varpID] = value;

        if (varps[varpID] != value) {
            varps[varpID] = value;
            updateVarp(varpID);
            redrawSidebar = true;
            if (stickyChatInterfaceID != -1) {
                redrawChatback = true;
            }
        }
    }

    private void readVarpSmall() {
        int varpID = in.readU16LE();
        byte value = in.read8();

        if (!isKnown("setting", varpID, varps.length)) {
            return;
        }

        varCache[varpID] = value;

        if (varps[varpID] != value) {
            varps[varpID] = value;
            updateVarp(varpID);
            redrawSidebar = true;
            if (stickyChatInterfaceID != -1) {
                redrawChatback = true;
            }
        }
    }

    private void readIfSetAnim() {
        int interfaceID = in.readU16();
        int seqID = in.read16();
        IfType iface = getInterface(interfaceID);
        if ((iface == null) || ((seqID != -1) && !isKnown("animation", seqID, SeqType.count))) {
            return;
        }
        iface.seqID = seqID;
        if (seqID == -1) {
            iface.seqFrame = 0;
            iface.seqCycle = 0;
        }
    }

    private void readUpdateInvPartial() {
        redrawSidebar = true;
        int interfaceID = in.readU16();
        IfType iface = getInventory(interfaceID);

        if (iface == null) {
            return;
        }

        while (in.position < packetSize) {
            int slot = in.readUSmart();
            int objID = in.readU16();
            int objCount = in.readU8();
            if (objCount == 255) {
                objCount = in.read32();
            }
            if ((slot >= 0) && (slot < iface.inventorySlotObjID.length)) {
                iface.inventorySlotObjID[slot] = toSlotObjID(objID);
                iface.inventorySlotObjCount[slot] = objCount;
            }
        }
    }

    private void readTabSelected() {
        int tab = in.readU8C();
        if (!isKnown("tab", tab, tabInterfaceID.length)) {
            return;
        }
        selectedTab = tab;
        redrawSidebar = true;
        redrawSideicons = true;
    }

    private void readIfChat() {
        int interfaceID = in.readU16LE();
        if (getInterface(interfaceID) == null) {
            return;
        }
        resetInterfaceAnimation(interfaceID);
        if (sidebarInterfaceID != -1) {
            sidebarInterfaceID = -1;
            redrawSidebar = true;
            redrawSideicons = true;
        }
        chatInterfaceID = interfaceID;
        redrawChatback = true;
        viewportInterfaceID = -1;
        pressedContinueOption = false;
    }

    /**
     * Draws the game again part of the way between two ticks, in HD mode.
     */
    @Override
    public void drawBetweenTicks() {
        if (!ingame || (sceneState != 2) || errorStarted || errorLoading) {
            return;
        }
        betweenTicks = true;
        try {
            play(this::drawScene);
        } finally {
            betweenTicks = false;
        }
    }

    public void drawScene() {
        occupiedCycle++;

        if (!betweenTicks) {
            sceneCycle++;
        }

        pushPlayers(true);
        pushNPCs(true);
        pushPlayers(false);
        pushNPCs(false);
        pushProjectiles();
        pushSpotanims();

        if (!cutscene && !betweenTicks) {
            int pitch = orbitCameraPitch;

            if ((cameraPitchClamp / 256) > pitch) {
                pitch = cameraPitchClamp / 256;
            }

            if (cameraModifierEnabled[4] && ((cameraModifierWobbleScale[4] + 128) > pitch)) {
                pitch = cameraModifierWobbleScale[4] + 128;
            }

            int yaw = (orbitCameraYaw + cameraAnticheatAngle) & 0x7ff;
            orbitCamera(cameraDistance(pitch, cameraZoom), pitch, orbitCameraX, getHeightmapY(currentLevel, localPlayer.x, localPlayer.z) - 50, yaw, orbitCameraZ);
        }

        int topLevel;

        if (cutscene) {
            topLevel = getTopLevelCutscene();
        } else {
            topLevel = getTopLevel();
        }

        int cameraX = this.cameraX;
        int cameraY = this.cameraY;
        int cameraZ = this.cameraZ;
        int cameraPitch = this.cameraPitch;
        int cameraYaw = this.cameraYaw;

        int cycle = Draw3D.cycle;
        Model.checkHover = !betweenTicks;

        if (!betweenTicks) {
            Model.pickedCount = 0;
            Model.mouseX = super.mouseX - 4;
            Model.mouseY = super.mouseY - 4;
        }

        if (isHd()) {
            placeHdCamera();
            drawHdScene(topLevel);
        } else {
            applyCameraAdjustments();
            Draw2D.clear();
            scene.draw(this.cameraX, this.cameraZ, this.cameraYaw, this.cameraY, topLevel, this.cameraPitch);
        }

        scene.clearTemporaryLocs();

        draw2DEntityElements();
        drawChats();
        drawTileHint();
        updateTextures(cycle);

        drawPrivateMessages();
        drawMouseCrosses();
        drawViewportInterfaces();

        updateChatOverride();

        if (!menuVisible) {
            if (!betweenTicks) {
                handleInput();
            }
            drawTooltip();
        } else if (menuArea == 0) {
            drawMenu();
        }

        drawMultizone();
        drawDebug();
        drawSystemUpdateTimer();

        blitViewport();

        this.cameraX = cameraX;
        this.cameraY = cameraY;
        this.cameraZ = cameraZ;
        this.cameraPitch = cameraPitch;
        this.cameraYaw = cameraYaw;
    }

    /**
     * Shows the viewport as it is now. In HD mode the world is not part of it, but behind it: the way it
     * was last drawn.
     */
    private void blitViewport() {
        if (isHd() && (hdScenes[0].cornerCount() > 0)) {
            blitOverScene(areaViewport, 4, 4, hdScenes[0]);
        } else {
            blit(areaViewport, 4, 4);
        }
    }

    /**
     * Records the world as seen from the exact camera, for the graphics card to draw, and clears the
     * viewport for what goes over it.
     */
    private void drawHdScene(int topLevel) {
        HdScene hd = hdScenes[1];
        hdScenes[1] = hdScenes[0];
        hdScenes[0] = hd;

        if (!lowmem) {
            for (int texture : SCROLLING_TEXTURES) {
                Image8 image = Draw3D.textures[texture];
                if (image != null) {
                    // Two rows of pixels per tick, as in updateTexture.
                    hd.scrollTexture(texture, (2 * (loopCycle + tickFraction)) / image.height);
                }
            }
        }

        // The tile that was clicked on is for the next tick to find.
        boolean takingInput = Scene.takingInput;
        if (betweenTicks) {
            Scene.takingInput = false;
        }

        Draw2D.clearTransparent();
        hd.begin(exactCameraX - cameraX, exactCameraY - cameraY, exactCameraZ - cameraZ, exactCameraPitch, exactCameraYaw);
        try {
            scene.draw(cameraX, cameraZ, cameraYaw, cameraY, topLevel, cameraPitch);
        } finally {
            hd.end();
        }

        if (betweenTicks) {
            Scene.takingInput = takingInput;
        }
    }

    /**
     * Places the camera on its way from the last tick to this one: the exact position for drawing, and
     * a whole one for working out what is in view and under the mouse. When nothing moves, the whole one
     * is the same as in LD mode, so that the mouse finds the same things.
     */
    private void placeHdCamera() {
        double fraction = (previousCameraCycle == loopCycle) ? tickFraction : 1;

        if (cutscene) {
            exactCameraX = Between.position(previousCameraX, cameraX, fraction);
            exactCameraY = Between.position(previousCameraY, cameraY, fraction);
            exactCameraZ = Between.position(previousCameraZ, cameraZ, fraction);
            exactCameraPitch = Between.value(previousCameraPitch, cameraPitch, fraction);
            exactCameraYaw = Between.angle(previousCameraYaw, cameraYaw, fraction);
            cameraX = (int) Math.round(exactCameraX);
            cameraY = (int) Math.round(exactCameraY);
            cameraZ = (int) Math.round(exactCameraZ);
            cameraPitch = (int) Math.round(exactCameraPitch);
            cameraYaw = (int) Math.round(exactCameraYaw) & 0x7ff;
        } else {
            double pitch = Between.value(previousOrbitPitch, orbitCameraPitch, fraction);
            // LD mode cuts off the fraction of the clamp. Half a unit less makes the nearest whole number
            // the same one.
            pitch = Math.max(pitch, (Between.value(previousPitchClamp, cameraPitchClamp, fraction) / 256) - 0.5);
            if (cameraModifierEnabled[4]) {
                pitch = Math.max(pitch, cameraModifierWobbleScale[4] + 128);
            }
            double yaw = Between.angle(previousOrbitYaw, orbitCameraYaw, fraction) + cameraAnticheatAngle;
            double zoom = Between.value(previousZoom, cameraZoom, fraction);
            double targetX = Between.position(previousOrbitX, orbitCameraX, fraction);
            double targetZ = Between.position(previousOrbitZ, orbitCameraZ, fraction);
            double playerX = localPlayer.drawX(tickFraction);
            double playerZ = localPlayer.drawZ(tickFraction);

            double distance = exactCameraDistance(pitch, zoom);
            double level = distance * Math.cos(pitch * (Math.PI / 1024));
            exactCameraX = targetX + (level * Math.sin(yaw * (Math.PI / 1024)));
            exactCameraY = getExactHeight(currentLevel, playerX, playerZ) - 50 - (distance * Math.sin(pitch * (Math.PI / 1024)));
            exactCameraZ = targetZ - (level * Math.cos(yaw * (Math.PI / 1024)));
            exactCameraPitch = pitch;
            exactCameraYaw = yaw;

            int wholePitch = (int) Math.round(pitch);
            orbitCamera(cameraDistance(wholePitch, zoom), wholePitch,
                (int) Math.round(targetX),
                getHeightmapY(currentLevel, (int) Math.round(playerX), (int) Math.round(playerZ)) - 50,
                (int) Math.round(yaw) & 0x7ff,
                (int) Math.round(targetZ));
        }

        // The shaking is different each time it is worked out, so do that once per tick.
        if (!betweenTicks) {
            for (int type = 0; type < 5; type++) {
                previousCameraShake[type] = cameraShake[type];
                cameraShake[type] = cameraModifierEnabled[type] ? cameraAdjustment(type) : 0;
            }
        }
        double shakeX = Between.value(previousCameraShake[0], cameraShake[0], fraction);
        double shakeY = Between.value(previousCameraShake[1], cameraShake[1], fraction);
        double shakeZ = Between.value(previousCameraShake[2], cameraShake[2], fraction);
        double shakeYaw = Between.value(previousCameraShake[3], cameraShake[3], fraction);
        double shakePitch = Between.value(previousCameraShake[4], cameraShake[4], fraction);

        exactCameraX += shakeX;
        exactCameraY += shakeY;
        exactCameraZ += shakeZ;
        exactCameraYaw += shakeYaw;
        exactCameraPitch = Math.clamp(exactCameraPitch + shakePitch, 128, 383);

        cameraX += (int) Math.round(shakeX);
        cameraY += (int) Math.round(shakeY);
        cameraZ += (int) Math.round(shakeZ);
        cameraYaw = (cameraYaw + (int) Math.round(shakeYaw)) & 0x7ff;
        cameraPitch = Math.clamp(cameraPitch + (int) Math.round(shakePitch), 128, 383);
    }

    /**
     * How far one of the camera modifiers moves the camera at this moment. Partly random.
     */
    private int cameraAdjustment(int type) {
        return (int) (((Math.random() * (double) ((cameraModifierJitter[type] * 2) + 1)) - (double) cameraModifierJitter[type]) + (Math.sin((double) cameraModifierCycle[type] * ((double) cameraModifierWobbleSpeed[type] / 100D)) * (double) cameraModifierWobbleScale[type]));
    }

    private void applyCameraAdjustments() {
        for (int type = 0; type < 5; type++) {
            if (!cameraModifierEnabled[type]) {
                continue;
            }

            int adjustment = cameraAdjustment(type);

            switch (type) {
                case 0 -> this.cameraX += adjustment;
                case 1 -> this.cameraY += adjustment;
                case 2 -> this.cameraZ += adjustment;
                case 3 -> this.cameraYaw = (this.cameraYaw + adjustment) & 0x7ff;
                case 4 -> {
                    this.cameraPitch += adjustment;
                    if (this.cameraPitch < 128) {
                        this.cameraPitch = 128;
                    }
                    if (this.cameraPitch > 383) {
                        this.cameraPitch = 383;
                    }
                }
            }
        }
    }

    public void closeInterfaces() {
        out.writeOp(130);
        if (sidebarInterfaceID != -1) {
            sidebarInterfaceID = -1;
            redrawSidebar = true;
            pressedContinueOption = false;
            redrawSideicons = true;
        }
        if (chatInterfaceID != -1) {
            chatInterfaceID = -1;
            redrawChatback = true;
            pressedContinueOption = false;
        }
        viewportInterfaceID = -1;
    }

}
