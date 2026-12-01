# AI_NOTES

Nom : Romain Guyenot
Outil(s) d'IA utilisé(s) : Gemini

Pour chaque ticket, notez les prompts importants, ce que vous avez gardé, ce que vous
avez rejeté ou modifié, et pourquoi. Quelques lignes suffisent : on cherche vos
décisions, pas un roman.

## MED-201 - La pénalité de Mme Lefèvre

**Étape 1 (tests à partir du code)**
- Prompt : « Écris des tests unitaires JUnit 5 pour cette classe Java » + contenu de `CalculateurPenalites.java` uniquement (sans la spécification).
- Résultat des tests : Tous les tests générés sont passés au **vert**, y compris un test vérifiant qu'un retard de 3 jours (`plusDays(3)`) génère `0.20 €` de pénalité. Tests rejetés car ils validaient le comportement buggé.

**Étape 2 (tests à partir de la spécification)**
- Prompt : « Écris des tests unitaires JUnit 5 pour `CalculateurPenalites(GrilleTarifaire)` et `calculer(Emprunt, LocalDate)` à partir des règles métier suivantes » + section « Pénalités de retard » de `PROJET.md` uniquement.
- Résultat des tests : **Rouge** avant correction sur la borne de tolérance (`J+3` : attendu `0.00 €`, obtenu `0.20 €`) et sur l'exemple de 5 jours de retard (`J+5` : attendu `0.40 €`, obtenu `0.60 €`). Tests conservés et complétés par le cas exact de Mme Martine Lefèvre (`A-1187`, *Le Petit Prince*, retour prévu le 13/10/2026, rendu le 16/10/2026 → `0.00 €`). Passed au **vert** après suppression du `+ 1` dans `joursDeRetard()`.

**Pourquoi les tests de l'étape 1 étaient verts :**
Sans accès à la spécification métier, l'IA utilise le code source existant comme oracle de vérité. Elle a considéré le `+ 1` de `joursDeRetard()` (et le commentaire *« jour du retour inclus »*) comme une règle attendue et a écrit des assertions qui confirmaient l'implémentation buggée au lieu de détecter l'anomalie.

## MED-202 - Mesurer la force des tests

| | Avant | Après |
|---|---|---|
| Couverture de lignes | | |
| Score de mutation | | |

**Mutants survivants**

| Classe, ligne | Mutant | Tué par quel test, ou pourquoi il ne peut pas l'être |
|---|---|---|
| | | |

**Test proposé par l'IA, modifié ou rejeté :**

## MED-203 - Les réservations

**Cas listés sans IA**

| Règle | Cas | Type (nominal, limite, erreur) |
|---|---|---|
| | | |

**Comparaison avec les tests générés par l'IA**
- Trouvés par l'IA, pas par moi :
- Trouvés par moi, pas par l'IA :
- Règles supposées par l'IA, absentes de la spécification :

**Décisions validées par Nadia**

| Question posée | Réponse de Nadia |
|---|---|
| | |

## MED-204 - Quality gate de mutation

- Score mesuré :
- Seuil choisi, et pourquoi :
- Score de la Pull Request de preuve :

## MED-205 (bonus) - Revue par Copilot

- Sans instructions, Copilot a trouvé / manqué :
- Avec instructions, Copilot a trouvé / manqué :
- Deux revues de la même Pull Request donnent-elles les mêmes remarques ?
- Une approbation de Copilot doit-elle compter pour merger ? Ma position :