package tn.esprit.gestionproduits.services;

/**
 * Classe temporaire pour le bonus Atelier 6 (demonstration de detection d'un NullPointerException par SonarQube).
 */
public class BonusBugDemo {

    public int triggerNullPointerDemo(boolean flag) {
        String text = null;
        if (flag) {
            return text.length();
        }
        return text.trim().length();
    }
}
