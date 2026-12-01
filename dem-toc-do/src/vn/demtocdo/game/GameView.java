package vn.demtocdo.game;

import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LightingColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Vibrator;
import android.view.MotionEvent;
import android.view.SurfaceHolder;
import android.view.SurfaceView;

import java.util.HashMap;
import java.util.Locale;
import java.util.Random;

/**
 * Đêm Tốc Độ 2.0 — game đua xe giả 3D vẽ bằng Canvas cho máy yếu.
 * 3 bản đồ x 5 chặng, sao, xu, gara (mua xe, nâng cấp), thành tích, quà hằng ngày.
 */
public class GameView extends SurfaceView implements SurfaceHolder.Callback, Runnable {

    // ================= Hằng số đường =================
    static final float SEG_L = 200f;
    static final int RUMBLE_L = 3;
    static final float ROAD_W = 2000f;
    static final int LANES = 3;
    static final float CAM_H = 1000f;
    static final float CAM_DEPTH = (float) (1.0 / Math.tan(Math.toRadians(100 / 2.0)));
    static final float PLAYER_Z = CAM_H * CAM_DEPTH;
    static final int DRAW = 110;
    static final float STEP = 1f / 60f;
    static final float MAX_SPEED = SEG_L / STEP;
    static final float ACCEL = MAX_SPEED / 5f;
    static final float BRAKE = -MAX_SPEED;
    static final float DECEL = -MAX_SPEED / 5f;
    static final float OFFROAD_DECEL = -MAX_SPEED / 2f;
    static final float OFFROAD_LIMIT = MAX_SPEED / 4f;
    static final float CAR_W = 0.30f;
    static final int MAX_CARS = 34;
    static final int MAX_COINS = 400;

    // ================= Dữ liệu trò chơi =================
    static final String[] MAP_NAMES = {"Thành Phố Đêm", "Biển Hoàng Hôn", "Đèo Sương Mù", "Sa Mạc Đỏ", "Núi Tuyết"};
    static final int[] MAP_UNLOCK_STARS = {0, 8, 18, 30, 42};
    static final int NMAPS = 5;
    static final int MODE_RACE = 0, MODE_FREE = 1, MODE_CARGO = 2, MODE_POLICE = 3;
    static final String[] MODE_NAMES = {"Đua giải", "Chạy tự do", "Xe tải chở hàng", "Cảnh sát rượt"};
    static final String[][] MODE_DESC = {{}, {"Không giờ, không đối thủ: lái thoải mái, nhặt xu, nhảy dốc.", "Mỗi vòng hết bản đồ được +50 xu.", "Bấm tạm dừng → KẾT THÚC để nhận xu."},
            {"Lái xe tải, giao hàng tới đích trước khi hết giờ.", "Đâm xe hoặc chạy ra lề làm hỏng hàng.", "Hàng càng nguyên, thưởng càng to."},
            {"Chạy về đích trước khi bị cảnh sát bắt.", "Cảnh sát áp sát lúc bạn chạy chậm: thanh TRUY NÃ tăng.", "Dùng NITRO tông đuôi để hạ gục xe cảnh sát."}};
    static final int TRUCK_COLOR = Color.rgb(240, 120, 20);
    int gameMode, modeSel = 1, modeMap = 0;
    float cargo = 1, bust;
    int lapBase, laps, lapLen = 1;
    String resultReason = "";
    boolean inCarView;
    final Sound snd = new Sound();
    boolean lastNitro;
    float policeT;
    boolean police() { return gameMode == MODE_POLICE; }
    String rvName(int k) { return police() ? "CẢNH SÁT" : RV_NAMES[k]; }
    int rvColor(int k) { return police() ? Color.rgb(130, 180, 255) : RV_COLORS[k]; }
    static final float[] MAP_CURVE = {4, 5, 6.5f, 5, 6};
    static final float[] MAP_HILL = {20, 15, 45, 25, 40};
    static final int LEVELS = 5;

    static final String[] CAR_NAMES = {"Lửa Đỏ", "Sấm Xanh", "Bão Vàng", "Bóng Đêm"};
    static final int[] CAR_PRICE = {0, 800, 2000, 4500};
    static final int[] CAR_COLOR = {Color.rgb(255, 60, 40), Color.rgb(40, 140, 255), Color.rgb(255, 200, 30), Color.rgb(60, 40, 80)};
    static final float[] CAR_SPD = {0f, 0.04f, 0.07f, 0.12f};
    static final float[] CAR_ACC = {0f, 0.05f, 0.12f, 0.20f};

    static final String[] UPG_NAMES = {"Động cơ", "Tăng tốc", "Nitro", "Bám đường"};
    static final String[] UPG_DESC = {"+4% tốc độ tối đa", "+12% gia tốc", "Nitro lâu hơn, hồi nhanh", "Ít văng khi vào cua"};
    static final int UPG_MAX = 5;
    static final int[] UPG_COST = {150, 350, 700, 1200, 2000};

    static final String[] ACH_NAME = {"Vượt 50 xe", "Vượt 300 xe", "Vượt 1500 xe", "Chạy 20 km", "Chạy 100 km",
            "Suýt chạm 30 lần", "Đạt 10 sao", "Đạt 30 sao", "Nhặt 500 xu", "Qua 15 chặng"};
    static final int[] ACH_STAT = {0, 0, 0, 1, 1, 2, 3, 3, 4, 5};
    static final int[] ACH_GOAL = {50, 300, 1500, 20, 100, 30, 10, 30, 500, 15};
    static final int[] ACH_REWARD = {100, 300, 1000, 200, 800, 300, 300, 1000, 400, 2000};

    // ================= Lưu trữ =================
    SharedPreferences prefs;
    int coins;
    int[][] stars = new int[NMAPS][LEVELS];
    int[] upg = new int[4];
    int carsOwned = 1, carSel = 0;
    long statOvertakes, statNearMiss, statCoins;
    float statKm;
    int achClaimed;
    boolean useTilt;
    long lastDaily;

