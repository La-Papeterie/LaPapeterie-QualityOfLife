package fr.lapapeterie.vehicules.client.fines;

import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.vehicules.network.FinePackets;
import fr.lapapeterie.vehicules.network.FineView;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Interface « Amendes » dessinée dans un rectangle : utilisée à la fois par l'écran /amendes
 * et par l'appli MinePhone. Les zones cliquables sont déclarées via {@link Hits}.
 */
public class FinesView {
    /** Déclare une zone cliquable pour l'image en cours. */
    @FunctionalInterface
    public interface Hits {
        void hit(int x, int y, int w, int h, Runnable action);
    }

    private enum Tab { MINE, POLICE }

    private enum Input { NONE, PIN, DESIGNATE, ASSIGN }

    private static final int BG = 0xFFF2F3F5;
    private static final int CARD = 0xFFFFFFFF;
    private static final int TEXT = 0xFF1C1C1E;
    private static final int SUB = 0xFF6E6E73;
    private static final int BLUE = 0xFF1F3E8C;
    private static final int RED = 0xFFD32F2F;
    private static final int GREEN = 0xFF2E7D32;
    private static final int ORANGE = 0xFFE67E00;

    private Tab tab = Tab.MINE;
    private long selected = -1;
    private Input input = Input.NONE;
    private String inputText = "";
    private int scroll;
    private int contentHeight;
    private int viewportHeight;

    // ------------------------------------------------------------------ Entrées

    public boolean back() {
        if (input != Input.NONE) {
            input = Input.NONE;
            inputText = "";
            return true;
        }
        if (selected >= 0) {
            selected = -1;
            scroll = 0;
            return true;
        }
        return false;
    }

    public void scroll(double delta) {
        scroll = (int) Math.max(0, Math.min(Math.max(0, contentHeight - viewportHeight), scroll - delta * 16));
    }

    public boolean charTyped(char c) {
        if (input == Input.NONE) {
            return false;
        }
        if (input == Input.PIN) {
            if (Character.isDigit(c) && inputText.length() < 4) {
                inputText += c;
            }
        } else if ((Character.isLetterOrDigit(c) || c == '_') && inputText.length() < 16) {
            inputText += c;
        }
        return true;
    }

    public boolean keyPressed(int key) {
        if (input == Input.NONE) {
            return false;
        }
        if (key == GLFW.GLFW_KEY_BACKSPACE && !inputText.isEmpty()) {
            inputText = inputText.substring(0, inputText.length() - 1);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
            submit();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            back();
            return true;
        }
        return true;
    }

    private void submit() {
        FineView fine = current();
        if (fine == null) {
            return;
        }
        switch (input) {
            case PIN -> {
                if (inputText.length() == 4) {
                    FinesClient.action(fine.id(), FinePackets.Action.Kind.PAY, inputText);
                }
            }
            case DESIGNATE -> {
                if (!inputText.isBlank()) {
                    FinesClient.action(fine.id(), FinePackets.Action.Kind.DESIGNATE, inputText);
                }
            }
            case ASSIGN -> {
                if (!inputText.isBlank()) {
                    FinesClient.action(fine.id(), FinePackets.Action.Kind.ASSIGN, inputText);
                }
            }
            default -> {
                return;
            }
        }
        input = Input.NONE;
        inputText = "";
    }

    // ------------------------------------------------------------------ Données

    private List<FineView> list() {
        return tab == Tab.POLICE && FinesClient.isPolice ? FinesClient.police : FinesClient.mine;
    }

    private FineView current() {
        if (selected < 0) {
            return null;
        }
        for (FineView fine : FinesClient.mine) {
            if (fine.id() == selected) {
                return fine;
            }
        }
        for (FineView fine : FinesClient.police) {
            if (fine.id() == selected) {
                return fine;
            }
        }
        return null;
    }

    // ------------------------------------------------------------------- Rendu

    public void render(GuiGraphics g, Font font, int x, int y, int w, int h, Hits hits) {
        g.fill(x, y, x + w, y + h, BG);
        FineView fine = current();
        if (selected >= 0 && fine == null) {
            selected = -1;
        }
        int bottom = y + h;
        if (!FinesClient.message.isEmpty()) {
            bottom -= 12;
            String msg = font.plainSubstrByWidth(FinesClient.message, w - 6);
            g.drawCenteredString(font, msg, x + w / 2, bottom + 2, FinesClient.error ? RED : GREEN);
        }
        if (fine == null) {
            renderList(g, font, x, y, w, bottom - y, hits);
        } else {
            renderDetail(g, font, fine, x, y, w, bottom - y, hits);
        }
    }

    private void header(GuiGraphics g, Font font, int x, int y, int w, String title) {
        g.fill(x, y, x + w, y + 18, BLUE);
        g.fill(x, y + 18, x + w, y + 19, 0xFFFFFFFF);
        g.fill(x, y + 19, x + w, y + 20, RED);
        g.drawString(font, title, x + 6, y + 5, 0xFFFFFF, false);
    }

