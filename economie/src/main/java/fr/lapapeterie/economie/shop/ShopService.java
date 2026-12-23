package fr.lapapeterie.economie.shop;

import fr.lapapeterie.economie.bank.EconomyAPI;
import fr.lapapeterie.economie.item.EtiqueteuseItem;
import fr.lapapeterie.economie.money.MoneyFormat;
import fr.lapapeterie.economie.network.ModNetwork;
import fr.lapapeterie.economie.network.ShopActionPacket;
import fr.lapapeterie.economie.network.ShopStatePacket;
import fr.lapapeterie.economie.util.RpNames;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Logique serveur des caisses, TPE, monnayeurs et portiques antivol. */
public final class ShopService {
    /** Distance maximale entre une caisse et ses TPE / monnayeurs / portiques. */
    public static final int LINK_RANGE = 10;
    /** Plus loin : relier avec la clé de gérant. */
    /** Distance maximale du client scanné par la caisse. */
    private static final double SCAN_RANGE = 5;
    /** Un panier abandonné libère la caisse au bout de 3 minutes. */
    private static final long CART_TIMEOUT = 20 * 60 * 3;

    private static final Map<UUID, Long> GATE_COOLDOWN = new HashMap<>();

    private ShopService() {}

    public static void say(ServerPlayer player, String text, boolean error) {
        player.sendSystemMessage(Component.literal(text).withStyle(error ? ChatFormatting.RED : ChatFormatting.GREEN));
    }

    public static String displayName(ShopBlockEntity caisse) {
        if (!caisse.getShopName().isEmpty()) {
            return caisse.getShopName();
        }
        if (!caisse.getBusinessName().isEmpty()) {
            return caisse.getBusinessName();
        }
        return caisse.getOwnerName().isEmpty() ? "Caisse" : "Caisse de " + caisse.getOwnerName();
    }

    // ------------------------------------------------------------- Liaison

    @Nullable
    public static ShopBlockEntity caisseAt(Level level, @Nullable BlockPos pos) {
        if (pos != null && level.isLoaded(pos) && level.getBlockEntity(pos) instanceof ShopBlockEntity shop && shop.kind().caisse()) {
            return shop;
        }
        return null;
    }