    void loadSave() {
        coins = prefs.getInt("coins", 0);
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) stars[m][l] = prefs.getInt("s" + m + "_" + l, 0);
        for (int k = 0; k < 4; k++) upg[k] = prefs.getInt("u" + k, 0);
        carsOwned = prefs.getInt("cars", 1) | 1;
        carSel = prefs.getInt("car", 0);
        statOvertakes = prefs.getLong("st_ov", 0);
        statNearMiss = prefs.getLong("st_nm", 0);
        statCoins = prefs.getLong("st_co", 0);
        statKm = prefs.getFloat("st_km", 0);
        achClaimed = prefs.getInt("ach", 0);
        useTilt = prefs.getBoolean("tilt", false);
        cockpit = prefs.getBoolean("cam", false);
        snd.enabled = prefs.getBoolean("snd", true);
        lastDaily = prefs.getLong("daily", 0);
    }

    void save() {
        SharedPreferences.Editor e = prefs.edit();
        e.putInt("coins", coins);
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) e.putInt("s" + m + "_" + l, stars[m][l]);
        for (int k = 0; k < 4; k++) e.putInt("u" + k, upg[k]);
        e.putInt("cars", carsOwned);
        e.putInt("car", carSel);
        e.putLong("st_ov", statOvertakes);
        e.putLong("st_nm", statNearMiss);
        e.putLong("st_co", statCoins);
        e.putFloat("st_km", statKm);
        e.putInt("ach", achClaimed);
        e.putBoolean("tilt", useTilt);
        e.putBoolean("cam", cockpit);
        e.putBoolean("snd", snd.enabled);
        e.putLong("daily", lastDaily);
        e.apply();
    }

    int totalStars() {
        int s = 0;
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) s += stars[m][l];
        return s;
    }

    int levelsDone() {
        int s = 0;
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) if (stars[m][l] > 0) s++;
        return s;
    }

    long achProgress(int a) {
        switch (ACH_STAT[a]) {
            case 0: return statOvertakes;
            case 1: return (long) statKm;
            case 2: return statNearMiss;
            case 3: return totalStars();
            case 4: return statCoins;
            default: return levelsDone();
        }
    }

    int achReady() {
        int n = 0;
        for (int a = 0; a < ACH_NAME.length; a++) if ((achClaimed & (1 << a)) == 0 && achProgress(a) >= ACH_GOAL[a]) n++;
        return n;
    }

    long today() { return System.currentTimeMillis() / 86400000L; }
    boolean dailyReady() { return lastDaily < today(); }
    boolean mapUnlocked(int m) { return totalStars() >= MAP_UNLOCK_STARS[m]; }
    boolean levelUnlocked(int m, int l) { return mapUnlocked(m) && (l == 0 || stars[m][l - 1] > 0); }
    static int levelSegs(int m, int l) { return 1800 + l * 450 + m * 300; }

    // ================= Đường đua =================
    int N;
    float[] y1, y2, curve;
    float[] sx1, sy1, sw1, sx2, sy2, sw2, clip;
    boolean[] visible, front;
    float trackLen;
    int builtMap = -1;
    float[] mmX, mmY;

    int segCount;
    float[] tmpY, tmpC;

    float lastY() { return segCount == 0 ? 0 : tmpY[segCount - 1]; }

    void addSegment(float c, float y) {
        if (segCount >= tmpY.length) return;
        tmpC[segCount] = c;
        tmpY[segCount] = y;
        segCount++;
    }

    static float easeIn(float a, float b, float t) { return a + (b - a) * t * t; }
    static float easeInOut(float a, float b, float t) { return a + (b - a) * ((float) (-Math.cos(t * Math.PI) / 2) + 0.5f); }

    void addRoad(int enter, int hold, int leave, float c, float h) {
        float startY = lastY();
        float endY = startY + h * SEG_L;
        int total = enter + hold + leave;
        for (int n = 0; n < enter; n++) addSegment(easeIn(0, c, (float) n / enter), easeInOut(startY, endY, (float) n / total));
        for (int n = 0; n < hold; n++) addSegment(c, easeInOut(startY, endY, (float) (enter + n) / total));
        for (int n = 0; n < leave; n++) addSegment(easeInOut(c, 0, (float) n / leave), easeInOut(startY, endY, (float) (enter + hold + n) / total));
    }

    void buildTrack(int map) {
        tmpY = new float[6000];
        tmpC = new float[6000];
        segCount = 0;
        Random r = new Random(1000 + map * 77);
        float maxCurve = MAP_CURVE[map];
        float maxHill = MAP_HILL[map];
        addRoad(30, 40, 30, 0, 0);
        while (segCount < 4200) {
            int kind = r.nextInt(6);
            int len = 20 + r.nextInt(40);
            float c = (r.nextFloat() * 2 - 1) * maxCurve;
            float h = (r.nextFloat() * 2 - 1) * maxHill;
            if (lastY() / SEG_L + h > 80 || lastY() / SEG_L + h < -80) h = -h;
            switch (kind) {
                case 0: addRoad(len, len * 2, len, 0, 0); break;
                case 1: addRoad(len, len, len, c, 0); break;
                case 2: addRoad(len, len, len, c, h); break;
                case 3: addRoad(len, len, len, 0, h); break;
                case 4: {
                    float s = Math.abs(c) * 0.8f + 1;
                    addRoad(25, 25, 25, s, 0);
                    addRoad(25, 25, 25, -s, 0);
                    break;
                }
                default:
                    for (int k = 0; k < 3; k++) addRoad(15, 15, 15, 0, (k % 2 == 0 ? 1 : -1) * maxHill * 0.4f);
            }
        }
        addRoad(100, 100, 100, -1, -lastY() / SEG_L);
        N = segCount;
        y1 = new float[N]; y2 = new float[N]; curve = new float[N];
        for (int i = 0; i < N; i++) {
            y1[i] = i == 0 ? tmpY[N - 1] : tmpY[i - 1];
            y2[i] = tmpY[i];
            curve[i] = tmpC[i];
        }
        tmpY = null;
        tmpC = null;
        sx1 = new float[N]; sy1 = new float[N]; sw1 = new float[N];
        sx2 = new float[N]; sy2 = new float[N]; sw2 = new float[N];
        clip = new float[N];
        visible = new boolean[N];
        front = new boolean[N];
        trackLen = N * SEG_L;
        builtMap = map;
        skyline = null;
    }

    void buildMinimap(int segs) {
        int pts = segs / 8 + 2;
        float[] xs = new float[pts], ys = new float[pts];
        double a = 0, x = 0, y = 0;
        float minX = 0, maxX = 0, minY = 0, maxY = 0;
        for (int k = 0; k < pts; k++) {
            xs[k] = (float) x;
            ys[k] = (float) y;
            minX = Math.min(minX, xs[k]); maxX = Math.max(maxX, xs[k]);
            minY = Math.min(minY, ys[k]); maxY = Math.max(maxY, ys[k]);
            for (int s = 0; s < 8; s++) {
                a += curve[(k * 8 + s) % N] * 0.0022;
                x += Math.sin(a);
                y -= Math.cos(a);
            }
        }
        float span = Math.max(maxX - minX, maxY - minY);
        if (span < 1) span = 1;
        for (int k = 0; k < pts; k++) {
            xs[k] = (xs[k] - (minX + maxX) / 2) / span;
            ys[k] = (ys[k] - (minY + maxY) / 2) / span;
        }
        mmX = xs;
        mmY = ys;
    }

    // ================= Chặng hiện tại =================
    int curMap, curLevel;
    int finishSeg;
    float timeLimit;
    int nCars;
    int[] milestones = new int[3];
    int milestonesPassed;

    float[] carZ = new float[MAX_CARS], carOff = new float[MAX_CARS], carSpeed = new float[MAX_CARS], carPrevRel = new float[MAX_CARS];
    int[] carColor = new int[MAX_CARS], carType = new int[MAX_CARS];
    static final int[] TRAFFIC_COLORS = {
            Color.rgb(230, 57, 70), Color.rgb(69, 123, 157), Color.rgb(244, 162, 97), Color.rgb(42, 157, 143),
            Color.rgb(233, 196, 106), Color.rgb(160, 120, 220), Color.rgb(240, 240, 240), Color.rgb(80, 80, 90),
    };

    int nCoins;
    int[] coinSeg = new int[MAX_COINS];
    float[] coinOff = new float[MAX_COINS];
    boolean[] coinTaken = new boolean[MAX_COINS];
    boolean[] coinIsNitro = new boolean[MAX_COINS];

    void setupLevel(int map, int level) {
        curMap = map;
        curLevel = level;
        if (builtMap != map) buildTrack(map);
        finishSeg = levelSegs(map, level);
        if (gameMode == MODE_FREE) finishSeg = N;
        else if (gameMode == MODE_CARGO) finishSeg = levelSegs(map, 1);
        float avg = MAX_SPEED * 0.80f;
        float needed = finishSeg * SEG_L / avg;
        timeLimit = (float) Math.ceil(needed * (1.55f - level * 0.04f - map * 0.03f));
        if (gameMode == MODE_CARGO) timeLimit = (float) Math.ceil(needed / 0.82f * 1.4f);
        nCars = Math.min(MAX_CARS, 10 + level * 2 + map * 2 + (gameMode == MODE_CARGO ? 6 : 0));
        float tMin = 0.22f + map * 0.03f, tMax = 0.50f + level * 0.02f;
        for (int k = 0; k < 3; k++) milestones[k] = finishSeg * (k + 1) / 4;
        buildMinimap(finishSeg);
        Random r = new Random(map * 100 + level * 7 + 3);
        for (int k = 0; k < nCars; k++) {
            carZ[k] = (12 + r.nextInt(N - 24)) * SEG_L;
            carOff[k] = laneCenter(r.nextInt(LANES)) + (r.nextFloat() - 0.5f) * 0.08f;
            carSpeed[k] = MAX_SPEED * (tMin + r.nextFloat() * (tMax - tMin));
            carColor[k] = TRAFFIC_COLORS[r.nextInt(TRAFFIC_COLORS.length)];
            float t = r.nextFloat();
            carType[k] = t < 0.6f ? 0 : t < 0.85f ? 1 : 2;
            if (carType[k] == 2) carSpeed[k] *= 0.85f;
            carPrevRel[k] = 1;
        }
        // đối thủ: càng về sau càng nhanh, đông và hung hăng hơn
        nRv = Math.min(MAX_RV, 3 + map);
        rvAggr = 0.08f + level * 0.07f + map * 0.1f;
        for (int k = 0; k < nRv; k++) {
            rvAbs[k] = PLAYER_Z + (k + 1) * SEG_L * 2.5f;
            rvX[k] = rvTX[k] = laneCenter(k % 3);
            rvSpeed[k] = 0;
            float carPower = 1 + 0.6f * (pMaxSpeed() / MAX_SPEED - 1);
            rvMax[k] = MAX_SPEED * carPower * (0.92f + level * 0.03f + map * 0.05f) * (1.02f - k * 0.012f + r.nextFloat() * 0.03f);
            rvAir[k] = rvVy[k] = rvAirT[k] = rvSpin[k] = 0;
            rvBoostT[k] = -2 - r.nextFloat() * 4;
            rvTrick[k] = 0;
        }
        if (gameMode == MODE_FREE || gameMode == MODE_CARGO) nRv = 0;
        else if (gameMode == MODE_POLICE) {
            nRv = Math.min(MAX_RV, 2 + map);
            rvAggr = 0.6f + map * 0.08f;
            for (int k = 0; k < nRv; k++) {
                rvAbs[k] = k % 2 == 1 ? PLAYER_Z + SEG_L * (60 + 70 * k) : PLAYER_Z - (k + 1) * SEG_L * 2;
                rvX[k] = rvTX[k] = laneCenter(k % 3);
                rvSpeed[k] = k % 2 == 1 ? MAX_SPEED * 0.3f : 0;
                rvMax[k] = pMaxSpeed() * (1.03f + map * 0.03f + k * 0.01f);
                rvBoostT[k] = -2 - k;
            }
        }
        nRamps = 0;
        for (int sr = 230; sr < finishSeg - 90 && nRamps < ramps.length; sr += 260 + r.nextInt(170)) ramps[nRamps++] = sr;
        int nc = 0;
        int s = 60;
        while (s < finishSeg - 30 && nc < MAX_COINS - 6) {
            float off = laneCenter(r.nextInt(LANES));
            boolean nitroCan = r.nextFloat() < 0.12f;
            int count = nitroCan ? 1 : 4 + r.nextInt(3);
            for (int k = 0; k < count; k++) {
                coinSeg[nc] = s + k * 3;
                coinOff[nc] = off;
                coinTaken[nc] = false;
                coinIsNitro[nc] = nitroCan;
                nc++;
            }
            s += 45 + r.nextInt(50);
        }
        nCoins = nc;
        if (gameMode == MODE_CARGO) nRamps = 0;
        if (gameMode == MODE_FREE) {
            lapLen = finishSeg;
            finishSeg = 1 << 29;
            for (int k = 0; k < 3; k++) milestones[k] = 1 << 29;
        }
    }

    static float laneCenter(int lane) { return -2f / 3f + lane * (2f / 3f); }

    int findSeg(float z) {
        int i = (int) Math.floor(z / SEG_L) % N;
        return i < 0 ? i + N : i;
    }

    float wrap(float z) {
        while (z >= trackLen) z -= trackLen;
        while (z < 0) z += trackLen;
        return z;
    }

    // ================= Người chơi =================
    float position, absPos, speed, playerX, playerY;
    float nitro = 0.5f;
    float timeLeft, score;
    int raceCoins, overtakes, nearMisses, crashes;
    float crashTimer, shake, msgTimer, countdown;
    String msg = "";
    float skyOffset;
    boolean steerL, steerR, braking, boosting;
    // đối thủ AI
    static final String[] RV_NAMES = {"Sói Đêm", "Rồng Lửa", "Cáo Bạc", "Hổ Vằn", "Bão Táp"};
    static final int[] RV_COLORS = {Color.rgb(30, 200, 120), Color.rgb(255, 120, 0), Color.rgb(190, 190, 205), Color.rgb(250, 220, 40), Color.rgb(230, 40, 160)};
    static final int MAX_RV = 5;
    static final float G = 3.2f;
    int nRv;
    float rvAggr;
    final float[] rvAbs = new float[MAX_RV], rvX = new float[MAX_RV], rvTX = new float[MAX_RV], rvSpeed = new float[MAX_RV],
            rvMax = new float[MAX_RV], rvAir = new float[MAX_RV], rvVy = new float[MAX_RV], rvAirT = new float[MAX_RV],
            rvAirDur = new float[MAX_RV], rvBoostT = new float[MAX_RV], rvSpin = new float[MAX_RV];
    final int[] rvTrick = new int[MAX_RV];
    int place = 1, takedowns, tricks;
    float bumpCool;
    // dốc nhảy
    final int[] ramps = new int[40];
    int nRamps;
    boolean airborne;
    float airH, airVy, airT, airDur, trickStart, trickAng;
    int trickType;
    boolean fancyDraw, noShadow;
    // drift
    boolean drifting;
    float driftTime, driftPts, driftAngle, driftDir;
    int drifts;
    static final int SMOKE = 48;
    final float[] smX = new float[SMOKE], smY = new float[SMOKE], smR = new float[SMOKE], smA = new float[SMOKE];
    int smNext;
    volatile float tilt;
    boolean hasTilt;
    boolean resultWin, resultNewStars, resultFinished;
    int resultStars, resultCoinsFromScore, resultFinishBonus, resultTotal;

    float pMaxSpeed() { return MAX_SPEED * (1 + 0.04f * upg[0] + CAR_SPD[carSel]) * (gameMode == MODE_CARGO ? 0.82f : 1f); }
    float pAccel() { return ACCEL * (1 + 0.12f * upg[1] + CAR_ACC[carSel]) * (gameMode == MODE_CARGO ? 0.7f : 1f); }
    float pNitroDrain() { return 0.30f * (1 - 0.1f * upg[2]); }
    float pNitroRegen() { return 0.02f * (1 + 0.25f * upg[2]); }
    float pCentrifugal() { return 0.32f * (1 - 0.1f * upg[3]); }

    static final int ST_MENU = 0, ST_MAPS = 1, ST_LEVELS = 2, ST_GARAGE = 3, ST_ACH = 4,
            ST_PLAY = 5, ST_PAUSE = 6, ST_RESULT = 7, ST_MODES = 8, ST_MODEMAP = 9;
    volatile int state = ST_MENU;
    int viewMap = 0;
    String toast = "";
    float toastTimer;

    // ================= Vẽ =================
    int W, H;
    Bitmap skyline;
    final Paint p = new Paint();
    final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    final Path path = new Path();
    final RectF rf = new RectF();
    final Random rnd = new Random();
    Shader skyShader;
    int fps, fpsCount;
    long fpsTime;

    // trời trên, trời dưới, sương, đất1, đất2, đường1, đường2, viền, nền dưới phông
    static final int[][] PAL = {
            {Color.rgb(5, 6, 20), Color.rgb(36, 22, 70), Color.rgb(30, 20, 58), Color.rgb(16, 20, 30), Color.rgb(12, 15, 24), Color.rgb(52, 52, 64), Color.rgb(46, 46, 58), Color.rgb(214, 40, 57), Color.rgb(14, 12, 30)},
            {Color.rgb(60, 30, 90), Color.rgb(255, 140, 70), Color.rgb(200, 110, 90), Color.rgb(214, 180, 120), Color.rgb(200, 166, 108), Color.rgb(90, 86, 92), Color.rgb(82, 78, 86), Color.rgb(30, 120, 200), Color.rgb(40, 70, 140)},
            {Color.rgb(90, 110, 140), Color.rgb(190, 200, 210), Color.rgb(175, 185, 195), Color.rgb(40, 90, 50), Color.rgb(34, 80, 44), Color.rgb(70, 72, 76), Color.rgb(64, 66, 70), Color.rgb(230, 230, 230), Color.rgb(85, 100, 115)},
            {Color.rgb(110, 50, 40), Color.rgb(255, 175, 90), Color.rgb(225, 160, 105), Color.rgb(214, 150, 80), Color.rgb(200, 136, 70), Color.rgb(96, 82, 74), Color.rgb(88, 75, 68), Color.rgb(200, 60, 30), Color.rgb(150, 80, 50)},
            {Color.rgb(110, 140, 185), Color.rgb(222, 232, 244), Color.rgb(212, 222, 234), Color.rgb(240, 244, 250), Color.rgb(226, 232, 242), Color.rgb(78, 82, 92), Color.rgb(72, 76, 86), Color.rgb(30, 90, 200), Color.rgb(170, 185, 205)},
    };

    // ================= Luồng =================
    Thread thread;
    volatile boolean running;
    final SurfaceHolder holder;
    Vibrator vib;
    final Object lock = new Object();

    public GameView(Context c) {
        super(c);
        holder = getHolder();
        holder.addCallback(this);
        setFocusable(true);
        prefs = c.getSharedPreferences("game", Context.MODE_PRIVATE);
        loadSave();
        vib = (Vibrator) c.getSystemService(Context.VIBRATOR_SERVICE);
        text.setTypeface(Typeface.DEFAULT_BOLD);
        text.setShadowLayer(3, 1, 1, Color.BLACK);
        setupLevel(0, 0);
    }

    // ================= Logic =================

    void startLevel(int map, int level) {
        gameMode = MODE_RACE;
        beginRace(map, level);
    }

    void startMode(int mode, int map) {
        gameMode = mode;
        beginRace(map, 2);
    }

    void beginRace(int map, int level) {
        synchronized (lock) {
            cargo = 1;
            bust = 0;
            policeT = 0;
            lapBase = 0;
            laps = 0;
            resultReason = "";
            setupLevel(map, level);
            prepareCarArts();
            position = 0;
            absPos = 0;
            speed = 0;
            playerX = 0;
            nitro = 0.5f;
            timeLeft = timeLimit;
            score = 0;
            raceCoins = 0;
            overtakes = 0;
            nearMisses = 0;
            crashes = 0;
            milestonesPassed = 0;
            crashTimer = 0;
            countdown = 3.2f;
            drifting = false;
            driftTime = driftPts = driftAngle = 0;
            drifts = 0;
            airborne = false;
            airH = airVy = trickAng = 0;
            trickType = 0;
            place = nRv + 1;
            takedowns = tricks = 0;
            bumpCool = 0;
            for (int q = 0; q < SMOKE; q++) smA[q] = 0;
            steerL = steerR = braking = boosting = false;
            state = ST_PLAY;
        }
    }

    void flash(String m) { msg = m; msgTimer = 1.6f; }
    void showToast(String m) { toast = m; toastTimer = 2.2f; }

    void audioTick() {
        boolean play = state == ST_PLAY;
        snd.engineVol = play ? (countdown > 0 ? 0.6f : 1f) : 0;
        float sp = speed / MAX_SPEED;
        float g = sp * 6;
        snd.rpm = countdown > 0 ? 0.15f : sp < 0.04f ? 0.12f : 0.3f + 0.55f * (g - (float) Math.floor(g)) + sp * 0.25f;
        snd.pitchMul = gameMode == MODE_CARGO ? 0.6f : 1f;
        snd.nitro = play && boosting && nitro > 0 && gameMode != MODE_CARGO && countdown <= 0;
        snd.drift = play && drifting;
        float sir = 0;
        if (play && police()) {
            float pz = absPos + PLAYER_Z;
            for (int k = 0; k < nRv; k++) sir = Math.max(sir, 1 - Math.abs(rvAbs[k] - pz) / (SEG_L * 40));
        }
        snd.siren = Math.max(0, sir) * 0.9f;
    }

    void update(float dt) {
        audioTick();
        if (msgTimer > 0) msgTimer -= dt;
        if (toastTimer > 0) toastTimer -= dt;
        if (state != ST_PLAY) {
            if (state != ST_PAUSE) {
                position = wrap(position + dt * MAX_SPEED * 0.3f);
                updateCars(dt);
            }
            return;
        }
        if (countdown > 0) {
            int before = (int) Math.ceil(countdown - 0.2f);
            countdown -= dt;
            int after = (int) Math.ceil(countdown - 0.2f);
            if (after != before && after > 0) snd.play(Sound.BEEP);
            if (countdown <= 0) {
                flash("XUẤT PHÁT!");
                snd.play(Sound.GO);
            }
            return;
        }
        int playerSeg = findSeg(position + PLAYER_Z);
        float maxS = pMaxSpeed();
        float speedPct = speed / MAX_SPEED;
        float dx = dt * 2 * Math.min(speedPct, 1f);

        float moved = dt * speed;
        int prevSeg = (int) ((absPos + PLAYER_Z) / SEG_L);
        position = wrap(position + moved);
        absPos += moved;
        int newSeg = (int) ((absPos + PLAYER_Z) / SEG_L);

        float steer = 0;
        if (useTilt && hasTilt) {
            steer = Math.max(-1f, Math.min(1f, tilt / 3.5f));
            if (Math.abs(steer) < 0.08f) steer = 0;
        }
        if (steerL) steer = -1;
        if (steerR) steer = 1;
        boolean wantDrift = gameMode != MODE_CARGO && !airborne && braking && steer != 0 && speed > MAX_SPEED * 0.5f && crashTimer <= 0;
        if (wantDrift) {
            if (!drifting) driftDir = Math.signum(steer);
            drifting = true;
            driftTime += dt;
            driftPts += dt * 260 * speedPct * (1 + Math.min(2f, driftTime));
            nitro = Math.min(1f, nitro + dt * 0.12f);
            spawnSmoke();
        } else if (drifting) endDrift(true);
        float target = drifting ? driftDir * 12f : steer * 3f;
        driftAngle += (target - driftAngle) * Math.min(1f, dt * 7f);

        playerX += dx * steer * (drifting ? 1.5f : airborne ? 0.3f : 1f);
        if (!airborne) playerX -= dx * Math.min(speedPct, 1.2f) * curve[playerSeg] * pCentrifugal() * (drifting ? 0.25f : 1f);

        boolean nitroOn = boosting && nitro > 0 && crashTimer <= 0 && gameMode != MODE_CARGO;
        if (nitroOn && !lastNitro) snd.play(Sound.WHOOSH, 0.7f);
        lastNitro = nitroOn;
        float acc = pAccel();
        if (airborne) { /* giữ nguyên tốc độ khi bay */ }
        else if (drifting) speed += BRAKE * 0.1f * dt;
        else if (braking) speed += BRAKE * dt;
        else if (nitroOn) speed += acc * 2.2f * dt;
        else if (speed < maxS) speed += acc * dt;
        else speed += DECEL * dt * 0.5f;
        if (nitroOn) nitro = Math.max(0, nitro - dt * pNitroDrain());
        else nitro = Math.min(1f, nitro + dt * pNitroRegen());
        if (gameMode == MODE_CARGO) {
            nitro = 0;
            if (Math.abs(playerX) > 1 && speed > OFFROAD_LIMIT) cargo -= dt * 0.05f;
        }

        if (!airborne && Math.abs(playerX) > 1 && speed > OFFROAD_LIMIT) speed += OFFROAD_DECEL * (1 - 0.08f * upg[3]) * dt;
        if (crashTimer > 0) {
            crashTimer -= dt;
            speed = Math.min(speed, MAX_SPEED * 0.4f);
        }
        playerX = Math.max(-2.5f, Math.min(2.5f, playerX));
        float cap = nitroOn ? maxS * 1.3f : Math.max(maxS, speed - acc * dt);
        speed = Math.max(0, Math.min(speed, Math.min(cap, maxS * 1.3f)));

        updateCars(dt);

        // dốc nhảy
        if (!airborne) {
            for (int r = 0; r < nRamps; r++) {
                int lip = ramps[r] + 4;
                if (prevSeg < lip && newSeg >= lip && speed > MAX_SPEED * 0.35f && Math.abs(playerX) < 1.05f) {
                    airborne = true;
                    airVy = 1.3f * Math.min(speed / MAX_SPEED, 1.4f);
                    airDur = 2 * airVy / G;
                    airT = 0;
                    airH = 0.001f;
                    trickStart = 0;
                    trickType = nitroOn ? 1 : steer != 0 ? 2 : 0;
                    if (drifting) endDrift(true);
                    if (trickType == 0) flash("BAY! NITRO: lộn • PHANH: xoay");
                    break;
                }
            }
        } else {
            airT += dt;
            if (trickType == 0 && airT < airDur * 0.45f && (boosting || braking)) {
                trickType = boosting ? 1 : 2;
                trickStart = airT;
            }
            if (trickType > 0) trickAng = Math.min(360f, (airT - trickStart) / ((airDur - trickStart) * 0.9f) * 360f);
            airH += airVy * dt;
            airVy -= G * dt;
            if (airH <= 0) {
                airborne = false;
                airH = 0;
                shake = 0.25f;
                snd.play(Sound.LAND, 0.8f);
                if (trickType > 0) {
                    tricks++;
                    int bonus = trickType == 1 ? 600 : 450;
                    score += bonus;
                    raceCoins += 8;
                    snd.play(Sound.TRICK);
                    nitro = Math.min(1f, nitro + 0.3f);
                    flash((trickType == 1 ? "LỘN VÒNG! +" : "XOAY 360! +") + bonus + "  +8 xu");
                } else {
                    score += 100;
                    flash("TIẾP ĐẤT +100");
                }
                trickType = 0;
                trickAng = 0;
                try { if (vib != null) vib.vibrate(40); } catch (Throwable ignored) { }
            }
        }

        updateRivals(dt, nitroOn);

        float pz = wrap(position + PLAYER_Z);
        for (int k = 0; k < nCars; k++) {
            float rel = carZ[k] - pz;
            if (rel > trackLen / 2) rel -= trackLen;
            if (rel < -trackLen / 2) rel += trackLen;
            float d = Math.abs(playerX - carOff[k]);
            if (!airborne && rel > -SEG_L * 0.6f && rel < SEG_L * 0.6f && d < CAR_W && crashTimer <= 0 && speed > carSpeed[k]) {
                speed = carSpeed[k] * 0.6f;
                crashTimer = 0.9f;
                shake = 0.5f;
                float back = SEG_L * 0.7f;
                position = wrap(carZ[k] - PLAYER_Z - back);
                absPos = Math.max(0, absPos - Math.max(0, rel + back));
                score = Math.max(0, score - 150);
                crashes++;
                snd.play(Sound.CRASH);
                if (drifting) endDrift(false);
                if (gameMode == MODE_CARGO) {
                    cargo -= 0.2f;
                    flash("VA CHẠM! Hàng hỏng -20%");
                } else flash("VA CHẠM! -150");
                if (police()) bust += 0.2f;
                try { if (vib != null) vib.vibrate(120); } catch (Throwable ignored) { }
                carPrevRel[k] = 1;
                continue;
            }
            if (carPrevRel[k] > 0 && carPrevRel[k] < SEG_L * 4 && rel <= 0 && rel > -SEG_L * 4) {
                overtakes++;
                if (d < CAR_W + 0.22f) {
                    nearMisses++;
                    score += 120;
                    raceCoins += 3;
                    nitro = Math.min(1f, nitro + 0.15f);
                    flash("SUÝT CHẠM! +120");
                } else {
                    score += 40;
                    raceCoins += 1;
                    nitro = Math.min(1f, nitro + 0.05f);
                }
            }
            carPrevRel[k] = rel;
        }

        int pAbs = (int) ((absPos + PLAYER_Z) / SEG_L);
        for (int k = 0; k < nCoins; k++) {
            if (coinTaken[k]) continue;
            int dseg = coinSeg[k] - pAbs;
            if (dseg > 1) break;
            if (dseg >= -1 && airH < 0.35f && Math.abs(playerX - coinOff[k]) < 0.25f) {
                coinTaken[k] = true;
                snd.play(coinIsNitro[k] ? Sound.WHOOSH : Sound.COIN, 0.6f);
                if (coinIsNitro[k]) {
                    nitro = 1f;
                    flash("ĐẦY NITRO!");
                } else {
                    raceCoins += 5;
                    score += 25;
                }
            }
        }

        if (gameMode == MODE_FREE && pAbs >= lapBase + lapLen) {
            lapBase += lapLen;
            laps++;
            for (int k = 0; k < nCoins; k++) { coinSeg[k] += lapLen; coinTaken[k] = false; }
            for (int r = 0; r < nRamps; r++) ramps[r] += lapLen;
            raceCoins += 50;
            flash("HẾT VÒNG " + laps + "! +50 xu");
        }
        if (police()) {
            float pzA = absPos + PLAYER_Z;
            boolean near = false;
            for (int k = 0; k < nRv; k++) {
                if (rvSpin[k] <= 0 && Math.abs(rvAbs[k] - pzA) < SEG_L * 1.8f && Math.abs(rvX[k] - playerX) < 0.8f && Math.abs(rvAir[k] - airH) < 0.3f) near = true;
            }
            policeT += dt;
            if (near) bust += dt * (speed < MAX_SPEED * 0.45f ? 0.55f : 0.16f);
            else bust = Math.max(Math.min(0.6f, policeT * 0.005f), bust - dt * 0.05f);
            if (bust >= 1) {
                bust = 1;
                resultReason = "BỊ BẮT!";
                finishRace(false);
                return;
            }
        }
        if (gameMode == MODE_CARGO && cargo <= 0) {
            cargo = 0;
            resultReason = "HÀNG VỠ HẾT!";
            finishRace(false);
            return;
        }
        if (milestonesPassed < 3 && pAbs >= milestones[milestonesPassed]) {
            milestonesPassed++;
            raceCoins += 20;
            snd.play(Sound.TRICK, 0.7f);
            score += 300;
            float bonus = 4 - curLevel * 0.5f;
            timeLeft += bonus;
            flash("MỐC " + milestonesPassed + "/3  +20 xu  +" + (int) bonus + "s");
        }

        for (int q = 0; q < SMOKE; q++) {
            if (smA[q] <= 0) continue;
            smA[q] -= dt * 1.4f;
            smR[q] += dt * W * 0.06f;
            smY[q] -= dt * H * 0.05f;
            smX[q] -= driftDir * dt * W * 0.05f;
        }
        score += moved / 100f * (nitroOn ? 1.5f : 1f);
        if (gameMode == MODE_RACE || gameMode == MODE_CARGO) timeLeft -= dt;
        if (shake > 0) shake -= dt;
        skyOffset += curve[playerSeg] * speedPct * dt * 0.05f;

        if (bumpCool > 0) bumpCool -= dt;
        if (pAbs >= finishSeg) finishRace(true);
        else if (timeLeft <= 0 && (gameMode == MODE_RACE || gameMode == MODE_CARGO)) {
            timeLeft = 0;
            resultReason = gameMode == MODE_CARGO ? "TRỄ GIỜ GIAO HÀNG" : "HẾT GIỜ";
            finishRace(false);
        }
    }

    void finishRace(boolean win) {
        if (gameMode != MODE_RACE) {
            if (drifting) endDrift(true);
            resultFinished = win;
            resultWin = win;
            steerL = steerR = braking = boosting = false;
            resultStars = 0;
            resultNewStars = false;
            resultCoinsFromScore = (int) (score / 20);
            int base = 0;
            if (gameMode == MODE_CARGO && win) base = (int) ((350 + curMap * 150) * cargo) + (int) Math.max(0, timeLeft) * 3;
            else if (police() && win) base = (int) (300 * (1 + curMap * 0.4f)) + takedowns * 80;
            resultFinishBonus = base;
            resultTotal = raceCoins + resultCoinsFromScore + base;
            coins += resultTotal;
            statOvertakes += overtakes;
            statNearMiss += nearMisses;
            statCoins += raceCoins;
            statKm += absPos / 100000f;
            save();
            state = ST_RESULT;
            snd.play(resultWin || gameMode == MODE_FREE ? Sound.WIN : Sound.FAIL);
            return;
        }
        if (drifting) endDrift(true);
        resultFinished = win;
        win = win && place <= 3;
        resultWin = win;
        steerL = steerR = braking = boosting = false;
        resultStars = !win ? 0 : place == 1 ? 3 : place == 2 ? 2 : 1;
        resultCoinsFromScore = (int) (score / 20);
        resultFinishBonus = !win ? 0 : (int) ((place == 1 ? 300 : place == 2 ? 160 : 90) * (1 + curMap * 0.5f)) + curLevel * 25;
        resultTotal = raceCoins + resultCoinsFromScore + resultFinishBonus;
        resultNewStars = resultStars > stars[curMap][curLevel];
        if (resultNewStars) stars[curMap][curLevel] = resultStars;
        coins += resultTotal;
        statOvertakes += overtakes;
        statNearMiss += nearMisses;
        statCoins += raceCoins;
        statKm += absPos / 100000f;
        save();
        state = ST_RESULT;
        snd.play(resultWin ? Sound.WIN : Sound.FAIL);
    }

    void updateRivals(float dt, boolean nitroOn) {
        float pzAbs = absPos + PLAYER_Z;
        int ahead = 0;
        for (int k = 0; k < nRv; k++) {
            if (rvSpin[k] > 0) rvSpin[k] -= dt;
            float target = rvMax[k];
            float gap = rvAbs[k] - pzAbs;
            if (police()) {
                if (gap > SEG_L * 2) target = Math.min(target, Math.max(speed * 0.7f, MAX_SPEED * 0.25f));
                else if (gap < -SEG_L * 25) target *= 1.35f;
                else if (gap < -SEG_L * 3) target *= 1.15f;
            } else if (gap > SEG_L * 70) target *= 0.94f;            // chờ người chơi một chút
            else if (gap < -SEG_L * 8) target *= 1.10f + rvAggr * 0.15f + Math.min(0.25f, -gap / (SEG_L * 400));  // đuổi theo
            if (gap < 0 && gap > -SEG_L * 30 && rvBoostT[k] < -1.5f && rnd.nextFloat() < dt * (0.6f + rvAggr)) rvBoostT[k] = 1.5f;  // nitro đuổi
            int seg = findSeg(rvAbs[k]);
            target *= 1 - Math.min(0.12f, Math.abs(curve[seg]) * 0.015f);
            rvBoostT[k] -= dt;
            if (rvBoostT[k] < -3 && rnd.nextFloat() < dt * (0.15f + rvAggr * 0.4f)) rvBoostT[k] = 1.2f + rnd.nextFloat();
            if (rvBoostT[k] > 0) target *= 1.3f;
            if (rvSpin[k] > 0) target *= 0.3f;
            if (rvAbs[k] / SEG_L > finishSeg + 5) target *= 0.6f;
            if (police() && nitroOn && gap < 0) target *= 1.25f;
            if (rvSpeed[k] < target) rvSpeed[k] = Math.min(target, rvSpeed[k] + ACCEL * (rvBoostT[k] > 0 ? 2f : 1f) * dt);
            else rvSpeed[k] = Math.max(target, rvSpeed[k] + DECEL * 1.5f * dt);
            int prev = (int) (rvAbs[k] / SEG_L);
            rvAbs[k] += rvSpeed[k] * dt;
            int now = (int) (rvAbs[k] / SEG_L);
            // nhảy dốc
            if (rvAir[k] <= 0) {
                for (int r = 0; r < nRamps; r++) {
                    int lip = ramps[r] + 4;
                    if (prev < lip && now >= lip && rvSpeed[k] > MAX_SPEED * 0.35f) {
                        rvVy[k] = 1.3f * Math.min(rvSpeed[k] / MAX_SPEED, 1.4f);
                        rvAirDur[k] = 2 * rvVy[k] / G;
                        rvAirT[k] = 0;
                        rvAir[k] = 0.001f;
                        float t = rnd.nextFloat();
                        rvTrick[k] = t < 0.25f + rvAggr * 0.2f ? 1 : t < 0.5f + rvAggr * 0.2f ? 2 : 0;
                        break;
                    }
                }
            } else {
                rvAirT[k] += dt;
                rvAir[k] += rvVy[k] * dt;
                rvVy[k] -= G * dt;
                if (rvAir[k] <= 0) { rvAir[k] = 0; rvTrick[k] = 0; }
            }
            // né xe cản: đổi làn
            if (rvAir[k] <= 0) {
                float rz = wrap(rvAbs[k]);
                for (int j = 0; j < nCars; j++) {
                    float rel = carZ[j] - rz;
                    if (rel > trackLen / 2) rel -= trackLen;
                    if (rel < -trackLen / 2) rel += trackLen;
                    if (rel > -SEG_L * 0.5f && rel < SEG_L * 0.5f && Math.abs(carOff[j] - rvX[k]) < CAR_W) {
                        rvSpeed[k] = Math.min(rvSpeed[k], carSpeed[j] * 0.8f);  // đối thủ cũng có thể đâm
                    }
                    if (rel > 0 && rel < SEG_L * 7 && Math.abs(carOff[j] - rvTX[k]) < 0.4f && carSpeed[j] < rvSpeed[k]) {
                        float best = rvTX[k], bestD = 99;
                        for (int ln = 0; ln < LANES; ln++) {
                            float lc = laneCenter(ln);
                            boolean blocked = false;
                            for (int q = 0; q < nCars && !blocked; q++) {
                                float rq = carZ[q] - rz;
                                if (rq > trackLen / 2) rq -= trackLen;
                                if (rq < -trackLen / 2) rq += trackLen;
                                if (rq > -SEG_L && rq < SEG_L * 8 && Math.abs(carOff[q] - lc) < 0.4f) blocked = true;
                            }
                            float dd = Math.abs(lc - rvX[k]);
                            if (!blocked && dd < bestD) { bestD = dd; best = lc; }
                        }
                        if (bestD < 99) rvTX[k] = best;
                        else rvSpeed[k] = Math.max(carSpeed[j], rvSpeed[k] - MAX_SPEED * 0.6f * dt);
                        break;
                    }
                }
            }
            // ép người chơi
            float dzp = rvAbs[k] - pzAbs;
            if (Math.abs(dzp) < SEG_L * 2 && rnd.nextFloat() < dt * rvAggr * 1.5f) rvTX[k] = Math.max(-0.8f, Math.min(0.8f, playerX));
            if (police() && Math.abs(dzp) < SEG_L * 5 && rvSpin[k] <= 0) rvTX[k] = Math.max(-0.9f, Math.min(0.9f, playerX));
            float mv = dt * (police() ? 1.6f : 1.3f);
            rvX[k] += Math.max(-mv, Math.min(mv, rvTX[k] - rvX[k]));
            // va chạm với người chơi
            float dxp = rvX[k] - playerX;
            boolean sameLevel = Math.abs(rvAir[k] - airH) < 0.25f;
            if (sameLevel && bumpCool <= 0 && Math.abs(dzp) < SEG_L * 0.7f && Math.abs(dxp) < CAR_W * 1.05f) {
                bumpCool = 0.4f;
                snd.play(Sound.BUMP, 0.8f);
                shake = 0.3f;
                try { if (vib != null) vib.vibrate(60); } catch (Throwable ignored) { }
                if (Math.abs(dzp) < SEG_L * 0.35f) {
                    float push = dxp >= 0 ? 1 : -1;
                    playerX -= push * 0.22f;
                    rvX[k] += push * 0.22f;
                    rvTX[k] = Math.max(-0.8f, Math.min(0.8f, rvX[k]));
                    score += 30;
                    flash("VA QUỆT " + rvName(k) + "!");
                    if (police()) bust += 0.12f;
                } else if (dzp > 0) {
                    if (nitroOn && speed > rvSpeed[k] * 1.1f) {
                        rvSpin[k] = 1.6f;
                        rvSpeed[k] *= 0.4f;
                        takedowns++;
                        snd.play(Sound.CRASH, 0.8f);
                        score += 400;
                        raceCoins += 10;
                        nitro = Math.min(1f, nitro + 0.25f);
                        flash("HẠ GỤC " + rvName(k) + "! +400");
                    } else {
                        speed = Math.min(speed, rvSpeed[k] * 0.85f);
                        flash("ĐÂM ĐUÔI!");
                    }
                } else {
                    rvSpeed[k] = Math.min(rvSpeed[k], speed * 0.85f);
                    speed = Math.min(speed * 1.05f, pMaxSpeed() * 1.3f);
                    flash(rvName(k) + " TÔNG ĐUÔI BẠN!");
                    if (police()) bust += 0.15f;
                }
            }
            if (rvAbs[k] > pzAbs) ahead++;
        }
        place = ahead + 1;
    }

    void spawnSmoke() {
        float cw = W * 0.30f, cx = W / 2f + driftAngle * W * 0.002f, by = H - H * 0.03f;
        for (int s = -1; s <= 1; s += 2) {
            int q = smNext;
            smNext = (smNext + 1) % SMOKE;
            smX[q] = cx + s * cw * 0.4f + (rnd.nextFloat() - 0.5f) * cw * 0.1f;
            smY[q] = by - cw * 0.03f;
            smR[q] = cw * 0.05f;
            smA[q] = 0.8f;
        }
    }

    void endDrift(boolean reward) {
        if (reward && driftTime > 0.4f) {
            int bonus = (int) driftPts;
            score += bonus;
            int coinsB = Math.max(1, bonus / 60);
            raceCoins += coinsB;
            drifts++;
            flash("DRIFT +" + bonus + "  +" + coinsB + " xu");
        }
        drifting = false;
        driftTime = 0;
        driftPts = 0;
    }

    void updateCars(float dt) {
        for (int k = 0; k < nCars; k++) carZ[k] = wrap(carZ[k] + dt * carSpeed[k]);
    }

    // ================= Vẽ đường =================

    void project(int i, float camX, float camY, float camZ, float x, float dx) {
        float cz1 = i * SEG_L - camZ;
        float cz2 = (i + 1) * SEG_L - camZ;
        float s1 = CAM_DEPTH / cz1, s2 = CAM_DEPTH / cz2;
        float hw = W / 2f, hh = H / 2f;
        sx1[i] = hw + s1 * (x - camX) * hw;
        sy1[i] = hh - s1 * (y1[i] - camY) * hh;
        sw1[i] = s1 * ROAD_W * hw;
        sx2[i] = hw + s2 * (x + dx - camX) * hw;
        sy2[i] = hh - s2 * (y2[i] - camY) * hh;
        sw2[i] = s2 * ROAD_W * hw;
        visible[i] = cz1 > CAM_DEPTH;
        front[i] = visible[i];
    }

    static int mix(int a, int b, float t) {
        if (t <= 0) return a;
        if (t >= 1) return b;
        return Color.rgb((int) (Color.red(a) + (Color.red(b) - Color.red(a)) * t),
                (int) (Color.green(a) + (Color.green(b) - Color.green(a)) * t),
                (int) (Color.blue(a) + (Color.blue(b) - Color.blue(a)) * t));
    }

    void poly(Canvas c, float x1, float y1_, float x2, float y2_, float x3, float y3, float x4, float y4, int color) {
        path.reset();
        path.moveTo(x1, y1_);
        path.lineTo(x2, y2_);
        path.lineTo(x3, y3 - 1.5f);
        path.lineTo(x4, y4 - 1.5f);
        path.close();
        p.setColor(color);
        c.drawPath(path, p);
    }

    void buildBackground() {
        int[] pal = PAL[builtMap];
        skyShader = new LinearGradient(0, 0, 0, H * 0.6f, pal[0], pal[1], Shader.TileMode.CLAMP);
        int bw = W * 2, bh = (int) (H * 0.32f);
        skyline = Bitmap.createBitmap(bw, bh, Bitmap.Config.ARGB_4444);
        Canvas c = new Canvas(skyline);
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Random r = new Random(7 + builtMap);
        if (builtMap == 0) {
            for (int layer = 0; layer < 2; layer++) {
                int x = 0;
                int base = layer == 0 ? Color.rgb(28, 22, 52) : Color.rgb(14, 12, 30);
                while (x < bw) {
                    int w = (int) (W * (0.04f + r.nextFloat() * 0.07f));
                    int h = (int) (bh * (layer == 0 ? 0.45f + r.nextFloat() * 0.55f : 0.25f + r.nextFloat() * 0.5f));
                    q.setColor(base);
                    c.drawRect(x, bh - h, Math.min(bw, x + w), bh, q);
                    if (layer == 1) {
                        for (int wy = bh - h + 4; wy < bh - 4; wy += 7)
                            for (int wx = x + 3; wx < x + w - 4; wx += 6)
                                if (r.nextFloat() < 0.35f) {
                                    q.setColor(r.nextFloat() < 0.7f ? Color.rgb(255, 214, 120) : Color.rgb(120, 220, 255));
                                    c.drawRect(wx, wy, wx + 3, wy + 3, q);
                                }
                    }
                    x += w + (layer == 0 ? 0 : (int) (r.nextFloat() * W * 0.02f));
                }
            }
        } else if (builtMap == 1) {
            q.setColor(Color.argb(230, 255, 220, 120));
            c.drawCircle(bw * 0.3f, bh * 0.75f, bh * 0.35f, q);
            c.drawCircle(bw * 0.8f, bh * 0.75f, bh * 0.35f, q);
            q.setColor(Color.rgb(120, 60, 110));
            RectF o = new RectF();
            for (int k = 0; k < 6; k++) {
                float cx = r.nextFloat() * bw, w = W * (0.1f + r.nextFloat() * 0.2f);
                o.set(cx - w, bh * 0.7f, cx + w, bh * 1.3f);
                c.drawOval(o, q);
            }
            q.setColor(Color.rgb(40, 70, 140));
            c.drawRect(0, bh * 0.85f, bw, bh, q);
            q.setColor(Color.argb(150, 255, 200, 140));
            for (int k = 0; k < 40; k++) {
                float x = r.nextFloat() * bw, y = bh * (0.87f + r.nextFloat() * 0.12f);
                c.drawRect(x, y, x + W * 0.03f, y + 2, q);
            }
        } else if (builtMap == 3) {
            q.setColor(Color.argb(240, 255, 230, 150));
            c.drawCircle(bw * 0.25f, bh * 0.45f, bh * 0.22f, q);
            c.drawCircle(bw * 0.75f, bh * 0.45f, bh * 0.22f, q);
            for (int layer = 0; layer < 2; layer++) {
                float x = 0;
                while (x < bw) {
                    float w = W * (0.08f + r.nextFloat() * 0.18f);
                    float top = bh * (layer == 0 ? 0.3f + r.nextFloat() * 0.3f : 0.55f + r.nextFloat() * 0.25f);
                    if (r.nextFloat() < 0.55f) {
                        Path m = new Path();
                        m.moveTo(x, bh);
                        m.lineTo(x + w * 0.12f, top);
                        m.lineTo(x + w * 0.88f, top);
                        m.lineTo(x + w, bh);
                        m.close();
                        q.setColor(layer == 0 ? Color.rgb(190, 100, 60) : Color.rgb(150, 75, 45));
                        c.drawPath(m, q);
                        q.setColor(layer == 0 ? Color.rgb(215, 125, 75) : Color.rgb(170, 90, 55));
                        c.drawRect(x + w * 0.12f, top, x + w * 0.88f, top + bh * 0.04f, q);
                    }
                    x += w * (0.7f + r.nextFloat() * 0.8f);
                }
            }
        } else {
            boolean snow = builtMap == 4;
            for (int layer = 0; layer < 2; layer++) {
                q.setColor(snow ? (layer == 0 ? Color.rgb(150, 170, 200) : Color.rgb(110, 130, 165)) : layer == 0 ? Color.rgb(130, 145, 165) : Color.rgb(85, 100, 115));
                Path m = new Path();
                m.moveTo(0, bh);
                float x = 0;
                while (x < bw) {
                    float peak = bh * (layer == 0 ? 0.05f + r.nextFloat() * 0.35f : 0.35f + r.nextFloat() * 0.35f);
                    float w = W * (0.12f + r.nextFloat() * 0.15f);
                    m.lineTo(x + w / 2, peak);
                    m.lineTo(x + w, bh * (layer == 0 ? 0.5f : 0.75f));
                    x += w;
                }
                m.lineTo(bw, bh);
                m.close();
                c.drawPath(m, q);
                if (snow) {
                    // tuyết phủ đỉnh
                    c.save();
                    c.clipPath(m);
                    q.setColor(Color.rgb(245, 248, 255));
                    c.drawRect(0, 0, bw, bh * (layer == 0 ? 0.3f : 0.5f), q);
                    c.restore();
                }
            }
        }
    }

    // ================= Vẽ khung hình =================

    void render(Canvas c) {
        if (skyline == null || skyline.getWidth() != W * 2) buildBackground();
        int[] pal = PAL[builtMap];
        btnCount = 0;
        float sh = shake > 0 ? (rnd.nextFloat() - 0.5f) * 14 * shake : 0;
        c.drawColor(pal[0]);
        c.save();
        c.translate(sh, sh * 0.5f);
        boolean inCar = cockpit && (state == ST_PLAY || state == ST_PAUSE);
        inCarView = inCar;
        if (inCar && trickType == 1) {
            c.rotate((float) Math.sin(Math.toRadians(trickAng / 2)) * 35f, W / 2f, H / 2f);
            c.scale(1.25f, 1.25f, W / 2f, H / 2f);
        }

        p.setColor(Color.BLACK);
        p.setShader(skyShader);
        c.drawRect(-20, -20, W + 20, H, p);
        p.setShader(null);
        int bw = skyline.getWidth();
        int off = (int) ((skyOffset * W) % bw);
        if (off < 0) off += bw;
        float skyY = H * 0.5f - skyline.getHeight() + (-playerY * 0.00004f * H);
        c.drawBitmap(skyline, -off, skyY, null);
        c.drawBitmap(skyline, bw - off, skyY, null);
        p.setColor(pal[8]);
        c.drawRect(-20, skyY + skyline.getHeight() - 1, W + 20, H + 20, p);

        float camOff = inCar ? PLAYER_Z * 0.92f : 0;
        float camPos = wrap(position + camOff);
        int base = findSeg(camPos);
        float basePct = (camPos % SEG_L) / SEG_L;
        int pSeg = findSeg(position + PLAYER_Z);
        float pPct = ((position + PLAYER_Z) % SEG_L) / SEG_L;
        playerY = y1[pSeg] + (y2[pSeg] - y1[pSeg]) * pPct;
        int baseAbs = (int) ((absPos + camOff) / SEG_L);
        boolean racing = state == ST_PLAY || state == ST_PAUSE || state == ST_RESULT;
        float maxy = H;
        float x = 0, dx = -(curve[base] * basePct);
        int drawN = inCar ? DRAW * 3 / 4 : DRAW;
        for (int n = 0; n < drawN; n++) {
            int i = (base + n) % N;
            boolean looped = i < base;
            project(i, playerX * ROAD_W, playerY + (inCar ? CAM_H * (gameMode == MODE_CARGO ? 0.62f : 0.42f) : CAM_H) + airH * CAM_H * 0.5f, camPos - (looped ? trackLen : 0), x, dx);
            x += dx;
            dx += curve[i];
            clip[i] = maxy;
            if (!visible[i] || sy2[i] >= sy1[i] || sy2[i] >= maxy) { visible[i] = false; continue; }
            float fog = (float) n / DRAW;
            fog = fog * fog;
            boolean alt = (i / RUMBLE_L) % 2 == 0;
            p.setColor(mix(alt ? pal[3] : pal[4], pal[2], fog));
            c.drawRect(-20, sy2[i] - 1.5f, W + 20, sy1[i], p);
            float r1 = sw1[i] / 7f, r2 = sw2[i] / 7f;
            int rumble = mix(alt ? Color.rgb(235, 235, 240) : pal[7], pal[2], fog);
            poly(c, sx1[i] - sw1[i] - r1, sy1[i], sx1[i] - sw1[i], sy1[i], sx2[i] - sw2[i], sy2[i], sx2[i] - sw2[i] - r2, sy2[i], rumble);
            poly(c, sx1[i] + sw1[i] + r1, sy1[i], sx1[i] + sw1[i], sy1[i], sx2[i] + sw2[i], sy2[i], sx2[i] + sw2[i] + r2, sy2[i], rumble);
            int absSeg = baseAbs + n;
            boolean finish = racing && (absSeg == finishSeg || absSeg == finishSeg + 1);
            boolean mile = racing && (absSeg == milestones[0] || absSeg == milestones[1] || absSeg == milestones[2]);
            int road = mix(alt ? pal[5] : pal[6], pal[2], fog);
            poly(c, sx1[i] - sw1[i], sy1[i], sx1[i] + sw1[i], sy1[i], sx2[i] + sw2[i], sy2[i], sx2[i] - sw2[i], sy2[i], road);
            if (finish) {
                int cells = 8;
                for (int k = 0; k < cells; k++) {
                    float a1 = sx1[i] - sw1[i] + 2 * sw1[i] * k / cells, b1 = sx1[i] - sw1[i] + 2 * sw1[i] * (k + 1) / cells;
                    float a2 = sx2[i] - sw2[i] + 2 * sw2[i] * k / cells, b2 = sx2[i] - sw2[i] + 2 * sw2[i] * (k + 1) / cells;
                    boolean white = (k + absSeg) % 2 == 0;
                    poly(c, a1, sy1[i], b1, sy1[i], b2, sy2[i], a2, sy2[i], white ? Color.WHITE : Color.BLACK);
                }
            } else if (mile) {
                poly(c, sx1[i] - sw1[i], sy1[i], sx1[i] + sw1[i], sy1[i], sx2[i] + sw2[i], sy2[i], sx2[i] - sw2[i], sy2[i], mix(Color.rgb(255, 210, 0), pal[2], fog));
            } else if (alt) {
                int lane = mix(Color.rgb(250, 250, 250), pal[2], fog);
                float l1 = sw1[i] / 40f, l2 = sw2[i] / 40f;
                float lw1 = sw1[i] * 2 / LANES, lw2 = sw2[i] * 2 / LANES;
                float lx1 = sx1[i] - sw1[i] + lw1, lx2 = sx2[i] - sw2[i] + lw2;
                for (int ln = 1; ln < LANES; ln++) {
                    poly(c, lx1 - l1 / 2, sy1[i], lx1 + l1 / 2, sy1[i], lx2 + l2 / 2, sy2[i], lx2 - l2 / 2, sy2[i], lane);
                    lx1 += lw1;
                    lx2 += lw2;
                }
            }
            maxy = sy2[i];
        }

        int coinStart = 0;
        while (coinStart < nCoins && coinSeg[coinStart] < baseAbs) coinStart++;
        for (int n = drawN - 1; n > 0; n--) {
            int i = (base + n) % N;
            if (!front[i]) continue;
            float fog = (float) n / DRAW;
            if (i % (builtMap == 1 || builtMap == 3 ? 18 : 12) == 0) {
                drawProp(c, sx1[i] - sw1[i] * 1.3f, sy1[i], sw1[i], clip[i], fog);
                drawProp(c, sx1[i] + sw1[i] * 1.3f, sy1[i], sw1[i], clip[i], fog);
            }
            int absSeg = baseAbs + n;
            if (racing) {
                if (absSeg == finishSeg) drawGate(c, i, clip[i], "ĐÍCH", Color.WHITE);
                for (int m = 0; m < 3; m++) if (absSeg == milestones[m]) drawGate(c, i, clip[i], "MỐC " + (m + 1), Color.rgb(255, 196, 0));
                for (int k = coinStart; k < nCoins && coinSeg[k] <= absSeg; k++) {
                    if (coinSeg[k] != absSeg || coinTaken[k]) continue;
                    drawCoin(c, sx1[i] + sw1[i] * coinOff[k], sy1[i], sw1[i], clip[i], coinIsNitro[k]);
                }
            }
            if (racing) {
                for (int r = 0; r < nRamps; r++) {
                    if (absSeg >= ramps[r] && absSeg < ramps[r] + 4 && !(inCar && n < 4)) drawRamp(c, i, absSeg - ramps[r], fog);
                }
                for (int k = 0; k < nRv; k++) {
                    if ((int) (rvAbs[k] / SEG_L) - baseAbs != n) continue;
                    float pct = (rvAbs[k] % SEG_L) / SEG_L;
                    float cs = sw1[i] + (sw2[i] - sw1[i]) * pct;
                    if (cs < 2) continue;
                    float cx = sx1[i] + (sx2[i] - sx1[i]) * pct + cs * rvX[k];
                    float cy = sy1[i] + (sy2[i] - sy1[i]) * pct;
                    float cw = cs * CAR_W;
                    if (inCar && (n < 2 || cw > W * 0.55f)) continue;
                    float lift = rvAir[k] * cw * 0.9f;
                    if (lift > 0) {
                        p.setColor(Color.argb(90, 0, 0, 0));
                        rf.set(cx - cw * 0.5f, cy - cw * 0.04f, cx + cw * 0.5f, cy + cw * 0.04f);
                        c.drawOval(rf, p);
                    }
                    c.save();
                    float ang = 0;
                    if (rvTrick[k] > 0 && rvAirDur[k] > 0) ang = Math.min(360f, rvAirT[k] / (rvAirDur[k] * 0.9f) * 360f);
                    if (rvSpin[k] > 0) c.rotate(rvSpin[k] * 400f, cx, cy - lift - cw * 0.3f);
                    else if (rvTrick[k] == 1) c.rotate(ang, cx, cy - lift - cw * 0.3f);
                    else if (rvTrick[k] == 2) c.scale((float) Math.cos(Math.toRadians(ang)), 1f, cx, cy);
                    fancyDraw = true;
                    noShadow = lift > 0;
                    drawCar(c, cx, cy - lift, cw, rvColor(k), false, 0, clip[i], fog, police() ? 4 : 2 + (k % 2), 0);
                    fancyDraw = false;
                    noShadow = false;
                    if (police() && cw > 12) {
                        c.clipRect(-50, -50, W + 50, clip[i]);
                        float ch = cw * 0.55f;
                        float lt = cy - lift - ch * 0.99f - ch * 0.075f;
                        boolean ph = (System.currentTimeMillis() / 140) % 2 == 0;
                        float lx0 = ph ? cx - cw * 0.2f : cx + cw * 0.01f;
                        p.setColor(ph ? Color.rgb(255, 50, 50) : Color.rgb(70, 130, 255));
                        c.drawRect(lx0, lt, lx0 + cw * 0.19f, lt + ch * 0.055f, p);
                        p.setColor(ph ? Color.argb(80, 255, 30, 30) : Color.argb(80, 40, 100, 255));
                        c.drawCircle(lx0 + cw * 0.095f, lt + ch * 0.03f, cw * 0.25f, p);
                    }
                    c.restore();
                    if (cw > 30 && n >= 5 && !(state == ST_PLAY && countdown > 0)) label(c, rvName(k), cx, cy - lift - cw * 0.62f, Math.min(H * 0.04f, Math.max(10, cw * 0.11f)), rvColor(k), Paint.Align.CENTER);
                }
            }
            for (int k = 0; k < nCars; k++) {
                if (findSeg(carZ[k]) != i) continue;
                float pct = (carZ[k] % SEG_L) / SEG_L;
                float cs = sw1[i] + (sw2[i] - sw1[i]) * pct;
                if (cs < 2) continue;
                float cx = sx1[i] + (sx2[i] - sx1[i]) * pct + cs * carOff[k];
                float cy = sy1[i] + (sy2[i] - sy1[i]) * pct;
                if (inCar && (n < 2 || cs * CAR_W > W * 0.55f)) continue;
                drawCar(c, cx, cy, cs * CAR_W * (carType[k] == 2 ? 1.1f : 1f), carColor[k], false, 0, clip[i], fog, 0, carType[k]);
            }
        }

        if ((state == ST_PLAY || state == ST_PAUSE) && !inCar) {
            float bounce = speed > 0 ? rnd.nextFloat() * 2f * (speed / MAX_SPEED) : 0;
            float steerDir = (steerL ? -1 : 0) + (steerR ? 1 : 0);
            if (useTilt && !steerL && !steerR) steerDir = Math.max(-1, Math.min(1, tilt / 3.5f));
            float pcx = W / 2f + driftAngle * W * 0.0015f, pby = H - H * 0.03f - bounce;
            float lift = airH * W * 0.3f * 0.9f;
            if (lift > 0) {
                p.setColor(Color.argb(110, 0, 0, 0));
                float sw = W * 0.15f * Math.max(0.5f, 1 - airH);
                rf.set(pcx - sw, pby - W * 0.012f, pcx + sw, pby + W * 0.012f);
                c.drawOval(rf, p);
            }
            c.save();
            if (trickType == 1) c.rotate(trickAng, pcx, pby - lift - W * 0.08f);
            else if (trickType == 2) c.scale((float) Math.cos(Math.toRadians(trickAng)), 1f, pcx, pby);
            else c.rotate(driftAngle, pcx, pby - W * 0.08f);
            noShadow = lift > 0;
            if (gameMode == MODE_CARGO) drawCar(c, pcx, pby - lift, W * 0.27f, TRUCK_COLOR, true, steerDir, H, 0, 0, 2);
            else drawCar(c, pcx, pby - lift, W * 0.30f, CAR_COLOR[carSel], true, steerDir, H, 0, carSel, 0);
            noShadow = false;
            c.restore();
            for (int q = 0; q < SMOKE; q++) {
                if (smA[q] <= 0) continue;
                p.setColor(Color.argb((int) (smA[q] * 150), 215, 215, 220));
                c.drawCircle(smX[q], smY[q], smR[q], p);
            }
        }
        c.restore();

        if (state == ST_PLAY && boosting && nitro > 0 && countdown <= 0) {
            p.setColor(Color.argb(120, 200, 240, 255));
            p.setStrokeWidth(2);
            for (int k = 0; k < 14; k++) {
                float a = rnd.nextFloat() * 6.283f;
                float r0 = W * (0.25f + rnd.nextFloat() * 0.2f);
                float cx = W / 2f, cy = H * 0.45f;
                c.drawLine(cx + (float) Math.cos(a) * r0, cy + (float) Math.sin(a) * r0 * 0.6f,
                        cx + (float) Math.cos(a) * r0 * 1.6f, cy + (float) Math.sin(a) * r0 * 0.96f, p);
            }
        }

        if (inCar) drawCockpit(c);
        switch (state) {
            case ST_PLAY: drawHud(c); break;
            case ST_PAUSE: drawHud(c); drawPause(c); break;
            case ST_MENU: drawMenu(c); break;
            case ST_MAPS: drawMaps(c); break;
            case ST_LEVELS: drawLevels(c); break;
            case ST_GARAGE: drawGarage(c); break;
            case ST_ACH: drawAch(c); break;
            case ST_RESULT: drawResult(c); break;
            case ST_MODES: drawModes(c); break;
            case ST_MODEMAP: drawModeMap(c); break;
        }
        if (toastTimer > 0) {
            text.setTextAlign(Paint.Align.CENTER);
            text.setTextSize(H * 0.05f);
            float tw = text.measureText(toast) + W * 0.04f;
            p.setColor(Color.argb(230, 20, 20, 30));
            rf.set(W / 2f - tw / 2, H * 0.86f, W / 2f + tw / 2, H * 0.95f);
            c.drawRoundRect(rf, 10, 10, p);
            text.setColor(Color.WHITE);
            c.drawText(toast, W / 2f, H * 0.925f, text);
        }
        label(c, fps + " fps", W * 0.01f, H - H * 0.01f, H * 0.03f, Color.argb(140, 255, 255, 255), Paint.Align.LEFT);
    }

    void drawProp(Canvas c, float x, float y, float scale, float clipY, float fog) {
        float h = scale * 1.6f;
        if (y - h > clipY || scale < 1) return;
        c.save();
        c.clipRect(-50, -50, W + 50, clipY);
        int fogCol = PAL[builtMap][2];
        if (builtMap == 0) {
            float w = Math.max(1, scale * 0.04f);
            p.setColor(mix(Color.rgb(70, 70, 90), fogCol, fog));
            c.drawRect(x - w / 2, y - h, x + w / 2, y, p);
            p.setColor(Color.argb((int) (200 * (1 - fog)), 255, 220, 140));
            c.drawCircle(x, y - h, Math.max(1.5f, scale * 0.07f), p);
            p.setColor(Color.argb((int) (45 * (1 - fog)), 255, 200, 120));
            c.drawCircle(x, y - h, Math.max(2f, scale * 0.22f), p);
        } else if (builtMap == 1) {
            float w = Math.max(1, scale * 0.05f);
            p.setColor(mix(Color.rgb(110, 70, 40), fogCol, fog));
            c.drawRect(x - w / 2, y - h * 0.9f, x + w / 2, y, p);
            p.setColor(mix(Color.rgb(40, 120, 60), fogCol, fog));
            for (int k = -2; k <= 2; k++) {
                path.reset();
                path.moveTo(x, y - h * 0.9f);
                path.lineTo(x + k * scale * 0.18f, y - h * 0.75f + Math.abs(k) * scale * 0.05f);
                path.lineTo(x + k * scale * 0.12f, y - h * 0.95f);
                path.close();
                c.drawPath(path, p);
            }
        } else if (builtMap == 3) {
            // xương rồng
            float w = Math.max(1.5f, scale * 0.06f);
            p.setColor(mix(Color.rgb(60, 130, 60), fogCol, fog));
            rf.set(x - w / 2, y - h * 0.8f, x + w / 2, y);
            c.drawRoundRect(rf, w / 2, w / 2, p);
            rf.set(x - w * 2.2f, y - h * 0.55f, x - w * 1.3f, y - h * 0.3f);
            c.drawRoundRect(rf, w / 3, w / 3, p);
            c.drawRect(x - w * 2.2f, y - h * 0.34f, x, y - h * 0.3f + w * 0.3f, p);
            rf.set(x + w * 1.3f, y - h * 0.65f, x + w * 2.2f, y - h * 0.4f);
            c.drawRoundRect(rf, w / 3, w / 3, p);
            c.drawRect(x, y - h * 0.44f, x + w * 2.2f, y - h * 0.4f + w * 0.3f, p);
        } else {
            boolean snow = builtMap == 4;
            p.setColor(mix(snow ? Color.rgb(30, 80, 60) : Color.rgb(25, 70, 40), fogCol, fog));
            for (int k = 0; k < 3; k++) {
                float ty = y - h * (0.25f + k * 0.25f);
                float tw = scale * (0.2f - k * 0.05f);
                path.reset();
                path.moveTo(x - tw, ty + h * 0.2f);
                path.lineTo(x, ty - h * 0.2f);
                path.lineTo(x + tw, ty + h * 0.2f);
                path.close();
                c.drawPath(path, p);
                if (snow) {
                    int keep = p.getColor();
                    p.setColor(mix(Color.rgb(245, 248, 255), fogCol, fog));
                    path.reset();
                    path.moveTo(x - tw * 0.45f, ty - h * 0.02f);
                    path.lineTo(x, ty - h * 0.2f);
                    path.lineTo(x + tw * 0.45f, ty - h * 0.02f);
                    path.close();
                    c.drawPath(path, p);
                    p.setColor(keep);
                }
            }
            p.setColor(mix(Color.rgb(80, 50, 30), fogCol, fog));
            c.drawRect(x - scale * 0.025f, y - h * 0.15f, x + scale * 0.025f, y, p);
        }
        c.restore();
    }

    void drawRamp(Canvas c, int i, int part, float fog) {
        float h1 = sw1[i] * 0.07f * part, h2 = sw2[i] * 0.07f * (part + 1);
        float w1 = sw1[i] * 0.9f, w2 = sw2[i] * 0.9f;
        c.save();
        c.clipRect(-50, -50, W + 50, clip[i]);
        int col = mix(part % 2 == 0 ? Color.rgb(255, 200, 0) : Color.rgb(30, 30, 30), PAL[builtMap][2], fog);
        path.reset();
        path.moveTo(sx1[i] - w1, sy1[i] - h1);
        path.lineTo(sx1[i] + w1, sy1[i] - h1);
        path.lineTo(sx2[i] + w2, sy2[i] - h2);
        path.lineTo(sx2[i] - w2, sy2[i] - h2);
        path.close();
        p.setColor(col);
        c.drawPath(path, p);
        if (part == 3) {
            // mặt đứng phía sau dốc
            p.setColor(mix(Color.rgb(120, 90, 20), PAL[builtMap][2], fog));
            c.drawRect(sx2[i] - w2, sy2[i] - h2, sx2[i] + w2, sy2[i], p);
        }
        c.restore();
    }

    void drawCoin(Canvas c, float x, float y, float scale, float clipY, boolean nitroCan) {
        float r = scale * 0.07f;
        if (r < 1 || y - r * 3 > clipY || r > (inCarView ? H * 0.035f : H * 0.05f)) return;
        c.save();
        c.clipRect(-50, -50, W + 50, clipY);
        if (nitroCan) {
            p.setColor(Color.rgb(40, 180, 255));
            rf.set(x - r, y - r * 3.4f, x + r, y - r * 0.4f);
            c.drawRoundRect(rf, r * 0.4f, r * 0.4f, p);
            p.setColor(Color.WHITE);
            c.drawRect(x - r * 0.4f, y - r * 3.8f, x + r * 0.4f, y - r * 3.3f, p);
        } else {
            p.setColor(Color.rgb(255, 200, 0));
            c.drawCircle(x, y - r * 1.6f, r, p);
            p.setColor(Color.rgb(255, 240, 150));
            c.drawCircle(x - r * 0.25f, y - r * 1.85f, r * 0.4f, p);
        }
        c.restore();
    }

    void drawGate(Canvas c, int i, float clipY, String lb, int color) {
        float x = sx1[i], y = sy1[i], w = sw1[i];
        if (w < 3 || w > W * 0.7f) return;
        float h = w * 0.9f, t = Math.max(2, w * 0.06f);
        c.save();
        c.clipRect(-50, -50, W + 50, clipY);
        p.setColor(color);
        c.drawRect(x - w * 1.1f - t, y - h, x - w * 1.1f, y, p);
        c.drawRect(x + w * 1.1f, y - h, x + w * 1.1f + t, y, p);
        c.drawRect(x - w * 1.1f - t, y - h - t * 2.5f, x + w * 1.1f + t, y - h, p);
        if (w > 20) {
            text.setShadowLayer(0, 0, 0, 0);
            text.setColor(Color.BLACK);
            text.setTextSize(t * 2f);
            text.setTextAlign(Paint.Align.CENTER);
            c.drawText(lb, x, y - h - t * 0.5f, text);
            text.setShadowLayer(3, 1, 1, Color.BLACK);
        }
        c.restore();
    }

    // ================= Ảnh xe vẽ sẵn =================
    final HashMap<Long, CarArt> carArts = new HashMap<Long, CarArt>();
    final Paint bmpPaint = new Paint(Paint.FILTER_BITMAP_FLAG);
    final LightingColorFilter[] fogFilters = new LightingColorFilter[17];
    int fogFilterMap = -1;

    CarArt carArt(int color, int type, int model, boolean player) {
        long key = ((long) color & 0xffffffffL) | ((long) type << 32) | ((long) model << 36) | (player ? 1L << 40 : 0);
        CarArt a = carArts.get(key);
        if (a == null) {
            String plate = player ? "ĐTĐ-" + (model + 1) + "0" : (model == 4 ? "CS-" : model >= 2 ? "ĐUA-" : type == 2 ? "51C-" : "51F-") + (100 + ((color >>> 3) & 0x1ff));
            a = CarArt.make(color, type, model, player ? Math.max(200, W * 0.3f) : 190, plate);
            carArts.put(key, a);
        }
        return a;
    }

    void prepareCarArts() {
        if (gameMode == MODE_CARGO) carArt(TRUCK_COLOR, 2, 0, true);
        else carArt(CAR_COLOR[carSel], 0, carSel, true);
        for (int k = 0; k < nRv; k++) carArt(rvColor(k), 0, police() ? 4 : 2 + (k % 2), false);
        for (int k = 0; k < nCars; k++) carArt(carColor[k], carType[k], 0, false);
    }

    LightingColorFilter fogFilter(float f) {
        int q = Math.max(0, Math.min(16, Math.round(f * 16)));
        if (q == 0) return null;
        if (fogFilterMap != builtMap) {
            for (int k = 0; k < fogFilters.length; k++) fogFilters[k] = null;
            fogFilterMap = builtMap;
        }
        if (fogFilters[q] == null) {
            float t = q / 16f;
            int fc = PAL[builtMap][2];
            int m = (int) (255 * (1 - t));
            fogFilters[q] = new LightingColorFilter(Color.rgb(m, m, m),
                    Color.rgb((int) (Color.red(fc) * t), (int) (Color.green(fc) * t), (int) (Color.blue(fc) * t)));
        }
        return fogFilters[q];
    }

    // type: 0 xe con, 1 SUV, 2 xe tải thùng (chỉ xe cản)
    void drawCar(Canvas c, float cx, float by, float cw, int color, boolean player, float lean, float clipY, float fog, int model, int type) {
        if (cw < 2) return;
        float ch = cw * (type == 2 ? 1.05f : type == 1 ? 0.68f : 0.55f);
        if (by - ch > clipY) return;
        c.save();
        c.clipRect(-50, -50, W + 50, clipY);
        int fogCol = PAL[builtMap][2];
        int body = mix(color, fogCol, fog * 0.8f);
        int dark = mix(body, Color.BLACK, 0.35f);
        int light = mix(body, Color.WHITE, 0.35f);
        boolean fancy = player || fancyDraw;
        if (!noShadow) {
            p.setColor(Color.argb(120, 0, 0, 0));
            rf.set(cx - cw * 0.58f, by - cw * 0.05f, cx + cw * 0.58f, by + cw * 0.05f);
            c.drawOval(rf, p);
        }
        if (player && model == 3) {
            p.setColor(Color.argb(110, 180, 60, 255));
            rf.set(cx - cw * 0.65f, by - cw * 0.07f, cx + cw * 0.65f, by + cw * 0.07f);
            c.drawOval(rf, p);
        }
        if (cw < 26) {
            // xe ở xa: vẽ đơn giản cho nhẹ
            p.setColor(body);
            c.drawRect(cx - cw * 0.5f, by - ch * 0.75f, cx + cw * 0.5f, by - ch * 0.05f, p);
            p.setColor(dark);
            c.drawRect(cx - cw * 0.35f, by - ch, cx + cw * 0.35f, by - ch * 0.7f, p);
            p.setColor(Color.rgb(200, 20, 30));
            c.drawRect(cx - cw * 0.45f, by - ch * 0.55f, cx - cw * 0.25f, by - ch * 0.42f, p);
            c.drawRect(cx + cw * 0.25f, by - ch * 0.55f, cx + cw * 0.45f, by - ch * 0.42f, p);
            c.restore();
            return;
        }
        CarArt art = carArt(color, type, model, player);
        float sc = cw / art.cw0;
        rf.set(cx - art.ax * sc, by - art.ay * sc, cx + (art.bmp.getWidth() - art.ax) * sc, by + (art.bmp.getHeight() - art.ay) * sc);
        bmpPaint.setColorFilter(fogFilter(fog * 0.8f));
        c.drawBitmap(art.bmp, null, rf, bmpPaint);
        float top = by - ch * 0.66f;
        // đèn hậu sáng khi phanh
        boolean brakeLight = player && braking;
        float ly = by - ch * 0.5f;
        if (type == 2) {
            if (brakeLight) {
                float yb = by - cw * 0.28f;
                for (int s = -1; s <= 1; s += 2) {
                    float lx = cx + s * cw * 0.42f;
                    p.setColor(Color.rgb(255, 70, 70));
                    c.drawRect(lx - cw * 0.05f, yb - cw * 0.12f, lx + cw * 0.05f, yb - cw * 0.07f, p);
                    p.setColor(Color.argb(110, 255, 30, 30));
                    c.drawCircle(lx, yb - cw * 0.095f, cw * 0.13f, p);
                }
            }
            c.restore();
            return;
        }
        if (brakeLight) {
            p.setColor(Color.rgb(255, 60, 60));
            for (int s = -1; s <= 1; s += 2) {
                CarArt.tailPath(path, cx, ly, cw, ch, s);
                c.drawPath(path, p);
            }
            c.drawRect(cx - cw * 0.22f, ly - ch * 0.025f, cx + cw * 0.22f, ly + ch * 0.005f, p);
            c.drawRect(cx - cw * 0.07f, by - ch * 0.975f, cx + cw * 0.07f, by - ch * 0.945f, p);
            p.setColor(Color.argb(240, 255, 225, 225));
            c.drawRect(cx - cw * 0.44f, ly - ch * 0.035f, cx - cw * 0.26f, ly - ch * 0.015f, p);
            c.drawRect(cx + cw * 0.26f, ly - ch * 0.035f, cx + cw * 0.44f, ly - ch * 0.015f, p);
        }
        if (fog < 0.7f && (fancy || brakeLight)) {
            p.setColor(Color.argb((int) ((brakeLight ? 80 : 40) * (1 - fog)), 255, 30, 30));
            c.drawCircle(cx - cw * 0.35f, ly, cw * 0.13f, p);
            c.drawCircle(cx + cw * 0.35f, ly, cw * 0.13f, p);
        }
        // lửa nitro
        if (player && boosting && nitro > 0 && state == ST_PLAY && countdown <= 0) {
            for (int s = -1; s <= 1; s += 2) {
                float fx = cx + s * cw * 0.32f, fy = by - ch * 0.17f;
                float fl = ch * (0.45f + rnd.nextFloat() * 0.35f);
                path.reset();
                path.moveTo(fx - cw * 0.04f, fy);
                path.lineTo(fx, fy + fl);
                path.lineTo(fx + cw * 0.04f, fy);
                path.close();
                p.setColor(Color.rgb(80, 200, 255));
                c.drawPath(path, p);
                p.setColor(Color.WHITE);
                c.drawCircle(fx, fy, cw * 0.022f, p);
            }
        }
        c.restore();
    }

    // ================= Góc nhìn trong xe =================
    boolean cockpit;
    Bitmap cockpitBmp, cockpitTop;
    int cockpitCar = -1;
    Shader pillarL, pillarR;
    float wheelAng;

    int accentColor() { return carSel == 3 ? Color.rgb(170, 80, 255) : CAR_COLOR[carSel]; }

    void buildCockpit() {
        int acc = accentColor();
        Paint q = new Paint(Paint.ANTI_ALIAS_FLAG);
        Path pa = new Path();
        // phần trên: trần xe + gương chiếu hậu
        int th = (int) (H * 0.13f);
        cockpitTop = Bitmap.createBitmap(W, th, Bitmap.Config.ARGB_8888);
        Canvas t = new Canvas(cockpitTop);
        q.setColor(Color.BLACK);
        q.setShader(new LinearGradient(0, 0, 0, H * 0.06f, Color.rgb(10, 10, 13), Color.rgb(32, 32, 38), Shader.TileMode.CLAMP));
        pa.moveTo(0, 0); pa.lineTo(W, 0); pa.lineTo(W, H * 0.04f); pa.quadTo(W / 2f, H * 0.075f, 0, H * 0.04f); pa.close();
        t.drawPath(pa, q);
        q.setShader(null);
        q.setColor(Color.rgb(12, 12, 14));
        t.drawRect(W / 2f - H * 0.008f, 0, W / 2f + H * 0.008f, H * 0.03f, q);
        RectF m = mirrorRect();
        q.setColor(Color.BLACK);
        q.setShader(new LinearGradient(0, m.top, 0, m.bottom, Color.rgb(62, 74, 98), Color.rgb(18, 22, 32), Shader.TileMode.CLAMP));
        t.drawRoundRect(m, H * 0.03f, H * 0.03f, q);
        q.setShader(null);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeWidth(H * 0.012f);
        q.setColor(Color.rgb(8, 8, 10));
        t.drawRoundRect(m, H * 0.03f, H * 0.03f, q);
        q.setStrokeWidth(H * 0.004f);
        q.setColor(0x40ffffff);
        t.drawLine(m.left + m.width() * 0.15f, m.top + m.height() * 0.25f, m.left + m.width() * 0.35f, m.top + m.height() * 0.25f, q);
        q.setStyle(Paint.Style.FILL);

        // phần dưới: táp-lô + đồng hồ
        float y0 = H * 0.6f;
        cockpitBmp = Bitmap.createBitmap(W, H - (int) y0, Bitmap.Config.ARGB_8888);
        Canvas d = new Canvas(cockpitBmp);
        d.translate(0, -y0);
        pa.reset();
        pa.moveTo(0, H * 0.74f);
        pa.lineTo(W * 0.3f, H * 0.76f);
        pa.quadTo(W * 0.33f, H * 0.64f, W / 2f, H * 0.635f);
        pa.quadTo(W * 0.67f, H * 0.64f, W * 0.7f, H * 0.76f);
        pa.lineTo(W, H * 0.74f);
        pa.lineTo(W, H);
        pa.lineTo(0, H);
        pa.close();
        q.setColor(Color.BLACK);
        q.setShader(new LinearGradient(0, H * 0.63f, 0, H, new int[]{Color.rgb(46, 46, 54), Color.rgb(23, 23, 27), Color.rgb(6, 6, 8)},
                new float[]{0, 0.15f, 1}, Shader.TileMode.CLAMP));
        d.drawPath(pa, q);
        q.setShader(null);
        // đèn viền nội thất + đường chỉ khâu
        q.setStyle(Paint.Style.STROKE);
        q.setColor((acc & 0x00ffffff) | 0x90000000);
        q.setStrokeWidth(H * 0.006f);
        d.drawLine(0, H * 0.742f, W * 0.3f, H * 0.762f, q);
        d.drawLine(W * 0.7f, H * 0.762f, W, H * 0.742f, q);
        q.setStrokeWidth(Math.max(1, H * 0.004f));
        q.setColor((acc & 0x00ffffff) | 0xb0000000);
        float dash = H * 0.012f;
        for (float x = 0; x < W * 0.29f; x += dash * 2) {
            float yA = H * 0.772f + (x / (W * 0.3f)) * H * 0.02f;
            d.drawLine(x, yA, x + dash, yA + H * 0.0007f, q);
            d.drawLine(W - x, yA, W - x - dash, yA + H * 0.0007f, q);
        }
        q.setStyle(Paint.Style.FILL);
        // mặt đồng hồ
        float gx = W / 2f, gy = H * 0.885f, gr = H * 0.085f;
        q.setColor(Color.BLACK);
        q.setShader(new android.graphics.RadialGradient(gx, gy, gr, new int[]{Color.rgb(28, 31, 42), Color.rgb(10, 11, 16), Color.rgb(80, 80, 88)},
                new float[]{0, 0.9f, 1}, Shader.TileMode.CLAMP));
        d.drawCircle(gx, gy, gr, q);
        q.setShader(null);
        q.setStyle(Paint.Style.STROKE);
        q.setStrokeCap(Paint.Cap.ROUND);
        for (int k = 0; k <= 12; k++) {
            double a = Math.PI * 0.75 + k / 12.0 * Math.PI * 1.5;
            q.setColor(k >= 10 ? Color.rgb(255, 64, 64) : Color.rgb(221, 221, 221));
            q.setStrokeWidth(k % 2 == 0 ? H * 0.007f : H * 0.0035f);
            float r0 = gr * (k % 2 == 0 ? 0.76f : 0.83f);
            d.drawLine(gx + (float) Math.cos(a) * r0, gy + (float) Math.sin(a) * r0, gx + (float) Math.cos(a) * gr * 0.9f, gy + (float) Math.sin(a) * gr * 0.9f, q);
        }
        q.setStrokeCap(Paint.Cap.BUTT);
        q.setStyle(Paint.Style.FILL);
        Paint tx = new Paint(Paint.ANTI_ALIAS_FLAG);
        tx.setTextAlign(Paint.Align.CENTER);
        tx.setColor(Color.rgb(160, 160, 170));
        // đèn nền
        pillarL = new LinearGradient(0, 0, W * 0.13f, 0, Color.rgb(14, 14, 18), Color.rgb(58, 58, 66), Shader.TileMode.CLAMP);
        pillarR = new LinearGradient(W, 0, W * 0.87f, 0, Color.rgb(14, 14, 18), Color.rgb(58, 58, 66), Shader.TileMode.CLAMP);
        cockpitCar = carSel;
    }

    RectF mirrorRect() { return new RectF(W * 0.4f, H * 0.012f, W * 0.6f, H * 0.096f); }

    void drawCockpit(Canvas c) {
        if (cockpitBmp == null || cockpitBmp.getWidth() != W || cockpitCar != carSel) buildCockpit();
        int acc = accentColor();
        // cột A
        for (int s = -1; s <= 1; s += 2) {
            float x0 = s < 0 ? 0 : W;
            path.reset();
            path.moveTo(x0, 0);
            path.lineTo(x0 - s * W * 0.13f, 0);
            path.quadTo(x0 - s * W * 0.06f, H * 0.3f, x0 - s * W * 0.015f, H * 0.66f);
            path.lineTo(x0, H * 0.7f);
            path.close();
            p.setColor(Color.BLACK);
            p.setShader(s < 0 ? pillarL : pillarR);
            c.drawPath(path, p);
            p.setShader(null);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(H * 0.006f);
            p.setColor(Color.argb(90, 150, 150, 165));
            path.reset();
            path.moveTo(x0 - s * W * 0.13f, 0);
            path.quadTo(x0 - s * W * 0.06f, H * 0.3f, x0 - s * W * 0.015f, H * 0.66f);
            c.drawPath(path, p);
            p.setStyle(Paint.Style.FILL);
        }
        c.drawBitmap(cockpitTop, 0, 0, null);
        // xe đối thủ phía sau trong gương
        RectF m = mirrorRect();
        float pz = absPos + PLAYER_Z;
        c.save();
        c.clipRect(m.left + 3, m.top + 3, m.right - 3, m.bottom - 3);
        for (int k = 0; k < nRv; k++) {
            float d = pz - rvAbs[k];
            if (d <= 0 || d > 3000) continue;
            float near = 1 - d / 3000f;
            float mx = m.centerX() + (rvX[k] - playerX) * m.width() * 0.3f * (0.5f + near);
            float my = m.centerY() + m.height() * 0.12f * (1 - near);
            float sz = m.height() * (0.12f + 0.4f * near);
            p.setColor(mix(rvColor(k), Color.BLACK, 0.5f));
            c.drawRect(mx - sz, my - sz * 0.45f, mx + sz, my + sz * 0.35f, p);
            p.setColor(Color.argb(230, 255, 250, 210));
            c.drawCircle(mx - sz * 0.65f, my, sz * 0.2f, p);
            c.drawCircle(mx + sz * 0.65f, my, sz * 0.2f, p);
        }
        c.restore();
        // táp-lô
        float y0 = H * 0.6f;
        c.drawBitmap(cockpitBmp, 0, y0, null);
        // kim đồng hồ + số
        float gx = W / 2f, gy = H * 0.885f, gr = H * 0.085f;
        float sp = Math.min(1.25f, speed / MAX_SPEED);
        float spAng = 135f + Math.min(1f, sp / 1.25f) * 270f;
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(H * 0.008f);
        p.setColor(boosting && nitro > 0 ? Color.rgb(70, 200, 255) : acc);
        rf.set(gx - gr * 0.95f, gy - gr * 0.95f, gx + gr * 0.95f, gy + gr * 0.95f);
        c.drawArc(rf, 135f, spAng - 135f, false, p);
        p.setColor(Color.rgb(255, 80, 48));
        p.setStrokeWidth(H * 0.007f);
        double a = Math.toRadians(spAng);
        c.drawLine(gx, gy, gx + (float) Math.cos(a) * gr * 0.8f, gy + (float) Math.sin(a) * gr * 0.8f, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.rgb(34, 34, 38));
        c.drawCircle(gx, gy, gr * 0.12f, p);
        int kmh = (int) (speed / MAX_SPEED * 240);
        text.setShadowLayer(0, 0, 0, 0);
        text.setShadowLayer(3, 1, 1, Color.BLACK);
        // vô lăng
        float steerDir = (steerL ? -1 : 0) + (steerR ? 1 : 0);
        if (useTilt && !steerL && !steerR) steerDir = Math.max(-1, Math.min(1, tilt / 3.5f));
        if (drifting) steerDir *= 0.4f;
        wheelAng += (steerDir * 75f - wheelAng) * 0.3f;
        float wx = W / 2f, wy = H * 1.02f, wr = H * 0.26f;
        c.save();
        c.rotate(wheelAng, wx, wy);
        p.setColor(Color.rgb(62, 62, 72));
        for (int s = -1; s <= 1; s += 2) {
            path.reset();
            path.moveTo(wx + s * wr * 0.25f, wy - wr * 0.14f);
            path.lineTo(wx + s * wr * 0.97f, wy - wr * 0.08f);
            path.lineTo(wx + s * wr * 0.97f, wy + wr * 0.12f);
            path.lineTo(wx + s * wr * 0.25f, wy + wr * 0.2f);
            path.close();
            c.drawPath(path, p);
        }
        c.drawRect(wx - wr * 0.12f, wy, wx + wr * 0.12f, wy + wr, p);
        p.setColor(Color.rgb(40, 40, 48));
        c.drawCircle(wx, wy, wr * 0.3f, p);
        p.setColor(acc);
        c.drawCircle(wx, wy, wr * 0.09f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(H * 0.05f);
        p.setColor(Color.rgb(48, 48, 56));
        c.drawCircle(wx, wy, wr, p);
        p.setStrokeWidth(H * 0.012f);
        p.setColor(0x60ffffff);
        rf.set(wx - wr - H * 0.012f, wy - wr - H * 0.012f, wx + wr + H * 0.012f, wy + wr + H * 0.012f);
        c.drawArc(rf, 200, 140, false, p);
        p.setStrokeWidth(H * 0.051f);
        p.setColor(acc);
        rf.set(wx - wr, wy - wr, wx + wr, wy + wr);
        c.drawArc(rf, 266, 8, false, p);
        p.setStyle(Paint.Style.FILL);
        c.restore();
        text.setShadowLayer(3, 1, 1, Color.BLACK);
        label(c, String.valueOf(kmh), gx + gr * 1.25f, gy + gr * 0.2f, gr * 0.55f, Color.WHITE, Paint.Align.LEFT);
        label(c, "km/h", gx + gr * 1.25f, gy + gr * 0.55f, gr * 0.28f, Color.rgb(200, 200, 210), Paint.Align.LEFT);
    }

    void toggleCam() {
        cockpit = !cockpit;
        save();
        flash(cockpit ? "Góc nhìn TRONG XE" : "Góc nhìn SAU XE");
    }

    void drawCamButton(Canvas c) {
        float cx = W * 0.75f, cy = H * 0.215f, r = H * 0.055f;
        p.setColor(Color.argb(150, 20, 20, 30));
        c.drawCircle(cx, cy, r, p);
        p.setColor(Color.WHITE);
        rf.set(cx - r * 0.5f, cy - r * 0.3f, cx + r * 0.25f, cy + r * 0.3f);
        c.drawRoundRect(rf, r * 0.1f, r * 0.1f, p);
        path.reset();
        path.moveTo(cx + r * 0.25f, cy);
        path.lineTo(cx + r * 0.55f, cy - r * 0.28f);
        path.lineTo(cx + r * 0.55f, cy + r * 0.28f);
        path.close();
        c.drawPath(path, p);
    }

    // ================= Giao diện: nút =================
    static final int MAXB = 40;
    int btnCount;
    final int[] btnId = new int[MAXB];
    final RectF[] btnRect = new RectF[MAXB];

    {
        for (int k = 0; k < MAXB; k++) btnRect[k] = new RectF();
    }

    static final int B_PLAY = 1, B_MAPS = 2, B_GARAGE = 3, B_ACH = 4, B_DAILY = 5, B_TILT = 6, B_BACK = 7,
            B_RESUME = 8, B_QUIT = 9, B_RETRY = 10, B_NEXT = 11, B_MENU = 12, B_CAM = 13, B_MODES = 14, B_MSTART = 15, B_MODEMAPS = 16, B_SOUND = 17, B_MODE0 = 70, B_MMAP0 = 80,
            B_MAP0 = 20, B_LVL0 = 30, B_CAR0 = 40, B_UPG0 = 50, B_ACH0 = 60;

    void uiBtn(Canvas c, int id, float l, float t, float r, float b, String lb, int color, boolean enabled) {
        p.setColor(enabled ? color : Color.argb(210, 60, 60, 70));
        rf.set(l, t, r, b);
        c.drawRoundRect(rf, H * 0.02f, H * 0.02f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        p.setColor(Color.argb(150, 255, 255, 255));
        c.drawRoundRect(rf, H * 0.02f, H * 0.02f, p);
        p.setStyle(Paint.Style.FILL);
        text.setTextAlign(Paint.Align.CENTER);
        text.setColor(enabled ? Color.WHITE : Color.rgb(170, 170, 180));
        float ts = Math.min((b - t) * 0.42f, H * 0.055f);
        text.setTextSize(ts);
        while (text.measureText(lb) > (r - l) * 0.92f && ts > 8) {
            ts -= 1;
            text.setTextSize(ts);
        }
        c.drawText(lb, (l + r) / 2, (t + b) / 2 + ts * 0.36f, text);
        if (btnCount < MAXB) {
            btnId[btnCount] = enabled ? id : -1;
            btnRect[btnCount].set(l, t, r, b);
            btnCount++;
        }
    }

    void dim(Canvas c, int alpha) {
        p.setColor(Color.argb(alpha, 0, 0, 0));
        c.drawRect(0, 0, W, H, p);
    }

    void title(Canvas c, String s, float y, float size, int color) {
        text.setTextSize(size);
        float tw = text.measureText(s);
        if (tw > W * 0.94f) size *= W * 0.94f / tw;
        label(c, s, W / 2f, y, size, color, Paint.Align.CENTER);
    }

    void label(Canvas c, String s, float x, float y, float size, int color, Paint.Align a) {
        text.setTextAlign(a);
        text.setColor(color);
        text.setTextSize(size);
        c.drawText(s, x, y, text);
    }

    void coinBadge(Canvas c) {
        label(c, "● " + coins + " xu", W - W * 0.03f, H * 0.09f, H * 0.055f, Color.rgb(255, 210, 60), Paint.Align.RIGHT);
        drawStar(c, W * 0.03f + H * 0.025f, H * 0.07f, H * 0.03f);
        label(c, totalStars() + "/" + NMAPS * LEVELS * 3, W * 0.03f + H * 0.065f, H * 0.09f, H * 0.055f, Color.rgb(255, 230, 120), Paint.Align.LEFT);
    }

    static final int[] MAP_BTN = {Color.argb(230, 30, 100, 190), Color.argb(230, 220, 120, 20), Color.argb(230, 30, 150, 80), Color.argb(230, 180, 70, 30), Color.argb(230, 70, 130, 200)};
    static final int C_GREEN = Color.argb(230, 30, 150, 80), C_BLUE = Color.argb(230, 30, 100, 190),
            C_ORANGE = Color.argb(230, 220, 120, 20), C_PURPLE = Color.argb(230, 120, 60, 170),
            C_GRAY = Color.argb(230, 60, 60, 75), C_RED = Color.argb(230, 190, 40, 50);

    // ================= Màn hình =================

    int[] nextLevel() {
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) if (levelUnlocked(m, l) && stars[m][l] == 0) return new int[]{m, l};
        for (int m = 0; m < NMAPS; m++) for (int l = 0; l < LEVELS; l++) if (levelUnlocked(m, l) && stars[m][l] < 3) return new int[]{m, l};
        return new int[]{NMAPS - 1, LEVELS - 1};
    }

    void drawMenu(Canvas c) {
        dim(c, 120);
        coinBadge(c);
        title(c, "ĐÊM TỐC ĐỘ", H * 0.24f, H * 0.13f, Color.rgb(255, 80, 60));
        uiBtn(c, B_SOUND, W * 0.38f, H * 0.02f, W * 0.62f, H * 0.1f, "Âm thanh: " + (snd.enabled ? "BẬT" : "TẮT"), snd.enabled ? C_GREEN : C_GRAY, true);
        int[] nl = nextLevel();
        String nx = levelsDone() >= NMAPS * LEVELS ? (totalStars() >= NMAPS * LEVELS * 3 ? "Đã phá đảo " + NMAPS * LEVELS * 3 + " sao! Đua lại tùy thích" : "Đã qua hết! Lấy 3 sao: " + MAP_NAMES[nl[0]] + " – Chặng " + (nl[1] + 1))
                : "Tiếp theo: " + MAP_NAMES[nl[0]] + " – Chặng " + (nl[1] + 1);
        title(c, nx, H * 0.33f, H * 0.045f, Color.rgb(220, 220, 235));
        float bw = W * 0.3f, bh = H * 0.1f, gap = H * 0.022f;
        float lx = W / 2f - bw - W * 0.01f, rx = W / 2f + W * 0.01f;
        float y = H * 0.38f;
        uiBtn(c, B_PLAY, lx, y, lx + bw, y + bh, "▶ ĐUA NGAY", C_GREEN, true);
        uiBtn(c, B_MAPS, rx, y, rx + bw, y + bh, "BẢN ĐỒ & CHẶNG", C_BLUE, true);
        y += bh + gap;
        uiBtn(c, B_MODES, lx, y, rx + bw, y + bh, "CHẾ ĐỘ KHÁC: Chạy tự do • Xe tải chở hàng • Cảnh sát rượt", Color.argb(230, 200, 60, 120), true);
        y += bh + gap;
        uiBtn(c, B_GARAGE, lx, y, lx + bw, y + bh, "GARA (đổi xu)", C_ORANGE, true);
        int ready = achReady();
        uiBtn(c, B_ACH, rx, y, rx + bw, y + bh, "THÀNH TÍCH" + (ready > 0 ? " (" + ready + " quà)" : ""), C_PURPLE, true);
        y += bh + gap;
        uiBtn(c, B_DAILY, lx, y, lx + bw, y + bh, dailyReady() ? "QUÀ HẰNG NGÀY +150 xu" : "Đã nhận quà hôm nay", C_RED, dailyReady());
        uiBtn(c, B_TILT, rx, y, rx + bw, y + bh, "Lái: " + (useTilt ? "NGHIÊNG MÁY" : "NÚT BẤM"), C_GRAY, hasTilt);
    }

    void drawMaps(Canvas c) {
        dim(c, 150);
        coinBadge(c);
        title(c, "CHỌN BẢN ĐỒ", H * 0.2f, H * 0.08f, Color.WHITE);
        float cw = W * 0.175f, gap = W * 0.015f;
        float x0 = (W - cw * NMAPS - gap * (NMAPS - 1)) / 2;
        for (int m = 0; m < NMAPS; m++) {
            float x = x0 + m * (cw + gap);
            int s = 0;
            for (int l = 0; l < LEVELS; l++) s += stars[m][l];
            boolean un = mapUnlocked(m);
            uiBtn(c, B_MAP0 + m, x, H * 0.3f, x + cw, H * 0.5f, MAP_NAMES[m], MAP_BTN[m], un);
            label(c, un ? s + "/15 sao" : "Cần " + MAP_UNLOCK_STARS[m] + " sao", x + cw / 2, H * 0.58f, H * 0.04f,
                    un ? Color.rgb(255, 230, 120) : Color.rgb(200, 200, 210), Paint.Align.CENTER);
        }
        title(c, "Mỗi bản đồ có 5 chặng. Đua với đối thủ, về nhất để được 3 sao.", H * 0.72f, H * 0.042f, Color.rgb(210, 210, 225));
        uiBtn(c, B_BACK, W * 0.03f, H * 0.84f, W * 0.2f, H * 0.95f, "◀ QUAY LẠI", C_GRAY, true);
    }

    void drawLevels(Canvas c) {
        dim(c, 150);
        coinBadge(c);
        title(c, MAP_NAMES[viewMap], H * 0.2f, H * 0.08f, Color.WHITE);
        float bw = W * 0.16f, gap = W * 0.02f;
        float x0 = (W - bw * 5 - gap * 4) / 2;
        for (int l = 0; l < LEVELS; l++) {
            float x = x0 + l * (bw + gap);
            boolean un = levelUnlocked(viewMap, l);
            uiBtn(c, B_LVL0 + l, x, H * 0.3f, x + bw, H * 0.5f, "CHẶNG " + (l + 1), C_BLUE, un);
            if (un) drawStars(c, x + bw / 2, H * 0.57f, H * 0.03f, stars[viewMap][l]);
            else label(c, "Khóa", x + bw / 2, H * 0.59f, H * 0.05f, Color.rgb(200, 200, 210), Paint.Align.CENTER);
            label(c, String.format(Locale.US, "%.1f km", levelSegs(viewMap, l) * SEG_L / 100000f), x + bw / 2, H * 0.66f, H * 0.04f, Color.rgb(200, 200, 215), Paint.Align.CENTER);
        }
        title(c, Math.min(MAX_RV, 3 + viewMap) + " đối thủ • Hạng 1 = 3 sao, hạng 2 = 2 sao, hạng 3 = 1 sao • Chặng sau đối thủ nhanh và hung hăng hơn", H * 0.77f, H * 0.036f, Color.rgb(210, 210, 225));
        uiBtn(c, B_BACK, W * 0.03f, H * 0.84f, W * 0.2f, H * 0.95f, "◀ QUAY LẠI", C_GRAY, true);
    }

    static final String[] MODE_SHORT = {"", "CHẠY TỰ DO", "XE TẢI CHỞ HÀNG", "CẢNH SÁT RƯỢT"};
    static final int[] MODE_BTN = {0, Color.argb(230, 30, 150, 80), Color.argb(230, 220, 120, 20), Color.argb(230, 40, 80, 200)};

    void drawModes(Canvas c) {
        dim(c, 160);
        coinBadge(c);
        title(c, "CHỌN CHẾ ĐỘ CHƠI", H * 0.13f, H * 0.07f, Color.WHITE);
        title(c, "Mọi bản đồ đều mở sẵn ở các chế độ này", H * 0.205f, H * 0.035f, Color.rgb(255, 210, 60));
        float cw = W * 0.29f, gap = W * 0.025f;
        float x0 = (W - cw * 3 - gap * 2) / 2;
        float descSize = H * 0.04f;
        // chia dòng dài thành 2 nếu chữ quá nhỏ thì vẫn đọc được nhờ cỡ chung
        for (int m = 1; m <= 3; m++) {
            float x = x0 + (m - 1) * (cw + gap);
            uiBtn(c, B_MODE0 + m, x, H * 0.26f, x + cw, H * 0.42f, MODE_SHORT[m], MODE_BTN[m], true);
            float ly = H * 0.48f;
            for (int l = 0; l < MODE_DESC[m].length; l++) {
                String line = MODE_DESC[m][l];
                text.setTextSize(descSize);
                if (text.measureText(line) > cw * 0.98f) {
                    int mid = line.length() / 2, cut = line.lastIndexOf(' ', mid);
                    int cut2 = line.indexOf(' ', mid);
                    if (cut < 0 || (cut2 >= 0 && cut2 - mid < mid - cut)) cut = cut2;
                    if (cut > 0) {
                        label(c, line.substring(0, cut), x + cw / 2, ly, descSize, Color.rgb(215, 215, 228), Paint.Align.CENTER);
                        ly += descSize * 1.2f;
                        line = line.substring(cut + 1);
                    }
                }
                label(c, line, x + cw / 2, ly, descSize, Color.rgb(215, 215, 228), Paint.Align.CENTER);
                ly += descSize * 1.55f;
            }
        }
        uiBtn(c, B_BACK, W * 0.03f, H * 0.84f, W * 0.2f, H * 0.95f, "◀ QUAY LẠI", C_GRAY, true);
    }

    void selectModeMap(int m) {
        synchronized (lock) {
            modeMap = m;
            gameMode = modeSel;
            setupLevel(m, 2);
            position = 0;
            absPos = 0;
        }
    }

    void drawModeMap(Canvas c) {
        dim(c, 150);
        coinBadge(c);
        title(c, MODE_SHORT[modeSel] + " – CHỌN BẢN ĐỒ", H * 0.12f, H * 0.05f, Color.WHITE);
        float lx = W * 0.03f, lw = W * 0.3f, rh = H * 0.115f;
        for (int m = 0; m < NMAPS; m++) {
            float y = H * 0.18f + m * rh;
            uiBtn(c, B_MMAP0 + m, lx, y, lx + lw, y + rh * 0.86f, (m == modeMap ? "✓ " : "") + MAP_NAMES[m], m == modeMap ? C_GREEN : MAP_BTN[m], true);
        }
        // bản đồ đường chạy lớn
        float cx = W * 0.52f, cy = H * 0.5f, size = H * 0.22f;
        p.setColor(Color.argb(150, 0, 0, 0));
        rf.set(cx - size * 1.25f, cy - size * 1.2f, cx + size * 1.25f, cy + size * 1.2f);
        c.drawRoundRect(rf, 16, 16, p);
        if (mmX != null && builtMap == modeMap) {
            float[] xs = mmX, ys = mmY;
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeCap(Paint.Cap.ROUND);
            p.setStrokeWidth(H * 0.022f);
            p.setColor(Color.rgb(60, 60, 70));
            path.reset();
            for (int k = 0; k < xs.length; k++) {
                float x = cx + xs[k] * size * 2, y = cy + ys[k] * size * 2;
                if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
            }
            c.drawPath(path, p);
            p.setStrokeWidth(H * 0.008f);
            p.setColor(MAP_BTN[modeMap] | 0xff000000);
            c.drawPath(path, p);
            p.setStrokeCap(Paint.Cap.BUTT);
            p.setStyle(Paint.Style.FILL);
            int last = xs.length - 1;
            p.setColor(Color.rgb(80, 230, 100));
            c.drawCircle(cx + xs[0] * size * 2, cy + ys[0] * size * 2, H * 0.022f, p);
            label(c, "XUẤT PHÁT", cx + xs[0] * size * 2, cy + ys[0] * size * 2 - H * 0.035f, H * 0.03f, Color.rgb(120, 240, 140), Paint.Align.CENTER);
            if (modeSel != MODE_FREE) {
                p.setColor(Color.WHITE);
                c.drawCircle(cx + xs[last] * size * 2, cy + ys[last] * size * 2, H * 0.022f, p);
                label(c, "ĐÍCH", cx + xs[last] * size * 2, cy + ys[last] * size * 2 - H * 0.035f, H * 0.03f, Color.WHITE, Paint.Align.CENTER);
            }
        }
        // thông tin
        float ix = W * 0.81f;
        int segs = modeSel == MODE_FREE ? lapLen : finishSeg;
        label(c, MAP_NAMES[modeMap], ix, H * 0.24f, H * 0.045f, Color.WHITE, Paint.Align.CENTER);
        label(c, String.format(Locale.US, modeSel == MODE_FREE ? "Vòng %.1f km" : "Dài %.1f km", segs * SEG_L / 100000f), ix, H * 0.31f, H * 0.04f, Color.rgb(255, 210, 60), Paint.Align.CENTER);
        String info = modeSel == MODE_FREE ? "Không giới hạn giờ" : modeSel == MODE_CARGO ? (int) timeLimit + " giây giao hàng" : nRv + " xe cảnh sát";
        label(c, info, ix, H * 0.37f, H * 0.036f, Color.rgb(210, 210, 225), Paint.Align.CENTER);
        String terr = MAP_CURVE[modeMap] >= 6 ? "Đường nhiều cua gắt" : "Cua vừa phải";
        label(c, terr, ix, H * 0.43f, H * 0.034f, Color.rgb(190, 190, 205), Paint.Align.CENTER);
        label(c, MAP_HILL[modeMap] >= 35 ? "Đồi dốc cao" : "Đồi thoai thoải", ix, H * 0.49f, H * 0.034f, Color.rgb(190, 190, 205), Paint.Align.CENTER);
        uiBtn(c, B_MSTART, W * 0.7f, H * 0.62f, W * 0.97f, H * 0.78f, "BẮT ĐẦU ▶", C_GREEN, true);
        uiBtn(c, B_BACK, W * 0.03f, H * 0.82f, W * 0.22f, H * 0.93f, "◀ QUAY LẠI", C_GRAY, true);
    }

    void drawStar(Canvas c, float x, float cy, float r) {
        path.reset();
        for (int j = 0; j < 10; j++) {
            double a = -Math.PI / 2 + j * Math.PI / 5;
            float rr = j % 2 == 0 ? r : r * 0.45f;
            float px_ = x + (float) Math.cos(a) * rr, py_ = cy + (float) Math.sin(a) * rr;
            if (j == 0) path.moveTo(px_, py_); else path.lineTo(px_, py_);
        }
        path.close();
        p.setColor(Color.rgb(255, 200, 0));
        c.drawPath(path, p);
    }

    void drawStars(Canvas c, float cx, float cy, float r, int n) {
        for (int k = 0; k < 3; k++) {
            float x = cx + (k - 1) * r * 2.3f;
            path.reset();
            for (int j = 0; j < 10; j++) {
                double a = -Math.PI / 2 + j * Math.PI / 5;
                float rr = j % 2 == 0 ? r : r * 0.45f;
                float px_ = x + (float) Math.cos(a) * rr, py_ = cy + (float) Math.sin(a) * rr;
                if (j == 0) path.moveTo(px_, py_); else path.lineTo(px_, py_);
            }
            path.close();
            p.setColor(k < n ? Color.rgb(255, 200, 0) : Color.argb(160, 90, 90, 100));
            c.drawPath(path, p);
        }
    }

    static String starStr(int s) {
        StringBuilder b = new StringBuilder();
        for (int k = 0; k < 3; k++) b.append(k < s ? "★" : "☆");
        return b.toString();
    }

    void drawGarage(Canvas c) {
        dim(c, 170);
        coinBadge(c);
        title(c, "GARA", H * 0.15f, H * 0.07f, Color.WHITE);
        float lx = W * 0.03f, lw = W * 0.44f, rh = H * 0.13f, y = H * 0.22f;
        label(c, "XE", lx, y - H * 0.015f, H * 0.04f, Color.rgb(200, 200, 215), Paint.Align.LEFT);
        for (int k = 0; k < 4; k++) {
            boolean owned = (carsOwned & (1 << k)) != 0;
            String s = CAR_NAMES[k] + (k == carSel ? "  ✓ ĐANG DÙNG" : owned ? "  (chạm để dùng)" : "  –  " + CAR_PRICE[k] + " xu");
            uiBtn(c, B_CAR0 + k, lx, y, lx + lw, y + rh * 0.85f, s, k == carSel ? C_GREEN : owned ? C_BLUE : C_GRAY, true);
            p.setColor(CAR_COLOR[k]);
            c.drawRect(lx + 6, y + 6, lx + 6 + rh * 0.3f, y + rh * 0.85f - 6, p);
            y += rh;
        }
        float rx = W * 0.52f, rw = W * 0.45f;
        y = H * 0.22f;
        label(c, "NÂNG CẤP", rx, y - H * 0.015f, H * 0.04f, Color.rgb(200, 200, 215), Paint.Align.LEFT);
        for (int k = 0; k < 4; k++) {
            boolean max = upg[k] >= UPG_MAX;
            String s = UPG_NAMES[k] + " " + upg[k] + "/" + UPG_MAX + (max ? "  TỐI ĐA" : "  –  " + UPG_COST[upg[k]] + " xu");
            boolean afford = !max && coins >= UPG_COST[upg[k]];
            uiBtn(c, B_UPG0 + k, rx, y, rx + rw, y + rh * 0.85f, s, max ? C_GREEN : afford ? C_ORANGE : C_GRAY, !max);
            y += rh;
        }
        title(c, "Xu kiếm từ: xu trên đường, đổi điểm cuối chặng (20 điểm = 1 xu), về đích, thành tích, quà hằng ngày",
                H * 0.80f, H * 0.035f, Color.rgb(210, 210, 225));
        uiBtn(c, B_BACK, W * 0.03f, H * 0.85f, W * 0.2f, H * 0.96f, "◀ QUAY LẠI", C_GRAY, true);
    }

    void drawAch(Canvas c) {
        dim(c, 170);
        coinBadge(c);
        title(c, "THÀNH TÍCH", H * 0.15f, H * 0.07f, Color.WHITE);
        float colW = W * 0.46f, rh = H * 0.13f;
        for (int a = 0; a < ACH_NAME.length; a++) {
            float x = a < 5 ? W * 0.03f : W * 0.51f;
            float y = H * 0.2f + (a % 5) * rh;
            long prog = Math.min(achProgress(a), ACH_GOAL[a]);
            boolean claimed = (achClaimed & (1 << a)) != 0;
            boolean ready = !claimed && prog >= ACH_GOAL[a];
            String s = ACH_NAME[a] + "  " + prog + "/" + ACH_GOAL[a] + (claimed ? "  ✓ đã nhận" : ready ? "  NHẬN +" + ACH_REWARD[a] : "  (+" + ACH_REWARD[a] + " xu)");
            uiBtn(c, B_ACH0 + a, x, y, x + colW, y + rh * 0.85f, s, claimed ? C_GREEN : ready ? C_ORANGE : C_GRAY, ready);
        }
        uiBtn(c, B_BACK, W * 0.03f, H * 0.86f, W * 0.2f, H * 0.97f, "◀ QUAY LẠI", C_GRAY, true);
    }

    void drawResult(Canvas c) {
        dim(c, 170);
        String head;
        if (gameMode == MODE_FREE) head = String.format(Locale.US, "CHẠY TỰ DO: %d vòng, %.1f km", laps, absPos / 100000f);
        else if (gameMode == MODE_CARGO) head = resultWin ? "GIAO HÀNG XONG! Hàng còn " + (int) (cargo * 100) + "%" : resultReason;
        else if (police()) head = resultWin ? "THOÁT KHỎI CẢNH SÁT!" : resultReason;
        else head = resultWin ? (place == 1 ? "VÔ ĐỊCH! HẠNG 1" : "VỀ ĐÍCH HẠNG " + place) : resultFinished ? "HẠNG " + place + " – CHƯA ĐẠT TOP 3" : "HẾT GIỜ";
        boolean good = resultWin || gameMode == MODE_FREE;
        title(c, head, H * 0.17f, H * 0.09f, good ? Color.rgb(120, 230, 120) : Color.rgb(255, 90, 70));
        title(c, gameMode == MODE_RACE ? MAP_NAMES[curMap] + " – Chặng " + (curLevel + 1) : MODE_NAMES[gameMode] + " – " + MAP_NAMES[curMap], H * 0.25f, H * 0.045f, Color.rgb(210, 210, 225));
        if (resultWin && gameMode == MODE_RACE) {
            drawStars(c, W / 2f, H * 0.33f, H * 0.045f, resultStars);
            if (resultNewStars) label(c, "MỚI!", W / 2f + H * 0.18f, H * 0.35f, H * 0.045f, Color.rgb(255, 210, 60), Paint.Align.LEFT);
        }
        float y = H * 0.46f, ls = H * 0.045f, lx = W * 0.22f, rx = W * 0.78f;
        int white = Color.WHITE, gold = Color.rgb(255, 210, 60);
        label(c, "Điểm: " + (int) score, lx, y, ls, white, Paint.Align.LEFT);
        label(c, "Đổi điểm → +" + resultCoinsFromScore + " xu", rx, y, ls, gold, Paint.Align.RIGHT);
        y += ls * 1.6f;
        label(c, "Xu nhặt, vượt xe, qua mốc", lx, y, ls, white, Paint.Align.LEFT);
        label(c, "+" + raceCoins + " xu", rx, y, ls, gold, Paint.Align.RIGHT);
        y += ls * 1.6f;
        if (gameMode == MODE_FREE) {
            label(c, "Số vòng hoàn thành", lx, y, ls, white, Paint.Align.LEFT);
            label(c, laps + " vòng (+50 xu mỗi vòng, đã cộng ở trên)", rx, y, ls * 0.8f, gold, Paint.Align.RIGHT);
        } else {
            label(c, gameMode == MODE_CARGO ? "Thưởng giao hàng" : police() ? "Thưởng thoát + hạ gục" : "Thưởng thứ hạng", lx, y, ls, white, Paint.Align.LEFT);
            label(c, "+" + resultFinishBonus + " xu", rx, y, ls, gold, Paint.Align.RIGHT);
        }
        y += ls * 1.5f;
        title(c, "TỔNG: +" + resultTotal + " xu   (đang có " + coins + ")", y, ls * 1.1f, gold);
        y += ls * 1.2f;
        title(c, "Vượt " + overtakes + " • Drift " + drifts + " • Lộn/xoay " + tricks + " • Hạ gục " + takedowns + " • Đâm xe cản " + crashes, y, ls * 0.85f, Color.rgb(200, 200, 215));
        float bw = W * 0.22f, bh = H * 0.11f, by = H * 0.86f;
        uiBtn(c, B_RETRY, W / 2f - bw * 1.5f - W * 0.02f, by, W / 2f - bw * 0.5f - W * 0.02f, by + bh, "CHƠI LẠI", C_BLUE, true);
        boolean hasNext = resultWin && (curLevel < LEVELS - 1 ? levelUnlocked(curMap, curLevel + 1) : curMap < NMAPS - 1 && mapUnlocked(curMap + 1));
        if (gameMode == MODE_RACE) uiBtn(c, B_NEXT, W / 2f - bw * 0.5f, by, W / 2f + bw * 0.5f, by + bh, "CHẶNG TIẾP ▶", C_GREEN, hasNext);
        else uiBtn(c, B_MODEMAPS, W / 2f - bw * 0.5f, by, W / 2f + bw * 0.5f, by + bh, "ĐỔI BẢN ĐỒ", C_GREEN, true);
        uiBtn(c, B_MENU, W / 2f + bw * 0.5f + W * 0.02f, by, W / 2f + bw * 1.5f + W * 0.02f, by + bh, "MENU", C_GRAY, true);
    }

    void drawPause(Canvas c) {
        dim(c, 150);
        title(c, "TẠM DỪNG", H * 0.12f, H * 0.09f, Color.WHITE);
        float bw = W * 0.25f, bh = H * 0.12f;
        uiBtn(c, B_RESUME, W / 2f - bw - W * 0.01f, H * 0.5f, W / 2f - W * 0.01f, H * 0.5f + bh, "TIẾP TỤC", C_GREEN, true);
        uiBtn(c, B_QUIT, W / 2f + W * 0.01f, H * 0.5f, W / 2f + bw + W * 0.01f, H * 0.5f + bh, gameMode == MODE_FREE ? "KẾT THÚC (nhận xu)" : "THOÁT", C_RED, true);
        if (mmX != null) {
            int pAbs = (int) ((absPos + PLAYER_Z) / SEG_L);
            drawMinimap(c, W / 2f, H * 0.3f, H * 0.11f, pAbs);
        }
        uiBtn(c, B_SOUND, W / 2f - bw - W * 0.01f, H * 0.82f, W / 2f + bw + W * 0.01f, H * 0.82f + bh, "ÂM THANH: " + (snd.enabled ? "BẬT" : "TẮT"), snd.enabled ? C_GREEN : C_GRAY, true);
        uiBtn(c, B_CAM, W / 2f - bw - W * 0.01f, H * 0.66f, W / 2f + bw + W * 0.01f, H * 0.66f + bh, "GÓC NHÌN: " + (cockpit ? "TRONG XE" : "SAU XE") + " (bấm để đổi)", C_BLUE, true);
    }

    // ================= HUD khi đua =================
    float bR() { return H * 0.115f; }
    float bY() { return H - H * 0.17f; }
    float bLX() { return W * 0.08f; }
    float bRX() { return W * 0.235f; }
    float bBrakeX() { return W * 0.725f; }
    float bNitroX() { return W * 0.895f; }

    void roundButton(Canvas c, float x, float y, float r, String lb, boolean on, int color) {
        p.setColor(on ? Color.argb(170, Color.red(color), Color.green(color), Color.blue(color)) : Color.argb(150, 20, 20, 30));
        c.drawCircle(x, y, r, p);
        p.setColor(Color.argb(120, 255, 255, 255));
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(2);
        c.drawCircle(x, y, r, p);
        p.setStyle(Paint.Style.FILL);
        float ts = lb.length() > 2 ? r * 0.36f : r * 0.6f;
        label(c, lb, x, y + ts * 0.35f, ts, Color.WHITE, Paint.Align.CENTER);
    }

    void drawHud(Canvas c) {
        float ts = H * 0.06f;
        // thanh tiến độ + mốc
        float px = W * 0.3f, pw = W * 0.36f, py = H * 0.115f, ph = H * 0.022f;
        int pAbs = (int) ((absPos + PLAYER_Z) / SEG_L);
        boolean free = gameMode == MODE_FREE;
        float prog = free ? Math.min(1f, (float) (pAbs - lapBase) / lapLen) : Math.min(1f, (float) pAbs / finishSeg);
        p.setColor(Color.argb(140, 255, 255, 255));
        c.drawRect(px, py, px + pw, py + ph, p);
        p.setColor(Color.rgb(120, 230, 120));
        c.drawRect(px, py, px + pw * prog, py + ph, p);
        for (int m = 0; m < (free ? 0 : 3); m++) {
            float mx = px + pw * milestones[m] / finishSeg;
            p.setColor(m < milestonesPassed ? Color.rgb(255, 210, 0) : Color.rgb(80, 80, 90));
            c.drawCircle(mx, py + ph / 2, ph * 0.9f, p);
        }
        p.setColor(Color.WHITE);
        c.drawRect(px + pw - 2, py - ph, px + pw + 2, py + ph * 2, p);
        label(c, free ? "VÒNG " + (laps + 1) : "ĐÍCH", px + pw + W * 0.008f, py + ph, ph * 1.2f, Color.WHITE, Paint.Align.LEFT);
        // thời gian
        if (gameMode == MODE_RACE || gameMode == MODE_CARGO) label(c, String.valueOf((int) Math.ceil(timeLeft)), cockpit ? W * 0.345f : W / 2f - W * 0.02f, H * 0.09f, ts * 1.3f, timeLeft < 10 ? Color.rgb(255, 80, 80) : Color.WHITE, Paint.Align.CENTER);
        // nút tạm dừng
        p.setColor(Color.argb(150, 20, 20, 30));
        c.drawCircle(W * 0.75f, H * 0.075f, H * 0.055f, p);
        p.setColor(Color.WHITE);
        c.drawRect(W * 0.75f - H * 0.02f, H * 0.05f, W * 0.75f - H * 0.008f, H * 0.1f, p);
        c.drawRect(W * 0.75f + H * 0.008f, H * 0.05f, W * 0.75f + H * 0.02f, H * 0.1f, p);
        drawCamButton(c);
        // điểm, xu
        p.setColor(Color.argb(120, 0, 0, 0));
        rf.set(W * 0.015f, ts * 0.35f, W * 0.27f, ts * 5.0f);
        c.drawRoundRect(rf, 10, 10, p);
        label(c, "ĐIỂM " + (int) score, W * 0.03f, ts * 1.3f, ts, Color.WHITE, Paint.Align.LEFT);
        label(c, "● " + raceCoins + " xu   Vượt " + overtakes, W * 0.03f, ts * 2.2f, ts * 0.7f, Color.rgb(255, 210, 60), Paint.Align.LEFT);
        // nitro (xe tải: thanh hàng hóa)
        float nx = W * 0.03f, ny = ts * 2.7f, nw = W * 0.22f, nh = ts * 0.5f;
        boolean truck = gameMode == MODE_CARGO;
        float bar = truck ? Math.max(0, cargo) : nitro;
        p.setColor(Color.argb(120, 255, 255, 255));
        c.drawRect(nx, ny, nx + nw, ny + nh, p);
        p.setColor(truck ? (cargo > 0.5f ? Color.rgb(120, 220, 90) : cargo > 0.25f ? Color.rgb(255, 190, 40) : Color.rgb(255, 70, 60)) : Color.rgb(70, 200, 255));
        c.drawRect(nx, ny, nx + nw * bar, ny + nh, p);
        text.setShadowLayer(0, 0, 0, 0);
        label(c, truck ? "HÀNG " + (int) (Math.max(0, cargo) * 100) + "%" : "NITRO", nx + 4, ny + nh * 0.82f, nh * 0.85f, Color.BLACK, Paint.Align.LEFT);
        text.setShadowLayer(3, 1, 1, Color.BLACK);
        // bản đồ nhỏ + tốc độ
        drawMinimap(c, W - W * 0.1f, H * 0.2f, H * 0.13f, pAbs);
        if (gameMode == MODE_RACE)
            label(c, "HẠNG " + place + "/" + (nRv + 1), W * 0.03f, ts * 4.6f, ts * 1.2f, place <= 3 ? Color.rgb(120, 230, 120) : Color.rgb(255, 120, 90), Paint.Align.LEFT);
        else if (police()) {
            float bx = W * 0.03f, by2 = ts * 3.75f, bw2 = W * 0.22f, bh2 = ts * 0.6f;
            p.setColor(Color.argb(140, 255, 255, 255));
            c.drawRect(bx, by2, bx + bw2, by2 + bh2, p);
            boolean blink = (System.currentTimeMillis() / 200) % 2 == 0;
            p.setColor(bust > 0.6f && blink ? Color.rgb(255, 40, 40) : Color.rgb(60, 110, 255));
            c.drawRect(bx, by2, bx + bw2 * bust, by2 + bh2, p);
            text.setShadowLayer(0, 0, 0, 0);
            label(c, "TRUY NÃ", bx + 4, by2 + bh2 * 0.82f, bh2 * 0.8f, Color.BLACK, Paint.Align.LEFT);
            text.setShadowLayer(3, 1, 1, Color.BLACK);
        } else if (free)
            label(c, String.format(Locale.US, "%.1f km", absPos / 100000f), W * 0.03f, ts * 4.6f, ts * 1.1f, Color.rgb(120, 230, 120), Paint.Align.LEFT);
        else
            label(c, MODE_NAMES[gameMode], W * 0.03f, ts * 4.5f, ts * 0.8f, Color.rgb(255, 190, 60), Paint.Align.LEFT);
        int kmh = (int) (speed / MAX_SPEED * 240);
        if (!cockpit) {
            p.setColor(Color.argb(170, 10, 10, 20));
            rf.set(W - W * 0.2f, H * 0.37f, W - W * 0.015f, H * 0.455f);
            c.drawRoundRect(rf, 8, 8, p);
            label(c, kmh + " km/h", W - W * 0.03f, H * 0.435f, ts * 0.9f, Color.WHITE, Paint.Align.RIGHT);
        }
        // nút điều khiển
        if (!(useTilt && hasTilt)) {
            roundButton(c, bLX(), bY(), bR(), "◀", steerL, Color.WHITE);
            roundButton(c, bRX(), bY(), bR(), "▶", steerR, Color.WHITE);
        }
        if (drifting && driftTime > 0.2f) {
            title(c, "DRIFT " + (int) driftPts, H * 0.42f, H * 0.09f, Color.rgb(255, 120 + (int) (Math.min(1f, driftTime / 2f) * 100), 40));
        }
        roundButton(c, bBrakeX(), bY(), bR(), "PHANH", braking, Color.rgb(255, 80, 80));
        if (gameMode != MODE_CARGO) roundButton(c, bNitroX(), bY() - bR() * 0.6f, bR() * 1.15f, "NITRO", boosting, Color.rgb(70, 200, 255));
        if (countdown > 0) {
            int n = (int) Math.ceil(countdown - 0.2f);
            title(c, n > 0 ? String.valueOf(n) : "ĐI!", H * 0.45f, H * 0.25f, Color.rgb(255, 210, 60));
            String head, tip;
            if (gameMode == MODE_FREE) { head = "Chạy tự do – " + MAP_NAMES[curMap]; tip = "Không giờ, không đối thủ • Tạm dừng → KẾT THÚC để nhận xu"; }
            else if (gameMode == MODE_CARGO) { head = "Chở hàng – " + MAP_NAMES[curMap] + ": " + (int) timeLimit + " giây"; tip = "Tránh đâm xe và chạy ra lề để giữ hàng nguyên vẹn"; }
            else if (police()) { head = "Cảnh sát rượt – " + MAP_NAMES[curMap] + ": " + nRv + " xe cảnh sát"; tip = "Chạy nhanh về đích • Đừng để bị áp sát lâu • NITRO tông đuôi = hạ gục"; }
            else { head = MAP_NAMES[curMap] + " – Chặng " + (curLevel + 1) + ": " + nRv + " đối thủ, " + (int) timeLimit + " giây"; tip = "Về TOP 3 để qua chặng • PHANH + lái = DRIFT • Lên dốc giữ NITRO = LỘN VÒNG"; }
            title(c, head, H * 0.58f, H * 0.05f, Color.WHITE);
            text.setTextSize(H * 0.038f);
            float tw = text.measureText(tip) + W * 0.03f;
            p.setColor(Color.argb(190, 10, 10, 20));
            rf.set(W / 2f - tw / 2, H * 0.62f, W / 2f + tw / 2, H * 0.69f);
            c.drawRoundRect(rf, 8, 8, p);
            title(c, tip, H * 0.67f, H * 0.038f, Color.rgb(255, 210, 60));
        } else if (msgTimer > 0) {
            title(c, msg, H * 0.32f, ts * 0.95f, Color.argb((int) (255 * Math.min(1f, msgTimer)), 255, 220, 60));
        }
    }

    void drawMinimap(Canvas c, float cx, float cy, float size, int pAbs) {
        float[] xs = mmX, ys = mmY;
        if (xs == null) return;
        p.setColor(Color.argb(120, 0, 0, 0));
        c.drawCircle(cx, cy, size * 1.15f, p);
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(3);
        p.setColor(Color.argb(200, 220, 220, 230));
        path.reset();
        for (int k = 0; k < xs.length; k++) {
            float x = cx + xs[k] * size * 2, y = cy + ys[k] * size * 2;
            if (k == 0) path.moveTo(x, y); else path.lineTo(x, y);
        }
        c.drawPath(path, p);
        p.setStyle(Paint.Style.FILL);
        int last = xs.length - 1;
        p.setColor(Color.WHITE);
        c.drawCircle(cx + xs[last] * size * 2, cy + ys[last] * size * 2, 5, p);
        p.setColor(Color.rgb(255, 210, 0));
        for (int m = 0; m < (gameMode == MODE_FREE ? 0 : 3); m++) {
            int k = Math.min(last, milestones[m] / 8);
            c.drawCircle(cx + xs[k] * size * 2, cy + ys[k] * size * 2, 4, p);
        }
        for (int r = 0; r < nRv; r++) {
            int kr = Math.min(last, Math.max(0, (int) (rvAbs[r] / SEG_L) / 8));
            p.setColor(rvColor(r));
            c.drawCircle(cx + xs[kr] * size * 2, cy + ys[kr] * size * 2, 4, p);
        }
        int k = Math.min(last, Math.max(0, (gameMode == MODE_FREE ? pAbs - lapBase : pAbs) / 8));
        p.setColor(CAR_COLOR[carSel] == CAR_COLOR[3] ? Color.rgb(200, 120, 255) : CAR_COLOR[carSel]);
        c.drawCircle(cx + xs[k] * size * 2, cy + ys[k] * size * 2, 6, p);
    }

    // ================= Cảm ứng =================

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        int action = e.getActionMasked();
        if (state == ST_PLAY) {
            if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_POINTER_DOWN) {
                int ai = e.getActionIndex();
                float tx = e.getX(ai), ty = e.getY(ai);
                if (Math.abs(tx - W * 0.75f) < W * 0.06f && ty < H * 0.32f) {
                    if (ty < H * 0.145f) {
                        state = ST_PAUSE;
                        steerL = steerR = braking = boosting = false;
                    } else {
                        toggleCam();
                    }
                    return true;
                }
            }
            boolean l = false, r = false, b = false, n = false;
            if (action != MotionEvent.ACTION_UP && action != MotionEvent.ACTION_CANCEL) {
                for (int k = 0; k < e.getPointerCount(); k++) {
                    if (action == MotionEvent.ACTION_POINTER_UP && k == e.getActionIndex()) continue;
                    float x = e.getX(k), y = e.getY(k);
                    if (y < H * 0.45f) continue;
                    if (useTilt && hasTilt && x < W * 0.4f) continue;
                    if (x < (bLX() + bRX()) / 2) l = true;
                    else if (x < W * 0.4f) r = true;
                    else if (x > W * 0.6f && x < (bBrakeX() + bNitroX()) / 2) b = true;
                    else if (x >= (bBrakeX() + bNitroX()) / 2) n = true;
                }
            }
            steerL = l;
            steerR = r;
            braking = b;
            boosting = n && nitro > 0;
            return true;
        }
        if (action != MotionEvent.ACTION_DOWN) return true;
        float x = e.getX(), y = e.getY();
        int hit = -2;
        synchronized (lock) {
            for (int k = btnCount - 1; k >= 0; k--) {
                if (btnRect[k].contains(x, y)) {
                    hit = btnId[k];
                    break;
                }
            }
        }
        if (hit >= 0) onButton(hit);
        return true;
    }

    void onButton(int id) {
        snd.play(Sound.CLICK, 0.6f);
        if (id == B_SOUND) {
            snd.enabled = !snd.enabled;
            save();
            return;
        }
        if (id == B_PLAY) {
            int[] nl = nextLevel();
            startLevel(nl[0], nl[1]);
        } else if (id == B_MAPS) {
            if (gameMode != MODE_RACE) {
                synchronized (lock) {
                    gameMode = MODE_RACE;
                    setupLevel(builtMap < 0 ? 0 : builtMap, 0);
                }
            }
            state = ST_MAPS;
        }
        else if (id == B_MODES) state = ST_MODES;
        else if (id >= B_MODE0 + 1 && id <= B_MODE0 + 3) {
            modeSel = id - B_MODE0;
            selectModeMap(modeMap);
            state = ST_MODEMAP;
        } else if (id >= B_MMAP0 && id < B_MMAP0 + NMAPS) selectModeMap(id - B_MMAP0);
        else if (id == B_MSTART) startMode(modeSel, modeMap);
        else if (id == B_MODEMAPS) {
            modeSel = gameMode;
            selectModeMap(curMap);
            state = ST_MODEMAP;
        }
        else if (id == B_CAM) toggleCam();
        else if (id == B_GARAGE) state = ST_GARAGE;
        else if (id == B_ACH) state = ST_ACH;
        else if (id == B_DAILY) {
            if (dailyReady()) {
                lastDaily = today();
                coins += 150;
                save();
                showToast("Nhận quà hằng ngày: +150 xu");
            }
        } else if (id == B_TILT) {
            useTilt = !useTilt;
            save();
        } else if (id == B_BACK) state = state == ST_LEVELS ? ST_MAPS : state == ST_MODEMAP ? ST_MODES : ST_MENU;
        else if (id == B_RESUME) state = ST_PLAY;
        else if (id == B_QUIT && gameMode == MODE_FREE && state == ST_PAUSE) {
            synchronized (lock) { finishRace(true); }
        }
        else if (id == B_QUIT || id == B_MENU) state = ST_MENU;
        else if (id == B_RETRY) {
            if (gameMode == MODE_RACE) startLevel(curMap, curLevel);
            else startMode(gameMode, curMap);
        }
        else if (id == B_NEXT) {
            if (curLevel < LEVELS - 1) startLevel(curMap, curLevel + 1);
            else startLevel(curMap + 1, 0);
        } else if (id >= B_MAP0 && id < B_MAP0 + NMAPS) {
            viewMap = id - B_MAP0;
            if (builtMap != viewMap) {
                synchronized (lock) {
                    setupLevel(viewMap, 0);
                    position = 0;
                    absPos = 0;
                }
            }
            state = ST_LEVELS;
        } else if (id >= B_LVL0 && id < B_LVL0 + LEVELS) startLevel(viewMap, id - B_LVL0);
        else if (id >= B_CAR0 && id < B_CAR0 + 4) {
            int k = id - B_CAR0;
            if ((carsOwned & (1 << k)) != 0) {
                carSel = k;
                save();
                showToast("Đang dùng xe " + CAR_NAMES[k]);
            } else if (coins >= CAR_PRICE[k]) {
                coins -= CAR_PRICE[k];
                carsOwned |= 1 << k;
                carSel = k;
                save();
                showToast("Đã mua " + CAR_NAMES[k] + "!");
            } else showToast("Cần thêm " + (CAR_PRICE[k] - coins) + " xu");
        } else if (id >= B_UPG0 && id < B_UPG0 + 4) {
            int k = id - B_UPG0;
            if (upg[k] >= UPG_MAX) return;
            int cost = UPG_COST[upg[k]];
            if (coins >= cost) {
                coins -= cost;
                upg[k]++;
                save();
                showToast(UPG_NAMES[k] + " cấp " + upg[k] + ": " + UPG_DESC[k]);
            } else showToast("Cần thêm " + (cost - coins) + " xu");
        } else if (id >= B_ACH0 && id < B_ACH0 + ACH_NAME.length) {
            int a = id - B_ACH0;
            if ((achClaimed & (1 << a)) == 0 && achProgress(a) >= ACH_GOAL[a]) {
                achClaimed |= 1 << a;
                coins += ACH_REWARD[a];
                save();
                showToast("Nhận thưởng: +" + ACH_REWARD[a] + " xu");
            }
        }
    }

    boolean onBack() {
        switch (state) {
            case ST_PLAY:
                state = ST_PAUSE;
                steerL = steerR = braking = boosting = false;
                return true;
            case ST_PAUSE: state = ST_PLAY; return true;
            case ST_LEVELS: state = ST_MAPS; return true;
            case ST_MODEMAP: state = ST_MODES; return true;
            case ST_MODES: state = ST_MENU; return true;
            case ST_MAPS: case ST_GARAGE: case ST_ACH: case ST_RESULT: state = ST_MENU; return true;
            default: return false;
        }
    }

    // ================= Luồng game =================

    public void surfaceCreated(SurfaceHolder h) { }

    public void surfaceChanged(SurfaceHolder h, int f, int w, int hh) {
        W = w;
        H = hh;
        skyline = null;
        synchronized (lock) { carArts.clear(); cockpitBmp = null; }
        resume();
    }

    public void surfaceDestroyed(SurfaceHolder h) { pause(); }

    void resume() {
        if (running || W == 0) return;
        running = true;
        snd.start();
        thread = new Thread(this, "game");
        thread.start();
    }

    void pause() {
        running = false;
        snd.stop();
        if (state == ST_PLAY) state = ST_PAUSE;
        steerL = steerR = braking = boosting = false;
        Thread t = thread;
        if (t != null && t != Thread.currentThread()) {
            try { t.join(500); } catch (InterruptedException ignored) { }
        }
        thread = null;
    }

    public void run() {
        long last = System.nanoTime();
        float acc = 0;
        fpsTime = System.currentTimeMillis();
        while (running) {
            long now = System.nanoTime();
            float dt = Math.min(0.1f, (now - last) / 1e9f);
            last = now;
            acc += dt;
            int steps = 0;
            synchronized (lock) {
                while (acc >= STEP && steps < 6) {
                    update(STEP);
                    acc -= STEP;
                    steps++;
                }
            }
            if (steps == 6) acc = 0;
            Canvas c = null;
            try {
                c = holder.lockCanvas();
                if (c != null) {
                    synchronized (lock) { render(c); }
                }
            } catch (Throwable t) {
                android.util.Log.e("DemTocDo", "render", t);
            } finally {
                if (c != null) {
                    try { holder.unlockCanvasAndPost(c); } catch (Throwable ignored) { }
                }
            }
            fpsCount++;
            long ms = System.currentTimeMillis();
            if (ms - fpsTime >= 1000) {
                fps = fpsCount;
                fpsCount = 0;
                fpsTime = ms;
            }
            long spent = (System.nanoTime() - now) / 1000000L;
            if (spent < 22) {
                try { Thread.sleep(22 - spent); } catch (InterruptedException ignored) { }
            }
        }
    }
}
