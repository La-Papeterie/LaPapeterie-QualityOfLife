package fr.lapapeterie.vehicules.fines;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import org.jetbrains.annotations.Nullable;

import java.util.UUID;

/** Un avis de contravention (excès de vitesse relevé par un radar). Montants en centimes. */
public final class Fine {
    public enum Status {
        /** Véhicule sans carte grise : la police doit identifier le conducteur grâce à la photo. */
        A_IDENTIFIER("À identifier"),
        EN_ATTENTE("À payer"),
        MAJOREE("Majorée"),
        PAYEE("Payée"),
        PRELEVEE("Prélevée"),
        ANNULEE("Annulée");

        public final String label;

        Status(String label) {
            this.label = label;
        }

        public boolean isOpen() {
            return this == A_IDENTIFIER || this == EN_ATTENTE || this == MAJOREE;
        }
    }

    public final long id;
    public final long time;
    public final String plate;
    public final UUID vehicle;
    public final String model;
    public final int measured;
    public final int retained;
    public final int limit;
    public final BlockPos radarPos;
    /** Conducteur réellement au volant au moment du flash (pour la désignation vérifiée). */
    @Nullable
    public final UUID driver;
    public final String driverName;
    public final long baseAmount;
    public final long majoredAmount;

    @Nullable
    public UUID holder;
    public String holderName;
    public Status status;
    public long amount;
    /** Échéance (ms epoch) de l'étape en cours : paiement, puis prélèvement. 0 = pas d'échéance. */
    public long dueAt;
    public boolean designated;
    public boolean hasPhoto;
    public long closedAt;

    public Fine(long id, long time, String plate, UUID vehicle, String model, int measured, int retained, int limit,
                BlockPos radarPos, @Nullable UUID driver, String driverName, long baseAmount, long majoredAmount) {
        this.id = id;
        this.time = time;
        this.plate = plate;
        this.vehicle = vehicle;
        this.model = model;
        this.measured = measured;
        this.retained = retained;
        this.limit = limit;
        this.radarPos = radarPos;
        this.driver = driver;
        this.driverName = driverName;
        this.baseAmount = baseAmount;
        this.majoredAmount = majoredAmount;
        this.holderName = "";
        this.status = Status.A_IDENTIFIER;
        this.amount = baseAmount;
    }

    public boolean isRegistered() {
        return !plate.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag t = new CompoundTag();
        t.putLong("Id", id);
        t.putLong("Date", time);
        t.putString("Plaque", plate);
        t.putUUID("Vehicule", vehicle);
        t.putString("Modele", model);
        t.putInt("Mesure", measured);
        t.putInt("Retenue", retained);
        t.putInt("Limite", limit);
        t.putLong("Radar", radarPos.asLong());
        if (driver != null) {
            t.putUUID("Conducteur", driver);
        }
        t.putString("ConducteurNom", driverName);
        t.putLong("MontantBase", baseAmount);
        t.putLong("MontantMajore", majoredAmount);
        if (holder != null) {
            t.putUUID("Titulaire", holder);
        }
        t.putString("TitulaireNom", holderName);
        t.putString("Statut", status.name());
        t.putLong("Montant", amount);
        t.putLong("Echeance", dueAt);
        t.putBoolean("Designe", designated);
        t.putBoolean("Photo", hasPhoto);
        t.putLong("Cloture", closedAt);
        return t;
    }

    public static Fine load(CompoundTag t) {
        Fine fine = new Fine(t.getLong("Id"), t.getLong("Date"), t.getString("Plaque"), t.getUUID("Vehicule"),
                t.getString("Modele"), t.getInt("Mesure"), t.getInt("Retenue"), t.getInt("Limite"),
                BlockPos.of(t.getLong("Radar")), t.hasUUID("Conducteur") ? t.getUUID("Conducteur") : null,
                t.getString("ConducteurNom"), t.getLong("MontantBase"), t.getLong("MontantMajore"));
        fine.holder = t.hasUUID("Titulaire") ? t.getUUID("Titulaire") : null;
        fine.holderName = t.getString("TitulaireNom");
        try {
            fine.status = Status.valueOf(t.getString("Statut"));
        } catch (IllegalArgumentException e) {
            fine.status = Status.EN_ATTENTE;
        }
        fine.amount = t.getLong("Montant");
        fine.dueAt = t.getLong("Echeance");
        fine.designated = t.getBoolean("Designe");
        fine.hasPhoto = t.getBoolean("Photo");
        fine.closedAt = t.getLong("Cloture");
        return fine;
    }
}
