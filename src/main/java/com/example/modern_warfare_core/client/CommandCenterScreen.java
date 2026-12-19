package com.example.modern_warfare_core.client;

import com.example.modern_warfare_core.block.AirDefenseTurretBlockEntity;
import com.example.modern_warfare_core.item.WarheadType;
import com.example.modern_warfare_core.network.CommandCenterActionPacket;
import com.example.modern_warfare_core.network.NetworkHandler;
import com.example.modern_warfare_core.network.SyncCommandNetworkPacket;
import com.example.modern_warfare_core.world.TacticalNetworkManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;

import java.util.List;

public class CommandCenterScreen extends Screen {
    private static final int ROWS_PER_PAGE = 4;

    private final BlockPos centerPos;
    private SyncCommandNetworkPacket snapshot;
    private int launcherPage = 0;
    private int turretPage = 0;
    private int supportPage = 0;
    private int refreshTicker = 0;
    private boolean showBda = false;

    public CommandCenterScreen(SyncCommandNetworkPacket initialSnapshot) {
        super(Component.translatable("screen.modern_warfare_core.command_center.title"));
        this.centerPos = initialSnapshot.getCenterPos();
        this.snapshot = initialSnapshot;
    }

    public BlockPos getCenterPos() {
        return this.centerPos;
    }

    public void updateSnapshot(SyncCommandNetworkPacket next) {
        this.snapshot = next;
        rebuildWidgets();
    }

    private void sendAction(CommandCenterActionPacket.Action action, BlockPos targetPos) {
        NetworkHandler.INSTANCE.sendToServer(new CommandCenterActionPacket(this.centerPos, action, targetPos));
    }

    @Override
    public void tick() {
        super.tick();
        if (++this.refreshTicker >= 20) {
            this.refreshTicker = 0;
            sendAction(CommandCenterActionPacket.Action.REFRESH, BlockPos.ZERO);
        }
    }

