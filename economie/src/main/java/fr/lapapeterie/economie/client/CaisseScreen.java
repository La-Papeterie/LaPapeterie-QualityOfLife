package fr.lapapeterie.economie.client;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.network.ShopActionPacket;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;

/** Écran de la caisse (gérant et employés) : panier du client, saisie libre, employés, compte encaisseur. */
public class CaisseScreen extends Screen {
    private static final int WIDTH = 320;
    private static final int HEIGHT = 230;

    private final BlockPos pos;
    private CompoundTag data;
    private boolean settings;
    private EditBox labelBox;
    private EditBox amountBox;
    private EditBox nameBox;
    private int left;
    private int top;
    private int scroll;

    public CaisseScreen(BlockPos pos, CompoundTag data) {
        super(Component.literal("Caisse"));
        this.pos = pos;
        this.data = data;
    }

    public BlockPos getPos() {
        return pos;
    }

    public void update(CompoundTag data) {
        this.data = data;
        rebuildWidgets();
    }

    private void send(ShopActionPacket.Action action, String text, long cents) {
        ModNetwork.sendToServer(new ShopActionPacket(pos, action, text, cents));
    }

    @Override
    protected void init() {
        left = (width - WIDTH) / 2;
        top = (height - HEIGHT) / 2;
        labelBox = null;
        amountBox = null;
        nameBox = null;
        addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose()).bounds(left + WIDTH - 18, top + 3, 14, 14).build());
        boolean owner = data.getBoolean("isOwner");
        if (owner) {
            addRenderableWidget(Button.builder(Component.literal(settings ? "◀ Caisse" : "⚙ Réglages"), b -> {
                settings = !settings;
                rebuildWidgets();
            }).bounds(left + WIDTH - 90, top + 3, 70, 14).build());
        }
        if (settings && owner) {
            initSettings();
            return;
        }
        int bx = left + 200;
        String candidate = data.getString("candidate");
        addRenderableWidget(Button.builder(Component.literal(candidate.isEmpty() ? "Scanner (aucun client)" : "Scanner " + candidate),
                b -> send(ShopActionPacket.Action.SCAN, "", 0)).bounds(bx, top + 28, 112, 20).build());
        labelBox = new EditBox(font, bx, top + 60, 112, 16, Component.literal("Libellé"));
        labelBox.setMaxLength(40);
        labelBox.setHint(Component.literal("Libellé (ex : Menu)"));
        addRenderableWidget(labelBox);
        amountBox = new EditBox(font, bx, top + 80, 60, 16, Component.literal("Montant"));
        amountBox.setMaxLength(10);
        amountBox.setHint(Component.literal("Prix €"));
        addRenderableWidget(amountBox);
        addRenderableWidget(Button.builder(Component.literal("Ajouter"), b -> {
            long cents = MoneyFormat.parse(amountBox.getValue());
            if (cents > 0) {
                send(ShopActionPacket.Action.ADD_LINE, labelBox.getValue(), cents);
            }
        }).bounds(bx + 64, top + 79, 48, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Annuler le panier"), b -> send(ShopActionPacket.Action.CLEAR, "", 0))
                .bounds(bx, top + 110, 112, 20).build());
    }

    private void initSettings() {
        nameBox = new EditBox(font, left + 12, top + 40, 180, 16, Component.literal("Nom"));
        nameBox.setMaxLength(32);
        nameBox.setValue(data.getString("customName"));
        nameBox.setHint(Component.literal("Nom du magasin"));
        addRenderableWidget(nameBox);
        addRenderableWidget(Button.builder(Component.literal("Renommer"), b -> send(ShopActionPacket.Action.RENAME, nameBox.getValue(), 0))
                .bounds(left + 198, top + 39, 110, 18).build());
        addRenderableWidget(Button.builder(Component.literal("Encaisser sur : " + data.getString("account")),
                b -> send(ShopActionPacket.Action.BUSINESS, "", 0)).bounds(left + 12, top + 64, WIDTH - 24, 20).build());
        String candidate = data.getString("candidate");
        addRenderableWidget(Button.builder(Component.literal(candidate.isEmpty() ? "Embaucher (approchez la personne)" : "Embaucher " + candidate),
                b -> send(ShopActionPacket.Action.ADD_STAFF, "", 0)).bounds(left + 12, top + 90, WIDTH - 24, 20).build());
        if (data.getBoolean("clubMod")) {
            // Boîte de nuit : la caisse devient la carte du bar ; cinéma : elle vend les places et les snacks
            boolean club = data.getBoolean("club"), cinema = data.getBoolean("cinema");
            addRenderableWidget(Button.builder(Component.literal("Type : " + (club ? "§dBoîte de nuit" : cinema ? "§6Cinéma" : "Magasin")),
                    b -> send(ShopActionPacket.Action.CLUB, "", 0)).bounds(left + 12, top + HEIGHT - 26, 150, 18).build());
            if (club || cinema) addRenderableWidget(Button.builder(Component.literal(club ? "Prix du bar…" : "Prix des snacks…"), b -> {
                try {
                    Class.forName("com.cinematv.client.ClientHooks").getMethod("openClubPrices", BlockPos.class).invoke(null, pos);
                } catch (Exception ignored) {
                }
            }).bounds(left + 168, top + HEIGHT - 26, WIDTH - 180, 18).build());
        }
        ListTag staff = data.getList("staff", Tag.TAG_COMPOUND);
        int y = top + 130;
        for (Tag t : staff) {
            CompoundTag s = (CompoundTag) t;
            if (y > top + HEIGHT - 30) {
                break;
            }
            String id = s.getString("id");
            addRenderableWidget(Button.builder(Component.literal("Retirer"), b -> send(ShopActionPacket.Action.REMOVE_STAFF, id, 0))
                    .bounds(left + WIDTH - 70, y - 2, 58, 14).build());
            y += 16;
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double delta) {
        scroll = Math.max(0, scroll - (int) Math.signum(delta));
        return true;
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        renderBackground(g);
        g.fill(left - 2, top - 2, left + WIDTH + 2, top + HEIGHT + 2, 0xFF101418);
        g.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF262C33);
        g.fill(left, top, left + WIDTH, top + 20, 0xFF2E7D4F);
        g.drawString(font, font.plainSubstrByWidth("🛒 " + data.getString("shop"), 200), left + 8, top + 6, 0xFFFFFF, false);

        if (settings && data.getBoolean("isOwner")) {
            g.drawString(font, "Réglages du magasin", left + 12, top + 27, 0xBFE8CF, false);
            g.drawString(font, "Employés (peuvent encaisser et étiqueter) :", left + 12, top + 116, 0xBFE8CF, false);
            ListTag staff = data.getList("staff", Tag.TAG_COMPOUND);
            int y = top + 130;
            if (staff.isEmpty()) {
                g.drawString(font, "Aucun employé", left + 16, y, 0x7F8A94, false);
            }
            for (Tag t : staff) {
                if (y > top + HEIGHT - 30) {
                    break;
                }
                g.drawString(font, "• " + ((CompoundTag) t).getString("name"), left + 16, y, 0xE6E6E6, false);
                y += 16;
            }
        } else {
            // Ticket
            int tx = left + 8;
            int ty = top + 26;
            int tw = 184;
            int th = HEIGHT - 60;
            g.fill(tx, ty, tx + tw, ty + th, 0xFFF4F1E8);
            String customer = data.getString("customer");
            g.drawString(font, customer.isEmpty() ? "Aucun client" : "Client : " + customer, tx + 5, ty + 4, 0x333333, false);
            g.fill(tx + 4, ty + 14, tx + tw - 4, ty + 15, 0xFFB8B2A2);
            ListTag cart = data.getList("cart", Tag.TAG_COMPOUND);
            int visible = (th - 36) / 10;
            scroll = Math.min(scroll, Math.max(0, cart.size() - visible));
            int y = ty + 18;
            for (int i = scroll; i < cart.size() && i < scroll + visible; i++) {
                CompoundTag line = cart.getCompound(i);
                String price = MoneyFormat.format(line.getLong("cents"));
                g.drawString(font, font.plainSubstrByWidth(line.getString("label"), tw - 14 - font.width(price)), tx + 5, y, 0x222222, false);
                g.drawString(font, price, tx + tw - 5 - font.width(price), y, 0x222222, false);
                y += 10;
            }
            if (cart.isEmpty()) {
                g.drawString(font, "Scannez le client ou ajoutez", tx + 5, y, 0x888888, false);
                g.drawString(font, "un montant à la main.", tx + 5, y + 10, 0x888888, false);
            }
            g.fill(tx + 4, ty + th - 16, tx + tw - 4, ty + th - 15, 0xFFB8B2A2);
            String total = MoneyFormat.format(data.getLong("total"));
            g.drawString(font, "TOTAL", tx + 5, ty + th - 11, 0x111111, false);
            g.drawString(font, total, tx + tw - 5 - font.width(total), ty + th - 11, 0x111111, false);

            String status = switch (data.getString("status")) {
                case "WAITING" -> "§eEn attente du paiement (TPE ou monnayeur)";
                case "PAID" -> "§aDernier panier payé";
                case "REFUSED" -> "§cPaiement refusé";
                default -> "§7Caisse libre";
            };
            g.drawString(font, status, left + 8, top + HEIGHT - 30, 0xFFFFFF, false);
            g.drawString(font, "Ajout manuel :", left + 200, top + 50, 0xBFE8CF, false);
        }
        String message = data.getString("message");
        if (!message.isEmpty()) {
            g.drawString(font, font.plainSubstrByWidth(message, WIDTH - 16), left + 8, top + HEIGHT - 14, 0xFFFFFF, false);
        }
        super.render(g, mouseX, mouseY, partialTick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
