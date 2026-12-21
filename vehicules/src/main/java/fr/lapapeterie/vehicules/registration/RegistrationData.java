package fr.lapapeterie.vehicules.registration;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.MinecraftServer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.saveddata.SavedData;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Fichier des cartes grises (système d'immatriculation des véhicules),
 * sauvegardé dans {@code <monde>/data/lapapeterie_immatriculations.dat}.
 */
public class RegistrationData extends SavedData {
    public static final String NAME = "lapapeterie_immatriculations";
    /** Lettres autorisées dans le système SIV (pas de I, O ni U). */
    private static final String LETTERS = "ABCDEFGHJKLMNPQRSTVWXYZ";

    private final Map<String, Registration> byPlate = new HashMap<>();
    private final Map<UUID, String> byVehicle = new HashMap<>();

    public static RegistrationData get(MinecraftServer server) {
        return server.overworld().getDataStorage().computeIfAbsent(RegistrationData::load, RegistrationData::new, NAME);
    }

    @Nullable
    public Registration byPlate(String plate) {
        return byPlate.get(normalize(plate));
    }

    @Nullable
    public Registration byVehicle(UUID vehicle) {
        String plate = byVehicle.get(vehicle);
        return plate == null ? null : byPlate.get(plate);
    }

    public List<Registration> byOwner(UUID owner) {
        List<Registration> result = new ArrayList<>();
        for (Registration registration : byPlate.values()) {
            if (registration.owner.equals(owner)) {
                result.add(registration);
            }
        }
        return result;
    }

    public Collection<Registration> all() {
        return byPlate.values();
    }

    public Registration register(UUID vehicle, String model, UUID owner, String ownerName, RandomSource random) {
        String plate;
        do {
            plate = randomPlate(random);
        } while (byPlate.containsKey(plate));
        Registration registration = new Registration(plate, vehicle, model, owner, ownerName, System.currentTimeMillis(), 1);
        byPlate.put(plate, registration);
        byVehicle.put(vehicle, plate);
        setDirty();
        return registration;
    }

    public void transfer(Registration registration, UUID newOwner, String newOwnerName) {
        registration.owner = newOwner;
        registration.ownerName = newOwnerName;
        registration.date = System.currentTimeMillis();
        registration.serial++;
        setDirty();
    }

    public boolean remove(String plate) {
        Registration registration = byPlate.remove(normalize(plate));
        if (registration == null) {
            return false;
        }
        byVehicle.remove(registration.vehicle);
        setDirty();
        return true;
    }

    /** Format SIV : AB-123-CD. */
    public static String randomPlate(RandomSource random) {
        return "" + letter(random) + letter(random) + "-"
                + String.format(Locale.ROOT, "%03d", 1 + random.nextInt(999)) + "-"
                + letter(random) + letter(random);
    }

    private static char letter(RandomSource random) {
        return LETTERS.charAt(random.nextInt(LETTERS.length()));
    }

    public static String normalize(String plate) {
        String compact = plate.toUpperCase(Locale.ROOT).replaceAll("[^A-Z0-9]", "");
        if (compact.length() == 7) {
            return compact.substring(0, 2) + "-" + compact.substring(2, 5) + "-" + compact.substring(5);
        }
        return plate.toUpperCase(Locale.ROOT).trim();
    }

    @Override
    public CompoundTag save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (Registration r : byPlate.values()) {
            CompoundTag t = new CompoundTag();
            t.putString("Plaque", r.plate);
            t.putUUID("Vehicule", r.vehicle);
            t.putString("Modele", r.model);
            t.putUUID("Titulaire", r.owner);
            t.putString("TitulaireNom", r.ownerName);
            t.putLong("Date", r.date);
            t.putInt("Serie", r.serial);
            list.add(t);
        }
        tag.put("Immatriculations", list);
        return tag;
    }

    public static RegistrationData load(CompoundTag tag) {
        RegistrationData data = new RegistrationData();
        ListTag list = tag.getList("Immatriculations", Tag.TAG_COMPOUND);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag t = list.getCompound(i);
            Registration r = new Registration(t.getString("Plaque"), t.getUUID("Vehicule"), t.getString("Modele"),
                    t.getUUID("Titulaire"), t.getString("TitulaireNom"), t.getLong("Date"), t.getInt("Serie"));
            data.byPlate.put(r.plate, r);
            data.byVehicle.put(r.vehicle, r.plate);
        }
        return data;
    }

    /** Une carte grise. Le numéro de série change à chaque changement de titulaire. */
    public static final class Registration {
        public final String plate;
        public final UUID vehicle;
        public final String model;
        public UUID owner;
        public String ownerName;
        public long date;
        public int serial;

        Registration(String plate, UUID vehicle, String model, UUID owner, String ownerName, long date, int serial) {
            this.plate = plate;
            this.vehicle = vehicle;
            this.model = model;
            this.owner = owner;
            this.ownerName = ownerName;
            this.date = date;
            this.serial = serial;
        }
    }
}