    @Nullable
    public static ShopBlockEntity nearestCaisse(Level level, BlockPos center) {
        ShopBlockEntity best = null;
        double bestDist = Double.MAX_VALUE;
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-LINK_RANGE, -4, -LINK_RANGE), center.offset(LINK_RANGE, 4, LINK_RANGE))) {
            if (level.getBlockEntity(pos) instanceof ShopBlockEntity shop && shop.kind().caisse()) {
                double d = pos.distSqr(center);
                if (d < bestDist) {
                    bestDist = d;
                    best = shop;
                }
            }
        }
        return best;
    }

    /** Caisse reliée (relie automatiquement à la plus proche si besoin). */
    @Nullable
    public static ShopBlockEntity linked(ShopBlockEntity device) {
        Level level = device.getLevel();
        if (level == null) {
            return null;
        }
        ShopBlockEntity caisse = caisseAt(level, device.getLink());
        if (caisse == null) {
            caisse = nearestCaisse(level, device.getBlockPos());
            device.setLink(caisse == null ? null : caisse.getBlockPos().immutable());
        }
        return caisse;
    }

    public static void placed(ServerPlayer player, ShopBlockEntity shop) {
        if (shop.kind().caisse()) {
            shop.setOwner(player.getUUID(), RpNames.of(player));
            say(player, "Caisse installée. Clic droit pour l'ouvrir ; posez un TPE, un monnayeur et un portique à moins de "
                    + LINK_RANGE + " blocs, ils s'y relient tout seuls.", false);
            return;
        }
        ShopBlockEntity caisse = linked(shop);
        if (caisse == null) {
            say(player, "Aucune caisse à moins de " + LINK_RANGE + " blocs : posez la caisse ou reliez avec la clé de gérant.", true);
        } else {
            say(player, "Relié à « " + displayName(caisse) + " ».", false);
        }
    }

    // --------------------------------------------------------- Interaction

    public static void use(ServerPlayer player, ShopBlockEntity shop) {
        switch (shop.kind()) {
            case CAISSE, CAISSE_TPE, CAISSE_AUTO -> {
                if (shop.kind().integratedTpe() && !player.isShiftKeyDown() && player.getUUID().equals(shop.getCustomer())
                        && shop.getStatus() != ShopBlockEntity.Status.PAID && !shop.getCart().isEmpty()) {
                    // TPE intégré : le client paie sa note directement sur la caisse (accroupi : écran de caisse)
                    expire(shop);
                    CompoundTag data = new CompoundTag();
                    data.putString("shop", displayName(shop));
                    data.putLong("total", shop.total());
                    data.putBoolean("hasCard", EconomyAPI.findCard(player) != null);
                    ModNetwork.sendTo(player, new ShopStatePacket(shop.getBlockPos(), "tpe", data));
                    return;
                }
                if (shop.getOwner() == null) {
                    shop.setOwner(player.getUUID(), RpNames.of(player));
                }
                expire(shop);
                if (shop.isStaff(player.getUUID())) {
                    openCaisse(player, shop, "");
                } else {
                    selfCheckout(player, shop);
                }
            }
            case TPE, MONNAYEUR -> {
                ShopBlockEntity caisse = linked(shop);
                if (caisse == null) {
                    say(player, "Ce terminal n'est relié à aucune caisse.", true);
                    return;
                }
                expire(caisse);
                if (caisse.getStatus() == ShopBlockEntity.Status.IDLE || caisse.getStatus() == ShopBlockEntity.Status.PAID || caisse.getCart().isEmpty()) {
                    say(player, "Rien à payer : passez d'abord en caisse.", true);
                    return;
                }
                if (!player.getUUID().equals(caisse.getCustomer())) {
                    say(player, "Ce paiement est celui de " + caisse.getCustomerName() + ".", true);
                    return;
                }
                if (shop.kind() == ShopKind.TPE) {
                    CompoundTag data = new CompoundTag();
                    data.putString("shop", displayName(caisse));
                    data.putLong("total", caisse.total());
                    data.putBoolean("hasCard", EconomyAPI.findCard(player) != null);
                    ModNetwork.sendTo(player, new ShopStatePacket(shop.getBlockPos(), "tpe", data));
                } else {
                    pay(player, caisse, false, "");
                }
            }
            case PORTIQUE -> {
                ShopBlockEntity caisse = linked(shop);
                say(player, caisse == null ? "Portique antivol (non relié à une caisse : sonne pour tout article non payé)."
                        : "Portique antivol de « " + displayName(caisse) + " ».", false);
            }
        }
    }

    /** Libère une caisse dont le panier traîne depuis trop longtemps. */
    private static void expire(ShopBlockEntity caisse) {
        if (caisse.getStatus() != ShopBlockEntity.Status.IDLE && caisse.getStatus() != ShopBlockEntity.Status.PAID
                && caisse.getLevel() != null && caisse.getLevel().getGameTime() - caisse.getStatusTime() > CART_TIMEOUT) {
            caisse.setCart(null, "", List.of());
        }
    }

    private static boolean busyWithOther(ShopBlockEntity caisse, UUID player) {
        return (caisse.getStatus() == ShopBlockEntity.Status.WAITING || caisse.getStatus() == ShopBlockEntity.Status.REFUSED)
                && caisse.getCustomer() != null && !caisse.getCustomer().equals(player);
    }

    /** Caisse libre-service : le client scanne lui-même ses articles. */
    private static void selfCheckout(ServerPlayer player, ShopBlockEntity caisse) {
        if (busyWithOther(caisse, player.getUUID())) {
            say(player, "Caisse occupée par " + caisse.getCustomerName() + ".", true);
            return;
        }
        List<ShopBlockEntity.Line> lines = Antivol.scan(player, caisse.getBlockPos());
        if (lines.isEmpty()) {
            say(player, "Aucun article de ce magasin à payer.", true);
            return;
        }
        caisse.setCart(player.getUUID(), RpNames.of(player), lines);
        say(player, lines.size() + " article(s) scanné(s) : " + MoneyFormat.format(caisse.total())
                + ". Payez au TPE (carte) ou au monnayeur (espèces).", false);
    }

    private static void openCaisse(ServerPlayer player, ShopBlockEntity caisse, String message) {
        CompoundTag data = new CompoundTag();
        data.putString("shop", displayName(caisse));
        data.putString("customName", caisse.getShopName());
        data.putString("owner", caisse.getOwnerName());
        data.putBoolean("isOwner", player.getUUID().equals(caisse.getOwner()));
        data.putBoolean("club", caisse.isClub());
        data.putBoolean("cinema", caisse.isCinema());
        data.putBoolean("clubMod", net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("cinematv"));
        data.putString("account", caisse.getBusinessName().isEmpty() ? "Compte de " + caisse.getOwnerName() : caisse.getBusinessName());
        data.putString("status", caisse.getStatus().name());
        data.putString("customer", caisse.getCustomerName());
        ServerPlayer candidate = nearestCustomer(player, caisse);
        data.putString("candidate", candidate == null ? "" : RpNames.of(candidate));
        ListTag cart = new ListTag();
        for (ShopBlockEntity.Line l : caisse.getCart()) {
            CompoundTag c = new CompoundTag();
            c.putString("label", l.label());
            c.putLong("cents", l.cents());
            cart.add(c);
        }
        data.put("cart", cart);
        data.putLong("total", caisse.total());
        ListTag staff = new ListTag();
        caisse.getStaff().forEach((id, name) -> {
            CompoundTag s = new CompoundTag();
            s.putString("id", id.toString());
            s.putString("name", name);
            staff.add(s);
        });
        data.put("staff", staff);
        data.putString("message", message);
        ModNetwork.sendTo(player, new ShopStatePacket(caisse.getBlockPos(), "caisse", data));
    }

    /** Joueur le plus proche de la caisse, hors employés. */
    @Nullable
    private static ServerPlayer nearestCustomer(ServerPlayer cashier, ShopBlockEntity caisse) {
        ServerPlayer best = null;
        double bestDist = SCAN_RANGE * SCAN_RANGE;
        BlockPos pos = caisse.getBlockPos();
        for (ServerPlayer p : cashier.serverLevel().players()) {
            if (p == cashier || caisse.isStaff(p.getUUID()) || p.isSpectator()) {
                continue;
            }
            double d = p.distanceToSqr(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
            if (d <= bestDist) {
                bestDist = d;
                best = p;
            }
        }
        return best;
    }

    // --------------------------------------------------------------- Actions

    public static void handle(ServerPlayer player, ShopActionPacket packet) {
        if (packet.action == ShopActionPacket.Action.LABEL_PRICE) {
            ItemStack tool = player.getMainHandItem();
            if (tool.getItem() instanceof EtiqueteuseItem) {
                EtiqueteuseItem.setPrice(tool, packet.cents);
                say(player, packet.cents > 0 ? "Prix de l'étiqueteuse : " + MoneyFormat.format(packet.cents) + "." : "Étiqueteuse réglée pour retirer les étiquettes.", false);
            }
            return;
        }
        Level level = player.level();
        if (player.distanceToSqr(packet.pos.getX() + 0.5, packet.pos.getY() + 0.5, packet.pos.getZ() + 0.5) > 64
                || !(level.getBlockEntity(packet.pos) instanceof ShopBlockEntity shop)) {
            return;
        }
        if (packet.action == ShopActionPacket.Action.PAY_CARD) {
            if (shop.kind() == ShopKind.TPE || shop.kind().integratedTpe()) {
                ShopBlockEntity caisse = shop.kind().integratedTpe() ? shop : linked(shop);
                if (caisse != null) {
                    String result = pay(player, caisse, true, packet.text);
                    CompoundTag data = new CompoundTag();
                    data.putString("shop", displayName(caisse));
                    data.putLong("total", caisse.getStatus() == ShopBlockEntity.Status.PAID ? caisse.getLastTotal() : caisse.total());
                    data.putBoolean("hasCard", EconomyAPI.findCard(player) != null);
                    data.putBoolean("paid", caisse.getStatus() == ShopBlockEntity.Status.PAID);
                    data.putString("message", result);
                    ModNetwork.sendTo(player, new ShopStatePacket(shop.getBlockPos(), "tpe", data));
                }
            }
            return;
        }
        if (!shop.kind().caisse() || !shop.isStaff(player.getUUID())) {
            return;
        }
        boolean owner = player.getUUID().equals(shop.getOwner());
        String message = "";
        switch (packet.action) {
            case SCAN -> {
                ServerPlayer customer = nearestCustomer(player, shop);
                if (customer == null) {
                    message = "§cAucun client à moins de " + (int) SCAN_RANGE + " blocs.";
                } else {
                    List<ShopBlockEntity.Line> lines = new ArrayList<>(Antivol.scan(customer, shop.getBlockPos()));
                    // On garde les montants saisis à la main pour ce même client
                    if (customer.getUUID().equals(shop.getCustomer())) {
                        shop.getCart().stream().filter(l -> !l.tagged()).forEach(lines::add);
                    }
                    shop.setCart(customer.getUUID(), RpNames.of(customer), lines);
                    message = lines.isEmpty() ? "§cAucun article étiqueté sur " + RpNames.of(customer) + "." : "§a" + lines.size() + " ligne(s) pour " + RpNames.of(customer) + ".";
                }
            }
            case ADD_LINE -> {
                ServerPlayer customer = shop.getCustomer() == null ? nearestCustomer(player, shop) : player.server.getPlayerList().getPlayer(shop.getCustomer());
                if (customer == null) {
                    message = "§cAucun client à moins de " + (int) SCAN_RANGE + " blocs.";
                } else if (packet.cents <= 0 || packet.cents > 100_000_000L) {
                    message = "§cMontant invalide.";
                } else {
                    List<ShopBlockEntity.Line> lines = new ArrayList<>(customer.getUUID().equals(shop.getCustomer()) ? shop.getCart() : List.of());
                    String label = packet.text.isBlank() ? "Article" : packet.text.strip();
                    lines.add(new ShopBlockEntity.Line(label.length() > 40 ? label.substring(0, 40) : label, packet.cents, false));
                    shop.setCart(customer.getUUID(), RpNames.of(customer), lines);
                }
            }
            case CLEAR -> shop.setCart(null, "", List.of());
            case ADD_STAFF -> {
                if (owner) {
                    ServerPlayer candidate = nearestCustomer(player, shop);
                    if (candidate == null) {
                        message = "§cApprochez la personne à embaucher de la caisse.";
                    } else {
                        shop.getStaff().put(candidate.getUUID(), RpNames.of(candidate));
                        shop.changed();
                        message = "§a" + RpNames.of(candidate) + " peut maintenant tenir la caisse.";
                    }
                }
            }
            case REMOVE_STAFF -> {
                if (owner) {
                    try {
                        shop.getStaff().remove(UUID.fromString(packet.text));
                        shop.changed();
                    } catch (IllegalArgumentException ignored) {
                    }
                }
            }
            case BUSINESS -> {
                if (owner) {
                    List<BusinessBridge.Business> list = BusinessBridge.of(player.server, player.getUUID());
                    int index = -1;
                    for (int i = 0; i < list.size(); i++) {
                        if (list.get(i).id().equals(shop.getBusinessId())) {
                            index = i;
                        }
                    }
                    int next = index + 1;
                    if (next >= list.size()) {
                        shop.setBusiness("", "");
                    } else {
                        shop.setBusiness(list.get(next).id(), list.get(next).name());
                    }
                    if (list.isEmpty()) {
                        message = "§7Aucune entreprise MineBusiness : les ventes vont sur votre compte.";
                    }
                }
            }
            case CLUB -> {
                if (owner) shop.nextMode();
            }
            case RENAME -> {
                if (owner) {
                    String name = packet.text.strip();
                    shop.setShopName(name.length() > 32 ? name.substring(0, 32) : name);
                }
            }
            default -> {
            }
        }
        openCaisse(player, shop, message);
    }

    // -------------------------------------------------------------- Paiement

    /** Encaisse le panier. Renvoie le message affiché au client. */
    public static String pay(ServerPlayer player, ShopBlockEntity caisse, boolean card, String pin) {
        if (!player.getUUID().equals(caisse.getCustomer()) || caisse.getCart().isEmpty()) {
            return "Rien à payer.";
        }
        long scanned = 0;
        for (ShopBlockEntity.Line l : Antivol.scan(player, caisse.getBlockPos())) {
            scanned += l.cents();
        }
        if (scanned != caisse.taggedTotal()) {
            caisse.setStatus(ShopBlockEntity.Status.REFUSED, "Panier modifié");
            say(player, "Vos articles ont changé depuis le passage en caisse : faites-les rescanner.", true);
            return "Panier modifié : repassez en caisse.";
        }
        long total = caisse.total();
        String label = "Achat — " + displayName(caisse);
        EconomyAPI.PaymentResult result = card ? EconomyAPI.payByCard(player, total, label, pin) : EconomyAPI.payInCash(player, total);
        if (result != EconomyAPI.PaymentResult.OK) {
            String text = !card && result == EconomyAPI.PaymentResult.INSUFFICIENT_FUNDS
                    ? "Pas assez d'espèces (" + MoneyFormat.format(total) + " à payer)." : EconomyAPI.describe(result, player);
            caisse.setStatus(ShopBlockEntity.Status.REFUSED, card ? "Refusé" : "Espèces insuffisantes");
            say(player, text, true);
            return text;
        }
        String saleLabel = "Vente à " + caisse.getCustomerName() + (card ? " (carte)" : " (espèces)");
        if (!BusinessBridge.recordSale(player.server, caisse.getBusinessId(), "Caisse", total, saleLabel) && caisse.getOwner() != null) {
            EconomyAPI.deposit(caisse.getOwner(), total, saleLabel);
        }
        Antivol.removeAll(player, caisse.getBlockPos());
        caisse.setStatus(ShopBlockEntity.Status.PAID, card ? "Carte" : "Espèces");
        player.level().playSound(null, caisse.getBlockPos(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.BLOCKS, 0.6F, 1.4F);
        say(player, "Paiement accepté : " + MoneyFormat.format(total) + (card ? " par carte." : " en espèces (monnaie rendue)."), false);
        return "Paiement accepté";
    }

    // --------------------------------------------------------------- Portique

    public static void tickGate(ShopBlockEntity gate) {
        if (!(gate.getLevel() instanceof ServerLevel level)) {
            return;
        }
        long now = level.getGameTime();
        if (gate.getAlarmUntil() > now && now % 6 == 0) {
            level.playSound(null, gate.getBlockPos(), SoundEvents.NOTE_BLOCK_BIT.value(), SoundSource.BLOCKS, 1.5F, now % 12 == 0 ? 1.8F : 1.4F);
        }
        if (now % 4 != 0) {
            return;
        }
        BlockPos pos = gate.getBlockPos();
        AABB zone = new AABB(pos.getX(), pos.getY(), pos.getZ(), pos.getX() + 1, pos.getY() + 2, pos.getZ() + 1);
        for (ServerPlayer player : level.getEntitiesOfClass(ServerPlayer.class, zone)) {
            if (player.isSpectator() || player.isCreative() || !Antivol.hasAny(player)) {
                continue;
            }
            Long last = GATE_COOLDOWN.get(player.getUUID());
            if (last != null && now - last < 60) {
                continue;
            }
            GATE_COOLDOWN.put(player.getUUID(), now);
            gate.setAlarmUntil(now + 80);
            com.minephone.skills.Mental.vol(player);
            player.displayClientMessage(Component.literal("⚠ Article non payé !").withStyle(ChatFormatting.RED, ChatFormatting.BOLD), true);
            ShopBlockEntity caisse = linked(gate);
            if (caisse != null) {
                for (ServerPlayer p : level.players()) {
                    if (caisse.isStaff(p.getUUID()) && p.distanceToSqr(pos.getX(), pos.getY(), pos.getZ()) < 64 * 64) {
                        p.sendSystemMessage(Component.literal("🚨 Alarme du portique de « " + displayName(caisse) + " » : "
                                + RpNames.of(player) + " sort avec un article non payé.").withStyle(ChatFormatting.RED));
                    }
                }
            }
        }
    }

    // ------------------------------------------------------------ Étiqueteuse

    /** Caisse reliée à l'étiqueteuse, si le joueur y travaille. */
    @Nullable
    public static ShopBlockEntity labelShop(ServerPlayer player, ItemStack tool) {
        ShopBlockEntity caisse = caisseAt(player.level(), EtiqueteuseItem.shop(tool));
        if (caisse == null) {
            say(player, "Étiqueteuse non reliée (ou caisse trop loin) : accroupi + clic sur votre caisse.", true);
            return null;
        }
        if (!caisse.isStaff(player.getUUID())) {
            say(player, "Vous ne travaillez pas dans ce magasin.", true);
            return null;
        }
        return caisse;
    }
}
