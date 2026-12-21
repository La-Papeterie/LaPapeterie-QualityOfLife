package fr.lapapeterie.economie.bank;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Données persistantes de la banque, sauvegardées dans
 * {@code <monde>/data/lapapeterie_banque.dat}.
 */
public class BankData extends SavedData {
    public static final String NAME = "lapapeterie_banque";
    public static final int HISTORY_SIZE = 20;

    private final Map<UUID, Account> accounts = new HashMap<>();
    /** RSA mensuel (centimes, 0 = désactivé) et dernier mois versé (année*100+mois). */
    public long rsaCents;
    public int rsaLastMonth = -1;

    public static BankData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(BankData::load, BankData::new, NAME);
    }

    public Account get(UUID id) {
        return accounts.get(id);
    }

    public Account create(UUID id, String name, long startingBalance) {
        Account account = new Account(name, 0, null);
        accounts.put(id, account);
        if (startingBalance != 0) {
            account.balance = startingBalance;
            account.record(startingBalance, "Ouverture du compte");
        }
        setDirty();
        return account;
    }

    /** Ferme définitivement un compte (solde et historique perdus). */
    public boolean remove(UUID id) {
        boolean had = accounts.remove(id) != null;
        if (had) setDirty();
        return had;
    }

    public Map<UUID, Account> all() {
        return Collections.unmodifiableMap(accounts);
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Map.Entry<UUID, Account> entry : accounts.entrySet()) {
            Account account = entry.getValue();
            CompoundTag accountTag = new CompoundTag();
            accountTag.putUUID("Id", entry.getKey());
            accountTag.putString("Nom", account.name == null ? "" : account.name);
            accountTag.putLong("Solde", account.balance);
            if (account.cardNumber != null) {
                accountTag.putString("Carte", account.cardNumber);
            }
            if (account.pinHash != null) {
                accountTag.putString("CodeHash", account.pinHash);
            }
            accountTag.putInt("EssaisCode", account.pinAttempts);
            accountTag.putBoolean("CarteBloquee", account.cardBlocked);
            ListTag history = new ListTag();
            for (Transaction transaction : account.history) {
                CompoundTag t = new CompoundTag();
                t.putLong("Date", transaction.time());
                t.putLong("Montant", transaction.delta());
                t.putString("Libelle", transaction.label());
                history.add(t);
            }
            accountTag.put("Historique", history);
            list.add(accountTag);
        }
        tag.put("Comptes", list);
        tag.putLong("RsaMontant", rsaCents);
        tag.putInt("RsaDernierMois", rsaLastMonth);
        return tag;
    }

    public static BankData load(CompoundTag tag) {
        BankData data = new BankData();
        data.rsaCents = tag.getLong("RsaMontant");
        if (tag.contains("RsaDernierMois")) data.rsaLastMonth = tag.getInt("RsaDernierMois");
        ListTag list = tag.getList("Comptes", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag accountTag = list.getCompound(i);
            Account account = new Account(
                    accountTag.getString("Nom"),
                    accountTag.getLong("Solde"),
                    accountTag.contains("Carte") ? accountTag.getString("Carte") : null);
            account.pinHash = accountTag.contains("CodeHash") ? accountTag.getString("CodeHash") : null;
            account.pinAttempts = accountTag.getInt("EssaisCode");
            account.cardBlocked = accountTag.getBoolean("CarteBloquee");
            ListTag history = accountTag.getList("Historique", Tag.TAG_COMPOUND);
            for (int j = 0; j < history.size(); j++) {
                CompoundTag t = history.getCompound(j);
                account.history.add(new Transaction(t.getLong("Date"), t.getLong("Montant"), t.getString("Libelle")));
            }
            data.accounts.put(accountTag.getUUID("Id"), account);
        }
        return data;
    }

    /** Un compte bancaire (montants en centimes). */
    public static final class Account {
        String name;
        long balance;
        String cardNumber;
        /** Empreinte SHA-256 du code de la carte (jamais le code en clair). */
        String pinHash;
        int pinAttempts;
        boolean cardBlocked;
        final LinkedList<Transaction> history = new LinkedList<>();

        Account(String name, long balance, String cardNumber) {
            this.name = name;
            this.balance = balance;
            this.cardNumber = cardNumber;
        }

        public String getName() {
            return name;
        }

        public long getBalance() {
            return balance;
        }

        public String getCardNumber() {
            return cardNumber;
        }

        public boolean isCardBlocked() {
            return cardBlocked;
        }

        /** Opérations les plus récentes en premier. */
        public List<Transaction> getHistory() {
            return Collections.unmodifiableList(history);
        }

        void record(long delta, String label) {
            history.addFirst(new Transaction(System.currentTimeMillis(), delta, label));
            while (history.size() > HISTORY_SIZE) {
                history.removeLast();
            }
        }
    }

    public record Transaction(long time, long delta, String label) {}
}