    private void renderList(GuiGraphics g, Font font, int x, int y, int w, int h, Hits hits) {
        header(g, font, x, y, w, "Amendes — ANTAI");
        int top = y + 22;
        if (FinesClient.isPolice) {
            int half = (w - 12) / 2;
            tabButton(g, font, x + 4, top, half, "Mes avis", tab == Tab.MINE, hits, () -> { tab = Tab.MINE; scroll = 0; });
            tabButton(g, font, x + 8 + half, top, half, "Police (" + FinesClient.police.size() + ")", tab == Tab.POLICE, hits,
                    () -> { tab = Tab.POLICE; scroll = 0; });
            top += 16;
        }
        List<FineView> fines = list();
        int rowHeight = 34;
        viewportHeight = y + h - top;
        contentHeight = fines.size() * (rowHeight + 3);
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - viewportHeight)));
        if (fines.isEmpty()) {
            g.drawCenteredString(font, tab == Tab.POLICE ? "Aucun avis à traiter" : "Aucun avis de contravention",
                    x + w / 2, top + 20, SUB);
            return;
        }
        g.enableScissor(x, top, x + w, y + h);
        int rowY = top - scroll;
        for (FineView fine : fines) {
            if (rowY + rowHeight >= top && rowY <= y + h) {
                renderRow(g, font, fine, x + 4, rowY, w - 8, rowHeight);
                int visibleTop = Math.max(rowY, top);
                int visibleBottom = Math.min(rowY + rowHeight, y + h);
                if (visibleBottom > visibleTop) {
                    final long id = fine.id();
                    hits.hit(x + 4, visibleTop, w - 8, visibleBottom - visibleTop, () -> {
                        selected = id;
                        scroll = 0;
                        input = Input.NONE;
                    });
                }
            }
            rowY += rowHeight + 3;
        }
        g.disableScissor();
    }

    private void tabButton(GuiGraphics g, Font font, int x, int y, int w, String label, boolean active, Hits hits, Runnable action) {
        g.fill(x, y, x + w, y + 13, active ? BLUE : 0xFFDADDE3);
        g.drawCenteredString(font, font.plainSubstrByWidth(label, w - 4), x + w / 2, y + 3, active ? 0xFFFFFF : TEXT);
        hits.hit(x, y, w, 13, action);
    }

    private void renderRow(GuiGraphics g, Font font, FineView fine, int x, int y, int w, int h) {
        g.fill(x, y, x + w, y + h, CARD);
        g.fill(x, y, x + 2, y + h, statusColor(fine));
        String date = fr.lapapeterie.vehicules.util.GameDate.format(fine.time(), true);
        g.drawString(font, "n° " + fine.id() + " · " + date, x + 6, y + 3, SUB, false);
        String amount = MoneyFormat.format(fine.amount());
        g.drawString(font, amount, x + w - 4 - font.width(amount), y + 3, TEXT, false);
        String vehicle = (fine.plate().isEmpty() ? "SANS PLAQUE" : fine.plate()) + " · " + fine.retained() + "/" + fine.limit() + " km/h";
        g.drawString(font, font.plainSubstrByWidth(vehicle, w - 10), x + 6, y + 13, TEXT, false);
        g.drawString(font, font.plainSubstrByWidth(statusLine(fine), w - 10), x + 6, y + 23, statusColor(fine), false);
    }

    private static int statusColor(FineView fine) {
        return switch (fine.status()) {
            case "MAJOREE" -> RED;
            case "EN_ATTENTE" -> ORANGE;
            case "A_IDENTIFIER" -> 0xFF7B1FA2;
            case "PAYEE", "PRELEVEE" -> GREEN;
            default -> SUB;
        };
    }

    private static String statusLine(FineView fine) {
        String line = fine.statusLabel();
        if (fine.isOpen() && fine.dueAt() > 0) {
            long left = fine.dueAt() - FinesClient.serverNow();
            line += left > 0 ? " — échéance dans " + duration(left) : " — échéance dépassée";
        }
        if (FinesClient.isPolice && !fine.holderName().isEmpty() && !fine.status().equals("A_IDENTIFIER")) {
            line += " — " + fine.holderName();
        }
        return line;
    }

    static String duration(long millis) {
        long minutes = Math.max(0, millis) / 60_000L;
        long days = minutes / (60 * 24);
        long hours = (minutes / 60) % 24;
        if (days > 0) {
            return days + " j " + hours + " h";
        }
        if (hours > 0) {
            return hours + " h " + (minutes % 60) + " min";
        }
        return (minutes % 60) + " min";
    }

    private void renderDetail(GuiGraphics g, Font font, FineView fine, int x, int y, int w, int h, Hits hits) {
        header(g, font, x, y, w, "‹ Avis n° " + fine.id());
        hits.hit(x, y, Math.min(w, 90), 18, this::back);

        // Zone défilante : photo + informations
        int top = y + 22;
        int actionsHeight = actionsHeight(fine);
        int areaBottom = y + h - actionsHeight;
        viewportHeight = areaBottom - top;
        g.enableScissor(x, top, x + w, areaBottom);
        int cy = top - scroll;

        int photoW = w - 8;
        int photoH = photoW * 9 / 16;
        g.fill(x + 4, cy, x + 4 + photoW, cy + photoH, 0xFF202124);
        ResourceLocation photo = FinesClient.photo(fine);
        if (photo != null) {
            g.blit(photo, x + 4, cy, photoW, photoH, 0, 0, 384, 216, 384, 216);
        } else {
            String text = !fine.hasPhoto() ? "Pas de photo" : FinesClient.photoLoading(fine.id()) ? "Chargement de la photo…" : "Photo indisponible";
            g.drawCenteredString(font, text, x + w / 2, cy + photoH / 2 - 4, 0xFFAAAAAA);
        }
        cy += photoH + 6;

        String date = fr.lapapeterie.vehicules.util.GameDate.format(fine.time(), true);
        cy = line(g, font, x, cy, w, "Date", date);
        cy = line(g, font, x, cy, w, "Lieu", fine.place());
        cy = line(g, font, x, cy, w, "Véhicule", fine.model());
        cy = line(g, font, x, cy, w, "Immatriculation", fine.plate().isEmpty() ? "aucune" : fine.plate());
        cy = line(g, font, x, cy, w, "Vitesse mesurée", fine.measured() + " km/h");
        cy = line(g, font, x, cy, w, "Vitesse retenue", fine.retained() + " km/h (limite " + fine.limit() + ")");
        cy = line(g, font, x, cy, w, "Montant", MoneyFormat.format(fine.amount())
                + (fine.status().equals("MAJOREE") ? " (majorée)" : ""));
        cy = line(g, font, x, cy, w, "Statut", statusLine(fine));
        if (fine.designated()) {
            cy = line(g, font, x, cy, w, "Désignation", "conducteur désigné");
        }
        if (!fine.driverName().isEmpty()) {
            cy = line(g, font, x, cy, w, "Conducteur réel", fine.driverName());
        }
        contentHeight = cy + scroll - top;
        g.disableScissor();
        scroll = Math.max(0, Math.min(scroll, Math.max(0, contentHeight - viewportHeight)));

        renderActions(g, font, fine, x, areaBottom, w, hits);
    }

    private static int line(GuiGraphics g, Font font, int x, int y, int w, String label, String value) {
        g.drawString(font, label, x + 6, y, SUB, false);
        String v = font.plainSubstrByWidth(value, Math.max(20, w - 12 - font.width(label) - 6));
        g.drawString(font, v, x + w - 6 - font.width(v), y, TEXT, false);
        return y + 11;
    }

    private int actionsHeight(FineView fine) {
        if (input != Input.NONE) {
            return 52;
        }
        int buttons = (fine.canPay() ? 1 : 0) + (fine.canDesignate() ? 1 : 0) + (fine.canAssign() ? 1 : 0);
        return buttons == 0 ? 0 : buttons * 18 + 4;
    }

    private void renderActions(GuiGraphics g, Font font, FineView fine, int x, int y, int w, Hits hits) {
        if (input != Input.NONE) {
            String label = switch (input) {
                case PIN -> "Code de votre carte bancaire";
                case DESIGNATE -> "Pseudo du conducteur";
                default -> "Pseudo du contrevenant";
            };
            g.drawString(font, label, x + 6, y + 3, SUB, false);
            g.fill(x + 4, y + 14, x + w - 4, y + 30, CARD);
            g.fill(x + 4, y + 29, x + w - 4, y + 30, BLUE);
            String shown = input == Input.PIN ? "•".repeat(inputText.length()) : inputText;
            boolean caret = (System.currentTimeMillis() / 500) % 2 == 0;
            g.drawString(font, shown + (caret ? "_" : ""), x + 8, y + 18, TEXT, false);
            int half = (w - 12) / 2;
            button(g, font, x + 4, y + 34, half, "Annuler", 0xFF8E8E93, hits, this::back);
            String confirm = input == Input.PIN ? "Payer " + MoneyFormat.format(fine.amount()) : "Valider";
            button(g, font, x + 8 + half, y + 34, half, confirm, input == Input.PIN ? GREEN : BLUE, hits, this::submit);
            return;
        }
        int by = y + 2;
        if (fine.canPay()) {
            button(g, font, x + 4, by, w - 8, "Payer " + MoneyFormat.format(fine.amount()), GREEN, hits, () -> start(Input.PIN));
            by += 18;
        }
        if (fine.canDesignate()) {
            button(g, font, x + 4, by, w - 8, "Désigner le conducteur", BLUE, hits, () -> start(Input.DESIGNATE));
            by += 18;
        }
        if (fine.canAssign()) {
            button(g, font, x + 4, by, w - 8, "Attribuer à un joueur", 0xFF7B1FA2, hits, () -> start(Input.ASSIGN));
        }
    }

    private void start(Input mode) {
        input = mode;
        inputText = "";
    }

    private static void button(GuiGraphics g, Font font, int x, int y, int w, String label, int color, Hits hits, Runnable action) {
        g.fill(x, y, x + w, y + 15, color);
        g.drawCenteredString(font, font.plainSubstrByWidth(label, w - 4), x + w / 2, y + 4, 0xFFFFFF);
        hits.hit(x, y, w, 15, action);
    }
}
