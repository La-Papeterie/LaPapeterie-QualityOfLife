package com.electricity.eau;

/** Un compteur d'eau : volume, vannes, prix et limite. Sans classe de Minecraft : testable seul. */
public final class Abonne {
    /** Un robinet coule à 12 L/min pour un débit de 40 dans Liquids+. */
    private static final double PAR_MINUTE = 0.3;
    /** L'eau suit l'heure du monde, comme l'électricité : une seconde de jeu vaut 72 secondes. */
    private static final double TEMPS = 72 / 60.0;
    /** Coulée sans arrêt qui fait penser à une fuite : 6 heures du monde. */
    public static final int FUITE = 300;

    public String nom = "";
    /** Litres comptés depuis la pose, et valeur au dernier relevé. */
    public double litres, index;
    /** Prix du mètre cube, en centimes, et limite depuis le relevé en litres (0 : aucune). */
    public int prix = 400;
    public double limite;
    /** Vanne fermée sur place ; coupé par le gestionnaire. */
    public boolean vanne, coupe;

    /** Débit en ce moment (L/min), appareils ouverts, secondes de coulée sans arrêt. */
    public double debit;
    public int ouverts, coule;
    /** L'eau arrive jusqu'au compteur. */
    public boolean arrive;
    /** Compteur général derrière lequel il se trouve, ou {@link Long#MIN_VALUE}. */
    public long amont = Long.MIN_VALUE;

    public double depuis() { return Math.max(0, litres - index); }

    /** Pourquoi l'eau est coupée : « reseau », « limite », « vanne » ou vide. */
    public String raison() { return coupe ? "reseau" : limite > 0 && depuis() >= limite ? "limite" : vanne ? "vanne" : ""; }

    public boolean ouvert() { return raison().isEmpty(); }

    /** Une seconde de plus. {@code debits} : somme des débits Liquids+ des appareils ouverts derrière. Vrai si la limite vient d'être atteinte. */
    public boolean seconde(double debits, int ouverts, boolean arrive) {
        this.arrive = arrive;
        boolean coulait = ouvert() && arrive && debits > 0;
        this.ouverts = ouverts;
        debit = coulait ? debits * PAR_MINUTE : 0;
        coule = coulait ? coule + 1 : 0;
        boolean avant = raison().equals("limite");
        litres += debit * TEMPS;
        if (!avant && raison().equals("limite")) {
            debit = 0;
            return true;
        }
        return false;
    }

    /** Montant depuis le relevé, en euros. */
    public double montant() { return depuis() / 1000 * prix / 100; }
}