    @Override
    protected void init() {
        int panelW = Math.min(410, this.width - 20);
        int panelH = Math.min(286, this.height - 14);
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Global action bar (6 buttons including TOT Swarm & EMCON)
        int btnY = top + 24;
        int btnW = (panelW - 36) / 6;
        int gap = 4;
        int bx = left + 8;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.salvo"),
                        b -> sendAction(CommandCenterActionPacket.Action.SALVO_ALL, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());
        bx += btnW + gap;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.tot"),
                        b -> sendAction(CommandCenterActionPacket.Action.SALVO_TOT, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());
        bx += btnW + gap;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.upload_gps"),
                        b -> sendAction(CommandCenterActionPacket.Action.UPLOAD_GPS_ALL, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());
        bx += btnW + gap;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.sync_sam"),
                        b -> sendAction(CommandCenterActionPacket.Action.CYCLE_ALL_TURRETS, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());
        bx += btnW + gap;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.resupply"),
                        b -> sendAction(CommandCenterActionPacket.Action.RESUPPLY_DEPOTS, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());
        bx += btnW + gap;
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.emcon"),
                        b -> sendAction(CommandCenterActionPacket.Action.TOGGLE_ALL_EMCON, BlockPos.ZERO))
                .bounds(bx, btnY, btnW, 18).build());

        // Column split
        int colW = (panelW - 24) / 2;
        int colLeft = left + 8;
        int colRight = left + 16 + colW;
        int listTop = top + 62;

        // Launcher rows
        List<SyncCommandNetworkPacket.LauncherEntry> launchers = snapshot.getLaunchers();
        int maxLauncherPage = Math.max(0, (launchers.size() - 1) / ROWS_PER_PAGE);
        launcherPage = Math.min(launcherPage, maxLauncherPage);
        int lStart = launcherPage * ROWS_PER_PAGE;
        for (int i = 0; i < ROWS_PER_PAGE && lStart + i < launchers.size(); i++) {
            SyncCommandNetworkPacket.LauncherEntry entry = launchers.get(lStart + i);
            int rowY = listTop + i * 26;
            boolean ready = entry.hasTarget() && entry.ammo() > 0 && entry.cooldown() == 0;
            Button fireBtn = Button.builder(
                            Component.translatable("screen.modern_warfare_core.command_center.fire"),
                            b -> sendAction(CommandCenterActionPacket.Action.LAUNCH_ONE, entry.pos()))
                    .bounds(colLeft + colW - 42, rowY + 3, 38, 16).build();
            fireBtn.active = ready;
            addRenderableWidget(fireBtn);
        }
        if (launchers.size() > ROWS_PER_PAGE) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (launcherPage > 0) { launcherPage--; rebuildWidgets(); }
            }).bounds(colLeft + colW - 34, top + 46, 15, 13).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (launcherPage < maxLauncherPage) { launcherPage++; rebuildWidgets(); }
            }).bounds(colLeft + colW - 17, top + 46, 15, 13).build());
        }

        // Turret rows
        List<SyncCommandNetworkPacket.TurretEntry> turrets = snapshot.getTurrets();
        int maxTurretPage = Math.max(0, (turrets.size() - 1) / ROWS_PER_PAGE);
        turretPage = Math.min(turretPage, maxTurretPage);
        int tStart = turretPage * ROWS_PER_PAGE;
        for (int i = 0; i < ROWS_PER_PAGE && tStart + i < turrets.size(); i++) {
            SyncCommandNetworkPacket.TurretEntry entry = turrets.get(tStart + i);
            int rowY = listTop + i * 26;
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.modern_warfare_core.command_center.mode"),
                            b -> sendAction(CommandCenterActionPacket.Action.CYCLE_TURRET, entry.pos()))
                    .bounds(colRight + colW - 44, rowY + 3, 40, 16).build());
        }
        if (turrets.size() > ROWS_PER_PAGE) {
            addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                if (turretPage > 0) { turretPage--; rebuildWidgets(); }
            }).bounds(colRight + colW - 34, top + 46, 15, 13).build());
            addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                if (turretPage < maxTurretPage) { turretPage++; rebuildWidgets(); }
            }).bounds(colRight + colW - 17, top + 46, 15, 13).build());
        }

        // Live Recon UAV target sync button (when a friendly recon UAV has an active target lock)
        List<SyncCommandNetworkPacket.ReconEntry> reconList = snapshot.getReconDrones();
        int reconTop = top + panelH - 102;
        if (!reconList.isEmpty() && reconList.get(0).hasLock() && panelH >= 268) {
            BlockPos lockPos = reconList.get(0).targetPos();
            addRenderableWidget(Button.builder(
                            Component.translatable("screen.modern_warfare_core.command_center.sync_recon"),
                            b -> sendAction(CommandCenterActionPacket.Action.SYNC_RECON_TARGET, lockPos))
                    .bounds(left + panelW - 56, reconTop + 2, 44, 14).build());
        }

        // Support / EW / Repeater / SIGINT rows (2 visible per page at bottom) or BDA log view toggle
        int supportTop = top + panelH - 68;
        addRenderableWidget(Button.builder(
                        Component.translatable(showBda
                                ? "screen.modern_warfare_core.command_center.support_short"
                                : "screen.modern_warfare_core.command_center.bda"),
                        b -> { showBda = !showBda; rebuildWidgets(); })
                .bounds(left + panelW - 86, supportTop - 13, 38, 11).build());

        List<SyncCommandNetworkPacket.SupportEntry> support = snapshot.getSupportNodes();
        int maxSupportPage = Math.max(0, (support.size() - 1) / 2);
        supportPage = Math.min(supportPage, maxSupportPage);
        if (!showBda) {
            int sStart = supportPage * 2;
            TacticalNetworkManager.NodeType[] nodeTypes = TacticalNetworkManager.NodeType.values();
            for (int i = 0; i < 2 && sStart + i < support.size(); i++) {
                SyncCommandNetworkPacket.SupportEntry entry = support.get(sStart + i);
                TacticalNetworkManager.NodeType nt = entry.nodeTypeOrdinal() >= 0 && entry.nodeTypeOrdinal() < nodeTypes.length
                        ? nodeTypes[entry.nodeTypeOrdinal()] : TacticalNetworkManager.NodeType.DEPOT;
                if (nt == TacticalNetworkManager.NodeType.EW_JAMMER
                        || nt == TacticalNetworkManager.NodeType.FPV_REPEATER
                        || nt == TacticalNetworkManager.NodeType.SIGINT_STATION
                        || nt == TacticalNetworkManager.NodeType.RADAR_STATION) {
                    int rowY = supportTop + i * 20;
                    addRenderableWidget(Button.builder(
                                    Component.translatable(entry.active()
                                            ? "screen.modern_warfare_core.command_center.on"
                                            : "screen.modern_warfare_core.command_center.off"),
                                    b -> sendAction(CommandCenterActionPacket.Action.TOGGLE_EW_NODE, entry.pos()))
                            .bounds(left + panelW - 56, rowY + 1, 44, 15).build());
                }
            }
            if (support.size() > 2) {
                addRenderableWidget(Button.builder(Component.literal("<"), b -> {
                    if (supportPage > 0) { supportPage--; rebuildWidgets(); }
                }).bounds(left + panelW - 44, supportTop - 13, 15, 11).build());
                addRenderableWidget(Button.builder(Component.literal(">"), b -> {
                    if (supportPage < maxSupportPage) { supportPage++; rebuildWidgets(); }
                }).bounds(left + panelW - 26, supportTop - 13, 15, 11).build());
            }
        }

        // Footer buttons
        addRenderableWidget(Button.builder(
                        Component.translatable("screen.modern_warfare_core.command_center.refresh"),
                        b -> sendAction(CommandCenterActionPacket.Action.REFRESH, BlockPos.ZERO))
                .bounds(left + 8, top + panelH - 24, 72, 16).build());
        addRenderableWidget(Button.builder(
                        Component.translatable("gui.done"),
                        b -> this.onClose())
                .bounds(left + panelW - 80, top + panelH - 24, 72, 16).build());
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        this.renderBackground(g);

        int panelW = Math.min(410, this.width - 20);
        int panelH = Math.min(286, this.height - 14);
        int left = (this.width - panelW) / 2;
        int top = (this.height - panelH) / 2;

        // Outer frame
        g.fill(left - 2, top - 2, left + panelW + 2, top + panelH + 2, 0xFF0A1114);
        g.fill(left, top, left + panelW, top + panelH, 0xEE101C20);
        g.renderOutline(left, top, panelW, panelH, 0xFF4B7B84);
        g.fill(left, top, left + panelW, top + 20, 0xFF172B31);

        String coordTag = String.format("[%d, %d, %d] R:128m", centerPos.getX(), centerPos.getY(), centerPos.getZ());
        int coordW = this.font.width(coordTag);
        int intercepts = snapshot.getSamIntercepts() + snapshot.getFlakIntercepts()
                + snapshot.getManpadsIntercepts() + snapshot.getNetCatches();
        String rating = com.example.modern_warfare_core.combat.BallisticHitEngine.computeDefenseRating(
                intercepts, snapshot.getTotalLaunches(), Math.max(0, snapshot.getEwNeutralizations()));
        String ratingBadge = String.format("[%s] OPS:%d", rating, snapshot.getOpsWavesCleared());
        int badgeW = this.font.width(ratingBadge);
        int titleMaxW = Math.max(60, panelW - 28 - coordW - badgeW);
        g.drawString(this.font, this.font.plainSubstrByWidth(this.title.getString(), titleMaxW), left + 8, top + 6, 0xFF55EEFF, true);
        int ratingColor = "S".equals(rating) ? 0xFF34D399 : ("A".equals(rating) ? 0xFF55EEFF : ("B".equals(rating) ? 0xFFFFDD66 : 0xFFFF7766));
        int badgeX = left + panelW - 14 - coordW - badgeW;
        if (badgeX > left + 68) {
            g.drawString(this.font, ratingBadge, badgeX, top + 6, ratingColor, true);
        }
        g.drawString(this.font, coordTag, left + panelW - 8 - coordW, top + 6, 0xFF9AB4B8, false);

        int colW = (panelW - 24) / 2;
        int colLeft = left + 8;
        int colRight = left + 16 + colW;
        int listTop = top + 62;

        // Section Headers
        g.drawString(this.font,
                Component.translatable("screen.modern_warfare_core.command_center.launchers", snapshot.getLaunchers().size()),
                colLeft, top + 49, 0xFFFFCC44, true);
        g.drawString(this.font,
                Component.translatable("screen.modern_warfare_core.command_center.turrets", snapshot.getTurrets().size()),
                colRight, top + 49, 0xFF44FF88, true);

        g.fill(colLeft, listTop - 2, colLeft + colW, listTop + ROWS_PER_PAGE * 26, 0x88081012);
        g.fill(colRight, listTop - 2, colRight + colW, listTop + ROWS_PER_PAGE * 26, 0x88081012);

        TacticalNetworkManager.NodeType[] nodeTypes = TacticalNetworkManager.NodeType.values();
        WarheadType[] warheads = WarheadType.values();
        List<SyncCommandNetworkPacket.LauncherEntry> launchers = snapshot.getLaunchers();
        if (launchers.isEmpty()) {
            g.drawCenteredString(this.font,
                    Component.translatable("screen.modern_warfare_core.command_center.none"),
                    colLeft + colW / 2, listTop + 44, 0xFF6B7C80);
        } else {
            int lStart = launcherPage * ROWS_PER_PAGE;
            for (int i = 0; i < ROWS_PER_PAGE && lStart + i < launchers.size(); i++) {
                SyncCommandNetworkPacket.LauncherEntry e = launchers.get(lStart + i);
                int rowY = listTop + i * 26;
                g.fill(colLeft + 2, rowY, colLeft + colW - 2, rowY + 23, 0xAA16262C);
                String tag = switch (nodeTypes[Math.floorMod(e.nodeTypeOrdinal(), nodeTypes.length)]) {
                    case BALLISTIC_LAUNCHER -> "BAL";
                    case HIMARS_LAUNCHER -> "HIM";
                    case SHAHED_LAUNCHER -> "SHD";
                    case TACTICAL_UAV_LAUNCHER -> "TAC";
                    case HOWITZER -> "ART";
                    default -> "CRU";
                };
                WarheadType wh = warheads[Math.floorMod(e.warheadOrdinal(), warheads.length)];
                String whShort = switch (wh) {
                    case FRAGMENTATION -> "FRAG";
                    case SHAPED_CHARGE -> "AP";
                    case THERMOBARIC -> "THRM";
                    case CLUSTER -> "CLST";
                    case SMOKE_SCREEN -> "SMK";
                    default -> "HE";
                };
                String line1 = String.format("%s %d/%d [%s] (%d,%d)",
                        tag, e.ammo(), e.maxAmmo(), whShort, e.pos().getX(), e.pos().getZ());
                String suffix = e.cooldown() < 0
                        ? " ARM"
                        : (e.cooldown() > 0 ? " CD:" + (int) Math.ceil(e.cooldown() / 20.0D) + "s" : "");
                String line2 = e.hasTarget()
                        ? String.format("TGT %d,%d [%dWP]%s", e.targetX(), e.targetZ(), e.waypointCount(), suffix)
                        : Component.translatable("screen.modern_warfare_core.command_center.no_tgt").getString();
                int maxTextW = Math.max(40, colW - 50);
                g.drawString(this.font, this.font.plainSubstrByWidth(line1, maxTextW), colLeft + 5, rowY + 3,
                        e.cooldown() < 0 ? 0xFFFFAA33 : (e.ammo() > 0 ? 0xFFFFDD77 : 0xFFFF6666), false);
                g.drawString(this.font, this.font.plainSubstrByWidth(line2, maxTextW), colLeft + 5, rowY + 13,
                        e.cooldown() < 0 ? 0xFFFFBB44 : (e.hasTarget() ? 0xFF99CCBB : 0xFF888888), false);
            }
        }

        AirDefenseTurretBlockEntity.TurretMode[] modes = AirDefenseTurretBlockEntity.TurretMode.values();
        List<SyncCommandNetworkPacket.TurretEntry> turrets = snapshot.getTurrets();
        if (turrets.isEmpty()) {
            g.drawCenteredString(this.font,
                    Component.translatable("screen.modern_warfare_core.command_center.none"),
                    colRight + colW / 2, listTop + 44, 0xFF6B7C80);
        } else {
            int tStart = turretPage * ROWS_PER_PAGE;
            for (int i = 0; i < ROWS_PER_PAGE && tStart + i < turrets.size(); i++) {
                SyncCommandNetworkPacket.TurretEntry e = turrets.get(tStart + i);
                int rowY = listTop + i * 26;
                g.fill(colRight + 2, rowY, colRight + colW - 2, rowY + 23,
                        e.activeTarget() ? 0xAA2D1B1E : 0xAA16262C);
                AirDefenseTurretBlockEntity.TurretMode mode = modes[Math.floorMod(e.modeOrdinal(), modes.length)];
                String turretTag = switch (e.maxAmmo()) {
                    case 120 -> "C-R";
                    case 16 -> "PAT";
                    case 8 -> "IRS";
                    case 6 -> "NAS";
                    default -> e.maxAmmo() >= 64 ? "FLK" : "SAM";
                };
                String line1 = String.format("%s %d/%d K:%d (%d,%d)",
                        turretTag, e.ammo(), e.maxAmmo(), e.intercepts(), e.pos().getX(), e.pos().getZ());
                String line2 = Component.translatable(mode.translationKey).getString();
                int maxTextW = Math.max(40, colW - 50);
                g.drawString(this.font, this.font.plainSubstrByWidth(line1, maxTextW), colRight + 5, rowY + 3,
                        e.activeTarget() ? 0xFFFF6666 : 0xFF66FFAA, false);
                g.drawString(this.font, this.font.plainSubstrByWidth(line2, maxTextW), colRight + 5, rowY + 13, 0xFFB0CCD0, false);
            }
        }

        // Recon UAV live telemetry strip
        if (panelH >= 268) {
            int reconTop = top + panelH - 102;
            List<SyncCommandNetworkPacket.ReconEntry> reconList = snapshot.getReconDrones();
            g.drawString(this.font,
                    Component.translatable("screen.modern_warfare_core.command_center.recon_header", reconList.size()),
                    left + 8, reconTop - 10, 0xFF22E5C4, true);
            g.fill(left + 8, reconTop, left + panelW - 8, reconTop + 18,
                    !reconList.isEmpty() && reconList.get(0).hasLock() ? 0xAA291A16 : 0x88081012);
            if (reconList.isEmpty()) {
                g.drawString(this.font,
                        Component.translatable("screen.modern_warfare_core.command_center.recon_none"),
                        left + 14, reconTop + 5, 0xFF6B7C80, false);
            } else {
                SyncCommandNetworkPacket.ReconEntry topRecon = reconList.get(0);
                int maxReconW = Math.max(80, panelW - 76);
                String reconLine;
                int reconCol;
                if (topRecon.hasLock()) {
                    reconLine = String.format("TGT %s [%d,%d,%d] %.1fm/s | BAT %d%% %s",
                            topRecon.targetName().isEmpty() ? "MARK" : topRecon.targetName(),
                            topRecon.targetPos().getX(), topRecon.targetPos().getY(), topRecon.targetPos().getZ(),
                            topRecon.targetSpeed(),
                            topRecon.batteryPct(),
                            topRecon.autoBroadcast() ? "AUTO" : "MAN");
                    reconCol = 0xFFFFEE55;
                } else {
                    reconLine = String.format("ORBIT (%d,%d,%d) | BAT %d%% | SCANNING...",
                            topRecon.dronePos().getX(), topRecon.dronePos().getY(), topRecon.dronePos().getZ(),
                            topRecon.batteryPct());
                    reconCol = 0xFF77DDCC;
                }
                g.drawString(this.font, this.font.plainSubstrByWidth(reconLine, maxReconW),
                        left + 14, reconTop + 5, reconCol, false);
            }
        }

        // Support / EW / SIGINT nodes OR BDA Combat Log section
        int supportTop = top + panelH - 68;
        if (showBda) {
            List<String> bdaLog = snapshot.getBdaLog();
            String bdaHeader = Component.translatable("screen.modern_warfare_core.command_center.bda_header", bdaLog.size()).getString();
            g.drawString(this.font,
                    this.font.plainSubstrByWidth(bdaHeader, Math.max(80, panelW - 100)),
                    left + 8, supportTop - 11, 0xFF55EEFF, true);
            g.fill(left + 8, supportTop - 1, left + panelW - 8, supportTop + 40, 0xAA081012);
            if (bdaLog.isEmpty()) {
                String emptyMsg = Component.translatable("screen.modern_warfare_core.command_center.bda_empty").getString();
                g.drawCenteredString(this.font,
                        this.font.plainSubstrByWidth(emptyMsg, Math.max(100, panelW - 24)),
                        left + panelW / 2, supportTop + 9, 0xFF6B7C80);
                String hintMsg = "/mwc ops start normal  |  /mwc strike cruise  |  /mwc raid heavy";
                g.drawCenteredString(this.font,
                        this.font.plainSubstrByWidth(hintMsg, Math.max(100, panelW - 24)),
                        left + panelW / 2, supportTop + 23, 0xFF4F6B70);
            } else {
                int maxBdaW = Math.max(100, panelW - 26);
                int maxRows = 4;
                for (int i = 0; i < maxRows && i < bdaLog.size(); i++) {
                    String line = bdaLog.get(i);
                    int col = 0xFFCBD5E1;
                    if (line.contains("RAID") || line.contains("KILL") || line.contains("DOWN")) {
                        col = 0xFFFF6666;
                    } else if (line.contains("DMG") || line.contains("CRASH") || line.contains("MISS")) {
                        col = 0xFFFFBB44;
                    } else if (line.contains("LOCK") || line.contains("JET") || line.contains("SEAD")) {
                        col = 0xFF55EEFF;
                    } else if (line.contains("EMCON") || line.contains("COOK-OFF") || line.contains("REPAIR")) {
                        col = 0xFF55FF99;
                    }
                    g.drawString(this.font, this.font.plainSubstrByWidth(line, maxBdaW),
                            left + 13, supportTop + 2 + i * 9, col, false);
                }
            }
        } else {
            List<SyncCommandNetworkPacket.SupportEntry> support = snapshot.getSupportNodes();
            g.drawString(this.font,
                    Component.translatable("screen.modern_warfare_core.command_center.support", support.size()),
                    left + 8, supportTop - 11, 0xFFDD99FF, true);
            g.fill(left + 8, supportTop - 1, left + panelW - 8, supportTop + 40, 0x88081012);

            if (support.isEmpty()) {
                g.drawCenteredString(this.font,
                        Component.translatable("screen.modern_warfare_core.command_center.none"),
                        left + panelW / 2, supportTop + 15, 0xFF6B7C80);
            } else {
                int sStart = supportPage * 2;
                for (int i = 0; i < 2 && sStart + i < support.size(); i++) {
                    SyncCommandNetworkPacket.SupportEntry e = support.get(sStart + i);
                    int rowY = supportTop + i * 20;
                    g.fill(left + 10, rowY, left + panelW - 10, rowY + 17, 0xAA16242A);
                    TacticalNetworkManager.NodeType nt = nodeTypes[Math.floorMod(e.nodeTypeOrdinal(), nodeTypes.length)];
                    String label;
                    int col;
                    switch (nt) {
                        case EW_JAMMER -> {
                            label = String.format("EW JAMMER (%d, %d, %d) - %s",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(), e.active() ? "ACTIVE" : "OFF");
                            col = e.active() ? 0xFFDD66FF : 0xFF887799;
                        }
                        case FPV_REPEATER -> {
                            label = String.format("FPV REPEATER (%d, %d, %d) - %s",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(), e.active() ? "ACTIVE" : "OFF");
                            col = e.active() ? 0xFF55EEFF : 0xFF668899;
                        }
                        case SIGINT_STATION -> {
                            label = String.format("SIGINT DF (%d, %d, %d) - %s [%d SIG]",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(),
                                    e.active() ? "ACTIVE" : "OFF", e.itemCount());
                            col = e.active() ? 0xFF22E5C4 : 0xFF557774;
                        }
                        case RADAR_STATION -> {
                            label = String.format("AESA RADAR (%d, %d, %d) - %s [%d TRK]",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(),
                                    e.active() ? "ONLINE" : "SILENT", e.itemCount());
                            col = e.active() ? 0xFF44CCFF : 0xFF557788;
                        }
                        case AIR_RAID_SIREN -> {
                            label = String.format("AIR SIREN (%d, %d, %d) - %s",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(),
                                    e.active() ? "ALARM" : "STANDBY");
                            col = e.active() ? 0xFFFF5555 : 0xFF889999;
                        }
                        case ACOUSTIC_SENSOR -> {
                            label = String.format("ACS ACOUSTIC (%d, %d, %d) - %s [%d DET]",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(),
                                    e.active() ? "ALERT" : "LISTEN", e.itemCount());
                            col = e.active() ? 0xFF34D399 : 0xFF557766;
                        }
                        default -> {
                            label = String.format("DEPOT (%d, %d, %d) - %d items",
                                    e.pos().getX(), e.pos().getY(), e.pos().getZ(), e.itemCount());
                            col = e.itemCount() > 0 ? 0xFFE0E0E0 : 0xFF888888;
                        }
                    }
                    int maxSupW = Math.max(80, panelW - 76);
                    g.drawString(this.font, this.font.plainSubstrByWidth(label, maxSupW), left + 14, rowY + 5, col, false);
                }
            }
        }

        // Compact combat telemetry footer strip (centered between Refresh and Done buttons)
        int footX = left + 84;
        int footRight = left + panelW - 84;
        int footY = top + panelH - 25;
        if (footRight - footX >= 80) {
            int footW = footRight - footX;
            g.fill(footX, footY, footRight, footY + 18, 0xAA081216);
            g.renderOutline(footX, footY, footW, 18, 0xFF2B4D54);
            String statsLine = String.format("L:%d SAM:%d FLK:%d MAN:%d NET:%d FLR:%d EW:%d E:%d",
                    snapshot.getTotalLaunches(),
                    snapshot.getSamIntercepts(),
                    snapshot.getFlakIntercepts(),
                    snapshot.getManpadsIntercepts(),
                    snapshot.getNetCatches(),
                    snapshot.getFlaresSpoofed(),
                    snapshot.getEwNeutralizations(),
                    snapshot.getEmconActivations());
            String lastEvt = snapshot.getLastEvent();
            if (lastEvt == null || lastEvt.isBlank()) {
                lastEvt = Component.translatable("screen.modern_warfare_core.command_center.telemetry_idle").getString();
            }
            int maxFootW = Math.max(40, footW - 8);
            g.drawString(this.font, this.font.plainSubstrByWidth(statsLine, maxFootW), footX + 4, footY + 1, 0xFF7BE8D6, false);
            g.drawString(this.font, this.font.plainSubstrByWidth(lastEvt, maxFootW), footX + 4, footY + 10, 0xFF9AB4B8, false);
        }

        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
