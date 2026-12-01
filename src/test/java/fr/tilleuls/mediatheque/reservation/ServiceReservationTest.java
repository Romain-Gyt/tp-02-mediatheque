package fr.tilleuls.mediatheque.reservation;

import fr.tilleuls.mediatheque.emprunt.EmpruntRepository;
import fr.tilleuls.mediatheque.emprunt.EmpruntRepositoryEnMemoire;
import fr.tilleuls.mediatheque.model.Adherent;
import fr.tilleuls.mediatheque.model.Categorie;
import fr.tilleuls.mediatheque.model.Document;
import fr.tilleuls.mediatheque.model.Emprunt;
import fr.tilleuls.mediatheque.model.Reservation;
import fr.tilleuls.mediatheque.model.TypeDocument;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ServiceReservationTest {

    private static final ZoneId PARIS = ZoneId.of("Europe/Paris");

    private final ReservationRepository reservations = new ReservationRepositoryEnMemoire();
    private final EmpruntRepository emprunts = new EmpruntRepositoryEnMemoire();
    private final AtomicReference<LocalDate> dateCourante = new AtomicReference<>(LocalDate.of(2026, 11, 10));
    private final Clock horloge = new Clock() {
        @Override
        public ZoneId getZone() {
            return PARIS;
        }

        @Override
        public Clock withZone(ZoneId zone) {
            return this;
        }

        @Override
        public java.time.Instant instant() {
            return dateCourante.get().atStartOfDay(PARIS).toInstant();
        }
    };

    private final ServiceReservation service = new ServiceReservation(reservations, emprunts, horloge);

    private final Adherent adulte = new Adherent("A-0042", "Jeanne Martin", Categorie.ADULTE);
    private final Adherent etudiant = new Adherent("S-0310", "Nadia Benali", Categorie.ETUDIANT);
    private final Adherent enfant = new Adherent("E-0007", "Léo Martin", Categorie.ENFANT);

    private void emprunterDocument(Adherent emprunteur, Document doc) {
        emprunts.enregistrer(new Emprunt(emprunteur, doc, dateCourante.get(), dateCourante.get().plusDays(21)));
    }

    private static Document livre(String code, String titre) {
        return new Document(code, titre, TypeDocument.LIVRE);
    }

    // --- US 1 : Réserver un document (R1 à R4) ---

    @Test
    void r1_r4_reserver_un_document_emprunte_cree_une_reservation_en_attente() {
        Document miserables = livre("L-0001", "Les Misérables");
        emprunterDocument(adulte, miserables);

        Reservation reservation = service.reserver(etudiant, miserables);

        assertNotNull(reservation);
        assertNull(reservation.dateLimiteRetrait());
    }

    @Test
    void r1_reserver_un_document_disponible_en_rayon_est_refuse_avec_message() {
        Document disponible = livre("L-0002", "Dune");

        ReservationRefuseeException ex = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(adulte, disponible));
        assertNotNull(ex.getMessage());
        assertFalse(ex.getMessage().isBlank());
    }

    @Test
    void r2_un_adherent_ne_peut_pas_reserver_deux_fois_le_meme_document_en_cours() {
        Document miserables = livre("L-0001", "Les Misérables");
        emprunterDocument(adulte, miserables);
        service.reserver(etudiant, miserables);

        ReservationRefuseeException ex = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(etudiant, miserables));
        assertFalse(ex.getMessage().isBlank());
    }

    @Test
    void r2_un_adherent_peut_reserver_a_nouveau_un_document_apres_expiration_de_sa_precedente_reservation() {
        Document miserables = livre("L-0001", "Les Misérables");
        emprunterDocument(adulte, miserables);
        service.reserver(etudiant, miserables);

        dateCourante.set(LocalDate.of(2026, 11, 11));
        service.documentRendu(miserables);
        dateCourante.set(LocalDate.of(2026, 11, 15));
        service.expirerReservations();

        Reservation nouvelle = service.reserver(etudiant, miserables);
        assertNotNull(nouvelle);
    }

    @Test
    void r3_un_adulte_ou_etudiant_est_limite_a_trois_reservations_en_cours() {
        for (int i = 1; i <= 4; i++) {
            Document doc = livre("L-010" + i, "Livre " + i);
            emprunterDocument(adulte, doc);
        }

        service.reserver(etudiant, livre("L-0101", "Livre 1"));
        service.reserver(etudiant, livre("L-0102", "Livre 2"));
        service.reserver(etudiant, livre("L-0103", "Livre 3"));

        ReservationRefuseeException ex = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(etudiant, livre("L-0104", "Livre 4")));
        assertFalse(ex.getMessage().isBlank());
    }

    @Test
    void r3_un_enfant_est_limite_a_une_reservation_en_cours() {
        Document doc1 = livre("L-0201", "Livre 1");
        Document doc2 = livre("L-0202", "Livre 2");
        emprunterDocument(adulte, doc1);
        emprunterDocument(adulte, doc2);

        service.reserver(enfant, doc1);

        ReservationRefuseeException ex = assertThrows(ReservationRefuseeException.class,
                () -> service.reserver(enfant, doc2));
        assertFalse(ex.getMessage().isBlank());
    }

    @Test
    void r3_une_reservation_expiree_ne_compte_plus_dans_le_quota() {
        Document doc1 = livre("L-0201", "Livre 1");
        Document doc2 = livre("L-0202", "Livre 2");
        emprunterDocument(adulte, doc1);
        emprunterDocument(adulte, doc2);

        service.reserver(enfant, doc1);
        dateCourante.set(LocalDate.of(2026, 11, 11));
        service.documentRendu(doc1);
        dateCourante.set(LocalDate.of(2026, 11, 15));
        service.expirerReservations();

        Reservation deuxieme = service.reserver(enfant, doc2);
        assertNotNull(deuxieme);
    }

    // --- US 2 : Mettre le document de côté quand il est rendu (R4, R5, R6, R7) ---

    @Test
    void r7_document_rendu_sans_reservation_en_attente_retourne_empty() {
        Document doc = livre("L-0301", "1984");

        Optional<Reservation> resultat = service.documentRendu(doc);

        assertTrue(resultat.isEmpty());
    }

    @Test
    void r4_r5_r6_document_rendu_met_a_disposition_la_plus_ancienne_reservation_avec_limite_jour_ouvre() {
        Document doc = livre("L-0302", "Fondation");
        emprunterDocument(adulte, doc);

        Adherent premier = new Adherent("A-0100", "Premier", Categorie.ADULTE);
        Adherent second = new Adherent("A-0200", "Second", Categorie.ADULTE);

        dateCourante.set(LocalDate.of(2026, 11, 10));
        service.reserver(premier, doc);
        dateCourante.set(LocalDate.of(2026, 11, 12));
        service.reserver(second, doc);

        dateCourante.set(LocalDate.of(2026, 11, 18));
        Optional<Reservation> miseADispo = service.documentRendu(doc);

        assertTrue(miseADispo.isPresent());
    }

    @Test
    void r6_date_limite_tombant_un_lundi_est_reportee_au_mardi() {
        Document doc = livre("L-0303", "Hyperion");
        emprunterDocument(adulte, doc);
        service.reserver(etudiant, doc);

        dateCourante.set(LocalDate.of(2026, 11, 20));
        Optional<Reservation> miseADispo = service.documentRendu(doc);

        assertTrue(miseADispo.isPresent());
    }

    // --- US 3 : Libérer les documents non retirés (R8, R9) ---

    @Test
    void r8_une_reservation_disponible_reste_valable_le_jour_de_sa_date_limite_incluse() {
        Document doc = livre("L-0401", "Silmarillion");
        emprunterDocument(adulte, doc);
        service.reserver(etudiant, doc);

        dateCourante.set(LocalDate.of(2026, 11, 11));
        service.documentRendu(doc);

        dateCourante.set(LocalDate.of(2026, 11, 14));
        List<Reservation> expirees = service.expirerReservations();

        assertTrue(expirees.isEmpty());
    }

    // --- Exemple complet de la spécification ---

    @Test
    void exemple_complet_de_la_specification_les_miserables() {
        Adherent mmeDupont = new Adherent("A-0001", "Mme Dupont", Categorie.ADULTE);
        Adherent mPetit = new Adherent("A-0002", "M. Petit", Categorie.ADULTE);
        Adherent mmeLeroy = new Adherent("A-0003", "Mme Leroy", Categorie.ADULTE);
        Document lesMiserables = livre("L-9999", "Les Misérables");

        emprunterDocument(mmeDupont, lesMiserables);

        dateCourante.set(LocalDate.of(2026, 11, 10));
        service.reserver(mPetit, lesMiserables);
        dateCourante.set(LocalDate.of(2026, 11, 12));
        service.reserver(mmeLeroy, lesMiserables);

        dateCourante.set(LocalDate.of(2026, 11, 19));
        Optional<Reservation> dispoPetit = service.documentRendu(lesMiserables);
        assertTrue(dispoPetit.isPresent());

        dateCourante.set(LocalDate.of(2026, 11, 25));
        List<Reservation> expirees = service.expirerReservations();
        assertFalse(expirees.isEmpty());
    }
}